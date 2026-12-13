package com.jh.reef;

import org.junit.Test;

import java.io.File;
import java.io.FileWriter;
import java.util.Random;

import static org.junit.Assert.*;

/** 규칙 테스트 + 밸런스 시뮬(build/sim.txt). */
public class ReefTest {

    @Test
    public void tapBuyWakeMove() {
        Reef r = new Reef();
        assertEquals(1.0, r.tap(), 1e-9);
        assertFalse("물빛 모자라면 못 삼", r.buy(0));
        r.glow = 1000;
        assertTrue(r.buy(0));
        assertTrue(r.seen[0]);
        assertTrue(r.rate() > 0);
        assertFalse("깊은 잠 단계에선 4번째 물고기 잠김", r.canBuy(3));
        for (int i = 0; i < Reef.MAX_COPY - 1; i++) assertTrue(r.buy(0));
        assertFalse("같은 물고기는 3마리까지", r.buy(0));
        r.glow = 1e9;
        while (!r.awake()) assertTrue(r.wake());
        assertTrue(r.canBuy(8));
        assertTrue(r.canMove());
        assertTrue(r.buyDecor(0));
        assertTrue(r.move());
        assertEquals(1, r.sea);
        assertEquals(0, r.fishCount());
        assertEquals(Reef.fishCost(Reef.PER_SEA, 0) * 3, r.glow, 1e-9);
        assertTrue("도감·꾸미기는 남음", r.seen[0] && r.decor[0]);
        assertEquals(1.3, r.bonus(), 1e-9);
        assertFalse("다른 바다 물고기는 못 삼", r.canBuy(0));
    }

    @Test
    public void saveLoadRoundTrip() {
        Reef r = new Reef();
        r.glow = 123.5; r.glowTotal = 999; r.sea = 1; r.stage = 3; r.moved = 1; r.lastSeen = 42; r.nextVisit = 77; r.taps = 9;
        r.fish[10] = 2; r.seen[3] = true; r.friend[0] = true; r.decor[2] = true;
        Reef b = Reef.load(r.save());
        assertEquals(r.save(), b.save());
        assertNotNull(Reef.load("garbage;;f=1,x"));
    }

    @Test
    public void offlineHalfCappedAndVisitor() {
        Reef r = new Reef();
        r.fish[0] = 1;
        long t = 1_000_000_000L;
        assertNull(r.catchUp(t));
        assertTrue(r.nextVisit > t);
        double rate = r.rate();
        String s = r.catchUp(t + 20 * 3600_000L);
        assertNotNull(s);
        assertEquals(rate * 8 * 3600 * 0.5, r.glow, 1e-6);
        assertTrue(r.visitorDue(t + 20 * 3600_000L));
        double g = r.befriend(t + 20 * 3600_000L);
        assertTrue(g >= 50);
        assertTrue(r.friend[0]);
        assertEquals(1.05, r.bonus(), 1e-9);
    }

    @Test
    public void fmt() {
        assertEquals("999", Reef.fmt(999));
        assertEquals("1.2천", Reef.fmt(1234));
        assertEquals("3.5만", Reef.fmt(35_000));
        assertEquals("120만", Reef.fmt(1_200_000));
        assertEquals("2억", Reef.fmt(2e8));
    }

    /**
     * 밸런스 시뮬. 보통 사람: 첫날 처음 10분은 열심히(초당 3톡), 그다음엔 깨어 있는 16시간 동안 2시간마다 1분 들여다보며(초당 2톡) 사고 깨움.
     * 자는 8시간은 오프라인 정산. 사는 법: 단계 비용의 40% 이하이고 '비용 ÷ 수입'이 가장 좋은 물고기부터, 깨우기가 되면 먼저.
     */
    @Test
    public void balanceSim() throws Exception {
        StringBuilder out = new StringBuilder("잠든 거북 바다 밸런스 시뮬 (보통 사람 모델)\n");
        Reef r = new Reef();
        r.rnd = new Random(1);
        long t = 0; // ms
        long dayStart = 0;
        int lastSea = 0, lastStage = 0;
        out.append(String.format("%-14s %-10s %s%n", "시점", "누적", "일"));
        while (t < 14L * 24 * 3600_000 && !(r.sea == Reef.SEAS - 1 && r.awake())) {
            long dayT = (t - dayStart);
            boolean firstBurst = t < 10 * 60_000;
            boolean awakeHours = dayT < 16 * 3600_000L;
            if (firstBurst) {
                // 1초씩: 3톡 + 수입, 매초 사기
                for (int k = 0; k < 3; k++) r.tap();
                r.step(1);
                shop(r);
                t += 1000;
            } else if (awakeHours) {
                // 2시간 쉬다가 와서 1분
                r.lastSeen = t;
                t += 2 * 3600_000L;
                r.catchUp(t);
                if (r.visitorDue(t) && r.rnd.nextDouble() < 0.6) r.befriend(t);
                for (int s = 0; s < 60; s++) { r.tap(); r.tap(); r.step(1); shop(r); t += 1000; }
            } else {
                r.lastSeen = t;
                t = dayStart + 24 * 3600_000L;
                dayStart = t;
                r.catchUp(t);
            }
            while (lastSea != r.sea || lastStage != r.stage) {
                if (lastSea != r.sea) { lastSea = r.sea; lastStage = 0; out.append(String.format("%-14s %-10s 새 바다: %s%n", "", when(t), Reef.SEA_NAME[r.sea])); continue; }
                lastStage++;
                out.append(String.format("%-14s %-10s %s 거북 %s (물고기 %d마리, 초당 %s)%n", Reef.SEA_NAME[r.sea], when(t), "", Reef.STAGE_NAME[lastStage], r.fishCount(), Reef.fmt(r.rate())));
            }
            if (r.canMove()) r.move();
        }
        out.append("끝: ").append(when(t)).append(", 도감 ").append(r.seenCount()).append("/").append(Reef.SPECIES + Reef.SEAS).append('\n');
        File f = new File("build/sim.txt");
        f.getParentFile().mkdirs();
        try (FileWriter w = new FileWriter(f)) { w.write(out.toString()); }
        System.out.println(out);
    }

    private static void shop(Reef r) {
        boolean again = true;
        while (again) {
            again = false;
            if (!r.awake() && r.glow >= r.nextStageCost()) { r.wake(); again = true; continue; }
            int best = -1;
            double bestScore = 1e300;
            long cap = r.awake() ? Long.MAX_VALUE : (long) (r.nextStageCost() * 0.4);
            for (int i = 0; i < Reef.SPECIES; i++) {
                if (!r.canBuy(i)) continue;
                long c = r.priceOf(i);
                if (c > cap || c > r.glow) continue;
                double score = c / Reef.fishRate(i);
                if (score < bestScore) { bestScore = score; best = i; }
            }
            if (best >= 0) { r.buy(best); again = true; }
            for (int i = 0; i < Reef.DECORS; i++) if (r.canDecor(i) && r.glow > r.decorPrice(i) * 6) r.buyDecor(i);
        }
    }

    private static String when(long t) {
        long m = t / 60_000;
        if (m < 60) return m + "분";
        long h = m / 60;
        if (h < 24) return h + "시간 " + (m % 60) + "분";
        return (h / 24) + "일 " + (h % 24) + "시간";
    }

    @Test
    public void tapCombo() {
        Reef r = new Reef();
        long t = 5_000_000L;
        double base = r.tapValue();
        assertEquals(base, r.tap(t), 1e-9);
        assertEquals(1, r.combo);
        assertEquals(base * 1.05, r.tap(t + 500), 1e-9);
        assertEquals(2, r.combo);
        assertEquals("1.2초 넘으면 끊김", base, r.tap(t + 500 + Reef.COMBO_GAP_MS + 1), 1e-9);
        assertEquals(1, r.combo);
        long now = t + 10_000;
        double v = 0;
        for (int k = 1; k <= Reef.COMBO_SHOWER; k++) v = r.tap(now += 400);
        assertEquals(Reef.COMBO_SHOWER, r.combo);
        assertEquals("10콤보: 배수 + 톡 5번 덤", base * Reef.comboMul(10) + base * 5, v, 1e-9);
        assertEquals(2.0, Reef.comboMul(500), 1e-9);
        assertEquals(0, r.comboAt(now + Reef.COMBO_GAP_MS + 1));
        assertFalse("콤보는 저장하지 않음", r.save().contains("combo"));
    }

    @Test
    public void synthSounds() {
        short[] d = ReefSound.drop(760);
        assertEquals((int) (ReefSound.RATE * 0.2), d.length);
        int peak = 0;
        for (short x : d) peak = Math.max(peak, Math.abs(x));
        assertTrue(peak > 20000 && peak <= 32767);
        assertTrue("끝은 거의 조용", Math.abs(d[d.length - 1]) < 800);
        assertEquals((int) (ReefSound.RATE * 0.32), ReefSound.tap(760, 2).length);
        short[] sea = ReefSound.sea(12);
        assertEquals(ReefSound.RATE * 12, sea.length);
        assertTrue("고리 이음매가 튀지 않음", Math.abs(sea[0] - sea[sea.length - 1]) < 3000);
        byte[] w = ReefSound.wav(d);
        assertEquals(44 + d.length * 2, w.length);
        assertEquals('R', w[0]);
        assertTrue(ReefSound.comboRate(1) < ReefSound.comboRate(5));
        for (int c = 1; c < 60; c++) assertTrue(ReefSound.comboRate(c) >= 0.5f && ReefSound.comboRate(c) <= 2f);
    }
}
