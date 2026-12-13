package com.jh.idlewarrior;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** 주기 알람과 부팅 완료를 받아 방치 보상을 쌓고 알림을 보낸다. */
public class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent intent) {
        // 배경화면이 보이는 동안은 엔진이 직접 진행하고, 안 보일 땐 여기서 방치 보상을 쌓고 알림을 보낸다
        if (!WarriorWall.live) Game.catchUp(c);
        Game.schedule(c);
    }
}
