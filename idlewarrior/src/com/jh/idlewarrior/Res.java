package com.jh.idlewarrior;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.media.SoundPool;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashSet;

/**
 * 그림·소리·글꼴을 R 없이 assets/idlewarrior/ 에서 이름으로 읽는다.
 * 모음 앱(수족관 벽지)은 이 소스와 assets 폴더를 그대로 함께 넣으므로, 패키지가 달라도 똑같이 찾는다(종이 벽지 연결 규칙 2-1).
 *  - 그림은 v46부터 파일 없이 전부 코드 종이(Kiri·KiriMon·KiriItem·KiriFx·KiriProp)가 같은 이름으로 그린다. img/<이름>.png 를 넣으면 코드에 없는 이름만 그 파일로 읽는다
 *  - 소리 snd/<이름>.ogg (예전 res/raw), 글꼴 font/<이름>.ttf (예전 res/font)
 * 앞에 게임 id 폴더(idlewarrior/)를 둬서 다른 게임의 assets와 이름이 겹치지 않는다.
 */
public final class Res {
    static final String ROOT = "idlewarrior/";
    private static HashSet<String> imgs;

    private Res() {}

    /** 그 이름의 그림이 있는지 (목록은 처음 한 번만 읽는다) */
    public static boolean has(Context c, String name) {
        if (Paper.ON && Kiri.can(name)) return true;   // 코드 종이 그림으로 바뀐 이름
        return names(c).contains(name);
    }

    private static synchronized HashSet<String> names(Context c) {
        if (imgs == null) {
            HashSet<String> s = new HashSet<>();
            try {
                String[] l = c.getAssets().list(ROOT + "img");
                if (l != null) for (String f : l) if (f.endsWith(".png")) s.add(f.substring(0, f.length() - 4));
            } catch (IOException ignored) { }
            imgs = s;
        }
        return imgs;
    }

    /** 그림 한 장. 없으면 null. 화면 밀도에 맞춰 키우지 않는다(예전 drawable-nodpi와 같음) */
    public static Bitmap bitmap(Context c, String name) {
        if (Paper.ON) {   // 코드로 그린 종이 그림이 있으면 그것을 먼저 (그림 파일은 단계마다 줄여 간다)
            Bitmap k = Kiri.bitmap(name);
            if (k != null) return k;
        }
        if (!has(c, name)) return null;
        try (InputStream in = c.getAssets().open(ROOT + "img/" + name + ".png")) {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inScaled = false;
            return BitmapFactory.decodeStream(in, null, o);
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    /** 글꼴. 못 읽으면 null */
    public static Typeface font(Context c, String name) {
        try {
            return Typeface.createFromAsset(c.getAssets(), ROOT + "font/" + name + ".ttf");
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** 소리 하나를 SoundPool에 올린다. 없으면 0 */
    public static int sound(SoundPool pool, Context c, String name) {
        try (AssetFileDescriptor fd = c.getAssets().openFd(ROOT + "snd/" + name + ".ogg")) {
            return pool.load(fd, 1);
        } catch (IOException | RuntimeException e) {
            return 0;
        }
    }

    /** 그 이름의 소리 파일이 있는지 (테스트용) */
    static boolean hasSound(Context c, String name) {
        try (InputStream in = c.getAssets().open(ROOT + "snd/" + name + ".ogg")) {
            return true;
        } catch (IOException e) {
            return false;
        }
    }
}
