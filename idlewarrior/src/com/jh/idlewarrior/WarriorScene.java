package com.jh.idlewarrior;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;

/**
 * 배경화면 한 장면을 혼자 다 하는 클래스(종이 벽지 연결 규칙 2-2). 엔진은 프레임·보임/안 보임·터치만 넘긴다.
 * 이 앱의 WarriorWall도, 모음 앱의 다리(Bridge)도 이것 하나만 쥐고 부른다.
 *  - 그림·톡 판정은 WallScene, 정산·저장은 Store, 소리는 Sfx(정적)
 *  - preview = 배경화면 고르기 미리보기: 진행을 복사해서 돌리고 저장·정산·소리는 하지 않는다
 */
public final class WarriorScene {
    public static final int TAP_NONE = 0, TAP_ACT = 1, TAP_MENU = 2;

    private final Context app;
    private final boolean preview;
    final GameState s;
    final WallScene scene;
    private long lastSave, powerAt;
    private float lastXOff = -1;
    /** 잠금화면 위인지(엔진이 알려 준다). 잠금화면에선 톡·소리 안 함 */
    public boolean locked;

    public WarriorScene(Context c, boolean preview) {
        app = c.getApplicationContext();
        this.preview = preview;
        GameState real = Store.idlewarrior(app);
        s = preview ? Store.copy(real) : real;
        scene = new WallScene(app, s);
        loadPrefs();
    }

    public void size(int w, int h) {
        scene.setBand(Game.prefs(app).getInt("wallBand", 1));
        scene.size(w, h);
        scene.layout();
    }

    /** 런처 페이지 넘김(0~1)과 한 쪽 폭(모르면 0) */
    public void offsets(float xOff, float xStep) { scene.offsets(xOff, xStep); lastXOff = xOff; }

    /** 페이지 위치만 아는 엔진용(모음 앱). 한 쪽 폭은 5쪽으로 어림한다 */
    public void offset(float xOff) {
        if (xOff == lastXOff) return;
        offsets(xOff, 0.25f);
    }

    /** 옆으로 넘기는 손짓(런처가 페이지 위치를 안 알려 줄 때). dir +1 다음 쪽 */
    public void swipe(int dir) { scene.swipe(dir); }

    /** 화면에 보이기 시작: 밀린 시간 정산·요약·하루 첫 출석 */
    public void show() {
        loadPrefs();
        if (preview) {
            if (!s.ready) s.update(0);
            return;
        }
        showRecap(Store.catchUp(app));
        if (!s.ready) s.update(0);
        if (s.attend(System.currentTimeMillis()) != null) Store.save(app);
        Sfx.load(app);
        powerAt = 0;
    }

    /** 안 보이게 됨: 저장하고 멈춘다 */
    public void hide() {
        s.fieldLive = false;
        if (preview) return;
        s.lastSeen = System.currentTimeMillis();
        Store.save(app);
    }

    public void showRecap(String text) { scene.showRecap(text); }

    /** 실기 확인 모드 문구(null이면 숨김) */
    public void probe(String text) { scene.probe = text; }

    /**
     * 한 프레임. active = 지금 게임을 진행시키는 엔진인지(미리보기와 실제 배경화면이 겹치면 실제 쪽만).
     * active가 아니면 그림 위치만 맞춘다.
     */
    public void step(double dt, boolean active) {
        if (!active) { scene.layout(); return; }
        scene.locked = locked;
        power();
        scene.step(dt);
        if (preview) { s.sfx = 0; s.events = 0; return; }
        // 보이는 동안만 소리·진동. 잦은 타격음은 톡 친 직후에만, 잠금화면에선 안 냄
        if (locked) s.sfx = 0;
        else Sfx.flush(app, s, true);
        savePrefs();
        s.events = 0;
        long now = System.currentTimeMillis();
        if (now - lastSave > 10000) { lastSave = now; Store.save(app); }
    }

    public void draw(Canvas c) { if (scene.w > 0) scene.draw(c); }

    /** 움직임이 많아 프레임을 다 써야 하면 true. false면 엔진이 느리게(약 5~8fps) 그려도 된다 */
    public boolean lively() { return scene.lively(); }

    /** 배터리가 적거나 뜨거워 가볍게 그리는 중인지 */
    public boolean lite() { return scene.back.lite; }

    /** 톡 한 번 (화면 좌표). TAP_MENU면 엔진이 게임 화면(메뉴)을 연다 */
    public int tap(float x, float y) {
        int r = scene.tap(x, y);
        if (r == WallScene.TAP_MENU) {
            scene.menuOpened();
            if (!preview) { savePrefs(); Store.save(app); }
            return TAP_MENU;
        }
        if (r == WallScene.TAP_HIT) {
            if (!preview && !locked) { Sfx.tapped(); Game.vibrate(app, 12); }
            return TAP_ACT;
        }
        return TAP_NONE;   // 전사가 그쪽으로 달려가는 톡(TAP_MOVE)은 소리 없이 장면만 바뀐다
    }

    /** 주기 저장 */
    public void save() { if (!preview) Store.save(app); }

    public int width() { return scene.w; }

    // ---------- 앱 설정(안내 단계·전장 높이·절전) ----------

    private void loadPrefs() {
        SharedPreferences pr = Game.prefs(app);
        scene.setBand(pr.getInt("wallBand", 1));
        scene.tut = pr.getInt("wallTut", 0);
        scene.back.order = new int[]{0, 1, 2, 3, 4};
    }

    /** 앱에서 설정을 바꿨을 때 다시 읽는다 */
    public void reloadPrefs() { loadPrefs(); }

    private void savePrefs() {
        if (!scene.dirty) return;
        scene.dirty = false;
        Game.prefs(app).edit().putInt("wallTut", scene.tut).apply();
    }

    /** 절전 모드·발열이면 가볍게: 프레임을 줄이고 구름·날씨 알갱이를 뺀다. 앱에서 늘 가볍게로 고를 수도 있다 */
    private void power() {
        long now = android.os.SystemClock.uptimeMillis();
        if (now - powerAt < 5000 && powerAt != 0) return;
        powerAt = now;
        boolean lite = Game.prefs(app).getBoolean("liteGfx", false);
        android.os.PowerManager pm = (android.os.PowerManager) app.getSystemService(Context.POWER_SERVICE);
        if (pm != null) {
            if (pm.isPowerSaveMode()) lite = true;
            if (android.os.Build.VERSION.SDK_INT >= 29 && pm.getCurrentThermalStatus() >= android.os.PowerManager.THERMAL_STATUS_MODERATE) lite = true;
        }
        scene.back.lite = lite;
        s.liteSwarm = lite;
    }
}
