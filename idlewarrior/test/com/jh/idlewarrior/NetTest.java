package com.jh.idlewarrior;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;

import org.json.JSONObject;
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

/** 함께하기 1단계: 랭킹·혈맹 주간 공성 (연습 모드 서버, 공성 피해 세기, 단계 보상, 서버 응답 읽기, 메뉴 렌더) */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34)
public class NetTest {
    private final long calm = GameState.clockMs;
    /** 어느 주의 수요일 정오쯤 (고정 시계) */
    private static final long T0 = 1796981800000L;

    @After
    public void clock() { GameState.clockMs = calm; Online.board = null; Online.clan = null; Online.note = null; }

    private GameState make() {
        GameState s = new GameState();
        s.rnd = new Random(3);
        s.bestStage = 57; s.stage = 57; s.level = 80; s.rebirths = 2;
        s.wRar = 2; s.wLv = 30; s.aRar = 1; s.aLv = 30; s.cRar = 0; s.cLv = 30;
        s.enhW = 9; s.enhA = 7; s.enhC = 3;
        s.update(0.05);
        return s;
    }

    @Test
    public void tallyCountsKillsAndBosses() {
        GameState s = make();
        s.totalKills = 1000; s.bossKills = 20;
        assertNull(Net.tally(s, T0));
        assertEquals(0, s.netPts);                       // 처음엔 여기서부터 센다
        s.totalKills += 300; s.bossKills += 4;
        Net.tally(s, T0 + 60000);
        assertEquals(300 + 4 * Net.BOSS_PTS, s.netPts);
        // 처음부터 다시 하면 처치 수가 0이 되지만 이번 주 피해는 그대로, 거기서부터 다시 센다
        s.totalKills = 0; s.bossKills = 0;
        Net.tally(s, T0 + 120000);
        assertEquals(340, s.netPts);
        s.totalKills = 50;
        Net.tally(s, T0 + 180000);
        assertEquals(390, s.netPts);
    }

    @Test
    public void tiersAndClaimOnce() {
        GameState s = make();
        s.clan = "ABC234"; s.clanName = "새벽단";
        Net.tally(s, T0);
        assertTrue(Net.claim(s).contains("한 마리라도"));
        s.totalKills += 10;
        Net.tally(s, T0);
        s.netPct = 0.3;
        double g0 = s.gold;
        String m = Net.claim(s);
        assertTrue(m, m.startsWith("공성 보상!"));
        assertEquals(1, s.netTier);
        assertTrue(s.gold > g0);
        assertTrue(Net.claim(s).contains("50%"));        // 같은 단계는 다시 못 받는다
        int w0 = s.wards;
        s.netPct = 1.0;
        Net.claim(s);
        assertEquals(4, s.netTier);
        assertEquals(Math.min(GameState.WARD_MAX, w0 + 1 + 2 + 3), s.wards);
        assertTrue(Net.claim(s).contains("다 받았어요"));
    }

    @Test
    public void weekRollsOverAndSettles() {
        GameState s = make();
        s.clan = "ABC234";
        Net.tally(s, T0);
        s.totalKills += 500;
        Net.tally(s, T0);
        s.netPct = 0.6;                                  // 지난주 50%까지 깎고 못 받았다
        double g0 = s.gold;
        String m = Net.tally(s, T0 + Net.WEEK);
        assertNotNull(m);
        assertTrue(m, m.contains("지난주"));
        assertTrue(s.gold > g0);
        assertEquals(0, s.netPts);
        assertEquals(0, s.netTier);
        assertEquals(Net.weekId(T0) + 1, s.netWeek);
    }

    @Test
    public void weekStartsMonday() {
        // 주 번호는 월요일 0시(지역 시각)에 바뀐다
        java.util.TimeZone tz = java.util.TimeZone.getDefault();
        try {
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Asia/Seoul"));
            java.util.Calendar c = java.util.Calendar.getInstance();
            c.clear();
            c.set(2026, java.util.Calendar.DECEMBER, 14, 0, 0, 1);   // 월요일
            long mon = c.getTimeInMillis();
            assertEquals(Net.weekId(mon - 2000) + 1, Net.weekId(mon));
            assertEquals(Net.weekId(mon), Net.weekId(mon + 6 * Net.DAY + 23 * 3600000L));
        } finally {
            java.util.TimeZone.setDefault(tz);
        }
    }

    @Test
    public void localBoardAndClan() throws Exception {
        GameState s = make();
        s.nick = "짱전사";
        Net.MapStore st = new Net.MapStore();
        Net.Local b = new Net.Local(st, T0);
        Net.Entry me = Net.Entry.of(s, b.uid());
        Net.Board bd = b.top(0, me);
        assertEquals(25, bd.total);
        assertTrue(bd.myRank >= 1 && bd.myRank <= 25);
        for (int i = 1; i < bd.top.size(); i++) assertTrue(bd.top.get(i - 1).best >= bd.top.get(i).best);
        assertEquals(19, me.enh);
        // 그림자 전사는 날마다 자란다
        Net.Local later = new Net.Local(st, T0 + 10 * Net.DAY);
        assertTrue(later.ghost(0).best > b.ghost(0).best);

        long week = Net.weekId(T0);
        Net.Clan c = b.create("새벽단", me, week);
        assertEquals(6, c.code.length());
        assertEquals(5, c.members.size());
        b.siege(c.code, me, week, 1234);
        Net.Local hourLater = new Net.Local(st, T0 + 3600000L);
        Net.Clan c2 = hourLater.clan(c.code, me.uid, week);
        long mine = 0, mercs = 0;
        for (Net.Member m : c2.members) if (m.me) mine = m.pts; else mercs += m.pts;
        assertEquals(1234, mine);
        assertTrue("용병이 한 시간 싸웠다: " + mercs, mercs > 500 && mercs < 1200);
        assertEquals(Net.HP_PER_MEMBER * 5, c2.hp());
        // 한 주 내내 용병만 싸우면 보스를 다 못 잡는다 (사람 몫이 필요)
        Net.Clan full = new Net.Local(st, T0 + 7 * Net.DAY).clan(c.code, me.uid, week);
        long m2 = 0;
        for (Net.Member m : full.members) if (m.bot) m2 += m.pts;
        assertTrue(m2 < full.hp());
        try {
            b.join("ZZZZZZ", me, week);
            fail();
        } catch (Net.Err e) {
            assertTrue(e.getMessage().contains("연습 모드"));
        }
        b.leave(c.code, me.uid);
        assertNull(b.clan(c.code, me.uid, week));
    }

    @Test
    public void textHelpers() {
        assertEquals("떠돌이", Net.defaultNick("abc").substring(0, 3));
        assertEquals("가나다라마바사아자차", Net.cleanNick("  가나다라마바사아자차카\n"));
        assertNull(Net.cleanNick(" \n "));
        assertEquals("AB12CD", Net.cleanCode("ab-12 cd"));
    }

    @Test
    public void readsFirestoreDocs() throws Exception {
        JSONObject doc = new JSONObject("{\"name\":\"projects/p/databases/(default)/documents/players/uid42\",\"fields\":{"
                + "\"nick\":{\"stringValue\":\"검객\"},\"best\":{\"integerValue\":\"321\"},\"enh\":{\"integerValue\":\"18\"},"
                + "\"reb\":{\"doubleValue\":4.0},\"clan\":{\"stringValue\":\"새벽단\"}}}");
        Net.Entry e = Firestore.entry(doc);
        assertEquals("uid42", e.uid);
        assertEquals("검객", e.nick);
        assertEquals(321, e.best);
        assertEquals(18, e.enh);
        assertEquals(4, e.reb);
        assertEquals("새벽단", e.clan);
        assertEquals("{\"integerValue\":\"7\"}", Firestore.num(7).toString());
        assertFalse(Online.configured());   // 키 없이 빌드하면 연습 모드
    }

    /** 메뉴 '랭킹·혈맹' 탭 그림: build/render/menu_net.png (혈맹 없음), menu_net2.png (혈맹·공성 중) */
    @Test
    public void renderNetTab() throws Exception {
        GameState.clockMs = T0;
        GameState s = make();
        s.pixel = true;
        s.nick = "짱전사";
        Net.MapStore st = new Net.MapStore();
        Net.Local b = new Net.Local(st, T0 - 4 * Net.DAY);
        b = new Net.Local(st, T0);
        Net.Entry me = Net.Entry.of(s, b.uid());
        Online.board = b.top(0, me);
        Online.boardN = 0;
        s.totalKills = 100; Net.tally(s, T0);
        MenuPanel m = new MenuPanel(RuntimeEnvironment.getApplication(), new MenuPanel.Host() {
            @Override public void act(int id) { }
            @Override public void close() { }
        });
        s.tabsOpen = GameState.TABS_ALL;
        m.show(MenuPanel.NET_TAB);
        m.refresh(s, null);
        draw(m, "menu_net.png");

        long week = Net.weekId(T0);
        Net.Clan c = new Net.Local(st, T0 - 2 * Net.DAY).create("새벽단", me, week);   // 이틀 전에 세운 혈맹
        s.clan = c.code; s.clanName = c.name;
        s.totalKills += 21400; s.bossKills += 90;
        Net.tally(s, T0);
        b.siege(c.code, me, week, s.netPts);
        Online.clan = b.clan(c.code, me.uid, week);
        s.netPct = Online.clan.pct();
        Online.note = "혈맹 「새벽단」을(를) 세웠어요! 친구에게 가입 코드 " + c.code + " 를 알려 주세요";
        m.refresh(s, null);
        draw(m, "menu_net2.png");
        assertTrue(s.netPct > 0.25);
    }

    private void draw(MenuPanel m, String name) throws Exception {
        m.measure(View.MeasureSpec.makeMeasureSpec(680, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        m.layout(0, 0, m.getMeasuredWidth(), m.getMeasuredHeight());
        Bitmap bm = Bitmap.createBitmap(m.getMeasuredWidth(), m.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bm);
        c.drawColor(0xFFDCE8F2);
        m.draw(c);
        File dir = new File("build/render");
        dir.mkdirs();
        try (FileOutputStream o = new FileOutputStream(new File(dir, name))) {
            bm.compress(Bitmap.CompressFormat.PNG, 100, o);
        }
    }
}
