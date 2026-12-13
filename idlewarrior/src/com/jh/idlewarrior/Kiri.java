package com.jh.idlewarrior;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.graphics.Shader;

import java.util.HashMap;
import java.util.Random;

/**
 * 코드로 오려 붙인 종이(키리가미) 그림. 그림 파일 없이 종이 조각(면·번지는 그림자·접힘선·종이 단면·펀치 구멍)을 겹쳐 그린다.
 * 예전 도트 그림과 같은 이름(px_c01_idle 등)으로 부르면 그 자리에 종이 그림을 돌려주므로, 그리는 쪽 코드는 그대로 둔다(Res가 먼저 여기를 본다).
 * 단계: v43 전사(떠돌이 w + 직업 4 × 등급 4). 몬스터·장비·효과는 다음 버전부터. 아직 없는 이름은 null → 도트 그림이 나온다.
 *
 * 캐릭터 판 좌표: 예전 64칸 도트 판과 같게, 판 너비의 45% 지점·높이 90% 지점이 발밑이고 오른쪽을 본다.
 */
public final class Kiri {
    private Kiri() {}

    /** 캐릭터 판 크기(px). 화면에선 약 60~120px로 줄여 그리므로 3배면 충분히 또렷하다 */
    static final int HERO = 192, ICON = 128;
    private static final HashMap<String, Bitmap> cache = new HashMap<>();

    /** 이 이름을 종이 그림으로 그릴 수 있는지 */
    public static boolean can(String name) {
        return heroLook(name) != null || monKey(name) != null || KiriItem.can(name) || KiriFx.can(name) || KiriProp.can(name);
    }

    /** px_m_slime·px_mb_slime → 몬스터 이름(표에 있을 때만) */
    static String monKey(String name) {
        String k = name.startsWith("px_m_") ? name.substring(5) : name.startsWith("px_mb_") ? name.substring(6) : name.startsWith("m_") ? name.substring(2) : null;
        if (k == null || k.endsWith("_atk") || k.contains("_atk_") || k.contains("_walk")) return null;
        return KiriMon.spec(k) != null ? k : null;
    }

    /** 이름에 맞는 종이 그림(없으면 null). 한 번 만든 건 들고 있는다 */
    public static synchronized Bitmap bitmap(String name) {
        String look = heroLook(name), mon = look == null ? monKey(name) : null;
        if (look == null && mon == null) {
            boolean item = KiriItem.can(name), fx = !item && KiriFx.can(name);
            if (!item && !fx && !KiriProp.can(name)) return null;
            String ik = "i:" + (name.startsWith("px_") ? name.substring(3) : name);
            Bitmap b = cache.get(ik);
            if (b == null) cache.put(ik, b = item ? KiriItem.draw(name) : fx ? KiriFx.draw(name) : KiriProp.draw(name));
            return b;
        }
        String ck = mon != null ? "m:" + mon : name;   // 보스 큰 판(px_mb_)도 같은 그림(종이라 키워도 또렷하다)
        Bitmap b = cache.get(ck);
        if (b == null) {
            b = mon != null ? KiriMon.draw(mon) : name.endsWith("_icon") ? heroIcon(look) : hero(look, 0);
            cache.put(ck, b);
        }
        return b;
    }

    /** px_c01_idle·px_w_idle·c01_icon·px_c01_icon → 생김새 이름(w, c01…c34). 아니면 null */
    static String heroLook(String name) {
        String n = name.startsWith("px_") ? name.substring(3) : name;
        int us = n.indexOf('_');
        if (us < 0) return null;
        String look = n.substring(0, us), part = n.substring(us + 1);
        boolean idle = part.equals("idle") && name.startsWith("px_"), icon = part.equals("icon");
        if (!idle && !icon) return null;
        if (look.equals("w")) return look;
        if (look.length() == 3 && look.charAt(0) == 'c') {
            int j = look.charAt(1) - '0', t = look.charAt(2) - '0';
            if (j >= 0 && j <= 3 && t >= 1 && t <= 4) return look;
        }
        return null;
    }

    // ───────────────────────────── 캐릭터

    /** 서 있는 전사 한 장 (pose 0) */
    static Bitmap hero(String look, int pose) {
        Bitmap b = Bitmap.createBitmap(HERO, HERO, Bitmap.Config.ARGB_8888);
        Sheet k = new Sheet(new Canvas(b), HERO / 64f * 0.62f);
        drawHero(k, look, HERO * 0.45f, HERO * 0.90f);
        k.grain(b);
        return b;
    }

    /** 메뉴 아이콘: 가슴 위까지 크게 + 종이 원판 */
    static Bitmap heroIcon(String look) {
        Bitmap b = Bitmap.createBitmap(ICON, ICON, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Sheet k = new Sheet(c, ICON / 64f * 1.15f);
        k.circle(ICON / 2f, ICON / 2f, ICON * 0.44f, 0xFFF3E6CC, 2.2f);
        c.save();
        Path clip = new Path();
        clip.addCircle(ICON / 2f, ICON / 2f, ICON * 0.44f, Path.Direction.CW);
        c.clipPath(clip);
        drawHero(k, look, ICON * 0.45f, ICON * 0.46f + 51 * k.u);
        c.restore();
        k.grain(b);
        return b;
    }

    /** 생김새 설정 */
    static final class Look {
        int job = -1, tier = 0;
        int armor, armorDk, cloth, trim, skin = 0xFFF0C9A0, hair, plume, shield, shieldRim, emblem, blade = 0xFFE9E6DE, glow;
        boolean helm, hood, cape, pauldron, wings, halo, bareChest, axe, bigAxe, magic, roundShield, spiky, crest;
    }

    static Look look(String id) {
        Look L = new Look();
        if (id.equals("w")) {
            L.armor = 0xFF8E97A8; L.armorDk = 0xFF6F778A; L.cloth = 0xFF9E3B3B; L.trim = 0xFFB98A4E; L.plume = 0xFFB43C3C;
            L.shield = 0xFF3F5E9E; L.shieldRim = 0xFFC9CED8; L.emblem = 0xFFF3E6CC; L.helm = true;
            return L;
        }
        int j = id.charAt(1) - '0', t = id.charAt(2) - '0';
        L.job = j; L.tier = t;
        L.cape = t >= 2; L.pauldron = t >= 3; L.crest = t >= 4;
        switch (j) {
            case 0:   // 기사: 푸른 천과 강철, 연(鳶)모양 방패
                L.armor = t >= 4 ? 0xFFB7C0CE : 0xFF98A2B3; L.armorDk = 0xFF6F778A; L.cloth = t >= 3 ? 0xFF2F4C8C : 0xFF3F5E9E;
                L.trim = t >= 3 ? 0xFFD9A84E : 0xFFB0B6C2; L.plume = 0xFF3F5E9E; L.helm = true;
                L.shield = 0xFF3F5E9E; L.shieldRim = t >= 3 ? 0xFFD9A84E : 0xFFC9CED8; L.emblem = 0xFFE9C46A;
                break;
            case 1:   // 광전사: 맨몸·가죽, 도끼, 나무 원방패, 곤두선 머리
                L.bareChest = true; L.spiky = true; L.axe = true; L.bigAxe = t >= 3; L.roundShield = true;
                L.hair = new int[]{0xFFE0662E, 0xFF2E3E8C, 0xFFD2452E, 0xFF2A2420}[t - 1];
                L.skin = t == 3 ? 0xFF8FB8A4 : 0xFFE6B088; L.armor = 0xFF7A5236; L.armorDk = 0xFF5A3D2B;
                L.cloth = 0xFF8E3A2E; L.trim = t >= 3 ? 0xFFD9A84E : 0xFF9C8B78; L.shield = 0xFF8A5E3A; L.shieldRim = 0xFF6E6A70; L.emblem = 0xFF5A3D2B;
                L.cape = false;
                break;
            case 2:   // 성기사: 흰 금빛 갑옷, 붉은 방패, 날개·후광
                L.armor = t >= 4 ? 0xFFE9C46A : 0xFFE9E1CC; L.armorDk = t >= 4 ? 0xFFC0973E : 0xFFC9BFA6; L.cloth = 0xFFB43C3C;
                L.trim = 0xFFD9A84E; L.hair = 0xFFF0D07A; L.plume = 0xFFF3E6CC; L.helm = t == 2;
                L.shield = t >= 4 ? 0xFFE9C46A : 0xFFB43C3C; L.shieldRim = 0xFFD9A84E; L.emblem = 0xFFF3E6CC;
                L.wings = t >= 3; L.halo = t >= 3 || t == 1; L.blade = 0xFFF6EFD8; L.glow = 0xFFFFF0B8;
                break;
            default:  // 마검사: 보랏빛 두건, 빛나는 마검, 작은 방패
                L.armor = t >= 4 ? 0xFFE0B04A : t == 2 ? 0xFF4A4660 : 0xFF6E5A8E; L.armorDk = 0xFF3A2E52; L.cloth = 0xFF5B3F8A;
                L.trim = t >= 3 ? 0xFFD9A84E : 0xFF9C8BC0; L.hair = 0xFF4A3466; L.hood = t != 2; L.helm = t == 2; L.plume = 0xFF7A5AB0;
                L.magic = true; L.blade = 0xFFE6D2FF; L.glow = 0xFFC77DFF; L.roundShield = true;
                L.shield = 0xFF6E6A80; L.shieldRim = 0xFFB0B6C2; L.emblem = 0xFFC77DFF;
                break;
        }
        return L;
    }

    /** 발밑 (x, y)에 오른쪽 보는 전사. 단위는 k.u (예전 도트 1칸쯤) */
    static void drawHero(Sheet k, String id, float x, float y) {
        Look L = look(id);
        float u = k.u;
        // 날개(맨 뒤)
        if (L.wings) {
            for (int s = 0; s < 2; s++) {
                float ox = s == 0 ? -4 * u : 2 * u;
                int col = s == 0 ? 0xFFD9D2C2 : 0xFFF6F1E4;
                Path w = new Path();
                w.moveTo(x + ox, y - 40 * u);
                w.cubicTo(x + ox - 14 * u, y - 62 * u, x + ox - 30 * u, y - 58 * u, x + ox - 34 * u, y - 50 * u);
                w.lineTo(x + ox - 26 * u, y - 46 * u);
                w.lineTo(x + ox - 30 * u, y - 40 * u);
                w.lineTo(x + ox - 20 * u, y - 37 * u);
                w.lineTo(x + ox - 22 * u, y - 31 * u);
                w.quadTo(x + ox - 8 * u, y - 30 * u, x + ox, y - 34 * u);
                w.close();
                k.sheet(w, col, 2);
            }
        }
        // 망토(뒤)
        if (L.cape || id.equals("w")) {
            int cc = id.equals("w") ? 0xFF7E2E36 : Paper.shade(L.cloth, 0.8f);
            k.poly(cc, 2.5f, x - 6 * u, y - 42 * u, x + 4 * u, y - 42 * u, x - 3 * u, y - 5 * u, x - 19 * u, y - 3 * u);
        }
        // 큰 도끼·마검은 등 뒤로 비스듬히 메지 않고 손에 든다 → 무기는 몸 뒤 손(오른쪽)에서 그린다
        weapon(k, L, x + 11 * u, y - 31 * u);
        // 다리·신발
        int leg = L.bareChest ? L.armor : L.armorDk;
        k.rrect(x - 7 * u, y - 19 * u, x - 1.5f * u, y - 4 * u, 2 * u, leg, 1.5f);
        k.rrect(x + 1.5f * u, y - 19 * u, x + 7 * u, y - 4 * u, 2 * u, leg, 1.5f);
        int boot = L.job == 2 || (L.job == 0 && L.tier >= 3) ? L.armorDk : 0xFF5A3D2B;
        k.rrect(x - 9 * u, y - 7 * u, x - 0.5f * u, y, 2 * u, boot, 1.5f);
        k.rrect(x + 1 * u, y - 7 * u, x + 10 * u, y, 2 * u, boot, 1.5f);
        // 몸통
        Path body = new Path();
        body.moveTo(x - 10 * u, y - 40 * u);
        body.quadTo(x, y - 43 * u, x + 10 * u, y - 40 * u);
        body.lineTo(x + 9 * u, y - 19 * u);
        body.quadTo(x, y - 16 * u, x - 9 * u, y - 19 * u);
        body.close();
        if (L.bareChest) {
            k.sheet(body, L.skin, 2.5f);
            k.poly(Paper.shade(L.skin, 0.85f), 0.5f, x - 1 * u, y - 36 * u, x + 1 * u, y - 36 * u, x + 0.6f * u, y - 26 * u, x - 0.6f * u, y - 26 * u);
            k.poly(0xFF5A3D2B, 1.2f, x - 9 * u, y - 40 * u, x - 6 * u, y - 40 * u, x + 9 * u, y - 23 * u, x + 6 * u, y - 21 * u);   // 어깨띠
        } else {
            k.sheet(body, L.armor, 2.5f);
            if (L.hood || L.job == 0 || L.job == 2) {   // 앞자락(천)
                k.poly(L.cloth, 1.5f, x - 5 * u, y - 36 * u, x + 5 * u, y - 36 * u, x + 6 * u, y - 13 * u, x, y - 10 * u, x - 6 * u, y - 13 * u);
                if (L.job == 0 || L.job == 2) k.poly(L.trim, 0.8f, x - 1.2f * u, y - 33 * u, x + 1.2f * u, y - 33 * u, x + 1.2f * u, y - 15 * u, x - 1.2f * u, y - 15 * u);
                if (L.job == 2) k.poly(L.trim, 0.8f, x - 4 * u, y - 29 * u, x + 4 * u, y - 29 * u, x + 4 * u, y - 26.6f * u, x - 4 * u, y - 26.6f * u);
            }
        }
        k.rrect(x - 10 * u, y - 23 * u, x + 10 * u, y - 19.5f * u, 1.5f * u, L.bareChest ? 0xFF3B2A1E : 0xFF5A3D2B, 1.2f);
        k.rrect(x - 2 * u, y - 23.5f * u, x + 2 * u, y - 19 * u, 1 * u, L.trim, 1);
        if (L.pauldron && !L.bareChest) {
            k.oval(x - 13 * u, y - 44 * u, x - 3 * u, y - 36 * u, L.armor, 2);
            k.oval(x + 3 * u, y - 44 * u, x + 13 * u, y - 36 * u, L.armor, 2);
            k.rrect(x - 13 * u, y - 38.5f * u, x - 3 * u, y - 37 * u, 0.8f * u, L.trim, 0.6f);
            k.rrect(x + 3 * u, y - 38.5f * u, x + 13 * u, y - 37 * u, 0.8f * u, L.trim, 0.6f);
        } else if (L.bareChest && L.tier >= 2) {
            k.oval(x + 3 * u, y - 44 * u, x + 13 * u, y - 37 * u, L.armor, 2);   // 한쪽 가죽 어깨받이
            k.circle(x + 8 * u, y - 40.5f * u, 1 * u, L.trim, 0.5f);
        }
        // 손(무기 쥔 손)
        k.circle(x + 11 * u, y - 31 * u, 2.6f * u, L.bareChest ? L.skin : L.armorDk, 1.2f);
        // 머리
        head(k, L, x + 1 * u, y - 51 * u);
        // 방패(앞)
        shield(k, L, x - 8 * u, y - 30 * u);
    }

    private static void head(Sheet k, Look L, float hx, float hy) {
        float u = k.u;
        // 뒤 머리카락·두건 뒷자락·깃털
        if (L.hood) {
            Path hood = new Path();
            hood.moveTo(hx - 12 * u, hy + 8 * u);
            hood.quadTo(hx - 15 * u, hy - 12 * u, hx + 1 * u, hy - 13 * u);
            hood.quadTo(hx + 13 * u, hy - 12 * u, hx + 12 * u, hy + 8 * u);
            hood.close();
            k.sheet(hood, L.cloth, 2.5f);
            if (L.tier == 1) {   // 고양이 귀 두건
                k.poly(L.cloth, 1.5f, hx - 9 * u, hy - 8 * u, hx - 10 * u, hy - 17 * u, hx - 3 * u, hy - 11 * u);
                k.poly(L.cloth, 1.5f, hx + 4 * u, hy - 11 * u, hx + 10 * u, hy - 18 * u, hx + 10 * u, hy - 8 * u);
            }
        } else if (!L.helm) {
            if (L.spiky) {
                Path h = new Path();
                h.moveTo(hx - 10 * u, hy + 2 * u);
                float[] sp = {-14, -6, -12, -14, -6, -11, -4, -20, 1, -12, 5, -19, 7, -11, 13, -15, 10, -5, 12, 0};
                for (int i = 0; i < sp.length; i += 2) h.lineTo(hx + sp[i] * u, hy + sp[i + 1] * u);
                h.close();
                k.sheet(h, L.hair, 2.2f);
            } else {
                k.circle(hx - 1 * u, hy - 1.5f * u, 10.5f * u, L.hair, 2.2f);
                k.poly(L.hair, 1.5f, hx - 10 * u, hy - 2 * u, hx - 11 * u, hy + 9 * u, hx - 5 * u, hy + 4 * u);
            }
        }
        if (L.helm) {
            // 투구 + 깃털
            Path plume = new Path();
            plume.moveTo(hx - 2 * u, hy - 8 * u);
            plume.quadTo(hx - 13 * u, hy - 18 * u, hx - 17 * u, hy - 4 * u);
            plume.quadTo(hx - 9 * u, hy - 10 * u, hx - 2 * u, hy - 4 * u);
            plume.close();
            k.sheet(plume, L.plume, 2);
            int hc = L.job == 3 ? L.armor : L.job == 2 ? L.armor : L.job == 0 && L.tier >= 4 ? 0xFFC6CEDA : 0xFFA9B2C0;
            k.circle(hx, hy, 9.5f * u, hc, 2.5f);
            k.rrect(hx - 9 * u, hy + 1 * u, hx + 10 * u, hy + 4.5f * u, 1.5f * u, Paper.shade(hc, 0.85f), 1.2f);
            k.hole(hx + 4 * u, hy - 2 * u, 1.6f * u, 0xFF1E1A26);
            k.hole(hx + 8 * u, hy - 2 * u, 1.3f * u, 0xFF1E1A26);
            k.poly(Paper.shade(hc, 0.85f), 0.6f, hx - 0.8f * u, hy - 9.5f * u, hx + 0.8f * u, hy - 9.5f * u, hx + 0.8f * u, hy + 1 * u, hx - 0.8f * u, hy + 1 * u);
            if (L.crest) k.poly(L.trim, 1.5f, hx - 5 * u, hy - 8 * u, hx - 3 * u, hy - 14 * u, hx, hy - 10 * u, hx + 3 * u, hy - 15 * u, hx + 5 * u, hy - 8 * u);
        } else {
            // 얼굴
            k.circle(hx + 1.5f * u, hy + 1 * u, 8 * u, L.hood ? 0xFF2A2238 : L.skin, 2);   // 두건 속은 그늘(눈만 빛난다)
            if (L.hood) {   // 두건 그늘 속 빛나는 눈
                k.hole(hx + 4 * u, hy + 1 * u, 1.4f * u, 0xFF1E1A26);
                k.hole(hx + 8 * u, hy + 1 * u, 1.4f * u, 0xFF1E1A26);
                k.dot(hx + 4 * u, hy + 0.8f * u, 1.0f * u, L.glow);
                k.dot(hx + 8 * u, hy + 0.8f * u, 1.0f * u, L.glow);
                // 두건 앞자락(얼굴 테두리)
                Path rim = new Path();
                rim.addCircle(hx + 1.5f * u, hy + 1 * u, 10 * u, Path.Direction.CW);
                Path in = new Path();
                in.addCircle(hx + 3 * u, hy + 2 * u, 7.5f * u, Path.Direction.CW);
                rim.op(in, Path.Op.DIFFERENCE);
                k.sheet(rim, Paper.shade(L.cloth, 1.1f), 1.5f);
            } else {
                k.hole(hx + 4 * u, hy + 1 * u, 1.3f * u, 0xFF1E1A26);
                k.hole(hx + 8.2f * u, hy + 1 * u, 1.3f * u, 0xFF1E1A26);
                k.dot(hx + 6 * u, hy + 5 * u, 1.6f * u, 0x40B04848);   // 볼
                if (L.spiky) k.poly(L.hair, 1.5f, hx - 6 * u, hy - 8 * u, hx + 9 * u, hy - 8 * u, hx + 10 * u, hy - 3 * u, hx + 4 * u, hy - 5 * u, hx - 2 * u, hy - 3 * u);
                else k.poly(L.hair, 1.5f, hx - 7 * u, hy - 8 * u, hx + 9 * u, hy - 7 * u, hx + 10 * u, hy - 2 * u, hx + 3 * u, hy - 4 * u, hx - 4 * u, hy - 1 * u);
                if (L.job == 1 && L.tier >= 4) k.rrect(hx - 7 * u, hy - 5 * u, hx + 10 * u, hy - 2.6f * u, 1 * u, 0xFFB43C3C, 1);   // 붉은 머리띠
            }
        }
        if (L.halo) {
            Path ring = new Path();
            RectF o = new RectF(hx - 8 * u, hy - 18 * u, hx + 8 * u, hy - 13 * u);
            ring.addOval(o, Path.Direction.CW);
            Path in = new Path();
            in.addOval(new RectF(hx - 6 * u, hy - 17 * u, hx + 6 * u, hy - 14 * u), Path.Direction.CW);
            ring.op(in, Path.Op.DIFFERENCE);
            k.sheet(ring, 0xFFF2CB5E, 2);
        }
    }

    private static void shield(Sheet k, Look L, float sx, float sy) {
        float u = k.u;
        float big = L.tier >= 4 ? 1.12f : 1f;
        if (L.roundShield) {
            float r = (L.job == 3 ? 7 : 8.5f) * u * big;
            k.circle(sx, sy, r, L.shieldRim, 3);
            k.circle(sx, sy, r * 0.8f, L.shield, 1);
            if (L.job == 1) for (int i = -1; i <= 1; i++) k.poly(Paper.shade(L.shield, 0.85f), 0, sx + i * r * 0.4f - 0.4f * u, sy - r * 0.75f, sx + i * r * 0.4f + 0.4f * u, sy - r * 0.75f, sx + i * r * 0.4f + 0.4f * u, sy + r * 0.75f, sx + i * r * 0.4f - 0.4f * u, sy + r * 0.75f);
            k.circle(sx, sy, r * 0.25f, L.emblem, 1);
            return;
        }
        float w = 9 * u * big, h = 11 * u * big;
        Path p = new Path();
        p.moveTo(sx - w, sy - h);
        p.lineTo(sx + w, sy - h);
        p.lineTo(sx + w, sy);
        p.quadTo(sx + w * 0.7f, sy + h * 0.8f, sx, sy + h * 1.2f);
        p.quadTo(sx - w * 0.7f, sy + h * 0.8f, sx - w, sy);
        p.close();
        k.sheet(p, L.shieldRim, 3);
        Path q = new Path();
        float w2 = w * 0.78f, h2 = h * 0.8f;
        q.moveTo(sx - w2, sy - h2);
        q.lineTo(sx + w2, sy - h2);
        q.lineTo(sx + w2, sy);
        q.quadTo(sx + w2 * 0.7f, sy + h2 * 0.8f, sx, sy + h2 * 1.2f);
        q.quadTo(sx - w2 * 0.7f, sy + h2 * 0.8f, sx - w2, sy);
        q.close();
        k.sheet(q, L.shield, 1);
        if (L.job == 2 || L.job == 0) {   // 십자 문장
            k.poly(L.emblem, 0.8f, sx - 1.2f * u, sy - 7 * u, sx + 1.2f * u, sy - 7 * u, sx + 1.2f * u, sy + 8 * u, sx - 1.2f * u, sy + 8 * u);
            k.poly(L.emblem, 0.8f, sx - 5 * u, sy - 3 * u, sx + 5 * u, sy - 3 * u, sx + 5 * u, sy - 0.6f * u, sx - 5 * u, sy - 0.6f * u);
        } else {
            k.poly(L.emblem, 0.8f, sx, sy - 6 * u, sx + 4 * u, sy, sx, sy + 6 * u, sx - 4 * u, sy);
        }
    }

    private static void weapon(Sheet k, Look L, float hx, float hy) {
        float u = k.u;
        Canvas c = k.c;
        c.save();
        c.rotate(L.axe ? 18 : 28, hx, hy);   // 칼끝이 앞(오른쪽 위)으로 나오게
        if (L.axe) {
            float len = L.bigAxe ? 34 : 26;
            k.rrect(hx - 1.6f * u, hy - len * u, hx + 1.6f * u, hy + 6 * u, 1.5f * u, 0xFF8A5E3A, 2);
            Path b = new Path();
            float top = hy - len * u;
            b.moveTo(hx + 1 * u, top + 2 * u);
            b.quadTo(hx + 14 * u, top - 4 * u, hx + 13 * u, top + 8 * u);
            b.quadTo(hx + 12 * u, top + 15 * u, hx + 1 * u, top + 11 * u);
            b.close();
            k.sheet(b, 0xFFB7BCC6, 2.5f);
            if (L.bigAxe) {
                Path b2 = new Path();
                b2.moveTo(hx - 1 * u, top + 2 * u);
                b2.quadTo(hx - 14 * u, top - 4 * u, hx - 13 * u, top + 8 * u);
                b2.quadTo(hx - 12 * u, top + 15 * u, hx - 1 * u, top + 11 * u);
                b2.close();
                k.sheet(b2, 0xFFA9AEB8, 2.5f);
            }
            if (L.tier >= 3) k.rrect(hx - 2.2f * u, top + 4 * u, hx + 2.2f * u, top + 9 * u, 1 * u, L.trim, 1);
        } else {
            float len = L.tier >= 3 || L.job == 2 ? 31 : 27;
            if (L.magic || L.glow != 0) {   // 칼날을 감싸는 빛(반투명 종이)
                Path g = new Path();
                g.addRoundRect(new RectF(hx - 4.5f * u, hy - (len + 9) * u, hx + 4.5f * u, hy - 3 * u), 4 * u, 4 * u, Path.Direction.CW);
                k.sheet(g, (L.glow & 0x00FFFFFF) | 0x77000000, 0);
            }
            k.rrect(hx - 1.6f * u, hy - 3 * u, hx + 1.6f * u, hy + 5 * u, 1.2f * u, 0xFF5A3D2B, 1.5f);
            k.rrect(hx - 6 * u, hy - 5 * u, hx + 6 * u, hy - 2.5f * u, 1 * u, L.job == 0 && L.tier < 3 ? 0xFFB0B6C2 : 0xFFD9A84E, 1.5f);
            k.poly(L.blade, 2.5f, hx - 1.8f * u, hy - 5 * u, hx + 1.8f * u, hy - 5 * u, hx + 1.8f * u, hy - len * u, hx, hy - (len + 5) * u, hx - 1.8f * u, hy - len * u);
            k.poly(Paper.shade(L.blade, 0.86f), 0, hx, hy - 5 * u, hx + 1.8f * u, hy - 5 * u, hx + 1.8f * u, hy - len * u, hx, hy - (len + 5) * u);
        }
        c.restore();
    }

    // ───────────────────────────── 종이 한 장 그리기 도구

    static final class Sheet {
        final Canvas c;
        final float u;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), sh = new Paint(Paint.ANTI_ALIAS_FLAG), rim = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF b = new RectF();

        Sheet(Canvas c, float u) {
            this.c = c;
            this.u = u;
            rim.setStyle(Paint.Style.STROKE);
        }

        /** 오린 종이 한 장: 아래로 번진 그림자 + 면 + 위 밝음/아래 어두움 접힘 + 가는 종이 단면 */
        void sheet(Path pa, int col, float lift) {
            if (lift > 0) {
                sh.setColor(0x60140C1E);
                sh.setMaskFilter(new BlurMaskFilter(Math.max(0.5f, lift * 1.2f * u), BlurMaskFilter.Blur.NORMAL));
                c.save();
                c.translate(lift * 0.3f * u, lift * 0.8f * u);
                c.drawPath(pa, sh);
                c.restore();
            }
            p.setShader(null);
            p.setColor(col);
            c.drawPath(pa, p);
            if ((col >>> 24) < 0xF0) return;   // 반투명 빛 종이는 접힘·단면 없이
            pa.computeBounds(b, true);
            c.save();
            c.clipPath(pa);
            p.setShader(new LinearGradient(0, b.top, 0, b.bottom, new int[]{0x30FFFFFF, 0x08FFFFFF, 0x00000000, 0x22000000},
                    new float[]{0, 0.49f, 0.51f, 1}, Shader.TileMode.CLAMP));
            c.drawRect(b, p);
            p.setShader(null);
            c.restore();
            rim.setStrokeWidth(Math.max(0.8f, 0.45f * u));
            rim.setColor(Paper.shade(col, 1.25f));
            rim.setAlpha(150);
            c.drawPath(pa, rim);
        }

        void circle(float x, float y, float r, int col, float lift) {
            Path pa = new Path();
            pa.addCircle(x, y, r, Path.Direction.CW);
            sheet(pa, col, lift);
        }

        void oval(float l, float t, float r, float bt, int col, float lift) {
            Path pa = new Path();
            pa.addOval(new RectF(l, t, r, bt), Path.Direction.CW);
            sheet(pa, col, lift);
        }

        void rrect(float l, float t, float r, float bt, float rad, int col, float lift) {
            Path pa = new Path();
            pa.addRoundRect(new RectF(l, t, r, bt), rad, rad, Path.Direction.CW);
            sheet(pa, col, lift);
        }

        void poly(int col, float lift, float... xy) {
            Path pa = new Path();
            pa.moveTo(xy[0], xy[1]);
            for (int i = 2; i < xy.length; i += 2) pa.lineTo(xy[i], xy[i + 1]);
            pa.close();
            sheet(pa, col, lift);
        }

        void dot(float x, float y, float r, int col) {
            p.setShader(null);
            p.setColor(col);
            c.drawCircle(x, y, r, p);
        }

        /** 펀치로 뚫은 구멍(눈): 아래 종이가 비쳐 어둡고 위쪽 가장자리에 살짝 그림자 */
        void hole(float x, float y, float r, int under) {
            dot(x, y, r, under);
            c.save();
            Path cl = new Path();
            cl.addCircle(x, y, r, Path.Direction.CW);
            c.clipPath(cl);
            p.setColor(0x55000000);
            c.drawCircle(x, y - r * 0.55f, r, p);
            c.restore();
        }

        /** 다 그린 그림 위에만 옅은 종이결 */
        void grain(Bitmap bm) {
            Paint g = new Paint();
            g.setShader(new BitmapShader(grainTile(), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));
            g.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP));
            g.setAlpha(140);
            new Canvas(bm).drawRect(0, 0, bm.getWidth(), bm.getHeight(), g);
        }
    }

    private static Bitmap grain;

    static synchronized Bitmap grainTile() {
        if (grain == null) {
            int n = 64;
            int[] px = new int[n * n];
            Random g = new Random(5);
            for (int i = 0; i < px.length; i++) {
                float v = (float) g.nextGaussian();
                int a = Math.min(34, (int) (Math.abs(v) * 11));
                px[i] = (a << 24) | (v > 0 ? 0xFFFFFF : 0x2A1E10);
            }
            grain = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
            grain.setPixels(px, 0, n, 0, 0, n, n);
        }
        return grain;
    }
}
