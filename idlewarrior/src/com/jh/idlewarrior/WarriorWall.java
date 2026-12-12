package com.jh.idlewarrior;

import android.app.WallpaperManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.service.wallpaper.WallpaperService;
import android.view.SurfaceHolder;

/**
 * 라이브 배경화면판: 게임 자체가 움직이는 배경화면이 된다. 다른 앱 위에 그리는 권한·접근성 권한이 필요 없다.
 * 아이콘 뒤에 그려지고, 홈 화면이 가려지면 안드로이드가 보이지 않음을 알려 주므로 그때는 멈추고 저장한다(방치 보상은 다시 보일 때 계산).
 * 빈 곳을 톡 치면 공격·깜짝 이벤트 받기·전사 부르기, 위쪽 상태 막대를 치면 메뉴가 열린다.
 * 매니페스트는 wall/AndroidManifest.xml (gradle assembleWall) 에만 있다.
 */
public class WarriorWall extends WallpaperService {
    /** 지금 게임을 진행시키는 화면 (미리보기와 실제 배경화면이 겹칠 때 두 번 진행하지 않게) */
    private static Engine active;

    public static boolean available(Context c) {
        try {
            c.getPackageManager().getServiceInfo(new ComponentName(c, WarriorWall.class), 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    /** 지금 이 앱이 배경화면으로 설정돼 있는지 */
    public static boolean isSet(Context c) {
        try {
            android.app.WallpaperInfo wi = WallpaperManager.getInstance(c).getWallpaperInfo();
            return wi != null && c.getPackageName().equals(wi.getPackageName());
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** 배경화면 고르기 화면을 이 앱으로 바로 연다 (안 되면 배경화면 목록) */
    public static void pick(Context c) {
        Intent i = new Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
                .putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, new ComponentName(c, WarriorWall.class))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            c.startActivity(i);
        } catch (RuntimeException e) {
            c.startActivity(new Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }
    }

    /** 사진을 바꿨을 때 지금 그리고 있는 화면에 알린다 */
    static volatile int photoGen;

    @Override
    public Engine onCreateEngine() {
        return new WallEngine();
    }

    private final class WallEngine extends Engine {
        private final Handler h = new Handler(Looper.getMainLooper());
        private WallScene scene;
        private GameState s;
        private boolean visible, running;
        private long lastFrame, lastSave, phoneAt, lockAt, widgetAt;
        private int seenGen;
        private final Runnable loop = new Runnable() {
            @Override public void run() {
                if (!running) return;
                frame();
                // 움직이는 게 없으면 느긋하게, 배터리가 적으면 더 느긋하게 그린다
                boolean lively = scene.lively();
                boolean lite = scene.back.lite;
                h.postDelayed(this, !lively ? (lite ? 250 : 120) : lite ? 90 : s.lowBattery() ? 70 : 50);
            }
        };

        @Override
        public void onCreate(SurfaceHolder holder) {
            super.onCreate(holder);
            s = Game.state(WarriorWall.this);
            scene = new WallScene(WarriorWall.this, s);
            // 톡은 두 길로 받는다: 런처가 알려 주는 onCommand(TAP)와, 직접 받는 터치(삼성 홈 화면은 TAP을 안 보내는 경우가 있다).
            // 같은 톡이 두 번 처리되지 않게 0.35초 안의 두 번째는 버린다
            setTouchEventsEnabled(true);
            setOffsetNotificationsEnabled(true);
            Game.channels(WarriorWall.this);
            Game.schedule(WarriorWall.this);
        }

        @Override
        public void onSurfaceChanged(SurfaceHolder holder, int format, int width, int height) {
            super.onSurfaceChanged(holder, format, width, height);
            scene.setBand(Game.prefs(WarriorWall.this).getInt("wallBand", 1));
            scene.size(width, height);
            scene.layout();
            draw();
        }

        @Override
        public void onOffsetsChanged(float xOffset, float yOffset, float xStep, float yStep, int xPixels, int yPixels) {
            scene.offsets(xOffset, xStep);
            if (visible && !running) draw();
        }

        @Override
        public void onVisibilityChanged(boolean v) {
            visible = v;
            if (v) start(); else stop();
        }

        @Override
        public void onSurfaceDestroyed(SurfaceHolder holder) {
            stop();
            super.onSurfaceDestroyed(holder);
        }

        @Override
        public void onDestroy() {
            stop();
            if (active == this) active = null;
            super.onDestroy();
        }

        private float downX, downY;
        private long downAt, lastTap;
        private boolean downOk;

        @Override
        public void onTouchEvent(android.view.MotionEvent e) {
            switch (e.getActionMasked()) {
                case android.view.MotionEvent.ACTION_DOWN:
                    downX = e.getX(); downY = e.getY(); downAt = SystemClock.uptimeMillis(); downOk = true;
                    break;
                case android.view.MotionEvent.ACTION_MOVE:
                    // 페이지 넘기기·끌기는 톡이 아니다
                    float slop = android.view.ViewConfiguration.get(WarriorWall.this).getScaledTouchSlop() * 1.5f;
                    if (Math.hypot(e.getX() - downX, e.getY() - downY) > slop) downOk = false;
                    break;
                case android.view.MotionEvent.ACTION_UP:
                    if (downOk && SystemClock.uptimeMillis() - downAt < 400) tapAt(downX, downY);
                    else {
                        // 옆으로 넘기는 손짓: 런처가 페이지 위치를 안 알려 줄 때 지역을 바꾸는 데 쓴다
                        float dx = e.getX() - downX, dy = e.getY() - downY;
                        if (Math.abs(dx) > scene.w * 0.18f && Math.abs(dx) > Math.abs(dy) * 1.5f && SystemClock.uptimeMillis() - downAt < 900) {
                            scene.swipe(dx < 0 ? 1 : -1);
                            if (!running) draw();
                        }
                    }
                    downOk = false;
                    break;
                case android.view.MotionEvent.ACTION_CANCEL:
                    downOk = false;
                    break;
            }
            super.onTouchEvent(e);
        }

        private void tapAt(float x, float y) {
            long now = SystemClock.uptimeMillis();
            if (!running || now - lastTap < 350) return;
            lastTap = now;
            int r = scene.tap(x, y);
            if (r == WallScene.TAP_MENU) { scene.menuOpened(); savePrefs(); openMenu(); }
            else if (r == WallScene.TAP_EVENT) Game.vibrate(WarriorWall.this, 30);
            else if (r == WallScene.TAP_HIT) Game.vibrate(WarriorWall.this, 12);
            if (r != WallScene.TAP_NONE) draw();
        }

        @Override
        public Bundle onCommand(String action, int x, int y, int z, Bundle extras, boolean resultRequested) {
            if (WallpaperManager.COMMAND_TAP.equals(action)) tapAt(x, y);
            return null;
        }

        private void openMenu() {
            try {
                startActivity(new Intent(WarriorWall.this, WallMenuActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP));
            } catch (RuntimeException ignored) { }
        }

        private void start() {
            if (running) return;
            active = this;
            // 보이지 않던 동안의 방치 보상을 먼저 계산하고, 5분 넘게 떠나 있었으면 요약을 띄운다
            long away = s.lastSeen > 0 ? (System.currentTimeMillis() - s.lastSeen) / 1000 : 0;
            Game.catchUp(WarriorWall.this);
            s.recapMake(System.currentTimeMillis());
            if (!s.ready) s.update(0);
            phoneAt = 0; lockAt = 0; powerAt = 0;
            loadPrefs();
            // 폰 생활 보상: 푹 쉬었으면 공격 ×2, 그날 아침 첫 화면이면 골드 ×3, 걸은 만큼 여행 골드
            s.rested(away);
            android.content.SharedPreferences pr = Game.prefs(WarriorWall.this);
            java.util.Calendar cal = java.util.Calendar.getInstance();
            int day = cal.get(java.util.Calendar.YEAR) * 1000 + cal.get(java.util.Calendar.DAY_OF_YEAR), hr = cal.get(java.util.Calendar.HOUR_OF_DAY);
            if (hr >= 5 && hr < 11 && pr.getInt("morningDay", 0) != day) { pr.edit().putInt("morningDay", day).apply(); s.morning(); }
            // 10분 넘게 떠나 있었으면 시각에 맞는 다정한 한마디
            if (away > 600) s.greet(hr, away);
            camp();
            readSteps();
            running = true;
            lastFrame = SystemClock.uptimeMillis();
            h.post(loop);
        }

        private void stop() {
            if (!running) return;
            running = false;
            h.removeCallbacks(loop);
            s.fieldLive = false;
            if (s.duel != null) s.update(0);   // 출격 중이면 곧장 돌아오게
            s.recapMark(System.currentTimeMillis());
            s.lastSeen = System.currentTimeMillis();
            Game.save(WarriorWall.this);
            WarriorWidget.update(WarriorWall.this);
        }

        private long powerAt, campAt;

        /** 안내 단계·전장 높이·테마 고르기를 앱 설정에서 읽는다 */
        private void loadPrefs() {
            android.content.SharedPreferences pr = Game.prefs(WarriorWall.this);
            scene.setBand(pr.getInt("wallBand", 1));
            scene.tut = pr.getInt("wallTut", 0);
            scene.themesSeen = pr.getInt("themesSeen", 1);
            int fixed = pr.getInt("wallTheme", -1);
            int season = WallBack.seasonTheme(java.util.Calendar.getInstance());
            if (fixed >= 0 && fixed < WallBack.REGION.length) scene.back.order = new int[]{fixed};
            else if (season >= 0) scene.back.order = new int[]{season, 0, 1, 2, 3, 4};
            else scene.back.order = new int[]{0, 1, 2, 3, 4};
        }

        private void savePrefs() {
            if (!scene.dirty) return;
            scene.dirty = false;
            Game.prefs(WarriorWall.this).edit().putInt("wallTut", scene.tut).putInt("themesSeen", scene.themesSeen).apply();
        }

        /** 걸음 수 센서(권한을 준 경우만)를 한 번 읽어 지난번보다 늘어난 만큼 보상한다 */
        private void readSteps() {
            if (android.os.Build.VERSION.SDK_INT >= 29
                    && checkSelfPermission(android.Manifest.permission.ACTIVITY_RECOGNITION) != PackageManager.PERMISSION_GRANTED) return;
            final android.hardware.SensorManager sm = (android.hardware.SensorManager) getSystemService(SENSOR_SERVICE);
            android.hardware.Sensor sc = sm == null ? null : sm.getDefaultSensor(android.hardware.Sensor.TYPE_STEP_COUNTER);
            if (sc == null) return;
            sm.registerListener(new android.hardware.SensorEventListener() {
                @Override public void onSensorChanged(android.hardware.SensorEvent e) {
                    sm.unregisterListener(this);
                    float total = e.values[0];
                    android.content.SharedPreferences pr = Game.prefs(WarriorWall.this);
                    float last = pr.getFloat("stepsLast", -1);
                    pr.edit().putFloat("stepsLast", total).apply();
                    if (last < 0) return;   // 처음엔 기준만 잡는다
                    long delta = (long) (total >= last ? total - last : total);   // 재부팅하면 0부터 다시 센다
                    if (s.walked(delta) != null) Game.save(WarriorWall.this);
                }
                @Override public void onAccuracyChanged(android.hardware.Sensor sensor, int a) { }
            }, sc, android.hardware.SensorManager.SENSOR_DELAY_NORMAL);
        }

        /** 절전 모드·발열이면 가볍게: 프레임을 줄이고 구름·날씨 알갱이를 뺀다. 앱에서 늘 가볍게로 고를 수도 있다 */
        private void power(long now) {
            if (now - powerAt < 5000 && powerAt != 0) return;
            powerAt = now;
            boolean lite = Game.prefs(WarriorWall.this).getBoolean("liteGfx", false);
            android.os.PowerManager pm = (android.os.PowerManager) getSystemService(POWER_SERVICE);
            if (pm != null) {
                if (pm.isPowerSaveMode()) lite = true;
                if (android.os.Build.VERSION.SDK_INT >= 29 && pm.getCurrentThermalStatus() >= android.os.PowerManager.THERMAL_STATUS_MODERATE) lite = true;
            }
            scene.back.lite = lite;
        }

        /** 늦은 밤(0~6시)이면 밤 쉼터 (앱에서 끌 수 있다) */
        private void camp() {
            int hr = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
            boolean on = Game.prefs(WarriorWall.this).getBoolean("nightCamp", true) && hr < 6;
            if (on && !s.camping) s.say(GameState.GREET_NIGHT);
            s.camping = on;
        }

        private void frame() {
            long now = SystemClock.uptimeMillis();
            double dt = Math.min(0.2, (now - lastFrame) / 1000.0);
            lastFrame = now;
            if (seenGen != photoGen) { seenGen = photoGen; scene.photoChanged(); loadPrefs(); }
            if (active == this) {
                phone(now);
                power(now);
                if (now - campAt > 30000) { campAt = now; camp(); }
                scene.step(dt);
                savePrefs();
                int ev = s.events;
                s.events = 0;
                if ((ev & GameState.EV_HUNGRY) != 0) Game.notifyCare(WarriorWall.this, "전사가 배고파서 힘을 못 써요! 고기를 먹여 주세요 🍖");
                if (now - lastSave > 10000) { lastSave = now; Game.save(WarriorWall.this); }
            } else scene.layout();
            draw();
        }

        /** 폰 상태 날씨(배터리·충전·시각)와 화면을 켠 뒤의 요약 시작 */
        private void phone(long now) {
            if (now - phoneAt > 60000 || phoneAt == 0) {
                phoneAt = now;
                try {
                    Intent b = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
                    int lv = 100;
                    boolean ch = false;
                    if (b != null) {
                        int l = b.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1), sc = b.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, 100);
                        if (l >= 0 && sc > 0) lv = l * 100 / sc;
                        int st = b.getIntExtra(android.os.BatteryManager.EXTRA_STATUS, -1);
                        ch = st == android.os.BatteryManager.BATTERY_STATUS_CHARGING || st == android.os.BatteryManager.BATTERY_STATUS_FULL;
                    }
                    s.setPhone(lv, ch, java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY));
                } catch (RuntimeException ignored) { }
            }
            // 잠금화면에 보이는 중인지 (잠금화면 배경으로도 쓸 때). 잠금화면에선 상태 막대를 숨기고, 요약은 곧바로 보여 준다
            if (now - lockAt > 500) {
                lockAt = now;
                android.app.KeyguardManager km = (android.app.KeyguardManager) getSystemService(KEYGUARD_SERVICE);
                scene.locked = km != null && km.isKeyguardLocked();
            }
            GameState.Recap r = s.recap;
            if (r != null && r.startAt < 0) r.startAt = s.time + 0.4;
            if (now - widgetAt > 60000) { widgetAt = now; WarriorWidget.update(WarriorWall.this); }
        }

        private void draw() {
            if (scene.w == 0) return;
            SurfaceHolder sh = getSurfaceHolder();
            Canvas c = null;
            try {
                c = android.os.Build.VERSION.SDK_INT >= 26 ? sh.lockHardwareCanvas() : sh.lockCanvas();
                if (c != null) scene.draw(c);
            } catch (RuntimeException ignored) {
            } finally {
                if (c != null) {
                    try { sh.unlockCanvasAndPost(c); } catch (RuntimeException ignored) { }
                }
            }
        }
    }
}
