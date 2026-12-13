package com.jh.idlewarrior;

import static org.junit.Assert.*;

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
import java.util.List;
import java.util.Map;
import java.util.Random;

/** 거래소(연습 모드)·가방·되팔기 강화·수익 장부. 현금과 이어지는 것은 없다. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34)
public class TradeTest {
    static final long T0 = 1_797_000_000_000L;   // 2026년 12월 어느 날

    private static GameState game() {
        GameState.clockMs = T0;
        GameState s = new GameState();
        s.rnd = new Random(11);
        s.bestStage = 40; s.stage = 40; s.level = 40;
        s.update(0.05);
        return s;
    }

    @After public void clock() { GameState.clockMs = 0; }

    @Test
    public void pricesMoveButStaySane() {
        double lo = 9, hi = 0;
        for (int h = 0; h < 24 * 30; h++) {
            for (int r = 0; r < 5; r++) {
                double v = Trade.index(r, T0 + h * Trade.HOUR);
                lo = Math.min(lo, v); hi = Math.max(hi, v);
            }
        }
        assertTrue("시세가 너무 낮음 " + lo, lo > 0.45);
        assertTrue("시세가 너무 높음 " + hi, hi < 2.3);
        assertTrue("시세가 안 움직임", hi - lo > 0.3);
        // 같은 때는 늘 같은 값 (저장 없이 그래프를 다시 그릴 수 있게)
        assertEquals(Trade.index(3, T0), Trade.index(3, T0), 0);
        Trade.Item a = new Trade.Item(0, 3, 40, 0, 0), b = new Trade.Item(0, 3, 40, 9, 0);
        assertTrue(Trade.fair(b, T0) > Trade.fair(a, T0) * 2);
        assertTrue(Trade.npcPrice(a, T0) < Trade.fair(a, T0));
    }

    @Test
    public void rareDropsGoToBag() {
        GameState s = game();
        s.wRar = 4; s.aRar = 4; s.cRar = 4; s.wLv = s.aLv = s.cLv = 999;   // 무엇이 나와도 지금 것보다 못함
        int before = s.bagItems().size();
        for (int i = 0; i < 300; i++) s.drop(true, false, GameState.WX, GameState.RARE);   // 희귀 이상 확정 드랍을 여러 번
        assertTrue(s.bagItems().size() > before);
        assertTrue(s.bagItems().size() <= Trade.BAG_MAX);
        for (Trade.Item it : s.bagItems()) assertTrue(it.rar >= GameState.RARE);
    }

    @Test
    public void buySellAndLedger() {
        GameState s = game();
        s.gold = 1e12;
        List<Trade.Listing> sh = Trade.market.shop(s, T0);
        assertEquals(Trade.SHOP_N, sh.size());
        Trade.Listing l = sh.get(0);
        String m1 = s.mkBuy(0);
        assertTrue(m1, m1.contains("한 번 더"));
        String m2 = s.mkBuy(0);
        assertTrue(m2, m2.startsWith("샀어요"));
        assertEquals(1, s.bagItems().size());
        assertEquals(Trade.SHOP_N - 1, Trade.market.shop(s, T0).size());   // 산 것은 빠진다
        assertEquals(1e12 - l.price, s.gold, 1);

        // 강화해서 시세대로 올리면 살 사람이 나타난다
        s.mkSel = 0;
        double f0 = Trade.fair(s.bagItems().get(0), T0);
        for (int i = 0; i < 3; i++) s.mkEnhance();
        assertTrue(Trade.fair(s.bagItems().get(0), T0) >= f0);
        s.mkAsk = 1;
        String m3 = s.mkSell();
        assertTrue(m3, m3.contains("올렸어요"));
        assertEquals(0, s.bagItems().size());
        assertEquals(1, s.myListings().size());
        double g = s.gold;
        GameState.clockMs = T0 + 4 * Trade.DAY;
        s.update(1.1);
        assertEquals(0, s.myListings().size());
        assertTrue(s.gold > g);
        assertEquals(1, s.mkSales);
        assertTrue(s.journal, s.journal.contains("판매"));
        assertTrue(s.ledgerText(7).contains("판매"));
        assertTrue(s.worthText().contains("총자산"));
    }

    @Test
    public void sellsWhileAway() {
        GameState s = game();
        s.bagAdd(new Trade.Item(1, 3, 40, 5, 0));
        s.mkSel = 0; s.mkAsk = 0;
        s.mkSell();
        s.lastSeen = T0;
        s.catchUp(T0 + 3 * Trade.DAY);
        assertTrue(s.hasPending());
        String m = s.takePending();
        assertTrue(m, m.contains("거래소에서 1개"));
    }

    @Test
    public void savesAndLoads() {
        GameState a = game();
        a.bagAdd(new Trade.Item(2, 4, 33, 8, 105));
        a.mkSel = 0; a.mkSell();
        a.bagAdd(new Trade.Item(0, 2, 12, 0, 0));
        a.ledgerAdd(Trade.L_SELL, 1234);
        final Map<String, Object> m = new HashMap<>();
        a.save(new GameState.Sink() { @Override public void put(String k, String v) { m.put(k, v); } });
        GameState b = new GameState();
        b.load(m);
        assertEquals(a.bag, b.bag);
        assertEquals(a.mkList, b.mkList);
        assertEquals(1, b.myListings().size());
        assertEquals(8, b.myListings().get(0).it.enh);
        assertEquals(a.ledger, b.ledger);
    }

    @Test
    public void renderMarket() throws Exception {
        GameState s = game();
        s.gold = 4.2e6;
        s.tabsOpen = GameState.TABS_ALL; s.tabsNew = 0;
        s.bagAdd(new Trade.Item(0, 3, 38, 6, 108));
        s.bagAdd(new Trade.Item(1, 2, 35, 0, 205));
        s.bagAdd(new Trade.Item(2, 4, 40, 9, 312));
        s.bagAdd(new Trade.Item(0, 2, 30, 2, 0));
        s.bagAdd(new Trade.Item(1, 3, 39, 0, 0));
        s.mkSel = 1; s.mkSell();
        s.mkSel = 0;
        // 지난 사흘 장부
        String led = "";
        long d = Trade.day(T0);
        for (int k = 3; k >= 1; k--) led += (led.isEmpty() ? "" : ";") + (d - k) + "," + (120000 * k) + "," + (340000 + 9000 * k) + "," + (k == 1 ? 88000 : 0) + ",0," + (2600000 - 300000 * k);
        s.ledger = led;
        s.ledgerAdd(Trade.L_SELL, 52000);
        MenuPanel m = new MenuPanel(RuntimeEnvironment.getApplication(), new MenuPanel.Host() {
            @Override public void act(int id) { }
            @Override public void close() { }
        });
        m.show(MenuPanel.MK_TAB);
        m.refresh(s, "「+6 용린 대검」 시세 1.2M G");
        draw(m, "market.png", 0, 1500);
        draw(m, "market2.png", 1300, 1500);
    }

    private void draw(MenuPanel m, String name, int y0, int h) throws Exception {
        m.measure(View.MeasureSpec.makeMeasureSpec(680, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        m.layout(0, 0, m.getMeasuredWidth(), m.getMeasuredHeight());
        int hh = Math.max(10, Math.min(h, m.getMeasuredHeight() - y0));
        Bitmap bm = Bitmap.createBitmap(m.getMeasuredWidth(), hh, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bm);
        c.drawColor(0xFFDCE8F2);
        c.translate(0, -y0);
        m.draw(c);
        File dir = new File("build/render");
        dir.mkdirs();
        try (FileOutputStream o = new FileOutputStream(new File(dir, name))) {
            bm.compress(Bitmap.CompressFormat.PNG, 100, o);
        }
    }
}
