package com.jh.tmpl;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

import com.jh.paperkit.PaperKit;

/**
 * 배경화면 한 장면을 혼자 다 한다(연결 규칙 2번). 엔진(TmplWall, 모음 앱에선 TmplBridge)은 프레임·보임·터치만.
 * 약속: size·xOff·step·draw·lively·tap(TAP_NONE/ACT/MENU)·locked·probe·showRecap.
 * 엔진이 소리를 낼 수 있게 lastCombo·lastPan(톡), releaseNow(이번 프레임 해방)를 남긴다.
 *
 * 틀 그림: 종이 하늘 + 오린 종이 언덕 세 겹(뒤로 갈수록 덜 움직이는 패럴랙스) + 종이결, 아래 꼬리표(톡 → 게임 화면).
 * 빈 곳 톡 → 종이 물결이 번지고 콤보가 오른다. 홈 화면 아이콘 자리(위·아래 줄)는 비워 두고 가운데 띠에 놀이를 둔다.
 */
public final class TmplScene {
    public static final int TAP_NONE = 0, TAP_ACT = 1, TAP_MENU = 2;
    static final float PAD = 0.12f;

    public final Tmpl g;
    final float d;
    public int w, h;
    public float xOff = 0.5f;
    public boolean locked;
    public String probe;
    public int lastCombo;
    public float lastPan = 0.5f;
    /** 이번 step에서 해방이 일어났는지(엔진이 읽고 소리 낸 뒤 다음 step에서 지워짐) */
    public boolean releaseNow;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF tag = new RectF();
    private Bitmap back;
    // 공용 종이 아트(paperkit/ README): 붓·초점 흐림·빛 알갱이. 새 벽지도 이 기준을 지킨다(WALLPAPER_SPEC 6번)
    private PaperKit.Brush brush;
    private final PaperKit.Focus far = new PaperKit.Focus();
    private final PaperKit.Bokeh bokeh = new PaperKit.Bokeh(10, 7, 0, 0, 0);
    private double t, recapLeft;
    private String recap;
    /** 톡 물결: x, y, 나이 */
    private final float[][] rip = new float[8][3];
    private int ripN;

    public TmplScene(Tmpl g, float density) {
        this.g = g;
        this.d = density;
        tp.setTypeface(Font.loaded());
        tp.setTextAlign(Paint.Align.CENTER);
        for (float[] r : rip) r[2] = 99;
    }

    public void size(int w, int h) {
        if (w == this.w && h == this.h) return;
        this.w = w;
        this.h = h;
        back = null;
        float tw = 150 * d, th = 34 * d;
        tag.set(w / 2f - tw / 2, h * 0.80f - th / 2, w / 2f + tw / 2, h * 0.80f + th / 2);
    }

    public RectF tagRect() { return tag; }

    public void showRecap(String s) {
        if (s == null) return;
        recap = s;
        recapLeft = 6;
    }

    public void step(double dt) {
        t += dt;
        releaseNow = false;
        g.step(dt);
        if (recapLeft > 0) recapLeft -= dt;
        for (int i = 0; i < rip.length; i++) rip[i][2] += dt;
    }

    /** 쉬어도 되면 false(엔진이 5fps로 쉰다). 물결·요약이 움직일 때만 true */
    public boolean lively() {
        if (recapLeft > 0 || g.combo > 0) return true;
        for (float[] r : rip) if (r[2] < 1.2f) return true;
        return false;
    }

    public int tap(float x, float y) {
        if (tag.contains(x, y)) return TAP_MENU;
        if (locked) return TAP_NONE;
        // 아이콘 줄(위 18%·아래 12%)은 놀이 자리가 아님
        if (y < h * 0.18f || y > h * 0.88f) return TAP_NONE;
        lastCombo = g.tap();
        lastPan = w > 0 ? x / w : 0.5f;
        if (Tmpl.isRelease(lastCombo)) releaseNow = true;
        float[] r = rip[ripN];
        ripN = (ripN + 1) % rip.length;
        r[0] = x;
        r[1] = y;
        r[2] = 0;
        return TAP_ACT;
    }

    public void draw(Canvas c) {
        if (w == 0) return;
        if (back == null) back = makeBack();
        float shift = -(xOff - 0.5f) * w * PAD;
        c.drawBitmap(back, shift - w * PAD / 2, 0, null);
        drawRipples(c);
        bokeh.draw(c, w, h, t, d, shift * 0.5f, 0.55f, 0.85f);
        drawTag(c);
        if (recapLeft > 0 && recap != null) banner(c, recap, (float) Math.min(1, recapLeft));
        if (probe != null) {
            tp.setTextSize(11 * d);
            tp.setColor(0xAA14304A);
            c.drawText(probe, w / 2f, h * 0.95f, tp);
        }
    }

    // ── 미리 그려 두는 배경(크기가 바뀔 때만). 무거운 종이 그리기(brush.sheet·Focus)는 여기서만
    private Bitmap makeBack() {
        int bw = (int) (w * (1 + PAD));
        Bitmap b = Bitmap.createBitmap(bw, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        if (brush == null) { brush = new PaperKit.Brush(d); brush.fiberAlpha(100); }
        brush.reset();
        int top = PaperKit.dream(0xFFF7ECD3, 1), bot = PaperKit.dream(0xFFF3D9C4, 1);
        PaperKit.sky(c, p, bw, h, top, bot);
        int[] cols = {0xFFE8D9F0, 0xFFCFE8D8, 0xFFF6C9B8};
        for (int k = 0; k < cols.length; k++) {
            float base = h * (0.55f + 0.12f * k);
            PaperKit.hill(path, 0, bw, base, h * 0.03f, 1.3f + k * 0.4f, k * 1.9f, h);
            int col = PaperKit.dream(cols[k], 1);
            if (k == 0) {            // 먼 층은 초점 흐림(작게 그려 늘림), 섬유 없이
                brush.fiber(false);
                brush.sheet(far.begin(bw, h, 0.16f), path, PaperKit.mix(col, bot, 0.25f), 3, base - h * 0.03f, h * 0.2f);
                brush.fiber(true);
                far.draw(c, 0, 0, 1);
            } else {
                brush.sheet(c, path, col, 3 + 2 * k, base - h * 0.03f, h * 0.2f);
            }
        }
        brush.grainOver(c, 0, 0, bw, h, false);
        return b;
    }

    private void drawRipples(Canvas c) {
        p.setStyle(Paint.Style.STROKE);
        for (float[] r : rip) {
            if (r[2] > 1.2f) continue;
            float k = r[2] / 1.2f;
            p.setStrokeWidth((3 - 2 * k) * d);
            p.setColor(PaperKit.alpha(0xFFFFFFFF, (int) (200 * (1 - k))));
            c.drawCircle(r[0], r[1], (10 + 60 * k) * d, p);
        }
        p.setStyle(Paint.Style.FILL);
    }

    private void drawTag(Canvas c) {
        PaperKit.tape(c, p, path, d, tag.centerX(), tag.centerY(), tag.width(), tag.height(), -2, 0xE6FFF4DE);
        tp.setTextSize(14 * d);
        tp.setColor(0xFF5B4B3A);
        String s = "@TITLE@ · " + Tmpl.fmt(g.points) + (g.combo > 1 ? "  ×" + g.combo : "");
        c.drawText(s, tag.centerX(), tag.centerY() + 5 * d, tp);
    }

    private void banner(Canvas c, String s, float a) {
        tp.setTextSize(14 * d);
        float tw = tp.measureText(s) + 28 * d, y = h * 0.30f;
        p.setColor(PaperKit.alpha(0xFFFFFBF2, (int) (235 * a)));
        c.drawRoundRect(w / 2f - tw / 2, y - 20 * d, w / 2f + tw / 2, y + 14 * d, 10 * d, 10 * d, p);
        tp.setColor(PaperKit.alpha(0xFF5B4B3A, (int) (255 * a)));
        c.drawText(s, w / 2f, y + 2 * d, tp);
    }
}
