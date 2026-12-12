package com.jh.idlewarrior;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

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

/** 폭젠 장면 그림: build/render/frenzy.png (배경화면 3칸 + 작은 창 2칸) */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34)
public class FrenzyRenderTest {
    private static final int W = 540, H = 1140, PW = 270, PH = 570;

    private GameState make(int stage, int hunt) {
        GameState s = new GameState();
        s.rnd = new Random(9);
        s.stage = stage; s.level = stage * 2; s.topLevel = s.level; s.bestStage = stage; s.atkUp = stage * 2; s.hpUp = stage * 3;
        s.job = 1; s.ally0 = 3; s.ally1 = 2; s.hunt = hunt;
        s.frenzyForce = 1;
        s.update(0);
        return s;
    }

    @Test
    public void render() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        String[] cap = {"사냥터 보통: 32마리", "핏빛 소굴: 40마리 (도트)", "휩쓸기 순간"};
        Bitmap out = Bitmap.createBitmap(PW * 3, PH + 30 + 330, Bitmap.Config.ARGB_8888);
        Canvas oc = new Canvas(out);
        oc.drawColor(0xFF20242C);
        Paint lb = new Paint(Paint.ANTI_ALIAS_FLAG);
        lb.setColor(0xFFFFFFFF); lb.setTextSize(15); lb.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < 3; i++) {
            GameState s = make(i == 0 ? 30 : 45, i == 0 ? 1 : 3);
            s.pixel = i == 1;
            WallScene w = new WallScene(ctx, s);
            w.size(W, H);
            int most = 0;
            for (int n = 0; n < 700; n++) {
                w.step(0.05);
                most = Math.max(most, s.mons.size());
                if (n > 300 && i < 2 && s.mons.size() >= s.frenzyCap() - 4 && s.mobCombo >= 20) break;
                if (n > 300 && i == 2 && s.time - s.sweepAt < 0.08 && s.time - s.sweepAt >= 0.03) break;
            }
            if (i < 2) assertTrue("몰려와야 한다: " + most, most >= s.frenzyCap() - 8);
            Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
            w.draw(new Canvas(b));
            oc.drawBitmap(b, null, new RectF(i * PW, 0, i * PW + PW, PH), null);
            oc.drawText(cap[i] + " (지금 " + s.mons.size() + ")", i * PW + PW / 2f, PH + 20, lb);
        }
        // 작은 창 (오버레이판)
        for (int i = 0; i < 2; i++) {
            GameState s = make(30, 2);
            for (int n = 0; n < 160 + i * 23; n++) s.update(0.05);
            BattleView v = new BattleView(ctx);
            v.state = s;
            v.measure(View.MeasureSpec.makeMeasureSpec(500, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(300, View.MeasureSpec.EXACTLY));
            v.layout(0, 0, 500, 300);
            Bitmap b = Bitmap.createBitmap(500, 300, Bitmap.Config.ARGB_8888);
            v.draw(new Canvas(b));
            float ox = i * 405 + 0, oy = PH + 30;
            oc.drawBitmap(b, null, new RectF(ox, oy, ox + 400, oy + 240), null);
            oc.drawText("작은 창 (" + s.mons.size() + "마리)", ox + 200, oy + 262, lb);
        }
        File dir = new File("build/render");
        dir.mkdirs();
        try (FileOutputStream o = new FileOutputStream(new File(dir, "frenzy.png"))) { out.compress(Bitmap.CompressFormat.PNG, 100, o); }
    }
}
