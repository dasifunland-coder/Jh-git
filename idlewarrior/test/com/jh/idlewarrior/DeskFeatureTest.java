package com.jh.idlewarrior;

import org.junit.Test;

import java.util.HashMap;
import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** 바탕화면 특화 기능: 아이콘 던전·영토, 폰 날씨, 알림 상자, 화면 켤 때 요약. */
public class DeskFeatureTest {
    private GameState desk(int seed) {
        GameState s = new GameState();
        s.rnd = new Random(seed);
        s.stage = 12; s.level = 24; s.topLevel = 24; s.atkUp = 20; s.hpUp = 30;
        s.fieldLive = true;
        float[] grid = new float[16];
        String[] ids = new String[8];
        int[] hint = new int[8];
        for (int i = 0; i < 8; i++) { grid[i * 2] = (i % 4 + 0.5f) / 4f; grid[i * 2 + 1] = 0.2f + (i / 4) * 0.2f; ids[i] = "com.example.app" + i; hint[i] = i; }
        s.fieldPts = grid; s.fieldIds = ids; s.fieldHint = hint;
        s.roam = false;
        return s;
    }

    @Test
    public void dungeonsGrowAndPlantFlags() {
        GameState s = desk(3);
        int themed = 0;
        for (double t = 0; t < 600; t += 0.05) {
            s.update(0.05);
            for (GameState.Mon m : s.mons) if (m.themed && m.key.equals(GameState.THEME_MON[m.dun.theme])) themed++;
        }
        assertTrue("아이콘 테마 몬스터가 나와야 한다", themed > 0);
        assertTrue("던전이 생겨야 한다: " + s.dungeonCount(), s.dungeonCount() >= 6);
        assertTrue("깃발을 꽂아야 한다: " + s.territory(), s.territory() >= 1);
        GameState.Dun top = s.topDun();
        assertTrue("던전 레벨이 올라야 한다", GameState.dunLv(top) >= 2);
        assertEquals("테마는 힌트(앱 범주)를 따른다", top.theme, Integer.parseInt(top.id.substring(top.id.length() - 1)));
        // 저장했다 불러도 그대로
        final HashMap<String, String> kv = new HashMap<>();
        s.save(new GameState.Sink() { @Override public void put(String k, String v) { kv.put(k, v); } });
        GameState l = new GameState();
        l.load(kv);
        assertEquals(s.territory(), l.territory());
        assertEquals(s.dungeonCount(), l.dungeonCount());
        assertEquals(GameState.dunLv(top), GameState.dunLv(l.dunIf(top.id)));
        // 앱을 많이 열면 던전 레벨이 오른다 (연동판)
        GameState.Dun d = l.dun("com.example.chat", 0);
        l.dunOpen("com.example.chat", 0, 60);
        assertTrue(GameState.dunLv(d) >= 5);
    }

    @Test
    public void territoryRaisesIdleIncomeAndCanBeRaided() {
        GameState s = desk(5);
        for (int i = 0; i < 5; i++) { GameState.Dun d = s.dun(s.fieldIds[i], i); d.st = 1; }
        assertEquals(5, s.territory());
        assertEquals(1.15, s.terrMult(), 1e-9);
        // 방치 보상이 영토만큼 늘어난다
        GameState a = new GameState(), b = new GameState();
        a.rnd = new Random(21); b.rnd = new Random(21);   // 장비 뽑기(골드에 영향)가 같게: 영토 차이만 비교한다
        a.lastSeen = b.lastSeen = 1000;
        for (int i = 0; i < 5; i++) b.dun("x" + i, 0).st = 1;
        a.catchUp(1000 + 3600_000L);
        b.catchUp(1000 + 3600_000L);
        // 사냥 수입(pendGold)으로 비교한다: 장비 판 값·물약 구매는 영토와 상관없이 같다
        assertTrue("영토가 있으면 방치 골드가 더 많다", b.pendGold > a.pendGold * 1.14);
        // 습격: 시간이 흐르면 깃발 하나에 금이 가고, 그 아이콘의 몬스터를 잡으면 되찾는다
        boolean cracked = false, retaken = false;
        for (double t = 0; t < 1500 && !retaken; t += 0.05) {
            s.update(0.05);
            int c = 0;
            for (int i = 0; i < 5; i++) if (s.dunIf(s.fieldIds[i]).st == 2) c++;
            if (c > 0) cracked = true;
            else if (cracked) retaken = true;
        }
        assertTrue("습격이 와야 한다", cracked);
        assertTrue("금 간 영토를 되찾아야 한다", retaken);
    }

    @Test
    public void phoneWeather() {
        GameState s = desk(7);
        s.update(0.05);
        s.setPhone(80, false, 13);
        assertEquals(GameState.SKY_DAY, s.sky());
        s.setPhone(15, false, 13);
        assertEquals("배터리가 적으면 밤", GameState.SKY_NIGHT, s.sky());
        assertTrue(s.lowBattery());
        s.setPhone(15, true, 13);
        assertTrue("충전 중이면 모닥불 휴식", s.resting());
        assertEquals(GameState.SKY_DAY, s.sky());
        s.setPhone(60, false, 23);
        assertEquals(GameState.SKY_NIGHT, s.sky());
        int night = 0;
        for (double t = 0; t < 120; t += 0.05) { s.update(0.05); for (GameState.Mon m : s.mons) if (m.night) night++; }
        assertTrue("밤에는 밤 몬스터가 섞인다", night > 0);
        s.phoneSky = false;
        assertEquals(GameState.SKY_DAY, s.sky());
        // 쉬는 동안 회복
        GameState r = desk(8);
        r.update(0.05);
        r.setPhone(50, true, 12);
        r.mons.clear();
        r.hp = r.maxHp() * 0.2;
        r.fieldLive = false;
        double before = r.hp;
        r.update(0.05); r.update(0.05);
        assertTrue(r.hp > before + r.maxHp() * 0.003);
    }

    @Test
    public void notificationChests() {
        GameState s = desk(9);
        s.rnd = new Random(1);
        s.update(0.05);
        int chests = 0, raids = 0;
        for (int i = 0; i < 40; i++) {
            int n0 = s.nchests.size(), r0 = s.raidN;
            s.notiPosted(100 + i);
            if (s.nchests.size() > n0) chests++;
            if (s.raidN > r0) raids++;
            for (int k = 0; k < 50 * 20; k++) s.update(0.05);   // 50초
            if (s.nchests.size() >= 3) {
                double g = s.gold;
                s.notiRemoved(s.nchests.get(0).key);
                assertTrue("알림을 확인하면 상자가 열려 골드를 준다", s.gold > g);
            }
        }
        assertTrue("상자가 떨어져야 한다", chests > 0);
        assertTrue("가끔 습격대가 온다", raids > 0);
        assertTrue(s.notiOpened > 0);
        s.notiOn = false;
        int n0 = s.nchests.size();
        for (int k = 0; k < 2000; k++) s.update(0.05);
        s.notiPosted(999);
        assertTrue(s.nchests.size() <= n0);
    }

    @Test
    public void recapAfterScreenOff() {
        GameState s = desk(11);
        s.update(0.05);
        s.lastSeen = 1_000_000L;
        s.recapMark(1_000_000L);
        s.catchUp(1_000_000L + 2 * 3600_000L);
        s.recapMake(1_000_000L + 2 * 3600_000L);
        GameState.Recap r = s.recap;
        assertNotNull(r);
        assertTrue(r.kills > 0 && r.gold > 0 && r.awaySec >= 7200);
        assertTrue(!s.recapOn());
        r.startAt = s.time;
        assertTrue(s.recapOn());
        for (int k = 0; k < 80; k++) s.update(0.05);
        assertNull("3초 남짓 뒤에 사라진다", s.recap);
        // 잠깐 껐다 켜면 없다
        s.recapMark(5_000_000L);
        s.recapMake(5_000_000L + 60_000L);
        assertNull(s.recap);
    }
}
