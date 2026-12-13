package com.jh.garden;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.TreeSet;

/**
 * 종이 정원 규칙과 진행(순수 자바).
 *  - 꽃밭 칸은 처음 SLOTS개, 꽃잎으로 MAX_SLOTS개까지 늘린다(SLOT_COST). 꽃은 씨앗→싹→봉오리→핌(grow 0→1)으로 저절로 자란다(보일 때 약 GROW_MIN분에 한 송이)
 *  - 빈 곳 톡 = 물 주기: 자라는 꽃이 조금씩 더 자라고 콤보가 오른다. 콤보 COMBO_RELEASE마다 '꽃비'(전부 크게 자람)
 *  - 활짝 핀 꽃은 꽃잎(재화)을 모으고, BLOOM_STAY초 뒤 씨앗을 남긴다: 이웃 꽃과 섞인 새 품종(교배) 씨앗이 그 칸에 심긴다
 *  - 처음 본 품종은 도감(book)에 남는다
 *  - 꺼져 있던 시간은 켤 때 절반 속도로 최대 8시간 정산
 * 꽃 모양은 전부 유전자(Gene) 숫자 하나에서 나온다(그림 파일 없음, 품종 수백 가지).
 */
public final class Garden {
    public static final int SLOTS = 5, MAX_SLOTS = 8, COMBO_RELEASE = 12;
    /** 6칸·7칸·8칸째 값(꽃잎) */
    public static final int[] SLOT_COST = {1500, 5000, 15000};
    static final double COMBO_GAP = 1.6, OFFLINE_RATE = 0.5, OFFLINE_MAX_H = 8;
    /** 보일 때 씨앗에서 활짝까지 걸리는 분 */
    static final double GROW_MIN = 12;
    static final double WATER = 0.012, WATER_COMBO = 0.0015, SHOWER = 0.22;
    /** 활짝 핀 뒤 씨앗을 남기기까지(초), 핀 꽃 하나가 초마다 모으는 꽃잎, 씨앗 남길 때 꽃잎 */
    static final double BLOOM_STAY = 180, PETAL_RATE = 0.25, SEED_PETALS = 30;
    /** 씨앗 고르기(핀 꽃 두 송이를 골라 교배) 값(꽃잎) */
    public static final int CROSS_COST = 200;
    /** 비 오는 날(겨울엔 함박눈) 꽃이 자라는 빠르기 배수 */
    public static final double RAIN_BOOST = 1.5;
    /** 꾸미기: 울타리·화분 이름과 값(0번은 '없음', 공짜) */
    public static final String[] FENCES = {"없음", "나무 울타리", "하얀 울타리", "꽃 넝쿨 울타리"};
    public static final int[] FENCE_COST = {0, 300, 800, 2000};
    public static final String[] POTS = {"없음", "토분", "줄무늬 화분", "하트 화분"};
    public static final int[] POT_COST = {0, 400, 1200, 3000};

    /** 꽃 유전자: 숫자 하나에 꽃잎 수·모양·색·가운데 색·무늬·크기·키·잎 */
    public static final class Gene {
        public static final String[] SHAPES = {"동글", "별", "하트", "프릴"};
        public static final String[] COLORS = {"분홍", "살구", "노랑", "연두", "하늘", "보라", "다홍", "하양", "복숭아", "라일락", "민트", "버터"};
        public static final String[] PATTERNS = {"", "줄무늬 ", "점박이 ", "끝물든 "};
        public final int v;

        public Gene(int v) { this.v = v & 0x7FFFFFFF; }

        public int petals() { return 4 + (v & 7) % 6; }            // 4~9장
        public int shape() { return (v >> 3) & 3; }
        public int color() { return ((v >> 5) & 15) % COLORS.length; }
        public int center() { return (v >> 9) & 7; }
        public int pattern() { return (v >> 12) & 3; }
        public int size() { return (v >> 14) & 3; }                 // 0 작음 ~ 3 큼
        public int height() { return (v >> 16) & 3; }
        public boolean twoLeaves() { return ((v >> 18) & 1) == 1; }

        /** 도감에서 같은 품종으로 보는 값(꽃잎 수·모양·색·무늬). 꽃잎 수가 같으면 같은 값이 되게 맞춘다 */
        public int kind() { return normKind(v); }

        /** 도감 값 맞추기(예전 저장의 도감 값도 이걸로 고친다) */
        static int normKind(int v) { return ((v & 7) % 6) | (v & 0x3FF8 & ~(7 << 9)); }

        /** 도감 값으로 보기용 꽃 유전자(크기·키 보통, 잎 둘) */
        public static Gene ofKind(int kind) { return new Gene(kind | (2 << 14) | (1 << 16) | (1 << 18)); }

        public String name() {
            return PATTERNS[pattern()] + COLORS[color()] + " " + SHAPES[shape()] + "꽃";
        }

        static Gene random(Random g) { return new Gene(g.nextInt(1 << 19)); }

        /** 교배: 성질마다 부모 중 하나를 고르고, 가끔(MUT) 새 값으로 튄다 */
        static Gene cross(Gene a, Gene b, Random g) {
            int[][] fields = {{0, 3}, {3, 2}, {5, 4}, {9, 3}, {12, 2}, {14, 2}, {16, 2}, {18, 1}};
            int out = 0;
            for (int[] f : fields) {
                int mask = (1 << f[1]) - 1;
                int val = ((g.nextBoolean() ? a.v : b.v) >> f[0]) & mask;
                if (g.nextFloat() < 0.12f) val = g.nextInt(mask + 1);
                out |= val << f[0];
            }
            return new Gene(out);
        }
    }

    public static final class Flower {
        public Gene gene;
        /** 0 씨앗 · ~0.25 싹 · ~0.6 봉오리 · 1 활짝 */
        public double grow;
        /** 활짝 핀 뒤 지난 초 */
        public double age;

        Flower(Gene gene, double grow) { this.gene = gene; this.grow = grow; }

        public boolean full() { return grow >= 1; }
        public int stage() { return grow < 0.25 ? 0 : grow < 0.6 ? 1 : grow < 1 ? 2 : 3; }
    }

    /** 칸 MAX_SLOTS개를 늘 채워 두고, 앞의 open칸만 쓴다(그리는 쪽이 도중에 null을 만나지 않게) */
    public final Flower[] slots = new Flower[MAX_SLOTS];
    /** 지금 열린 칸 수(SLOTS~MAX_SLOTS) */
    public volatile int open = SLOTS;
    public final TreeSet<Integer> book = new TreeSet<>();
    public double petals;
    public long lastSeen;
    public int combo;
    double comboLeft;
    long seed = 1;
    private Random rnd = new Random(1);
    /** 이번 step에서 활짝 핀 칸·씨앗을 남긴 칸(장면 연출용, 저장 안 함) */
    public final List<Integer> bloomed = new ArrayList<>(), seeded = new ArrayList<>();
    /** 새로 심긴 칸(칸 늘리기·씨앗 고르기) 비트. 게임 화면이 켜고 장면이 새싹 연출 뒤 지운다 */
    public volatile int sproutMask;
    /** 지금 날씨가 주는 성장 배수(장면이 날씨에 맞춰 넣는다, 꺼진 시간 정산엔 안 씀) */
    public volatile double boost = 1;
    /** 꾸미기: 고른 울타리·화분 번호, 산 것 비트(울타리 k → 1<<k, 화분 k → 1<<(8+k)) */
    public int fence, pot, owned;

    public Garden() {
        Random g = new Random(20261213);
        for (int i = 0; i < MAX_SLOTS; i++) slots[i] = new Flower(Gene.random(g), i < SLOTS ? 0.15 + 0.15 * i : 0);
    }

    /** 초당 자라는 양 */
    static double growRate() { return 1.0 / (GROW_MIN * 60); }

    public int blooming() {
        int n = 0;
        for (int i = 0; i < open; i++) if (slots[i].full()) n++;
        return n;
    }

    /** 다음 칸 값(꽃잎). 다 열렸으면 -1 */
    public int nextSlotCost() { return open >= MAX_SLOTS ? -1 : SLOT_COST[open - SLOTS]; }

    /** 꽃잎으로 꽃밭 칸 하나 늘리기. 새 칸에는 끝 꽃과 첫 꽃을 섞은 씨앗이 심긴다 */
    public boolean buySlot() {
        int cost = nextSlotCost();
        if (cost < 0 || petals < cost) return false;
        petals -= cost;
        slots[open] = new Flower(Gene.cross(slots[open - 1].gene, slots[0].gene, rnd), 0);
        sproutMask |= 1 << open;
        open++;
        return true;
    }

    /** 씨앗 고르기를 할 수 있나: 서로 다른 활짝 핀 두 칸 + 꽃잎 */
    public boolean canCross(int a, int b) {
        return a != b && a >= 0 && b >= 0 && a < open && b < open && slots[a].full() && slots[b].full() && petals >= CROSS_COST;
    }

    /** 핀 꽃 a·b를 골라 섞은 씨앗을 a 칸에 심는다(a는 씨앗을 남기고 꽃잎 SEED_PETALS). 심은 씨앗 유전자, 못 하면 null */
    public Gene crossPick(int a, int b) {
        if (!canCross(a, b)) return null;
        petals -= CROSS_COST;
        Gene child = Gene.cross(slots[a].gene, slots[b].gene, rnd);
        slots[a] = new Flower(child, 0);
        petals += SEED_PETALS;
        sproutMask |= 1 << a;
        return child;
    }

    /** 꾸미기 산 것인지(kind 0 울타리 · 1 화분, 번호 0은 늘 있음) */
    public boolean owns(int kind, int k) { return k == 0 || (owned & (1 << (kind * 8 + k))) != 0; }

    /** 꾸미기 사기(없으면 사고) + 고르기. 꽃잎이 모자라면 false */
    public boolean deco(int kind, int k) {
        int[] cost = kind == 0 ? FENCE_COST : POT_COST;
        if (k < 0 || k >= cost.length) return false;
        if (!owns(kind, k)) {
            if (petals < cost[k]) return false;
            petals -= cost[k];
            owned |= 1 << (kind * 8 + k);
        }
        if (kind == 0) fence = k; else pot = k;
        return true;
    }

    /** 날마다 정해지는 날씨: 0 맑음 · 1 비(겨울엔 함박눈). 같은 날은 늘 같다(약 4일에 하루 비) */
    public static int weather(int year, int dayOfYear) {
        long x = year * 1000L + dayOfYear;
        x = (x ^ (x >>> 7)) * 0x9E3779B97F4A7C15L;
        x ^= x >>> 29;
        return Math.floorMod(x, 100) < 24 ? 1 : 0;
    }

    public void step(double dt) {
        bloomed.clear();
        seeded.clear();
        grow(dt, 1);
        if (combo > 0 && (comboLeft -= dt) <= 0) combo = 0;
    }

    private void grow(double dt, double speed) {
        for (int i = 0; i < open; i++) {
            Flower f = slots[i];
            if (!f.full()) {
                add(i, growRate() * dt * speed * (speed >= 1 ? boost : 1));
            } else {
                petals += PETAL_RATE * dt * speed;
                f.age += dt * speed;
                if (f.age >= BLOOM_STAY) reseed(i);
            }
        }
    }

    private void add(int i, double amt) {
        Flower f = slots[i];
        if (f.full()) return;
        f.grow = Math.min(1, f.grow + amt);
        if (f.full()) {
            f.age = 0;
            book.add(f.gene.kind());
            bloomed.add(i);
        }
    }

    /** 활짝 핀 꽃이 씨앗을 남긴다: 이웃(왼쪽·오른쪽 중 핀 꽃, 없으면 아무 이웃)과 섞인 새 품종을 그 칸에 심는다 */
    private void reseed(int i) {
        Flower f = slots[i];
        int n = open, l = (i + n - 1) % n, r = (i + 1) % n;
        Flower mate = slots[r].grow >= 0.6 ? slots[r] : slots[l].grow >= 0.6 ? slots[l] : slots[rnd.nextBoolean() ? l : r];
        slots[i] = new Flower(Gene.cross(f.gene, mate.gene, rnd), 0);
        petals += SEED_PETALS;
        seeded.add(i);
    }

    /** 빈 곳 톡 = 물 주기. 이번 콤보 수를 돌려준다(COMBO_RELEASE의 배수면 꽃비) */
    public int tap() {
        combo++;
        comboLeft = COMBO_GAP;
        double w = WATER + WATER_COMBO * Math.min(combo, 20);
        if (isRelease(combo)) w += SHOWER;
        for (int i = 0; i < open; i++) add(i, w);
        petals += 1;
        return combo;
    }

    public static boolean isRelease(int combo) { return combo > 0 && combo % COMBO_RELEASE == 0; }

    /** 밀린 시간 정산(절반 속도로 30초씩 흉내). 1분 넘게 꺼져 있었으면 요약 한 줄 */
    public String catchUp(long now) {
        if (lastSeen <= 0 || now <= lastSeen) { lastSeen = now; return null; }
        double sec = Math.min(OFFLINE_MAX_H * 3600, (now - lastSeen) / 1000.0);
        lastSeen = now;
        if (sec < 60) return null;
        double before = petals;
        int books = book.size(), seeds = 0, blooms = 0;
        for (double t = 0; t < sec; t += 30) {
            grow(Math.min(30, sec - t), OFFLINE_RATE);
            blooms += bloomed.size();
            seeds += seeded.size();
            bloomed.clear();
            seeded.clear();
        }
        StringBuilder s = new StringBuilder(hours(sec)).append(" 동안 ");
        if (blooms > 0) s.append("꽃 ").append(blooms).append("송이가 피고 ");
        s.append("꽃잎 ").append(fmt(petals - before)).append("장을 모았어요");
        if (book.size() > books) s.append(" · 새 품종 ").append(book.size() - books).append("종");
        return s.toString();
    }

    static String hours(double sec) {
        if (sec >= 3600) return String.format(Locale.US, "%.0f시간", Math.floor(sec / 3600));
        return String.format(Locale.US, "%.0f분", Math.floor(sec / 60));
    }

    public static String fmt(double v) {
        if (v >= 10000) return String.format(Locale.US, "%.1f만", v / 10000);
        return String.valueOf((long) Math.floor(v));
    }

    public String save() {
        StringBuilder s = new StringBuilder("v=1;petals=").append(petals).append(";seen=").append(lastSeen).append(";seed=").append(seed).append(";slots=");
        for (int i = 0; i < open; i++) {
            if (i > 0) s.append(',');
            s.append(slots[i].gene.v).append(':').append(slots[i].grow).append(':').append(slots[i].age);
        }
        s.append(";deco=").append(fence).append(':').append(pot).append(':').append(owned);
        s.append(";book=");
        boolean first = true;
        for (int k : book) {
            if (!first) s.append(',');
            s.append(k);
            first = false;
        }
        return s.toString();
    }

    public static Garden load(String s) {
        Garden g = new Garden();
        if (s == null) return g;
        for (String kv : s.split(";")) {
            int i = kv.indexOf('=');
            if (i <= 0) continue;
            String k = kv.substring(0, i), v = kv.substring(i + 1);
            try {
                switch (k) {
                    case "petals": g.petals = Double.parseDouble(v); break;
                    case "seen": g.lastSeen = Long.parseLong(v); break;
                    case "seed": g.seed = Long.parseLong(v); break;
                    case "slots": {
                        String[] fs = v.split(",");
                        g.open = Math.max(SLOTS, Math.min(MAX_SLOTS, fs.length));
                        for (int j = 0; j < Math.min(MAX_SLOTS, fs.length); j++) {
                            String[] a = fs[j].split(":");
                            Flower f = new Flower(new Gene(Integer.parseInt(a[0])), Double.parseDouble(a[1]));
                            f.age = a.length > 2 ? Double.parseDouble(a[2]) : 0;
                            g.slots[j] = f;
                        }
                        break;
                    }
                    case "deco": {
                        String[] a = v.split(":");
                        g.owned = Integer.parseInt(a[2]);
                        g.fence = Math.max(0, Math.min(FENCES.length - 1, Integer.parseInt(a[0])));
                        g.pot = Math.max(0, Math.min(POTS.length - 1, Integer.parseInt(a[1])));
                        break;
                    }
                    case "book":
                        for (String b : v.split(",")) if (!b.isEmpty()) g.book.add(Gene.normKind(Integer.parseInt(b)));
                        break;
                    default: break;
                }
            } catch (RuntimeException ignored) { }
        }
        // 씨앗 난수는 저장마다 이어지게(같은 교배가 되풀이되지 않게)
        g.seed = g.seed * 6364136223846793005L + 1442695040888963407L;
        g.rnd = new Random(g.seed);
        return g;
    }
}
