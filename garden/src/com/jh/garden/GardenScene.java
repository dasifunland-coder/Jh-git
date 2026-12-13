package com.jh.garden;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

import java.util.Calendar;

/**
 * 종이 정원 배경화면 한 장면(연결 규칙 2번: size·xOff·step·draw·lively·tap·locked·probe·showRecap).
 * 그림: 계절 색 종이 하늘 + 오린 종이 언덕 세 겹(패럴랙스) + 맨 앞 언덕에 꽃 다섯 송이 + 종이결.
 * 밤(19시~6시)엔 하늘이 남색이 되고 반딧불이가 떠다닌다. 계절은 달로(봄 3~5 · 여름 6~8 · 가을 9~11 · 겨울 12~2).
 * 빈 곳 톡 = 물 주기(종이 물방울이 꽃 위로 떨어짐), 콤보 12마다 꽃비. 위쪽 꼬리표 톡 = 게임 화면.
 * 홈 화면 아이콘 줄(위·아래)은 비워 두고 가운데 띠에 꽃이 자란다.
 */
public final class GardenScene {
    public static final int TAP_NONE = 0, TAP_ACT = 1, TAP_MENU = 2;
    static final float PAD = 0.12f;
    public static final String[] SEASONS = {"봄", "여름", "가을", "겨울"};

    public final Garden g;
    final float d;
    public int w, h;
    public float xOff = 0.5f;
    public boolean locked;
    public String probe;
    public int lastCombo;
    public float lastPan = 0.5f;
    public boolean releaseNow;
    /** 시험용 고정 값(-1이면 시계를 따름) */
    public int month = -1, hour = -1;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF tag = new RectF();
    private final FlowerArt art;
    private Bitmap back;
    private int backKey = -1, season;
    private boolean night;
    private double t, recapLeft, clockLeft;
    private String recap;
    /** 물방울: x, y, vy, 나이(초) */
    private final float[][] drops = new float[24][4];
    private int dropN;
    private final float[] pop = new float[Garden.MAX_SLOTS];

    public GardenScene(Garden g, float density) {
        this.g = g;
        this.d = density;
        art = new FlowerArt(p, density);
        tp.setTypeface(Font.loaded());
        tp.setTextAlign(Paint.Align.CENTER);
        for (float[] r : drops) r[3] = 99;
        readClock();
    }

    public void size(int w, int h) {
        if (w == this.w && h == this.h) return;
        this.w = w;
        this.h = h;
        back = null;
        float tw = 170 * d, th = 34 * d;
        tag.set(w / 2f - tw / 2, h * 0.115f - th / 2, w / 2f + tw / 2, h * 0.115f + th / 2);
    }

    public RectF tagRect() { return tag; }
    public int season() { return season; }
    public boolean night() { return night; }

    public void showRecap(String s) {
        if (s == null) return;
        recap = s;
        recapLeft = 6;
    }

    private void readClock() {
        Calendar c = Calendar.getInstance();
        int m = month >= 0 ? month : c.get(Calendar.MONTH) + 1;
        int hr = hour >= 0 ? hour : c.get(Calendar.HOUR_OF_DAY);
        season = m >= 3 && m <= 5 ? 0 : m >= 6 && m <= 8 ? 1 : m >= 9 && m <= 11 ? 2 : 3;
        night = hr >= 19 || hr < 6;
        clockLeft = 60;
    }

    public void step(double dt) {
        t += dt;
        releaseNow = false;
        if ((clockLeft -= dt) <= 0) readClock();
        g.step(dt);
        for (int i : g.bloomed) pop[i] = 1;
        for (int i = 0; i < pop.length; i++) if (pop[i] > 0) pop[i] = Math.max(0, pop[i] - (float) dt * 1.4f);
        if (recapLeft > 0) recapLeft -= dt;
        for (float[] r : drops) {
            if (r[3] > 2) continue;
            r[3] += dt;
            r[2] += 900 * d / 1.5f * dt;
            r[1] += r[2] * dt;
            if (r[1] > ground()) r[3] = 99;
        }
    }

    private float ground() { return h * 0.80f; }
    private float unit() { return Math.min(w, h * 0.5f) * 0.55f; }
    /** 칸이 늘면 같은 폭(13%~87%)에 촘촘히 놓는다. 5칸이면 예전과 같은 자리 */
    private float slotX(int i) { return w * (0.13f + 0.74f / (g.open - 1) * i) + (i % 2 == 0 ? -1 : 1) * 4 * d; }
    /** 꽃 크기: 5칸까지 그대로, 칸이 늘면 간격에 맞춰 줄인다(8칸 약 0.69배) */
    private float flowerUnit() { return unit() * (float) Math.min(1, Math.pow((double) Garden.SLOTS / g.open, 0.8)); }

    public boolean lively() {
        if (recapLeft > 0 || g.combo > 0) return true;
        for (float[] r : drops) if (r[3] <= 2) return true;
        for (float v : pop) if (v > 0) return true;
        return false;
    }

    public int tap(float x, float y) {
        if (tag.contains(x, y)) return TAP_MENU;
        if (locked) return TAP_NONE;
        if (y < h * 0.18f || y > h * 0.88f) return TAP_NONE;
        lastCombo = g.tap();
        lastPan = w > 0 ? x / w : 0.5f;
        if (Garden.isRelease(lastCombo)) releaseNow = true;
        for (int i : g.bloomed) pop[i] = 1;
        // 종이 물방울: 톡한 자리 근처에서 꽃 쪽으로 떨어짐(꽃비면 꽃마다)
        int n = releaseNow ? g.open * 2 : 3;
        for (int k = 0; k < n; k++) {
            float[] r = drops[dropN];
            dropN = (dropN + 1) % drops.length;
            float fx = releaseNow ? slotX(k % g.open) : x;
            r[0] = fx + (float) (Math.random() - 0.5) * 50 * d;
            r[1] = Math.min(y, ground() - flowerUnit()) - (float) Math.random() * 60 * d;
            r[2] = (float) Math.random() * 80 * d;
            r[3] = 0;
        }
        return TAP_ACT;
    }

    public void draw(Canvas c) {
        if (w == 0) return;
        int key = season * 2 + (night ? 1 : 0);
        if (back == null || key != backKey) {
            back = makeBack();
            backKey = key;
        }
        float shift = -(xOff - 0.5f) * w * PAD;
        c.drawBitmap(back, shift - w * PAD / 2, 0, null);
        float nk = night ? 1 : 0;
        float sway = (float) Math.sin(t * 0.9);
        int n = g.open;
        float fu = flowerUnit();
        for (int i = 0; i < n; i++) {
            float sw = sway * 0.6f + (float) Math.sin(t * 1.3 + i * 1.7) * 0.4f;
            art.draw(c, g.slots[i], slotX(i) + shift * 0.4f, ground(), fu, sw, nk * 0.55f, pop[i]);
        }
        drawDrops(c);
        if (night) fireflies(c);
        drawTag(c);
        if (recapLeft > 0 && recap != null) banner(c, recap, (float) Math.min(1, recapLeft));
        if (probe != null) {
            tp.setTextSize(11 * d);
            tp.setColor(night ? 0xAAFFFFFF : 0xAA14304A);
            c.drawText(probe, w / 2f, h * 0.95f, tp);
        }
    }

    // ── 계절·밤 배경(바뀔 때만 다시 그림)
    private static final int[][] SKY = {{0xFFF7ECD3, 0xFFFBE0E6}, {0xFFDDF0F7, 0xFFF7F1D8}, {0xFFF7E6CC, 0xFFF6D2B8}, {0xFFEEF2F7, 0xFFF7F4EE}};
    private static final int[][] HILLS = {
            {0xFFE8D9F0, 0xFFCFE8D8, 0xFFB5DDB9},
            {0xFFBFE3D0, 0xFFA8D8B5, 0xFF8FCB9A},
            {0xFFF2C9A0, 0xFFE8B48A, 0xFFD6B97E},
            {0xFFDDE6F0, 0xFFEAF0F6, 0xFFFDFDFB}};

    private Bitmap makeBack() {
        int bw = (int) (w * (1 + PAD));
        Bitmap b = Bitmap.createBitmap(bw, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        int[] sky = SKY[season];
        if (night) PaperKit.sky(c, p, bw, h, 0xFF1E2747, 0xFF46497A);
        else PaperKit.sky(c, p, bw, h, sky[0], sky[1]);
        // 해·달: 오린 종이 동그라미
        path.reset();
        path.addCircle(bw * 0.76f, h * 0.30f, 34 * d, Path.Direction.CW);
        PaperKit.layer(c, p, path, night ? 0xFFFFF4C9 : 0xFFFFE6A8, d, 3 * d);
        if (night) {
            p.setColor(0xFF1E2747);
            c.drawCircle(bw * 0.76f + 14 * d, h * 0.30f - 8 * d, 30 * d, p);
            p.setColor(0xCCFFF4DE);
            for (int k = 0; k < 18; k++) {
                float sx = (k * 97 % 100) / 100f * bw, sy = h * (0.04f + (k * 53 % 100) / 100f * 0.42f);
                c.drawCircle(sx, sy, (1 + k % 3 * 0.6f) * d, p);
            }
        }
        // 종이 구름(낮) 두 장
        if (!night) {
            cloud(c, bw * 0.22f, h * 0.36f, 46 * d);
            cloud(c, bw * 0.58f, h * 0.44f, 32 * d);
        }
        int[] cols = HILLS[season];
        for (int k = 0; k < cols.length; k++) {
            float base = h * (0.58f + 0.10f * k);
            PaperKit.hill(path, 0, bw, base, h * 0.025f, 1.2f + k * 0.45f, k * 1.9f + season, h);
            PaperKit.layer(c, p, path, night ? FlowerArt.dim(cols[k], 0.6f) : cols[k], d, (3 + 3 * k) * d);
        }
        // 맨 앞 흙 띠(꽃이 심긴 자리): 갈색 종이 한 장
        PaperKit.hill(path, 0, bw, h * 0.815f, h * 0.006f, 3, 0.5f, h);
        PaperKit.layer(c, p, path, night ? 0xFF4A3F4F : season == 3 ? 0xFFF2F4F7 : 0xFFC9A57E, d, 8 * d);
        PaperKit.grainOver(c, p, d, 0, 0, bw, h, 26);
        return b;
    }

    private void cloud(Canvas c, float x, float y, float r) {
        path.reset();
        path.addCircle(x, y, r * 0.6f, Path.Direction.CW);
        path.addCircle(x + r * 0.6f, y + r * 0.1f, r * 0.45f, Path.Direction.CW);
        path.addCircle(x - r * 0.6f, y + r * 0.12f, r * 0.42f, Path.Direction.CW);
        path.addRect(x - r * 0.95f, y + r * 0.1f, x + r * 0.95f, y + r * 0.5f, Path.Direction.CW);
        PaperKit.layer(c, p, path, 0xFFFFFBF2, d, 3 * d);
    }

    private void drawDrops(Canvas c) {
        for (float[] r : drops) {
            if (r[3] > 2) continue;
            float s = 5 * d;
            path.reset();
            path.moveTo(r[0], r[1] - s * 1.6f);
            path.quadTo(r[0] + s, r[1], r[0], r[1] + s * 0.6f);
            path.quadTo(r[0] - s, r[1], r[0], r[1] - s * 1.6f);
            path.close();
            p.setColor(0x22000000);
            c.save();
            c.translate(d, 2 * d);
            c.drawPath(path, p);
            c.restore();
            p.setColor(0xE6A8D4F0);
            c.drawPath(path, p);
            p.setColor(0xCCFFFFFF);
            c.drawCircle(r[0] - s * 0.3f, r[1] - s * 0.2f, s * 0.22f, p);
        }
    }

    private void fireflies(Canvas c) {
        for (int k = 0; k < 9; k++) {
            float fx = (float) (w * (0.1 + 0.8 * ((k * 0.37 + 0.13 * Math.sin(t * 0.21 + k)) % 1.0)));
            float fy = (float) (h * (0.45 + 0.28 * ((k * 0.61 % 1.0)) + 0.03 * Math.sin(t * 0.5 + k * 2)));
            float a = (float) (0.55 + 0.45 * Math.sin(t * 1.7 + k * 1.3));
            float r = 14 * d;
            glow.setShader(new RadialGradient(fx, fy, r, PaperKit.alpha(0xFFFFF2A0, (int) (150 * a)), 0x00FFF2A0, Shader.TileMode.CLAMP));
            c.drawCircle(fx, fy, r, glow);
            p.setColor(PaperKit.alpha(0xFFFFFBD0, (int) (255 * a)));
            c.drawCircle(fx, fy, 2.2f * d, p);
        }
    }

    private void drawTag(Canvas c) {
        PaperKit.tape(c, p, path, d, tag.centerX(), tag.centerY(), tag.width(), tag.height(), -2, 0xE6FFF4DE);
        tp.setTextSize(14 * d);
        tp.setColor(0xFF5B4B3A);
        String s = "종이 정원 · 꽃잎 " + Garden.fmt(g.petals) + (g.combo > 1 ? "  ×" + g.combo : "");
        c.drawText(s, tag.centerX(), tag.centerY() + 5 * d, tp);
    }

    private void banner(Canvas c, String s, float a) {
        tp.setTextSize(13 * d);
        float tw = Math.min(w - 20 * d, tp.measureText(s) + 28 * d), y = h * 0.30f;
        p.setColor(PaperKit.alpha(0xFFFFFBF2, (int) (235 * a)));
        c.drawRoundRect(w / 2f - tw / 2, y - 20 * d, w / 2f + tw / 2, y + 14 * d, 10 * d, 10 * d, p);
        tp.setColor(PaperKit.alpha(0xFF5B4B3A, (int) (255 * a)));
        c.drawText(s, w / 2f, y + 2 * d, tp);
    }
}
