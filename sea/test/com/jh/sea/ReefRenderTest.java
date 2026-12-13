package com.jh.sea;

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
import java.util.Random;

import static org.junit.Assert.*;

/**
 * 배경화면 장면을 바다·시각·단계별로 그려 build/render/reef.png 에 나란히 저장하고(홈 화면 아이콘 자리 흰 네모 포함),
 * 물고기 40종 도감을 build/render/fish.png 로 그린다. 톡·손님·알약도 확인.
 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34)
public class ReefRenderTest {
    private static final int W = 540, H = 1170;

    private ReefScene scene(int sea, int stage, int fishPer, float hour) {
        Font.get(org.robolectric.RuntimeEnvironment.getApplication());  // 앱처럼 주아체로
        Reef r = new Reef();
        r.rnd = new Random(3);
        r.sea = sea;
        r.stage = stage;
        r.moved = sea;
        r.glow = 12_345;
        int open = Reef.unlockedSpecies(stage);
        for (int j = 0; j < open; j++) r.fish[sea * Reef.PER_SEA + j] = Math.min(Reef.MAX_COPY, fishPer);
        for (int i = 0; i < Reef.DECORS; i++) r.decor[i] = i < Reef.decorSlots(stage);
        r.nextVisit = Long.MAX_VALUE;
        ReefScene s = new ReefScene(r, 1.5f);
        s.autoClock = false;
        s.economy = false;
        s.hourOverride = hour;
        s.size(W, H);
        for (int i = 0; i < 60; i++) s.step(0.05);
        return s;
    }

    private void icons(Canvas c) {
        Paint ip = new Paint(Paint.ANTI_ALIAS_FLAG);
        ip.setColor(0x99FFFFFF);
        for (int row = 0; row < 2; row++) for (int col = 0; col < 4; col++) {
            float x = 44 + col * 125, y = row == 0 ? 380 : 1040;
            c.drawRoundRect(x, y, x + 76, y + 76, 22, 22, ip);
        }
    }

    @Test
    public void renders() throws Exception {
        Object[][] shots = {
                {0, 4, 2, 11f, false, null},
                {0, 2, 1, 18.2f, false, "8시간 동안 물고기들이 물빛 3.2만을 모았어요"},
                {1, 3, 2, 10f, false, null},
                {2, 4, 2, 23f, false, null},
                {3, 5, 2, 22.5f, false, null},
                {0, 4, 2, 23.5f, true, "자는 동안 물빛 1.2만"},
        };
        Bitmap all = Bitmap.createBitmap(W * shots.length + 10 * (shots.length - 1), H, Bitmap.Config.ARGB_8888);
        Canvas big = new Canvas(all);
        big.drawColor(0xFF222222);
        for (int k = 0; k < shots.length; k++) {
            Object[] o = shots[k];
            ReefScene s = scene((int) o[0], (int) o[1], (int) o[2], (float) o[3]);
            s.locked = (boolean) o[4];
            if (o[5] != null) s.showRecap((String) o[5]);
            if (k == 0) {
                // 톡: 물빛 오르고 파문
                double g = s.r.glow;
                assertEquals(ReefScene.TAP_ACT, s.tap(W * 0.3f, H * 0.45f));
                assertTrue(s.r.glow > g);
                // 콤보: 빠르게 10번 톡하면 소나기
                for (int i = 2; i <= Reef.COMBO_SHOWER; i++) { s.clock += 300; s.tap(W * 0.3f, H * 0.45f); }
                assertEquals(Reef.COMBO_SHOWER, s.lastCombo);
                assertTrue(s.lastShower);
                s.step(0.25);
            }
            Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            s.draw(c);
            if (k == 0) {
                assertEquals("알약 톡 → 앱", ReefScene.TAP_MENU, s.tap(s.pillRect().centerX(), s.pillRect().centerY()));
                File th = new File("res/drawable-nodpi/reef_thumb.png");
                Bitmap sm = Bitmap.createScaledBitmap(b, 270, 585, true);
                try (FileOutputStream out = new FileOutputStream(th)) { sm.compress(Bitmap.CompressFormat.PNG, 100, out); }
            }
            icons(c);
            big.drawBitmap(b, k * (W + 10), 0, null);
        }
        save(all, "build/render/reef.png");
    }

    @Test
    public void visitorComesAndBefriends() {
        ReefScene s = scene(0, 2, 1, 12f);
        s.clock = 1_000_000L;
        s.r.nextVisit = s.clock - 1;
        s.step(0.05);
        assertFalse(s.visitorShown());   // 먼저 물결 예고
        assertTrue(s.visitorWarning());
        for (int i = 0; i < 64; i++) s.step(0.05);
        assertTrue(s.visitorShown());
        for (int i = 0; i < 100; i++) s.step(0.05);
        assertEquals(ReefScene.TAP_ACT, s.tap(s.visitorX(), s.visitorY()));
        assertTrue(s.r.friend[0]);
        assertFalse(s.visitorShown());
        assertTrue(s.r.nextVisit > s.clock);
    }

    @Test
    public void newFishHatchesFromTurtle() {
        ReefScene s = scene(0, 1, 0, 12f);
        assertEquals(0, s.fishOnScreen());
        s.r.fish[0] = 2;
        s.step(0.05);
        assertEquals(2, s.fishOnScreen());
    }

    /** 톡 → 사료가 떨어지고 물고기들이 모여 먹음. 움직이는 시안용 프레임을 build/render/feed/ 에 저장 */
    @Test
    public void feedingDrawsFishAndBreeds() throws Exception {
        ReefScene s = scene(0, 3, 2, 11f);   // 10종 × 2 = 20마리(상한 24 아래라 새끼가 태어날 수 있게)
        s.clock = 10_000_000L;
        s.r.fed = Reef.BREED_FEED - 4;   // 시안에서 새끼가 태어나게
        File dir = new File("build/render/feed");
        dir.mkdirs();
        int frame = 0, eaten = 0;
        float[][] taps = {{0.32f, 0.38f}, {0.68f, 0.30f}, {0.5f, 0.5f}};
        for (int i = 0; i < 190; i++) {
            if (i == 4 || i == 70 || i == 120) {
                float[] tp = taps[i == 4 ? 0 : i == 70 ? 1 : 2];
                s.tap(W * tp[0], H * tp[1]);
                if (i == 4) assertTrue("톡하면 사료가 떨어짐", s.pelletCount() >= 3);
            }
            s.clock += 50;
            s.step(0.05);
            eaten += s.eatenEvents;
            s.eatenEvents = 0;
            if (i % 2 == 0) frame(s, dir, frame++);
        }
        assertTrue("물고기가 사료를 먹음: " + eaten, eaten >= 6);
        assertTrue("새끼가 태어남", s.r.youngCount() >= 1);
        assertEquals("새끼는 알 또는 물고기로 보임", s.r.youngCount(), s.youngOnScreen() + s.eggsOnScreen());
        // 시간이 흐르면 새끼가 자람(빨리 감기)
        for (int i = 0; i < 90; i++) {
            s.clock += Reef.GROW_MS / 60;
            s.step(0.05);
            if (i % 2 == 0) frame(s, dir, frame++);
        }
        assertEquals("다 자라서 어른이 됨", 0, s.r.youngCount());
        assertEquals(0, s.youngOnScreen());
        assertEquals(s.r.fishCount(), s.fishOnScreen());
    }

    /** 사료 14알째 → 부모 곁에 종이 알 → 가라앉아 흔들림 → 네 귀 펴며 새끼 → 부모 꼬리 뒤 따라다님. 시안 프레임 build/render/egg/ */
    @Test
    public void eggHatchesAndFollowsMom() throws Exception {
        ReefScene s = scene(0, 4, 1, 11f);
        s.clock = 10_000_000L;
        s.r.fed = Reef.BREED_FEED - 1;
        File dir = new File("build/render/egg");
        dir.mkdirs();
        int frame = 0;
        s.tap(W * 0.5f, H * 0.35f);
        boolean laid = false;
        for (int i = 0; i < 200 && !laid; i++) {
            s.clock += 50; s.step(0.05);
            laid = s.eggsOnScreen() > 0;
            if (i % 3 == 0) frame(s, dir, frame++);
        }
        assertTrue("사료를 먹으면 알이 생김", laid);
        assertEquals("알일 땐 새끼가 아직 안 보임", 0, s.youngOnScreen());
        assertEquals(1, s.r.youngCount());
        int born = 0;
        // 알이 가라앉고 흔들리다 깨기까지(약 21초). 시안은 기다리는 동안 프레임을 듬성듬성, 깨는 순간은 촘촘히
        for (int i = 0; i < 520; i++) {
            s.clock += 50; s.step(0.05);
            born += s.bornEvents; s.bornEvents = 0;
            float left = ReefScene.EGG_TIME - (i * 0.05f);
            if (i % 12 == 0 || (left < 2.5f && left > -3f && i % 2 == 0)) frame(s, dir, frame++);
            if (left < 1.5f && left > -1.5f && i % 3 == 0 && s.eggsOnScreen() > 0) closeUp(s, dir, i);
            if (s.eggsOnScreen() == 0 && left < -3f) break;
        }
        assertEquals("알이 깨서 새끼가 됨", 0, s.eggsOnScreen());
        assertEquals(1, s.youngOnScreen());
        assertEquals("깰 때 소리·저장 신호", 1, born);
        assertTrue("깰 때 종이 펴는 소리 신호", ReefScene.takeUnfold());
        assertEquals("새끼가 엄마 곁에 붙음", 1, s.youngWithMom());
        // 따라다니기: 몇 초 뒤에도 엄마 가까이
        float maxGap = 0;
        for (int i = 0; i < 160; i++) {
            s.clock += 50; s.step(0.05);
            if (i > 60) maxGap = Math.max(maxGap, s.momGap());
            if (i % 3 == 0) frame(s, dir, frame++);
        }
        assertTrue("엄마 꼬리 뒤 가까이(몸길이 배수 " + maxGap + ")", maxGap > 0 && maxGap < 2.2f);
        // 반쯤 자라면 혼자 다님
        s.clock += Reef.GROW_MS * 6 / 10;
        s.step(0.05); s.step(1.1);
        assertEquals("50% 넘으면 혼자", 0, s.youngWithMom());
    }

    /** 섞인 색 시안: 순종·섞인 색·물감 번짐 물고기를 나란히(build/render/genes.png), 장면이 mx대로 어른 색을 입히는지 */
    @Test
    public void genesRender() throws Exception {
        int sp0 = 0;
        int cw = 200, chh = 120, cols = Reef.PER_SEA;
        int rows = 4;
        Bitmap b = Bitmap.createBitmap(cols * cw, rows * chh, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.drawColor(0xFF2A6A8E);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setColor(0xFFFFF4DE);
        tp.setTextSize(13);
        tp.setTextAlign(Paint.Align.CENTER);
        int[] moms = {0, 3, 5, 1};
        for (int row = 0; row < rows; row++) {
            int sp = moms[row];
            for (int j = 0; j < cols; j++) {
                int mate = j;
                boolean rare = mate == sp;
                float x = j * cw + cw / 2f, y = row * chh + chh * 0.42f;
                FishArt.draw(c, p, Reef.SHAPE[sp], FishArt.mixCol(sp, mate, rare), x, y, Reef.SHAPE[sp] == Reef.JELLY ? 70 : 96, 1, 1.0f, 0);
                c.drawText(rare ? Reef.NAME[sp] + " 번짐" : Reef.NAME[sp] + "×" + Reef.NAME[mate], x, row * chh + chh - 12, tp);
            }
        }
        save(b, "build/render/genes.png");

        // 희귀 등급 시안: 바다마다 새 3종 + 보통·반짝·금박
        int gw = 200, gh = 120;
        Bitmap gb = Bitmap.createBitmap(9 * gw, 4 * gh, Bitmap.Config.ARGB_8888);
        Canvas gc = new Canvas(gb);
        gc.drawColor(0xFF2A6A8E);
        int[] news = {3, 6, 10};
        for (int sea = 0; sea < Reef.SEAS; sea++) for (int q = 0; q < 3; q++) for (int g = 0; g < 3; g++) {
            int sp = sea * Reef.PER_SEA + news[q];
            float x = (q * 3 + g) * gw + gw / 2f, y = sea * gh + gh * 0.42f;
            FishArt.draw(gc, p, Reef.SHAPE[sp], FishArt.mixCol(sp, sp, false, g), x, y, Reef.SHAPE[sp] == Reef.JELLY ? 70 : 96, 1, 2.0f + g, 0);
            gc.drawText((g > 0 ? Reef.GRADE_NAME[g] + " " : "") + Reef.NAME[sp], x, sea * gh + gh - 12, tp);
        }
        save(gb, "build/render/grades.png");

        ReefScene s = scene(0, 4, 2, 11f);
        s.r.mx.add(new int[]{sp0, 3, 0});
        s.r.mx.add(new int[]{1, 1, 1});
        s.step(0.05);
        assertEquals("mx대로 섞인 어른 2마리", 2, s.mixedAdultsOnScreen());
        s.step(0.05);
        assertEquals("다시 맞춰도 그대로", 2, s.mixedAdultsOnScreen());
        s.r.youngSp.add(new int[]{3, 0, 0}); s.r.youngBorn.add(new long[]{s.clock - ReefScene.EGG_FRESH_MS - 5});
        s.step(0.05);
        assertEquals("섞인 새끼", 1, s.mixedYoungOnScreen());
    }

    /** 살아 있는 바다: 물고기 톡 → 이름 쪽지, 거북 꿈 거품, 밤 색. build/render/life.png(낮·밤) */
    @Test
    public void lifeRender() throws Exception {
        Bitmap all = Bitmap.createBitmap(W * 2 + 10, H, Bitmap.Config.ARGB_8888);
        Canvas big = new Canvas(all);
        float[] hours = {11f, 22.5f};
        for (int k = 0; k < 2; k++) {
            ReefScene s = scene(0, 3, 1, hours[k]);
            s.r.taps = 5;
            s.r.mx.add(new int[]{4, 11, 0, 2});   // 금박 민트비늘(무늬는 무지개가시)
            s.r.fish[4] = Math.max(1, s.r.fish[4]);
            for (int i = 0; i < 100; i++) s.step(0.05);   // 꿈 거품이 뜰 때까지
            int idx = -1;
            for (int i = 0; i < s.fishOnScreen(); i++) if (s.fishX(i) > W * 0.15f && s.fishX(i) < W * 0.85f && s.fishY(i) > H * 0.25f && s.fishY(i) < H * 0.7f) { idx = i; break; }
            assertTrue(idx >= 0);
            s.tap(s.fishX(idx), s.fishY(idx));
            assertTrue("물고기를 톡 하면 이름 쪽지", s.infoShown());
            assertNotNull(s.infoNow());
            s.step(0.3);
            Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
            s.draw(new Canvas(b));
            big.drawBitmap(b, k * (W + 10), 0, null);
        }
        save(all, "build/render/life.png");
    }

    /** 화면을 새로 켰을 때: 갓 생긴 새끼(가게 선물 등)는 알로, 오래된 새끼는 바로 물고기로 */
    @Test
    public void freshYoungShowsAsEggOnResume() {
        Reef r = new Reef();
        r.rnd = new Random(3);
        r.fish[0] = 2;
        long now = 50_000_000L;
        r.youngSp.add(new int[]{0}); r.youngBorn.add(new long[]{now - 60_000});
        r.youngSp.add(new int[]{0}); r.youngBorn.add(new long[]{now - ReefScene.EGG_FRESH_MS - 1});
        r.nextVisit = Long.MAX_VALUE;
        ReefScene s = new ReefScene(r, 1.5f);
        s.autoClock = false; s.economy = false; s.clock = now;
        s.size(W, H);
        assertEquals(1, s.eggsOnScreen());
        assertEquals(1, s.youngOnScreen());
        assertEquals("오래된 새끼도 엄마 곁에서 시작", 1, s.youngWithMom());
    }

    /** 알 확대(원래 크기로 알 주변만) */
    private void closeUp(ReefScene s, File dir, int n) throws Exception {
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        s.draw(new Canvas(b));
        int cx = (int) Math.max(80, Math.min(W - 80, s.eggX())), cy = (int) Math.max(80, Math.min(H - 80, s.eggY()));
        save(Bitmap.createBitmap(b, cx - 80, cy - 90, 160, 120), new File(dir, String.format("close%03d.png", n)).getPath());
    }

    private void frame(ReefScene s, File dir, int n) throws Exception {
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        s.draw(new Canvas(b));
        save(Bitmap.createScaledBitmap(b, W / 2, H / 2, true), new File(dir, String.format("f%03d.png", n)).getPath());
    }

    @Test
    public void fishGallery() throws Exception {
        int cols = 6, cw = 180, chh = 120;
        int n = Reef.SPECIES + Reef.SEAS;
        Bitmap b = Bitmap.createBitmap(cols * cw, ((n + cols - 1) / cols) * chh, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.drawColor(0xFF1E4664);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setColor(0xFFFFF4DE);
        tp.setTextSize(15);
        tp.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < n; i++) {
            boolean v = i >= Reef.SPECIES;
            int shape = v ? Reef.VISITOR_SHAPE[i - Reef.SPECIES] : Reef.SHAPE[i];
            int[] col = v ? Reef.VISITOR_COL[i - Reef.SPECIES] : Reef.COL[i];
            float x = (i % cols) * cw + cw / 2f, y = (i / cols) * chh + chh * 0.42f;
            FishArt.draw(c, p, shape, col, x, y, shape == Reef.JELLY ? 70 : 96, 1, 1.0f, v ? 0.6f : 0);
            c.drawText(v ? Reef.VISITOR[i - Reef.SPECIES] : Reef.NAME[i], x, (i / cols) * chh + chh - 10, tp);
        }
        save(b, "build/render/fish.png");
    }

    /** 특별한 순간: 단계 오름·깨어남·금박 손님·해류 손님 예고와 친구. 프레임은 build/render/moments/ */
    @Test
    public void specialMoments() throws Exception {
        // 1) 단계 오름
        ReefScene s = scene(0, 2, 2, 12);
        ReefScene.takeCelebrate();
        int m0 = s.moments;
        s.r.stage = 3;
        frames(s, "stage", 40);
        assertEquals(m0 + 1, s.moments);
        assertTrue(ReefScene.takeCelebrate());
        // 2) 깨어남: 꽃가루가 더 많다
        ReefScene wk = scene(0, 4, 2, 12);
        wk.r.stage = Reef.STAGES;
        wk.step(0.05);
        int wakeBits = wk.bitsOnScreen();
        frames(wk, "wake", 50);
        ReefScene st = scene(0, 2, 2, 12);
        st.r.stage = 3;
        st.step(0.05);
        assertTrue("깨어날 때 꽃가루가 더 많아야 " + wakeBits + " vs " + st.bitsOnScreen(), wakeBits > st.bitsOnScreen());
        // 3) 금박 물고기가 옴: 빛기둥
        ReefScene g = scene(0, 3, 2, 12);
        int gm = g.moments, sp = 1;
        g.r.fish[sp]++;
        g.r.mx.add(new int[]{sp, sp, 0, 2});
        frames(g, "gold", 50);
        assertEquals(gm + 1, g.moments);
        assertEquals(1, g.gradedOnScreen(2));
        // 처음 화면을 맞출 때(이미 있던 금박)는 축하하지 않는다
        ReefScene g2 = new ReefScene(g.r, 1.5f);
        g2.autoClock = false; g2.economy = false; g2.hourOverride = 12;
        g2.size(W, H);
        for (int i = 0; i < 20; i++) g2.step(0.05);
        assertEquals(0, g2.moments);
        // 4) 해류 손님: 예고 → 등장 → 친구
        ReefScene v = scene(0, 3, 2, 21);
        v.r.nextVisit = 1;
        v.step(0.05);
        assertTrue(v.visitorWarning());
        assertFalse(v.visitorHere());
        frames(v, "visit", 64);   // 3.2초
        assertTrue(v.visitorHere());
        for (int i = 0; i < 40 && v.visitorX() < W * 0.35f; i++) v.step(0.25);
        int vm = v.moments;
        assertEquals(ReefScene.TAP_ACT, v.tap(v.visitorX(), v.visitorY()));
        assertEquals(vm + 1, v.moments);
        frames(v, "friend", 40);
    }

    private void frames(ReefScene s, String name, int n) throws Exception {
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        for (int i = 0; i < n; i++) {
            s.step(0.05);
            if (i % 2 == 0) {
                s.draw(c);
                save(b, String.format("build/render/moments/%s_%02d.png", name, i / 2));
            }
        }
    }

    private static void save(Bitmap b, String path) throws Exception {
        File f = new File(path);
        f.getParentFile().mkdirs();
        try (FileOutputStream o = new FileOutputStream(f)) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
    }
}
