package com.jh.ferry;

import org.junit.Test;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import static org.junit.Assert.*;

/** 규칙 단위 시험(안드로이드 없이): 저장 왕복·8시간 정산·유전자 다양성·콤보/순풍·쪽지 */
public class FerryTest {
    static Ferry run(Ferry g, double sec) {
        for (double t = 0; t < sec; t += 0.5) g.step(0.5);
        return g;
    }

    @Test
    public void saveLoadRoundTrip() {
        Ferry g = new Ferry();
        g.slotLv = 2;
        g.bridge = true;
        g.boxLv = 1;
        run(g, 1800);
        g.marks = 123.5;
        g.lastSeen = 42;
        g.noteBits = 0b1010_0000_0000_0000_0001;
        assertTrue("30분 보면 배가 강·항해에 있다", g.sailing() > 0);
        Ferry h = Ferry.load(g.save());
        assertEquals(g.save().replaceAll(";seed=[-0-9]+", ""), h.save().replaceAll(";seed=[-0-9]+", ""));
        assertEquals(123.5, h.marks, 1e-9);
        assertEquals(42, h.lastSeen);
        assertEquals(3, h.notes());
        assertEquals(4, h.slots());
        assertEquals(g.kinds(), h.kinds());
        assertNotNull(Ferry.load("망가진 글자;board=x:y;up=1"));
        assertEquals(Ferry.SLOT_START, Ferry.load("망가진 글자").board.size());
    }

    @Test
    public void foldLaunchVoyageHome() {
        Ferry g = new Ferry();
        g.board.clear();
        Ferry.Boat b = new Ferry.Boat(Ferry.Gene.of(0, 1, 0, 0, 0, Ferry.Gene.SMALL));
        b.fold = 0.999;
        g.board.add(b);
        g.step(1);
        assertEquals("다 접히면 강으로", 1, g.river.size());
        assertEquals(Ferry.SLOT_START, g.board.size());
        assertEquals(1, g.kinds());
        run(g, Ferry.CROSS_SEC * 1.25);
        assertTrue("강을 건너면 항해", g.voyage.contains(b));
        run(g, Ferry.VOYAGE[0] + Ferry.RETURN_SEC + 5);
        assertTrue("작은 배는 15분 뒤 돌아온다", g.homecomings >= 1);
        assertTrue(g.marks >= 3);
    }

    @Test
    public void riverAndSailCaps() {
        Ferry g = new Ferry();
        g.slotLv = 4;
        for (int i = 0; i < 40; i++) {
            run(g, 60);
            assertTrue("강에 나가는 배 5척 이하", g.river.size() <= Ferry.RIVER_MAX);
            assertTrue("동시 항해 12척 이하", g.sailing() <= Ferry.SAIL_MAX);
            assertTrue(g.board.size() <= g.slots());
        }
    }

    @Test
    public void comboAndTailwind() {
        Ferry g = new Ferry();
        g.board.get(0).fold = 1;
        g.board.get(1).fold = 1;
        Ferry.Boat v = new Ferry.Boat(Ferry.Gene.of(0, 0, 0, 0, 0, Ferry.Gene.NORMAL));
        v.left = 1000;
        g.voyage.add(v);
        for (int i = 1; i < Ferry.COMBO_RELEASE; i++) assertEquals(i, g.tap(0.5, 1, 0.2));
        assertEquals(1000, v.left, 1e-9);
        assertEquals(Ferry.COMBO_RELEASE, g.tap(0.5, 1, 0.2));
        assertTrue(Ferry.isRelease(g.combo));
        assertEquals("순풍이면 항해 남은 시간 2분 줄임", 880, v.left, 1e-9);
        assertEquals("다 접힌 배 즉시 출항", 2, g.river.size());
        assertTrue(g.wind > 0);
        g.step(Ferry.COMBO_GAP + 0.1);
        assertEquals("콤보는 쉬면 끊긴다", 0, g.combo);
    }

    @Test
    public void blowBoostsNearBoats() {
        Ferry g = new Ferry();
        g.board.clear();
        Ferry.Boat a = new Ferry.Boat(new Ferry.Gene(0)), b = new Ferry.Boat(new Ferry.Gene(0));
        a.x = 0.5; b.x = 0.9;
        g.river.add(a);
        g.river.add(b);
        g.tap(0.52, 0, 0.15);
        assertTrue(a.boost > 0);
        assertEquals(0, b.boost, 0);
        double ax = a.x, bx = b.x;
        g.step(1);
        assertEquals("입김 받은 배는 두 배 빠르게", 2 * (bx - b.x), ax - a.x, 1e-9);
    }

    @Test
    public void catchUpIsCappedAndHalf() {
        Ferry g = new Ferry();
        g.lastSeen = 1_000;
        String s = g.catchUp(1_000 + 20L * 3600 * 1000);
        assertNotNull(s);
        assertTrue(s, s.startsWith("8시간 동안"));
        long h8 = g.homecomings;
        assertTrue("8시간이면 배가 돌아온다: " + s, h8 > 0);
        // 절반 속도: 같은 8시간을 보이는 채로 돌리면 더 많이 돌아온다
        Ferry v = new Ferry();
        for (double t = 0; t < 8 * 3600; t += 2) v.step(2);
        assertTrue("꺼진 동안은 덜 돌아온다 " + h8 + " < " + v.homecomings, h8 < v.homecomings);
        // 8시간 상한: 20시간과 8시간이 같다
        Ferry e = new Ferry();
        e.lastSeen = 1_000;
        e.catchUp(1_000 + 8L * 3600 * 1000);
        assertEquals(e.homecomings, h8);
        assertNull("1분 안이면 요약 없음", g.catchUp(g.lastSeen + 30_000));
    }

    @Test
    public void geneVariety() {
        Ferry g = new Ferry();
        Set<Integer> start = new HashSet<>();
        for (int i = 0; i < 2000; i++) start.add(g.newGene().kind());
        // 처음: 뱃머리 2 × 돛 2(없음·삼각) × 무늬 1 × 색 4 = 16종
        assertEquals(16, start.size());
        for (int i = 0; i < 2000; i++) {
            Ferry.Gene x = g.newGene();
            assertNotEquals("돌다리 전엔 큰 배 없음", Ferry.Gene.BIG, x.size());
            assertEquals("깃발대 전엔 깃발 없음", 0, x.flag());
            assertNotEquals("학 날개는 레시피로만", 4, x.sail());
        }
        g.bridge = g.flagpole = true;
        g.boxLv = 3;
        g.noteBits = (1 << 12) - 1;
        Set<Integer> all = new HashSet<>();
        Set<String> names = new HashSet<>();
        boolean big = false;
        for (int i = 0; i < 20000; i++) {
            Ferry.Gene x = g.newGene();
            all.add(x.kind());
            names.add(x.name());
            big |= x.size() == Ferry.Gene.BIG;
        }
        assertTrue("다 열면 수천 종: " + all.size(), all.size() > 3000);
        assertTrue(big);
        assertTrue(names.size() > 500);
        assertEquals("점무늬 하늘색 학 날개 배", Ferry.Gene.of(0, 4, 0, 2, 0, 1).name());
        assertEquals("큰 레몬색 삼각돛 배", Ferry.Gene.of(1, 1, 1, 0, 2, 2).name());
        // 아무 숫자나 넣어도 범위 안
        Random r = new Random(1);
        for (int i = 0; i < 5000; i++) {
            Ferry.Gene x = new Ferry.Gene(r.nextInt());
            assertTrue(x.sail() < 5 && x.pattern() < 6 && x.color() < 12 && x.size() < 3);
            assertEquals(x.kind(), new Ferry.Gene(x.kind() | x.size() << 14).kind());
        }
    }

    @Test
    public void notesSeeded() {
        Ferry g = new Ferry();
        g.noteBits = 0;
        int n = 0;
        for (int i = 0; i < 400; i++) {
            int k = g.drawNote();
            assertNotEquals("마지막 지도장이 쪽지는 셋을 다 받은 뒤", 23, k);
            if (k >= 20) n++;
        }
        assertTrue(n > 0);
        g.noteBits = ((1 << 24) - 1) & ~(1 << 23);
        assertEquals(23, g.drawNote());
        g.noteBits = (1 << 24) - 1;
        assertEquals(-1, g.drawNote());
        // 귀항 1000번이면 쪽지 약 8%
        Ferry h = new Ferry();
        for (int i = 0; i < 300; i++) {
            Ferry.Boat b = new Ferry.Boat(new Ferry.Gene(0));
            b.x = 0.19;
            h.back.add(b);
            h.step(1);
        }
        assertEquals(300, h.homecomings);
        assertTrue("쪽지 " + h.notes(), h.notes() >= 10 && h.notes() <= 40);
    }

    /** 쪽지 확률 시드 시험: 씨앗 200개로 귀항을 되풀이 → 8% 비율·같은 씨앗 같은 결과·마지막 쪽지 순서·다 모으는 귀항 수 */
    @Test
    public void noteOddsBySeed() {
        int seeds = 200;
        long tries = 0, hits = 0;
        int[] finish = new int[seeds];
        for (int sd = 0; sd < seeds; sd++) {
            Ferry g = new Ferry();
            g.reseed(1000 + sd);
            int homes = 0;
            while (g.notes() < Ferry.NOTE_COUNT && homes < 5000) {
                int before = g.notes();
                boolean lastLocked = !(g.hasNote(20) && g.hasNote(21) && g.hasNote(22));
                g.home(new Ferry.Boat(new Ferry.Gene(0)));
                homes++;
                tries++;
                if (g.notes() > before) hits++;
                if (lastLocked) assertFalse("23번은 20~22를 다 받은 뒤에만", g.hasNote(23));
            }
            assertEquals(Ferry.NOTE_COUNT, g.notes());
            finish[sd] = homes;
            // 같은 씨앗이면 같은 쪽지 순서
            Ferry h = new Ferry();
            h.reseed(1000 + sd);
            for (int i = 0; i < homes; i++) h.home(new Ferry.Boat(new Ferry.Gene(0)));
            assertEquals(g.noteBits, h.noteBits);
            assertEquals(g.marks, h.marks, 1e-9);
        }
        double rate = (double) hits / tries;
        java.util.Arrays.sort(finish);
        System.out.printf(java.util.Locale.US, "쪽지 확률 %.4f (귀항 %d번) · 24장 다 모으는 귀항 수: 10%% %d · 가운데 %d · 90%% %d · 하루 40척이면 가운데 %.1f일%n",
                rate, tries, finish[seeds / 10], finish[seeds / 2], finish[seeds * 9 / 10], finish[seeds / 2] / 40.0);
        assertEquals("쪽지 확률 8%", 0.08, rate, 0.006);
        assertTrue("가운데 약 300번", finish[seeds / 2] > 240 && finish[seeds / 2] < 360);
    }

    /** 접는 법 쪽지를 받기 전엔 그 성질이 절대 안 나오고, 받으면 나온다 */
    @Test
    public void recipesOpenTraits() {
        for (int r = 0; r < 12; r++) {
            int trait = Ferry.RECIPE[r][0], val = Ferry.RECIPE[r][1];
            Ferry g = new Ferry();
            g.reseed(77 + r);
            g.flagpole = true;
            int seen = 0;
            for (int i = 0; i < 600; i++) if (traitOf(g.newGene(), trait) == val) seen++;
            assertEquals(Ferry.NOTE_TITLES[r] + " 전엔 안 나옴", 0, seen);
            g.noteBits |= 1 << r;
            for (int i = 0; i < 600; i++) if (traitOf(g.newGene(), trait) == val) seen++;
            assertTrue(Ferry.NOTE_TITLES[r] + " 뒤엔 나옴", seen > 30);
            assertNotNull(Ferry.recipeOpens(r));
        }
        assertNull(Ferry.recipeOpens(12));
        Ferry g = new Ferry();
        int[][] o = g.openCounts();
        assertArrayEquals(new int[]{2, 2, 1, 1, 4, 2}, new int[]{o[0][0], o[1][0], o[2][0], o[3][0], o[4][0], o[5][0]});
        assertEquals(Ferry.NOTE_COUNT, Ferry.NOTE_BODY.length);
        assertEquals(Ferry.NOTE_COUNT, Ferry.NOTE_TITLES.length);
    }

    static int traitOf(Ferry.Gene x, int trait) {
        return trait == 0 ? x.bow() : trait == 1 ? x.sail() : trait == 2 ? x.flag() : x.pattern();
    }

    /** 시설을 사면 장면이 다시 그려지도록 모습 값이 바뀐다 */
    @Test
    public void lookChangesOnBuy() {
        Ferry g = new Ferry();
        g.marks = 5000;
        java.util.Set<Integer> looks = new java.util.HashSet<>();
        looks.add(g.look());
        for (int w : new int[]{Ferry.UP_SLOT, Ferry.UP_BRIDGE, Ferry.UP_FLAG, Ferry.UP_BOX, Ferry.UP_LIGHT}) {
            assertTrue(g.buy(w));
            assertTrue(looks.add(g.look()));
        }
    }

    @Test
    public void upgrades() {
        Ferry g = new Ferry();
        assertFalse(g.buy(Ferry.UP_SLOT));
        g.marks = 10000;
        for (int i = 0; i < 4; i++) assertTrue(g.buy(Ferry.UP_SLOT));
        assertFalse(g.buy(Ferry.UP_SLOT));
        assertEquals(Ferry.SLOT_MAX, g.slots());
        assertEquals(Ferry.SLOT_MAX, g.board.size());
        assertEquals(10000 - 30 - 80 - 200 - 500, g.marks, 1e-9);
        for (int i = 0; i < 3; i++) assertTrue(g.buy(Ferry.UP_BOX));
        assertEquals(12, g.colorsOpen());
        assertTrue(g.buy(Ferry.UP_LIGHT));
        assertFalse(g.buy(Ferry.UP_LIGHT));
    }

    /** 감각 확인: 하루 4번 5분씩 가볍게 보고 나머지는 꺼 둔 하루 → 귀항 30~50척쯤, 조각 10~15쯤(기획 4절) */
    @Test
    public void daySim() {
        for (int look : new int[]{5, 30}) {
            Ferry g = day(look);
            long pieces = g.homecomings / 10 + g.kinds() + 2L * g.notes();
            System.out.println(look + "분씩 4번: 귀항 " + g.homecomings + " · 일지 " + g.kinds() + " · 쪽지 " + g.notes() + " · 물결표 " + (long) g.marks + " · 조각(상한 전) " + pieces);
            if (look == 5) assertTrue("가볍게 보면 귀항 20~60척: " + g.homecomings, g.homecomings >= 20 && g.homecomings <= 60);
        }
    }

    static Ferry day(int lookMin) {
        Ferry g = new Ferry();
        long now = 1_000_000;
        g.lastSeen = now;
        StringBuilder out = new StringBuilder();
        for (int visit = 0; visit < 4; visit++) {
            now += 4L * 3600 * 1000;
            String s = g.catchUp(now);
            for (double t = 0; t < lookMin * 60; t += 1) g.step(1);
            now += lookMin * 60_000L;
            g.lastSeen = now;
            out.append(s).append('\n');
        }
        System.out.print(out);
        return g;
    }
}
