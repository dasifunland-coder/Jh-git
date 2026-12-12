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

        // 작게 접은 아이콘: 평소·공격 순간·쓰러졌을 때
        Bitmap mnB = Bitmap.createBitmap(180 * 3, 180, Bitmap.Config.ARGB_8888);
        Canvas mnC = new Canvas(mnB);
        mnC.drawColor(0xFFDCE8F2);
        for (int i = 0; i < 3; i++) {
            GameState ms = make(i == 1 ? 30 : 3, false, 3.0);
            if (i == 1) ms.atkAnim = ms.time - 0.12;
            if (i == 2) { ms.hp = 0; ms.dead = true; } else ms.hp = ms.maxHp() * 0.7;
            BattleView v = new BattleView(ctx);
            v.state = ms; v.mini = true;
            v.measure(View.MeasureSpec.makeMeasureSpec(160, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(160, View.MeasureSpec.EXACTLY));
            v.layout(0, 0, 160, 160);
            mnC.save(); mnC.translate(i * 180 + 10, 10); v.draw(mnC); mnC.restore();
        }
        save(mnB, "mini.png");

        // 무기 아이콘을 손에 쥔 모습 점검: 등급 4 x 종류 8, 가만히 선 자세와 휘두르는 자세
        Bitmap wb = Bitmap.createBitmap(CW * 8, CH * 8, Bitmap.Config.ARGB_8888);
        Canvas wc = new Canvas(wb);
        wc.drawColor(0xFFDCE8F2);
        for (int rr = 0; rr < 4; rr++) for (int i = 0; i < 8; i++) for (int ph = 0; ph < 2; ph++) {
            GameState g = new GameState();
            g.rnd = new Random(3);
            g.wRar = rr; g.wLv = i; g.level = 30; g.topLevel = 30; g.job = (rr + i) % 4 == 0 ? -1 : (rr + i) % 4;
            g.update(0.05);
            g.mons.clear();
            if (ph == 1) { g.atkAnim = g.time - 0.11; g.swing = 1; }
            cell(wc, ctx, g, i, rr + ph * 4);
        }
        save(wb, "weapons.png");

        MenuPanel m = new MenuPanel(ctx, new MenuPanel.Host() {
            @Override public void act(int id) { }
            @Override public void close() { }
        });
        GameState s = make(32, false, 1);
        s.touch(1796980000000L); s.totalKills = 4321; s.touch(1796980001000L);
        s.rebirths = 2; s.souls = 9;
        s.gold = 15300; s.wLv = 11; s.wRar = 2; s.aLv = 9; s.aRar = 1; s.cLv = 12; s.cRar = 3;
        m.refresh(s, null);
        m.measure(View.MeasureSpec.makeMeasureSpec(680, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        m.layout(0, 0, m.getMeasuredWidth(), m.getMeasuredHeight());
        Bitmap mb = Bitmap.createBitmap(m.getMeasuredWidth(), m.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
        Canvas mc = new Canvas(mb);
        mc.drawColor(0xFFDCE8F2);
        m.draw(mc);
        save(mb, "menu.png");
        for (int pgN = 1; pgN <= 3; pgN++) {
            m.show(pgN);
            m.refresh(s, null);
            m.measure(View.MeasureSpec.makeMeasureSpec(680, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            m.layout(0, 0, m.getMeasuredWidth(), m.getMeasuredHeight());
            Bitmap pb = Bitmap.createBitmap(m.getMeasuredWidth(), m.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
            Canvas pc = new Canvas(pb);
            pc.drawColor(0xFFDCE8F2);
            m.draw(pc);
            save(pb, "menu" + (pgN + 1) + ".png");
        }
    }

    private void save(Bitmap b, String name) throws Exception {
        File dir = new File("build/render");
        dir.mkdirs();
        try (FileOutputStream o = new FileOutputStream(new File(dir, name))) {
            b.compress(Bitmap.CompressFormat.PNG, 100, o);
        }
    }
}
