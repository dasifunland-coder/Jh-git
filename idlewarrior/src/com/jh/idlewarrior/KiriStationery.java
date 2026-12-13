package com.jh.idlewarrior;

import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

/**
 * 리뉴얼 장비 = 문방구(코드 종이 그림). 번호는 Items.WEAPON·ARMOR·CHARM과 같다.
 * 무기 0 나무 자 · 1 연필 · 2 붓 · 3 가위 · 4 크레파스 · 5 지우개 방망이 · 6 컴퍼스 · 7 깃펜
 * 방어구 0 신문지 투구 · 1 골판지 갑옷 · 2 단추 방패 · 3 지도 망토 · 4 색종이 장화 · 5 종이컵 투구 · 6 봉투 조끼 · 7 리본 장갑
 * 장신구 0 클립 · 1 압정 · 2 스티커 · 3 단추 · 4 고무줄 팔찌 · 5 리본 핀 · 6 별 스티커 · 7 열쇠고리
 * 등급 줄 r(0~4: 몽당·새·반짝·무지개·금박)은 바탕 색과 반짝임으로 보인다. 좌표는 64칸 판(u배).
 */
final class KiriStationery {
    private KiriStationery() {}

    static final int INK = 0xFF33325A, WOOD = 0xFFE3B67C, WOOD_DK = 0xFFB98A52, GRAPHITE = 0xFF4A4A5E, PINK = 0xFFF6B8C6, CREAM = 0xFFFFF8EC;
    /** 등급 줄 바탕 색: 크라프트·민트·하늘·라일락·금박 */
    static final int[] ROW = {0xFFE9DCC3, 0xFFBFE6CB, 0xFF8EC5F0, 0xFFB79CFF, 0xFFF0C75E};
    static final int[] RAINBOW = {0xFFFF8A78, 0xFFFFD34D, 0xFFB9E3C6, 0xFF8EC5F0, 0xFFB79CFF};

    static int row(int r) { return ROW[Math.max(0, Math.min(4, r))]; }

    private static void shine(Kiri.Sheet k, int r) {
        float u = k.u;
        if (r == 4) KiriItem.sparkle(k, 32 * u, 30 * u, 26 * u);
        else if (r == 3) {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            for (int i = 0; i < 4; i++) {
                p.setColor(RAINBOW[i] & 0xCCFFFFFF);
                k.c.drawPath(KiriHero.star((10 + i * 15) * u, (i % 2 == 0 ? 10 : 56) * u, 2.6f * u), p);
            }
        }
    }

    // ───────────────────────────── 무기

    static void weapon(Kiri.Sheet k, int r, int i) {
        float u = k.u;
        shine(k, r);
        Canvas c = k.c;
        if (i == 3 || i == 6) { centered(k, r, i); return; }
        c.save();
        c.translate(17 * u, 49 * u);
        c.rotate(45);
        stick(k, r, i, 46 * u);
        c.restore();
    }

    /** (0,0)이 쥐는 곳, 위(-y)로 len만큼 */
    static void stick(Kiri.Sheet k, int r, int i, float len) {
        float u = k.u;
        int col = row(r);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        switch (i) {
            case 0: {   // 나무 자(눈금)
                k.rrect(-6 * u, -len, 6 * u, 5 * u, 2 * u, r == 0 ? 0xFFF6D58A : col, 2.2f);
                p.setColor(0xFFB8893E);
                p.setStrokeWidth(0.8f * u);
                for (int j = 0; j * 4 * u < len; j++) k.c.drawLine(-6 * u, -j * 4 * u + 2 * u, (j % 2 == 0 ? -1 : -3.5f) * u, -j * 4 * u + 2 * u, p);
                if (r == 3) for (int j = 0; j < 5; j++) k.rrect(2 * u, -len + (4 + j * 8) * u, 5 * u, -len + (8 + j * 8) * u, 0.5f * u, RAINBOW[j], 0);
                break;
            }
            case 1: case 5: {   // 연필 · 지우개 방망이
                float body = i == 1 ? len - 9 * u : len - 14 * u;
                k.rrect(-4.5f * u, -body, 4.5f * u, 4 * u, 1 * u, r == 3 ? RAINBOW[0] : col, 2);
                k.poly(0x22000000, 0, 1.5f * u, -body, 4.5f * u, -body, 4.5f * u, 4 * u, 1.5f * u, 4 * u);
                k.rrect(-4.8f * u, 1 * u, 4.8f * u, 5 * u, 0.6f * u, 0xFFC9CED8, 1);
                k.rrect(-4.5f * u, 4.5f * u, 4.5f * u, 9 * u, 2 * u, PINK, 1);
                if (i == 1) {
                    k.poly(WOOD, 1.5f, -4.5f * u, -body, 4.5f * u, -body, 0, -len);
                    k.poly(GRAPHITE, 0, -1.6f * u, -len + 3.2f * u, 1.6f * u, -len + 3.2f * u, 0, -len);
                } else {   // 큰 지우개 머리
                    k.rrect(-9 * u, -len, 9 * u, -body + 1 * u, 3 * u, PINK, 2.5f);
                    k.rrect(-9 * u, -len + 9 * u, 9 * u, -body + 1 * u, 0, r == 0 ? 0xFF8EC5F0 : col, 0.5f);
                }
                break;
            }
            case 2: {   // 붓
                k.rrect(-2 * u, -len * 0.55f, 2 * u, 6 * u, 1.5f * u, r == 0 ? WOOD_DK : col, 2);
                k.rrect(-3 * u, -len * 0.62f, 3 * u, -len * 0.52f, 0.8f * u, 0xFFC9CED8, 1.2f);
                Path tuft = new Path();
                tuft.moveTo(-3.5f * u, -len * 0.62f);
                tuft.quadTo(-4.5f * u, -len * 0.85f, 0, -len);
                tuft.quadTo(4.5f * u, -len * 0.85f, 3.5f * u, -len * 0.62f);
                tuft.close();
                k.sheet(tuft, 0xFFF3E6CF, 1.5f);
                Path tip = new Path();
                tip.moveTo(-2 * u, -len * 0.86f);
                tip.quadTo(0, -len * 0.84f, 2 * u, -len * 0.86f);
                tip.lineTo(0, -len);
                tip.close();
                k.sheet(tip, r == 3 ? RAINBOW[4] : r == 4 ? 0xFFF0C75E : INK, 0);
                break;
            }
            case 4: {   // 크레파스
                int cc = r == 0 ? 0xFFFF8A78 : r == 3 ? RAINBOW[3] : col;
                k.rrect(-5.5f * u, -len + 9 * u, 5.5f * u, 4 * u, 2.5f * u, cc, 2.2f);
                k.rrect(-5.5f * u, -len * 0.55f, 5.5f * u, -len * 0.2f, 0, CREAM, 0.4f);
                p.setColor(0x55000000);
                p.setStrokeWidth(0.5f * u);
                k.c.drawLine(-4 * u, -len * 0.38f, 4 * u, -len * 0.38f, p);
                k.poly(Paper.shade(cc, 0.85f), 1.2f, -5.5f * u, -len + 9 * u, 5.5f * u, -len + 9 * u, 2 * u, -len, -2 * u, -len);
                break;
            }
            default: {   // 깃펜
                Path f = new Path();
                f.moveTo(0, 2 * u);
                f.cubicTo(-10 * u, -len * 0.3f, -9 * u, -len * 0.8f, 2 * u, -len);
                f.cubicTo(9 * u, -len * 0.75f, 7 * u, -len * 0.3f, 0, 2 * u);
                f.close();
                k.sheet(f, r == 0 ? CREAM : col, 2);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(0.9f * u);
                p.setColor(0x80FFFFFF);
                Path q = new Path();
                q.moveTo(0, 2 * u);
                q.quadTo(-1 * u, -len * 0.5f, 2 * u, -len);
                k.c.drawPath(q, p);
                k.poly(GRAPHITE, 1, -1.8f * u, 2 * u, 1.8f * u, 2 * u, 0, 9 * u);
                break;
            }
        }
    }

    /** 가위·컴퍼스는 판 가운데에 */
    static void centered(Kiri.Sheet k, int r, int i) {
        float u = k.u, cx = 32 * u, cy = 34 * u;
        int col = row(r);
        if (i == 3) {   // 가위: 엇갈린 두 날 + 고리 손잡이
            k.poly(0xFFDDE3EA, 2, cx - 2 * u, cy, cx + 1 * u, cy - 1 * u, cx + 20 * u, cy - 24 * u, cx + 17 * u, cy - 25 * u);
            k.poly(0xFFC9CED8, 2, cx + 2 * u, cy, cx - 1 * u, cy - 1 * u, cx - 20 * u, cy - 24 * u, cx - 17 * u, cy - 25 * u);
            for (int s = -1; s <= 1; s += 2) {
                Path ring = new Path();
                ring.addOval(new RectF(cx + s * 8 * u - 7 * u, cy + 4 * u, cx + s * 8 * u + 7 * u, cy + 20 * u), Path.Direction.CW);
                Path in = new Path();
                in.addOval(new RectF(cx + s * 8 * u - 4 * u, cy + 7.5f * u, cx + s * 8 * u + 4 * u, cy + 16.5f * u), Path.Direction.CW);
                ring.op(in, Path.Op.DIFFERENCE);
                k.sheet(ring, r == 0 ? 0xFFFF8A78 : r == 3 ? RAINBOW[s < 0 ? 1 : 3] : col, 2);
            }
            k.circle(cx, cy - 1 * u, 2 * u, 0xFF8A8F9C, 1);
        } else {   // 컴퍼스: 두 다리 + 바늘·연필
            k.rrect(cx - 2.5f * u, cy - 28 * u, cx + 2.5f * u, cy - 20 * u, 1 * u, r == 0 ? 0xFFC9CED8 : col, 1.5f);
            k.circle(cx, cy - 20 * u, 4 * u, 0xFFDDE3EA, 2);
            k.poly(0xFFC9CED8, 2, cx - 2 * u, cy - 19 * u, cx + 1 * u, cy - 18 * u, cx - 12 * u, cy + 18 * u, cx - 14 * u, cy + 17 * u);
            k.poly(0xFF6E7380, 0, cx - 12 * u, cy + 18 * u, cx - 14 * u, cy + 17 * u, cx - 14 * u, cy + 24 * u);
            k.poly(r == 0 ? 0xFFDDE3EA : col, 2, cx + 2 * u, cy - 19 * u, cx - 1 * u, cy - 18 * u, cx + 11 * u, cy + 14 * u, cx + 14 * u, cy + 13 * u);
            k.poly(WOOD, 1, cx + 11 * u, cy + 14 * u, cx + 14 * u, cy + 13 * u, cx + 14.5f * u, cy + 20 * u);
            k.dot(cx + 14.3f * u, cy + 19.5f * u, 0.9f * u, GRAPHITE);
            k.circle(cx, cy - 20 * u, 1.5f * u, row(r), 0.5f);
        }
    }

    // ───────────────────────────── 방어구

    static void armor(Kiri.Sheet k, int r, int i) {
        float u = k.u, cx = 32 * u, cy = 32 * u;
        shine(k, r);
        int col = row(r);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        switch (i) {
            case 0: {   // 신문지 투구
                k.poly(r == 0 ? 0xFFE9E4D8 : col, 2.5f, cx - 24 * u, cy + 6 * u, cx, cy - 22 * u, cx + 24 * u, cy + 6 * u);
                k.poly(0x16000000, 0, cx, cy - 22 * u, cx + 24 * u, cy + 6 * u, cx, cy + 6 * u);
                k.poly(CREAM, 2, cx - 27 * u, cy + 4 * u, cx + 27 * u, cy + 4 * u, cx + 24 * u, cy + 13 * u, cx - 24 * u, cy + 13 * u);
                p.setColor(0xFFC9C2B4);
                p.setStrokeWidth(1 * u);
                for (int j = 0; j < 2; j++) { float y = cy + (7.5f + j * 3) * u; k.c.drawLine(cx - 20 * u, y, cx - 4 * u, y, p); k.c.drawLine(cx + 1 * u, y, cx + 20 * u, y, p); }
                k.circle(cx, cy - 21 * u, 3 * u, 0xFFFFD34D, 1);
                break;
            }
            case 1: {   // 골판지 갑옷
                Path t = new Path();
                t.moveTo(cx - 14 * u, cy - 18 * u);
                t.lineTo(cx - 6 * u, cy - 20 * u);
                t.quadTo(cx, cy - 15 * u, cx + 6 * u, cy - 20 * u);
                t.lineTo(cx + 14 * u, cy - 18 * u);
                t.lineTo(cx + 22 * u, cy - 6 * u);
                t.lineTo(cx + 15 * u, cy - 2 * u);
                t.lineTo(cx + 14 * u, cy + 22 * u);
                t.lineTo(cx - 14 * u, cy + 22 * u);
                t.lineTo(cx - 15 * u, cy - 2 * u);
                t.lineTo(cx - 22 * u, cy - 6 * u);
                t.close();
                k.sheet(t, r == 0 ? 0xFFD9B98A : col, 2.5f);
                k.c.save();
                k.c.clipPath(t);
                p.setColor(0x26000000);
                for (float y = cy - 20 * u; y < cy + 22 * u; y += 3 * u) k.c.drawRect(cx - 22 * u, y, cx + 22 * u, y + 0.8f * u, p);
                k.c.restore();
                k.rrect(cx - 14 * u, cy + 8 * u, cx + 14 * u, cy + 12 * u, 1 * u, 0xFFF2C879, 0.6f);
                break;
            }
            case 2: {   // 단추 방패
                k.circle(cx, cy, 24 * u, r == 0 ? 0xFFD9A46C : col, 2.5f);
                k.circle(cx, cy, 16 * u, 0x33FFFFFF, 0);
                for (int j = 0; j < 4; j++) k.hole(cx + (j % 2 == 0 ? -5 : 5) * u, cy + (j < 2 ? -5 : 5) * u, 2.6f * u, 0xFF8A5A3A);
                break;
            }
            case 3: {   // 지도 망토
                Path m = new Path();
                m.moveTo(cx - 10 * u, cy - 22 * u);
                m.lineTo(cx + 10 * u, cy - 22 * u);
                m.quadTo(cx + 22 * u, cy, cx + 24 * u, cy + 22 * u);
                m.quadTo(cx, cy + 27 * u, cx - 24 * u, cy + 22 * u);
                m.quadTo(cx - 22 * u, cy, cx - 10 * u, cy - 22 * u);
                m.close();
                k.sheet(m, r == 0 ? 0xFF8EC5F0 : col, 2.5f);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(1.4f * u);
                p.setColor(0xFFFFFFFF);
                p.setPathEffect(new DashPathEffect(new float[]{2.5f * u, 2.5f * u}, 0));
                Path road = new Path();
                road.moveTo(cx - 16 * u, cy + 14 * u);
                road.quadTo(cx - 4 * u, cy + 2 * u, cx + 4 * u, cy + 10 * u);
                road.quadTo(cx + 10 * u, cy + 14 * u, cx + 14 * u, cy + 6 * u);
                k.c.drawPath(road, p);
                p.setPathEffect(null);
                p.setColor(0xFFFF7A6B);
                k.c.drawLine(cx + 12 * u, cy + 3 * u, cx + 17 * u, cy + 8 * u, p);
                k.c.drawLine(cx + 17 * u, cy + 3 * u, cx + 12 * u, cy + 8 * u, p);
                k.rrect(cx - 11 * u, cy - 24 * u, cx + 11 * u, cy - 19 * u, 2 * u, 0xFFFFD34D, 1);
                break;
            }
            case 4: {   // 색종이 장화
                Path b = new Path();
                b.moveTo(cx - 10 * u, cy - 22 * u);
                b.lineTo(cx + 6 * u, cy - 22 * u);
                b.lineTo(cx + 6 * u, cy + 8 * u);
                b.quadTo(cx + 22 * u, cy + 8 * u, cx + 22 * u, cy + 18 * u);
                b.lineTo(cx + 22 * u, cy + 22 * u);
                b.lineTo(cx - 12 * u, cy + 22 * u);
                b.close();
                k.sheet(b, r == 0 ? 0xFFFF8A78 : col, 2.5f);
                k.rrect(cx - 12 * u, cy - 24 * u, cx + 8 * u, cy - 18 * u, 2 * u, CREAM, 1.5f);
                k.rrect(cx - 12 * u, cy + 18 * u, cx + 22 * u, cy + 22 * u, 1.5f * u, 0xFF6E70B0, 0.5f);
                break;
            }
            case 5: {   // 종이컵 투구
                k.poly(r == 0 ? CREAM : col, 2.5f, cx - 18 * u, cy + 14 * u, cx + 18 * u, cy + 14 * u, cx + 12 * u, cy - 18 * u, cx - 12 * u, cy - 18 * u);
                k.rrect(cx - 20 * u, cy + 12 * u, cx + 20 * u, cy + 18 * u, 2 * u, CREAM, 1.5f);
                k.poly(0xFFFF8A78, 0.5f, cx - 15 * u, cy - 2 * u, cx + 15 * u, cy - 2 * u, cx + 16 * u, cy + 4 * u, cx - 16 * u, cy + 4 * u);
                k.circle(cx, cy - 20 * u, 3 * u, 0xFFFFD34D, 1);
                break;
            }
            case 6: {   // 봉투 조끼
                k.rrect(cx - 22 * u, cy - 14 * u, cx + 22 * u, cy + 16 * u, 2 * u, r == 0 ? 0xFFF3E6CF : col, 2.5f);
                k.poly(Paper.shade(r == 0 ? 0xFFF3E6CF : col, 0.92f), 1.5f, cx - 22 * u, cy - 14 * u, cx + 22 * u, cy - 14 * u, cx, cy + 4 * u);
                KiriItem.heart(k, cx, cy + 3 * u, 4 * u, 0xFFFF7A6B);
                break;
            }
            default: {   // 리본 장갑
                Path g = new Path();
                g.moveTo(cx - 12 * u, cy + 20 * u);
                g.lineTo(cx - 13 * u, cy - 6 * u);
                g.quadTo(cx - 13 * u, cy - 20 * u, cx, cy - 20 * u);
                g.quadTo(cx + 13 * u, cy - 20 * u, cx + 13 * u, cy - 6 * u);
                g.lineTo(cx + 12 * u, cy + 20 * u);
                g.close();
                k.sheet(g, r == 0 ? 0xFFB9E3C6 : col, 2.5f);
                k.oval(cx - 22 * u, cy - 12 * u, cx - 8 * u, cy + 4 * u, r == 0 ? 0xFFB9E3C6 : col, 2);
                k.rrect(cx - 13 * u, cy + 12 * u, cx + 13 * u, cy + 20 * u, 2 * u, CREAM, 1);
                k.poly(0xFFFF8A78, 1, cx - 8 * u, cy + 10 * u, cx, cy + 16 * u, cx - 8 * u, cy + 22 * u);
                k.poly(0xFFFF8A78, 1, cx + 8 * u, cy + 10 * u, cx, cy + 16 * u, cx + 8 * u, cy + 22 * u);
                k.circle(cx, cy + 16 * u, 2 * u, 0xFFFF7A6B, 0.5f);
                break;
            }
        }
    }

    // ───────────────────────────── 장신구

    static void charm(Kiri.Sheet k, int r, int i) {
        float u = k.u, cx = 32 * u, cy = 32 * u;
        shine(k, r);
        int col = row(r);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        switch (i) {
            case 0: {   // 클립
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(3 * u);
                p.setStrokeCap(Paint.Cap.ROUND);
                p.setColor(0x402A2160);
                Path q = clip(cx + 1 * u, cy + 2 * u, u);
                k.c.drawPath(q, p);
                p.setColor(r == 0 ? 0xFFB7BCC6 : col);
                k.c.drawPath(clip(cx, cy, u), p);
                break;
            }
            case 1:   // 압정
                k.rrect(cx - 1 * u, cy, cx + 1 * u, cy + 22 * u, 0.5f * u, 0xFFB7BCC6, 1);
                k.oval(cx - 12 * u, cy - 6 * u, cx + 12 * u, cy + 4 * u, Paper.shade(r == 0 ? 0xFFFF8A78 : col, 0.85f), 2);
                k.circle(cx, cy - 8 * u, 9 * u, r == 0 ? 0xFFFF8A78 : col, 2);
                k.dot(cx - 3 * u, cy - 11 * u, 2 * u, 0x88FFFFFF);
                break;
            case 2:   // 동그란 스티커
                k.circle(cx, cy, 22 * u, r == 0 ? CREAM : col, 2);
                k.circle(cx, cy, 16 * u, 0x00000000, 0);
                k.c.drawPath(KiriHero.star(cx, cy, 12 * u), fill(0xFFFFD34D));
                k.poly(0x22000000, 0, cx + 10 * u, cy + 20 * u, cx + 20 * u, cy + 10 * u, cx + 17 * u, cy + 17 * u);
                break;
            case 3:   // 단추
                k.circle(cx, cy, 20 * u, r == 0 ? 0xFFB9E3C6 : col, 2.5f);
                k.circle(cx, cy, 15 * u, 0x22FFFFFF, 0);
                for (int j = 0; j < 4; j++) k.hole(cx + (j % 2 == 0 ? -4.5f : 4.5f) * u, cy + (j < 2 ? -4.5f : 4.5f) * u, 2.4f * u, 0xFF5D5F86);
                break;
            case 4: {   // 고무줄 팔찌
                Path ring = new Path();
                ring.addOval(new RectF(cx - 20 * u, cy - 14 * u, cx + 20 * u, cy + 14 * u), Path.Direction.CW);
                Path in = new Path();
                in.addOval(new RectF(cx - 15 * u, cy - 9 * u, cx + 15 * u, cy + 9 * u), Path.Direction.CW);
                ring.op(in, Path.Op.DIFFERENCE);
                k.sheet(ring, r == 0 ? 0xFFFFB3C1 : col, 2);
                for (int j = 0; j < 6; j++) {
                    double a = j * Math.PI / 3;
                    k.circle(cx + (float) Math.cos(a) * 17.5f * u, cy + (float) Math.sin(a) * 11.5f * u, 2.6f * u, RAINBOW[j % 5], 0.8f);
                }
                break;
            }
            case 5:   // 리본 핀
                k.rrect(cx - 22 * u, cy + 6 * u, cx + 22 * u, cy + 9 * u, 1.5f * u, 0xFFB7BCC6, 1);
                k.poly(r == 0 ? 0xFFFF8A78 : col, 2, cx - 2 * u, cy - 2 * u, cx - 18 * u, cy - 12 * u, cx - 18 * u, cy + 8 * u);
                k.poly(r == 0 ? 0xFFFF8A78 : col, 2, cx + 2 * u, cy - 2 * u, cx + 18 * u, cy - 12 * u, cx + 18 * u, cy + 8 * u);
                k.circle(cx, cy - 1 * u, 4.5f * u, Paper.shade(r == 0 ? 0xFFFF8A78 : col, 0.85f), 1);
                break;
            case 6: {   // 별 스티커
                Path st = KiriHero.star(cx, cy, 24 * u);
                Path round = new Path();
                round.addCircle(cx, cy, 12 * u, Path.Direction.CW);
                st.op(round, Path.Op.UNION);
                k.sheet(st, r == 0 ? 0xFFFFD34D : col, 2);
                k.dot(cx - 3 * u, cy - 3 * u, 1.6f * u, INK);
                k.dot(cx + 3 * u, cy - 3 * u, 1.6f * u, INK);
                break;
            }
            default: {   // 열쇠고리
                Path ring = new Path();
                ring.addCircle(cx - 8 * u, cy - 12 * u, 9 * u, Path.Direction.CW);
                Path in = new Path();
                in.addCircle(cx - 8 * u, cy - 12 * u, 6.5f * u, Path.Direction.CW);
                ring.op(in, Path.Op.DIFFERENCE);
                k.sheet(ring, 0xFFC9CED8, 1.5f);
                k.circle(cx + 6 * u, cy + 2 * u, 7 * u, r == 0 ? 0xFFF0C75E : col, 2);
                k.hole(cx + 6 * u, cy + 2 * u, 2.2f * u, 0xFF5D5F86);
                k.rrect(cx + 4.5f * u, cy + 8 * u, cx + 7.5f * u, cy + 24 * u, 1 * u, r == 0 ? 0xFFF0C75E : col, 1.5f);
                k.rrect(cx + 7 * u, cy + 16 * u, cx + 12 * u, cy + 19 * u, 0.8f * u, r == 0 ? 0xFFF0C75E : col, 1);
                k.rrect(cx + 7 * u, cy + 20.5f * u, cx + 11 * u, cy + 23.5f * u, 0.8f * u, r == 0 ? 0xFFF0C75E : col, 1);
                break;
            }
        }
    }

    private static Paint fill(int col) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(col);
        return p;
    }

    private static Path clip(float cx, float cy, float u) {
        Path q = new Path();
        q.moveTo(cx + 4 * u, cy - 6 * u);
        q.lineTo(cx + 4 * u, cy + 14 * u);
        q.quadTo(cx + 4 * u, cy + 20 * u, cx - 2 * u, cy + 20 * u);
        q.quadTo(cx - 8 * u, cy + 20 * u, cx - 8 * u, cy + 14 * u);
        q.lineTo(cx - 8 * u, cy - 16 * u);
        q.quadTo(cx - 8 * u, cy - 23 * u, cx - 1 * u, cy - 23 * u);
        q.quadTo(cx + 9 * u, cy - 23 * u, cx + 9 * u, cy - 16 * u);
        q.lineTo(cx + 9 * u, cy + 16 * u);
        return q;
    }

    // ───────────────────────────── 메뉴 아이콘

    /** 색종이 조각 더미 */
    static void scraps(Kiri.Sheet k) {
        float u = k.u, cx = 32 * u, cy = 34 * u;
        int[] cols = {0xFF8EC5F0, 0xFFB9E3C6, 0xFFFFD34D, 0xFFFF8A78};
        float[][] at = {{-10, 8, -14}, {8, 10, 12}, {-4, -2, 6}, {6, -10, -20}};
        for (int i = 0; i < 4; i++) {
            k.c.save();
            k.c.rotate(at[i][2], cx + at[i][0] * u, cy + at[i][1] * u);
            k.rrect(cx + (at[i][0] - 11) * u, cy + (at[i][1] - 9) * u, cx + (at[i][0] + 11) * u, cy + (at[i][1] + 9) * u, 1.2f * u, cols[i], 2);
            k.c.restore();
        }
    }

    /** 접힘 자국: 반쯤 접힌 종이 + 점선 접힘선 */
    static void foldMark(Kiri.Sheet k) {
        float u = k.u, cx = 32 * u, cy = 32 * u;
        k.poly(0xFFF3EEFC, 2.5f, cx - 20 * u, cy - 22 * u, cx + 14 * u, cy - 22 * u, cx + 14 * u, cy + 22 * u, cx - 20 * u, cy + 22 * u);
        k.poly(0xFFB79CFF, 2, cx + 14 * u, cy - 22 * u, cx + 24 * u, cy - 12 * u, cx + 24 * u, cy + 12 * u, cx + 14 * u, cy + 22 * u);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.4f * u);
        p.setColor(0xFF8D7FD0);
        p.setPathEffect(new DashPathEffect(new float[]{2.5f * u, 2 * u}, 0));
        k.c.drawLine(cx - 3 * u, cy - 20 * u, cx - 3 * u, cy + 20 * u, p);
    }

    /** 새로 오리기: 점선 오림선 + 가위 */
    static void recut(Kiri.Sheet k) {
        float u = k.u, cx = 32 * u, cy = 32 * u;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.6f * u);
        p.setColor(0xFF8D7FD0);
        p.setPathEffect(new DashPathEffect(new float[]{3 * u, 2.4f * u}, 0));
        k.c.drawRoundRect(new RectF(cx - 22 * u, cy - 24 * u, cx + 18 * u, cy + 24 * u), 12 * u, 12 * u, p);
        k.c.save();
        k.c.translate(10 * u, -12 * u);
        k.c.scale(0.55f, 0.55f, cx + 10 * u, cy - 6 * u);
        centered(k, 0, 3);
        k.c.restore();
        k.circle(cx - 2 * u, cy + 4 * u, 7 * u, 0xFFFFE7D3, 1.5f);
        k.dot(cx - 4.5f * u, cy + 3 * u, 1 * u, INK);
        k.dot(cx + 0.5f * u, cy + 3 * u, 1 * u, INK);
    }

    /** 물감 방울 */
    static void paintDrop(Kiri.Sheet k) {
        float u = k.u, cx = 32 * u, cy = 34 * u;
        Path d = new Path();
        d.moveTo(cx, cy - 24 * u);
        d.cubicTo(cx + 6 * u, cy - 12 * u, cx + 18 * u, cy, cx + 18 * u, cy + 8 * u);
        d.cubicTo(cx + 18 * u, cy + 20 * u, cx - 18 * u, cy + 20 * u, cx - 18 * u, cy + 8 * u);
        d.cubicTo(cx - 18 * u, cy, cx - 6 * u, cy - 12 * u, cx, cy - 24 * u);
        d.close();
        k.sheet(d, 0xFFFF8A78, 2.5f);
        k.oval(cx - 11 * u, cy - 2 * u, cx - 4 * u, cy + 8 * u, 0x88FFFFFF, 0);
    }
}
