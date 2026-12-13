package com.jh.sea;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.StateListDrawable;
import android.view.View;

import com.jh.paperkit.PaperKit;

import java.util.Random;

/**
 * 모음 앱 공통부 reef/src/com/jh/reef/PaperUi 의 사본(단독 앱에서도 같은 모양이 나게, 게임 화면이 공통부에 기대지 않게).
 * 공통부 모양이 바뀌어 맞추고 싶으면 이 파일만 다시 베낀다.
 *
 * 앱 화면용 종이 부품(코드로만 그림, R 안 씀): 종이결 바탕, 그림자 진 종이 카드(마스킹테이프·말린 모서리),
 * 두께 있는 종이 단추(누르면 꾹 눌림), 테이프 꼬리표, 종이 스위치, 머리 그림.
 * 스타일은 배경화면과 같은 키리가미: 오린 종이 층 + 층마다 번지는 그림자, 종이결, 빛은 왼쪽 위.
 */
public final class SeaUi {
    private SeaUi() { }

    public static final int CREAM = 0xFFFFF4DE, CARD = 0xFFFFFBF2, INK = 0xFF14304A, SUB = 0xFF6B7F8E,
            PINK = 0xFFF6A6B8, MINT = 0xFF9FE3CF, LAV = 0xFFB9A7E8, BUTTER = 0xFFFFE08A, TAPE = 0xFFF3D9A4;

    /** 밝기 0~1 */
    public static float lum(int c) { return (((c >> 16) & 255) * 0.3f + ((c >> 8) & 255) * 0.59f + (c & 255) * 0.11f) / 255f; }

    private static Bitmap grainBmp;
    private static float grainD;

    /**
     * 종이결 타일(투명 바탕, 이음매 없음): 공용 PaperKit의 v10 종이 섬유(엠보스)와 물감 번짐을 바닥에 깔고,
     * 그 위에 얼룩·섬유 줄·티끌. 모든 바탕·카드·단추·지도가 이 한 장을 쓰니 여기만 고치면 공통 UI 전체가 바뀐다.
     */
    public static synchronized Bitmap grain(float d) {
        if (grainBmp != null && grainD == d) return grainBmp;
        // 종이 바다와 같은 섬유 크기(192칸 타일을 1.6dp로 늘린 것)가 되게 타일을 크게
        int s = Math.max(192, Math.round(192 * 1.6f * d));
        Bitmap b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Random g = new Random(99);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint tile = new Paint();
        tile.setAlpha(150);
        c.drawBitmap(PaperKit.dye(s), 0, 0, tile);
        tile.setAlpha(255);
        c.drawBitmap(PaperKit.fiberAlpha(s, 0.75f), 0, 0, tile);
        float u = Math.max(128, Math.round(140 * d)) / 240f;   // 얼룩·섬유 줄 크기는 예전 그대로
        int many = Math.max(1, Math.round((s / (140f * d)) * (s / (140f * d))));
        for (int i = 0; i < 22 * many; i++) {
            float x = g.nextFloat() * s, y = g.nextFloat() * s, r = (18 + g.nextFloat() * 46) * u;
            int col = g.nextInt(3) == 0 ? 0x08FFFFFF : 0x0A3A2410;
            for (int ox = -1; ox <= 1; ox++) for (int oy = -1; oy <= 1; oy++) {
                p.setShader(new RadialGradient(x + ox * s, y + oy * s, r, col, col & 0x00FFFFFF, Shader.TileMode.CLAMP));
                c.drawCircle(x + ox * s, y + oy * s, r, p);
            }
        }
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        Path fp = new Path();
        for (int i = 0; i < 130 * many; i++) {
            float x = g.nextFloat() * s, y = g.nextFloat() * s, a = g.nextFloat() * 6.28f, l = (4 + g.nextFloat() * 14) * u;
            float bend = (g.nextFloat() - 0.5f) * l * 0.6f;
            p.setColor(g.nextInt(3) == 0 ? 0x16FFFFFF : 0x113A2410);
            p.setStrokeWidth(Math.max(0.6f, (0.4f + g.nextFloat() * 0.5f) * u));
            float dx = (float) Math.cos(a) * l, dy = (float) Math.sin(a) * l;
            for (int ox = -1; ox <= 1; ox++) for (int oy = -1; oy <= 1; oy++) {
                float sx = x + ox * s, sy = y + oy * s;
                fp.rewind();
                fp.moveTo(sx, sy);
                fp.quadTo(sx + dx / 2 - dy / l * bend, sy + dy / 2 + dx / l * bend, sx + dx, sy + dy);
                c.drawPath(fp, p);
            }
        }
        p.setStyle(Paint.Style.FILL);
        for (int i = 0; i < 60 * many; i++) {
            p.setColor(g.nextInt(4) == 0 ? 0x245A4630 : 0x12FFFFFF);
            c.drawCircle(g.nextFloat() * s, g.nextFloat() * s, (0.4f + g.nextFloat() * 0.9f) * u, p);
        }
        grainBmp = b;
        grainD = d;
        return b;
    }

    /**
     * 공용 종이 마감(종이 바다 v10 느낌): 다 그린 화면 r 위에 종이 섬유(OVERLAY)를 한 번 덮고,
     * 왼쪽 위에서 번지는 은은한 빛과 아래쪽 옅은 라벤더 그늘을 얹는다. 지도처럼 가끔 다시 그리는 화면에만(매 프레임 X)
     */
    public static void finish(Canvas c, PaperKit.Brush kit, RectF r) {
        kit.fiberOver(c, r.left, r.top, r.right, r.bottom);
        Paint gp = new Paint(Paint.ANTI_ALIAS_FLAG);
        gp.setShader(new RadialGradient(r.left + r.width() * 0.25f, r.top, r.height() * 0.7f, 0x30FFF6EA, 0x00FFF6EA, Shader.TileMode.CLAMP));
        c.drawRect(r, gp);
        gp.setShader(new LinearGradient(0, r.bottom - r.height() * 0.35f, 0, r.bottom, 0x00C9B8F0, 0x1EC9B8F0, Shader.TileMode.CLAMP));
        c.drawRect(r, gp);
    }

    public static Shader grainShader(float d) { return new BitmapShader(grain(d), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT); }

    /** 반투명 마스킹테이프(양 끝 지그재그). 가운데 (cx,cy), 각도 deg */
    public static void tape(Canvas c, Paint p, Path path, float d, float cx, float cy, float tw, float th, float deg, int col) {
        c.save();
        c.rotate(deg, cx, cy);
        path.rewind();
        float l = cx - tw / 2, r = cx + tw / 2, t0 = cy - th / 2, b0 = cy + th / 2;
        path.moveTo(l, t0);
        path.lineTo(r, t0);
        int z = 4;
        for (int i = 1; i <= z; i++) path.lineTo(r + (i % 2 == 0 ? 0 : -2.2f * d), t0 + th * i / z);
        path.lineTo(l, b0);
        for (int i = z - 1; i >= 0; i--) path.lineTo(l + (i % 2 == 0 ? 0 : 2.2f * d), t0 + th * i / z);
        path.close();
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(col);
        c.drawPath(path, p);
        p.setColor(0x26FFFFFF);
        c.drawRect(l + 3 * d, t0 + th * 0.15f, r - 3 * d, t0 + th * 0.34f, p);
        c.restore();
    }

    // ───────── 바탕

    /** 화면 바탕: 바탕색 + 아주 옅은 벽지 무늬(0 줄무늬 1 물결 2 별 점) + 종이결 */
    public static Drawable background(float d, int base, int kind) { return new Bg(d, base, kind); }

    private static final class Bg extends Drawable {
        final float d;
        final int base, kind;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path path = new Path();
        Shader gs;

        Bg(float d, int base, int kind) { this.d = d; this.base = base; this.kind = kind; }

        @Override public void draw(Canvas c) {
            Rect b = getBounds();
            c.drawColor(base);
            boolean dark = lum(base) < 0.4f;
            int ink = dark ? 0x10FFFFFF : 0x0E5A4630;
            p.setShader(null);
            p.setStyle(Paint.Style.FILL);
            p.setColor(ink);
            if (kind == 0) {
                for (float x = 10 * d; x < b.right; x += 34 * d) c.drawRect(x, b.top, x + 12 * d, b.bottom, p);
            } else if (kind == 1) {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(1.6f * d);
                for (float y = 20 * d; y < b.bottom; y += 26 * d) {
                    path.rewind();
                    for (float x = 0; x <= b.right + 12 * d; x += 6 * d) {
                        float yy = y + (float) Math.sin(x / (14 * d)) * 3.2f * d;
                        if (x == 0) path.moveTo(x, yy); else path.lineTo(x, yy);
                    }
                    c.drawPath(path, p);
                }
            } else {
                Random g = new Random(4);
                for (int i = 0; i < b.width() * b.height() / (1400 * d * d); i++) {
                    float x = g.nextFloat() * b.width(), y = g.nextFloat() * b.height();
                    c.drawCircle(x, y, (0.8f + g.nextFloat() * 1.4f) * d, p);
                }
            }
            if (gs == null) gs = grainShader(d);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFF000000);
            p.setShader(gs);
            c.drawRect(b, p);
            p.setShader(null);
        }

        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(ColorFilter cf) { }
        @Override public int getOpacity() { return PixelFormat.OPAQUE; }
    }

    // ───────── 카드

    /** 카드 둘레 그림자·테이프 자리만큼 안쪽 여백(dp) */
    public static final float CARD_PAD_L = 4, CARD_PAD_T = 6, CARD_PAD_R = 6, CARD_PAD_B = 9;

    /**
     * 종이 카드: 번지는 그림자 2겹 + 종이 + 종이결 + 위 가장자리 밝은 선.
     * tape: 0이면 없음, 아니면 위쪽 가운데 그 색 테이프. curl: 오른쪽 아래 모서리가 살짝 말림. stitch: 안쪽 점선(고른 카드 표시)
     */
    public static Drawable card(float d, int fill, int tape, boolean curl, int stitch) { return new Card(d, fill, tape, curl, stitch, 12); }

    /** 목록 한 줄용 작은 종이(안쪽 여백 좁게, 테이프 없음) */
    public static Drawable row(float d, int fill) { return new Card(d, fill, 0, false, 0, 6); }

    private static final class Card extends Drawable {
        final float d;
        final int fill, tapeCol, stitch;
        final boolean curl;
        final float inner;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path path = new Path();
        final RectF r = new RectF();
        Shader gs;

        Card(float d, int fill, int tape, boolean curl, int stitch, float inner) { this.d = d; this.fill = fill; this.tapeCol = tape; this.curl = curl; this.stitch = stitch; this.inner = inner; }

        @Override public void draw(Canvas c) {
            Rect b = getBounds();
            r.set(b.left + 2 * d, b.top + 4 * d, b.right - 4 * d, b.bottom - 6 * d);
            float rad = 5 * d, cs = curl ? 18 * d : 0;
            boolean dark = lum(fill) < 0.4f;
            // 그림자: 넓고 옅게 + 좁고 진하게
            p.setShader(null);
            p.setStyle(Paint.Style.FILL);
            p.setColor(dark ? 0x30000000 : 0x14201008);
            shape(r.left + 2.5f * d, r.top + 5 * d, r.right + 2.5f * d, r.bottom + 5 * d, rad, cs);
            c.drawPath(path, p);
            p.setColor(dark ? 0x40000000 : 0x1E201008);
            shape(r.left + 0.8f * d, r.top + 1.8f * d, r.right + 0.8f * d, r.bottom + 1.8f * d, rad, cs);
            c.drawPath(path, p);
            // 종이
            shape(r.left, r.top, r.right, r.bottom, rad, cs);
            p.setColor(0xFF000000);
            p.setShader(new LinearGradient(0, r.top, 0, r.bottom, Poly.shade(fill, 1.025f), Poly.shade(fill, 0.975f), Shader.TileMode.CLAMP));
            c.drawPath(path, p);
            if (gs == null) gs = grainShader(d);
            p.setShader(gs);
            c.drawPath(path, p);
            p.setShader(null);
            // 위 가장자리 밝은 선(빛은 위에서)
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1, d));
            p.setColor(dark ? 0x22FFFFFF : 0x99FFFFFF);
            c.drawLine(r.left + rad, r.top + 0.8f * d, r.right - rad, r.top + 0.8f * d, p);
            if (stitch != 0) {
                p.setColor(stitch);
                p.setStrokeWidth(1.4f * d);
                p.setPathEffect(new DashPathEffect(new float[]{5 * d, 4 * d}, 0));
                float in = 5 * d;
                c.drawRoundRect(r.left + in, r.top + in, r.right - in, r.bottom - in, rad * 0.6f, rad * 0.6f, p);
                p.setPathEffect(null);
            }
            p.setStyle(Paint.Style.FILL);
            if (curl) {
                // 말린 모서리: 뒷면(원통 밝기) + 그 밑 그늘
                float x1 = r.right, y1 = r.bottom;
                p.setColor(dark ? 0x40000000 : 0x26201008);
                Poly.tri(c, p, x1 - cs, y1, x1, y1 - cs, x1 - cs * 0.55f + 2 * d, y1 - cs * 0.55f + 3 * d, p.getColor());
                path.rewind();
                path.moveTo(x1 - cs, y1);
                path.lineTo(x1, y1 - cs);
                path.quadTo(x1 - cs * 0.62f, y1 - cs * 0.62f, x1 - cs * 0.9f, y1 - cs * 0.9f);
                path.close();
                p.setColor(0xFF000000);
                p.setShader(new LinearGradient(x1 - cs / 2, y1 - cs / 2, x1 - cs, y1 - cs, new int[]{Poly.shade(fill, 0.86f), Poly.shade(fill, 1.04f), Poly.shade(fill, 0.95f)}, null, Shader.TileMode.CLAMP));
                c.drawPath(path, p);
                p.setShader(null);
            }
            if (tapeCol != 0) tape(c, p, path, d, (r.left + r.right) / 2 + (b.width() % 7 - 3) * d, r.top + 1 * d, 58 * d, 15 * d, (b.height() % 5 - 2) * 1.5f, tapeCol);
        }

        private void shape(float l, float t, float rr, float bb, float rad, float cs) {
            path.rewind();
            if (cs <= 0) { path.addRoundRect(l, t, rr, bb, rad, rad, Path.Direction.CW); return; }
            path.moveTo(l + rad, t);
            path.lineTo(rr - rad, t);
            path.quadTo(rr, t, rr, t + rad);
            path.lineTo(rr, bb - cs);
            path.lineTo(rr - cs, bb);
            path.lineTo(l + rad, bb);
            path.quadTo(l, bb, l, bb - rad);
            path.lineTo(l, t + rad);
            path.quadTo(l, t, l + rad, t);
            path.close();
        }

        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(ColorFilter cf) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        @Override public boolean getPadding(Rect pad) {
            pad.set(Math.round((CARD_PAD_L + inner) * d), Math.round((CARD_PAD_T + inner) * d), Math.round((CARD_PAD_R + inner) * d), Math.round((CARD_PAD_B + inner) * d));
            return true;
        }
    }

    // ───────── 단추

    /** 두께 있는 종이 단추: 아래로 어두운 옆면, 누르면 꾹 눌려 옆면이 사라짐 */
    public static Drawable button(float d, int color) {
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_pressed}, new Btn(d, color, true));
        s.addState(new int[]{}, new Btn(d, color, false));
        return s;
    }

    private static final class Btn extends Drawable {
        final float d;
        final int col;
        final boolean down;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final RectF r = new RectF();
        Shader gs;

        Btn(float d, int col, boolean down) { this.d = d; this.col = col; this.down = down; }

        @Override public void draw(Canvas c) {
            Rect b = getBounds();
            float th = 3.2f * d, off = down ? th - 0.8f * d : 0;
            r.set(b.left + 1.5f * d, b.top + 1.5f * d + off, b.right - 1.5f * d, b.bottom - 1.5f * d - th + off);
            float rad = Math.min(12 * d, r.height() / 2);
            p.setShader(null);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0x1C201008);
            c.drawRoundRect(r.left + 1 * d, r.top + th + 1.5f * d - off, r.right + 1 * d, r.bottom + th + 1.5f * d - off * 0.5f, rad, rad, p);
            if (!down) {
                p.setColor(Poly.shade(col, 0.8f));
                c.drawRoundRect(r.left, r.top + th, r.right, r.bottom + th, rad, rad, p);
            }
            p.setColor(0xFF000000);
            p.setShader(new LinearGradient(0, r.top, 0, r.bottom, Poly.shade(col, 1.05f), Poly.shade(col, 0.96f), Shader.TileMode.CLAMP));
            c.drawRoundRect(r, rad, rad, p);
            if (gs == null) gs = grainShader(d);
            p.setShader(gs);
            c.drawRoundRect(r, rad, rad, p);
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1, 1.1f * d));
            p.setColor(0x80FFFFFF);
            c.drawLine(r.left + rad, r.top + 1.2f * d, r.right - rad, r.top + 1.2f * d, p);
            // 오려 붙인 느낌: 안쪽 바느질 점선
            p.setColor(Poly.alpha(Poly.shade(col, 0.6f), 0.35f));
            p.setStrokeWidth(Math.max(1, 0.9f * d));
            p.setPathEffect(new DashPathEffect(new float[]{3.5f * d, 3 * d}, 0));
            float in = 3.5f * d;
            c.drawRoundRect(r.left + in, r.top + in, r.right - in, r.bottom - in, Math.max(0, rad - in), Math.max(0, rad - in), p);
            p.setPathEffect(null);
        }

        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(ColorFilter cf) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        @Override public boolean getPadding(Rect pad) {
            pad.set(Math.round(12 * d), Math.round(2 * d), Math.round(12 * d), Math.round(5 * d));
            return true;
        }
    }

    // ───────── 테이프 꼬리표(글자 뒤 바탕)

    public static Drawable tapeLabel(float d, int col) {
        return new Drawable() {
            final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            final Path path = new Path();
            @Override public void draw(Canvas c) {
                Rect b = getBounds();
                tape(c, p, path, d, b.exactCenterX(), b.exactCenterY(), b.width() - 2 * d, b.height() - 2 * d, -1.5f, col);
            }
            @Override public void setAlpha(int a) { }
            @Override public void setColorFilter(ColorFilter cf) { }
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        };
    }

    /** 형광펜 밑줄: 글자 아래쪽 절반에 비스듬한 색 띠 */
    public static Drawable marker(float d, int col) {
        return new Drawable() {
            final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            final Path path = new Path();
            @Override public void draw(Canvas c) {
                Rect b = getBounds();
                float t = b.top + b.height() * 0.52f, bb = b.bottom - b.height() * 0.06f;
                path.rewind();
                path.moveTo(b.left - 2 * d, t + 1.5f * d);
                path.lineTo(b.right + 4 * d, t - 1 * d);
                path.lineTo(b.right + 2 * d, bb - 1 * d);
                path.lineTo(b.left, bb + 1 * d);
                path.close();
                p.setColor(col);
                c.drawPath(path, p);
            }
            @Override public void setAlpha(int a) { }
            @Override public void setColorFilter(ColorFilter cf) { }
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        };
    }

    // ───────── 스위치

    /** 종이 스위치: 켜지면 색 띠 위 종이 동그라미가 오른쪽으로 */
    public static final class Toggle extends View {
        boolean on;
        final int onCol, offCol;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float d;

        public Toggle(Context c, int onCol, int offCol) {
            super(c);
            this.onCol = onCol;
            this.offCol = offCol;
            d = c.getResources().getDisplayMetrics().density;
        }

        public void set(boolean v) { on = v; invalidate(); }

        @Override protected void onMeasure(int w, int h) { setMeasuredDimension((int) (54 * d), (int) (32 * d)); }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), tr = 10 * d, cy = h / 2;
            p.setStyle(Paint.Style.FILL);
            p.setColor(0x18201008);
            c.drawRoundRect(4 * d, cy - tr + 1.5f * d, w - 4 * d, cy + tr + 1.5f * d, tr, tr, p);
            p.setColor(on ? onCol : offCol);
            c.drawRoundRect(4 * d, cy - tr, w - 4 * d, cy + tr, tr, tr, p);
            float kx = on ? w - 4 * d - tr : 4 * d + tr, kr = tr + 2.5f * d;
            p.setColor(0x30201008);
            c.drawCircle(kx + 1 * d, cy + 2 * d, kr, p);
            p.setColor(0xFFFFFBF2);
            c.drawCircle(kx, cy, kr, p);
            p.setColor(0x16000000);
            c.drawCircle(kx + kr * 0.15f, cy + kr * 0.2f, kr * 0.72f, p);
            p.setColor(0xFFFFFDF8);
            c.drawCircle(kx - kr * 0.08f, cy - kr * 0.1f, kr * 0.7f, p);
        }
    }

    // ───────── 머리 그림(입구 화면)

    /** 입구 머리: 겹겹이 오린 물결 종이 위에 큰 종이 꼬리표(앱 이름), 종이 물고기 두 마리와 거품 */
    public static final class Header extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final float d;
        private final String title, sub;
        private Shader gs;

        public Header(Context c, String title, String sub) {
            super(c);
            this.title = title;
            this.sub = sub;
            d = c.getResources().getDisplayMetrics().density;
            tp.setTypeface(Font.get(c));
            tp.setTextAlign(Paint.Align.CENTER);
        }

        @Override protected void onMeasure(int w, int h) {
            setMeasuredDimension(MeasureSpec.getSize(w), (int) (232 * d));
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            if (gs == null) gs = grainShader(d);
            // 물결 종이 층: 뒤에서 앞으로(밝은 하늘빛 → 짙은 바다), 층마다 그림자
            int[] cols = {0xFFBFE6F0, 0xFF8FCFE0, 0xFF5FA8C8, 0xFF2F6F96, 0xFF14304A};
            float[] base = {0.30f, 0.44f, 0.58f, 0.72f, 0.86f};
            for (int i = 0; i < cols.length; i++) {
                float y0 = h * base[i], amp = (5 + i) * d, fq = 1.3f + i * 0.35f, ph = i * 1.7f;
                path.rewind();
                path.moveTo(0, h);
                for (float x = 0; x <= w + 8 * d; x += 6 * d) {
                    float y = y0 + (float) Math.sin(x / w * fq * 6.283f + ph) * amp + (float) Math.sin(x / w * 11 + i) * 1.5f * d;
                    path.lineTo(x, y);
                }
                path.lineTo(w, h);
                path.close();
                c.save();
                c.translate(0, -4 * d);
                p.setShader(null);
                p.setColor(0x26201008);
                c.drawPath(path, p);
                c.restore();
                p.setColor(0xFF000000);
                p.setShader(new LinearGradient(0, y0 - amp, 0, y0 + 40 * d, Poly.shade(cols[i], 1.06f), cols[i], Shader.TileMode.CLAMP));
                c.drawPath(path, p);
                p.setShader(gs);
                c.drawPath(path, p);
                p.setShader(null);
                if (i == 1) fish(c, w * 0.18f, h * 0.53f, 34 * d, 0, 1);
                if (i == 3) fish(c, w * 0.80f, h * 0.80f, 28 * d, 8, -1);
            }
            // 거품(펀치 구멍 같은 동그라미)
            p.setShader(null);
            float[][] bub = {{0.30f, 0.40f, 4}, {0.34f, 0.33f, 2.6f}, {0.70f, 0.62f, 3.4f}, {0.73f, 0.55f, 2.2f}};
            for (float[] bb : bub) {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(1.4f * d);
                p.setColor(0xCCFFFFFF);
                c.drawCircle(w * bb[0], h * bb[1], bb[2] * d, p);
            }
            p.setStyle(Paint.Style.FILL);
            // 꼬리표
            float tw = Math.min(w * 0.78f, 300 * d), th = 86 * d, cx = w / 2, top = 18 * d;
            c.save();
            c.rotate(-1.6f, cx, top + th / 2);
            p.setColor(0x24201008);
            c.drawRoundRect(cx - tw / 2 + 3 * d, top + 5 * d, cx + tw / 2 + 3 * d, top + th + 5 * d, 7 * d, 7 * d, p);
            p.setColor(0xFFFFFBF2);
            c.drawRoundRect(cx - tw / 2, top, cx + tw / 2, top + th, 7 * d, 7 * d, p);
            p.setShader(gs);
            c.drawRoundRect(cx - tw / 2, top, cx + tw / 2, top + th, 7 * d, 7 * d, p);
            p.setShader(null);
            tape(c, p, path, d, cx - tw / 2 + 14 * d, top + 3 * d, 46 * d, 15 * d, -32, 0xB0F6A6B8);
            tape(c, p, path, d, cx + tw / 2 - 14 * d, top + 3 * d, 46 * d, 15 * d, 30, 0xB09FE3CF);
            tp.setColor(INK);
            tp.setTextSize(27 * d);
            c.drawText(title, cx, top + 44 * d, tp);
            tp.setTextSize(12.5f * d);
            tp.setTypeface(Font.loaded());
            tp.setColor(SUB);
            c.drawText(sub, cx, top + 68 * d, tp);
            tp.setTypeface(Font.loaded());
            // 꼬리표 아래 점선(오려 내는 선)
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.2f * d);
            p.setColor(0x55705A44);
            p.setPathEffect(new DashPathEffect(new float[]{5 * d, 4 * d}, 0));
            c.drawLine(cx - tw / 2 + 16 * d, top + th - 9 * d, cx + tw / 2 - 16 * d, top + th - 9 * d, p);
            p.setPathEffect(null);
            p.setStyle(Paint.Style.FILL);
            c.restore();
        }

        private void fish(Canvas c, float x, float y, float L, int sp, float dir) {
            int k = Math.max(0, Math.min(Reef.COL.length - 1, sp));
            FishArt.draw(c, p, Reef.SHAPE[k], Reef.COL[k], x, y, L, dir, 0.6f, 0);
            p.setShader(null);
            p.setStyle(Paint.Style.FILL);
        }
    }
}
