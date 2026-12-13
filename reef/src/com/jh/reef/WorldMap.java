package com.jh.reef;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;

import java.util.List;

/**
 * Paper World 지도: 접었다 편 종이 지도 한 장 위에 벽지(게임)마다 오린 종이 장소가 붙어 있다.
 * 장소 그림은 각 Paper.drawPlace가 그리고(새 벽지는 자기 장소 그림만 주면 됨), 지도는 접힘·길·핀·이름표·나침반을 그린다.
 * 장소를 톡 하면 listener로 알린다. 코드로만 그림(R 안 씀).
 */
final class WorldMap extends View {
    interface OnPlace { void tap(Paper p); }

    /** 장소 자리(지도 종이 안 비율 l,t,r,b). 앞에서부터 벽지 순서대로 쓴다 */
    private static final float[][] SLOTS = {
            {0.05f, 0.27f, 0.60f, 0.78f},
            {0.60f, 0.20f, 0.95f, 0.56f},
            {0.62f, 0.63f, 0.94f, 0.92f},
            {0.24f, 0.80f, 0.54f, 0.97f},
    };

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final float d;
    private final List<Paper> papers;
    private final String current;
    private final OnPlace listener;
    private final RectF[] hit;
    private final RectF sheet = new RectF();
    private Shader grain;

    WorldMap(Context c, List<Paper> papers, String current, OnPlace listener) {
        super(c);
        this.papers = papers;
        this.current = current;
        this.listener = listener;
        d = c.getResources().getDisplayMetrics().density;
        hit = new RectF[Math.min(papers.size(), SLOTS.length)];
        for (int i = 0; i < hit.length; i++) hit[i] = new RectF();
        tp.setTypeface(Font.get(c));
        tp.setTextAlign(Paint.Align.CENTER);
    }

    @Override protected void onMeasure(int w, int h) {
        int W = MeasureSpec.getSize(w);
        setMeasuredDimension(W, (int) Math.max(360 * d, W * 1.02f));
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        float m = 14 * d;
        sheet.set(m, 12 * d, w - m, h - 10 * d);
        for (int i = 0; i < hit.length; i++) {
            float[] s = SLOTS[i];
            hit[i].set(sheet.left + sheet.width() * s[0], sheet.top + sheet.height() * s[1],
                    sheet.left + sheet.width() * s[2], sheet.top + sheet.height() * s[3]);
        }
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) return true;
        if (e.getActionMasked() == MotionEvent.ACTION_UP && listener != null) {
            for (int i = 0; i < hit.length; i++) {
                if (hit[i].contains(e.getX(), e.getY())) {
                    performClick();
                    listener.tap(papers.get(i));
                    return true;
                }
            }
        }
        return super.onTouchEvent(e);
    }

    @Override public boolean performClick() { return super.performClick(); }

    @Override protected void onDraw(Canvas c) {
        if (grain == null) grain = PaperUi.grainShader(d);
        drawSheet(c);
        drawPaths(c);
        for (int i = 0; i < hit.length; i++) {
            Paper pp = papers.get(i);
            pp.drawPlace(c, p, hit[i], d);
            label(c, pp, hit[i], pp.id.equals(current));
        }
        compass(c, sheet.left + sheet.width() * 0.13f, sheet.top + sheet.height() * 0.89f, 22 * d);
        cartouche(c);
    }

    // ── 지도 종이: 4칸 세로 접힘 + 가로 접힘 한 번, 칸마다 빛이 다르게
    private void drawSheet(Canvas c) {
        float r = 6 * d;
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x22000000);
        c.drawRoundRect(sheet.left + 3 * d, sheet.top + 5 * d, sheet.right + 3 * d, sheet.bottom + 5 * d, r, r, p);
        p.setColor(0xFFF7ECD3);
        c.drawRoundRect(sheet, r, r, p);
        int cols = 4;
        float pw = sheet.width() / cols, midY = sheet.top + sheet.height() * 0.5f;
        c.save();
        path.reset();
        path.addRoundRect(sheet, r, r, Path.Direction.CW);
        c.clipPath(path);
        for (int i = 0; i < cols; i++) {
            float x0 = sheet.left + pw * i;
            boolean lit = i % 2 == 0;
            p.setShader(new LinearGradient(x0, 0, x0 + pw, 0, lit ? 0x14FFFFFF : 0x10000000, lit ? 0x08000000 : 0x18000000, Shader.TileMode.CLAMP));
            c.drawRect(x0, sheet.top, x0 + pw, sheet.bottom, p);
        }
        p.setShader(new LinearGradient(0, midY - 10 * d, 0, midY + 10 * d, 0x00000000, 0x14000000, Shader.TileMode.CLAMP));
        c.drawRect(sheet.left, midY - 10 * d, sheet.right, midY, p);
        p.setShader(null);
        p.setStrokeWidth(Math.max(1, 0.8f * d));
        p.setStyle(Paint.Style.STROKE);
        for (int i = 1; i < cols; i++) {
            float x = sheet.left + pw * i;
            p.setColor(0x1E5B4B3A);
            c.drawLine(x, sheet.top, x, sheet.bottom, p);
            p.setColor(0x55FFFFFF);
            c.drawLine(x + d, sheet.top, x + d, sheet.bottom, p);
        }
        p.setColor(0x1E5B4B3A);
        c.drawLine(sheet.left, midY, sheet.right, midY, p);
        // 바다 결 점선(지도 바탕 물결)
        p.setColor(0x334A9CC4);
        p.setStrokeWidth(1.2f * d);
        p.setPathEffect(new DashPathEffect(new float[]{5 * d, 6 * d}, 0));
        for (int k = 0; k < 6; k++) {
            float y = sheet.top + sheet.height() * (0.30f + k * 0.11f);
            path.reset();
            path.moveTo(sheet.left, y);
            for (float x = sheet.left; x < sheet.right; x += 24 * d) path.quadTo(x + 6 * d, y - 3 * d, x + 12 * d, y);
            c.drawPath(path, p);
        }
        p.setPathEffect(null);
        p.setStyle(Paint.Style.FILL);
        p.setShader(grain);
        p.setAlpha(150);
        c.drawRect(sheet, p);
        p.setShader(null);
        p.setAlpha(255);
        c.restore();
        // 귀퉁이 마스킹테이프
        PaperUi.tape(c, p, path, d, sheet.left + 6 * d, sheet.top + 8 * d, 46 * d, 15 * d, -38, 0xB0F6A6B8);
        PaperUi.tape(c, p, path, d, sheet.right - 6 * d, sheet.bottom - 8 * d, 46 * d, 15 * d, -38, 0xB09FE3CF);
    }

    // ── 장소를 잇는 점선 길
    private void drawPaths(Canvas c) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.2f * d);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(0x99B0805A);
        p.setPathEffect(new DashPathEffect(new float[]{2 * d, 7 * d}, 0));
        for (int i = 0; i + 1 < hit.length; i++) {
            float x0 = hit[i].centerX(), y0 = hit[i].centerY(), x1 = hit[i + 1].centerX(), y1 = hit[i + 1].centerY();
            path.reset();
            path.moveTo(x0, y0);
            path.quadTo((x0 + x1) / 2 + (i % 2 == 0 ? -1 : 1) * 30 * d, (y0 + y1) / 2 + 24 * d, x1, y1);
            c.drawPath(path, p);
        }
        p.setPathEffect(null);
        p.setStrokeCap(Paint.Cap.BUTT);
        p.setStyle(Paint.Style.FILL);
    }

    // ── 장소 이름표(테이프), 지금 붙인 곳엔 빨간 압정
    private void label(Canvas c, Paper pp, RectF r, boolean here) {
        boolean soon = pp.comingSoon();
        String s = pp.place();
        tp.setTextSize(12.5f * d);
        float tw = tp.measureText(s) + 20 * d, th = 21 * d;
        float cx = r.centerX(), y = r.bottom - th * 0.4f;
        PaperUi.tape(c, p, path, d, cx, y, tw, th, here ? -2 : 2, soon ? 0xC0E8DCC4 : here ? 0xE0F6A6B8 : 0xE0FFF4DE);
        tp.setColor(soon ? 0xFF8A7A66 : 0xFF14304A);
        c.drawText(s, cx, y + 4.5f * d, tp);
        if (here) {
            float px = r.left + r.width() * 0.2f, py = r.top + r.height() * 0.18f;
            pin(c, px, py);
            tp.setTextSize(10.5f * d);
            float w2 = tp.measureText("지금 홈 화면") + 14 * d;
            p.setColor(0xF0FFFFFF);
            c.drawRoundRect(px + 8 * d, py - 22 * d, px + 8 * d + w2, py - 6 * d, 8 * d, 8 * d, p);
            tp.setColor(0xFFC2546E);
            c.drawText("지금 홈 화면", px + 8 * d + w2 / 2, py - 10.5f * d, tp);
        }
    }

    private void pin(Canvas c, float x, float y) {
        p.setColor(0x33000000);
        c.drawOval(x - 4 * d, y + 9 * d, x + 6 * d, y + 13 * d, p);
        p.setColor(0xFF9A8F80);
        p.setStrokeWidth(1.6f * d);
        c.drawLine(x, y, x + 1.5f * d, y + 11 * d, p);
        p.setColor(0xFFE0566F);
        c.drawCircle(x, y, 6.5f * d, p);
        p.setColor(0xFFFF8FA3);
        c.drawCircle(x - 2 * d, y - 2 * d, 2.4f * d, p);
    }

    private void compass(Canvas c, float x, float y, float R) {
        p.setColor(0x22000000);
        c.drawCircle(x + 1.5f * d, y + 2.5f * d, R, p);
        p.setColor(0xFFFFFBF2);
        c.drawCircle(x, y, R, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(d);
        p.setColor(0x66B0805A);
        c.drawCircle(x, y, R - 3 * d, p);
        p.setStyle(Paint.Style.FILL);
        for (int k = 0; k < 4; k++) {
            double a = Math.PI / 2 * k - Math.PI / 2;
            float ax = x + (float) Math.cos(a) * (R - 5 * d), ay = y + (float) Math.sin(a) * (R - 5 * d);
            float bx = x + (float) Math.cos(a + Math.PI / 2) * 4 * d, by = y + (float) Math.sin(a + Math.PI / 2) * 4 * d;
            float ex = x - (float) Math.cos(a + Math.PI / 2) * 4 * d, ey = y - (float) Math.sin(a + Math.PI / 2) * 4 * d;
            p.setColor(k == 0 ? 0xFFE0566F : 0xFF7FA8B8);
            path.reset();
            path.moveTo(ax, ay);
            path.lineTo(bx, by);
            path.lineTo(ex, ey);
            path.close();
            c.drawPath(path, p);
        }
        tp.setTextSize(9 * d);
        tp.setColor(0xFFE0566F);
        c.drawText("N", x, y - R - 3 * d, tp);
    }

    // ── 지도 제목: 위쪽 가운데 큰 종이 꼬리표
    private void cartouche(Canvas c) {
        float cx = sheet.centerX(), top = sheet.top + 16 * d;
        tp.setTextSize(30 * d);
        float tw = Math.max(tp.measureText("Paper World"), 180 * d) + 44 * d, th = 76 * d;
        RectF r = new RectF(cx - tw / 2, top, cx + tw / 2, top + th);
        c.save();
        c.rotate(-1.5f, cx, r.centerY());
        p.setColor(0x26000000);
        c.drawRoundRect(r.left + 3 * d, r.top + 5 * d, r.right + 3 * d, r.bottom + 5 * d, 6 * d, 6 * d, p);
        p.setColor(0xFFFFFBF2);
        c.drawRoundRect(r, 6 * d, 6 * d, p);
        p.setShader(grain);
        p.setAlpha(120);
        c.drawRoundRect(r, 6 * d, 6 * d, p);
        p.setShader(null);
        p.setAlpha(255);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(d);
        p.setColor(0x55B0805A);
        p.setPathEffect(new DashPathEffect(new float[]{4 * d, 4 * d}, 0));
        c.drawRoundRect(r.left + 5 * d, r.top + 5 * d, r.right - 5 * d, r.bottom - 5 * d, 4 * d, 4 * d, p);
        p.setPathEffect(null);
        p.setStyle(Paint.Style.FILL);
        tp.setColor(0xFF14304A);
        tp.setTextSize(30 * d);
        c.drawText("Paper World", cx, r.top + 40 * d, tp);
        tp.setTextSize(12 * d);
        tp.setColor(0xFF6B7F8E);
        c.drawText("종이로 만든 작은 세계", cx, r.top + 61 * d, tp);
        c.restore();
        PaperUi.tape(c, p, path, d, r.left + 8 * d, r.top + 2 * d, 40 * d, 14 * d, -30, 0xB0F3D9A4);
        PaperUi.tape(c, p, path, d, r.right - 8 * d, r.top + 2 * d, 40 * d, 14 * d, 30, 0xB0B9A7E8);
    }

    // ───────── 장소 그림 도구(각 Paper.drawPlace가 부른다)

    /** 오린 종이 한 겹: 아래로 번진 그림자 + 바탕 + 위 가장자리 밝은 선 */
    static void layer(Canvas c, Paint p, Path shape, int col, float d) {
        c.save();
        c.translate(1.8f * d, 3 * d);
        p.setColor(0x2A1B2A3A);
        c.drawPath(shape, p);
        c.restore();
        p.setColor(col);
        c.drawPath(shape, p);
    }

    /** 기본 장소: 테이프로 붙인 색종이 한 장 */
    static void paperPiece(Canvas c, Paint p, RectF r, float d, int fill, int edge) {
        Path s = new Path();
        RectF in = new RectF(r.left + r.width() * 0.15f, r.top + r.height() * 0.15f, r.right - r.width() * 0.15f, r.bottom - r.height() * 0.3f);
        s.addRoundRect(in, 4 * d, 4 * d, Path.Direction.CW);
        layer(c, p, s, fill, d);
        p.setColor(edge);
        c.drawRect(in.left, in.bottom - 4 * d, in.right, in.bottom, p);
    }

    /** 종이 바다(바다 마을): 물결 모양으로 오린 바다 섬 + 잠든 거북 + 산호 + 작은 물고기 */
    static void seaIsland(Canvas c, Paint p, RectF r, float d) {
        float w = r.width(), h = r.height(), l = r.left, t = r.top;
        int[] cols = {0xFF8FCFE0, 0xFF5FA8C8, 0xFF3C84AE};
        float[] ins = {0.02f, 0.12f, 0.24f};
        for (int k = 0; k < cols.length; k++) {
            Path s = new Path();
            float i = ins[k];
            float x0 = l + w * (0.04f + i * 0.6f), x1 = l + w * (0.96f - i * 0.6f), y0 = t + h * (0.12f + i), y1 = t + h * (0.84f - i * 0.25f);
            s.moveTo(x0, (y0 + y1) / 2);
            int n = 9;
            for (int j = 0; j < n; j++) {
                float a0 = (float) (Math.PI + Math.PI * j / n), a1 = (float) (Math.PI + Math.PI * (j + 1) / n);
                float cxm = (x0 + x1) / 2, rx = (x1 - x0) / 2, ry = (y1 - y0) / 2, cym = (y0 + y1) / 2;
                float mx = cxm + (float) Math.cos((a0 + a1) / 2) * rx * 1.12f, my = cym + (float) Math.sin((a0 + a1) / 2) * ry * 1.12f;
                s.quadTo(mx, my, cxm + (float) Math.cos(a1) * rx, cym + (float) Math.sin(a1) * ry);
            }
            for (int j = 0; j < n; j++) {
                float a0 = (float) (Math.PI * j / n), a1 = (float) (Math.PI * (j + 1) / n);
                float cxm = (x0 + x1) / 2, rx = (x1 - x0) / 2, ry = (y1 - y0) / 2, cym = (y0 + y1) / 2;
                float mx = cxm + (float) Math.cos((a0 + a1) / 2) * rx * 1.1f, my = cym + (float) Math.sin((a0 + a1) / 2) * ry * 1.1f;
                s.quadTo(mx, my, cxm + (float) Math.cos(a1) * rx, cym + (float) Math.sin(a1) * ry);
            }
            s.close();
            layer(c, p, s, cols[k], d);
        }
        // 물결 흰 줄
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.6f * d);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(0x88FFFFFF);
        for (int k = 0; k < 3; k++) {
            float y = t + h * (0.30f + k * 0.12f), x = l + w * (0.18f + (k % 2) * 0.42f);
            Path s = new Path();
            s.moveTo(x, y);
            s.quadTo(x + 7 * d, y - 4 * d, x + 14 * d, y);
            s.quadTo(x + 21 * d, y + 4 * d, x + 28 * d, y);
            c.drawPath(s, p);
        }
        p.setStrokeCap(Paint.Cap.BUTT);
        p.setStyle(Paint.Style.FILL);
        // 잠든 거북: 등딱지 반원 + 무늬 + 머리, 위에 분홍 산호
        float tx = l + w * 0.48f, ty = t + h * 0.66f, tw = w * 0.36f, th = h * 0.22f;
        Path shell = new Path();
        shell.addArc(new RectF(tx - tw / 2, ty - th, tx + tw / 2, ty + th), 180, 180);
        shell.close();
        layer(c, p, shell, 0xFF7FC4AE, d);
        p.setColor(0xFFA8E0CA);
        c.drawCircle(tx - tw * 0.12f, ty - th * 0.45f, th * 0.24f, p);
        c.drawCircle(tx + tw * 0.16f, ty - th * 0.42f, th * 0.2f, p);
        p.setColor(0xFFF0E2C0);
        c.drawRect(tx - tw / 2, ty - 2 * d, tx + tw / 2, ty + 1.5f * d, p);
        p.setColor(0xFFA6D9C4);
        c.drawOval(tx + tw / 2 - 2 * d, ty - th * 0.5f, tx + tw / 2 + th * 0.62f, ty + 1 * d, p);
        p.setColor(0xFF14304A);
        p.setStrokeWidth(1.2f * d);
        c.drawLine(tx + tw / 2 + th * 0.28f, ty - th * 0.24f, tx + tw / 2 + th * 0.42f, ty - th * 0.22f, p);
        p.setColor(0xFFF6A6B8);
        p.setStrokeWidth(2.4f * d);
        p.setStrokeCap(Paint.Cap.ROUND);
        float bx = tx - tw * 0.05f, by = ty - th;
        c.drawLine(bx, by + 2 * d, bx, by - th * 0.7f, p);
        c.drawLine(bx, by - th * 0.35f, bx - th * 0.35f, by - th * 0.75f, p);
        c.drawLine(bx, by - th * 0.45f, bx + th * 0.38f, by - th * 0.85f, p);
        p.setStrokeCap(Paint.Cap.BUTT);
        // 물고기 두 마리
        fish(c, p, l + w * 0.26f, t + h * 0.42f, 13 * d, 0xFFFFB38A, d);
        fish(c, p, l + w * 0.74f, t + h * 0.36f, 10 * d, 0xFFB9A7E8, d);
    }

    private static void fish(Canvas c, Paint p, float x, float y, float L, int col, float d) {
        p.setColor(col);
        c.drawOval(x - L * 0.55f, y - L * 0.28f, x + L * 0.45f, y + L * 0.28f, p);
        Path tail = new Path();
        tail.moveTo(x - L * 0.45f, y);
        tail.lineTo(x - L * 0.85f, y - L * 0.3f);
        tail.lineTo(x - L * 0.85f, y + L * 0.3f);
        tail.close();
        c.drawPath(tail, p);
        p.setColor(0xFF14304A);
        c.drawCircle(x + L * 0.22f, y - L * 0.05f, Math.max(1, L * 0.07f), p);
    }

    /** 벽지 벗기기(벽지 골목): 벽지 바른 벽 두 장, 한 장은 모서리가 말려 벗겨지고 옛 벽지가 보임. 앞에 구겨진 종이공 */
    static void wallAlley(Canvas c, Paint p, RectF r, float d) {
        float w = r.width(), h = r.height(), l = r.left, t = r.top;
        RectF a = new RectF(l + w * 0.10f, t + h * 0.14f, l + w * 0.50f, t + h * 0.78f);
        RectF b = new RectF(l + w * 0.50f, t + h * 0.22f, l + w * 0.90f, t + h * 0.78f);
        // 왼쪽 벽: 민트 줄무늬
        Path pa = new Path();
        pa.addRect(a, Path.Direction.CW);
        layer(c, p, pa, 0xFFCFEFE3, d);
        p.setColor(0xFF9FE3CF);
        for (float x = a.left + 4 * d; x < a.right; x += 9 * d) c.drawRect(x, a.top, x + 3.5f * d, a.bottom, p);
        // 오른쪽 벽: 분홍 꽃무늬, 오른쪽 위가 말려 벗겨짐(밑에 버터 체크)
        Path pb = new Path();
        pb.addRect(b, Path.Direction.CW);
        layer(c, p, pb, 0xFFFFF0C7, d);
        p.setColor(0x55F3C766);
        for (float x = b.left; x < b.right; x += 8 * d) c.drawRect(x, b.top, x + 4 * d, b.bottom, p);
        float cut = Math.min(b.width(), b.height()) * 0.42f;
        Path pink = new Path();
        pink.moveTo(b.left, b.top);
        pink.lineTo(b.right - cut, b.top);
        pink.lineTo(b.right, b.top + cut);
        pink.lineTo(b.right, b.bottom);
        pink.lineTo(b.left, b.bottom);
        pink.close();
        p.setColor(0xFFF6C9D2);
        c.drawPath(pink, p);
        c.save();
        c.clipPath(pink);
        for (float y = b.top + 6 * d; y < b.bottom; y += 11 * d)
            for (float x = b.left + ((int) ((y - b.top) / (11 * d)) % 2) * 5.5f * d + 5 * d; x < b.right; x += 11 * d) {
                p.setColor(0xFFFFFFFF);
                c.drawCircle(x, y, 2.2f * d, p);
                p.setColor(0xFFE58FA6);
                c.drawCircle(x, y, 1f * d, p);
            }
        c.restore();
        // 말린 귀퉁이: 뒷면(밝음) 삼각형 + 그림자
        Path curl = new Path();
        curl.moveTo(b.right - cut, b.top);
        curl.lineTo(b.right, b.top + cut);
        curl.quadTo(b.right - cut * 0.75f, b.top + cut * 0.75f, b.right - cut * 0.95f, b.top + cut * 1.05f);
        curl.close();
        p.setColor(0x33000000);
        c.save();
        c.translate(-1.5f * d, 2.5f * d);
        c.drawPath(curl, p);
        c.restore();
        p.setShader(new LinearGradient(b.right - cut, b.top, b.right - cut * 0.6f, b.top + cut, 0xFFFFFBF2, 0xFFE8DCC4, Shader.TileMode.CLAMP));
        c.drawPath(curl, p);
        p.setShader(null);
        // 구겨진 종이공
        float bx = l + w * 0.30f, by = t + h * 0.84f, br = 7 * d;
        p.setColor(0x33000000);
        c.drawOval(bx - br, by + br * 0.6f, bx + br * 1.2f, by + br * 1.2f, p);
        p.setColor(0xFFFFFBF2);
        c.drawCircle(bx, by, br, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(0.9f * d);
        p.setColor(0x66B0A08A);
        c.drawLine(bx - br * 0.6f, by - br * 0.2f, bx + br * 0.1f, by + br * 0.3f, p);
        c.drawLine(bx + br * 0.1f, by + br * 0.3f, bx + br * 0.5f, by - br * 0.5f, p);
        c.drawLine(bx - br * 0.2f, by + br * 0.7f, bx + br * 0.1f, by + br * 0.3f, p);
        p.setStyle(Paint.Style.FILL);
    }

    /** 종이 정원(꽃 언덕): 두 겹 오린 종이 언덕 + 줄기 긴 꽃 세 송이 + 봉오리 하나 */
    static void flowerHill(Canvas c, Paint p, RectF r, float d) {
        float w = r.width(), h = r.height(), l = r.left, t = r.top;
        Path back = new Path();
        back.moveTo(l + w * 0.06f, t + h * 0.78f);
        back.quadTo(l + w * 0.32f, t + h * 0.30f, l + w * 0.62f, t + h * 0.52f);
        back.quadTo(l + w * 0.82f, t + h * 0.36f, l + w * 0.95f, t + h * 0.62f);
        back.lineTo(l + w * 0.95f, t + h * 0.78f);
        back.close();
        layer(c, p, back, 0xFFCFE8D8, d);
        Path front = new Path();
        front.moveTo(l + w * 0.04f, t + h * 0.80f);
        front.quadTo(l + w * 0.45f, t + h * 0.50f, l + w * 0.96f, t + h * 0.74f);
        front.lineTo(l + w * 0.96f, t + h * 0.82f);
        front.lineTo(l + w * 0.04f, t + h * 0.82f);
        front.close();
        layer(c, p, front, 0xFFB5DDB9, d);
        float[][] fl = {{0.30f, 0.62f, 0.30f}, {0.52f, 0.58f, 0.38f}, {0.74f, 0.66f, 0.26f}};
        int[] cols = {0xFFF6A6B8, 0xFFFFE08A, 0xFFA8E6CF};
        p.setStrokeCap(Paint.Cap.ROUND);
        for (int i = 0; i < fl.length; i++) {
            float[] f = fl[i];
            float x = l + w * f[0], g = t + h * f[1], top = g - h * f[2], R = Math.min(w, h) * 0.075f;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.8f * d);
            p.setColor(0xFF8CC49A);
            c.drawLine(x, g, x, top, p);
            p.setStyle(Paint.Style.FILL);
            int col = cols[i];
            for (int k = 0; k < 5; k++) {
                double a = Math.PI * 2 * k / 5 - Math.PI / 2;
                float px = x + (float) Math.cos(a) * R * 0.75f, py = top + (float) Math.sin(a) * R * 0.75f;
                p.setColor(0x22000000);
                c.drawCircle(px + 0.8f * d, py + 1.4f * d, R * 0.55f, p);
                p.setColor(col);
                c.drawCircle(px, py, R * 0.55f, p);
            }
            p.setColor(0xFFF3C766);
            c.drawCircle(x, top, R * 0.38f, p);
        }
        p.setStrokeCap(Paint.Cap.BUTT);
        // 봉오리
        float bx = l + w * 0.16f, bg = t + h * 0.72f;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.6f * d);
        p.setColor(0xFF8CC49A);
        c.drawLine(bx, bg, bx, bg - h * 0.16f, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFC5B0EE);
        c.drawOval(bx - 3.5f * d, bg - h * 0.16f - 9 * d, bx + 3.5f * d, bg - h * 0.16f + 2 * d, p);
    }

    /** 다음 장소(접힌 땅): 귀퉁이가 접힌 빈 종이와 물음표 */
    static void foldedLand(Canvas c, Paint p, RectF r, float d) {
        float w = r.width(), h = r.height();
        RectF in = new RectF(r.left + w * 0.18f, r.top + h * 0.10f, r.right - w * 0.18f, r.bottom - h * 0.30f);
        float f = Math.min(in.width(), in.height()) * 0.38f;
        Path s = new Path();
        s.moveTo(in.left, in.top);
        s.lineTo(in.right - f, in.top);
        s.lineTo(in.right, in.top + f);
        s.lineTo(in.right, in.bottom);
        s.lineTo(in.left, in.bottom);
        s.close();
        layer(c, p, s, 0xFFEDE3CF, d);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.3f * d);
        p.setColor(0x88B0A08A);
        p.setPathEffect(new DashPathEffect(new float[]{4 * d, 4 * d}, 0));
        c.drawRect(in.left + 5 * d, in.top + 5 * d, in.right - 5 * d, in.bottom - 5 * d, p);
        p.setPathEffect(null);
        p.setStyle(Paint.Style.FILL);
        Path flap = new Path();
        flap.moveTo(in.right - f, in.top);
        flap.lineTo(in.right - f, in.top + f);
        flap.lineTo(in.right, in.top + f);
        flap.close();
        p.setColor(0x22000000);
        c.save();
        c.translate(-d, 2 * d);
        c.drawPath(flap, p);
        c.restore();
        p.setColor(0xFFD9CBB0);
        c.drawPath(flap, p);
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTextAlign(Paint.Align.CENTER);
        tp.setTypeface(Font.loaded());
        tp.setTextSize(Math.min(in.height() * 0.5f, 28 * d));
        tp.setColor(0xFFC9B48C);
        c.drawText("?", in.centerX(), in.centerY() + tp.getTextSize() * 0.35f, tp);
    }
}
