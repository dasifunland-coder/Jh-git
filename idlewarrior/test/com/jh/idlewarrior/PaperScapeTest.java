package com.jh.idlewarrior;

import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import android.graphics.Canvas;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** 페이퍼 배경: 지역 다섯 장과 땅 띠를 그려 build/render/paper_scape.png로 남긴다. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PaperScapeTest {
    @Test public void drawsLayeredRegions() throws Exception {
        int bw = 640, bh = 373;
        Bitmap all = Bitmap.createBitmap(bw * 5, bh, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(all);
        for (int r = 0; r < 5; r++) {
            Bitmap b = Paper.scape(r, bw, bh);
            c.drawBitmap(b, r * bw, 0, null);
            // 층이 여러 색으로 나뉘었는지(한 색으로 뭉개지지 않았는지)
            java.util.HashSet<Integer> cols = new java.util.HashSet<>();
            for (int y = 0; y < bh; y += 7) cols.add(b.getPixel(bw / 2, y) & 0xF0F0F0);
            assertTrue("지역 " + r + " 층 색 " + cols.size(), cols.size() >= 5);
        }
        java.io.File f = new java.io.File("build/render/paper_scape.png");
        f.getParentFile().mkdirs();
        try (java.io.FileOutputStream o = new java.io.FileOutputStream(f)) { all.compress(Bitmap.CompressFormat.PNG, 100, o); }
    }
}
