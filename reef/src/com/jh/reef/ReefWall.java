package com.jh.reef;

import android.app.WallpaperManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.service.wallpaper.WallpaperService;
import android.view.MotionEvent;
import android.view.SurfaceHolder;

/**
 * 앱 하나에 하나뿐인 라이브 배경화면 엔진. 지금 고른 종이 벽지(Papers.current)의 장면(PaperScene)을 움직인다.
 * 이름은 예전 그대로 둔다: 서비스 이름이 바뀌면 업데이트할 때 사용자의 배경화면이 풀린다.
 * 보일 때만 그리고(약 25fps), 안 보이면 저장하고 멈춘다. 다시 보일 때 벽지가 바뀌었으면 장면을 새로 만든다.
 * 톡은 런처의 TAP 명령과 직접 터치 두 길로 받고 0.35초 안의 중복은 버린다.
 */
public class ReefWall extends WallpaperService {
    private static Engine active;

    public static boolean isSet(Context c) {
        try {
            android.app.WallpaperInfo wi = WallpaperManager.getInstance(c).getWallpaperInfo();
            return wi != null && c.getPackageName().equals(wi.getPackageName());
        } catch (RuntimeException e) {
            return false;
        }
    }

    public static void pick(Context c) {
        Intent i = new Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
                .putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, new ComponentName(c, ReefWall.class))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            c.startActivity(i);
        } catch (RuntimeException e) {
            c.startActivity(new Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }
    }

    @Override
    public Engine onCreateEngine() {
        Dev.installCrashLog(this);
        return new ReefEngine();
    }

    private final class ReefEngine extends Engine {
        private final Handler h = new Handler(Looper.getMainLooper());
        private PaperScene scene;
        private String sceneId;
        private int w, hgt;
        private float xOff = 0.5f;
        private boolean running, locked;
        private long lastFrame, lastSave, lockAt, widgetAt, lastTap, downAt;
        private float downX, downY;
        /** 확인 모드용: 톡 경로·페이지 넘김 횟수·실제 fps */
        private String tapSrc = "-";
        private int offsetMoves, frames;
        private long fpsAt;
        private float fps, lastXOff = -1;
        /** 확인 모드: 한 프레임(정산+그리기)에 든 시간 평균·최대(ms), 배터리 % */
        private double workSum, workMax, workAvg, workPeak;
        private int battery = -1;
        private long frameMs = 40, nextAt;
        private boolean probe;
        private boolean downOk;
        private final Runnable loop = new Runnable() {
            @Override public void run() {
                if (!running) return;
                frame();
                // 일정한 간격으로: 그리는 데 걸린 시간만큼 다음 대기를 줄여 프레임 간격이 흔들리지 않게
                long step = scene != null && scene.lively() ? frameMs : 200, now = SystemClock.uptimeMillis();
                nextAt = Math.max(nextAt + step, now + 4);
                if (nextAt > now + step) nextAt = now + step;
                h.postAtTime(this, nextAt);
            }
        };

        @Override
        public void onCreate(SurfaceHolder holder) {
            super.onCreate(holder);
            ensureScene();
            setTouchEventsEnabled(true);
        }

        /** 고른 벽지와 지금 장면이 다르면 새로 만든다(안 보일 때만 부른다) */
        private void ensureScene() {
            Paper p = Papers.current(ReefWall.this);
            if (scene != null && p.id.equals(sceneId)) return;
            scene = p.scene(ReefWall.this, getResources().getDisplayMetrics().density, isPreview());
            sceneId = p.id;
            scene.offset(xOff);
            if (w > 0) scene.size(w, hgt);
        }

        @Override
        public void onSurfaceChanged(SurfaceHolder holder, int format, int width, int height) {
            super.onSurfaceChanged(holder, format, width, height);
            w = width;
            hgt = height;
            scene.size(width, height);
            draw();
        }

        @Override
        public void onOffsetsChanged(float xOffset, float yOffset, float xStep, float yStep, int xPixels, int yPixels) {
            if (lastXOff >= 0 && Math.abs(xOffset - lastXOff) > 0.001f) offsetMoves++;
            lastXOff = xOffset;
            xOff = xOffset;
            scene.offset(xOffset);
            if (!running) draw();
        }

        @Override
        public void onVisibilityChanged(boolean v) {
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

        @Override
        public void onTouchEvent(MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = e.getX(); downY = e.getY(); downAt = SystemClock.uptimeMillis(); downOk = true;
                    break;
                case MotionEvent.ACTION_MOVE:
                    float slop = android.view.ViewConfiguration.get(ReefWall.this).getScaledTouchSlop() * 1.5f;
                    if (Math.hypot(e.getX() - downX, e.getY() - downY) > slop) downOk = false;
                    break;
                case MotionEvent.ACTION_UP:
                    if (downOk && SystemClock.uptimeMillis() - downAt < 400) tapAt(downX, downY, "터치");
                    downOk = false;
                    break;
                case MotionEvent.ACTION_CANCEL:
                    downOk = false;
                    break;
            }
            super.onTouchEvent(e);
        }

        @Override
        public Bundle onCommand(String action, int x, int y, int z, Bundle extras, boolean resultRequested) {
            if (WallpaperManager.COMMAND_TAP.equals(action)) tapAt(x, y, "런처");
            return null;
        }

        private void tapAt(float x, float y, String src) {
            long now = SystemClock.uptimeMillis();
            if (!running || now - lastTap < 350) return;
            lastTap = now;
            tapSrc = src;
            int r = scene.tap(x, y);
            if (r == PaperScene.TAP_MENU) {
                try {
                    startActivity(new Intent(ReefWall.this, Papers.current(ReefWall.this).screen()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP));
                } catch (RuntimeException ignored) { }
            } else if (r == PaperScene.TAP_ACT) {
                draw();
            }
        }

        private void start() {
            if (running) return;
            active = this;
            ensureScene();
            scene.show();
            running = true;
            frameMs = 1000 / Math.max(5, App.fps(ReefWall.this));
            probe = App.prefs(ReefWall.this).getBoolean("probe", false);
            if (!probe) scene.probe(null);
            lastFrame = SystemClock.uptimeMillis();
            nextAt = lastFrame;
            h.post(loop);
        }

        private void stop() {
            if (!running) return;
            running = false;
            h.removeCallbacks(loop);
            scene.hide();
            // 숨을 때 지금 장소의 진행으로 종이 조각 정산(미리보기 엔진은 진행이 따로라 안 함)
            if (!isPreview()) {
                try { Papers.current(ReefWall.this).earnPieces(ReefWall.this); } catch (RuntimeException e) { /* 정산 실패는 무시 */ }
            }
        }

        private void frame() {
            long now = SystemClock.uptimeMillis(), t0 = System.nanoTime();
            double dt = Math.min(0.2, (now - lastFrame) / 1000.0);
            lastFrame = now;
            if (active == this) {
                if (now - lockAt > 500) {
                    lockAt = now;
                    android.app.KeyguardManager km = (android.app.KeyguardManager) getSystemService(KEYGUARD_SERVICE);
                    locked = km != null && km.isKeyguardLocked();
                }
                scene.step(dt, true, locked);
                if (now - lastSave > 10000) { lastSave = now; scene.save(); }
            } else {
                scene.step(dt, false, false);
            }
            if (probe) {
                frames++;
                if (now - fpsAt >= 1000) {
                    fps = frames * 1000f / Math.max(1, now - fpsAt);
                    workAvg = workSum / Math.max(1, frames);
                    workPeak = workMax;
                    workSum = workMax = 0;
                    frames = 0;
                    fpsAt = now;
                    android.content.Intent bi = registerReceiver(null, new android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED));
                    if (bi != null) battery = bi.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1) * 100 / Math.max(1, bi.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, 100));
                }
                scene.probe(String.format(java.util.Locale.US, "확인 · %s · xOff %.2f (넘김 %d) · 톡 %s · %.0ffps · 프레임 %.1f/%.1fms · 배터리 %d%%",
                        sceneId, xOff, offsetMoves, tapSrc, fps, workAvg, workPeak, battery));
            }
            draw();
            if (probe) {
                double ms = (System.nanoTime() - t0) / 1e6;
                workSum += ms;
                workMax = Math.max(workMax, ms);
            }
        }

        private void draw() {
            if (w == 0 || scene == null) return;
            SurfaceHolder sh = getSurfaceHolder();
            Canvas c = null;
            try {
                c = sh.lockHardwareCanvas();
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
