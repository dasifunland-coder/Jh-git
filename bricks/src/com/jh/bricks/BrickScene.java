package com.jh.bricks;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.DiscretePathEffect;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

import com.jh.paperkit.PaperKit;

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
    int tornNow, hitNow;
    boolean layerNow;
    /** v8 소리용: 이번 프레임에 압정·물 얼룩·딱지·종이별·종이학 일이 있었나, 그 가로 위치(0~1, 없으면 -1) */
    boolean pinNow, waterNow, thudNow, splitNow, pierceNow, cutNow, stormNow;
    float fxPan = -1;
    /** 연달아 찢기: 0.6초 안에 이어 찢은 수(흩날림이 커지고 소리가 올라감) */
    int tearCombo;
    private double lastTearT = -9;
    /** 쪽지에 붙일 벗긴 겹 범위 */
    private int recapA, recapB;
    /** 겹 통째 벗김 연출: 지난 시간(초), 음수면 없음. 벗겨지는 옛 겹 번호 */
    float peelT = -1;
    int peelFrom;
    static final float PEEL_SEC = 1.6f;
    int lastCombo;
    float lastPan = 0.5f;

    private String recap;
    private float recapT;
    private String banner, bannerHead = "";
    private float bannerT;
    /** 낙서 대장 크레용 선들(0~1 좌표, 그리는 순서 = 지워지는 반대 순서) */
    private float[][] bossLines;
    private int bossBuilt = -1;
    private final Paint crayon = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path bodyPath = new Path();
    static final int[] CRAYON = {0xFFE0463C, 0xFF3E6FD8, 0xFF8E4FC7, 0xFF3FA25A};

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
    /** 블럭 뒤 사진(없으면 null): 띠에 꽉 차게 가운데를 잘라 보여 줌 */
    private Bitmap photo;
    private BitmapShader photoS;
    private final Matrix pm = new Matrix();
    // ── 종이 캐시(Paper World 공통 기법, paperkit). 무거운 그리기는 여기서만, 매 프레임은 붙이기만
    private PaperKit.Brush brush;
    private final PaperKit.Focus underFocus = new PaperKit.Focus();
    private final PaperKit.Bokeh bokeh = new PaperKit.Bokeh(12, 23, 0, 0, 0);
    /** 벽 전체(지금 겹), 겹 벗길 때 벗겨지는 옛 벽, 띠 밑바닥(다음 겹·사진) */
    private Bitmap wallBm, peelBm, underBm;
    private int wallLayer = -1, underKey = 0;
    /** 칸 종이: 겹마다 무늬+물감 번짐+섬유를 구운 판(줄마다 다른 자리를 씀) */
    private final int[] sheetLayer = {-1, -1, -1};
    private final BitmapShader[] sheetS = new BitmapShader[3];
    private int sheetNext;
    private float sheetH;
    private final Matrix gm = new Matrix();

    static final class Fx {
        /** 0 벽지 조각 1 잔부스러기 2 글자 3 연필 동그라미 4 연필 타격선 5 찢김 번쩍 6 종이 섬유 실 7 크레용 가루
         *  8 물 얼룩 번짐 9 물방울 10 튕겨 나간 압정 11 뜯김 충격(압정·딱지) 12 별 반짝 14 낙서 종이 반쪽 */
        int kind, layer, seed;
        float x, y, vx, vy, rot, vr, sw, sh, t, life, ph;
        String s;
    }

    BrickScene(Bricks g, float density) {
        this.g = g;
        this.d = density;
        this.b = new Board(g, 1234);
        tp.setTypeface(Font.loaded());
        tp.setTextAlign(Paint.Align.CENTER);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        crayon.setStyle(Paint.Style.STROKE);
        crayon.setStrokeCap(Paint.Cap.ROUND);
        crayon.setStrokeJoin(Paint.Join.ROUND);
        crayon.setPathEffect(new DiscretePathEffect(3.5f * density, 0.7f * density));
    }

    void size(int w, int h) {
        if (w == this.w && h == this.h) return;
        this.w = w;
        this.h = h;
        if (pat == null) pat = new Patterns(d);
        float mx = 12 * d;
        band.set(mx, h * BAND_TOP, w - mx, h * BAND_BOTTOM);
        b.size(band.left, band.top, band.width(), band.height());
        fitPhoto();
        vignette = new RadialGradient(w * 0.35f, h * 0.25f, Math.max(w, h) * 0.95f,
                new int[]{0x00000000, 0x00000000, 0x2E2A1A0A}, new float[]{0, 0.45f, 1}, Shader.TileMode.CLAMP);
        wallBm = peelBm = underBm = null;
        wallLayer = -1;
        underKey = 0;
        sheetLayer[0] = sheetLayer[1] = sheetLayer[2] = -1;
    }

    private PaperKit.Brush brush() {
        if (brush == null) { brush = new PaperKit.Brush(d); brush.fiberAlpha(105); }
        return brush;
    }

    private float wallPad() { return 10 * d; }

    /** 벽 한 장: 은은한 빛 + 벽지 무늬 + 물감 번짐·섬유 + 두루마리 이음매 + 가장자리 그늘 + 티끌결 */
    private Bitmap makeWall(int layer) {
        int bw = (int) (w + wallPad() * 2), bh = h;
        Bitmap bm = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bm);
        PaperKit.Brush br = brush();
        br.reset();
        m.setTranslate(0, 0);
        BitmapShader s = pat.shader(layer);
        s.setLocalMatrix(m);
        fill.setColor(0xFF000000);
        fill.setShader(s);
        c.drawRect(0, 0, bw, bh, fill);
        fill.setShader(null);
        path.rewind();
        path.addRect(0, 0, bw, bh, Path.Direction.CW);
        br.texture(c, path);
        // 빛 쪽(왼쪽 위) 크림색 번짐 + 반대쪽 분홍·라벤더 노을
        fill.setShader(new RadialGradient(bw * 0.18f, bh * 0.1f, bh * 0.55f, 0x38FFF4E0, 0x00FFF4E0, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, bw, bh, fill);
        fill.setShader(new RadialGradient(bw * 0.9f, bh * 0.92f, bh * 0.5f, 0x22E9A6C8, 0x00C9B8F0, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, bw, bh, fill);
        fill.setShader(null);
        c.save();
        c.translate(wallPad(), 0);
        seams(c, 0);
        c.restore();
        shade.setShader(vignette);
        c.save();
        c.translate(wallPad(), 0);
        c.drawRect(-wallPad(), 0, w + wallPad(), h, shade);
        c.restore();
        shade.setShader(null);
        br.grainOver(c, 0, 0, bw, bh, false);
        return bm;
    }

    /** 띠 밑바닥: 다음 겹 벽지(초점 흐림) 또는 사용자 사진 + 풀 자국·뒷종이 보풀 + 안쪽 그늘 + 바닥 선 */
    private Bitmap makeUnder() {
        int bw = Math.max(1, (int) Math.ceil(band.width())), bh = Math.max(1, (int) Math.ceil(band.height()));
        Bitmap bm = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bm);
        c.translate(-band.left, -band.top);
        if (photoS != null) {
            fill.setColor(0xFF000000);
            fill.setShader(photoS);
            c.drawRect(band, fill);
            fill.setShader(null);
            fill.setColor(0x0F7A5A30);
            c.drawRect(band, fill);
        } else {
            // 뒤쪽 한 층: 작게 그려 늘린 초점 흐림(미니어처 디오라마의 얕은 심도)
            PaperKit.Brush br = brush();
            Canvas fc = underFocus.begin(bw, bh, 0.34f);
            m.setTranslate(0, 0);
            BitmapShader s = pat.shader(g.layer + 1);
            s.setLocalMatrix(m);
            fill.setColor(0xFF000000);
            fill.setShader(s);
            fc.drawRect(0, 0, bw, bh, fill);
            fill.setShader(null);
            path.rewind();
            path.addRect(0, 0, bw, bh, Path.Direction.CW);
            br.fiber(false);
            br.texture(fc, path);
            br.fiber(true);
            underFocus.draw(c, band.left, band.top, 1);
            fill.setColor(0x1A2A1A0A);
            c.drawRect(band, fill);
            Random g2 = new Random(g.layer * 7919L + 3);
            for (int i = 0; i < 7; i++) {
                float x = band.left + g2.nextFloat() * band.width(), y = band.top + g2.nextFloat() * band.height();
                float rw = (14 + g2.nextFloat() * 30) * d, rh = rw * (0.4f + g2.nextFloat() * 0.5f);
                fill.setColor(0x10C08A40);
                c.drawOval(x - rw, y - rh, x + rw, y + rh, fill);
                fill.setColor(0x0C8A5A20);
                c.drawOval(x - rw * 0.6f, y - rh * 0.5f, x + rw * 0.7f, y + rh * 0.6f, fill);
            }
            for (int i = 0; i < 9; i++) {
                float x = band.left + g2.nextFloat() * band.width(), y = band.top + g2.nextFloat() * band.height();
                float q = (3 + g2.nextFloat() * 7) * d;
                path.rewind();
                path.moveTo(x - q, y - q * 0.3f);
                path.lineTo(x - q * 0.2f, y - q * 0.8f);
                path.lineTo(x + q, y - q * 0.4f);
                path.lineTo(x + q * 0.6f, y + q * 0.5f);
                path.lineTo(x - q * 0.4f, y + q * 0.7f);
                path.close();
                fill.setColor(0x66FBF6EA);
                c.drawPath(path, fill);
            }
        }
        underShade(c);
        return bm;
    }

    /** 칸 종이 판(겹마다 한 번): 무늬 + 물감 번짐 + 섬유 + 티끌결. 세로로 줄 4개 높이, 줄마다 다른 자리를 씀 */
    private BitmapShader sheet(int layer) {
        for (int i = 0; i < 3; i++) if (sheetLayer[i] == layer && sheetS[i] != null) return sheetS[i];
        int bw = Math.max(1, (int) Math.ceil(b.cellW * Board.COLS)), rowH = Math.max(1, (int) Math.ceil(b.cellH));
        int bh = rowH * 4;
        sheetH = rowH;
        Bitmap bm = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bm);
        PaperKit.Brush br = brush();
        br.reset();
        for (int r = 0; r < 4; r++) {
            // 줄마다 무늬 시작점을 맞춰 두어 예전처럼 줄 안에서 무늬가 이어짐
            m.setTranslate(0, r * rowH);
            BitmapShader s = pat.shader(layer);
            s.setLocalMatrix(m);
            fill.setColor(0xFF000000);
            fill.setShader(s);
            c.drawRect(0, r * rowH, bw, (r + 1) * rowH, fill);
        }
        fill.setShader(null);
        path.rewind();
        path.addRect(0, 0, bw, bh, Path.Direction.CW);
        br.texture(c, path);
        br.grainOver(c, 0, 0, bw, bh, false);
        BitmapShader sh = new BitmapShader(bm, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
        int i = sheetNext;
        sheetNext = (sheetNext + 1) % 3;
        sheetLayer[i] = layer;
        sheetS[i] = sh;
        return sh;
    }

    boolean lively() { return true; }

    void setPhoto(Bitmap bm) {
        photo = bm;
        photoS = bm == null ? null : new BitmapShader(bm, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        fitPhoto();
    }

    boolean hasPhoto() { return photo != null; }

    private void fitPhoto() {
        if (photo == null || band.width() <= 0) return;
        float k = Math.max(band.width() / photo.getWidth(), band.height() / photo.getHeight());
        pm.setScale(k, k);
        pm.postTranslate(band.centerX() - photo.getWidth() * k / 2, band.centerY() - photo.getHeight() * k / 2);
        photoS.setLocalMatrix(pm);
    }

    void showRecap(String s) {
        if (s == null) return;
        recap = s;
        recapT = 6f;
        recapA = g.recapFrom;
        recapB = g.recapTo;
    }

    RectF tagRect() { return tag; }

    // ── 진행 ──
    void step(double dt) {
        t += dt;
        tornNow = 0;
        hitNow = 0;
        layerNow = false;
        pinNow = waterNow = thudNow = splitNow = pierceNow = cutNow = stormNow = false;
        fxPan = -1;
        if (t - lastTearT > 0.6) tearCombo = 0;
        if (peelT >= 0) { peelT += (float) dt; if (peelT > PEEL_SEC + 0.1f) { peelT = -1; peelBm = null; } }
        b.syncBalls();
        b.step(dt);
        for (Board.Ev e : b.events) onEvent(e);
        b.events.clear();
        float fdt = (float) dt;
        for (int i = fx.size() - 1; i >= 0; i--) {
            Fx f = fx.get(i);
            f.t += fdt;
            if (f.kind <= 1 || f.kind == 6 || f.kind == 7) {
                // 팔랑팔랑: 좌우로 흔들리며 천천히, 공기 저항
                f.vy += (f.kind == 0 ? 260 : f.kind == 6 ? 150 : 420) * d * fdt;
                f.vy *= (float) Math.pow(f.kind == 1 ? 0.4 : 0.18, fdt);
                f.vx *= (float) Math.pow(0.5, fdt);
                f.x += (f.vx + (float) Math.sin(f.t * 3.2f + f.ph) * 38 * d) * fdt;
                f.y += f.vy * fdt;
                f.rot += f.vr * fdt;
            } else if (f.kind == 2) {
                f.y -= 22 * d * fdt;
            } else if (f.kind == 9 || f.kind == 10 || f.kind == 14) {
                f.vy += (f.kind == 9 ? 520 : f.kind == 10 ? 760 : 300) * d * fdt;
                if (f.kind == 14) f.vx *= (float) Math.pow(0.6, fdt);
                f.x += f.vx * fdt;
                f.y += f.vy * fdt;
                f.rot += f.vr * fdt;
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
                if (e.type == Board.Ev.TEAR && e.value > 0) {
                    tearCombo = t - lastTearT < 0.6 ? tearCombo + 1 : 1;
                    lastTearT = t;
                    if (tearCombo >= 5 && tearCombo % 5 == 0 && fx.size() < 90) {
                        Fx cb = new Fx();
                        cb.kind = 2;
                        cb.x = e.x + e.w / 2;
                        cb.y = e.y - e.h * 0.2f;
                        cb.s = tearCombo + "연속!";
                        cb.seed = 1; // 큰 글자
                        cb.life = 1.1f;
                        fx.add(cb);
                    }
                }
                float spread = 1 + Math.min(12, tearCombo) * 0.07f;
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
                f.vy = -(50 + 110 * rnd.nextFloat()) * d * spread;
                f.vx *= spread;
                f.vr *= spread;
                if (!Float.isNaN(e.ox)) {
                    // 압정이 터져 뜯긴 칸: 터진 곳 반대쪽으로 확 날아감
                    float dx = f.x - e.ox, dy = f.y - e.oy, l = (float) Math.hypot(dx, dy) + 1;
                    f.vx = dx / l * 300 * d + (rnd.nextFloat() - 0.5f) * 60 * d;
                    f.vy = dy / l * 220 * d - 120 * d;
                    f.vr *= 2.2f;
                }
                int bits = 5 + Math.min(8, tearCombo / 2);
                for (int i = 0; i < bits; i++) bit(e.x + rnd.nextFloat() * e.w, e.y + rnd.nextFloat() * e.h, e.layer);
                if (fx.size() < 64) {
                    Fx fl = new Fx();
                    fl.kind = 5;
                    fl.seed = e.seed;
                    fl.x = e.x; fl.y = e.y; fl.sw = e.w; fl.sh = e.h;
                    fl.life = 0.32f;
                    fx.add(fl);
                    for (int i = 0; i < 2; i++) {
                        Fx hr = new Fx();
                        hr.kind = 6;
                        hr.seed = rnd.nextInt();
                        hr.x = e.x + rnd.nextFloat() * e.w;
                        hr.y = e.y + (rnd.nextBoolean() ? 0 : e.h);
                        hr.sw = (6 + rnd.nextFloat() * 8) * d;
                        hr.vx = (rnd.nextFloat() - 0.5f) * 80 * d;
                        hr.vy = -(30 + rnd.nextFloat() * 60) * d;
                        hr.rot = rnd.nextFloat() * 360;
                        hr.vr = (rnd.nextFloat() - 0.5f) * 300;
                        hr.ph = rnd.nextFloat() * 6.28f;
                        hr.life = 2.4f;
                        fx.add(hr);
                    }
                }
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
                hitNow++;
                if (e.ball == Bricks.DDAKJI) { thudNow = true; fxPan = pan(e.x); if (fx.size() < 70) burst(e.x + e.w / 2, e.y + e.h * 0.7f, e.h * 0.9f, 0.3f); }
                if (fx.size() < 60) {
                    bit(e.x + e.w / 2, e.y + e.h / 2, e.layer);
                    Fx f = new Fx();
                    f.kind = 4;
                    f.seed = rnd.nextInt();
                    f.x = e.x + e.w * (0.3f + rnd.nextFloat() * 0.4f);
                    f.y = e.y + e.h * (0.4f + rnd.nextFloat() * 0.4f);
                    f.life = 0.3f;
                    fx.add(f);
                }
                break;
            case Board.Ev.BOSS_HIT:
                hitNow++;
                if (fx.size() < 60) {
                    Fx f = new Fx();
                    f.kind = 4;
                    f.seed = rnd.nextInt();
                    f.x = e.x; f.y = e.y;
                    f.life = 0.3f;
                    fx.add(f);
                    // 지워진 크레용 가루
                    for (int i = 0; i < 2; i++) {
                        Fx dust = new Fx();
                        dust.kind = 7;
                        dust.x = e.x; dust.y = e.y;
                        dust.sw = dust.sh = (1.5f + rnd.nextFloat() * 2) * d;
                        dust.vx = (rnd.nextFloat() - 0.5f) * 140 * d;
                        dust.vy = -(30 + rnd.nextFloat() * 80) * d;
                        dust.ph = rnd.nextFloat() * 6.28f;
                        dust.layer = e.layer;
                        dust.life = 1.2f;
                        fx.add(dust);
                    }
                }
                break;
            case Board.Ev.WATER: {
                waterNow = true;
                fxPan = pan(e.x);
                // 물 얼룩이 터짐: 수채 물감이 번지는 동그라미 + 물방울 몇 개 똑똑
                Fx f = new Fx();
                f.kind = 8;
                f.seed = e.seed;
                f.x = e.x + e.w / 2;
                f.y = e.y + e.h / 2;
                f.sw = e.w * 1.25f;
                f.life = 1.3f;
                fx.add(f);
                for (int i = 0; i < 3 && fx.size() < 90; i++) {
                    Fx dr = new Fx();
                    dr.kind = 9;
                    dr.x = e.x + e.w * (0.2f + rnd.nextFloat() * 0.6f);
                    dr.y = e.y + e.h;
                    dr.vx = (rnd.nextFloat() - 0.5f) * 30 * d;
                    dr.vy = rnd.nextFloat() * 40 * d;
                    dr.sw = (2.2f + rnd.nextFloat() * 1.6f) * d;
                    dr.life = 0.9f + rnd.nextFloat() * 0.4f;
                    fx.add(dr);
                }
                break;
            }
            case Board.Ev.PIN: {
                pinNow = true;
                fxPan = pan(e.x);
                // 압정이 '팅' 튕겨 나가고 둘레가 뜯기는 충격
                Fx f = new Fx();
                f.kind = 10;
                f.x = e.x + e.w * 0.5f;
                f.y = e.y + e.h * 0.45f;
                f.sw = e.h * 0.2f;
                f.vx = (rnd.nextFloat() - 0.5f) * 220 * d;
                f.vy = -(260 + rnd.nextFloat() * 120) * d;
                f.vr = (rnd.nextBoolean() ? 1 : -1) * (500 + rnd.nextFloat() * 400);
                f.life = 1.5f;
                fx.add(f);
                burst(e.x + e.w / 2, e.y + e.h / 2, e.w * 1.6f, 0.45f);
                break;
            }
            case Board.Ev.SPLIT:
                splitNow = true;
                fxPan = pan(e.x);
                for (int i = 0; i < 2; i++) {
                    Fx f = new Fx();
                    f.kind = 12;
                    f.seed = rnd.nextInt();
                    f.x = e.x; f.y = e.y;
                    f.sw = (10 + i * 6) * d;
                    f.life = 0.45f + i * 0.1f;
                    fx.add(f);
                }
                break;
            case Board.Ev.PIERCE:
                // 종이학만 '휙' 소리와 부스러기(남은 힘으로 뚫는 건 찢김 연출로 충분)
                if (e.ball == Bricks.CRANE) {
                    pierceNow = true;
                    fxPan = pan(e.x);
                    if (fx.size() < 70) for (int i = 0; i < 2; i++) bit(e.x, e.y, g.layer);
                }
                break;
            case Board.Ev.ROWCUT: {
                // 가위가 줄을 따라 싹둑: 자르는 선이 양쪽으로 뻗어 나감
                cutNow = true;
                fxPan = pan(e.x);
                Fx f = new Fx();
                f.kind = 16;
                f.x = e.x + e.w / 2;
                f.y = e.y + e.h / 2;
                f.sw = b.fw;
                f.life = 0.45f;
                fx.add(f);
                break;
            }
            case Board.Ev.BOARD:
                // 다음 판이 띠 위에서 스르륵: 짧은 쪽지 + 겹 소리
                layerNow = true;
                bannerHead = "판 " + e.seed + "/" + Bricks.boards(g.layer) + " 다 찢었어요!";
                banner = "다음 판 · " + Bricks.SHAPE_NAME[Bricks.shape(g.layer, g.board)];
                bannerT = 1.6f;
                break;
            case Board.Ev.STORM:
                stormNow = true;
                bannerHead = Board.STORM_CHAIN + "칸 연속!";
                banner = "종이 폭풍! 모든 공이 뚫고 지나가요";
                bannerT = 2.2f;
                break;
            case Board.Ev.BOSS_IN:
                banner = "크레용 낙서가 살아났어요!";
                bannerHead = "앗, 벽에 낙서가…";
                bannerT = 2.8f;
                break;
            case Board.Ev.BOSS_DOWN: {
                tornNow += 3;
                // 낙서 그려진 종이가 통째로 찢겨 여러 조각으로 흩어짐
                for (int i = 0; i < 12 && fx.size() < 110; i++) {
                    Fx f = new Fx();
                    f.kind = 0;
                    f.layer = e.layer;
                    f.seed = -1 - i * 7; // 음수 = 낙서 종이 조각
                    f.x = e.x + rnd.nextFloat() * e.w;
                    f.y = e.y + rnd.nextFloat() * e.h;
                    f.sw = e.w * (0.18f + rnd.nextFloat() * 0.14f);
                    f.sh = e.h * (0.16f + rnd.nextFloat() * 0.12f);
                    f.vx = (f.x - (e.x + e.w / 2)) * 1.8f + (rnd.nextFloat() - 0.5f) * 80 * d;
                    f.vy = -(80 + rnd.nextFloat() * 160) * d;
                    f.rot = rnd.nextFloat() * 360;
                    f.vr = (rnd.nextFloat() - 0.5f) * 400;
                    f.ph = rnd.nextFloat() * 6.28f;
                    f.life = 6;
                    fx.add(f);
                }
                // 낙서 종이가 가운데서 둘로 쫙 찢겨 양쪽으로 떨어짐
                for (int sd = -1; sd <= 1; sd += 2) {
                    Fx hf = new Fx();
                    hf.kind = 14;
                    hf.seed = e.seed;
                    hf.layer = e.layer;
                    hf.x = e.x + e.w / 2;
                    hf.y = e.y + e.h / 2;
                    hf.sw = e.w;
                    hf.sh = e.h;
                    hf.ph = sd;
                    hf.vx = sd * 90 * d;
                    hf.vy = -70 * d;
                    hf.vr = sd * 70;
                    hf.life = 1.8f;
                    fx.add(hf);
                }
                burst(e.x + e.w / 2, e.y + e.h / 2, e.w * 0.9f, 0.5f);
                Fx tx = new Fx();
                tx.kind = 2;
                tx.x = e.x + e.w / 2;
                tx.y = e.y + e.h * 0.4f;
                tx.s = "+" + Bricks.fmt(e.value);
                tx.life = 1.6f;
                fx.add(tx);
                break;
            }
            case Board.Ev.LAYER:
                layerNow = true;
                peelT = 0;
                peelFrom = e.layer;
                peelBm = wallLayer == e.layer ? wallBm : null;
                wallBm = null;
                if (g.layer > 0 && g.layer % 10 == 0) {
                    // 10겹마다 기념 도장이 '쾅'
                    Fx st = new Fx();
                    st.kind = 15;
                    st.s = g.layer + "겹";
                    st.seed = g.stampDay.isEmpty() ? Bricks.today() : g.stampDay.get(g.stampDay.size() - 1);
                    st.x = band.right - 58 * d;
                    st.y = band.top - 4 * d;
                    st.life = 3.4f;
                    fx.add(st);
                }
                bannerHead = Bricks.isBoss(e.layer) ? "낙서 대장을 찢었어요!" : "한 겹 벗겼어요!";
                banner = Bricks.layerName(g.layer);
                bannerT = 2.8f;
                break;
            default:
                break;
        }
    }

    /** 종이 폭풍 중: 띠 둘레가 금빛으로 일렁이고 반짝이가 돎, 남은 초 */
    private void stormGlow(Canvas c) {
        float a = Math.min(1, b.storm / 0.6f) * (0.6f + 0.4f * (float) Math.sin(t * 9));
        line.setColor(Poly.alpha(0xFFF2C14E, 0.8f * a));
        line.setStrokeWidth(3.2f * d);
        c.drawRect(band, line);
        float per = 2 * (band.width() + band.height());
        for (int i = 0; i < 6; i++) {
            float u = (float) ((t * 0.25 + i / 6.0) % 1.0) * per, x, y;
            if (u < band.width()) { x = band.left + u; y = band.top; }
            else if (u < band.width() + band.height()) { x = band.right; y = band.top + u - band.width(); }
            else if (u < 2 * band.width() + band.height()) { x = band.right - (u - band.width() - band.height()); y = band.bottom; }
            else { x = band.left; y = band.bottom - (u - 2 * band.width() - band.height()); }
            twinkle(c, x, y, 3 * d, 0xFFFFF3B8, a);
        }
        tp.setTextAlign(Paint.Align.RIGHT);
        tp.setTextSize(11 * d);
        tp.setColor(Poly.alpha(0xFFB8862A, Math.min(1, b.storm / 0.6f)));
        c.drawText("종이 폭풍 " + (int) Math.ceil(b.storm) + "초", band.right - 6 * d, band.top - 6 * d, tp);
        tp.setTextAlign(Paint.Align.CENTER);
    }

    private float pan(float x) { return w > 0 ? Math.max(0, Math.min(1, x / w)) : 0.5f; }

    /** 종이가 뜯기는 충격: 들쭉날쭉한 선이 퍼지는 동그라미 */
    private void burst(float x, float y, float r, float life) {
        Fx f = new Fx();
        f.kind = 11;
        f.seed = rnd.nextInt();
        f.x = x; f.y = y;
        f.sw = r;
        f.life = life;
        fx.add(f);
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
        boss(c);
        boat(c);
        balls(c);
        c.restore();
        cutLines(c);
        if (b.storm > 0) stormGlow(c);
        peelSheet(c);
        scraps(c);
        // 몽환 빛 알갱이(Paper World 공통)
        bokeh.draw(c, w, h, t, d, (0.5f - xOff) * 22 * d, 0.5f, 1f);
        topTag(c);
        notes(c);
        if (probe != null) {
            // 확인 모드: 여러 줄(\n)을 종이 쪽지 위에
            String[] ls = probe.split("\n");
            tp.setTextSize(11 * d);
            float lh = 15 * d, bw = 0;
            for (String l : ls) bw = Math.max(bw, tp.measureText(l));
            float by = h - 26 * d - (ls.length - 1) * lh;
            fill.setColor(0xD9FFFCF2);
            c.drawRect(w / 2f - bw / 2 - 10 * d, by - 15 * d, w / 2f + bw / 2 + 10 * d, by + (ls.length - 1) * lh + 7 * d, fill);
            tp.setColor(0xDD000000);
            for (int i = 0; i < ls.length; i++) c.drawText(ls[i], w / 2f, by + i * lh, tp);
        }
    }

    private void wall(Canvas c) {
        // 벽 전체: 지금 겹의 벽지(캐시). 페이지 넘김에 아주 조금 따라감
        if (wallBm == null || wallLayer != g.layer) {
            wallBm = makeWall(g.layer);
            wallLayer = g.layer;
        }
        c.drawBitmap(wallBm, wallX(), 0, null);
    }

    private float wallX() { return -wallPad() + (0.5f - xOff) * 14 * d; }

    /** 벽지 두루마리 이음매: 폭마다 세로로 살짝 겹친 자국(그늘 + 밝은 턱) */
    private void seams(Canvas c, float ox) {
        float roll = w * 0.47f;
        line.setStrokeWidth(Math.max(1, 1.1f * d));
        for (float x = roll * 0.62f + ox; x < w; x += roll) {
            fill.setColor(0x0E201008);
            c.drawRect(x, 0, x + 3.5f * d, h, fill);
            line.setColor(0x1A201008);
            c.drawLine(x, 0, x, h, line);
            line.setColor(0x30FFFFFF);
            c.drawLine(x - 1.2f * d, 0, x - 1.2f * d, h, line);
        }
    }

    /** 띠 안 밑바닥: 다음 겹 벽지(조금 어둡게) + 위쪽 그늘 */
    private void under(Canvas c) {
        int key = 31 * (g.layer + 1) + (photo != null ? System.identityHashCode(photo) : 0) + 7;
        if (underBm == null || underKey != key) {
            underBm = makeUnder();
            underKey = key;
        }
        c.drawBitmap(underBm, band.left, band.top, null);
    }

    /** 오려 낸 자리라 둘레가 조금 꺼져 보이게: 네 변 안쪽 그늘(위가 가장 진함) + 바닥 연필 선 */
    private void underShade(Canvas c) {
        float sd = 22 * d;
        shade.setShader(new LinearGradient(0, band.top, 0, band.top + sd, 0x48201008, 0x00201008, Shader.TileMode.CLAMP));
        c.drawRect(band.left, band.top, band.right, band.top + sd, shade);
        shade.setShader(new LinearGradient(band.left, 0, band.left + sd * 0.6f, 0, 0x30201008, 0x00201008, Shader.TileMode.CLAMP));
        c.drawRect(band.left, band.top, band.left + sd * 0.6f, band.bottom, shade);
        shade.setShader(new LinearGradient(band.right, 0, band.right - sd * 0.4f, 0, 0x1E201008, 0x00201008, Shader.TileMode.CLAMP));
        c.drawRect(band.right - sd * 0.4f, band.top, band.right, band.bottom, shade);
        shade.setShader(null);
    }

    private void cells(Canvas c) {
        float cw = b.cellW, ch = b.cellH;
        // 1) 그림자: 붙어 있는 칸이 밑 겹 위에 살짝 그늘
        for (int pass = 0; pass < 2; pass++) {
            fill.setColor(pass == 0 ? 0x161E1206 : 0x261E1206);
            float ox = (pass == 0 ? 3f : 1.2f) * d, oy = (pass == 0 ? 4.5f : 1.8f) * d;
            for (Board.Row r : b.rows) {
                if (r.y > band.bottom || r.y + ch < band.top) continue;
                for (int k = 0; k < Board.COLS; k++) if (r.c[k] != null) {
                    float x0 = b.fx + k * cw;
                    c.drawRect(x0 + ox, r.y + oy, x0 + cw + ox, r.y + ch + oy, fill);
                }
            }
        }
        // 흰 종이 단면(두께): 위가 비어 있는 칸에서만 보임(위 칸이 덮음)
        fill.setColor(0xFFFBF6EC);
        for (Board.Row r : b.rows) {
            if (r.y > band.bottom || r.y + ch < band.top) continue;
            for (int k = 0; k < Board.COLS; k++) if (r.c[k] != null) {
                float x0 = b.fx + k * cw;
                c.drawRect(x0, r.y - 1.8f * d, x0 + cw, r.y + 2 * d, fill);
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
        BitmapShader s = sheet(cell.layer);
        m.setTranslate(b.fx, r.y - (r.seed & 3) * sheetH);
        s.setLocalMatrix(m);
        fill.setColor(0xFF000000); // 셰이더도 칠 색의 알파를 따르므로 불투명하게
        fill.setShader(s);
        c.drawPath(path, fill);
        fill.setShader(null);
        // 물 얼룩이 번져 젖은 칸: 파란 물이 스며들고 가장자리가 진해짐(수채 테두리)
        if (cell.wet > 0) {
            fill.setColor(Poly.alpha(0xFF7FB6E0, 0.32f * cell.wet));
            c.drawPath(path, fill);
            line.setColor(Poly.alpha(0xFF4F86BF, 0.35f * cell.wet));
            line.setStrokeWidth(2.2f * d);
            c.drawPath(path, line);
        }
        // 맞을수록 구김 자국이 늘어남, 맞은 순간 하얗게 번쩍
        if (dmg > 0.2) creases(c, x0, y0, x1, y1, cell.seed, dmg);
        if (cell.shake > 0) {
            fill.setColor(Poly.alpha(0xFFFFFFFF, Math.min(1, cell.shake / 0.18f) * 0.34f));
            c.drawPath(path, fill);
        }

        // 칼집(칸 사이 가는 선)
        line.setStrokeWidth(Math.max(1, 0.7f * d));
        line.setColor(0x22000000);
        c.drawRect(x0, y0, x1, y1, line);

        // 찢긴 가장자리: 옆 칸이 없는 변은 흰 종이 섬유가 보이게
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
        else if (cell.kind == Board.SCISSORS) {
            // 가위 칸: 점선(자르는 선) 위에 작은 가위
            line.setColor(0x99705A44);
            line.setStrokeWidth(Math.max(1, 1.1f * d));
            for (float x = x0 + 3 * d; x < x1 - 3 * d; x += 6 * d) c.drawLine(x, y0 + ch * 0.5f, Math.min(x1 - 3 * d, x + 3 * d), y0 + ch * 0.5f, line);
            scissors(c, x0 + cw * 0.42f, y0 + ch * 0.5f, ch * 0.17f);
        }

        // 들린 모서리: 종이 뒷면 + 접힌 선 + 그 밑 그늘
        if (f > 0) {
            float ax = cxp + sx * f, ay = cyp, bx = cxp, by = cyp + sy * f, qx = cxp + sx * f, qy = cyp + sy * f;
            float mx = (ax + bx) / 2, my = (ay + by) / 2;
            // 끝이 둥글게 말린 날개: 접힌 선에서 끝으로 원통처럼 밝기가 변함
            path.rewind();
            path.moveTo(ax, ay);
            path.lineTo(ax + (qx - ax) * 0.7f, ay + (qy - ay) * 0.7f);
            path.quadTo(qx + (qx - mx) * 0.08f, qy + (qy - my) * 0.08f, bx + (qx - bx) * 0.7f, by + (qy - by) * 0.7f);
            path.lineTo(bx, by);
            path.close();
            c.save();
            c.translate(1.8f * d, 3f * d);
            fill.setColor(0x30201008);
            c.drawPath(path, fill);
            c.translate(-0.9f * d, -1.5f * d);
            fill.setColor(0x22201008);
            c.drawPath(path, fill);
            c.restore();
            fill.setColor(0xFF000000);
            fill.setShader(new LinearGradient(mx, my, qx, qy, new int[]{0xFFCDBFA8, PAPER_BACK, 0xFFFFFCF4, 0xFFDDD0BA},
                    new float[]{0, 0.3f, 0.68f, 1}, Shader.TileMode.CLAMP));
            c.drawPath(path, fill);
            fill.setShader(null);
            line.setColor(0x40000000);
            line.setStrokeWidth(Math.max(1, 0.8f * d));
            c.drawLine(ax, ay, bx, by, line);
            line.setColor(0x26000000);
            line.setStrokeWidth(Math.max(1, 0.6f * d));
            c.drawPath(path, line);
        }
    }

    /** 찢긴 변: 종이 속(흰 섬유층)이 들쭉날쭉 드러난 띠 + 삐져나온 실 몇 가닥. n은 바깥 방향 */
    private void fiber(Canvas c, float xa, float ya, float xb, float yb, float nx, float ny, int seed) {
        Random g2 = new Random(seed * 31L);
        int n = 9;
        path.rewind();
        path.moveTo(xa + nx * 0.6f * d, ya + ny * 0.6f * d);
        path.lineTo(xb + nx * 0.6f * d, yb + ny * 0.6f * d);
        for (int i = n; i >= 0; i--) {
            float u = i / (float) n, j = (0.7f + g2.nextFloat() * 2.4f) * d;
            path.lineTo(xa + (xb - xa) * u - nx * j, ya + (yb - ya) * u - ny * j);
        }
        path.close();
        fill.setColor(0xF4FFFCF4);
        c.drawPath(path, fill);
        line.setColor(0x55FFFFFF);
        line.setStrokeWidth(Math.max(1, 0.6f * d));
        for (int i = 0; i < 3; i++) {
            float u = 0.15f + g2.nextFloat() * 0.7f, l = (1.5f + g2.nextFloat() * 2.5f) * d, sk = (g2.nextFloat() - 0.5f) * l;
            float x = xa + (xb - xa) * u, y = ya + (yb - ya) * u;
            c.drawLine(x, y, x + nx * l + ny * sk, y + ny * l + nx * sk, line);
        }
    }

    /** 구김 자국: 칸을 가로지르는 접힌 선(어두운 골 + 밝은 등) */
    private void creases(Canvas c, float x0, float y0, float x1, float y1, int seed, double dmg) {
        int n = dmg > 0.65 ? 3 : dmg > 0.4 ? 2 : 1;
        c.save();
        c.clipPath(path);
        float cw = x1 - x0, ch = y1 - y0;
        for (int i = 0; i < n; i++) {
            Random g2 = new Random(seed * 13L + i * 101);
            float ax = x0 + g2.nextFloat() * cw * 0.5f, ay = y0;
            float bx = x0 + cw * (0.5f + g2.nextFloat() * 0.5f), by = y1;
            if (g2.nextBoolean()) { ax = x0; ay = y0 + g2.nextFloat() * ch; bx = x1; by = y0 + g2.nextFloat() * ch; }
            float kx = (ax + bx) / 2 + (g2.nextFloat() - 0.5f) * cw * 0.25f, ky = (ay + by) / 2 + (g2.nextFloat() - 0.5f) * ch * 0.25f;
            line.setStrokeWidth(Math.max(1, 0.9f * d));
            line.setColor(0x24201008);
            c.drawLine(ax, ay, kx, ky, line);
            c.drawLine(kx, ky, bx, by, line);
            line.setColor(0x40FFFFFF);
            c.drawLine(ax + 0.9f * d, ay + 0.9f * d, kx + 0.9f * d, ky + 0.9f * d, line);
            c.drawLine(kx + 0.9f * d, ky + 0.9f * d, bx + 0.9f * d, by + 0.9f * d, line);
        }
        c.restore();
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

    /** 낙서 대장 선 만들기: 몸통·눈 둘·입·뿔 둘·팔 둘·다리 둘 (0~1 좌표) */
    private void buildBoss(int seed) {
        Random r = new Random(seed);
        List<float[]> ls = new ArrayList<>();
        int n = 15;
        float[] body = new float[(n + 1) * 2];
        float[] rad = new float[n];
        for (int i = 0; i < n; i++) rad[i] = 0.86f + r.nextFloat() * 0.22f;
        for (int i = 0; i <= n; i++) {
            double a = i * Math.PI * 2 / n;
            float k = rad[i % n];
            body[i * 2] = 0.5f + (float) Math.cos(a) * 0.34f * k;
            body[i * 2 + 1] = 0.55f + (float) Math.sin(a) * 0.36f * k;
        }
        ls.add(body);
        float ey = 0.45f + r.nextFloat() * 0.04f, er = 0.07f + r.nextFloat() * 0.025f;
        for (int s = -1; s <= 1; s += 2) {
            float[] eye = new float[13 * 2];
            float ex = 0.5f + s * (0.11f + r.nextFloat() * 0.02f);
            for (int i = 0; i <= 12; i++) {
                double a = i * Math.PI * 2 / 12;
                eye[i * 2] = ex + (float) Math.cos(a) * er;
                eye[i * 2 + 1] = ey + (float) Math.sin(a) * er * 1.25f;
            }
            ls.add(eye);
        }
        int teeth = 6 + r.nextInt(3);
        float[] mouth = new float[(teeth + 1) * 2];
        for (int i = 0; i <= teeth; i++) {
            mouth[i * 2] = 0.34f + 0.32f * i / teeth;
            mouth[i * 2 + 1] = 0.69f + (i % 2 == 0 ? -0.03f : 0.035f);
        }
        ls.add(mouth);
        for (int s = -1; s <= 1; s += 2) {
            float bx = 0.5f + s * 0.17f;
            ls.add(new float[]{bx - s * 0.05f, 0.27f, bx + s * 0.04f, 0.05f + r.nextFloat() * 0.04f, bx + s * 0.08f, 0.25f});
        }
        for (int s = -1; s <= 1; s += 2) {
            float sx = 0.5f + s * 0.33f;
            ls.add(new float[]{sx, 0.58f, sx + s * 0.07f, 0.48f, sx + s * 0.12f, 0.55f, sx + s * 0.13f, 0.38f});
        }
        for (int s = -1; s <= 1; s += 2) {
            float lx = 0.5f + s * 0.12f;
            ls.add(new float[]{lx, 0.88f, lx, 0.98f, lx + s * 0.07f, 0.98f});
        }
        bossLines = ls.toArray(new float[0][]);
        bossBuilt = seed;
    }

    /** 낙서 대장: 벽지 한 장 위에 크레용으로 그린 몬스터. 선이 '부글부글' 떨리고, 맞을수록 선이 지워짐 */
    private void boss(Canvas c) {
        Board.Boss bs = b.boss;
        if (bs == null) return;
        if (bossBuilt != bs.seed) buildBoss(bs.seed);
        float frac = (float) Math.max(0, Math.min(1, g.bossHp / bs.max));
        float jx = bs.shake > 0 ? (float) Math.sin(t * 80) * bs.shake * 12 * d : 0;
        float W = bs.w, H = bs.h, x0 = bs.x - W / 2 + jx, y0 = bs.y;
        int col = CRAYON[(g.layer / 10) % CRAYON.length];
        c.save();
        c.rotate((float) Math.sin(t * 1.3) * 2.2f, bs.x, y0 + H / 2);
        // 종이 한 장(가장자리 들쭉날쭉) + 그림자 + 테이프
        Random g2 = new Random(bs.seed);
        path.rewind();
        int n = 10;
        for (int i = 0; i <= n; i++) { float px = x0 + W * i / n, py = y0 + (g2.nextFloat() - 0.5f) * 3 * d; if (i == 0) path.moveTo(px, py); else path.lineTo(px, py); }
        for (int i = 1; i <= n; i++) path.lineTo(x0 + W + (g2.nextFloat() - 0.5f) * 3 * d, y0 + H * i / n);
        for (int i = n - 1; i >= 0; i--) path.lineTo(x0 + W * i / n, y0 + H + (g2.nextFloat() - 0.5f) * 3 * d);
        for (int i = n - 1; i > 0; i--) path.lineTo(x0 + (g2.nextFloat() - 0.5f) * 3 * d, y0 + H * i / n);
        path.close();
        c.save();
        c.translate(3 * d, 5 * d);
        fill.setColor(0x33201008);
        c.drawPath(path, fill);
        c.restore();
        // 스케치북 종이: 크림색 + 옅은 파란 줄
        fill.setColor(0xFFFBF6EA);
        c.drawPath(path, fill);
        line.setColor(0x229FB8D8);
        line.setStrokeWidth(Math.max(1, 0.8f * d));
        for (float ly = y0 + 18 * d; ly < y0 + H - 4 * d; ly += 11 * d) c.drawLine(x0 + 3 * d, ly, x0 + W - 3 * d, ly, line);
        line.setColor(0xCCFFFCF4);
        line.setStrokeWidth(1.6f * d);
        c.drawPath(path, line);
        tape(c, x0 + 10 * d, y0 + 2 * d, 30 * d, 11 * d, -30, 0x99F6E7B0);
        tape(c, x0 + W - 10 * d, y0 + 2 * d, 30 * d, 11 * d, 30, 0x99F6E7B0);

        // 선 떨림: 1초에 8번 모양이 바뀜(손그림 애니메이션 느낌)
        int boil = (int) (t * 8);
        Random jr = new Random(boil * 131L + bs.seed);
        float jit = 1.1f * d;
        // 몸통 빗금 칠: 체력만큼 진함
        float[] body = bossLines[0];
        bodyPath.rewind();
        for (int i = 0; i < body.length; i += 2) {
            float px = x0 + body[i] * W + (jr.nextFloat() - 0.5f) * jit, py = y0 + body[i + 1] * H + (jr.nextFloat() - 0.5f) * jit;
            if (i == 0) bodyPath.moveTo(px, py); else bodyPath.lineTo(px, py);
        }
        bodyPath.close();
        // 등장: 크레용이 선을 하나씩 그려 나감(1.6초), 다 그리면 빗금 칠이 스며듦
        float reveal = Math.min(1, bs.age / 1.6f);
        float pen = reveal * bossLines.length;
        float hatch = Math.max(0, Math.min(1, (bs.age - 1.6f) / 0.5f));
        if (frac > 0 && hatch > 0) {
            c.save();
            c.clipPath(bodyPath);
            crayon.setColor(Poly.alpha(col, (0.32f * frac + 0.05f) * hatch));
            crayon.setStrokeWidth(2.4f * d);
            for (float s = -H; s < W + H; s += 7 * d) c.drawLine(x0 + s, y0 + H, x0 + s + H * 0.7f, y0, crayon);
            c.restore();
        }
        int visible = (int) Math.ceil(bossLines.length * frac);
        for (int li = 0; li < bossLines.length; li++) {
            float[] pl = bossLines[li];
            boolean on = li < visible;
            if (reveal < 1 && li >= pen) break;
            int pts = pl.length / 2;
            float part = reveal < 1 && li == (int) pen ? pen - li : 1;
            float upto = 1 + (pts - 1) * part;
            path.rewind();
            float tipX = 0, tipY = 0;
            for (int i = 0; i < pts; i++) {
                float px = x0 + pl[i * 2] * W + (jr.nextFloat() - 0.5f) * jit, py = y0 + pl[i * 2 + 1] * H + (jr.nextFloat() - 0.5f) * jit;
                if (i > upto) break;
                if (i + 1 > upto && i > 0) {
                    // 마지막 점은 중간까지만
                    float q = upto - (i - 1);
                    float[] lp = {x0 + pl[i * 2 - 2] * W, y0 + pl[i * 2 - 1] * H};
                    px = lp[0] + (px - lp[0]) * q;
                    py = lp[1] + (py - lp[1]) * q;
                }
                if (i == 0) path.moveTo(px, py); else path.lineTo(px, py);
                tipX = px; tipY = py;
            }
            if (part < 1) crayonTip(c, tipX, tipY, col);
            if (on) {
                crayon.setColor(Poly.alpha(col, 0.92f));
                crayon.setStrokeWidth(3.4f * d);
                c.drawPath(path, crayon);
                crayon.setColor(Poly.alpha(Poly.shade(col, 0.75f), 0.5f));
                crayon.setStrokeWidth(1.4f * d);
                c.save();
                c.translate(0.8f * d, 0.6f * d);
                c.drawPath(path, crayon);
                c.restore();
            } else {
                // 지우개로 문지른 자국
                crayon.setColor(Poly.alpha(col, 0.13f));
                crayon.setStrokeWidth(5f * d);
                c.drawPath(path, crayon);
            }
        }
        // 눈동자: 가장 가까운 종이공을 쳐다봄, 가끔 깜빡
        if (visible > 2 && reveal >= 1) {
            Board.Ball near = null;
            float bd = Float.MAX_VALUE;
            for (Board.Ball ball : b.balls) {
                float dd = Math.abs(ball.x - bs.x) + Math.abs(ball.y - (y0 + H / 2));
                if (dd < bd) { bd = dd; near = ball; }
            }
            boolean blink = (t % 3.7) < 0.12;
            for (int s = 1; s <= 2; s++) {
                float[] eye = bossLines[s];
                float ex = 0, ey = 0;
                for (int i = 0; i < 24; i += 2) { ex += eye[i]; ey += eye[i + 1]; }
                ex = x0 + ex / 12 * W;
                ey = y0 + ey / 12 * H;
                float lx = 0, ly = 0;
                if (near != null) {
                    float dx = near.x - ex, dy = near.y - ey, l = (float) Math.hypot(dx, dy) + 1;
                    lx = dx / l * W * 0.03f;
                    ly = dy / l * H * 0.035f;
                }
                fill.setColor(Poly.alpha(Poly.shade(col, 0.55f), 0.95f));
                if (blink) c.drawRect(ex - W * 0.05f, ey - 1.2f * d, ex + W * 0.05f, ey + 1.2f * d, fill);
                else c.drawCircle(ex + lx, ey + ly, W * 0.032f, fill);
            }
        }
        // 체력: 종이 위쪽에 크레용 막대
        float hx0 = x0 + W * 0.2f, hx1 = x0 + W * 0.8f, hy = y0 + 9 * d;
        crayon.setColor(Poly.alpha(INK, 0.25f));
        crayon.setStrokeWidth(3f * d);
        c.drawLine(hx0, hy, hx1, hy, crayon);
        crayon.setColor(Poly.alpha(col, 0.9f));
        if (frac > 0) c.drawLine(hx0, hy, hx0 + (hx1 - hx0) * frac, hy, crayon);
        c.restore();
    }

    /** 낙서를 그리는 크레용 한 자루(종이 띠를 두름) */
    private void crayonTip(Canvas c, float x, float y, int col) {
        c.save();
        c.translate(x, y);
        c.rotate(-35);
        float L = 26 * d, W2 = 3.4f * d;
        fill.setColor(0x33201008);
        c.drawRect(2 * d, -W2 + 3 * d, L + 2 * d, W2 + 3 * d, fill);
        Poly.tri(c, fill, 0, 0, 5 * d, -W2, 5 * d, W2, Poly.shade(col, 0.8f));
        fill.setColor(col);
        c.drawRect(5 * d, -W2, L, W2, fill);
        fill.setColor(0xFFFBF6EA);
        c.drawRect(9 * d, -W2, L - 4 * d, W2, fill);
        line.setColor(Poly.alpha(col, 0.6f));
        line.setStrokeWidth(Math.max(1, 0.8f * d));
        c.drawLine(11 * d, 0, L - 6 * d, 0, line);
        c.restore();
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
        int e = g.boatEnh;
        if (e > 0) {
            // 강화한 배: 돛에 색 띠(단계만큼), 돛대 끝에 작은 깃발과 +숫자
            int col = e >= 7 ? 0xFFF2C14E : e >= 4 ? 0xFFB9A7E8 : 0xFF9FE3CF;
            for (int i = 0; i < Math.min(3, (e + 2) / 3); i++) {
                float k = 0.25f + i * 0.2f, half = bw * 0.26f * (1 - k);
                line.setColor(Poly.alpha(col, 0.85f));
                line.setStrokeWidth(Math.max(1, 1.4f * d));
                c.drawLine(x - half, y - bh * 1.05f * k, x + half, y - bh * 1.05f * k, line);
            }
            float mt = y - bh * 1.05f, fh = bh * 0.32f;
            line.setColor(0x66000000);
            c.drawLine(x, mt, x, mt - fh * 1.3f, line);
            float wave = (float) Math.sin(t * 6) * fh * 0.15f;
            Poly.tri(c, fill, x, mt - fh * 1.3f, x, mt - fh * 0.5f, x + fh * 1.3f, mt - fh * 0.9f + wave, col);
            tp.setTextAlign(Paint.Align.LEFT);
            tp.setTextSize(10 * d);
            tp.setColor(INK);
            c.drawText("+" + e, x + fh * 1.5f, mt - fh * 0.5f, tp);
            tp.setTextAlign(Paint.Align.CENTER);
        }
        c.restore();
    }

    /** 구겨진 종이공: 면마다 밝기가 다른 조각 + 주름 선 */
    private void balls(Canvas c) {
        float r = b.ballR;
        for (Board.Ball ball : b.balls) {
            float a = ball.life >= 0 ? Math.min(1, ball.life / 0.6f) : 1;
            if (!ball.tap && !ball.shard && g.ballEnh > 0) enhGlow(c, ball.x, ball.y, r);
            if (ball.kind != Bricks.BALL || ball.shard) {
                for (int i = 3; i >= 1; i--) {
                    float k = i * 0.016f;
                    fill.setColor(Poly.alpha(0xFFFFFDF6, 0.14f * a * (4 - i) / 3f));
                    c.drawCircle(ball.x - ball.vx * k, ball.y - ball.vy * k, r * (1 - 0.14f * i), fill);
                }
                if (ball.kind == Bricks.CRANE) crane(c, ball, r, a);
                else if (ball.kind == Bricks.DDAKJI) ddakji(c, ball, r, a);
                else star(c, ball, ball.shard ? r * 0.7f : r * 1.25f, a);
                continue;
            }
            // 빠르게 날 때 남는 잔상(연한 종이 빛)
            for (int i = 3; i >= 1; i--) {
                float k = i * 0.016f;
                fill.setColor(Poly.alpha(ball.tap ? 0xFFFFF1C2 : 0xFFFFFDF6, 0.16f * a * (4 - i) / 3f));
                c.drawCircle(ball.x - ball.vx * k, ball.y - ball.vy * k, r * (1 - 0.14f * i), fill);
            }
            fill.setColor(Poly.alpha(0xFF201008, 0.12f * a));
            c.drawCircle(ball.x + r * 0.6f, ball.y + r * 0.85f, r * 1.12f, fill);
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
            fill.setColor(Poly.alpha(0xFFFFFFFF, 0.75f * a));
            c.drawCircle(ball.x - r * 0.38f, ball.y - r * 0.42f, r * 0.17f, fill);
            line.setColor(Poly.alpha(0xFF5B4B3A, 0.22f * a));
            c.drawCircle(ball.x, ball.y, r * 0.98f, line);
        }
    }

    /** 강화한 공 둘레 빛: +1~3 민트, +4~6 라벤더, +7 금박(반짝이 돎) */
    private void enhGlow(Canvas c, float x, float y, float r) {
        int e = g.ballEnh;
        int col = e >= 7 ? 0xFFF2C14E : e >= 4 ? 0xFFB9A7E8 : 0xFF9FE3CF;
        float pulse = 1.32f + 0.08f * (float) Math.sin(t * 5);
        fill.setColor(Poly.alpha(col, 0.16f + 0.03f * e));
        c.drawCircle(x, y, r * pulse, fill);
        line.setColor(Poly.alpha(col, 0.55f));
        line.setStrokeWidth(Math.max(1, (0.6f + 0.15f * e) * d));
        c.drawCircle(x, y, r * 1.12f, line);
        if (e >= 7) {
            for (int i = 0; i < 2; i++) {
                double an = t * 3 + i * Math.PI;
                twinkle(c, x + (float) Math.cos(an) * r * 1.5f, y + (float) Math.sin(an) * r * 1.5f, 2.6f * d, 0xFFFFF3B8, 0.9f);
            }
        }
    }

    /** 네 갈래 반짝이 */
    private void twinkle(Canvas c, float x, float y, float s, int col, float a) {
        path.rewind();
        path.moveTo(x, y - s * 1.6f);
        path.quadTo(x, y, x + s * 1.6f, y);
        path.quadTo(x, y, x, y + s * 1.6f);
        path.quadTo(x, y, x - s * 1.6f, y);
        path.quadTo(x, y, x, y - s * 1.6f);
        path.close();
        fill.setColor(Poly.alpha(col, a));
        c.drawPath(path, fill);
    }

    /** 종이학: 날아가는 쪽을 보고 날개를 파닥임. 분홍 색종이, 면마다 밝기 다르게 */
    private void crane(Canvas c, Board.Ball ball, float r, float a) {
        float ang = (float) Math.toDegrees(Math.atan2(ball.vy, ball.vx));
        float flap = (float) Math.sin(t * 16 + ball.spin);
        int col = 0xFFF08CA4;
        c.save();
        c.translate(ball.x, ball.y);
        fill.setColor(Poly.alpha(0xFF201008, 0.18f * a));
        c.drawOval(-r * 0.9f + r * 0.4f, r * 0.5f, r * 0.9f + r * 0.4f, r * 1.1f, fill);
        c.rotate(ang);
        float s = r * 1.45f;
        // 꼬리·목(뒤·앞으로 뾰족)
        Poly.tri(c, fill, -s * 0.5f, 0, -s * 1.5f, -s * 0.55f, -s * 0.2f, s * 0.12f, Poly.alpha(Poly.shade(col, 0.92f), a));
        Poly.tri(c, fill, s * 0.5f, 0, s * 1.25f, -s * 0.6f, s * 0.25f, s * 0.12f, Poly.alpha(Poly.shade(col, 0.95f), a));
        Poly.tri(c, fill, s * 1.25f, -s * 0.6f, s * 1.55f, -s * 0.48f, s * 1.18f, -s * 0.42f, Poly.alpha(Poly.shade(col, 0.8f), a));
        // 몸통(마름모 두 면)
        Poly.tri(c, fill, -s * 0.7f, 0, s * 0.7f, 0, 0, -s * 0.32f, Poly.alpha(Poly.shade(col, 1.06f), a));
        Poly.tri(c, fill, -s * 0.7f, 0, s * 0.7f, 0, 0, s * 0.32f, Poly.alpha(Poly.shade(col, 0.86f), a));
        // 날개: 위로 접었다 폈다(한쪽은 위, 한쪽은 아래로 보이게 납작하게)
        float wy = -s * (0.25f + 1.05f * (0.5f + 0.5f * flap));
        Poly.tri(c, fill, -s * 0.35f, -s * 0.05f, s * 0.35f, -s * 0.05f, -s * 0.1f, wy, Poly.alpha(Poly.shade(col, 1.12f), a));
        Poly.tri(c, fill, -s * 0.1f, wy, s * 0.35f, -s * 0.05f, s * 0.05f, wy * 0.6f, Poly.alpha(Poly.shade(col, 0.97f), a));
        Poly.tri(c, fill, -s * 0.35f, s * 0.05f, s * 0.35f, s * 0.05f, -s * 0.05f, -wy * 0.55f, Poly.alpha(Poly.shade(col, 0.78f), a));
        line.setColor(Poly.alpha(0xFF8A4A5A, 0.35f * a));
        line.setStrokeWidth(Math.max(1, 0.6f * d));
        c.drawLine(-s * 0.7f, 0, s * 0.7f, 0, line);
        if (ball.pierce > 0) {
            fill.setColor(Poly.alpha(0xFFFFFFFF, 0.8f * a));
            c.drawCircle(s * 1.1f, -s * 0.5f, s * 0.07f, fill);
        }
        c.restore();
    }

    /** 딱지: 두 색 종이를 엇갈려 접은 네모. 천천히 돌고 그림자가 짙음 */
    private void ddakji(Canvas c, Board.Ball ball, float r, float a) {
        float s = r * 1.05f;
        c.save();
        c.translate(ball.x, ball.y);
        fill.setColor(Poly.alpha(0xFF201008, 0.28f * a));
        c.drawRect(-s + r * 0.4f, -s + r * 0.6f, s + r * 0.4f, s + r * 0.6f, fill);
        c.rotate((float) Math.toDegrees(ball.spin * 0.35f));
        int A = 0xFF7FA7E0, B = 0xFFE58F8F;
        Poly.tri(c, fill, 0, 0, -s, -s, s, -s, Poly.alpha(Poly.shade(A, 1.08f), a));
        Poly.tri(c, fill, 0, 0, s, -s, s, s, Poly.alpha(Poly.shade(B, 0.98f), a));
        Poly.tri(c, fill, 0, 0, s, s, -s, s, Poly.alpha(Poly.shade(A, 0.84f), a));
        Poly.tri(c, fill, 0, 0, -s, s, -s, -s, Poly.alpha(Poly.shade(B, 1.1f), a));
        line.setColor(Poly.alpha(0xFF3A3050, 0.35f * a));
        line.setStrokeWidth(Math.max(1, 0.7f * d));
        c.drawLine(-s, -s, s, s, line);
        c.drawLine(s, -s, -s, s, line);
        line.setColor(Poly.alpha(0xFFFFFFFF, 0.55f * a));
        c.drawRect(-s * 0.94f, -s * 0.94f, s * 0.94f, s * 0.94f, line);
        line.setColor(Poly.alpha(0xFF3A3050, 0.3f * a));
        c.drawRect(-s, -s, s, s, line);
        c.restore();
    }

    /** 종이별: 다섯 뿔 색종이 별, 뿔마다 밝은 면·어두운 면 */
    private void star(Canvas c, Board.Ball ball, float r, float a) {
        int col = ball.shard ? 0xFFFFE08A : 0xFFF6D86B;
        c.save();
        c.translate(ball.x, ball.y);
        fill.setColor(Poly.alpha(0xFF201008, 0.18f * a));
        c.drawCircle(r * 0.35f, r * 0.5f, r * 0.75f, fill);
        c.rotate((float) Math.toDegrees(ball.spin));
        for (int i = 0; i < 5; i++) {
            double ao = -Math.PI / 2 + i * Math.PI * 2 / 5;
            double al = ao - Math.PI / 5, ar = ao + Math.PI / 5;
            float ox = (float) Math.cos(ao) * r, oy = (float) Math.sin(ao) * r;
            float lx = (float) Math.cos(al) * r * 0.45f, ly = (float) Math.sin(al) * r * 0.45f;
            float rx = (float) Math.cos(ar) * r * 0.45f, ry = (float) Math.sin(ar) * r * 0.45f;
            Poly.tri(c, fill, 0, 0, lx, ly, ox, oy, Poly.alpha(Poly.shade(col, 1.08f), a));
            Poly.tri(c, fill, 0, 0, ox, oy, rx, ry, Poly.alpha(Poly.shade(col, 0.86f), a));
        }
        c.restore();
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
                    if (flip >= 0 && Bricks.isBoss(f.layer) && f.seed < 0) {
                        fill.setColor(Poly.alpha(0xFFFBF6EA, a));
                        c.drawPath(path, fill);
                        crayon.setColor(Poly.alpha(CRAYON[(f.layer / 10) % CRAYON.length], 0.85f * a));
                        crayon.setStrokeWidth(2.6f * d);
                        c.drawLine(-hw * 0.6f, -hh * 0.2f, hw * 0.5f, hh * 0.3f, crayon);
                    } else if (flip >= 0) {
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
                float pop = 1 + 0.45f * Math.max(0, 1 - f.t / 0.14f);
                c.save();
                c.scale(pop, pop, f.x, f.y);
                c.rotate(((f.s.hashCode() & 7) - 3.5f) * 1.5f, f.x, f.y);
                tp.setTextSize((f.seed == 1 ? 17 : 12) * d);
                tp.setColor(Poly.alpha(0xFFFFFDF6, a));
                c.drawText(f.s, f.x + d, f.y + d, tp);
                tp.setColor(Poly.alpha(f.seed == 1 ? 0xFFD9576B : INK, a));
                c.drawText(f.s, f.x, f.y, tp);
                c.restore();
            } else if (f.kind == 4) {
                // 연필로 '탁' 그은 짧은 선들이 튀어 나감
                float k = f.t / f.life;
                Random g2 = new Random(f.seed);
                line.setColor(Poly.alpha(INK, 0.7f * (1 - k)));
                line.setStrokeWidth(1.5f * d);
                for (int i = 0; i < 6; i++) {
                    double an = i * Math.PI / 3 + g2.nextFloat() * 0.6f;
                    float r0 = (4 + 12 * k) * d, r1 = r0 + (4 + 4 * g2.nextFloat()) * d * (1 - 0.5f * k);
                    float ca = (float) Math.cos(an), sa = (float) Math.sin(an);
                    c.drawLine(f.x + ca * r0, f.y + sa * r0, f.x + ca * r1, f.y + sa * r1, line);
                }
            } else if (f.kind == 5) {
                // 찢기는 순간: 칸 둘레가 들쭉날쭉 하얗게 번쩍하며 퍼짐
                float k = f.t / f.life, e = 1 + 0.18f * k;
                float cx = f.x + f.sw / 2, cy = f.y + f.sh / 2, hw = f.sw / 2 * e, hh = f.sh / 2 * e;
                Random g2 = new Random(f.seed);
                path.rewind();
                int n = 16;
                for (int i = 0; i < n; i++) {
                    float u = i / (float) n * 4, j = (g2.nextFloat() - 0.5f) * 3 * d;
                    float px, py;
                    if (u < 1) { px = cx - hw + 2 * hw * u; py = cy - hh + j; }
                    else if (u < 2) { px = cx + hw + j; py = cy - hh + 2 * hh * (u - 1); }
                    else if (u < 3) { px = cx + hw - 2 * hw * (u - 2); py = cy + hh + j; }
                    else { px = cx - hw + j; py = cy + hh - 2 * hh * (u - 3); }
                    if (i == 0) path.moveTo(px, py); else path.lineTo(px, py);
                }
                path.close();
                line.setColor(Poly.alpha(0xFFFFFDF6, 0.95f * (1 - k)));
                line.setStrokeWidth((3.2f - 2.2f * k) * d);
                c.drawPath(path, line);
            } else if (f.kind == 7) {
                fill.setColor(Poly.alpha(CRAYON[(f.layer / 10) % CRAYON.length], 0.8f * a));
                c.drawCircle(f.x, f.y, f.sw, fill);
            } else if (f.kind == 6) {
                // 뜯겨 나온 종이 섬유 한 가닥
                c.save();
                c.translate(f.x, f.y);
                c.rotate(f.rot);
                path.rewind();
                path.moveTo(-f.sw / 2, 0);
                path.quadTo(0, (float) Math.sin(f.t * 5 + f.ph) * 3 * d, f.sw / 2, 0);
                line.setColor(Poly.alpha(0xFFB9AA92, 0.8f * a));
                line.setStrokeWidth(Math.max(1, 0.8f * d));
                c.drawPath(path, line);
                c.restore();
            } else if (f.kind == 8) {
                // 수채 물 얼룩: 겹친 동그라미가 퍼지며 옅어지고, 가장자리가 진하게 남음
                float k = f.t / f.life, e = 1 - (1 - k) * (1 - k);
                float rr = f.sw * (0.3f + 0.7f * e);
                Random g2 = new Random(f.seed);
                for (int i = 0; i < 5; i++) {
                    float ox = (g2.nextFloat() - 0.5f) * rr * 0.6f, oy = (g2.nextFloat() - 0.5f) * rr * 0.4f;
                    float q = rr * (0.55f + g2.nextFloat() * 0.35f);
                    fill.setColor(Poly.alpha(0xFF7FB6E0, 0.22f * (1 - k)));
                    c.drawCircle(f.x + ox, f.y + oy, q, fill);
                    line.setColor(Poly.alpha(0xFF4F86BF, 0.28f * (1 - k)));
                    line.setStrokeWidth(Math.max(1, 1.3f * d));
                    c.drawCircle(f.x + ox, f.y + oy, q, line);
                }
            } else if (f.kind == 9) {
                // 물방울: 떨어지며 길쭉해짐
                float st = Math.min(2.2f, 1 + f.vy / (300 * d));
                fill.setColor(Poly.alpha(0xFF6FA6D8, 0.75f * a));
                c.drawOval(f.x - f.sw * 0.7f, f.y - f.sw * st, f.x + f.sw * 0.7f, f.y + f.sw * 0.6f, fill);
                fill.setColor(Poly.alpha(0xFFFFFFFF, 0.7f * a));
                c.drawCircle(f.x - f.sw * 0.25f, f.y - f.sw * 0.2f, f.sw * 0.22f, fill);
            } else if (f.kind == 10) {
                // 튕겨 나간 압정: 빙글빙글, 바늘이 반짝
                c.save();
                c.translate(f.x, f.y);
                c.rotate(f.rot);
                line.setColor(Poly.alpha(0xFFB8BEC6, a));
                line.setStrokeWidth(Math.max(1, 1.2f * d));
                c.drawLine(0, 0, 0, f.sw * 2.4f, line);
                c.restore();
                c.save();
                c.translate(f.x, f.y);
                pin(c, 0, 0, f.sw);
                c.restore();
            } else if (f.kind == 11) {
                // 뜯김 충격: 들쭉날쭉 종이 결이 바깥으로 퍼짐
                float k = f.t / f.life;
                Random g2 = new Random(f.seed);
                line.setColor(Poly.alpha(0xFFFFFDF6, 0.9f * (1 - k)));
                line.setStrokeWidth((2.6f - 1.6f * k) * d);
                int n = 11;
                path.rewind();
                for (int i = 0; i <= n; i++) {
                    double an = i * Math.PI * 2 / n;
                    float rr = f.sw * (0.25f + 0.6f * k) * (i % 2 == 0 ? 1 : 0.78f + g2.nextFloat() * 0.1f);
                    float px = f.x + (float) Math.cos(an) * rr, py = f.y + (float) Math.sin(an) * rr;
                    if (i == 0) path.moveTo(px, py); else path.lineTo(px, py);
                }
                c.drawPath(path, line);
                line.setColor(Poly.alpha(INK, 0.45f * (1 - k)));
                line.setStrokeWidth(1.3f * d);
                for (int i = 0; i < 8; i++) {
                    double an = i * Math.PI / 4 + g2.nextFloat() * 0.4f;
                    float r0 = f.sw * (0.35f + 0.55f * k), r1 = r0 + f.sw * 0.14f;
                    c.drawLine(f.x + (float) Math.cos(an) * r0, f.y + (float) Math.sin(an) * r0,
                            f.x + (float) Math.cos(an) * r1, f.y + (float) Math.sin(an) * r1, line);
                }
            } else if (f.kind == 12) {
                // 종이별이 갈라질 때 반짝
                float k = f.t / f.life;
                Random g2 = new Random(f.seed);
                for (int i = 0; i < 4; i++) {
                    double an = i * Math.PI / 2 + g2.nextFloat();
                    float rr = f.sw * k;
                    twinkle(c, f.x + (float) Math.cos(an) * rr, f.y + (float) Math.sin(an) * rr, 2.4f * d * (1 - k * 0.5f), 0xFFFFE9A0, 1 - k);
                }
            } else if (f.kind == 14) {
                doodleHalf(c, f, a);
            } else if (f.kind == 15) {
                stamp(c, f, a);
            } else if (f.kind == 16) {
                // 가위 자국: 가운데서 양끝으로 점선이 뻗고, 가위가 오른쪽으로 달려감
                float k = Math.min(1, f.t / (f.life * 0.6f));
                float half = (b.fw) * k;
                line.setColor(Poly.alpha(INK, 0.75f * (1 - Math.max(0, (f.t / f.life - 0.6f) / 0.4f))));
                line.setStrokeWidth(1.8f * d);
                float dash = 6 * d;
                for (float x = f.x - half; x < f.x + half; x += dash * 1.7f) {
                    if (x < b.fx || x > b.fx + b.fw) continue;
                    c.drawLine(x, f.y, Math.min(x + dash, b.fx + b.fw), f.y, line);
                }
                float sxp = Math.min(b.fx + b.fw - 8 * d, f.x + half);
                scissors(c, sxp, f.y, 7 * d);
            } else if (f.kind == 3) {
                // 연필로 그린 동그라미가 퍼짐
                float k = f.t / f.life;
                line.setColor(Poly.alpha(INK, 0.6f * (1 - k)));
                line.setStrokeWidth(1.6f * d);
                c.drawCircle(f.x, f.y, (6 + 18 * k) * d, line);
            }
        }
    }

    /** 10겹 기념 도장: 크게 내려와 '쾅' 찍히고 잉크가 번진 동그라미 + 날짜 */
    private void stamp(Canvas c, Fx f, float a) {
        float k = Math.min(1, f.t / 0.16f);
        float sc = 1 + (1 - k) * 1.4f;
        float r = 46 * d;
        int ink = 0xFFD9576B;
        c.save();
        c.translate(f.x, f.y);
        c.rotate(-12);
        c.scale(sc, sc);
        float al = a * (0.35f + 0.65f * k);
        if (k >= 1) {
            // 찍힌 자리 종이가 살짝 눌린 그늘
            fill.setColor(Poly.alpha(0xFF201008, 0.08f * a));
            c.drawCircle(1.5f * d, 2 * d, r * 1.05f, fill);
        }
        fill.setColor(Poly.alpha(0xFFFFF7EC, 0.75f * al));
        c.drawCircle(0, 0, r, fill);
        crayon.setColor(Poly.alpha(ink, 0.85f * al));
        crayon.setStrokeWidth(3.4f * d);
        c.drawCircle(0, 0, r, crayon);
        crayon.setStrokeWidth(1.4f * d);
        c.drawCircle(0, 0, r * 0.82f, crayon);
        tp.setColor(Poly.alpha(ink, 0.9f * al));
        tp.setTextSize(21 * d);
        c.drawText(f.s, 0, 3 * d, tp);
        tp.setTextSize(10 * d);
        c.drawText("기념 · " + Bricks.day(f.seed), 0, 19 * d, tp);
        tp.setTextSize(9 * d);
        c.drawText("벽지 벗기기", 0, -20 * d, tp);
        c.restore();
    }

    /** 낙서 대장을 쓰러뜨렸을 때 둘로 찢긴 종이 반쪽: 크레용 그림 반쪽이 남아 있고 구겨지며 떨어짐 */
    private void doodleHalf(Canvas c, Fx f, float a) {
        if (bossBuilt != f.seed) buildBoss(f.seed);
        float W = f.sw, H = f.sh, sd = f.ph, k = f.t / f.life;
        float sc = 1 - 0.35f * k;
        int col = CRAYON[(f.layer / 10) % CRAYON.length];
        c.save();
        c.translate(f.x, f.y);
        c.rotate(f.rot);
        c.scale(sc, sc);
        // 반쪽 모양: 가운데 찢긴 변은 들쭉날쭉
        Random g2 = new Random(f.seed * 7L);
        path.rewind();
        float outer = sd * W / 2;
        path.moveTo(0, -H / 2);
        path.lineTo(outer, -H / 2);
        path.lineTo(outer, H / 2);
        path.lineTo(0, H / 2);
        int n = 12;
        for (int i = n - 1; i > 0; i--) path.lineTo((g2.nextFloat() - 0.5f) * 10 * d + sd * 3 * d, -H / 2 + H * i / n);
        path.close();
        c.save();
        c.translate(3 * d, 5 * d);
        fill.setColor(Poly.alpha(0xFF201008, 0.2f * a));
        c.drawPath(path, fill);
        c.restore();
        fill.setColor(Poly.alpha(0xFFFBF6EA, a));
        c.drawPath(path, fill);
        c.save();
        c.clipPath(path);
        crayon.setColor(Poly.alpha(col, 0.85f * a));
        crayon.setStrokeWidth(3.2f * d);
        for (float[] pl : bossLines) {
            path.rewind();
            for (int i = 0; i < pl.length; i += 2) {
                float px = (pl[i] - 0.5f) * W, py = (pl[i + 1] - 0.5f) * H;
                if (i == 0) path.moveTo(px, py); else path.lineTo(px, py);
            }
            c.drawPath(path, crayon);
        }
        c.restore();
        // 구김 선이 점점 늘어남
        line.setColor(Poly.alpha(0xFF000000, 0.18f * a * k));
        line.setStrokeWidth(Math.max(1, 0.8f * d));
        for (int i = 0; i < 4; i++) {
            float y1 = (g2.nextFloat() - 0.5f) * H, y2 = (g2.nextFloat() - 0.5f) * H;
            c.drawLine(0, y1, outer, y2, line);
        }
        c.restore();
    }

    /** 겹 통째 벗김: 옛 벽지 한 장이 위에서부터 둥글게 말리며 벗겨지고 그 밑에 새 무늬가 드러남 */
    private void peelSheet(Canvas c) {
        if (peelT < 0) return;
        float k = Math.min(1, peelT / PEEL_SEC);
        float e = k * k * (3 - 2 * k);
        float curl = 48 * d;
        float edge = -curl + (h + curl * 2.2f) * e;
        float l = -w * 0.1f, r = w * 1.1f;
        c.save();
        c.clipOutRect(band);
        // 아직 붙어 있는 옛 벽지(벗기기 전 벽 캐시를 그대로, 비스듬한 선 아래만)
        if (peelBm == null) peelBm = makeWall(peelFrom);
        m.setRotate(-3f, w / 2f, edge);
        float[] q = {l, edge, r, edge, r, h * 1.3f, l, h * 1.3f};
        m.mapPoints(q);
        path.rewind();
        path.moveTo(q[0], q[1]);
        path.lineTo(q[2], q[3]);
        path.lineTo(q[4], q[5]);
        path.lineTo(q[6], q[7]);
        path.close();
        c.save();
        c.clipPath(path);
        c.drawBitmap(peelBm, wallX(), 0, null);
        c.restore();
        c.rotate(-3f, w / 2f, edge);
        // 말린 부분이 드리운 그늘(위: 새 벽 위로, 아래: 아직 붙은 종이 위로)
        shade.setShader(new LinearGradient(0, edge - curl - 26 * d, 0, edge - curl + 2 * d, 0x00201008, 0x46201008, Shader.TileMode.CLAMP));
        c.drawRect(l, edge - curl - 26 * d, r, edge - curl + 2 * d, shade);
        shade.setShader(new LinearGradient(0, edge, 0, edge + 16 * d, 0x40201008, 0x00201008, Shader.TileMode.CLAMP));
        c.drawRect(l, edge, r, edge + 16 * d, shade);
        shade.setShader(null);
        // 말린 종이 뒷면: 원통 밝기 + 위쪽 끝은 뜯긴 듯 들쭉날쭉
        Random g2 = new Random(peelFrom * 31L + 7);
        path.rewind();
        path.moveTo(l, edge);
        path.lineTo(r, edge);
        int n = 30;
        for (int i = n; i >= 0; i--) path.lineTo(l + (r - l) * i / n, edge - curl + g2.nextFloat() * 3.5f * d);
        path.close();
        fill.setShader(new LinearGradient(0, edge, 0, edge - curl, new int[]{0xFFC4B69E, 0xFFF1E8DA, 0xFFFFFCF6, 0xFFE2D5C0},
                new float[]{0, 0.35f, 0.72f, 1}, Shader.TileMode.CLAMP));
        c.drawPath(path, fill);
        fill.setShader(null);
        line.setColor(0x30201008);
        line.setStrokeWidth(Math.max(1, 0.8f * d));
        c.drawLine(l, edge, r, edge, line);
        c.restore();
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
        c.drawText(Bricks.layerName(g.layer) + (b.boss == null ? " · " + g.boardName() : ""), tag.left + 14 * d, tag.top + 21 * d, tp);
        tp.setTextAlign(Paint.Align.RIGHT);
        tp.setColor(0xFF8A6A4A);
        c.drawText("껍질 " + Bricks.fmt(g.scraps), tag.right - 14 * d, tag.top + 21 * d, tp);
        tp.setTextAlign(Paint.Align.CENTER);
        // 진행: 남은 부분은 점선, 찢은 만큼은 실선
        float k = b.boss != null ? (float) Math.max(0, Math.min(1, 1 - g.bossHp / b.boss.max)) : Math.min(1, g.torn / (float) Bricks.quota(g.layer));
        float x0 = tag.left + 14 * d, x1 = tag.right - 14 * d, y = tag.bottom - 14 * d;
        line.setStrokeWidth(2.2f * d);
        line.setColor(b.boss != null ? CRAYON[(g.layer / 10) % CRAYON.length] : Patterns.ink(g.layer));
        c.drawLine(x0, y, x0 + (x1 - x0) * k, y, line);
        line.setStrokeWidth(1.2f * d);
        line.setColor(0x66705A44);
        for (float x = x0 + (x1 - x0) * k; x < x1; x += 6 * d) c.drawLine(x, y, Math.min(x1, x + 3 * d), y, line);
    }

    private void notes(Canvas c) {
        if (bannerT > 0 && banner != null) {
            float a = Math.min(1, Math.min(bannerT / 0.5f, (2.8f - bannerT) / 0.3f));
            note(c, bannerHead, banner, band.centerY(), a, -3);
        }
        if (recapT > 0 && recap != null) {
            float a = Math.min(1, recapT / 0.6f);
            note(c, "다녀오셨어요", recap, h * 0.72f, a, 2);
            recapSwatches(c, h * 0.72f + 27 * d, a);
        }
    }

    /** 다녀오셨어요 쪽지 밑에 붙인 벽지 견본: 지난 쪽지 뒤로 벗긴 겹들(없으면 지금 겹과 다음 겹) */
    private void recapSwatches(Canvas c, float top, float a) {
        int from = recapA, to = recapB;
        String head;
        int n;
        int first;
        if (to > from) {
            n = Math.min(5, to - from);
            first = to - n;
            head = (to - from) + "겹 벗겼어요";
        } else {
            n = 2;
            first = g.layer;
            head = "지금 겹 → 다음 겹";
        }
        float sw = 34 * d, sh = 24 * d, gap = 7 * d;
        float total = n * sw + (n - 1) * gap;
        float x0 = w / 2f - total / 2, y0 = top + 12 * d;
        c.save();
        c.rotate(2, w / 2f, top);
        tp.setTextSize(10 * d);
        tp.setColor(Poly.alpha(0xFF8A6A4A, a));
        c.drawText(head, w / 2f, top + 7 * d, tp);
        for (int i = 0; i < n; i++) {
            int lay = first + i;
            float x = x0 + i * (sw + gap), y = y0 + ((i * 5) % 3 - 1) * 1.5f * d;
            c.save();
            c.rotate(((lay * 37) % 7 - 3) * 1.6f, x + sw / 2, y + sh / 2);
            fill.setColor(Poly.alpha(0xFF201008, 0.18f * a));
            c.drawRect(x + 1.5f * d, y + 2.5f * d, x + sw + 1.5f * d, y + sh + 2.5f * d, fill);
            if (Bricks.isBoss(lay)) {
                fill.setColor(Poly.alpha(0xFFFBF6EA, a));
                c.drawRect(x, y, x + sw, y + sh, fill);
                crayon.setColor(Poly.alpha(CRAYON[(lay / 10) % CRAYON.length], 0.9f * a));
                crayon.setStrokeWidth(2f * d);
                c.drawCircle(x + sw / 2, y + sh / 2, sh * 0.3f, crayon);
            } else {
                BitmapShader s = pat.shader(lay);
                m.setTranslate(x, y);
                s.setLocalMatrix(m);
                fill.setColor(0xFF000000);
                fill.setShader(s);
                fill.setAlpha((int) (255 * a));
                c.drawRect(x, y, x + sw, y + sh, fill);
                fill.setShader(null);
                fill.setAlpha(255);
            }
            line.setColor(Poly.alpha(0xFFFFFDF6, 0.9f * a));
            line.setStrokeWidth(1.2f * d);
            c.drawRect(x, y, x + sw, y + sh, line);
            tape(c, x + sw / 2, y, sw * 0.55f, 7 * d, (i % 2 == 0 ? -6 : 7), Poly.alpha(0xFFF6E7B0, 0.7f * a));
            c.restore();
        }
        c.restore();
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
