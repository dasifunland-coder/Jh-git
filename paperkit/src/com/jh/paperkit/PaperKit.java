package com.jh.paperkit;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * Paper World 공용 종이 아트 라이브러리(모든 장소·게임이 같이 쓴다). 그림 파일 없이 코드로만.
 * 기준 그림은 종이 바다 v10(sea/ PaperArt): 종이 섬유·물감 번짐·흰 종이 단면·번지는 그림자·
 * 먼 층 초점 흐림·맨 앞 흐린 잎·일렁이는 물빛·몽환 파스텔·빛 알갱이(보케).
 *
 * 쓰는 법(자세히는 paperkit/README.md):
 *  - 정적 함수: 색(mix·shade·alpha·dream), 타일(fiber·dye·caustic·speck·mote), 모양(hill·tape·sky), 간단 종이 layer
 *  - {@link Brush}: 장면 하나당 하나. sheet()=v10 종이 한 장(캐시 그림 안에서), grainOver()=화면 종이결
 *  - {@link Focus}: 작게 그려 늘려 붙이는 초점 흐림(먼 층·맨 앞 잎)
 *  - {@link Bokeh}: 천천히 떠오르는 빛 알갱이(매 프레임, 할당 없음)
 *  - {@link Caustics}: 바닥에 일렁이는 빛 그물(매 프레임, 할당 없음)
 *
 * 배터리 규칙: 무거운 것(sheet·Focus·타일 만들기)은 배경 캐시 비트맵을 다시 그릴 때만. 매 프레임엔 Bokeh·Caustics·캐시 붙이기만.
 * 타일 비트맵은 한 번 만들어 앱 전체가 나눠 쓴다(같은 크기면 같은 비트맵).
 */
public final class PaperKit {
    private PaperKit() { }

    /** 이 라이브러리 판. 크게 바뀌면 올리고 README에 적는다 */
    public static final int VERSION = 2;

    // ───────────────────────────── 색

    public static int mix(int a, int b, float t) {
        t = Math.max(0, Math.min(1, t));
        int aa = (a >>> 24), ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
        int ba = (b >>> 24), br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        return ((int) (aa + (ba - aa) * t) << 24) | ((int) (ar + (br - ar) * t) << 16) | ((int) (ag + (bg - ag) * t) << 8) | (int) (ab + (bb - ab) * t);
    }

    /** 밝기: k<1 곱해서 어둡게, k>1 흰색 쪽으로 (k-1)만큼(1.45 = 45% 흰색). 종이 바다 Poly.shade와 같은 값 */
    public static int shade(int c, float k) {
        int a = c >>> 24, r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
        if (k >= 1) {
            float t = k - 1;
            r += (int) ((255 - r) * t); g += (int) ((255 - g) * t); b += (int) ((255 - b) * t);
        } else {
            r = (int) (r * k); g = (int) (g * k); b = (int) (b * k);
        }
        return (a << 24) | (cl(r) << 16) | (cl(g) << 8) | cl(b);
    }

    private static int cl(int v) { return v < 0 ? 0 : Math.min(255, v); }

    public static int alpha(int c, int a) { return (c & 0x00FFFFFF) | (Math.max(0, Math.min(255, a)) << 24); }

    public static int alpha(int c, float a) { return alpha(c, (int) (a * 255)); }

    /** 몽환 파스텔: 라벤더 쪽으로 살짝 + 조금 밝게(k 0~1). 종이 바다와 같은 값 */
    public static int dream(int col, float k) { return shade(mix(col, 0xFFC9B8F0, 0.12f * k), 1f + 0.04f * k); }

    public static float lum(int c) { return (((c >> 16) & 255) * 0.3f + ((c >> 8) & 255) * 0.59f + (c & 255) * 0.11f) / 255f; }

    // ───────────────────────────── 타일(이음매 없음, 한 번 만들어 나눠 씀)

    private static final Map<String, Bitmap> TILES = new HashMap<>();

    private static synchronized Bitmap cached(String key) { return TILES.get(key); }

    private static synchronized Bitmap keep(String key, Bitmap b) {
        Bitmap old = TILES.get(key);
        if (old != null) return old;
        TILES.put(key, b);
        return b;
    }

    /**
     * 종이 섬유 타일(n×n, 회색 128 기준 요철). 잔결 + 세로·가로 섬유 + 은은한 구김을 왼쪽 위 낮은 빛으로 엠보스.
     * OVERLAY로 입힌다({@link #fiberPaint}). 종이 바다는 n=192.
     */
    public static Bitmap fiber(int n) {
        String key = "fiber" + n;
        Bitmap b = cached(key);
        if (b != null) return b;
        float[] hgt = fiberHeight(n);
        int[] px = new int[n * n];
        for (int i = 0; i < px.length; i++) {
            int c = Math.max(0, Math.min(255, (int) (128 + hgt[i] * 128)));
            px[i] = 0xFF000000 | (c << 16) | (c << 8) | c;
        }
        return keep(key, make(px, n));
    }

    /**
     * 같은 섬유를 보통 그리기(SRC_OVER)용으로: 밝은 곳은 흰색, 어두운 곳은 갈색 잉크, 세기는 알파.
     * 화면 위젯·Drawable처럼 OVERLAY를 쓰기 곤란한 곳에 덮는다. strength 1이면 OVERLAY 150과 비슷
     */
    public static Bitmap fiberAlpha(int n, float strength) {
        String key = "fiberA" + n + "_" + (int) (strength * 100);
        Bitmap b = cached(key);
        if (b != null) return b;
        float[] hgt = fiberHeight(n);
        int[] px = new int[n * n];
        for (int i = 0; i < px.length; i++) {
            float v = hgt[i];
            int a = Math.min(255, (int) (Math.abs(v) * 150 * strength));
            px[i] = (a << 24) | (v > 0 ? 0xFFFFFF : 0x3A2410);
        }
        return keep(key, make(px, n));
    }

    private static float[] fiberHeight(int n) {
        float[] hgt = new float[n * n];
        Random g = new Random(13);
        addNoise(hgt, n, g, 48, 48, 0.55f);   // 잔결
        addNoise(hgt, n, g, 96, 96, 0.30f);
        addNoise(hgt, n, g, 12, 96, 0.35f);   // 세로 섬유
        addNoise(hgt, n, g, 96, 12, 0.20f);   // 가로 섬유
        addNoise(hgt, n, g, 3, 3, 1.4f);      // 구김
        addNoise(hgt, n, g, 6, 6, 0.6f);
        float[] out = new float[n * n];
        float lx = -0.6f, ly = -0.6f;
        for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) {
            float dx = hgt[y * n + (x + 1) % n] - hgt[y * n + (x + n - 1) % n];
            float dy = hgt[((y + 1) % n) * n + x] - hgt[((y + n - 1) % n) * n + x];
            out[y * n + x] = -(dx * lx + dy * ly) * 6f;
        }
        return out;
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
     * 물감 번짐 타일(n×n, 알파): 큰 얼룩과 작은 얼룩을 겹친 값 노이즈. 밝은 얼룩은 흰색, 어두운 얼룩은 보라 먹.
     * 종이 한 장마다 위치를 엇갈려 덮으면 단색 대신 손으로 물들인 색종이처럼 보인다. 종이 바다는 n=128
     */
    public static Bitmap dye(int n) {
        String key = "dye" + n;
        Bitmap bm = cached(key);
        if (bm != null) return bm;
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
        return keep(key, make(px, n));
    }

    /**
     * 빛 그물 타일(n×n, 흰색+알파): 감싸 도는 보로노이 칸 경계(F2−F1 작은 곳)를 밝게.
     * 물결이 빛을 모아 바닥에 그리는 무늬. SCREEN으로 두 겹 엇갈려 흘린다({@link Caustics}). 종이 바다는 n=160
     */
    public static Bitmap caustic(int n) {
        String key = "cau" + n;
        Bitmap bm = cached(key);
        if (bm != null) return bm;
        int cells = 5;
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
            float e = (f2 - f1) * cells;
            float k = Math.max(0, 1 - e / 0.15f);
            k = k * k * (3 - 2 * k);
            px[y * n + x] = ((int) (k * 255) << 24) | 0xFFFFFF;
        }
        return keep(key, make(px, n));
    }

    /** 종이 티끌 타일(n×n, 알파): 밝고 어두운 점이 섞인 옅은 잡음. 종이 바다 화면 종이결은 n=64 */
    public static Bitmap speck(int n) {
        String key = "speck" + n;
        Bitmap bm = cached(key);
        if (bm != null) return bm;
        int[] px = new int[n * n];
        Random g = new Random(5);
        for (int i = 0; i < px.length; i++) {
            float v = (float) g.nextGaussian();
            int a = Math.min(30, (int) (Math.abs(v) * 10));
            px[i] = (a << 24) | (v > 0 ? 0xFFFFFF : 0x2A1E10);
        }
        return keep(key, make(px, n));
    }

    /** 가운데가 밝고 가장자리로 사라지는 부드러운 원(64×64). 보케·반딧불 빛 */
    public static Bitmap mote(int col) {
        String key = "mote" + Integer.toHexString(col);
        Bitmap bm = cached(key);
        if (bm != null) return bm;
        int n = 64;
        int[] px = new int[n * n];
        for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) {
            float dx = (x + 0.5f) / n * 2 - 1, dy = (y + 0.5f) / n * 2 - 1, r = (float) Math.sqrt(dx * dx + dy * dy);
            float a = r >= 1 ? 0 : (1 - r) * (1 - r) * (0.6f + 0.4f * (1 - r));
            px[y * n + x] = ((int) (a * 255) << 24) | (col & 0xFFFFFF);
        }
        return keep(key, make(px, n));
    }

    private static Bitmap make(int[] px, int n) {
        Bitmap b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
        b.setPixels(px, 0, n, 0, 0, n, n);
        return b;
    }

    // ───────────────────────────── 물감(Paint) 만들기: 장면이 한 번 만들어 들고 있는다

    public static Paint tilePaint(Bitmap tile) {
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
        p.setShader(new BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));
        return p;
    }

    /** 종이 섬유 OVERLAY 물감(종이 바다: n 192, alpha 150) */
    public static Paint fiberPaint(int n, int alpha) {
        Paint p = tilePaint(fiber(n));
        p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.OVERLAY));
        p.setAlpha(alpha);
        return p;
    }

    /** 빛 그물 SCREEN 물감(알파는 그릴 때 정함) */
    public static Paint causticPaint(int n) {
        Paint p = tilePaint(caustic(n));
        p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SCREEN));
        return p;
    }

    /** 이미 그린 것 위에만 입히는 물감(SRC_ATOP): 투명 바탕 캐시에서 종이 위에만 결을 넣을 때 */
    public static Paint atop(Paint tile) {
        Paint p = new Paint(tile);
        p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP));
        return p;
    }

    // ───────────────────────────── 모양

    /** 위쪽이 물결인 언덕 모양(바닥까지 닫힘). phase로 모양을 바꾼다 */
    public static Path hill(Path path, float l, float r, float baseY, float amp, float waves, float phase, float bottom) {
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

    /** 반투명 마스킹테이프(양 끝 지그재그 + 위쪽 옅은 빛띠). 가운데 (cx,cy), 각도 deg */
    public static void tape(Canvas c, Paint p, Path path, float d, float cx, float cy, float w, float h, float deg, int col) {
        c.save();
        c.rotate(deg, cx, cy);
        path.rewind();
        float l = cx - w / 2, r = cx + w / 2, t = cy - h / 2, b = cy + h / 2;
        path.moveTo(l, t);
        path.lineTo(r, t);
        for (int i = 1; i <= 4; i++) path.lineTo(r + (i % 2 == 0 ? 0 : -2.2f * d), t + h * i / 4f);
        path.lineTo(l, b);
        for (int i = 3; i >= 0; i--) path.lineTo(l + (i % 2 == 0 ? 0 : 2.2f * d), t + h * i / 4f);
        path.close();
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(col);
        c.drawPath(path, p);
        p.setColor(0x26FFFFFF);
        c.drawRect(l + 3 * d, t + h * 0.15f, r - 3 * d, t + h * 0.34f, p);
        c.restore();
    }

    /** 위→아래 두 색 하늘/바탕(새 셰이더를 만드므로 캐시 그림에서) */
    public static void sky(Canvas c, Paint p, float w, float h, int top, int bottom) {
        p.setShader(new LinearGradient(0, 0, 0, h, top, bottom, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
    }

    /**
     * 간단한 오린 종이 한 장(물감 번짐·섬유 없이 가볍게): 번지는 그림자 3겹 + 위 가장자리 흰 단면 + 면 + 위 밝은 선.
     * 작은 소품·매 프레임 그리는 것에. 배경 층은 {@link Brush#sheet}를 쓴다.
     */
    public static void layer(Canvas c, Paint p, Path s, int col, float d, float sh) {
        p.setStyle(Paint.Style.FILL);
        p.setShader(null);
        for (int i = 3; i >= 1; i--) {
            c.save();
            c.translate(sh * 0.1f * i, sh * 0.42f * i);
            p.setColor(0x14061224);
            c.drawPath(s, p);
            c.restore();
        }
        c.save();
        c.translate(0, -1.6f * d);
        p.setColor(mix(shade(col, 1.45f), 0xFFFFFBF2, 0.5f));
        c.drawPath(s, p);
        c.restore();
        p.setColor(col);
        c.drawPath(s, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1, d));
        p.setColor(alpha(shade(col, 0.7f), 0.3f));
        c.drawPath(s, p);
        p.setStyle(Paint.Style.FILL);
    }

    // ───────────────────────────── 장면 하나당 하나

    /**
     * v10 종이 붓: 물감 번짐·종이 섬유·흰 단면·번지는 그림자를 한 장씩 그린다.
     * Paint를 안에 들고 있으니 장면(스레드)마다 따로 만든다. sheet()는 셰이더를 새로 만들어 무거우니 캐시 그림 안에서만.
     */
    public static final class Brush {
        public final float d;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint face = new Paint(Paint.ANTI_ALIAS_FLAG);
        public final Paint dye, fiber, speck, speckAtop;
        private int sheetNo;
        private boolean noFiber;

        /** d = 화면 밀도(dp→px) */
        public Brush(float d) {
            this.d = d;
            dye = tilePaint(PaperKit.dye(128));
            fiber = fiberPaint(192, 150);
            speck = tilePaint(PaperKit.speck(64));
            speck.setAlpha(120);
            speckAtop = atop(speck);
        }

        /** 캐시를 다시 그리기 시작할 때 부른다(장마다 엇갈리는 번짐 위치를 처음부터) */
        public void reset() { sheetNo = 0; }

        /** 종이 섬유 세기(0~255, 기본 150 = 종이 바다). 밝은 파스텔 화면은 90~110이 알맞다 */
        public void fiberAlpha(int a) { fiber.setAlpha(a); }

        /** 먼 층(작게 그려 흐릴 층)은 섬유를 빼면 뭉개지지 않는다 */
        public void fiber(boolean on) { noFiber = !on; }

        /**
         * 종이 한 장(path): 번지는 그림자 5겹 → 위 가장자리 흰 단면(두께) → 위 밝고 아래 어두운 면 →
         * 이 종이 안에만 물감 번짐 + 종이 섬유 → 옅은 테두리. topY~topY+gradH가 면 그라데이션 구간
         */
        public void sheet(Canvas c, Path path, int col, float shadowDp, float topY, float gradH) {
            for (int i = 5; i >= 1; i--) {
                c.save();
                c.translate(0, shadowDp * d * i * 0.42f);
                p.setColor(0x0E061224);
                c.drawPath(path, p);
                c.restore();
            }
            c.save();
            c.translate(0, -1.8f * d);
            p.setColor(mix(shade(col, 1.45f), 0xFFFFFBF2, 0.5f));
            c.drawPath(path, p);
            c.restore();
            face.setShader(new LinearGradient(0, topY, 0, topY + gradH, shade(col, 1.08f), shade(col, 0.9f), Shader.TileMode.CLAMP));
            c.drawPath(path, face);
            face.setShader(null);
            texture(c, path);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.0f * d);
            p.setColor(alpha(shade(col, 0.7f), 0.35f));
            c.drawPath(path, p);
            p.setStyle(Paint.Style.FILL);
        }

        /** 이미 칠한 모양 위에 물감 번짐 + 종이 섬유만(장마다 위치 엇갈림). 직접 칠한 소품을 종이로 만들 때 */
        public void texture(Canvas c, Path path) {
            sheetNo++;
            c.save();
            c.clipPath(path);
            c.translate(sheetNo * 173f * d, sheetNo * 97f * d);
            c.scale(2.4f * d, 2.4f * d);
            c.drawRect(-2000, -2000, 2000, 2000, dye);
            c.restore();
            if (!noFiber) {
                c.save();
                c.clipPath(path);
                c.translate(sheetNo * 211f, sheetNo * 131f);
                c.scale(1.6f * d, 1.6f * d);
                c.drawRect(-4000, -4000, 4000, 4000, fiber);
                c.restore();
            }
        }

        /** 사각 영역 전체에 종이 티끌결(불투명 바탕 위). atopOnly면 이미 그린 곳에만(투명 캐시용) */
        public void grainOver(Canvas c, float l, float t, float r, float b, boolean atopOnly) {
            c.drawRect(l, t, r, b, atopOnly ? speckAtop : speck);
        }

        /** 사각 영역 전체에 종이 섬유(OVERLAY). 캐시 그림 맨 끝에 한 번 */
        public void fiberOver(Canvas c, float l, float t, float r, float b) {
            c.save();
            c.clipRect(l, t, r, b);
            c.scale(1.6f * d, 1.6f * d);
            c.drawRect(l / (1.6f * d) - 1, t / (1.6f * d) - 1, r / (1.6f * d) + 1, b / (1.6f * d) + 1, fiber);
            c.restore();
        }
    }

    /**
     * 초점 흐림(미니어처 사진의 얕은 심도): 작게 그린 뒤 키워 붙인다. 먼 층은 k≈0.16, 맨 앞 잎은 k≈0.08.
     * 한 번에 1/k배(6~12배)로 키우면 비스듬한 윤곽이 작은 픽셀 크기의 계단으로 보여서(판 1의 문제),
     * 판 2부터는 종이배 나루 SoftFocus 방식: 2배 크기로 그려 k배로 줄이고(가는 테두리 빛이 끊기지 않게),
     * 두 배씩 여러 번 키워(이중선형을 거듭 → 부드러운 흐림) 절반 크기까지 만든 다음, draw는 그것을 두 배로 붙이기만 한다.
     * 키우는 단계는 begin 뒤 첫 draw(또는 finish) 때 한 번만 하니 매 프레임 비용은 그대로 비트맵 한 장 붙이기.
     */
    public static final class Focus {
        private Bitmap small, half;
        private float k, hk;
        private int w, h;
        private boolean dirty;
        private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
        private final Rect src = new Rect(), dst = new Rect();

        /** w×h 영역을 k배로 작게 그릴 캔버스(이미 축소되어 있어 원래 좌표로 그리면 된다) */
        public Canvas begin(int w, int h, float k) {
            this.w = w; this.h = h; this.k = k;
            int bw = Math.max(1, (int) (w * k * 2)), bh = Math.max(1, (int) (h * k * 2));
            if (small == null || small.getWidth() != bw || small.getHeight() != bh) small = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
            else small.eraseColor(0);
            dirty = true;
            Canvas c = new Canvas(small);
            c.scale(k * 2, k * 2);
            return c;
        }

        /** 다 그렸으면 키우는 단계를 미리 해 둔다(안 불러도 첫 draw가 한다) */
        public void finish() {
            if (!dirty || small == null) return;
            dirty = false;
            Bitmap cur = up(small, Math.max(1, (int) (w * k)), Math.max(1, (int) (h * k)), null);
            float s = k;
            Bitmap last;
            if (k >= 0.5f) {
                last = cur;
                hk = k;
            } else {
                while (s * 2 < 0.5f - 1e-3f) {
                    s *= 2;
                    cur = up(cur, Math.max(1, (int) (w * s)), Math.max(1, (int) (h * s)), cur);
                }
                hk = Math.min(0.5f, s * 2);
                last = up(cur, Math.max(1, (int) (w * hk)), Math.max(1, (int) (h * hk)), cur);
            }
            if (half != null && half != last) half.recycle();
            half = last;
        }

        private Bitmap up(Bitmap from, int tw, int th, Bitmap recycle) {
            Bitmap to = Bitmap.createBitmap(tw, th, Bitmap.Config.ARGB_8888);
            src.set(0, 0, from.getWidth(), from.getHeight());
            dst.set(0, 0, tw, th);
            paint.setAlpha(255);
            new Canvas(to).drawBitmap(from, src, dst, paint);
            if (recycle != null) recycle.recycle();
            return to;
        }

        /** 흐린 그림을 (x,y)에 원래 크기로 붙인다. alpha 0~1 */
        public void draw(Canvas c, float x, float y, float alpha) {
            if (dirty) finish();
            if (half == null) return;
            c.save();
            c.translate(x, y);
            c.scale(1 / hk, 1 / hk);
            paint.setAlpha((int) (255 * alpha));
            c.drawBitmap(half, 0, 0, paint);
            paint.setAlpha(255);
            c.restore();
        }

        public boolean ready() { return small != null; }
    }

    /** 몽환 빛 알갱이(보케): 아주 천천히 떠오르며 깜빡이는 부드러운 원들. 매 프레임 할당 없음 */
    public static final class Bokeh {
        private final Bitmap[] mote;
        private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
        private final Rect src = new Rect(0, 0, 64, 64);
        private final RectF dst = new RectF();
        private final float[] mx, my, ms, mv, mp;

        /** n개, 색 3가지(0이면 기본 크림·라벤더·민트), seed 고정 → 늘 같은 배치 */
        public Bokeh(int n, int seed, int c0, int c1, int c2) {
            mote = new Bitmap[]{PaperKit.mote(c0 != 0 ? c0 : 0xFFFFF4E6), PaperKit.mote(c1 != 0 ? c1 : 0xFFD9CCFF), PaperKit.mote(c2 != 0 ? c2 : 0xFFC8F5E8)};
            mx = new float[n]; my = new float[n]; ms = new float[n]; mv = new float[n]; mp = new float[n];
            Random g = new Random(seed);
            for (int i = 0; i < n; i++) {
                mx[i] = g.nextFloat(); my[i] = g.nextFloat(); ms[i] = 14 + g.nextFloat() * 46; mv[i] = 0.004f + g.nextFloat() * 0.01f; mp[i] = g.nextFloat() * 6.28f;
            }
        }

        /** w×h 화면, 시간 t(초), d 밀도, xShift 패럴랙스(px), a 세기(0~1), yMax 화면 높이 중 쓰는 비율 */
        public void draw(Canvas c, int w, int h, double t, float d, float xShift, float a, float yMax) {
            for (int i = 0; i < mx.length; i++) {
                float y = (float) (((my[i] - t * mv[i]) % 1 + 1) % 1);
                float x = mx[i] * w + (float) Math.sin(t * 0.15 + mp[i]) * 24 * d + xShift;
                float r = ms[i] * d * (0.85f + 0.15f * (float) Math.sin(t * 0.3 + mp[i]));
                float tw = 0.5f + 0.5f * (float) Math.sin(t * 0.5 + mp[i] * 3);
                float edge = Math.min(1, Math.min(y, 1 - y) * 6);
                paint.setAlpha((int) (255 * a * (0.16f + 0.24f * tw) * edge));
                dst.set(x - r, y * h * yMax - r, x + r, y * h * yMax + r);
                c.drawBitmap(mote[i % 3], src, dst, paint);
            }
        }
    }

    /** 바닥에 일렁이는 빛 그물(물속·나뭇잎 그늘 햇살). 두 겹을 다른 크기·방향으로 흘린다. 매 프레임 할당 없음 */
    public static final class Caustics {
        private final Paint paint = causticPaint(160);

        /**
         * top~bottom 띠에 그린다(위 가장자리는 3단으로 옅게). a = 세기(0~0.2 정도), squash = 세로 눌림(바닥에 누운 정도),
         * vx0/vy0/vx1/vy1 = 두 겹이 흐르는 속도(dp/초)
         */
        public void draw(Canvas c, int w, int h, float top, float bottom, double t, float d, float xShift, float a,
                         float squash, float vx0, float vy0, float vx1, float vy1) {
            float tt = (float) t, band = (bottom - top) * 0.09f;
            for (int k = 0; k < 3; k++) {
                float y0 = top + k * band, y1 = k == 2 ? bottom : top + (k + 1) * band;
                for (int j = 0; j < 2; j++) {
                    c.save();
                    c.clipRect(0, y0, w, y1);
                    float sc = (j == 0 ? 1.0f : 1.37f) * 1.6f * d;
                    c.translate((j == 0 ? tt * vx0 : tt * vx1) * d + xShift, (j == 0 ? tt * vy0 : tt * vy1) * d);
                    c.scale(sc, sc * squash);
                    paint.setAlpha((int) (255 * a * (k + 1) / 3f));
                    c.drawRect(-w, -h, w * 2, h * 2, paint);
                    c.restore();
                }
            }
        }
    }
}
