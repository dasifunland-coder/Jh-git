package com.jh.ferry;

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
import java.util.Random;

/**
 * 종이배 나루 배경화면 한 장면(연결 규칙 2번). 엔진(FerryWall, 모음 앱에선 FerryBridge)은 프레임·보임·터치만.
 * 약속: size·xOff·step·draw·lively·tap(TAP_NONE/ACT/MENU)·locked·probe·showRecap. 엔진 소리용 lastCombo·lastPan·releaseNow.
 *
 * 화면(기획 1절): 위 18% 아이콘 줄 · 하늘(시간대 4색)+먼 언덕(초점 흐림, 시차 0.1) · 45~70% 강(오른쪽→왼쪽, 물결 띠 시차 0.3, 물빛)
 * · 나루(왼쪽 아래: 접기 판·등불 기둥·나루지기 종이학) · 아래 12% 아이콘 줄. 맨 앞 흐린 갈대, 마지막 종이결.
 * 빈 곳 톡 = 입김 물결(반경 안 배가 빨라짐), 배 톡 = 이름·접는 법 쪽지, 종이학·꼬리표 톡 = 게임 화면.
 */
public final class FerryScene {
    public static final int TAP_NONE = 0, TAP_ACT = 1, TAP_MENU = 2;
    static final float PAD = 0.12f;
    static final float SKY_END = 0.45f, RIVER_TOP = 0.45f, RIVER_BOT = 0.70f;
    /** 레인 0(먼)~2(가까운) 물 위 y 비율과 크기 */
    static final float[] LANE_Y = {0.515f, 0.585f, 0.66f}, LANE_K = {0.78f, 0.9f, 1.04f};
    /** 시간대: 0 아침 · 1 낮 · 2 노을 · 3 밤 */
    /** 접기 판 자리(화면 비율: 왼·위·오른·아래) */
    static final float[] BOARD = {0.04f, 0.735f, 0.44f, 0.835f};
    static final int MORNING = 0, DAY = 1, DUSK = 2, NIGHT = 3;
    static final int[] SKY_TOP = {0xFFF9E3CF, 0xFFBFE2F4, 0xFFF4C4A6, 0xFF2F3A6E};
    static final int[] SKY_BOT = {0xFFFCEBD9, 0xFFEAF4F0, 0xFFDCC5EC, 0xFF5A5C98};
    static final int[] WATER = {0xFFA9D6E6, 0xFF8FCBE8, 0xFFB5A9DA, 0xFF3E4D88};
    static final int[] HILL = {0xFFE7D2E6, 0xFFC9E3D2, 0xFFD7B7D8, 0xFF424C82};
    static final int[] BANK = {0xFFD9E7B6, 0xFFC4E2A8, 0xFFE2C6B2, 0xFF4B5A8A};

    public final Ferry g;
    final float d;
    public int w, h;
    public float xOff = 0.5f;
    public boolean locked;
    public String probe;
    public int lastCombo;
    public float lastPan = 0.5f;
    public boolean releaseNow;
    /** 시각(0~24). 음수면 기기 시계를 본다(렌더 시험은 정해 넣음) */
    public float hourOverride = -1;
    int phase = -1;
    /** 배경을 그린 때의 나루 모습(시설을 사면 다시 그림) */
    private int lookDrawn = -1;
    /** 등불 줄 종이 등 색 */
    static final int[] LANTERN = {0xFFF6B7C4, 0xFFFBE6A0, 0xFFB5E0CB, 0xFFF9C9A8};

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bp = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Path path = new Path();
    private final RectF tag = new RectF(), crane = new RectF(), tmp = new RectF();
    private Bitmap back, waves, glow;
    private PaperKit.Brush brush;
    private final SoftFocus far = new SoftFocus(), front = new SoftFocus();
    private final PaperKit.Bokeh bokeh = new PaperKit.Bokeh(11, 13, 0, 0, 0);
    private final PaperKit.Caustics caustics = new PaperKit.Caustics();
    private BoatArt art;
    private double t, recapLeft, noteLeft, clockLeft;
    private String recap, noteTitle, noteSub;
    private float noteX, noteY;
    /** 톡 물결: x, y, 나이 */
    private final float[][] rip = new float[8][3];
    private int ripN;
    /** 떠내려오는 것(빈 화면 방지): x(0~1), 레인 y, 종류, 속도 */
    private final float[][] drift = new float[3][4];
    private final Random rnd = new Random(7);
    /** 귀항 반짝임: x, y, 나이 */
    private final float[][] spark = new float[4][3];
    private int sparkN;

    public FerryScene(Ferry g, float density) {
        this.g = g;
        this.d = density;
        tp.setTypeface(Font.loaded());
        tp.setTextAlign(Paint.Align.CENTER);
        for (float[] r : rip) r[2] = 99;
        for (float[] s : spark) s[2] = 99;
        for (int i = 0; i < drift.length; i++) newDrift(drift[i], 0.15f + 0.35f * i);
    }

    public void size(int w, int h) {
        if (w == this.w && h == this.h) return;
        this.w = w;
        this.h = h;
        back = null;
        waves = null;
        art = new BoatArt(d);
        float tw = 132 * d, th = 32 * d;
        tag.set(w * 0.74f - tw / 2, h * 0.835f - th / 2, w * 0.74f + tw / 2, h * 0.835f + th / 2);
        crane.set(w * 0.47f, h * 0.73f, w * 0.62f, h * 0.83f);
    }

    public RectF tagRect() { return tag; }
    public RectF craneRect() { return crane; }

    public void showRecap(String s) {
        if (s == null) return;
        recap = s;
        recapLeft = 6;
    }

    float hour() {
        if (hourOverride >= 0) return hourOverride;
        Calendar c = Calendar.getInstance();
        return c.get(Calendar.HOUR_OF_DAY) + c.get(Calendar.MINUTE) / 60f;
    }

    static int phaseOf(float hr) {
        if (hr >= 19 || hr < 6) return NIGHT;
        if (hr < 10) return MORNING;
        if (hr < 17) return DAY;
        return DUSK;
    }

    public boolean night() { return phase == NIGHT; }

    public void step(double dt) {
        t += dt;
        releaseNow = false;
        if ((clockLeft -= dt) <= 0 || phase < 0) {
            clockLeft = 30;
            int ph = phaseOf(hour());
            if (ph != phase) { phase = ph; back = null; waves = null; }
        }
        if (g.look() != lookDrawn) { lookDrawn = g.look(); back = null; }
        g.night = phase == NIGHT;
        g.step(dt);
        for (Ferry.Boat b : g.homed) {
            float[] s = spark[sparkN];
            sparkN = (sparkN + 1) % spark.length;
            s[0] = 0.2f;
            s[1] = LANE_Y[2];
            s[2] = 0;
        }
        if (!g.newNotes.isEmpty()) {
            int n = g.newNotes.get(0);
            showNote("쪽지가 왔어요", Ferry.NOTE_TITLES[n], w * 0.25f, h * LANE_Y[2] - 40 * d);
        }
        if (recapLeft > 0) recapLeft -= dt;
        if (noteLeft > 0) noteLeft -= dt;
        for (float[] r : rip) r[2] += dt;
        for (float[] s : spark) s[2] += dt;
        for (float[] f : drift) {
            f[0] -= f[3] * dt;
            if (f[0] < -0.1f) newDrift(f, 1.1f);
        }
    }

    private void newDrift(float[] f, float x) {
        f[0] = x;
        f[1] = rnd.nextInt(3);
        f[2] = rnd.nextInt(4);   // 0 꽃잎 · 1 나뭇잎 · 2 물고기 그림자 · 3 다른 장소 선물(작은 상자)
        f[3] = (0.7f + rnd.nextFloat() * 0.4f) / (float) Ferry.CROSS_SEC;
    }

    /** 쉬어도 되면 false(엔진 5fps). 배가 강 위에서 움직일 때·톡 연출 중에만 true(강 물결은 느린 프레임으로도 보임) */
    public boolean lively() {
        if (recapLeft > 0 || noteLeft > 0 || g.combo > 0 || g.wind > 0) return true;
        if (!g.river.isEmpty() || !g.back.isEmpty()) return true;
        for (float[] r : rip) if (r[2] < 1.2f) return true;
        return false;
    }

    float shift() { return -(xOff - 0.5f) * w * PAD; }

    float boatX(double x) { return (float) x * w + shift() * 0.3f; }

    public int tap(float x, float y) {
        if (tag.contains(x, y) || crane.contains(x, y)) return TAP_MENU;
        if (locked) return TAP_NONE;
        if (y < h * 0.18f || y > h * 0.88f) return TAP_NONE;
        // 배 톡 = 이름·접는 법 쪽지(콤보 아님)
        Ferry.Boat hit = null;
        float best = 1e9f;
        for (int pass = 0; pass < 2; pass++) {
            for (Ferry.Boat b : pass == 0 ? g.river : g.back) {
                int lane = pass == 0 ? b.lane : 2;
                float bx = boatX(b.x), by = h * LANE_Y[lane], hw = art.half(b.gene, LANE_K[lane]);
                if (Math.abs(x - bx) < hw * 1.1f && y > by - hw * 1.6f && y < by + hw * 0.4f) {
                    float dd = Math.abs(x - bx);
                    if (dd < best) { best = dd; hit = b; }
                }
            }
        }
        if (hit != null) {
            showNote(hit.gene.name(), hit.gene.recipe(), x, y - 50 * d);
            return TAP_NONE;
        }
        // 빈 곳 톡 = 입김 물결
        int lane = 0;
        for (int i = 1; i < 3; i++) if (Math.abs(y - h * LANE_Y[i]) < Math.abs(y - h * LANE_Y[lane])) lane = i;
        lastCombo = g.tap((x - shift() * 0.3f) / w, lane, 0.2);
        lastPan = w > 0 ? x / w : 0.5f;
        if (Ferry.isRelease(lastCombo)) releaseNow = true;
        float[] r = rip[ripN];
        ripN = (ripN + 1) % rip.length;
        r[0] = x;
        r[1] = y;
        r[2] = 0;
        return TAP_ACT;
    }

    private void showNote(String title, String sub, float x, float y) {
        noteTitle = title;
        noteSub = sub;
        noteX = x;
        noteY = y;
        noteLeft = 4;
    }

    // ───────────────────────────── 매 프레임

    public void draw(Canvas c) {
        if (w == 0) return;
        if (phase < 0) step(0);
        if (back == null) back = makeBack();
        if (waves == null) waves = makeWaves();
        float shift = shift();
        c.drawBitmap(back, shift - w * PAD / 2, 0, null);
        boolean night = phase == NIGHT;
        // 물결 띠: 시차 0.3 + 강을 따라 왼쪽으로 아주 천천히 흐름
        float ww = waves.getWidth() / 2f, flow = (float) ((t * 6 * d) % ww);
        c.drawBitmap(waves, -flow + shift * 0.3f - w * PAD * 0.15f, h * RIVER_TOP, bp);
        caustics.draw(c, w, h, h * (RIVER_TOP + 0.02f), h * RIVER_BOT, t, d, shift * 0.3f, night ? 0.06f : 0.13f, 0.45f, -7, 1.5f, -4, -1);
        if (night) reflections(c, shift);
        drawDrift(c, shift);
        // 배: 먼 레인부터
        for (int lane = 0; lane < 3; lane++) {
            for (Ferry.Boat b : g.river) if (b.lane == lane) boat(c, b, lane, -1, night);
            if (lane == 2) for (Ferry.Boat b : g.back) boat(c, b, 2, 1, night);
        }
        drawBoard(c, shift, night);
        if (g.flagpole) flag(c, shift);
        lanternString(c, shift);
        drawRipples(c);
        drawSparks(c);
        if (night) lanterns(c, shift, 1);
        else if (phase == DUSK) lanterns(c, shift, 0.45f);
        front.draw(c, shift * 1.6f - w * PAD * 0.8f, 0, 1);
        bokeh.draw(c, w, h, t, d, shift * 0.5f, night ? 0.35f : 0.55f, 0.85f);
        drawTag(c);
        if (noteLeft > 0 && noteTitle != null) note(c, (float) Math.min(1, noteLeft));
        if (recapLeft > 0 && recap != null) banner(c, recap, (float) Math.min(1, recapLeft));
        if (probe != null) {
            tp.setTextSize(11 * d);
            tp.setColor(0xAA14304A);
            c.drawText(probe, w / 2f, h * 0.95f, tp);
        }
    }

    private void boat(Canvas c, Ferry.Boat b, int lane, int dir, boolean night) {
        float k = LANE_K[lane];
        float x = boatX(b.x), y = h * LANE_Y[lane];
        float open = g.wind > 0 ? (float) Math.min(1, g.wind) : 0;
        int water = PaperKit.dream(WATER[Math.max(0, phase)], 1);
        art.draw(c, b.gene, x, y, k, dir, t, open, night, water, b.gift);
        if (b.boost > 0) {   // 입김 받은 배 뒤 작은 물살
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.4f * d);
            p.setColor(PaperKit.alpha(0xFFFFFFFF, (float) Math.min(1, b.boost) * 0.7f));
            float hw = art.half(b.gene, k), sx = x - dir * hw * 1.1f;
            for (int i = 0; i < 3; i++) c.drawLine(sx - dir * i * 6 * d, y + (i - 1) * 3 * d, sx - dir * (i * 6 + 10) * d, y + (i - 1) * 3 * d, p);
            p.setStyle(Paint.Style.FILL);
        }
    }

    private void drawDrift(Canvas c, float shift) {
        for (float[] f : drift) {
            float x = boatX(f[0]), y = h * LANE_Y[(int) f[1]] + 3 * d, k = LANE_K[(int) f[1]] * d;
            float bob = (float) Math.sin(t * 1.3 + f[3] * 1000) * 1.5f * d;
            c.save();
            c.translate(x, y + bob);
            c.rotate((float) Math.sin(t * 0.7 + f[3] * 500) * 20);
            switch ((int) f[2]) {
                case 0:   // 꽃잎
                    p.setColor(PaperKit.dream(0xFFF6B7C4, 1));
                    tmp.set(-5 * k, -3 * k, 5 * k, 3 * k);
                    c.drawOval(tmp, p);
                    p.setColor(0x66FFFFFF);
                    tmp.set(-3 * k, -2.2f * k, 2 * k, 0);
                    c.drawOval(tmp, p);
                    break;
                case 1:   // 나뭇잎
                    path.rewind();
                    path.moveTo(-7 * k, 0);
                    path.quadTo(0, -6 * k, 7 * k, 0);
                    path.quadTo(0, 6 * k, -7 * k, 0);
                    p.setColor(PaperKit.dream(0xFFB9DC8E, 1));
                    c.drawPath(path, p);
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(0.8f * d);
                    p.setColor(0x80FFFFFF);
                    c.drawLine(-6 * k, 0, 6 * k, 0, p);
                    p.setStyle(Paint.Style.FILL);
                    break;
                case 2:   // 물고기 그림자(바다 마을에서 배를 따라온 물고기)
                    p.setColor(0x22243A6A);
                    tmp.set(-9 * k, 1 * k, 5 * k, 6 * k);
                    c.drawOval(tmp, p);
                    path.rewind();
                    path.moveTo(4 * k, 3.5f * k);
                    path.lineTo(10 * k, 0.5f * k);
                    path.lineTo(10 * k, 6.5f * k);
                    path.close();
                    c.drawPath(path, p);
                    break;
                default:  // 다른 장소 선물: 끈 묶은 작은 종이 상자
                    p.setColor(0x22061224);
                    c.drawRect(-5 * k + d, -6 * k + d, 5 * k + d, 2 * k + d, p);
                    p.setColor(PaperKit.dream(0xFFF8E38C, 1));
                    c.drawRect(-5 * k, -6 * k, 5 * k, 2 * k, p);
                    p.setColor(PaperKit.dream(0xFFF08A7A, 1));
                    c.drawRect(-0.8f * k, -6 * k, 0.8f * k, 2 * k, p);
                    c.drawRect(-5 * k, -2.8f * k, 5 * k, -1.2f * k, p);
                    break;
            }
            c.restore();
        }
    }

    /** 접기 판 위 배들(칸마다 한 척) */
    private void drawBoard(Canvas c, float shift, boolean night) {
        int n = g.slots();
        float bx0 = w * BOARD[0] + shift, by0 = h * BOARD[1];
        float cw = (w * (BOARD[2] - BOARD[0]) - 8 * d) / 3, chh = (h * (BOARD[3] - BOARD[1]) - 8 * d) / 2;
        int water = PaperKit.dream(WATER[Math.max(0, phase)], 1);
        for (int i = 0; i < n; i++) {
            float cx = bx0 + 4 * d + cw * (i % 3 + 0.5f), cy = by0 + 4 * d + chh * (i / 3 + 0.72f);
            if (i < g.board.size()) art.folding(c, g.board.get(i).gene, cx, cy, 0.9f, g.board.get(i).fold, t, water);
        }
    }

    private void drawRipples(Canvas c) {
        p.setStyle(Paint.Style.STROKE);
        for (float[] r : rip) {
            if (r[2] > 1.2f) continue;
            float k = r[2] / 1.2f;
            p.setStrokeWidth((2.6f - 1.6f * k) * d);
            p.setColor(PaperKit.alpha(0xFFFFFFFF, (int) (210 * (1 - k))));
            tmp.set(r[0] - (12 + 70 * k) * d, r[1] - (5 + 26 * k) * d, r[0] + (12 + 70 * k) * d, r[1] + (5 + 26 * k) * d);
            c.drawOval(tmp, p);
            if (k > 0.2f) {
                float k2 = (k - 0.2f) / 0.8f;
                p.setColor(PaperKit.alpha(0xFFFFFFFF, (int) (150 * (1 - k2))));
                tmp.set(r[0] - (8 + 46 * k2) * d, r[1] - (3 + 17 * k2) * d, r[0] + (8 + 46 * k2) * d, r[1] + (3 + 17 * k2) * d);
                c.drawOval(tmp, p);
            }
        }
        p.setStyle(Paint.Style.FILL);
    }

    private void drawSparks(Canvas c) {
        for (float[] s : spark) {
            if (s[2] > 1.5f) continue;
            float k = s[2] / 1.5f, x = boatX(s[0]), y = h * s[1] - 20 * d - 30 * d * k;
            p.setColor(PaperKit.alpha(0xFFFFF1B0, 1 - k));
            for (int i = 0; i < 5; i++) {
                double a = i * 1.256 + t;
                c.drawCircle(x + (float) Math.cos(a) * 14 * d * k, y + (float) Math.sin(a) * 8 * d * k, 2.2f * d * (1 - k * 0.5f), p);
            }
        }
    }

    /** 밤: 물에 비친 등불(세로 일렁이는 빛 줄) */
    private void reflections(Canvas c, float shift) {
        float lx = w * 0.40f + shift;
        for (int i = 0; i < 7; i++) {
            float y = h * (RIVER_TOP + 0.10f + i * 0.022f);
            float wob = (float) Math.sin(t * 1.8 + i * 1.3) * 5 * d;
            p.setColor(PaperKit.alpha(0xFFFFD98A, 0.32f - i * 0.035f));
            c.drawRect(lx - (9 - i) * d + wob, y, lx + (9 - i) * d + wob, y + 3 * d, p);
        }
        for (Ferry.Boat b : g.river) {
            float x = boatX(b.x), y = h * LANE_Y[b.lane] + 6 * d;
            p.setColor(0x33FFD98A);
            c.drawRect(x - 4 * d, y, x + 4 * d, y + 2 * d, p);
            c.drawRect(x - 3 * d, y + 5 * d, x + 3 * d, y + 7 * d, p);
        }
        if (g.lighthouse) {   // 등대 빛 줄기: 강 위를 천천히 오가며 쓸고 지나감
            float hx = lighthouseX(shift), hy = h * 0.455f - 39 * d;
            double sw = Math.sin(t * 0.35) * 0.22;
            float len = w * 1.3f, spread = 0.06f;
            for (int k = 0; k < 2; k++) {
                float sp = spread * (k == 0 ? 1.6f : 0.7f);
                path.rewind();
                path.moveTo(hx, hy);
                path.lineTo(hx - len * (float) Math.cos(sw - sp), hy + len * (float) Math.sin(sw - sp) * 0.35f);
                path.lineTo(hx - len * (float) Math.cos(sw + sp), hy + len * (float) Math.sin(sw + sp) * 0.35f);
                path.close();
                p.setColor(PaperKit.alpha(0xFFFFF1C8, k == 0 ? 0.08f : 0.13f));
                c.drawPath(path, p);
            }
            p.setColor(0x55FFF1C8);
            c.drawCircle(hx, hy, 9 * d, p);
            p.setColor(0xFFFFF8E0);
            c.drawCircle(hx, hy, 3 * d, p);
        }
    }

    private void glow() {
        if (glow != null) return;
        int s = (int) (60 * d);
        glow = Bitmap.createBitmap(s * 2, s * 2, Bitmap.Config.ARGB_8888);
        Paint gp = new Paint(Paint.ANTI_ALIAS_FLAG);
        gp.setShader(new RadialGradient(s, s, s, new int[]{0xAAFFE2A0, 0x33FFD98A, 0x00FFD98A}, new float[]{0, 0.4f, 1}, Shader.TileMode.CLAMP));
        new Canvas(glow).drawCircle(s, s, s, gp);
    }

    float lighthouseX(float shift) { return w * (1 + PAD) * 0.93f - w * PAD / 2 + shift; }

    /** 등불 줄 양 끝(화면 비율): 기둥(왼쪽, 깃발대가 있으면 깃대) → 등불 기둥 */
    static final float STR_X0 = 0.06f, STR_X1 = 0.40f, STR_Y = 0.632f;

    /** 깃발대 꼭대기 깃발(바람에 팔랑) */
    private void flag(Canvas c, float shift) {
        float x = w * STR_X0 + shift, top = h * 0.575f;
        float fw = 26 * d, fh = 15 * d, wv = g.wind > 0 ? 1.6f : 1;
        path.rewind();
        path.moveTo(x + 1.5f * d, top);
        int n = 8;
        for (int i = 1; i <= n; i++) {
            float k = (float) i / n;
            path.lineTo(x + fw * k, top + fh * 0.5f * k + (float) Math.sin(t * 3 * wv - k * 4) * 2.5f * d * k);
        }
        for (int i = n; i >= 0; i--) {
            float k = (float) i / n;
            path.lineTo(x + fw * k, top + fh - fh * 0.5f * k + (float) Math.sin(t * 3 * wv - k * 4) * 2.5f * d * k);
        }
        path.close();
        p.setColor(PaperKit.dream(phase == NIGHT ? 0xFFB98CA8 : 0xFFF08A7A, 1));
        c.drawPath(path, p);
        p.setColor(0x33FFFFFF);
        c.drawRect(x + 1.5f * d, top + fh * 0.25f, x + fw * 0.5f, top + fh * 0.4f, p);
    }

    /** 나루 위 등불 줄: 종이 등 넷(낮엔 꺼진 색종이, 노을엔 은은하게, 밤엔 환하게) */
    private void lanternString(Canvas c, float shift) {
        float x0 = w * STR_X0 + shift, x1 = w * STR_X1 + shift, y = h * STR_Y, sag = 16 * d;
        float sway = (float) Math.sin(t * 0.9) * 1.5f * d;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1f * d);
        p.setColor(phase == NIGHT ? 0x99D9C9E0 : 0x887A6450);
        path.rewind();
        path.moveTo(x0, y);
        path.quadTo((x0 + x1) / 2 + sway, y + sag * 2, x1, y - 4 * d);
        c.drawPath(path, p);
        p.setStyle(Paint.Style.FILL);
        float lit = phase == NIGHT ? 1 : phase == DUSK ? 0.45f : 0;
        for (int i = 0; i < 4; i++) {
            float k = 0.18f + i * 0.21f, u = 1 - k;
            float lx = u * u * x0 + 2 * u * k * ((x0 + x1) / 2 + sway) + k * k * x1;
            float ly = u * u * y + 2 * u * k * (y + sag * 2) + k * k * (y - 4 * d);
            float sw = (float) Math.sin(t * 1.3 + i * 1.7) * 2.5f;
            c.save();
            c.rotate(sw, lx, ly);
            int col = PaperKit.dream(LANTERN[i], 1);
            if (lit > 0) {
                float fl = 0.85f + 0.15f * (float) Math.sin(t * 4.7 + i * 2.1);
                glow();
                bp.setAlpha((int) (200 * lit * fl));
                float gs = 0.42f * (glow.getWidth() / 2f);
                tmp.set(lx - gs, ly + 9.5f * d - gs, lx + gs, ly + 9.5f * d + gs);
                c.drawBitmap(glow, null, tmp, bp);
                bp.setAlpha(255);
                col = PaperKit.mix(col, 0xFFFFF4C8, 0.55f * lit);
            }
            p.setColor(0xFF8A6A4A);
            c.drawRect(lx - 0.5f * d, ly, lx + 0.5f * d, ly + 3 * d, p);
            p.setColor(col);
            tmp.set(lx - 5.5f * d, ly + 3 * d, lx + 5.5f * d, ly + 16 * d);
            c.drawRoundRect(tmp, 4.5f * d, 4.5f * d, p);
            p.setColor(PaperKit.alpha(PaperKit.shade(col, 0.75f), 0.6f));   // 종이 등 살(가로 줄)
            c.drawRect(lx - 5 * d, ly + 7.5f * d, lx + 5 * d, ly + 8.2f * d, p);
            c.drawRect(lx - 5 * d, ly + 11.5f * d, lx + 5 * d, ly + 12.2f * d, p);
            p.setColor(PaperKit.shade(col, 0.7f));
            c.drawRect(lx - 3 * d, ly + 2.5f * d, lx + 3 * d, ly + 3.8f * d, p);
            c.drawRect(lx - 3 * d, ly + 15.4f * d, lx + 3 * d, ly + 16.6f * d, p);
            c.restore();
            if (lit > 0.5f) {   // 물에 비친 등불
                float wob = (float) Math.sin(t * 2.1 + i) * 2 * d;
                p.setColor(PaperKit.alpha(0xFFFFD98A, 0.28f * lit));
                c.drawRect(lx - 4 * d + wob, h * 0.668f, lx + 4 * d + wob, h * 0.668f + 2 * d, p);
                c.drawRect(lx - 2.5f * d - wob, h * 0.676f, lx + 2.5f * d - wob, h * 0.676f + 1.6f * d, p);
            }
        }
    }

    /** 밤(노을엔 a를 낮춰): 등불 기둥 빛 */
    private void lanterns(Canvas c, float shift, float a) {
        glow();
        float lx = w * 0.40f + shift, ly = h * 0.635f;
        float fl = 1 + 0.04f * (float) Math.sin(t * 5.3) + 0.03f * (float) Math.sin(t * 8.1);
        bp.setAlpha((int) (255 * a));
        c.save();
        c.translate(lx, ly);
        c.scale(fl, fl);
        c.drawBitmap(glow, -glow.getWidth() / 2f, -glow.getHeight() / 2f, bp);
        c.restore();
        bp.setAlpha(255);
    }

    private void drawTag(Canvas c) {
        PaperKit.tape(c, p, path, d, tag.centerX(), tag.centerY(), tag.width(), tag.height(), -2, 0xE6FFF4DE);
        tp.setTextSize(13.5f * d);
        tp.setColor(0xFF5B4B3A);
        String s = g.combo > 1 ? "물결 ×" + g.combo : "물결표 " + Ferry.fmt(g.marks);
        c.drawText(s, tag.centerX(), tag.centerY() + 5 * d, tp);
    }

    private void note(Canvas c, float a) {
        tp.setTextSize(13 * d);
        float tw = Math.max(tp.measureText(noteTitle), tp.measureText(noteSub) * 0.85f) + 28 * d;
        float x = Math.max(tw / 2 + 8 * d, Math.min(w - tw / 2 - 8 * d, noteX)), y = Math.max(h * 0.2f + 30 * d, noteY);
        c.save();
        c.rotate(-1.5f, x, y);
        p.setColor(PaperKit.alpha(0x22061224, a));
        c.drawRect(x - tw / 2 + 2 * d, y - 26 * d + 3 * d, x + tw / 2 + 2 * d, y + 22 * d + 3 * d, p);
        p.setColor(PaperKit.alpha(0xFFFFFBF2, a));
        c.drawRect(x - tw / 2, y - 26 * d, x + tw / 2, y + 22 * d, p);
        PaperKit.tape(c, p, path, d, x, y - 26 * d, 40 * d, 12 * d, 3, PaperKit.alpha(0xFFF6B7C4, a * 0.8f));
        tp.setColor(PaperKit.alpha(0xFF5B4B3A, a));
        c.drawText(noteTitle, x, y - 4 * d, tp);
        tp.setTextSize(11 * d);
        tp.setColor(PaperKit.alpha(0xFF8A7A66, a));
        c.drawText(noteSub, x, y + 13 * d, tp);
        c.restore();
    }

    private void banner(Canvas c, String s, float a) {
        tp.setTextSize(13 * d);
        float tw = Math.min(w - 16 * d, tp.measureText(s) + 28 * d), y = h * 0.30f;
        p.setColor(PaperKit.alpha(0xFFFFFBF2, (int) (235 * a)));
        c.drawRoundRect(w / 2f - tw / 2, y - 20 * d, w / 2f + tw / 2, y + 14 * d, 10 * d, 10 * d, p);
        tp.setColor(PaperKit.alpha(0xFF5B4B3A, (int) (255 * a)));
        if (tp.measureText(s) > tw - 16 * d) tp.setTextSize(13 * d * (tw - 16 * d) / tp.measureText(s));
        c.drawText(s, w / 2f, y + 2 * d, tp);
    }

    // ───────────────────────────── 미리 그리는 배경(크기·시간대가 바뀔 때만)

    private Bitmap makeBack() {
        int bw = (int) (w * (1 + PAD));
        Bitmap b = Bitmap.createBitmap(bw, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        int ph = Math.max(0, phase);
        boolean night = ph == NIGHT;
        if (brush == null) brush = new PaperKit.Brush(d);
        brush.fiberAlpha(night ? 130 : 100);
        brush.reset();
        int top = PaperKit.dream(SKY_TOP[ph], 1), bot = PaperKit.dream(SKY_BOT[ph], 1);
        PaperKit.sky(c, p, bw, h, top, bot);
        // 빛: 해·달 쪽 크림 번짐 + 반대쪽 노을빛
        float sx = bw * (ph == DUSK ? 0.18f : 0.78f), sy = h * 0.31f;
        p.setShader(new RadialGradient(sx, sy, w * 0.7f, night ? 0x40C9D4FF : 0x80FFF4DC, 0x00FFF4DC, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, bw, h * 0.7f, p);
        p.setShader(new RadialGradient(bw - sx, h * 0.38f, w * 0.6f, night ? 0x309A86D8 : 0x50F7C6D6, 0x00F7C6D6, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, bw, h * 0.7f, p);
        p.setShader(null);
        if (night) {
            Random sr = new Random(3);
            for (int i = 0; i < 40; i++) {    // 압정 구멍 같은 별빛
                p.setColor(PaperKit.alpha(0xFFFFF4DC, 0.35f + sr.nextFloat() * 0.5f));
                c.drawCircle(sr.nextFloat() * bw, h * (0.18f + sr.nextFloat() * 0.22f), (0.8f + sr.nextFloat() * 1.3f) * d, p);
            }
        }
        // 해 / 달(오린 종이 동그라미)
        path.rewind();
        if (night) {
            path.addCircle(sx, sy, 22 * d, Path.Direction.CW);
            Path cut = new Path();
            cut.addCircle(sx + 9 * d, sy - 5 * d, 19 * d, Path.Direction.CW);
            path.op(cut, Path.Op.DIFFERENCE);
            brush.sheet(c, path, 0xFFFFF1C8, 2, sy - 22 * d, 44 * d);
        } else {
            path.addCircle(sx, sy, 24 * d, Path.Direction.CW);
            brush.sheet(c, path, PaperKit.dream(ph == DUSK ? 0xFFF9B48E : 0xFFFFE6A8, 1), 2, sy - 24 * d, 48 * d);
        }
        // 구름 두 장
        if (!night) for (int i = 0; i < 2; i++) {
            float cx = bw * (0.2f + 0.48f * i), cy = h * (0.355f - 0.03f * i);
            path.rewind();
            path.addCircle(cx, cy, 13 * d, Path.Direction.CW);
            Path q = new Path();
            q.addCircle(cx + 16 * d, cy - 6 * d, 17 * d, Path.Direction.CW);
            path.op(q, Path.Op.UNION);
            q.rewind();
            q.addCircle(cx + 33 * d, cy, 11 * d, Path.Direction.CW);
            path.op(q, Path.Op.UNION);
            q.rewind();
            q.addRoundRect(cx - 6 * d, cy, cx + 40 * d, cy + 11 * d, 6 * d, 6 * d, Path.Direction.CW);
            path.op(q, Path.Op.UNION);
            brush.sheet(c, path, PaperKit.dream(0xFFFFFBF2, 1), 2, cy - 26 * d, 40 * d);
        }
        // 먼 언덕(초점 흐림, 섬유 없이)
        int hill = PaperKit.dream(HILL[ph], 1);
        brush.fiber(false);
        Canvas fc = far.begin(bw, h, 0.16f);
        PaperKit.hill(path, 0, bw, h * 0.40f, h * 0.035f, 1.4f, 0.8f, h);
        brush.sheet(fc, path, PaperKit.mix(hill, bot, night ? 0.6f : 0.35f), 3, h * 0.37f, h * 0.1f);
        PaperKit.hill(path, 0, bw, h * 0.435f, h * 0.02f, 2.3f, 2.2f, h);
        brush.sheet(fc, path, PaperKit.mix(hill, bot, night ? 0.4f : 0.1f), 3, h * 0.41f, h * 0.06f);
        brush.fiber(true);
        far.finish();
        far.draw(c, 0, 0, 1);
        // 강 건너 둑(얇은 종이 띠)
        PaperKit.hill(path, 0, bw, h * 0.455f, h * 0.006f, 3f, 1.1f, h);
        brush.sheet(c, path, PaperKit.dream(BANK[ph], 1), 3, h * 0.445f, h * 0.03f);
        // 강물(위 밝고 아래 진하게)
        int water = PaperKit.dream(WATER[ph], 1);
        path.rewind();
        path.addRect(0, h * RIVER_TOP + 4 * d, bw, h, Path.Direction.CW);
        brush.sheet(c, path, water, 2, h * RIVER_TOP, h * (RIVER_BOT - RIVER_TOP));
        // 먼 강에 옅은 안개 띠
        p.setShader(new LinearGradient(0, h * RIVER_TOP, 0, h * (RIVER_TOP + 0.06f), PaperKit.alpha(bot, 0.55f), PaperKit.alpha(bot, 0), Shader.TileMode.CLAMP));
        c.drawRect(0, h * RIVER_TOP, bw, h * (RIVER_TOP + 0.06f), p);
        p.setShader(null);
        if (g.bridge) stoneBridge(c, bw * 0.58f, bw * 0.76f, h * 0.452f, night);
        // 이쪽 둑(나루 땅): 왼쪽이 조금 높은 물결 언덕
        int bank = PaperKit.dream(BANK[ph], 1);
        path.rewind();
        path.moveTo(0, h);
        int nseg = 40;
        for (int i = 0; i <= nseg; i++) {
            float k = (float) i / nseg, x = bw * k;
            float y = h * (0.705f + 0.02f * k) - h * 0.006f * (float) Math.sin(k * 11 + 0.6f);
            path.lineTo(x, y);
        }
        path.lineTo(bw, h);
        path.close();
        brush.sheet(c, path, bank, 5, h * 0.70f, h * 0.2f);
        // 나루 널판(물로 나간 나무 다리)
        float o = w * PAD / 2;   // 배경 비트맵은 화면보다 PAD만큼 넓다: 화면 x = 비트맵 x - o (+ 넘김)
        float px0 = w * 0.03f + o, px1 = w * 0.42f + o, py = h * 0.69f;
        int wood = PaperKit.dream(night ? 0xFF8C7A86 : 0xFFD9B48C, 1);
        for (int i = 0; i < 4; i++) {
            float x = px0 + (px1 - px0) * (i + 0.5f) / 4;
            path.rewind();
            path.addRect(x - 3 * d, py, x + 3 * d, py + h * 0.035f, Path.Direction.CW);
            brush.sheet(c, path, PaperKit.shade(wood, 0.8f), 2, py, h * 0.03f);
        }
        path.rewind();
        path.addRect(px0, py - 6 * d, px1, py + 4 * d, Path.Direction.CW);
        brush.sheet(c, path, wood, 3, py - 6 * d, 10 * d);
        // 접기 판(나무 판 + 칸 테두리)
        float bx0 = w * BOARD[0] + o, bx1 = w * BOARD[2] + o, by0 = h * BOARD[1], by1 = h * BOARD[3];
        path.rewind();
        path.addRoundRect(bx0, by0, bx1, by1, 6 * d, 6 * d, Path.Direction.CW);
        brush.sheet(c, path, PaperKit.dream(night ? 0xFFB5A4B4 : 0xFFF2DDBE, 1), 4, by0, by1 - by0);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.2f * d);
        p.setColor(PaperKit.alpha(PaperKit.shade(wood, 0.6f), 0.35f));
        float cw = (bx1 - bx0 - 8 * d) / 3, chh = (by1 - by0 - 8 * d) / 2;
        for (int i = 0; i < 6; i++) {
            float x = bx0 + 4 * d + cw * (i % 3), y = by0 + 4 * d + chh * (i / 3);
            if (i >= g.slots()) {   // 아직 없는 칸은 점선 느낌으로 옅게
                p.setColor(PaperKit.alpha(PaperKit.shade(wood, 0.6f), 0.15f));
            }
            c.drawRoundRect(x + 2 * d, y + 2 * d, x + cw - 2 * d, y + chh - 2 * d, 4 * d, 4 * d, p);
        }
        p.setStyle(Paint.Style.FILL);
        // 등불 기둥
        float lx = w * 0.40f + w * PAD / 2, ly = h * 0.635f;
        path.rewind();
        path.addRect(lx - 2.5f * d, ly, lx + 2.5f * d, h * 0.74f, Path.Direction.CW);
        brush.sheet(c, path, PaperKit.shade(wood, 0.75f), 2, ly, h * 0.1f);
        path.rewind();
        path.addRoundRect(lx - 9 * d, ly - 14 * d, lx + 9 * d, ly + 8 * d, 7 * d, 7 * d, Path.Direction.CW);
        brush.sheet(c, path, night ? 0xFFFFE2A0 : PaperKit.dream(0xFFFBEEDC, 1), 2, ly - 14 * d, 22 * d);
        p.setColor(night ? 0xFFFFF4C8 : 0x40D98A5A);
        c.drawCircle(lx, ly - 3 * d, 4 * d, p);
        // 등불 줄 왼쪽 기둥(깃발대를 사면 높은 깃대)
        float px2 = w * STR_X0 + w * PAD / 2, ptop = g.flagpole ? h * 0.572f : h * STR_Y - 3 * d;
        path.rewind();
        path.addRect(px2 - 2 * d, ptop, px2 + 2 * d, py - 4 * d, Path.Direction.CW);
        brush.sheet(c, path, PaperKit.shade(wood, g.flagpole ? 0.95f : 0.75f), 2, ptop, py - ptop);
        if (g.flagpole) { p.setColor(PaperKit.dream(0xFFFBE6A0, 1)); c.drawCircle(px2, ptop - 1.5f * d, 2.6f * d, p); }
        // 색종이 상자(사면 널판 위에, 단계마다 색종이가 한 장씩 더 삐져나옴)
        if (g.boxLv > 0) colorBox(c, w * 0.29f + w * PAD / 2, py - 6 * d, night);
        // 나루지기 종이학(톡 → 나루 키우기)
        craneArt(c, w * 0.545f + w * PAD / 2, h * 0.80f, night);
        // 등대(있으면 강 건너 오른쪽)
        if (g.lighthouse) {
            float tx = bw * 0.93f, ty = h * 0.455f;
            path.rewind();
            path.moveTo(tx - 6 * d, ty);
            path.lineTo(tx - 4 * d, ty - 36 * d);
            path.lineTo(tx + 4 * d, ty - 36 * d);
            path.lineTo(tx + 6 * d, ty);
            path.close();
            brush.sheet(c, path, PaperKit.dream(0xFFFBF7EE, 1), 2, ty - 36 * d, 36 * d);
            p.setColor(night ? 0xFFFFF1C8 : PaperKit.dream(0xFFF08A7A, 1));
            c.drawRect(tx - 4 * d, ty - 42 * d, tx + 4 * d, ty - 36 * d, p);
        }
        // 오른쪽 아래 풀숲(오린 종이)
        PaperKit.hill(path, w * 0.62f, bw, h * 0.84f, h * 0.012f, 2.2f, 0.4f, h);
        brush.sheet(c, path, PaperKit.shade(bank, 0.93f), 4, h * 0.83f, h * 0.1f);
        brush.grainOver(c, 0, 0, bw, h, false);
        makeFront(night);
        return b;
    }

    /** 강 건너 돌다리(아치 하나, 멀어서 작게) */
    private void stoneBridge(Canvas c, float x0, float x1, float base, boolean night) {
        int stone = PaperKit.dream(night ? 0xFF8E8AAE : 0xFFD8D2C8, 1);
        float top = base - h * 0.022f, mid = (x0 + x1) / 2, r = (x1 - x0) * 0.27f;
        path.rewind();
        path.moveTo(x0 - 8 * d, base);
        path.lineTo(x0, top + 3 * d);
        path.quadTo(mid, top - 3 * d, x1, top + 3 * d);
        path.lineTo(x1 + 8 * d, base);
        path.lineTo(mid + r, base);
        path.cubicTo(mid + r, base - r * 0.75f, mid - r, base - r * 0.75f, mid - r, base);
        path.close();
        brush.sheet(c, path, stone, 3, top, base - top);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(0.9f * d);
        p.setColor(PaperKit.alpha(PaperKit.shade(stone, 0.7f), 0.5f));
        for (int i = 1; i < 6; i++) {   // 돌 이음 금
            float x = x0 + (x1 - x0) * i / 6f;
            if (Math.abs(x - mid) < r) continue;
            c.drawLine(x, top + 4 * d, x, base - 2 * d, p);
        }
        c.drawLine(x0 + 2 * d, top + 6 * d, x1 - 2 * d, top + 6 * d, p);
        p.setStyle(Paint.Style.FILL);
        // 아치 아래 물그림자
        p.setColor(PaperKit.alpha(PaperKit.shade(stone, 0.5f), 0.25f));
        tmp.set(mid - r, base, mid + r, base + 4 * d);
        c.drawOval(tmp, p);
    }

    /** 색종이 상자: boxLv(1~3)만큼 색종이가 삐져나온 작은 상자 */
    private void colorBox(Canvas c, float x, float y, boolean night) {
        int[] cols = {0xFFF6B7C4, 0xFFB5E0CB, 0xFFFBE6A0, 0xFFB9C8F2};
        int n = Math.min(3, g.boxLv) + 1;
        for (int i = 0; i < n; i++) {
            float a = -14 + i * 9;
            c.save();
            c.rotate(a, x, y - 10 * d);
            path.rewind();
            path.addRect(x - 6 * d, y - 22 * d, x + 6 * d, y - 8 * d, Path.Direction.CW);
            brush.sheet(c, path, PaperKit.dream(night ? PaperKit.mix(cols[i], 0xFF5A5C98, 0.35f) : cols[i], 1), 2, y - 22 * d, 14 * d);
            c.restore();
        }
        path.rewind();
        path.addRect(x - 12 * d, y - 12 * d, x + 12 * d, y, Path.Direction.CW);
        brush.sheet(c, path, PaperKit.dream(night ? 0xFFA88E9C : 0xFFE8B98C, 1), 3, y - 12 * d, 12 * d);
        p.setColor(0x30FFFFFF);
        c.drawRect(x - 12 * d, y - 12 * d, x + 12 * d, y - 9.5f * d, p);
    }

    /** 나루지기 종이학(접힌 면 셋) */
    private void craneArt(Canvas c, float x, float y, boolean night) {
        int paper = night ? 0xFFD9D2EC : PaperKit.dream(0xFFFFFBF2, 1);
        float u = d * 1.15f;
        path.rewind();   // 몸통
        path.moveTo(x - 16 * u, y);
        path.lineTo(x + 2 * u, y - 10 * u);
        path.lineTo(x + 16 * u, y);
        path.close();
        brush.sheet(c, path, PaperKit.shade(paper, 0.95f), 3, y - 10 * u, 10 * u);
        path.rewind();   // 날개(위로)
        path.moveTo(x - 4 * u, y - 6 * u);
        path.lineTo(x + 6 * u, y - 34 * u);
        path.lineTo(x + 8 * u, y - 7 * u);
        path.close();
        brush.sheet(c, path, paper, 2, y - 34 * u, 28 * u);
        path.rewind();   // 목·머리
        path.moveTo(x - 12 * u, y - 2 * u);
        path.lineTo(x - 20 * u, y - 24 * u);
        path.lineTo(x - 25 * u, y - 21 * u);
        path.lineTo(x - 19 * u, y - 20 * u);
        path.lineTo(x - 8 * u, y - 3 * u);
        path.close();
        brush.sheet(c, path, PaperKit.shade(paper, 0.9f), 2, y - 24 * u, 22 * u);
        path.rewind();   // 꼬리
        path.moveTo(x + 10 * u, y - 2 * u);
        path.lineTo(x + 24 * u, y - 18 * u);
        path.lineTo(x + 14 * u, y - 1 * u);
        path.close();
        brush.sheet(c, path, PaperKit.shade(paper, 0.88f), 2, y - 18 * u, 17 * u);
        // 반쪽 나비매듭(접힌 땅과 같은 솜씨, 떡밥)
        p.setColor(PaperKit.dream(0xFFF08A7A, 1));
        path.rewind();
        path.moveTo(x - 10 * u, y - 4 * u);
        path.lineTo(x - 15 * u, y - 8 * u);
        path.lineTo(x - 15 * u, y - 1 * u);
        path.close();
        c.drawPath(path, p);
        c.drawCircle(x - 10 * u, y - 4 * u, 1.4f * u, p);
    }

    /** 물결 띠(강 위 흰 종이 물결 줄들). 가로 두 배로 그려 흘려 보낸다 */
    private Bitmap makeWaves() {
        int ph = Math.max(0, phase);
        int bw = (int) (w * (1 + PAD)), bh = (int) (h * (RIVER_BOT - RIVER_TOP + 0.03f));
        int tile = bw;
        Bitmap b = Bitmap.createBitmap(tile * 2, bh, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        int water = PaperKit.dream(WATER[ph], 1), light = PaperKit.mix(water, 0xFFFFFFFF, ph == NIGHT ? 0.25f : 0.5f);
        Random r = new Random(5);
        for (int row = 0; row < 7; row++) {
            float y = bh * (0.08f + row * 0.13f), k = 0.6f + row * 0.08f;
            p.setStyle(Paint.Style.FILL);
            for (int i = 0; i < 6 + row; i++) {
                float x = r.nextFloat() * tile, len = (24 + r.nextFloat() * 50) * d * k;
                path.rewind();
                path.moveTo(x, y);
                path.quadTo(x + len / 2, y - 3.5f * d * k, x + len, y);
                path.quadTo(x + len / 2, y - 1 * d * k, x, y);
                for (int rep = 0; rep < 2; rep++) {
                    c.save();
                    c.translate(rep * tile, 0);
                    p.setColor(PaperKit.alpha(PaperKit.shade(water, 0.85f), 0.35f));
                    c.save();
                    c.translate(0, 1.5f * d);
                    c.drawPath(path, p);
                    c.restore();
                    p.setColor(PaperKit.alpha(light, 0.75f));
                    c.drawPath(path, p);
                    if (x + len > tile) { c.translate(-tile, 0); c.drawPath(path, p); }
                    c.restore();
                }
            }
        }
        return b;
    }

    /** 맨 앞 흐린 갈대(초점 흐림 k=0.08) */
    private void makeFront(boolean night) {
        int bw = (int) (w * (1 + PAD * 2));
        Canvas c = front.begin(bw, h, 0.08f);
        int reed = PaperKit.dream(night ? 0xFF3E4A78 : 0xFF9CC48A, 1);
        Random r = new Random(11);
        for (int side = 0; side < 2; side++) {
            float base = side == 0 ? w * PAD * 0.5f : bw * 0.84f;
            for (int i = 0; i < 9; i++) {
                float x = base + r.nextFloat() * bw * 0.14f, top = h * (0.74f + r.nextFloat() * 0.1f), lean = (r.nextFloat() - 0.5f) * 40 * d;
                path.rewind();
                path.moveTo(x - 5 * d, h);
                path.quadTo(x + lean * 0.3f, (top + h) / 2, x + lean, top);
                path.quadTo(x + lean * 0.3f + 6 * d, (top + h) / 2, x + 5 * d, h);
                path.close();
                p.setColor(PaperKit.alpha(PaperKit.shade(reed, 0.85f + r.nextFloat() * 0.3f), 0.85f));
                c.drawPath(path, p);
                if (i % 3 == 0) {   // 갈대 이삭
                    p.setColor(PaperKit.alpha(PaperKit.dream(night ? 0xFF6A6890 : 0xFFE3C9A0, 1), 0.85f));
                    tmp.set(x + lean - 4 * d, top - 22 * d, x + lean + 4 * d, top + 2 * d);
                    c.drawOval(tmp, p);
                }
            }
        }
        front.finish();
    }
}
