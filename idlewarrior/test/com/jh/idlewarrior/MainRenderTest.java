package com.jh.idlewarrior;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;

/** 메인 화면(설정·도감)을 도트 켬/끔으로 그려 눈으로 확인하기 위한 테스트. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w360dp-h800dp-xhdpi")
public class MainRenderTest {

    @Test
    public void render() throws Exception {
        GameState s = Game.state(RuntimeEnvironment.getApplication());
        s.stage = 12; s.level = 24; s.gold = 15300;
        StringBuilder seen = new StringBuilder();
        for (int i = 0; i < 9; i++) seen.append(i == 0 ? "" : ",").append(Goals.DEX_KEY[i]);
        s.seen = seen.toString();
        for (boolean px : new boolean[]{true, false}) {
            s.pixel = px;
            ActivityController<MainActivity> c = Robolectric.buildActivity(MainActivity.class).setup();
            ViewGroup sv = (ViewGroup) ((ViewGroup) c.get().findViewById(android.R.id.content)).getChildAt(0);
            View root = sv.getChildAt(0);
            int w = 720;
            root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            int h = Math.min(root.getMeasuredHeight(), 3400);   // 도감 앞부분까지만
            root.layout(0, 0, w, root.getMeasuredHeight());
            Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas cv = new Canvas(b);
            cv.drawColor(0xFFE6ECFA);
            root.draw(cv);
            save(b, px ? "main_pixel.png" : "main_soft.png");
            c.pause().stop().destroy();
        }
    }

    private void save(Bitmap b, String name) throws Exception {
        File dir = new File("build/render");
        dir.mkdirs();
        try (FileOutputStream o = new FileOutputStream(new File(dir, name))) {
            b.compress(Bitmap.CompressFormat.PNG, 100, o);
        }
    }
}
