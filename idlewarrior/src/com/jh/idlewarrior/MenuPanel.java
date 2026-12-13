package com.jh.idlewarrior;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 전사를 눌렀을 때 뜨는 카드. 상태, 성장, 장비, 사냥 등을 보여준다. */
public class MenuPanel extends LinearLayout {
    public interface Host {
        void act(int id);
        void close();
    }

    public static final int REBIRTH = 5, SOUND = 8, HAPTIC = 39, ENH0 = 40, JOB0 = 10,
            ELIX0 = 60,
            HUNT0 = 100, POT_BUY = 110, POT_KEEP = 111, POT_AT = 112, BACK_AT = 113,
            POLY0 = 160, POLY_DRAW = 170, DOLL0 = 180, DOLL_DRAW = 190, SIEGE = 191, RES_BUY = 193, INS0 = 194,
            HASTE = 200, BRAVE = 201, AUTO_HASTE = 202, AUTO_BRAVE = 203, SCROLL = 204;
    private TextView hasteBtn, braveBtn, autoHasteBtn, autoBraveBtn, buffInfo, scrollBtn;
    static final int TABS = 9, NET_TAB = 6, LIN_TAB = 7;
    private final TextView[] polyBtn = new TextView[Lin.POLY.length], dollBtn = new TextView[Lin.DOLL.length], insBtn = new TextView[3];
    private TextView polyHead, dollHead, polyDrawBtn, dollDrawBtn, clanInfo, siegeInfo, siegeBtn, resInfo, resBtn, setInfo;

    private final Host host;
    private final float d;
    private final TextView title, gold, stats, care, msg;
    private final TextView rebirthBtn, rebirthInfo;
    private final TextView[] enhBtn = new TextView[3], item = new TextView[3];
    private final ImageView[] icon = new ImageView[3], skill = new ImageView[GameState.SKILL.length];
    private final LinearLayout[] page = new LinearLayout[TABS];
    private final TextView[] elixBtn = new TextView[GameState.ELIX.length];
    private TextView elixInfo, dexInfo;
    private int lastElix;
    private final TextView[] tab = new TextView[TABS], huntBtn = new TextView[GameState.HUNT.length], jobBtn = new TextView[4];
    private TextView lvInfo, enhHead, fbInfo, huntInfo, potInfo, potBuyBtn, potKeepBtn, potAtBtn, backAtBtn;
    private TextView jobInfo, soundBtn, hapticBtn, goal;
    private final TextView[] skillLabel = new TextView[GameState.SKILL.length];
    // 설명 창: 기술 그림을 누르면 무엇인지 보여 준다
    private TextView skillInfo;
    private int selSkill = -1;
    private GameState last;
    // 아이콘 칸(기술·장비·환생 문장) 바탕: 어두운 청동 소켓, 카드 칸: 빛바랜 양피지
    private static final int SLOT_COL = 0xFFF3EEFC, RELIC_COL = 0xFFFFF3E0;

    public MenuPanel(Context c, Host h) {
        super(c);
        host = h;
        d = c.getResources().getDisplayMetrics().density;
        setOrientation(VERTICAL);
        int p = dp(18);
        setPadding(p, dp(14), p, dp(20));   // 나무 테두리(10dp) 안쪽으로 여백
        setBackground(new Ui.Frame(Ui.PANEL, Ui.PARCH, dp(2)));
        setElevation(dp(8));

        LinearLayout head = row();
        // 머리띠: 어두운 나무 띠 위에 금빛 제목
        head.setBackground(new Ui.Frame(Ui.BANNER, Ui.wdk(), dp(2)));
        head.setPadding(dp(10), dp(6), dp(6), dp(8));
        title = label(16, Ui.GOLD_LT, true);
        title.setShadowLayer(0.01f, dp(1), dp(1), Ui.OUTLINE);
        head.addView(title, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        TextView x = label(18, Ui.CREAM, true);
        x.setText("✕");
        x.setPadding(dp(12), dp(4), dp(4), dp(4));
        x.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { host.close(); }
        });
        head.addView(x);
        addView(head);

        gold = label(15, Ui.GOLD_TXT, true);
        addView(gold, top(6));
        Drawable coin = art("i_gold");
        coin.setBounds(0, 0, dp(22), dp(22));
        gold.setCompoundDrawables(coin, null, null, null);
        gold.setCompoundDrawablePadding(dp(6));
        gold.setGravity(Gravity.CENTER_VERTICAL);
        stats = label(12, Ui.INK2, false);
        addView(stats, top(2));
        care = label(12, Ui.INK2, false);
        addView(care, top(2));
        // 다음 목표: 바로 다음 보상이 무엇이고 얼마나 남았는지 항상 보여 준다
        goal = label(12, Ui.INK, true);
        goal.setPadding(dp(20), dp(7), dp(20), dp(7));
        goal.setBackground(new Ui.Frame(Ui.RIBBON, 0xFFFBE38E, dp(2)));
        addView(goal, top(6));

        msg = label(13, 0xFFD9605A, true);
        msg.setGravity(Gravity.CENTER);
        msg.setMinHeight(dp(36));
        addView(msg, top(6));

        // 내용이 많아서 세 쪽으로 나눈다
        LinearLayout tb = row();
        tb.setBackground(new Ui.Frame(Ui.RULE, 0, dp(2)));
        final String[] tn = GameState.TAB;
        for (int i = 0; i < TABS; i++) {
            final int n = i;
            page[i] = new LinearLayout(c);
            page[i].setOrientation(VERTICAL);
            tab[i] = label(11, Ui.INK, true);
            tab[i].setText(tn[i]);
            tab[i].setGravity(Gravity.CENTER);
            tab[i].setPadding(dp(2), dp(9), dp(2), dp(8));
            tab[i].setOnClickListener(new OnClickListener() {
                @Override public void onClick(View v) {
                    if (last != null && !last.tabOpen(n)) {
                        msg.setText("🔒 「" + GameState.TAB[n] + "」은(는) " + GameState.tabWhen(n) + "에 열려요");
                        return;
                    }
                    boolean fresh = last != null && last.tabIsNew(n);
                    show(n);
                    helpTab = fresh ? n : -1;
                    if (fresh) { last.tabSeen(n); refresh(last, null); }
                }
            });
            LayoutParams tl = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1);
            tl.leftMargin = tl.rightMargin = dp(1);
            tb.addView(tab[i], tl);
        }
        addView(tb, top(2));
        for (int i = 0; i < TABS; i++) addView(page[i], top(6));
        LinearLayout pg = page[0];

        pg.addView(section("레벨 능력치 (훈련 없이 레벨이 곧 힘이에요)"), top(2));
        lvInfo = label(11, Ui.INK2, false);
        lvInfo.setMinLines(2);
        pg.addView(lvInfo, top(4));

        pg.addView(section("기술 (레벨이 오르면 배우고, 알아서 써요)"), top(10));
        LinearLayout rs = row();
        for (int i = 0; i < skill.length; i++) {
            LinearLayout col = new LinearLayout(c);
            col.setOrientation(VERTICAL);
            col.setGravity(Gravity.CENTER_HORIZONTAL);
            skill[i] = new ImageView(c);
            skill[i].setImageDrawable(art("s_" + i));
            skill[i].setBackground(new Ui.Frame(Ui.SLOT, SLOT_COL, dp(2)));
            skill[i].setPadding(dp(4), dp(4), dp(4), dp(4));
            final int si = i;
            col.setOnClickListener(new OnClickListener() {
                @Override public void onClick(View v) { selSkill = selSkill == si ? -1 : si; info(); }
            });
            col.addView(skill[i], new LayoutParams(dp(42), dp(42)));
            skillLabel[i] = label(10, Ui.INK2, true);
            skillLabel[i].setGravity(Gravity.CENTER);
            col.addView(skillLabel[i]);
            rs.addView(col, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        }
        pg.addView(rs, top(4));
        skillInfo = infoBox();
        pg.addView(skillInfo, top(4));

        pg.addView(section("종이 옷 (레벨 " + GameState.JOB_LV + "부터 · 언제든 바꿀 수 있어요)"), top(10));
        LinearLayout rj = row();
        for (int i = 0; i < 4; i++) {
            jobBtn[i] = button(rj, JOB0 + i, Ui.BTN_ARCANE);
            iconTop(jobBtn[i], "c" + i + "1_icon", 40);
        }
        pg.addView(rj, top(4));
        jobInfo = label(12, Ui.INK2, false);
        jobInfo.setMinLines(2);
        pg.addView(jobInfo, top(4));

        pg = page[2];
        pg.addView(section("새로 오리기 (처음부터 다시 시작하고 영구 보너스를 받아요)"), top(2));
        LinearLayout r3 = row();
        ImageView emblem = new ImageView(c);
        emblem.setImageDrawable(art("i_rebirth"));
        emblem.setBackground(new Ui.Frame(Ui.SLOT, SLOT_COL, dp(2)));
        emblem.setPadding(dp(4), dp(4), dp(4), dp(4));
        r3.addView(emblem, new LayoutParams(dp(46), dp(46)));
        rebirthInfo = label(12, Ui.INK2, false);
        LayoutParams il = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1.3f);
        il.leftMargin = dp(8);
        r3.addView(rebirthInfo, il);
        rebirthBtn = button(r3, REBIRTH, Ui.BTN_EMBER);
        pg.addView(r3, top(4));
        // 엘릭서: 환생으로 모은 영혼석으로 마시는 영구 능력치 (영혼석을 써도 영구 보너스 +5%씩은 줄지 않는다)
        pg.addView(section("진한 물감 (접힘 자국으로 마셔요 · 누르고 있으면 계속)"), top(10));
        LinearLayout rel = row();
        int[] elixCol = {Ui.BTN_EMBER, Ui.BTN_MOSS, Ui.BTN_SKY, Ui.BTN_ARCANE, Ui.BTN_GOLD};
        for (int i = 0; i < elixBtn.length; i++) {
            elixBtn[i] = button(rel, ELIX0 + i, elixCol[i]);
            elixBtn[i].setTextSize(11);
            elixBtn[i].setPadding(dp(2), dp(7), dp(2), dp(7));
            holdRepeat(elixBtn[i], ELIX0 + i);
        }
        pg.addView(rel, top(4));
        elixInfo = infoBox();
        elixInfo.setMinLines(2);
        pg.addView(elixInfo, top(4));


        enhHead = section("");
        pg.addView(enhHead, top(10));
        for (int i = 0; i < 3; i++) {
            item[i] = label(13, Ui.INK, true);
            icon[i] = new ImageView(c);
            LinearLayout ir = row();
            icon[i].setPadding(dp(5), dp(5), dp(5), dp(5));
            ir.addView(icon[i], new LayoutParams(dp(46), dp(46)));
            LayoutParams tl = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 3.2f);
            tl.leftMargin = dp(8);
            ir.addView(item[i], tl);
            enhBtn[i] = button(ir, ENH0 + i, Ui.BTN_GOLD);
            enhBtn[i].setTextSize(11);
            enhBtn[i].setPadding(dp(2), dp(6), dp(2), dp(6));
            holdRepeat(enhBtn[i], ENH0 + i);
            pg.addView(ir, top(3));
        }
        // 주문서 고르기
        LinearLayout rsc = row();
        scrollBtn = button(rsc, SCROLL, Ui.BTN_GOLD);
        scrollBtn.setTextSize(11); scrollBtn.setPadding(dp(2), dp(6), dp(2), dp(6));
        pg.addView(rsc, top(4));
        // 세트·각인: 희귀 이상 같은 등급 2·3개면 세트 효과, 희귀 이상에는 무작위 각인
        pg.addView(section("세트 · 각인 (희귀 이상 장비에 무작위 옵션이 붙고, 색종이 조각으로 다시 새길 수 있어요)"), top(10));
        setInfo = infoBox();
        setInfo.setMinLines(2);
        pg.addView(setInfo, top(4));
        LinearLayout rins = row();
        for (int i = 0; i < 3; i++) {
            insBtn[i] = button(rins, INS0 + i, Ui.BTN_ARCANE);
            insBtn[i].setTextSize(11);
            insBtn[i].setPadding(dp(2), dp(6), dp(2), dp(6));
        }
        pg.addView(rins, top(4));
        LinearLayout rsnd = row();
        TextView sl = label(12, Ui.MUTED, true);
        sl.setText("소리 · 진동");
        rsnd.addView(sl, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1.0f));
        soundBtn = button(rsnd, SOUND, Ui.BTN_MOSS);
        soundBtn.setPadding(dp(4), dp(6), dp(4), dp(6));
        hapticBtn = button(rsnd, HAPTIC, Ui.BTN_MOSS);
        hapticBtn.setPadding(dp(4), dp(6), dp(4), dp(6));
        page[2].addView(rsnd, top(6));
        // 사냥: 필드 보스 시간표, 사냥터 고르기, 물약·귀환 세팅
        pg = page[3];
        pg.addView(section("떠돌이 큰 구김 (2시간마다 정각에 15분 · 화면을 켜 두면 직접 펴 줘요)"), top(2));
        fbInfo = infoBox();
        fbInfo.setMinLines(2);
        pg.addView(fbInfo, top(4));
        pg.addView(section("구김 터 (위험할수록 경험치·드랍↑ · 큰 구김은 그대로)"), top(10));
        LinearLayout rh = row();
        int[] huntCol = {Ui.BTN_MOSS, Ui.BTN_SKY, Ui.BTN_ARCANE, Ui.BTN_EMBER};
        for (int i = 0; i < huntBtn.length; i++) {
            huntBtn[i] = button(rh, HUNT0 + i, huntCol[i]);
            huntBtn[i].setTextSize(11);
            huntBtn[i].setPadding(dp(2), dp(7), dp(2), dp(7));
        }
        pg.addView(rh, top(4));
        huntInfo = infoBox();
        pg.addView(huntInfo, top(4));
        pg.addView(section("물감 방울 · 책갈피 쉼터 (정해 두면 방치 중에도 그대로 움직여요)"), top(10));
        LinearLayout rp = row();
        potBuyBtn = button(rp, POT_BUY, Ui.BTN_GOLD);
        potKeepBtn = button(rp, POT_KEEP, Ui.BTN);
        potAtBtn = button(rp, POT_AT, Ui.BTN_MOSS);
        backAtBtn = button(rp, BACK_AT, Ui.BTN_SKY);
        for (TextView b : new TextView[]{potBuyBtn, potKeepBtn, potAtBtn, backAtBtn}) { b.setTextSize(11); b.setPadding(dp(2), dp(7), dp(2), dp(7)); }
        pg.addView(rp, top(4));
        potInfo = label(11, Ui.INK2, false);
        potInfo.setMinLines(2);
        pg.addView(potInfo, top(4));
        pg.addView(section("버프 (5분 · 자동을 켜 두면 색종이 조각이 넉넉할 때 알아서 써요)"), top(10));
        LinearLayout rbf = row();
        hasteBtn = button(rbf, HASTE, Ui.BTN_MOSS);
        autoHasteBtn = button(rbf, AUTO_HASTE, Ui.BTN);
        braveBtn = button(rbf, BRAVE, Ui.BTN_EMBER);
        autoBraveBtn = button(rbf, AUTO_BRAVE, Ui.BTN);
        for (TextView b : new TextView[]{hasteBtn, autoHasteBtn, braveBtn, autoBraveBtn}) { b.setTextSize(11); b.setPadding(dp(2), dp(7), dp(2), dp(7)); }
        pg.addView(rbf, top(4));
        buffInfo = label(11, Ui.INK2, false);
        buffInfo.setMinLines(2);
        pg.addView(buffInfo, top(4));
        pg.addView(section("접히면 (경험치가 조금 줄어요 · 풀이 있으면 막아 줘요)"), top(10));
        LinearLayout rrs = row();
        resInfo = label(11, Ui.INK2, false);
        resInfo.setMinLines(2);
        rrs.addView(resInfo, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 3f));
        resBtn = button(rrs, RES_BUY, Ui.BTN_GOLD);
        resBtn.setTextSize(11);
        resBtn.setPadding(dp(2), dp(7), dp(2), dp(7));
        pg.addView(rrs, top(4));


        // 변신·인형 수집과 도감
        pg = page[LIN_TAB];
        dexInfo = infoBox();
        dexInfo.setMinLines(2);
        pg.addView(dexInfo, top(2));
        polyHead = section("");
        pg.addView(polyHead, top(2));
        cardGrid(pg, polyBtn, POLY0, Lin.POLY_KEY);
        LinearLayout rpd = row();
        TextView pdl = label(11, Ui.MUTED, false);
        pdl.setText("칸을 누르면 종이 옷 입기 · 다시 누르면 벗어요");
        rpd.addView(pdl, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1.6f));
        polyDrawBtn = button(rpd, POLY_DRAW, Ui.BTN_EMBER);
        polyDrawBtn.setTextSize(11);
        polyDrawBtn.setPadding(dp(2), dp(6), dp(2), dp(6));
        pg.addView(rpd, top(4));
        dollHead = section("");
        pg.addView(dollHead, top(10));
        cardGrid(pg, dollBtn, DOLL0, Lin.DOLL_KEY);
        LinearLayout rdd = row();
        TextView ddl = label(11, Ui.MUTED, false);
        ddl.setText("인형 카드는 하나만 꺼내 둘 수 있어요 · 어깨 위에 떠다녀요");
        rdd.addView(ddl, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1.6f));
        dollDrawBtn = button(rdd, DOLL_DRAW, Ui.BTN_SKY);
        dollDrawBtn.setTextSize(11);
        dollDrawBtn.setPadding(dp(2), dp(6), dp(2), dp(6));
        pg.addView(rdd, top(4));
        // 혈맹원·공성전은 혈맹 탭에 (온라인 랭킹·혈맹 가입은 다이어트 v37에서 뺌)
        pg = page[NET_TAB];
        pg.addView(section("친구 · 구김 성 펴기 (친구들이 구김 펴기를 거들고, 주 1회 구김 성을 함께 펴요)"), top(2));
        clanInfo = infoBox();
        pg.addView(clanInfo, top(4));
        LinearLayout rsg = row();
        siegeInfo = infoBox();
        rsg.addView(siegeInfo, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 3f));
        siegeBtn = button(rsg, SIEGE, Ui.BTN_EMBER);
        siegeBtn.setTextSize(11);
        siegeBtn.setPadding(dp(2), dp(8), dp(2), dp(8));
        pg.addView(rsg, top(4));
        show(0);
    }

    /** 지금 보이는 탭, 처음 눌러 봐서 안내를 띄울 탭 (-1 없음) */
    private int curTab, helpTab = -1;

    public void show(int n) {
        if (n != curTab) helpTab = -1;
        curTab = n;
        for (int i = 0; i < TABS; i++) {
            page[i].setVisibility(i == n ? VISIBLE : GONE);
            // 고른 탭은 양피지 색으로 아래 내용과 이어지고, 나머지는 나무 탭
            tab[i].setBackground(new Ui.Frame(i == n ? Ui.TAB_ON : Ui.TAB_OFF, Ui.PARCH, dp(2)));
            tab[i].setTextColor(i == n ? Ui.INK : Ui.CREAM);
        }
    }

    /** 열린 탭과 다음에 열릴 탭 하나(자물쇠)만 보여 준다. 새로 열린 탭은 금빛 ✦ */
    private void tabs(GameState s) {
        if (!s.tabOpen(curTab)) show(0);
        int nx = s.tabNext();
        for (int i = 0; i < TABS; i++) {
            boolean open = s.tabOpen(i);
            tab[i].setVisibility(!GameState.tabGone(i) && (open || i == nx) ? VISIBLE : GONE);
            String t = !open ? "🔒" + GameState.TAB[i] : s.tabIsNew(i) ? GameState.TAB[i] + "✦" : GameState.TAB[i];
            if (!t.contentEquals(tab[i].getText())) tab[i].setText(t);
            tab[i].setAlpha(open ? 1f : 0.5f);
            if (i != curTab) tab[i].setTextColor(s.tabIsNew(i) ? Ui.GOLD_LT : Ui.CREAM);
        }
    }

    public void refresh(GameState s, String message) {
        last = s;
        Ui.pixel = s.pixel;
        if (pixel != s.pixel) { pixel = s.pixel; redraw(this); }
        title.setText("Lv." + s.level + " " + s.jobTitle() + " · " + GameState.ZONE[s.zone()] + " " + s.stage);
        gold.setText(GameState.fmt(s.gold) + " 조각     경험치 " + (int) (100 * s.exp / s.expNeed()) + "%");
        stats.setText("공격력 " + GameState.fmt(s.atk()) + "  ·  체력 " + GameState.fmt(s.maxHp())
                + "  ·  치명타 " + Math.round(s.critChance() * 100) + "%"
                + "  ·  공격속도 " + String.format(java.util.Locale.US, "%.2f", s.atkSpeed()) + "회/초");
        care.setText("마스킹테이프 " + s.wards + "장  ·  " + GameState.POT_NAME[s.potTier()] + " " + s.potions + "개  ·  풀 " + s.resScrolls + "장"
                + (s.attendN > 0 ? "  ·  오늘의 쪽지 " + s.attendN + "일째" : ""));
        s.checkTabs();
        tabs(s);
        String m = message != null ? message : s.need();
        if (m == null && helpTab >= 0) m = "「" + GameState.TAB[helpTab] + "」 " + GameState.TAB_HELP[helpTab];
        if (m == null) m = s.tabTip();
        msg.setText(m != null ? m : "열심히 펴 주는 중이에요 ✂️");
        lvInfo.setText(s.levelInfo());
        for (int i = 0; i < 3; i++) {
            enhBtn[i].setText(s.itemRarity(i) < 0 ? "덧대기" : (s.enhRisky(i) ? "⚠ 덧대기 +" : "덧대기 +") + (s.enh(i) + 1) + "\n" + GameState.fmt(s.enhCost(i)) + " 조각 " + Math.round(s.enhRate(i) * 100) + "%");
            enhBtn[i].setTextColor(s.enhRisky(i) ? 0xFF8A1F10 : Ui.INK);
            enhBtn[i].setAlpha(s.itemRarity(i) >= 0 && s.gold >= s.enhCost(i) ? 1f : 0.45f);
            String desc = s.itemDesc(i);
            item[i].setText(s.itemText(i) + (desc.isEmpty() ? "" : "\n" + desc));
            int rar = s.itemRarity(i);
            item[i].setTextColor(rar < 0 ? Ui.MUTED : GameState.RARITY_COLOR[rar]);
            // 장비마다 따로 그린 아이콘이 있으면 그것을, 없으면 등급 공통 아이콘을 쓴다
            String in = s.itemArt(i);
            if (in != null && !Res.has(getContext(), in)) in = "i_" + "wac".charAt(i) + GameState.RARITY_ART[rar];
            if (in == null) icon[i].setImageDrawable(null); else if (!in.equals(iconName[i])) icon[i].setImageDrawable(art(in));
            iconName[i] = in;
            icon[i].setAlpha(rar < 0 ? 0f : 1f);
            frame(i, rar);
        }
        enhHead.setText("장비 · 마스킹테이프 " + s.wards + "장" + (s.enhPity > 0 ? " · 다음 위험 덧대기 +" + 5 * s.enhPity + "%" : "")
                + " (+" + GameState.SAFE_ENH + "까지 늘 성공 · 그 위는 실패하면 +" + GameState.SAFE_ENH + "로 떨어질 수 있고 마스킹테이프가 막아 줘요 · 90분마다 1장)");
        fbInfo.setText(s.fbInfo());
        int hn = s.hunt;
        for (int i = 0; i < huntBtn.length; i++) {
            boolean open = s.huntOpen(i);
            huntBtn[i].setText((i == hn ? "✓ " : "") + GameState.HUNT[i] + "\n" + (open ? GameState.HUNT_TAG[i] : "스테이지 " + GameState.HUNT_OPEN[i]));
            huntBtn[i].setAlpha(!open ? 0.35f : i == hn ? 1f : 0.7f);
        }
        huntInfo.setText(s.huntInfo(hn));
        potBuyBtn.setText("물감 방울 10개\n" + GameState.fmt(s.potCost() * 10) + " 조각");
        potBuyBtn.setAlpha(s.gold >= s.potCost() ? 1f : 0.45f);
        potKeepBtn.setText("자동 구매\n" + (s.potKeep == 0 ? "끔" : s.potKeep + "개"));
        potAtBtn.setText("물감 방울 사용\n체력 " + s.potAt + "%");
        backAtBtn.setText("책갈피 쉼터\n" + (s.backAt == 0 ? "끔" : "체력 " + s.backAt + "%"));
        potInfo.setText("가진 " + GameState.POT_NAME[s.potTier()] + " " + s.potions + "개 (한 번에 체력 " + Math.round(s.potHeal() * 100) + "% · 하나 " + GameState.fmt(s.potCost()) + " 조각)"
                + "\n마신 물감 방울 " + s.potUsed + "개 · 쉼터행 " + s.recalls + "번 · 쉼터행은 접혀 쉼으로 치지 않아요");
        refreshLin(s);
        goal.setText("다음 목표 · " + s.nextGoal());
        soundBtn.setText(s.sound ? "효과음 켬" : "효과음 끔");
        soundBtn.setAlpha(s.sound ? 1f : 0.55f);
        hapticBtn.setText(s.haptic ? "진동 켬" : "진동 끔");
        hapticBtn.setAlpha(s.haptic ? 1f : 0.55f);
        dexInfo.setText("도감 · 종이 옷 " + s.polyOwned() + "/" + Lin.POLY.length
                + " (종류마다 공격 +1%) · 인형 카드 " + s.dollOwned() + "/" + Lin.DOLL.length + " (종류마다 체력 +1%) · 다 모으면 +5% 더");
        for (int i = 0; i < skill.length; i++) {
            boolean has = s.hasSkill(i);
            skill[i].setAlpha(has ? 1f : 0.3f);
            skillLabel[i].setText(has ? GameState.SKILL[i] : "Lv." + GameState.SKILL_LV[i]);
        }
        for (int i = 0; i < 4; i++) {
            jobBtn[i].setText(GameState.JOB[i] + (s.job == i ? " ✓" : ""));
            jobBtn[i].setAlpha(!s.canJob() ? 0.45f : s.job == i || s.job < 0 ? 1f : 0.7f);
            // 고른 직업은 지금 단계의 모습으로 보여준다
            if (s.job == i && s.tier() != shownTier[i]) { shownTier[i] = s.tier(); iconTop(jobBtn[i], "c" + i + s.tier() + "_icon", 40); }
        }
        jobInfo.setText(!s.canJob() ? "레벨 " + GameState.JOB_LV + "이 되면 네 가지 종이 옷 중 하나를 고를 수 있어요.\n레벨 40·70·100에 종이가 한 단계씩 좋아져요(신문지 → 색종이 → 한지 → 금박지)."
                : s.job < 0 ? "종이 옷을 골라 보세요. 레벨 40·70·100에 종이가 좋아지며(신문지 → 색종이 → 한지 → 금박지) 모습과 능력이 바뀌어요."
                : s.jobTitle() + ": " + s.jobDesc(s.job) + "\n전용 기술 · " + s.jobSkillDesc(s.job));
        int gain = s.rebirthGain();
        rebirthInfo.setText((gain > 0 ? s.rebirthPreview() + "\n" : "") + "모은 접힘 자국 " + s.soulsTotal + "개 (능력치·색종이 조각 +" + Math.round(s.soulsTotal * GameState.SOUL_PCT * 100) + "%) · 남은 " + s.souls + "개는 진한 물감에\n새로 오릴 때마다 인형 카드 1장");
        rebirthBtn.setText(gain > 0 ? "새로 오리기\n접힘 자국 +" + gain : "새로 오리기\n스테이지 " + GameState.REBIRTH_STAGE + "부터");
        rebirthBtn.setAlpha(gain > 0 ? 1f : 0.45f);
        for (int i = 0; i < elixBtn.length; i++) {
            elixBtn[i].setText(GameState.ELIX[i] + " " + s.elix(i) + "\n◆" + s.elixCost(i));
            elixBtn[i].setAlpha(s.souls >= s.elixCost(i) ? 1f : 0.45f);
        }
        elixInfo.setText(s.elixInfo(lastElix));
        info();
    }

    /** 고른 기술의 설명을 채운다. 고른 칸은 테두리로 표시한다. */
    private void info() {
        GameState s = last;
        if (s == null) return;
        skillInfo.setText(selSkill < 0 ? "기술 그림을 누르면 무슨 기술인지 나와요" : s.skillInfo(selSkill));
        for (int i = 0; i < skill.length; i++) {
            Ui.Frame f = (Ui.Frame) skill[i].getBackground();
            if (f.sel != (i == selSkill)) { f.sel = i == selSkill; skill[i].invalidate(); }
        }
    }

    /** 고른 칸은 금테로 두른다 */
    private void mark(TextView[] bs, int sel) {
        for (int i = 0; i < bs.length; i++) {
            Ui.Frame f = (Ui.Frame) bs[i].getBackground();
            if (f.sel != (i == sel)) { f.sel = i == sel; bs[i].invalidate(); }
        }
    }

    /** 렌더 확인용: 설명 창에 띄울 기술을 고른다 */
    void pick(int skillI) { selSkill = skillI; info(); }

    private void refreshLin(GameState s) {
        hasteBtn.setText("바람 물감\n" + GameState.fmt(s.hasteCost()) + " 조각");
        hasteBtn.setAlpha(s.gold >= s.hasteCost() ? 1f : 0.45f);
        braveBtn.setText("용기 스티커\n" + GameState.fmt(s.braveCost()) + " 조각");
        braveBtn.setAlpha(s.gold >= s.braveCost() ? 1f : 0.45f);
        autoHasteBtn.setText("자동 가속\n" + (s.autoHaste ? "켬" : "끔"));
        autoHasteBtn.setAlpha(s.autoHaste ? 1f : 0.6f);
        autoBraveBtn.setText("자동 용기\n" + (s.autoBrave ? "켬" : "끔"));
        autoBraveBtn.setAlpha(s.autoBrave ? 1f : 0.6f);
        buffInfo.setText(s.buffInfo());
        scrollBtn.setText("테이프: " + GameState.SCROLL[s.scrollMode] + " (누르면 바꾸기) · 반짝 테이프 " + s.blessScrolls + "장");
        for (int i = 0; i < 3; i++) {
            boolean ok = s.itemRarity(i) >= GameState.RARE;
            insBtn[i].setText(GameState.SLOT[i] + " 각인\n" + (ok ? GameState.fmt(s.insCost(i)) + " 조각" : "희귀부터"));
            insBtn[i].setAlpha(ok && s.gold >= s.insCost(i) ? 1f : 0.45f);
        }
        setInfo.setText(s.setInfo());
        resInfo.setText("풀 " + s.resScrolls + "/" + GameState.RES_MAX + "장 · 접혀 쉼 " + s.deaths + "번 · 풀로 막음 " + s.resUsed + "번"
                + "\n지역 큰 구김·떠돌이 큰 구김·구김 성 펴기에서 얻어요. 떠돌이 큰 구김·구김 성 펴기·질주 중엔 줄어드는 게 없어요");
        resBtn.setText("풀 1장\n" + GameState.fmt(s.resCost()) + " 조각");
        resBtn.setAlpha(s.gold >= s.resCost() && s.resScrolls < GameState.RES_MAX ? 1f : 0.45f);
        int pn = s.polyOwned(), dn = s.dollOwned();
        polyHead.setText("종이 옷 카드 " + pn + "/" + Lin.POLY.length + " (모은 종류마다 공격 +1% · 같은 카드가 겹치면 단계 ↑ · 지금 " + (s.polyKey() != null ? Lin.POLY[s.poly] : "종이 옷 안 함") + ")");
        dollHead.setText("인형 카드 " + dn + "/" + Lin.DOLL.length + " (모은 종류마다 체력 +1% · 지금 " + (s.dollKey() != null ? Lin.DOLL[s.doll] : "없음") + ")");
        for (int i = 0; i < Lin.POLY.length; i++) {
            int n = s.polyCount(i);
            polyBtn[i].setText(n == 0 ? "???\n" + GameState.RARITY[Lin.POLY_RAR[i]] : (s.poly == i ? "✓ " : "") + Lin.POLY[i] + "\n" + s.polyLv(i) + "단계 · " + s.polyInfo(i));
            polyBtn[i].setTextColor(n == 0 ? Ui.MUTED : GameState.RARITY_COLOR[Lin.POLY_RAR[i]] == GameState.RARITY_COLOR[0] ? Ui.INK : Ui.mix(GameState.RARITY_COLOR[Lin.POLY_RAR[i]], 0xFF000000, 0.35f));
            polyBtn[i].setAlpha(n == 0 ? 0.45f : s.poly == i ? 1f : 0.8f);
        }
        for (int i = 0; i < Lin.DOLL.length; i++) {
            int n = s.dollCount(i);
            dollBtn[i].setText(n == 0 ? "???\n" + GameState.RARITY[Lin.DOLL_RAR[i]] : (s.doll == i ? "✓ " : "") + Lin.DOLL[i] + "\n" + s.dollLv(i) + "단계 · " + s.dollInfo(i));
            dollBtn[i].setTextColor(n == 0 ? Ui.MUTED : GameState.RARITY_COLOR[Lin.DOLL_RAR[i]] == GameState.RARITY_COLOR[0] ? Ui.INK : Ui.mix(GameState.RARITY_COLOR[Lin.DOLL_RAR[i]], 0xFF000000, 0.35f));
            dollBtn[i].setAlpha(n == 0 ? 0.45f : s.doll == i ? 1f : 0.8f);
        }
        polyDrawBtn.setText("종이 옷 카드 뽑기\n" + GameState.fmt(s.polyCost()) + " 조각");
        polyDrawBtn.setAlpha(s.gold >= s.polyCost() ? 1f : 0.45f);
        dollDrawBtn.setText("인형 카드 뽑기\n" + GameState.fmt(s.dollCost()) + " 조각");
        dollDrawBtn.setAlpha(s.gold >= s.dollCost() ? 1f : 0.45f);
        clanInfo.setText(s.clanInfo());
        siegeInfo.setText(s.siegeInfo());
        siegeBtn.setText(s.siegeMon != null ? "펴는 중!" : s.siegeOpen() ? "구김 성\n펴기" : "이번 주\n다 폄");
        siegeBtn.setAlpha(s.siegeOpen() && s.siegeMon == null ? 1f : 0.45f);
    }


    /** 변신·인형 칸 8개 (4칸 두 줄). 몬스터 그림을 아이콘으로 */
    private void cardGrid(LinearLayout pg, TextView[] bs, int id0, String[] keys) {
        for (int r = 0; r < 2; r++) {
            LinearLayout rr = row();
            for (int k = 0; k < 4; k++) {
                int i = r * 4 + k;
                bs[i] = button(rr, id0 + i, RELIC_COL);
                bs[i].setTextSize(10);
                bs[i].setPadding(dp(2), dp(4), dp(2), dp(5));
                bs[i].setMinLines(2);
                iconTop(bs[i], "m_" + keys[i], 30);
            }
            pg.addView(rr, top(3));
        }
    }

    private TextView infoBox() {
        TextView t = label(11, Ui.INK, false);
        t.setBackground(new Ui.Frame(Ui.CARD, Ui.PARCH_LT, dp(2)));
        t.setPadding(dp(10), dp(8), dp(10), dp(8));
        t.setLineSpacing(dp(1), 1f);
        t.setMinLines(3);
        return t;
    }

    // ---------- 누르고 있으면 반복 ----------

    private final Handler hold = new Handler(Looper.getMainLooper());
    private Runnable holdTask;
    private final int[] shownTier = {1, 1, 1, 1};
    private boolean repeating;

    /** 지금 실행 중인 동작이 누르고 있어서 반복된 것인지. */
    public boolean repeating() { return repeating; }

    /** 누르면 한 번, 계속 누르고 있으면 0.4초 뒤부터 빠르게 반복한다. 손을 떼면 멈춘다. */
    private void holdRepeat(final View b, final int id0) {
        b.setOnClickListener(null);
        b.setClickable(true);
        b.setOnTouchListener(new OnTouchListener() {
            @Override public boolean onTouch(View v, MotionEvent e) {
                int a = e.getActionMasked();
                final int id = id0;
                if (a == MotionEvent.ACTION_DOWN && id < 0) return true;
                if (a == MotionEvent.ACTION_DOWN) {
                    stopHold();
                    if (id >= ELIX0 && id < ELIX0 + GameState.ELIX.length) lastElix = id - ELIX0;
                    host.act(id);
                    holdTask = new Runnable() {
                        @Override public void run() {
                            if (holdTask != this || !isAttachedToWindow()) return;
                            // +7 위 강화는 실패하면 떨어질 수 있으니 누르고 있어도 이어서 하지 않는다
                            if (id >= ENH0 && id < ENH0 + 3 && last != null && last.enhRisky(id - ENH0)) { stopHold(); return; }
                            repeating = true;
                            host.act(id);
                            repeating = false;
                            hold.postDelayed(this, 70);
                        }
                    };
                    hold.postDelayed(holdTask, 400);
                } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                    stopHold();
                }
                return true;
            }
        });
    }

    private void stopHold() {
        if (holdTask != null) hold.removeCallbacks(holdTask);
        holdTask = null;
    }

    @Override protected void onDetachedFromWindow() {
        stopHold();
        super.onDetachedFromWindow();
    }

    // ---------- 뷰 만들기 ----------


    /** 버튼 글자 위에 그림 아이콘을 올린다. */
    private void iconTop(TextView b, String name) { iconTop(b, name, 30); }

    private void iconTop(TextView b, String name, int size) {
        Drawable d = art(name);
        if (d == null) return;
        d.setBounds(0, 0, dp(size), dp(size));
        b.setCompoundDrawables(null, d, null, null);
        b.setCompoundDrawablePadding(dp(2));
    }

    private int dp(float v) { return Math.round(v * d); }

    // ---------- 도트 모드 ----------

    private boolean pixel;
    private final String[] iconName = new String[3];

    /** 그림 아이콘. 도트 판(px_)이 있으면 함께 들고 있다가, 그릴 때 지금 모드에 맞는 쪽을 그린다. 그림은 Res(assets)에서 이름으로 읽는다 */
    private Drawable art(String name) {
        android.graphics.Bitmap soft = Res.bitmap(getContext(), name);
        if (soft == null) return null;
        return new Art(soft, "px_" + name);
    }

    private final class Art extends Drawable {
        private final android.graphics.drawable.BitmapDrawable soft;
        private android.graphics.drawable.BitmapDrawable px;
        private final String pxName;
        private boolean pxTried;

        Art(android.graphics.Bitmap soft, String pxName) {
            this.soft = new android.graphics.drawable.BitmapDrawable(getResources(), soft);
            this.pxName = pxName;
        }

        @Override public void draw(android.graphics.Canvas c) {
            Drawable dr = soft;
            if (pixel) {
                if (!pxTried) {
                    pxTried = true;
                    android.graphics.Bitmap b = Res.bitmap(getContext(), pxName);
                    if (b != null) {
                        px = new android.graphics.drawable.BitmapDrawable(getResources(), b);
                        boolean paper = Paper.ON && Kiri.can(pxName);   // 코드 종이 그림은 부드럽게 줄인다
                        px.setFilterBitmap(paper);   // 도트는 확대해도 칸이 번지지 않게
                        px.setAntiAlias(paper);
                    }
                }
                if (px != null) dr = px;
            }
            dr.setBounds(getBounds());
            dr.draw(c);
        }

        @Override public int getIntrinsicWidth() { return soft.getIntrinsicWidth(); }
        @Override public int getIntrinsicHeight() { return soft.getIntrinsicHeight(); }
        @Override public void setAlpha(int a) { soft.setAlpha(a); if (px != null) px.setAlpha(a); }
        @Override public void setColorFilter(android.graphics.ColorFilter f) { }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    private void redraw(View v) {
        if (v instanceof TextView) {
            boolean bold = Boolean.TRUE.equals(v.getTag());
            ((TextView) v).setTypeface(Game.pixelFont(getContext(), bold));
        }
        v.invalidate();
        v.invalidateOutline();
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) redraw(g.getChildAt(i));
        }
    }

    private LayoutParams top(int m) {
        LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(m);
        return lp;
    }

    private LinearLayout row() {
        LinearLayout l = new LinearLayout(getContext());
        l.setOrientation(HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    private TextView label(int sp, int color, boolean bold) {
        TextView t = new TextView(getContext());
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTag(bold);   // 도트 글꼴과 기본 글꼴을 오갈 때 굵기를 기억해 둔다
        t.setTypeface(Game.pixelFont(getContext(), bold));
        return t;
    }

    /**
     * 칸 제목: 앞부분(이름)은 진한 잉크로 크게, 괄호 속 도움말은 옅고 작게. 아래에 가는 구분선.
     * 나중에 setText 해도 같은 모양이 되도록 TextView를 감싼다.
     */
    private TextView section(String s) {
        TextView t = new TextView(getContext()) {
            @Override public void setText(CharSequence text, BufferType type) {
                String str = text == null ? "" : text.toString();
                int cut = str.indexOf(" (");
                android.text.SpannableString sp = new android.text.SpannableString(str);
                if (cut > 0) {
                    sp.setSpan(new android.text.style.ForegroundColorSpan(Ui.MUTED), cut, str.length(), 0);
                    sp.setSpan(new android.text.style.RelativeSizeSpan(0.84f), cut, str.length(), 0);
                }
                super.setText(sp, BufferType.SPANNABLE);
            }
        };
        t.setTextSize(13);
        t.setTextColor(Ui.INK);
        t.setTag(true);
        t.setTypeface(Game.pixelFont(getContext(), true));
        t.setBackground(new Ui.Frame(Ui.RULE, 0, dp(1)));
        t.setPadding(0, 0, 0, dp(5));
        t.setText(s);
        return t;
    }

    private static int mix(int a, int b, float k) {
        int r = (int) (((a >> 16) & 255) + ((((b >> 16) & 255) - ((a >> 16) & 255)) * k));
        int g = (int) (((a >> 8) & 255) + ((((b >> 8) & 255) - ((a >> 8) & 255)) * k));
        int bl = (int) ((a & 255) + (((b & 255) - (a & 255)) * k));
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    private final int[] frameRar = {-2, -2, -2};

    /** 장비 아이콘 뒤에 등급 색 테두리를 깐다. */
    private void frame(int i, int rar) {
        if (frameRar[i] == rar) return;
        frameRar[i] = rar;
        if (rar < 0) { icon[i].setBackground(new Ui.Frame(Ui.SLOT, SLOT_COL, dp(2))); return; }
        int col = GameState.RARITY_COLOR[rar];
        icon[i].setBackground(new Ui.Frame(Ui.SLOT, Ui.mix(SLOT_COL, col, 0.22f), col, dp(2)));
    }

    private TextView button(LinearLayout parent, final int id, int color) {
        TextView b = label(13, Ui.INK, true);
        b.setGravity(Gravity.CENTER);
        // 테두리·윗빛·아래 그림자로 도드라진 단추. 누르면 꺼져 들어간다
        b.setBackground(new Ui.Frame(Ui.BUTTON, color, dp(2)));
        b.setPadding(dp(4), dp(10), dp(4), dp(10));
        b.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { host.act(id); }
        });
        LayoutParams lp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1);
        lp.leftMargin = lp.rightMargin = dp(3);
        parent.addView(b, lp);
        return b;
    }
}
