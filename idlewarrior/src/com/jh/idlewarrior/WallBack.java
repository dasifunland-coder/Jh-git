package com.jh.idlewarrior;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

import java.util.Random;

/**
 * 배경화면판의 배경. 그림 파일 없이 도형으로 그린다(용량·배터리).
 * - 지역: 홈 화면 페이지마다 초원·숲·사막·설원·화산이 차례로 나오고, 페이지 사이에서는 두 지역이 섞여 바뀐다.
 * - 살아 있는 배경: 실제 시각에 따라 하늘색이 바뀌고 해·달이 하늘을 가로지른다. 구름이 흐르고, 낮엔 새 떼, 밤엔 반딧불,
 *   설원엔 눈, 화산엔 불티가 날린다.
 * - 내 사진: 사진을 깔면 사진의 색을 읽어 전장 바닥 그림자·균열 빛·몬스터 그림자 색을 사진에 맞춘다.
 */
final class WallBack {
    /** 배경 테마. 0~4는 기본 지역, 5~7은 계절·행사 테마(그 철에만 페이지에 끼어들고, 한 번 보면 수집돼 고정 테마로 고를 수 있다) */
    static final String[] REGION = {"초원", "숲", "사막", "설원", "화산", "벚꽃길", "할로윈 밤", "성탄 마을"};
    static final String[] REGION_ICON = {"🌿", "🌲", "🌵", "❄", "🌋", "🌸", "🎃", "🎄"};
    static final int BASE_N = 5, SAKURA = 5, HALLOWEEN = 6, XMAS = 7;

    /** 지금 철의 행사 테마 (없으면 -1): 3~4월 벚꽃, 10월 할로윈, 12월 성탄 */
    static int seasonTheme(java.util.Calendar c) {
        int m = c.get(java.util.Calendar.MONTH) + 1;
        return m == 3 || m == 4 ? SAKURA : m == 10 ? HALLOWEEN : m == 12 ? XMAS : -1;
    }

    /** 페이지마다 나오는 테마 순서 (WallScene이 정한다: 기본 다섯 + 철 테마, 또는 고정 테마 하나) */
    int[] order = {0, 1, 2, 3, 4};
    /** 가벼운 그림(절전 모드·발열): 구름·새·날씨 알갱이를 줄인다 */
    boolean lite;
    // 지역별 낮 색: 하늘 위·아래, 먼 산, 언덕, 땅 위·아래
    private static final int[][] COL = {
            {0xFF5E9AD6, 0xFFA9D3F0, 0xFF6F86A8, 0xFF5C8C4A, 0xFF79AE52, 0xFF3F6E2E},
            {0xFF4F86B8, 0xFF9CC7D8, 0xFF4F6E78, 0xFF2F5A36, 0xFF4C7F3A, 0xFF1F3F22},
            {0xFF6FA6D8, 0xFFF2D9A6, 0xFFC99A6A, 0xFFD8B074, 0xFFE2C27E, 0xFFB8894E},
            {0xFF8FB0D8, 0xFFDCE8F4, 0xFF9AAEC8, 0xFFCFDDEA, 0xFFEEF3F8, 0xFFB9C8D8},
            {0xFF5A3A48, 0xFFC2604A, 0xFF4A2E36, 0xFF3A2A2A, 0xFF4A3530, 0xFF231817},
            {0xFF7FB4E8, 0xFFF6D6E4, 0xFF9C8FB8, 0xFF8FBF6A, 0xFF9CCB6E, 0xFF5E8E44},
            {0xFF2A1840, 0xFFB0507A, 0xFF2E2038, 0xFF2A2430, 0xFF3E3A30, 0xFF1A1612},
            {0xFF4C6A9C, 0xFFC8D8EE, 0xFF7E90B0, 0xFFD6E2EE, 0xFFF2F6FA, 0xFFC0CEDC},
    };
    /** 시각: 0 낮, 1 저녁, 2 밤, 3 새벽 */
    static final int DAY = 0, DUSK = 1, NIGHT = 2, DAWN = 3;
    private static final int[] SKY_T = {0, 0xFF3B3F78, 0xFF0E1533, 0xFF6C77B5}, SKY_B = {0, 0xFFE08A6A, 0xFF27325A, 0xFFF2B48C};
    private static final float[] SKY_MIX = {0, 0.75f, 0.85f, 0.65f}, LAND_DARK = {0, 0.32f, 0.62f, 0.25f};
    private static final int[] LAND_TINT = {0, 0xFF3A2440, 0xFF0A1020, 0xFF4A3A60};

    private final float d;
    private int w, h;
    private float worldW, hz, pillBottom;
    /** 지금 보는 지역(소수점: 두 지역 사이) */
    float region;
    /** 시각 강제(테스트용, -1이면 실제 시각) */
    float hourOverride = -1;
    private float hourCache = -1;
    private long hourAt;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), g = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path far = new Path(), near = new Path(), tmp = new Path();
    private final RectF r = new RectF();

    // 사진 배경
    private Bitmap photo;
    /** 사진에서 읽은 색: 위(하늘)·아래(땅) 평균, 가장 진한 색. 사진이 없으면 0 */
    int photoSky, photoGround, photoAccent;

    WallBack(float density) { d = density; }

    void size(int width, int height, float wW, float horizon, float pillB) {
        w = width; h = height; worldW = wW; hz = horizon; pillBottom = pillB;
        buildHills();
    }

    boolean hasPhoto() { return photo != null; }

    /** 사진을 깐다(null이면 뺀다). 사진 색을 읽어 둔다. */
    void setPhoto(Bitmap b) {
        photo = b;
        photoSky = photoGround = photoAccent = 0;
        if (b == null) return;
        Bitmap sm = Bitmap.createScaledBitmap(b, 24, 24, true);
        long[] top = new long[4], bot = new long[4];
        float best = -1;
        float[] hsv = new float[3];
        for (int y = 0; y < 24; y++) for (int x = 0; x < 24; x++) {
            int c = sm.getPixel(x, y);
            long[] acc = y < 8 ? top : y >= 14 ? bot : null;
            if (acc != null) { acc[0] += Color.red(c); acc[1] += Color.green(c); acc[2] += Color.blue(c); acc[3]++; }
            Color.colorToHSV(c, hsv);
            float score = hsv[1] * hsv[2];
            if (score > best) { best = score; photoAccent = c | 0xFF000000; }
        }
        if (sm != b) sm.recycle();
        photoSky = avg(top);
        photoGround = avg(bot);
        // 너무 칙칙한 사진이면 균열 빛은 기본 보라로
        Color.colorToHSV(photoAccent, hsv);
        if (hsv[1] < 0.25f || hsv[2] < 0.3f) photoAccent = 0xFF9B59FF;
        else { hsv[1] = Math.max(hsv[1], 0.6f); hsv[2] = Math.max(hsv[2], 0.85f); photoAccent = Color.HSVToColor(hsv); }
    }

    private static int avg(long[] a) {
        if (a[3] == 0) return 0xFF808080;
        return Color.rgb((int) (a[0] / a[3]), (int) (a[1] / a[3]), (int) (a[2] / a[3]));
    }

    /** 몬스터가 빠져나오는 그림자 색 */
    int tint() {
        if (photo != null) return photoGround;
        int[] a = COL[ri(0)], b = COL[ri(1)];
        return mix(a[5], b[5], frac());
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

    /**
     * 배경 전체. cx는 카메라(전장 좌표에서 화면 왼쪽), anim은 흐르는 시간(초),
     * lo·hi는 전사가 서는 땅 높이, spots는 균열 자리(전장 비율), gameT는 게임 시각(균열 깜빡임).
     */
    private double animNow;

    void draw(Canvas c, float cx, double anim, float lo, float hi, float[] spots, double gameT) {
        animNow = anim;
        int tod = timeOfDay();
        if (photo != null) drawPhoto(c, cx, lo, hi);
        else {
            int a = ri(0), b = ri(1);
            float f = frac();
            sky(c, tod, a, b, f);
            sunMoon(c, cx, tod);
            if (!lite) clouds(c, cx, anim, tod, a, b, f);
            if (tod != NIGHT && !lite) birds(c, anim, tod, a, b, f);
            land(c, cx, tod, a, b, f);
            decorBoth(c, cx, tod, a, b, f);
            weather(c, cx, anim, tod, a, b, f, lo, hi);
        }
        rifts(c, cx, spots, gameT);
    }

    private void sky(Canvas c, int tod, int a, int b, float f) {
        int top = mix(COL[a][0], COL[b][0], f), bot = mix(COL[a][1], COL[b][1], f);
        if (tod != DAY) { top = mix(top, SKY_T[tod], SKY_MIX[tod]); bot = mix(bot, SKY_B[tod], SKY_MIX[tod]); }
        p.setShader(new LinearGradient(0, 0, 0, hz, top, bot, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, hz + 2, p);
        p.setShader(null);
        if (tod == NIGHT) {   // 별
            Random st = new Random(5);
            p.setColor(0xCCFFFFFF);
            for (int i = 0; i < 45; i++) c.drawCircle(st.nextFloat() * w, st.nextFloat() * hz * 0.9f, (0.6f + st.nextFloat()) * d, p);
        }
    }

    /** 해는 6시~19시, 달은 19시~6시에 하늘을 왼쪽에서 오른쪽으로 건넌다 */
    private void sunMoon(Canvas c, float cx, int tod) {
        float hr = hour();
        boolean sun = hr >= 6 && hr < 19;
        float k = sun ? (hr - 6) / 13f : ((hr >= 19 ? hr - 19 : hr + 5) / 11f);
        float x = w * (0.08f + 0.84f * k) - cx * 0.05f;
        float topY = pillBottom + 40 * d, y = hz - (float) Math.sin(Math.PI * k) * (hz - topY) * 0.9f + 10 * d;
        float rad = 15 * d;
        g.setShader(new RadialGradient(x, y, rad * 4, sun ? (tod == DAY ? 0x66FFF3C0 : 0x66FFB070) : 0x44E8EEFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, rad * 4, g);
        g.setShader(null);
        p.setColor(sun ? (tod == DAY ? 0xFFFFF4C8 : 0xFFFFC890) : 0xFFE8ECF8);
        c.drawCircle(x, y, rad, p);
        if (!sun) {   // 초승달 모양
            p.setColor(mix(SKY_T[NIGHT], SKY_B[NIGHT], 0.5f));
            c.drawCircle(x + rad * 0.45f, y - rad * 0.25f, rad * 0.85f, p);
        }
    }

    private void clouds(Canvas c, float cx, double anim, int tod, int a, int b, float f) {
        Random cr = new Random(17);
        float span = w + 320 * d;
        int col = tod == NIGHT ? 0x40A8B0C8 : tod == DAY ? 0xC8FFFFFF : 0xA0FFE0D0;
        if (a == 4 || b == 4) col = mix(col, 0xC0605050, a == 4 ? 1 - f : f);   // 화산은 잿빛 구름
        p.setColor(col);
        for (int i = 0; i < 6; i++) {
            float speed = (6 + cr.nextFloat() * 10) * d;
            float x = (float) ((cr.nextFloat() * span + anim * speed - cx * 0.12f) % span);
            if (x < 0) x += span;
            x -= 160 * d;
            float y = pillBottom + 30 * d + cr.nextFloat() * Math.max(10, hz - pillBottom - 110 * d);
            float s = (0.7f + cr.nextFloat() * 0.8f) * d;
            r.set(x - 34 * s, y - 8 * s, x + 34 * s, y + 10 * s); c.drawOval(r, p);
            r.set(x - 22 * s, y - 20 * s, x + 6 * s, y + 4 * s); c.drawOval(r, p);
            r.set(x - 4 * s, y - 26 * s, x + 24 * s, y + 2 * s); c.drawOval(r, p);
        }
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

    private void land(Canvas c, float cx, int tod, int a, int b, float f) {
        float dk = LAND_DARK[tod];
        int far0 = mix(COL[a][2], COL[b][2], f), near0 = mix(COL[a][3], COL[b][3], f);
        int gt = mix(COL[a][4], COL[b][4], f), gb = mix(COL[a][5], COL[b][5], f);
        if (tod != DAY) { far0 = mix(far0, LAND_TINT[tod], dk); near0 = mix(near0, LAND_TINT[tod], dk); gt = mix(gt, LAND_TINT[tod], dk); gb = mix(gb, LAND_TINT[tod], dk); }
        c.save(); c.translate(-cx * 0.3f, 0); p.setColor(far0); c.drawPath(far, p); c.restore();
        c.save(); c.translate(-cx * 0.6f, 0); p.setColor(near0); c.drawPath(near, p); c.restore();
        p.setShader(new LinearGradient(0, hz + 30 * d, 0, h, gt, gb, Shader.TileMode.CLAMP));
        c.drawRect(0, hz + 28 * d, w, h, p);
        p.setShader(null);
    }

    private void decorBoth(Canvas c, float cx, int tod, int a, int b, float f) {
        if (f < 0.98f) decor(c, cx, tod, a, 1 - f);
        if (f > 0.02f) decor(c, cx, tod, b, f);
    }

    /** 지역마다 다른 땅 장식. al은 섞일 때의 진하기 */
    private void decor(Canvas c, float cx, int tod, int reg, float al) {
        float dk = LAND_DARK[tod];
        int A = Math.round(al * 255);
        // 언덕 위 나무(숲·설원) 또는 선인장(사막)은 언덕과 같이 밀린다
        if (reg == 1 || reg == 3 || reg == 7) {
            Random tr = new Random(31 + reg);
            int col = reg == 1 ? 0xFF1E4228 : reg == 7 ? 0xFF2E5A44 : 0xFF5E7C74;
            col = mix(col, LAND_TINT[Math.max(1, tod)], dk);
            float nw = w + (worldW - w) * 0.6f;
            for (float x = 0; x < nw; x += (22 + tr.nextFloat() * 30) * d) {
                float sx = x - cx * 0.6f;
                if (sx < -30 * d || sx > w + 30 * d) { tr.nextFloat(); continue; }
                float s = (0.7f + tr.nextFloat() * 0.6f) * d, base = hz + (10 + (float) Math.sin(x / (90 * d)) * 14) * d;
                pine(c, sx, base, s, alpha(col, A), reg != 1 ? alpha(0xFFF4F8FF, A) : 0);
                if (reg == 7) {   // 성탄: 나무마다 꼬마전구가 반짝인다
                    int[] lc = {0xFFFF5A5A, 0xFFFFE04A, 0xFF5AD8FF, 0xFF8CFF6A};
                    for (int k = 0; k < 5; k++) {
                        boolean on = ((int) (animNow * 2.5 + k + x)) % 2 == 0 || lite;
                        p.setColor(alpha(lc[(k + (int) x) % 4], on ? A : A / 3));
                        c.drawCircle(sx + (k % 2 == 0 ? -1 : 1) * (4 + k * 1.6f) * s, base - (16 + k * 6) * s, 1.6f * s, p);
                    }
                }
            }
        }
        if (reg == 5 || reg == 6) {   // 벚나무(둥근 분홍 잎) / 앙상한 나무
            Random tr = new Random(41 + reg);
            float nw = w + (worldW - w) * 0.6f;
            for (float x = 0; x < nw; x += (40 + tr.nextFloat() * 50) * d) {
                float sx = x - cx * 0.6f, s = (0.8f + tr.nextFloat() * 0.5f) * d, base = hz + (12 + (float) Math.sin(x / (90 * d)) * 14) * d;
                if (sx < -40 * d || sx > w + 40 * d) continue;
                p.setColor(alpha(mix(reg == 5 ? 0xFF6A4A3A : 0xFF1A1218, LAND_TINT[Math.max(1, tod)], dk), A));
                p.setStrokeWidth(3 * s); p.setStyle(Paint.Style.STROKE);
                c.drawLine(sx, base, sx, base - 26 * s, p);
                if (reg == 6) { c.drawLine(sx, base - 18 * s, sx - 9 * s, base - 30 * s, p); c.drawLine(sx, base - 22 * s, sx + 8 * s, base - 34 * s, p); }
                p.setStyle(Paint.Style.FILL);
                if (reg == 5) {
                    p.setColor(alpha(mix(0xFFF6B8CC, LAND_TINT[Math.max(1, tod)], dk), A));
                    c.drawCircle(sx - 7 * s, base - 30 * s, 10 * s, p);
                    c.drawCircle(sx + 7 * s, base - 31 * s, 11 * s, p);
                    c.drawCircle(sx, base - 40 * s, 11 * s, p);
                }
            }
        }
        Random gr = new Random(9 + reg);
        int n = (int) (worldW / (30 * d));
        for (int i = 0; i < n; i++) {
            float gx = gr.nextFloat() * worldW - cx, gy = hz + 40 * d + gr.nextFloat() * (h - hz - 40 * d);
            int kind = gr.nextInt(7);
            float sz = (3 + gr.nextFloat() * 4) * d * (0.6f + (gy - hz) / (h - hz));
            if (gx < -30 * d || gx > w + 30 * d) continue;
            if (reg == 2) {   // 사막: 선인장·돌
                if (kind == 0) cactus(c, gx, gy, sz * 1.6f, alpha(mix(0xFF4E8A3E, LAND_TINT[Math.max(1, tod)], dk), A));
                else if (kind < 3) { p.setColor(alpha(mix(0xFFB08850, LAND_TINT[Math.max(1, tod)], dk), A)); c.drawOval(gx - sz, gy - sz * 0.5f, gx + sz, gy, p); }
            } else if (reg == 4) {   // 화산: 빛나는 용암 틈·검은 돌
                if (kind < 2) {
                    p.setColor(alpha(0xFFFF7A2A, Math.round(A * (0.55f + 0.2f * (1 - dk)))));
                    p.setStrokeWidth(2 * d); p.setStyle(Paint.Style.STROKE);
                    c.drawLine(gx - sz * 2, gy, gx, gy - sz * 0.4f, p);
                    c.drawLine(gx, gy - sz * 0.4f, gx + sz * 1.6f, gy + sz * 0.3f, p);
                    p.setStyle(Paint.Style.FILL);
                } else if (kind < 4) { p.setColor(alpha(0xFF1A1414, A)); c.drawOval(gx - sz, gy - sz * 0.6f, gx + sz, gy, p); }
            } else if (reg == 6) {   // 할로윈: 호박등
                if (kind == 0) {
                    p.setColor(alpha(0xFFFF8A1E, A)); c.drawOval(gx - sz * 1.3f, gy - sz * 1.8f, gx + sz * 1.3f, gy, p);
                    p.setColor(alpha(0xFFFFE070, A)); c.drawCircle(gx - sz * 0.45f, gy - sz, sz * 0.22f, p); c.drawCircle(gx + sz * 0.45f, gy - sz, sz * 0.22f, p);
                    p.setColor(alpha(0xFF3A5A20, A)); c.drawRect(gx - sz * 0.15f, gy - sz * 2.2f, gx + sz * 0.15f, gy - sz * 1.7f, p);
                } else if (kind == 1) { p.setColor(alpha(0xFF2A2026, A)); c.drawOval(gx - sz, gy - sz * 0.6f, gx + sz, gy, p); }
            } else if (reg == 3 || reg == 7) {   // 설원·성탄: 눈 더미
                if (kind < 2) { p.setColor(alpha(mix(0xFFFFFFFF, LAND_TINT[Math.max(1, tod)], dk * 0.7f), A)); c.drawOval(gx - sz * 1.4f, gy - sz * 0.7f, gx + sz * 1.4f, gy, p); }
            } else {   // 초원·숲: 풀포기·돌
                if (kind == 0) { p.setColor(alpha(mix(0xFF8A8F86, LAND_TINT[Math.max(1, tod)], dk), A)); c.drawOval(gx - sz, gy - sz * 0.6f, gx + sz, gy, p); }
                else if (kind < 5) {
                    p.setColor(alpha(mix(reg == 1 ? 0xFF6FA84E : 0xFF94C964, LAND_TINT[Math.max(1, tod)], dk), A));
                    p.setStrokeWidth(1.4f * d); p.setStyle(Paint.Style.STROKE);
                    c.drawLine(gx, gy, gx - sz * 0.5f, gy - sz * 1.4f, p);
                    c.drawLine(gx, gy, gx + sz * 0.1f, gy - sz * 1.8f, p);
                    c.drawLine(gx, gy, gx + sz * 0.6f, gy - sz * 1.2f, p);
                    p.setStyle(Paint.Style.FILL);
                }
            }
        }
    }

    private void pine(Canvas c, float x, float base, float s, int col, int snow) {
        p.setColor(col);
        for (int k = 0; k < 3; k++) {
            float top = base - (14 + k * 9) * s, half = (12 - k * 3) * s;
            tmp.reset();
            tmp.moveTo(x, top - 8 * s);
            tmp.lineTo(x - half, top + 10 * s);
            tmp.lineTo(x + half, top + 10 * s);
            tmp.close();
            c.drawPath(tmp, p);
        }
        if (snow != 0) { p.setColor(snow); c.drawCircle(x, base - 42 * s, 3.2f * s, p); }
    }

    private void cactus(Canvas c, float x, float y, float s, int col) {
        p.setColor(col);
        r.set(x - s * 0.5f, y - s * 4, x + s * 0.5f, y); c.drawRoundRect(r, s * 0.5f, s * 0.5f, p);
        r.set(x - s * 1.6f, y - s * 3, x - s * 1.0f, y - s * 1.6f); c.drawRoundRect(r, s * 0.3f, s * 0.3f, p);
        r.set(x - s * 1.6f, y - s * 2.0f, x - s * 0.3f, y - s * 1.5f); c.drawRect(r, p);
        r.set(x + s * 1.0f, y - s * 3.4f, x + s * 1.6f, y - s * 2.0f); c.drawRoundRect(r, s * 0.3f, s * 0.3f, p);
        r.set(x + s * 0.3f, y - s * 2.4f, x + s * 1.6f, y - s * 1.9f); c.drawRect(r, p);
    }

    /** 반딧불(밤·저녁의 초원·숲), 눈(설원), 불티(화산) */
    private void weather(Canvas c, float cx, double anim, int tod, int a, int b, float f, float lo, float hi) {
        if (lite) return;
        float[] wt = new float[REGION.length];
        wt[a] += 1 - f; wt[b] += f;
        float fire = (tod == NIGHT ? 1 : tod == DUSK ? 0.6f : 0) * (wt[0] + wt[1] + wt[5]);
        // 할로윈: 보랏빛 도깨비불이 늘 떠다닌다
        if (wt[6] > 0.05f) {
            Random hr = new Random(88);
            for (int i = 0; i < 12; i++) {
                float ph = hr.nextFloat() * 6.28f, bx = hr.nextFloat() * w, by = lo - 60 * d + hr.nextFloat() * (hi - lo + 160 * d);
                float x = bx + (float) Math.sin(anim * 0.5 + ph) * 26 * d, y = by + (float) Math.sin(anim * 1.1 + ph) * 14 * d;
                float al = (0.55f + 0.45f * (float) Math.sin(anim * 2 + ph)) * wt[6];
                g.setShader(new RadialGradient(x, y, 9 * d, alpha(0xFFB070FF, Math.round(210 * al)), 0x00B070FF, Shader.TileMode.CLAMP));
                c.drawCircle(x, y, 9 * d, g);
                g.setShader(null);
            }
        }
        // 벚꽃: 꽃잎이 흩날린다
        if (wt[5] > 0.05f) {
            Random pr = new Random(99);
            p.setColor(alpha(0xFFFFC6D8, Math.round(230 * wt[5])));
            for (int i = 0; i < 30; i++) {
                float sp = (14 + pr.nextFloat() * 18) * d, x0 = pr.nextFloat() * w, y0 = pr.nextFloat() * h;
                float y = (float) ((y0 + anim * sp) % h), x = (float) ((x0 + anim * sp * 0.6 + Math.sin(anim + i) * 12 * d) % w);
                c.save(); c.rotate((float) (anim * 60 + i * 40) % 360, x, y);
                c.drawOval(x - 3 * d, y - 1.6f * d, x + 3 * d, y + 1.6f * d, p);
                c.restore();
            }
        }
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
        float snow = wt[3] + wt[7];
        if (snow > 0.05f) {
            Random sr = new Random(55);
            p.setColor(alpha(0xFFFFFFFF, Math.round(220 * Math.min(1, snow))));
            for (int i = 0; i < 40; i++) {
                float sp = (20 + sr.nextFloat() * 25) * d, x0 = sr.nextFloat() * w, y0 = sr.nextFloat() * h;
                float y = (float) ((y0 + anim * sp) % h), x = x0 + (float) Math.sin(anim * 0.9 + i) * 10 * d;
                c.drawCircle(x, y, (1 + sr.nextFloat() * 1.4f) * d, p);
            }
        }
        if (wt[4] > 0.05f) {
            Random er = new Random(66);
            for (int i = 0; i < 24; i++) {
                float sp = (18 + er.nextFloat() * 30) * d, x0 = er.nextFloat() * w, span = h - hz;
                float k = (float) (((er.nextFloat() * span + anim * sp) % span) / span);
                float y = h - k * span, x = x0 + (float) Math.sin(anim * 1.3 + i) * 8 * d;
                p.setColor(alpha(0xFFFFA040, Math.round(230 * wt[4] * (1 - k))));
                c.drawCircle(x, y, 1.6f * d, p);
            }
        }
    }

    private void drawPhoto(Canvas c, float cx, float lo, float hi) {
        float extra = photo.getWidth() - w, ox = worldW > w ? -extra * (cx / (worldW - w)) : -extra / 2;
        c.drawBitmap(photo, ox, (h - photo.getHeight()) / 2f, null);
        // 사진 땅색으로 전장 바닥에 그림자 띠를 깔아 전투가 사진 위에 놓인 느낌을 준다
        int gcol = mix(photoGround, 0xFF000000, 0.55f) & 0x00FFFFFF;
        float a = lo - 0.13f * h, b = hi + 0.06f * h;
        p.setShader(new LinearGradient(0, a, 0, b, new int[]{gcol, 0x77000000 | gcol, 0x99000000 | gcol, gcol}, new float[]{0, 0.55f, 0.85f, 1}, Shader.TileMode.CLAMP));
        c.drawRect(0, a, w, b, p);
        p.setShader(null);
    }

    /** 몬스터가 튀어나오는 균열: 빛이 새는 땅의 갈라진 틈 (사진이면 사진의 가장 진한 색으로) */
    private void rifts(Canvas c, float cx, float[] spots, double t) {
        if (spots == null) return;
        int glowC = photo != null ? photoAccent : 0xFF9B59FF;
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

    private void buildHills() {
        if (w == 0) return;
        far.reset(); near.reset();
        float fw = w + (worldW - w) * 0.3f + 40, nw = w + (worldW - w) * 0.6f + 40;
        Random hr = new Random(3);
        far.moveTo(-20, hz + 40 * d);
        for (float x = -20; x <= fw; x += 46 * d) far.lineTo(x, hz - (30 + hr.nextFloat() * 70) * d);
        far.lineTo(fw, hz + 40 * d); far.close();
        near.moveTo(-20, hz + 40 * d);
        for (float x = -20; x <= nw; x += 18 * d) near.lineTo(x, hz + (4 + (float) Math.sin(x / (90 * d)) * 14 + hr.nextFloat() * 4) * d);
        near.lineTo(nw, hz + 40 * d); near.close();
    }

    static int mix(int a, int b, float k) {
        k = Math.max(0, Math.min(1, k));
        int ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255, aa = (a >>> 24);
        int br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255, ba = (b >>> 24);
        return (Math.round(aa + (ba - aa) * k) << 24) | (Math.round(ar + (br - ar) * k) << 16) | (Math.round(ag + (bg - ag) * k) << 8) | Math.round(ab + (bb - ab) * k);
    }

    static int alpha(int c, int a) { return (Math.max(0, Math.min(255, a)) << 24) | (c & 0x00FFFFFF); }
}
