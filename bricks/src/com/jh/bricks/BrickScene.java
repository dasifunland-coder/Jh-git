package com.jh.bricks;

import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 배경화면 한 장면 "벽지 벗기기". 홈 화면 전체가 벽지 바른 벽이고, 가운데 점선 띠 안의 벽지는 칸칸이 잘려 있다.
 * 종이공이 칸을 치면 모서리가 들려 말리고, 다 상하면 찢겨서 팔랑팔랑 떨어진다. 찢긴 자리엔 밑에 바른 옛 벽지(다음 겹)가 보인다.
 * 위쪽 종이 꼬리표를 톡 하면 앱(강화 메뉴). 그림 파일 없이 Canvas로만 그린다.
 */
final class BrickScene {
    static final int TAP_NONE = 0, TAP_ACT = 1, TAP_MENU = 2;
    static final float BAND_TOP = 0.30f, BAND_BOTTOM = 0.62f;
    static final int INK = 0xFF5B4B3A, PAPER = 0xFFFBF8F1, PAPER_BACK = 0xFFEFE6D6;

    final Bricks g;
    final Board b;
    final float d;
    int w, h;
    boolean locked;
    /** 런처 페이지 위치 0~1 → 벽 무늬가 아주 조금 따라 움직임 */
    float xOff = 0.5f;
    String probe;
    double t;

    /** 소리용: 이번 프레임에 찢긴 칸 수, 겹 벗김, 마지막 톡 콤보·가로 위치 */
    int tornNow;
    boolean layerNow;
    int lastCombo;
    float lastPan = 0.5f;

    private String recap;
    private float recapT;
    private String banner;
    private float bannerT;

    private Patterns pat;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shade = new Paint();
    private final Matrix m = new Matrix();
    private final Path path = new Path();
    private final RectF tag = new RectF();
    private final RectF band = new RectF();
    private final Random rnd = new Random(5);
    private final List<Fx> fx = new ArrayList<>();
    private Shader vignette;

    static final class Fx {
        /** 0 벽지 조각 1 잔부스러기 2 글자 3 연필 동그라미 */
        int kind, layer, seed;
        float x, y, vx, vy, rot, vr, sw, sh, t, life, ph;
        String s;
    }

    BrickScene(Bricks g, float density) {
        this.g = g;
        this.d = density;
        this.b = new Board(g, 1234);
        tp.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        tp.setTextAlign(Paint.Align.CENTER);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
    }

    void size(int w, int h) {
        if (w == this.w && h == this.h) return;
        this.w = w;
        this.h = h;
        if (pat == null) pat = new Patterns(d);
        float mx = 12 * d;
        band.set(mx, h * BAND_TOP, w - mx, h * BAND_BOTTOM);
        b.size(band.left, band.top, band.width(), band.height());
        vignette = new RadialGradient(w * 0.35f, h * 0.25f, Math.max(w, h) * 0.95f,
                new int[]{0x00000000, 0x00000000, 0x2E2A1A0A}, new float[]{0, 0.45f, 1}, Shader.TileMode.CLAMP);
    }

    boolean lively() { return true; }

    void showRecap(String s) {
        if (s == null) return;
        recap = s;
        recapT = 5f;
    }

    RectF tagRect() { return tag; }

    // ── 진행 ──
    void step(double dt) {
        t += dt;
        tornNow = 0;
        layerNow = false;
        b.syncBalls();
        b.step(dt);
        for (Board.Ev e : b.events) onEvent(e);
        b.events.clear();
        float fdt = (float) dt;
        for (int i = fx.size() - 1; i >= 0; i--) {
            Fx f = fx.get(i);
            f.t += fdt;
            if (f.kind <= 1) {
                // 팔랑팔랑: 좌우로 흔들리며 천천히, 공기 저항
                f.vy += (f.kind == 0 ? 260 : 420) * d * fdt;
                f.vy *= (float) Math.pow(f.kind == 0 ? 0.18 : 0.4, fdt);
                f.vx *= (float) Math.pow(0.5, fdt);
                f.x += (f.vx + (float) Math.sin(f.t * 3.2f + f.ph) * 38 * d) * fdt;
                f.y += f.vy * fdt;
                f.rot += f.vr * fdt;
            } else if (f.kind == 2) {
                f.y -= 22 * d * fdt;
            }
            if (f.t >= f.life || f.y > h + 40 * d) fx.remove(i);
        }
        if (recapT > 0) recapT -= fdt;
        if (bannerT > 0) bannerT -= fdt;
    }

    private void onEvent(Board.Ev e) {
        switch (e.type) {
            case Board.Ev.TEAR:
            case Board.Ev.PUSH: {
                tornNow++;
                if (fx.size() > 70) break;
                Fx f = new Fx();
                f.kind = 0;
                f.layer = e.layer;
                f.seed = e.seed;
                f.x = e.x + e.w / 2;
                f.y = e.y + e.h / 2;
                f.sw = e.w * (0.8f + rnd.nextFloat() * 0.25f);
                f.sh = e.h * (0.8f + rnd.nextFloat() * 0.25f);
                f.vx = (rnd.nextFloat() - 0.5f) * 120 * d;
                f.vy = -60 * d * rnd.nextFloat();
                f.rot = (rnd.nextFloat() - 0.5f) * 20;
                f.vr = (rnd.nextFloat() - 0.5f) * 260;
                f.ph = rnd.nextFloat() * 6.28f;
                f.life = 6;
                fx.add(f);
                for (int i = 0; i < 3; i++) bit(e.x + rnd.nextFloat() * e.w, e.y + rnd.nextFloat() * e.h, e.layer);
                if (e.value > 0 && fx.size() < 60) {
                    Fx tx = new Fx();
                    tx.kind = 2;
                    tx.x = e.x + e.w / 2;
                    tx.y = e.y + e.h * 0.3f;
                    tx.s = "+" + Bricks.fmt(Math.max(1, e.value));
                    tx.life = 0.9f;
                    fx.add(tx);
                }
                break;
            }
            case Board.Ev.HIT:
                if (fx.size() < 60) bit(e.x + e.w / 2, e.y + e.h / 2, e.layer);
                break;
            case Board.Ev.LAYER:
                layerNow = true;
                banner = Bricks.layerName(g.layer);
                bannerT = 2.8f;
                break;
            default:
                break;
        }
    }

    private void bit(float x, float y, int layer) {
        Fx f = new Fx();
        f.kind = 1;
        f.layer = layer;
        f.x = x;
        f.y = y;
        f.sw = f.sh = (2 + rnd.nextFloat() * 3) * d;
        f.vx = (rnd.nextFloat() - 0.5f) * 160 * d;
        f.vy = -(40 + rnd.nextFloat() * 90) * d;
        f.vr = (rnd.nextFloat() - 0.5f) * 600;
        f.ph = rnd.nextFloat() * 6.28f;
        f.life = 2.2f;
        fx.add(f);
    }

    // ── 톡 ──
    int tap(float x, float y) {
        if (locked) return TAP_NONE;
        float pad = 10 * d;
        if (x >= tag.left - pad && x <= tag.right + pad && y >= tag.top - pad && y <= tag.bottom + pad) return TAP_MENU;
        int r = b.tap(x, y);
        if (r == Board.TAP_NONE) return TAP_NONE;
        lastCombo = b.combo;
        lastPan = w > 0 ? x / w : 0.5f;
        if (r == Board.TAP_SHOT) {
            Fx f = new Fx();
            f.kind = 3;
            f.x = x;
            f.y = y;
            f.life = 0.45f;
            fx.add(f);
        }
        if (b.combo >= 3) {
            Fx f = new Fx();
            f.kind = 2;
            f.x = x;
            f.y = y - 18 * d;
            f.s = b.combo + "콤보";
            f.life = 0.7f;
            fx.add(f);
        }
        return TAP_ACT;
    }

    // ── 그리기 ──
    void draw(Canvas c) {
        if (w == 0) return;
        wall(c);
        c.save();
        c.clipRect(band);
        under(c);
        cells(c);
        boat(c);
        balls(c);
        c.restore();
        cutLines(c);
        scraps(c);
        topTag(c);
        notes(c);
        if (probe != null) {
            tp.setTextSize(11 * d);
            tp.setColor(0xCC000000);
            c.drawText(probe, w / 2f, h - 30 * d, tp);
        }
    }

    private void wall(Canvas c) {
        // 벽 전체: 지금 겹의 벽지. 페이지 넘김에 아주 조금 따라감
        m.setTranslate((0.5f - xOff) * 14 * d, 0);
        BitmapShader s = pat.shader(g.layer);
        s.setLocalMatrix(m);
        fill.setColor(0xFF000000); // 셰이더도 칠 색의 알파를 따르므로 불투명하게
        fill.setShader(s);
        c.drawRect(0, 0, w, h, fill);
        fill.setShader(null);
        shade.setShader(vignette);
        c.drawRect(0, 0, w, h, shade);
        shade.setShader(null);
    }

    /** 띠 안 밑바닥: 다음 겹 벽지(조금 어둡게) + 위쪽 그늘 */
    private void under(Canvas c) {
        m.setTranslate(band.left, band.top);
        BitmapShader s = pat.shader(g.layer + 1);
        s.setLocalMatrix(m);
        fill.setColor(0xFF000000); // 셰이더도 칠 색의 알파를 따르므로 불투명하게
        fill.setShader(s);
        c.drawRect(band, fill);
        fill.setShader(null);
        fill.setColor(0x1A2A1A0A);
        c.drawRect(band, fill);
        shade.setShader(new LinearGradient(0, band.top, 0, band.top + 22 * d, 0x40201008, 0x00201008, Shader.TileMode.CLAMP));
        c.drawRect(band.left, band.top, band.right, band.top + 22 * d, shade);
        shade.setShader(null);
        // 바닥 선(연필 점선): 대열이 여기 닿으면 밀려남
        float dy = b.dangerY();
        line.setColor(0x55705A44);
        line.setStrokeWidth(1.2f * d);
        for (float x = band.left + 6 * d; x < band.right - 6 * d; x += 9 * d) c.drawLine(x, dy, x + 4.5f * d, dy, line);
    }

    private void cells(Canvas c) {
        float cw = b.cellW, ch = b.cellH;
        // 1) 그림자: 붙어 있는 칸이 밑 겹 위에 살짝 그늘
        fill.setColor(0x2E1E1206);
        for (Board.Row r : b.rows) {
            if (r.y > band.bottom || r.y + ch < band.top) continue;
            for (int k = 0; k < Board.COLS; k++) if (r.c[k] != null) {
                float x0 = b.fx + k * cw;
                c.drawRect(x0 + 1.5f * d, r.y + 2.5f * d, x0 + cw + 1.5f * d, r.y + ch + 2.5f * d, fill);
            }
        }
        // 2) 칸: 무늬는 줄과 함께 내려가게 줄마다 셰이더를 옮긴다
        for (int ri = 0; ri < b.rows.size(); ri++) {
            Board.Row r = b.rows.get(ri);
            if (r.y > band.bottom || r.y + ch < band.top) continue;
            for (int k = 0; k < Board.COLS; k++) {
                Board.Cell cell = r.c[k];
                if (cell == null) continue;
                float x0 = b.fx + k * cw, y0 = r.y;
                float jx = cell.shake > 0 ? (float) Math.sin(t * 90 + k) * cell.shake * 9 * d : 0;
                x0 += jx;
                cell(c, cell, x0, y0, cw, ch, r, ri, k);
            }
        }
    }

    private void cell(Canvas c, Board.Cell cell, float x0, float y0, float cw, float ch, Board.Row r, int ri, int k) {
        float x1 = x0 + cw, y1 = y0 + ch;
        double dmg = 1 - Math.max(0, cell.hp) / cell.max;
        int corner = cell.seed & 3;
        float cxp = (corner & 1) == 0 ? x0 : x1, cyp = (corner & 2) == 0 ? y0 : y1;
        float sx = (corner & 1) == 0 ? 1 : -1, sy = (corner & 2) == 0 ? 1 : -1;
        float f = dmg > 0.04 ? (float) (Math.min(cw, ch) * (0.22 + 0.62 * dmg)) : 0;

        // 모서리를 접어 올린 만큼 뺀 다각형(시계 방향: 왼위·오위·오아래·왼아래)
        path.rewind();
        if (f > 0) {
            float[] pts = {x0, y0, x1, y0, x1, y1, x0, y1};
            int ci = corner == 0 ? 0 : corner == 1 ? 1 : corner == 3 ? 2 : 3;
            for (int i = 0; i < 4; i++) {
                int j = (ci + i) % 4;
                float px = pts[j * 2], py = pts[j * 2 + 1];
                if (i == 0) {
                    int pj = (j + 3) % 4, nj = (j + 1) % 4;
                    float inx = px + Math.signum(pts[pj * 2] - px) * f, iny = py + Math.signum(pts[pj * 2 + 1] - py) * f;
                    float outx = px + Math.signum(pts[nj * 2] - px) * f, outy = py + Math.signum(pts[nj * 2 + 1] - py) * f;
                    path.moveTo(inx, iny);
                    path.lineTo(outx, outy);
                } else path.lineTo(px, py);
            }
            path.close();
        } else {
            path.addRect(x0, y0, x1, y1, Path.Direction.CW);
        }
        m.setTranslate(b.fx, r.y);
        BitmapShader s = pat.shader(cell.layer);
        s.setLocalMatrix(m);
        fill.setColor(0xFF000000); // 셰이더도 칠 색의 알파를 따르므로 불투명하게
        fill.setShader(s);
        c.drawPath(path, fill);
        fill.setShader(null);

        // 칼집(칸 사이 가는 선)
        line.setStrokeWidth(Math.max(1, 0.7f * d));
        line.setColor(0x22000000);
        c.drawRect(x0, y0, x1, y1, line);

        // 찢긴 가장자리: 옆 칸이 없는 변은 흰 종이 섬유가 보이게
        line.setColor(0xE6FFFDF6);
        line.setStrokeWidth(1.6f * d);
        boolean up = ri > 0 && b.rows.get(ri - 1).c[k] == null, down = ri < b.rows.size() - 1 && b.rows.get(ri + 1).c[k] == null;
        boolean left = k > 0 && r.c[k - 1] == null, right = k < Board.COLS - 1 && r.c[k + 1] == null;
        if (up) fiber(c, x0, y0, x1, y0, 0, -1, cell.seed);
        if (down) fiber(c, x0, y1, x1, y1, 0, 1, cell.seed + 1);
        if (left) fiber(c, x0, y0, x0, y1, -1, 0, cell.seed + 2);
        if (right) fiber(c, x1, y0, x1, y1, 1, 0, cell.seed + 3);

        // 특수 칸 표시
        if (cell.kind == Board.TAPE) tape(c, (x0 + x1) / 2, (y0 + y1) / 2, cw * 1.02f, ch * 0.42f, (cell.seed % 2 == 0 ? -1 : 1) * 14, 0x99F6E7B0);
        else if (cell.kind == Board.WATER) blot(c, x0 + cw * 0.55f, y0 + ch * 0.5f, ch * 0.42f, cell.seed);
        else if (cell.kind == Board.PIN) pin(c, x0 + cw * 0.5f, y0 + ch * 0.45f, ch * 0.2f);

        // 들린 모서리: 종이 뒷면 + 접힌 선 + 그 밑 그늘
        if (f > 0) {
            float ax = cxp + sx * f, ay = cyp, bx = cxp, by = cyp + sy * f, qx = cxp + sx * f, qy = cyp + sy * f;
            fill.setColor(0x30201008);
            Poly.tri(c, fill, ax + 1.5f * d, ay + 2 * d, bx + 1.5f * d, by + 2 * d, qx + 2 * d, qy + 3 * d, 0x30201008);
            Poly.tri(c, fill, ax, ay, bx, by, qx, qy, PAPER_BACK);
            // 뒷면 결: 접힌 선 쪽이 조금 밝게
            Poly.tri(c, fill, ax, ay, bx, by, (ax + bx + qx * 2) / 4, (ay + by + qy * 2) / 4, 0x55FFFFFF);
            line.setColor(0x33000000);
            line.setStrokeWidth(Math.max(1, 0.8f * d));
            c.drawLine(ax, ay, bx, by, line);
        }
    }

    private void fiber(Canvas c, float xa, float ya, float xb, float yb, float nx, float ny, int seed) {
        path.rewind();
        int n = 7;
        Random g2 = new Random(seed * 31L);
        for (int i = 0; i <= n; i++) {
            float u = i / (float) n, j = (g2.nextFloat()) * 1.8f * d;
            float x = xa + (xb - xa) * u + nx * j, y = ya + (yb - ya) * u + ny * j;
            if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        c.drawPath(path, line);
    }

    /** 반투명 종이테이프(양 끝은 지그재그로 뜯긴 모양) */
    void tape(Canvas c, float cx, float cy, float tw, float th, float deg, int col) {
        c.save();
        c.rotate(deg, cx, cy);
        path.rewind();
        float l = cx - tw / 2, r = cx + tw / 2, t0 = cy - th / 2, b0 = cy + th / 2;
        path.moveTo(l, t0);
        path.lineTo(r, t0);
        int z = 4;
        for (int i = 1; i <= z; i++) path.lineTo(r + (i % 2 == 0 ? 0 : -2.2f * d), t0 + th * i / z);
        path.lineTo(l, b0);
        for (int i = z - 1; i >= 0; i--) path.lineTo(l + (i % 2 == 0 ? 0 : 2.2f * d), t0 + th * i / z);
        path.close();
        fill.setColor(col);
        c.drawPath(path, fill);
        fill.setColor(0x22FFFFFF);
        c.drawRect(l + 3 * d, t0 + th * 0.15f, r - 3 * d, t0 + th * 0.32f, fill);
        c.restore();
    }

    private void blot(Canvas c, float x, float y, float r, int seed) {
        Random g2 = new Random(seed);
        for (int i = 0; i < 4; i++) {
            fill.setColor(i == 0 ? 0x557FB6E0 : 0x337FB6E0);
            c.drawCircle(x + (g2.nextFloat() - 0.5f) * r, y + (g2.nextFloat() - 0.5f) * r * 0.6f, r * (0.45f + g2.nextFloat() * 0.4f), fill);
        }
        line.setColor(0x405C8FC0);
        line.setStrokeWidth(Math.max(1, 0.8f * d));
        c.drawCircle(x, y, r * 0.8f, line);
    }

    private void pin(Canvas c, float x, float y, float r) {
        fill.setColor(0x33201008);
        c.drawCircle(x + r * 0.35f, y + r * 0.45f, r, fill);
        fill.setColor(0xFFE0645A);
        c.drawCircle(x, y, r, fill);
        fill.setColor(0xFFF39A8C);
        c.drawCircle(x - r * 0.3f, y - r * 0.3f, r * 0.42f, fill);
        fill.setColor(0xCCFFFFFF);
        c.drawCircle(x - r * 0.38f, y - r * 0.4f, r * 0.15f, fill);
    }

    /** 종이배: 접은 면마다 밝기를 달리, 살짝 흔들림 */
    private void boat(Canvas c) {
        float x = b.boatX, y = b.boatY, bw = b.boatW, bh = bw * 0.42f;
        c.save();
        c.rotate((float) Math.sin(t * 2.1) * 3f, x, y + bh * 0.2f);
        fill.setColor(0x33201008);
        c.drawOval(x - bw * 0.42f, y + bh * 0.25f, x + bw * 0.42f, y + bh * 0.55f, fill);
        // 돛(가운데 큰 삼각형)
        Poly.tri(c, fill, x - bw * 0.26f, y, x + bw * 0.26f, y, x, y - bh * 1.05f, 0xFFF4EFE4);
        Poly.tri(c, fill, x, y, x + bw * 0.26f, y, x, y - bh * 1.05f, 0xFFE6DFD0);
        // 배 몸통: 양옆 접힌 날개
        Poly.quad(c, fill, x - bw * 0.5f, y - bh * 0.12f, x + bw * 0.5f, y - bh * 0.12f, x + bw * 0.33f, y + bh * 0.32f, x - bw * 0.33f, y + bh * 0.32f, PAPER);
        Poly.tri(c, fill, x - bw * 0.5f, y - bh * 0.12f, x - bw * 0.33f, y + bh * 0.32f, x - bw * 0.18f, y + bh * 0.1f, 0xFFE9E2D3);
        Poly.tri(c, fill, x + bw * 0.5f, y - bh * 0.12f, x + bw * 0.33f, y + bh * 0.32f, x + bw * 0.18f, y + bh * 0.1f, 0xFFDCD3C1);
        line.setColor(0x33000000);
        line.setStrokeWidth(Math.max(1, 0.8f * d));
        c.drawLine(x - bw * 0.5f, y - bh * 0.12f, x + bw * 0.5f, y - bh * 0.12f, line);
        c.drawLine(x, y - bh * 1.05f, x, y, line);
        c.restore();
    }

    /** 구겨진 종이공: 면마다 밝기가 다른 조각 + 주름 선 */
    private void balls(Canvas c) {
        float r = b.ballR;
        for (Board.Ball ball : b.balls) {
            float a = ball.tap ? Math.min(1, ball.life / 0.6f) : 1;
            fill.setColor(Poly.alpha(0xFF201008, 0.22f * a));
            c.drawCircle(ball.x + r * 0.35f, ball.y + r * 0.5f, r, fill);
            int base = ball.tap ? 0xFFFFF1C2 : PAPER;
            int n = 7;
            float px = 0, py = 0;
            for (int i = 0; i <= n; i++) {
                double ang = ball.spin + i * Math.PI * 2 / n;
                float rr = r * (i % 2 == 0 ? 1f : 0.9f);
                float qx = ball.x + (float) Math.cos(ang) * rr, qy = ball.y + (float) Math.sin(ang) * rr;
                if (i > 0) {
                    // 왼쪽 위를 보는 면이 밝게
                    float mx2 = (px + qx) / 2 - ball.x, my2 = (py + qy) / 2 - ball.y;
                    float l = (-mx2 - my2) / (r * 1.4f);
                    int col = Poly.shade(base, 1 + Math.max(-0.22f, Math.min(0.2f, l * 0.25f)) - 0.04f * (i % 3));
                    Poly.tri(c, fill, ball.x + r * 0.08f, ball.y - r * 0.05f, px, py, qx, qy, Poly.alpha(col, a));
                }
                px = qx; py = qy;
            }
            line.setColor(Poly.alpha(0xFF000000, 0.16f * a));
            line.setStrokeWidth(Math.max(1, 0.7f * d));
            for (int i = 0; i < 3; i++) {
                double ang = ball.spin * 1.3 + i * 2.1;
                c.drawLine(ball.x, ball.y, ball.x + (float) Math.cos(ang) * r * 0.8f, ball.y + (float) Math.sin(ang) * r * 0.8f, line);
            }
        }
    }

    /** 띠 둘레 점선(오려 내는 선) + 왼쪽 위 가위 */
    private void cutLines(Canvas c) {
        line.setColor(0x88705A44);
        line.setStrokeWidth(1.4f * d);
        float dash = 7 * d, gap = 5 * d;
        for (float x = band.left; x < band.right; x += dash + gap) {
            float e = Math.min(band.right, x + dash);
            c.drawLine(x, band.top, e, band.top, line);
            c.drawLine(x, band.bottom, e, band.bottom, line);
        }
        for (float y = band.top; y < band.bottom; y += dash + gap) {
            float e = Math.min(band.bottom, y + dash);
            c.drawLine(band.left, y, band.left, e, line);
            c.drawLine(band.right, y, band.right, e, line);
        }
        scissors(c, band.left + 16 * d, band.top, 8 * d);
    }

    private void scissors(Canvas c, float x, float y, float s) {
        // 벽지 위 작은 가위 그림: 고리 둘 + 날
        fill.setColor(0xFFFBF8F1);
        c.drawRect(x - s * 1.6f, y - s * 0.9f, x + s * 1.9f, y + s * 0.9f, fill);
        line.setColor(0xCC5B4B3A);
        line.setStrokeWidth(1.4f * d);
        c.drawCircle(x - s * 0.9f, y - s * 0.38f, s * 0.38f, line);
        c.drawCircle(x - s * 0.9f, y + s * 0.38f, s * 0.38f, line);
        c.drawLine(x - s * 0.55f, y - s * 0.22f, x + s * 1.5f, y + s * 0.35f, line);
        c.drawLine(x - s * 0.55f, y + s * 0.22f, x + s * 1.5f, y - s * 0.35f, line);
    }

    /** 떨어지는 벽지 조각(앞뒤가 뒤집히며 팔랑임), 부스러기, 숫자 */
    private void scraps(Canvas c) {
        for (Fx f : fx) {
            float a = Math.min(1, (f.life - f.t) / 0.8f);
            if (f.kind <= 1) {
                float flip = (float) Math.cos(f.t * (f.kind == 0 ? 3.0 : 7.0) + f.ph);
                c.save();
                c.translate(f.x, f.y);
                c.rotate(f.rot);
                c.scale(Math.max(0.08f, Math.abs(flip)), 1);
                float hw = f.sw / 2, hh = f.sh / 2;
                if (f.kind == 0) {
                    // 찢긴 조각 모양: 모서리를 조금씩 뜯어낸 다각형
                    Random g2 = new Random(f.seed);
                    path.rewind();
                    path.moveTo(-hw + g2.nextFloat() * hw * 0.3f, -hh);
                    path.lineTo(hw * (0.6f + g2.nextFloat() * 0.4f), -hh + g2.nextFloat() * hh * 0.3f);
                    path.lineTo(hw, hh * (0.2f + g2.nextFloat() * 0.6f));
                    path.lineTo(hw * (0.3f + g2.nextFloat() * 0.5f), hh);
                    path.lineTo(-hw, hh - g2.nextFloat() * hh * 0.4f);
                    path.lineTo(-hw + g2.nextFloat() * hw * 0.2f, -hh * 0.1f);
                    path.close();
                    fill.setColor(Poly.alpha(0xFF201008, 0.12f * a));
                    c.save();
                    c.translate(2 * d, 3 * d);
                    c.drawPath(path, fill);
                    c.restore();
                    if (flip >= 0) {
                        BitmapShader s = pat.shader(f.layer);
                        s.setLocalMatrix(null);
                        fill.setColor(0xFF000000); // 셰이더도 칠 색의 알파를 따르므로 불투명하게
        fill.setShader(s);
                        fill.setAlpha((int) (255 * a));
                        c.drawPath(path, fill);
                        fill.setShader(null);
                        fill.setAlpha(255);
                    } else {
                        fill.setColor(Poly.alpha(PAPER_BACK, a));
                        c.drawPath(path, fill);
                    }
                    line.setColor(Poly.alpha(0xFFFFFDF6, 0.9f * a));
                    line.setStrokeWidth(1.3f * d);
                    c.drawPath(path, line);
                } else {
                    fill.setColor(Poly.alpha(flip >= 0 ? Patterns.ink(f.layer) : PAPER_BACK, a));
                    c.drawRect(-hw, -hh, hw, hh, fill);
                }
                c.restore();
            } else if (f.kind == 2) {
                tp.setTextSize(12 * d);
                tp.setColor(Poly.alpha(0xFFFFFDF6, a));
                c.drawText(f.s, f.x + d, f.y + d, tp);
                tp.setColor(Poly.alpha(INK, a));
                c.drawText(f.s, f.x, f.y, tp);
            } else if (f.kind == 3) {
                // 연필로 그린 동그라미가 퍼짐
                float k = f.t / f.life;
                line.setColor(Poly.alpha(INK, 0.6f * (1 - k)));
                line.setStrokeWidth(1.6f * d);
                c.drawCircle(f.x, f.y, (6 + 18 * k) * d, line);
            }
        }
    }

    /** 위쪽 종이 꼬리표: 몇 겹째·무늬 이름·조각·이번 겹 진행(점선이 찢겨 나감) */
    private void topTag(Canvas c) {
        float tw = Math.min(w * 0.78f, 320 * d), th = 50 * d, cx = w / 2f, top = h * 0.075f;
        tag.set(cx - tw / 2, top, cx + tw / 2, top + th);
        fill.setColor(0x2E201008);
        c.drawRoundRect(tag.left + 2 * d, tag.top + 3 * d, tag.right + 2 * d, tag.bottom + 3 * d, 6 * d, 6 * d, fill);
        fill.setColor(PAPER);
        c.drawRoundRect(tag, 6 * d, 6 * d, fill);
        tape(c, tag.left + 10 * d, tag.top + 2 * d, 34 * d, 12 * d, -28, 0xAAF6A6B8);
        tape(c, tag.right - 10 * d, tag.top + 2 * d, 34 * d, 12 * d, 28, 0xAA9FE3CF);
        tp.setTextAlign(Paint.Align.LEFT);
        tp.setTextSize(13 * d);
        tp.setColor(INK);
        c.drawText(Bricks.layerName(g.layer), tag.left + 14 * d, tag.top + 21 * d, tp);
        tp.setTextAlign(Paint.Align.RIGHT);
        tp.setColor(0xFF8A6A4A);
        c.drawText("조각 " + Bricks.fmt(g.scraps), tag.right - 14 * d, tag.top + 21 * d, tp);
        tp.setTextAlign(Paint.Align.CENTER);
        // 진행: 남은 부분은 점선, 찢은 만큼은 실선
        float k = Math.min(1, g.torn / (float) Bricks.quota(g.layer));
        float x0 = tag.left + 14 * d, x1 = tag.right - 14 * d, y = tag.bottom - 14 * d;
        line.setStrokeWidth(2.2f * d);
        line.setColor(Patterns.ink(g.layer));
        c.drawLine(x0, y, x0 + (x1 - x0) * k, y, line);
        line.setStrokeWidth(1.2f * d);
        line.setColor(0x66705A44);
        for (float x = x0 + (x1 - x0) * k; x < x1; x += 6 * d) c.drawLine(x, y, Math.min(x1, x + 3 * d), y, line);
    }

    private void notes(Canvas c) {
        if (bannerT > 0 && banner != null) {
            float a = Math.min(1, Math.min(bannerT / 0.5f, (2.8f - bannerT) / 0.3f));
            note(c, "한 겹 벗겼어요!", banner, band.centerY(), a, -3);
        }
        if (recapT > 0 && recap != null) {
            float a = Math.min(1, recapT / 0.6f);
            note(c, "다녀오셨어요", recap, h * 0.72f, a, 2);
        }
    }

    private void note(Canvas c, String head, String body, float cy, float a, float deg) {
        tp.setTextSize(12.5f * d);
        float tw = Math.min(w * 0.86f, Math.max(tp.measureText(body), tp.measureText(head)) + 36 * d), th = 54 * d;
        c.save();
        c.rotate(deg, w / 2f, cy);
        RectF r = new RectF(w / 2f - tw / 2, cy - th / 2, w / 2f + tw / 2, cy + th / 2);
        fill.setColor(Poly.alpha(0xFF201008, 0.2f * a));
        c.drawRect(r.left + 3 * d, r.top + 4 * d, r.right + 3 * d, r.bottom + 4 * d, fill);
        fill.setColor(Poly.alpha(0xFFFFF7D6, a));
        c.drawRect(r, fill);
        tape(c, w / 2f, r.top, 52 * d, 14 * d, -4, Poly.alpha(0xFFB9A7E8, 0.65f * a));
        tp.setColor(Poly.alpha(0xFF8A6A4A, a));
        tp.setTextSize(11 * d);
        c.drawText(head, w / 2f, cy - 4 * d, tp);
        tp.setColor(Poly.alpha(INK, a));
        tp.setTextSize(12.5f * d);
        c.drawText(body, w / 2f, cy + 15 * d, tp);
        c.restore();
    }

    int scrapsFlying() {
        int n = 0;
        for (Fx f : fx) if (f.kind == 0) n++;
        return n;
    }
}
