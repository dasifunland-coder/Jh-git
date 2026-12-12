package com.jh.idlewarrior;

import android.app.Notification;
import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * 알림 상자(아이콘 연동판에만 들어간다): 다른 앱의 알림이 오고 사라지는 때만 알아낸다.
 * 알림이 오면 상단바에서 보물 상자가 떨어지거나 습격대가 몰려오고, 그 알림을 확인하면(누르거나 지우면) 상자가 열린다.
 * 알림의 제목·내용·보낸 사람은 읽지 않고, 알림마다 붙은 번호표(key)의 해시만 잠깐 기억한다.
 */
public class NotiScout extends NotificationListenerService {
    public static volatile boolean on;
    /** {0 왔다 / 1 사라졌다, 키 해시} */
    private static final ConcurrentLinkedQueue<int[]> q = new ConcurrentLinkedQueue<>();

    public static int[] poll() { return q.poll(); }

    /** 이 APK에 알림 상자가 들어 있는지 (기본판에는 없다) */
    public static boolean available(Context c) {
        try {
            c.getPackageManager().getServiceInfo(new ComponentName(c, NotiScout.class), 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    @Override public void onListenerConnected() { on = true; }
    @Override public void onListenerDisconnected() { on = false; }

    private boolean counts(StatusBarNotification n) {
        if (n == null || n.getPackageName() == null || n.getPackageName().equals(getPackageName())) return false;
        if (n.isOngoing() || !n.isClearable()) return false;   // 음악 재생·충전 같은 계속 떠 있는 알림은 빼다
        Notification no = n.getNotification();
        return no == null || (no.flags & Notification.FLAG_GROUP_SUMMARY) == 0;
    }

    @Override
    public void onNotificationPosted(StatusBarNotification n) {
        if (!counts(n) || q.size() > 20) return;
        q.add(new int[]{0, n.getKey().hashCode()});
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification n, RankingMap rankingMap, int reason) {
        if (!counts(n) || q.size() > 20) return;
        // 사람이 누르거나 지운 것만 '확인'으로 친다 (앱이 스스로 거둔 알림은 뺀다)
        if (reason == REASON_CLICK || reason == REASON_CANCEL || reason == REASON_CANCEL_ALL || reason == REASON_GROUP_SUMMARY_CANCELED)
            q.add(new int[]{1, n.getKey().hashCode()});
    }
}
