package com.jh.reef;

import android.content.Context;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import static org.junit.Assert.*;

/** 첫 출시 규칙(v21~): 처음엔 바다 마을만 열림, 나머지는 종이 조각으로. 예전부터 쓰던 사람은 들어가 본 곳이 열린 채로 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LandsTest {
    private Context c;

    @Before
    public void setUp() {
        c = RuntimeEnvironment.getApplication();
        for (String f : new String[]{"reef", "bricks", "idlewarrior", "game", "garden", Dev.PREFS})
            c.getSharedPreferences(f, Context.MODE_PRIVATE).edit().clear().commit();
    }

    @Test
    public void freshInstallOnlySeaOpen() {
        Papers.settle(c);
        for (Paper p : Papers.ALL) assertEquals(p.id, p.id.equals("reef"), Papers.selectable(c, p));
        // 접힌 장소는 정산하지 않아 저장도 생기지 않는다
        assertTrue(c.getSharedPreferences("idlewarrior", Context.MODE_PRIVATE).getAll().isEmpty());
        assertEquals("reef", Papers.current(c).id);
    }

    @Test
    public void unfoldWithPieces() {
        Paper bricks = Papers.byId("bricks");
        assertEquals(45, bricks.unfoldCost());
        assertFalse(Pieces.unfold(c, bricks.land(), bricks.unfoldCost()));
        Pieces.devGrant(c, 45);
        assertTrue(Pieces.unfold(c, bricks.land(), bricks.unfoldCost()));
        assertTrue(Papers.selectable(c, bricks));
        assertEquals(0, Pieces.balance(c));
    }

    @Test
    public void existingPlayersKeepVisitedPlaces() {
        c.getSharedPreferences("bricks", Context.MODE_PRIVATE).edit().putString("bricks", "x").commit();
        c.getSharedPreferences("game", Context.MODE_PRIVATE).edit().putInt("level", 3).commit();   // 떠돌이 전사 옛 저장
        App.prefs(c).edit().putString("paper", "garden").putBoolean("paperChosen", true).commit();
        assertTrue(Papers.selectable(c, Papers.byId("bricks")));
        assertTrue(Papers.selectable(c, Papers.byId("idlewarrior")));
        assertTrue(Papers.selectable(c, Papers.byId("garden")));       // 지금 홈 화면
        assertEquals("garden", Papers.current(c).id);
        assertFalse(Papers.open(c, Papers.byId("next")));
    }

    @Test
    public void earnedPiecesCountAsVisited() {
        App.prefs(c).edit().putLong("pc_m_garden_bloom", 4).commit();
        assertTrue(Papers.open(c, Papers.byId("garden")));
        assertFalse(Papers.open(c, Papers.byId("bricks")));
    }

    @Test
    public void migrationRunsOnceAndDevFoldWorks() {
        c.getSharedPreferences("bricks", Context.MODE_PRIVATE).edit().putString("bricks", "x").commit();
        assertTrue(Papers.open(c, Papers.byId("bricks")));
        Pieces.devUnfoldAll(c, false);
        assertFalse(Papers.open(c, Papers.byId("bricks")));   // 다시 열리지 않음(이전 적용은 한 번만)
        Pieces.devUnfoldAll(c, true);
        for (Paper p : Papers.ALL) assertTrue(p.id, Papers.open(c, p));
    }
}
