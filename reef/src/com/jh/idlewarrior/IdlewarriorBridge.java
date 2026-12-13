package com.jh.idlewarrior;

import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;

import com.jh.reef.PaperScene;

/**
 * "떠돌이 전사"(idlewarrior/ 폴더, 다른 작업이 계속 만드는 중)를 Paper World 모음 앱에 붙이는 다리.
 * idlewarrior/ 원본은 건드리지 않고, reef 빌드가 ../idlewarrior/src 와 ../idlewarrior/assets(소리·글꼴)를 그대로 함께 넣는다.
 * 그림은 전부 코드 종이라 파일이 없다. 원래 매니페스트(WarriorWall·알림 예약)는 안 쓰고, 메뉴 화면 WallMenuActivity만 reef 매니페스트에 등록한다.
 * 장면 일은 WarriorScene(게임 쪽, 규칙 2-2)이 다 하므로 여기는 약속만 잇는다. WarriorScene이 바뀌면 여기만 맞추면 된다.
 */
public final class IdlewarriorBridge {
    private IdlewarriorBridge() { }

    public static PaperScene scene(Context c, float density, boolean preview) { return new Scene(c, preview); }

    /** 지도 카드 한 줄 */
    public static String status(Context c) {
        GameState s = Store.idlewarrior(c);
        return "Lv." + s.level + " " + s.jobTitle() + " · STAGE " + s.stage;
    }

    /** 종이 조각 정산(reef/WORLD.md). 전사의 언덕은 전투로 번다: 몬스터 80마리 1조각 · 보스 1조각 · 스테이지 2번 오를 때 1조각 */
    public static void pieces(Context c) {
        GameState s = Store.idlewarrior(c);
        com.jh.reef.Pieces.meter(c, "idlewarrior", "kill", s.totalKills, 1 / 80.0);
        com.jh.reef.Pieces.meter(c, "idlewarrior", "boss", s.bossKills, 1);
        com.jh.reef.Pieces.meter(c, "idlewarrior", "stage", s.stageUps, 0.5);
    }

    /** 개발자 명령(WALLPAPER_SPEC.md 6절). skip: 마지막으로 본 시각을 arg(ms)만큼 앞당김(방치 보상 최대 8시간) · rich: 골드 듬뿍 */
    public static synchronized String dev(Context c, String cmd, long arg) {
        GameState s = Store.idlewarrior(c);
        if ("skip".equals(cmd)) {
            s.lastSeen = (s.lastSeen > 0 ? s.lastSeen : System.currentTimeMillis()) - arg;
            Store.save(c);
            return "다음에 켤 때 정산";
        }
        if ("rich".equals(cmd)) {
            s.gold += Math.max(1_000_000, s.gold * 10);
            Store.save(c);
            return "골드 " + GameState.fmt((long) s.gold);
        }
        return null;
    }

    private static final class Scene implements PaperScene {
        private final Context app;
        private final boolean preview;
        private final WarriorScene s;

        Scene(Context c, boolean preview) {
            app = c.getApplicationContext();
            this.preview = preview;
            s = new WarriorScene(app, preview);
        }

        @Override public void size(int w, int h) { s.size(w, h); }
        @Override public void offset(float xOff) { s.offset(xOff); }
        @Override public void show() { s.show(); }
        @Override public void hide() { s.hide(); }

        @Override public void step(double dt, boolean active, boolean locked) {
            if (active) s.locked = locked;
            s.step(dt, active);
        }

        @Override public void draw(Canvas c) { s.draw(c); }
        @Override public boolean lively() { return s.lively(); }

        @Override public int tap(float x, float y) {
            int r = s.tap(x, y);
            if (r == WarriorScene.TAP_MENU) {
                // 위쪽 상태 막대: 단독 앱처럼 배경화면이 비치는 메뉴(성장·장비·사냥)를 바로 연다
                if (preview) return TAP_NONE;
                try {
                    app.startActivity(new Intent(app, WallMenuActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP));
                    return TAP_NONE;
                } catch (RuntimeException e) {
                    return TAP_MENU;   // 못 열면 엔진이 게임 화면을 연다
                }
            }
            return r == WarriorScene.TAP_ACT ? TAP_ACT : TAP_NONE;
        }

        @Override public void probe(String p) { s.probe(p); }
        @Override public void save() { s.save(); }
    }
}
