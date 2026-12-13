package com.jh.sea;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/**
 * 물고기 그림(코드) — "종이 바다" 스타일.
 * 오린 종이 한 장처럼 매끈한 곡선 몸, 가로로 접힌 선(위 밝음/아래 어두움), 머리 쪽 비스듬한 접힘,
 * 펀치 구멍 같은 눈, 몸 아래로 살짝 떨어진 종이 그림자.
 * 몸 모양 7가지는 그대로 쓰고, 꼬리·무늬·등 혹·코·등지느러미는 색 조합에서 나온 '유전자'로 정해서
 * 같은 모양이라도 종마다 다르게 보이게 한다(그림 파일 없음, 매 프레임 할당 없음).
 * 기준: 오른쪽을 보고, 몸길이 L, 가운데가 (0,0). dir=-1이면 좌우 반전.
 */
final class FishArt {
    private FishArt() { }

    static final int TAIL_FORK = 0, TAIL_ROUND = 1, TAIL_FAN = 2, TAIL_LYRE = 3;
    static final int PAT_PLAIN = 0, PAT_STRIPE = 1, PAT_DOTS = 2, PAT_HALF = 3, PAT_BAND = 4, PAT_SCALE = 5;

    private static final int N = 16;                     // 몸 윤곽 칸 수
    private static final float[] X = new float[N + 1], YT = new float[N + 1], YB = new float[N + 1];
    private static final Path BODY = new Path(), PART = new Path();
    private static final Paint GLOW = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final int SOFT_SHADOW = 0x22061224, SHADOW = 0x40061224, CREAM = 0xFFFFF4DE, INK = 0xFF22233A;
    private static float sdx;
    /** 섞인 물고기: 무늬 모양(-1이면 유전자대로)과 물감 번짐 색(0이면 없음) */
    private static int patOverride = -1, bleed, grade;
    private static float sheen;                             // 그림자 가로 방향: 좌우 반전돼도 늘 오른쪽 아래

    // 모양별 기본 몸 높이(몸길이 비율)
    private static final float[] HEIGHT = {0.30f, 0.44f, 0.50f, 0.13f, 0, 0, 0.56f};

    /** 종마다 고정된 유전자: 색과 모양에서 뽑는다(같은 종은 언제나 같은 모습). */
    static int gene(int shape, int[] col) {
        int h = shape * 0x9E3779B1 ^ col[0] * 31 ^ col[1] * 1_000_003 ^ col[2] * 7919;
        h ^= h >>> 15; h *= 0x2C1B3C6D; h ^= h >>> 12; h *= 0x297A2D39; h ^= h >>> 15;
        return h;
    }
    /**
     * 색 유전자로 섞인 물고기 색: {몸(엄마), 무늬(짝), 지느러미(짝), 번짐 색(0이면 없음), 엄마 종 유전자}.
     * 몸 모양(꼬리·코·등지느러미)은 엄마 종 그대로이고 무늬 모양만 섞인 색에서 나온다. 순종이면 Reef.COL 그대로
     */
    static int[] mixCol(int sp, int mate, boolean rare) { return mixCol(sp, mate, rare, 0); }

    /** 금박 종이 색 */
    static final int GOLD = 0xFFE8C25A;

    /** grade 0 보통 1 반짝(진주빛 광택이 흐름) 2 금박(지느러미가 금빛, 금종이 테두리). 색 배열 6번째 칸이 등급 */
    static int[] mixCol(int sp, int mate, boolean rare, int grade) {
        int[] a = Reef.COL[sp], b = Reef.COL[mate];
        if (mate == sp && !rare && grade == 0) return a;
        // 번짐 색: 섞였으면 짝의 몸 색, 순종이거나 몸 색과 비슷하면 파스텔 물감 가운데 몸 색과 가장 먼 것
        int bleed = 0;
        if (rare) {
            bleed = mate != sp && dist(b[0], a[0]) > 110 ? b[0] : BLEEDS[0];
            if (bleed != b[0] || mate == sp) for (int c : BLEEDS) if (dist(c, a[0]) > dist(bleed, a[0])) bleed = c;
        }
        int fin = grade == 2 ? Poly.mix(b[2], GOLD, 0.6f) : b[2];
        int pat = patternOf(gene(Reef.SHAPE[sp], new int[]{a[0], b[1], b[2]}));   // 무늬 모양은 금빛으로 안 바뀌게 금박 전 색으로
        return new int[]{a[0], b[1], fin, bleed, gene(Reef.SHAPE[sp], a), grade, pat};
    }

    private static final int[] BLEEDS = {0xFFB9A7E8, 0xFF9FE3CF, 0xFF9CCBF0, 0xFFF6A6B8, 0xFFFFE08A, 0xFFFFB38A};
    private static double dist(int x, int y) {
        int dr = ((x >> 16) & 255) - ((y >> 16) & 255), dg = ((x >> 8) & 255) - ((y >> 8) & 255), db = (x & 255) - (y & 255);
        return Math.sqrt(dr * dr + dg * dg + db * db);
    }

    static int tailOf(int g) { return (g & 3); }
    static int patternOf(int g) { return ((g >>> 2) & 0x7FFF) % 6; }
    private static float unit(int g, int shift) { return ((g >>> shift) & 255) / 255f; }

    /**
     * @param ph   헤엄 위상(라디안, 시간에 따라 늘어남)
     * @param glow 0~1, 몸 둘레 빛(심해·밤·손님)
     */
    static void draw(Canvas c, Paint p, int shape, int[] col, float x, float y, float L, float dir, float ph, float glow) {
        draw(c, p, shape, col, x, y, L, dir, ph, glow, 0);
    }

    /** @param tilt 머리 숙임(라디안, +면 화면 기준 아래로). 오르내릴 때 몸을 살짝 기울여 움직임이 매끄러워 보이게 */
    static void draw(Canvas c, Paint p, int shape, int[] col, float x, float y, float L, float dir, float ph, float glow, float tilt) {
        c.save();
        c.translate(x, y);
        if (tilt != 0) c.rotate((float) Math.toDegrees(tilt) * (dir < 0 ? -1 : 1));
        c.scale(dir, 1);
        if (glow > 0.01f) {
            for (int i = 3; i >= 1; i--) {
                GLOW.setColor(Poly.alpha(col[2], 0.10f * glow));
                c.drawCircle(0, 0, L * (0.35f + 0.22f * i), GLOW);
            }
        }
        int g = col.length >= 5 ? col[4] : gene(shape, col);
        patOverride = col.length >= 7 ? col[6] : col.length >= 5 ? patternOf(gene(shape, col)) : -1;
        bleed = col.length >= 4 ? col[3] : 0;
        grade = col.length >= 6 ? col[5] : 0;
        sheen = ph;
        sdx = 0.03f * L * (dir < 0 ? -1 : 1);
        if (grade > 0 && (shape == Reef.JELLY || shape == Reef.RAY)) {
            for (int k2 = 3; k2 >= 1; k2--) {   // 해파리·가오리는 몸 둘레 은은한 빛
                p.setColor(Poly.alpha(grade == 2 ? GOLD : 0xFFF2ECFF, 0.09f));
                c.drawCircle(0, 0, L * (0.3f + 0.12f * k2), p);
            }
        }
        switch (shape) {
            case Reef.JELLY: jelly(c, p, col, L, ph); break;
            case Reef.RAY: ray(c, p, col, L, ph, g); break;
            default: body(c, p, shape, col, L, ph, g); break;
        }
        c.restore();
    }

    // ---------------------------------------------------------------- 몸이 있는 물고기

    private static void outline(int shape, float L, float ph, int g) {
        boolean eel = shape == Reef.EEL;
        float H = HEIGHT[shape] * (0.88f + 0.24f * unit(g, 8));
        float nose = 0.3f + 0.7f * unit(g, 16);                // 클수록 뾰족
        float hump = shape == Reef.PUFF ? 0 : (unit(g, 24) - 0.35f) * 0.5f;
        float len = eel ? 1.3f : 1f;
        for (int i = 0; i <= N; i++) {
            float s = i / (float) N;                             // 0 꼬리 뿌리 → 1 코
            double prof = Math.sin(Math.PI * (0.08 + 0.92 * s));
            if (s > 0.5f) prof = Math.pow(prof, 0.6 + 0.6 * (1 - nose));
            if (eel) prof = Math.pow(prof, 0.35);
            prof *= 0.35 + 0.65 * Math.min(1, s * 2.2);
            float hm = 1 + hump * (float) Math.sin(Math.PI * s);
            float k = eel ? 0.06f : 0.035f * (1 - s);
            float wave = (float) Math.sin(ph - s * (eel ? 7 : 3)) * k * L;
            X[i] = (s - 0.45f) * L * len;
            YT[i] = -H * L * 0.5f * (float) prof * hm + wave;
            YB[i] = H * L * 0.5f * (float) prof * 0.92f + wave;
        }
    }

    private static void bodyPath(Path path, float fold, boolean lowerOnly) {
        // 점 사이를 2차 곡선으로 이어 매끈한 종이 가장자리
        path.rewind();
        float t0 = lowerOnly ? fold : 0;
        path.moveTo(X[0], YT[0] + (YB[0] - YT[0]) * t0);
        for (int i = 1; i < N; i++) {
            float ya = YT[i] + (YB[i] - YT[i]) * t0, yb = YT[i + 1] + (YB[i + 1] - YT[i + 1]) * t0;
            path.quadTo(X[i], ya, (X[i] + X[i + 1]) / 2, (ya + yb) / 2);
        }
        path.lineTo(X[N], YT[N] + (YB[N] - YT[N]) * t0);
        for (int i = N - 1; i > 0; i--) path.quadTo(X[i], YB[i], (X[i] + X[i - 1]) / 2, (YB[i] + YB[i - 1]) / 2);
        path.lineTo(X[0], YB[0]);
        path.close();
    }

    private static float midY(int i, float t) { return YT[i] + (YB[i] - YT[i]) * t; }

    private static void body(Canvas c, Paint p, int shape, int[] col, float L, float ph, int g) {
        outline(shape, L, ph, g);
        int base = col[0], pat = col[1], fin = col[2];
        int tail = shape == Reef.EEL ? -1 : tailOf(g);
        int pattern = patOverride >= 0 ? patOverride : patternOf(g);
        float dorsal = shape == Reef.TALL ? 1f : shape == Reef.EEL ? 0.15f : 0.2f + 0.6f * unit(g, 4);
        float fold = 0.42f + 0.16f * unit(g, 20);
        float H = YB[N / 2] - YT[N / 2];

        // 1) 그림자: 몸 실루엣을 오른쪽 아래로 살짝 떨어뜨려 한 장
        bodyPath(BODY, 0, false);
        if (tail >= 0) tailPath(tail, L, ph, H);
        for (int k = 2; k >= 1; k--) {
            c.save();
            c.translate(sdx * k * 0.6f, 0.045f * L * k);
            p.setColor(SOFT_SHADOW);
            c.drawPath(BODY, p);
            if (tail >= 0) c.drawPath(PART, p);
            c.restore();
        }
        // 1-2) 흰 종이 단면: 오린 종이 두께가 아래쪽 가장자리에 크림색으로 살짝 보이게
        c.save();
        c.translate(sdx * 0.25f, Math.max(0.8f, 0.016f * L));
        p.setColor(0xF2FFF8EC);
        c.drawPath(BODY, p);
        if (tail >= 0) c.drawPath(PART, p);
        c.restore();

        // 2) 뒤쪽 종이: 꼬리·등지느러미·배지느러미
        if (tail >= 0) {
            tailPath(tail, L, ph, H);
            p.setColor(Poly.shade(fin, 0.95f));
            c.drawPath(PART, p);
            // 꼬리 위 반쪽(접힌 면)을 밝게
            c.save();
            c.clipRect(-L * 2, -L * 2, L * 2, (YT[0] + YB[0]) / 2);
            p.setColor(Poly.shade(fin, 1.08f));
            c.drawPath(PART, p);
            c.restore();
        }
        if (dorsal > 0.15f) {
            int a = N * 5 / 16, b = N * 11 / 16;
            float dh = dorsal * H * 0.55f;
            Poly.quad(c, p, X[a], YT[a] + 1, X[a + 2] - 0.04f * L, YT[a + 2] - dh, X[b] - 0.02f * L, YT[b] - dh * 0.3f, X[b], YT[b] + 1, Poly.shade(fin, 1.05f));
            Poly.tri(c, p, X[a], YT[a] + 1, X[a + 2] - 0.04f * L, YT[a + 2] - dh, X[b], YT[b] + 1, Poly.shade(fin, 0.93f));
        }
        if (shape == Reef.TALL) {
            int a = N * 5 / 16, b = N * 10 / 16;
            Poly.tri(c, p, X[a], YB[a] - 1, X[b], YB[b] - 1, X[a] - 0.06f * L, YB[a + 1] + H * 0.45f, Poly.shade(fin, 0.85f));
        } else if (shape != Reef.EEL) {
            int a = N * 6 / 16, b = N * 8 / 16;
            Poly.tri(c, p, X[a], YB[a] - 1, X[b], YB[b] - 1, X[a + 1] - 0.05f * L, YB[a + 1] + H * 0.18f, Poly.shade(fin, 0.85f));
        }
        if (shape == Reef.PUFF) {
            // 가시: 종이를 뾰족하게 오린 조각
            for (int i = 3; i < N - 2; i += 3) {
                Poly.tri(c, p, X[i] - 0.03f * L, YT[i] + 2, X[i] + 0.03f * L, YT[i] + 2, X[i], YT[i] - 0.07f * L, Poly.shade(pat, 0.9f));
                Poly.tri(c, p, X[i] - 0.03f * L, YB[i] - 2, X[i] + 0.03f * L, YB[i] - 2, X[i], YB[i] + 0.06f * L, Poly.shade(pat, 0.8f));
            }
        }

        // 3) 몸: 위 면 → 접힌 아래 면 → 머리 접힘
        bodyPath(BODY, 0, false);
        p.setColor(base);
        c.drawPath(BODY, p);
        if (bleed != 0) {
            // 물감 번짐: 꼬리 쪽에서 머리 쪽으로 다른 색이 물들어 번진 종이(가장자리 둥근 얼룩 몇 겹)
            c.save();
            c.clipPath(BODY);
            for (int k = 0; k < 5; k++) {
                float cx = X[0] + (X[N] - X[0]) * (0.08f + k * 0.13f), rr = H * (0.95f - k * 0.1f);
                p.setColor(Poly.alpha(bleed, 0.78f - k * 0.12f));
                c.drawCircle(cx, (YT[N / 2] + YB[N / 2]) * 0.5f + H * 0.12f * (k % 2 == 0 ? 1 : -1), rr, p);
            }
            c.restore();
        }
        bodyPath(PART, fold, true);
        p.setColor(Poly.shade(base, 0.88f));
        c.drawPath(PART, p);
        int hi = N * 12 / 16;
        PART.rewind();
        PART.moveTo(X[hi], YT[hi]);
        for (int i = hi + 1; i <= N; i++) PART.lineTo(X[i], YT[i]);
        for (int i = N; i >= hi; i--) PART.lineTo(X[i], YB[i]);
        PART.close();
        p.setColor(Poly.alpha(0xFFFFFAF0, 0.18f));
        c.drawPath(PART, p);

        // 등 위 빛 한 줄: 종이 가장자리에 빛이 걸린 느낌
        {
            PART.rewind();
            int a0 = 2, a1 = N - 2;
            PART.moveTo(X[a0], YT[a0] + H * 0.08f);
            for (int i = a0 + 1; i <= a1; i++) PART.lineTo(X[i], YT[i] + H * 0.08f);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(Math.max(1, L * 0.018f));
            p.setColor(Poly.alpha(0xFFFFFAF0, 0.35f));
            c.drawPath(PART, p);
            p.setStyle(Paint.Style.FILL);
            p.setStrokeCap(Paint.Cap.BUTT);
        }

        // 4) 무늬: 몸 안으로만
        if (pattern != PAT_PLAIN && pat != base) {
            c.save();
            c.clipPath(BODY);
            int pc = Poly.alpha(pat, 0.8f);
            switch (pattern) {
                case PAT_STRIPE:
                    for (int j = 0; j < 2; j++) {
                        int k = j == 0 ? N * 5 / 16 : N * 8 / 16;
                        float w = 0.05f * L;
                        Poly.quad(c, p, X[k] - w, YT[k] - L, X[k] + w, YT[k] - L, X[k] - w * 0.4f, YB[k] + L, X[k] - w * 2.4f, YB[k] + L, pc);
                    }
                    break;
                case PAT_DOTS:
                    p.setColor(pc);
                    for (int j = 0; j < 8; j++) {
                        int i = 2 + ((g >>> (j * 3)) & 7) * (N - 5) / 7;
                        float t = 0.15f + 0.5f * (((g >>> (j * 2 + 5)) & 3) / 3f);
                        c.drawCircle(X[i], midY(i, t), L * (0.02f + 0.008f * (j % 3)), p);
                    }
                    break;
                case PAT_HALF:
                    Poly.quad(c, p, X[0] - L, -L, X[N * 7 / 16], -L, X[N * 7 / 16] - 0.06f * L, L, X[0] - L, L, pc);
                    break;
                case PAT_BAND:
                    PART.rewind();
                    PART.moveTo(X[0], midY(0, 0.30f));
                    for (int i = 1; i <= N; i++) PART.lineTo(X[i], midY(i, 0.30f));
                    for (int i = N; i >= 0; i--) PART.lineTo(X[i], midY(i, 0.46f));
                    PART.close();
                    p.setColor(pc);
                    c.drawPath(PART, p);
                    break;
                case PAT_SCALE:
                    p.setColor(pc);
                    for (int i = 2; i < N - 3; i += 2)
                        for (int t = 0; t < 2; t++) {
                            float cx = X[i], cy = midY(i, 0.25f + 0.3f * t), r = 0.03f * L;
                            c.drawArc(cx - r, cy - r, cx + r, cy + r, 90, 180, true, p);
                        }
                    break;
                default: break;
            }
            c.restore();
        }

        // 4-2) 희귀: 반짝 = 진주빛 띠가 몸을 천천히 지나감, 금박 = 금빛 띠 + 금종이 테두리
        if (grade > 0) {
            c.save();
            c.clipPath(BODY);
            float span = X[N] - X[0], k = (float) ((sheen * 0.12f) % 1.6f) - 0.3f, bx = X[0] + span * k, bw = span * 0.22f;
            int c1 = grade == 2 ? Poly.mix(GOLD, 0xFFFFFFFF, 0.35f) : 0xFFFFFFFF, c2 = grade == 2 ? GOLD : 0xFFE6DCFF;
            if (grade == 1) {   // 진주빛: 몸 전체에 옅은 무지개 물감 세 줄
                int[] pearl = {0x55FFD6F0, 0x55D6F0FF, 0x55E6FFD6};
                for (int k2 = 0; k2 < 3; k2++) Poly.quad(c, p, X[0] + span * (0.1f + 0.3f * k2), -L, X[0] + span * (0.3f + 0.3f * k2), -L, X[0] + span * (0.2f + 0.3f * k2), L, X[0] + span * (0.0f + 0.3f * k2), L, pearl[k2]);
            }
            Poly.quad(c, p, bx - bw, -L, bx, -L, bx - bw * 0.6f, L, bx - bw * 1.6f, L, Poly.alpha(c2, 0.4f));
            Poly.quad(c, p, bx - bw * 0.45f, -L, bx - bw * 0.1f, -L, bx - bw * 0.7f, L, bx - bw * 1.05f, L, Poly.alpha(c1, 0.7f));
            c.restore();
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1.2f, L * (grade == 2 ? 0.028f : 0.018f)));
            p.setColor(grade == 2 ? GOLD : 0xDDFFFFFF);
            c.drawPath(BODY, p);
            p.setStyle(Paint.Style.FILL);
        }

        // 5) 가슴지느러미: 반투명 종이 한 조각
        int k = N * 11 / 16;
        if (shape != Reef.EEL) {
        float pf = (float) Math.sin(ph * 1.7f) * 0.03f * L, fy = midY(k, 0.6f);
        Poly.tri(c, p, X[k], fy, X[k - 3], fy + 0.09f * L + pf, X[k - 2], fy + 0.01f * L, Poly.alpha(Poly.shade(fin, 1.05f), 0.85f));
        }

        // 6) 눈: 크림 고리 + 잉크 + 반짝
        int e = N * 14 / 16;
        float ex = X[e], ey = midY(e, 0.38f);
        float er = (shape == Reef.PUFF ? 0.05f : 0.035f) * L * (0.85f + 0.4f * unit(g, 12));
        if (shape == Reef.EEL) { ex = X[N - 1]; ey = midY(N - 1, 0.4f); er = 0.025f * L; }
        p.setColor(CREAM);
        c.drawCircle(ex, ey, er * 1.35f, p);
        p.setColor(INK);
        c.drawCircle(ex, ey, er, p);
        p.setColor(0xFFFFFFFF);
        c.drawCircle(ex + er * 0.3f, ey - er * 0.4f, er * 0.3f, p);
    }

    /** 꼬리 모양을 PART에 만든다. 꼬리 뿌리는 X[0]. */
    private static void tailPath(int type, float L, float ph, float H) {
        float bx = X[0] + 1, by = (YT[0] + YB[0]) / 2;
        float tk = L * 0.2f * (0.8f + H / L), fl = (float) Math.sin(ph) * 0.25f;
        PART.rewind();
        PART.moveTo(bx, by);
        switch (type) {
            case TAIL_FORK:
                PART.lineTo(bx - tk, by - tk * (0.9f - fl));
                PART.lineTo(bx - tk * 0.55f, by + fl * tk * 0.3f);
                PART.lineTo(bx - tk, by + tk * (0.9f + fl));
                break;
            case TAIL_ROUND:
                PART.moveTo(bx, by - tk * 0.2f);
                for (int i = 0; i <= 8; i++) {
                    double a = -1.4 + 2.8 * i / 8;
                    PART.lineTo(bx - tk * 0.2f - tk * 0.8f * (float) Math.cos(a), by + tk * 0.75f * (float) Math.sin(a) + fl * tk * 0.3f);
                }
                PART.lineTo(bx, by + tk * 0.2f);
                break;
            case TAIL_FAN:
                for (int i = 0; i <= 6; i++) {
                    double a = -0.9 + 1.8 * i / 6;
                    PART.lineTo(bx - tk * 1.1f * (float) Math.cos(a), by + tk * 1.1f * (float) Math.sin(a) + fl * tk * 0.3f);
                }
                break;
            default: // 리라
                PART.lineTo(bx - tk * 1.3f, by - tk * 1.2f + fl * tk * 0.3f);
                PART.lineTo(bx - tk * 0.7f, by - tk * 0.2f);
                PART.lineTo(bx - tk * 0.6f, by);
                PART.lineTo(bx - tk * 0.7f, by + tk * 0.2f);
                PART.lineTo(bx - tk * 1.3f, by + tk * 1.2f + fl * tk * 0.3f);
                break;
        }
        PART.close();
    }

    // ---------------------------------------------------------------- 해파리·가오리

    private static void jelly(Canvas c, Paint p, int[] col, float L, float ph) {
        float pulse = 1 + (float) Math.sin(ph * 0.6f) * 0.08f;
        float bw = L * 0.42f * pulse, bh = L * 0.36f / pulse;
        // 리본 촉수: 얇은 종이띠
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        for (int i = 0; i < 4; i++) {
            float sx = (-0.6f + i * 0.4f) * bw;
            p.setStrokeWidth(Math.max(1, L * (i % 2 == 0 ? 0.045f : 0.025f)));
            p.setColor(Poly.alpha(i % 2 == 0 ? col[2] : col[1], 0.85f));
            PART.rewind();
            PART.moveTo(sx, 0);
            for (int k = 1; k <= 5; k++)
                PART.lineTo(sx + (float) Math.sin(ph * 0.9f + i + k * 0.9f) * L * 0.05f, k * L * 0.12f);
            c.drawPath(PART, p);
        }
        p.setStyle(Paint.Style.FILL);
        p.setStrokeCap(Paint.Cap.BUTT);
        // 그림자
        c.save();
        c.translate(sdx, 0.06f * L);
        p.setColor(SHADOW);
        c.drawArc(-bw, -bh, bw, bh, 180, 180, true, p);
        c.restore();
        // 갓: 반원 종이, 왼쪽 반이 밝은 접힌 면
        p.setColor(Poly.alpha(col[0], 0.92f));
        c.drawArc(-bw, -bh, bw, bh, 180, 180, true, p);
        p.setColor(Poly.alpha(Poly.shade(col[0], 1.12f), 0.92f));
        c.drawArc(-bw, -bh, bw, bh, 180, 90, true, p);
        // 갓 가장자리 물결 띠
        p.setColor(Poly.alpha(col[2], 0.85f));
        for (int i = 0; i < 5; i++) {
            float cx = -bw + bw * 0.2f + i * bw * 0.4f;
            c.drawCircle(cx, 0, bw * 0.12f, p);
        }
        // 속 무늬
        p.setColor(Poly.alpha(col[1], 0.6f));
        c.drawCircle(0, -bh * 0.45f, bw * 0.2f, p);
        // 눈
        p.setColor(INK);
        c.drawCircle(-bw * 0.25f, -bh * 0.2f, L * 0.025f, p);
        c.drawCircle(bw * 0.25f, -bh * 0.2f, L * 0.025f, p);
    }

    private static void ray(Canvas c, Paint p, int[] col, float L, float ph, int g) {
        float flap = (float) Math.sin(ph * 0.7f) * 0.18f;
        float nose = L * 0.38f, back = -L * 0.22f, wing = L * 0.30f, cx = L * 0.02f;
        float wy1 = -wing * (1 - flap), wy2 = wing * (1 + flap) * 0.55f;
        // 꼬리 끈
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1, L * 0.025f));
        p.setColor(Poly.shade(col[0], 0.7f));
        c.drawLine(back, 0, back - L * 0.5f, (float) Math.sin(ph) * L * 0.06f, p);
        p.setStyle(Paint.Style.FILL);
        // 그림자 + 연 모양 종이 두 장(위 날개 밝게, 아래 날개 접힌 면)
        PART.rewind();
        PART.moveTo(nose, 0); PART.quadTo(cx + L * 0.12f, wy1 * 0.7f, cx, wy1);
        PART.quadTo(back + L * 0.05f, wy1 * 0.4f, back, 0);
        PART.quadTo(back + L * 0.05f, wy2 * 0.4f, cx, wy2);
        PART.quadTo(cx + L * 0.12f, wy2 * 0.7f, nose, 0);
        PART.close();
        c.save(); c.translate(sdx, 0.07f * L);
        p.setColor(SHADOW); c.drawPath(PART, p);
        c.restore();
        p.setColor(Poly.shade(col[0], 0.84f));
        c.drawPath(PART, p);
        c.save();
        c.clipRect(-L, -L, L, 0);
        p.setColor(col[0]);
        c.drawPath(PART, p);
        c.restore();
        // 등 무늬: 유전자에 따라 점 또는 띠
        p.setColor(Poly.alpha(col[1], 0.85f));
        if ((g & 1) == 0) {
            c.drawCircle(cx - L * 0.02f, wy1 * 0.45f, L * 0.035f, p);
            c.drawCircle(cx + L * 0.09f, wy1 * 0.3f, L * 0.025f, p);
            c.drawCircle(cx - L * 0.1f, wy1 * 0.25f, L * 0.02f, p);
        } else {
            Poly.quad(c, p, cx - L * 0.04f, wy1 * 0.9f, cx + L * 0.02f, wy1 * 0.9f, cx + L * 0.02f, 0, cx - L * 0.04f, 0, Poly.alpha(col[1], 0.7f));
        }
        // 날개 끝 조각
        Poly.tri(c, p, cx, wy1, cx + L * 0.07f, wy1 * 0.72f, cx - L * 0.06f, wy1 * 0.72f, Poly.alpha(col[2], 0.9f));
        // 눈
        p.setColor(CREAM);
        c.drawCircle(nose * 0.6f, -L * 0.04f, L * 0.03f, p);
        p.setColor(INK);
        c.drawCircle(nose * 0.6f, -L * 0.04f, L * 0.02f, p);
    }
}
