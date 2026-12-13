package com.jh.idlewarrior;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

import java.util.Random;

/**
 * 배경화면판의 배경 (v37: 픽셀랩 도트 그림).
 * - 지역: 홈 화면 페이지마다 초원·숲·사막·설원·화산이 차례로 나오고, 페이지 사이에서는 두 지역이 섞여 바뀐다.
 * - 지역마다 먼 배경 한 장(res bg_N, 하늘·산·성, 패럴랙스)과 땅 소품 16장(px_g_N_K)을 픽셀랩으로 그렸다
 *   (tools/pixellab_bg.py → pixellab_bg_apply.py). 땅 무늬·흙길은 코드로 칸 단위 디더링해 짠다.
 * - 살아 있는 배경: 실제 시각에 따라 저녁·밤·새벽 빛깔로 물들고 밤엔 별·도트 초승달. 낮엔 새 떼, 밤엔 반딧불,
 *   설원엔 눈, 화산엔 불티가 날린다.
 */
final class WallBack {
    /** 배경 지역 (다이어트 v35에서 계절·행사 테마는 뺌) */
    static final String[] REGION = {"초원", "숲", "사막", "설원", "화산"};
    static final String[] REGION_ICON = {"🌿", "🌲", "🌵", "❄", "🌋"};

    /** 페이지마다 나오는 테마 순서 */
    int[] order = {0, 1, 2, 3, 4};
    /** 가벼운 그림(절전 모드·발열): 새·날씨 알갱이를 줄인다 */
    boolean lite;
    /** 시각: 0 낮, 1 저녁, 2 밤, 3 새벽 */
    static final int DAY = 0, DUSK = 1, NIGHT = 2, DAWN = 3;
    private static final float[] LAND_DARK = {0, 0.30f, 0.55f, 0.22f};
    private static final int[] LAND_TINT = {0, 0xFF3A2440, 0xFF0A1020, 0xFF4A3A60};
    /** 땅 색 4단계(어두움→밝음)와 길 색 3단계, 지역마다 (v37 픽셀랩 배경에 맞춤) */
    private static final int[][] GROUND = {
            {0xFF0E2A16, 0xFF153620, 0xFF1D4428, 0xFF275430, 0xFF3A3024, 0xFF4A3C2C, 0xFF5C4C38},
            {0xFF0A1614, 0xFF0F1F1C, 0xFF152A25, 0xFF1D362E, 0xFF231E1A, 0xFF2E2620, 0xFF3A3028},
            {0xFF8C4E28, 0xFFA05C30, 0xFFB46C3A, 0xFFC67E48, 0xFF7E4626, 0xFF8E5430, 0xFF9E623A},
            {0xFF9FB8D4, 0xFFB4C8E0, 0xFFC8D8EC, 0xFFDCE8F6, 0xFF8494AC, 0xFF96A4BA, 0xFFA8B6C8},
            {0xFF140A0C, 0xFF1C1012, 0xFF261616, 0xFF321E1C, 0xFF24181A, 0xFF2E201E, 0xFF3A2824},
    };
    /** 소품마다 땅에서 차지하는 크기 배율 (작은 풀·꽃은 작게) */
    private static final int PROPS = 16;
    /** 땅 무늬 위쪽에서 배경 그림과 점점이 섞이는 칸 수 */
    private static final int FADE = 10;

    private final android.content.Context ctx;
    private final float d;
    private int w, h;
    private float worldW, hz, pillBottom, lo, hi;
    /** 지금 보는 지역(소수점: 두 지역 사이) */
    float region;
    /** 시각 강제(테스트용, -1이면 실제 시각) */
    float hourOverride = -1;
    private float hourCache = -1;
    private long hourAt;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), g = new Paint(Paint.ANTI_ALIAS_FLAG);
    /** 도트 그림을 뭉개지 않고 키우는 붓 */
    private final Paint nn = new Paint();
    private final Path tmp = new Path();
    private final RectF r = new RectF();
    private final android.graphics.Rect src = new android.graphics.Rect();

    // 픽셀랩 그림(지역마다 먼 배경 한 장 + 땅 소품 16장)과 코드로 짠 땅 무늬
    private final Bitmap[] backs = new Bitmap[REGION.length];
    private final Bitmap[][] props = new Bitmap[REGION.length][];
    private final float[][] propDiv = new float[REGION.length][];
    private final Bitmap[] grounds = new Bitmap[REGION.length];
    private final float[][] placed = new float[REGION.length][];
    /** 땅 무늬 한 칸의 화면 크기, 배경 그림 아래끝(화면 y) */
    private float gp = 3, backBottom;
    private int tintTod = -1;
    private android.graphics.ColorFilter todFilter;

    WallBack(android.content.Context c) {
        ctx = c;
        d = c.getResources().getDisplayMetrics().density;
        nn.setFilterBitmap(Paper.ON);   // 페이퍼 모드: 도트 대신 매끄럽게(먼 배경은 디오라마 사진처럼 살짝 흐릿)
        nn.setAntiAlias(false);
        nn.setDither(false);
    }

    void size(int width, int height, float wW, float horizon, float pillB) {
        size(width, height, wW, horizon, pillB, height * 0.52f, height * 0.62f);
    }

    void size(int width, int height, float wW, float horizon, float pillB, float bandLo, float bandHi) {
        boolean same = w == width && h == height && worldW == wW && lo == bandLo && hi == bandHi;
        w = width; h = height; worldW = wW; hz = horizon; pillBottom = pillB; lo = bandLo; hi = bandHi;
        if (w == 0 || same) return;
        // 배경 그림은 전장 바로 위에서 끝난다. 그 아래는 땅 무늬와 소품
        backBottom = lo - 26 * d;
        gp = Math.max(2, Math.round(w * 1.21f / 400f));
        for (int i = 0; i < REGION.length; i++) { grounds[i] = null; placed[i] = null; }
    }

    private Bitmap res(String name) {
        int id = ctx.getResources().getIdentifier(name, "drawable", ctx.getPackageName());
        if (id == 0) return null;
        android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
        o.inScaled = false;
        return android.graphics.BitmapFactory.decodeResource(ctx.getResources(), id, o);
    }

    private Bitmap back(int reg) {
        if (backs[reg] == null) backs[reg] = Paper.ON ? Paper.scape(reg, 640, 373) : res("bg_" + reg);   // 페이퍼: 오린 종이 층을 코드로
        return backs[reg];
    }

    private Bitmap[] props(int reg) {
        if (props[reg] == null) {
            Bitmap[] a = new Bitmap[PROPS];
            float[] dv = new float[PROPS];
            for (int k = 0; k < PROPS; k++) {
                a[k] = res("px_g_" + reg + "_" + k);
                dv[k] = 1;
                if (Paper.ON && a[k] != null) {   // 소품도 종이로 오려 세운다. 오린 그림은 두 배 크기라 그릴 때 나눈다
                    int w0 = a[k].getWidth();
                    a[k] = Paper.cut(a[k], 2.0f);
                    dv[k] = a[k].getWidth() / (float) w0;
                }
            }
            props[reg] = a;
            propDiv[reg] = dv;
        }
        return props[reg];
    }

    /** 몬스터가 빠져나오는 그림자 색 */
    int tint() {
        int[] a = GROUND[ri(0)], b = GROUND[ri(1)];
        return mix(a[1], b[1], frac());
    }

    /** 실제 시각(0~24, 소수점) */
    float hour() {
        if (hourOverride >= 0) return hourOverride;
        long now = System.currentTimeMillis();
        if (hourCache < 0 || now - hourAt > 30000) {
            java.util.Calendar c = java.util.Calendar.getInstance();
            hourCache = c.get(java.util.Calendar.HOUR_OF_DAY) + c.get(java.util.Calendar.MINUTE) / 60f;
            hourAt = now;
        }
        return hourCache;
    }

    int timeOfDay() {
        float hr = hour();
        return hr >= 5 && hr < 7 ? DAWN : hr >= 7 && hr < 17 ? DAY : hr >= 17 && hr < 20 ? DUSK : NIGHT;
    }

    private int ri(int k) { return order[Math.floorMod((int) Math.floor(region) + k, order.length)]; }
    /** 지금 보이는 테마 (반올림) */
    int themeNow() { return order[Math.floorMod(Math.round(region), order.length)]; }
    private float frac() { return region - (float) Math.floor(region); }

    // ---------- 그리기 ----------

    private double animNow;

    /**
     * 배경 전체. cx는 카메라(전장 좌표에서 화면 왼쪽), anim은 흐르는 시간(초),
     * lo·hi는 전사가 서는 땅 높이, spots는 균열 자리(전장 비율), gameT는 게임 시각(균열 깜빡임).
     */
    void draw(Canvas c, float cx, double anim, float lo, float hi, float[] spots, double gameT) {
        animNow = anim;
        int tod = timeOfDay();
        if (tod != tintTod) { tintTod = tod; todFilter = todFilter(tod); }
        int a = ri(0), b = ri(1);
        float f = frac();
        if (f < 0.98f) scene(c, cx, a, 255);
        if (f > 0.02f) scene(c, cx, b, Math.round(f * 255));
        if (tod == NIGHT || tod == DUSK) nightSky(c, tod);
        if (tod != NIGHT && !lite) birds(c, anim, tod, a, b, f);
        weather(c, cx, anim, tod, a, b, f, lo, hi);
        rifts(c, cx, spots, gameT);
        vignette(c);
    }

    /** 시간대 색: 저녁·밤·새벽엔 지역 그림 전체를 그 시각의 빛깔 쪽으로 섞는다 */
    private static android.graphics.ColorFilter todFilter(int tod) {
        if (tod == DAY) return null;
        float k = LAND_DARK[tod], s = 1 - k;
        int t = LAND_TINT[tod];
        return new android.graphics.ColorMatrixColorFilter(new float[]{
                s, 0, 0, 0, ((t >> 16) & 255) * k,
                0, s, 0, 0, ((t >> 8) & 255) * k,
                0, 0, s, 0, (t & 255) * k,
                0, 0, 0, 1, 0});
    }

    /** 한 지역: 먼 배경(패럴랙스) → 땅 무늬 → 소품 */
    private void scene(Canvas c, float cx, int reg, int al) {
        nn.setColorFilter(todFilter);
        nn.setAlpha(al);
        Bitmap bk = back(reg);
        float range = Math.max(1, worldW - w);
        if (bk != null) {
            // 너비는 화면의 1.21배 이상, 높이는 상태 막대 밑에서 전장 위까지 덮을 만큼
            float sc = Math.max(w * 1.21f / bk.getWidth(), (backBottom - pillBottom * 0.6f) / bk.getHeight());
            float bw = bk.getWidth() * sc, bh = bk.getHeight() * sc, top = backBottom - bh;
            float k = Math.min(0.3f, (bw - w) / range);
            float x = -((bw - w) / 2 + (cx - range / 2) * k);
            if (top > 0) {   // 위쪽 빈 하늘은 그림 맨 윗줄 색으로
                p.setColor(bk.getPixel(bk.getWidth() / 2, 3));
                p.setColorFilter(todFilter);
                p.setAlpha(al);
                c.drawRect(0, 0, w, top + 1, p);
                p.setColorFilter(null);
                p.setAlpha(255);
            }
            r.set(Math.round(x), Math.round(top), Math.round(x + bw), Math.round(backBottom));
            c.drawBitmap(bk, null, r, nn);
        }
        Bitmap gb = ground(reg);
        float gy = backBottom - FADE * gp;
        r.set(-Math.round(cx), gy, -Math.round(cx) + gb.getWidth() * gs(), gy + gb.getHeight() * gs());
        c.drawBitmap(gb, null, r, nn);
        float[] pl = placed(reg);
        Bitmap[] pr = props(reg);
        for (int i = 0; i < pl.length; i += 4) {
            Bitmap b = pr[(int) pl[i + 3]];
            if (b == null) continue;
            float ps = pl[i + 2] / propDiv[reg][(int) pl[i + 3]], x = pl[i] - cx, y = pl[i + 1];
            float bw = b.getWidth() * ps, bh = b.getHeight() * ps;
            if (x + bw / 2 < 0 || x - bw / 2 > w) continue;
            r.set(Math.round(x - bw / 2), Math.round(y - bh), Math.round(x - bw / 2) + Math.round(bw), Math.round(y));
            c.drawBitmap(b, null, r, nn);
        }
        nn.setColorFilter(null);
        nn.setAlpha(255);
    }

    /** 땅 무늬: 작은 칸(gp)으로 짠 흙·풀 결과 전장을 가로지르는 흙길. 위쪽 6칸은 배경 그림과 점점이 섞인다 */
    /** 페이퍼 땅 띠는 화면의 이 비율 해상도로 그려 늘린다(메모리) */
    private static final float GK = 0.5f;

    /** 땅 띠 그림의 한 칸이 화면에서 차지하는 크기 */
    private float gs() { return Paper.ON ? 1 / GK : gp; }

    private Bitmap ground(int reg) {
        if (grounds[reg] != null) return grounds[reg];
        if (Paper.ON) {
            int gw = (int) Math.ceil(worldW * GK) + 2, gh = (int) Math.ceil((h - backBottom + FADE * gp) * GK) + 1;
            float top = backBottom - FADE * gp;
            grounds[reg] = Paper.ground(GROUND[reg], gw, gh, ((lo + hi) / 2 - top) * GK, ((hi - lo) / 2 + 3 * gp) * GK, FADE * gp * GK, reg);
            return grounds[reg];
        }
        int gw = (int) Math.ceil(worldW / gp) + 2, gh = (int) Math.ceil((h - backBottom) / gp) + FADE + 1;
        int[] px = new int[gw * gh];
        int[] col = GROUND[reg];
        float roadMid = ((lo + hi) / 2 - (backBottom - FADE * gp)) / gp, roadHalf = (hi - lo) / 2 / gp + 3;
        for (int y = 0; y < gh; y++) {
            float t = Math.min(1, Math.max(0, (y - (float) FADE) / (gh - FADE)));
            for (int x = 0; x < gw; x++) {
                float n = fbm(x / (5f + 6 * (1 - t)), y / (2.5f + 3 * t), reg * 13 + 1);
                float th = Paper.ON ? 0.5f : BAYER[(y & 3) * 4 + (x & 3)];   // 종이는 망점 대신 판판한 색 겹
                float rm = roadMid + (fbm(x / 26f, 0.5f, reg + 40) - 0.5f) * 9;
                float rh = roadHalf + (fbm(x / 7f, 3.5f, reg + 41) - 0.5f) * 7 + (fbm(x / 2.5f, y / 2f, reg + 42) - 0.5f) * 3;
                float dy = Math.abs(y - rm);
                int c;
                if (dy < rh) {
                    int k = dy > rh - 1.2f ? 0 : Math.min(2, (int) ((n * 0.9f + th * 0.35f) * 3));
                    c = col[4 + k];
                } else {
                    float v = n * 0.85f + th * 0.3f - t * t * 0.35f;   // 앞쪽(아래)은 조금 어둡게
                    if (dy < rh + 1.5f) v -= 0.25f;   // 길가 그늘
                    c = col[Math.max(0, Math.min(3, (int) (v * 4)))];
                }
                if (Paper.ON) { if (y < FADE * (0.15f + 0.8f * fbm(x / 4f, 0.5f, reg + 60))) c = 0; }   // 종이: 위쪽 끝을 손으로 찢은 듯 울퉁불퉁하게
                else if (y < FADE && (y + 1f) / (FADE + 1) < th * 0.9f + 0.05f) c = 0;   // 위쪽은 점점이 비워 배경 그림과 섞는다
                px[y * gw + x] = c;
            }
        }
        Bitmap b = Bitmap.createBitmap(gw, gh, Bitmap.Config.ARGB_8888);
        b.setPixels(px, 0, gw, 0, 0, gw, gh);
        grounds[reg] = b;
        return b;
    }

    /** 소품 자리: 전장(길)은 비우고, 뒤(배경 그림 끝자락)엔 작게, 앞(아래)으로 올수록 크게 */
    private float[] placed(int reg) {
        if (placed[reg] != null) return placed[reg];
        java.util.ArrayList<float[]> out = new java.util.ArrayList<>();
        Random pr = new Random(100 + reg);
        float unit = gp * 0.42f;   // 소품 도트 한 칸 (배경 그림보다 살짝 잘게, 캐릭터 도트와 비슷하게)
        float top = hi + 26 * d, bottom = h + 10 * d;
        int n = Math.round(worldW / w * 9);
        for (int i = 0; i < n; i++) {
            float y = top + (float) Math.pow(pr.nextFloat(), 0.8) * (bottom - top);
            float t = (y - top) / (bottom - top);
            float x = (i + pr.nextFloat()) / n * worldW;
            out.add(new float[]{x, y, unit * (1.1f + t * 1.3f), pr.nextInt(PROPS)});
        }
        // 길 위쪽 가장자리(배경 그림과 길 사이)에 작은 것 몇 개
        int m = Math.round(worldW / w * 3);
        for (int i = 0; i < m; i++) {
            float x = (i + pr.nextFloat()) / m * worldW;
            out.add(new float[]{x, lo - 10 * d, unit * 0.75f, pr.nextInt(PROPS)});
        }
        out.sort((u, v) -> Float.compare(u[1], v[1]));
        float[] a = new float[out.size() * 4];
        for (int i = 0; i < out.size(); i++) System.arraycopy(out.get(i), 0, a, i * 4, 4);
        placed[reg] = a;
        return a;
    }

    /** 밤엔 하늘 위쪽에 별과 달 */
    private void nightSky(Canvas c, int tod) {
        float top = pillBottom + 8 * d, band = Math.max(20 * d, (backBottom - top) * 0.22f);
        Random st = new Random(5);
        float px = Math.max(1, Math.round(gp * 0.5f));
        for (int i = 0; i < 30; i++) {
            float x = st.nextFloat() * w, y = top + st.nextFloat() * band, ph = st.nextFloat() * 6.28f;
            float al = (tod == NIGHT ? 0.8f : 0.35f) * (0.55f + 0.45f * (float) Math.sin(animNow * 1.7 + ph));
            p.setColor(alpha(0xFFFFFFFF, Math.round(255 * al)));
            c.drawRect(Math.round(x), Math.round(y), Math.round(x) + px, Math.round(y) + px, p);
        }
        if (tod != NIGHT) return;
        float hr = hour(), k = (hr >= 19 ? hr - 19 : hr + 5) / 11f;
        float x = w * (0.12f + 0.76f * k), y = top + band * 0.5f, rad = 9 * d;
        g.setShader(new RadialGradient(x, y, rad * 3.5f, 0x40E8EEFF, 0x00E8EEFF, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, rad * 3.5f, g);
        g.setShader(null);
        // 도트 초승달: 칸 단위 원 두 개를 빼서
        float q = Math.max(2, Math.round(gp * 0.7f));
        int R = Math.round(rad / q);
        p.setColor(0xFFE8ECF8);
        for (int yy = -R; yy <= R; yy++) for (int xx = -R; xx <= R; xx++) {
            if (xx * xx + yy * yy > R * R) continue;
            float ox = xx - R * 0.45f, oy = yy + R * 0.3f;
            if (ox * ox + oy * oy < R * R * 0.7f) continue;
            c.drawRect(x + xx * q, y + yy * q, x + xx * q + q, y + yy * q + q, p);
        }
    }

    private void vignette(Canvas c) {
        float rad = (float) Math.hypot(w, h) * 0.62f;
        g.setShader(new RadialGradient(w / 2f, h * 0.55f, rad, new int[]{0x00000000, 0x00000000, 0x780E0805},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, g);
        g.setShader(null);
    }

    private static final float[] BAYER = {0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5};
    static { for (int i = 0; i < 16; i++) BAYER[i] = BAYER[i] / 16f; }

    private static float hash(int x, int y, int seed) {
        int v = x * 374761393 + y * 668265263 + seed * 1442695041;
        v = (v ^ (v >>> 13)) * 1274126177;
        v ^= v >>> 16;
        return (v & 0xFFFFFF) / 16777216f;
    }

    private static float vnoise(float x, float y, int seed) {
        int xi = (int) Math.floor(x), yi = (int) Math.floor(y);
        float fx = x - xi, fy = y - yi;
        fx = fx * fx * (3 - 2 * fx); fy = fy * fy * (3 - 2 * fy);
        float a = hash(xi, yi, seed), b = hash(xi + 1, yi, seed), c = hash(xi, yi + 1, seed), e = hash(xi + 1, yi + 1, seed);
        return (a + (b - a) * fx) * (1 - fy) + (c + (e - c) * fx) * fy;
    }

    private static float fbm(float x, float y, int seed) {
        return vnoise(x, y, seed) * 0.6f + vnoise(x * 2.1f, y * 2.1f, seed + 7) * 0.28f + vnoise(x * 4.3f, y * 4.3f, seed + 13) * 0.12f;
    }

    /** 새 떼: 22초마다 한 번 하늘을 가로지른다 (화산·설원은 드물게) */
    private void birds(Canvas c, double anim, int tod, int a, int b, float f) {
        double per = 22, ph = (anim % per) / per;
        if (ph > 0.55) return;
        boolean rare = (a == 4 || a == 3) && f < 0.5 || (b == 4 || b == 3) && f >= 0.5;
        if (rare && ((int) (anim / per)) % 3 != 0) return;
        int dir = ((int) (anim / per)) % 2 == 0 ? 1 : -1;
        float k = (float) (ph / 0.55);
        float bx = dir > 0 ? -40 * d + k * (w + 80 * d) : w + 40 * d - k * (w + 80 * d);
        float by = pillBottom + 60 * d + (float) Math.sin(anim * 0.7) * 10 * d;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.6f * d);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(tod == DAY ? 0xCC2A3340 : 0xCC1A1420);
        for (int i = 0; i < 4; i++) {
            float x = bx - dir * i * 16 * d, y = by + (i % 2) * 9 * d + i * 3 * d;
            float flap = (float) Math.sin(anim * 9 + i) * 4 * d, s = 6 * d;
            tmp.reset();
            tmp.moveTo(x - s, y - flap);
            tmp.quadTo(x - s * 0.4f, y - 2 * d, x, y);
            tmp.quadTo(x + s * 0.4f, y - 2 * d, x + s, y - flap);
            c.drawPath(tmp, p);
        }
        p.setStyle(Paint.Style.FILL);
    }

    /** 반딧불(밤·저녁의 초원·숲), 눈(설원), 불티(화산) */
    private void weather(Canvas c, float cx, double anim, int tod, int a, int b, float f, float lo, float hi) {
        if (lite) return;
        float[] wt = new float[REGION.length];
        wt[a] += 1 - f; wt[b] += f;
        float fire = (tod == NIGHT ? 1 : tod == DUSK ? 0.6f : 0) * (wt[0] + wt[1]);
        if (fire > 0.05f) {
            Random fr = new Random(77);
            for (int i = 0; i < 18; i++) {
                float bx = fr.nextFloat() * w, by = lo - 40 * d + fr.nextFloat() * (hi - lo + 120 * d);
                float ph = fr.nextFloat() * 6.28f;
                float x = bx + (float) Math.sin(anim * 0.6 + ph) * 18 * d - cx * 0.2f % w, y = by + (float) Math.cos(anim * 0.8 + ph * 1.3) * 12 * d;
                x = ((x % w) + w) % w;
                float al = (0.5f + 0.5f * (float) Math.sin(anim * 2.4 + ph)) * fire;
                g.setShader(new RadialGradient(x, y, 7 * d, alpha(0xFFE8FF80, Math.round(200 * al)), 0x00E8FF80, Shader.TileMode.CLAMP));
                c.drawCircle(x, y, 7 * d, g);
                g.setShader(null);
            }
        }
        float snow = wt[3];
        if (snow > 0.05f) {
            Random sr = new Random(55);
            p.setColor(alpha(0xFFFFFFFF, Math.round(220 * Math.min(1, snow))));
            for (int i = 0; i < 40; i++) {
                float sp = (20 + sr.nextFloat() * 25) * d, x0 = sr.nextFloat() * w, y0 = sr.nextFloat() * h;
                float y = (float) ((y0 + anim * sp) % h), x = x0 + (float) Math.sin(anim * 0.9 + i) * 10 * d;
                float q = Math.round(gp * (0.5f + sr.nextFloat() * 0.6f));   // 도트 눈송이
                c.drawRect(Math.round(x), Math.round(y), Math.round(x) + q, Math.round(y) + q, p);
            }
        }
        if (wt[4] > 0.05f) {
            Random er = new Random(66);
            for (int i = 0; i < 24; i++) {
                float sp = (18 + er.nextFloat() * 30) * d, x0 = er.nextFloat() * w, span = h - hz;
                float k = (float) (((er.nextFloat() * span + anim * sp) % span) / span);
                float y = h - k * span, x = x0 + (float) Math.sin(anim * 1.3 + i) * 8 * d;
                p.setColor(alpha(0xFFFFA040, Math.round(230 * wt[4] * (1 - k))));
                float q = Math.max(2, Math.round(gp * 0.6f));
                c.drawRect(Math.round(x), Math.round(y), Math.round(x) + q, Math.round(y) + q, p);
            }
        }
    }

    /** 몬스터가 튀어나오는 균열: 빛이 새는 땅의 갈라진 틈 */
    private void rifts(Canvas c, float cx, float[] spots, double t) {
        if (spots == null) return;
        int glowC = 0xFF9B59FF;
        int inner = mix(glowC, 0xFF000000, 0.3f);
        for (int i = 0; i < spots.length / 2; i++) {
            float x = spots[i * 2] * worldW - cx, y = spots[i * 2 + 1] * h;
            if (x < -60 * d || x > w + 60 * d) continue;
            float rw = 20 * d, rh = 7 * d;
            float glow = 0.6f + 0.25f * (float) Math.sin(t * 2 + i);
            g.setShader(new RadialGradient(x, y, rw * 1.8f, alpha(glowC, Math.round(glow * 120)), glowC & 0x00FFFFFF, Shader.TileMode.CLAMP));
            c.drawCircle(x, y, rw * 1.8f, g);
            g.setShader(null);
            p.setColor(0xFF1A0F24);
            r.set(x - rw, y - rh, x + rw, y + rh);
            c.drawOval(r, p);
            p.setColor(inner);
            r.set(x - rw * 0.6f, y - rh * 0.45f, x + rw * 0.6f, y + rh * 0.45f);
            c.drawOval(r, p);
        }
    }

    static int mix(int a, int b, float k) {
        k = Math.max(0, Math.min(1, k));
        int ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255, aa = (a >>> 24);
        int br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255, ba = (b >>> 24);
        return (Math.round(aa + (ba - aa) * k) << 24) | (Math.round(ar + (br - ar) * k) << 16) | (Math.round(ag + (bg - ag) * k) << 8) | Math.round(ab + (bb - ab) * k);
    }

    static int alpha(int c, int a) { return (Math.max(0, Math.min(255, a)) << 24) | (c & 0x00FFFFFF); }
}
