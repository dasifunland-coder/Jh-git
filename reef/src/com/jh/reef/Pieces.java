package com.jh.reef;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Paper World 공통 재화 "종이 조각". 장소(게임)마다 버는 방법은 다르고, 쓰는 곳은 지도 한 곳(접힌 땅 펼치기 등)이다.
 * 규칙 문서: reef/WORLD.md
 *
 * 게임이 쓰는 법(다리 파일에서만 부른다. 게임 내부는 안 고친다):
 *  - meter(c, 장소, 이름, 지금 값, 한 칸당 조각): 게임 진행 숫자(먹인 사료 수·도감 수 등)를 넘기면
 *    지난번보다 늘어난 만큼 조각을 준다. 값이 줄면(이사·환생) 기준만 새로 잡고 빼앗지 않는다
 *  - earn(c, 장소, 조각): 사건이 날 때 바로 준다(소수 가능, 모였다가 정수가 되면 잔고에 오름)
 * 장소마다 하루 DAILY_CAP 조각까지만 오른다(자동 연타·밀린 진행이 한꺼번에 몰리지 않게).
 * 저장은 앱 공용 설정(App.prefs)의 "pc_" 키들. 배경화면 스레드와 화면 스레드가 같이 부르므로 synchronized.
 */
public final class Pieces {
    /** 장소 하나가 하루에 벌 수 있는 조각 */
    public static final int DAILY_CAP = 30;
    private static final String SPENT = "pc_spent", SEEN = "pc_seen", DAY = "pc_day";

    private Pieces() { }

    private static SharedPreferences sp(Context c) { return App.prefs(c); }

    /** 지금 가진 조각 */
    public static synchronized int balance(Context c) {
        return (int) Math.floor(earnedAll(c) + 1e-6) - sp(c).getInt(SPENT, 0);
    }

    /** 지금까지 번 조각 전부(쓴 것 포함, 소수 포함) */
    static synchronized double earnedAll(Context c) {
        double s = 0;
        for (String k : sp(c).getAll().keySet())
            if (k.startsWith("pc_e_")) s += sp(c).getFloat(k, 0);
        return s;
    }

    /** 이 장소에서 번 조각(소수 포함) */
    public static synchronized double earned(Context c, String place) {
        return sp(c).getFloat("pc_e_" + place, 0);
    }

    /** 조각을 바로 준다. 하루 한도를 넘는 몫은 버린다. 실제로 오른 양을 돌려준다 */
    public static synchronized double earn(Context c, String place, double amount) {
        if (amount <= 0) return 0;
        SharedPreferences p = sp(c);
        long day = today();
        SharedPreferences.Editor e = p.edit();
        if (p.getLong(DAY, -1) != day) {
            // 날이 바뀌면 장소별 오늘 번 양을 비운다
            for (String k : p.getAll().keySet()) if (k.startsWith("pc_d_")) e.remove(k);
            e.putLong(DAY, day);
            e.commit();
            e = p.edit();
        }
        float todayGot = p.getFloat("pc_d_" + place, 0);
        double got = Dev.noCap(c) ? amount : Math.min(amount, Math.max(0, DAILY_CAP - todayGot));
        if (got <= 0) return 0;
        e.putFloat("pc_d_" + place, (float) (todayGot + got));
        e.putFloat("pc_e_" + place, (float) (p.getFloat("pc_e_" + place, 0) + got));
        e.apply();
        return got;
    }

    /**
     * 게임 진행 숫자로 조각을 준다. 처음 보는 이름이면 0에서 출발한 것으로 친다(그동안 한 진행도 하루 한도 안에서 쳐 준다).
     * @param perUnit 값 1이 늘 때 주는 조각(예: 사료 30알에 1조각이면 1/30.0)
     */
    public static synchronized double meter(Context c, String place, String name, long value, double perUnit) {
        String k = "pc_m_" + place + "_" + name;
        long last = sp(c).getLong(k, 0);
        sp(c).edit().putLong(k, value).apply();
        return value > last ? earn(c, place, (value - last) * perUnit) : 0;
    }

    /** 조각을 쓴다. 모자라면 false(아무것도 안 바뀜) */
    public static synchronized boolean spend(Context c, int n) {
        if (n < 0 || balance(c) < n) return false;
        sp(c).edit().putInt(SPENT, sp(c).getInt(SPENT, 0) + n).commit();
        return true;
    }

    /** 지도를 마지막으로 본 뒤 새로 모은 조각(지도에 "+N" 보여 주고 seen으로 맞춘다) */
    static synchronized int unseen(Context c) {
        int all = (int) Math.floor(earnedAll(c) + 1e-6);
        return Math.max(0, all - sp(c).getInt(SEEN, 0));
    }

    static synchronized void markSeen(Context c) {
        sp(c).edit().putInt(SEEN, (int) Math.floor(earnedAll(c) + 1e-6)).apply();
    }

    // ── 접힌 땅 ──

    /** 이 땅을 펼쳤는지 */
    static synchronized boolean unfolded(Context c, String land) {
        if (land == null) return true;
        migrateLands(c);
        return sp(c).getBoolean("unf_" + land, false);
    }

    /** 장소 접기를 처음 적용했는지(v21~). 이 키는 공통부 리셋에서도 남는다(전체 리셋 때만 지워짐) */
    static final String LAND_MIG = "land_mig1";

    /**
     * v21부터 첫 출시 규칙: 처음부터 열린 곳은 바다 마을뿐, 나머지 장소는 종이 조각으로 펼친다(사용자 결정 2026-12-13).
     * 그 전부터 쓰던 사람은 깨지지 않게, 한 번만: 저장이 있거나(들어가 봤거나) 조각을 번 적 있거나 지금 홈 화면인 장소는 펼친 채로 둔다.
     * 게임이 저장을 새로 만들기 전에 돌아야 하므로 unfolded()·Papers.settle()가 맨 먼저 부른다
     */
    static synchronized void migrateLands(Context c) {
        SharedPreferences p = sp(c);
        if (p.getBoolean(LAND_MIG, false)) return;
        Context a = c.getApplicationContext();
        String cur = p.getString("paper", null);
        SharedPreferences.Editor e = p.edit();
        for (Paper pp : Papers.ALL) {
            if (pp.land() == null || pp.comingSoon()) continue;
            boolean used = pp.id.equals(cur) || p.getFloat("pc_e_" + pp.id, 0) > 0;
            for (String k : p.getAll().keySet()) if (k.startsWith("pc_m_" + pp.id + "_")) used = true;
            for (String k : pp.saveKeys()) if (p.contains(k)) used = true;
            for (String f : pp.savePrefs()) if (!a.getSharedPreferences(f, Context.MODE_PRIVATE).getAll().isEmpty()) used = true;
            if (used) e.putBoolean("unf_" + pp.land(), true);
        }
        e.putBoolean(LAND_MIG, true).commit();
    }

    /** 조각을 내고 땅을 펼친다. 이미 펼쳤거나 조각이 모자라면 false */
    static synchronized boolean unfold(Context c, String land, int cost) {
        if (unfolded(c, land) || !spend(c, cost)) return false;
        sp(c).edit().putBoolean("unf_" + land, true).commit();
        return true;
    }

    // ── 개발자 모드(Dev, 디버그 빌드만) ──

    /** 조각을 그냥 준다(하루 상한 없이, 장소 "dev" 몫으로) */
    static synchronized void devGrant(Context c, int n) {
        sp(c).edit().putFloat("pc_e_dev", sp(c).getFloat("pc_e_dev", 0) + n).commit();
    }

    /** 잔고를 0으로(쓴 것으로 친다) */
    static synchronized void devZero(Context c) {
        sp(c).edit().putInt(SPENT, (int) Math.floor(earnedAll(c) + 1e-6)).commit();
    }

    /** 오늘 번 양을 비운다(날이 바뀐 것처럼 하루 상한이 다시 30) */
    static synchronized void devNewDay(Context c) {
        SharedPreferences.Editor e = sp(c).edit();
        for (String k : sp(c).getAll().keySet()) if (k.startsWith("pc_d_")) e.remove(k);
        e.remove(DAY).commit();
    }

    /** 오늘 장소마다 번 양 [장소, 양] */
    static synchronized java.util.List<String[]> devToday(Context c) {
        java.util.List<String[]> out = new java.util.ArrayList<>();
        boolean fresh = sp(c).getLong(DAY, -1) == today();
        for (java.util.Map.Entry<String, ?> en : sp(c).getAll().entrySet())
            if (en.getKey().startsWith("pc_d_"))
                out.add(new String[]{en.getKey().substring(5), fresh ? String.format(java.util.Locale.US, "%.1f", (Float) en.getValue()) : "0"});
        return out;
    }

    /** 접힌 땅을 모두 펼친다 / 모두 다시 접는다(낸 조각은 돌려주지 않음) */
    static synchronized void devUnfoldAll(Context c, boolean open) {
        SharedPreferences.Editor e = sp(c).edit();
        if (open) {
            for (Paper p : Papers.ALL) if (p.land() != null) e.putBoolean("unf_" + p.land(), true);
        } else {
            for (String k : sp(c).getAll().keySet()) if (k.startsWith("unf_")) e.remove(k);
        }
        e.commit();
    }

    private static long today() {
        java.util.Calendar k = java.util.Calendar.getInstance();
        return k.get(java.util.Calendar.YEAR) * 1000L + k.get(java.util.Calendar.DAY_OF_YEAR);
    }
}
