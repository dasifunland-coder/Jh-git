package com.jh.reef;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

/**
 * 풀단지 가게: 종이 조각으로 사는 Paper World 상점(규칙 reef/WORLD.md 15절).
 * 지도장이 책상 위에 남은 풀단지가 흩어진 지도를 다시 붙이며 여는 가게. 실제 돈 결제(Shop)와는 섞지 않는다.
 *
 * 파는 것:
 *  - 지도 꾸미기(영구): 마스킹테이프 색 묶음(하나만 붙임), 스티커(붙이기/떼기), 옛 벽지 테두리
 *  - 장소 선물(하루 한 번씩): 각 Paper.gifts()가 내준다. 효과는 그 게임의 다리가 실제로 넣는다
 * 저장: App.prefs "ps_own_<id>"(영구 소유), "ps_tape"(붙인 테이프), "ps_off_<id>"(뗀 스티커), "ps_day_<id>"(선물 산 날)
 */
final class PieceShop {
    static final int KIND_TAPE = 0, KIND_STICKER = 1, KIND_FRAME = 2, KIND_GIFT = 3;

    /** 상품 하나. gift는 KIND_GIFT일 때만 */
    static final class Item {
        final String id, name, desc;
        final int price, kind;
        /** 테이프면 [모서리1, 모서리2, 제목1, 제목2] 색, 스티커면 [모양 번호, 색] */
        final int[] look;
        final Paper.Gift gift;
        final String place;

        Item(String id, String name, String desc, int price, int kind, int[] look, Paper.Gift gift, String place) {
            this.id = id; this.name = name; this.desc = desc; this.price = price; this.kind = kind; this.look = look; this.gift = gift; this.place = place;
        }
    }

    static final String TAPE_DEFAULT = "tape_blossom";
    /** 스티커 모양 번호(WorldMap.sticker) */
    static final int ST_SHELL = 0, ST_STAR = 1, ST_CLOUD = 2, ST_CLOVER = 3;

    private PieceShop() { }

    /** 지도 꾸미기 상품(고정 순서) */
    static final List<Item> DECOR = new ArrayList<>();
    static {
        DECOR.add(new Item(TAPE_DEFAULT, "벚꽃 테이프", "처음 붙어 있던 분홍·민트 마스킹테이프", 0, KIND_TAPE, new int[]{0xB0F6A6B8, 0xB09FE3CF, 0xB0F3D9A4, 0xB0B9A7E8}, null, null));
        DECOR.add(new Item("tape_sea", "물빛 테이프", "바다 마을 물색 파랑·하늘 테이프", 6, KIND_TAPE, new int[]{0xB07FB6E8, 0xB0A8E0F0, 0xB09FD0F5, 0xB05B8FD6}, null, null));
        DECOR.add(new Item("tape_tangerine", "귤빛 테이프", "볕 드는 창가 같은 주황·노랑 테이프", 6, KIND_TAPE, new int[]{0xB0FFB38A, 0xB0FFE08A, 0xB0FFD27A, 0xB0FF9D8A}, null, null));
        DECOR.add(new Item("tape_night", "밤하늘 테이프", "압정 구멍 별빛이 비치는 남색·라벤더 테이프", 8, KIND_TAPE, new int[]{0xC0565AA8, 0xB0B9A7E8, 0xB0C9A6F2, 0xC03C3F8A}, null, null));
        DECOR.add(new Item("st_shell", "조개 스티커", "바다 마을 앞바다에 붙이는 분홍 조개", 8, KIND_STICKER, new int[]{ST_SHELL, 0xFFF6A6B8}, null, null));
        DECOR.add(new Item("st_star", "별 스티커", "지도 위쪽 여백에 반짝이는 노란 별", 8, KIND_STICKER, new int[]{ST_STAR, 0xFFFFE08A}, null, null));
        DECOR.add(new Item("st_cloud", "구름 스티커", "틈바람이 쉬어 가는 흰 구름", 8, KIND_STICKER, new int[]{ST_CLOUD, 0xFFFFFFFF}, null, null));
        DECOR.add(new Item("st_clover", "네잎 스티커", "꽃 언덕 옆에 숨은 네잎클로버", 10, KIND_STICKER, new int[]{ST_CLOVER, 0xFF9FD8A8}, null, null));
        DECOR.add(new Item("frame_old", "옛 벽지 테두리", "벽지 골목에서 벗겨 낸 옛 무늬로 지도 가장자리를 둘러요", 15, KIND_FRAME, new int[]{0xFFF6C9D2, 0xFFE58FA6}, null, null));
    }

    /** 지금 파는 장소 선물(펼친 장소만) */
    static List<Item> gifts(Context c) {
        List<Item> out = new ArrayList<>();
        for (Paper p : Papers.ALL) {
            if (p.comingSoon() || !Papers.open(c, p)) continue;
            for (Paper.Gift g : p.gifts())
                out.add(new Item(p.id + "_" + g.id, g.name, g.desc, g.price, KIND_GIFT, null, g, p.place()));
        }
        return out;
    }

    static Item byId(Context c, String id) {
        for (Item i : DECOR) if (i.id.equals(id)) return i;
        for (Item i : gifts(c)) if (i.id.equals(id)) return i;
        return null;
    }

    private static SharedPreferences sp(Context c) { return App.prefs(c); }

    /** 영구 상품을 가졌는지(기본 테이프는 늘 가짐) */
    static boolean owned(Context c, Item i) {
        return i.price == 0 || sp(c).getBoolean("ps_own_" + i.id, false);
    }

    /** 오늘 이미 산 선물인지(선물은 장소마다 하루 한 번씩) */
    static boolean boughtToday(Context c, Item i) {
        return sp(c).getLong("ps_day_" + i.id, -1) == today();
    }

    static final int OK = 0, NO_PIECES = 1, ALREADY = 2, CANT = 3;

    /**
     * 산다. 조각은 효과가 실제로 들어간 뒤에만 빠진다(선물이 꽉 차서 못 넣으면 CANT, 조각 그대로).
     * 테이프는 사면 바로 붙인다
     */
    static synchronized int buy(Context c, Item i) {
        if (i.kind == KIND_GIFT ? boughtToday(c, i) : owned(c, i)) return ALREADY;
        if (Pieces.balance(c) < i.price) return NO_PIECES;
        if (i.kind == KIND_GIFT) {
            if (!i.gift.give(c)) return CANT;
            Pieces.spend(c, i.price);
            sp(c).edit().putLong("ps_day_" + i.id, today()).apply();
            return OK;
        }
        if (!Pieces.spend(c, i.price)) return NO_PIECES;
        SharedPreferences.Editor e = sp(c).edit().putBoolean("ps_own_" + i.id, true);
        if (i.kind == KIND_TAPE) e.putString("ps_tape", i.id);
        e.apply();
        return OK;
    }

    // ── 꾸미기 상태 ──

    /** 지금 붙인 테이프 색 [모서리1, 모서리2, 제목1, 제목2] */
    static int[] tape(Context c) {
        Item i = byIdDecor(sp(c).getString("ps_tape", TAPE_DEFAULT));
        return (i != null && i.kind == KIND_TAPE && owned(c, i) ? i : DECOR.get(0)).look;
    }

    static boolean tapeOn(Context c, Item i) {
        return i.id.equals(sp(c).getString("ps_tape", TAPE_DEFAULT));
    }

    static void useTape(Context c, Item i) {
        if (owned(c, i)) sp(c).edit().putString("ps_tape", i.id).apply();
    }

    /** 스티커·테두리를 붙였는지(사면 붙고, 뗄 수 있다) */
    static boolean on(Context c, Item i) {
        return owned(c, i) && !sp(c).getBoolean("ps_off_" + i.id, false);
    }

    static void toggle(Context c, Item i) {
        if (owned(c, i)) sp(c).edit().putBoolean("ps_off_" + i.id, on(c, i)).apply();
    }

    /** 지도에 붙일 스티커들 [모양, 색] */
    static List<int[]> stickers(Context c) {
        List<int[]> out = new ArrayList<>();
        for (Item i : DECOR) if (i.kind == KIND_STICKER && on(c, i)) out.add(i.look);
        return out;
    }

    /** 옛 벽지 테두리 색(없으면 null) */
    static int[] frame(Context c) {
        for (Item i : DECOR) if (i.kind == KIND_FRAME && on(c, i)) return i.look;
        return null;
    }

    // ── 개발자 모드(Dev, 디버그 빌드만) ──

    /** 산 것·붙인 것·선물 산 날을 모두 지운다(낸 조각은 돌려주지 않음) */
    static void devReset(Context c) {
        SharedPreferences.Editor e = sp(c).edit();
        for (String k : sp(c).getAll().keySet()) if (k.startsWith("ps_")) e.remove(k);
        e.commit();
    }

    /** 오늘 산 선물 기록만 지운다(하루 한 번 제한을 풀어 다시 살 수 있게) */
    static void devGiftsAgain(Context c) {
        SharedPreferences.Editor e = sp(c).edit();
        for (String k : sp(c).getAll().keySet()) if (k.startsWith("ps_day_")) e.remove(k);
        e.commit();
    }

    /** 지도 꾸미기를 모두 가진 상태로(스티커·테두리는 붙임) */
    static void devOwnAll(Context c) {
        SharedPreferences.Editor e = sp(c).edit();
        for (Item i : DECOR) { e.putBoolean("ps_own_" + i.id, true); e.remove("ps_off_" + i.id); }
        e.commit();
    }

    private static Item byIdDecor(String id) {
        for (Item i : DECOR) if (i.id.equals(id)) return i;
        return null;
    }

    private static long today() {
        java.util.Calendar k = java.util.Calendar.getInstance();
        return k.get(java.util.Calendar.YEAR) * 1000L + k.get(java.util.Calendar.DAY_OF_YEAR);
    }
}
