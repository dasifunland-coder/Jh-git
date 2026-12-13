package com.jh.garden;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;
import java.util.Random;

import static org.junit.Assert.*;

/**
 * 종이 정원을 진짜로 그려(Robolectric NATIVE) build/render/ 에 저장한다.
 *  - garden.png: 봄 낮 · 여름 낮(톡 콤보) · 가을 낮 · 겨울 낮 · 밤(반딧불이) · 봄 8칸 꽃밭(두 줄) · 봄 비+나무 울타리+토분
 *    · 겨울 함박눈 8칸+하얀 울타리+하트 화분 · 여름 7칸 넝쿨 울타리+줄무늬 화분(막 핀 꽃 반짝이·새싹), 홈 화면 아이콘 자리 흰 네모 포함
 *  - flowers.png: 유전자 24가지 꽃 견본, grow.png: 씨앗→활짝 단계
 *  - 썸네일 res/drawable-nodpi/garden_thumb.png(세로 270×585), 앱 화면 app.png
 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34)
public class GardenRenderTest {
    static final int W = 540, H = 1170;

    static GardenScene scene(int month, int hour, double[] grows, double sec) { return scene(month, hour, grows, sec, 0, 0, 0); }

    static GardenScene scene(int month, int hour, double[] grows, double sec, int weather, int fence, int pot) {
        Font.get(org.robolectric.RuntimeEnvironment.getApplication());
        Garden g = new Garden();
        g.petals = 1e6;
        while (g.open < grows.length) g.buySlot();
        for (int i = 0; i < grows.length; i++) g.slots[i].grow = grows[i];
        g.petals = 1e6;
        assertTrue(g.deco(0, fence));
        assertTrue(g.deco(1, pot));
        g.petals = 1234;
        g.sproutMask = 0;
        GardenScene s = new GardenScene(g, 1.5f);
        s.month = month;
        s.hour = hour;
        s.weatherFix = weather;
        s.size(W, H);
        s.step(61);  // 시계 다시 읽게
        for (int i = 0; i < (int) (sec / 0.04); i++) s.step(0.04);
        return s;
    }

    static void icons(Canvas c) {
        Paint ip = new Paint(Paint.ANTI_ALIAS_FLAG);
        ip.setColor(0x99FFFFFF);
        for (int row = 0; row < 2; row++) for (int col = 0; col < 4; col++) {
            float x = 44 + col * 125, y = row == 0 ? 210 : 1000;
            c.drawRoundRect(x, y, x + 76, y + 76, 22, 22, ip);
        }
    }

    @Test
    public void renders() throws Exception {
        double[] full = {1, 0.85, 1, 0.5, 1};
        double[] eight = {1, 0.7, 1, 1, 0.4, 1, 0.85, 1};
        // 달, 시, 꽃, 날씨, 울타리, 화분
        Object[][] shots = {{4, 13, full, 0, 0, 0}, {7, 13, new double[]{0.3, 1, 0.7, 1, 0.1}, 0, 0, 0}, {10, 13, full, 0, 0, 0}, {1, 13, full, 0, 0, 0},
                {5, 22, full, 0, 0, 0}, {4, 13, eight, 0, 0, 0}, {4, 13, full, 1, 1, 1}, {12, 13, eight, 1, 2, 3}, {8, 13, new double[]{1, 0.99, 1, 0.6, 1, 0.3, 1}, 0, 3, 2}};
        Bitmap all = Bitmap.createBitmap(W * shots.length + 10 * (shots.length - 1), H, Bitmap.Config.ARGB_8888);
        Canvas big = new Canvas(all);
        big.drawColor(0xFF222222);
        for (int k = 0; k < shots.length; k++) {
            GardenScene s = scene((int) shots[k][0], (int) shots[k][1], (double[]) shots[k][2], 1.0, (int) shots[k][3], (int) shots[k][4], (int) shots[k][5]);
            if (k == 8) {
                // 손맛: 막 피는 꽃(반짝이·늘었다 줄기)과 새 칸 새싹
                s.g.slots[1].grow = 0.9999;
                s.g.sproutMask = 1 << 5;
                for (int i = 0; i < 6; i++) s.step(0.04);
            }
            if (k == 1) {
                s.showRecap("8시간 동안 꽃 6송이가 피고 꽃잎 3200장을 모았어요");
                for (int i = 0; i < 5; i++) assertEquals(GardenScene.TAP_ACT, s.tap(W * (0.3f + 0.1f * i), H * 0.5f));
                s.step(0.15);
            }
            assertEquals(k == 4, s.night());
            assertEquals((int) shots[k][3], s.weather());
            Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            s.draw(c);
            if (k == 0) {
                assertEquals("꼬리표 톡 → 게임 화면", GardenScene.TAP_MENU, s.tap(s.tagRect().centerX(), s.tagRect().centerY()));
                save(Bitmap.createScaledBitmap(b, 270, 585, true), "res/drawable-nodpi/garden_thumb.png");
            }
            icons(c);
            big.drawBitmap(b, k * (W + 10), 0, null);
        }
        save(all, "build/render/garden.png");
    }

    /** 유전자 견본 24송이(6×4) */
    @Test
    public void flowerSheet() throws Exception {
        Font.get(org.robolectric.RuntimeEnvironment.getApplication());
        int cw = 220, ch = 300;
        Bitmap b = Bitmap.createBitmap(cw * 6, ch * 4, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.drawColor(0xFFF7ECD3);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTypeface(Font.loaded());
        tp.setTextSize(20);
        tp.setTextAlign(Paint.Align.CENTER);
        tp.setColor(0xFF5B4B3A);
        FlowerArt art = new FlowerArt(p, 1.5f);
        Random r = new Random(7);
        for (int i = 0; i < 24; i++) {
            Garden.Flower f = new Garden.Flower(Garden.Gene.random(r), 1);
            float x = (i % 6) * cw + cw / 2f, y = (i / 6) * ch + ch - 40;
            art.draw(c, f, x, y, 260, 0, 0, 0);
            c.drawText(f.gene.name(), x, y + 28, tp);
        }
        save(b, "build/render/flowers.png");
    }

    /** 씨앗 → 싹 → 봉오리 → 피는 중 → 활짝 */
    @Test
    public void growStages() throws Exception {
        double[] gs = {0.1, 0.3, 0.5, 0.7, 0.85, 1};
        int cw = 200, ch = 320;
        Bitmap b = Bitmap.createBitmap(cw * gs.length, ch, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.drawColor(0xFFF7ECD3);
        FlowerArt art = new FlowerArt(new Paint(Paint.ANTI_ALIAS_FLAG), 1.5f);
        Garden.Gene g = new Garden.Gene(0b1_10_10_01_011_0101_00_100);
        for (int i = 0; i < gs.length; i++) art.draw(c, new Garden.Flower(g, gs[i]), i * cw + cw / 2f, ch - 20, 280, 0, 0, 0);
        save(b, "build/render/grow.png");
    }

    @Test
    public void lockedIgnoresTap() {
        GardenScene s = scene(4, 12, new double[]{0.5, 0.5, 0.5, 0.5, 0.5}, 0.1);
        s.locked = true;
        assertEquals(GardenScene.TAP_NONE, s.tap(W / 2f, H / 2f));
        assertEquals(GardenScene.TAP_MENU, s.tap(s.tagRect().centerX(), s.tagRect().centerY()));
    }

    /** 도감 화면(표본 카드 15종) */
    @Test
    @Config(sdk = 34, qualifiers = "w360dp-h780dp-xxhdpi")
    public void bookRender() throws Exception {
        android.content.Context ctx = org.robolectric.RuntimeEnvironment.getApplication();
        Garden g = new Garden();
        Random r = new Random(11);
        for (int i = 0; i < 15; i++) g.book.add(Garden.Gene.random(r).kind());
        BookView v = new BookView(ctx, g);
        int w = 1080;
        v.measure(android.view.View.MeasureSpec.makeMeasureSpec(w, android.view.View.MeasureSpec.EXACTLY), android.view.View.MeasureSpec.makeMeasureSpec(0, android.view.View.MeasureSpec.UNSPECIFIED));
        v.layout(0, 0, w, v.getMeasuredHeight());
        Bitmap bm = Bitmap.createBitmap(w, v.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bm);
        cv.drawColor(MainActivity.BG);
        v.draw(cv);
        assertEquals(5 * 150 * 3 + 24, v.getMeasuredHeight());
        save(bm, "build/render/book.png");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w360dp-h780dp-xxhdpi")
    public void appRender() throws Exception {
        Garden sg = Store.garden(org.robolectric.RuntimeEnvironment.getApplication());
        sg.petals = 2400;
        sg.slots[0].grow = 1;
        sg.slots[2].grow = 1;
        sg.deco(0, 1);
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
