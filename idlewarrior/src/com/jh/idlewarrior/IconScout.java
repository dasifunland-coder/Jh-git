package com.jh.idlewarrior;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Rect;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.ArrayList;
import java.util.HashSet;

/**
 * 아이콘 연동(선택 기능): 홈 화면이 떠 있는지와 앱 아이콘이 놓인 자리만 알아낸다.
 * 몬스터가 아이콘에서 튀어나오게 하고, 다른 앱을 쓰는 동안에는 바탕화면 전장을 숨기는 데 쓴다.
 * 화면의 글자나 입력 내용은 읽지도 저장하지도 않으며, 홈 화면 앱이 아닌 창은 들여다보지 않는다.
 */
public class IconScout extends AccessibilityService {
    public static volatile boolean on;
    public static volatile boolean home = true;
    /** 아이콘 가운데 자리들 (x, y 쌍, 화면 크기에 대한 비율). 못 찾았으면 null. */
    public static volatile float[] pts;

    /** 이 APK에 아이콘 연동이 들어 있는지. 기본 APK에는 없다(Play 프로텍트가 접근성 권한이 든 앱 설치를 막아서 scout 빌드에만 넣음). */
    public static boolean available(android.content.Context c) {
        try {
            c.getPackageManager().getServiceInfo(new android.content.ComponentName(c, IconScout.class), 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    /** 홈 화면 앱 패키지들. 기본 홈 앱을 아직 안 골랐거나(선택 창이 뜨는 상태) 나중에 바꿔도 맞게, 홈 화면 앱 전부를 홈으로 본다. */
    private final HashSet<String> launchers = new HashSet<>();
    private long lastScan, lastResolve;

    @Override
    protected void onServiceConnected() {
        resolveLaunchers();
        on = true;
        home = true;
    }

    private void resolveLaunchers() {
        lastResolve = SystemClock.uptimeMillis();
        HashSet<String> set = new HashSet<>();
        try {
            Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
            for (ResolveInfo r : getPackageManager().queryIntentActivities(i, PackageManager.MATCH_DEFAULT_ONLY))
                if (r.activityInfo != null) set.add(r.activityInfo.packageName);
        } catch (RuntimeException ignored) { }
        // 기본 홈 앱이 안 정해졌을 때 나오는 선택 창(android)이나 설정 앱의 대체 홈은 홈 화면으로 치지 않는다
        set.remove("android");
        set.remove("com.android.settings");
        set.remove(getPackageName());
        launchers.clear();
        launchers.addAll(set);
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent e) {
        CharSequence p = e.getPackageName();
        if (p == null) return;
        String pkg = p.toString();
        // 우리 오버레이와 알림창·키보드 같은 시스템 창은 화면 전환으로 치지 않는다
        if (pkg.equals(getPackageName()) || pkg.equals("com.android.systemui") || pkg.equals("android")) return;
        long now = SystemClock.uptimeMillis();
        if (e.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            if (now - lastResolve > 60000) resolveLaunchers();   // 홈 앱을 새로 깔거나 바꿨을 수 있다
            home = launchers.contains(pkg);
        }
        if (!launchers.contains(pkg)) return;
        if (now - lastScan < 1200) return;
        lastScan = now;
        scan();
    }

    private void scan() {
        AccessibilityNodeInfo root;
        try { root = getRootInActiveWindow(); } catch (RuntimeException ex) { return; }
        if (root == null || root.getPackageName() == null || !launchers.contains(root.getPackageName().toString())) return;
        float d = getResources().getDisplayMetrics().density;
        // 아이콘 위치(getBoundsInScreen)는 실제 화면 좌표이므로, 상태 표시줄·내비게이션 바를 포함한 실제 화면 크기로 나눈다
        android.util.DisplayMetrics real = new android.util.DisplayMetrics();
        try {
            ((android.view.WindowManager) getSystemService(WINDOW_SERVICE)).getDefaultDisplay().getRealMetrics(real);
        } catch (RuntimeException ex) { real = getResources().getDisplayMetrics(); }
        int sw = real.widthPixels, sh = real.heightPixels;
        ArrayList<AccessibilityNodeInfo> todo = new ArrayList<>();
        ArrayList<Float> out = new ArrayList<>();
        todo.add(root);
        Rect b = new Rect();
        for (int n = 0; n < todo.size() && n < 500; n++) {
            AccessibilityNodeInfo node = todo.get(n);
            if (node == null) continue;
            int kids = node.getChildCount();
            for (int k = 0; k < kids; k++) todo.add(node.getChild(k));
            if (kids > 0 || !node.isVisibleToUser() || !(node.isClickable() || node.isLongClickable())) continue;
            node.getBoundsInScreen(b);
            float w = b.width() / d, h = b.height() / d;
            // 아이콘만 한 크기의 누를 수 있는 것만 고른다 (위젯·검색창처럼 큰 것은 뺀다)
            if (w < 36 || w > 130 || h < 36 || h > 150 || sw <= 0 || sh <= 0) continue;
            out.add(b.exactCenterX() / sw);
            out.add((b.top + Math.min(b.height(), b.width()) * 0.5f) / sh);
        }
        if (out.size() < 6) return;
        float[] a = new float[Math.min(out.size(), 120)];
        for (int i = 0; i < a.length; i++) a[i] = out.get(i);
        pts = a;
    }

    @Override public void onInterrupt() { }

    @Override
    public boolean onUnbind(Intent intent) {
        on = false; home = true; pts = null;
        return super.onUnbind(intent);
    }
}
