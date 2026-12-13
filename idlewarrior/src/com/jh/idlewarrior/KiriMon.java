package com.jh.idlewarrior;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Path;
import android.graphics.RectF;

/**
 * 몬스터 132종을 코드 종이(키리가미)로. 몸 틀 9가지(사람형·짐승·날짐승·용·정령·식물·벌레·물렁이·물건)에
 * 색·머리·무기·날개·뿔 같은 조각을 조합한다. 표는 spec(key).
 * 판: 정사각형, 발밑은 아래 가운데(높이 95%), 왼쪽을 본다(예전 도트 몬스터와 같음).
 */
final class KiriMon {
    private KiriMon() {}

    static final int BOX = 192;

    // 몸 틀
    static final int HUMAN = 0, BEAST = 1, FLYER = 2, DRAGON = 3, SPIRIT = 4, PLANT = 5, CRAWL = 6, BLOB = 7, THING = 8;
    // 머리(사람형)
    static final int H_ROUND = 0, H_GOBLIN = 1, H_ORC = 2, H_SNOUT = 3, H_SKULL = 4, H_HOOD = 5, H_HELM = 6, H_BULL = 7, H_EYE = 8, H_ELF = 9, H_MUMMY = 10, H_LIZARD = 11;
    // 무기
    static final int W_NONE = 0, W_CLUB = 1, W_SWORD = 2, W_BOW = 3, W_STAFF = 4, W_AXE = 5, W_SPEAR = 6, W_SCYTHE = 7, W_DAGGER = 8;
    // 날개
    static final int WG_NONE = 0, WG_BAT = 1, WG_FEATHER = 2, WG_INSECT = 3;
    // 모자
    static final int HAT_NONE = 0, HAT_PIRATE = 1, HAT_WITCH = 2, HAT_MITRE = 3, HAT_TURBAN = 4;
    // 세부(짐승·정령·식물·벌레·물렁이·물건)
    static final int B_WOLF = 0, B_BOAR = 1, B_HORSE = 2, B_EAGLE = 3, B_LION = 4;
    static final int F_BIRD = 0, F_BAT = 1, F_BEE = 2;
    static final int S_GHOST = 0, S_HOOD = 1, S_EYE = 2, S_JELLY = 3, S_ELEM = 4;
    static final int P_MUSH = 0, P_FLOWER = 1, P_VINE = 2, P_TREE = 3;
    static final int C_SPIDER = 0, C_SCORP = 1, C_CRAB = 2, C_SNAKE = 3, C_WORM = 4, C_TENT = 5;
    static final int L_SLIME = 0, L_MAW = 1;
    static final int T_CHEST = 0, T_DOLL = 1, T_BOOK = 2, T_ORB = 3, T_GOLEM = 4, T_SNOW = 5, T_TURTLE = 6, T_MOLE = 7;

    static final int INK = 0xFF1E1A26, CREAM = 0xFFF3E6CC, GOLD = 0xFFD9A84E, BONE = 0xFFE8E0CE;

    /** 몬스터 한 종의 생김새 */
    static final class S {
        int type, sub, c1, c2, c3;
        float size = 1;
        int head, weapon, wings, hat, heads = 1;
        boolean horns, crown, halo, bulk, tail, glow, bones, robe, armor, tusks, horn1, stripes, small, cape, drips, lightning, crystal, chains;

        S(int type, int sub, int c1, int c2, int c3) { this.type = type; this.sub = sub; this.c1 = c1; this.c2 = c2; this.c3 = c3; }
        S head(int h) { head = h; return this; }
        S wpn(int w) { weapon = w; return this; }
        S wings(int w) { wings = w; return this; }
        S hat(int h) { hat = h; return this; }
        S heads(int n) { heads = n; return this; }
        S size(float v) { size = v; return this; }
        S horns() { horns = true; return this; }
        S crown() { crown = true; return this; }
        S halo() { halo = true; return this; }
        S bulk() { bulk = true; return this; }
        S tail() { tail = true; return this; }
        S glow() { glow = true; return this; }
        S bones() { bones = true; return this; }
        S robe() { robe = true; return this; }
        S armor() { armor = true; return this; }
        S tusks() { tusks = true; return this; }
        S horn1() { horn1 = true; return this; }
        S stripes() { stripes = true; return this; }
        S cape() { cape = true; return this; }
        S drips() { drips = true; return this; }
        S bolt() { lightning = true; return this; }
        S crystal() { crystal = true; return this; }
        S chains() { chains = true; return this; }
    }

    static S h(int c1, int c2, int c3) { return new S(HUMAN, 0, c1, c2, c3); }

    /** 이름표. 없으면 null(그 몬스터는 도트 그림 그대로) */
    static S spec(String key) {
        switch (key) {
            // 1~17 지역
            case "mushroom": return new S(PLANT, P_MUSH, 0xFFC8483C, 0xFFF0E2C6, CREAM).size(0.75f);
            case "bee": return new S(FLYER, F_BEE, 0xFFF2C14E, 0xFF2E2A36, 0xFFDDEFF5).size(0.7f);
            case "boar": return new S(BEAST, B_BOAR, 0xFF7A5236, 0xFF5A3D2B, CREAM).tusks().size(0.85f);
            case "wolf_pup": return new S(BEAST, B_WOLF, 0xFF8E8A96, 0xFFD8D2CC, INK).size(0.75f);
            case "spider": return new S(CRAWL, C_SPIDER, 0xFF3A3346, 0xFF5A4E6E, 0xFFE0463C).size(0.8f);
            case "snake": return new S(CRAWL, C_SNAKE, 0xFF6E9A48, 0xFFD8D290, 0xFFE0463C).size(0.8f);
            case "kobold": return h(0xFF9C7A58, 0xFF6E5A44, INK).head(H_SNOUT).wpn(W_SPEAR).size(0.75f).tail();
            case "goblin_archer": return h(0xFF7C9A4E, 0xFF6E4A30, 0xFF5E1010).head(H_GOBLIN).wpn(W_BOW).size(0.8f);
            case "goblin_shaman": return h(0xFF7C9A4E, 0xFF6E4A8A, 0xFF5E1010).head(H_GOBLIN).wpn(W_STAFF).robe().size(0.8f);
            case "man_eating_flower": return new S(PLANT, P_FLOWER, 0xFFD2504A, 0xFF4E8A4A, CREAM).size(0.85f);
            case "plant_monster": return new S(PLANT, P_VINE, 0xFF6EA04E, 0xFF3E6E3E, 0xFFE0463C).size(0.85f);
            case "lizardman": return h(0xFF5E9A6A, 0xFF7A5236, 0xFFF2C14E).head(H_LIZARD).wpn(W_SPEAR).tail();
            case "zombie": return h(0xFF8EA07A, 0xFF5A5E78, 0xFFE0463C).head(H_ROUND).wpn(W_NONE);
            case "ghost": return new S(SPIRIT, S_GHOST, 0xFFEFEAE0, 0xFFD8D0C8, INK).size(0.8f);
            case "crow": return new S(FLYER, F_BIRD, 0xFF2E2A36, 0xFF4A4458, 0xFFF2C14E).size(0.7f);
            case "orc_grunt": return h(0xFF6E8A4A, 0xFF6E4A30, 0xFFE0463C).head(H_ORC).wpn(W_AXE).bulk();
            case "gnoll": return h(0xFFB08A52, 0xFF5A3D2B, 0xFFE0463C).head(H_SNOUT).wpn(W_CLUB).stripes();
            case "troll": return h(0xFF6E8E8A, 0xFF5A4E3A, 0xFFF2C14E).head(H_ORC).wpn(W_CLUB).bulk();
            case "scorpion": return new S(CRAWL, C_SCORP, 0xFFB0703A, 0xFF8A5230, INK).size(0.85f);
            case "sand_worm": return new S(CRAWL, C_WORM, 0xFFC4A06A, 0xFFA07E50, 0xFFE0463C);
            case "desert_bandit": return h(0xFFD8A47A, 0xFFC8A46A, INK).head(H_ROUND).hat(HAT_TURBAN).wpn(W_SWORD);
            case "mummy": return h(0xFFE0D6BE, 0xFFC8BCA0, 0xFF7FE0FF).head(H_MUMMY).wpn(W_NONE);
            case "mimic_chest": return new S(THING, T_CHEST, 0xFF8A5E3A, GOLD, 0xFFE0463C).size(0.8f);
            case "djinn": return new S(SPIRIT, S_ELEM, 0xFF5A8AD0, GOLD, 0xFFFFF0B8).hat(HAT_TURBAN);
            case "crab": return new S(CRAWL, C_CRAB, 0xFFD2563C, 0xFFF0B49A, INK).size(0.8f);
            case "jellyfish": return new S(SPIRIT, S_JELLY, 0xFFE89AC0, 0xFFF6C8DC, INK).size(0.8f);
            case "pirate_skeleton": return h(BONE, 0xFF3A4A6E, 0xFFE0463C).head(H_SKULL).hat(HAT_PIRATE).wpn(W_SWORD).bones();
            case "mine_bat": return new S(FLYER, F_BAT, 0xFF5A4A40, 0xFF8A7058, 0xFFF2C14E).size(0.65f);
            case "mole": return new S(THING, T_MOLE, 0xFF6E5444, 0xFFE8A0A0, INK).size(0.75f);
            case "rock_turtle": return new S(THING, T_TURTLE, 0xFF7E7A70, 0xFF8EA07A, 0xFF7FD0E0);
            case "snowman": return new S(THING, T_SNOW, 0xFFF4F6F8, 0xFFE0662E, INK).size(0.85f);
            case "ice_wolf": return new S(BEAST, B_WOLF, 0xFFBFD8E6, 0xFFF4F8FA, 0xFF3A6EB0);
            case "ice_spirit": return new S(SPIRIT, S_ELEM, 0xFFA8DCEC, 0xFFE6F6FA, 0xFF2E5E9E).crystal();
            case "living_armor": return h(0xFF8E97A8, 0xFF6F778A, 0xFF7FE0FF).head(H_HELM).wpn(W_SWORD).armor();
            case "gargoyle": return h(0xFF7E7E8A, 0xFF62626E, 0xFFF2C14E).head(H_ROUND).horns().wings(WG_BAT).tail();
            case "cursed_doll": return new S(THING, T_DOLL, 0xFFE6D2B8, 0xFF8E3A4A, INK).size(0.7f);
            case "fire_imp": return h(0xFFD2503A, 0xFF8A2E28, 0xFFF2C14E).head(H_ROUND).horns().tail().wpn(W_SPEAR).size(0.7f);
            case "lava_slime": return new S(BLOB, L_SLIME, 0xFFE0662E, 0xFFF2A65E, INK).drips().glow().size(0.8f);
            case "baby_dragon": return new S(DRAGON, 0, 0xFFD26A4A, 0xFFF0C08A, 0xFFF2C14E).size(0.8f);
            case "thunder_bird": return new S(FLYER, F_BIRD, 0xFF4A6AC0, 0xFFF2D24E, 0xFFF2D24E).bolt();
            case "storm_elemental": return new S(SPIRIT, S_ELEM, 0xFF6A7AA8, 0xFF9AA8D0, 0xFFF2E27A).bolt();
            case "griffin": return new S(BEAST, B_EAGLE, 0xFFC09A5E, 0xFFF0EAD8, 0xFFF2C14E).wings(WG_FEATHER);
            case "demon": return h(0xFFA43C3C, 0xFF5A2A2E, 0xFFF2C14E).head(H_ROUND).horns().wings(WG_BAT).tail().bulk();
            case "succubus_bat": return new S(FLYER, F_BAT, 0xFFB0507A, 0xFFE08AB0, 0xFFF2C14E).size(0.75f);
            case "cerberus_pup": return new S(BEAST, B_WOLF, 0xFF3A2E36, 0xFF5A4650, 0xFFE0463C).heads(3);
            case "wraith": return new S(SPIRIT, S_HOOD, 0xFF3A3A52, 0xFF2A2A3E, 0xFF7FE0FF).wpn(W_SCYTHE);
            case "eyeball_monster": return new S(SPIRIT, S_EYE, 0xFFF0E6DA, 0xFFB04A5A, 0xFF3A6EB0).size(0.8f);
            case "shadow_assassin": return h(0xFF2E2A3E, 0xFF3E3A52, 0xFFE0463C).head(H_HOOD).wpn(W_DAGGER);
            case "bone_dragon": return new S(DRAGON, 0, BONE, 0xFFC8BCA6, 0xFF7FE0FF).bones();
            case "unicorn_corrupted": return new S(BEAST, B_HORSE, 0xFF5A4A6E, 0xFFB06AE0, 0xFFE0463C).horn1();
            case "angel_fallen": return h(0xFFE6D2C0, 0xFF6E6E80, 0xFFE0463C).head(H_ROUND).wings(WG_FEATHER).halo().robe().wpn(W_SWORD);
            // 지역 보스(1~17)
            case "mushroom_king": return new S(PLANT, P_MUSH, 0xFF8A4AA8, 0xFFF0E2C6, CREAM).crown();
            case "treant": return new S(PLANT, P_TREE, 0xFF7A5A3E, 0xFF4E8A4A, 0xFFF2C14E);
            case "goblin_king": return h(0xFF7C9A4E, 0xFFB43C3C, 0xFF5E1010).head(H_GOBLIN).crown().cape().wpn(W_CLUB).bulk();
            case "hydra": return new S(DRAGON, 0, 0xFF4E8A6A, 0xFFB8D8A0, 0xFFF2C14E).heads(3);
            case "vampire": return h(0xFFE6E0E8, 0xFF2E2A3E, 0xFFE0463C).head(H_ROUND).cape().wpn(W_NONE).robe();
            case "orc_warlord": return h(0xFF6E8A4A, 0xFF5C5F6E, 0xFFE0463C).head(H_ORC).horns().armor().wpn(W_AXE).bulk();
            case "anubis_guard": return h(0xFF2E2A36, GOLD, 0xFFF2C14E).head(H_SNOUT).wpn(W_SPEAR).armor();
            case "sphinx": return new S(BEAST, B_LION, 0xFFD8B070, 0xFF3A5EA0, INK).crown();
            case "kraken_tentacle": return new S(CRAWL, C_TENT, 0xFF8A4A8A, 0xFFE0A8D0, INK);
            case "cyclops": return h(0xFFB8A07A, 0xFF7A5236, INK).head(H_EYE).wpn(W_CLUB).bulk();
            case "yeti": return h(0xFFF0F2F4, 0xFFC8D4DC, 0xFF3A6EB0).head(H_ROUND).bulk().horns();
            case "dark_knight": return h(0xFF3A3A4A, 0xFF2A2A36, 0xFFE0463C).head(H_HELM).horns().armor().cape().wpn(W_SWORD);
            case "wyvern": return new S(DRAGON, 0, 0xFF5E7A5A, 0xFFB8C8A0, 0xFFF2C14E);
            case "phoenix_chick": return new S(FLYER, F_BIRD, 0xFFE0662E, 0xFFF2C14E, 0xFFF2C14E).glow();
            case "demon_lord": return h(0xFF8A2E36, 0xFF2A1E26, 0xFFF2C14E).head(H_ROUND).horns().wings(WG_BAT).crown().tail().bulk().cape();
            case "lich": return h(BONE, 0xFF3E2E5A, 0xFF7FE0FF).head(H_SKULL).robe().crown().wpn(W_STAFF).glow();
            case "ancient_dragon": return new S(DRAGON, 0, 0xFFB8483A, GOLD, 0xFFF2C14E).horns().crown();
            // 17 성당
            case "z17_m0": return h(0xFFE6C8A8, 0xFF8E2E36, 0xFFF2C14E).head(H_HOOD).robe().wpn(W_SPEAR);
            case "z17_m1": return h(0xFFE6C8A8, 0xFFB43C3C, 0xFFE0463C).head(H_ROUND).hat(HAT_MITRE).robe().wpn(W_STAFF);
            case "z17_m2": return new S(FLYER, F_BAT, 0xFF9E2E36, 0xFFD2504A, 0xFFF2C14E).size(0.75f);
            case "z17_m3": return h(0xFF6E5A3A, 0xFF8A7A4A, 0xFFE0463C).head(H_HELM).armor().cape().wpn(W_SWORD);
            case "z17_boss": return h(0xFFE6C8A8, 0xFF7A1E2E, 0xFFE0463C).head(H_ROUND).hat(HAT_MITRE).robe().cape().wpn(W_STAFF).bulk().glow();
            // 18 미궁
            case "z18_m0": return new S(THING, T_GOLEM, 0xFF7FD0E0, 0xFFB8ECF4, 0xFF2E5E9E).crystal();
            case "z18_m1": return new S(SPIRIT, S_ELEM, 0xFFE0A8E8, 0xFFA8E8E0, 0xFF5A3E8A).crystal();
            case "z18_m2": return new S(THING, T_CHEST, 0xFF5A3E6E, 0xFFC0C6D0, 0xFFE0463C).size(0.8f);
            case "z18_m3": return new S(SPIRIT, S_GHOST, 0xFFC8D0DC, 0xFF9AA4B4, 0xFF5A3E8A).glow();
            case "z18_boss": return h(0xFF7A5236, 0xFF5A3D2B, 0xFFE0463C).head(H_BULL).wpn(W_AXE).bulk();
            // 19 마탑
            case "z19_m0": return new S(THING, T_ORB, 0xFF8A5AD0, 0xFFC8A8F0, 0xFFF2E27A).glow().size(0.7f);
            case "z19_m1": return new S(THING, T_DOLL, 0xFFC8B4E0, 0xFF5A3E8A, 0xFF7FE0FF).size(0.75f);
            case "z19_m2": return new S(THING, T_BOOK, 0xFF6E3A4A, CREAM, 0xFFE0463C).size(0.75f);
            case "z19_m3": return new S(FLYER, F_BIRD, 0xFF6E5AA0, 0xFFC8B4E0, 0xFFF2C14E).size(0.7f).glow();
            case "z19_boss": return h(0xFFE6C8A8, 0xFF4A2E7A, 0xFFC77DFF).head(H_HOOD).robe().cape().wpn(W_STAFF).bulk().glow();
            // 20 하늘섬
            case "z20_m0": return new S(BEAST, B_EAGLE, 0xFFB08A5A, 0xFFF0EAD8, 0xFFF2C14E).wings(WG_FEATHER);
            case "z20_m1": return new S(SPIRIT, S_ELEM, 0xFF7A8AB8, 0xFFB8C4E0, 0xFFF2E27A).bolt();
            case "z20_m2": return h(0xFFD8A47A, 0xFF3A5E8A, INK).head(H_ROUND).hat(HAT_PIRATE).wpn(W_SWORD);
            case "z20_m3": return new S(FLYER, F_BIRD, 0xFF3A4A8A, 0xFFF2D24E, 0xFFF2D24E).bolt();
            case "z20_boss": return new S(BEAST, B_EAGLE, 0xFF4A6AA0, 0xFFF0EAD8, 0xFFF2C14E).wings(WG_FEATHER).crown().bolt();
            // 21 천공
            case "z21_m0": return h(0xFFE6E8EE, 0xFF4A6AB0, 0xFF7FE0FF).head(H_HELM).armor().wings(WG_FEATHER).wpn(W_SPEAR);
            case "z21_m1": return new S(THING, T_GOLEM, 0xFF5A4E4A, 0xFFE0662E, 0xFFF2A65E).glow();
            case "z21_m2": return h(GOLD, 0xFFB8903E, 0xFF7FE0FF).head(H_HELM).armor().bulk().wpn(W_SPEAR).bolt();
            case "z21_m3": return h(0xFFF0D8B8, 0xFFC0C8D8, 0xFF3A6EB0).head(H_HELM).armor().wings(WG_FEATHER).wpn(W_SPEAR);
            case "z21_boss": return h(0xFFF0D8B8, GOLD, 0xFF7FE0FF).head(H_ROUND).crown().wings(WG_FEATHER).robe().cape().bulk().wpn(W_STAFF).bolt();
            // 22 그림자
            case "z22_m0": return h(0xFF2E2A3E, 0xFF3E3A52, 0xFFC77DFF).head(H_HOOD).wpn(W_DAGGER);
            case "z22_m1": return new S(SPIRIT, S_HOOD, 0xFF2A2638, 0xFF1E1A2A, 0xFFC77DFF);
            case "z22_m2": return h(0xFF7A80A0, 0xFF3A3E52, 0xFFE0463C).head(H_ELF).wpn(W_BOW);
            case "z22_m3": return new S(BEAST, B_WOLF, 0xFF3E3458, 0xFF5A4E7A, 0xFFC77DFF).glow();
            case "z22_boss": return h(0xFF2A2638, 0xFF1E1A2A, 0xFFC77DFF).head(H_HOOD).crown().cape().robe().bulk().wpn(W_SCYTHE).glow();
            // 23 공허
            case "z23_m0": return new S(CRAWL, C_TENT, 0xFF4A2E6E, 0xFFA87AD0, INK);
            case "z23_m1": return h(0xFF7A4AA0, 0xFF4A2E6E, 0xFFF2E27A).head(H_ROUND).horns().tail().size(0.75f).wpn(W_DAGGER);
            case "z23_m2": return new S(SPIRIT, S_HOOD, 0xFF2E6E7A, 0xFF1E4A52, 0xFF7FFFE0);
            case "z23_m3": return new S(SPIRIT, S_EYE, 0xFF5A3E8A, 0xFF8A5AD0, 0xFFF2E27A).glow();
            case "z23_boss": return new S(BLOB, L_MAW, 0xFF3E2A5E, 0xFF7A4AA0, 0xFFF2E27A).glow();
            // 24 지옥 입구
            case "z24_m0": return h(0xFFC8483C, 0xFF6E2A28, 0xFFF2C14E).head(H_ROUND).horns().tail().size(0.75f).wpn(W_SPEAR);
            case "z24_m1": return new S(BEAST, B_WOLF, 0xFF2E2226, 0xFFE0662E, 0xFFF2A65E).glow();
            case "z24_m2": return h(0xFFE8B4C8, 0xFF6E2A4A, 0xFFF2C14E).head(H_ROUND).horns().wings(WG_BAT).tail().robe();
            case "z24_m3": return h(0xFFB8483A, 0xFF4A3A3A, 0xFFF2C14E).head(H_HELM).horns().armor().wpn(W_SPEAR);
            case "z24_boss": return h(0xFFA43C3C, 0xFF2A1E26, 0xFFF2C14E).head(H_ROUND).horns().wings(WG_BAT).crown().cape().bulk().wpn(W_SWORD);
            // 25 지옥 심층
            case "z25_m0": return h(0xFF4A2A2E, 0xFF2E1E22, 0xFFE0662E).head(H_HELM).horns().armor().cape().wpn(W_SWORD);
            case "z25_m1": return h(0xFF2E2226, 0xFF5A2A26, 0xFFE0662E).head(H_ROUND).horns().wings(WG_BAT).bulk().wpn(W_AXE).glow();
            case "z25_m2": return h(0xFFE6C8A8, 0xFF6E2E1E, 0xFFE0662E).head(H_ROUND).hat(HAT_WITCH).robe().wpn(W_STAFF).glow();
            case "z25_m3": return h(0xFF8A4A4A, 0xFF5C5F6E, 0xFFF2C14E).head(H_ROUND).horns().bulk().chains();
            case "z25_boss": return h(0xFF5A1E2A, 0xFF1E1418, 0xFFE0662E).head(H_ROUND).horns().wings(WG_BAT).crown().cape().bulk().wpn(W_SCYTHE).glow();
            // 26 용의 둥지
            case "z26_m0": return new S(DRAGON, 0, 0xFFD8D0BE, 0xFFB8AE9A, 0xFF7FFFE0).bones();
            case "z26_m1": return new S(SPIRIT, S_ELEM, 0xFF5AA08A, 0xFF9AD8C0, 0xFFF2E27A).horns();
            case "z26_m2": return h(0xFFB8703A, 0xFF7A3A2A, 0xFFF2C14E).head(H_LIZARD).horns().wings(WG_BAT).tail().wpn(W_SWORD);
            case "z26_m3": return h(GOLD, 0xFF8A6A2E, 0xFFE0463C).head(H_HELM).horns().armor().bulk().wpn(W_SPEAR);
            case "z26_boss": return new S(DRAGON, 0, 0xFF8AA0C8, 0xFFE6EEF6, 0xFFF2C14E).horns().crown();
            // 27 썩은 숲
            case "z27_m0": return h(0xFF9AB07A, 0xFF5A6E3E, 0xFFF2C14E).head(H_ELF).robe().wpn(W_STAFF);
            case "z27_m1": return new S(PLANT, P_TREE, 0xFF5A4A3A, 0xFF6E7A3E, 0xFFC8E05A);
            case "z27_m2": return new S(SPIRIT, S_GHOST, 0xFF8AB05A, 0xFF5E8A3E, INK).drips();
            case "z27_m3": return new S(PLANT, P_FLOWER, 0xFF6E3A5A, 0xFF3E5A3A, CREAM);
            case "z27_boss": return new S(DRAGON, 0, 0xFF4A5A3A, 0xFF8A9A5A, 0xFFC8E05A).horns();
            // 28 신전 폐허
            case "z28_m0": return h(0xFFE6D2C0, 0xFF8A8A9A, 0xFFE0463C).head(H_ROUND).wings(WG_FEATHER).halo().robe().wpn(W_SPEAR);
            case "z28_m1": return new S(THING, T_GOLEM, 0xFFE6E2D8, 0xFFC8C2B4, 0xFFF2C14E);
            case "z28_m2": return h(0xFFB8483A, GOLD, 0xFFF2C14E).head(H_HELM).armor().bulk().cape().wpn(W_AXE);
            case "z28_m3": return h(0xFFF0D8B8, GOLD, 0xFF7FE0FF).head(H_ROUND).wings(WG_FEATHER).halo().robe().wpn(W_SWORD);
            case "z28_boss": return h(0xFF8A7A5A, 0xFF5A4A2E, 0xFFF2C14E).head(H_HELM).crown().wings(WG_FEATHER).armor().cape().bulk().wpn(W_SWORD);
            // 29 종말
            case "z29_m0": return h(0xFF2A2A36, 0xFF1E1E28, 0xFFE0463C).head(H_HELM).horns().armor().cape().wpn(W_SWORD);
            case "z29_m1": return new S(SPIRIT, S_HOOD, 0xFF3E2A5E, 0xFF2A1E3E, 0xFFC77DFF).glow();
            case "z29_m2": return new S(BLOB, L_MAW, 0xFF2E5E6E, 0xFF5AA0A8, 0xFFF2E27A).size(0.85f);
            case "z29_m3": return new S(SPIRIT, S_EYE, 0xFF2A2E5E, 0xFF4A4E8A, 0xFFF2E27A).glow();
            case "z29_boss": return h(0xFF3E1E4A, 0xFF1E1426, 0xFFC77DFF).head(H_ROUND).horns().wings(WG_BAT).crown().cape().bulk().wpn(W_SCYTHE).glow();
            default: return null;
        }
    }

    static Bitmap draw(String key) {
        S s = spec(key);
        if (s == null) return null;
        // 넓은 판에 그린 뒤, 예전 도트처럼 판을 고르게 채우도록 맞춰 옮겨 담는다(작은 몹도 너무 작아지지 않게)
        int big = BOX * 2;
        Bitmap raw = Bitmap.createBitmap(big, big, Bitmap.Config.ARGB_8888);
        Kiri.Sheet k = new Kiri.Sheet(new Canvas(raw), BOX / 64f);
        float x = big * 0.5f, y = big * 0.8f;
        if (s.glow) aura(k, s, x, y);
        switch (s.type) {
            case HUMAN: human(k, s, x, y); break;
            case BEAST: beast(k, s, x, y); break;
            case FLYER: flyer(k, s, x, y); break;
            case DRAGON: dragon(k, s, x, y); break;
            case SPIRIT: spirit(k, s, x, y); break;
            case PLANT: plant(k, s, x, y); break;
            case CRAWL: crawl(k, s, x, y); break;
            case BLOB: blob(k, s, x, y); break;
            default: thing(k, s, x, y); break;
        }
        int[] px = new int[big * big];
        raw.getPixels(px, 0, big, 0, 0, big, big);
        int l = big, t = big, r = 0, bt = 0;
        for (int yy = 0; yy < big; yy++) for (int xx = 0; xx < big; xx++) if ((px[yy * big + xx] >>> 24) > 24) {
            if (xx < l) l = xx; if (xx > r) r = xx; if (yy < t) t = yy; if (yy > bt) bt = yy;
        }
        Bitmap b = Bitmap.createBitmap(BOX, BOX, Bitmap.Config.ARGB_8888);
        if (r > l && bt > t) {
            float want = BOX * (0.6f + 0.32f * Math.min(1, s.size));
            float sc = Math.min(want / (bt - t + 1), BOX * 0.96f / (r - l + 1));
            float cx = (l + r) / 2f;
            Canvas c = new Canvas(b);
            c.translate(BOX / 2f, BOX * 0.97f);
            c.scale(sc, sc);
            c.translate(-cx, -(bt + 1));
            c.drawBitmap(raw, 0, 0, new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG));
        }
        raw.recycle();
        k.grain(b);
        return b;
    }

    // ───────────────────────────── 공통 조각

    static int dk(int c) { return Paper.shade(c, 0.78f); }
    static int lt(int c) { return Paper.shade(c, 1.18f); }

    /** 뒤에 번지는 기운(반투명 종이 두 장) */
    static void aura(Kiri.Sheet k, S s, float x, float y) {
        float u = k.u;
        int c = s.c3 == INK ? s.c2 : s.c3;
        float top = s.type == BLOB ? 34 : 52;
        k.oval(x - 22 * u, y - top * u, x + 22 * u, y + 2 * u, (c & 0xFFFFFF) | 0x2E000000, 0);
        k.oval(x - 16 * u, y - (top - 6) * u, x + 16 * u, y - 2 * u, (c & 0xFFFFFF) | 0x30000000, 0);
    }

    /** 왼쪽 보는 두 눈 */
    static void eyes(Kiri.Sheet k, float x, float y, float r, float gap, int col) {
        k.hole(x, y, r, INK);
        k.hole(x + gap, y, r, INK);
        if (col != INK) { k.dot(x, y, r * 0.5f, col); k.dot(x + gap, y, r * 0.5f, col); }
        else { k.dot(x - r * 0.3f, y - r * 0.35f, r * 0.32f, CREAM); k.dot(x + gap - r * 0.3f, y - r * 0.35f, r * 0.32f, CREAM); }
    }

    static void horns(Kiri.Sheet k, float hx, float hy, float r, int col) {
        float u = k.u;
        k.poly(col, 1.5f, hx - r * 0.7f, hy - r * 0.5f, hx - r * 1.3f, hy - r * 1.6f, hx - r * 0.2f, hy - r * 0.85f);
        k.poly(dk(col), 1.5f, hx + r * 0.5f, hy - r * 0.6f, hx + r * 1.1f, hy - r * 1.7f, hx + r * 0.9f, hy - r * 0.4f);
    }

    static void crown(Kiri.Sheet k, float hx, float top, float w) {
        k.poly(GOLD, 1.5f, hx - w, top + w * 0.6f, hx - w, top - w * 0.3f, hx - w * 0.5f, top + w * 0.15f, hx, top - w * 0.5f, hx + w * 0.5f, top + w * 0.15f, hx + w, top - w * 0.3f, hx + w, top + w * 0.6f);
        k.dot(hx, top + w * 0.25f, w * 0.16f, 0xFFE0463C);
    }

    static void halo(Kiri.Sheet k, float hx, float hy, float w) {
        Path ring = new Path();
        ring.addOval(new RectF(hx - w, hy - w * 0.32f, hx + w, hy + w * 0.32f), Path.Direction.CW);
        Path in = new Path();
        in.addOval(new RectF(hx - w * 0.75f, hy - w * 0.2f, hx + w * 0.75f, hy + w * 0.2f), Path.Direction.CW);
        ring.op(in, Path.Op.DIFFERENCE);
        k.sheet(ring, 0xFFF2CB5E, 2);
    }

    static void wings(Kiri.Sheet k, int type, float x, float y, float span, int col) {
        float u = k.u;
        for (int side = 0; side < 2; side++) {
            float d = side == 0 ? 1 : -1, sx = x + d * 3 * u;
            int cc = side == 0 ? dk(col) : col;
            Path w = new Path();
            if (type == WG_BAT) {
                w.moveTo(sx, y);
                w.lineTo(sx + d * span * 0.5f, y - span * 0.55f);
                w.lineTo(sx + d * span, y - span * 0.35f);
                w.quadTo(sx + d * span * 0.82f, y - span * 0.05f, sx + d * span * 0.72f, y + span * 0.08f);
                w.quadTo(sx + d * span * 0.58f, y - span * 0.05f, sx + d * span * 0.45f, y + span * 0.12f);
                w.quadTo(sx + d * span * 0.3f, y, sx + d * span * 0.18f, y + span * 0.18f);
                w.close();
            } else if (type == WG_FEATHER) {
                w.moveTo(sx, y);
                w.cubicTo(sx + d * span * 0.3f, y - span * 0.7f, sx + d * span * 0.9f, y - span * 0.7f, sx + d * span, y - span * 0.45f);
                w.lineTo(sx + d * span * 0.78f, y - span * 0.3f);
                w.lineTo(sx + d * span * 0.88f, y - span * 0.12f);
                w.lineTo(sx + d * span * 0.6f, y - span * 0.04f);
                w.lineTo(sx + d * span * 0.66f, y + span * 0.14f);
                w.quadTo(sx + d * span * 0.3f, y + span * 0.12f, sx, y + span * 0.1f);
                w.close();
            } else {
                w.addOval(new RectF(Math.min(sx, sx + d * span), y - span * 0.45f, Math.max(sx, sx + d * span), y + span * 0.05f), Path.Direction.CW);
                cc = (CREAM & 0xFFFFFF) | 0xB0000000;
            }
            k.sheet(w, cc, 2);
        }
    }

    // ───────────────────────────── 사람형

    static void human(Kiri.Sheet k, S s, float x, float y) {
        float u = k.u, b = s.bulk ? 1.3f : 1f;
        float bodyTop = y - 30 * u * b, hy = bodyTop - 9 * u;
        int skin = s.c1, cloth = s.c2;
        if (s.wings != WG_NONE) wings(k, s.wings, x + 2 * u, bodyTop + 6 * u, 26 * u * b, s.wings == WG_FEATHER && s.halo ? 0xFFF0EAE0 : s.wings == WG_FEATHER ? 0xFFE6E0D4 : dk(skin));
        if (s.cape) k.poly(dk(cloth), 2.5f, x - 5 * u * b, bodyTop + 2 * u, x + 7 * u * b, bodyTop + 2 * u, x + 15 * u * b, y - 2 * u, x - 2 * u, y - 1 * u);
        if (s.tail) {
            Path t = new Path();
            t.moveTo(x + 6 * u, y - 12 * u);
            t.quadTo(x + 22 * u, y - 10 * u, x + 20 * u, y - 24 * u);
            t.lineTo(x + 23 * u, y - 23 * u);
            t.quadTo(x + 25 * u, y - 6 * u, x + 6 * u, y - 8 * u);
            t.close();
            k.sheet(t, s.head == H_LIZARD ? skin : dk(skin), 1.5f);
        }
        // 무기는 앞(왼쪽) 손에, 몸보다 뒤에 그려 손이 덮는다
        float hx = x - 10 * u * b, hyHand = y - 18 * u * b;
        weapon(k, s, hx, hyHand);
        // 다리
        if (!s.robe) {
            int leg = s.armor ? dk(cloth) : s.head == H_SKULL ? BONE : dk(skin);
            k.rrect(x - 7 * u * b, y - 15 * u * b, x - 1.5f * u, y - 2 * u, 2 * u, leg, 1.5f);
            k.rrect(x + 1.5f * u, y - 15 * u * b, x + 7 * u * b, y - 2 * u, 2 * u, leg, 1.5f);
            k.rrect(x - 9 * u * b, y - 5 * u, x - 0.5f * u, y, 2 * u, dk(leg), 1.2f);
            k.rrect(x + 1 * u, y - 5 * u, x + 8 * u * b, y, 2 * u, dk(leg), 1.2f);
        }
        // 몸
        Path body = new Path();
        if (s.robe) {
            body.moveTo(x - 9 * u * b, bodyTop);
            body.quadTo(x, bodyTop - 3 * u, x + 9 * u * b, bodyTop);
            body.lineTo(x + 13 * u * b, y);
            body.lineTo(x - 13 * u * b, y);
            body.close();
        } else {
            body.moveTo(x - 10 * u * b, bodyTop);
            body.quadTo(x, bodyTop - 3 * u, x + 10 * u * b, bodyTop);
            body.lineTo(x + 9 * u * b, y - 13 * u * b);
            body.quadTo(x, y - 10 * u * b, x - 9 * u * b, y - 13 * u * b);
            body.close();
        }
        boolean bare = s.head == H_ORC || s.head == H_GOBLIN || s.head == H_BULL || (s.horns && !s.armor && !s.robe && s.hat == HAT_NONE && s.head == H_ROUND);
        k.sheet(body, s.head == H_SKULL && !s.robe ? INK : bare ? skin : cloth, 2.5f);
        if (s.head == H_SKULL && !s.robe) {   // 갈비뼈
            for (int i = 0; i < 3; i++) k.rrect(x - 7 * u, bodyTop + 3 * u + i * 4.5f * u, x + 7 * u, bodyTop + 5.4f * u + i * 4.5f * u, 1.2f * u, BONE, 1);
        }
        if (bare && !s.robe) k.poly(cloth, 1.5f, x - 9 * u * b, y - 16 * u * b, x + 9 * u * b, y - 16 * u * b, x + 7 * u * b, y - 8 * u, x - 7 * u * b, y - 8 * u);   // 허리 천
        if (s.armor) {
            k.oval(x - 13 * u * b, bodyTop - 3 * u, x - 3 * u, bodyTop + 5 * u, cloth, 2);
            k.oval(x + 3 * u, bodyTop - 3 * u, x + 13 * u * b, bodyTop + 5 * u, cloth, 2);
            k.poly(lt(cloth), 0.8f, x - 1.2f * u, bodyTop + 1 * u, x + 1.2f * u, bodyTop + 1 * u, x + 1.2f * u, y - 14 * u * b, x - 1.2f * u, y - 14 * u * b);
        }
        if (s.robe) k.poly(s.head == H_SKULL ? GOLD : lt(cloth), 0.8f, x - 1.5f * u, bodyTop + 2 * u, x + 1.5f * u, bodyTop + 2 * u, x + 2.5f * u, y - 1 * u, x - 2.5f * u, y - 1 * u);
        if (s.stripes) for (int i = 0; i < 3; i++) k.dot(x - 4 * u + i * 4 * u, bodyTop + 6 * u + (i % 2) * 3 * u, 1.3f * u, dk(skin));
        if (s.chains) {
            for (int i = 0; i < 6; i++) {
                float cx = x - 10 * u * b + i * 4 * u * b, cy = bodyTop + 4 * u + i * 2.5f * u;
                Path ring = new Path();
                ring.addOval(new RectF(cx - 2.2f * u, cy - 1.4f * u, cx + 2.2f * u, cy + 1.4f * u), Path.Direction.CW);
                Path in = new Path();
                in.addOval(new RectF(cx - 1.2f * u, cy - 0.6f * u, cx + 1.2f * u, cy + 0.6f * u), Path.Direction.CW);
                ring.op(in, Path.Op.DIFFERENCE);
                k.sheet(ring, 0xFF9AA0AE, 1);
            }
        }
        // 앞 손
        int handC = s.armor ? dk(cloth) : s.head == H_SKULL ? BONE : skin;
        k.circle(hx, hyHand, 2.8f * u * b, handC, 1.2f);
        if (s.head == H_ROUND && s.c3 == 0xFFE0463C && s.weapon == W_NONE && !s.cape) {   // 좀비: 두 팔을 앞으로
            k.rrect(x - 16 * u, bodyTop + 3 * u, x - 2 * u, bodyTop + 7 * u, 2 * u, skin, 1.5f);
            k.rrect(x - 17 * u, bodyTop + 8 * u, x - 3 * u, bodyTop + 12 * u, 2 * u, dk(skin), 1.5f);
        }
        head(k, s, x - 1 * u, hy, 9.5f * u * (s.bulk ? 1.15f : 1));
    }

    static void head(Kiri.Sheet k, S s, float hx, float hy, float r) {
        float u = k.u;
        int skin = s.c1;
        switch (s.head) {
            case H_HOOD: {
                Path hood = new Path();
                hood.moveTo(hx - r * 1.15f, hy + r * 0.9f);
                hood.quadTo(hx - r * 1.3f, hy - r * 1.3f, hx + r * 0.2f, hy - r * 1.35f);
                hood.quadTo(hx + r * 1.4f, hy - r * 1.1f, hx + r * 1.2f, hy + r * 0.9f);
                hood.close();
                k.sheet(hood, s.c2, 2.5f);
                k.circle(hx - r * 0.15f, hy + r * 0.1f, r * 0.75f, 0xFF1E1A26, 1);
                k.dot(hx - r * 0.45f, hy, r * 0.13f, s.c3);
                k.dot(hx + r * 0.05f, hy, r * 0.13f, s.c3);
                break;
            }
            case H_HELM: {
                k.circle(hx, hy, r, s.c2, 2.5f);
                k.rrect(hx - r * 1.05f, hy - r * 0.15f, hx + r * 0.6f, hy + r * 0.2f, r * 0.1f, 0xFF1E1A26, 0.5f);
                k.dot(hx - r * 0.6f, hy + r * 0.02f, r * 0.14f, s.c3);
                k.dot(hx - r * 0.15f, hy + r * 0.02f, r * 0.14f, s.c3);
                k.poly(dk(s.c2), 0.6f, hx - r * 0.08f, hy - r, hx + r * 0.08f, hy - r, hx + r * 0.08f, hy - r * 0.2f, hx - r * 0.08f, hy - r * 0.2f);
                break;
            }
            case H_SKULL: {
                k.circle(hx, hy, r, BONE, 2.5f);
                k.rrect(hx - r * 0.75f, hy + r * 0.45f, hx + r * 0.4f, hy + r * 1.05f, r * 0.2f, BONE, 1.5f);
                k.hole(hx - r * 0.45f, hy, r * 0.28f, INK);
                k.hole(hx + r * 0.15f, hy, r * 0.28f, INK);
                k.dot(hx - r * 0.45f, hy, r * 0.1f, s.c3);
                k.dot(hx + r * 0.15f, hy, r * 0.1f, s.c3);
                break;
            }
            case H_SNOUT: case H_LIZARD: {
                if (s.head == H_SNOUT) {
                    k.poly(dk(skin), 1.5f, hx + r * 0.1f, hy - r * 0.6f, hx + r * 0.3f, hy - r * 1.6f, hx + r * 0.7f, hy - r * 0.5f);
                    k.poly(skin, 1.5f, hx - r * 0.5f, hy - r * 0.6f, hx - r * 0.5f, hy - r * 1.6f, hx + r * 0.05f, hy - r * 0.7f);
                }
                k.circle(hx, hy, r * 0.9f, skin, 2.5f);
                k.rrect(hx - r * 1.6f, hy - r * 0.1f, hx - r * 0.2f, hy + r * 0.65f, r * 0.3f, s.head == H_LIZARD ? lt(skin) : skin, 1.8f);
                k.dot(hx - r * 1.5f, hy + r * 0.05f, r * 0.15f, INK);
                eyes(k, hx - r * 0.55f, hy - r * 0.3f, r * 0.17f, r * 0.55f, s.c3 == INK ? INK : s.c3);
                if (s.head == H_LIZARD) for (int i = 0; i < 3; i++) k.poly(dk(skin), 0.8f, hx + r * (0.1f + i * 0.3f), hy - r * 0.8f + i * r * 0.15f, hx + r * (0.3f + i * 0.3f), hy - r * 1.25f + i * r * 0.2f, hx + r * (0.45f + i * 0.3f), hy - r * 0.7f + i * r * 0.15f);
                break;
            }
            case H_BULL: {
                k.circle(hx, hy, r, skin, 2.5f);
                k.oval(hx - r * 1.4f, hy - r * 0.05f, hx - r * 0.1f, hy + r * 0.8f, lt(skin), 1.8f);
                k.dot(hx - r * 1.1f, hy + r * 0.35f, r * 0.12f, INK);
                k.dot(hx - r * 0.6f, hy + r * 0.35f, r * 0.12f, INK);
                eyes(k, hx - r * 0.5f, hy - r * 0.35f, r * 0.17f, r * 0.6f, s.c3);
                k.poly(CREAM, 1.5f, hx - r * 0.6f, hy - r * 0.6f, hx - r * 1.8f, hy - r * 1.3f, hx - r * 0.2f, hy - r * 0.95f);
                k.poly(dk(CREAM), 1.5f, hx + r * 0.5f, hy - r * 0.7f, hx + r * 1.6f, hy - r * 1.4f, hx + r * 0.85f, hy - r * 0.4f);
                break;
            }
            case H_EYE: {
                k.circle(hx, hy, r * 1.05f, skin, 2.5f);
                k.circle(hx - r * 0.2f, hy - r * 0.1f, r * 0.5f, CREAM, 1);
                k.hole(hx - r * 0.35f, hy - r * 0.1f, r * 0.26f, INK);
                k.dot(hx - r * 0.45f, hy - r * 0.2f, r * 0.08f, CREAM);
                k.rrect(hx - r * 0.7f, hy + r * 0.5f, hx + r * 0.2f, hy + r * 0.7f, r * 0.1f, dk(skin), 0.5f);
                break;
            }
            case H_MUMMY: {
                k.circle(hx, hy, r, skin, 2.5f);
                for (int i = 0; i < 4; i++) k.rrect(hx - r, hy - r * 0.75f + i * r * 0.45f, hx + r, hy - r * 0.6f + i * r * 0.45f, r * 0.05f, dk(skin), 0.3f);
                k.hole(hx - r * 0.45f, hy - r * 0.05f, r * 0.17f, INK);
                k.dot(hx - r * 0.45f, hy - r * 0.05f, r * 0.1f, s.c3);
                break;
            }
            default: {
                if (s.head == H_GOBLIN || s.head == H_ELF) {
                    float L = s.head == H_ELF ? 1.9f : 1.7f;
                    k.poly(skin, 1.5f, hx - r * 0.6f, hy - r * 0.2f, hx - r * L, hy - r * 0.8f, hx - r * 0.7f, hy + r * 0.3f);
                    k.poly(dk(skin), 1.5f, hx + r * 0.6f, hy - r * 0.2f, hx + r * L, hy - r * 0.9f, hx + r * 0.7f, hy + r * 0.3f);
                }
                if (s.hat == HAT_WITCH || s.head == H_ELF || s.head == H_ROUND && (s.halo || s.robe)) {   // 긴 머리카락(뒤)
                    int hair = s.c2 == 0xFF6E2E1E ? 0xFFB8483A : s.head == H_ELF ? 0xFFE6E2D8 : s.halo ? 0xFFE6D290 : dk(s.c2);
                    k.circle(hx + r * 0.1f, hy - r * 0.05f, r * 1.05f, hair, 2);
                    k.rrect(hx - r * 0.2f, hy, hx + r * 1.05f, hy + r * 1.5f, r * 0.4f, hair, 1.5f);
                }
                k.circle(hx, hy, r, skin, 2.5f);
                eyes(k, hx - r * 0.55f, hy - r * 0.05f, r * 0.17f, r * 0.55f, s.c3);
                if (s.head == H_ORC || s.tusks) {
                    k.poly(CREAM, 1, hx - r * 0.75f, hy + r * 0.55f, hx - r * 0.6f, hy + r * 0.1f, hx - r * 0.45f, hy + r * 0.55f);
                    k.poly(CREAM, 1, hx - r * 0.05f, hy + r * 0.55f, hx + r * 0.1f, hy + r * 0.1f, hx + r * 0.25f, hy + r * 0.55f);
                }
                if (s.head == H_GOBLIN) k.poly(dk(skin), 0.8f, hx - r * 1.05f, hy + r * 0.05f, hx - r * 1.5f, hy + r * 0.3f, hx - r * 0.85f, hy + r * 0.35f);
                if (s.head == H_ROUND && s.c1 == 0xFFE6E0E8) k.poly(CREAM, 0.6f, hx - r * 0.55f, hy + r * 0.45f, hx - r * 0.45f, hy + r * 0.8f, hx - r * 0.35f, hy + r * 0.45f);   // 흡혈귀 송곳니
                break;
            }
        }
        if (s.horns && s.head != H_BULL) horns(k, hx, hy, r, s.c1 == 0xFFF0F2F4 ? 0xFFC8D4DC : CREAM);
        switch (s.hat) {
            case HAT_PIRATE:
                k.poly(0xFF2A2430, 2, hx - r * 1.5f, hy - r * 0.55f, hx + r * 1.4f, hy - r * 0.55f, hx + r * 0.8f, hy - r * 1.6f, hx - r * 0.9f, hy - r * 1.6f);
                k.dot(hx - r * 0.1f, hy - r * 1.05f, r * 0.2f, BONE);
                break;
            case HAT_WITCH:
                k.poly(dk(s.c2), 2, hx - r * 1.6f, hy - r * 0.55f, hx + r * 1.5f, hy - r * 0.55f, hx + r * 1.2f, hy - r * 0.85f, hx + r * 0.9f, hy - r * 2.6f, hx - r * 0.7f, hy - r * 0.9f);
                break;
            case HAT_MITRE:
                k.poly(CREAM, 2, hx - r * 0.85f, hy - r * 0.55f, hx + r * 0.85f, hy - r * 0.55f, hx + r * 0.7f, hy - r * 1.7f, hx, hy - r * 2.2f, hx - r * 0.7f, hy - r * 1.7f);
                k.poly(GOLD, 0.6f, hx - r * 0.12f, hy - r * 0.6f, hx + r * 0.12f, hy - r * 0.6f, hx + r * 0.12f, hy - r * 2, hx - r * 0.12f, hy - r * 2);
                break;
            case HAT_TURBAN:
                k.oval(hx - r * 1.1f, hy - r * 1.3f, hx + r * 1.1f, hy - r * 0.25f, s.type == SPIRIT ? 0xFFB43C3C : 0xFFF0E2C6, 2);
                k.dot(hx - r * 0.6f, hy - r * 0.75f, r * 0.18f, 0xFF3A6EB0);
                break;
        }
        if (s.crown) crown(k, hx, hy - r * (s.hat == HAT_MITRE ? 2.3f : 1.25f), r * 0.75f);
        if (s.halo) halo(k, hx, hy - r * 1.55f, r * 0.85f);
    }

    static void weapon(Kiri.Sheet k, S s, float hx, float hy) {
        float u = k.u;
        Canvas c = k.c;
        c.save();
        switch (s.weapon) {
            case W_CLUB:
                c.rotate(-25, hx, hy);
                k.rrect(hx - 3.2f * u, hy - 26 * u, hx + 3.2f * u, hy + 4 * u, 3 * u, 0xFF8A5E3A, 2);
                k.dot(hx - 1.2f * u, hy - 20 * u, 0.9f * u, 0xFF5A3D2B);
                k.dot(hx + 1.2f * u, hy - 14 * u, 0.9f * u, 0xFF5A3D2B);
                break;
            case W_SWORD: case W_DAGGER: {
                float len = s.weapon == W_DAGGER ? 12 : 24;
                c.rotate(-28, hx, hy);
                k.rrect(hx - 1.4f * u, hy - 2 * u, hx + 1.4f * u, hy + 4 * u, 1 * u, 0xFF5A3D2B, 1.2f);
                k.rrect(hx - 4.5f * u, hy - 3.5f * u, hx + 4.5f * u, hy - 1.5f * u, 0.8f * u, GOLD, 1.2f);
                k.poly(0xFFD8DCE2, 2, hx - 1.5f * u, hy - 3.5f * u, hx + 1.5f * u, hy - 3.5f * u, hx + 1.5f * u, hy - len * u, hx, hy - (len + 4) * u, hx - 1.5f * u, hy - len * u);
                break;
            }
            case W_BOW: {
                Path bow = new Path();
                bow.moveTo(hx + 1 * u, hy - 15 * u);
                bow.quadTo(hx - 10 * u, hy, hx + 1 * u, hy + 15 * u);
                bow.quadTo(hx - 7 * u, hy, hx + 1 * u, hy - 15 * u);
                bow.close();
                k.sheet(bow, 0xFF8A5E3A, 2);
                k.rrect(hx + 0.6f * u, hy - 15 * u, hx + 1.2f * u, hy + 15 * u, 0.2f * u, CREAM, 0);
                break;
            }
            case W_STAFF:
                c.rotate(-10, hx, hy);
                k.rrect(hx - 1.3f * u, hy - 28 * u, hx + 1.3f * u, hy + 12 * u, 1.2f * u, 0xFF6E4A30, 1.8f);
                k.circle(hx, hy - 30 * u, 4 * u, s.c3, 2);
                k.circle(hx, hy - 30 * u, 6 * u, (s.c3 & 0xFFFFFF) | 0x50000000, 0);
                break;
            case W_AXE:
                c.rotate(-22, hx, hy);
                k.rrect(hx - 1.6f * u, hy - 26 * u, hx + 1.6f * u, hy + 5 * u, 1.4f * u, 0xFF6E4A30, 2);
                Path b = new Path();
                b.moveTo(hx - 1 * u, hy - 24 * u);
                b.quadTo(hx - 15 * u, hy - 30 * u, hx - 14 * u, hy - 17 * u);
                b.quadTo(hx - 13 * u, hy - 10 * u, hx - 1 * u, hy - 14 * u);
                b.close();
                k.sheet(b, 0xFFB7BCC6, 2.5f);
                break;
            case W_SPEAR:
                c.rotate(-18, hx, hy);
                k.rrect(hx - 1.1f * u, hy - 30 * u, hx + 1.1f * u, hy + 12 * u, 1 * u, 0xFF8A6A48, 1.8f);
                k.poly(0xFFD8DCE2, 2, hx - 3 * u, hy - 29 * u, hx, hy - 39 * u, hx + 3 * u, hy - 29 * u, hx, hy - 27 * u);
                break;
            case W_SCYTHE: {
                c.rotate(-8, hx, hy);
                k.rrect(hx - 1.2f * u, hy - 32 * u, hx + 1.2f * u, hy + 12 * u, 1 * u, 0xFF4A3A30, 1.8f);
                Path bl = new Path();
                bl.moveTo(hx, hy - 32 * u);
                bl.quadTo(hx - 14 * u, hy - 36 * u, hx - 22 * u, hy - 24 * u);
                bl.quadTo(hx - 12 * u, hy - 30 * u, hx, hy - 28 * u);
                bl.close();
                k.sheet(bl, 0xFFC8CCD6, 2.5f);
                break;
            }
            default: break;
        }
        c.restore();
    }

    // ───────────────────────────── 짐승

    static void beast(Kiri.Sheet k, S s, float x, float y) {
        float u = k.u;
        int c1 = s.c1;
        float by = y - 15 * u;   // 몸통 가운데
        if (s.wings != WG_NONE) wings(k, s.wings, x + 4 * u, by - 6 * u, 24 * u, s.c2);
        // 꼬리
        if (s.type == BEAST && s.sub != B_BOAR) {
            Path t = new Path();
            t.moveTo(x + 14 * u, by - 3 * u);
            if (s.sub == B_HORSE || s.sub == B_LION) {
                t.quadTo(x + 24 * u, by, x + 22 * u, by + 10 * u);
                t.lineTo(x + 18 * u, by + 9 * u);
                t.quadTo(x + 19 * u, by + 2 * u, x + 13 * u, by + 1 * u);
            } else {
                t.quadTo(x + 26 * u, by - 10 * u, x + 26 * u, by - 18 * u);
                t.quadTo(x + 22 * u, by - 8 * u, x + 13 * u, by + 1 * u);
            }
            t.close();
            k.sheet(t, s.sub == B_HORSE ? s.c2 : dk(c1), 1.5f);
        }
        // 다리(뒤 둘은 어둡게)
        float lg = s.sub == B_HORSE ? 15 : 12;
        k.rrect(x - 10 * u, by, x - 6 * u, by + lg * u * 0.0f + (y - by), 1.5f * u, dk(c1), 1.2f);
        k.rrect(x + 9 * u, by, x + 13 * u, y, 1.5f * u, dk(c1), 1.2f);
        // 몸통
        k.oval(x - 15 * u, by - 9 * u, x + 16 * u, by + 7 * u, c1, 2.5f);
        if (s.sub == B_BOAR || s.sub == B_LION) k.oval(x - 15 * u, by - 11 * u, x + 4 * u, by + 5 * u, s.sub == B_LION ? Paper.shade(c1, 0.85f) : dk(c1), 1.5f);   // 갈기·등털
        k.oval(x - 8 * u, by - 1 * u, x + 10 * u, by + 7 * u, s.c2 == 0 ? c1 : (s.sub == B_EAGLE ? c1 : Paper.shade(c1, 1.1f)), 0.5f);
        k.rrect(x - 13 * u, by, x - 9 * u, y, 1.5f * u, c1, 1.5f);
        k.rrect(x + 5 * u, by, x + 9 * u, y, 1.5f * u, c1, 1.5f);
        if (s.sub == B_EAGLE) {   // 앞발은 새 발톱
            k.poly(GOLD, 0.8f, x - 15 * u, y, x - 13 * u, y - 3 * u, x - 9 * u, y - 3 * u, x - 8 * u, y);
        }
        // 머리(여럿이면 뒤에서 앞으로)
        for (int i = s.heads - 1; i >= 0; i--) {
            float ox = s.heads > 1 ? (i - 1) * -5 * u : 0, oy = s.heads > 1 ? (i == 1 ? -6 * u : i == 0 ? 2 * u : -1 * u) : 0;
            beastHead(k, s, x - 16 * u + ox + (s.heads > 1 ? 2 * u : 0), by - 9 * u + oy, i > 0 && s.heads > 1);
        }
        if (s.crown) crown(k, x - 18 * u, by - 22 * u, 5 * u);
        if (s.lightning) bolt(k, x + 14 * u, by - 22 * u, 1.0f);
    }

    static void beastHead(Kiri.Sheet k, S s, float hx, float hy, boolean back) {
        float u = k.u, r = 7 * u;
        int c1 = back ? dk(s.c1) : s.c1;
        switch (s.sub) {
            case B_WOLF:
                k.poly(c1, 1.5f, hx - 1 * u, hy - 5 * u, hx + 1 * u, hy - 13 * u, hx + 4 * u, hy - 5 * u);
                k.poly(dk(c1), 1.5f, hx + 3 * u, hy - 5 * u, hx + 6 * u, hy - 12 * u, hx + 7 * u, hy - 3 * u);
                k.circle(hx + 2 * u, hy, r, c1, 2.2f);
                k.poly(s.c2 == 0 ? c1 : (s.c2 == 0xFFE0662E ? c1 : lt(c1)), 1.8f, hx - 2 * u, hy - 2 * u, hx - 12 * u, hy + 1 * u, hx - 11 * u, hy + 4 * u, hx - 1 * u, hy + 5 * u);
                k.dot(hx - 11.5f * u, hy + 1.5f * u, 1.2f * u, INK);
                eyes(k, hx - 2 * u, hy - 2 * u, 1.3f * u, 4 * u, s.c3);
                if (s.c2 == 0xFFE0662E) k.poly((0xFFE0662E & 0xFFFFFF) | 0xB0000000, 0, hx + 4 * u, hy - 6 * u, hx + 8 * u, hy - 14 * u, hx + 9 * u, hy - 5 * u);   // 지옥견 불꽃
                break;
            case B_BOAR:
                k.circle(hx + 2 * u, hy + 1 * u, r, c1, 2.2f);
                k.poly(dk(c1), 1.5f, hx + 3 * u, hy - 5 * u, hx + 6 * u, hy - 11 * u, hx + 8 * u, hy - 3 * u);
                k.oval(hx - 8 * u, hy, hx - 1 * u, hy + 6 * u, Paper.shade(c1, 1.25f), 1.5f);
                k.dot(hx - 6 * u, hy + 3 * u, 0.9f * u, INK);
                k.dot(hx - 3.5f * u, hy + 3 * u, 0.9f * u, INK);
                k.poly(CREAM, 1, hx - 4 * u, hy + 5 * u, hx - 7 * u, hy, hx - 2 * u, hy + 4 * u);
                eyes(k, hx - 1 * u, hy - 2 * u, 1.2f * u, 4 * u, INK);
                break;
            case B_HORSE:
                k.rrect(hx - 9 * u, hy - 4 * u, hx + 6 * u, hy + 5 * u, 4 * u, c1, 2.2f);
                k.poly(s.c2, 1.5f, hx + 2 * u, hy - 7 * u, hx + 12 * u, hy - 2 * u, hx + 10 * u, hy + 8 * u, hx + 5 * u, hy + 4 * u);   // 갈기
                k.poly(c1, 1.2f, hx + 1 * u, hy - 4 * u, hx + 3 * u, hy - 10 * u, hx + 5 * u, hy - 4 * u);
                if (s.horn1) k.poly(0xFFE6D2FF, 1.5f, hx - 4 * u, hy - 4 * u, hx - 8 * u, hy - 15 * u, hx - 1.5f * u, hy - 5 * u);
                eyes(k, hx - 3 * u, hy - 1 * u, 1.2f * u, 0, s.c3);
                k.dot(hx - 8 * u, hy + 2.5f * u, 0.8f * u, INK);
                break;
            case B_EAGLE:
                k.poly(s.c2, 1.5f, hx + 2 * u, hy - 5 * u, hx + 10 * u, hy - 10 * u, hx + 8 * u, hy - 2 * u);
                k.circle(hx + 2 * u, hy, r, s.c2, 2.2f);
                k.poly(GOLD, 1.5f, hx - 4 * u, hy - 2 * u, hx - 11 * u, hy + 1 * u, hx - 7 * u, hy + 3 * u, hx - 3 * u, hy + 3 * u);
                eyes(k, hx - 1 * u, hy - 2 * u, 1.3f * u, 0, INK);
                break;
            default: {   // 사자 몸 + 사람 얼굴(스핑크스)
                k.circle(hx + 1 * u, hy, r * 1.4f, Paper.shade(s.c1, 0.85f), 2.2f);   // 갈기
                k.circle(hx, hy, r * 0.95f, lt(s.c1), 2);
                k.poly(s.c2, 1.5f, hx - 6 * u, hy - 5 * u, hx + 6 * u, hy - 5 * u, hx + 9 * u, hy + 8 * u, hx + 4 * u, hy + 8 * u, hx + 3 * u, hy - 2 * u, hx - 3 * u, hy - 2 * u);   // 두건
                for (int i = 0; i < 2; i++) k.rrect(hx + 4 * u, hy + i * 3.5f * u, hx + 9 * u, hy + 1.3f * u + i * 3.5f * u, 0.3f * u, GOLD, 0.3f);
                eyes(k, hx - 3 * u, hy - 0.5f * u, 1.1f * u, 3.5f * u, INK);
                break;
            }
        }
    }

    static void bolt(Kiri.Sheet k, float x, float y, float sc) {
        float u = k.u * sc;
        k.poly(0xFFF2E27A, 2, x, y, x + 5 * u, y, x + 2 * u, y + 6 * u, x + 6 * u, y + 6 * u, x - 2 * u, y + 16 * u, x + 1 * u, y + 8 * u, x - 3 * u, y + 8 * u);
    }

    // ───────────────────────────── 날짐승

    static void flyer(Kiri.Sheet k, S s, float x, float y) {
        float u = k.u;
        float cy = y - 26 * u;
        k.oval(x - 8 * u, y - 3 * u, x + 8 * u, y + 1 * u, 0x33000000, 0);   // 땅 그림자
        int wingType = s.sub == F_BAT ? WG_BAT : s.sub == F_BEE ? WG_INSECT : WG_FEATHER;
        wings(k, wingType, x, cy - 2 * u, s.sub == F_BEE ? 14 * u : 22 * u, s.sub == F_BEE ? CREAM : s.sub == F_BAT ? dk(s.c1) : s.c2 == 0xFFF2D24E || s.c2 == 0xFFF2C14E ? s.c2 : dk(s.c1));
        if (s.sub == F_BIRD) {   // 꼬리깃
            k.poly(dk(s.c1), 1.5f, x + 6 * u, cy + 2 * u, x + 17 * u, cy + 8 * u, x + 15 * u, cy + 1 * u, x + 18 * u, cy - 2 * u, x + 7 * u, cy - 3 * u);
            if (s.glow) k.poly(s.c2, 1, x + 8 * u, cy, x + 20 * u, cy + 12 * u, x + 13 * u, cy + 1 * u);
        }
        if (s.sub == F_BEE) k.poly(INK, 1, x + 8 * u, cy + 1 * u, x + 15 * u, cy + 3 * u, x + 8 * u, cy + 5 * u);   // 침
        k.oval(x - 10 * u, cy - 9 * u, x + 10 * u, cy + 8 * u, s.c1, 2.5f);
        if (s.stripes || s.sub == F_BEE) {
            for (int i = 0; i < 2; i++) k.rrect(x - 1 * u + i * 5 * u, cy - 8 * u, x + 2 * u + i * 5 * u, cy + 7.5f * u, 1.2f * u, s.c2, 0.5f);
        }
        if (s.sub == F_BAT) {
            k.poly(s.c1, 1.2f, x - 8 * u, cy - 5 * u, x - 7 * u, cy - 14 * u, x - 3 * u, cy - 7 * u);
            k.poly(dk(s.c1), 1.2f, x + 1 * u, cy - 7 * u, x + 4 * u, cy - 14 * u, x + 5 * u, cy - 5 * u);
            k.oval(x - 6 * u, cy - 1 * u, x + 4 * u, cy + 6 * u, s.c2, 0.5f);
            eyes(k, x - 6 * u, cy - 3 * u, 1.5f * u, 4.5f * u, s.c3);
            k.poly(CREAM, 0.5f, x - 6 * u, cy + 1 * u, x - 5 * u, cy + 3.5f * u, x - 4 * u, cy + 1 * u);
        } else if (s.sub == F_BEE) {
            k.circle(x - 10 * u, cy - 1 * u, 5.5f * u, s.c1, 2);
            k.rrect(x - 10.5f * u, cy - 12 * u, x - 9.5f * u, cy - 5 * u, 0.5f * u, INK, 0.5f);
            k.dot(x - 10 * u, cy - 12 * u, 1.2f * u, INK);
            eyes(k, x - 13 * u, cy - 2 * u, 1.4f * u, 3.5f * u, INK);
        } else {
            k.oval(x - 5 * u, cy - 2 * u, x + 6 * u, cy + 7 * u, s.c2 == 0xFFF2D24E ? lt(s.c1) : s.c2, 0.5f);   // 가슴털
            k.poly(GOLD, 1.5f, x - 9 * u, cy - 5 * u, x - 15 * u, cy - 3 * u, x - 9 * u, cy - 1 * u);   // 부리
            eyes(k, x - 6 * u, cy - 5 * u, 1.4f * u, 0, s.c3 == 0xFFF2C14E || s.c3 == 0xFFF2D24E ? INK : s.c3);
            k.poly(dk(s.c1), 1, x - 2 * u, cy - 9 * u, x - 1 * u, cy - 14 * u, x + 2 * u, cy - 9 * u);   // 머리깃
        }
        if (s.lightning) bolt(k, x + 10 * u, cy - 22 * u, 0.9f);
        // 발
        if (s.sub != F_BEE) {
            k.rrect(x - 3 * u, cy + 7 * u, x - 2 * u, cy + 11 * u, 0.4f * u, GOLD, 0.5f);
            k.rrect(x + 2 * u, cy + 7 * u, x + 3 * u, cy + 11 * u, 0.4f * u, GOLD, 0.5f);
        }
    }

    // ───────────────────────────── 용

    static void dragon(Kiri.Sheet k, S s, float x, float y) {
        float u = k.u;
        int c1 = s.c1, belly = s.c2;
        float by = y - 15 * u;
        wings(k, WG_BAT, x + 4 * u, by - 10 * u, 28 * u, s.bones ? 0xB0C8BCA6 : dk(c1));
        // 꼬리
        Path t = new Path();
        t.moveTo(x + 10 * u, by - 2 * u);
        t.quadTo(x + 28 * u, by + 2 * u, x + 30 * u, by - 14 * u);
        t.lineTo(x + 34 * u, by - 16 * u);
        t.lineTo(x + 31 * u, by - 9 * u);
        t.quadTo(x + 28 * u, by + 8 * u, x + 8 * u, by + 5 * u);
        t.close();
        k.sheet(t, s.bones ? 0xFF2A2430 : dk(c1), 2);
        if (s.bones) for (int i = 0; i < 4; i++) k.circle(x + (12 + i * 5) * u, by + (1 - i * 1.5f) * u, 1.6f * u, c1, 1);
        k.rrect(x + 6 * u, by, x + 10 * u, y, 1.5f * u, dk(c1), 1.2f);
        k.rrect(x - 8 * u, by, x - 4 * u, y, 1.5f * u, dk(c1), 1.2f);
        if (s.bones) {
            k.oval(x - 12 * u, by - 9 * u, x + 13 * u, by + 6 * u, 0xFF2A2430, 2.5f);
            for (int i = 0; i < 4; i++) k.rrect(x - 8 * u + i * 5 * u, by - 8 * u, x - 6 * u + i * 5 * u, by + 5 * u, 1 * u, c1, 1);
            k.rrect(x - 11 * u, by - 9 * u, x + 12 * u, by - 6.5f * u, 1.2f * u, c1, 1);
        } else {
            k.oval(x - 12 * u, by - 9 * u, x + 13 * u, by + 6 * u, c1, 2.5f);
            k.oval(x - 9 * u, by - 2 * u, x + 8 * u, by + 6 * u, belly, 0.6f);
            for (int i = 0; i < 4; i++) k.poly(dk(c1), 0.8f, x - 6 * u + i * 5 * u, by - 8.5f * u, x - 4 * u + i * 5 * u, by - 12 * u, x - 2 * u + i * 5 * u, by - 8.5f * u);
        }
        k.rrect(x - 11 * u, by, x - 7 * u, y, 1.5f * u, s.bones ? c1 : c1, 1.5f);
        k.rrect(x + 3 * u, by, x + 7 * u, y, 1.5f * u, c1, 1.5f);
        // 목·머리
        for (int i = s.heads - 1; i >= 0; i--) {
            float ox = s.heads > 1 ? (i - 1) * 6 * u : 0, oy = s.heads > 1 ? (i == 1 ? -8 * u : 0) : 0;
            int nc = i > 0 && s.heads > 1 ? dk(c1) : c1;
            Path neck = new Path();
            neck.moveTo(x - 8 * u, by - 6 * u);
            neck.quadTo(x - 14 * u + ox, by - 14 * u + oy, x - 15 * u + ox, by - 22 * u + oy);
            neck.lineTo(x - 9 * u + ox, by - 23 * u + oy);
            neck.quadTo(x - 6 * u + ox, by - 12 * u + oy, x - 1 * u, by - 7 * u);
            neck.close();
            k.sheet(neck, s.bones ? 0xFF2A2430 : nc, 2);
            if (s.bones) for (int j = 0; j < 3; j++) k.circle(x - (6 + j * 3) * u + ox * j / 3f, by - (9 + j * 4.5f) * u + oy * j / 3f, 1.6f * u, c1, 1);
            float hx = x - 14 * u + ox, hy = by - 25 * u + oy;
            if (s.horns || s.bones || true) {
                k.poly(s.bones ? c1 : CREAM, 1.5f, hx + 2 * u, hy - 3 * u, hx + 8 * u, hy - 9 * u, hx + 5 * u, hy - 1 * u);
            }
            k.circle(hx + 1 * u, hy, 5.5f * u, nc, 2.2f);
            k.rrect(hx - 9 * u, hy - 1 * u, hx + 1 * u, hy + 4 * u, 2 * u, nc, 2);
            if (s.bones) { k.hole(hx, hy - 1 * u, 1.6f * u, INK); k.dot(hx, hy - 1 * u, 0.7f * u, s.c3); }
            else eyes(k, hx - 1 * u, hy - 1.5f * u, 1.3f * u, 0, s.c3);
            k.dot(hx - 8 * u, hy + 0.5f * u, 0.6f * u, INK);
            k.poly(CREAM, 0.5f, hx - 7 * u, hy + 4 * u, hx - 6 * u, hy + 6 * u, hx - 5 * u, hy + 4 * u);
            if (s.crown && i == 0) crown(k, hx + 1 * u, hy - 7 * u, 4 * u);
        }
    }

    // ───────────────────────────── 정령

    static void spirit(Kiri.Sheet k, S s, float x, float y) {
        float u = k.u;
        float cy = y - 26 * u;
        k.oval(x - 9 * u, y - 3 * u, x + 9 * u, y + 1 * u, 0x30000000, 0);
        switch (s.sub) {
            case S_EYE: {
                for (int i = 0; i < 4; i++) {   // 아래로 늘어진 촉수
                    Path t = new Path();
                    float tx = x - 8 * u + i * 5.5f * u;
                    t.moveTo(tx - 1.5f * u, cy + 6 * u);
                    t.quadTo(tx - 4 * u, cy + 14 * u, tx + (i % 2 == 0 ? -3 : 3) * u, cy + 20 * u);
                    t.quadTo(tx, cy + 14 * u, tx + 1.5f * u, cy + 6 * u);
                    t.close();
                    k.sheet(t, s.c2, 1.5f);
                }
                if (s.c1 != 0xFFF0E6DA) wings(k, WG_BAT, x, cy - 2 * u, 18 * u, s.c2);
                k.circle(x, cy, 12 * u, s.c1, 3);
                k.circle(x - 3 * u, cy, 7 * u, s.c1 == 0xFFF0E6DA ? CREAM : 0xFFF0E6DA, 1);
                k.circle(x - 4.5f * u, cy, 4.2f * u, s.c3, 0.5f);
                k.hole(x - 5 * u, cy, 2.2f * u, INK);
                k.dot(x - 6 * u, cy - 1.5f * u, 0.9f * u, CREAM);
                if (s.c1 == 0xFFF0E6DA) for (int i = 0; i < 3; i++) k.rrect(x + 2 * u + i * 2 * u, cy - 8 * u + i * 5 * u, x + 8 * u + i * 1.5f * u, cy - 7.4f * u + i * 5 * u, 0.3f * u, 0xFFD2504A, 0);   // 핏줄
                break;
            }
            case S_JELLY: {
                for (int i = 0; i < 5; i++) {
                    float tx = x - 8 * u + i * 4 * u;
                    k.rrect(tx - 0.9f * u, cy + 2 * u, tx + 0.9f * u, cy + (14 + (i % 2) * 6) * u, 0.9f * u, (s.c2 & 0xFFFFFF) | 0xD0000000, 1);
                }
                Path d = new Path();
                d.moveTo(x - 12 * u, cy + 4 * u);
                d.quadTo(x - 12 * u, cy - 12 * u, x, cy - 12 * u);
                d.quadTo(x + 12 * u, cy - 12 * u, x + 12 * u, cy + 4 * u);
                d.quadTo(x, cy + 1 * u, x - 12 * u, cy + 4 * u);
                d.close();
                k.sheet(d, (s.c1 & 0xFFFFFF) | 0xE8000000, 2.5f);
                eyes(k, x - 6 * u, cy - 3 * u, 1.4f * u, 4.5f * u, INK);
                break;
            }
            default: {
                // 물방울 몸: 위가 둥글고 아래로 꼬리가 말린다
                Path b = new Path();
                b.moveTo(x - 11 * u, cy);
                b.quadTo(x - 12 * u, cy - 14 * u, x, cy - 14 * u);
                b.quadTo(x + 12 * u, cy - 14 * u, x + 11 * u, cy);
                b.quadTo(x + 10 * u, cy + 10 * u, x + 14 * u, cy + 18 * u);
                b.quadTo(x + 2 * u, cy + 16 * u, x - 2 * u, cy + 10 * u);
                b.quadTo(x - 10 * u, cy + 8 * u, x - 11 * u, cy);
                b.close();
                int body = s.sub == S_HOOD ? s.c2 : s.c1;
                k.sheet(b, s.sub == S_ELEM ? (body & 0xFFFFFF) | 0xF0000000 : body, 3);
                if (s.drips) for (int i = 0; i < 3; i++) k.oval(x - 8 * u + i * 6 * u, cy + 4 * u + (i % 2) * 3 * u, x - 6 * u + i * 6 * u, cy + 8 * u + (i % 2) * 3 * u, s.c2, 0.6f);
                if (s.sub == S_HOOD) {
                    Path hood = new Path();
                    hood.moveTo(x - 12 * u, cy + 2 * u);
                    hood.quadTo(x - 14 * u, cy - 17 * u, x + 1 * u, cy - 17 * u);
                    hood.quadTo(x + 14 * u, cy - 15 * u, x + 11 * u, cy + 2 * u);
                    hood.close();
                    k.sheet(hood, s.c1, 2.5f);
                    k.circle(x - 2 * u, cy - 5 * u, 7 * u, 0xFF141018, 1);
                    k.dot(x - 5 * u, cy - 6 * u, 1.3f * u, s.c3);
                    k.dot(x - 0.5f * u, cy - 6 * u, 1.3f * u, s.c3);
                    if (s.weapon == W_SCYTHE) weapon(k, s, x - 12 * u, cy + 4 * u);
                    k.circle(x - 12 * u, cy + 4 * u, 2.4f * u, 0xFF141018, 1);
                } else {
                    // 작은 팔
                    k.oval(x - 16 * u, cy - 2 * u, x - 8 * u, cy + 3 * u, dk(body), 1.5f);
                    eyes(k, x - 6 * u, cy - 5 * u, 1.8f * u, 6 * u, s.sub == S_GHOST ? INK : s.c3 == INK ? INK : s.c3);
                    if (s.sub == S_GHOST) k.oval(x - 5 * u, cy - 0.5f * u, x - 1 * u, cy + 3 * u, INK, 0.5f);
                    else k.rrect(x - 6 * u, cy, x - 0.5f * u, cy + 1.2f * u, 0.5f * u, dk(body), 0);
                    if (s.hat == HAT_TURBAN) head(k, new S(SPIRIT, 0, s.c1, s.c2, s.c3).hat(HAT_TURBAN).head(-1), x, cy - 8 * u, 9 * u);
                    if (s.crystal) for (int i = 0; i < 3; i++) k.poly(s.c2, 1.5f, x - 6 * u + i * 6 * u, cy - 12 * u, x - 4 * u + i * 6 * u, cy - (20 + (i % 2) * 4) * u, x - 2 * u + i * 6 * u, cy - 12 * u);
                    if (s.horns) horns(k, x, cy - 6 * u, 9 * u, CREAM);
                    if (s.lightning) { bolt(k, x + 10 * u, cy - 18 * u, 0.8f); bolt(k, x - 16 * u, cy + 4 * u, 0.6f); }
                }
                break;
            }
        }
    }

    // ───────────────────────────── 식물

    static void plant(Kiri.Sheet k, S s, float x, float y) {
        float u = k.u;
        switch (s.sub) {
            case P_MUSH: {
                k.rrect(x - 7 * u, y - 16 * u, x + 7 * u, y, 5 * u, s.c2, 2);
                eyes(k, x - 4 * u, y - 9 * u, 1.5f * u, 4.5f * u, INK);
                k.rrect(x - 3 * u, y - 4.5f * u, x + 1 * u, y - 3.5f * u, 0.5f * u, dk(s.c2), 0);
                Path cap = new Path();
                cap.moveTo(x - 17 * u, y - 14 * u);
                cap.quadTo(x - 16 * u, y - 34 * u, x, y - 34 * u);
                cap.quadTo(x + 16 * u, y - 34 * u, x + 17 * u, y - 14 * u);
                cap.quadTo(x, y - 18 * u, x - 17 * u, y - 14 * u);
                cap.close();
                k.sheet(cap, s.c1, 3);
                k.circle(x - 8 * u, y - 25 * u, 3 * u, CREAM, 0.8f);
                k.circle(x + 5 * u, y - 28 * u, 2.4f * u, CREAM, 0.8f);
                k.circle(x + 10 * u, y - 20 * u, 2 * u, CREAM, 0.8f);
                if (s.crown) crown(k, x, y - 37 * u, 6 * u);
                break;
            }
            case P_FLOWER: {
                k.rrect(x - 1.5f * u, y - 22 * u, x + 1.5f * u, y, 1.5f * u, s.c2, 1.5f);
                k.oval(x - 12 * u, y - 10 * u, x, y - 4 * u, s.c2, 1.5f);
                k.oval(x, y - 14 * u, x + 12 * u, y - 8 * u, dk(s.c2), 1.5f);
                float cx = x - 2 * u, cy = y - 28 * u;
                for (int i = 0; i < 7; i++) {
                    double a = i * Math.PI * 2 / 7;
                    k.oval(cx + (float) Math.cos(a) * 9 * u - 5 * u, cy + (float) Math.sin(a) * 9 * u - 5 * u, cx + (float) Math.cos(a) * 9 * u + 5 * u, cy + (float) Math.sin(a) * 9 * u + 5 * u, i % 2 == 0 ? s.c1 : dk(s.c1), 2);
                }
                k.circle(cx, cy, 8 * u, 0xFF3A1E22, 2);
                for (int i = 0; i < 5; i++) k.poly(s.c3, 0.5f, cx - 6 * u + i * 3 * u, cy - 3 * u, cx - 4.5f * u + i * 3 * u, cy + 1 * u, cx - 3 * u + i * 3 * u, cy - 3 * u);
                for (int i = 0; i < 4; i++) k.poly(s.c3, 0.5f, cx - 5 * u + i * 3 * u, cy + 5 * u, cx - 3.5f * u + i * 3 * u, cy + 1.5f * u, cx - 2 * u + i * 3 * u, cy + 5 * u);
                break;
            }
            case P_VINE: {
                for (int i = 0; i < 3; i++) {
                    Path v = new Path();
                    float vx = x - 12 * u + i * 12 * u;
                    v.moveTo(vx - 1 * u, y);
                    v.quadTo(vx - 6 * u, y - 14 * u, vx + (i - 1) * 6 * u, y - 24 * u);
                    v.quadTo(vx - 3 * u, y - 14 * u, vx + 1.5f * u, y);
                    v.close();
                    k.sheet(v, s.c2, 1.5f);
                }
                k.circle(x, y - 13 * u, 11 * u, s.c1, 2.5f);
                k.oval(x - 16 * u, y - 18 * u, x - 6 * u, y - 12 * u, s.c2, 1.5f);
                k.oval(x + 6 * u, y - 22 * u, x + 16 * u, y - 16 * u, dk(s.c2), 1.5f);
                eyes(k, x - 6 * u, y - 15 * u, 1.6f * u, 5 * u, s.c3);
                k.poly(INK, 0.5f, x - 7 * u, y - 9 * u, x + 1 * u, y - 9 * u, x - 3 * u, y - 6 * u);
                break;
            }
            default: {   // 나무
                k.poly(s.c1, 2.5f, x - 9 * u, y, x - 6 * u, y - 28 * u, x + 6 * u, y - 28 * u, x + 10 * u, y);
                k.poly(dk(s.c1), 1.5f, x - 6 * u, y - 22 * u, x - 18 * u, y - 30 * u, x - 16 * u, y - 26 * u, x - 6 * u, y - 18 * u);
                k.poly(dk(s.c1), 1.5f, x + 6 * u, y - 24 * u, x + 17 * u, y - 34 * u, x + 16 * u, y - 29 * u, x + 6 * u, y - 19 * u);
                k.circle(x - 10 * u, y - 36 * u, 10 * u, dk(s.c2), 2.5f);
                k.circle(x + 9 * u, y - 37 * u, 10 * u, dk(s.c2), 2.5f);
                k.circle(x, y - 44 * u, 12 * u, s.c2, 2.5f);
                k.hole(x - 4 * u, y - 19 * u, 1.8f * u, INK);
                k.hole(x + 2 * u, y - 19 * u, 1.8f * u, INK);
                k.dot(x - 4 * u, y - 19 * u, 0.9f * u, s.c3);
                k.dot(x + 2 * u, y - 19 * u, 0.9f * u, s.c3);
                k.rrect(x - 4 * u, y - 13 * u, x + 2 * u, y - 11.5f * u, 0.6f * u, INK, 0);
                k.poly(dk(s.c1), 1, x - 9 * u, y, x - 15 * u, y, x - 8 * u, y - 4 * u);
                k.poly(dk(s.c1), 1, x + 10 * u, y, x + 16 * u, y, x + 9 * u, y - 4 * u);
                break;
            }
        }
    }

    // ───────────────────────────── 벌레·뱀·촉수

    static void crawl(Kiri.Sheet k, S s, float x, float y) {
        float u = k.u;
        switch (s.sub) {
            case C_SPIDER: {
                float cy = y - 10 * u;
                for (int i = 0; i < 4; i++) {
                    float lx = x - 9 * u + i * 6 * u;
                    k.poly(dk(s.c1), 1.2f, lx, cy, lx - 7 * u, cy - 7 * u, lx - 9 * u, y, lx - 7.5f * u, y, lx - 5.5f * u, cy - 4 * u, lx + 1 * u, cy + 2 * u);
                }
                k.oval(x - 2 * u, cy - 10 * u, x + 16 * u, cy + 6 * u, s.c2, 2.5f);
                k.circle(x - 6 * u, cy - 1 * u, 7 * u, s.c1, 2.5f);
                for (int i = 0; i < 3; i++) k.dot(x - 10 * u + i * 2.5f * u, cy - 3 * u - (i % 2) * 1.5f * u, 1 * u, s.c3);
                k.dot(x - 8.5f * u, cy - 0.5f * u, 0.8f * u, s.c3);
                k.poly(CREAM, 0.5f, x - 11 * u, cy + 3 * u, x - 10 * u, cy + 6 * u, x - 9 * u, cy + 3 * u);
                break;
            }
            case C_SCORP: {
                float cy = y - 8 * u;
                for (int i = 0; i < 3; i++) k.poly(dk(s.c1), 1, x - 4 * u + i * 5 * u, cy, x - 7 * u + i * 5 * u, y, x - 5 * u + i * 5 * u, y, x - 2 * u + i * 5 * u, cy);
                Path tail = new Path();
                tail.moveTo(x + 8 * u, cy);
                tail.cubicTo(x + 22 * u, cy - 2 * u, x + 22 * u, cy - 26 * u, x + 8 * u, cy - 26 * u);
                tail.lineTo(x + 9 * u, cy - 22 * u);
                tail.cubicTo(x + 18 * u, cy - 22 * u, x + 17 * u, cy - 4 * u, x + 6 * u, cy + 3 * u);
                tail.close();
                k.sheet(tail, s.c1, 2);
                k.poly(INK, 1.5f, x + 8 * u, cy - 28 * u, x + 2 * u, cy - 22 * u, x + 8 * u, cy - 20 * u);
                k.oval(x - 8 * u, cy - 6 * u, x + 12 * u, cy + 4 * u, s.c1, 2.5f);
                for (int i = 0; i < 3; i++) k.rrect(x - 4 * u + i * 5 * u, cy - 6 * u, x - 3 * u + i * 5 * u, cy + 3 * u, 0.4f * u, dk(s.c1), 0);
                // 집게
                k.rrect(x - 14 * u, cy - 5 * u, x - 6 * u, cy - 2 * u, 1.5f * u, s.c1, 1.5f);
                k.poly(s.c2, 1.8f, x - 14 * u, cy - 3 * u, x - 20 * u, cy - 9 * u, x - 16 * u, cy - 4 * u, x - 21 * u, cy - 1 * u, x - 14 * u, cy + 1 * u);
                eyes(k, x - 7 * u, cy - 4 * u, 1.1f * u, 3 * u, INK);
                break;
            }
            case C_CRAB: {
                float cy = y - 10 * u;
                for (int i = 0; i < 3; i++) {
                    k.poly(dk(s.c1), 1, x - 10 * u + i * 3 * u, cy + 2 * u, x - 15 * u + i * 3 * u, y, x - 13 * u + i * 3 * u, y, x - 8 * u + i * 3 * u, cy + 2 * u);
                    k.poly(dk(s.c1), 1, x + 4 * u + i * 3 * u, cy + 2 * u, x + 9 * u + i * 3 * u, y, x + 11 * u + i * 3 * u, y, x + 6 * u + i * 3 * u, cy + 2 * u);
                }
                k.oval(x - 13 * u, cy - 8 * u, x + 13 * u, cy + 5 * u, s.c1, 2.5f);
                for (int side = -1; side <= 1; side += 2) {
                    float px = x + side * 15 * u, py = cy - 12 * u;
                    k.rrect(px - 1.5f * u, py, px + 1.5f * u, cy - 4 * u, 1 * u, s.c1, 1.2f);
                    k.poly(side < 0 ? s.c1 : dk(s.c1), 2, px - 5 * u, py, px - 2 * u, py - 9 * u, px + 1 * u, py - 3 * u, px + 3 * u, py - 9 * u, px + 5 * u, py);
                }
                k.rrect(x - 5 * u, cy - 14 * u, x - 4 * u, cy - 7 * u, 0.4f * u, s.c1, 0.6f);
                k.rrect(x + 2 * u, cy - 14 * u, x + 3 * u, cy - 7 * u, 0.4f * u, s.c1, 0.6f);
                k.circle(x - 4.5f * u, cy - 14.5f * u, 2 * u, CREAM, 1);
                k.circle(x + 2.5f * u, cy - 14.5f * u, 2 * u, CREAM, 1);
                k.dot(x - 5 * u, cy - 14.5f * u, 1 * u, INK);
                k.dot(x + 2 * u, cy - 14.5f * u, 1 * u, INK);
                k.oval(x - 7 * u, cy - 2 * u, x + 7 * u, cy + 4 * u, s.c2, 0.5f);
                break;
            }
            case C_SNAKE: {
                Path b = new Path();
                b.moveTo(x + 16 * u, y);
                b.cubicTo(x + 18 * u, y - 10 * u, x - 4 * u, y - 4 * u, x - 4 * u, y - 14 * u);
                b.cubicTo(x - 4 * u, y - 22 * u, x - 8 * u, y - 26 * u, x - 10 * u, y - 26 * u);
                b.lineTo(x - 4 * u, y - 30 * u);
                b.cubicTo(x + 4 * u, y - 24 * u, x + 3 * u, y - 18 * u, x + 3 * u, y - 14 * u);
                b.cubicTo(x + 3 * u, y - 8 * u, x + 22 * u, y - 10 * u, x + 22 * u, y);
                b.close();
                k.sheet(b, s.c1, 2.5f);
                for (int i = 0; i < 3; i++) k.dot(x + 6 * u + i * 4 * u, y - 4 * u - (i % 2) * 1.5f * u, 1.3f * u, dk(s.c1));
                k.oval(x - 15 * u, y - 33 * u, x - 2 * u, y - 24 * u, s.c1, 2.2f);
                eyes(k, x - 10 * u, y - 30 * u, 1.3f * u, 4 * u, s.c3 == INK ? INK : 0xFFF2C14E);
                k.poly(0xFFD2504A, 0.5f, x - 15 * u, y - 27 * u, x - 20 * u, y - 28 * u, x - 18 * u, y - 26.5f * u, x - 20 * u, y - 25 * u);
                break;
            }
            case C_WORM: {
                k.oval(x - 16 * u, y - 4 * u, x + 16 * u, y + 2 * u, 0x55806A50, 0);
                Path b = new Path();
                b.moveTo(x + 8 * u, y);
                b.cubicTo(x + 10 * u, y - 24 * u, x - 2 * u, y - 36 * u, x - 12 * u, y - 34 * u);
                b.lineTo(x - 14 * u, y - 20 * u);
                b.cubicTo(x - 6 * u, y - 24 * u, x - 4 * u, y - 14 * u, x - 6 * u, y);
                b.close();
                k.sheet(b, s.c1, 2.5f);
                for (int i = 0; i < 5; i++) k.rrect(x - 6 * u + i * 0.5f * u, y - 6 * u - i * 5.5f * u, x + 8 * u - i * 1.8f * u, y - 5 * u - i * 5.5f * u, 0.5f * u, s.c2, 0);
                k.circle(x - 13 * u, y - 27 * u, 7 * u, 0xFF3A1E22, 1.5f);
                for (int i = 0; i < 6; i++) {
                    double a = i * Math.PI / 3;
                    float tx = x - 13 * u + (float) Math.cos(a) * 6 * u, ty = y - 27 * u + (float) Math.sin(a) * 6 * u;
                    k.poly(CREAM, 0.4f, tx, ty, tx - (float) Math.cos(a) * 3 * u + 1 * u, ty - (float) Math.sin(a) * 3 * u, tx - (float) Math.cos(a) * 3 * u - 1 * u, ty - (float) Math.sin(a) * 3 * u);
                }
                break;
            }
            default: {   // 촉수
                k.oval(x - 14 * u, y - 4 * u, x + 14 * u, y + 2 * u, 0x5530304A, 0);
                Path b = new Path();
                b.moveTo(x + 9 * u, y);
                b.cubicTo(x + 12 * u, y - 24 * u, x - 14 * u, y - 26 * u, x - 8 * u, y - 46 * u);
                b.cubicTo(x - 20 * u, y - 30 * u, x - 4 * u, y - 18 * u, x - 6 * u, y);
                b.close();
                k.sheet(b, s.c1, 3);
                for (int i = 0; i < 5; i++) {
                    float t = i / 5f;
                    float sx = x - 2 * u + (float) Math.sin(t * 3.2) * -6 * u, sy = y - 6 * u - i * 8 * u;
                    k.circle(sx, sy, (2.6f - i * 0.3f) * u, s.c2, 0.6f);
                    k.dot(sx, sy, (1.2f - i * 0.15f) * u, dk(s.c2));
                }
                break;
            }
        }
    }

    // ───────────────────────────── 물렁이

    static void blob(Kiri.Sheet k, S s, float x, float y) {
        float u = k.u;
        if (s.sub == L_MAW) {
            Path b = new Path();
            b.moveTo(x - 22 * u, y);
            b.quadTo(x - 26 * u, y - 30 * u, x - 4 * u, y - 38 * u);
            b.quadTo(x + 22 * u, y - 42 * u, x + 24 * u, y - 16 * u);
            b.quadTo(x + 26 * u, y, x + 20 * u, y);
            b.close();
            k.sheet(b, s.c1, 3.5f);
            for (int i = 0; i < 4; i++) k.oval(x - 20 * u + i * 11 * u, y - 4 * u, x - 12 * u + i * 11 * u, y + 1 * u, dk(s.c1), 1);
            k.oval(x - 18 * u, y - 22 * u, x + 4 * u, y - 6 * u, 0xFF1A1020, 1.5f);
            for (int i = 0; i < 6; i++) {
                k.poly(CREAM, 0.5f, x - 17 * u + i * 3.6f * u, y - 20 * u, x - 15.2f * u + i * 3.6f * u, y - 15 * u, x - 13.4f * u + i * 3.6f * u, y - 20 * u);
                k.poly(CREAM, 0.5f, x - 16 * u + i * 3.4f * u, y - 7 * u, x - 14.3f * u + i * 3.4f * u, y - 11.5f * u, x - 12.6f * u + i * 3.4f * u, y - 7 * u);
            }
            float[][] e = {{-10, -30, 2.4f}, {0, -33, 1.8f}, {9, -28, 2.6f}, {14, -18, 1.6f}, {-17, -28, 1.4f}, {6, -20, 1.4f}};
            for (float[] q : e) {
                k.circle(x + q[0] * u, y + q[1] * u, q[2] * 1.5f * u, 0xFFF0E6DA, 1);
                k.hole(x + q[0] * u - 0.4f * u, y + q[1] * u, q[2] * 0.8f * u, INK);
                k.dot(x + q[0] * u - 0.4f * u, y + q[1] * u, q[2] * 0.35f * u, s.c3);
            }
            return;
        }
        Path b = new Path();
        b.moveTo(x - 16 * u, y);
        b.quadTo(x - 18 * u, y - 14 * u, x - 6 * u, y - 22 * u);
        b.quadTo(x + 2 * u, y - 30 * u, x + 4 * u, y - 22 * u);
        b.quadTo(x + 17 * u, y - 16 * u, x + 16 * u, y);
        b.close();
        k.sheet(b, s.c1, 2.5f);
        k.oval(x - 10 * u, y - 18 * u, x - 4 * u, y - 13 * u, (s.c2 & 0xFFFFFF) | 0xC0000000, 0.5f);
        if (s.drips) for (int i = 0; i < 3; i++) k.oval(x - 12 * u + i * 9 * u, y - 4 * u, x - 8 * u + i * 9 * u, y + 1 * u, s.c2, 0.8f);
        eyes(k, x - 6 * u, y - 9 * u, 2.4f * u, 9 * u, INK);
        if (s.crown) crown(k, x - 1 * u, y - 28 * u, 6 * u);
    }

    // ───────────────────────────── 물건

    static void thing(Kiri.Sheet k, S s, float x, float y) {
        float u = k.u;
        switch (s.sub) {
            case T_CHEST: {
                k.rrect(x - 15 * u, y - 16 * u, x + 15 * u, y, 2 * u, s.c1, 2.5f);
                k.rrect(x - 15 * u, y - 16 * u, x - 12 * u, y, 0.8f * u, s.c2, 1);
                k.rrect(x + 12 * u, y - 16 * u, x + 15 * u, y, 0.8f * u, s.c2, 1);
                // 벌린 입(뚜껑 안쪽)
                k.poly(0xFF3A1E22, 1, x - 14 * u, y - 16 * u, x + 14 * u, y - 16 * u, x + 13 * u, y - 26 * u, x - 13 * u, y - 30 * u);
                k.poly(0xFFD2504A, 1, x - 8 * u, y - 16 * u, x - 2 * u, y - 22 * u, x + 4 * u, y - 18 * u, x - 4 * u, y - 10 * u);
                for (int i = 0; i < 6; i++) k.poly(CREAM, 0.5f, x - 13 * u + i * 4.6f * u, y - 16 * u, x - 11 * u + i * 4.6f * u, y - 20 * u, x - 9 * u + i * 4.6f * u, y - 16 * u);
                Path lid = new Path();
                lid.moveTo(x - 16 * u, y - 30 * u);
                lid.lineTo(x + 14 * u, y - 26 * u);
                lid.quadTo(x + 14 * u, y - 36 * u, x, y - 38 * u);
                lid.quadTo(x - 16 * u, y - 40 * u, x - 16 * u, y - 30 * u);
                lid.close();
                k.sheet(lid, s.c1, 2.5f);
                k.rrect(x - 3 * u, y - 13 * u, x + 3 * u, y - 7 * u, 1 * u, s.c2, 1);
                k.hole(x - 8 * u, y - 33 * u, 1.6f * u, INK);
                k.dot(x - 8 * u, y - 33 * u, 0.8f * u, s.c3);
                k.hole(x - 2 * u, y - 34 * u, 1.6f * u, INK);
                k.dot(x - 2 * u, y - 34 * u, 0.8f * u, s.c3);
                break;
            }
            case T_DOLL: {
                k.rrect(x - 6 * u, y - 8 * u, x - 2 * u, y, 1.5f * u, s.c1, 1.2f);
                k.rrect(x + 2 * u, y - 8 * u, x + 6 * u, y, 1.5f * u, s.c1, 1.2f);
                k.poly(s.c2, 2.5f, x - 7 * u, y - 22 * u, x + 7 * u, y - 22 * u, x + 10 * u, y - 6 * u, x - 10 * u, y - 6 * u);
                k.rrect(x - 13 * u, y - 21 * u, x - 6 * u, y - 17 * u, 2 * u, s.c1, 1.2f);
                k.circle(x, y - 30 * u, 9 * u, s.c1, 2.5f);
                k.circle(x - 4 * u, y - 31 * u, 2 * u, INK, 0.6f);
                k.dot(x - 4 * u, y - 31 * u, 0.6f * u, s.c3 == INK ? CREAM : s.c3);
                // X 꿰맨 눈
                k.poly(INK, 0, x + 1 * u, y - 33 * u, x + 1.6f * u, y - 33.6f * u, x + 4.6f * u, y - 29.4f * u, x + 4 * u, y - 28.8f * u);
                k.poly(INK, 0, x + 4 * u, y - 33.6f * u, x + 4.6f * u, y - 33 * u, x + 1.6f * u, y - 28.8f * u, x + 1 * u, y - 29.4f * u);
                for (int i = 0; i < 4; i++) k.rrect(x - 4 * u + i * 2 * u, y - 26 * u, x - 3.5f * u + i * 2 * u, y - 24 * u, 0.2f * u, INK, 0);
                k.poly(dk(s.c2), 1.5f, x - 9 * u, y - 36 * u, x + 9 * u, y - 36 * u, x + 6 * u, y - 40 * u, x - 6 * u, y - 40 * u);
                break;
            }
            case T_BOOK: {
                float cy = y - 22 * u;
                k.oval(x - 9 * u, y - 3 * u, x + 9 * u, y + 1 * u, 0x30000000, 0);
                k.poly(s.c1, 2.5f, x, cy + 6 * u, x - 18 * u, cy + 2 * u, x - 18 * u, cy - 12 * u, x, cy - 8 * u, x + 18 * u, cy - 12 * u, x + 18 * u, cy + 2 * u);
                k.poly(s.c2, 1.2f, x, cy + 4 * u, x - 16 * u, cy, x - 16 * u, cy - 12 * u, x, cy - 8 * u);
                k.poly(dk(s.c2), 1.2f, x, cy + 4 * u, x + 16 * u, cy, x + 16 * u, cy - 12 * u, x, cy - 8 * u);
                for (int i = 0; i < 3; i++) k.rrect(x + 4 * u, cy - 8 * u + i * 3 * u, x + 13 * u, cy - 7.4f * u + i * 3 * u, 0.2f * u, 0xFFA09070, 0);
                k.circle(x - 8 * u, cy - 4 * u, 4 * u, 0xFFF0E6DA, 0.6f);
                k.hole(x - 9 * u, cy - 4 * u, 2 * u, INK);
                k.dot(x - 9 * u, cy - 4 * u, 0.8f * u, s.c3);
                break;
            }
            case T_ORB: {
                float cy = y - 22 * u;
                k.oval(x - 8 * u, y - 3 * u, x + 8 * u, y + 1 * u, 0x30000000, 0);
                k.circle(x, cy, 11 * u, s.c1, 3);
                k.circle(x - 3 * u, cy - 3 * u, 5 * u, s.c2, 0.5f);
                k.dot(x - 5 * u, cy - 5 * u, 1.6f * u, CREAM);
                Path ring = new Path();
                ring.addOval(new RectF(x - 17 * u, cy - 4 * u, x + 17 * u, cy + 4 * u), Path.Direction.CW);
                Path in = new Path();
                in.addOval(new RectF(x - 14 * u, cy - 2.4f * u, x + 14 * u, cy + 2.4f * u), Path.Direction.CW);
                ring.op(in, Path.Op.DIFFERENCE);
                k.sheet(ring, s.c3, 1.5f);
                eyes(k, x - 5 * u, cy + 1 * u, 1.4f * u, 5 * u, INK);
                break;
            }
            case T_GOLEM: {
                int c = s.c1;
                k.rrect(x - 9 * u, y - 12 * u, x - 2 * u, y, 2 * u, dk(c), 2);
                k.rrect(x + 2 * u, y - 12 * u, x + 9 * u, y, 2 * u, dk(c), 2);
                k.rrect(x + 10 * u, y - 34 * u, x + 18 * u, y - 10 * u, 3 * u, dk(c), 2.5f);
                Path body = new Path();
                body.moveTo(x - 14 * u, y - 36 * u);
                body.lineTo(x + 14 * u, y - 38 * u);
                body.lineTo(x + 12 * u, y - 12 * u);
                body.lineTo(x - 12 * u, y - 10 * u);
                body.close();
                k.sheet(body, c, 3);
                if (s.crystal) for (int i = 0; i < 3; i++) k.poly(s.c2, 1.5f, x - 10 * u + i * 8 * u, y - 37 * u, x - 7 * u + i * 8 * u, y - (46 + (i % 2) * 4) * u, x - 4 * u + i * 8 * u, y - 37 * u);
                else if (s.glow) for (int i = 0; i < 3; i++) k.poly(s.c2, 0.5f, x - 8 * u + i * 6 * u, y - 30 * u + i * 5 * u, x - 4 * u + i * 6 * u, y - 26 * u + i * 5 * u, x - 7 * u + i * 6 * u, y - 22 * u + i * 5 * u);
                k.rrect(x - 8 * u, y - 46 * u, x + 6 * u, y - 36 * u, 2 * u, Paper.shade(c, 1.08f), 2.5f);
                k.dot(x - 5 * u, y - 41 * u, 1.4f * u, s.c3);
                k.dot(x - 1 * u, y - 41 * u, 1.4f * u, s.c3);
                k.rrect(x - 20 * u, y - 34 * u, x - 12 * u, y - 10 * u, 3 * u, c, 2.5f);
                break;
            }
            case T_SNOW: {
                k.circle(x, y - 10 * u, 12 * u, s.c1, 2.5f);
                k.circle(x, y - 28 * u, 9 * u, s.c1, 2.5f);
                k.dot(x - 1 * u, y - 14 * u, 1.2f * u, INK);
                k.dot(x - 1 * u, y - 8 * u, 1.2f * u, INK);
                k.rrect(x - 9 * u, y - 21 * u, x + 9 * u, y - 18 * u, 1.5f * u, 0xFFB43C3C, 1.2f);
                eyes(k, x - 5 * u, y - 30 * u, 1.3f * u, 4.5f * u, INK);
                k.poly(s.c2, 1.2f, x - 3 * u, y - 27 * u, x - 12 * u, y - 25.5f * u, x - 3 * u, y - 24.5f * u);
                k.rrect(x - 8 * u, y - 38 * u, x + 8 * u, y - 36 * u, 0.5f * u, INK, 1.2f);
                k.rrect(x - 5 * u, y - 46 * u, x + 5 * u, y - 37 * u, 0.8f * u, INK, 1.2f);
                k.poly(0xFF8A5E3A, 1, x - 10 * u, y - 14 * u, x - 20 * u, y - 22 * u, x - 9 * u, y - 12 * u);
                break;
            }
            case T_TURTLE: {
                k.rrect(x - 12 * u, y - 7 * u, x - 7 * u, y, 2 * u, s.c2, 1.2f);
                k.rrect(x + 7 * u, y - 7 * u, x + 12 * u, y, 2 * u, s.c2, 1.2f);
                k.oval(x - 21 * u, y - 15 * u, x - 9 * u, y - 5 * u, s.c2, 2);
                eyes(k, x - 17 * u, y - 11 * u, 1.2f * u, 0, INK);
                Path sh = new Path();
                sh.moveTo(x - 14 * u, y - 4 * u);
                sh.lineTo(x - 12 * u, y - 18 * u);
                sh.lineTo(x - 4 * u, y - 26 * u);
                sh.lineTo(x + 8 * u, y - 25 * u);
                sh.lineTo(x + 15 * u, y - 16 * u);
                sh.lineTo(x + 16 * u, y - 4 * u);
                sh.close();
                k.sheet(sh, s.c1, 3);
                k.poly(dk(s.c1), 0.8f, x - 6 * u, y - 18 * u, x + 2 * u, y - 21 * u, x + 8 * u, y - 14 * u, x - 2 * u, y - 10 * u);
                k.poly(s.c3, 1.5f, x - 4 * u, y - 25 * u, x - 2 * u, y - 33 * u, x + 1 * u, y - 25 * u);
                k.poly(lt(s.c3), 1.5f, x + 2 * u, y - 25 * u, x + 5 * u, y - 37 * u, x + 8 * u, y - 25 * u);
                break;
            }
            default: {   // 두더지
                k.oval(x - 14 * u, y - 24 * u, x + 13 * u, y + 1 * u, s.c1, 2.5f);
                k.oval(x - 9 * u, y - 14 * u, x + 7 * u, y, Paper.shade(s.c1, 1.2f), 0.6f);
                k.oval(x - 18 * u, y - 18 * u, x - 9 * u, y - 12 * u, s.c2, 1.5f);
                k.dot(x - 17 * u, y - 16 * u, 0.8f * u, INK);
                k.dot(x - 8 * u, y - 19 * u, 1 * u, INK);
                for (int side = 0; side < 2; side++) {
                    float cx = x - 12 * u + side * 3 * u, cy = y - 8 * u + side * 2 * u;
                    k.oval(cx - 4 * u, cy - 2 * u, cx + 2 * u, cy + 3 * u, s.c2, 1.2f);
                    for (int i = 0; i < 3; i++) k.poly(CREAM, 0.3f, cx - 4 * u, cy - 1 * u + i * 1.5f * u, cx - 7 * u, cy + i * 1.5f * u, cx - 4 * u, cy + 0.6f * u + i * 1.5f * u);
                }
                // 광부 모자와 불빛
                k.poly(0xFFE0B84E, 2, x - 12 * u, y - 21 * u, x + 8 * u, y - 23 * u, x + 4 * u, y - 31 * u, x - 8 * u, y - 31 * u);
                k.circle(x - 6 * u, y - 27 * u, 2.2f * u, 0xFFFFF0B8, 1);
                break;
            }
        }
    }
}
