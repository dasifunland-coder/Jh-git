package com.jh.floatpet;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;

/** 펫과 메뉴를 PNG로 그려 눈으로 확인하기 위한 테스트. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34)
public class RenderTest {
    private static final int CELL = 300;

    private PetState make(int stage, int variant) {
        PetState s = new PetState();
        s.reset(1);
        s.stage = stage; s.variant = variant; s.hunger = 3; s.happy = 3; s.weight = 12; s.ageMin = 3000;
        return s;
    }

    private void cell(Canvas c, Context ctx, PetState s, int col, int row, String fx) {
        PetView v = new PetView(ctx);
        v.state = s;
        if (fx != null) v.effect(fx);
        v.measure(View.MeasureSpec.makeMeasureSpec(CELL, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(CELL, View.MeasureSpec.EXACTLY));
        v.layout(0, 0, CELL, CELL);
        c.save();
        c.translate(col * CELL, row * CELL);
        v.draw(c);
        c.restore();
    }

    @Test
    public void render() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        Bitmap bmp = Bitmap.createBitmap(CELL * 6, CELL * 2, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        c.drawColor(0xFFDCE8F2);
        cell(c, ctx, make(PetState.EGG, 0), 0, 0, null);
        cell(c, ctx, make(PetState.BABY, 0), 1, 0, null);
        cell(c, ctx, make(PetState.CHILD, 0), 2, 0, null);
        cell(c, ctx, make(PetState.ADULT, 0), 3, 0, null);
        cell(c, ctx, make(PetState.ADULT, 1), 4, 0, null);
        cell(c, ctx, make(PetState.ADULT, 2), 5, 0, null);
        PetState s = make(PetState.CHILD, 0); s.hunger = 0; s.poop = 3;
        cell(c, ctx, s, 0, 1, null);
        s = make(PetState.ADULT, 0); s.sick = true;
        cell(c, ctx, s, 1, 1, null);
        s = make(PetState.ADULT, 1); s.asleep = true; s.lightsOff = true;
        cell(c, ctx, s, 2, 1, null);
        s = make(PetState.ADULT, 2); s.asleep = true; s.poop = 1;
        cell(c, ctx, s, 3, 1, null);
        cell(c, ctx, make(PetState.ADULT, 0), 4, 1, "*");
        s = make(PetState.ADULT, 0); s.dead = true;
        cell(c, ctx, s, 5, 1, null);
        save(bmp, "pets.png");

        MenuPanel m = new MenuPanel(ctx, new MenuPanel.Host() {
            @Override public void act(int id) { }
            @Override public void gameDone(boolean won) { }
            @Override public void close() { }
        });
        m.refresh(make(PetState.ADULT, 0), null);
        m.measure(View.MeasureSpec.makeMeasureSpec(640, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        m.layout(0, 0, m.getMeasuredWidth(), m.getMeasuredHeight());
        Bitmap mb = Bitmap.createBitmap(m.getMeasuredWidth(), m.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
        Canvas mc = new Canvas(mb);
        mc.drawColor(0xFFDCE8F2);
        m.draw(mc);
        save(mb, "menu.png");
    }

    private void save(Bitmap b, String name) throws Exception {
        File dir = new File(System.getProperty("renderOut", "build/render"));
        dir.mkdirs();
        try (FileOutputStream o = new FileOutputStream(new File(dir, name))) {
            b.compress(Bitmap.CompressFormat.PNG, 100, o);
        }
    }
}
