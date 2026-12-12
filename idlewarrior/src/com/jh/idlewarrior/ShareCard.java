package com.jh.idlewarrior;

import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;

/**
 * 자랑하기: 지금 내 배경화면 전투 장면에 기록(스테이지·레벨·환생·파티·처치 수)을 얹은 세로 카드(1080x1350)를 만들어 공유한다.
 * 사진첩(Pictures/떠돌이전사)에 저장한 뒤 공유 창을 연다. 권한이 필요 없는 안드로이드 10 이상에서만.
 */
final class ShareCard {
    static final int CW = 1080, CH = 1350;

    private ShareCard() {}

    static Bitmap make(Context ctx, GameState s) {
        Bitmap b = Bitmap.createBitmap(CW, CH, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        WallScene w = new WallScene(ctx, s);
        w.locked = true;   // 상태 막대·안내는 빼고 장면만
        w.tut = 3;
        w.size(CW, CH);
        w.setBand(1);
        w.layout();
        w.draw(c);
        float d = CW / 360f;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(s.pixel ? Game.pixelFont(ctx, true) : android.graphics.Typeface.DEFAULT_BOLD);
        // 위: 제목 띠
        p.setShader(new LinearGradient(0, 0, 0, 120 * d, 0xE0140E09, 0x00140E09, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, CW, 120 * d, p);
        p.setShader(null);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(30 * d);
        p.setColor(0xFF2A1A0E);
        c.drawText("떠돌이 전사", CW / 2f + 2 * d, 52 * d + 2 * d, p);
        p.setColor(Ui.GOLD_LT);
        c.drawText("떠돌이 전사", CW / 2f, 52 * d, p);
        p.setTextSize(13 * d);
        p.setColor(0xFFF4E6C8);
        c.drawText("내 배경화면에서 싸우는 중!", CW / 2f, 76 * d, p);
        // 아래: 기록 판
        float top = CH - 128 * d;
        RectF r = new RectF(16 * d, top, CW - 16 * d, CH - 16 * d);
        p.setColor(0xF02A1C13);
        c.drawRoundRect(r, 14 * d, 14 * d, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.5f * d); p.setColor(0xFFB8892E);
        c.drawRoundRect(r, 14 * d, 14 * d, p);
        p.setStyle(Paint.Style.FILL);
        p.setTextSize(20 * d);
        p.setColor(Ui.GOLD_LT);
        c.drawText(GameState.ZONE[s.zone()] + " " + s.stage + " 스테이지", CW / 2f, top + 36 * d, p);
        p.setTextSize(14 * d);
        p.setColor(0xFFF4E6C8);
        int party = (s.allyLv(0) > 0 ? 1 : 0) + (s.allyLv(1) > 0 ? 1 : 0) + (s.allyLv(2) > 0 ? 1 : 0);
        c.drawText("Lv." + s.level + " " + s.jobTitle() + "  ·  환생 " + s.rebirths + "회  ·  동료 " + party + "명", CW / 2f, top + 64 * d, p);
        p.setTextSize(12.5f * d);
        c.drawText("지금까지 몬스터 " + String.format(java.util.Locale.KOREA, "%,d", s.totalKills) + "마리 처치  ·  최고 " + s.bestStage + " 스테이지", CW / 2f, top + 88 * d, p);
        p.setTextSize(11 * d);
        p.setColor(0xFFB89A74);
        c.drawText("바탕화면에서 자라는 방치형 RPG", CW / 2f, top + 108 * d, p);
        return b;
    }

    /** 카드를 사진첩에 저장하고 공유 창을 연다. 못 하면 이유를 돌려준다 (되면 null) */
    static String share(Context ctx, GameState s) {
        if (Build.VERSION.SDK_INT < 29) return "자랑하기는 안드로이드 10 이상에서 돼요";
        try {
            Bitmap b = make(ctx, s);
            ContentValues v = new ContentValues();
            v.put(MediaStore.Images.Media.DISPLAY_NAME, "warrior_" + System.currentTimeMillis() + ".png");
            v.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
            v.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/떠돌이전사");
            Uri uri = ctx.getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
            if (uri == null) return "사진을 저장하지 못했어요";
            try (java.io.OutputStream o = ctx.getContentResolver().openOutputStream(uri)) {
                b.compress(Bitmap.CompressFormat.PNG, 100, o);
            }
            b.recycle();
            Intent send = new Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri)
                    .putExtra(Intent.EXTRA_TEXT, "내 배경화면에서 전사가 " + s.stage + " 스테이지까지 왔어요! ⚔")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            ctx.startActivity(Intent.createChooser(send, "내 전투 자랑하기").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return null;
        } catch (Exception e) {
            return "카드를 만들지 못했어요";
        }
    }
}
