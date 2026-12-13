package com.jh.reef;

import android.widget.Button;

/**
 * "종이 바다" 게임 화면(모음 앱용). 원본 화면 com.jh.sea.SeaActivity(맨 위 sea/ 폴더)를 그대로 쓰고 두 가지만 덧댄다:
 *  - 머리 아래 "Paper World 지도" 단추
 *  - "배경화면으로 지정하기"는 이 앱의 배경화면(ReefWall)
 */
public class SeaGameActivity extends com.jh.sea.SeaActivity {
    @Override protected Button topButton() { return smallButton(MainActivity.SHELF_LABEL, 0xFFFFE08A, v -> MainActivity.openShelf(this)); }
    @Override protected boolean wallpaperSet() { return ReefWall.isSet(this); }
    @Override protected void pickWallpaper() { ReefWall.pick(this); }
}
