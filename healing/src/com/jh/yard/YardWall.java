package com.jh.yard;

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
 * 마당 라이브 배경화면. 떠돌이 전사 WarriorWall과 같은 틀:
 * 보일 때만 그리고(움직임 있으면 50ms, 없으면 200ms), 안 보이면 저장하고 멈춘다. 다시 보이면 정산·요약.
 * 톡은 런처의 TAP 명령과 직접 터치 두 길로 받고 0.35초 안의 중복은 버린다.
 */
public class YardWall extends WallpaperService {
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
                .putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, new ComponentName(c, YardWall.class))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            c.startActivity(i);
        } catch (RuntimeException e) {
            c.startActivity(new Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }
    }

    @Override
    public Engine onCreateEngine() { return new YardEngine(); }

    private final class YardEngine extends Engine {
        private final Handler h = new Handler(Looper.getMainLooper());
        private YardScene scene;
        private boolean running;
        private long lastFrame, lastSave, lockAt, widgetAt, lastTap, downAt;
        private float downX, downY;
        private boolean downOk;
        private final Runnable loop = new Runnable() {
            @Override public void run() {
                if (!running) return;
                frame();
                h.postDelayed(this, scene.lively() ? 50 : 200);
            }
        };

        @Override
        public void onCreate(SurfaceHolder holder) {
            super.onCreate(holder);
            scene = new YardScene(Yard.farm(YardWall.this), getResources().getDisplayMetrics().density);
            setTouchEventsEnabled(true);
        }

        @Override
        public void onSurfaceChanged(SurfaceHolder holder, int format, int width, int height) {
            super.onSurfaceChanged(holder, format, width, height);
            scene.size(width, height);
            draw();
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
                    float slop = android.view.ViewConfiguration.get(YardWall.this).getScaledTouchSlop() * 1.5f;
                    if (Math.hypot(e.getX() - downX, e.getY() - downY) > slop) downOk = false;
                    break;
                case MotionEvent.ACTION_UP:
                    if (downOk && SystemClock.uptimeMillis() - downAt < 400) tapAt(downX, downY);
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
            if (WallpaperManager.COMMAND_TAP.equals(action)) tapAt(x, y);
            return null;
        }

        private void tapAt(float x, float y) {
            long now = SystemClock.uptimeMillis();
            if (!running || now - lastTap < 350) return;
            lastTap = now;
            int r = scene.tap(x, y);
            if (r == YardScene.TAP_MENU) {
                Yard.save(YardWall.this);
                try {
                    startActivity(new Intent(YardWall.this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP));
                } catch (RuntimeException ignored) { }
            } else if (r == YardScene.TAP_ACT) {
                Yard.save(YardWall.this);
                draw();
            }
        }

        private void start() {
            if (running) return;
            active = this;
            scene.showRecap(Yard.catchUp(YardWall.this));
            running = true;
            lastFrame = SystemClock.uptimeMillis();
            h.post(loop);
        }

        private void stop() {
            if (!running) return;
            running = false;
            h.removeCallbacks(loop);
            Farm f = Yard.farm(YardWall.this);
            f.lastSeen = System.currentTimeMillis();
            Yard.save(YardWall.this);
            YardWidget.update(YardWall.this);
        }

        private void frame() {
            long now = SystemClock.uptimeMillis();
            double dt = Math.min(0.2, (now - lastFrame) / 1000.0);
            lastFrame = now;
            if (active == this) {
                if (now - lockAt > 500) {
                    lockAt = now;
                    android.app.KeyguardManager km = (android.app.KeyguardManager) getSystemService(KEYGUARD_SERVICE);
                    scene.locked = km != null && km.isKeyguardLocked();
                }
                scene.step(dt);
                if (now - lastSave > 10000) { lastSave = now; Yard.save(YardWall.this); }
                if (now - widgetAt > 60000) { widgetAt = now; YardWidget.update(YardWall.this); }
            }
            draw();
        }

        private void draw() {
            if (scene.w == 0) return;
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
