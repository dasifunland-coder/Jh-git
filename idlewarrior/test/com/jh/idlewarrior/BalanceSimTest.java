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
        if (env.containsKey("KPS")) GameState.KILLS_PER_STAGE = Integer.parseInt(env.get("KPS"));
        GameState s = new GameState();
        s.rnd = new Random(5);
        StringBuilder sb = new StringBuilder();
        int lastBest = 0; long deaths = 0; boolean wasDead = false;
        double next = 0, bestAt = 0;
        int stuckFails = 0, failsAtBest = 0;
        boolean wasDash = false; double dashAt = 0; int recAt = 0;
        for (double t = 0; t < hours * 3600; t += 0.1) {
            s.update(0.1);
            if (s.travel) s.endTravel();
            if (s.dead && !wasDead) deaths++;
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
                for (int k = 0; k < 3; k++) if (s.itemRarity(k) >= 0 && s.enhCost(k) < s.gold * 0.3) s.enhance(k);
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
                if (lastBest % 5 == 1 || lastBest <= 6) sb.append(String.format("t=%6.1fmin best=%3d lv=%3d deaths=%d bossFails=%d rebirths=%d souls=%d%n",
                        t / 60, lastBest, s.level, deaths, s.bossFails, s.rebirths, s.souls));
            }
        }
        sb.append(String.format("END stage=%d best=%d lv=%d deaths=%d bossFails=%d rebirths=%d souls=%d%n", s.stage, s.bestStage, s.level, deaths, s.bossFails, s.rebirths, s.souls));
        java.nio.file.Files.write(java.nio.file.Paths.get(env.getOrDefault("SIM_OUT", "build/sim.txt")), sb.toString().getBytes("UTF-8"));
    }
}
