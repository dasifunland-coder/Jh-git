package com.jh.floatpet;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.View;

/** 펫을 일러스트풍으로 그린다. 100x100 좌표계를 뷰 크기에 맞춰 늘려 쓴다. */
public class PetView extends View {
    private static final int INK = 0xFF2B2540;
    private static final int E_OPEN = 0, E_SLEEP = 1, E_JOY = 2, E_X = 3, E_SAD = 4;
    private static final int M_SMILE = 0, M_OPEN = 1, M_FROWN = 2, M_WAVY = 3, M_SMALL = 4;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final Path path = new Path();

    public PetState state;
    public boolean moving;
    public int facing = 1;
    private String fx;
    private long fxStart;

    public PetView(Context c) {
        super(c);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        text.setTextAlign(Paint.Align.CENTER);
    }

    public void effect(String emoji) {
        fx = emoji;
        fxStart = SystemClock.uptimeMillis();
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        if (state == null) return;
        long now = SystemClock.uptimeMillis();
        float u = Math.min(getWidth(), getHeight()) / 100f;
        c.save();
        c.scale(u, u);
        draw(c, state, now);
        c.restore();
        postInvalidateDelayed(33);
    }

    private void draw(Canvas c, PetState s, long now) {
        float t = now / 1000f;
        boolean joy = fx != null && now - fxStart < 1600;
        boolean night = s.asleep && s.lightsOff;

        if (night) {
            fill.setColor(0xD91B1F4B);
            c.drawCircle(50, 58, 46, fill);
            fill.setColor(0xFFFFF3B0);
            for (int i = 0; i < 5; i++) {
                float tw = 0.6f + 0.4f * (float) Math.sin(t * 2 + i * 1.7f);
                c.drawCircle(16 + i * 17, 22 + (i % 2) * 9 + (i == 2 ? -4 : 0), 1.2f * tw, fill);
            }
        }

        // 그림자
        fill.setColor(0x33000000);
        r.set(28, 86, 72, 93);
        c.drawOval(r, fill);

        float bob = (float) Math.sin(t * Math.PI) * 1.5f;
        float hop = moving ? -Math.abs((float) Math.sin(t * 7)) * 5f : 0;
        float tilt = moving ? (float) Math.sin(t * 7) * 4f : 0;
        if (joy) hop = -Math.abs((float) Math.sin((now - fxStart) / 130f)) * 7f;

        c.save();
        if (s.dead) {
            c.translate(0, bob * 2.5f - 4);
            ghost(c);
        } else if (s.stage == PetState.EGG) {
            float w = s.ageMin >= PetState.EGG_MIN - 2 ? 9 : 3;
            c.rotate((float) Math.sin(t * (w > 5 ? 9 : 2.5f)) * w, 50, 86);
            egg(c);
        } else {
            c.translate(0, hop + (s.asleep ? 0 : bob * 0.6f));
            c.rotate(tilt, 50, 86);
            c.scale(facing, 1, 50, 0);
            // 숨쉬기
            float br = 1 + (float) Math.sin(t * Math.PI) * 0.015f;
            c.scale(1 / br, br, 50, 88);

            int eyes, mouth;
            boolean blink = (now % 4200) < 140;
            if (s.asleep) { eyes = E_SLEEP; mouth = M_SMALL; }
            else if (s.sick) { eyes = E_X; mouth = M_WAVY; }
            else if (joy) { eyes = E_JOY; mouth = M_OPEN; }
            else if (s.hunger == 0 || s.happy == 0) { eyes = E_SAD; mouth = M_FROWN; }
            else { eyes = blink ? E_SLEEP : E_OPEN; mouth = M_SMILE; }

            if (s.stage == PetState.BABY) baby(c, s, eyes, mouth);
            else if (s.stage == PetState.CHILD) child(c, s, eyes, mouth);
            else adult(c, s, eyes, mouth);
        }
        c.restore();

        if (s.asleep && !s.dead) zzz(c, t);
        if (s.sick && !s.dead) {
            fill.setColor(0xFF7CC6FF);
            float dy = (t * 6) % 8;
            drop(c, 74, 44 + dy, 2.6f);
        }

        // 똥
        for (int i = 0; i < s.poop; i++) {
            float x = i % 2 == 0 ? 88 - (i / 2) * 3 : 12 + (i / 2) * 3;
            float y = 88 - (i / 2) * 12;
            poop(c, x, y);
        }

        // 느낌표 말풍선
        if (s.need() != null && !s.dead) {
            float p = 1 + 0.08f * (float) Math.sin(t * 6);
            fill.setColor(0xFFFF5470);
            c.drawCircle(85, 18, 9 * p, fill);
            line.setColor(Color.WHITE);
            line.setStrokeWidth(1.6f);
            c.drawCircle(85, 18, 9 * p, line);
            text.setColor(Color.WHITE);
            text.setTypeface(Typeface.DEFAULT_BOLD);
            text.setTextSize(13);
            c.drawText("!", 85, 22.6f, text);
        }

        // 이모지 효과
        if (fx != null) {
            float k = (now - fxStart) / 1600f;
            if (k >= 1) fx = null;
            else {
                text.setTypeface(Typeface.DEFAULT);
                text.setTextSize(17);
                text.setColor(Color.BLACK);
                text.setAlpha((int) (255 * Math.min(1, (1 - k) * 2)));
                c.drawText(fx, 50, 28 - k * 14, text);
                text.setAlpha(255);
            }
        }
    }

    // ---------- 몸 ----------

    private void egg(Canvas c) {
        r.set(31, 32, 69, 88);
        path.reset();
        path.addOval(r, Path.Direction.CW);
        blob(c, r, 0xFFFFF3DC);
        c.save();
        c.clipPath(path);
        fill.setColor(0xFFFFB7C5); c.drawCircle(40, 50, 6, fill);
        fill.setColor(0xFFB9A4F0); c.drawCircle(60, 62, 7, fill);
        fill.setColor(0xFF8FE3C8); c.drawCircle(44, 78, 6, fill);
        fill.setColor(0xFFFFD98A); c.drawCircle(64, 42, 4, fill);
        c.restore();
        fill.setColor(0x66FFFFFF);
        r.set(38, 38, 46, 50);
        c.drawOval(r, fill);
    }

    private void baby(Canvas c, PetState s, int eyes, int mouth) {
        int col = tint(0xFF8FE3C8, s);
        // 새싹
        fill.setColor(darken(col, 0.25f));
        leaf(c, 50, 52, -28);
        leaf(c, 50, 52, 28);
        r.set(31, 50, 69, 88);
        blob(c, r, col);
        shine(c, 39, 57);
        face(c, 50, 68, 8, 3.6f, eyes, mouth, 74);
        cheeks(c, 50, 73, 13, 3.2f);
    }

    private void child(Canvas c, PetState s, int eyes, int mouth) {
        int col = tint(0xFF8CC8F5, s);
        // 귀
        for (int d = -1; d <= 1; d += 2) {
            r.set(50 + d * 15 - 7, 37, 50 + d * 15 + 7, 51);
            blob(c, r, col);
            fill.setColor(0xFFFFC4D6);
            c.drawCircle(50 + d * 15, 44, 3.2f, fill);
        }
        feet(c, col, 10);
        r.set(26, 42, 74, 88);
        blob(c, r, col);
        belly(c, col, 38, 63, 62, 86);
        arms(c, col, 26, 74, 68);
        shine(c, 36, 50);
        face(c, 50, 60, 10, 4f, eyes, mouth, 67);
        cheeks(c, 50, 66, 16, 3.6f);
    }

    private void adult(Canvas c, PetState s, int eyes, int mouth) {
        if (s.variant == 0) {
            int col = tint(0xFFB9A4F0, s);
            // 날개
            for (int d = -1; d <= 1; d += 2) {
                c.save();
                c.rotate(d * 28, 50 + d * 26, 60);
                r.set(50 + d * 26 - 6, 50, 50 + d * 26 + 6, 70);
                blob(c, r, 0xFFFFFFFF);
                c.restore();
            }
            // 더듬이와 별
            line.setColor(darken(col, 0.35f));
            line.setStrokeWidth(1.8f);
            c.drawLine(50, 34, 50, 23, line);
            star(c, 50, 17, 6.5f, 0xFFFFD34D);
            feet(c, col, 11);
            r.set(24, 32, 76, 88);
            blob(c, r, col);
            belly(c, col, 36, 60, 64, 86);
            shine(c, 35, 41);
            face(c, 50, 54, 11, 4.5f, eyes, mouth, 62);
            cheeks(c, 50, 61, 18, 4f);
        } else if (s.variant == 1) {
            int col = tint(0xFFFFB38A, s);
            // 꼬리
            r.set(70, 72, 82, 84);
            blob(c, r, 0xFFFFF3DC);
            // 둥근 귀
            for (int d = -1; d <= 1; d += 2) {
                r.set(50 + d * 17 - 9, 25, 50 + d * 17 + 9, 43);
                blob(c, r, col);
                fill.setColor(0xFFFFE3CF);
                c.drawCircle(50 + d * 17, 34, 4.5f, fill);
            }
            feet(c, col, 11);
            r.set(24, 32, 76, 88);
            blob(c, r, col);
            belly(c, col, 34, 58, 66, 87);
            arms(c, col, 24, 76, 66);
            shine(c, 35, 41);
            face(c, 50, 53, 11, 4.5f, eyes, mouth, 62);
            // 코
            fill.setColor(0xFF8A4B3A);
            r.set(47.5f, 56, 52.5f, 59.2f);
            c.drawOval(r, fill);
            cheeks(c, 50, 60, 18, 4f);
        } else {
            int col = tint(0xFF45B0A6, s);
            // 뿔
            for (int d = -1; d <= 1; d += 2) {
                path.reset();
                path.moveTo(50 + d * 10, 37);
                path.lineTo(50 + d * 20, 16);
                path.lineTo(50 + d * 24, 42);
                path.close();
                fill.setColor(0xFFFFF3DC);
                c.drawPath(path, fill);
                line.setColor(0xFFB89F74);
                line.setStrokeWidth(1.6f);
                c.drawPath(path, line);
            }
            feet(c, col, 11);
            r.set(24, 32, 76, 88);
            blob(c, r, col);
            belly(c, col, 36, 60, 64, 86);
            arms(c, col, 24, 76, 66);
            shine(c, 35, 41);
            face(c, 50, 55, 11, 4.5f, eyes, mouth, 63);
            // 치켜뜬 눈썹
            line.setColor(INK);
            line.setStrokeWidth(2f);
            c.drawLine(33, 45, 44, 48.5f, line);
            c.drawLine(67, 45, 56, 48.5f, line);
            // 송곳니
            if (mouth == M_SMILE || mouth == M_OPEN) {
                path.reset();
                path.moveTo(53, 64.5f);
                path.lineTo(56.4f, 64);
                path.lineTo(55, 68.5f);
                path.close();
                fill.setColor(Color.WHITE);
                c.drawPath(path, fill);
            }
            cheeks(c, 50, 62, 18, 3.6f);
        }
    }

    private void ghost(Canvas c) {
        // 후광
        line.setColor(0xFFFFD34D);
        line.setStrokeWidth(2.6f);
        r.set(38, 18, 62, 26);
        c.drawOval(r, line);
        path.reset();
        path.moveTo(28, 86);
        path.lineTo(28, 56);
        path.cubicTo(28, 22, 72, 22, 72, 56);
        path.lineTo(72, 86);
        path.quadTo(66.5f, 78, 61, 86);
        path.quadTo(55.5f, 78, 50, 86);
        path.quadTo(44.5f, 78, 39, 86);
        path.quadTo(33.5f, 78, 28, 86);
        path.close();
        fill.setColor(0xE6FFFFFF);
        c.drawPath(path, fill);
        line.setColor(0xFFB8C4E0);
        line.setStrokeWidth(1.8f);
        c.drawPath(path, line);
        face(c, 50, 54, 9, 4f, E_X, M_SMALL, 63);
    }

    // ---------- 부품 ----------

    private void blob(Canvas c, RectF b, int col) {
        float rad = Math.max(b.width(), b.height()) * 0.8f;
        fill.setColor(col); // 셰이더에도 페인트의 투명도가 적용되므로 불투명으로 되돌린다
        fill.setShader(new RadialGradient(b.left + b.width() * 0.35f, b.top + b.height() * 0.3f, rad,
                new int[]{lighten(col, 0.4f), col, darken(col, 0.16f)}, new float[]{0f, 0.6f, 1f}, Shader.TileMode.CLAMP));
        c.drawOval(b, fill);
        fill.setShader(null);
        line.setColor(darken(col, 0.36f));
        line.setStrokeWidth(1.8f);
        c.drawOval(b, line);
    }

    private void belly(Canvas c, int col, float l, float t, float rr, float b) {
        fill.setColor(lighten(col, 0.6f));
        fill.setAlpha(210);
        RectF o = new RectF(l, t, rr, b);
        c.drawOval(o, fill);
        fill.setAlpha(255);
    }

    private void feet(Canvas c, int col, float dx) {
        for (int d = -1; d <= 1; d += 2) {
            RectF o = new RectF(50 + d * dx - 6.5f, 83, 50 + d * dx + 6.5f, 91);
            blob(c, o, darken(col, 0.08f));
        }
    }

    private void arms(Canvas c, int col, float lx, float rx, float y) {
        RectF o = new RectF(lx - 4, y - 5, lx + 4, y + 6);
        blob(c, o, col);
        o.set(rx - 4, y - 5, rx + 4, y + 6);
        blob(c, o, col);
    }

    private void shine(Canvas c, float x, float y) {
        fill.setColor(0x77FFFFFF);
        c.save();
        c.rotate(-30, x, y);
        RectF o = new RectF(x - 5, y - 2.5f, x + 5, y + 2.5f);
        c.drawOval(o, fill);
        c.restore();
    }

    private void leaf(Canvas c, float x, float y, float deg) {
        c.save();
        c.rotate(deg, x, y);
        RectF o = new RectF(x - 3.2f, y - 13, x + 3.2f, y);
        c.drawOval(o, fill);
        c.restore();
    }

    private void cheeks(Canvas c, float cx, float y, float dx, float rad) {
        fill.setColor(0x80FF7FA8);
        c.drawCircle(cx - dx, y, rad, fill);
        c.drawCircle(cx + dx, y, rad, fill);
    }

    private void face(Canvas c, float cx, float ey, float dx, float er, int eyes, int mouth, float my) {
        line.setColor(INK);
        line.setStrokeWidth(1.9f);
        for (int d = -1; d <= 1; d += 2) {
            float x = cx + d * dx;
            switch (eyes) {
                case E_OPEN:
                case E_SAD:
                    fill.setColor(INK);
                    r.set(x - er * 0.82f, ey - er, x + er * 0.82f, ey + er);
                    c.drawOval(r, fill);
                    fill.setColor(Color.WHITE);
                    c.drawCircle(x - er * 0.25f, ey - er * 0.38f, er * 0.34f, fill);
                    c.drawCircle(x + er * 0.3f, ey + er * 0.35f, er * 0.16f, fill);
                    if (eyes == E_SAD) {
                        c.drawLine(x - d * er * 1.3f, ey - er * 1.9f, x + d * er * 0.9f, ey - er * 1.35f, line);
                    }
                    break;
                case E_SLEEP:
                    r.set(x - er, ey - er * 0.9f, x + er, ey + er * 0.7f);
                    c.drawArc(r, 15, 150, false, line);
                    break;
                case E_JOY:
                    r.set(x - er, ey - er * 0.5f, x + er, ey + er * 1.3f);
                    c.drawArc(r, 195, 150, false, line);
                    break;
                default:
                    c.drawLine(x - er * 0.8f, ey - er * 0.8f, x + er * 0.8f, ey + er * 0.8f, line);
                    c.drawLine(x - er * 0.8f, ey + er * 0.8f, x + er * 0.8f, ey - er * 0.8f, line);
            }
        }
        if (eyes == E_SAD) {
            fill.setColor(0xFF7CC6FF);
            drop(c, cx + dx + er * 0.2f, ey + er * 1.9f, er * 0.5f);
        }
        line.setColor(INK);
        line.setStrokeWidth(1.7f);
        switch (mouth) {
            case M_SMILE:
                r.set(cx - 4, my - 5, cx + 4, my + 2);
                c.drawArc(r, 25, 130, false, line);
                break;
            case M_OPEN:
                fill.setColor(0xFF7A2E3E);
                r.set(cx - 4.5f, my - 5.5f, cx + 4.5f, my + 4.5f);
                c.drawArc(r, 0, 180, true, fill);
                fill.setColor(0xFFFF8FA3);
                r.set(cx - 2.6f, my + 0.8f, cx + 2.6f, my + 4.6f);
                c.drawArc(r, 0, 180, true, fill);
                break;
            case M_FROWN:
                r.set(cx - 3.6f, my - 1, cx + 3.6f, my + 5);
                c.drawArc(r, 205, 130, false, line);
                break;
            case M_WAVY:
                path.reset();
                path.moveTo(cx - 5, my);
                path.quadTo(cx - 2.5f, my - 3, cx, my);
                path.quadTo(cx + 2.5f, my + 3, cx + 5, my);
                c.drawPath(path, line);
                break;
            default:
                c.drawCircle(cx, my, 1.5f, line);
        }
    }

    private void drop(Canvas c, float x, float y, float s) {
        path.reset();
        path.moveTo(x, y - s * 1.8f);
        path.cubicTo(x + s * 1.4f, y, x + s, y + s * 1.2f, x, y + s * 1.2f);
        path.cubicTo(x - s, y + s * 1.2f, x - s * 1.4f, y, x, y - s * 1.8f);
        c.drawPath(path, fill);
    }

    private void star(Canvas c, float x, float y, float rad, int col) {
        path.reset();
        for (int i = 0; i < 10; i++) {
            double a = -Math.PI / 2 + i * Math.PI / 5;
            float rr = i % 2 == 0 ? rad : rad * 0.48f;
            float px = x + (float) Math.cos(a) * rr, py = y + (float) Math.sin(a) * rr;
            if (i == 0) path.moveTo(px, py); else path.lineTo(px, py);
        }
        path.close();
        fill.setColor(col);
        c.drawPath(path, fill);
        line.setColor(darken(col, 0.3f));
        line.setStrokeWidth(1.3f);
        c.drawPath(path, line);
    }

    private void poop(Canvas c, float x, float y) {
        int col = 0xFFA9744F;
        RectF o = new RectF(x - 7, y - 3, x + 7, y + 3.5f);
        blob(c, o, col);
        o.set(x - 5, y - 7, x + 5, y - 1);
        blob(c, o, col);
        o.set(x - 2.8f, y - 10.5f, x + 2.8f, y - 5.5f);
        blob(c, o, col);
    }

    private void zzz(Canvas c, float t) {
        text.setTypeface(Typeface.DEFAULT_BOLD);
        for (int i = 0; i < 3; i++) {
            float k = ((t * 0.45f) + i / 3f) % 1f;
            text.setTextSize(6 + k * 8);
            text.setColor(0xFF6C8CFF);
            text.setAlpha((int) (255 * (1 - k)));
            c.drawText("Z", 70 + k * 16, 40 - k * 26, text);
        }
        text.setAlpha(255);
    }

    // ---------- 색 ----------

    private static int tint(int col, PetState s) {
        return s.sick ? mix(col, 0xFF9DB58F, 0.55f) : col;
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
