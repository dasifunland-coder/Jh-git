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
        Store.prefs(c).edit().clear().commit();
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

    @Test
    public void chooseAndFallback() {
        assertFalse(Papers.chosenOnce(c));
        assertTrue(Papers.choose(c, Papers.byId(ReefPaper.ID)));
        assertTrue(Papers.chosenOnce(c));
        // 저장된 벽지가 사라졌거나 고를 수 없으면 종이 바다로
        Store.prefs(c).edit().putString("paper", "없는벽지").commit();
        assertEquals(ReefPaper.ID, Papers.current(c).id);
    }

    @Test
    public void paidPaperNeedsUnlock() {
        Paper paid = new Paper("paid", "유료", "시험", "paper_paid", 0) {
            @Override PaperScene scene(Context x, float dd, boolean pv) { return null; }
            @Override Class<? extends android.app.Activity> screen() { return ReefActivity.class; }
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
        Reef r = Store.reef(c);
        double g = r.glow;
        assertEquals(PaperScene.TAP_ACT, s.tap(540 * 0.3f, 1170 * 0.45f));
        assertTrue(r.glow > g);
        Bitmap bm = Bitmap.createBitmap(540, 1170, Bitmap.Config.ARGB_8888);
        s.draw(new Canvas(bm));
        assertNotNull(Papers.current(c).status(c));
    }

    @Test
    public void bricksPaper() {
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
        assertEquals(ReefActivity.class.getName(), next.getComponent().getClassName());
        // 게임 화면의 '종이 벽지 고르기'로 들어오면 고르기 화면
        MainActivity s = Robolectric.buildActivity(MainActivity.class, new Intent(c, MainActivity.class).putExtra(MainActivity.EXTRA_SHELF, true)).setup().get();
        assertFalse(s.isFinishing());
    }

    @Test
    public void shelfRender() throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().visible().get();
        View v = a.getWindow().getDecorView();
        int w = 1080, h = 2340;
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        v.layout(0, 0, w, h);
        Bitmap bm = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(bm));
        File out = new File("build/render/shelf.png");
        out.getParentFile().mkdirs();
        try (FileOutputStream f = new FileOutputStream(out)) { bm.compress(Bitmap.CompressFormat.PNG, 100, f); }
    }
}
