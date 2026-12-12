package com.jh.idlewarrior;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * 함께하기(비동기 멀티) 1단계: 랭킹과 혈맹 주간 공성.
 * 서로 실시간으로 붙지 않고, 각자 방치한 기록과 공성 피해를 서버에 올려 겨루고 모은다.
 * 서버 주소가 없으면 {@link Local}(연습 모드)로 돈다: 그림자 전사들과 랭킹을 겨루고, 용병 혈맹원과 공성한다.
 * 안드로이드에 기대지 않는 순수 자바라서 테스트에서 그대로 돌린다. 네트워크·화면은 Online이 맡는다.
 */
public final class Net {
    private Net() {}

    public static final String[] BOARD = {"최고 스테이지", "강화", "환생"};
    static final String[] BOARD_KEY = {"best", "enh", "reb"};
    /** 공성 보스 체력: 혈맹원 한 명당 이만큼 (용병·작은 혈맹도 최소 MIN_MEMBERS명으로 친다) */
    public static final long HP_PER_MEMBER = 40000;
    public static final int MIN_MEMBERS = 3, MAX_MEMBERS = 20;
    /** 공성 피해: 몬스터 1마리 = 1, 보스 1마리 = 10 */
    public static final int BOSS_PTS = 10;
    /** 한 번에 올릴 수 있는 공성 피해 상한 (서버 규칙과 같게) */
    public static final long MAX_DELTA = 200000;
    /** 단계 보상이 열리는 진행률 */
    public static final double[] TIER = {0.25, 0.5, 0.75, 1.0};
    public static final String[] SIEGE_BOSS = {"균열 요새의 마룡", "잿빛 성채의 리치", "검은 탑의 군주", "서리 성채의 거인"};
    public static final String[] SIEGE_KEY = {"ancient_dragon", "lich", "demon_lord", "yeti"};
    static final long DAY = 86400000L, WEEK = 7 * DAY;

    /** 사람에게 보여 줄 오류 (연결 실패, 꽉 찬 혈맹 같은 것) */
    public static class Err extends Exception {
        public Err(String m) { super(m); }
    }

    /** 키-값 저장소 (폰에서는 SharedPreferences, 테스트에서는 맵) */
    public interface Store {
        String get(String k);
        void put(String k, String v);
    }

    public static final class MapStore implements Store {
        final java.util.HashMap<String, String> m = new java.util.HashMap<>();
        @Override public String get(String k) { return m.get(k); }
        @Override public void put(String k, String v) { if (v == null) m.remove(k); else m.put(k, v); }
    }

    /** 랭킹 한 줄 = 한 사람의 기록 */
    public static final class Entry {
        public String uid = "", nick = "", clan = "";
        public long best, enh, reb;
        public boolean me, ghost;

        public long score(int board) { return board == 1 ? enh : board == 2 ? reb : best; }

        static Entry of(GameState s, String uid) {
            Entry e = new Entry();
            e.uid = uid == null ? "" : uid;
            e.nick = s.nick;
            e.clan = s.clanName;
            e.best = s.bestStage;
            e.enh = s.enhW + s.enhA + s.enhC;
            e.reb = s.rebirths;
            e.me = true;
            return e;
        }
    }

    public static final class Board {
        public int board;
        public List<Entry> top = new ArrayList<>();
        /** 내 순위 (모르면 0)와 전체 인원 (모르면 0) */
        public long myRank, total;
    }

    public static final class Member {
        public String uid = "", nick = "";
        public long pts;
        public boolean bot, me;
    }

    public static final class Clan {
        public String code = "", name = "", leader = "";
        public long week;
        public List<Member> members = new ArrayList<>();

        public long dmg() { long t = 0; for (Member m : members) t += m.pts; return t; }
        public long hp() { return HP_PER_MEMBER * Math.max(MIN_MEMBERS, members.size()); }
        public double pct() { return Math.min(1, dmg() / (double) hp()); }
        public void sort() {
            Collections.sort(members, new Comparator<Member>() {
                @Override public int compare(Member a, Member b) { return Long.compare(b.pts, a.pts); }
            });
        }
    }

    /** 서버와 주고받는 일. 모두 느릴 수 있으니 화면 스레드가 아닌 곳에서 부른다 */
    public interface Backend {
        /** 진짜 서버인지 (아니면 연습 모드) */
        boolean online();
        /** 이 폰의 사람 번호 (처음이면 만든다) */
        String uid() throws Exception;
        void push(Entry me) throws Exception;
        Board top(int board, Entry me) throws Exception;
        Clan create(String name, Entry me, long week) throws Exception;
        /** 코드로 가입. 그런 혈맹이 없으면 null */
        Clan join(String code, Entry me, long week) throws Exception;
        void leave(String code, String uid) throws Exception;
        /** 혈맹과 이번 주 공성 현황. 혈맹이 없어졌으면 null */
        Clan clan(String code, String uid, long week) throws Exception;
        /** 이번 주 내 공성 피해(누계)를 올린다 */
        void siege(String code, Entry me, long week, long weekPts) throws Exception;
    }

    // ---------- 공성 주기와 기여 ----------

    /** 공성 주 번호: 지역 시각 월요일 0시에 바뀐다 (1970-01-01은 목요일이라 3일을 더한다) */
    public static long weekId(long now) { return Math.floorDiv(GameState.localMs(now) + 3 * DAY, WEEK); }

    /** 이번 주가 끝나기까지 남은 시간(ms) */
    public static long weekLeft(long now) { return WEEK - Math.floorMod(GameState.localMs(now) + 3 * DAY, WEEK); }

    public static String bossName(long week) { return SIEGE_BOSS[(int) Math.floorMod(week, (long) SIEGE_BOSS.length)]; }
    public static String bossKey(long week) { return SIEGE_KEY[(int) Math.floorMod(week, (long) SIEGE_KEY.length)]; }

    /**
     * 처치 수가 늘어난 만큼 이번 주 공성 피해에 더한다(방치로 쌓인 처치도 함께). 주가 바뀌면 지난주 단계 보상을 마저 챙기고 새로 센다.
     * 마저 챙긴 보상이 있으면 그 문구를 돌려준다.
     */
    public static String tally(GameState s, long now) {
        long k = s.totalKills, b = s.bossKills;
        if (s.netKillBase < 0 || k < s.netKillBase || b < s.netBossBase) { s.netKillBase = k; s.netBossBase = b; }   // 처음이거나 초기화한 뒤
        s.netPts += (k - s.netKillBase) + (b - s.netBossBase) * BOSS_PTS;
        s.netKillBase = k; s.netBossBase = b;
        long w = weekId(now);
        if (s.netWeek == w) return null;
        String msg = s.netWeek >= 0 ? settle(s) : null;
        s.netWeek = w; s.netPts = 0; s.netSent = 0; s.netTier = 0; s.netPct = 0;
        return msg;
    }

    /** 이번 주 공성 진행률로 받을 수 있는 단계 수 (0~4) */
    public static int tiers(double pct) { int n = 0; for (double t : TIER) if (pct >= t - 1e-9) n++; return n; }

    /** 공성 보상 받기 (혈맹 탭의 단추) */
    public static String claim(GameState s) {
        if (s.clan.isEmpty()) return "혈맹에 들어가야 공성 보상이 있어요";
        int got = tiers(s.netPct);
        if (s.netPts <= 0) return "이번 주에 한 마리라도 잡아야 공성 보상을 받아요";
        if (got <= s.netTier) {
            return s.netTier >= TIER.length ? "이번 주 공성 보상은 다 받았어요. 월요일에 새 보스가 와요"
                    : "다음 보상은 보스 체력 " + Math.round(TIER[s.netTier] * 100) + "% 를 깎았을 때예요";
        }
        String r = grant(s, got);
        return "공성 보상! " + r;
    }

    /** 주가 바뀔 때 못 받은 단계 보상을 마저 준다 */
    static String settle(GameState s) {
        if (s.clan.isEmpty() || s.netPts <= 0) return null;
        int got = tiers(s.netPct);
        if (got <= s.netTier) return null;
        return "지난주 공성 보상을 챙겼어요: " + grant(s, got);
    }

    private static String grant(GameState s, int got) {
        double g = 0;
        int w = 0, items = 0;
        for (int t = s.netTier; t < got; t++) {
            double[] r = s.siegeReward(t);
            g += r[0]; w += (int) r[1]; items += (int) r[2];
        }
        s.netTier = got;
        return "+" + GameState.fmt(g) + "G" + (w > 0 ? " · 수호 주문서 +" + w : "") + (items > 0 ? " · 희귀 이상 장비 " + items + "개" : "");
    }

    /** 공성 현황 몇 줄 */
    public static String siegeText(GameState s, Clan c, long now) {
        long w = weekId(now), left = weekLeft(now);
        StringBuilder b = new StringBuilder();
        b.append("이번 주 공성 보스 「").append(bossName(w)).append("」");
        if (c == null) {
            b.append("\n혈맹을 맺으면 다 같이 체력을 깎아요. 각자 잡은 몬스터 수(방치 포함)가 곧 피해예요");
            return b.toString();
        }
        double p = c.pct();
        int bars = (int) Math.round(p * 12);
        b.append("\n");
        for (int i = 0; i < 12; i++) b.append(i < bars ? '▰' : '▱');
        b.append(String.format(Locale.KOREA, " %d%%  (%,d / %,d)", (int) Math.floor(p * 100), c.dmg(), c.hp()));
        b.append("\n남은 시간 ").append(left / DAY > 0 ? left / DAY + "일 " : "").append(left % DAY / 3600000L).append("시간");
        b.append(String.format(Locale.KOREA, " · 내 피해 %,d", s.netPts));
        int got = tiers(p);
        if (got > s.netTier && s.netPts > 0) b.append("\n받을 보상이 있어요! (").append(got - s.netTier).append("단계)");
        else if (s.netTier < TIER.length) b.append("\n다음 보상: 체력 ").append(Math.round(TIER[Math.max(s.netTier, got)] * 100)).append("% 깎으면");
        else b.append("\n이번 주 보상을 다 받았어요");
        return b.toString();
    }

    /** 혈맹원 목록 몇 줄 */
    public static String membersText(Clan c) {
        if (c == null) return "";
        StringBuilder b = new StringBuilder();
        b.append("「").append(c.name).append("」 가입 코드 ").append(c.code).append(" · ").append(c.members.size()).append("/").append(MAX_MEMBERS).append("명");
        int i = 0;
        for (Member m : c.members) {
            if (i++ >= 8) { b.append("\n… 외 ").append(c.members.size() - 8).append("명"); break; }
            b.append(String.format(Locale.KOREA, "\n%d. %s%s%s  %,d", i, m.nick, m.uid.equals(c.leader) ? " ♛" : "", m.me ? " (나)" : "", m.pts));
        }
        return b.toString();
    }

    public static String boardText(Board bd) {
        if (bd == null) return "불러오는 중…";
        StringBuilder b = new StringBuilder();
        int i = 0;
        boolean meShown = false;
        for (Entry e : bd.top) {
            if (i >= 10) break;
            i++;
            if (e.me) meShown = true;
            b.append(i > 1 ? "\n" : "").append(i <= 3 ? "🥇🥈🥉".substring((i - 1) * 2, i * 2) : i + ".").append(" ").append(e.nick)
                    .append(e.me ? " (나)" : "").append("  ").append(scoreText(bd.board, e.score(bd.board)))
                    .append(e.clan.isEmpty() ? "" : "  [" + e.clan + "]");
        }
        if (bd.myRank > 0) b.append("\n").append(meShown ? "" : "…\n").append("내 순위 ").append(bd.myRank).append("위").append(bd.total > 0 ? " / " + bd.total + "명" : "");
        return b.toString();
    }

    static String scoreText(int board, long v) {
        return board == 1 ? "강화 합 +" + v : board == 2 ? "환생 " + v + "번" : "스테이지 " + v;
    }

    /** 이름이 비었으면 쓸 기본 이름 */
    public static String defaultNick(String seed) {
        int h = Math.abs((seed == null ? "" : seed).hashCode() % 10000);
        return "떠돌이" + String.format(Locale.US, "%04d", h);
    }

    /** 이름 다듬기: 앞뒤 공백·줄바꿈 빼고 최대 10자. 쓸 수 없으면 null */
    public static String cleanNick(String n) {
        if (n == null) return null;
        n = n.replaceAll("[\\s\\p{Cntrl}]+", " ").trim();
        if (n.isEmpty()) return null;
        return n.length() > 10 ? n.substring(0, 10) : n;
    }

    static final String CODE_CH = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    static String newCode(Random r) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < 6; i++) b.append(CODE_CH.charAt(r.nextInt(CODE_CH.length())));
        return b.toString();
    }

    public static String cleanCode(String c) {
        if (c == null) return "";
        return c.toUpperCase(Locale.US).replaceAll("[^A-Z0-9]", "");
    }

    // ---------- 연습 모드 (서버 없음) ----------

    /**
     * 서버를 붙이기 전에도 기능을 써 볼 수 있게 폰 안에서 흉내 낸다.
     * 랭킹: 설치한 날부터 날마다 조금씩 자라는 그림자 전사 24명. 혈맹: 나와 용병 4명, 용병은 시간이 흐르는 만큼 공성 피해를 쌓는다.
     * 코드로 남의 혈맹에 가입하는 일만은 서버가 있어야 된다.
     */
    public static final class Local implements Backend {
        static final String[] GHOST = {"검은바람", "새벽칼날", "늑대발톱", "잿빛망토", "푸른송곳", "붉은방패", "달그림자", "강철주먹",
                "들개", "외눈매", "서리검", "불꽃손", "고요한창", "모래폭풍", "번개발", "늪지기", "은빛여우", "바위곰",
                "야간순찰", "떠돌이별", "칼춤꾼", "철벽", "피리꾼", "북풍"};
        static final String[] MERC = {"용병 바르크", "용병 엘라", "용병 고르딘", "용병 미르"};
        static final int[] MERC_RATE = {150, 180, 210, 240};   // 시간당 공성 피해
        final Store st;
        final long now;

        /** now: 지금 시각(ms). 테스트는 고정값, 폰은 진짜 시각 */
        public Local(Store st, long now) {
            this.st = st;
            this.now = now;
            if (st.get("local.start") == null) st.put("local.start", String.valueOf(now));
        }

        @Override public boolean online() { return false; }

        @Override public String uid() {
            String u = st.get("local.uid");
            if (u == null) { u = "me" + Long.toString(now, 36); st.put("local.uid", u); }
            return u;
        }

        @Override public void push(Entry me) { }

        /** 그림자 전사 i의 지금 기록 */
        Entry ghost(int i) {
            long start = Long.parseLong(st.get("local.start"));
            double days = Math.max(0, (now - start) / (double) DAY);
            Random r = new Random(9173 + i * 31L);
            Entry e = new Entry();
            e.uid = "g" + i;
            e.nick = GHOST[i];
            e.ghost = true;
            double base = 3 + r.nextInt(90), rate = 1.5 + r.nextDouble() * 10;
            e.best = Math.min(600, Math.round(base + rate * days));
            e.enh = Math.min(60, Math.round(e.best / (5 + r.nextDouble() * 6)));
            e.reb = Math.max(0, Math.round((e.best - 80) / (18 + r.nextDouble() * 14)));
            e.clan = r.nextInt(3) == 0 ? "그림자단" : "";
            return e;
        }

        @Override public Board top(int board, Entry me) {
            List<Entry> all = new ArrayList<>();
            for (int i = 0; i < GHOST.length; i++) all.add(ghost(i));
            all.add(me);
            return rank(all, board, me);
        }

        @Override public Clan create(String name, Entry me, long week) {
            String code = newCode(new Random(now));
            st.put("local.clan", code);
            st.put("local.clanName", name);
            st.put("local.clanAt", String.valueOf(now));
            return clan(code, me.uid, week);
        }

        @Override public Clan join(String code, Entry me, long week) throws Err {
            if (code.equals(st.get("local.clan"))) return clan(code, me.uid, week);
            throw new Err("연습 모드에서는 코드로 가입할 수 없어요. 서버를 붙이면 친구 혈맹에 들어갈 수 있어요");
        }

        @Override public void leave(String code, String uid) {
            st.put("local.clan", null);
            st.put("local.clanName", null);
        }

        @Override public Clan clan(String code, String uid, long week) {
            if (!code.equals(st.get("local.clan"))) return null;
            Clan c = new Clan();
            c.code = code;
            c.name = st.get("local.clanName");
            c.leader = uid;
            c.week = week;
            Member me = new Member();
            me.uid = uid;
            me.me = true;
            me.nick = st.get("local.nick") != null ? st.get("local.nick") : "나";
            String p = st.get("local.pts." + week);
            me.pts = p == null ? 0 : Long.parseLong(p);
            c.members.add(me);
            // 용병은 이번 주가 시작된 때(혈맹을 만든 게 더 늦으면 그때)부터 흐른 시간만큼 싸운다
            long from = Math.max(week * WEEK - 3 * DAY, Long.parseLong(st.get("local.clanAt")) + (GameState.localMs(now) - now));
            double hours = Math.max(0, (GameState.localMs(now) - from) / 3600000.0);
            for (int i = 0; i < MERC.length; i++) {
                Member m = new Member();
                m.uid = "merc" + i;
                m.nick = MERC[i];
                m.bot = true;
                Random r = new Random(week * 7 + i);
                m.pts = Math.round(MERC_RATE[i] * hours * (0.85 + r.nextDouble() * 0.3));
                c.members.add(m);
            }
            c.sort();
            return c;
        }

        @Override public void siege(String code, Entry me, long week, long weekPts) {
            st.put("local.pts." + week, String.valueOf(weekPts));
            st.put("local.nick", me.nick);
        }
    }

    /** 기록을 점수순으로 줄 세우고 내 순위를 매긴다 */
    static Board rank(List<Entry> all, final int board, Entry me) {
        Collections.sort(all, new Comparator<Entry>() {
            @Override public int compare(Entry a, Entry b) {
                int c = Long.compare(b.score(board), a.score(board));
                return c != 0 ? c : Boolean.compare(b.me, a.me);
            }
        });
        Board bd = new Board();
        bd.board = board;
        bd.top = all;
        bd.total = all.size();
        for (int i = 0; i < all.size(); i++) if (all.get(i).me) bd.myRank = i + 1;
        return bd;
    }
}
