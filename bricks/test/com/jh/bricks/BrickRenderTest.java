package com.jh.bricks;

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
 * 배경화면 장면을 겹(무늬)·진행별로 그려 build/render/bricks.png 에 나란히 저장한다(홈 화면 아이콘 자리 흰 네모 포함).
 * 무늬 5종 견본은 build/render/patterns.png. 썸네일 res/drawable-nodpi/bricks_thumb.png 도 여기서 만든다.
 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34)
public class BrickRenderTest {
    private static final int W = 540, H = 1170;

    private BrickScene scene(int layer, int balls, double sec, long seed) {
        Font.get(org.robolectric.RuntimeEnvironment.getApplication());
        Bricks g = new Bricks();
        g.layer = layer;
        g.ballLvl = balls - 1;
        g.powLvl = 0;
        g.scraps = 12_345;
        g.torn = Bricks.quota(layer) / 4;
        BrickScene s = new BrickScene(g, 1.5f);
        s.size(W, H);
        int n = (int) (sec / 0.04);
        for (int i = 0; i < n; i++) s.step(0.04);
        return s;
    }

    private void icons(Canvas c) {
        Paint ip = new Paint(Paint.ANTI_ALIAS_FLAG);
        ip.setColor(0x99FFFFFF);
        for (int row = 0; row < 2; row++) for (int col = 0; col < 4; col++) {
            float x = 44 + col * 125, y = row == 0 ? 210 : 1000;
            c.drawRoundRect(x, y, x + 76, y + 76, 22, 22, ip);
        }
    }

    @Test
    public void renders() throws Exception {
        Object[][] shots = {
                {0, 2, 4.0, null},
                {1, 3, 6.0, null},
                {2, 3, 5.0, "8시간 동안 벽지 껍질 3.2만장을 모았어요"},
                {3, 4, 7.0, null},
                {4, 5, 8.0, null},
        };
        Bitmap all = Bitmap.createBitmap(W * shots.length + 10 * (shots.length - 1), H, Bitmap.Config.ARGB_8888);
        Canvas big = new Canvas(all);
        big.drawColor(0xFF222222);
        for (int k = 0; k < shots.length; k++) {
            Object[] o = shots[k];
            BrickScene s = scene((int) o[0], (int) o[1], (double) o[2], k);
            if (o[3] != null) s.showRecap((String) o[3]);
            if (k == 1) {
                // 빈 곳 톡 → 공 하나 더
                int before = s.b.balls.size();
                assertEquals(BrickScene.TAP_ACT, s.tap(W * 0.5f, H * 0.58f));
                assertEquals(before + 1, s.b.balls.size());
                s.step(0.15);
            }
            Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            s.draw(c);
            if (k == 0) {
                assertEquals("꼬리표 톡 → 앱", BrickScene.TAP_MENU, s.tap(s.tagRect().centerX(), s.tagRect().centerY()));
                File th = new File("res/drawable-nodpi/bricks_thumb.png");
                th.getParentFile().mkdirs();
                Bitmap sm = Bitmap.createScaledBitmap(b, 270, 585, true);
                try (FileOutputStream out = new FileOutputStream(th)) { sm.compress(Bitmap.CompressFormat.PNG, 100, out); }
            }
            icons(c);
            big.drawBitmap(b, k * (W + 10), 0, null);
        }
        save(all, "build/render/bricks.png");
    }

    /** 겹 벗기는 순간(배너·떨어지는 조각) 한 장 */
    @Test
    public void layerPeel() throws Exception {
        BrickScene s = scene(0, 3, 3.0, 9);
        // 마지막 판에서 칸 하나만 남기고 찢어서 겹을 마저 벗김
        s.g.board = Bricks.boards(0) - 1;
        s.b.layBoard(false);
        boolean kept = false;
        for (Board.Row r : s.b.rows) for (int i = 0; i < Board.COLS; i++) if (r.c[i] != null) { if (kept) r.c[i] = null; else kept = true; }
        Board.Row row = null;
        int k = -1;
        for (Board.Row r : s.b.rows) {
            if (r.y < s.b.fy) continue;
            for (int i = 0; i < Board.COLS; i++) if (r.c[i] != null) { row = r; k = i; break; }
            if (row != null) break;
        }
        assertNotNull(row);
        s.b.damage(row, k, 1e9);
        s.step(0.04);
        assertEquals(1, s.g.layer);
        for (int i = 0; i < 24; i++) s.step(0.04);
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        s.draw(new Canvas(b));
        save(b, "build/render/peel.png");
    }

    /** 낙서 대장: 갓 나왔을 때 / 많이 지워졌을 때 나란히, 쓰러뜨리면 다음 겹 */
    @Test
    public void bossRender() throws Exception {
        BrickScene s = scene(9, 3, 3.0, 3);
        assertNotNull("10겹째엔 낙서 대장", s.b.boss);
        assertTrue(s.b.rows.isEmpty());
        Bitmap all = Bitmap.createBitmap(W * 2 + 10, H, Bitmap.Config.ARGB_8888);
        Canvas big = new Canvas(all);
        big.drawColor(0xFF222222);
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        s.draw(new Canvas(b));
        big.drawBitmap(b, 0, 0, null);
        s.g.bossHp = s.b.boss.max * 0.35;
        s.b.damageBoss(1e-9, s.b.boss.x, s.b.boss.y + s.b.boss.h / 2);
        for (int i = 0; i < 3; i++) s.step(0.04);
        b.eraseColor(0);
        s.draw(new Canvas(b));
        big.drawBitmap(b, W + 10, 0, null);
        save(all, "build/render/boss.png");
        double before = s.g.scraps;
        assertTrue(s.b.damageBoss(1e12, s.b.boss.x, s.b.boss.y));
        assertEquals(10, s.g.layer);
        assertNull(s.b.boss);
        assertTrue(s.g.scraps > before);
        assertFalse(s.b.rows.isEmpty());
    }

    /** 칸 하나를 골라 종류를 바꾸고 찢음(가운데쯤, 이웃이 있는 칸) */
    private static boolean blowCell(BrickScene s, int kind, int col0) {
        java.util.List<Board.Row> rows = s.b.rows;
        for (int dc = 0; dc < 5; dc++) for (int ri = 1; ri < rows.size() - 1; ri++) {
            int col = 1 + Math.floorMod(col0 - 1 + dc, Board.COLS - 2);
            Board.Row r = rows.get(ri);
            if (r.y < s.b.fy + s.b.cellH) continue;
            Board.Cell c = r.c[col];
            if (c == null || r.c[col - 1] == null || r.c[col + 1] == null) continue;
            c.kind = kind;
            return s.b.damage(r, col, 1e9);
        }
        // 이웃이 다 있는 칸이 없으면 띠 안의 아무 칸
        for (Board.Row r : rows) {
            if (r.y < s.b.fy) continue;
            for (int col = 0; col < Board.COLS; col++) if (r.c[col] != null) { r.c[col].kind = kind; return s.b.damage(r, col, 1e9); }
        }
        return false;
    }

    /** v7: 공 종류·강화, 물 얼룩·압정, 낙서 대장 등장·퇴장, 새 무늬 → build/render/v7.png, 무늬 9종 → patterns.png */
    @Test
    public void v7Render() throws Exception {
        Bitmap all = Bitmap.createBitmap(W * 4 + 30, H, Bitmap.Config.ARGB_8888);
        Canvas big = new Canvas(all);
        big.drawColor(0xFF222222);
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);

        // 1) 공 종류 넷 + 강화 +7/+5, 물 얼룩·압정 터지는 순간
        Font.get(org.robolectric.RuntimeEnvironment.getApplication());
        Bricks g = new Bricks();
        g.layer = 13; g.bestLayer = 13; g.ballLvl = 6; g.powLvl = 2; g.scraps = 98_765;
        g.kinds = 0b1111; g.ballEnh = 7; g.boatEnh = 5;
        BrickScene s = new BrickScene(g, 1.5f);
        s.size(W, H);
        for (int i = 0; i < 100; i++) s.step(0.04);
        int kinds = 0;
        for (Board.Ball ball : s.b.balls) kinds |= 1 << ball.kind;
        assertEquals("공 종류 넷이 다 날아요", 0b1111, kinds);
        assertTrue(blowCell(s, Board.WATER, 2));
        for (int i = 0; i < 4; i++) s.step(0.04);
        assertTrue(blowCell(s, Board.PIN, 5));
        for (int i = 0; i < 3; i++) s.step(0.04);
        s.draw(new Canvas(b));
        big.drawBitmap(b, 0, 0, null);

        // 2) 낙서 대장이 그려지는 중
        s = scene(19, 3, 1.0, 5);
        assertNotNull(s.b.boss);
        s.b.boss.age = 0.95f;
        b.eraseColor(0);
        s.draw(new Canvas(b));
        big.drawBitmap(b, W + 10, 0, null);

        // 3) 낙서 대장이 둘로 찢겨 떨어짐
        assertTrue(s.b.damageBoss(1e15, s.b.boss.x, s.b.boss.y));
        for (int i = 0; i < 9; i++) s.step(0.04);
        b.eraseColor(0);
        s.draw(new Canvas(b));
        big.drawBitmap(b, (W + 10) * 2, 0, null);

        // 4) 새 무늬(넝쿨 잎)
        s = scene(6, 4, 6.0, 6);
        b.eraseColor(0);
        s.draw(new Canvas(b));
        big.drawBitmap(b, (W + 10) * 3, 0, null);
        save(all, "build/render/v7.png");

        Patterns pt = new Patterns(3f);
        int ts = pt.size * 3;
        Bitmap grid = Bitmap.createBitmap(ts * 3 + 40, ts * 3 + 40, Bitmap.Config.ARGB_8888);
        Canvas gc = new Canvas(grid);
        gc.drawColor(0xFFF3ECDD);
        Paint fp = new Paint();
        for (int i = 0; i < Bricks.PATTERNS; i++) {
            android.graphics.BitmapShader sh = new android.graphics.BitmapShader(pt.tile(i), android.graphics.Shader.TileMode.REPEAT, android.graphics.Shader.TileMode.REPEAT);
            fp.setShader(sh);
            float x = 10 + (i % 3) * (ts + 10), y = 10 + (i / 3) * (ts + 10);
            gc.save();
            gc.translate(x, y);
            gc.drawRect(0, 0, ts, ts, fp);
            gc.restore();
        }
        save(grid, "build/render/patterns.png");
    }

    /** v8: 10겹 기념 도장 + 다녀오셨어요 쪽지(벗긴 겹 견본) + 확인 모드 / 연달아 찢기 → build/render/v8.png */
    @Test
    public void v8Render() throws Exception {
        Bricks.clock = 1765584000000L + 9 * 3600_000L; // 2025-12-13 한국 시간 낮
        Bitmap all = Bitmap.createBitmap(W * 2 + 10, H, Bitmap.Config.ARGB_8888);
        Canvas big = new Canvas(all);
        big.drawColor(0xFF222222);
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        BrickScene s = scene(9, 4, 2.0, 8);
        s.g.recapLayer = 6;
        s.g.lastSeen = Bricks.clock - 3 * 3600_000L;
        assertTrue(s.b.damageBoss(1e15, s.b.boss.x, s.b.boss.y));
        assertEquals(1, s.g.stamps());
        for (int i = 0; i < 10; i++) s.step(0.04);
        s.g.rate = 3;
        String recap = s.g.catchUp(Bricks.clock);
        assertNotNull(recap);
        assertEquals(6, s.g.recapFrom);
        assertEquals(10, s.g.recapTo);
        s.showRecap(recap);
        s.probe = "확인 · 25fps (목표 25) · 그리기 6ms\n톡 터치 · 반응 18ms · 넘김 3 · xOff 0.50\n배터리 87% · 시간당 -0.6%";
        s.draw(new Canvas(b));
        big.drawBitmap(b, 0, 0, null);

        // 연달아 찢기: 0.6초 안에 칸을 여러 개 → 흩날림이 커지고 'N연속!'
        s = scene(2, 3, 3.0, 9);
        int torn = 0;
        for (int step = 0; step < 14 && torn < 10; step++) {
            for (Board.Row r : s.b.rows) {
                if (r.y < s.b.fy) continue;
                boolean hit = false;
                for (int k = 0; k < Board.COLS; k++) if (r.c[k] != null && r.c[k].kind == Board.PLAIN) { s.b.damage(r, k, 1e9); torn++; hit = true; break; }
                if (hit) break;
            }
            s.step(0.04);
        }
        assertTrue("연속 " + s.tearCombo, s.tearCombo >= 8);
        for (int i = 0; i < 4; i++) s.step(0.04);
        b.eraseColor(0);
        s.draw(new Canvas(b));
        big.drawBitmap(b, W + 10, 0, null);
        save(all, "build/render/v8.png");
        Bricks.clock = 0;
    }

    /** v9: 가위 칸이 줄을 싹둑 + 종이 폭풍 → build/render/v9.png */
    @Test
    public void v9Render() throws Exception {
        BrickScene s = scene(4, 6, 5.0, 11);
        s.g.powLvl = 6;
        int before = s.b.cellsAlive();
        assertTrue(blowCell(s, Board.SCISSORS, 3));
        assertTrue("가위가 줄을 통째로", before - s.b.cellsAlive() >= 3);
        s.b.storm = Board.STORM_SEC;
        for (int i = 0; i < 6; i++) s.step(0.04);
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        s.draw(new Canvas(b));
        save(b, "build/render/v9.png");
    }

    /** v10 스테이지: 꽉 찬 첫 판 / 모양 판(하트 등) / 다음 판이 스르륵 내려오는 순간 → build/render/v10.png */
    @Test
    public void v10Render() throws Exception {
        Bitmap all = Bitmap.createBitmap(W * 3 + 20, H, Bitmap.Config.ARGB_8888);
        Canvas big = new Canvas(all);
        big.drawColor(0xFF222222);
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        BrickScene s = scene(1, 3, 1.2, 1);
        s.draw(new Canvas(b));
        big.drawBitmap(b, 0, 0, null);
        // 하트 판 찾기
        int lay = 0, bd = 1;
        search:
        for (int L = 0; L < 9; L++) for (int k = 1; k < Bricks.boards(L); k++) if (Bricks.shape(L, k) == 2) { lay = L; bd = k; break search; }
        s = scene(lay, 3, 0.1, 2);
        s.g.board = bd;
        s.b.layBoard(false);
        for (int i = 0; i < 30; i++) s.step(0.04);
        b.eraseColor(0);
        s.draw(new Canvas(b));
        big.drawBitmap(b, W + 10, 0, null);
        // 판을 다 찢은 직후: 다음 판이 띠 위에서 내려오는 중
        for (Board.Row r : s.b.rows) java.util.Arrays.fill(r.c, null);
        s.step(0.04);
        for (int i = 0; i < 4; i++) s.step(0.04);
        b.eraseColor(0);
        s.draw(new Canvas(b));
        big.drawBitmap(b, (W + 10) * 2, 0, null);
        save(all, "build/render/v10.png");
    }

    /** 블럭 뒤 사진: 가짜 풍경 사진을 넣고 찢긴 자리로 보이는지 */
    @Test
    public void photoRender() throws Exception {
        Bitmap ph = Bitmap.createBitmap(1200, 1600, Bitmap.Config.ARGB_8888);
        Canvas pc = new Canvas(ph);
        Paint pp = new Paint(Paint.ANTI_ALIAS_FLAG);
        pp.setShader(new android.graphics.LinearGradient(0, 0, 0, 1600, new int[]{0xFF6FA8DC, 0xFFF6C38B, 0xFFE9806E}, null, android.graphics.Shader.TileMode.CLAMP));
        pc.drawRect(0, 0, 1200, 1600, pp);
        pp.setShader(null);
        pp.setColor(0xFFFFE8A8);
        pc.drawCircle(780, 760, 150, pp);
        pp.setColor(0xFF4F7B5A);
        pc.drawOval(-300, 880, 800, 1500, pp);
        pp.setColor(0xFF3D6347);
        pc.drawOval(400, 940, 1600, 1600, pp);
        BrickScene s = scene(1, 3, 6.0, 4);
        s.setPhoto(ph);
        assertTrue(s.hasPhoto());
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        s.draw(c);
        icons(c);
        save(b, "build/render/photo.png");
    }

    /** 앱 화면(주아체) 한 장: build/render/app.png */
    @Test
    @Config(sdk = 34, qualifiers = "w360dp-h780dp-xxhdpi")
    public void appRender() throws Exception {
        Bricks g = Store.bricks(org.robolectric.RuntimeEnvironment.getApplication());
        g.scraps = 5_000; g.bestLayer = 9; g.layer = 9; g.seen = 0b1011_1111; g.bossDown = 1; g.ballEnh = 3; g.boatEnh = 1; g.kinds = 0b11;
        MainActivity a = org.robolectric.Robolectric.buildActivity(MainActivity.class).setup().visible().get();
        android.view.ViewGroup content = a.findViewById(android.R.id.content);
        android.view.View sv = content.getChildAt(0);
        android.view.View child = ((android.view.ViewGroup) sv).getChildAt(0);
        int w = 1080;
        child.measure(android.view.View.MeasureSpec.makeMeasureSpec(w, android.view.View.MeasureSpec.EXACTLY), android.view.View.MeasureSpec.makeMeasureSpec(0, android.view.View.MeasureSpec.UNSPECIFIED));
        child.layout(0, 0, w, child.getMeasuredHeight());
        Bitmap bm = Bitmap.createBitmap(w, child.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bm);
        cv.drawColor(MainActivity.BG);
        child.draw(cv);
        save(bm, "build/render/app.png");
        // 첫 실행 안내 쪽지(화면 전체)
        android.view.View root = content;
        Bitmap gb = Bitmap.createBitmap(root.getWidth() > 0 ? root.getWidth() : 1080, root.getHeight() > 0 ? root.getHeight() : 2340, Bitmap.Config.ARGB_8888);
        org.robolectric.shadows.ShadowLooper.idleMainLooper();
        root.draw(new Canvas(gb));
        save(gb, "build/render/guide.png");
    }

    private static void save(Bitmap b, String path) throws Exception {
        File f = new File(path);
        f.getParentFile().mkdirs();
        try (FileOutputStream o = new FileOutputStream(f)) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
    }
}
