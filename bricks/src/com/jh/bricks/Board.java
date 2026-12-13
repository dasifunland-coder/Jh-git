package com.jh.bricks;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 판 물리(순수 자바). 화면 가운데 띠 안에서 벽지 칸 대열이 위에서 천천히 내려오고(두루마리가 풀리듯),
 * 구겨진 종이공이 저절로 튕기며 칸을 찢는다. 바닥의 종이배가 공을 받아 다시 올려 보내서 공을 잃지 않는다.
 *
 * 칸 종류: 보통 / 테이프(질김 ×3) / 물 얼룩(찢기면 옆 칸까지 번져 상함) / 압정(찢기면 주변 3×3이 같이 뜯김).
 * 공은 프레임을 잘게 나눠 움직여 칸을 뚫고 지나가지 않는다.
 */
final class Board {
    static final int COLS = 7;
    static final int PLAIN = 0, TAPE = 1, WATER = 2, PIN = 3, SCISSORS = 4;
    /** 종이 폭풍: 0.6초 안에 이어서 이만큼 찢으면, 이 시간 동안 모든 공이 찢을 수 있는 칸을 뚫고 지나감 */
    static final int STORM_CHAIN = 20;
    static final float STORM_SEC = 6f;
    /** 대열이 한 줄 내려오는 간격(초) */
    static final float DESCEND_SEC = 9f;
    /** 톡으로 쏜 공이 사는 시간(초) */
    static final float TAP_BALL_LIFE = 6f;
    static final int MAX_TAP_BALLS = 8;

    static final int TAP_NONE = 0, TAP_SHOT = 1, TAP_HIT = 2;

    static final class Cell {
        int kind, seed, layer;
        double hp, max;
        /** 맞은 직후 흔들림(초), 물 얼룩이 번져 젖은 정도(1→0) */
        float shake, wet;
    }

    static final class Row {
        float y;
        /** 이 줄 종이 질감(물감 번짐) 위치를 고르는 수 */
        int seed;
        final Cell[] c = new Cell[COLS];
    }

    static final class Ball {
        float x, y, vx, vy, spin;
        /** 음수면 영구 공. 양수면 남은 수명(초) */
        float life = -1;
        boolean tap;
        /** 종류(Bricks.BALL…), 종이학이 더 뚫을 수 있는 칸 수, 종이별이 갈라진 작은 별 */
        int kind, pierce;
        boolean shard;
        /** 남은 힘: 칸을 찢고 남은 피해로 다음 칸까지 뚫고 들어감(벽·배에 닿으면 사라짐, 음수=없음) */
        double carry = -1;
    }

    /** 그림 쪽에 알리는 일: 찢김(조각 날림)·맞음·겹 벗김·밀려남 */
    static final class Ev {
        static final int TEAR = 0, HIT = 1, LAYER = 2, PUSH = 3, BOUNCE = 4, BOSS_HIT = 5, BOSS_DOWN = 6, BOSS_IN = 7,
                WATER = 8, PIN = 9, SPLIT = 10, PIERCE = 11, ROWCUT = 12, STORM = 13, BOARD = 14;
        int type, kind, seed, layer;
        /** 친 공 종류(없으면 -1) */
        int ball = -1;
        float x, y, w, h;
        /** 압정이 터져 뜯긴 칸: 터진 곳(조각이 그 반대로 날아감). 아니면 NaN */
        float ox = Float.NaN, oy = Float.NaN;
        double value;
    }

    /** 10겹마다: 벽지에 크레용으로 그린 낙서가 살아나 천천히 내려옴. 체력은 g.bossHp(저장됨) */
    static final class Boss {
        /** age: 나타난 뒤 지난 시간(초) — 크레용 선이 그려지는 연출 */
        float x, y, w, h, vx, shake, age;
        int seed;
        double max;
    }

    Boss boss;
    final Bricks g;
    final List<Row> rows = new ArrayList<>();
    final List<Ball> balls = new ArrayList<>();
    final List<Ev> events = new ArrayList<>();
    private final Random rnd;
    /** 물 얼룩이 조금 늦게 옆 칸으로 번짐 */
    private static final class Seep { Row row; int k; float wait; int lay; }
    private final List<Seep> seeps = new ArrayList<>();
    static final float SEEP_SEC = 0.22f;
    /** 지금 칸을 친 공(이벤트에 종류를 붙이려고), 압정 터진 곳 */
    private Ball hitter;
    private float blastX = Float.NaN, blastY;
    static final int MAX_SHARDS = 8;
    /** 종이 폭풍 남은 시간, 이어 찢은 수 */
    float storm;
    int chain;
    private double chainT = -9;

    /** 판 위치(px) */
    float fx, fy, fw, fh;
    float cellW, cellH, ballR;
    /** 종이배 */
    float boatX, boatY, boatW;
    /** 대열이 아직 내려가야 할 거리(px), 음수면 밀려 올라감 */
    float drop;
    float descendT;
    int combo;
    double lastTapAt = -9;
    double t;
    /** 이번 step에 번 조각(rate 계산용) */
    double earned;

    Board(Bricks g, long seed) {
        this.g = g;
        this.rnd = new Random(seed);
    }

    void size(float x, float y, float w, float h) {
        boolean first = fw == 0;
        float oldTop = fy, oldH = cellH;
        fx = x; fy = y; fw = w; fh = h;
        cellW = w / COLS;
        // 판 6줄이 띠의 60% 안에 들게(나머지는 공·배가 노는 자리)
        cellH = Math.min(cellW * 0.62f, h * 0.6f / Bricks.BOARD_ROWS);
        ballR = Math.max(4, cellW * 0.13f);
        boatW = cellW * 1.25f * g.boatWide();
        boatY = fy + fh - cellH * 0.55f;
        if (Bricks.isBoss(g.layer)) {
            rows.clear();
            float rel = boss != null && oldH > 0 ? (boss.y - oldTop) / oldH : Float.NaN;
            spawnBoss(false);
            if (!Float.isNaN(rel)) boss.y = fy + rel * cellH;
            if (first) boatX = fx + fw / 2;
        } else if (first || rows.isEmpty()) {
            layBoard(false);
            boatX = fx + fw / 2;
        } else if (oldH > 0) {
            // 크기 바뀜: 줄 위치를 비율대로
            for (Row r : rows) r.y = fy + (r.y - oldTop) / oldH * cellH;
        }
        syncBalls();
    }

    float dangerY() { return boatY - cellH * 0.9f; }

    private void spawnBoss(boolean fromTop) {
        Boss bs = new Boss();
        bs.w = cellW * 4.2f;
        bs.h = cellH * 3.7f;
        bs.x = fx + fw / 2;
        bs.y = fromTop ? fy - bs.h : fy + fh * 0.05f;
        bs.vx = cellW * 0.45f;
        bs.seed = g.layer * 977 + 13;
        bs.max = Bricks.bossHp(g.layer);
        bs.age = fromTop ? 0 : 9;
        if (!(g.bossHp > 0) || g.bossHp > bs.max) g.bossHp = bs.max;
        boss = bs;
    }

    private void stepBoss(float dt) {
        Boss bs = boss;
        bs.age += dt;
        float rest = fy + fh * 0.05f;
        // 처음엔 띠 위에서 쑥 내려오고, 그다음엔 아주 천천히 내려오며 좌우로 어슬렁
        bs.y += (bs.y < rest ? cellH * 2.2f : cellH / (DESCEND_SEC * 2.5f)) * dt;
        bs.x += bs.vx * dt;
        float lo = fx + bs.w / 2, hi = fx + fw - bs.w / 2;
        if (bs.x < lo) { bs.x = lo; bs.vx = Math.abs(bs.vx); }
        if (bs.x > hi) { bs.x = hi; bs.vx = -Math.abs(bs.vx); }
        if (bs.shake > 0) bs.shake = Math.max(0, bs.shake - dt);
        if (bs.y + bs.h > dangerY()) {
            // 바닥 선까지 내려옴: 위로 밀려 올라가고 조금 회복(약한 벌칙)
            bs.y = Math.max(fy - bs.h * 0.3f, dangerY() - bs.h - cellH * 2.5f);
            g.bossHp = Math.min(bs.max, g.bossHp + bs.max * 0.1);
        }
    }

    /** 낙서 대장에 피해. 쓰러뜨리면 true */
    boolean damageBoss(double dmg, float hx, float hy) {
        Boss bs = boss;
        if (bs == null) return false;
        g.bossHp -= dmg;
        bs.shake = 0.2f;
        if (g.bossHp > 0) {
            Ev e = ev(Ev.BOSS_HIT, hx, hy, null, 0);
            e.layer = g.layer;
            return false;
        }
        double v = Bricks.bossValue(g.layer) * g.boatGain();
        g.scraps += v;
        earned += v;
        Ev e = ev(Ev.BOSS_DOWN, bs.x - bs.w / 2, bs.y, null, v);
        e.w = bs.w; e.h = bs.h; e.layer = g.layer; e.seed = bs.seed;
        boss = null;
        g.bossHp = -1;
        peelLayer();
        return true;
    }

    /** v10 스테이지: 이번 판을 띠 위쪽에 한 번에 깐다. slide면 띠 위에서 스르륵 내려옴 */
    void layBoard(boolean slide) {
        rows.clear();
        seeps.clear();
        int lay = g.layer, bd = Math.min(g.board, Bricks.boards(lay) - 1);
        g.board = bd;
        g.torn = Bricks.tornBefore(lay, bd);
        for (int ri = 0; ri < Bricks.BOARD_ROWS; ri++) {
            Row r = new Row();
            r.y = fy + ri * cellH;
            r.seed = rnd.nextInt(1 << 16);
            for (int k = 0; k < COLS; k++) if (Bricks.cellAt(lay, bd, ri, k)) r.c[k] = newCell(lay);
            rows.add(r);
        }
        boardCells = Bricks.shapeCount(lay, bd);
        if (slide) {
            float up = Bricks.BOARD_ROWS * cellH + cellH * 0.3f;
            for (Row r : rows) r.y -= up;
            drop = up;
        } else drop = 0;
        descendT = 0;
    }

    /** 이번 판 칸 수(꼬리 도우미용) */
    int boardCells;

    private Cell newCell(int lay) {
        // 특수 칸은 겹이 깊을수록 조금 더
        float special = Math.min(0.24f, 0.07f + lay * 0.01f);
        {
            Cell c = new Cell();
            c.layer = lay;
            c.seed = rnd.nextInt(1 << 20);
            float s = rnd.nextFloat();
            if (s < special * 0.38f) c.kind = TAPE;
            else if (s < special * 0.66f) c.kind = WATER;
            else if (s < special * 0.86f) c.kind = PIN;
            else if (s < special) c.kind = SCISSORS;
            c.max = Bricks.cellHp(lay) * (c.kind == TAPE ? 3 : 1);
            c.hp = c.max;
            return c;
        }
    }

    private static boolean perm(Ball b) { return !b.tap && !b.shard; }

    void syncBalls() {
        int want = g.balls(), have = 0;
        for (Ball b : balls) if (perm(b)) have++;
        while (have < want) { balls.add(launch(boatX, boatY - ballR * 2, (rnd.nextFloat() - 0.5f) * 1.6f, false)); have++; }
        for (int i = balls.size() - 1; i >= 0 && have > want; i--) if (perm(balls.get(i))) { balls.remove(i); have--; }
        // 공 종류: 편 종류를 차례로(앱에서 새로 펴면 바로 바뀜)
        int i = 0;
        for (Ball b : balls) if (perm(b)) {
            int k = g.ballKind(i++);
            if (b.kind != k) { b.kind = k; if (k == Bricks.CRANE) b.pierce = 3; }
        }
        boatW = cellW * 1.25f * g.boatWide();
    }

    float speed() { return fw * 0.85f * g.speedMul(); }

    /** 공 종류에 따른 빠르기 */
    float speedOf(Ball b) {
        float k = b.shard ? 1.2f : b.kind == Bricks.DDAKJI ? 0.82f : b.kind == Bricks.CRANE ? 1.08f : 1f;
        return speed() * k * (b.tap ? 1.15f : 1f);
    }

    /** 공 한 번 맞힐 때 피해 */
    double dmgOf(Ball b) {
        double k = b.shard ? 0.5 : b.kind == Bricks.DDAKJI ? 2.4 : b.kind == Bricks.CRANE ? 0.9 : 1;
        return g.power() * g.enhPower() * k * (b.tap ? 1.5 : 1);
    }

    /** angle: 0 = 바로 위, 라디안(양수 오른쪽) */
    private Ball launch(float x, float y, float angle, boolean tap) {
        Ball b = new Ball();
        b.x = x; b.y = y;
        b.tap = tap;
        float sp = speedOf(b);
        b.vx = (float) Math.sin(angle) * sp;
        b.vy = -(float) Math.cos(angle) * sp;
        b.tap = tap;
        if (tap) b.life = TAP_BALL_LIFE;
        b.spin = rnd.nextFloat() * 6.28f;
        return b;
    }

    // ── 진행 ──
    void step(double dtD) {
        float dt = (float) dtD;
        t += dt;
        earned = 0;
        // 대열 내려오기
        // v10 스테이지: 줄이 내려오지 않음. drop은 새 판이 띠 위에서 스르륵 내려올 때만
        if (drop != 0) {
            float v = cellH * (drop > cellH * 2 ? 9f : 4f) * dt;
            float m = drop > 0 ? Math.min(drop, v) : Math.max(drop, -v * 2);
            for (Row r : rows) r.y += m;
            drop -= m;
        }
        if (boss != null) stepBoss(dt);
        if (storm > 0) storm = Math.max(0, storm - dt);
        // 번질 차례가 된 것만 먼저 빼 둠(번지다 겹이 벗겨지면 목록이 비워지므로)
        List<Seep> due = null;
        for (int i = seeps.size() - 1; i >= 0; i--) {
            Seep sp = seeps.get(i);
            sp.wait -= dt;
            if (sp.wait > 0) continue;
            seeps.remove(i);
            if (due == null) due = new ArrayList<>();
            due.add(sp);
        }
        if (due != null) for (Seep sp : due) {
            if (g.layer != sp.lay || !rows.contains(sp.row)) continue;
            Cell c = sp.row.c[sp.k];
            if (c == null) continue;
            c.wet = 1;
            damage(sp.row, sp.k, c.max * 0.6);
        }
        // 바닥 선에 닿은 줄: 떨어져 나가고 조금 밀려 올라감
        for (int i = rows.size() - 1; i >= 0; i--) {
            Row r = rows.get(i);
            if (r.y + cellH < dangerY()) break;
            if (alive(r)) {
                int cells = 0;
                for (int k = 0; k < COLS; k++) if (r.c[k] != null) {
                    cells++;
                    ev(Ev.PUSH, fx + k * cellW, r.y, r.c[k], 0);
                }
                g.pushback(Math.max(1, cells / 2));
                drop -= cellH * 1.5f;
            }
            rows.remove(i);
        }
        while (rows.size() > 40) rows.remove(rows.size() - 1);

        for (Row r : rows) for (Cell c : r.c) if (c != null) {
            if (c.shake > 0) c.shake = Math.max(0, c.shake - dt);
            if (c.wet > 0) c.wet = Math.max(0, c.wet - dt / 2.5f);
        }

        // 공: 한 번에 반지름의 절반 이하로 움직이게 잘게 나눔
        float maxV = 1;
        for (Ball b : balls) maxV = Math.max(maxV, Math.abs(b.vx) + Math.abs(b.vy));
        int sub = Math.max(1, Math.min(40, (int) Math.ceil(maxV * dt / (ballR * 0.5f))));
        float h = dt / sub;
        for (int s = 0; s < sub; s++) for (int i = 0; i < balls.size(); i++) move(balls.get(i), h);
        for (int i = balls.size() - 1; i >= 0; i--) {
            Ball b = balls.get(i);
            b.spin += dt * (b.vx >= 0 ? 4 : -4);
            if (b.life >= 0) { b.life -= dt; if (b.life <= 0) balls.remove(i); }
        }
        // 종이배는 가장 먼저 내려올 공 쪽으로
        Ball target = null;
        float best = Float.MAX_VALUE;
        for (Ball b : balls) if (b.vy > 0) {
            float tt = (boatY - b.y) / b.vy;
            if (tt >= 0 && tt < best) { best = tt; target = b; }
        }
        float tx = target != null ? target.x : fx + fw / 2;
        boatX += (tx - boatX) * Math.min(1, dt * 5);
        boatX = Math.max(fx + boatW / 2, Math.min(fx + fw - boatW / 2, boatX));
        // 판을 다 찢음 → 다음 판, 마지막 판이면 벽지 한 겹 벗김
        if (boss == null && drop == 0 && cellsAlive() == 0) {
            if (g.board + 1 >= Bricks.boards(g.layer)) peelLayer();
            else {
                g.board++;
                layBoard(true);
                Ev e = ev(Ev.BOARD, fx, fy, null, 0);
                e.layer = g.layer;
                e.seed = g.board;
            }
        }
        if (earned > 0 || dt > 0) g.observe(earned, dt);
    }

    private static boolean alive(Row r) {
        for (Cell c : r.c) if (c != null) return true;
        return false;
    }

    private void move(Ball b, float h) {
        b.x += b.vx * h;
        b.y += b.vy * h;
        float r = ballR;
        if (b.x < fx + r) { b.x = fx + r; b.vx = Math.abs(b.vx); b.carry = -1; }
        if (b.x > fx + fw - r) { b.x = fx + fw - r; b.vx = -Math.abs(b.vx); b.carry = -1; }
        if (b.y < fy + r) { b.y = fy + r; b.vy = Math.abs(b.vy); b.carry = -1; }
        if (b.y > boatY - r && b.vy > 0) {
            // 종이배가 받아서 다시 위로. 받은 자리에 따라 각도가 달라지고, 너무 눕지 않게
            b.y = boatY - r;
            float off = Math.max(-1, Math.min(1, (b.x - boatX) / (boatW * 0.5f + cellW)));
            float ang = off * 0.9f + (rnd.nextFloat() - 0.5f) * 0.35f;
            // 판에 칸이 조금만 남으면: 배가 남은 칸 쪽으로 겨눠 보냄(꼬리 시간 줄이기)
            if (boss == null && boardCells > 0) {
                int alive = cellsAlive();
                if (alive > 0 && alive <= Math.max(4, boardCells / 4)) {
                    int pick = rnd.nextInt(alive);
                    outer:
                    for (Row row : rows) for (int k = 0; k < COLS; k++) if (row.c[k] != null && pick-- == 0) {
                        float tx = fx + (k + 0.5f) * cellW, ty = row.y + cellH;
                        ang = (float) Math.atan2(tx - b.x, b.y - ty) + (rnd.nextFloat() - 0.5f) * 0.12f;
                        break outer;
                    }
                }
            }
            ang = Math.max(-1.1f, Math.min(1.1f, ang));
            float sp = speedOf(b);
            b.vx = (float) Math.sin(ang) * sp;
            b.vy = -(float) Math.cos(ang) * sp;
            if (b.kind == Bricks.CRANE) b.pierce = 3;
            b.carry = -1;
            ev(Ev.BOUNCE, b.x, b.y, null, 0);
        }
        if (boss != null) {
            Boss bs = boss;
            if (hitRect(b, bs.x - bs.w / 2, bs.y, bs.x + bs.w / 2, bs.y + bs.h)) {
                hitter = b;
                damageBoss(dmgOf(b), b.x, b.y);
                hitter = null;
                return;
            }
        }
        // 칸과 부딪힘: 겹치는 칸 하나만
        int col0 = (int) Math.floor((b.x - r - fx) / cellW), col1 = (int) Math.floor((b.x + r - fx) / cellW);
        for (Row row : rows) {
            if (b.y + r < row.y || b.y - r > row.y + cellH) continue;
            for (int k = Math.max(0, col0); k <= Math.min(COLS - 1, col1); k++) {
                Cell c = row.c[k];
                if (c == null) continue;
                float x0 = fx + k * cellW, x1 = x0 + cellW, y0 = row.y, y1 = row.y + cellH;
                float cx = Math.max(x0, Math.min(x1, b.x)), cy = Math.max(y0, Math.min(y1, b.y));
                float dx = b.x - cx, dy = b.y - cy, d2 = dx * dx + dy * dy;
                if (d2 >= r * r) continue;
                double dmg = b.carry > 0 ? b.carry : dmgOf(b);
                hitter = b;
                if (!(b.kind == Bricks.CRANE && !b.shard && b.pierce > 0) && storm <= 0 && c.hp < dmg * 0.999) {
                    // 힘이 남으면 튕기지 않고 찢고 지나감: 남은 힘으로 다음 칸
                    b.carry = dmg - Math.max(0, c.hp);
                    ev(Ev.PIERCE, b.x, b.y, null, 0);
                    damage(row, k, dmg);
                    hitter = null;
                    if (b.kind == Bricks.STAR && !b.shard) split(b);
                    if (b.carry < dmgOf(b) * 0.15) b.carry = -1;
                    if (b.carry <= 0) {
                        // 힘이 다 빠짐: 그 자리에서 튕김
                        b.vy = -b.vy;
                    }
                    return;
                }
                b.carry = -1;
                boolean craneGo = b.kind == Bricks.CRANE && !b.shard && b.pierce > 0;
                if ((craneGo || storm > 0) && c.hp <= dmg) {
                    // 종이학(또는 종이 폭풍 중 모든 공): 찢을 수 있는 칸은 튕기지 않고 뚫고 지나감
                    if (storm <= 0) b.pierce--;
                    ev(Ev.PIERCE, b.x, b.y, null, 0);
                    damage(row, k, dmg);
                    hitter = null;
                    return;
                }
                float nx, ny;
                if (d2 > 1e-6f) {
                    float d = (float) Math.sqrt(d2);
                    nx = dx / d; ny = dy / d;
                    b.x = cx + nx * r; b.y = cy + ny * r;
                } else {
                    // 공 가운데가 칸 안: 가장 가까운 변으로 밀어냄
                    float l = b.x - x0, rr = x1 - b.x, u = b.y - y0, dd = y1 - b.y;
                    float m = Math.min(Math.min(l, rr), Math.min(u, dd));
                    if (m == l) { nx = -1; ny = 0; b.x = x0 - r; }
                    else if (m == rr) { nx = 1; ny = 0; b.x = x1 + r; }
                    else if (m == u) { nx = 0; ny = -1; b.y = y0 - r; }
                    else { nx = 0; ny = 1; b.y = y1 + r; }
                }
                float vn = b.vx * nx + b.vy * ny;
                if (vn < 0) { b.vx -= 2 * vn * nx; b.vy -= 2 * vn * ny; }
                // 거의 수평으로 도는 걸 막기
                float sp = (float) Math.hypot(b.vx, b.vy);
                if (Math.abs(b.vy) < sp * 0.18f) {
                    b.vy = (b.vy >= 0 ? 1 : -1) * sp * 0.18f;
                    b.vx = (b.vx >= 0 ? 1 : -1) * (float) Math.sqrt(Math.max(0, sp * sp - b.vy * b.vy));
                }
                b.x = Math.max(fx + r, Math.min(fx + fw - r, b.x));
                b.y = Math.max(fy + r, Math.min(boatY - r, b.y));
                boolean torn = damage(row, k, dmg);
                hitter = null;
                if (torn && b.kind == Bricks.STAR && !b.shard) split(b);
                return;
            }
        }
    }

    /** 종이별: 작은 별 둘로 갈라져 잠깐 날아다님 */
    private void split(Ball src) {
        int n = 0;
        for (Ball b : balls) if (b.shard) n++;
        if (n > MAX_SHARDS - 2) return;
        float base = (float) Math.atan2(src.vx, -src.vy);
        for (int s = -1; s <= 1; s += 2) {
            Ball b = new Ball();
            b.shard = true;
            b.kind = Bricks.STAR;
            b.x = src.x; b.y = src.y;
            b.life = 1.6f;
            float a = base + s * 0.65f, sp = speedOf(b);
            b.vx = (float) Math.sin(a) * sp;
            b.vy = -(float) Math.cos(a) * sp;
            b.spin = rnd.nextFloat() * 6.28f;
            balls.add(b);
        }
        ev(Ev.SPLIT, src.x, src.y, null, 0);
    }

    /** 공과 네모가 겹치면 밀어내고 튕김 */
    private boolean hitRect(Ball b, float x0, float y0, float x1, float y1) {
        float r = ballR;
        float cx = Math.max(x0, Math.min(x1, b.x)), cy = Math.max(y0, Math.min(y1, b.y));
        float dx = b.x - cx, dy = b.y - cy, d2 = dx * dx + dy * dy;
        if (d2 >= r * r) return false;
        float nx, ny;
        if (d2 > 1e-6f) {
            float d = (float) Math.sqrt(d2);
            nx = dx / d; ny = dy / d;
            b.x = cx + nx * r; b.y = cy + ny * r;
        } else {
            float l = b.x - x0, rr = x1 - b.x, u = b.y - y0, dd = y1 - b.y;
            float m = Math.min(Math.min(l, rr), Math.min(u, dd));
            if (m == l) { nx = -1; ny = 0; b.x = x0 - r; }
            else if (m == rr) { nx = 1; ny = 0; b.x = x1 + r; }
            else if (m == u) { nx = 0; ny = -1; b.y = y0 - r; }
            else { nx = 0; ny = 1; b.y = y1 + r; }
        }
        b.x = Math.max(fx + r, Math.min(fx + fw - r, b.x));
        b.y = Math.max(fy + r, Math.min(boatY - r, b.y));
        float vn = b.vx * nx + b.vy * ny;
        if (vn < 0) { b.vx -= 2 * vn * nx; b.vy -= 2 * vn * ny; }
        float sp = (float) Math.hypot(b.vx, b.vy);
        if (Math.abs(b.vy) < sp * 0.18f) {
            b.vy = (b.vy >= 0 ? 1 : -1) * sp * 0.18f;
            b.vx = (b.vx >= 0 ? 1 : -1) * (float) Math.sqrt(Math.max(0, sp * sp - b.vy * b.vy));
        }
        return true;
    }

    /** 칸에 피해. 찢겼으면 true */
    boolean damage(Row row, int k, double dmg) {
        Cell c = row.c[k];
        if (c == null) return false;
        c.hp -= dmg;
        c.shake = 0.18f;
        if (c.hp > 0) { ev(Ev.HIT, fx + k * cellW, row.y, c, 0); return false; }
        row.c[k] = null;
        double v = Bricks.cellValue(c.layer) * (c.kind == PLAIN ? 1 : 2.5) * g.boatGain();
        earned += v;
        ev(Ev.TEAR, fx + k * cellW, row.y, c, v);
        boolean done = g.tore(v);
        int ri = rows.indexOf(row), lay = g.layer;
        // 이어 찢기 → 종이 폭풍
        chain = t - chainT < 0.6 ? chain + 1 : 1;
        chainT = t;
        if (chain >= STORM_CHAIN && storm <= 0 && boss == null) {
            storm = STORM_SEC;
            chain = 0;
            ev(Ev.STORM, fx, fy, null, 0);
        }
        if (c.kind == WATER) {
            // 물 얼룩: 잠깐 뒤 좌우·위아래 칸으로 번져 최대 체력의 60%만큼 상함
            Ev w = ev(Ev.WATER, fx + k * cellW, row.y, c, 0);
            w.layer = lay;
            for (int[] dd : new int[][]{{-1, 0}, {1, 0}, {0, -1}, {0, 1}}) {
                int r2 = ri + dd[0], k2 = k + dd[1];
                if (ri < 0 || r2 < 0 || r2 >= rows.size() || k2 < 0 || k2 >= COLS || rows.get(r2).c[k2] == null) continue;
                Seep sp = new Seep();
                sp.row = rows.get(r2); sp.k = k2; sp.lay = lay;
                sp.wait = SEEP_SEC * (0.8f + rnd.nextFloat() * 0.5f);
                seeps.add(sp);
            }
        } else if (c.kind == SCISSORS) {
            // 가위: 그 줄을 통째로 싹둑
            ev(Ev.ROWCUT, fx + k * cellW, row.y, c, 0);
            float bx = blastX, by = blastY;
            blastX = fx + (k + 0.5f) * cellW;
            blastY = row.y + cellH / 2;
            for (int k2 = 0; k2 < COLS; k2++) {
                if (g.layer != lay) break;
                Cell c2 = row.c[k2];
                if (c2 != null) damage(row, k2, c2.hp + 1);
            }
            blastX = bx; blastY = by;
        } else if (c.kind == PIN) {
            // 압정: 터지며 주변 3×3이 바깥으로 뜯겨 나감
            ev(Ev.PIN, fx + k * cellW, row.y, c, 0);
            float bx = blastX, by = blastY;
            blastX = fx + (k + 0.5f) * cellW;
            blastY = row.y + cellH / 2;
            spread(ri, k, 1, true, 0, lay);
            blastX = bx; blastY = by;
        }
        return true;
    }

    private void spread(int ri, int k, int rad, boolean diag, double share, int lay) {
        if (ri < 0) return;
        for (int dr = -rad; dr <= rad; dr++) for (int dk = -rad; dk <= rad; dk++) {
            if (dr == 0 && dk == 0) continue;
            if (!diag && dr != 0 && dk != 0) continue;
            int r2 = ri + dr, k2 = k + dk;
            if (g.layer != lay) return; // 번지다가 겹이 벗겨졌으면 새 겹은 건드리지 않음
            if (r2 < 0 || r2 >= rows.size() || k2 < 0 || k2 >= COLS) continue;
            Row row = rows.get(r2);
            Cell c = row.c[k2];
            if (c == null) continue;
            damage(row, k2, share > 0 ? c.max * share : c.hp + 1);
        }
    }

    /** 겹 다 벗김: 남은 칸이 한 장으로 뜯겨 나가고 다음 겹 벽지가 위에서 새로 내려온다 */
    void peelLayer() {
        for (Row r : rows) for (int k = 0; k < COLS; k++) {
            Cell c = r.c[k];
            if (c == null) continue;
            ev(Ev.TEAR, fx + k * cellW, r.y, c, 0);
            r.c[k] = null;
        }
        Ev e = ev(Ev.LAYER, fx, fy, null, 0);
        e.layer = g.layer;
        g.nextLayer();
        rows.clear();
        seeps.clear();
        storm = 0;
        if (Bricks.isBoss(g.layer)) {
            g.bossHp = -1;
            spawnBoss(true);
            drop = 0;
            descendT = 0;
            Ev in = ev(Ev.BOSS_IN, fx, fy, null, 0);
            in.layer = g.layer;
            return;
        }
        // 새 겹 첫 판이 띠 위에서 스르륵 내려옴
        layBoard(true);
    }

    private Ev ev(int type, float x, float y, Cell c, double v) {
        Ev e = new Ev();
        e.type = type;
        e.x = x; e.y = y; e.w = cellW; e.h = cellH;
        if (c != null) { e.kind = c.kind; e.seed = c.seed; e.layer = c.layer; }
        e.value = v;
        if (hitter != null) e.ball = hitter.shard ? Bricks.STAR : hitter.kind;
        if (type == Ev.TEAR && !Float.isNaN(blastX)) { e.ox = blastX; e.oy = blastY; }
        if (events.size() < 200) events.add(e);
        return e;
    }

    // ── 톡 ──
    /** 칸을 톡 → 작은 피해, 빈 곳을 톡 → 종이배에서 그쪽으로 공 하나 더(잠깐) */
    int tap(float x, float y) {
        if (x < fx || x > fx + fw || y < fy - cellH || y > fy + fh) return TAP_NONE;
        combo = t - lastTapAt < 1.2 ? combo + 1 : 1;
        lastTapAt = t;
        if (boss != null && x >= boss.x - boss.w / 2 && x <= boss.x + boss.w / 2 && y >= boss.y && y <= boss.y + boss.h) {
            damageBoss(g.power() * g.enhPower() * 0.6 * (1 + Math.min(10, combo) * 0.1), x, y);
            return TAP_HIT;
        }
        int k = (int) ((x - fx) / cellW);
        for (Row r : rows) {
            if (y >= r.y && y < r.y + cellH && k >= 0 && k < COLS && r.c[k] != null) {
                damage(r, k, g.power() * g.enhPower() * 0.6 * (1 + Math.min(10, combo) * 0.1));
                return TAP_HIT;
            }
        }
        int tapBalls = 0;
        for (Ball b : balls) if (b.tap) tapBalls++;
        if (tapBalls >= MAX_TAP_BALLS) {
            for (int i = 0; i < balls.size(); i++) if (balls.get(i).tap) { balls.remove(i); break; }
        }
        float sx = boatX, sy = boatY - ballR * 2;
        float ang = (float) Math.atan2(x - sx, sy - y);
        ang = Math.max(-1.2f, Math.min(1.2f, ang));
        balls.add(launch(sx, sy, ang, true));
        return TAP_SHOT;
    }

    int cellsAlive() {
        int n = 0;
        for (Row r : rows) for (Cell c : r.c) if (c != null) n++;
        return n;
    }
}
