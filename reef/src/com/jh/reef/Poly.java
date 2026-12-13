package com.jh.reef;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** 공통부용 사본(수족관 com.jh.sea.Poly와 같은 내용, 공통부가 게임 내부에 기대지 않게).
 *  원래 설명:
 * 로우폴리 그리기 도구. 외곽선 없이 삼각형 면마다 색을 조금씩 달리해 '면이 보이는' 파스텔 느낌을 낸다.
 * 빛은 왼쪽 위에서 온다고 보고, 면의 기울기로 밝기를 정한다.
 */
final class Poly {
    private Poly() { }

    private static final Path P = new Path();

    static void tri(Canvas c, Paint p, float x1, float y1, float x2, float y2, float x3, float y3, int color) {
        P.rewind();
        P.moveTo(x1, y1);
        P.lineTo(x2, y2);
        P.lineTo(x3, y3);
        P.close();
        p.setColor(color);
        c.drawPath(P, p);
    }

    static void quad(Canvas c, Paint p, float x1, float y1, float x2, float y2, float x3, float y3, float x4, float y4, int color) {
        P.rewind();
        P.moveTo(x1, y1);
        P.lineTo(x2, y2);
        P.lineTo(x3, y3);
        P.lineTo(x4, y4);
        P.close();
        p.setColor(color);
        c.drawPath(P, p);
    }

    static void poly(Canvas c, Paint p, float[] xy, int color) {
        P.rewind();
        P.moveTo(xy[0], xy[1]);
        for (int i = 2; i < xy.length; i += 2) P.lineTo(xy[i], xy[i + 1]);
        P.close();
        p.setColor(color);
        c.drawPath(P, p);
    }

    /** 삼각형 면을 빛 방향으로 칠한다: 법선이 왼쪽 위를 볼수록 밝게 */
    static void lit(Canvas c, Paint p, float x1, float y1, float x2, float y2, float x3, float y3, int base, float bend) {
        float cx = (x1 + x2 + x3) / 3f, cy = (y1 + y2 + y3) / 3f;
        // 면 가운데가 도형 가운데(bend 기준점)에서 어느 쪽에 있는지로 기울기를 흉내
        float l = (-cx * 0.6f - cy) * bend;
        tri(c, p, x1, y1, x2, y2, x3, y3, shade(base, 1f + Math.max(-0.28f, Math.min(0.22f, l))));
    }

    /** 밝기 곱하기(1 이상이면 흰색 쪽으로) */
    static int shade(int c, float f) {
        int a = c >>> 24, r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
        if (f >= 1) {
            float t = f - 1;
            r += (int) ((255 - r) * t); g += (int) ((255 - g) * t); b += (int) ((255 - b) * t);
        } else {
            r = (int) (r * f); g = (int) (g * f); b = (int) (b * f);
        }
        return (a << 24) | (clamp(r) << 16) | (clamp(g) << 8) | clamp(b);
    }

    static int mix(int a, int b, float t) {
        t = Math.max(0, Math.min(1, t));
        int aa = a >>> 24, ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
        int ba = b >>> 24, br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        return ((int) (aa + (ba - aa) * t) << 24) | ((int) (ar + (br - ar) * t) << 16) | ((int) (ag + (bg - ag) * t) << 8) | (int) (ab + (bb - ab) * t);
    }

    static int alpha(int c, float a) {
        return (clamp((int) (255 * a)) << 24) | (c & 0xFFFFFF);
    }

    private static int clamp(int v) { return v < 0 ? 0 : Math.min(255, v); }
}
