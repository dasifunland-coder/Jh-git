package com.jh.idlewarrior;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 거래소: 주운 장비를 게임 골드로 사고판다. 시세는 등급마다 오르내리고, 강화·각인이 붙을수록 비싸진다.
 * 현금·실제 결제와는 절대 이어지지 않는다 (국내 돈 버는 게임 금지). 오가는 것은 게임 골드뿐.
 *
 * 지금은 연습 모드(Practice): 가상 상인·가상 모험가가 물건을 올리고 사 간다.
 * 나중에 함께하기 서버(Firestore)에 붙일 때는 Market을 하나 더 만들어 market에 끼우면 된다.
 * 매물·구입·판매 확정은 반드시 서버(규칙·Cloud Functions)가 검증해야 한다 (FIREBASE.md 거래소 항목).
 */
final class Trade {
    private Trade() {}

    static final int BAG_MAX = 12, LIST_MAX = 4, SHOP_N = 6;
    /** 판매 수수료, 상인에게 바로 팔 때 받는 몫(시세 대비) */
    static final double FEE = 0.05, NPC_RATE = 0.5;
    /** 등급별 거래소 웃돈 (상인 매입가 대비). 희귀부터 거래할 맛이 난다 */
    static final double[] RAR_PREM = {1, 1.4, 2.6, 5, 10};
    /** 내 물건을 올릴 때 고르는 값 (시세 대비) */
    static final double[] ASK = {0.9, 1.0, 1.15, 1.3, 1.5};
    static final String[] ASK_NAME = {"급처 -10%", "시세대로", "+15%", "+30%", "+50%"};
    static final long MIN = 60_000L, HOUR = 60 * MIN, DAY = 24 * HOUR, SHOP_EVERY = 15 * MIN;

    // ---------- 물건 ----------

    /** 가방·매물 속 장비 하나. 강화 수치는 칸(부위)이 아니라 물건에 붙어 있다 */
    static final class Item {
        int slot, rar, lv, enh, ins;

        Item(int slot, int rar, int lv, int enh, int ins) { this.slot = slot; this.rar = rar; this.lv = Math.max(1, lv); this.enh = enh; this.ins = ins; }

        String enc() { return slot + "." + rar + "." + lv + "." + enh + "." + ins; }

        static Item dec(String s) {
            String[] p = s.split("\\.");
            if (p.length < 5) return null;
            try {
                return new Item(Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3]), Integer.parseInt(p[4]));
            } catch (NumberFormatException e) { return null; }
        }

        String name() { return Items.NAME[slot][rar][lv % 8]; }

        String title() { return (enh > 0 ? "+" + enh + " " : "") + name(); }

        String insText() {
            if (ins <= 0 || rar < GameState.RARE) return null;
            int type = ins / 100 - 1;
            return Lin.INS[type] + (type == 6 ? " -" : " +") + ins % 100 + (type == 2 ? "%p" : "%");
        }

        /** 상인이 사 가는 값 (원래 자동 판매 값) */
        double base() { return GameState.goldAt(lv) * 3 * GameState.RARITY_MULT[rar]; }
    }

    static double enhVal(int e) { return 1 + 0.15 * e + 0.25 * Math.pow(Math.max(0, e - GameState.SAFE_ENH), 2); }

    /** 지금 시세로 매긴 값 */
    static double fair(Item it, long now) {
        double insV = it.ins > 0 && it.rar >= GameState.RARE ? 1 + 0.02 * (it.ins % 100) : 1;
        return it.base() * RAR_PREM[it.rar] * enhVal(it.enh) * insV * index(it.rar, now) * slotNews(it.slot, now);
    }

    static double npcPrice(Item it, long now) { return Math.max(it.base(), fair(it, now) * NPC_RATE); }

    // ---------- 시세: 시간만으로 정해져서 저장 없이도 어제 시세를 다시 그릴 수 있다 ----------

    private static double hash(long a, long b) {
        long h = a * 0x9E3779B97F4A7C15L + b * 0xC2B2AE3D27D4EB4FL + 0x165667B19E3779F9L;
        h ^= h >>> 31; h *= 0xBF58476D1CE4E5B9L; h ^= h >>> 29;
        return ((h >>> 11) & ((1L << 52) - 1)) / (double) (1L << 52) * 2 - 1;   // -1..1
    }

    /** 등급 시세 지수 (1이 평소). 큰 물결 + 잔물결 + 시간마다 흔들림 */
    static double index(int rar, long now) {
        double h = GameState.localMs(now) / (double) HOUR;
        long hi = (long) Math.floor(h);
        double f = h - hi, k = f * f * (3 - 2 * f);
        double n = hash(rar + 7, hi) * (1 - k) + hash(rar + 7, hi + 1) * k;
        double amp = 0.10 + 0.04 * rar;   // 비싼 등급일수록 출렁인다
        double v = amp * 1.6 * Math.sin(2 * Math.PI * h / (41 + 13 * rar) + rar * 1.7)
                + amp * 0.8 * Math.sin(2 * Math.PI * h / (11 + 3 * rar) + rar)
                + amp * 0.6 * n;
        return Math.exp(v);
    }

    /** 오늘의 소식: 하루에 한 부위가 품귀(비쌈) 또는 넘침(쌈) */
    static int newsSlot(long now) { return (int) Math.floorMod((long) (hash(3, day(now)) * 1000), 3L); }
    static boolean newsUp(long now) { return hash(5, day(now)) > -0.2; }

    static double slotNews(int slot, long now) { return slot != newsSlot(now) ? 1 : newsUp(now) ? 1.25 : 0.82; }

    static String news(long now) {
        String[] what = {"무기", "방어구", "장신구"};
        String[] up = {"성주 공성을 앞두고 " + what[0] + "가 품귀예요", "필드 보스 원정대가 " + what[1] + "를 쓸어 갔어요", "귀족들 사이에 " + what[2] + "가 유행이에요"};
        String[] dn = {"대장간이 쉬지 않고 " + what[0] + "를 찍어 냈어요", "던전에서 " + what[1] + "가 쏟아졌어요", "가짜 " + what[2] + "가 돌아 값이 내려갔어요"};
        int s = newsSlot(now);
        return (newsUp(now) ? "📈 " + up[s] + " (" + what[s] + " 시세 +25%)" : "📉 " + dn[s] + " (" + what[s] + " 시세 -18%)");
    }

    static long day(long now) { return Math.floorDiv(GameState.localMs(now), DAY); }

    /** 최근 hours시간 시세 (그래프용, 1시간 간격) */
    static float[] history(int rar, long now, int hours) {
        float[] v = new float[hours + 1];
        for (int i = 0; i <= hours; i++) v[i] = (float) index(rar, now - (hours - i) * HOUR);
        return v;
    }

    /** 24시간 전보다 몇 % 올랐는지 */
    static double change(int rar, long now) { return index(rar, now) / index(rar, now - DAY) - 1; }

    // ---------- 매물과 내 판매 목록 ----------

    static final class Listing {
        Item it;
        double price;
        String who;
        long id, saleAt;

        String enc() { return it.enc() + "|" + Math.round(price) + "|" + saleAt + "|" + id; }

        static Listing dec(String s) {
            String[] p = s.split("\\|");
            if (p.length < 4) return null;
            Listing l = new Listing();
            l.it = Item.dec(p[0]);
            if (l.it == null) return null;
            try { l.price = Double.parseDouble(p[1]); l.saleAt = Long.parseLong(p[2]); l.id = Long.parseLong(p[3]); }
            catch (NumberFormatException e) { return null; }
            return l;
        }
    }

    /**
     * 거래 상대. 연습 모드는 Practice, 나중에 서버판(Firestore)을 같은 꼴로 만든다.
     * 골드·가방은 GameState가 들고, 시장은 "누가 무엇을 얼마에 내놓았나"와 "내 물건이 팔렸나"만 답한다.
     */
    interface Market {
        boolean online();
        /** 지금 올라와 있는 남의 매물 (이미 산 것은 빠진다) */
        List<Listing> shop(GameState s, long now);
        /** 산 매물을 시장에서 내린다. 서버판은 여기서 거래를 확정하고 실패하면 false */
        boolean take(GameState s, Listing l, long now);
        /** 내 물건을 올렸을 때 언제 팔릴지 (연습 모드: 가상 모험가가 사 가는 때) */
        long saleAt(GameState s, Listing l, long now);
        /** 산 사람 이름 */
        String buyer(Listing l);
    }

    /** 지금 쓰는 시장 */
    static Market market = new Practice();

    /** 연습 모드: 15분마다 가상 상인·모험가가 새 매물 6개를 올리고, 내 물건은 값에 따라 늦게 또는 빨리 팔린다 */
    static final class Practice implements Market {
        static final String[] NPC = {"잡화상 도르", "떠돌이 상인 미아", "대장장이 한", "골동품상 베로"};

        @Override public boolean online() { return false; }

        @Override public List<Listing> shop(GameState s, long now) {
            long ep = Math.floorDiv(now, SHOP_EVERY) * 16 + s.mkRoll % 16;
            Random r = new Random(ep * 7919 + s.bestStage / 5);
            List<Listing> out = new ArrayList<>();
            int top = Math.max(1, s.bestStage);
            for (int i = 0; i < SHOP_N; i++) {
                double q = r.nextDouble();
                int rar = q < 0.30 ? 1 : q < 0.68 ? 2 : q < 0.92 ? 3 : 4;
                int lv = Math.max(1, top - r.nextInt(18) + (r.nextDouble() < 0.15 ? 4 : 0));
                int enh = r.nextDouble() < 0.45 ? 0 : r.nextInt(Math.min(11, 4 + rar * 2));
                int ins = 0;
                if (rar >= GameState.RARE) {
                    int type = r.nextInt(Lin.INS.length);
                    int[] rg = Lin.INS_RANGE[rar];
                    ins = (type + 1) * 100 + Lin.insScale(type, rg[0] + r.nextInt(rg[1] - rg[0] + 1));
                }
                Listing l = new Listing();
                l.it = new Item(r.nextInt(3), rar, lv, enh, ins);
                l.id = ep * 10 + i;
                // 대부분 시세 근처, 가끔 급처(싸게) 또는 바가지
                double k = r.nextDouble() < 0.18 ? 0.55 + 0.2 * r.nextDouble() : 0.85 + 0.5 * r.nextDouble();
                l.price = Math.ceil(fair(l.it, now) * k);
                l.who = r.nextDouble() < 0.35 ? NPC[r.nextInt(NPC.length)] : Lin.WORLD_NICK[r.nextInt(Lin.WORLD_NICK.length)];
                if (!s.mkBoughtHas(l.id)) out.add(l);
            }
            return out;
        }

        @Override public boolean take(GameState s, Listing l, long now) { return true; }

        @Override public long saleAt(GameState s, Listing l, long now) {
            double ratio = l.price / fair(l.it, now);
            // 시세대로면 평균 20분, 비쌀수록 훨씬 늦게, 싸면 금방
            double mean = 20 * MIN * Math.exp(4.5 * (ratio - 1)) * (1 + 0.15 * l.it.rar);
            double u = Math.max(1e-6, 1 - s.rnd.nextDouble());
            return now + (long) Math.max(MIN, Math.min(3 * DAY, -Math.log(u) * mean));
        }

        @Override public String buyer(Listing l) { return Lin.WORLD_NICK[(int) Math.floorMod(l.id * 31 + l.saleAt / MIN, (long) Lin.WORLD_NICK.length)]; }
    }

    // ---------- 문자열 목록 ----------

    static List<Item> items(String s) {
        List<Item> out = new ArrayList<>();
        if (s == null || s.isEmpty()) return out;
        for (String p : s.split(";")) { Item it = Item.dec(p); if (it != null) out.add(it); }
        return out;
    }

    static String itemsEnc(List<Item> l) {
        StringBuilder b = new StringBuilder();
        for (Item it : l) { if (b.length() > 0) b.append(';'); b.append(it.enc()); }
        return b.toString();
    }

    static List<Listing> listings(String s) {
        List<Listing> out = new ArrayList<>();
        if (s == null || s.isEmpty()) return out;
        for (String p : s.split(";")) { Listing l = Listing.dec(p); if (l != null) out.add(l); }
        return out;
    }

    static String listingsEnc(List<Listing> l) {
        StringBuilder b = new StringBuilder();
        for (Listing x : l) { if (b.length() > 0) b.append(';'); b.append(x.enc()); }
        return b.toString();
    }

    // ---------- 수익 장부: 하루마다 사냥·방치·판매·구입 골드 ----------

    static final int L_HUNT = 0, L_IDLE = 1, L_SELL = 2, L_BUY = 3, L_WORTH = 4;
    static final String[] L_NAME = {"사냥", "방치", "판매", "구입"};

    /** 장부 한 줄: 날짜 번호와 다섯 값 (마지막은 그날 마지막으로 본 총자산) */
    static final class Day { long day; double[] v = new double[5]; }

    static List<Day> days(String s) {
        List<Day> out = new ArrayList<>();
        if (s == null || s.isEmpty()) return out;
        for (String p : s.split(";")) {
            String[] q = p.split(",");
            if (q.length < 6) continue;
            try {
                Day d = new Day();
                d.day = Long.parseLong(q[0]);
                for (int i = 0; i < 5; i++) d.v[i] = Double.parseDouble(q[i + 1]);
                out.add(d);
            } catch (NumberFormatException ignored) { }
        }
        return out;
    }

    static String daysEnc(List<Day> l) {
        StringBuilder b = new StringBuilder();
        for (Day d : l) {
            if (b.length() > 0) b.append(';');
            b.append(d.day);
            for (double v : d.v) b.append(',').append(Math.round(v));
        }
        return b.toString();
    }
}
