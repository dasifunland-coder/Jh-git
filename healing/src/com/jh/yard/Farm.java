package com.jh.yard;

import java.util.Calendar;
import java.util.Locale;
import java.util.Random;

/**
 * 힐링판 시제품의 게임 상태. 안드로이드를 모르는 순수 자바라 테스트에서 바로 돌린다.
 * 모든 성장은 "심은 시각"을 기준으로 실제 시계에서 계산하므로, 앱이 꺼져 있던 시간도 따로 정산할 필요 없이 그대로 자라 있다.
 * 시간을 받는 메서드는 모두 now(밀리초)를 받는다 → 테스트에서 시간을 마음대로 돌릴 수 있다.
 */
public final class Farm {
    // ---------- 작물 (기획 표의 첫 3종. 시제품은 해금 레벨을 당겨 놓았다) ----------
    public static final String[] CROP = {"무", "당근", "수박"};
    /** 자라는 시간(분) */
    public static final int[] GROW_MIN = {30, 60, 360};
    public static final int[] SEED = {2, 5, 25};
    public static final int[] SELL = {9, 19, 94};
    public static final int[] XP = {4, 8, 44};
    public static final int[] UNLOCK = {1, 2, 3};

    /** 레벨별 필요 누적 경험치 */
    static final int[] LV_XP = {0, 0, 20, 60, 140, 280, 500, 820, 1250};
    public static final int DUCK_LV = 2, CAT_LV = 3;
    /** 오리가 물을 주면 자라는 시간이 이만큼으로 준다 */
    public static final double DUCK_SPEED = 0.8;
    public static final int BARN_CAP = 30;
    public static final int PLOTS = 6;
    static final long MIN = 60_000L, HOUR = 60 * MIN;

    // ---------- 상태 ----------
    public int coins = 20, xp, stars;
    /** 밭 칸: 작물 번호(-1 빈 칸), 심은 시각 */
    public final int[] plot = new int[PLOTS];
    public final long[] planted = new long[PLOTS];
    /** 창고: 작물별 개수 */
    public final int[] barn = new int[CROP.length];
    /** 빈 칸을 톡 하면 심을 씨앗 */
    public int seed;
    /** 짐마차 주문 3건: 작물, 개수, 보상 동전, 별조각, 끝냈는지 */
    public final int[] oCrop = new int[3], oQty = new int[3], oCoin = new int[3], oStar = new int[3];
    public final boolean[] oDone = new boolean[3];
    /** 주문이 나온 날(yyyyDDD, 아침 6시 기준) */
    public int orderDay = -1;
    /** 마지막으로 본 시각, 그동안 생긴 일 요약 */
    public long lastSeen;
    public String recap;
    /** 통계 */
    public int harvested, catHarvested, delivered;

    public Random rnd = new Random();

    public Farm() {
        java.util.Arrays.fill(plot, -1);
    }

    // ---------- 레벨 ----------
    public int level() {
        int lv = 1;
        for (int i = 1; i < LV_XP.length; i++) if (xp >= LV_XP[i]) lv = i;
        return lv;
    }

    /** 다음 레벨까지 남은 경험치(최고 레벨이면 0) */
    public int xpToNext() {
        int lv = level();
        return lv + 1 < LV_XP.length ? LV_XP[lv + 1] - xp : 0;
    }

    public boolean duck() { return level() >= DUCK_LV; }
    public boolean cat() { return level() >= CAT_LV; }
    public boolean unlocked(int crop) { return level() >= UNLOCK[crop]; }

    // ---------- 밭 ----------
    /** 그 칸 작물이 다 자라는 데 걸리는 시간(밀리초). 오리가 있으면 줄어든다 */
    public long growMs(int crop) {
        long ms = GROW_MIN[crop] * MIN;
        return duck() ? (long) (ms * DUCK_SPEED) : ms;
    }

    /** 0~1 자란 정도 (빈 칸은 -1) */
    public double growth(int i, long now) {
        if (plot[i] < 0) return -1;
        return Math.max(0, Math.min(1, (now - planted[i]) / (double) growMs(plot[i])));
    }

    /** 0 씨앗, 1 싹, 2 잎, 3 다 익음 (빈 칸 -1) */
    public int stage(int i, long now) {
        double g = growth(i, now);
        if (g < 0) return -1;
        return g >= 1 ? 3 : g >= 0.55 ? 2 : g >= 0.15 ? 1 : 0;
    }

    public boolean ripe(int i, long now) { return stage(i, now) == 3; }

    /** 익을 때까지 남은 밀리초 */
    public long left(int i, long now) {
        if (plot[i] < 0) return 0;
        return Math.max(0, planted[i] + growMs(plot[i]) - now);
    }

    public int barnTotal() {
        int t = 0;
        for (int b : barn) t += b;
        return t;
    }

    public static final int OK = 0, NO_MONEY = 1, BUSY = 2, FULL = 3, LOCKED = 4;

    /** 빈 칸에 지금 고른 씨앗을 심는다 */
    public int plant(int i, long now) {
        if (plot[i] >= 0) return BUSY;
        int c = seed;
        if (!unlocked(c)) return LOCKED;
        if (coins < SEED[c]) return NO_MONEY;
        coins -= SEED[c];
        plot[i] = c;
        planted[i] = now;
        return OK;
    }

    /** 익은 칸을 거둬 창고에 넣는다. 거둔 작물 번호(못 거두면 -1) */
    public int harvest(int i, long now) {
        if (!ripe(i, now)) return -1;
        if (barnTotal() >= BARN_CAP) return -1;
        int c = plot[i];
        barn[c]++;
        xp += XP[c];
        harvested++;
        plot[i] = -1;
        return c;
    }

    /** 창고 작물을 모두 판다 */
    public int sellAll() {
        int got = 0;
        for (int c = 0; c < barn.length; c++) { got += barn[c] * SELL[c]; barn[c] = 0; }
        coins += got;
        return got;
    }

    // ---------- 짐마차 주문 ----------
    /** 아침 6시를 하루의 시작으로 본 날짜 번호 */
    public static int dayKey(long now) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(now - 6 * HOUR);
        return c.get(Calendar.YEAR) * 1000 + c.get(Calendar.DAY_OF_YEAR);
    }

    /** 날이 바뀌었으면 새 주문 3건을 받는다. 바뀌었으면 true */
    public boolean refreshOrders(long now) {
        int k = dayKey(now);
        if (k == orderDay) return false;
        orderDay = k;
        for (int o = 0; o < 3; o++) {
            int top = 0;
            for (int c = 0; c < CROP.length; c++) if (unlocked(c)) top = c;
            int c = o == 0 ? 0 : rnd.nextInt(top + 1);
            int q = c == 2 ? 1 + rnd.nextInt(2) : 2 + rnd.nextInt(4);
            oCrop[o] = c; oQty[o] = q;
            oCoin[o] = (int) Math.round(SELL[c] * q * 1.6);
            oStar[o] = 1 + rnd.nextInt(3);
            oDone[o] = false;
        }
        return true;
    }

    public boolean canDeliver(int o) { return !oDone[o] && barn[oCrop[o]] >= oQty[o]; }

    public boolean deliver(int o) {
        if (!canDeliver(o)) return false;
        barn[oCrop[o]] -= oQty[o];
        coins += oCoin[o];
        stars += oStar[o];
        xp += oQty[o] * XP[oCrop[o]] / 2;
        oDone[o] = true;
        delivered++;
        return true;
    }

    public int ordersLeft() {
        int n = 0;
        for (boolean d : oDone) if (!d) n++;
        return n;
    }

    // ---------- 동물 일꾼 ----------
    /** 고양이: 익은 칸을 알아서 거둔다 (창고가 차면 멈춘다). 거둔 수 */
    public int catWork(long now) {
        if (!cat()) return 0;
        int n = 0;
        for (int i = 0; i < PLOTS; i++) if (ripe(i, now) && harvest(i, now) >= 0) { n++; catHarvested++; }
        return n;
    }

    // ---------- 켤 때 정산·요약 ----------
    /**
     * 안 보던 동안 일어난 일을 정리하고 한 줄 요약을 만든다. 성장은 시계로 이미 돼 있으니, 여기서는
     * 고양이 수확·새 주문만 처리한다. 10분 미만이면 요약 없이 넘어간다.
     */
    public String catchUp(long now) {
        long away = lastSeen == 0 ? 0 : now - lastSeen;
        int[] before = barn.clone();
        int ripeBefore = 0;
        for (int i = 0; i < PLOTS; i++) if (ripe(i, now)) ripeBefore++;
        int byCat = catWork(now);
        boolean newOrders = refreshOrders(now);
        lastSeen = now;
        if (away < 10 * MIN) return recap = null;
        StringBuilder sb = new StringBuilder();
        sb.append(awayText(away)).append(" 동안 ");
        if (byCat > 0) {
            sb.append("고양이가 ");
            boolean first = true;
            for (int c = 0; c < CROP.length; c++) {
                int d = barn[c] - before[c];
                if (d <= 0) continue;
                if (!first) sb.append(", ");
                sb.append(CROP[c]).append(' ').append(d);
                first = false;
            }
            sb.append(" 거뒀어요");
        } else if (ripeBefore > 0) sb.append(CROP[firstRipe(now)]).append(" 포함 ").append(ripeBefore).append("칸이 익었어요");
        else if (anyPlanted()) sb.append("밭이 쑥쑥 자랐어요");
        else sb.append("마당이 조용했어요");
        if (newOrders) sb.append(" · 짐마차 주문 3건");
        return recap = sb.toString();
    }

    private int firstRipe(long now) {
        for (int i = 0; i < PLOTS; i++) if (ripe(i, now)) return plot[i];
        return 0;
    }

    public boolean anyPlanted() {
        for (int p : plot) if (p >= 0) return true;
        return false;
    }

    public static String awayText(long ms) {
        long m = ms / MIN;
        if (m < 60) return m + "분";
        long h = m / 60;
        return h < 24 ? h + "시간" : (h / 24) + "일";
    }

    public static String leftText(long ms) {
        long m = (ms + MIN - 1) / MIN;
        if (m < 60) return m + "분";
        return (m / 60) + "시간" + (m % 60 > 0 ? " " + (m % 60) + "분" : "");
    }

    /** 위쪽 막대·위젯에 쓰는 한 줄 */
    public String status(long now) {
        int ripe = 0, soonest = -1;
        for (int i = 0; i < PLOTS; i++) {
            if (ripe(i, now)) ripe++;
            else if (plot[i] >= 0 && (soonest < 0 || left(i, now) < left(soonest, now))) soonest = i;
        }
        String a;
        if (ripe > 0) a = ripe + "칸 익었어요";
        else if (soonest >= 0) a = CROP[plot[soonest]] + " " + leftText(left(soonest, now)) + " 뒤";
        else a = "빈 밭을 톡 해서 심어요";
        return a + " · 주문 " + (3 - ordersLeft()) + "/3";
    }

    // ---------- 저장 ----------
    public String save() {
        StringBuilder sb = new StringBuilder("y1");
        sb.append('|').append(coins).append('|').append(xp).append('|').append(stars).append('|').append(seed)
                .append('|').append(orderDay).append('|').append(lastSeen)
                .append('|').append(harvested).append('|').append(catHarvested).append('|').append(delivered);
        for (int i = 0; i < PLOTS; i++) sb.append('|').append(plot[i]).append(',').append(planted[i]);
        for (int c = 0; c < barn.length; c++) sb.append('|').append(barn[c]);
        for (int o = 0; o < 3; o++)
            sb.append('|').append(oCrop[o]).append(',').append(oQty[o]).append(',').append(oCoin[o]).append(',').append(oStar[o]).append(',').append(oDone[o] ? 1 : 0);
        return sb.toString();
    }

    public static Farm load(String s) {
        Farm f = new Farm();
        if (s == null || !s.startsWith("y1|")) return f;
        try {
            String[] a = s.split("\\|");
            int k = 1;
            f.coins = Integer.parseInt(a[k++]); f.xp = Integer.parseInt(a[k++]); f.stars = Integer.parseInt(a[k++]);
            f.seed = Integer.parseInt(a[k++]); f.orderDay = Integer.parseInt(a[k++]); f.lastSeen = Long.parseLong(a[k++]);
            f.harvested = Integer.parseInt(a[k++]); f.catHarvested = Integer.parseInt(a[k++]); f.delivered = Integer.parseInt(a[k++]);
            for (int i = 0; i < PLOTS; i++) {
                String[] p = a[k++].split(",");
                f.plot[i] = Integer.parseInt(p[0]); f.planted[i] = Long.parseLong(p[1]);
            }
            for (int c = 0; c < f.barn.length; c++) f.barn[c] = Integer.parseInt(a[k++]);
            for (int o = 0; o < 3; o++) {
                String[] p = a[k++].split(",");
                f.oCrop[o] = Integer.parseInt(p[0]); f.oQty[o] = Integer.parseInt(p[1]); f.oCoin[o] = Integer.parseInt(p[2]);
                f.oStar[o] = Integer.parseInt(p[3]); f.oDone[o] = p[4].equals("1");
            }
        } catch (RuntimeException e) {
            return new Farm();
        }
        return f;
    }

    @Override public String toString() {
        return String.format(Locale.ROOT, "Lv%d coins=%d xp=%d barn=%d", level(), coins, xp, barnTotal());
    }
}
