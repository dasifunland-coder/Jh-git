package com.jh.bricks;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;

import java.util.Random;

/**
 * 벽지 무늬 9종을 작은 타일 그림으로 한 번 만들어 두고 BitmapShader로 반복해 칠한다(그림 파일 없음).
 * 종이 결(잡음)도 타일에 같이 구워서 칸 하나하나가 진짜 종이처럼 보이게.
 */
final class Patterns {
    /** 무늬마다 대표 색: 바탕, 무늬, 찢긴 조각 색으로 씀 */
    static final int[][] COL = {
            {0xFFF8E7E3, 0xFFE58FA6, 0xFF9CC9A6},
            {0xFFE4F3EA, 0xFF9FD8BE, 0xFFFFFFFF},
            {0xFFEDE8DC, 0xFF9E9584, 0xFF5E584E},
            {0xFFFCF2CF, 0xFFF0CC6E, 0xFFE3A94A},
            {0xFFFFF0EA, 0xFFF7BCBC, 0xFF9FD8BE},
            {0xFFF7F6EE, 0xFFA9C4D8, 0xFFE9A1A1},
            {0xFFEFF0E0, 0xFF8DB27A, 0xFFC9A6D9},
            {0xFFDCEBF7, 0xFFFFFFFF, 0xFFB7D3EE},
            {0xFFD8CDBE, 0xFFC56F55, 0xFFAD5A44}};

    private final Bitmap[] tile = new Bitmap[Bricks.PATTERNS];
    private final BitmapShader[] shader = new BitmapShader[Bricks.PATTERNS];
    /** 화면 전체에 덮는 종이 결(얼룩·섬유·티끌). 투명 바탕, 이음매 없이 반복 */
    final BitmapShader grain;
    final int size;

    Patterns(float d) {
        size = Math.max(32, Math.round(44 * d));
        for (int i = 0; i < tile.length; i++) {
            tile[i] = make(i, size);
            shader[i] = new BitmapShader(tile[i], Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
        }
        grain = new BitmapShader(grain(Math.max(160, Math.round(150 * d))), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
    }

    /** 종이 결 타일: 큰 얼룩(밝고 어둡게) + 섬유 실 + 티끌. 가장자리 넘는 것은 반대편에도 그려 이음매를 없앤다 */
    static Bitmap grain(int s) {
        Bitmap b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Random g = new Random(99);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float u = s / 240f;
        for (int i = 0; i < 26; i++) {
            float x = g.nextFloat() * s, y = g.nextFloat() * s, r = (18 + g.nextFloat() * 46) * u;
            int col = g.nextInt(3) == 0 ? 0x07FFFFFF : 0x093A2410;
            for (int ox = -1; ox <= 1; ox++) for (int oy = -1; oy <= 1; oy++) {
                p.setShader(new RadialGradient(x + ox * s, y + oy * s, r, col, col & 0x00FFFFFF, Shader.TileMode.CLAMP));
                c.drawCircle(x + ox * s, y + oy * s, r, p);
            }
        }
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        Path fp = new Path();
        for (int i = 0; i < 150; i++) {
            float x = g.nextFloat() * s, y = g.nextFloat() * s, a = g.nextFloat() * 6.28f, l = (4 + g.nextFloat() * 14) * u;
            float bend = (g.nextFloat() - 0.5f) * l * 0.6f;
            boolean light = g.nextInt(3) == 0;
            p.setColor(light ? 0x14FFFFFF : 0x123A2410);
            p.setStrokeWidth(Math.max(0.6f, (0.4f + g.nextFloat() * 0.5f) * u));
            float dx = (float) Math.cos(a) * l, dy = (float) Math.sin(a) * l;
            for (int ox = -1; ox <= 1; ox++) for (int oy = -1; oy <= 1; oy++) {
                float sx = x + ox * s, sy = y + oy * s;
                fp.rewind();
                fp.moveTo(sx, sy);
                fp.quadTo(sx + dx / 2 - dy / l * bend, sy + dy / 2 + dx / l * bend, sx + dx, sy + dy);
                c.drawPath(fp, p);
            }
        }
        p.setStyle(Paint.Style.FILL);
        for (int i = 0; i < 70; i++) {
            float x = g.nextFloat() * s, y = g.nextFloat() * s, r = (0.4f + g.nextFloat() * 0.9f) * u;
            p.setColor(g.nextInt(4) == 0 ? 0x2A5A4630 : 0x14FFFFFF);
            c.drawCircle(x, y, r, p);
        }
        return b;
    }

    /** 무늬 타일 그림(도감 견본용) */
    Bitmap tile(int kind) { return tile[kind]; }

    BitmapShader shader(int layer) { return shader[Bricks.pattern(layer)]; }

    static int base(int layer) { return COL[Bricks.pattern(layer)][0]; }
    static int ink(int layer) { return COL[Bricks.pattern(layer)][1]; }
    static int ink2(int layer) { return COL[Bricks.pattern(layer)][2]; }

    private static Bitmap make(int kind, int s) {
        Bitmap b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        int[] col = COL[kind].clone();
        // 몽환 파스텔(Paper World 공통): 라벤더 쪽으로 살짝, 조금 밝게
        for (int i = 0; i < col.length; i++) col[i] = com.jh.paperkit.PaperKit.dream(col[i], 1);
        c.drawColor(col[0]);
        float u = s / 44f;
        Random g = new Random(17 + kind);
        switch (kind) {
            case 0: { // 꽃무늬: 어긋난 격자에 다섯 잎 꽃과 잎사귀
                float[][] at = {{11, 11}, {33, 33}};
                for (float[] a : at) {
                    flower(c, p, a[0] * u, a[1] * u, 5.2f * u, col[1]);
                    p.setColor(col[2]);
                    leaf(c, p, (a[0] + 6.5f) * u, (a[1] + 3.5f) * u, 4.2f * u, 0.5f);
                    leaf(c, p, (a[0] - 6f) * u, (a[1] + 5f) * u, 3.6f * u, 2.4f);
                }
                p.setColor(Poly.alpha(col[1], 0.45f));
                c.drawCircle(33 * u, 9 * u, 1.3f * u, p);
                c.drawCircle(10 * u, 31 * u, 1.3f * u, p);
                break;
            }
            case 1: { // 민트 줄무늬: 넓은 띠 + 가는 흰 줄 + 아주 연한 점선
                p.setColor(col[1]);
                c.drawRect(4 * u, 0, 17 * u, s, p);
                p.setColor(Poly.alpha(col[2], 0.85f));
                c.drawRect(24 * u, 0, 25.5f * u, s, p);
                c.drawRect(36 * u, 0, 37.5f * u, s, p);
                p.setColor(Poly.alpha(col[1], 0.5f));
                for (int y = 0; y < 44; y += 6) c.drawCircle(30.5f * u, (y + 3) * u, 0.9f * u, p);
                break;
            }
            case 2: { // 옛날 신문지: 단 나눔 + 글줄(회색 점선 막대) + 가끔 굵은 제목
                p.setColor(col[1]);
                for (int colI = 0; colI < 2; colI++) {
                    float x0 = (2 + colI * 22) * u, x1 = x0 + 19 * u;
                    for (int line = 0; line < 11; line++) {
                        float y = (3 + line * 3.8f) * u;
                        if (colI == 0 && line == 0) {
                            p.setColor(col[2]);
                            c.drawRect(x0, y - 1.2f * u, x1 - 3 * u, y + 2.2f * u, p);
                            p.setColor(col[1]);
                            continue;
                        }
                        float x = x0;
                        while (x < x1) {
                            float wd = (2 + g.nextFloat() * 5) * u;
                            if (x + wd > x1) wd = x1 - x;
                            p.setAlpha(140 + g.nextInt(90));
                            c.drawRect(x, y, x + wd, y + 1.3f * u, p);
                            x += wd + 1.2f * u;
                        }
                        p.setAlpha(255);
                    }
                }
                p.setColor(Poly.alpha(col[2], 0.25f));
                c.drawRect(21.6f * u, 0, 22.2f * u, s, p);
                break;
            }
            case 3: { // 버터 체크(깅엄): 가로·세로 반투명 띠가 겹치는 곳이 진해짐
                p.setColor(Poly.alpha(col[1], 0.45f));
                c.drawRect(0, 0, 22 * u, s, p);
                c.drawRect(0, 0, s, 22 * u, p);
                p.setColor(Poly.alpha(col[2], 0.25f));
                c.drawRect(0, 0, 22 * u, 22 * u, p);
                p.setColor(Poly.alpha(0xFFFFFFFF, 0.5f));
                for (int i = 0; i < 44; i += 4) { c.drawRect(i * u, 33 * u, (i + 1) * u, 33.6f * u, p); c.drawRect(33 * u, i * u, 33.6f * u, (i + 1) * u, p); }
                break;
            }
            case 4: { // 물방울 땡땡이: 어긋난 큰 점 + 작은 분홍 점
                p.setColor(col[1]);
                c.drawCircle(11 * u, 11 * u, 4.6f * u, p);
                c.drawCircle(33 * u, 33 * u, 4.6f * u, p);
                p.setColor(Poly.alpha(0xFFFFFFFF, 0.55f));
                c.drawCircle(9.6f * u, 9.4f * u, 1.4f * u, p);
                c.drawCircle(31.6f * u, 31.4f * u, 1.4f * u, p);
                p.setColor(col[2]);
                c.drawCircle(33 * u, 11 * u, 1.8f * u, p);
                c.drawCircle(11 * u, 33 * u, 1.8f * u, p);
                break;
            }
            case 5: { // 모눈종이: 가는 칸 + 4칸마다 굵은 선 + 왼쪽 빨간 여백선 느낌
                p.setColor(Poly.alpha(col[1], 0.55f));
                for (int i = 0; i < 44; i += 11) {
                    c.drawRect(i * u, 0, i * u + Math.max(1, 0.5f * u), s, p);
                    c.drawRect(0, i * u, s, i * u + Math.max(1, 0.5f * u), p);
                }
                p.setColor(Poly.alpha(col[1], 0.9f));
                c.drawRect(0, 0, Math.max(1, 0.9f * u), s, p);
                c.drawRect(0, 0, s, Math.max(1, 0.9f * u), p);
                p.setColor(Poly.alpha(col[2], 0.5f));
                c.drawRect(38 * u, 0, 38.7f * u, s, p);
                break;
            }
            case 6: { // 넝쿨 잎: 물결 줄기에 잎이 엇갈려 달리고 작은 보라 열매
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(1.1f * u);
                p.setColor(Poly.shade(col[1], 0.85f));
                Path vp = new Path();
                vp.moveTo(22 * u, -2 * u);
                vp.cubicTo(30 * u, 10 * u, 14 * u, 24 * u, 22 * u, 46 * u);
                c.drawPath(vp, p);
                p.setStyle(Paint.Style.FILL);
                p.setColor(col[1]);
                leaf(c, p, 27 * u, 7 * u, 7 * u, -0.5f);
                leaf(c, p, 16 * u, 18 * u, 7 * u, 3.6f);
                leaf(c, p, 25 * u, 30 * u, 6.5f * u, -0.3f);
                leaf(c, p, 17 * u, 40 * u, 6 * u, 3.4f);
                p.setColor(col[2]);
                c.drawCircle(6 * u, 9 * u, 1.6f * u, p);
                c.drawCircle(8 * u, 11.5f * u, 1.4f * u, p);
                c.drawCircle(38 * u, 27 * u, 1.6f * u, p);
                c.drawCircle(36 * u, 29.5f * u, 1.4f * u, p);
                break;
            }
            case 7: { // 구름 하늘: 하늘색 바탕에 몽실 구름 + 작은 별
                p.setColor(Poly.alpha(col[2], 0.45f));
                c.drawRect(0, 30 * u, s, s, p);
                p.setColor(col[1]);
                for (float[] cl : new float[][]{{12, 13, 1f}, {35, 34, 0.8f}}) {
                    float x = cl[0] * u, y = cl[1] * u, k = cl[2] * u;
                    c.drawCircle(x - 4.5f * k, y + 1 * k, 3.6f * k, p);
                    c.drawCircle(x, y - 1.5f * k, 4.8f * k, p);
                    c.drawCircle(x + 4.8f * k, y + 0.8f * k, 3.4f * k, p);
                    c.drawRect(x - 4.5f * k, y + 1 * k, x + 4.8f * k, y + 4.2f * k, p);
                }
                p.setColor(0xFFFFF3B8);
                c.drawCircle(34 * u, 9 * u, 1.2f * u, p);
                c.drawCircle(6 * u, 34 * u, 1f * u, p);
                break;
            }
            default: { // 빨간 벽돌: 줄눈 위에 엇갈린 벽돌, 벽돌마다 색 조금씩
                float bh = 11 * u, gap = 1.6f * u;
                for (int r = 0; r < 4; r++) {
                    float off = (r % 2) * 11 * u;
                    for (int k = -1; k < 2; k++) {
                        float x0 = k * 22 * u + off + gap / 2, y0 = r * bh + gap / 2;
                        p.setColor(Poly.shade(col[1], 0.88f + g.nextFloat() * 0.22f));
                        c.drawRoundRect(x0, y0, x0 + 22 * u - gap, y0 + bh - gap, 1.2f * u, 1.2f * u, p);
                        p.setColor(Poly.alpha(0xFFFFFFFF, 0.10f));
                        c.drawRect(x0 + u, y0 + u, x0 + 22 * u - gap - u, y0 + 2.4f * u, p);
                    }
                }
                break;
            }
        }
        // 종이 결: 아주 옅은 밝고 어두운 점 + 섬유 실
        Paint n = new Paint();
        for (int i = 0; i < s * s / 9; i++) {
            n.setColor(g.nextBoolean() ? 0x0E000000 : 0x14FFFFFF);
            c.drawPoint(g.nextFloat() * s, g.nextFloat() * s, n);
        }
        n.setAntiAlias(true);
        n.setStrokeWidth(Math.max(1, 0.5f * u));
        for (int i = 0; i < 5; i++) {
            float x = g.nextFloat() * s, y = g.nextFloat() * s, a = g.nextFloat() * 6.28f, l = (3 + g.nextFloat() * 5) * u;
            n.setColor(0x10000000);
            c.drawLine(x, y, x + (float) Math.cos(a) * l, y + (float) Math.sin(a) * l, n);
        }
        return b;
    }

    private static final Path P = new Path();

    static void flower(Canvas c, Paint p, float x, float y, float r, int col) {
        p.setColor(col);
        for (int i = 0; i < 5; i++) {
            double a = i * Math.PI * 2 / 5 - Math.PI / 2;
            c.drawCircle(x + (float) Math.cos(a) * r * 0.55f, y + (float) Math.sin(a) * r * 0.55f, r * 0.42f, p);
        }
        p.setColor(0xFFFFE9A8);
        c.drawCircle(x, y, r * 0.26f, p);
    }

    static void leaf(Canvas c, Paint p, float x, float y, float l, float ang) {
        float dx = (float) Math.cos(ang) * l, dy = (float) Math.sin(ang) * l;
        float nx = -dy * 0.38f, ny = dx * 0.38f;
        P.rewind();
        P.moveTo(x - dx / 2, y - dy / 2);
        P.quadTo(x + nx, y + ny, x + dx / 2, y + dy / 2);
        P.quadTo(x - nx, y - ny, x - dx / 2, y - dy / 2);
        P.close();
        c.drawPath(P, p);
    }
}
