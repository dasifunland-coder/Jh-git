package com.jh.reef;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;

import org.robolectric.RuntimeEnvironment;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;
import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.*;

/** 벽지 목록·선택·해금, 입구 화면 길 나누기, 벽지 고르기 화면 그림(build/render/shelf.png) */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34)
public class PapersTest {
    private Context c;

    @Before
    public void setUp() {
        c = RuntimeEnvironment.getApplication();
        App.prefs(c).edit().clear().commit();
    }

    @Test
    public void registry() {
        Set<String> ids = new HashSet<>();
        for (Paper p : Papers.ALL) assertTrue("id 중복: " + p.id, ids.add(p.id));
        assertEquals(ReefPaper.ID, Papers.ALL.get(0).id);
        assertTrue(Papers.selectable(c, Papers.byId(ReefPaper.ID)));
        // 준비 중 벽지는 고를 수 없다
        Paper soon = Papers.byId("next");
        assertTrue(soon.comingSoon());
        assertFalse(Papers.choose(c, soon));
        assertEquals(ReefPaper.ID, Papers.current(c).id);
    }

    /** 공통 재화 종이 조각: 진행 숫자로 벌고(줄면 기준만 새로), 하루 한도, 쓰기, 접힌 땅 펼치기 */
    @Test
    public void piecesAndUnfold() {
        assertEquals(0, Pieces.balance(c));
        // 사료 30번 = 1조각, 늘어난 만큼만
        Pieces.meter(c, "reef", "feed", 60, 1 / 30.0);
        assertEquals(2, Pieces.balance(c));
        Pieces.meter(c, "reef", "feed", 60, 1 / 30.0);
        assertEquals(2, Pieces.balance(c));
        // 값이 줄면(이사·환생) 빼앗지 않고 기준만 새로
        Pieces.meter(c, "reef", "feed", 10, 1 / 30.0);
        assertEquals(2, Pieces.balance(c));
        Pieces.meter(c, "reef", "feed", 40, 1 / 30.0);
        assertEquals(3, Pieces.balance(c));
        // 장소마다 하루 한도
        Pieces.earn(c, "reef", 1000);
        assertEquals(Pieces.DAILY_CAP, Pieces.balance(c));
        Pieces.earn(c, "garden", 5.5);
        assertEquals(Pieces.DAILY_CAP + 5, Pieces.balance(c));
        // 접힌 땅: 펼치기 전엔 열리지 않고, 조각을 내면 열린다
        Paper next = Papers.byId("next");
        assertFalse(Papers.open(c, next));
        assertEquals(120, next.unfoldCost());
        Pieces.devGrant(c, 100);
        assertTrue(Pieces.unfold(c, next.land(), next.unfoldCost()));
        assertTrue(Papers.open(c, next));
        assertEquals(Pieces.DAILY_CAP + 5 - 20, Pieces.balance(c));
        assertFalse("두 번 펼치지 않음", Pieces.unfold(c, next.land(), next.unfoldCost()));
        Paper far = Papers.byId("next2");
        assertFalse("모자라면 못 펼침", Pieces.unfold(c, far.land(), far.unfoldCost()));
        assertEquals(Pieces.DAILY_CAP + 5 - 20, Pieces.balance(c));
        // 펼친 땅도 게임이 오기 전엔 고를 수 없다
        assertFalse(Papers.choose(c, next));
        // 접힌 땅에 놓인 새 장소는 땅을 펼쳐야 고를 수 있다
        Paper gated = new Paper("gated", "새 장소", "시험", null, 0) {
            @Override String land() { return "next2"; }
            @Override int unfoldCost() { return 45; }
            @Override PaperScene scene(Context x, float dd, boolean pv) { return null; }
            @Override Class<? extends android.app.Activity> screen() { return SeaGameActivity.class; }
        };
        assertFalse(Papers.selectable(c, gated));
        App.prefs(c).edit().putBoolean("unf_next2", true).commit();
        assertTrue(Papers.selectable(c, gated));
    }

    /** 실제 게임 다리로 정산: 종이 바다에서 톡(사료)하면 조각이 오른다 */
    @Test
    public void settleFromGames() {
        Papers.settle(c);
        int before = Pieces.balance(c);
        PaperScene s = Papers.byId(ReefPaper.ID).scene(c, 1.5f, false);
        s.size(540, 1170);
        for (int i = 0; i < 70; i++) { s.tap(540 * 0.3f, 1170 * 0.45f); s.step(0.05, true, false); }
        s.save();
        Papers.settle(c);
        assertTrue("사료 주기로 조각: " + before + " → " + Pieces.balance(c), Pieces.balance(c) >= before + 2);
    }

    /** 풀단지 가게: 꾸미기 사기·붙이기, 장소 선물(종이 바다 알·물빛, 종이 정원 씨앗·꽃잎)은 효과가 들어가고 하루 한 번 */
    @Test
    public void pieceShop() throws Exception {
        PieceShop.Item tape = PieceShop.byId(c, "tape_sea");
        assertEquals(PieceShop.NO_PIECES, PieceShop.buy(c, tape));
        Pieces.earn(c, "reef", 30);
        Pieces.earn(c, "garden", 30);
        assertEquals(PieceShop.OK, PieceShop.buy(c, tape));
        assertEquals(54, Pieces.balance(c));
        assertArrayEquals(tape.look, PieceShop.tape(c));
        assertEquals(PieceShop.ALREADY, PieceShop.buy(c, tape));
        PieceShop.Item st = PieceShop.byId(c, "st_star");
        assertEquals(PieceShop.OK, PieceShop.buy(c, st));
        assertEquals(1, PieceShop.stickers(c).size());
        PieceShop.toggle(c, st);
        assertEquals(0, PieceShop.stickers(c).size());
        // 종이 바다 알: 새끼가 하나 늘고 조각이 빠진다, 하루 한 번
        java.lang.reflect.Method rm = Class.forName("com.jh.sea.Store").getDeclaredMethod("reef", Context.class);
        rm.setAccessible(true);
        com.jh.sea.Reef r = (com.jh.sea.Reef) rm.invoke(null, c);
        int young = r.youngCount(), bal = Pieces.balance(c);
        PieceShop.Item egg = PieceShop.byId(c, "reef_egg");
        assertEquals(PieceShop.OK, PieceShop.buy(c, egg));
        assertEquals(young + 1, r.youngCount());
        assertEquals(bal - egg.price, Pieces.balance(c));
        assertEquals(PieceShop.ALREADY, PieceShop.buy(c, egg));
        double glow = r.glow;
        assertEquals(PieceShop.OK, PieceShop.buy(c, PieceShop.byId(c, "reef_glow")));
        assertTrue(r.glow > glow);
        // 종이 정원 씨앗·꽃잎
        com.jh.garden.Garden g = com.jh.garden.Store.garden(c);
        double petals = g.petals;
        assertEquals(PieceShop.OK, PieceShop.buy(c, PieceShop.byId(c, "garden_petals")));
        assertTrue(g.petals > petals);
        Pieces.earn(c, "bricks", 20);
        assertEquals(PieceShop.OK, PieceShop.buy(c, PieceShop.byId(c, "garden_seed")));
        // 다른 프로젝트 게임은 아직 선물 없음
        for (PieceShop.Item i : PieceShop.gifts(c)) assertTrue(i.id, i.id.startsWith("reef_") || i.id.startsWith("garden_"));
    }

    /** 풀단지 가게 화면과 꾸민 지도(build/render/shop.png, shop_map.png) */
    @Test
    @Config(sdk = 34, qualifiers = "w360dp-h780dp-xxhdpi")
    public void pieceShopRender() throws Exception {
        Pieces.earn(c, "reef", 30);
        Pieces.earn(c, "garden", 30);
        Pieces.earn(c, "bricks", 20);
        for (String id : new String[]{"tape_night", "st_shell", "st_star", "st_cloud", "st_clover", "frame_old"}) PieceShop.buy(c, PieceShop.byId(c, id));
        PieceShop.buy(c, PieceShop.byId(c, "reef_egg"));
        PieceShopActivity a = Robolectric.buildActivity(PieceShopActivity.class).setup().visible().get();
        full(a, "build/render/shop.png");
        MainActivity m = Robolectric.buildActivity(MainActivity.class).setup().visible().get();
        full(m, "build/render/shop_map.png");
    }

    @Test
    public void chooseAndFallback() {
        assertFalse(Papers.chosenOnce(c));
        assertTrue(Papers.choose(c, Papers.byId(ReefPaper.ID)));
        assertTrue(Papers.chosenOnce(c));
        // 저장된 벽지가 사라졌거나 고를 수 없으면 종이 바다로
        App.prefs(c).edit().putString("paper", "없는벽지").commit();
        assertEquals(ReefPaper.ID, Papers.current(c).id);
    }

    @Test
    public void paidPaperNeedsUnlock() {
        Paper paid = new Paper("paid", "유료", "시험", "paper_paid", 0) {
            @Override PaperScene scene(Context x, float dd, boolean pv) { return null; }
            @Override Class<? extends android.app.Activity> screen() { return SeaGameActivity.class; }
        };
        assertFalse(Shop.owned(c, paid));
        assertFalse(Papers.selectable(c, paid));
        Shop.grant(c, "paper_paid");
        assertTrue(Papers.selectable(c, paid));
        assertFalse(Shop.billingReady());
        assertFalse(Shop.rewardedReady());
    }

    @Test
    public void reefSceneThroughPaperApi() {
        PaperScene s = Papers.current(c).scene(c, 1.5f, false);
        s.size(540, 1170);
        s.offset(0.3f);
        for (int i = 0; i < 20; i++) s.step(0.05, true, false);
        assertEquals(PaperScene.TAP_ACT, s.tap(540 * 0.3f, 1170 * 0.45f));
        Bitmap bm = Bitmap.createBitmap(540, 1170, Bitmap.Config.ARGB_8888);
        s.draw(new Canvas(bm));
        assertNotNull(Papers.current(c).status(c));
    }

    @Test
    public void bricksPaper() {
        Pieces.devUnfoldAll(c, true);   // v21~ 처음엔 바다 마을만 열림
        Paper p = Papers.byId(BricksPaper.ID);
        assertTrue(Papers.choose(c, p));
        assertEquals(BricksPaper.ID, Papers.current(c).id);
        PaperScene s = p.scene(c, 1.5f, false);
        s.size(540, 1170);
        s.show();
        for (int i = 0; i < 40; i++) s.step(0.05, true, false);
        s.tap(540 * 0.5f, 1170 * 0.75f);
        Bitmap bm = Bitmap.createBitmap(540, 1170, Bitmap.Config.ARGB_8888);
        s.draw(new Canvas(bm));
        s.hide();
        assertNotNull(p.status(c));
        // 미리보기 엔진도 만들어진다
        assertNotNull(p.scene(c, 1.5f, true));
        Robolectric.buildActivity(BricksActivity.class).setup().get();
    }

    /** 네 번째 벽지 종이 정원(꽃 언덕): 템플릿(reef/template)으로 만든 첫 벽지 */
    @Test
    public void gardenPaper() throws Exception {
        Pieces.devUnfoldAll(c, true);   // v21~ 처음엔 바다 마을만 열림
        Paper p = Papers.byId(GardenPaper.ID);
        assertEquals("꽃 언덕", p.place());
        assertEquals("떠돌이 전사 다음, 접힌 땅 앞", Papers.ALL.indexOf(Papers.byId("next")) - 1, Papers.ALL.indexOf(p));
        assertTrue(Papers.choose(c, p));
        assertEquals(GardenPaper.ID, Papers.current(c).id);
        PaperScene s = p.scene(c, 1.5f, false);
        s.size(540, 1170);
        s.show();
        for (int i = 0; i < 40; i++) s.step(0.05, true, false);
        assertEquals(PaperScene.TAP_ACT, s.tap(540 * 0.5f, 1170 * 0.5f));
        Bitmap bm = Bitmap.createBitmap(540, 1170, Bitmap.Config.ARGB_8888);
        s.draw(new Canvas(bm));
        s.hide();
        try (FileOutputStream f = new FileOutputStream(new File("build/render/garden_in_world.png"))) { bm.compress(Bitmap.CompressFormat.PNG, 100, f); }
        assertNotNull(p.status(c));
        assertNotNull(p.scene(c, 1.5f, true));
        Robolectric.buildActivity(GardenActivity.class).setup().get();
    }

    @Test
    public void idlewarriorPaper() throws Exception {
        Pieces.devUnfoldAll(c, true);   // v21~ 처음엔 바다 마을만 열림
        Paper p = Papers.byId(IdlewarriorPaper.ID);
        assertTrue(Papers.choose(c, p));
        assertEquals(IdlewarriorPaper.ID, Papers.current(c).id);
        PaperScene s = p.scene(c, 2.625f, false);
        s.size(1080, 2340);
        s.offset(0.25f);
        s.show();
        for (int i = 0; i < 60; i++) s.step(0.05, true, false);
        s.tap(1080 * 0.5f, 2340 * 0.57f);
        // 위쪽 상태 막대 톡은 메뉴(WallMenuActivity)를 바로 연다
        s.tap(1080 * 0.5f, 2340 * 0.035f);
        Bitmap bm = Bitmap.createBitmap(1080, 2340, Bitmap.Config.ARGB_8888);
        s.draw(new Canvas(bm));
        try (FileOutputStream f = new FileOutputStream("build/render/idlewarrior_scene.png")) { bm.compress(Bitmap.CompressFormat.PNG, 90, f); }
        s.hide();
        assertTrue(p.status(c), p.status(c).contains("STAGE"));
        // 저장은 게임 id 이름(idlewarrior)으로 따로
        assertTrue(c.getSharedPreferences("idlewarrior", Context.MODE_PRIVATE).getAll().size() > 0);
        assertNotNull(p.scene(c, 2.625f, true));
        // 지도 장소 그림
        Bitmap pl = Bitmap.createBitmap(300, 220, Bitmap.Config.ARGB_8888);
        Canvas pc = new Canvas(pl);
        pc.drawColor(0xFFF3E6CC);
        p.drawPlace(pc, new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG), new android.graphics.RectF(0, 0, 300, 220), 2.625f);
        try (FileOutputStream f = new FileOutputStream("build/render/idlewarrior_place.png")) { pl.compress(Bitmap.CompressFormat.PNG, 100, f); }
    }

    @Test
    @Config(sdk = 34, qualifiers = "w360dp-h780dp-xxhdpi")
    public void idlewarriorScreenRender() throws Exception {
        IdlewarriorActivity a = Robolectric.buildActivity(IdlewarriorActivity.class).setup().visible().get();
        full(a, "build/render/idlewarrior_screen.png");
        Robolectric.buildActivity(com.jh.idlewarrior.WallMenuActivity.class).setup().get();
    }

    @Test
    public void entryRoutes() {
        // 처음: 고르기 화면을 보여 준다
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        assertFalse(a.isFinishing());
        // 한 번 고른 뒤: 바로 종이 바다 게임 화면으로
        Papers.choose(c, Papers.byId(ReefPaper.ID));
        MainActivity b = Robolectric.buildActivity(MainActivity.class).setup().get();
        assertTrue(b.isFinishing());
        Intent next = Shadows.shadowOf(b).getNextStartedActivity();
        assertEquals(SeaGameActivity.class.getName(), next.getComponent().getClassName());
        // 게임 화면의 '종이 벽지 고르기'로 들어오면 고르기 화면
        MainActivity s = Robolectric.buildActivity(MainActivity.class, new Intent(c, MainActivity.class).putExtra(MainActivity.EXTRA_SHELF, true)).setup().get();
        assertFalse(s.isFinishing());
    }

    @Test
    @Config(sdk = 34, qualifiers = "w360dp-h780dp-xxhdpi")
    public void shelfRender() throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().visible().get();
        full(a, "build/render/shelf.png");
        // 아이콘도 그려 둔다(Paper World 접힌 지도)
        android.graphics.drawable.Drawable ic = a.getDrawable(R.mipmap.ic_launcher);
        Bitmap ib = Bitmap.createBitmap(432, 432, Bitmap.Config.ARGB_8888);
        ic.setBounds(0, 0, 432, 432);
        ic.draw(new Canvas(ib));
        try (FileOutputStream f = new FileOutputStream("build/render/icon.png")) { ib.compress(Bitmap.CompressFormat.PNG, 100, f); }
    }

    /** 지도: 조각이 넉넉할 때 접힌 땅 두 곳, 펼치는 중간, 펼친 뒤를 그려 둔다(build/render/unfold_*.png) */
    @Test
    @Config(sdk = 34, qualifiers = "w360dp-h780dp-xxhdpi")
    public void unfoldRender() throws Exception {
        Pieces.earn(c, "reef", 30);
        Pieces.devGrant(c, 92);
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().visible().get();
        full(a, "build/render/unfold_0_folded.png");
        Paper next = Papers.byId("next");
        assertTrue(Pieces.unfold(c, next.land(), next.unfoldCost()));
        WorldMap m = new WorldMap(a, Papers.ALL, ReefPaper.ID, x -> { });
        m.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        m.layout(0, 0, 1080, m.getMeasuredHeight());
        m.playUnfold(next);
        for (int k : new int[]{35, 70}) {
            org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(WorldMap.UNFOLD_MS * (k == 35 ? 35 : 35) / 100));
            Bitmap bm = Bitmap.createBitmap(1080, m.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
            m.draw(new Canvas(bm));
            try (FileOutputStream f = new FileOutputStream("build/render/unfold_1_mid" + k + ".png")) { bm.compress(Bitmap.CompressFormat.PNG, 100, f); }
        }
        MainActivity b = Robolectric.buildActivity(MainActivity.class, new Intent(c, MainActivity.class).putExtra(MainActivity.EXTRA_SHELF, true)).setup().visible().get();
        full(b, "build/render/unfold_2_open.png");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w360dp-h780dp-xxhdpi")
    public void reefScreenRender() throws Exception {
        SeaGameActivity a = Robolectric.buildActivity(SeaGameActivity.class).setup().visible().get();
        full(a, "build/render/reef_screen.png");
    }

    /** 화면 내용 전체(스크롤 아래까지)를 한 장으로 */
    static void full(android.app.Activity a, String path) throws Exception {
        android.view.ViewGroup content = a.findViewById(android.R.id.content);
        android.view.View sv = content.getChildAt(0);
        android.view.View child = sv instanceof android.view.ViewGroup && ((android.view.ViewGroup) sv).getChildCount() > 0 ? ((android.view.ViewGroup) sv).getChildAt(0) : sv;
        int w = 1080;
        child.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int h = Math.max(2340, child.getMeasuredHeight());
        child.layout(0, 0, w, child.getMeasuredHeight());
        Bitmap bm = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bm);
        if (sv.getBackground() != null) { sv.getBackground().setBounds(0, 0, w, h); sv.getBackground().draw(cv); }
        child.draw(cv);
        File out = new File(path);
        out.getParentFile().mkdirs();
        try (FileOutputStream f = new FileOutputStream(out)) { bm.compress(Bitmap.CompressFormat.PNG, 100, f); }
    }
}
