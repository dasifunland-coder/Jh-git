package com.jh.idlewarrior;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.Arrays;
import java.util.Random;

/** 손맛: 강화·득템·보스 처치가 알맞은 소리 신호를 내고, 소리 파일이 다 있고, 진동 끄기가 남는지. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SfxTest {

    private GameState make() {
        GameState s = new GameState();
        s.rnd = new Random(3);
        s.stage = 30; s.level = 60; s.bestStage = 30; s.wRar = 2; s.wLv = 30;
        s.gold = 1e15;
        return s;
    }

    private static void unRisky(GameState s) throws Exception {
        java.lang.reflect.Field f = GameState.class.getDeclaredField("riskyNs");
        f.setAccessible(true);
        f.setLong(s, 0);
    }

    @Test
    public void everySoundFileExists() {
        Context c = RuntimeEnvironment.getApplication();
        for (String n : Sfx.NAMES)
            assertTrue(n, c.getResources().getIdentifier(n, "raw", c.getPackageName()) != 0);
    }

    @Test
    public void enhanceGivesResultSignal() throws Exception {
        GameState s = make();
        s.sfx = 0;
        s.enhance(0);
        assertTrue((s.sfx & GameState.SFX_ENH_OK) != 0);
        s.enhW = 7; s.sfx = 0;
        s.rnd = new Random(1) { @Override public double nextDouble() { return 0; } };
        s.enhance(0);
        assertTrue("+8 성공은 큰 소리", (s.sfx & GameState.SFX_ENH_BIG) != 0);
        // 실패: 주문서가 막으면 WARD, 없으면 그대로(FAIL) 또는 떨어짐(BREAK)
        s.rnd = new Random(1) { @Override public double nextDouble() { return 0.999; } };
        s.wards = 1; s.sfx = 0; unRisky(s);
        s.enhance(0);
        assertTrue((s.sfx & GameState.SFX_WARD) != 0);
        int fail = 0, brk = 0;
        for (int i = 0; i < 40; i++) {
            s.enhW = 9; s.wards = 0; s.sfx = 0; unRisky(s);
            s.enhance(0);
            if ((s.sfx & GameState.SFX_ENH_FAIL) != 0) fail++;
            if ((s.sfx & GameState.SFX_ENH_BREAK) != 0) brk++;
        }
        assertTrue(fail > 0 && brk > 0 && fail + brk == 40);
    }

    @Test
    public void dropAndBossSignals() {
        GameState s = make();
        s.update(0);
        s.sfx = 0; s.beam(100, GameState.RARE, "검", false);
        assertEquals(GameState.SFX_RARE, s.sfx & (GameState.SFX_RARE | GameState.SFX_EPIC | GameState.SFX_LEGEND));
        s.sfx = 0; s.beam(100, GameState.EPIC, "검", false);
        assertTrue((s.sfx & GameState.SFX_EPIC) != 0);
        s.sfx = 0; s.beam(100, GameState.LEGEND, "검", false);
        assertTrue((s.sfx & GameState.SFX_LEGEND) != 0);
    }

    @Test
    public void strongestBuzzWins() {
        assertSame(Sfx.V_LEGEND, Sfx.pattern(GameState.SFX_LEGEND | GameState.SFX_ENH_OK | GameState.SFX_BOSS_WIN));
        assertSame(Sfx.V_ENH_BREAK, Sfx.pattern(GameState.SFX_ENH_BREAK | GameState.SFX_RARE));
        assertSame(Sfx.V_BOSS, Sfx.pattern(GameState.SFX_BOSS_WIN | GameState.SFX_HIT));
        assertEquals(null, Sfx.pattern(GameState.SFX_HIT | GameState.SFX_KILL | GameState.SFX_COIN));
        // 진동은 짧게: 어느 것도 0.4초를 넘지 않는다
        for (long[] p : new long[][]{Sfx.V_ENH_OK, Sfx.V_ENH_BIG, Sfx.V_ENH_FAIL, Sfx.V_ENH_BREAK, Sfx.V_WARD, Sfx.V_RARE, Sfx.V_EPIC, Sfx.V_LEGEND, Sfx.V_BOSS})
            assertTrue(Arrays.stream(p).sum() <= 400);
    }

    @Test
    public void flushClearsAndRespectsSettings() {
        Context c = RuntimeEnvironment.getApplication();
        GameState s = make();
        s.sound = false; s.haptic = false;
        s.sfx = GameState.SFX_LEGEND;
        assertFalse(Sfx.flush(c, s, false));
        assertEquals(0, s.sfx);
        // 배경화면에서 톡 없이 생긴 타격 신호는 소리 없이 버린다
        s.sound = true; s.haptic = true;
        s.sfx = GameState.SFX_HIT;
        assertFalse(Sfx.flush(c, s, true));
        assertEquals(0, s.sfx);
    }

    @Test
    public void hapticSettingSurvivesReset() {
        GameState s = make();
        s.haptic = false;
        s.resetProgress();
        assertFalse(s.haptic);
        assertTrue(new GameState().haptic);
        assertTrue(Arrays.asList(GameState.KEEP_ON_RESET).contains("haptic"));
        assertNotNull(Sfx.pattern(GameState.SFX_ENH_OK));
    }
}
