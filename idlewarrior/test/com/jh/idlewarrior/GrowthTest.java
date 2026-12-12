package com.jh.idlewarrior;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;
import java.util.HashMap;
import java.util.Random;

/** 묵직한 성장 디테일: 강화 안전선·수호 주문서, 5등급 드랍·빛기둥, 필드 보스, 물약·귀환, 사냥터, 무기 빛. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34)
public class GrowthTest {
    private static final int CW = 500, CH = 300;
    private final long calm = GameState.clockMs;

    @After
    public void clock() { GameState.clockMs = calm; }

    private GameState make(int stage) {
        GameState s = new GameState();
        s.rnd = new Random(5);
        s.stage = stage; s.level = stage * 2; s.atkUp = stage * 2; s.hpUp = stage * 3;
        s.topLevel = s.level; s.bestStage = stage;
        s.wRar = 2; s.wLv = stage; s.aRar = 1; s.aLv = stage; s.cRar = 0; s.cLv = stage;
        s.update(0.05);
        return s;
    }

    /** 지금 시계에서 가장 가까운 필드 보스 시간 (분 단위로 앞으로 찾는다) */
    private static long bossTime(long from) {
        long t = from;
        while (!GameState.fbOpen(t)) t += 60000;
        return t + 60000;
    }

    @Test
    public void safeUpToSeven() {
        GameState s = make(20);
        s.gold = 1e12;
        for (int i = 0; i < 7; i++) s.enhance(0);
        assertEquals(7, s.enhW);
        assertTrue(s.enhRisky(0));
        assertEquals(0.75, s.enhRate(0), 1e-9);
    }

    @Test
    public void riskyFailsNeverGoBelowSeven() {
        GameState s = make(20);
        s.gold = 1e15;
        s.enhW = 12;
        for (int i = 0; i < 200; i++) {
            s.enhance(0);
            assertTrue(s.enhW >= GameState.SAFE_ENH);
            try { Thread.sleep(0, 1); } catch (InterruptedException ignored) { }
            resetRisky(s);
        }
    }

    @Test
    public void wardBlocksDrop() {
        GameState s = make(20);
        s.gold = 1e15;
        s.enhW = 14; s.wards = 50;
        s.rnd = new Random(1);
        int before = s.wards;
        for (int i = 0; i < 30; i++) { s.enhance(0); resetRisky(s); }
        assertTrue("주문서가 있으면 떨어지지 않는다", s.enhW >= 14);
        assertTrue(s.wards < before);
    }

    private static void resetRisky(GameState s) {
        try {
            java.lang.reflect.Field f = GameState.class.getDeclaredField("riskyNs");
            f.setAccessible(true);
            f.setLong(s, 0);
        } catch (Exception e) { throw new RuntimeException(e); }
    }

    @Test
    public void wardsPileUpWhileAway() {
        GameState s = make(10);
        s.lastSeen = 1_000_000_000_000L;
        s.catchUp(s.lastSeen + 6 * 3600_000L);
        assertTrue(s.wards >= 4);   // 90분마다 한 장 (+ 원정대 몫)
    }

    @Test
    public void oldSaveRaritiesShift() {
        GameState s = new GameState();
        HashMap<String, Object> old = new HashMap<>();
        old.put("wRar", "3"); old.put("aRar", "1"); old.put("cRar", "0");
        s.load(old);
        assertEquals(GameState.LEGEND, s.wRar);
        assertEquals(GameState.RARE, s.aRar);
        assertEquals(0, s.cRar);
        // 새로 저장한 것은 그대로
        HashMap<String, Object> now = new HashMap<>();
        now.put("wRar", "3"); now.put("wards", "2");
        GameState t = new GameState();
        t.load(now);
        assertEquals(3, t.wRar);
    }

    @Test
    public void luckyGroundsDropRarer() {
        GameState s = make(50);
        int[] safe = new int[5], blood = new int[5];
        s.rnd = new Random(9);
        for (int i = 0; i < 20000; i++) safe[s.rollRarity(false, GameState.HUNT_LUCK[0], 0)]++;
        for (int i = 0; i < 20000; i++) blood[s.rollRarity(false, GameState.HUNT_LUCK[3], 0)]++;
        assertTrue(blood[GameState.LEGEND] + blood[GameState.EPIC] > 2 * (safe[GameState.LEGEND] + safe[GameState.EPIC]));
        for (int i = 0; i < 500; i++) assertTrue(s.rollRarity(true, 1, GameState.RARE) >= GameState.RARE);
    }

    @Test
    public void awayExpeditionClaimsBossWindows() {
        GameState s = make(30);
        long t0 = bossTime(GameState.clockMs) - 30 * 60000L;   // 보스 시간 30분 전에 떠나서
        s.lastSeen = t0;
        double g = s.gold;
        GameState.clockMs = t0 + 5 * 3600_000L;                // 5시간 뒤에 돌아왔다
        s.catchUp(GameState.clockMs);
        assertTrue(s.fbAway >= 2);
        assertTrue(s.gold > g);
        assertTrue(s.takePending().contains("필드 보스 원정"));
    }

    @Test
    public void liveFieldBossSpawnsAndPays() {
        GameState s = make(30);
        GameState.clockMs = bossTime(GameState.clockMs);
        s.potions = 50;
        boolean seen = false;
        for (int i = 0; i < 20 * 400 && s.fbWins == 0; i++) { s.update(0.05); seen |= s.fboss != null; }
        assertTrue(seen);
        assertEquals(1, s.fbWins);
        assertTrue(s.wards >= 2);
        // 같은 시간대에 다시 나오지 않는다
        for (int i = 0; i < 200; i++) s.update(0.05);
        assertTrue(s.fboss == null);
    }

    @Test
    public void potionsAndRecall() {
        GameState s = make(30);
        s.potions = 3; s.potAt = 50;
        GameState.Mon m = new GameState.Mon();
        m.hp = m.max = 1e12; m.x = GameState.WX + 120; m.born = s.time; m.key = "slime";
        s.mons.add(m);
        s.hp = s.maxHp() * 0.3;
        s.update(0.05);
        assertEquals(2, s.potions);
        s.potions = 0; s.backAt = 30; s.potKeep = 0;
        s.hp = s.maxHp() * 0.1;
        s.update(0.05);
        assertEquals(1, s.recalls);
        assertEquals(s.maxHp(), s.hp, 1e-6);
    }

    @Test
    public void render() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        int[] lv = {0, 4, 7, 9, 11, 13};
        Bitmap b = Bitmap.createBitmap(CW * 6, CH * 4, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.drawColor(0xFFDCE8F2);
        // 1·2줄: 강화 수치별 무기 빛 (선 자세, 휘두르는 자세)
        for (int i = 0; i < lv.length; i++) for (int ph = 0; ph < 2; ph++) {
            GameState g = make(30);
            g.enhW = lv[i];
            for (int k = 0; k < 10; k++) g.update(0.05);
            g.mons.clear(); g.pops.clear();
            if (ph == 1) { g.atkAnim = g.time - 0.1; g.swing = 1; }
            g.pops.add(pop("+" + lv[i], g.time));
            cell(c, ctx, g, i, ph);
        }
        // 3줄: 희귀·영웅·전설 빛기둥
        for (int r = GameState.RARE; r <= GameState.LEGEND; r++) {
            GameState g = make(40);
            for (int k = 0; k < 10; k++) g.update(0.05);
            g.mons.clear(); g.pops.clear();
            g.beam(150, r, Items.NAME[0][r][3], r == GameState.RARE);
            g.time += 0.6;
            cell(c, ctx, g, r - GameState.RARE, 2);
        }
        // 3줄 오른쪽 + 4줄: 필드 보스와 싸우는 모습
        GameState.clockMs = bossTime(GameState.clockMs);
        for (int k = 0; k < 3; k++) {
            GameState g = make(30 + k * 20);
            g.enhW = 8 + k * 2;
            g.potions = 20;
            for (int i = 0; i < 20 * (4 + 3 * k); i++) g.update(0.05);
            cell(c, ctx, g, 3 + k, 2);
        }
        save(b, "growth.png");
    }

    private static GameState.Pop pop(String t, double born) {
        GameState.Pop p = new GameState.Pop();
        p.text = t; p.color = GameState.enhColor(4); p.big = true; p.born = born; p.x = 100;
        return p;
    }

    private void cell(Canvas c, Context ctx, GameState s, int col, int row) {
        BattleView v = new BattleView(ctx);
        v.state = s;
        v.measure(View.MeasureSpec.makeMeasureSpec(CW, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(CH, View.MeasureSpec.EXACTLY));
        v.layout(0, 0, CW, CH);
        c.save();
        c.translate(col * CW, row * CH);
        c.clipRect(0, 0, CW, CH);
        v.draw(c);
        c.restore();
    }

    private void save(Bitmap b, String name) throws Exception {
        File dir = new File("build/render");
        dir.mkdirs();
        try (FileOutputStream o = new FileOutputStream(new File(dir, name))) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
    }
}
