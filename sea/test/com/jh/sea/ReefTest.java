package com.jh.sea;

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
    public void feedBreedAndGrow() {
        Reef r = new Reef();
        r.fish[0] = 2;
        long t = 5_000_000L;
        for (int i = 0; i < Reef.BREED_FEED - 1; i++) assertEquals(-1, r.eat(0, t));
        assertEquals("사료를 다 먹으면 새끼", 0, r.eat(0, t));
        assertEquals(1, r.youngCount());
        assertEquals(0, r.fed);
        assertEquals(0f, r.growth(0, t), 1e-6);
        assertEquals(0.5f, r.growth(0, t + Reef.GROW_MS / 2), 1e-3);
        assertEquals("아직 덜 자람", 0, r.grow(t + Reef.GROW_MS - 1).length);
        // 저장·불러오기에도 새끼가 남음
        Reef b = Reef.load(r.save());
        assertEquals(1, b.youngCount());
        assertEquals(t, b.youngBorn.get(0)[0]);
        assertEquals(r.save(), b.save());
        // 꺼 둔 동안 자람: 켤 때 정산이 어른으로 옮김
        b.lastSeen = t;
        String s = b.catchUp(t + Reef.GROW_MS + 60_000);
        assertNotNull(s);
        assertTrue(s, s.contains("새끼 1마리가 다 자랐어요"));
        assertEquals(3, b.fish[0]);
        assertEquals(0, b.youngCount());
        assertFalse("낳은 물고기는 사서 늘리진 못함", b.canBuy(0));
    }

    @Test
    public void breedingIsCapped() {
        Reef r = new Reef();
        r.fish[0] = Reef.MAX_BRED;
        r.fish[1] = 1;
        long t = 1L;
        int born = -2;
        for (int i = 0; i < Reef.BREED_FEED; i++) born = r.eat(0, t);
        assertEquals("꽉 찬 종 대신 낳을 수 있는 다른 종", 1, born);
        // 새끼 상한
        r.fish[2] = 3; r.fish[3] = 3;
        for (int k = 0; k < 20; k++) for (int i = 0; i < Reef.BREED_FEED; i++) r.eat(2, t);
        assertTrue(r.youngCount() <= Reef.MAX_YOUNG);
        assertTrue(r.fishCount() + r.youngCount() <= Reef.FISH_CAP);
        for (int sp = 0; sp < Reef.SPECIES; sp++) assertTrue(r.fish[sp] + r.youngOf(sp) <= Reef.MAX_BRED);
        // 이사하면 새끼도 비움
        r.glow = 1e12;
        while (!r.awake()) r.wake();
        r.move();
        assertEquals(0, r.youngCount());
    }

    /** 색 유전자: 종은 엄마, 무늬·지느러미는 근처 다른 종 짝. 도감 칸·선물, 다 자라면 섞인 어른(mx), 저장·옛 저장·다리 {종} 호환 */
    @Test
    public void colorGenes() {
        Reef r = new Reef();
        r.rnd = new Random(1);
        r.fish[0] = 1; r.fish[3] = 1; r.fish[Reef.PER_SEA] = 1;   // 다른 바다 물고기는 짝이 못 됨
        long now = 1_000_000L;
        for (int i = 0; i < Reef.BREED_FEED; i++) r.eat(0, now, 3);
        assertEquals(1, r.youngCount());
        int[] y = r.youngSp.get(0);
        assertEquals("종은 엄마", 0, y[0]);
        assertEquals("짝은 근처 다른 종", 3, Reef.mateOf(y));
        assertTrue(r.mxs[Reef.mixSlot(0, 3)]);
        assertTrue("새 칸이면 물빛 선물", r.lastMixNew >= 1 && r.lastMixGift > 0 && r.glow >= r.lastMixGift);
        // 같은 칸은 두 번 선물하지 않음
        r.youngSp.clear(); r.youngBorn.clear(); r.rnd = new Random(1);
        for (int i = 0; i < Reef.BREED_FEED; i++) r.eat(0, now, 3);
        assertEquals(0, r.lastMixNew);
        // 다른 바다 짝·없는 짝 → 순종
        r.youngSp.clear(); r.youngBorn.clear();
        for (int i = 0; i < Reef.BREED_FEED; i++) r.eat(0, now, Reef.PER_SEA);
        assertEquals(0, Reef.mateOf(r.youngSp.get(0)));
        // 다 자라면 섞인 어른으로
        r.youngSp.clear(); r.youngBorn.clear();
        r.youngSp.add(new int[]{0, 3, 0}); r.youngBorn.add(new long[]{now});
        r.youngSp.add(new int[]{3}); r.youngBorn.add(new long[]{now});   // 다리가 만든 새끼 = 순종
        r.grow(now + Reef.GROW_MS);
        assertEquals(2, r.fish[0]);
        assertEquals(1, r.mx.size());
        assertEquals(1, r.mixOf(0));
        assertEquals("순종 새끼는 mx에 안 남음", 0, r.mixOf(3));
        assertEquals("fishCount는 섞여도 같은 셈(1+1+1+자란 2)", 5, r.fishCount());
        // 저장 왕복
        r.youngSp.add(new int[]{3, 0, 1}); r.youngBorn.add(new long[]{now + 5});
        r.youngSp.add(new int[]{0}); r.youngBorn.add(new long[]{now + 6});
        Reef b = Reef.load(r.save());
        assertEquals(r.save(), b.save());
        assertEquals(1, b.mx.size());
        assertTrue(Reef.rareOf(b.youngSp.get(0)));
        assertEquals(1, b.youngSp.get(1).length);
        assertEquals(r.mixSeen(), b.mixSeen());
        // 옛 저장(yg=종:시각)도 읽힘
        Reef old = Reef.load("v=1;f=2,0,0;yg=0:123,1:456");
        assertEquals(2, old.youngCount());
        assertEquals(0, Reef.mateOf(old.youngSp.get(0)));
        assertEquals(456, old.youngBorn.get(1)[0]);
        // 섞인 어른은 그 종 어른 수를 넘지 않음
        Reef bad = Reef.load("v=1;f=1;mx=0:3:0,0:4:0");
        assertEquals(1, bad.mx.size());
        // 이사하면 섞인 어른도 비움(도감은 남음)
        r.glow = 1e12; while (!r.awake()) r.wake();
        assertTrue(r.move());
        assertEquals(0, r.mx.size());
        assertTrue(r.mxs[Reef.mixSlot(0, 3)]);
    }

    /** v1 저장(바다마다 9종)을 v2(12종) 번호로 옮김: 물고기·도감·새끼·섞인 어른·섞인 색 도감 */
    @Test
    public void migrateV1Save() {
        StringBuilder f = new StringBuilder();
        for (int i = 0; i < 36; i++) { if (i > 0) f.append(','); f.append(i == 3 ? 2 : i == 8 ? 1 : i == 12 ? 3 : 0); }
        StringBuilder sn = new StringBuilder();
        for (int i = 0; i < 36; i++) sn.append(i == 3 || i == 8 || i == 12 ? '1' : '0');
        StringBuilder mxs = new StringBuilder();
        for (int i = 0; i < 36 * 9; i++) mxs.append(i == 3 * 9 + 8 ? '1' : '0');   // 옛 3번(민트비늘) × 옛 8번(무지개가시)
        Reef r = Reef.load("v=1;g=5;sea=0;f=" + f + ";sn=" + sn + ";yg=3:100:8:0;mx=3:8:0;mxs=" + mxs);
        int mint = 4, rainbow = 11, moss = Reef.PER_SEA + 4;   // 옛 3→4, 옛 8→11, 옛 12(바다1 3번)→바다1 4번
        assertEquals("민트비늘", Reef.NAME[mint]);
        assertEquals("무지개가시", Reef.NAME[rainbow]);
        assertEquals(2, r.fish[mint]);
        assertEquals(1, r.fish[rainbow]);
        assertEquals(3, r.fish[moss]);
        assertEquals(6, r.fishCount());
        assertTrue(r.seen[mint] && r.seen[rainbow] && r.seen[moss]);
        assertEquals(3, r.seenCount());
        assertEquals(mint, r.youngSp.get(0)[0]);
        assertEquals(rainbow, Reef.mateOf(r.youngSp.get(0)));
        assertEquals(rainbow, r.mx.get(0)[1]);
        assertTrue(r.mxs[Reef.mixSlot(mint, rainbow)]);
        assertEquals(1, r.mixSeen());
        assertTrue("다시 저장하면 v2", r.save().startsWith("v=2;"));
        assertEquals(r.save(), Reef.load(r.save()).save());
    }

    /** 같은 종 안의 희귀 개체: 들일 때 반짝·금박이 나오고, 수입이 2배·5배, 저장·도감에 남음 */
    @Test
    public void rareGrades() {
        Reef r = new Reef();
        r.rnd = new Random(5);
        int[] got = new int[3];
        for (int k = 0; k < 3000; k++) got[r.rollGrade()]++;
        assertEquals(Reef.SHINY_CHANCE, got[1] / 3000.0, 0.015);
        assertEquals(Reef.GOLD_CHANCE, got[2] / 3000.0, 0.008);
        // 금박이 나올 때까지 들이고 팔기를 흉내(들이기만 확인)
        Reef b = new Reef();
        b.glow = 1e9;
        b.rnd = new Random(0) { @Override public double nextDouble() { return 0.001; } };   // 늘 금박
        assertTrue(b.buy(0));
        assertEquals(2, b.lastGrade);
        assertEquals(1, b.gradeCount(0, 2));
        assertTrue(b.gradeSeen(0, 2));
        assertEquals("금박은 수입 5배", Reef.fishRate(0) * 5, b.rate(), 1e-9);
        Reef c = Reef.load(b.save());
        assertEquals(1, c.gradeCount(0, 2));
        assertTrue(c.gradeSeen(0, 2));
        assertEquals(b.rate(), c.rate(), 1e-9);
        // 새끼도 등급을 받고, 다 자라면 희귀 어른
        b.fed = Reef.BREED_FEED - 1;
        b.eat(0, 10);
        assertEquals(2, Reef.gradeOf(b.youngSp.get(0)));
        b.grow(10 + Reef.GROW_MS);
        assertEquals(2, b.gradeCount(0, 2));
        assertEquals(1, Reef.load("v=2;f=1;mx=0:0:0:1").gradeCount(0, 1));
    }

    /** 물감 번짐은 약 3% */
    @Test
    public void rareChance() {
        Reef r = new Reef();
        r.rnd = new Random(9);
        r.fish[0] = 1; r.fish[3] = 1;
        int rare = 0, n = 4000;
        for (int k = 0; k < n; k++) {
            r.youngSp.clear(); r.youngBorn.clear();
            r.fed = Reef.BREED_FEED - 1;
            r.eat(0, 1, 3);
            if (Reef.rareOf(r.youngSp.get(0))) rare++;
        }
        assertEquals(Reef.RARE_CHANCE, rare / (double) n, 0.012);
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
    public void synthSoundsWakppu() {
        // 5 매번 다름: 같은 세기의 변형 4개가 서로 다르고, 찢어지지 않음(0.98 안)
        for (int lv = 0; lv < ReefSound.TAP_LEVELS; lv++) {
            short[][] v = new short[ReefSound.TAP_VARIANTS][];
            for (int k = 0; k < v.length; k++) {
                v[k] = ReefSound.tap(ReefSound.levelStrength(lv), k);
                assertTrue(peak(v[k]) <= 32767 * 0.98 + 1 && peak(v[k]) > 20000);
            }
            for (int a = 0; a < v.length; a++) for (int b = a + 1; b < v.length; b++) assertFalse(java.util.Arrays.equals(v[a], v[b]));
        }
        // 4 힘에 비례: 세면 고역 알갱이 에너지가 더 큼(앞 100ms의 차분 에너지로 비교)
        assertTrue(hiEnergy(ReefSound.tap(1f, 0)) > hiEnergy(ReefSound.tap(0.35f, 0)));
        // 6 잘하면 맑아짐: 콤보 2마다 층, 최대 5
        assertEquals(0, ReefSound.layers(1));
        assertEquals(1, ReefSound.layers(2));
        assertEquals(5, ReefSound.layers(10));
        assertEquals(5, ReefSound.layers(99));
        assertEquals(1f, ReefSound.noteRate(2), 1e-6);
        assertTrue(ReefSound.noteRate(4) > ReefSound.noteRate(2));
        for (int c = 0; c < 80; c++) assertTrue(ReefSound.noteRate(c) >= 1f && ReefSound.noteRate(c) <= 2f);
        assertEquals(0.35f, ReefSound.strength(1), 1e-6);
        assertEquals(1f, ReefSound.strength(500), 1e-6);
        assertEquals(1, ReefSound.releaseGrade(10));
        assertEquals(3, ReefSound.releaseGrade(90));
        for (int g = 0; g < 4; g++) assertTrue(peak(ReefSound.release(g)) <= 32767 * 0.98 + 1);
        short[] sea = ReefSound.sea(8);
        assertEquals(ReefSound.RATE * 8, sea.length);
        assertTrue("고리 이음매가 튀지 않음", Math.abs(sea[0] - sea[sea.length - 1]) < 3000);
        byte[] w = ReefSound.wav(ReefSound.tick());
        assertEquals('R', w[0]);
    }

    private static int peak(short[] s) { int m = 0; for (short x : s) m = Math.max(m, Math.abs(x)); return m; }

    private static double hiEnergy(short[] s) {
        double e = 0;
        int n = Math.min(s.length, ReefSound.RATE / 10);
        for (int i = 1; i < n; i++) { double d = s[i] - s[i - 1]; e += d * d; }
        return e;
    }
}
