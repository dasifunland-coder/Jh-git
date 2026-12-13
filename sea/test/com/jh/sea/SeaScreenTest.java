package com.jh.sea;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;

import static org.junit.Assert.*;

/** 단독 앱 게임 화면이 공통부 없이 뜨는지, 그림을 build/render/screen.png 로 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w360dp-h780dp-xxhdpi")
public class SeaScreenTest {
    @Test
    public void screenRenders() throws Exception {
        SeaActivity a = Robolectric.buildActivity(SeaActivity.class).setup().visible().get();
        assertNull("단독 앱엔 지도 단추 없음", a.topButton());
        ViewGroup content = a.findViewById(android.R.id.content);
        View sv = content.getChildAt(0);
        View child = ((ViewGroup) sv).getChildAt(0);
        child.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int h = Math.max(2340, child.getMeasuredHeight());
        child.layout(0, 0, 1080, h);
        Bitmap b = Bitmap.createBitmap(1080, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        sv.getBackground().setBounds(0, 0, 1080, h);
        sv.getBackground().draw(c);
        child.draw(c);
        File f = new File("build/render/screen.png");
        f.getParentFile().mkdirs();
        try (FileOutputStream o = new FileOutputStream(f)) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
    }
}
