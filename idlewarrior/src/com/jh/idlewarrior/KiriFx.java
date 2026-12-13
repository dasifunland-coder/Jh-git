package com.jh.idlewarrior;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * 이펙트(fx_*)를 코드 종이로. 예전 도트와 같은 이름으로 낸다.
 *  - 한 번 터지는 것: px_fx_X_f_0 … _f_5 (BattleView가 진행도에 맞춰 고른다. 마지막 장일수록 작아지고 옅어진다)
 *  - 계속 타오르는 것: px_fx_X_l_0 … _l_5
 *  - 날아가는 것·한 장짜리: px_fx_X (BattleView가 크기·투명도를 바꾼다)
 * 앞붙이 px_ 없는 이름(fx_X)도 같은 그림.
 */
final class KiriFx {
    private KiriFx() {}

    static final int BOX = 96, FRAMES = 6;
    static final int INK = 0xFF1E1A26, CREAM = 0xFFFFF4DE, GOLD = 0xFFF2C14E, GOLD_DK = 0xFFC98A2E, ORANGE = 0xFFF08A3C,
            RED = 0xFFD9483B, SKY = 0xFF8FD3F4, SKY_DK = 0xFF3F86C6, GREEN = 0xFF5CC86A, WHITE = 0xFFFDFBF5;

    static final Set<String> FRAMED = new HashSet<>(Arrays.asList(
            "bolt", "boom", "coins", "crater", "crit", "glitter", "heal", "hit", "holy", "ko", "levelup", "meteor", "poof",
            "shock", "slam", "slash", "slash2", "slashx", "whirl"));
    static final Set<String> LOOP = new HashSet<>(Arrays.asList("rage"));
    static final Set<String> STILL = new HashSet<>(Arrays.asList("warning", "chain", "chest", "gem", "orb", "arrow", "magic"));

    /** 이름 → {종류, 장 번호(-1이면 한 장), 0 한 번/1 반복} 또는 null */
    private static Object[] parse(String name) {
        String n = name.startsWith("px_") ? name.substring(3) : name;
        if (!n.startsWith("fx_")) return null;
        n = n.substring(3);
        int f = n.lastIndexOf("_f_"), l = n.lastIndexOf("_l_");
        int at = Math.max(f, l);
        if (at > 0) {
            String key = n.substring(0, at), num = n.substring(at + 3);
            if (num.length() != 1 || num.charAt(0) < '0' || num.charAt(0) >= '0' + FRAMES) return null;
            boolean loop = at == l;
            if (loop ? !LOOP.contains(key) : !FRAMED.contains(key)) return null;
            return new Object[]{key, num.charAt(0) - '0', loop};
        }
        if (FRAMED.contains(n) || LOOP.contains(n) || STILL.contains(n)) return new Object[]{n, -1, false};
        return null;
    }

    static boolean can(String name) { return parse(name) != null; }

    static Bitmap draw(String name) {
        Object[] q = parse(name);
        Bitmap b = Bitmap.createBitmap(BOX, BOX, Bitmap.Config.ARGB_8888);
        if (q == null) return b;
        String key = (String) q[0];
        int k = (Integer) q[1];
        boolean loop = (Boolean) q[2];
        // 진행도: 한 장짜리는 가장 활짝 핀 순간
        float p = k < 0 ? 0.42f : (k + 0.5f) / FRAMES;
        float grow = loop || k < 0 ? 1 : Math.min(1, 0.35f + p / 0.42f * 0.65f);
        float fade = loop || k < 0 ? 1 : p < 0.6f ? 1 : Math.max(0.15f, 1 - (p - 0.6f) / 0.4f * 0.85f);
        Canvas c = new Canvas(b);
        int save = fade < 1 ? c.saveLayerAlpha(null, (int) (255 * fade)) : c.save();
        c.scale(BOX / 64f, BOX / 64f);
        Kiri.Sheet s = new Kiri.Sheet(c, 1);
        F f = new F(s, c, p, grow, loop ? k : 0);
        switch (key) {
            case "slash": f.slash(); break;
            case "slash2": f.slash2(); break;
            case "slashx": f.slashx(); break;
            case "hit": f.hit(); break;
            case "crit": f.crit(); break;
            case "boom": f.boom(); break;
            case "crater": f.crater(); break;
            case "coins": f.coins(); break;
            case "glitter": f.glitter(); break;
            case "heal": f.heal(); break;
            case "holy": f.holy(); break;
            case "ko": f.ko(); break;
            case "levelup": f.levelup(); break;
            case "meteor": f.meteor(); break;
            case "poof": f.poof(); break;
            case "shock": f.shock(); break;
            case "slam": f.slam(); break;
            case "bolt": f.bolt(); break;
            case "whirl": f.whirl(); break;
            case "rage": f.rage(); break;
            case "warning": f.warning(); break;
            case "chain": f.chain(); break;
            case "chest": f.chest(); break;
            case "gem": f.gem(); break;
            case "orb": f.orb(); break;
            case "arrow": f.arrow(); break;
            case "magic": f.magic(); break;
        }
        c.restoreToCount(save);
        s.grain(b);
        return b;
    }

    /** 이펙트 하나를 그리는 도구. 좌표는 64칸 판 기준 */
    private static final class F {
        final Kiri.Sheet s;
        final Canvas c;
        final float p, g;
        final int loopK;

        F(Kiri.Sheet s, Canvas c, float p, float g, int loopK) { this.s = s; this.c = c; this.p = p; this.g = g; this.loopK = loopK; }

        // ---------- 모양 도구 ----------

        static Path star(float cx, float cy, float ro, float ri, int n, float rot) {
            Path pa = new Path();
            for (int i = 0; i < n * 2; i++) {
                double a = Math.toRadians(rot) + Math.PI * i / n - Math.PI / 2;
                float r = i % 2 == 0 ? ro : ri;
                float x = cx + (float) Math.cos(a) * r, y = cy + (float) Math.sin(a) * r;
                if (i == 0) pa.moveTo(x, y); else pa.lineTo(x, y);
            }
            pa.close();
            return pa;
        }

        /** 초승달 모양 휘두름: 가운데가 두껍고 양끝이 뾰족한 호 */
        static Path swoosh(float cx, float cy, float r, float a0, float a1, float th) {
            Path pa = new Path();
            int n = 24;
            float[] ox = new float[n + 1], oy = new float[n + 1], ix = new float[n + 1], iy = new float[n + 1];
            for (int i = 0; i <= n; i++) {
                float t = i / (float) n;
                double a = Math.toRadians(a0 + (a1 - a0) * t);
                float w = th * (float) Math.pow(Math.sin(Math.PI * t), 0.7) * (0.35f + 0.65f * t);   // 끝으로 갈수록 굵게(휘두른 끝)
                ox[i] = cx + (float) Math.cos(a) * (r + w / 2);
                oy[i] = cy + (float) Math.sin(a) * (r + w / 2);
                ix[i] = cx + (float) Math.cos(a) * (r - w / 2);
                iy[i] = cy + (float) Math.sin(a) * (r - w / 2);
            }
            pa.moveTo(ox[0], oy[0]);
            for (int i = 1; i <= n; i++) pa.lineTo(ox[i], oy[i]);
            for (int i = n; i >= 0; i--) pa.lineTo(ix[i], iy[i]);
            pa.close();
            return pa;
        }

        void sparkle(float x, float y, float r, int col) {
            if (r <= 0.3f) return;
            s.sheet(star(x, y, r, r * 0.28f, 4, 0), col, 0.8f);
        }

        void puff(float x, float y, float r, int col, float lift) {
            Path pa = new Path();
            pa.addCircle(x, y, r, Path.Direction.CW);
            pa.addCircle(x - r * 0.75f, y + r * 0.25f, r * 0.7f, Path.Direction.CW);
            pa.addCircle(x + r * 0.75f, y + r * 0.2f, r * 0.72f, Path.Direction.CW);
            pa.addCircle(x + r * 0.1f, y - r * 0.5f, r * 0.72f, Path.Direction.CW);
            pa.setFillType(Path.FillType.WINDING);
            s.sheet(simplify(pa), col, lift);
        }

        static Path simplify(Path pa) {
            Path o = new Path();
            o.op(pa, Path.Op.UNION);
            return o;
        }

        Path ring(float cx, float cy, float rx, float ry, float th) {
            Path pa = new Path();
            pa.addOval(new RectF(cx - rx, cy - ry, cx + rx, cy + ry), Path.Direction.CW);
            pa.addOval(new RectF(cx - rx + th, cy - ry + th * ry / rx, cx + rx - th, cy + ry - th * ry / rx), Path.Direction.CCW);
            pa.setFillType(Path.FillType.EVEN_ODD);
            return pa;
        }

        /** 지그재그 번개 */
        Path zig(float x0, float y0, float x1, float y1, float w, int n, long seed) {
            java.util.Random r = new java.util.Random(seed);
            float[] xs = new float[n + 1], ys = new float[n + 1];
            for (int i = 0; i <= n; i++) {
                float t = i / (float) n;
                xs[i] = x0 + (x1 - x0) * t + (i == 0 || i == n ? 0 : (r.nextFloat() - 0.5f) * 10);
                ys[i] = y0 + (y1 - y0) * t;
            }
            Path pa = new Path();
            for (int i = 0; i <= n; i++) { float ww = w * (1 - i / (float) n * 0.7f); if (i == 0) pa.moveTo(xs[i] - ww, ys[i]); else pa.lineTo(xs[i] - ww, ys[i]); }
            for (int i = n; i >= 0; i--) { float ww = w * (1 - i / (float) n * 0.7f); pa.lineTo(xs[i] + ww, ys[i] + (i == n ? 2 : 0)); }
            pa.close();
            return pa;
        }

        // ---------- 휘두르기 ----------

        void slash() {
            float span = 150 * Math.min(1, p / 0.45f);
            float a0 = -35, a1 = a0 + Math.max(10, span);
            float th = 9 * g * (p > 0.6f ? 1.4f - (p - 0.6f) : 1);
            s.sheet(swoosh(22, 24, 30, a0, a1, th + 3), SKY_DK, 2.2f);
            s.sheet(swoosh(22, 24, 30.5f, a0 + 3, a1, th), WHITE, 0);
            s.sheet(swoosh(22, 24, 31.5f, a0 + 12, a1 - 4, th * 0.35f), SKY, 0);
            if (p > 0.3f && p < 0.8f) sparkle(22 + (float) Math.cos(Math.toRadians(a1)) * 30, 24 + (float) Math.sin(Math.toRadians(a1)) * 30, 4, WHITE);
        }

        void slash2() {
            float span = 150 * Math.min(1, p / 0.45f);
            float a0 = 195, a1 = a0 + Math.max(10, span);
            float th = 10 * g;
            s.sheet(swoosh(32, 50, 26, a0, a1, th + 3), SKY_DK, 2.2f);
            s.sheet(swoosh(32, 50, 26.5f, a0 + 3, a1, th), WHITE, 0);
            s.sheet(swoosh(32, 50, 27.5f, a0 + 12, a1 - 4, th * 0.35f), SKY, 0);
        }

        void slashx() {
            float k = Math.min(1, p / 0.4f);
            s.circle(32, 32, 20 * g, 0xFFF4A3A3, 1.5f);
            s.circle(32, 32, 14 * g, 0xFFF7C6C0, 0);
            float l = 26 * k;
            c.save();
            c.rotate(45, 32, 32);
            s.rrect(32 - l, 29.5f, 32 + l, 34.5f, 2.5f, RED, 1.5f);
            s.rrect(32 - l, 31f, 32 + l, 33f, 1, WHITE, 0);
            c.rotate(-90, 32, 32);
            s.rrect(32 - l, 29.5f, 32 + l, 34.5f, 2.5f, RED, 1.5f);
            s.rrect(32 - l, 31f, 32 + l, 33f, 1, WHITE, 0);
            c.restore();
        }

        // ---------- 맞음·터짐 ----------

        void hit() {
            float r = 26 * g;
            s.sheet(star(32, 32, r, r * 0.42f, 8, p * 40), INK, 2);
            s.sheet(star(32, 32, r * 0.82f, r * 0.36f, 8, p * 40), GOLD, 0);
            s.sheet(star(32, 32, r * 0.45f, r * 0.2f, 4, 45 + p * 40), WHITE, 0);
        }

        void crit() {
            float r = 24 * g;
            for (int i = 0; i < 10; i++) {
                double a = Math.PI * 2 * i / 10 + p;
                float x = 32 + (float) Math.cos(a) * r * 1.15f, y = 32 + (float) Math.sin(a) * r * 1.15f;
                s.sheet(star(x, y, 3.2f * g, 1.2f * g, 3, (float) Math.toDegrees(a) + 90), GOLD, 0.8f);
            }
            s.circle(32, 32, r, ORANGE, 2);
            s.circle(32, 32, r * 0.72f, CREAM, 0);
            s.sheet(star(32, 32, r * 0.66f, r * 0.24f, 4, 45), RED, 0.8f);
            s.circle(32, 32, r * 0.16f, WHITE, 0);
        }

        void boom() {
            float r = 27 * g;
            java.util.Random rd = new java.util.Random(3);
            for (int i = 0; i < 7; i++) {
                double a = rd.nextFloat() * Math.PI * 2;
                float d = r * (0.95f + p * 0.5f);
                s.circle(32 + (float) Math.cos(a) * d, 32 + (float) Math.sin(a) * d, 2.2f, 0xFF4A5A86, 0.8f);
            }
            s.sheet(star(32, 32, r, r * 0.72f, 12, p * 20), ORANGE, 2);
            s.sheet(star(32, 32, r * 0.78f, r * 0.55f, 12, 15 + p * 20), GOLD, 0);
            s.circle(32, 32, r * 0.38f, 0xFFFFE9A8, 0);
        }

        void crater() {
            float r = 14 * g;
            java.util.Random rd = new java.util.Random(9);
            for (int i = 0; i < 6; i++) {
                double a = Math.PI + rd.nextFloat() * Math.PI;
                float d = r * (1.4f + p * 1.2f);
                s.poly(0xFF3A2A2A, 0.8f, 32 + (float) Math.cos(a) * d, 44 + (float) Math.sin(a) * d, 34 + (float) Math.cos(a) * d, 43 + (float) Math.sin(a) * d, 33 + (float) Math.cos(a) * d, 46 + (float) Math.sin(a) * d);
            }
            puff(32, 40, r * 1.15f, RED, 2);
            puff(32, 42, r * 0.8f, ORANGE, 0);
            puff(32, 44, r * 0.45f, GOLD, 0);
            s.oval(14, 52, 50, 58, 0xFF6B3A2A, 0);
        }

        void coins() {
            for (int i = 0; i < 5; i++) {
                float dx = (i - 2) * 9 * (0.4f + p);
                float y = 46 - (float) Math.sin(Math.min(1, p * 1.3f + i * 0.05f) * Math.PI) * (16 + (i % 2) * 6) - 4;
                float x = 32 + dx;
                s.oval(x - 5, y - 5, x + 5, y + 5, GOLD_DK, 1.4f);
                s.oval(x - 3.6f, y - 3.6f, x + 3.6f, y + 3.6f, GOLD, 0);
                s.rrect(x - 0.8f, y - 2.4f, x + 0.8f, y + 2.4f, 0.6f, 0xFFFFE6A0, 0);
            }
            if (p > 0.2f) sparkle(46, 18, 4 * g, WHITE);
        }

        void glitter() {
            float[][] at = {{32, 30, 11}, {16, 20, 6}, {48, 18, 7}, {18, 46, 5}, {47, 44, 6}, {32, 12, 4}};
            for (int i = 0; i < at.length; i++) {
                float k = (float) Math.sin(Math.PI * Math.min(1, Math.max(0, p * 1.3f - i * 0.06f)));
                sparkle(at[i][0], at[i][1], at[i][2] * k, i % 2 == 0 ? GOLD : 0xFFFFF0B0);
            }
        }

        void heal() {
            float r = 16 * g;
            s.circle(32, 34, r + 6, 0xFFB9EDB0, 1.5f);
            s.rrect(32 - r * 0.32f, 34 - r, 32 + r * 0.32f, 34 + r, 3, GREEN, 1.5f);
            s.rrect(32 - r, 34 - r * 0.32f, 32 + r, 34 + r * 0.32f, 3, GREEN, 0);
            s.rrect(32 - r * 0.18f, 34 - r * 0.85f, 32 + r * 0.18f, 34 + r * 0.85f, 1.5f, 0xFFE9FBE2, 0);
            for (int i = 0; i < 3; i++) {
                float y = 50 - ((p * 30 + i * 11) % 34);
                float x = 14 + i * 18;
                s.rrect(x - 1, y - 3, x + 1, y + 3, 0.8f, 0xFFA8E89A, 0.6f);
                s.rrect(x - 3, y - 1, x + 3, y + 1, 0.8f, 0xFFA8E89A, 0);
            }
        }

        void holy() {
            float r = 26 * g;
            Path dome = new Path();
            dome.addArc(new RectF(32 - r, 52 - r * 1.5f, 32 + r, 52 + r * 1.5f), 180, 180);
            dome.close();
            for (int i = 0; i < 7; i++) {
                float x = 32 + (i - 3) * r * 0.28f;
                s.poly(0x66FFF0B0, 0, x - 2, 52, x + 2, 52, x + (i - 3) * 1.5f, 52 - r * 1.7f);
            }
            s.sheet(dome, 0xAAFFE7A0, 0);
            s.sheet(ring(32, 52, r, r * 0.25f, 3), GOLD, 1.2f);
            sparkle(32, 52 - r * 1.1f, 5 * g, WHITE);
            sparkle(32 - r * 0.6f, 52 - r * 0.6f, 3 * g, GOLD);
            sparkle(32 + r * 0.6f, 52 - r * 0.7f, 3 * g, GOLD);
        }

        void ko() {
            s.sheet(ring(32, 34, 22 * g, 7 * g, 2.6f), GOLD, 1.2f);
            for (int i = 0; i < 4; i++) {
                double a = Math.PI * 2 * i / 4 + p * Math.PI * 2;
                float x = 32 + (float) Math.cos(a) * 22 * g, y = 34 + (float) Math.sin(a) * 7 * g;
                s.sheet(star(x, y - 3, 4.5f, 2, 5, 0), (i & 1) == 0 ? 0xFFFFE07A : WHITE, 1);
            }
        }

        void levelup() {
            s.sheet(ring(32, 54, 24 * g, 6 * g, 2.4f), GOLD_DK, 1);
            for (int i = 0; i < 3; i++) {
                float x = 18 + i * 14, rise = (p * 40 + i * 9) % 30;
                float y = 46 - rise + (i == 1 ? -6 : 0), sz = i == 1 ? 1.25f : 0.9f;
                s.poly(GOLD, 1.5f, x, y - 12 * sz, x + 9 * sz, y - 2 * sz, x + 3.5f * sz, y - 2 * sz, x + 3.5f * sz, y + 8 * sz, x - 3.5f * sz, y + 8 * sz, x - 3.5f * sz, y - 2 * sz, x - 9 * sz, y - 2 * sz);
                s.poly(0xFFFFF0B0, 0, x, y - 8 * sz, x + 4 * sz, y - 3.5f * sz, x - 4 * sz, y - 3.5f * sz);
            }
            if (p > 0.25f) { sparkle(10, 22, 3.5f, WHITE); sparkle(54, 16, 4, WHITE); }
        }

        void meteor() {
            float t = Math.min(1, p / 0.6f);
            float x = 12 + 30 * t, y = 10 + 30 * t;
            if (p < 0.7f) {
                c.save();
                c.rotate(45, x, y);
                s.poly(ORANGE, 1.2f, x - 26, y - 5, x, y - 8, x, y + 8, x - 26, y + 5);
                s.poly(GOLD, 0, x - 18, y - 3, x, y - 5, x, y + 5, x - 18, y + 3);
                c.restore();
                s.circle(x, y, 8, 0xFF6E4A30, 1.8f);
                s.circle(x - 2, y - 2, 2, 0xFF4A3020, 0);
                s.circle(x + 3, y + 2, 1.5f, 0xFF4A3020, 0);
            } else {
                float k = (p - 0.7f) / 0.3f;
                s.sheet(star(42, 42, 18 * (0.6f + k), 11 * (0.6f + k), 10, 0), ORANGE, 1.6f);
                s.circle(42, 42, 7 * (1 - k * 0.5f), 0xFF6E4A30, 0.8f);
            }
        }

        void poof() {
            float r = 13 * g;
            s.circle(32 - r, 40, r * 0.7f, 0xFFECE6DA, 1.2f);
            s.circle(32 + r, 41, r * 0.65f, 0xFFECE6DA, 1.2f);
            puff(32, 36, r, WHITE, 1.6f);
            if (p > 0.3f) { sparkle(12, 18, 3.5f, 0xFFFFE07A); sparkle(52, 20, 3, 0xFFFFE07A); }
        }

        void shock() {
            float r = 27 * g;
            s.circle(32, 32, r, 0x6681D4F4, 0);
            s.sheet(ring(32, 32, r, r, 3), SKY_DK, 1.5f);
            s.sheet(ring(32, 32, r * 0.72f, r * 0.72f, 2), SKY, 0);
            Path sh = new Path();
            float w = 9 * g, h = 12 * g;
            sh.moveTo(32 - w, 32 - h * 0.6f);
            sh.lineTo(32, 32 - h);
            sh.lineTo(32 + w, 32 - h * 0.6f);
            sh.quadTo(32 + w, 32 + h * 0.5f, 32, 32 + h);
            sh.quadTo(32 - w, 32 + h * 0.5f, 32 - w, 32 - h * 0.6f);
            sh.close();
            s.sheet(sh, SKY_DK, 1.2f);
            s.sheet(zig(33, 32 - h * 0.6f, 31, 32 + h * 0.6f, 2.2f, 3, 4), GOLD, 0);
        }

        void slam() {
            float k = Math.min(1, p / 0.5f);
            s.sheet(ring(32, 50, 28 * (0.4f + 0.6f * k), 7 * (0.4f + 0.6f * k), 2.4f), 0xFFD9B26A, 1);
            for (int side = -1; side <= 1; side += 2) {
                float x = 32 + side * (10 + 14 * k);
                puff(x, 46 - 4 * k, 6 * g, 0xFFE8D2A0, 1.2f);
            }
            for (int i = 0; i < 4; i++) {
                float x = 32 + (i - 1.5f) * 10 * (0.5f + k), y = 46 - (float) Math.sin(Math.min(1, p * 1.5f) * Math.PI) * (10 + i % 2 * 5);
                s.poly(0xFF8A6A4A, 0.8f, x - 2, y, x + 2, y - 1.5f, x + 1, y + 2);
            }
        }

        void bolt() {
            puff(32, 12, 10, 0xFF4A5A86, 1.8f);
            puff(32, 10, 7, 0xFF6C7FB0, 0);
            if (p > 0.15f && p < 0.9f) {
                s.sheet(zig(32, 14, 30, 58, 4.5f, 5, 11), INK, 1.6f);
                s.sheet(zig(32, 14, 30, 58, 3f, 5, 11), GOLD, 0);
            }
            if (p > 0.4f) s.sheet(star(30, 56, 7 * g, 3, 6, 0), 0xFFFFE07A, 0.8f);
        }

        void whirl() {
            for (int i = 0; i < 5; i++) {
                float y = 14 + i * 9, rx = (24 - i * 4) * (0.6f + 0.4f * g);
                float sx = (float) Math.sin(p * 9 + i) * 3;
                s.sheet(ring(32 + sx, y, rx, rx * 0.28f + 1, 3.2f), i % 2 == 0 ? 0xFFBFEAF2 : 0xFF8FD3E6, 1.2f);
            }
            for (int i = 0; i < 3; i++) {
                double a = p * 12 + i * 2.1;
                s.circle(32 + (float) Math.cos(a) * 20, 30 + i * 8 + (float) Math.sin(a) * 4, 1.6f, 0xFF7AB06A, 0.6f);
            }
        }

        void rage() {
            float[] hs = {0.8f, 1f, 0.9f, 1.1f, 0.85f, 1f};
            for (int i = 0; i < 4; i++) {
                float x = 16 + i * 10.5f;
                float h = 24 * hs[(loopK + i * 2) % 6] * (i == 1 || i == 2 ? 1.25f : 0.9f);
                float sway = (float) Math.sin(loopK * 1.1 + i) * 3;
                Path fl = new Path();
                fl.moveTo(x - 7, 56);
                fl.quadTo(x - 8, 56 - h * 0.5f, x + sway, 56 - h);
                fl.quadTo(x + 8, 56 - h * 0.5f, x + 7, 56);
                fl.close();
                s.sheet(fl, RED, 1.4f);
                Path in = new Path();
                in.moveTo(x - 4, 56);
                in.quadTo(x - 4, 56 - h * 0.35f, x + sway * 0.6f, 56 - h * 0.62f);
                in.quadTo(x + 4, 56 - h * 0.35f, x + 4, 56);
                in.close();
                s.sheet(in, ORANGE, 0);
                s.oval(x - 2, 50, x + 2, 56, GOLD, 0);
            }
        }

        // ---------- 한 장짜리 ----------

        void warning() {
            Path tri = new Path();
            tri.moveTo(32, 8);
            tri.lineTo(58, 54);
            tri.lineTo(6, 54);
            tri.close();
            s.sheet(tri, RED, 2);
            Path in = new Path();
            in.moveTo(32, 17);
            in.lineTo(51, 50);
            in.lineTo(13, 50);
            in.close();
            s.sheet(in, 0xFFFFE9C8, 0);
            s.rrect(29, 24, 35, 40, 2.5f, INK, 0);
            s.circle(32, 45.5f, 3, INK, 0);
        }

        void chain() {
            s.circle(32, 32, 16, 0x6681D4F4, 0);
            s.circle(32, 32, 10, SKY, 1.4f);
            s.circle(32, 32, 6, WHITE, 0);
            s.sheet(zig(14, 10, 26, 30, 2.2f, 3, 21), GOLD, 1);
            s.sheet(zig(50, 12, 38, 30, 2.2f, 3, 22), GOLD, 1);
            s.sheet(zig(30, 38, 22, 58, 2.2f, 3, 23), GOLD, 1);
            s.sheet(zig(36, 38, 46, 56, 2.2f, 3, 24), GOLD, 1);
        }

        void chest() {
            for (int i = 0; i < 4; i++) s.oval(18 + i * 7, 18 - (i % 2) * 3, 26 + i * 7, 26 - (i % 2) * 3, GOLD, 0.8f);
            s.rrect(12, 30, 52, 54, 3, 0xFF8A5E3A, 2);
            Path lid = new Path();
            lid.addRoundRect(new RectF(10, 20, 54, 32), new float[]{12, 12, 12, 12, 2, 2, 2, 2}, Path.Direction.CW);
            s.sheet(lid, 0xFF9C6A40, 1.4f);
            s.rrect(12, 30, 52, 33, 1, GOLD_DK, 0);
            s.rrect(29, 28, 35, 38, 1.5f, GOLD, 0.6f);
            s.rrect(16, 20, 19, 54, 1, GOLD_DK, 0);
            s.rrect(45, 20, 48, 54, 1, GOLD_DK, 0);
            sparkle(50, 14, 4, WHITE);
        }

        void gem() {
            s.poly(0xFFB0283A, 2, 32, 56, 8, 26, 18, 12, 46, 12, 56, 26);
            s.poly(0xFFE0485A, 0, 32, 52, 14, 26, 32, 26);
            s.poly(0xFFFF8090, 0, 18, 13, 32, 26, 14, 26);
            s.poly(0xFFF0607A, 0, 32, 26, 46, 13, 50, 26);
            sparkle(22, 18, 4, WHITE);
        }

        void orb() {
            s.circle(32, 32, 20, 0x5581D4F4, 0);
            s.circle(32, 32, 14, SKY_DK, 1.6f);
            s.circle(32, 32, 10, SKY, 0);
            s.circle(28, 27, 4, WHITE, 0);
        }

        void arrow() {
            s.rrect(8, 30.5f, 50, 33.5f, 1, 0xFF9C6A40, 1.2f);
            s.poly(0xFF8A8F9C, 1.2f, 58, 32, 46, 25, 49, 32, 46, 39);
            s.poly(0xFFF3E6CC, 0.8f, 6, 32, 14, 25, 18, 25, 12, 32);
            s.poly(0xFFF3E6CC, 0.8f, 6, 32, 14, 39, 18, 39, 12, 32);
        }

        void magic() {
            s.circle(32, 32, 16, 0x55C77DFF, 0);
            s.sheet(star(32, 32, 14, 6, 5, 0), 0xFF9A5AE0, 1.6f);
            s.sheet(star(32, 32, 8, 3.5f, 5, 0), 0xFFE4C8FF, 0);
        }
    }
}
