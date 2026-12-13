package com.jh.bricks;

import org.junit.Test;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.Locale;

import static org.junit.Assert.*;

/**
 * 밸런스 시뮬: 배경화면이 계속 보인다고 치고(25fps), 30초마다 앱을 열어 가장 싼 강화를 산다(욕심쟁이 상한선).
 * 겹마다 걸린 시간과 낙서 대장 싸움 시간을 build/sim.txt에 적고, 대장 싸움이 너무 짧거나 길지 않은지 본다.
 */
public class BalanceSim {
    static final double DT = 0.04;

    static final class Result {
        final StringBuilder log = new StringBuilder();
        double[] bossFight = new double[8];
        int bosses;
        int layer;
        /** 첫 1시간: 찢은 칸 수, 번 껍질 */
        long tears;
        double earned;
    }

    static Result run(double minutes, double buyEverySec) {
        Bricks g = new Bricks();
        Board b = new Board(g, 7);
        b.size(18, 351, 504, 374);
        Result res = new Result();
        double t = 0, nextBuy = buyEverySec, layerStart = 0, bossStart = -1;
        int lastLayer = 0;
        while (t < minutes * 60) {
            b.syncBalls();
            b.step(DT);
            t += DT;
            for (Board.Ev e : b.events) {
                if (t <= 3600 && e.type == Board.Ev.TEAR && e.value > 0) { res.tears++; res.earned += e.value; }
                if (e.type == Board.Ev.BOSS_IN) bossStart = t;
                if (e.type == Board.Ev.BOSS_DOWN && bossStart >= 0 && res.bosses < res.bossFight.length) {
                    res.bossFight[res.bosses++] = t - bossStart;
                    bossStart = -1;
                }
            }
            b.events.clear();
            if (g.layer != lastLayer) {
                res.log.append(String.format(Locale.US, "%6.1f분  %2d겹 끝  (%4.0f초)  공%d 힘%d 속%d 강화%d/%d 종류%s 껍질 %s%n",
                        t / 60, lastLayer + 1, t - layerStart, g.balls(), g.powLvl, g.spdLvl, g.ballEnh, g.boatEnh,
                        Integer.toBinaryString(g.kinds), Bricks.fmt(g.scraps)));
                lastLayer = g.layer;
                layerStart = t;
            }
            if (t >= nextBuy) {
                nextBuy += buyEverySec;
                buyAll(g);
            }
        }
        res.layer = g.layer;
        return res;
    }

    /** 살 수 있는 것 중 가장 싼 것부터 계속 */
    static void buyAll(Bricks g) {
        for (int guard = 0; guard < 200; guard++) {
            long best = Long.MAX_VALUE;
            int pick = -1;
            long[] cost = {g.ballCost(), g.powCost(), g.spdCost(), g.enhCost(0), g.enhCost(1),
                    !g.hasKind(1) && g.kindOpen(1) ? Bricks.kindCost(1) : -1,
                    !g.hasKind(2) && g.kindOpen(2) ? Bricks.kindCost(2) : -1,
                    !g.hasKind(3) && g.kindOpen(3) ? Bricks.kindCost(3) : -1};
            for (int i = 0; i < cost.length; i++) if (cost[i] >= 0 && cost[i] < best) { best = cost[i]; pick = i; }
            if (pick < 0 || g.scraps < best) return;
            if (pick < 3) g.buy(pick);
            else if (pick < 5) g.enhance(pick - 3);
            else g.unlock(pick - 4);
        }
    }

    @Test
    public void simulate() throws IOException {
        Result r = run(150, 30);
        StringBuilder out = new StringBuilder(r.log);
        out.append(String.format(Locale.US, "첫 1시간: 찢은 칸 %d개(분당 %.0f), 칸으로 번 껍질 %s%n", r.tears, r.tears / 60.0, Bricks.fmt(r.earned)));
        out.append("낙서 대장 싸움(초):");
        for (int i = 0; i < r.bosses; i++) out.append(String.format(Locale.US, " %.0f", r.bossFight[i]));
        out.append('\n');
        File f = new File("build/sim.txt");
        f.getParentFile().mkdirs();
        try (FileWriter w = new FileWriter(f)) { w.write(out.toString()); }
        assertTrue("2시간 반이면 첫 대장은 넘김", r.bosses >= 1);
        for (int i = 0; i < r.bosses; i++) {
            assertTrue("대장 싸움이 너무 짧음 " + r.bossFight[i], r.bossFight[i] > 20);
            assertTrue("대장 싸움이 너무 김 " + r.bossFight[i], r.bossFight[i] < 240);
        }
    }
}
