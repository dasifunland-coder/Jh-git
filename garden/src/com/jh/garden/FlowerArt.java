package com.jh.garden;

import com.jh.paperkit.PaperKit;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/**
 * 꽃 한 송이를 유전자로 그린다(오린 색종이, 그림 파일 없음).
 * 줄기(종이 띠) + 잎(접힘선 있는 잎 모양 종이) + 꽃잎(가운데 접힘선: 한쪽 밝고 한쪽 어두움) + 가운데 동그라미.
 * 피어날 때는 꽃잎이 종이 접기를 펴듯 가운데부터 한 장씩 펼쳐진다(접힌 폭 → 다 편 폭).
 * 매 프레임 할당 없음(Path 하나를 돌려 씀).
 */
final class FlowerArt {
    /** Gene.COLORS 순서의 꽃잎 색 */
    static final int[] PETAL = {0xFFF6A6B8, 0xFFFFC09A, 0xFFFFE08A, 0xFFC8E6A0, 0xFFA8D4F0, 0xFFC5B0EE,
            0xFFF28B82, 0xFFFFFBF2, 0xFFFFCBB5, 0xFFDCC6F2, 0xFFA8E6CF, 0xFFFFF0B3};
    static final int[] CENTER = {0xFFF3C766, 0xFFE58F5A, 0xFFFFF4DE, 0xFF8A6A4A, 0xFFE58FA6, 0xFF9FD8BE, 0xFFB9A7E8, 0xFFFFE08A};
    static final int STEM = 0xFF8CC49A, LEAF = 0xFF9FD3A0, LEAF_DARK = 0xFF7DB88A;

    private final Paint p;
    private final Path path = new Path();
    private final float d;

    FlowerArt(Paint p, float d) {
        this.p = p;
        this.d = d;
    }

    /** 다 자랐을 때 꽃 키(줄기 길이, px) */
    float fullHeight(Garden.Gene g, float unit) { return unit * (0.55f + 0.15f * g.height()); }

    /**
     * (x, ground)에서 위로 꽃 하나. unit = 화면 크기 기준 길이(높이 0.3배쯤), sway = 바람 흔들림(-1~1),
     * night = 밤 어둡게(0~1), pop = 막 핀 순간 통통 튀는 정도(0~1)
     */
    void draw(Canvas c, Garden.Flower f, float x, float ground, float unit, float sway, float night, float pop) {
        Garden.Gene g = f.gene;
        float grow = (float) f.grow;
        float stemK = Math.min(1, grow / 0.6f);
        float H = fullHeight(g, unit) * (0.12f + 0.88f * stemK);
        float tipX = x + sway * H * 0.08f, tipY = ground - H;
        // 줄기: 살짝 휜 종이 띠(그림자 + 면)
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(Math.max(2, (2.6f + g.size() * 0.5f) * d));
        path.reset();
        path.moveTo(x, ground);
        path.quadTo(x + sway * H * 0.02f + H * 0.05f, ground - H * 0.5f, tipX, tipY);
        p.setColor(0x22000000);
        c.save();
        c.translate(1.2f * d, 2f * d);
        c.drawPath(path, p);
        c.restore();
        p.setColor(dim(STEM, night));
        c.drawPath(path, p);
        p.setStyle(Paint.Style.FILL);
        p.setStrokeCap(Paint.Cap.BUTT);
        // 잎: 줄기 아래쪽에 하나나 둘
        float lk = Math.min(1, grow / 0.25f);
        float lsz = unit * 0.14f * (0.4f + 0.6f * lk);
        leaf(c, x + H * 0.02f, ground - H * 0.28f, lsz, -38 + sway * 6, night);
        if (g.twoLeaves() || grow < 0.25f) leaf(c, x + H * 0.03f, ground - H * 0.42f, lsz * 0.85f, 200 + sway * 6, night);
        if (grow < 0.25f) return;
        float R = unit * (0.12f + 0.035f * g.size()) * (1 + 0.12f * pop);
        int col = dim(PETAL[g.color()], night);
        if (grow < 0.6f) {
            bud(c, tipX, tipY, R * (0.45f + 0.5f * (grow - 0.25f) / 0.35f), col, sway);
            return;
        }
        float open = Math.min(1, (grow - 0.6f) / 0.4f);
        bloom(c, g, tipX, tipY, R, open, col, sway, night);
    }

    private void leaf(Canvas c, float x, float y, float L, float deg, float night) {
        c.save();
        c.translate(x, y);
        c.rotate(deg);
        path.reset();
        path.moveTo(0, 0);
        path.quadTo(L * 0.5f, -L * 0.42f, L, 0);
        path.quadTo(L * 0.5f, L * 0.42f, 0, 0);
        path.close();
        p.setColor(0x26000000);
        c.save();
        c.translate(0.8f * d, 1.8f * d);
        c.drawPath(path, p);
        c.restore();
        p.setColor(dim(LEAF, night));
        c.drawPath(path, p);
        // 접힘선 아래쪽 반은 조금 어둡게
        c.save();
        c.clipRect(0, 0, L, L);
        p.setColor(dim(LEAF_DARK, night));
        c.drawPath(path, p);
        c.restore();
        c.restore();
    }

    private void bud(Canvas c, float x, float y, float r, int col, float sway) {
        c.save();
        c.translate(x, y);
        c.rotate(sway * 6);
        path.reset();
        path.moveTo(0, r * 0.5f);
        path.cubicTo(-r * 0.9f, 0, -r * 0.3f, -r * 1.1f, 0, -r * 1.3f);
        path.cubicTo(r * 0.3f, -r * 1.1f, r * 0.9f, 0, 0, r * 0.5f);
        path.close();
        p.setColor(0x26000000);
        c.save();
        c.translate(d, 2 * d);
        c.drawPath(path, p);
        c.restore();
        p.setColor(col);
        c.drawPath(path, p);
        c.save();
        c.clipRect(0, -r * 2, r * 2, r);
        p.setColor(PaperKit.shade(col, 0.88f));
        c.drawPath(path, p);
        c.restore();
        // 꽃받침
        p.setColor(STEM);
        c.drawOval(-r * 0.45f, r * 0.2f, r * 0.45f, r * 0.65f, p);
        c.restore();
    }

    private void bloom(Canvas c, Garden.Gene g, float x, float y, float R, float open, int col, float sway, float night) {
        int n = g.petals();
        c.save();
        c.translate(x, y);
        c.rotate(sway * 5);
        // 접힌 종이처럼: 꽃잎 폭(fold)이 0.15 → 1로 펴지고, 꽃잎이 한 장씩 차례로 펼쳐짐
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < n; i++) {
                float k = Math.max(0, Math.min(1, open * 1.6f - i * 0.6f / n));
                float fold = 0.15f + 0.85f * k;
                float len = R * (0.55f + 0.45f * Math.max(open, 0.3f));
                float ang = 360f * i / n - 90 + (1 - k) * 20;
                c.save();
                c.rotate(ang);
                petal(g.shape(), len, len * 0.42f * fold * (4.5f / Math.max(4.5f, n * 0.75f) + 0.25f));
                if (pass == 0) {
                    p.setColor(0x24000000);
                    c.translate(0.8f * d, 1.8f * d);
                    c.drawPath(path, p);
                } else {
                    p.setColor(col);
                    c.drawPath(path, p);
                    // 가운데 접힘선: 한쪽 반을 살짝 어둡게
                    c.save();
                    c.clipRect(0, 0, len * 1.2f, len);
                    p.setColor(PaperKit.shade(col, 0.9f));
                    c.drawPath(path, p);
                    c.restore();
                    pattern(c, g.pattern(), len, col);
                }
                c.restore();
            }
        }
        // 가운데
        float cr = R * 0.24f * (0.6f + 0.4f * open);
        p.setColor(0x30000000);
        c.drawCircle(0.6f * d, 1.4f * d, cr, p);
        p.setColor(dim(CENTER[g.center()], night));
        c.drawCircle(0, 0, cr, p);
        p.setColor(0x33FFFFFF);
        c.drawCircle(-cr * 0.3f, -cr * 0.3f, cr * 0.45f, p);
        c.restore();
    }

    /** 꽃잎 하나를 (0,0)에서 +x 쪽으로. 모양 0 동글 · 1 별(뾰족) · 2 하트(끝 오목) · 3 프릴(물결) */
    private void petal(int shape, float L, float W) {
        path.reset();
        path.moveTo(0, 0);
        switch (shape) {
            case 1:
                path.quadTo(L * 0.45f, -W * 1.1f, L, 0);
                path.quadTo(L * 0.45f, W * 1.1f, 0, 0);
                break;
            case 2:
                path.cubicTo(L * 0.3f, -W * 1.2f, L * 1.05f, -W * 1.1f, L * 0.9f, -W * 0.15f);
                path.lineTo(L * 0.78f, 0);
                path.lineTo(L * 0.9f, W * 0.15f);
                path.cubicTo(L * 1.05f, W * 1.1f, L * 0.3f, W * 1.2f, 0, 0);
                break;
            case 3:
                path.cubicTo(L * 0.3f, -W * 1.1f, L * 0.75f, -W * 1.1f, L * 0.85f, -W * 0.6f);
                path.quadTo(L * 1.02f, -W * 0.3f, L * 0.92f, 0);
                path.quadTo(L * 1.02f, W * 0.3f, L * 0.85f, W * 0.6f);
                path.cubicTo(L * 0.75f, W * 1.1f, L * 0.3f, W * 1.1f, 0, 0);
                break;
            default:
                path.cubicTo(L * 0.25f, -W * 1.15f, L * 1.05f, -W * 1.0f, L, 0);
                path.cubicTo(L * 1.05f, W * 1.0f, L * 0.25f, W * 1.15f, 0, 0);
                break;
        }
        path.close();
    }

    private void pattern(Canvas canvas, int kind, float L, int col) {
        if (kind == 0) return;
        int dark = PaperKit.shade(col, 0.72f);
        if (kind == 1) {
            p.setColor(PaperKit.alpha(dark, 150));
            canvas.drawRect(L * 0.18f, -0.9f * d, L * 0.82f, 0.9f * d, p);
        } else if (kind == 2) {
            p.setColor(PaperKit.alpha(dark, 170));
            canvas.drawCircle(L * 0.6f, 0, Math.max(1.2f * d, L * 0.07f), p);
        } else {
            canvas.save();
            canvas.clipPath(path);
            p.setColor(PaperKit.alpha(PaperKit.mix(col, 0xFFFFFFFF, 0.55f), 230));
            canvas.drawCircle(L * 1.05f, 0, L * 0.32f, p);
            canvas.restore();
        }
    }

    /** 밤엔 남색으로 어둡게 */
    static int dim(int col, float night) {
        return night <= 0 ? col : PaperKit.mix(col, PaperKit.mix(col, 0xFF2A3358, 0.6f), night);
    }
}
