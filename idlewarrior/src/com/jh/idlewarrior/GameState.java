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
    static final int HEAL = 3, BERSERK = 4, BASH = 1;
    public static final String[] PET = {"말랑이", "여우", "부엉이", "아기 용", "요정", "마법사 고양이", "시바", "펭귄", "아기 불사조", "꼬마 골렘", "유령 강아지", "토끼 기사", "고슴도치", "아기 유니콘", "마법책", "보물 두더지"};
    public static final String[] ZONE = {"햇살 초원", "속삭이는 숲", "고블린 소굴", "안개 늪지", "고대 묘지", "오크 전초기지", "타는 사막", "잊힌 피라미드", "산호 해안", "버려진 광산", "서리 고원", "저주받은 왕도", "불꽃 화산", "부유섬 군도", "마계 변경", "그림자 계곡", "용들의 무덤"};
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
            {"bone_dragon", "unicorn_corrupted", "angel_fallen"}};
    static final String[] ZONE_BOSS = {"mushroom_king", "treant", "goblin_king", "hydra", "vampire", "orc_warlord", "anubis_guard", "sphinx", "kraken_tentacle", "cyclops", "yeti", "dark_knight", "wyvern", "phoenix_chick", "demon_lord", "lich", "ancient_dragon"};

    // 저장되는 값
    public long lastSeen;
    public int level = 1, stage = 1, kills, atkUp, hpUp, critUp, spdUp;
    public int wLv, wRar = -1, aLv, aRar = -1, cLv, cRar = -1;
    public long totalKills;
    public double gold, exp;
    public float hunger = 80, mood = 80;
    public boolean boss;
    // 환생해도 남는 값
    public int souls, rebirths, bestStage = 1;
    // 자리를 비운 동안 쌓인 보상 (메뉴에서 보여주고 비운다)
    public int bankSec, pendKills, pendItems;
    public double pendGold, pendExp;

    // 실시간 전투용 (저장하지 않음)
    public transient double hp, monHp, monMax, time, atkAnim = -9, monAnim = -9, hitAnim = -9, hurtAnim = -9;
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
        public String text; public int color; public boolean onMonster, big; public double born;
    }

    // ---------- 수치 ----------

    public static double monHpAt(int st) { return 30 * Math.pow(1.19, st - 1); }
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
        spawn();
        events |= EV_STAGE;
        String pet = rebirths <= PET.length ? " 동료 " + PET[rebirths - 1] + " 합류!" : "";
        return "환생 완료! 영혼석 +" + gain + "." + pet;
    }

    public double hungerMult() { return hunger <= 0 ? 0.5 : hunger < 30 ? 0.8 : 1.0; }
    public double moodMult() { return mood >= 50 ? 1.2 : mood <= 0 ? 0.8 : 1.0; }

    /** 레벨이 오를수록 능력치가 3%씩 곱으로 붙는다. */
    double levelMult() { return Math.pow(1.03, level - 1); }

    public double atk() {
        return (10 + 3 * (level - 1) + 4 * atkUp) * levelMult() * (1 + itemBonus(wLv, wRar)) * (1 + 0.5 * itemBonus(cLv, cRar)) * hungerMult()
                * soulMult() * (1 + 0.03 * pets()) * (time < berserkUntil ? 1.8 : 1);
    }

    public double maxHp() {
        return (120 + 20 * (level - 1) + 30 * hpUp) * levelMult() * (1 + itemBonus(aLv, aRar)) * (1 + 0.5 * itemBonus(cLv, cRar)) * soulMult();
    }

    public double critChance() { return 0.05 + 0.01 * critUp; }

    public static final int SPD_MAX = 30;

    /** 한 번 휘두르는 데 걸리는 시간(초). 공격속도 훈련 한 번에 3%씩 빨라진다. */
    public double atkInterval() { return 0.8 / (1 + 0.03 * spdUp); }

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
        return zoneBoss() ? ZONE_BOSS[zone()] : ZONE_MON[zone()][(stage - 1) % 3];
    }

    // ---------- 실시간 전투 ----------

    private void spawn() {
        monMax = monHpAt(stage) * (boss ? 6 : 1);
        monHp = monMax;
        mT = 1.0;
    }

    public void update(double dt) {
        if (!ready) { ready = true; hp = maxHp(); spawn(); wT = 0.5; }
        time += dt;
        decay(dt);
        if (!dead && time >= nextIdle) say(hunger <= 0 ? Lines.STARVING : hunger < 30 ? Lines.HUNGRY : Lines.IDLE);
        if (dead) {
            reviveT -= dt;
            if (reviveT <= 0) { dead = false; hp = maxHp(); spawn(); wT = 0.6; }
            return;
        }
        if (spawnT > 0) {
            spawnT -= dt;
            if (spawnT <= 0) { spawn(); if (boss) say(Lines.BOSS_START); }
            return;
        }
        if (castSkills(dt)) return;
        wT -= dt;
        if (wT <= 0) {
            wT = atkInterval();
            boolean crit = rnd.nextDouble() < critChance();
            double dmg = atk() * (0.9 + 0.2 * rnd.nextDouble()) * (crit ? 2 : 1);
            monHp -= dmg;
            atkAnim = time; hitAnim = time + 0.12;
            pop(fmt(dmg) + (crit ? "!" : ""), crit ? 0xFFFFC21F : 0xFFFFFFFF, true, crit);
            if (monHp <= 0) { onKill(); return; }
        }
        mT -= dt;
        if (mT <= 0) {
            mT = 1.4;
            double dmg = monAtkAt(stage) * (boss ? 1.8 : 1) * (0.9 + 0.2 * rnd.nextDouble());
            hp -= dmg;
            monAnim = time; hurtAnim = time + 0.12;
            pop(fmt(dmg), 0xFFFF6B6B, false, false);
            if (hp <= 0) {
                hp = 0; dead = true; reviveT = 4;
                if (boss) { boss = false; kills = 0; }
                events |= EV_DOWN;
                pop("쓰러졌다…", 0xFFFF6B6B, false, true);
                say(Lines.DEFEATED);
            }
        }
    }

    public boolean hasSkill(int i) { return level >= SKILL_LV[i]; }

    /** 쿨타임이 끝난 기술을 하나 쓴다. 그 기술로 몬스터가 죽었으면 true. */
    private boolean castSkills(double dt) {
        boolean cast = false;
        for (int i = 0; i < SKILL.length; i++) {
            if (!hasSkill(i)) continue;
            skillT[i] -= dt;
            if (cast || skillT[i] > 0) continue;
            if (i == HEAL && hp > maxHp() * 0.6) continue;   // 치유는 체력이 깎였을 때만
            skillT[i] = SKILL_CD[i];
            cast = true;
            castSkill = i; castAt = time;
            if (i == HEAL) {
                double h = maxHp() * 0.35;
                hp = Math.min(maxHp(), hp + h);
                pop("+" + fmt(h), 0xFF7CF29C, false, true);
            } else if (i == BERSERK) {
                berserkUntil = time + 8;
                pop("광폭화!", 0xFFFF6B6B, false, true);
            } else {
                double dmg = atk() * SKILL_DMG[i] * (0.9 + 0.2 * rnd.nextDouble());
                monHp -= dmg;
                atkAnim = time; hitAnim = time + 0.12;
                if (i == BASH) mT += 2.5;   // 방패 치기는 몬스터를 잠깐 멈춘다
                pop(SKILL[i] + " " + fmt(dmg), 0xFFFFA23F, true, true);
                if (monHp <= 0) { onKill(); return true; }
            }
        }
        return false;
    }

    private void onKill() {
        totalKills++;
        double mm = moodMult();
        double g = goldAt(stage) * (boss ? 10 : 1) * mm * soulMult(), e = expAt(stage) * (boss ? 8 : 1) * mm;
        gold += g;
        pop("+" + fmt(g) + "G", 0xFFFFD34D, true, false);
        gainExp(e);
        if (rnd.nextDouble() < (boss ? 0.35 : 0.08)) drop(boss, true);
        hp = Math.min(maxHp(), hp + maxHp() * 0.15);
        if (boss) {
            boolean zoneCleared = zoneBoss();
            boss = false; kills = 0; stage++;
            bestStage = Math.max(bestStage, stage);
            hp = maxHp();
            events |= EV_STAGE;
            pop("STAGE " + stage, 0xFF7CF29C, false, true);
            say(zoneCleared ? Lines.BOSS_WIN : Lines.STAGE_UP);
        } else if (++kills >= KILLS_PER_STAGE) {
            boss = true;
        }
        monHp = 0;
        spawnT = 0.6;
    }

    private void gainExp(double e) {
        exp += e;
        boolean up = false;
        int before = level;
        while (exp >= expNeed()) { exp -= expNeed(); level++; up = true; }
        for (int i = 0; i < SKILL.length; i++) {
            if (ready && before < SKILL_LV[i] && level >= SKILL_LV[i]) pop("새 기술: " + SKILL[i] + "!", 0xFFFFA23F, false, true);
        }
        if (up) {
            events |= EV_LEVEL;
            if (ready) { hp = maxHp(); pop("LEVEL UP!", 0xFF7CE0FF, false, true); say(Lines.LEVEL_UP); }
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
            if (show) { pop(RARITY[rar] + " " + SLOT[slot] + "!", RARITY_COLOR[rar], false, true); say(Lines.NEW_ITEM); }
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

    private void pop(String t, int color, boolean onMonster, boolean big) {
        Pop p = new Pop();
        p.text = t; p.color = color; p.onMonster = onMonster; p.big = big; p.born = time;
        pops.add(p);
        if (pops.size() > 12) pops.remove(0);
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
        double avg = atk() * mult * (1 + critChance());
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
