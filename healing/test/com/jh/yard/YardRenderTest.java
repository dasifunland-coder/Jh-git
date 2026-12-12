package com.jh.yard;

import android.graphics.Bitmap;
import android.graphics.Canvas;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;
import java.util.Random;

import static org.junit.Assert.*;

/** 배경화면 장면을 낮·저녁·밤·잠금화면으로 그려 build/render/yard.png 에 나란히 저장하고, 톡이 먹는지 본다. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34)
public class YardRenderTest {
    private static final int W = 540, H = 1140;
    private static final long MIN = 60_000L;

    private YardScene scene(long t0, int lv) {
        Farm f = new Farm();
        f.rnd = new Random(2);
        f.xp = Farm.LV_XP[lv];
        f.coins = 300;
        f.refreshOrders(t0);
        YardScene s = new YardScene(f, 1.5f);
        s.clock = t0;
        s.size(W, H);
        // 칸마다 다른 단계: 빈 칸, 씨앗, 싹, 잎, 익은 무, 익은 수박
        int[] seed = {-1, 1, 0, 1, 0, 2};
        double[] age = {0, 0.05, 0.3, 0.7, 1.2, 1.1};
        for (int i = 0; i < Farm.PLOTS; i++) {
            if (seed[i] < 0) continue;
            f.plot[i] = seed[i];
            f.planted[i] = t0 - (long) (f.growMs(seed[i]) * age[i]);
        }
        return s;
    }

    @Test
    public void rendersAndTaps() throws Exception {
        long t0 = java.time.ZonedDateTime.of(2026, 12, 13, 11, 0, 0, 0, java.time.ZoneId.systemDefault()).toInstant().toEpochMilli();
        float[] hours = {11, 18.2f, 23, 23};
        Bitmap all = Bitmap.createBitmap(W * 4 + 30, H, Bitmap.Config.ARGB_8888);
        Canvas big = new Canvas(all);
        big.drawColor(0xFF222222);
        for (int k = 0; k < 4; k++) {
            YardScene s = scene(t0, k == 0 ? 1 : 3);
            s.back.hourOverride = hours[k];
            s.locked = k == 3;
            if (k == 1) s.showRecap("8시간 동안 고양이가 수박 2, 무 3 거뒀어요 · 짐마차 주문 3건");
            if (k == 3) s.recap = "자는 동안 당근 4, 수박 1이 익었어요";
            for (int i = 0; i < 30; i++) s.step(0.05);
            if (k == 0) {
                // 익은 칸 톡 → 거둠, 빈 칸 톡 → 심음
                int before = s.f.barnTotal();
                assertEquals(YardScene.TAP_ACT, s.tap(s.plotCx(4), s.rowY));
                assertEquals(before + 1, s.f.barnTotal());
                assertEquals(YardScene.TAP_ACT, s.tap(s.plotCx(0), s.rowY));
                assertTrue(s.f.plot[0] >= 0);
                assertEquals(YardScene.TAP_MENU, s.tap(W / 2f, H * 0.09f));
                assertEquals(YardScene.TAP_NONE, s.tap(W / 2f, H * 0.3f));
                s.step(0.3);
            }
            Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            // 홈 화면 아이콘 자리(흰 네모)를 겹쳐 그려 실제처럼 본다
            s.draw(c);
            android.graphics.Paint ip = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            ip.setColor(0xB0FFFFFF);
            for (int row = 0; row < 2; row++) for (int col = 0; col < 4; col++) {
                float x = 40 + col * 125, y = row == 0 ? 330 : 1000;
                c.drawRoundRect(x, y, x + 80, y + 80, 22, 22, ip);
            }
            big.drawBitmap(b, k * (W + 10), 0, null);
            if (k == 0) {
                File th = new File("res/drawable-nodpi/yard_thumb.png");
                th.getParentFile().mkdirs();
                Bitmap sm = Bitmap.createScaledBitmap(b, 270, 570, true);
                try (FileOutputStream o = new FileOutputStream(th)) { sm.compress(Bitmap.CompressFormat.PNG, 100, o); }
            }
        }
        File out = new File("build/render/yard.png");
        out.getParentFile().mkdirs();
        try (FileOutputStream o = new FileOutputStream(out)) { all.compress(Bitmap.CompressFormat.PNG, 100, o); }
    }

    @Test
    public void catWalksToRipeAndHarvests() {
        long t0 = System.currentTimeMillis();
        YardScene s = scene(t0, Farm.CAT_LV);
        int before = s.f.catHarvested;
        for (int i = 0; i < 20 * 30; i++) s.step(0.05);
        assertTrue("고양이가 장면에서 익은 칸 두 개를 거둔다", s.f.catHarvested - before >= 2);
    }
}
