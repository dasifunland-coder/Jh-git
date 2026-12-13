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
    public void stageBoardsFillBandAndAdvance() {
        Bricks g = new Bricks();
        Board b = board(g);
        // 첫 판은 꽉 찬 판: 6줄×7칸
        assertEquals(Bricks.BOARD_ROWS * Board.COLS, b.cellsAlive());
        assertEquals(0, g.board);
        for (Board.Row r : b.rows) assertTrue("판은 띠 위쪽 60% 안", r.y + b.cellH <= b.fy + b.fh * 0.61f);
        // 판을 다 찢으면 다음 판이 위에서 내려옴
        for (Board.Row r : b.rows) for (int k = 0; k < Board.COLS; k++) if (r.c[k] != null) r.c[k] = null;
        b.step(0.04);
        assertEquals(1, g.board);
        assertEquals(Bricks.shapeCount(0, 1), b.cellsAlive());
        assertTrue(b.events.stream().anyMatch(e -> e.type == Board.Ev.BOARD));
        assertEquals(Bricks.tornBefore(0, 1), g.torn);
        // 다 내려오면 띠 안에 자리 잡음
        for (int i = 0; i < 50; i++) { b.balls.clear(); b.step(0.04); }
        assertEquals(0f, b.drop, 0.01f);
        // 판 수와 모양 수
        assertTrue(Bricks.boards(0) >= 3);
        int q = 0;
        for (int i = 0; i < Bricks.boards(5); i++) q += Bricks.shapeCount(5, i);
        assertEquals(q, Bricks.quota(5));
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

    @Test
    public void enhanceUpToSevenAndSaveRoundTrip() {
        Bricks g = new Bricks();
        g.scraps = 1e12;
        for (int i = 0; i < 10; i++) { g.enhance(0); g.enhance(1); }
        assertEquals(Bricks.ENH_MAX, g.ballEnh);
        assertEquals(Bricks.ENH_MAX, g.boatEnh);
        assertEquals(-1, g.enhCost(0));
        g.bestLayer = 20;
        assertTrue(g.unlock(Bricks.CRANE));
        assertTrue(g.unlock(Bricks.STAR));
        assertFalse("두 번 펴지 않음", g.unlock(Bricks.CRANE));
        g.seen = 0b101; g.bossDown = 2; g.lastSeen = 1234567890123L;
        Bricks h = Bricks.load(g.save());
        assertEquals(7, h.ballEnh);
        assertEquals(7, h.boatEnh);
        assertEquals(g.kinds, h.kinds);
        assertEquals(0b101, h.seen);
        assertEquals(2, h.bossDown);
        assertEquals(1234567890123L, h.lastSeen);
        // 공 종류 돌림: 첫 공은 종이공, 다음부터 편 종류
        assertEquals(Bricks.BALL, h.ballKind(0));
        assertEquals(Bricks.CRANE, h.ballKind(1));
        assertEquals(Bricks.STAR, h.ballKind(2));
        assertEquals(Bricks.BALL, h.ballKind(3));
    }

    @Test
    public void peelingFillsCollection() {
        Bricks g = new Bricks();
        Board b = board(g);
        b.peelLayer();
        assertTrue(g.seenPattern(0));
        g.layer = 9;
        g.nextLayer();
        assertEquals(1, g.bossDown);
    }

    @Test
    public void waterSeepsLaterAndPinBlastsAround() {
        Bricks g = new Bricks();
        Board b = board(g);
        Board.Row row = null;
        int ri = -1;
        for (int i = 1; i < b.rows.size() - 1; i++) {
            Board.Row r = b.rows.get(i);
            if (r.y < b.fy) continue;
            if (r.c[3] != null && r.c[2] != null) { row = r; ri = i; break; }
        }
        assertNotNull(row);
        Board.Cell left = row.c[2];
        row.c[3].kind = Board.WATER;
        b.damage(row, 3, 1e9);
        assertEquals("바로는 안 번짐", left.max, left.hp, 1e-9);
        for (int i = 0; i < 10; i++) b.step(0.04);
        assertTrue("잠깐 뒤 번짐", left.hp < left.max || row.c[2] == null);
        assertTrue(b.events.stream().anyMatch(e -> e.type == Board.Ev.WATER));
    }

    @Test
    public void craneAndStarBehave() {
        Bricks g = new Bricks();
        g.ballLvl = 3;
        g.bestLayer = 20;
        g.kinds = 0b1111;
        g.powLvl = 30; // 한 번에 찢기게
        Board b = board(g);
        boolean pierced = false, split = false;
        for (int i = 0; i < 25 * 60 && !(pierced && split); i++) {
            b.step(0.04);
            for (Board.Ev e : b.events) {
                if (e.type == Board.Ev.PIERCE) pierced = true;
                if (e.type == Board.Ev.SPLIT) split = true;
            }
            b.events.clear();
            for (Board.Ball ball : b.balls) {
                assertTrue(ball.x >= b.fx - 0.5f && ball.x <= b.fx + b.fw + 0.5f);
                assertTrue(ball.y >= b.fy - 0.5f && ball.y <= b.boatY + 0.5f);
            }
        }
        assertTrue("종이학이 뚫고 지나감", pierced);
        assertTrue("종이별이 갈라짐", split);
        int shards = 0;
        for (Board.Ball ball : b.balls) if (ball.shard) shards++;
        assertTrue(shards <= Board.MAX_SHARDS);
    }

    @Test
    public void newSoundsAreAudible() {
        short[][] all = {PaperSound.crane(0), PaperSound.ddakji(1), PaperSound.star(0), PaperSound.water(1), PaperSound.pin(0)};
        for (short[] a : all) {
            int peak = 0;
            for (short v : a) peak = Math.max(peak, Math.abs(v));
            assertTrue(peak > 8000);
            assertTrue("짧게(즉시 반응)", a.length < PaperSound.RATE);
        }
    }

    @Test
    public void datesAndStampsSave() {
        Bricks.clock = 1765584000000L;
        Bricks g = new Bricks();
        for (int i = 0; i < 21; i++) g.nextLayer();
        assertEquals(2, g.stamps());
        assertTrue(g.seenDay[0] > 0);
        Bricks h = Bricks.load(g.save());
        assertEquals(2, h.stamps());
        assertEquals(g.seenDay[0], h.seenDay[0]);
        assertEquals("12.13", Bricks.day(Bricks.today()));
        Bricks.clock = 0;
    }

    @Test
    public void manyTearsAndStormStarts() {
        Bricks g = new Bricks();
        g.ballLvl = 5;
        g.powLvl = 8;
        Board b = board(g);
        long tears = 0;
        boolean storm = false;
        for (int i = 0; i < 25 * 120; i++) {
            b.step(0.04);
            for (Board.Ev e : b.events) {
                if (e.type == Board.Ev.TEAR && e.value > 0) tears++;
                if (e.type == Board.Ev.STORM) storm = true;
            }
            b.events.clear();
        }
        assertTrue("2분에 많이 찢음 " + tears, tears > 300);
        assertTrue("종이 폭풍이 한 번은 옴", storm);
    }
}
