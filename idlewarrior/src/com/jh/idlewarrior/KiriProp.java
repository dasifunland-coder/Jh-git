package com.jh.idlewarrior;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Path;
import android.graphics.RectF;

import java.util.Random;

/**
 * 배경 땅 소품(px_g_N_K: 지역 N 0~4, K 0~15)을 코드 종이로. 판은 128×112, 바닥 가운데에 선다.
 * 예전 도트 그림(약 64칸 폭)의 두 배라 WallBack이 폭/64로 나눠 그린다.
 */
final class KiriProp {
    private KiriProp() {}

    static final int W = 128, H = 112, REGIONS = 5, PER = 16;

    static boolean can(String name) {
        String n = name.startsWith("px_") ? name.substring(3) : name;
        if (!n.startsWith("g_") || n.length() < 5) return false;
        int us = n.indexOf('_', 2);
        if (us < 0) return false;
        try {
            int r = Integer.parseInt(n.substring(2, us)), k = Integer.parseInt(n.substring(us + 1));
            return r >= 0 && r < REGIONS && k >= 0 && k < PER;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    // 소품 종류
    static final int ROCK = 0, BUSH = 1, FENCE = 2, STUMP = 3, SIGN = 4, GRASS = 5, FLOWERS = 6, LOG = 7, TOMB = 8, CROSS = 9,
            MUSH = 10, FERN = 11, CACTUS = 12, SKULL = 13, BONES = 14, PILLAR = 15, TWIGS = 16, CRYSTAL = 17, SPIKES = 18,
            STUCK = 19, VOLCANO = 20, TREE = 21, MOUND = 22, WEED = 23;

    /** 지역마다 16칸: {종류, 변형} */
    static final int[][][] TABLE = {
            // 0 초원(어스름 풀밭·옛 묘지)
            {{ROCK, 1}, {BUSH, 0}, {FENCE, 0}, {STUMP, 0}, {SIGN, 0}, {GRASS, 0}, {FLOWERS, 0}, {ROCK, 0}, {BUSH, 1}, {TOMB, 1}, {FENCE, 1}, {STUMP, 1}, {LOG, 0}, {TOMB, 0}, {FERN, 0}, {MUSH, 0}},
            // 1 숲
            {{FERN, 0}, {FERN, 1}, {FERN, 2}, {FERN, 3}, {ROCK, 1}, {ROCK, 3}, {LOG, 1}, {LOG, 2}, {MUSH, 1}, {MUSH, 2}, {GRASS, 1}, {WEED, 0}, {ROCK, 4}, {TOMB, 2}, {CROSS, 0}, {TOMB, 3}},
            // 2 사막
            {{CACTUS, 0}, {CACTUS, 1}, {CACTUS, 2}, {CACTUS, 3}, {ROCK, 5}, {ROCK, 6}, {ROCK, 7}, {ROCK, 8}, {SKULL, 0}, {SKULL, 1}, {BONES, 0}, {BONES, 1}, {PILLAR, 0}, {PILLAR, 1}, {TWIGS, 0}, {TWIGS, 1}},
            // 3 설원
            {{ROCK, 9}, {CRYSTAL, 0}, {TWIGS, 2}, {MOUND, 0}, {STUCK, 0}, {SPIKES, 0}, {WEED, 1}, {ROCK, 10}, {STUCK, 1}, {MOUND, 1}, {CRYSTAL, 1}, {LOG, 3}, {STUCK, 2}, {ROCK, 11}, {TWIGS, 3}, {ROCK, 12}},
            // 4 화산
            {{ROCK, 13}, {ROCK, 14}, {ROCK, 15}, {ROCK, 16}, {ROCK, 17}, {ROCK, 18}, {MOUND, 2}, {VOLCANO, 0}, {TREE, 0}, {TREE, 1}, {STUMP, 2}, {STUMP, 3}, {SKULL, 2}, {SKULL, 3}, {SKULL, 4}, {BONES, 2}},
    };

    static Bitmap draw(String name) {
        String n = name.startsWith("px_") ? name.substring(3) : name;
        int us = n.indexOf('_', 2);
        int reg = Integer.parseInt(n.substring(2, us)), k = Integer.parseInt(n.substring(us + 1));
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.scale(2, 2);   // 64×56 칸 기준으로 그린다
        Kiri.Sheet s = new Kiri.Sheet(c, 1);
        P p = new P(s, c, reg, new Random(reg * 31 + k));
        int[] t = TABLE[reg][k];
        p.draw(t[0], t[1]);
        s.grain(b);
        return b;
    }

    /** 바닥은 y=54, 가운데 x=32 */
    private static final class P {
        final Kiri.Sheet s;
        final Canvas c;
        final int reg;
        final Random r;
        static final float B = 54;

        P(Kiri.Sheet s, Canvas c, int reg, Random r) { this.s = s; this.c = c; this.reg = reg; this.r = r; }

        static final int MOSS = 0xFF5E7A3A, MOSS_LT = 0xFF7E9A4A, BARK = 0xFF6E4A30, BARK_DK = 0xFF4E3220, SNOW = 0xFFF4F7FA,
                SAND = 0xFFD9B87A, SAND_DK = 0xFFB8935A, BONE = 0xFFEDE3CC, LAVA = 0xFFF06A2A, LAVA_LT = 0xFFFFC04A, ICE = 0xFFB8E4F4;

        void shadow(float w) { s.oval(32 - w, B - 2.5f, 32 + w, B + 1.5f, 0x40140C1E, 0); }

        void draw(int kind, int v) {
            switch (kind) {
                case ROCK: rock(v); break;
                case BUSH: bush(v == 0 ? 0xFF4A6A34 : 0xFF3A5028, v == 1); break;
                case FENCE: fence(v == 1); break;
                case STUMP: stump(v); break;
                case SIGN: sign(); break;
                case GRASS: grass(v == 0 ? 0xFF5A7A3A : 0xFF4E7E3A); break;
                case FLOWERS: bush(0xFF4E6E38, false); for (int i = 0; i < 6; i++) flower(14 + r.nextFloat() * 36, 30 + r.nextFloat() * 14, i % 2 == 0 ? 0xFF9A7AD0 : 0xFFE8D27A); break;
                case LOG: log(v); break;
                case TOMB: tomb(v); break;
                case CROSS: cross(); break;
                case MUSH: mush(v); break;
                case FERN: fern(v); break;
                case CACTUS: cactus(v); break;
                case SKULL: skull(v); break;
                case BONES: bones(v); break;
                case PILLAR: pillar(v); break;
                case TWIGS: twigs(v); break;
                case CRYSTAL: crystal(v); break;
                case SPIKES: spikes(); break;
                case STUCK: stuck(v); break;
                case VOLCANO: volcano(); break;
                case TREE: tree(v); break;
                case MOUND: mound(v); break;
                case WEED: weed(v); break;
            }
        }

        /** 바닥이 판판하고 위가 둥글게 울퉁불퉁한 덩어리 (꼭짓점 사이를 곡선으로 잇는다) */
        Path blob(float cx, float by, float w, float h, int n) {
            n = Math.max(n, 9);
            float[] xs = new float[n + 1], ys = new float[n + 1];
            for (int i = 0; i <= n; i++) {
                double a = Math.PI + Math.PI * i / n;
                float j = i == 0 || i == n ? 1 : 0.86f + r.nextFloat() * 0.22f;
                xs[i] = cx + (float) Math.cos(a) * w * j;
                ys[i] = by + (float) Math.sin(a) * h * j * (float) Math.pow(Math.abs(Math.sin(a)), -0.25 * 0) ;
            }
            Path pa = new Path();
            pa.moveTo(xs[0], by);
            for (int i = 1; i < n; i++) pa.quadTo(xs[i], ys[i], (xs[i] + xs[i + 1]) / 2, (ys[i] + ys[i + 1]) / 2);
            pa.lineTo(xs[n], by);
            pa.close();
            return pa;
        }

        void rock(int v) {
            int body, top = 0;
            boolean moss = v == 1 || v == 3 || v == 4, snow = v >= 9 && v <= 12, lava = v == 17 || v == 18;
            if (v >= 5 && v <= 8) body = SAND_DK;
            else if (v >= 13) body = 0xFF6A5A6E;
            else if (v >= 9) body = 0xFF4A5468;
            else body = 0xFF6A6E66;
            float w = v == 0 || v == 7 || v == 15 ? 14 : 20, h = v == 4 || v == 8 ? 26 : v == 14 ? 30 : 22;
            shadow(w + 2);
            if (v == 14) {   // 뾰족 바위
                s.poly(body, 2, 32 - w, B, 26, B - h, 30, B - h * 0.7f, 36, B - h * 1.1f, 32 + w, B);
                s.poly(Paper.shade(body, 1.3f), 0, 26, B - h, 30, B - h * 0.7f, 28, B - 4);
                return;
            }
            if (v == 7 || v == 15) {   // 작은 돌 여럿
                s.sheet(blob(22, B, 9, 10, 6), body, 1.5f);
                s.sheet(blob(40, B, 11, 13, 6), Paper.shade(body, 1.1f), 1.5f);
                s.sheet(blob(31, B, 6, 6, 5), Paper.shade(body, 0.9f), 1);
                return;
            }
            Path rk = blob(32, B, w, h, 10);
            s.sheet(rk, body, 2);
            c.save();
            c.clipPath(rk);   // 밝은 면·이끼·눈은 바위 모양 안에만 (위쪽 둥근 모자처럼)
            s.oval(32 - w * 1.1f, B - h * 1.05f, 32 + w * 0.3f, B - h * 0.25f, Paper.shade(body, 1.2f), 0);
            if (v == 6 || v == 8) for (int i = 0; i < 3; i++) s.rrect(8, B - 6 - i * 6, 56, B - 5 - i * 6, 0.5f, SAND, 0);   // 사암 결
            if (moss) s.oval(32 - w * 1.3f, B - h * 1.3f, 32 + w * 1.1f, B - h * 0.55f, MOSS, 0.8f);
            if (snow) s.oval(32 - w * 1.3f, B - h * 1.35f, 32 + w * 1.3f, B - h * 0.5f, SNOW, 0.8f);
            c.restore();
            if (lava) {
                for (int i = 0; i < 3; i++) {
                    float x = 22 + i * 9;
                    s.poly(LAVA, 0, x, B - 2, x + 3, B - h * 0.5f + i * 2, x + 5, B - h * 0.45f, x + 2, B - 2);
                }
                if (v == 17) s.poly(LAVA_LT, 0.6f, 26, B - h * 0.8f, 32, B - h * 0.45f, 38, B - h * 0.8f, 32, B - h * 0.6f);
            }
            if (v == 16) for (int i = 0; i < 4; i++) s.circle(20 + i * 8, B - 3, 2, LAVA, 0);
        }

        void bush(int col, boolean dark) {
            shadow(20);
            Path pa = new Path();
            for (int i = 0; i < 6; i++) pa.addCircle(14 + i * 7.2f, B - 10 - (float) Math.sin(i / 5.0 * Math.PI) * 10, 9 + r.nextFloat() * 3, Path.Direction.CW);
            Path o = new Path();
            o.op(pa, Path.Op.UNION);
            s.sheet(o, col, 2);
            Path hi = new Path();
            for (int i = 0; i < 4; i++) hi.addCircle(18 + i * 8, B - 18 - (float) Math.sin(i / 3.0 * Math.PI) * 8, 5, Path.Direction.CW);
            Path h2 = new Path();
            h2.op(hi, Path.Op.UNION);
            s.sheet(h2, Paper.shade(col, dark ? 1.15f : 1.3f), 0);
        }

        void flower(float x, float y, int col) {
            for (int i = 0; i < 5; i++) {
                double a = Math.PI * 2 * i / 5;
                s.circle(x + (float) Math.cos(a) * 2, y + (float) Math.sin(a) * 2, 1.6f, col, 0.4f);
            }
            s.circle(x, y, 1.1f, 0xFFFFF0B0, 0);
        }

        void fence(boolean broken) {
            shadow(26);
            int wood = 0xFF8A6E4E;
            float[] hs = broken ? new float[]{26, 18, 22} : new float[]{28, 30, 28};
            for (int i = 0; i < 3; i++) {
                float x = 12 + i * 20;
                s.poly(wood, 1.6f, x - 3, B, x - 3, B - hs[i] + 2, x, B - hs[i], x + 3, B - hs[i] + 2, x + 3, B);
            }
            if (broken) {
                s.poly(Paper.shade(wood, 1.1f), 1.2f, 6, B - 16, 34, B - 20, 34, B - 16, 6, B - 12);
                s.poly(Paper.shade(wood, 1.1f), 1.2f, 30, B - 9, 56, B - 3, 55, B, 30, B - 5);
            } else {
                s.rrect(6, B - 22, 58, B - 18, 1, Paper.shade(wood, 1.1f), 1.2f);
                s.rrect(6, B - 12, 58, B - 8, 1, Paper.shade(wood, 1.1f), 1.2f);
            }
        }

        void stump(int v) {
            boolean burnt = v >= 2;
            int bark = burnt ? 0xFF5A4A50 : BARK, top = burnt ? 0xFF7A6A64 : 0xFFC9A070;
            shadow(18);
            float h = v == 3 ? 30 : 20;
            s.poly(bark, 2, 16, B, 19, B - h, 45, B - h, 48, B, 40, B - 4, 32, B, 24, B - 4);
            s.oval(19, B - h - 4, 45, B - h + 4, top, 0.6f);
            s.oval(25, B - h - 2, 39, B - h + 2, Paper.shade(top, 0.85f), 0);
            if (v == 3) s.poly(bark, 1, 40, B - h, 44, B - h - 14, 46, B - h - 13, 44, B - h);
            if (burnt) for (int i = 0; i < 3; i++) s.circle(22 + i * 9, B - h * 0.5f + i * 3, 1.2f, LAVA, 0);
            if (v == 1) s.sheet(blob(32, B - h + 2, 13, 6, 5), MOSS, 0.5f);
        }

        void sign() {
            shadow(12);
            s.rrect(29, B - 34, 35, B, 1, BARK, 1.6f);
            s.poly(0xFF9C7A56, 1.8f, 12, B - 34, 46, B - 36, 52, B - 30, 46, B - 24, 12, B - 24);
            s.rrect(17, B - 31, 41, B - 30, 0.5f, BARK_DK, 0);
            s.rrect(17, B - 28, 36, B - 27, 0.5f, BARK_DK, 0);
        }

        void grass(int col) {
            shadow(18);
            for (int i = 0; i < 9; i++) {
                float x = 12 + i * 5 + r.nextFloat() * 2, h = 14 + r.nextFloat() * 16, lean = (r.nextFloat() - 0.5f) * 10;
                s.poly(i % 2 == 0 ? col : Paper.shade(col, 1.2f), 1, x - 2.5f, B, x + lean, B - h, x + 2.5f, B);
            }
        }

        void weed(int v) {   // 가시덩굴(숲) / 서리 엉킴(설원)
            int col = v == 0 ? 0xFF5A3A2A : 0xFF8FB8D0;
            shadow(18);
            for (int i = 0; i < 7; i++) {
                float a = (float) (Math.PI * (0.15 + 0.7 * i / 6.0));
                float x1 = 32 - (float) Math.cos(a) * 22, y1 = B - (float) Math.sin(a) * 30;
                s.poly(col, 1, 31, B, x1, y1, 33, B);
                if (v == 1) s.circle(x1, y1, 1.6f, SNOW, 0.4f);
                else s.poly(col, 0, (31 + x1) / 2, (B + y1) / 2, (31 + x1) / 2 + 3, (B + y1) / 2 - 2, (31 + x1) / 2 + 1, (B + y1) / 2 + 1);
            }
        }

        void log(int v) {
            boolean snow = v == 3;
            shadow(26);
            int bark = v == 2 ? 0xFF5A4A34 : BARK;
            s.rrect(8, B - 16, 52, B, 7, bark, 2);
            s.oval(46, B - 16, 58, B, 0xFFC9A070, 0.8f);
            s.oval(49, B - 12, 55, B - 4, v == 2 ? 0xFF2A1E18 : 0xFFA88050, 0);
            for (int i = 0; i < 3; i++) s.rrect(14 + i * 10, B - 13 + i % 2 * 3, 22 + i * 10, B - 12 + i % 2 * 3, 0.5f, BARK_DK, 0);
            if (v == 1 || v == 2) s.sheet(blob(26, B - 13, 14, 6, 5), MOSS, 0.5f);
            if (snow) s.rrect(9, B - 19, 52, B - 12, 4, SNOW, 0.6f);
        }

        void tomb(int v) {
            int stone = v == 0 || v == 2 ? 0xFF8A8E88 : 0xFF6E7A66;
            shadow(16);
            Path pa = new Path();
            float w = v == 3 ? 15 : 12, h = v == 1 ? 30 : 34;
            pa.moveTo(32 - w, B);
            pa.lineTo(32 - w, B - h + w);
            pa.arcTo(new RectF(32 - w, B - h, 32 + w, B - h + w * 2), 180, 180);
            pa.lineTo(32 + w, B);
            pa.close();
            s.sheet(pa, stone, 2);
            s.rrect(26, B - h + 12, 38, B - h + 13.5f, 0.6f, Paper.shade(stone, 0.7f), 0);
            s.rrect(27, B - h + 17, 37, B - h + 18.5f, 0.6f, Paper.shade(stone, 0.7f), 0);
            if (v == 1 || v == 3) s.sheet(blob(30, B - h + 6, 9, 5, 5), MOSS, 0.4f);
            s.oval(14, B - 4, 50, B + 1, v == 3 ? 0xFF5A3E2A : MOSS, 0);
        }

        void cross() {
            int stone = 0xFF7A8274;
            shadow(14);
            s.rrect(29, B - 38, 35, B, 1, stone, 2);
            s.rrect(21, B - 30, 43, B - 24, 1, stone, 1.4f);
            s.sheet(blob(31, B - 32, 6, 4, 4), MOSS, 0.4f);
            s.oval(18, B - 4, 46, B + 1, MOSS, 0);
        }

        void mush(int v) {
            shadow(18);
            int cap = v == 1 ? 0xFF6A4A5A : v == 2 ? 0xFF9A6A44 : 0xFF7A4A3A;
            float[][] m = v == 0 ? new float[][]{{24, 14, 7}, {38, 20, 9}, {31, 9, 5}} : new float[][]{{22, 22, 9}, {40, 16, 7}, {32, 30, 11}};
            for (float[] q : m) {
                float x = q[0], h = q[1], rr = q[2];
                s.rrect(x - rr * 0.3f, B - h, x + rr * 0.3f, B, rr * 0.2f, 0xFFE6D6B8, 1.2f);
                Path cp = new Path();
                cp.addArc(new RectF(x - rr, B - h - rr * 0.8f, x + rr, B - h + rr * 0.8f), 180, 180);
                cp.close();
                s.sheet(cp, cap, 1.4f);
                s.circle(x - rr * 0.4f, B - h - rr * 0.35f, rr * 0.15f, 0xFFF3E6CC, 0);
                s.circle(x + rr * 0.3f, B - h - rr * 0.5f, rr * 0.12f, 0xFFF3E6CC, 0);
            }
        }

        void fern(int v) {
            int col = v == 3 ? 0xFF2E4024 : v == 2 ? 0xFF5A6A30 : v == 1 ? 0xFF4A7A3A : 0xFF3E6A30;
            shadow(20);
            for (int i = 0; i < 7; i++) {
                double a = Math.PI * (0.1 + 0.8 * i / 6.0);
                float len = 26 + (i == 3 ? 6 : 0);
                float x1 = 32 - (float) Math.cos(a) * len, y1 = B - (float) Math.sin(a) * len * 1.05f;
                float mx = (32 + x1) / 2, my = (B + y1) / 2 - 3;
                Path f = new Path();
                f.moveTo(32, B);
                f.quadTo(mx - (float) Math.sin(a) * 6, my - (float) Math.cos(a) * 2, x1, y1);
                f.quadTo(mx + (float) Math.sin(a) * 6, my + 4, 32, B);
                f.close();
                s.sheet(f, i % 2 == 0 ? col : Paper.shade(col, 1.18f), 1.2f);
            }
        }

        void cactus(int v) {
            int col = v == 2 ? 0xFF6A7A3A : 0xFF5A8A4A;
            shadow(14);
            if (v == 1) {   // 둥근 통 선인장 둘
                s.rrect(16, B - 22, 32, B, 7, col, 1.8f);
                s.rrect(30, B - 30, 48, B, 8, Paper.shade(col, 1.08f), 1.8f);
                for (int i = 0; i < 3; i++) s.rrect(35 + i * 3.5f, B - 27, 36 + i * 3.5f, B - 2, 0.4f, Paper.shade(col, 0.8f), 0);
                s.circle(39, B - 31, 2, 0xFFF08AA0, 0.5f);
                return;
            }
            if (v == 3) {   // 손바닥 선인장
                s.oval(24, B - 20, 40, B, col, 1.8f);
                s.oval(14, B - 34, 28, B - 16, col, 1.4f);
                s.oval(34, B - 38, 48, B - 18, col, 1.4f);
                s.circle(21, B - 35, 1.8f, 0xFFF0C04A, 0.4f);
                s.circle(41, B - 39, 1.8f, 0xFFF08AA0, 0.4f);
                return;
            }
            float h = v == 2 ? 36 : 44;
            s.rrect(27, B - h, 37, B, 5, col, 2);
            s.rrect(17, B - h * 0.7f, 23, B - h * 0.35f, 3, col, 1.4f);
            s.rrect(17, B - h * 0.42f, 29, B - h * 0.32f, 2.5f, col, 1);
            s.rrect(41, B - h * 0.85f, 47, B - h * 0.5f, 3, col, 1.4f);
            s.rrect(35, B - h * 0.58f, 47, B - h * 0.48f, 2.5f, col, 1);
            s.rrect(31.5f, B - h + 3, 32.5f, B - 2, 0.4f, Paper.shade(col, 0.8f), 0);
        }

        void skull(int v) {
            boolean horned = v == 0 || v == 3, dragon = v == 1;
            shadow(18);
            if (v == 2 || v == 4) {   // 해골 무더기 / 해골과 뼈
                for (int i = 0; i < 3; i++) s.sheet(blob(18 + i * 14, B, 9, 7, 5), 0xFF6A5A6E, 1.2f);
            }
            if (v == 4) s.rrect(10, B - 5, 54, B - 2, 1.5f, BONE, 1);
            if (dragon) {
                s.poly(BONE, 2, 10, B - 8, 30, B - 22, 50, B - 18, 56, B - 8, 46, B - 2, 14, B - 2);
                s.hole(38, B - 15, 3, 0xFF3A2A2A);
                for (int i = 0; i < 4; i++) s.poly(BONE, 0, 14 + i * 5, B - 3, 16 + i * 5, B + 1, 18 + i * 5, B - 3);
                s.poly(Paper.shade(BONE, 0.9f), 1, 44, B - 19, 58, B - 30, 50, B - 17);
                return;
            }
            float cx = 32, cy = B - 14;
            if (horned) {
                s.poly(0xFFD9CDB0, 1.4f, cx - 8, cy - 6, cx - 24, cy - 16, cx - 18, cy - 8);
                s.poly(0xFFD9CDB0, 1.4f, cx + 8, cy - 6, cx + 24, cy - 16, cx + 18, cy - 8);
            }
            s.oval(cx - 11, cy - 12, cx + 11, cy + 6, BONE, 2);
            s.rrect(cx - 6, cy + 2, cx + 6, cy + 11, 2, BONE, 0.8f);
            s.hole(cx - 4.5f, cy - 3, 3.2f, 0xFF2A1E1E);
            s.hole(cx + 4.5f, cy - 3, 3.2f, 0xFF2A1E1E);
            s.poly(0xFF2A1E1E, 0, cx, cy + 1, cx - 1.5f, cy + 4, cx + 1.5f, cy + 4);
            if (reg == 4 && v != 3) s.circle(cx - 4.5f, cy - 3, 1, LAVA, 0);
        }

        void bones(int v) {
            shadow(22);
            if (v == 0) {   // 갈비뼈
                s.rrect(12, B - 6, 52, B - 3, 1.5f, BONE, 1.2f);
                for (int i = 0; i < 5; i++) {
                    Path rb = new Path();
                    float x = 16 + i * 8;
                    rb.addArc(new RectF(x - 4, B - 26 + i, x + 8, B - 2), 180, 180);
                    Path st = new Path();
                    Paint1.stroke(st, rb, 2.4f);
                    s.sheet(st, BONE, 1);
                }
                return;
            }
            for (int i = 0; i < 3; i++) {
                c.save();
                c.rotate(-20 + i * 25, 32, B - 6);
                s.rrect(16, B - 8 - i * 2, 48, B - 5 - i * 2, 1.5f, BONE, 1.2f);
                s.circle(16, B - 6.5f - i * 2, 2.6f, BONE, 0);
                s.circle(48, B - 6.5f - i * 2, 2.6f, BONE, 0);
                c.restore();
            }
            if (v == 2) skullSmall(44, B - 8);
        }

        void skullSmall(float x, float y) {
            s.oval(x - 7, y - 8, x + 7, y + 4, BONE, 1.4f);
            s.hole(x - 2.8f, y - 2, 2, 0xFF2A1E1E);
            s.hole(x + 2.8f, y - 2, 2, 0xFF2A1E1E);
        }

        void pillar(int v) {
            int st = 0xFFC9B48A;
            shadow(18);
            if (v == 1) {   // 쓰러진 기둥
                s.rrect(10, B - 14, 50, B, 3, st, 2);
                s.oval(44, B - 15, 56, B + 1, Paper.shade(st, 1.1f), 0.8f);
                for (int i = 0; i < 4; i++) s.rrect(14, B - 12 + i * 3, 46, B - 11 + i * 3, 0.4f, Paper.shade(st, 0.85f), 0);
                return;
            }
            s.poly(st, 2, 22, B, 23, B - 30, 28, B - 36, 34, B - 31, 40, B - 38, 42, B - 28, 42, B);
            for (int i = 0; i < 4; i++) s.rrect(25 + i * 4.5f, B - 28, 26 + i * 4.5f, B - 2, 0.4f, Paper.shade(st, 0.85f), 0);
            s.rrect(18, B - 5, 46, B, 1, Paper.shade(st, 0.95f), 0.8f);
            s.sheet(blob(30, B - 2, 8, 4, 4), MOSS, 0.4f);
        }

        void twigs(int v) {
            int col = v == 2 || v == 3 ? 0xFF7AA0C0 : v == 1 ? 0xFF8A6A44 : 0xFF6E4A30;
            shadow(18);
            if (v == 1) {   // 굴러다니는 덤불 공
                Path ball = new Path();
                ball.addCircle(32, B - 15, 15, Path.Direction.CW);
                ball.addCircle(32, B - 15, 11, Path.Direction.CCW);
                ball.setFillType(Path.FillType.EVEN_ODD);
                s.sheet(ball, col, 1.6f);
                for (int i = 0; i < 4; i++) {
                    c.save();
                    c.rotate(i * 45, 32, B - 15);
                    s.rrect(18, B - 16, 46, B - 14, 1, Paper.shade(col, 1.1f), 0.6f);
                    c.restore();
                }
                return;
            }
            for (int i = 0; i < 8; i++) {
                double a = Math.PI * (0.12 + 0.76 * i / 7.0);
                float len = 18 + r.nextFloat() * 12;
                float x1 = 32 - (float) Math.cos(a) * len, y1 = B - (float) Math.sin(a) * len;
                s.poly(col, 1, 31, B, x1, y1, 33, B);
                float mx = (32 + x1) / 2, my = (B + y1) / 2;
                s.poly(col, 0, mx, my, mx + (x1 > 32 ? 6 : -6), my - 5, mx, my - 1);
                if (v >= 2) s.circle(x1, y1, 1.5f, SNOW, 0.3f);
            }
        }

        void crystal(int v) {
            shadow(16);
            float[][] cs = v == 0 ? new float[][]{{32, 38, 6, 0}, {22, 26, 5, -18}, {42, 28, 5, 20}} : new float[][]{{30, 30, 7, -8}, {42, 20, 4, 25}};
            for (float[] q : cs) {
                c.save();
                c.rotate(q[3], q[0], B);
                float x = q[0], h = q[1], w = q[2];
                s.poly(ICE, 1.8f, x - w, B, x - w, B - h + w, x, B - h, x + w, B - h + w, x + w, B);
                s.poly(0xFFE6F6FC, 0, x - w, B - h + w, x, B - h, x, B);
                c.restore();
            }
            s.oval(14, B - 4, 50, B + 1, SNOW, 0.6f);
        }

        void spikes() {
            shadow(22);
            float[] hs = {18, 30, 24, 34, 16};
            for (int i = 0; i < 5; i++) {
                float x = 12 + i * 10;
                s.poly(i % 2 == 0 ? ICE : 0xFF9AD4EA, 1.4f, x - 5, B, x + (i - 2), B - hs[i], x + 5, B);
            }
            s.oval(8, B - 4, 56, B + 1, SNOW, 0.6f);
        }

        void stuck(int v) {   // 눈에 꽂힌 칼 / 방패 / 창
            mound(0);
            if (v == 0) {
                c.save();
                c.rotate(-12, 32, B - 10);
                s.rrect(30, B - 44, 34, B - 10, 1, 0xFFB8C0CC, 1.4f);
                s.rrect(25, B - 46, 39, B - 43, 1, 0xFF6E4A30, 1);
                s.rrect(30.5f, B - 54, 33.5f, B - 46, 1, BARK, 1);
                c.restore();
            } else if (v == 1) {
                c.save();
                c.rotate(-10, 32, B - 10);
                Path sh = new Path();
                sh.moveTo(20, B - 40);
                sh.lineTo(44, B - 40);
                sh.lineTo(44, B - 22);
                sh.quadTo(44, B - 10, 32, B - 6);
                sh.quadTo(20, B - 10, 20, B - 22);
                sh.close();
                s.sheet(sh, 0xFF7A5A3A, 1.6f);
                s.rrect(30, B - 40, 34, B - 8, 1, 0xFF9AA0AA, 0);
                s.rrect(20, B - 30, 44, B - 26, 1, 0xFF9AA0AA, 0);
                c.restore();
            } else {
                c.save();
                c.rotate(18, 32, B - 8);
                s.rrect(31, B - 50, 33, B - 6, 0.8f, BARK, 1.2f);
                s.poly(0xFFB8C0CC, 1, 32, B - 60, 35, B - 50, 29, B - 50);
                c.restore();
            }
            s.oval(14, B - 6, 50, B + 1, SNOW, 0.6f);
        }

        void mound(int v) {
            int col = v == 2 ? 0xFF6A5458 : SNOW;
            shadow(22);
            s.sheet(blob(32, B, 24, v == 1 ? 16 : 12, 8), v == 2 ? col : 0xFFE4ECF4, 1.6f);
            s.sheet(blob(30, B - 2, 18, v == 1 ? 12 : 9, 6), col, 0);
            if (v == 2) for (int i = 0; i < 6; i++) s.circle(18 + r.nextFloat() * 28, B - 2 - r.nextFloat() * 8, 1.4f + r.nextFloat(), i % 2 == 0 ? LAVA : LAVA_LT, 0);
        }

        void volcano() {
            shadow(24);
            s.poly(0xFF6A5A6E, 2, 8, B, 26, B - 30, 38, B - 30, 56, B);
            s.poly(LAVA, 0, 26, B - 30, 38, B - 30, 35, B - 18, 33, B - 6, 30, B - 20);
            s.oval(25, B - 33, 39, B - 27, LAVA_LT, 0.6f);
            s.circle(28, B - 38, 2, LAVA, 0.6f);
            s.circle(36, B - 42, 1.5f, LAVA_LT, 0.6f);
        }

        void tree(int v) {
            int col = 0xFF5A4A50;
            shadow(14);
            s.poly(col, 2, 28, B, 30, B - 30, 26, B - 44, 30, B - 46, 33, B - 34, 38, B - 48, 41, B - 46, 35, B - 28, 36, B);
            s.poly(col, 1.2f, 30, B - 28, 16, B - 38, 15, B - 36, 30, B - 24);
            if (v == 1) s.poly(col, 1.2f, 35, B - 20, 50, B - 30, 52, B - 28, 35, B - 16);
            else s.poly(col, 1.2f, 34, B - 36, 46, B - 40, 47, B - 38, 34, B - 33);
            s.oval(20, B - 3, 44, B + 1, 0xFF5A4A50, 0);
        }
    }

    /** 선 모양을 두께 있는 면으로 (뼈 갈비 같은 곡선) */
    private static final class Paint1 {
        static void stroke(Path out, Path line, float w) {
            android.graphics.Paint pt = new android.graphics.Paint();
            pt.setStyle(android.graphics.Paint.Style.STROKE);
            pt.setStrokeWidth(w);
            pt.setStrokeCap(android.graphics.Paint.Cap.ROUND);
            pt.getFillPath(line, out);
        }
    }
}
