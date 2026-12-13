package com.jh.bricks;

import android.content.Context;
import android.graphics.Canvas;

import com.jh.reef.PaperScene;

/**
 * "벽지 벗기기"(bricks/ 폴더, 다른 작업이 계속 만드는 중)를 종이 벽지 모음 앱에 붙이는 다리.
 * bricks/ 원본은 건드리지 않고, reef 빌드가 ../bricks/src 를 그대로 함께 컴파일한다(BrickWall·원래 매니페스트는 안 씀).
 * 이 파일은 BrickWall 엔진이 하던 일(정산·사진·소리·저장)을 PaperScene 약속에 맞춰 옮긴 것.
 * bricks 쪽 BrickWall이 바뀌면 여기도 맞춰 줘야 한다.
 */
public final class BricksBridge {
    private BricksBridge() { }

    public static PaperScene scene(Context c, float density, boolean preview) { return new Scene(c, density, preview); }

    /** 고르기 화면 카드 한 줄 */
    public static String status(Context c) {
        Bricks g = Store.bricks(c);
        return Bricks.layerName(g.layer) + " · 가장 깊이 " + (g.bestLayer + 1) + "겹";
    }

    /** 종이 조각 정산(reef/WORLD.md). 벽지 골목은 벗기기로 번다: 칸 25개 찢을 때 1조각 · 더 깊은 겹에 처음 닿을 때 3조각 */
    public static void pieces(Context c) {
        Bricks g = Store.bricks(c);
        com.jh.reef.Pieces.meter(c, "bricks", "torn", g.torn, 1 / 25.0);
        com.jh.reef.Pieces.meter(c, "bricks", "deep", g.bestLayer, 3);
    }

    /** 개발자 명령(WALLPAPER_SPEC.md 6절). skip: 마지막으로 본 시각을 arg(ms)만큼 앞당김 · rich: 벽지 조각 듬뿍 */
    public static synchronized String dev(Context c, String cmd, long arg) {
        Bricks g = Store.bricks(c);
        if ("skip".equals(cmd)) {
            g.lastSeen = (g.lastSeen > 0 ? g.lastSeen : System.currentTimeMillis()) - arg;
            Store.save(c);
            return "다음에 켤 때 정산";
        }
        if ("rich".equals(cmd)) {
            g.scraps += Math.max(100000, g.scraps * 10);
            Store.save(c);
            return "조각 " + (long) g.scraps;
        }
        return null;
    }

    private static final class Scene implements PaperScene {
        private final Context app;
        private final boolean preview;
        private final BrickScene s;
        private long photoVer = -1;

        Scene(Context c, float density, boolean preview) {
            app = c.getApplicationContext();
            this.preview = preview;
            Bricks g = Store.bricks(app);
            // 고르기 화면 미리보기는 진행을 복사해서 따로 돌린다(조각이 두 번 쌓이지 않게)
            Font.get(app);  // 장면 글자에 주아체(assets/bricks/font)
            s = new BrickScene(preview ? Bricks.load(g.save()) : g, density);
        }

        @Override public void size(int w, int h) { s.size(w, h); }
        @Override public void offset(float xOff) { s.xOff = xOff; }

        @Override public void show() {
            if (!preview) s.showRecap(Store.catchUp(app));
            long pv = Photo.version(app);
            if (pv != photoVer) {
                photoVer = pv;
                s.setPhoto(Photo.load(app));
            }
            BrickAudio.get(app).warm();
        }

        @Override public void hide() {
            if (preview) return;
            Store.bricks(app).lastSeen = System.currentTimeMillis();
            Store.save(app);
        }

        @Override public void step(double dt, boolean active, boolean locked) {
            if (active) s.locked = locked;
            s.step(dt);
            if (!active || s.locked) return;
            float pan = (float) (s.b.boatX / Math.max(1, s.w));
            if (s.tornNow > 0) BrickAudio.get(app).tear(s.tornNow, pan);
            else if (s.hitNow > 0) BrickAudio.get(app).hit(pan);
            if (s.layerNow) BrickAudio.get(app).layer();
        }

        @Override public void draw(Canvas c) { s.draw(c); }
        @Override public boolean lively() { return s.lively(); }

        @Override public int tap(float x, float y) {
            int r = s.tap(x, y);
            if (r == BrickScene.TAP_ACT) {
                BrickAudio.get(app).tap(s.lastCombo, s.lastPan);
                if (!preview) Store.save(app);
                return TAP_ACT;
            }
            if (r == BrickScene.TAP_MENU) {
                if (!preview) Store.save(app);
                return TAP_MENU;
            }
            return TAP_NONE;
        }

        @Override public void probe(String p) { s.probe = p; }
        @Override public void save() { if (!preview) Store.save(app); }
    }
}
