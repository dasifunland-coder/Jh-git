package com.jh.idlewarrior;

import org.junit.Test;

import java.io.File;
import java.io.FileWriter;
import java.util.Random;

import static org.junit.Assert.*;

/** 폭젠(몰이사냥): 화면 상한, 휩쓸기·콤보, 그리고 많이 잡아도 경제가 폭주하지 않는지. */
public class FrenzyTest {
    static GameState make(int stage, long seed) {
        GameState s = new GameState();
        s.rnd = new Random(seed);
        s.stage = stage; s.bestStage = stage; s.level = stage * 2; s.topLevel = s.level;
        s.atkUp = stage * 2; s.hpUp = stage * 3; s.job = 1;
        s.ally0 = 3; s.ally1 = 2;
        s.hunger = 100; s.mood = 100;
        return s;
    }

    static class Run { double gold, exp; int stages, deaths, maxMons, kills, sweeps, best; }

    static Run run(GameState s, double sec, boolean frenzy) { return run(s, sec, frenzy, false); }

    static Run run(GameState s, double sec, boolean frenzy, boolean pin) {
        s.frenzyForce = frenzy ? 1 : -1;
        Run r = new Run();
        double g0 = s.gold; int st0 = s.stage; long k0 = s.totalKills;
        double e = 0; int lv = s.level; double ex = s.exp;
        boolean wasDead = false;
        for (double t = 0; t < sec; t += 0.05) {
            s.update(0.05);
            if (s.travel) s.endTravel();
            if (s.dead && !wasDead) r.deaths++;
            wasDead = s.dead;
            r.maxMons = Math.max(r.maxMons, s.mons.size());
            s.hunger = 100; s.mood = 100;
            if (pin) { r.stages += s.stage - st0; s.stage = st0; s.kills = 0; s.boss = false; }
            // 경험치는 레벨이 오르며 사라지므로 오른 만큼 더해 센다
            while (s.level > lv) { e += s.expNeedAt(lv) - ex; ex = 0; lv++; }
        }
        e += s.exp - ex;
        r.gold = s.gold - g0; r.exp = e; r.stages += s.stage - st0; r.kills = (int) (s.totalKills - k0); r.sweeps = s.sweepN; r.best = s.mobBest;
        return r;
    }

    @Test
    public void capAndSweep() {
        GameState s = make(30, 3);
        s.spread = 1;
        Run r = run(s, 120, true);
        assertTrue("바탕화면은 40마리까지: " + r.maxMons, r.maxMons <= GameState.FRENZY_MAX);
        assertTrue("폭젠이면 화면이 가득 찬다: " + r.maxMons, r.maxMons >= 28);
        assertTrue("휩쓸기가 나온다", r.sweeps > 10);
        assertTrue("몰이 콤보 기록이 생긴다: " + r.best, r.best >= 15);
        assertTrue("구슬이 쏟아진다", s.frenzyKills > 100);

        GameState w = make(30, 3);
        w.spread = 0;
        Run rw = run(w, 60, true);
        assertTrue("작은 창은 24마리까지: " + rw.maxMons, rw.maxMons <= GameState.FRENZY_MAX_SMALL);

        GameState l = make(30, 3);
        l.spread = 1; l.liteSwarm = true;
        assertTrue(run(l, 60, true).maxMons <= GameState.FRENZY_MAX_SMALL);
    }

    @Test
    public void schedule() {
        long day = 1796947200000L;   // 어느 날 0시 (UTC)
        java.util.TimeZone tz = java.util.TimeZone.getDefault();
        long base = day - tz.getOffset(day);
        assertFalse(GameState.frenzyOpen(base + 9 * 60000L));
        assertTrue(GameState.frenzyOpen(base + 10 * 60000L));
        assertTrue(GameState.frenzyOpen(base + 44 * 60000L));
        assertFalse(GameState.frenzyOpen(base + 45 * 60000L));
        assertFalse("필드 보스(정각 15분)와 겹치지 않는다", GameState.frenzyOpen(base + 2 * 3600000L + 5 * 60000L));
        assertEquals(60000L, GameState.frenzyLeft(base + 9 * 60000L));
    }

    @Test
    public void economy() throws Exception {
        StringBuilder sb = new StringBuilder();
        double worst = 0, worstSt = 0;
        for (int st : new int[]{10, 30, 60}) {
            for (boolean spread : new boolean[]{true, false}) {
                GameState a = make(st, 11), b = make(st, 11);
                a.spread = b.spread = spread ? 1 : 0;
                Run n = run(a, 300, false, true), f = run(b, 300, true, true);
                double gr = f.gold / Math.max(1, n.gold), er = f.exp / Math.max(1, n.exp);
                sb.append(String.format("stage %d %s: 평소 %d마리 골드 %.3g 경험치 %.3g 스테이지 +%d 쓰러짐 %d | 폭젠 %d마리(최대 %d) 골드 ×%.2f 경험치 ×%.2f 스테이지 +%d 쓰러짐 %d 휩쓸기 %d 몰이최고 %d%n",
                        st, spread ? "바탕화면" : "창", n.kills, n.gold, n.exp, n.stages, n.deaths, f.kills, f.maxMons, gr, er, f.stages, f.deaths, f.sweeps, f.best));
                worst = Math.max(worst, Math.max(gr, er));
                assertTrue("폭젠에 더 자주 쓰러지면 안 된다", f.deaths <= n.deaths + 2);
            }
        }
        sb.append(String.format("가장 큰 배율 %.2f%n", worst));
        // 스테이지 진행: 폭젠 잔몹은 네 마리에 한 마리 몫
        GameState a = make(20, 5), b = make(20, 5);
        a.bestStage = b.bestStage = 20;
        Run n = run(a, 300, false), f = run(b, 300, true);
        sb.append(String.format("스테이지 진행 5분: 평소 +%d, 폭젠 +%d%n", n.stages, f.stages));
        worstSt = (f.stages + 1.0) / (n.stages + 1.0);
        new File("build").mkdirs();
        try (FileWriter w = new FileWriter("build/frenzy.txt")) { w.write(sb.toString()); }
        System.out.println(sb);
        assertTrue("폭젠이라고 스테이지가 훨씬 빨리 오르면 안 된다: " + worstSt, worstSt <= 1.8);
        assertTrue("폭젠 보상이 평소의 2.2배를 넘으면 경제가 무너진다: " + worst, worst <= 2.2);
    }
}
