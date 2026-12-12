package com.jh.idlewarrior;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/**
 * 바탕화면 전장: 화면 전체를 덮는 투명한 창. 터치는 모두 통과시킨다.
 * 새로 나오는 몬스터가 아이콘 자리(또는 화면 가장자리)에서 튀어나와 전투 창까지 달려오는 모습을 그린다.
 * 몬스터가 나올 때는 그 자리의 아이콘이 들썩이고(아이콘 그림이 있으면 그 그림을, 없으면 흔들림 표시·금 간 자국으로),
 * 가끔은 전사가 전투 창 밖으로 뛰쳐나가 그 자리에서 몬스터와 맞붙고 돌아온다(출격).
 * 전투 창에 닿으면 그때부터는 전투 화면(BattleView)이 이어서 그린다.
 */
public class FieldView extends View {
    public GameState state;
    public BattleView battle;
    /** 전투 창의 위치(이 뷰 기준 픽셀)와 전투 화면 1단위의 픽셀 수 */
    public float winX, winY, unit = 1;
    /** 실제 화면 크기와 이 창의 화면상 위치. 튀어나올 자리(화면 비율)를 이 창 좌표로 바꿀 때 쓴다. 0이면 이 창 크기를 화면으로 본다. */
    public float scrW, scrH, offX, offY;
    /** 배경화면의 대표 색. 몬스터가 이 색 그림자로 빠져나온 뒤 제 색을 찾는다. */
    public int tint = 0xFF5A6C8C;
    public boolean darkWall;
    /** 전투 장면 자체를 이 창(바탕화면)에 그릴지. 켜져 있으면 winX·winY는 장면이 놓인 자리이고 전투 창은 작은 상태 막대가 된다. */
    public boolean scene;

    /** 아이콘이 들썩이는 시간(초) */
    static final float SHAKE_SEC = 0.95f;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint icon = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF r = new RectF();
    private final Path path = new Path();

    public FieldView(Context c) {
        super(c);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeCap(Paint.Cap.ROUND);
        ring.setStrokeJoin(Paint.Join.ROUND);
    }

    /** 지금 화면 어딘가에서 달려오거나 들썩이는 것이 있는지. 없으면 다시 그릴 필요가 없다. */
    static boolean busy(GameState s) {
        if (s == null) return false;
        if (s.duel != null) return true;
        for (int i = 0; i < s.mons.size(); i++) {
            GameState.Mon m = s.mons.get(i);
            if (m.fromX >= 0 && m.lead > 0 && s.time < Math.max(m.born, m.born - m.lead + (m.fromIcon ? SHAKE_SEC : 0))) return true;
        }
        return false;
    }

    static float ease(float x) { x = Math.max(0, Math.min(1, x)); return x * x * (3 - 2 * x); }
    static float clamp01(float x) { return Math.max(0, Math.min(1, x)); }

    @Override
    protected void onDraw(Canvas c) {
        GameState s = state;
        if (s == null || battle == null || getVisibility() != VISIBLE) return;
        double t = s.time;
        float w = scrW > 0 ? scrW : getWidth(), h = scrH > 0 ? scrH : getHeight(), u = unit;
        // 먼저 아이콘이 들썩이는 모습(몬스터보다 아래에 깔린다)
        for (int i = 0; i < s.mons.size(); i++) {
            GameState.Mon m = s.mons.get(i);
            if (m.fromX < 0 || m.lead <= 0 || !m.fromIcon) continue;
            float ts = (float) (t - (m.born - m.lead));
            if (ts >= 0 && ts < SHAKE_SEC) iconShake(c, m, m.fromX * w - offX, m.fromY * h - offY, ts, u, m.boss);
        }
        if (scene) dungeons(c, s, w, h, u);
        GameState.Mon d = s.duel;
        // 바탕화면 전장: 전사·동료·몬스터가 싸우는 장면을 지금 자리에 그린다 (아이콘 들썩임보다 위, 달려오는 몬스터보다 아래)
        if (scene) battle.scene(c, s, winX, winY, u);
        if (d != null && !s.mons.contains(d) && d.fromX >= 0) {   // 쓰러뜨려 목록에서 빠진 상대도 들썩임은 마저 그린다
            float ts = (float) (t - s.duelAt);
            if (ts < SHAKE_SEC) iconShake(c, d, d.fromX * w - offX, d.fromY * h - offY, ts, u, false);
        }

        for (int i = 0; i < s.mons.size(); i++) {
            GameState.Mon m = s.mons.get(i);
            if (m == d || m.fromX < 0 || t >= m.born || m.lead <= 0 || t < m.born - m.lead) continue;   // 아직 안 나왔거나 이미 도착
            float p = (float) Math.max(0, Math.min(1, 1 - (m.born - t) / m.lead));
            float ox = m.fromX * w - offX, oy = m.fromY * h - offY;
            // 전투 창의 그쪽 가장자리, 발 높이
            float tx = winX + (GameState.WX + m.side * 104) * u, ty = winY + (GameState.GROUND + 3 + m.lane * 4) * u;
            float e = Math.min(1, p / 0.3f);             // 튀어나오는 단계
            float q = ease((p - 0.3f) / 0.7f);            // 달려오는 단계
            float x = ox + (tx - ox) * q, y = oy + (ty - oy) * q;
            float size = (m.boss ? 78 : m.golden ? 48 : 40) * u;
            float hop = q > 0 && q < 1 ? (float) Math.abs(Math.sin(q * Math.PI * (m.boss ? 4 : 6))) * (m.boss ? 5 : 9) * u : 0;
            burst(c, ox, oy, p < 0.55f ? p / 0.55f : 1, u, m.fromX);
            runner(c, s, m, x, y, size, e, hop, 0, tx > ox, 1 - ease(e * 1.4f));
        }
        if (d != null) duel(c, s, d, w, h, u);
        // 화면을 켰을 때: 자는 동안 있었던 일을 화면 위쪽에 크게 보여 준다
        if (scene && s.recapOn()) {
            float ru = Math.min(u * 1.25f, w * 0.94f / 200);
            battle.recap(c, s, (w - 200 * ru) / 2 - offX, h * 0.1f - offY, ru);
        }
        // 스스로 다시 그리지 않는다: 움직이는 것이 있을 때만 서비스의 매 프레임 처리가 다시 그리게 한다 (배터리)
    }

    /**
     * 아이콘 던전과 영토: 레벨이 오른 던전에는 레벨 배지를, 깃발을 꽂은 아이콘에는 테마 색 깃발을 그린다.
     * 습격당한 영토는 아이콘에 금이 가고 깃발이 기울며, 되찾기까지 남은 처치 수가 뜬다.
     */
    private void dungeons(Canvas c, GameState s, float w, float h, float u) {
        float[] p = s.fieldPts;
        String[] ids = s.fieldIds;
        if (p == null || ids == null) return;
        double t = s.time;
        int n = Math.min(ids.length, p.length / 2);
        for (int i = 0; i < n; i++) {
            GameState.Dun d = s.dunIf(ids[i]);
            if (d == null) continue;
            int lv = GameState.dunLv(d);
            if (d.st == 0 && lv < 2) continue;
            float ox = p[i * 2] * w - offX, oy = p[i * 2 + 1] * h - offY;
            float side = IconScout.icons != null ? IconScout.iconSide : 52 * u;
            int col = GameState.THEME_COLOR[d.theme];
            if (d.st == 2) cracks(c, ox, oy, side, u, d.id.hashCode());
            if (d.st != 0) {
                // 깃대는 아이콘 오른쪽 위에 꽂힌다. 막 꽂았으면 쑥 솟아오른다
                float grow = clamp01((float) (t - d.flagAt) / 0.5f);
                if (d.flagAt < 0) grow = 1;
                float bx = ox + side * 0.38f, by = oy - side * 0.18f, len = 24 * u * ease(grow);
                c.save();
                if (d.st == 2) c.rotate(32, bx, by);
                ring.setStrokeWidth(2 * u);
                ring.setColor(0xFF5D4037);
                ring.setAlpha(255);
                c.drawLine(bx, by, bx, by - len, ring);
                if (len > 8 * u) {
                    float wave = (float) Math.sin(t * 4 + i) * 2 * u;
                    path.rewind();
                    path.moveTo(bx, by - len);
                    path.quadTo(bx + 7 * u, by - len - 2 * u + wave, bx + 15 * u, by - len + 3 * u + wave);
                    path.quadTo(bx + 8 * u, by - len + 6 * u - wave * 0.5f, bx, by - len + 10 * u);
                    path.close();
                    fill.setColor(d.st == 2 ? 0xFF8A8399 : col);
                    fill.setAlpha(255);
                    c.drawPath(path, fill);
                    ring.setStrokeWidth(1 * u);
                    ring.setColor(0xFF2B2540);
                    c.drawPath(path, ring);
                }
                c.restore();
                if (d.st == 2) {
                    c.save();
                    c.translate(ox, oy - side * 0.62f);
                    c.scale(u, u);
                    battle.label(c, "되찾기 " + d.retake + "/" + GameState.RETAKE_KILLS, 0, 0, 7.5f, 0xFFFF8A65, 255);
                    c.restore();
                }
            }
            if (lv >= 2) {
                // 던전 레벨 배지: 아이콘 왼쪽 위
                float bx = ox - side * 0.42f, by = oy - side * 0.42f;
                fill.setColor(0xFF2B2540);
                fill.setAlpha(220);
                r.set(bx - 11 * u, by - 6 * u, bx + 11 * u, by + 5 * u);
                c.drawRoundRect(r, 5 * u, 5 * u, fill);
                ring.setStrokeWidth(1.2f * u);
                ring.setColor(col);
                ring.setAlpha(255);
                c.drawRoundRect(r, 5 * u, 5 * u, ring);
                c.save();
                c.translate(bx, by + 3 * u);
                c.scale(u, u);
                battle.label(c, "Lv" + lv, 0, 0, 7, col, 255);
                c.restore();
            }
        }
    }

    /** 습격당한 아이콘 위의 금 */
    private void cracks(Canvas c, float ox, float oy, float side, float u, int seed) {
        ring.setStrokeWidth(1.5f * u);
        ring.setColor(darkWall ? 0xFFFFFFFF : 0xFF1A1E2A);
        ring.setAlpha(210);
        for (int j = 0; j < 3; j++) {
            float sd = seed * 0.001f + j * 2.1f;
            float x = ox + (float) Math.sin(sd) * side * 0.15f, y = oy - side * 0.3f;
            path.rewind();
            path.moveTo(x, y);
            for (int k = 1; k <= 4; k++) {
                x += (float) Math.sin(sd * 3 + k * 1.7f) * side * 0.09f;
                y += side * 0.14f;
                path.lineTo(x, y);
            }
            c.drawPath(path, ring);
        }
    }

    /** 몬스터 한 마리를 (x, y) 발 위치에 그린다. e는 튀어나오는 진행도, hop은 뛰는 높이, lean은 기울기. */
    private void runner(Canvas c, GameState s, GameState.Mon m, float x, float y, float size, float e, float hop, float lean, boolean faceRight, float tintK) {
        float u = unit;
        // 나올 때는 통 튀어 오르며 커진다
        float pop = e < 1 ? (float) Math.sin(e * Math.PI) : 0;
        float scale = e < 1 ? 0.25f + 0.75f * ease(e) + pop * 0.18f : 1;
        // 발밑 그림자: 어두운 배경화면에서는 밝게, 밝은 배경화면에서는 어둡게
        fill.setColor(darkWall ? 0xFFFFFFFF : 0xFF000000);
        fill.setAlpha(darkWall ? 46 : 60);
        r.set(x - size * 0.34f * scale, y - 3 * u, x + size * 0.34f * scale, y + 4 * u);
        c.drawOval(r, fill);
        float sz = size * scale;
        r.set(x - sz / 2, y - sz - hop, x + sz / 2, y - hop);
        c.save();
        if (lean != 0) c.rotate(lean, x, y - hop);
        // 그림은 왼쪽을 본다: 오른쪽으로 달릴 때는 뒤집는다
        battle.runner(c, s, m, r, faceRight, tint, tintK);
        c.restore();
    }

    /** 나온 자리에 퍼지는 고리와 튀는 조각 (배경화면 색). k: 0~1 */
    private void burst(Canvas c, float ox, float oy, float k, float u, float seed) {
        if (k >= 1) return;
        ring.setColor(tint);
        ring.setAlpha((int) (230 * (1 - k)));
        ring.setStrokeWidth((3.5f - 2.5f * k) * u);
        c.drawCircle(ox, oy, (6 + 26 * k) * u, ring);
        ring.setColor(darkWall ? 0xFFFFFFFF : 0xFF202838);
        ring.setAlpha((int) (150 * (1 - k)));
        ring.setStrokeWidth(1.2f * u);
        c.drawCircle(ox, oy, (4 + 20 * k) * u, ring);
        fill.setColor(tint);
        fill.setAlpha((int) (255 * (1 - k)));
        for (int j = 0; j < 6; j++) {
            double a = j * Math.PI / 3 + seed * 9;
            float d = (8 + 26 * k) * u;
            c.drawRect(ox + (float) Math.cos(a) * d - 1.6f * u, oy + (float) Math.sin(a) * d - 1.6f * u - k * 6 * u,
                    ox + (float) Math.cos(a) * d + 1.6f * u, oy + (float) Math.sin(a) * d + 1.6f * u - k * 6 * u, fill);
        }
    }

    /**
     * 몬스터가 나오는 아이콘이 들썩인다. ts는 나오기 시작한 뒤 흐른 초.
     * 0~0.15초 부르르 떨다가, 몬스터가 튀어나오는 순간 위로 들렸다가 납작해지고, 좌우로 까딱이며 가라앉는다.
     * 아이콘 연동(안드로이드 11 이상)으로 오려 둔 아이콘 그림이 있으면 그 그림을 제자리에 겹쳐 움직이고,
     * 없으면(기본판) 아이콘 양옆의 흔들림 표시와 아래쪽 금 간 자국으로 들썩임을 나타낸다.
     */
    private void iconShake(Canvas c, GameState.Mon m, float ox, float oy, float ts, float u, boolean big) {
        float amp = big ? 1.5f : 1;
        float dx = 0, lift = 0, sx = 1, sy = 1, rot = 0;
        if (ts < 0.15f) {
            dx = (float) Math.sin(ts * 95) * 2.2f * u * amp;
            rot = (float) Math.sin(ts * 70) * 3 * amp;
        } else if (ts < 0.38f) {
            float k = (ts - 0.15f) / 0.23f;
            lift = (float) Math.sin(k * Math.PI) * 9 * u * amp;
            sx = 1 - 0.1f * (float) Math.sin(k * Math.PI);
            sy = 1 + 0.16f * (float) Math.sin(k * Math.PI);
            if (k > 0.75f) { float l = (k - 0.75f) / 0.25f; sy -= 0.2f * (float) Math.sin(l * Math.PI); sx += 0.12f * (float) Math.sin(l * Math.PI); }
        } else {
            float k = (ts - 0.38f) / (SHAKE_SEC - 0.38f);
            float damp = (1 - k) * (1 - k);
            rot = (float) Math.sin((ts - 0.38f) * 26) * 11 * damp * amp;
            dx = (float) Math.sin((ts - 0.38f) * 26) * 1.5f * u * damp;
        }
        Bitmap b = IconScout.iconAt(m.fromX, m.fromY);
        float side = b != null ? IconScout.iconSide : 52 * u;
        float base = oy + side * 0.36f;   // 아이콘 밑동: 여기를 축으로 기울고 납작해진다

        // 아래쪽 금 간 자국: 튀어나오는 순간 쩍 갈라지고 서서히 사라진다
        if (ts >= 0.14f) {
            float k = clamp01((ts - 0.14f) / 0.12f), fade = 1 - clamp01((ts - 0.45f) / (SHAKE_SEC - 0.45f));
            if (fade > 0) {
                ring.setStrokeWidth(1.6f * u);
                ring.setColor(darkWall ? 0xFFFFFFFF : 0xFF1A1E2A);
                ring.setAlpha((int) (200 * fade));
                float sd = m.fromX * 13 + m.fromY * 7;
                for (int j = 0; j < 4; j++) {
                    double a = Math.PI * (0.12 + j * 0.25) + Math.sin(sd + j) * 0.18;
                    float len = (10 + 7 * (float) Math.abs(Math.sin(sd * 3 + j))) * u * k * amp;
                    float cx = ox + (float) Math.cos(a) * 3 * u, cy = base + 2 * u;
                    path.rewind();
                    path.moveTo(cx, cy);
                    float mx = cx + (float) Math.cos(a) * len * 0.5f + (float) Math.sin(a) * 3 * u * (j % 2 == 0 ? 1 : -1);
                    float my = cy + (float) Math.sin(a) * len * 0.5f * 0.45f;
                    path.lineTo(mx, my);
                    path.lineTo(cx + (float) Math.cos(a) * len, cy + (float) Math.sin(a) * len * 0.45f);
                    c.drawPath(path, ring);
                }
            }
        }

        if (b != null) {
            // 오려 둔 아이콘 그림을 제자리에 겹쳐 들썩인다. 조금 크게 그려 원래 아이콘을 덮는다
            c.save();
            c.translate(dx, -lift);
            c.rotate(rot, ox, base);
            c.scale(sx * 1.06f, sy * 1.06f, ox, base);
            r.set(ox - side / 2, oy - side / 2, ox + side / 2, oy + side / 2);
            c.drawBitmap(b, null, r, icon);
            c.restore();
        } else {
            // 아이콘 그림이 없으면: 양옆에 흔들림 표시 (( ))
            float k = ts < 0.15f ? 1 : 1 - clamp01((ts - 0.3f) / (SHAKE_SEC - 0.3f));
            if (k > 0) {
                ring.setStrokeWidth(2.2f * u);
                for (int j = 0; j < 2; j++) {
                    float g = (side * 0.5f + (4 + j * 5) * u) * (1 + lift / (40 * u));
                    float hh = (9 - j * 2) * u * amp;
                    ring.setColor(darkWall ? 0xFFFFFFFF : 0xFF202838);
                    ring.setAlpha((int) (220 * k * (j == 0 ? 1 : 0.6f)));
                    for (int sgn = -1; sgn <= 1; sgn += 2) {
                        float x = ox + dx + sgn * g;
                        r.set(x - 5 * u, oy - lift - hh, x + 5 * u, oy - lift + hh);
                        c.drawArc(r, sgn < 0 ? 120 : -60, 120, false, ring);
                    }
                }
            }
        }
        // 들렸다 내려앉을 때 밑동에서 흙먼지가 양옆으로 퍼진다
        if (ts > 0.3f && ts < 0.8f) {
            float k = (ts - 0.3f) / 0.5f;
            fill.setColor(tint);
            for (int j = 0; j < 3; j++) for (int sgn = -1; sgn <= 1; sgn += 2) {
                float px = ox + sgn * (side * 0.32f + (6 + j * 7) * k * u);
                float py = base - (2 + j * 2) * k * u;
                fill.setAlpha((int) (190 * (1 - k)));
                c.drawCircle(px, py, (2.5f + j + 3 * k) * u, fill);
            }
        }
    }

    /** 출격: 전사가 창에서 뛰쳐나가 아이콘 앞에서 몬스터와 맞붙고, 쓰러뜨리거나 함께 돌아온다. */
    private void duel(Canvas c, GameState s, GameState.Mon m, float w, float h, float u) {
        double t = s.time;
        float k = (float) (t - s.duelAt);
        float ox = m.fromX * w - offX, oy = m.fromY * h - offY;
        float hx = winX + GameState.WX * u, hy = winY + GameState.GROUND * u;   // 창 안 전사의 발 위치
        float size = (m.golden ? 48 : 40) * u;
        // 몬스터는 아이콘에서 튀어나와 바로 아래로 내려선다(들썩이는 아이콘이 가려지지 않게). 전사는 창 쪽에서 다가와 옆에 선다
        float ih = (IconScout.iconAt(m.fromX, m.fromY) != null ? IconScout.iconSide : 52 * u) * 0.5f;
        float my = Math.min(getHeight() - 6 * u, oy + ih + 30 * u);
        int side = hx >= ox ? 1 : -1;
        float mx2 = ox + side * 36 * u;
        if (mx2 < 24 * u || mx2 > getWidth() - 24 * u) { side = -side; mx2 = ox + side * 36 * u; }
        float tx = winX + (GameState.WX + m.side * 104) * u, ty = winY + (GameState.GROUND + 3 + m.lane * 4) * u;
        boolean dead = m.hp <= 0;
        float fightEnd = (float) GameState.DUEL_HIT[GameState.DUEL_HIT.length - 1] + 0.12f;
        float home = (float) (s.duelHome - s.duelAt);
        float backAt = dead ? (float) (s.duelDied - s.duelAt) + 0.35f : fightEnd;

        // ---- 몬스터 ----
        float e = clamp01(k / 0.35f);
        if (k < 0.55f) burst(c, ox, oy, k / 0.55f, u, m.fromX);
        if (!dead) {
            float hitK = pulse(t - m.hitAt, 0.22f);
            if (k < fightEnd) {
                // 튀어나와 아이콘 밑으로 내려선 뒤, 맞을 때마다 뒤로 밀린다
                float land = ease(clamp01((k - 0.2f) / 0.3f));
                float x = ox - side * hitK * 7 * u, y = oy + (my - oy) * land;
                float hop = k > 0.5f ? (float) Math.abs(Math.sin(k * 7)) * 2 * u : 0;
                runner(c, s, m, x, y, size, e, hop, -side * hitK * 12, side > 0, 1 - ease(e * 1.4f));
                if (hitK > 0) flash(c, x, y - size / 2, size * 0.42f, hitK);
            } else {
                // 버티면 전사보다 한발 앞서 전투 창으로 도망친다
                float q = ease(clamp01((k - fightEnd) / Math.max(0.1f, (float) GameState.DUEL_LEAD - fightEnd)));
                float x = ox + (tx - ox) * q, y = my + (ty - my) * q;
                float hop = q < 1 ? (float) Math.abs(Math.sin(q * Math.PI * 6)) * 8 * u : 0;
                runner(c, s, m, x, y, size, 1, hop, 0, tx > ox, 0);
            }
        } else {
            // 쓰러지면 맞은 반대쪽으로 빙글 날아가며 사라진다
            float dk = (float) (t - s.duelDied) / 0.6f;
            if (dk < 1) {
                float x = ox - side * dk * 40 * u, y = my - (float) Math.sin(dk * Math.PI) * 26 * u;
                c.save();
                c.rotate(-side * dk * 300, x, y - size / 2);
                runner(c, s, m, x, y, size * (1 - dk * 0.3f), 1, 0, 0, side > 0, dk);
                c.restore();
            }
            battle.fxAt(c, s, "fx_poof", ox, my - size / 2, 46 * u, (float) (t - s.duelDied) / 0.4f, false);
            if (m.golden) battle.fxAt(c, s, "fx_coins", ox, my - size * 0.8f, 44 * u, (float) (t - s.duelDied) / 0.7f, false);
        }

        // ---- 전사 ----
        if (!s.heroAway()) return;
        float x, y, lean = 0;
        int face;
        boolean run;
        if (k < GameState.DUEL_MEET) {
            // 창에서 훌쩍 뛰어올라 아이콘 앞까지 내달린다
            float f = clamp01((k - 0.12f) / ((float) GameState.DUEL_MEET - 0.12f));
            float q = ease(f);
            x = hx + (mx2 - hx) * q;
            y = hy + (my - hy) * q - (float) Math.sin(f * Math.PI) * Math.min(60 * u, Math.abs(my - hy) * 0.25f + 24 * u);
            face = mx2 >= hx ? 1 : -1;
            run = true;
            lean = 8;
            trail(c, x, y, face, u, k);
        } else if (k < backAt) {
            x = mx2; y = my; face = -side; run = false;
        } else {
            // 창으로 돌아간다
            float f = clamp01((k - backAt) / Math.max(0.15f, home - backAt));
            float q = ease(f);
            x = mx2 + (hx - mx2) * q;
            y = my + (hy - my) * q - (float) Math.sin(f * Math.PI) * 18 * u;
            face = hx >= mx2 ? 1 : -1;
            run = true;
            lean = 6;
            trail(c, x, y, face, u, k);
        }
        battle.heroAt(c, s, x, y, u, face, run ? -9 : s.duelAtk, s.duelSwing, run, lean);

        // ---- 타격 효과와 피해 숫자 ----
        float ak = (float) (t - s.duelAtk);
        if (s.duelHits > 0 && ak >= 0 && ak < 0.7f) {
            boolean slam = s.duelHits == GameState.DUEL_HIT.length;
            float cx = ox, cy = my - size * 0.5f;
            if (slam) battle.fxAt(c, s, "fx_slam", (mx2 + ox) / 2, my - 10 * u, 72 * u, ak / 0.4f, side > 0);
            else battle.fxAt(c, s, s.duelHits == 1 ? "fx_slash" : "fx_slash2", cx + side * 8 * u, cy, 48 * u, ak / 0.24f, side > 0);
            battle.fxAt(c, s, s.duelCrit ? "fx_crit" : "fx_hit", cx, cy, (s.duelCrit ? 42 : 28) * u, ak / 0.3f, false);
            if (s.duelDmg != null) {
                float rise = ease(ak / 0.7f) * 16;
                int al = (int) (255 * Math.min(1, (0.7f - ak) / 0.25f));
                c.save();
                c.translate(cx, cy - size * 0.45f);
                c.scale(u, u);
                battle.label(c, s.duelDmg, 0, -rise, s.duelCrit || slam ? 12 : 9.5f, s.duelCrit ? 0xFFFFC21F : 0xFFFFFFFF, al);
                c.restore();
            }
        }
    }

    /** 달릴 때 뒤로 남는 먼지와 속도선 */
    private void trail(Canvas c, float x, float y, int face, float u, float k) {
        fill.setColor(darkWall ? 0xFFE8E4F0 : 0xFF6A6070);
        for (int i = 0; i < 4; i++) {
            float f = (k * 3.2f + i / 4f) % 1;
            fill.setAlpha((int) (150 * (1 - f)));
            c.drawCircle(x - face * (10 + f * 26) * u, y - (2 + f * 8) * u, (2 + f * 4) * u, fill);
        }
        ring.setStrokeWidth(1.4f * u);
        ring.setColor(darkWall ? 0xFFFFFFFF : 0xFF2B2540);
        for (int i = 0; i < 3; i++) {
            ring.setAlpha(110 - i * 25);
            float ly = y - (14 + i * 12) * u;
            c.drawLine(x - face * (18 + i * 4) * u, ly, x - face * (40 + i * 8) * u, ly, ring);
        }
    }

    /** 맞는 순간 하얗게 번쩍 */
    private void flash(Canvas c, float x, float y, float rad, float k) {
        fill.setColor(0xFFFFFFFF);
        fill.setAlpha((int) (150 * k));
        c.drawCircle(x, y, rad * (1.2f - 0.4f * k), fill);
    }

    static float pulse(double since, float dur) {
        if (since < 0 || since > dur) return 0;
        return (float) Math.sin(since / dur * Math.PI);
    }
}
