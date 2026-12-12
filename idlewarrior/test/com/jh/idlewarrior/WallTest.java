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
        w.offsets(0.5f, 0.25f);   // 페이지 5장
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
                    float sx = (float) m.x * w.su + w.spX - GameState.WX * w.su - w.camX(), sy = w.spY - 10 * w.su;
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
        String[] cap = {"기본 들판 (낮)", "페이지 넘김: 왼쪽 끝", "페이지 넘김: 오른쪽 끝", "밤 · 전장 위쪽", "내 사진 배경"};
        Bitmap out = Bitmap.createBitmap(W / 2 * cap.length, H / 2 + 30, Bitmap.Config.ARGB_8888);
        Canvas oc = new Canvas(out);
        oc.drawColor(0xFF101018);
        Paint lb = new Paint(Paint.ANTI_ALIAS_FLAG);
        lb.setColor(0xFFFFFFFF); lb.setTextSize(15); lb.setTextAlign(Paint.Align.CENTER);
        File photo = new File(ctx.getFilesDir(), WallScene.PHOTO);
        photo.delete();
        for (int i = 0; i < cap.length; i++) {
            GameState s = make(22);
            s.pixel = i % 2 == 0;
            if (i == 3) { s.phoneSky = true; s.setPhone(80, false, 23); }
            if (i == 4) fakePhoto(photo);
            WallScene w = new WallScene(ctx, s);
            w.size(W, H);
            if (i == 3) w.setBand(0);
            w.offsets(i == 1 ? 0 : i == 2 ? 1 : 0.5f, i == 1 || i == 2 ? 0.25f : 0);
            for (int n = 0; n < 60; n++) w.step(0.05);
            if (i == 2) { w.spX = w.worldW * 0.15f; w.layout(); }   // 전사가 다른 페이지에 있다 → 가장자리 표시
            Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
            w.draw(new Canvas(b));
            oc.drawBitmap(b, null, new android.graphics.RectF(i * W / 2f, 0, (i + 1) * W / 2f, H / 2f), null);
            oc.drawText(cap[i], i * W / 2f + W / 4f, H / 2f + 20, lb);
            if (i == 0) {
                Bitmap th = Bitmap.createScaledBitmap(b, 256, 540, true);
                save(Bitmap.createBitmap(th, 0, 142, 256, 256), "wall_thumb.png");
            }
        }
        photo.delete();
        save(out, "wall.png");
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
