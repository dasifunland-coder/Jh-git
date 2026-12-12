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
        s.stage = stage; s.boss = boss; s.kills = 4; s.level = stage * 2; s.atkUp = stage * 2; s.hpUp = stage * 3;
        s.topLevel = s.level; s.bestStage = stage;
        if (stage >= 13) s.job = stage % 4;
        s.ally0 = stage >= 10 ? 3 : 0; s.ally1 = stage >= 25 ? 2 : 0; s.ally2 = stage >= 45 ? 1 : 0;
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
        ez.ev = new GameState.Ev(); ez.ev.kind = GameState.EV_CHEST; ez.ev.x = 160; ez.ev.y = GameState.GROUND - 14; ez.ev.born = ez.time - 2; ez.ev.until = ez.time + 28;
        ez.buffAtkUntil = ez.time + 31;
        cell(c, ctx, ez, 0, 0);
        GameState pt = make(13, false, 6.05);
        pt.rebirths = 4; pt.souls = 12;
        cell(c, ctx, pt, 1, 0);
        GameState h = make(47, false, 9.3);
        h.hunger = 0; h.say(Lines.STARVING);
        cell(c, ctx, h, 2, 0);
        GameState d = make(4, true, 1.65);
        d.hunger = 0; d.hp = 0; d.dead = true; d.say(Lines.DEFEATED);
        cell(c, ctx, d, 0, 1);
        GameState bz = make(15, true, 2.6);
        bz.ev = new GameState.Ev(); bz.ev.kind = GameState.EV_GOBLIN; bz.ev.x = 40; bz.ev.y = GameState.GROUND - 14; bz.ev.born = bz.time - 5; bz.ev.until = bz.time + 15; bz.ev.taps = 2;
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

        // 작게 접은 아이콘: 싸우는 중(칼바람)·체력 낮음·보스 등장(!)·레벨 업(UP)·졸기(Zzz)·쓰러짐(별)
        String[] mnL = {"싸우는 중", "체력 낮음", "보스 등장", "레벨 업", "쉬는 중", "쓰러짐"};
        Bitmap mnB = Bitmap.createBitmap(180 * 6, 205, Bitmap.Config.ARGB_8888);
        Canvas mnC = new Canvas(mnB);
        mnC.drawColor(0xFFDCE8F2);
        android.graphics.Paint lb = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        lb.setTextSize(22); lb.setColor(0xFF2B2540); lb.setTextAlign(android.graphics.Paint.Align.CENTER);
        for (int i = 0; i < 6; i++) {
            GameState ms = make(i == 2 ? 10 : 3, i == 2, i == 2 ? 6.0 : 3.0);
            ms.hp = ms.maxHp() * (i == 1 ? 0.2 : 0.7);
            BattleView v = new BattleView(ctx);
            v.state = ms; v.mini = true;
            v.measure(View.MeasureSpec.makeMeasureSpec(160, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(160, View.MeasureSpec.EXACTLY));
            v.layout(0, 0, 160, 160);
            Canvas scratch = new Canvas(Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888));
            if (i == 3) { ms.level--; v.draw(scratch); ms.level++; }
            if (i == 2 || i == 3) { v.draw(scratch); ms.time += 0.4; }   // 배지가 톡 튀어나온 직후 모습
            if (i == 2 && ms.mons.isEmpty()) throw new AssertionError("보스가 안 나왔다");
            if (i <= 3) ms.atkAnim = ms.time - 0.1;
            if (i == 4) { ms.mons.clear(); ms.atkAnim = ms.time - 4; }
            if (i == 5) { ms.hp = 0; ms.dead = true; }
            mnC.save(); mnC.translate(i * 180 + 10, 10); v.draw(mnC); mnC.restore();
            mnC.drawText(mnL[i], i * 180 + 90, 195, lb);
        }
        save(mnB, "mini.png");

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
        java.util.HashMap<String, Object> sv = new java.util.HashMap<>();
        sv.put("relics", "3,2,0,1,0,0,4,2,0,1,0,0,0,0,0,1"); sv.put("tree", "2,1,0,1,0,0,0,0,0,0,0,0");
        s.load(sv);
        s.tabsOpen = GameState.TABS_ALL;
        s.gold = 15300; s.wLv = 11; s.wRar = 3; s.aLv = 9; s.aRar = 1; s.cLv = 12; s.cRar = 4;
        s.enhW = 9; s.enhA = 7; s.enhC = 3; s.wards = 4; s.enhPity = 1; s.potions = 27; s.hunt = 2; s.fbWins = 3; s.fbAway = 5; s.potUsed = 112; s.recalls = 2;
        m.refresh(s, null);
        m.pick(2, -1, -1);
        m.measure(View.MeasureSpec.makeMeasureSpec(680, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        m.layout(0, 0, m.getMeasuredWidth(), m.getMeasuredHeight());
        Bitmap mb = Bitmap.createBitmap(m.getMeasuredWidth(), m.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
        Canvas mc = new Canvas(mb);
        mc.drawColor(0xFFDCE8F2);
        m.draw(mc);
        save(mb, "menu.png");
        for (int pgN = 1; pgN <= 6; pgN++) {
            m.show(Math.min(5, pgN));
            m.refresh(s, null);
            if (pgN == 4) m.pick(-1, 0, -1);
            if (pgN == 6) { m.show(4); m.pick(-1, -1, 5); }
            m.measure(View.MeasureSpec.makeMeasureSpec(680, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            m.layout(0, 0, m.getMeasuredWidth(), m.getMeasuredHeight());
            Bitmap pb = Bitmap.createBitmap(m.getMeasuredWidth(), m.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
            Canvas pc = new Canvas(pb);
            pc.drawColor(0xFFDCE8F2);
            m.draw(pc);
            save(pb, "menu" + (pgN + 1) + ".png");
        }
        // 도트 끈 모습 (같은 색 체계, 둥근 모서리)
        s.pixel = false;
        m.show(0); m.pick(2, -1, -1); m.refresh(s, null);
        m.measure(View.MeasureSpec.makeMeasureSpec(680, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        m.layout(0, 0, m.getMeasuredWidth(), m.getMeasuredHeight());
        Bitmap sb = Bitmap.createBitmap(m.getMeasuredWidth(), m.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
        Canvas sc = new Canvas(sb);
        sc.drawColor(0xFFDCE8F2);
        m.draw(sc);
        save(sb, "menu_soft.png");
        s.pixel = true;

        // 상태 막대 네 가지: 보통·보스·피버·이벤트
        Bitmap pl = Bitmap.createBitmap(480, 300, Bitmap.Config.ARGB_8888);
        Canvas plc = new Canvas(pl);
        plc.drawColor(0xFF5A7A9A);
        for (int k = 0; k < 4; k++) {
            GameState ps = make(18, k == 1, 1);
            if (k == 2) { ps.fever = GameState.FEVER_HITS; ps.feverUntil = ps.time + 5; }
            if (k == 3) { ps.ev = new GameState.Ev(); }
            ps.hp = ps.maxHp() * (k == 1 ? 0.3 : 0.8);
            plc.save(); plc.translate(0, k * 70 - 30);
            pill(plc, ctx, ps, 480);
            plc.restore();
        }
        save(pl, "pill.png");
    }

    /**
     * 출격과 아이콘 들썩임: 같은 출격을 시간 순서대로 다섯 칸에 그린다.
     * 윗줄은 아이콘 연동(아이콘 그림을 오려 둔 경우), 아랫줄은 기본판(흔들림 표시·금 간 자국).
     */
    @Test
    public void fieldDuel() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        final int FW = 540, FH = 960;
        float[] grid = new float[40];
        for (int i = 0; i < 20; i++) { grid[i * 2] = (i % 4 + 0.5f) / 4f; grid[i * 2 + 1] = 0.14f + (i / 4) * 0.155f; }
        int[] cols = {0xFF4CAF50, 0xFFE53935, 0xFF1E88E5, 0xFFFFB300, 0xFF8E24AA};
        Bitmap wall = Bitmap.createBitmap(FW, FH, Bitmap.Config.ARGB_8888);
        Canvas wc = new Canvas(wall);
        android.graphics.Paint wp = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        wp.setShader(new android.graphics.LinearGradient(0, 0, FW, FH, 0xFF1F2A52, 0xFF4A2A5E, android.graphics.Shader.TileMode.CLAMP));
        wc.drawRect(0, 0, FW, FH, wp);
        wp.setShader(null);
        for (int i = 0; i < 20; i++) {   // 아이콘 흉내: 색 동그라미 + 흰 기호
            float cx = grid[i * 2] * FW, cy = grid[i * 2 + 1] * FH;
            wp.setColor(cols[i % cols.length]);
            wc.drawRoundRect(cx - 30, cy - 30, cx + 30, cy + 30, 16, 16, wp);
            wp.setColor(0xFFFFFFFF);
            wc.drawCircle(cx, cy, 11, wp);
            wp.setTextSize(14); wp.setTextAlign(android.graphics.Paint.Align.CENTER);
            wc.drawText("앱" + (i + 1), cx, cy + 50, wp);
        }
        // 아이콘 연동이 오려 두는 그림 흉내: 배경화면에서 아이콘 자리를 그대로 오린다
        int sz = 92;
        Bitmap[] icons = new Bitmap[20];
        for (int i = 0; i < 20; i++) {
            Bitmap b = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888);
            Canvas bc = new Canvas(b);
            int cx = Math.round(grid[i * 2] * FW), cy = Math.round(grid[i * 2 + 1] * FH);
            bc.drawBitmap(wall, new android.graphics.Rect(cx - sz / 2, cy - sz / 2, cx + sz / 2, cy + sz / 2), new android.graphics.Rect(0, 0, sz, sz), null);
            android.graphics.Paint mk = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            mk.setShader(new android.graphics.RadialGradient(sz / 2f, sz / 2f, sz / 2f, new int[]{0xFF000000, 0xFF000000, 0}, new float[]{0, 0.72f, 1}, android.graphics.Shader.TileMode.CLAMP));
            mk.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_IN));
            bc.drawRect(0, 0, sz, sz, mk);
            icons[i] = b;
        }
        double[] at = {0.3, 0.7, 1.12, 2.06, 2.75};
        String[] cap = {"몹이 나오며 아이콘 들썩", "전사 출격!", "아이콘 앞에서 베기", "세 번째 내려찍기", "쓰러뜨리고 복귀"};
        int PW = FW / 2, PH = FH / 2;
        Bitmap out = Bitmap.createBitmap(PW * at.length, PH * 2 + 40, Bitmap.Config.ARGB_8888);
        Canvas oc = new Canvas(out);
        oc.drawColor(0xFF101018);
        android.graphics.Paint lb = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        lb.setColor(0xFFFFFFFF); lb.setTextSize(16); lb.setTextAlign(android.graphics.Paint.Align.CENTER);
        for (int row = 0; row < 2; row++) {
            if (row == 0) { IconScout.icons = icons; IconScout.iconPts = grid; IconScout.iconSide = sz; }
            else { IconScout.icons = null; IconScout.iconPts = null; }
            for (int i = 0; i < at.length; i++) {
                GameState fs = make(33, false, 2.0);
                fs.pixel = row == 0;
                fs.mons.clear();
                fs.fieldLive = true;
                fs.fieldPts = new float[]{grid[2 * 5], grid[2 * 5 + 1]};   // 2번째 줄 둘째 아이콘에서 나온다
                java.lang.reflect.Field nd = GameState.class.getDeclaredField("nextDuel");
                nd.setAccessible(true);
                nd.setDouble(fs, 0);
                for (int n = 0; n < 400 && fs.duel == null; n++) { fs.mons.clear(); fs.update(0.05); }
                if (fs.duel == null) throw new AssertionError("출격이 안 나왔다");
                GameState.Mon dm = fs.duel;
                fs.fieldPts = grid;   // 뒤이어 나오는 몬스터는 다른 아이콘들에서
                if (i < 4) dm.max = dm.hp = 1e30;   // 앞 칸들은 끝까지 버티게
                else dm.max = dm.hp = 1;          // 마지막 칸은 첫 칼에 쓰러지게
                double end = fs.duelAt + at[i];
                if (i == 4) {   // 쓰러뜨린 뒤 돌아오는 길 한가운데
                    while (fs.duelDied < 0 && fs.duel != null) fs.update(0.02);
                    end = fs.duelDied + 0.35 + GameState.DUEL_BACK * 0.5;
                }
                while (fs.time < end - 1e-6) {
                    fs.update(Math.min(0.02, end - fs.time));
                    if (fs.duel == null) throw new AssertionError("출격이 일찍 끝났다 " + i + " t=" + (fs.time - fs.duelAt));
                }
                if (i == 4 && dm.hp > 0) throw new AssertionError("마지막 칸에서는 쓰러뜨려야 한다");
                if (!fs.heroAway()) throw new AssertionError("전사가 밖에 있어야 한다");
                Bitmap fb = Bitmap.createBitmap(FW, FH, Bitmap.Config.ARGB_8888);
                Canvas fc = new Canvas(fb);
                fc.drawBitmap(wall, 0, 0, null);
                BattleView bv = new BattleView(ctx);
                bv.state = fs;
                int bw = 420, bh = 252, bx = 60, by = 640;
                bv.measure(View.MeasureSpec.makeMeasureSpec(bw, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(bh, View.MeasureSpec.EXACTLY));
                bv.layout(0, 0, bw, bh);
                FieldView fv = new FieldView(ctx);
                fv.state = fs; fv.battle = bv; fv.winX = bx; fv.winY = by; fv.unit = bw / BattleView.W; fv.tint = 0xFF5868C8; fv.darkWall = true; fv.scene = true;
                fv.measure(View.MeasureSpec.makeMeasureSpec(FW, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(FH, View.MeasureSpec.EXACTLY));
                fv.layout(0, 0, FW, FH);
                if (!FieldView.busy(fs)) throw new AssertionError("출격 중에는 다시 그려야 한다");
                fc.saveLayerAlpha(0, 0, FW, FH, 204);
                fv.draw(fc);
                fc.restore();
                pill(fc, ctx, fs, FW);
                oc.drawBitmap(fb, null, new android.graphics.RectF(i * PW, row * (PH + 20), (i + 1) * PW, row * (PH + 20) + PH), null);
                oc.drawText(cap[i] + (row == 0 ? " (연동)" : " (기본)"), i * PW + PW / 2f, row * (PH + 20) + PH + 16, lb);
            }
        }
        IconScout.icons = null; IconScout.iconPts = null;
        save(out, "field_duel.png");
    }

    /** 바탕화면 특화 기능: 아이콘 던전·깃발·습격 / 밤(배터리 부족) / 충전 중 모닥불·알림 상자 / 화면 켤 때 요약 */
    @Test
    public void deskFeatures() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        final int FW = 540, FH = 960;
        float[] grid = new float[40];
        String[] ids = new String[20];
        int[] hint = new int[20];
        for (int i = 0; i < 20; i++) { grid[i * 2] = (i % 4 + 0.5f) / 4f; grid[i * 2 + 1] = 0.14f + (i / 4) * 0.155f; ids[i] = "app" + i; hint[i] = i % 8; }
        int[] cols = {0xFF4CAF50, 0xFFE53935, 0xFF1E88E5, 0xFFFFB300, 0xFF8E24AA};
        Bitmap wall = Bitmap.createBitmap(FW, FH, Bitmap.Config.ARGB_8888);
        Canvas wc = new Canvas(wall);
        android.graphics.Paint wp = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        wp.setShader(new android.graphics.LinearGradient(0, 0, FW, FH, 0xFF2F6F8F, 0xFF6A8F5E, android.graphics.Shader.TileMode.CLAMP));
        wc.drawRect(0, 0, FW, FH, wp);
        wp.setShader(null);
        for (int i = 0; i < 20; i++) {
            float cx = grid[i * 2] * FW, cy = grid[i * 2 + 1] * FH;
            wp.setColor(cols[i % cols.length]);
            wc.drawRoundRect(cx - 30, cy - 30, cx + 30, cy + 30, 16, 16, wp);
            wp.setColor(0xFFFFFFFF);
            wc.drawCircle(cx, cy, 11, wp);
            wp.setTextSize(14); wp.setTextAlign(android.graphics.Paint.Align.CENTER);
            wc.drawText("앱" + (i + 1), cx, cy + 50, wp);
        }
        String[] cap = {"아이콘 던전 · 깃발 · 습격", "밤 (배터리 15%)", "충전 중 모닥불 · 알림 상자", "화면 켤 때 요약"};
        int PW = FW / 2, PH = FH / 2;
        Bitmap out = Bitmap.createBitmap(PW * 4, PH + 30, Bitmap.Config.ARGB_8888);
        Canvas oc = new Canvas(out);
        oc.drawColor(0xFF101018);
        android.graphics.Paint lb = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        lb.setColor(0xFFFFFFFF); lb.setTextSize(16); lb.setTextAlign(android.graphics.Paint.Align.CENTER);
        for (int i = 0; i < 4; i++) {
            GameState fs = make(33, false, 2.0);
            fs.fieldLive = true;
            fs.fieldPts = grid; fs.fieldIds = ids; fs.fieldHint = hint;
            fs.setPhone(80, false, 13);
            // 던전: 몇 곳은 레벨이 오르고 깃발, 한 곳은 습격당함
            for (int k = 0; k < 20; k++) {
                GameState.Dun d = fs.dun(ids[k], hint[k]);
                d.kills = (k * 37) % 90;
                if (k % 3 == 0) d.st = 1;
                if (k == 6) { d.st = 2; d.retake = 2; }
            }
            if (i == 0) {
                // 아이콘 연동으로 자리를 확실히 알 때: 몬스터가 나오는 아이콘과 막 깃발을 꽂은 아이콘에만 잠깐 표시
                IconScout.on = true; IconScout.home = true; IconScout.pts = grid;
                GameState.Mon em = new GameState.Mon();
                em.key = GameState.THEME_MON[6]; em.fromX = grid[12]; em.fromY = grid[13]; em.fromIcon = true; em.lead = 1; em.born = fs.time + 0.5; em.side = 1;
                em.dun = fs.dunIf(ids[6]); em.max = em.hp = 10;
                fs.mons.add(em);
                GameState.Dun fd = fs.dunIf(ids[9]);
                fd.st = 1; fd.flagAt = fs.time - 0.8; fd.fx = grid[18]; fd.fy = grid[19];
            }
            if (i == 1) { IconScout.on = false; IconScout.pts = null; fs.setPhone(15, false, 13); }
            if (i == 2) {
                fs.setPhone(60, true, 13);
                fs.mons.clear();
                for (int n = 0; n < 3; n++) {
                    java.lang.reflect.Field lt = GameState.class.getDeclaredField("lastNoti");
                    lt.setAccessible(true);
                    lt.setDouble(fs, -99);
                    fs.rnd = new Random(40 + n * 3);
                    fs.notiPosted(500 + n);
                }
                for (int n = 0; n < 30; n++) { fs.update(0.05); fs.mons.clear(); }
                if (fs.nchests.size() > 1) fs.notiRemoved(fs.nchests.get(1).key);
                for (int n = 0; n < 6; n++) { fs.update(0.05); fs.mons.clear(); }
            }
            if (i == 3) {
                GameState.Recap r = new GameState.Recap();
                r.awaySec = 3 * 3600 + 25 * 60; r.kills = 1840; r.gold = 2.4e6; r.stage0 = 31; r.stage1 = 33; r.lv0 = 60; r.lv1 = 64; r.items = 3;
                r.startAt = fs.time - 2.0;
                fs.recap = r;
            }
            Bitmap fb = Bitmap.createBitmap(FW, FH, Bitmap.Config.ARGB_8888);
            Canvas fc = new Canvas(fb);
            fc.drawBitmap(wall, 0, 0, null);
            BattleView bv = new BattleView(ctx);
            bv.state = fs;
            int bw = 420, bh = 252, bx = 60, by = 600;
            bv.measure(View.MeasureSpec.makeMeasureSpec(bw, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(bh, View.MeasureSpec.EXACTLY));
            bv.layout(0, 0, bw, bh);
            fs.sceneTop = -by / (bw / BattleView.W);
            FieldView fv = new FieldView(ctx);
            fv.state = fs; fv.battle = bv; fv.winX = bx; fv.winY = by; fv.unit = bw / BattleView.W; fv.tint = 0xFF5868C8; fv.darkWall = false; fv.scene = true;
            fv.measure(View.MeasureSpec.makeMeasureSpec(FW, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(FH, View.MeasureSpec.EXACTLY));
            fv.layout(0, 0, FW, FH);
            fc.saveLayerAlpha(0, 0, FW, FH, 204);
            fv.draw(fc);
            fc.restore();
            pill(fc, ctx, fs, FW);
            oc.drawBitmap(fb, null, new android.graphics.RectF(i * PW, 0, (i + 1) * PW, PH), null);
            oc.drawText(cap[i], i * PW + PW / 2f, PH + 20, lb);
        }
        IconScout.on = false; IconScout.pts = null;
        save(out, "desk_features.png");
        // 창 안 전투일 때의 요약과 모닥불
        GameState ws = make(20, false, 2.0);
        ws.setPhone(60, true, 22);
        GameState.Recap r = new GameState.Recap();
        r.awaySec = 50 * 60; r.kills = 230; r.gold = 52000; r.stage0 = 20; r.stage1 = 20; r.lv0 = 40; r.lv1 = 41;
        r.startAt = ws.time - 1.9;
        ws.recap = r;
        Bitmap wb = Bitmap.createBitmap(CW, CH, Bitmap.Config.ARGB_8888);
        Canvas wcv = new Canvas(wb);
        wcv.drawColor(0xFF3A5A40);
        cell(wcv, ctx, ws, 0, 0);
        save(wb, "window_recap.png");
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
