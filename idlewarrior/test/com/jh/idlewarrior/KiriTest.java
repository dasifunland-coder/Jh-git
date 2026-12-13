package com.jh.idlewarrior;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;
import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** 코드 종이 그림(Kiri): 전사 17명이 도트 이름 그대로 나오는지, 발밑이 판의 같은 자리인지. 그림 build/render/kiri_heroes.png, kiri_battle.png */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34)
public class KiriTest {
    static final String[] LOOKS = {"w", "c01", "c02", "c03", "c04", "c11", "c12", "c13", "c14", "c21", "c22", "c23", "c24", "c31", "c32", "c33", "c34"};

    @Test
    public void namesMapToPaper() {
        for (String l : LOOKS) {
            assertTrue(l, Kiri.can("px_" + l + "_idle"));
            assertEquals(l, Kiri.heroLook("px_" + l + "_idle"));
        }
        assertTrue(Kiri.can("c01_icon"));
        assertTrue(Kiri.can("px_c34_icon"));
        assertTrue("동작 프레임은 정지 그림을 움직여 대신한다", !Kiri.can("px_c01_atk_3"));
        assertTrue(!Kiri.can("px_m_slime"));
        assertNull(Kiri.bitmap("px_c05_idle"));
        Context c = RuntimeEnvironment.getApplication();
        assertTrue(Res.has(c, "px_c11_idle"));
        assertNotNull(Res.bitmap(c, "px_c11_idle"));
    }

    /** 지역 몬스터·보스는 전부 종이 그림이 있고, 발이 판 아래쪽에 닿는다 */
    @Test
    public void everyMonsterIsPaper() {
        java.util.ArrayList<String> all = new java.util.ArrayList<>();
        for (String[] z : GameState.ZONE_MON) java.util.Collections.addAll(all, z);
        java.util.Collections.addAll(all, GameState.ZONE_BOSS);
        for (String k : all) {
            assertTrue(k, Kiri.can("px_m_" + k));
            assertTrue(k, Kiri.can("px_mb_" + k));
            Bitmap b = Kiri.bitmap("px_m_" + k);
            int bottom = -1;
            for (int y = b.getHeight() - 1; y >= 0 && bottom < 0; y--)
                for (int x = 0; x < b.getWidth(); x += 2) if ((b.getPixel(x, y) >>> 24) > 40) { bottom = y; break; }
            assertTrue(k + " 바닥 " + bottom, bottom > b.getHeight() * 0.8f);
        }
    }

    @Test
    public void renderMonsters() throws Exception {
        java.util.ArrayList<String> all = new java.util.ArrayList<>();
        for (String[] z : GameState.ZONE_MON) java.util.Collections.addAll(all, z);
        java.util.Collections.addAll(all, GameState.ZONE_BOSS);
        int cell = 120, cols = 12, rows = (all.size() + cols - 1) / cols;
        Bitmap out = Bitmap.createBitmap(cell * cols, (cell + 18) * rows, Bitmap.Config.ARGB_8888);
        Canvas oc = new Canvas(out);
        oc.drawColor(0xFFF1E4CB);
        Paint lb = new Paint(Paint.ANTI_ALIAS_FLAG);
        lb.setTextSize(11);
        lb.setColor(0xFF5B4B3A);
        lb.setTextAlign(Paint.Align.CENTER);
        Paint f = new Paint(Paint.FILTER_BITMAP_FLAG);
        for (int i = 0; i < all.size(); i++) {
            float x = (i % cols) * cell, y = (i / cols) * (cell + 18);
            oc.drawBitmap(Kiri.bitmap("px_m_" + all.get(i)), null, new RectF(x, y, x + cell, y + cell), f);
            String nm = Lin.monName(all.get(i));
            oc.drawText(nm == null ? all.get(i) : nm, x + cell / 2f, y + cell + 13, lb);
        }
        save(out, "kiri_monsters.png");
    }

    @Test
    public void feetSitWhereDotsDid() {
        for (String l : LOOKS) {
            Bitmap b = Kiri.bitmap("px_" + l + "_idle");
            assertEquals(Kiri.HERO, b.getWidth());
            // 맨 아래 불투명 줄이 판 높이 88~95% 사이(발밑), 가운데 45% 근처에 몸이 있다
            int bottom = -1;
            for (int y = b.getHeight() - 1; y >= 0 && bottom < 0; y--)
                for (int x = 0; x < b.getWidth(); x++) if ((b.getPixel(x, y) >>> 24) > 200) { bottom = y; break; }
            assertTrue(l + " 발밑 " + bottom, bottom > Kiri.HERO * 0.86f && bottom < Kiri.HERO * 0.96f);
            assertTrue(l + " 몸 가운데", (b.getPixel((int) (Kiri.HERO * 0.45f), (int) (Kiri.HERO * 0.7f)) >>> 24) > 200);
        }
    }

    @Test
    public void render() throws Exception {
        int cell = 192, cols = LOOKS.length;
        Bitmap out = Bitmap.createBitmap(cell * 9, (cell + 30) * 2 + 140, Bitmap.Config.ARGB_8888);
        Canvas oc = new Canvas(out);
        oc.drawColor(0xFFF1E4CB);
        Paint lb = new Paint(Paint.ANTI_ALIAS_FLAG);
        lb.setTextSize(15);
        lb.setColor(0xFF5B4B3A);
        lb.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < cols; i++) {
            float x = (i % 9) * cell, y = (i / 9) * (cell + 30);
            oc.drawBitmap(Kiri.bitmap("px_" + LOOKS[i] + "_idle"), x, y, null);
            String nm = LOOKS[i].equals("w") ? "떠돌이" : GameState.JOB_TIER[LOOKS[i].charAt(2) - '0'] + " " + GameState.JOB[LOOKS[i].charAt(1) - '0'];
            oc.drawText(nm, x + cell / 2f, y + cell + 20, lb);
        }
        // 메뉴 아이콘 줄
        for (int i = 0; i < cols; i++) {
            Bitmap ic = Kiri.bitmap("c" + LOOKS[i].substring(LOOKS[i].length() > 1 ? 1 : 0) + "_icon");
            if (LOOKS[i].equals("w")) ic = Kiri.bitmap("px_w_icon");
            float x = 6 + i * (out.getWidth() - 12) / (float) cols;
            oc.drawBitmap(ic, null, new RectF(x, (cell + 30) * 2 + 20, x + 96, (cell + 30) * 2 + 116), null);
        }
        save(out, "kiri_heroes.png");

        // 실제 전장(배경화면 장면)에서: 성기사 3단
        Context ctx = RuntimeEnvironment.getApplication();
        GameState s = new GameState();
        s.rnd = new Random(5);
        s.stage = 22; s.level = 120; s.topLevel = 120; s.bestStage = 22; s.job = 2;
        s.update(0);
        WallScene w = new WallScene(ctx, s);
        w.back.hourOverride = 17.5f;
        w.size(540, 1140);
        w.offsets(0.9f, 0.25f);
        w.offsets(0f, 0.25f);
        for (int n = 0; n < 60; n++) w.step(0.05);
        Bitmap b = Bitmap.createBitmap(540, 1140, Bitmap.Config.ARGB_8888);
        w.draw(new Canvas(b));
        save(Bitmap.createBitmap(b, 0, 380, 540, 420), "kiri_battle.png");
    }

    private void save(Bitmap b, String name) throws Exception {
        File dir = new File("build/render");
        dir.mkdirs();
        try (FileOutputStream o = new FileOutputStream(new File(dir, name))) {
            b.compress(Bitmap.CompressFormat.PNG, 100, o);
        }
    }

    @Test
    public void renderItems() throws Exception {
        java.util.ArrayList<String> all = new java.util.ArrayList<>();
        for (char t : new char[]{'w', 'a'}) for (int r = 0; r < 4; r++) for (int i = 0; i < 8; i++) all.add("px_it_" + t + r + "_" + i);
        for (String ic : new String[]{"w0", "w1", "w2", "w3", "a0", "a1", "a2", "a3", "c0", "c1", "c2", "c3", "atk", "cheer", "crit", "gold", "hp", "meat", "rebirth", "soul", "spd"}) all.add("px_i_" + ic);
        for (int i = 0; i < 7; i++) all.add("px_s_" + i);
        int cell = 96, cols = 16, rows = (all.size() + cols - 1) / cols;
        Bitmap out = Bitmap.createBitmap(cell * cols, cell * rows, Bitmap.Config.ARGB_8888);
        Canvas oc = new Canvas(out);
        oc.drawColor(0xFFF1E4CB);
        Paint f = new Paint(Paint.FILTER_BITMAP_FLAG);
        for (int i = 0; i < all.size(); i++) {
            assertTrue(all.get(i), Kiri.can(all.get(i)));
            Bitmap b = Kiri.bitmap(all.get(i));
            int seen = 0;
            for (int y = 0; y < b.getHeight(); y += 4) for (int x = 0; x < b.getWidth(); x += 4) if ((b.getPixel(x, y) >>> 24) > 200) seen++;
            assertTrue(all.get(i) + " 비었음", seen > 20);
            float x = (i % cols) * cell, y = (i / cols) * cell;
            oc.drawBitmap(b, null, new RectF(x + 4, y + 4, x + cell - 4, y + cell - 4), f);
        }
        save(out, "kiri_items.png");
    }
}
