package com.jh.tmpl;

import org.junit.Test;

import static org.junit.Assert.*;

/** 규칙 단위 시험(안드로이드 없이). 새 게임 규칙을 넣으면 여기부터 늘린다 */
public class TmplTest {
    @Test
    public void saveLoadRoundTrip() {
        Tmpl g = new Tmpl();
        g.points = 123.5;
        g.lastSeen = 42;
        Tmpl h = Tmpl.load(g.save());
        assertEquals(123.5, h.points, 1e-9);
        assertEquals(42, h.lastSeen);
        assertNotNull(Tmpl.load("망가진 글자"));
    }

    @Test
    public void comboAndRelease() {
        Tmpl g = new Tmpl();
        for (int i = 1; i <= Tmpl.COMBO_RELEASE; i++) assertEquals(i, g.tap());
        assertTrue(Tmpl.isRelease(g.combo));
        g.step(Tmpl.COMBO_GAP + 0.1);
        assertEquals("콤보는 쉬면 끊긴다", 0, g.combo);
    }

    @Test
    public void catchUpIsCappedAndHalf() {
        Tmpl g = new Tmpl();
        g.lastSeen = 1_000;
        String s = g.catchUp(1_000 + 20L * 3600 * 1000);
        assertNotNull(s);
        assertEquals(Tmpl.OFFLINE_MAX_H * 3600 * g.rate() * Tmpl.OFFLINE_RATE, g.points, 1e-6);
        assertNull("1분 안이면 요약 없음", g.catchUp(g.lastSeen + 30_000));
    }
}
