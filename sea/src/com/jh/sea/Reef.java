package com.jh.sea;

import java.util.Random;

/**
 * "잠든 거북 바다" 규칙(순수 자바, 안드로이드 없음 → 단위 테스트·밸런스 시뮬 가능).
 *
 * 고리: 톡 → 물빛, 물빛 → 물고기 들이기(물고기는 초당 물빛을 번다), 물빛 → 거북 깨우기 단계(산호가 자라고 새 물고기·꾸미기 칸이 열림),
 * 마지막 단계 뒤 '새 바다로 이사'(물고기·물빛은 비우고 도감·꾸미기는 남김, 이사한 바다마다 물빛 +30% 영구).
 * 해류 손님: 몇 시간마다 희귀 물고기가 지나가고, 톡 하면 친구가 됨(도감 + 10분치 물빛).
 * 저장은 한 줄 문자열(key=value;...).
 */
public final class Reef {
    // ── 바다 ──
    public static final int SEAS = 4;
    public static final String[] SEA_NAME = {"햇살 산호초", "다시마 숲", "등불 심해", "오로라 빙하"};
    /** 바다마다 값이 커지는 배수 */
    static double seaMul(int s) { return Math.pow(10, s); }
    /** 값(비용)은 수입보다 조금 더 빨리 커진다 → 뒤 바다일수록 조금 더 오래 */
    static double costMul(int s) { return Math.pow(22, s); }

    // ── 물고기 48종 (바다 4 × 12, v6에서 바다마다 3종 늘림) ──
    public static final int PER_SEA = 12, SPECIES = SEAS * PER_SEA, MAX_COPY = 3;
    /** 몸 모양: 0 날렵 1 동글 2 높은 지느러미 3 장어 4 해파리 5 가오리 6 복어 */
    public static final int SLEEK = 0, ROUND = 1, TALL = 2, EEL = 3, JELLY = 4, RAY = 5, PUFF = 6;
    public static final String[] NAME = {
            // 햇살 산호초
            "분홍줄돔", "버터피라미", "솜사탕복어", "레몬나비고기", "민트비늘", "노을꼬리", "하늘줄무늬", "리본엔젤", "조약돌가오리", "방울해파리", "산호리본장어", "무지개가시",
            // 다시마 숲
            "이끼고등어", "도토리복어", "물결장어", "솔잎쥐치", "잎사귀엔젤", "호박돔", "버섯해파리", "갈대가오리", "숲해파리", "솔방울비늘", "단풍가오리", "초록별돔",
            // 등불 심해
            "등불눈", "유리해파리", "별빛장어", "초롱아귀", "먹물복어", "보랏빛엔젤", "별가루해파리", "유령가오리", "반딧돔", "심해리본", "자정돔", "달조각",
            // 오로라 빙하
            "눈송이빙어", "얼음해파리", "오로라연어", "유빙복어", "서리가오리", "눈꽃엔젤", "눈사탕엔젤", "빙하복어", "새벽장어", "진주돔", "물안개돔", "북극별"};
    public static final int[] SHAPE = {
            SLEEK, SLEEK, PUFF, TALL, ROUND, SLEEK, SLEEK, TALL, RAY, JELLY, EEL, TALL,
            SLEEK, PUFF, EEL, ROUND, TALL, ROUND, JELLY, RAY, JELLY, ROUND, RAY, SLEEK,
            ROUND, JELLY, EEL, ROUND, PUFF, TALL, JELLY, RAY, SLEEK, EEL, TALL, ROUND,
            SLEEK, JELLY, SLEEK, PUFF, RAY, TALL, TALL, PUFF, EEL, ROUND, ROUND, TALL};
    /** 몸 색, 등 쪽 무늬 색, 지느러미 색 (파스텔) */
    public static final int[][] COL = {
            {0xFFF6A6B8, 0xFFFFE3EA, 0xFFE7748F}, {0xFFFFE08A, 0xFFFFF4C9, 0xFFF2B33D}, {0xFFFBC6E0, 0xFFFFFFFF, 0xFFB9A7E8},
            {0xFFFFF0A0, 0xFFF6A6B8, 0xFFFFC857}, {0xFF9FE3CF, 0xFFE4FFF6, 0xFF4FBFA6}, {0xFFFFB38A, 0xFFFFE1C9, 0xFFF07A6A},
            {0xFF9CCBF0, 0xFFFFFFFF, 0xFF5A9AD6}, {0xFFFFF4DE, 0xFFF6A6B8, 0xFFB9A7E8}, {0xFFC9B79C, 0xFFEFE3CC, 0xFF9C8466},
            {0xFFCDE8FF, 0xFFFFFFFF, 0xFFF6A6B8}, {0xFFF7A08C, 0xFFFFE3D6, 0xFFE0647A}, {0xFFB9A7E8, 0xFF9FE3CF, 0xFFFFE08A},

            {0xFF8CC7A1, 0xFFDDF3C9, 0xFF4E8F6A}, {0xFFD9A066, 0xFFF7DDB8, 0xFF9C6A3A}, {0xFF6FBF8E, 0xFFC9F0B4, 0xFF3F7D5C},
            {0xFFA9B86A, 0xFFE8F0C0, 0xFF6E7F3A}, {0xFFB8E07A, 0xFFF1FFD6, 0xFF6E9E3A}, {0xFFF2A65A, 0xFFFFE0B8, 0xFFC0702E},
            {0xFFFFD2B8, 0xFFFFFFFF, 0xFFE8946A}, {0xFF9DB58C, 0xFFE3EFD6, 0xFF607A52}, {0xFFD6F5C2, 0xFFFFFFFF, 0xFF8CC7A1},
            {0xFFB08B5E, 0xFFE8D2B0, 0xFF7A5A36}, {0xFFE8875A, 0xFFFFD9B0, 0xFFB8552E}, {0xFF7FD6B0, 0xFFFFF4C9, 0xFFFFE08A},

            {0xFF4B4F8C, 0xFF8E93D6, 0xFF7FF3FF}, {0xFFBFEFFF, 0xFFFFFFFF, 0xFF7FF3FF}, {0xFF3E3A78, 0xFF7FF3FF, 0xFFB9A7E8},
            {0xFF35305E, 0xFF5E58A0, 0xFFFFE08A}, {0xFF2F2B52, 0xFF6C67A8, 0xFFF6A6B8}, {0xFF9A7FE0, 0xFFE0D4FF, 0xFF7FF3FF},
            {0xFFE6DCFF, 0xFFFFFFFF, 0xFFFFE08A}, {0xFFDDE4FF, 0xFFFFFFFF, 0xFFB9A7E8}, {0xFF5A6AC8, 0xFFB0FFF2, 0xFFFFE08A},
            {0xFFE07FD0, 0xFFFFD6F4, 0xFF7FF3FF}, {0xFF26306E, 0xFF7FF3FF, 0xFFE07FD0}, {0xFFFFF0B0, 0xFFFFFFFF, 0xFFFFC857},

            {0xFFE8F6FF, 0xFFFFFFFF, 0xFF9CCBF0}, {0xFFD6F0FF, 0xFFFFFFFF, 0xFFB9A7E8}, {0xFFF6A6B8, 0xFF9FE3CF, 0xFFB9A7E8},
            {0xFFE0F4FF, 0xFFFFFFFF, 0xFF9CCBF0}, {0xFFB9D4E8, 0xFFF0F8FF, 0xFF7FA6C8}, {0xFFFFFFFF, 0xFFCDE8FF, 0xFF9FE3CF},
            {0xFFFFE3EA, 0xFFFFFFFF, 0xFF9FE3CF}, {0xFFCDE8FF, 0xFFFFFFFF, 0xFF7FA6C8}, {0xFFB9A7E8, 0xFFFFE3EA, 0xFF9FE3CF},
            {0xFFFFF4DE, 0xFFFFFFFF, 0xFFE8D2B0}, {0xFFDCE6F2, 0xFFFFFFFF, 0xFFB9A7E8}, {0xFFFFE08A, 0xFFFFFFFF, 0xFFB9A7E8}};
    /** 크기 배수(1 = 기본 몸길이) */
    public static final float[] SIZE = {
            1f, .8f, .9f, 1.0f, 1f, 1.1f, 1.0f, 1.2f, 1.5f, 1f, 1.5f, 1.3f,
            1.1f, .9f, 1.6f, 1.0f, 1.2f, 1.1f, 1.1f, 1.6f, 1.1f, 1f, 1.6f, 1.3f,
            1.2f, 1.2f, 1.7f, 1.2f, 1f, 1.3f, 1.2f, 1.8f, 1f, 1.7f, 1.4f, 1.4f,
            .9f, 1.2f, 1.4f, 1.0f, 1.8f, 1.3f, 1.3f, 1.1f, 1.8f, 1.3f, 1.4f, 1.5f};

    /** 해류 손님(바다마다 하나, 도감 끝 4칸) */
    public static final String[] VISITOR = {"은하가오리", "황금잉어왕", "심연의 등불", "오로라 고래상어"};
    public static final int[] VISITOR_SHAPE = {RAY, TALL, ROUND, SLEEK};
    public static final int[][] VISITOR_COL = {
            {0xFF3E3A78, 0xFFFFF4DE, 0xFF7FF3FF}, {0xFFFFC857, 0xFFFFF4C9, 0xFFF07A6A},
            {0xFF2F2B52, 0xFFB9A7E8, 0xFFFFE08A}, {0xFF9CCBF0, 0xFFFFFFFF, 0xFFF6A6B8}};

    // ── 꾸미기 (능력치 없음, 애착만) ──
    public static final String[] DECOR = {"분홍 부채산호", "진주 조개", "작은 등대 조각", "해초 정원", "별 모래", "닻 조각", "유리병 편지", "빛나는 말미잘"};
    public static final int DECORS = DECOR.length;
    public static long decorCost(int i, int sea) { return (long) (300 * Math.pow(3.2, i) * costMul(sea)); }

    // ── 거북 깨우기 단계 ──
    public static final int STAGES = 5; // 0~4, 4에서 '깨어나기' 비용을 내면 이사 가능
    public static final String[] STAGE_NAME = {"깊은 잠", "꿈틀", "숨결", "뒤척임", "눈꺼풀", "깨어남"};
    /** 단계 k → k+1 비용. 마지막(k=STAGES-1 → 깨어남) 포함 */
    public static long stageCost(int k, int sea) {
        double[] base = {120, 1_500, 20_000, 250_000, 2_500_000};
        return (long) (base[k] * costMul(sea));
    }
    /** 이 단계에서 들일 수 있는 바다 안 물고기 수 */
    public static int unlockedSpecies(int stage) {
        int[] n = {3, 6, 8, 10, 12, 12};
        return n[Math.min(stage, 5)];
    }
    /** 이 단계에서 열린 꾸미기 칸 수 */
    public static int decorSlots(int stage) { return Math.min(DECORS, 1 + stage * 2); }

    // 물고기 값: 바다 안 j번째, 복사본 n번째
    /** 바다 안 번호 → 값 단계(예전 9종은 0~8 그대로, 새 3종은 사이 단계) */
    static final float[] TIER = {0, 1, 2, 2.5f, 3, 4, 4.5f, 5, 6, 7, 7.5f, 8};
    public static long fishCost(int sp, int copy) {
        int s = sp / PER_SEA, j = sp % PER_SEA;
        return (long) Math.ceil(15 * Math.pow(2.9, TIER[j]) * Math.pow(1.7, copy) * costMul(s));
    }
    public static double fishRate(int sp) {
        int s = sp / PER_SEA, j = sp % PER_SEA;
        return 0.15 * Math.pow(1.85, TIER[j]) * seaMul(s);
    }

    /** v1 저장(바다마다 9종)의 바다 안 번호 → v2 번호 */
    static final int[] OLD_POS = {0, 1, 2, 4, 5, 7, 8, 9, 11};
    static int fromOld(int sp) { return sp < 0 ? sp : sp / 9 * PER_SEA + OLD_POS[sp % 9]; }

    // ── 희귀 개체(같은 종 안에서) ──
    /** 0 보통 1 반짝(진주빛 광택) 2 금박(금종이 테두리) */
    public static final String[] GRADE_NAME = {"", "반짝", "금박"};
    /** 들이거나 태어날 때 등급 확률 */
    public static final double SHINY_CHANCE = 0.06, GOLD_CHANCE = 0.012;
    /** 등급별 수입 배수 */
    public static final double[] GRADE_MUL = {1, 2, 5};

    // ── 사료·새끼 ──
    /** 사료 이만큼 먹으면 새끼 한 마리 */
    public static final int BREED_FEED = 14;
    /** 같은 종은 사서 3마리 + 낳아서 2마리까지 */
    public static final int MAX_BRED = 5;
    /** 한 바다 물고기(새끼 포함) 상한 — 화면·배터리 지킴 */
    public static final int FISH_CAP = 24;
    /** 한꺼번에 자라는 새끼 수 상한 */
    public static final int MAX_YOUNG = 4;
    /** 새끼가 다 자라는 데 걸리는 시간(배경화면을 꺼 둔 시간도 셈) */
    public static final long GROW_MS = 3 * 3600_000L;
    /** 색 유전자: 새끼가 '물감 번짐'(몸이 두 색으로 번짐)일 확률 */
    public static final double RARE_CHANCE = 0.03;
    /** 섞인 색 도감: 종마다 9칸(같은 바다 다른 8종과 섞인 색 + 자기 자리 = 물감 번짐) */
    public static final int MIX_SLOTS = PER_SEA, MIX_TOTAL = SPECIES * MIX_SLOTS;

    public static final double OFFLINE_RATE = 0.5;
    public static final long OFFLINE_CAP_MS = 8 * 3600_000L;
    public static final double SEA_BONUS = 0.30;
    public static final long VISIT_MIN_MS = 2 * 3600_000L, VISIT_MAX_MS = 5 * 3600_000L, VISIT_STAY_MS = 45_000L;

    // ── 상태 ──
    public double glow;
    public double glowTotal;
    public int sea;
    public int stage;
    public final int[] fish = new int[SPECIES];
    /** 도감: 0 모름, 1 봄(들인 적 있음) */
    public final boolean[] seen = new boolean[SPECIES];
    public final boolean[] friend = new boolean[SEAS];
    public final boolean[] decor = new boolean[DECORS];
    public int moved;
    public long lastSeen;
    public long nextVisit;
    public long taps;
    public Random rnd = new Random();
    /** 지난 새끼 뒤로 먹은 사료 수 */
    public int fed;
    /** 자라는 새끼: 종 번호와 태어난 시각(ms) */
    public final java.util.ArrayList<int[]> youngSp = new java.util.ArrayList<>();
    public final java.util.ArrayList<long[]> youngBorn = new java.util.ArrayList<>();
    /**
     * 색 유전자. youngSp 한 칸은 {종} 또는 {종, 짝 종, 물감 번짐 0/1}: 종(모양·이름·크기)은 엄마, 무늬·지느러미 색은 짝.
     * {종}만 있으면(모음 앱 다리가 만든 새끼 등) 순종. 다 자란 섞인 어른은 mx에 {종, 짝, 번짐}으로 남고 fish[] 개수에도 그대로 들어간다
     */
    public final java.util.ArrayList<int[]> mx = new java.util.ArrayList<>();
    /** 섞인 색 도감: [종 × 9 + 짝의 바다 안 번호], 자기 번호 자리는 물감 번짐 */
    public final boolean[] mxs = new boolean[MIX_TOTAL];
    /** 마지막 eat에서 새로 채운 도감 칸 수와 그 선물 물빛(장면 알림용) */
    public int lastMixNew;
    public double lastMixGift;

    // ── 계산 ──
    public double bonus() { return 1 + SEA_BONUS * moved + 0.05 * friendCount(); }
    public int friendCount() { int n = 0; for (boolean b : friend) if (b) n++; return n; }

    public double rate() {
        double r = 0;
        for (int i = 0; i < SPECIES; i++) if (fish[i] > 0) r += fish[i] * fishRate(i);
        for (int[] m : mx) { int g = gradeOf(m); if (g > 0) r += fishRate(m[0]) * (GRADE_MUL[g] - 1); }   // 반짝 2배·금박 5배
        return r * bonus();
    }

    /** 톡 한 번 값: (기본 1 + 단계) × 바다 배수 + 초당 수입의 15% */
    public double tapValue() { return (1 + stage * 1.5) * seaMul(sea) * (moved > 0 ? bonus() : 1) + rate() * 0.15; }

    public int fishCount() { int n = 0; for (int c : fish) n += c; return n; }
    public int youngCount() { return youngSp.size(); }
    public static int mateOf(int[] y) { return y.length > 1 ? y[1] : y[0]; }
    public static boolean rareOf(int[] y) { return y.length > 2 && y[2] == 1; }
    /** 희귀 등급(0 보통 1 반짝 2 금박) */
    public static int gradeOf(int[] y) { return y.length > 3 ? y[3] : 0; }
    /** 순종·보통이 아닌 개체(섞인 색·물감 번짐·반짝·금박) */
    public static boolean mixed(int[] y) { return mateOf(y) != y[0] || rareOf(y) || gradeOf(y) > 0; }
    /** 희귀 등급 도감: [종 × 2 + 등급 - 1] */
    public final boolean[] grs = new boolean[SPECIES * 2];
    public boolean gradeSeen(int sp, int g) { return g > 0 && grs[sp * 2 + g - 1]; }
    public int gradeSeenCount() { int n = 0; for (boolean b : grs) if (b) n++; return n; }
    /** 마지막으로 들이거나 낳은 개체의 등급(알림용) */
    public int lastGrade;
    /** 등급 뽑기 */
    public int rollGrade() { double x = rnd.nextDouble(); return x < GOLD_CHANCE ? 2 : x < GOLD_CHANCE + SHINY_CHANCE ? 1 : 0; }
    /** 이 종의 희귀 등급별 어른 수 */
    public int gradeCount(int sp, int g) { int n = 0; for (int[] m : mx) if (m[0] == sp && gradeOf(m) == g) n++; return n; }
    /** 도감 칸 번호 */
    public static int mixSlot(int sp, int mate) { return sp * MIX_SLOTS + mate % PER_SEA; }
    public int mixSeen() { int n = 0; for (boolean b : mxs) if (b) n++; return n; }
    public int mixSeen(int sp) { int n = 0; for (int i = 0; i < MIX_SLOTS; i++) if (mxs[sp * MIX_SLOTS + i]) n++; return n; }
    /** 이 종 어른 가운데 섞인 개체 수 */
    public int mixOf(int sp) { int n = 0; for (int[] m : mx) if (m[0] == sp) n++; return n; }
    /** 새 도감 칸 하나의 선물: 물고기 수입 30초 + 톡 10번 */
    public double mixGift() { return rate() * 30 + tapValue() * 10; }

    public int youngOf(int sp) { int n = 0; for (int[] y : youngSp) if (y[0] == sp) n++; return n; }

    /** 새끼 i가 자란 정도 0~1 */
    public float growth(int i, long now) {
        return (float) Math.max(0, Math.min(1, (now - youngBorn.get(i)[0]) / (double) GROW_MS));
    }

    /** 이 종이 새끼를 더 낳을 수 있나 */
    public boolean canBreed(int sp) {
        return sp >= 0 && fish[sp] >= 1 && fish[sp] + youngOf(sp) < MAX_BRED
                && youngCount() < MAX_YOUNG && fishCount() + youngCount() < FISH_CAP;
    }

    /**
     * sp 물고기가 사료 한 알을 먹음. BREED_FEED 알마다 새끼가 태어난다:
     * 먹은 물고기 종이 낳을 수 있으면 그 종, 아니면 낳을 수 있는 다른 종(같은 종이 둘 이상인 부모 우선).
     * 태어난 새끼의 종 번호, 없으면 -1
     */
    public int eat(int sp, long now) { return eat(sp, now, -1); }

    /**
     * mate: 먹은 물고기 근처의 같은 바다 다른 종 어른(장면이 고름, 없으면 -1 → 순종).
     * 다른 종이 대신 낳으면 먹은 물고기가 짝이 된다. RARE_CHANCE로 물감 번짐
     */
    public int eat(int sp, long now, int mate) {
        lastMixNew = 0;
        lastMixGift = 0;
        fed++;
        if (fed < BREED_FEED) return -1;
        int pick = -1;
        if (canBreed(sp)) pick = sp;
        else {
            for (int i = 0; i < SPECIES && pick < 0; i++) if (fish[i] >= 2 && canBreed(i)) pick = i;
            for (int i = 0; i < SPECIES && pick < 0; i++) if (canBreed(i)) pick = i;
        }
        if (pick < 0) { fed = BREED_FEED; return -1; }   // 꽉 참: 다음 한 알에 다시 봄
        fed = 0;
        int m = validMate(pick, mate) ? mate : validMate(pick, sp) ? sp : pick;
        int rare = rnd.nextDouble() < RARE_CHANCE ? 1 : 0;
        int grade = rollGrade();
        lastGrade = grade;
        youngSp.add(new int[]{pick, m, rare, grade});
        youngBorn.add(new long[]{now});
        seen[pick] = true;
        if (m != pick) markMix(pick, m);
        if (rare == 1) markMix(pick, pick);
        if (grade > 0) grs[pick * 2 + grade - 1] = true;
        return pick;
    }

    private boolean validMate(int sp, int mate) {
        return mate >= 0 && mate < SPECIES && mate != sp && mate / PER_SEA == sp / PER_SEA && fish[mate] > 0;
    }

    private void markMix(int sp, int mate) {
        int k = mixSlot(sp, mate);
        if (mxs[k]) return;
        mxs[k] = true;
        double g = mixGift();
        glow += g;
        glowTotal += g;
        lastMixNew++;
        lastMixGift += g;
    }

    /** 다 자란 새끼를 어른으로 옮긴다. 자란 새끼들의 종 번호(없으면 빈 배열) */
    public int[] grow(long now) {
        int n = 0;
        for (int i = 0; i < youngSp.size(); i++) if (now - youngBorn.get(i)[0] >= GROW_MS) n++;
        if (n == 0) return new int[0];
        int[] out = new int[n];
        int k = 0;
        for (int i = youngSp.size() - 1; i >= 0; i--) {
            if (now - youngBorn.get(i)[0] < GROW_MS) continue;
            int[] y = youngSp.get(i);
            int sp = y[0];
            out[k++] = sp;
            fish[sp] = Math.min(MAX_BRED, fish[sp] + 1);
            if (mixed(y) && mixOf(sp) < fish[sp]) mx.add(new int[]{sp, mateOf(y), rareOf(y) ? 1 : 0, gradeOf(y)});
            youngSp.remove(i);
            youngBorn.remove(i);
        }
        return out;
    }
    public int seenCount() { int n = 0; for (boolean b : seen) if (b) n++; return n + friendCount(); }

    public boolean canBuy(int sp) {
        return sp / PER_SEA == sea && sp % PER_SEA < unlockedSpecies(stage) && fish[sp] < MAX_COPY;
    }
    public long priceOf(int sp) { return fishCost(sp, fish[sp]); }

    public boolean buy(int sp) {
        if (!canBuy(sp)) return false;
        long c = priceOf(sp);
        if (glow < c) return false;
        glow -= c;
        fish[sp]++;
        seen[sp] = true;
        lastGrade = rollGrade();
        if (lastGrade > 0) { mx.add(new int[]{sp, sp, 0, lastGrade}); grs[sp * 2 + lastGrade - 1] = true; }
        return true;
    }

    public boolean awake() { return stage >= STAGES; }
    public long nextStageCost() { return awake() ? 0 : stageCost(stage, sea); }

    public boolean wake() {
        if (awake()) return false;
        long c = nextStageCost();
        if (glow < c) return false;
        glow -= c;
        stage++;
        return true;
    }

    public boolean canMove() { return awake() && sea < SEAS - 1; }

    /** 새 바다로 이사: 물고기·물빛·단계는 비우고(첫 물고기 세 마리 값은 선물) 도감·친구·꾸미기·이사 보너스는 남김 */
    public boolean move() {
        if (!canMove()) return false;
        sea++;
        moved++;
        stage = 0;
        java.util.Arrays.fill(fish, 0);
        youngSp.clear();
        youngBorn.clear();
        mx.clear();
        fed = 0;
        glow = fishCost(sea * PER_SEA, 0) * 3; // 이삿날 선물: 첫 물고기 세 마리 값
        return true;
    }

    public long decorPrice(int i) { return decorCost(i, 0); }
    public boolean canDecor(int i) { return !decor[i] && i < decorSlots(Math.max(stage, moved > 0 ? STAGES : 0)); }
    public boolean buyDecor(int i) {
        if (!canDecor(i) || glow < decorPrice(i)) return false;
        glow -= decorPrice(i);
        decor[i] = true;
        return true;
    }

    public double tap() {
        double v = tapValue();
        earn(v);
        taps++;
        return v;
    }

    // ── 톡 콤보 ──
    /** 이 시간 안에 다음 톡이 오면 콤보가 이어진다 */
    public static final long COMBO_GAP_MS = 1200;
    /** 콤보 한 칸당 +5%, 20콤보에서 2배로 멈춤 */
    public static final double COMBO_STEP = 0.05;
    public static final int COMBO_CAP = 20;
    /** 이 콤보마다 물빛 소나기(톡 5번 값 덤) */
    public static final int COMBO_SHOWER = 10;
    /** 지금 콤보 수(저장 안 함). 0이면 끊김 */
    public transient int combo;
    private transient long lastTapAt = Long.MIN_VALUE / 2;

    public static double comboMul(int combo) { return 1 + COMBO_STEP * Math.min(Math.max(combo - 1, 0), COMBO_CAP); }

    /** 콤보가 끊겼으면 0으로(그리기용) */
    public int comboAt(long now) { return now - lastTapAt <= COMBO_GAP_MS ? combo : 0; }

    /** 콤보를 세는 톡. 값에 콤보 배수가 붙고, COMBO_SHOWER 마다 톡 5번 값 덤 */
    public double tap(long now) {
        combo = now - lastTapAt <= COMBO_GAP_MS ? combo + 1 : 1;
        lastTapAt = now;
        double v = tapValue() * comboMul(combo);
        if (combo % COMBO_SHOWER == 0) v += tapValue() * 5;
        earn(v);
        taps++;
        return v;
    }

    public void earn(double v) { glow += v; glowTotal += v; }

    public void step(double dt) { earn(rate() * dt); }

    // ── 해류 손님 ──
    public void scheduleVisit(long now) {
        nextVisit = now + VISIT_MIN_MS + (long) (rnd.nextDouble() * (VISIT_MAX_MS - VISIT_MIN_MS));
    }
    /** 지금 손님이 와 있어야 하면 true (보일 때만 장면이 띄움) */
    public boolean visitorDue(long now) { return nextVisit > 0 && now >= nextVisit; }
    /** 손님과 친구가 됨: 도감·영구 +5%·10분치 물빛 */
    public double befriend(long now) {
        friend[sea] = true;
        double gift = Math.max(50, rate() * 600);
        earn(gift);
        scheduleVisit(now);
        return gift;
    }
    /** 손님이 그냥 지나감 */
    public void visitorLeft(long now) { scheduleVisit(now); }

    // ── 켤 때 정산 ──
    /** 안 보던 동안 벌어 둔 물빛(절반, 최대 8시간). 요약 한 줄을 돌려준다(없으면 null) */
    public String catchUp(long now) {
        if (nextVisit == 0) scheduleVisit(now);
        if (lastSeen <= 0) { lastSeen = now; return null; }
        long away = now - lastSeen;
        lastSeen = now;
        if (away < 60_000) return null;
        long eff = Math.min(away, OFFLINE_CAP_MS);
        double got = rate() * eff / 1000.0 * OFFLINE_RATE;   // 자란 새끼는 돌아온 뒤부터 번다
        int grown = grow(now).length;
        if (got < 1 && grown == 0) return null;
        earn(got);
        String t = away >= 3600_000 ? (away / 3600_000) + "시간" : (away / 60_000) + "분";
        String s = got >= 1 ? t + " 동안 물고기들이 물빛 " + fmt(got) + "을 모았어요" : t + " 지났어요";
        if (grown > 0) s += " · 새끼 " + grown + "마리가 다 자랐어요";
        if (visitorDue(now)) s += " · 해류 손님이 근처에 있어요";
        return s;
    }

    public static String fmt(double v) {
        if (v < 1000) return String.valueOf((long) v);
        String[] u = {"천", "만", "억", "조"};
        double[] d = {1e3, 1e4, 1e8, 1e12};
        for (int i = d.length - 1; i >= 0; i--) {
            if (v >= d[i]) {
                double x = v / d[i];
                return (x >= 100 ? String.valueOf((long) x) : String.format(java.util.Locale.US, "%.1f", x).replace(".0", "")) + u[i];
            }
        }
        return String.valueOf((long) v);
    }

    /** 바로 다음에 할 만한 일 한 줄 (앱·배경화면 안내) */
    public String hint() {
        if (canMove()) return "거북이 깨어났어요! 새 바다로 이사할 수 있어요";
        long sc = nextStageCost();
        long best = Long.MAX_VALUE;
        for (int i = sea * PER_SEA; i < (sea + 1) * PER_SEA; i++) if (canBuy(i)) best = Math.min(best, priceOf(i));
        if (best != Long.MAX_VALUE && best < sc * 0.35) return "물빛 " + fmt(best) + "이면 새 물고기를 들일 수 있어요";
        return awake() ? "거북이 깨어났어요" : "물빛 " + fmt(sc) + "이면 거북이 " + STAGE_NAME[stage + 1] + " 단계로";
    }

    /** 처음 켠 바다: 첫 물고기(분홍줄돔) 한 마리 선물 → 첫 화면부터 물고기가 헤엄친다 */
    public static void welcome(Reef r) {
        if (r.fishCount() == 0 && r.taps == 0 && r.glowTotal == 0) { r.fish[r.sea * PER_SEA] = 1; r.seen[r.sea * PER_SEA] = true; }
    }

    // ── 저장 ──
    public String save() {
        StringBuilder b = new StringBuilder();
        b.append("v=2;g=").append(glow).append(";gt=").append(glowTotal).append(";sea=").append(sea).append(";st=").append(stage)
                .append(";mv=").append(moved).append(";ls=").append(lastSeen).append(";nv=").append(nextVisit).append(";tp=").append(taps).append(";fd=").append(fed);
        b.append(";f=");
        for (int i = 0; i < SPECIES; i++) { if (i > 0) b.append(','); b.append(fish[i]); }
        b.append(";yg=");
        for (int i = 0; i < youngSp.size(); i++) {
            int[] y = youngSp.get(i);
            if (i > 0) b.append(',');
            b.append(y[0]).append(':').append(youngBorn.get(i)[0]);
            if (mixed(y)) b.append(':').append(mateOf(y)).append(':').append(rareOf(y) ? 1 : 0).append(':').append(gradeOf(y));
        }
        b.append(";mx=");
        for (int i = 0; i < mx.size(); i++) { int[] m = mx.get(i); if (i > 0) b.append(','); b.append(m[0]).append(':').append(m[1]).append(':').append(m[2]).append(':').append(gradeOf(m)); }
        b.append(";mxs=").append(bits(mxs)).append(";grs=").append(bits(grs));
        b.append(";sn=").append(bits(seen)).append(";fr=").append(bits(friend)).append(";dc=").append(bits(decor));
        return b.toString();
    }

    public static Reef load(String s) {
        Reef r = new Reef();
        if (s == null || s.isEmpty()) return r;
        boolean old = !s.startsWith("v=2");   // v1: 바다마다 9종 번호 → 새 번호로 옮김
        try {
            for (String kv : s.split(";")) {
                int e = kv.indexOf('=');
                if (e < 0) continue;
                String k = kv.substring(0, e), v = kv.substring(e + 1);
                switch (k) {
                    case "g": r.glow = Double.parseDouble(v); break;
                    case "gt": r.glowTotal = Double.parseDouble(v); break;
                    case "sea": r.sea = Math.max(0, Math.min(SEAS - 1, Integer.parseInt(v))); break;
                    case "st": r.stage = Math.max(0, Math.min(STAGES, Integer.parseInt(v))); break;
                    case "mv": r.moved = Integer.parseInt(v); break;
                    case "ls": r.lastSeen = Long.parseLong(v); break;
                    case "nv": r.nextVisit = Long.parseLong(v); break;
                    case "tp": r.taps = Long.parseLong(v); break;
                    case "fd": r.fed = Math.max(0, Integer.parseInt(v)); break;
                    case "yg": {
                        for (String y : v.split(",")) {
                            String[] q = y.split(":");
                            if (q.length < 2 || r.youngSp.size() >= MAX_YOUNG) continue;
                            int sp = sp(old, Integer.parseInt(q[0]));
                            if (sp < 0 || sp >= SPECIES) continue;
                            int mate = q.length >= 4 ? sp(old, Integer.parseInt(q[2])) : sp;
                            if (mate < 0 || mate >= SPECIES || mate / PER_SEA != sp / PER_SEA) mate = sp;
                            int rare = q.length >= 4 && "1".equals(q[3]) ? 1 : 0;
                            int grade = q.length >= 5 ? Math.max(0, Math.min(2, Integer.parseInt(q[4]))) : 0;
                            r.youngSp.add(q.length >= 4 ? new int[]{sp, mate, rare, grade} : new int[]{sp});
                            r.youngBorn.add(new long[]{Long.parseLong(q[1])});
                        }
                        break;
                    }
                    case "mx": {
                        for (String m : v.split(",")) {
                            String[] q = m.split(":");
                            if (q.length < 3) continue;
                            int sp = sp(old, Integer.parseInt(q[0])), mate = sp(old, Integer.parseInt(q[1]));
                            if (sp < 0 || sp >= SPECIES || mate < 0 || mate >= SPECIES || mate / PER_SEA != sp / PER_SEA) continue;
                            int grade = q.length >= 4 ? Math.max(0, Math.min(2, Integer.parseInt(q[3]))) : 0;
                            r.mx.add(new int[]{sp, mate, "1".equals(q[2]) ? 1 : 0, grade});
                        }
                        break;
                    }
                    case "mxs": {
                        if (!old) { unbits(v, r.mxs); break; }
                        for (int i = 0; i < v.length() && i < 36 * 9; i++) {
                            if (v.charAt(i) != '1') continue;
                            int osp = i / 9, omate = osp / 9 * 9 + i % 9;
                            r.mxs[mixSlot(fromOld(osp), fromOld(omate))] = true;
                        }
                        break;
                    }
                    case "grs": unbits(v, r.grs); break;
                    case "f": {
                        String[] p = v.split(",");
                        int n = old ? 36 : SPECIES;
                        for (int i = 0; i < Math.min(p.length, n); i++) r.fish[sp(old, i)] = Math.max(0, Math.min(MAX_BRED, Integer.parseInt(p[i])));
                        break;
                    }
                    case "sn": {
                        if (!old) { unbits(v, r.seen); break; }
                        for (int i = 0; i < Math.min(v.length(), 36); i++) if (v.charAt(i) == '1') r.seen[fromOld(i)] = true;
                        break;
                    }
                    case "fr": unbits(v, r.friend); break;
                    case "dc": unbits(v, r.decor); break;
                    default: break;
                }
            }
        } catch (RuntimeException ignored) {
            // 망가진 저장은 읽은 데까지만 쓴다
        }
        // 섞인·희귀 어른은 그 종 어른 수를 넘지 않게
        for (int i = r.mx.size() - 1; i >= 0; i--) { int sp = r.mx.get(i)[0]; if (r.mixOf(sp) > r.fish[sp]) r.mx.remove(i); }
        return r;
    }

    private static int sp(boolean old, int i) { return old ? (i >= 0 && i < 36 ? fromOld(i) : -1) : i; }

    private static String bits(boolean[] a) {
        StringBuilder b = new StringBuilder();
        for (boolean x : a) b.append(x ? '1' : '0');
        return b.toString();
    }
    private static void unbits(String v, boolean[] a) {
        for (int i = 0; i < Math.min(v.length(), a.length); i++) a[i] = v.charAt(i) == '1';
    }
}
