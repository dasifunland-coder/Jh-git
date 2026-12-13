package com.jh.idlewarrior;

import org.junit.Test;

import java.util.Random;

import static org.junit.Assert.*;

/** 성장의 맛(v38): 보통 몹 곡선의 지역 톱니, 전투력, 한 방 연속 "압도!" */
public class PowerFeelTest {
    @Test
    public void sawtoothInsideZone() {
        // 새 지역 첫 스테이지 몹은 지역 끝 몹보다 질기다 (스테이지가 높아도)
        for (int z = 0; z < 30; z++) {
            int first = z * 5 + 1, last = z * 5 + 4;
            if (first < 6) continue;
            assertTrue("zone " + z, GameState.mobHpAt(first) > GameState.mobHpAt(last));
            // 다음 지역 첫 스테이지는 확 뛴다
            assertTrue(GameState.mobHpAt(last + 2) > GameState.mobHpAt(last) * 1.8);
        }
        // 보스는 예전 곡선 그대로 (환생·벽 균형 유지)
        assertEquals(200 * Math.pow(1.19, 49), GameState.monHpAt(50), 1e-3 * GameState.monHpAt(50));
    }

    @Test
    public void powerRisesWithLevelAndEnhance() {
        GameState s = new GameState();
        double p1 = s.power();
        s.level = 30;
        double p30 = s.power();
        assertTrue(p30 > p1 * 10);
        s.wRar = 1; s.wLv = 1;
        double pg = s.power();
        s.enhW = 5;
        assertTrue(s.power() > pg && pg > p30);
        // 잠깐 붙는 버프는 전투력에 들어가지 않는다
        double p = s.power();
        s.buffAtkUntil = s.time + 30; s.berserkUntil = s.time + 30;
        assertEquals(p, s.power(), 1e-9);
    }

    @Test
    public void powerPopOnLevelUp() {
        GameState s = new GameState();
        s.rnd = new Random(3);
        for (double t = 0; t < 2; t += 0.05) s.update(0.05);
        double before = s.powSeen;
        assertTrue(before > 0);
        s.level += 5;
        for (double t = 0; t < 2; t += 0.05) s.update(0.05);
        assertTrue(s.powSeen > before);
        boolean popped = false;
        for (GameState.Pop p : s.pops) if (p.text.startsWith("펴는 힘 ▲")) popped = true;
        assertTrue(popped);
        // 환생처럼 떨어지면 조용히 맞춘다
        s.level = 1;
        for (double t = 0; t < 1; t += 0.05) s.update(0.05);
        assertEquals(s.power(), s.powSeen, s.power() * 0.02);
    }

    @Test
    public void overwhelmWhenOneShotting() {
        // 낮은 스테이지에 높은 레벨: 몹을 한 방씩 쓸다 보면 "압도!"가 한 번 뜬다
        GameState s = new GameState();
        s.rnd = new Random(5);
        s.stage = 2; s.level = s.topLevel = 40; s.bestStage = 2;
        int seen = 0;
        for (double t = 0; t < 20; t += 0.05) {
            s.update(0.05);
            if (s.travel) s.endTravel();
            for (GameState.Pop p : s.pops) if (p.text.startsWith("한 번에 쫙") && p.born > s.time - 0.05) seen++;
        }
        assertTrue("압도 " + seen + " shots " + s.oneShots + " kills " + s.totalKills + " st " + s.stage, seen >= 1);
        // 큰 일격 숫자는 크게
        boolean big = false;
        for (GameState.Pop p : s.pops) if (p.scale > 1.2f) big = true;
        assertTrue(big || s.oneShots > 0);
    }

    @Test
    public void earlyGameIsNotOneShot() {
        // 처음 몹은 몇 대 때려야 한다 (예전엔 2분 만에 모든 몹이 한 방)
        GameState s = new GameState();
        double hits = GameState.mobHpAt(1) * s.swarmScale() / s.rawAtk();
        assertTrue(hits >= 4 && hits <= 10);
        s.level = 11; s.stage = 6;   // 2분쯤의 모습
        hits = GameState.mobHpAt(6) * s.swarmScale() / s.rawAtk();
        assertTrue("hits " + hits, hits >= 2);
    }
}
