package com.jh.tmpl;

import android.content.Context;
import android.graphics.Canvas;

import com.jh.reef.PaperScene;

/**
 * "@TITLE@"(tmpl/ 폴더)를 모음 앱 Paper World에 붙이는 다리. 원본은 건드리지 않고 reef 빌드가 ../tmpl/src 를 함께 컴파일한다
 * (TmplWall·원래 매니페스트는 안 씀). TmplWall 엔진이 하던 일(정산·저장·소리)을 PaperScene 약속에 맞춰 옮긴 것.
 * 게임 쪽 장면·Store·소리 API가 바뀌면 여기만 맞춘다.
 */
public final class TmplBridge {
    private TmplBridge() { }

    public static PaperScene scene(Context c, float density, boolean preview) { return new Scene(c, density, preview); }

    /** 지도·고르기 화면 카드 한 줄 */
    public static String status(Context c) {
        return "점수 " + Tmpl.fmt(Store.tmpl(c).points);
    }

    /** 종이 조각 정산(reef/WORLD.md). 줄지 않는 누적 진행 숫자를 넘긴다. 게임에 맞게 바꾼다 */
    public static void pieces(Context c) {
        com.jh.reef.Pieces.meter(c, "tmpl", "points", (long) Store.tmpl(c).points, 1 / 100.0);
    }

    private static final class Scene implements PaperScene {
        private final Context app;
        private final boolean preview;
        private final TmplScene s;

        Scene(Context c, float density, boolean preview) {
            app = c.getApplicationContext();
            this.preview = preview;
            Tmpl g = Store.tmpl(app);
            Font.get(app);  // 장면 글자에 주아체(assets/tmpl/font)
            // 미리보기는 진행을 복사해서 따로 돌린다(재화가 두 번 쌓이지 않게)
            s = new TmplScene(preview ? Tmpl.load(g.save()) : g, density);
        }

        @Override public void size(int w, int h) { s.size(w, h); }
        @Override public void offset(float xOff) { s.xOff = xOff; }

        @Override public void show() {
            if (!preview) s.showRecap(Store.catchUp(app));
            TmplAudio.get(app).warm();
        }

        @Override public void hide() {
            if (preview) return;
            Store.tmpl(app).lastSeen = System.currentTimeMillis();
            Store.save(app);
        }

        @Override public void step(double dt, boolean active, boolean locked) {
            if (active) s.locked = locked;
            s.step(dt);
            // 저절로 나는 소리는 여기서(active && !s.locked 일 때만)
        }

        @Override public void draw(Canvas c) { s.draw(c); }
        @Override public boolean lively() { return s.lively(); }

        @Override public int tap(float x, float y) {
            int r = s.tap(x, y);
            if (r == TmplScene.TAP_ACT) {
                TmplAudio.get(app).tap(s.lastCombo, s.lastPan);
                if (!preview) Store.save(app);
                return TAP_ACT;
            }
            if (r == TmplScene.TAP_MENU) {
                if (!preview) Store.save(app);
                return TAP_MENU;
            }
            return TAP_NONE;
        }

        @Override public void probe(String p) { s.probe = p; }
        @Override public void save() { if (!preview) Store.save(app); }
    }
}
