package com.jh.idlewarrior;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;
import java.util.Random;

/** 전투 장면과 메뉴를 PNG로 그려 눈으로 확인하기 위한 테스트. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34)
public class RenderTest {
    private static final int CW = 500, CH = 300;

    private GameState make(int stage, boolean boss, double seconds) {
        GameState s = new GameState();
        s.rnd = new Random(7);
        s.stage = stage; s.boss = boss; s.kills = 4; s.level = stage * 2;
        s.topLevel = s.level; s.bestStage = stage;
        if (stage >= 13) s.job = stage % 4;
        for (double t = 0; t < seconds; t += 0.05) s.update(0.05);
        return s;
    }

    private void cell(Canvas c, Context ctx, GameState s, int col, int row) {
        BattleView v = new BattleView(ctx);
        v.state = s;
        v.measure(View.MeasureSpec.makeMeasureSpec(CW, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(CH, View.MeasureSpec.EXACTLY));
        v.layout(0, 0, CW, CH);
        c.save();
        c.translate(col * CW, row * CH);
        c.clipRect(0, 0, CW, CH);   // 실제 화면처럼 뷰 밖은 잘라낸다
        v.draw(c);
        c.restore();
    }

    @Test
    public void render() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        Bitmap bmp = Bitmap.createBitmap(CW * 3, CH * 2, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        c.drawColor(0xFFDCE8F2);
        GameState ez = make(1, false, 3.2);
        ez.buffAtkUntil = ez.time + 31;
        cell(c, ctx, ez, 0, 0);
        GameState pt = make(13, false, 6.05);
        pt.rebirths = 4; pt.souls = 12;
        cell(c, ctx, pt, 1, 0);
        GameState h = make(47, false, 9.3);
        h.say(Lines.IDLE);
        cell(c, ctx, h, 2, 0);
        GameState d = make(4, true, 1.65);
        d.hp = 0; d.dead = true; d.say(Lines.DEFEATED);
        cell(c, ctx, d, 0, 1);
        GameState bz = make(15, true, 2.6);
        cell(c, ctx, bz, 1, 1);
        d = make(120, false, 21.3);
        cell(c, ctx, d, 2, 1);
        save(bmp, "battle.png");

        // 도트 시범: 같은 장면을 도트 켬(위)·끔(아래)으로, 공격 순간과 지역 보스
        Bitmap dotB = Bitmap.createBitmap(CW * 3, CH * 2, Bitmap.Config.ARGB_8888);
        Canvas dotC = new Canvas(dotB);
        dotC.drawColor(0xFFDCE8F2);
        for (int row = 0; row < 2; row++) {
            GameState p1 = make(2, false, 4.0); p1.pixel = row == 0;
            cell(dotC, ctx, p1, 0, row);
            GameState p2 = make(15, false, 6.0); p2.pixel = row == 0; p2.wRar = 2; p2.wLv = 0; p2.rebirths = 3; p2.atkAnim = p2.time - 0.11;
            cell(dotC, ctx, p2, 1, row);
            GameState p3 = make(5, true, 2.4); p3.pixel = row == 0;
            cell(dotC, ctx, p3, 2, row);
        }
        save(dotB, "pixel.png");

        // 걷는 모습: 이동 중인 장면을 시간만 바꿔 세 장
        Bitmap wkB = Bitmap.createBitmap(CW * 3, CH, Bitmap.Config.ARGB_8888);
        Canvas wkC = new Canvas(wkB);
        wkC.drawColor(0xFFDCE8F2);
        for (int i = 0; i < 3; i++) {
            GameState tv = make(55, false, 3.0 + i * 0.2);
            tv.travel = true; tv.mons.clear();
            cell(wkC, ctx, tv, i, 0);
        }
        save(wkB, "walk.png");

        // 시선: 오른쪽을 보고 그려진 도트 몬스터도 양쪽에서 전사를 바라봐야 한다 (위 도트, 아래 기본 그림)
        String[] fk = {"lizardman", "scorpion", "kobold", "kraken_tentacle", "goblin_archer", "wolf_pup"};
        Bitmap fcB = Bitmap.createBitmap(CW * 3, CH * 4, Bitmap.Config.ARGB_8888);
        Canvas fcC = new Canvas(fcB);
        fcC.drawColor(0xFFDCE8F2);
        for (int i = 0; i < 6; i++) {
            for (int row = 0; row < 2; row++) {
                GameState fs = make(3, false, 3.0);
                fs.pixel = row == 0;
                fs.mons.clear();
                for (int sd = -1; sd <= 1; sd += 2) {
                    GameState.Mon m = new GameState.Mon();
                    m.key = fk[i]; m.side = sd; m.x = GameState.WX + sd * 40; m.hp = m.max = 10; m.born = 0; m.hitAt = m.atkAt = -9;
                    fs.mons.add(m);
                }
                cell(fcC, ctx, fs, i % 3, (i / 3) * 2 + row);
            }
        }
        save(fcB, "face.png");

        // 전사 시선: 왼쪽을 보고 그려진 직업 그림도 오른쪽 몬스터를 바라봐야 한다 (펫 포함)
        String[] lk = {"c02", "c12", "c13", "c24", "c31", "c34"};
        Bitmap hfB = Bitmap.createBitmap(CW * 3, CH * 2, Bitmap.Config.ARGB_8888);
        Canvas hfC = new Canvas(hfB);
        hfC.drawColor(0xFFDCE8F2);
        for (int i = 0; i < 6; i++) {
            GameState hs = make(3, false, 3.0);
            hs.pixel = true;
            hs.job = lk[i].charAt(1) - '0';
            hs.topLevel = GameState.TIER_LV[lk[i].charAt(2) - '1'];
            hs.mons.clear(); hs.face = 1; hs.atkAnim = -9;
            GameState.Mon m = new GameState.Mon();
            m.key = "wolf_pup"; m.side = 1; m.x = GameState.WX + 45; m.hp = m.max = 10;
            hs.mons.add(m);
            cell(hfC, ctx, hs, i % 3, i / 3);
        }
        save(hfB, "hero_face.png");

        // 바탕화면 전장: 어두운 배경화면 위에서 몬스터가 여기저기서 튀어나와 전투 창으로 달려오는 장면
        int FW = 540, FH = 960;
        Bitmap fdB = Bitmap.createBitmap(FW, FH, Bitmap.Config.ARGB_8888);
        Canvas fdC = new Canvas(fdB);
        android.graphics.Paint wp = new android.graphics.Paint();
        wp.setShader(new android.graphics.LinearGradient(0, 0, FW, FH, 0xFF1F2A52, 0xFF4A2A5E, android.graphics.Shader.TileMode.CLAMP));
        fdC.drawRect(0, 0, FW, FH, wp);
        wp.setShader(null);
        for (int i = 0; i < 20; i++) {   // 아이콘 흉내
            wp.setColor(0xFF3C4A78 + i * 0x070503);
            fdC.drawRoundRect((i % 4 + 0.5f) / 4f * FW - 38, (0.14f + (i / 4) * 0.155f) * FH - 38, (i % 4 + 0.5f) / 4f * FW + 38, (0.14f + (i / 4) * 0.155f) * FH + 38, 18, 18, wp);
        }
        GameState fs = make(33, false, 5.0);
        float[] fp = {0.125f, 0.14f, 0.875f, 0.295f, 0.375f, 0.45f, 0.625f, 0.14f, 0.02f, 0.7f, 0.875f, 0.76f};
        for (int i = 0; i < 6; i++) {
            GameState.Mon fm = new GameState.Mon();
            fm.key = GameState.ZONE_MON[6][i % 3]; fm.side = i % 2 == 0 ? -1 : 1; fm.lane = i % 3 - 1;
            fm.max = fm.hp = 10; fm.x = GameState.WX + fm.side * 130;
            fm.fromX = fp[i * 2]; fm.fromY = fp[i * 2 + 1]; fm.fromIcon = fm.fromX > 0.05f; fm.lead = 1.0; fm.born = fs.time + 1.0 - (0.06 + i * 0.17);
            fs.mons.add(fm);
        }
        BattleView fb = new BattleView(ctx);
        fb.state = fs;
        int bw = 420, bh = 252, bx = 60, by = 600;
        fb.measure(View.MeasureSpec.makeMeasureSpec(bw, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(bh, View.MeasureSpec.EXACTLY));
        fb.layout(0, 0, bw, bh);
        FieldView fv = new FieldView(ctx);
        fv.state = fs; fv.battle = fb; fv.winX = bx; fv.winY = by; fv.unit = bw / BattleView.W; fv.tint = 0xFF5868C8; fv.darkWall = true; fv.scene = true;
        fv.measure(View.MeasureSpec.makeMeasureSpec(FW, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(FH, View.MeasureSpec.EXACTLY));
        fv.layout(0, 0, FW, FH);
        fdC.saveLayerAlpha(0, 0, FW, FH, 204);
        fv.draw(fdC);
        fdC.restore();
        pill(fdC, ctx, fs, FW);
        save(fdB, "field.png");

        // 무기 아이콘을 손에 쥔 모습 점검: 등급 5 x 종류 8, 가만히 선 자세와 휘두르는 자세
        int nr = GameState.RARITY.length;
        Bitmap wb = Bitmap.createBitmap(CW * 8, CH * nr * 2, Bitmap.Config.ARGB_8888);
        Canvas wc = new Canvas(wb);
        wc.drawColor(0xFFDCE8F2);
        for (int rr = 0; rr < nr; rr++) for (int i = 0; i < 8; i++) for (int ph = 0; ph < 2; ph++) {
            GameState g = new GameState();
            g.rnd = new Random(3);
            g.wRar = rr; g.wLv = i; g.level = 30; g.topLevel = 30; g.job = (rr + i) % 4 == 0 ? -1 : (rr + i) % 4;
            g.update(0.05);
            g.mons.clear();
            if (ph == 1) { g.atkAnim = g.time - 0.11; g.swing = 1; }
            cell(wc, ctx, g, i, rr + ph * nr);
        }
        save(wb, "weapons.png");

        MenuPanel m = new MenuPanel(ctx, new MenuPanel.Host() {
            @Override public void act(int id) { }
            @Override public void close() { }
        });
        GameState s = make(32, false, 1);
        s.touch(1796980000000L); s.totalKills = 4321; s.touch(1796980001000L);
        s.rebirths = 2; s.souls = 9; s.soulsTotal = 60;
        s.elix = "4,3,2,1,2"; s.load(new java.util.HashMap<String, Object>());
        s.attendN = 3; s.journal = "29949000|출석 3일째! 수호 주문서 +1 · 물약 +20\n29948990|💤 자리 비운 2시간 5분 동안 812마리 처치, 스테이지 30→32";
        s.tabsOpen = GameState.TABS_ALL;
        s.gold = 15300; s.wLv = 11; s.wRar = 3; s.aLv = 9; s.aRar = 1; s.cLv = 12; s.cRar = 4;
        s.enhW = 9; s.enhA = 7; s.enhC = 3; s.wards = 4; s.enhPity = 1; s.potions = 27; s.hunt = 2; s.fbWins = 3; s.fbAway = 5; s.potUsed = 112; s.recalls = 2;
        m.refresh(s, null);
        m.pick(2);
        m.measure(View.MeasureSpec.makeMeasureSpec(680, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        m.layout(0, 0, m.getMeasuredWidth(), m.getMeasuredHeight());
        Bitmap mb = Bitmap.createBitmap(m.getMeasuredWidth(), m.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
        Canvas mc = new Canvas(mb);
        mc.drawColor(0xFFDCE8F2);
        m.draw(mc);
        save(mb, "menu.png");
        for (int tb : GameState.TAB_ORDER) {
            if (tb == 0) continue;
            m.show(tb);
            m.refresh(s, null);
            m.measure(View.MeasureSpec.makeMeasureSpec(680, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            m.layout(0, 0, m.getMeasuredWidth(), m.getMeasuredHeight());
            Bitmap pb = Bitmap.createBitmap(m.getMeasuredWidth(), m.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
            Canvas pc = new Canvas(pb);
            pc.drawColor(0xFFDCE8F2);
            m.draw(pc);
            save(pb, "menu_tab" + tb + ".png");
        }
        // 도트 끈 모습 (같은 색 체계, 둥근 모서리)
        s.pixel = false;
        m.show(0); m.pick(2); m.refresh(s, null);
        m.measure(View.MeasureSpec.makeMeasureSpec(680, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        m.layout(0, 0, m.getMeasuredWidth(), m.getMeasuredHeight());
        Bitmap sb = Bitmap.createBitmap(m.getMeasuredWidth(), m.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
        Canvas sc = new Canvas(sb);
        sc.drawColor(0xFFDCE8F2);
        m.draw(sc);
        save(sb, "menu_soft.png");
        s.pixel = true;

        // 상태 막대 네 가지: 보통·보스·피버·질주
        Bitmap pl = Bitmap.createBitmap(480, 300, Bitmap.Config.ARGB_8888);
        Canvas plc = new Canvas(pl);
        plc.drawColor(0xFF5A7A9A);
        for (int k = 0; k < 4; k++) {
            GameState ps = make(18, k == 1, 1);
            if (k == 2) { ps.fever = GameState.FEVER_HITS; ps.feverUntil = ps.time + 5; }
            if (k == 3) { ps.dashTo = ps.stage + 20; }
            ps.hp = ps.maxHp() * (k == 1 ? 0.3 : 0.8);
            plc.save(); plc.translate(0, k * 70 - 30);
            pill(plc, ctx, ps, 480);
            plc.restore();
        }
        save(pl, "pill.png");
    }

    /** 성장의 맛(v38): 레벨별 기운·몸집, 일격 숫자, 전투력 막대 */
    @Test
    public void power() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        Bitmap bmp = Bitmap.createBitmap(CW * 4, CH + 300, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        c.drawColor(0xFF5A7A9A);
        int[][] cases = {{1, 1}, {6, 32}, {12, 64}, {3, 110}};   // {스테이지, 레벨}
        for (int i = 0; i < cases.length; i++) {
            GameState s = new GameState();
            s.rnd = new Random(11);
            s.stage = cases[i][0]; s.level = s.topLevel = cases[i][1]; s.bestStage = s.stage; s.kills = 2;
            if (s.level >= 20) s.job = 1;
            if (i == 3) { s.wRar = 3; s.enhW = 9; }
            for (double t = 0; t < 6.3; t += 0.05) s.update(0.05);
            if (i == 2) s.powUpAt = s.time - 0.25;
            cell(c, ctx, s, i, 0);
            c.save(); c.translate(i * CW, CH - 40);
            BattleView pv = new BattleView(ctx);
            pv.state = s; pv.pill = true;
            int pw = Math.round(BattleView.PILL_W * 1.6f), ph = Math.round(BattleView.PILL_H * 1.6f);
            pv.measure(View.MeasureSpec.makeMeasureSpec(pw, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(ph, View.MeasureSpec.EXACTLY));
            pv.layout(0, 0, pw, ph);
            c.translate((CW - pw) / 2f, 120); pv.draw(c);
            c.restore();
        }
        save(bmp, "power.png");
    }

    /** 바탕화면 전장일 때 위쪽에 뜨는 상태 막대 */
    private void pill(Canvas c, Context ctx, GameState s, int fw) {
        BattleView pv = new BattleView(ctx);
        pv.state = s; pv.pill = true;
        int pw = Math.round(BattleView.PILL_W * 1.6f), ph = Math.round(BattleView.PILL_H * 1.6f);
        pv.measure(View.MeasureSpec.makeMeasureSpec(pw, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(ph, View.MeasureSpec.EXACTLY));
        pv.layout(0, 0, pw, ph);
        c.save(); c.translate((fw - pw) / 2f, 40); pv.draw(c); c.restore();
    }

    private void save(Bitmap b, String name) throws Exception {
        File dir = new File("build/render");
        dir.mkdirs();
        try (FileOutputStream o = new FileOutputStream(new File(dir, name))) {
            b.compress(Bitmap.CompressFormat.PNG, 100, o);
        }
    }
}
