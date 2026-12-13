package com.jh.bricks;

/**
 * "벽지 벗기기" 진행 상태(순수 자바 → 단위 테스트·밸런스 시뮬 가능).
 *
 * 고리: 종이공이 벽지 칸을 찢음 → 종이 조각(재화) → 앱에서 공 수·힘·속도 올리기.
 * 칸을 정해진 수만큼 찢으면 그 겹이 통째로 벗겨지고 밑의 옛 벽지(다음 겹)가 판이 된다. 겹이 깊을수록 칸이 질기고 조각을 더 준다.
 * 오프라인: 보이는 동안 번 속도(rate)의 50%, 최대 8시간. 저장은 한 줄 문자열(key=value;...).
 */
public final class Bricks {
    /** 겹 무늬 5종을 돌려 쓴다(깊이 숫자는 계속 오름) */
    public static final String[] PATTERN = {"꽃무늬 벽지", "민트 줄무늬", "옛날 신문지", "버터 체크", "빨간 벽돌"};
    public static final int PATTERNS = PATTERN.length;
    public static final double OFFLINE_SHARE = 0.5;
    public static final long OFFLINE_MAX_MS = 8L * 3600_000L;
    public static final int MAX_BALL_LVL = 24, MAX_SPD_LVL = 15;

    public double scraps;
    /** 지금 겹(0부터) */
    public int layer;
    /** 이번 겹에서 찢은 칸 수 */
    public int torn;
    public int ballLvl, powLvl, spdLvl;
    public int bestLayer;
    /** 낙서 대장 남은 체력(없으면 -1) */
    public double bossHp = -1;
    /** 보이는 동안 초당 번 조각(지수 평균) — 오프라인 정산용 */
    public double rate;
    public long lastSeen;

    public static int pattern(int layer) { return Math.floorMod(layer, PATTERNS); }
    public static String layerName(int layer) { return (layer + 1) + "겹째 · " + (isBoss(layer) ? "크레용 낙서 대장" : PATTERN[pattern(layer)]); }

    /** 10겹째, 20겹째…: 낙서 대장 겹 */
    public static boolean isBoss(int layer) { return layer % 10 == 9; }
    /** 낙서 대장 체력: 보통 겹을 절반쯤 찢는 만큼 */
    public static double bossHp(int layer) { return cellHp(layer) * quota(layer) * 0.5; }
    /** 쓰러뜨리면 받는 조각: 보통 겹 하나의 1.5배 */
    public static double bossValue(int layer) { return cellValue(layer) * quota(layer) * 1.5; }

    /** 겹 하나를 벗기려면 찢어야 할 칸 수 */
    public static int quota(int layer) { return 28 + 3 * Math.min(layer, 24); }
    /** 칸 하나의 질김(보통 칸) */
    public static double cellHp(int layer) { return 2 * Math.pow(1.17, layer); }
    /** 칸 하나가 주는 조각(보통 칸) */
    public static double cellValue(int layer) { return Math.pow(1.15, layer); }

    public int balls() { return 1 + ballLvl; }
    public double power() { return Math.pow(1.25, powLvl); }
    public float speedMul() { return 1f + 0.06f * spdLvl; }

    public long ballCost() { return ballLvl >= MAX_BALL_LVL ? -1 : (long) Math.ceil(30 * Math.pow(2.05, ballLvl)); }
    public long powCost() { return (long) Math.ceil(10 * Math.pow(1.42, powLvl)); }
    public long spdCost() { return spdLvl >= MAX_SPD_LVL ? -1 : (long) Math.ceil(20 * Math.pow(1.75, spdLvl)); }

    /** 0 공 수, 1 힘, 2 속도. 사면 true */
    public boolean buy(int which) {
        long cost = which == 0 ? ballCost() : which == 1 ? powCost() : spdCost();
        if (cost < 0 || scraps < cost) return false;
        scraps -= cost;
        if (which == 0) ballLvl++;
        else if (which == 1) powLvl++;
        else spdLvl++;
        return true;
    }

    /** 칸 하나를 찢었음. 겹을 다 벗겼으면 true */
    boolean tore(double value) {
        scraps += value;
        torn++;
        return torn >= quota(layer);
    }

    void nextLayer() {
        layer++;
        torn = 0;
        bestLayer = Math.max(bestLayer, layer);
    }

    /** 대열이 바닥 선에 닿음: 이번 겹 진행을 조금 되돌린다(약한 벌칙) */
    void pushback(int cells) { torn = Math.max(0, torn - cells); }

    /** 보이는 동안 dt초에 earned를 벌었음 → rate 지수 평균(약 30초) */
    void observe(double earned, double dt) {
        if (dt <= 0) return;
        double k = Math.min(1, dt / 30.0);
        rate += (earned / dt - rate) * k;
    }

    /** 켤 때 오프라인 정산. 요약 한 줄(없으면 null) */
    public String catchUp(long now) {
        if (lastSeen <= 0 || now <= lastSeen) { lastSeen = now; return null; }
        long ms = Math.min(OFFLINE_MAX_MS, now - lastSeen);
        lastSeen = now;
        double gain = rate * (ms / 1000.0) * OFFLINE_SHARE;
        if (gain < 1 || ms < 60_000) return null;
        scraps += gain;
        return away(ms) + " 동안 종이 조각 " + fmt(gain) + "개를 모았어요";
    }

    static String away(long ms) {
        long min = ms / 60_000;
        if (min < 60) return min + "분";
        long hr = min / 60;
        return min % 60 == 0 || hr >= 4 ? hr + "시간" : hr + "시간 " + (min % 60) + "분";
    }

    public static String fmt(double v) {
        if (v < 10_000) return String.valueOf((long) Math.floor(v));
        String[] u = {"만", "억", "조", "경"};
        double x = v;
        int i = -1;
        while (x >= 10_000 && i < u.length - 1) { x /= 10_000; i++; }
        String s = x >= 100 ? String.valueOf((long) x) : String.format(java.util.Locale.US, "%.1f", Math.floor(x * 10) / 10);
        if (s.endsWith(".0")) s = s.substring(0, s.length() - 2);
        return s + u[i];
    }

    public String save() {
        return "v=1;scraps=" + scraps + ";layer=" + layer + ";torn=" + torn + ";ball=" + ballLvl + ";pow=" + powLvl
                + ";spd=" + spdLvl  + ";best=" + bestLayer + ";boss=" + bossHp + ";rate=" + rate + ";seen=" + lastSeen;
    }

    public static Bricks load(String s) {
        Bricks b = new Bricks();
        if (s == null) return b;
        for (String kv : s.split(";")) {
            int e = kv.indexOf('=');
            if (e < 0) continue;
            String k = kv.substring(0, e), v = kv.substring(e + 1);
            try {
                switch (k) {
                    case "scraps": b.scraps = Double.parseDouble(v); break;
                    case "layer": b.layer = Integer.parseInt(v); break;
                    case "torn": b.torn = Integer.parseInt(v); break;
                    case "ball": b.ballLvl = Math.min(MAX_BALL_LVL, Integer.parseInt(v)); break;
                    case "pow": b.powLvl = Integer.parseInt(v); break;
                    case "spd": b.spdLvl = Math.min(MAX_SPD_LVL, Integer.parseInt(v)); break;
                    case "best": b.bestLayer = Integer.parseInt(v); break;
                    case "boss": b.bossHp = Double.parseDouble(v); break;
                    case "rate": b.rate = Double.parseDouble(v); break;
                    case "seen": b.lastSeen = Long.parseLong(v); break;
                    default: break;
                }
            } catch (NumberFormatException ignored) { }
        }
        if (!(b.scraps >= 0) || Double.isInfinite(b.scraps)) b.scraps = 0;
        if (!(b.rate >= 0) || Double.isInfinite(b.rate)) b.rate = 0;
        return b;
    }
}
