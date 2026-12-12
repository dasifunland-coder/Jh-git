package com.jh.idlewarrior;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/**
 * 바탕화면 전장: 화면 전체를 덮는 투명한 창. 터치는 모두 통과시킨다.
 * 새로 나오는 몬스터가 아이콘 자리(또는 화면 가장자리)에서 튀어나와 전투 창까지 달려오는 모습을 그린다.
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

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();

    public FieldView(Context c) { super(c); ring.setStyle(Paint.Style.STROKE); }

    /** 지금 화면 어딘가에서 달려오는 몬스터가 있는지. 없으면 다시 그릴 필요가 없다. */
    static boolean busy(GameState s) {
        if (s == null) return false;
        for (int i = 0; i < s.mons.size(); i++) {
            GameState.Mon m = s.mons.get(i);
            if (m.fromX >= 0 && s.time < m.born && m.lead > 0) return true;
        }
        return false;
    }

    static float ease(float x) { x = Math.max(0, Math.min(1, x)); return x * x * (3 - 2 * x); }

    @Override
    protected void onDraw(Canvas c) {
        GameState s = state;
        if (s == null || battle == null || getVisibility() != VISIBLE) return;
        double t = s.time;
        float w = scrW > 0 ? scrW : getWidth(), h = scrH > 0 ? scrH : getHeight(), u = unit;
        for (int i = 0; i < s.mons.size(); i++) {
            GameState.Mon m = s.mons.get(i);
            if (m.fromX < 0 || t >= m.born || m.lead <= 0) continue;
            float p = (float) Math.max(0, Math.min(1, 1 - (m.born - t) / m.lead));
            float ox = m.fromX * w - offX, oy = m.fromY * h - offY;
            // 전투 창의 그쪽 가장자리, 발 높이
            float tx = winX + (GameState.WX + m.side * 104) * u, ty = winY + (GameState.GROUND + 3 + m.lane * 4) * u;
            float e = Math.min(1, p / 0.3f);             // 튀어나오는 단계
            float q = ease((p - 0.3f) / 0.7f);            // 달려오는 단계
            float x = ox + (tx - ox) * q, y = oy + (ty - oy) * q;
            float size = (m.boss ? 78 : m.golden ? 48 : 40) * u;
            // 나올 때는 통 튀어 오르며 커지고, 달릴 때는 통통 뛴다
            float pop = e < 1 ? (float) Math.sin(e * Math.PI) : 0;
            float scale = e < 1 ? 0.25f + 0.75f * ease(e) + pop * 0.18f : 1;
            float hop = q > 0 && q < 1 ? (float) Math.abs(Math.sin(q * Math.PI * (m.boss ? 4 : 6))) * (m.boss ? 5 : 9) * u : 0;

            // 나온 자리에 퍼지는 고리와 튀는 조각 (배경화면 색)
            if (p < 0.55f) {
                float k = p / 0.55f;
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
                    double a = j * Math.PI / 3 + m.fromX * 9;
                    float d = (8 + 26 * k) * u;
                    c.drawRect(ox + (float) Math.cos(a) * d - 1.6f * u, oy + (float) Math.sin(a) * d - 1.6f * u - k * 6 * u,
                            ox + (float) Math.cos(a) * d + 1.6f * u, oy + (float) Math.sin(a) * d + 1.6f * u - k * 6 * u, fill);
                }
            }
            // 발밑 그림자: 어두운 배경화면에서는 밝게, 밝은 배경화면에서는 어둡게
            fill.setColor(darkWall ? 0xFFFFFFFF : 0xFF000000);
            fill.setAlpha(darkWall ? 46 : 60);
            r.set(x - size * 0.34f * scale, y - 3 * u, x + size * 0.34f * scale, y + 4 * u);
            c.drawOval(r, fill);

            float sz = size * scale;
            r.set(x - sz / 2, y - sz - hop, x + sz / 2, y - hop);
            // 그림은 왼쪽을 본다: 오른쪽으로 달릴 때는 뒤집는다
            battle.runner(c, s, m, r, tx > ox, tint, 1 - ease(e * 1.4f));
        }
        // 스스로 다시 그리지 않는다: 달려오는 몬스터가 있을 때만 서비스의 매 프레임 처리가 다시 그리게 한다 (배터리)
    }
}
