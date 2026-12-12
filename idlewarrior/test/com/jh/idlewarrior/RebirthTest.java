package com.jh.idlewarrior;

import static org.junit.Assert.*;

import org.junit.Test;

import java.util.Random;

/** 배고픔 벌칙 없음, 환생 질주·신기록 보상·미리보기 */
public class RebirthTest {
    @Test
    public void hungerNeverPenalizes() {
        GameState s = new GameState();
        s.hunger = 100;
        double full = s.atk();
        s.hunger = 0; s.mood = 0;
        double empty = s.atk();
        assertTrue("배고파도 공격력이 기본 아래로 떨어지지 않는다", empty >= full / 1.2 - 1e-9);
        assertEquals(1.0, s.hungerMult(), 1e-9);
        assertEquals(1.0, s.moodMult(), 1e-9);
        assertNull(s.need());
        // 오래 비워 둬도 배고픔 알림이 생기지 않는다
        s.lastSeen = 1000; s.hunger = 10;
        s.catchUp(1000 + 12 * 3600_000L);
        assertEquals(0, s.events & GameState.EV_HUNGRY);
    }

    @Test
    public void dashAndRecord() {
        GameState s = new GameState();
        s.rnd = new Random(3);
        s.stage = 100; s.bestStage = 100; s.level = 99; s.topLevel = 99;
        s.update(0.05);
        String p = s.rebirthPreview();
        assertTrue(p, p.contains("영혼석 " + s.rebirthGain() + "개") && p.contains("공격력 +") && p.contains("70"));
        assertTrue(s.rebirthAtkGain() > 0.5);
        s.rebirth();
        assertTrue(s.dashOn());
        assertEquals(70, s.dashTo);
        double t = 0;
        while (s.stage < 70 && t < 600) { s.update(0.05); if (s.travel) s.endTravel(); t += 0.05; }
        assertTrue("질주로 몇 분 안에 70까지: " + t, s.stage >= 70 && t < 300);
        s.update(0.05);
        assertFalse(s.dashOn());
        assertTrue("레벨도 따라잡는다: " + s.level, s.level >= 79);
        // 지난 최고 기록을 넘으면 영혼석 보너스
        int before = s.soulsTotal;
        s.stage = 101;
        s.record();
        assertTrue(s.recordHit);
        assertEquals(101, s.bestStage);
        assertTrue("신기록 영혼석", s.soulsTotal >= before + 3);
        int mid = s.soulsTotal;
        s.stage = 102; s.record();
        assertTrue(s.soulsTotal > mid);
    }
}
