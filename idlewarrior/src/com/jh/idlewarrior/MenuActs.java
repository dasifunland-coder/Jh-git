package com.jh.idlewarrior;

/**
 * 메뉴 단추가 하는 일 가운데 게임 상태만 바꾸는 것들. 떠 있는 창(WarriorService)과 배경화면판 메뉴(WallMenuActivity)가 함께 쓴다.
 * 권한 화면 열기·창 옮기기처럼 그 자리에서만 할 수 있는 일은 각자 처리한다.
 */
final class MenuActs {
    /** 여기서 처리하지 않는 단추 */
    static final String NONE = new String("none");

    private MenuActs() {}

    static String common(GameState s, int id) {
        switch (id) {
            case MenuPanel.FEED: return s.feed();
            case MenuPanel.CHEER: return s.cheer();
            case MenuPanel.UP_ATK: return s.upgrade(0);
            case MenuPanel.UP_HP: return s.upgrade(1);
            case MenuPanel.UP_CRIT: return s.upgrade(2);
            case MenuPanel.UP_SPD: return s.upgrade(3);
            case MenuPanel.UP_CDMG: return s.upgrade(4);
            case MenuPanel.UP_GOLD: return s.upgrade(5);
            case MenuPanel.UP_REGEN: return s.upgrade(6);
            case MenuPanel.BUYN:
                s.buyN = s.buyN == 1 ? 10 : s.buyN == 10 ? 100 : s.buyN == 100 ? 0 : 1;
                return "훈련을 한 번에 " + (s.buyN == 0 ? "살 수 있는 만큼" : s.buyN + "단계씩") + " 올려요";
            case MenuPanel.RELIC_FIND: return s.relicFind();
            case MenuPanel.TREE_RESET: return s.treeReset();
            case MenuPanel.PIXEL:
                s.pixel = !s.pixel;
                return s.pixel ? "도트 그래픽을 켰어요" : "원래 그림으로 돌아왔어요";
            case MenuPanel.PHONE:
                s.phoneSky = !s.phoneSky;
                return s.phoneSky ? "폰 상태가 날씨가 돼요: 배터리가 적으면 밤, 충전 중엔 모닥불 휴식" : "폰 상태 날씨를 껐어요";
            case MenuPanel.EVT:
                s.eventsOn = !s.eventsOn;
                if (!s.eventsOn) s.ev = null;
                return s.eventsOn ? "깜짝 이벤트가 가끔 나타나요. 톡 건드리면 보상!" : "깜짝 이벤트를 껐어요";
            case MenuPanel.POT_BUY: return s.buyPotions(10);
            case MenuPanel.POT_KEEP: return s.cyclePot(0);
            case MenuPanel.POT_AT: return s.cyclePot(1);
            case MenuPanel.BACK_AT: return s.cyclePot(2);
            case MenuPanel.POLY_DRAW: return s.drawPoly();
            case MenuPanel.HASTE: return s.useHaste();
            case MenuPanel.BRAVE: return s.useBrave();
            case MenuPanel.AUTO_HASTE: s.autoHaste = !s.autoHaste; return s.autoHaste ? "가속 물약을 알아서 써요 (골드가 비용의 5배 이상일 때)" : "가속 물약 자동 사용을 껐어요";
            case MenuPanel.AUTO_BRAVE: s.autoBrave = !s.autoBrave; return s.autoBrave ? "용기의 주문을 알아서 써요 (골드가 비용의 5배 이상일 때)" : "용기의 주문 자동 사용을 껐어요";
            case MenuPanel.SCROLL: return s.cycleScroll();
            case MenuPanel.HARD: return s.toggleHard();
            case MenuPanel.CHAT: s.chatOn = !s.chatOn; return s.chatOn ? "채팅창을 켰어요" : "채팅창을 껐어요";
            case MenuPanel.DARK: s.dark = !s.dark; return s.dark ? "어두운 중세 색감을 켰어요" : "원래 밝은 색감으로 돌아왔어요";
            case MenuPanel.DOLL_DRAW: return s.drawDoll();
            case MenuPanel.SIEGE: return s.startSiege();
            case MenuPanel.WAY: return s.toggleWay();
            case MenuPanel.RES_BUY: return s.buyRes();
            case MenuPanel.MK_ENH: return s.mkEnhance();
            case MenuPanel.MK_ASK: return s.mkAskCycle();
            case MenuPanel.MK_SELL: return s.mkSell();
            case MenuPanel.MK_NPC: return s.mkNpc();
            case MenuPanel.MK_ROLL: return s.mkRefresh();
            default:
                if (id >= MenuPanel.POLY0 && id < MenuPanel.POLY0 + Lin.POLY.length) return s.setPoly(id - MenuPanel.POLY0);
                if (id >= MenuPanel.DOLL0 && id < MenuPanel.DOLL0 + Lin.DOLL.length) return s.setDoll(id - MenuPanel.DOLL0);
                if (id >= MenuPanel.INS0 && id < MenuPanel.INS0 + 3) return s.reroll(id - MenuPanel.INS0);
                if (id >= MenuPanel.MK_BUY0 && id < MenuPanel.MK_BUY0 + Trade.SHOP_N) return s.mkBuy(id - MenuPanel.MK_BUY0);
                if (id >= MenuPanel.MK_BAG0 && id < MenuPanel.MK_BAG0 + Trade.BAG_MAX) return s.mkPick(id - MenuPanel.MK_BAG0);
                if (id >= MenuPanel.MK_LIST0 && id < MenuPanel.MK_LIST0 + Trade.LIST_MAX) return s.mkCancel(id - MenuPanel.MK_LIST0);
                if (id >= MenuPanel.HUNT0 && id < MenuPanel.HUNT0 + GameState.HUNT.length) return s.setHunt(id - MenuPanel.HUNT0);
                if (id >= MenuPanel.ENH0 && id < MenuPanel.ENH0 + 3) return s.enhance(id - MenuPanel.ENH0);
                if (id >= MenuPanel.ALLY0 && id < MenuPanel.ALLY0 + 3) return s.allyUp(id - MenuPanel.ALLY0);
                if (id >= MenuPanel.JOB0 && id < MenuPanel.JOB0 + 4) return s.setJob(id - MenuPanel.JOB0);
                if (id >= MenuPanel.RELIC0 && id < MenuPanel.RELIC0 + GameState.RELIC.length) return s.relicUp(id - MenuPanel.RELIC0);
                if (id >= MenuPanel.TREE0 && id < MenuPanel.TREE0 + GameState.NODE.length) return s.treeUp(id - MenuPanel.TREE0);
                return NONE;
        }
    }
}
