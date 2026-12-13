package com.jh.bricks;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/**
 * 블럭 뒤 사진: 사용자가 시스템 사진 선택기로 고른 사진을 앱 폴더에 작게 복사해 둔다(권한 필요 없음, 원본 경로를 기억하지 않음).
 * 배경화면은 prefs "photo"(바뀐 시각)를 보고 다시 읽는다.
 */
final class Photo {
    private Photo() { }

    static final int MAX = 1600;

    /** 파일 이름 앞에 게임 id(모음 앱에 붙어도 다른 벽지와 안 섞이게) */
    static File file(Context c) {
        File f = new File(c.getFilesDir(), "bricks_under_photo.jpg");
        File old = new File(c.getFilesDir(), "under_photo.jpg");
        //noinspection ResultOfMethodCallIgnored
        if (!f.exists() && old.exists()) old.renameTo(f); // v3에서 고른 사진 옮기기
        return f;
    }

    static long version(Context c) { return Store.prefs(c).getLong("photo", 0); }

    static boolean has(Context c) { return version(c) > 0 && file(c).exists(); }

    /** 고른 사진을 긴 변 MAX 이하로 줄이고 돌려 세워 저장. 실패하면 false */
    static boolean importFrom(Context c, Uri uri) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            try (InputStream in = c.getContentResolver().openInputStream(uri)) { BitmapFactory.decodeStream(in, null, o); }
            if (o.outWidth <= 0 || o.outHeight <= 0) return false;
            int sample = 1;
            while (Math.max(o.outWidth, o.outHeight) / (sample * 2) >= MAX) sample *= 2;
            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = sample;
            Bitmap b;
            try (InputStream in = c.getContentResolver().openInputStream(uri)) { b = BitmapFactory.decodeStream(in, null, o2); }
            if (b == null) return false;
            int deg = 0;
            try (InputStream in = c.getContentResolver().openInputStream(uri)) {
                int or = new ExifInterface(in).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
                deg = or == ExifInterface.ORIENTATION_ROTATE_90 ? 90 : or == ExifInterface.ORIENTATION_ROTATE_180 ? 180 : or == ExifInterface.ORIENTATION_ROTATE_270 ? 270 : 0;
            } catch (Exception ignored) { }
            float k = Math.min(1f, MAX / (float) Math.max(b.getWidth(), b.getHeight()));
            if (deg != 0 || k < 1f) {
                Matrix m = new Matrix();
                m.postScale(k, k);
                m.postRotate(deg);
                Bitmap r = Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true);
                if (r != b) b.recycle();
                b = r;
            }
            File tmp = new File(c.getFilesDir(), "bricks_under_photo.tmp");
            try (FileOutputStream out = new FileOutputStream(tmp)) { b.compress(Bitmap.CompressFormat.JPEG, 88, out); }
            b.recycle();
            if (!tmp.renameTo(file(c))) return false;
            Store.prefs(c).edit().putLong("photo", System.currentTimeMillis()).apply();
            return true;
        } catch (Exception | OutOfMemoryError e) {
            return false;
        }
    }

    static void clear(Context c) {
        //noinspection ResultOfMethodCallIgnored
        file(c).delete();
        Store.prefs(c).edit().putLong("photo", 0).apply();
    }

    /** 저장해 둔 사진(없으면 null). 화면 높이 이하로만 읽어 메모리 아낌 */
    static Bitmap load(Context c) {
        if (!has(c)) return null;
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inPreferredConfig = Bitmap.Config.RGB_565;
            return BitmapFactory.decodeFile(file(c).getAbsolutePath(), o);
        } catch (OutOfMemoryError e) {
            return null;
        }
    }
}
