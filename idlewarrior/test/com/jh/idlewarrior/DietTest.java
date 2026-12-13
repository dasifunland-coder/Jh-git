package com.jh.idlewarrior;

import static org.junit.Assert.*;

import org.junit.Test;

import java.util.HashMap;
import java.util.Random;

/** 기능 다이어트(v34·v35): 옛 저장 환산, 엘릭서, 출석, 숨긴 탭, 훈련 → 레벨 능력치 */
public class DietTest {
    @Test
    public void oldSaveConverts() {
        HashMap<String, Object> in = new HashMap<>();
        in.put("level", "80"); in.put("rebirths", "3"); in.put("souls", "5"); in.put("soulsTotal", "60"); in.put("gold", "1000");
        in.put("relics", "2,1,0,0,0,0,0,0,0,0,0,0,0,0,0,0");   // 유물 둘 찾음(3+5) + 하나를 2단계로(2) = 영혼석 10개
        in.put("tree", "3,2");
        in.put("ally0", "5"); in.put("ally1", "1");
        in.put("hunger", "10"); in.put("eventsOn", "true"); in.put("dungeons", "g1,0,3,0,0,0,0");
        GameState s = new GameState();
        s.rnd = new Random(1);
        s.load(in);
        assertEquals(15, s.souls);
        assertEquals(60, s.soulsTotal);
        int dolls = 0;
        for (int i = 0; i < Lin.DOLL.length; i++) dolls += s.dollCount(i);
        assertEquals("펫 셋은 인형 카드 셋으로", 3, dolls);
        double ally = 150 * 5 + 150 * (1.16 + Math.pow(1.16, 2) + Math.pow(1.16, 3) + Math.pow(1.16, 4)) + 600 * 5;
        assertEquals(1000 + ally, s.gold, 1e-6);
        assertEquals(GameState.DIET, s.diet);
        // 다시 저장하고 읽어도 또 바꾸지 않는다
        final HashMap<String, Object> out = new HashMap<>();
        s.save(new GameState.Sink() { @Override public void put(String k, String v) { out.put(k, v); } });
        out.put("relics", "2,1");
        GameState t = new GameState();
        t.load(out);
        assertEquals(15, t.souls);
        assertEquals(1000 + ally, t.gold, 1e-6);
    }

    /** v34 저장(diet=1): 훈련에 쓴 골드만 돌려주고 v34 환산은 다시 하지 않는다. 도트는 늘 켬 */
    @Test
    public void trainingRefund() {
        HashMap<String, Object> in = new HashMap<>();
        in.put("level", "40"); in.put("diet", "1"); in.put("gold", "0"); in.put("souls", "7"); in.put("rebirths", "2");
        in.put("atkUp", "3"); in.put("critUp", "1"); in.put("pixel", "false");
        GameState s = new GameState();
        s.load(in);
        assertEquals(10 * (1 + 1.13 + 1.13 * 1.13) + 60, s.gold, 1e-6);
        assertEquals(7, s.souls);
        assertEquals(0, s.dollOwned());
        assertEquals(GameState.DIET, s.diet);
        assertTrue(s.pixel);
        // 레벨이 곧 힘: 레벨이 오르면 공격·체력·치명타가 오른다
        GameState a = new GameState(), b = new GameState();
        b.level = 60;
        assertTrue(b.atk() > a.atk() * 10 && b.maxHp() > a.maxHp() * 10 && b.critChance() > a.critChance());
        assertTrue(b.levelInfo().contains("레벨"));
    }

    @Test
    public void marketRefund() {
        HashMap<String, Object> in = new HashMap<>();
        in.put("level", "40"); in.put("diet", "2"); in.put("gold", "0");
        in.put("bag", "0.2.10.0.0;1.3.20.4.101"); in.put("mkList", "2.4.30.0.0|99999|0|7");
        GameState s = new GameState();
        s.load(in);
        double want = GameState.goldAt(10) * 3 * GameState.RARITY_MULT[2] + GameState.goldAt(20) * 3 * GameState.RARITY_MULT[3]
                + GameState.goldAt(30) * 3 * GameState.RARITY_MULT[4];
        assertEquals(want, s.gold, 1e-6);
        assertEquals(GameState.DIET, s.diet);
        assertTrue(GameState.tabGone(8));
    }

    @Test
    public void newGameIsNotConverted() {
        GameState s = new GameState();
        HashMap<String, Object> in = new HashMap<>();
        s.save(new GameState.Sink() { @Override public void put(String k, String v) { in.put(k, v); } });
        GameState t = new GameState();
        t.load(in);
        assertEquals(0, t.souls);
        assertEquals(0, t.dollOwned());
    }

    @Test
    public void elixirs() {
        GameState s = new GameState();
        double a0 = s.atk(), h0 = s.maxHp();
        s.souls = 100;
        assertTrue(s.drink(0).contains("힘"));
        assertEquals(98, s.souls);
        assertEquals(a0 * 1.1, s.atk(), a0 * 1e-9);
        s.drink(1);
        assertEquals(h0 * 1.12, s.maxHp(), h0 * 1e-9);
        assertEquals(3, s.elixCost(0));
        s.souls = 0;
        assertTrue(s.drink(2).contains("부족"));
        assertEquals(2, s.elixTotal());
    }

    @Test
    public void rebirthGivesDoll() {
        GameState s = new GameState();
        s.rnd = new Random(2);
        s.stage = 40; s.bestStage = 40;
        s.update(0.05);
        String m = s.rebirth();
        assertTrue(m, m.contains("인형"));
        assertEquals(1, s.dollOwned());
    }

    @Test
    public void attendanceOncePerDay() {
        GameState s = new GameState();
        long day = 1796981800000L;
        int w = s.wards, p = s.potions;
        assertNotNull(s.attend(day));
        assertNull(s.attend(day + 3600_000L));
        assertEquals(w + 1, s.wards);
        assertEquals(p + 20, s.potions);
        for (int i = 1; i < 7; i++) s.attend(day + i * 86400_000L);
        assertEquals(7, s.attendN);
        assertEquals(3, s.resScrolls);
        s.attend(day + 9 * 86400_000L);   // 하루 건너뛰면 처음부터
        assertEquals(1, s.attendN);
    }

    @Test
    public void hiddenTabsAndGoals() {
        GameState s = new GameState();
        s.bestStage = 200; s.topLevel = 200; s.rebirths = 1;
        s.checkTabs();
        for (int i = 0; i < GameState.TAB.length; i++) assertEquals(GameState.TAB[i], !GameState.tabGone(i), s.tabOpen(i));
        assertEquals(-1, s.tabNext());
    }
}
