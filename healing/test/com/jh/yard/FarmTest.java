package com.jh.yard;

import org.junit.Test;

import java.util.Random;

import static org.junit.Assert.*;

/** 마당 규칙: 심기·자라기·거두기, 오리·고양이, 짐마차 주문, 켤 때 요약, 저장. */
public class FarmTest {
    private static final long MIN = 60_000L, H = 60 * MIN;
    /** 2026-12-13 09:00 (아침 6시 넘은 시각) */
    private static final long T0 = java.time.ZonedDateTime.of(2026, 12, 13, 9, 0, 0, 0, java.time.ZoneId.systemDefault()).toInstant().toEpochMilli();

    private Farm fresh() {
        Farm f = new Farm();
        f.rnd = new Random(3);
        f.lastSeen = T0;
        f.refreshOrders(T0);
        return f;
    }

    @Test
    public void plantGrowHarvest() {
        Farm f = fresh();
        assertEquals(Farm.OK, f.plant(0, T0));
        assertEquals(18, f.coins);
        assertEquals(Farm.BUSY, f.plant(0, T0));
        assertEquals(0, f.stage(0, T0));
        assertFalse(f.ripe(0, T0 + 29 * MIN));
        assertEquals(-1, f.harvest(0, T0 + 29 * MIN));
        assertTrue(f.ripe(0, T0 + 30 * MIN));
        assertEquals(0, f.harvest(0, T0 + 30 * MIN));
        assertEquals(1, f.barn[0]);
        assertEquals(-1, f.plot[0]);
        assertEquals(Farm.LOCKED, plantSeed(f, 2, 1));
    }

    private int plantSeed(Farm f, int seed, int plot) { f.seed = seed; return f.plant(plot, T0); }

    @Test
    public void duckSpeedsUpAndCatHarvestsWhileAway() {
        Farm f = fresh();
        f.xp = Farm.LV_XP[Farm.DUCK_LV];
        assertTrue(f.duck());
        assertFalse(f.cat());
        f.plant(0, T0);
        assertTrue("오리가 있으면 30분짜리 무가 24분에 익는다", f.ripe(0, T0 + 24 * MIN));
        f.xp = Farm.LV_XP[Farm.CAT_LV];
        f.coins = 500;
        f.seed = 2;
        for (int i = 1; i < Farm.PLOTS; i++) f.plant(i, T0);
        f.lastSeen = T0;
        String recap = f.catchUp(T0 + 8 * H);
        assertEquals("고양이가 여섯 칸을 다 거둔다", 6, f.catHarvested);
        assertEquals(5, f.barn[2]);
        assertTrue(recap, recap.startsWith("8시간 동안 고양이가"));
        assertTrue(recap, recap.contains("수박 5"));
    }

    @Test
    public void ordersRefreshAtSixAndDeliver() {
        Farm f = fresh();
        int day = f.orderDay;
        assertEquals(3, f.ordersLeft());
        assertFalse(f.refreshOrders(T0 + 20 * H));   // 다음 날 새벽 5시: 아직 같은 날
        assertTrue(f.refreshOrders(T0 + 21 * H + MIN)); // 다음 날 6시 1분
        assertNotEquals(day, f.orderDay);
        int c = f.oCrop[0];
        assertFalse(f.canDeliver(0));
        f.barn[c] = f.oQty[0];
        int coins = f.coins, reward = f.oCoin[0];
        assertTrue(f.deliver(0));
        assertEquals(coins + reward, f.coins);
        assertEquals(2, f.ordersLeft());
        assertFalse(f.deliver(0));
        assertTrue("보상은 판매가보다 많다", reward > Farm.SELL[c] * f.oQty[0]);
    }

    @Test
    public void barnCapStopsHarvest() {
        Farm f = fresh();
        f.barn[0] = Farm.BARN_CAP;
        f.plant(0, T0);
        assertEquals(-1, f.harvest(0, T0 + H));
        assertEquals(0, f.plot[0]);
    }

    @Test
    public void saveLoadRoundTrip() {
        Farm f = fresh();
        f.xp = 70; f.coins = 123; f.stars = 4; f.seed = 1;
        f.plant(2, T0); f.barn[1] = 3; f.oDone[1] = true;
        Farm g = Farm.load(f.save());
        assertEquals(f.save(), g.save());
        assertEquals(1, Farm.load("junk").plot.length == Farm.PLOTS ? 1 : 0);
        assertEquals(20, Farm.load("y1|bad").coins);
    }

    @Test
    public void statusLine() {
        Farm f = fresh();
        assertEquals("빈 밭을 톡 해서 심어요 · 주문 0/3", f.status(T0));
        f.plant(0, T0);
        assertEquals("무 30분 뒤 · 주문 0/3", f.status(T0));
        assertEquals("1칸 익었어요 · 주문 0/3", f.status(T0 + H));
    }

    /** 하루 동안 폰을 5번 켜는 사람의 흐름(봇): 레벨·동전이 자라는지, 첫날 Lv3(고양이)에 닿는지 */
    @Test
    public void oneDayBot() {
        Farm f = fresh();
        long[] opens = {T0, T0 + 2 * H, T0 + 5 * H, T0 + 9 * H, T0 + 13 * H, T0 + 23 * H};
        StringBuilder log = new StringBuilder();
        for (long now : opens) {
            f.catchUp(now);
            for (int i = 0; i < Farm.PLOTS; i++) f.harvest(i, now);
            for (int o = 0; o < 3; o++) f.deliver(o);
            f.sellAll();
            // 자기 전(13시간 뒤 = 밤 10시)엔 가장 긴 작물, 아니면 가장 좋은 짧은 작물
            f.seed = now == opens[4] && f.unlocked(2) ? 2 : f.unlocked(1) ? 1 : 0;
            for (int i = 0; i < Farm.PLOTS; i++) if (f.plant(i, now) == Farm.NO_MONEY) { f.seed = 0; f.plant(i, now); }
            f.lastSeen = now;
            log.append(Farm.awayText(now - T0)).append(": ").append(f).append('\n');
        }
        System.out.println(log);
        assertTrue(log.toString(), f.level() >= Farm.CAT_LV);
        assertTrue(log.toString(), f.coins > 20);
    }
}
