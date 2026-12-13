package com.jh.bricks;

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
 * 벽지 벗기기 라이브 배경화면. reef ReefWall과 같은 틀:
 * 보일 때만 그리고(약 25fps), 안 보이면 저장하고 멈춘다. 다시 보이면 정산·요약. 런처 페이지 넘김은 xOff 패럴랙스.
 * 톡은 런처의 TAP 명령과 직접 터치 두 길로 받고 0.35초 안의 중복은 버린다.
 */
public class BrickWall extends WallpaperService {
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
                .putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, new ComponentName(c, BrickWall.class))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            c.startActivity(i);
        } catch (RuntimeException e) {
            c.startActivity(new Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }
    }

    @Override
    public Engine onCreateEngine() { return new BrickEngine(); }

    private final class BrickEngine extends Engine {
        private final Handler h = new Handler(Looper.getMainLooper());
        private BrickScene scene;
        private boolean running;
        private long lastFrame, lastSave, lockAt, widgetAt, lastTap, downAt;
        private float downX, downY;
        /** 확인 모드용: 톡 경로·페이지 넘김 횟수·실제 fps */
        private String tapSrc = "-";
        private int offsetMoves, frames;
        private long fpsAt;
        private float fps, lastXOff = -1;
        private long frameMs = 40, nextAt;
        private boolean probe;
        private boolean downOk;
        private long photoVer = -1;
        private final Runnable loop = new Runnable() {
            @Override public void run() {
                if (!running) return;
                frame();
                // 일정한 간격으로: 그리는 데 걸린 시간만큼 다음 대기를 줄여 프레임 간격이 흔들리지 않게
                long step = scene.lively() ? frameMs : 200, now = SystemClock.uptimeMillis();
                nextAt = Math.max(nextAt + step, now + 4);
                if (nextAt > now + step) nextAt = now + step;
                h.postAtTime(this, nextAt);
            }
        };

        @Override
        public void onCreate(SurfaceHolder holder) {
            super.onCreate(holder);
            // 고르기 화면 미리보기는 진행을 복사해서 따로 돌린다(조각이 두 번 쌓이지 않게)
            Bricks g = Store.bricks(BrickWall.this);
            Font.get(BrickWall.this);
            scene = new BrickScene(isPreview() ? Bricks.load(g.save()) : g, getResources().getDisplayMetrics().density);
            setTouchEventsEnabled(true);
        }

        @Override
        public void onSurfaceChanged(SurfaceHolder holder, int format, int width, int height) {
            super.onSurfaceChanged(holder, format, width, height);
            scene.size(width, height);
            draw();
        }

        @Override
        public void onOffsetsChanged(float xOffset, float yOffset, float xStep, float yStep, int xPixels, int yPixels) {
            if (lastXOff >= 0 && Math.abs(xOffset - lastXOff) > 0.001f) offsetMoves++;
            lastXOff = xOffset;
            scene.xOff = xOffset;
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
                    float slop = android.view.ViewConfiguration.get(BrickWall.this).getScaledTouchSlop() * 1.5f;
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
            if (r == BrickScene.TAP_MENU) {
                Store.save(BrickWall.this);
                try {
                    startActivity(new Intent(BrickWall.this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP));
                } catch (RuntimeException ignored) { }
            } else if (r == BrickScene.TAP_ACT) {
                BrickAudio.get(BrickWall.this).tap(scene.lastCombo, scene.lastPan);
                Store.save(BrickWall.this);
                draw();
            }
        }

        private void start() {
            if (running) return;
            active = this;
            if (!isPreview()) scene.showRecap(Store.catchUp(BrickWall.this));
            long pv = Photo.version(BrickWall.this);
            if (pv != photoVer) {
                photoVer = pv;
                scene.setPhoto(Photo.load(BrickWall.this));
            }
            running = true;
            frameMs = 1000 / Math.max(5, Store.fps(BrickWall.this));
            probe = Store.prefs(BrickWall.this).getBoolean("probe", false);
            if (!probe) scene.probe = null;
            BrickAudio.get(BrickWall.this).warm();
            lastFrame = SystemClock.uptimeMillis();
            nextAt = lastFrame;
            h.post(loop);
        }

        private void stop() {
            if (!running) return;
            running = false;
            h.removeCallbacks(loop);
            Bricks f = Store.bricks(BrickWall.this);
            f.lastSeen = System.currentTimeMillis();
            Store.save(BrickWall.this);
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
                if (scene.tornNow > 0 && !scene.locked) BrickAudio.get(BrickWall.this).tear(scene.tornNow, (float) (scene.b.boatX / Math.max(1, scene.w)));
                else if (scene.hitNow > 0 && !scene.locked) BrickAudio.get(BrickWall.this).hit((float) (scene.b.boatX / Math.max(1, scene.w)));
                if (scene.layerNow && !scene.locked) BrickAudio.get(BrickWall.this).layer();
                if (now - lastSave > 10000) { lastSave = now; Store.save(BrickWall.this); }
            } else {
                // 미리보기 등 두 번째 엔진: 같은 진행을 보되 소리는 내지 않음
                scene.step(dt);
            }
            if (probe) {
                frames++;
                if (now - fpsAt >= 1000) {
                    fps = frames * 1000f / Math.max(1, now - fpsAt);
                    frames = 0;
                    fpsAt = now;
                }
                scene.probe = String.format(java.util.Locale.US, "확인 · xOff %.2f (넘김 %d) · 톡 %s · %.0ffps", scene.xOff, offsetMoves, tapSrc, fps);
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
