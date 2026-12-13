package com.jh.sea;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;

import java.util.Random;

/**
 * "종이 바다" 배경 그림. 오린 종이를 여러 장 겹친 디오라마처럼 그린다.
 * 층마다 아래로 살짝 떨어진 그림자, 매끈한 곡선 가장자리, 화면 전체에 옅은 종이결.
 * 그리고 이 바다 종이를 벽지 위에 붙인 액자(벽지 무늬 테두리·마스킹테이프·말린 모서리)와
 * 이사할 때 새 벽지를 위에서 굴려 내리는 '도배' 연출도 여기서 그린다.
 * 'Wallpaper' 게임이라 'paper'. 그림 파일 없음, 매 프레임 할당 없음.
 */
final class PaperArt {
    private final ReefScene s;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint grain = new Paint();
    private final Paint water = new Paint();
    private final Path path = new Path();
    private Bitmap grainTile;
    // 미리 그려 둔 배경 두 장(뒤: 물·빛·먼 층 / 앞: 가까운 층·모래). 0.6배 크기로 그려 늘려 쓰면 더 보드랍고 매 프레임 비용도 적다
    static final float K = 0.6f, PAD = 0.15f;
    private Bitmap back, front;
    private int cacheKey = -1;
    /** 종이 재질 타일(섬유·구김 요철에 왼쪽 위 빛을 비춘 회색, 128 기준). Blender로 구운 시안과 같은 방식을 코드로(그림 파일 규칙) */
    static Bitmap paperTile;
    private final Paint fiber = new Paint(Paint.FILTER_BITMAP_FLAG), dye = new Paint(Paint.FILTER_BITMAP_FLAG);
    private Bitmap dyeTile, fgLeaf;
    private int sheetNo;
    private boolean noFiber;
    // 바닥에 일렁이는 물빛(커스틱): 이음매 없는 빛 그물 타일 하나를 두 겹으로 엇갈려 흘린다
    private Bitmap caustic;
    private final Paint cau = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint bmp = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint atop = new Paint();
    // 몽환 빛 알갱이(보케): 미리 만든 부드러운 원 3색
    private final Bitmap[] mote = new Bitmap[3];
    private final Rect moteSrc = new Rect(0, 0, 64, 64);
    private final RectF moteDst = new RectF();
    private final float[] mx = new float[14], my = new float[14], ms = new float[14], mv = new float[14], mp = new float[14];

    // 층 가장자리 높이(가로 칸마다, 화면 높이 비율)
    private static final int RN = 28;
    private final float[] far = new float[RN + 1], mid = new float[RN + 1], near = new float[RN + 1], sand = new float[RN + 1], lip = new float[RN + 1];
    private final float[] kelpX = new float[9], kelpH = new float[9];

    // 도배 연출
    private int lastSea = -1, oldSea;
    private double rollStart = -1;
    static final float ROLL_SEC = 1.8f;

    static final int SHADOW = 0x38061224;
    static final int WALL = 0xFFF6EEDE, WALL_INK = 0xFFD9C6A6, TAPE_PINK = 0xFFF6A6B8, TAPE_LAV = 0xFFB9A7E8, TAPE_MINT = 0xFF9FE3CF, TAPE_BUTTER = 0xFFFBE38E;

    PaperArt(ReefScene s) { this.s = s; }

    void size() {
        Random g = new Random(23);
        wave(far, g, 0.585f, 0.035f, 1.3f);
        wave(mid, g, 0.665f, 0.03f, 1.9f);
        wave(near, g, 0.745f, 0.02f, 2.4f);
        wave(sand, g, 0.815f, 0.012f, 1.6f);
        wave(lip, g, 0.925f, 0.008f, 2.2f);
        for (int i = 0; i < kelpX.length; i++) { kelpX[i] = -0.1f + i * 0.15f + g.nextFloat() * 0.06f; kelpH[i] = 0.24f + g.nextFloat() * 0.22f; }
        if (grainTile == null) grainTile = makeGrain();
        grain.setShader(new BitmapShader(grainTile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));
        atop.setShader(grain.getShader());
        atop.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP));
        grain.setAlpha(120);
        atop.setAlpha(120);
        if (mote[0] == null) { mote[0] = makeMote(0xFFFFF4E6); mote[1] = makeMote(0xFFD9CCFF); mote[2] = makeMote(0xFFC8F5E8); }
        for (int i = 0; i < mx.length; i++) {
            mx[i] = g.nextFloat(); my[i] = g.nextFloat(); ms[i] = 14 + g.nextFloat() * 46; mv[i] = 0.004f + g.nextFloat() * 0.01f; mp[i] = g.nextFloat() * 6.28f;
        }
        if (dyeTile == null) dyeTile = makeDye();
        dye.setShader(new BitmapShader(dyeTile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));
        if (paperTile == null) paperTile = makePaper();
        if (paperTile != null) {
            fiber.setShader(new BitmapShader(paperTile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));
            fiber.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.OVERLAY));
            fiber.setAlpha(150);
        }
        fgLeaf = null;
        if (caustic == null) caustic = makeCaustic();
        cau.setShader(new BitmapShader(caustic, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));
        cau.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SCREEN));
        cacheKey = -1;
        if (lastSea < 0) lastSea = s.r.sea;
    }

    private static void wave(float[] a, Random g, float base, float amp, float freq) {
        float p0 = g.nextFloat() * 6.28f, p1 = g.nextFloat() * 6.28f;
        for (int i = 0; i <= RN; i++) {
            float t = i / (float) RN;
            a[i] = base + amp * ((float) Math.sin(t * freq * 6.28f + p0) * 0.7f + (float) Math.sin(t * freq * 2.7f * 6.28f + p1) * 0.3f);
        }
    }

    /** 종이결 64×64 타일: 밝고 어두운 점이 섞인 옅은 잡음(알파만) */
    private static Bitmap makeGrain() {
        int n = 64;
        int[] px = new int[n * n];
        Random g = new Random(5);
        for (int i = 0; i < px.length; i++) {
            float v = (float) g.nextGaussian();
            int a = Math.min(30, (int) (Math.abs(v) * 10));
            px[i] = (a << 24) | (v > 0 ? 0xFFFFFF : 0x2A1E10);
        }
        Bitmap b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
        b.setPixels(px, 0, n, 0, 0, n, n);
        return b;
    }

    /** 가운데가 밝고 가장자리로 사라지는 부드러운 원(64×64) */
    private static Bitmap makeMote(int col) {
        int n = 64;
        int[] px = new int[n * n];
        for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) {
            float dx = (x + 0.5f) / n * 2 - 1, dy = (y + 0.5f) / n * 2 - 1, r = (float) Math.sqrt(dx * dx + dy * dy);
            float a = r >= 1 ? 0 : (1 - r) * (1 - r) * (0.6f + 0.4f * (1 - r));
            px[y * n + x] = ((int) (a * 255) << 24) | (col & 0xFFFFFF);
        }
        Bitmap b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
        b.setPixels(px, 0, n, 0, 0, n, n);
        return b;
    }

    /**
     * 종이 섬유 타일(192×192, 이음매 없음): 높이 = 잔결 + 세로·가로 섬유 + 은은한 구김(감싸 도는 값 노이즈),
     * 그 높이를 왼쪽 위에서 낮게 비춘 빛으로 음영(엠보스) → 회색 128 기준 요철만 남긴다. OVERLAY로 입힌다.
     */
    static Bitmap makePaper() {
        int n = 192;
        float[] hgt = new float[n * n];
        Random g = new Random(13);
        addNoise(hgt, n, g, 48, 48, 0.55f);   // 잔결
        addNoise(hgt, n, g, 96, 96, 0.30f);
        addNoise(hgt, n, g, 12, 96, 0.35f);   // 세로 섬유
        addNoise(hgt, n, g, 96, 12, 0.20f);   // 가로 섬유
        addNoise(hgt, n, g, 3, 3, 1.4f);      // 구김
        addNoise(hgt, n, g, 6, 6, 0.6f);
        int[] px = new int[n * n];
        float lx = -0.6f, ly = -0.6f;
        for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) {
            float dx = hgt[y * n + (x + 1) % n] - hgt[y * n + (x + n - 1) % n];
            float dy = hgt[((y + 1) % n) * n + x] - hgt[((y + n - 1) % n) * n + x];
            float v = -(dx * lx + dy * ly) * 6f;
            int c = Math.max(0, Math.min(255, (int) (128 + v * 128)));
            px[y * n + x] = 0xFF000000 | (c << 16) | (c << 8) | c;
        }
        Bitmap b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
        b.setPixels(px, 0, n, 0, 0, n, n);
        return b;
    }

    /** 감싸 도는 값 노이즈 한 겹을 더한다(가로 cx칸 × 세로 cy칸) */
    private static void addNoise(float[] out, int n, Random g, int cx, int cy, float amp) {
        float[] grid = new float[cx * cy];
        for (int i = 0; i < grid.length; i++) grid[i] = g.nextFloat() - 0.5f;
        for (int y = 0; y < n; y++) {
            float fy = y * cy / (float) n;
            int y0 = (int) fy, y1 = (y0 + 1) % cy;
            float ty = fy - y0; ty = ty * ty * (3 - 2 * ty);
            for (int x = 0; x < n; x++) {
                float fx = x * cx / (float) n;
                int x0 = (int) fx, x1 = (x0 + 1) % cx;
                float tx = fx - x0; tx = tx * tx * (3 - 2 * tx);
                float a = grid[y0 * cx + x0] + (grid[y0 * cx + x1] - grid[y0 * cx + x0]) * tx;
                float b = grid[y1 * cx + x0] + (grid[y1 * cx + x1] - grid[y1 * cx + x0]) * tx;
                out[y * n + x] += (a + (b - a) * ty) * amp / 10f;
            }
        }
    }

    /**
     * 물감 번짐 타일(128×128, 이음매 없음): 큰 얼룩과 작은 얼룩을 겹친 값 노이즈.
     * 종이 한 장마다 위치를 엇갈려 덮으면 단색 대신 손으로 물들인 색종이처럼 보인다.
     */
    private static Bitmap makeDye() {
        int n = 128;
        float[] v = new float[n * n];
        Random g = new Random(31);
        for (int oct = 0, cells = 3; oct < 4; oct++, cells *= 2) {
            float[] grid = new float[cells * cells];
            for (int i = 0; i < grid.length; i++) grid[i] = g.nextFloat();
            float amp = 1f / (1 << oct);
            for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) {
                float fx = x * cells / (float) n, fy = y * cells / (float) n;
                int x0 = (int) fx, y0 = (int) fy, x1 = (x0 + 1) % cells, y1 = (y0 + 1) % cells;
                float tx = fx - x0, ty = fy - y0;
                tx = tx * tx * (3 - 2 * tx); ty = ty * ty * (3 - 2 * ty);
                float a = grid[y0 * cells + x0] + (grid[y0 * cells + x1] - grid[y0 * cells + x0]) * tx;
                float b = grid[y1 * cells + x0] + (grid[y1 * cells + x1] - grid[y1 * cells + x0]) * tx;
                v[y * n + x] += (a + (b - a) * ty) * amp;
            }
        }
        int[] px = new int[n * n];
        for (int i = 0; i < px.length; i++) {
            float k = v[i] / 1.875f - 0.5f;             // -0.5~0.5
            int a = (int) (Math.min(1, Math.abs(k) * 2.2f) * 46);
            px[i] = (a << 24) | (k > 0 ? 0xFFFFFF : 0x1A1030);
        }
        Bitmap b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
        b.setPixels(px, 0, n, 0, 0, n, n);
        return b;
    }

    /**
     * 빛 그물 타일(160×160, 이음매 없음): 감싸 도는 보로노이에서 가장 가까운 두 점 거리 차(F2−F1)가
     * 작은 곳 = 칸 경계를 밝게. 물결이 빛을 모아 바닥에 그리는 무늬와 닮았다.
     */
    private static Bitmap makeCaustic() {
        int n = 160, cells = 5;
        Random g = new Random(77);
        float[] cx = new float[cells * cells], cy = new float[cells * cells];
        for (int i = 0; i < cx.length; i++) { cx[i] = (i % cells + 0.15f + g.nextFloat() * 0.7f) / cells; cy[i] = (i / cells + 0.15f + g.nextFloat() * 0.7f) / cells; }
        int[] px = new int[n * n];
        for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) {
            float u = x / (float) n, v = y / (float) n, f1 = 9, f2 = 9;
            for (int i = 0; i < cx.length; i++) for (int oy = -1; oy <= 1; oy++) for (int ox = -1; ox <= 1; ox++) {
                float dx = cx[i] + ox - u, dy = cy[i] + oy - v, dd = (float) Math.sqrt(dx * dx + dy * dy);
                if (dd < f1) { f2 = f1; f1 = dd; } else if (dd < f2) f2 = dd;
            }
            float e = (f2 - f1) * cells;                 // 경계에서 0
            float k = Math.max(0, 1 - e / 0.15f);
            k = k * k * (3 - 2 * k);
            int a = (int) (k * 255);
            px[y * n + x] = (a << 24) | 0xFFFFFF;
        }
        Bitmap b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
        b.setPixels(px, 0, n, 0, 0, n, n);
        return b;
    }

    /** 바닥·거북 위 일렁이는 물빛: 두 겹을 서로 다른 크기·방향으로 천천히 흘려 겹친 곳이 반짝인다(밝은 낮일수록 진하게) */
    void caustics(Canvas c, float l) {
        if (s.r.sea == 2) return;
        int w = s.w, h = s.h;
        float t = (float) s.t, d = s.d, top = h * 0.66f;
        float a = (0.07f + 0.12f * l);
        for (int band = 0; band < 3; band++) {           // 위쪽 가장자리는 옅게 사라지게
            float y0 = top + band * h * 0.03f, y1 = band == 2 ? h : top + (band + 1) * h * 0.03f;
            for (int k = 0; k < 2; k++) {
                c.save();
                c.clipRect(0, y0, w, y1);
                float sc = (k == 0 ? 1.0f : 1.37f) * 1.6f * d;
                c.translate((k == 0 ? t * 9 : -t * 6) * d + (0.5f - s.xOff) * w * 0.2f, (k == 0 ? t * 4 : t * 7) * d);
                c.scale(sc, sc * 0.55f);                 // 바닥에 비스듬히 누운 모양
                cau.setAlpha((int) (255 * a * (band + 1) / 3f));
                c.drawRect(-w, -h, w * 2, h * 2, cau);
                c.restore();
            }
        }
    }

    // ───────────────────────────────── 바다 종이 층

    /** 몽환 톤: 라벤더 쪽으로 살짝, 조금 밝게 */
    static int dream(int col, float k) { return Poly.shade(Poly.mix(col, 0xFFC9B8F0, 0.12f * k), 1f + 0.04f * k); }

    private int waterTop() { return Poly.mix(dream(s.pal(0), 1), 0xFFFFF4F2, 0.14f); }
    private int waterMid() { return dream(s.pal(1), 1); }
    private int waterBot() { return dream(s.pal(2), 0.8f); }

    void background(Canvas c, float l) {
        int w = s.w, h = s.h, sea = s.r.sea;
        float t = (float) s.t, px = 0.5f - s.xOff;
        ensureCache(l);
        blit(c, back, px * w * 0.06f);
        // 빛줄기: 가장자리가 흐린 반투명 종이 띠(겹친 세 장)
        float ray = (sea == 2 ? 0.03f : 0.07f) * (0.3f + 0.7f * l);
        for (int i = 0; i < 4; i++) {
            float sway = (float) Math.sin(t * 0.12 + i * 1.7) * w * 0.04f, pulse = 0.75f + 0.25f * (float) Math.sin(t * 0.21 + i * 2.3);
            float x0 = w * (0.08f + i * 0.25f) + sway;
            for (int k = 0; k < 3; k++) {
                float top = w * (0.02f + (i % 2) * 0.015f) * (1 + k * 0.9f), bot = top * 1.8f;
                Poly.quad(c, p, x0 - top, -10, x0 + top, -10, x0 + bot + w * 0.22f, h * 0.82f, x0 - bot + w * 0.22f, h * 0.82f,
                        Poly.alpha(0xFFFFF8EA, ray * pulse * (i % 2 == 0 ? 1 : 0.65f) * (k == 0 ? 0.9f : 0.45f)));
            }
        }
        if (sea == 3) aurora(c, l, t);
        if (sea == 0 || sea == 1) {
            int n = sea == 1 ? kelpX.length : 5;
            int col = dream(sea == 1 ? Poly.mix(0xFF4E8F6A, s.pal(1), 0.4f) : Poly.mix(0xFF5FB39A, s.pal(1), 0.5f), 1);
            for (int i = 0; i < n; i++) {
                float bx = (kelpX[i] + px * 0.12f) * w, hh = (sea == 1 ? kelpH[i] : kelpH[i] * 0.45f) * h;
                ribbon(c, bx, mid[Math.min(RN, Math.max(0, (int) (kelpX[i] * RN)))] * h + 6 * s.d, hh, (sea == 1 ? 9 : 7) * s.d, col, i, t);
            }
        }
        s.drawDots(c, l);
        blit(c, front, px * w * 0.2f);
    }

    private void blit(Canvas c, Bitmap b, float shift) {
        c.save();
        c.translate(-s.w * PAD + shift, 0);
        c.scale(1 / K, 1 / K);
        c.drawBitmap(b, 0, 0, bmp);
        c.restore();
    }

    /** 물빛·시각·바다가 바뀔 때만 배경 두 장을 다시 그린다(평소엔 그림 두 장만 붙임 → 배터리 절약) */
    private void ensureCache(float l) {
        int w = s.w, h = s.h;
        int cw = Math.max(1, (int) (w * (1 + PAD * 2) * K)), ch = Math.max(1, (int) (h * K));
        int key = ((s.r.sea * 100 + (int) (s.hour() * 4)) * 2 + (s.locked ? 1 : 0));
        if (back != null && back.getWidth() == cw && back.getHeight() == ch && key == cacheKey) return;
        cacheKey = key;
        sheetNo = 0;
        if (back == null || back.getWidth() != cw || back.getHeight() != ch) {
            back = Bitmap.createBitmap(cw, ch, Bitmap.Config.ARGB_8888);
            front = Bitmap.createBitmap(cw, ch, Bitmap.Config.ARGB_8888);
        }
        int sea = s.r.sea;
        // ── 뒤: 물 그라데이션 + 위에서 번지는 빛 + 아래 분홍 노을빛 + 먼 바위 층
        Canvas bc = new Canvas(back);
        bc.scale(K, K);
        bc.translate(w * PAD, 0);
        water.setShader(new LinearGradient(0, 0, 0, h, new int[]{waterTop(), waterMid(), waterBot()}, new float[]{0, 0.5f, 1}, Shader.TileMode.CLAMP));
        bc.drawRect(-w * PAD, 0, w * (1 + PAD), h, water);
        Paint gp = new Paint(Paint.ANTI_ALIAS_FLAG);
        gp.setShader(new RadialGradient(w * 0.3f, -h * 0.05f, h * 0.55f, new int[]{Poly.alpha(0xFFFFF6EA, 0.18f + 0.30f * l), 0x00FFF6EA}, null, Shader.TileMode.CLAMP));
        bc.drawRect(-w * PAD, 0, w * (1 + PAD), h, gp);
        gp.setShader(new RadialGradient(w * 0.85f, h * 0.55f, w * 0.7f, new int[]{Poly.alpha(0xFFF6B8D0, 0.10f + 0.12f * s.blush()), 0x00F6B8D0}, null, Shader.TileMode.CLAMP));
        bc.drawRect(-w * PAD, 0, w * (1 + PAD), h, gp);
        // 먼 층은 아주 작게 그려 늘려 붙여 초점이 나간 것처럼(미니어처 사진의 얕은 심도)
        float kf = 0.16f;
        Bitmap tmp = Bitmap.createBitmap(Math.max(1, (int) (w * (1 + PAD * 2) * kf)), Math.max(1, (int) (h * kf)), Bitmap.Config.ARGB_8888);
        Canvas tc = new Canvas(tmp);
        tc.scale(kf, kf);
        tc.translate(w * PAD, 0);
        noFiber = true;
        softLayer(tc, far, Poly.mix(dream(s.pal(3), 1), waterMid(), 0.5f), 3);
        noFiber = false;
        bc.save();
        bc.translate(-w * PAD, 0);
        bc.scale(1 / kf, 1 / kf);
        bc.drawBitmap(tmp, 0, 0, bmp);
        bc.restore();
        if (sea == 2) {
            Random g = new Random(9);
            for (int i = 0; i < 5; i++) {
                float bx = g.nextFloat() * w * 1.2f - w * 0.1f, hh = h * (0.12f + g.nextFloat() * 0.16f), bw = (18 + g.nextFloat() * 18) * s.d;
                float gy = h * 0.7f;
                int col = Poly.mix(0xFF2A2F66, s.pal(1), 0.35f);
                path.rewind();
                path.moveTo(bx - bw, gy);
                path.quadTo(bx - bw * 0.2f, gy - hh * 0.6f, bx, gy - hh);
                path.quadTo(bx + bw * 0.25f, gy - hh * 0.5f, bx + bw, gy);
                path.close();
                softSheet(bc, col, 3, gy - hh);
            }
        }
        bc.drawRect(-w * PAD, 0, w * (1 + PAD), h, grain);
        // ── 앞: 가까운 층 둘 + 모래(투명 바탕), 종이결은 종이 위에만
        front.eraseColor(0);
        Canvas fc = new Canvas(front);
        fc.scale(K, K);
        fc.translate(w * PAD, 0);
        softLayer(fc, mid, Poly.mix(dream(s.pal(4), 1), waterMid(), 0.32f), 4);
        softLayer(fc, near, Poly.mix(dream(s.pal(4), 1), waterBot(), 0.14f), 5);
        softLayer(fc, sand, dream(s.pal(5), 0.5f), 6);
        edge(sand, 0, 0.035f);
        p.setColor(Poly.alpha(Poly.shade(s.pal(5), 0.9f), 0.5f));
        fc.drawPath(path, p);
        fc.drawRect(-w * PAD, 0, w * (1 + PAD), h, atop);
    }

    private void softLayer(Canvas c, float[] a, int col, float shadowDp) {
        edge(a, 0, 0);
        float top = 1;
        for (float v : a) top = Math.min(top, v);
        softSheet(c, col, shadowDp, top * s.h);
    }

    /** 부드러운 종이 한 장: 번지는 그림자(겹친 다섯 장) → 위 밝고 아래 어두운 면 → 가장자리 빛 */
    private void softSheet(Canvas c, int col, float shadowDp, float topY) {
        for (int i = 5; i >= 1; i--) {
            c.save();
            c.translate(0, shadowDp * s.d * i * 0.42f);
            p.setColor(0x0E061224);
            c.drawPath(path, p);
            c.restore();
        }
        // 종이 두께: 잘린 단면(흰 속지)이 위 가장자리에 가늘게 보이게
        c.save();
        c.translate(0, -1.8f * s.d);
        p.setColor(Poly.mix(Poly.shade(col, 1.45f), 0xFFFFFBF2, 0.5f));
        c.drawPath(path, p);
        c.restore();
        Paint f = new Paint(Paint.ANTI_ALIAS_FLAG);
        f.setShader(new LinearGradient(0, topY, 0, topY + s.h * 0.2f, Poly.shade(col, 1.08f), Poly.shade(col, 0.9f), Shader.TileMode.CLAMP));
        c.drawPath(path, f);
        // 물감 번짐 + 종이 섬유: 이 종이 안에만, 장마다 위치를 엇갈려
        sheetNo++;
        c.save();
        c.clipPath(path);
        c.translate(sheetNo * 173f * s.d, sheetNo * 97f * s.d);
        c.scale(2.4f * s.d, 2.4f * s.d);
        c.drawRect(-2000, -2000, 2000, 2000, dye);
        c.restore();
        if (paperTile != null && !noFiber) {
            c.save();
            c.clipPath(path);
            c.translate(sheetNo * 211f, sheetNo * 131f);
            c.scale(1.6f * s.d, 1.6f * s.d);
            c.drawRect(-4000, -4000, 4000, 4000, fiber);
            c.restore();
        }
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.0f * s.d);
        p.setColor(Poly.alpha(Poly.shade(col, 0.7f), 0.35f));
        c.drawPath(path, p);
        p.setStyle(Paint.Style.FILL);
    }

    /**
     * 화면 맨 앞, 초점이 나간 큰 다시마 잎 한 장(왼쪽 아래 가장자리). 작은 그림을 크게 늘려 흐리게 → 미니어처 디오라마를 들여다보는 느낌.
     * 물고기보다 앞, 패럴랙스가 가장 크다.
     */
    void foregroundBlur(Canvas c, float l) {
        int w = s.w, h = s.h;
        float k = 0.08f;
        if (fgLeaf == null) {
            fgLeaf = Bitmap.createBitmap(Math.max(1, (int) (w * 0.5f * k)), Math.max(1, (int) (h * 0.5f * k)), Bitmap.Config.ARGB_8888);
            Canvas lc = new Canvas(fgLeaf);
            lc.scale(k, k);
            Path lp = new Path();
            float bw = w * 0.5f, bh = h * 0.5f;
            lp.moveTo(-bw * 0.1f, bh);
            lp.quadTo(bw * 0.15f, bh * 0.45f, bw * 0.05f, bh * 0.02f);
            lp.quadTo(bw * 0.42f, bh * 0.4f, bw * 0.34f, bh);
            lp.close();
            Paint lpnt = new Paint(Paint.ANTI_ALIAS_FLAG);
            lpnt.setColor(0xFF2F6E62);
            lc.drawPath(lp, lpnt);
            lp.reset();
            lp.moveTo(bw * 0.2f, bh);
            lp.quadTo(bw * 0.5f, bh * 0.62f, bw * 0.62f, bh * 0.38f);
            lp.quadTo(bw * 0.58f, bh * 0.75f, bw * 0.48f, bh);
            lp.close();
            lpnt.setColor(0xFF3E8273);
            lc.drawPath(lp, lpnt);
        }
        float sway = (float) Math.sin(s.t * 0.25) * 6 * s.d;
        c.save();
        c.translate(-w * 0.06f + (0.5f - s.xOff) * w * 0.45f + sway, h * 0.55f);
        c.scale(1 / k, 1 / k);
        bmp.setAlpha((int) (255 * (0.42f + 0.2f * l)));
        c.drawBitmap(fgLeaf, 0, 0, bmp);
        bmp.setAlpha(255);
        c.restore();
    }

    /** 몽환 빛 알갱이: 아주 천천히 떠오르며 깜빡이는 큰 보케(물고기 앞) */
    void motes(Canvas c, float l) {
        int w = s.w, h = s.h;
        float t = (float) s.t, a0 = 0.35f + 0.65f * (s.r.sea == 2 ? 1 : 1 - l * 0.5f);
        for (int i = 0; i < mx.length; i++) {
            float y = ((my[i] - t * mv[i]) % 1 + 1) % 1;
            float x = mx[i] * w + (float) Math.sin(t * 0.15 + mp[i]) * 24 * s.d + (0.5f - s.xOff) * w * 0.3f;
            float r = ms[i] * s.d * (0.85f + 0.15f * (float) Math.sin(t * 0.3 + mp[i]));
            float tw = 0.5f + 0.5f * (float) Math.sin(t * 0.5 + mp[i] * 3);
            float edgeFade = Math.min(1, Math.min(y, 1 - y) * 6);
            bmp.setAlpha((int) (255 * a0 * (0.16f + 0.24f * tw) * edgeFade));
            moteDst.set(x - r, y * h * 0.9f - r, x + r, y * h * 0.9f + r);
            c.drawBitmap(mote[i % 3], moteSrc, moteDst, bmp);
        }
        bmp.setAlpha(255);
    }

    /** 바다 앞쪽 마지막 모래 종이 (거북 앞) */
    void foreground(Canvas c) {
        float px = (0.5f - s.xOff) * s.w * 0.26f;
        edge(lip, px, 0);
        for (int i = 3; i >= 1; i--) {
            c.save();
            c.translate(0, -2.2f * s.d * i);
            p.setColor(0x12061224);
            c.drawPath(path, p);
            c.restore();
        }
        p.setColor(dream(s.pal(6), 0.5f));
        c.drawPath(path, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.6f * s.d);
        p.setColor(Poly.alpha(Poly.shade(s.pal(6), 1.2f), 0.6f));
        c.drawPath(path, p);
        p.setStyle(Paint.Style.FILL);
    }

    private void edge(float[] a, float shift, float down) {
        int w = s.w, h = s.h;
        float W = w * 1.4f, x0 = -w * 0.2f + shift;
        path.rewind();
        path.moveTo(x0, h * 1.05f);
        path.lineTo(x0, (a[0] + down) * h);
        for (int i = 1; i <= RN; i++) {
            float xa = x0 + W * (i - 1) / RN, xb = x0 + W * i / RN;
            float ya = (a[i - 1] + down) * h, yb = (a[i] + down) * h;
            path.quadTo(xa, ya, (xa + xb) / 2, (ya + yb) / 2);
        }
        path.lineTo(x0 + W, (a[RN] + down) * h);
        path.lineTo(x0 + W, h * 1.05f);
        path.close();
    }

    /** path를 종이 한 장으로: 그림자 → 면 */
    private void sheet(Canvas c, int col, float shadowDp) {
        c.save();
        c.translate(0, shadowDp * s.d);
        p.setColor(SHADOW);
        c.drawPath(path, p);
        c.restore();
        p.setColor(col);
        c.drawPath(path, p);
    }

    /** 다시마·해초: 끝이 둥근 종이 리본, 가운데 접힌 선 */
    private void ribbon(Canvas c, float bx, float by, float hh, float bw, int col, int seed, float t) {
        int seg = 7;
        path.rewind();
        float lx = bx - bw, rx = bx + bw;
        path.moveTo(lx, by);
        for (int k = 1; k <= seg; k++) {
            float f = k / (float) seg;
            float x = bx + (float) Math.sin(t * 0.7 + seed + k * 0.6) * 9 * s.d * f * 2 - bw * (1 - f * 0.6f);
            path.lineTo(x, by - hh * f);
        }
        for (int k = seg; k >= 1; k--) {
            float f = k / (float) seg;
            float x = bx + (float) Math.sin(t * 0.7 + seed + k * 0.6) * 9 * s.d * f * 2 + bw * (1 - f * 0.6f) * (k == seg ? 0.2f : 1);
            path.lineTo(x, by - hh * f);
        }
        path.lineTo(rx, by);
        path.close();
        sheet(c, col, 2.5f);
        c.save();
        c.clipRect(bx - bw * 4, by - hh * 1.1f, bx + (float) Math.sin(t * 0.7 + seed) * 4 * s.d, by);
        p.setColor(Poly.shade(col, 1.1f));
        c.drawPath(path, p);
        c.restore();
    }

    private void aurora(Canvas c, float l, float t) {
        if (l >= 0.6f) return;
        float a = (0.6f - l) / 0.6f;
        int w = s.w, h = s.h;
        for (int b = 0; b < 3; b++) {
            int col = b == 1 ? 0xFFF6A6B8 : 0xFF9FE3CF;
            path.rewind();
            for (int i = 0; i <= 10; i++) {
                float x = w * i / 10f, y = h * (0.08f + b * 0.05f) + (float) Math.sin(t * 0.3 + i * 0.8 + b) * h * 0.025f;
                if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
            }
            for (int i = 10; i >= 0; i--) {
                float x = w * i / 10f, y = h * (0.14f + b * 0.05f) + (float) Math.sin(t * 0.3 + i * 0.8 + b) * h * 0.025f;
                path.lineTo(x, y);
            }
            path.close();
            p.setColor(Poly.alpha(col, 0.13f * a));
            c.drawPath(path, p);
        }
    }

    // ───────────────────────────────── 거북

    void turtle(Canvas c, float l) {
        float cx = s.turtleX(), by = s.turtleY(), S = s.shellW(), t = (float) s.t, d = s.d;
        float breath = 1 + (float) Math.sin(t * 0.6) * 0.012f;
        boolean awake = s.r.awake();
        int shell = 0xFF7FC4AE, skin = 0xFFA6D9C4, rim = 0xFFF0E2C0;
        if (s.r.sea == 2) { shell = 0xFF6E8FC8; skin = 0xFF9DB4E0; rim = 0xFFDDE4FF; }
        float dim = 0.55f + 0.45f * l;
        shell = Poly.shade(shell, dim); skin = Poly.shade(skin, dim); rim = Poly.shade(rim, dim);
        float rx = S * 0.5f, ry = S * 0.36f, sy = by - S * 0.02f;
        float hb = awake ? (float) Math.sin(t * 1.2) * S * 0.015f : 0;
        float fw = awake ? (float) Math.sin(t * 2) * S * 0.02f : 0;

        // 머리·다리를 한 장씩 (그림자 → 면)
        for (int pass = 0; pass < 2; pass++) {
            c.save();
            if (pass == 0) c.translate(4 * d, 8 * d);
            int sk = pass == 0 ? SHADOW : skin;
            // 뒷다리
            path.rewind();
            path.moveTo(cx - S * 0.38f, by - S * 0.03f);
            path.quadTo(cx - S * 0.62f, by + S * 0.01f, cx - S * 0.6f, by + S * 0.06f);
            path.quadTo(cx - S * 0.45f, by + S * 0.07f, cx - S * 0.28f, by + S * 0.04f);
            path.close();
            p.setColor(pass == 0 ? SHADOW : Poly.shade(skin, 0.9f));
            c.drawPath(path, p);
            // 앞다리
            path.rewind();
            path.moveTo(cx + S * 0.22f, by - S * 0.03f);
            path.quadTo(cx + S * 0.5f, by + S * 0.0f + fw, cx + S * 0.55f, by + S * 0.07f + fw);
            path.quadTo(cx + S * 0.38f, by + S * 0.08f, cx + S * 0.16f, by + S * 0.05f);
            path.close();
            p.setColor(sk);
            c.drawPath(path, p);
            // 목·머리: 둥근 종이
            float hx = cx + S * 0.6f, hy = by - S * 0.08f + hb, hw = S * 0.14f, hh = S * 0.095f;
            path.rewind();
            path.moveTo(cx + S * 0.36f, by - S * 0.13f);
            path.quadTo(hx - hw * 0.6f, hy - hh * 1.1f, hx, hy - hh);
            path.quadTo(hx + hw * 1.15f, hy - hh * 0.9f, hx + hw, hy + hh * 0.2f);
            path.quadTo(hx + hw * 0.6f, hy + hh * 1.1f, hx - hw * 0.2f, hy + hh);
            path.quadTo(cx + S * 0.45f, by + S * 0.01f, cx + S * 0.38f, by);
            path.close();
            p.setColor(sk);
            c.drawPath(path, p);
            if (pass == 1) {
                // 머리 윗면 접힌 밝은 면
                c.save();
                c.clipRect(cx, hy - hh * 2, cx + S * 2, hy - hh * 0.15f);
                p.setColor(Poly.shade(skin, 1.08f));
                c.drawPath(path, p);
                c.restore();
                float ex = hx + hw * 0.35f, ey = hy - hh * 0.25f;
                p.setColor(0xFF2A2D44);
                if (awake) {
                    p.setColor(0xFFFFF4DE);
                    c.drawCircle(ex, ey, S * 0.022f, p);
                    p.setColor(0xFF22233A);
                    c.drawCircle(ex, ey, S * 0.015f, p);
                    p.setColor(0xFFFFFFFF);
                    c.drawCircle(ex + S * 0.005f, ey - S * 0.006f, S * 0.005f, p);
                } else {
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeCap(Paint.Cap.ROUND);
                    p.setStrokeWidth(Math.max(1.2f, S * 0.009f));
                    c.drawArc(ex - S * 0.022f, ey - S * 0.012f, ex + S * 0.022f, ey + S * 0.014f, 20, 140, false, p);
                    p.setStyle(Paint.Style.FILL);
                    p.setStrokeCap(Paint.Cap.BUTT);
                }
                p.setColor(0x66F48FA8);
                c.drawCircle(ex + S * 0.005f, ey + S * 0.035f, S * 0.018f, p);
            }
            c.restore();
        }

        // 등딱지: 반달 종이 + 그림자
        c.save();
        c.translate(cx, sy);
        c.scale(1, breath);
        domePath(rx, ry, 1f);
        c.save();
        c.translate(4 * d, 9 * d);
        p.setColor(SHADOW);
        c.drawPath(path, p);
        c.restore();
        p.setColor(shell);
        c.drawPath(path, p);
        // 조각 무늬판: 안쪽 3장 + 바깥 6장, 왼쪽 위가 밝은 접힌 종이
        for (int ring = 0; ring < 2; ring++) {
            float r0 = ring == 0 ? 0 : 0.5f, r1 = ring == 0 ? 0.5f : 0.88f;
            int n = ring == 0 ? 3 : 6;
            for (int i = 0; i < n; i++) {
                double a0 = Math.PI * i / n, a1 = Math.PI * (i + 1) / n, am = (a0 + a1) / 2;
                path.rewind();
                for (int k = 0; k <= 5; k++) {
                    double a = a0 + (a1 - a0) * k / 5;
                    float x = (float) Math.cos(Math.PI - a) * rx * r1, y = -(float) Math.pow(Math.sin(a), 0.85) * ry * r1 * 0.95f;
                    if (k == 0) path.moveTo(x, y); else path.lineTo(x, y);
                }
                if (r0 == 0) path.lineTo(0, -ry * 0.04f);
                else for (int k = 5; k >= 0; k--) {
                    double a = a0 + (a1 - a0) * k / 5;
                    path.lineTo((float) Math.cos(Math.PI - a) * rx * r0, -(float) Math.pow(Math.sin(a), 0.85) * ry * r0 * 0.95f);
                }
                path.close();
                float f = 1.09f - 0.06f * ((i + ring) % 2) - (Math.cos(Math.PI - am) > 0 ? 0.07f : 0);
                p.setColor(Poly.shade(ring == 1 ? Poly.mix(shell, 0xFF9FE3CF, 0.25f) : shell, f));
                c.drawPath(path, p);
            }
        }
        // 가장자리 크림 띠
        path.rewind();
        path.moveTo(-rx, 0);
        path.lineTo(rx, 0);
        path.quadTo(rx * 0.98f, ry * 0.13f, rx * 0.9f, ry * 0.14f);
        path.lineTo(-rx * 0.9f, ry * 0.14f);
        path.quadTo(-rx * 0.98f, ry * 0.13f, -rx, 0);
        path.close();
        p.setColor(rim);
        c.drawPath(path, p);
        c.restore();
        reef(c, cx, sy, rx, ry * breath, l);
    }

    private void domePath(float rx, float ry, float k) {
        path.rewind();
        path.moveTo(-rx * k, 0);
        for (int i = 1; i <= 20; i++) {
            double a = Math.PI * i / 20;
            path.lineTo(-(float) Math.cos(a) * rx * k, -(float) Math.pow(Math.sin(a), 0.85) * ry * k * 0.95f);
        }
        path.close();
    }

    private float shellTop(float fx, float rx, float ry) {
        double a = Math.acos(Math.max(-1, Math.min(1, -fx)));
        return -(float) Math.pow(Math.sin(a), 0.85) * ry * 0.95f;
    }

    // ───────────────────────────────── 등 위 산호(종이 공예)

    private void reef(Canvas c, float cx, float cy, float rx, float ry, float l) {
        int st = s.r.stage;
        float dim = 0.6f + 0.4f * l, d = s.d, t = (float) s.t;
        pebble(c, cx - rx * 0.35f, cy + shellTop(-0.35f, rx, ry) + d, 6 * d, Poly.shade(0xFFC9BFD6, dim));
        pebble(c, cx + rx * 0.5f, cy + shellTop(0.5f, rx, ry) + d, 5 * d, Poly.shade(0xFFBFD0D6, dim));
        float u = Math.min(rx, 140 * d) / (100 * d);
        if (st >= 1) {
            coral(c, cx - rx * 0.55f, cy + shellTop(-0.55f, rx, ry) + 2 * d, 26 * d * u, Poly.shade(0xFFF6A6B8, dim), 1, 2);
            coral(c, cx + rx * 0.15f, cy + shellTop(0.15f, rx, ry) + 2 * d, 22 * d * u, Poly.shade(0xFFFFB38A, dim), 2, 2);
            coral(c, cx + rx * 0.62f, cy + shellTop(0.62f, rx, ry) + 2 * d, 18 * d * u, Poly.shade(0xFFB9A7E8, dim), 3, 2);
        }
        if (st >= 2) {
            fan(c, cx - rx * 0.2f, cy + shellTop(-0.2f, rx, ry) + 2 * d, 40 * d * u, Poly.shade(0xFFB9A7E8, dim));
            anemone(c, cx + rx * 0.38f, cy + shellTop(0.38f, rx, ry) + 2 * d, 14 * d * u, Poly.shade(0xFF9FE3CF, dim), 0xFFF6A6B8);
            anemone(c, cx - rx * 0.72f, cy + shellTop(-0.72f, rx, ry) + 2 * d, 11 * d * u, Poly.shade(0xFFFFE08A, dim), 0xFFFFB38A);
        }
        if (st >= 3) {
            coral(c, cx - rx * 0.05f, cy + shellTop(-0.05f, rx, ry) + 2 * d, 52 * d * u, Poly.shade(0xFFFFB38A, dim), 4, 3);
            ribbon(c, cx + rx * 0.5f, cy + shellTop(0.5f, rx, ry) + 2 * d, 60 * d * u, 3.5f * d * u, Poly.shade(0xFF6FBF8E, dim), 5, t);
            star(c, cx - rx * 0.45f, cy + shellTop(-0.45f, rx, ry) + d, 9 * d * u, Poly.shade(0xFFFFC857, dim));
        }
        if (st >= 4) {
            // 진주 등불 산호: 종이 줄기 + 크림 종이 등
            float x = cx + rx * 0.28f, y = cy + shellTop(0.28f, rx, ry) + 2 * d, hh = 70 * d * u;
            float sw = (float) Math.sin(t * 0.6) * 3 * d;
            strip(c, x, y, x + sw, y - hh, 2.5f * d, Poly.shade(0xFFB9A7E8, dim));
            float pulse = 0.75f + 0.25f * (float) Math.sin(t * 1.4);
            for (int i = 4; i >= 1; i--) {
                p.setColor(Poly.alpha(0xFFFFF4DE, 0.10f * pulse));
                c.drawCircle(x + sw, y - hh, (8 + i * 9) * d * u, p);
            }
            pebble(c, x + sw, y - hh, 8 * d * u, 0xFFFFF8EC);
            for (int i = 0; i < 3; i++) {
                double a = t * 0.8 + i * 2.1;
                p.setColor(Poly.alpha(0xFFFFE08A, 0.9f));
                c.drawCircle(x + sw + (float) Math.cos(a) * 20 * d * u, y - hh + (float) Math.sin(a) * 9 * d * u, 2 * d, p);
            }
        }
        if (s.r.awake()) {
            for (int i = 0; i < 6; i++) {
                double a = t * 0.5 + i * 1.05;
                p.setColor(Poly.alpha(SPARK[i], 0.8f));
                c.drawCircle(cx + (float) Math.cos(a) * rx * 0.9f, cy - ry * 0.6f + (float) Math.sin(a) * ry * 0.5f, 2.5f * d, p);
            }
        }
        if (s.r.decor[7]) anemone(c, cx - rx * 0.88f, cy + shellTop(-0.88f, rx, ry) + 3 * d, 12 * d, 0xFF7FF3FF, 0xFFFFFFFF);
    }

    private static final int[] SPARK = {0xFFF6A6B8, 0xFFFFE08A, 0xFF9FE3CF, 0xFFB9A7E8, 0xFF7FF3FF, 0xFFFFB38A};

    /** 종이 띠 한 줄: 그림자 → 면(한쪽이 어두운 접힌 면) */
    private void strip(Canvas c, float x0, float y0, float x1, float y1, float wid, int col) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(wid * 2);
        p.setColor(SHADOW);
        c.drawLine(x0 + 2 * s.d, y0 + 4 * s.d, x1 + 2 * s.d, y1 + 4 * s.d, p);
        p.setColor(col);
        c.drawLine(x0, y0, x1, y1, p);
        p.setStrokeWidth(wid * 0.9f);
        p.setColor(Poly.shade(col, 0.88f));
        c.drawLine(x0 + wid * 0.5f, y0, x1 + wid * 0.5f, y1, p);
        p.setStyle(Paint.Style.FILL);
        p.setStrokeCap(Paint.Cap.BUTT);
    }

    private void coral(Canvas c, float x, float y, float hh, int col, int seed, int depth) {
        float sway = (float) Math.sin(s.t * 0.8 + seed) * 0.06f;
        branch(c, x, y, -1.5708f + sway, hh, hh * 0.12f, col, depth, seed);
    }

    private void branch(Canvas c, float x, float y, float ang, float len, float wid, int col, int depth, int seed) {
        float ex = x + (float) Math.cos(ang) * len, ey = y + (float) Math.sin(ang) * len;
        strip(c, x, y, ex, ey, wid, col);
        if (depth <= 0) {
            p.setColor(Poly.shade(col, 1.15f));
            c.drawCircle(ex, ey, wid * 1.4f, p);
            return;
        }
        float spread = 0.55f + (seed % 3) * 0.08f;
        branch(c, ex, ey, ang - spread, len * 0.68f, wid * 0.75f, col, depth - 1, seed + 1);
        branch(c, ex, ey, ang + spread * 0.8f, len * 0.6f, wid * 0.75f, col, depth - 1, seed + 2);
    }

    /** 부채 산호: 반달 종이에 주름 선 */
    private void fan(Canvas c, float x, float y, float r, int col) {
        float sway = (float) Math.sin(s.t * 0.5) * 3f;
        c.save();
        c.translate(2 * s.d, 4 * s.d);
        p.setColor(SHADOW);
        c.drawArc(x - r, y - r, x + r, y + r, 210 + sway, 120, true, p);
        c.restore();
        int n = 6;
        for (int i = 0; i < n; i++) {
            p.setColor(Poly.shade(col, i % 2 == 0 ? 1.08f : 0.92f));
            c.drawArc(x - r, y - r, x + r, y + r, 210 + sway + 120f * i / n, 120f / n + 0.5f, true, p);
        }
    }

    private void anemone(Canvas c, float x, float y, float sz, int col, int tip) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1.5f, sz * 0.24f));
        p.setStrokeCap(Paint.Cap.ROUND);
        for (int i = 0; i < 7; i++) {
            float a = -2.6f + i * 0.35f + (float) Math.sin(s.t * 1.1 + i) * 0.12f;
            float ex = x + (float) Math.cos(a) * sz * 1.4f, ey = y + (float) Math.sin(a) * sz * 1.4f;
            p.setColor(i % 2 == 0 ? col : Poly.shade(col, 0.9f));
            c.drawLine(x, y - sz * 0.2f, ex, ey, p);
        }
        p.setStyle(Paint.Style.FILL);
        p.setStrokeCap(Paint.Cap.BUTT);
        for (int i = 0; i < 7; i++) {
            float a = -2.6f + i * 0.35f + (float) Math.sin(s.t * 1.1 + i) * 0.12f;
            p.setColor(tip);
            c.drawCircle(x + (float) Math.cos(a) * sz * 1.4f, y + (float) Math.sin(a) * sz * 1.4f, sz * 0.16f, p);
        }
        p.setColor(Poly.shade(col, 0.8f));
        c.drawArc(x - sz * 0.5f, y - sz * 0.45f, x + sz * 0.5f, y + sz * 0.45f, 180, 180, true, p);
    }

    private void star(Canvas c, float x, float y, float sz, int col) {
        for (int i = 0; i < 5; i++) {
            double a = -Math.PI / 2 + Math.PI * 2 * i / 5, b1 = a - Math.PI / 5, b2 = a + Math.PI / 5;
            float tx = x + (float) Math.cos(a) * sz, ty = y + (float) Math.sin(a) * sz * 0.7f;
            float l1x = x + (float) Math.cos(b1) * sz * 0.4f, l1y = y + (float) Math.sin(b1) * sz * 0.28f;
            float l2x = x + (float) Math.cos(b2) * sz * 0.4f, l2y = y + (float) Math.sin(b2) * sz * 0.28f;
            Poly.tri(c, p, x, y, l1x, l1y, tx, ty, Poly.shade(col, 1.08f));
            Poly.tri(c, p, x, y, tx, ty, l2x, l2y, Poly.shade(col, 0.9f));
        }
    }

    private void pebble(Canvas c, float x, float y, float r, int col) {
        p.setColor(SHADOW);
        c.drawOval(x - r + s.d, y - r * 0.75f + 2.5f * s.d, x + r + s.d, y + r * 0.75f + 2.5f * s.d, p);
        p.setColor(col);
        c.drawOval(x - r, y - r * 0.75f, x + r, y + r * 0.75f, p);
        p.setColor(Poly.shade(col, 0.88f));
        c.drawArc(x - r, y - r * 0.75f, x + r, y + r * 0.75f, 0, 180, true, p);
    }

    // ───────────────────────────────── 꾸미기 (거북 둘레)

    void decor(Canvas c, boolean back) {
        float S = s.shellW(), cx = s.turtleX(), sy = s.h * 0.825f, dim = 0.6f + 0.4f * s.light(), d = s.d, t = (float) s.t;
        boolean[] dc = s.r.decor;
        if (back) {
            if (dc[2]) { // 작은 등대 조각
                float x = cx - S * 0.95f, hh = S * 0.42f, bw = S * 0.07f;
                path.rewind();
                path.moveTo(x - bw, sy); path.lineTo(x + bw, sy); path.lineTo(x + bw * 0.7f, sy - hh); path.lineTo(x - bw * 0.7f, sy - hh); path.close();
                sheet(c, Poly.shade(0xFFFFF4DE, dim), 3);
                Poly.quad(c, p, x - bw * 0.9f, sy - hh * 0.35f, x + bw * 0.9f, sy - hh * 0.35f, x + bw * 0.85f, sy - hh * 0.5f, x - bw * 0.85f, sy - hh * 0.5f, Poly.shade(0xFFF6A6B8, dim));
                Poly.quad(c, p, x - bw * 0.8f, sy - hh * 0.75f, x + bw * 0.8f, sy - hh * 0.75f, x + bw * 0.75f, sy - hh * 0.88f, x - bw * 0.75f, sy - hh * 0.88f, Poly.shade(0xFFF6A6B8, dim));
                Poly.tri(c, p, x - bw, sy - hh, x + bw, sy - hh, x + bw * 0.3f, sy - hh - bw * 0.8f, Poly.shade(0xFFB9A7E8, dim));
                p.setColor(Poly.alpha(0xFFFFE08A, 0.25f + 0.15f * (float) Math.sin(t)));
                c.drawCircle(x, sy - hh * 0.95f, bw * 1.6f, p);
            }
            if (dc[5]) { // 닻
                float x = cx - S * 0.62f, y = sy + S * 0.02f, sz = S * 0.12f;
                int col = Poly.shade(0xFF9C8FB0, dim);
                strip(c, x, y, x + sz * 0.25f, y - sz * 1.1f, sz * 0.07f, col);
                Poly.tri(c, p, x - sz * 0.5f, y - sz * 0.1f, x + sz * 0.5f, y + sz * 0.1f, x, y + sz * 0.15f, Poly.shade(col, 0.85f));
            }
            if (dc[3]) for (int i = 0; i < 4; i++) ribbon(c, cx + S * (0.78f + i * 0.08f), sy + 2 * d, S * (0.18f + (i % 2) * 0.1f), 3 * d, Poly.shade(0xFF6FBF8E, dim), 20 + i, t);
        } else {
            if (dc[0]) fan(c, cx - S * 0.78f, sy + S * 0.04f, S * 0.22f, Poly.shade(0xFFF6A6B8, dim));
            if (dc[1]) { // 진주 조개
                float x = cx + S * 0.95f, y = sy + S * 0.05f, sz = S * 0.09f;
                fan(c, x, y, sz * 1.3f, Poly.shade(0xFFFFE3EA, dim));
                pebble(c, x, y - sz * 0.4f, sz * 0.35f, 0xFFFFFFFF);
            }
            if (dc[4]) { star(c, cx - S * 0.3f, sy + S * 0.09f, S * 0.04f, Poly.shade(0xFFF07A6A, dim)); star(c, cx + S * 0.75f, sy + S * 0.11f, S * 0.035f, Poly.shade(0xFFFFE08A, dim)); }
            if (dc[6]) { // 유리병
                float x = cx - S * 0.1f, y = sy + S * 0.1f, sz = S * 0.06f;
                Poly.quad(c, p, x - sz, y, x + sz, y - sz * 0.3f, x + sz * 1.1f, y + sz * 0.2f, x - sz * 0.9f, y + sz * 0.5f, Poly.alpha(0xFF9FE3CF, 0.8f));
                Poly.quad(c, p, x - sz * 0.3f, y - sz * 0.05f, x + sz * 0.4f, y - sz * 0.2f, x + sz * 0.45f, y + sz * 0.1f, x - sz * 0.25f, y + sz * 0.25f, 0xFFFFF4DE);
            }
        }
    }

    // ───────────────────────────────── 벽지 액자·테이프·도배

    /** 바다 종이 둘레 여백(px). 이 바깥은 벽지 */
    float margin() { return 7 * s.d; }

    /**
     * 바다 종이를 벽지 위에 붙인 액자: 바깥 여백에 바다마다 다른 벽지 무늬,
     * 종이 둘레 그림자, 네 귀퉁이 마스킹테이프, 오른쪽 아래 살짝 말린 모서리.
     */
    void frame(Canvas c) {
        int w = s.w, h = s.h;
        float m = margin(), d = s.d;
        // 벽지 띠 네 개(바다 종이를 덮지 않게 바깥만)
        c.save();
        c.clipRect(0, 0, w, m);
        wallpaper(c, s.r.sea, 0, h);
        c.restore();
        c.save();
        c.clipRect(0, h - m, w, h);
        wallpaper(c, s.r.sea, 0, h);
        c.restore();
        c.save();
        c.clipRect(0, m, m, h - m);
        wallpaper(c, s.r.sea, 0, h);
        c.restore();
        c.save();
        c.clipRect(w - m, m, w, h - m);
        wallpaper(c, s.r.sea, 0, h);
        c.restore();
        // 종이 가장자리 그림자(오른쪽·아래)
        p.setColor(0x30402818);
        c.drawRect(w - m, m + 4 * d, w - m + 3 * d, h - m + 3 * d, p);
        c.drawRect(m + 4 * d, h - m, w - m + 3 * d, h - m + 3 * d, p);
        // 말린 모서리
        float k = 34 * d, fx = w - m, fy = h - m;
        Poly.tri(c, p, fx - k, fy, fx, fy - k, fx, fy, WALL);
        Poly.tri(c, p, fx - k + 2 * d, fy + 2 * d, fx + 2 * d, fy - k + 2 * d, fx - k * 0.92f + 2 * d, fy - k * 0.92f + 2 * d, 0x30402818);
        Poly.tri(c, p, fx - k, fy, fx, fy - k, fx - k * 0.92f, fy - k * 0.92f, 0xFFE9DCC2);
        Poly.tri(c, p, fx - k, fy, fx - k * 0.92f, fy - k * 0.92f, fx - k * 0.97f, fy - k * 0.5f, 0xFFD8C9AC);
        // 귀퉁이 테이프
        tape(c, m + 6 * d, m + 6 * d, 46 * d, 14 * d, 40, TAPE_LAV);
        tape(c, w - m - 6 * d, m + 6 * d, 46 * d, 14 * d, -40, TAPE_MINT);
        tape(c, m + 6 * d, h - m - 6 * d, 46 * d, 14 * d, -40, TAPE_BUTTER);
    }

    /** 벽지 무늬: 0 산호초=물결, 1 숲=줄무늬, 2 심해=별 점, 3 빙하=마름모 */
    private void wallpaper(Canvas c, int sea, float top, float bottom) {
        int w = s.w;
        float d = s.d, cell = 14 * d;
        c.drawColor(sea == 2 ? 0xFFE8E4F2 : WALL);
        int ink = sea == 1 ? 0xFFC9D8B8 : sea == 2 ? 0xFFB8B0D8 : sea == 3 ? 0xFFC4D6E8 : WALL_INK;
        p.setColor(ink);
        switch (sea) {
            case 1:
                for (float x = 0; x < w; x += cell) c.drawRect(x, top, x + cell * 0.35f, bottom, p);
                break;
            case 2:
                for (float y = top; y < bottom; y += cell) for (float x = ((int) (y / cell) % 2) * cell * 0.5f; x < w; x += cell) c.drawCircle(x, y, 1.6f * d, p);
                break;
            case 3:
                for (float y = top; y < bottom; y += cell) for (float x = ((int) (y / cell) % 2) * cell * 0.5f; x < w; x += cell)
                    Poly.quad(c, p, x, y - 3 * d, x + 3 * d, y, x, y + 3 * d, x - 3 * d, y, ink);
                break;
            default:
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(1.2f * d);
                for (float y = top; y < bottom; y += cell) for (float x = ((int) (y / cell) % 2) * cell * 0.5f - cell; x < w; x += cell)
                    c.drawArc(x, y, x + cell * 0.7f, y + cell * 0.45f, 200, 140, false, p);
                p.setStyle(Paint.Style.FILL);
                break;
        }
    }

    /** 마스킹테이프 한 조각(가운데 cx,cy, 각도 deg): 반투명, 사선 결, 톱니 끝 */
    void tape(Canvas c, float cx, float cy, float tw, float th, float deg, int col) {
        c.save();
        c.translate(cx, cy);
        c.rotate(deg);
        float x0 = -tw / 2, x1 = tw / 2, y0 = -th / 2, y1 = th / 2, z = th / 6;
        path.rewind();
        path.moveTo(x0, y0);
        path.lineTo(x1, y0);
        for (int i = 0; i < 6; i++) path.lineTo(i % 2 == 0 ? x1 - z : x1, y0 + th * (i + 1) / 6);
        path.lineTo(x0, y1);
        for (int i = 0; i < 6; i++) path.lineTo(i % 2 == 0 ? x0 + z : x0, y1 - th * (i + 1) / 6);
        path.close();
        p.setColor(Poly.alpha(col, 0.88f));
        c.drawPath(path, p);
        c.save();
        c.clipPath(path);
        p.setColor(0x24FFFFFF);
        for (float x = x0; x < x1; x += th * 0.55f) Poly.quad(c, p, x, y0, x + th * 0.18f, y0, x + th * 0.5f, y1, x + th * 0.32f, y1, 0x24FFFFFF);
        c.restore();
        c.restore();
    }

    /**
     * 도배: 바다가 바뀌면(이사) 새 벽지 두루마리가 위에서 굴러 내려오며 새 바다를 펼친다.
     * 두루마리 아래쪽은 아직 헌 벽지(이전 바다 무늬)가 보인다.
     */
    void roll(Canvas c) {
        int sea = s.r.sea;
        if (lastSea < 0) lastSea = sea;
        if (sea != lastSea) { oldSea = lastSea; lastSea = sea; rollStart = s.t; }
        if (rollStart < 0) return;
        float k = (float) ((s.t - rollStart) / ROLL_SEC);
        if (k >= 1) { rollStart = -1; return; }
        float e = 1 - (1 - k) * (1 - k) * (1 - k);
        int w = s.w, h = s.h;
        float d = s.d, y = h * e, R = 11 * d;
        c.save();
        c.clipRect(0, y, w, h);
        wallpaper(c, oldSea, y, h);
        c.restore();
        // 두루마리: 그림자 → 원통(위 밝고 아래 어두운 두 장) → 끝선
        p.setColor(0x40402818);
        c.drawRect(0, y, w, y + R * 1.6f, p);
        p.setColor(0xFFFFF9EE);
        c.drawRect(0, y - R, w, y, p);
        p.setColor(0xFFE6D7BC);
        c.drawRect(0, y, w, y + R, p);
        p.setColor(0xFFD3C2A2);
        c.drawRect(0, y + R * 0.7f, w, y + R, p);
    }

    boolean rolling() { return rollStart >= 0; }
}
