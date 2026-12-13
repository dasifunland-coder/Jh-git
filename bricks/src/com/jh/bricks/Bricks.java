package com.jh.bricks;

/**
 * "벽지 벗기기" 진행 상태(순수 자바 → 단위 테스트·밸런스 시뮬 가능).
 *
 * 고리: 종이공이 벽지 칸을 찢음 → 종이 조각(재화) → 앱에서 공 수·힘·속도 올리기.
 * 칸을 정해진 수만큼 찢으면 그 겹이 통째로 벗겨지고 밑의 옛 벽지(다음 겹)가 판이 된다. 겹이 깊을수록 칸이 질기고 조각을 더 준다.
 * 오프라인: 보이는 동안 번 속도(rate)의 50%, 최대 8시간. 저장은 한 줄 문자열(key=value;...).
 */
public final class Bricks {
    /** 겹 무늬 9종을 돌려 쓴다(깊이 숫자는 계속 오름). 벽돌이 맨 밑 */
    public static final String[] PATTERN = {"꽃무늬 벽지", "민트 줄무늬", "옛날 신문지", "버터 체크", "물방울 땡땡이",
            "모눈종이", "넝쿨 잎", "구름 하늘", "빨간 벽돌"};
    public static final int PATTERNS = PATTERN.length;
    public static final double OFFLINE_SHARE = 0.5;
    public static final long OFFLINE_MAX_MS = 8L * 3600_000L;
    public static final int MAX_BALL_LVL = 24, MAX_SPD_LVL = 15;
    /** 강화: +7까지 늘 성공(idlewarrior SAFE_ENH 방식에서 실패 구간은 뺌) */
    public static final int ENH_MAX = 7;
    /** 공 종류: 0 종이공 1 종이학(관통) 2 딱지(묵직) 3 종이별(갈라짐) */
    public static final int BALL = 0, CRANE = 1, DDAKJI = 2, STAR = 3, KINDS = 4;
    public static final String[] KIND_NAME = {"종이공", "종이학", "딱지", "종이별"};
    public static final String[] KIND_INFO = {"구겨진 종이공", "찢은 칸을 뚫고 지나가요(받을 때마다 3칸)", "느리지만 힘이 세요(×2.4)", "칸을 찢으면 작은 별 둘로 갈라져요"};
    /** 종류를 펴려면 내려가 본 겹(bestLayer)과 조각 */
    static final int[] KIND_NEED = {0, 3, 8, 13};
    static final long[] KIND_COST = {0, 400, 6_000, 60_000};

    public double scraps;
    /** 지금 겹(0부터) */
    public int layer;
    /** 이번 겹에서 찢은 칸 수 */
    public int torn;
    public int ballLvl, powLvl, spdLvl;
    public int bestLayer;
    /** 강화 단계: 종이공(힘), 종이배(넓이·조각) */
    public int ballEnh, boatEnh;
    /** 편 공 종류(비트) */
    public int kinds = 1;
    /** 도감: 끝까지 벗겨 본 무늬(비트), 찢은 낙서 대장 수 */
    public int seen;
    public int bossDown;
    /** 도감 날짜: 무늬를 처음 끝까지 벗긴 날(에포크 일, 0=아직), 10겹마다 기념 도장 받은 날 */
    public final int[] seenDay = new int[PATTERNS];
    public final java.util.List<Integer> stampDay = new java.util.ArrayList<>();
    /** 다녀오셨어요 쪽지: 지난 쪽지 때 겹. 이번 쪽지가 보여 줄 벗긴 겹 범위(저장 안 함) */
    public int recapLayer = -1;
    public int recapFrom, recapTo;
    /** 시험용으로 날짜를 고정할 때(0이면 지금) */
    static long clock;

    static int today() {
        long ms = clock > 0 ? clock : System.currentTimeMillis();
        return (int) Math.floorDiv(ms + 9 * 3600_000L, 86_400_000L); // 한국 시간 기준 날
    }

    /** 에포크 일 → "12.13" */
    public static String day(int d) {
        java.util.Calendar c = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"));
        c.setTimeInMillis(d * 86_400_000L);
        return (c.get(java.util.Calendar.MONTH) + 1) + "." + c.get(java.util.Calendar.DAY_OF_MONTH);
    }

    /** 10겹마다 기념 도장 수 */
    public int stamps() { return stampDay.size(); }
    /** 낙서 대장 남은 체력(없으면 -1) */
    public double bossHp = -1;
    /** 보이는 동안 초당 번 조각(지수 평균) — 오프라인 정산용 */
    public double rate;
    public long lastSeen;

    public static int pattern(int layer) { return Math.floorMod(layer, PATTERNS); }
    public String boardName() { return "판 " + (Math.min(board, boards(layer) - 1) + 1) + "/" + boards(layer); }

    public static String layerName(int layer) { return (layer + 1) + "겹째 · " + (isBoss(layer) ? "크레용 낙서 대장" : PATTERN[pattern(layer)]); }

    /** 10겹째, 20겹째…: 낙서 대장 겹 */
    public static boolean isBoss(int layer) { return layer % 10 == 9; }
    /** 낙서 대장 체력: 큰 과녁이라 모든 공이 계속 맞힘 → 시뮬(BalanceSim)로 싸움이 30초~2분쯤 되게 맞춤 */
    public static double bossHp(int layer) { return cellHp(layer) * bossBase(layer) * 2.2 * Math.pow(0.97, Math.max(0, layer - 40)); }
    /** 쓰러뜨리면 받는 조각: 보통 겹 하나의 1.5배 */
    public static double bossValue(int layer) { return cellValue(layer) * bossBase(layer) * 1.5; }
    /** 대장 체력·보상 기준 칸 수(v9에서 시뮬로 맞춘 값 그대로) */
    static int bossBase(int layer) { return 112 + 12 * Math.min(layer, 24); }

    /** 겹 하나를 벗기려면 찢어야 할 칸 수 */
    /** v9 '더 많이 부수기': 칸은 절반으로 무르게, 성기면 대열이 빨리 내려오고, 남은 힘으로 뚫고 지나감 → 찢는 칸이 약 4~5배. 그만큼 겹당 칸 4배·칸 값 1/4로 겹 진행·벌이는 전과 비슷하게(BalanceSim) */
    public static int quota(int layer) {
        int n = 0;
        for (int b = 0; b < boards(layer); b++) n += shapeCount(layer, b);
        return n;
    }

    // ── v10 스테이지: 겹 하나 = 판 여러 장. 판마다 띠를 꽉 채운 칸이 한 번에 깔린다(모양은 무늬·판마다 다름) ──
    public static final int BOARD_ROWS = 6;
    /** 판 모양 이름과 6줄×7칸 그림(#=칸) */
    public static final String[] SHAPE_NAME = {"꽉 찬 판", "물결", "하트", "계단", "다이아", "아치", "체크"};
    static final String[][] SHAPE = {
            {"#######", "#######", "#######", "#######", "#######", "#######"},
            {".#...#.", "###.###", "#######", "#######", "#######", ".#####."},
            {".##.##.", "#######", "#######", ".#####.", "..###..", "...#..."},
            {"#######", "#######", "######.", "#####..", "####...", "###...."},
            {"...#...", "..###..", ".#####.", "#######", ".#####.", "..###.."},
            {"#######", "#######", "#######", "##...##", "##...##", "##...##"},
            {"#######", "#.#.#.#", "#######", ".#.#.#.", "#######", "#######"}};
    /** 이번 겹에서 몇 번째 판(0부터) */
    public int board;

    /** 겹 하나의 판 수: 처음 4장, 깊어질수록 늘어 최대 19장(BalanceSim으로 v9 진행 속도에 맞춤) */
    public static int boards(int layer) { return 4 + Math.min(layer, 45) / 3; }
    /** 겹·판 → 모양 번호. 첫 판은 늘 꽉 찬 판, 그다음은 무늬마다 다른 차례 */
    public static int shape(int layer, int board) {
        if (board == 0) return 0;
        return 1 + Math.floorMod(pattern(layer) * 2 + board * 3 + layer / PATTERNS, SHAPE.length - 1);
    }
    /** 이 판의 row줄 col칸에 칸이 있나. 계단은 판마다 좌우를 뒤집음 */
    public static boolean cellAt(int layer, int board, int row, int col) {
        int sh = shape(layer, board);
        int c = sh == 3 && (board % 2 == 1) ? 6 - col : col;
        return SHAPE[sh][row].charAt(c) == '#';
    }
    public static int shapeCount(int layer, int board) {
        int sh = shape(layer, board), n = 0;
        for (String r : SHAPE[sh]) for (int i = 0; i < r.length(); i++) if (r.charAt(i) == '#') n++;
        return n;
    }
    /** 이 판 앞까지 찢었어야 할 칸 수 */
    public static int tornBefore(int layer, int board) {
        int n = 0;
        for (int b = 0; b < board; b++) n += shapeCount(layer, b);
        return n;
    }
    /** 칸 하나의 질김(보통 칸) */
    public static double cellHp(int layer) { return Math.pow(1.17, layer); }
    /** 칸 하나가 주는 껍질(보통 칸) */
    public static double cellValue(int layer) { return 0.12 * Math.pow(1.15, layer) * (1 + 1.2 * Math.max(0, 1 - layer / 20.0)); }

    public int balls() { return 1 + ballLvl; }
    /** 종이공 강화 배율 */
    public double enhPower() { return 1 + 0.15 * ballEnh; }
    /** 종이배 강화: 넓이 배율, 조각 배율 */
    public float boatWide() { return 1 + 0.07f * boatEnh; }
    public double boatGain() { return 1 + 0.06 * boatEnh; }
    /** 0 종이공 1 종이배. 최대면 -1 */
    public long enhCost(int which) {
        int e = which == 0 ? ballEnh : boatEnh;
        return e >= ENH_MAX ? -1 : (long) Math.ceil((which == 0 ? 150 : 220) * Math.pow(6, e));
    }
    public boolean enhance(int which) {
        long cost = enhCost(which);
        if (cost < 0 || scraps < cost) return false;
        scraps -= cost;
        if (which == 0) ballEnh++; else boatEnh++;
        return true;
    }
    public boolean hasKind(int k) { return (kinds & (1 << k)) != 0; }
    /** 펼 수 있는 깊이에 왔나 */
    public boolean kindOpen(int k) { return bestLayer >= KIND_NEED[k]; }
    public static int kindNeed(int k) { return KIND_NEED[k]; }
    public static long kindCost(int k) { return KIND_COST[k]; }
    public boolean unlock(int k) {
        if (hasKind(k) || !kindOpen(k) || scraps < KIND_COST[k]) return false;
        scraps -= KIND_COST[k];
        kinds |= 1 << k;
        return true;
    }
    /** i번째 영구 공의 종류: 첫 공은 종이공, 그다음부터 편 종류를 차례로 돌림 */
    public int ballKind(int i) {
        int n = 0;
        int[] list = new int[KINDS];
        for (int k = 1; k < KINDS; k++) if (hasKind(k)) list[n++] = k;
        if (i == 0 || n == 0) return BALL;
        int j = (i - 1) % (n + 1);
        return j < n ? list[j] : BALL;
    }
    public boolean seenPattern(int p) { return (seen & (1 << p)) != 0; }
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
        if (isBoss(layer)) bossDown++;
        else {
            int p = pattern(layer);
            if ((seen & (1 << p)) == 0 || seenDay[p] == 0) seenDay[p] = today();
            seen |= 1 << p;
        }
        layer++;
        // 10겹째를 처음 넘을 때마다 기념 도장
        while (stampDay.size() < layer / 10) stampDay.add(today());
        torn = 0;
        board = 0;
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
        // 쪽지에 지난 쪽지 뒤로 벗긴 겹을 붙임
        recapFrom = recapLayer < 0 ? layer : Math.min(recapLayer, layer);
        recapTo = layer;
        recapLayer = layer;
        return away(ms) + " 동안 벽지 껍질 " + fmt(gain) + "장을 모았어요";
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
        return "v=1;scraps=" + scraps + ";layer=" + layer + ";torn=" + torn + ";sb=" + board + ";ball=" + ballLvl + ";pow=" + powLvl
                + ";spd=" + spdLvl  + ";best=" + bestLayer + ";boss=" + bossHp
                + ";be=" + ballEnh + ";we=" + boatEnh + ";kinds=" + kinds + ";dex=" + seen + ";bd=" + bossDown + ";da=" + join(seenDay) + ";st=" + join(stampDay) + ";rl=" + recapLayer + ";rate=" + rate + ";seen=" + lastSeen;
    }

    private static String join(int[] a) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < a.length; i++) { if (i > 0) sb.append(','); sb.append(a[i]); }
        return sb.toString();
    }

    private static String join(java.util.List<Integer> a) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < a.size(); i++) { if (i > 0) sb.append(','); sb.append(a.get(i)); }
        return sb.toString();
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
                    case "sb": b.board = Math.max(0, Integer.parseInt(v)); break;
                    case "ball": b.ballLvl = Math.min(MAX_BALL_LVL, Integer.parseInt(v)); break;
                    case "pow": b.powLvl = Integer.parseInt(v); break;
                    case "spd": b.spdLvl = Math.min(MAX_SPD_LVL, Integer.parseInt(v)); break;
                    case "best": b.bestLayer = Integer.parseInt(v); break;
                    case "boss": b.bossHp = Double.parseDouble(v); break;
                    case "rate": b.rate = Double.parseDouble(v); break;
                    case "be": b.ballEnh = Math.max(0, Math.min(ENH_MAX, Integer.parseInt(v))); break;
                    case "we": b.boatEnh = Math.max(0, Math.min(ENH_MAX, Integer.parseInt(v))); break;
                    case "kinds": b.kinds = Integer.parseInt(v) | 1; break;
                    case "dex": b.seen = Integer.parseInt(v); break;
                    case "bd": b.bossDown = Integer.parseInt(v); break;
                    case "da": { String[] a = v.split(","); for (int i = 0; i < Math.min(a.length, PATTERNS); i++) if (!a[i].isEmpty()) b.seenDay[i] = Integer.parseInt(a[i]); break; }
                    case "st": for (String x : v.split(",")) if (!x.isEmpty()) b.stampDay.add(Integer.parseInt(x)); break;
                    case "rl": b.recapLayer = Integer.parseInt(v); break;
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
