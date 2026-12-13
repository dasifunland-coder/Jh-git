package com.jh.idlewarrior;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;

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
        // 접힘선: 실루엣 높이의 가운데쯤을 가로로 한 번 접은 종이 (위는 빛을 받아 밝고, 아래는 그늘)
        int top = h, bot = 0;
        for (int i = 0; i < n; i++) if (in[i]) { int y = i / w; if (y < top) top = y; if (y > bot) bot = y; }
        float fold = top + (bot - top) * 0.46f;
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
                float fy = y - fold;
                if (bot > top + 12) pc = Math.abs(fy) < 0.8f ? shade(pc, 1.10f) : fy < 0 ? shade(pc, 1.05f) : shade(pc, 0.90f);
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

    // ── 키리가미 배경: 지역마다 오린 종이 여러 장을 겹친 디오라마 ──

    /** 하늘 위·아래, 해/달 색, 층 색(먼 → 가까운) */
    private static final int[][] SKY = {
            {0xFFA8D4EC, 0xFFF4EEDC, 0xFFFFF1C8}, {0xFF9CCFC4, 0xFFE6F0DC, 0xFFFFF6DC}, {0xFFF4C2A4, 0xFFFFEBD0, 0xFFFFF4D8},
            {0xFFB8D4F0, 0xFFF2F6FC, 0xFFFFFFFF}, {0xFFB89CC8, 0xFFF4C8C0, 0xFFFFD0A0}};   // 밝은 파스텔(Paper World 종이 바다에 맞춤, 12/13)
    private static final int[][] LAYER = {
            {0xFFB4C4DC, 0xFF9CC49A, 0xFF8CBC88, 0xFF7EB07A},
            {0xFF9CC0B8, 0xFF7EAE98, 0xFF6C9E88, 0xFF5E907A},
            {0xFFE8B090, 0xFFE2A07E, 0xFFEEBC94, 0xFFE8AC86},
            {0xFFBCCCE4, 0xFFD6E2F0, 0xFFE6EEF8, 0xFFF4F8FC},
            {0xFF9C7C9C, 0xFF8E6E88, 0xFF84647C, 0xFF7A5A72}};

    /**
     * Paper World 공용 종이 붓(paperkit). 배경 캐시를 그리는 동안만 쓴다(물감 번짐·종이 섬유·흰 단면·번지는 그림자).
     * 캐시는 크기·지역이 바뀔 때만 다시 그리므로 매 프레임 비용은 없다.
     */
    private static com.jh.paperkit.PaperKit.Brush brush;
    private static final com.jh.paperkit.PaperKit.Focus focus = new com.jh.paperkit.PaperKit.Focus();
    private static int fw, fh;

    private static void useBrush(float d) {
        if (brush == null || brush.d != d) { brush = new com.jh.paperkit.PaperKit.Brush(d); brush.fiberAlpha(100); }   // 밝은 파스텔은 90~110
        brush.reset();
    }

    /** 가장 먼 층: 작게 그려 늘려 붙이는 초점 흐림(섬유는 빼야 안 뭉개진다) */
    private static void far(Canvas c, Paint p, Path path, int col, float sh, float top, float bot) {
        Canvas fc = focus.begin(fw, fh, 0.16f);
        brush.fiber(false);
        sheet(fc, p, path, col, sh, top, bot);
        brush.fiber(true);
        focus.draw(c, 0, 0, 1);
    }

    /** 먼 배경 한 장(픽셀랩 bg_N 대신). bw×bh, 아래끝이 땅과 맞닿는다. */
    static synchronized Bitmap scape(int reg, int bw, int bh) {
        Bitmap b = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Path path = new Path();
        java.util.Random g = new java.util.Random(77 + reg);
        int[] sky = SKY[reg], L = LAYER[reg];
        float u = bh / 240f;   // 높이 240 기준 한 칸
        useBrush(u);
        fw = bw; fh = bh;
        com.jh.paperkit.PaperKit.sky(c, p, bw, bh, com.jh.paperkit.PaperKit.dream(sky[0], 1), com.jh.paperkit.PaperKit.dream(sky[1], 1));
        // 은은한 빛: 해 쪽은 크림빛, 반대쪽은 분홍·라벤더 노을
        float sunX = bw * (0.22f + 0.5f * g.nextFloat());
        p.setShader(new android.graphics.RadialGradient(sunX, bh * 0.2f, bh * 0.75f, 0x55FFF1D6, 0x00FFF1D6, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, bw, bh, p);
        float glowX = sunX < bw / 2f ? bw * 0.9f : bw * 0.1f;
        p.setShader(new android.graphics.RadialGradient(glowX, bh * 0.45f, bh * 0.6f, 0x33F2B8D8, 0x00C9B8F0, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, bw, bh, p);
        p.setShader(null);
        // 해(달): 동그란 종이 한 장
        path.rewind();
        path.addCircle(sunX, bh * 0.2f, 17 * u, Path.Direction.CW);
        sheet(c, p, path, sky[2], 2.5f * u, 0, bh);
        // 구름 종이 (화산은 연기)
        for (int i = 0; i < 4; i++) {
            float cx = bw * (0.1f + 0.24f * i + 0.08f * g.nextFloat()), cy = bh * (0.12f + 0.16f * g.nextFloat()), k = (9 + 6 * g.nextFloat()) * u;
            path.rewind();
            path.addCircle(cx, cy, k, Path.Direction.CW);
            path.addCircle(cx - k * 1.1f, cy + k * 0.35f, k * 0.7f, Path.Direction.CW);
            path.addCircle(cx + k * 1.15f, cy + k * 0.3f, k * 0.75f, Path.Direction.CW);
            path.addRect(cx - k * 1.8f, cy + k * 0.3f, cx + k * 1.9f, cy + k * 1.05f, Path.Direction.CW);
            sheet(c, p, path, reg == 4 ? 0xFFC8B0C4 : mixC(sky[1], 0xFFFFFFFF, 0.55f), 2.2f * u, cy - k, cy + k);
        }
        switch (reg) {
            case 0: {   // 초원: 먼 산 → 성이 선 언덕 → 들판 두 겹
                ridge(path, bw, bh, 0.52f, 0.16f, 3, g, true); far(c, p, path, L[0], 3 * u, bh * 0.3f, bh);
                ridge(path, bw, bh, 0.66f, 0.07f, 2, g, false);
                castle(path, bw * 0.68f, bh * 0.6f, u);
                sheet(c, p, path, L[1], 3.5f * u, bh * 0.4f, bh);
                ridge(path, bw, bh, 0.8f, 0.05f, 3, g, false); sheet(c, p, path, L[2], 4 * u, bh * 0.7f, bh);
                ridge(path, bw, bh, 0.92f, 0.04f, 4, g, false); sheet(c, p, path, L[3], 4.5f * u, bh * 0.85f, bh);
                break;
            }
            case 1: {   // 숲: 먼 능선 → 전나무 세 겹 (성탑 하나)
                ridge(path, bw, bh, 0.5f, 0.1f, 2, g, false); far(c, p, path, L[0], 3 * u, bh * 0.4f, bh);
                ridge(path, bw, bh, 0.68f, 0.03f, 2, g, false); pines(path, bw, bh * 0.68f, 18 * u, 46 * u, g); tower(path, bw * 0.86f, bh * 0.66f, u);
                sheet(c, p, path, L[1], 3.5f * u, bh * 0.45f, bh);
                ridge(path, bw, bh, 0.8f, 0.03f, 3, g, false); pines(path, bw, bh * 0.8f, 24 * u, 54 * u, g); sheet(c, p, path, L[2], 4 * u, bh * 0.6f, bh);
                ridge(path, bw, bh, 0.94f, 0.03f, 3, g, false); pines(path, bw, bh * 0.94f, 30 * u, 50 * u, g); sheet(c, p, path, L[3], 4.5f * u, bh * 0.75f, bh);
                break;
            }
            case 2: {   // 사막: 탁자 바위 → 모래 언덕 두 겹
                ridge(path, bw, bh, 0.72f, 0.02f, 2, g, false); mesa(path, bw * 0.62f, bh * 0.72f, 120 * u, 70 * u); mesa(path, bw * 0.2f, bh * 0.72f, 60 * u, 34 * u);
                far(c, p, path, L[0], 3 * u, bh * 0.4f, bh);
                ridge(path, bw, bh, 0.78f, 0.05f, 2, g, false); sheet(c, p, path, L[1], 3.5f * u, bh * 0.7f, bh);
                ridge(path, bw, bh, 0.86f, 0.06f, 2, g, false); sheet(c, p, path, L[2], 4 * u, bh * 0.78f, bh);
                ridge(path, bw, bh, 0.95f, 0.04f, 3, g, false); sheet(c, p, path, L[3], 4.5f * u, bh * 0.88f, bh);
                break;
            }
            case 3: {   // 설원: 뾰족 봉우리(흰 눈 모자) → 눈 언덕
                ridge(path, bw, bh, 0.55f, 0.3f, 2, g, true); far(c, p, path, L[0], 3 * u, bh * 0.2f, bh);
                ridge(path, bw, bh, 0.7f, 0.06f, 2, g, false); pines(path, bw * 0.4f, bh * 0.7f, 10 * u, 26 * u, g); sheet(c, p, path, L[1], 3.5f * u, bh * 0.55f, bh);
                ridge(path, bw, bh, 0.82f, 0.05f, 3, g, false); sheet(c, p, path, L[2], 4 * u, bh * 0.72f, bh);
                ridge(path, bw, bh, 0.94f, 0.03f, 3, g, false); sheet(c, p, path, L[3], 4.5f * u, bh * 0.86f, bh);
                break;
            }
            default: {  // 화산: 먼 능선 → 큰 화산(용암 줄기) → 검은 바위 겹
                ridge(path, bw, bh, 0.62f, 0.12f, 3, g, true); far(c, p, path, L[0], 3 * u, bh * 0.4f, bh);
                float vx = bw * 0.66f, vy = bh * 0.3f;
                path.rewind();
                path.moveTo(vx - 150 * u, bh); path.lineTo(vx - 22 * u, vy); path.lineTo(vx - 8 * u, vy + 6 * u); path.lineTo(vx + 6 * u, vy - 2 * u); path.lineTo(vx + 22 * u, vy + 3 * u); path.lineTo(vx + 160 * u, bh); path.close();
                sheet(c, p, path, L[1], 4 * u, vy, bh);
                // 용암: 꼭대기에서 흘러내리는 주황 종이 띠
                p.setColor(0xFFFF8A3A);
                for (int i = 0; i < 3; i++) {
                    path.rewind();
                    float x0 = vx - 10 * u + i * 10 * u, wd = 3.2f * u;
                    path.moveTo(x0 - wd, vy + 4 * u);
                    path.quadTo(x0 - 18 * u + i * 16 * u, vy + 50 * u, x0 - 30 * u + i * 30 * u, vy + 95 * u);
                    path.lineTo(x0 - 30 * u + i * 30 * u + wd * 1.6f, vy + 95 * u);
                    path.quadTo(x0 - 18 * u + i * 16 * u + wd * 2, vy + 50 * u, x0 + wd, vy + 4 * u);
                    path.close();
                    sheet(c, p, path, i == 1 ? 0xFFFFB45A : 0xFFFF7A2E, 1.5f * u, vy, vy + 95 * u);
                }
                ridge(path, bw, bh, 0.82f, 0.06f, 4, g, true); sheet(c, p, path, L[2], 4 * u, bh * 0.7f, bh);
                ridge(path, bw, bh, 0.94f, 0.04f, 5, g, true); sheet(c, p, path, L[3], 4.5f * u, bh * 0.85f, bh);
                break;
            }
        }
        brush.grainOver(c, 0, 0, bw, bh, false);   // 티끌결
        return b;
    }

    /** 땅 띠(전장·소품이 서는 곳)를 종이 몇 장으로: 뒤 땅 → 길 리본 → 앞 땅. 위쪽 끝은 찢은 종이(흰 섬유). */
    static synchronized Bitmap ground(int[] col, int gw, int gh, float roadMid, float roadHalf, float fadeH, int reg) {
        Bitmap b = Bitmap.createBitmap(gw, gh, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Path path = new Path();
        java.util.Random g = new java.util.Random(300 + reg);
        float u = Math.max(1, fadeH / 10f);
        useBrush(1f);   // 땅 띠는 두 배로 늘려 붙이므로 흰 단면이 굵어지지 않게 1
        // 뒤 땅: 찢은 위쪽 끝(흰 종이 단면은 붓이 넣는다)
        torn(path, gw, gh, fadeH * 0.55f, fadeH * 0.35f, g, u);
        sheet(c, p, path, col[2], 2.5f * u, fadeH * 0.3f, gh);
        // 길 위쪽 땅 한 겹
        wave(path, gw, gh, roadMid - roadHalf - 5 * u, 2.4f * u, g);
        sheet(c, p, path, col[3], 2.5f * u, roadMid - roadHalf - 8 * u, gh);
        // 길: 밝은 종이 리본(위·아래 가장자리가 물결), 아래로 그림자
        path.rewind();
        int N = 40;
        float[] top = new float[N + 1];
        for (int i = 0; i <= N; i++) top[i] = roadMid - roadHalf + (float) Math.sin(i * 0.9 + reg) * 1.6f * u + (g.nextFloat() - 0.5f) * 1.6f * u;
        path.moveTo(0, top[0]);
        for (int i = 1; i <= N; i++) path.lineTo(gw * i / (float) N, top[i]);
        for (int i = N; i >= 0; i--) path.lineTo(gw * i / (float) N, roadMid + roadHalf + (float) Math.sin(i * 0.7 + reg * 2) * 2 * u + (g.nextFloat() - 0.5f) * 1.6f * u);
        path.close();
        sheet(c, p, path, col[6], 2.2f * u, roadMid - roadHalf, roadMid + roadHalf);
        // 길 바퀴 자국 두 줄(접힌 선처럼 옅게)
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(0.8f * u); p.setColor(shade(col[5], 0.9f) & 0x88FFFFFF);
        c.drawLine(0, roadMid - roadHalf * 0.35f, gw, roadMid - roadHalf * 0.3f, p);
        c.drawLine(0, roadMid + roadHalf * 0.3f, gw, roadMid + roadHalf * 0.35f, p);
        p.setStyle(Paint.Style.FILL);
        // 앞 땅 두 겹 (아래로 갈수록 어둡게)
        wave(path, gw, gh, roadMid + roadHalf + 6 * u, 3 * u, g);
        sheet(c, p, path, col[1], 3 * u, roadMid + roadHalf, gh);
        wave(path, gw, gh, gh * 0.82f, 4 * u, g);
        sheet(c, p, path, col[0], 3.5f * u, gh * 0.8f, gh);
        brush.grainOver(c, 0, 0, gw, gh, true);
        return b;
    }

    /**
     * 종이 한 장: paperkit 붓으로 번지는 그림자 5겹 → 흰 종이 단면 → 위 밝고 아래 어두운 면 → 물감 번짐·종이 섬유 → 옅은 테두리.
     * 색은 몽환 파스텔 쪽으로(PaperKit.dream). sh는 그림자 길이(px)
     */
    static void sheet(Canvas c, Paint p, Path path, int col, float sh, float top, float bot) {
        path.op(new Path(), Path.Op.UNION);   // 겹친 조각(구름 동그라미·나무 단)을 한 장으로 합쳐 안쪽 선이 안 보이게
        brush.sheet(c, path, com.jh.paperkit.PaperKit.dream(col, 1), sh / brush.d * 0.8f, top, Math.max(1, bot - top));
    }

    private static void ridge(Path path, int bw, int bh, float base, float amp, int freq, java.util.Random g, boolean sharp) {
        path.rewind();
        int N = sharp ? 9 + freq * 2 : 24;
        float ph = g.nextFloat() * 6.28f, ph2 = g.nextFloat() * 6.28f;
        path.moveTo(-10, bh + 10);
        float px = -10, py = 0;
        for (int i = 0; i <= N; i++) {
            float x = -10 + (bw + 20) * i / (float) N;
            float v = (float) (Math.sin(x / bw * freq * 6.28 + ph) * 0.6 + Math.sin(x / bw * freq * 13.1 + ph2) * 0.3);
            if (sharp) v += (g.nextFloat() - 0.5f) * 0.6f;
            float y = bh * (base - amp * (v * 0.5f + 0.5f));
            if (i == 0) path.lineTo(x, y);
            else if (sharp) path.lineTo(x, y);
            else path.quadTo(px, py, (px + x) / 2, (py + y) / 2);
            px = x; py = y;
        }
        path.lineTo(bw + 10, py);
        path.lineTo(bw + 10, bh + 10);
        path.close();
    }

    private static void wave(Path path, int gw, int gh, float y0, float amp, java.util.Random g) {
        path.rewind();
        path.moveTo(0, gh + 2);
        float ph = g.nextFloat() * 6.28f;
        int N = Math.max(12, gw / 24);
        for (int i = 0; i <= N; i++) {
            float x = gw * i / (float) N;
            path.lineTo(x, y0 + (float) Math.sin(i * 0.8 + ph) * amp + (g.nextFloat() - 0.5f) * amp * 0.6f);
        }
        path.lineTo(gw, gh + 2);
        path.close();
    }

    private static void torn(Path path, int gw, int gh, float y0, float amp, java.util.Random g, float u) {
        path.rewind();
        path.moveTo(0, gh + 2);
        int N = Math.max(30, (int) (gw / (2.2f * u)));
        float ph = g.nextFloat() * 6.28f;
        for (int i = 0; i <= N; i++) {
            float x = gw * i / (float) N;
            path.lineTo(x, y0 + (float) Math.sin(i * 0.11 + ph) * amp + (g.nextFloat() - 0.5f) * 1.4f * u);   // 크게 출렁 + 잘게 톱니(찢긴 섬유)
        }
        path.lineTo(gw, gh + 2);
        path.close();
    }

    private static void pines(Path path, float bw, float y, float wd, float ht, java.util.Random g) {
        for (float x = -wd; x < bw + wd; x += wd * (0.7f + 0.5f * g.nextFloat())) {
            float hh = ht * (0.65f + 0.45f * g.nextFloat()), ww = wd * 0.55f;
            for (int k = 0; k < 3; k++) {   // 세 단으로 겹친 전나무
                float ty = y - hh * (0.35f + 0.3f * k), by = y - hh * 0.3f * k + 2;
                path.moveTo(x - ww * (1 - k * 0.22f), by);
                path.lineTo(x, ty - hh * 0.2f);
                path.lineTo(x + ww * (1 - k * 0.22f), by);
                path.close();
            }
            path.addRect(x - ww * 0.12f, y - hh * 0.1f, x + ww * 0.12f, y + 4, Path.Direction.CW);
        }
    }

    private static void castle(Path path, float x, float y, float u) {
        tower(path, x - 22 * u, y, u);
        tower(path, x + 22 * u, y, u);
        path.addRect(x - 22 * u, y - 22 * u, x + 22 * u, y + 8 * u, Path.Direction.CW);
        for (int i = 0; i < 5; i++) path.addRect(x - 20 * u + i * 9 * u, y - 27 * u, x - 15 * u + i * 9 * u, y - 21 * u, Path.Direction.CW);
    }

    private static void tower(Path path, float x, float y, float u) {
        path.addRect(x - 7 * u, y - 40 * u, x + 7 * u, y + 8 * u, Path.Direction.CW);
        for (int i = 0; i < 3; i++) path.addRect(x - 7 * u + i * 5.5f * u, y - 45 * u, x - 4 * u + i * 5.5f * u, y - 39 * u, Path.Direction.CW);
    }

    private static void mesa(Path path, float x, float y, float wd, float ht) {
        path.moveTo(x - wd / 2, y + 4);
        path.lineTo(x - wd * 0.36f, y - ht * 0.6f);
        path.lineTo(x - wd * 0.3f, y - ht);
        path.lineTo(x + wd * 0.26f, y - ht);
        path.lineTo(x + wd * 0.32f, y - ht * 0.55f);
        path.lineTo(x + wd / 2, y + 4);
        path.close();
    }

    // ── 장식: 마스킹테이프·말린 모서리 ──

    static final int TAPE_PINK = 0xFFF6A6B8, TAPE_LAV = 0xFFB9A7E8, TAPE_MINT = 0xFF9FE3CF, TAPE_BUTTER = 0xFFFBE38E;

    /** 마스킹테이프 한 조각(가운데 cx,cy, 각도 deg): 반투명, 사선 결, 톱니 끝 */
    static void tape(Canvas c, Paint p, Path path, float cx, float cy, float tw, float th, float deg, int col) {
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
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        c.save(); c.translate(0, th * 0.12f); p.setColor(0x22000000); c.drawPath(path, p); c.restore();
        p.setColor((0xE0 << 24) | (col & 0xFFFFFF));
        c.drawPath(path, p);
        c.save();
        c.clipPath(path);
        p.setColor(0x2CFFFFFF);
        for (float x = x0; x < x1; x += th * 0.55f) {
            path.rewind();
            path.moveTo(x, y0); path.lineTo(x + th * 0.18f, y0); path.lineTo(x + th * 0.5f, y1); path.lineTo(x + th * 0.32f, y1); path.close();
            c.drawPath(path, p);
        }
        c.restore();
        c.restore();
    }

    /** 화면 오른쪽 아래 귀퉁이가 살짝 말려 올라간 종이(벽지) */
    static void curl(Canvas c, Paint p, Path path, float w, float h, float k) {
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        // 말려서 드러난 뒤쪽 벽(어두운 삼각)
        path.rewind(); path.moveTo(w - k, h); path.lineTo(w, h - k); path.lineTo(w, h); path.close();
        p.setColor(0xFF2A221C); c.drawPath(path, p);
        // 말린 종이 뒷면 그림자 → 뒷면(크림, 접힌 쪽이 밝음)
        path.rewind(); path.moveTo(w - k, h); path.lineTo(w, h - k); path.lineTo(w - k * 0.86f, h - k * 0.86f); path.close();
        c.save(); c.translate(-k * 0.06f, -k * 0.06f); p.setColor(0x40000000); c.drawPath(path, p); c.restore();
        p.setColor(0xFF000000);
        p.setShader(new LinearGradient(w - k * 0.5f, h - k * 0.5f, w - k * 0.86f, h - k * 0.86f, 0xFFD9CCB2, CREAM, Shader.TileMode.CLAMP));
        c.drawPath(path, p);
        p.setShader(null);
    }

    static int shade(int c, float k) {
        int r = clamp8(Math.round(((c >> 16) & 255) * k)), g = clamp8(Math.round(((c >> 8) & 255) * k)), b = clamp8(Math.round((c & 255) * k));
        return (c & 0xFF000000) | (r << 16) | (g << 8) | b;
    }

    private static int mixC(int a, int b, float k) { return mix(a, b, k); }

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
