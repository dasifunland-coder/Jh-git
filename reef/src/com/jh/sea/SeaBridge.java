package com.jh.sea;

import android.content.Context;
import android.graphics.Canvas;

import com.jh.reef.PaperScene;

/**
 * 수족관(종이 바다)을 모음 앱에 잇는 다리. 총괄(모음 앱) 담당 파일: 게임 원본은 맨 위 sea/ 폴더(종이 바다 프로젝트), 이 파일만 reef/src 에 있다.
 * 같은 패키지 com.jh.sea 라 게임의 패키지 전용 클래스(ReefScene·Store·ReefAudio)를 그대로 부른다. 모음 앱 공통부(com.jh.reef)는 이 클래스와 SeaActivity만 안다.
 * 규칙 Reef, 그림 ReefScene·PaperArt·FishArt, 소리 ReefAudio·ReefSound, 저장 Store("reef" 파일, 예전 진행 그대로).
 */
public final class SeaBridge {
    private SeaBridge() { }

    public static PaperScene scene(Context c, float density, boolean preview) { return new Scene(c, density); }

    /** 고르기 화면 카드 한 줄 */
    public static String status(Context c) {
        Reef r = Store.reef(c);
        return Reef.SEA_NAME[r.sea] + " · 물고기 " + r.fishCount() + "마리 · 거북 " + Reef.STAGE_NAME[r.stage];
    }

    /**
     * 종이 조각 정산(Paper World 공통 재화, reef/WORLD.md). 바다 마을은 사료 주기와 성장으로 번다:
     * 사료 30번 1조각 · 물고기가 한 마리 늘 때(새끼가 다 자람·새로 들임) 1조각 · 도감 새 종 1조각 · 거북 한 단계 3조각
     */
    public static void pieces(Context c) {
        Reef r = Store.reef(c);
        String id = "reef";
        com.jh.reef.Pieces.meter(c, id, "feed", r.taps, 1 / 30.0);
        com.jh.reef.Pieces.meter(c, id, "fish", r.fishCount(), 1);
        int seen = 0;
        for (boolean b : r.seen) if (b) seen++;
        com.jh.reef.Pieces.meter(c, id, "book", seen, 1);
        com.jh.reef.Pieces.meter(c, id, "turtle", (long) r.moved * Reef.STAGES + r.stage, 3);
    }

    /**
     * 개발자 명령(Paper World 개발자 모드, 디버그 빌드만. 규칙 WALLPAPER_SPEC.md 6절).
     * skip: 마지막으로 본 시각·새끼 태어난 시각·손님 시각을 arg(ms)만큼 앞당김 → 다음에 켤 때 그만큼 지난 것처럼 정산
     * rich: 물빛 듬뿍(지금 초당 물빛 10시간 몫 + 10만)
     */
    public static synchronized String dev(Context c, String cmd, long arg) {
        Reef r = Store.reef(c);
        if ("skip".equals(cmd)) {
            if (r.lastSeen > 0) r.lastSeen -= arg;
            else r.lastSeen = System.currentTimeMillis() - arg;
            for (long[] b : r.youngBorn) b[0] -= arg;
            if (r.nextVisit > 0) r.nextVisit -= arg;
            Store.save(c);
            return "새끼 " + r.youngCount() + "마리 · 다음에 켤 때 정산";
        }
        if ("rich".equals(cmd)) {
            r.earn(r.rate() * 36000 + 100000);
            Store.save(c);
            return "물빛 " + (long) r.glow;
        }
        return null;
    }

    // ── 풀단지 가게 선물(reef/WORLD.md 15절). 못 넣으면 false(조각 안 빠짐) ──

    /** 물감 번짐 알: 지금 바다에서 들일 수 있는 종 중 못 본 종 먼저, 새끼로 태어나 3시간 자람. 새끼 자리(4)·전체(24)·종당(5) 상한을 지킨다 */
    public static synchronized boolean giftEgg(Context c) {
        Reef r = Store.reef(c);
        if (r.youngCount() >= Reef.MAX_YOUNG || r.fishCount() + r.youngCount() >= Reef.FISH_CAP) return false;
        int base = r.sea * Reef.PER_SEA, n = Math.min(Reef.PER_SEA, Math.max(1, Reef.unlockedSpecies(r.stage)));
        java.util.List<Integer> fresh = new java.util.ArrayList<>(), any = new java.util.ArrayList<>();
        for (int j = 0; j < n; j++) {
            int sp = base + j;
            if (r.fish[sp] + r.youngOf(sp) >= Reef.MAX_BRED) continue;
            any.add(sp);
            if (!r.seen[sp]) fresh.add(sp);
        }
        java.util.List<Integer> pool = fresh.isEmpty() ? any : fresh;
        if (pool.isEmpty()) return false;
        int sp = pool.get(r.rnd.nextInt(pool.size()));
        r.youngSp.add(new int[]{sp});
        r.youngBorn.add(new long[]{System.currentTimeMillis()});
        r.seen[sp] = true;
        Store.save(c);
        return true;
    }

    /** 물빛 한 병: 초당 물빛 30분 몫 + 톡 30번 몫 */
    public static synchronized boolean giftGlow(Context c) {
        Reef r = Store.reef(c);
        r.earn(r.rate() * 1800 + r.tapValue() * 30);
        Store.save(c);
        return true;
    }

    /** 앱 화면 장식용 물고기 한 마리(sp = 물고기 종 번호, 범위 밖이면 끝으로 맞춤) */
    public static void drawFish(Canvas c, android.graphics.Paint p, int sp, float x, float y, float L, float dir) {
        int k = Math.max(0, Math.min(Reef.COL.length - 1, sp));
        FishArt.draw(c, p, Reef.SHAPE[k], Reef.COL[k], x, y, L, dir, 0.6f, 0);
    }

    private static final class Scene implements PaperScene {
        private final Context app;
        private final ReefScene s;

        Scene(Context c, float density) {
            app = c.getApplicationContext();
            Font.get(app);  // 장면 글자에 주아체(종이 바다 자기 글꼴 assets/sea/font)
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
            if (s.eatenEvents > 0) { ReefAudio.get(app).eat(s.eatPan); s.eatenEvents = 0; }
            if (s.bornEvents > 0 || s.grownEvents > 0) {
                ReefAudio.get(app).baby();
                s.bornEvents = 0;
                s.grownEvents = 0;
                Store.save(app);   // 새끼는 바로 저장(앱이 꺼져도 남게)
            }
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
