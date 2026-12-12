package com.jh.yard;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;

import java.util.ArrayList;
import java.util.Random;

/**
 * 배경화면에 그리는 마당 장면. 그림 파일 없이 네모·동그라미로 그린다(시제품, 픽셀랩 0원).
 * 하늘·해달·구름·시간대는 떠돌이 전사의 WallBack을 그대로 쓴다.
 * 화면 아래쪽(아이콘 줄과 독 사이) 띠에 밭 6칸, 전사, 오리, 고양이를 놓는다.
 * 톡: 빈 칸 → 심기, 익은 칸 → 거두기, 자라는 칸 → 남은 시간, 동물 → 하트, 위쪽 막대 → 앱 화면.
 */
final class YardScene {
    static final int TAP_NONE = 0, TAP_ACT = 1, TAP_MENU = 2;

    final Farm f;
    final WallBack back;
    private final float d;
    int w, h;
    /** 밭 띠 위치(화면 높이 비율): 땅 윗선, 밭 줄 */
    float groundY, rowY, plotW, plotH, plotGap, plotX0;
    /** 테스트용 시계(0이면 실제 시각) */
    long clock;
    boolean locked;
    double anim;
    String recap;
    private double recapT;

    // 캐릭터: 전사(일하러 칸으로 감), 오리(물 주러 칸 사이를 오감), 고양이(익은 칸으로 감)
    float heroX, heroTo, duckX, duckTo, catX, catTo;
    private double heroWork, duckWait, catWait, idleT;
    private int heroFace = 1, duckFace = 1, catFace = -1;
    private final Random rnd = new Random(7);

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), t = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();

    /** 튀어 오르는 글씨·하트·물방울 */
    private static final class Pop { float x, y; String s; int col; double age, life = 1.2; }
    private final ArrayList<Pop> pops = new ArrayList<>();

    YardScene(Farm farm, float density) {
        f = farm;
        d = density;
        back = new WallBack(density);
        back.order = new int[]{0};
        t.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
    }

    long now() { return clock != 0 ? clock : System.currentTimeMillis(); }

    void size(int width, int height) {
        w = width; h = height;
        groundY = h * 0.60f;
        rowY = h * 0.69f;
        plotGap = Math.max(4 * d, w * 0.015f);
        plotW = (w - 2 * w * 0.05f - plotGap * (Farm.PLOTS - 1)) / Farm.PLOTS;
        plotH = h * 0.045f;
        plotX0 = w * 0.05f;
        back.size(w, h, w, groundY, h * 0.10f);
        if (heroX == 0) { heroX = heroTo = w * 0.5f; duckX = duckTo = w * 0.25f; catX = catTo = w * 0.8f; }
    }

    float plotCx(int i) { return plotX0 + i * (plotW + plotGap) + plotW / 2; }

    void showRecap(String s) {
        recap = s;
        recapT = s == null ? 0 : 7;
    }

    /** 움직이는 게 있으면 빨리 그린다 */
    boolean lively() {
        return !pops.isEmpty() || Math.abs(heroX - heroTo) > 1 || Math.abs(duckX - duckTo) > 1 || Math.abs(catX - catTo) > 1 || recapT > 0;
    }

    // ---------- 움직임 ----------
    void step(double dt) {
        anim += dt;
        long now = now();
        if (recapT > 0) recapT -= dt;
        for (int i = pops.size() - 1; i >= 0; i--) {
            Pop q = pops.get(i);
            q.age += dt; q.y -= dt * 30 * d;
            if (q.age > q.life) pops.remove(i);
        }
        // 고양이: 익은 칸이 있으면 그리로 가서 거둔다
        if (f.cat()) {
            int target = -1;
            for (int i = 0; i < Farm.PLOTS; i++) if (f.ripe(i, now)) { target = i; break; }
            if (target >= 0) {
                catTo = plotCx(target);
                if (Math.abs(catX - catTo) < 4 * d) {
                    catWait += dt;
                    if (catWait > 0.8) {
                        catWait = 0;
                        int c = f.harvest(target, now);
                        if (c >= 0) { f.catHarvested++; pop(catTo, rowY - plotH, "+" + Farm.CROP[c], 0xFFFFF3B0); }
                    }
                }
            } else {
                catWait += dt;
                if (catWait > 6) { catWait = 0; catTo = w * (0.1f + rnd.nextFloat() * 0.8f); }
            }
        }
        // 오리: 자라는 칸 사이를 오가며 물을 준다(보이는 연출. 실제 효과는 Farm.growMs가 늘 적용)
        if (f.duck()) {
            duckWait += dt;
            if (Math.abs(duckX - duckTo) < 3 * d && duckWait > 3.5) {
                duckWait = 0;
                int pick = -1;
                for (int k = 0; k < Farm.PLOTS; k++) {
                    int i = (int) ((anim * 7 + k) % Farm.PLOTS);
                    if (f.plot[i] >= 0 && !f.ripe(i, now)) { pick = i; break; }
                }
                duckTo = pick >= 0 ? plotCx(pick) - plotW * 0.3f : w * (0.1f + rnd.nextFloat() * 0.8f);
                if (pick >= 0) for (int k = 0; k < 3; k++) pop(duckTo + (k - 1) * 4 * d, rowY - plotH * 0.6f, "'", 0xFF7FC8F0);
            }
        }
        // 전사: 가끔 빈둥거리다 다른 칸 앞으로 옮긴다
        idleT += dt;
        if (Math.abs(heroX - heroTo) < 2 * d && idleT > 9) { idleT = 0; heroTo = plotCx(rnd.nextInt(Farm.PLOTS)); }
        heroX = move(heroX, heroTo, 40 * d, dt);
        duckX = move(duckX, duckTo, 34 * d, dt);
        catX = move(catX, catTo, 60 * d, dt);
        if (heroWork > 0) heroWork -= dt;
    }

    private float move(float x, float to, float speed, double dt) {
        float dx = to - x, s = (float) (speed * dt);
        return Math.abs(dx) <= s ? to : x + Math.signum(dx) * s;
    }

    private void pop(float x, float y, String s, int col) {
        Pop q = new Pop(); q.x = x; q.y = y; q.s = s; q.col = col;
        pops.add(q);
    }

    // ---------- 톡 ----------
    int tap(float x, float y) {
        if (locked) return TAP_NONE;
        if (y < h * 0.13f && y > h * 0.05f) return TAP_MENU;
        long now = now();
        // 동물
        if (Math.abs(y - (groundY + (rowY - groundY) * 0.35f)) < 30 * d) {
            if (f.duck() && Math.abs(x - duckX) < 22 * d) { pop(duckX, groundY, "♥", 0xFFFF6B8A); return TAP_ACT; }
            if (f.cat() && Math.abs(x - catX) < 22 * d) { pop(catX, groundY, "♥", 0xFFFF6B8A); return TAP_ACT; }
        }
        if (y < groundY - 20 * d || y > rowY + plotH * 1.6f) return TAP_NONE;
        for (int i = 0; i < Farm.PLOTS; i++) {
            float cx = plotCx(i);
            if (Math.abs(x - cx) > plotW / 2 + plotGap / 2) continue;
            heroTo = cx; idleT = 0; heroWork = 0.6;
            float py = rowY - plotH;
            if (f.ripe(i, now)) {
                int c = f.harvest(i, now);
                if (c >= 0) pop(cx, py, "+" + Farm.CROP[c] + "  +" + Farm.XP[c] + "xp", 0xFFFFF3B0);
                else pop(cx, py, "창고가 꽉 찼어요", 0xFFFFC0A0);
            } else if (f.plot[i] >= 0) {
                pop(cx, py, Farm.leftText(f.left(i, now)) + " 남음", 0xFFFFFFFF);
            } else {
                int res = f.plant(i, now);
                if (res == Farm.OK) pop(cx, py, Farm.CROP[f.plot[i]] + " 심음 -" + Farm.SEED[f.plot[i]], 0xFFD8F5C0);
                else if (res == Farm.NO_MONEY) pop(cx, py, "동전이 모자라요", 0xFFFFC0A0);
            }
            return TAP_ACT;
        }
        return TAP_NONE;
    }

    // ---------- 그리기 ----------
    void draw(Canvas c) {
        long now = now();
        back.draw(c, 0, anim, groundY, rowY + plotH, null, anim);
        int tod = back.timeOfDay();
        boolean night = tod == WallBack.NIGHT;
        // 마당 땅: 풀밭 띠와 울타리
        p.setColor(night ? 0xFF2E4A2E : 0xFF7FB25E);
        c.drawRect(0, groundY, w, rowY + plotH * 2.2f, p);
        p.setColor(night ? 0xFF243B25 : 0xFF6A9C4C);
        c.drawRect(0, rowY + plotH * 2.2f - 3 * d, w, rowY + plotH * 2.2f, p);
        fence(c, night);
        cottage(c, night);
        // 밭 6칸
        for (int i = 0; i < Farm.PLOTS; i++) plotDraw(c, i, now, night);
        // 동물·전사 (발이 땅 위 같은 줄)
        float feet = groundY + (rowY - plotH - groundY) * 0.75f;
        if (f.duck()) duck(c, duckX, feet, night);
        if (f.cat()) cat(c, catX, feet, night);
        hero(c, heroX, feet, night);
        // 튀어 오르는 글씨
        t.setTextAlign(Paint.Align.CENTER);
        t.setTextSize(13 * d);
        for (Pop q : pops) {
            int a = (int) (255 * Math.max(0, 1 - q.age / q.life));
            t.setColor(0xFF1F2A20); t.setAlpha(a / 2);
            c.drawText(q.s, q.x + d, q.y + d, t);
            t.setColor(q.col); t.setAlpha(a);
            c.drawText(q.s, q.x, q.y, t);
        }
        t.setAlpha(255);
        if (!locked) pill(c, now);
        if (recapT > 0 && recap != null) recapCard(c);
        else if (locked && recap != null) recapCard(c);
    }

    private void plotDraw(Canvas c, int i, long now, boolean night) {
        float cx = plotCx(i), x0 = cx - plotW / 2, top = rowY - plotH * 0.2f;
        // 흙 두둑
        p.setColor(night ? 0xFF4A3322 : 0xFF8A5A3B);
        r.set(x0, top, x0 + plotW, top + plotH);
        c.drawRoundRect(r, 4 * d, 4 * d, p);
        p.setColor(night ? 0xFF3A271A : 0xFF6E4429);
        for (int k = 1; k < 3; k++) c.drawRect(x0 + 3 * d, top + plotH * k / 3f - d, x0 + plotW - 3 * d, top + plotH * k / 3f + d, p);
        int st = f.stage(i, now);
        if (st < 0) {
            // 빈 칸: 점선 테두리 같은 작은 점
            p.setColor(0x55FFFFFF);
            c.drawCircle(cx, top + plotH / 2, 2.5f * d, p);
            return;
        }
        // 자라는 막대
        if (st < 3) {
            double g = f.growth(i, now);
            p.setColor(0x66000000);
            c.drawRect(x0 + 4 * d, top + plotH + 3 * d, x0 + plotW - 4 * d, top + plotH + 6 * d, p);
            p.setColor(0xFFB8E07A);
            c.drawRect(x0 + 4 * d, top + plotH + 3 * d, x0 + 4 * d + (float) ((plotW - 8 * d) * g), top + plotH + 6 * d, p);
        }
        crop(c, f.plot[i], st, cx, top + plotH * 0.45f, night);
    }

    /** 작물 그림: 단계 0 씨앗, 1 싹, 2 잎, 3 익음 (무·당근·수박) */
    private void crop(Canvas c, int kind, int st, float cx, float base, boolean night) {
        float u = Math.min(plotW / 6.5f, 5f * d);
        int leaf = night ? 0xFF3F7A3A : 0xFF58A84A, leaf2 = night ? 0xFF4E9446 : 0xFF7CC35E;
        float sway = (float) Math.sin(anim * 1.7 + cx) * u * 0.3f;
        if (st == 0) {
            p.setColor(0xFF5A3A22);
            for (int k = -1; k <= 1; k++) c.drawCircle(cx + k * u * 1.6f, base + u, u * 0.5f, p);
            return;
        }
        if (st == 1) {
            p.setColor(leaf);
            c.drawRect(cx - u * 0.3f, base - u * 2, cx + u * 0.3f, base + u * 0.5f, p);
            p.setColor(leaf2);
            c.drawOval(cx - u * 1.6f + sway, base - u * 2.6f, cx, base - u * 1.6f, p);
            c.drawOval(cx, base - u * 2.6f, cx + u * 1.6f + sway, base - u * 1.6f, p);
            return;
        }
        boolean ripe = st == 3;
        if (kind == 2) {
            // 수박: 덩굴 잎, 익으면 줄무늬 공
            p.setColor(leaf);
            c.drawOval(cx - u * 3.4f, base - u * 1.6f, cx - u * 0.6f + sway, base + u * 0.4f, p);
            c.drawOval(cx + u * 0.6f + sway, base - u * 1.8f, cx + u * 3.2f, base + u * 0.2f, p);
            float rr = ripe ? u * 2.3f : u * 1.2f;
            p.setColor(night ? 0xFF2F6A2C : 0xFF3E8C3A);
            c.drawCircle(cx, base - rr * 0.6f, rr, p);
            p.setColor(night ? 0xFF234F22 : 0xFF276B28);
            for (int k = -1; k <= 1; k++) c.drawRect(cx + k * rr * 0.5f - u * 0.18f, base - rr * 1.5f, cx + k * rr * 0.5f + u * 0.18f, base + rr * 0.3f, p);
            p.setColor(0x33FFFFFF);
            c.drawCircle(cx - rr * 0.35f, base - rr, rr * 0.3f, p);
        } else {
            // 무(흰 뿌리)·당근(주황 뿌리): 잎이 무성해지고, 익으면 뿌리 머리가 흙 위로 보인다
            float tall = ripe ? 4.2f : 3f;
            p.setColor(leaf);
            for (int k = -1; k <= 1; k++) {
                float lx = cx + k * u * 1.3f + sway * (k + 2) / 2f;
                c.drawOval(lx - u * 0.7f, base - u * tall, lx + u * 0.7f, base, p);
            }
            p.setColor(leaf2);
            c.drawOval(cx - u * 0.6f + sway, base - u * (tall + 0.8f), cx + u * 0.6f + sway, base - u, p);
            if (ripe) {
                p.setColor(kind == 0 ? 0xFFF4F1E6 : 0xFFF28C2A);
                c.drawOval(cx - u * 1.5f, base - u * 0.4f, cx + u * 1.5f, base + u * 1.8f, p);
                if (kind == 0) { p.setColor(0xFFB8D88A); c.drawOval(cx - u * 1.3f, base - u * 0.4f, cx + u * 1.3f, base + u * 0.4f, p); }
            }
        }
        if (ripe) {
            // 익음 반짝이
            float k = (float) (0.5 + 0.5 * Math.sin(anim * 4 + cx));
            p.setColor(0xFFFFF3B0);
            p.setAlpha((int) (120 + 135 * k));
            float sx = cx + u * 2.4f, sy = base - u * 4.5f, s2 = u * (0.6f + 0.5f * k);
            c.drawRect(sx - s2 * 0.25f, sy - s2, sx + s2 * 0.25f, sy + s2, p);
            c.drawRect(sx - s2, sy - s2 * 0.25f, sx + s2, sy + s2 * 0.25f, p);
            p.setAlpha(255);
        }
    }

    private void fence(Canvas c, boolean night) {
        float y = groundY - 2 * d, hgt = 16 * d;
        p.setColor(night ? 0xFF6E5638 : 0xFFD9B48A);
        c.drawRect(0, y - hgt * 0.7f, w, y - hgt * 0.55f, p);
        c.drawRect(0, y - hgt * 0.3f, w, y - hgt * 0.15f, p);
        p.setColor(night ? 0xFF5A462E : 0xFFC49A6C);
        for (float x = 6 * d; x < w; x += 26 * d) c.drawRect(x, y - hgt, x + 4 * d, y, p);
    }

    private void cottage(Canvas c, boolean night) {
        float u = 3 * d, x = w * 0.80f, y = groundY - 2 * d;
        p.setColor(night ? 0xFF6B4A33 : 0xFFB07A4E);
        c.drawRect(x, y - 14 * u, x + 16 * u, y, p);
        p.setColor(night ? 0xFF5A2A22 : 0xFFC0503A);
        android.graphics.Path roof = new android.graphics.Path();
        roof.moveTo(x - 2 * u, y - 14 * u); roof.lineTo(x + 8 * u, y - 21 * u); roof.lineTo(x + 18 * u, y - 14 * u); roof.close();
        c.drawPath(roof, p);
        p.setColor(night ? 0xFFFFD27A : 0xFF6A8FB0);
        c.drawRect(x + 2.5f * u, y - 10 * u, x + 6.5f * u, y - 6 * u, p);
        p.setColor(night ? 0xFF3A2618 : 0xFF6E4429);
        c.drawRect(x + 10 * u, y - 9 * u, x + 13.5f * u, y, p);
        if (night) {
            // 창 불빛
            p.setColor(0x44FFD27A);
            c.drawCircle(x + 4.5f * u, y - 8 * u, 7 * u, p);
        }
    }

    /** 은퇴한 전사: 밀짚모자·파란 옷·물뿌리개. 밤엔 졸고 있다 */
    private void hero(Canvas c, float x, float feet, boolean night) {
        float u = 2.6f * d;
        boolean walking = Math.abs(heroX - heroTo) > 2 * d;
        if (walking) heroFace = heroTo > heroX ? 1 : -1;
        float bob = walking ? (float) Math.abs(Math.sin(anim * 9)) * u : 0;
        float lx = walking ? (float) Math.sin(anim * 9) * u * 1.2f : 0;
        p.setColor(0xFF3B3B52);
        c.drawRect(x - 3 * u + lx, feet - 6 * u, x - u + lx, feet, p);
        c.drawRect(x + u - lx, feet - 6 * u, x + 3 * u - lx, feet, p);
        p.setColor(0xFF4A7BB8);
        c.drawRect(x - 3.5f * u, feet - 13 * u - bob, x + 3.5f * u, feet - 6 * u - bob, p);
        p.setColor(0xFFF1C9A0);
        c.drawRect(x - 3 * u, feet - 18.5f * u - bob, x + 3 * u, feet - 13 * u - bob, p);
        p.setColor(0xFF1F2A20);
        if (night) c.drawRect(x + heroFace * u - u * 0.8f, feet - 16 * u - bob, x + heroFace * u + u * 0.8f, feet - 15.6f * u - bob, p);
        else c.drawRect(x + heroFace * 1.2f * u - u * 0.4f, feet - 16.5f * u - bob, x + heroFace * 1.2f * u + u * 0.4f, feet - 15.6f * u - bob, p);
        // 밀짚모자
        p.setColor(0xFFE8C66A);
        c.drawRect(x - 5 * u, feet - 19 * u - bob, x + 5 * u, feet - 18 * u - bob, p);
        c.drawRect(x - 3 * u, feet - 21.5f * u - bob, x + 3 * u, feet - 19 * u - bob, p);
        p.setColor(0xFFC0503A);
        c.drawRect(x - 3 * u, feet - 19.6f * u - bob, x + 3 * u, feet - 19 * u - bob, p);
        // 물뿌리개(일할 때 기울임)
        float wx = x + heroFace * 5.5f * u, wy = feet - 10 * u - bob;
        p.setColor(0xFF9AA7B4);
        c.drawRect(wx - 2 * u, wy - 2 * u, wx + 2 * u, wy + 2 * u, p);
        float tip = heroWork > 0 ? 3.5f : 2.5f;
        c.drawRect(Math.min(wx, wx + heroFace * tip * u), wy - (heroWork > 0 ? 0 : u), Math.max(wx, wx + heroFace * tip * u), wy + 0.6f * u, p);
        if (heroWork > 0) {
            p.setColor(0xFF7FC8F0);
            for (int k = 0; k < 3; k++) c.drawRect(wx + heroFace * (4 + k) * u, wy + (2 + k * 1.5f) * u, wx + heroFace * (4 + k) * u + u * 0.7f, wy + (3 + k * 1.5f) * u, p);
        }
        if (night) {
            t.setTextAlign(Paint.Align.LEFT); t.setTextSize(11 * d); t.setColor(0xFFDDE6FF);
            float zz = (float) ((anim * 0.6) % 1);
            t.setAlpha((int) (255 * (1 - zz)));
            c.drawText("z", x + 4 * u, feet - (21 + zz * 6) * u, t);
            t.setAlpha(255);
        }
    }

    private void duck(Canvas c, float x, float feet, boolean night) {
        float u = 2.2f * d;
        if (Math.abs(duckX - duckTo) > 2 * d) duckFace = duckTo > duckX ? 1 : -1;
        float wob = (float) Math.sin(anim * 8) * (Math.abs(duckX - duckTo) > 2 * d ? u * 0.6f : 0);
        p.setColor(night ? 0xFFC8C8C0 : 0xFFF4F4F0);
        c.drawOval(x - 4 * u, feet - 5 * u + wob, x + 3 * u, feet - u + wob, p);
        c.drawRect(x + duckFace * 1.5f * u - 1.5f * u, feet - 9 * u + wob, x + duckFace * 1.5f * u + 1.5f * u, feet - 4.5f * u + wob, p);
        p.setColor(0xFFF2A33A);
        float bx = x + duckFace * 3 * u;
        c.drawRect(Math.min(bx, bx + duckFace * 2 * u), feet - 7.5f * u + wob, Math.max(bx, bx + duckFace * 2 * u), feet - 6.3f * u + wob, p);
        c.drawRect(x - 2 * u, feet - u, x - u, feet, p);
        c.drawRect(x + 0.5f * u, feet - u, x + 1.5f * u, feet, p);
        p.setColor(0xFF1F2A20);
        c.drawRect(x + duckFace * 2 * u - 0.4f * u, feet - 8 * u + wob, x + duckFace * 2 * u + 0.4f * u, feet - 7.2f * u + wob, p);
    }

    private void cat(Canvas c, float x, float feet, boolean night) {
        float u = 2.2f * d;
        if (Math.abs(catX - catTo) > 2 * d) catFace = catTo > catX ? 1 : -1;
        boolean walk = Math.abs(catX - catTo) > 2 * d;
        int fur = night ? 0xFFB07840 : 0xFFE89A4F;
        p.setColor(fur);
        c.drawRect(x - 4 * u, feet - 5 * u, x + 4 * u, feet - 1.5f * u, p);
        float hx = x + catFace * 4 * u;
        c.drawRect(hx - 2.5f * u, feet - 8 * u, hx + 2.5f * u, feet - 3.5f * u, p);
        c.drawRect(hx - 2.5f * u, feet - 9.5f * u, hx - 1.3f * u, feet - 8 * u, p);
        c.drawRect(hx + 1.3f * u, feet - 9.5f * u, hx + 2.5f * u, feet - 8 * u, p);
        float leg = walk ? (float) Math.sin(anim * 12) * u : 0;
        c.drawRect(x - 3.5f * u + leg, feet - 1.5f * u, x - 2.3f * u + leg, feet, p);
        c.drawRect(x + 2.3f * u - leg, feet - 1.5f * u, x + 3.5f * u - leg, feet, p);
        float tx = x - catFace * 4 * u, tw = (float) Math.sin(anim * 3) * u;
        c.drawRect(Math.min(tx, tx - catFace * 1.2f * u), feet - 8 * u + tw, Math.max(tx, tx - catFace * 1.2f * u), feet - 4 * u, p);
        p.setColor(0xFF1F2A20);
        if (night && !walk) c.drawRect(hx + catFace * 0.8f * u - 0.8f * u, feet - 6.2f * u, hx + catFace * 0.8f * u + 0.8f * u, feet - 5.8f * u, p);
        else c.drawRect(hx + catFace * u - 0.4f * u, feet - 6.8f * u, hx + catFace * u + 0.4f * u, feet - 6 * u, p);
    }

    private void pill(Canvas c, long now) {
        String s = f.status(now);
        t.setTextAlign(Paint.Align.LEFT);
        t.setTextSize(13.5f * d);
        float tw = t.measureText(s), pad = 14 * d, ph = 32 * d;
        String left = "Lv" + f.level() + "  ◎" + f.coins;
        float lw = t.measureText(left);
        float total = lw + tw + pad * 3;
        float x0 = (w - total) / 2, y0 = h * 0.07f;
        p.setColor(0xE62F5D3A);
        r.set(x0, y0, x0 + total, y0 + ph);
        c.drawRoundRect(r, ph / 2, ph / 2, p);
        t.setColor(0xFFF6E3A1);
        c.drawText(left, x0 + pad, y0 + ph * 0.66f, t);
        t.setColor(0xFFFFFFFF);
        c.drawText(s, x0 + pad * 2 + lw, y0 + ph * 0.66f, t);
    }

    private void recapCard(Canvas c) {
        t.setTextAlign(Paint.Align.CENTER);
        t.setTextSize(14 * d);
        float tw = Math.min(w * 0.9f, t.measureText(recap) + 32 * d), ph = 40 * d;
        float x0 = (w - tw) / 2, y0 = h * 0.15f;
        float a = (float) Math.min(1, recapT > 0 ? recapT : 1);
        p.setColor(0xF6E3A1 | ((int) (240 * a) << 24));
        r.set(x0, y0, x0 + tw, y0 + ph);
        c.drawRoundRect(r, 12 * d, 12 * d, p);
        t.setColor(0xFF2A2A14);
        t.setAlpha((int) (255 * a));
        String s = recap;
        while (t.measureText(s) > tw - 20 * d && s.length() > 4) s = s.substring(0, s.length() - 2);
        if (!s.equals(recap)) s = s + "…";
        c.drawText(s, w / 2f, y0 + ph * 0.64f, t);
        t.setAlpha(255);
    }
}
