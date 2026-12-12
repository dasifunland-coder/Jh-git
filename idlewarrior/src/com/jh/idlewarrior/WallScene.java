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
    private Bitmap photo;
    private boolean photoTried;
    private final Random rnd = new Random();
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), q = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path far = new Path(), near = new Path();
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
        photo = null; photoTried = false;
    }

    /** 홈 화면 페이지 위치. step이 0이거나 1이면 페이지가 하나뿐이다. */
    void offsets(float x, float step) {
        xOff = Math.max(0, Math.min(1, x));
        boolean pg = step > 0 && step < 1;
        if (pg != paged) { paged = pg; world(); clampSpot(); }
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
        buildHills();
    }

    float camX() { return xOff * (worldW - w); }

    /** 사진을 바꿨으면 다시 읽는다 */
    void photoChanged() { photo = null; photoTried = false; }

    // ---------- 매 프레임 ----------

    /** 게임을 dt초 진행하고 전사를 옮긴다. */
    void step(double dt) {
        s.fieldLive = true;
        s.fieldPts = spots;
        s.fieldIds = null;
        s.update(dt);
        s.touch(System.currentTimeMillis());
        roam((float) dt);
        layout();
    }

    /** 무엇이 움직이는 중인지 (아니면 느리게 그려도 된다) */
    boolean lively() {
        return FieldView.busy(s) || s.travel || !s.mons.isEmpty() || !s.fxs.isEmpty() || !s.corpses.isEmpty() || !s.pops.isEmpty()
                || s.time - s.atkAnim < 1 || s.ev != null || s.dead || s.recapOn();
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
        if (x >= pillX && x <= pillX + BattleView.PILL_W * pillU && y >= pillY - 8 * d && y <= pillY + BattleView.PILL_H * pillU + 8 * d) {
            GameState.Ev ev = s.ev;
            if (ev != null && x > pillX + (BattleView.PILL_W - 34) * pillU && s.tap(ev.x, ev.y)) return TAP_EVENT;
            return TAP_MENU;
        }
        float sx = (x + camX() - (spX - GameState.WX * su)) / su, sy = (y - (spY - GameState.GROUND * su)) / su;
        if (s.tap(sx, sy)) return TAP_EVENT;
        if (s.tapStrike(sx, sy)) return TAP_HIT;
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
        if (photo != null) drawPhoto(c, cx);
        else drawMeadow(c, cx);
        rifts(c, cx);
        field.onDraw(c);
        pointer(c, cx);
        c.save();
        c.translate(pillX, pillY);
        pill.draw(c);
        c.restore();
    }

    private void loadPhoto() {
        photoTried = true;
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
        photo = sc;
    }

    private void drawPhoto(Canvas c, float cx) {
        float extra = photo.getWidth() - w, ox = worldW > w ? -extra * (cx / (worldW - w)) : -extra / 2;
        c.drawBitmap(photo, ox, (h - photo.getHeight()) / 2f, null);
        // 아래쪽을 살짝 어둡게 해 전투가 잘 보이게
        // 전장 언저리를 살짝 어둡게 해 전투가 잘 보이게
        float a = lo() - 0.12f * h, b = hi() + 0.05f * h;
        p.setShader(new LinearGradient(0, a, 0, b, new int[]{0x00000000, 0x44000000, 0x00000000}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, a, w, b, p);
        p.setShader(null);
    }

    /** 기본 들판: 시각(폰 날씨)에 따라 하늘색이 바뀌고, 먼 산·언덕은 페이지를 넘길 때 더 느리게 밀린다. */
    private void drawMeadow(Canvas c, float cx) {
        int sky = s.sky();
        int[] top = {0xFF5E9AD6, 0xFF3B3F78, 0xFF0E1533, 0xFF6C77B5}, mid = {0xFFA9D3F0, 0xFFE08A6A, 0xFF27325A, 0xFFF2B48C};
        int k = s.phoneSky ? Math.max(0, Math.min(3, sky)) : 0;
        float hz = hz();
        p.setShader(new LinearGradient(0, 0, 0, hz, top[k], mid[k], Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, hz + 2, p);
        p.setShader(null);
        // 해나 달
        float sx = w * 0.74f - cx * 0.05f, sy = Math.max(pillY + 60 * d, hz * 0.55f);
        p.setShader(new RadialGradient(sx, sy, 60 * d, k == 2 ? 0x55E8EEFF : 0x66FFF3C0, 0x00FFFFFF, Shader.TileMode.CLAMP));
        c.drawCircle(sx, sy, 60 * d, p);
        p.setShader(null);
        p.setColor(k == 2 ? 0xFFE8ECF8 : 0xFFFFF4C8);
        c.drawCircle(sx, sy, 16 * d, p);
        if (k == 2) {
            p.setColor(0xCCFFFFFF);
            Random st = new Random(5);
            for (int i = 0; i < 40; i++) c.drawCircle((st.nextFloat() * w * 1.2f - cx * 0.08f) % (w * 1.2f), st.nextFloat() * hz * 0.9f, (0.6f + st.nextFloat()) * d, p);
        }
        int dim = k == 2 ? 0 : k == 1 ? 1 : 2;
        int[] farC = {0xFF1E2747, 0xFF5A4466, 0xFF6F86A8}, nearC = {0xFF1B3324, 0xFF3F4A35, 0xFF5C8C4A}, grassT = {0xFF203A24, 0xFF4D5A36, 0xFF79AE52},
                grassB = {0xFF0F1D12, 0xFF2D3420, 0xFF3F6E2E};
        c.save(); c.translate(-cx * 0.3f, 0); p.setColor(farC[dim]); c.drawPath(far, p); c.restore();
        c.save(); c.translate(-cx * 0.6f, 0); p.setColor(nearC[dim]); c.drawPath(near, p); c.restore();
        p.setShader(new LinearGradient(0, hz + 30 * d, 0, h, grassT[dim], grassB[dim], Shader.TileMode.CLAMP));
        c.drawRect(0, hz + 28 * d, w, h, p);
        p.setShader(null);
        // 풀포기·돌멩이 (전장과 같이 움직인다)
        Random gr = new Random(9);
        int n = (int) (worldW / (26 * d));
        for (int i = 0; i < n; i++) {
            float gx = gr.nextFloat() * worldW - cx, gy = hz + 40 * d + gr.nextFloat() * (h - hz - 40 * d);
            boolean stone = gr.nextInt(6) == 0;
            if (gx < -20 || gx > w + 20) continue;
            float sz = (3 + gr.nextFloat() * 4) * d * (0.6f + (gy - hz) / (h - hz));
            if (stone) { p.setColor(dim == 2 ? 0xFF8A8F86 : 0xFF4A4E4A); c.drawOval(gx - sz, gy - sz * 0.6f, gx + sz, gy, p); }
            else {
                p.setColor(dim == 2 ? 0xFF94C964 : 0xFF3E5A34);
                p.setStrokeWidth(1.4f * d); p.setStyle(Paint.Style.STROKE);
                c.drawLine(gx, gy, gx - sz * 0.5f, gy - sz * 1.4f, p);
                c.drawLine(gx, gy, gx + sz * 0.1f, gy - sz * 1.8f, p);
                c.drawLine(gx, gy, gx + sz * 0.6f, gy - sz * 1.2f, p);
                p.setStyle(Paint.Style.FILL);
            }
        }
    }

    private void buildHills() {
        if (w == 0) return;
        float hz = hz();
        far.reset(); near.reset();
        float fw = w + (worldW - w) * 0.3f + 40, nw = w + (worldW - w) * 0.6f + 40;
        Random hr = new Random(3);
        far.moveTo(-20, hz + 40 * d);
        for (float x = -20; x <= fw; x += 46 * d) far.lineTo(x, hz - (30 + hr.nextFloat() * 70) * d);
        far.lineTo(fw, hz + 40 * d); far.close();
        near.moveTo(-20, hz + 40 * d);
        for (float x = -20; x <= nw; x += 18 * d) near.lineTo(x, hz + (4 + (float) Math.sin(x / (90 * d)) * 14 + hr.nextFloat() * 4) * d);
        near.lineTo(nw, hz + 40 * d); near.close();
    }

    /** 몬스터가 튀어나오는 균열: 보랏빛이 새는 땅의 갈라진 틈 */
    private void rifts(Canvas c, float cx) {
        double t = s.time;
        for (int i = 0; i < spots.length / 2; i++) {
            float x = spots[i * 2] * worldW - cx, y = spots[i * 2 + 1] * h;
            if (x < -60 * d || x > w + 60 * d) continue;
            float rw = 20 * d, rh = 7 * d;
            float glow = 0.6f + 0.25f * (float) Math.sin(t * 2 + i);
            q.setShader(new RadialGradient(x, y, rw * 1.8f, ((int) (glow * 120) << 24) | 0x9B59FF, 0x009B59FF, Shader.TileMode.CLAMP));
            c.drawCircle(x, y, rw * 1.8f, q);
            q.setShader(null);
            p.setColor(0xFF1A0F24);
            r.set(x - rw, y - rh, x + rw, y + rh);
            c.drawOval(r, p);
            p.setColor(0xFF6E3FD0);
            r.set(x - rw * 0.6f, y - rh * 0.45f, x + rw * 0.6f, y + rh * 0.45f);
            c.drawOval(r, p);
        }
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
