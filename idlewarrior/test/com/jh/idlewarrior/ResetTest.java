package com.jh.idlewarrior;

import static org.junit.Assert.*;

import android.content.Context;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/** 처음부터 다시 하기: 실행 중인 배경화면·창이 들고 있는 상태까지 지워지는지, 설정은 남는지. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ResetTest {
    private static void progress(GameState s) {
        s.rnd = new Random(7);
        s.stage = 120; s.bestStage = 130; s.level = 240; s.topLevel = 240; s.gold = 1e9; s.atkUp = 50;
        s.souls = 40; s.soulsTotal = 90; s.rebirths = 3; s.relics = "3,2,1"; s.tree = "1,1";
        s.pixel = false; s.sound = true; s.roam = false;
        s.update(0.5);
    }

    private static Map<String, String> saved(GameState s) {
        final Map<String, String> m = new HashMap<>();
        s.save(new GameState.Sink() { @Override public void put(String k, String v) { m.put(k, v); } });
        return m;
    }

    @Test
    public void wipesInPlaceKeepsSettings() {
        GameState s = new GameState();
        progress(s);
        s.resetProgress();
        Map<String, String> got = saved(s), fresh = saved(new GameState());
        for (String k : fresh.keySet()) {
            if (java.util.Arrays.asList(GameState.KEEP_ON_RESET).contains(k)) continue;
            assertEquals(k, fresh.get(k), got.get(k));
        }
        assertFalse(s.pixel); assertTrue(s.sound); assertFalse(s.roam);
        assertFalse(s.ready);
        s.update(0.05);
        assertEquals(1, s.stage); assertEquals(1, s.level);
    }

    @Test
    public void runningHoldersSeeTheReset() {
        Context c = RuntimeEnvironment.getApplication();
        GameState held = Game.state(c);           // 배경화면 엔진·떠 있는 창이 쥐고 있는 것과 같다
        progress(held);
        Game.save(c);
        Game.prefs(c).edit().putInt("wallBand", 2).putFloat("px", 33f).commit();

        Game.reset(c);
        assertSame("초기화 뒤에도 같은 객체여야 실행 중인 화면이 새 게임을 본다", held, Game.state(c));
        assertEquals(1, held.stage); assertEquals(0, held.souls); assertEquals(0, held.soulsTotal); assertEquals("", held.relics);
        // 실행 중인 엔진이 다시 저장해도 옛 기록이 살아나지 않는다
        held.update(0.1);
        Game.save(c);
        assertEquals("1", Game.prefs(c).getString("stage", "?"));
        assertEquals("0", Game.prefs(c).getString("soulsTotal", "?"));
        assertEquals(2, Game.prefs(c).getInt("wallBand", 1));
        assertEquals(33f, Game.prefs(c).getFloat("px", -1), 0.01);
        assertEquals("false", Game.prefs(c).getString("pixel", "?"));
    }
}
