package com.jh.claudebuddy;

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

/** 자세마다 배경화면을 그려 build/render/poses.png 에 나란히 저장한다(홈 화면 아이콘 자리 흰 네모 포함). */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34)
public class RenderTest {
    static final int W = 540, H = 1170;

    @Test
    public void renders() throws Exception {
        String[][] evs = {
                {"tool", "Edit", "player.gd"}, {"tool", "Read", "WORLD.md"}, {"prompt", "", ""},
                {"ask", "", "Claude needs your permission to use Bash"}, {"stop", "", ""}, {"walk", "", ""}, {"sleep", "", ""}};
        float[] hours = {22, 22, 14, 22, 14, 14, 23};
        int n = evs.length;
        Bitmap all = Bitmap.createBitmap(W * n + 10 * (n - 1), H, Bitmap.Config.ARGB_8888);
        Canvas ac = new Canvas(all);
        ac.drawColor(0xFFFFFFFF);
        long base = 1_700_000_000_000L;
        for (int i = 0; i < n; i++) {
            Brain b = new Brain();
            String e = evs[i][0];
            long now = base;
            if (e.equals("walk")) { b.onEvent("stop", "", "", base - 60_000); }
            else if (e.equals("sleep")) { b.onEvent("stop", "", "", base - 3600_000); }
            else { b.onEvent(e, evs[i][1], evs[i][2], base - 5_000); }
            for (int k = 0; k < 4; k++) b.onEvent("tool", "Bash", "x", base - 3600_000 * 30);   // 무시돼야 함(옛 소식)
            Scene s = new Scene(b);
            s.hourOverride = hours[i];
            s.size(W, H);
            Bitmap bm = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bm);
            for (int f = 0; f < 80; f++) s.draw(c, now + f * 100, true);   // 제자리로 걸어가게
            if (i == 3) assertEquals(Brain.Pose.ASK, b.pose(now));
            if (i == 6) assertEquals(Brain.Pose.SLEEP, b.pose(now));
            Paint ip = new Paint(Paint.ANTI_ALIAS_FLAG);
            ip.setColor(0x55FFFFFF);
            for (int row = 0; row < 2; row++) for (int col = 0; col < 4; col++) {
                float x = 44 + col * 125, y = row == 0 ? 380 : 1040;
                c.drawRoundRect(x, y, x + 76, y + 76, 22, 22, ip);
            }
            ac.drawBitmap(bm, i * (W + 10), 0, null);
        }
        File out = new File("build/render");
        out.mkdirs();
        try (FileOutputStream fo = new FileOutputStream(new File(out, "poses.png"))) {
            all.compress(Bitmap.CompressFormat.PNG, 100, fo);
        }
    }

    @Test
    public void labels() {
        Brain b = new Brain();
        b.onEvent("tool", "Edit", "player.gd", 1000);
        assertEquals("파일 고치는 중: player.gd", b.bubble(2000, true));
        assertEquals(Brain.Pose.TYPE, b.pose(2000));
        assertEquals(Brain.Pose.WALK, b.pose(1000 + Brain.WORK_TIMEOUT + 1));
        assertTrue(b.onMessage("{\"e\":\"stop\"}", 3000));
        assertEquals(Brain.Pose.DONE, b.pose(3500));
        assertFalse(b.onMessage("not json", 4000));
    }
}
