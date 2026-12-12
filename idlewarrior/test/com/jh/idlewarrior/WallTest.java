package com.jh.idlewarrior;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;
import java.util.Random;

import static org.junit.Assert.assertTrue;

/** 라이브 배경화면판: 혼자 잘 싸우고 돌아다니는지, 톡 베기가 먹는지, 그림(wall.png)이 제대로 나오는지. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34)
public class WallTest {
    private static final int W = 540, H = 1140;

    private GameState make(int stage) {
        GameState s = new GameState();
        s.rnd = new Random(5);
        s.stage = stage; s.level = stage * 2; s.topLevel = s.level; s.bestStage = stage; s.atkUp = stage * 2; s.hpUp = stage * 3;
        if (stage >= 13) s.job = stage % 4;
        s.ally0 = stage >= 10 ? 3 : 0;
        s.update(0);
        return s;
    }

    @Test
    public void fightsRoamsAndTaps() {
        Context ctx = RuntimeEnvironment.getApplication();
        GameState s = make(14);
        WallScene w = new WallScene(ctx, s);
        w.size(W, H);
        w.offsets(0f, 0.25f);
        w.offsets(0.5f, 0.25f);   // 페이지 5장 (위치가 실제로 바뀌어야 믿는다)
        assertTrue("페이지가 여러 장이면 전장이 화면보다 넓어야 한다", w.worldW > W);
        long k0 = s.totalKills;
        int moves = 0, hits = 0;
        float lastX = w.spX;
        for (int i = 0; i < 180 * 20; i++) {
            w.step(0.05);
            if (Math.abs(w.spX - lastX) > 40) { moves++; lastX = w.spX; }
            // 0.5초마다 가장 가까운 몬스터 자리를 톡
            if (i % 10 == 0 && !s.mons.isEmpty()) {
                GameState.Mon m = s.mons.get(0);
                if (s.time >= m.born) {
                    float sx = (float) m.x * w.su + w.spX - GameState.WX * w.su - w.camX(), sy = w.spY + (s.monDy(m) - 10) * w.su;
                    if (w.tap(sx, sy) == WallScene.TAP_HIT) hits++;
                }
            }
            assertTrue("전사는 전장 안에 있어야 한다", w.spX >= 0 && w.spX <= w.worldW && w.spY >= w.lo() - 1 && w.spY <= w.hi() + 1);
        }
        assertTrue("계속 사냥해야 한다: " + (s.totalKills - k0), s.totalKills - k0 > 60);
        assertTrue("자리를 옮겨 다녀야 한다: " + moves, moves >= 5);
        assertTrue("톡 베기가 먹어야 한다: " + hits, hits >= 10);
        // 위쪽 상태 막대를 치면 메뉴
        assertTrue(w.tap(W / 2f, Math.max(H * 0.045f, 30) + 10) == WallScene.TAP_MENU);
        // 기본 전장은 가운데: 장면(발에서 위로 104칸)의 한가운데가 화면 가운데 근처
        float mid = w.spY - GameState.GROUND * w.su / 2;
        assertTrue("기본 전장은 화면 가운데: " + mid / H, mid > H * 0.38f && mid < H * 0.62f);
    }

    @Test
    public void render() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        String[] cap = {"초원 (1쪽, 낮)", "숲 (2쪽)", "사막 (3쪽)", "설원 (4쪽, 눈)", "화산 (5쪽, 불티)",
                "초원 저녁·새 떼", "숲 밤·반딧불", "숲→사막 넘기는 중", "톡 콤보 ×6", "내 사진 + 색 맞춤"};
        float[] xo = {0, 0.25f, 0.5f, 0.75f, 1, 0, 0.25f, 0.375f, 0.5f, 0.5f};
        float[] hr = {13, 13, 13, 13, 13, 18.5f, 23, 10, 13, 13};
        int cols = 5, PW = W / 2, PH = H / 2;
        Bitmap out = Bitmap.createBitmap(PW * cols, (PH + 30) * 2, Bitmap.Config.ARGB_8888);
        Canvas oc = new Canvas(out);
        oc.drawColor(0xFF101018);
        Paint lb = new Paint(Paint.ANTI_ALIAS_FLAG);
        lb.setColor(0xFFFFFFFF); lb.setTextSize(15); lb.setTextAlign(Paint.Align.CENTER);
        File photo = new File(ctx.getFilesDir(), WallScene.PHOTO);
        photo.delete();
        for (int i = 0; i < cap.length; i++) {
            GameState s = make(22);
            s.pixel = i % 2 == 0;
            if (i == 9) fakePhoto(photo);
            WallScene w = new WallScene(ctx, s);
            w.back.hourOverride = hr[i];
            w.size(W, H);
            w.offsets(xo[i] < 0.5f ? 0.9f : 0.1f, 0.25f);
            w.offsets(xo[i], 0.25f);   // 페이지 5장
            for (int n = 0; n < 60; n++) w.step(0.05);
            w.anim = 4.0 + i * 1.3;   // 새 떼가 하늘에 보이는 때
            if (i == 8) {   // 톡을 여섯 번 이어 친다
                for (int n = 0; n < 200 && s.tapCombo < 6; n++) {
                    w.step(0.05);
                    if (n % 6 == 0) for (GameState.Mon m : s.mons) if (s.time >= m.born) {
                        w.tap((float) m.x * w.su + w.spX - GameState.WX * w.su - w.camX(), w.spY + (s.monDy(m) - 10) * w.su);
                        break;
                    }
                }
                w.step(0.03);
            }
            Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
            w.draw(new Canvas(b));
            float ox = (i % cols) * PW, oy = (i / cols) * (PH + 30);
            oc.drawBitmap(b, null, new android.graphics.RectF(ox, oy, ox + PW, oy + PH), null);
            oc.drawText(cap[i], ox + PW / 2f, oy + PH + 20, lb);
            if (i == 0) {
                Bitmap th = Bitmap.createScaledBitmap(b, 256, 540, true);
                save(Bitmap.createBitmap(th, 0, 142, 256, 256), "wall_thumb.png");
            }
            if (i == 8) assertTrue("톡 콤보가 쌓여야 한다: " + s.tapCombo, s.tapCombo >= 6);
            if (i == 9) assertTrue("사진 색을 읽어야 한다", w.back.photoGround != 0 && w.back.photoAccent != 0);
        }
        photo.delete();
        save(out, "wall.png");
    }

    /** 삼성 홈 화면처럼 페이지 위치를 늘 같은 값으로 주면: 전장은 화면 너비, 넘기는 손짓으로 지역이 바뀐다 */
    @Test
    public void swipeRegions() {
        Context ctx = RuntimeEnvironment.getApplication();
        GameState s = make(14);
        WallScene w = new WallScene(ctx, s);
        w.size(W, H);
        for (int i = 0; i < 5; i++) w.offsets(0.5f, 0.25f);
        assertTrue("위치가 안 바뀌면 페이지를 믿지 않는다", !w.paged && w.worldW == W);
        assertTrue(w.region() == 0);
        w.swipe(1); w.swipe(1);
        for (int i = 0; i < 20; i++) w.step(0.05);
        assertTrue("두 번 넘기면 세 번째 지역(사막): " + w.region(), Math.abs(w.region() - 2) < 0.01f);
        w.swipe(-1);
        for (int i = 0; i < 20; i++) w.step(0.05);
        assertTrue("되돌아가면 숲: " + w.region(), Math.abs(w.region() - 1) < 0.01f);
    }

    /** 잠금화면: 상태 막대를 숨기고 톡을 받지 않는다. 그림은 wall_lock.png, 위젯은 widget.png */
    @Test
    public void lockAndWidget() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        GameState s = make(22);
        WallScene w = new WallScene(ctx, s);
        w.back.hourOverride = 7.5f;
        w.size(W, H);
        w.locked = true;
        for (int n = 0; n < 60; n++) w.step(0.05);
        assertTrue("잠금화면에선 톡을 받지 않는다", w.tap(W / 2f, Math.max(H * 0.045f, 30) + 10) == WallScene.TAP_NONE);
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        w.draw(new Canvas(b));
        save(b, "wall_lock.png");

        Game.state(ctx).stage = 61; Game.state(ctx).level = 130; Game.state(ctx).gold = 1.23e7;
        android.widget.FrameLayout host = new android.widget.FrameLayout(ctx);
        android.view.View v = WarriorWidget.views(ctx).apply(ctx, host);
        int ww = Math.round(320 * ctx.getResources().getDisplayMetrics().density), wh = Math.round(76 * ctx.getResources().getDisplayMetrics().density);
        v.measure(android.view.View.MeasureSpec.makeMeasureSpec(ww, android.view.View.MeasureSpec.EXACTLY), android.view.View.MeasureSpec.makeMeasureSpec(wh, android.view.View.MeasureSpec.EXACTLY));
        v.layout(0, 0, ww, wh);
        Bitmap wb = Bitmap.createBitmap(ww + 20, wh + 20, Bitmap.Config.ARGB_8888);
        Canvas wc = new Canvas(wb);
        wc.drawColor(0xFF3C5A3A);
        wc.translate(10, 10);
        v.draw(wc);
        save(wb, "widget.png");
    }

    /** 계절 테마·안내·성장 기운·자랑 카드 그림과 폰 생활 보상 */
    @Test
    public void extras() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        String[] cap = {"🌸 벚꽃길 (3~4월)", "🎃 할로윈 밤 (10월)", "🎄 성탄 마을 (12월)", "처음: 톡 안내 · 환생 6회 금빛 기운", "절전 그래픽"};
        int PW = W / 2, PH = H / 2;
        Bitmap out = Bitmap.createBitmap(PW * cap.length, PH + 30, Bitmap.Config.ARGB_8888);
        Canvas oc = new Canvas(out);
        oc.drawColor(0xFF101018);
        Paint lb = new Paint(Paint.ANTI_ALIAS_FLAG);
        lb.setColor(0xFFFFFFFF); lb.setTextSize(15); lb.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < cap.length; i++) {
            GameState s = make(22);
            s.pixel = true;
            if (i == 3) { s.rebirths = 6; s.job = 1; }
            WallScene w = new WallScene(ctx, s);
            w.back.hourOverride = i == 1 ? 21 : i == 2 ? 18 : 12;
            w.back.order = new int[]{i < 3 ? 5 + i : 0};
            w.back.lite = i == 4;
            w.tut = i == 3 ? 0 : 3;
            w.size(W, H);
            for (int n = 0; n < 60; n++) w.step(0.05);
            w.anim = 5 + i;
            Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
            w.draw(new Canvas(b));
            oc.drawBitmap(b, null, new android.graphics.RectF(i * PW, 0, (i + 1) * PW, PH), null);
            oc.drawText(cap[i], i * PW + PW / 2f, PH + 20, lb);
            assertTrue("본 테마는 수집된다", i >= 3 || (w.themesSeen & (1 << (5 + i))) != 0);
        }
        save(out, "wall_extras.png");
        save(ShareCard.make(ctx, make(41)), "share_card.png");

        GameState s = make(20);
        double g0 = s.gold;
        assertTrue(s.walked(50) == null);
        assertTrue(s.walked(3000) != null && s.gold > g0);
        s.morning();
        assertTrue("아침 출정은 골드 ×3", s.buffGoldUntil > s.time + 500);
        s.rested(3600);
        assertTrue("1시간은 쉰 게 아니다", s.buffAtkUntil < s.time);
        s.rested(3 * 3600);
        assertTrue("3시간 쉬면 공격 ×2", s.buffAtkUntil > s.time + 200);
        assertTrue(WallBack.seasonTheme(new java.util.GregorianCalendar(2026, java.util.Calendar.DECEMBER, 12)) == WallBack.XMAS);
        assertTrue(WallBack.seasonTheme(new java.util.GregorianCalendar(2026, java.util.Calendar.JULY, 1)) == -1);
    }

    /** 힐링: 전사 쓰다듬기, 동물 손님, 밤 쉼터(새 몬스터가 안 옴), 다정한 한마디 */
    @Test
    public void healing() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        GameState s = make(18);
        WallScene w = new WallScene(ctx, s);
        w.back.hourOverride = 23.5f;
        w.size(W, H);
        for (int n = 0; n < 40; n++) w.step(0.05);
        // 전사 머리 쪽을 톡: 쓰다듬기
        float hx = w.spX - w.camX(), hy = w.spY + (s.heroDy - 30) * w.su;
        float m0 = s.mood = 50;
        assertTrue(w.tap(hx, hy) == WallScene.TAP_EVENT);
        assertTrue("쓰다듬으면 사기가 오른다", s.petted == 1 && s.mood > m0 && s.speech != null);
        // 밤 쉼터: 몬스터가 새로 오지 않는다
        s.camping = true;
        s.mons.clear();
        for (int n = 0; n < 200; n++) w.step(0.05);
        assertTrue("쉼터에선 새 몬스터가 안 온다", s.mons.isEmpty() && !s.travel);
        assertTrue(s.resting());
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        w.anim = 30;
        w.draw(new Canvas(b));
        // 동물 손님이 생겼으면 그 자리를 톡
        assertTrue("동물 손님 둘", w.critters.size() == 2);
        WallScene.Critter k = w.critters.get(0);
        double g0 = s.gold;
        w.anim += 1;
        assertTrue(w.tap(k.x - w.camX(), k.y - 12 * w.d) == WallScene.TAP_EVENT && s.gold > g0);
        w.draw(new Canvas(b));
        save(b, "wall_camp.png");
        s.greet(8, 9000);
        assertTrue(s.speech != null);
    }

    /** 사진 흉내: 노을 진 바다 */
    private void fakePhoto(File f) throws Exception {
        Bitmap b = Bitmap.createBitmap(900, 1600, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint();
        p.setShader(new android.graphics.LinearGradient(0, 0, 0, 900, 0xFF2B3A73, 0xFFF0A070, android.graphics.Shader.TileMode.CLAMP));
        c.drawRect(0, 0, 900, 900, p);
        p.setShader(new android.graphics.LinearGradient(0, 900, 0, 1600, 0xFF1D5A80, 0xFF0B2740, android.graphics.Shader.TileMode.CLAMP));
        c.drawRect(0, 900, 900, 1600, p);
        p.setShader(null); p.setColor(0xFFFFE0A0);
        c.drawCircle(600, 820, 70, p);
        try (FileOutputStream o = new FileOutputStream(f)) { b.compress(Bitmap.CompressFormat.JPEG, 90, o); }
    }

    private void save(Bitmap b, String name) throws Exception {
        File dir = new File("build/render");
        dir.mkdirs();
        try (FileOutputStream o = new FileOutputStream(new File(dir, name))) {
            b.compress(Bitmap.CompressFormat.PNG, 100, o);
        }
    }
}
