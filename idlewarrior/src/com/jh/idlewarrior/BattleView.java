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
    private static final LightingColorFilter HURT = new LightingColorFilter(0xFFFF9C9C, 0xFF500000);
    private static final LightingColorFilter STUN = new LightingColorFilter(0xFF9090FF, 0xFF202040);
    private final java.util.ArrayList<GameState.Mon> order = new java.util.ArrayList<>();

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final Path path = new Path();
    private final Paint bmp = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private static final LightingColorFilter FLASH = new LightingColorFilter(0xFF808080, 0xFF7F7F7F);
    private final LruCache<String, Bitmap> sprites = new LruCache<>(360);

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
        Ui.iron = state.dark;
        if (pill) {
            float pu = Math.min(getWidth() / PILL_W, getHeight() / PILL_H);
            c.save();
            c.scale(pu, pu);
            pill(c, state);
            c.restore();
            // 배터리: 상태 막대는 느긋하게 다시 그린다 (보스·이벤트 때만 조금 자주)
            postInvalidateDelayed(state.boss || state.ev != null ? 120 : 250);
            return;
        }
        if (mini) {
            float mu = Math.min(getWidth(), getHeight()) / 40f;
            c.save();
            c.scale(mu, mu);
            mini(c, state);
            c.restore();
            // 배터리: 싸울 때만 자주, 졸거나 쓰러져 있을 때는 느긋하게 다시 그린다
            postInvalidateDelayed(miniCalm ? 90 : 45);
            return;
        }
        float u = Math.min(getWidth() / W, getHeight() / H);
        c.save();
        c.scale(u, u);
        draw(c, state, false);
        recap(c, state, 0, 18, 1);   // 화면을 켰을 때 요약 (바탕화면 전장일 때는 FieldView가 그린다)
        c.restore();
        postInvalidateDelayed(33);
    }

    /** 상태 막대: 전투가 바탕화면에서 벌어지는 동안 창은 이 작은 막대가 된다 (누르면 메뉴, 끌면 옮기기, 꾹 누르면 접기). */
    public boolean pill;
    public static final float PILL_W = 132, PILL_H = 30;

    private void pill(Canvas c, GameState s) {
        double t = s.time;
        text.setTypeface(s.pixel ? Game.pixelFont(getContext(), true) : Typeface.DEFAULT_BOLD);
        // 나무 판자 틀 + 금 징, 안쪽은 어두운 바탕 (보스는 붉게, 피버는 주황빛)
        int inner = s.boss ? 0xF2401A1A : s.frenzy ? 0xF2501810 : s.feverOn() ? 0xF24A2A10 : 0xF21E150E;
        plate(c, 0, 0, PILL_W, PILL_H, s.pixel);
        fill.setColor(inner);
        if (s.pixel) { c.drawRect(3, 3, PILL_W - 3, PILL_H - 3, fill); }
        else { r.set(3, 3, PILL_W - 3, PILL_H - 3); c.drawRoundRect(r, 5, 5, fill); }
        // 윗줄: 지역·스테이지·진행 (말하는 중이면 말)
        boolean talking = s.speech != null && t - s.speechAt < 3.2;
        String label = s.dead ? "쓰러짐… 곧 일어나요" : GameState.ZONE[s.zone()] + " " + s.stage
                + (s.boss ? "  BOSS" : s.travel ? "  이동 중" : s.heroAway() ? "  출격!" : s.frenzy ? "  폭젠 " + frenzyClock() : s.feverOn() ? "  FEVER" : "  " + s.kills + "/" + s.killsNeed());
        String bf = buffText(s, t);
        boolean ev = s.ev != null;
        float right = ev ? PILL_W - 30 : PILL_W - 6;
        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize(8.5f);
        String shown = label;
        while (shown.length() > 4 && text.measureText(shown) > right - 8) shown = shown.substring(0, shown.length() - 1);
        text.setColor(s.boss ? 0xFFFFB3A0 : Ui.GOLD_LT);
        c.drawText(shown, 8, 12.5f, text);
        text.setTextAlign(Paint.Align.CENTER);
        // 체력 막대: 금테 홈 안에 칸 나뉜 막대
        float hp = (float) Math.max(0, Math.min(1, s.hp / s.maxHp()));
        gauge(c, 8, 15.5f, right, 21, hp, s.dead ? 0xFFE05050 : hp > 0.5f ? 0xFF5CC860 : hp > 0.25f ? 0xFFF2C440 : 0xFFFF5A4A, 10, s.pixel);
        // 아랫줄: 보스 제한 시간 또는 피버 게이지
        float bl = (float) s.bossLeft();
        float fk = bl >= 0 ? bl : s.feverOn() ? (float) ((s.feverUntil - t) / 8) : s.fever / (float) GameState.FEVER_HITS;
        gauge(c, 8, 22.5f, right, 26, Math.max(0, Math.min(1, fk)), bl >= 0 ? (bl < 0.3f ? 0xFFFF5470 : 0xFFFFD34D) : s.feverOn() ? 0xFFFF8A1F : 0xFFE9B543, 0, s.pixel);
        if (bf != null && !talking) {
            text.setTextAlign(Paint.Align.RIGHT);
            outlined(c, bf, right, 12.5f, 6.5f, t < s.buffAtkUntil ? 0xFFFF8A6B : 0xFFFFD34D, 255);
            text.setTextAlign(Paint.Align.CENTER);
        }
        // 깜짝 이벤트: 오른쪽 '톡!' 단추 (누르면 받는다)
        if (ev) {
            float g = 1 + 0.12f * (float) Math.abs(Math.sin(t * 6));
            fill.setColor(Ui.sdk());
            c.drawCircle(PILL_W - 15, PILL_H / 2, 10.5f * g, fill);
            fill.setColor(0xFFFFC21F);
            c.drawCircle(PILL_W - 15, PILL_H / 2, 9 * g, fill);
            fill.setColor(Ui.slt());
            c.drawCircle(PILL_W - 17.5f, PILL_H / 2 - 3, 2.5f * g, fill);
            stroke(Ui.OUTLINE, 1.2f);
            c.drawCircle(PILL_W - 15, PILL_H / 2, 10.5f * g, line);
            outlined(c, "톡!", PILL_W - 15, PILL_H / 2 + 3.5f, 8.5f * g, 0xFFFFFFFF, 255);
        }
    }

    /** 상태 막대의 나무 판자 틀: 검은 외곽선, 나무 띠, 윗빛·아랫그늘, 네 귀퉁이 금 징 */
    private void plate(Canvas c, float l, float t, float rr, float b, boolean px) {
        fill.setColor(Ui.OUTLINE);
        if (px) { c.drawRect(l + 1, t, rr - 1, b, fill); c.drawRect(l, t + 1, rr, b - 1, fill); }
        else { r.set(l, t, rr, b); c.drawRoundRect(r, 7, 7, fill); }
        fill.setColor(Ui.wmd());
        if (px) c.drawRect(l + 1, t + 1, rr - 1, b - 1, fill); else { r.set(l + 1, t + 1, rr - 1, b - 1); c.drawRoundRect(r, 6, 6, fill); }
        fill.setColor(Ui.wlt());
        c.drawRect(l + 3, t + 1, rr - 3, t + 2, fill);
        fill.setColor(Ui.wdk());
        c.drawRect(l + 3, b - 2, rr - 3, b - 1, fill);
        for (int k = 0; k < 4; k++) {
            float x = k % 2 == 0 ? l + 1.5f : rr - 2.5f, y = k < 2 ? t + 1.5f : b - 2.5f;
            fill.setColor(Ui.sdk()); c.drawRect(x, y, x + 1, y + 1, fill);
        }
    }

    /** 게이지: 어두운 홈에 금빛 테두리, 칸 나눔(seg>0)과 윗빛 한 줄 */
    private void gauge(Canvas c, float l, float t, float rr, float b, float k, int col, int seg, boolean px) {
        fill.setColor(Ui.sdk());
        if (px) c.drawRect(l - 0.8f, t - 0.8f, rr + 0.8f, b + 0.8f, fill); else { r.set(l - 0.8f, t - 0.8f, rr + 0.8f, b + 0.8f); c.drawRoundRect(r, 2, 2, fill); }
        fill.setColor(0xFF120C08);
        c.drawRect(l, t, rr, b, fill);
        float w = (rr - l) * k;
        if (w > 0) {
            fill.setColor(col);
            c.drawRect(l, t, l + w, b, fill);
            fill.setColor(mix(col, 0xFFFFFFFF, 0.45f));
            c.drawRect(l, t, l + w, t + (b - t) * 0.3f, fill);
            fill.setColor(mix(col, 0xFF000000, 0.25f));
            c.drawRect(l, b - (b - t) * 0.22f, l + w, b, fill);
        }
        if (seg > 0) {
            fill.setColor(0x88120C08);
            float sw = (rr - l) / seg;
            for (int i = 1; i < seg; i++) c.drawRect(l + i * sw - 0.35f, t, l + i * sw + 0.35f, b, fill);
        }
    }

    /** 상태 막대를 눌렀을 때 '톡!' 단추를 맞혔는지 (막대 좌표 기준 픽셀 x). */
    public boolean pillEventHit(float x) {
        float pu = Math.min(getWidth() / PILL_W, getHeight() / PILL_H);
        return state != null && state.ev != null && pu > 0 && x / pu > PILL_W - 30;
    }

    /** 작게 접은 모습: 동그란 아이콘 안에서 전사가 계속 싸우고(움직이고), 테두리 고리가 체력을 보여 준다. */
    public boolean mini;
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final android.graphics.Path miniClip = new android.graphics.Path();

    private boolean miniCalm;
    // 알림 배지: 보스가 나타나거나 레벨이 오르면 테두리 위로 톡 튀어나온다
    private int miniLevel = -1;
    private boolean miniBoss;
    private double badgeAt = -99;
    private int badgeKind;   // 0 보스, 1 레벨 업

    private void mini(Canvas c, GameState s) {
        double t = s.time;
        boolean boss = false;
        for (GameState.Mon m : s.mons) if (m.boss) boss = true;
        if (miniLevel >= 0 && s.level > miniLevel) { badgeAt = t; badgeKind = 1; }
        if (boss && !miniBoss) { badgeAt = t; badgeKind = 0; }
        miniLevel = s.level; miniBoss = boss;
        // 쉬는 중: 2.5초 넘게 칼을 안 휘둘렀고 걷거나 쓰러진 것도 아닐 때
        boolean rest = !s.dead && !s.travel && t - s.atkAnim > 2.5;
        miniCalm = s.dead || rest;

        fill.setColor(s.feverOn() ? 0xF05A3A1E : boss ? 0xF04A2430 : 0xF0283044);
        c.drawCircle(20, 20, 19, fill);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeCap(Paint.Cap.ROUND);
        ring.setStrokeWidth(2.4f);
        ring.setColor(0x50FFFFFF);
        c.drawCircle(20, 20, 17.8f, ring);
        // 체력 고리: 넉넉하면 초록, 반 아래면 노랑, 위험하면 빨갛게 깜빡인다
        float hp = (float) Math.max(0, Math.min(1, s.hp / s.maxHp()));
        int hc = s.dead ? 0xFFE05050 : hp > 0.5f ? 0xFF4CD080 : hp > 0.25f ? 0xFFF2C440 : 0xFFFF5A4A;
        if (!s.dead && hp <= 0.25f && Math.sin(t * 14) < 0) hc = 0xFFFFB0A0;
        ring.setColor(hc);
        r.set(2.2f, 2.2f, 37.8f, 37.8f);
        c.drawArc(r, -90, 360 * hp, false, ring);
        ring.setStrokeCap(Paint.Cap.BUTT);

        c.save();
        miniClip.rewind();
        miniClip.addCircle(20, 20, 16.4f, android.graphics.Path.Direction.CW);
        c.clipPath(miniClip);
        final float k = 0.5f;
        c.save();
        c.translate(21 - WX * k, 34 - GROUND * k);
        c.scale(k, k);
        // 졸 때는 꾸벅꾸벅 고개를 떨군다
        if (rest) c.rotate(5 + 5 * (float) Math.sin(t * 1.7), WX, GROUND);
        bmp.setAlpha(255);
        warrior(c, s, t);
        c.restore();
        // 싸우는 중: 칼 끝을 따라 하얀 칼바람이 번쩍인다
        float a = (float) ((t - s.atkAnim) / ATK_DUR);
        if (!s.dead && a > 0.3f && a < 0.75f) {
            float f = (a - 0.3f) / 0.45f;
            int al = (int) (255 * (1 - f * f));
            r.set(15, 9, 33, 27);
            stroke(Color.argb(al / 2, 0x2B, 0x25, 0x40), 3.4f * (1 - f) + 1.4f);
            c.drawArc(r, -95 + 40 * f, 95, false, line);
            stroke(Color.argb(al, 0xFF, 0xF6, 0xC8), 2.4f * (1 - f) + 0.8f);
            c.drawArc(r, -95 + 40 * f, 95, false, line);
        }
        c.restore();

        if (rest) miniZzz(c, t, s.pixel);
        if (s.dead) miniStars(c, t);
        miniBadge(c, s, t, boss);
    }

    /** 졸 때: 작은 Z가 머리 위로 하나씩 떠올랐다가 사라진다. */
    private void miniZzz(Canvas c, double t, boolean pixel) {
        text.setTypeface(pixel ? Game.pixelFont(getContext(), true) : Typeface.DEFAULT_BOLD);
        text.setStyle(Paint.Style.FILL);
        for (int i = 0; i < 3; i++) {
            float f = (float) ((t * 0.4 + i / 3.0) % 1);
            text.setTextSize(4.5f + f * 4.5f);
            int al = (int) (255 * Math.min(1, Math.min(f * 4, (1 - f) * 2.5f)));
            float x = 25 + f * 8 + (float) Math.sin(f * 6) * 1.2f, y = 14 - f * 9;
            text.setColor(Color.argb(al, 0x2B, 0x25, 0x40));
            c.drawText("Z", x + 0.5f, y + 0.5f, text);
            text.setColor(Color.argb(al, 0xE4, 0xEE, 0xFF));
            c.drawText("Z", x, y, text);
        }
    }

    /** 쓰러졌을 때: 누운 머리 위로 노란 별 세 개가 빙글빙글 돈다. */
    private void miniStars(Canvas c, double t) {
        float cx = 13, cy = 21;
        for (int i = 0; i < 3; i++) {
            double ang = t * 4 + i * Math.PI * 2 / 3;
            float x = cx + (float) Math.cos(ang) * 6, y = cy + (float) Math.sin(ang) * 2.2f;
            float sz = 2.1f + 0.6f * (float) Math.sin(ang);   // 앞쪽에 올 때 조금 크게
            star(c, x, y, sz, 0xFFFFE14D);
        }
    }

    private void star(Canvas c, float x, float y, float rr, int col) {
        path.rewind();
        for (int i = 0; i < 10; i++) {
            double a = -Math.PI / 2 + i * Math.PI / 5;
            float d = i % 2 == 0 ? rr : rr * 0.45f;
            float px = x + (float) Math.cos(a) * d, py = y + (float) Math.sin(a) * d;
            if (i == 0) path.moveTo(px, py); else path.lineTo(px, py);
        }
        path.close();
        stroke(INK, 0.7f);
        c.drawPath(path, line);
        fill.setColor(col);
        c.drawPath(path, fill);
    }

    /** 오른쪽 위 배지: 보스가 있는 동안은 빨간 '!', 레벨이 오르면 잠깐 노란 'UP'. 나타날 때 톡 튀어나온다. */
    private void miniBadge(Canvas c, GameState s, double t, boolean boss) {
        double age = t - badgeAt;
        boolean up = badgeKind == 1 && age < 2.6;
        if (!up && !boss) return;
        int kind = up ? 1 : 0;
        float sc;
        if (age < 0.12) sc = (float) (age / 0.12) * 1.35f;              // 톡 튀어나와서
        else if (age < 0.3) sc = 1.35f - 0.35f * ease((float) ((age - 0.12) / 0.18));   // 제자리로
        else sc = 1 + (kind == 0 ? 0.06f * (float) Math.sin(t * 7) : 0);  // 보스는 계속 두근거린다
        if (up && age > 2.2) sc *= (float) (2.6 - age) / 0.4f;             // 레벨 업 배지는 쏙 들어간다
        if (sc <= 0.02f) return;
        c.save();
        c.translate(31.5f, 8.5f);
        c.scale(sc, sc);
        fill.setColor(INK);
        c.drawCircle(0, 0.5f, 6.2f, fill);
        fill.setColor(kind == 0 ? 0xFFE8434A : 0xFFFFC53D);
        c.drawCircle(0, 0, 5.4f, fill);
        text.setTypeface(s.pixel ? Game.pixelFont(getContext(), true) : Typeface.DEFAULT_BOLD);
        text.setColor(kind == 0 ? 0xFFFFFFFF : 0xFF5A3200);
        text.setTextSize(kind == 0 ? 8.5f : 4.6f);
        c.drawText(kind == 0 ? "!" : "UP", 0, kind == 0 ? 3.1f : 1.7f, text);
        c.restore();
    }

    /**
     * 바탕화면 전장에 전투 장면을 그린다. (x0, y0)는 장면 왼쪽 위(200x120 좌표의 0,0)가 놓일 자리, u는 1단위의 픽셀 수.
     * 창 안에서와 같은 장면이지만 날씨·보스 어둠 같은 네모난 배경과 스테이지 표시는 빼고(상태 막대가 대신 보여 준다) 말풍선과 숫자만 띄운다.
     */
    void scene(Canvas c, GameState s, float x0, float y0, float u) {
        c.save();
        c.translate(x0, y0);
        c.scale(u, u);
        draw(c, s, true);
        c.restore();
    }

    private void draw(Canvas c, GameState s, boolean field) {
        double t = s.time;
        text.setTypeface(s.pixel ? Game.pixelFont(getContext(), true) : Typeface.DEFAULT_BOLD);
        // 치명타나 기술이 꽂히면 화면이 잠깐 흔들린다
        float sh = pulse(t - s.shakeAt, 0.22f);
        c.save();
        if (sh > 0) c.translate((float) Math.sin(t * 90) * 2.6f * sh, (float) Math.cos(t * 70) * 1.6f * sh);

        // 바닥
        skyLayer(c, s, t);
        if (!field) {
            weather(c, s, t);
            bossDim(c, s, t);
            if (s.dark) darkTone(c, W, H);
        }
        village(c, s, t, field);
        if (!s.travel) {
            fill.setColor(0x24000000);
            r.set(6, GROUND - 7, 194, GROUND + 9);
            c.drawOval(r, fill);
        }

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
            Bitmap b = s.pixel ? sprite("px_mb_" + k.key) : null;
            if (b == null || k.size <= 60) b = s.pixel ? sprite("px_m_" + k.key) : null;
            boolean pixel = b != null;
            if (b == null) b = sprite("m_" + k.key + "_h");
            if (b == null) b = sprite("m_" + k.key);
            if (b == null) continue;
            bmp.setFilterBitmap(!pixel);
            c.save();
            c.rotate(k.side * age * 900, cx, cy);
            c.scale(k.side < 0 != facesRight(pixel, k.key) ? -1 : 1, 1, cx, cy);
            r.set(cx - k.size / 2, cy - k.size / 2, cx + k.size / 2, cy + k.size / 2);
            bmp.setColorFilter(k.golden ? GOLD : null);
            bmp.setAlpha((int) (255 * Math.min(1, (0.8f - age) * 4)));
            c.drawBitmap(b, null, r, bmp);
            bmp.setFilterBitmap(true);
            bmp.setAlpha(255);
            bmp.setColorFilter(null);
            c.restore();
        }

        beams(c, s, t);
        loots(c, s, t);
        orbs(c, s, t);

        // 동료: 흩어져 싸울 때는 전사 둘레 위·아래로 나뉘어 선다 (뒷줄 높이 17칸을 내려 땅에 붙인다)
        for (int i = 2; i >= 0; i--) if (s.allyLv(i) > 0) {
            c.save();
            c.translate(s.allyDx(i), s.allyDy(i) + 17 * s.spread);
            ally(c, s, i, t);
            c.restore();
        }

        // 혈맹원 (가끔 둘, 공성전에는 모두)
        for (int i : Lin.CLAN_ORDER) if (s.clanHere(i)) clanMember(c, s, i, t);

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
            // 달려가는 뒤로 흙먼지가 일고, 바람 줄이 스친다
            for (int i = 0; i < 5; i++) {
                float k = (float) ((t * 4.5 + i / 5.0) % 1);
                fill.setColor(Color.argb((int) (130 * (1 - k)), 190, 170, 140));
                c.drawCircle(WX - s.face * (12 + k * 34), GROUND - 1 - k * 8, 2.5f + k * 5, fill);
            }
            line.setStrokeWidth(1.4f);
            for (int i = 0; i < 3; i++) {
                float k = (float) ((t * 3.3 + i / 3.0) % 1);
                line.setColor(Color.argb((int) (150 * (1 - k)), 255, 255, 255));
                float ly = GROUND - 14 - i * 11, lx = WX - s.face * (16 + k * 30);
                c.drawLine(lx, ly, lx - s.face * (10 + 8 * (1 - k)), ly, line);
            }
        }

        // 전사 (치는 몬스터 쪽을 바라본다). 출격 중에는 바탕화면(FieldView)에 나가 있으므로 여기엔 그리지 않는다
        campfire(c, s, t);
        if (!s.heroAway()) {
            c.save();
            c.translate(0, s.heroDy);
            hero(c, s, t);
            c.restore();
        }

        event(c, s, t);
        nchests(c, s, t);
        if (!field && s.chatOn) chatBox(c, s, 3, H - 2.5f, 86, 4.6f, 3);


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
            // 도트 프레임이 있으면 크기·투명도를 바꾸는 대신 프레임을 넘긴다
            boolean framed = s.pixel && frames("px_" + f.key + "_f") > 0;
            float sz = framed ? f.size * 1.05f : f.size * (0.55f + 0.55f * (float) Math.sqrt(k));
            float y = f.y - (f.rise ? k * 12 : 0);
            r.set(f.x - sz / 2, y - sz / 2, f.x + sz / 2, y + sz / 2);
            bmp.setColorFilter(null);
            bmp.setAlpha(framed ? 255 : (int) (255 * Math.min(1, (1 - k) * 2.2f)));
            c.save();
            if (f.flip) c.scale(-1, 1, f.x, 0);
            fxK = framed ? k : -1;
            draw(c, f.key);
            fxK = -1;
            c.restore();
            bmp.setAlpha(255);
        }
        c.restore();

        // 큰 기술이 꽂히면 화면이 하얗게 번쩍인다
        float fl = (float) ((t - s.flashAt) / 0.18);
        if (fl >= 0 && fl < 1) {
            fill.setColor(Color.argb((int) (110 * (1 - fl)), 255, 255, 255));
            if (field) c.drawCircle(WX, GROUND - 30, 70, fill); else c.drawRect(0, 0, W, H, fill);   // 바탕화면에서는 네모 대신 둥글게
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
        if (s.combo >= 5 && t - s.comboAt < 2.5 && !s.dead && !(s.mobCombo >= 8 && t - s.mobComboAt <= 1.6)) {
            float bump = pulse(t - s.comboAt, 0.18f);
            text.setTextAlign(Paint.Align.RIGHT);
            outlined(c, s.combo + " HIT", 196, 33, 9.5f + bump * 3 + Math.min(3, s.combo / 40f), s.combo >= 50 ? 0xFFFF6B4A : 0xFFFFC21F, 255);
            text.setTextAlign(Paint.Align.CENTER);
        }

        mobHud(c, s, t);

        // 스테이지 표시 (전사가 말하는 동안에는 같은 자리에 말풍선)
        boolean talking = s.speech != null && t - s.speechAt < 3.2;
        if (field && !talking) { pops(c, s, t); return; }
        String label = talking ? s.speech
                : GameState.ZONE[s.zone()] + " " + s.stage + (s.boss ? "  BOSS" : s.travel ? "  이동 중…" : s.holdAtk > 0 ? "  수련 중 " + s.kills + "/" + s.killsNeed() : s.frenzy ? "  폭젠! " + frenzyClock() : s.feverOn() ? "  FEVER x2" : "  " + s.kills + "/" + s.killsNeed());
        text.setTextSize(talking ? 9f : 9.5f);
        float half = text.measureText(label) / 2 + 6;
        float cx = talking ? Math.max(half + 2, Math.min(W - half - 2, WX)) : 100;
        r.set(cx - half, 4, cx + half, 18);
        fill.setColor(talking ? 0xF2FFF6DE : s.boss ? 0xE6862020 : s.frenzy ? 0xE6B0281A : s.feverOn() ? 0xE6A85C00 : 0xE6301C10);
        c.drawRoundRect(r, 7, 7, fill);
        if (!talking) { stroke(0xCC9A6418, 1f); c.drawRoundRect(r, 7, 7, line); }   // 금빛 테두리 (메뉴와 같은 나무·금 느낌)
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
        // 보스전 제한 시간: 줄어들수록 붉어진다
        float bl = (float) s.bossLeft();
        if (bl >= 0 && !s.dead) {
            fill.setColor(0xE6301C10);
            float by = talking ? 26 : 20;   // 말풍선 꼬리와 겹치지 않게
            r.set(60, by, 140, by + 4);
            c.drawRoundRect(r, 2, 2, fill);
            fill.setColor(bl < 0.3f ? 0xFFFF5470 : 0xFFFFD34D);
            r.set(61, by + 1, 61 + 78 * bl, by + 3);
            c.drawRoundRect(r, 1, 1, fill);
        }
        if (field) { pops(c, s, t); return; }
        // 보석으로 얻은 강화 효과
        String bf = buffText(s, t);
        if (bf != null) {
            text.setTextAlign(Paint.Align.LEFT);
            outlined(c, bf, 4, 116, 7.5f, t < s.buffAtkUntil ? 0xFFFF8A6B : 0xFFFFD34D, 255);
            text.setTextAlign(Paint.Align.CENTER);
        }
        pops(c, s, t);
    }

    /** 희귀 이상이 떨어진 자리에 서는 빛기둥. 등급 색, 전설은 더 굵고 오래 선다. */
    private void beams(Canvas c, GameState s, double t) {
        for (GameState.Beam b : s.beams) {
            float k = (float) ((t - b.born) / GameState.beamSec(b.rar));
            if (k < 0 || k >= 1) continue;
            int col = GameState.RARITY_COLOR[b.rar], rgb = col & 0xFFFFFF;
            float a = Math.min(1, k * 8) * Math.min(1, (1 - k) * 3);
            float w = (b.rar >= GameState.LEGEND ? 22 : b.rar >= GameState.EPIC ? 16 : 12) * (0.88f + 0.12f * (float) Math.sin(t * 9));
            float x = b.x, y = GROUND + b.dy, top = y - 150;
            // 넓고 옅은 빛무리 + 진한 기둥 + 하얀 심
            fill.setShader(new android.graphics.LinearGradient(0, y, 0, top, ((int) (110 * a) << 24) | rgb, ((int) (20 * a) << 24) | rgb, android.graphics.Shader.TileMode.CLAMP));
            r.set(x - w, top, x + w, y);
            c.drawRect(r, fill);
            fill.setShader(new android.graphics.LinearGradient(0, y, 0, top, ((int) (245 * a) << 24) | rgb, ((int) (60 * a) << 24) | rgb, android.graphics.Shader.TileMode.CLAMP));
            r.set(x - w * 0.42f, top, x + w * 0.42f, y);
            c.drawRect(r, fill);
            fill.setShader(new android.graphics.LinearGradient(0, y, 0, top, ((int) (240 * a) << 24) | 0xFFFFFF, 0xFFFFFF, android.graphics.Shader.TileMode.CLAMP));
            r.set(x - w * 0.14f, top + 20, x + w * 0.14f, y);
            c.drawRect(r, fill);
            fill.setShader(null);
            // 바닥 빛 고리
            fill.setColor(((int) (150 * a) << 24) | rgb);
            r.set(x - w * 1.3f, y - 3, x + w * 1.3f, y + 3);
            c.drawOval(r, fill);
            // 위로 오르는 빛 알갱이
            for (int i = 0; i < 7; i++) {
                double ph = (t * 0.9 + i / 7.0) % 1;
                float sx = x + (float) Math.sin(i * 2.3 + t * 3) * w * 0.7f, sy = y - (float) ph * 90;
                fill.setColor(((int) (230 * a * (1 - ph)) << 24) | (i % 2 == 0 ? 0xFFFFFF : rgb));
                c.drawCircle(sx, sy, b.rar >= GameState.LEGEND ? 1.6f : 1.1f, fill);
            }
            if (b.name != null) {
                text.setTextAlign(Paint.Align.CENTER);
                outlined(c, "[" + GameState.RARITY[b.rar] + "] " + b.name + (b.sold ? " · 판매" : ""), Math.max(40, Math.min(160, x)), y - 66 - 6 * Math.min(1, k * 5), 7f, col, (int) (255 * a));
            }
        }
    }

    private static String frenzyClock() {
        long l = GameState.frenzyLeft(GameState.wallNow()) / 1000;
        return l / 60 + ":" + (l % 60 < 10 ? "0" : "") + l % 60;
    }

    /** 경험치 구슬(하늘빛)·금화: 튀어 올랐다 떨어진 뒤 전사에게 빨려 든다 */
    private void orbs(Canvas c, GameState s, double t) {
        for (GameState.Orb o : s.orbs) {
            float age = (float) (t - o.born);
            if (age < 0) continue;
            float x, y, sz = o.coin ? 3.2f : 3.6f;
            float lift = 22 + s.heroDy;
            if (age < GameState.ORB_POP) {
                x = o.x + o.vx * age;
                y = GROUND - 8 + o.dy + o.vy * age + 360 * age * age;
                y = Math.min(y, GROUND - 2 + o.dy);
            } else {
                float k = ease((float) ((age - GameState.ORB_POP) / GameState.ORB_FLY));
                float x0 = o.x + o.vx * (float) GameState.ORB_POP, y0 = GROUND - 2 + o.dy;
                x = x0 + (WX - x0) * k;
                y = y0 + (GROUND - lift - y0) * k - (float) Math.sin(k * Math.PI) * 10;
                sz *= 1 - 0.5f * k;
            }
            if (o.coin) {
                fill.setColor(0xFF8A5A10);
                c.drawCircle(x, y, sz + 0.7f, fill);
                fill.setColor(0xFFFFD34D);
                c.drawCircle(x, y, sz, fill);
                fill.setColor(0xFFFFF4B0);
                c.drawCircle(x - sz * 0.3f, y - sz * 0.3f, sz * 0.35f, fill);
            } else {
                fill.setColor(0x5566E0FF);
                c.drawCircle(x, y, sz * 1.9f, fill);
                fill.setColor(0xFF7CF2D8);
                c.drawCircle(x, y, sz, fill);
                fill.setColor(0xFFFFFFFF);
                c.drawCircle(x - sz * 0.3f, y - sz * 0.3f, sz * 0.35f, fill);
            }
        }
    }

    /** 몰이 콤보 수 (크게, 화면 가운데 위) */
    /** 배경화면판은 몰이 수를 화면 크기로 따로 그린다 (WallScene.mobBadge) */
    boolean mobHudOff;

    private void mobHud(Canvas c, GameState s, double t) {
        if (mobHudOff || s.dead || s.mobCombo < 8 || t - s.mobComboAt > 1.6) return;
        float bump = pulse(t - s.mobComboAt, 0.16f);
        int n = s.mobCombo;
        int col = n >= 100 ? 0xFFFF4A6A : n >= 50 ? 0xFFFF7A3C : n >= 25 ? 0xFFFFA23F : 0xFFFFD34D;
        float size = 12 + Math.min(8, n / 12f) + bump * 4;
        text.setTextAlign(Paint.Align.CENTER);
        float y = 20 + size * 0.75f;
        outlined(c, n + " 몰이!", WX, y, size, col, 255);
        if (n >= s.mobBest && n >= 20) outlined(c, "최고 기록", WX + size * 2.6f, y - size * 0.55f, 6.5f, 0xFF7CE0FF, 255);
    }

    private static String buffText(GameState s, double t) {
        return t < s.buffAtkUntil ? "공격 ×2  " + (int) Math.ceil(s.buffAtkUntil - t) + "초" : t < s.buffGoldUntil ? "골드 ×3  " + (int) Math.ceil(s.buffGoldUntil - t) + "초" : null;
    }

    /** 숫자 팝업 */
    private void pops(Canvas c, GameState s, double t) {
        for (int i = s.pops.size() - 1; i >= 0; i--) {
            GameState.Pop p = s.pops.get(i);
            float k = (float) ((t - p.born) / (p.big ? 1.2 : 0.8));
            if (k >= 1) { s.pops.remove(i); continue; }
            float x = Math.max(14, Math.min(W - 14, p.x + ((i * 37) % 17 - 8)));
            float y = (p.big ? 40 : 56) - k * 20 + p.dy;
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

    static final float PX = 0.95f;   // 도트 한 칸의 크기 (200x120 좌표 기준)
    private final java.util.HashMap<String, Integer> frameN = new java.util.HashMap<>();

    /** base_0, base_1 … 로 이어지는 프레임 그림의 수. */
    private int frames(String base) {
        Integer n = frameN.get(base);
        if (n == null) {
            if (base.startsWith("px_mb_")) {   // 보스 큰 판은 작은 판의 프레임 수를 따른다
                n = frames("px_m_" + base.substring(6));
                frameN.put(base, n);
                return n;
            }
            int k = 0;
            while (getResources().getIdentifier(base + "_" + k, "drawable", getContext().getPackageName()) != 0) k++;
            frameN.put(base, n = k);
        }
        return n;
    }

    /** 도트 전사: 몸·무기를 따로 돌리는 대신 프레임을 넘겨 가며 그린다. */
    /** 공격 프레임 고르기: 때리는 순간이 타격과 맞도록 앞부분을 빨리 넘기고, 끝에서는 거꾸로 감아 처음 자세로 돌아온다. (0번은 서 있는 그림) */
    static int atkFrame(float a, int n) {
        if (a < 0.72f) return Math.min(n - 1, 1 + (int) (Math.pow(a / 0.72f, 0.6) * (n - 1)));
        return Math.max(1, Math.round((n - 1) * (1 - (a - 0.72f) / 0.28f)));
    }

    /** 픽셀랩으로 그린 캐릭터(몸·얼굴·무기가 한 장). who: -1 전사, 0~2 동료. 그림이 없으면 false. */
    private boolean pixelChar(Canvas c, GameState s, double t, String look, int who) {
        Bitmap idle = sprite("px_" + look + "_idle");
        if (idle == null) return false;
        boolean me = who < 0;
        float k = me ? 0.62f : 0.46f, x = me ? WX : GameState.allyX(who), gy = me ? GROUND : GROUND - 17;
        float a = me ? (s.dead ? 9 : (float) ((t - s.atkAnim) / 0.4)) : (float) ((t - s.allyAnim[who]) / 0.4);
        boolean acting = a >= 0 && a < 1;
        int n = frames("px_" + look + "_atk"), nw = frames("px_" + look + "_walk");
        Bitmap b = acting && n > 1 ? sprite("px_" + look + "_atk_" + atkFrame(a, n)) : null;
        boolean framed = b != null, walking = false;
        if (b == null && s.dead) b = sprite("px_" + look + (me ? "_dead" : "_sad"));
        else if (b == null && s.travel && nw > 1) { b = sprite("px_" + look + "_walk_" + (1 + (int) (t * 19 + (me ? 0 : who * 2)) % (nw - 1))); walking = b != null; }   // 이동은 달리기: 걷기 그림을 두 배 빠르게 넘긴다
        if (b == null) b = idle;
        float hurtK = me && !s.dead ? pulse(t - s.hurtAnim, 0.2f) : 0;
        float step = (float) Math.sin(t * (s.travel ? 19 : 11) + (me ? 0 : who));
        float br = s.dead || s.travel || acting ? 0 : (float) Math.sin(t * 3.2 + (me ? 0 : who * 2)) * 0.02f;
        c.save();
        if (!me) c.scale(s.dead ? 1 : s.allyFace[who], 1, x, 0);
        if (PX_LOOK_LEFT.contains(look)) c.scale(-1, 1, x, 0);   // 왼쪽을 보고 그려진 캐릭터는 뒤집어 늘 싸우는 쪽을 보게 한다
        if (me && s.dead) c.rotate(-80, x, gy - 11);
        else if (walking) { c.rotate(me ? 11 + step * 2 : 6, x, gy); c.translate(0, -Math.abs(step) * 3f); }   // 몸을 앞으로 숙이고 통통 뛰며 달린다
        else if (s.travel) { c.rotate(me ? 13 + step * 4 : 6, x, gy); c.translate(0, -Math.abs(step) * (me ? 4.5f : 3f)); }
        else if (!framed) c.rotate(strike(a) * (me ? 9 : -6) - hurtK * 9, x, gy);   // 동작 그림이 없으면 몸을 기울여 대신한다
        else c.rotate(-hurtK * 9, x, gy);
        c.scale(1 - br, 1 + br, x, gy + 2);
        float left = x - 45 * k, top = gy + 2 - 92 * k;
        r.set(left, top, left + 100 * k, top + 100 * k);
        bmp.setFilterBitmap(false);
        bmp.setColorFilter(hurtK > 0.3f ? HURT : null);
        c.drawBitmap(b, null, r, bmp);
        bmp.setFilterBitmap(true);
        bmp.setColorFilter(null);
        c.restore();
        return true;
    }

    private void warrior(Canvas c, GameState s, double t) {
        if (s.polyKey() != null && polyBody(c, s, t)) return;
        boolean glow = s.enhW >= 4 && s.wRar >= 0 && !s.dead;
        if (glow) weaponGlow(c, s, t, true);
        if (s.pixel && pixelChar(c, s, t, s.look(), -1)) { }
        else if (s.pixel && sprite("px_" + s.look() + "_body") != null) pixelized(c, WX, GROUND - 30, 100 * 0.62f / 64f, -1, s, t);
        else warriorLayers(c, s, t);
        if (glow) weaponGlow(c, s, t, false);
    }

    private final java.util.HashMap<Integer, android.graphics.ColorFilter> solid = new java.util.HashMap<>();

    /** 그림을 한 가지 색 실루엣으로 칠하는 필터 */
    private android.graphics.ColorFilter solid(int col) {
        android.graphics.ColorFilter f = solid.get(col);
        if (f == null) { f = new android.graphics.PorterDuffColorFilter(col | 0xFF000000, android.graphics.PorterDuff.Mode.SRC_IN); solid.put(col, f); }
        return f;
    }

    /** 인형은 몬스터 그림을 파스텔빛으로 밝혀 장난감처럼 보이게 한다 */
    private static final android.graphics.ColorFilter PASTEL = new android.graphics.ColorMatrixColorFilter(new float[]{
            0.62f, 0.10f, 0.10f, 0, 92,
            0.10f, 0.62f, 0.10f, 0, 86,
            0.10f, 0.10f, 0.62f, 0, 98,
            0, 0, 0, 1, 0});

    /**
     * 변신: 전사 대신 카드의 몬스터 모습으로 싸운다. 그림은 몬스터 그림을 그대로 쓰고,
     * 카드 등급 빛깔로 실루엣 테두리를 둘러 '변신한 나'임을 알 수 있게 한다. 그림이 없으면 false.
     */
    private boolean polyBody(Canvas c, GameState s, double t) {
        String key = s.polyKey();
        String pk = s.pixel ? "px_m_" + key : null;
        Bitmap b = pk != null ? sprite(pk) : null;
        boolean pixel = b != null;
        float a = s.dead ? 9 : (float) ((t - s.atkAnim) / 0.4);
        if (pixel) {
            int n = frames(pk + "_atk");
            if (n > 1 && a >= 0 && a < 1) { Bitmap f = sprite(pk + "_atk_" + atkFrame(a, n)); if (f != null) b = f; }
        } else {
            b = a >= 0 && a < 1 ? sprite("m_" + key + "_a") : null;
            if (b == null) b = sprite("m_" + key);
        }
        if (b == null) return false;
        int rar = Lin.POLY_RAR[s.poly];
        float size = 50 + 3 * rar;
        float hurtK = s.dead ? 0 : pulse(t - s.hurtAnim, 0.2f);
        float step = (float) Math.sin(t * (s.travel ? 19 : 11));
        float br = s.dead || s.travel ? 0 : (float) Math.sin(t * 3.2) * 0.025f;
        c.save();
        if (s.dead) c.rotate(-80, WX, GROUND - 11);
        else if (s.travel) { c.rotate(10 + step * 3, WX, GROUND); c.translate(0, -Math.abs(step) * 4); }
        else c.rotate(strike(a) * 8 - hurtK * 9, WX, GROUND);
        c.scale(1 - br, 1 + br, WX, GROUND + 2);
        if (!facesRight(pixel, key)) c.scale(-1, 1, WX, 0);   // 몬스터 그림은 왼쪽을 보므로 싸우는 쪽(오른쪽)으로 뒤집는다
        r.set(WX - size / 2, GROUND + 3 - size, WX + size / 2, GROUND + 3);
        bmp.setFilterBitmap(!pixel);
        if (!s.dead) {
            float glow = 0.55f + 0.3f * (float) Math.sin(t * 4);
            bmp.setColorFilter(solid(GameState.RARITY_COLOR[rar]));
            bmp.setAlpha((int) (255 * glow));
            for (int i = 0; i < 4; i++) {
                c.save();
                c.translate(i == 0 ? 1.4f : i == 1 ? -1.4f : 0, i == 2 ? 1.4f : i == 3 ? -1.4f : 0);
                c.drawBitmap(b, null, r, bmp);
                c.restore();
            }
            bmp.setAlpha(255);
        }
        bmp.setColorFilter(hurtK > 0.3f ? HURT : null);
        c.drawBitmap(b, null, r, bmp);
        bmp.setColorFilter(null);
        bmp.setFilterBitmap(true);
        c.restore();
        return true;
    }

    /** 꺼내 둔 인형: 전사 어깨 뒤에 둥실 떠서 따라다닌다. 발밑에 작은 마법진, 둘레에 반짝이. 전사가 오른쪽을 보는 좌표 */
    private void dollAt(Canvas c, GameState s, double t, float x, float y) {
        String key = s.dollKey();
        if (key == null) return;
        Bitmap b = s.pixel ? sprite("px_m_" + key) : null;
        boolean pixel = b != null;
        if (b == null) b = sprite("m_" + key);
        if (b == null) return;
        float bob = (float) Math.sin(t * 2.6) * 2.2f, sz = 19;
        int col = GameState.RARITY_COLOR[Lin.DOLL_RAR[s.doll]];
        // 마법진
        fill.setColor((70 << 24) | (col & 0xFFFFFF));
        r.set(x - 9, y + 1, x + 9, y + 5);
        c.drawOval(r, fill);
        c.save();
        if (!facesRight(pixel, key)) c.scale(-1, 1, x, 0);
        c.rotate((float) Math.sin(t * 1.9) * 6, x, y);
        r.set(x - sz / 2, y - sz + bob, x + sz / 2, y + bob);
        bmp.setFilterBitmap(!pixel);
        bmp.setColorFilter(solid(0xFFFFFF));
        bmp.setAlpha(200);
        for (int i = 0; i < 4; i++) { c.save(); c.translate(i == 0 ? 0.8f : i == 1 ? -0.8f : 0, i == 2 ? 0.8f : i == 3 ? -0.8f : 0); c.drawBitmap(b, null, r, bmp); c.restore(); }
        bmp.setAlpha(255);
        bmp.setColorFilter(PASTEL);
        c.drawBitmap(b, null, r, bmp);
        bmp.setColorFilter(null);
        bmp.setFilterBitmap(true);
        c.restore();
        for (int i = 0; i < 3; i++) {
            double a = t * 2.2 + i * 2.09;
            float sx = x + (float) Math.cos(a) * 11, sy = y - 9 + bob + (float) Math.sin(a) * 4;
            fill.setColor(((Math.sin(a) > 0 ? 230 : 120) << 24) | (col & 0xFFFFFF));
            c.drawCircle(sx, sy, 1.1f, fill);
        }
    }

    /** 혈맹원: 전직 그림을 빌려 입고 뒷줄에서 거든다. 머리 위에 초록 이름 */
    private void clanMember(Canvas c, GameState s, int i, double t) {
        double left = s.clanUntil[i] - t;
        if (left <= 0) return;
        float x = WX + Lin.CLAN_DX[i], gy = GROUND - 12 + Lin.CLAN_DY[i] + s.spread * Lin.CLAN_DY[i] * 3, k = 0.42f;
        int face = Lin.CLAN_DX[i] < 0 ? 1 : -1;
        float fade = (float) Math.min(1, left / 0.5);
        String look = s.clanLook(i);
        shadow(c, x, gy + 3, 10, 1);
        float a = (float) ((t - s.clanAnim[i]) / 0.4);
        boolean acting = a >= 0 && a < 1;
        Bitmap b = null;
        if (s.pixel) {
            int n = frames("px_" + look + "_atk");
            if (acting && n > 1) b = sprite("px_" + look + "_atk_" + atkFrame(a, n));
            if (b == null) b = sprite("px_" + look + "_idle");
        }
        float br = (float) Math.sin(t * 3 + i) * 0.02f;
        c.save();
        c.scale(face, 1, x, 0);
        if (b != null && PX_LOOK_LEFT.contains(look)) c.scale(-1, 1, x, 0);
        if (b == null) c.rotate(strike(a) * 8, x, gy);
        c.scale(1 - br, 1 + br, x, gy + 2);
        float l = x - 45 * k, top = gy + 2 - 92 * k;
        r.set(l, top, l + 100 * k, top + 100 * k);
        bmp.setAlpha((int) (255 * fade));
        bmp.setColorFilter(null);
        if (b != null) { bmp.setFilterBitmap(false); c.drawBitmap(b, null, r, bmp); bmp.setFilterBitmap(true); }
        else { draw(c, look + "_body"); draw(c, look + "_face_normal"); draw(c, look + "_weapon"); }
        bmp.setAlpha(255);
        c.restore();
        outlined(c, Lin.CLAN[i], x, top + 8, 5f, 0xFF8CF08C, (int) (230 * fade));
    }

    /**
     * 강화 수치가 무기 빛으로 보인다 (+4 하양, +7 하늘, +9 보라, +11 붉은빛, +13 금빛).
     * back이면 칼 둘레 은은한 빛(몸 뒤), 아니면 빛 알갱이와 휘두를 때 남는 빛줄기(몸 앞). 전사가 오른쪽을 보는 좌표.
     */
    private void weaponGlow(Canvas c, GameState s, double t, boolean back) {
        int e = s.enhW, col = GameState.enhColor(e), rgb = col & 0xFFFFFF;
        float lv = Math.min(1f, (e - 3) / 10f);
        float a = (float) ((t - s.atkAnim) / ATK_DUR);
        boolean slam = s.swing > 0 && s.swing % 3 == 0;
        float px = WX + 12, py = GROUND - 14;                 // 칼 손잡이
        float ang = (float) Math.toRadians(-62 + (s.travel ? 40 : swingAngle(a) * (slam ? 1.25f : 1)));
        float bx = px + (float) Math.cos(ang) * 17, by = py + (float) Math.sin(ang) * 17;   // 칼날 가운데
        boolean swinging = a >= 0 && a < 1;
        // 도트 그림은 쉴 때 칼을 몸 뒤쪽 아래로 든다
        if (s.pixel && !swinging && !s.travel) { bx = WX - 10; by = GROUND - 14; }
        float pulse = 0.8f + 0.2f * (float) Math.sin(t * (3 + 4 * lv));
        if (back) {
            float rad = (10 + 10 * lv) * pulse;
            int al = Math.min(255, (int) ((120 + 130 * lv) * pulse));
            fill.setShader(new android.graphics.RadialGradient(bx, by, rad, (al << 24) | rgb, rgb, android.graphics.Shader.TileMode.CLAMP));
            c.drawCircle(bx, by, rad, fill);
            fill.setShader(null);
            return;
        }
        // 칼 위에 덧입히는 빛 (몸에 가려지지 않게 앞에서 SCREEN으로 밝힌다)
        float fr = (6 + 6 * lv) * pulse;
        fill.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SCREEN));
        fill.setShader(new android.graphics.RadialGradient(bx, by, fr, (Math.min(255, (int) ((110 + 120 * lv) * pulse)) << 24) | rgb, rgb, android.graphics.Shader.TileMode.CLAMP));
        c.drawCircle(bx, by, fr, fill);
        fill.setShader(null);
        fill.setXfermode(null);
        // 빛 알갱이: 높을수록 많고 빠르다
        int n = e >= 13 ? 6 : e >= 11 ? 5 : e >= 9 ? 4 : e >= 7 ? 3 : 2;
        for (int i = 0; i < n; i++) {
            double ph = (t * (0.7 + 0.15 * i) + i * 0.37) % 1;
            float r0 = 4 + 10 * (float) ((i * 0.61) % 1);
            float sx = bx + (float) Math.cos(ang) * (r0 - 7) + (float) Math.sin(t * 2 + i) * 3;
            float sy = by + (float) Math.sin(ang) * (r0 - 7) - (float) ph * (e >= 11 ? 14 : 8);
            if (s.pixel && !swinging && !s.travel) { sx = bx + (float) Math.sin(t * 2 + i * 1.7) * 6; sy = by + 4 - (float) ph * (e >= 11 ? 16 : 10); }
            fill.setColor(((int) (230 * (1 - ph)) << 24) | rgb);
            c.drawCircle(sx, sy, 0.9f + 0.6f * lv, fill);
        }
        // 휘두르면 그 빛깔의 빛줄기가 남는다
        if (a >= 0 && a < 1.3f) {
            float k = Math.min(1, a / 0.55f), fade = 1 - Math.max(0, (a - 0.3f) / 1f);
            line.setStyle(Paint.Style.STROKE);
            line.setStrokeCap(Paint.Cap.ROUND);
            line.setStrokeWidth(1.6f + 2.4f * lv);
            line.setColor(((int) (200 * fade * (0.5f + 0.5f * lv)) << 24) | rgb);
            r.set(px - 24, py - 24, px + 24, py + 24);
            c.drawArc(r, -110, 140 * k, false, line);
            line.setStrokeWidth(0.8f + lv);
            line.setColor(((int) (220 * fade) << 24) | 0xFFFFFF);
            c.drawArc(r, -100, 120 * k, false, line);
            line.setStrokeCap(Paint.Cap.BUTT);
        }
    }

    /** 창 안의 전사와 등 뒤의 펫, 체력·피버 막대. */
    private void hero(Canvas c, GameState s, double t) {
        float atkA = (float) ((t - s.atkAnim) / ATK_DUR);
        boolean slam = s.swing > 0 && s.swing % 3 == 0;
        float lunge = s.dead ? 0 : strike(atkA) * (slam ? 13 : 9);
        float hurt = pulse(t - s.hurtAnim, 0.2f);
        shadow(c, WX + s.face * lunge, GROUND + 3, 15, s.dead ? 1 : 1 - jump(atkA, slam) / 30f);
        if (!s.dead) aura(c, s, t, WX + s.face * lunge);
        c.save();
        c.scale(s.face, 1, WX, 0);
        // 흩어져 싸울 때(배경화면판)는 모은 펫이 둘 더 따라다닌다: 환생할수록 배경화면이 북적인다
        if (s.spread > 0) for (int j = 1; j <= Math.min(2, s.pets() - 1); j++) {
            float pb = (float) Math.sin(t * 3.1 + j * 2) * 1.6f, px = WX - 30 - j * 14, py = GROUND - 22 + j * 20 + pb;
            r.set(px, py, px + 22, py + 22);
            bmp.setColorFilter(null);
            String pk = "p_" + (s.pets() - 1 - j);
            boolean petFlip = s.pixel && sprite("px_" + pk) != null && !PX_PET_RIGHT.contains(pk.substring(2));
            if (petFlip) { c.save(); c.scale(-1, 1, r.centerX(), 0); }
            draw(c, pk);
            if (petFlip) c.restore();
        }
        if (s.pets() > 0) {
            // 가장 최근에 합류한 동료 펫이 등 뒤에서 따라다닌다
            float pb = (float) Math.sin(t * 3.4 + 1) * 1.6f;
            r.set(WX - 44, GROUND - 22 + pb, WX - 20, GROUND + 2 + pb);
            bmp.setColorFilter(null);
            // 영혼석이 모이면 펫이 자란 모습으로 바뀐다 (그 단계 그림이 없으면 아기 모습)
            String pk = "p_" + (s.pets() - 1);
            if (s.petStage() > 1 && sprite(pk + "_" + s.petStage()) != null) { pk += "_" + s.petStage(); r.inset(-3, -3); r.offset(0, -3); }
            // 펫도 전사와 같은 쪽(앞)을 본다. 도트 펫은 대부분 왼쪽을 보고 그려져 있어 뒤집는다
            boolean petFlip = s.pixel && sprite("px_" + pk) != null && !PX_PET_RIGHT.contains(pk.substring(2));
            if (petFlip) { c.save(); c.scale(-1, 1, r.centerX(), 0); }
            draw(c, pk);
            if (petFlip) c.restore();
        }
        if (!s.dead) dollAt(c, s, t, WX - 26, GROUND - 40);
        c.translate(lunge - hurt * 4, 0);
        warrior(c, s, t);
        c.restore();
        // 이름표: 성향 빛깔 (라우풀 파랑 · 중립 하양 · 카오틱 빨강)
        outlined(c, s.polyKey() != null ? Lin.POLY[s.poly] : s.jobTitle(), WX, GROUND - 64, 6f, s.alignColor(), 235);
        bar(c, WX, GROUND - 60, 36, (float) (s.hp / s.maxHp()), 0xFF4CD080);
        // 피버 게이지: 때릴수록 차고, 가득 차면 피버가 터진다
        float fk = s.feverOn() ? (float) ((s.feverUntil - t) / 8) : s.fever / (float) GameState.FEVER_HITS;
        fill.setColor(0xCC2B2540);
        r.set(WX - 18, GROUND - 54, WX + 18, GROUND - 51.5f);
        c.drawRoundRect(r, 1.5f, 1.5f, fill);
        fill.setColor(s.feverOn() ? 0xFFFF8A1F : 0xFFFFD34D);
        r.set(WX - 18, GROUND - 54, WX - 18 + 36 * Math.max(0, Math.min(1, fk)), GROUND - 51.5f);
        c.drawRoundRect(r, 1.5f, 1.5f, fill);
    }

    /**
     * 눈에 보이는 성장: 환생할수록 발밑 기운의 색이 바뀌고(1~2번 하늘색, 3~5번 보라, 6번부터 금빛),
     * 직업 단계만큼 작은 빛 알갱이가 몸 둘레를 돈다. 전설 무기(4등급 이상)를 들면 기운이 더 짙다.
     */
    private void aura(Canvas c, GameState s, double t, float x) {
        int rb = s.rebirths, tier = Math.min(5, s.tier());
        if (rb <= 0 && tier <= 0 && s.wRar < 4) return;
        int col = rb >= 6 ? 0xFFFFD34D : rb >= 3 ? 0xFFB070FF : rb >= 1 ? 0xFF6CC8FF : 0xFFE0E0E0;
        float k = 0.75f + 0.25f * (float) Math.sin(t * 2.4);
        float rad = 20 + Math.min(10, rb) * 0.8f + (s.wRar >= 4 ? 4 : 0);
        fill.setShader(new android.graphics.RadialGradient(x, GROUND, rad, (Math.round(150 * k) << 24) | (col & 0xFFFFFF), col & 0xFFFFFF, android.graphics.Shader.TileMode.CLAMP));
        c.save();
        c.scale(1, 0.32f, x, GROUND);
        c.drawCircle(x, GROUND, rad, fill);
        c.restore();
        fill.setShader(null);
        for (int i = 0; i < tier; i++) {
            double a = t * 1.6 + i * Math.PI * 2 / Math.max(1, tier);
            float ox = (float) Math.cos(a) * 16, oy = (float) Math.sin(a) * 5;
            boolean front = Math.sin(a) > 0;
            fill.setColor(((front ? 230 : 120) << 24) | (col & 0xFFFFFF));
            c.drawCircle(x + ox, GROUND - 22 + oy, front ? 1.6f : 1.2f, fill);
        }
    }

    /**
     * 바탕화면 전장(출격)에서 전사를 그린다. (x, y)는 발 위치, u는 전투 화면 1단위의 픽셀 수.
     * face는 바라보는 쪽(+1 오른쪽), atkAt·swing은 바깥에서 휘두른 때와 몇 번째인지, run이면 달리는 자세.
     */
    void heroAt(Canvas c, GameState s, float x, float y, float u, int face, double atkAt, int swing, boolean run, float lean) {
        double oa = s.atkAnim, oh = s.hurtAnim;
        int osw = s.swing;
        boolean otr = s.travel;
        s.atkAnim = atkAt; s.swing = swing; s.travel = run; s.hurtAnim = -9;
        try {
            double t = s.time;
            float atkA = (float) ((t - atkAt) / ATK_DUR);
            boolean slam = swing > 0 && swing % 3 == 0;
            float lunge = strike(atkA) * (slam ? 13 : 9);
            c.save();
            c.translate(x - WX * u, y - GROUND * u);
            c.scale(u, u);
            shadow(c, WX + face * lunge, GROUND + 3, 15, 1 - jump(atkA, slam) / 30f);
            c.scale(face, 1, WX, 0);
            if (lean != 0) c.rotate(lean, WX, GROUND);
            c.translate(lunge, 0);
            bmp.setAlpha(255);
            bmp.setColorFilter(null);
            warrior(c, s, t);
            c.restore();
        } finally {
            s.atkAnim = oa; s.swing = osw; s.travel = otr; s.hurtAnim = oh;
        }
    }

    /** 이펙트 그림 하나를 (cx, cy)에 그린다. k는 진행도(0~1). 바탕화면 전장에서 쓴다. */
    void fxAt(Canvas c, GameState s, String key, float cx, float cy, float size, float k, boolean flip) {
        if (k < 0 || k >= 1) return;
        boolean framed = s.pixel && frames("px_" + key + "_f") > 0;
        float sz = framed ? size * 1.05f : size * (0.55f + 0.55f * (float) Math.sqrt(k));
        r.set(cx - sz / 2, cy - sz / 2, cx + sz / 2, cy + sz / 2);
        bmp.setColorFilter(null);
        bmp.setAlpha(framed ? 255 : (int) (255 * Math.min(1, (1 - k) * 2.2f)));
        c.save();
        if (flip) c.scale(-1, 1, cx, 0);
        fxK = framed ? k : -1;
        draw(c, key);
        fxK = -1;
        c.restore();
        bmp.setAlpha(255);
    }

    /** 바탕화면 전장에서 쓰는 테두리 글자 (피해 숫자 등). */
    void label(Canvas c, String str, float x, float y, float size, int color, int alpha) { outlined(c, str, x, y, size, color, alpha); }

    private Bitmap buf;
    private Canvas bc;

    /** 몸·얼굴·무기를 겹쳐 그리는 캐릭터를 도트 칸에 맞춰 그린다. who: -1 전사, 0~2 동료. */
    private void pixelized(Canvas c, float cx, float cy, float pxu, int who, GameState s, double t) {
        if (buf == null) { buf = Bitmap.createBitmap(112, 112, Bitmap.Config.ARGB_8888); bc = new Canvas(buf); }
        buf.eraseColor(0);
        float half = 56 * pxu;
        bc.save();
        bc.scale(1 / pxu, 1 / pxu);
        bc.translate(-(cx - half), -(cy - half));
        if (who < 0) warriorLayers(bc, s, t); else allyLayers(bc, s, who, t);
        bc.restore();
        r.set(cx - half, cy - half, cx + half, cy + half);
        bmp.setColorFilter(null);
        bmp.setAlpha(255);
        bmp.setFilterBitmap(false);
        c.drawBitmap(buf, null, r, bmp);
        bmp.setFilterBitmap(true);
    }

    private void warriorLayers(Canvas c, GameState s, double t) {
        // 그림은 100x100 좌표계로 그려져 있고, 발이 y=92, 몸 중심이 x=45, 검 손잡이가 (64,66)이다
        final float k = 0.62f;
        float left = WX - 45 * k, top = GROUND + 2 - 92 * k;
        // 이동 중에는 통통 뛰듯이 걷는다
        float a = s.dead ? 9 : (float) ((t - s.atkAnim) / ATK_DUR);
        boolean slam = s.swing > 0 && s.swing % 3 == 0;
        float hurtK = s.dead ? 0 : pulse(t - s.hurtAnim, 0.2f);
        float step = (float) Math.sin(t * (s.travel ? 19 : 11));
        float bob = s.dead ? 0 : s.travel ? -Math.abs(step) * 4.5f : -jump(a, slam);
        // 숨쉬기: 발은 땅에 붙인 채 몸만 살짝 늘었다 줄었다 한다
        float br = s.dead || s.travel ? 0 : (float) Math.sin(t * 3.2) * 0.018f;
        c.save();
        if (s.dead) c.rotate(-80, WX, GROUND - 11);
        else if (s.travel) c.rotate(13 + step * 4, WX, GROUND);   // 달리기: 앞으로 숙인다
        else c.rotate(strike(a) * (slam ? 13 : 8) - hurtK * 9, WX, GROUND);
        c.translate(0, bob);
        c.scale(1 - br, 1 + br, WX, GROUND);
        r.set(left, top, left + 100 * k, top + 100 * k);
        bmp.setColorFilter(hurtK > 0.3f ? HURT : null);
        String look = s.look();
        draw(c, look + "_body");
        draw(c, look + (s.dead ? "_face_dead" : "_face_normal"));
        float swing = s.dead ? 40 : swingAngle(a) * (slam ? 1.25f : 1);
        float hx = left + 64 * k, hy = top + 66 * k;
        c.rotate(swing, hx, hy);
        if (!held(c, s.weaponKey(), hx, hy, k)) draw(c, look + "_weapon");
        c.restore();
    }

    static final float ATK_DUR = 0.26f;

    /** 휘두르기 각도: 살짝 뒤로 젖혔다가(준비) 크게 내려치고 천천히 돌아온다. */
    static float swingAngle(float a) {
        if (a < 0 || a >= 1) return 0;
        if (a < 0.18f) return -32 * ease(a / 0.18f);
        if (a < 0.45f) return -32 + 142 * ease((a - 0.18f) / 0.27f);
        return 110 * (1 - ease((a - 0.45f) / 0.55f));
    }

    /** 몸이 앞으로 실리는 정도 (0~1). 내려치는 순간에 가장 크다. */
    static float strike(float a) {
        if (a < 0 || a >= 1) return 0;
        if (a < 0.18f) return -0.25f * ease(a / 0.18f);
        if (a < 0.45f) return -0.25f + 1.25f * ease((a - 0.18f) / 0.27f);
        return 1 - ease((a - 0.45f) / 0.55f);
    }

    /** 내려찍기(3타)는 뛰어올랐다가 찍는다. */
    static float jump(float a, boolean slam) {
        if (!slam || a < 0 || a >= 0.5f) return 0;
        return (float) Math.sin(a / 0.5f * Math.PI) * 9;
    }

    static float ease(float x) { x = Math.max(0, Math.min(1, x)); return x * x * (3 - 2 * x); }

    // 무기 아이콘을 손에 쥐는 방법: {종류, 손잡이 x, 손잡이 y} (아이콘 크기에 대한 비율)
    // 종류 0 = 손잡이가 왼쪽 아래인 대각선, 1 = 세로로 선 것, 2 = 가운데를 쥐는 것(활·책), 3 = 손잡이가 오른쪽 아래, 4 = 낫(날이 얼굴을 가리지 않게 뒤집어 든다)
    private static final float[][][] HOLD = {
            {{0, .26f, .78f}, {0, .30f, .80f}, {2, .5f, .5f}, {0, .33f, .82f}, {0, .20f, .82f}, {3, .74f, .78f}, {0, .24f, .78f}, {1, .5f, .78f}},
            {{0, .18f, .82f}, {1, .5f, .80f}, {2, .5f, .5f}, {1, .5f, .82f}, {1, .5f, .82f}, {1, .5f, .80f}, null, {0, .20f, .86f}},
            {{0, .16f, .84f}, {2, .5f, .5f}, {4, .30f, .86f}, {1, .5f, .84f}, {1, .5f, .82f}, {2, .5f, .5f}, {1, .5f, .86f}, {2, .5f, .5f}},
            {null, null, {0, .18f, .86f}, {1, .5f, .82f}, {0, .26f, .84f}, {4, .42f, .88f}, {2, .5f, .5f}, null},
    };

    /** 장착한 무기 아이콘을 손 위치에 맞춰 그린다. 그림이 없으면 false (직업 기본 무기를 그린다). */
    private boolean held(Canvas c, String key, float hx, float hy, float k) {
        if (key == null) return false;
        Bitmap b = sprite(key), pb = state != null && state.pixel ? sprite("px_" + key) : null;
        if (b != null && pb != null) b = pb;
        int rar = key.charAt(4) - '0', idx = key.charAt(6) - '0';
        float[] h = b == null || rar < 0 || rar > 3 || idx < 0 || idx > 7 ? null : HOLD[rar][idx];
        if (h == null) return false;
        float sz = (h[0] == 2 ? 34 : 46) * k;
        c.save();
        c.translate(hx, hy);
        if (h[0] == 0) c.rotate(-22); else if (h[0] == 1) c.rotate(20); else if (h[0] == 3) { c.rotate(-22); c.scale(-1, 1); } else if (h[0] == 4) { c.rotate(65); c.scale(-1, 1); }
        float gx = h[1];
        if (h[0] == 2) c.translate(5 * k, -4 * k);
        r.set(-gx * sz, -h[2] * sz, (1 - gx) * sz, (1 - h[2]) * sz);
        bmp.setColorFilter(null);
        bmp.setFilterBitmap(pb == null);
        c.drawBitmap(b, null, r, bmp);
        bmp.setFilterBitmap(true);
        c.restore();
        return true;
    }

    /** 파티 동료: 전사 뒤쪽 줄에 조금 작게 서서 각자 싸운다. */
    private void ally(Canvas c, GameState s, int i, double t) {
        // 몬스터 무리에 가려지지 않도록 한 단 높은 뒷줄에 선다
        final float k = 0.46f, x = GameState.allyX(i), gy = GROUND - 17;
        float left = x - 45 * k, top = gy + 2 - 92 * k;
        shadow(c, x, gy + 3, 11, 1);
        if (s.pixel && pixelChar(c, s, t, "a" + i, i)) return;
        if (s.pixel && sprite("px_a" + i + "_body") != null) pixelized(c, x, gy - 22, 100 * k / 48f, i, s, t);
        else allyLayers(c, s, i, t);
    }

    private void allyLayers(Canvas c, GameState s, int i, double t) {
        final float k = 0.46f, x = GameState.allyX(i), gy = GROUND - 17;
        float left = x - 45 * k, top = gy + 2 - 92 * k;
        float br = s.travel ? 0 : (float) Math.sin(t * 3 + i * 2) * 0.02f;
        float act = pulse(t - s.allyAnim[i], 0.25f);
        c.save();
        c.scale(s.dead ? 1 : s.allyFace[i], 1, x, 0);
        c.translate(0, s.travel ? -Math.abs((float) Math.sin(t * 11 + i)) * 2.5f : 0);
        // 쏘거나 주문을 욀 때 반동으로 몸이 뒤로 젖혀진다
        c.rotate(-act * (i == 2 ? 4 : 7), x, gy);
        c.scale(1 - br, 1 + br, x, gy);
        r.set(left, top, left + 100 * k, top + 100 * k);
        bmp.setColorFilter(null);
        draw(c, "a" + i + "_body");
        draw(c, "a" + i + (s.dead ? "_face_sad" : "_face_normal"));
        c.rotate(pulse(t - s.allyAnim[i], 0.25f) * (i == 0 ? 25 : 60), left + 64 * k, top + 66 * k);
        draw(c, "a" + i + "_weapon");
        c.restore();
    }

    private float fxK = -1;   // 지금 그리는 이펙트의 진행도 (0~1). 이펙트가 아니면 -1

    private void draw(Canvas c, String name) {
        // 도트 모드에서는 이펙트도 도트로 바꿔 그린다
        if (state != null && state.pixel) {
            // 한 번 터지는 이펙트는 진행도에 맞는 프레임을, 계속 타오르는 기운은 시간에 따라 도는 프레임을 쓴다
            Bitmap p = null;
            boolean fx = name.startsWith("fx_");
            int n = fx && fxK >= 0 ? frames("px_" + name + "_f") : 0;
            if (n > 0) p = sprite("px_" + name + "_f_" + Math.min(n - 1, (int) (fxK * n)));
            if (fx && p == null && (n = frames("px_" + name + "_l")) > 0) p = sprite("px_" + name + "_l_" + (int) (state.time * 10) % n);
            if (p == null) p = sprite("px_" + name);
            if (p != null) {
                bmp.setFilterBitmap(false);
                c.drawBitmap(p, null, r, bmp);
                bmp.setFilterBitmap(true);
                return;
            }
        }
        Bitmap b = sprite(name);
        if (b != null) c.drawBitmap(b, null, r, bmp);
    }

    // ---------- 몬스터 ----------

    /** 몬스터 그림은 대부분 왼쪽(또는 정면)을 본다. 오른쪽을 보고 그려진 도트 그림만 여기 적어 두고 반대로 뒤집는다. */
    static final java.util.Set<String> PX_FACES_RIGHT = new java.util.HashSet<>(java.util.Arrays.asList(
            "lizardman", "scorpion", "kobold", "kraken_tentacle", "goblin_archer"));

    /** 도트 캐릭터는 오른쪽 보기가 기준. 왼쪽(또는 왼쪽 정면)을 보고 그려진 것. */
    static final java.util.Set<String> PX_LOOK_LEFT = new java.util.HashSet<>(java.util.Arrays.asList(
            "c02", "c12", "c13", "c31", "c34"));
    /** 도트 펫은 대부분 왼쪽을 본다. 오른쪽을 보고 그려진 것. */
    static final java.util.Set<String> PX_PET_RIGHT = new java.util.HashSet<>(java.util.Arrays.asList(
            "6_3", "8", "8_2", "8_3", "10_3", "12_2"));

    static boolean facesRight(boolean pixel, String key) {
        return pixel && PX_FACES_RIGHT.contains(key);
    }

    private final android.graphics.PorterDuffColorFilter[] tintF = new android.graphics.PorterDuffColorFilter[1];
    private int tintC;

    /** 바탕화면 전장에서 달려오는 몬스터를 주어진 자리에 그린다. tintK만큼 배경화면 색 그림자로 덮는다. */
    void runner(Canvas c, GameState s, GameState.Mon m, RectF at, boolean flip, int tint, float tintK) {
        Bitmap b = s.pixel ? sprite((m.boss && sprite("px_mb_" + m.key) != null ? "px_mb_" : "px_m_") + m.key) : null;
        boolean pixel = b != null;
        if (b == null) b = sprite("m_" + m.key);
        if (b == null) return;
        c.save();
        if (flip != facesRight(pixel, m.key)) c.scale(-1, 1, at.centerX(), 0);
        bmp.setFilterBitmap(!pixel);
        bmp.setAlpha(255);
        bmp.setColorFilter(m.golden ? GOLD : null);
        c.drawBitmap(b, null, at, bmp);
        if (tintK > 0.02f) {
            if (tintF[0] == null || tintC != tint) { tintC = tint; tintF[0] = new android.graphics.PorterDuffColorFilter(tint | 0xFF000000, android.graphics.PorterDuff.Mode.SRC_IN); }
            bmp.setColorFilter(tintF[0]);
            bmp.setAlpha((int) (255 * Math.min(1, tintK)));
            c.drawBitmap(b, null, at, bmp);
        }
        bmp.setAlpha(255);
        bmp.setColorFilter(null);
        bmp.setFilterBitmap(true);
        c.restore();
    }

    private void monster(Canvas c, GameState s, GameState.Mon m, double t) {
        if (t < m.born) return;   // 아직 화면 저편에서 달려오는 중
        float hitK = pulse(t - m.hitAt, 0.2f), atkK = pulse(t - m.atkAt, 0.3f);
        // 맞을 때와 때릴 때는 그 자세의 그림으로 바꾼다 (없으면 기본 그림)
        Bitmap b = hitK > 0 ? sprite("m_" + m.key + "_h") : atkK > 0 ? sprite("m_" + m.key + "_a") : null;
        if (b == null) b = sprite("m_" + m.key);
        float x = (float) m.x, size = m.fb ? 100 : m.boss ? 78 : m.golden ? 48 : m.swarm ? 34 : 40;
        // 도트 그림이 있는 몬스터는 그것으로 바꾸고, 공격은 프레임을 넘겨 가며 보여 준다
        // 보스로 크게 나올 때는 큰 판(px_mb_, 작은 판에서 도트를 쪼개 만든 것)을 써서 도트 칸 크기를 맞춘다 (지역 보스는 기본 그림이 이미 큰 판)
        String pk = s.pixel ? (m.boss && sprite("px_mb_" + m.key) != null ? "px_mb_" : "px_m_") + m.key : null;
        Bitmap pb = pk != null ? sprite(pk) : null;
        boolean pixel = pb != null;
        if (pixel) {
            int n = frames(pk + "_atk");
            float pa = (float) ((t - m.atkAt + 0.1) / 0.42);
            b = n > 1 && pa >= 0 && pa < 1 ? sprite(pk + "_atk_" + atkFrame(pa, n)) : null;
            if (b == null) b = pb;
        }
        float in = (float) Math.min(1, (t - m.born) / 0.45);   // 등장 진행도
        // 때릴 때는 살짝 물러났다가 덮친다
        float aa = (float) ((t - m.atkAt) / 0.32);
        float bite = strike(aa) * (m.boss ? 14 : 10) * -m.side;
        float hit = pulse(t - m.hitAt, 0.2f);
        // 걸어올 때는 통통 뛰고, 서 있을 때는 숨만 쉰다
        double ph = t * (m.boss ? 6 : 10) + m.born * 7;
        float hop = m.moving && in >= 1 ? (float) Math.abs(Math.sin(ph)) : 0;
        float bob = -hop * (m.boss ? 2.5f : 4);
        // 떨어져 내려온 몬스터는 착지할 때 납작해진다
        float land = m.entry == 1 ? pulse(t - m.born - 0.45, 0.22f) : 0;
        float sq = 1 + (float) Math.sin(t * (m.boss ? 2.6 : 4.2) + m.born * 3) * 0.028f + hit * 0.2f + land * 0.22f - hop * 0.07f
                + Math.max(0, strike(aa)) * 0.1f;
        float drop = m.entry == 1 ? (1 - in * in) * -90 : 0;
        float rise = m.entry == 2 ? in : 1;
        float size0 = size;
        if (rise > 0.3f) shadow(c, x + bite, GROUND + 2 + s.monDy(m), size0 * 0.36f, 1 - Math.min(0.7f, (hop * 4 - drop) / 60f));
        c.save();
        c.translate(bite + hit * 3 * m.side, drop + s.monDy(m));
        if (m.entry == 2 && in < 1) {
            // 땅에서 솟아오르는 동안 흙먼지
            fill.setColor(0x66806A50);
            r.set(x - 16, GROUND - 3, x + 16, GROUND + 5);
            c.drawOval(r, fill);
        }
        c.save();
        // 그림은 왼쪽을 보고 있으므로 왼쪽에서 오는 몬스터는 뒤집는다
        // 맞으면 뒤로 젖혀지고, 걸을 때는 앞으로 기운다
        c.rotate(m.side * hit * (m.boss ? 5 : 13) - m.side * hop * 3, x, GROUND + 3);
        c.scale(m.side < 0 != facesRight(pixel, m.key) ? -sq : sq, rise / sq, x, GROUND + 3);
        r.set(x - size / 2, GROUND + 3 - size + bob, x + size / 2, GROUND + 3 + bob);
        // 강타를 모으는 보스는 붉게 깜빡이고, 분노한 보스는 붉은 기가 돈다
        boolean charging = m.chargeAt >= 0 && Math.sin((t - m.chargeAt) * 30) > 0;
        bmp.setColorFilter(hit > 0.25f ? FLASH : charging ? CHARGE : m.rage ? RAGE : m.golden ? GOLD : null);
        if (t < m.stunUntil) bmp.setColorFilter(STUN);
        bmp.setFilterBitmap(!pixel);
        if (b != null) c.drawBitmap(b, null, r, bmp);
        bmp.setFilterBitmap(true);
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
        // 필드 보스는 덩치가 커서 막대·이름이 화면 위로 나가지 않게 내려 단다
        float by = m.fb ? Math.max(top - 12, 34) : top - (m.boss ? 12 : 5);
        if (in >= 1 && (m.boss || m.golden || t - m.hitAt < 1.2)) {
            bar(c, x, by, m.fb ? 70 : m.boss ? 50 : 20, (float) (m.hp / m.max), m.golden ? 0xFFFFC21F : m.fb ? 0xFFFF7A2E : 0xFFFF5470);
            // 몬스터 이름 (필드 보스·공성은 따로 단다)
            String nm = m.fb || (m != s.target && !m.boss) ? null : Lin.monName(m.key);   // 무리 전부에 달면 어지러우니 노리는 몹과 보스만
            if (nm != null) outlined(c, nm, x, by - 3, m.boss ? 6f : 4.6f, m.boss ? 0xFFFFC870 : 0xFFF2EEE6, 225);
        }
        if (s.dark) blood(c, m, t, x, top, size);
        if (m.fb && m.title != null && in >= 1) outlined(c, (m.siege ? "공성 " : "필드 보스 ") + m.title, x, by - 4, 7.5f, 0xFFFFB070, 255);
        c.restore();
    }

    private Bitmap sprite(String key) {
        Bitmap b = sprites.get(key);
        if (b == null) {
            int id = getResources().getIdentifier(key, "drawable", getContext().getPackageName());
            if (id == 0 && key.startsWith("px_mb_")) return bossSprite(key);
            if (id == 0) return null;
            b = BitmapFactory.decodeResource(getResources(), id);
            if (b != null) sprites.put(key, b);
        }
        return b;
    }

    /** 작은 판에서 이보다 작은 그림은 보스로 키울 때 도트를 한 번 쪼갠다 (지역 보스는 이미 큰 판). */
    static final int BOSS_SPLIT_MAX = 72;
    private final java.util.HashSet<String> noBoss = new java.util.HashSet<>();

    /**
     * 일반 몬스터가 스테이지 보스로 크게 나올 때 쓸 큰 판(px_mb_)을 작은 판(px_m_)에서 만든다.
     * 작은 판을 그대로 두 배 가까이 키우면 도트 한 칸이 다른 몬스터의 두 배라 굵어 보이므로,
     * 도트 그림용 확대(Scale2x)로 칸을 반으로 쪼개 둔다. 대각선 외곽선은 계단이 잘게 다듬어진다.
     */
    private Bitmap bossSprite(String key) {
        if (noBoss.contains(key)) return null;
        Bitmap src = sprite("px_m_" + key.substring(6));
        if (src == null || src.getWidth() >= BOSS_SPLIT_MAX) { noBoss.add(key); return null; }
        int w = src.getWidth(), h = src.getHeight();
        int[] in = new int[w * h];
        src.getPixels(in, 0, w, 0, 0, w, h);
        Bitmap b = Bitmap.createBitmap(w * 2, h * 2, Bitmap.Config.ARGB_8888);
        b.setPixels(scale2x(in, w, h), 0, w * 2, 0, 0, w * 2, h * 2);
        sprites.put(key, b);
        return b;
    }

    /** Scale2x(EPX): 도트 한 칸을 2x2로 나누되, 이웃이 같은 색으로 꺾이는 모서리만 그 색으로 채운다. */
    static int[] scale2x(int[] p, int w, int h) {
        int[] o = new int[w * h * 4];
        int ow = w * 2;
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int e = p[y * w + x];
            int b = y > 0 ? p[(y - 1) * w + x] : e, hh = y < h - 1 ? p[(y + 1) * w + x] : e;
            int d = x > 0 ? p[y * w + x - 1] : e, f = x < w - 1 ? p[y * w + x + 1] : e;
            int e0 = e, e1 = e, e2 = e, e3 = e;
            if (b != hh && d != f) {
                if (d == b) e0 = d;
                if (b == f) e1 = f;
                if (d == hh) e2 = d;
                if (hh == f) e3 = f;
            }
            int i = (y * 2) * ow + x * 2;
            o[i] = e0; o[i + 1] = e1; o[i + ow] = e2; o[i + ow + 1] = e3;
        }
        return o;
    }

    /** 깜짝 이벤트: 눈에 띄게 통통 튀고, 남은 시간이 줄어드는 띠와 '톡!' 표시가 붙는다. */
    // ---------- 바탕화면 특화: 하늘·모닥불·알림 상자·잠깐 요약 ----------

    /** 폰 상태 날씨: 밤(시각이나 배터리 부족)·저녁·새벽에 전사 둘레가 그 빛으로 물든다. 가장자리는 투명해서 네모난 틀이 보이지 않는다. */
    private void skyLayer(Canvas c, GameState s, double t) {
        int sky = s.sky();
        if (sky == GameState.SKY_DAY) return;
        boolean night = sky == GameState.SKY_NIGHT;
        int rgb = night ? 0x1A1F4A : sky == GameState.SKY_DUSK ? 0xFF7043 : 0xF48FB1;
        int a = night ? 120 : 64;
        fill.setShader(new RadialGradient(WX, 70, 118, new int[]{(a << 24) | rgb, ((a / 2) << 24) | rgb, rgb},
                new float[]{0f, 0.6f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(WX, 70, 118, fill);
        fill.setShader(null);
        if (night) {
            // 별과 달
            for (int i = 0; i < 7; i++) {
                float tw = 0.5f + 0.5f * (float) Math.sin(t * (2 + rnd(i, 11)) + i * 1.7);
                fill.setColor(Color.argb((int) (90 + 140 * tw), 255, 250, 220));
                c.drawCircle(WX - 80 + rnd(i, 12) * 160, 8 + rnd(i, 13) * 34, 0.7f + 0.6f * tw, fill);
            }
            float mx = WX + 68, my = 20;
            fill.setColor(0x55FFF3B0);
            c.drawCircle(mx, my, 11, fill);
            fill.setColor(0xFFFFF3B0);
            c.drawCircle(mx, my, 7, fill);
            fill.setColor(0xFF1A1F4A);
            c.drawCircle(mx + 3.5f, my - 2.5f, 6, fill);
            if (s.lowBattery()) {
                // 배터리가 적어서 밤이 됐다는 표시
                stroke(0xFFFFFFFF, 0.9f);
                r.set(mx - 8, my + 11, mx + 5, my + 17);
                c.drawRoundRect(r, 1, 1, line);
                fill.setColor(0xFFFFFFFF);
                c.drawRect(mx + 5, my + 12.5f, mx + 6.5f, my + 15.5f, fill);
                fill.setColor(s.battery <= 10 ? 0xFFFF5252 : 0xFFFFC107);
                c.drawRect(mx - 7, my + 12, mx - 7 + 11 * Math.max(0.08f, s.battery / 100f), my + 16, fill);
            }
        }
    }

    /** 충전 중: 전사 등 뒤에 모닥불이 타오르고, 싸우지 않는 동안 회복한다. */
    private void campfire(Canvas c, GameState s, double t) {
        if (!s.resting()) return;
        float x = WX - s.face * 30, y = GROUND + 1;
        float fl = 0.85f + 0.15f * (float) Math.sin(t * 13) * (float) Math.sin(t * 7.3);
        float glow = 26 * fl;
        fill.setShader(new RadialGradient(x, y - 8, glow, new int[]{0x88FFB74D, 0x33FF7043, 0}, new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(x, y - 8, glow, fill);
        fill.setShader(null);
        // 장작
        for (int i = -1; i <= 1; i += 2) {
            c.save();
            c.rotate(i * 22, x, y);
            fill.setColor(0xFF6D4C41);
            r.set(x - 9, y - 2, x + 9, y + 1.5f);
            c.drawRoundRect(r, 1.5f, 1.5f, fill);
            fill.setColor(0xFF8D6E63);
            c.drawCircle(x + 9 * i, y - 0.2f, 1.6f, fill);
            c.restore();
        }
        // 불꽃 세 겹
        int[] col = {0xFFFF7043, 0xFFFFB300, 0xFFFFF59D};
        for (int i = 0; i < 3; i++) {
            float hgt = (13 - i * 3.5f) * (0.85f + 0.2f * (float) Math.sin(t * (11 + i * 3) + i));
            float wd = 5.5f - i * 1.5f;
            float sway = (float) Math.sin(t * 6 + i) * 1.2f;
            path.rewind();
            path.moveTo(x - wd, y - 1);
            path.quadTo(x - wd, y - hgt * 0.55f, x + sway, y - hgt);
            path.quadTo(x + wd, y - hgt * 0.55f, x + wd, y - 1);
            path.close();
            fill.setColor(col[i]);
            c.drawPath(path, fill);
        }
        // 튀는 불티
        for (int i = 0; i < 3; i++) {
            float k = (float) ((t * 0.9 + i / 3.0) % 1);
            fill.setColor(Color.argb((int) (220 * (1 - k)), 255, 200, 80));
            c.drawCircle(x + (float) Math.sin(t * 3 + i * 2) * 4, y - 12 - k * 18, 0.9f, fill);
        }
        // 쉬는 동안 회복하는 표시
        if (s.mons.isEmpty() && !s.dead && s.hp < s.maxHp()) {
            float k = (float) ((t * 0.8) % 1);
            outlined(c, "+", WX + 8, GROUND - 40 - k * 12, 8, 0xFF7CF29C, (int) (255 * (1 - k)));
        }
    }

    /** 알림 상자: 화면 맨 위(상단바)에서 떨어져 전사 곁에 놓이고, 그 알림을 확인하면 열린다. */
    private void nchests(Canvas c, GameState s, double t) {
        float top = Math.min(s.sceneTop, -24);
        for (int i = 0; i < s.nchests.size(); i++) {
            GameState.NChest ch = s.nchests.get(i);
            float age = (float) (t - ch.born);
            float fall = Math.min(1, age / 0.8f);
            float ground = GROUND - 6, x = ch.x;
            float y = top + (ground - top) * fall * fall;
            if (age > 0.8f) y -= Math.abs((float) Math.sin((age - 0.8f) * 9)) * 6 * (float) Math.exp(-(age - 0.8f) * 3.5f);
            if (fall < 1) {
                // 떨어지는 자취
                stroke(0x99FFFFFF, 1.4f);
                c.drawLine(x, Math.max(top, y - 40), x, y - 8, line);
            }
            shadow(c, x, GROUND + 2, 8, fall);
            float sz = 20, al = 1, sc = 1;
            if (ch.openAt >= 0) {
                float ok = (float) (t - ch.openAt) / 1.4f;
                sc = 1 + 0.35f * pulse(t - ch.openAt, 0.3f);
                al = Math.max(0, Math.min(1, (1 - ok) * 2.5f));
                if (ch.gold != null) outlined(c, ch.gold, x, y - 16 - ok * 14, 8, 0xFFFFD34D, (int) (255 * al));
            }
            c.save();
            c.scale(sc, sc, x, y + sz / 2);
            r.set(x - sz / 2, y - sz / 2, x + sz / 2, y + sz / 2);
            bmp.setColorFilter(null);
            bmp.setAlpha((int) (255 * al));
            draw(c, "fx_chest");
            bmp.setAlpha(255);
            c.restore();
            if (ch.openAt < 0 && fall >= 1) {
                // 알림 표시: 빨간 동그라미가 콩콩
                float b = (float) Math.abs(Math.sin(t * 4 + i));
                fill.setColor(0xFFFF3D3D);
                c.drawCircle(x + 8, y - 10 - b * 2, 4, fill);
                outlined(c, "!", x + 8, y - 7.5f - b * 2, 6.5f, 0xFFFFFFFF, 255);
            }
        }
    }

    private final GameState.Mon rcMon = new GameState.Mon();

    /**
     * 화면을 켜면 자는 동안 있었던 일을 세 칸 도트 만화로 3초쯤 보여 준다. (x0, y0)은 왼쪽 위, u는 1단위의 픽셀 수.
     * 200x80 크기: 잠든 사이(시간) / 싸운 일(처치 수) / 얻은 것(골드·스테이지).
     */
    void recap(Canvas c, GameState s, float x0, float y0, float u) {
        GameState.Recap rc = s.recap;
        if (rc == null || rc.startAt < 0) return;
        double t = s.time;
        float k = (float) (t - rc.startAt);
        if (k < 0 || k >= GameState.RECAP_SEC) return;
        float fade = Math.min(1, (float) (GameState.RECAP_SEC - k) / 0.4f);
        text.setTypeface(s.pixel ? Game.pixelFont(getContext(), true) : Typeface.DEFAULT_BOLD);
        c.save();
        c.translate(x0, y0);
        c.scale(u, u);
        if (fade < 1) c.saveLayerAlpha(-10, -10, 210, 90, (int) (255 * fade));
        float tin = Math.min(1, k / 0.25f);
        fill.setColor(Color.argb((int) (220 * tin), 43, 37, 64));
        r.set(52, 0, 148, 12);
        c.drawRoundRect(r, 6, 6, fill);
        outlined(c, "자는 동안 있었던 일", 100, 9, 7.5f, 0xFFFFE14D, (int) (255 * tin));
        String[] cap = new String[3], cap2 = new String[3];
        long h = rc.awaySec / 3600, m = rc.awaySec % 3600 / 60;
        cap[0] = h > 0 ? h + "시간 " + m + "분" : m + "분";
        cap2[0] = "쿨쿨…";
        cap[1] = "×" + GameState.fmt(rc.kills) + " 처치";
        cap2[1] = rc.items > 0 ? "장비 " + rc.items + "개" : "열심히 싸움";
        cap[2] = "+" + GameState.fmt(rc.gold) + "G";
        cap2[2] = rc.stage1 > rc.stage0 ? "STAGE " + rc.stage0 + "→" + rc.stage1 : rc.lv1 > rc.lv0 ? "Lv." + rc.lv0 + "→" + rc.lv1 : "든든하다";
        int[] bg = {0xFF2A2F5A, 0xFFFFF3D6, 0xFFFFE9A8};
        for (int i = 0; i < 3; i++) {
            float pk = (k - 0.15f - i * 0.5f) / 0.3f;
            if (pk <= 0) continue;
            float in = Math.min(1, pk);
            float px = 4 + i * 65, py = 15, pw = 62, ph = 62;
            c.save();
            float sc = 0.55f + 0.45f * in + (float) Math.sin(in * Math.PI) * 0.1f;
            c.rotate((i - 1) * 2.5f, px + pw / 2, py + ph / 2);
            c.scale(sc, sc, px + pw / 2, py + ph / 2);
            fill.setColor(0x55000000);
            r.set(px + 1.5f, py + 2, px + pw + 1.5f, py + ph + 2);
            c.drawRoundRect(r, 4, 4, fill);
            fill.setColor(bg[i]);
            r.set(px, py, px + pw, py + ph);
            c.drawRoundRect(r, 4, 4, fill);
            c.save();
            c.clipRect(px + 1, py + 1, px + pw - 1, py + ph - 1);
            float fx = px + pw / 2, fy = py + 44;
            float lk = k - 0.15f - i * 0.5f;
            if (i == 0) {
                for (int j = 0; j < 5; j++) {
                    fill.setColor(0xCCFFF8D0);
                    c.drawCircle(px + 6 + rnd(j, 21) * (pw - 12), py + 5 + rnd(j, 22) * 18, 0.8f, fill);
                }
                fill.setColor(0xFFFFF3B0);
                c.drawCircle(px + pw - 12, py + 11, 6, fill);
                fill.setColor(bg[0]);
                c.drawCircle(px + pw - 9, py + 9, 5, fill);
                fill.setColor(0xFF3B4275);
                c.drawRect(px, fy + 2, px + pw, py + ph, fill);
                heroAt(c, s, fx - 4, fy + 2, 0.45f, 1, -9, 0, false, 0);
                for (int j = 0; j < 3; j++) {
                    float zk = (lk * 0.8f + j / 3f) % 1;
                    outlined(c, "z", fx + 8 + zk * 10, fy - 22 - zk * 12, 5 + zk * 3, 0xFFFFFFFF, (int) (255 * (1 - zk)));
                }
            } else if (i == 1) {
                fill.setColor(0xFFE8D5A8);
                c.drawRect(px, fy + 2, px + pw, py + ph, fill);
                float cyc = (lk % 0.5f);
                heroAt(c, s, fx - 12, fy + 2, 0.45f, 1, t - cyc, (int) (lk / 0.5f) + 1, false, 0);
                rcMon.key = GameState.ZONE_MON[s.zone()][0];
                rcMon.golden = false; rcMon.boss = false;
                float hk = pulse(cyc - 0.08f, 0.2f);
                r.set(fx + 4 + hk * 3, fy - 18, fx + 24 + hk * 3, fy + 2);
                runner(c, s, rcMon, r, false, 0, 0);
                fxAt(c, s, "fx_slash", fx + 10, fy - 9, 22, cyc / 0.24f, false);
            } else {
                fill.setColor(0xFFF2C94C);
                c.drawRect(px, fy + 2, px + pw, py + ph, fill);
                float glow = 18 + 2 * (float) Math.sin(t * 6);
                fill.setShader(new RadialGradient(fx, fy - 10, glow, new int[]{0xCCFFFFFF, 0x33FFF59D, 0}, new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
                c.drawCircle(fx, fy - 10, glow, fill);
                fill.setShader(null);
                r.set(fx - 13, fy - 24, fx + 13, fy + 2);
                bmp.setColorFilter(null);
                bmp.setAlpha(255);
                draw(c, "fx_chest");
                fxAt(c, s, "fx_coins", fx, fy - 20, 26, (lk % 0.7f) / 0.7f, false);
            }
            c.restore();
            stroke(INK, 1.6f);
            r.set(px, py, px + pw, py + ph);
            c.drawRoundRect(r, 4, 4, line);
            outlined(c, cap[i], px + pw / 2, py + 10, 7.5f, i == 2 ? 0xFFFFD34D : 0xFFFFFFFF, 255);
            outlined(c, cap2[i], px + pw / 2, py + ph - 4, 6.5f, 0xFFFFFFFF, 255);
            c.restore();
        }
        if (fade < 1) c.restore();
        c.restore();
    }

    private void event(Canvas c, GameState s, double t) {
        GameState.Ev e = s.ev;
        if (e == null) return;
        float age = (float) (t - e.born), in = Math.min(1, age / 0.3f);
        float hit = pulse(t - e.hitAt, 0.2f);
        float x = e.x, y = e.y, size;
        String key;
        if (e.kind == GameState.EV_CHEST) { key = "fx_chest"; size = 40; y += -Math.abs((float) Math.sin(t * 5)) * 4 - (1 - in) * 70; }
        else if (e.kind == GameState.EV_GOBLIN) { key = "m_kobold"; size = 36; y += -Math.abs((float) Math.sin(t * 13)) * 6; }
        else { key = "fx_gem"; size = 30; y += (float) Math.sin(t * 3) * 4; }
        // 뒤에서 빛이 퍼진다
        float glow = size * (0.75f + 0.12f * (float) Math.sin(t * 6));
        fill.setShader(new RadialGradient(x, y, glow, new int[]{0x99FFF2A8, 0x33FFE14D, 0}, new float[]{0f, 0.6f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, glow, fill);
        fill.setShader(null);
        if (e.kind != GameState.EV_GEM) shadow(c, x, GROUND + 3, size * 0.36f, 1 - (e.y - y) / 40f);
        c.save();
        float sq = 1 + hit * 0.3f;
        // 그림은 왼쪽을 보고 있으므로 오른쪽으로 달릴 때 뒤집는다
        c.scale((e.kind == GameState.EV_GOBLIN && e.dir > 0 ? -1 : 1) * sq * in, in / sq, x, y + size / 2);
        r.set(x - size / 2, y - size / 2, x + size / 2, y + size / 2);
        bmp.setColorFilter(e.kind == GameState.EV_GOBLIN ? (hit > 0.3f ? FLASH : GOLD) : null);
        draw(c, key);
        bmp.setColorFilter(null);
        c.restore();
        float left = (float) ((e.until - t) / (e.until - e.born));
        bar(c, x, y - size / 2 - 7, 22, left, left < 0.3f ? 0xFFFF5470 : 0xFFFFD34D);
        outlined(c, e.kind == GameState.EV_GOBLIN ? "톡! " + e.taps + "/" + GameState.GOBLIN_TAPS : "톡!", x, y - size / 2 - 10, 8.5f + 1.5f * (float) Math.abs(Math.sin(t * 6)), 0xFFFFFFFF, 255);
    }

    // ---------- 부품 ----------

    /** 발밑 그림자. k가 작을수록(공중에 뜰수록) 작고 옅어진다. */
    private void shadow(Canvas c, float x, float y, float w, float k) {
        k = Math.max(0.3f, Math.min(1, k));
        fill.setColor(Color.argb((int) (70 * k), 0, 0, 0));
        r.set(x - w * k, y - w * 0.22f * k, x + w * k, y + w * 0.22f * k);
        c.drawOval(r, fill);
    }

    // 지역 분위기: 0 없음, 1 잎, 2 반딧불·혼불, 3 모래바람, 4 눈, 5 불씨, 6 물방울, 7 먼지, 8 빛가루
    private static int weatherOf(String zone) {
        if (has(zone, "초원", "숲", "세계수")) return 1;
        if (has(zone, "늪", "묘지", "그림자", "마계", "혼돈", "성당")) return 2;
        if (has(zone, "사막", "피라미드")) return 3;
        if (has(zone, "서리", "고원")) return 4;
        if (has(zone, "화산", "지옥", "용")) return 5;
        if (has(zone, "해안")) return 6;
        if (has(zone, "소굴", "광산", "전초")) return 7;
        return 8;
    }

    private static boolean has(String s, String... keys) {
        for (String k : keys) if (s.contains(k)) return true;
        return false;
    }

    private static float rnd(int i, int salt) {
        int h = i * 374761393 + salt * 668265263;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xFFFF) / 65536f;
    }

    /** 지역마다 다른 입자가 떠다닌다. 바탕화면 위에 얹히는 것이라 옅고 적게 그린다. */
    private void weather(Canvas c, GameState s, double t) {
        int kind = weatherOf(GameState.ZONE[s.zone()]);
        final int n = 14;
        for (int i = 0; i < n; i++) {
            float sp = 0.07f + rnd(i, 1) * 0.08f;                 // 화면을 한 번 지나는 속도
            float k = (float) ((t * sp + rnd(i, 2)) % 1);          // 0~1 진행도
            float bx = rnd(i, 3) * W, sway = (float) Math.sin(t * (1 + rnd(i, 4)) + i) * 6;
            float fade = Math.min(1, Math.min(k, 1 - k) * 5);      // 나타났다 사라질 때 부드럽게
            float x, y, rad = 0.9f + rnd(i, 5) * 1.1f;
            int col;
            switch (kind) {
                case 1: x = bx + sway + k * 30; y = 20 + k * 92; col = i % 3 == 0 ? 0xFFFFB7D5 : 0xFF8FD46A; break;
                case 2: x = bx + sway; y = 112 - k * 80; col = i % 2 == 0 ? 0xFFB9FF8A : 0xFFC9A6FF; fade *= 0.6f + 0.4f * (float) Math.sin(t * 5 + i); break;
                case 3: x = (bx + (float) (t * 60 * (0.6 + rnd(i, 6)))) % W; y = 60 + rnd(i, 7) * 52 + sway * 0.3f; col = 0xFFE6C98A; fade = 0.7f; break;
                case 4: x = bx + sway; y = 18 + k * 94; col = 0xFFFFFFFF; break;
                case 5: x = bx + sway; y = 112 - k * 90; col = i % 2 == 0 ? 0xFFFF8A3C : 0xFFFFD34D; rad *= 0.8f; break;
                case 6: x = bx + sway * 0.5f; y = 112 - k * 70; col = 0xFFA6E4FF; break;
                case 7: x = bx + sway; y = 40 + rnd(i, 7) * 60 + k * 14; col = 0xFFCDBFA8; fade *= 0.7f; break;
                default: x = bx + sway * 0.4f; y = 30 + rnd(i, 7) * 70 - k * 10; col = 0xFFFFF3B0; fade *= 0.5f + 0.5f * (float) Math.sin(t * 6 + i * 2); break;
            }
            int al = (int) (150 * Math.max(0, fade));
            if (al <= 0) continue;
            fill.setColor((col & 0xFFFFFF) | (al << 24));
            if (kind == 1) {
                // 잎은 빙글빙글 돌며 떨어진다
                c.save();
                c.rotate((float) (t * 120 * (rnd(i, 8) - 0.5) + i * 40), x, y);
                r.set(x - rad * 1.8f, y - rad * 0.8f, x + rad * 1.8f, y + rad * 0.8f);
                c.drawOval(r, fill);
                c.restore();
            } else if (kind == 3) {
                r.set(x - rad * 4, y - 0.4f, x + rad * 4, y + 0.4f);
                c.drawRoundRect(r, 0.4f, 0.4f, fill);
            } else if (kind == 6) {
                stroke(fill.getColor(), 0.5f);
                c.drawCircle(x, y, rad * 1.3f, line);
            } else {
                c.drawCircle(x, y, rad, fill);
                if (kind == 2 || kind == 5 || kind == 8) {
                    fill.setColor((col & 0xFFFFFF) | ((al / 4) << 24));
                    c.drawCircle(x, y, rad * 2.6f, fill);
                }
            }
        }
    }

    /** 보스가 나타나는 순간 주변이 잠깐 어두워진다 (가장자리는 투명해서 네모난 틀이 보이지 않는다). */
    private void bossDim(Canvas c, GameState s, double t) {
        float k = 0;
        for (GameState.Mon m : s.mons) if (m.boss) k = Math.max(k, pulse(t - m.born, 1.4f));
        if (k <= 0.02f) return;
        int a = (int) (150 * k);
        fill.setShader(new RadialGradient(WX, 62, 110, new int[]{Color.argb(a, 20, 10, 40), Color.argb(a * 2 / 3, 20, 10, 40), 0},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, W, H, fill);
        fill.setShader(null);
    }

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

    // ---------- 더 리니지스럽게: 어두운 색감, 피 튐, 바닥 드랍, 채팅창, 귀환 마을 ----------

    private static final android.graphics.PorterDuffXfermode MULTIPLY = new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.MULTIPLY);

    /** 어두운 중세 색감: 바탕을 흙빛으로 가라앉히고(곱하기) 가장자리를 어둡게 (캐릭터는 그 위에 그려 또렷하게 남는다) */
    void darkTone(Canvas c, float w, float h) {
        fill.setShader(null);
        fill.setXfermode(MULTIPLY);
        fill.setColor(0xFFB7A68C);
        c.drawRect(0, 0, w, h, fill);
        fill.setXfermode(null);
        float rad = (float) Math.hypot(w, h) * 0.62f;
        fill.setShader(new RadialGradient(w / 2, h * 0.55f, rad, new int[]{0x00000000, 0x00000000, 0x8A0E0805},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, fill);
        fill.setShader(null);
    }

    /** 맞은 몬스터에서 핏방울이 튄다 (몬스터마다 다른 자리, 시간이 지나면 바닥에 떨어져 사라진다) */
    private void blood(Canvas c, GameState.Mon m, double t, float x, float top, float size) {
        float age = (float) (t - m.hitAt);
        if (age < 0 || age > 0.45f) return;
        int n = m.boss ? 7 : 4;
        float cy = top + size * 0.45f;
        for (int i = 0; i < n; i++) {
            int seed = (int) (m.hitAt * 37) & 1023;
            float a = rnd(i, seed) * 1.3f;                 // 위쪽으로 0~75도
            float sp = 70 + rnd(i, seed + 77) * 70;
            float px = x + m.side * (float) Math.cos(a) * sp * age;   // 전사 반대쪽으로 튄다
            float py = cy - (float) Math.sin(a) * sp * age + 180 * age * age;
            int al = (int) (220 * (1 - age / 0.45f));
            fill.setColor((al << 24) | 0x8E0E12);
            c.drawCircle(px + m.side * 6, py, 0.7f + rnd(i, 5) * 0.7f, fill);
        }
    }

    /** 바닥에 떨어진 장비: 통통 튀어 놓였다가 전사에게 빨려 들어온다 */
    private void loots(Canvas c, GameState s, double t) {
        for (GameState.Loot l : s.loots) {
            float age = (float) (t - l.born);
            if (age < 0) continue;
            float x, y, sz = 12;
            if (age < GameState.LOOT_LIE) {
                float k = Math.min(age, 0.4f);
                x = l.x + l.vx * k;
                float bounce = (float) Math.abs(Math.sin(age * 9)) * Math.max(0, 1 - age / 0.6f) * 14;
                y = GROUND - 4 + l.dy - bounce;
            } else {
                float k = ease((float) ((age - GameState.LOOT_LIE) / GameState.LOOT_FLY));
                float x0 = l.x + l.vx * 0.4f, y0 = GROUND - 4 + l.dy;
                x = x0 + (WX - x0) * k;
                y = y0 + (GROUND - 26 + s.heroDy - y0) * k - (float) Math.sin(k * Math.PI) * 14;
                sz *= 1 - 0.6f * k;
            }
            if (l.rar >= GameState.RARE) {
                int col = GameState.RARITY_COLOR[l.rar];
                fill.setShader(new RadialGradient(x, y, sz, new int[]{(150 << 24) | (col & 0xFFFFFF), col & 0xFFFFFF}, null, Shader.TileMode.CLAMP));
                c.drawCircle(x, y, sz, fill);
                fill.setShader(null);
            }
            fill.setColor(0x40000000);
            r.set(x - sz * 0.4f, GROUND - 1 + l.dy, x + sz * 0.4f, GROUND + 1.5f + l.dy);
            if (age < GameState.LOOT_LIE) c.drawOval(r, fill);
            r.set(x - sz / 2, y - sz / 2, x + sz / 2, y + sz / 2);
            bmp.setColorFilter(null);
            bmp.setAlpha(255);
            draw(c, l.art);
        }
    }

    /**
     * 채팅창: 반투명 검은 상자에 최근 시스템 메시지를 아래에서 위로. (left, bottom)은 상자 왼쪽 아래, 단위는 그리는 캔버스 그대로.
     * 오래된 줄(14초)은 흐려진다.
     */
    void chatBox(Canvas c, GameState s, float left, float bottom, float width, float size, int lines) {
        int n = Math.min(lines, s.chats.size());
        if (n == 0) return;
        double t = s.time;
        double newest = s.chats.get(s.chats.size() - 1).born;
        float fadeAll = (float) Math.max(0, Math.min(1, 1 - (t - newest - 20) / 4));
        if (fadeAll <= 0) return;
        float lh = size * 1.32f, pad = size * 0.45f;
        r.set(left, bottom - n * lh - pad * 2, left + width, bottom);
        fill.setColor(((int) (120 * fadeAll) << 24));
        c.drawRoundRect(r, size * 0.4f, size * 0.4f, fill);
        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize(size);
        for (int i = 0; i < n; i++) {
            GameState.Chat ch = s.chats.get(s.chats.size() - n + i);
            float age = (float) (t - ch.born);
            float al = Math.max(0.35f, Math.min(1, 1 - (age - 14) / 6)) * fadeAll;
            String str = ch.text;
            int fit = text.breakText(str, true, width - pad * 2, null);
            if (fit < str.length()) str = str.substring(0, Math.max(0, fit - 1)) + "…";
            float y = bottom - pad - (n - 1 - i) * lh - size * 0.22f;
            text.setStyle(Paint.Style.FILL);
            text.setColor(0xFF000000);
            text.setAlpha((int) (200 * al));
            c.drawText(str, left + pad + size * 0.08f, y + size * 0.08f, text);
            text.setColor(ch.color);
            text.setAlpha((int) (255 * al));
            c.drawText(str, left + pad, y, text);
        }
        text.setAlpha(255);
        text.setTextAlign(Paint.Align.CENTER);
    }

    /** 귀환: 잠깐 마을(지붕 집·우물·등불·잡화상)이 보이고 전사가 정비한다 */
    private void village(Canvas c, GameState s, double t, boolean field) {
        float age = (float) (t - s.recallAt);
        if (age < 0 || age > 2.6f) return;
        float a = Math.min(1, Math.min(age / 0.3f, (2.6f - age) / 0.4f));
        int al = (int) (255 * a);
        if (!field) {
            fill.setShader(new android.graphics.LinearGradient(0, 0, 0, GROUND, Color.argb(al, 58, 44, 70), Color.argb(al, 150, 96, 70), Shader.TileMode.CLAMP));
            c.drawRect(0, 0, W, GROUND + 4, fill);
            fill.setShader(null);
        }
        // 길
        fill.setColor(Color.argb(al, 96, 80, 62));
        c.drawRect(0, GROUND - 4, W, GROUND + 10, fill);
        for (int i = 0; i < 9; i++) { fill.setColor(Color.argb(al, 120, 102, 80)); c.drawRect(i * 23 + 4, GROUND + 1, i * 23 + 15, GROUND + 4, fill); }
        // 집 셋
        float[] hx = {18, 52, 150};
        float[] hw = {28, 24, 34};
        for (int i = 0; i < 3; i++) {
            float x0 = hx[i], w = hw[i], h = 22 + i * 3, base = GROUND - 4;
            fill.setColor(Color.argb(al, 120, 98, 74));
            c.drawRect(x0, base - h, x0 + w, base, fill);
            fill.setColor(Color.argb(al, 86, 66, 48));
            for (int k = 1; k < 4; k++) c.drawRect(x0, base - h * k / 4f, x0 + w, base - h * k / 4f + 0.8f, fill);
            path.reset();
            path.moveTo(x0 - 4, base - h);
            path.lineTo(x0 + w / 2, base - h - 14);
            path.lineTo(x0 + w + 4, base - h);
            path.close();
            fill.setColor(Color.argb(al, 120, 40, 36));
            c.drawPath(path, fill);
            fill.setColor(Color.argb(al, 255, 214, 120));
            c.drawRect(x0 + w * 0.2f, base - h * 0.7f, x0 + w * 0.2f + 5, base - h * 0.7f + 5, fill);
            fill.setColor(Color.argb(al, 60, 40, 28));
            c.drawRect(x0 + w * 0.6f, base - 11, x0 + w * 0.6f + 6, base, fill);
        }
        // 등불
        fill.setColor(Color.argb(al, 40, 34, 30));
        c.drawRect(126, GROUND - 34, 127.5f, GROUND - 4, fill);
        fill.setShader(new RadialGradient(127, GROUND - 35, 12, Color.argb((int) (al * 0.6f), 255, 200, 110), 0x00FFC86E, Shader.TileMode.CLAMP));
        c.drawCircle(127, GROUND - 35, 12, fill);
        fill.setShader(null);
        fill.setColor(Color.argb(al, 255, 224, 150));
        c.drawCircle(127, GROUND - 35, 2, fill);
        // 잡화상 상인 (두건 쓴 사람)과 간판
        float mx = 116;
        fill.setColor(Color.argb(al, 70, 60, 110));
        path.reset();
        path.moveTo(mx - 6, GROUND - 3); path.lineTo(mx, GROUND - 20); path.lineTo(mx + 6, GROUND - 3); path.close();
        c.drawPath(path, fill);
        fill.setColor(Color.argb(al, 236, 196, 160));
        c.drawCircle(mx, GROUND - 21, 3.2f, fill);
        fill.setColor(Color.argb(al, 70, 60, 110));
        c.drawArc(mx - 3.8f, GROUND - 25.5f, mx + 3.8f, GROUND - 18, 180, 180, true, fill);
        fill.setColor(Color.argb(al, 92, 64, 40));
        r.set(mx - 13, GROUND - 46, mx + 13, GROUND - 36);
        c.drawRect(r, fill);
        outlined(c, "잡화상", mx, GROUND - 38.5f, 6f, 0xFFFFE6A8, al);
        if (age > 0.4f && age < 2.2f) outlined(c, "물약을 채우는 중…", WX, GROUND - 70, 6f, 0xFF9FD0FF, al);
    }
}
