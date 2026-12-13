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
}
