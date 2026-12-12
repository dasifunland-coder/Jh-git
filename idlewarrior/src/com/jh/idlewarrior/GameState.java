package com.jh.idlewarrior;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Map;
import java.util.Random;

/** 전사의 상태와 전투·성장 규칙. 안드로이드 API에 의존하지 않는다. */
public class GameState {
    public static final int EV_LEVEL = 1, EV_STAGE = 2, EV_ITEM = 4, EV_DOWN = 8, EV_HUNGRY = 16, EV_BANK_FULL = 32;
    public static int KILLS_PER_STAGE = 15;
    public static final int OFFLINE_CAP_SEC = 8 * 3600;
    public static final String[] RARITY = {"일반", "고급", "희귀", "영웅", "전설"};
    public static final int[] RARITY_COLOR = {0xFF8A8399, 0xFF4CB860, 0xFF3F8CFF, 0xFFA05BF0, 0xFFFF9A1F};
    static final double[] RARITY_MULT = {1, 1.3, 1.6, 2.4, 3.8};
    /** 등급별 그림 번호 (고급은 일반 그림을 다른 번호로 쓴다) */
    public static final int[] RARITY_ART = {0, 0, 1, 2, 3};
    public static final int RARE = 2, EPIC = 3, LEGEND = 4;
    /** 드랍 등급 확률: 일반 몬스터 / 보스 */
    static final double[] DROP_MOB = {0.50, 0.30, 0.15, 0.045, 0.005}, DROP_BOSS = {0, 0.30, 0.45, 0.20, 0.05};
    public static final String[] SLOT = {"무기", "갑옷", "장신구"};
    public static final int STAGES_PER_ZONE = 5;
    public static final int REBIRTH_STAGE = 30;
    // 기술: 레벨이 되면 배우고, 쿨타임마다 알아서 쓴다
    public static final String[] SKILL = {"강타", "방패 치기", "회오리", "치유의 빛", "광폭화", "번개", "운석"};
    public static final int[] SKILL_LV = {5, 10, 20, 30, 45, 60, 80};
    static final double[] SKILL_CD = {6, 10, 14, 18, 30, 20, 40};
    static final double[] SKILL_DMG = {3, 2, 4.5, 0, 0, 8, 20};
    static final int HEAL = 3, BERSERK = 4, BASH = 1, WHIRL = 2, BOLT = 5, METEOR = 6;
    public static final String[] PET = {"말랑이", "여우", "부엉이", "아기 용", "요정", "마법사 고양이", "시바", "펭귄", "아기 불사조", "꼬마 골렘", "유령 강아지", "토끼 기사", "고슴도치", "아기 유니콘", "마법책", "보물 두더지"};
    public static final String[] ZONE = {"햇살 초원", "속삭이는 숲", "고블린 소굴", "안개 늪지", "고대 묘지", "오크 전초기지", "타는 사막", "잊힌 피라미드", "산호 해안", "버려진 광산", "서리 고원", "저주받은 왕도", "불꽃 화산", "부유섬 군도", "마계 변경", "그림자 계곡", "용들의 무덤", "핏빛 대성당", "수정 미궁", "금단의 마도탑", "하늘 해적 항로", "천공의 성", "그림자 길드", "혼돈의 균열", "붉은 마왕령", "지옥 성채", "용의 둥지", "세계수의 뿌리", "신들의 전장", "종말의 왕좌"};
    static final String[][] ZONE_MON = {
            {"mushroom", "bee", "boar"},
            {"wolf_pup", "spider", "snake"},
            {"kobold", "goblin_archer", "goblin_shaman"},
            {"man_eating_flower", "plant_monster", "lizardman"},
            {"zombie", "ghost", "crow"},
            {"orc_grunt", "gnoll", "troll"},
            {"scorpion", "sand_worm", "desert_bandit"},
            {"mummy", "mimic_chest", "djinn"},
            {"crab", "jellyfish", "pirate_skeleton"},
            {"mine_bat", "mole", "rock_turtle"},
            {"snowman", "ice_wolf", "ice_spirit"},
            {"living_armor", "gargoyle", "cursed_doll"},
            {"fire_imp", "lava_slime", "baby_dragon"},
            {"thunder_bird", "storm_elemental", "griffin"},
            {"demon", "succubus_bat", "cerberus_pup"},
            {"wraith", "eyeball_monster", "shadow_assassin"},
            {"bone_dragon", "unicorn_corrupted", "angel_fallen"},
            {"z17_m0", "z17_m1", "z17_m2", "z17_m3"},
            {"z18_m0", "z18_m1", "z18_m2", "z18_m3"},
            {"z19_m0", "z19_m1", "z19_m2", "z19_m3"},
            {"z20_m0", "z20_m1", "z20_m2", "z20_m3"},
            {"z21_m0", "z21_m1", "z21_m2", "z21_m3"},
            {"z22_m0", "z22_m1", "z22_m2", "z22_m3"},
            {"z23_m0", "z23_m1", "z23_m2", "z23_m3"},
            {"z24_m0", "z24_m1", "z24_m2", "z24_m3"},
            {"z25_m0", "z25_m1", "z25_m2", "z25_m3"},
            {"z26_m0", "z26_m1", "z26_m2", "z26_m3"},
            {"z27_m0", "z27_m2", "z27_m3"},
            {"z28_m0", "z28_m1", "z28_m2", "z28_m3"},
            {"z29_m0", "z29_m1", "z29_m2", "z29_m3"}};
    static final String[] ZONE_BOSS = {"mushroom_king", "treant", "goblin_king", "hydra", "vampire", "orc_warlord", "anubis_guard", "sphinx", "kraken_tentacle", "cyclops", "yeti", "dark_knight", "wyvern", "phoenix_chick", "demon_lord", "lich", "ancient_dragon", "z17_boss", "z18_boss", "z19_boss", "z20_boss", "z21_boss", "z22_boss", "z23_boss", "z24_boss", "z25_boss", "z26_boss", "z27_boss", "z28_boss", "z29_boss"};

    // 저장되는 값
    public long lastSeen;
    public int level = 1, stage = 1, kills, atkUp, hpUp, critUp, spdUp;
    public int wLv, wRar = -1, aLv, aRar = -1, cLv, cRar = -1;
    public long totalKills;
    public double gold, exp;
    public float hunger = 80, mood = 80;
    public boolean boss;
    // 전직과 파티 (환생해도 남는다)
    public int job = -1, topLevel = 1;
    public int ally0, ally1, ally2;   // 동료 레벨. 0이면 아직 합류하지 않았다
    // 추가 훈련과 장비 강화 (환생하면 초기화)
    public int critDmgUp, goldUp, regenUp, enhW, enhA, enhC;
    public int buyN = 1;          // 한 번에 살 훈련 횟수. 0이면 살 수 있는 만큼
    public boolean roam = true;
    public boolean sound;         // 효과음 (다른 앱 위에 떠 있으므로 기본은 꺼짐)
    public boolean haptic = true; // 진동 (강화·득템·보스 처치 손맛, 누를 때 톡)
    // 업적·의뢰·도감용 기록
    public long bossKills, upgrades, feeds, cheers, itemsGot, stageUps;
    public double playSec;
    public String achN = "", qBase = "", seen = "";
    public long qDay;
    public int qDone;
    public double holdAtk;        // 연달아 쓰러져 물러난 스테이지에서, 이만큼 강해질 때까지 보스에 도전하지 않는다   // 싸우는 사이사이 화면 안을 돌아다닌다
    // 환생해도 남는 값
    public int souls, rebirths, bestStage = 1;
    /** 환생 직후 질주: 이 스테이지까지는 공격력이 크게 오르고 한 마리 잡을 때마다 다음 스테이지로 넘어간다 */
    public int dashTo;
    /** 이번 판을 시작할 때의 최고 기록. 이걸 넘으면 신기록 보상 (0이면 첫 판) */
    public int recordFrom;
    public boolean recordHit;
    /** 지금까지 얻은 영혼석 전부 (유물에 써도 줄지 않는다). 영구 보너스와 펫 성장은 이것으로 정한다. */
    public int soulsTotal;
    /** 유물 단계(0이면 아직 못 찾음)와 수련 단계. 저장하기 쉽게 쉼표로 이은 글자로 둔다 */
    public String relics = "", tree = "";
    // 자리를 비운 동안 쌓인 보상 (메뉴에서 보여주고 비운다)
    public int bankSec, pendKills, pendItems, pendStages;
    public double pendGold, pendExp;
    public int pendWards;

    // 실시간 전투용 (저장하지 않음)
    public transient double hp, time, atkAnim = -9, hurtAnim = -9, comboAt = -9, shakeAt = -9;
    public transient ArrayList<Mon> mons = new ArrayList<>();
    /** 바탕화면 전장(화면 전체에서 몬스터가 튀어나오는 연출)을 쓸지. fieldLive는 지금 실제로 보이는 중인지, fieldPts는 튀어나올 자리들. */
    public boolean field = true;
    public transient boolean fieldLive;
    public transient float[] fieldPts;

    // 출격: 바탕화면 전장이 보이는 동안, 전사가 가끔 전투 창 밖으로 뛰쳐나가 아이콘에서 나온 몬스터를 그 자리에서 맞받아친다.
    // 위치와 움직임은 FieldView가 시간으로 그리고, 여기서는 언제 때리고 언제 돌아오는지만 정한다.
    /** 출격해서 상대하는 몬스터. 쓰러뜨린 뒤에도 돌아올 때까지는 남겨 둔다(쓰러지는 모습을 그리려고). 출격 중이 아니면 null. */
    public transient Mon duel;
    /** 출격 시작 시각, 전투 창으로 돌아오는 시각, 바깥에서 마지막으로 휘두른 시각, 상대가 쓰러진 시각 */
    public transient double duelAt = -99, duelHome = -99, duelAtk = -9, duelDied = -99;
    public transient int duelHits, duelSwing;
    public transient String duelDmg;
    public transient boolean duelCrit;
    private transient double nextDuel = 6;
    /** 출격 시간표(초): 뛰쳐나가 맞붙는 데까지, 세 번 휘두르는 때, 상대가 끝까지 버티면 함께 창으로 돌아오는 때 */
    public static final double DUEL_MEET = 0.95, DUEL_LEAD = 3.3, DUEL_BACK = 0.8;
    public static final double[] DUEL_HIT = {1.05, 1.5, 2.0};

    /** 전사가 지금 전투 창 밖(바탕화면)에 나가 있는지. 이때는 전투 창에 전사를 그리지 않는다. */
    public boolean heroAway() { return duel != null && time >= duelAt + 0.12; }
    public transient ArrayList<Fx> fxs = new ArrayList<>();
    public transient ArrayList<Corpse> corpses = new ArrayList<>();
    public transient double feverUntil = -1, flashAt = -9, hitStop;
    public transient int fever, swing;
    // 이동: 남은 몬스터를 정리하면(travelWanted) 새 자리로 걸어간다(travel). 창을 옮기는 일은 서비스가 한다.
    public static final int SFX_HIT = 1, SFX_CRIT = 2, SFX_KILL = 4, SFX_COIN = 8, SFX_LEVEL = 16, SFX_SKILL = 32, SFX_BOSS = 64,
            SFX_FEVER = 128, SFX_DOWN = 256, SFX_SLAM = 512, SFX_GOAL = 1024, SFX_SHOT = 2048,
            // 손맛: 강화 결과·득템 등급·보스 처치 (Sfx가 소리와 진동을 함께 낸다)
            SFX_ENH_OK = 1 << 12, SFX_ENH_BIG = 1 << 13, SFX_ENH_FAIL = 1 << 14, SFX_ENH_BREAK = 1 << 15, SFX_WARD = 1 << 16,
            SFX_RARE = 1 << 17, SFX_EPIC = 1 << 18, SFX_LEGEND = 1 << 19, SFX_BOSS_WIN = 1 << 20;
    public transient int sfx;
    // 깜짝 이벤트: 화면에 잠깐 나타나고, 톡 건드리면 보상을 준다
    public static class Ev {
        public int kind;      // 0 보물 상자, 1 황금 고블린, 2 행운의 보석
        public float x, y;
        public double born, until, hitAt = -9;
        public int taps, dir = 1;
    }
    public static final int EV_CHEST = 0, EV_GOBLIN = 1, EV_GEM = 2, GOBLIN_TAPS = 5;
    public transient Ev ev;
    transient double evT = 40;
    public boolean eventsOn = true;
    public boolean pixel = true;   // 도트 그래픽 (끄면 원래 그림)
    public int evCaught;
    public transient double buffAtkUntil = -1, buffGoldUntil = -1, bossUntil = -1, bossLimit = 30;
    public transient int deathStreak, bossStreak;
    public int bossFails;
    public transient double holdUntil, goalT, guardUntil = -1, jobSkillT = 8;
    public transient boolean travelWanted, travel;
    public transient double lastTravel;
    public transient Mon target;
    public transient int face = 1, combo;
    public transient boolean dead, ready;
    public transient int events;
    private transient double wT, mT, spawnT, reviveT;
    public transient ArrayList<Pop> pops = new ArrayList<>();
    public transient String speech;
    public transient double[] skillT = {3, 5, 7, 9, 11, 13, 15};
    public transient double berserkUntil = -1, castAt = -9;
    public transient int castSkill = -1;
    public transient double speechAt = -99, nextIdle = 8;
    transient Random rnd = new Random();

    public static class Pop {
        public String text; public int color; public boolean big; public double born; public float x;
        /** 흩어져 싸울 때 그 자리 높이 */
        public float dy;
    }

    // ---------- 수치 ----------

    // 몬스터 체력·공격력 = 기본값 × 증가율^(스테이지-1). 기본값은 첫 바퀴가 너무 빨리 끝나지 않게(60스테이지까지 약 20분) 맞췄다 (BalanceSimTest로 확인).
    // final이 아닌 것은 밸런스 시뮬레이션에서 바꿔 보기 위해서다
    static double HP_G = 1.19, ATK_G = 1.16, HP_B = 200, ATK_B = 10;
    public static double monHpAt(int st) { return HP_B * Math.pow(HP_G, st - 1); }
    public static double monAtkAt(int st) { return ATK_B * Math.pow(ATK_G, st - 1); }
    public static double goldAt(int st) { return 5 * Math.pow(1.16, st - 1); }
    public static double expAt(int st) { return 6 * Math.pow(1.13, st - 1); }
    public double expNeed() { return expNeedAt(level); }
    double expNeedAt(int lv) { return 30 * Math.pow(1.17, lv - 1); }

    static double itemBonus(int lv, int rar) { return rar < 0 ? 0 : (0.10 + 0.03 * lv) * RARITY_MULT[rar]; }

    /** 영혼석 하나당 공격력·체력·골드가 5%씩 영구히 오른다 (12/12 3%→5%: 2~3번째 환생 뒤에도 기록을 넘도록). */
    public static double SOUL_PCT = 0.05;
    public double soulMult() { return 1 + SOUL_PCT * soulsTotal; }

    /** 환생할 때마다 동료 펫이 하나씩 합류하고, 한 마리당 공격력이 3% 오른다. */
    public int pets() { return Math.min(rebirths, PET.length); }

    /** 지금 환생하면 받는 영혼석. 스테이지 30부터 가능하다. */
    /** 깊이 갈수록 크게 늘어난다 (30에서 5개, 60에서 약 16개, 100에서 약 77개). 영혼 그릇 유물이 더 늘려 준다 */
    public int rebirthGain() { return stage >= REBIRTH_STAGE ? (int) Math.floor(5 * Math.pow(REB_G, stage - REBIRTH_STAGE) * (1 + 0.05 * relic(9))) : 0; }

    static double REB_G = 1.04;   // 1.035였을 때 150대부터 같은 벽에서 헛환생이 잦았다 (시뮬 12/12)
    /** 지난 최고 기록의 이 비율까지 질주한다 */
    public static double DASH_FRAC = 0.7, DASH_ATK = 3, DASH_TAKEN = 0.1, DASH_LOOT = 10, DASH_LV = 0.8;

    public boolean dashOn() { return dashTo > stage; }

    /** 질주를 마치면 레벨도 지난 최고 레벨의 그만큼까지 따라잡는다 */
    private void dashEnd() {
        dashTo = 0;
        int lv = (int) (topLevel * DASH_LV);
        if (level < lv) { level = lv; exp = 0; hp = maxHp(); }
        pop("질주 끝! Lv." + level + "부터 진짜 승부", 0xFF7CE0FF, WX, true);
    }

    /** 지금 환생하면 다음 판 공격력이 몇 % 오르는지 (영혼석 영구 보너스 + 새 펫) */
    public double rebirthAtkGain() {
        int gain = rebirthGain();
        if (gain == 0) return 0;
        double now = soulMult() * (1 + petBonus());
        int st = soulsTotal, rb = rebirths;
        soulsTotal += gain; rebirths++;
        double next = soulMult() * (1 + petBonus());
        soulsTotal = st; rebirths = rb;
        return next / now - 1;
    }

    /** 환생 단추 옆에 보여 줄 미리보기 */
    public String rebirthPreview() {
        int gain = rebirthGain();
        if (gain == 0) return "스테이지 " + REBIRTH_STAGE + "부터 환생할 수 있어요";
        int dash = Math.max(startStage(), (int) (bestStage * DASH_FRAC));
        return "지금 환생하면 영혼석 " + gain + "개 · 다음 판 공격력 +" + Math.round(rebirthAtkGain() * 100) + "%\n"
                + "스테이지 " + dash + "까지 질주 · " + bestStage + " 넘으면 신기록 보상";
    }

    /** 스테이지가 오를 때마다 부른다. 지난 판들의 최고 기록을 넘으면 영혼석을 준다 */
    void record() {
        if (stage <= bestStage) return;
        bestStage = stage;
        if (recordFrom <= 0 || stage <= recordFrom) return;
        if (!recordHit) {
            recordHit = true;
            int b = Math.max(3, (int) (5 * Math.pow(1.035, stage - REBIRTH_STAGE) / 4));
            addSouls(b);
            if (ready) {
                pop("신기록! 영혼석 +" + b, 0xFFFFE14D, WX, true);
                fx("fx_levelup", WX, GROUND - 34, 90, 0.9, true, false);
                fx("fx_glitter", WX, GROUND - 24, 70, 0.8, false, false);
                flashAt = time; sfx |= SFX_LEVEL;
                say(Lines.RECORD);
            }
        } else {
            int b = 1 + stage / 50;
            addSouls(b);
            if (ready) pop("신기록 " + stage + " · 영혼석 +" + b, 0xFFB8F0FF, WX, false);
        }
    }

    public String rebirth() {
        int gain = rebirthGain();
        if (gain == 0) return "스테이지 " + REBIRTH_STAGE + "부터 환생할 수 있어요";
        int prevBest = bestStage;
        addSouls(gain);
        rebirths++;
        level = 1; stage = startStage(); kills = 0; atkUp = 0; hpUp = 0; critUp = 0; spdUp = 0; critDmgUp = 0; goldUp = 0; regenUp = 0; enhW = enhA = enhC = 0; holdAtk = 0;
        wLv = aLv = cLv = 0; wRar = aRar = cRar = -1; insW = insA = insC = 0;
        gold = 0; exp = 0; boss = false; dead = false;
        hp = maxHp();
        resetBattle();
        dashTo = Math.max(stage, (int) (prevBest * DASH_FRAC));
        recordFrom = prevBest; recordHit = false;
        events |= EV_STAGE;
        if (ready && dashOn()) pop("질주! 스테이지 " + dashTo + "까지", 0xFF7CE0FF, WX, true);
        log(rebirths + "번째 환생! 영혼석 +" + gain);
        String pet = rebirths <= PET.length ? " 동료 " + PET[rebirths - 1] + " 합류!" : "";
        return "환생 완료! 영혼석 +" + gain + "." + pet + (dashOn() ? " 스테이지 " + dashTo + "까지 질주!" : "");
    }

    // ---------- 업적 · 의뢰 · 도감 ----------

    /** 업적과 의뢰가 세는 값. 순서는 Goals.TYPE_KO 와 같다. */
    public long stat(int type) {
        switch (type) {
            case 0: return totalKills;
            case 1: return bestStage;
            case 2: return bossKills;
            case 3: return topLevel;
            case 4: return upgrades;
            case 5: return (long) (playSec / 3600);
            case 6: return cheers;
            case 7: return itemsGot;
            case 8: return rebirths;
            case 9: return pets();
            case 10: return feeds;
            default: return stageUps;
        }
    }

    private static long[] csv(String s, int n) {
        long[] a = new long[n];
        String[] p = s.isEmpty() ? new String[0] : s.split(",");
        for (int i = 0; i < n && i < p.length; i++) try { a[i] = Long.parseLong(p[i]); } catch (NumberFormatException ignored) { }
        return a;
    }

    private static String csv(long[] a) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < a.length; i++) b.append(i > 0 ? "," : "").append(a[i]);
        return b.toString();
    }

    /** 종류별로 이미 달성한 업적 수. */
    public int achCount(int type) { return (int) csv(achN, Goals.ACH_GOAL.length)[type]; }

    public int achTotal() { int n = 0; for (long[] g : Goals.ACH_GOAL) n += g.length; return n; }
    public int achDone() { int n = 0; for (long v : csv(achN, Goals.ACH_GOAL.length)) n += v; return n; }

    /** 다음 업적 한 줄: "이름 (진행/목표)". 다 깼으면 null. */
    public String achNext(int type) {
        int n = achCount(type);
        if (n >= Goals.ACH_GOAL[type].length) return null;
        return Goals.ACH_NAME[type][n] + "  " + Goals.TYPE_KO[type] + " " + fmt(stat(type)) + "/" + fmt(Goals.ACH_GOAL[type][n]);
    }

    /** 오늘의 의뢰 세 개의 번호 (날짜가 같으면 늘 같다). */
    public int[] quests() {
        Random r = new Random(qDay * 7919 + 13);
        int[] q = new int[3];
        for (int i = 0; i < 3; i++) {
            for (int tries = 0; tries < 50; tries++) {
                q[i] = r.nextInt(Goals.Q_TYPE.length);
                boolean dup = false;
                for (int j = 0; j < i; j++) if (Goals.Q_TYPE[q[j]] == Goals.Q_TYPE[q[i]]) dup = true;
                if (!dup) break;
            }
        }
        return q;
    }

    public long questProgress(int slot) {
        int q = quests()[slot];
        return Math.min(Goals.Q_GOAL[q], Math.max(0, stat(Goals.Q_TYPE[q]) - csv(qBase, 3)[slot]));
    }

    public boolean questDone(int slot) { return (qDone & (1 << slot)) != 0; }

    public String questText(int slot) {
        int q = quests()[slot];
        return (questDone(slot) ? "✓ " : "") + Goals.Q_GIVER[q] + ": " + Goals.Q_LINE[q] + "\n   " + Goals.TYPE_KO[Goals.Q_TYPE[q]] + " "
                + questProgress(slot) + "/" + Goals.Q_GOAL[q];
    }

    /** 날짜가 바뀌면 의뢰를 새로 받고, 달성한 업적·의뢰의 보상을 준다. 1초에 한 번쯤 부른다. */
    private void goals(long now) {
        long day = (now + 9 * 3600000L) / 86400000L;   // 한국 시간 자정 기준
        if (day != qDay) {
            qDay = day; qDone = 0;
            int[] q = quests();
            qBase = csv(new long[]{stat(Goals.Q_TYPE[q[0]]), stat(Goals.Q_TYPE[q[1]]), stat(Goals.Q_TYPE[q[2]])});
        }
        for (int i = 0; i < 3; i++) {
            int q = quests()[i];
            if (questDone(i) || questProgress(i) < Goals.Q_GOAL[q]) continue;
            qDone |= 1 << i;
            double g = goldAt(bestStage) * 150 * soulMult();
            gold += g;
            sfx |= SFX_GOAL;
            pop("의뢰 완료! +" + fmt(g) + "G", 0xFF7CE0FF, WX, true);
            if (qDone == 7) { addSouls(1); pop("오늘의 의뢰 완수! 영혼석 +1", 0xFFFFE14D, WX, true); }
        }
        long[] n = csv(achN, Goals.ACH_GOAL.length);
        boolean changed = false;
        for (int t = 0; t < n.length; t++) {
            // 한 번에 하나씩만 터뜨려서 오래 한 사람도 팝업이 줄줄이 쏟아지지 않게 한다
            if (n[t] < Goals.ACH_GOAL[t].length && stat(t) >= Goals.ACH_GOAL[t][(int) n[t]]) {
                String name = Goals.ACH_NAME[t][(int) n[t]];
                n[t]++; changed = true;
                double g = goldAt(bestStage) * 40 * soulMult();
                gold += g;
                if (ready && !changed2) { sfx |= SFX_GOAL; pop("업적: " + name, 0xFFFFE14D, WX, true); fx("fx_glitter", WX, GROUND - 40, 60, 0.7, false, false); }
                changed2 = true;
            }
        }
        changed2 = false;
        if (changed) achN = csv(n);
    }
    private transient boolean changed2;

    private void see(String key) { if (("," + seen + ",").indexOf("," + key + ",") < 0) seen = seen.isEmpty() ? key : seen + "," + key; }
    public boolean hasSeen(String key) { return ("," + seen + ",").indexOf("," + key + ",") >= 0; }
    public int seenCount() { return seen.isEmpty() ? 0 : seen.split(",").length; }

    // ---------- 펫 진화 ----------

    /** 영혼석을 모을수록 펫이 자란다: 20개에 2단계, 60개에 3단계. 단계마다 펫의 공격력 보너스가 커진다. */
    public int petStage() { return soulsTotal >= 60 ? 3 : soulsTotal >= 20 ? 2 : 1; }
    double petBonus() { return (petStage() == 3 ? 0.08 : petStage() == 2 ? 0.05 : 0.03) * pets() * (1 + 0.1 * relic(12)); }

    // ---------- 전직 ----------

    public static final int JOB_LV = 20;
    public static final String[] JOB = {"기사", "광전사", "성기사", "마검사"};
    public static final String[] JOB_TIER = {"", "견습", "정예", "영웅", "전설"};
    static final int[] TIER_LV = {20, 40, 70, 100};

    /** 직업 단계(1~4). 지금까지 찍어 본 최고 레벨로 정해져서 환생해도 내려가지 않는다. 전직 전에는 0. */
    public int tier() {
        if (job < 0) return 0;
        int t = 0;
        for (int lv : TIER_LV) if (topLevel >= lv) t++;
        return t;
    }

    public boolean canJob() { return topLevel >= JOB_LV; }

    public String jobTitle() { return job < 0 ? "떠돌이 전사" : JOB_TIER[tier()] + " " + JOB[job]; }

    /** 전투 화면에서 쓰는 그림 이름의 앞부분. */
    public String look() { return job < 0 || tier() == 0 ? "w" : "c" + job + tier(); }

    public String jobDesc(int j) {
        int t = Math.max(1, job == j ? tier() : 1);
        switch (j) {
            case 0: return "체력 +" + 15 * t + "%, 받는 피해 -" + 6 * t + "%";
            case 1: return "공격력 +" + 12 * t + "%, 공격속도 +" + 5 * t + "%";
            case 2: return "체력 +" + 8 * t + "%, 공격력 +" + 5 * t + "%, 처치 회복 +" + 50 * t + "%";
            default: return "기술 피해 +" + 20 * t + "%, 기술 대기 -" + 8 * t + "%, 치명타 +" + 2 * t + "%";
        }
    }

    public String setJob(int j) {
        if (!canJob()) return "레벨 " + JOB_LV + "부터 전직할 수 있어요";
        if (job == j) return "이미 " + JOB[j] + "예요";
        double k = hp / maxHp();
        job = j;
        hp = maxHp() * k;
        if (ready) { fx("fx_levelup", WX, GROUND - 34, 70, 0.9, true, false); flashAt = time; pop(jobTitle() + "!", 0xFF7CE0FF, WX, true); }
        return jobTitle() + "(으)로 전직했어요! " + jobDesc(j);
    }

    private double jobAtk() { int t = tier(); return job == 1 ? 1 + 0.12 * t : job == 2 ? 1 + 0.05 * t : 1; }
    private double jobHp() { int t = tier(); return job == 0 ? 1 + 0.15 * t : job == 2 ? 1 + 0.08 * t : 1; }
    private double jobTaken() { return job == 0 ? 1 - 0.06 * tier() : 1; }
    private double jobSpeed() { return job == 1 ? 1 + 0.05 * tier() : 1; }
    private double jobSkillDmg() { return job == 3 ? 1 + 0.2 * tier() : 1; }
    private double jobSkillCd() { return job == 3 ? 1 - 0.08 * tier() : 1; }
    private double jobHeal() { return job == 2 ? 1 + 0.5 * tier() : 1; }

    // ---------- 파티 ----------

    public static final String[] ALLY = {"궁수", "마법사", "사제"};
    public static final int[] ALLY_STAGE = {20, 50, 80};
    static final double[] ALLY_COST = {150, 600, 2500};
    public transient double[] allyT = {1, 2, 3}, allyAnim = {-9, -9, -9};
    public transient int[] allyFace = {1, 1, 1};

    public int allyLv(int i) { return i == 0 ? ally0 : i == 1 ? ally1 : ally2; }
    private void setAlly(int i, int v) { if (i == 0) ally0 = v; else if (i == 1) ally1 = v; else ally2 = v; }
    public double allyCost(int i) { return ALLY_COST[i] * Math.pow(1.16, allyLv(i)); }
    double allyPow(int i) { return (1 + 0.1 * (allyLv(i) - 1)) * (1 + 0.1 * relic(13)); }

    /** 동료는 차례대로 풀린다: 궁수 → 마법사(궁수 Lv.5) → 사제(마법사 Lv.5). 조건이 되면 골드를 내고 영입한다. */
    public boolean allyOpen(int i) { return bestStage >= ALLY_STAGE[i] && (i == 0 || allyLv(i - 1) >= 5); }
    public double allyHire(int i) { return ALLY_COST[i] * 5; }

    public String allyNeed(int i) {
        if (bestStage < ALLY_STAGE[i]) return "스테이지 " + ALLY_STAGE[i];
        return ALLY[i - 1] + " Lv.5 필요";
    }

    public String allyDesc(int i) {
        if (allyLv(i) == 0) return allyOpen(i) ? "영입할 수 있어요 (" + fmt(allyHire(i)) + " G)" : allyNeed(i) + (i > 0 && bestStage < ALLY_STAGE[i] ? ", " + ALLY[i - 1] + " Lv.5" : "") + " 조건으로 영입";
        if (i == 0) return "멀리 있는 몬스터를 활로 쏜다 (공격력의 " + Math.round(35 * allyPow(0)) + "%)";
        if (i == 1) return "몬스터 무리를 폭발로 날린다 (공격력의 " + Math.round(60 * allyPow(1)) + "%)";
        return "전사의 체력을 회복시킨다 (" + String.format(java.util.Locale.US, "%.1f", 5 * (1 + 0.06 * (allyLv(2) - 1))) + "%)";
    }

    public String allyUp(int i) {
        if (allyLv(i) == 0) {
            if (!allyOpen(i)) return ALLY[i] + " 영입 조건: " + allyNeed(i);
            if (gold < allyHire(i)) return "골드가 부족해요 (" + fmt(allyHire(i)) + "G 필요)";
            gold -= allyHire(i);
            setAlly(i, 1);
            if (ready) { pop(ALLY[i] + " 합류!", 0xFF7CE0FF, WX, true); fx("fx_levelup", allyX(i), GROUND - 34, 50, 0.9, true, false); sfx |= SFX_GOAL; }
            return ALLY[i] + "이(가) 파티에 합류했어요! " + allyDesc(i);
        }
        double c = allyCost(i);
        if (gold < c) return "골드가 부족해요 (" + fmt(c) + "G 필요)";
        gold -= c;
        setAlly(i, allyLv(i) + 1);
        return ALLY[i] + " Lv." + allyLv(i) + "! " + allyDesc(i);
    }

    /** 영입한 동료가 각자 알아서 싸운다. */
    private void party(double dt) {
        for (int i = 0; i < 3; i++) {
            if (allyLv(i) == 0) continue;
            allyT[i] -= dt;
            if (allyT[i] > 0) continue;
            if (i == 2) {
                if (hp >= maxHp() * 0.9) continue;
                allyT[i] = 4;
                double h = maxHp() * 0.05 * (1 + 0.06 * (allyLv(2) - 1));
                hp = Math.min(maxHp(), hp + h);
                allyAnim[i] = time;
                fx("fx_holy", WX, GROUND - 30, 50, 0.7, true, false);
                pop("+" + fmt(h), 0xFF7CF29C, WX, false);
                continue;
            }
            // 화면에 나온 몬스터 중 하나를 고른다 (궁수는 멀리 있는 쪽, 마법사는 아무나)
            Mon pick = null;
            for (Mon m : mons) {
                if (time - m.born < ENTRY_SEC || m.hp <= 0 || Math.abs(m.x - WX) > 105) continue;
                if (pick == null || (i == 0 ? Math.abs(m.x - WX) > Math.abs(pick.x - WX) : rnd.nextInt(3) == 0)) pick = m;
            }
            if (pick == null) { allyT[i] = 0.2; continue; }
            allyAnim[i] = time;
            allyFace[i] = pick.side;
            double dmg = atk() / (time < berserkUntil ? 1.8 : 1) * (0.9 + 0.2 * rnd.nextDouble()) * allyPow(i);
            if (i == 0) {
                allyT[i] = 1.1;
                sfx |= SFX_SHOT;
                shot("fx_arrow", allyX(0), GROUND - 30, (float) pick.x, GROUND - 22, 0.14);
                hit(pick, dmg * 0.35, false, null, 4.5);
            } else {
                allyT[i] = 3.5;
                shot("fx_orb", allyX(1), GROUND - 34, (float) pick.x, GROUND - 22, 0.2);
                fx("fx_boom", (float) pick.x, GROUND - 22, 56, 0.4, false, false);
                double cx = pick.x;
                for (Mon m : new ArrayList<>(mons)) if (time - m.born >= ENTRY_SEC && Math.abs(m.x - cx) <= 28) hit(m, dmg * 0.6, false, null, m == pick ? 8 : 4);
            }
        }
    }

    /** 동료가 서 있는 자리: 전사 뒤쪽 줄. */
    public static float allyX(int i) { return WX + (i == 0 ? -24 : i == 1 ? 32 : -46); }

    /** 동료에게서 몬스터로 날아가는 화살·마법. */
    public static class Shot { public String key; public float x0, y0, x1, y1; public double born, dur; }
    public transient ArrayList<Shot> shots = new ArrayList<>();

    private void shot(String key, float x0, float y0, float x1, float y1, double dur) {
        Shot h = new Shot();
        h.key = key; h.x0 = x0; h.y0 = y0 + dyAt(x0); h.x1 = x1; h.y1 = y1 + dyAt(x1); h.dur = dur; h.born = time;
        shots.add(h);
        if (shots.size() > 12) shots.remove(0);
    }

    /** 자리를 비운 동안의 사냥 속도에 동료의 몫을 어림해 더한다. */
    double partyMult() { return 1 + (ally0 > 0 ? 0.3 * allyPow(0) : 0) + (ally1 > 0 ? 0.25 * allyPow(1) : 0); }

    /** 배부르면(포만감 50% 이상) 공격력 +20%. 배가 꺼져도 벌칙은 없다: 방치해도 손해 보지 않게. */
    public double hungerMult() { return hunger >= 50 ? 1.2 : 1.0; }
    /** 사기가 50% 이상이면 보상 +20%. 떨어져도 벌칙은 없다. */
    public double moodMult() { return mood >= 50 ? 1.2 : 1.0; }

    /** 레벨이 오를수록 능력치가 3%씩 곱으로 붙는다. */
    double levelMult() { return Math.pow(1.03, level - 1); }

    public double atk() {
        double a = rawAtk();
        // 질주 중에는 적어도 3배, 그 스테이지 몹을 두 대에 잡을 만큼 세진다
        return dashOn() ? a * Math.max(DASH_ATK, monHpAt(stage) * swarmScale() * 0.5 / a) : a;
    }

    double rawAtk() {
        return (10 + 3 * (level - 1) + 4 * atkUp) * milestone(atkUp) * levelMult() * (1 + gear(0)) * (1 + 0.5 * gear(2)) * hungerMult()
                * soulMult() * permAtk() * (1 + petBonus()) * jobAtk() * linAtk() * buffAtk() * (time < berserkUntil ? 1.8 : 1) * (time < buffAtkUntil ? 2 : 1);
    }

    public double maxHp() {
        return (120 + 20 * (level - 1) + 30 * hpUp) * milestone(hpUp) * levelMult() * (1 + gear(1)) * (1 + 0.5 * gear(2)) * soulMult() * jobHp() * permHp() * linHp();
    }

    public double critChance() { return 0.05 + 0.01 * critUp + (job == 3 ? 0.02 * tier() : 0) + 0.01 * node(1) + linCrit(); }

    public static final int SPD_MAX = 30;

    /** 한 번 휘두르는 데 걸리는 시간(초). 공격속도 훈련 한 번에 3%씩 빨라진다. */
    public double atkInterval() { return 0.5 / (1 + 0.03 * spdUp) / jobSpeed() / (1 + 0.02 * relic(4)) / linSpd() / buffSpd(); }

    /** 1초에 휘두르는 횟수. */
    public double atkSpeed() { return 1 / atkInterval(); }

    // ---------- 훈련 ----------
    // 방치형 게임에서 흔히 쓰는 짜임새를 따른다: 값은 조금씩, 비용은 곱으로 오르고,
    // 25단계마다 큰 보너스(마일스톤)가 붙으며, 한 번에 1·10·100·최대치를 살 수 있다.

    public static final String[] UP = {"공격", "체력", "치명타", "속도", "치명 피해", "골드", "회복"};
    static final int[] UP_MAX = {0, 0, 45, SPD_MAX, 150, 0, 60};          // 0이면 끝이 없다
    static final double[] UP_BASE = {10, 10, 60, 80, 100, 50, 40}, UP_GROW = {1.13, 1.13, 1.3, 1.25, 1.12, 1.15, 1.15};
    public static final int MILESTONE = 25;

    /** 공격·체력 훈련은 25단계마다 그 능력치가 1.25배가 된다. */
    public static double milestone(int lv) { return Math.pow(1.25, lv / MILESTONE); }

    public int upLv(int k) {
        switch (k) { case 0: return atkUp; case 1: return hpUp; case 2: return critUp; case 3: return spdUp; case 4: return critDmgUp; case 5: return goldUp; default: return regenUp; }
    }

    private void setUp(int k, int v) {
        switch (k) { case 0: atkUp = v; break; case 1: hpUp = v; break; case 2: critUp = v; break; case 3: spdUp = v; break; case 4: critDmgUp = v; break; case 5: goldUp = v; break; default: regenUp = v; }
    }

    public boolean upMaxed(int k) { return UP_MAX[k] > 0 && upLv(k) >= UP_MAX[k]; }

    public double upCost(int kind) { return UP_BASE[kind] * Math.pow(UP_GROW[kind], upLv(kind)); }

    /** 지금 효과를 한 줄로. */
    public String upInfo(int k) {
        switch (k) {
            case 0: return "공격력 +" + 4 * atkUp + (atkUp >= MILESTONE ? " ×" + String.format(java.util.Locale.US, "%.2f", milestone(atkUp)) : "") + " · " + (atkUp / MILESTONE + 1) * MILESTONE + "단계에 ×1.25";
            case 1: return "체력 +" + 30 * hpUp + (hpUp >= MILESTONE ? " ×" + String.format(java.util.Locale.US, "%.2f", milestone(hpUp)) : "") + " · " + (hpUp / MILESTONE + 1) * MILESTONE + "단계에 ×1.25";
            case 2: return "치명타 확률 " + Math.round(critChance() * 100) + "%";
            case 3: return "공격속도 +" + 3 * spdUp + "%";
            case 4: return "치명타 피해 " + Math.round(critMult() * 100) + "%";
            case 5: return "골드 획득 +" + 2 * goldUp + "%";
            default: return "1초마다 체력 " + String.format(java.util.Locale.US, "%.2f", 0.05 * regenUp) + "% 회복";
        }
    }

    public double critMult() { return 2 + 0.02 * critDmgUp + 0.1 * relic(3); }
    public double goldMult() { return (1 + 0.02 * goldUp) * (1 + 0.08 * relic(2)) * (1 + 0.08 * node(9)) * linGold(); }

    // ---------- 장비 강화 ----------
    // 칸(무기·갑옷·장신구)에 붙는 강화라서 더 좋은 장비로 바뀌어도 강화는 남는다.
    // +7까지는 늘 성공한다. 그 위로는 확률이 떨어지고, 실패하면 수호 주문서가 막아 주거나(한 장 씀)
    // 주문서가 없으면 절반은 그대로, 절반은 힘이 흩어져 +7로 떨어진다. 실패할 때마다 다음 확률이 5%씩 오른다(성공하면 초기화).

    public static final int SAFE_ENH = 7, WARD_MAX = 30;
    /** 이만큼 시간이 흐를 때마다(방치 중에도) 수호 주문서가 한 장 쌓인다 */
    public static final double WARD_SEC = 90 * 60;
    /** 수호 주문서: 안전선 위 강화가 실패해도 단계를 지켜 준다 */
    public int wards;
    /** 안전선 위에서 실패한 횟수 (다음 성공률 +5%씩) */
    public int enhPity;
    /** 주문서가 쌓이는 시계 (초) */
    public double wardSec;
    private transient long riskyNs;

    public int enh(int slot) { return slot == 0 ? enhW : slot == 1 ? enhA : enhC; }
    public double enhCost(int slot) { return 300 * Math.pow(1.3, enh(slot)); }
    public boolean enhRisky(int slot) { return enh(slot) >= SAFE_ENH; }
    public double enhRate(int slot) {
        int e = enh(slot);
        if (e < SAFE_ENH) return 1;
        return Math.min(0.95, Math.max(0.2, 0.75 - 0.08 * (e - SAFE_ENH)) + 0.05 * enhPity
                + (hardEnh ? 0.10 : 0) + (scrollMode == 1 && blessScrolls > 0 ? 0.15 : 0));
    }

    /** 강화를 반영한 장비 보너스. 한 단계마다 10%씩, +7을 넘긴 단계는 25%씩 커진다. */
    double gear(int slot) {
        return (slot == 0 ? itemBonus(wLv, wRar) : slot == 1 ? itemBonus(aLv, aRar) : itemBonus(cLv, cRar)) * enhMult(enh(slot));
    }

    static double enhMult(int e) { return 1 + 0.1 * e + 0.15 * Math.max(0, e - SAFE_ENH); }

    private void setEnh(int slot, int v) { if (slot == 0) enhW = v; else if (slot == 1) enhA = v; else enhC = v; }

    /** 강화 결과 한 줄을 채팅창·돌려줄 문구로 */
    private String enhSay(String text, int color) { chat(text, color); return text; }

    public String enhance(int slot) {
        if (itemRarity(slot) < 0) return SLOT[slot] + "이(가) 없어요. 장비를 주운 뒤에 강화할 수 있어요";
        double c = enhCost(slot);
        if (gold < c) return "골드가 부족해요 (" + fmt(c) + "G 필요)";
        boolean risky = enhRisky(slot);
        boolean curse = scrollMode == 2 && curseScrolls > 0, bless = scrollMode == 1 && blessScrolls > 0;
        if (risky || curse) {
            // 위험 강화는 한 번 누를 때 한 번만: 손을 대고 있는 동안 연달아 시도되지 않게 막는다
            long now = System.nanoTime();
            if (now - riskyNs < 350_000_000L) return "위험 강화는 한 번씩 눌러 주세요";
            riskyNs = now;
        }
        String nm = itemName(slot);
        gold -= c;
        upgrades++;
        if (curse) {
            // 저주 주문서: 반반 확률로 +2 또는 -1. 수호 주문서로 막을 수 없다
            curseScrolls--;
            int e0 = enh(slot);
            if (rnd.nextBoolean()) {
                setEnh(slot, e0 + 2);
                if (ready) { flashAt = time; fx("fx_levelup", WX, GROUND - 34, 80, 0.9, true, false); pop(SLOT[slot] + " +" + (e0 + 2) + "!", 0xFFC080FF, WX, true); }
                if (e0 + 2 >= 8) log(nm + " 저주 주문서로 +" + (e0 + 2) + "!");
                sfx |= SFX_ENH_BIG;
                return enhSay(nm + "이(가) 검붉게 빛나며 힘이 솟구칩니다. (+" + (e0 + 2) + ")", 0xFFC080FF);
            }
            setEnh(slot, Math.max(0, e0 - 1));
            if (ready) { shakeAt = time; fx("fx_poof", WX + 14, GROUND - 30, 50, 0.4, false, false); }
            sfx |= SFX_ENH_FAIL;
            return enhSay(nm + "이(가) 검게 물들며 힘을 조금 잃습니다. (+" + enh(slot) + ")", CH_WARN);
        }
        if (bless && !risky) {
            // 축복 주문서: 안전선 아래에서는 한 번에 +1~3 (안전선까지)
            blessScrolls--;
            int up = Math.min(SAFE_ENH - enh(slot), 1 + rnd.nextInt(3));
            setEnh(slot, enh(slot) + up);
            if (ready) { fx("fx_glitter", WX, GROUND - 30, 70, 0.6, false, false); fx("fx_levelup", WX, GROUND - 34, 70, 0.8, true, false); sfx |= SFX_GOAL; }
            sfx |= SFX_ENH_OK;
            return enhSay(nm + "이(가) 한순간 눈부시게 빛납니다. 축복의 힘으로 +" + up + "! (+" + enh(slot) + ")", 0xFFFFF0A0);
        }
        double rate = enhRate(slot);
        if (bless) blessScrolls--;
        if (rnd.nextDouble() < rate) {
            setEnh(slot, enh(slot) + 1);
            int e = enh(slot);
            if (risky) enhPity = 0;
            sfx |= e > SAFE_ENH ? SFX_ENH_BIG : SFX_ENH_OK;
            if (ready) {
                fx("fx_glitter", WX, GROUND - 30, 56, 0.5, false, false);
                if (e > SAFE_ENH) { flashAt = time; fx("fx_levelup", WX, GROUND - 34, 80, 0.9, true, false); pop(SLOT[slot] + " +" + e + "!", enhColor(e), WX, true); }
            }
            if (e >= 8) log(nm + " +" + e + " 강화 성공!");
            chat(nm + "이(가) 한순간 " + enhWord(e) + "으로 빛납니다. (+" + e + ")", enhColor(e));
            return SLOT[slot] + " +" + e + " 강화 성공!" + (e == SAFE_ENH ? " 여기부터는 실패할 수 있어요" : e > SAFE_ENH ? " (" + SLOT[slot] + " 효과 ×" + String.format(java.util.Locale.US, "%.2f", enhMult(e)) + ")" : "");
        }
        enhPity++;
        if (wards > 0) {
            wards--;
            sfx |= SFX_WARD;
            if (ready) fx("fx_shock", WX, GROUND - 30, 50, 0.4, false, false);
            log(nm + " +" + (enh(slot) + 1) + " 강화 실패 (수호 주문서가 막음)");
            chat(nm + "이(가) 잠시 검게 빛나다 수호의 힘으로 원래대로 돌아옵니다.", CH_INFO);
            return "강화 실패… 수호 주문서가 지켜 줬어요 (+" + enh(slot) + " 그대로 · 남은 주문서 " + wards + "장 · 다음 확률 +5%)";
        }
        if (hardEnh) {
            evaporate(slot);
            sfx |= SFX_ENH_BREAK;
            return "강화 실패… " + nm + "이(가) 증발했어요 (하드코어 강화)";
        }
        if (rnd.nextBoolean()) { sfx |= SFX_ENH_FAIL; chat(nm + "이(가) 잠시 떨리다 잠잠해집니다.", CH_INFO); return "강화 실패… 다행히 +" + enh(slot) + " 그대로예요 (다음 확률 +5%)"; }
        sfx |= SFX_ENH_BREAK;
        int lost = enh(slot) - SAFE_ENH;
        log(nm + " +" + (enh(slot) + 1) + " 강화 실패… +" + SAFE_ENH + "로 떨어짐");
        chat(nm + "이(가) 거세게 떨리더니 힘을 잃습니다. (+" + SAFE_ENH + ")", CH_WARN);
        setEnh(slot, SAFE_ENH);
        if (ready) { shakeAt = time; fx("fx_poof", WX + 14, GROUND - 30, 60, 0.5, false, false); pop("강화 파괴! +" + SAFE_ENH, 0xFFFF6B6B, WX, true); }
        return "강화 실패! 힘이 흩어져 +" + SAFE_ENH + "로 떨어졌어요 (-" + lost + "단계) · 수호 주문서가 있으면 막아 줘요";
    }

    /** 강화 수치별 빛깔: +4 하양, +7 하늘, +9 보라, +11 붉은빛, +13 금빛 */
    public static int enhColor(int e) {
        return e >= 13 ? 0xFFFFD34D : e >= 11 ? 0xFFFF5A3C : e >= 9 ? 0xFFB070FF : e >= 7 ? 0xFF5CC8FF : 0xFFE8F4FF;
    }

    /** 시간이 흐르면(방치 중에도) 수호 주문서가 쌓인다. 늘어난 장수. */
    int wardTick(double sec) {
        wardSec += sec;
        int n = 0;
        while (wardSec >= WARD_SEC) { wardSec -= WARD_SEC; if (wards < WARD_MAX) { wards++; n++; } }
        if (wards >= WARD_MAX) wardSec = 0;
        return n;
    }

    public void addWards(int n) { wards = Math.min(WARD_MAX, wards + n); }

    public double feedCost() { return Math.ceil(goldAt(stage) * 12); }

    public int zone() { return ((stage - 1) / STAGES_PER_ZONE) % ZONE.length; }

    /** 지역의 마지막 스테이지 보스는 전용 보스 몬스터가 나온다. */
    public boolean zoneBoss() { return boss && stage % STAGES_PER_ZONE == 0; }

    /** 지금 싸우는 몬스터의 그림 이름. */
    public String monsterKey() {
        return zoneBoss() ? ZONE_BOSS[zone()] : ZONE_MON[zone()][(stage - 1) % ZONE_MON[zone()].length];
    }

    // ---------- 실시간 전투 ----------

    /** 화면에 나와 있는 몬스터 한 마리. */
    public static class Mon {
        public double x, hp, max, hitAt = -9, atkAt = -9, born, stunUntil;
        /** 바탕화면 전장: 튀어나온 자리(화면 비율, 없으면 -1)와 전투 창까지 달려오는 데 걸리는 시간 */
        public float fromX = -1, fromY;
        public double lead;
        /** 아이콘 자리에서 나왔는지 (가장자리에서 나왔으면 false: 아이콘 들썩임을 그리지 않는다) */
        public boolean fromIcon;
        public int side;      // -1 왼쪽, +1 오른쪽
        public int entry;     // 0 화면 밖에서 걸어온다, 1 하늘에서 떨어진다, 2 땅에서 솟는다
        public boolean boss, zoneBoss, golden;
        public boolean fb;    // 필드 보스 (공성전 성주도 덩치·피해 규칙이 같아 함께 켠다)
        public boolean siege; // 공성전 성주
        public String title;  // 필드 보스 이름
        public String key;
        public float lane;    // 앞뒤 줄 (-1 뒤쪽 ~ +1 앞쪽)
        public double chargeAt = -9;   // 보스가 강타를 모으기 시작한 시각 (모으는 중이 아니면 -9)
        public boolean rage;           // 체력이 30% 아래로 떨어진 보스는 분노한다
        boolean summoned, minion;
        int swings;
        double tAtk;
        public boolean moving;   // 걸어오는 중 (그릴 때 통통 뛰게 한다)
        /** 나온 아이콘 던전(없으면 null), 던전 테마 몬스터인지, 밤에 섞여 나왔는지, 알림 습격대인지 */
        public Dun dun;
        public boolean themed, night, raid;
        /** 폭젠에 몰려온 잔몹 (약하고 몫이 작다) */
        public boolean swarm;
    }

    /** 잠깐 떴다 사라지는 이펙트 그림. */
    public static class Fx {
        public String key; public float x, y, size; public double born, dur; public boolean rise, flip;
    }

    /** 쓰러져서 화면 밖으로 날아가는 몬스터. */
    public static class Corpse {
        public String key; public float x, y, vx, vy, size; public double born; public int side; public boolean golden;
    }

    public static final float WX = 100, GROUND = 104;
    static final double ENTRY_SEC = 0.45, REACH = 48;

    private void resetBattle() {
        mons.clear();
        duel = null;
        target = null;
        spawnT = 0.3;
    }

    public static final int FEVER_HITS = 60;

    /** 스테이지가 오를수록 한 번에 몰려오는 수와 잡아야 하는 수가 늘어난다. */
    public void endTravel() {
        travel = false; travelWanted = false;
        lastTravel = time;
        dunShown = null;
        spawnT = 0.2;
    }

    /** 지역 보스(5스테이지마다)는 훨씬 튼튼한 관문이다. */
    static double bossHpMult(int st) { return st % STAGES_PER_ZONE == 0 ? 50 : 6; }
    /** 벽 허물기: 최고 기록 스테이지의 보스에게 질 때마다 그 보스 체력이 WALL_STEP씩 줄어든다(최대 WALL_MAX). 넘으면 원래대로. 환생해도 이어진다 */
    static double WALL_STEP = 0.04, WALL_MAX = 0.4;
    public int wallStage, wallFails;
    public double wallEase() { return stage == wallStage ? 1 - Math.min(WALL_MAX, WALL_STEP * wallFails) : 1; }
    void wallFail() {
        if (stage < bestStage) return;
        if (wallStage != stage) { wallStage = stage; wallFails = 0; }
        wallFails++;
    }
    static double bossSec(int st) { return st % STAGES_PER_ZONE == 0 ? 40 : 30; }
    /** 보스전 남은 시간 비율(0~1). 보스전이 아니면 -1. */
    public double bossLeft() { return boss && hasBoss() ? Math.max(0, (bossUntil - time) / bossLimit) : -1; }

    private boolean hasBoss() { for (Mon m : mons) if (m.boss) return true; return false; }

    /** 바탕화면 전장에서 아직 달려오는 중인 몬스터 수. 이만큼은 자리를 차지하지 않는 것으로 쳐서, 달려오는 시간 때문에 사냥이 느려지지 않게 한다. */
    private int onTheWay() { int n = 0; for (Mon m : mons) if (time < m.born) n++; return Math.min(n, 3); }

    private int maxAlive() { return boss ? 1 : Math.min(14, 3 + stage / 5); }
    public int killsNeed() { return Math.max(5, killsNeed(stage) - relic(11)); }
    static int killsNeed(int st) { return KILLS_PER_STAGE + Math.min(40, st / 2); }

    /** 수가 늘어나는 만큼 한 마리의 체력과 보상은 조금씩 줄인다. */
    double swarmScale() { return swarmScale(stage); }
    static double swarmScale(int st) { return Math.sqrt((double) KILLS_PER_STAGE / killsNeed(st)); }

    public boolean feverOn() { return time < feverUntil; }

    private void spawnOne() {
        Mon m = new Mon();
        m.boss = boss; m.zoneBoss = zoneBoss();
        m.key = boss ? monsterKey() : ZONE_MON[zone()][rnd.nextInt(ZONE_MON[zone()].length)];
        m.golden = !boss && rnd.nextDouble() < 0.04;   // 가끔 황금 몬스터: 튼튼하지만 골드를 잔뜩 준다
        m.max = m.hp = monHpAt(stage) * (boss ? bossHpMult(stage) * wallEase() : swarmScale() * (m.golden ? 4 : 1) * huntPow());
        m.lane = boss ? 0 : rnd.nextFloat() * 2 - 1;
        int l = 0, r = 0;
        for (Mon o : mons) { if (o.side < 0) l++; else r++; }
        m.side = boss ? face : l < r ? -1 : r < l ? 1 : rnd.nextBoolean() ? 1 : -1;
        m.entry = boss ? 0 : rnd.nextInt(3);
        m.x = m.entry == 0 ? WX + m.side * (124 + rnd.nextInt(20)) : WX + m.side * (40 + rnd.nextInt(56));
        m.born = time;
        if (!boss && !m.golden && sky() == SKY_NIGHT && rnd.nextDouble() < 0.3) { m.key = NIGHT_MON[rnd.nextInt(NIGHT_MON.length)]; m.night = true; }
        boolean raid = !boss && raidN > 0;
        if (raid) { raidN--; m.raid = true; }
        if (fieldLive) {
            // 화면 어딘가(아이콘 자리나 가장자리)에서 튀어나와 달려온 뒤에 전투에 낀다
            m.lead = boss ? 1.5 : 0.8 + rnd.nextDouble() * 0.5;
            m.born = time + m.lead;
            m.entry = 0;
            m.x = WX + m.side * (124 + rnd.nextInt(20));
            float[] p = fieldPts;
            if (raid) {
                // 알림 습격대는 상단바(화면 맨 위)에서 뛰어내린다
                m.fromX = 0.1f + rnd.nextFloat() * 0.8f; m.fromY = 0.01f;
            } else if (p != null && p.length >= 2 && rnd.nextDouble() < 0.75) {
                int i = pickIcon(p.length / 2);
                m.fromX = p[i * 2]; m.fromY = p[i * 2 + 1]; m.fromIcon = true;
                dunSpawn(m, i);
                // 창이 비어 있으면 가끔 전사가 직접 그 아이콘까지 뛰쳐나가 맞붙는다
                if (!boss && duel == null && mons.isEmpty() && !dead && !travelWanted && time >= nextDuel) {
                    duel = m; duelAt = time; duelHits = 0; duelDied = -99; duelDmg = null;
                    m.lead = DUEL_LEAD; m.born = time + DUEL_LEAD;
                    duelHome = m.born - 0.05;
                    nextDuel = time + (7 + rnd.nextDouble() * 8) / (1 + 0.1 * node(11));
                    fx("fx_poof", WX, GROUND - 16, 44, 0.35, false, false);
                    pop("출격!", 0xFF7CE0FF, WX, true);
                }
            } else if (rnd.nextBoolean()) {
                m.fromX = rnd.nextBoolean() ? 0.02f : 0.98f; m.fromY = 0.1f + rnd.nextFloat() * 0.8f;
            } else {
                m.fromX = 0.08f + rnd.nextFloat() * 0.84f; m.fromY = rnd.nextBoolean() ? 0.06f : 0.95f;
            }
        }
        if (duel != null && m != duel && m.lead > 0) {
            // 출격 중에 나온 몬스터는 전사가 돌아온 뒤에 도착하도록 그만큼 늦게 튀어나온다
            m.born += Math.max(0, duelHome + 0.3 - m.born);
        }
        m.tAtk = 0.7 + rnd.nextDouble() * 0.6;
        see(m.key);
        mons.add(m);
        if (boss) { bossLimit = bossSec(stage) + relic(6); bossUntil = m.born + bossLimit; }
        if (boss) { sfx |= SFX_BOSS; say(Lines.BOSS_START); fx("fx_warning", WX, 46, 40, 1.1, false, false); }
        if (boss && wallEase() < 1) pop("거듭된 도전에 보스가 지쳤다! 체력 -" + Math.round((1 - wallEase()) * 100) + "%", 0xFF9FD0FF, WX, true);
    }

    /** 같은 쪽에서 이 몬스터보다 전사에 가까운 몬스터 수. 0이면 맨 앞줄이다. */
    private int rank(Mon m) {
        int n = 0;
        for (Mon o : mons) if (o != m && o.side == m.side && Math.abs(o.x - WX) < Math.abs(m.x - WX)) n++;
        return n;
    }

    private boolean inReach(Mon m) { return time - m.born >= ENTRY_SEC && Math.abs(m.x - WX) <= REACH + (m.boss ? 18 : 0); }

    private Mon pickTarget() {
        if (target != null && target.hp > 0 && inReach(target)) return target;
        Mon best = null;
        for (Mon m : mons) {
            if (!inReach(m)) continue;
            // 보던 쪽을 먼저 치고, 그다음 가까운 쪽
            double score = Math.abs(m.x - WX) + (m.side == face ? 0 : 6);
            if (best == null || score < Math.abs(best.x - WX) + (best.side == face ? 0 : 6)) best = m;
        }
        target = best;
        if (best != null) face = best.side;
        return best;
    }

    public void update(double dt) {
        double g0 = gold;
        update0(dt);
        if (gold > g0) huntAcc += gold - g0;
        mkTick(dt);
    }

    private void update0(double dt) {
        if (!ready) { ready = true; hp = maxHp(); resetBattle(); wT = 0.4; }
        // 흩어져 싸우기: 전사가 지금 치는 몬스터 쪽(위·아래)으로 발을 옮긴다
        if (spread > 0) { Mon tg = target; float goal = tg != null && mons.contains(tg) ? monDy(tg) * 0.8f : 0; heroDy += (goal - heroDy) * (float) Math.min(1, dt * 4); }
        else heroDy = 0;
        // 세게 꽂힌 순간에는 시간이 잠깐 느려진다
        if (hitStop > 0) { hitStop -= dt; dt *= 0.12; }
        time += dt;
        playSec += dt;
        decay(dt);
        if (wardTick(dt) > 0 && ready) pop("수호 주문서 +1 (" + wards + "장)", 0xFF9FD0FF, WX, false);
        if (dashTo > 0 && stage >= dashTo) dashEnd();
        for (int i = fxs.size() - 1; i >= 0; i--) if (time - fxs.get(i).born > fxs.get(i).dur) fxs.remove(i);
        for (int i = corpses.size() - 1; i >= 0; i--) if (time - corpses.get(i).born > 0.8) corpses.remove(i);
        for (int i = shots.size() - 1; i >= 0; i--) if (time - shots.get(i).born > shots.get(i).dur) shots.remove(i);
        for (int i = beams.size() - 1; i >= 0; i--) if (time - beams.get(i).born > beamSec(beams.get(i).rar)) beams.remove(i);
        if (level > topLevel) {
            int before = tier();
            topLevel = level;
            if (tier() > before) { flashAt = time; pop(jobTitle() + " 승급!", 0xFF7CE0FF, WX, true); fx("fx_levelup", WX, GROUND - 34, 80, 0.9, true, false); }
        }
        if (!dead && time >= nextIdle) say(Lines.IDLE);
        if (dead) {
            reviveT -= dt;
            if (reviveT <= 0) { dead = false; hp = maxHp(); resetBattle(); wT = 0.6; }
            return;
        }
        if (time - comboAt > 2.5) combo = 0;
        if (regenUp > 0 || node(4) > 0) hp = Math.min(maxHp(), hp + maxHp() * (0.0005 * regenUp + 0.001 * node(4)) * dt);

        // 충전 중에는 모닥불 곁에서 쉬며 싸우지 않는 동안 빠르게 회복한다
        if (resting() && target == null) hp = Math.min(maxHp(), hp + maxHp() * 0.04 * dt);
        tickEvent(dt);
        tickDesk(dt);
        tickChests();
        tickRecap();
        checkTabs();
        potionTick(dt);
        fbTick();
        frenzyTick();
        siegeTick();
        clanTick(dt);
        chatTick(dt);
        buffTick(dt);
        for (int i = loots.size() - 1; i >= 0; i--) if (time - loots.get(i).born > LOOT_LIE + LOOT_FLY) loots.remove(i);
        for (int i = orbs.size() - 1; i >= 0; i--) if (time - orbs.get(i).born > ORB_POP + ORB_FLY) orbs.remove(i);
        if (time - mobComboAt > MOB_GAP) mobCombo = 0;
        if (boss && hasBoss() && time >= bossUntil) {
            // 제한 시간 안에 못 잡으면 보스가 물러난다. 사냥하며 힘을 길러 다시 도전한다.
            for (Mon o : new ArrayList<>(mons)) fx("fx_poof", (float) o.x, GROUND - 24, o.boss ? 70 : 40, 0.4, false, false);
            mons.clear(); target = null;
            boss = false; kills = 0; bossFails++;
            wallFail();
            say(Lines.DEFEATED);
            if (++bossStreak >= 3) {
                // 같은 보스에게 연달아 지면 잠깐 수련한다: 15% 강해지거나 3분이 지날 때까지 보스를 부르지 않는다
                bossStreak = 0;
                holdAtk = baseAtk(); holdUntil = time + 180;
                pop(stage >= REBIRTH_STAGE ? "막혔다면 환생으로 더 강해질 수 있어요" : "보스가 너무 세다! 수련 3분", 0xFF7CE0FF, WX, true);
            } else pop("시간 초과! 더 강해져서 재도전", 0xFFFF9C6B, WX, true);
            spawnT = 0.8;
        }

        // 몬스터가 화면 곳곳에서 나온다
        spawnT -= dt;
        if (roam && !frenzy && !boss && fboss == null && siegeMon == null && !travelWanted && duel == null && time - lastTravel > (fieldLive ? 9 : 40)) travelWanted = true;   // 바탕화면에서는 자주 자리를 옮겨 다닌다
        if (travelWanted && mons.isEmpty() && duel == null) {
            travel = true;   // 서비스가 도착하면 endTravel()을 부른다
            return;
        }
        boolean room = travelWanted || fboss != null || siegeMon != null ? false : boss ? !hasBoss() && mons.isEmpty() : mons.size() - onTheWay() < maxAlive() && kills + mons.size() < killsNeed();
        if (frenzyRoom() && !travelWanted && duel == null) {
            // 폭젠: 한 무리씩 쉴 새 없이 몰려온다
            if (spawnT <= 0) { spawnPack(); spawnT = 0.15 + rnd.nextDouble() * 0.2; }
        } else if (spawnT <= 0 && room) { spawnOne(); spawnT = boss ? 0.5 : (0.1 + rnd.nextDouble() * 0.3) * (mons.size() < maxAlive() / 2 ? 0.5 : 1); }

        // 다가와서 맨 앞줄이 되면 때린다
        for (Mon m : mons) {
            m.moving = false;
            if (time - m.born < ENTRY_SEC) continue;
            if (time < m.stunUntil) { if (m.chargeAt >= 0) { m.chargeAt = -9; m.swings++; pop("저지!", 0xFF7CE0FF, (float) m.x, true); } continue; }
            int rk = rank(m);
            // 몰이 잔몹은 전사 둘레로 다닥다닥 뭉친다 (줄을 서지 않고 밀고 들어온다)
            double want = m.swarm ? WX + m.side * (24 + 4.2 * Math.min(rk, 15) + 8 * spread * Math.abs(m.lane))
                    : WX + m.side * ((m.boss ? 50 : 30) + 12 * rk + 16 * spread * Math.abs(m.lane));   // 흩어지면 위아래 몬스터는 조금 비켜 선다
            double step = (m.swarm ? 115 : 80) * dt;
            if (Math.abs(m.x - want) > step) { m.x += m.x < want ? step : -step; m.moving = true; continue; }
            m.x = want;
            if (rk > (m.swarm ? 2 : 0)) continue;
            m.tAtk -= dt;
            if (m.tAtk > 0) continue;
            boolean heavy = false;
            if (m.boss && m.zoneBoss) {
                // 지역 보스는 세 번에 한 번, 1초 동안 힘을 모았다가 강타를 날린다. 그사이 방패 치기로 멈추면 취소된다.
                if (m.chargeAt < 0 && m.swings % 3 == 2) {
                    m.chargeAt = time; m.tAtk = 1.0;
                    fx("fx_warning", (float) m.x, GROUND - 92, 30, 1.0, false, false);
                    continue;
                }
                if (m.chargeAt >= 0) { heavy = true; m.chargeAt = -9; }
            }
            m.swings++;
            m.tAtk = m.rage ? 0.9 : 1.4;
            double dmg = (m.swarm ? 0.45 : 1) * (m.fb ? maxHp() * 0.035 : monAtkAt(stage) * (m.boss ? 1 : huntPow())) * (m.boss ? 1.8 : 0.75) * (heavy ? 2.5 : 1) * (0.9 + 0.2 * rnd.nextDouble()) * jobTaken() * (1 - 0.02 * relic(14)) * linTaken()
                    * (time < guardUntil ? 0.4 : 1) * (dashOn() ? DASH_TAKEN : 1);
            if (heavy) { shakeAt = time; flashAt = time; fx("fx_slam", WX, GROUND - 14, 80, 0.4, false, false); sfx |= SFX_SLAM; }
            hp -= dmg;
            m.atkAt = time; hurtAnim = time + 0.12;
            pop(fmt(dmg), 0xFFFF6B6B, WX, false);
            if (hp <= 0) {
                hp = 0; dead = true; reviveT = Math.max(1.5, 4 - 0.5 * node(5)); combo = 0; travelWanted = false; travel = false; fever = 0; feverUntil = -1;
                if (boss) { boss = false; kills = 0; }
                sfx |= SFX_DOWN;
                // 가벼운 사망 패널티. 필드 보스·공성전·질주 중에 쓰러진 건 벌칙 없이 다시 도전한다 (보스 체력은 남는다)
                if (fboss == null && siegeMon == null && !dashOn()) deathPenalty();
                if (fboss != null || siegeMon != null) {
                } else if (++deathStreak >= 3 && hunt >= 2 && huntOpen(hunt - 1)) {
                    deathStreak = 0;
                    hunt--;
                    pop("너무 위험해! " + HUNT[hunt] + "(으)로 옮겨요", 0xFF7CE0FF, WX, true);
                } else if (deathStreak >= 3 && stage > 1) {
                    // 같은 곳에서 연달아 쓰러지면 한 스테이지 물러나 힘을 기른다
                    deathStreak = 0;
                    stage--; kills = 0;
                    holdAtk = baseAtk(); holdUntil = time + 180;
                    pop("한 걸음 물러나 수련!", 0xFF7CE0FF, WX, true);
                }
                events |= EV_DOWN;
                if (fieldLive && rnd.nextBoolean()) crackFlag("쓰러진 틈에 영토가 습격당했다!");
                pop("쓰러졌다…", 0xFFFF6B6B, WX, true);
                say(Lines.DEFEATED);
                return;
            }
        }

        if (duel != null) { duelTick(); if (duel != null) return; }   // 전사가 밖에 나가 있는 동안 창 안에서는 칼을 휘두르지 않는다

        party(dt);
        Mon t = pickTarget();
        castSkills(dt, t);
        if (t != null && t.hp <= 0) t = pickTarget();
        jobSkill(dt, t);
        if (t != null && t.hp <= 0) t = pickTarget();
        wT -= dt;
        if (t == null) { wT = Math.max(wT, 0.05); return; }
        if (frenzy) sweep();
        if (wT <= 0) {
            wT = atkInterval() / (feverOn() ? 1.8 : 1);
            boolean crit = rnd.nextDouble() < critChance();
            double dmg = atk() * (0.9 + 0.2 * rnd.nextDouble()) * (crit ? critMult() : 1);
            atkAnim = time;
            swing++;
            if (swing % 3 == 0) {
                sfx |= SFX_SLAM;
                // 세 번째는 내려찍기: 양쪽 앞줄을 한꺼번에 날린다
                fx("fx_slam", WX + face * 22, GROUND - 14, 72, 0.4, false, face < 0);
                shakeAt = time; hitStop = Math.max(hitStop, 0.05);
                for (Mon m : new ArrayList<>(mons)) if (inReach(m) || Math.abs(m.x - WX) < REACH + 14) hit(m, dmg * 1.5 * (1 + 0.2 * node(2)), crit, null, 16);
            } else {
                fx(swing % 3 == 1 ? "fx_slash" : "fx_slash2", WX + face * 26, GROUND - 28, 46, 0.22, false, face < 0);
                // 칼이 닿는 같은 쪽 몬스터는 함께 베인다
                int extra = 0;
                for (Mon m : new ArrayList<>(mons)) {
                    if (m == t || m.side != t.side || extra >= 3 || time - m.born < ENTRY_SEC || Math.abs(m.x - WX) > REACH + 26) continue;
                    hit(m, dmg * 0.6, false, null, 4);
                    extra++;
                }
                hit(t, dmg, crit, null, crit ? 10 : 6);
            }
        }
    }

    /** 출격 중: 정해진 때에 세 번 휘두른다. 쓰러뜨리면 곧장, 버티면 상대와 함께 전투 창으로 돌아온다. */
    private void duelTick() {
        Mon m = duel;
        if (!fieldLive) { endDuel(); return; }   // 바탕화면이 가려지면(다른 앱·접기) 곧장 창으로 돌아온다
        double k = time - duelAt;
        if (m.hp > 0 && duelHits < DUEL_HIT.length && k >= DUEL_HIT[duelHits]) {
            boolean crit = rnd.nextDouble() < critChance(), slam = duelHits == DUEL_HIT.length - 1;
            double dmg = atk() * (0.9 + 0.2 * rnd.nextDouble()) * (crit ? critMult() : 1) * (slam ? 1.6 : 1) * (feverOn() ? 1.3 : 1) * (1 + 0.3 * node(11));
            duelHits++; duelSwing++; duelAtk = time;
            duelDmg = fmt(dmg) + (crit ? "!" : ""); duelCrit = crit;
            if (slam) sfx |= SFX_SLAM;
            hit(m, dmg, crit, null, 0);
            if (m.hp <= 0) { duelDied = time; duelHome = time + 0.35 + DUEL_BACK; }
        }
        if (time >= duelHome) endDuel();
    }

    private void endDuel() {
        Mon m = duel;
        duel = null;
        duelHome = time;
        if (m != null && m.hp > 0 && time < m.born) { m.born = time; m.fromX = -1; }   // 남은 길은 건너뛰고 창 가장자리에서 나타난다
        fx("fx_poof", WX, GROUND - 16, 40, 0.3, false, false);
        wT = Math.min(wT, 0.15);
    }

    /** 몬스터 한 마리에게 피해를 준다. 밀려나고, 번쩍이고, 숫자가 뜬다. */
    private void hit(Mon m, double dmg, boolean crit, String label) { hit(m, dmg, crit, label, 12); }

    private void hit(Mon m, double dmg, boolean crit, String label, double push) {
        if (m.hp <= 0) return;
        m.hp -= dmg;
        m.hitAt = time + 0.05;
        m.x += m.side * push * (m.boss ? 0.25 : m.golden ? 0.6 : 1);
        combo++; comboAt = time;
        sfx |= crit || label != null ? SFX_CRIT : SFX_HIT;
        if (m.boss && m.hp > 0) bossPhase(m);
        if (crit) hitStop = Math.max(hitStop, 0.05);
        if (!feverOn() && ++fever >= FEVER_HITS) {
            fever = 0;
            feverUntil = time + 8;
            sfx |= SFX_FEVER;
            flashAt = time;
            fx("fx_feverburst", WX, GROUND - 36, 110, 0.8, false, false);
            pop("FEVER!!", 0xFFFFE14D, WX, true);
        }
        float ix = (float) (m.x - m.side * 6), iy = GROUND - (m.boss ? 34 : 22);
        fx(crit || label != null ? "fx_crit" : "fx_hit", ix, iy, crit || label != null ? 42 : 26, crit ? 0.35 : 0.25, false, false);
        if (crit || label != null) shakeAt = time;
        // 함께 베인 몬스터까지 숫자를 띄우면 화면이 가려지므로 겨냥한 몬스터와 큰 타격만 보여준다
        // 몰이 잔몹은 숫자를 거의 띄우지 않는다 (콤보 수와 구슬이 주인공)
        if (m.swarm ? crit && rnd.nextInt(4) == 0 : push > 4 || crit || label != null) pop((label != null ? label + " " : "") + fmt(dmg) + (crit ? "!" : ""),
                label != null ? 0xFFFFA23F : crit ? 0xFFFFC21F : 0xFFFFFFFF, (float) m.x, crit || label != null);
        if (m.hp <= 0) onKill(m);
    }

    private void bossPhase(Mon m) {
        if (!m.rage && m.hp < m.max * 0.3) {
            m.rage = true;
            pop("분노!", 0xFFFF6B6B, (float) m.x, true);
            fx("fx_rage", (float) m.x, GROUND - 30, 90, 0.6, false, false);
        }
        if (m.zoneBoss && !m.summoned && m.hp < m.max * 0.55) {
            // 지역 보스는 체력이 반쯤 깎이면 부하를 부른다
            m.summoned = true;
            pop("부하 소환!", 0xFFFF6B6B, (float) m.x, true);
            for (int i = 0; i < 3; i++) {
                Mon a = new Mon();
                a.key = ZONE_MON[zone()][rnd.nextInt(ZONE_MON[zone()].length)];
                a.max = a.hp = monHpAt(stage) * swarmScale();
                a.side = i == 1 ? m.side : -m.side;
                a.entry = 2; a.minion = true;
                a.x = WX + a.side * (44 + rnd.nextInt(40));
                a.born = time; a.tAtk = 1 + rnd.nextDouble();
                a.lane = rnd.nextFloat() * 2 - 1;
                see(a.key);
                mons.add(a);
            }
        }
    }

    // ---------- 직업 전용 기술 ----------

    public static final String[] JOB_SKILL = {"철벽", "난도질", "심판", "마력 폭발"};
    static final double[] JOB_SKILL_CD = {25, 16, 22, 15};

    public String jobSkillDesc(int j) {
        switch (j) {
            case 0: return "철벽: 8초 동안 받는 피해 -60%";
            case 1: return "난도질: 닿는 몬스터 전부를 다섯 번 벤다";
            case 2: return "심판: 화면의 몬스터 전부에 큰 피해, 체력 20% 회복";
            default: return "마력 폭발: 한 마리에 엄청난 피해, 주변에도 퍼진다";
        }
    }

    private void jobSkill(double dt, Mon t) {
        if (job < 0 || tier() == 0) return;
        jobSkillT -= dt;
        if (jobSkillT > 0 || t == null || t.hp <= 0) return;
        jobSkillT = JOB_SKILL_CD[job] * jobSkillCd();
        castSkill = 7; castAt = time; atkAnim = time;
        hitStop = Math.max(hitStop, 0.1); flashAt = time; sfx |= SFX_SKILL;
        double dmg = atk() * jobSkillDmg() * skillMult() * (0.9 + 0.2 * rnd.nextDouble());
        pop(JOB_SKILL[job] + "!", 0xFF7CE0FF, WX, true);
        if (job == 0) {
            guardUntil = time + 8;
            fx("fx_shock", WX, GROUND - 28, 90, 0.6, false, false);
        } else if (job == 1) {
            for (int k = 0; k < 5; k++) fx("fx_slashx", WX + (rnd.nextInt(90) - 45), GROUND - 18 - rnd.nextInt(22), 50, 0.25 + k * 0.06, false, false);
            for (Mon m : new ArrayList<>(mons)) if (time - m.born >= ENTRY_SEC && Math.abs(m.x - WX) <= REACH + 30) hit(m, dmg * 6, false, JOB_SKILL[1], 14);
        } else if (job == 2) {
            fx("fx_holy", WX, GROUND - 40, 130, 0.8, true, false);
            hp = Math.min(maxHp(), hp + maxHp() * 0.2);
            for (Mon m : new ArrayList<>(mons)) if (time - m.born >= ENTRY_SEC) hit(m, dmg * 6, false, JOB_SKILL[2], 10);
        } else {
            fx("fx_boom", (float) t.x, GROUND - 26, 100, 0.5, false, false);
            fx("fx_chain", (float) t.x, GROUND - 30, 90, 0.4, false, false);
            double cx = t.x;
            for (Mon m : new ArrayList<>(mons)) if (m != t && time - m.born >= ENTRY_SEC && Math.abs(m.x - cx) <= 45) hit(m, dmg * 4, false, null, 10);
            hit(t, dmg * 10, false, JOB_SKILL[3], 14);
        }
    }

    public boolean hasSkill(int i) { return level >= SKILL_LV[i]; }

    /** 쿨타임이 끝난 기술을 하나 쓴다. 공격 기술은 칠 몬스터가 있을 때만 쓴다. */
    private void castSkills(double dt, Mon t) {
        boolean cast = false;
        for (int i = 0; i < SKILL.length; i++) {
            if (!hasSkill(i)) continue;
            skillT[i] -= dt;
            if (cast || skillT[i] > 0) continue;
            if (i == HEAL && hp > maxHp() * 0.6) continue;   // 치유는 체력이 깎였을 때만
            if (i != HEAL && i != BERSERK && (t == null || t.hp <= 0)) continue;
            skillT[i] = SKILL_CD[i] * jobSkillCd() * (1 - 0.04 * node(6));
            cast = true;
            castSkill = i; castAt = time;
            if (i == HEAL) {
                double h = maxHp() * 0.35;
                hp = Math.min(maxHp(), hp + h);
                fx("fx_heal", WX, GROUND - 30, 60, 0.8, true, false);
                pop("+" + fmt(h), 0xFF7CF29C, WX, true);
            } else if (i == BERSERK) {
                berserkUntil = time + 8;
                fx("fx_rage", WX, GROUND - 24, 70, 0.7, false, false);
                pop("광폭화!", 0xFFFF6B6B, WX, true);
            } else {
                double dmg = atk() * SKILL_DMG[i] * jobSkillDmg() * skillMult() * (i == METEOR || i == BOLT ? 1 + 0.25 * node(8) : 1) * (0.9 + 0.2 * rnd.nextDouble());
                atkAnim = time;
                hitStop = Math.max(hitStop, 0.08);
                sfx |= SFX_SKILL;
                if (i == METEOR || i == BOLT) flashAt = time;
                if (i == WHIRL || i == METEOR) {
                    // 회오리는 가까운 몬스터 전부, 운석은 화면의 몬스터 전부를 친다
                    if (i == WHIRL) fx("fx_whirl", WX, GROUND - 34, 90, 0.6, false, false);
                    for (Mon m : new ArrayList<>(mons)) {
                        if (time - m.born < ENTRY_SEC) continue;
                        if (i == WHIRL && Math.abs(m.x - WX) > 75) continue;
                        if (i == METEOR) { fx("fx_meteor", (float) m.x - 6, GROUND - 40, 76, 0.35, false, false); fx("fx_crater", (float) m.x, GROUND - 20, 64, 0.6, false, false); }
                        hit(m, dmg, false, SKILL[i]);
                    }
                } else {
                    if (i == BASH) {
                        t.stunUntil = time + 2.5;   // 방패 치기는 몬스터를 잠깐 멈춘다
                        fx("fx_shock", (float) t.x - t.side * 10, GROUND - 24, 50, 0.4, false, false);
                        fx("fx_ko", (float) t.x, GROUND - (t.boss ? 80 : 46), 30, 2.5, false, false);
                    }
                    if (i == 0) fx("fx_slashx", (float) t.x, GROUND - 24, 60, 0.3, false, false);
                    if (i == BOLT) fx("fx_bolt", (float) t.x, GROUND - 42, 84, 0.45, false, false);
                    hit(t, dmg, false, SKILL[i]);
                }
            }
        }
    }

    /** 두 대 안에 잡히는 약한 스테이지는 한 마리 잡을 때마다 바로 다음 스테이지로 넘어간다. 지역 보스 스테이지는 건너뛰지 않는다. */
    /** 광폭화 같은 잠깐의 효과를 뺀 공격력. */
    double baseAtk() { return atk() / (time < berserkUntil ? 1.8 : 1); }

    /** 물러난 뒤에는 15% 강해지거나 3분이 지날 때까지 보스를 부르지 않고 사냥만 한다. */
    public boolean holding() {
        if (holdAtk <= 0) return false;
        if (baseAtk() >= holdAtk * 1.15 || time >= holdUntil) { holdAtk = 0; return false; }
        return true;
    }

    private boolean rush() {
        if (dashOn()) return true;
        double base = atk() / (time < berserkUntil ? 1.8 : 1);
        // 처음 오르는 길은 차근차근 잡게 하고, 환생·후퇴로 이미 가 본 스테이지만 빨리 지나간다
        return stage < bestStage && stage % STAGES_PER_ZONE != 0 && base * 2 >= monHpAt(stage) * swarmScale();
    }

    private void onKill(Mon m) {
        mons.remove(m);
        if (target == m) target = null;
        // 맞은 반대쪽으로 빙글빙글 날아간다
        Corpse c = new Corpse();
        c.key = m.key; c.x = (float) m.x; c.y = monDy(m); c.side = m.side; c.golden = m.golden; c.born = time;
        c.size = m.fb ? 100 : m.boss ? 78 : m.golden ? 48 : m.swarm ? 34 : 40;
        c.vx = m.side * (120 + rnd.nextInt(90)); c.vy = -(150 + rnd.nextInt(90));
        corpses.add(c);
        if (corpses.size() > 16) corpses.remove(0);
        if (!m.swarm || rnd.nextInt(3) == 0) fx(m.boss ? "fx_boom" : "fx_poof", (float) m.x, GROUND - (m.boss ? 30 : 20), m.boss ? 96 : m.swarm ? 28 : 40, m.boss ? 0.6 : 0.35, false, false);
        if (m.boss || m.golden) {
            fx("fx_coins", (float) m.x, GROUND - 30, m.boss ? 44 : 40, 0.7, true, false);
            if (m.golden) fx("fx_glitter", (float) m.x, GROUND - 24, 60, 0.6, false, false);
            shakeAt = time; flashAt = time; hitStop = Math.max(hitStop, m.boss ? 0.3 : 0.08);
        }
        totalKills++;
        sfx |= SFX_KILL | (m.boss || m.golden ? SFX_COIN : 0);
        if (m.boss || m.fb) sfx |= SFX_BOSS_WIN;
        if (m.boss) { bossKills++; fx("fx_chest", (float) m.x, GROUND - 26, 70, 1.0, false, false); }
        if (m.golden) fx("fx_gem", (float) m.x, GROUND - 30, 34, 0.8, true, false);
        if (m.siege) { siegeWin(m); return; }
        if (m.fb) { fbWin(m); return; }
        linKill();
        mobKill(m);
        if (m.minion) { gold += goldAt(stage) * swarmScale(); return; }
        double mm = (m.swarm ? SWARM_LOOT : 1) * moodMult() * (feverOn() ? 2 : 1) * (time < buffGoldUntil ? 3 : 1) * (dashOn() ? DASH_LOOT : 1);
        double sw = m.boss ? 1 : swarmScale();
        double dm = m.dun != null ? 1 + 0.05 * (dunLv(m.dun) - 1) : 1;
        double g = goldAt(stage) * (m.zoneBoss && boss ? 40 : m.boss ? 10 : m.golden ? 12 : 1) * sw * mm * soulMult() * goldMult() * dm * (m.raid ? 3 : 1) * (m.boss ? 1 : huntGold()),
                e = expAt(stage) * (m.boss ? 8 : 1) * sw * moodMult() * dm * skyExp(m) * (dashOn() ? DASH_LOOT : 1) * (m.boss ? 1 : huntExp()) * (m.swarm ? SWARM_EXP * mobBonus() : 1);
        dunKill(m);
        gold += g;
        if (!m.swarm && (m.boss || m.golden || mons.size() < 6 || rnd.nextInt(3) == 0)) pop("+" + fmt(g) + "G", 0xFFFFD34D, (float) m.x, m.golden);
        gainExp(e);
        if (rnd.nextDouble() < (m.boss ? 0.35 : 0.08) * (m.swarm ? 0.25 : 1) * (1 + 0.05 * relic(10)) * huntDrop() * linDrop()) drop(m.boss, true, (float) m.x, 0);
        hp = Math.min(maxHp(), hp + maxHp() * (m.boss ? 1 : 0.08 * sw * jobHeal() * (m.swarm ? 0.3 : 1)));
        if (m.swarm && !boss) {
            // 몰이 잔몹은 네 마리에 한 마리 몫만 스테이지 진행으로 친다
            swarmAcc += SWARM_KILL;
            if (swarmAcc < 1) return;
            swarmAcc -= 1;
        }
        if (m.boss) {
            if (!boss) return;   // 쓰러졌다 일어난 뒤에 남아 있던 보스
            boss = false; kills = 0; stage++;
            stageUps++; deathStreak = 0; bossStreak = 0;
            for (Mon o : mons) o.hp = 0;   // 남은 부하는 함께 사라진다
            for (Mon o : new ArrayList<>(mons)) { fx("fx_poof", (float) o.x, GROUND - 20, 40, 0.35, false, false); }
            mons.clear(); target = null;
            record();
            events |= EV_STAGE;
            pop("STAGE " + stage, 0xFF7CF29C, WX, true);
            say(m.zoneBoss ? Lines.BOSS_WIN : Lines.STAGE_UP);
            if (m.zoneBoss) {
                // 관문을 뚫으면 크게 터진다: 장비 확정, 골드 듬뿍, 수호 주문서
                drop(true, true, (float) m.x, 0);
                addWards(1);
                pop("수호 주문서 +1", 0xFF9FD0FF, WX, false);
                if (rnd.nextDouble() < 0.3) { addRes(1); pop("부활 주문서 +1", 0xFFFFF0A0, WX, false); }
                if (rnd.nextDouble() < 0.15) { if (rnd.nextBoolean()) gainPoly(0, true); else gainDoll(0, true); }
                log("지역 돌파! " + ZONE[zone()] + " (스테이지 " + stage + ")");
                chat("[알림] " + ZONE[zone()] + "에 들어섰습니다.", CH_SYS);
                if (rnd.nextDouble() < 0.25) { blessScrolls = Math.min(SCROLL_MAX, blessScrolls + 1); chat("축복받은 강화 주문서를 얻었습니다.", 0xFFFFF0A0); }
                pop("지역 돌파! " + ZONE[zone()], 0xFFFFE14D, WX, true);
                fx("fx_levelup", WX, GROUND - 34, 90, 0.9, true, false);
                fx("fx_coins", WX, GROUND - 40, 60, 0.9, true, false);
            }
            spawnT = 0.6;
            if (roam) travelWanted = true;
        } else if (boss) {
            // 보스가 나온 뒤에 잡힌 잔몹은 세지 않는다
        } else if (rush()) {
            kills = 0; stage++;
            stageUps++; deathStreak = 0;
            record();
            pop("돌파! STAGE " + stage, 0xFF7CF29C, WX, true);
        } else if (frenzy && m.swarm) {
            kills = Math.min(killsNeed(), kills + 1);   // 폭젠 중에는 보스를 부르지 않는다 (끝나면 바로 나온다)
        } else if (++kills >= killsNeed()) {
            if (holding()) { kills = 0; return; }
            boss = true;
            spawnT = 0.6;
        }
    }

    private void gainExp(double e) {
        exp += e * linExp();
        boolean up = false;
        int before = level;
        while (exp >= expNeed()) { exp -= expNeed(); level++; up = true; }
        for (int i = 0; i < SKILL.length; i++) {
            if (ready && before < SKILL_LV[i] && level >= SKILL_LV[i]) pop("새 기술: " + SKILL[i] + "!", 0xFFFFA23F, WX, true);
        }
        if (up) {
            events |= EV_LEVEL;
            sfx |= SFX_LEVEL;
            if (ready) { hp = maxHp(); fx("fx_levelup", WX, GROUND - 34, 66, 0.9, true, false); pop("LEVEL UP!", 0xFF7CE0FF, WX, true); say(Lines.LEVEL_UP); }
            if (level / 10 > before / 10) log("레벨 " + level / 10 * 10 + " 달성!");
            if (ready) chat("레벨이 올랐습니다. (Lv." + level + ")", CH_SYS);
        }
    }

    /** 장비를 하나 떨군다. 지금 것보다 좋으면 바로 입고, 아니면 골드로 판다. 입었으면 true. */
    private boolean drop(boolean fromBoss, boolean show) { return drop(fromBoss, show, WX, 0); }

    /** 등급을 뽑는다. luck이 클수록 희귀 이상이 잘 나온다 (사냥터·필드 보스). min 아래 등급은 나오지 않는다. */
    int rollRarity(boolean fromBoss, double luck, int min) {
        double[] w = (fromBoss ? DROP_BOSS : DROP_MOB).clone();
        double sum = 0;
        for (int i = 0; i < w.length; i++) { if (i < min) w[i] = 0; else if (i >= RARE) w[i] *= luck; sum += w[i]; }
        double r = rnd.nextDouble() * sum;
        for (int i = 0; i < w.length; i++) { r -= w[i]; if (r < 0) return i; }
        return w.length - 1;
    }

    /** x는 떨어진 자리(200x120 장면 기준). 희귀 이상은 그 자리에 빛기둥이 선다. */
    private boolean drop(boolean fromBoss, boolean show, float x, int min) {
        int slot = rnd.nextInt(3);
        int rar = rollRarity(fromBoss, huntLuck(), min);
        if (rar > offTop) offTop = rar;
        int curLv = slot == 0 ? wLv : slot == 1 ? aLv : cLv, curRar = slot == 0 ? wRar : slot == 1 ? aRar : cRar;
        boolean better = itemBonus(stage, rar) > itemBonus(curLv, curRar);
        if (show && rar >= RARE) beam(x, rar, Items.NAME[slot][rar][stage % 8], !better);
        // 희귀 이상인데 지금 것보다 못하면 가방에 넣어 거래소에 팔 수 있게 한다 (가방이 차면 예전처럼 골드로)
        boolean keep = !better && rar >= RARE && bagAdd(new Trade.Item(slot, rar, stage, 0, rollIns(rar)));
        if (show) {
            lootDrop(x, slot, rar);
            chat(Items.NAME[slot][rar][stage % 8] + "을(를) 얻었습니다." + (better ? "" : keep ? " (가방에 · 거래소에 팔 수 있어요)" : " (팔아서 골드로)"), rar >= RARE ? RARITY_COLOR[rar] : CH_INFO);
        }
        if (keep) return false;
        if (better) {
            // 벗은 희귀 이상 장비도 가방으로 (강화 수치는 부위에 남는다)
            if (curRar >= RARE) bagAdd(new Trade.Item(slot, curRar, curLv, 0, ins(slot)));
            if (slot == 0) { wLv = stage; wRar = rar; } else if (slot == 1) { aLv = stage; aRar = rar; } else { cLv = stage; cRar = rar; }
            setIns(slot, rollIns(rar));
            if (rar >= RARE) log((show ? "" : "💤 ") + RARITY[rar] + " " + Items.NAME[slot][rar][stage % 8] + " 득템!" + (insText(slot) != null ? " (" + insText(slot) + ")" : ""));
            events |= EV_ITEM;
            itemsGot++;
            if (rar >= EPIC) bigFinds++;
            if (show) { pop(RARITY[rar] + " " + SLOT[slot] + "!", RARITY_COLOR[rar], WX, true); say(Lines.NEW_ITEM); }
            return true;
        }
        gold += goldAt(stage) * 3 * RARITY_MULT[rar];
        return false;
    }

    // ----- 득템 빛기둥 -----

    public static class Beam { public float x, dy; public int rar; public double born; public String name; public boolean sold; }
    public transient ArrayList<Beam> beams = new ArrayList<>();
    /** 영웅 이상을 주운 횟수 */
    public long bigFinds;
    /** 이번 방치(catchUp) 동안 나온 가장 높은 등급 (알림용) */
    public transient int offTop = -1;

    public static double beamSec(int rar) { return rar >= LEGEND ? 4.5 : rar >= EPIC ? 3.5 : 2.6; }

    void beam(float x, int rar, String name, boolean sold) {
        Beam b = new Beam();
        b.x = Math.max(12, Math.min(188, x)); b.dy = dyAt(b.x); b.rar = rar; b.born = time; b.name = name; b.sold = sold;
        beams.add(b);
        if (beams.size() > 4) beams.remove(0);
        sfx |= rar >= LEGEND ? SFX_LEGEND : rar >= EPIC ? SFX_EPIC : SFX_RARE;
        if (rar >= EPIC) flashAt = time;
        if (rar >= LEGEND) { shakeAt = time; hitStop = Math.max(hitStop, 0.25); }
    }

    /** 전사가 말풍선으로 한마디 한다. */
    public void say(String[] set) {
        speech = Lines.pick(set, rnd);
        speechAt = time;
        nextIdle = time + 25 + rnd.nextInt(20);
    }

    private void pop(String t, int color, float x, boolean big) {
        Pop p = new Pop();
        p.text = t; p.color = color; p.x = x; p.big = big; p.born = time; p.dy = dyAt(x);
        pops.add(p);
        if (pops.size() > 22) pops.remove(0);
    }

    private void fx(String key, float x, float y, float size, double dur, boolean rise, boolean flip) {
        Fx f = new Fx();
        f.key = key; f.x = x; f.y = y + dyAt(x); f.size = size; f.dur = dur; f.rise = rise; f.flip = flip; f.born = time;
        fxs.add(f);
        if (fxs.size() > 40) fxs.remove(0);
    }

    private void decay(double sec) {
        hunger = (float) Math.max(0, hunger - sec * 100.0 / (6 * 3600));
        mood = (float) Math.max(0, mood - sec * 100.0 / (10 * 3600));
    }

    // ---------- 자리를 비운 동안 ----------

    /** 마지막으로 본 뒤 흐른 시간만큼 방치 보상을 계산해 쌓는다. 실시간 전투 중에는 touch()만 부른다. */
    public void catchUp(long now) {
        long gap = lastSeen == 0 ? 0 : (now - lastSeen) / 1000;
        long prev = lastSeen;
        lastSeen = now;
        offTop = -1;
        fbCatchUp(prev, now);
        mkSettle(now, gap >= 10);
        if (gap < 10) return;
        double m0 = hungerMult();
        decay(gap);
        pendWards += wardTick(gap);
        int room = OFFLINE_CAP_SEC - bankSec;
        int sec = (int) Math.min(gap, Math.max(0, room));
        if (sec <= 0) return;
        if (bankSec < OFFLINE_CAP_SEC && bankSec + sec >= OFFLINE_CAP_SEC) events |= EV_BANK_FULL;
        bankSec += sec;
        // 실제 전투와 같은 규칙을 어림해서, 무리 없이 깰 수 있는 스테이지는 자리를 비운 동안에도 올라간다
        double mult = (m0 + hungerMult()) / 2 / hungerMult();
        double mm = moodMult(), rem = sec, g = 0, e = 0;
        int n = 0, bossN = 0, startStage = stage;
        while (rem > 1) {
            // 사냥하며 레벨이 오르면 더 멀리 갈 수 있으므로 매번 지금 능력치로 다시 따진다
            double avg = atk() * mult * (1 + critChance() * (critMult() - 1));
            // 베기에 함께 맞는 몬스터와 내려찍기, 동료의 몫을 더한 초당 피해
            double dps = avg / atkInterval() * 1.7 * partyMult();
            double hpM = monHpAt(stage) * swarmScale(stage) * huntPow();
            int need = killsNeed(stage);
            double perKill = hpM / dps + 0.25;
            double incoming = monAtkAt(stage) * huntPow() * 0.75 * 2 / 1.4 / (potions > 0 ? 1.6 : 1);
            double bossT = monHpAt(stage) * bossHpMult(stage) * wallEase() / dps;
            boolean canPush = hpM / avg <= 6 && incoming * 12 < maxHp() && stage - startStage < 40 && holdAtk <= 0 && bossT < bossSec(stage) * 0.8;
            double stageTime = need * perKill + bossT + 2;
            double ge, ee;
            if (!canPush || rem < stageTime) {
                // 여기서 막히거나 시간이 모자라면 이 스테이지에서 10분씩 사냥하며 힘을 기른다
                double span = Math.min(rem, 600);
                // 보스에 막혀 있었다면 화면을 보던 사람처럼 그동안 몇 번 도전한 것으로 친다(벽 허물기도 똑같이)
                if (stage >= bestStage && bossT >= bossSec(stage) * 0.8 && span >= 300) { wallFail(); wallFail(); wallFail(); }
                if (incoming * 6 > maxHp()) perKill *= 3;
                int k = (int) (span / perKill);
                rem -= span;
                n += k;
                ge = goldAt(stage) * swarmScale(stage) * k * huntGold();
                ee = expAt(stage) * swarmScale(stage) * k * huntExp();
            } else {
                rem -= stageTime;
                n += need + 1; bossN++;
                ge = goldAt(stage) * (swarmScale(stage) * need * huntGold() + 10);
                ee = expAt(stage) * (swarmScale(stage) * need * huntExp() + 8);
                if (potions > 0) potions = Math.max(0, potions - 2);
                stage++; stageUps++;
            }
            g += ge * mm * soulMult() * goldMult() * (1 + 0.1 * relic(8)) * terrMult(); e += ee * mm;
            gainExp(ee * mm);
        }
        if (n <= 0) return;
        if (stage > startStage) { kills = 0; boss = false; record(); pendStages += stage - startStage; }
        ledgerAdd(Trade.L_IDLE, g);
        gold += g; pendGold += g; pendExp += e; pendKills += n; totalKills += n; bossKills += bossN;
        int rolls = (int) Math.min(40, Math.round(n * 0.08 * 0.6 * huntDrop() * linDrop() + bossN * 0.35));
        for (int i = 0; i < rolls; i++) if (drop(false, false)) pendItems++;
        autoBuy(0.1);
        linAway(n, bossN);
        if (sec >= 600) log("💤 자리 비운 " + (sec >= 3600 ? sec / 3600 + "시간 " : "") + sec % 3600 / 60 + "분 동안 " + n + "마리 처치" + (stage > startStage ? ", 스테이지 " + startStage + "→" + stage : ""));
    }

    // ---------- 깜짝 이벤트 ----------

    private void tickEvent(double dt) {
        if (ev != null) {
            if (ev.kind == EV_GOBLIN) {
                // 잡힐수록 더 빨리 도망 다닌다
                ev.x += ev.dir * (38 + 9 * ev.taps) * dt;
                if (ev.x > 184) ev.dir = -1; else if (ev.x < 16) ev.dir = 1;
            }
            if (time >= ev.until) {
                if (ev.kind == EV_GOBLIN) pop("고블린이 달아났다…", 0xFFB0B0C0, ev.x, false);
                ev = null; evT = (75 + rnd.nextInt(90)) / (1 + 0.1 * node(10));
            }
            return;
        }
        if (!eventsOn || travel || travelWanted || boss) return;
        evT -= dt;
        if (evT > 0) return;
        ev = new Ev();
        double r = rnd.nextDouble();
        ev.kind = r < 0.45 ? EV_CHEST : r < 0.75 ? EV_GOBLIN : EV_GEM;
        ev.born = time;
        ev.dir = rnd.nextBoolean() ? 1 : -1;
        // 전사와 겹치지 않게 양옆에 나타난다
        ev.x = ev.kind == EV_GOBLIN ? (ev.dir > 0 ? 18 : 182) : WX + (rnd.nextBoolean() ? 1 : -1) * (38 + rnd.nextInt(40));
        ev.y = ev.kind == EV_GEM ? 50 : GROUND - 14;
        ev.until = time + (ev.kind == EV_GOBLIN ? 20 : 30);
        sfx |= SFX_COIN;
        pop(ev.kind == EV_CHEST ? "보물 상자다! 톡!" : ev.kind == EV_GOBLIN ? "황금 고블린! 잡아라!" : "행운의 보석! 톡!", 0xFFFFE14D, ev.x, true);
    }

    /** 화면을 톡 건드렸을 때. 이벤트를 맞혔으면 true (메뉴를 열지 않는다). 좌표는 200x120 기준. */
    public boolean tap(float x, float y) {
        Ev e = ev;
        if (e == null || Math.abs(x - e.x) > 24 || Math.abs(y - e.y) > 26) return false;
        e.hitAt = time;
        // 지금 스테이지 하나를 깨면 버는 만큼을 기준으로 준다
        double base = goldAt(stage) * (killsNeed() * swarmScale() + 10) * soulMult() * goldMult();
        if (e.kind == EV_CHEST) {
            double g = base * 4;
            gold += g; ev = null;
            pop("+" + fmt(g) + "G", 0xFFFFD34D, e.x, true);
            fx("fx_coins", e.x, e.y - 10, 60, 0.8, true, false);
            fx("fx_glitter", e.x, e.y, 60, 0.6, false, false);
            if (rnd.nextDouble() < 0.4) drop(true, true);
        } else if (e.kind == EV_GOBLIN) {
            e.taps++;
            if (e.taps < GOBLIN_TAPS) {
                double g = base * 0.6;
                gold += g; e.dir = -e.dir;
                pop("+" + fmt(g) + "G  " + e.taps + "/" + GOBLIN_TAPS, 0xFFFFD34D, e.x, false);
                fx("fx_coins", e.x, e.y - 10, 40, 0.6, true, false);
                sfx |= SFX_COIN | SFX_HIT;
                return true;
            }
            double g = base * 6;
            gold += g; ev = null;
            pop("고블린을 잡았다! +" + fmt(g) + "G", 0xFFFFE14D, e.x, true);
            fx("fx_boom", e.x, e.y - 8, 70, 0.5, false, false);
            fx("fx_coins", e.x, e.y - 14, 64, 0.9, true, false);
            drop(true, true);
            shakeAt = time;
        } else {
            ev = null;
            int k = rnd.nextInt(3);
            if (k == 0) { buffAtkUntil = time + 45; pop("힘의 보석! 45초간 공격 ×2", 0xFFFF8A6B, e.x, true); }
            else if (k == 1) { buffGoldUntil = time + 60; pop("황금의 보석! 60초간 골드 ×3", 0xFFFFD34D, e.x, true); }
            else { fever = 0; feverUntil = time + 12; sfx |= SFX_FEVER; fx("fx_feverburst", WX, GROUND - 36, 110, 0.8, false, false); pop("열광의 보석! FEVER!!", 0xFFFFE14D, e.x, true); }
            fx("fx_glitter", e.x, e.y, 70, 0.7, false, false);
        }
        evCaught++;
        evT = (75 + rnd.nextInt(90)) / (1 + 0.1 * node(10));
        flashAt = time;
        sfx |= SFX_COIN | SFX_LEVEL;
        return true;
    }

    // ---------- 다음 목표 ----------

    private double goalRem;
    private String goalText;

    private void cand(double rem, String text) { if (goalText == null || rem < goalRem) { goalRem = rem; goalText = text; } }

    /** 가장 가까운 다음 보상 한 줄. 항상 '조금만 더'가 보이게 한다. */
    public String nextGoal() {
        goalText = null;
        if (canJob() && job < 0) return "지금 전직할 수 있어요! (전직·파티 탭)";
        for (int i = 0; i < 3; i++) {
            if (allyLv(i) > 0) continue;
            if (bestStage < ALLY_STAGE[i]) cand((ALLY_STAGE[i] - bestStage) / 10.0, "스테이지 " + ALLY_STAGE[i] + "까지 " + (ALLY_STAGE[i] - bestStage) + " 남음 → " + ALLY[i] + " 영입 해금");
            else if (i > 0 && allyLv(i - 1) < 5) cand((5 - allyLv(i - 1)) / 8.0, ALLY[i - 1] + " Lv.5까지 " + (5 - allyLv(i - 1)) + " 남음 → " + ALLY[i] + " 영입 해금");
            else if (gold >= allyHire(i)) return "지금 " + ALLY[i] + "을(를) 영입할 수 있어요! (전직·파티 탭)";
            else cand(0.3 * (1 - gold / allyHire(i)), fmt(allyHire(i) - gold) + " G 더 모으면 → " + ALLY[i] + " 영입");
            break;
        }
        if (!canJob()) cand((JOB_LV - topLevel) / 10.0, "레벨 " + JOB_LV + "까지 " + (JOB_LV - topLevel) + " 남음 → 전직");
        else for (int i = 1; i < TIER_LV.length; i++) if (topLevel < TIER_LV[i]) { cand((TIER_LV[i] - topLevel) / 10.0, "레벨 " + TIER_LV[i] + "까지 " + (TIER_LV[i] - topLevel) + " 남음 → " + JOB_TIER[i + 1] + " 승급"); break; }
        for (int i = 0; i < SKILL_LV.length; i++) if (level < SKILL_LV[i]) { cand((SKILL_LV[i] - level) / 10.0, "레벨 " + SKILL_LV[i] + "까지 " + (SKILL_LV[i] - level) + " 남음 → 기술 「" + SKILL[i] + "」"); break; }
        if (bestStage < REBIRTH_STAGE) cand((REBIRTH_STAGE - bestStage) / 12.0, "스테이지 " + REBIRTH_STAGE + "까지 " + (REBIRTH_STAGE - bestStage) + " 남음 → 환생 해금");
        for (int k = 0; k < 2; k++) {
            int n = MILESTONE - upLv(k) % MILESTONE;
            cand(0.15 + n / 20.0, UP[k] + " 훈련 " + n + "번 더 → " + UP[k] + " ×1.25");
        }
        int gate = ((stage - 1) / STAGES_PER_ZONE + 1) * STAGES_PER_ZONE;
        cand(0.25 + (gate - stage) / 6.0, (gate == stage ? "이번 지역 보스를 잡으면" : "지역 보스까지 " + (gate - stage) + " 스테이지") + " → 장비 확정 + 새 지역");
        return goalText;
    }

    public void touch(long now) {
        lastSeen = now; bankSec = 0;
        if (time >= goalT) { goalT = time + 1; goals(now); }
    }

    public boolean hasPending() { return pendKills > 0 || pendSold > 0; }

    public String takePending() {
        String s = "자리 비운 동안 " + pendKills + "마리 처치! +" + fmt(pendGold) + "G"
                + (pendItems > 0 ? ", 새 장비 " + pendItems + "개" : "") + (pendStages > 0 ? ", 스테이지 +" + pendStages : "")
                + (pendWards > 0 ? ", 수호 주문서 +" + pendWards : "") + (pendFb > 0 ? ", 필드 보스 원정 " + pendFb + "번" : "")
                + (pendSold > 0 ? "\n💰 거래소에서 " + pendSold + "개 팔림 +" + fmt(pendSoldGold) + "G" : "");
        if (pendKills <= 0 && pendSold > 0) s = "💰 자리 비운 동안 거래소에서 " + pendSold + "개 팔렸어요! +" + fmt(pendSoldGold) + "G";
        pendSold = 0; pendSoldGold = 0;
        pendWards = 0; pendFb = 0;
        pendKills = 0; pendItems = 0; pendStages = 0; pendGold = 0; pendExp = 0;
        say(Lines.WELCOME_BACK);
        return s;
    }

    // ---------- 행동 ----------

    public String feed() {
        if (hunger >= 95) return "배불러서 못 먹겠대요! (공격력 +20% 유지 중)";
        double c = feedCost();
        if (gold < c) return "골드가 부족해요 (" + fmt(c) + "G 필요)";
        gold -= c;
        hunger = Math.min(100, hunger + 40);
        feeds++;
        say(Lines.FED);
        return "고기를 든든히 먹었어요! 배부른 동안 공격력 +20% 🍖";
    }

    public String cheer() {
        if (mood >= 95) return "이미 사기가 하늘을 찔러요!";
        mood = 100;
        cheers++;
        say(Lines.CHEERED);
        return "응원을 받고 힘이 솟아요! 📣";
    }

    public String upgrade(int kind) {
        if (upMaxed(kind)) return UP[kind] + " 훈련은 최대예요!";
        if (gold < upCost(kind)) return "골드가 부족해요 (" + fmt(upCost(kind)) + "G 필요)";
        int want = buyN == 0 ? 1000 : buyN, done = 0, before = upLv(kind);
        while (done < want && !upMaxed(kind) && gold >= upCost(kind)) {
            gold -= upCost(kind);
            setUp(kind, upLv(kind) + 1);
            done++;
        }
        upgrades += done;
        if (kind == 1) hp = Math.min(maxHp(), hp + 30 * done);
        boolean mile = kind <= 1 && upLv(kind) / MILESTONE > before / MILESTONE;
        if (mile && ready) { flashAt = time; sfx |= SFX_LEVEL; pop(UP[kind] + " " + upLv(kind) / MILESTONE * MILESTONE + "단계! ×1.25", 0xFFFFE14D, WX, true); }
        return UP[kind] + " 훈련 +" + done + (mile ? " · 마일스톤 달성, ×1.25!" : "") + " · " + upInfo(kind);
    }

    /** 손에 든 무기 그림 (장비가 없으면 null). */
    public String weaponKey() { return itemArt(0); }

    /** 장비 그림 이름 (없으면 null). 고급은 일반 그림 가운데 다른 번호를 쓴다. */
    public String itemArt(int slot) {
        int rar = itemRarity(slot);
        if (rar < 0) return null;
        return "it_" + "wac".charAt(slot) + RARITY_ART[rar] + "_" + (itemLv(slot) + (rar == 1 ? 4 : 0)) % 8;
    }

    public int itemLv(int slot) { return slot == 0 ? wLv : slot == 1 ? aLv : cLv; }

    public String itemText(int slot) {
        int lv = slot == 0 ? wLv : slot == 1 ? aLv : cLv, rar = slot == 0 ? wRar : slot == 1 ? aRar : cRar;
        if (rar < 0) return SLOT[slot] + ": 없음";
        return SLOT[slot] + ": [" + RARITY[rar] + "] " + Items.NAME[slot][rar][lv % 8] + " +" + lv
                + (enh(slot) > 0 ? " ★" + enh(slot) : "")
                + "  (" + (slot == 0 ? "공격" : slot == 1 ? "체력" : "공격·체력") + " +" + Math.round(gear(slot) * (slot == 2 ? 50 : 100)) + "%)";
    }

    public String itemName(int slot) {
        int lv = itemLv(slot), rar = itemRarity(slot);
        return rar < 0 ? SLOT[slot] : Items.NAME[slot][rar][lv % 8];
    }

    public String itemDesc(int slot) {
        int lv = slot == 0 ? wLv : slot == 1 ? aLv : cLv, rar = slot == 0 ? wRar : slot == 1 ? aRar : cRar;
        return rar < 0 ? "" : Items.DESC[slot][rar][lv % 8];
    }

    public int itemRarity(int slot) { return slot == 0 ? wRar : slot == 1 ? aRar : cRar; }

    // ---------- 첫 5분 안내: 메뉴 탭이 진행에 따라 하나씩 열린다 ----------

    /** 메뉴 탭 이름 (MenuPanel 탭 순서와 같다) */
    public static final String[] TAB = {"성장", "전직·파티", "장비·환생", "사냥", "유물·수련", "목표", "랭킹·혈맹", "변신·공성", "거래소"};
    /** 탭이 열리는 차례 (앞에서부터) */
    public static final int[] TAB_ORDER = {0, 5, 2, 3, 8, 4, 1, 7, 6};
    /** 탭이 열릴 때 한 줄 안내 */
    public static final String[] TAB_HELP = {
            "골드가 모이면 훈련을 눌러 키워요. 누르고 있으면 계속 올라가요",
            "레벨 " + JOB_LV + "에 직업을 고르고, 스테이지 " + 20 + "부터 동료를 영입해요",
            "주운 장비를 강화해요. 스테이지 " + REBIRTH_STAGE + "부터는 환생으로 영구 보너스!",
            "사냥터와 물약·귀환을 정해요. 2시간마다 필드 보스도 나와요",
            "15스테이지마다 수련 점수 1점. 환생해서 얻은 영혼석으로 유물을 찾아요",
            "오늘의 의뢰 셋을 끝내면 영혼석을 받아요. 업적도 여기서 봐요",
            "다른 사람과 기록을 겨루고, 혈맹에 들어가 주간 공성에 힘을 보태요",
            "변신·인형 카드를 모으고, 주간 공성전에 직접 도전해요",
            "희귀 이상 장비는 가방에 모여요. 시세 보고 팔고, 싸게 사서 강화해 되팔아요"};
    public static final int TABS_ALL = (1 << TAB.length) - 1;
    /** 열린 탭(비트), 열렸지만 아직 안 눌러 본 탭(비트). 옛 저장은 load에서 전부 연다 */
    public int tabsOpen = 1, tabsNew;

    /** 탭이 열리는 조건을 채웠는지 */
    public boolean tabReady(int i) {
        switch (i) {
            case 0: return true;
            case 5: return bestStage >= 2;
            case 2: return bestStage >= 6 || wRar >= 0 || aRar >= 0 || cRar >= 0;
            case 3: return bestStage >= 10;
            case 4: return bestStage >= 15 || rebirths > 0 || soulsTotal > 0;
            case 1: return topLevel >= 15 || bestStage >= 18 || job >= 0;
            case 7: return bestStage >= 25 || polyOwned() > 0;
            case 6: return bestStage >= 30 || rebirths > 0 || !nick.isEmpty();
            case 8: return bestStage >= 12 || !bag.isEmpty();
        }
        return true;
    }

    /** 아직 안 열린 탭의 열리는 조건 */
    public static String tabWhen(int i) {
        switch (i) {
            case 5: return "스테이지 2";
            case 2: return "스테이지 6 (첫 장비)";
            case 3: return "스테이지 10";
            case 4: return "스테이지 15";
            case 1: return "레벨 15 또는 스테이지 18";
            case 7: return "스테이지 25";
            case 6: return "스테이지 30";
            case 8: return "스테이지 12 (또는 희귀 장비 줍기)";
        }
        return "";
    }

    public boolean tabOpen(int i) { return (tabsOpen >> i & 1) != 0; }
    public boolean tabIsNew(int i) { return (tabsNew >> i & 1) != 0; }
    public void tabSeen(int i) { tabsNew &= ~(1 << i); }

    /** 다음에 열릴 탭 (다 열렸으면 -1) */
    public int tabNext() {
        for (int i : TAB_ORDER) if (!tabOpen(i)) return i;
        return -1;
    }

    /** 조건을 채운 탭을 연다. 새로 연 탭 번호(없으면 -1) */
    public int checkTabs() {
        if (tabsOpen == TABS_ALL) return -1;
        int got = -1;
        for (int i : TAB_ORDER) {
            if (tabOpen(i) || !tabReady(i)) continue;
            tabsOpen |= 1 << i; tabsNew |= 1 << i; got = i;
            if (ready) {
                pop("🔓 새 메뉴 「" + TAB[i] + "」", 0xFFFFE08A, WX, true);
                sfx |= SFX_COIN;
            }
        }
        return got;
    }

    /** 메뉴 맨 위 안내 한 줄 (할 말이 없으면 null) */
    public String tabTip() {
        if (tabsOpen == TABS_ALL) return null;
        for (int i : TAB_ORDER) if (tabIsNew(i)) return "새 메뉴 「" + TAB[i] + "」이(가) 열렸어요! 눌러 보세요 ✦";
        int nx = tabNext();
        if (tabsOpen == 1) return "전사는 알아서 싸워요. 골드가 모이면 훈련으로 키워 주세요\n다음 메뉴 「" + TAB[nx] + "」은(는) " + tabWhen(nx) + "에 열려요";
        return nx < 0 ? null : "다음 메뉴 「" + TAB[nx] + "」은(는) " + tabWhen(nx) + "에 열려요";
    }

    public String need() {
        if (dashTo > stage) return "환생 질주 중! 스테이지 " + dashTo + "까지 공격력 ×3 💨";
        return null;
    }

    public static String fmt(double v) {
        String[] u = {"", "K", "M", "B", "T", "aa", "bb", "cc", "dd"};
        int i = 0;
        while (v >= 1000 && i < u.length - 1) { v /= 1000; i++; }
        if (i == 0) return String.valueOf((long) Math.floor(v));
        return (v >= 100 ? String.format("%.0f", v) : v >= 10 ? String.format("%.1f", v) : String.format("%.2f", v)) + u[i];
    }

    // ---------- 저장 ----------

    public interface Sink { void put(String k, String v); }

    // ---------- 유물 (환생으로 얻은 영혼석으로 찾고 키우는 영구 보물) ----------

    public static final String[] RELIC = {"낡은 숫돌", "거인의 심장", "황금 주머니", "사냥꾼의 눈", "바람 깃털", "별똥별 조각", "모래시계", "지름길 지도",
            "꿈 베개", "영혼 그릇", "행운 동전", "사냥 나팔", "펫 간식통", "동료의 깃발", "무쇠 방패", "오래된 왕관"};
    /** 유물마다 올릴 수 있는 끝 단계 (0이면 끝이 없다) */
    static final int[] RELIC_MAX = {0, 0, 0, 0, 25, 0, 20, 50, 0, 0, 20, 5, 0, 0, 20, 0};
    private transient int[] relicA, treeA;

    private int[] arr(String str, int n) {
        int[] a = new int[n];
        if (str != null && !str.isEmpty()) {
            String[] p = str.split(",");
            for (int i = 0; i < n && i < p.length; i++) try { a[i] = Integer.parseInt(p[i].trim()); } catch (NumberFormatException ignored) { }
        }
        return a;
    }

    private static String join(int[] a) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < a.length; i++) b.append(i > 0 ? "," : "").append(a[i]);
        return b.toString();
    }

    /** 유물 단계. 못 찾았으면 0. */
    public int relic(int i) {
        if (relicA == null) relicA = arr(relics, RELIC.length);
        return relicA[i];
    }

    private void setRelic(int i, int v) { relic(0); relicA[i] = v; relics = join(relicA); }

    public int relicsFound() { int n = 0; for (int i = 0; i < RELIC.length; i++) if (relic(i) > 0) n++; return n; }
    /** 다음 유물을 찾는 값: 찾을수록 비싸진다 */
    public int relicFindCost() { return (int) Math.ceil(3 * Math.pow(1.6, relicsFound())); }
    /** 유물 한 단계 올리는 값 */
    public int relicUpCost(int i) { return (int) Math.ceil(2 * Math.pow(1.2, relic(i) - 1)); }
    public boolean relicMaxed(int i) { return RELIC_MAX[i] > 0 && relic(i) >= RELIC_MAX[i]; }

    void addSouls(int n) { souls += n; soulsTotal += n; }

    /** 영혼석으로 아직 못 찾은 유물 하나를 무작위로 찾는다. */
    public String relicFind() {
        int found = relicsFound();
        if (found >= RELIC.length) return "유물을 모두 찾았어요";
        int c = relicFindCost();
        if (souls < c) return "영혼석이 부족해요 (" + c + "개 필요 · 환생하면 모여요)";
        souls -= c;
        int k = rnd.nextInt(RELIC.length - found), pick = -1;
        for (int i = 0; i < RELIC.length; i++) if (relic(i) == 0 && k-- == 0) { pick = i; break; }
        setRelic(pick, 1);
        if (ready) { fx("fx_glitter", WX, GROUND - 40, 70, 0.8, false, false); sfx |= SFX_GOAL; }
        return "유물 발견! 「" + RELIC[pick] + "」 " + relicDesc(pick);
    }

    public String relicUp(int i) {
        if (relic(i) == 0) return "아직 못 찾은 유물이에요";
        if (relicMaxed(i)) return RELIC[i] + "은(는) 끝까지 키웠어요";
        int c = relicUpCost(i);
        if (souls < c) return "영혼석이 부족해요 (" + c + "개 필요)";
        souls -= c;
        setRelic(i, relic(i) + 1);
        return RELIC[i] + " Lv." + relic(i) + " · " + relicDesc(i);
    }

    /** 지금 단계의 효과 한 줄 */
    public String relicDesc(int i) { return relicEffect(i, relic(i)); }

    /** 유물마다 무엇을 하는지 한 줄 (단계와 상관없이) */
    static final String[] RELIC_ABOUT = {"단계마다 공격력 +10%", "단계마다 체력 +12%", "단계마다 얻는 골드 +8%", "단계마다 치명타 피해 +10%",
            "단계마다 공격 속도 +2% (25단계까지)", "단계마다 기술 피해 +12%", "단계마다 보스 제한 시간 +1초 (20단계까지)", "환생 뒤 시작 스테이지가 단계만큼 앞당겨짐 (50단계까지, 최고 기록의 절반까지)",
            "단계마다 자리를 비운 동안 모이는 골드 +10%", "단계마다 환생할 때 받는 영혼석 +5%", "단계마다 장비가 떨어질 확률 +5% (20단계까지)", "단계마다 스테이지를 넘기는 데 필요한 처치 수 -1 (5단계까지)",
            "단계마다 펫 보너스 +10%", "단계마다 동료의 피해와 회복 +10%", "단계마다 받는 피해 -2% (20단계까지)", "단계마다 공격력과 체력 +3%"};

    /** 유물 설명 창: 하는 일, 지금 효과, 다음 단계 효과, 비용 */
    public String relicInfo(int i) {
        int l = relic(i);
        if (l == 0) return "? 아직 못 찾은 유물\n「유물 찾기」로 영혼석 " + relicFindCost() + "개를 쓰면 못 찾은 유물 중 하나가 무작위로 나와요. 영혼석은 환생하면 모여요.";
        String max = RELIC_MAX[i] > 0 ? " / " + RELIC_MAX[i] : "";
        return RELIC[i] + "  Lv." + l + max + "\n" + RELIC_ABOUT[i]
                + "\n지금: " + relicEffect(i, l)
                + (relicMaxed(i) ? "\n끝까지 키웠어요" : "\n다음: " + relicEffect(i, l + 1) + "\n비용: 영혼석 " + relicUpCost(i) + "개 (가진 것 " + souls + "개)");
    }

    String relicEffect(int i, int l) {
        switch (i) {
            case 0: return "공격력 +" + 10 * l + "%";
            case 1: return "체력 +" + 12 * l + "%";
            case 2: return "골드 +" + 8 * l + "%";
            case 3: return "치명타 피해 +" + 10 * l + "%";
            case 4: return "공격 속도 +" + 2 * l + "%";
            case 5: return "기술 피해 +" + 12 * l + "%";
            case 6: return "보스 제한 시간 +" + l + "초";
            case 7: return "환생하면 스테이지 " + (1 + l) + "부터 (최고 기록의 절반까지)";
            case 8: return "방치 보상 골드 +" + 10 * l + "%";
            case 9: return "환생 영혼석 +" + 5 * l + "%";
            case 10: return "장비 나올 확률 +" + 5 * l + "%";
            case 11: return "스테이지마다 잡을 수 -" + l;
            case 12: return "펫 보너스 +" + 10 * l + "%";
            case 13: return "동료 피해·회복 +" + 10 * l + "%";
            case 14: return "받는 피해 -" + 2 * l + "%";
            default: return "공격력·체력 +" + 3 * l + "%";
        }
    }

    /** 환생하면 시작하는 스테이지 (지름길 지도) */
    int startStage() { return Math.max(1, Math.min(1 + relic(7), bestStage / 2)); }

    double permAtk() { return (1 + 0.10 * relic(0)) * (1 + 0.03 * relic(15)) * (1 + 0.08 * node(0)); }
    double permHp() { return (1 + 0.12 * relic(1)) * (1 + 0.03 * relic(15)) * (1 + 0.10 * node(3)); }
    double skillMult() { return (1 + 0.12 * relic(5)) * (1 + 0.15 * node(7)); }

    // ---------- 수련 (스테이지 기록과 환생으로 얻는 포인트를 나눠 찍는 네 갈래) ----------

    public static final String[] BRANCH = {"검술", "수호", "기술", "모험"};
    public static final String[] NODE = {"날 세우기", "급소 찌르기", "내려찍기", "단련", "숨 고르기", "오뚝이", "빠른 시전", "주문 증폭", "하늘의 분노", "보물 사냥", "호기심", "출격 대장"};
    public static final int NODE_MAX = 5;

    public int node(int i) {
        if (treeA == null) treeA = arr(tree, NODE.length);
        return treeA[i];
    }

    /** 수련 포인트: 최고 스테이지 15마다 1, 환생할 때마다 1 */
    public int treePoints() { return bestStage / 15 + rebirths; }
    public int treeSpent() { int n = 0; for (int i = 0; i < NODE.length; i++) n += node(i); return n; }
    public int treeLeft() { return treePoints() - treeSpent(); }
    /** 갈래 안에서는 위 칸을 1단계 이상 찍어야 다음 칸이 열린다 */
    public boolean nodeOpen(int i) { return i % 3 == 0 || node(i - 1) > 0; }

    public String treeUp(int i) {
        if (!nodeOpen(i)) return NODE[i - 1] + "을(를) 먼저 찍어야 열려요";
        if (node(i) >= NODE_MAX) return NODE[i] + "은(는) 끝까지 찍었어요";
        if (treeLeft() <= 0) return "수련 포인트가 없어요 (최고 스테이지 15마다, 환생마다 1점)";
        node(0); treeA[i]++; tree = join(treeA);
        return NODE[i] + " Lv." + node(i) + " · " + nodeDesc(i);
    }

    /** 찍은 포인트를 모두 돌려받는다 (공짜) */
    public String treeReset() {
        if (treeSpent() == 0) return "찍은 수련이 없어요";
        treeA = new int[NODE.length]; tree = join(treeA);
        return "수련을 모두 되돌렸어요. 포인트 " + treePoints() + "점";
    }

    public String nodeDesc(int i) { return nodeEffect(i, node(i)); }

    /** 수련 칸 설명 창: 지금 효과, 다음 단계, 해금 조건, 포인트 */
    public String nodeInfo(int i) {
        int l = node(i);
        StringBuilder b = new StringBuilder(BRANCH[i / 3] + " · " + NODE[i] + "  " + l + "/" + NODE_MAX);
        b.append("\n지금: ").append(l == 0 ? "아직 안 찍음" : nodeEffect(i, l));
        if (l < NODE_MAX) b.append("\n다음: ").append(nodeEffect(i, l + 1));
        else b.append("\n끝까지 찍었어요");
        if (!nodeOpen(i)) b.append("\n잠김: 위 칸 「").append(NODE[i - 1]).append("」을(를) 1단계 이상 찍으면 열려요");
        else if (l < NODE_MAX) b.append("\n비용: 수련 포인트 1점 (남은 ").append(treeLeft()).append("점)");
        return b.toString();
    }

    /** 기술 설명 */
    public String skillInfo(int i) {
        String what;
        switch (i) {
            case 0: what = "눈앞의 몬스터 하나를 세게 벤다 (공격력의 " + fmtX(SKILL_DMG[0]) + "배)"; break;
            case 1: what = "방패로 쳐서 피해(" + fmtX(SKILL_DMG[1]) + "배)를 주고 2.5초 동안 기절시킨다"; break;
            case 2: what = "빙글 돌며 가까운 몬스터 전부를 벤다 (" + fmtX(SKILL_DMG[2]) + "배)"; break;
            case 3: what = "체력이 60% 아래일 때 최대 체력의 35%를 회복한다"; break;
            case 4: what = "8초 동안 공격이 거세진다"; break;
            case 5: what = "번개로 한 마리를 내리친다 (" + fmtX(SKILL_DMG[5]) + "배)"; break;
            default: what = "운석을 떨어뜨려 화면의 몬스터 전부를 친다 (" + fmtX(SKILL_DMG[6]) + "배)"; break;
        }
        String cd = "대기 " + Math.round(SKILL_CD[i] * jobSkillCd() * (1 - 0.04 * node(6))) + "초 · 알아서 써요";
        return SKILL[i] + (hasSkill(i) ? "" : "  (레벨 " + SKILL_LV[i] + "에 배움, 지금 Lv." + level + ")") + "\n" + what + "\n" + cd;
    }

    private static String fmtX(double v) { return v == Math.floor(v) ? String.valueOf((int) v) : String.valueOf(v); }

    String nodeEffect(int i, int l) {
        switch (i) {
            case 0: return "공격력 +" + 8 * l + "%";
            case 1: return "치명타 확률 +" + l + "%";
            case 2: return "세 번째 내려찍기 피해 +" + 20 * l + "%";
            case 3: return "체력 +" + 10 * l + "%";
            case 4: return "1초마다 체력 " + String.format(java.util.Locale.US, "%.1f", 0.1 * l) + "% 회복";
            case 5: return "쓰러진 뒤 " + String.format(java.util.Locale.US, "%.1f", Math.max(1.5, 4 - 0.5 * l)) + "초 만에 일어남";
            case 6: return "기술 대기 시간 -" + 4 * l + "%";
            case 7: return "기술 피해 +" + 15 * l + "%";
            case 8: return "번개·운석 피해 +" + 25 * l + "%";
            case 9: return "골드 +" + 8 * l + "%";
            case 10: return "깜짝 이벤트 " + 10 * l + "% 더 자주";
            default: return "출격 피해 +" + 30 * l + "%, 더 자주 출격";
        }
    }

    // ---------- 바탕화면 특화: 아이콘 던전·영토·폰 날씨·알림 상자·잠깐 요약 ----------

    /** 아이콘 던전의 테마. 앱 이름을 쓰지 않고 쓰임새(범주)로만 나눈다. */
    public static final String[] THEME = {"수다", "사진", "영상", "음악", "놀이", "길찾기", "소식", "업무"};
    public static final String[] THEME_DUN = {"수다쟁이 박쥐 굴", "눈알 괴물 둥지", "밤샘 유령 저택", "노래새 둥지", "뽑기 미믹 창고", "길잃은 두더지 굴", "소문 까마귀 탑", "야근 갑옷 성"};
    public static final String[] THEME_MON = {"mine_bat", "eyeball_monster", "ghost", "thunder_bird", "mimic_chest", "mole", "crow", "living_armor"};
    public static final int[] THEME_COLOR = {0xFFFFC21F, 0xFF4FC3F7, 0xFFB388FF, 0xFFFF80AB, 0xFF69F0AE, 0xFFFFAB40, 0xFF90A4AE, 0xFFEF5350};
    /** 밤에 섞여 나오는 몬스터 */
    static final String[] NIGHT_MON = {"ghost", "wraith", "mine_bat", "crow", "eyeball_monster"};
    /** 깃발을 꽂는 데 필요한 처치 수, 금 간 영토를 되찾는 데 필요한 처치 수, 되찾을 시간(초, 바탕화면이 보이는 동안만 흐른다) */
    public static final int FLAG_KILLS = 12, RETAKE_KILLS = 5, TERR_MAX = 20;
    public static final double RAID_SEC = 600;

    /** 아이콘 하나에 딸린 던전. st: 0 깃발 없음, 1 깃발(영토), 2 금 감(습격당함) */
    public static class Dun {
        public String id;
        public int theme, kills, opens, cp, st, retake;
        public transient double raidLeft = RAID_SEC, flagAt = -9;
        /** 마지막으로 몬스터가 나온 아이콘 자리 (화면 비율, 모르면 -1) */
        public transient float fx = -1, fy;
    }

    /** 저장: id,테마,처치,앱 연 횟수,깃발 진행,상태,되찾기;... */
    public String dungeons = "";
    private transient java.util.LinkedHashMap<String, Dun> dunA;
    /** 바탕화면 전장의 아이콘 자리(fieldPts)마다 던전 id와 테마 힌트(-1이면 id로 정한다). 서비스가 채운다. */
    public transient String[] fieldIds;
    public transient int[] fieldHint;
    private transient boolean dunDirty;
    private transient double raidT = 240, dunSaveT;
    private transient String dunShown;

    private java.util.LinkedHashMap<String, Dun> dunMap() {
        if (dunA == null) {
            dunA = new java.util.LinkedHashMap<>();
            if (dungeons != null && !dungeons.isEmpty()) for (String e : dungeons.split(";")) {
                String[] f = e.split(",");
                if (f.length < 6) continue;
                try {
                    Dun d = new Dun();
                    d.id = f[0]; d.theme = Integer.parseInt(f[1]) & 7; d.kills = Integer.parseInt(f[2]); d.opens = Integer.parseInt(f[3]);
                    d.cp = Integer.parseInt(f[4]); d.st = Integer.parseInt(f[5]); d.retake = f.length > 6 ? Integer.parseInt(f[6]) : 0;
                    dunA.put(d.id, d);
                } catch (NumberFormatException ignored) { }
            }
        }
        return dunA;
    }

    private void dunSave() {
        java.util.LinkedHashMap<String, Dun> m = dunMap();
        // 너무 많아지면 가장 덜 싸운 던전부터 잊는다 (깃발이 있는 곳은 남긴다)
        while (m.size() > 60) {
            Dun low = null;
            for (Dun d : m.values()) if (d.st == 0 && (low == null || d.kills + d.opens * 4 < low.kills + low.opens * 4)) low = d;
            if (low == null) break;
            m.remove(low.id);
        }
        StringBuilder b = new StringBuilder();
        for (Dun d : m.values()) {
            if (b.length() > 0) b.append(';');
            b.append(d.id).append(',').append(d.theme).append(',').append(d.kills).append(',').append(d.opens).append(',')
                    .append(d.cp).append(',').append(d.st).append(',').append(d.retake);
        }
        dungeons = b.toString();
        dunDirty = false;
    }

    static String cleanId(String id) { return id.replace(',', '_').replace(';', '_'); }

    /** id로 정하는 테마 (범주를 모를 때). 같은 아이콘은 늘 같은 테마다. */
    static int themeOf(String id) { int h = id.hashCode(); h ^= h >>> 16; return (h & 0x7FFFFFFF) % THEME.length; }

    public Dun dun(String id, int hint) {
        id = cleanId(id);
        Dun d = dunMap().get(id);
        if (d == null) {
            d = new Dun();
            d.id = id;
            d.theme = hint >= 0 ? hint % THEME.length : themeOf(id);
            dunMap().put(id, d);
            dunDirty = true;
        } else if (hint >= 0 && d.theme != hint % THEME.length && d.kills == 0) { d.theme = hint % THEME.length; dunDirty = true; }
        return d;
    }

    /** 이미 있는 던전만 찾는다 (그릴 때 쓴다). */
    public Dun dunIf(String id) { return id == null ? null : dunMap().get(cleanId(id)); }

    /** 던전 레벨: 그 아이콘에서 나온 몬스터를 많이 잡을수록, (연동판) 그 앱을 많이 열수록 오른다. */
    public static int dunLv(Dun d) { return d == null ? 1 : Math.min(30, 1 + (int) Math.sqrt((d.kills + d.opens * 4) / 6.0)); }

    /** 앱을 한 번 열었다 (아이콘 연동판에서만 알 수 있다). */
    public void dunOpen(String id, int hint, int n) {
        Dun d = dun(id, hint);
        int before = dunLv(d);
        d.opens += n;
        dunDirty = true;
        if (dunLv(d) > before && ready) pop(THEME_DUN[d.theme] + " Lv." + dunLv(d) + "!", THEME_COLOR[d.theme], WX, false);
    }

    /** 이 시각 뒤에 깃발을 꽂았거나 되찾은 던전들 (잠깐 보여 줄 것) */
    public ArrayList<Dun> dunsRecent(double since) {
        ArrayList<Dun> out = new ArrayList<>();
        for (Dun d : dunMap().values()) if (d.flagAt >= since && d.flagAt <= time) out.add(d);
        return out;
    }

    public int territory() { int n = 0; for (Dun d : dunMap().values()) if (d.st == 1) n++; return n; }
    public int dungeonCount() { return dunMap().size(); }
    public Dun topDun() { Dun b = null; for (Dun d : dunMap().values()) if (b == null || dunLv(d) > dunLv(b)) b = d; return b; }
    /** 영토 보너스: 깃발 하나에 방치 수익 +3% (최대 20곳) */
    public double terrMult() { return 1 + 0.03 * Math.min(TERR_MAX, territory()); }

    /** 몬스터가 나올 아이콘을 고른다: 금 간 영토(되찾기)와 레벨 높은 던전에서 더 자주 나온다. */
    private int pickIcon(int n) {
        String[] ids = fieldIds;
        if (ids == null || ids.length < n) return rnd.nextInt(n);
        if (rnd.nextDouble() < 0.5) {
            int cnt = 0, pick = -1;
            for (int i = 0; i < n; i++) { Dun d = dunIf(ids[i]); if (d != null && d.st == 2 && rnd.nextInt(++cnt) == 0) pick = i; }
            if (pick >= 0) return pick;
        }
        double tot = 0;
        double[] w = new double[n];
        for (int i = 0; i < n; i++) { w[i] = 1 + 0.4 * (dunLv(dunIf(ids[i])) - 1); tot += w[i]; }
        double r = rnd.nextDouble() * tot;
        for (int i = 0; i < n; i++) { r -= w[i]; if (r <= 0) return i; }
        return n - 1;
    }

    /** 아이콘에서 나온 몬스터에 그 던전의 테마와 레벨을 입힌다. */
    private void dunSpawn(Mon m, int i) {
        String[] ids = fieldIds;
        if (ids == null || i >= ids.length || ids[i] == null) return;
        int[] hint = fieldHint;
        Dun d = dun(ids[i], hint != null && i < hint.length ? hint[i] : -1);
        m.dun = d;
        d.fx = m.fromX; d.fy = m.fromY;
        int lv = dunLv(d);
        if (!m.boss && !m.golden && rnd.nextDouble() < 0.6) {
            m.key = THEME_MON[d.theme]; m.themed = true; m.night = false;
            if (!d.id.equals(dunShown)) { dunShown = d.id; pop(THEME_DUN[d.theme] + " Lv." + lv, THEME_COLOR[d.theme], WX, false); }
        }
        m.max = m.hp = m.hp * (1 + 0.03 * (lv - 1));
    }

    /** 던전 몬스터를 잡았을 때: 던전이 자라고, 깃발을 꽂거나 금 간 영토를 되찾는다. */
    private void dunKill(Mon m) {
        Dun d = m.dun;
        if (d == null) return;
        int before = dunLv(d);
        d.kills++;
        dunDirty = true;
        if (dunLv(d) > before) pop(THEME_DUN[d.theme] + " Lv." + dunLv(d) + "!", THEME_COLOR[d.theme], (float) m.x, false);
        if (d.st == 0 && ++d.cp >= FLAG_KILLS) {
            d.st = 1; d.cp = 0; d.flagAt = time;
            pop("깃발을 꽂았다! 영토 " + territory() + "곳", 0xFF7CF29C, WX, true);
            fx("fx_glitter", WX, GROUND - 40, 60, 0.7, true, false);
        } else if (d.st == 2 && ++d.retake >= RETAKE_KILLS) {
            d.st = 1; d.retake = 0; d.flagAt = time; d.raidLeft = RAID_SEC;
            pop("영토를 되찾았다!", 0xFF7CF29C, WX, true);
        }
    }

    /** 깃발 하나에 금이 간다 (습격). 보이는 아이콘의 영토를 먼저 고른다. */
    private void crackFlag(String why) {
        ArrayList<Dun> c = new ArrayList<>();
        String[] ids = fieldIds;
        if (ids != null) for (String id : ids) { Dun d = dunIf(id); if (d != null && d.st == 1 && !c.contains(d)) c.add(d); }
        if (c.isEmpty()) return;
        Dun d = c.get(rnd.nextInt(c.size()));
        d.st = 2; d.retake = 0; d.raidLeft = RAID_SEC; d.flagAt = time;
        dunDirty = true;
        pop(why, 0xFFFF9C6B, WX, true);
        sfx |= SFX_BOSS;
    }

    /** 영토 습격과 되찾기 시간, 던전 저장. update()에서 부른다. */
    private void tickDesk(double dt) {
        if (fieldLive && fieldIds != null) {
            boolean any = false;
            for (Dun d : dunMap().values()) {
                if (d.st != 2) continue;
                any = true;
                d.raidLeft -= dt;
                if (d.raidLeft <= 0) {
                    d.st = 0; d.cp = 0; d.retake = 0; dunDirty = true;
                    pop(THEME_DUN[d.theme] + " 영토를 빼앗겼다…", 0xFFB0B0C0, WX, true);
                }
            }
            raidT -= dt;
            if (raidT <= 0) {
                raidT = 240 + rnd.nextDouble() * 300;
                if (boss) raidT = 20;   // 보스전 중이면 끝난 뒤 다시 노린다
                else if (!any && territory() > 0) crackFlag("영토 습격! 아이콘에 금이 갔다");
            }
        }
        dunSaveT -= dt;
        if (dunDirty && dunSaveT <= 0) { dunSaveT = 5; dunSave(); }
    }

    // ----- 폰 상태가 곧 날씨 -----

    public boolean phoneSky = true;
    /** 배터리(%), 충전 중인지, 지금 시각(0~23). 서비스가 1분마다 알려 준다. */
    public transient int battery = 100, hour = 12;
    public transient boolean charging;
    private transient boolean phoneKnown;
    public static final int SKY_DAY = 0, SKY_DUSK = 1, SKY_NIGHT = 2, SKY_DAWN = 3;

    public void setPhone(int battery, boolean charging, int hour) {
        int sky0 = sky();
        boolean ch0 = resting();
        this.battery = battery; this.charging = charging; this.hour = hour;
        if (phoneKnown && ready) {
            if (resting() && !ch0) pop("충전 중: 모닥불에서 쉬어 가요 (경험치 +25%)", 0xFFFFB74D, WX, true);
            else if (sky() != sky0) {
                int k = sky();
                pop(k == SKY_NIGHT ? (lowBattery() ? "배터리가 적어 밤이 됐다 (경험치 +25%)" : "밤이 됐다 (경험치 +25%)") : k == SKY_DUSK ? "해가 진다" : k == SKY_DAWN ? "날이 밝는다" : "아침이다!",
                        k == SKY_NIGHT ? 0xFFB39DDB : 0xFFFFE082, WX, false);
            }
        }
        phoneKnown = true;
    }

    public boolean lowBattery() { return battery <= 20 && !charging; }
    public boolean resting() { return phoneSky && charging; }

    public int sky() {
        if (!phoneSky) return SKY_DAY;
        if (lowBattery()) return SKY_NIGHT;
        if (hour >= 20 || hour < 5) return SKY_NIGHT;
        if (hour < 7) return SKY_DAWN;
        if (hour >= 17) return SKY_DUSK;
        return SKY_DAY;
    }

    /** 밤과 모닥불 휴식은 경험치를 더 준다 */
    double skyExp(Mon m) { return (m.night || sky() == SKY_NIGHT ? 1.25 : 1) * (resting() ? 1.25 : 1); }

    // ----- 알림이 오면 보물 상자 -----

    public boolean notiOn = true;
    public static class NChest { public int key; public double born, openAt = -1; public float x; public String gold; }
    public transient ArrayList<NChest> nchests = new ArrayList<>();
    /** 알림 습격대: 이만큼은 상단바(화면 위)에서 몰려 내려온다 */
    public transient int raidN;
    /** 전투 장면 좌표로 본 화면 맨 위 (상자가 여기서 떨어진다). 서비스가 채운다. */
    public transient float sceneTop = -30;
    private transient double lastNoti = -99;
    public long notiOpened;

    /** 다른 앱의 알림이 왔다. 상자가 떨어지거나(알림을 확인하면 열린다) 습격대가 몰려온다. */
    public void notiPosted(int key) {
        if (!notiOn || !ready) return;
        for (NChest c : nchests) if (c.key == key) return;
        if (time - lastNoti < 45) return;
        lastNoti = time;
        if (rnd.nextDouble() < 0.25 && !boss) {
            raidN = Math.min(6, raidN + 3);
            pop("알림 습격대가 몰려온다!", 0xFFFF8A65, WX, true);
            sfx |= SFX_BOSS;
            return;
        }
        if (nchests.size() >= 3) return;
        NChest c = new NChest();
        c.key = key; c.born = time;
        float[] xs = {WX + 62, WX - 62, WX + 82};
        boolean[] used = new boolean[3];
        for (NChest o : nchests) for (int i = 0; i < 3; i++) if (o.x == xs[i]) used[i] = true;
        c.x = xs[0];
        for (int i = 0; i < 3; i++) if (!used[i]) { c.x = xs[i]; break; }
        nchests.add(c);
        sfx |= SFX_COIN;
        pop("알림 상자! 알림을 보면 열려요", 0xFFFFE14D, c.x, false);
    }

    /** 그 알림을 확인했다(누르거나 지웠다). 상자가 열린다. */
    public void notiRemoved(int key) {
        for (NChest c : nchests) {
            if (c.key != key || c.openAt >= 0) continue;
            c.openAt = time;
            double g = goldAt(stage) * swarmScale() * (6 + Math.min(30, stage / 4)) * goldMult() * soulMult();
            gold += g;
            c.gold = "+" + fmt(g) + "G";
            notiOpened++;
            sfx |= SFX_COIN;
            fx("fx_coins", c.x, GROUND - 24, 44, 0.8, true, false);
            pop("알림 상자 열림! " + c.gold, 0xFFFFD34D, c.x, true);
            return;
        }
    }

    private void tickChests() {
        for (int i = nchests.size() - 1; i >= 0; i--) {
            NChest c = nchests.get(i);
            if ((c.openAt >= 0 && time - c.openAt > 1.4) || (c.openAt < 0 && time - c.born > 1800)) nchests.remove(i);
        }
    }

    // ----- 화면을 켜면 자는 동안 있었던 일 -----

    /** 화면을 다시 켰을 때 보여 줄 3초짜리 요약. startAt이 0 이상이면 그때부터 그린다. */
    public static class Recap {
        public long awaySec, kills;
        public double gold;
        public int stage0, stage1, lv0, lv1, items;
        public double startAt = -1, madeAt;
    }
    public transient Recap recap;
    public static final double RECAP_SEC = 3.4;
    private transient long rcKills, rcAt;
    private transient double rcGold;
    private transient int rcStage, rcLv, rcItems;

    /** 화면이 꺼질 때 부른다: 지금 상태를 적어 둔다. */
    public void recapMark(long now) {
        rcAt = now; rcKills = totalKills; rcGold = gold; rcStage = stage; rcLv = level; rcItems = pendItems;
    }

    /** 화면이 켜진 뒤(방치 보상 계산 다음) 부른다: 5분 넘게 꺼져 있었고 잡은 게 있으면 요약을 만든다. */
    public void recapMake(long now) {
        if (rcAt <= 0) return;
        long away = (now - rcAt) / 1000;
        long k = totalKills - rcKills;
        rcAt = 0;
        if (away < 300 || k <= 0) return;
        Recap r = new Recap();
        r.awaySec = away; r.kills = k; r.gold = Math.max(0, gold - rcGold);
        r.stage0 = rcStage; r.stage1 = stage; r.lv0 = rcLv; r.lv1 = level; r.items = Math.max(0, pendItems - rcItems);
        r.madeAt = time;
        recap = r;
    }

    /** 요약이 보이는 중인지 (서비스가 화면이 풀린 걸 확인하고 startAt을 정한다) */
    public boolean recapOn() { return recap != null && recap.startAt >= 0 && time - recap.startAt < RECAP_SEC; }

    private void tickRecap() {
        Recap r = recap;
        if (r == null) return;
        if (r.startAt >= 0 ? time - r.startAt >= RECAP_SEC : time - r.madeAt > 120) recap = null;
    }

    // ---------- 사냥터 · 물약 · 귀환 · 필드 보스 (묵직한 성장 디테일) ----------

    // 사냥터: 위험할수록 잡몹이 단단하고 아프지만 경험치·골드·드랍이 늘고 희귀 이상이 잘 나온다. 보스는 그대로.
    public static final String[] HUNT = {"고요한 들길", "거친 사냥터", "짙은 마물숲", "핏빛 소굴"};
    public static final String[] HUNT_TAG = {"안전", "보통", "위험", "극한"};
    static final double[] HUNT_POW = {0.6, 1, 1.7, 2.8}, HUNT_EXP = {0.5, 1, 1.8, 3.0}, HUNT_GOLD = {0.55, 1, 1.6, 2.6},
            HUNT_DROP = {0.7, 1, 1.5, 2.2}, HUNT_LUCK = {0.7, 1, 1.6, 2.5};
    public static final int[] HUNT_OPEN = {1, 1, 15, 40};
    public int hunt = 1;

    int huntNow() { int h = Math.max(0, Math.min(HUNT.length - 1, hunt)); return huntOpen(h) ? h : 1; }
    public boolean huntOpen(int i) { return bestStage >= HUNT_OPEN[i]; }
    double huntPow() { return HUNT_POW[huntNow()]; }
    double huntExp() { return HUNT_EXP[huntNow()]; }
    double huntGold() { return HUNT_GOLD[huntNow()]; }
    double huntDrop() { return HUNT_DROP[huntNow()]; }
    double huntLuck() { return HUNT_LUCK[huntNow()]; }

    public String huntInfo(int i) {
        if (!huntOpen(i)) return HUNT[i] + ": 최고 스테이지 " + HUNT_OPEN[i] + "에 열려요";
        return HUNT[i] + " (" + HUNT_TAG[i] + ") · 몬스터 힘 ×" + HUNT_POW[i] + " · 경험치 ×" + HUNT_EXP[i] + " · 골드 ×" + HUNT_GOLD[i]
                + " · 드랍 ×" + HUNT_DROP[i] + (HUNT_LUCK[i] > 1 ? " · 희귀 이상 ×" + HUNT_LUCK[i] : "") + "\n(보스는 사냥터와 상관없이 같아요. 위험한 곳에서 세 번 연달아 쓰러지면 한 단계 낮은 곳으로 옮겨요)"
                + "\n" + frenzyInfo(i);
    }

    /** 폭젠 시간 안내 (사냥터마다 몰려오는 수가 다르다) */
    public String frenzyInfo(int i) {
        long now = wallNow(), left = frenzyLeft(now);
        String when = frenzyOpen(now) ? "지금 폭젠 중! 남은 " + (left / 60000 + 1) + "분" : "다음 폭젠까지 " + (left / 60000 + 1) + "분";
        return "🔥 폭젠: 매시 10분·40분부터 5분 · 한 번에 최대 " + FRENZY_HUNT[i] + "마리 · " + when + (mobBest > 0 ? " · 몰이 최고 " + mobBest : "");
    }

    public String setHunt(int i) {
        if (!huntOpen(i)) return HUNT[i] + "은(는) 최고 스테이지 " + HUNT_OPEN[i] + "부터 갈 수 있어요";
        if (hunt == i) return "이미 " + HUNT[i] + "에서 사냥 중이에요";
        hunt = i;
        if (ready && !boss) {
            for (Mon m : mons) fx("fx_poof", (float) m.x, GROUND - 20, 40, 0.35, false, false);
            mons.clear(); target = null; spawnT = 0.8;
        }
        return HUNT[i] + "(으)로 옮겼어요 · " + HUNT_TAG[i];
    }

    // 물약: 체력이 정한 % 아래로 내려가면 알아서 마신다. 정한 개수만큼 알아서 사 둔다(골드의 10%까지만).
    // 귀환: 물약이 떨어진 채 체력이 정한 % 아래면 쓰러지기 전에 마을로 돌아가 물약을 채우고 온다(쓰러짐 벌칙 없음).
    public static final int[] POT_KEEP = {0, 20, 50, 100}, POT_AT = {30, 50, 70}, BACK_AT = {0, 15, 30};
    public static final double POT_HEAL = 0.35, POT_CD = 2.5;
    public int potions, potKeep = 20, potAt = 50, backAt = 15;
    public long potUsed, recalls;
    private transient double potT, buyT;
    public transient double recallAt = -99;

    public double potCost() { return Math.ceil(goldAt(stage) * 1.5 * POT_PRICE[potTier()] * lawDiscount()); }

    /** 물약을 n개 산다 (돈이 모자라면 살 수 있는 만큼) */
    public String buyPotions(int n) {
        double c = potCost();
        int k = (int) Math.min(n, Math.floor(gold / c));
        if (k <= 0) return "골드가 부족해요 (물약 하나 " + fmt(c) + "G)";
        gold -= k * c;
        potions += k;
        return "물약 " + k + "개를 샀어요 (가진 물약 " + potions + "개)";
    }

    /** 가진 돈의 frac까지만 써서 정한 개수를 채운다 */
    private void autoBuy(double frac) {
        if (potions >= potKeep) return;
        double c = potCost();
        int k = (int) Math.min(potKeep - potions, Math.floor(gold * frac / c));
        if (k <= 0) return;
        gold -= k * c;
        potions += k;
    }

    public String cyclePot(int what) {
        if (what == 0) { potKeep = next(POT_KEEP, potKeep); return potKeep == 0 ? "물약을 알아서 사지 않아요" : "물약을 " + potKeep + "개까지 알아서 사 둬요 (골드의 10%까지만)"; }
        if (what == 1) { potAt = next(POT_AT, potAt); return "체력이 " + potAt + "% 아래면 물약을 마셔요"; }
        backAt = next(BACK_AT, backAt);
        return backAt == 0 ? "귀환하지 않아요 (쓰러질 때까지 싸워요)" : "물약이 없고 체력이 " + backAt + "% 아래면 귀환해요";
    }

    private static int next(int[] opts, int v) {
        for (int i = 0; i < opts.length; i++) if (opts[i] == v) return opts[(i + 1) % opts.length];
        return opts[0];
    }

    private void potionTick(double dt) {
        potT -= dt; buyT -= dt;
        if (buyT <= 0) { buyT = 4; autoBuy(0.1); }
        if (dead || duel != null) return;
        double k = hp / maxHp() * 100;
        boolean fighting = !mons.isEmpty();
        if (potions > 0 && potT <= 0 && k < potAt && fighting) {
            potions--; potUsed++; potT = POT_CD;
            double h = maxHp() * potHeal();
            hp = Math.min(maxHp(), hp + h);
            pop("+" + fmt(h), 0xFF5CE07A, WX, false);
            fx("fx_heal", WX, GROUND - 30, 44, 0.5, true, false);
        } else if (backAt > 0 && k < backAt && fighting && (potions == 0 || potT > 0 && k < backAt / 2.0)) recall();
    }

    /** 귀환: 싸움을 접고 마을에서 체력과 물약을 채워 돌아온다. 쓰러진 것으로 치지 않는다. */
    private void recall() {
        recalls++;
        recallAt = time;
        for (Mon m : mons) fx("fx_poof", (float) m.x, GROUND - 20, m.boss ? 70 : 40, 0.35, false, false);
        if (fboss != null && mons.contains(fboss)) fbHp = fboss.hp;
        mons.clear(); target = null; fboss = null;
        if (boss) { boss = false; kills = 0; }
        hp = maxHp();
        autoBuy(0.25);
        spawnT = 2.5;
        fx("fx_levelup", WX, GROUND - 34, 70, 0.8, true, false);
        pop("귀환! 정비하고 돌아와요", 0xFF9FD0FF, WX, true);
        chat("마을로 귀환합니다. 잡화상에서 " + POT_NAME[potTier()] + "을(를) 채웁니다.", CH_SYS);
    }

    // 필드 보스: 2시간마다 정각에 나와 15분 머문다. 그때 화면이 켜져 있으면 직접 잡아 보상 2.5배,
    // 못 봤으면 원정대가 대신 잡아 기본 몫을 챙겨 둔다(방치가 손해가 되지 않게).
    public static final String[] FBOSS = {"잿불 거신", "서리송곳 마룡", "늪의 어미 히드라", "균열의 군주"};
    static final String[] FBOSS_KEY = {"cyclops", "ancient_dragon", "hydra", "demon_lord"};
    public static final int FB_EVERY_H = 2, FB_MIN = 15;
    static final long FB_PERIOD = FB_EVERY_H * 3600000L;
    public static final double FB_LIVE = 2.5;
    /** 테스트용 시계 (0이면 진짜 시계) */
    public static long clockMs = Long.getLong("iw.clock", 0L);
    public long fbDone = -1, fbNoti = -1, fbWins, fbAway;
    public int pendFb;
    public transient Mon fboss;
    private transient double fbHp = -1, fbRetry;
    private transient long fbLive = -1;

    public static long wallNow() { return clockMs != 0 ? clockMs : System.currentTimeMillis(); }
    static long localMs(long now) { return now + java.util.TimeZone.getDefault().getOffset(now); }
    public static long fbId(long now) { return Math.floorDiv(localMs(now), FB_PERIOD); }
    public static boolean fbOpen(long now) { return Math.floorMod(localMs(now), FB_PERIOD) < FB_MIN * 60000L; }
    public static String fbName(long id) { return FBOSS[(int) Math.floorMod(id, (long) FBOSS.length)]; }
    /** 지금 보스 시간인데 아직 잡지 않았는지 */
    public boolean fbWaiting() { long now = wallNow(); return fbOpen(now) && fbDone != fbId(now); }

    /** 원정대(못 봤을 때) 한 번의 골드 몫. 직접 잡으면 FB_LIVE배 */
    double fbGold() { return goldAt(bestStage) * 120 * soulMult() * goldMult(); }

    /** 대략의 초당 피해 (방치 계산과 같은 어림) */
    double estDps() { return atk() * (1 + critChance() * (critMult() - 1)) / atkInterval() * 1.7 * partyMult(); }

    private transient double fbCheckT;

    private void fbTick() {
        if (time < fbCheckT) return;
        fbCheckT = time + 0.5;
        long now = wallNow(), id = fbId(now);
        boolean open = fbOpen(now);
        if (fboss != null && !mons.contains(fboss)) { if (fboss.hp > 0) fbHp = fboss.hp; fboss = null; }
        if (fbLive >= 0 && (fbLive != id || !open) && fbDone != fbLive) {
            // 시간이 끝났다: 남아 있던 보스는 떠나고, 싸운 몫은 원정대 몫으로 챙긴다
            if (fboss != null) { fx("fx_poof", (float) fboss.x, GROUND - 30, 90, 0.5, false, false); mons.remove(fboss); fboss = null; target = null; }
            fbDone = fbLive;
            fbAwayReward(false);
            pop("필드 보스가 떠났다… 원정대 몫만 챙겼어요", 0xFFB0B0C0, WX, true);
        }
        if (fbLive != id) { fbLive = -1; fbHp = -1; }
        if (fboss == null && siegeMon == null && open && fbDone != id && ready && !dead && !boss && duel == null && !travel && !travelWanted && time >= fbRetry) {
            fbLive = id;
            fbRetry = time + 3;
            spawnFb(id);
        }
    }

    private void spawnFb(long id) {
        for (Mon o : mons) fx("fx_poof", (float) o.x, GROUND - 20, 40, 0.35, false, false);
        mons.clear(); target = null;
        Mon m = new Mon();
        m.boss = true; m.zoneBoss = true; m.fb = true; m.title = fbName(id);
        m.key = FBOSS_KEY[(int) Math.floorMod(id, (long) FBOSS_KEY.length)];
        m.max = Math.max(monHpAt(stage) * bossHpMult(stage) * 0.6, estDps() * 45);
        m.hp = fbHp > 0 ? Math.min(fbHp, m.max) : m.max;
        m.side = face; m.entry = 0; m.lane = 0;
        m.x = WX + m.side * 130;
        m.born = time;
        if (fieldLive) { m.lead = 1.5; m.born = time + m.lead; m.fromX = 0.5f; m.fromY = 0.05f; }
        m.tAtk = 1.2;
        see(m.key);
        mons.add(m);
        fboss = m;
        sfx |= SFX_BOSS;
        flashAt = time; shakeAt = time;
        fx("fx_warning", WX, 46, 44, 1.4, false, false);
        pop("필드 보스 「" + fbName(id) + "」 출현!", 0xFFFF7A4D, WX, true);
        chat("[공지] 필드 보스 「" + fbName(id) + "」가 나타났습니다! 15분 동안 머뭅니다.", CH_NOTICE);
        say(Lines.BOSS_START);
    }

    private void fbWin(Mon m) {
        fbDone = fbLive >= 0 ? fbLive : fbId(wallNow());
        fboss = null; fbHp = -1; fbWins++;
        double g = fbGold() * FB_LIVE;
        gold += g;
        gainExp(expAt(stage) * 60 * moodMult());
        addWards(2);
        hp = maxHp();
        float x = (float) m.x;
        drop(true, true, x - 18, RARE);
        drop(true, true, x + 18, RARE);
        flashAt = time; shakeAt = time; hitStop = Math.max(hitStop, 0.35);
        fx("fx_levelup", WX, GROUND - 34, 100, 1.0, true, false);
        fx("fx_coins", x, GROUND - 40, 70, 1.0, true, false);
        pop("필드 보스 처치! +" + fmt(g) + "G · 수호 주문서 +2", 0xFFFFE14D, WX, true);
        addRes(1);
        blessScrolls = Math.min(SCROLL_MAX, blessScrolls + 1);
        if (rnd.nextDouble() < 0.5) gainPoly(0, true); else gainDoll(0, true);
        log("필드 보스 「" + m.title + "」 처치! +" + fmt(g) + "G");
        say(Lines.BOSS_WIN);
        events |= EV_ITEM;
        spawnT = 1.2;
    }

    /** 원정대가 대신 잡은 몫: 골드, 주문서 1장, 희귀 이상 장비 하나 */
    private void fbAwayReward(boolean away) {
        gold += fbGold();
        addWards(1);
        fbAway++;
        log((away ? "💤 " : "") + "원정대가 필드 보스를 대신 잡았다 (+" + fmt(fbGold()) + "G)");
        if (away) { pendGold += fbGold(); pendFb++; pendWards++; }
        if (drop(true, false, WX, RARE) && away) pendItems++;
    }

    /** 자리를 비운 사이 끝난 보스 시간(최근 4번까지)은 원정대가 챙긴다 */
    private void fbCatchUp(long prev, long now) {
        if (prev <= 0) return;
        long first = Math.max(fbId(prev), fbId(now) - 3);
        for (long id = first; id <= fbId(now); id++) {
            long start = id * FB_PERIOD, end = start + FB_MIN * 60000L;
            if (end <= localMs(prev) || end > localMs(now) || fbDone >= id) continue;
            fbDone = id;
            fbAwayReward(true);
        }
    }

    /** 메뉴에 보이는 보스 시간표 한 줄 */
    public String fbInfo() {
        long now = wallNow(), id = fbId(now), in = Math.floorMod(localMs(now), FB_PERIOD);
        String head;
        if (fbOpen(now) && fbDone != id) head = "지금 출현 중! 「" + fbName(id) + "」 · 남은 " + Math.max(1, (FB_MIN * 60000L - in + 59999) / 60000) + "분 · 직접 잡으면 보상 ×" + FB_LIVE;
        else {
            long left = (FB_PERIOD - in) / 60000, hh = Math.floorMod((id + 1) * FB_EVERY_H, 24L);
            head = "다음 필드 보스 " + hh + ":00 「" + fbName(id + 1) + "」 · " + (left >= 60 ? left / 60 + "시간 " : "") + left % 60 + "분 뒤";
        }
        return head + "\n직접 처치 " + fbWins + "번 · 원정대 " + fbAway + "번 (못 봐도 원정대가 기본 몫을 챙겨요)";
    }

    public void save(Sink out) {
        if (dunA != null) dunSave();
        try {
            for (Field f : GameState.class.getDeclaredFields()) {
                int m = f.getModifiers();
                if (Modifier.isStatic(m) || Modifier.isTransient(m)) continue;
                out.put(f.getName(), String.valueOf(f.get(this)));
            }
        } catch (IllegalAccessException e) {
            throw new RuntimeException(e);
        }
    }

    /** 처음부터 다시: 이 객체를 새로 만든 것과 같게 되돌린다 (설정은 남김).
     *  배경화면 엔진·떠 있는 창·메뉴가 모두 같은 객체를 들고 있으므로, 새 객체로 바꾸지 않고 그 자리에서 지운다. */
    public static final String[] KEEP_ON_RESET = {"roam", "sound", "haptic", "eventsOn", "pixel", "notiOn", "potKeep", "potAt", "backAt",
            "chatOn", "scrollMode", "hardEnh", "autoHaste", "autoBrave", "dark", "mkAsk",
            // 함께하기: 이름·혈맹과 이번 주 공성 기록은 서버에도 있으므로 처음부터 다시 해도 이어 간다
            "nick", "clan", "clanName", "netWeek", "netPts", "netSent", "netTier", "netPct"};

    public void resetProgress() {
        GameState fresh = new GameState();
        java.util.List<String> keep = java.util.Arrays.asList(KEEP_ON_RESET);
        try {
            for (Field f : GameState.class.getDeclaredFields()) {
                int m = f.getModifiers();
                if (Modifier.isStatic(m) || Modifier.isFinal(m) || keep.contains(f.getName())) continue;
                f.setAccessible(true);
                f.set(this, f.get(fresh));
            }
        } catch (IllegalAccessException e) {
            throw new RuntimeException(e);
        }
    }

    /** 저장 키 중 게임 진행에 쓰이는 것인지 (초기화 때 이것만 지운다) */
    public static boolean isStateKey(String k) {
        for (Field f : GameState.class.getDeclaredFields()) {
            int m = f.getModifiers();
            if (!Modifier.isStatic(m) && !Modifier.isTransient(m) && f.getName().equals(k)) return true;
        }
        return false;
    }

    public void load(Map<String, ?> in) {
        try {
            for (Field f : GameState.class.getDeclaredFields()) {
                int m = f.getModifiers();
                if (Modifier.isStatic(m) || Modifier.isTransient(m)) continue;
                Object v = in.get(f.getName());
                if (v == null) continue;
                String s = v.toString();
                Class<?> t = f.getType();
                if (t == int.class) f.setInt(this, Integer.parseInt(s));
                else if (t == long.class) f.setLong(this, Long.parseLong(s));
                else if (t == boolean.class) f.setBoolean(this, Boolean.parseBoolean(s));
                else if (t == double.class) f.setDouble(this, Double.parseDouble(s));
                else if (t == float.class) f.setFloat(this, Float.parseFloat(s));
                else if (t == String.class) f.set(this, s);
            }
            if (in.get("wards") == null) {
                // 고급 등급이 생기기 전 저장: 일반 위 등급이 한 칸씩 밀린다 (희귀 1→2, 영웅 2→3, 전설 3→4)
                if (wRar >= 1) wRar++;
                if (aRar >= 1) aRar++;
                if (cRar >= 1) cRar++;
            }
            // 탭 단계 해금 전 저장: 이미 해 본 사람은 모든 탭을 연 채로 둔다
            if (in.get("tabsOpen") == null && in.get("level") != null) { tabsOpen = TABS_ALL; tabsNew = 0; }
            if (soulsTotal < souls) soulsTotal = souls;   // 유물이 생기기 전 저장: 그때까지 모은 영혼석이 곧 전부
            relicA = null; treeA = null; dunA = null; polyA = null; dollA = null;
        } catch (IllegalAccessException e) {
            throw new RuntimeException(e);
        }
    }

    // ---------- 함께하기: 랭킹·혈맹 공성 (계산은 Net, 서버는 Online) ----------

    /** 랭킹에 보일 이름, 가입한 혈맹 코드와 이름 (없으면 빈 글자) */
    public String nick = "", clan = "", clanName = "";
    /** 공성 주 번호, 이번 주 내 공성 피해, 그중 서버에 올린 몫, 받은 단계 보상 수, 마지막으로 본 공성 진행률 */
    public long netWeek = -1, netPts, netSent;
    public int netTier;
    public double netPct;
    /** 공성 피해를 마지막으로 센 때의 처치 수 (-1이면 아직 안 셈) */
    public long netKillBase = -1, netBossBase;

    /** 공성 단계 보상 t(0~3): {골드, 수호 주문서, 장비 수}. 25%는 골드, 50%부터 주문서, 100%는 희귀 이상 장비까지 */
    double[] siegeReward(int t) {
        double g = fbGold() * (1 + 0.5 * t);
        int w = t, items = 0;
        gold += g;
        if (w > 0) addWards(w);
        if (t >= 3 && drop(true, false, WX, RARE)) items++;
        sfx |= SFX_COIN;
        return new double[]{g, w, items};
    }

    // ---------- 배경화면판: 톡 쳐서 베기 ----------

    private transient double tapAt = -9;
    /** 톡 베기로 낸 횟수, 지금 콤보, 이번에 가장 긴 콤보 */
    public transient int tapHits, tapCombo, tapBest;
    private transient double tapComboAt = -9;
    /** 지금 톡 콤보가 이어지는 중인지 */
    public boolean tapComboOn() { return tapCombo >= 2 && time - tapComboAt < 1.2; }

    /**
     * 배경화면판에서 화면을 톡 쳤을 때: 그 자리 가까이 있는 몬스터에게 칼바람이 날아간다 (공격력의 60%, 치명타 가능).
     * 좌표는 200x120 장면 기준. 맞힌 몬스터가 있으면 true. 너무 빨리 연타하면 0.25초에 한 번만 먹힌다.
     */
    public boolean tapStrike(float x, float y) {
        if (dead || !ready || time - tapAt < 0.25 || y < GROUND - 90 - 60 * spread || y > GROUND + 30 + 60 * spread) return false;
        Mon best = null;
        double bd = 34;
        for (Mon m : mons) {
            if (m.hp <= 0 || time < m.born) continue;
            double dd = spread > 0 ? Math.hypot(m.x - x, (GROUND - 14 + monDy(m) - y) * 0.7) : Math.abs(m.x - x);
            if (dd < bd) { bd = dd; best = m; }
        }
        if (best == null) return false;
        tapAt = time;
        tapHits++;
        // 1.2초 안에 이어 치면 콤보: 한 번마다 +10%씩, 최대 ×2. 3콤보부터는 숫자가 크게 뜬다
        tapCombo = time - tapComboAt < 1.2 ? tapCombo + 1 : 1;
        tapComboAt = time;
        if (tapCombo > tapBest) tapBest = tapCombo;
        boolean crit = rnd.nextDouble() < critChance();
        double mult = 0.6 * (1 + 0.1 * Math.min(10, tapCombo - 1));
        fx(tapCombo >= 5 ? "fx_slashx" : "fx_slash", (float) best.x, GROUND - 20, tapCombo >= 5 ? 56 : 40, 0.3, false, rnd.nextBoolean());
        hit(best, atk() * mult * (crit ? critMult() : 1), crit, tapCombo >= 3 ? "톡" + tapCombo : null, 6);
        shakeAt = time;
        if (tapCombo % 5 == 0) { pop("톡 콤보 ×" + tapCombo + "!", 0xFFFFE14D, WX, true); flashAt = time; }
        return true;
    }

    // ---------- 흩어져 싸우기 (배경화면판) ----------

    /** 0이면 한 줄로(떠 있는 창), 1이면 화면을 넓게 써서 위아래로 흩어져 싸운다. 그리는 쪽이 정한다 */
    public transient float spread;
    /** 전사가 지금 서 있는 높이 (장면 좌표, 흩어져 싸울 때만) */
    public transient float heroDy;

    /** 몬스터가 서는 높이: 한 줄일 땐 앞뒤로 4칸, 흩어지면 위아래로 44칸까지 */
    public float monDy(Mon m) { return m.lane * (4 + 54 * spread); }

    /** 동료가 서는 자리(전사 둘레). 한 줄일 땐 0, 흩어지면 위·아래로 나뉘어 조금씩 서성인다 */
    public float allyDx(int i) { return spread * ((i == 1 ? -14 : 0) + (float) Math.sin(time * 0.6 + i * 2.1) * 9); }
    public float allyDy(int i) { return spread * ((i == 0 ? -34 : i == 1 ? 52 : 40) + (float) Math.cos(time * 0.8 + i * 1.7) * 5); }

    /** 이펙트·숫자·화살이 생기는 자리의 높이: 그 자리 몬스터나 동료, 아니면 전사의 높이를 따른다 */
    private float dyAt(float x) {
        if (spread <= 0) return 0;
        Mon best = null;
        double bd = 14;
        for (Mon m : mons) { double dd = Math.abs(m.x - x); if (dd < bd) { bd = dd; best = m; } }
        if (best != null) return monDy(best);
        for (int i = 0; i < 3; i++) if (Math.abs(x - allyX(i)) < 1.5f) return allyDy(i);
        return heroDy;
    }

    // ---------- 폰 생활과 연결 (배경화면판) ----------

    /** 걸은 만큼 전사도 여행해서 골드를 번다: 1,000보에 지금 스테이지 하나를 깨는 만큼 (하루 2만 보까지). 돌려준 문구를 띄운다 */
    public String walked(long steps) {
        if (steps < 100) return null;
        long st = Math.min(20000, steps);
        double g = goldAt(stage) * killsNeed() * goldMult() * st / 1000.0;
        gold += g;
        String m = "걸음 " + String.format(java.util.Locale.KOREA, "%,d", st) + "보만큼 여행했다! +" + fmt(g) + "G";
        pop(m, 0xFFFFD34D, WX, true);
        fx("fx_coins", WX, GROUND - 40, 60, 0.9, true, false);
        sfx |= SFX_COIN;
        return m;
    }

    /** 아침(5~11시) 첫 화면: 10분 동안 골드 ×3 */
    public void morning() {
        buffGoldUntil = Math.max(buffGoldUntil, time + 600);
        pop("☀ 아침 출정! 10분간 골드 ×3", 0xFFFFE14D, WX, true);
        fx("fx_glitter", WX, GROUND - 40, 70, 0.8, false, false);
        flashAt = time;
    }

    /** 폰을 2시간 넘게 쉬게 했으면: 5분 동안 공격 ×2 (폰을 덜 쓴 보상) */
    public void rested(long awaySec) {
        if (awaySec < 7200) return;
        buffAtkUntil = Math.max(buffAtkUntil, time + 300);
        pop("푹 쉬고 왔다! 5분간 공격 ×2", 0xFFFF8A6B, WX, true);
    }

    // ---------- 리니지식 수집·사회 요소: 변신·인형, 사망 패널티와 부활 주문서, 성향, 세트·각인, 혈맹·공성전, 사냥 일지 ----------

    /** 변신 카드·인형 장수 (Lin.POLY·Lin.DOLL 순서, 쉼표로) */
    public String polyN = "", dollN = "";
    /** 지금 변신한 모습·꺼내 둔 인형 (-1 없음) */
    public int poly = -1, doll = -1;
    public long polyDraws, dollDraws;
    private transient int[] polyA, dollA;

    public int polyCount(int i) { if (polyA == null) polyA = arr(polyN, Lin.POLY.length); return polyA[i]; }
    public int dollCount(int i) { if (dollA == null) dollA = arr(dollN, Lin.DOLL.length); return dollA[i]; }
    private void addPoly(int i) { polyCount(0); polyA[i]++; polyN = join(polyA); }
    private void addDoll(int i) { dollCount(0); dollA[i]++; dollN = join(dollA); }
    public int polyLv(int i) { return Math.min(Lin.CARD_MAX, polyCount(i)); }
    public int dollLv(int i) { return Math.min(Lin.CARD_MAX, dollCount(i)); }
    public int polyOwned() { int n = 0; for (int i = 0; i < Lin.POLY.length; i++) if (polyCount(i) > 0) n++; return n; }
    public int dollOwned() { int n = 0; for (int i = 0; i < Lin.DOLL.length; i++) if (dollCount(i) > 0) n++; return n; }
    /** 지금 보이는 변신 모습의 몬스터 그림 키 (변신하지 않았으면 null) */
    public String polyKey() { return poly >= 0 && poly < Lin.POLY.length && polyCount(poly) > 0 ? Lin.POLY_KEY[poly] : null; }
    public String dollKey() { return doll >= 0 && doll < Lin.DOLL.length && dollCount(doll) > 0 ? Lin.DOLL_KEY[doll] : null; }

    /** 변신 효과 (공격·체력·공속 %) */
    double polyFx(int k) { return polyKey() == null ? 0 : Lin.POLY_FX[poly][k] / 100.0 * Lin.lvMult(polyCount(poly)); }
    /** 인형 효과: 꺼내 둔 인형이 그 종류면 값(비율) */
    double dollFx(int type) { return dollKey() == null || doll != type ? 0 : Lin.DOLL_FX_VAL[doll] / (type == 5 ? 100.0 : 100.0) * Lin.lvMult(dollCount(doll)); }
    /** 도감 효과: 모은 변신 카드 종류마다 공격 +1%, 인형 종류마다 체력 +1% (다 모으면 +5% 더) */
    double collectAtk() { int n = polyOwned(); return 0.01 * n + (n == Lin.POLY.length ? 0.05 : 0); }
    double collectHp() { int n = dollOwned(); return 0.01 * n + (n == Lin.DOLL.length ? 0.05 : 0); }

    /** 뽑을 때마다 다음 뽑기 값이 이만큼 곱으로 오른다 (끝없이: 카드가 금방 다 차지 않게) */
    static double CARD_G = 1.06;
    public double polyCost() { return Math.ceil(goldAt(bestStage) * 60 * Math.pow(CARD_G, polyDraws) * lawDiscount()); }
    public double dollCost() { return Math.ceil(goldAt(bestStage) * 50 * Math.pow(CARD_G, dollDraws) * lawDiscount()); }

    /** 등급을 뽑아 그 등급의 카드 하나 (min 아래 등급은 나오지 않는다) */
    private int rollCard(int[] rarOf, int min) {
        double[] w = Lin.DRAW_W.clone();
        double sum = 0;
        for (int i = 0; i < w.length; i++) { if (i < min) w[i] = 0; sum += w[i]; }
        double r = rnd.nextDouble() * sum;
        int rar = w.length - 1;
        for (int i = 0; i < w.length; i++) { r -= w[i]; if (r < 0) { rar = i; break; } }
        ArrayList<Integer> c = new ArrayList<>();
        for (int i = 0; i < rarOf.length; i++) if (rarOf[i] == rar) c.add(i);
        if (c.isEmpty()) for (int i = 0; i < rarOf.length; i++) if (rarOf[i] >= min) c.add(i);
        return c.get(rnd.nextInt(c.size()));
    }

    /** 변신 카드 하나를 얻는다. 처음 얻은 카드면 바로 그 모습이 된다(변신 중이 아니었을 때). 알림 문구를 돌려준다 */
    String gainPoly(int min, boolean show) {
        int i = rollCard(Lin.POLY_RAR, min);
        boolean fresh = polyCount(i) == 0;
        addPoly(i);
        if (fresh && poly < 0) poly = i;
        String m = "변신 카드 [" + RARITY[Lin.POLY_RAR[i]] + "] " + Lin.POLY[i] + (fresh ? " 새로 얻음!" : polyCount(i) <= Lin.CARD_MAX ? " " + polyLv(i) + "단계!" : " (최대 단계)");
        if (Lin.POLY_RAR[i] >= RARE || fresh) log(m);
        if (show && ready) { pop(m, RARITY_COLOR[Lin.POLY_RAR[i]], WX, true); fx("fx_glitter", WX, GROUND - 40, 70, 0.8, false, false); }
        return m;
    }

    String gainDoll(int min, boolean show) {
        int i = rollCard(Lin.DOLL_RAR, min);
        boolean fresh = dollCount(i) == 0;
        addDoll(i);
        if (fresh && doll < 0) doll = i;
        String m = "인형 [" + RARITY[Lin.DOLL_RAR[i]] + "] " + Lin.DOLL[i] + (fresh ? " 새로 얻음!" : dollCount(i) <= Lin.CARD_MAX ? " " + dollLv(i) + "단계!" : " (최대 단계)");
        if (Lin.DOLL_RAR[i] >= RARE || fresh) log(m);
        if (show && ready) { pop(m, RARITY_COLOR[Lin.DOLL_RAR[i]], WX, true); fx("fx_glitter", WX - 20, GROUND - 50, 50, 0.8, false, false); }
        return m;
    }

    public String drawPoly() {
        double c = polyCost();
        if (gold < c) return "골드가 부족해요 (변신 카드 뽑기 " + fmt(c) + "G)";
        gold -= c; polyDraws++;
        return gainPoly(0, true);
    }

    public String drawDoll() {
        double c = dollCost();
        if (gold < c) return "골드가 부족해요 (인형 뽑기 " + fmt(c) + "G)";
        gold -= c; dollDraws++;
        return gainDoll(0, true);
    }

    /** 변신 칸을 누르면 그 모습으로 바꾸고, 다시 누르면 풀린다 */
    public String setPoly(int i) {
        if (polyCount(i) == 0) return "아직 없는 카드예요. 뽑기·보스·공성전에서 얻어요";
        if (poly == i) { poly = -1; return "변신을 풀었어요"; }
        poly = i;
        if (ready) { flashAt = time; fx("fx_levelup", WX, GROUND - 34, 80, 0.8, true, false); pop("변신! " + Lin.POLY[i], RARITY_COLOR[Lin.POLY_RAR[i]], WX, true); }
        return Lin.POLY[i] + "(으)로 변신! " + polyInfo(i);
    }

    public String setDoll(int i) {
        if (dollCount(i) == 0) return "아직 없는 인형이에요. 뽑기·보스·공성전에서 얻어요";
        if (doll == i) { doll = -1; return "인형을 넣어 뒀어요"; }
        doll = i;
        return Lin.DOLL[i] + "을(를) 꺼냈어요! " + dollInfo(i);
    }

    public String polyInfo(int i) {
        double k = Lin.lvMult(Math.max(1, polyCount(i)));
        int[] f = Lin.POLY_FX[i];
        StringBuilder b = new StringBuilder();
        String[] nm = {"공격", "체력", "공격속도"};
        for (int j = 0; j < 3; j++) if (f[j] > 0) b.append(b.length() > 0 ? " · " : "").append(nm[j]).append(" +").append(Math.round(f[j] * k)).append("%");
        return b.toString();
    }

    public String dollInfo(int i) {
        double k = Lin.lvMult(Math.max(1, dollCount(i)));
        return Lin.DOLL_FX_NAME[i] + (i == 7 ? " -" : " +") + Math.round(Lin.DOLL_FX_VAL[i] * k) + (i == 5 ? "%p" : "%");
    }

    // ----- 성향: 라우풀(사냥할수록 오른다)과 카오틱(카오틱의 길을 고르면 사냥할수록 내려간다) -----
    /** -32767 ~ 32767 */
    public int align;
    /** false면 라우풀의 길(처치마다 +), true면 카오틱의 길(처치마다 -) */
    public boolean chaoticWay;
    private transient int alignTag = 9;

    public double lawK() { return align > 0 ? Math.min(1, align / (double) Lin.ALIGN_MAX) : 0; }
    public double chaosK() { return align < 0 ? Math.min(1, -align / (double) Lin.ALIGN_MAX) : 0; }
    double lawDiscount() { return 1 - 0.2 * lawK(); }
    public String alignName() { return align >= Lin.ALIGN_TAG ? "라우풀" : align <= -Lin.ALIGN_TAG ? "카오틱" : "중립"; }
    public int alignColor() { return align >= Lin.ALIGN_TAG ? Lin.NAME_LAWFUL : align <= -Lin.ALIGN_TAG ? Lin.NAME_CHAOTIC : Lin.NAME_NEUTRAL; }

    private void alignBy(long n) {
        if (n <= 0) return;
        int before = align >= Lin.ALIGN_TAG ? 1 : align <= -Lin.ALIGN_TAG ? -1 : 0;
        align = (int) Math.max(-Lin.ALIGN_MAX, Math.min(Lin.ALIGN_MAX, align + (chaoticWay ? -n : n)));
        int after = align >= Lin.ALIGN_TAG ? 1 : align <= -Lin.ALIGN_TAG ? -1 : 0;
        if (alignTag == 9) alignTag = before;
        if (after != alignTag) {
            alignTag = after;
            log("성향이 " + alignName() + "(으)로 바뀌었다");
            if (ready) pop("성향: " + alignName(), alignColor(), WX, true);
        }
    }

    public String toggleWay() {
        chaoticWay = !chaoticWay;
        return chaoticWay ? "카오틱의 길: 사냥할수록 성향이 내려가요. 골드·드랍·치명타가 오르지만 쓰러질 때 잃는 게 조금 늘어요"
                : "라우풀의 길: 사냥할수록 성향이 올라요. 경험치가 오르고 상점·뽑기가 싸지고 쓰러질 때 덜 잃어요";
    }

    public String alignInfo() {
        int lp = (int) Math.round(lawK() * 100), cp = (int) Math.round(chaosK() * 100);
        String fx = align > 0 ? "경험치 +" + Math.round(15 * lawK()) + "% · 물약·뽑기 -" + Math.round(20 * lawK()) + "% · 사망 손실 -" + Math.round(50 * lawK()) + "%"
                : align < 0 ? "골드 +" + Math.round(20 * chaosK()) + "% · 드랍 +" + Math.round(30 * chaosK()) + "% · 치명타 +" + Math.round(3 * chaosK()) + "%p · 사망 손실 +" + Math.round(50 * chaosK()) + "%"
                : "아직 기울지 않았어요";
        return "성향 " + alignName() + " (" + String.format(java.util.Locale.KOREA, "%,d", align) + ")" + (align > 0 ? " · 라우풀 " + lp + "%" : align < 0 ? " · 카오틱 " + cp + "%" : "")
                + "\n" + fx + "\n지금 " + (chaoticWay ? "카오틱의 길 (처치마다 -1)" : "라우풀의 길 (처치마다 +1)") + " · 방치 중 사냥도 쳐요";
    }

    // ----- 사망 패널티(가볍게)와 부활 주문서 -----
    public static final int RES_MAX = 20;
    public int resScrolls = 2;
    public long deaths, resUsed;

    public void addRes(int n) { resScrolls = Math.min(RES_MAX, resScrolls + n); }
    public double resCost() { return Math.ceil(potCost() * 40); }

    public String buyRes() {
        if (resScrolls >= RES_MAX) return "부활 주문서는 " + RES_MAX + "장까지 가질 수 있어요";
        double c = resCost();
        if (gold < c) return "골드가 부족해요 (부활 주문서 " + fmt(c) + "G)";
        gold -= c; addRes(1);
        return "부활 주문서를 샀어요 (" + resScrolls + "장)";
    }

    /** 쓰러진 순간(필드 보스·공성·질주 제외): 주문서가 있으면 한 장 써서 아무것도 잃지 않고,
     *  없으면 다음 레벨까지 필요한 경험치의 4%를 잃는다(레벨은 내려가지 않음). 카오틱이면 가끔 골드 주머니도 흘린다. */
    private void deathPenalty() {
        deaths++;
        if (resScrolls > 0) {
            resScrolls--; resUsed++;
            pop("부활 주문서가 지켜 줬다 (" + resScrolls + "장)", 0xFFFFF0A0, WX, false);
            log("쓰러졌지만 부활 주문서로 무사히 일어났다");
            chat("부활 주문서가 빛나며 몸을 감쌉니다. (손실 없음)", CH_SYS);
            return;
        }
        double k = (1 - 0.5 * lawK()) * (1 + 0.5 * chaosK());
        double lose = Math.min(exp, expNeed() * 0.04 * k);
        exp -= lose;
        String m = "경험치 -" + Math.round(lose / expNeed() * 1000) / 10.0 + "%";
        if (chaosK() > 0 && rnd.nextDouble() < 0.3 * chaosK()) {
            double g = gold * 0.03;
            gold -= g;
            m += ", 골드 주머니 -" + fmt(g) + "G";
        }
        pop(m, 0xFFFF8A8A, WX, false);
        log("쓰러졌다… " + m);
        chat("[경고] 쓰러졌습니다. " + m, CH_WARN);
    }

    // ----- 장비 세트·각인 -----
    /** 각인: (종류+1)*100 + 값. 0이면 없음 */
    public int insW, insA, insC;

    public int ins(int slot) { return slot == 0 ? insW : slot == 1 ? insA : insC; }
    private void setIns(int slot, int v) { if (slot == 0) insW = v; else if (slot == 1) insA = v; else insC = v; }

    int rollIns(int rar) {
        if (rar < RARE) return 0;
        int type = rnd.nextInt(Lin.INS.length);
        int[] r = Lin.INS_RANGE[rar];
        int v = Lin.insScale(type, r[0] + rnd.nextInt(r[1] - r[0] + 1));
        return (type + 1) * 100 + v;
    }

    /** 세 칸 각인의 그 종류 합 (%) */
    double insSum(int type) {
        int n = 0;
        for (int s = 0; s < 3; s++) { int c = ins(s); if (c > 0 && c / 100 - 1 == type && itemRarity(s) >= RARE) n += c % 100; }
        return n / 100.0;
    }

    public String insText(int slot) {
        int c = ins(slot);
        if (c <= 0 || itemRarity(slot) < RARE) return null;
        int type = c / 100 - 1;
        return "각인: " + Lin.INS[type] + (type == 6 ? " -" : " +") + c % 100 + (type == 2 ? "%p" : "%");
    }

    public double insCost(int slot) { return Math.ceil(goldAt(Math.max(1, itemLv(slot))) * 40 * Math.max(1, itemRarity(slot) - 1)); }

    public String reroll(int slot) {
        int rar = itemRarity(slot);
        if (rar < RARE) return "각인은 희귀 이상 장비에만 새길 수 있어요";
        double c = insCost(slot);
        if (gold < c) return "골드가 부족해요 (각인 다시 새기기 " + fmt(c) + "G)";
        gold -= c;
        setIns(slot, rollIns(rar));
        if (ready) fx("fx_glitter", WX, GROUND - 30, 50, 0.5, false, false);
        return SLOT[slot] + " " + insText(slot);
    }

    /** 맞춘 세트: 희귀 이상 같은 등급(그 위 등급도 셈) 장비가 2개·3개면 가장 높은 등급 세트 [등급, 개수], 없으면 null */
    public int[] setNow() {
        int[] best = null;
        int score = 0;
        for (int r = LEGEND; r >= RARE; r--) {
            int n = 0;
            for (int s = 0; s < 3; s++) if (itemRarity(s) >= r) n++;
            if (n < 2) continue;
            int[] f = Lin.SET_FX[r];
            int sc = n >= 3 ? f[1] + f[2] + f[3] : f[0];   // 더 센 쪽: 높은 등급 2개보다 한 등급 낮은 3개가 나을 수 있다
            if (sc > score) { score = sc; best = new int[]{r, n}; }
        }
        return best;
    }

    double setFx(int k) {
        int[] st = setNow();
        if (st == null) return 0;
        int[] f = Lin.SET_FX[st[0]];
        if (k == 0) return (st[1] >= 3 ? f[1] : f[0]) / 100.0;
        return st[1] >= 3 ? (k == 1 ? f[2] : f[3]) / 100.0 : 0;
    }

    public String setInfo() {
        int[] st = setNow();
        StringBuilder b = new StringBuilder();
        if (st == null) b.append("세트 없음 · 희귀 이상 같은 등급 장비 2개부터 세트 효과가 붙어요");
        else {
            int[] f = Lin.SET_FX[st[0]];
            b.append(Lin.SET[st[0]]).append(" (").append(st[1]).append("/3) · 공격 +").append(st[1] >= 3 ? f[1] : f[0]).append("%");
            if (st[1] >= 3) b.append(" · 체력 +").append(f[2]).append("%").append(f[3] > 0 ? " · 골드 +" + f[3] + "%" : "");
            else b.append(" · 3개면 공격 +").append(f[1]).append("% 체력 +").append(f[2]).append("%");
        }
        for (int s = 0; s < 3; s++) { String t = insText(s); if (t != null) b.append("\n").append(SLOT[s]).append(" ").append(t); }
        return b.toString();
    }

    // ----- 모두 합친 배수 -----
    double linAtk() { return (1 + polyFx(0) + collectAtk() + setFx(0) + insSum(0) + dollFx(6)) * clanBuff(); }
    double linHp() { return 1 + polyFx(1) + collectHp() + setFx(1) + insSum(1) + dollFx(2); }
    double linSpd() { return 1 + polyFx(2) + insSum(5) + dollFx(1); }
    double linCrit() { return insSum(2) + dollFx(5) + 0.03 * chaosK(); }
    double linTaken() { return Math.max(0.5, 1 - insSum(6) - dollFx(7)); }
    double linGold() { return (1 + setFx(2) + insSum(3) + dollFx(0) + 0.2 * chaosK()) * (1 + 0.02 * (clanLv - 1)); }
    double linExp() { return (1 + insSum(4) + dollFx(3) + 0.15 * lawK()) * (1 + 0.02 * (clanLv - 1)); }
    double linDrop() { return 1 + dollFx(4) + 0.3 * chaosK(); }

    // ----- 혈맹 (가상의 혈맹원이 가끔 사냥을 거들고, 공성전에는 모두 모인다) -----
    public int clanLv = 1, clanExp;
    public long clanKills;
    /** 혈맹원별로 곁에 머무는 끝 시각 */
    public transient double[] clanUntil = new double[Lin.CLAN.length], clanAnim = {-9, -9, -9, -9, -9, -9};
    private transient double[] clanHitT = new double[Lin.CLAN.length];
    private transient double clanT = 25;

    /** 혈맹 이름: 함께하기에서 가입한 혈맹이 있으면 그 이름, 없으면 기본 이름 */
    public String clanTitle() { return clanName == null || clanName.isEmpty() ? Lin.CLAN_NAME : clanName; }

    /** 혈맹 버프: 혈맹 레벨마다 공격 +2% */
    double clanBuff() { return 1 + 0.02 * (clanLv - 1); }
    public int clanMemberLv(int i) { return Math.max(1, topLevel + Lin.CLAN_LV[i] + clanLv); }
    public String clanLook(int i) { return "c" + Lin.CLAN_JOB[i] + Math.max(1, Math.min(4, 1 + (clanLv + i % 3) / 3)); }
    public boolean clanHere(int i) { return time < clanUntil[i]; }
    public int clanNeed() { return 3 + clanLv * 2; }

    private void clanXp(int n) {
        if (clanLv >= Lin.CLAN_MAX_LV) return;
        clanExp += n;
        while (clanLv < Lin.CLAN_MAX_LV && clanExp >= clanNeed()) {
            clanExp -= clanNeed(); clanLv++;
            log(clanTitle() + " " + clanLv + "레벨! (공격·경험치·골드 +" + 2 * (clanLv - 1) + "%)");
            if (ready) pop("혈맹 레벨 " + clanLv + "!", 0xFF8CF08C, WX, true);
        }
    }

    private void clanTick(double dt) {
        if (dead) return;
        clanT -= dt;
        if (clanT <= 0 && !mons.isEmpty() && siegeMon == null) {
            clanT = 50 + rnd.nextDouble() * 40;
            int a = rnd.nextInt(Lin.CLAN.length), b = (a + 1 + rnd.nextInt(Lin.CLAN.length - 1)) % Lin.CLAN.length;
            clanUntil[a] = clanUntil[b] = time + 15;
            pop("혈맹 「" + Lin.CLAN[a] + "」「" + Lin.CLAN[b] + "」 합류!", 0xFF8CF08C, WX, true);
        }
        for (int i = 0; i < Lin.CLAN.length; i++) {
            if (!clanHere(i)) continue;
            clanHitT[i] -= dt;
            if (clanHitT[i] > 0) continue;
            clanHitT[i] = 0.9 + 0.3 * rnd.nextDouble();
            Mon pick = null;
            for (Mon m : mons) if (time - m.born >= ENTRY_SEC && m.hp > 0 && (pick == null || rnd.nextInt(3) == 0)) pick = m;
            if (pick == null) continue;
            clanAnim[i] = time;
            double dmg = rawAtk() * 0.45 * (1 + 0.1 * clanLv) * (0.9 + 0.2 * rnd.nextDouble());
            float cx = WX + Lin.CLAN_DX[i];
            if (Lin.CLAN_JOB[i] == 2 || Lin.CLAN_JOB[i] == 3) shot(Lin.CLAN_JOB[i] == 3 ? "fx_magic" : "fx_heal", cx, GROUND - 40, (float) pick.x, GROUND - 22, 0.3);
            else fx("fx_slash", (float) pick.x, GROUND - 26, 34, 0.2, false, pick.side < 0);
            hit(pick, dmg, false, null, 3);
        }
    }

    // ----- 주간 공성전: 한 주에 한 번, 혈맹원 모두와 성주를 친다. 성벽(체력)은 도전 사이에 남는다 -----
    public long siegeWon = -1, siegeTry = -1, siegeWins;
    public double siegeLeft = 1;
    public transient Mon siegeMon;
    private transient double siegeUntil;

    public static long weekNow() { return Lin.weekId(localMs(wallNow())); }
    public boolean siegeOpen() { return siegeWon != weekNow(); }
    public String siegeName() { return Lin.SIEGE[(int) Math.floorMod(weekNow(), (long) Lin.SIEGE.length)]; }
    public double siegeLeftNow() { return siegeTry == weekNow() ? siegeLeft : 1; }

    public String startSiege() {
        if (!siegeOpen()) return "이번 주 공성전은 이미 이겼어요. 월요일 0시에 새 성주가 와요";
        if (siegeMon != null) return "공성전이 한창이에요!";
        if (!ready || dead) return "전사가 일어나면 도전할 수 있어요";
        if (fboss != null || boss || duel != null) return "지금 싸우는 보스를 먼저 정리해요";
        long w = weekNow();
        if (siegeTry != w) { siegeTry = w; siegeLeft = 1; }
        for (Mon o : mons) fx("fx_poof", (float) o.x, GROUND - 20, 40, 0.35, false, false);
        mons.clear(); target = null; travelWanted = false; travel = false;
        Mon m = new Mon();
        m.boss = true; m.zoneBoss = true; m.fb = true; m.siege = true; m.title = siegeName();
        m.key = Lin.SIEGE_KEY[(int) Math.floorMod(w, (long) Lin.SIEGE_KEY.length)];
        m.max = Math.max(monHpAt(stage) * bossHpMult(stage), estDps() * 400);   // 혈맹과 함께 75초씩 두세 번 도전해야 무너진다
        m.hp = m.max * Math.max(0.02, siegeLeft);
        m.side = face; m.lane = 0; m.x = WX + m.side * 130; m.born = time; m.tAtk = 1.4;
        see(m.key);
        mons.add(m);
        siegeMon = m;
        siegeUntil = time + Lin.SIEGE_SEC;
        for (int i = 0; i < Lin.CLAN.length; i++) clanUntil[i] = siegeUntil;
        sfx |= SFX_BOSS; flashAt = time; shakeAt = time;
        fx("fx_warning", WX, 46, 44, 1.4, false, false);
        pop("공성전! 「" + m.title + "」", 0xFFFFB070, WX, true);
        chat("[공지] " + clanTitle() + "이(가) 「" + m.title + "」의 성을 공격합니다!", CH_NOTICE);
        return "공성전 시작! 혈맹원 " + Lin.CLAN.length + "명이 함께 싸워요 (" + (int) Lin.SIEGE_SEC + "초 · 남은 성벽 " + Math.round(m.hp / m.max * 100) + "%)";
    }

    private void siegeTick() {
        if (siegeMon == null) return;
        boolean gone = !mons.contains(siegeMon);
        if (!gone && time < siegeUntil) return;
        Mon m = siegeMon;
        siegeLeft = Math.max(0.02, m.hp / m.max);
        if (!gone) { fx("fx_poof", (float) m.x, GROUND - 30, 90, 0.5, false, false); mons.remove(m); target = null; }
        siegeMon = null;
        for (int i = 0; i < Lin.CLAN.length; i++) clanUntil[i] = Math.min(clanUntil[i], time);
        pop("공성 후퇴… 남은 성벽 " + Math.round(siegeLeft * 100) + "%", 0xFFB0B0C0, WX, true);
        log("공성전 「" + m.title + "」 후퇴 · 남은 성벽 " + Math.round(siegeLeft * 100) + "%");
        spawnT = 1;
    }

    private void siegeWin(Mon m) {
        siegeMon = null; siegeWon = weekNow(); siegeLeft = 1; siegeWins++;
        for (int i = 0; i < Lin.CLAN.length; i++) clanUntil[i] = time + 4;
        double g = fbGold() * 4;
        gold += g;
        gainExp(expAt(stage) * 120 * moodMult());
        addWards(3); addRes(3); blessScrolls = Math.min(SCROLL_MAX, blessScrolls + 2);
        hp = maxHp();
        float x = (float) m.x;
        drop(true, true, x, EPIC);
        gainPoly(RARE, true);
        gainDoll(1, true);
        clanXp(3);
        flashAt = time; shakeAt = time; hitStop = Math.max(hitStop, 0.4);
        fx("fx_levelup", WX, GROUND - 34, 110, 1.1, true, false);
        fx("fx_coins", x, GROUND - 40, 80, 1.0, true, false);
        pop("공성 승리! 「" + m.title + "」 함락 · +" + fmt(g) + "G", 0xFFFFE14D, WX, true);
        log("공성전 승리! 「" + m.title + "」 함락 (+" + fmt(g) + "G · 영웅 장비 · 변신 카드 · 인형)");
        say(Lines.BOSS_WIN);
        events |= EV_ITEM;
        spawnT = 1.5;
    }

    public String siegeInfo() {
        long w = weekNow();
        long left = (w + 1) * Lin.WEEK + 4 * Lin.DAY - localMs(wallNow());
        String until = left / Lin.DAY > 0 ? left / Lin.DAY + "일 " + left % Lin.DAY / 3600000 + "시간" : left / 3600000 + "시간 " + left % 3600000 / 60000 + "분";
        if (!siegeOpen()) return "이번 주 「" + siegeName() + "」 함락 완료! 새 성주까지 " + until + "\n공성 승리 " + siegeWins + "번";
        return "이번 주 성주 「" + siegeName() + "」 · 남은 성벽 " + Math.round(siegeLeftNow() * 100) + "% · 마감까지 " + until
                + "\n한 번에 " + (int) Lin.SIEGE_SEC + "초, 깎은 성벽은 남아요 · 이기면 영웅 장비·변신 카드·인형·주문서 · 공성 승리 " + siegeWins + "번";
    }

    public String clanInfo() {
        StringBuilder b = new StringBuilder(clanTitle() + " Lv." + clanLv + (clanLv < Lin.CLAN_MAX_LV ? " (" + clanExp + "/" + clanNeed() + ")" : " (최고)")
                + " · 혈맹 효과 공격·경험치·골드 +" + 2 * (clanLv - 1) + "%\n");
        for (int i = 0; i < Lin.CLAN.length; i++) {
            b.append(i % 3 == 0 ? (i == 0 ? "" : "\n") : " · ").append(Lin.CLAN[i]).append(" ").append(JOB[Lin.CLAN_JOB[i]]).append(" Lv.").append(clanMemberLv(i));
        }
        b.append("\n가끔 둘씩 사냥을 거들고, 1,000마리 잡을 때마다 혈맹 경험치 +1");
        return b.toString();
    }

    // ----- 사냥 일지 -----
    public String journal = "";

    public void log(String text) {
        String line = (wallNow() / 60000L) + "|" + text.replace('\n', ' ');
        journal = journal.isEmpty() ? line : line + "\n" + journal;
        int cut = -1, n = 0;
        for (int i = 0; i < journal.length(); i++) if (journal.charAt(i) == '\n' && ++n >= Lin.LOG_MAX) { cut = i; break; }
        if (cut > 0) journal = journal.substring(0, cut);
    }

    /** 최근 n줄 (새것부터) */
    public java.util.List<String> logRecent(int n) {
        java.util.ArrayList<String> out = new java.util.ArrayList<>();
        if (journal.isEmpty()) return out;
        for (String l : journal.split("\n")) { if (out.size() >= n) break; out.add(Lin.logLine(l)); }
        return out;
    }

    /** 처치 한 번마다: 성향, 혈맹 기여 */
    private void linKill() {
        alignBy(1);
        if (rnd.nextDouble() < 0.002 * (1 + 3 * chaosK())) { curseScrolls = Math.min(SCROLL_MAX, curseScrolls + 1); chat("저주받은 강화 주문서를 얻었습니다.", 0xFFC080FF); }
        if (++clanKills % 1000 == 0) clanXp(1);
    }

    /** 자리를 비운 동안 n마리를 잡았을 때 */
    private void linAway(long n, int bossN) {
        alignBy(n);
        curseScrolls = (int) Math.min(SCROLL_MAX, curseScrolls + Math.round(n * 0.0005 * (1 + 3 * chaosK())));
        long before = clanKills;
        clanKills += n;
        clanXp((int) (clanKills / 1000 - before / 1000));
        int cards = 0;
        for (int i = 0; i < bossN; i++) if (rnd.nextDouble() < 0.04) { if (rnd.nextBoolean()) gainPoly(0, false); else gainDoll(0, false); cards++; }
    }

    // ---------- 더 리니지스럽게: 채팅창 시스템 메시지, 바닥 드랍 줍기, 축복·저주 주문서, 하드코어 강화, 물약 단계, 버프 ----------

    /** 채팅창 한 줄 */
    public static class Chat { public String text; public int color; public double born; }
    public transient ArrayList<Chat> chats = new ArrayList<>();
    public static final int CH_SYS = 0xFFFFE08A, CH_INFO = 0xFFEDEDED, CH_WORLD = 0xFFFF9AD8, CH_CLAN = 0xFF8CF08C, CH_WARN = 0xFFFF7A6A, CH_NOTICE = 0xFFFFB060;
    public static final int CHAT_MAX = 6;
    /** 채팅창 보이기 (설정) */
    public boolean chatOn = true;
    /** 어두운 중세 색감 (설정, 기본 켬) */
    public boolean dark = true;
    private transient double worldT = 25, clanChatT = 70;

    public void chat(String text, int color) {
        Chat c = new Chat();
        c.text = text; c.color = color; c.born = time;
        chats.add(c);
        while (chats.size() > CHAT_MAX) chats.remove(0);
    }

    /** 가끔 다른 모험가들의 소식이 월드 채팅으로 흐른다 (가상의 이름) */
    private void chatTick(double dt) {
        worldT -= dt;
        if (worldT <= 0) {
            worldT = 35 + rnd.nextDouble() * 50;
            String who = Lin.WORLD_NICK[rnd.nextInt(Lin.WORLD_NICK.length)];
            int k = rnd.nextInt(4);
            int slot = rnd.nextInt(3), rar = 2 + rnd.nextInt(3);
            String item = Items.NAME[slot][rar][rnd.nextInt(8)];
            if (k == 0) chat("[월드] " + who + "님이 +" + (8 + rnd.nextInt(5)) + " " + item + " 강화에 성공했습니다!", CH_WORLD);
            else if (k == 1) chat("[월드] " + who + "님이 " + item + "을(를) 획득했습니다.", CH_WORLD);
            else if (k == 2) chat("[월드] " + who + "님의 +" + (9 + rnd.nextInt(3)) + " " + item + "이(가) 증발했습니다…", CH_WORLD);
            else chat("[월드] " + who + "님이 필드 보스 「" + FBOSS[rnd.nextInt(FBOSS.length)] + "」를 쓰러뜨렸습니다.", CH_WORLD);
        }
        clanChatT -= dt;
        if (clanChatT <= 0) {
            clanChatT = 60 + rnd.nextDouble() * 60;
            chat("[혈맹] " + Lin.CLAN[rnd.nextInt(Lin.CLAN.length)] + ": " + Lin.CLAN_TALK[rnd.nextInt(Lin.CLAN_TALK.length)], CH_CLAN);
        }
    }

    // ----- 바닥에 떨어진 아이템: 잠깐 바닥에 놓였다가 전사에게 빨려 들어온다 (자동 줍기) -----
    public static class Loot { public String art; public float x, dy, vx; public int rar; public double born; }
    public transient ArrayList<Loot> loots = new ArrayList<>();
    public static final double LOOT_LIE = 0.9, LOOT_FLY = 0.35;

    private void lootDrop(float x, int slot, int rar) {
        Loot l = new Loot();
        l.art = "i_" + "wac".charAt(slot) + RARITY_ART[rar];
        l.x = Math.max(14, Math.min(186, x)); l.dy = dyAt(l.x); l.vx = (rnd.nextFloat() - 0.5f) * 30; l.rar = rar; l.born = time;
        loots.add(l);
        if (loots.size() > 6) loots.remove(0);
    }

    // ----- 축복·저주 주문서와 하드코어(증발) 강화 -----
    public int blessScrolls = 1, curseScrolls;
    /** 다음 강화에 쓸 주문서: 0 일반, 1 축복, 2 저주 */
    public int scrollMode;
    /** 하드코어 강화: 안전선 위 실패를 수호 주문서가 못 막으면 장비가 증발한다. 대신 성공 확률 +10% */
    public boolean hardEnh;
    public long evaporated;
    public static final int SCROLL_MAX = 99;
    public static final String[] SCROLL = {"일반", "축복", "저주"};

    public String cycleScroll() {
        scrollMode = (scrollMode + 1) % 3;
        return SCROLL[scrollMode] + " 주문서로 강화해요 · " + (scrollMode == 1 ? "+" + SAFE_ENH + "까지는 한 번에 +1~3, 그 위는 성공 확률 +15%" + " (" + blessScrolls + "장)"
                : scrollMode == 2 ? "반반 확률로 +2 또는 -1 (수호 주문서로 못 막아요) (" + curseScrolls + "장)" : "보통 강화");
    }

    public String toggleHard() {
        hardEnh = !hardEnh;
        return hardEnh ? "하드코어 강화 켬: +" + SAFE_ENH + " 위 실패를 수호 주문서가 못 막으면 장비가 증발해요. 대신 성공 확률 +10%"
                : "하드코어 강화 끔: 실패해도 장비는 사라지지 않아요";
    }

    /** 강화 수치 빛깔 이름 (문구용) */
    static String enhWord(int e) { return e >= 13 ? "금빛" : e >= 11 ? "붉은빛" : e >= 9 ? "보랏빛" : e >= 7 ? "푸른빛" : "하얀빛"; }

    private void evaporate(int slot) {
        String nm = itemName(slot);
        if (slot == 0) { wRar = -1; wLv = 0; } else if (slot == 1) { aRar = -1; aLv = 0; } else { cRar = -1; cLv = 0; }
        setEnh(slot, 0); setIns(slot, 0);
        evaporated++;
        log(nm + "이(가) 강렬하게 빛나더니 증발했다…");
        chat(nm + "이(가) 강렬하게 빛나더니 증발되어 사라집니다.", CH_WARN);
        if (ready) { shakeAt = time; flashAt = time; fx("fx_boom", WX + 14, GROUND - 30, 70, 0.5, false, false); pop("증발!", 0xFFFF5A4A, WX, true); }
    }

    // ----- 물약 단계: 스테이지가 오르면 더 진한 물약을 산다 -----
    public static final String[] POT_NAME = {"빨간 물약", "주황 물약", "맑은 물약"};
    public static final int[] POT_COLOR = {0xFFE0303A, 0xFFFF8A20, 0xFFEFF6FF};
    static final double[] POT_HEALS = {0.35, 0.5, 0.65}, POT_PRICE = {1, 1.6, 2.4};
    public int potTier() { return bestStage >= 100 ? 2 : bestStage >= 40 ? 1 : 0; }
    public double potHeal() { return POT_HEALS[potTier()]; }

    // ----- 버프: 가속 물약(공격속도)과 용기의 주문(공격력). 켜 두면 떨어질 때 알아서 사서 쓴다 -----
    public boolean autoHaste, autoBrave;
    public transient double hasteUntil = -1, braveUntil = -1;
    public static final double BUFF_SEC = 300;
    public double hasteCost() { return Math.ceil(potCost() * 15); }
    public double braveCost() { return Math.ceil(potCost() * 20); }
    public boolean hasteOn() { return time < hasteUntil; }
    public boolean braveOn() { return time < braveUntil; }
    double buffAtk() { return braveOn() ? 1.15 : 1; }
    double buffSpd() { return hasteOn() ? 1.33 : 1; }

    public String useHaste() {
        double c = hasteCost();
        if (gold < c) return "골드가 부족해요 (가속 물약 " + fmt(c) + "G)";
        gold -= c; hasteUntil = Math.max(hasteUntil, time) + BUFF_SEC;
        if (ready) { fx("fx_glitter", WX, GROUND - 20, 50, 0.6, false, false); chat("몸이 빨라지는 것을 느낍니다. (가속 " + (int) ((hasteUntil - time) / 60) + "분)", CH_SYS); }
        return "가속 물약! 5분 동안 공격속도 ×1.33";
    }

    public String useBrave() {
        double c = braveCost();
        if (gold < c) return "골드가 부족해요 (용기의 주문 " + fmt(c) + "G)";
        gold -= c; braveUntil = Math.max(braveUntil, time) + BUFF_SEC;
        if (ready) { fx("fx_levelup", WX, GROUND - 34, 60, 0.6, true, false); chat("용기가 솟아오릅니다. (용기 " + (int) ((braveUntil - time) / 60) + "분)", CH_SYS); }
        return "용기의 주문! 5분 동안 공격력 +15%";
    }

    private transient double buffT;

    private void buffTick(double dt) {
        buffT -= dt;
        if (buffT > 0 || dead) return;
        buffT = 1;
        if (mons.isEmpty()) return;
        // 골드가 넉넉할 때만(비용의 5배 이상) 알아서 쓴다
        if (autoHaste && !hasteOn() && gold >= hasteCost() * 5) useHaste();
        if (autoBrave && !braveOn() && gold >= braveCost() * 5) useBrave();
    }

    public String buffInfo() {
        return "가속 물약 " + (hasteOn() ? "남은 " + (int) Math.ceil((hasteUntil - time) / 60) + "분" : "꺼짐") + " · 용기의 주문 " + (braveOn() ? "남은 " + (int) Math.ceil((braveUntil - time) / 60) + "분" : "꺼짐")
                + "\n지금 물약: " + POT_NAME[potTier()] + " (체력 " + Math.round(potHeal() * 100) + "%) · 최고 스테이지 40에 주황, 100에 맑은 물약";
    }

    // ---------- 폭젠(몰이사냥) ----------
    // 30분마다 5분(매시 10~15분, 40~45분) 사냥터에 몬스터가 쏟아진다. 필드 보스(2시간마다 정각 15분)와 겹치지 않는다.
    // 몰려온 잔몹은 약하고(체력 ×SWARM_HP) 한 마리 몫이 작아서(골드 ×SWARM_LOOT·경험치 ×SWARM_EXP, 스테이지 진행 ×SWARM_KILL),
    // 많이 잡아도 같은 시간의 평소 사냥보다 1.5배 남짓만 더 번다 (FrenzyTest가 확인). 대신 한 번에 쓸어 담는 맛이 있다.
    public static final long FRENZY_PERIOD = 30 * 60000L, FRENZY_AT = 10 * 60000L, FRENZY_LEN = 5 * 60000L;
    static double SWARM_HP = 0.55, SWARM_LOOT = 0.34, SWARM_EXP = 0.24, SWARM_KILL = 0.25;
    /** 화면에 한 번에 보이는 몰이 몬스터 상한 (바탕화면 40, 작은 창 24, 절전 24) */
    public static final int FRENZY_MAX = 40, FRENZY_MAX_SMALL = 24;
    static final int[] FRENZY_HUNT = {24, 32, 40, 40};
    static final double SWEEP_CD = 1.5;
    /** 몰이 콤보: 1.6초 안에 다음 처치가 이어지면 계속 센다 */
    static final double MOB_GAP = 1.6;

    /** 지난 몰이 최고 기록, 폭젠에서 잡은 수 합 (저장) */
    public int mobBest, frenzyKills;
    /** 절전 모드(배경화면 lite)면 몰이 수를 줄인다 */
    public transient boolean liteSwarm;
    /** 테스트: 폭젠을 강제로 켜거나(1) 끈다(-1). 0이면 시계대로 */
    transient int frenzyForce;
    public transient boolean frenzy;
    public transient int mobCombo, frenzyRun, sweepN;
    public transient double mobComboAt = -9, frenzyFrom = -9, sweepAt = -9, mobPopAt = -9;
    private transient double swarmAcc, frenzyCheckT, frenzyNotiT;
    private transient int sweepKills = -1;

    public static boolean frenzyOpen(long now) { long k = Math.floorMod(localMs(now), FRENZY_PERIOD); return k >= FRENZY_AT && k < FRENZY_AT + FRENZY_LEN; }
    /** 다음 폭젠까지(열려 있으면 끝날 때까지) 남은 밀리초 */
    public static long frenzyLeft(long now) {
        long k = Math.floorMod(localMs(now), FRENZY_PERIOD);
        if (k >= FRENZY_AT && k < FRENZY_AT + FRENZY_LEN) return FRENZY_AT + FRENZY_LEN - k;
        return Math.floorMod(FRENZY_AT - k, FRENZY_PERIOD);
    }

    public int frenzyCap() {
        int c = FRENZY_HUNT[huntNow()];
        if (spread <= 0 || liteSwarm) c = Math.min(c, FRENZY_MAX_SMALL);
        return Math.min(FRENZY_MAX, c);
    }

    /** 몰이 콤보에 붙는 경험치 덤 (10마리마다 +1%, 최대 +20%) */
    double mobBonus() { return 1 + Math.min(0.2, mobCombo / 1000.0); }

    private void frenzyTick() {
        if (time < frenzyCheckT) return;
        frenzyCheckT = time + 0.5;
        long now = wallNow();
        boolean open = frenzyForce > 0 || frenzyForce == 0 && frenzyOpen(now);
        boolean can = open && ready && fboss == null && siegeMon == null && !travel;
        if (can && !frenzy) {
            frenzy = true; frenzyFrom = time; frenzyRun = 0;
            travelWanted = false;
            sfx |= SFX_FEVER | SFX_BOSS;
            flashAt = time; shakeAt = time;
            fx("fx_warning", WX, 46, 40, 1.1, false, false);
            pop("폭젠! 몬스터가 몰려온다", 0xFFFF5A3C, WX, true);
            chat("[알림] " + HUNT[huntNow()] + "에 마물이 쏟아집니다! (5분)", CH_NOTICE);
            spawnT = 0;
        } else if (!open && frenzy) {
            frenzy = false;
            if (!boss && kills >= killsNeed() && !holding()) { boss = true; spawnT = 0.6; }
            if (frenzyRun > 0) {
                pop("폭젠 끝! " + frenzyRun + "마리", 0xFFFFD34D, WX, true);
                log("폭젠 " + frenzyRun + "마리 몰이 (최고 콤보 " + mobBest + ")");
            }
        } else if (frenzy && !can && (fboss != null || siegeMon != null)) {
            frenzy = false;   // 필드 보스·공성이 끼어들면 그쪽이 먼저다
        }
        if (!open && frenzyForce == 0 && ready && time >= frenzyNotiT) {
            long left = frenzyLeft(now);
            if (left <= 60000 && left > 50000) { frenzyNotiT = time + 30; chat("[알림] 1분 뒤 " + HUNT[huntNow()] + "에 폭젠이 시작됩니다.", CH_NOTICE); }
        }
    }

    /** 폭젠 중 스폰할 자리가 있는지 (스테이지 처치 수 제한 없이 상한까지 채운다) */
    private boolean frenzyRoom() { return frenzy && !boss && mons.size() - onTheWay() < frenzyCap(); }

    /** 한 번에 한 무리(4~8마리)씩 양쪽에서 몰려온다 */
    private void spawnPack() {
        int n = Math.min(4 + rnd.nextInt(5), frenzyCap() - mons.size());
        for (int i = 0; i < n; i++) {
            spawnOne();
            Mon m = mons.get(mons.size() - 1);
            m.swarm = true;
            m.golden = false;
            m.max = m.hp = monHpAt(stage) * swarmScale() * huntPow() * SWARM_HP;
            if (!fieldLive) { m.entry = rnd.nextInt(4) == 0 ? 2 : 0; if (m.entry == 0) m.x = WX + m.side * (110 + rnd.nextInt(40)); }
            m.tAtk = 0.6 + rnd.nextDouble() * 0.8;
        }
    }

    /** 휩쓸기: 가까이 몰린 몬스터가 많으면 칼을 크게 돌려 한꺼번에 쓸어버린다 */
    private void sweep() {
        int near = 0;
        for (Mon m : mons) if (time - m.born >= ENTRY_SEC && Math.abs(m.x - WX) <= REACH + 50) near++;
        if (near < 5 || time < sweepAt + SWEEP_CD) return;
        sweepAt = time; sweepN++;
        atkAnim = time;
        boolean crit = rnd.nextDouble() < critChance();
        double dmg = atk() * 2.4 * (crit ? critMult() : 1) * (feverOn() ? 1.3 : 1);
        fx("fx_whirl", WX, GROUND - 30, 150, 0.5, false, false);
        fx("fx_slam", WX, GROUND - 12, 120, 0.4, false, false);
        shakeAt = time; flashAt = time; hitStop = Math.max(hitStop, 0.09);
        sfx |= SFX_SLAM | SFX_SKILL;
        sweepKills = 0;
        for (Mon m : new ArrayList<>(mons)) if (time - m.born >= ENTRY_SEC && Math.abs(m.x - WX) <= REACH + 50) hit(m, dmg * (m.boss ? 0.5 : 1), false, null, 4);
        int k = sweepKills;
        sweepKills = -1;
        if (k >= 5) { pop(k + "마리 쓸어 담기!", 0xFFFFE14D, WX, true); mobPopAt = time; }
    }

    /** 경험치 구슬·금화: 처치 자리에서 튀어 올랐다가 전사에게 빨려 든다 (보상은 이미 받았고 보여 주기만 한다) */
    public static class Orb { public float x, dy, vx, vy; public double born; public boolean coin; }
    public transient ArrayList<Orb> orbs = new ArrayList<>();
    public static final double ORB_POP = 0.45, ORB_FLY = 0.35;

    private void orbBurst(Mon m) {
        int coins = 1 + rnd.nextInt(2);
        for (int i = 0; i <= coins; i++) {
            Orb o = new Orb();
            o.x = (float) m.x; o.dy = monDy(m); o.born = time + i * 0.03; o.coin = i > 0;
            o.vx = m.side * (10 + rnd.nextInt(40)) * (rnd.nextInt(3) == 0 ? -1 : 1); o.vy = -(70 + rnd.nextInt(60));
            orbs.add(o);
        }
        while (orbs.size() > 70) orbs.remove(0);
    }

    private void mobKill(Mon m) {
        if (time - mobComboAt > MOB_GAP) mobCombo = 0;
        mobCombo++; mobComboAt = time;
        if (sweepKills >= 0) sweepKills++;
        if (m.swarm) { frenzyRun++; frenzyKills++; orbBurst(m); }
        if (mobCombo > mobBest && mobCombo >= 10) {
            mobBest = mobCombo;
        }
        if (mobCombo == 50 || mobCombo == 100 || mobCombo % 200 == 0) { sfx |= SFX_FEVER; flashAt = time; }
    }

    // ---------- 거래소·수익 장부 (계산은 Trade, 시장은 Trade.market) ----------

    /** 가방(거래용 장비), 내 판매 목록, 산 매물 번호, 상인 다시 부른 횟수, 장부 */
    public String bag = "", mkList = "", mkBought = "", ledger = "";
    public int mkRoll, mkAsk = 1;
    /** 자리 비운 동안 팔린 물건 수와 골드 */
    public int pendSold;
    public double pendSoldGold;
    /** 거래로 번 골드 합(판매-구입 원가), 판매 수 */
    public double mkProfit;
    public long mkSales;
    /** 가방에서 고른 칸, 사려고 한 번 누른 매물(4초 안에 다시 누르면 산다) */
    public transient int mkSel = -1;
    transient long mkArm = -1, mkArmAt;
    private transient double mkT, ledgerT;

    boolean mkBoughtHas(long id) {
        for (String p : mkBought.split(",")) if (p.equals(String.valueOf(id))) return true;
        return false;
    }

    public java.util.List<Trade.Item> bagItems() { return Trade.items(bag); }
    public java.util.List<Trade.Listing> myListings() { return Trade.listings(mkList); }

    boolean bagAdd(Trade.Item it) {
        java.util.List<Trade.Item> b = bagItems();
        if (b.size() >= Trade.BAG_MAX) return false;
        b.add(it);
        bag = Trade.itemsEnc(b);
        return true;
    }

    /** 오늘 장부에 골드를 적는다 */
    void ledgerAdd(int k, double g) {
        if (g == 0) return;
        long d = Trade.day(wallNow());
        java.util.List<Trade.Day> l = Trade.days(ledger);
        Trade.Day t = l.isEmpty() ? null : l.get(l.size() - 1);
        if (t == null || t.day != d) {
            t = new Trade.Day(); t.day = d; l.add(t);
            while (l.size() > 8) l.remove(0);
        }
        t.v[k] += g;
        ledger = Trade.daysEnc(l);
    }

    /** 총자산: 골드 + 가방·판매 목록·입은 장비를 지금 시세로 */
    public double worth() {
        long now = wallNow();
        double w = gold;
        for (Trade.Item it : bagItems()) w += Trade.fair(it, now);
        for (Trade.Listing l : myListings()) w += l.price * (1 - Trade.FEE);
        for (int i = 0; i < 3; i++) if (itemRarity(i) >= 0) w += Trade.fair(new Trade.Item(i, itemRarity(i), itemLv(i), enh(i), ins(i)), now);
        return w;
    }

    /** 매물 i를 산다 (한 번 누르면 확인, 4초 안에 또 누르면 구입) */
    public String mkBuy(int i) {
        long now = wallNow();
        java.util.List<Trade.Listing> sh = Trade.market.shop(this, now);
        if (i < 0 || i >= sh.size()) return "그 매물은 이미 팔렸어요";
        Trade.Listing l = sh.get(i);
        if (gold < l.price) return "골드가 부족해요 (" + fmt(l.price) + "G 필요)";
        if (bagItems().size() >= Trade.BAG_MAX) return "가방이 가득 찼어요 (" + Trade.BAG_MAX + "칸). 먼저 팔아 주세요";
        if (mkArm != l.id || System.currentTimeMillis() - mkArmAt > 4000) {
            mkArm = l.id; mkArmAt = System.currentTimeMillis();
            double f = Trade.fair(l.it, now);
            return "「" + l.it.title() + "」 " + fmt(l.price) + "G · 시세 " + fmt(f) + "G (" + pct(l.price / f - 1) + ")\n한 번 더 누르면 사요";
        }
        mkArm = -1;
        if (!Trade.market.take(this, l, now)) return "한발 늦었어요. 다른 사람이 먼저 샀어요";
        gold -= l.price;
        bagAdd(l.it);
        String[] old = mkBought.isEmpty() ? new String[0] : mkBought.split(",");
        StringBuilder b = new StringBuilder();
        for (int k = Math.max(0, old.length - 23); k < old.length; k++) b.append(old[k]).append(',');
        mkBought = b.append(l.id).toString();
        ledgerAdd(Trade.L_BUY, l.price);
        mkProfit -= l.price;
        mkSel = bagItems().size() - 1;
        sfx |= SFX_COIN;
        chat("[거래] " + l.who + "님에게서 " + l.it.title() + "을(를) " + fmt(l.price) + "G에 샀습니다.", CH_NOTICE);
        return "샀어요! 가방에 넣었어요. 강화해서 비싸게 되팔 수도 있어요";
    }

    static String pct(double r) {
        long p = Math.round(r * 100);
        return p == 0 ? "시세 그대로" : p > 0 ? "시세보다 +" + p + "%" : "시세보다 " + p + "%";
    }

    public String mkPick(int i) {
        java.util.List<Trade.Item> b = bagItems();
        if (i < 0 || i >= b.size()) return null;
        mkSel = mkSel == i ? -1 : i;
        if (mkSel < 0) return "고르기를 풀었어요";
        Trade.Item it = b.get(i);
        long now = wallNow();
        return RARITY[it.rar] + " 「" + it.title() + "」 시세 " + fmt(Trade.fair(it, now)) + "G · 상인 " + fmt(Trade.npcPrice(it, now)) + "G";
    }

    private Trade.Item selItem() {
        java.util.List<Trade.Item> b = bagItems();
        return mkSel >= 0 && mkSel < b.size() ? b.get(mkSel) : null;
    }

    private void bagSet(Trade.Item it) {
        java.util.List<Trade.Item> b = bagItems();
        if (mkSel < 0 || mkSel >= b.size()) return;
        if (it == null) { b.remove(mkSel); mkSel = -1; } else b.set(mkSel, it);
        bag = Trade.itemsEnc(b);
    }

    public static double mkEnhCost(Trade.Item it) { return Math.ceil(it.base() * Trade.RAR_PREM[it.rar] * 0.03 * (it.enh + 1)); }
    public static double mkEnhRate(Trade.Item it) { return it.enh < SAFE_ENH ? 1 : Math.max(0.2, 0.75 - 0.08 * (it.enh - SAFE_ENH)); }

    /** 가방에서 고른 물건을 강화한다 (되팔기용). 안전선 위에서 실패하면 수호 주문서가 막고, 없으면 반반 +7로 떨어진다 */
    public String mkEnhance() {
        Trade.Item it = selItem();
        if (it == null) return "가방에서 강화할 물건을 먼저 골라 주세요";
        if (it.enh >= 15) return "+15가 끝이에요";
        double c = mkEnhCost(it);
        if (gold < c) return "골드가 부족해요 (" + fmt(c) + "G 필요)";
        gold -= c;
        mkProfit -= c;
        double before = Trade.fair(it, wallNow());
        if (rnd.nextDouble() < mkEnhRate(it)) {
            it.enh++;
            bagSet(it);
            sfx |= it.enh > SAFE_ENH ? SFX_ENH_BIG : SFX_ENH_OK;
            if (it.enh >= 8) chat("[거래] +" + it.enh + " " + it.name() + " 강화 성공! 값이 뛰었습니다.", CH_NOTICE);
            return "강화 성공! +" + it.enh + " · 시세 " + fmt(before) + " → " + fmt(Trade.fair(it, wallNow())) + "G";
        }
        if (wards > 0) { wards--; sfx |= SFX_WARD; return "강화 실패… 수호 주문서가 막아 줬어요 (+" + it.enh + " 그대로, " + wards + "장 남음)"; }
        sfx |= SFX_ENH_FAIL;
        if (rnd.nextBoolean()) return "강화 실패… 다행히 +" + it.enh + " 그대로예요";
        it.enh = SAFE_ENH;
        bagSet(it);
        sfx |= SFX_ENH_BREAK;
        return "강화 실패! +" + SAFE_ENH + "로 떨어졌어요";
    }

    public String mkAskCycle() {
        mkAsk = (mkAsk + 1) % Trade.ASK.length;
        return "올릴 값: " + Trade.ASK_NAME[mkAsk] + (mkAsk == 0 ? " (금방 팔려요)" : mkAsk >= 3 ? " (오래 걸릴 수 있어요)" : "");
    }

    /** 고른 물건을 거래소에 올린다 */
    public String mkSell() {
        Trade.Item it = selItem();
        if (it == null) return "가방에서 팔 물건을 먼저 골라 주세요";
        java.util.List<Trade.Listing> ls = myListings();
        if (ls.size() >= Trade.LIST_MAX) return "한 번에 " + Trade.LIST_MAX + "개까지 올릴 수 있어요";
        long now = wallNow();
        Trade.Listing l = new Trade.Listing();
        l.it = it;
        l.price = Math.ceil(Trade.fair(it, now) * Trade.ASK[mkAsk]);
        l.id = now;
        l.saleAt = Trade.market.saleAt(this, l, now);
        ls.add(l);
        mkList = Trade.listingsEnc(ls);
        bagSet(null);
        return "「" + it.title() + "」을(를) " + fmt(l.price) + "G에 올렸어요. 사는 사람이 나타나면 알려 줄게요 (수수료 " + Math.round(Trade.FEE * 100) + "%)";
    }

    /** 고른 물건을 상인에게 바로 판다 */
    public String mkNpc() {
        Trade.Item it = selItem();
        if (it == null) return "가방에서 팔 물건을 먼저 골라 주세요";
        double g = Trade.npcPrice(it, wallNow());
        gold += g;
        mkProfit += g;
        ledgerAdd(Trade.L_SELL, g);
        bagSet(null);
        sfx |= SFX_COIN;
        return "상인에게 바로 팔았어요 +" + fmt(g) + "G (거래소에 올리면 더 받을 수 있어요)";
    }

    /** 내 판매 목록 i를 내린다 (가방으로) */
    public String mkCancel(int i) {
        java.util.List<Trade.Listing> ls = myListings();
        if (i < 0 || i >= ls.size()) return null;
        if (bagItems().size() >= Trade.BAG_MAX) return "가방이 가득 차서 내릴 수 없어요";
        Trade.Listing l = ls.remove(i);
        mkList = Trade.listingsEnc(ls);
        bagAdd(l.it);
        return "「" + l.it.title() + "」을(를) 내려서 가방에 넣었어요";
    }

    public double mkRollCost() { return Math.ceil(goldAt(Math.max(1, bestStage)) * 15); }

    /** 상인을 다시 불러 매물을 바꾼다 */
    public String mkRefresh() {
        double c = mkRollCost();
        if (gold < c) return "골드가 부족해요 (" + fmt(c) + "G 필요)";
        gold -= c;
        mkRoll++;
        return "새 매물이 올라왔어요! (15분마다 저절로도 바뀌어요)";
    }

    /** 올려 둔 물건 가운데 살 사람이 나타난 것을 판다. away면 방치 중 (켤 때 요약에 모은다) */
    public int mkSettle(long now, boolean away) {
        if (mkList.isEmpty()) return 0;
        java.util.List<Trade.Listing> ls = myListings();
        int n = 0;
        for (int i = ls.size() - 1; i >= 0; i--) {
            Trade.Listing l = ls.get(i);
            if (l.saleAt > now) continue;
            ls.remove(i);
            double g = l.price * (1 - Trade.FEE);
            gold += g; mkProfit += g; mkSales++;
            ledgerAdd(Trade.L_SELL, g);
            String who = Trade.market.buyer(l);
            log((away ? "💤 " : "") + "💰 " + l.it.title() + " 판매 +" + fmt(g) + "G (" + who + ")");
            if (away) { pendSold++; pendSoldGold += g; }
            else {
                chat("[거래] " + who + "님이 " + l.it.title() + "을(를) " + fmt(l.price) + "G에 사 갔습니다!", CH_NOTICE);
                if (ready) pop("💰 판매 완료 +" + fmt(g) + "G", 0xFFFFE14D, WX, true);
                sfx |= l.it.rar >= EPIC ? SFX_EPIC : SFX_COIN;
            }
            n++;
        }
        if (n > 0) mkList = Trade.listingsEnc(ls);
        return n;
    }

    /** 1초마다: 팔린 물건 정리, 장부의 오늘 총자산 기록 */
    void mkTick(double dt) {
        mkT -= dt;
        if (mkT <= 0) { mkT = 1; mkSettle(wallNow(), false); }
        ledgerT -= dt;
        if (ledgerT <= 0) { ledgerT = 20; ledgerFlush(); ledgerWorth(); }
    }

    /** 사냥으로 번 골드는 프레임마다 모았다가 가끔 장부에 옮긴다 */
    private transient double huntAcc;

    void ledgerFlush() { double h = huntAcc; huntAcc = 0; ledgerAdd(Trade.L_HUNT, h); }

    void ledgerWorth() {
        ledgerAdd(Trade.L_HUNT, 1e-9);   // 오늘 줄이 없으면 만든다
        java.util.List<Trade.Day> l = Trade.days(ledger);
        if (l.isEmpty()) return;
        l.get(l.size() - 1).v[Trade.L_WORTH] = worth();
        ledger = Trade.daysEnc(l);
    }

    /** 장부 몇 줄 (오늘부터 거꾸로) */
    public String ledgerText(int max) {
        ledgerFlush();
        java.util.List<Trade.Day> l = Trade.days(ledger);
        if (l.isEmpty()) return "아직 적힌 게 없어요. 사냥하고 팔면 날마다 적혀요";
        long today = Trade.day(wallNow());
        StringBuilder b = new StringBuilder();
        for (int i = l.size() - 1, k = 0; i >= 0 && k < max; i--, k++) {
            Trade.Day d = l.get(i);
            long ago = today - d.day;
            String when = ago == 0 ? "오늘" : ago == 1 ? "어제" : ago + "일 전";
            double in = d.v[Trade.L_HUNT] + d.v[Trade.L_IDLE] + d.v[Trade.L_SELL];
            if (b.length() > 0) b.append('\n');
            b.append(when).append("  수입 ").append(fmt(in)).append(" G")
                    .append("  (사냥 ").append(fmt(d.v[Trade.L_HUNT])).append(" · 방치 ").append(fmt(d.v[Trade.L_IDLE]))
                    .append(" · 판매 ").append(fmt(d.v[Trade.L_SELL])).append(")")
                    .append(d.v[Trade.L_BUY] > 0 ? "  구입 -" + fmt(d.v[Trade.L_BUY]) : "");
        }
        return b.toString();
    }

    /** 총자산 한 줄: 어제 마지막보다 얼마나 늘었는지 */
    public String worthText() {
        double w = worth();
        java.util.List<Trade.Day> l = Trade.days(ledger);
        long today = Trade.day(wallNow());
        Trade.Day y = null;
        for (Trade.Day d : l) if (d.day < today && d.v[Trade.L_WORTH] > 0) y = d;
        String s = "총자산 " + fmt(w) + " G";
        if (y != null) {
            double r = w / y.v[Trade.L_WORTH] - 1;
            s += r >= 0 ? "  ▲ " + Math.round(r * 100) + "%" : "  ▼ " + Math.round(-r * 100) + "%";
            s += " (어제보다)";
        }
        return s + "\n거래 손익 " + (mkProfit >= 0 ? "+" : "") + fmt(mkProfit) + " G · 판매 " + mkSales + "번";
    }
}

