package com.jh.ferry;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import com.jh.paperkit.PaperKit;

import java.io.File;
import java.io.FileOutputStream;

import static org.junit.Assert.*;

/**
 * 배경화면 장면을 진짜로 그려(Robolectric NATIVE) build/render/ferry.png 에 낮·톡·노을·밤 나란히 저장(홈 화면 아이콘 자리 흰 네모 포함).
 * 썸네일 res/drawable-nodpi/ferry_thumb.png(세로 270×585, 연결 규칙 7번)도 여기서 만든다. 앱 화면은 build/render/app.png.
 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34)
public class FerryRenderTest {
    static final int W = 540, H = 1170;

    /** 렌더용 나루: 성질을 넉넉히 열고 강·판·돌아오는 배를 채운다 */
    static Ferry busy() {
        Ferry g = new Ferry();
        g.slotLv = 2;
        g.bridge = g.flagpole = g.lighthouse = true;
        g.boxLv = 3;
        g.noteBits = (1 << 12) - 1;
        g.marks = 128;
        g.board.clear();
        double[] folds = {1, 0.72, 0.4, 0.15};
        for (double f : folds) { Ferry.Boat b = new Ferry.Boat(g.newGene()); b.fold = f; g.board.add(b); }
        int[][] boats = {{0, 4, 2, 2, 0, 1}, {3, 1, 1, 0, 1, 1}, {1, 2, 0, 3, 2, 2}, {2, 3, 3, 4, 5, 1}, {0, 0, 0, 1, 3, 0}};
        double[] xs = {0.24, 0.78, 0.55, 0.36, 0.92};
        int[] lanes = {1, 2, 0, 2, 0};
        for (int i = 0; i < boats.length; i++) {
            int[] q = boats[i];
            Ferry.Boat b = new Ferry.Boat(Ferry.Gene.of(q[0], q[1], q[2], q[3], q[4], q[5]));
            b.x = xs[i];
            b.lane = lanes[i];
            g.river.add(b);
        }
        Ferry.Boat r = new Ferry.Boat(Ferry.Gene.of(1, 4, 1, 5, 11, 1));
        r.x = 0.08;
        g.back.add(r);
        return g;
    }

    static FerryScene scene(Ferry g, float hour, double sec) {
        Font.get(org.robolectric.RuntimeEnvironment.getApplication());
        FerryScene s = new FerryScene(g, 1.5f);
        s.hourOverride = hour;
        s.size(W, H);
        for (int i = 0; i < (int) (sec / 0.04); i++) s.step(0.04);
        return s;
    }

    static FerryScene scene(double sec) { return scene(new Ferry(), 13, sec); }

    static void icons(Canvas c) {
        Paint ip = new Paint(Paint.ANTI_ALIAS_FLAG);
        ip.setColor(0x99FFFFFF);
        for (int row = 0; row < 2; row++) for (int col = 0; col < 4; col++) {
            float x = 44 + col * 125, y = row == 0 ? 210 : 1000;
            c.drawRoundRect(x, y, x + 76, y + 76, 22, 22, ip);
        }
    }

    /** 낮 · 낮(톡 콤보·배 쪽지) · 노을 · 밤 → build/render/ferry.png, 낮·밤 한 장씩 ferry_day.png·ferry_night.png */
    @Test
    public void renders() throws Exception {
        float[] hours = {13, 13, 18, 22};
        Bitmap all = Bitmap.createBitmap(W * 4 + 30, H, Bitmap.Config.ARGB_8888);
        Canvas big = new Canvas(all);
        big.drawColor(0xFF222222);
        for (int k = 0; k < 4; k++) {
            FerryScene s = scene(busy(), hours[k], 0.6);
            if (k == 1) {
                s.showRecap("3시간 동안 배 6척이 돌아와 물결표 38개를 실어 왔어요");
                for (int i = 0; i < 5; i++) assertEquals(FerryScene.TAP_ACT, s.tap(W * (0.46f + 0.01f * i), H * 0.62f));
                s.step(0.3);
                Ferry.Boat b = s.g.river.get(0);
                assertEquals("배 톡은 쪽지(콤보 아님)", FerryScene.TAP_NONE, s.tap(s.boatX(b.x), H * FerryScene.LANE_Y[b.lane] - 10));
            }
            Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            s.draw(c);
            if (k == 0) {
                assertEquals("꼬리표 톡 → 게임 화면", FerryScene.TAP_MENU, s.tap(s.tagRect().centerX(), s.tagRect().centerY()));
                assertEquals("종이학 톡 → 게임 화면", FerryScene.TAP_MENU, s.tap(s.craneRect().centerX(), s.craneRect().centerY()));
                save(Bitmap.createScaledBitmap(b, 270, 585, true), "res/drawable-nodpi/ferry_thumb.png");
            }
            if (k == 0) save(b, "build/render/ferry_day.png");
            if (k == 2) save(b, "build/render/ferry_dusk.png");
            if (k == 3) save(b, "build/render/ferry_night.png");
            icons(c);
            big.drawBitmap(b, k * (W + 10), 0, null);
        }
        save(all, "build/render/ferry.png");
    }

    /** 배 유전자 견본 48척 → build/render/boats.png */
    @Test
    public void boatSheet() throws Exception {
        Ferry g = busy();
        BoatArt art = new BoatArt(1.5f);
        int cols = 6, rows = 8, cw = 160, ch = 120;
        Bitmap b = Bitmap.createBitmap(cols * cw, rows * ch, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.drawColor(PaperKit.dream(0xFF8FCBE8, 1));
        for (int i = 0; i < cols * rows; i++) {
            Ferry.Gene x = i < 4 ? Ferry.Gene.of(i, i, i, i, i, 1) : g.newGene();
            art.draw(c, x, (i % cols) * cw + cw / 2f, (i / cols) * ch + ch * 0.68f, 1, -1, 0.3 * i, 0, i % 7 == 0, PaperKit.dream(0xFF8FCBE8, 1), i == 5);
        }
        save(b, "build/render/boats.png");
    }

    @Test
    public void lockedIgnoresTap() {
        FerryScene s = scene(0.1);
        s.locked = true;
        assertEquals(FerryScene.TAP_NONE, s.tap(W / 2f, H / 2f));
        assertEquals("잠금화면에서도 꼬리표는 열린다", FerryScene.TAP_MENU, s.tap(s.tagRect().centerX(), s.tagRect().centerY()));
    }

    @Test
    @Config(sdk = 34, qualifiers = "w360dp-h780dp-xxhdpi")
    public void appRender() throws Exception {
        Ferry g = Store.ferry(org.robolectric.RuntimeEnvironment.getApplication());   // 며칠 논 나루: 시설 몇 개·쪽지 몇 장
        g.marks = 164;
        g.homecomings = 87;
        g.slotLv = 1;
        g.flagpole = true;
        g.boxLv = 1;
        g.noteBits = 1 << 4 | 1 << 8 | 1 << 13 | 1 << 17 | 1 << 20;
        for (int i = 0; i < 23; i++) g.book.add(i * 37);
        MainActivity a = org.robolectric.Robolectric.buildActivity(MainActivity.class).setup().visible().get();
        android.view.ViewGroup content = a.findViewById(android.R.id.content);
        android.view.View child = ((android.view.ViewGroup) content.getChildAt(0)).getChildAt(0);
        int w = 1080;
        child.measure(android.view.View.MeasureSpec.makeMeasureSpec(w, android.view.View.MeasureSpec.EXACTLY), android.view.View.MeasureSpec.makeMeasureSpec(0, android.view.View.MeasureSpec.UNSPECIFIED));
        child.layout(0, 0, w, child.getMeasuredHeight());
        Bitmap bm = Bitmap.createBitmap(w, child.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bm);
        cv.drawColor(MainActivity.BG);
        child.draw(cv);
        save(bm, "build/render/app.png");
    }

    static void save(Bitmap b, String path) throws Exception {
        File f = new File(path);
        f.getParentFile().mkdirs();
        try (FileOutputStream o = new FileOutputStream(f)) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
    }
}
