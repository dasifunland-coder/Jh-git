package com.jh.garden;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;

import java.util.Random;

/**
 * Paper World 공용 종이 그림 도구(복사해서 쓰는 판, 패키지마다 하나). 그림 파일 없이 코드로:
 *  - 종이결 타일(섬유 줄 + 옅은 얼룩)
 *  - 오린 종이 한 장: 아래로 떨어진 번진 그림자 + 면 + 위쪽 밝은 접힘선
 *  - 물결 언덕 모양, 마스킹테이프, 색 섞기
 * 기준 그림은 reef/sea/.../PaperArt.java(종이 바다). 고칠 게 생기면 템플릿(reef/template)도 같이 고친다.
 */
final class PaperKit {
    private PaperKit() { }

    static int mix(int a, int b, float t) {
        t = Math.max(0, Math.min(1, t));
        int aa = (a >>> 24), ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
        int ba = (b >>> 24), br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        return ((int) (aa + (ba - aa) * t) << 24) | ((int) (ar + (br - ar) * t) << 16) | ((int) (ag + (bg - ag) * t) << 8) | (int) (ab + (bb - ab) * t);
    }

    /** k>1 밝게, k<1 어둡게 */
    static int shade(int c, float k) {
        int r = Math.min(255, (int) (((c >> 16) & 255) * k)), g = Math.min(255, (int) (((c >> 8) & 255) * k)), b = Math.min(255, (int) ((c & 255) * k));
        return (c & 0xFF000000) | (r << 16) | (g << 8) | b;
    }

    static int alpha(int c, int a) { return (c & 0x00FFFFFF) | (Math.max(0, Math.min(255, a)) << 24); }

    private static Bitmap grainTile;
    private static float grainD;

    /** 종이결 타일(128dp 정도, 반복). 회색 128 기준이라 화면 위에 옅게 덮는다 */
    static synchronized Bitmap grain(float d) {
        if (grainTile != null && grainD == d) return grainTile;
        int n = Math.max(64, (int) (96 * d));
        int[] px = new int[n * n];
        Random g = new Random(7);
        float[] v = new float[n * n];
        for (int i = 0; i < v.length; i++) v[i] = (float) (g.nextGaussian() * 6);
        // 섬유: 짧은 비스듬한 줄
        for (int k = 0; k < n * 3; k++) {
            float x = g.nextFloat() * n, y = g.nextFloat() * n, a = (float) (g.nextFloat() * Math.PI), len = 4 + g.nextFloat() * 14 * d;
            float dx = (float) Math.cos(a), dy = (float) Math.sin(a), s = g.nextBoolean() ? 9 : -7;
            for (int t = 0; t < len; t++) {
                int xi = ((int) (x + dx * t) % n + n) % n, yi = ((int) (y + dy * t) % n + n) % n;
                v[yi * n + xi] += s;
            }
        }
        for (int i = 0; i < px.length; i++) {
            int c = Math.max(0, Math.min(255, (int) (128 + v[i])));
            px[i] = 0xFF000000 | (c << 16) | (c << 8) | c;
        }
        grainTile = Bitmap.createBitmap(px, n, n, Bitmap.Config.ARGB_8888);
        grainD = d;
        return grainTile;
    }

    /** 화면 전체에 옅은 종이결(곱하기처럼 보이게 낮은 알파) */
    static void grainOver(Canvas c, Paint p, float d, float l, float t, float r, float b, int alpha) {
        p.setShader(new BitmapShader(grain(d), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));
        p.setAlpha(alpha);
        c.drawRect(l, t, r, b, p);
        p.setShader(null);
        p.setAlpha(255);
    }

    /**
     * 오린 종이 한 장: 아래로 sh만큼 떨어진 번진 그림자 + 색 면 + 위 가장자리 밝은 선.
     * 층이 앞으로 올수록 sh를 키우면 디오라마처럼 떠 보인다.
     */
    static void layer(Canvas c, Paint p, Path s, int col, float d, float sh) {
        p.setStyle(Paint.Style.FILL);
        p.setShader(null);
        c.save();
        c.translate(sh * 0.3f, sh);
        p.setColor(0x26000000);
        c.drawPath(s, p);
        c.translate(-sh * 0.15f, -sh * 0.45f);
        p.setColor(0x1A000000);
        c.drawPath(s, p);
        c.restore();
        p.setColor(col);
        c.drawPath(s, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1, 1.1f * d));
        p.setColor(0x55FFFFFF);
        c.save();
        c.translate(0, 0.6f * d);
        c.drawPath(s, p);
        c.restore();
        p.setStyle(Paint.Style.FILL);
    }

    /** 위쪽이 물결인 언덕 모양(바닥까지 닫힘). phase로 모양을 바꾼다 */
    static Path hill(Path path, float l, float r, float baseY, float amp, float waves, float phase, float bottom) {
        path.reset();
        path.moveTo(l, bottom);
        int n = 48;
        for (int i = 0; i <= n; i++) {
            float k = (float) i / n, x = l + (r - l) * k;
            float y = baseY - amp * (float) (0.6 * Math.sin(k * waves * Math.PI * 2 + phase) + 0.4 * Math.sin(k * waves * 3.1 * Math.PI + phase * 1.7));
            path.lineTo(x, y);
        }
        path.lineTo(r, bottom);
        path.close();
        return path;
    }

    /** 마스킹테이프 한 조각(가운데 cx,cy, 각도 deg). 끝이 톱니처럼 찢긴 반투명 띠 */
    static void tape(Canvas c, Paint p, Path path, float d, float cx, float cy, float w, float h, float deg, int col) {
        c.save();
        c.rotate(deg, cx, cy);
        path.reset();
        float l = cx - w / 2, r = cx + w / 2, t = cy - h / 2, b = cy + h / 2;
        path.moveTo(l, t);
        path.lineTo(r, t);
        for (int i = 0; i <= 4; i++) path.lineTo(r + (i % 2 == 0 ? 0 : -2 * d), t + h * i / 4f);
        path.lineTo(l, b);
        for (int i = 4; i >= 0; i--) path.lineTo(l + (i % 2 == 0 ? 0 : 2 * d), t + h * i / 4f);
        path.close();
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(col);
        c.drawPath(path, p);
        c.restore();
    }

    /** 위→아래 두 색 하늘/바탕 */
    static void sky(Canvas c, Paint p, float w, float h, int top, int bottom) {
        p.setShader(new LinearGradient(0, 0, 0, h, top, bottom, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
    }
}
