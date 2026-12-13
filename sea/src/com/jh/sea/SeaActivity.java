package com.jh.sea;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * 종이 바다(수족관, 모음 앱의 첫 벽지) 게임 화면: 배경화면 설정, 거북 깨우기, 물고기 들이기, 꾸미기, 도감, 이사.
 * 화면은 코드로만 만든다. 열려 있는 동안 1초마다 물빛을 쌓고 숫자·단추를 갱신한다.
 */
public class SeaActivity extends Activity {
    static final int BG = 0xFF14304A, CARD = 0xFF1E4664, INK = 0xFFFFF4DE, SUB = 0xFFA9C7DA, PINK = 0xFFF6A6B8, MINT = 0xFF9FE3CF, LAV = 0xFFB9A7E8, BUTTER = 0xFFFFE08A;
    private LinearLayout root;
    private float d;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final List<Runnable> live = new ArrayList<>();
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            Store.reef(SeaActivity.this).step(1);
            for (Runnable r : live) r.run();
            h.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        d = getResources().getDisplayMetrics().density;
        ScrollView sv = new ScrollView(this);
        sv.setBackground(SeaUi.background(d, BG, 1));
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setClipToPadding(false);
        int pad = (int) (18 * d);
        root.setPadding(pad, pad, pad, pad * 2);
        sv.addView(root);
        setContentView(sv);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
    }

    @Override
    protected void onResume() {
        super.onResume();
        String s = Store.catchUp(this);
        build();
        if (s != null) toast(s);
        h.postDelayed(tick, 1000);
    }

    @Override
    protected void onPause() {
        super.onPause();
        h.removeCallbacks(tick);
        Store.reef(this).lastSeen = System.currentTimeMillis();
        Store.save(this);
    }

    // ── 모음 앱(Paper World)이 덮어쓰는 곳. 단독 앱에선 이 게임 자체 배경화면(SeaWall)을 쓴다 ──
    /** 머리 아래 단추 하나(모음 앱: '종이 세계 지도'). 없으면 null */
    protected Button topButton() { return null; }
    protected boolean wallpaperSet() { return SeaWall.isSet(this); }
    protected void pickWallpaper() { SeaWall.pick(this); }

    private void build() {
        root.removeAllViews();
        live.clear();
        cards = 0;
        Reef r = Store.reef(this);

        SeaUi.Header head = new SeaUi.Header(this, "잠든 거북 바다", "종이 바다 · 그림은 모두 코드로 그렸어요");
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        hlp.leftMargin = hlp.rightMargin = -(int) (18 * d);
        hlp.topMargin = -(int) (18 * d);
        root.addView(head, hlp);
        gap(4);
        Button shelf = topButton();
        if (shelf != null) {
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, (int) (42 * d));
            slp.gravity = Gravity.START;
            root.addView(shelf, slp);
        }
        gap(12);

        if (!wallpaperSet()) {
            root.addView(button("배경화면으로 지정하기", PINK, v -> pickWallpaper()));
            root.addView(text("홈 화면이 바다가 돼요. 빈 곳을 톡 하면 종이 사료가 떨어지고 물빛이 모여요. 위쪽 테이프를 톡 하면 이 화면이 열려요.", 13, SUB, false));
            gap(14);
        }

        // 상태
        LinearLayout st = card();
        TextView glow = text("", 22, INK, true);
        TextView rate = text("", 13, SUB, false);
        TextView hint = text("", 13, MINT, false);
        st.addView(text(Reef.SEA_NAME[r.sea] + (r.moved > 0 ? "  ·  이사 " + r.moved + "번 (물빛 +" + Math.round((r.bonus() - 1) * 100) + "%)" : ""), 14, BUTTER, true));
        st.addView(glow);
        st.addView(rate);
        st.addView(hint);
        live.add(() -> {
            glow.setText("물빛 " + Reef.fmt(r.glow));
            rate.setText("초당 " + Reef.fmt(r.rate()) + "  ·  톡 한 번 " + Reef.fmt(r.tapValue()) + "  ·  물고기 " + r.fishCount() + "마리");
            hint.setText(r.hint());
        });
        root.addView(st);
        gap(14);

        tabs();
        gap(12);

        if (tab == 0) {
            // 살아 있는 바다 창: 배경화면 장면을 그대로 들여다보는 액자(톡 하면 사료도 뿌려짐)
            SeaPreview pv = new SeaPreview(this, Store.reef(this), d);
            pv.scene.startStage = pvFrom;   // 방금 깨웠으면 바다 창에서 축하
            pvFrom = -1;
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (int) (300 * d));
            root.addView(pv, plp);
            gap(14);
            // 거북
            LinearLayout tc = card();
            tc.addView(text("거북: " + Reef.STAGE_NAME[r.stage], 18, INK, true));
            StringBuilder dots = new StringBuilder();
            for (int i = 0; i < Reef.STAGES; i++) dots.append(i < r.stage ? "● " : "○ ");
            tc.addView(text(dots.toString().trim(), 15, PINK, false));
            if (!r.awake()) {
                int nextFish = Reef.unlockedSpecies(r.stage + 1) - Reef.unlockedSpecies(r.stage);
                int nextDecor = Reef.decorSlots(r.stage + 1) - Reef.decorSlots(r.stage);
                String gain = (r.stage + 1 == Reef.STAGES ? "거북이 눈을 떠요 · 새 바다로 이사할 수 있어요" : "등 위 산호가 자라요")
                        + (nextFish > 0 ? " · 새 물고기 " + nextFish + "종" : "") + (nextDecor > 0 ? " · 꾸미기 " + nextDecor + "칸" : "");
                tc.addView(text(gain, 13, SUB, false));
                Button wb = button("", MINT, v -> { int before = r.stage; if (r.wake()) { Store.save(this); pvFrom = before; build(); } });
                live.add(() -> { wb.setText("깨우기 · 물빛 " + Reef.fmt(r.nextStageCost())); wb.setEnabled(r.glow >= r.nextStageCost()); wb.setAlpha(wb.isEnabled() ? 1 : 0.5f); });
                tc.addView(wb);
            } else if (r.canMove()) {
                tc.addView(text("다음 바다: " + Reef.SEA_NAME[r.sea + 1] + ". 물고기와 물빛은 두고 가요(도감·꾸미기는 남고, 물빛 +30% 영구).", 13, SUB, false));
                tc.addView(button("새 바다로 이사하기", BUTTER, v -> { if (r.move()) { Store.save(this); build(); toast(Reef.SEA_NAME[r.sea] + "에 도착했어요"); } }));
            } else {
                tc.addView(text("모든 바다의 거북이 깨어났어요. 다음 판에서 더 많은 바다가 생겨요.", 13, SUB, false));
            }
            root.addView(tc);
            gap(14);
        }

        if (tab == 1) {
            // 물고기
            root.addView(sec("물고기 들이기"));
            gap(6);
            for (int i = r.sea * Reef.PER_SEA; i < (r.sea + 1) * Reef.PER_SEA; i++) {
                final int sp = i;
                boolean open = i % Reef.PER_SEA < Reef.unlockedSpecies(r.stage);
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding((int) (10 * d), (int) (6 * d), (int) (10 * d), (int) (6 * d));
                row.setBackground(SeaUi.row(d, CARD));
                row.addView(new FishIcon(this, Reef.SHAPE[sp], Reef.COL[sp], open), new LinearLayout.LayoutParams((int) (64 * d), (int) (48 * d)));
                LinearLayout mid = new LinearLayout(this);
                mid.setOrientation(LinearLayout.VERTICAL);
                mid.setPadding((int) (8 * d), 0, 0, 0);
                TextView nm = text(open ? Reef.NAME[sp] : "???", 15, open ? INK : SUB, true);
                TextView info = text("", 12, SUB, false);
                mid.addView(nm);
                mid.addView(info);
                row.addView(mid, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                if (open) {
                    Button bb = smallButton("", PINK, v -> {
                        if (!r.buy(sp)) return;
                        Store.save(this);
                        if (r.lastGrade > 0) toast(Reef.GRADE_NAME[r.lastGrade] + " " + Reef.NAME[sp] + "이 왔어요! 수입 " + (int) Reef.GRADE_MUL[r.lastGrade] + "배");
                        for (Runnable x : live) x.run();
                    });
                    live.add(() -> {
                        int sh = r.gradeCount(sp, 1), gd = r.gradeCount(sp, 2);
                        info.setText(r.fish[sp] + "/" + Reef.MAX_COPY + "마리 · 한 마리 초당 " + Reef.fmt(Reef.fishRate(sp) * r.bonus())
                                + (sh > 0 ? " · 반짝 " + sh : "") + (gd > 0 ? " · 금박 " + gd : ""));
                        boolean max = r.fish[sp] >= Reef.MAX_COPY;
                        bb.setText(max ? "가득" : "물빛 " + Reef.fmt(r.priceOf(sp)));
                        bb.setEnabled(!max && r.glow >= r.priceOf(sp));
                        bb.setAlpha(bb.isEnabled() ? 1 : 0.45f);
                    });
                    row.addView(bb);
                } else {
                    int need = 0;
                    while (sp % Reef.PER_SEA >= Reef.unlockedSpecies(need)) need++;
                    info.setText("거북 '" + Reef.STAGE_NAME[need] + "' 단계에서 만나요");
                }
                root.addView(row);
                gap(6);
            }
            gap(10);
        }

        if (tab == 2) {
            // 꾸미기
            root.addView(sec("꾸미기"));
            root.addView(text("능력치는 없어요. 바다를 내 마음대로 꾸며요.", 12, SUB, false));
            gap(6);
            for (int i = 0; i < Reef.DECORS; i++) {
                final int k = i;
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding((int) (12 * d), (int) (8 * d), (int) (10 * d), (int) (8 * d));
                row.setBackground(SeaUi.row(d, CARD));
                TextView nm = text(Reef.DECOR[i], 14, INK, true);
                row.addView(nm, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                if (r.decor[i]) {
                    row.addView(text("놓았어요", 13, MINT, true));
                } else if (!r.canDecor(i)) {
                    row.addView(text("거북이 더 깨면 열려요", 12, SUB, false));
                } else {
                    Button bb = smallButton("", LAV, v -> { if (r.buyDecor(k)) { Store.save(this); build(); } });
                    live.add(() -> { bb.setText("물빛 " + Reef.fmt(r.decorPrice(k))); bb.setEnabled(r.glow >= r.decorPrice(k)); bb.setAlpha(bb.isEnabled() ? 1 : 0.45f); });
                    row.addView(bb);
                }
                root.addView(row);
                gap(6);
            }
            gap(10);
        }

        if (tab == 3) {
            // 도감
            root.addView(sec("도감 " + r.seenCount() + "/" + (Reef.SPECIES + Reef.SEAS) + "  ·  희귀 " + r.gradeSeenCount() + "/" + Reef.SPECIES * 2));
            root.addView(text("같은 물고기라도 가끔 희귀한 개체가 와요. 반짝(진주빛 광택, 수입 2배)·금박(금종이 테두리, 수입 5배)은 들이거나 새끼가 태어날 때 나와요.", 12, SUB, false));
            gap(6);
            GridLayout grid = new GridLayout(this);
            grid.setColumnCount(4);
            int cell = (int) ((getResources().getDisplayMetrics().widthPixels - 36 * d) / 4);
            for (int i = 0; i < Reef.SPECIES + Reef.SEAS; i++) {
                boolean vis = i >= Reef.SPECIES;
                int vi = i - Reef.SPECIES;
                boolean known = vis ? r.friend[vi] : r.seen[i];
                LinearLayout cl = new LinearLayout(this);
                cl.setOrientation(LinearLayout.VERTICAL);
                cl.setGravity(Gravity.CENTER_HORIZONTAL);
                cl.addView(new FishIcon(this, vis ? Reef.VISITOR_SHAPE[vi] : Reef.SHAPE[i], vis ? Reef.VISITOR_COL[vi] : Reef.COL[i], known),
                        new LinearLayout.LayoutParams(cell, (int) (40 * d)));
                TextView nm = text(known ? (vis ? Reef.VISITOR[vi] : Reef.NAME[i]) : (vis ? "해류 손님" : "???"), 10, known ? INK : SUB, false);
                nm.setGravity(Gravity.CENTER);
                cl.addView(nm);
                if (!vis && (r.gradeSeen(i, 1) || r.gradeSeen(i, 2))) {
                    TextView gt = text((r.gradeSeen(i, 1) ? "반짝" : "") + (r.gradeSeen(i, 1) && r.gradeSeen(i, 2) ? " · " : "") + (r.gradeSeen(i, 2) ? "금박" : ""), 9, BUTTER, true);
                    gt.setGravity(Gravity.CENTER);
                    cl.addView(gt);
                }
                grid.addView(cl, new GridLayout.LayoutParams(new android.view.ViewGroup.LayoutParams(cell, (int) (78 * d))));
            }
            root.addView(grid);
            gap(14);
            root.addView(text("해류 손님은 몇 시간마다 배경화면을 지나가요. 지나갈 때 톡 하면 친구가 돼요(물빛 +5% 영구).", 12, SUB, false));
            gap(18);

            // 섞인 색 도감: 이 바다에서 본 종마다 9칸(같은 바다 다른 8종과 섞인 색 + 자기 자리 = 물감 번짐)
            root.addView(sec("섞인 색 도감 " + r.mixSeen() + "/" + Reef.MIX_TOTAL));
            gap(4);
            root.addView(text("새끼는 몸은 엄마를, 무늬와 지느러미 색은 곁에 있던 다른 물고기를 닮아요. 가끔 물감이 번진 새끼도 태어나요. 새 칸을 채우면 물빛 선물.", 12, SUB, false));
            gap(6);
            int mc = (int) ((getResources().getDisplayMetrics().widthPixels - 36 * d) / Reef.MIX_SLOTS);
            for (int sp = r.sea * Reef.PER_SEA; sp < (r.sea + 1) * Reef.PER_SEA; sp++) {
                if (!r.seen[sp]) continue;
                root.addView(text(Reef.NAME[sp] + "  " + r.mixSeen(sp) + "/" + Reef.MIX_SLOTS, 12, INK, true));
                LinearLayout mr = new LinearLayout(this);
                mr.setOrientation(LinearLayout.HORIZONTAL);
                for (int j = 0; j < Reef.MIX_SLOTS; j++) {
                    int mate = r.sea * Reef.PER_SEA + j;
                    boolean known = r.mxs[Reef.mixSlot(sp, mate)];
                    mr.addView(new FishIcon(this, Reef.SHAPE[sp], FishArt.mixCol(sp, mate, mate == sp), known), new LinearLayout.LayoutParams(mc, (int) (30 * d)));
                }
                root.addView(mr);
                gap(4);
            }
            gap(14);
        }

        if (tab == 4) {
            // 소리·확인
            root.addView(sec("소리와 실기 확인"));
            root.addView(text("휴대폰이 무음·진동이면 소리가 나지 않아요. 확인 모드를 켜면 배경화면 가운데에 페이지 넘김·톡 경로·fps가 보여요.", 12, SUB, false));
            gap(6);
            root.addView(toggle("톡 소리(물방울)", "sfx", true, () -> ReefAudio.get(this).tap(1, false, 0.5f)));
            gap(6);
            root.addView(toggle("잔잔한 물소리(배경화면이 보일 때)", "sea", false, () -> ReefAudio.get(this).refresh()));
            gap(6);
            root.addView(toggle("확인 모드", "probe", false, null));
            gap(6);
            LinearLayout fr = new LinearLayout(this);
            fr.setOrientation(LinearLayout.HORIZONTAL);
            fr.setGravity(Gravity.CENTER_VERTICAL);
            fr.setPadding((int) (12 * d), (int) (8 * d), (int) (10 * d), (int) (8 * d));
            fr.setBackground(SeaUi.row(d, CARD));
            fr.addView(text("배경화면 프레임 (배터리 비교용)", 14, INK, true), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            Button fb = smallButton(Store.fps(this) + "fps", MINT, null);
            fb.setOnClickListener(v -> {
                int n = Store.fps(this) == 25 ? 15 : 25;
                Store.prefs(this).edit().putInt("fps", n).apply();
                fb.setText(n + "fps");
                toast("홈 화면으로 나가면 " + n + "fps로 바뀌어요");
            });
            fr.addView(fb);
            root.addView(fr);
        }

        for (Runnable x : live) x.run();
    }

    /** 켜짐/꺼짐 한 줄. 바꾼 뒤 after 실행 */
    private View toggle(String label, String key, boolean def, Runnable after) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding((int) (12 * d), (int) (8 * d), (int) (10 * d), (int) (8 * d));
        row.setBackground(SeaUi.row(d, CARD));
        row.addView(text(label, 14, INK, true), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        SeaUi.Toggle b = new SeaUi.Toggle(this, PINK, 0xFF5C7A90);
        Runnable show = () -> b.set(Store.prefs(this).getBoolean(key, def));
        row.setOnClickListener(v -> {
            Store.prefs(this).edit().putBoolean(key, !Store.prefs(this).getBoolean(key, def)).apply();
            show.run();
            if (after != null) after.run();
        });
        show.run();
        row.addView(b);
        return row;
    }

    /**
     * 게임 화면 속 바다 창: 배경화면과 같은 장면(ReefScene)을 폰 한 화면 비율로 그려 거북 둘레만 보여 준다.
     * 물빛 계산은 화면의 1초 tick이 하므로 여기선 economy=false. 보일 때만 약 30fps로 다시 그림
     */
    static final class SeaPreview extends View {
        final ReefScene scene;
        private final float d;
        private long last;
        private final android.graphics.Path clip = new android.graphics.Path();
        private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float top;

        SeaPreview(Context c, Reef r, float d) {
            super(c);
            this.d = d;
            scene = new ReefScene(r, d);
            scene.economy = false;
            edge.setStyle(Paint.Style.STROKE);
            edge.setStrokeWidth(3 * d);
            edge.setColor(0xFFFFF4DE);
            setOnTouchListener((v, e) -> {
                if (e.getAction() == android.view.MotionEvent.ACTION_DOWN) {
                    if (scene.tap(e.getX(), e.getY() + top) == ReefScene.TAP_ACT) ReefAudio.get(c).tap(scene.lastCombo, scene.lastShower, scene.lastPan);
                    return true;
                }
                return false;
            });
        }

        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            int full = (int) (w * 2.05f);
            scene.size(w, full);
            top = full * 0.6f - h * 0.5f;   // 거북·산호가 가운데 오게
            clip.reset();
            clip.addRoundRect(new android.graphics.RectF(0, 0, w, h), 14 * d, 14 * d, android.graphics.Path.Direction.CW);
        }

        @Override protected void onDraw(Canvas c) {
            long now = android.os.SystemClock.uptimeMillis();
            double dt = last == 0 ? 0.04 : Math.min(0.1, (now - last) / 1000.0);
            last = now;
            scene.step(dt);
            if (scene.bornEvents > 0 || scene.grownEvents > 0) { ReefAudio.get(getContext()).baby(); scene.bornEvents = scene.grownEvents = 0; Store.save(getContext()); }
            if (scene.eatenEvents > 0) { ReefAudio.get(getContext()).eat(scene.eatPan); scene.eatenEvents = 0; }
            c.save();
            c.clipPath(clip);
            c.translate(0, -top);
            scene.draw(c);
            c.restore();
            c.drawPath(clip, edge);
            if (isShown()) postInvalidateDelayed(33);
        }
    }

    /** 도감·목록용 작은 물고기 그림 */
    static final class FishIcon extends View {
        private final int shape;
        private final int[] col;
        private final boolean known;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        FishIcon(Context c, int shape, int[] col, boolean known) {
            super(c);
            this.shape = shape;
            this.col = known ? col : new int[]{0xFF2E5A7A, 0xFF2E5A7A, 0xFF2A5070};
            this.known = known;
        }

        @Override
        protected void onDraw(Canvas c) {
            float L = Math.min(getWidth() * 0.75f, getHeight() * (shape == Reef.JELLY ? 1.0f : 1.3f));
            FishArt.draw(c, p, shape, col, getWidth() / 2f, getHeight() / 2f - (shape == Reef.JELLY ? L * 0.2f : 0), L, 1, 1.2f, 0);
        }
    }

    // ── 화면 도구 ──
    private TextView text(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(Font.get(this));
        t.setLineSpacing(0, 1.15f);
        return t;
    }

    private Button button(String s, int color, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextColor(0xFF14304A);
        b.setTextSize(15);
        b.setTypeface(Font.get(this));
        b.setBackground(SeaUi.button(d, color));
        b.setStateListAnimator(null);
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (int) (48 * d));
        lp.topMargin = (int) (8 * d);
        b.setLayoutParams(lp);
        return b;
    }

    protected Button smallButton(String s, int color, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextColor(0xFF14304A);
        b.setTextSize(13);
        b.setTypeface(Font.get(this));
        b.setBackground(SeaUi.button(d, color));
        b.setStateListAnimator(null);
        b.setMinWidth((int) (76 * d));
        b.setMinimumWidth((int) (76 * d));
        b.setMinHeight((int) (42 * d));
        b.setMinimumHeight((int) (42 * d));
        b.setPadding((int) (10 * d), 0, (int) (10 * d), 0);
        b.setOnClickListener(l);
        return b;
    }

    private LinearLayout card() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackground(SeaUi.card(d, CARD, CARD_TAPES[cards++ % CARD_TAPES.length], false, 0));
        return l;
    }

    /** 지금 고른 탭: 0 거북 1 물고기 2 꾸미기 3 도감 4 설정 */
    private int tab;
    /** 깨우기 직후 바다 창이 축하할 이전 단계(-1이면 없음) */
    private int pvFrom = -1;
    /** 시험용: 탭 바꿔 다시 그리기 */
    void showTab(int k) { tab = k; build(); }
    private static final String[] TABS = {"거북", "물고기", "꾸미기", "도감", "설정"};
    private static final int[] TAB_COL = {0xFFF6A6B8, 0xFF9FE3CF, 0xFFB9A7E8, 0xFFFBE38E, 0xFFA9C7DA};

    /** 종이 테이프 꼬리표 탭 다섯 개(고른 탭은 진하고 살짝 위로) */
    private void tabs() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.BOTTOM);
        for (int i = 0; i < TABS.length; i++) {
            final int k = i;
            boolean on = tab == i;
            TextView t = text(TABS[i], on ? 15 : 14, on ? 0xFF14304A : 0xFF3A5A72, true);
            t.setGravity(Gravity.CENTER);
            t.setBackground(SeaUi.tapeLabel(d, on ? TAB_COL[i] : (TAB_COL[i] & 0x00FFFFFF) | 0x88000000));
            t.setOnClickListener(v -> { if (tab != k) { tab = k; build(); } });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, (int) ((on ? 42 : 36) * d), 1);
            lp.leftMargin = lp.rightMargin = (int) (2 * d);
            lp.bottomMargin = on ? (int) (4 * d) : 0;
            bar.addView(t, lp);
        }
        root.addView(bar);
    }

    private static final int[] CARD_TAPES = {0xB0F6A6B8, 0xB09FE3CF, 0xB0B9A7E8};
    private int cards;

    /** 단락 제목: 형광펜 밑줄 */
    private TextView sec(String s) {
        TextView t = text(s, 18, INK, true);
        t.setBackground(SeaUi.marker(d, 0x663FA3C4));
        t.setPadding((int) (2 * d), 0, (int) (4 * d), 0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = (int) (4 * d);
        t.setLayoutParams(lp);
        return t;
    }

    private GradientDrawable round(int color, float r) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(r * d);
        return g;
    }

    private void gap(float dp) {
        View v = new View(this);
        root.addView(v, new LinearLayout.LayoutParams(1, (int) (dp * d)));
    }

    private void toast(String s) {
        Font.toast(this, s, true);
    }
}
