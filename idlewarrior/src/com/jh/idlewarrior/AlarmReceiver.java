package com.jh.idlewarrior;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.provider.Settings;

/** 주기 알람과 부팅 완료를 받아 방치 보상을 쌓고 알림을 보낸다. */
public class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent intent) {
        // 화면에서 실시간으로 싸우는 중이면 서비스가 직접 진행한다
        if (!WarriorService.fighting) Game.catchUp(c);
        Game.schedule(c);
        WarriorWidget.update(c);
        if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())
                && Game.prefs(c).getBoolean("enabled", false)
                && Settings.canDrawOverlays(c)) {
            try {
                c.startForegroundService(new Intent(c, WarriorService.class));
            } catch (RuntimeException ignored) {
            }
        }
    }
}
