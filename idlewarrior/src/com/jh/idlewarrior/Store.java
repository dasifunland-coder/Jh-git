package com.jh.idlewarrior;

import android.content.Context;

import java.util.HashMap;

/**
 * 배경화면 엔진(이 앱의 WarriorWall이나 모음 앱의 다리)이 부르는 저장·정산 입구. 모두 정적 메서드(종이 벽지 연결 규칙 2-3).
 * 실제 일은 Game이 하고, 여기선 약속된 이름으로 묶어 준다.
 */
public final class Store {
    private Store() {}

    /** 이 게임의 진행(앱 전체에 하나) */
    public static GameState idlewarrior(Context c) { return Game.state(c); }

    public static void save(Context c) { Game.save(c); }

    /**
     * 안 보던 동안의 방치 보상을 정산하고, 보여 줄 요약 한두 줄을 돌려준다(1분 미만이거나 한 게 없으면 null).
     * 이 앱에선 알림도 보내지만, 알림 아이콘이 없는 모음 앱에선 조용히 넘어간다.
     */
    public static String catchUp(Context c) {
        GameState s = Game.state(c);
        long away = s.lastSeen == 0 ? 0 : System.currentTimeMillis() - s.lastSeen;
        long k0 = s.totalKills;
        int st0 = s.stage;
        int items0 = s.pendItems;
        Game.catchUp(c);
        return recap(away, s.totalKills - k0, st0, s.stage, s.pendItems - items0);
    }

    static String recap(long awayMs, long kills, int stage0, int stage1, int items) {
        if (awayMs < 60000 || kills <= 0) return null;
        long min = awayMs / 60000;
        String t = min >= 60 ? (min / 60) + "시간" + (min % 60 > 0 ? " " + (min % 60) + "분" : "") : min + "분";
        StringBuilder b = new StringBuilder("💤 자리 비운 ").append(t).append(" 동안\n");
        b.append(GameState.fmt(kills)).append("마리 펴 줌");
        if (stage1 > stage0) b.append(" · 스테이지 ").append(stage0).append("→").append(stage1);
        if (items > 0) b.append(" · 장비 ").append(items).append("개");
        return b.toString();
    }

    /** 진행을 복사한 새 객체 (배경화면 고르기 미리보기용: 재화가 두 번 쌓이지 않게. 규칙 2-5) */
    public static GameState copy(GameState s) {
        final HashMap<String, Object> m = new HashMap<>();
        s.save(new GameState.Sink() {
            @Override public void put(String k, String v) { m.put(k, v); }
        });
        GameState o = new GameState();
        o.load(m);
        if (!o.ready) o.update(0);
        return o;
    }
}
