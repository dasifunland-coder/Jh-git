package com.jh.reef;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * 모음 앱 공용 설정: 고른 벽지("paper"), 해금("own_*"), 배경화면 프레임("fps"), 확인 모드("probe").
 * 파일 이름이 "reef"인 건 예전 판과 이어지게 하려고(수족관 진행도 같은 파일의 "reef" 키에 있다). 벽지들은 자기 키만 쓴다.
 */
final class App {
    private App() { }

    static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences("reef", Context.MODE_PRIVATE);
    }

    /** 배경화면 프레임(25 기본, 배터리 비교용 15) */
    static int fps(Context c) { return prefs(c).getInt("fps", 25); }
}
