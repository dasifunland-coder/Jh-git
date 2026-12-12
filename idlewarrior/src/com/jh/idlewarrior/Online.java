package com.jh.idlewarrior;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 함께하기의 안드로이드 쪽: 어느 서버를 쓸지 고르고, 네트워크 일은 뒤에서 하고, 결과는 화면 스레드에서 상태에 넣는다.
 * 서버 키(IW_FB_KEY, IW_FB_PROJECT)를 넣고 빌드하지 않으면 연습 모드(Net.Local)로 돈다.
 */
final class Online {
    private Online() {}

    private static Net.Backend backend;
    private static final ExecutorService bg = Executors.newSingleThreadExecutor();
    private static final Handler ui = new Handler(Looper.getMainLooper());

    /** 화면이 보여 줄 마지막 결과 */
    static Net.Board board;
    static int boardN;
    static Net.Clan clan;
    static String note;
    static boolean busy;
    static long syncAt;
    /** 결과가 바뀌면 부른다 (메뉴가 열려 있을 때만 걸어 둔다) */
    static Runnable listener;

    static final long AUTO_MS = 10 * 60000L;

    static boolean configured() { return !BuildConfig.FB_KEY.isEmpty() && !BuildConfig.FB_PROJECT.isEmpty(); }

    static synchronized Net.Backend backend(Context c) {
        if (backend == null) {
            Net.Store st = store(c);
            backend = configured() ? new Firestore(BuildConfig.FB_KEY, BuildConfig.FB_PROJECT, st)
                    : new Net.Local(st, System.currentTimeMillis());
        }
        if (backend instanceof Net.Local) backend = new Net.Local(store(c), System.currentTimeMillis());   // 연습 모드는 시각만 새로
        return backend;
    }

    static Net.Store store(Context c) {
        final SharedPreferences p = c.getApplicationContext().getSharedPreferences("net", Context.MODE_PRIVATE);
        return new Net.Store() {
            @Override public String get(String k) { return p.getString(k, null); }
            @Override public void put(String k, String v) {
                if (v == null) p.edit().remove(k).apply(); else p.edit().putString(k, v).apply();
            }
        };
    }

    private interface Job { String run(Net.Backend b, String uid) throws Exception; }

    /** 뒤에서 일하고, 끝나면 화면 스레드에서 알린다. 돌려준 글자는 메뉴 알림줄에 뜬다 */
    private static void run(final Context c, final Job j) {
        final Context app = c.getApplicationContext();
        busy = true;
        changed();
        bg.execute(new Runnable() {
            @Override public void run() {
                String m;
                try {
                    Net.Backend b = backend(app);
                    m = j.run(b, b.uid());
                } catch (Net.Err e) {
                    m = e.getMessage();
                } catch (Exception e) {
                    m = "함께하기 오류: " + e.getClass().getSimpleName();
                }
                final String msg = m;
                ui.post(new Runnable() {
                    @Override public void run() {
                        busy = false;
                        if (msg != null) note = msg;
                        Game.save(app);
                        changed();
                    }
                });
            }
        });
    }

    private static void changed() { if (listener != null) listener.run(); }

    /** 이름이 없으면 정해 주고, 공성 피해를 센다 (화면 스레드에서) */
    private static Net.Entry prep(Context c, GameState s) {
        String uid = store(c).get(configured() ? "fb.uid" : "local.uid");
        if (s.nick.isEmpty()) s.nick = Net.defaultNick(uid != null ? uid : String.valueOf(System.nanoTime()));
        String m = Net.tally(s, GameState.wallNow());
        if (m != null) note = m;
        return Net.Entry.of(s, uid);
    }

    /** 내 기록·공성 피해 올리고 랭킹·혈맹 현황 받기. force가 아니면 10분에 한 번만 */
    static void sync(Context c, boolean force) {
        if (busy || (!force && System.currentTimeMillis() - syncAt < AUTO_MS && board != null)) return;
        syncAt = System.currentTimeMillis();
        upload(c, true);
    }

    /** 올리기만(fetch=false, 무료 한도를 아끼려고 읽기 없음) 또는 올리고 현황까지 받기 */
    private static void upload(Context c, final boolean fetch) {
        final GameState s = Game.state(c);
        final Net.Entry me = prep(c, s);
        final long week = s.netWeek, pts = s.netPts;
        final String code = s.clan;
        final int bn = boardN;
        run(c, new Job() {
            @Override public String run(Net.Backend b, String uid) throws Exception {
                me.uid = uid;
                b.push(me);
                Net.Clan cl = null;
                if (!code.isEmpty()) {
                    // 한 번에 너무 많이 오르면 서버 규칙에 걸리므로 상한까지만 (남은 몫은 다음에)
                    final long send = Math.min(pts, s.netSent + Net.MAX_DELTA);
                    b.siege(code, me, week, send);
                    if (!fetch) {
                        ui.post(new Runnable() {
                            @Override public void run() { if (code.equals(s.clan) && s.netWeek == week) s.netSent = Math.max(s.netSent, send); }
                        });
                        return null;
                    }
                    cl = b.clan(code, uid, week);
                    final long sent = send;
                    final Net.Clan got = cl;
                    ui.post(new Runnable() {
                        @Override public void run() {
                            if (!code.equals(s.clan)) return;
                            if (s.netWeek == week) s.netSent = Math.max(s.netSent, sent);
                            if (got == null) { s.clan = ""; s.clanName = ""; clan = null; note = "혈맹이 없어졌어요"; }
                            else { s.clanName = got.name; if (s.netWeek == week) s.netPct = got.pct(); clan = got; }
                        }
                    });
                }
                if (!fetch) return null;
                final Net.Board bd = b.top(bn, me);
                ui.post(new Runnable() { @Override public void run() { board = bd; } });
                return null;
            }
        });
    }

    /** 랭킹 종류 바꾸기 */
    static void showBoard(Context c, int n) {
        boardN = n;
        board = null;
        sync(c, true);
    }

    static void setNick(Context c, String nick) {
        String n = Net.cleanNick(nick);
        if (n == null) { note = "이름을 한 글자 이상 적어 주세요"; changed(); return; }
        Game.state(c).nick = n;
        note = "이름을 「" + n + "」(으)로 바꿨어요";
        sync(c, true);
    }

    static void create(Context c, String name) {
        final String n = Net.cleanNick(name);
        final GameState s = Game.state(c);
        if (n == null) { note = "혈맹 이름을 적어 주세요"; changed(); return; }
        final Net.Entry me = prep(c, s);
        final long week = s.netWeek;
        run(c, new Job() {
            @Override public String run(Net.Backend b, String uid) throws Exception {
                me.uid = uid;
                final Net.Clan cl = b.create(n, me, week);
                ui.post(new Runnable() { @Override public void run() { joined(s, cl); } });
                return "혈맹 「" + n + "」을(를) 세웠어요! 친구에게 가입 코드 " + cl.code + " 를 알려 주세요";
            }
        });
    }

    static void join(Context c, String code) {
        final String k = Net.cleanCode(code);
        final GameState s = Game.state(c);
        if (k.length() < 4) { note = "가입 코드 6자리를 적어 주세요"; changed(); return; }
        final Net.Entry me = prep(c, s);
        final long week = s.netWeek;
        run(c, new Job() {
            @Override public String run(Net.Backend b, String uid) throws Exception {
                me.uid = uid;
                final Net.Clan cl = b.join(k, me, week);
                if (cl == null) return "코드 " + k + " 혈맹을 찾지 못했어요";
                ui.post(new Runnable() { @Override public void run() { joined(s, cl); } });
                return "혈맹 「" + cl.name + "」에 들어갔어요! 이번 주 공성 보스를 같이 깎아요";
            }
        });
    }

    private static void joined(GameState s, Net.Clan cl) {
        s.clan = cl.code;
        s.clanName = cl.name;
        // 이번 주에 이미 잡은 몫은 새 혈맹으로 가져간다(떠난 혈맹에서는 빠진다). 이미 받은 단계 보상은 받은 걸로 친다 (옮겨 다니며 또 받기 막기)
        s.netSent = 0; s.netPct = cl.pct();
        clan = cl;
    }

    static void leave(Context c) {
        final GameState s = Game.state(c);
        final String code = s.clan;
        if (code.isEmpty()) return;
        run(c, new Job() {
            @Override public String run(Net.Backend b, String uid) throws Exception {
                b.leave(code, uid);
                ui.post(new Runnable() {
                    @Override public void run() { s.clan = ""; s.clanName = ""; s.netPct = 0; clan = null; }
                });
                return "혈맹에서 나왔어요";
            }
        });
    }

    private static long autoAt;

    /** 방치 확인(15분 알람)·화면 켤 때: 30분 넘었으면 내 기록과 공성 피해만 조용히 올린다 (쓰기 2번, 읽기 없음) */
    static void auto(Context c) {
        long now = System.currentTimeMillis();
        if (busy || now - autoAt < 30 * 60000L || now - syncAt < 30 * 60000L) return;
        autoAt = now;
        try { upload(c, false); } catch (RuntimeException ignored) { }
    }
}
