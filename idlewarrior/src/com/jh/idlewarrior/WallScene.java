package com.jh.idlewarrior;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

import java.io.File;
import java.util.Random;

/**
 * 라이브 배경화면판의 화면 한 장: 배경(고른 사진이나 기본 들판) 위에서 전사가 돌아다니며 싸운다.
 * 아이콘 위치를 알 수 없으므로 몬스터는 배경에 그린 '균열' 자리와 화면 가장자리에서 튀어나온다.
 * 홈 화면 페이지를 넘기면(xOffset) 카메라가 옆으로 움직여 전장이 옆으로 이어지고, 먼 산·언덕은 더 느리게 밀린다.
 * 그림 그리기와 터치 판정만 하고, 매 프레임 호출·저장·화면 켜짐 처리는 WarriorWall이 한다. (테스트에서 그대로 그릴 수 있게 분리)
 */
final class WallScene {
    static final String PHOTO = "wall_photo.jpg";
    /** 톡 결과 */
    static final int TAP_NONE = 0, TAP_HIT = 1, TAP_EVENT = 2, TAP_MENU = 3, TAP_MOVE = 4;

    final Context ctx;
    final GameState s;
    final BattleView battle, pill;
    final FieldView field;
    final float d;

    int w, h;
    /** 장면 1단위의 픽셀 수, 전장 전체 너비(화면보다 넓을 수 있다), 지금 페이지 위치(0~1) */
    float su = 1, worldW, xOff = 0.5f;
    /** 런처가 페이지 넘김을 알려 주는지 (안 알려 주면 전장을 화면 너비로 둔다) */
    boolean paged;
    /** 전사 발 위치 (전장 좌표) */
    float spX, spY;
    private float goX, goY, runT;
    private boolean roaming, tapGoal;
    private float tapGoX, tapGoY;
    /** 몬스터가 튀어나오는 균열 자리 (전장 비율) */
    float[] spots;
    private boolean photoTried;
    final WallBack back;
    /** 흐르는 시간(초): 구름·새·물결 */
    double anim;
    /** 홈 화면 페이지 수 */
    int pages = 1;
    /** 잠금화면에 보이는 중 (상태 막대·지역 이름을 숨기고 톡을 받지 않는다) */
    boolean locked;
    private final java.util.ArrayList<float[]> rip = new java.util.ArrayList<>();
    private int lastRegion = -99;
    private float firstOff = -1;
    private boolean offMoved;
    /** 런처가 페이지 위치를 안 알려 줄 때: 넘기는 손짓으로 센 페이지와, 거기로 서서히 바뀌는 지역 */
    int vPage;
    float regionNow;

    /** 홈 화면을 옆으로 넘기는 손짓 (dir +1 다음 쪽, -1 앞쪽). 런처가 페이지 위치를 알려 주면 쓰지 않는다. */
    void swipe(int dir) {
        if (paged) return;
        vPage += dir;
    }
    private double regionAt = -9;
    private final Random rnd = new Random();
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), q = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private float pillX, pillY, pillU;
    /** 전장 높이: 0 위쪽, 1 가운데(기본, 장면이 화면 한가운데에 오게), 2 아래쪽. 앱에서 고른다 */
    int band = 1;
    static final String[] BAND_NAME = {"위쪽", "가운데", "아래쪽"};
    private static final float[] BAND_LO = {0.27f, 0.52f, 0.66f}, BAND_HI = {0.40f, 0.62f, 0.86f}, HORIZON = {0.20f, 0.36f, 0.46f};
    float lo() { return h * BAND_LO[band]; }
    float hi() { return h * BAND_HI[band]; }
    private float hz() { return h * HORIZON[band]; }

    /** 전장 높이를 바꾼다 (전사를 새 높이로 옮기고 균열·언덕을 다시 놓는다) */
    void setBand(int b) {
        b = Math.max(0, Math.min(2, b));
        if (b == band) return;
        band = b;
        if (w > 0) { spY = (lo() + hi()) / 2; world(); clampSpot(); roaming = false; }
    }

    WallScene(Context c, GameState state) {
        ctx = c;
        s = state;
        d = c.getResources().getDisplayMetrics().density;
        battle = new BattleView(c);
        battle.state = s;
        pill = new BattleView(c);
        pill.state = s;
        pill.pill = true;
        field = new FieldView(c);
        field.state = s;
        field.battle = battle;
        field.scene = true;
        field.darkWall = true;
        back = new WallBack(d);
    }

    /** 화면 크기가 정해지거나 바뀌었을 때 */
    void size(int width, int height) {
        boolean first = w == 0;
        w = width; h = height;
        su = Math.min(w * 0.62f / BattleView.W, h * 0.30f / BattleView.H);
        lay(battle, Math.round(BattleView.W * su), Math.round(BattleView.H * su));
        lay(field, w, h);
        pillU = Math.min(w * 0.62f / BattleView.PILL_W, 1.5f * d);
        lay(pill, Math.round(BattleView.PILL_W * pillU), Math.round(BattleView.PILL_H * pillU));
        pillX = (w - BattleView.PILL_W * pillU) / 2;
        pillY = Math.max(h * 0.045f, 30 * d);
        world();
        if (first) { spX = worldW / 2; spY = (lo() + hi()) / 2; }
        clampSpot();
        photoTried = false;
    }

    /** 홈 화면 페이지 위치. step이 0이거나 1이면 페이지가 하나뿐이다. */
    void offsets(float x, float step) {
        xOff = Math.max(0, Math.min(1, x));
        // 페이지 위치가 실제로 바뀌는 걸 본 뒤에만 믿는다 (삼성 홈 화면처럼 늘 같은 값을 주는 런처가 있다)
        if (firstOff < 0) firstOff = xOff;
        else if (Math.abs(xOff - firstOff) > 0.01f) offMoved = true;
        boolean pg = step > 0 && step < 1 && offMoved;
        int n = pg ? Math.round(1 / step) + 1 : 1;
        if (pg != paged || n != pages) { paged = pg; pages = n; world(); clampSpot(); }
    }

    private void world() {
        float old = worldW;
        worldW = paged ? w * 1.7f : w;
        if (old > 0 && old != worldW) spX = spX / old * worldW;
        // 균열 자리: 전장을 가로질러 고르게, 땅 높이 안에서
        int n = paged ? 7 : 4;
        spots = new float[n * 2];
        Random sr = new Random(42);
        for (int i = 0; i < n; i++) {
            spots[i * 2] = (i + 0.3f + sr.nextFloat() * 0.4f) / n;
            spots[i * 2 + 1] = BAND_LO[band] + 0.01f + sr.nextFloat() * (BAND_HI[band] - BAND_LO[band]);
        }
        if (w > 0) back.size(w, h, worldW, hz(), pillY + BattleView.PILL_H * pillU);
    }

    float camX() { return xOff * (worldW - w); }

    /** 사진을 바꿨으면 다시 읽는다 */
    void photoChanged() { photoTried = false; }

    // ---------- 매 프레임 ----------

    /** 게임을 dt초 진행하고 전사를 옮긴다. */
    void step(double dt) {
        s.fieldLive = true;
        s.fieldPts = spots;
        s.fieldIds = null;
        s.spread = 1;   // 화면이 넓으니 한 줄이 아니라 위아래로 흩어져 싸운다
        anim += dt;
        // 손짓으로 센 페이지 쪽으로 지역이 0.4초쯤에 걸쳐 섞이며 바뀐다
        float gap = vPage - regionNow, st = (float) dt * 2.5f;
        regionNow = Math.abs(gap) <= st ? vPage : regionNow + Math.signum(gap) * st;
        s.update(dt);
        s.touch(System.currentTimeMillis());
        roam((float) dt);
        layout();
    }

    /** 무엇이 움직이는 중인지 (아니면 느리게 그려도 된다) */
    boolean lively() {
        return FieldView.busy(s) || s.travel || !s.mons.isEmpty() || !s.fxs.isEmpty() || !s.corpses.isEmpty() || !s.pops.isEmpty()
                || s.time - s.atkAnim < 1 || s.ev != null || s.dead || s.recapOn() || !rip.isEmpty() || s.tapComboOn() || !heartList.isEmpty();
    }

    void layout() {
        float cx = camX();
        field.unit = su;
        field.scrW = worldW; field.scrH = h; field.offX = cx; field.offY = 0;
        field.winX = spX - cx - GameState.WX * su;
        field.winY = spY - GameState.GROUND * su;
        s.sceneTop = -(spY - GameState.GROUND * su) / su;
    }

    private void clampSpot() {
        if (w == 0) return;
        spX = Math.max(70 * su, Math.min(worldW - 70 * su, spX));
        spY = Math.max(lo(), Math.min(hi(), spY));
    }

    /** 전사가 자리를 옮기려 하면 새 자리로 달려간다. 화면 밖에 있으면 지금 보는 화면 쪽으로 잘 돌아온다. */
    private void roam(float dt) {
        if (!s.travel) { roaming = false; return; }
        if (!roaming) {
            if (tapGoal) { goX = tapGoX; goY = tapGoY; tapGoal = false; }
            else {
                float cx = camX();
                boolean seen = spX > cx && spX < cx + w;
                for (int i = 0; i < 10; i++) {
                    goX = !seen || rnd.nextFloat() < 0.6f ? cx + w * (0.15f + rnd.nextFloat() * 0.7f) : rnd.nextFloat() * worldW;
                    goY = lo() + rnd.nextFloat() * (hi() - lo());
                    if (Math.hypot(goX - spX, goY - spY) > w * 0.22f) break;
                }
            }
            goX = Math.max(70 * su, Math.min(worldW - 70 * su, goX));
            goY = Math.max(lo(), Math.min(hi(), goY));
            roaming = true;
            runT = 0;
        }
        runT += dt;
        float dx = goX - spX, dy = goY - spY;
        float dist = (float) Math.hypot(dx, dy), step = 230 * d * dt * Math.min(1, 0.35f + runT / 0.3f * 0.65f);
        if (Math.abs(dx) > 2) s.face = dx > 0 ? 1 : -1;
        if (dist <= step) {
            spX = goX; spY = goY;
            roaming = false;
            s.endTravel();
        } else {
            spX += dx / dist * step; spY += dy / dist * step;
        }
    }

    // ---------- 터치 ----------

    /**
     * 빈 곳을 톡 쳤을 때 (화면 좌표). 상태 막대를 치면 메뉴, 깜짝 이벤트를 맞히면 보상,
     * 몬스터 가까이면 칼바람 베기, 싸우는 몬스터가 없으면 전사가 그쪽으로 달려간다.
     */
    int tap(float x, float y) {
        if (!locked && x >= pillX && x <= pillX + BattleView.PILL_W * pillU && y >= pillY - 8 * d && y <= pillY + BattleView.PILL_H * pillU + 8 * d) {
            GameState.Ev ev = s.ev;
            if (ev != null && x > pillX + (BattleView.PILL_W - 34) * pillU && s.tap(ev.x, ev.y)) return TAP_EVENT;
            return TAP_MENU;
        }
        if (locked) return TAP_NONE;
        float sx = (x + camX() - (spX - GameState.WX * su)) / su, sy = (y - (spY - GameState.GROUND * su)) / su;
        if (s.tap(sx, sy)) { rip.add(new float[]{x + camX(), y, (float) anim, 1}); return TAP_EVENT; }
        // 별똥별에 소원 빌기
        if (starHit(x, y)) { s.wish(); starAt = -99; hearts(x, y, 0xFFFFF1A8, 5); return TAP_EVENT; }
        // 동물 손님 쓰다듬기
        for (Critter k : critters) if (Math.hypot(x - (k.x - camX()), y - (k.y - 12 * d)) < 30 * d && anim - k.pettedAt > 0.8) {
            k.pettedAt = anim; k.hop = anim;
            s.petCritter();
            hearts(x, y - 10 * d, 0xFFFF7A9C, 3);
            return TAP_EVENT;
        }
        // 전사 쓰다듬기
        if (!s.heroAway() && Math.abs(sx - GameState.WX) < 16 && sy > GameState.GROUND - 52 + s.heroDy && sy < GameState.GROUND + 6 + s.heroDy && s.petHero()) {
            hearts(x, y - 20 * d, 0xFFFF7A9C, 4);
            return TAP_EVENT;
        }
        boolean hit = s.tapStrike(sx, sy);
        rip.add(new float[]{x + camX(), y, (float) anim, hit ? 1 : 0});
        if (rip.size() > 8) rip.remove(0);
        if (hit) return TAP_HIT;
        if (s.mons.isEmpty() && s.duel == null && !s.dead && !s.travel && y > lo() - 40 * d && y < hi() + 60 * d) {
            tapGoX = x + camX(); tapGoY = y; tapGoal = true;
            s.travelWanted = true;
            return TAP_MOVE;
        }
        return TAP_NONE;
    }

    // ---------- 그리기 ----------

    void draw(Canvas c) {
        float cx = camX();
        if (!photoTried) loadPhoto();
        // 톡 베기·강타 때 배경까지 살짝 흔들린다
        float sh = (float) Math.max(0, 1 - (s.time - s.shakeAt) / 0.18) * 3 * d;
        c.save();
        if (sh > 0) c.translate((float) Math.sin(anim * 90) * sh, (float) Math.cos(anim * 70) * sh * 0.6f);
        back.region = region();
        back.draw(c, cx, anim, lo(), hi(), spots, s.time);
        if (back.timeOfDay() == WallBack.NIGHT && !back.hasPhoto() && !back.lite) shootingStar(c);
        c.restore();
        critters(c, cx);
        if (s.camping) tent(c, cx);
        field.tint = back.tint();
        field.onDraw(c);
        ripples(c, cx);
        floatHearts(c);
        if (s.camping) zzz(c, cx);
        pointer(c, cx);
        if (!locked) {
            c.save();
            c.translate(pillX, pillY);
            pill.draw(c);
            c.restore();
            regionBanner(c);
            comboBadge(c);
            coach(c);
        }
        // 테마 수집: 한 번 보인 테마를 적어 둔다 (서비스가 저장)
        int bit = 1 << back.themeNow();
        if ((themesSeen & bit) == 0) { themesSeen |= bit; dirty = true; }
    }

    // ---------- 힐링: 동물 손님·하트·별똥별·밤 쉼터 ----------

    /** 들판을 어슬렁거리는 동물 손님. 톡 쓰다듬으면 하트가 퐁퐁 */
    static final class Critter { float x, y, gx, gy; double pettedAt = -9, hop = -9, restUntil; int key; android.graphics.Bitmap img; boolean right; }
    final java.util.ArrayList<Critter> critters = new java.util.ArrayList<>();
    private final java.util.ArrayList<float[]> heartList = new java.util.ArrayList<>();
    private double starAt = -99, nextStar = 6;
    private float starX0, starY0, starX1, starY1;

    private void hearts(float x, float y, int col, int n) {
        for (int i = 0; i < n; i++) heartList.add(new float[]{x + (i - n / 2f) * 9 * d, y, (float) anim + i * 0.06f, col, (rnd.nextFloat() - 0.5f) * 14 * d});
        while (heartList.size() > 24) heartList.remove(0);
    }

    private void floatHearts(Canvas c) {
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        for (int i = heartList.size() - 1; i >= 0; i--) {
            float[] hh = heartList.get(i);
            float k = (float) ((anim - hh[2]) / 1.1);
            if (k >= 1) { heartList.remove(i); continue; }
            if (k < 0) continue;
            p.setTextSize((12 + 6 * (float) Math.sin(Math.min(1, k * 3) * Math.PI / 2)) * d);
            p.setColor(WallBack.alpha((int) hh[3], Math.round(255 * (1 - k))));
            String sym = (int) hh[3] == 0xFFFFF1A8 ? "☆" : "♥";
            c.drawText(sym, hh[0] + hh[4] * k, hh[1] - 50 * d * k, p);
        }
        p.setTypeface(null);
    }

    /** 동물 손님 둘: 모은 펫 그림 가운데서 골라 전장 언저리를 천천히 오간다 */
    private void critters(Canvas c, float cx) {
        if (critters.isEmpty() && w > 0) {
            for (int i = 0; i < 2; i++) {
                Critter k = new Critter();
                k.key = (i * 7 + 3) % GameState.PET.length;
                int id = ctx.getResources().getIdentifier((s.pixel ? "px_p_" : "p_") + k.key, "drawable", ctx.getPackageName());
                if (id == 0) id = ctx.getResources().getIdentifier("p_" + k.key, "drawable", ctx.getPackageName());
                if (id != 0) k.img = BitmapFactory.decodeResource(ctx.getResources(), id);
                k.x = k.gx = cx + w * (i == 0 ? 0.18f : 0.82f);
                k.y = k.gy = hi() + 40 * d + i * 20 * d;
                critters.add(k);
            }
        }
        Paint bp = new Paint(Paint.FILTER_BITMAP_FLAG);
        bp.setFilterBitmap(!s.pixel);
        for (Critter k : critters) {
            if (k.img == null) continue;
            // 가끔 새 자리로 아장아장, 아니면 쉰다
            if (anim > k.restUntil && Math.hypot(k.gx - k.x, k.gy - k.y) < 2) {
                k.gx = cx + w * (0.08f + rnd.nextFloat() * 0.84f);
                k.gy = Math.min(h - 70 * d, hi() + (20 + rnd.nextFloat() * 90) * d);
                k.restUntil = anim + 3 + rnd.nextFloat() * 5;
            }
            float dx = k.gx - k.x, dy = k.gy - k.y, dist = (float) Math.hypot(dx, dy);
            boolean walking = dist > 2 && anim > k.restUntil - 3;
            if (walking) { float st = Math.min(dist, 0.6f * d); k.x += dx / dist * st; k.y += dy / dist * st; k.right = dx > 0; }
            float sx = k.x - cx;
            if (sx < -40 * d || sx > w + 40 * d) continue;
            float sz = 30 * d, jump = (float) Math.max(0, Math.sin(Math.min(1, (anim - k.hop) / 0.4) * Math.PI)) * 10 * d;
            float bob = walking ? (float) Math.abs(Math.sin(anim * 9 + k.key)) * 2 * d : 0;
            p.setColor(0x33000000);
            c.drawOval(sx - sz * 0.35f, k.y - 3 * d, sx + sz * 0.35f, k.y + 3 * d, p);
            c.save();
            if (k.right) c.scale(-1, 1, sx, 0);
            r.set(sx - sz / 2, k.y - sz - bob - jump, sx + sz / 2, k.y - bob - jump);
            c.drawBitmap(k.img, null, r, bp);
            c.restore();
        }
    }

    /** 밤하늘에 가끔 별똥별: 지나가는 동안 톡 치면 소원 */
    private void shootingStar(Canvas c) {
        if (anim > nextStar && anim - starAt > 1.4) {
            starAt = anim; nextStar = anim + 25 + rnd.nextFloat() * 30;
            starX0 = w * (0.2f + rnd.nextFloat() * 0.6f); starY0 = pillY + 60 * d + rnd.nextFloat() * h * 0.08f;
            starX1 = starX0 - w * 0.35f; starY1 = starY0 + h * 0.12f;
        }
        float k = (float) ((anim - starAt) / 1.2);
        if (k < 0 || k > 1) return;
        float hx = starX0 + (starX1 - starX0) * k, hy = starY0 + (starY1 - starY0) * k;
        float tx = starX0 + (starX1 - starX0) * Math.max(0, k - 0.25f), ty = starY0 + (starY1 - starY0) * Math.max(0, k - 0.25f);
        p.setShader(new android.graphics.LinearGradient(tx, ty, hx, hy, 0x00FFFFFF, 0xEEFFF8D0, android.graphics.Shader.TileMode.CLAMP));
        p.setStrokeWidth(2.4f * d); p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND);
        c.drawLine(tx, ty, hx, hy, p);
        p.setShader(null); p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFFFDE8);
        c.drawCircle(hx, hy, 2.6f * d, p);
    }

    private boolean starHit(float x, float y) {
        float k = (float) ((anim - starAt) / 1.2);
        if (k < 0 || k > 1.15f) return false;
        float hx = starX0 + (starX1 - starX0) * Math.min(1, k), hy = starY0 + (starY1 - starY0) * Math.min(1, k);
        return Math.hypot(x - hx, y - hy) < 60 * d;
    }

    /** 밤 쉼터: 전사 뒤에 작은 천막 */
    private void tent(Canvas c, float cx) {
        float x = spX - cx - s.face * 58 * su, y = spY + s.heroDy * su, tw = 34 * su, th = 28 * su;
        Path tp = new Path();
        tp.moveTo(x, y - th); tp.lineTo(x - tw / 2, y); tp.lineTo(x + tw / 2, y); tp.close();
        p.setColor(0xFF8A5A3A); c.drawPath(tp, p);
        tp.reset(); tp.moveTo(x, y - th); tp.lineTo(x - tw * 0.12f, y); tp.lineTo(x + tw * 0.12f, y); tp.close();
        p.setColor(0xFF3A2414); c.drawPath(tp, p);
        p.setColor(0x66FFB74D); c.drawCircle(x, y - th * 0.3f, tw * 0.12f, p);
    }

    /** 밤 쉼터: 일행이 꾸벅꾸벅 Zzz */
    private void zzz(Canvas c, float cx) {
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        for (int i = 0; i < 3; i++) {
            float k = (float) ((anim * 0.5 + i / 3.0) % 1);
            p.setTextSize((9 + 7 * k) * d);
            p.setColor(WallBack.alpha(0xFFE8ECFF, Math.round(220 * (1 - k))));
            c.drawText("z", spX - cx + (6 + k * 14) * d, spY + (s.heroDy - 62) * su - k * 30 * d, p);
        }
        p.setTypeface(null);
    }

    // ---------- 처음 하는 사람 안내 (3단계) ----------

    /** 안내 단계: 0 톡 베기, 1 메뉴 열기, 2 환생·페이지 넘기기 소개, 3 끝. themesSeen은 본 테마(비트). dirty면 서비스가 저장한다 */
    int tut = 3, themesSeen = 1;
    boolean dirty;
    private double tutAt = -1;

    /** 메뉴를 열었다 (안내 2단계를 넘긴다) */
    void menuOpened() { if (tut == 1) { tut = 2; tutAt = anim; dirty = true; } }

    private void coach(Canvas c) {
        if (tut >= 3) return;
        if (tut == 0 && s.tapHits >= 3) { tut = 1; dirty = true; }
        if (tut == 2) { if (tutAt < 0) tutAt = anim; if (anim - tutAt > 9) { tut = 3; dirty = true; return; } }
        String[] msg = {"👆 몬스터를 톡! 쳐서 베어 보세요  (" + Math.min(3, s.tapHits) + "/3)", "👆 맨 위 나무 막대를 누르면 훈련·장비 메뉴가 열려요",
                "👉 홈 화면을 옆으로 넘기면 다른 지역이 나와요. 스테이지 30부터는 환생으로 영구히 강해져요!"};
        String m = msg[tut];
        p.setTypeface(s.pixel ? Game.pixelFont(ctx, true) : android.graphics.Typeface.DEFAULT_BOLD);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(13 * d);
        float maxW = w - 40 * d;
        // 길면 두 줄로
        String l1 = m, l2 = null;
        if (p.measureText(m) > maxW) {
            int cut = m.lastIndexOf(' ', m.length() / 2 + 6);
            if (cut > 0) { l1 = m.substring(0, cut); l2 = m.substring(cut + 1); }
        }
        float bw = Math.min(maxW, Math.max(p.measureText(l1), l2 == null ? 0 : p.measureText(l2)) + 28 * d), bh = (l2 == null ? 34 : 54) * d;
        float y = Math.min(h - bh - 90 * d, spY + 70 * su);
        float bob = (float) Math.sin(anim * 3) * 2 * d;
        RectF box = new RectF((w - bw) / 2, y + bob, (w + bw) / 2, y + bh + bob);
        p.setColor(0xF0F2E2BC);
        c.drawRoundRect(box, 10 * d, 10 * d, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2 * d); p.setColor(0xFF8A5A2A);
        c.drawRoundRect(box, 10 * d, 10 * d, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF3A2414);
        c.drawText(l1, w / 2f, box.top + 22 * d, p);
        if (l2 != null) c.drawText(l2, w / 2f, box.top + 42 * d, p);
        p.setTypeface(null);
    }

    /** 지금 보는 페이지의 지역 (페이지 사이면 소수점) */
    float region() { return back.hasPhoto() ? 0 : paged ? xOff * (pages - 1) : regionNow; }

    private void loadPhoto() {
        photoTried = true;
        back.setPhoto(null);
        File f = new File(ctx.getFilesDir(), PHOTO);
        if (!f.exists() || w == 0) return;
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getPath(), o);
        if (o.outWidth <= 0) return;
        int sample = 1;
        while (o.outHeight / (sample * 2) >= h && o.outWidth / (sample * 2) >= w) sample *= 2;
        o = new BitmapFactory.Options();
        o.inSampleSize = sample;
        Bitmap b = BitmapFactory.decodeFile(f.getPath(), o);
        if (b == null) return;
        // 화면 높이에 맞추고, 페이지를 넘길 때 조금 밀리도록 화면보다 넓게 자른다
        float wantW = paged ? w * 1.25f : w;
        float k = Math.max(h / (float) b.getHeight(), wantW / b.getWidth());
        int bw = Math.round(b.getWidth() * k), bh = Math.round(b.getHeight() * k);
        Bitmap sc = Bitmap.createScaledBitmap(b, bw, bh, true);
        if (sc != b) b.recycle();
        back.setPhoto(sc);
    }

    /** 톡 친 자리에 퍼지는 물결 (맞혔으면 금빛으로 크게) */
    private void ripples(Canvas c, float cx) {
        p.setStyle(Paint.Style.STROKE);
        for (int i = rip.size() - 1; i >= 0; i--) {
            float[] r0 = rip.get(i);
            float k = (float) ((anim - r0[2]) / 0.4);
            if (k >= 1) { rip.remove(i); continue; }
            boolean hit = r0[3] > 0;
            float rad = (hit ? 10 + 34 * k : 6 + 22 * k) * d;
            p.setStrokeWidth((hit ? 3.2f : 2f) * d * (1 - k));
            p.setColor(WallBack.alpha(hit ? 0xFFFFE070 : 0xFFFFFFFF, Math.round(220 * (1 - k))));
            c.drawCircle(r0[0] - cx, r0[1], rad, p);
        }
        p.setStyle(Paint.Style.FILL);
    }

    /** 페이지를 넘겨 다른 지역에 들어서면 지역 이름을 잠깐 띄운다 */
    private void regionBanner(Canvas c) {
        int ri = Math.round(region());
        if (ri != lastRegion) { if (lastRegion != -99) regionAt = anim; lastRegion = ri; }
        float k = (float) ((anim - regionAt) / 1.8);
        if (k < 0 || k >= 1) return;
        float al = k < 0.15f ? k / 0.15f : k > 0.7f ? (1 - k) / 0.3f : 1;
        int th = back.themeNow();
        String name = WallBack.REGION_ICON[th] + " " + WallBack.REGION[th] + (th < WallBack.BASE_N ? " 지대" : "");
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(17 * d);
        p.setTypeface(s.pixel ? Game.pixelFont(ctx, true) : android.graphics.Typeface.DEFAULT_BOLD);
        float y = pillY + BattleView.PILL_H * pillU + 34 * d;
        p.setColor(WallBack.alpha(0xFF1A120B, Math.round(160 * al)));
        c.drawText(name, w / 2f + 1.5f * d, y + 1.5f * d, p);
        p.setColor(WallBack.alpha(Ui.GOLD_LT, Math.round(255 * al)));
        c.drawText(name, w / 2f, y, p);
        p.setTypeface(null);
    }

    /** 톡 콤보가 이어지는 동안 전사 머리 위에 콤보 수 */
    private void comboBadge(Canvas c) {
        if (!s.tapComboOn()) return;
        float x = spX - camX(), y = spY - (GameState.GROUND + 16) * su;
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(s.pixel ? Game.pixelFont(ctx, true) : android.graphics.Typeface.DEFAULT_BOLD);
        float big = 1 + 0.25f * (float) Math.max(0, 1 - (s.time - s.shakeAt) / 0.15);
        p.setTextSize(15 * d * big * (s.tapCombo >= 10 ? 1.3f : 1));
        String txt = "톡 ×" + s.tapCombo;
        p.setColor(0xCC1A120B);
        c.drawText(txt, x + 1.5f * d, y + 1.5f * d, p);
        p.setColor(s.tapCombo >= 10 ? 0xFFFF8A3D : 0xFFFFE14D);
        c.drawText(txt, x, y, p);
        p.setTypeface(null);
    }

    /** 전사가 다른 페이지에 있으면 화면 가장자리에 그쪽을 가리키는 표시를 띄운다. */
    private void pointer(Canvas c, float cx) {
        float x = spX - cx;
        if (x > -30 * d && x < w + 30 * d) return;
        boolean right = x > w;
        float ex = right ? w - 26 * d : 26 * d, ey = spY - 30 * su;
        p.setColor(0xCC2A1D12);
        c.drawCircle(ex, ey, 18 * d, p);
        p.setColor(Ui.GOLD);
        Path a = new Path();
        float dir = right ? 1 : -1;
        a.moveTo(ex + dir * 10 * d, ey);
        a.lineTo(ex - dir * 4 * d, ey - 8 * d);
        a.lineTo(ex - dir * 4 * d, ey + 8 * d);
        a.close();
        c.drawPath(a, p);
        p.setTextSize(11 * d);
        p.setTextAlign(Paint.Align.CENTER);
        p.setColor(0xFFFFF4D6);
        c.drawText("전사", ex, ey + 32 * d, p);
    }

    private static void lay(View v, int vw, int vh) {
        v.measure(View.MeasureSpec.makeMeasureSpec(Math.max(1, vw), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(Math.max(1, vh), View.MeasureSpec.EXACTLY));
        v.layout(0, 0, Math.max(1, vw), Math.max(1, vh));
    }
}
