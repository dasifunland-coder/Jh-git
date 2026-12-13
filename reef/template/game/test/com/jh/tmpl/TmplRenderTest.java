package com.jh.tmpl;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;

import static org.junit.Assert.*;

/**
 * 배경화면 장면을 진짜로 그려(Robolectric NATIVE) build/render/tmpl.png 에 나란히 저장(홈 화면 아이콘 자리 흰 네모 포함).
 * 썸네일 res/drawable-nodpi/tmpl_thumb.png(세로 270×585, 연결 규칙 7번)도 여기서 만든다. 앱 화면은 build/render/app.png.
 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34)
public class TmplRenderTest {
    static final int W = 540, H = 1170;

    static TmplScene scene(double sec) {
        Font.get(org.robolectric.RuntimeEnvironment.getApplication());
        TmplScene s = new TmplScene(new Tmpl(), 1.5f);
        s.size(W, H);
        for (int i = 0; i < (int) (sec / 0.04); i++) s.step(0.04);
        return s;
    }

    static void icons(Canvas c) {
        Paint ip = new Paint(Paint.ANTI_ALIAS_FLAG);
        ip.setColor(0x99FFFFFF);
        for (int row = 0; row < 2; row++) for (int col = 0; col < 4; col++) {
            float x = 44 + col * 125, y = row == 0 ? 210 : 1000;
            c.drawRoundRect(x, y, x + 76, y + 76, 22, 22, ip);
        }
    }

    @Test
    public void renders() throws Exception {
        Bitmap all = Bitmap.createBitmap(W * 2 + 10, H, Bitmap.Config.ARGB_8888);
        Canvas big = new Canvas(all);
        big.drawColor(0xFF222222);
        for (int k = 0; k < 2; k++) {
            TmplScene s = scene(2);
            if (k == 1) {
                s.showRecap("3시간 동안 점수 5400점을 모았어요");
                for (int i = 0; i < 5; i++) assertEquals(TmplScene.TAP_ACT, s.tap(W * (0.3f + 0.1f * i), H * 0.5f));
                s.step(0.2);
            }
            Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            s.draw(c);
            if (k == 0) {
                assertEquals("꼬리표 톡 → 게임 화면", TmplScene.TAP_MENU, s.tap(s.tagRect().centerX(), s.tagRect().centerY()));
                save(Bitmap.createScaledBitmap(b, 270, 585, true), "res/drawable-nodpi/tmpl_thumb.png");
            }
            icons(c);
            big.drawBitmap(b, k * (W + 10), 0, null);
        }
        save(all, "build/render/tmpl.png");
    }

    @Test
    public void lockedIgnoresTap() {
        TmplScene s = scene(0.1);
        s.locked = true;
        assertEquals(TmplScene.TAP_NONE, s.tap(W / 2f, H / 2f));
        assertEquals("잠금화면에서도 꼬리표는 열린다", TmplScene.TAP_MENU, s.tap(s.tagRect().centerX(), s.tagRect().centerY()));
    }

    @Test
    @Config(sdk = 34, qualifiers = "w360dp-h780dp-xxhdpi")
    public void appRender() throws Exception {
        MainActivity a = org.robolectric.Robolectric.buildActivity(MainActivity.class).setup().visible().get();
        android.view.ViewGroup content = a.findViewById(android.R.id.content);
        android.view.View child = ((android.view.ViewGroup) content.getChildAt(0)).getChildAt(0);
        int w = 1080;
        child.measure(android.view.View.MeasureSpec.makeMeasureSpec(w, android.view.View.MeasureSpec.EXACTLY), android.view.View.MeasureSpec.makeMeasureSpec(0, android.view.View.MeasureSpec.UNSPECIFIED));
        child.layout(0, 0, w, child.getMeasuredHeight());
        Bitmap bm = Bitmap.createBitmap(w, child.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bm);
        cv.drawColor(MainActivity.BG);
        child.draw(cv);
        save(bm, "build/render/app.png");
    }

    static void save(Bitmap b, String path) throws Exception {
        File f = new File(path);
        f.getParentFile().mkdirs();
        try (FileOutputStream o = new FileOutputStream(f)) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
    }
}
