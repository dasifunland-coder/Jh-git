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

/** 전사를 눌렀을 때 뜨는 카드. 상태, 돌봄, 훈련, 장비를 보여준다. */
public class MenuPanel extends LinearLayout {
    public interface Host {
        void act(int id);
        void close();
    }

    public static final int FEED = 0, CHEER = 1, UP_ATK = 2, UP_HP = 3, UP_CRIT = 4, REBIRTH = 5, UP_SPD = 6, ROAM = 7, SOUND = 8, EVT = 9, HAPTIC = 39, PIXEL = 34, FIELD = 35, SCOUT = 36, PHONE = 37, NOTI = 38, UP_CDMG = 30, UP_GOLD = 31, UP_REGEN = 32, BUYN = 33, ENH0 = 40, JOB0 = 10, ALLY0 = 20,
            RELIC_FIND = 59, RELIC0 = 60, TREE0 = 80, TREE_RESET = 95,
            HUNT0 = 100, POT_BUY = 110, POT_KEEP = 111, POT_AT = 112, BACK_AT = 113,
            NET_B0 = 120, NET_NICK = 123, NET_A = 124, NET_B = 125, NET_C = 126,
            POLY0 = 160, POLY_DRAW = 170, DOLL0 = 180, DOLL_DRAW = 190, SIEGE = 191, WAY = 192, RES_BUY = 193, INS0 = 194,
            MK_BUY0 = 220, MK_BAG0 = 230, MK_LIST0 = 244, MK_ENH = 250, MK_ASK = 251, MK_SELL = 252, MK_NPC = 253, MK_ROLL = 254,
            HASTE = 200, BRAVE = 201, AUTO_HASTE = 202, AUTO_BRAVE = 203, SCROLL = 204, HARD = 205, CHAT = 206, DARK = 207;
    private TextView hasteBtn, braveBtn, autoHasteBtn, autoBraveBtn, buffInfo, scrollBtn, hardBtn, chatBtn, darkBtn;
    static final int TABS = 9, NET_TAB = 6, LIN_TAB = 7, MK_TAB = 8;
    private final TextView[] polyBtn = new TextView[Lin.POLY.length], dollBtn = new TextView[Lin.DOLL.length], insBtn = new TextView[3];
    private TextView polyHead, dollHead, polyDrawBtn, dollDrawBtn, clanInfo, siegeInfo, siegeBtn, logList, alignInfo, wayBtn, resInfo, resBtn, setInfo;

    private final Host host;
    private final float d;
    private final TextView title, gold, stats, care, msg;
    private final TextView feedBtn, cheerBtn, rebirthBtn, rebirthInfo, roamBtn;
    private final TextView[] upBtn = new TextView[7], enhBtn = new TextView[3], item = new TextView[3];
    private final ImageView[] icon = new ImageView[3], skill = new ImageView[GameState.SKILL.length];
    private final LinearLayout[] page = new LinearLayout[TABS];
    private final TextView[] relicBtn = new TextView[GameState.RELIC.length], nodeBtn = new TextView[GameState.NODE.length];
    private TextView relicHead, relicFindBtn, treeHead, treeResetBtn;
    private final TextView[] tab = new TextView[TABS], huntBtn = new TextView[GameState.HUNT.length], jobBtn = new TextView[4], allyBtn = new TextView[3];
    private static final int[] UP_ID = {UP_ATK, UP_HP, UP_CRIT, UP_SPD, UP_CDMG, UP_GOLD, UP_REGEN};
    private TextView buyBtn, upInfo, enhHead, fbInfo, huntInfo, potInfo, potBuyBtn, potKeepBtn, potAtBtn, backAtBtn;
    private int lastUp;
    private TextView jobInfo, allyInfo, soundBtn, hapticBtn, evtBtn, pixBtn, fieldBtn, scoutBtn, goal, achHead, achList;
    private final TextView[] quest = new TextView[3];
    private TextView phoneBtn, notiBtn, deskInfo;
    private final TextView[] skillLabel = new TextView[GameState.SKILL.length];
    // 설명 창: 유물·수련 칸이나 기술을 누르면 무엇인지 보여 주고, 올리기는 설명 창의 단추로만 한다
    private TextView skillInfo, pickInfo, pickBtn;
    private int selSkill = -1, selRelic = -1, selNode = -1;
    private GameState last;
    // 아이콘 칸(기술·장비·환생 문장) 바탕: 어두운 청동 소켓, 유물 칸: 빛바랜 양피지
    private static final int SLOT_COL = 0xFF3B2B1E, RELIC_COL = 0xFFEAD7AE;
    private final boolean[] relicIcon = new boolean[GameState.RELIC.length];
    private int pickIcon = -2;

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
        goal.setBackground(new Ui.Frame(Ui.RIBBON, 0xFFF6DC93, dp(2)));
        addView(goal, top(6));

        msg = label(13, 0xFF8A3F10, true);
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
                    if (n == NET_TAB) { Online.sync(getContext(), false); if (last != null) refresh(last, null); }
                    if (n == MK_TAB && last != null) refresh(last, null);
                }
            });
            LayoutParams tl = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1);
            tl.leftMargin = tl.rightMargin = dp(1);
            tb.addView(tab[i], tl);
        }
        addView(tb, top(2));
        for (int i = 0; i < TABS; i++) addView(page[i], top(6));
        LinearLayout pg = page[0];

        pg.addView(section("돌봄"), top(2));
        LinearLayout r1 = row();
        feedBtn = button(r1, FEED, Ui.BTN_GOLD);
        cheerBtn = button(r1, CHEER, Ui.BTN);
        iconTop(feedBtn, "i_meat");
        iconTop(cheerBtn, "i_cheer");
        pg.addView(r1, top(4));

        pg.addView(section("훈련 (누르고 있으면 계속 · 공격과 체력은 25단계마다 ×1.25)"), top(10));
        LinearLayout r2 = row(), r2b = row();
        String[] upIcon = {"i_atk", "i_hp", "i_crit", "i_spd", "fx_crit", "i_gold", "fx_heal"};
        for (int i = 0; i < 7; i++) {
            upBtn[i] = button(i < 4 ? r2 : r2b, UP_ID[i], Ui.BTN_STEEL);
            iconTop(upBtn[i], upIcon[i]);
            holdRepeat(upBtn[i], UP_ID[i]);
        }
        buyBtn = button(r2b, BUYN, Ui.BTN);
        pg.addView(r2, top(4));
        pg.addView(r2b, top(6));
        upInfo = label(11, Ui.INK2, false);
        upInfo.setMinLines(2);
        pg.addView(upInfo, top(4));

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

        pg = page[1];
        pg.addView(section("전직 (레벨 " + GameState.JOB_LV + "부터 · 언제든 바꿀 수 있어요)"), top(2));
        LinearLayout rj = row();
        for (int i = 0; i < 4; i++) {
            jobBtn[i] = button(rj, JOB0 + i, Ui.BTN_ARCANE);
            iconTop(jobBtn[i], "c" + i + "1_icon", 40);
        }
        pg.addView(rj, top(4));
        jobInfo = label(12, Ui.INK2, false);
        jobInfo.setMinLines(2);
        pg.addView(jobInfo, top(4));

        pg.addView(section("파티 (차례대로 영입 · 골드로 강화 · 누르고 있으면 계속)"), top(10));
        LinearLayout ra = row();
        for (int i = 0; i < 3; i++) {
            allyBtn[i] = button(ra, ALLY0 + i, Ui.BTN_MOSS);
            iconTop(allyBtn[i], "a" + i + "_icon", 40);
            holdRepeat(allyBtn[i], ALLY0 + i);
        }
        pg.addView(ra, top(4));
        allyInfo = label(12, Ui.INK2, false);
        allyInfo.setMinLines(3);
        pg.addView(allyInfo, top(4));

        pg = page[2];
        pg.addView(section("환생 (처음부터 다시 시작하고 영구 보너스를 받아요)"), top(2));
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

        LinearLayout rr = row();
        TextView rl = label(12, Ui.MUTED, true);
        rl.setText("싸우는 사이사이 화면 안을 돌아다녀요");
        rr.addView(rl, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 2.2f));
        roamBtn = button(rr, ROAM, Ui.BTN_MOSS);
        roamBtn.setPadding(dp(4), dp(6), dp(4), dp(6));
        pg.addView(rr, top(10));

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
        // 주문서 고르기와 하드코어(증발) 강화
        LinearLayout rsc = row();
        scrollBtn = button(rsc, SCROLL, Ui.BTN_GOLD);
        hardBtn = button(rsc, HARD, Ui.BTN_ROSE);
        for (TextView b : new TextView[]{scrollBtn, hardBtn}) { b.setTextSize(11); b.setPadding(dp(2), dp(6), dp(2), dp(6)); }
        pg.addView(rsc, top(4));
        // 세트·각인: 희귀 이상 같은 등급 2·3개면 세트 효과, 희귀 이상에는 무작위 각인
        pg.addView(section("세트 · 각인 (희귀 이상 장비에 무작위 옵션이 붙고, 골드로 다시 새길 수 있어요)"), top(10));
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
        sl.setText("소리 · 진동 · 이벤트");
        rsnd.addView(sl, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1.0f));
        soundBtn = button(rsnd, SOUND, Ui.BTN_MOSS);
        soundBtn.setPadding(dp(4), dp(6), dp(4), dp(6));
        hapticBtn = button(rsnd, HAPTIC, Ui.BTN_MOSS);
        hapticBtn.setPadding(dp(4), dp(6), dp(4), dp(6));
        evtBtn = button(rsnd, EVT, Ui.BTN);
        evtBtn.setPadding(dp(4), dp(6), dp(4), dp(6));
        page[2].addView(rsnd, top(6));
        LinearLayout rpx = row();
        TextView pl = label(12, Ui.MUTED, true);
        pl.setText("도트 그래픽 (전투 화면·메뉴·글자)");
        rpx.addView(pl, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 2.2f));
        pixBtn = button(rpx, PIXEL, Ui.BTN_ARCANE);
        pixBtn.setPadding(dp(4), dp(6), dp(4), dp(6));
        page[2].addView(rpx, top(6));
        LinearLayout rdk = row();
        TextView dkl = label(12, Ui.MUTED, true);
        dkl.setText("어두운 중세 색감 · 채팅창");
        rdk.addView(dkl, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1.2f));
        darkBtn = button(rdk, DARK, Ui.BTN_STEEL);
        darkBtn.setPadding(dp(4), dp(6), dp(4), dp(6));
        chatBtn = button(rdk, CHAT, Ui.BTN);
        chatBtn.setPadding(dp(4), dp(6), dp(4), dp(6));
        page[2].addView(rdk, top(6));
        LinearLayout rfd = row();
        TextView fl = label(12, Ui.MUTED, true);
        fl.setText("바탕화면 전장");
        rfd.addView(fl, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1.2f));
        fieldBtn = button(rfd, FIELD, Ui.BTN_SKY);
        fieldBtn.setPadding(dp(4), dp(6), dp(4), dp(6));
        scoutBtn = button(rfd, SCOUT, Ui.BTN_SKY);
        scoutBtn.setPadding(dp(4), dp(6), dp(4), dp(6));
        if (!IconScout.available(c)) scoutBtn.setVisibility(GONE);
        page[2].addView(rfd, top(6));
        // 배경화면판: 늘 바탕화면 전체가 전장이고 소리·알림 연동이 없다
        boolean wall = WarriorWall.available(c);
        if (wall) rfd.setVisibility(GONE);
        LinearLayout rph = row();
        TextView phl = label(12, Ui.MUTED, true);
        phl.setText("폰 상태 날씨 · 알림 상자");
        rph.addView(phl, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1.2f));
        phoneBtn = button(rph, PHONE, Ui.BTN_MOSS);
        phoneBtn.setPadding(dp(4), dp(6), dp(4), dp(6));
        notiBtn = button(rph, NOTI, Ui.BTN);
        notiBtn.setPadding(dp(4), dp(6), dp(4), dp(6));
        page[2].addView(rph, top(6));
        if (wall) notiBtn.setVisibility(GONE);
        deskInfo = label(11, Ui.MUTED, false);
        page[2].addView(deskInfo, top(4));

        // 사냥: 필드 보스 시간표, 사냥터 고르기, 물약·귀환 세팅
        pg = page[3];
        pg.addView(section("필드 보스 (2시간마다 정각에 15분 · 화면을 켜 두면 직접 잡아요)"), top(2));
        fbInfo = infoBox();
        fbInfo.setMinLines(2);
        pg.addView(fbInfo, top(4));
        pg.addView(section("사냥터 (위험할수록 경험치·드랍↑ · 보스는 그대로)"), top(10));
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
        pg.addView(section("물약 · 귀환 (정해 두면 방치 중에도 그대로 움직여요)"), top(10));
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
        pg.addView(section("버프 (5분 · 자동을 켜 두면 골드가 넉넉할 때 알아서 써요)"), top(10));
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
        pg.addView(section("성향 (사냥할수록 기울어요 · 이름표 빛깔이 바뀌어요)"), top(10));
        LinearLayout ral = row();
        alignInfo = infoBox();
        ral.addView(alignInfo, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 3f));
        wayBtn = button(ral, WAY, Ui.BTN);
        wayBtn.setTextSize(11);
        wayBtn.setPadding(dp(2), dp(8), dp(2), dp(8));
        pg.addView(ral, top(4));
        pg.addView(section("쓰러지면 (경험치를 조금 잃어요 · 부활 주문서가 있으면 막아 줘요)"), top(10));
        LinearLayout rrs = row();
        resInfo = label(11, Ui.INK2, false);
        resInfo.setMinLines(2);
        rrs.addView(resInfo, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 3f));
        resBtn = button(rrs, RES_BUY, Ui.BTN_GOLD);
        resBtn.setTextSize(11);
        resBtn.setPadding(dp(2), dp(7), dp(2), dp(7));
        pg.addView(rrs, top(4));

        // 유물: 환생으로 모은 영혼석으로 찾고(무작위) 키운다. 영혼석을 써도 영구 보너스(+5%씩)는 줄지 않는다
        pg = page[4];
        relicHead = section("");
        pg.addView(relicHead, top(2));
        LinearLayout rf = row();
        TextView rfl = label(11, Ui.MUTED, false);
        rfl.setText("유물·수련 칸을 누르면 설명이 나와요");
        rf.addView(rfl, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1.4f));
        relicFindBtn = button(rf, RELIC_FIND, Ui.BTN_EMBER);
        relicFindBtn.setTextSize(12);
        relicFindBtn.setPadding(dp(4), dp(6), dp(4), dp(6));
        pg.addView(rf, top(4));
        // 고른 칸의 설명과 올리기 단추
        LinearLayout pr = row();
        pr.setGravity(Gravity.CENTER_VERTICAL);
        pickInfo = infoBox();
        pr.addView(pickInfo, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 3f));
        pickBtn = button(pr, -1, Ui.BTN_GOLD);
        pickBtn.setTextSize(12);
        pickBtn.setPadding(dp(2), dp(8), dp(2), dp(8));
        holdRepeat(pickBtn, -1);
        pg.addView(pr, top(4));
        for (int r = 0; r < 4; r++) {
            LinearLayout rr4 = row();
            for (int k = 0; k < 4; k++) {
                int i = r * 4 + k;
                relicBtn[i] = button(rr4, RELIC0 + i, RELIC_COL);
                relicBtn[i].setTextSize(10);
                relicBtn[i].setPadding(dp(2), dp(5), dp(2), dp(5));
                relicBtn[i].setMinLines(2);
                final int ri = i;
                relicBtn[i].setOnClickListener(new OnClickListener() {
                    @Override public void onClick(View v) { selRelic = ri; selNode = -1; info(); }
                });
            }
            pg.addView(rr4, top(3));
        }
        // 수련: 네 갈래, 갈래마다 위에서 아래로 연다
        LinearLayout th = row();
        treeHead = section("");
        th.addView(treeHead, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 3f));
        treeResetBtn = button(th, TREE_RESET, Ui.BTN);
        treeResetBtn.setTextSize(11);
        treeResetBtn.setText("되돌리기");
        treeResetBtn.setPadding(dp(2), dp(4), dp(2), dp(4));
        pg.addView(th, top(10));
        LinearLayout bh = row();
        for (int b = 0; b < 4; b++) {
            TextView bt = label(12, Ui.INK, true);
            bt.setText(GameState.BRANCH[b]);
            bt.setGravity(Gravity.CENTER);
            bh.addView(bt, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        }
        pg.addView(bh, top(4));
        final int[] branchCol = Ui.BRANCH;
        for (int n = 0; n < 3; n++) {
            LinearLayout tr = row();
            for (int b = 0; b < 4; b++) {
                int i = b * 3 + n;
                nodeBtn[i] = button(tr, TREE0 + i, branchCol[b]);
                nodeBtn[i].setTextSize(10);
                nodeBtn[i].setPadding(dp(2), dp(5), dp(2), dp(5));
                final int ni = i;
                nodeBtn[i].setOnClickListener(new OnClickListener() {
                    @Override public void onClick(View v) { selNode = ni; selRelic = -1; info(); }
                });
            }
            pg.addView(tr, top(3));
        }

        pg = page[5];
        pg.addView(section("오늘의 의뢰 (셋 다 끝내면 영혼석 +1 · 자정에 새로 받아요)"), top(2));
        for (int i = 0; i < 3; i++) {
            quest[i] = label(12, Ui.INK, false);
            quest[i].setBackground(new Ui.Frame(Ui.CARD, Ui.PARCH_LT, dp(2)));
            quest[i].setPadding(dp(10), dp(8), dp(10), dp(8));
            pg.addView(quest[i], top(4));
        }
        achHead = section("");
        pg.addView(achHead, top(10));
        achList = label(11, Ui.INK2, false);
        achList.setLineSpacing(dp(2), 1f);
        pg.addView(achList, top(2));
        buildNet(c);
        buildMarket(c);

        // 변신·인형 수집, 혈맹원·공성전, 사냥 일지
        pg = page[LIN_TAB];
        polyHead = section("");
        pg.addView(polyHead, top(2));
        cardGrid(pg, polyBtn, POLY0, Lin.POLY_KEY);
        LinearLayout rpd = row();
        TextView pdl = label(11, Ui.MUTED, false);
        pdl.setText("칸을 누르면 변신 · 다시 누르면 풀어요");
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
        ddl.setText("하나만 꺼내 둘 수 있어요 · 어깨 위에 떠다녀요");
        rdd.addView(ddl, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1.6f));
        dollDrawBtn = button(rdd, DOLL_DRAW, Ui.BTN_SKY);
        dollDrawBtn.setTextSize(11);
        dollDrawBtn.setPadding(dp(2), dp(6), dp(2), dp(6));
        pg.addView(rdd, top(4));
        pg.addView(section("혈맹원 · 공성전 (NPC 혈맹원이 사냥을 거들고, 주 1회 성주를 함께 쳐요)"), top(10));
        clanInfo = infoBox();
        pg.addView(clanInfo, top(4));
        LinearLayout rsg = row();
        siegeInfo = infoBox();
        rsg.addView(siegeInfo, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 3f));
        siegeBtn = button(rsg, SIEGE, Ui.BTN_EMBER);
        siegeBtn.setTextSize(11);
        siegeBtn.setPadding(dp(2), dp(8), dp(2), dp(8));
        pg.addView(rsg, top(4));
        pg.addView(section("사냥 일지 (자는 동안 있었던 일도 남아요 · 💤은 방치 중)"), top(10));
        logList = label(11, Ui.INK2, false);
        logList.setBackground(new Ui.Frame(Ui.CARD, Ui.PARCH_LT, dp(2)));
        logList.setPadding(dp(10), dp(8), dp(10), dp(8));
        logList.setLineSpacing(dp(2), 1f);
        pg.addView(logList, top(4));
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
            tab[i].setVisibility(open || i == nx ? VISIBLE : GONE);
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
        if (Ui.iron != s.dark) { Ui.iron = s.dark; redraw(this); }
        title.setText("Lv." + s.level + " " + s.jobTitle() + " · " + GameState.ZONE[s.zone()] + " " + s.stage);
        gold.setText(GameState.fmt(s.gold) + " G     경험치 " + (int) (100 * s.exp / s.expNeed()) + "%");
        stats.setText("공격력 " + GameState.fmt(s.atk()) + "  ·  체력 " + GameState.fmt(s.maxHp())
                + "  ·  치명타 " + Math.round(s.critChance() * 100) + "%"
                + "  ·  공격속도 " + String.format(java.util.Locale.US, "%.2f", s.atkSpeed()) + "회/초");
        care.setText("포만감 " + Math.round(s.hunger) + "%" + (s.hungerMult() > 1 ? " (공격력 +20%)" : " (먹이면 공격력 +20%)")
                + "  ·  사기 " + Math.round(s.mood) + "%" + (s.moodMult() > 1 ? " (보상 +20%)" : " (응원하면 보상 +20%)"));
        s.checkTabs();
        tabs(s);
        String m = message != null ? message : s.need();
        if (m == null && helpTab >= 0) m = "「" + GameState.TAB[helpTab] + "」 " + GameState.TAB_HELP[helpTab];
        if (m == null) m = s.tabTip();
        msg.setText(m != null ? m : "열심히 싸우는 중이에요 ⚔️");
        feedBtn.setText("먹이기\n" + GameState.fmt(s.feedCost()) + " G");
        cheerBtn.setText("응원하기\n무료");
        for (int i = 0; i < 7; i++) {
            upBtn[i].setText(s.upMaxed(i) ? GameState.UP[i] + "\n최대" : GameState.UP[i] + " " + s.upLv(i) + "\n" + GameState.fmt(s.upCost(i)) + " G");
            upBtn[i].setAlpha(!s.upMaxed(i) && s.gold >= s.upCost(i) ? 1f : 0.45f);
        }
        buyBtn.setText("한 번에\n" + (s.buyN == 0 ? "최대" : "×" + s.buyN));
        upInfo.setText(GameState.UP[lastUp] + ": " + s.upInfo(lastUp));
        for (int i = 0; i < 3; i++) {
            enhBtn[i].setText(s.itemRarity(i) < 0 ? "강화" : (s.enhRisky(i) ? "⚠ 강화 +" : "강화 +") + (s.enh(i) + 1) + "\n" + GameState.fmt(s.enhCost(i)) + "G " + Math.round(s.enhRate(i) * 100) + "%");
            enhBtn[i].setTextColor(s.enhRisky(i) ? 0xFF8A1F10 : Ui.INK);
            enhBtn[i].setAlpha(s.itemRarity(i) >= 0 && s.gold >= s.enhCost(i) ? 1f : 0.45f);
            String desc = s.itemDesc(i);
            item[i].setText(s.itemText(i) + (desc.isEmpty() ? "" : "\n" + desc));
            int rar = s.itemRarity(i);
            item[i].setTextColor(rar < 0 ? Ui.MUTED : GameState.RARITY_COLOR[rar]);
            // 장비마다 따로 그린 아이콘이 있으면 그것을, 없으면 등급 공통 아이콘을 쓴다
            String in = s.itemArt(i);
            if (in != null && res(in) == 0) in = "i_" + "wac".charAt(i) + GameState.RARITY_ART[rar];
            if (in == null) icon[i].setImageDrawable(null); else if (!in.equals(iconName[i])) icon[i].setImageDrawable(art(in));
            iconName[i] = in;
            icon[i].setAlpha(rar < 0 ? 0f : 1f);
            frame(i, rar);
        }
        enhHead.setText("장비 · 수호 주문서 " + s.wards + "장" + (s.enhPity > 0 ? " · 다음 위험 강화 +" + 5 * s.enhPity + "%" : "")
                + " (+" + GameState.SAFE_ENH + "까지 늘 성공 · 그 위는 실패하면 +" + GameState.SAFE_ENH + "로 떨어질 수 있고 주문서가 막아 줘요 · 90분마다 1장)");
        feedBtn.setAlpha(s.gold >= s.feedCost() ? 1f : 0.45f);
        fbInfo.setText(s.fbInfo());
        int hn = s.hunt;
        for (int i = 0; i < huntBtn.length; i++) {
            boolean open = s.huntOpen(i);
            huntBtn[i].setText((i == hn ? "✓ " : "") + GameState.HUNT[i] + "\n" + (open ? GameState.HUNT_TAG[i] : "스테이지 " + GameState.HUNT_OPEN[i]));
            huntBtn[i].setAlpha(!open ? 0.35f : i == hn ? 1f : 0.7f);
        }
        huntInfo.setText(s.huntInfo(hn));
        potBuyBtn.setText("물약 10개\n" + GameState.fmt(s.potCost() * 10) + " G");
        potBuyBtn.setAlpha(s.gold >= s.potCost() ? 1f : 0.45f);
        potKeepBtn.setText("자동 구매\n" + (s.potKeep == 0 ? "끔" : s.potKeep + "개"));
        potAtBtn.setText("물약 사용\n체력 " + s.potAt + "%");
        backAtBtn.setText("귀환\n" + (s.backAt == 0 ? "끔" : "체력 " + s.backAt + "%"));
        potInfo.setText("가진 " + GameState.POT_NAME[s.potTier()] + " " + s.potions + "개 (한 번에 체력 " + Math.round(s.potHeal() * 100) + "% · 하나 " + GameState.fmt(s.potCost()) + "G)"
                + "\n마신 물약 " + s.potUsed + "개 · 귀환 " + s.recalls + "번 · 귀환은 쓰러짐으로 치지 않아요");
        refreshLin(s);
        goal.setText("다음 목표 · " + s.nextGoal());
        refreshNet(s);
        refreshMarket(s);
        fieldBtn.setText(s.field ? "전장 켬" : "전장 끔");
        fieldBtn.setAlpha(s.field ? 1f : 0.55f);
        scoutBtn.setText(IconScout.on ? "아이콘 연동 켬" : "아이콘 연동 설정");
        scoutBtn.setAlpha(IconScout.on ? 1f : 0.7f);
        phoneBtn.setText(s.phoneSky ? "폰 날씨 켬" : "폰 날씨 끔");
        phoneBtn.setAlpha(s.phoneSky ? 1f : 0.55f);
        boolean na = NotiScout.available(getContext());
        notiBtn.setText(!na ? "알림 상자\n연동판 전용" : !NotiScout.on ? "알림 상자 설정" : s.notiOn ? "알림 상자 켬" : "알림 상자 끔");
        notiBtn.setAlpha(na && NotiScout.on && s.notiOn ? 1f : 0.55f);
        GameState.Dun top = s.topDun();
        int sky = s.sky();
        boolean wallBuild = WarriorWall.available(getContext());
        deskInfo.setText((wallBuild ? "배경화면판: 몬스터는 보랏빛 균열에서 나와요. 빈 곳을 톡 치면 베기!"
                : "영토 " + s.territory() + "곳 (방치 수익 +" + Math.round((s.terrMult() - 1) * 100) + "%) · 아이콘 던전 " + s.dungeonCount() + "곳")
                + (top != null && !wallBuild ? "\n가장 큰 던전: " + GameState.THEME_DUN[top.theme] + " Lv." + GameState.dunLv(top) : "")
                + (s.phoneSky ? "\n지금 날씨: " + (s.resting() ? "모닥불 휴식 (충전 중)" : sky == GameState.SKY_NIGHT ? (s.lowBattery() ? "밤 (배터리 " + s.battery + "%)" : "밤") : sky == GameState.SKY_DUSK ? "저녁" : sky == GameState.SKY_DAWN ? "새벽" : "낮") : "")
                + (IconScout.available(getContext()) || WarriorWall.available(getContext()) ? "" : "\n기본판은 아이콘 자리를 어림해 던전을 만들어요. 연동판은 앱 종류별 던전과 앱 연 횟수로 던전이 자라요"));
        pixBtn.setText(s.pixel ? "도트 켬" : "도트 끔");
        pixBtn.setAlpha(s.pixel ? 1f : 0.55f);
        evtBtn.setText(s.eventsOn ? "이벤트 켬" : "이벤트 끔");
        evtBtn.setAlpha(s.eventsOn ? 1f : 0.55f);
        soundBtn.setText(s.sound ? "효과음 켬" : "효과음 끔");
        soundBtn.setAlpha(s.sound ? 1f : 0.55f);
        hapticBtn.setText(s.haptic ? "진동 켬" : "진동 끔");
        hapticBtn.setAlpha(s.haptic ? 1f : 0.55f);
        for (int i = 0; i < 3; i++) {
            quest[i].setText(s.questText(i));
            quest[i].setAlpha(s.questDone(i) ? 0.5f : 1f);
        }
        achHead.setText("업적 " + s.achDone() + "/" + s.achTotal() + " · 도감 " + s.seenCount() + "/" + Goals.DEX_KEY.length + " (도감은 앱을 열면 볼 수 있어요)");
        StringBuilder ab = new StringBuilder();
        for (int i = 0; i < Goals.ACH_GOAL.length; i++) {
            String a = s.achNext(i);
            if (a != null) ab.append(ab.length() > 0 ? "\n" : "").append("· ").append(a);
        }
        achList.setText(ab.length() > 0 ? ab : "모든 업적을 달성했어요!");
        roamBtn.setText(s.roam ? "돌아다니기 켬" : "돌아다니기 끔");
        roamBtn.setAlpha(s.roam ? 1f : 0.55f);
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
        jobInfo.setText(!s.canJob() ? "레벨 " + GameState.JOB_LV + "이 되면 네 가지 길 중 하나를 고를 수 있어요.\n레벨 40·70·100에 한 단계씩 승급해요."
                : s.job < 0 ? "직업을 골라 보세요. 레벨 40·70·100에 한 단계씩 승급하며 모습과 능력이 바뀌어요."
                : s.jobTitle() + ": " + s.jobDesc(s.job) + "\n전용 기술 · " + s.jobSkillDesc(s.job));
        StringBuilder ad = new StringBuilder();
        for (int i = 0; i < 3; i++) {
            int lv = s.allyLv(i);
            allyBtn[i].setText(lv == 0 ? (s.allyOpen(i) ? GameState.ALLY[i] + " 영입\n" + GameState.fmt(s.allyHire(i)) + " G" : GameState.ALLY[i] + "\n" + s.allyNeed(i)) : GameState.ALLY[i] + " Lv." + lv + "\n" + GameState.fmt(s.allyCost(i)) + " G");
            allyBtn[i].setAlpha(lv > 0 ? (s.gold >= s.allyCost(i) ? 1f : 0.45f) : s.allyOpen(i) && s.gold >= s.allyHire(i) ? 1f : 0.45f);
            ad.append(i > 0 ? "\n" : "").append(GameState.ALLY[i]).append(": ").append(s.allyDesc(i));
        }
        allyInfo.setText(ad);
        int gain = s.rebirthGain();
        rebirthInfo.setText((gain > 0 ? s.rebirthPreview() + "\n" : "") + "모은 영혼석 " + s.soulsTotal + "개 (능력치·골드 +" + Math.round(s.soulsTotal * GameState.SOUL_PCT * 100) + "%) · 남은 " + s.souls + "개는 유물에\n동료 펫 " + s.pets() + "/" + GameState.PET.length
                + (s.pets() > 0 ? " · " + GameState.PET[s.pets() - 1] + " " + s.petStage() + "단계" : "")
                + (s.petStage() < 3 ? "\n영혼석 " + (s.petStage() == 1 ? 20 : 60) + "개에 펫이 자라요" : ""));
        rebirthBtn.setText(gain > 0 ? "환생하기\n영혼석 +" + gain : "환생\n스테이지 " + GameState.REBIRTH_STAGE + "부터");
        rebirthBtn.setAlpha(gain > 0 ? 1f : 0.45f);
        // 유물
        int found = s.relicsFound();
        relicHead.setText("유물 " + found + "/" + GameState.RELIC.length + " · 영혼석 " + s.souls + "개");
        relicFindBtn.setText(found >= GameState.RELIC.length ? "모두 찾음" : "유물 찾기\n영혼석 " + s.relicFindCost());
        relicFindBtn.setAlpha(found < GameState.RELIC.length && s.souls >= s.relicFindCost() ? 1f : 0.45f);
        for (int i = 0; i < relicBtn.length; i++) {
            int lv = s.relic(i);
            if (relicIcon[i] != lv > 0) {   // 찾은 유물만 그림을 보여 준다
                relicIcon[i] = lv > 0;
                if (lv > 0) iconTop(relicBtn[i], "r_" + i, 28); else relicBtn[i].setCompoundDrawables(null, null, null, null);
            }
            if (lv == 0) { relicBtn[i].setText("?\n아직 못 찾음"); relicBtn[i].setAlpha(0.35f); continue; }
            relicBtn[i].setText(GameState.RELIC[i] + "\nLv." + lv + (s.relicMaxed(i) ? " (끝)" : "  ◆" + s.relicUpCost(i)));
            relicBtn[i].setAlpha(!s.relicMaxed(i) && s.souls >= s.relicUpCost(i) ? 1f : 0.7f);
        }
        // 수련
        treeHead.setText("수련 포인트 " + s.treeLeft() + "/" + s.treePoints() + " (최고 스테이지 15마다 · 환생마다 1점)");
        for (int i = 0; i < nodeBtn.length; i++) {
            nodeBtn[i].setText(GameState.NODE[i] + "\n" + s.node(i) + "/" + GameState.NODE_MAX);
            nodeBtn[i].setAlpha(!s.nodeOpen(i) ? 0.3f : s.node(i) >= GameState.NODE_MAX ? 0.75f : s.treeLeft() > 0 ? 1f : 0.6f);
        }
        info();
    }

    /** 고른 기술·유물·수련 칸의 설명을 채운다. 고른 칸은 테두리로 표시한다. */
    private void info() {
        GameState s = last;
        if (s == null) return;
        skillInfo.setText(selSkill < 0 ? "기술 그림을 누르면 무슨 기술인지 나와요" : s.skillInfo(selSkill));
        for (int i = 0; i < skill.length; i++) {
            Ui.Frame f = (Ui.Frame) skill[i].getBackground();
            if (f.sel != (i == selSkill)) { f.sel = i == selSkill; skill[i].invalidate(); }
        }
        mark(relicBtn, selRelic);
        mark(nodeBtn, selNode);
        if (selRelic >= 0) {
            pickInfo.setText(s.relicInfo(selRelic));
            int want = s.relic(selRelic) > 0 ? selRelic : -1;
            if (pickIcon != want) {
                pickIcon = want;
                Drawable dr = want >= 0 ? art("r_" + want) : null;
                if (dr != null) dr.setBounds(0, 0, dp(40), dp(40));
                pickInfo.setCompoundDrawables(dr, null, null, null);
                pickInfo.setCompoundDrawablePadding(dp(8));
            }
            boolean can = s.relic(selRelic) > 0 && !s.relicMaxed(selRelic);
            pickBtn.setVisibility(can ? VISIBLE : INVISIBLE);
            pickBtn.setText("올리기\n◆" + s.relicUpCost(selRelic));
            pickBtn.setAlpha(s.souls >= s.relicUpCost(selRelic) ? 1f : 0.45f);
        } else if (selNode >= 0) {
            if (pickIcon != -1) { pickIcon = -1; pickInfo.setCompoundDrawables(null, null, null, null); }
            pickInfo.setText(s.nodeInfo(selNode));
            boolean can = s.nodeOpen(selNode) && s.node(selNode) < GameState.NODE_MAX;
            pickBtn.setVisibility(can ? VISIBLE : INVISIBLE);
            pickBtn.setText("찍기\n1점");
            pickBtn.setAlpha(s.treeLeft() > 0 ? 1f : 0.45f);
        } else {
            if (pickIcon != -1) { pickIcon = -1; pickInfo.setCompoundDrawables(null, null, null, null); }
            pickInfo.setText("유물이나 수련 칸을 누르면 하는 일, 지금 효과, 다음 단계, 비용이 여기 나와요. 올리기는 옆 단추로 해요.");
            pickBtn.setVisibility(INVISIBLE);
        }
    }

    /** 고른 칸은 금테로 두른다 */
    private void mark(TextView[] bs, int sel) {
        for (int i = 0; i < bs.length; i++) {
            Ui.Frame f = (Ui.Frame) bs[i].getBackground();
            if (f.sel != (i == sel)) { f.sel = i == sel; bs[i].invalidate(); }
        }
    }

    /** 렌더 확인용: 설명 창에 띄울 칸을 고른다 */
    void pick(int skillI, int relicI, int nodeI) { selSkill = skillI; selRelic = relicI; selNode = nodeI; info(); }

    private void refreshLin(GameState s) {
        hasteBtn.setText("가속 물약\n" + GameState.fmt(s.hasteCost()) + " G");
        hasteBtn.setAlpha(s.gold >= s.hasteCost() ? 1f : 0.45f);
        braveBtn.setText("용기의 주문\n" + GameState.fmt(s.braveCost()) + " G");
        braveBtn.setAlpha(s.gold >= s.braveCost() ? 1f : 0.45f);
        autoHasteBtn.setText("자동 가속\n" + (s.autoHaste ? "켬" : "끔"));
        autoHasteBtn.setAlpha(s.autoHaste ? 1f : 0.6f);
        autoBraveBtn.setText("자동 용기\n" + (s.autoBrave ? "켬" : "끔"));
        autoBraveBtn.setAlpha(s.autoBrave ? 1f : 0.6f);
        buffInfo.setText(s.buffInfo());
        scrollBtn.setText("주문서: " + GameState.SCROLL[s.scrollMode] + "\n축복 " + s.blessScrolls + " · 저주 " + s.curseScrolls + "장");
        hardBtn.setText(s.hardEnh ? "하드코어 강화 켬\n실패하면 증발 · 확률 +10%" : "하드코어 강화 끔\n켜면 증발 위험 · 확률 +10%");
        hardBtn.setAlpha(s.hardEnh ? 1f : 0.6f);
        darkBtn.setText(s.dark ? "중세 색감 켬" : "중세 색감 끔");
        darkBtn.setAlpha(s.dark ? 1f : 0.6f);
        chatBtn.setText(s.chatOn ? "채팅창 켬" : "채팅창 끔");
        chatBtn.setAlpha(s.chatOn ? 1f : 0.6f);
        for (int i = 0; i < 3; i++) {
            boolean ok = s.itemRarity(i) >= GameState.RARE;
            insBtn[i].setText(GameState.SLOT[i] + " 각인\n" + (ok ? GameState.fmt(s.insCost(i)) + " G" : "희귀부터"));
            insBtn[i].setAlpha(ok && s.gold >= s.insCost(i) ? 1f : 0.45f);
        }
        setInfo.setText(s.setInfo());
        alignInfo.setText(s.alignInfo());
        alignInfo.setTextColor(s.align >= Lin.ALIGN_TAG ? 0xFF1F5FA8 : s.align <= -Lin.ALIGN_TAG ? 0xFF9A2418 : Ui.INK);
        wayBtn.setText(s.chaoticWay ? "라우풀의\n길로" : "카오틱의\n길로");
        resInfo.setText("부활 주문서 " + s.resScrolls + "/" + GameState.RES_MAX + "장 · 쓰러짐 " + s.deaths + "번 · 주문서로 막음 " + s.resUsed + "번"
                + "\n지역 보스·필드 보스·공성전에서 얻어요. 필드 보스·공성전·질주 중엔 잃는 게 없어요");
        resBtn.setText("주문서 1장\n" + GameState.fmt(s.resCost()) + " G");
        resBtn.setAlpha(s.gold >= s.resCost() && s.resScrolls < GameState.RES_MAX ? 1f : 0.45f);
        int pn = s.polyOwned(), dn = s.dollOwned();
        polyHead.setText("변신 카드 " + pn + "/" + Lin.POLY.length + " (모은 종류마다 공격 +1% · 같은 카드가 겹치면 단계 ↑ · 지금 " + (s.polyKey() != null ? Lin.POLY[s.poly] : "변신 안 함") + ")");
        dollHead.setText("인형 " + dn + "/" + Lin.DOLL.length + " (모은 종류마다 체력 +1% · 지금 " + (s.dollKey() != null ? Lin.DOLL[s.doll] : "없음") + ")");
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
        polyDrawBtn.setText("변신 카드 뽑기\n" + GameState.fmt(s.polyCost()) + " G");
        polyDrawBtn.setAlpha(s.gold >= s.polyCost() ? 1f : 0.45f);
        dollDrawBtn.setText("인형 뽑기\n" + GameState.fmt(s.dollCost()) + " G");
        dollDrawBtn.setAlpha(s.gold >= s.dollCost() ? 1f : 0.45f);
        clanInfo.setText(s.clanInfo());
        siegeInfo.setText(s.siegeInfo());
        siegeBtn.setText(s.siegeMon != null ? "공성 중!" : s.siegeOpen() ? "공성전\n도전" : "이번 주\n함락");
        siegeBtn.setAlpha(s.siegeOpen() && s.siegeMon == null ? 1f : 0.45f);
        java.util.List<String> lg = s.logRecent(14);
        logList.setText(lg.isEmpty() ? "아직 기록이 없어요. 희귀 득템·강화·보스·자는 동안 있었던 일이 여기 쌓여요" : android.text.TextUtils.join("\n", lg));
    }

    /** 지금 고른 칸을 올리는 동작 번호 (없으면 -1) */
    private int pickAct() {
        return selRelic >= 0 ? RELIC0 + selRelic : selNode >= 0 ? TREE0 + selNode : -1;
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
                final int id = id0 >= 0 ? id0 : pickAct();
                if (a == MotionEvent.ACTION_DOWN && id < 0) return true;
                if (a == MotionEvent.ACTION_DOWN) {
                    stopHold();
                    for (int k = 0; k < UP_ID.length; k++) if (UP_ID[k] == id) lastUp = k;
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
        if (Online.listener == netListener) Online.listener = null;
        super.onDetachedFromWindow();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        Online.listener = netListener;
    }

    // ---------- 랭킹·혈맹 (함께하기) ----------

    private final TextView[] netBoardBtn = new TextView[3];
    private TextView netHead, netNickBtn, netList, netSiege, netMembers, netNote, netA, netB, netC;
    private ImageView netBoss;
    private String netBossKey;
    private long leaveArm;
    private final Runnable netListener = new Runnable() {
        @Override public void run() { if (last != null) refresh(last, null); }
    };

    private void buildNet(Context c) {
        LinearLayout pg = page[NET_TAB];
        netHead = section("");
        pg.addView(netHead, top(2));
        LinearLayout rb = row();
        for (int i = 0; i < 3; i++) {
            netBoardBtn[i] = button(rb, NET_B0 + i, Ui.BTN_SKY);
            netBoardBtn[i].setTextSize(11);
            netBoardBtn[i].setPadding(dp(2), dp(8), dp(2), dp(8));
        }
        netNickBtn = button(rb, NET_NICK, Ui.BTN_GOLD);
        netNickBtn.setTextSize(11);
        netNickBtn.setPadding(dp(2), dp(4), dp(2), dp(4));
        pg.addView(rb, top(4));
        netList = infoBox();
        netList.setMinLines(6);
        pg.addView(netList, top(4));
        pg.addView(section("혈맹 · 주간 공성 (잡은 몬스터 수가 곧 피해 · 방치 포함 · 월요일 0시에 새 보스)"), top(10));
        LinearLayout sr = row();
        netBoss = new ImageView(c);
        netBoss.setScaleType(ImageView.ScaleType.FIT_CENTER);
        netBoss.setBackground(new Ui.Frame(Ui.SLOT, SLOT_COL, dp(2)));
        netBoss.setPadding(dp(6), dp(6), dp(6), dp(6));
        sr.addView(netBoss, new LayoutParams(dp(72), dp(72)));
        netSiege = infoBox();
        netSiege.setMinLines(4);
        LayoutParams sl = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1);
        sl.leftMargin = dp(6);
        sr.addView(netSiege, sl);
        pg.addView(sr, top(4));
        LinearLayout rc = row();
        netA = button(rc, NET_A, Ui.BTN_GOLD);
        netB = button(rc, NET_B, Ui.BTN_MOSS);
        netC = button(rc, NET_C, Ui.BTN);
        for (TextView b : new TextView[]{netA, netB, netC}) { b.setTextSize(12); b.setPadding(dp(2), dp(8), dp(2), dp(8)); }
        pg.addView(rc, top(4));
        netMembers = label(11, Ui.INK2, false);
        netMembers.setLineSpacing(dp(1), 1f);
        pg.addView(netMembers, top(6));
        netNote = label(11, 0xFF8A3F10, true);
        pg.addView(netNote, top(4));
    }

    private void refreshNet(GameState s) {
        long now = GameState.wallNow();
        String m = Net.tally(s, now);
        if (m != null) Online.note = m;
        boolean on = Online.configured();
        netHead.setText("랭킹 (" + (on ? "서버 연결 · 30분마다 내 기록을 올려요" : "연습 모드 · 서버를 붙이기 전엔 그림자 전사 24명과 겨뤄요") + ")");
        for (int i = 0; i < 3; i++) {
            netBoardBtn[i].setText((i == Online.boardN ? "✓ " : "") + Net.BOARD[i]);
            netBoardBtn[i].setAlpha(i == Online.boardN ? 1f : 0.65f);
        }
        netNickBtn.setText("내 이름\n" + (s.nick.isEmpty() ? "정하기" : s.nick));
        netList.setText(Online.board == null ? (Online.busy ? "불러오는 중…" : "탭을 열면 랭킹을 불러와요") : Net.boardText(Online.board));
        boolean in = !s.clan.isEmpty();
        Net.Clan cl = in ? Online.clan : null;
        if (cl != null && !cl.code.equals(s.clan)) cl = null;
        String key = Net.bossKey(Net.weekId(now));
        if (!key.equals(netBossKey)) {
            netBossKey = key;
            Drawable dr = art("m_" + key);
            netBoss.setImageDrawable(dr);
        }
        netSiege.setText(in && cl == null ? "혈맹 「" + s.clanName + "」 공성 현황을 불러오는 중…" : Net.siegeText(s, cl, now));
        netBoss.setAlpha(cl == null ? 0.6f : 1f - 0.5f * (float) cl.pct());
        if (!in) {
            netA.setText("혈맹 세우기");
            netB.setText("코드로 가입");
            netC.setVisibility(INVISIBLE);
            netA.setAlpha(1f);
        } else {
            boolean can = s.netPts > 0 && Net.tiers(s.netPct) > s.netTier;
            netA.setText("공성 보상\n받기");
            netA.setAlpha(can ? 1f : 0.45f);
            netB.setText("새로고침");
            netC.setVisibility(VISIBLE);
            netC.setText(System.currentTimeMillis() - leaveArm < 4000 ? "정말\n나가기" : "혈맹\n나가기");
        }
        netMembers.setText(in ? Net.membersText(cl) : "혈맹: 친구와 맺고(최대 " + Net.MAX_MEMBERS + "명) 이번 주 공성 보스를 함께 깎아요. 체력 25·50·75·100%마다 골드·수호 주문서·장비 보상");
        netNote.setText(Online.busy ? "서버와 주고받는 중…" : Online.note == null ? "" : Online.note);
    }

    private void net(int id) {
        Context c = getContext();
        GameState s = last;
        if (s == null) return;
        if (id >= NET_B0 && id < NET_B0 + 3) Online.showBoard(c, id - NET_B0);
        else if (id == NET_NICK) ask(TextAsk.NICK);
        else if (id == NET_A) {
            if (s.clan.isEmpty()) ask(TextAsk.CREATE);
            else { Online.note = Net.claim(s); Game.save(c); }
        } else if (id == NET_B) {
            if (s.clan.isEmpty()) ask(TextAsk.JOIN);
            else Online.sync(c, true);
        } else if (id == NET_C) {
            if (System.currentTimeMillis() - leaveArm < 4000) { leaveArm = 0; Online.leave(c); }
            else { leaveArm = System.currentTimeMillis(); Online.note = "한 번 더 누르면 혈맹에서 나가요 (이번 주 내 피해는 혈맹에서 빠져요)"; }
        }
        refresh(s, null);
    }

    /** 글자 입력 창을 띄운다. 떠 있는 창 메뉴라면 키보드를 가리지 않게 먼저 닫는다 */
    private void ask(int kind) {
        Context c = getContext();
        if (!(c instanceof android.app.Activity)) host.close();
        TextAsk.open(c, kind);
    }

    // ---------- 거래소·수익 장부 ----------

    private final TextView[] mkShop = new TextView[Trade.SHOP_N], mkBag = new TextView[Trade.BAG_MAX], mkMine = new TextView[Trade.LIST_MAX];
    private TextView mkIdx, mkRollBtn, mkBagHead, mkSelInfo, mkEnhBtn, mkAskBtn, mkSellBtn, mkNpcBtn, mkMineHead, mkWorth, mkLedger;
    private PriceChart mkChart;
    private LinearLayout mkSelRow;

    /** 최근 48시간 등급별 시세 꺾은선 (희귀·영웅·전설) */
    static final class PriceChart extends View {
        static final int[] RARS = {GameState.RARE, GameState.EPIC, GameState.LEGEND};
        static final int HOURS = 48;
        long now;
        private final android.graphics.Paint pt = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Path path = new android.graphics.Path();

        PriceChart(Context c) { super(c); }

        @Override protected void onDraw(android.graphics.Canvas cv) {
            float w = getWidth(), h = getHeight(), dd = getResources().getDisplayMetrics().density;
            float padL = 6 * dd, padR = 6 * dd, padT = 8 * dd, padB = 14 * dd;
            pt.setStyle(android.graphics.Paint.Style.FILL);
            pt.setColor(0xFF2A2018);
            cv.drawRect(0, 0, w, h, pt);
            float lo = 0.55f, hi = 1.8f;
            float[][] v = new float[RARS.length][];
            for (int i = 0; i < RARS.length; i++) v[i] = Trade.history(RARS[i], now, HOURS);
            // 1.0(평소) 기준선과 하루 경계
            pt.setStrokeWidth(dd);
            pt.setColor(0x55FFE6B0);
            float y1 = padT + (h - padT - padB) * (float) (1 - (Math.log(1) - Math.log(lo)) / (Math.log(hi) - Math.log(lo)));
            cv.drawLine(padL, y1, w - padR, y1, pt);
            pt.setColor(0x33FFE6B0);
            float xm = padL + (w - padL - padR) * 0.5f;
            cv.drawLine(xm, padT, xm, h - padB, pt);
            pt.setTextSize(9 * dd);
            pt.setColor(0xAAEAD7AE);
            cv.drawText("이틀 전", padL, h - 3 * dd, pt);
            cv.drawText("어제 이맘때", xm - 22 * dd, h - 3 * dd, pt);
            cv.drawText("지금", w - padR - 20 * dd, h - 3 * dd, pt);
            pt.setStyle(android.graphics.Paint.Style.STROKE);
            pt.setStrokeWidth(2 * dd);
            pt.setStrokeJoin(android.graphics.Paint.Join.ROUND);
            for (int i = 0; i < RARS.length; i++) {
                path.reset();
                for (int k = 0; k <= HOURS; k++) {
                    float x = padL + (w - padL - padR) * k / HOURS;
                    double lv = Math.max(lo, Math.min(hi, v[i][k]));
                    float y = padT + (h - padT - padB) * (float) (1 - (Math.log(lv) - Math.log(lo)) / (Math.log(hi) - Math.log(lo)));
                    if (k == 0) path.moveTo(x, y); else path.lineTo(x, y);
                }
                pt.setColor(GameState.RARITY_COLOR[RARS[i]]);
                cv.drawPath(path, pt);
            }
            pt.setStyle(android.graphics.Paint.Style.FILL);
        }
    }

    private void buildMarket(Context c) {
        LinearLayout pg = page[MK_TAB];
        pg.addView(section("시세 (연습 모드 · 가상 모험가와 게임 골드로만 사고팔아요)"), top(2));
        mkChart = new PriceChart(c);
        mkChart.setBackground(new Ui.Frame(Ui.SLOT, SLOT_COL, dp(2)));
        mkChart.setPadding(dp(4), dp(4), dp(4), dp(4));
        pg.addView(mkChart, new LayoutParams(LayoutParams.MATCH_PARENT, dp(96)));
        mkIdx = infoBox();
        pg.addView(mkIdx, top(4));

        pg.addView(section("매물 (15분마다 바뀌어요 · 두 번 누르면 사요)"), top(10));
        for (int i = 0; i < Trade.SHOP_N; i++) {
            LinearLayout r = row();
            mkShop[i] = button(r, MK_BUY0 + i, Ui.BTN);
            mkShop[i].setTextSize(11);
            mkShop[i].setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
            mkShop[i].setPadding(dp(10), dp(6), dp(8), dp(6));
            pg.addView(r, top(3));
        }
        LinearLayout rr = row();
        TextView rl = label(11, Ui.MUTED, false);
        rl.setText("급처 매물을 잡아 강화해서 되팔면 남아요");
        rr.addView(rl, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1.6f));
        mkRollBtn = button(rr, MK_ROLL, Ui.BTN_SKY);
        mkRollBtn.setTextSize(11);
        mkRollBtn.setPadding(dp(2), dp(6), dp(2), dp(6));
        pg.addView(rr, top(4));

        mkBagHead = section("");
        pg.addView(mkBagHead, top(10));
        for (int r0 = 0; r0 < Trade.BAG_MAX; r0 += 4) {
            LinearLayout r = row();
            for (int i = r0; i < r0 + 4; i++) {
                mkBag[i] = button(r, MK_BAG0 + i, Ui.BTN_STEEL);
                mkBag[i].setTextSize(10);
                mkBag[i].setPadding(dp(2), dp(5), dp(2), dp(5));
                mkBag[i].setMinLines(2);
            }
            pg.addView(r, top(3));
        }
        mkSelInfo = infoBox();
        pg.addView(mkSelInfo, top(4));
        mkSelRow = row();
        mkEnhBtn = button(mkSelRow, MK_ENH, Ui.BTN_EMBER);
        mkAskBtn = button(mkSelRow, MK_ASK, Ui.BTN);
        mkSellBtn = button(mkSelRow, MK_SELL, Ui.BTN_GOLD);
        mkNpcBtn = button(mkSelRow, MK_NPC, Ui.BTN_MOSS);
        for (TextView b : new TextView[]{mkEnhBtn, mkAskBtn, mkSellBtn, mkNpcBtn}) { b.setTextSize(11); b.setPadding(dp(2), dp(6), dp(2), dp(6)); }
        pg.addView(mkSelRow, top(4));

        mkMineHead = section("");
        pg.addView(mkMineHead, top(10));
        for (int i = 0; i < Trade.LIST_MAX; i++) {
            LinearLayout r = row();
            mkMine[i] = button(r, MK_LIST0 + i, Ui.BTN_GOLD);
            mkMine[i].setTextSize(11);
            mkMine[i].setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
            mkMine[i].setPadding(dp(10), dp(6), dp(8), dp(6));
            pg.addView(r, top(3));
        }

        pg.addView(section("수익 장부 (사냥·방치·판매로 번 골드가 날마다 적혀요)"), top(10));
        mkWorth = label(13, Ui.INK, true);
        mkWorth.setBackground(new Ui.Frame(Ui.RIBBON, 0xFFF6DC93, dp(2)));
        mkWorth.setPadding(dp(14), dp(7), dp(14), dp(7));
        pg.addView(mkWorth, top(4));
        mkLedger = label(11, Ui.INK2, false);
        mkLedger.setBackground(new Ui.Frame(Ui.CARD, Ui.PARCH_LT, dp(2)));
        mkLedger.setPadding(dp(10), dp(8), dp(10), dp(8));
        mkLedger.setLineSpacing(dp(2), 1f);
        pg.addView(mkLedger, top(4));
    }

    private static String chg(double r) {
        long p = Math.round(r * 100);
        return p > 0 ? "▲" + p + "%" : p < 0 ? "▼" + (-p) + "%" : "−0%";
    }

    private void refreshMarket(GameState s) {
        if (curTab != MK_TAB) return;   // 무거운 계산은 거래소 탭을 볼 때만
        long now = GameState.wallNow();
        mkChart.now = now;
        mkChart.invalidate();
        StringBuilder ix = new StringBuilder();
        for (int r : PriceChart.RARS) {
            if (ix.length() > 0) ix.append("   ");
            ix.append(GameState.RARITY[r]).append(" ×").append(String.format(java.util.Locale.US, "%.2f", Trade.index(r, now))).append(" ").append(chg(Trade.change(r, now)));
        }
        mkIdx.setText(ix + "  (하루 전 대비)\n" + Trade.news(now));

        java.util.List<Trade.Listing> sh = Trade.market.shop(s, now);
        for (int i = 0; i < Trade.SHOP_N; i++) {
            TextView b = mkShop[i];
            if (i >= sh.size()) { b.setText("— 팔렸어요 —"); b.setTextColor(Ui.MUTED); b.setAlpha(0.5f); continue; }
            Trade.Listing l = sh.get(i);
            double f = Trade.fair(l.it, now), r = l.price / f - 1;
            String ins = l.it.insText();
            String tag = r <= -0.2 ? "  🔥급처!" : r >= 0.2 ? "  바가지" : "";
            b.setText("[" + GameState.RARITY[l.it.rar] + "] " + l.it.title() + (ins != null ? " · " + ins : "")
                    + "\n" + GameState.fmt(l.price) + " G  " + GameState.pct(r) + tag + "  · " + l.who
                    + (s.mkArm == l.id ? "  ← 한 번 더!" : ""));
            b.setTextColor(Ui.mix(Ui.INK, GameState.RARITY_COLOR[l.it.rar], 0.45f));
            b.setAlpha(s.gold >= l.price ? 1f : 0.5f);
        }
        mkRollBtn.setText("상인 다시 부르기\n" + GameState.fmt(s.mkRollCost()) + " G");
        mkRollBtn.setAlpha(s.gold >= s.mkRollCost() ? 1f : 0.45f);

        java.util.List<Trade.Item> bag = s.bagItems();
        if (s.mkSel >= bag.size()) s.mkSel = -1;
        mkBagHead.setText("가방 " + bag.size() + "/" + Trade.BAG_MAX + " (안 입는 희귀 이상 장비가 모여요 · 눌러서 골라요)");
        String[] sl = {"무기", "방어구", "장신구"};
        for (int i = 0; i < Trade.BAG_MAX; i++) {
            TextView b = mkBag[i];
            if (i >= bag.size()) { b.setText("빈 칸"); b.setTextColor(Ui.MUTED); b.setAlpha(0.4f); continue; }
            Trade.Item it = bag.get(i);
            b.setText((i == s.mkSel ? "✓ " : "") + (it.enh > 0 ? "+" + it.enh + " " : "") + GameState.RARITY[it.rar] + "\n" + sl[it.slot] + " " + GameState.fmt(Trade.fair(it, now)));
            b.setTextColor(Ui.mix(Ui.INK, GameState.RARITY_COLOR[it.rar], 0.5f));
            b.setAlpha(i == s.mkSel ? 1f : 0.8f);
        }
        Trade.Item sel = s.mkSel >= 0 ? bag.get(s.mkSel) : null;
        if (sel == null) {
            mkSelInfo.setText(bag.isEmpty() ? "희귀 이상 장비를 주웠는데 지금 것보다 못하면 여기로 와요. 매물을 사도 여기에 들어와요"
                    : "가방에서 하나 고르면 강화하거나 팔 수 있어요");
            mkSelRow.setVisibility(GONE);
        } else {
            String ins = sel.insText();
            mkSelInfo.setText(GameState.RARITY[sel.rar] + " 「" + sel.title() + "」 Lv." + sel.lv + (ins != null ? " · " + ins : "")
                    + "\n시세 " + GameState.fmt(Trade.fair(sel, now)) + " G · 상인에게 바로 " + GameState.fmt(Trade.npcPrice(sel, now)) + " G"
                    + " · 강화하면 " + GameState.fmt(Trade.fair(new Trade.Item(sel.slot, sel.rar, sel.lv, sel.enh + 1, sel.ins), now)) + " G");
            mkSelRow.setVisibility(VISIBLE);
            double ec = GameState.mkEnhCost(sel);
            mkEnhBtn.setText(sel.enh >= 15 ? "강화\n최대" : (sel.enh >= GameState.SAFE_ENH ? "⚠ " : "") + "강화 +" + (sel.enh + 1) + "\n" + GameState.fmt(ec) + " G " + Math.round(GameState.mkEnhRate(sel) * 100) + "%");
            mkEnhBtn.setAlpha(s.gold >= ec && sel.enh < 15 ? 1f : 0.45f);
            mkAskBtn.setText("올릴 값\n" + Trade.ASK_NAME[s.mkAsk]);
            boolean full = s.myListings().size() >= Trade.LIST_MAX;
            mkSellBtn.setText("거래소에\n" + GameState.fmt(Math.ceil(Trade.fair(sel, now) * Trade.ASK[s.mkAsk])) + " G");
            mkSellBtn.setAlpha(full ? 0.45f : 1f);
            mkNpcBtn.setText("상인에게\n" + GameState.fmt(Trade.npcPrice(sel, now)) + " G");
        }

        java.util.List<Trade.Listing> mine = s.myListings();
        mkMineHead.setText("내 판매 목록 " + mine.size() + "/" + Trade.LIST_MAX + " (가상 모험가가 사 가요 · 누르면 내려요 · 수수료 " + Math.round(Trade.FEE * 100) + "%)");
        for (int i = 0; i < Trade.LIST_MAX; i++) {
            TextView b = mkMine[i];
            b.setVisibility(i < Math.max(1, mine.size()) ? VISIBLE : GONE);
            if (i >= mine.size()) { b.setText("올린 물건이 없어요. 가방에서 골라 거래소에 올려 보세요"); b.setTextColor(Ui.MUTED); b.setAlpha(0.6f); continue; }
            Trade.Listing l = mine.get(i);
            double r = l.price / Trade.fair(l.it, now) - 1;
            b.setText("[" + GameState.RARITY[l.it.rar] + "] " + l.it.title() + "\n" + GameState.fmt(l.price) + " G  (지금 " + GameState.pct(r) + ")  · 살 사람 찾는 중…");
            b.setTextColor(Ui.mix(Ui.INK, GameState.RARITY_COLOR[l.it.rar], 0.45f));
            b.setAlpha(1f);
        }
        mkWorth.setText(s.worthText());
        mkLedger.setText(s.ledgerText(7));
    }

    // ---------- 뷰 만들기 ----------

    private int res(String name) {
        return getResources().getIdentifier(name, "drawable", getContext().getPackageName());
    }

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

    /** 그림 아이콘. 도트 판(px_)이 있으면 함께 들고 있다가, 그릴 때 지금 모드에 맞는 쪽을 그린다. */
    private Drawable art(String name) {
        int id = res(name);
        if (id == 0) return null;
        return new Art(getResources().getDrawable(id, null), res("px_" + name));
    }

    private final class Art extends Drawable {
        private final Drawable soft;
        private android.graphics.drawable.BitmapDrawable px;
        private final int pxId;

        Art(Drawable soft, int pxId) { this.soft = soft; this.pxId = pxId; }

        @Override public void draw(android.graphics.Canvas c) {
            Drawable dr = soft;
            if (pixel && pxId != 0) {
                if (px == null) {
                    px = new android.graphics.drawable.BitmapDrawable(getResources(), android.graphics.BitmapFactory.decodeResource(getResources(), pxId));
                    px.setFilterBitmap(false);   // 확대해도 칸이 번지지 않게
                    px.setAntiAlias(false);
                }
                dr = px;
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
            ((TextView) v).setTypeface(pixel ? Game.pixelFont(getContext(), bold) : bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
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
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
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
        t.setTypeface(Typeface.DEFAULT_BOLD);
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
            @Override public void onClick(View v) { if (id >= NET_B0 && id <= NET_C) net(id); else host.act(id); }
        });
        LayoutParams lp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1);
        lp.leftMargin = lp.rightMargin = dp(3);
        parent.addView(b, lp);
        return b;
    }
}
