package com.jh.idlewarrior;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Map;
import java.util.Random;

/** 전사의 상태와 전투·성장 규칙. 안드로이드 API에 의존하지 않는다. */
public class GameState {
    public static final int EV_LEVEL = 1, EV_STAGE = 2, EV_ITEM = 4, EV_DOWN = 8, EV_HUNGRY = 16, EV_BANK_FULL = 32;
    public static final int KILLS_PER_STAGE = 10;
    public static final int OFFLINE_CAP_SEC = 8 * 3600;
    public static final String[] RARITY = {"일반", "희귀", "영웅", "전설"};
    public static final int[] RARITY_COLOR = {0xFF8A8399, 0xFF3F8CFF, 0xFFA05BF0, 0xFFFF9A1F};
    static final double[] RARITY_MULT = {1, 1.6, 2.4, 3.8};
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
    public static final String[] ZONE = {"햇살 초원", "속삭이는 숲", "고블린 소굴", "안개 늪지", "고대 묘지", "오크 전초기지", "타는 사막", "잊힌 피라미드", "산호 해안", "버려진 광산", "서리 고원", "저주받은 왕도", "불꽃 화산", "부유섬 군도", "마계 변경", "그림자 계곡", "용들의 무덤", "핏빛 대성당", "수정 미궁", "금단의 마도탑", "부유섬 군도", "천공의 성", "그림자 계곡", "혼돈의 균열", "마계 변경", "지옥 성채", "용들의 무덤", "세계수의 뿌리", "신들의 전장", "종말의 왕좌"};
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
    public boolean roam = true;   // 싸우는 사이사이 화면 안을 돌아다닌다
    // 환생해도 남는 값
    public int souls, rebirths, bestStage = 1;
    // 자리를 비운 동안 쌓인 보상 (메뉴에서 보여주고 비운다)
    public int bankSec, pendKills, pendItems;
    public double pendGold, pendExp;

    // 실시간 전투용 (저장하지 않음)
    public transient double hp, time, atkAnim = -9, hurtAnim = -9, comboAt = -9, shakeAt = -9;
    public transient ArrayList<Mon> mons = new ArrayList<>();
    public transient ArrayList<Fx> fxs = new ArrayList<>();
    public transient ArrayList<Corpse> corpses = new ArrayList<>();
    public transient double feverUntil = -1, flashAt = -9, hitStop;
    public transient int fever, swing;
    // 이동: 남은 몬스터를 정리하면(travelWanted) 새 자리로 걸어간다(travel). 창을 옮기는 일은 서비스가 한다.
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
    }

    // ---------- 수치 ----------

    public static double monHpAt(int st) { return 48 * Math.pow(1.19, st - 1); }
    public static double monAtkAt(int st) { return 5 * Math.pow(1.16, st - 1); }
    public static double goldAt(int st) { return 5 * Math.pow(1.16, st - 1); }
    public static double expAt(int st) { return 6 * Math.pow(1.13, st - 1); }
    public double expNeed() { return 30 * Math.pow(1.17, level - 1); }

    static double itemBonus(int lv, int rar) { return rar < 0 ? 0 : (0.10 + 0.03 * lv) * RARITY_MULT[rar]; }

    /** 영혼석 하나당 공격력·체력·골드가 5%씩 영구히 오른다. */
    public double soulMult() { return 1 + 0.05 * souls; }

    /** 환생할 때마다 동료 펫이 하나씩 합류하고, 한 마리당 공격력이 3% 오른다. */
    public int pets() { return Math.min(rebirths, PET.length); }

    /** 지금 환생하면 받는 영혼석. 스테이지 30부터 가능하다. */
    public int rebirthGain() { return stage >= REBIRTH_STAGE ? (stage - 20) / 2 : 0; }

    public String rebirth() {
        int gain = rebirthGain();
        if (gain == 0) return "스테이지 " + REBIRTH_STAGE + "부터 환생할 수 있어요";
        souls += gain;
        rebirths++;
        level = 1; stage = 1; kills = 0; atkUp = 0; hpUp = 0; critUp = 0; spdUp = 0;
        wLv = aLv = cLv = 0; wRar = aRar = cRar = -1;
        gold = 0; exp = 0; boss = false; dead = false;
        hp = maxHp();
        resetBattle();
        events |= EV_STAGE;
        String pet = rebirths <= PET.length ? " 동료 " + PET[rebirths - 1] + " 합류!" : "";
        return "환생 완료! 영혼석 +" + gain + "." + pet;
    }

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
    public static final int[] ALLY_STAGE = {10, 25, 45};
    static final double[] ALLY_COST = {150, 600, 2500};
    public transient double[] allyT = {1, 2, 3}, allyAnim = {-9, -9, -9};
    public transient int[] allyFace = {1, 1, 1};

    public int allyLv(int i) { return i == 0 ? ally0 : i == 1 ? ally1 : ally2; }
    private void setAlly(int i, int v) { if (i == 0) ally0 = v; else if (i == 1) ally1 = v; else ally2 = v; }
    public double allyCost(int i) { return ALLY_COST[i] * Math.pow(1.16, allyLv(i)); }
    double allyPow(int i) { return 1 + 0.1 * (allyLv(i) - 1); }

    public String allyDesc(int i) {
        if (allyLv(i) == 0) return "스테이지 " + ALLY_STAGE[i] + " 도달 시 합류";
        if (i == 0) return "멀리 있는 몬스터를 활로 쏜다 (공격력의 " + Math.round(35 * allyPow(0)) + "%)";
        if (i == 1) return "몬스터 무리를 폭발로 날린다 (공격력의 " + Math.round(60 * allyPow(1)) + "%)";
        return "전사의 체력을 회복시킨다 (" + String.format(java.util.Locale.US, "%.1f", 5 * (1 + 0.06 * (allyLv(2) - 1))) + "%)";
    }

    public String allyUp(int i) {
        if (allyLv(i) == 0) return "스테이지 " + ALLY_STAGE[i] + "에 도달하면 " + ALLY[i] + "가 합류해요";
        double c = allyCost(i);
        if (gold < c) return "골드가 부족해요 (" + fmt(c) + "G 필요)";
        gold -= c;
        setAlly(i, allyLv(i) + 1);
        return ALLY[i] + " Lv." + allyLv(i) + "! " + allyDesc(i);
    }

    /** 최고 스테이지에 따라 동료가 합류하고, 각자 알아서 싸운다. */
    private void party(double dt) {
        for (int i = 0; i < 3; i++) {
            if (allyLv(i) == 0) {
                if (bestStage < ALLY_STAGE[i]) continue;
                setAlly(i, 1);
                pop(ALLY[i] + " 합류!", 0xFF7CE0FF, WX, true);
                fx("fx_levelup", allyX(i), GROUND - 34, 50, 0.9, true, false);
            }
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
        h.key = key; h.x0 = x0; h.y0 = y0; h.x1 = x1; h.y1 = y1; h.dur = dur; h.born = time;
        shots.add(h);
        if (shots.size() > 12) shots.remove(0);
    }

    /** 자리를 비운 동안의 사냥 속도에 동료의 몫을 어림해 더한다. */
    double partyMult() { return 1 + (ally0 > 0 ? 0.3 * allyPow(0) : 0) + (ally1 > 0 ? 0.25 * allyPow(1) : 0); }

    public double hungerMult() { return hunger <= 0 ? 0.5 : hunger < 30 ? 0.8 : 1.0; }
    public double moodMult() { return mood >= 50 ? 1.2 : mood <= 0 ? 0.8 : 1.0; }

    /** 레벨이 오를수록 능력치가 3%씩 곱으로 붙는다. */
    double levelMult() { return Math.pow(1.03, level - 1); }

    public double atk() {
        return (10 + 3 * (level - 1) + 4 * atkUp) * levelMult() * (1 + itemBonus(wLv, wRar)) * (1 + 0.5 * itemBonus(cLv, cRar)) * hungerMult()
                * soulMult() * (1 + 0.03 * pets()) * jobAtk() * (time < berserkUntil ? 1.8 : 1);
    }

    public double maxHp() {
        return (120 + 20 * (level - 1) + 30 * hpUp) * levelMult() * (1 + itemBonus(aLv, aRar)) * (1 + 0.5 * itemBonus(cLv, cRar)) * soulMult() * jobHp();
    }

    public double critChance() { return 0.05 + 0.01 * critUp + (job == 3 ? 0.02 * tier() : 0); }

    public static final int SPD_MAX = 30;

    /** 한 번 휘두르는 데 걸리는 시간(초). 공격속도 훈련 한 번에 3%씩 빨라진다. */
    public double atkInterval() { return 0.5 / (1 + 0.03 * spdUp) / jobSpeed(); }

    /** 1초에 휘두르는 횟수. */
    public double atkSpeed() { return 1 / atkInterval(); }

    public double upCost(int kind) {
        if (kind == 0) return 10 * Math.pow(1.13, atkUp);
        if (kind == 1) return 10 * Math.pow(1.13, hpUp);
        if (kind == 3) return 80 * Math.pow(1.25, spdUp);
        return 60 * Math.pow(1.3, critUp);
    }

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
        public int side;      // -1 왼쪽, +1 오른쪽
        public int entry;     // 0 화면 밖에서 걸어온다, 1 하늘에서 떨어진다, 2 땅에서 솟는다
        public boolean boss, zoneBoss, golden;
        public String key;
        public float lane;    // 앞뒤 줄 (-1 뒤쪽 ~ +1 앞쪽)
        double tAtk;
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
        target = null;
        spawnT = 0.3;
    }

    public static final int FEVER_HITS = 60;

    /** 스테이지가 오를수록 한 번에 몰려오는 수와 잡아야 하는 수가 늘어난다. */
    public void endTravel() {
        travel = false; travelWanted = false;
        lastTravel = time;
        spawnT = 0.2;
    }

    private int maxAlive() { return boss ? 1 : Math.min(14, 3 + stage / 5); }
    public int killsNeed() { return KILLS_PER_STAGE + Math.min(40, stage / 2); }

    /** 수가 늘어나는 만큼 한 마리의 체력과 보상은 조금씩 줄인다. */
    double swarmScale() { return Math.sqrt((double) KILLS_PER_STAGE / killsNeed()); }

    public boolean feverOn() { return time < feverUntil; }

    private void spawnOne() {
        Mon m = new Mon();
        m.boss = boss; m.zoneBoss = zoneBoss();
        m.key = boss ? monsterKey() : ZONE_MON[zone()][rnd.nextInt(ZONE_MON[zone()].length)];
        m.golden = !boss && rnd.nextDouble() < 0.04;   // 가끔 황금 몬스터: 튼튼하지만 골드를 잔뜩 준다
        m.max = m.hp = monHpAt(stage) * (boss ? 6 : swarmScale() * (m.golden ? 4 : 1));
        m.lane = boss ? 0 : rnd.nextFloat() * 2 - 1;
        int l = 0, r = 0;
        for (Mon o : mons) { if (o.side < 0) l++; else r++; }
        m.side = boss ? face : l < r ? -1 : r < l ? 1 : rnd.nextBoolean() ? 1 : -1;
        m.entry = boss ? 0 : rnd.nextInt(3);
        m.x = m.entry == 0 ? WX + m.side * (124 + rnd.nextInt(20)) : WX + m.side * (40 + rnd.nextInt(56));
        m.born = time;
        m.tAtk = 0.7 + rnd.nextDouble() * 0.6;
        mons.add(m);
        if (boss) { say(Lines.BOSS_START); fx("fx_warning", WX, 46, 40, 1.1, false, false); }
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
        if (!ready) { ready = true; hp = maxHp(); resetBattle(); wT = 0.4; }
        // 세게 꽂힌 순간에는 시간이 잠깐 느려진다
        if (hitStop > 0) { hitStop -= dt; dt *= 0.12; }
        time += dt;
        decay(dt);
        for (int i = fxs.size() - 1; i >= 0; i--) if (time - fxs.get(i).born > fxs.get(i).dur) fxs.remove(i);
        for (int i = corpses.size() - 1; i >= 0; i--) if (time - corpses.get(i).born > 0.8) corpses.remove(i);
        for (int i = shots.size() - 1; i >= 0; i--) if (time - shots.get(i).born > shots.get(i).dur) shots.remove(i);
        if (level > topLevel) {
            int before = tier();
            topLevel = level;
            if (tier() > before) { flashAt = time; pop(jobTitle() + " 승급!", 0xFF7CE0FF, WX, true); fx("fx_levelup", WX, GROUND - 34, 80, 0.9, true, false); }
        }
        if (!dead && time >= nextIdle) say(hunger <= 0 ? Lines.STARVING : hunger < 30 ? Lines.HUNGRY : Lines.IDLE);
        if (dead) {
            reviveT -= dt;
            if (reviveT <= 0) { dead = false; hp = maxHp(); resetBattle(); wT = 0.6; }
            return;
        }
        if (time - comboAt > 2.5) combo = 0;

        // 몬스터가 화면 곳곳에서 나온다
        spawnT -= dt;
        if (roam && !boss && !travelWanted && time - lastTravel > 40) travelWanted = true;
        if (travelWanted && mons.isEmpty()) {
            travel = true;   // 서비스가 도착하면 endTravel()을 부른다
            return;
        }
        boolean room = travelWanted ? false : boss ? mons.isEmpty() : mons.size() < maxAlive() && kills + mons.size() < killsNeed();
        if (spawnT <= 0 && room) { spawnOne(); spawnT = boss ? 0.5 : (0.1 + rnd.nextDouble() * 0.3) * (mons.size() < maxAlive() / 2 ? 0.5 : 1); }

        // 다가와서 맨 앞줄이 되면 때린다
        for (Mon m : mons) {
            if (time - m.born < ENTRY_SEC || time < m.stunUntil) continue;
            double want = WX + m.side * ((m.boss ? 50 : 30) + 12 * rank(m));
            double step = 80 * dt;
            if (Math.abs(m.x - want) > step) { m.x += m.x < want ? step : -step; continue; }
            m.x = want;
            if (rank(m) > 0) continue;
            m.tAtk -= dt;
            if (m.tAtk > 0) continue;
            m.tAtk = 1.4;
            double dmg = monAtkAt(stage) * (m.boss ? 1.8 : 0.75) * (0.9 + 0.2 * rnd.nextDouble()) * jobTaken();
            hp -= dmg;
            m.atkAt = time; hurtAnim = time + 0.12;
            pop(fmt(dmg), 0xFFFF6B6B, WX, false);
            if (hp <= 0) {
                hp = 0; dead = true; reviveT = 4; combo = 0; travelWanted = false; travel = false; fever = 0; feverUntil = -1;
                if (boss) { boss = false; kills = 0; }
                events |= EV_DOWN;
                pop("쓰러졌다…", 0xFFFF6B6B, WX, true);
                say(Lines.DEFEATED);
                return;
            }
        }

        party(dt);
        Mon t = pickTarget();
        castSkills(dt, t);
        if (t != null && t.hp <= 0) t = pickTarget();
        wT -= dt;
        if (t == null) { wT = Math.max(wT, 0.05); return; }
        if (wT <= 0) {
            wT = atkInterval() / (feverOn() ? 1.8 : 1);
            boolean crit = rnd.nextDouble() < critChance();
            double dmg = atk() * (0.9 + 0.2 * rnd.nextDouble()) * (crit ? 2 : 1);
            atkAnim = time;
            swing++;
            if (swing % 3 == 0) {
                // 세 번째는 내려찍기: 양쪽 앞줄을 한꺼번에 날린다
                fx("fx_slam", WX + face * 22, GROUND - 14, 72, 0.4, false, face < 0);
                shakeAt = time; hitStop = Math.max(hitStop, 0.05);
                for (Mon m : new ArrayList<>(mons)) if (inReach(m) || Math.abs(m.x - WX) < REACH + 14) hit(m, dmg * 1.5, crit, null, 16);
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

    /** 몬스터 한 마리에게 피해를 준다. 밀려나고, 번쩍이고, 숫자가 뜬다. */
    private void hit(Mon m, double dmg, boolean crit, String label) { hit(m, dmg, crit, label, 12); }

    private void hit(Mon m, double dmg, boolean crit, String label, double push) {
        if (m.hp <= 0) return;
        m.hp -= dmg;
        m.hitAt = time + 0.05;
        m.x += m.side * push * (m.boss ? 0.25 : m.golden ? 0.6 : 1);
        combo++; comboAt = time;
        if (crit) hitStop = Math.max(hitStop, 0.05);
        if (!feverOn() && ++fever >= FEVER_HITS) {
            fever = 0;
            feverUntil = time + 8;
            flashAt = time;
            fx("fx_feverburst", WX, GROUND - 36, 110, 0.8, false, false);
            pop("FEVER!!", 0xFFFFE14D, WX, true);
        }
        float ix = (float) (m.x - m.side * 6), iy = GROUND - (m.boss ? 34 : 22);
        fx(crit || label != null ? "fx_crit" : "fx_hit", ix, iy, crit || label != null ? 42 : 26, crit ? 0.35 : 0.25, false, false);
        if (crit || label != null) shakeAt = time;
        // 함께 베인 몬스터까지 숫자를 띄우면 화면이 가려지므로 겨냥한 몬스터와 큰 타격만 보여준다
        if (push > 4 || crit || label != null) pop((label != null ? label + " " : "") + fmt(dmg) + (crit ? "!" : ""),
                label != null ? 0xFFFFA23F : crit ? 0xFFFFC21F : 0xFFFFFFFF, (float) m.x, crit || label != null);
        if (m.hp <= 0) onKill(m);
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
            skillT[i] = SKILL_CD[i] * jobSkillCd();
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
                double dmg = atk() * SKILL_DMG[i] * jobSkillDmg() * (0.9 + 0.2 * rnd.nextDouble());
                atkAnim = time;
                hitStop = Math.max(hitStop, 0.08);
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
    private boolean rush() {
        double base = atk() / (time < berserkUntil ? 1.8 : 1);
        return stage % STAGES_PER_ZONE != 0 && base * 2 >= monHpAt(stage) * swarmScale();
    }

    private void onKill(Mon m) {
        mons.remove(m);
        if (target == m) target = null;
        // 맞은 반대쪽으로 빙글빙글 날아간다
        Corpse c = new Corpse();
        c.key = m.key; c.x = (float) m.x; c.y = m.lane * 4; c.side = m.side; c.golden = m.golden; c.born = time;
        c.size = m.boss ? 78 : m.golden ? 48 : 40;
        c.vx = m.side * (120 + rnd.nextInt(90)); c.vy = -(150 + rnd.nextInt(90));
        corpses.add(c);
        if (corpses.size() > 16) corpses.remove(0);
        fx(m.boss ? "fx_boom" : "fx_poof", (float) m.x, GROUND - (m.boss ? 30 : 20), m.boss ? 96 : 40, m.boss ? 0.6 : 0.35, false, false);
        if (m.boss || m.golden) {
            fx("fx_coins", (float) m.x, GROUND - 30, m.boss ? 44 : 40, 0.7, true, false);
            if (m.golden) fx("fx_glitter", (float) m.x, GROUND - 24, 60, 0.6, false, false);
            shakeAt = time; flashAt = time; hitStop = Math.max(hitStop, m.boss ? 0.3 : 0.08);
        }
        totalKills++;
        double mm = moodMult() * (feverOn() ? 2 : 1);
        double sw = m.boss ? 1 : swarmScale();
        double g = goldAt(stage) * (m.boss ? 10 : m.golden ? 12 : 1) * sw * mm * soulMult(), e = expAt(stage) * (m.boss ? 8 : 1) * sw * moodMult();
        gold += g;
        if (m.boss || m.golden || mons.size() < 6 || rnd.nextInt(3) == 0) pop("+" + fmt(g) + "G", 0xFFFFD34D, (float) m.x, m.golden);
        gainExp(e);
        if (rnd.nextDouble() < (m.boss ? 0.35 : 0.08)) drop(m.boss, true);
        hp = Math.min(maxHp(), hp + maxHp() * (m.boss ? 1 : 0.08 * sw * jobHeal()));
        if (m.boss) {
            if (!boss) return;   // 쓰러졌다 일어난 뒤에 남아 있던 보스
            boss = false; kills = 0; stage++;
            bestStage = Math.max(bestStage, stage);
            events |= EV_STAGE;
            pop("STAGE " + stage, 0xFF7CF29C, WX, true);
            say(m.zoneBoss ? Lines.BOSS_WIN : Lines.STAGE_UP);
            spawnT = 0.6;
            if (roam) travelWanted = true;
        } else if (boss) {
            // 보스가 나온 뒤에 잡힌 잔몹은 세지 않는다
        } else if (rush()) {
            kills = 0; stage++;
            bestStage = Math.max(bestStage, stage);
            pop("돌파! STAGE " + stage, 0xFF7CF29C, WX, true);
        } else if (++kills >= killsNeed()) {
            boss = true;
            spawnT = 0.6;
        }
    }

    private void gainExp(double e) {
        exp += e;
        boolean up = false;
        int before = level;
        while (exp >= expNeed()) { exp -= expNeed(); level++; up = true; }
        for (int i = 0; i < SKILL.length; i++) {
            if (ready && before < SKILL_LV[i] && level >= SKILL_LV[i]) pop("새 기술: " + SKILL[i] + "!", 0xFFFFA23F, WX, true);
        }
        if (up) {
            events |= EV_LEVEL;
            if (ready) { hp = maxHp(); fx("fx_levelup", WX, GROUND - 34, 66, 0.9, true, false); pop("LEVEL UP!", 0xFF7CE0FF, WX, true); say(Lines.LEVEL_UP); }
        }
    }

    /** 장비를 하나 떨군다. 지금 것보다 좋으면 바로 입고, 아니면 골드로 판다. 입었으면 true. */
    private boolean drop(boolean fromBoss, boolean show) {
        int slot = rnd.nextInt(3);
        double r = rnd.nextDouble();
        int rar = fromBoss ? (r < 0.45 ? 1 : r < 0.85 ? 2 : r < 0.95 ? 3 : 0) : (r < 0.62 ? 0 : r < 0.90 ? 1 : r < 0.985 ? 2 : 3);
        int curLv = slot == 0 ? wLv : slot == 1 ? aLv : cLv, curRar = slot == 0 ? wRar : slot == 1 ? aRar : cRar;
        if (itemBonus(stage, rar) > itemBonus(curLv, curRar)) {
            if (slot == 0) { wLv = stage; wRar = rar; } else if (slot == 1) { aLv = stage; aRar = rar; } else { cLv = stage; cRar = rar; }
            events |= EV_ITEM;
            if (show) { pop(RARITY[rar] + " " + SLOT[slot] + "!", RARITY_COLOR[rar], WX, true); say(Lines.NEW_ITEM); }
            return true;
        }
        gold += goldAt(stage) * 3 * RARITY_MULT[rar];
        return false;
    }

    /** 전사가 말풍선으로 한마디 한다. */
    public void say(String[] set) {
        speech = Lines.pick(set, rnd);
        speechAt = time;
        nextIdle = time + 25 + rnd.nextInt(20);
    }

    private void pop(String t, int color, float x, boolean big) {
        Pop p = new Pop();
        p.text = t; p.color = color; p.x = x; p.big = big; p.born = time;
        pops.add(p);
        if (pops.size() > 22) pops.remove(0);
    }

    private void fx(String key, float x, float y, float size, double dur, boolean rise, boolean flip) {
        Fx f = new Fx();
        f.key = key; f.x = x; f.y = y; f.size = size; f.dur = dur; f.rise = rise; f.flip = flip; f.born = time;
        fxs.add(f);
        if (fxs.size() > 40) fxs.remove(0);
    }

    private void decay(double sec) {
        float before = hunger;
        hunger = (float) Math.max(0, hunger - sec * 100.0 / (6 * 3600));
        mood = (float) Math.max(0, mood - sec * 100.0 / (10 * 3600));
        if (before > 0 && hunger <= 0) events |= EV_HUNGRY;
    }

    // ---------- 자리를 비운 동안 ----------

    /** 마지막으로 본 뒤 흐른 시간만큼 방치 보상을 계산해 쌓는다. 실시간 전투 중에는 touch()만 부른다. */
    public void catchUp(long now) {
        long gap = lastSeen == 0 ? 0 : (now - lastSeen) / 1000;
        lastSeen = now;
        if (gap < 10) return;
        double m0 = hungerMult();
        decay(gap);
        int room = OFFLINE_CAP_SEC - bankSec;
        int sec = (int) Math.min(gap, Math.max(0, room));
        if (sec <= 0) return;
        if (bankSec < OFFLINE_CAP_SEC && bankSec + sec >= OFFLINE_CAP_SEC) events |= EV_BANK_FULL;
        bankSec += sec;
        // 평균 공격력으로 한 마리 잡는 시간을 어림한다 (스테이지는 올리지 않는다)
        double mult = (m0 + hungerMult()) / 2 / hungerMult();
        double avg = atk() * mult * (1 + critChance()) * partyMult();
        double hits = Math.ceil(monHpAt(stage) / avg);
        double killTime = hits * atkInterval() + 0.6;
        // 버티지 못하는 스테이지라면 쓰러지는 시간만큼 느려진다
        double taken = monAtkAt(stage) * killTime / 1.4;
        if (taken > maxHp() * 0.5) killTime += 4 * taken / maxHp();
        int n = (int) (sec / killTime);
        if (n <= 0) return;
        double mm = moodMult();
        double g = goldAt(stage) * n * mm * soulMult(), e = expAt(stage) * n * mm;
        gold += g; pendGold += g; pendExp += e; pendKills += n; totalKills += n;
        gainExp(e);
        int rolls = (int) Math.min(40, Math.round(n * 0.08));
        for (int i = 0; i < rolls; i++) if (drop(false, false)) pendItems++;
    }

    public void touch(long now) { lastSeen = now; bankSec = 0; }

    public boolean hasPending() { return pendKills > 0; }

    public String takePending() {
        String s = "자리 비운 동안 " + pendKills + "마리 처치! +" + fmt(pendGold) + "G"
                + (pendItems > 0 ? ", 새 장비 " + pendItems + "개" : "");
        pendKills = 0; pendItems = 0; pendGold = 0; pendExp = 0;
        say(Lines.WELCOME_BACK);
        return s;
    }

    // ---------- 행동 ----------

    public String feed() {
        if (hunger >= 95) return "배불러서 못 먹겠대요!";
        double c = feedCost();
        if (gold < c) return "골드가 부족해요 (" + fmt(c) + "G 필요)";
        gold -= c;
        hunger = Math.min(100, hunger + 40);
        say(Lines.FED);
        return "고기를 든든히 먹었어요 🍖";
    }

    public String cheer() {
        if (mood >= 95) return "이미 사기가 하늘을 찔러요!";
        mood = 100;
        say(Lines.CHEERED);
        return "응원을 받고 힘이 솟아요! 📣";
    }

    public String upgrade(int kind) {
        if (kind == 2 && critUp >= 45) return "치명타는 최대예요!";
        if (kind == 3 && spdUp >= SPD_MAX) return "공격속도는 최대예요!";
        double c = upCost(kind);
        if (gold < c) return "골드가 부족해요 (" + fmt(c) + "G 필요)";
        gold -= c;
        if (kind == 0) atkUp++;
        else if (kind == 1) { hpUp++; hp = Math.min(maxHp(), hp + 30); }
        else if (kind == 3) spdUp++;
        else critUp++;
        if (kind == 3) return "공격속도 훈련 완료!";
        return kind == 0 ? "공격 훈련 완료!" : kind == 1 ? "체력 훈련 완료!" : "치명타 훈련 완료!";
    }

    public int itemLv(int slot) { return slot == 0 ? wLv : slot == 1 ? aLv : cLv; }

    public String itemText(int slot) {
        int lv = slot == 0 ? wLv : slot == 1 ? aLv : cLv, rar = slot == 0 ? wRar : slot == 1 ? aRar : cRar;
        if (rar < 0) return SLOT[slot] + ": 없음";
        return SLOT[slot] + ": [" + RARITY[rar] + "] " + Items.NAME[slot][rar][lv % 8] + " +" + lv
                + "  (" + (slot == 0 ? "공격" : slot == 1 ? "체력" : "공격·체력") + " +" + Math.round(itemBonus(lv, rar) * (slot == 2 ? 50 : 100)) + "%)";
    }

    public String itemDesc(int slot) {
        int lv = slot == 0 ? wLv : slot == 1 ? aLv : cLv, rar = slot == 0 ? wRar : slot == 1 ? aRar : cRar;
        return rar < 0 ? "" : Items.DESC[slot][rar][lv % 8];
    }

    public int itemRarity(int slot) { return slot == 0 ? wRar : slot == 1 ? aRar : cRar; }

    public String need() {
        if (hunger <= 0) return "전사가 배고파서 힘을 못 써요! 🍖";
        if (hunger < 30) return "전사가 슬슬 배고파해요 🍖";
        if (mood <= 0) return "전사가 시무룩해요. 응원해 주세요 📣";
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

    public void save(Sink out) {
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
            }
        } catch (IllegalAccessException e) {
            throw new RuntimeException(e);
        }
    }
}
