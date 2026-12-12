package com.jh.idlewarrior;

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

/** 다른 앱 위에 전투 장면을 띄우고 실시간으로 진행하는 서비스. */
public class WarriorService extends Service implements MenuPanel.Host {
    public static boolean running, fighting;

    private final Handler h = new Handler(Looper.getMainLooper());
    private WindowManager wm;
    private BattleView view;
    private WindowManager.LayoutParams lp, mlp;
    private MenuPanel menu;
    private boolean menuShown, dragging;
    private long menuClosedAt, lastFrame, lastSave, lastMenuRefresh, rebirthAskedAt;
    private float px, py, downX, downY, startX, startY, goX, goY;
    private boolean roaming;
    // 바탕화면 전장: 화면 전체를 덮는 투명 창 (터치는 통과)
    private FieldView field;
    private float[] gridPts;
    private final int[] locA = new int[2], locB = new int[2];
    private long wallReadAt;
    private boolean fieldBusy;
    // 바탕화면 전장: 전투 장면은 바탕화면(전장 창)에서 벌어지고, 전투 창은 작은 상태 막대(pill)가 된다.
    // spX·spY는 전사의 발 위치(화면 좌표), su는 장면 1단위의 픽셀 수, qx·qy·pw·ph는 상태 막대의 자리와 크기
    private boolean desk;
    private float spX, spY, su, qx, qy;
    private int pw, ph, deskFrame;
    // 작게 접기: 꾹 누르면 작은 아이콘으로 줄어들고, 아이콘을 누르면 다시 펼쳐진다
    private boolean mini, longFired;
    private int fullW, fullH, miniSize;
    private float miniTravel;
    private final Runnable longPress = new Runnable() {
        @Override public void run() {
            if (dragging) return;
            longFired = true;
            Game.vibrate(WarriorService.this, 35);
            setMini(!mini);
        }
    };
    private final java.util.Random rnd = new java.util.Random();
    private int sw, sh, vw, vh;
    private GameState s;

    private final Runnable loop = new Runnable() {
        @Override public void run() {
            if (!fighting) return;
            frame();
            // 배터리가 적으면(밤) 조금 느긋하게 그린다
            h.postDelayed(this, s.lowBattery() ? 70 : 50);
        }
    };

    private final BroadcastReceiver screen = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (Intent.ACTION_SCREEN_OFF.equals(i.getAction())) { s.recapMark(System.currentTimeMillis()); stopLoop(); }
            else if (Intent.ACTION_SCREEN_ON.equals(i.getAction())) { startLoop(); s.recapMake(System.currentTimeMillis()); }
        }
    };
    private String[] gridIds;
    private int[] gridHint;
    private long phoneAt, drainAt;

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override
    public void onCreate() {
        super.onCreate();
        running = true;
        Game.channels(this);
        Notification n = new Notification.Builder(this, Game.CH_SERVICE)
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle("떠돌이 전사가 싸우는 중이에요")
                .setContentText("눌러서 앱을 열고 숨길 수 있어요")
                .setContentIntent(Game.openApp(this))
                .setOngoing(true)
                .build();
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(Game.NOTI_SERVICE, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(Game.NOTI_SERVICE, n);
        }

        s = Game.state(this);
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        float d = getResources().getDisplayMetrics().density;
        vw = Math.round(BattleView.W * 1.05f * d);
        vh = Math.round(BattleView.H * 1.05f * d);
        fullW = vw; fullH = vh; miniSize = Math.round(60 * d);
        readScreen();
        su = Math.min(fullW / BattleView.W, fullH / BattleView.H);
        pw = Math.round(BattleView.PILL_W * 1.15f * d); ph = Math.round(BattleView.PILL_H * 1.15f * d);
        qx = Game.prefs(this).getFloat("qx", (sw - pw) / 2f);
        qy = Game.prefs(this).getFloat("qy", sh * 0.06f);

        view = new BattleView(this);
        view.state = s;
        lp = new WindowManager.LayoutParams(vw, vh,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.LEFT;
        px = Game.prefs(this).getFloat("px", (sw - vw) / 2f);
        py = Game.prefs(this).getFloat("py", sh * 0.6f);
        clamp();
        lp.x = (int) px;
        lp.y = (int) py;
        view.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, MotionEvent e) { return touch(e); }
        });
        // 전장 창을 먼저 붙여 전투 창 아래에 깔리게 한다
        field = new FieldView(this);
        field.state = s;
        field.battle = view;
        field.setVisibility(View.GONE);
        WindowManager.LayoutParams flp = new WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        flp.gravity = Gravity.TOP | Gravity.LEFT;
        flp.alpha = 0.8f;   // 이보다 진하면 안드로이드 12부터 아래 화면으로 터치가 통과하지 않는다
        if (Build.VERSION.SDK_INT >= 28) flp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        try { wm.addView(field, flp); } catch (RuntimeException e) { field = null; }
        // 아이콘 자리를 모를 때 쓰는 어림 자리: 흔한 홈 화면 배치(가로 4칸)
        gridPts = new float[4 * 5 * 2];
        for (int i = 0; i < 20; i++) { gridPts[i * 2] = (i % 4 + 0.5f) / 4f; gridPts[i * 2 + 1] = 0.14f + (i / 4) * 0.155f; }
        // 기본판은 어떤 앱 아이콘인지 모르므로 자리마다 던전을 하나씩 둔다 (테마는 자리로 정해진다)
        gridIds = new String[20];
        gridHint = new int[20];
        for (int i = 0; i < 20; i++) { gridIds[i] = "g" + i; gridHint[i] = -1; }
        try {
            wm.addView(view, lp);
        } catch (RuntimeException e) {
            stopSelf();
            return;
        }
        if (Game.prefs(this).getBoolean("mini", false)) setMini(true);

        menu = new MenuPanel(this, this);
        mlp = new WindowManager.LayoutParams(Math.min(Math.round(340 * d), sw - Math.round(24 * d)),
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
                PixelFormat.TRANSLUCENT);
        menu.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, MotionEvent e) {
                if (e.getActionMasked() == MotionEvent.ACTION_OUTSIDE) { close(); return true; }
                return false;
            }
        });

        IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        f.addAction(Intent.ACTION_SCREEN_ON);
        registerReceiver(screen, f);
        Game.schedule(this);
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
        if (view != null) try { wm.removeView(view); } catch (RuntimeException ignored) { }
        if (field != null) try { wm.removeView(field); } catch (RuntimeException ignored) { }
        s.fieldLive = false;
        if (pool != null) { pool.release(); pool = null; }
        if (desk) { px = spX - fullW * GameState.WX / BattleView.W; py = spY - fullH * GameState.GROUND / BattleView.H; }
        Game.prefs(this).edit().putFloat("px", px).putFloat("py", py).putFloat("qx", qx).putFloat("qy", qy).apply();
        super.onDestroy();
    }

    @Override
    public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        readScreen();
        clamp();
        clampSpot();
        apply();
    }

    private void readScreen() {
        DisplayMetrics m = new DisplayMetrics();
        wm.getDefaultDisplay().getRealMetrics(m);
        sw = m.widthPixels;
        sh = m.heightPixels;
    }

    private void clamp() {
        if (desk) {
            qx = Math.max(0, Math.min(sw - pw, qx));
            qy = Math.max(0, Math.min(sh - ph, qy));
            return;
        }
        px = Math.max(-vw * 0.2f, Math.min(sw - vw * 0.8f, px));
        py = Math.max(vh * 0.3f, Math.min(sh - vh * 1.4f, py));
    }

    /** 바탕화면 전장에서 전투 장면이 화면 밖으로 나가지 않게 전사의 발 위치를 묶는다. */
    private void clampSpot() {
        spX = Math.max(70 * su, Math.min(sw - 70 * su, spX));
        spY = Math.max(110 * su, Math.min(sh - 34 * su, spY));
    }

    /** 바탕화면 전장으로 바꾸거나(창은 상태 막대가 된다) 창 안 전투로 되돌린다. 전사는 있던 자리에서 그대로 이어 싸운다. */
    private void setDesk(boolean on) {
        if (desk == on) return;
        float kx = GameState.WX / BattleView.W, ky = GameState.GROUND / BattleView.H;
        if (on) {
            spX = px + fullW * kx; spY = py + fullH * ky;
            clampSpot();
            desk = true;
            view.pill = true;
            lp.width = pw; lp.height = ph;
            roaming = false;
        } else {
            desk = false;
            view.pill = false;
            vw = fullW; vh = fullH;
            px = spX - fullW * kx; py = spY - fullH * ky;
            lp.width = vw; lp.height = vh;
            roaming = false;
        }
        clamp();
        apply();
        view.invalidate();
    }

    private void apply() {
        lp.x = (int) (desk ? qx : px);
        lp.y = (int) (desk ? qy : py);
        try { wm.updateViewLayout(view, lp); } catch (RuntimeException ignored) { }
    }

    /** 창을 작은 아이콘 크기로 줄이거나 원래 크기로 되돌린다. 가운데 자리는 그대로 둔다. */
    private void setMini(boolean on) {
        if (mini == on) return;
        if (on) close();
        if (on && desk) setDesk(false);
        float cx = px + vw / 2f, cy = py + vh / 2f;
        mini = on;
        view.mini = on;
        vw = on ? miniSize : fullW;
        vh = on ? miniSize : fullH;
        px = cx - vw / 2f; py = cy - vh / 2f;
        clamp();
        lp.width = vw; lp.height = vh;
        apply();
        view.invalidate();
        Game.prefs(this).edit().putBoolean("mini", on).putFloat("px", px).putFloat("py", py).apply();
    }

    private void startLoop() {
        if (fighting) return;
        // 화면이 꺼져 있던 동안의 보상을 먼저 계산한다
        Game.catchUp(this);
        fighting = true;
        lastFrame = SystemClock.uptimeMillis();
        h.post(loop);
    }

    private void stopLoop() {
        if (!fighting) return;
        fighting = false;
        h.removeCallbacks(loop);
        s.lastSeen = System.currentTimeMillis();
        Game.save(this);
    }

    // ---------- 매 프레임 ----------

    private void frame() {
        long now = SystemClock.uptimeMillis();
        double dt = Math.min(0.2, (now - lastFrame) / 1000.0);
        lastFrame = now;
        s.update(dt);
        s.touch(System.currentTimeMillis());

        roam((float) dt);
        updateField(now);
        deskWorld(now);
        playSounds(now);

        int ev = s.events;
        s.events = 0;
        if ((ev & (GameState.EV_ITEM | GameState.EV_STAGE)) != 0) Game.vibrate(this, 30);
        if ((ev & GameState.EV_HUNGRY) != 0) Game.notifyCare(this, "전사가 배고파서 힘을 못 써요! 고기를 먹여 주세요 🍖");

        if (now - lastSave > 10000) {
            lastSave = now;
            Game.save(this);
        }
        if (menuShown && now - lastMenuRefresh > 1000) {
            lastMenuRefresh = now;
            menu.refresh(s, null);
        }
    }

    /** 바탕화면 전장을 보일지 정하고, 전투 창 위치와 배경화면 색을 알려 준다. */
    private void updateField(long now) {
        if (field == null) { s.fieldLive = false; return; }
        // 아이콘 연동이 켜져 있으면 홈 화면에서만, 아니면 접혀 있지 않은 동안 늘 보인다
        boolean show = s.field && !mini && (!IconScout.on || IconScout.home);
        if (show != (field.getVisibility() == View.VISIBLE)) {
            field.setVisibility(show ? View.VISIBLE : View.GONE);
            if (show) field.invalidate();
        }
        // 바탕화면이 보이는 동안에는 전투가 바탕화면에서 벌어지고, 다른 앱을 쓰거나 접으면 창 안으로 돌아온다
        if (show != desk) setDesk(show);
        s.fieldLive = show;
        if (!show) { fieldBusy = false; IconScout.quiet = true; IconScout.busyRect = null; s.fieldIds = null; s.sceneTop = -30; return; }
        float[] p = IconScout.on ? IconScout.pts : null;
        String[] ids = IconScout.on ? IconScout.ids : null;
        int[] hints = IconScout.on ? IconScout.hints : null;
        if (p != null && (ids == null || hints == null || ids.length != p.length / 2 || hints.length != ids.length)) { ids = null; hints = null; }
        s.fieldPts = p != null ? p : gridPts;
        s.fieldIds = p != null ? ids : gridIds;
        s.fieldHint = p != null ? hints : gridHint;
        field.getLocationOnScreen(locB);
        s.sceneTop = -(spY - GameState.GROUND * su) / su;
        field.scene = true;
        field.unit = su;
        field.winX = spX - locB[0] - GameState.WX * su;
        field.winY = spY - locB[1] - GameState.GROUND * su;
        field.scrW = sw; field.scrH = sh; field.offX = locB[0]; field.offY = locB[1];
        // 싸우거나 걷는 동안은 매 프레임, 조용히 서 있을 때는 네 프레임에 한 번만 다시 그린다 (배터리)
        boolean busy = FieldView.busy(s);
        boolean lively = busy || fieldBusy || s.travel || !s.mons.isEmpty() || !s.fxs.isEmpty() || !s.corpses.isEmpty() || !s.pops.isEmpty()
                || s.time - s.atkAnim < 1 || s.ev != null || s.dead || s.recapOn() || !s.nchests.isEmpty();
        if (lively || (++deskFrame & 3) == 0) field.invalidate();
        IconScout.quiet = !busy;   // 아이콘 그림을 찍을 때 달려오는 몬스터가 같이 찍히지 않게
        IconScout.busyRect = new float[]{(spX - 110 * su) / sw, (spY - 120 * su) / sh, (spX + 110 * su) / sw, (spY + 24 * su) / sh};
        fieldBusy = busy;
        if (now - wallReadAt > 30000 || wallReadAt == 0) {
            wallReadAt = now;
            if (Build.VERSION.SDK_INT >= 27) {
                try {
                    android.app.WallpaperColors wc = android.app.WallpaperManager.getInstance(this).getWallpaperColors(android.app.WallpaperManager.FLAG_SYSTEM);
                    if (wc != null) {
                        int col = wc.getPrimaryColor().toArgb();
                        field.tint = col | 0xFF000000;
                        field.darkWall = (0.299 * ((col >> 16) & 255) + 0.587 * ((col >> 8) & 255) + 0.114 * (col & 255)) < 110;
                    }
                } catch (RuntimeException ignored) { }
            }
        }
    }

    /**
     * 바탕화면 특화 기능의 바깥 정보를 게임에 넣는다:
     * 폰 상태(배터리·충전·시각, 1분마다), 연동판에서 센 앱 연 횟수와 알림(2초마다), 화면을 켠 뒤의 요약 시작 시점.
     */
    private void deskWorld(long now) {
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
        if (now - drainAt > 2000) {
            drainAt = now;
            for (java.util.Map.Entry<String, Integer> e : IconScout.takeOpens().entrySet()) s.dunOpen(e.getKey(), IconScout.themeHint(e.getKey()), e.getValue());
            int[] ev;
            while ((ev = NotiScout.poll()) != null) { if (ev[0] == 0) s.notiPosted(ev[1]); else s.notiRemoved(ev[1]); }
        }
        // 화면을 켠 뒤 잠금이 풀리고 전투가 보일 때 요약을 시작한다
        GameState.Recap r = s.recap;
        if (r != null && r.startAt < 0 && !mini) {
            android.app.KeyguardManager km = (android.app.KeyguardManager) getSystemService(KEYGUARD_SERVICE);
            if (km == null || !km.isKeyguardLocked()) { r.startAt = s.time + 0.4; if (field != null) field.invalidate(); }
        }
    }

    /** 전사가 이동하려 하면 새 자리를 골라 창을 그쪽으로 조금씩 옮긴다. */
    private void roam(float dt) {
        if (!s.travel) { roaming = false; miniTravel = 0; return; }
        if (mini) {   // 접혀 있을 때는 자리를 옮기지 않고 잠깐 걷는 시늉만 한다
            miniTravel += dt;
            if (miniTravel > 1.2f) { miniTravel = 0; roaming = false; s.endTravel(); }
            return;
        }
        if (menuShown) return;   // 메뉴를 보는 동안에는 기다린다
        if (desk) { roamDesk(dt); return; }
        if (dragging) return;   // 손으로 잡고 있는 동안에는 기다린다
        if (!roaming) {
            // 너무 가까운 곳은 피해서 화면 안의 새 자리를 고른다
            for (int i = 0; i < 8; i++) {
                goX = -vw * 0.1f + rnd.nextFloat() * (sw - vw * 0.8f);
                goY = vh * 0.5f + rnd.nextFloat() * (sh - vh * 2.2f);
                if (Math.hypot(goX - px, goY - py) > sw * 0.3f) break;
            }
            roaming = true;
            runT = 0;
        }
        float dx = goX - px, dy = goY - py;
        float dist = (float) Math.hypot(dx, dy), step = runSpeed(dt, 300);
        if (Math.abs(dx) > 2) s.face = dx > 0 ? 1 : -1;
        if (dist <= step) {
            px = goX; py = goY;
            roaming = false;
            s.endTravel();
            Game.prefs(this).edit().putFloat("px", px).putFloat("py", py).apply();
        } else {
            px += dx / dist * step; py += dy / dist * step;
        }
        clamp();
        apply();
    }

    private float runT;

    /** 이동은 달리기: 0.3초 만에 최고 속도(초당 top dp)까지 붙는다. */
    private float runSpeed(float dt, float top) {
        runT += dt;
        float k = Math.min(1, 0.35f + runT / 0.3f * 0.65f);
        return top * k * getResources().getDisplayMetrics().density * dt;
    }

    /** 바탕화면 전장: 전사가 다른 아이콘 밑으로 걸어간다. 도착하면 그 자리에서 다시 싸운다. */
    private void roamDesk(float dt) {
        if (!roaming) {
            float[] p = s.fieldPts;
            float bestX = spX, bestY = spY;
            float d = getResources().getDisplayMetrics().density;
            for (int i = 0; i < 10; i++) {
                float gx, gy;
                if (p != null && p.length >= 2) {
                    int k = rnd.nextInt(p.length / 2);
                    gx = p[k * 2] * sw; gy = p[k * 2 + 1] * sh + 64 * d;   // 아이콘 바로 밑에 선다
                } else {
                    gx = rnd.nextFloat() * sw; gy = rnd.nextFloat() * sh;
                }
                gx = Math.max(70 * su, Math.min(sw - 70 * su, gx));
                gy = Math.max(110 * su, Math.min(sh - 34 * su, gy));
                bestX = gx; bestY = gy;
                double dist = Math.hypot(gx - spX, gy - spY);
                if (dist > sw * 0.2f && dist < sw * 0.75f) break;
            }
            goX = bestX; goY = bestY;
            roaming = true;
            runT = 0;
        }
        float dx = goX - spX, dy = goY - spY;
        float dist = (float) Math.hypot(dx, dy), step = runSpeed(dt, 230);
        if (Math.abs(dx) > 2) s.face = dx > 0 ? 1 : -1;
        if (dist <= step) {
            spX = goX; spY = goY;
            roaming = false;
            s.endTravel();
        } else {
            spX += dx / dist * step; spY += dy / dist * step;
        }
    }

    // ---------- 효과음 ----------

    private android.media.SoundPool pool;
    private final int[] snd = new int[14];
    private long lastHitSound;
    private static final String[] SND = {"s_hit1", "s_hit2", "s_hit3", "s_crit", "s_kill", "s_coin", "s_level", "s_skill", "s_boss",
            "s_fever", "s_down", "s_slam", "s_goal", "s_shot"};

    private void loadSounds() {
        if (pool != null) return;
        pool = new android.media.SoundPool.Builder().setMaxStreams(6)
                .setAudioAttributes(new android.media.AudioAttributes.Builder()
                        .setUsage(android.media.AudioAttributes.USAGE_GAME)
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                .build();
        for (int i = 0; i < SND.length; i++) {
            int id = getResources().getIdentifier(SND[i], "raw", getPackageName());
            snd[i] = id == 0 ? 0 : pool.load(this, id, 1);
        }
    }

    private void play(int i, float vol) {
        if (pool != null && snd[i] != 0) pool.play(snd[i], vol, vol, 1, 0, 0.92f + rnd.nextFloat() * 0.16f);
    }

    /** 전투에서 생긴 소리 신호를 한 프레임에 종류별로 한 번씩만 낸다. 메뉴를 볼 때나 꺼 두었을 때는 조용하다. */
    private void playSounds(long now) {
        int f = s.sfx;
        s.sfx = 0;
        if (!s.sound || f == 0) return;
        loadSounds();
        // 타격음은 너무 촘촘하면 시끄러우므로 0.11초에 한 번까지만
        if ((f & (GameState.SFX_HIT | GameState.SFX_CRIT)) != 0 && now - lastHitSound > 110) {
            lastHitSound = now;
            if ((f & GameState.SFX_CRIT) != 0) play(3, 0.5f); else play(rnd.nextInt(3), 0.35f);
        }
        if ((f & GameState.SFX_KILL) != 0 && rnd.nextInt(3) == 0) play(4, 0.3f);
        if ((f & GameState.SFX_COIN) != 0) play(5, 0.5f);
        if ((f & GameState.SFX_LEVEL) != 0) play(6, 0.6f);
        if ((f & GameState.SFX_SKILL) != 0) play(7, 0.5f);
        if ((f & GameState.SFX_BOSS) != 0) play(8, 0.6f);
        if ((f & GameState.SFX_FEVER) != 0) play(9, 0.6f);
        if ((f & GameState.SFX_DOWN) != 0) play(10, 0.6f);
        if ((f & GameState.SFX_SLAM) != 0) play(11, 0.45f);
        if ((f & GameState.SFX_GOAL) != 0) play(12, 0.7f);
        if ((f & GameState.SFX_SHOT) != 0 && rnd.nextInt(2) == 0) play(13, 0.25f);
    }

    // ---------- 터치 ----------

    private boolean touch(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                dragging = false; longFired = false;
                h.removeCallbacks(longPress);
                if (!menuShown) h.postDelayed(longPress, 480);
                downX = e.getRawX(); downY = e.getRawY();
                startX = desk ? qx : px; startY = desk ? qy : py;
                return true;
            case MotionEvent.ACTION_MOVE:
                float mx = e.getRawX() - downX, my = e.getRawY() - downY;
                if (longFired) return true;
                if (!dragging && Math.hypot(mx, my) > ViewConfiguration.get(this).getScaledTouchSlop()) { dragging = true; h.removeCallbacks(longPress); }
                if (dragging) {
                    if (desk) { qx = startX + mx; qy = startY + my; } else { px = startX + mx; py = startY + my; }
                    clamp();
                    apply();
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                h.removeCallbacks(longPress);
                if (longFired) { longFired = false; dragging = false; return true; }
                if (dragging) {
                    dragging = false;
                    Game.prefs(this).edit().putFloat("px", px).putFloat("py", py).putFloat("qx", qx).putFloat("qy", qy).apply();
                } else if (e.getActionMasked() == MotionEvent.ACTION_UP && mini) {
                    Game.vibrate(this, 20);
                    setMini(false);
                } else if (e.getActionMasked() == MotionEvent.ACTION_UP) {
                    // 상태 막대의 '톡!' 단추: 바탕화면에 뜬 깜짝 이벤트를 받는다
                    if (desk) {
                        GameState.Ev ev = s.ev;
                        if (ev != null && view.pillEventHit(e.getX()) && s.tap(ev.x, ev.y)) Game.vibrate(this, 30);
                        else toggleMenu();
                        return true;
                    }
                    // 깜짝 이벤트를 맞혔으면 보상을 주고, 아니면 메뉴를 연다
                    float u = Math.min(view.getWidth() / BattleView.W, view.getHeight() / BattleView.H);
                    if (u > 0 && s.tap(e.getX() / u, e.getY() / u)) Game.vibrate(this, 30);
                    else toggleMenu();
                }
                return true;
        }
        return false;
    }

    private void toggleMenu() {
        if (menuShown) { close(); return; }
        if (SystemClock.uptimeMillis() - menuClosedAt < 300) return;
        Game.vibrate(this, 20);
        menu.refresh(s, s.hasPending() ? s.takePending() : null);
        lastMenuRefresh = SystemClock.uptimeMillis() + 4000;
        // 전투 장면이 가려지지 않도록 카드를 반대편에 둔다
        float cy = desk ? qy + ph / 2f : py + vh / 2f;
        mlp.gravity = Gravity.CENTER_HORIZONTAL | (cy > sh / 2f ? Gravity.TOP : Gravity.BOTTOM);
        mlp.y = Math.round(sh * 0.08f);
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
    }

    @Override
    public void act(int id) {
        String m;
        switch (id) {
            case MenuPanel.FEED: m = s.feed(); break;
            case MenuPanel.CHEER: m = s.cheer(); break;
            case MenuPanel.UP_ATK: m = s.upgrade(0); break;
            case MenuPanel.UP_HP: m = s.upgrade(1); break;
            case MenuPanel.UP_CRIT: m = s.upgrade(2); break;
            case MenuPanel.UP_SPD: m = s.upgrade(3); break;
            case MenuPanel.UP_CDMG: m = s.upgrade(4); break;
            case MenuPanel.UP_GOLD: m = s.upgrade(5); break;
            case MenuPanel.UP_REGEN: m = s.upgrade(6); break;
            case MenuPanel.BUYN:
                s.buyN = s.buyN == 1 ? 10 : s.buyN == 10 ? 100 : s.buyN == 100 ? 0 : 1;
                m = "훈련을 한 번에 " + (s.buyN == 0 ? "살 수 있는 만큼" : s.buyN + "단계씩") + " 올려요";
                break;
            case MenuPanel.FIELD:
                s.field = !s.field;
                m = s.field ? "몬스터가 아이콘에서 튀어나오고, 전사가 가끔 뛰쳐나가 맞붙어요" : "바탕화면 전장을 껐어요";
                break;
            case MenuPanel.SCOUT:
                if (IconScout.on) { m = "아이콘 연동이 켜져 있어요. 끄려면 설정 > 접근성에서 꺼 주세요"; break; }
                try {
                    startActivity(new Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    close();
                    m = null;
                } catch (RuntimeException e) { m = "설정 > 접근성에서 '떠돌이 전사 · 아이콘 연동'을 켜 주세요"; }
                break;
            case MenuPanel.RELIC_FIND: m = s.relicFind(); break;
            case MenuPanel.TREE_RESET: m = s.treeReset(); break;
            case MenuPanel.PIXEL:
                s.pixel = !s.pixel;
                m = s.pixel ? "도트 그래픽을 켰어요" : "원래 그림으로 돌아왔어요";
                break;
            case MenuPanel.PHONE:
                s.phoneSky = !s.phoneSky;
                m = s.phoneSky ? "폰 상태가 날씨가 돼요: 배터리가 적으면 밤, 충전 중엔 모닥불 휴식" : "폰 상태 날씨를 껐어요";
                break;
            case MenuPanel.NOTI:
                if (!NotiScout.available(this)) { m = "알림 상자는 아이콘 연동판에서만 쓸 수 있어요"; break; }
                if (NotiScout.on) { s.notiOn = !s.notiOn; m = s.notiOn ? "알림이 오면 보물 상자가 떨어져요" : "알림 상자를 껐어요"; break; }
                try {
                    startActivity(new Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    close();
                    m = null;
                } catch (RuntimeException e) { m = "설정 > 알림 > 기기 및 앱 알림에서 '떠돌이 전사'를 허용해 주세요"; }
                break;
            case MenuPanel.EVT:
                s.eventsOn = !s.eventsOn;
                if (!s.eventsOn) s.ev = null;
                m = s.eventsOn ? "깜짝 이벤트가 가끔 나타나요. 톡 건드리면 보상!" : "깜짝 이벤트를 껐어요";
                break;
            case MenuPanel.SOUND:
                s.sound = !s.sound;
                if (s.sound) loadSounds();
                m = s.sound ? "효과음을 켰어요" : "효과음을 껐어요";
                break;
            case MenuPanel.ROAM:
                s.roam = !s.roam;
                if (!s.roam) { s.endTravel(); roaming = false; }
                m = s.roam ? "이제 화면 안을 돌아다니며 싸워요" : "이제 한자리에서 싸워요";
                break;
            case MenuPanel.REBIRTH:
                // 되돌릴 수 없으므로 4초 안에 두 번 눌러야 실행한다
                if (s.rebirthGain() > 0 && SystemClock.uptimeMillis() - rebirthAskedAt > 4000) {
                    rebirthAskedAt = SystemClock.uptimeMillis();
                    m = "레벨·골드·장비가 초기화돼요. 한 번 더 누르면 환생합니다!";
                } else {
                    rebirthAskedAt = 0;
                    m = s.rebirth();
                }
                break;
            default:
                if (id >= MenuPanel.ENH0 && id < MenuPanel.ENH0 + 3) m = s.enhance(id - MenuPanel.ENH0);
                else if (id >= MenuPanel.ALLY0 && id < MenuPanel.ALLY0 + 3) m = s.allyUp(id - MenuPanel.ALLY0);
                else if (id >= MenuPanel.JOB0 && id < MenuPanel.JOB0 + 4) m = s.setJob(id - MenuPanel.JOB0);
                else if (id >= MenuPanel.RELIC0 && id < MenuPanel.RELIC0 + GameState.RELIC.length) m = s.relicUp(id - MenuPanel.RELIC0);
                else if (id >= MenuPanel.TREE0 && id < MenuPanel.TREE0 + GameState.NODE.length) m = s.treeUp(id - MenuPanel.TREE0);
                else return;
        }
        // 누르고 있어서 반복되는 훈련은 처음 한 번만 진동한다
        if (!menu.repeating()) Game.vibrate(this, 20);
        Game.save(this);
        Game.clearIfFine(this);
        menu.refresh(s, m);
        lastMenuRefresh = SystemClock.uptimeMillis() + 4000;
    }
}
