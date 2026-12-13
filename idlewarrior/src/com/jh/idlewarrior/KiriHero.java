package com.jh.idlewarrior;

import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.graphics.Shader;

import java.util.Random;

/**
 * 마스코트 '여백이': 지도 여백에서 오려 낸 2등신 종이 인형(리뉴얼 시안 A안). 그림 파일 없이 코드 종이로 그린다.
 * 신문지 투구(삼각 접기 + 아이보리 챙, 챙에 신문 글줄, 꼭대기 노란 압정), 아이보리 튜닉 + 노란 띠, 지도 조각 망토, 남색 짧은 다리, 손에 든 소품.
 *
 * 좌표는 시안 SVG(200×230, 발밑 100,205)를 그대로 쓰고, 판(192px)에선 발밑이 45%·90% 지점이 되게 줄인다(예전 전사와 같은 자리라 그리는 쪽 코드는 그대로).
 * 층을 셋으로 나눈다: 몸(망토·다리·튜닉·왼손) / 팔(소품 + 오른손, 어깨 PX·PY를 축으로 휘두른다) / 머리(얼굴·투구, 표정마다 한 장).
 * 직업 = 종이 인형 옷: 0 골판지 기사(단추 방패) · 1 바람개비 전사 · 2 반창고 기사 · 3 크레파스 검사. 등급 1~4 = 신문지 → 색종이 → 한지 → 금박지.
 */
final class KiriHero {
    private KiriHero() {}

    static final int B = Kiri.HERO;
    /** 판 위 발밑과 줄임 비율(시안 1단위 → px) */
    static final float FX = B * 0.45f, FY = B * 0.90f, S = 0.62f * B / 192f * 1.06f;
    /** 팔(소품)을 돌리는 어깨 자리, 판 좌표 */
    static final float PX = FX + (130 - 100) * S, PY = FY + (162 - 205) * S;
    /** 표정: 기본·웃음·기합·졸림·놀람 (+ 접혀 쉼은 dead 한 장) */
    static final String[] FACES = {"basic", "smile", "fight", "sleep", "wow"};

    private static final int SKIN = 0xFFFFE7D3, INK = 0xFF33325A, MOUTH = 0xFFD9605A, IVORY = 0xFFFFF6E6, BRIM = 0xFFFFF8EC;

    /** 옷 한 벌 */
    static final class Look {
        int job = -1, tier = 0, hat = 0xFFFF8A78, cape = 0xFF8EC5F0, prop = 4;   // prop 0 방패 1 바람개비 2 반창고 3 크레파스 4 나무 자
    }

    static final String[] JOB_NAME = {"골판지 기사", "바람개비 전사", "반창고 기사", "크레파스 검사"};
    static final String[] PAPER = {"", "신문지", "색종이", "한지", "금박지"};
    private static final int[] JOB_HAT = {0xFFC89A6A, 0xFFFF8A78, 0xFF8EC5F0, 0xFFB79CFF};
    private static final int[] JOB_CAPE = {0xFFE9D3B4, 0xFFFFD34D, 0xFFFFFFFF, 0xFFFFD9F0};

    static Look look(String id) {
        Look L = new Look();
        if (id == null || id.length() != 3 || id.charAt(0) != 'c') return L;
        int j = id.charAt(1) - '0', t = id.charAt(2) - '0';
        if (j < 0 || j > 3 || t < 1 || t > 4) return L;
        L.job = j; L.tier = t; L.prop = j;
        L.hat = JOB_HAT[j]; L.cape = JOB_CAPE[j];
        if (t == 1) { L.hat = mix(L.hat, 0xFFE9E4D8, 0.45f); L.cape = mix(L.cape, 0xFFEDE8DC, 0.4f); }   // 신문지: 바랜 색
        else if (t == 3) { L.hat = mix(L.hat, 0xFFFFFFFF, 0.18f); L.cape = mix(L.cape, 0xFFFFFFFF, 0.15f); }   // 한지: 뽀얗게
        return L;
    }

    static int mix(int a, int b, float k) {
        int r = (int) (((a >> 16) & 255) * (1 - k) + ((b >> 16) & 255) * k);
        int g = (int) (((a >> 8) & 255) * (1 - k) + ((b >> 8) & 255) * k);
        int bl = (int) ((a & 255) * (1 - k) + (b & 255) * k);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    // ───────────────────────────── 판 만들기

    private static Bitmap board() { return Bitmap.createBitmap(B, B, Bitmap.Config.ARGB_8888); }

    private static Kiri.Sheet sheet(Canvas c, float fx, float fy, float s) {
        c.translate(fx, fy);
        c.scale(s, s);
        c.translate(-100, -205);
        return new Kiri.Sheet(c, 1.7f);
    }

    /** 몸(망토·다리·튜닉·왼손) */
    static Bitmap body(String id) {
        Bitmap b = board();
        Canvas c = new Canvas(b);
        drawBody(sheet(c, FX, FY, S), look(id));
        return finish(b);
    }

    /** 팔: 소품 + 오른손. 판 좌표 PX·PY가 어깨 */
    static Bitmap arm(String id) {
        Bitmap b = board();
        Canvas c = new Canvas(b);
        drawArm(sheet(c, FX, FY, S), look(id), 22);
        return finish(b);
    }

    /** 머리: 얼굴·머리카락·투구·표정 */
    static Bitmap head(String id, String face) {
        Bitmap b = board();
        Canvas c = new Canvas(b);
        drawHead(sheet(c, FX, FY, S), look(id), face);
        return finish(b);
    }

    /** 다 합친 한 장(혈맹원·바탕화면·메뉴 등 움직이지 않는 곳) */
    static Bitmap whole(String id) {
        Bitmap b = board();
        Canvas c = new Canvas(b);
        Look L = look(id);
        Kiri.Sheet k = sheet(c, FX, FY, S);
        drawBody(k, L);
        drawArm(k, L, 22);
        drawHead(k, L, "basic");
        return finish(b);
    }

    /** 접혀서 쉬는 모습: 몸이 반으로 접히고 가운데 접힘선(그리는 쪽에서 눕힌다) */
    static Bitmap folded(String id) {
        Bitmap b = board();
        Canvas c = new Canvas(b);
        Look L = look(id);
        Kiri.Sheet k = sheet(c, FX, FY, S);
        drawBody(k, L);
        drawArm(k, L, 60);
        drawHead(k, L, "sleep");
        // 접힌 위쪽 반은 살짝 그늘, 허리에 점선 접힘선
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP));
        p.setColor(0x262A2160);
        c.drawRect(0, 0, 200, 150, p);
        p.setXfermode(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.4f);
        p.setColor(0xCC9C8BD0);
        p.setPathEffect(new DashPathEffect(new float[]{6, 5}, 0));
        Path f = new Path();
        f.moveTo(50, 150);
        f.quadTo(100, 144, 152, 150);
        c.drawPath(f, p);
        return finish(b);
    }

    /** 메뉴 아이콘: 종이 원판 위 가슴 위까지 크게 */
    static Bitmap icon(String id) {
        int n = Kiri.ICON;
        Bitmap b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Kiri.Sheet k0 = new Kiri.Sheet(c, n / 64f);
        k0.circle(n / 2f, n / 2f, n * 0.44f, 0xFFFFF3E6, 2.2f);
        c.save();
        Path clip = new Path();
        clip.addCircle(n / 2f, n / 2f, n * 0.44f, Path.Direction.CW);
        c.clipPath(clip);
        Look L = look(id);
        Kiri.Sheet k = sheet(c, n / 2f, n * 1.32f, n / 150f);
        drawBody(k, L);
        drawArm(k, L, 22);
        drawHead(k, L, "smile");
        c.restore();
        return b;
    }

    /** 흰 종이 단면 테두리(오린 가장자리)와 종이결 */
    static Bitmap finish(Bitmap src) {
        Bitmap out = Bitmap.createBitmap(src.getWidth(), src.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
        p.setColorFilter(new PorterDuffColorFilter(0xFFFFFDF8, PorterDuff.Mode.SRC_IN));
        float r = 2.3f;
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6;
            c.drawBitmap(src, (float) Math.cos(a) * r, (float) Math.sin(a) * r, p);
        }
        c.drawBitmap(src, 0, 0, null);
        new Kiri.Sheet(c, 1).grain(out);
        return out;
    }

    // ───────────────────────────── 조각들 (시안 SVG 좌표)

    private static Path path() { return new Path(); }

    static void drawBody(Kiri.Sheet k, Look L) {
        // 지도 조각 망토(뒤): 흰 점선 길과 코랄 X
        Path cape = path();
        cape.moveTo(74, 138);
        cape.quadTo(60, 170, 58, 196);
        cape.quadTo(100, 206, 142, 196);
        cape.quadTo(140, 170, 126, 138);
        cape.close();
        k.sheet(cape, L.cape, 2.5f);
        paperTexture(k, cape, L, L.cape);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.4f);
        p.setStrokeCap(Paint.Cap.ROUND);
        Path road = path();
        road.moveTo(66, 188);
        road.quadTo(88, 172, 104, 184);
        road.quadTo(120, 190, 132, 178);
        p.setColor(L.cape == 0xFFFFFFFF ? 0xFFB9D7EE : 0xFFFFFFFF);
        p.setPathEffect(new DashPathEffect(new float[]{4, 4}, 0));
        k.c.drawPath(road, p);
        p.setPathEffect(null);
        p.setStrokeWidth(2.6f);
        p.setColor(0xFFFF7A6B);
        k.c.drawLine(128, 174, 136, 182, p);
        k.c.drawLine(136, 174, 128, 182, p);
        if (L.tier == 4) {   // 금박지: 망토 끝에 금 띠
            Path hem = path();
            hem.moveTo(58, 192);
            hem.quadTo(100, 202, 142, 192);
            hem.lineTo(142, 196);
            hem.quadTo(100, 206, 58, 196);
            hem.close();
            k.sheet(hem, 0xFFF0C75E, 0.6f);
        }
        // 남색 짧은 다리와 발
        k.rrect(84, 180, 97, 202, 6, 0xFF5A5F9E, 1.2f);
        k.rrect(103, 180, 116, 202, 6, 0xFF5A5F9E, 1.2f);
        k.oval(79, 197.5f, 99, 208.5f, 0xFF3D4170, 1.2f);
        k.oval(101, 197.5f, 121, 208.5f, 0xFF3D4170, 1.2f);
        // 아이보리 튜닉 + 노란 띠 + 단추
        Path tunic = path();
        tunic.moveTo(76, 140);
        tunic.quadTo(100, 130, 124, 140);
        tunic.lineTo(130, 186);
        tunic.quadTo(100, 194, 70, 186);
        tunic.close();
        k.sheet(tunic, IVORY, 2.5f);
        k.rrect(72, 166, 128, 173, 3, L.tier == 4 ? 0xFFF0C75E : 0xFFF2C879, 0.8f);
        k.circle(100, 153, 3.2f, L.hat, 0.5f);
        // 왼손
        k.circle(70, 166, 8.5f, SKIN, 1.5f);
    }

    /** 소품을 든 오른팔. ang은 소품 기울기(도, 시계 방향 +). 그리는 쪽이 이 판 전체를 어깨 축으로 더 돌린다 */
    static void drawArm(Kiri.Sheet k, Look L, float ang) {
        Canvas c = k.c;
        c.save();
        c.translate(130, 162);
        c.rotate(ang);
        switch (L.prop) {
            case 0:   // 단추 방패(골판지)
                k.circle(6, -6, 20, 0xFFD9A46C, 2.5f);
                k.circle(6, -6, 13, 0xFFF3D3A6, 0.8f);
                for (int i = 0; i < 4; i++) k.hole(i % 2 == 0 ? 2 : 10, i < 2 ? -9 : -2, 2, 0xFF8A5A3A);
                if (L.tier >= 3) k.circle(6, -6, 4, L.tier == 4 ? 0xFFF0C75E : 0xFFFFFFFF, 0.4f);
                break;
            case 1: {   // 바람개비
                k.rrect(-2, -58, 3, 2, 2, 0xFFA07A58, 1.5f);
                c.save();
                c.translate(0, -60);
                int[] cols = {0xFFFF8A78, 0xFFFFD34D, 0xFF8EC5F0, 0xFFB9E3C6};
                for (int i = 0; i < 4; i++) {
                    c.save();
                    c.rotate(i * 90);
                    Path w = path();
                    w.moveTo(0, 0);
                    w.lineTo(0, -20);
                    w.quadTo(14, -16, 0, 0);
                    w.close();
                    k.sheet(w, L.tier == 4 && i % 2 == 0 ? 0xFFF0C75E : cols[i], 1.2f);
                    c.restore();
                }
                k.circle(0, 0, 3, 0xFFFFFFFF, 0.5f);
                c.restore();
                break;
            }
            case 2: {   // 반창고
                c.save();
                c.rotate(30);
                k.rrect(-10, -48, 10, 2, 10, 0xFFF6C9A8, 1.8f);
                k.rrect(-10, -31, 10, -15, 0, 0xFFEFB48E, 0.3f);
                k.dot(-3, -26, 1.4f, 0xFFC98A66);
                k.dot(3, -20, 1.4f, 0xFFC98A66);
                k.dot(3, -26, 1.4f, 0xFFC98A66);
                k.dot(-3, -20, 1.4f, 0xFFC98A66);
                c.restore();
                break;
            }
            case 3:   // 크레파스
                k.rrect(-6, -52, 6, 2, 3, 0xFFB79CFF, 1.8f);
                k.poly(0xFF8D6EE6, 1, -6, -52, 0, -66, 6, -52);
                k.rrect(-6, -38, 6, -22, 0, L.tier == 4 ? 0xFFF0C75E : 0xFFFFF8EC, 0.3f);
                break;
            default: {   // 나무 자(눈금)
                k.rrect(-6, -66, 6, 4, 2.5f, 0xFFF6D58A, 1.8f);
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                p.setColor(0xFFB8893E);
                p.setStrokeWidth(1.4f);
                for (int i = 0; i < 9; i++) c.drawLine(-6, -60 + i * 7, i % 2 == 1 ? -2 : 0, -60 + i * 7, p);
            }
        }
        c.restore();
        k.circle(130, 162, 8.5f, SKIN, 1.5f);
    }

    static void drawHead(Kiri.Sheet k, Look L, String e) {
        Canvas c = k.c;
        k.circle(100, 94, 49, SKIN, 3);
        // 앞머리
        Path hair = path();
        hair.moveTo(58, 96);
        hair.quadTo(62, 76, 100, 72);
        hair.quadTo(138, 76, 142, 96);
        hair.quadTo(130, 86, 118, 90);
        hair.quadTo(108, 80, 98, 88);
        hair.quadTo(84, 82, 70, 92);
        hair.close();
        k.sheet(hair, 0xFF6B4A3A, 1);
        // 신문지 투구: 삼각 + 그늘 반쪽 + 아이보리 챙(신문 글줄) + 꼭대기 압정
        Path tri = path();
        tri.moveTo(44, 82);
        tri.lineTo(100, 22);
        tri.lineTo(156, 82);
        tri.close();
        int hat = L.tier == 4 ? 0xFFF0C75E : L.hat;
        k.sheet(tri, hat, 2.5f);
        paperTexture(k, tri, L, hat);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Path half = path();
        half.moveTo(100, 22);
        half.lineTo(156, 82);
        half.lineTo(100, 82);
        half.close();
        p.setColor(0x14000000);
        c.drawPath(half, p);
        if (L.tier == 4) {   // 금박 반짝
            p.setColor(0x99FFFFFF);
            c.drawPath(star(80, 52, 5), p);
            c.drawPath(star(122, 64, 3.5f), p);
        }
        Path brim = path();
        brim.moveTo(38, 78);
        brim.lineTo(162, 78);
        brim.lineTo(155, 96);
        brim.lineTo(45, 96);
        brim.close();
        k.sheet(brim, BRIM, 2);
        p.setColor(0xFFC9C2B4);
        p.setStrokeWidth(2);
        p.setStyle(Paint.Style.STROKE);
        for (int i = 0; i < 2; i++) {
            p.setPathEffect(new DashPathEffect(i == 1 ? new float[]{5, 3} : new float[]{9, 3}, 0));
            float y = 84 + i * 6;
            c.drawLine(52, y, 80, y, p);
            c.drawLine(88, y, 110, y, p);
            c.drawLine(118, y, 148, y, p);
        }
        p.setPathEffect(null);
        p.setStyle(Paint.Style.FILL);
        k.circle(100, 24, 6, 0xFFFFD34D, 1);
        // 볼터치
        p.setColor(0xBFFF9FA0);
        c.drawOval(new RectF(62, 113, 78, 123), p);
        c.drawOval(new RectF(122, 113, 138, 123), p);
        face(c, e);
    }

    /** 눈·입만 바꿔 표정 6가지(접혀 쉼은 졸림 눈) */
    static void face(Canvas c, String e) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        float L = 82, R = 118, Y = 106;
        Path q = path();
        switch (e) {
            case "smile":
                stroke(p, 4);
                q.moveTo(L - 7, Y + 2); q.quadTo(L, Y - 7, L + 7, Y + 2);
                q.moveTo(R - 7, Y + 2); q.quadTo(R, Y - 7, R + 7, Y + 2);
                c.drawPath(q, p);
                break;
            case "fight":
                stroke(p, 4);
                q.moveTo(L - 6, Y - 6); q.lineTo(L + 5, Y); q.lineTo(L - 6, Y + 6);
                q.moveTo(R + 6, Y - 6); q.lineTo(R - 5, Y); q.lineTo(R + 6, Y + 6);
                c.drawPath(q, p);
                break;
            case "sleep":
                stroke(p, 3.6f);
                q.moveTo(L - 7, Y + 1); q.quadTo(L, Y + 6, L + 7, Y + 1);
                q.moveTo(R - 7, Y + 1); q.quadTo(R, Y + 6, R + 7, Y + 1);
                c.drawPath(q, p);
                break;
            default: {
                float r = e.equals("wow") ? 7 : 5.5f;
                p.setStyle(Paint.Style.FILL);
                p.setColor(INK);
                c.drawCircle(L, Y, r, p);
                c.drawCircle(R, Y, r, p);
                p.setColor(0xFFFFFFFF);
                c.drawCircle(L + 2, Y - 2, 1.9f, p);
                c.drawCircle(R + 2, Y - 2, 1.9f, p);
            }
        }
        // 입
        p.setPathEffect(null);
        Path m = path();
        switch (e) {
            case "smile":
                p.setStyle(Paint.Style.FILL); p.setColor(MOUTH);
                m.moveTo(92, 118); m.quadTo(100, 129, 108, 118); m.close();
                c.drawPath(m, p);
                break;
            case "fight":
                p.setStyle(Paint.Style.FILL); p.setColor(MOUTH);
                m.moveTo(94, 121); m.lineTo(100, 115); m.lineTo(106, 121); m.close();
                c.drawPath(m, p);
                break;
            case "wow":
                p.setStyle(Paint.Style.FILL); p.setColor(MOUTH);
                c.drawOval(new RectF(95.5f, 116.5f, 104.5f, 127.5f), p);
                break;
            case "sleep":
                p.setStyle(Paint.Style.FILL); p.setColor(MOUTH);
                c.drawCircle(100, 121, 2.6f, p);
                break;
            default:
                stroke(p, 2.6f);
                m.moveTo(94, 118); m.quadTo(97, 122, 100, 118); m.quadTo(103, 122, 106, 118);
                c.drawPath(m, p);
        }
    }

    private static void stroke(Paint p, float w) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(w);
        p.setColor(INK);
    }

    static Path star(float x, float y, float r) {
        Path s = new Path();
        s.moveTo(x, y - r);
        s.lineTo(x + r * 0.33f, y - r * 0.33f);
        s.lineTo(x + r, y);
        s.lineTo(x + r * 0.33f, y + r * 0.33f);
        s.lineTo(x, y + r);
        s.lineTo(x - r * 0.33f, y + r * 0.33f);
        s.lineTo(x - r, y);
        s.lineTo(x - r * 0.33f, y - r * 0.33f);
        s.close();
        return s;
    }

    /** 종이 종류 무늬: 신문지 글줄, 색종이 윤기, 한지 섬유, 금박지 빛 */
    static void paperTexture(Kiri.Sheet k, Path shape, Look L, int col) {
        if (L.tier <= 0) return;
        Canvas c = k.c;
        RectF b = new RectF();
        shape.computeBounds(b, true);
        c.save();
        c.clipPath(shape);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        switch (L.tier) {
            case 1:   // 신문지: 회색 글줄
                p.setColor(0x33584E40);
                p.setStrokeWidth(1.6f);
                Random g = new Random(7);
                for (float y = b.top + 6; y < b.bottom; y += 5.5f) {
                    float x = b.left + 2;
                    while (x < b.right) {
                        float w = 6 + g.nextInt(16);
                        c.drawLine(x, y, Math.min(b.right, x + w), y, p);
                        x += w + 3;
                    }
                }
                break;
            case 2:   // 색종이: 위쪽 윤기 띠
                p.setShader(new LinearGradient(b.left, b.top, b.right, b.bottom, new int[]{0x55FFFFFF, 0x00FFFFFF, 0x00FFFFFF, 0x22FFFFFF},
                        new float[]{0, 0.35f, 0.7f, 1}, Shader.TileMode.CLAMP));
                c.drawRect(b, p);
                break;
            case 3: {   // 한지: 흰 섬유 가닥
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(1.1f);
                p.setColor(0x88FFFFFF);
                Random r = new Random(11);
                for (int i = 0; i < 26; i++) {
                    float x = b.left + r.nextFloat() * b.width(), y = b.top + r.nextFloat() * b.height();
                    Path f = new Path();
                    f.moveTo(x, y);
                    f.quadTo(x + r.nextFloat() * 10 - 5, y + r.nextFloat() * 6 - 3, x + r.nextFloat() * 16 - 8, y + r.nextFloat() * 10 - 5);
                    c.drawPath(f, p);
                }
                break;
            }
            default:   // 금박지: 비스듬한 빛 띠
                p.setShader(new LinearGradient(b.left, b.top, b.right, b.bottom, new int[]{0x00FFFFFF, 0x88FFF6D0, 0x00FFFFFF, 0x55FFF6D0, 0x00FFFFFF},
                        new float[]{0.15f, 0.32f, 0.5f, 0.66f, 0.8f}, Shader.TileMode.CLAMP));
                c.drawRect(b, p);
        }
        c.restore();
    }
}
