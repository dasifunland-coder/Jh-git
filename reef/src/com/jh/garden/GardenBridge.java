package com.jh.garden;

import android.content.Context;
import android.graphics.Canvas;

import com.jh.reef.PaperScene;

/**
 * "종이 정원"(garden/ 폴더)를 모음 앱 Paper World에 붙이는 다리. 원본은 건드리지 않고 reef 빌드가 ../garden/src 를 함께 컴파일한다
 * (GardenWall·원래 매니페스트는 안 씀). GardenWall 엔진이 하던 일(정산·저장·소리)을 PaperScene 약속에 맞춰 옮긴 것.
 * 게임 쪽 장면·Store·소리 API가 바뀌면 여기만 맞춘다.
 */
public final class GardenBridge {
    private GardenBridge() { }

    public static PaperScene scene(Context c, float density, boolean preview) { return new Scene(c, density, preview); }

    /** 지도·고르기 화면 카드 한 줄 */
    public static String status(Context c) {
        Garden g = Store.garden(c);
        return "꽃잎 " + Garden.fmt(g.petals) + " · 도감 " + g.book.size() + "종";
    }

    /** 종이 조각 정산(reef/WORLD.md). 꽃 언덕은 개화로 번다: 새 품종이 처음 필 때 1조각 · 꽃잎 120장 모일 때 1조각 */
    public static void pieces(Context c) {
        Garden g = Store.garden(c);
        com.jh.reef.Pieces.meter(c, "garden", "book", g.book.size(), 1);
        com.jh.reef.Pieces.meter(c, "garden", "petal", (long) g.petals, 1 / 120.0);
    }

    /** 개발자 명령(WALLPAPER_SPEC.md 6절). skip: 마지막으로 본 시각을 arg(ms)만큼 앞당김 · rich: 꽃잎 듬뿍 */
    public static synchronized String dev(Context c, String cmd, long arg) {
        Garden g = Store.garden(c);
        if ("skip".equals(cmd)) {
            g.lastSeen = (g.lastSeen > 0 ? g.lastSeen : System.currentTimeMillis()) - arg;
            Store.save(c);
            return "다음에 켤 때 정산";
        }
        if ("rich".equals(cmd)) {
            g.petals += Math.max(10000, g.petals * 10);
            Store.save(c);
            return "꽃잎 " + (long) g.petals;
        }
        return null;
    }

    // ── 풀단지 가게 선물(reef/WORLD.md 15절). 못 넣으면 false(조각 안 빠짐) ──

    /** 물감 방울 씨앗: 도감에 없는 품종 씨앗을 가장 덜 자란(활짝 피지 않은) 칸에 심는다 */
    public static synchronized boolean giftSeed(Context c) {
        Garden g = Store.garden(c);
        int slot = -1;
        for (int i = 0; i < Garden.SLOTS; i++)
            if (!g.slots[i].full() && (slot < 0 || g.slots[i].grow < g.slots[slot].grow)) slot = i;
        if (slot < 0) return false;
        java.util.Random rnd = new java.util.Random();
        Garden.Gene gene = Garden.Gene.random(rnd);
        for (int k = 0; k < 60 && g.book.contains(gene.kind()); k++) gene = Garden.Gene.random(rnd);
        g.slots[slot] = new Garden.Flower(gene, 0.12);
        Store.save(c);
        return true;
    }

    /** 꽃잎 바구니: 지금 핀 꽃(최소 2송이로 침)이 30분 동안 내는 꽃잎 + 30장 */
    public static synchronized boolean giftPetals(Context c) {
        Garden g = Store.garden(c);
        g.petals += Math.max(2, g.blooming()) * Garden.PETAL_RATE * 1800 + 30;
        Store.save(c);
        return true;
    }

    private static final class Scene implements PaperScene {
        private final Context app;
        private final boolean preview;
        private final GardenScene s;

        Scene(Context c, float density, boolean preview) {
            app = c.getApplicationContext();
            this.preview = preview;
            Garden g = Store.garden(app);
            Font.get(app);  // 장면 글자에 주아체(assets/garden/font)
            // 미리보기는 진행을 복사해서 따로 돌린다(재화가 두 번 쌓이지 않게)
            s = new GardenScene(preview ? Garden.load(g.save()) : g, density);
        }

        @Override public void size(int w, int h) { s.size(w, h); }
        @Override public void offset(float xOff) { s.xOff = xOff; }

        @Override public void show() {
            if (!preview) s.showRecap(Store.catchUp(app));
            GardenAudio.get(app).warm();
        }

        @Override public void hide() {
            if (preview) return;
            Store.garden(app).lastSeen = System.currentTimeMillis();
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
            if (r == GardenScene.TAP_ACT) {
                GardenAudio.get(app).tap(s.lastCombo, s.lastPan);
                if (!preview) Store.save(app);
                return TAP_ACT;
            }
            if (r == GardenScene.TAP_MENU) {
                if (!preview) Store.save(app);
                return TAP_MENU;
            }
            return TAP_NONE;
        }

        @Override public void probe(String p) { s.probe = p; }
        @Override public void save() { if (!preview) Store.save(app); }
    }
}
