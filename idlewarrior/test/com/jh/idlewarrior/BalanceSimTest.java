package com.jh.idlewarrior;

import org.junit.Assume;
import org.junit.Test;

import java.util.Random;

/**
 * 밸런스 확인용 긴 시뮬레이션 (평소 테스트에서는 건너뛴다: SIM=1 환경 변수로 켠다).
 * 30초마다 들어와 가장 싼 훈련을 사고, 장비를 강화하고, 레벨 20에 전직하고, 20분 넘게 막히면 환생하는 사람을 흉내 낸다.
 */
public class BalanceSimTest {
    @Test
    public void sim() throws Exception {
        Assume.assumeTrue(System.getenv("SIM") != null);
        double hours = Double.parseDouble(System.getenv().getOrDefault("SIM_HOURS", "6"));
        java.util.Map<String, String> env = System.getenv();
        GameState.HP_G = Double.parseDouble(env.getOrDefault("HP_G", "" + GameState.HP_G));
        GameState.ATK_G = Double.parseDouble(env.getOrDefault("ATK_G", "" + GameState.ATK_G));
        GameState.HP_B = Double.parseDouble(env.getOrDefault("HP_B", "" + GameState.HP_B));
        GameState.ATK_B = Double.parseDouble(env.getOrDefault("ATK_B", "" + GameState.ATK_B));
        if (env.containsKey("UPB")) { GameState.UP_BASE[0] = GameState.UP_BASE[1] = Double.parseDouble(env.get("UPB")); }
        if (env.containsKey("UPG")) { GameState.UP_GROW[0] = GameState.UP_GROW[1] = Double.parseDouble(env.get("UPG")); }
        GameState.SOUL_PCT = Double.parseDouble(env.getOrDefault("SOUL_PCT", "" + GameState.SOUL_PCT));
        GameState.DASH_LV = Double.parseDouble(env.getOrDefault("DASH_LV", "" + GameState.DASH_LV));
        GameState.DASH_FRAC = Double.parseDouble(env.getOrDefault("DASH_FRAC", "" + GameState.DASH_FRAC));
        GameState.DASH_ATK = Double.parseDouble(env.getOrDefault("DASH_ATK", "" + GameState.DASH_ATK));
        GameState.DASH_TAKEN = Double.parseDouble(env.getOrDefault("DASH_TAKEN", "" + GameState.DASH_TAKEN));
        GameState.DASH_LOOT = Double.parseDouble(env.getOrDefault("DASH_LOOT", "" + GameState.DASH_LOOT));
        GameState.REB_G = Double.parseDouble(env.getOrDefault("REB_G", "" + GameState.REB_G));
        GameState.CARD_G = Double.parseDouble(env.getOrDefault("CARD_G", "" + GameState.CARD_G));
        GameState.WALL_STEP = Double.parseDouble(env.getOrDefault("WALL_STEP", "" + GameState.WALL_STEP));
        GameState.WALL_MAX = Double.parseDouble(env.getOrDefault("WALL_MAX", "" + GameState.WALL_MAX));
        if (env.containsKey("KPS")) GameState.KILLS_PER_STAGE = Integer.parseInt(env.get("KPS"));
        boolean lin = !"0".equals(env.get("LIN"));   // 리니지식 요소(변신·인형·사냥터·필드 보스·공성·각인)도 쓰는 사람
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("UTC"));
        long clock0 = 1796688000000L + 30 * 60000L;   // 2026-12-07(월) 00:30 UTC
        GameState.clockMs = clock0;
        java.lang.reflect.Field riskyNs = GameState.class.getDeclaredField("riskyNs");   // 위험 강화 연타 막기(실제 시간 0.35초)는 시뮬에선 끈다
        riskyNs.setAccessible(true);
        GameState s = new GameState();
        s.rnd = new Random(Long.parseLong(env.getOrDefault("SEED", "5")));
        double lastDeath = -1e9, siegeAt = -1e9;
        int[] mark = {50, 75, 100, 110, 120, 125, 130, 135, 140, 145, 150, 160, 170, 180, 200};
        double[] markT = new double[mark.length];
        StringBuilder sb = new StringBuilder();
        int lastBest = 0; long deaths = 0; boolean wasDead = false;
        double next = 0, bestAt = 0;
        int stuckFails = 0, failsAtBest = 0;
        boolean wasDash = false; double dashAt = 0; int recAt = 0;
        for (double t = 0; t < hours * 3600; t += 0.1) {
            GameState.clockMs = clock0 + (long) (t * 1000);
            s.update(0.1);
            if (s.travel) s.endTravel();
            if (s.dead && !wasDead) { deaths++; lastDeath = t; }
            wasDead = s.dead;
            if (s.dashOn() && !wasDash) dashAt = t;
            if (!s.dashOn() && wasDash) sb.append(String.format("    질주 끝 %.1f분 걸림 stage=%d lv=%d deaths=%d%n", (t - dashAt) / 60, s.stage, s.level, deaths));
            wasDash = s.dashOn();
            if (s.recordHit && recAt != s.rebirths) { recAt = s.rebirths; sb.append(String.format("    신기록 돌파 t=%.0fmin stage=%d (환생 뒤 %.0f분)%n", t / 60, s.stage, (t - dashAt) / 60)); }
            if (t >= next) {
                next = t + 30;
                s.hunger = 100; s.mood = 100;
                if (s.canJob() && s.job < 0) s.setJob(1);
                for (int n = 0; n < 60; n++) {
                    int best = -1; double bc = 1e300;
                    for (int k : new int[]{0, 1, 3, 2, 4}) if (!s.upMaxed(k) && s.upCost(k) < bc) { bc = s.upCost(k); best = k; }
                    if (best < 0 || s.gold < bc) break;
                    s.upgrade(best);
                }
                for (int k = 0; k < 3; k++) if (s.itemRarity(k) >= 0 && s.enhCost(k) < s.gold * 0.3
                        && (!s.enhRisky(k) || !"0".equals(env.get("RISKY")) && (!lin || s.wards > 0 || s.enhCost(k) < s.gold * 0.05))) { riskyNs.setLong(s, 0); s.enhance(k); }
                if (lin) linPlay(s, t, t - lastDeath > 300);
                if (lin && !"0".equals(env.get("SIEGE")) && s.siegeOpen() && s.siegeMon == null && s.fboss == null && !s.boss && t - siegeAt > 600) { s.startSiege(); siegeAt = t; }
                // 영혼석: 유물을 먼저 찾고, 남으면 가장 싼 유물을 올린다
                for (int n = 0; n < 200; n++) {
                    if (s.relicsFound() < GameState.RELIC.length && s.souls >= s.relicFindCost()) { s.relicFind(); continue; }
                    int best = -1; int bc = Integer.MAX_VALUE;
                    for (int k = 0; k < GameState.RELIC.length; k++) if (s.relic(k) > 0 && !s.relicMaxed(k) && s.relicUpCost(k) < bc) { bc = s.relicUpCost(k); best = k; }
                    if (best < 0 || s.souls < bc) break;
                    s.relicUp(best);
                }
                // 수련: 검술 → 수호 → 기술 → 모험 차례로
                int[] order = {0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11};
                for (int k : order) while (s.treeLeft() > 0 && s.nodeOpen(k) && s.node(k) < 3) s.treeUp(k);
                for (int k : order) while (s.treeLeft() > 0 && s.nodeOpen(k) && s.node(k) < GameState.NODE_MAX) s.treeUp(k);
                if (s.stage >= GameState.REBIRTH_STAGE && t - bestAt > 20 * 60) {
                    sb.append(String.format("  환생 t=%.0fmin stage=%d +%d영혼석 유물%d개 수련%d%n", t / 60, s.stage, s.rebirthGain(), s.relicsFound(), s.treeSpent()));
                    s.rebirth();
                    bestAt = t;
                }
            }
            if (s.bestStage > lastBest) {
                lastBest = s.bestStage; bestAt = t;
                for (int i = 0; i < mark.length; i++) if (markT[i] == 0 && lastBest >= mark[i]) markT[i] = t;
                if (lastBest % 5 == 1 || lastBest <= 6) sb.append(String.format("t=%6.1fmin best=%3d lv=%3d deaths=%d bossFails=%d rebirths=%d souls=%d%n",
                        t / 60, lastBest, s.level, deaths, s.bossFails, s.rebirths, s.souls));
            }
        }
        sb.append(String.format("END stage=%d best=%d lv=%d deaths=%d bossFails=%d rebirths=%d souls=%d%n", s.stage, s.bestStage, s.level, deaths, s.bossFails, s.rebirths, s.souls));
        sb.append("도달 시간(분):");
        for (int i = 0; i < mark.length; i++) if (markT[i] > 0) sb.append(String.format(" %d=%.0f", mark[i], markT[i] / 60));
        sb.append(String.format("%n뽑기 %d/%d 강화 %d/%d/%d 주문서 %d 변신 %s 인형 %s 사냥터 %d 혈맹 %d 공성승 %d 필드보스 %d 각인 %d/%d/%d 등급 %d/%d/%d 공격 %s%n",
                s.polyDraws, s.dollDraws, s.enh(0), s.enh(1), s.enh(2), s.wards, s.polyN, s.dollN, s.hunt, s.clanLv, s.siegeWins, s.fbWins, s.insW, s.insA, s.insC,
                s.itemRarity(0), s.itemRarity(1), s.itemRarity(2), GameState.fmt(s.atk())));
        sb.append(String.format("배수: 리니지 공격 ×%.2f 체력 ×%.2f 공속 ×%.2f 혈맹 ×%.2f 장비(무기) ×%.2f 영혼 ×%.1f%n", s.linAtk(), s.linHp(), s.linSpd(), s.clanBuff(), 1 + s.gear(0), s.soulMult()));
        java.nio.file.Files.write(java.nio.file.Paths.get(env.getOrDefault("SIM_OUT", "build/sim.txt")), sb.toString().getBytes("UTF-8"));
    }

    /** 변신·인형 뽑기(골드의 20% 안), 가장 센 변신·인형 고르기, 사냥터는 5분 안 쓰러졌으면 한 단계 위로, 무기 각인은 공격력 나올 때까지(골드의 5% 안) */
    static void linPlay(GameState s, double t, boolean safe) {
        java.util.Map<String, String> env = System.getenv();
        boolean cards = !"0".equals(env.get("CARDS"));
        int huntMax = Integer.parseInt(env.getOrDefault("HUNTMAX", "3"));
        if (cards) for (int n = 0; n < 5 && s.polyCost() < s.gold * 0.2; n++) s.drawPoly();
        if (cards) for (int n = 0; n < 5 && s.dollCost() < s.gold * 0.2; n++) s.drawDoll();
        int bp = -1; double bv = 0;
        for (int i = 0; i < Lin.POLY.length; i++) if (s.polyCount(i) > 0) {
            double v = (Lin.POLY_FX[i][0] + 0.5 * Lin.POLY_FX[i][2] + 0.3 * Lin.POLY_FX[i][1]) * Lin.lvMult(s.polyCount(i));
            if (v > bv) { bv = v; bp = i; }
        }
        if (bp >= 0) s.poly = bp;
        int[] pref = {6, 1, 5, 7, 2, 3, 0, 4};
        for (int i : pref) if (s.dollCount(i) > 0) { s.doll = i; break; }
        int h = s.hunt;
        if (safe && h + 1 <= huntMax && s.huntOpen(h + 1)) s.setHunt(h + 1);
        if (s.itemRarity(0) >= GameState.RARE && s.ins(0) / 100 - 1 != 0 && s.insCost(0) < s.gold * 0.05) s.reroll(0);
    }
}
