package com.jh.idlewarrior;

/**
 * 메뉴 단추가 하는 일 가운데 게임 상태만 바꾸는 것들. 배경화면판 메뉴(WallMenuActivity)가 함께 쓴다.
 * 권한 화면 열기·창 옮기기처럼 그 자리에서만 할 수 있는 일은 각자 처리한다.
 */
final class MenuActs {
    /** 여기서 처리하지 않는 단추 */
    static final String NONE = new String("none");

    private MenuActs() {}

    static String common(GameState s, int id) {
        switch (id) {
            case MenuPanel.POT_BUY: return s.buyPotions(10);
            case MenuPanel.POT_KEEP: return s.cyclePot(0);
            case MenuPanel.POT_AT: return s.cyclePot(1);
            case MenuPanel.BACK_AT: return s.cyclePot(2);
            case MenuPanel.POLY_DRAW: return s.drawPoly();
            case MenuPanel.HASTE: return s.useHaste();
            case MenuPanel.BRAVE: return s.useBrave();
            case MenuPanel.AUTO_HASTE: s.autoHaste = !s.autoHaste; return s.autoHaste ? "바람 물감을 알아서 써요 (색종이 조각이 비용의 5배 이상일 때)" : "바람 물감 자동 사용을 껐어요";
            case MenuPanel.AUTO_BRAVE: s.autoBrave = !s.autoBrave; return s.autoBrave ? "용기 스티커를 알아서 써요 (색종이 조각이 비용의 5배 이상일 때)" : "용기 스티커 자동 사용을 껐어요";
            case MenuPanel.SCROLL: return s.cycleScroll();
            case MenuPanel.DOLL_DRAW: return s.drawDoll();
            case MenuPanel.SIEGE: return s.startSiege();
            case MenuPanel.RES_BUY: return s.buyRes();
            default:
                if (id >= MenuPanel.POLY0 && id < MenuPanel.POLY0 + Lin.POLY.length) return s.setPoly(id - MenuPanel.POLY0);
                if (id >= MenuPanel.DOLL0 && id < MenuPanel.DOLL0 + Lin.DOLL.length) return s.setDoll(id - MenuPanel.DOLL0);
                if (id >= MenuPanel.INS0 && id < MenuPanel.INS0 + 3) return s.reroll(id - MenuPanel.INS0);
                if (id >= MenuPanel.HUNT0 && id < MenuPanel.HUNT0 + GameState.HUNT.length) return s.setHunt(id - MenuPanel.HUNT0);
                if (id >= MenuPanel.ENH0 && id < MenuPanel.ENH0 + 3) return s.enhance(id - MenuPanel.ENH0);
                if (id >= MenuPanel.JOB0 && id < MenuPanel.JOB0 + 4) return s.setJob(id - MenuPanel.JOB0);
                if (id >= MenuPanel.ELIX0 && id < MenuPanel.ELIX0 + GameState.ELIX.length) return s.drink(id - MenuPanel.ELIX0);
                return NONE;
        }
    }
}
