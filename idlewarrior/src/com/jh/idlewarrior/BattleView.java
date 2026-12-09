package com.jh.idlewarrior;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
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
            bar(c, MX, s.boss ? 22 : 46, 44, (float) (s.monHp / s.monMax), 0xFFFF5470);
        }
        bar(c, WX, 34, 44, (float) (s.hp / s.maxHp()), 0xFF4CD080);

        // 스테이지 표시
        String label = s.boss ? "STAGE " + s.stage + "  BOSS" : "STAGE " + s.stage + "  " + s.kills + "/" + GameState.KILLS_PER_STAGE;
        text.setTextSize(9.5f);
        float tw = text.measureText(label) / 2 + 6;
        fill.setColor(s.boss ? 0xE6B3243C : 0xCC2B2540);
        r.set(100 - tw, 4, 100 + tw, 18);
        c.drawRoundRect(r, 7, 7, fill);
        text.setColor(Color.WHITE);
        c.drawText(label, 100, 14.4f, text);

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
        float bob = s.dead ? 0 : (float) Math.sin(t * 3) * 1.2f;
        c.save();
        if (s.dead) c.rotate(-80, WX, GROUND - 13);
        c.translate(0, bob);

        // 망토
        path.reset();
        path.moveTo(WX - 8, 62);
        path.quadTo(WX - 26, 76, WX - 20 + (float) Math.sin(t * 4) * 2, 98);
        path.lineTo(WX - 4, 94);
        path.close();
        fill.setColor(0xFFD9485F);
        c.drawPath(path, fill);
        stroke(0xFF8E2A3C, 1.6f);
        c.drawPath(path, line);

        // 다리
        for (int d = -1; d <= 1; d += 2) {
            r.set(WX + d * 6 - 5, 95, WX + d * 6 + 5, GROUND + 1);
            blob(c, r, 0xFF6B4A3A);
        }
        // 몸통 갑옷
        r.set(WX - 13, 64, WX + 13, 99);
        blob(c, r, 0xFFA9BCD6);
        fill.setColor(0xFFFFD34D);
        r.set(WX - 12, 84, WX + 12, 88);
        c.drawRect(r, fill);

        // 방패
        r.set(WX - 25, 70, WX - 5, 92);
        blob(c, r, 0xFF4F7FE0);
        fill.setColor(0xFFFFD34D);
        c.drawCircle(WX - 15, 81, 3.4f, fill);

        // 머리
        r.set(WX - 15, 36, WX + 15, 66);
        blob(c, r, 0xFFFFDDC2);
        // 투구
        path.reset();
        r.set(WX - 16.5f, 33, WX + 16.5f, 66);
        path.arcTo(r, 180, 180);
        path.lineTo(WX + 16.5f, 52);
        path.lineTo(WX - 16.5f, 52);
        path.close();
        fill.setColor(0xFFB8C7DD);
        c.drawPath(path, fill);
        stroke(0xFF6F7F99, 1.7f);
        c.drawPath(path, line);
        fill.setColor(0xFFFFD34D);
        r.set(WX - 17, 49.5f, WX + 17, 53.5f);
        c.drawRoundRect(r, 2, 2, fill);
        // 깃털 장식
        path.reset();
        path.moveTo(WX, 34);
        path.quadTo(WX - 3, 22, WX - 13, 24);
        path.quadTo(WX - 8, 30, WX - 5, 35);
        path.close();
        fill.setColor(0xFFD9485F);
        c.drawPath(path, fill);

        // 얼굴 (오른쪽을 본다)
        boolean sad = s.hunger <= 0 || s.mood <= 0;
        stroke(INK, 1.8f);
        for (int d = -1; d <= 1; d += 2) {
            float x = WX + 3 + d * 6, y = 58;
            if (s.dead) {
                c.drawLine(x - 2, y - 2, x + 2, y + 2, line);
                c.drawLine(x - 2, y + 2, x + 2, y - 2, line);
            } else {
                fill.setColor(INK);
                r.set(x - 2.2f, y - 2.8f, x + 2.2f, y + 2.8f);
                c.drawOval(r, fill);
                fill.setColor(Color.WHITE);
                c.drawCircle(x - 0.6f, y - 1, 0.9f, fill);
                if (sad) c.drawLine(x - d * 3.4f, y - 5.6f, x + d * 2.4f, y - 4.2f, line);
            }
        }
        fill.setColor(0x80FF7FA8);
        c.drawCircle(WX - 7, 61.5f, 2.4f, fill);
        c.drawCircle(WX + 12, 61.5f, 2.4f, fill);

        // 검 (휘두르는 각도)
        float swing = s.dead ? 60 : -35 + pulse(t - s.atkAnim, 0.28f) * 115;
        c.save();
        c.rotate(swing, WX + 13, 82);
        fill.setColor(0xFFEAF0F7);
        path.reset();
        path.moveTo(WX + 11, 78);
        path.lineTo(WX + 11, 48);
        path.lineTo(WX + 13.5f, 43);
        path.lineTo(WX + 16, 48);
        path.lineTo(WX + 16, 78);
        path.close();
        c.drawPath(path, fill);
        stroke(0xFF8A97AD, 1.4f);
        c.drawPath(path, line);
        fill.setColor(0xFFFFD34D);
        r.set(WX + 6.5f, 77, WX + 20.5f, 81);
        c.drawRoundRect(r, 1.5f, 1.5f, fill);
        fill.setColor(0xFF8A5A3A);
        r.set(WX + 11.5f, 81, WX + 15.5f, 88);
        c.drawRect(r, fill);
        c.restore();
        // 손
        r.set(WX + 9, 78, WX + 18, 87);
        blob(c, r, 0xFFFFDDC2);
        c.restore();
    }

    // ---------- 몬스터 ----------

    private void monster(Canvas c, GameState s, double t, boolean flash) {
        int tier = ((s.stage - 1) / GameState.MONSTER.length) % 5;
        int[] tints = {0, 0xFF5AA0FF, 0xFFFF7A59, 0xFFB56BFF, 0xFF3A3F5C};
        float bob = (float) Math.sin(t * 4) * 1.5f;
        int type = s.monsterType();
        if (type == 0) {
            int col = shade(0xFF6ED46A, tints[tier], flash);
            float sq = 1 + (float) Math.sin(t * 5) * 0.05f;
            c.save();
            c.scale(sq, 1 / sq, MX, GROUND);
            path.reset();
            path.moveTo(MX - 22, GROUND);
            path.cubicTo(MX - 24, 62, MX + 24, 62, MX + 22, GROUND);
            path.close();
            gradient(col, MX - 6, 76, 34);
            c.drawPath(path, fill);
            fill.setShader(null);
            stroke(darken(col, 0.36f), 1.8f);
            c.drawPath(path, line);
            shine(c, MX - 9, 76);
            eyes(c, MX - 3, 88, 7, 3.2f, s.boss);
            stroke(INK, 1.6f);
            r.set(MX - 6, 91, MX, 97);
            c.drawArc(r, 20, 140, false, line);
            c.restore();
        } else if (type == 1) {
            int col = shade(0xFF9A6BD9, tints[tier], flash);
            float flap = (float) Math.sin(t * 14) * 14;
            float y = 78 + bob * 2;
            for (int d = -1; d <= 1; d += 2) {
                c.save();
                c.rotate(d * flap, MX + d * 8, y);
                path.reset();
                path.moveTo(MX + d * 8, y - 3);
                path.lineTo(MX + d * 32, y - 14);
                path.lineTo(MX + d * 27, y - 2);
                path.lineTo(MX + d * 30, y + 8);
                path.lineTo(MX + d * 19, y + 3);
                path.lineTo(MX + d * 8, y + 7);
                path.close();
                fill.setColor(darken(col, 0.2f));
                c.drawPath(path, fill);
                stroke(darken(col, 0.45f), 1.5f);
                c.drawPath(path, line);
                c.restore();
            }
            for (int d = -1; d <= 1; d += 2) {
                path.reset();
                path.moveTo(MX + d * 4, y - 9);
                path.lineTo(MX + d * 9, y - 20);
                path.lineTo(MX + d * 11, y - 7);
                path.close();
                fill.setColor(col);
                c.drawPath(path, fill);
                stroke(darken(col, 0.4f), 1.5f);
                c.drawPath(path, line);
            }
            r.set(MX - 12, y - 12, MX + 12, y + 12);
            blob(c, r, col);
            eyes(c, MX - 2, y - 1, 5, 2.8f, s.boss);
            fill.setColor(Color.WHITE);
            path.reset();
            path.moveTo(MX - 5, y + 5); path.lineTo(MX - 3, y + 9); path.lineTo(MX - 1, y + 5);
            path.moveTo(MX + 1, y + 5); path.lineTo(MX + 3, y + 9); path.lineTo(MX + 5, y + 5);
            c.drawPath(path, fill);
        } else if (type == 2) {
            int col = shade(0xFF7FBF5A, tints[tier], flash);
            c.save();
            c.translate(0, bob * 0.6f);
            // 몽둥이
            c.save();
            c.rotate(-25 - pulse(t - s.monAnim, 0.3f) * 50, MX - 16, 86);
            r.set(MX - 20, 56, MX - 12, 88);
            blob(c, r, 0xFF9A6B45);
            c.restore();
            for (int d = -1; d <= 1; d += 2) {
                r.set(MX + d * 6 - 5, 96, MX + d * 6 + 5, GROUND + 1);
                blob(c, r, darken(col, 0.15f));
            }
            r.set(MX - 12, 72, MX + 12, 100);
            blob(c, r, 0xFF9A7B55);
            // 뾰족한 귀
            for (int d = -1; d <= 1; d += 2) {
                path.reset();
                path.moveTo(MX + d * 11, 56);
                path.lineTo(MX + d * 27, 50);
                path.lineTo(MX + d * 13, 65);
                path.close();
                fill.setColor(col);
                c.drawPath(path, fill);
                stroke(darken(col, 0.4f), 1.6f);
                c.drawPath(path, line);
            }
            r.set(MX - 15, 46, MX + 15, 76);
            blob(c, r, col);
            eyes(c, MX - 3, 60, 6, 3f, true);
            stroke(INK, 1.6f);
            c.drawLine(MX - 8, 68, MX + 2, 68, line);
            fill.setColor(Color.WHITE);
            path.reset();
            path.moveTo(MX - 6, 68); path.lineTo(MX - 4.5f, 64.5f); path.lineTo(MX - 3, 68);
            c.drawPath(path, fill);
            c.restore();
        } else {
            int col = shade(0xFFF2EEE2, tints[tier], flash);
            c.save();
            c.translate(0, bob * 0.5f);
            // 뼈 검
            c.save();
            c.rotate(-30 - pulse(t - s.monAnim, 0.3f) * 55, MX - 15, 84);
            fill.setColor(0xFFCBD3DF);
            r.set(MX - 17, 52, MX - 13, 84);
            c.drawRect(r, fill);
            stroke(0xFF7C8799, 1.3f);
            c.drawRect(r, line);
            c.restore();
            for (int d = -1; d <= 1; d += 2) {
                r.set(MX + d * 6 - 3, 90, MX + d * 6 + 3, GROUND + 1);
                blob(c, r, col);
            }
            r.set(MX - 10, 70, MX + 10, 94);
            blob(c, r, col);
            stroke(darken(col, 0.4f), 1.4f);
            for (int i = 0; i < 3; i++) c.drawLine(MX - 7, 78 + i * 5, MX + 7, 78 + i * 5, line);
            r.set(MX - 15, 44, MX + 15, 73);
            blob(c, r, col);
            fill.setColor(INK);
            for (int d = -1; d <= 1; d += 2) {
                r.set(MX - 3 + d * 6 - 3.6f, 54, MX - 3 + d * 6 + 3.6f, 63);
                c.drawOval(r, fill);
            }
            fill.setColor(s.boss ? 0xFFFF4D5E : 0xFF7CE0FF);
            c.drawCircle(MX - 9, 58.5f, 1.3f, fill);
            c.drawCircle(MX + 3, 58.5f, 1.3f, fill);
            stroke(INK, 1.4f);
            for (int i = -2; i <= 2; i++) c.drawLine(MX - 3 + i * 3, 66, MX - 3 + i * 3, 70, line);
            c.restore();
        }
        if (s.boss) {
            // 보스 왕관
            float top = type == 1 ? 50 : type == 0 ? 58 : 36;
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

    private void eyes(Canvas c, float cx, float y, float dx, float er, boolean angry) {
        for (int d = -1; d <= 1; d += 2) {
            float x = cx + d * dx;
            fill.setColor(INK);
            r.set(x - er * 0.82f, y - er, x + er * 0.82f, y + er);
            c.drawOval(r, fill);
            fill.setColor(Color.WHITE);
            c.drawCircle(x - er * 0.3f, y - er * 0.35f, er * 0.32f, fill);
            if (angry) {
                stroke(INK, 1.8f);
                c.drawLine(x - d * er * 1.5f, y - er * 1.9f, x + d * er * 1.1f, y - er * 1.0f, line);
            }
        }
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

    private void shine(Canvas c, float x, float y) {
        fill.setColor(0x77FFFFFF);
        c.save();
        c.rotate(-30, x, y);
        RectF o = new RectF(x - 5, y - 2.5f, x + 5, y + 2.5f);
        c.drawOval(o, fill);
        c.restore();
    }

    private static int shade(int base, int tint, boolean flash) {
        int col = tint == 0 ? base : mix(base, tint, 0.55f);
        return flash ? mix(col, Color.WHITE, 0.6f) : col;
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
