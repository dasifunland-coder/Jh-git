package com.jh.idlewarrior;

import android.app.Activity;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.ScrollView;

/**
 * 배경화면판의 메뉴: 떠 있는 창 대신 이 화면에 같은 메뉴(MenuPanel)를 띄운다.
 * 배경화면 위쪽 상태 막대를 톡 치거나, 앱의 '메뉴 열기' 단추로 연다. 닫으면 다시 배경화면으로.
 */
public class WallMenuActivity extends Activity implements MenuPanel.Host {
    private MenuPanel menu;
    private GameState s;
    private long rebirthAskedAt, quietUntil;
    // 메뉴 뒤로 배경화면이 그대로 보이며 싸움이 이어지므로 골드·체력 표시를 1초마다 고친다
    private final android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (SystemClock.uptimeMillis() > quietUntil) menu.refresh(s, null);
            h.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        s = Game.state(this);
        Ui.pixel = s.pixel;
        menu = new MenuPanel(this, this);
        float d = getResources().getDisplayMetrics().density;
        FrameLayout box = new FrameLayout(this);
        int pad = Math.round(10 * d);
        box.setPadding(pad, Math.round(24 * d), pad, Math.round(24 * d));
        box.addView(menu, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER_HORIZONTAL));
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.setBackgroundColor(0x99140E09);   // 뒤로 배경화면(싸우는 전사)이 비친다
        sv.setFitsSystemWindows(true);
        sv.addView(box);
        setContentView(sv);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Game.catchUp(this);
        if (!s.ready) s.update(0);
        menu.refresh(s, s.hasPending() ? s.takePending() : null);
        quietUntil = SystemClock.uptimeMillis() + 4000;
        h.postDelayed(tick, 1000);
    }

    @Override
    protected void onPause() {
        super.onPause();
        h.removeCallbacks(tick);
    }

    @Override
    public void close() { finish(); }

    @Override
    public void act(int id) {
        String m;
        switch (id) {
            case MenuPanel.ROAM:
                s.roam = !s.roam;
                if (!s.roam) s.endTravel();
                m = s.roam ? "이제 배경화면을 돌아다니며 싸워요" : "이제 한자리에서 싸워요";
                break;
            case MenuPanel.SOUND:
                s.sound = !s.sound;
                if (s.sound) Sfx.load(this);
                m = s.sound ? "효과음을 켰어요. 강화·득템·보스 처치 때 소리가 나요 (톡 칠 땐 타격음도). 폰이 무음·진동이면 조용해요" : "효과음을 껐어요";
                break;
            case MenuPanel.HAPTIC:
                s.haptic = !s.haptic;
                m = s.haptic ? "진동을 켰어요 (강화·득템·보스 처치 때 손맛)" : "진동을 껐어요";
                break;
            case MenuPanel.FIELD:
            case MenuPanel.SCOUT:
            case MenuPanel.NOTI:
                m = "배경화면판에서는 늘 바탕화면 전체가 전장이에요";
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
                m = MenuActs.common(s, id);
                if (m == MenuActs.NONE) return;
        }
        // 강화 결과·득템은 그 자리에서 소리·진동을 낸다. 아니면 누름 진동
        if (!Sfx.flush(this, s, false) && !menu.repeating()) Game.vibrate(this, 20);
        Ui.pixel = s.pixel;
        Game.save(this);
        Game.clearIfFine(this);
        WarriorWidget.update(this);
        menu.refresh(s, m);
        quietUntil = SystemClock.uptimeMillis() + 4000;
    }
}
