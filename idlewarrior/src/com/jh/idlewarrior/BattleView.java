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
    private static final float GROUND = GameState.GROUND, WX = GameState.WX;
    private static final LightingColorFilter GOLD = new LightingColorFilter(0xFFFFE08A, 0xFF503000);
    private static final LightingColorFilter CHARGE = new LightingColorFilter(0xFFFF6060, 0xFF600000);
    private static final LightingColorFilter RAGE = new LightingColorFilter(0xFFFFB0A0, 0xFF200000);
    private static final LightingColorFilter STUN = new LightingColorFilter(0xFF9090FF, 0xFF202040);
    private final java.util.ArrayList<GameState.Mon> order = new java.util.ArrayList<>();

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final Path path = new Path();
    private final Paint bmp = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private static final LightingColorFilter FLASH = new LightingColorFilter(0xFF808080, 0xFF7F7F7F);
    private final LruCache<String, Bitmap> sprites = new LruCache<>(90);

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
        // 치명타나 기술이 꽂히면 화면이 잠깐 흔들린다
        float sh = pulse(t - s.shakeAt, 0.22f);
        c.save();
        if (sh > 0) c.translate((float) Math.sin(t * 90) * 2.6f * sh, (float) Math.cos(t * 70) * 1.6f * sh);

        // 바닥
        fill.setColor(0x3A000000);
        if (s.travel) r.set(WX - 24, GROUND - 4, WX + 24, GROUND + 6); else r.set(6, GROUND - 7, 194, GROUND + 9);
        c.drawOval(r, fill);

        // 광폭화 중에는 불꽃 기운이 감돈다
        if (t < s.berserkUntil && !s.dead) {
            float a = 0.55f + 0.25f * (float) Math.sin(t * 9);
            r.set(WX - 30, GROUND - 52, WX + 30, GROUND + 8);
            bmp.setColorFilter(null);
            bmp.setAlpha((int) (255 * a));
            draw(c, "fx_rage");
            bmp.setAlpha(255);
        }

        if (t < s.guardUntil && !s.dead) {
            // 철벽: 푸른 보호막
            float gr = 30 + 2 * (float) Math.sin(t * 8);
            fill.setColor(0x553F8CFF);
            c.drawCircle(WX, GROUND - 26, gr, fill);
            stroke(0xCC9FD0FF, 1.6f);
            c.drawCircle(WX, GROUND - 26, gr, line);
        }
        if (s.feverOn() && !s.dead) {
            float a = 0.6f + 0.3f * (float) Math.sin(t * 12);
            float g = 34 + 3 * (float) Math.sin(t * 7);
            r.set(WX - g, GROUND - 2 * g + 8, WX + g, GROUND + 8);
            bmp.setColorFilter(null);
            bmp.setAlpha((int) (255 * a));
            draw(c, "fx_fever");
            bmp.setAlpha(255);
        }

        // 날아가는 몬스터
        for (GameState.Corpse k : s.corpses) {
            float age = (float) (t - k.born);
            if (age < 0 || age > 0.8f) continue;
            float cx = k.x + k.vx * age, cy = GROUND - k.size / 2 + k.y + k.vy * age + 420 * age * age;
            Bitmap b = sprite("m_" + k.key + "_h");
            if (b == null) b = sprite("m_" + k.key);
            if (b == null) continue;
            c.save();
            c.rotate(k.side * age * 900, cx, cy);
            c.scale(k.side < 0 ? -1 : 1, 1, cx, cy);
            r.set(cx - k.size / 2, cy - k.size / 2, cx + k.size / 2, cy + k.size / 2);
            bmp.setColorFilter(k.golden ? GOLD : null);
            bmp.setAlpha((int) (255 * Math.min(1, (0.8f - age) * 4)));
            c.drawBitmap(b, null, r, bmp);
            bmp.setAlpha(255);
            bmp.setColorFilter(null);
            c.restore();
        }

        for (int i = 2; i >= 0; i--) if (s.allyLv(i) > 0) ally(c, s, i, t);

        // 몬스터: 뒷줄부터 그려서 앞줄이 위에 오게 한다
        order.clear();
        order.addAll(s.mons);
        for (int i = 1; i < order.size(); i++) {
            GameState.Mon m = order.get(i);
            int j = i - 1;
            while (j >= 0 && order.get(j).lane > m.lane) { order.set(j + 1, order.get(j)); j--; }
            order.set(j + 1, m);
        }
        for (GameState.Mon m : order) monster(c, s, m, t);

        if (s.travel && !s.dead) {
            // 걸어가는 뒤로 흙먼지가 인다
            for (int i = 0; i < 3; i++) {
                float k = (float) ((t * 2.2 + i / 3.0) % 1);
                fill.setColor(Color.argb((int) (120 * (1 - k)), 190, 170, 140));
                c.drawCircle(WX - s.face * (14 + k * 22), GROUND - 1 - k * 6, 2.5f + k * 4, fill);
            }
        }

        // 전사 (치는 몬스터 쪽을 바라본다)
        float lunge = pulse(t - s.atkAnim, 0.2f) * 10;
        float hurt = pulse(t - s.hurtAnim, 0.2f);
        c.save();
        c.scale(s.face, 1, WX, 0);
        if (s.pets() > 0) {
            // 가장 최근에 합류한 동료 펫이 등 뒤에서 따라다닌다
            float pb = (float) Math.sin(t * 3.4 + 1) * 1.6f;
            r.set(WX - 44, GROUND - 22 + pb, WX - 20, GROUND + 2 + pb);
            bmp.setColorFilter(null);
            // 영혼석이 모이면 펫이 자란 모습으로 바뀐다 (그 단계 그림이 없으면 아기 모습)
            String pk = "p_" + (s.pets() - 1);
            if (s.petStage() > 1 && sprite(pk + "_" + s.petStage()) != null) { pk += "_" + s.petStage(); r.inset(-3, -3); r.offset(0, -3); }
            draw(c, pk);
        }
        c.translate(lunge - hurt * 4, 0);
        warrior(c, s, t);
        c.restore();
        bar(c, WX, GROUND - 60, 36, (float) (s.hp / s.maxHp()), 0xFF4CD080);
        // 피버 게이지: 때릴수록 차고, 가득 차면 피버가 터진다
        float fk = s.feverOn() ? (float) ((s.feverUntil - t) / 8) : s.fever / (float) GameState.FEVER_HITS;
        fill.setColor(0xCC2B2540);
        r.set(WX - 18, GROUND - 54, WX + 18, GROUND - 51.5f);
        c.drawRoundRect(r, 1.5f, 1.5f, fill);
        fill.setColor(s.feverOn() ? 0xFFFF8A1F : 0xFFFFD34D);
        r.set(WX - 18, GROUND - 54, WX - 18 + 36 * Math.max(0, Math.min(1, fk)), GROUND - 51.5f);
        c.drawRoundRect(r, 1.5f, 1.5f, fill);

        // 동료가 쏜 화살과 마법
        for (GameState.Shot h : s.shots) {
            float k = (float) ((t - h.born) / h.dur);
            if (k < 0 || k >= 1) continue;
            float x = h.x0 + (h.x1 - h.x0) * k, y = h.y0 + (h.y1 - h.y0) * k - (float) Math.sin(k * Math.PI) * 8;
            r.set(x - 11, y - 11, x + 11, y + 11);
            bmp.setColorFilter(null);
            c.save();
            c.scale(h.x1 < h.x0 ? -1 : 1, 1, x, y);
            draw(c, h.key);
            c.restore();
        }

        // 이펙트
        for (GameState.Fx f : s.fxs) {
            float k = (float) ((t - f.born) / f.dur);
            if (k < 0 || k >= 1) continue;
            float sz = f.size * (0.55f + 0.55f * (float) Math.sqrt(k));
            float y = f.y - (f.rise ? k * 12 : 0);
            r.set(f.x - sz / 2, y - sz / 2, f.x + sz / 2, y + sz / 2);
            bmp.setColorFilter(null);
            bmp.setAlpha((int) (255 * Math.min(1, (1 - k) * 2.2f)));
            c.save();
            if (f.flip) c.scale(-1, 1, f.x, 0);
            draw(c, f.key);
            c.restore();
            bmp.setAlpha(255);
        }
        c.restore();

        // 큰 기술이 꽂히면 화면이 하얗게 번쩍인다
        float fl = (float) ((t - s.flashAt) / 0.18);
        if (fl >= 0 && fl < 1) {
            fill.setColor(Color.argb((int) (110 * (1 - fl)), 255, 255, 255));
            c.drawRect(0, 0, W, H, fill);
        }

        // 방금 쓴 기술 아이콘
        float ck = (float) ((t - s.castAt) / 1.0);
        if (s.castSkill >= 0 && ck >= 0 && ck < 1) {
            float sz = 20 + pulse(t - s.castAt, 0.25f) * 6;
            r.set(16 - sz / 2, 34 - sz / 2, 16 + sz / 2, 34 + sz / 2);
            bmp.setColorFilter(null);
            bmp.setAlpha((int) (255 * Math.min(1, (1 - ck) * 3)));
            draw(c, s.castSkill == 7 ? "c" + s.job + "1_icon" : "s_" + s.castSkill);
            bmp.setAlpha(255);
        }

        // 연속 타격 수
        if (s.combo >= 5 && t - s.comboAt < 2.5 && !s.dead) {
            float bump = pulse(t - s.comboAt, 0.18f);
            text.setTextAlign(Paint.Align.RIGHT);
            outlined(c, s.combo + " HIT", 196, 33, 9.5f + bump * 3 + Math.min(3, s.combo / 40f), s.combo >= 50 ? 0xFFFF6B4A : 0xFFFFC21F, 255);
            text.setTextAlign(Paint.Align.CENTER);
        }

        // 스테이지 표시 (전사가 말하는 동안에는 같은 자리에 말풍선)
        boolean talking = s.speech != null && t - s.speechAt < 3.2;
        String label = talking ? s.speech
                : GameState.ZONE[s.zone()] + " " + s.stage + (s.boss ? "  BOSS" : s.travel ? "  이동 중…" : s.holdAtk > 0 ? "  수련 중 " + s.kills + "/" + s.killsNeed() : s.feverOn() ? "  FEVER x2" : "  " + s.kills + "/" + s.killsNeed());
        text.setTextSize(talking ? 9f : 9.5f);
        float half = text.measureText(label) / 2 + 6;
        float cx = talking ? Math.max(half + 2, Math.min(W - half - 2, WX)) : 100;
        r.set(cx - half, 4, cx + half, 18);
        fill.setColor(talking ? 0xF2FFFFFF : s.boss ? 0xE6B3243C : s.feverOn() ? 0xE6E08A00 : 0xCC2B2540);
        c.drawRoundRect(r, 7, 7, fill);
        if (talking) {
            stroke(INK, 1.2f);
            c.drawRoundRect(r, 7, 7, line);
            path.reset();
            path.moveTo(WX - 4, 17.5f); path.lineTo(WX, 24); path.lineTo(WX + 4, 17.5f);
            fill.setColor(0xFFFFFFFF);
            c.drawPath(path, fill);
            c.drawLine(WX - 4, 18, WX, 24, line);
            c.drawLine(WX, 24, WX + 4, 18, line);
        }
        text.setColor(talking ? INK : Color.WHITE);
        c.drawText(label, cx, 14.4f, text);

        // 숫자 팝업
        for (int i = s.pops.size() - 1; i >= 0; i--) {
            GameState.Pop p = s.pops.get(i);
            float k = (float) ((t - p.born) / (p.big ? 1.2 : 0.8));
            if (k >= 1) { s.pops.remove(i); continue; }
            float x = Math.max(14, Math.min(W - 14, p.x + ((i * 37) % 17 - 8)));
            float y = (p.big ? 40 : 56) - k * 20;
            float grow = p.big ? 1 + pulse(t - p.born, 0.2f) * 0.5f : 1;
            outlined(c, p.text, x, y, (p.big ? 11f : 9f) * grow, p.color, (int) (255 * Math.min(1, (1 - k) * 2.5f)));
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
        final float k = 0.62f;
        float left = WX - 45 * k, top = GROUND + 2 - 92 * k;
        // 이동 중에는 통통 뛰듯이 걷는다
        float bob = s.dead ? 0 : s.travel ? -Math.abs((float) Math.sin(t * 11)) * 3.5f : (float) Math.sin(t * 3) * 1.2f;
        c.save();
        if (s.dead) c.rotate(-80, WX, GROUND - 11);
        else if (s.travel) c.rotate(6, WX, GROUND);
        c.translate(0, bob);
        r.set(left, top, left + 100 * k, top + 100 * k);
        bmp.setColorFilter(null);
        String look = s.look();
        draw(c, look + "_body");
        boolean sad = s.hunger <= 0 || s.mood <= 0;
        draw(c, look + (s.dead ? "_face_dead" : sad ? "_face_sad" : "_face_normal"));
        float swing = s.dead ? 40 : pulse(t - s.atkAnim, 0.2f) * 95;
        c.rotate(swing, left + 64 * k, top + 66 * k);
        draw(c, look + "_weapon");
        c.restore();
    }

    /** 파티 동료: 전사 뒤쪽 줄에 조금 작게 서서 각자 싸운다. */
    private void ally(Canvas c, GameState s, int i, double t) {
        // 몬스터 무리에 가려지지 않도록 한 단 높은 뒷줄에 선다
        final float k = 0.46f, x = GameState.allyX(i), gy = GROUND - 17;
        float left = x - 45 * k, top = gy + 2 - 92 * k;
        float bob = (float) Math.sin(t * 3 + i * 2) * 1f;
        c.save();
        c.scale(s.dead ? 1 : s.allyFace[i], 1, x, 0);
        c.translate(0, s.travel ? -Math.abs((float) Math.sin(t * 11 + i)) * 2.5f : bob);
        r.set(left, top, left + 100 * k, top + 100 * k);
        bmp.setColorFilter(null);
        draw(c, "a" + i + "_body");
        draw(c, "a" + i + (s.dead ? "_face_sad" : "_face_normal"));
        c.rotate(pulse(t - s.allyAnim[i], 0.25f) * (i == 0 ? 25 : 60), left + 64 * k, top + 66 * k);
        draw(c, "a" + i + "_weapon");
        c.restore();
    }

    private void draw(Canvas c, String name) {
        Bitmap b = sprite(name);
        if (b != null) c.drawBitmap(b, null, r, bmp);
    }

    // ---------- 몬스터 ----------

    private void monster(Canvas c, GameState s, GameState.Mon m, double t) {
        float hitK = pulse(t - m.hitAt, 0.2f), atkK = pulse(t - m.atkAt, 0.3f);
        // 맞을 때와 때릴 때는 그 자세의 그림으로 바꾼다 (없으면 기본 그림)
        Bitmap b = hitK > 0 ? sprite("m_" + m.key + "_h") : atkK > 0 ? sprite("m_" + m.key + "_a") : null;
        if (b == null) b = sprite("m_" + m.key);
        float x = (float) m.x, size = m.boss ? 78 : m.golden ? 48 : 40;
        float in = (float) Math.min(1, (t - m.born) / 0.45);   // 등장 진행도
        float bite = pulse(t - m.atkAt, 0.3f) * 10 * -m.side;
        float hit = pulse(t - m.hitAt, 0.18f);
        float bob = (float) Math.sin(t * 4 + m.born * 7) * 1.3f;
        float sq = 1 + (float) Math.sin(t * 5 + m.born * 3) * 0.03f + hit * 0.12f;
        float drop = m.entry == 1 ? (1 - in * in) * -90 : 0;
        float rise = m.entry == 2 ? in : 1;
        c.save();
        c.translate(bite + hit * 3 * m.side, drop + m.lane * 4);
        if (m.entry == 2 && in < 1) {
            // 땅에서 솟아오르는 동안 흙먼지
            fill.setColor(0x66806A50);
            r.set(x - 16, GROUND - 3, x + 16, GROUND + 5);
            c.drawOval(r, fill);
        }
        c.save();
        // 그림은 왼쪽을 보고 있으므로 왼쪽에서 오는 몬스터는 뒤집는다
        c.scale(m.side < 0 ? -sq : sq, rise / sq, x, GROUND);
        r.set(x - size / 2, GROUND + 3 - size + bob, x + size / 2, GROUND + 3 + bob);
        // 강타를 모으는 보스는 붉게 깜빡이고, 분노한 보스는 붉은 기가 돈다
        boolean charging = m.chargeAt >= 0 && Math.sin((t - m.chargeAt) * 30) > 0;
        bmp.setColorFilter(hit > 0.25f ? FLASH : charging ? CHARGE : m.rage ? RAGE : m.golden ? GOLD : null);
        if (t < m.stunUntil) bmp.setColorFilter(STUN);
        if (b != null) c.drawBitmap(b, null, r, bmp);
        bmp.setColorFilter(null);
        c.restore();
        float top = GROUND + 3 - size + bob;
        if (m.boss && !m.zoneBoss) {
            // 일반 스테이지 보스는 왕관을 씌워 구분한다
            float ct = top - 4;
            path.reset();
            path.moveTo(x - 10, ct + 8);
            path.lineTo(x - 11, ct - 2);
            path.lineTo(x - 5, ct + 3);
            path.lineTo(x, ct - 4);
            path.lineTo(x + 5, ct + 3);
            path.lineTo(x + 11, ct - 2);
            path.lineTo(x + 10, ct + 8);
            path.close();
            fill.setColor(0xFFFFD34D);
            c.drawPath(path, fill);
            stroke(0xFFB8902A, 1.4f);
            c.drawPath(path, line);
        }
        // 무리의 체력 막대는 맞은 몬스터만 잠깐 보여서 화면이 지저분해지지 않게 한다
        if (in >= 1 && (m.boss || m.golden || t - m.hitAt < 1.2)) bar(c, x, top - (m.boss ? 12 : 5), m.boss ? 50 : 20, (float) (m.hp / m.max), m.golden ? 0xFFFFC21F : 0xFFFF5470);
        c.restore();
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
