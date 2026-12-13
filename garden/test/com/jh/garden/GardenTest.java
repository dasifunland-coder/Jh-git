package com.jh.garden;

import org.junit.Test;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import static org.junit.Assert.*;

/** 종이 정원 규칙 시험(안드로이드 없이) */
public class GardenTest {
    @Test
    public void saveLoadRoundTrip() {
        Garden g = new Garden();
        g.petals = 321.5;
        g.lastSeen = 42;
        g.slots[2].grow = 0.7;
        g.book.add(123);
        Garden h = Garden.load(g.save());
        assertEquals(321.5, h.petals, 1e-9);
        assertEquals(42, h.lastSeen);
        assertEquals(0.7, h.slots[2].grow, 1e-9);
        assertEquals(g.slots[4].gene.v, h.slots[4].gene.v);
        assertTrue(h.book.contains(123));
        assertNotNull(Garden.load("망가진 글자"));
    }

    @Test
    public void genesMakeManyKinds() {
        Random r = new Random(1);
        Set<String> names = new HashSet<>();
        Set<Integer> kinds = new HashSet<>();
        for (int i = 0; i < 2000; i++) {
            Garden.Gene g = Garden.Gene.random(r);
            assertTrue(g.petals() >= 4 && g.petals() <= 9);
            names.add(g.name());
            kinds.add(g.kind());
        }
        assertTrue("이름 조합 " + names.size(), names.size() > 150);
        assertTrue("품종 " + kinds.size(), kinds.size() > 400);
    }

    @Test
    public void crossTakesFromParents() {
        Random r = new Random(3);
        Garden.Gene a = new Garden.Gene(0), b = new Garden.Gene((1 << 19) - 1);
        int fromA = 0, n = 400;
        for (int i = 0; i < n; i++) if (Garden.Gene.cross(a, b, r).shape() == a.shape()) fromA++;
        assertTrue("모양은 대개 부모 중 하나에서 반반 " + fromA, fromA > n * 0.35 && fromA < n * 0.65);
    }

    @Test
    public void growsBloomsAndReseeds() {
        Garden g = new Garden();
        int first = g.slots[0].gene.v;
        for (int i = 0; i < (int) (Garden.GROW_MIN * 60 / 0.5) + 10; i++) g.step(0.5);
        assertTrue(g.blooming() > 0);
        assertFalse(g.book.isEmpty());
        double before = g.petals;
        for (int i = 0; i < (int) (Garden.BLOOM_STAY / 0.5) + 10; i++) g.step(0.5);
        assertTrue("핀 꽃이 꽃잎을 모음", g.petals > before);
        assertNotEquals("씨앗을 남기고 새 품종이 심김", first, g.slots[0].gene.v);
    }

    @Test
    public void waterComboAndShower() {
        Garden g = new Garden();
        double before = g.slots[0].grow;
        for (int i = 1; i < Garden.COMBO_RELEASE; i++) g.tap();
        double mid = g.slots[0].grow;
        assertTrue(mid > before);
        assertTrue(Garden.isRelease(g.tap()));
        assertTrue("꽃비는 크게 자람", g.slots[0].grow - mid >= Garden.SHOWER - 1e-9 || g.slots[0].full());
        g.step(Garden.COMBO_GAP + 0.1);
        assertEquals(0, g.combo);
    }

    @Test
    public void catchUpIsCapped() {
        Garden g = new Garden();
        g.lastSeen = 1_000;
        String s = g.catchUp(1_000 + 20L * 3600 * 1000);
        assertNotNull(s);
        assertTrue(s, s.startsWith("8시간 동안"));
        assertTrue(g.petals > 0);
        assertNull(g.catchUp(g.lastSeen + 30_000));
    }

    @Test
    public void buySlotsUpToEight() {
        Garden g = new Garden();
        assertEquals(Garden.SLOTS, g.open);
        assertEquals(1500, g.nextSlotCost());
        g.petals = 1499;
        assertFalse("꽃잎이 모자라면 못 삼", g.buySlot());
        g.petals = 1500 + 5000 + 15000 + 7;
        assertTrue(g.buySlot());
        assertEquals(6, g.open);
        assertEquals(0, g.slots[5].grow, 1e-9);
        assertEquals(5000, g.nextSlotCost());
        assertTrue(g.buySlot());
        assertTrue(g.buySlot());
        assertEquals(Garden.MAX_SLOTS, g.open);
        assertEquals(7, g.petals, 1e-9);
        assertEquals(-1, g.nextSlotCost());
        g.petals = 1e9;
        assertFalse("8칸이 끝", g.buySlot());
        // 새 칸도 자라고 꽃잎을 모음, 저장하면 8칸 그대로
        g.slots[7].grow = 0.99;
        g.step(60);
        assertTrue(g.slots[7].full());
        Garden h = Garden.load(g.save());
        assertEquals(Garden.MAX_SLOTS, h.open);
        assertEquals(g.slots[7].gene.v, h.slots[7].gene.v);
        assertEquals(Garden.SLOTS, Garden.load(new Garden().save()).open);
    }

    @Test
    public void crossPickPlantsChosenSeed() {
        Garden g = new Garden();
        g.slots[0].grow = 1;
        g.slots[2].grow = 1;
        g.slots[1].grow = 0.5;
        g.petals = Garden.CROSS_COST - 1;
        assertFalse("꽃잎이 모자람", g.canCross(0, 2));
        g.petals = 1000;
        assertFalse("안 핀 꽃은 못 고름", g.canCross(0, 1));
        assertFalse("같은 꽃 둘은 안 됨", g.canCross(2, 2));
        Garden.Gene a = g.slots[0].gene;
        Garden.Gene child = g.crossPick(0, 2);
        assertNotNull(child);
        assertEquals(child.v, g.slots[0].gene.v);
        assertEquals(0, g.slots[0].grow, 1e-9);
        assertEquals(1000 - Garden.CROSS_COST + Garden.SEED_PETALS, g.petals, 1e-9);
        assertTrue("새싹 연출 표시", (g.sproutMask & 1) != 0);
        assertNull("이제 0번은 씨앗이라 다시 못 고름", g.crossPick(0, 2));
        assertNotEquals(0, a.v + 1);
    }

    @Test
    public void decoBuyPickAndSave() {
        Garden g = new Garden();
        assertTrue("'없음'은 공짜", g.deco(0, 0));
        assertFalse("꽃잎 없이 못 삼", g.deco(1, 2));
        g.petals = Garden.FENCE_COST[1] + Garden.POT_COST[2];
        assertTrue(g.deco(0, 1));
        assertTrue(g.deco(1, 2));
        assertEquals(0, g.petals, 1e-9);
        assertTrue(g.deco(0, 0));
        assertTrue("산 것은 다시 공짜로 고름", g.deco(0, 1));
        assertFalse(g.deco(0, 9));
        Garden h = Garden.load(g.save());
        assertEquals(1, h.fence);
        assertEquals(2, h.pot);
        assertTrue(h.owns(0, 1));
        assertTrue(h.owns(1, 2));
        assertFalse(h.owns(1, 3));
    }

    @Test
    public void weatherIsDailyAndSometimesRain() {
        int rain = 0;
        for (int day = 1; day <= 365; day++) {
            int w = Garden.weather(2026, day);
            assertEquals(w, Garden.weather(2026, day));
            rain += w;
        }
        assertTrue("비 오는 날 " + rain, rain > 50 && rain < 130);
    }

    @Test
    public void rainGrowsFaster() {
        Garden a = new Garden(), b = new Garden();
        b.boost = Garden.RAIN_BOOST;
        a.step(60);
        b.step(60);
        assertTrue(b.slots[0].grow > a.slots[0].grow);
    }

    @Test
    public void bookKindsMergeSamePetalCount() {
        Garden.Gene x = new Garden.Gene(0), y = new Garden.Gene(6);
        assertEquals("꽃잎 4장끼리 같은 품종", x.petals(), y.petals());
        assertEquals(x.kind(), y.kind());
        Garden g = Garden.load("book=6,0,12");
        assertEquals(2, g.book.size());
        assertEquals(x.petals(), Garden.Gene.ofKind(x.kind()).petals());
    }

    @Test
    public void buySlotMarksSprout() {
        Garden g = new Garden();
        g.petals = Garden.SLOT_COST[0];
        assertTrue(g.buySlot());
        assertTrue((g.sproutMask & (1 << Garden.SLOTS)) != 0);
    }
}
