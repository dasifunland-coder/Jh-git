package com.jh.reef;

import android.content.Context;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import static org.junit.Assert.*;

/** 개발자 모드(Dev): 디버그 빌드에서만 열림, 비밀 톡, 조각·땅·가게 도구, 리셋, 게임별 시간 빨리 감기. 화면 그림 build/render/dev*.png */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34)
public class DevTest {
    private Context c;

    @Before
    public void setUp() {
        c = RuntimeEnvironment.getApplication();
        App.prefs(c).edit().clear().commit();
        Dev.prefs(c).edit().clear().commit();
        Dev.forceAllowed(true);
    }

    @After
    public void tearDown() { Dev.forceAllowed(null); }

    @Test
    public void releaseBuildNeverOpens() {
        Dev.forceAllowed(false);
        for (int i = 0; i < 10; i++) assertFalse(Dev.secretTap(c, 1000 + i * 100));
        Dev.setOn(c, true);
        assertFalse(Dev.on(c));
        assertFalse(Dev.noCap(c));
    }

    @Test
    public void sevenTapsWithinThreeSeconds() {
        for (int i = 0; i < 6; i++) assertFalse(Dev.secretTap(c, 10_000 + i * 900L));   // 느리면 안 열림
        assertFalse(Dev.secretTap(c, 10_000 + 6 * 900L));
        assertFalse(Dev.on(c));
        boolean opened = false;
        for (int i = 0; i < 7; i++) opened = Dev.secretTap(c, 50_000 + i * 200L);
        assertTrue(opened);
        assertTrue(Dev.on(c));
    }

    @Test
    public void piecesTools() {
        Pieces.devGrant(c, 100);
        assertEquals(100, Pieces.balance(c));
        Pieces.devZero(c);
        assertEquals(0, Pieces.balance(c));
        // 하루 상한
        assertEquals(30, Pieces.earn(c, "reef", 50), 1e-6);
        assertEquals(0, Pieces.earn(c, "reef", 5), 1e-6);
        Pieces.devNewDay(c);
        assertEquals(5, Pieces.earn(c, "reef", 5), 1e-6);
        Dev.setOn(c, true);
        Dev.setNoCap(c, true);
        assertEquals(500, Pieces.earn(c, "reef", 500), 1e-6);
    }

    @Test
    public void landAndShopTools() {
        Paper next = Papers.byId("next");
        assertFalse(Papers.open(c, next));
        Pieces.devUnfoldAll(c, true);
        assertTrue(Papers.open(c, next));
        assertTrue(Papers.open(c, Papers.byId("next2")));
        Pieces.devUnfoldAll(c, false);
        assertFalse(Papers.open(c, next));

        PieceShop.devOwnAll(c);
        for (PieceShop.Item i : PieceShop.DECOR) assertTrue(PieceShop.owned(c, i));
        assertEquals(4, PieceShop.stickers(c).size());
        Pieces.devGrant(c, 50);
        PieceShop.Item glow = PieceShop.byId(c, "reef_glow");
        assertEquals(PieceShop.OK, PieceShop.buy(c, glow));
        assertEquals(PieceShop.ALREADY, PieceShop.buy(c, glow));
        PieceShop.devGiftsAgain(c);
        assertEquals(PieceShop.OK, PieceShop.buy(c, glow));
        PieceShop.devReset(c);
        assertFalse(PieceShop.owned(c, PieceShop.byId(c, "st_star")));
    }

    @Test
    public void resetCommonKeepsGames() {
        App.prefs(c).edit().putString("reef", "keep").putBoolean("unf_next", true).putInt("pc_spent", 3).putString("paper", "bricks").putBoolean("paperChosen", true).commit();
        c.getSharedPreferences("garden", Context.MODE_PRIVATE).edit().putString("garden", "keep").commit();
        Dev.resetCommon(c);
        assertEquals("keep", App.prefs(c).getString("reef", null));
        assertFalse(App.prefs(c).contains("unf_next"));
        assertFalse(App.prefs(c).contains("paperChosen"));
        assertEquals("keep", c.getSharedPreferences("garden", Context.MODE_PRIVATE).getString("garden", null));
    }

    @Test
    public void resetPlaceOnlyThatGame() {
        App.prefs(c).edit().putString("reef", "x").putBoolean("sfx", false).putLong("pc_m_reef_feed", 99).putFloat("pc_e_reef", 7).putBoolean("unf_next", true).commit();
        c.getSharedPreferences("garden", Context.MODE_PRIVATE).edit().putString("garden", "keep").commit();
        Dev.resetPlace(c, Papers.byId("reef"));
        assertFalse(App.prefs(c).contains("reef"));
        assertFalse(App.prefs(c).contains("sfx"));
        assertFalse(App.prefs(c).contains("pc_m_reef_feed"));
        assertTrue(App.prefs(c).contains("pc_e_reef"));      // 번 조각은 그대로
        assertTrue(App.prefs(c).getBoolean("unf_next", false));
        assertEquals("keep", c.getSharedPreferences("garden", Context.MODE_PRIVATE).getString("garden", null));

        c.getSharedPreferences("idlewarrior", Context.MODE_PRIVATE).edit().putString("a", "1").commit();
        Dev.resetPlace(c, Papers.byId("idlewarrior"));
        assertTrue(c.getSharedPreferences("idlewarrior", Context.MODE_PRIVATE).getAll().isEmpty());
    }

    @Test
    public void resetAllKeepsDevSettings() {
        Dev.setOn(c, true);
        App.prefs(c).edit().putString("reef", "x").commit();
        c.getSharedPreferences("bricks", Context.MODE_PRIVATE).edit().putString("bricks", "x").commit();
        Dev.resetAll(c);
        assertTrue(App.prefs(c).getAll().isEmpty());
        assertTrue(c.getSharedPreferences("bricks", Context.MODE_PRIVATE).getAll().isEmpty());
        assertTrue(Dev.on(c));
    }

    @Test
    public void everyPlaceAnswersDevCommands() {
        for (Paper p : Papers.ALL) {
            if (p.comingSoon()) continue;
            assertNotNull(p.id + " skip", p.dev(c, Dev.CMD_SKIP, 3600_000L));
            assertNotNull(p.id + " rich", p.dev(c, Dev.CMD_RICH, 0));
            assertNull(p.id + " unknown", p.dev(c, "nope", 0));
        }
    }

    @Test
    @Config(sdk = 34, qualifiers = "w360dp-h780dp-xxhdpi")
    public void devScreenRender() throws Exception {
        Dev.setOn(c, true);
        Pieces.earn(c, "reef", 12);
        MainActivity m = Robolectric.buildActivity(MainActivity.class, new android.content.Intent().putExtra(MainActivity.EXTRA_SHELF, true)).setup().visible().get();
        PapersTest.full(m, "build/render/dev_map.png");
        DevActivity a = Robolectric.buildActivity(DevActivity.class).setup().visible().get();
        PapersTest.full(a, "build/render/dev.png");
    }

    @Test
    public void devScreenClosesWhenOff() {
        DevActivity a = Robolectric.buildActivity(DevActivity.class).setup().get();
        assertTrue(a.isFinishing());
    }
}
