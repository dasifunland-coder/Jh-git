package com.jh.idlewarrior;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Path;
import android.graphics.RectF;

/**
 * 장비(무기 it_wR_N·방어구 it_aR_N)·메뉴 아이콘(i_*)·기술 그림(s_N)을 코드 종이로.
 * 무기는 예전 도트와 같은 쥐는 자리(BattleView.HOLD)에 손잡이가 오게 그린다: 0 대각선(손잡이 왼쪽 아래), 1 세로, 2 가운데, 3 대각선(손잡이 오른쪽 아래), 4 낫.
 * 등급 줄 R: 0 쇠·나무, 1 푸른 강철, 2 보랏빛, 3 금빛(반짝이 테두리).
 */
final class KiriItem {
    private KiriItem() {}

    static final int BOX = 128;
    static final int INK = 0xFF1E1A26, CREAM = 0xFFF3E6CC, GOLD = 0xFFD9A84E, WOOD = 0xFF8A5E3A, WOOD_DK = 0xFF6E4A30;

    // 무기 모양
    static final int SWORD = 0, CLUB = 1, BOW = 2, RAKE = 3, SPEAR = 4, HAMMER = 5, DAGGER = 6, STAFF = 7, XBOW = 8, TORCH = 9, SCYTHE = 10, BOOK = 11, AXE = 12, CLAWS = 13, WHIP = 14, STONE = 15;
    static final int[][] WEAPON = {
            {SWORD, CLUB, BOW, RAKE, SPEAR, HAMMER, DAGGER, STAFF},
            {SWORD, SWORD, XBOW, HAMMER, SWORD, TORCH, AXE, SPEAR},
            {SWORD, BOW, SCYTHE, STAFF, SWORD, BOOK, AXE, CLAWS},
            {STONE, SWORD, STAFF, STAFF, SWORD, WHIP, BOW, SPEAR}};
    /** 그리는 방향: 0 대각선, 1 세로, 2 가운데, 3 거꾸로 대각선, 4 낫 (BattleView.HOLD와 같게. 거기 null인 칸은 손에 안 드는 그림이라 대각선) */
    static final int[][] HOLDK = {
            {0, 0, 2, 0, 0, 3, 0, 1},
            {0, 1, 2, 1, 1, 1, 0, 0},
            {0, 2, 4, 1, 1, 2, 1, 2},
            {1, 0, 0, 1, 0, 4, 2, 0}};
    static final float[][][] GRIP = {
            {{.26f, .78f}, {.30f, .80f}, {.5f, .5f}, {.33f, .82f}, {.20f, .82f}, {.74f, .78f}, {.24f, .78f}, {.5f, .78f}},
            {{.18f, .82f}, {.5f, .80f}, {.5f, .5f}, {.5f, .82f}, {.5f, .82f}, {.5f, .80f}, {.24f, .8f}, {.20f, .86f}},
            {{.16f, .84f}, {.5f, .5f}, {.30f, .86f}, {.5f, .84f}, {.5f, .82f}, {.5f, .5f}, {.5f, .86f}, {.5f, .5f}},
            {{.5f, .84f}, {.24f, .82f}, {.18f, .86f}, {.5f, .82f}, {.26f, .84f}, {.42f, .88f}, {.5f, .5f}, {.22f, .84f}}};

    /** 등급 줄마다 쇠·날·장식 색 */
    static final int[] METAL = {0xFFB7BCC6, 0xFFB8D4EE, 0xFFB8A4DC, 0xFFF2D27A};
    static final int[] TRIM = {0xFF8A8F9C, 0xFF3A6EB0, 0xFF6E3AA0, 0xFFD9A84E};
    static final int[] GEM = {0xFFB43C3C, 0xFF7FD0FF, 0xFFC77DFF, 0xFFFF7A4A};

    /** 이 이름을 그릴 수 있는지 (px_ 앞붙이 있든 없든) */
    static boolean can(String name) {
        String n = name.startsWith("px_") ? name.substring(3) : name;
        if (n.startsWith("it_")) return n.length() == 7 && "wac".indexOf(n.charAt(3)) >= 0 && n.charAt(4) >= '0' && n.charAt(4) <= '4' && n.charAt(6) >= '0' && n.charAt(6) <= '7';
        if (n.startsWith("s_")) return n.length() == 3 && n.charAt(2) >= '0' && n.charAt(2) <= '6';
        if (n.startsWith("i_")) return ICON.contains(n.substring(2));
        return false;
    }

    static final java.util.Set<String> ICON = new java.util.HashSet<>(java.util.Arrays.asList(
            "w0", "w1", "w2", "w3", "a0", "a1", "a2", "a3", "c0", "c1", "c2", "c3", "atk", "cheer", "crit", "gold", "hp", "meat", "rebirth", "soul", "spd"));

    static Bitmap draw(String name) {
        String n = name.startsWith("px_") ? name.substring(3) : name;
        Bitmap b = Bitmap.createBitmap(BOX, BOX, Bitmap.Config.ARGB_8888);
        Kiri.Sheet k = new Kiri.Sheet(new Canvas(b), BOX / 64f);
        // 리뉴얼: 장비는 문방구 (it_{칸}{등급 0~4}_{번호})
        if (n.startsWith("it_w")) KiriStationery.weapon(k, n.charAt(4) - '0', n.charAt(6) - '0');
        else if (n.startsWith("it_a")) KiriStationery.armor(k, n.charAt(4) - '0', n.charAt(6) - '0');
        else if (n.startsWith("it_c")) KiriStationery.charm(k, n.charAt(4) - '0', n.charAt(6) - '0');
        else if (n.startsWith("s_")) skill(k, n.charAt(2) - '0');
        else icon(k, n.substring(2));
        k.grain(b);
        return b;
    }

    // ───────────────────────────── 무기

    static void weapon(Kiri.Sheet k, int r, int i) {
        float u = k.u;
        int kind = WEAPON[r][i], hold = HOLDK[r][i];
        float gx = GRIP[r][i][0] * 64 * u, gy = GRIP[r][i][1] * 64 * u;
        if (r == 3) sparkle(k, 32 * u, 30 * u, 26 * u);
        Canvas c = k.c;
        if (hold == 2) { centered(k, kind, r, 32 * u, 32 * u); return; }
        c.save();
        c.translate(gx, gy);
        if (hold == 0) c.rotate(45);
        else if (hold == 3) c.rotate(-45);
        else if (hold == 4) c.rotate(30);
        // 손잡이 자리(0,0)에서 위(-y)로 뻗는 물건
        float len = hold == 1 ? gy - 6 * u : (float) Math.hypot(64 * u - gx, gy) - 10 * u;
        if (hold == 3) len = (float) Math.hypot(gx, gy) - 10 * u;
        stick(k, kind, r, len);
        c.restore();
    }

    /** (0,0)이 쥐는 곳, 위로 len만큼 */
    static void stick(Kiri.Sheet k, int kind, int r, float len) {
        float u = k.u;
        int m = METAL[r], t = TRIM[r];
        switch (kind) {
            case SWORD: case DAGGER: {
                float bl = kind == DAGGER ? len * 0.55f : len * 0.78f, w = (kind == DAGGER ? 3.2f : 3f) * u;
                k.rrect(-1.6f * u, -2 * u, 1.6f * u, 7 * u, 1 * u, r == 0 ? WOOD_DK : 0xFF3A2E2A, 1.5f);
                k.circle(0, 8 * u, 2.2f * u, t, 1);
                k.rrect(-7 * u, -4.5f * u, 7 * u, -1.5f * u, 1.2f * u, r == 0 ? 0xFF8A8F9C : t, 1.8f);
                if (r >= 1) k.dot(0, -3 * u, 1.2f * u, GEM[r]);
                k.poly(m, 2.5f, -w, -4.5f * u, w, -4.5f * u, w, -bl, 0, -bl - 6 * u, -w, -bl);
                k.poly(Paper.shade(m, 0.85f), 0, 0, -4.5f * u, w, -4.5f * u, w, -bl, 0, -bl - 6 * u);
                if (r == 2) k.poly(GEM[r], 0, -0.8f * u, -8 * u, 0.8f * u, -8 * u, 0.8f * u, -bl + 2 * u, -0.8f * u, -bl + 2 * u);
                break;
            }
            case STONE: {   // 바위에 꽂힌 전설의 검
                k.rrect(-14 * u, -2 * u, 14 * u, 8 * u, 4 * u, 0xFF8A8478, 2.5f);
                k.poly(m, 2, -2.6f * u, -2 * u, 2.6f * u, -2 * u, 2.6f * u, -len * 0.55f, 0, -len * 0.55f - 4 * u, -2.6f * u, -len * 0.55f);
                k.rrect(-7 * u, -len * 0.55f - 8 * u, 7 * u, -len * 0.55f - 5 * u, 1 * u, GOLD, 1.8f);
                k.rrect(-1.6f * u, -len * 0.55f - 16 * u, 1.6f * u, -len * 0.55f - 8 * u, 1 * u, 0xFF3A2E2A, 1.5f);
                k.circle(0, -len * 0.55f - 17 * u, 2.2f * u, GEM[3], 1);
                break;
            }
            case CLUB:
                k.poly(WOOD, 2.5f, -2 * u, 6 * u, 2 * u, 6 * u, 6 * u, -len + 6 * u, 0, -len, -6 * u, -len + 6 * u);
                k.dot(-2 * u, -len * 0.6f, 1.2f * u, WOOD_DK);
                k.dot(2 * u, -len * 0.75f, 1.2f * u, WOOD_DK);
                k.rrect(-2.4f * u, 0, 2.4f * u, 4 * u, 0.6f * u, 0xFF5A3D2B, 1);
                break;
            case RAKE: case SPEAR: case STAFF: case TORCH: case HAMMER: case AXE: case SCYTHE: case WHIP: {
                if (kind == WHIP) {
                    k.rrect(-1.8f * u, -10 * u, 1.8f * u, 6 * u, 1.2f * u, 0xFF5A3D2B, 1.5f);
                    Path w = new Path();
                    w.moveTo(-1 * u, -10 * u);
                    w.cubicTo(-14 * u, -len * 0.4f, 14 * u, -len * 0.6f, -4 * u, -len);
                    w.lineTo(-2 * u, -len + 1 * u);
                    w.cubicTo(16 * u, -len * 0.6f, -12 * u, -len * 0.4f, 1 * u, -10 * u);
                    w.close();
                    k.sheet(w, m, 2);
                    k.rrect(-3 * u, -12 * u, 3 * u, -9 * u, 1 * u, t, 1);
                    break;
                }
                float top = kind == HAMMER || kind == AXE ? len - 2 * u : len - 8 * u;
                k.rrect(-1.6f * u, -top, 1.6f * u, 8 * u, 1.4f * u, kind == STAFF && r >= 1 ? t : WOOD, 2);
                if (r >= 1 && kind != STAFF) k.rrect(-2.2f * u, 0, 2.2f * u, 4 * u, 0.8f * u, t, 1);
                if (kind == SPEAR) {
                    k.poly(m, 2.5f, -4 * u, -top, 0, -len - 6 * u, 4 * u, -top, 0, -top + 3 * u);
                    k.rrect(-3 * u, -top + 1 * u, 3 * u, -top + 4 * u, 1 * u, t, 1);
                } else if (kind == RAKE) {
                    k.rrect(-8 * u, -top - 2 * u, 8 * u, -top + 2 * u, 1 * u, m, 2);
                    for (int j = 0; j < 4; j++) k.rrect(-7.5f * u + j * 4.6f * u, -top - 10 * u, -5.5f * u + j * 4.6f * u, -top, 0.8f * u, m, 1.5f);
                } else if (kind == STAFF || kind == TORCH) {
                    if (kind == TORCH) {
                        k.rrect(-4 * u, -top - 4 * u, 4 * u, -top + 2 * u, 1.5f * u, t, 1.5f);
                        k.poly(0xFFE0662E, 2, -5 * u, -top - 4 * u, 0, -top - 18 * u, 5 * u, -top - 4 * u);
                        k.poly(0xFFF2C14E, 1, -2.5f * u, -top - 4 * u, 0, -top - 12 * u, 2.5f * u, -top - 4 * u);
                    } else {
                        Path hk = new Path();
                        hk.addCircle(0, -top - 4 * u, 6 * u, Path.Direction.CW);
                        Path in = new Path();
                        in.addCircle(0, -top - 4 * u, 3.8f * u, Path.Direction.CW);
                        hk.op(in, Path.Op.DIFFERENCE);
                        k.sheet(hk, r == 0 ? WOOD : t, 2);
                        k.circle(0, -top - 4 * u, 3 * u, GEM[r], 1.5f);
                        k.dot(-1 * u, -top - 5 * u, 0.8f * u, CREAM);
                    }
                } else if (kind == HAMMER) {
                    k.rrect(-9 * u, -top - 2 * u, 9 * u, -top + 9 * u, 2 * u, m, 2.5f);
                    k.rrect(-9 * u, -top + 2 * u, 9 * u, -top + 4.5f * u, 0.5f * u, t, 0.5f);
                } else if (kind == AXE) {
                    Path b = new Path();
                    b.moveTo(1 * u, -top + 1 * u);
                    b.quadTo(14 * u, -top - 6 * u, 13 * u, -top + 6 * u);
                    b.quadTo(12 * u, -top + 14 * u, 1 * u, -top + 9 * u);
                    b.close();
                    k.sheet(b, m, 2.5f);
                    Path b2 = new Path();
                    b2.moveTo(-1 * u, -top + 1 * u);
                    b2.quadTo(-14 * u, -top - 6 * u, -13 * u, -top + 6 * u);
                    b2.quadTo(-12 * u, -top + 14 * u, -1 * u, -top + 9 * u);
                    b2.close();
                    k.sheet(b2, Paper.shade(m, 0.88f), 2.5f);
                    k.circle(0, -top + 5 * u, 2 * u, GEM[r], 1);
                } else {   // 낫
                    Path bl = new Path();
                    bl.moveTo(0, -top);
                    bl.quadTo(-16 * u, -top - 4 * u, -24 * u, -top + 10 * u);
                    bl.quadTo(-13 * u, -top + 2 * u, 0, -top + 4 * u);
                    bl.close();
                    k.sheet(bl, m, 2.5f);
                    k.circle(0, -top + 2 * u, 2 * u, GEM[r], 1);
                }
                break;
            }
            default: break;
        }
    }

    /** 가운데 쥐는 것: 활·석궁·책·발톱 */
    static void centered(Kiri.Sheet k, int kind, int r, float cx, float cy) {
        float u = k.u;
        int m = METAL[r], t = TRIM[r];
        switch (kind) {
            case BOW: {
                Path bow = new Path();
                bow.moveTo(cx + 4 * u, cy - 24 * u);
                bow.quadTo(cx - 18 * u, cy, cx + 4 * u, cy + 24 * u);
                bow.quadTo(cx - 12 * u, cy, cx + 4 * u, cy - 24 * u);
                bow.close();
                k.sheet(bow, r == 0 ? WOOD : t, 2.5f);
                k.rrect(cx + 3.4f * u, cy - 24 * u, cx + 4.4f * u, cy + 24 * u, 0.3f * u, CREAM, 0.5f);
                k.rrect(cx - 9 * u, cy - 4 * u, cx - 5 * u, cy + 4 * u, 1 * u, 0xFF5A3D2B, 1);
                k.poly(m, 1.5f, cx + 18 * u, cy, cx + 12 * u, cy - 3 * u, cx + 12 * u, cy + 3 * u);
                k.rrect(cx - 12 * u, cy - 0.6f * u, cx + 12 * u, cy + 0.6f * u, 0.3f * u, WOOD, 1);
                if (r >= 2) k.circle(cx - 6 * u, cy - 16 * u, 2 * u, GEM[r], 1);
                break;
            }
            case XBOW:
                k.rrect(cx - 3 * u, cy - 6 * u, cx + 3 * u, cy + 22 * u, 2 * u, WOOD, 2);
                Path arc = new Path();
                arc.moveTo(cx - 22 * u, cy - 2 * u);
                arc.quadTo(cx, cy - 18 * u, cx + 22 * u, cy - 2 * u);
                arc.quadTo(cx, cy - 12 * u, cx - 22 * u, cy - 2 * u);
                arc.close();
                k.sheet(arc, t, 2.5f);
                k.rrect(cx - 21 * u, cy - 2.4f * u, cx + 21 * u, cy - 1.6f * u, 0.3f * u, CREAM, 0.3f);
                k.poly(m, 1.5f, cx, cy - 22 * u, cx - 3 * u, cy - 14 * u, cx + 3 * u, cy - 14 * u);
                k.rrect(cx - 0.7f * u, cy - 14 * u, cx + 0.7f * u, cy + 4 * u, 0.3f * u, WOOD_DK, 0.5f);
                break;
            case BOOK:
                k.rrect(cx - 18 * u, cy - 22 * u, cx + 18 * u, cy + 22 * u, 3 * u, 0xFF4A2E7A, 3);
                k.rrect(cx - 15 * u, cy - 19 * u, cx + 15 * u, cy + 19 * u, 2 * u, 0xFF5A3E8A, 0.8f);
                k.rrect(cx + 12 * u, cy - 21 * u, cx + 16 * u, cy + 21 * u, 1 * u, CREAM, 0.5f);
                k.circle(cx, cy, 8 * u, GOLD, 1.5f);
                k.poly(0xFF4A2E7A, 0, cx - 1.2f * u, cy - 5 * u, cx + 1.2f * u, cy - 5 * u, cx + 1.2f * u, cy + 5 * u, cx - 1.2f * u, cy + 5 * u);
                k.poly(0xFF4A2E7A, 0, cx - 5 * u, cy - 1.2f * u, cx + 5 * u, cy - 1.2f * u, cx + 5 * u, cy + 1.2f * u, cx - 5 * u, cy + 1.2f * u);
                break;
            default:   // 발톱
                for (int j = 0; j < 3; j++) {
                    float x = cx - 10 * u + j * 10 * u;
                    k.poly(j == 1 ? m : Paper.shade(m, 0.88f), 2.5f, x - 3 * u, cy + 8 * u, x - 2 * u, cy - 14 * u, x + 4 * u, cy - 24 * u, x + 2 * u, cy - 10 * u, x + 3 * u, cy + 8 * u);
                }
                k.rrect(cx - 16 * u, cy + 6 * u, cx + 16 * u, cy + 14 * u, 3 * u, t, 2);
                k.circle(cx, cy + 10 * u, 2.4f * u, GEM[r], 1);
                break;
        }
    }

    /** 금빛 등급 둘레의 반짝이 */
    static void sparkle(Kiri.Sheet k, float cx, float cy, float rad) {
        float u = k.u;
        for (int j = 0; j < 5; j++) {
            double a = j * 1.3 + 0.4;
            float x = cx + (float) Math.cos(a) * rad, y = cy + (float) Math.sin(a) * rad, s = (j % 2 == 0 ? 2.6f : 1.8f) * u;
            k.poly(0xFFF6E2A0, 0.8f, x, y - s * 2, x + s * 0.5f, y - s * 0.5f, x + s * 2, y, x + s * 0.5f, y + s * 0.5f, x, y + s * 2, x - s * 0.5f, y + s * 0.5f, x - s * 2, y, x - s * 0.5f, y - s * 0.5f);
        }
    }

    // ───────────────────────────── 방어구

    static final int TUNIC = 0, VEST = 1, CHAIN = 2, SHIRT = 3, BELT = 4, HELM = 5, CLOAK = 6, BOOTS = 7, PLATE = 8, AMULET = 9, SHIELD = 10, RING = 11, LEATHER = 12, ROBE = 13, RSHIELD = 14, DRESS = 15, CROWN = 16, BEAST = 17, CLOCK = 18, ORB = 19, HORNHELM = 20;
    static final int[][] ARMOR = {
            {TUNIC, VEST, CHAIN, SHIRT, BELT, HELM, CLOAK, BOOTS},
            {PLATE, TUNIC, AMULET, SHIELD, AMULET, RING, LEATHER, HELM},
            {PLATE, ROBE, ROBE, RSHIELD, DRESS, CROWN, BEAST, HORNHELM},
            {SHIELD, PLATE, SHIELD, ROBE, CLOCK, CROWN, ORB, BOOTS}};
    static final int[] CLOTH = {0xFFC8B08A, 0xFF4A7AC0, 0xFF5A3E8A, 0xFFE0A040};

    static void armor(Kiri.Sheet k, int r, int i) {
        float u = k.u, cx = 32 * u, cy = 34 * u;
        int kind = ARMOR[r][i], m = METAL[r], t = TRIM[r], cl = CLOTH[r];
        if (r == 3) sparkle(k, cx, cy - 2 * u, 27 * u);
        switch (kind) {
            case TUNIC: case SHIRT: case VEST: case LEATHER: case CHAIN: case PLATE: case ROBE: case DRESS: case BEAST: {
                int body = kind == CHAIN ? 0xFFA8AEB8 : kind == PLATE ? m : kind == VEST || kind == LEATHER ? 0xFF8A5E3A : kind == SHIRT ? 0xFFE6D8BE : cl;
                if (kind == BEAST) body = 0xFF5E8A6A;
                float hem = kind == ROBE || kind == DRESS ? 24 : 16;
                Path p = new Path();
                p.moveTo(cx - 10 * u, cy - 18 * u);
                p.lineTo(cx - 22 * u, cy - 10 * u);
                p.lineTo(cx - 18 * u, cy - 2 * u);
                p.lineTo(cx - 13 * u, cy - 5 * u);
                p.lineTo(cx - (kind == DRESS ? 20 : 14) * u, cy + hem * u);
                p.lineTo(cx + (kind == DRESS ? 20 : 14) * u, cy + hem * u);
                p.lineTo(cx + 13 * u, cy - 5 * u);
                p.lineTo(cx + 18 * u, cy - 2 * u);
                p.lineTo(cx + 22 * u, cy - 10 * u);
                p.lineTo(cx + 10 * u, cy - 18 * u);
                p.quadTo(cx, cy - 12 * u, cx - 10 * u, cy - 18 * u);
                p.close();
                k.sheet(p, body, 3);
                if (kind == CHAIN) for (int y = 0; y < 5; y++) for (int x = 0; x < 5; x++) k.dot(cx - 9 * u + x * 4.5f * u, cy - 8 * u + y * 4.5f * u, 1.2f * u, 0xFF7E848E);
                if (kind == PLATE) {
                    k.oval(cx - 23 * u, cy - 17 * u, cx - 11 * u, cy - 5 * u, Paper.shade(m, 0.9f), 2);
                    k.oval(cx + 11 * u, cy - 17 * u, cx + 23 * u, cy - 5 * u, Paper.shade(m, 0.9f), 2);
                    k.poly(t, 1, cx - 1.5f * u, cy - 13 * u, cx + 1.5f * u, cy - 13 * u, cx + 1.5f * u, cy + 14 * u, cx - 1.5f * u, cy + 14 * u);
                    k.circle(cx, cy - 2 * u, 3 * u, GEM[r], 1);
                }
                if (kind == VEST || kind == LEATHER) {
                    k.poly(0xFF6E4A30, 0.6f, cx - 1 * u, cy - 14 * u, cx + 1 * u, cy - 14 * u, cx + 1 * u, cy + 15 * u, cx - 1 * u, cy + 15 * u);
                    for (int j = 0; j < 3; j++) k.dot(cx + 3 * u, cy - 6 * u + j * 7 * u, 1.2f * u, kind == LEATHER ? t : 0xFFB98A4E);
                }
                if (kind == TUNIC || kind == ROBE || kind == DRESS) {
                    k.rrect(cx - 13 * u, cy + 2 * u, cx + 13 * u, cy + 5 * u, 1 * u, kind == TUNIC && r == 0 ? 0xFF6E4A30 : GOLD, 1);
                    if (kind != TUNIC) k.poly(GOLD, 0.6f, cx - 1.5f * u, cy - 13 * u, cx + 1.5f * u, cy - 13 * u, cx + 2.5f * u, cy + hem * u, cx - 2.5f * u, cy + hem * u);
                    if (kind == TUNIC && r == 0) { k.dot(cx - 6 * u, cy - 4 * u, 1.6f * u, 0xFFA08A64); k.dot(cx + 7 * u, cy + 10 * u, 1.4f * u, 0xFFA08A64); }   // 기운 자국
                }
                if (kind == SHIRT) for (int j = 0; j < 3; j++) k.dot(cx, cy - 8 * u + j * 6 * u, 1.1f * u, 0xFFB98A4E);
                if (kind == BEAST) {
                    k.circle(cx, cy, 7 * u, 0xFF4A6E52, 1.5f);
                    k.hole(cx - 3 * u, cy - 1 * u, 1.6f * u, INK);
                    k.hole(cx + 3 * u, cy - 1 * u, 1.6f * u, INK);
                    k.dot(cx - 3 * u, cy - 1 * u, 0.8f * u, 0xFFF2E27A);
                    k.dot(cx + 3 * u, cy - 1 * u, 0.8f * u, 0xFFF2E27A);
                    k.poly(CREAM, 0.5f, cx - 4 * u, cy + 3 * u, cx - 2.5f * u, cy + 6 * u, cx - 1 * u, cy + 3 * u);
                    k.poly(CREAM, 0.5f, cx + 1 * u, cy + 3 * u, cx + 2.5f * u, cy + 6 * u, cx + 4 * u, cy + 3 * u);
                }
                break;
            }
            case BELT:
                k.rrect(cx - 24 * u, cy - 5 * u, cx + 24 * u, cy + 5 * u, 2 * u, 0xFF8A5E3A, 2.5f);
                k.rrect(cx - 7 * u, cy - 8 * u, cx + 7 * u, cy + 8 * u, 2 * u, 0xFFB7BCC6, 2);
                k.rrect(cx - 4 * u, cy - 5 * u, cx + 4 * u, cy + 5 * u, 1 * u, 0xFF8A5E3A, 0.5f);
                break;
            case HELM: case HORNHELM: {
                if (kind == HORNHELM) {
                    k.poly(CREAM, 2, cx - 12 * u, cy - 10 * u, cx - 22 * u, cy - 26 * u, cx - 8 * u, cy - 16 * u);
                    k.poly(Paper.shade(CREAM, 0.85f), 2, cx + 12 * u, cy - 10 * u, cx + 22 * u, cy - 26 * u, cx + 8 * u, cy - 16 * u);
                }
                Path h = new Path();
                h.moveTo(cx - 17 * u, cy + 12 * u);
                h.lineTo(cx - 17 * u, cy - 4 * u);
                h.quadTo(cx - 16 * u, cy - 21 * u, cx, cy - 21 * u);
                h.quadTo(cx + 16 * u, cy - 21 * u, cx + 17 * u, cy - 4 * u);
                h.lineTo(cx + 17 * u, cy + 12 * u);
                h.close();
                k.sheet(h, kind == HORNHELM ? 0xFF4A4660 : m, 3);
                k.rrect(cx - 13 * u, cy - 3 * u, cx + 13 * u, cy + 1 * u, 1 * u, INK, 0.5f);
                k.poly(Paper.shade(m, 0.85f), 0.6f, cx - 1.5f * u, cy - 21 * u, cx + 1.5f * u, cy - 21 * u, cx + 1.5f * u, cy + 12 * u, cx - 1.5f * u, cy + 12 * u);
                if (r >= 1) k.dot(cx, cy - 12 * u, 2.2f * u, GEM[r]);
                if (kind == HORNHELM) { k.dot(cx - 6 * u, cy - 1 * u, 1.2f * u, 0xFFE0463C); k.dot(cx + 6 * u, cy - 1 * u, 1.2f * u, 0xFFE0463C); }
                break;
            }
            case CLOAK: {
                Path p = new Path();
                p.moveTo(cx - 9 * u, cy - 20 * u);
                p.lineTo(cx + 9 * u, cy - 20 * u);
                p.lineTo(cx + 20 * u, cy + 22 * u);
                p.quadTo(cx, cy + 16 * u, cx - 20 * u, cy + 22 * u);
                p.close();
                k.sheet(p, 0xFF4A4458, 3);
                k.circle(cx, cy - 18 * u, 3 * u, GOLD, 1.5f);
                break;
            }
            case BOOTS:
                for (int j = 0; j < 2; j++) {
                    float x = cx - 14 * u + j * 15 * u;
                    int col = r == 3 ? 0xFFC0903E : 0xFF7A5236;
                    k.rrect(x, cy - 18 * u, x + 10 * u, cy + 12 * u, 2 * u, j == 0 ? Paper.shade(col, 0.88f) : col, 2.5f);
                    k.rrect(x - 0 * u, cy + 6 * u, x + 16 * u, cy + 16 * u, 3 * u, j == 0 ? Paper.shade(col, 0.88f) : col, 2.5f);
                    k.rrect(x - 1 * u, cy - 19 * u, x + 11 * u, cy - 14 * u, 1.5f * u, r == 3 ? GOLD : 0xFF5A3D2B, 1.2f);
                }
                if (r == 3) { k.poly(0xFFF6F1E4, 1.5f, cx - 16 * u, cy - 12 * u, cx - 24 * u, cy - 18 * u, cx - 22 * u, cy - 8 * u); }
                break;
            case AMULET: case RING: {
                if (kind == AMULET) {
                    Path ch = new Path();
                    ch.addOval(new RectF(cx - 16 * u, cy - 24 * u, cx + 16 * u, cy + 6 * u), Path.Direction.CW);
                    Path in = new Path();
                    in.addOval(new RectF(cx - 14 * u, cy - 22 * u, cx + 14 * u, cy + 4 * u), Path.Direction.CW);
                    ch.op(in, Path.Op.DIFFERENCE);
                    k.sheet(ch, GOLD, 1.5f);
                    k.circle(cx, cy + 8 * u, 9 * u, i == 2 ? 0xFF3A6EB0 : GOLD, 2.5f);
                    k.circle(cx, cy + 8 * u, 5 * u, i == 2 ? CREAM : GEM[r], 1);
                    if (i == 4) { k.hole(cx - 2 * u, cy + 7 * u, 1.2f * u, INK); k.hole(cx + 2 * u, cy + 7 * u, 1.2f * u, INK); }
                } else {
                    Path ring = new Path();
                    ring.addCircle(cx, cy + 4 * u, 14 * u, Path.Direction.CW);
                    Path in = new Path();
                    in.addCircle(cx, cy + 4 * u, 10 * u, Path.Direction.CW);
                    ring.op(in, Path.Op.DIFFERENCE);
                    k.sheet(ring, GOLD, 2);
                    k.poly(GEM[r], 2, cx - 6 * u, cy - 10 * u, cx, cy - 18 * u, cx + 6 * u, cy - 10 * u, cx, cy - 6 * u);
                }
                break;
            }
            case SHIELD: case RSHIELD: {
                if (kind == RSHIELD) {
                    k.circle(cx, cy, 22 * u, t, 3);
                    k.circle(cx, cy, 17 * u, 0xFF6EA04E, 1);
                    k.circle(cx, cy, 6 * u, GOLD, 1.5f);
                    break;
                }
                float w = 18 * u, h = 22 * u;
                Path p = new Path();
                p.moveTo(cx - w, cy - h);
                p.lineTo(cx + w, cy - h);
                p.lineTo(cx + w, cy);
                p.quadTo(cx + w * 0.7f, cy + h * 0.8f, cx, cy + h * 1.15f);
                p.quadTo(cx - w * 0.7f, cy + h * 0.8f, cx - w, cy);
                p.close();
                k.sheet(p, r == 3 ? GOLD : 0xFFC9CED8, 3);
                Path q = new Path();
                float w2 = w * 0.78f, h2 = h * 0.8f;
                q.moveTo(cx - w2, cy - h2);
                q.lineTo(cx + w2, cy - h2);
                q.lineTo(cx + w2, cy);
                q.quadTo(cx + w2 * 0.7f, cy + h2 * 0.8f, cx, cy + h2 * 1.15f);
                q.quadTo(cx - w2 * 0.7f, cy + h2 * 0.8f, cx - w2, cy);
                q.close();
                k.sheet(q, r == 3 && i == 2 ? 0xFFB43C3C : r == 3 ? CREAM : 0xFF3F5E9E, 1);
                k.poly(GOLD, 0.8f, cx - 2 * u, cy - 14 * u, cx + 2 * u, cy - 14 * u, cx + 2 * u, cy + 16 * u, cx - 2 * u, cy + 16 * u);
                k.poly(GOLD, 0.8f, cx - 10 * u, cy - 6 * u, cx + 10 * u, cy - 6 * u, cx + 10 * u, cy - 2 * u, cx - 10 * u, cy - 2 * u);
                break;
            }
            case CROWN:
                k.poly(r == 3 ? GOLD : 0xFF8A7AB0, 3, cx - 22 * u, cy + 10 * u, cx - 22 * u, cy - 12 * u, cx - 11 * u, cy - 2 * u, cx, cy - 18 * u, cx + 11 * u, cy - 2 * u, cx + 22 * u, cy - 12 * u, cx + 22 * u, cy + 10 * u);
                k.rrect(cx - 22 * u, cy + 4 * u, cx + 22 * u, cy + 10 * u, 1 * u, Paper.shade(r == 3 ? GOLD : 0xFF8A7AB0, 0.85f), 1);
                k.circle(cx, cy - 2 * u, 3 * u, GEM[r], 1);
                k.circle(cx - 13 * u, cy + 1 * u, 2 * u, 0xFF3A6EB0, 1);
                k.circle(cx + 13 * u, cy + 1 * u, 2 * u, 0xFF4E9A5A, 1);
                break;
            case CLOCK:
                k.circle(cx, cy + 2 * u, 20 * u, GOLD, 3);
                k.circle(cx, cy + 2 * u, 16 * u, CREAM, 1);
                for (int j = 0; j < 12; j++) {
                    double a = j * Math.PI / 6;
                    k.dot(cx + (float) Math.cos(a) * 13 * u, cy + 2 * u + (float) Math.sin(a) * 13 * u, 0.9f * u, INK);
                }
                k.poly(INK, 0.5f, cx - 0.8f * u, cy + 2 * u, cx + 0.8f * u, cy + 2 * u, cx + 0.5f * u, cy - 9 * u, cx - 0.5f * u, cy - 9 * u);
                k.poly(INK, 0.5f, cx, cy + 1.2f * u, cx, cy + 2.8f * u, cx + 8 * u, cy + 5 * u, cx + 8 * u, cy + 4 * u);
                k.rrect(cx - 3 * u, cy - 23 * u, cx + 3 * u, cy - 17 * u, 1 * u, GOLD, 1.5f);
                break;
            default:   // 수정 구슬
                k.rrect(cx - 14 * u, cy + 10 * u, cx + 14 * u, cy + 20 * u, 3 * u, GOLD, 2.5f);
                k.circle(cx, cy - 4 * u, 17 * u, 0xFFF2A65E, 3);
                k.circle(cx - 5 * u, cy - 9 * u, 6 * u, 0xFFFFE0A8, 0.5f);
                k.dot(cx - 7 * u, cy - 11 * u, 2 * u, CREAM);
                break;
        }
    }

    // ───────────────────────────── 메뉴 아이콘

    static void icon(Kiri.Sheet k, String n) {
        float u = k.u, cx = 32 * u, cy = 32 * u;
        switch (n) {
            case "w0": case "w1": case "w2": case "w3": KiriStationery.weapon(k, n.charAt(1) - '0' + (n.charAt(1) == '3' ? 1 : 0), 1); break;
            case "a0": case "a1": case "a2": case "a3": KiriStationery.armor(k, n.charAt(1) - '0' + (n.charAt(1) == '3' ? 1 : 0), 0); break;
            case "c0": case "c1": case "c2": case "c3": KiriStationery.charm(k, n.charAt(1) - '0' + (n.charAt(1) == '3' ? 1 : 0), 0); break;
            case "gold": KiriStationery.scraps(k); break;
            case "soul": KiriStationery.foldMark(k); break;
            case "rebirth": KiriStationery.recut(k); break;
            case "meat": KiriStationery.paintDrop(k); break;
            case "_old_w": {
                int r = 0;
                k.c.save();
                k.c.translate(17 * u, 49 * u);
                k.c.rotate(45);
                stick(k, SWORD, r, 50 * u);
                k.c.restore();
                if (r == 3) sparkle(k, cx, cy, 26 * u);
                break;
            }
            case "_old_c": {
                int r = 0;
                Path ch = new Path();
                ch.addOval(new RectF(cx - 16 * u, cy - 26 * u, cx + 16 * u, cy + 4 * u), Path.Direction.CW);
                Path in = new Path();
                in.addOval(new RectF(cx - 14 * u, cy - 24 * u, cx + 14 * u, cy + 2 * u), Path.Direction.CW);
                ch.op(in, Path.Op.DIFFERENCE);
                k.sheet(ch, r == 0 ? 0xFFB7BCC6 : GOLD, 1.5f);
                k.poly(r == 0 ? 0xFFB7BCC6 : GOLD, 2.5f, cx - 10 * u, cy + 2 * u, cx + 10 * u, cy + 2 * u, cx + 7 * u, cy + 18 * u, cx, cy + 24 * u, cx - 7 * u, cy + 18 * u);
                k.poly(GEM[r], 1.5f, cx - 5 * u, cy + 6 * u, cx + 5 * u, cy + 6 * u, cx + 3 * u, cy + 16 * u, cx, cy + 19 * u, cx - 3 * u, cy + 16 * u);
                if (r == 3) sparkle(k, cx, cy, 26 * u);
                break;
            }
            case "atk":
                k.c.save();
                k.c.translate(14 * u, 52 * u);
                k.c.rotate(45);
                KiriStationery.stick(k, 0, 0, 46 * u);
                k.c.restore();
                arrow(k, 46 * u, 46 * u, 0xFF4E9A5A);
                break;
            case "hp":
                heart(k, cx - 4 * u, cy + 2 * u, 22 * u, 0xFFD2504A);
                arrow(k, 46 * u, 46 * u, 0xFF4E9A5A);
                break;
            case "cheer": {   // 확성기
                k.poly(0xFFE0662E, 3, cx - 14 * u, cy - 7 * u, cx + 16 * u, cy - 20 * u, cx + 16 * u, cy + 20 * u, cx - 14 * u, cy + 7 * u);
                k.rrect(cx - 22 * u, cy - 8 * u, cx - 12 * u, cy + 8 * u, 2 * u, 0xFFB7BCC6, 2);
                k.rrect(cx - 12 * u, cy + 6 * u, cx - 6 * u, cy + 20 * u, 2 * u, 0xFF5A3D2B, 1.5f);
                k.oval(cx + 13 * u, cy - 20 * u, cx + 19 * u, cy + 20 * u, 0xFFF2A65E, 1);
                for (int j = 0; j < 3; j++) k.rrect(cx + 21 * u, cy - 12 * u + j * 10 * u, cx + 27 * u, cy - 10 * u + j * 10 * u, 1 * u, 0xFFF2C14E, 0.8f);
                break;
            }
            case "crit": {   // 과녁
                k.rrect(cx - 26 * u, cy - 26 * u, cx + 26 * u, cy + 26 * u, 6 * u, 0xFFD2504A, 3);
                k.circle(cx, cy, 18 * u, CREAM, 1.5f);
                k.circle(cx, cy, 12 * u, 0xFFD2504A, 1);
                k.circle(cx, cy, 6 * u, CREAM, 1);
                k.circle(cx, cy, 2.5f * u, INK, 0.5f);
                break;
            }
            case "_old_gold":
                for (int j = 0; j < 4; j++) k.oval(cx - 18 * u, cy + 12 * u - j * 7 * u, cx + 10 * u, cy + 22 * u - j * 7 * u, j % 2 == 0 ? 0xFFE8B84E : 0xFFD9A84E, 1.8f);
                k.circle(cx + 12 * u, cy + 6 * u, 13 * u, 0xFFF2C14E, 2.5f);
                k.circle(cx + 12 * u, cy + 6 * u, 9 * u, 0xFFE8B84E, 0.5f);
                k.poly(0xFFB8903E, 0.3f, cx + 11 * u, cy, cx + 13 * u, cy, cx + 13 * u, cy + 12 * u, cx + 11 * u, cy + 12 * u);
                break;
            case "_old_meat":
                k.rrect(cx + 6 * u, cy + 6 * u, cx + 22 * u, cy + 12 * u, 3 * u, CREAM, 1.5f);
                k.circle(cx + 22 * u, cy + 6 * u, 4 * u, CREAM, 1.5f);
                k.circle(cx + 22 * u, cy + 12 * u, 4 * u, CREAM, 1.5f);
                k.oval(cx - 22 * u, cy - 20 * u, cx + 12 * u, cy + 14 * u, 0xFF9A5A34, 3);
                k.oval(cx - 16 * u, cy - 15 * u, cx - 2 * u, cy - 6 * u, 0xFFB8764A, 0.5f);
                break;
            case "_old_rebirth": {   // 불꽃 성배
                k.rrect(cx - 12 * u, cy + 16 * u, cx + 12 * u, cy + 22 * u, 2 * u, GOLD, 2);
                k.rrect(cx - 3 * u, cy + 4 * u, cx + 3 * u, cy + 17 * u, 1 * u, GOLD, 1.5f);
                Path cup = new Path();
                cup.moveTo(cx - 16 * u, cy - 6 * u);
                cup.lineTo(cx + 16 * u, cy - 6 * u);
                cup.quadTo(cx + 14 * u, cy + 8 * u, cx, cy + 8 * u);
                cup.quadTo(cx - 14 * u, cy + 8 * u, cx - 16 * u, cy - 6 * u);
                cup.close();
                k.sheet(cup, GOLD, 2.5f);
                k.poly(0xFFE0662E, 2, cx - 12 * u, cy - 6 * u, cx - 8 * u, cy - 20 * u, cx - 3 * u, cy - 12 * u, cx, cy - 26 * u, cx + 4 * u, cy - 12 * u, cx + 9 * u, cy - 20 * u, cx + 12 * u, cy - 6 * u);
                k.poly(0xFFF2C14E, 1, cx - 6 * u, cy - 6 * u, cx, cy - 18 * u, cx + 6 * u, cy - 6 * u);
                break;
            }
            case "_old_soul":
                k.poly(0xFF7A4AA0, 3, cx, cy - 26 * u, cx + 16 * u, cy - 4 * u, cx, cy + 26 * u, cx - 16 * u, cy - 4 * u);
                k.poly(0xFFB08AE0, 0.8f, cx, cy - 26 * u, cx + 16 * u, cy - 4 * u, cx, cy - 2 * u);
                k.poly(0xFF5A3080, 0.5f, cx - 16 * u, cy - 4 * u, cx, cy - 2 * u, cx, cy + 26 * u);
                k.dot(cx - 4 * u, cy - 12 * u, 2 * u, CREAM);
                break;
            default: {   // spd: 번개 구름
                k.circle(cx - 8 * u, cy - 12 * u, 10 * u, 0xFF6E6A80, 2.5f);
                k.circle(cx + 6 * u, cy - 14 * u, 12 * u, 0xFF7E7A90, 2.5f);
                k.rrect(cx - 18 * u, cy - 12 * u, cx + 18 * u, cy - 2 * u, 5 * u, 0xFF6E6A80, 2);
                k.poly(0xFFF2D24E, 2.5f, cx + 2 * u, cy - 4 * u, cx + 10 * u, cy - 4 * u, cx + 4 * u, cy + 6 * u, cx + 10 * u, cy + 6 * u, cx - 4 * u, cy + 26 * u, cx, cy + 10 * u, cx - 6 * u, cy + 10 * u);
                break;
            }
        }
    }

    static void heart(Kiri.Sheet k, float cx, float cy, float s, int col) {
        Path h = new Path();
        h.moveTo(cx, cy + s * 0.9f);
        h.cubicTo(cx - s * 1.3f, cy, cx - s * 0.9f, cy - s * 1.05f, cx, cy - s * 0.45f);
        h.cubicTo(cx + s * 0.9f, cy - s * 1.05f, cx + s * 1.3f, cy, cx, cy + s * 0.9f);
        h.close();
        k.sheet(h, col, 3);
        k.oval(cx - s * 0.6f, cy - s * 0.55f, cx - s * 0.25f, cy - s * 0.25f, 0x80FFFFFF, 0);
    }

    static void arrow(Kiri.Sheet k, float x, float y, int col) {
        float u = k.u;
        k.poly(col, 2, x, y - 16 * u, x + 10 * u, y - 4 * u, x + 4 * u, y - 4 * u, x + 4 * u, y + 10 * u, x - 4 * u, y + 10 * u, x - 4 * u, y - 4 * u, x - 10 * u, y - 4 * u);
    }

    // ───────────────────────────── 기술 그림(네모 판)

    static final int[] SKILL_BG = {0xFFE0662E, 0xFFE0662E, 0xFF3AA090, 0xFF5AB86A, 0xFFD2503A, 0xFF4A3E9A, 0xFFE0662E};

    static void skill(Kiri.Sheet k, int i) {
        float u = k.u, cx = 32 * u, cy = 32 * u;
        k.rrect(4 * u, 4 * u, 60 * u, 60 * u, 8 * u, SKILL_BG[i], 3);
        k.rrect(8 * u, 8 * u, 56 * u, 56 * u, 6 * u, Paper.shade(SKILL_BG[i], 1.12f), 0.5f);
        switch (i) {
            case 0:   // 칼바람: 엇갈린 두 칼
                for (int j = 0; j < 2; j++) {
                    k.c.save();
                    k.c.translate(j == 0 ? 18 * u : 46 * u, 46 * u);
                    k.c.rotate(j == 0 ? 45 : -45);
                    stick(k, SWORD, 0, 36 * u);
                    k.c.restore();
                }
                break;
            case 1:   // 철벽: 방패 + 반짝
                armor(k, 1, 3);
                sparkle(k, cx + 14 * u, cy - 16 * u, 4 * u);
                break;
            case 2: {   // 회오리
                for (int j = 0; j < 4; j++) {
                    float w = (20 - j * 4) * u, y = cy - 16 * u + j * 9 * u;
                    k.oval(cx - w + j * 2 * u, y - 4 * u, cx + w + j * 2 * u, y + 4 * u, j % 2 == 0 ? CREAM : 0xFFC8ECE4, 1.5f);
                }
                break;
            }
            case 3:   // 치유: 십자
                k.poly(CREAM, 2.5f, cx - 6 * u, cy - 20 * u, cx + 6 * u, cy - 20 * u, cx + 6 * u, cy - 6 * u, cx + 20 * u, cy - 6 * u, cx + 20 * u, cy + 6 * u, cx + 6 * u, cy + 6 * u, cx + 6 * u, cy + 20 * u, cx - 6 * u, cy + 20 * u, cx - 6 * u, cy + 6 * u, cx - 20 * u, cy + 6 * u, cx - 20 * u, cy - 6 * u, cx - 6 * u, cy - 6 * u);
                break;
            case 4: {   // 광폭: 붉은 얼굴과 불꽃
                k.poly(0xFFF2C14E, 2, cx - 18 * u, cy + 18 * u, cx - 14 * u, cy - 10 * u, cx - 6 * u, cy - 2 * u, cx, cy - 22 * u, cx + 6 * u, cy - 2 * u, cx + 14 * u, cy - 10 * u, cx + 18 * u, cy + 18 * u);
                k.circle(cx, cy + 6 * u, 12 * u, 0xFFE6B088, 2.5f);
                k.poly(INK, 0.5f, cx - 9 * u, cy + 1 * u, cx - 3 * u, cy + 4 * u, cx - 9 * u, cy + 5 * u);
                k.poly(INK, 0.5f, cx + 9 * u, cy + 1 * u, cx + 3 * u, cy + 4 * u, cx + 9 * u, cy + 5 * u);
                k.rrect(cx - 6 * u, cy + 10 * u, cx + 6 * u, cy + 14 * u, 1.5f * u, 0xFF8E2E28, 0.5f);
                break;
            }
            case 5:   // 낙뢰
                k.circle(cx - 8 * u, cy - 14 * u, 9 * u, 0xFF8A86A0, 2);
                k.circle(cx + 7 * u, cy - 15 * u, 10 * u, 0xFF9A96B0, 2);
                KiriMon.bolt(k, cx - 4 * u, cy - 6 * u, 1.6f);
                break;
            default:   // 내려찍기: 망치와 땅 갈라짐
                k.c.save();
                k.c.translate(44 * u, 46 * u);
                k.c.rotate(-40);
                stick(k, HAMMER, 0, 34 * u);
                k.c.restore();
                k.poly(0xFF5A3D2B, 1, 10 * u, 52 * u, 20 * u, 46 * u, 26 * u, 52 * u, 34 * u, 47 * u, 40 * u, 52 * u, 10 * u, 54 * u);
                break;
        }
    }
}
