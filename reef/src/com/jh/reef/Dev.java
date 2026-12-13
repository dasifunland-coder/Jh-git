package com.jh.reef;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;

/**
 * 개발자 모드(시험을 쉽게 하는 도구). 디버그 빌드(debuggable)에서만 열리고, 출시 빌드에서는 무엇을 해도 꺼져 있다.
 * 여는 법: Paper World 지도 왼쪽 아래 나침반을 3초 안에 7번 톡 → 지도 아래 "개발자 도구" 단추(DevActivity).
 *
 * 저장은 "paperdev" 파일에 따로 둔다. 전체 리셋을 해도 개발자 모드·크래시 기록은 남는다.
 * 게임 저장을 지운 뒤에는 앱 프로세스를 다시 띄운다(게임들이 진행을 메모리에 들고 있다가 다시 저장해 버리지 않게).
 * 게임별 도구(시간 빨리 감기·재화 듬뿍)는 Paper.dev → 각 다리의 dev(c, 명령, 값). 규칙 reef/WALLPAPER_SPEC.md 6절.
 */
public final class Dev {
    static final String PREFS = "paperdev";
    /** 크래시 기록 파일(앱 files 안). 전체 리셋에서도 남긴다 */
    static final String CRASH_FILE = "dev_crash.txt";
    /** 나침반을 몇 번 톡 해야 열리는지 */
    static final int SECRET_TAPS = 7;
    /** 다리 dev 명령: 시간 빨리 감기(값 = ms) · 재화 듬뿍(값 무시). 모르는 명령이면 다리는 null */
    public static final String CMD_SKIP = "skip", CMD_RICH = "rich";

    private static Boolean debuggable;

    private Dev() { }

    /** 개발자 모드를 쓸 수 있는 빌드인지(디버그 빌드만) */
    public static boolean allowed(Context c) {
        if (debuggable == null)
            debuggable = (c.getApplicationContext().getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0;
        return debuggable;
    }

    /** 시험용: 출시 빌드처럼 막아 보기 */
    static void forceAllowed(Boolean v) { debuggable = v; }

    static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** 개발자 모드가 켜져 있는지(출시 빌드는 늘 false) */
    public static boolean on(Context c) { return allowed(c) && prefs(c).getBoolean("on", false); }

    static void setOn(Context c, boolean v) { if (allowed(c)) prefs(c).edit().putBoolean("on", v).commit(); }

    /** 종이 조각 하루 상한(장소마다 30)을 무시하는지 */
    public static boolean noCap(Context c) { return on(c) && prefs(c).getBoolean("nocap", false); }

    static void setNoCap(Context c, boolean v) { prefs(c).edit().putBoolean("nocap", v).commit(); }

    // ── 나침반 비밀 톡 ──

    private static long[] taps = new long[SECRET_TAPS];
    private static int tapN;

    /** 나침반을 한 번 톡. 3초 안에 7번이 모이면 true(개발자 모드를 켠다) */
    static boolean secretTap(Context c, long now) {
        if (!allowed(c)) return false;
        taps[tapN % SECRET_TAPS] = now;
        tapN++;
        if (tapN >= SECRET_TAPS && now - taps[tapN % SECRET_TAPS] <= 3000) {
            tapN = 0;
            setOn(c, true);
            return true;
        }
        return false;
    }

    // ── 리셋 ──

    /** 모든 게임·공통부 저장을 지운다(개발자 설정 "paperdev"와 크래시 기록만 남김). 부른 뒤 restart() */
    static void resetAll(Context c) {
        Context a = c.getApplicationContext();
        File dir = new File(a.getApplicationInfo().dataDir, "shared_prefs");
        String[] files = dir.list();
        if (files != null) {
            for (String f : files) {
                if (!f.endsWith(".xml")) continue;
                String name = f.substring(0, f.length() - 4);
                if (name.equals(PREFS)) continue;
                a.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear().commit();
            }
        }
        File[] own = a.getFilesDir().listFiles();
        if (own != null) for (File f : own) if (f.isFile() && !f.getName().equals(CRASH_FILE)) f.delete();
    }

    /** 한 장소(게임)의 저장만 지운다. 그 장소의 종이 조각 진행 기준(pc_m_)도 비운다(번 조각은 그대로). 부른 뒤 restart() */
    static void resetPlace(Context c, Paper p) {
        Context a = c.getApplicationContext();
        for (String name : p.savePrefs()) a.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear().commit();
        SharedPreferences ap = App.prefs(a);
        SharedPreferences.Editor e = ap.edit();
        for (String k : p.saveKeys()) e.remove(k);
        for (String k : ap.getAll().keySet()) if (k.startsWith("pc_m_" + p.id + "_")) e.remove(k);
        e.commit();
        for (String f : p.saveFiles()) new File(a.getFilesDir(), f).delete();
    }

    /** 공통부만(종이 조각·접힌 땅·풀단지 가게·고른 벽지·확인 모드) 지운다. 게임 진행은 그대로 */
    static void resetCommon(Context c) {
        SharedPreferences ap = App.prefs(c);
        SharedPreferences.Editor e = ap.edit();
        for (String k : ap.getAll().keySet()) {
            if (k.startsWith("pc_") || k.startsWith("unf_") || k.startsWith("ps_") || k.startsWith("own_")
                    || k.equals("paper") || k.equals("paperChosen") || k.equals("probe")) e.remove(k);
        }
        e.commit();
    }

    /** 앱을 처음부터 다시 띄운다(메모리에 든 게임 진행까지 버림). 배경화면 서비스는 시스템이 다시 붙인다 */
    static void restart(Activity a) {
        Intent i = Intent.makeRestartActivityTask(new android.content.ComponentName(a, MainActivity.class));
        a.startActivity(i);
        a.finishAffinity();
        Runtime.getRuntime().exit(0);
    }

    // ── 크래시·로그 ──

    /** 잡히지 않은 예외를 파일에 남긴다(원래 처리기는 그대로 부름). 디버그 빌드에서만, 앱 화면·배경화면 서비스가 켤 때 부른다 */
    static synchronized void installCrashLog(Context c) {
        if (!allowed(c)) return;
        Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        if (prev instanceof CrashLog) return;
        Thread.setDefaultUncaughtExceptionHandler(new CrashLog(c.getApplicationContext(), prev));
    }

    private static final class CrashLog implements Thread.UncaughtExceptionHandler {
        private final Context app;
        private final Thread.UncaughtExceptionHandler prev;
        CrashLog(Context app, Thread.UncaughtExceptionHandler prev) { this.app = app; this.prev = prev; }

        @Override public void uncaughtException(Thread t, Throwable e) {
            try {
                StringWriter sw = new StringWriter();
                sw.append(new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US).format(new java.util.Date()))
                        .append(" · ").append(t.getName()).append('\n');
                e.printStackTrace(new PrintWriter(sw));
                try (FileOutputStream o = new FileOutputStream(new File(app.getFilesDir(), CRASH_FILE))) {
                    o.write(sw.toString().getBytes(StandardCharsets.UTF_8));
                }
            } catch (Throwable ignored) { }
            if (prev != null) prev.uncaughtException(t, e);
        }
    }

    /** 마지막 크래시 기록(없으면 null) */
    static String lastCrash(Context c) {
        File f = new File(c.getFilesDir(), CRASH_FILE);
        if (!f.exists()) return null;
        try {
            return new String(java.nio.file.Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return null;
        }
    }

    static void clearCrash(Context c) { new File(c.getFilesDir(), CRASH_FILE).delete(); }

    /** 이 앱 프로세스의 최근 로그(logcat, 권한 필요 없음) */
    static String log(int lines) {
        StringBuilder sb = new StringBuilder();
        try {
            Process pr = Runtime.getRuntime().exec(new String[]{"logcat", "-d", "-v", "time", "-t", String.valueOf(lines),
                    "--pid=" + android.os.Process.myPid()});
            try (BufferedReader r = new BufferedReader(new InputStreamReader(pr.getInputStream(), StandardCharsets.UTF_8))) {
                String s;
                while ((s = r.readLine()) != null) sb.append(s).append('\n');
            }
        } catch (Exception e) {
            sb.append("로그를 못 읽었어요: ").append(e);
        }
        return sb.toString();
    }

    /** 버전 한 줄: 이름(코드) · 커밋 */
    static String version(Context c) {
        String v = "?";
        try {
            android.content.pm.PackageInfo pi = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            v = pi.versionName + " (" + pi.getLongVersionCode() + ")";
        } catch (Exception ignored) { }
        int id = c.getResources().getIdentifier("git_commit", "string", c.getPackageName());
        return v + " · 커밋 " + (id != 0 ? c.getString(id) : "?");
    }
}
