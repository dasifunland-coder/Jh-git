package com.jh.reef;

import android.app.Activity;
import android.content.Context;
import android.widget.Toast;

/**
 * 결제·광고 자리. 실제 연동(Play 결제 라이브러리·광고 SDK)은 3주 차에 붙이고, 지금은 화면과 흐름만 맞춰 둔다.
 *
 * 원칙(Play 정책):
 *  - 광고는 앱 화면 안에서만, 사용자가 눌렀을 때만 보는 보상형만. 배경화면·잠금화면·홈 화면 위에는 절대 띄우지 않는다
 *  - 결제는 벽지 영구 해금 일회성(구독 아님). 무료 벽지는 sku가 null
 */
final class Shop {
    private Shop() { }

    static boolean owned(Context c, Paper p) {
        return p.sku == null || Store.prefs(c).getBoolean("own_" + p.sku, false);
    }

    /** 결제를 받을 수 있는지(연동 전이라 false) */
    static boolean billingReady() { return false; }

    /** 영구 해금 결제. 연동 전에는 안내만 한다. 성공하면 grant 후 done 실행 */
    static void buy(Activity a, Paper p, Runnable done) {
        if (!billingReady()) {
            Toast.makeText(a, "결제는 정식 출시 때 열려요", Toast.LENGTH_SHORT).show();
        }
    }

    /** 결제 성공·구매 복원 때 부른다 */
    static void grant(Context c, String sku) {
        Store.prefs(c).edit().putBoolean("own_" + sku, true).apply();
    }

    /** 보상형 광고를 볼 수 있는지(연동 전이라 false → 광고 단추를 아예 안 보여 준다) */
    static boolean rewardedReady() { return false; }

    /** 보상형 광고. 앱 화면(Activity)에서만 부른다. 끝까지 보면 onReward */
    static void showRewarded(Activity a, Runnable onReward) {
        // 연동 전: 아무것도 하지 않는다
    }
}
