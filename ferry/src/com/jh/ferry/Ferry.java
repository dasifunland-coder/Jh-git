package com.jh.ferry;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.TreeSet;

/**
 * 종이배 나루 규칙과 진행(순수 자바, 기획 reef/FERRY_PLAN.md).
 *  - 접기 판: 칸마다 배 한 척을 접는다(보일 때 FOLD_SEC초/척, 꺼진 동안 절반 속도)
 *  - 다 접힌 배는 강에 보이는 나가는 배가 RIVER_MAX척 미만이면 스스로 강에 내려간다(동시 항해 SAIL_MAX척까지)
 *  - 강: 오른쪽에서 들어와 왼쪽으로 흘러 약 CROSS_SEC초에 화면을 건너고, 왼쪽 끝에서 항해(실시간 15·40·90분)를 시작한다
 *  - 항해가 끝나면 왼쪽 끝에서 다시 들어와 나루에 닿는다 = 귀항: 짐(물결표) + 가끔 쪽지
 *  - 빈 곳 톡 = 입김 물결: 반경 안 강 위 배가 BOOST_SEC초 동안 2배 빠르기, 콤보 12마다 순풍
 *  - 꺼져 있던 시간은 켤 때 절반 속도로 최대 8시간 정산. 자는 동안엔 칸마다 두 척까지만 새로 접는다
 * 배 모양은 전부 유전자(Gene) 숫자 하나에서 나온다.
 * 종이 조각용 누적 숫자: {@link #homecomings}, {@link #kinds()}, {@link #notes()} (줄지 않음).
 */
public final class Ferry {
    public static final int COMBO_RELEASE = 12, SLOT_START = 2, SLOT_MAX = 6, RIVER_MAX = 5, SAIL_MAX = 12, NOTE_COUNT = 24;
    static final double COMBO_GAP = 1.6, OFFLINE_RATE = 0.5, OFFLINE_MAX_H = 8;
    static final double FOLD_SEC = 240, CROSS_SEC = 90, RETURN_SEC = 14, BOOST_SEC = 3, WIND_CUT = 120, NOTE_CHANCE = 0.08;
    /** 크기별 항해 시간(초)·짐 */
    /** 한 번 자는 동안 칸마다 새로 접는 배 수 */
    static final int SLEEP_SHEETS = 2;
    private int sleepSheets;
    static final double[] VOYAGE = {15 * 60, 40 * 60, 90 * 60};
    static final int[] CARGO = {3, 8, 20};
    /** 나루 키우기 값(물결표) */
    public static final int[] SLOT_COST = {30, 80, 200, 500};
    public static final int BRIDGE_COST = 150, FLAGPOLE_COST = 120, LIGHTHOUSE_COST = 300;
    public static final int[] BOX_COST = {60, 180, 400};
    /** 색종이 상자 단계별 색 수(기획 '4 → 8 → 12'를 상자 세 번에 나눔) */
    static final int[] BOX_COLORS = {4, 6, 9, 12};

    // ───────────────────────────── 배 유전자

    /** 배 유전자: 뱃머리 2비트 · 돛 3비트(%5) · 깃발 2비트 · 무늬 3비트(%6) · 색 4비트(%12) · 크기 2비트(%3) */
    public static final class Gene {
        public static final String[] BOWS = {"뾰족", "둥근", "두 갈래", "오리 머리"};
        public static final String[] SAILS = {"돛 없는", "삼각돛", "네모돛", "두 장 돛", "학 날개"};
        public static final String[] FLAGS = {"", "세모 깃발", "제비꼬리 깃발", "별 깃발"};
        public static final String[] PATTERNS = {"", "줄무늬", "점무늬", "체크무늬", "물결무늬", "별 조각"};
        public static final String[] COLORS = {"하늘색", "분홍색", "레몬색", "민트색", "살구색", "라벤더색", "하얀", "복숭아색", "연두색", "남색", "다홍색", "금빛"};
        public static final String[] SIZES = {"작은", "", "큰"};
        public static final int SMALL = 0, NORMAL = 1, BIG = 2;
        public final int v;

        public Gene(int v) { this.v = v & 0xFFFF; }

        public static Gene of(int bow, int sail, int flag, int pattern, int color, int size) {
            return new Gene(bow | sail << 2 | flag << 5 | pattern << 7 | color << 10 | size << 14);
        }

        public int bow() { return v & 3; }
        public int sail() { return ((v >> 2) & 7) % 5; }
        public int flag() { return (v >> 5) & 3; }
        public int pattern() { return ((v >> 7) & 7) % 6; }
        public int color() { return ((v >> 10) & 15) % 12; }
        public int size() { return ((v >> 14) & 3) % 3; }

        /** 선단 일지에서 같은 종으로 보는 값(뱃머리·돛·깃발·무늬·색, 크기 뺌) */
        public int kind() { return bow() | sail() << 2 | flag() << 5 | pattern() << 7 | color() << 10; }

        /** 예: "점무늬 하늘색 학 날개 배", "큰 레몬색 삼각돛 배" */
        public String name() {
            StringBuilder s = new StringBuilder();
            if (!SIZES[size()].isEmpty()) s.append(SIZES[size()]).append(' ');
            if (!PATTERNS[pattern()].isEmpty()) s.append(PATTERNS[pattern()]).append(' ');
            s.append(COLORS[color()]).append(' ');
            s.append(sail() == 4 ? "학 날개" : SAILS[sail()]).append(" 배");
            return s.toString();
        }

        /** 접는 법(배 톡 쪽지에 쓰는 한 줄) */
        public String recipe() {
            StringBuilder s = new StringBuilder(BOWS[bow()]).append(" 뱃머리 · ").append(SAILS[sail()]);
            if (flag() > 0) s.append(" · ").append(FLAGS[flag()]);
            return s.toString();
        }
    }

    // ───────────────────────────── 쪽지 24장: 0~11 접는 법, 12~19 그림 메모, 20~23 지도장이 쪽지

    /** 접는 법 레시피가 처음 여는 성질: {성질(0 뱃머리·1 돛·2 깃발·3 무늬), 값} */
    static final int[][] RECIPE = {{0, 2}, {0, 3}, {1, 2}, {1, 3}, {1, 4}, {2, 2}, {2, 3}, {3, 1}, {3, 2}, {3, 3}, {3, 4}, {3, 5}};
    public static final String[] NOTE_TITLES = {
            "두 갈래 뱃머리 접는 법", "오리 머리 뱃머리 접는 법", "네모돛 접는 법", "두 장 돛 접는 법", "학 날개 돛 접는 법",
            "제비꼬리 깃발 접는 법", "별 깃발 접는 법", "줄무늬 긋는 법", "점무늬 찍는 법", "체크무늬 긋는 법", "물결무늬 긋는 법", "별 조각 붙이는 법",
            "물고기 그림", "꽃 그림", "인형 그림", "별 그림", "거북 그림", "다락 창 그림", "눈송이 그림", "숲 그림",
            "창문을 조금 열어 둘게", "오늘 밤엔 강을 건너는 이야기", "매듭은 반쪽만, 풀기 쉽게", "다음 벽에서도 잘 지내"};
    /** 쪽지 본문(기획 8절 초안을 늘림). 접는 법은 본문 뒤에 '이제 ~이 나와요'를 화면이 덧붙인다 */
    public static final String[] NOTE_BODY = {
            "뱃머리 끝을 반으로 갈라 한 번 더 접어요. 물을 두 갈래로 가르며 나아가요.",
            "뱃머리를 안으로 접어 넣었다가 살짝 빼면 오리 부리가 돼요. 꽥 소리는 안 나요.",
            "돛을 세모 대신 네모로 펴요. 바람을 넓게 안아요.",
            "작은 돛을 큰 돛 앞에 하나 더 겹쳐 세워요. 순풍이 불면 둘이 같이 부풀어요.",
            "종이학 날개 접기를 돛대에 그대로 옮겨요. 나루지기가 제일 좋아하는 돛이에요.",
            "깃발 끝을 가위 없이 접어서 두 갈래로 내요. 제비처럼 팔랑여요.",
            "깃발 한가운데를 다섯 번 접어 별을 내요. 밤에도 잘 보여요.",
            "연필을 눕혀 뱃전에 줄을 쭉 그어요. 손이 떨려도 괜찮아요.",
            "연필 끝으로 콕콕. 점이 고르지 않아야 더 귀여워요.",
            "가로 줄 위에 세로 줄을 겹쳐요. 체크무늬 배는 늘 단정해 보여요.",
            "물결은 물을 보면서 그려요. 강이 대신 그려 줄 때도 있어요.",
            "남은 색종이로 별을 오려 붙여요. 지도장이 책상 밑에 별 조각이 잔뜩 있었대요.",
            "배 옆에 작은 물고기가 그려져 있어요. 비늘마다 점이 하나씩. 바다 쪽 조각에서 본 걸까요?",
            "꽃잎 다섯 장짜리 꽃. 연필 자국 위에 분홍 색연필이 살짝 칠해져 있어요.",
            "실 머리 인형이 손을 흔들어요. 어느 다락방에 사는 아이일까요?",
            "별 하나와, 별을 올려다보는 작은 사람. 아주 높은 곳에서 그린 것 같아요.",
            "느릿느릿 거북 한 마리. 등딱지에 지도 같은 금이 그어져 있어요.",
            "동그란 다락 창 하나. 창틀에 화분이 두 개 놓여 있어요.",
            "눈송이 하나. 가지가 여섯 개인데 하나만 조금 짧아요.",
            "나무 세 그루가 겹쳐 숲이 됐어요. 그 사이로 오솔길이 나 있어요.",
            "배 밑바닥에 연필로 작게 적혀 있었어요. 글씨 끝이 살짝 번져 있어요.",
            "접힌 돛 안쪽에 적혀 있었어요. 뒷면에는 강을 건너는 작은 배 그림.",
            "깃발 끈에 묶여 온 쪽지. 끈은 반쪽 나비매듭으로 묶여 있었어요.",
            "마지막 쪽지는 접히지 않은 채 왔어요. 지도장이 글씨 옆에 작은 손 인사 그림."};
    /** 쪽지 종류: 0 접는 법(0~11) · 1 그림 메모(12~19) · 2 지도장이 쪽지(20~23) */
    public static int noteKind(int i) { return i < 12 ? 0 : i < 20 ? 1 : 2; }
    static final String[] TRAITS = {"뱃머리", "돛", "깃발", "무늬"};

    /** 접는 법 쪽지가 여는 성질 이름(예: "학 날개 돛"). 접는 법이 아니면 null */
    public static String recipeOpens(int i) {
        if (i < 0 || i >= RECIPE.length) return null;
        int t = RECIPE[i][0], v = RECIPE[i][1];
        switch (t) {
            case 0: return Gene.BOWS[v] + " 뱃머리";
            case 1: return v == 4 ? "학 날개 돛" : Gene.SAILS[v];
            case 2: return Gene.FLAGS[v];
            default: return Gene.PATTERNS[v];
        }
    }

    /** 성질마다 열린 값 수 / 전체: {뱃머리, 돛, 깃발, 무늬, 색, 크기} */
    public int[][] openCounts() {
        int[] all = {4, 5, 4, 6, 12, 3};
        int[][] r = new int[6][2];
        for (int t = 0; t < 4; t++) {
            int n = 0;
            for (int v = 0; v < all[t]; v++) if (open(t, v)) n++;
            r[t][0] = t == 2 && !flagpole ? 1 : n;
        }
        r[4][0] = colorsOpen();
        r[5][0] = bridge ? 3 : 2;
        for (int t = 0; t < 6; t++) r[t][1] = all[t];
        return r;
    }

    /** 장면 배경을 다시 그려야 하는 나루 모습(칸·시설) */
    public int look() { return slotLv | boxLv << 3 | (bridge ? 32 : 0) | (flagpole ? 64 : 0) | (lighthouse ? 128 : 0); }

    /** 시험용: 같은 씨앗이면 같은 배·같은 쪽지 */
    void reseed(long s) { seed = s; rnd = new Random(s); }

    // ───────────────────────────── 배

    public static final class Boat {
        public Gene gene;
        /** 접기 판: 접힌 정도 0~1 */
        public double fold;
        /** 강: x(0 왼쪽 끝 ~ 1 오른쪽 끝, 화면 밖 -0.1~1.1), 레인 0~2, 입김 남은 시간 */
        public double x, boost;
        public int lane;
        /** 항해: 남은 초 */
        public double left;
        /** 선물 배(금색 띠, v3) */
        public boolean gift;

        Boat(Gene g) { gene = g; }
    }

    public final List<Boat> board = new ArrayList<>();      // 접기 판
    public final List<Boat> river = new ArrayList<>();      // 강을 내려가는 배(오른쪽→왼쪽)
    public final List<Boat> voyage = new ArrayList<>();     // 화면 밖 항해 중
    public final List<Boat> back = new ArrayList<>();       // 돌아오는 배(왼쪽 끝 → 나루)
    public final TreeSet<Integer> book = new TreeSet<>();
    /** 받은 쪽지(비트 24개) */
    public int noteBits;
    /** 물결표(게임 안 재화) */
    public double marks;
    /** 누적 귀항 수(종이 조각용, 줄지 않음) */
    public long homecomings;
    public long lastSeen;
    /** 나루 키우기 */
    public int slotLv, boxLv;
    public boolean bridge, flagpole, lighthouse;
    /** 밤이면 등대가 귀항을 10% 빠르게(장면이 시각을 넣어 줌) */
    public boolean night;
    public int combo;
    double comboLeft;
    /** 순풍 남은 시간(돛 활짝 연출) */
    public double wind;
    long seed = 20261213;
    private Random rnd = new Random(seed);
    /** 이번 step의 사건(장면 연출용, 저장 안 함) */
    public final List<Boat> homed = new ArrayList<>(), launched = new ArrayList<>();
    public final List<Integer> newNotes = new ArrayList<>();
    public double lastCargo;

    public Ferry() {
        for (int i = 0; i < SLOT_START; i++) {
            Boat b = new Boat(newGene());
            b.fold = 0.35 + 0.4 * i;
            board.add(b);
        }
    }

    public int slots() { return SLOT_START + slotLv; }
    public int kinds() { return book.size(); }
    public int notes() { return Integer.bitCount(noteBits); }
    public boolean hasNote(int i) { return (noteBits >> i & 1) == 1; }
    public int colorsOpen() { return BOX_COLORS[Math.min(boxLv, 3)]; }
    public int sailing() { return river.size() + voyage.size() + back.size(); }

    // ───────────────────────────── 열린 성질 안에서 새 배

    boolean open(int trait, int val) {
        for (int i = 0; i < RECIPE.length; i++) if (RECIPE[i][0] == trait && RECIPE[i][1] == val) return hasNote(i);
        return trait != 2 || (val == 0 || flagpole);   // 레시피가 없는 값은 처음부터(깃발은 깃발대 뒤)
    }

    private int pick(int trait, int n) {
        int[] ok = new int[n];
        int k = 0;
        for (int i = 0; i < n; i++) if (open(trait, i)) ok[k++] = i;
        return ok[rnd.nextInt(k)];
    }

    Gene newGene() {
        int bow = pick(0, 4), sail = pick(1, 5), flag = flagpole ? pick(2, 4) : 0, pat = pick(3, 6);
        int col = rnd.nextInt(colorsOpen());
        float s = rnd.nextFloat();
        int size = bridge && s < 0.15f ? Gene.BIG : s < 0.55f ? Gene.SMALL : Gene.NORMAL;
        return Gene.of(bow, sail, flag, pat, col, size);
    }

    // ───────────────────────────── 시간

    public void step(double dt) {
        homed.clear();
        launched.clear();
        newNotes.clear();
        advance(dt, 1, true);
        if (combo > 0 && (comboLeft -= dt) <= 0) combo = 0;
        if (wind > 0) wind -= dt;
    }

    /** speed 1 = 보일 때, OFFLINE_RATE = 꺼진 동안. visible=false면 강 위 연출을 건너뛴다 */
    private void advance(double dt, double speed, boolean visible) {
        // 접기
        for (Boat b : board) if (b.fold < 1) {
            b.fold = Math.min(1, b.fold + dt * speed / FOLD_SEC);
            if (b.fold >= 1) book.add(b.gene.kind());
        }
        // 출항
        for (int i = 0; i < board.size(); i++) {
            Boat b = board.get(i);
            if (b.fold >= 1 && sailing() < SAIL_MAX && (!visible || river.size() < RIVER_MAX)) {
                board.remove(i--);
                launch(b, visible);
            }
        }
        // 새 종이 올리기. 꺼진 동안은 종이학이 칸마다 SLEEP_SHEETS장까지만 미리 챙겨 둔다(하루 귀항 30~50척 감각, 기획 4절)
        while (board.size() < slots() && (visible || sleepSheets-- > 0)) board.add(new Boat(newGene()));
        // 강 내려가기
        for (int i = 0; i < river.size(); i++) {
            Boat b = river.get(i);
            double v = (b.boost > 0 ? 2 : 1) * (wind > 0 ? 1.5 : 1) / CROSS_SEC;
            b.x -= v * dt;
            if (b.boost > 0) b.boost -= dt;
            if (b.x <= -0.1) { river.remove(i--); sail(b); }
        }
        // 항해
        double vs = speed * (night && lighthouse ? 1.1 : 1);
        for (int i = 0; i < voyage.size(); i++) {
            Boat b = voyage.get(i);
            b.left -= dt * vs;
            if (b.left <= 0) {
                voyage.remove(i--);
                if (visible) { b.x = -0.1; b.boost = 0; back.add(b); } else home(b);
            }
        }
        // 돌아오기(왼쪽 끝 → 나루 x≈0.2)
        for (int i = 0; i < back.size(); i++) {
            Boat b = back.get(i);
            b.x += dt * (b.boost > 0 ? 2 : 1) * 0.3 / RETURN_SEC;
            if (b.boost > 0) b.boost -= dt;
            if (b.x >= 0.2) { back.remove(i--); home(b); }
        }
    }

    private void launch(Boat b, boolean visible) {
        if (visible) {
            b.x = 1.1;
            b.lane = laneFree();
            b.boost = 0;
            river.add(b);
            launched.add(b);
        } else {
            sail(b);
        }
    }

    private int laneFree() {
        int[] n = new int[3];
        for (Boat r : river) n[r.lane]++;
        int best = rnd.nextInt(3);
        for (int i = 0; i < 3; i++) if (n[i] < n[best]) best = i;
        return best;
    }

    private void sail(Boat b) {
        b.left = VOYAGE[b.gene.size()];
        voyage.add(b);
    }

    void home(Boat b) {
        homecomings++;
        double c = CARGO[b.gene.size()] * (b.gene.flag() > 0 ? 1.25 : 1);
        marks += c;
        lastCargo = c;
        homed.add(b);
        if (rnd.nextDouble() < NOTE_CHANCE) {
            int n = drawNote();
            if (n >= 0) { noteBits |= 1 << n; newNotes.add(n); }
        }
    }

    /** 아직 못 받은 쪽지 중 하나(마지막 지도장이 쪽지 23은 20~22를 다 받은 뒤에만). 다 받았으면 -1 */
    int drawNote() {
        int[] ok = new int[NOTE_COUNT];
        int k = 0;
        for (int i = 0; i < NOTE_COUNT; i++) {
            if (hasNote(i)) continue;
            if (i == 23 && !(hasNote(20) && hasNote(21) && hasNote(22))) continue;
            ok[k++] = i;
        }
        return k == 0 ? -1 : ok[rnd.nextInt(k)];
    }

    // ───────────────────────────── 톡

    /** 빈 곳 톡 = 입김 물결. x는 강 좌표(0~1), r은 반경. 반경 안 강 위 배가 BOOST_SEC초 동안 2배. 이번 콤보 수를 돌려준다 */
    public int tap(double x, int laneNear, double r) {
        combo++;
        comboLeft = COMBO_GAP;
        for (Boat b : river) if (Math.abs(b.x - x) < r && Math.abs(b.lane - laneNear) <= 1) b.boost = BOOST_SEC;
        for (Boat b : back) if (Math.abs(b.x - x) < r) b.boost = BOOST_SEC;
        if (isRelease(combo)) tailwind();
        return combo;
    }

    /** 순풍: 돛 활짝, 다 접힌 배 즉시 출항(동시 항해 한도 안), 항해 중 배 남은 시간 2분씩 줄임 */
    void tailwind() {
        wind = 6;
        for (int i = 0; i < board.size(); i++) {
            Boat b = board.get(i);
            if (b.fold >= 1 && sailing() < SAIL_MAX) { board.remove(i--); launch(b, true); }
        }
        while (board.size() < slots()) board.add(new Boat(newGene()));
        for (Boat b : voyage) b.left = Math.max(1, b.left - WIND_CUT);
    }

    public static boolean isRelease(int combo) { return combo > 0 && combo % COMBO_RELEASE == 0; }

    // ───────────────────────────── 나루 키우기(화면은 v2)

    public static final int UP_SLOT = 0, UP_BRIDGE = 1, UP_FLAG = 2, UP_BOX = 3, UP_LIGHT = 4;

    /** 다음 값(물결표), 더 못 올리면 -1 */
    public int cost(int what) {
        switch (what) {
            case UP_SLOT: return slotLv < SLOT_COST.length ? SLOT_COST[slotLv] : -1;
            case UP_BRIDGE: return bridge ? -1 : BRIDGE_COST;
            case UP_FLAG: return flagpole ? -1 : FLAGPOLE_COST;
            case UP_BOX: return boxLv < BOX_COST.length ? BOX_COST[boxLv] : -1;
            case UP_LIGHT: return lighthouse ? -1 : LIGHTHOUSE_COST;
            default: return -1;
        }
    }

    public boolean buy(int what) {
        int c = cost(what);
        if (c < 0 || marks < c) return false;
        marks -= c;
        switch (what) {
            case UP_SLOT: slotLv++; break;
            case UP_BRIDGE: bridge = true; break;
            case UP_FLAG: flagpole = true; break;
            case UP_BOX: boxLv++; break;
            default: lighthouse = true; break;
        }
        while (board.size() < slots()) board.add(new Boat(newGene()));
        return true;
    }

    // ───────────────────────────── 꺼진 시간 정산

    /** 밀린 시간 정산(절반 속도, 30초씩). 1분 넘게 꺼져 있었으면 요약 한 줄 */
    public String catchUp(long now) {
        if (lastSeen <= 0 || now <= lastSeen) { lastSeen = now; return null; }
        double sec = Math.min(OFFLINE_MAX_H * 3600, (now - lastSeen) / 1000.0);
        lastSeen = now;
        if (sec < 60) return null;
        double before = marks;
        long homes = homecomings;
        int kinds = kinds(), notes = notes();
        // 강 위·돌아오는 배는 자는 동안 바로 항해·귀항으로
        for (Boat b : new ArrayList<>(river)) { river.remove(b); sail(b); }
        for (Boat b : new ArrayList<>(back)) { back.remove(b); home(b); }
        sleepSheets = slots() * SLEEP_SHEETS;
        for (double t = 0; t < sec; t += 30) advance(Math.min(30, sec - t), OFFLINE_RATE, false);
        homed.clear();
        newNotes.clear();
        while (board.size() < slots()) board.add(new Boat(newGene()));
        long got = homecomings - homes;
        StringBuilder s = new StringBuilder(hours(sec)).append(" 동안 ");
        if (got > 0) s.append("배 ").append(got).append("척이 돌아와 물결표 ").append(fmt(marks - before)).append("개를 실어 왔어요");
        else s.append("배들이 먼 물길을 가고 있어요");
        if (kinds() > kinds) s.append(" · 새 배 ").append(kinds() - kinds).append("종");
        if (notes() > notes) s.append(" · 쪽지 ").append(notes() - notes).append("장");
        return s.toString();
    }

    static String hours(double sec) {
        if (sec >= 3600) return String.format(Locale.US, "%.0f시간", Math.floor(sec / 3600));
        return String.format(Locale.US, "%.0f분", Math.floor(sec / 60));
    }

    public static String fmt(double v) {
        if (v >= 10000) return String.format(Locale.US, "%.1f만", v / 10000);
        return String.valueOf((long) Math.floor(v));
    }

    // ───────────────────────────── 저장(key=value;, 모르는 키는 무시)

    public String save() {
        StringBuilder s = new StringBuilder("v=1");
        s.append(";marks=").append(marks).append(";homes=").append(homecomings).append(";seen=").append(lastSeen)
                .append(";seed=").append(seed).append(";notes=").append(noteBits)
                .append(";up=").append(slotLv).append(',').append(boxLv).append(',').append(bridge ? 1 : 0).append(',').append(flagpole ? 1 : 0).append(',').append(lighthouse ? 1 : 0);
        list(s, "board", board, 0);
        list(s, "river", river, 1);
        list(s, "voy", voyage, 2);
        list(s, "back", back, 1);
        s.append(";book=");
        boolean first = true;
        for (int k : book) {
            if (!first) s.append(',');
            s.append(k);
            first = false;
        }
        return s.toString();
    }

    private static void list(StringBuilder s, String key, List<Boat> l, int mode) {
        s.append(';').append(key).append('=');
        for (int i = 0; i < l.size(); i++) {
            Boat b = l.get(i);
            if (i > 0) s.append(',');
            s.append(b.gene.v).append(':').append(mode == 0 ? b.fold : mode == 1 ? b.x : b.left).append(':').append(b.lane).append(':').append(b.gift ? 1 : 0);
        }
    }

    private static void read(String v, List<Boat> l, int mode) {
        l.clear();
        for (String e : v.split(",")) {
            if (e.isEmpty()) continue;
            String[] a = e.split(":");
            Boat b = new Boat(new Gene(Integer.parseInt(a[0])));
            double x = Double.parseDouble(a[1]);
            if (mode == 0) b.fold = x; else if (mode == 1) b.x = x; else b.left = x;
            if (a.length > 2) b.lane = Math.max(0, Math.min(2, Integer.parseInt(a[2])));
            if (a.length > 3) b.gift = a[3].equals("1");
            l.add(b);
        }
    }

    public static Ferry load(String s) {
        Ferry g = new Ferry();
        if (s != null) {
            for (String kv : s.split(";")) {
                int i = kv.indexOf('=');
                if (i <= 0) continue;
                String k = kv.substring(0, i), v = kv.substring(i + 1);
                try {
                    switch (k) {
                        case "marks": g.marks = Double.parseDouble(v); break;
                        case "homes": g.homecomings = Long.parseLong(v); break;
                        case "seen": g.lastSeen = Long.parseLong(v); break;
                        case "seed": g.seed = Long.parseLong(v); break;
                        case "notes": g.noteBits = Integer.parseInt(v); break;
                        case "up": {
                            String[] a = v.split(",");
                            g.slotLv = Math.min(SLOT_COST.length, Integer.parseInt(a[0]));
                            g.boxLv = Math.min(BOX_COST.length, Integer.parseInt(a[1]));
                            g.bridge = a[2].equals("1");
                            g.flagpole = a[3].equals("1");
                            g.lighthouse = a[4].equals("1");
                            break;
                        }
                        case "board": read(v, g.board, 0); break;
                        case "river": read(v, g.river, 1); break;
                        case "voy": read(v, g.voyage, 2); break;
                        case "back": read(v, g.back, 1); break;
                        case "book":
                            for (String b : v.split(",")) if (!b.isEmpty()) g.book.add(Integer.parseInt(b));
                            break;
                        default: break;
                    }
                } catch (RuntimeException ignored) { }
            }
        }
        // 난수는 저장마다 이어지게(같은 배가 되풀이되지 않게)
        g.seed = g.seed * 6364136223846793005L + 1442695040888963407L;
        g.rnd = new Random(g.seed);
        while (g.board.size() > g.slots()) g.board.remove(g.board.size() - 1);
        while (g.board.size() < g.slots()) g.board.add(new Boat(g.newGene()));
        return g;
    }
}
