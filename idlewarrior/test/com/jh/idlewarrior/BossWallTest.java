package com.jh.idlewarrior;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.HashMap;
import java.util.Random;

/** 밸런스 손질(12/12): 벽 허물기, 끝없이 오르는 뽑기 값, 환생 영혼석 곡선. */
public class BossWallTest {
    @Test
    public void wallEaseGrowsAtRecordStageOnly() {
        GameState s = new GameState();
        s.rnd = new Random(1);
        s.stage = 45; s.bestStage = 45;
        assertEquals(1, s.wallEase(), 1e-9);
        for (int i = 0; i < 3; i++) s.wallFail();
        assertEquals(1 - 3 * GameState.WALL_STEP, s.wallEase(), 1e-9);
        for (int i = 0; i < 50; i++) s.wallFail();
        assertEquals(1 - GameState.WALL_MAX, s.wallEase(), 1e-9);
        // 아래 스테이지에서 지면 세지 않고, 다른 스테이지에선 효과가 없다
        s.stage = 40;
        s.wallFail();
        assertEquals(1, s.wallEase(), 1e-9);
        assertEquals(45, s.wallStage);
        // 환생해도 기억한다 (저장 필드)
        s.stage = 45;
        HashMap<String, Object> m = new HashMap<>();
        s.save(m::put);
        GameState t = new GameState();
        t.load(m);
        t.stage = 45;
        assertEquals(1 - GameState.WALL_MAX, t.wallEase(), 1e-9);
        // 새 벽에서는 처음부터
        s.stage = 50; s.bestStage = 50;
        s.wallFail();
        assertEquals(50, s.wallStage);
        assertEquals(1, s.wallFails);
    }

    @Test
    public void cardCostKeepsRising() {
        GameState s = new GameState();
        s.bestStage = 100;
        double c0 = s.polyCost();
        s.polyDraws = 100;
        assertTrue(s.polyCost() > c0 * 300);   // 상한(×10) 없이 계속 오른다
    }

    @Test
    public void rebirthGainCurve() {
        GameState s = new GameState();
        s.stage = 100;
        assertEquals(77, s.rebirthGain());
    }
}
