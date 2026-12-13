package com.jh.garden;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

import com.jh.paperkit.PaperKit;

import java.util.Calendar;

/**
 * 종이 정원 배경화면 한 장면(연결 규칙 2번: size·xOff·step·draw·lively·tap·locked·probe·showRecap).
 * 그림(공용 PaperKit, 종이 바다 v10과 같은 기법): 계절 색 몽환 하늘 + 번지는 빛 + 오린 종이 언덕 세 겹
 * (먼 언덕은 초점 흐림, 가까운 종이는 물감 번짐·섬유·흰 단면) + 맨 앞 언덕에 꽃 다섯 송이 + 종이결
 * + 매 프레임 빛 알갱이(보케)·흙 위 일렁이는 햇살·맨 앞 흐린 풀잎.
 * 밤(19시~6시)엔 하늘이 남색이 되고 반딧불이가 떠다닌다. 계절은 달로(봄 3~5 · 여름 6~8 · 가을 9~11 · 겨울 12~2).
 * 빈 곳 톡 = 물 주기(종이 물방울이 꽃 위로 떨어짐), 콤보 12마다 꽃비. 위쪽 꼬리표 톡 = 게임 화면.
 * 홈 화면 아이콘 줄(위·아래)은 비워 두고 가운데 띠에 꽃이 자란다.
 * v4: 꽃이 화면 끝에서 잘리지 않게 여백을 꽃 크기에 맞추고, 6칸부터는 뒷줄을 하나 더 둔다(홀수 칸이 뒷줄).
 *  손맛: 필 때 통통 튀는 늘었다 줄기 + 반짝이, 씨앗 남길 때 꽃잎이 꼬리표로 날아감(+30), 새 칸·고른 씨앗은 새싹이 돋는 연출.
 *  계절감: 봄 꽃잎·여름 홀씨·가을 낙엽·겨울 눈이 날린다. 날마다 정해지는 비 오는 날(겨울엔 함박눈)엔 하늘이 흐리고 꽃이 1.5배 빨리 자란다.
 *  꾸미기: 고른 울타리(꽃 뒤)·화분(꽃 밑동)을 그린다.
 */
public final class GardenScene {
    public static final int TAP_NONE = 0, TAP_ACT = 1, TAP_MENU = 2;
    static final float PAD = 0.12f;
    public static final String[] SEASONS = {"봄", "여름", "가을", "겨울"};

    public final Garden g;
    final float d;
    public int w, h;
    public float xOff = 0.5f;
    public boolean locked;
    public String probe;
    public int lastCombo;
    public float lastPan = 0.5f;
    public boolean releaseNow;
    /** 시험용 고정 값(-1이면 시계를 따름) */
    public int month = -1, hour = -1, weatherFix = -1;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF tag = new RectF();
    private final FlowerArt art;
    private Bitmap back;
    private PaperKit.Brush brush;
    private final PaperKit.Focus far = new PaperKit.Focus(), leaf = new PaperKit.Focus();
    private final PaperKit.Bokeh bokeh = new PaperKit.Bokeh(12, 41, 0xFFFFF4E6, 0xFFFFD9E6, 0xFFE6F7C8);
    private final PaperKit.Caustics sun = new PaperKit.Caustics();
    private boolean leafReady, leafNight;
    private int backKey = -1, season, weather;
    private boolean night;
    private double t, recapLeft, clockLeft;
    private String recap;
    /** 물방울: x, y, vy, 나이(초) */
    private final float[][] drops = new float[24][4];
    private int dropN;
    private final float[] pop = new float[Garden.MAX_SLOTS], sprout = new float[Garden.MAX_SLOTS];
    /** 효과 조각: x, y, vx, vy, 나이, 수명, 종류(0 반짝이 · 1 꼬리표로 나는 꽃잎 · 2 흙 부스러기), 색 */
    private final float[][] fx = new float[48][8];
    private int fxN;
    /** 떠오르는 글자(+30): x, y, 나이 */
    private final float[][] pops = new float[4][3];
    private final String[] popText = new String[4];
    private int popN;
    private float tapBob;

    public GardenScene(Garden g, float density) {
        this.g = g;
        this.d = density;
        art = new FlowerArt(p, density);
        tp.setTypeface(Font.loaded());
        tp.setTextAlign(Paint.Align.CENTER);
        for (float[] r : drops) r[3] = 99;
        for (float[] r : fx) r[4] = r[5] = 99;
        for (float[] r : pops) r[2] = 99;
        readClock();
    }

    public void size(int w, int h) {
        if (w == this.w && h == this.h) return;
        this.w = w;
        this.h = h;
        back = null;
        leafReady = false;
        float tw = 170 * d, th = 34 * d;
        tag.set(w / 2f - tw / 2, h * 0.115f - th / 2, w / 2f + tw / 2, h * 0.115f + th / 2);
    }

    public RectF tagRect() { return tag; }
    public int season() { return season; }
    public boolean night() { return night; }
    /** 0 맑음 · 1 비(겨울엔 함박눈) */
    public int weather() { return weather; }

    public void showRecap(String s) {
        if (s == null) return;
        recap = s;
        recapLeft = 6;
    }

    private void readClock() {
        Calendar c = Calendar.getInstance();
        int m = month >= 0 ? month : c.get(Calendar.MONTH) + 1;
        int hr = hour >= 0 ? hour : c.get(Calendar.HOUR_OF_DAY);
        season = m >= 3 && m <= 5 ? 0 : m >= 6 && m <= 8 ? 1 : m >= 9 && m <= 11 ? 2 : 3;
        night = hr >= 19 || hr < 6;
        weather = weatherFix >= 0 ? weatherFix : Garden.weather(c.get(Calendar.YEAR), c.get(Calendar.DAY_OF_YEAR));
        g.boost = weather == 1 ? Garden.RAIN_BOOST : 1;
        clockLeft = 60;
    }

    public void step(double dt) {
        t += dt;
        releaseNow = false;
        if ((clockLeft -= dt) <= 0) readClock();
        g.step(dt);
        for (int i : g.bloomed) bloomFx(i);
        for (int i : g.seeded) seedFx(i);
        int m = g.sproutMask;
        if (m != 0) {
            g.sproutMask = 0;
            for (int i = 0; i < Garden.MAX_SLOTS; i++) if ((m & (1 << i)) != 0) sproutFx(i);
        }
        float fdt = (float) dt;
        for (int i = 0; i < pop.length; i++) {
            if (pop[i] > 0) pop[i] = Math.max(0, pop[i] - fdt * 1.4f);
            if (sprout[i] > 0) sprout[i] = Math.max(0, sprout[i] - fdt * 1.1f);
        }
        if (tapBob > 0) tapBob = Math.max(0, tapBob - fdt * 2.5f);
        stepFx(fdt);
        if (recapLeft > 0) recapLeft -= dt;
        for (float[] r : drops) {
            if (r[3] > 2) continue;
            r[3] += dt;
            r[2] += 900 * d / 1.5f * dt;
            r[1] += r[2] * dt;
            if (r[1] > ground()) r[3] = 99;
        }
    }

    private float ground() { return h * 0.80f; }
    private float unit() { return Math.min(w, h * 0.5f) * 0.55f; }
    /** 6칸부터는 두 줄(홀수 칸이 뒷줄) */
    private boolean twoRows() { return g.open > Garden.SLOTS; }
    private boolean backRow(int i) { return twoRows() && i % 2 == 1; }
    /** 양 끝 여백: 가장 큰 꽃 반지름 + 페이지 넘김 패럴랙스 + 조금. 꽃이 화면 끝에서 잘리지 않는다 */
    private float margin() { return flowerUnit() * 0.27f + w * PAD * 0.2f + 10 * d; }
    private float slotX(int i) {
        float m = margin();
        return m + (w - 2 * m) * i / (g.open - 1f);
    }
    /** 뒷줄은 조금 위·작게 */
    private float slotGround(int i) { return backRow(i) ? ground() - flowerUnit() * 0.17f : ground(); }
    private float slotScale(int i) { return backRow(i) ? 0.86f : 1f; }
    /** 꽃 크기: 5칸까지 그대로, 두 줄이 되면 조금만 줄인다(8칸 약 0.77배) */
    private float flowerUnit() { return unit() * (float) Math.min(1, Math.pow((double) Garden.SLOTS / g.open, 0.55)); }
    /** 화분 높이(없으면 0) */
    private float potH(int i) { return g.pot == 0 ? 0 : flowerUnit() * 0.13f * slotScale(i); }

    public boolean lively() {
        if (recapLeft > 0 || g.combo > 0 || tapBob > 0) return true;
        for (float[] r : drops) if (r[3] <= 2) return true;
        for (float[] r : fx) if (r[4] < r[5]) return true;
        for (float[] r : pops) if (r[2] < 1.2f) return true;
        for (int i = 0; i < pop.length; i++) if (pop[i] > 0 || sprout[i] > 0) return true;
        return false;
    }

    public int tap(float x, float y) {
        if (tag.contains(x, y)) return TAP_MENU;
        if (locked) return TAP_NONE;
        if (y < h * 0.18f || y > h * 0.88f) return TAP_NONE;
        lastCombo = g.tap();
        lastPan = w > 0 ? x / w : 0.5f;
        if (Garden.isRelease(lastCombo)) releaseNow = true;
        tapBob = 1;
        for (int i : g.bloomed) bloomFx(i);
        // 종이 물방울: 톡한 자리 근처에서 꽃 쪽으로 떨어짐(꽃비면 꽃마다)
        int n = releaseNow ? g.open * 2 : 3;
        for (int k = 0; k < n; k++) {
            float[] r = drops[dropN];
            dropN = (dropN + 1) % drops.length;
            float fx = releaseNow ? slotX(k % g.open) : x;
            r[0] = fx + (float) (Math.random() - 0.5) * 50 * d;
            r[1] = Math.min(y, ground() - flowerUnit()) - (float) Math.random() * 60 * d;
            r[2] = (float) Math.random() * 80 * d;
            r[3] = 0;
        }
        return TAP_ACT;
    }

    public void draw(Canvas c) {
        if (w == 0) return;
        int key = (season * 2 + (night ? 1 : 0)) * 2 + weather;
        if (back == null || key != backKey) {
            back = makeBack();
            backKey = key;
        }
        float shift = -(xOff - 0.5f) * w * PAD;
        c.drawBitmap(back, shift - w * PAD / 2, 0, null);
        float nk = night ? 1 : 0;
        float wind = weather == 1 ? 1.6f : 1f;
        float sway = (float) Math.sin(t * 0.9 * wind) * (weather == 1 ? 1.3f : 1f);
        int n = g.open;
        float fu = flowerUnit();
        if (g.fence > 0) fence(c, shift * 0.3f, ground() - fu * (twoRows() ? 0.30f : 0.16f), nk);
        // 뒷줄 먼저, 앞줄 나중
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < n; i++) {
                if (backRow(i) != (pass == 0)) continue;
                float sw = sway * 0.6f + (float) Math.sin(t * 1.3 + i * 1.7) * 0.4f;
                float x = slotX(i) + shift * 0.4f, gy = slotGround(i), ph = potH(i), sc = slotScale(i);
                float base = gy - ph * 0.7f;
                c.save();
                // 필 때: 늘었다 줄었다(스쿼시), 새싹: 땅에서 솟아오름, 톡: 살짝 끄덕
                float sq = (float) Math.sin((1 - pop[i]) * Math.PI * 3) * pop[i];
                float sp = sprout[i] > 0 ? backOut(1 - sprout[i]) : 1;
                float bob = (float) Math.sin(tapBob * Math.PI * 2 + i) * tapBob * 0.035f;
                c.scale(sc * (1 - 0.08f * sq) * sp, sc * (1 + 0.16f * sq + bob) * sp, x, base);
                art.draw(c, g.slots[i], x, base, fu, sw, nk * 0.55f + (backRow(i) ? 0.12f : 0), pop[i]);
                c.restore();
                if (ph > 0) pot(c, x, gy, ph, nk);
            }
        }
        // 흙 위 일렁이는 햇살(낮만, 아주 옅게): 나뭇잎 사이로 비치는 빛
        if (!night) sun.draw(c, w, h, ground() - 4 * d, h, t, d, shift * 0.6f, 0.07f, 0.5f, 5, 2, -4, 3);
        drawFx(c);
        ambient(c);
        drawDrops(c);
        if (night) fireflies(c);
        bokeh.draw(c, w, h, t, d, shift * 0.5f, night ? 0.75f : 0.55f, 0.85f);
        foregroundBlur(c, shift);
        drawTag(c);
        if (recapLeft > 0 && recap != null) banner(c, recap, (float) Math.min(1, recapLeft));
        if (probe != null) {
            tp.setTextSize(11 * d);
            tp.setColor(night ? 0xAAFFFFFF : 0xAA14304A);
            c.drawText(probe, w / 2f, h * 0.95f, tp);
        }
    }

    // ── 계절·밤 배경(바뀔 때만 다시 그림)
    private static final int[][] SKY = {{0xFFF7ECD3, 0xFFFBE0E6}, {0xFFDDF0F7, 0xFFF7F1D8}, {0xFFF7E6CC, 0xFFF6D2B8}, {0xFFDCE6F2, 0xFFF3F5F8}};
    private static final int[][] HILLS = {
            {0xFFE8D9F0, 0xFFCFE8D8, 0xFFB5DDB9},
            {0xFFBFE3D0, 0xFFA8D8B5, 0xFF8FCB9A},
            {0xFFF2C9A0, 0xFFE8B48A, 0xFFD6B97E},
            {0xFFAFC0D6, 0xFFC7D5E6, 0xFFF6F8FB}};

    private Bitmap makeBack() {
        int bw = (int) (w * (1 + PAD));
        Bitmap b = Bitmap.createBitmap(bw, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        if (brush == null) { brush = new PaperKit.Brush(d); brush.fiberAlpha(95); }
        brush.reset();
        int[] sky = SKY[season];
        boolean rain = weather == 1;
        int skyTop = rain ? PaperKit.mix(sky[0], 0xFFAAB4C2, 0.55f) : sky[0], skyBot = rain ? PaperKit.mix(sky[1], 0xFFC9CFD8, 0.45f) : sky[1];
        int top = night ? 0xFF1E2747 : PaperKit.dream(skyTop, 1), bot = night ? 0xFF46497A : PaperKit.dream(skyBot, 1);
        PaperKit.sky(c, p, bw, h, top, bot);
        // 번지는 빛: 해(달) 쪽에서 내려오는 따뜻한 빛 + 아래쪽 분홍 노을(종이 바다와 같은 몽환 톤). 비 오는 낮엔 약하게
        Paint gp = new Paint(Paint.ANTI_ALIAS_FLAG);
        gp.setShader(new RadialGradient(bw * 0.76f, h * 0.30f, h * 0.5f, night ? 0x30FFF4C9 : rain ? 0x22FFF6EA : 0x55FFF6EA, 0x00FFF6EA, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, bw, h, gp);
        gp.setShader(new RadialGradient(bw * 0.15f, h * 0.62f, w * 0.8f, night ? 0x18B9A7E8 : 0x26F6B8D0, 0x00F6B8D0, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, bw, h, gp);
        // 해·달: 오린 종이 동그라미(비 오는 낮엔 구름에 가려 안 보임)
        if (!rain || night) {
        path.reset();
        path.addCircle(bw * 0.76f, h * 0.30f, 34 * d, Path.Direction.CW);
        brush.sheet(c, path, night ? 0xFFFFF4C9 : 0xFFFFE6A8, 2.5f, h * 0.30f - 34 * d, 68 * d);
        if (night) {
            p.setColor(0xFF1E2747);
            c.drawCircle(bw * 0.76f + 14 * d, h * 0.30f - 8 * d, 30 * d, p);
            p.setColor(0xCCFFF4DE);
            for (int k = 0; k < 18; k++) {
                float sx = (k * 97 % 100) / 100f * bw, sy = h * (0.04f + (k * 53 % 100) / 100f * 0.42f);
                c.drawCircle(sx, sy, (1 + k % 3 * 0.6f) * d, p);
            }
        }
        }
        // 종이 구름(낮) 두 장, 비 오는 날엔 회색 구름 넷
        if (rain) {
            int cc = night ? 0xFF5A5F80 : 0xFFE3E7EE;
            cloud(c, bw * 0.18f, h * 0.27f, 54 * d, cc);
            cloud(c, bw * 0.70f, h * 0.24f, 60 * d, cc);
            cloud(c, bw * 0.45f, h * 0.38f, 44 * d, PaperKit.shade(cc, 0.95f));
            cloud(c, bw * 0.90f, h * 0.42f, 36 * d, PaperKit.shade(cc, 0.95f));
        } else if (!night) {
            cloud(c, bw * 0.22f, h * 0.36f, 46 * d, 0xFFFFFBF2);
            cloud(c, bw * 0.58f, h * 0.44f, 32 * d, 0xFFFFFBF2);
        }
        int[] cols = HILLS[season];
        for (int k = 0; k < cols.length; k++) {
            float base = h * (0.58f + 0.10f * k);
            PaperKit.hill(path, 0, bw, base, h * 0.025f, 1.2f + k * 0.45f, k * 1.9f + season, h);
            int raw = night ? FlowerArt.dim(cols[k], 0.6f) : rain ? PaperKit.mix(cols[k], 0xFF9AA6B4, 0.18f) : cols[k];
            int col = PaperKit.dream(raw, 1);
            if (k == 0) {
                // 먼 언덕: 아주 작게 그려 늘려 붙여 초점이 나간 것처럼(미니어처 디오라마)
                brush.fiber(false);
                Canvas fc = far.begin(bw, h, 0.16f);
                brush.sheet(fc, path, PaperKit.mix(col, bot, season == 3 ? 0.1f : 0.25f), 3, base - h * 0.03f, h * 0.2f);
                brush.fiber(true);
                far.draw(c, 0, 0, 1);
            } else {
                brush.sheet(c, path, col, 3 + 2 * k, base - h * 0.03f, h * 0.2f);
            }
            // 겨울: 뒤 언덕 꼭대기에 눈이 쌓인 하얀 띠
            if (season == 3 && k < 2) {
                c.save();
                c.clipPath(path);
                PaperKit.hill(path, 0, bw, base + h * 0.012f, h * 0.025f, 1.2f + k * 0.45f, k * 1.9f + season, h);
                c.clipPath(path, android.graphics.Region.Op.DIFFERENCE);
                p.setColor(night ? 0xFF8C93B5 : 0xFFF7FAFD);
                c.drawRect(0, 0, bw, h, p);
                c.restore();
            }
        }
        // 맨 앞 흙 띠(꽃이 심긴 자리): 갈색 종이 한 장
        PaperKit.hill(path, 0, bw, h * 0.815f, h * 0.006f, 3, 0.5f, h);
        brush.sheet(c, path, PaperKit.dream(night ? 0xFF4A3F4F : season == 3 ? 0xFFD5DFEC : 0xFFC9A57E, 0.5f), 6, h * 0.81f, h * 0.2f);
        brush.grainOver(c, 0, 0, bw, h, false);
        return b;
    }

    /** 맨 앞 왼쪽 아래·오른쪽 아래, 초점이 나간 큰 풀잎 몇 장(작게 그려 늘림). 패럴랙스가 가장 크다 */
    private void foregroundBlur(Canvas c, float shift) {
        if (!leafReady || leafNight != night) {
            leafNight = night;
            int lw = (int) (w * 1.3f), lh = (int) (h * 0.4f);
            Canvas lc = leaf.begin(lw, lh, 0.08f);
            Paint lp = new Paint(Paint.ANTI_ALIAS_FLAG);
            Path b = new Path();
            float[][] blades = {{0.02f, 0.10f, 0.20f}, {0.10f, 0.25f, 0.30f}, {0.92f, 0.20f, 1.12f}, {1.02f, 0.40f, 1.20f}};
            int[] bc = {0xFF4F8F6A, 0xFF6FAE7E, 0xFF5E9E74, 0xFF7FBF8A};
            for (int i = 0; i < blades.length; i++) {
                float[] k = blades[i];
                float x0 = k[0] * w, tipY = k[1] * lh, x1 = k[2] * w;
                b.reset();
                b.moveTo(x0, lh);
                b.quadTo((x0 + x1) / 2 - 20 * d, lh * 0.5f, (x0 + x1) / 2 + 30 * d, tipY);
                b.quadTo((x0 + x1) / 2 + 10 * d, lh * 0.55f, x1, lh);
                b.close();
                lp.setColor(night ? FlowerArt.dim(bc[i], 0.6f) : bc[i]);
                lc.drawPath(b, lp);
            }
            leafReady = true;
        }
        float sway = (float) Math.sin(t * 0.3) * 5 * d;
        leaf.draw(c, -w * 0.15f + shift * 2.2f + sway, h * 0.66f, night ? 0.28f : 0.36f);
    }

    private void cloud(Canvas c, float x, float y, float r, int col) {
        // 동그라미 넷을 하나로 합친 모양(겹친 선이 안 보이게)
        path.reset();
        path.addCircle(x, y, r * 0.6f, Path.Direction.CW);
        Path o = new Path();
        o.addCircle(x + r * 0.6f, y + r * 0.1f, r * 0.45f, Path.Direction.CW);
        path.op(o, Path.Op.UNION);
        o.reset();
        o.addCircle(x - r * 0.6f, y + r * 0.12f, r * 0.42f, Path.Direction.CW);
        path.op(o, Path.Op.UNION);
        o.reset();
        o.addRoundRect(x - r * 0.95f, y + r * 0.1f, x + r * 0.95f, y + r * 0.5f, r * 0.2f, r * 0.2f, Path.Direction.CW);
        path.op(o, Path.Op.UNION);
        brush.sheet(c, path, col, 2.5f, y - r * 0.6f, r * 1.1f);
    }

    private void drawDrops(Canvas c) {
        for (float[] r : drops) {
            if (r[3] > 2) continue;
            float s = 5 * d;
            path.reset();
            path.moveTo(r[0], r[1] - s * 1.6f);
            path.quadTo(r[0] + s, r[1], r[0], r[1] + s * 0.6f);
            path.quadTo(r[0] - s, r[1], r[0], r[1] - s * 1.6f);
            path.close();
            p.setColor(0x22000000);
            c.save();
            c.translate(d, 2 * d);
            c.drawPath(path, p);
            c.restore();
            p.setColor(0xE6A8D4F0);
            c.drawPath(path, p);
            p.setColor(0xCCFFFFFF);
            c.drawCircle(r[0] - s * 0.3f, r[1] - s * 0.2f, s * 0.22f, p);
        }
    }

    private void fireflies(Canvas c) {
        for (int k = 0; k < 9; k++) {
            float fx = (float) (w * (0.1 + 0.8 * ((k * 0.37 + 0.13 * Math.sin(t * 0.21 + k)) % 1.0)));
            float fy = (float) (h * (0.45 + 0.28 * ((k * 0.61 % 1.0)) + 0.03 * Math.sin(t * 0.5 + k * 2)));
            float a = (float) (0.55 + 0.45 * Math.sin(t * 1.7 + k * 1.3));
            float r = 14 * d;
            glow.setShader(new RadialGradient(fx, fy, r, PaperKit.alpha(0xFFFFF2A0, (int) (150 * a)), 0x00FFF2A0, Shader.TileMode.CLAMP));
            c.drawCircle(fx, fy, r, glow);
            p.setColor(PaperKit.alpha(0xFFFFFBD0, (int) (255 * a)));
            c.drawCircle(fx, fy, 2.2f * d, p);
        }
    }

    private static float backOut(float k) {
        float c1 = 1.70158f, c3 = c1 + 1, x = k - 1;
        return 1 + c3 * x * x * x + c1 * x * x;
    }

    /** 꽃 머리(가운데) 높이 */
    private float headY(int i) {
        Garden.Flower f = g.slots[i];
        float H = art.fullHeight(f.gene, flowerUnit()) * slotScale(i);
        return slotGround(i) - potH(i) * 0.7f - H * (0.12f + 0.88f * (float) Math.min(1, f.grow / 0.6));
    }

    private float[] spawn(float x, float y, float vx, float vy, float life, int kind, int col) {
        float[] r = fx[fxN];
        fxN = (fxN + 1) % fx.length;
        r[0] = x; r[1] = y; r[2] = vx; r[3] = vy; r[4] = 0; r[5] = life; r[6] = kind; r[7] = Float.intBitsToFloat(col);
        return r;
    }

    private void bloomFx(int i) {
        if (i >= g.open) return;
        pop[i] = 1;
        float x = slotX(i), y = headY(i);
        int col = FlowerArt.PETAL[g.slots[i].gene.color()];
        for (int k = 0; k < 9; k++) {
            double a = Math.PI * 2 * k / 9 + Math.random() * 0.4;
            float v = (70 + (float) Math.random() * 60) * d;
            spawn(x, y, (float) Math.cos(a) * v, (float) Math.sin(a) * v - 30 * d, 0.7f + (float) Math.random() * 0.3f, 0, k % 3 == 0 ? 0xFFFFF4C9 : PaperKit.mix(col, 0xFFFFFFFF, 0.3f));
        }
    }

    private void seedFx(int i) {
        if (i >= g.open) return;
        sprout[i] = Math.max(sprout[i], 0.6f);
        float x = slotX(i), y = ground() - flowerUnit() * 0.5f;
        for (int k = 0; k < 6; k++) {
            spawn(x + (float) (Math.random() - 0.5) * 40 * d, y + (float) (Math.random() - 0.5) * 30 * d,
                    (float) (Math.random() - 0.5) * 120 * d, -(80 + (float) Math.random() * 80) * d, 1.3f, 1, FlowerArt.PETAL[(i * 3 + k) % FlowerArt.PETAL.length]);
        }
        float[] r = pops[popN];
        popText[popN] = "+" + (int) Garden.SEED_PETALS;
        popN = (popN + 1) % pops.length;
        r[0] = x; r[1] = y - 20 * d; r[2] = 0;
    }

    private void sproutFx(int i) {
        if (i >= g.open) return;
        sprout[i] = 1;
        float x = slotX(i), y = slotGround(i);
        for (int k = 0; k < 7; k++) {
            float a = (float) (Math.PI * (1.1 + 0.8 * k / 6.0));
            float v = (60 + (float) Math.random() * 50) * d;
            spawn(x, y, (float) Math.cos(a) * v, (float) Math.sin(a) * v, 0.6f, 2, k % 2 == 0 ? 0xFFA77F5A : 0xFF8CC49A);
        }
        for (int k = 0; k < 5; k++) spawn(x + (float) (Math.random() - 0.5) * 50 * d, y - flowerUnit() * 0.2f, 0, -30 * d, 0.9f, 0, 0xFFFFF4C9);
    }

    private void stepFx(float dt) {
        float tx = tag.centerX(), ty = tag.centerY();
        for (float[] r : fx) {
            if (r[4] >= r[5]) continue;
            r[4] += dt;
            if (r[6] == 1) {
                // 꼬리표 쪽으로 끌려감(처음엔 위로 튀었다가)
                float k = Math.min(1, r[4] / r[5]);
                r[2] += ((tx - r[0]) * 6 * k - r[2] * 2) * dt;
                r[3] += ((ty - r[1]) * 6 * k - r[3] * 2) * dt;
                if (Math.abs(r[0] - tx) < 20 * d && Math.abs(r[1] - ty) < 14 * d && r[4] > 0.4f) r[4] = r[5];
            } else {
                r[3] += (r[6] == 2 ? 500 : 120) * d * dt;
                r[2] *= 1 - 1.5f * dt;
            }
            r[0] += r[2] * dt;
            r[1] += r[3] * dt;
        }
        for (float[] r : pops) if (r[2] < 1.2f) { r[2] += dt; r[1] -= 30 * d * dt; }
    }

    private void drawFx(Canvas c) {
        for (float[] r : fx) {
            if (r[4] >= r[5]) continue;
            float a = 1 - r[4] / r[5];
            int col = Float.floatToRawIntBits(r[7]);
            if (r[6] == 0) {
                // 종이 반짝이: 네 갈래 별
                float s = (3 + 4 * a) * d;
                p.setColor(PaperKit.alpha(col, (int) (255 * Math.min(1, a * 1.5f))));
                path.reset();
                path.moveTo(r[0], r[1] - s * 1.6f);
                path.quadTo(r[0], r[1], r[0] + s * 1.6f, r[1]);
                path.quadTo(r[0], r[1], r[0], r[1] + s * 1.6f);
                path.quadTo(r[0], r[1], r[0] - s * 1.6f, r[1]);
                path.quadTo(r[0], r[1], r[0], r[1] - s * 1.6f);
                c.drawPath(path, p);
            } else if (r[6] == 1) {
                c.save();
                c.rotate(r[4] * 400 + r[0], r[0], r[1]);
                p.setColor(0x22000000);
                c.drawOval(r[0] - 5 * d + d, r[1] - 3 * d + 2 * d, r[0] + 5 * d + d, r[1] + 3 * d + 2 * d, p);
                p.setColor(col);
                c.drawOval(r[0] - 5 * d, r[1] - 3 * d, r[0] + 5 * d, r[1] + 3 * d, p);
                c.restore();
            } else {
                p.setColor(PaperKit.alpha(col, (int) (255 * a)));
                c.drawRect(r[0] - 2 * d, r[1] - 2 * d, r[0] + 2 * d, r[1] + 2 * d, p);
            }
        }
        tp.setTextSize(16 * d);
        for (int k = 0; k < pops.length; k++) {
            float[] r = pops[k];
            if (r[2] >= 1.2f || popText[k] == null) continue;
            float a = Math.min(1, (1.2f - r[2]) * 2);
            tp.setColor(PaperKit.alpha(0xFFFFFBF2, (int) (230 * a)));
            c.drawText(popText[k], r[0] + 1.5f * d, r[1] + 1.5f * d, tp);
            tp.setColor(PaperKit.alpha(0xFFD9667F, (int) (255 * a)));
            c.drawText(popText[k], r[0], r[1], tp);
        }
    }

    private static float frac(double v) { return (float) (v - Math.floor(v)); }

    /** 계절 조각(봄 꽃잎·여름 홀씨·가을 낙엽·겨울 눈)과 비. 할당 없이 시간으로 자리를 정한다(느려서 5fps에도 자연스러움) */
    private void ambient(Canvas c) {
        boolean rain = weather == 1;
        float nk = night ? 0.5f : 0;
        if (rain && season != 3) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(1.8f * d);
            p.setColor(night ? 0x889FB4E0 : 0x9989A9CC);
            float len = 16 * d;
            for (int k = 0; k < 46; k++) {
                float x = frac(k * 0.6180339 + t * 0.21) * (w + 60 * d) - 30 * d;
                float y = frac(k * 0.3713 + t * (1.1 + (k % 3) * 0.15)) * h * 1.05f - 20 * d;
                if (y > ground() + 10 * d) continue;
                c.drawLine(x, y, x - len * 0.25f, y + len, p);
            }
            p.setStyle(Paint.Style.FILL);
            p.setStrokeCap(Paint.Cap.BUTT);
            return;
        }
        int n = season == 3 ? (rain ? 40 : 18) : 12;
        for (int k = 0; k < n; k++) {
            float a = frac(k * 0.6180339), b = frac(k * 0.3713 + 0.17);
            float speed = season == 3 ? (rain ? 0.075f : 0.045f) : season == 1 ? -0.018f : 0.03f;
            speed *= 0.8f + 0.4f * frac(k * 0.77);
            float y = (frac(b + t * speed) * 1.1f - 0.05f) * h;
            float x = (frac(a + t * 0.008 * (season == 2 ? 2 : 1)) + 0.04f * (float) Math.sin(t * 0.7 + k * 1.9)) * w;
            float rot = (float) (t * 40 * (k % 2 == 0 ? 1 : -1) + k * 47);
            switch (season) {
                case 0: { // 봄: 분홍 꽃잎 한 장
                    int col = FlowerArt.dim(k % 3 == 0 ? 0xFFFFE3EA : 0xFFF6B7C4, nk);
                    float s = (4 + (k % 3)) * d;
                    c.save();
                    c.rotate(rot, x, y);
                    p.setColor(0x1A000000);
                    c.drawOval(x - s + d, y - s * 0.55f + 2 * d, x + s + d, y + s * 0.55f + 2 * d, p);
                    p.setColor(col);
                    c.drawOval(x - s, y - s * 0.55f, x + s, y + s * 0.55f, p);
                    c.restore();
                    break;
                }
                case 1: { // 여름: 위로 떠오르는 홀씨
                    if (y > ground()) break;
                    float s = 5 * d;
                    p.setColor(night ? 0x88FFF8E0 : 0xCCFFFFFF);
                    c.drawCircle(x, y, 1.6f * d, p);
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(0.9f * d);
                    for (int q = 0; q < 6; q++) {
                        double qa = q * Math.PI / 3 + rot * 0.01;
                        c.drawLine(x, y, x + (float) Math.cos(qa) * s, y + (float) Math.sin(qa) * s, p);
                    }
                    p.setStyle(Paint.Style.FILL);
                    break;
                }
                case 2: { // 가을: 빙글 도는 낙엽
                    int[] lc = {0xFFE58F5A, 0xFFD9663F, 0xFFF2C14E, 0xFFC8743A};
                    int col = FlowerArt.dim(lc[k % 4], nk);
                    float s = (6 + (k % 3)) * d;
                    c.save();
                    c.rotate(rot * 1.5f, x, y);
                    path.reset();
                    path.moveTo(x - s, y);
                    path.quadTo(x, y - s * 0.75f, x + s, y);
                    path.quadTo(x, y + s * 0.75f, x - s, y);
                    path.close();
                    p.setColor(0x1A000000);
                    c.save();
                    c.translate(d, 2 * d);
                    c.drawPath(path, p);
                    c.restore();
                    p.setColor(col);
                    c.drawPath(path, p);
                    p.setColor(PaperKit.shade(col, 0.8f));
                    c.drawRect(x - s, y - 0.5f * d, x + s, y + 0.5f * d, p);
                    c.restore();
                    break;
                }
                default: { // 겨울: 오린 종이 눈송이(동그라미)
                    float s = (2.2f + (k % 4) * 0.9f) * d * (rain ? 1.3f : 1);
                    p.setColor(0x14000000);
                    c.drawCircle(x + 0.6f * d, y + 1.2f * d, s, p);
                    p.setColor(night ? 0xFFE6EAF8 : 0xFFFFFFFF);
                    c.drawCircle(x, y, s, p);
                    break;
                }
            }
        }
    }

    /** 울타리 한 줄(꽃 뒤). 1 나무 · 2 하양 · 3 꽃 넝쿨 */
    private void fence(Canvas c, float off, float base, float nk) {
        int kind = g.fence;
        float fh = 38 * d, step = 22 * d, pw = 12 * d;
        int col = kind == 1 ? 0xFFC99E72 : kind == 2 ? 0xFFFFFBF2 : 0xFF9FCB94;
        col = FlowerArt.dim(col, nk * 0.6f);
        int dark = PaperKit.shade(col, 0.85f);
        // 가로대 두 줄
        for (int r = 0; r < 2; r++) {
            float y = base - fh * (0.3f + 0.4f * r);
            p.setColor(0x22000000);
            c.drawRect(0, y + 2 * d, w, y + 7 * d + 2 * d, p);
            p.setColor(dark);
            c.drawRect(0, y, w, y + 7 * d, p);
        }
        float start = ((off % step) + step) % step - step;
        for (float x = start; x < w + step; x += step) {
            path.reset();
            if (kind == 2) {
                path.moveTo(x - pw / 2, base);
                path.lineTo(x - pw / 2, base - fh + pw / 2);
                path.arcTo(x - pw / 2, base - fh, x + pw / 2, base - fh + pw, 180, 180, false);
                path.lineTo(x + pw / 2, base);
            } else {
                path.moveTo(x - pw / 2, base);
                path.lineTo(x - pw / 2, base - fh + pw * 0.6f);
                path.lineTo(x, base - fh);
                path.lineTo(x + pw / 2, base - fh + pw * 0.6f);
                path.lineTo(x + pw / 2, base);
            }
            path.close();
            PaperKit.layer(c, p, path, col, d, 2.5f * d);
            p.setColor(PaperKit.shade(col, 0.93f));
            c.drawRect(x, base - fh + pw * 0.6f, x + pw / 2, base, p);
        }
        if (kind == 3) {
            // 넝쿨 위 작은 종이 꽃
            int[] fc = {0xFFF6A6B8, 0xFFFFE08A, 0xFFFFFBF2, 0xFFC5B0EE};
            for (int k = 0; k * step * 1.7f < w + step; k++) {
                float x = start + k * step * 1.7f + step * 0.4f, y = base - fh * (0.42f + 0.25f * (k % 2));
                p.setColor(FlowerArt.dim(LEAFC, nk));
                c.drawOval(x - 6 * d, y - 2.5f * d, x + 2 * d, y + 3 * d, p);
                p.setColor(FlowerArt.dim(fc[k % 4], nk));
                for (int q = 0; q < 5; q++) {
                    double qa = q * Math.PI * 2 / 5;
                    c.drawCircle(x + (float) Math.cos(qa) * 3.2f * d, y + (float) Math.sin(qa) * 3.2f * d, 2.6f * d, p);
                }
                p.setColor(FlowerArt.dim(0xFFF3C766, nk));
                c.drawCircle(x, y, 2 * d, p);
            }
        }
    }

    private static final int LEAFC = 0xFF7DB88A;

    /** 화분(꽃 밑동을 덮음). 1 토분 · 2 줄무늬 · 3 하트 */
    private void pot(Canvas c, float x, float gy, float ph, float nk) {
        int kind = g.pot;
        float top = gy - ph, wt = ph * 0.95f, wb = ph * 0.68f, rim = ph * 0.24f;
        int col = kind == 1 ? 0xFFD98B62 : kind == 2 ? 0xFFFFFBF2 : 0xFFF6B7C4;
        col = FlowerArt.dim(col, nk * 0.6f);
        path.reset();
        path.moveTo(x - wt * 0.92f, top + rim);
        path.lineTo(x + wt * 0.92f, top + rim);
        path.lineTo(x + wb, gy);
        path.lineTo(x - wb, gy);
        path.close();
        PaperKit.layer(c, p, path, col, d, 3 * d);
        c.save();
        c.clipPath(path);
        if (kind == 2) {
            p.setColor(FlowerArt.dim(0xFF8FB8E0, nk * 0.6f));
            for (int k = 0; k < 2; k++) {
                float y = top + rim + (ph - rim) * (0.3f + 0.35f * k);
                c.drawRect(x - wt, y, x + wt, y + ph * 0.11f, p);
            }
        } else if (kind == 3) {
            float hs = ph * 0.2f, cy = top + rim + (ph - rim) * 0.5f;
            p.setColor(FlowerArt.dim(0xFFE5677F, nk * 0.6f));
            path.reset();
            path.moveTo(x, cy + hs);
            path.cubicTo(x - hs * 1.8f, cy - hs * 0.4f, x - hs * 0.6f, cy - hs * 1.6f, x, cy - hs * 0.5f);
            path.cubicTo(x + hs * 0.6f, cy - hs * 1.6f, x + hs * 1.8f, cy - hs * 0.4f, x, cy + hs);
            c.drawPath(path, p);
        }
        // 오른쪽 반 그늘(접힌 종이)
        p.setColor(0x14000000);
        c.drawRect(x, top, x + wt, gy, p);
        c.restore();
        // 테두리 띠
        path.reset();
        path.addRect(x - wt, top, x + wt, top + rim, Path.Direction.CW);
        PaperKit.layer(c, p, path, PaperKit.shade(col, 0.92f), d, 1.5f * d);
    }

    private void drawTag(Canvas c) {
        PaperKit.tape(c, p, path, d, tag.centerX(), tag.centerY(), tag.width(), tag.height(), -2, 0xE6FFF4DE);
        tp.setTextSize(14 * d);
        tp.setColor(0xFF5B4B3A);
        String s = "종이 정원 · 꽃잎 " + Garden.fmt(g.petals) + (g.combo > 1 ? "  ×" + g.combo : weather == 1 ? (season == 3 ? " · 함박눈" : " · 비") : "");
        c.drawText(s, tag.centerX(), tag.centerY() + 5 * d, tp);
    }

    private void banner(Canvas c, String s, float a) {
        tp.setTextSize(13 * d);
        float tw = Math.min(w - 20 * d, tp.measureText(s) + 28 * d), y = h * 0.30f;
        p.setColor(PaperKit.alpha(0xFFFFFBF2, (int) (235 * a)));
        c.drawRoundRect(w / 2f - tw / 2, y - 20 * d, w / 2f + tw / 2, y + 14 * d, 10 * d, 10 * d, p);
        tp.setColor(PaperKit.alpha(0xFF5B4B3A, (int) (255 * a)));
        c.drawText(s, w / 2f, y + 2 * d, tp);
    }
}
