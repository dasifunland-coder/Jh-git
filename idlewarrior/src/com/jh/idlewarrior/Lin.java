package com.jh.idlewarrior;

/**
 * 리니지식 수집·사회 요소의 표: 변신 카드, 인형, 장비 세트·각인, 성향, 혈맹·공성전.
 * 그림은 새로 그리지 않고 이미 있는 몬스터 그림을 쓴다 (변신은 전사 대신 그 몬스터를, 인형은 작고 파스텔빛으로).
 * 이름과 수치는 이 게임 것이다.
 */
public final class Lin {
    private Lin() {}

    // ----- 변신 카드: 모으면 그 모습으로 싸울 수 있다. 같은 카드가 겹치면 단계가 올라 효과가 커진다(최대 5) -----
    public static final String[] POLY = {"골판지 투사 옷", "뼈 그림 해적 옷", "눈송이 늑대 옷", "초록 도마뱀 옷", "돌 지붕 옷", "까만 기사 옷", "망토 백작 옷", "큰 먹물 왕 옷"};
    public static final String[] POLY_KEY = {"orc_grunt", "pirate_skeleton", "ice_wolf", "lizardman", "gargoyle", "dark_knight", "vampire", "demon_lord"};
    /** 카드 등급 (GameState.RARITY 순서) */
    public static final int[] POLY_RAR = {0, 0, 1, 1, 2, 2, 3, 4};
    /** 1단계 효과 (%): 공격, 체력, 공격속도 */
    static final int[][] POLY_FX = {{6, 0, 0}, {3, 0, 5}, {5, 0, 8}, {0, 14, 0}, {8, 15, 0}, {15, 8, 0}, {18, 0, 10}, {28, 20, 10}};

    // ----- 인형: 하나를 꺼내 두면 머리 위에 떠서 따라다니며 효과를 준다 -----
    public static final String[] DOLL = {"버섯 인형", "꿀벌 인형", "눈사람 인형", "유령 인형", "미믹 인형", "불꼬마 인형", "아기 용 인형", "구겨진 인형"};
    public static final String[] DOLL_KEY = {"mushroom", "bee", "snowman", "ghost", "mimic_chest", "fire_imp", "baby_dragon", "cursed_doll"};
    public static final int[] DOLL_RAR = {0, 0, 1, 1, 2, 2, 3, 4};
    /** 인형 효과 종류: 0 골드, 1 공격속도, 2 체력, 3 경험치, 4 드랍, 5 치명타(%p), 6 공격, 7 받는 피해 감소 */
    public static final String[] DOLL_FX_NAME = {"색종이 조각", "공격속도", "체력", "경험치", "드랍", "치명타", "공격력", "받는 피해 감소"};
    static final int[] DOLL_FX_VAL = {10, 5, 10, 10, 15, 3, 12, 10};

    /** 뽑기 등급 확률 (일반·고급·희귀·영웅·전설) */
    static final double[] DRAW_W = {0.52, 0.30, 0.13, 0.045, 0.005};
    public static final int CARD_MAX = 5;

    /** 겹친 장수(1~)에 따른 단계 효과 배수: 1장 1배, 한 단계마다 +25% */
    static double lvMult(int n) { return n <= 0 ? 0 : 1 + 0.25 * (Math.min(CARD_MAX, n) - 1); }

    // ----- 장비 세트: 같은 등급(희귀 이상) 장비를 2개·3개 맞추면 효과가 붙는다 -----
    public static final String[] SET = {"", "", "하늘 색종이 세트", "먹지 세트", "금박 해님 세트"};
    /** [등급] {2개: 공격%, 3개: 공격%, 3개: 체력%, 3개: 골드%} */
    static final int[][] SET_FX = {null, null, {5, 10, 10, 0}, {10, 20, 20, 5}, {18, 35, 35, 10}};

    // ----- 각인: 희귀 이상 장비에 무작위로 붙는 옵션 -----
    public static final String[] INS = {"공격력", "체력", "치명타", "색종이 조각", "경험치", "공격속도", "받는 피해 감소"};
    /** 등급별 값 범위 [최소, 최대] (%). 치명타는 1/3, 공격속도·피해 감소는 1/2로 줄여 쓴다 */
    static final int[][] INS_RANGE = {null, null, {3, 6}, {6, 10}, {10, 15}};
    static int insScale(int type, int v) { return type == 2 ? Math.max(1, v / 3) : type == 5 || type == 6 ? Math.max(1, v / 2) : v; }

    /** 머리 위 이름표 색 */
    public static final int NAME_COLOR = 0xFFF2F2F2;

    // ----- 혈맹 -----
    public static final String CLAN_NAME = "오려 둔 친구들";
    public static final String[] CLAN = {"빨간 연", "달빛 풀", "곰 젤리", "은여우", "까치", "풀피리"};
    /** 혈맹원 직업 (전직 그림 c{직업}{단계}을 빌려 입는다) */
    public static final int[] CLAN_JOB = {1, 3, 0, 2, 1, 2};
    /** 전사보다 몇 레벨 높거나 낮은지 */
    static final int[] CLAN_LV = {3, 1, 0, -2, -4, -6};
    /** 전투 창 안에서 서는 자리 (전사 기준 x) */
    public static final float[] CLAN_DX = {-70, 62, -90, 82, -50, 44};
    /** 앞뒤 줄 (음수가 뒤). 뒷줄부터 그린다 */
    public static final float[] CLAN_DY = {0, 0, 9, 9, -11, -11};
    public static final int[] CLAN_ORDER = {4, 5, 0, 1, 2, 3};
    public static final int CLAN_MAX_LV = 10;

    // ----- 주간 공성전 -----
    public static final String[] SIEGE = {"까만 상자 성", "뼈 그림 왕성", "불꽃 색종이 요새", "먹구름 탑"};
    static final String[] SIEGE_KEY = {"dark_knight", "lich", "orc_warlord", "vampire"};
    public static final double SIEGE_SEC = 75;
    static final long DAY = 86400000L, WEEK = 7 * DAY;
    /** 월요일 0시에 바뀌는 주 번호 (1970-01-05가 월요일) */
    public static long weekId(long localMs) { return Math.floorDiv(localMs - 4 * DAY, WEEK); }

    // ----- 채팅창 -----
    /** 거래소에 나오는 가상의 모험가 이름 */
    public static final String[] WORLD_NICK = {"검은달", "새벽별", "분홍장미", "은빛기사", "꿀곰", "바람궁수", "눈꽃마녀", "튼튼방패", "혼자늑대", "빨간용", "그림자손", "반짝엘", "독수리눈", "망치왕", "푸른불꽃", "밤산책"};

    // ----- 몬스터 이름 (도감 이름) -----
    private static java.util.HashMap<String, String> monName;
    public static String monName(String key) {
        if (monName == null) {
            monName = new java.util.HashMap<>();
            for (int i = 0; i < Goals.DEX_KEY.length && i < Goals.DEX_NAME.length; i++) monName.put(Goals.DEX_KEY[i], Goals.DEX_NAME[i]);
        }
        return monName.get(key);
    }

}
