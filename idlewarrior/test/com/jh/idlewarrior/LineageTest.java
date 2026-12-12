package com.jh.idlewarrior;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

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
import java.util.HashMap;
import java.util.Random;

/** 리니지식 요소: 변신·인형, 사망 패널티·부활 주문서, 성향, 세트·각인, 혈맹·공성전, 사냥 일지. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34)
public class LineageTest {
    private static final int CW = 500, CH = 300;

    private GameState make(int stage) {
        GameState s = new GameState();
        s.rnd = new Random(11);
        s.stage = stage; s.level = stage * 2; s.atkUp = stage * 2; s.hpUp = stage * 3;
        s.topLevel = s.level; s.bestStage = stage;
        s.update(0.05);
        return s;
    }

    @Test
    public void polyCardsCollectAndTransform() {
        GameState s = make(20);
        double base = s.atk();
        s.gold = 1e15;
        for (int i = 0; i < 30; i++) s.drawPoly();
        assertTrue(s.polyOwned() >= 3);
        assertNotNull(s.polyKey());
        assertTrue("도감·변신 효과로 공격이 오른다", s.atk() > base);
        int p = s.poly;
        assertTrue(s.setPoly(p).contains("풀었"));
        assertNull(s.polyKey());
        assertEquals(30, s.polyDraws);
    }

    @Test
    public void dollFloatsAndHelps() {
        GameState s = make(20);
        s.gold = 1e15;
        for (int i = 0; i < 20; i++) s.drawDoll();
        assertTrue(s.dollOwned() >= 3);
        assertNotNull(s.dollKey());
        // 체력 인형(눈사람)을 꺼내면 체력이 오른다
        HashMap<String, Object> sv = new HashMap<>();
        sv.put("dollN", "0,0,3,0,0,0,0,0"); sv.put("doll", "-1");
        s.load(sv);
        double hp0 = s.maxHp();
        s.setDoll(2);
        assertTrue(s.maxHp() > hp0);
    }

    @Test
    public void deathPenaltyIsGentle() {
        GameState s = make(30);
        s.resScrolls = 0;
        s.exp = s.expNeed() * 0.5;
        int lv = s.level;
        double before = s.exp;
        killHero(s);
        assertEquals(lv, s.level);
        assertEquals(before - s.expNeed() * 0.04, s.exp, s.expNeed() * 0.001);
        // 경험치가 없으면 레벨은 내려가지 않는다
        s.exp = 0;
        reviveAndKill(s);
        assertEquals(lv, s.level);
        assertEquals(0, s.exp, 1e-9);
        // 부활 주문서가 있으면 아무것도 잃지 않는다
        s.resScrolls = 2;
        s.exp = s.expNeed() * 0.3;
        before = s.exp;
        reviveAndKill(s);
        assertEquals(before, s.exp, 1e-9);
        assertEquals(1, s.resScrolls);
        assertTrue(s.journal.contains("부활 주문서"));
    }

    private void reviveAndKill(GameState s) {
        for (int i = 0; i < 200 && s.dead; i++) s.update(0.05);
        killHero(s);
    }

    /** 몬스터 하나를 세게 만들어 전사를 쓰러뜨린다 */
    private void killHero(GameState s) {
        long d0 = s.deaths;
        s.backAt = 0;
        s.hp = 1;
        for (int i = 0; i < 400 && s.deaths == d0; i++) {
            if (s.mons.isEmpty()) s.update(0.05);
            for (GameState.Mon m : s.mons) { m.born = s.time - 5; m.x = GameState.WX + m.side * 30; m.tAtk = 0; }
            s.hp = Math.min(s.hp, 1);
            s.update(0.05);
        }
        assertTrue("쓰러져야 한다", s.deaths > d0);
    }

    @Test
    public void alignmentLeansWithHunting() {
        GameState s = make(10);
        s.lastSeen = 1796970000000L;
        s.catchUp(1796970000000L + 3 * 3600 * 1000L);
        assertTrue(s.align > 0);
        assertTrue(s.lawK() > 0);
        double cost = s.potCost();
        s.align = Lin.ALIGN_MAX;
        assertTrue(s.potCost() < cost);
        assertEquals("라우풀", s.alignName());
        s.toggleWay();
        int a = s.align;
        s.lastSeen = 1796980000000L;
        s.catchUp(1796980000000L + 3 * 3600 * 1000L);
        assertTrue(s.align < a);
        assertTrue(s.journal.contains("자리 비운"));
    }

    @Test
    public void setsAndInscriptions() {
        GameState s = make(40);
        s.wRar = 4; s.aRar = 4; s.cRar = 3; s.wLv = s.aLv = s.cLv = 40;
        int[] st = s.setNow();
        assertEquals(3, st[0]);
        assertEquals(3, st[1]);
        s.cRar = 1;
        st = s.setNow();
        assertEquals(4, st[0]);
        assertEquals(2, st[1]);
        s.gold = 1e15;
        assertTrue(s.reroll(0).contains("각인"));
        assertNotNull(s.insText(0));
        assertTrue(s.reroll(2).contains("희귀 이상"));
        double a0 = s.atk();
        s.insW = 115;   // 공격력 +15%
        assertTrue(s.atk() > a0 || s.ins(0) == 115);
    }

    @Test
    public void weeklySiegeWithClan() {
        GameState s = make(30);
        assertTrue(s.siegeOpen());
        s.mons.clear();
        String m = s.startSiege();
        assertTrue(m, m.startsWith("공성전 시작"));
        assertNotNull(s.siegeMon);
        int here = 0;
        for (int i = 0; i < Lin.CLAN.length; i++) if (s.clanHere(i)) here++;
        assertEquals(Lin.CLAN.length, here);
        // 시간이 끝나면 성벽이 남은 채 물러난다
        s.backAt = 0;
        for (int i = 0; i < 20 * 300 && s.siegeMon != null; i++) { s.hp = s.maxHp(); s.update(0.05); }
        assertNull(s.siegeMon);
        assertTrue(s.siegeLeft < 1 && s.siegeLeft > 0.3);
        assertTrue(s.siegeOpen());
        // 다시 도전해서 이기면 이번 주는 닫히고 보상
        int res = s.resScrolls;
        s.startSiege();
        s.siegeMon.hp = 1;
        for (int i = 0; i < 400 && s.siegeMon != null; i++) { s.hp = s.maxHp(); s.update(0.05); }
        assertFalse(s.siegeOpen());
        assertTrue(s.resScrolls > res);
        assertEquals(1, s.siegeWins);
        assertTrue(s.journal.contains("공성전 승리"));
    }

    @Test
    public void journalKeepsRecentAndSaves() {
        GameState s = make(5);
        for (int i = 0; i < 80; i++) s.log("기록 " + i);
        assertEquals(Lin.LOG_MAX, s.journal.split("\n").length);
        assertTrue(s.logRecent(3).get(0).endsWith("기록 79"));
        s.align = -12000; s.chaoticWay = true; s.polyN = "1,0,2,0,0,0,0,1"; s.poly = 7; s.insA = 305; s.clanLv = 3; s.siegeWon = 99;
        HashMap<String, Object> m = new HashMap<>();
        s.save((k, v) -> m.put(k, v));
        GameState t = new GameState();
        t.load(m);
        assertEquals(-12000, t.align);
        assertTrue(t.chaoticWay);
        assertEquals(2, t.polyCount(2));
        assertEquals("demon_lord", t.polyKey());
        assertEquals(305, t.insA);
        assertEquals(3, t.clanLv);
        assertEquals(s.journal, t.journal);
        assertEquals("카오틱", t.alignName());
        t.resetProgress();
        assertEquals(0, t.align);
        assertEquals("", t.journal);
    }

    /** 변신 모습·인형·성향 이름표·혈맹원·공성전을 한 장에 */
    @Test
    public void render() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        Bitmap b = Bitmap.createBitmap(CW * 4, CH * 3, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.drawColor(0xFFDCE8F2);
        // 1줄: 변신 8종 중 넷(도트), 2줄: 나머지 넷(셋 도트 + 하나 원래 그림)
        for (int i = 0; i < Lin.POLY.length; i++) {
            GameState g = make(30);
            HashMap<String, Object> sv = new HashMap<>();
            sv.put("polyN", "1,1,1,1,1,1,1,1"); sv.put("poly", String.valueOf(i));
            sv.put("dollN", "1,1,1,1,1,1,1,1"); sv.put("doll", String.valueOf(i));
            sv.put("align", String.valueOf(i < 3 ? 20000 : i < 6 ? 0 : -20000));
            g.load(sv);
            if (i == 7) g.pixel = false;
            for (int k = 0; k < 30; k++) g.update(0.05);
            if (i % 2 == 1) { g.atkAnim = g.time - 0.12; g.swing = 1; }
            cell(c, ctx, g, i % 4, i / 4);
        }
        // 3줄: 혈맹원이 거드는 모습, 공성전, 원래 그림의 공성전, 성향 카오틱 전사
        GameState h = make(40);
        h.clanLv = 6;
        for (int k = 0; k < 40; k++) h.update(0.05);
        for (int i = 0; i < 2; i++) h.clanUntil[i * 3] = h.time + 10;
        for (int k = 0; k < 16; k++) h.update(0.05);
        cell(c, ctx, h, 0, 2);
        for (int p = 0; p < 2; p++) {
            GameState g = make(50);
            g.mons.clear();
            g.startSiege();
            g.siegeMon.hp = g.siegeMon.max * 0.7;
            if (p == 1) g.pixel = false;
            for (int k = 0; k < 50; k++) { g.hp = g.maxHp(); g.update(0.05); }
            cell(c, ctx, g, 1 + p, 2);
        }
        GameState k = make(60);
        k.align = -32000; k.job = 1; k.topLevel = 120;
        for (int i = 0; i < 30; i++) k.update(0.05);
        cell(c, ctx, k, 3, 2);
        save(b, "lineage.png");

        // 메뉴: 변신·혈맹 탭, 사냥 탭(성향·부활 주문서), 장비 탭(세트·각인)
        MenuPanel m = new MenuPanel(ctx, new MenuPanel.Host() {
            @Override public void act(int id) { }
            @Override public void close() { }
        });
        GameState s = make(45);
        HashMap<String, Object> sv = new HashMap<>();
        sv.put("polyN", "2,1,0,3,1,0,1,0"); sv.put("poly", "4"); sv.put("dollN", "1,0,2,1,0,0,0,0"); sv.put("doll", "2");
        sv.put("align", "14500"); sv.put("clanLv", "4"); sv.put("clanExp", "3"); sv.put("resScrolls", "5"); sv.put("deaths", "7"); sv.put("resUsed", "4");
        s.load(sv);
        s.tabsOpen = GameState.TABS_ALL;
        s.gold = 5e7; s.wRar = 3; s.aRar = 3; s.cRar = 2; s.wLv = s.aLv = s.cLv = 44; s.insW = 108; s.insA = 203; s.insC = 702;
        s.log("이전 기록");
        s.log("💤 자리 비운 7시간 12분 동안 18,422마리 처치, 스테이지 41→45");
        s.log("💤 영웅 피의 서약 득템! (각인: 공격력 +8%)");
        s.log("은빛 장검 +8 강화 성공!");
        s.log("공성전 「검은 성채의 성주」 후퇴 · 남은 성벽 46%");
        s.log("변신 카드 [영웅] 흡혈 백작 새로 얻음!");
        int[] pages = {MenuPanel.LIN_TAB, 3, 2};
        for (int pg = 0; pg < pages.length; pg++) {
            m.show(pages[pg]);
            m.refresh(s, null);
            m.measure(View.MeasureSpec.makeMeasureSpec(680, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            m.layout(0, 0, m.getMeasuredWidth(), m.getMeasuredHeight());
            Bitmap mb = Bitmap.createBitmap(m.getMeasuredWidth(), m.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
            Canvas mc = new Canvas(mb);
            mc.drawColor(0xFFDCE8F2);
            m.draw(mc);
            save(mb, "menu_lin" + pg + ".png");
        }
    }

    @Test
    public void scrollsAndHardcore() {
        GameState s = make(30);
        s.gold = 1e15; s.wRar = 3; s.wLv = 30;
        s.blessScrolls = 3; s.scrollMode = 1;
        s.enhance(0);
        assertTrue(s.enhW >= 1 && s.enhW <= 3);
        assertEquals(2, s.blessScrolls);
        assertTrue(s.chats.get(s.chats.size() - 1).text.contains("축복"));
        // 저주: +2 또는 -1
        s.scrollMode = 2; s.curseScrolls = 1;
        int e0 = s.enhW;
        try { Thread.sleep(400); } catch (InterruptedException ignored) { }
        s.enhance(0);
        assertTrue(s.enhW == e0 + 2 || s.enhW == e0 - 1);
        assertEquals(0, s.curseScrolls);
        // 하드코어: 안전선 위 실패를 막을 주문서가 없으면 증발
        s.scrollMode = 0; s.hardEnh = true; s.wards = 0; s.enhW = 15;
        int tries = 0;
        while (s.wRar >= 0 && tries++ < 200) { try { Thread.sleep(360); } catch (InterruptedException ignored) { } s.enhW = Math.max(s.enhW, 15); s.enhance(0); }
        assertEquals(-1, s.wRar);
        assertEquals(0, s.enhW);
        assertEquals(1, s.evaporated);
        assertTrue(s.journal.contains("증발"));
    }

    @Test
    public void potionTiersBuffsAndChat() {
        GameState s = make(30);
        assertEquals(0, s.potTier());
        s.bestStage = 120;
        assertEquals(2, s.potTier());
        double i0 = s.atkInterval(), a0 = s.atk();
        s.gold = 1e15;
        s.useHaste(); s.useBrave();
        assertTrue(s.atkInterval() < i0);
        assertTrue(s.atk() > a0);
        // 월드·혈맹 채팅이 흐른다
        for (int k = 0; k < 20 * 130; k++) s.update(0.05);
        boolean world = false, clan = false;
        for (GameState.Chat c : s.chats) { world |= c.text.startsWith("[월드]"); clan |= c.text.startsWith("[혈맹]"); }
        assertTrue(world || clan);
        assertTrue(s.chats.size() <= GameState.CHAT_MAX);
    }

    /** 어두운 색감·채팅창·바닥 드랍·피 튐·몬스터 이름·귀환 마을 */
    @Test
    public void renderMood() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        Bitmap b = Bitmap.createBitmap(CW * 3, CH * 2, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.drawColor(0xFF6E7F62);
        for (int k = 0; k < 6; k++) {
            GameState g = make(12 + k * 9);
            g.dark = k != 5;
            g.backAt = 0;
            for (int i = 0; i < 60; i++) g.update(0.05);
            g.chat("[월드] 검은달님이 +10 용린 대검 강화에 성공했습니다!", GameState.CH_WORLD);
            g.chat("은빛 장검이(가) 한순간 보랏빛으로 빛납니다. (+9)", GameState.enhColor(9));
            g.chat("[혈맹] 붉은매: 물약 넉넉히 챙기세요!", GameState.CH_CLAN);
            GameState.Loot l = new GameState.Loot();
            l.art = "i_w2"; l.x = 140; l.rar = 3; l.born = g.time - 0.5;
            g.loots.add(l);
            for (GameState.Mon m : g.mons) m.hitAt = g.time - 0.12;
            if (k == 2 || k == 3) g.recallAt = g.time - (k == 2 ? 0.8 : 1.6);
            if (k == 4) { g.hasteUntil = g.time + 100; g.braveUntil = g.time + 100; }
            cell(c, ctx, g, k % 3, k / 3);
        }
        save(b, "mood.png");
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
