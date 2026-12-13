package com.jh.claudebuddy;

import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.service.wallpaper.WallpaperService;
import android.view.SurfaceHolder;

/**
 * 라이브 배경화면. 한 번 지정하면 홈 화면과 잠금 화면에 함께 나온다.
 * 보일 때만 초당 10장 그리고 중계 서버를 듣는다. 안 보이면 20초 뒤 연결도 끊어 배터리를 아낀다.
 */
public class BuddyWallpaper extends WallpaperService {
    @Override
    public Engine onCreateEngine() { return new BuddyEngine(); }

    class BuddyEngine extends Engine implements SharedPreferences.OnSharedPreferenceChangeListener {
        final Handler ui = new Handler(Looper.getMainLooper());
        final Brain brain = new Brain();
        final Scene scene = new Scene(brain);
        Feed feed;
        boolean visible, demo;

        final Runnable frame = this::drawFrame;
        final Runnable sleepFeed = () -> { if (!visible && feed != null) feed.stop(); };

        @Override
        public void onCreate(SurfaceHolder holder) {
            super.onCreate(holder);
            setTouchEventsEnabled(false);
            Prefs.sp(BuddyWallpaper.this).registerOnSharedPreferenceChangeListener(this);
            makeFeed();
        }

        void makeFeed() {
            if (feed != null) feed.stop();
            demo = Prefs.demo(BuddyWallpaper.this);
            feed = new Feed(Prefs.server(BuddyWallpaper.this), Prefs.topic(BuddyWallpaper.this),
                    (body, when) -> ui.post(() -> brain.onMessage(body, Math.min(when, System.currentTimeMillis()))));
            if (visible && !demo) feed.start();
        }

        @Override
        public void onSharedPreferenceChanged(SharedPreferences sp, String key) {
            ui.post(this::makeFeed);
        }

        @Override
        public void onVisibilityChanged(boolean v) {
            visible = v;
            ui.removeCallbacks(frame);
            ui.removeCallbacks(sleepFeed);
            if (v) {
                if (!demo) feed.start();
                drawFrame();
            } else {
                ui.postDelayed(sleepFeed, 20_000);
            }
        }

        @Override
        public void onSurfaceChanged(SurfaceHolder holder, int format, int width, int height) {
            super.onSurfaceChanged(holder, format, width, height);
            scene.size(width, height);
            drawFrame();
        }

        @Override
        public Bundle onCommand(String action, int x, int y, int z, Bundle extras, boolean resultRequested) {
            if ("android.wallpaper.tap".equals(action)) scene.tap();
            return null;
        }

        void drawFrame() {
            ui.removeCallbacks(frame);
            long now = System.currentTimeMillis();
            if (demo) brain.demoTick(now);
            SurfaceHolder h = getSurfaceHolder();
            Canvas c = null;
            try {
                c = h.lockCanvas();
                if (c != null) scene.draw(c, now, demo || feed.connected());
            } finally {
                if (c != null) try { h.unlockCanvasAndPost(c); } catch (Exception ignored) {}
            }
            if (visible) ui.postDelayed(frame, 100);
        }

        @Override
        public void onDestroy() {
            ui.removeCallbacksAndMessages(null);
            Prefs.sp(BuddyWallpaper.this).unregisterOnSharedPreferenceChangeListener(this);
            if (feed != null) feed.stop();
            super.onDestroy();
        }
    }
}
