package com.jh.idlewarrior;

import org.junit.Test;

import java.util.Random;

import static org.junit.Assert.assertTrue;

/** 바탕화면 전장: 싸우면서 자주 자리를 옮기고, 출격이 멈춰 버리지 않는지 (서비스가 하는 '걸어가기'는 2초 뒤 도착으로 흉내 낸다). */
public class DeskTest {
    @Test
    public void roamsAndFights() {
        GameState s = new GameState();
        s.rnd = new Random(11);
        s.stage = 12; s.level = 24; s.topLevel = 24; s.atkUp = 20; s.hpUp = 30;
        s.fieldLive = true;
        float[] grid = new float[40];
        for (int i = 0; i < 20; i++) { grid[i * 2] = (i % 4 + 0.5f) / 4f; grid[i * 2 + 1] = 0.14f + (i / 4) * 0.155f; }
        s.fieldPts = grid;
        int travels = 0, duels = 0;
        long kills0 = s.totalKills;
        double walk = -1;
        boolean wasDuel = false;
        for (double t = 0; t < 180; t += 0.05) {
            s.update(0.05);
            if (s.travel && walk < 0) { walk = 2; travels++; }
            if (walk >= 0) { walk -= 0.05; if (walk < 0) s.endTravel(); }
            if (s.duel != null && !wasDuel) duels++;
            wasDuel = s.duel != null;
            if (s.duel != null) assertTrue("출격이 너무 오래 걸린다", s.time - s.duelAt < GameState.DUEL_LEAD + 1);
        }
        assertTrue("자리를 자주 옮겨야 한다: " + travels, travels >= 6);
        assertTrue("출격이 나와야 한다: " + duels, duels >= 2);
        assertTrue("계속 사냥해야 한다: " + (s.totalKills - kills0), s.totalKills - kills0 > 60);
    }
}
