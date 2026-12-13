package com.jh.bricks;

import org.junit.Test;

import static org.junit.Assert.*;

/** 판 물리·진행 규칙(안드로이드 없이). */
public class BoardTest {
    private Board board(Bricks g) {
        Board b = new Board(g, 42);
        b.size(18, 351, 504, 374);
        return b;
    }

    @Test
    public void ballsNeverLeaveTheField() {
        Bricks g = new Bricks();
        g.ballLvl = 9;
        g.spdLvl = Bricks.MAX_SPD_LVL;
        Board b = board(g);
        for (int i = 0; i < 25 * 600; i++) { // 10분, 25fps
            b.step(0.04);
            for (Board.Ball ball : b.balls) {
                assertTrue("x " + ball.x, ball.x >= b.fx - 0.5f && ball.x <= b.fx + b.fw + 0.5f);
                assertTrue("y " + ball.y, ball.y >= b.fy - 0.5f && ball.y <= b.boatY + 0.5f);
                assertFalse(Float.isNaN(ball.vx) || Float.isNaN(ball.vy));
            }
            b.events.clear();
        }
        assertEquals(10, b.balls.size());
    }

    @Test
    public void bigFrameDoesNotTunnelThroughCells() {
        Bricks g = new Bricks();
        Board b = board(g);
        // 공 하나를 칸 바로 밑에서 위로 아주 빠르게
        Board.Ball ball = b.balls.get(0);
        Board.Row row = null;
        int k = -1;
        for (Board.Row r : b.rows) {
            if (r.y < b.fy) continue;
            for (int i = 0; i < Board.COLS; i++) if (r.c[i] != null) { row = r; k = i; }
        }
        assertNotNull(row);
        ball.x = b.fx + (k + 0.5f) * b.cellW;
        ball.y = row.y + b.cellH + b.ballR * 3;
        ball.vx = 0;
        ball.vy = -b.fw * 20;
        b.step(0.2);
        assertTrue("벽을 뚫고 지나가지 않음", b.events.stream().anyMatch(e -> e.type == Board.Ev.HIT || e.type == Board.Ev.TEAR));
    }

    @Test
    public void tearingEarnsAndPeelsLayer() {
        Bricks g = new Bricks();
        Board b = board(g);
        double before = g.scraps;
        int tears = 0;
        while (g.layer == 0 && tears < 500) {
            Board.Row row = null;
            int k = -1;
            for (Board.Row r : b.rows) {
                for (int i = 0; i < Board.COLS; i++) if (r.c[i] != null) { row = r; k = i; break; }
                if (row != null) break;
            }
            if (row == null) { b.step(1); continue; }
            b.damage(row, k, 1e9);
            tears++;
        }
        assertEquals(1, g.layer);
        assertEquals(0, g.torn);
        assertTrue(g.scraps > before);
        assertTrue(b.events.stream().anyMatch(e -> e.type == Board.Ev.LAYER));
        // 새 겹 칸은 새 겹 번호
        for (Board.Row r : b.rows) for (Board.Cell c : r.c) if (c != null) assertEquals(1, c.layer);
    }

    @Test
    public void tapShootsOrHits() {
        Bricks g = new Bricks();
        Board b = board(g);
        int n = b.balls.size();
        assertEquals(Board.TAP_SHOT, b.tap(b.fx + b.fw / 2, b.boatY - 10));
        assertEquals(n + 1, b.balls.size());
        for (int i = 0; i < 20; i++) b.tap(b.fx + b.fw / 2, b.boatY - 10);
        int tapBalls = 0;
        for (Board.Ball ball : b.balls) if (ball.tap) tapBalls++;
        assertTrue(tapBalls <= Board.MAX_TAP_BALLS);
        for (int i = 0; i < 200; i++) b.step(0.04);
        for (Board.Ball ball : b.balls) assertFalse("톡 공은 사라짐", ball.tap);
        assertEquals(Board.TAP_NONE, b.tap(1, 1));
    }

    @Test
    public void rowsReachingBottomPushBack() {
        Bricks g = new Bricks();
        g.torn = 10;
        Board b = board(g);
        b.balls.clear();
        g.ballLvl = -1; // 공 없이 대열만
        for (int i = 0; i < 25 * 200; i++) { b.step(0.04); b.syncBalls(); }
        assertTrue(b.events.stream().anyMatch(e -> e.type == Board.Ev.PUSH));
        assertTrue(g.torn < 10);
        for (Board.Row r : b.rows) assertTrue(r.y + b.cellH <= b.dangerY() + 1);
    }

    @Test
    public void saveLoadAndOffline() {
        Bricks g = new Bricks();
        g.scraps = 1234.5; g.layer = 7; g.torn = 3; g.ballLvl = 2; g.powLvl = 5; g.spdLvl = 1; g.bestLayer = 7; g.rate = 2; g.lastSeen = 1000;
        Bricks h = Bricks.load(g.save());
        assertEquals(g.save(), h.save());
        // 10시간 비움 → 8시간만, 50%
        String s = h.catchUp(1000 + 10 * 3600_000L);
        assertNotNull(s);
        assertEquals(1234.5 + 2 * 8 * 3600 * 0.5, h.scraps, 1e-6);
        assertTrue(s.startsWith("8시간"));
        assertEquals(0, Bricks.load("garbage;scraps=NaN").scraps, 0);
    }

    @Test
    public void upgrades() {
        Bricks g = new Bricks();
        g.scraps = 10;
        assertTrue(g.buy(1));
        assertEquals(1, g.powLvl);
        assertFalse(g.buy(0));
        assertEquals("1.2만", Bricks.fmt(12_345));
        assertEquals("999", Bricks.fmt(999.9));
    }
}
