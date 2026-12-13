package com.jh.sea;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Random;

/**
 * 배경화면 한 장면: 물빛 그라데이션·빛줄기·먼 바위(패럴랙스)·모래, 가운데 아래 잠든 거북과 등 위 산호, 헤엄치는 물고기, 해류 손님,
 * 위쪽 상태 알약(톡 → 앱), 톡 물빛 파문. 안드로이드 Canvas만 쓰고 그림 파일은 없다. 배경·거북·산호·벽지 액자는 PaperArt(종이 바다), 물고기는 FishArt.
 */
final class ReefScene {
    static final int TAP_NONE = 0, TAP_ACT = 1, TAP_MENU = 2;

    final Reef r;
    final float d;
    int w, h;
    /** 실제 시각(ms). autoClock이면 step마다 지금 시각으로 */
    long clock = System.currentTimeMillis();
    boolean autoClock = true;
    /** 보이는 동안 물고기 수입을 쌓을지(배경화면 active 엔진만) */
    boolean economy = true;
    /** 시험용: 0~24 시각 고정(음수면 clock 사용) */
    float hourOverride = -1;
    boolean locked;
    /** 런처 페이지 위치 0~1 (가운데 0.5) */
    float xOff = 0.5f;
    String recap;
    float recapT;
    String toast;
    float toastT;
    /** 마지막 톡의 콤보 수와 소나기 여부(소리용) */
    int lastCombo;
    boolean lastShower;
    /** 마지막 톡의 가로 위치 0~1(소리 좌우) */
    float lastPan = 0.5f;
    /** 지난 step 뒤로 먹은 사료 수·새로 태어난 새끼 수(소리·저장용, 다리가 읽고 0으로) */
    int eatenEvents, bornEvents, grownEvents;
    float eatPan = 0.5f;
    /** 확인 모드: 화면 아래에 xOff·톡 경로·fps 한 줄 */
    String probe;

    double t;
    private final Random rnd = new Random(7);
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<Fish> fish = new ArrayList<>();
    private Fish visitor;
    private final List<Fx> fx = new ArrayList<>();
    private final List<Pellet> pellets = new ArrayList<>();
    private final List<Egg> eggs = new ArrayList<>();
    /** 알이 깨질 때 종이 펴는 '촥'을 소리에 알리는 수(ReefAudio.baby가 가져감. 다리 코드를 안 바꾸려고 정적) */
    private static int unfoldPending;
    static synchronized void addUnfold() { unfoldPending++; }
    static synchronized boolean takeUnfold() { if (unfoldPending <= 0) return false; unfoldPending = 0; return true; }
    /** 특별한 순간(단계 오름·희귀·해류 손님 친구)의 축하 화음을 소리에 알리는 수(ReefAudio.baby가 가져감) */
    private static int celebratePending;
    static synchronized void addCelebrate() { celebratePending++; }
    static synchronized boolean takeCelebrate() { if (celebratePending <= 0) return false; celebratePending = 0; return true; }
    /** 종이 꽃가루(특별한 순간에만 잠깐) */
    private final List<Bit> bits = new ArrayList<>();
    static final int MAX_BITS = 70;
    private static final int[] BIT_COL = {0xFFFFE08A, 0xFFFFC79A, 0xFFF6A6B8, 0xFFB8E6C9, 0xFFA8D8F0, 0xFFFFF8EC, 0xFFD9C2F0};
    private static final int[] GOLD_COL = {0xFFFFE08A, 0xFFE8C25A, 0xFFFFF4DE, 0xFFFFD27A};
    private static final int[] PEARL_COL = {0xFFFFFFFF, 0xFFFFF4DE, 0xFFD8F4FF, 0xFFF6DDF0};
    /** 처음 화면을 맞출 때(size)는 축하하지 않는다 */
    private boolean live;
    private int seenStage = -1;
    /** 화면을 새로 만들 때 이 단계에서 올라온 것으로 보고 축하(앱의 바다 창이 깨우기 직후 다시 만들어질 때) */
    int startStage = -1;
    /** 해류 손님 예고(초). 음수면 예고 전 */
    private float visitWarn = -1;
    static final float VISIT_WARN = 3f;
    private final Path path = new Path();
    int moments;   // 테스트용: 축하한 횟수
    private float growCheck, dreamT = 4;
    /** 톡한 물고기 이름 쪽지 */
    private Fish info;
    private float infoT;
    private final float[] bubX = new float[18], bubY = new float[18], bubS = new float[18];
    private final float[] dotX = new float[46], dotY = new float[46], dotP = new float[46];
    private final RectF pill = new RectF();
    final PaperArt art = new PaperArt(this);

    static final class Fish {
        int sp;
        int shape;
        int[] col;
        float x, y, vx, vy, tx, ty, L, ph, face = 1, heart, spin, attract, hatch, retarget, tilt;
        /** 떼 짓기: 같은 종 맨 앞 물고기(대장)와 줄 순서 */
        Fish lead;
        int rank;
        boolean visitor;
        /** 새끼: 태어난 시각(Reef.youngBorn과 짝), 자란 정도 0~1 */
        boolean young;
        long born;
        float grow = 1;
        /** 새끼가 붙어 다니는 부모(자란 정도 50%까지) */
        Fish mom;
        /** 색 유전자: 짝 종(순종이면 자기 종)·물감 번짐 */
        int mate = -1;
        boolean rare, geneOk;
        int grade;
        /** 사료: 노리는 알, 다시 고를 때까지, 냠 움찔 */
        Pellet food;
        float foodScan, chomp;
    }

    /** 사료 한 알: 찢은 종이 조각. 천천히 팔랑이며 가라앉고 모래에 닿으면 잠시 있다 사라진다 */
    static final class Pellet {
        float x, y, vx, vy, rot, spin, flip, size, ground, rest;
        int col;
        float[] shape = new float[8];
        boolean eaten;
    }

    /**
     * 종이 알: 화면 연출만(저장 안 함). 새끼가 생기면 부모 곁에 접힌 색종이 알(네 귀를 가운데로 접은 모양)이 톡 생겨
     * 천천히 가라앉고, 모래 위에서 살짝 흔들리다 네 귀를 차례로 펴며 새끼가 나온다.
     */
    static final class Egg {
        int sp;
        long born;
        int[] col;
        float x, y, vx, ground, size, rot, t, rest, open, pop;
        Fish mom;
        int mate, grade;
        boolean rare;
        /** 새로 채운 도감 칸 수와 선물 물빛(깰 때 알림) */
        int newMix;
        double gift;
    }

    /** 알이 화면에 머무는 시간(생겨서 펴지기 시작할 때까지 약 20초) */
    static final float EGG_TIME = 20f, EGG_OPEN = 0.8f;
    /** 이보다 오래된 새끼는 알 없이 바로 보인다(화면을 다시 켰을 때 등) */
    static final long EGG_FRESH_MS = 10 * 60_000L;

    /** 사료 종이 색(버터·살구·분홍·민트, 살짝 바랜 종이) */
    private static final int[] FOOD_COL = {0xFFFFE08A, 0xFFFFC79A, 0xFFF6A6B8, 0xFFFFF0C8, 0xFFB8E6C9};
    static final int MAX_PELLETS = 30;

    static final class Fx {
        int kind; // 0 파문 1 글자 2 하트 3 반짝 4 거품 5 콤보 글자 6 부스러기 7 알 조각 8 꿈 거품 9 빛 터짐 10 빛기둥 11 해류 예고
        float x, y, t, life, vy, sc = 1;
        Fish follow;
        String s;
        int color;
    }

    ReefScene(Reef r, float density) {
        this.r = r;
        this.d = density;
        tp.setTypeface(Font.loaded());  // 주아체(SeaBridge가 먼저 읽어 둠)
        tp.setTextAlign(Paint.Align.CENTER);
    }

    void size(int w, int h) {
        if (w == this.w && h == this.h) return;
        this.w = w;
        this.h = h;
        Random g = new Random(11);
        for (int i = 0; i < bubX.length; i++) { bubX[i] = g.nextFloat() * w; bubY[i] = g.nextFloat() * h; bubS[i] = (2 + g.nextFloat() * 4) * d; }
        for (int i = 0; i < dotX.length; i++) { dotX[i] = g.nextFloat() * w; dotY[i] = h * (0.1f + g.nextFloat() * 0.75f); dotP[i] = g.nextFloat() * 6.28f; }
        art.size();
        // 처음 물고기는 이미 헤엄치고 있게
        fish.clear();
        bits.clear();
        live = false;
        sync(false);
        live = true;
        seenStage = startStage >= 0 && startStage < r.stage ? startStage : r.stage;
        startStage = -1;
    }

    static final class Bit {
        float x, y, vx, vy, rot, spin, flip, size, t, life;
        int col;
        boolean tri;
    }

    // ── 시간·색 ──
    float hour() {
        if (hourOverride >= 0) return hourOverride;
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(clock);
        return c.get(Calendar.HOUR_OF_DAY) + c.get(Calendar.MINUTE) / 60f;
    }

    /** 1 낮, 0 밤 */
    float light() {
        float hr = hour();
        if (hr < 5 || hr >= 20.5f) return 0;
        if (hr < 7) return (hr - 5) / 2f;
        if (hr < 17) return 1;
        return 1 - (hr - 17) / 3.5f;
    }

    /** 노을·새벽 분홍 정도 */
    float blush() {
        float hr = hour();
        float a = 1 - Math.abs(hr - 18.2f) / 1.6f, b = 1 - Math.abs(hr - 6.2f) / 1.2f;
        return Math.max(0, Math.max(a, b * 0.7f));
    }

    private static final int[][] PAL = {
            // 위, 가운데, 아래, 먼 바위, 가까운 바위, 모래1, 모래2
            {0xFF86DCE4, 0xFF3A9CC4, 0xFF235A92, 0xFF5596BE, 0xFF41809F, 0xFFF3E3C3, 0xFFE3CBA0},
            {0xFF95D9B8, 0xFF3B8A80, 0xFF1A4752, 0xFF3F7F72, 0xFF2F6A60, 0xFFB9C79A, 0xFF97A87A},
            {0xFF4A5AA8, 0xFF262B66, 0xFF0E1030, 0xFF2E3570, 0xFF222858, 0xFF3A3F78, 0xFF2C3066},
            {0xFFDDF3FF, 0xFF8DB4E0, 0xFF46508A, 0xFFB4D2F0, 0xFF97B8E0, 0xFFF0F7FF, 0xFFD6E6F8}};

    int pal(int i) {
        int c = PAL[r.sea][i];
        float l = light();
        c = Poly.mix(Poly.shade(c, 0.45f + 0.55f * l), 0xFF141838, (1 - l) * 0.35f);
        if (i == 0) c = Poly.mix(c, 0xFFF6A6B8, blush() * 0.45f);
        if (i == 1) c = Poly.mix(c, 0xFFB9A7E8, blush() * 0.25f);
        return c;
    }

    // ── 물고기 맞추기 ──
    void sync(boolean hatch) {
        int[] have = new int[Reef.SPECIES];
        for (Fish f : fish) if (!f.young) have[f.sp]++;
        for (int sp = 0; sp < Reef.SPECIES; sp++) {
            while (have[sp] > r.fish[sp]) {
                for (int i = fish.size() - 1; i >= 0; i--) if (fish.get(i).sp == sp && !fish.get(i).young) { fish.remove(i); break; }
                have[sp]--;
            }
            while (have[sp] < r.fish[sp]) { fish.add(spawn(sp, hatch)); have[sp]++; }
        }
        // 새끼: Reef의 목록(태어난 시각)과 맞춘다
        for (int i = fish.size() - 1; i >= 0; i--) {
            Fish f = fish.get(i);
            if (f.young && youngIndex(f.born) < 0) fish.remove(i);
        }
        for (int i = 0; i < r.youngCount(); i++) {
            long born = r.youngBorn.get(i)[0];
            boolean shown = false;
            for (Fish f : fish) if (f.young && f.born == born) { shown = true; break; }
            for (Egg e : eggs) if (e.born == born) { shown = true; break; }
            if (!shown) {
                int[] y = r.youngSp.get(i);
                int sp = y[0];
                if (clock - born < EGG_FRESH_MS) { layEgg(y, born, adultOf(sp, null)); continue; }   // 가게 선물 알 등: 알로 보였다 깸
                Fish f = spawn(sp, false);
                f.young = true;
                f.born = born;
                setGene(f, Reef.mateOf(y), Reef.rareOf(y), Reef.gradeOf(y));
                f.mom = adultOf(sp, null);
                if (f.mom != null) { f.x = f.mom.x - f.mom.face * f.mom.L * 0.6f; f.y = f.mom.y + f.mom.L * 0.25f; }
                fish.add(f);
            }
        }
        for (int i = eggs.size() - 1; i >= 0; i--) if (youngIndex(eggs.get(i).born) < 0) eggs.remove(i);   // 알인 채 다 자람·이사 등
        for (Fish f : fish) if (f.young) f.grow = r.growth(Math.max(0, youngIndex(f.born)), clock);
        syncGenes();
    }

    /** 물고기에 유전자(짝·번짐)를 입힌다 */
    private void setGene(Fish f, int mate, boolean rare, int grade) {
        if (f.mate == mate && f.rare == rare && f.grade == grade) return;
        if (live && grade > f.grade) celebrateGrade(f, grade);
        f.mate = mate;
        f.rare = rare;
        f.grade = grade;
        f.col = FishArt.mixCol(f.sp, mate, rare, grade);
    }

    /** 어른 물고기 색을 Reef.mx(섞인 어른 목록)와 맞춘다. 이미 맞는 물고기는 그대로 두고(색이 바뀌어 보이지 않게) 남는 것만 다시 입힌다 */
    private void syncGenes() {
        int n = r.mx.size();
        if (claimed.length < n) claimed = new boolean[n + 8];
        java.util.Arrays.fill(claimed, false);
        for (Fish f : fish) f.geneOk = f.young;
        // 1) 이미 맞는 섞인 어른
        for (Fish f : fish) {
            if (f.young || f.mate < 0 || (f.mate == f.sp && !f.rare && f.grade == 0)) continue;
            for (int i = 0; i < n; i++) {
                int[] m = r.mx.get(i);
                if (!claimed[i] && m[0] == f.sp && m[1] == f.mate && (m[2] == 1) == f.rare && Reef.gradeOf(m) == f.grade) { claimed[i] = true; f.geneOk = true; break; }
            }
        }
        // 2) 남은 섞인 기록을 아직 안 맞춘 같은 종 어른에게(순종 우선 아닌 것부터)
        for (int i = 0; i < n; i++) {
            if (claimed[i]) continue;
            int[] m = r.mx.get(i);
            for (Fish f : fish) if (!f.geneOk && f.sp == m[0]) { setGene(f, m[1], m[2] == 1, Reef.gradeOf(m)); f.geneOk = true; claimed[i] = true; break; }
        }
        // 3) 나머지 어른은 순종
        for (Fish f : fish) if (!f.geneOk) setGene(f, f.sp, false, 0);
    }
    private boolean[] claimed = new boolean[32];

    /** 같은 종 어른 한 마리(prefer가 그 종 어른이면 그것) */
    private Fish adultOf(int sp, Fish prefer) {
        if (prefer != null && prefer.sp == sp && !prefer.young && fish.contains(prefer)) return prefer;
        for (Fish o : fish) if (o.sp == sp && !o.young && !o.visitor) return o;
        return null;
    }

    private int youngIndex(long born) {
        for (int i = 0; i < r.youngCount(); i++) if (r.youngBorn.get(i)[0] == born) return i;
        return -1;
    }

    /** 새끼 몸길이 배수: 갓 태어나면 0.38, 다 자라면 1 */
    static float youngScale(float g) { return 0.5f + 0.5f * g; }

    float turtleX() { return w * 0.5f + (0.5f - xOff) * w * 0.22f; }
    float turtleY() { return h * 0.81f; }
    float shellW() { return Math.min(w * 0.62f, h * 0.30f); }

    private Fish spawn(int sp, boolean hatch) {
        Fish f = new Fish();
        f.sp = sp;
        f.shape = Reef.SHAPE[sp];
        f.col = Reef.COL[sp];
        f.mate = sp;
        f.L = 34 * d * Reef.SIZE[sp] * (0.9f + rnd.nextFloat() * 0.2f);
        if (hatch) {
            f.x = turtleX();
            f.y = turtleY() - shellW() * 0.35f;
            f.hatch = 1;
            burst(f.x, f.y, 8);
        } else {
            f.x = rnd.nextFloat() * w;
            f.y = h * (0.16f + rnd.nextFloat() * 0.6f);
        }
        f.ph = rnd.nextFloat() * 6.28f;
        f.face = rnd.nextBoolean() ? 1 : -1;
        pick(f);
        return f;
    }

    private void pick(Fish f) {
        if (f.shape == Reef.JELLY) {
            f.tx = Math.max(f.L, Math.min(w - f.L, f.x + (rnd.nextFloat() - 0.5f) * w * 0.3f));
            f.ty = h * (0.15f + rnd.nextFloat() * 0.5f);
        } else {
            f.tx = f.L + rnd.nextFloat() * (w - 2 * f.L);
            f.ty = h * (0.15f + rnd.nextFloat() * 0.55f);
        }
        f.retarget = 4 + rnd.nextFloat() * 6;
    }

    // ── 움직임 ──
    void step(double dt) {
        float s = (float) dt;
        t += dt;
        if (autoClock) clock = System.currentTimeMillis();
        if (economy) r.step(dt);
        growCheck -= s;
        if (growCheck <= 0) {
            growCheck = 1;
            for (int sp : r.grow(clock)) {
                // 다 자란 새끼는 그 자리에서 어른이 된다(새로 태어나지 않게)
                for (Fish f : fish) if (f.young && f.sp == sp && youngIndex(f.born) < 0) {
                    f.young = false; f.grow = 1; f.heart = 1.4f;
                    addFx(2, f.x, f.y - f.L * 0.4f, null, 0xFFF6A6B8, 1.4f);
                    break;
                }
                grownEvents++;
                showToast(Reef.NAME[sp] + " 새끼가 다 자랐어요");
            }
        }
        sync(true);
        if (seenStage >= 0 && r.stage > seenStage) celebrateStage(r.awake());
        seenStage = r.stage;
        school();
        stepPellets(s);
        stepEggs(s);
        for (int i = 0; i < fish.size(); i++) move(fish.get(i), s);   // 먹다가 새끼가 태어나면 목록이 늘어남
        for (Fish f : fish) if ((f.rare || f.grade > 0) && rnd.nextFloat() < s * (f.grade == 2 ? 2.4f : 1.2f)) addFx(3, f.x + (rnd.nextFloat() - 0.5f) * f.L * fishScale(f), f.y + (rnd.nextFloat() - 0.5f) * f.L * 0.4f, null, f.grade == 2 ? 0xFFFFE08A : 0xFFFFF4DE, 0.9f);   // 물감 번짐·희귀는 반짝
        // 해류 손님
        if (visitor == null && !locked && r.visitorDue(clock) && visitWarn < 0) {
            // 오기 전에 물결 리본이 먼저 흘러와 예고한다
            visitWarn = VISIT_WARN;
            addFx(11, 0, h * 0.34f, null, 0xFFFFF8EC, VISIT_WARN + 1.5f);
            showToast("해류 손님이 다가와요");
        }
        if (visitWarn >= 0) visitWarn -= s;
        if (visitor == null && !locked && r.visitorDue(clock) && visitWarn >= -0.5f && visitWarn <= 0) {
            visitWarn = -1;
            visitor = new Fish();
            visitor.visitor = true;
            visitor.sp = -1;
            visitor.shape = Reef.VISITOR_SHAPE[r.sea];
            visitor.col = Reef.VISITOR_COL[r.sea];
            visitor.L = 34 * d * 2.8f;
            visitor.x = -visitor.L;
            visitor.y = h * 0.34f;
            visitor.face = 1;
        }
        if (visitor != null) {
            float sp = (w + visitor.L * 2) / (Reef.VISIT_STAY_MS / 1000f);
            visitor.x += sp * s;
            visitor.y = h * 0.34f + (float) Math.sin(t * 0.4) * h * 0.03f;
            visitor.ph += s * 3;
            if (rnd.nextFloat() < s * 6) addFx(3, visitor.x - visitor.L * 0.4f, visitor.y + (rnd.nextFloat() - 0.5f) * visitor.L * 0.5f, null, 0xFFFFF4DE, 1.2f);
            if (visitor.x > w + visitor.L) { r.visitorLeft(clock); visitor = null; }
        }
        for (int i = 0; i < bubX.length; i++) {
            bubY[i] -= (14 + bubS[i] * 3) * d * s / d;
            bubX[i] += (float) Math.sin(t + i) * 4 * d * s;
            if (bubY[i] < h * 0.04f) { bubY[i] = h * (0.8f + rnd.nextFloat() * 0.1f); bubX[i] = rnd.nextFloat() * w; }
        }
        for (int i = fx.size() - 1; i >= 0; i--) {
            Fx e = fx.get(i);
            e.t += s;
            e.y += e.vy * s;
            if (e.t >= e.life) fx.remove(i);
        }
        stepBits(s);
        for (int i = 0, n = fx.size(); i < n; i++) {   // 빛기둥 안으로 내려앉는 반짝이
            Fx e = fx.get(i);
            if (e.kind != 10 || rnd.nextFloat() > s * 30) continue;
            float top = h * 0.03f, yy = top + rnd.nextFloat() * (e.y - top);
            addFx(3, e.x + (rnd.nextFloat() - 0.5f) * 40 * d * e.sc * (yy - top) / Math.max(1, e.y - top), yy, null, e.color, 0.8f);
        }
        // 거북 꿈 거품: 잠든 동안 12초쯤마다 코에서 커다란 종이 거품이 떠오르고 안에 작은 물고기 꿈
        if (!r.awake()) {
            dreamT -= s;
            if (dreamT <= 0) {
                dreamT = 10 + rnd.nextFloat() * 6;
                Fx e = new Fx();
                e.kind = 8; e.x = turtleX() + shellW() * 0.72f; e.y = turtleY() - shellW() * 0.14f; e.life = 6; e.vy = -14 * d;
                e.color = fish.isEmpty() ? 0 : fish.get(rnd.nextInt(fish.size())).sp;
                fx.add(e);
            }
        }
        // 거북 숨 거품
        if (rnd.nextFloat() < s * 0.25f) addFx(4, turtleX() + shellW() * 0.66f, turtleY() - shellW() * 0.12f, null, 0xFFFFFFFF, 3f);
        if (infoT > 0) { infoT -= s; if (!fish.contains(info)) infoT = 0; }
        if (recapT > 0) recapT -= s;
        if (toastT > 0) toastT -= s;
    }

    /** 같은 종끼리 떼: 목록에서 먼저 나온 한 마리가 대장, 나머지는 줄 순서대로 뒤따른다(해파리는 혼자) */
    private void school() {
        for (int i = 0; i < fish.size(); i++) {
            Fish f = fish.get(i);
            f.lead = null;
            f.rank = 0;
            if (f.shape == Reef.JELLY) continue;
            for (int j = 0; j < i; j++) {
                Fish o = fish.get(j);
                if (o.sp == f.sp) { if (f.lead == null) f.lead = o; f.rank++; }
            }
        }
    }

    private void move(Fish f, float s) {
        f.ph += s * (f.shape == Reef.JELLY ? 2.6f : 5.5f);
        f.retarget -= s;
        if (f.attract > 0) f.attract -= s;
        if (f.heart > 0) f.heart -= s;
        if (f.spin > 0) f.spin -= s;
        if (f.hatch > 0) f.hatch = Math.max(0, f.hatch - s * 0.8f);
        if (f.chomp > 0) f.chomp = Math.max(0, f.chomp - s * 3.5f);
        feed(f, s);
        boolean eating = f.food != null;
        if (f.mom != null && (!f.young || f.grow >= 0.5f || !fish.contains(f.mom))) f.mom = null;
        boolean withMom = f.mom != null && !eating;
        Egg visit = null;
        if (!eating && !f.young) for (Egg e : eggs) if (e.mom == f && e.t > EGG_TIME - 5) { visit = e; break; }
        boolean follow = !withMom && visit == null && f.lead != null && f.attract <= 0 && f.hatch <= 0 && !eating;
        if (visit != null) {
            // 깰 때가 다가오면 엄마가 알 곁으로 내려와 기다림
            f.tx = visit.x + (f.x > visit.x ? 1 : -1) * f.L * 0.9f;
            f.ty = visit.y - visit.size - f.L * 0.45f;
            f.retarget = 3;
        } else if (withMom) {
            // 부모 꼬리 뒤에 살짝 늦게 붙어 다님. 자랄수록(30%~50%) 조금씩 멀어진다
            Fish m = f.mom;
            float back = m.face >= 0 ? -1 : 1, gap = 0.55f + Math.max(0, f.grow - 0.3f) * 6f;
            f.tx = m.x + back * m.L * gap;
            f.ty = m.y + m.L * 0.28f + (float) Math.sin(t * 1.3 + f.ph) * m.L * 0.1f;
            f.retarget = 5;
        } else if (follow) {
            // 대장 뒤 비스듬히 줄 서기(위아래 번갈아), 아주 천천히 흔들리며
            Fish ld = f.lead;
            float back = ld.vx >= 0 ? -1 : 1, side = f.rank % 2 == 1 ? -1 : 1;
            f.tx = ld.x + back * ld.L * (0.85f + 0.6f * f.rank);
            f.ty = ld.y + side * ld.L * 0.62f * ((f.rank + 1) / 2) + (float) Math.sin(t * 0.7 + f.rank * 2.1) * f.L * 0.12f;
            f.retarget = 5;
        }
        float dx = f.tx - f.x, dy = f.ty - f.y;
        float dist = (float) Math.hypot(dx, dy);
        if (!follow && !withMom && visit == null && !eating && (dist < f.L * 0.6f || f.retarget <= 0)) { if (f.attract <= 0) pick(f); }
        float speed = (f.shape == Reef.JELLY ? 9 : f.shape == Reef.RAY ? 19 : 24) * d * (f.attract > 0 ? 2.6f : 1) * (f.hatch > 0 ? 1.8f : 1);
        if (eating) speed = (f.shape == Reef.RAY ? 40 : 52) * d * Math.min(1f, 0.35f + dist / (f.L * 1.2f));   // 서두르다 다가가면 살살
        if (f.young) speed *= 0.85f;
        if (follow) speed *= Math.min(1.8f, 0.6f + dist / (f.L * 1.5f));   // 멀면 따라잡고 가까우면 느긋하게
        if (withMom) speed = Math.max(speed, Math.abs(f.mom.vx) + 4 * d) * Math.min(3f, 0.3f + dist / (f.mom.L * 0.5f));
        if (visit != null) speed *= Math.min(1.6f, 0.4f + dist / (f.L * 2));
        float ax = dist > 0 ? dx / dist * speed : 0, ay = dist > 0 ? dy / dist * speed * (withMom || visit != null ? 1f : 0.6f) : 0;
        // 서로 부딪치지 않게 살짝 밀어내기
        if (f.shape != Reef.JELLY) {
            for (Fish o : fish) {
                if (o == f) continue;
                float ox = f.x - o.x, oy = f.y - o.y, r = (f.L * fishScale(f) + o.L * fishScale(o)) * 0.45f;
                float dd = ox * ox + oy * oy;
                if (dd < r * r && dd > 0.01f && o != f.mom && f != o.mom) {
                    float q = (float) Math.sqrt(dd), push = (r - q) / r * 60 * d;
                    ax += ox / q * push;
                    ay += oy / q * push;
                }
            }
        }
        if (f.shape == Reef.JELLY) { ax *= 0.4f; ay = (float) Math.sin(f.ph * 0.6f) * -12 * d + ay * 0.5f; }
        float k = Math.min(1, s * 0.9f);
        f.vx += (ax - f.vx) * k;
        f.vy += (ay - f.vy) * k;
        f.x += f.vx * s;
        f.y += f.vy * s;
        if (f.shape != Reef.JELLY && Math.abs(f.vx) > 3 * d) {
            float want = f.vx > 0 ? 1 : -1;
            f.face += (want - f.face) * Math.min(1, s * 3.2f);
        }
        // 오르내릴 때 몸을 살짝 기울임(천천히 따라감)
        float wantTilt = f.shape == Reef.JELLY ? 0 : (float) Math.atan2(f.vy, Math.abs(f.vx) + 6 * d) * 0.55f;
        wantTilt = Math.max(-0.32f, Math.min(0.32f, wantTilt));
        f.tilt += (wantTilt - f.tilt) * Math.min(1, s * 2.5f);
    }

    boolean lively() { return true; }

    // ── 톡 ──
    int tap(float x, float y) {
        lastCombo = 0;
        lastShower = false;
        if (w == 0) return TAP_NONE;
        lastPan = x / w;
        if (!locked && pill.contains(x, y)) return TAP_MENU;
        if (locked) return TAP_NONE;
        if (visitor != null && Math.hypot(x - visitor.x, y - visitor.y) < visitor.L * 0.8f) {
            double gift = r.befriend(clock);
            int idx = Reef.SPECIES + r.sea;
            burst(visitor.x, visitor.y, 14);
            addFx(9, visitor.x, visitor.y, null, 0xFFFFF4DE, 1.8f).sc = 1.3f;
            confetti(visitor.x, visitor.y, 36, 1.2f, BIT_COL);
            moment();
            for (int i = 0; i < 6; i++) addFx(2, visitor.x + (rnd.nextFloat() - 0.5f) * visitor.L, visitor.y, null, 0xFFF6A6B8, 1.6f);
            showToast(Reef.VISITOR[idx - Reef.SPECIES] + "와 친구가 됐어요! 물빛 +" + Reef.fmt(gift));
            visitor.x = w * 10; // 다음 step에서 퇴장 처리 대신 바로 치움
            visitor = null;
            lastShower = true;
            return TAP_ACT;
        }
        double v = r.tap(clock);
        int combo = r.combo;
        lastCombo = combo;
        lastShower = combo % Reef.COMBO_SHOWER == 0;
        addFx(0, x, y, null, combo >= 5 ? comboColor(combo) : 0xFFFFFFFF, 0.9f);
        addFx(1, x, y - 10 * d, "+" + Reef.fmt(Math.max(1, v)), 0xFFFFF4DE, 1.1f);
        if (combo >= 3) {
            fx.removeIf(e -> e.kind == 5); // 콤보 글자는 하나만
            addFx(5, w / 2f, h * 0.055f + 66 * d, combo + " 콤보", comboColor(combo), 0.9f);   // 위쪽 테이프 아래(홈 화면 아이콘과 안 겹치게)
        }
        if (lastShower) {
            burst(x, y, 18);
            for (int i = 0; i < 14; i++) addFx(3, rnd.nextFloat() * w, h * (0.1f + rnd.nextFloat() * 0.4f), null, 0xFF7FF3FF, 1.4f + rnd.nextFloat());
            int hearts = 0;   // 하트는 몇 마리만(화면이 어수선하지 않게)
            for (Fish f : fish) { f.heart = 1.2f; if (hearts < 5 && rnd.nextFloat() < 0.4f) { addFx(2, f.x, f.y - f.L * 0.4f, null, 0xFFF6A6B8, 1.1f); hearts++; } }
            showToast("물빛 소나기! ×" + String.format(java.util.Locale.US, "%.2f", Reef.comboMul(combo)));
        }
        Fish near = null;
        float nd = Float.MAX_VALUE;
        for (Fish f : fish) {
            float dd = (float) Math.hypot(f.x - x, f.y - y);
            if (dd < Math.max(f.L * fishScale(f) * 0.8f, 22 * d)) { f.heart = 1.2f; f.spin = 0.6f; addFx(2, f.x, f.y - f.L * 0.4f, null, 0xFFF6A6B8, 1.3f); if (dd < nd) { nd = dd; near = f; } }
        }
        if (near != null) { info = near; infoT = 3.2f; }
        // 톡 = 사료 주기: 그 자리에 종이 사료가 흩뿌려진다(콤보가 높으면 조금 더)
        dropFood(x, y, 3 + Math.min(3, combo / 4) + (lastShower ? 4 : 0));
        float sw = shellW();
        if (Math.abs(x - turtleX()) < sw * 0.5f && y > turtleY() - sw * 0.4f && y < turtleY() + 10 * d) {
            for (int i = 0; i < 3; i++) addFx(4, turtleX() + sw * 0.66f, turtleY() - sw * 0.12f - i * 6 * d, null, 0xFFFFFFFF, 2.5f);
        }
        return TAP_ACT;
    }

    // ── 사료 ──
    void dropFood(float x, float y, int n) {
        float top = h * 0.12f;
        y = Math.max(top, y);
        for (int i = 0; i < n; i++) {
            if (pellets.size() >= MAX_PELLETS) pellets.remove(0);   // 너무 많으면 오래된 것부터
            Pellet q = new Pellet();
            q.x = x + (rnd.nextFloat() - 0.5f) * 26 * d;
            q.y = y + (rnd.nextFloat() - 0.5f) * 14 * d;
            q.vx = (rnd.nextFloat() - 0.5f) * 40 * d;
            q.vy = (-10 + rnd.nextFloat() * 14) * d;   // 살짝 튀었다 가라앉음
            q.rot = rnd.nextFloat() * 6.28f;
            q.spin = (rnd.nextFloat() - 0.5f) * 3;
            q.flip = rnd.nextFloat() * 6.28f;
            q.size = (4.2f + rnd.nextFloat() * 2.2f) * d;
            q.col = FOOD_COL[rnd.nextInt(FOOD_COL.length)];
            q.ground = h * (0.80f + rnd.nextFloat() * 0.05f);
            // 찢은 네모: 꼭짓점 넷을 조금씩 어긋나게
            float[] base = {-1, -0.8f, 1, -1, 0.9f, 0.9f, -0.9f, 1};
            for (int k = 0; k < 8; k++) q.shape[k] = base[k] * (0.75f + rnd.nextFloat() * 0.45f);
            pellets.add(q);
        }
    }

    private void stepPellets(float s) {
        for (int i = pellets.size() - 1; i >= 0; i--) {
            Pellet q = pellets.get(i);
            if (q.eaten) { pellets.remove(i); continue; }
            if (q.y < q.ground) {
                q.vy += (16 * d - q.vy) * Math.min(1, s * 1.6f);   // 물속이라 금방 느린 낙하 속도로
                q.vx *= (float) Math.pow(0.25, s);
                q.x += (q.vx + (float) Math.sin(q.flip * 0.7f) * 9 * d) * s;   // 팔랑팔랑 좌우
                q.y += q.vy * s;
                q.rot += q.spin * s;
                q.flip += s * 3.2f;
            } else {
                q.y = q.ground;
                q.rest += s;
                if (q.rest > 9) pellets.remove(i);   // 모래 위에서 9초 뒤 녹아 사라짐
            }
        }
    }

    /** 물고기 입(앞쪽 끝) 위치 */
    private float mouthX(Fish f) { return f.x + Math.signum(f.face == 0 ? 1 : f.face) * f.L * fishScale(f) * 0.45f; }
    private float fishScale(Fish f) { return f.young ? youngScale(f.grow) : 1; }

    /** 사료를 노리고 먹기. 해파리는 안 먹는다 */
    private void feed(Fish f, float s) {
        if (f.shape == Reef.JELLY) { f.food = null; return; }
        if (f.food != null && (f.food.eaten || !pellets.contains(f.food))) f.food = null;
        f.foodScan -= s;
        if (pellets.isEmpty()) { f.food = null; return; }
        if (f.foodScan <= 0) {
            f.foodScan = 0.35f + rnd.nextFloat() * 0.3f;
            Pellet best = null;
            float bd = w * 0.75f;
            for (Pellet q : pellets) {
                if (q.eaten) continue;
                float dd = (float) Math.hypot(q.x - f.x, q.y - f.y);
                // 다른 물고기가 노리는 알은 조금 덜 끌림(골고루 흩어져 먹게)
                for (Fish o : fish) if (o != f && o.food == q) { dd += f.L * 1.5f; break; }
                if (dd < bd) { bd = dd; best = q; }
            }
            f.food = best;
        }
        Pellet q = f.food;
        if (q == null) return;
        f.tx = q.x - Math.signum(q.x - f.x + 0.01f) * f.L * fishScale(f) * 0.4f;
        f.ty = q.y;
        f.retarget = 3;
        float mx = mouthX(f);
        if (Math.hypot(mx - q.x, f.y - q.y) < Math.max(6 * d, f.L * fishScale(f) * 0.3f)) {
            q.eaten = true;
            f.food = null;
            f.chomp = 1;
            eatenEvents++;
            eatPan = w > 0 ? q.x / w : 0.5f;
            for (int k = 0; k < 3; k++) addFx(6, q.x, q.y, null, q.col, 0.5f + rnd.nextFloat() * 0.3f);
            int baby = r.eat(f.sp, clock, nearMate(f));
            if (baby >= 0) born(baby, f);
        }
    }

    /** 먹은 물고기 근처(화면 너비 40% 안)의 같은 바다 다른 종 어른 중 가장 가까운 것, 없으면 -1 */
    private int nearMate(Fish f) {
        int best = -1;
        float bd = w * 0.4f;
        for (Fish o : fish) {
            if (o == f || o.young || o.visitor || o.sp == f.sp || o.sp / Reef.PER_SEA != f.sp / Reef.PER_SEA) continue;
            float dd = (float) Math.hypot(o.x - f.x, o.y - f.y);
            if (dd < bd) { bd = dd; best = o.sp; }
        }
        return best;
    }

    /** 새끼가 생김: 먼저 부모 곁에 종이 알이 톡 생긴다(깨는 건 stepEggs) */
    private void born(int sp, Fish parent) {
        int last = r.youngCount() - 1;
        long b = r.youngBorn.get(last)[0];
        Egg e = layEgg(r.youngSp.get(last), b, adultOf(sp, parent));
        e.newMix = r.lastMixNew;
        e.gift = r.lastMixGift;
        if (parent.sp != sp) { e.x = parent.x; e.y = parent.y + parent.L * 0.2f; }
        showToast(Reef.NAME[parent.sp] + "가 종이 알을 낳았어요");
    }

    private Egg layEgg(int[] y, long born, Fish mom) {
        int sp = y[0];
        Egg e = new Egg();
        e.sp = sp;
        e.born = born;
        e.mate = Reef.mateOf(y);
        e.rare = Reef.rareOf(y);
        e.grade = Reef.gradeOf(y);
        e.col = FishArt.mixCol(sp, e.mate, e.rare, e.grade);
        e.mom = mom;
        e.size = 34 * d * Reef.SIZE[sp] * 0.3f + 11 * d;
        if (mom != null) { e.x = mom.x - mom.face * mom.L * 0.35f; e.y = mom.y + mom.L * 0.2f; }
        else { e.x = turtleX() + (rnd.nextFloat() - 0.5f) * shellW() * 0.6f; e.y = h * 0.45f; }
        e.x = Math.max(e.size * 2, Math.min(w - e.size * 2, e.x));
        e.ground = h * (0.80f + rnd.nextFloat() * 0.04f);
        e.vx = (rnd.nextFloat() - 0.5f) * 10 * d;
        e.rot = (rnd.nextFloat() - 0.5f) * 0.6f;
        e.pop = 1;
        eggs.add(e);
        burst(e.x, e.y, 6);
        addFx(2, e.x, e.y - e.size, null, 0xFFF6A6B8, 1.3f);
        return e;
    }

    /** 알: 가라앉기 → 모래 위 흔들림(깰 때가 다가올수록 세게) → 네 귀 펴기 → 새끼 */
    private void stepEggs(float s) {
        for (int i = eggs.size() - 1; i >= 0; i--) {
            Egg e = eggs.get(i);
            e.t += s;
            if (e.pop > 0) e.pop = Math.max(0, e.pop - s * 3);
            if (e.y < e.ground) {
                e.y = Math.min(e.ground, e.y + 34 * d * s);
                e.x += (e.vx + (float) Math.sin(e.t * 1.7f) * 7 * d) * s;
                e.rot += (float) Math.sin(e.t * 1.7f) * 0.5f * s;
            } else {
                e.rest += s;
                e.rot += (0 - e.rot) * Math.min(1, s * 2);
            }
            if (e.t >= EGG_TIME) {
                if (e.open == 0) addUnfold();
                e.open += s / EGG_OPEN;
                if (e.open >= 1) { eggs.remove(i); hatchEgg(e); }
            }
        }
    }

    /** 알이 다 펴짐: 새끼가 그 자리에서 나와 부모 곁으로 */
    private void hatchEgg(Egg e) {
        int idx = youngIndex(e.born);
        if (idx < 0) return;
        Fish f = spawn(e.sp, false);
        f.young = true;
        f.born = e.born;
        setGene(f, e.mate, e.rare, e.grade);
        f.grow = r.growth(idx, clock);
        f.mom = adultOf(e.sp, e.mom);
        f.x = e.x;
        f.y = e.y - e.size * 0.3f;
        f.face = f.mom != null ? (f.mom.x >= f.x ? 1 : -1) : f.face;
        f.vy = -30 * d;
        f.hatch = 0.6f;
        fish.add(f);
        burst(f.x, f.y, 10);
        for (int k = 0; k < 6; k++) addFx(7, e.x, e.y, null, e.col[k % e.col.length], 0.9f + rnd.nextFloat() * 0.4f);
        for (int k = 0; k < 3; k++) addFx(2, f.x + (rnd.nextFloat() - 0.5f) * f.L, f.y - f.L * 0.3f, null, 0xFFF6A6B8, 1.5f);
        bornEvents++;   // 소리(맑은 두 음 + '촥')·바로 저장
        if (e.rare || e.grade > 0) for (int k = 0; k < 10; k++) addFx(3, f.x + (rnd.nextFloat() - 0.5f) * f.L * 2, f.y + (rnd.nextFloat() - 0.5f) * f.L, null, 0xFFFFF4DE, 1.2f + rnd.nextFloat());
        String who = (e.grade > 0 ? Reef.GRADE_NAME[e.grade] + " " : "") + (e.mate != e.sp ? Reef.NAME[e.sp] + "×" + Reef.NAME[e.mate] : Reef.NAME[e.sp]);
        if (e.newMix > 0) showToast((e.rare ? "물감 번짐 " : "새 색 ") + who + " 새끼! 도감 새 칸 · 물빛 +" + Reef.fmt(e.gift));
        else showToast((e.rare ? "물감 번짐 " : "") + who + " 새끼가 알에서 나왔어요!");
    }

    /** 콤보가 오를수록 민트 → 라벤더 → 분홍 → 버터 */
    static int comboColor(int combo) {
        int[] cs = {0xFF9FE3CF, 0xFFB9A7E8, 0xFFF6A6B8, 0xFFFFE08A};
        float k = Math.min(1f, (combo - 3) / (float) (Reef.COMBO_CAP - 3)) * (cs.length - 1);
        int i = Math.min(cs.length - 2, (int) k);
        return Poly.mix(cs[i], cs[i + 1], k - i);
    }

    void showRecap(String s) { if (s != null) { recap = s; recapT = 7; } }
    void showToast(String s) { toast = s; toastT = 3.5f; }

    private Fx addFx(int kind, float x, float y, String s, int color, float life) {
        Fx e = new Fx();
        e.kind = kind; e.x = x; e.y = y; e.s = s; e.color = color; e.life = life;
        if (kind == 6) { e.vy = -8 * d; e.x += (rnd.nextFloat() - 0.5f) * 10 * d; }
        else if (kind == 7) { e.vy = -(18 + rnd.nextFloat() * 22) * d; e.s = String.valueOf((rnd.nextFloat() - 0.5f) * 60); }
        else e.vy = kind == 1 ? -30 * d : kind == 2 ? -24 * d : kind == 4 ? -40 * d : kind == 3 ? -6 * d : kind == 5 ? -14 * d : 0;
        fx.add(e);
        return e;
    }

    // ── 특별한 순간 ──
    /** 축하 소리 + 저장(다리·배경화면은 grownEvents를 보고 ReefAudio.baby()를 부르고 저장한다) */
    private void moment() {
        moments++;
        addCelebrate();
        grownEvents++;
    }

    /** 거북 단계가 오름: 등딱지에서 빛이 터지고 꽃가루. 깨어날 때는 화면 위에서 꽃가루 비까지 */
    private void celebrateStage(boolean wake) {
        float tx = turtleX(), ty = turtleY() - shellW() * 0.18f;
        addFx(9, tx, ty, null, 0xFFFFF4DE, wake ? 2.6f : 1.8f).sc = wake ? 2f : 1.3f;
        confetti(tx, ty, wake ? 44 : 26, wake ? 1.5f : 1.1f, BIT_COL);
        if (wake) rain(26, BIT_COL);
        for (int i = 0; i < 5; i++) addFx(4, tx + shellW() * 0.66f, ty - i * 7 * d, null, 0xFFFFFFFF, 2.2f);
        for (Fish f : fish) f.heart = 1.4f;
        showToast(wake ? "거북이 깨어났어요!" : "거북이 " + Reef.STAGE_NAME[r.stage] + " 단계가 됐어요");
        moment();
    }

    /** 반짝·금박 물고기가 옴: 물 위에서 빛기둥이 내려와 그 물고기를 비추고 반짝 꽃가루 */
    private void celebrateGrade(Fish f, int grade) {
        Fx col = addFx(10, f.x, f.y, null, grade == 2 ? 0xFFFFE08A : 0xFFFFFFFF, grade == 2 ? 4.5f : 3.5f);
        col.follow = f;
        col.sc = (grade == 2 ? 1.25f : 1f);
        confetti(f.x, f.y, grade == 2 ? 30 : 20, 1f, grade == 2 ? GOLD_COL : PEARL_COL);
        showToast((grade == 2 ? "금박 " : "반짝 ") + Reef.NAME[f.sp] + iga(Reef.NAME[f.sp]) + " 왔어요!");
        moment();
    }

    /** x,y에서 위·옆으로 터지는 종이 꽃가루 */
    private void confetti(float x, float y, int n, float power, int[] cols) {
        for (int i = 0; i < n && bits.size() < MAX_BITS; i++) {
            Bit b = newBit(cols);
            double a = -Math.PI / 2 + (rnd.nextFloat() - 0.5f) * 2.4f;
            float v = (60 + rnd.nextFloat() * 110) * d * power;
            b.x = x; b.y = y;
            b.vx = (float) Math.cos(a) * v; b.vy = (float) Math.sin(a) * v;
            bits.add(b);
        }
    }

    /** 화면 위에서 천천히 내리는 꽃가루 비 */
    private void rain(int n, int[] cols) {
        for (int i = 0; i < n && bits.size() < MAX_BITS; i++) {
            Bit b = newBit(cols);
            b.x = rnd.nextFloat() * w; b.y = -rnd.nextFloat() * h * 0.25f;
            b.vx = (rnd.nextFloat() - 0.5f) * 20 * d; b.vy = (20 + rnd.nextFloat() * 25) * d;
            b.life += 1.5f;
            bits.add(b);
        }
    }

    private Bit newBit(int[] cols) {
        Bit b = new Bit();
        b.col = cols[rnd.nextInt(cols.length)];
        b.size = (3.5f + rnd.nextFloat() * 3.5f) * d;
        b.rot = rnd.nextFloat() * 6.28f;
        b.spin = (rnd.nextFloat() - 0.5f) * 8;
        b.flip = rnd.nextFloat() * 6.28f;
        b.tri = rnd.nextFloat() < 0.3f;
        b.life = 2.6f + rnd.nextFloat() * 1.2f;
        return b;
    }

    /** 물속 꽃가루: 처음엔 힘차게 퍼지다가 물에 막혀 느려지고 팔랑이며 가라앉는다 */
    private void stepBits(float s) {
        float drag = (float) Math.pow(0.12, s);
        for (int i = bits.size() - 1; i >= 0; i--) {
            Bit b = bits.get(i);
            b.t += s;
            b.vx *= drag;
            b.vy = b.vy * drag + 26 * d * s;
            b.x += (b.vx + (float) Math.sin(b.t * 2.4f + b.flip) * 9 * d) * s;
            b.y += b.vy * s;
            b.rot += b.spin * s;
            b.flip += s * 7;
            if (b.t >= b.life || b.y > h) bits.remove(i);
        }
    }

    private void drawBits(Canvas c) {
        for (Bit b : bits) {
            float a = Math.min(1, (b.life - b.t) / 0.7f), sq = (float) Math.cos(b.flip);
            int col = Poly.shade(b.col, 0.82f + 0.18f * Math.abs(sq));   // 뒤집힐 때 살짝 어두운 뒷면
            c.save();
            c.translate(b.x, b.y);
            c.rotate((float) Math.toDegrees(b.rot));
            c.scale(1, Math.max(0.12f, Math.abs(sq)));
            if (b.tri) Poly.tri(c, p, -b.size, b.size * 0.7f, b.size, b.size * 0.7f, 0, -b.size, Poly.alpha(col, a));
            else { p.setColor(Poly.alpha(col, a)); c.drawRect(-b.size, -b.size * 0.65f, b.size, b.size * 0.65f, p); }
            c.restore();
        }
    }

    /** 받침 있으면 "이", 없으면 "가" */
    static String iga(String w) {
        char ch = w.isEmpty() ? 'a' : w.charAt(w.length() - 1);
        return ch >= 0xAC00 && ch <= 0xD7A3 && (ch - 0xAC00) % 28 != 0 ? "이" : "가";
    }

    int bitsOnScreen() { return bits.size(); }
    boolean visitorWarning() { return visitWarn >= 0; }
    boolean visitorHere() { return visitor != null; }
    float visitorX() { return visitor == null ? -1 : visitor.x; }
    float visitorY() { return visitor == null ? -1 : visitor.y; }

    private void burst(float x, float y, int n) {
        for (int i = 0; i < n; i++) addFx(4, x + (rnd.nextFloat() - 0.5f) * 30 * d, y + (rnd.nextFloat() - 0.5f) * 20 * d, null, 0xFFFFFFFF, 1 + rnd.nextFloat());
    }

    // ── 그리기 ──
    void draw(Canvas c) {
        if (w == 0) return;
        float l = light();
        art.background(c, l);
        art.decor(c, true);
        art.turtle(c, l);
        art.decor(c, false);
        art.foreground(c);
        art.caustics(c, l);
        float night = 1 - l;
        drawPellets(c, l);
        drawEggs(c, l);
        for (Fish f : fish) {
            float glow = f.shape == Reef.JELLY ? 0.7f : r.sea == 2 ? 0.35f : night * 0.3f;
            float L = f.L * (1 - f.hatch * 0.5f) * fishScale(f) * (1 + 0.08f * f.chomp);
            float dir = f.spin > 0 ? (float) Math.cos(f.spin * 10) : f.face;
            if (Math.abs(dir) < 0.15f) dir = dir < 0 ? -0.15f : 0.15f;
            FishArt.draw(c, p, f.shape, f.col, f.x, f.y, L, dir, f.ph, glow, f.tilt * Math.abs(f.face));
        }
        if (visitor != null) FishArt.draw(c, p, visitor.shape, visitor.col, visitor.x, visitor.y, visitor.L, 1, visitor.ph, 1);
        drawBubbles(c, l);
        art.foregroundBlur(c, l);
        art.motes(c, l);
        art.roll(c);
        art.frame(c);
        drawFx(c);
        drawBits(c);
        if (!locked) drawPill(c);
        drawInfo(c);
        drawTexts(c);
        drawFirstHint(c);
    }

    /** 플랑크톤 빛점: 밤에 늘고 심해는 늘 */
    void drawDots(Canvas c, float l) {
        float a = r.sea == 2 ? 0.9f : (1 - l) * 0.8f;
        if (a <= 0.02f) return;
        for (int i = 0; i < dotX.length; i++) {
            float tw = 0.5f + 0.5f * (float) Math.sin(t * 1.3 + dotP[i]);
            p.setColor(Poly.alpha(i % 5 == 0 ? 0xFFFFE08A : 0xFF7FF3FF, a * tw * 0.8f));
            c.drawCircle(dotX[i] + (float) Math.sin(t * 0.2 + i) * 6 * d, dotY[i], (1.2f + tw) * d, p);
        }
    }

    private void drawBubbles(Canvas c, float l) {
        for (int i = 0; i < bubX.length; i++) {
            p.setColor(Poly.alpha(0xFFFFFFFF, 0.18f + 0.1f * l));
            c.drawCircle(bubX[i], bubY[i], bubS[i], p);
            p.setColor(Poly.alpha(0xFFFFFFFF, 0.5f));
            c.drawCircle(bubX[i] - bubS[i] * 0.3f, bubY[i] - bubS[i] * 0.3f, bubS[i] * 0.3f, p);
        }
    }

    private void drawFx(Canvas c) {
        for (Fx e : fx) {
            float k = e.t / e.life, a = 1 - k;
            switch (e.kind) {
                case 0:
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(2 * d);
                    p.setColor(Poly.alpha(e.color, a * 0.7f));
                    c.drawCircle(e.x, e.y, (8 + 50 * k) * d, p);
                    p.setColor(Poly.alpha(0xFF7FF3FF, a * 0.4f));
                    c.drawCircle(e.x, e.y, (4 + 30 * k) * d, p);
                    p.setStyle(Paint.Style.FILL);
                    break;
                case 1:
                    tp.setTextSize(15 * d);
                    tp.setColor(Poly.alpha(0xFF1E3A5A, a * 0.35f));
                    c.drawText(e.s, e.x + d, e.y + d, tp);
                    tp.setColor(Poly.alpha(e.color, a));
                    c.drawText(e.s, e.x, e.y, tp);
                    break;
                case 2: {
                    float s = 6 * d;
                    p.setColor(Poly.alpha(e.color, a));
                    c.drawCircle(e.x - s * 0.5f, e.y, s * 0.55f, p);
                    c.drawCircle(e.x + s * 0.5f, e.y, s * 0.55f, p);
                    Poly.tri(c, p, e.x - s, e.y + s * 0.15f, e.x + s, e.y + s * 0.15f, e.x, e.y + s * 1.1f, Poly.alpha(e.color, a));
                    break;
                }
                case 3:
                    p.setColor(Poly.alpha(e.color, a));
                    c.drawCircle(e.x, e.y, 2.2f * d * a, p);
                    break;
                case 4: {
                    float rr = (2.5f + 2 * k) * d;
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(1.2f * d);
                    p.setColor(Poly.alpha(0xFFFFFFFF, a * 0.8f));
                    c.drawCircle(e.x + (float) Math.sin(e.t * 5 + e.x) * 3 * d, e.y, rr, p);
                    p.setStyle(Paint.Style.FILL);
                    break;
                }
                case 5: {   // 콤보: 크림색 종이 테두리 글자(물빛 위에서도 또렷하게)
                    float pop = 1 + 0.35f * (float) Math.max(0, 1 - e.t * 8);
                    tp.setTextSize(19 * d * pop);
                    tp.setColor(Poly.alpha(0xFF1E3A5A, a * 0.3f));
                    c.drawText(e.s, e.x + d, e.y + 1.5f * d, tp);
                    tp.setStyle(Paint.Style.STROKE);
                    tp.setStrokeWidth(3.2f * d);
                    tp.setStrokeJoin(Paint.Join.ROUND);
                    tp.setColor(Poly.alpha(0xFFFFF8EC, a));
                    c.drawText(e.s, e.x, e.y, tp);
                    tp.setStyle(Paint.Style.FILL);
                    tp.setColor(Poly.alpha(Poly.shade(e.color, 0.78f), a));
                    c.drawText(e.s, e.x, e.y, tp);
                    break;
                }
                case 6: {   // 사료 부스러기
                    p.setColor(Poly.alpha(e.color, a * 0.9f));
                    float rr = 1.4f * d * (1 - k * 0.5f);
                    c.drawRect(e.x - rr, e.y - rr, e.x + rr, e.y + rr, p);
                    break;
                }
                case 8: {   // 꿈 거품: 점점 커지며 흔들려 오르는 투명 종이 원, 안에 작은 물고기
                    float grow = Math.min(1, e.t / 1.2f), rr = (10 + 8 * grow) * d, fade = Math.min(1, (e.life - e.t) / 1.2f) * Math.min(1, e.t * 3);
                    float bx = e.x + (float) Math.sin(e.t * 1.4) * 8 * d;
                    p.setColor(Poly.alpha(0xFFFFFFFF, 0.16f * fade));
                    c.drawCircle(bx, e.y, rr, p);
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(1.2f * d);
                    p.setColor(Poly.alpha(0xFFFFFFFF, 0.6f * fade));
                    c.drawCircle(bx, e.y, rr, p);
                    p.setStyle(Paint.Style.FILL);
                    p.setColor(Poly.alpha(0xFFFFFFFF, 0.7f * fade));
                    c.drawCircle(bx - rr * 0.4f, e.y - rr * 0.45f, rr * 0.14f, p);
                    if (fade > 0.3f) {
                        int sp = e.color;
                        FishArt.draw(c, p, Reef.SHAPE[sp], Reef.COL[sp], bx, e.y, rr * 1.15f, (float) Math.cos(e.t * 0.8) >= 0 ? 1 : -1, e.t * 4, 0);
                    }
                    break;
                }
                case 7: {   // 알이 깰 때 튀는 작은 색종이 조각(옆으로 퍼지며 팔랑)
                    float dx = Float.parseFloat(e.s) * d * k, rr = 2.2f * d * (1 - k * 0.4f), sq = Math.abs((float) Math.cos(e.t * 9));
                    p.setColor(Poly.alpha(e.color, a));
                    c.drawRect(e.x + dx - rr, e.y - rr * sq, e.x + dx + rr, e.y + rr * sq, p);
                    break;
                }
                case 9: {   // 빛 터짐: 부드러운 빛 원이 퍼지고 종이 띠 같은 빛살이 천천히 돈다
                    float grow = 1 - (1 - k) * (1 - k), R = (40 + 90 * grow) * d * e.sc, fade = Math.min(1, e.t * 5) * a;
                    for (int q = 3; q >= 1; q--) {
                        p.setColor(Poly.alpha(e.color, fade * 0.12f * q));
                        c.drawCircle(e.x, e.y, R * (0.35f + 0.22f * (3 - q)), p);
                    }
                    int rays = 10;
                    float rot = e.t * 0.5f, len = R * 1.5f;
                    for (int q = 0; q < rays; q++) {
                        double an = rot + q * Math.PI * 2 / rays, w0 = 0.07;
                        float r1 = len * (q % 2 == 0 ? 1 : 0.7f);
                        Poly.tri(c, p, e.x, e.y,
                                e.x + (float) Math.cos(an - w0) * r1, e.y + (float) Math.sin(an - w0) * r1,
                                e.x + (float) Math.cos(an + w0) * r1, e.y + (float) Math.sin(an + w0) * r1,
                                Poly.alpha(e.color, fade * 0.3f));
                    }
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(2.5f * d * a);
                    p.setColor(Poly.alpha(0xFFFFFFFF, a * 0.7f));
                    c.drawCircle(e.x, e.y, R * 0.9f, p);
                    p.setStyle(Paint.Style.FILL);
                    break;
                }
                case 10: {  // 빛기둥: 물 위에서 비스듬히 내려와 물고기를 따라 비춘다
                    float fx0 = e.follow != null && fish.contains(e.follow) ? e.follow.x : e.x, fy = e.follow != null && fish.contains(e.follow) ? e.follow.y : e.y;
                    e.x = fx0; e.y = fy;
                    float fade = Math.min(1, e.t / 0.5f) * Math.min(1, (e.life - e.t) / 1.2f);
                    float top = h * 0.03f, wt = 14 * d * e.sc, wb = 46 * d * e.sc, lean = (fx0 - w * 0.5f) * 0.12f;
                    for (int q = 0; q < 2; q++) {
                        float m = q == 0 ? 1.6f : 1f;
                        path.reset();
                        path.moveTo(fx0 - lean - wt * m, top);
                        path.lineTo(fx0 - lean + wt * m, top);
                        path.lineTo(fx0 + wb * m, fy + 20 * d);
                        path.lineTo(fx0 - wb * m, fy + 20 * d);
                        path.close();
                        p.setColor(Poly.alpha(e.color, fade * (q == 0 ? 0.08f : 0.16f)));
                        c.drawPath(path, p);
                    }
                    p.setColor(Poly.alpha(e.color, fade * 0.22f));
                    c.drawOval(fx0 - wb * 1.1f, fy - 10 * d, fx0 + wb * 1.1f, fy + 26 * d, p);
                    break;
                }
                case 11: {  // 해류 예고: 크림색 종이 리본 세 줄이 왼쪽에서 물결치며 흘러온다
                    float head = (e.t / (e.life - 1.2f)) * w * 1.3f, tail = head - w * 0.9f;
                    float fade = Math.min(1, (e.life - e.t) / 1f);
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeCap(Paint.Cap.ROUND);
                    for (int q = 0; q < 3; q++) {
                        float by = e.y + (q - 1) * h * 0.045f, amp = (7 + q * 2) * d;
                        path.reset();
                        boolean first = true;
                        for (float x = Math.max(0, tail); x <= Math.min(w, head); x += 10 * d) {
                            float yy = by + (float) Math.sin(x / (38 * d) - e.t * 4 + q * 1.7f) * amp;
                            if (first) { path.moveTo(x, yy); first = false; } else path.lineTo(x, yy);
                        }
                        if (first) continue;
                        p.setStrokeWidth((5 - q) * d);
                        p.setColor(Poly.alpha(e.color, fade * (0.45f - q * 0.08f)));
                        c.drawPath(path, p);
                    }
                    p.setStrokeCap(Paint.Cap.BUTT);
                    p.setStyle(Paint.Style.FILL);
                    break;
                }
                default: break;
            }
        }
    }

    /**
     * 종이 알 그리기: 색종이 네 귀를 가운데로 접은 네모(마름모). 접힌 귀는 종이 뒷면(연한 색)이 보이고 가운데에서 만난다.
     * 펼칠 때 귀가 하나씩 바깥으로 넘어가며(가운데 → 접는 선 → 바깥) 앞면 색이 드러난다.
     */
    private void drawEggs(Canvas c, float l) {
        for (Egg e : eggs) {
            float s = e.size * (1 + 0.35f * e.pop * e.pop), fade = e.open > 0.75f ? 1 - (e.open - 0.75f) / 0.25f : 1;
            float near = Math.max(0, (e.t - (EGG_TIME - 6)) / 6f);   // 깰 때가 다가오면 더 자주·세게 흔들림
            float wob = e.rest > 0 && e.open == 0 ? (float) Math.sin(e.t * (5 + near * 9)) * (0.06f + near * 0.16f) * (float) Math.max(0, Math.sin(e.t * 0.9f) * 0.5f + 0.6f) : 0;
            float rot = e.rot + wob, cs = (float) Math.cos(rot), sn = (float) Math.sin(rot);
            float cx = e.x, cy = e.y - s * 0.55f;
            int front = Poly.shade(e.col[0], 0.7f + 0.3f * l), back = Poly.shade(Poly.mix(e.col[1], 0xFFFFF8EC, 0.35f), 0.75f + 0.25f * l);   // 접힌 귀 = 짝에게서 온 무늬 색
            int crease = Poly.shade(e.col[0], 0.5f + 0.2f * l);
            // 꼭짓점(마름모): 위·오른쪽·아래·왼쪽
            float[] vx = {0, s, 0, -s}, vy = {-s, 0, s, 0};
            float[] X = new float[4], Y = new float[4];
            for (int k = 0; k < 4; k++) { X[k] = cx + vx[k] * cs - vy[k] * sn; Y[k] = cy + vx[k] * sn + vy[k] * cs; }
            // 그림자
            p.setColor(Poly.alpha(0xFF1E3A5A, 0.22f * fade));
            c.drawOval(cx - s * 1.05f, e.y - s * 0.12f + (e.ground - Math.min(e.y, e.ground)) * 0f, cx + s * 1.05f, e.y + s * 0.18f, p);
            // 바탕(앞면 색)
            Poly.quad(c, p, X[0], Y[0], X[1], Y[1], X[2], Y[2], X[3], Y[3], Poly.alpha(front, fade));
            // 접힌 귀 넷: 변 하나를 밑변으로, 끝이 가운데(닫힘) → 바깥(열림)
            for (int k = 0; k < 4; k++) {
                float o = e.open <= 0 ? 0 : Math.max(0, Math.min(1, (e.open - k * 0.15f) / 0.45f));
                float ax = X[k], ay = Y[k], bx = X[(k + 1) % 4], by = Y[(k + 1) % 4];
                float mx = (ax + bx) / 2, my = (ay + by) / 2;
                float tipx = cx + (mx - cx) * 2 * o, tipy = cy + (my - cy) * 2 * o;
                boolean flipped = o > 0.5f;
                int fc = flipped ? Poly.shade(front, 1.06f) : back;
                if (!flipped) fc = Poly.shade(fc, 1 - 0.06f * k);   // 귀마다 빛 받는 정도를 조금씩 다르게
                Poly.tri(c, p, ax, ay, bx, by, tipx, tipy, Poly.alpha(fc, fade));
                if (o < 0.98f) {
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(0.8f * d);
                    p.setColor(Poly.alpha(crease, 0.45f * fade));
                    c.drawLine(ax, ay, tipx, tipy, p);
                    c.drawLine(bx, by, tipx, tipy, p);
                    p.setStyle(Paint.Style.FILL);
                }
            }
            // 바깥 윤곽(배경에 묻히지 않게 진한 선) + 흰 종이 단면 테두리
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.3f * d);
            p.setColor(Poly.alpha(Poly.shade(e.col[0], 0.45f), 0.7f * fade));
            for (int k = 0; k < 4; k++) c.drawLine(X[k], Y[k], X[(k + 1) % 4], Y[(k + 1) % 4], p);
            p.setStrokeWidth(0.9f * d);
            p.setColor(Poly.alpha(0xFFFFFFFF, 0.55f * fade));
            c.drawLine(X[3], Y[3], X[0], Y[0], p);
            c.drawLine(X[0], Y[0], X[1], Y[1], p);
            p.setStyle(Paint.Style.FILL);
            // 가운데 작은 반짝(곧 깰 때)
            if (near > 0.3f && e.open == 0) {
                float tw = 0.5f + 0.5f * (float) Math.sin(e.t * 7);
                p.setColor(Poly.alpha(0xFFFFF4DE, (near - 0.3f) * tw * 0.9f));
                c.drawCircle(cx, cy, 1.8f * d, p);
            }
        }
    }

    /** 사료 그리기: 찢은 종이 네모, 아래 그림자, 위쪽 흰 섬유 테두리. 뒤집힐 때 납작해 보이게 */
    private void drawPellets(Canvas c, float l) {
        for (Pellet q : pellets) {
            float fade = q.rest > 7 ? 1 - (q.rest - 7) / 2f : 1;
            float sq = 0.35f + 0.65f * Math.abs((float) Math.cos(q.flip));
            float cs = (float) Math.cos(q.rot), sn = (float) Math.sin(q.rot), sz = q.size;
            float[] xy = new float[8];
            for (int k = 0; k < 4; k++) {
                float px = q.shape[k * 2] * sz, py = q.shape[k * 2 + 1] * sz * sq;
                xy[k * 2] = q.x + px * cs - py * sn;
                xy[k * 2 + 1] = q.y + px * sn + py * cs;
            }
            Poly.quad(c, p, xy[0] + 0.8f * d, xy[1] + 1.2f * d, xy[2] + 0.8f * d, xy[3] + 1.2f * d, xy[4] + 0.8f * d, xy[5] + 1.2f * d, xy[6] + 0.8f * d, xy[7] + 1.2f * d,
                    Poly.alpha(0xFF1E3A5A, 0.22f * fade));
            int col = Poly.shade(q.col, 0.75f + 0.25f * l);
            Poly.quad(c, p, xy[0], xy[1], xy[2], xy[3], xy[4], xy[5], xy[6], xy[7], Poly.alpha(col, fade));
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(0.7f * d);
            p.setColor(Poly.alpha(0xFFFFFFFF, 0.6f * fade * sq));
            c.drawLine(xy[0], xy[1], xy[2], xy[3], p);
            p.setStyle(Paint.Style.FILL);
        }
    }

    /** 위쪽 물빛 표시: 마스킹테이프 한 조각(톡 → 앱) */
    private void drawPill(Canvas c) {
        String s = "물빛 " + Reef.fmt(r.glow) + "   ·   초당 " + Reef.fmt(r.rate());
        tp.setTextSize(13.5f * d);
        float tw = tp.measureText(s);
        float pw = tw + 64 * d, ph = 34 * d, cx = w / 2f, top = h * 0.055f;
        pill.set(cx - pw / 2, top, cx + pw / 2, top + ph);
        art.tape(c, cx, top + ph / 2, pw, ph, 1.2f, PaperArt.TAPE_PINK);
        // 작은 거북 등딱지 표시(종이 반달)
        float ix = pill.left + 20 * d, iy = top + ph * 0.62f, ir = 8 * d;
        p.setColor(0xFF7FC4AE);
        c.drawArc(ix - ir, iy - ir, ix + ir, iy + ir, 180, 180, true, p);
        p.setColor(0xFF9FE3CF);
        c.drawArc(ix - ir, iy - ir, ix + ir, iy + ir, 180, 90, true, p);
        tp.setColor(0xFF5A3C4A);
        c.drawText(s, cx + 10 * d, top + ph * 0.5f + 5 * d, tp);
        // 거북 단계: 테이프 아래 작은 종이 점
        float dy = top + ph + 10 * d;
        for (int i = 0; i < Reef.STAGES; i++) {
            p.setColor(i < r.stage ? 0xEEFFF4DE : 0x44FFFFFF);
            c.drawCircle(cx + (i - 2) * 11 * d, dy, 3 * d, p);
        }
    }

    private void drawTexts(Canvas c) {
        float y0 = locked ? h * 0.36f : h * 0.17f;
        if (recapT > 0 && recap != null) card(c, recap, y0, Math.min(1, recapT));
        if (toastT > 0 && toast != null) card(c, toast, y0 + (recapT > 0 ? 48 * d : 0), Math.min(1, toastT));
        if (probe != null) card(c, probe, h * 0.50f, 1);
    }

    /** 알림: 크림색 종이 쪽지 한 장(살짝 기울고, 위 귀퉁이에 마스킹테이프, 아래로 번지는 그림자) */
    private void card(Canvas c, String s, float y, float a) {
        tp.setTextSize(13 * d);
        String t2 = s;
        while (tp.measureText(t2) > w * 0.78f && t2.length() > 4) t2 = t2.substring(0, t2.length() - 2);
        if (!t2.equals(s)) t2 += "…";
        float tw = tp.measureText(t2);
        RectF rc = new RectF(w / 2f - tw / 2 - 18 * d, y, w / 2f + tw / 2 + 18 * d, y + 38 * d);
        float tilt = (s.hashCode() % 3 - 1) * 0.9f;
        c.save();
        c.rotate(tilt, rc.centerX(), rc.centerY());
        for (int k = 3; k >= 1; k--) {
            p.setColor(Poly.alpha(0xFF061224, 0.07f * a));
            c.drawRoundRect(rc.left + k * 0.4f * d, rc.top + k * 1.1f * d, rc.right + k * 0.4f * d, rc.bottom + k * 1.1f * d, 5 * d, 5 * d, p);
        }
        p.setColor(Poly.alpha(0xFFFFF8EC, 0.95f * a));
        c.drawRoundRect(rc, 4 * d, 4 * d, p);
        p.setColor(Poly.alpha(0xFFF0E2C8, 0.9f * a));   // 아래쪽 종이 결 한 줄
        c.drawRect(rc.left + 6 * d, rc.bottom - 3 * d, rc.right - 6 * d, rc.bottom - 2.2f * d, p);
        c.restore();
        if (a > 0.5f) art.tape(c, rc.left + 14 * d, rc.top + 1 * d, 30 * d, 11 * d, -18 + tilt, PaperArt.TAPE_MINT);
        tp.setColor(Poly.alpha(0xFF5A3C4A, a));
        c.drawText(t2, w / 2f, y + 24.5f * d, tp);
    }

    /** 이름 쪽지에 쓸 글: '금박 민트비늘', 둘째 줄 '무늬는 무지개가시 · 새끼 42%' */
    String infoText(Fish f) {
        StringBuilder a = new StringBuilder();
        if (f.grade > 0) a.append(Reef.GRADE_NAME[f.grade]).append(' ');
        if (f.rare) a.append("물감 번짐 ");
        a.append(Reef.NAME[f.sp]);
        StringBuilder b = new StringBuilder();
        if (f.mate >= 0 && f.mate != f.sp) b.append("무늬는 ").append(Reef.NAME[f.mate]);
        if (f.young) { if (b.length() > 0) b.append(" · "); b.append("새끼 ").append(Math.round(f.grow * 100)).append("% 자람"); }
        else if (f.grade > 0) { if (b.length() > 0) b.append(" · "); b.append("수입 ").append((int) Reef.GRADE_MUL[f.grade]).append("배"); }
        return b.length() > 0 ? a + "\n" + b : a.toString();
    }

    /** 톡한 물고기 위에 작은 종이 이름표(물고기를 따라다니다 사라짐) */
    private void drawInfo(Canvas c) {
        if (infoT <= 0 || info == null) return;
        float a = Math.min(1, infoT / 0.4f) * Math.min(1, (3.2f - infoT) * 6);
        String[] ln = infoText(info).split("\n");
        tp.setTextSize(12 * d);
        float tw = 0;
        for (String l2 : ln) tw = Math.max(tw, tp.measureText(l2));
        float bw = tw + 22 * d, bh = (ln.length == 1 ? 26 : 42) * d;
        float cx = Math.max(bw / 2 + 8 * d, Math.min(w - bw / 2 - 8 * d, info.x)), top = info.y - info.L * fishScale(info) * 0.6f - bh - 8 * d;
        if (top < h * 0.12f) top = info.y + info.L * 0.6f + 8 * d;
        RectF rc = new RectF(cx - bw / 2, top, cx + bw / 2, top + bh);
        p.setColor(Poly.alpha(0xFF061224, 0.16f * a));
        c.drawRoundRect(rc.left + d, rc.top + 2 * d, rc.right + d, rc.bottom + 2 * d, 5 * d, 5 * d, p);
        p.setColor(Poly.alpha(info.grade == 2 ? 0xFFFFF1C8 : 0xFFFFF8EC, 0.96f * a));
        c.drawRoundRect(rc, 4 * d, 4 * d, p);
        if (info.grade > 0) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.3f * d);
            p.setColor(Poly.alpha(info.grade == 2 ? FishArt.GOLD : 0xFFB9A7E8, a));
            c.drawRoundRect(rc.left + 2.5f * d, rc.top + 2.5f * d, rc.right - 2.5f * d, rc.bottom - 2.5f * d, 3 * d, 3 * d, p);
            p.setStyle(Paint.Style.FILL);
        }
        art.tape(c, rc.centerX(), rc.top, 22 * d, 8 * d, 4, info.grade == 2 ? PaperArt.TAPE_BUTTER : PaperArt.TAPE_PINK);
        tp.setColor(Poly.alpha(0xFF5A3C4A, a));
        c.drawText(ln[0], cx, top + 17.5f * d, tp);
        if (ln.length > 1) { tp.setTextSize(10.5f * d); tp.setColor(Poly.alpha(0xFF7A6070, a)); c.drawText(ln[1], cx, top + 33 * d, tp); }
    }

    /** 처음 켰을 때(아직 한 번도 톡 안 함): 가운데에 '톡 해 보세요' 종이 쪽지와 손가락 파문 */
    private void drawFirstHint(Canvas c) {
        if (r.taps > 0 || locked) return;
        float y = h * 0.40f + (float) Math.sin(t * 1.6) * 4 * d;
        card(c, "빈 곳을 톡! 종이 사료를 뿌려요", y, 1);
        float k = (float) ((t * 0.8) % 1.0), cx = w / 2f, cy = y + 74 * d;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2 * d);
        p.setColor(Poly.alpha(0xFFFFF8EC, (1 - k) * 0.85f));
        c.drawCircle(cx, cy, (6 + 22 * k) * d, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(Poly.alpha(0xFFFFF8EC, 0.8f));
        c.drawCircle(cx, cy, 5 * d * (1 - 0.25f * (float) Math.sin(k * 3.14f)), p);
    }

    // 시험용
    int fishOnScreen() { return fish.size(); }
    int pelletCount() { return pellets.size(); }
    int youngOnScreen() { int n = 0; for (Fish f : fish) if (f.young) n++; return n; }
    int eggsOnScreen() { return eggs.size(); }
    /** 화면의 섞인 어른 수(유전자 맞추기 확인용) */
    int mixedAdultsOnScreen() { int n = 0; for (Fish f : fish) if (!f.young && (f.mate != f.sp || f.rare || f.grade > 0)) n++; return n; }
    boolean infoShown() { return infoT > 0 && info != null; }
    String infoNow() { return info == null ? null : infoText(info); }
    float fishX(int i) { return fish.get(i).x; }
    float fishY(int i) { return fish.get(i).y; }
    int gradedOnScreen(int g) { int n = 0; for (Fish f : fish) if (f.grade == g) n++; return n; }
    /** 화면의 섞인 새끼 수 */
    int mixedYoungOnScreen() { int n = 0; for (Fish f : fish) if (f.young && (f.mate != f.sp || f.rare)) n++; return n; }
    float eggX() { return eggs.isEmpty() ? -1 : eggs.get(0).x; }
    float eggY() { return eggs.isEmpty() ? -1 : eggs.get(0).y; }
    /** 엄마 곁에 붙어 있는 새끼 수 */
    int youngWithMom() { int n = 0; for (Fish f : fish) if (f.young && f.mom != null) n++; return n; }
    /** 새끼와 엄마 사이 거리(엄마 몸길이 배수), 엄마 없으면 -1 */
    float momGap() { for (Fish f : fish) if (f.young && f.mom != null) return (float) Math.hypot(f.x - f.mom.x, f.y - f.mom.y) / f.mom.L; return -1; }
    boolean visitorShown() { return visitor != null; }
    RectF pillRect() { return pill; }
}
