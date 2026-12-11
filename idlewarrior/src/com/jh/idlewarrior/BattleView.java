package com.jh.idlewarrior;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LightingColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.util.LruCache;
import android.view.View;

/** 전사와 몬스터의 전투를 일러스트풍으로 그린다. 200x120 좌표계를 뷰 크기에 맞춰 늘려 쓴다. */
public class BattleView extends View {
    public static final float W = 200, H = 120;
    private static final int INK = 0xFF2B2540;
    private static final float GROUND = 104, WX = 62, MX = 146;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final Path path = new Path();
    private final Paint bmp = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private static final LightingColorFilter FLASH = new LightingColorFilter(0xFF808080, 0xFF7F7F7F);
    private final LruCache<String, Bitmap> sprites = new LruCache<>(12);

    public GameState state;

    public BattleView(Context c) {
        super(c);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        text.setTextAlign(Paint.Align.CENTER);
        text.setTypeface(Typeface.DEFAULT_BOLD);
    }

    @Override
    protected void onDraw(Canvas c) {
        if (state == null) return;
        float u = Math.min(getWidth() / W, getHeight() / H);
        c.save();
        c.scale(u, u);
        draw(c, state);
        c.restore();
        postInvalidateDelayed(33);
    }

    private void draw(Canvas c, GameState s) {
        double t = s.time;
        // 바닥
        fill.setColor(0x3A000000);
        r.set(18, GROUND - 7, 182, GROUND + 9);
        c.drawOval(r, fill);

        // 동료 펫 (가장 최근에 합류한 한 마리가 전사 뒤를 따라다닌다)
        if (s.pets() > 0) {
            float pb = (float) Math.sin(t * 3.4 + 1) * 1.6f;
            r.set(4, GROUND - 30 + pb, 36, GROUND + 2 + pb);
            bmp.setColorFilter(null);
            draw(c, "p_" + (s.pets() - 1));
        }

        // 전사
        float lunge = pulse(t - s.atkAnim, 0.28f) * 14;
        float hurt = pulse(t - s.hurtAnim, 0.2f);
        c.save();
        c.translate(lunge - hurt * 4, 0);
        warrior(c, s, t);
        c.restore();

        // 몬스터
        boolean alive = s.monHp > 0;
        if (alive) {
            float bite = pulse(t - s.monAnim, 0.3f) * 14;
            float hit = pulse(t - s.hitAnim, 0.2f);
            c.save();
            c.translate(-bite + hit * 5, 0);
            float sc = s.boss ? 1.3f : 1f;
            c.scale(sc, sc, MX, GROUND);
            monster(c, s, t, hit > 0.3f);
            c.restore();
            bar(c, MX, s.boss ? 20 : 34, 44, (float) (s.monHp / s.monMax), 0xFFFF5470);
        }
        bar(c, WX, 34, 44, (float) (s.hp / s.maxHp()), 0xFF4CD080);

        // 방금 쓴 기술 아이콘
        float ck = (float) ((t - s.castAt) / 1.0);
        if (s.castSkill >= 0 && ck >= 0 && ck < 1) {
            float sz = 26 + pulse(t - s.castAt, 0.25f) * 6;
            r.set(104 - sz / 2, 52 - ck * 8 - sz / 2, 104 + sz / 2, 52 - ck * 8 + sz / 2);
            bmp.setColorFilter(null);
            bmp.setAlpha((int) (255 * Math.min(1, (1 - ck) * 3)));
            draw(c, "s_" + s.castSkill);
            bmp.setAlpha(255);
        }

        // 스테이지 표시 (전사가 말하는 동안에는 같은 자리에 말풍선)
        boolean talking = s.speech != null && t - s.speechAt < 3.2;
        String label = talking ? s.speech
                : GameState.ZONE[s.zone()] + " " + s.stage + (s.boss ? "  BOSS" : "  " + s.kills + "/" + GameState.KILLS_PER_STAGE);
        text.setTextSize(talking ? 9f : 9.5f);
        float half = text.measureText(label) / 2 + 6;
        float cx = talking ? Math.max(half + 2, Math.min(W - half - 2, WX + 14)) : 100;
        r.set(cx - half, 4, cx + half, 18);
        fill.setColor(talking ? 0xF2FFFFFF : s.boss ? 0xE6B3243C : 0xCC2B2540);
        c.drawRoundRect(r, 7, 7, fill);
        if (talking) {
            stroke(INK, 1.2f);
            c.drawRoundRect(r, 7, 7, line);
            path.reset();
            path.moveTo(WX - 3, 17.5f); path.lineTo(WX, 24); path.lineTo(WX + 5, 17.5f);
            fill.setColor(0xFFFFFFFF);
            c.drawPath(path, fill);
            c.drawLine(WX - 3, 18, WX, 24, line);
            c.drawLine(WX, 24, WX + 5, 18, line);
        }
        text.setColor(talking ? INK : Color.WHITE);
        c.drawText(label, cx, 14.4f, text);

        // 숫자 팝업
        for (int i = s.pops.size() - 1; i >= 0; i--) {
            GameState.Pop p = s.pops.get(i);
            float k = (float) ((t - p.born) / (p.big ? 1.4 : 0.9));
            if (k >= 1) { s.pops.remove(i); continue; }
            float x = (p.onMonster ? MX : WX) + ((i * 37) % 21 - 10);
            float y = (p.big ? 30 : 52) - k * 20;
            outlined(c, p.text, x, y, p.big ? 11.5f : 9.5f, p.color, (int) (255 * Math.min(1, (1 - k) * 2.5f)));
        }
    }

    /** 0에서 시작해 중간에 1이 되었다가 0으로 돌아오는 움직임. */
    private static float pulse(double age, float dur) {
        if (age < 0 || age > dur) return 0;
        return (float) Math.sin(age / dur * Math.PI);
    }

    // ---------- 전사 ----------

    private void warrior(Canvas c, GameState s, double t) {
        // 그림은 100x100 좌표계로 그려져 있고, 발이 y=92, 몸 중심이 x=45, 검 손잡이가 (64,66)이다
        final float k = 0.74f;
        float left = WX - 45 * k, top = GROUND + 2 - 92 * k;
        float bob = s.dead ? 0 : (float) Math.sin(t * 3) * 1.2f;
        c.save();
        if (s.dead) c.rotate(-80, WX, GROUND - 13);
        c.translate(0, bob);
        r.set(left, top, left + 100 * k, top + 100 * k);
        bmp.setColorFilter(null);
        draw(c, "w_body");
        boolean sad = s.hunger <= 0 || s.mood <= 0;
        draw(c, s.dead ? "w_face_dead" : sad ? "w_face_sad" : "w_face_normal");
        float swing = s.dead ? 40 : pulse(t - s.atkAnim, 0.28f) * 85;
        c.rotate(swing, left + 64 * k, top + 66 * k);
        draw(c, "w_weapon");
        c.restore();
    }

    private void draw(Canvas c, String name) {
        Bitmap b = sprite(name);
        if (b != null) c.drawBitmap(b, null, r, bmp);
    }

    // ---------- 몬스터 ----------

    private void monster(Canvas c, GameState s, double t, boolean flash) {
        Bitmap b = sprite("m_" + s.monsterKey());
        float size = 62, bob = (float) Math.sin(t * 4) * 1.5f;
        float sq = 1 + (float) Math.sin(t * 5) * 0.03f;
        r.set(MX - size / 2, GROUND + 3 - size + bob, MX + size / 2, GROUND + 3 + bob);
        c.save();
        c.scale(sq, 1 / sq, MX, GROUND);
        bmp.setColorFilter(flash ? FLASH : null);
        if (b != null) c.drawBitmap(b, null, r, bmp);
        c.restore();
        if (s.boss && !s.zoneBoss()) {
            // 일반 스테이지 보스는 왕관을 씌워 구분한다
            float top = r.top - 4;
            path.reset();
            path.moveTo(MX - 10, top + 8);
            path.lineTo(MX - 11, top - 2);
            path.lineTo(MX - 5, top + 3);
            path.lineTo(MX, top - 4);
            path.lineTo(MX + 5, top + 3);
            path.lineTo(MX + 11, top - 2);
            path.lineTo(MX + 10, top + 8);
            path.close();
            fill.setColor(0xFFFFD34D);
            c.drawPath(path, fill);
            stroke(0xFFB8902A, 1.4f);
            c.drawPath(path, line);
        }
    }

    private Bitmap sprite(String key) {
        Bitmap b = sprites.get(key);
        if (b == null) {
            int id = getResources().getIdentifier(key, "drawable", getContext().getPackageName());
            if (id == 0) return null;
            b = BitmapFactory.decodeResource(getResources(), id);
            if (b != null) sprites.put(key, b);
        }
        return b;
    }

    // ---------- 부품 ----------

    private void bar(Canvas c, float cx, float y, float w, float k, int color) {
        k = Math.max(0, Math.min(1, k));
        fill.setColor(0xCC2B2540);
        r.set(cx - w / 2 - 1, y - 1, cx + w / 2 + 1, y + 5);
        c.drawRoundRect(r, 3, 3, fill);
        if (k > 0) {
            fill.setColor(color);
            r.set(cx - w / 2, y, cx - w / 2 + w * k, y + 4);
            c.drawRoundRect(r, 2, 2, fill);
        }
    }

    private void outlined(Canvas c, String s, float x, float y, float size, int color, int alpha) {
        text.setTextSize(size);
        text.setStyle(Paint.Style.STROKE);
        text.setStrokeWidth(2.4f);
        text.setColor(INK);
        text.setAlpha(alpha);
        c.drawText(s, x, y, text);
        text.setStyle(Paint.Style.FILL);
        text.setColor(color);
        text.setAlpha(alpha);
        c.drawText(s, x, y, text);
        text.setAlpha(255);
    }

    private void stroke(int color, float w) {
        line.setColor(color);
        line.setStrokeWidth(w);
    }

    private void gradient(int col, float x, float y, float rad) {
        fill.setColor(col);
        fill.setShader(new RadialGradient(x, y, rad, new int[]{lighten(col, 0.4f), col, darken(col, 0.16f)},
                new float[]{0f, 0.6f, 1f}, Shader.TileMode.CLAMP));
    }

    private void blob(Canvas c, RectF b, int col) {
        gradient(col, b.left + b.width() * 0.35f, b.top + b.height() * 0.3f, Math.max(b.width(), b.height()) * 0.8f);
        c.drawOval(b, fill);
        fill.setShader(null);
        stroke(darken(col, 0.36f), 1.7f);
        c.drawOval(b, line);
    }

    private static int mix(int a, int b, float k) {
        int rr = (int) (Color.red(a) + (Color.red(b) - Color.red(a)) * k);
        int gg = (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * k);
        int bb = (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * k);
        return Color.rgb(rr, gg, bb);
    }

    private static int lighten(int c, float k) { return mix(c, Color.WHITE, k); }

    private static int darken(int c, float k) { return mix(c, 0xFF1E1836, k); }
}
