package com.jh.idlewarrior;

import android.graphics.Bitmap;

/**
 * 페이퍼(종이 오려 붙인) 아트풍. 그림 파일은 그대로 두고, 불러올 때 코드로 종이 인형처럼 바꾼다.
 * - 도트를 한 번 쪼개(Scale2x) 계단을 줄이고
 * - 실루엣 바깥에 크림색 오림 테두리(가위로 오린 흰 여백)를 두르고
 * - 그 아래에 종이가 살짝 뜬 그림자를 깔고
 * - 안쪽 색은 인쇄한 종이처럼 살짝 바래게, 전체에 종이 결(잔 얼룩·섬유 줄)을 입힌다.
 * 움직임은 BattleView가 프레임 대신 정지 그림을 관절처럼 기울이고 스톱모션처럼 떨게 한다(jit).
 * ON을 false로 두면 예전 도트 모습으로 돌아간다.
 */
final class Paper {
    private Paper() {}

    /** 페이퍼 모드. false면 모든 처리가 꺼지고 예전 도트 그대로. */
    static boolean ON = true;

    static final int CREAM = 0xFFF8F1E2, EDGE = 0xFFD2C4A8;

    /** 캐릭터·몬스터·소품용: 오림 테두리 + 그림자 + 종이 결. border는 원본 도트 칸 기준 테두리 두께. */
    static Bitmap cut(Bitmap src, float border) {
        if (src == null) return null;
        int w0 = src.getWidth(), h0 = src.getHeight();
        int[] p0 = new int[w0 * h0];
        src.getPixels(p0, 0, w0, 0, 0, w0, h0);
        int s = Math.max(w0, h0) <= 96 ? 2 : 1;   // 작은 그림만 쪼갠다(메모리)
        int[] p = s == 2 ? BattleView.scale2x(p0, w0, h0) : p0;
        int w = w0 * s, h = h0 * s;
        int[] out = cutPixels(p, w, h, border * s, 2.4f * s);
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        b.setPixels(out, 0, w, 0, 0, w, h);
        return b;
    }

    /** 순수 계산부(테스트용). R: 테두리 반지름(px), sh: 그림자가 아래로 처지는 거리(px). */
    static int[] cutPixels(int[] p, int w, int h, float R, float sh) {
        int n = w * h;
        boolean[] in = new boolean[n];
        for (int i = 0; i < n; i++) in[i] = (p[i] >>> 24) > 100;
        int rad = (int) Math.ceil(R + 3.5f);
        float[] d = dist(in, w, h, rad);
        int[] o = new int[n];
        int shi = Math.round(sh);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int i = y * w + x;
            // 맨 아래: 그림자(테두리 모양을 아래로 끌어내려 흐리게)
            float ds = y - shi >= 0 ? d[(y - shi) * w + x] : 99;
            float sa = clamp((R + 3f - ds) / 3.4f) * 0.42f;
            int col = sa > 0 ? argb(sa, 0x2A1E12) : 0;
            // 가운데: 오림 테두리 (바깥 가장자리는 가위 자국처럼 살짝 어둡게)
            float di = d[i];
            float ba = clamp(R + 0.5f - di);
            if (ba > 0) {
                float edge = clamp((di - (R - 1.6f)) / 1.6f);
                int bc = mix(CREAM, EDGE, edge * 0.8f);
                bc = grain(bc, x, y, 5);
                col = over(argb(ba, bc & 0xFFFFFF), col);
            }
            // 맨 위: 원래 그림 (인쇄 종이처럼 살짝 바래고 결이 보이게)
            int c = p[i];
            int a = c >>> 24;
            if (a > 0) {
                int pc = grain(fade(c | 0xFF000000), x, y, 9);
                col = over((a << 24) | (pc & 0xFFFFFF), col);
            }
            o[i] = col;
        }
        return o;
    }

    /** 배경·땅 띠용: 테두리 없이 바랜 색 + 종이 결만. */
    static Bitmap grainOnly(Bitmap src) {
        if (src == null) return null;
        int w = src.getWidth(), h = src.getHeight();
        int[] p = new int[w * h];
        src.getPixels(p, 0, w, 0, 0, w, h);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int i = y * w + x, a = p[i] >>> 24;
            if (a == 0) continue;
            p[i] = (a << 24) | (grain(fade(p[i] | 0xFF000000), x, y, 6) & 0xFFFFFF);
        }
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        b.setPixels(p, 0, w, 0, 0, w, h);
        return b;
    }

    /** 스톱모션 떨림(도). 1초에 8번 자세가 바뀌는 것처럼 살짝 비뚤어진다. seed로 개체마다 다르게. */
    static float jit(double t, float seed) {
        if (!ON) return 0;
        int k = (int) Math.floor(t * 8 + seed * 3.7);
        return (hash(k, (int) (seed * 131), 7) / 255f - 0.5f) * 3.2f;
    }

    // ── 계산 도우미 ──

    /** 실루엣까지의 거리(밖은 양수, 안은 0). rad 밖은 99. */
    private static float[] dist(boolean[] in, int w, int h, int rad) {
        float[] d = new float[w * h];
        java.util.Arrays.fill(d, 99);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            if (!in[y * w + x]) continue;
            d[y * w + x] = 0;
            // 안쪽 칸은 건너뛴다: 바깥 칸에서 가장 가까운 실루엣 칸은 늘 가장자리 칸이다
            if (x > 0 && y > 0 && x < w - 1 && y < h - 1 && in[y * w + x - 1] && in[y * w + x + 1] && in[(y - 1) * w + x] && in[(y + 1) * w + x]) continue;
            int x0 = Math.max(0, x - rad), x1 = Math.min(w - 1, x + rad), y0 = Math.max(0, y - rad), y1 = Math.min(h - 1, y + rad);
            for (int yy = y0; yy <= y1; yy++) for (int xx = x0; xx <= x1; xx++) {
                int j = yy * w + xx;
                float dx = xx - x, dy = yy - y, v = in[j] ? 0 : (float) Math.sqrt(dx * dx + dy * dy);
                if (v < d[j]) d[j] = v;
            }
        }
        return d;
    }

    /** 인쇄 종이: 아주 어두운 칸은 먹색으로 띄우고, 채도를 조금 줄이고, 종이색 쪽으로 살짝 당긴다. */
    static int fade(int c) {
        int r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
        int l = (r * 3 + g * 6 + b) / 10;
        r = l + (r - l) * 85 / 100; g = l + (g - l) * 85 / 100; b = l + (b - l) * 85 / 100;
        r = 22 + r * 225 / 255; g = 18 + g * 226 / 255; b = 14 + b * 222 / 255;   // 먹은 완전한 검정이 아니다
        return 0xFF000000 | (clamp8(r) << 16) | (clamp8(g) << 8) | clamp8(b);
    }

    /** 종이 결: 칸마다 고정된 잔 얼룩 + 가로 섬유 줄. */
    static int grain(int c, int x, int y, int amt) {
        int n = hash(x, y, 1) - 128;                 // 잔 얼룩
        int f = hash(x / 5, y, 3) - 128;             // 가로로 길게 이어지는 섬유
        int v = (n * amt + f * amt / 3) / 128;
        int r = clamp8(((c >> 16) & 255) + v), g = clamp8(((c >> 8) & 255) + v), b = clamp8((c & 255) + v - v / 4);
        return (c & 0xFF000000) | (r << 16) | (g << 8) | b;
    }

    static int hash(int x, int y, int k) {
        int h = x * 374761393 + y * 668265263 + k * 1442695041;
        h = (h ^ (h >>> 13)) * 1274126177;
        return (h ^ (h >>> 16)) & 255;
    }

    private static float clamp(float v) { return v < 0 ? 0 : v > 1 ? 1 : v; }
    private static int clamp8(int v) { return v < 0 ? 0 : v > 255 ? 255 : v; }
    private static int argb(float a, int rgb) { return (Math.round(a * 255) << 24) | (rgb & 0xFFFFFF); }

    private static int mix(int a, int b, float k) {
        int r = Math.round(((a >> 16) & 255) * (1 - k) + ((b >> 16) & 255) * k);
        int g = Math.round(((a >> 8) & 255) * (1 - k) + ((b >> 8) & 255) * k);
        int bl = Math.round((a & 255) * (1 - k) + (b & 255) * k);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    /** src를 dst 위에 덮는다(곱하지 않은 알파). */
    static int over(int src, int dst) {
        int sa = src >>> 24, da = dst >>> 24;
        if (sa == 255 || da == 0) return src;
        if (sa == 0) return dst;
        float a = sa / 255f, b = da / 255f * (1 - a), oa = a + b;
        int r = Math.round((((src >> 16) & 255) * a + ((dst >> 16) & 255) * b) / oa);
        int g = Math.round((((src >> 8) & 255) * a + ((dst >> 8) & 255) * b) / oa);
        int bl = Math.round(((src & 255) * a + (dst & 255) * b) / oa);
        return (Math.round(oa * 255) << 24) | (r << 16) | (g << 8) | bl;
    }
}
