package com.jh.garden;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

import com.jh.paperkit.PaperKit;

import java.util.Calendar;

/**
 * 종이 정원 배경화면 한 장면(연결 규칙 2번: size·xOff·step·draw·lively·tap·locked·probe·showRecap).
 * 그림(공용 PaperKit, 종이 바다 v10과 같은 기법): 계절 색 몽환 하늘 + 번지는 빛 + 오린 종이 언덕 세 겹
 * (먼 언덕은 초점 흐림, 가까운 종이는 물감 번짐·섬유·흰 단면) + 맨 앞 언덕에 꽃 다섯 송이 + 종이결
 * + 매 프레임 빛 알갱이(보케)·흙 위 일렁이는 햇살·맨 앞 흐린 풀잎.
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
    private PaperKit.Brush brush;
    private final PaperKit.Focus far = new PaperKit.Focus(), leaf = new PaperKit.Focus();
    private final PaperKit.Bokeh bokeh = new PaperKit.Bokeh(12, 41, 0xFFFFF4E6, 0xFFFFD9E6, 0xFFE6F7C8);
    private final PaperKit.Caustics sun = new PaperKit.Caustics();
    private boolean leafReady, leafNight;
    private int backKey = -1, season;
    private boolean night;
    private double t, recapLeft, clockLeft;
    private String recap;
    /** 물방울: x, y, vy, 나이(초) */
    private final float[][] drops = new float[24][4];
    private int dropN;
    private final float[] pop = new float[Garden.SLOTS];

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
        leafReady = false;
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
    private float slotX(int i) { return w * (0.13f + 0.185f * i) + (i % 2 == 0 ? -1 : 1) * 4 * d; }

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
        int n = releaseNow ? Garden.SLOTS * 2 : 3;
        for (int k = 0; k < n; k++) {
            float[] r = drops[dropN];
            dropN = (dropN + 1) % drops.length;
            float fx = releaseNow ? slotX(k % Garden.SLOTS) : x;
            r[0] = fx + (float) (Math.random() - 0.5) * 50 * d;
            r[1] = Math.min(y, ground() - unit()) - (float) Math.random() * 60 * d;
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
        for (int i = 0; i < Garden.SLOTS; i++) {
            float sw = sway * 0.6f + (float) Math.sin(t * 1.3 + i * 1.7) * 0.4f;
            art.draw(c, g.slots[i], slotX(i) + shift * 0.4f, ground(), unit(), sw, nk * 0.55f, pop[i]);
        }
        // 흙 위 일렁이는 햇살(낮만, 아주 옅게): 나뭇잎 사이로 비치는 빛
        if (!night) sun.draw(c, w, h, ground() - 4 * d, h, t, d, shift * 0.6f, 0.07f, 0.5f, 5, 2, -4, 3);
        drawDrops(c);
        if (night) fireflies(c);
        bokeh.draw(c, w, h, t, d, shift * 0.5f, night ? 0.75f : 0.55f, 0.85f);
        foregroundBlur(c, shift);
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
        if (brush == null) { brush = new PaperKit.Brush(d); brush.fiberAlpha(95); }
        brush.reset();
        int[] sky = SKY[season];
        int top = night ? 0xFF1E2747 : PaperKit.dream(sky[0], 1), bot = night ? 0xFF46497A : PaperKit.dream(sky[1], 1);
        PaperKit.sky(c, p, bw, h, top, bot);
        // 번지는 빛: 해(달) 쪽에서 내려오는 따뜻한 빛 + 아래쪽 분홍 노을(종이 바다와 같은 몽환 톤)
        Paint gp = new Paint(Paint.ANTI_ALIAS_FLAG);
        gp.setShader(new RadialGradient(bw * 0.76f, h * 0.30f, h * 0.5f, night ? 0x30FFF4C9 : 0x55FFF6EA, 0x00FFF6EA, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, bw, h, gp);
        gp.setShader(new RadialGradient(bw * 0.15f, h * 0.62f, w * 0.8f, night ? 0x18B9A7E8 : 0x26F6B8D0, 0x00F6B8D0, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, bw, h, gp);
        // 해·달: 오린 종이 동그라미
        path.reset();
        path.addCircle(bw * 0.76f, h * 0.30f, 34 * d, Path.Direction.CW);
        brush.sheet(c, path, night ? 0xFFFFF4C9 : 0xFFFFE6A8, 2.5f, h * 0.30f - 34 * d, 68 * d);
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
            int col = PaperKit.dream(night ? FlowerArt.dim(cols[k], 0.6f) : cols[k], 1);
            if (k == 0) {
                // 먼 언덕: 아주 작게 그려 늘려 붙여 초점이 나간 것처럼(미니어처 디오라마)
                brush.fiber(false);
                Canvas fc = far.begin(bw, h, 0.16f);
                brush.sheet(fc, path, PaperKit.mix(col, bot, 0.25f), 3, base - h * 0.03f, h * 0.2f);
                brush.fiber(true);
                far.draw(c, 0, 0, 1);
            } else {
                brush.sheet(c, path, col, 3 + 2 * k, base - h * 0.03f, h * 0.2f);
            }
        }
        // 맨 앞 흙 띠(꽃이 심긴 자리): 갈색 종이 한 장
        PaperKit.hill(path, 0, bw, h * 0.815f, h * 0.006f, 3, 0.5f, h);
        brush.sheet(c, path, PaperKit.dream(night ? 0xFF4A3F4F : season == 3 ? 0xFFF2F4F7 : 0xFFC9A57E, 0.5f), 6, h * 0.81f, h * 0.2f);
        brush.grainOver(c, 0, 0, bw, h, false);
        return b;
    }

    /** 맨 앞 왼쪽 아래·오른쪽 아래, 초점이 나간 큰 풀잎 몇 장(작게 그려 늘림). 패럴랙스가 가장 크다 */
    private void foregroundBlur(Canvas c, float shift) {
        if (!leafReady || leafNight != night) {
            leafNight = night;
            int lw = (int) (w * 1.3f), lh = (int) (h * 0.4f);
            Canvas lc = leaf.begin(lw, lh, 0.08f);
            Paint lp = new Paint(Paint.ANTI_ALIAS_FLAG);
            Path b = new Path();
            float[][] blades = {{0.02f, 0.10f, 0.20f}, {0.10f, 0.25f, 0.30f}, {0.92f, 0.20f, 1.12f}, {1.02f, 0.40f, 1.20f}};
            int[] bc = {0xFF4F8F6A, 0xFF6FAE7E, 0xFF5E9E74, 0xFF7FBF8A};
            for (int i = 0; i < blades.length; i++) {
                float[] k = blades[i];
                float x0 = k[0] * w, tipY = k[1] * lh, x1 = k[2] * w;
                b.reset();
                b.moveTo(x0, lh);
                b.quadTo((x0 + x1) / 2 - 20 * d, lh * 0.5f, (x0 + x1) / 2 + 30 * d, tipY);
                b.quadTo((x0 + x1) / 2 + 10 * d, lh * 0.55f, x1, lh);
                b.close();
                lp.setColor(night ? FlowerArt.dim(bc[i], 0.6f) : bc[i]);
                lc.drawPath(b, lp);
            }
            leafReady = true;
        }
        float sway = (float) Math.sin(t * 0.3) * 5 * d;
        leaf.draw(c, -w * 0.15f + shift * 2.2f + sway, h * 0.66f, night ? 0.28f : 0.36f);
    }

    private void cloud(Canvas c, float x, float y, float r) {
        // 동그라미 넷을 하나로 합친 모양(겹친 선이 안 보이게)
        path.reset();
        path.addCircle(x, y, r * 0.6f, Path.Direction.CW);
        Path o = new Path();
        o.addCircle(x + r * 0.6f, y + r * 0.1f, r * 0.45f, Path.Direction.CW);
        path.op(o, Path.Op.UNION);
        o.reset();
        o.addCircle(x - r * 0.6f, y + r * 0.12f, r * 0.42f, Path.Direction.CW);
        path.op(o, Path.Op.UNION);
        o.reset();
        o.addRoundRect(x - r * 0.95f, y + r * 0.1f, x + r * 0.95f, y + r * 0.5f, r * 0.2f, r * 0.2f, Path.Direction.CW);
        path.op(o, Path.Op.UNION);
        brush.sheet(c, path, 0xFFFFFBF2, 2.5f, y - r * 0.6f, r * 1.1f);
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
