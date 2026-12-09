package com.jh.floatpet;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.provider.Settings;

/** 주기 알람과 부팅 완료를 받아 상태를 진행하고 알림을 보낸다. */
public class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent intent) {
        Care.tick(c);
        Care.schedule(c);
        if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())
                && Care.prefs(c).getBoolean("enabled", false)
                && Settings.canDrawOverlays(c)) {
            try {
                c.startForegroundService(new Intent(c, PetService.class));
            } catch (RuntimeException ignored) {
            }
        }
    }
}
