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
 * 새로 나오는 몬스터가 아이콘 자리(어림)나 화면 가장자리에서 튀어나와 전투 창까지 달려오는 모습을 그린다.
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
        for (int i = 0; i < s.mons.size(); i++) {
            GameState.Mon m = s.mons.get(i);
            if (m.fromX >= 0 && m.lead > 0 && s.time < m.born) return true;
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
        // 바탕화면 전장: 전사·몬스터가 싸우는 장면을 지금 자리에 그린다 (달려오는 몬스터보다 아래)
        if (scene) battle.scene(c, s, winX, winY, u);

        for (int i = 0; i < s.mons.size(); i++) {
            GameState.Mon m = s.mons.get(i);
            if (m.fromX < 0 || t >= m.born || m.lead <= 0 || t < m.born - m.lead) continue;   // 아직 안 나왔거나 이미 도착
            float p = (float) Math.max(0, Math.min(1, 1 - (m.born - t) / m.lead));
            float ox = m.fromX * w - offX, oy = m.fromY * h - offY;
            // 전투 창의 그쪽 가장자리, 발 높이
            float tx = winX + (GameState.WX + m.side * 104) * u, ty = winY + (GameState.GROUND + 3 + s.monDy(m)) * u;
            float e = Math.min(1, p / 0.3f);             // 튀어나오는 단계
            float q = ease((p - 0.3f) / 0.7f);            // 달려오는 단계
            float x = ox + (tx - ox) * q, y = oy + (ty - oy) * q;
            float size = (m.boss ? 78 : m.golden ? 48 : 40) * u;
            float hop = q > 0 && q < 1 ? (float) Math.abs(Math.sin(q * Math.PI * (m.boss ? 4 : 6))) * (m.boss ? 5 : 9) * u : 0;
            burst(c, ox, oy, p < 0.55f ? p / 0.55f : 1, u, m.fromX);
            runner(c, s, m, x, y, size, e, hop, 0, tx > ox, 1 - ease(e * 1.4f));
        }
        // 스스로 다시 그리지 않는다: 움직이는 것이 있을 때만 서비스의 매 프레임 처리가 다시 그리게 한다 (배터리)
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
