package com.jh.reef;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;

/**
 * 첫 벽지 "종이 바다": 잠든 거북 바다. 규칙은 Reef, 그림은 ReefScene·PaperArt·FishArt, 소리는 ReefAudio,
 * 저장은 Store(예전 그대로의 "reef" 저장이라 업데이트해도 진행이 이어진다).
 */
final class ReefPaper extends Paper {
    static final String ID = "reef";

    ReefPaper() {
        super(ID, "종이 바다", "잠든 거북 등에 산호가 자라고, 모은 물고기가 아이콘 사이를 헤엄쳐요. 빈 곳을 톡 하면 물빛이 모여요.",
                null, R.drawable.reef_thumb);
    }

    @Override PaperScene scene(Context c, float density, boolean preview) { return new Scene(c, density); }

    @Override Class<? extends Activity> screen() { return ReefActivity.class; }

    @Override String status(Context c) {
        Reef r = Store.reef(c);
        return Reef.SEA_NAME[r.sea] + " · 물고기 " + r.fishCount() + "마리 · 거북 " + Reef.STAGE_NAME[r.stage];
    }

    /** ReefScene을 배경화면 엔진 약속에 맞춰 감싼다 */
    static final class Scene implements PaperScene {
        private final Context app;
        final ReefScene s;

        Scene(Context c, float density) {
            app = c.getApplicationContext();
            s = new ReefScene(Store.reef(app), density);
        }

        @Override public void size(int w, int h) { s.size(w, h); }
        @Override public void offset(float xOff) { s.xOff = xOff; }

        @Override public void show() {
            s.showRecap(Store.catchUp(app));
            ReefAudio.get(app).seaStart();
        }

        @Override public void hide() {
            ReefAudio.get(app).seaStop();
            Store.reef(app).lastSeen = System.currentTimeMillis();
            Store.save(app);
        }

        @Override public void step(double dt, boolean active, boolean locked) {
            if (active) s.locked = locked;
            s.economy = active;
            s.step(dt);
        }

        @Override public void draw(Canvas c) { s.draw(c); }
        @Override public boolean lively() { return s.lively(); }

        @Override public int tap(float x, float y) {
            int r = s.tap(x, y);
            if (r == ReefScene.TAP_ACT) {
                ReefAudio.get(app).tap(s.lastCombo, s.lastShower, s.lastPan);
                Store.save(app);
                return TAP_ACT;
            }
            if (r == ReefScene.TAP_MENU) {
                Store.save(app);
                return TAP_MENU;
            }
            return TAP_NONE;
        }

        @Override public void probe(String p) { s.probe = p; }
        @Override public void save() { Store.save(app); }
    }
}
