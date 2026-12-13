package com.jh.ferry;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

import com.jh.paperkit.PaperKit;

/**
 * 종이배 그림(코드로만). 유전자 숫자 하나만 보고 그린다: 뱃머리·돛·깃발·무늬·색·크기.
 * 접힘선이 보이는 종이배: 위 밝은 면 · 아래 그림자 면 · 흰 단면, 물에 닿는 곳은 살짝 번짐.
 * 매 프레임 그리므로 할당 없음(Path·Paint·RectF는 들고 다님).
 */
final class BoatArt {
    /** 유전자 색 12가지(이름은 Ferry.Gene.COLORS) */
    static final int[] COLORS = {0xFF9FD3F0, 0xFFF6B7C4, 0xFFF8E38C, 0xFFA8E3CB, 0xFFF8C49A, 0xFFCDB8F0,
            0xFFFBF7EE, 0xFFF9CDBA, 0xFFC5E59A, 0xFF7F95D2, 0xFFF08A7A, 0xFFE8C268};
    static final float[] SIZE = {0.78f, 1f, 1.3f};

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path hull = new Path(), path = new Path();
    private final RectF r = new RectF();
    final float d;

    BoatArt(float d) { this.d = d; p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND); }

    static int color(Ferry.Gene g) { return PaperKit.dream(COLORS[g.color()], 1); }

    /** 배 반 길이(px). 레인 크기 k를 곱해 쓴다 */
    float half(Ferry.Gene g, float k) { return 28 * d * SIZE[g.size()] * k; }

    /**
     * (cx, wy) = 물 위 가운데, k = 크기 배율, dir = -1 왼쪽으로 감(뱃머리 왼쪽) · 1 오른쪽,
     * t = 시간(출렁임), sailOpen = 순풍(돛 활짝 0~1), lamp = 밤 종이 등, water = 물 색(번짐), gift = 금색 띠
     */
    void draw(Canvas c, Ferry.Gene g, float cx, float wy, float k, int dir, double t, float sailOpen, boolean lamp, int water, boolean gift) {
        float u = 28 * d * SIZE[g.size()] * k / 28f;   // 1 = 28dp 반 길이 기준 단위(px/단위)
        int col = color(g);
        float bob = (float) Math.sin(t * 1.7 + g.v * 0.37) * 1.4f * d * k;
        float tilt = (float) Math.sin(t * 1.1 + g.v * 0.21) * 2.5f;
        c.save();
        c.translate(cx, wy + bob);
        c.rotate(tilt);
        c.scale(dir < 0 ? u : -u, u);   // 이제 단위 좌표: 뱃머리가 -x, 물선 y=0, 위가 -y

        // 그림자(물에 비친 진한 자국)
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x22061224);
        r.set(-26, 1, 26, 7);
        c.drawOval(r, p);

        // 돛·깃발(배 뒤에 꽂힌 돛대)
        drawSail(c, g, col, sailOpen, t);

        // 선체
        hullPath(g.bow());
        // 흰 단면(위 가장자리 두께)
        c.save();
        c.translate(0, -1.4f);
        p.setColor(PaperKit.mix(PaperKit.shade(col, 1.45f), 0xFFFFFBF2, 0.6f));
        c.drawPath(hull, p);
        c.restore();
        // 아래 그림자 면
        p.setColor(PaperKit.shade(col, 0.82f));
        c.drawPath(hull, p);
        // 위 밝은 면(뱃전 접힌 띠)
        c.save();
        c.clipPath(hull);
        p.setColor(PaperKit.shade(col, 1.06f));
        c.drawRect(-40, -14, 40, -5.5f, p);
        pattern(c, g.pattern(), col);
        if (gift) {
            p.setColor(0xCCE8C268);
            c.drawRect(-40, -3.5f, 40, -1.2f, p);
        }
        c.restore();
        // 접힘선(가운데 세로 접힘 + 뱃전 접힘)
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(0.7f);
        p.setColor(PaperKit.alpha(PaperKit.shade(col, 0.6f), 0.45f));
        c.drawLine(0, -13, 0, 4, p);
        c.drawLine(-20, -5.5f, 20, -5.5f, p);
        p.setColor(PaperKit.alpha(0xFFFFFFFF, 0.6f));
        c.drawLine(-18, -13.3f, 18, -13.3f, p);
        p.setStyle(Paint.Style.FILL);
        if (g.bow() == 3) duckHead(c, col);

        // 물에 닿는 곳 번짐(물 색 반투명 띠 + 작은 물결)
        p.setColor(PaperKit.alpha(water, 0.55f));
        r.set(-27, 1.5f, 27, 6.5f);
        c.drawOval(r, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(0.9f);
        p.setColor(0x88FFFFFF);
        float wv = (float) ((t * 0.8) % 1);
        c.drawLine(-30 - 6 * wv, 3, -24 - 6 * wv, 3, p);
        c.drawLine(24 + 8 * wv, 4, 32 + 8 * wv, 4, p);
        p.setStyle(Paint.Style.FILL);

        if (lamp) {
            // 고물(뒤) 작은 종이 등
            float lx = 19, ly = -20;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(0.8f);
            p.setColor(0xFF8A6A4A);
            c.drawLine(17, -12, lx, ly - 4, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0x55FFD98A);
            c.drawCircle(lx, ly, 7, p);
            p.setColor(0xFFFFE7A8);
            r.set(lx - 2.6f, ly - 3.2f, lx + 2.6f, ly + 3.2f);
            c.drawOval(r, p);
        }
        c.restore();
    }

    /** 선체 모양(뱃머리 -x). 위 y=-13.5, 물선 y≈0, 바닥 y=4 */
    private void hullPath(int bow) {
        hull.rewind();
        float top = -13.5f;
        switch (bow) {
            case 0:   // 뾰족: 위가 앞으로 길게 뻗음
                hull.moveTo(-30, top - 2);
                hull.lineTo(24, top);
                hull.lineTo(16, 4);
                hull.lineTo(-15, 4);
                break;
            case 1:   // 둥근
                hull.moveTo(-22, top);
                hull.lineTo(24, top);
                hull.lineTo(16, 4);
                hull.lineTo(-13, 4);
                hull.cubicTo(-22, 3, -27, -6, -22, top);
                break;
            case 2:   // 두 갈래
                hull.moveTo(-29, top - 2);
                hull.lineTo(-20, top + 1.5f);
                hull.lineTo(-28, -5);
                hull.lineTo(-20, -4);
                hull.lineTo(-14, 4);
                hull.lineTo(16, 4);
                hull.lineTo(24, top);
                hull.lineTo(-18, top);
                break;
            default:  // 오리 머리: 앞이 둥글게 올라감(머리는 따로)
                hull.moveTo(-20, top);
                hull.lineTo(24, top);
                hull.lineTo(16, 4);
                hull.lineTo(-12, 4);
                hull.quadTo(-24, 2, -20, top);
                break;
        }
        hull.close();
    }

    private void duckHead(Canvas c, int col) {
        path.rewind();
        path.moveTo(-17, -12);
        path.quadTo(-24, -18, -21, -24);
        path.quadTo(-17, -29, -13, -24);
        path.quadTo(-12, -18, -11, -13);
        path.close();
        p.setColor(PaperKit.shade(col, 1.1f));
        c.drawPath(path, p);
        p.setColor(0xFFF2B35A);
        path.rewind();
        path.moveTo(-21.5f, -23);
        path.lineTo(-27, -21.5f);
        path.lineTo(-21, -20.5f);
        path.close();
        c.drawPath(path, p);
        p.setColor(0xFF4A3B33);
        c.drawCircle(-18.5f, -24, 0.9f, p);
    }

    private void pattern(Canvas c, int pat, int col) {
        int ink = PaperKit.alpha(PaperKit.shade(col, 0.62f), 0.55f), light = PaperKit.alpha(0xFFFFFFFF, 0.55f);
        switch (pat) {
            case 1:   // 줄
                p.setColor(light);
                for (int i = 0; i < 3; i++) c.drawRect(-40, -4 + i * 2.6f, 40, -3 + i * 2.6f, p);
                break;
            case 2:   // 점
                p.setColor(light);
                for (int i = -4; i <= 4; i++) c.drawCircle(i * 5.5f + (i % 2 == 0 ? 0 : 1.5f), i % 2 == 0 ? -1.5f : 1.8f, 1.2f, p);
                break;
            case 3:   // 체크
                p.setColor(ink);
                for (int i = -8; i <= 8; i++) for (int j = 0; j < 3; j++) if ((i + j) % 2 == 0) c.drawRect(i * 3, -5 + j * 3, i * 3 + 3, -2 + j * 3, p);
                break;
            case 4:   // 물결
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(0.9f);
                p.setColor(light);
                for (int j = 0; j < 2; j++) {
                    path.rewind();
                    path.moveTo(-30, -2 + j * 3.5f);
                    for (int i = 0; i < 8; i++) path.rQuadTo(2, -1.6f, 4, 0);
                    for (int i = 0; i < 8; i++) path.rQuadTo(2, 1.6f, 4, 0);
                    c.drawPath(path, p);
                }
                p.setStyle(Paint.Style.FILL);
                break;
            case 5:   // 별 조각
                p.setColor(0xDDFFF1B0);
                for (int i = -2; i <= 2; i++) star(c, i * 9 + 2, i % 2 == 0 ? -1 : 1.5f, 2.2f);
                break;
            default: break;
        }
    }

    private void drawSail(Canvas c, Ferry.Gene g, int col, float open, double t) {
        int sail = g.sail();
        int paper = PaperKit.mix(0xFFFFFBF2, col, 0.18f), shadow = PaperKit.shade(paper, 0.88f);
        float flap = (float) Math.sin(t * 3 + g.v) * 0.8f;
        float puff = 1 + 0.18f * open;
        float mastTop = -44;
        if (sail == 0) {
            // 돛 없는 배: 종이배 가운데 접힌 세모(고전 종이배)
            path.rewind();
            path.moveTo(-10, -13);
            path.lineTo(0, -31);
            path.lineTo(10, -13);
            path.close();
            p.setColor(PaperKit.shade(col, 0.92f));
            c.drawPath(path, p);
            path.rewind();
            path.moveTo(0, -31);
            path.lineTo(10, -13);
            path.lineTo(0, -13);
            path.close();
            p.setColor(PaperKit.shade(col, 0.78f));
            c.drawPath(path, p);
            mastTop = -31;
        } else {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.2f);
            p.setColor(0xFF9C7B5B);
            c.drawLine(2, -12, 2, mastTop, p);
            p.setStyle(Paint.Style.FILL);
            path.rewind();
            switch (sail) {
                case 1:   // 삼각
                    path.moveTo(1, mastTop + 2);
                    path.quadTo(-14 * puff + flap, -28, -15 * puff, -15);
                    path.lineTo(1, -15);
                    path.close();
                    sheet(c, paper, shadow);
                    break;
                case 2:   // 네모
                    path.moveTo(-14 * puff, mastTop + 6);
                    path.lineTo(14, mastTop + 6);
                    path.quadTo(16 + 4 * open + flap, -27, 13, -17);
                    path.lineTo(-13 * puff, -17);
                    path.quadTo(-15 * puff - 4 * open, -27, -14 * puff, mastTop + 6);
                    path.close();
                    sheet(c, paper, shadow);
                    break;
                case 3:   // 두 장
                    path.moveTo(1, mastTop + 2);
                    path.quadTo(-10 * puff + flap, -30, -12 * puff, -16);
                    path.lineTo(1, -16);
                    path.close();
                    sheet(c, paper, shadow);
                    path.rewind();
                    path.moveTo(3, mastTop + 8);
                    path.quadTo(13 * puff, -28, 14 * puff, -16);
                    path.lineTo(3, -16);
                    path.close();
                    sheet(c, PaperKit.mix(paper, col, 0.35f), shadow);
                    break;
                default:  // 학 날개: 양쪽으로 올라간 날개 두 장
                    for (int s = -1; s <= 1; s += 2) {
                        path.rewind();
                        path.moveTo(2, -18);
                        path.quadTo(2 + s * 10 * puff, -40 - 4 * open, 2 + s * 20 * puff, mastTop - 2 + flap * s);
                        path.quadTo(2 + s * 12 * puff, -28, 2 + s * 4, -15);
                        path.close();
                        sheet(c, s < 0 ? paper : PaperKit.shade(paper, 0.93f), shadow);
                    }
                    break;
            }
        }
        int flag = g.flag();
        if (flag > 0) {
            float fx = sail == 0 ? 0 : 2, fy = mastTop;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1);
            p.setColor(0xFF9C7B5B);
            c.drawLine(fx, fy, fx, fy - 7, p);
            p.setStyle(Paint.Style.FILL);
            int fc = PaperKit.dream(0xFFF08A7A, 1);
            float wave = (float) Math.sin(t * 4 + g.v) * 1.2f;
            path.rewind();
            if (flag == 1) {
                path.moveTo(fx, fy - 7);
                path.lineTo(fx + 9, fy - 5 + wave);
                path.lineTo(fx, fy - 2.5f);
                path.close();
                p.setColor(fc);
                c.drawPath(path, p);
            } else if (flag == 2) {
                path.moveTo(fx, fy - 7);
                path.lineTo(fx + 10, fy - 7 + wave);
                path.lineTo(fx + 6.5f, fy - 4.8f + wave);
                path.lineTo(fx + 10, fy - 2.5f + wave);
                path.lineTo(fx, fy - 2.5f);
                path.close();
                p.setColor(PaperKit.dream(0xFF7F95D2, 1));
                c.drawPath(path, p);
            } else {
                p.setColor(PaperKit.dream(0xFFF8E38C, 1));
                c.drawRect(fx, fy - 7, fx + 9, fy - 2 + wave * 0.3f, p);
                p.setColor(0xFFF08A7A);
                star(c, fx + 4.5f, fy - 4.5f, 1.8f);
            }
        }
    }

    /** 돛 한 장: 그림자 면 + 종이 면 + 흰 테두리(단면) */
    private void sheet(Canvas c, int paper, int shadow) {
        c.save();
        c.translate(1.2f, 1.2f);
        p.setColor(0x1A061224);
        c.drawPath(path, p);
        c.restore();
        p.setColor(paper);
        c.drawPath(path, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(0.7f);
        p.setColor(shadow);
        c.drawPath(path, p);
        p.setStyle(Paint.Style.FILL);
    }

    private void star(Canvas c, float x, float y, float s) {
        path.rewind();
        for (int i = 0; i < 10; i++) {
            double a = -Math.PI / 2 + i * Math.PI / 5;
            float rr = i % 2 == 0 ? s : s * 0.45f;
            float px = x + (float) Math.cos(a) * rr, py = y + (float) Math.sin(a) * rr;
            if (i == 0) path.moveTo(px, py); else path.lineTo(px, py);
        }
        path.close();
        c.drawPath(path, p);
    }

    /** 접기 판 위 접는 중인 배: 0~0.5 네모 종이에 접힘선이 늘고, 0.5~1 배 모양으로 솟는다 */
    void folding(Canvas c, Ferry.Gene g, float cx, float cy, float k, double fold, double t, int water) {
        int col = color(g);
        if (fold >= 0.5) {
            float s = (float) (0.55 + 0.45 * (fold - 0.5) / 0.5);
            draw(c, g, cx, cy, k * 0.62f * s, -1, fold >= 1 ? t : 0, 0, false, PaperKit.alpha(water, 0), false);
            return;
        }
        float u = 14 * d * k;
        c.save();
        c.translate(cx, cy - u * 0.25f);
        c.rotate(-8 + (float) fold * 30);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x22061224);
        c.drawRect(-u + 1.5f * d, -u * 0.7f + 1.5f * d, u + 1.5f * d, u * 0.7f + 1.5f * d, p);
        p.setColor(PaperKit.shade(col, 1.04f));
        c.drawRect(-u, -u * 0.7f, u, u * 0.7f, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1, 0.8f * d));
        p.setColor(PaperKit.alpha(PaperKit.shade(col, 0.6f), 0.5f));
        int lines = 1 + (int) (fold * 8);
        if (lines >= 1) c.drawLine(0, -u * 0.7f, 0, u * 0.7f, p);
        if (lines >= 2) c.drawLine(-u, 0, u, 0, p);
        if (lines >= 3) c.drawLine(-u, -u * 0.7f, 0, 0, p);
        if (lines >= 4) c.drawLine(u, -u * 0.7f, 0, 0, p);
        p.setStyle(Paint.Style.FILL);
        c.restore();
    }
}
