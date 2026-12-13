package com.jh.sea;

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
 * 배경화면 장면을 바다·시각·단계별로 그려 build/render/reef.png 에 나란히 저장하고(홈 화면 아이콘 자리 흰 네모 포함),
 * 물고기 40종 도감을 build/render/fish.png 로 그린다. 톡·손님·알약도 확인.
 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34)
public class ReefRenderTest {
    private static final int W = 540, H = 1170;

    private ReefScene scene(int sea, int stage, int fishPer, float hour) {
        com.jh.reef.Font.get(org.robolectric.RuntimeEnvironment.getApplication());  // 앱처럼 주아체로
        Reef r = new Reef();
        r.rnd = new Random(3);
        r.sea = sea;
        r.stage = stage;
        r.moved = sea;
        r.glow = 12_345;
        int open = Reef.unlockedSpecies(stage);
        for (int j = 0; j < open; j++) r.fish[sea * Reef.PER_SEA + j] = Math.min(Reef.MAX_COPY, fishPer);
        for (int i = 0; i < Reef.DECORS; i++) r.decor[i] = i < Reef.decorSlots(stage);
        r.nextVisit = Long.MAX_VALUE;
        ReefScene s = new ReefScene(r, 1.5f);
        s.autoClock = false;
        s.economy = false;
        s.hourOverride = hour;
        s.size(W, H);
        for (int i = 0; i < 60; i++) s.step(0.05);
        return s;
    }

    private void icons(Canvas c) {
        Paint ip = new Paint(Paint.ANTI_ALIAS_FLAG);
        ip.setColor(0x99FFFFFF);
        for (int row = 0; row < 2; row++) for (int col = 0; col < 4; col++) {
            float x = 44 + col * 125, y = row == 0 ? 380 : 1040;
            c.drawRoundRect(x, y, x + 76, y + 76, 22, 22, ip);
        }
    }

    @Test
    public void renders() throws Exception {
        Object[][] shots = {
                {0, 4, 2, 11f, false, null},
                {0, 2, 1, 18.2f, false, "8시간 동안 물고기들이 물빛 3.2만을 모았어요"},
                {1, 3, 2, 10f, false, null},
                {2, 4, 2, 23f, false, null},
                {3, 5, 2, 22.5f, false, null},
                {0, 4, 2, 23.5f, true, "자는 동안 물빛 1.2만"},
        };
        Bitmap all = Bitmap.createBitmap(W * shots.length + 10 * (shots.length - 1), H, Bitmap.Config.ARGB_8888);
        Canvas big = new Canvas(all);
        big.drawColor(0xFF222222);
        for (int k = 0; k < shots.length; k++) {
            Object[] o = shots[k];
            ReefScene s = scene((int) o[0], (int) o[1], (int) o[2], (float) o[3]);
            s.locked = (boolean) o[4];
            if (o[5] != null) s.showRecap((String) o[5]);
            if (k == 0) {
                // 톡: 물빛 오르고 파문
                double g = s.r.glow;
                assertEquals(ReefScene.TAP_ACT, s.tap(W * 0.3f, H * 0.45f));
                assertTrue(s.r.glow > g);
                // 콤보: 빠르게 10번 톡하면 소나기
                for (int i = 2; i <= Reef.COMBO_SHOWER; i++) { s.clock += 300; s.tap(W * 0.3f, H * 0.45f); }
                assertEquals(Reef.COMBO_SHOWER, s.lastCombo);
                assertTrue(s.lastShower);
                s.step(0.25);
            }
            Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            s.draw(c);
            if (k == 0) {
                assertEquals("알약 톡 → 앱", ReefScene.TAP_MENU, s.tap(s.pillRect().centerX(), s.pillRect().centerY()));
                File th = new File("sea/res/drawable-nodpi/reef_thumb.png");
                Bitmap sm = Bitmap.createScaledBitmap(b, 270, 585, true);
                try (FileOutputStream out = new FileOutputStream(th)) { sm.compress(Bitmap.CompressFormat.PNG, 100, out); }
            }
            icons(c);
            big.drawBitmap(b, k * (W + 10), 0, null);
        }
        save(all, "build/render/reef.png");
    }

    @Test
    public void visitorComesAndBefriends() {
        ReefScene s = scene(0, 2, 1, 12f);
        s.clock = 1_000_000L;
        s.r.nextVisit = s.clock - 1;
        s.step(0.05);
        assertTrue(s.visitorShown());
        for (int i = 0; i < 100; i++) s.step(0.05);
        assertEquals(ReefScene.TAP_ACT, s.tap(s.visitorX(), s.visitorY()));
        assertTrue(s.r.friend[0]);
        assertFalse(s.visitorShown());
        assertTrue(s.r.nextVisit > s.clock);
    }

    @Test
    public void newFishHatchesFromTurtle() {
        ReefScene s = scene(0, 1, 0, 12f);
        assertEquals(0, s.fishOnScreen());
        s.r.fish[0] = 2;
        s.step(0.05);
        assertEquals(2, s.fishOnScreen());
    }

    /** 톡 → 사료가 떨어지고 물고기들이 모여 먹음. 움직이는 시안용 프레임을 build/render/feed/ 에 저장 */
    @Test
    public void feedingDrawsFishAndBreeds() throws Exception {
        ReefScene s = scene(0, 4, 2, 11f);
        s.clock = 10_000_000L;
        s.r.fed = Reef.BREED_FEED - 4;   // 시안에서 새끼가 태어나게
        File dir = new File("build/render/feed");
        dir.mkdirs();
        int frame = 0, eaten = 0;
        float[][] taps = {{0.32f, 0.38f}, {0.68f, 0.30f}, {0.5f, 0.5f}};
        for (int i = 0; i < 190; i++) {
            if (i == 4 || i == 70 || i == 120) {
                float[] tp = taps[i == 4 ? 0 : i == 70 ? 1 : 2];
                s.tap(W * tp[0], H * tp[1]);
                if (i == 4) assertTrue("톡하면 사료가 떨어짐", s.pelletCount() >= 3);
            }
            s.clock += 50;
            s.step(0.05);
            eaten += s.eatenEvents;
            s.eatenEvents = 0;
            if (i % 2 == 0) frame(s, dir, frame++);
        }
        assertTrue("물고기가 사료를 먹음: " + eaten, eaten >= 6);
        assertTrue("새끼가 태어남", s.r.youngCount() >= 1);
        assertEquals(s.r.youngCount(), s.youngOnScreen());
        // 시간이 흐르면 새끼가 자람(빨리 감기)
        for (int i = 0; i < 90; i++) {
            s.clock += Reef.GROW_MS / 60;
            s.step(0.05);
            if (i % 2 == 0) frame(s, dir, frame++);
        }
        assertEquals("다 자라서 어른이 됨", 0, s.r.youngCount());
        assertEquals(0, s.youngOnScreen());
        assertEquals(s.r.fishCount(), s.fishOnScreen());
    }

    private void frame(ReefScene s, File dir, int n) throws Exception {
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        s.draw(new Canvas(b));
        save(Bitmap.createScaledBitmap(b, W / 2, H / 2, true), new File(dir, String.format("f%03d.png", n)).getPath());
    }

    @Test
    public void fishGallery() throws Exception {
        int cols = 6, cw = 180, chh = 120;
        int n = Reef.SPECIES + Reef.SEAS;
        Bitmap b = Bitmap.createBitmap(cols * cw, ((n + cols - 1) / cols) * chh, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.drawColor(0xFF1E4664);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setColor(0xFFFFF4DE);
        tp.setTextSize(15);
        tp.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < n; i++) {
            boolean v = i >= Reef.SPECIES;
            int shape = v ? Reef.VISITOR_SHAPE[i - Reef.SPECIES] : Reef.SHAPE[i];
            int[] col = v ? Reef.VISITOR_COL[i - Reef.SPECIES] : Reef.COL[i];
            float x = (i % cols) * cw + cw / 2f, y = (i / cols) * chh + chh * 0.42f;
            FishArt.draw(c, p, shape, col, x, y, shape == Reef.JELLY ? 70 : 96, 1, 1.0f, v ? 0.6f : 0);
            c.drawText(v ? Reef.VISITOR[i - Reef.SPECIES] : Reef.NAME[i], x, (i / cols) * chh + chh - 10, tp);
        }
        save(b, "build/render/fish.png");
    }

    private static void save(Bitmap b, String path) throws Exception {
        File f = new File(path);
        f.getParentFile().mkdirs();
        try (FileOutputStream o = new FileOutputStream(f)) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
    }
}
