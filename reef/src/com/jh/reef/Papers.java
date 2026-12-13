package com.jh.reef;

import android.content.Context;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * 앱에 담긴 종이 벽지 목록과 지금 고른 벽지.
 * 종이 바다(첫 벽지)·벽지 벗기기(2번째)·떠돌이 전사(3번째)·종이 정원(4번째, 템플릿으로 만든 첫 벽지). 다음 벽지는 업데이트로 여기에 한 줄씩 붙인다.
 * 선택은 앱 공용 설정(App.prefs)의 "paper"에 저장. 고를 수 없게 된 벽지(환불 등)면 종이 바다로 돌아간다.
 */
final class Papers {
    static final String DEFAULT = ReefPaper.ID;
    private static final String KEY = "paper", KEY_CHOSEN = "paperChosen";

    static final List<Paper> ALL = Collections.unmodifiableList(Arrays.asList(
            new ReefPaper(),
            new BricksPaper(),
            new IdlewarriorPaper(),
            new GardenPaper(),
            new Paper.Soon("next", "다음 장소", "아직 접혀 있는 땅이에요. 종이 조각을 모아 펼치면 다음 업데이트의 새 장소가 이 자리에 와요.", 120),
            new Paper.Soon("next2", "먼 장소", "지도 끝에 겹겹이 접힌 땅이에요. 더 많은 종이 조각이 있어야 펼쳐져요.", 200)
    ));

    private Papers() { }

    static Paper byId(String id) {
        for (Paper p : ALL) if (p.id.equals(id)) return p;
        return null;
    }

    /** 고를 수 있는지: 준비가 끝났고, 땅이 펼쳐졌고, 무료이거나 해금했을 때 */
    static boolean selectable(Context c, Paper p) {
        return p != null && !p.comingSoon() && open(c, p) && Shop.owned(c, p);
    }

    /** 이 장소의 땅이 펼쳐졌는지(접힌 땅에 놓이지 않았으면 늘 true) */
    static boolean open(Context c, Paper p) {
        return p.land() == null || Pieces.unfolded(c, p.land());
    }

    /** 모든 장소의 게임 진행을 보고 종이 조각을 정산한다 */
    static void settle(Context c) {
        Pieces.migrateLands(c);   // 접힌 장소의 게임이 저장을 만들기 전에(Pieces.migrateLands)
        for (Paper p : ALL) {
            if (p.comingSoon() || !open(c, p)) continue;   // 아직 접힌 장소는 정산하지 않는다(저장도 안 만듦)
            try { p.earnPieces(c); } catch (RuntimeException e) { /* 한 게임이 실패해도 나머지는 정산 */ }
        }
    }

    static Paper current(Context c) {
        Paper p = byId(App.prefs(c).getString(KEY, DEFAULT));
        return selectable(c, p) ? p : byId(DEFAULT);
    }

    /** 이 벽지로 바꾼다. 고를 수 없으면 false */
    static boolean choose(Context c, Paper p) {
        if (!selectable(c, p)) return false;
        App.prefs(c).edit().putString(KEY, p.id).putBoolean(KEY_CHOSEN, true).apply();
        return true;
    }

    /** 한 번이라도 벽지를 골랐는지(처음 켤 때만 고르기 화면부터 보여 준다) */
    static boolean chosenOnce(Context c) {
        return App.prefs(c).getBoolean(KEY_CHOSEN, false);
    }
}
