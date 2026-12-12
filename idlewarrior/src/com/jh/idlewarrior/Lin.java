package com.jh.idlewarrior;

/**
 * 리니지식 수집·사회 요소의 표: 변신 카드, 인형, 장비 세트·각인, 성향, 혈맹·공성전.
 * 그림은 새로 그리지 않고 이미 있는 몬스터 그림을 쓴다 (변신은 전사 대신 그 몬스터를, 인형은 작고 파스텔빛으로).
 * 이름과 수치는 이 게임 것이다.
 */
public final class Lin {
    private Lin() {}

    // ----- 변신 카드: 모으면 그 모습으로 싸울 수 있다. 같은 카드가 겹치면 단계가 올라 효과가 커진다(최대 5) -----
    public static final String[] POLY = {"오크 투사", "해골 해적", "얼음 늑대", "리저드맨", "가고일", "흑기사", "흡혈 백작", "마왕"};
    public static final String[] POLY_KEY = {"orc_grunt", "pirate_skeleton", "ice_wolf", "lizardman", "gargoyle", "dark_knight", "vampire", "demon_lord"};
    /** 카드 등급 (GameState.RARITY 순서) */
    public static final int[] POLY_RAR = {0, 0, 1, 1, 2, 2, 3, 4};
    /** 1단계 효과 (%): 공격, 체력, 공격속도 */
    static final int[][] POLY_FX = {{6, 0, 0}, {3, 0, 5}, {5, 0, 8}, {0, 14, 0}, {8, 15, 0}, {15, 8, 0}, {18, 0, 10}, {28, 20, 10}};

    // ----- 인형: 하나를 꺼내 두면 머리 위에 떠서 따라다니며 효과를 준다 -----
    public static final String[] DOLL = {"버섯 인형", "꿀벌 인형", "눈사람 인형", "유령 인형", "미믹 인형", "불꼬마 인형", "아기 용 인형", "저주 인형"};
    public static final String[] DOLL_KEY = {"mushroom", "bee", "snowman", "ghost", "mimic_chest", "fire_imp", "baby_dragon", "cursed_doll"};
    public static final int[] DOLL_RAR = {0, 0, 1, 1, 2, 2, 3, 4};
    /** 인형 효과 종류: 0 골드, 1 공격속도, 2 체력, 3 경험치, 4 드랍, 5 치명타(%p), 6 공격, 7 받는 피해 감소 */
    public static final String[] DOLL_FX_NAME = {"골드", "공격속도", "체력", "경험치", "드랍", "치명타", "공격력", "받는 피해 감소"};
    static final int[] DOLL_FX_VAL = {10, 5, 10, 10, 15, 3, 12, 10};

    /** 뽑기 등급 확률 (일반·고급·희귀·영웅·전설) */
    static final double[] DRAW_W = {0.52, 0.30, 0.13, 0.045, 0.005};
    public static final int CARD_MAX = 5;

    /** 겹친 장수(1~)에 따른 단계 효과 배수: 1장 1배, 한 단계마다 +25% */
    static double lvMult(int n) { return n <= 0 ? 0 : 1 + 0.25 * (Math.min(CARD_MAX, n) - 1); }

    // ----- 장비 세트: 같은 등급(희귀 이상) 장비를 2개·3개 맞추면 효과가 붙는다 -----
    public static final String[] SET = {"", "", "푸른 서리 세트", "그림자 군주 세트", "태양신 세트"};
    /** [등급] {2개: 공격%, 3개: 공격%, 3개: 체력%, 3개: 골드%} */
    static final int[][] SET_FX = {null, null, {5, 10, 10, 0}, {10, 20, 20, 5}, {18, 35, 35, 10}};

    // ----- 각인: 희귀 이상 장비에 무작위로 붙는 옵션 -----
    public static final String[] INS = {"공격력", "체력", "치명타", "골드", "경험치", "공격속도", "받는 피해 감소"};
    /** 등급별 값 범위 [최소, 최대] (%). 치명타는 1/3, 공격속도·피해 감소는 1/2로 줄여 쓴다 */
    static final int[][] INS_RANGE = {null, null, {3, 6}, {6, 10}, {10, 15}};
    static int insScale(int type, int v) { return type == 2 ? Math.max(1, v / 3) : type == 5 || type == 6 ? Math.max(1, v / 2) : v; }

    // ----- 성향 -----
    public static final int ALIGN_MAX = 32767, ALIGN_TAG = 10000;
    public static final int NAME_LAWFUL = 0xFF6FB6FF, NAME_NEUTRAL = 0xFFF2F2F2, NAME_CHAOTIC = 0xFFFF5A4A;

    // ----- 혈맹 -----
    public static final String CLAN_NAME = "떠돌이 혈맹";
    public static final String[] CLAN = {"붉은매", "달빛검", "철벽곰", "은여우", "까마귀", "풀피리"};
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
    public static final String[] SIEGE = {"검은 성채의 성주", "해골 왕성의 군주", "불꽃 요새의 대장", "망령 탑의 주인"};
    static final String[] SIEGE_KEY = {"dark_knight", "lich", "orc_warlord", "vampire"};
    public static final double SIEGE_SEC = 75;
    static final long DAY = 86400000L, WEEK = 7 * DAY;
    /** 월요일 0시에 바뀌는 주 번호 (1970-01-05가 월요일) */
    public static long weekId(long localMs) { return Math.floorDiv(localMs - 4 * DAY, WEEK); }

    // ----- 채팅창 -----
    /** 월드 채팅에 흐르는 가상의 모험가 이름 */
    public static final String[] WORLD_NICK = {"검은달", "새벽칼날", "핏빛장미", "은빛기사", "광전사곰", "바람의궁수", "얼음마녀", "철벽방패", "고독한늑대", "붉은용", "그림자손", "성기사엘", "독수리눈", "망치왕", "푸른불꽃", "밤의주인"};
    public static final String[] CLAN_TALK = {"오늘 사냥 잘 되시나요?", "물약 넉넉히 챙기세요!", "주말에 공성 가요~", "방금 희귀 떴어요 ㅎㅎ", "+8 도전합니다… 기도해 주세요", "필드 보스 시간 다가와요", "버프 걸고 갑시다!", "다들 수고 많으세요", "카오틱 조심하세요", "혈비 모아서 성 먹자!"};

    // ----- 몬스터 이름 (도감 이름) -----
    private static java.util.HashMap<String, String> monName;
    public static String monName(String key) {
        if (monName == null) {
            monName = new java.util.HashMap<>();
            for (int i = 0; i < Goals.DEX_KEY.length && i < Goals.DEX_NAME.length; i++) monName.put(Goals.DEX_KEY[i], Goals.DEX_NAME[i]);
        }
        return monName.get(key);
    }

    // ----- 사냥 일지 -----
    public static final int LOG_MAX = 60;

    /** "분|글" 한 줄을 "12/13 03:20 글"로 */
    public static String logLine(String raw) {
        int bar = raw.indexOf('|');
        if (bar < 0) return raw;
        long min;
        try { min = Long.parseLong(raw.substring(0, bar)); } catch (NumberFormatException e) { return raw.substring(bar + 1); }
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.setTimeInMillis(min * 60000L);
        return String.format(java.util.Locale.US, "%d/%d %02d:%02d  ", c.get(java.util.Calendar.MONTH) + 1, c.get(java.util.Calendar.DAY_OF_MONTH),
                c.get(java.util.Calendar.HOUR_OF_DAY), c.get(java.util.Calendar.MINUTE)) + raw.substring(bar + 1);
    }
}
