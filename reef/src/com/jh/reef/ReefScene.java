package com.jh.reef;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Random;

/**
 * 배경화면 한 장면: 물빛 그라데이션·빛줄기·먼 바위(패럴랙스)·모래, 가운데 아래 잠든 거북과 등 위 산호, 헤엄치는 물고기, 해류 손님,
 * 위쪽 상태 알약(톡 → 앱), 톡 물빛 파문. 안드로이드 Canvas만 쓰고 그림 파일은 없다(전부 코드 로우폴리).
 */
final class ReefScene {
    static final int TAP_NONE = 0, TAP_ACT = 1, TAP_MENU = 2;

    final Reef r;
    final float d;
    int w, h;
    /** 실제 시각(ms). autoClock이면 step마다 지금 시각으로 */
    long clock = System.currentTimeMillis();
    boolean autoClock = true;
    /** 보이는 동안 물고기 수입을 쌓을지(배경화면 active 엔진만) */
    boolean economy = true;
    /** 시험용: 0~24 시각 고정(음수면 clock 사용) */
    float hourOverride = -1;
    boolean locked;
    /** 런처 페이지 위치 0~1 (가운데 0.5) */
    float xOff = 0.5f;
    String recap;
    float recapT;
    String toast;
    float toastT;
    /** 마지막 톡의 콤보 수와 소나기 여부(소리용) */
    int lastCombo;
    boolean lastShower;
    /** 확인 모드: 화면 아래에 xOff·톡 경로·fps 한 줄 */
    String probe;

    double t;
    private final Random rnd = new Random(7);
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bg = new Paint();
    private final List<Fish> fish = new ArrayList<>();
    private Fish visitor;
    private final List<Fx> fx = new ArrayList<>();
    private final float[] bubX = new float[18], bubY = new float[18], bubS = new float[18];
    private final float[] dotX = new float[46], dotY = new float[46], dotP = new float[46];
    private float[] farRidge, nearRidge, sandPts;
    private int sandCols;
    private float[] kelpX, kelpH;
    private int bgKey = -1;
    private final RectF pill = new RectF();

    static final class Fish {
        int sp;
        int shape;
        int[] col;
        float x, y, vx, vy, tx, ty, L, ph, face = 1, heart, spin, attract, hatch, retarget;
        boolean visitor;
    }

    static final class Fx {
        int kind; // 0 파문 1 글자 2 하트 3 반짝 4 거품 5 콤보 글자
        float x, y, t, life, vy;
        String s;
        int color;
    }

    ReefScene(Reef r, float density) {
        this.r = r;
        this.d = density;
        tp.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        tp.setTextAlign(Paint.Align.CENTER);
    }

    void size(int w, int h) {
        if (w == this.w && h == this.h) return;
        this.w = w;
        this.h = h;
        bgKey = -1;
        Random g = new Random(11);
        for (int i = 0; i < bubX.length; i++) { bubX[i] = g.nextFloat() * w; bubY[i] = g.nextFloat() * h; bubS[i] = (2 + g.nextFloat() * 4) * d; }
        for (int i = 0; i < dotX.length; i++) { dotX[i] = g.nextFloat() * w; dotY[i] = h * (0.1f + g.nextFloat() * 0.75f); dotP[i] = g.nextFloat() * 6.28f; }
        farRidge = ridge(g, 15, 0.58f, 0.68f);
        nearRidge = ridge(g, 12, 0.68f, 0.77f);
        sandCols = 16;
        sandPts = new float[(sandCols + 1) * 3 * 2];
        float W = w * 1.3f;
        for (int c = 0; c <= sandCols; c++) {
            float[] ys = {0.785f, 0.86f, 1.02f};
            for (int row = 0; row < 3; row++) {
                int k = (row * (sandCols + 1) + c) * 2;
                sandPts[k] = -w * 0.15f + W * c / sandCols + (row == 2 || c == 0 || c == sandCols ? 0 : (g.nextFloat() - 0.5f) * W / sandCols * 0.6f);
                sandPts[k + 1] = h * ys[row] + (row == 2 ? 0 : (g.nextFloat() - 0.5f) * h * 0.02f);
            }
        }
        kelpX = new float[8];
        kelpH = new float[8];
        for (int i = 0; i < kelpX.length; i++) { kelpX[i] = -w * 0.1f + g.nextFloat() * w * 1.2f; kelpH[i] = h * (0.28f + g.nextFloat() * 0.25f); }
        // 처음 물고기는 이미 헤엄치고 있게
        fish.clear();
        sync(false);
    }

    private float[] ridge(Random g, int n, float lo, float hi) {
        float[] a = new float[(n + 1) * 2];
        float W = w * 1.4f;
        for (int i = 0; i <= n; i++) {
            a[i * 2] = -w * 0.2f + W * i / n;
            a[i * 2 + 1] = h * (lo + g.nextFloat() * (hi - lo));
        }
        return a;
    }

    // ── 시간·색 ──
    float hour() {
        if (hourOverride >= 0) return hourOverride;
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(clock);
        return c.get(Calendar.HOUR_OF_DAY) + c.get(Calendar.MINUTE) / 60f;
    }

    /** 1 낮, 0 밤 */
    float light() {
        float hr = hour();
        if (hr < 5 || hr >= 20.5f) return 0;
        if (hr < 7) return (hr - 5) / 2f;
        if (hr < 17) return 1;
        return 1 - (hr - 17) / 3.5f;
    }

    /** 노을·새벽 분홍 정도 */
    float blush() {
        float hr = hour();
        float a = 1 - Math.abs(hr - 18.2f) / 1.6f, b = 1 - Math.abs(hr - 6.2f) / 1.2f;
        return Math.max(0, Math.max(a, b * 0.7f));
    }

    private static final int[][] PAL = {
            // 위, 가운데, 아래, 먼 바위, 가까운 바위, 모래1, 모래2
            {0xFF86DCE4, 0xFF3A9CC4, 0xFF235A92, 0xFF5596BE, 0xFF41809F, 0xFFF3E3C3, 0xFFE3CBA0},
            {0xFF95D9B8, 0xFF3B8A80, 0xFF1A4752, 0xFF3F7F72, 0xFF2F6A60, 0xFFB9C79A, 0xFF97A87A},
            {0xFF4A5AA8, 0xFF262B66, 0xFF0E1030, 0xFF2E3570, 0xFF222858, 0xFF3A3F78, 0xFF2C3066},
            {0xFFDDF3FF, 0xFF8DB4E0, 0xFF46508A, 0xFFB4D2F0, 0xFF97B8E0, 0xFFF0F7FF, 0xFFD6E6F8}};

    int pal(int i) {
        int c = PAL[r.sea][i];
        float l = light();
        c = Poly.mix(Poly.shade(c, 0.45f + 0.55f * l), 0xFF141838, (1 - l) * 0.35f);
        if (i == 0) c = Poly.mix(c, 0xFFF6A6B8, blush() * 0.45f);
        if (i == 1) c = Poly.mix(c, 0xFFB9A7E8, blush() * 0.25f);
        return c;
    }

    // ── 물고기 맞추기 ──
    void sync(boolean hatch) {
        int[] have = new int[Reef.SPECIES];
        for (Fish f : fish) have[f.sp]++;
        for (int sp = 0; sp < Reef.SPECIES; sp++) {
            while (have[sp] > r.fish[sp]) {
                for (int i = fish.size() - 1; i >= 0; i--) if (fish.get(i).sp == sp) { fish.remove(i); break; }
                have[sp]--;
            }
            while (have[sp] < r.fish[sp]) { fish.add(spawn(sp, hatch)); have[sp]++; }
        }
    }

    float turtleX() { return w * 0.5f + (0.5f - xOff) * w * 0.22f; }
    float turtleY() { return h * 0.81f; }
    float shellW() { return Math.min(w * 0.62f, h * 0.30f); }

    private Fish spawn(int sp, boolean hatch) {
        Fish f = new Fish();
        f.sp = sp;
        f.shape = Reef.SHAPE[sp];
        f.col = Reef.COL[sp];
        f.L = 34 * d * Reef.SIZE[sp] * (0.9f + rnd.nextFloat() * 0.2f);
        if (hatch) {
            f.x = turtleX();
            f.y = turtleY() - shellW() * 0.35f;
            f.hatch = 1;
            burst(f.x, f.y, 8);
        } else {
            f.x = rnd.nextFloat() * w;
            f.y = h * (0.16f + rnd.nextFloat() * 0.6f);
        }
        f.ph = rnd.nextFloat() * 6.28f;
        f.face = rnd.nextBoolean() ? 1 : -1;
        pick(f);
        return f;
    }

    private void pick(Fish f) {
        if (f.shape == Reef.JELLY) {
            f.tx = Math.max(f.L, Math.min(w - f.L, f.x + (rnd.nextFloat() - 0.5f) * w * 0.3f));
            f.ty = h * (0.15f + rnd.nextFloat() * 0.5f);
        } else {
            f.tx = f.L + rnd.nextFloat() * (w - 2 * f.L);
            f.ty = h * (0.15f + rnd.nextFloat() * 0.55f);
        }
        f.retarget = 4 + rnd.nextFloat() * 6;
    }

    // ── 움직임 ──
    void step(double dt) {
        float s = (float) dt;
        t += dt;
        if (autoClock) clock = System.currentTimeMillis();
        if (economy) r.step(dt);
        sync(true);
        for (Fish f : fish) move(f, s);
        // 해류 손님
        if (visitor == null && !locked && r.visitorDue(clock)) {
            visitor = new Fish();
            visitor.visitor = true;
            visitor.sp = -1;
            visitor.shape = Reef.VISITOR_SHAPE[r.sea];
            visitor.col = Reef.VISITOR_COL[r.sea];
            visitor.L = 34 * d * 2.8f;
            visitor.x = -visitor.L;
            visitor.y = h * 0.34f;
            visitor.face = 1;
        }
        if (visitor != null) {
            float sp = (w + visitor.L * 2) / (Reef.VISIT_STAY_MS / 1000f);
            visitor.x += sp * s;
            visitor.y = h * 0.34f + (float) Math.sin(t * 0.4) * h * 0.03f;
            visitor.ph += s * 3;
            if (rnd.nextFloat() < s * 6) addFx(3, visitor.x - visitor.L * 0.4f, visitor.y + (rnd.nextFloat() - 0.5f) * visitor.L * 0.5f, null, 0xFFFFF4DE, 1.2f);
            if (visitor.x > w + visitor.L) { r.visitorLeft(clock); visitor = null; }
        }
        for (int i = 0; i < bubX.length; i++) {
            bubY[i] -= (14 + bubS[i] * 3) * d * s / d;
            bubX[i] += (float) Math.sin(t + i) * 4 * d * s;
            if (bubY[i] < h * 0.04f) { bubY[i] = h * (0.8f + rnd.nextFloat() * 0.1f); bubX[i] = rnd.nextFloat() * w; }
        }
        for (int i = fx.size() - 1; i >= 0; i--) {
            Fx e = fx.get(i);
            e.t += s;
            e.y += e.vy * s;
            if (e.t >= e.life) fx.remove(i);
        }
        // 거북 숨 거품
        if (rnd.nextFloat() < s * 0.25f) addFx(4, turtleX() + shellW() * 0.66f, turtleY() - shellW() * 0.12f, null, 0xFFFFFFFF, 3f);
        if (recapT > 0) recapT -= s;
        if (toastT > 0) toastT -= s;
    }

    private void move(Fish f, float s) {
        f.ph += s * (f.shape == Reef.JELLY ? 3 : 7);
        f.retarget -= s;
        if (f.attract > 0) f.attract -= s;
        if (f.heart > 0) f.heart -= s;
        if (f.spin > 0) f.spin -= s;
        if (f.hatch > 0) f.hatch = Math.max(0, f.hatch - s * 0.8f);
        float dx = f.tx - f.x, dy = f.ty - f.y;
        float dist = (float) Math.hypot(dx, dy);
        if (dist < f.L * 0.6f || f.retarget <= 0) { if (f.attract <= 0) pick(f); }
        float speed = (f.shape == Reef.JELLY ? 10 : f.shape == Reef.RAY ? 22 : 28) * d * (f.attract > 0 ? 2.6f : 1) * (f.hatch > 0 ? 1.8f : 1);
        float ax = dist > 0 ? dx / dist * speed : 0, ay = dist > 0 ? dy / dist * speed * 0.6f : 0;
        if (f.shape == Reef.JELLY) { ax *= 0.4f; ay = (float) Math.sin(f.ph * 0.6f) * -12 * d + ay * 0.5f; }
        float k = Math.min(1, s * 1.2f);
        f.vx += (ax - f.vx) * k;
        f.vy += (ay - f.vy) * k;
        f.x += f.vx * s;
        f.y += f.vy * s;
        if (f.shape != Reef.JELLY && Math.abs(f.vx) > 3 * d) {
            float want = f.vx > 0 ? 1 : -1;
            f.face += (want - f.face) * Math.min(1, s * 5);
        }
    }

    boolean lively() { return true; }

    // ── 톡 ──
    int tap(float x, float y) {
        lastCombo = 0;
        lastShower = false;
        if (w == 0) return TAP_NONE;
        if (!locked && pill.contains(x, y)) return TAP_MENU;
        if (locked) return TAP_NONE;
        if (visitor != null && Math.hypot(x - visitor.x, y - visitor.y) < visitor.L * 0.8f) {
            double gift = r.befriend(clock);
            int idx = Reef.SPECIES + r.sea;
            burst(visitor.x, visitor.y, 14);
            for (int i = 0; i < 6; i++) addFx(2, visitor.x + (rnd.nextFloat() - 0.5f) * visitor.L, visitor.y, null, 0xFFF6A6B8, 1.6f);
            showToast(Reef.VISITOR[idx - Reef.SPECIES] + "와 친구가 됐어요! 물빛 +" + Reef.fmt(gift));
            visitor.x = w * 10; // 다음 step에서 퇴장 처리 대신 바로 치움
            visitor = null;
            lastShower = true;
            return TAP_ACT;
        }
        double v = r.tap(clock);
        int combo = r.combo;
        lastCombo = combo;
        lastShower = combo % Reef.COMBO_SHOWER == 0;
        addFx(0, x, y, null, combo >= 5 ? comboColor(combo) : 0xFFFFFFFF, 0.9f);
        addFx(1, x, y - 10 * d, "+" + Reef.fmt(Math.max(1, v)), 0xFFFFF4DE, 1.1f);
        if (combo >= 3) {
            fx.removeIf(e -> e.kind == 5); // 콤보 글자는 하나만
            addFx(5, x, y - 34 * d, combo + " 콤보", comboColor(combo), 0.9f);
        }
        if (lastShower) {
            burst(x, y, 18);
            for (int i = 0; i < 14; i++) addFx(3, rnd.nextFloat() * w, h * (0.1f + rnd.nextFloat() * 0.4f), null, 0xFF7FF3FF, 1.4f + rnd.nextFloat());
            for (Fish f : fish) { f.heart = 1.2f; addFx(2, f.x, f.y - f.L * 0.4f, null, 0xFFF6A6B8, 1.3f); }
            showToast("물빛 소나기! ×" + String.format(java.util.Locale.US, "%.2f", Reef.comboMul(combo)));
        }
        float reach = w * 0.38f;
        for (Fish f : fish) {
            float dd = (float) Math.hypot(f.x - x, f.y - y);
            if (dd < f.L * 0.7f) { f.heart = 1.2f; f.spin = 0.6f; addFx(2, f.x, f.y - f.L * 0.4f, null, 0xFFF6A6B8, 1.3f); }
            if (dd < reach) {
                f.attract = 2.2f;
                f.tx = x + (rnd.nextFloat() - 0.5f) * 40 * d;
                f.ty = y + (rnd.nextFloat() - 0.5f) * 30 * d;
            }
        }
        float sw = shellW();
        if (Math.abs(x - turtleX()) < sw * 0.5f && y > turtleY() - sw * 0.4f && y < turtleY() + 10 * d) {
            for (int i = 0; i < 3; i++) addFx(4, turtleX() + sw * 0.66f, turtleY() - sw * 0.12f - i * 6 * d, null, 0xFFFFFFFF, 2.5f);
        }
        return TAP_ACT;
    }

    /** 콤보가 오를수록 민트 → 라벤더 → 분홍 → 버터 */
    static int comboColor(int combo) {
        int[] cs = {0xFF9FE3CF, 0xFFB9A7E8, 0xFFF6A6B8, 0xFFFFE08A};
        float k = Math.min(1f, (combo - 3) / (float) (Reef.COMBO_CAP - 3)) * (cs.length - 1);
        int i = Math.min(cs.length - 2, (int) k);
        return Poly.mix(cs[i], cs[i + 1], k - i);
    }

    void showRecap(String s) { if (s != null) { recap = s; recapT = 7; } }
    void showToast(String s) { toast = s; toastT = 3.5f; }

    private void addFx(int kind, float x, float y, String s, int color, float life) {
        Fx e = new Fx();
        e.kind = kind; e.x = x; e.y = y; e.s = s; e.color = color; e.life = life;
        e.vy = kind == 1 ? -30 * d : kind == 2 ? -24 * d : kind == 4 ? -40 * d : kind == 3 ? -6 * d : kind == 5 ? -14 * d : 0;
        fx.add(e);
    }

    private void burst(float x, float y, int n) {
        for (int i = 0; i < n; i++) addFx(4, x + (rnd.nextFloat() - 0.5f) * 30 * d, y + (rnd.nextFloat() - 0.5f) * 20 * d, null, 0xFFFFFFFF, 1 + rnd.nextFloat());
    }

    // ── 그리기 ──
    void draw(Canvas c) {
        if (w == 0) return;
        float l = light();
        drawWater(c, l);
        drawBack(c, l);
        drawSand(c);
        drawDecor(c, true);
        drawTurtle(c, l);
        drawDecor(c, false);
        float night = 1 - l;
        for (Fish f : fish) {
            float glow = f.shape == Reef.JELLY ? 0.7f : r.sea == 2 ? 0.35f : night * 0.3f;
            float L = f.L * (1 - f.hatch * 0.5f);
            float dir = f.spin > 0 ? (float) Math.cos(f.spin * 10) : f.face;
            if (Math.abs(dir) < 0.15f) dir = dir < 0 ? -0.15f : 0.15f;
            FishArt.draw(c, p, f.shape, f.col, f.x, f.y, L, dir, f.ph, glow);
        }
        if (visitor != null) FishArt.draw(c, p, visitor.shape, visitor.col, visitor.x, visitor.y, visitor.L, 1, visitor.ph, 1);
        drawBubbles(c, l);
        drawFx(c);
        if (!locked) drawPill(c);
        drawTexts(c);
    }

    private void drawWater(Canvas c, float l) {
        int key = r.sea * 1000 + (int) (hour() * 4) + (locked ? 500 : 0);
        if (key != bgKey) {
            bgKey = key;
            bg.setShader(new LinearGradient(0, 0, 0, h, new int[]{pal(0), pal(1), pal(2)}, new float[]{0, 0.45f, 1}, Shader.TileMode.CLAMP));
        }
        c.drawRect(0, 0, w, h, bg);
        // 빛줄기
        float ray = (r.sea == 2 ? 0.035f : 0.11f) * (0.25f + 0.75f * l);
        for (int i = 0; i < 4; i++) {
            float sway = (float) Math.sin(t * 0.17 + i * 1.7) * w * 0.05f;
            float x0 = w * (0.12f + i * 0.26f) + sway, top = w * 0.05f, bot = w * (0.16f + (i % 2) * 0.08f);
            Poly.quad(c, p, x0 - top, -10, x0 + top, -10, x0 + bot + w * 0.18f, h * 0.8f, x0 - bot + w * 0.18f, h * 0.8f, Poly.alpha(0xFFFFFFFF, ray * (i % 2 == 0 ? 1 : 0.6f)));
        }
        // 물결 띠 (맨 위)
        if (r.sea != 2) {
            for (int i = 0; i < 9; i++) {
                float x0 = w * i / 8f + (float) Math.sin(t * 0.5 + i) * 8 * d;
                Poly.tri(c, p, x0 - w * 0.08f, 0, x0 + w * 0.08f, 0, x0, h * 0.03f + (float) Math.sin(t + i) * 4 * d, Poly.alpha(0xFFFFFFFF, 0.08f + 0.05f * l));
            }
        }
        // 오로라 (빙하 바다 밤)
        if (r.sea == 3 && l < 0.6f) {
            float a = (0.6f - l) / 0.6f;
            for (int b = 0; b < 3; b++) {
                int col = b == 1 ? 0xFFF6A6B8 : 0xFF9FE3CF;
                for (int i = 0; i < 10; i++) {
                    float x0 = w * i / 9f, x1 = w * (i + 1) / 9f;
                    float y0 = h * (0.08f + b * 0.05f) + (float) Math.sin(t * 0.3 + i * 0.8 + b) * h * 0.025f;
                    float y1 = h * (0.08f + b * 0.05f) + (float) Math.sin(t * 0.3 + (i + 1) * 0.8 + b) * h * 0.025f;
                    Poly.quad(c, p, x0, y0, x1, y1, x1, y1 + h * 0.06f, x0, y0 + h * 0.06f, Poly.alpha(col, 0.12f * a));
                }
            }
        }
        // 얼음 조각 (빙하 바다 위)
        if (r.sea == 3) {
            Random g = new Random(5);
            for (int i = 0; i < 5; i++) {
                float cx = (g.nextFloat() * w * 1.3f - w * 0.15f) - (xOff - 0.5f) * w * 0.1f, cy = h * 0.02f, s = (14 + g.nextFloat() * 18) * d;
                Poly.tri(c, p, cx - s, cy, cx + s, cy, cx + s * 0.2f, cy + s * 0.7f, Poly.alpha(0xFFFFFFFF, 0.55f));
                Poly.tri(c, p, cx + s * 0.2f, cy + s * 0.7f, cx + s, cy, cx + s * 0.6f, cy + s * 0.35f, Poly.alpha(0xFFCDE8FF, 0.6f));
            }
        }
    }

    private void drawBack(Canvas c, float l) {
        float px = (0.5f - xOff);
        // 먼 바위 (흐림)
        drawRidge(c, farRidge, px * w * 0.08f, Poly.mix(pal(3), pal(1), 0.35f));
        // 다시마 (숲 바다), 해초 (산호초)
        if (r.sea == 1 || r.sea == 0) {
            int n = r.sea == 1 ? kelpX.length : 4;
            for (int i = 0; i < n; i++) {
                float bx = kelpX[i] + px * w * 0.14f, hh = r.sea == 1 ? kelpH[i] : kelpH[i] * 0.35f;
                int col = r.sea == 1 ? Poly.mix(0xFF4E8F6A, pal(1), 0.35f) : Poly.mix(0xFF6FBF8E, pal(1), 0.4f);
                drawKelp(c, bx, h * 0.79f, hh, 7 * d, col, i);
            }
        }
        // 심해: 바위 첨탑 + 빛점
        if (r.sea == 2) {
            Random g = new Random(9);
            for (int i = 0; i < 5; i++) {
                float bx = g.nextFloat() * w * 1.2f - w * 0.1f + px * w * 0.12f, hh = h * (0.12f + g.nextFloat() * 0.18f), bw = (20 + g.nextFloat() * 20) * d;
                int col = Poly.mix(0xFF2A2F66, pal(1), 0.3f);
                float gy = h * 0.79f;
                Poly.tri(c, p, bx - bw, gy, bx, gy - hh, bx, gy, Poly.shade(col, 1.15f));
                Poly.tri(c, p, bx, gy - hh, bx + bw * 0.8f, gy, bx, gy, Poly.shade(col, 0.85f));
            }
        }
        drawRidge(c, nearRidge, px * w * 0.16f, Poly.mix(pal(4), pal(2), 0.2f));
        // 플랑크톤 빛점 (밤, 심해는 늘)
        float a = r.sea == 2 ? 0.9f : (1 - l) * 0.8f;
        if (a > 0.02f) {
            for (int i = 0; i < dotX.length; i++) {
                float tw = 0.5f + 0.5f * (float) Math.sin(t * 1.3 + dotP[i]);
                p.setColor(Poly.alpha(i % 5 == 0 ? 0xFFFFE08A : 0xFF7FF3FF, a * tw * 0.8f));
                c.drawCircle(dotX[i] + (float) Math.sin(t * 0.2 + i) * 6 * d, dotY[i], (1.2f + tw) * d, p);
            }
        }
    }

    private void drawRidge(Canvas c, float[] a, float shift, int col) {
        for (int i = 0; i + 3 < a.length; i += 2) {
            float x0 = a[i] + shift, y0 = a[i + 1], x1 = a[i + 2] + shift, y1 = a[i + 3];
            float base = h * 0.85f;
            float mx = (x0 + x1) / 2, my = Math.min(y0, y1) + Math.abs(y1 - y0) * 0.3f;
            Poly.tri(c, p, x0, y0, x1, y1, mx, base, Poly.shade(col, (i / 2) % 2 == 0 ? 1.06f : 0.96f));
            Poly.tri(c, p, x0, y0, mx, base, x0, base, Poly.shade(col, 0.92f));
            Poly.tri(c, p, x1, y1, x1, base, mx, base, Poly.shade(col, 0.88f));
            if (my < 0) break;
        }
    }

    private void drawKelp(Canvas c, float bx, float by, float hh, float bw, int col, int seed) {
        int seg = 6;
        float px = bx, py = by;
        for (int k = 1; k <= seg; k++) {
            float f = k / (float) seg;
            float nx = bx + (float) Math.sin(t * 0.7 + seed + k * 0.6) * 10 * d * f * 2, ny = by - hh * f;
            float w0 = bw * (1 - (k - 1) / (float) seg * 0.7f), w1 = bw * (1 - f * 0.7f);
            Poly.quad(c, p, px - w0, py, px + w0, py, nx + w1, ny, nx - w1, ny, Poly.shade(col, k % 2 == 0 ? 1.08f : 0.94f));
            // 잎
            float side = k % 2 == 0 ? 1 : -1;
            Poly.tri(c, p, nx, ny, nx + side * bw * 2.2f, ny + hh / seg * 0.3f, px, py, Poly.shade(col, 1.15f));
            px = nx; py = ny;
        }
    }

    private void drawSand(Canvas c) {
        float shift = (0.5f - xOff) * w * 0.22f;
        int s1 = pal(5), s2 = pal(6);
        int n = sandCols + 1;
        for (int row = 0; row < 2; row++) {
            for (int col = 0; col < sandCols; col++) {
                int a = (row * n + col) * 2, b = a + 2, cc = ((row + 1) * n + col) * 2, dd = cc + 2;
                float ax = sandPts[a] + shift, ay = sandPts[a + 1], bx = sandPts[b] + shift, by = sandPts[b + 1];
                float cx = sandPts[cc] + shift, cy = sandPts[cc + 1], dx = sandPts[dd] + shift, dy = sandPts[dd + 1];
                boolean alt = (col + row) % 2 == 0;
                Poly.tri(c, p, ax, ay, bx, by, cx, cy, Poly.shade(alt ? s1 : s2, row == 0 ? 1.04f : 0.97f));
                Poly.tri(c, p, bx, by, dx, dy, cx, cy, Poly.shade(alt ? s2 : s1, row == 0 ? 0.98f : 0.92f));
            }
        }
    }

    // ── 거북과 산호 ──
    private void drawTurtle(Canvas c, float l) {
        float cx = turtleX(), by = turtleY(), S = shellW();
        float breath = 1 + (float) Math.sin(t * 0.6) * 0.012f;
        boolean awake = r.awake();
        int shell = 0xFF7FC4AE, skin = 0xFFA6D9C4, flip = 0xFF8CCFB7, rim = 0xFFF0E2C0;
        if (r.sea == 2) { shell = 0xFF6E8FC8; skin = 0xFF9DB4E0; flip = 0xFF7FA0D8; rim = 0xFFDDE4FF; }
        float dim = 0.55f + 0.45f * l;
        shell = Poly.shade(shell, dim); skin = Poly.shade(skin, dim); flip = Poly.shade(flip, dim); rim = Poly.shade(rim, dim);
        // 그림자
        p.setColor(0x33000000);
        c.drawOval(cx - S * 0.62f, by - S * 0.03f, cx + S * 0.72f, by + S * 0.07f, p);
        // 뒷다리·꼬리
        Poly.tri(c, p, cx - S * 0.42f, by - S * 0.02f, cx - S * 0.62f, by + S * 0.04f, cx - S * 0.30f, by + S * 0.05f, Poly.shade(flip, 0.9f));
        Poly.tri(c, p, cx - S * 0.48f, by - S * 0.05f, cx - S * 0.60f, by - S * 0.02f, cx - S * 0.46f, by, Poly.shade(skin, 0.9f));
        // 머리 (오른쪽, 모래에 턱 괴고)
        float hb = awake ? (float) Math.sin(t * 1.2) * S * 0.015f : 0;
        float hx = cx + S * 0.58f, hy = by - S * 0.07f + hb, hw = S * 0.13f, hh = S * 0.085f;
        Poly.quad(c, p, cx + S * 0.38f, by - S * 0.12f, hx - hw * 0.4f, hy - hh, hx - hw * 0.4f, hy + hh, cx + S * 0.40f, by, Poly.shade(skin, 0.92f));
        float[] hxs = new float[7], hys = new float[7];
        for (int i = 0; i < 6; i++) {
            double a = Math.PI * 2 * i / 6 + 0.3;
            hxs[i] = hx + (float) Math.cos(a) * hw;
            hys[i] = hy + (float) Math.sin(a) * hh;
        }
        hxs[6] = hxs[0]; hys[6] = hys[0];
        for (int i = 0; i < 6; i++) Poly.lit(c, p, hx, hy, hxs[i], hys[i], hxs[i + 1], hys[i + 1], skin, 0);
        for (int i = 0; i < 6; i++) {
            float mx = (hxs[i] + hxs[i + 1]) / 2 - hx, my = (hys[i] + hys[i + 1]) / 2 - hy;
            float f = 1 + Math.max(-0.2f, Math.min(0.18f, (-mx * 0.5f - my) / hw * 0.25f));
            Poly.tri(c, p, hx, hy, hxs[i], hys[i], hxs[i + 1], hys[i + 1], Poly.shade(skin, f));
        }
        // 눈: 잘 때는 감은 눈, 깨면 반짝
        float ex = hx + hw * 0.25f, ey = hy - hh * 0.25f;
        p.setColor(0xFF2A2D44);
        if (awake) {
            c.drawCircle(ex, ey, S * 0.016f, p);
            p.setColor(0xFFFFFFFF);
            c.drawCircle(ex + S * 0.005f, ey - S * 0.006f, S * 0.006f, p);
        } else {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1.2f, S * 0.008f));
            c.drawArc(ex - S * 0.02f, ey - S * 0.012f, ex + S * 0.02f, ey + S * 0.014f, 20, 140, false, p);
            p.setStyle(Paint.Style.FILL);
        }
        p.setColor(0x66F48FA8);
        c.drawCircle(ex + S * 0.01f, ey + S * 0.035f, S * 0.018f, p);
        // 앞다리
        float fw = awake ? (float) Math.sin(t * 2) * S * 0.02f : 0;
        Poly.tri(c, p, cx + S * 0.30f, by - S * 0.04f, cx + S * 0.52f, by + S * 0.05f + fw, cx + S * 0.20f, by + S * 0.06f, flip);
        // 등딱지 (돔 로우폴리)
        c.save();
        c.translate(cx, by - S * 0.02f);
        c.scale(1, breath);
        float rx = S * 0.5f, ry = S * 0.36f;
        int n = 10;
        float[] ox = new float[n + 1], oy = new float[n + 1], ix = new float[n + 1], iy = new float[n + 1];
        for (int i = 0; i <= n; i++) {
            double a = Math.PI + Math.PI * i / n;
            ox[i] = (float) Math.cos(a) * rx;
            oy[i] = (float) Math.sin(a) * ry;
            ix[i] = (float) Math.cos(a) * rx * 0.6f;
            iy[i] = (float) Math.sin(a) * ry * 0.62f - ry * 0.22f;
        }
        float topX = 0, topY = -ry * 0.92f;
        for (int i = 0; i < n; i++) {
            int base = (i % 2 == 0) ? shell : Poly.shade(shell, 1.07f);
            shadeTri(c, ox[i], oy[i], ox[i + 1], oy[i + 1], ix[i], iy[i], base, rx);
            shadeTri(c, ix[i], iy[i], ox[i + 1], oy[i + 1], ix[i + 1], iy[i + 1], Poly.shade(base, 0.96f), rx);
            shadeTri(c, ix[i], iy[i], ix[i + 1], iy[i + 1], topX, topY, Poly.shade(i % 3 == 0 ? Poly.mix(shell, 0xFFFFF4DE, 0.25f) : shell, 1.04f), rx);
        }
        // 가장자리 띠 (크림, 톱니)
        for (int i = 0; i < 12; i++) {
            float x0 = -rx + rx * 2 * i / 12f, x1 = -rx + rx * 2 * (i + 1) / 12f;
            Poly.quad(c, p, x0, 0, x1, 0, x1 - rx * 0.01f, ry * 0.12f, x0 + rx * 0.01f, ry * 0.12f, Poly.shade(rim, i % 2 == 0 ? 1.0f : 0.92f));
        }
        c.restore();
        drawReef(c, cx, by - S * 0.02f, rx, ry * breath, l);
    }

    private void shadeTri(Canvas c, float x1, float y1, float x2, float y2, float x3, float y3, int base, float R) {
        float mx = (x1 + x2 + x3) / 3, my = (y1 + y2 + y3) / 3;
        float f = 1 + Math.max(-0.25f, Math.min(0.2f, (-mx * 0.55f - my * 1.0f) / R * 0.35f - 0.05f));
        Poly.tri(c, p, x1, y1, x2, y2, x3, y3, Poly.shade(base, f));
    }

    /** 등딱지 위 x(−1~1) 자리의 표면 높이 */
    private float shellTop(float fx, float rx, float ry) {
        return -ry * (float) Math.sqrt(Math.max(0, 1 - fx * fx)) * 0.92f;
    }

    private void drawReef(Canvas c, float cx, float cy, float rx, float ry, float l) {
        int st = r.stage;
        float dim = 0.6f + 0.4f * l;
        // 이끼·조약돌 (늘)
        Random g = new Random(3);
        for (int i = 0; i < 9; i++) {
            float fx = -0.75f + g.nextFloat() * 1.5f;
            float x = cx + fx * rx, y = cy + shellTop(fx, rx, ry) + 2 * d;
            float s = (5 + g.nextFloat() * 5) * d;
            Poly.tri(c, p, x - s, y, x + s, y, x + (g.nextFloat() - 0.5f) * s, y - s * 0.9f, Poly.shade(0xFF9FD3A0, dim * (0.9f + g.nextFloat() * 0.2f)));
        }
        pebble(c, cx - rx * 0.35f, cy + shellTop(-0.35f, rx, ry) + 1 * d, 6 * d, Poly.shade(0xFFC9BFD6, dim));
        pebble(c, cx + rx * 0.5f, cy + shellTop(0.5f, rx, ry) + 1 * d, 5 * d, Poly.shade(0xFFBFD0D6, dim));
        float u = Math.min(rx, 140 * d) / (100 * d); // 크기 단위
        if (st >= 1) {
            coral(c, cx - rx * 0.55f, cy + shellTop(-0.55f, rx, ry) + 2 * d, 26 * d * u, Poly.shade(0xFFF6A6B8, dim), 1, 2);
            coral(c, cx + rx * 0.15f, cy + shellTop(0.15f, rx, ry) + 2 * d, 22 * d * u, Poly.shade(0xFFFFB38A, dim), 2, 2);
            coral(c, cx + rx * 0.62f, cy + shellTop(0.62f, rx, ry) + 2 * d, 18 * d * u, Poly.shade(0xFFF6A6B8, dim), 3, 2);
        }
        if (st >= 2) {
            fan(c, cx - rx * 0.2f, cy + shellTop(-0.2f, rx, ry) + 2 * d, 40 * d * u, Poly.shade(0xFFB9A7E8, dim));
            anemone(c, cx + rx * 0.38f, cy + shellTop(0.38f, rx, ry) + 2 * d, 14 * d * u, Poly.shade(0xFF9FE3CF, dim), 0xFFF6A6B8);
            anemone(c, cx - rx * 0.72f, cy + shellTop(-0.72f, rx, ry) + 2 * d, 11 * d * u, Poly.shade(0xFFFFE08A, dim), 0xFFFFB38A);
        }
        if (st >= 3) {
            coral(c, cx - rx * 0.05f, cy + shellTop(-0.05f, rx, ry) + 2 * d, 52 * d * u, Poly.shade(0xFFFFB38A, dim), 4, 3);
            drawKelp(c, cx + rx * 0.5f, cy + shellTop(0.5f, rx, ry) + 2 * d, 60 * d * u, 3.5f * d * u, Poly.shade(0xFF6FBF8E, dim), 5);
            star(c, cx - rx * 0.45f, cy + shellTop(-0.45f, rx, ry) + 1 * d, 9 * d * u, Poly.shade(0xFFFFC857, dim));
        }
        if (st >= 4) {
            // 진주 등불 산호
            float x = cx + rx * 0.28f, y = cy + shellTop(0.28f, rx, ry) + 2 * d, hh = 70 * d * u;
            float sw = (float) Math.sin(t * 0.6) * 3 * d;
            Poly.quad(c, p, x - 3 * d, y, x + 3 * d, y, x + sw + 1.5f * d, y - hh, x + sw - 1.5f * d, y - hh, Poly.shade(0xFFB9A7E8, dim));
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
        if (r.awake()) {
            for (int i = 0; i < 6; i++) {
                double a = t * 0.5 + i * 1.05;
                int col = new int[]{0xFFF6A6B8, 0xFFFFE08A, 0xFF9FE3CF, 0xFFB9A7E8, 0xFF7FF3FF, 0xFFFFB38A}[i];
                p.setColor(Poly.alpha(col, 0.8f));
                c.drawCircle(cx + (float) Math.cos(a) * rx * 0.9f, cy - ry * 0.6f + (float) Math.sin(a) * ry * 0.5f, 2.5f * d, p);
            }
        }
        if (r.decor[7]) anemone(c, cx - rx * 0.88f, cy + shellTop(-0.88f, rx, ry) + 3 * d, 12 * d, 0xFF7FF3FF, 0xFFFFFFFF);
    }

    private void pebble(Canvas c, float x, float y, float s, int col) {
        float[] xs = new float[7], ys = new float[7];
        for (int i = 0; i <= 6; i++) {
            double a = Math.PI * 2 * i / 6;
            xs[i] = x + (float) Math.cos(a) * s;
            ys[i] = y + (float) Math.sin(a) * s * 0.75f;
        }
        for (int i = 0; i < 6; i++) Poly.tri(c, p, x, y, xs[i], ys[i], xs[i + 1], ys[i + 1], Poly.shade(col, 0.88f + ((i + 4) % 6) * 0.05f));
    }

    private void coral(Canvas c, float x, float y, float hh, int col, int seed, int depth) {
        float sway = (float) Math.sin(t * 0.8 + seed) * 0.06f;
        branch(c, x, y, -1.5708f + sway, hh, hh * 0.16f, col, depth, seed);
    }

    private void branch(Canvas c, float x, float y, float ang, float len, float wid, int col, int depth, int seed) {
        float ex = x + (float) Math.cos(ang) * len, ey = y + (float) Math.sin(ang) * len;
        float nx = (float) -Math.sin(ang), ny = (float) Math.cos(ang);
        float w2 = wid * 0.6f;
        Poly.tri(c, p, x + nx * wid, y + ny * wid, ex + nx * w2, ey + ny * w2, x - nx * wid, y - ny * wid, Poly.shade(col, 1.1f));
        Poly.tri(c, p, x - nx * wid, y - ny * wid, ex + nx * w2, ey + ny * w2, ex - nx * w2, ey - ny * w2, Poly.shade(col, 0.9f));
        if (depth <= 0) {
            p.setColor(Poly.shade(col, 1.25f));
            c.drawCircle(ex, ey, w2 * 1.3f, p);
            return;
        }
        float spread = 0.55f + (seed % 3) * 0.08f;
        branch(c, ex, ey, ang - spread, len * 0.68f, w2, col, depth - 1, seed + 1);
        branch(c, ex, ey, ang + spread * 0.8f, len * 0.6f, w2, col, depth - 1, seed + 2);
    }

    private void fan(Canvas c, float x, float y, float s, int col) {
        float sway = (float) Math.sin(t * 0.5) * 0.05f;
        int n = 7;
        for (int i = 0; i < n; i++) {
            double a1 = -Math.PI * 0.85 + Math.PI * 0.7 * i / n + sway, a2 = -Math.PI * 0.85 + Math.PI * 0.7 * (i + 1) / n + sway;
            Poly.tri(c, p, x, y, x + (float) Math.cos(a1) * s, y + (float) Math.sin(a1) * s, x + (float) Math.cos(a2) * s, y + (float) Math.sin(a2) * s,
                    Poly.shade(col, i % 2 == 0 ? 1.1f : 0.92f));
        }
    }

    private void anemone(Canvas c, float x, float y, float s, int col, int tip) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1.5f, s * 0.22f));
        p.setStrokeCap(Paint.Cap.ROUND);
        for (int i = 0; i < 7; i++) {
            float a = -2.6f + i * 0.35f + (float) Math.sin(t * 1.1 + i) * 0.12f;
            float ex = x + (float) Math.cos(a) * s * 1.4f, ey = y + (float) Math.sin(a) * s * 1.4f;
            p.setColor(col);
            c.drawLine(x, y - s * 0.2f, ex, ey, p);
            p.setColor(tip);
            c.drawPoint(ex, ey, p);
        }
        p.setStyle(Paint.Style.FILL);
        p.setStrokeCap(Paint.Cap.BUTT);
        Poly.quad(c, p, x - s * 0.5f, y, x + s * 0.5f, y, x + s * 0.35f, y - s * 0.35f, x - s * 0.35f, y - s * 0.35f, Poly.shade(col, 0.8f));
    }

    private void star(Canvas c, float x, float y, float s, int col) {
        for (int i = 0; i < 5; i++) {
            double a = -Math.PI / 2 + Math.PI * 2 * i / 5, b1 = a - Math.PI / 5, b2 = a + Math.PI / 5;
            float tx = x + (float) Math.cos(a) * s, ty = y + (float) Math.sin(a) * s * 0.7f;
            float l1x = x + (float) Math.cos(b1) * s * 0.4f, l1y = y + (float) Math.sin(b1) * s * 0.28f;
            float l2x = x + (float) Math.cos(b2) * s * 0.4f, l2y = y + (float) Math.sin(b2) * s * 0.28f;
            Poly.tri(c, p, x, y, l1x, l1y, tx, ty, Poly.shade(col, 1.1f));
            Poly.tri(c, p, x, y, tx, ty, l2x, l2y, Poly.shade(col, 0.88f));
        }
    }

    private void drawDecor(Canvas c, boolean back) {
        float S = shellW(), cx = turtleX(), sy = h * 0.825f, dim = 0.6f + 0.4f * light();
        if (back) {
            if (r.decor[2]) { // 작은 등대 조각
                float x = cx - S * 0.95f, hh = S * 0.42f, bw = S * 0.07f;
                Poly.quad(c, p, x - bw, sy, x + bw, sy, x + bw * 0.7f, sy - hh, x - bw * 0.7f, sy - hh, Poly.shade(0xFFFFF4DE, dim));
                Poly.quad(c, p, x - bw * 0.9f, sy - hh * 0.35f, x + bw * 0.9f, sy - hh * 0.35f, x + bw * 0.85f, sy - hh * 0.5f, x - bw * 0.85f, sy - hh * 0.5f, Poly.shade(0xFFF6A6B8, dim));
                Poly.quad(c, p, x - bw * 0.8f, sy - hh * 0.75f, x + bw * 0.8f, sy - hh * 0.75f, x + bw * 0.75f, sy - hh * 0.88f, x - bw * 0.75f, sy - hh * 0.88f, Poly.shade(0xFFF6A6B8, dim));
                Poly.tri(c, p, x - bw, sy - hh, x + bw, sy - hh, x + bw * 0.3f, sy - hh - bw * 0.8f, Poly.shade(0xFFB9A7E8, dim)); // 부러진 지붕
                p.setColor(Poly.alpha(0xFFFFE08A, 0.25f + 0.15f * (float) Math.sin(t)));
                c.drawCircle(x, sy - hh * 0.95f, bw * 1.6f, p);
            }
            if (r.decor[5]) { // 닻
                float x = cx - S * 0.62f, y = sy + S * 0.02f, s = S * 0.12f;
                int col = Poly.shade(0xFF9C8FB0, dim);
                Poly.quad(c, p, x - s * 0.07f, y, x + s * 0.07f, y, x + s * 0.32f, y - s * 1.1f, x + s * 0.18f, y - s * 1.1f, col);
                Poly.tri(c, p, x - s * 0.5f, y - s * 0.1f, x + s * 0.5f, y + s * 0.1f, x, y + s * 0.15f, Poly.shade(col, 0.85f));
            }
            if (r.decor[3]) { // 해초 정원
                for (int i = 0; i < 4; i++) drawKelp(c, cx + S * (0.78f + i * 0.08f), sy + 2 * d, S * (0.18f + (i % 2) * 0.1f), 3 * d, Poly.shade(0xFF6FBF8E, dim), 20 + i);
            }
        } else {
            if (r.decor[0]) fan(c, cx - S * 0.78f, sy + S * 0.04f, S * 0.22f, Poly.shade(0xFFF6A6B8, dim));
            if (r.decor[1]) { // 진주 조개
                float x = cx + S * 0.95f, y = sy + S * 0.05f, s = S * 0.09f;
                fan(c, x, y, s * 1.3f, Poly.shade(0xFFFFE3EA, dim));
                pebble(c, x, y - s * 0.4f, s * 0.35f, 0xFFFFFFFF);
            }
            if (r.decor[4]) { star(c, cx - S * 0.3f, sy + S * 0.09f, S * 0.04f, Poly.shade(0xFFF07A6A, dim)); star(c, cx + S * 0.75f, sy + S * 0.11f, S * 0.035f, Poly.shade(0xFFFFE08A, dim)); }
            if (r.decor[6]) { // 유리병
                float x = cx - S * 0.1f, y = sy + S * 0.1f, s = S * 0.06f;
                Poly.quad(c, p, x - s, y, x + s, y - s * 0.3f, x + s * 1.1f, y + s * 0.2f, x - s * 0.9f, y + s * 0.5f, Poly.alpha(0xFF9FE3CF, 0.8f));
                Poly.quad(c, p, x - s * 0.3f, y - s * 0.05f, x + s * 0.4f, y - s * 0.2f, x + s * 0.45f, y + s * 0.1f, x - s * 0.25f, y + s * 0.25f, 0xFFFFF4DE);
            }
        }
    }

    private void drawBubbles(Canvas c, float l) {
        for (int i = 0; i < bubX.length; i++) {
            p.setColor(Poly.alpha(0xFFFFFFFF, 0.18f + 0.1f * l));
            c.drawCircle(bubX[i], bubY[i], bubS[i], p);
            p.setColor(Poly.alpha(0xFFFFFFFF, 0.5f));
            c.drawCircle(bubX[i] - bubS[i] * 0.3f, bubY[i] - bubS[i] * 0.3f, bubS[i] * 0.3f, p);
        }
    }

    private void drawFx(Canvas c) {
        for (Fx e : fx) {
            float k = e.t / e.life, a = 1 - k;
            switch (e.kind) {
                case 0:
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(2 * d);
                    p.setColor(Poly.alpha(e.color, a * 0.7f));
                    c.drawCircle(e.x, e.y, (8 + 50 * k) * d, p);
                    p.setColor(Poly.alpha(0xFF7FF3FF, a * 0.4f));
                    c.drawCircle(e.x, e.y, (4 + 30 * k) * d, p);
                    p.setStyle(Paint.Style.FILL);
                    break;
                case 1:
                    tp.setTextSize(15 * d);
                    tp.setColor(Poly.alpha(0xFF1E3A5A, a * 0.35f));
                    c.drawText(e.s, e.x + d, e.y + d, tp);
                    tp.setColor(Poly.alpha(e.color, a));
                    c.drawText(e.s, e.x, e.y, tp);
                    break;
                case 2: {
                    float s = 6 * d;
                    p.setColor(Poly.alpha(e.color, a));
                    c.drawCircle(e.x - s * 0.5f, e.y, s * 0.55f, p);
                    c.drawCircle(e.x + s * 0.5f, e.y, s * 0.55f, p);
                    Poly.tri(c, p, e.x - s, e.y + s * 0.15f, e.x + s, e.y + s * 0.15f, e.x, e.y + s * 1.1f, Poly.alpha(e.color, a));
                    break;
                }
                case 3:
                    p.setColor(Poly.alpha(e.color, a));
                    c.drawCircle(e.x, e.y, 2.2f * d * a, p);
                    break;
                case 4: {
                    float rr = (2.5f + 2 * k) * d;
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(1.2f * d);
                    p.setColor(Poly.alpha(0xFFFFFFFF, a * 0.8f));
                    c.drawCircle(e.x + (float) Math.sin(e.t * 5 + e.x) * 3 * d, e.y, rr, p);
                    p.setStyle(Paint.Style.FILL);
                    break;
                }
                case 5: {
                    float pop = 1 + 0.35f * (float) Math.max(0, 1 - e.t * 8);
                    tp.setTextSize(19 * d * pop);
                    tp.setColor(Poly.alpha(0xFF1E3A5A, a * 0.35f));
                    c.drawText(e.s, e.x + d, e.y + d, tp);
                    tp.setColor(Poly.alpha(e.color, a));
                    c.drawText(e.s, e.x, e.y, tp);
                    break;
                }
                default: break;
            }
        }
    }

    private void drawPill(Canvas c) {
        String s = "물빛 " + Reef.fmt(r.glow) + "   ·   초당 " + Reef.fmt(r.rate());
        tp.setTextSize(13.5f * d);
        float tw = tp.measureText(s);
        float pw = tw + 64 * d, ph = 40 * d, cx = w / 2f, top = h * 0.055f;
        pill.set(cx - pw / 2, top, cx + pw / 2, top + ph);
        p.setColor(0x33FFFFFF);
        c.drawRoundRect(pill, ph / 2, ph / 2, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1 * d);
        p.setColor(0x55FFFFFF);
        c.drawRoundRect(pill, ph / 2, ph / 2, p);
        p.setStyle(Paint.Style.FILL);
        // 작은 등딱지 표시
        float ix = pill.left + 18 * d, iy = top + ph * 0.45f, ir = 8 * d;
        for (int i = 0; i < 5; i++) {
            double a1 = Math.PI + Math.PI * i / 5, a2 = Math.PI + Math.PI * (i + 1) / 5;
            Poly.tri(c, p, ix, iy + ir * 0.4f, ix + (float) Math.cos(a1) * ir, iy + ir * 0.4f + (float) Math.sin(a1) * ir * 0.8f,
                    ix + (float) Math.cos(a2) * ir, iy + ir * 0.4f + (float) Math.sin(a2) * ir * 0.8f, Poly.shade(0xFF9FE3CF, 0.9f + i * 0.05f));
        }
        tp.setColor(0x55102A44);
        c.drawText(s, cx + 10 * d, top + ph * 0.5f + 5 * d + d, tp);
        tp.setColor(0xFFFFFFFF);
        c.drawText(s, cx + 10 * d, top + ph * 0.5f + 5 * d, tp);
        // 거북 단계 점 5개
        float dy = top + ph + 9 * d;
        for (int i = 0; i < Reef.STAGES; i++) {
            p.setColor(i < r.stage ? 0xEEFFF4DE : 0x44FFFFFF);
            c.drawCircle(cx + (i - 2) * 11 * d, dy, 3 * d, p);
        }
    }

    private void drawTexts(Canvas c) {
        float y0 = locked ? h * 0.36f : h * 0.17f;
        if (recapT > 0 && recap != null) card(c, recap, y0, Math.min(1, recapT));
        if (toastT > 0 && toast != null) card(c, toast, y0 + (recapT > 0 ? 48 * d : 0), Math.min(1, toastT));
        if (probe != null) card(c, probe, h * 0.50f, 1);
    }

    private void card(Canvas c, String s, float y, float a) {
        tp.setTextSize(13 * d);
        float tw = Math.min(tp.measureText(s), w * 0.84f);
        RectF rc = new RectF(w / 2f - tw / 2 - 16 * d, y, w / 2f + tw / 2 + 16 * d, y + 36 * d);
        p.setColor(Poly.alpha(0xFF14304A, 0.45f * a));
        c.drawRoundRect(rc, 18 * d, 18 * d, p);
        tp.setColor(Poly.alpha(0xFFFFF4DE, a));
        String t2 = s;
        while (tp.measureText(t2) > w * 0.84f && t2.length() > 4) t2 = t2.substring(0, t2.length() - 2);
        if (!t2.equals(s)) t2 += "…";
        c.drawText(t2, w / 2f, y + 23 * d, tp);
    }

    // 시험용
    int fishOnScreen() { return fish.size(); }
    boolean visitorShown() { return visitor != null; }
    float visitorX() { return visitor == null ? -1 : visitor.x; }
    float visitorY() { return visitor == null ? -1 : visitor.y; }
    RectF pillRect() { return pill; }
}
