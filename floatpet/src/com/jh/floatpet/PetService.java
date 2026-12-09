package com.jh.floatpet;

import android.app.Notification;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;

import java.util.Random;

/** 다른 앱 위에 펫을 띄우고 돌아다니게 하는 서비스. */
public class PetService extends Service implements MenuPanel.Host {
    public static boolean running;

    private final Handler h = new Handler(Looper.getMainLooper());
    private final Random rnd = new Random();
    private WindowManager wm;
    private PetView pet;
    private WindowManager.LayoutParams lp, mlp;
    private MenuPanel menu;
    private boolean menuShown, touching, dragging, looping;
    private long menuClosedAt, idleUntil, lastFrame, lastTick;
    private float px, py, tx, ty, downX, downY, startX, startY;
    private int sw, sh, size;
    private PetState s;

    private final Runnable loop = new Runnable() {
        @Override public void run() {
            if (!looping) return;
            frame();
            h.postDelayed(this, 33);
        }
    };

    private final BroadcastReceiver screen = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (Intent.ACTION_SCREEN_OFF.equals(i.getAction())) stopLoop();
            else startLoop();
        }
    };

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override
    public void onCreate() {
        super.onCreate();
        running = true;
        Care.channels(this);
        Notification n = new Notification.Builder(this, Care.CH_SERVICE)
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle("몽글이가 화면에 떠 있어요")
                .setContentText("눌러서 앱을 열고 숨길 수 있어요")
                .setContentIntent(Care.openApp(this))
                .setOngoing(true)
                .build();
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(Care.NOTI_SERVICE, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(Care.NOTI_SERVICE, n);
        }

        s = Care.state(this);
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        float d = getResources().getDisplayMetrics().density;
        size = Math.round(128 * d);
        readScreen();

        pet = new PetView(this);
        pet.state = s;
        lp = new WindowManager.LayoutParams(size, size,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.LEFT;
        px = tx = Care.prefs(this).getFloat("px", (sw - size) / 2f);
        py = ty = Care.prefs(this).getFloat("py", sh * 0.55f);
        clamp();
        lp.x = (int) px;
        lp.y = (int) py;
        pet.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, MotionEvent e) { return touch(e); }
        });
        try {
            wm.addView(pet, lp);
        } catch (RuntimeException e) {
            stopSelf();
            return;
        }

        menu = new MenuPanel(this, this);
        mlp = new WindowManager.LayoutParams(Math.min(Math.round(320 * d), sw - Math.round(32 * d)),
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
                PixelFormat.TRANSLUCENT);
        mlp.gravity = Gravity.CENTER;
        menu.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, MotionEvent e) {
                if (e.getActionMasked() == MotionEvent.ACTION_OUTSIDE) { close(); return true; }
                return false;
            }
        });

        IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        f.addAction(Intent.ACTION_SCREEN_ON);
        registerReceiver(screen, f);
        Care.schedule(this);
        startLoop();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        running = false;
        stopLoop();
        try { unregisterReceiver(screen); } catch (RuntimeException ignored) { }
        if (menuShown) try { wm.removeView(menu); } catch (RuntimeException ignored) { }
        if (pet != null) try { wm.removeView(pet); } catch (RuntimeException ignored) { }
        Care.prefs(this).edit().putFloat("px", px).putFloat("py", py).apply();
        Care.save(this);
        super.onDestroy();
    }

    @Override
    public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        readScreen();
        clamp();
        tx = px; ty = py;
        apply();
    }

    private void readScreen() {
        DisplayMetrics m = new DisplayMetrics();
        wm.getDefaultDisplay().getRealMetrics(m);
        sw = m.widthPixels;
        sh = m.heightPixels;
    }

    private void clamp() {
        px = Math.max(0, Math.min(sw - size, px));
        py = Math.max(size * 0.3f, Math.min(sh - size * 1.4f, py));
    }

    private void apply() {
        lp.x = (int) px;
        lp.y = (int) py;
        try { wm.updateViewLayout(pet, lp); } catch (RuntimeException ignored) { }
    }

    private void startLoop() {
        if (looping) return;
        looping = true;
        lastFrame = SystemClock.uptimeMillis();
        lastTick = 0;
        h.post(loop);
    }

    private void stopLoop() {
        looping = false;
        h.removeCallbacks(loop);
    }

    // ---------- 매 프레임 ----------

    private void frame() {
        long now = SystemClock.uptimeMillis();
        float dt = Math.min(0.1f, (now - lastFrame) / 1000f);
        lastFrame = now;

        if (now - lastTick > 15000) {
            lastTick = now;
            int ev = Care.tick(this);
            if (ev != 0) {
                if ((ev & PetState.EV_GROW) != 0) pet.effect("✨");
                if ((ev & ~PetState.EV_WAKE) != 0) Care.vibrateAlert(this);
                if (menuShown) menu.refresh(s, null);
            }
        }

        boolean canWalk = !s.dead && s.stage != PetState.EGG && !s.asleep && !menuShown && !touching;
        if (!canWalk) { pet.moving = false; return; }
        if (now < idleUntil) { pet.moving = false; return; }

        float dx = tx - px, dy = ty - py;
        float dist = (float) Math.hypot(dx, dy);
        float speed = size * (s.sick || s.hunger == 0 ? 0.12f : 0.3f);
        if (dist < 2) {
            if (pet.moving) {
                pet.moving = false;
                idleUntil = now + 2500 + rnd.nextInt(6000);
            } else {
                tx = rnd.nextInt(Math.max(1, sw - size));
                ty = size * 0.3f + rnd.nextInt(Math.max(1, (int) (sh - size * 1.7f)));
            }
            return;
        }
        pet.moving = true;
        pet.facing = dx >= 0 ? 1 : -1;
        float step = Math.min(dist, speed * dt);
        px += dx / dist * step;
        py += dy / dist * step;
        apply();
    }

    // ---------- 터치 ----------

    private boolean touch(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                touching = true; dragging = false;
                downX = e.getRawX(); downY = e.getRawY();
                startX = px; startY = py;
                return true;
            case MotionEvent.ACTION_MOVE:
                float mx = e.getRawX() - downX, my = e.getRawY() - downY;
                if (!dragging && Math.hypot(mx, my) > ViewConfiguration.get(this).getScaledTouchSlop()) dragging = true;
                if (dragging) {
                    px = startX + mx; py = startY + my;
                    clamp();
                    apply();
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                touching = false;
                if (dragging) {
                    dragging = false;
                    tx = px; ty = py;
                    pet.moving = false;
                    idleUntil = SystemClock.uptimeMillis() + 4000;
                    Care.prefs(this).edit().putFloat("px", px).putFloat("py", py).apply();
                } else if (e.getActionMasked() == MotionEvent.ACTION_UP) {
                    toggleMenu();
                }
                return true;
        }
        return false;
    }

    private void toggleMenu() {
        if (menuShown) { close(); return; }
        if (SystemClock.uptimeMillis() - menuClosedAt < 300) return;
        Care.tick(this);
        Care.vibrate(this, 20);
        menu.showActions();
        menu.refresh(s, null);
        // 펫이 가려지지 않도록 카드를 펫 반대편에 둔다
        mlp.gravity = Gravity.CENTER_HORIZONTAL | (py + size / 2f > sh / 2f ? Gravity.TOP : Gravity.BOTTOM);
        mlp.y = Math.round(sh * 0.12f);
        try {
            wm.addView(menu, mlp);
            menuShown = true;
        } catch (RuntimeException ignored) {
        }
    }

    // ---------- MenuPanel.Host ----------

    @Override
    public void close() {
        if (!menuShown) return;
        menuShown = false;
        menuClosedAt = SystemClock.uptimeMillis();
        try { wm.removeView(menu); } catch (RuntimeException ignored) { }
        idleUntil = SystemClock.uptimeMillis() + 1500;
        tx = px; ty = py;
    }

    @Override
    public void act(int id) {
        Care.tick(this);
        String m;
        s.fx = null;
        switch (id) {
            case MenuPanel.FEED: m = s.feed(); break;
            case MenuPanel.SNACK: m = s.snack(); break;
            case MenuPanel.CLEAN: m = s.clean(); break;
            case MenuPanel.MEDICINE: m = s.medicine(); break;
            case MenuPanel.LIGHT: m = s.light(); break;
            case MenuPanel.NEW_EGG:
                s.reset(System.currentTimeMillis());
                m = "새 알이 왔어요! 🥚";
                break;
            case MenuPanel.PLAY:
                m = s.canPlay();
                if (m == null) {
                    Care.vibrate(this, 20);
                    menu.refresh(s, null);
                    menu.startGame();
                    return;
                }
                break;
            default: return;
        }
        after(m);
    }

    @Override
    public void gameDone(boolean won) {
        s.fx = null;
        after(s.played(won));
    }

    private void after(String m) {
        if (s.fx != null) { pet.effect(s.fx); Care.vibrate(this, 40); }
        else Care.vibrate(this, 15);
        Care.save(this);
        Care.clearIfFine(this);
        menu.refresh(s, m);
    }
}
