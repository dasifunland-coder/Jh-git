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
    /**
     * 아이콘 그림(안드로이드 11 이상): 홈 화면을 한 번 찍어 아이콘 자리만 동그랗게 오려 둔 것. 몬스터가 나올 때 바탕화면 전장이
     * 이 그림을 원래 자리에 겹쳐 흔들어서, 아이콘이 들썩이는 것처럼 보이게 한다. 찍은 화면은 오린 뒤 바로 버리고 저장하지 않는다.
     * iconPts는 그림마다 가운데 자리(pts와 같은 비율 좌표), iconSide는 그림 한 변의 실제 픽셀 수.
     */
    public static volatile android.graphics.Bitmap[] icons;
    public static volatile float[] iconPts;
    public static volatile float iconSide;
    /** 바탕화면 전장에 지금 아무것도 안 그려져 있는지(서비스가 알려 준다). 우리 그림이 아이콘 사진에 찍히지 않게, 조용할 때만 찍는다. */
    public static volatile boolean quiet = true;
    /** 바탕화면 전장에서 전투 장면이 차지한 자리 (왼쪽, 위, 오른쪽, 아래; 화면 비율). 여기 걸친 아이콘은 우리 그림이 찍혔을 수 있어 오리지 않는다. */
    public static volatile float[] busyRect;
    /** 전투 장면에 가려 못 오린 아이콘이 있는지. 있으면 30초쯤 뒤에 다시 찍어 본다. */
    private static volatile boolean missing;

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
    private long lastScan, lastResolve, lastShot;
    private float[] shotWant;
    private float sideWant;
    private int shotTries;
    private final android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable shoot = new Runnable() { @Override public void run() { shoot(); } };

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
        float side = 0;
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
            side = Math.max(side, Math.min(b.width(), b.height()));
        }
        if (out.size() < 6) return;
        float[] a = new float[Math.min(out.size(), 120)];
        for (int i = 0; i < a.length; i++) a[i] = out.get(i);
        pts = a;
        // 아이콘 배치가 바뀌었으면(페이지를 넘겼거나 옮겼으면) 넘기는 움직임이 멎은 뒤 아이콘 그림을 새로 오린다
        if (android.os.Build.VERSION.SDK_INT >= 30 && (iconPts == null || !java.util.Arrays.equals(iconPts, a) || (missing && SystemClock.uptimeMillis() - lastShot > 30000))) {
            shotWant = a; sideWant = side; shotTries = 0;
            h.removeCallbacks(shoot);
            h.postDelayed(shoot, 900);
        }
    }

    /** 홈 화면을 한 번 찍어 아이콘 자리만 오려 둔다. 홈 화면이 아니거나 우리 그림이 떠 있으면 조금 뒤에 다시 해 본다. */
    private void shoot() {
        if (android.os.Build.VERSION.SDK_INT < 30 || shotWant == null) return;
        long now = SystemClock.uptimeMillis();
        if (!home || !quiet || now - lastShot < 2000) {
            if (++shotTries < 20) h.postDelayed(shoot, 1500);
            return;
        }
        final float[] want = shotWant;
        final float side = sideWant;
        lastShot = now;
        try {
            takeScreenshot(android.view.Display.DEFAULT_DISPLAY, getMainExecutor(), new TakeScreenshotCallback() {
                @Override public void onSuccess(ScreenshotResult r) {
                    final android.hardware.HardwareBuffer hb = r.getHardwareBuffer();
                    final android.graphics.ColorSpace cs = r.getColorSpace();
                    final float[] busy = busyRect;
                    new Thread(new Runnable() { @Override public void run() { cut(hb, cs, want, side, busy); } }, "icon-cut").start();
                }
                @Override public void onFailure(int code) { }
            });
        } catch (RuntimeException ignored) { }
    }

    /** 찍은 화면에서 아이콘 자리를 가장자리가 흐려지는 동그라미로 오려 낸다. 찍은 화면 자체는 바로 버린다. */
    private static void cut(android.hardware.HardwareBuffer hb, android.graphics.ColorSpace cs, float[] want, float side, float[] busy) {
        android.graphics.Bitmap shot = null;
        try {
            android.graphics.Bitmap hw = android.graphics.Bitmap.wrapHardwareBuffer(hb, cs);
            if (hw == null) return;
            shot = hw.copy(android.graphics.Bitmap.Config.ARGB_8888, false);
            hw.recycle();
            if (shot == null) return;
            int bw = shot.getWidth(), bh = shot.getHeight();
            int sz = Math.max(24, Math.min(Math.round(side * 0.92f), Math.min(bw, bh) / 3));
            android.graphics.Bitmap[] out = new android.graphics.Bitmap[want.length / 2];
            android.graphics.Paint mask = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            mask.setShader(new android.graphics.RadialGradient(sz / 2f, sz / 2f, sz / 2f,
                    new int[]{0xFF000000, 0xFF000000, 0x00000000}, new float[]{0, 0.72f, 1}, android.graphics.Shader.TileMode.CLAMP));
            mask.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_IN));
            android.graphics.Rect src = new android.graphics.Rect();
            android.graphics.Rect dst = new android.graphics.Rect(0, 0, sz, sz);
            for (int i = 0; i < out.length; i++) {
                int cx = Math.round(want[i * 2] * bw), cy = Math.round(want[i * 2 + 1] * bh);
                if (busy != null && cx + sz / 2f > busy[0] * bw && cx - sz / 2f < busy[2] * bw && cy + sz / 2f > busy[1] * bh && cy - sz / 2f < busy[3] * bh) continue;
                src.set(cx - sz / 2, cy - sz / 2, cx - sz / 2 + sz, cy - sz / 2 + sz);
                android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(sz, sz, android.graphics.Bitmap.Config.ARGB_8888);
                android.graphics.Canvas c = new android.graphics.Canvas(b);
                c.drawBitmap(shot, src, dst, null);
                c.drawRect(0, 0, sz, sz, mask);
                out[i] = b;
            }
            boolean miss = false;
            for (android.graphics.Bitmap o : out) if (o == null) miss = true;
            missing = miss;
            iconSide = sz;
            icons = out;
            iconPts = want;
        } catch (RuntimeException ignored) {
        } finally {
            if (shot != null) shot.recycle();
            try { hb.close(); } catch (RuntimeException ignored) { }
        }
    }

    /** (x, y) 비율 자리에 있는 아이콘 그림. 없으면 null. */
    static android.graphics.Bitmap iconAt(float x, float y) {
        float[] p = iconPts;
        android.graphics.Bitmap[] b = icons;
        if (p == null || b == null) return null;
        for (int i = 0; i < b.length && i * 2 + 1 < p.length; i++)
            if (Math.abs(p[i * 2] - x) < 0.004f && Math.abs(p[i * 2 + 1] - y) < 0.004f) return b[i];
        return null;
    }

    @Override public void onInterrupt() { }

    @Override
    public boolean onUnbind(Intent intent) {
        on = false; home = true; pts = null; icons = null; iconPts = null;
        h.removeCallbacks(shoot);
        return super.onUnbind(intent);
    }
}
