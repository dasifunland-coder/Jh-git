package com.jh.idlewarrior;

import static org.junit.Assert.*;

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
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/** 첫 5분 안내: 메뉴 탭이 진행에 따라 하나씩 열리고, 옛 저장은 모두 열린 채로 이어지는지. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34)
public class OnboardTest {
    private static GameState fresh() {
        GameState s = new GameState();
        s.rnd = new Random(5);
        s.update(0.05);
        return s;
    }

    @Test
    public void startsWithGrowthOnly() {
        GameState s = fresh();
        assertEquals(1, s.tabsOpen);
        assertEquals(2, s.tabNext());
        assertTrue(s.tabTip().contains("장비"));
    }

    @Test
    public void opensInOrderWithNotice() {
        GameState s = fresh();
        int[] st = {6, 10, 12, 25, 30};
        for (int k = 0; k < st.length; k++) {
            s.bestStage = st[k];
            s.pops.clear();
            s.update(0.05);
            int t = GameState.TAB_ORDER[k + 1];
            assertTrue(GameState.TAB[t], s.tabOpen(t));
            assertTrue(s.tabIsNew(t));
            assertTrue(s.pops.get(s.pops.size() - 1).text.contains(GameState.TAB[t]));
            if (k + 2 < GameState.TAB_ORDER.length) assertFalse(s.tabOpen(GameState.TAB_ORDER[k + 2]));
            s.tabSeen(t);
        }
        for (int i = 0; i < GameState.TAB.length; i++) assertEquals(!GameState.tabGone(i), s.tabOpen(i));
        assertNull(s.tabTip());
    }

    @Test
    public void oldSaveHasEveryTab() {
        Map<String, Object> old = new HashMap<>();
        old.put("level", "3"); old.put("stage", "2"); old.put("bestStage", "2");
        GameState s = new GameState();
        s.load(old);
        assertEquals(GameState.TABS_ALL, s.tabsOpen);
        assertEquals(0, s.tabsNew);

        // 새 저장은 그대로 이어진다
        GameState a = fresh();
        a.bestStage = 10; a.update(0.05);
        final Map<String, Object> m = new HashMap<>();
        a.save(new GameState.Sink() { @Override public void put(String k, String v) { m.put(k, v); } });
        GameState b = new GameState();
        b.load(m);
        assertEquals(a.tabsOpen, b.tabsOpen);
        assertNotEquals(GameState.TABS_ALL, b.tabsOpen);
    }

    @Test
    public void resetLocksAgain() {
        GameState s = fresh();
        s.tabsOpen = GameState.TABS_ALL;
        s.resetProgress();
        assertEquals(1, s.tabsOpen);
    }

    @Test
    public void renderMenu() throws Exception {
        MenuPanel m = new MenuPanel(RuntimeEnvironment.getApplication(), new MenuPanel.Host() {
            @Override public void act(int id) { }
            @Override public void close() { }
        });
        GameState s = fresh();
        s.gold = 40;
        m.refresh(s, null);
        draw(m, "onboard0.png");          // 처음: 성장 + 자물쇠 장비·환생
        s.bestStage = 10; s.stage = 10; s.level = 8; s.update(0.05);
        s.tabSeen(2);
        m.refresh(s, null);
        draw(m, "onboard1.png");          // 사냥이 막 열림 (✦)
        // 새 탭을 누르면 그 탭 안내가 뜬다
        LinearLayoutFinder.tab(m, 3).performClick();
        assertFalse(s.tabIsNew(3));
        draw(m, "onboard2.png");
    }

    private void draw(MenuPanel m, String name) throws Exception {
        m.measure(View.MeasureSpec.makeMeasureSpec(680, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        m.layout(0, 0, m.getMeasuredWidth(), m.getMeasuredHeight());
        Bitmap bm = Bitmap.createBitmap(m.getMeasuredWidth(), Math.min(700, m.getMeasuredHeight()), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bm);
        c.drawColor(0xFFDCE8F2);
        m.draw(c);
        File dir = new File("build/render");
        dir.mkdirs();
        try (FileOutputStream o = new FileOutputStream(new File(dir, name))) {
            bm.compress(Bitmap.CompressFormat.PNG, 100, o);
        }
    }

    /** 탭 줄에서 i번째 탭 글자를 찾는다 */
    static final class LinearLayoutFinder {
        static View tab(MenuPanel m, int i) {
            String want = GameState.TAB[i];
            java.util.ArrayDeque<View> q = new java.util.ArrayDeque<>();
            q.add(m);
            while (!q.isEmpty()) {
                View v = q.poll();
                if (v instanceof android.widget.TextView && v.hasOnClickListeners()
                        && ((android.widget.TextView) v).getText().toString().startsWith(want)) return v;
                if (v instanceof android.view.ViewGroup) {
                    android.view.ViewGroup g = (android.view.ViewGroup) v;
                    for (int k = 0; k < g.getChildCount(); k++) q.add(g.getChildAt(k));
                }
            }
            throw new AssertionError("탭 없음: " + want);
        }
    }
}
