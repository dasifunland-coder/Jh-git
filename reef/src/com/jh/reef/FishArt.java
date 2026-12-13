package com.jh.reef;

import android.graphics.Canvas;
import android.graphics.Paint;

/**
 * 물고기 로우폴리 그림(코드). 몸 모양 7가지 × 색 3개로 36종 + 손님 4종을 그린다.
 * 기준: 오른쪽을 보고, 몸길이 L, 가운데가 (0,0). dir=-1이면 좌우 반전.
 */
final class FishArt {
    private FishArt() { }

    // 몸 단면: 꼬리 뿌리 → 코 순서 위치(u, 몸길이 비율)와 위/아래 반높이
    private static final float[] U = {-0.42f, -0.25f, -0.05f, 0.15f, 0.32f, 0.5f};
    private static final float[][] TOP = {
            {.05f, .12f, .16f, .15f, .10f, 0},   // 날렵
            {.09f, .22f, .29f, .27f, .17f, 0},   // 동글
            {.09f, .26f, .34f, .30f, .17f, 0},   // 높은 지느러미
            {.05f, .07f, .08f, .08f, .07f, 0},   // 장어
            null, null,
            {.11f, .28f, .35f, .33f, .23f, 0}};  // 복어
    private static final float[][] BOT = {
            {.04f, .10f, .13f, .12f, .08f, 0},
            {.08f, .20f, .26f, .24f, .15f, 0},
            {.08f, .24f, .31f, .28f, .15f, 0},
            {.04f, .06f, .07f, .07f, .06f, 0},
            null, null,
            {.10f, .26f, .33f, .31f, .21f, 0}};
    private static final float[] TAIL = {.24f, .20f, .20f, .10f, 0, 0, .14f};

    private static final float[] X = new float[6], YT = new float[6], YB = new float[6], YM = new float[6];
    private static final Paint GLOW = new Paint(Paint.ANTI_ALIAS_FLAG);

    /**
     * @param ph   헤엄 위상(라디안, 시간에 따라 늘어남)
     * @param glow 0~1, 몸 둘레 빛(심해·밤·손님)
     */
    static void draw(Canvas c, Paint p, int shape, int[] col, float x, float y, float L, float dir, float ph, float glow) {
        c.save();
        c.translate(x, y);
        c.scale(dir, 1);
        if (glow > 0.01f) {
            // 겹친 원 세 개로 부드러운 빛(그릴 때마다 셰이더를 만들지 않음)
            for (int i = 3; i >= 1; i--) {
                GLOW.setColor(Poly.alpha(col[2], 0.10f * glow));
                c.drawCircle(0, 0, L * (0.35f + 0.22f * i), GLOW);
            }
        }
        switch (shape) {
            case Reef.JELLY: jelly(c, p, col, L, ph); break;
            case Reef.RAY: ray(c, p, col, L, ph); break;
            default: body(c, p, shape, col, L, ph); break;
        }
        c.restore();
    }

    private static void body(Canvas c, Paint p, int shape, int[] col, float L, float ph) {
        float[] top = TOP[shape], bot = BOT[shape];
        boolean eel = shape == Reef.EEL;
        float sx = eel ? 1.25f : 1f;
        for (int i = 0; i < 6; i++) {
            float u = U[i];
            // 꼬리 쪽일수록 크게 흔들림(장어는 몸 전체가 물결)
            float k = eel ? 0.07f : 0.025f * (0.5f - u) * 2;
            float wave = (float) Math.sin(ph - u * (eel ? 7 : 3)) * k * L;
            X[i] = u * L * sx;
            YT[i] = -top[i] * L + wave;
            YB[i] = bot[i] * L + wave;
            YM[i] = (YT[i] + YB[i]) * 0.5f - 0.02f * L;
        }
        int base = col[0], pat = col[1], fin = col[2];
        int dark = Poly.shade(base, 0.78f), belly = Poly.mix(base, 0xFFFFF6E6, 0.55f);

        // 꼬리 (두 갈래, 펄럭)
        float tl = TAIL[shape] * L;
        if (tl > 0) {
            float flap = (float) Math.sin(ph) * 0.35f;
            float bx = X[0], by = (YT[0] + YB[0]) / 2;
            float tx = bx - tl, ty1 = by - tl * (0.85f - flap * 0.5f), ty2 = by + tl * (0.85f + flap * 0.5f);
            float nx = bx - tl * 0.55f, ny = by + flap * tl * 0.4f;
            Poly.tri(c, p, bx, by, tx, ty1 + flap * tl, nx, ny, Poly.shade(fin, 1.08f));
            Poly.tri(c, p, bx, by, nx, ny, tx, ty2 + flap * tl, Poly.shade(fin, 0.86f));
        }
        // 등지느러미·배지느러미
        if (shape == Reef.TALL) {
            Poly.tri(c, p, X[1], YT[1], X[3], YT[3], X[1] - 0.12f * L, YT[2] - 0.30f * L, Poly.shade(fin, 1.05f));
            Poly.tri(c, p, X[1], YB[1], X[3], YB[3], X[1] - 0.10f * L, YB[2] + 0.28f * L, Poly.shade(fin, 0.85f));
        } else if (shape == Reef.PUFF) {
            // 가시
            for (int i = 1; i < 5; i++) {
                Poly.tri(c, p, X[i] - 0.03f * L, YT[i] + 0.01f * L, X[i] + 0.03f * L, YT[i] + 0.01f * L, X[i], YT[i] - 0.07f * L, Poly.shade(pat, 0.9f));
                Poly.tri(c, p, X[i] - 0.03f * L, YB[i] - 0.01f * L, X[i] + 0.03f * L, YB[i] - 0.01f * L, X[i], YB[i] + 0.06f * L, Poly.shade(pat, 0.8f));
            }
        } else {
            float fh = eel ? 0.04f : 0.11f;
            Poly.tri(c, p, X[1], YT[1], X[3], YT[3], X[2] - 0.04f * L, YT[2] - fh * L, Poly.shade(fin, 1.02f));
            if (!eel) Poly.tri(c, p, X[1], YB[1], X[2] + 0.02f * L, YB[2], X[1] + 0.02f * L, YB[1] + 0.07f * L, Poly.shade(fin, 0.82f));
        }
        // 몸 면: 칸마다 위 2삼각형, 아래 2삼각형
        for (int i = 0; i < 5; i++) {
            boolean stripe = (i == 1 || i == 3) && pat != base;
            int up = stripe ? Poly.mix(base, pat, 0.7f) : base;
            float f1 = 1.10f + (i % 2) * 0.06f - i * 0.01f, f2 = 0.98f + (i % 2) * 0.05f;
            Poly.tri(c, p, X[i], YT[i], X[i + 1], YT[i + 1], X[i], YM[i], Poly.shade(up, f1));
            Poly.tri(c, p, X[i], YM[i], X[i + 1], YT[i + 1], X[i + 1], YM[i + 1], Poly.shade(up, f2));
            int lo = stripe ? Poly.mix(dark, pat, 0.35f) : dark;
            Poly.tri(c, p, X[i], YM[i], X[i + 1], YM[i + 1], X[i], YB[i], Poly.shade(lo, 1.0f + (i % 2) * 0.05f));
            Poly.tri(c, p, X[i], YB[i], X[i + 1], YM[i + 1], X[i + 1], YB[i + 1], Poly.mix(lo, belly, 0.45f));
        }
        // 가슴지느러미 (반투명, 살랑)
        float pf = (float) Math.sin(ph * 1.7f) * 0.03f * L;
        Poly.tri(c, p, X[3], YM[3], X[2], YM[2] + 0.10f * L + pf, X[2] + 0.06f * L, YM[2] + 0.02f * L, Poly.alpha(Poly.shade(fin, 1.1f), 0.85f));
        // 눈
        float ex = X[4] - 0.02f * L, ey = YM[4] - 0.035f * L;
        float er = (shape == Reef.PUFF ? 0.06f : 0.045f) * L;
        p.setColor(0xFFFFFFFF);
        c.drawCircle(ex, ey, er, p);
        p.setColor(0xFF22233A);
        c.drawCircle(ex + er * 0.15f, ey, er * 0.62f, p);
        p.setColor(0xFFFFFFFF);
        c.drawCircle(ex + er * 0.35f, ey - er * 0.3f, er * 0.22f, p);
        // 볼 (분홍)
        p.setColor(0x55F48FA8);
        c.drawCircle(ex - er * 0.4f, ey + er * 1.4f, er * 0.6f, p);
    }

    private static void jelly(Canvas c, Paint p, int[] col, float L, float ph) {
        float pulse = 1 + (float) Math.sin(ph * 0.6f) * 0.08f;
        float bw = L * 0.42f * pulse, bh = L * 0.34f / pulse;
        // 촉수
        p.setStrokeWidth(Math.max(1, L * 0.025f));
        p.setStyle(Paint.Style.STROKE);
        for (int i = 0; i < 5; i++) {
            float sx = (-0.7f + i * 0.35f) * bw;
            float px = sx, py = 0;
            for (int k = 1; k <= 5; k++) {
                float ny = k * L * 0.12f, nx = sx + (float) Math.sin(ph * 0.9f + i + k * 0.9f) * L * 0.05f;
                p.setColor(Poly.alpha(i % 2 == 0 ? col[2] : col[1], 0.75f - k * 0.1f));
                c.drawLine(px, py, nx, ny, p);
                px = nx; py = ny;
            }
        }
        p.setStyle(Paint.Style.FILL);
        // 갓: 반 팔각 부채꼴
        int n = 6;
        for (int i = 0; i < n; i++) {
            double a1 = Math.PI + Math.PI * i / n, a2 = Math.PI + Math.PI * (i + 1) / n;
            float x1 = (float) Math.cos(a1) * bw, y1 = (float) Math.sin(a1) * bh;
            float x2 = (float) Math.cos(a2) * bw, y2 = (float) Math.sin(a2) * bh;
            float f = 1.12f - i * 0.05f;
            Poly.tri(c, p, 0, 0, x1, y1, x2, y2, Poly.alpha(Poly.shade(col[0], f), 0.88f));
        }
        // 갓 아래 주름
        Poly.quad(c, p, -bw, 0, bw, 0, bw * 0.8f, bh * 0.18f, -bw * 0.8f, bh * 0.18f, Poly.alpha(col[2], 0.7f));
        // 속 무늬
        Poly.tri(c, p, -bw * 0.35f, -bh * 0.2f, bw * 0.35f, -bh * 0.2f, 0, -bh * 0.7f, Poly.alpha(col[1], 0.6f));
        // 눈 (작게)
        p.setColor(0xFF22233A);
        c.drawCircle(-bw * 0.25f, -bh * 0.25f, L * 0.025f, p);
        c.drawCircle(bw * 0.25f, -bh * 0.25f, L * 0.025f, p);
    }

    private static void ray(Canvas c, Paint p, int[] col, float L, float ph) {
        float flap = (float) Math.sin(ph * 0.7f) * 0.18f;
        float nose = L * 0.38f, back = -L * 0.22f, wing = L * 0.30f;
        float wy1 = -wing * (1 - flap), wy2 = wing * (1 + flap) * 0.55f;
        // 꼬리
        p.setStrokeWidth(Math.max(1, L * 0.02f));
        p.setColor(Poly.shade(col[0], 0.7f));
        float tx = back - L * 0.5f, ty = (float) Math.sin(ph) * L * 0.06f;
        c.drawLine(back, 0, tx, ty, p);
        // 날개 (위에서 비스듬히 본 연 모양)
        float cx = L * 0.02f;
        Poly.tri(c, p, nose, 0, cx, wy1, cx, 0, Poly.shade(col[0], 1.15f));
        Poly.tri(c, p, cx, wy1, back, 0, cx, 0, Poly.shade(col[0], 1.0f));
        Poly.tri(c, p, nose, 0, cx, 0, cx, wy2, Poly.shade(col[0], 0.85f));
        Poly.tri(c, p, cx, 0, back, 0, cx, wy2, Poly.shade(col[0], 0.75f));
        // 등 무늬 점
        p.setColor(Poly.alpha(col[1], 0.85f));
        c.drawCircle(cx - L * 0.02f, wy1 * 0.45f, L * 0.035f, p);
        c.drawCircle(cx + L * 0.09f, wy1 * 0.3f, L * 0.025f, p);
        // 날개 끝
        Poly.tri(c, p, cx, wy1, cx + L * 0.07f, wy1 * 0.7f, cx - L * 0.06f, wy1 * 0.7f, Poly.alpha(col[2], 0.9f));
        // 눈
        p.setColor(0xFF22233A);
        c.drawCircle(nose * 0.62f, -L * 0.04f, L * 0.025f, p);
    }
}
