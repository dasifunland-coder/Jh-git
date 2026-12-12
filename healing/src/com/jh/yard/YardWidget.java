package com.jh.yard;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

/** 홈 화면 위젯 한 줄: 다음에 익는 작물·주문 진행, 레벨·동전. 누르면 앱 화면. */
public class YardWidget extends AppWidgetProvider {
    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        Yard.catchUp(c);
        m.updateAppWidget(ids, views(c));
    }

    static void update(Context c) {
        try {
            AppWidgetManager m = AppWidgetManager.getInstance(c);
            if (m == null) return;
            int[] ids = m.getAppWidgetIds(new ComponentName(c, YardWidget.class));
            if (ids == null || ids.length == 0) return;
            m.updateAppWidget(ids, views(c));
        } catch (RuntimeException ignored) { }
    }

    static RemoteViews views(Context c) {
        Farm f = Yard.farm(c);
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_yard);
        v.setTextViewText(R.id.w_line, f.status(System.currentTimeMillis()));
        v.setTextViewText(R.id.w_sub, "Lv" + f.level() + " · 동전 " + f.coins + " · 창고 " + f.barnTotal() + "/" + Farm.BARN_CAP);
        Intent i = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        v.setOnClickPendingIntent(R.id.w_root, PendingIntent.getActivity(c, 1, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        return v;
    }
}
