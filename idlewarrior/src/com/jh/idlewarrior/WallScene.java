package com.jh.idlewarrior;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

import java.util.Random;

/**
 * 라이브 배경화면판의 화면 한 장: 배경(고른 사진이나 기본 들판) 위에서 전사가 돌아다니며 싸운다.
 * 아이콘 위치를 알 수 없으므로 몬스터는 배경에 그린 '균열' 자리와 화면 가장자리에서 튀어나온다.
 * 홈 화면 페이지를 넘기면(xOffset) 카메라가 옆으로 움직여 전장이 옆으로 이어지고, 먼 산·언덕은 더 느리게 밀린다.
 * 그림 그리기와 터치 판정만 하고, 매 프레임 호출·저장·화면 켜짐 처리는 WarriorWall이 한다. (테스트에서 그대로 그릴 수 있게 분리)
 */
final class WallScene {
    /** 톡 결과 */
    static final int TAP_NONE = 0, TAP_HIT = 1, TAP_MENU = 2, TAP_MOVE = 4;   // 0·1·2는 종이 벽지 약속(TAP_NONE/ACT/MENU)과 같은 값

    final Context ctx;
    final GameState s;
    final BattleView battle, pill;
    final FieldView field;
    final float d;

    int w, h;
    /** 장면 1단위의 픽셀 수, 전장 전체 너비(화면보다 넓을 수 있다), 지금 페이지 위치(0~1) */
    float su = 1, worldW, xOff = 0.5f;
    /** 런처가 페이지 넘김을 알려 주는지 (안 알려 주면 전장을 화면 너비로 둔다) */
    boolean paged;
    /** 전사 발 위치 (전장 좌표) */
    float spX, spY;
    private float goX, goY, runT;
    private boolean roaming, tapGoal;
    private float tapGoX, tapGoY;
    /** 몬스터가 튀어나오는 균열 자리 (전장 비율) */
    float[] spots;
    final WallBack back;
    /** 흐르는 시간(초): 구름·새·물결 */
    double anim;
    /** 홈 화면 페이지 수 */
    int pages = 1;
    /** 잠금화면에 보이는 중 (상태 막대·지역 이름을 숨기고 톡을 받지 않는다) */
    boolean locked;
    private final java.util.ArrayList<float[]> rip = new java.util.ArrayList<>();
    private int lastRegion = -99;
    private float firstOff = -1;
    private boolean offMoved;
    /** 런처가 페이지 위치를 안 알려 줄 때: 넘기는 손짓으로 센 페이지와, 거기로 서서히 바뀌는 지역 */
    int vPage;
    float regionNow;

    /** 홈 화면을 옆으로 넘기는 손짓 (dir +1 다음 쪽, -1 앞쪽). 런처가 페이지 위치를 알려 주면 쓰지 않는다. */
    void swipe(int dir) {
        if (paged) return;
        vPage += dir;
    }
    private double regionAt = -9;
    private final Random rnd = new Random();
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), q = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private float pillX, pillY, pillU;
    /** 전장 높이: 0 위쪽, 1 가운데(기본, 장면이 화면 한가운데에 오게), 2 아래쪽. 앱에서 고른다 */
    int band = 1;
    static final String[] BAND_NAME = {"위쪽", "가운데", "아래쪽"};
    private static final float[] BAND_LO = {0.27f, 0.52f, 0.66f}, BAND_HI = {0.40f, 0.62f, 0.86f}, HORIZON = {0.20f, 0.36f, 0.46f};
    float lo() { return h * BAND_LO[band]; }
    float hi() { return h * BAND_HI[band]; }
    private float hz() { return h * HORIZON[band]; }

    /** 전장 높이를 바꾼다 (전사를 새 높이로 옮기고 균열·언덕을 다시 놓는다) */
    void setBand(int b) {
        b = Math.max(0, Math.min(2, b));
        if (b == band) return;
        band = b;
        if (w > 0) { spY = (lo() + hi()) / 2; world(); clampSpot(); roaming = false; }
    }

    WallScene(Context c, GameState state) {
        ctx = c;
        s = state;
        d = c.getResources().getDisplayMetrics().density;
        battle = new BattleView(c);
        battle.state = s;
        battle.mobHudOff = true;
        pill = new BattleView(c);
        pill.state = s;
        pill.pill = true;
        field = new FieldView(c);
        field.state = s;
        field.battle = battle;
        field.scene = true;
        field.darkWall = false;   // 밝은 파스텔 땅이라 그림자·고리는 어둡게
        back = new WallBack(c);
    }

    /** 화면 크기가 정해지거나 바뀌었을 때 */
    void size(int width, int height) {
        boolean first = w == 0;
        w = width; h = height;
        su = Math.min(w * 0.62f / BattleView.W, h * 0.30f / BattleView.H);
        lay(battle, Math.round(BattleView.W * su), Math.round(BattleView.H * su));
        lay(field, w, h);
        pillU = Math.min(w * 0.62f / BattleView.PILL_W, 1.5f * d);
        lay(pill, Math.round(BattleView.PILL_W * pillU), Math.round(BattleView.PILL_H * pillU));
        pillX = (w - BattleView.PILL_W * pillU) / 2;
        pillY = Math.max(h * 0.045f, 30 * d);
        world();
        if (first) { spX = worldW / 2; spY = (lo() + hi()) / 2; }
        clampSpot();
    }

    /** 홈 화면 페이지 위치. step이 0이거나 1이면 페이지가 하나뿐이다. */
    void offsets(float x, float step) {
        xOff = Math.max(0, Math.min(1, x));
        // 페이지 위치가 실제로 바뀌는 걸 본 뒤에만 믿는다 (삼성 홈 화면처럼 늘 같은 값을 주는 런처가 있다)
        if (firstOff < 0) firstOff = xOff;
        else if (Math.abs(xOff - firstOff) > 0.01f) offMoved = true;
        boolean pg = step > 0 && step < 1 && offMoved;
        int n = pg ? Math.round(1 / step) + 1 : 1;
        if (pg != paged || n != pages) { paged = pg; pages = n; world(); clampSpot(); }
    }

    private void world() {
        float old = worldW;
        worldW = paged ? w * 1.7f : w;
        if (old > 0 && old != worldW) spX = spX / old * worldW;
        // 균열 자리: 전장을 가로질러 고르게, 땅 높이 안에서
        int n = paged ? 7 : 4;
        spots = new float[n * 2];
        Random sr = new Random(42);
        for (int i = 0; i < n; i++) {
            spots[i * 2] = (i + 0.3f + sr.nextFloat() * 0.4f) / n;
            spots[i * 2 + 1] = BAND_LO[band] + 0.01f + sr.nextFloat() * (BAND_HI[band] - BAND_LO[band]);
        }
        if (w > 0) back.size(w, h, worldW, hz(), pillY + BattleView.PILL_H * pillU, lo(), hi());
    }

    float camX() { return xOff * (worldW - w); }


    // ---------- 매 프레임 ----------

    /** 게임을 dt초 진행하고 전사를 옮긴다. */
    void step(double dt) {
        s.fieldLive = true;
        s.fieldPts = spots;
        s.spread = 1;   // 화면이 넓으니 한 줄이 아니라 위아래로 흩어져 싸운다
        anim += dt;
        // 손짓으로 센 페이지 쪽으로 지역이 0.4초쯤에 걸쳐 섞이며 바뀐다
        float gap = vPage - regionNow, st = (float) dt * 2.5f;
        regionNow = Math.abs(gap) <= st ? vPage : regionNow + Math.signum(gap) * st;
        s.update(dt);
        s.touch(System.currentTimeMillis());
        roam((float) dt);
        layout();
    }

    /** 무엇이 움직이는 중인지 (아니면 느리게 그려도 된다) */
    boolean lively() {
        return FieldView.busy(s) || s.travel || !s.mons.isEmpty() || !s.fxs.isEmpty() || !s.beams.isEmpty() || !s.corpses.isEmpty() || !s.pops.isEmpty()
                || s.time - s.atkAnim < 1 || s.dead || !rip.isEmpty() || s.tapComboOn() || recap != null;
    }

    void layout() {
        float cx = camX();
        field.unit = su;
        field.scrW = worldW; field.scrH = h; field.offX = cx; field.offY = 0;
        field.winX = spX - cx - GameState.WX * su;
        field.winY = spY - GameState.GROUND * su;
    }

    private void clampSpot() {
        if (w == 0) return;
        spX = Math.max(70 * su, Math.min(worldW - 70 * su, spX));
        spY = Math.max(lo(), Math.min(hi(), spY));
    }

    /** 전사가 자리를 옮기려 하면 새 자리로 달려간다. 화면 밖에 있으면 지금 보는 화면 쪽으로 잘 돌아온다. */
    private void roam(float dt) {
        if (!s.travel) { roaming = false; return; }
        if (!roaming) {
            if (tapGoal) { goX = tapGoX; goY = tapGoY; tapGoal = false; }
            else {
                float cx = camX();
                boolean seen = spX > cx && spX < cx + w;
                for (int i = 0; i < 10; i++) {
                    goX = !seen || rnd.nextFloat() < 0.6f ? cx + w * (0.15f + rnd.nextFloat() * 0.7f) : rnd.nextFloat() * worldW;
                    goY = lo() + rnd.nextFloat() * (hi() - lo());
                    if (Math.hypot(goX - spX, goY - spY) > w * 0.22f) break;
                }
            }
            goX = Math.max(70 * su, Math.min(worldW - 70 * su, goX));
            goY = Math.max(lo(), Math.min(hi(), goY));
            roaming = true;
            runT = 0;
        }
        runT += dt;
        float dx = goX - spX, dy = goY - spY;
        float dist = (float) Math.hypot(dx, dy), step = 230 * d * dt * Math.min(1, 0.35f + runT / 0.3f * 0.65f);
        if (Math.abs(dx) > 2) s.face = dx > 0 ? 1 : -1;
        if (dist <= step) {
            spX = goX; spY = goY;
            roaming = false;
            s.endTravel();
        } else {
            spX += dx / dist * step; spY += dy / dist * step;
        }
    }

    // ---------- 터치 ----------

    /**
     * 빈 곳을 톡 쳤을 때 (화면 좌표). 상태 막대를 치면 메뉴,
     * 몬스터 가까이면 칼바람 베기, 싸우는 몬스터가 없으면 전사가 그쪽으로 달려간다.
     */
    int tap(float x, float y) {
        if (!locked && x >= pillX && x <= pillX + BattleView.PILL_W * pillU && y >= pillY - 8 * d && y <= pillY + BattleView.PILL_H * pillU + 8 * d) {
            return TAP_MENU;
        }
        if (locked) return TAP_NONE;
        float sx = (x + camX() - (spX - GameState.WX * su)) / su, sy = (y - (spY - GameState.GROUND * su)) / su;
        boolean hit = s.tapStrike(sx, sy);
        rip.add(new float[]{x + camX(), y, (float) anim, hit ? 1 : 0});
        if (rip.size() > 8) rip.remove(0);
        if (hit) return TAP_HIT;
        if (s.mons.isEmpty() && !s.dead && !s.travel && y > lo() - 40 * d && y < hi() + 60 * d) {
            tapGoX = x + camX(); tapGoY = y; tapGoal = true;
            s.travelWanted = true;
            return TAP_MOVE;
        }
        return TAP_NONE;
    }

    // ---------- 그리기 ----------

    // ---------- Paper World 공통 종이 빛(paperkit): 맨 앞 흐린 풀잎 + 빛 알갱이. 매 프레임엔 붙이기만 ----------

    private final com.jh.paperkit.PaperKit.Focus leaf = new com.jh.paperkit.PaperKit.Focus();
    private final com.jh.paperkit.PaperKit.Bokeh bokeh = new com.jh.paperkit.PaperKit.Bokeh(12, 7, 0, 0, 0);
    private int leafW, leafH, leafReg = -1;
    private final Path leafPath = new Path();
    /** 지역마다 앞 풀잎 색: 초원·숲 풀빛, 사막 마른 풀, 설원 서리 풀, 화산 그을린 풀 */
    private static final int[] LEAF = {0xFF5E8A58, 0xFF4E7E68, 0xFFA89A60, 0xFFA8BCD4, 0xFF7A6070};

    /** 맨 앞 풀잎 한 무더기를 아주 작게 그려 둔다(초점 흐림). 크기·지역이 바뀔 때만 */
    private void makeLeaf(int reg) {
        leafW = w; leafH = h; leafReg = reg;
        Canvas fc = leaf.begin(w, h, 0.08f);
        Paint lp = new Paint(Paint.ANTI_ALIAS_FLAG);
        int col = com.jh.paperkit.PaperKit.dream(LEAF[reg], 1);
        float base = h * 1.02f;
        for (int i = 0; i < 7; i++) {
            float x = w * (0.02f + i * 0.055f), len = h * (0.16f + 0.07f * ((i * 37) % 5) / 4f), lean = w * (0.05f + 0.03f * (i % 3)) * (i % 2 == 0 ? 1 : 0.6f);
            leafPath.rewind();
            leafPath.moveTo(x - w * 0.025f, base);
            leafPath.quadTo(x + lean * 0.2f, base - len * 0.6f, x + lean, base - len);
            leafPath.quadTo(x + lean * 0.5f, base - len * 0.5f, x + w * 0.03f, base);
            leafPath.close();
            com.jh.paperkit.PaperKit.layer(fc, lp, leafPath, i % 2 == 0 ? col : com.jh.paperkit.PaperKit.shade(col, 1.15f), d, 2);
        }
    }

    private void paperLight(Canvas c, float cx) {
        if (back.lite) return;   // 절전: 빛 알갱이·풀잎 없이
        int reg = Math.max(0, Math.min(LEAF.length - 1, Math.round(region())));
        if (leafW != w || leafH != h || leafReg != reg) makeLeaf(reg);
        float span = w * 1.6f, x = -(((cx * 0.9f) % span) + span) % span;   // 가장 큰 패럴랙스
        leaf.draw(c, x + w * 0.0f, 0, 0.9f);
        if (x + span < w) leaf.draw(c, x + span, 0, 0.9f);
        bokeh.draw(c, w, h, anim, d, -cx * 0.08f, 0.55f, 0.85f);
    }

    void draw(Canvas c) {
        float cx = camX();
        // 톡 베기·강타 때 배경까지 살짝 흔들린다
        float sh = (float) Math.max(0, 1 - (s.time - s.shakeAt) / 0.18) * 3 * d;
        c.save();
        if (sh > 0) c.translate((float) Math.sin(anim * 90) * sh, (float) Math.cos(anim * 70) * sh * 0.6f);
        back.region = region();
        back.draw(c, cx, anim, lo(), hi(), spots, s.time);
        c.restore();
        // 어두운 중세 색감은 v37부터 픽셀랩 배경 그림 자체와 WallBack.vignette가 맡는다 (MULTIPLY로 덮으면 뭉개짐)
        field.tint = back.tint();
        field.onDraw(c);
        ripples(c, cx);
        pointer(c, cx);
        if (Paper.ON) paperLight(c, cx);
        if (!locked) {
            c.save();
            c.translate(pillX, pillY);
            pill.draw(c);
            c.restore();
            if (Paper.ON) {   // 상태 막대를 벽지에 마스킹테이프로 붙여 둔 느낌
                float pw = BattleView.PILL_W * pillU;
                Paper.tape(c, deco, decoPath, pillX + 4 * d, pillY + 3 * d, 30 * d, 10 * d, -38, Paper.TAPE_PINK);
                Paper.tape(c, deco, decoPath, pillX + pw - 4 * d, pillY + 3 * d, 30 * d, 10 * d, 38, Paper.TAPE_MINT);
            }
            regionBanner(c);
            comboBadge(c);
            mobBadge(c);
            // 채팅창: 전장 아래 왼쪽
            coach(c);
        }
        recapCard(c);
        if (probe != null) {
            p.setTextAlign(Paint.Align.LEFT);
            p.setTypeface(Game.pixelFont(ctx, false));
            p.setTextSize(11 * d);
            p.setColor(0xCC000000);
            c.drawRect(0, h - 40 * d, w, h - 20 * d, p);
            p.setColor(0xFFFFFFFF);
            c.drawText(probe, 8 * d, h - 26 * d, p);
            p.setTypeface(null);
        }
        if (Paper.ON) {   // 화면 전체가 벽지 한 장: 옅은 종이결 + 오른쪽 아래 말린 귀퉁이
            c.drawRect(0, 0, w, h, Ui.grainPaint());
            if (!locked) Paper.curl(c, deco, decoPath, w, h, 44 * d);
        }
    }

    /** 실기 확인 모드 문구 (null이면 숨김) */
    String probe;
    private String recap;
    private double recapAt = -99;

    /** 밀린 시간 요약을 몇 초 보여 준다 (null이면 아무것도 안 함) */
    void showRecap(String text) {
        if (text == null || text.isEmpty()) return;
        recap = text;
        recapAt = anim;
    }

    /** 요약 카드: 지역 이름 아래 크림 종이 쪽지. 6초 보이고 사라진다 */
    private void recapCard(Canvas c) {
        if (recap == null) return;
        float k = (float) ((anim - recapAt) / 6.0);
        if (k < 0 || k >= 1) { if (k >= 1) recap = null; return; }
        float al = k < 0.06f ? k / 0.06f : k > 0.85f ? (1 - k) / 0.15f : 1;
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(Game.pixelFont(ctx, false));
        p.setTextSize(12.5f * d);
        String[] lines = recap.split("\n");
        float lh = 17 * d, tw = 0;
        for (String l : lines) tw = Math.max(tw, p.measureText(l));
        float cw = tw + 28 * d, ch = lines.length * lh + 16 * d;
        float x = w / 2f, y = pillY + BattleView.PILL_H * pillU + 52 * d;
        p.setColor(WallBack.alpha(0xFF000000, Math.round(70 * al)));
        c.drawRoundRect(x - cw / 2 + 2 * d, y + 3 * d, x + cw / 2 + 2 * d, y + ch + 3 * d, 6 * d, 6 * d, p);
        p.setColor(WallBack.alpha(0xFFF3E6CC, Math.round(240 * al)));
        c.drawRoundRect(x - cw / 2, y, x + cw / 2, y + ch, 6 * d, 6 * d, p);
        p.setColor(WallBack.alpha(0xFF2A2018, Math.round(255 * al)));
        for (int i = 0; i < lines.length; i++) c.drawText(lines[i], x, y + 8 * d + lh * (i + 0.78f), p);
        p.setTypeface(null);
    }

    private final Paint deco = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final android.graphics.Path decoPath = new android.graphics.Path();

    // ---------- 처음 하는 사람 안내 (3단계) ----------

    /** 안내 단계: 0 톡 베기, 1 메뉴 열기, 2 환생·페이지 넘기기 소개, 3 끝. dirty면 서비스가 저장한다 */
    int tut = 3;
    boolean dirty;
    private double tutAt = -1;

    /** 메뉴를 열었다 (안내 2단계를 넘긴다) */
    void menuOpened() { if (tut == 1) { tut = 2; tutAt = anim; dirty = true; } }

    private void coach(Canvas c) {
        if (tut >= 3) return;
        if (tut == 0 && s.tapHits >= 3) { tut = 1; dirty = true; }
        if (tut == 2) { if (tutAt < 0) tutAt = anim; if (anim - tutAt > 9) { tut = 3; dirty = true; return; } }
        String[] msg = {"👆 구김이를 톡! 쳐서 펴 보세요  (" + Math.min(3, s.tapHits) + "/3)", "👆 맨 위 나무 막대를 누르면 성장·장비 메뉴가 열려요",
                "👉 홈 화면을 옆으로 넘기면 다른 지역이 나와요. 스테이지 30부터는 새로 오리기로 영구히 강해져요!"};
        String m = msg[tut];
        p.setTypeface(Game.pixelFont(ctx, true));
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(13 * d);
        float maxW = w - 40 * d;
        // 길면 두 줄로
        String l1 = m, l2 = null;
        if (p.measureText(m) > maxW) {
            int cut = m.lastIndexOf(' ', m.length() / 2 + 6);
            if (cut > 0) { l1 = m.substring(0, cut); l2 = m.substring(cut + 1); }
        }
        float bw = Math.min(maxW, Math.max(p.measureText(l1), l2 == null ? 0 : p.measureText(l2)) + 28 * d), bh = (l2 == null ? 34 : 54) * d;
        float y = Math.min(h - bh - 90 * d, spY + 70 * su);
        float bob = (float) Math.sin(anim * 3) * 2 * d;
        RectF box = new RectF((w - bw) / 2, y + bob, (w + bw) / 2, y + bh + bob);
        p.setColor(0xF0F2E2BC);
        c.drawRoundRect(box, 10 * d, 10 * d, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2 * d); p.setColor(0xFF8A5A2A);
        c.drawRoundRect(box, 10 * d, 10 * d, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF3A2414);
        c.drawText(l1, w / 2f, box.top + 22 * d, p);
        if (l2 != null) c.drawText(l2, w / 2f, box.top + 42 * d, p);
        p.setTypeface(null);
    }

    /** 지금 보는 페이지의 지역 (페이지 사이면 소수점) */
    float region() { return paged ? xOff * (pages - 1) : regionNow; }

    /** 톡 친 자리에 퍼지는 물결 (맞혔으면 금빛으로 크게) */
    private void ripples(Canvas c, float cx) {
        p.setStyle(Paint.Style.STROKE);
        for (int i = rip.size() - 1; i >= 0; i--) {
            float[] r0 = rip.get(i);
            float k = (float) ((anim - r0[2]) / 0.4);
            if (k >= 1) { rip.remove(i); continue; }
            boolean hit = r0[3] > 0;
            float rad = (hit ? 10 + 34 * k : 6 + 22 * k) * d;
            p.setStrokeWidth((hit ? 3.2f : 2f) * d * (1 - k));
            p.setColor(WallBack.alpha(hit ? 0xFFFFE070 : 0xFFFFFFFF, Math.round(220 * (1 - k))));
            c.drawCircle(r0[0] - cx, r0[1], rad, p);
        }
        p.setStyle(Paint.Style.FILL);
    }

    /** 페이지를 넘겨 다른 지역에 들어서면 지역 이름을 잠깐 띄운다 */
    private void regionBanner(Canvas c) {
        int ri = Math.round(region());
        if (ri != lastRegion) { if (lastRegion != -99) regionAt = anim; lastRegion = ri; }
        float k = (float) ((anim - regionAt) / 1.8);
        if (k < 0 || k >= 1) return;
        float al = k < 0.15f ? k / 0.15f : k > 0.7f ? (1 - k) / 0.3f : 1;
        int th = back.themeNow();
        String name = WallBack.REGION_ICON[th] + " " + WallBack.REGION[th] + " 지대";
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(17 * d);
        p.setTypeface(Game.pixelFont(ctx, true));
        float y = pillY + BattleView.PILL_H * pillU + 34 * d;
        p.setColor(WallBack.alpha(0xFF1A120B, Math.round(160 * al)));
        c.drawText(name, w / 2f + 1.5f * d, y + 1.5f * d, p);
        p.setColor(WallBack.alpha(Ui.GOLD_LT, Math.round(255 * al)));
        c.drawText(name, w / 2f, y, p);
        p.setTypeface(null);
    }

    /** 톡 콤보가 이어지는 동안 전사 머리 위에 콤보 수 */
    private void comboBadge(Canvas c) {
        if (!s.tapComboOn()) return;
        float x = spX - camX(), y = spY - (GameState.GROUND + 16) * su;
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(Game.pixelFont(ctx, true));
        float big = 1 + 0.25f * (float) Math.max(0, 1 - (s.time - s.shakeAt) / 0.15);
        p.setTextSize(15 * d * big * (s.tapCombo >= 10 ? 1.3f : 1));
        String txt = "톡 ×" + s.tapCombo;
        p.setColor(0xCC1A120B);
        c.drawText(txt, x + 1.5f * d, y + 1.5f * d, p);
        p.setColor(s.tapCombo >= 10 ? 0xFFFF8A3D : 0xFFFFE14D);
        c.drawText(txt, x, y, p);
        p.setTypeface(null);
    }

    /** 폭젠: 전장 위 하늘에 남은 시간과 몰이 수를 크게 띄운다 */
    private void mobBadge(Canvas c) {
        boolean on = s.mobCombo >= 8 && s.time - s.mobComboAt <= 1.6 && !s.dead;
        if (!s.frenzy && !on) return;
        float x = spX - camX(), y = spY - (GameState.GROUND + 34) * su;
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(Game.pixelFont(ctx, true));
        if (s.frenzy) {
            long l = GameState.frenzyLeft(GameState.wallNow()) / 1000;
            String tt = "🍃 틈바람 " + l / 60 + ":" + (l % 60 < 10 ? "0" : "") + l % 60;
            p.setTextSize(13 * d);
            float hw = p.measureText(tt) / 2 + 9 * d, ty = y - (on ? 44 : 0) * d;
            p.setColor(0xD9501810);
            c.drawRoundRect(x - hw, ty - 15 * d, x + hw, ty + 6 * d, 10 * d, 10 * d, p);
            p.setColor(0xFFFFD9A0);
            c.drawText(tt, x, ty, p);
        }
        if (on) {
            int n = s.mobCombo;
            float bump = (float) Math.max(0, 1 - (s.time - s.mobComboAt) / 0.16);
            p.setTextSize((22 + Math.min(14, n / 10f) + bump * 6) * d);
            String txt = n + " 몰아 펴기!";
            p.setColor(0xCC1A120B);
            c.drawText(txt, x + 2 * d, y + 2 * d, p);
            p.setColor(n >= 100 ? 0xFFFF4A6A : n >= 50 ? 0xFFFF7A3C : n >= 25 ? 0xFFFFA23F : 0xFFFFD34D);
            c.drawText(txt, x, y, p);
            if (n >= s.mobBest && n >= 20) {
                p.setTextSize(11 * d);
                p.setColor(0xFF7CE0FF);
                c.drawText("최고 기록!", x, y + 14 * d, p);
            }
        }
        p.setTypeface(null);
    }

    /** 전사가 다른 페이지에 있으면 화면 가장자리에 그쪽을 가리키는 표시를 띄운다. */
    private void pointer(Canvas c, float cx) {
        float x = spX - cx;
        if (x > -30 * d && x < w + 30 * d) return;
        boolean right = x > w;
        float ex = right ? w - 26 * d : 26 * d, ey = spY - 30 * su;
        p.setColor(0xCC2A1D12);
        c.drawCircle(ex, ey, 18 * d, p);
        p.setColor(Ui.GOLD);
        Path a = new Path();
        float dir = right ? 1 : -1;
        a.moveTo(ex + dir * 10 * d, ey);
        a.lineTo(ex - dir * 4 * d, ey - 8 * d);
        a.lineTo(ex - dir * 4 * d, ey + 8 * d);
        a.close();
        c.drawPath(a, p);
        p.setTextSize(11 * d);
        p.setTextAlign(Paint.Align.CENTER);
        p.setColor(0xFFFFF4D6);
        c.drawText("여백이", ex, ey + 32 * d, p);
    }

    private static void lay(View v, int vw, int vh) {
        v.measure(View.MeasureSpec.makeMeasureSpec(Math.max(1, vw), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(Math.max(1, vh), View.MeasureSpec.EXACTLY));
        v.layout(0, 0, Math.max(1, vw), Math.max(1, vh));
    }
}
