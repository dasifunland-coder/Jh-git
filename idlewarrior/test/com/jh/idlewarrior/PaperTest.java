package com.jh.idlewarrior;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** 페이퍼 모드: 실루엣 밖에 오림 테두리, 그 아래 그림자, 안쪽은 원래 색을 지키고, 동작은 정지 그림으로 대신한다. */
public class PaperTest {
    @Test public void cutAddsBorderAndShadow() {
        int w = 20, h = 20;
        int[] p = new int[w * h];
        for (int y = 6; y < 12; y++) for (int x = 6; x < 12; x++) p[y * w + x] = 0xFFC03020;
        int[] o = Paper.cutPixels(p, w, h, 2.5f, 2.5f);
        int in = o[8 * w + 8], border = o[8 * w + 4], far = o[2 * w + 2], below = o[15 * w + 8];
        assertEquals(255, in >>> 24);
        assertTrue("안쪽은 붉은 기를 지킨다", ((in >> 16) & 255) > ((in >> 8) & 255) + 60);
        assertTrue("옆은 크림색 테두리", (border >>> 24) > 200 && ((border >> 8) & 255) > 180);
        assertEquals("멀리는 비어 있다", 0, far >>> 24);
        int b2 = o[14 * w + 8];
        assertTrue("아래쪽 테두리 밖엔 그림자", (below >>> 24) > 0 || (b2 >>> 24) > 0);
    }

    @Test public void jitterIsSmallAndSteppy() {
        float a = Paper.jit(1.00, 3), b = Paper.jit(1.01, 3);
        assertEquals("1/8초 안에서는 같은 자세(스톱모션)", a, b, 1e-6);
        for (int i = 0; i < 200; i++) assertTrue(Math.abs(Paper.jit(i * 0.13, i)) <= 1.6f + 1e-4);
    }
}
