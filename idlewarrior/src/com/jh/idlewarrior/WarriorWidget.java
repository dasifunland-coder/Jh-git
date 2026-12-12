package com.jh.idlewarrior;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

/**
 * 홈 화면 위젯: 지금 스테이지·레벨·골드와 환생하면 받을 영혼석을 보여 주고, 누르면 메뉴가 열린다.
 * 30분마다(시스템), 배경화면이 보이는 동안 1분마다, 메뉴에서 무언가 하면 바로 고친다. 위젯이 없으면 아무것도 하지 않는다.
 */
public class WarriorWidget extends AppWidgetProvider {
    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        Game.catchUp(c);
        m.updateAppWidget(ids, views(c));
    }

    /** 놓인 위젯이 있으면 새 값으로 고친다 */
    static void update(Context c) {
        try {
            AppWidgetManager m = AppWidgetManager.getInstance(c);
            if (m == null) return;
            int[] ids = m.getAppWidgetIds(new ComponentName(c, WarriorWidget.class));
            if (ids == null || ids.length == 0) return;
            m.updateAppWidget(ids, views(c));
        } catch (RuntimeException ignored) { }
    }

    static RemoteViews views(Context c) {
        GameState s = Game.state(c);
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_status);
        v.setTextViewText(R.id.w_stage, GameState.ZONE[s.zone()] + " " + s.stage + " · Lv." + s.level);
        v.setTextViewText(R.id.w_gold, GameState.fmt(s.gold) + " G" + (s.boss ? "  ·  보스전!" : ""));
        int gain = s.rebirthGain();
        v.setTextViewText(R.id.w_soul, gain > 0 ? "환생하면 영혼석 +" + gain : "환생까지 " + Math.max(0, GameState.REBIRTH_STAGE - s.stage) + "스테이지");
        int hero = c.getResources().getIdentifier("c01_icon", "drawable", c.getPackageName());
        if (hero != 0) v.setImageViewResource(R.id.w_hero, hero);
        // 배경화면판은 메뉴 화면을, 다른 판은 앱 첫 화면을 연다
        Class<?> target = WarriorWall.available(c) ? WallMenuActivity.class : MainActivity.class;
        Intent i = new Intent(c, target).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(c, 3, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        v.setOnClickPendingIntent(R.id.w_menu, pi);
        v.setOnClickPendingIntent(R.id.w_root, pi);
        return v;
    }
}
