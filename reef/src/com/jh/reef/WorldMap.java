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

    /** 장소 자리(지도 종이 안 비율 l,t,r,b). 앞에서부터 벽지 순서대로 쓴다. 마지막 둘은 보통 접힌 땅 */
    private static final float[][] SLOTS = {
            {0.03f, 0.23f, 0.58f, 0.57f},
            {0.60f, 0.23f, 0.97f, 0.47f},
            {0.58f, 0.49f, 0.97f, 0.73f},
            {0.04f, 0.58f, 0.50f, 0.81f},
            {0.54f, 0.75f, 0.96f, 0.98f},
            {0.21f, 0.82f, 0.53f, 0.99f},
    };
    /** 스티커 자리(지도 종이 비율 x,y): 조개·별·구름·네잎 */
    private static final float[][] STICKER_AT = {{0.50f, 0.56f}, {0.08f, 0.20f}, {0.46f, 0.235f}, {0.47f, 0.78f}};
    /** 펼치기 연출 길이(ms) */
    static final long UNFOLD_MS = 1500;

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
    /** 펼치는 중인 장소(-1이면 없음)와 시작 시각 */
    private int unfolding = -1;
    private long unfoldAt;
    private int pieces, fresh;
    /** 풀단지 가게에서 붙인 꾸미기: 테이프 색 4개, 스티커 [모양, 색], 옛 벽지 테두리 색(없으면 null) */
    private int[] tapes = PieceShop.DECOR.get(0).look;
    private java.util.List<int[]> stickers = new java.util.ArrayList<>();
    private int[] frame;
    private com.jh.paperkit.PaperKit.Brush kit;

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
        refresh();
    }

    /** 종이 조각 잔고를 다시 읽는다(펼친 뒤·화면에 돌아올 때) */
    void refresh() {
        pieces = Pieces.balance(getContext());
        fresh = Pieces.unseen(getContext());
        tapes = PieceShop.tape(getContext());
        stickers = PieceShop.stickers(getContext());
        frame = PieceShop.frame(getContext());
        invalidate();
    }

    /** 이 장소의 접힌 땅이 펼쳐지는 연출을 시작한다(조각은 이미 낸 뒤) */
    void playUnfold(Paper pp) {
        unfolding = papers.indexOf(pp);
        unfoldAt = android.os.SystemClock.uptimeMillis();
        refresh();
    }

    boolean animating() { return unfolding >= 0; }

    /** 0 = 접혀 있음, 1 = 다 펼쳐짐 */
    private float openness(int i) {
        Paper pp = papers.get(i);
        if (i == unfolding) return Math.min(1f, (android.os.SystemClock.uptimeMillis() - unfoldAt) / (float) UNFOLD_MS);
        return Papers.open(getContext(), pp) ? 1f : 0f;
    }

    @Override protected void onMeasure(int w, int h) {
        int W = MeasureSpec.getSize(w);
        setMeasuredDimension(W, (int) Math.max(460 * d, W * 1.32f));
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

    /** 나침반을 3초 안에 7번 톡 했을 때(개발자 모드 켜기, 디버그 빌드만. Dev.secretTap) */
    private Runnable onSecret;

    void setOnSecret(Runnable r) { onSecret = r; }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) return true;
        if (e.getActionMasked() == MotionEvent.ACTION_UP && onSecret != null) {
            float cx = sheet.left + sheet.width() * 0.12f, cy = sheet.top + sheet.height() * 0.90f, R = 34 * d;
            float dx = e.getX() - cx, dy = e.getY() - cy;
            if (dx * dx + dy * dy <= R * R) {
                if (Dev.secretTap(getContext(), android.os.SystemClock.uptimeMillis())) onSecret.run();
                return true;
            }
        }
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
            float t = openness(i);
            if (t > 0) {
                int save = t < 1 ? c.saveLayerAlpha(hit[i], (int) (255 * Math.min(1, t * 1.6f))) : -1;
                pp.drawPlace(c, p, hit[i], d);
                if (save >= 0) c.restoreToCount(save);
            }
            if (t < 1) folded(c, p, hit[i], d, t, pp.unfoldCost(), pieces, i == hit.length - 1 ? 6 : 4);
            label(c, pp, hit[i], pp.id.equals(current), t >= 1);
        }
        if (kit == null) kit = new com.jh.paperkit.PaperKit.Brush(d);
        PaperUi.finish(c, kit, sheet);   // 공용 종이 마감: 종이 섬유 + 은은한 빛
        // 풀단지 가게 스티커: 모양마다 정한 자리(바다 앞·위쪽 여백·길 옆·꽃 언덕 옆)
        for (int[] st : stickers) {
            float[] at = STICKER_AT[st[0] % STICKER_AT.length];
            sticker(c, p, st[0], st[1], sheet.left + sheet.width() * at[0], sheet.top + sheet.height() * at[1], 11 * d, d);
        }
        compass(c, sheet.left + sheet.width() * 0.12f, sheet.top + sheet.height() * 0.90f, 20 * d);
        cartouche(c);
        badge(c);
        if (unfolding >= 0) {
            if (openness(unfolding) >= 1) unfolding = -1;
            postInvalidateOnAnimation();
        }
    }

    // ── 종이 조각 잔고: 오른쪽 위 작은 종이 딱지
    private void badge(Canvas c) {
        String s = String.valueOf(pieces);
        tp.setTextSize(15 * d);
        float w = tp.measureText(s) + 40 * d, h = 28 * d;
        float r = sheet.right - 8 * d, t = sheet.top + 30 * d;
        RectF b = new RectF(r - w, t, r, t + h);
        c.save();
        c.rotate(3, b.centerX(), b.centerY());
        p.setColor(0x26000000);
        c.drawRoundRect(b.left + 1.5f * d, b.top + 2.5f * d, b.right + 1.5f * d, b.bottom + 2.5f * d, h / 2, h / 2, p);
        p.setColor(0xFFFFFBF2);
        c.drawRoundRect(b, h / 2, h / 2, p);
        scrapIcon(c, p, b.left + 14 * d, b.centerY(), 8 * d, d);
        tp.setColor(0xFF14304A);
        c.drawText(s, b.left + 24 * d + (w - 30 * d) / 2, b.centerY() + 5 * d, tp);
        tp.setTextSize(9.5f * d);
        tp.setColor(0xFF8A7A66);
        c.drawText("종이 조각", b.centerX(), b.bottom + 12 * d, tp);
        if (fresh > 0) {
            tp.setTextSize(11 * d);
            tp.setColor(0xFFC2546E);
            c.drawText("+" + fresh, b.right - 4 * d, b.top - 3 * d, tp);
        }
        c.restore();
    }

    /** 종이 조각 아이콘: 찢긴 가장자리의 작은 색종이 두 장 */
    static void scrapIcon(Canvas c, Paint p, float x, float y, float R, float d) {
        Path s = new Path();
        s.moveTo(x - R, y - R * 0.55f);
        s.lineTo(x + R * 0.6f, y - R * 0.85f);
        s.lineTo(x + R * 0.95f, y + R * 0.2f);
        s.lineTo(x + R * 0.55f, y + R * 0.35f);
        s.lineTo(x + R * 0.7f, y + R * 0.75f);
        s.lineTo(x - R * 0.8f, y + R * 0.8f);
        s.lineTo(x - R * 0.6f, y + R * 0.2f);
        s.close();
        c.save();
        c.rotate(-18, x, y);
        p.setColor(0xFF9FE3CF);
        c.drawPath(s, p);
        c.restore();
        c.save();
        c.rotate(14, x, y);
        c.translate(R * 0.15f, R * 0.1f);
        c.scale(0.8f, 0.8f, x, y);
        p.setColor(0xFFF6A6B8);
        c.drawPath(s, p);
        c.restore();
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
        if (frame != null) frameStrip(c, p, sheet, frame, d);
        PaperUi.tape(c, p, path, d, sheet.left + 6 * d, sheet.top + 8 * d, 46 * d, 15 * d, -38, tapes[0]);
        PaperUi.tape(c, p, path, d, sheet.right - 6 * d, sheet.bottom - 8 * d, 46 * d, 15 * d, -38, tapes[1]);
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
    private void label(Canvas c, Paper pp, RectF r, boolean here, boolean open) {
        boolean soon = pp.comingSoon() || !open;
        String s = !open ? (pp.comingSoon() ? "접힌 땅" : pp.place()) : pp.comingSoon() ? "새 장소 터" : pp.place();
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
        // 오른쪽 위 종이 조각 딱지 자리를 비우려고 조금 왼쪽으로
        float cx = sheet.centerX() - 26 * d, top = sheet.top + 16 * d;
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
        PaperUi.tape(c, p, path, d, r.left + 8 * d, r.top + 2 * d, 40 * d, 14 * d, -30, tapes[2]);
        PaperUi.tape(c, p, path, d, r.right - 8 * d, r.top + 2 * d, 40 * d, 14 * d, 30, tapes[3]);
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

    /**
     * 접힌 땅: 아코디언처럼 접힌 종이 묶음. t(0~1)가 오르면 주름이 펴지며 옆으로 넓어지고 흐려져 아래 장소가 드러난다.
     * 접혀 있을 때는 가운데 동그란 딱지에 필요한 조각(가진 조각/필요 조각)을 보여 준다
     */
    static void folded(Canvas c, Paint p, RectF r, float d, float t, int cost, int have, int panels) {
        float e = (float) (1 - Math.pow(1 - t, 3));
        float w = r.width(), h = r.height();
        float fw = w * (0.40f + 0.55f * e), fh = h * (0.62f + 0.12f * e);
        float cx = r.centerX(), top = r.top + h * 0.10f;
        float left = cx - fw / 2, pw = fw / panels;
        float fade = t < 0.6f ? 1f : Math.max(0, 1 - (t - 0.6f) / 0.4f);
        int a = (int) (255 * fade);
        if (a <= 0) return;
        float zig = 5 * d * (1 - e);
        // 그림자
        p.setStyle(Paint.Style.FILL);
        p.setColor(((int) (0x30 * fade) << 24) | 0x1B2A3A);
        c.drawRect(left + 2 * d, top + 4 * d, left + fw + 2 * d, top + fh + 4 * d, p);
        for (int k = 0; k < panels; k++) {
            float x0 = left + pw * k, x1 = x0 + pw;
            boolean lit = k % 2 == 0;
            Path s = new Path();
            // 접힌 산·골이 위아래로 살짝 어긋나 보이게
            float y0 = top + (lit ? 0 : zig), y1 = top + fh - (lit ? 0 : zig);
            s.moveTo(x0, y0);
            s.lineTo(x1, top + (lit ? zig : 0));
            s.lineTo(x1, top + fh - (lit ? zig : 0));
            s.lineTo(x0, y1);
            s.close();
            p.setShader(new LinearGradient(x0, 0, x1, 0, lit ? 0xFFF8EEDA : 0xFFE3D5B8, lit ? 0xFFEADCC0 : 0xFFD4C3A2, Shader.TileMode.CLAMP));
            p.setAlpha(a);
            c.drawPath(s, p);
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(0.8f * d);
            p.setColor((a * 0x40 / 255 << 24) | 0x5B4B3A);
            c.drawLine(x1, top + (lit ? zig : 0), x1, top + fh - (lit ? zig : 0), p);
            p.setStyle(Paint.Style.FILL);
        }
        // 접힌 종이 위 희미한 지도 무늬(펼치면 이어질 길)
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.4f * d);
        p.setColor((a * 0x55 / 255 << 24) | 0xB0805A);
        p.setPathEffect(new DashPathEffect(new float[]{2 * d, 5 * d}, 0));
        c.drawLine(left + 6 * d, top + fh * 0.72f, left + fw - 6 * d, top + fh * 0.62f, p);
        p.setPathEffect(null);
        p.setStyle(Paint.Style.FILL);
        // 묶은 끈(접혀 있을 때만)
        if (t <= 0) {
            p.setColor(0xCCE0566F);
            c.drawRect(left - 2 * d, top + fh * 0.30f, left + fw + 2 * d, top + fh * 0.30f + 3 * d, p);
            float R = Math.min(fw, fh) * 0.30f, by = top + fh * 0.58f;
            p.setColor(0x33000000);
            c.drawCircle(cx + d, by + 2 * d, R, p);
            boolean ok = have >= cost;
            p.setColor(ok ? 0xFFFFE08A : 0xFFFFFBF2);
            c.drawCircle(cx, by, R, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(d);
            p.setColor(0x88B0805A);
            p.setPathEffect(new DashPathEffect(new float[]{3 * d, 3 * d}, 0));
            c.drawCircle(cx, by, R - 3 * d, p);
            p.setPathEffect(null);
            p.setStyle(Paint.Style.FILL);
            scrapIcon(c, p, cx, by - R * 0.35f, R * 0.30f, d);
            Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
            tp.setTextAlign(Paint.Align.CENTER);
            tp.setTypeface(Font.loaded());
            tp.setTextSize(Math.min(R * 0.42f, 13 * d));
            tp.setColor(0xFF14304A);
            c.drawText(Math.min(have, cost) + "/" + cost, cx, by + R * 0.45f, tp);
        }
        // 펼치는 동안 흩날리는 작은 종이 조각
        if (t > 0 && t < 1) {
            java.util.Random g = new java.util.Random(7);
            int[] cols = {0xFFF6A6B8, 0xFF9FE3CF, 0xFFFFE08A, 0xFFB9A7E8};
            for (int k = 0; k < 16; k++) {
                float ang = g.nextFloat() * 6.283f, sp = (0.3f + g.nextFloat() * 0.7f) * Math.max(w, h) * 0.55f;
                float px = cx + (float) Math.cos(ang) * sp * e, py = top + fh * 0.5f + (float) Math.sin(ang) * sp * e * 0.6f + 30 * d * t * t;
                p.setColor((((int) (255 * (1 - t))) << 24) | (cols[k % 4] & 0xFFFFFF));
                c.save();
                c.rotate(ang * 57f + t * 360, px, py);
                c.drawRect(px - 3 * d, py - 2 * d, px + 3 * d, py + 2 * d, p);
                c.restore();
            }
        }
    }

    /** 펼친 접힌 땅(새 장소 터): 갓 펼친 주름 자국 종이 위에 싹 두 개와 "곧" 팻말 */
    static void openLand(Canvas c, Paint p, RectF r, float d) {
        float w = r.width(), h = r.height();
        RectF in = new RectF(r.left + w * 0.08f, r.top + h * 0.12f, r.right - w * 0.08f, r.bottom - h * 0.26f);
        Path s = new Path();
        s.addRoundRect(in, 3 * d, 3 * d, Path.Direction.CW);
        layer(c, p, s, 0xFFF5ECD8, d);
        // 펼친 주름 자국
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(0.8f * d);
        for (int k = 1; k < 4; k++) {
            float x = in.left + in.width() * k / 4f;
            p.setColor(0x285B4B3A);
            c.drawLine(x, in.top, x, in.bottom, p);
            p.setColor(0x66FFFFFF);
            c.drawLine(x + d, in.top, x + d, in.bottom, p);
        }
        p.setStyle(Paint.Style.FILL);
        // 풀밭 띠
        Path g = new Path();
        g.moveTo(in.left, in.bottom - in.height() * 0.28f);
        g.quadTo(in.centerX(), in.bottom - in.height() * 0.45f, in.right, in.bottom - in.height() * 0.30f);
        g.lineTo(in.right, in.bottom);
        g.lineTo(in.left, in.bottom);
        g.close();
        layer(c, p, g, 0xFFD3E9C9, d);
        // 싹 두 개
        p.setStrokeCap(Paint.Cap.ROUND);
        float[] xs = {0.30f, 0.44f};
        for (float fx : xs) {
            float x = in.left + in.width() * fx, y = in.bottom - in.height() * 0.30f;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.6f * d);
            p.setColor(0xFF8CC49A);
            c.drawLine(x, y, x, y - 9 * d, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFFA8D8A0);
            c.drawOval(x - 6 * d, y - 13 * d, x, y - 8 * d, p);
            c.drawOval(x, y - 14 * d, x + 6 * d, y - 9 * d, p);
        }
        p.setStrokeCap(Paint.Cap.BUTT);
        // 팻말
        float px = in.left + in.width() * 0.70f, py = in.bottom - in.height() * 0.32f;
        p.setColor(0xFFB0805A);
        c.drawRect(px - 1.2f * d, py - 18 * d, px + 1.2f * d, py, p);
        RectF sign = new RectF(px - 15 * d, py - 30 * d, px + 15 * d, py - 15 * d);
        p.setColor(0x33000000);
        c.drawRoundRect(sign.left + d, sign.top + 2 * d, sign.right + d, sign.bottom + 2 * d, 2 * d, 2 * d, p);
        p.setColor(0xFFFFFBF2);
        c.drawRoundRect(sign, 2 * d, 2 * d, p);
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTextAlign(Paint.Align.CENTER);
        tp.setTypeface(Font.loaded());
        tp.setTextSize(9.5f * d);
        tp.setColor(0xFFC2546E);
        c.drawText("곧 와요", sign.centerX(), sign.centerY() + 3.3f * d, tp);
    }

    // ───────── 풀단지 가게 꾸미기 그림(가게 아이콘도 같이 쓴다)

    /** 스티커 한 장: 흰 테두리(오려 낸 스티커 여백) + 모양. kind = PieceShop.ST_* */
    static void sticker(Canvas c, Paint p, int kind, int col, float x, float y, float R, float d) {
        Path s = new Path();
        switch (kind) {
            case PieceShop.ST_SHELL: {
                s.moveTo(x, y + R * 0.8f);
                s.lineTo(x - R * 0.95f, y - R * 0.1f);
                s.quadTo(x - R * 0.7f, y - R, x, y - R);
                s.quadTo(x + R * 0.7f, y - R, x + R * 0.95f, y - R * 0.1f);
                s.close();
                break;
            }
            case PieceShop.ST_STAR: {
                for (int k = 0; k < 10; k++) {
                    double a = Math.PI * k / 5 - Math.PI / 2;
                    float rr = k % 2 == 0 ? R : R * 0.45f;
                    float px = x + (float) Math.cos(a) * rr, py = y + (float) Math.sin(a) * rr;
                    if (k == 0) s.moveTo(px, py); else s.lineTo(px, py);
                }
                s.close();
                break;
            }
            case PieceShop.ST_CLOUD: {
                s.addCircle(x - R * 0.45f, y + R * 0.1f, R * 0.45f, Path.Direction.CW);
                s.addCircle(x + R * 0.1f, y - R * 0.2f, R * 0.6f, Path.Direction.CW);
                s.addCircle(x + R * 0.6f, y + R * 0.15f, R * 0.4f, Path.Direction.CW);
                s.addRect(x - R * 0.45f, y + R * 0.1f, x + R * 0.6f, y + R * 0.55f, Path.Direction.CW);
                break;
            }
            default: {
                for (int k = 0; k < 4; k++) {
                    double a = Math.PI / 2 * k + Math.PI / 4;
                    s.addCircle(x + (float) Math.cos(a) * R * 0.42f, y + (float) Math.sin(a) * R * 0.42f, R * 0.42f, Path.Direction.CW);
                }
            }
        }
        // 흰 여백: 같은 모양을 굵은 흰 선으로 먼저
        c.save();
        c.translate(1.2f * d, 2 * d);
        p.setStyle(Paint.Style.FILL_AND_STROKE);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeWidth(4.5f * d);
        p.setColor(0x33000000);
        c.drawPath(s, p);
        c.restore();
        p.setColor(0xFFFFFFFF);
        c.drawPath(s, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(kind == PieceShop.ST_CLOUD ? 0xFFEAF4FB : col);
        c.drawPath(s, p);
        p.setStrokeWidth(1);
        if (kind == PieceShop.ST_SHELL) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.1f * d);
            p.setColor(0x88E0566F);
            for (int k = -1; k <= 1; k++) c.drawLine(x, y + R * 0.7f, x + k * R * 0.55f, y - R * 0.75f, p);
            p.setStyle(Paint.Style.FILL);
        } else if (kind == PieceShop.ST_CLOVER) {
            p.setColor(0xFF6FB07E);
            c.drawRect(x - 0.8f * d, y, x + 0.8f * d, y + R * 1.05f, p);
        }
    }

    /** 옛 벽지 테두리: r 둘레를 분홍 꽃무늬 띠로 두른다(벽지 골목에서 벗겨 낸 옛 무늬). col = [바탕, 점] */
    static void frameStrip(Canvas c, Paint p, RectF r, int[] col, float d) {
        float t = 7 * d;
        c.save();
        Path outer = new Path();
        outer.addRoundRect(r, 6 * d, 6 * d, Path.Direction.CW);
        c.clipPath(outer);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(t * 2);
        p.setColor(col[0]);
        c.drawRoundRect(r, 6 * d, 6 * d, p);
        p.setStyle(Paint.Style.FILL);
        float step = 9 * d;
        for (float x = r.left + step / 2; x < r.right; x += step) {
            dot(c, p, x, r.top + t / 2, col[1], d);
            dot(c, p, x, r.bottom - t / 2, col[1], d);
        }
        for (float y = r.top + step * 1.5f; y < r.bottom - step; y += step) {
            dot(c, p, r.left + t / 2, y, col[1], d);
            dot(c, p, r.right - t / 2, y, col[1], d);
        }
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(0.8f * d);
        p.setColor(0x33000000);
        c.drawRoundRect(r.left + t, r.top + t, r.right - t, r.bottom - t, 3 * d, 3 * d, p);
        p.setStyle(Paint.Style.FILL);
        c.restore();
    }

    private static void dot(Canvas c, Paint p, float x, float y, int col, float d) {
        p.setColor(0xFFFFFFFF);
        c.drawCircle(x, y, 1.9f * d, p);
        p.setColor(col);
        c.drawCircle(x, y, 0.9f * d, p);
    }
}
