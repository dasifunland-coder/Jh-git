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
 * 캐릭터는 마스코트 여백이(KiriHero), 몬스터 KiriMon, 장비·아이콘 KiriItem, 효과 KiriFx, 땅 소품 KiriProp.
 *
 * 캐릭터 판 좌표: 판 너비의 45% 지점·높이 90% 지점이 발밑이고 오른쪽을 본다.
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
            b = mon != null ? KiriMon.draw(mon) : heroPart(look, heroPart(name));
            cache.put(ck, b);
        }
        return b;
    }

    /** 여백이 그림 이름의 부분: idle(다 합친 한 장)·icon·torso(몸)·arm(팔)·head_{표정}·dead(접혀 쉼) */
    static String heroPart(String name) {
        String n = name.startsWith("px_") ? name.substring(3) : name;
        int us = n.indexOf('_');
        return us < 0 ? null : n.substring(us + 1);
    }

    private static Bitmap heroPart(String look, String part) {
        if (part.equals("icon")) return KiriHero.icon(look);
        if (part.equals("torso")) return KiriHero.body(look);
        if (part.equals("arm")) return KiriHero.arm(look);
        if (part.equals("dead")) return KiriHero.folded(look);
        if (part.startsWith("head_")) return KiriHero.head(look, part.substring(5));
        return KiriHero.whole(look);
    }

    /** px_c01_idle·px_w_idle·c01_icon·px_c01_head_smile … → 생김새 이름(w, c01…c34). 아니면 null */
    static String heroLook(String name) {
        String n = name.startsWith("px_") ? name.substring(3) : name;
        int us = n.indexOf('_');
        if (us < 0) return null;
        String look = n.substring(0, us), part = n.substring(us + 1);
        boolean px = name.startsWith("px_");
        boolean ok = part.equals("icon") || px && (part.equals("idle") || part.equals("torso") || part.equals("arm") || part.equals("dead")
                || part.startsWith("head_") && java.util.Arrays.asList(KiriHero.FACES).contains(part.substring(5)));
        if (!ok) return null;
        if (look.equals("w")) return look;
        if (look.length() == 3 && look.charAt(0) == 'c') {
            int j = look.charAt(1) - '0', t = look.charAt(2) - '0';
            if (j >= 0 && j <= 3 && t >= 1 && t <= 4) return look;
        }
        return null;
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
