package com.jh.tmpl;

import java.util.Locale;

/**
 * 게임 규칙과 진행(안드로이드 없이 순수 자바라 단위 시험이 쉽다).
 * 틀: 보일 때 초마다 점수가 쌓이고, 빈 곳 톡 = 콤보(1.6초 안에 이어 톡). 콤보 COMBO_RELEASE마다 '해방'.
 * 꺼져 있던 시간은 켤 때 절반 속도로 최대 8시간 정산(catchUp).
 * 새 게임은 이 파일의 점수·rate()·tap()을 자기 규칙으로 바꾼다. save()/load() 형식은 key=value; 라 필드 추가가 쉽다.
 */
public final class Tmpl {
    public static final int COMBO_RELEASE = 12;
    static final double COMBO_GAP = 1.6, OFFLINE_RATE = 0.5, OFFLINE_MAX_H = 8;

    public double points;
    public long lastSeen;
    /** 지금 콤보(이어 톡한 수)와 남은 시간. 저장하지 않는다 */
    public int combo;
    double comboLeft;

    /** 초당 점수 */
    public double rate() { return 1; }

    public void step(double dt) {
        points += rate() * dt;
        if (combo > 0 && (comboLeft -= dt) <= 0) combo = 0;
    }

    /** 빈 곳 톡. 이번 콤보 수를 돌려준다(콤보가 COMBO_RELEASE의 배수면 해방) */
    public int tap() {
        combo++;
        comboLeft = COMBO_GAP;
        points += 1 + combo;
        return combo;
    }

    public static boolean isRelease(int combo) { return combo > 0 && combo % COMBO_RELEASE == 0; }

    /** 밀린 시간 정산. 1분 넘게 꺼져 있었으면 요약 한 줄, 아니면 null */
    public String catchUp(long now) {
        if (lastSeen <= 0 || now <= lastSeen) { lastSeen = now; return null; }
        double sec = Math.min(OFFLINE_MAX_H * 3600, (now - lastSeen) / 1000.0);
        lastSeen = now;
        if (sec < 60) return null;
        double got = rate() * sec * OFFLINE_RATE;
        points += got;
        return hours(sec) + " 동안 점수 " + fmt(got) + "점을 모았어요";
    }

    static String hours(double sec) {
        if (sec >= 3600) return String.format(Locale.US, "%.0f시간", Math.floor(sec / 3600));
        return String.format(Locale.US, "%.0f분", Math.floor(sec / 60));
    }

    public static String fmt(double v) {
        if (v >= 10000) return String.format(Locale.US, "%.1f만", v / 10000);
        return String.valueOf((long) Math.floor(v));
    }

    public String save() {
        return "v=1;points=" + points + ";seen=" + lastSeen;
    }

    public static Tmpl load(String s) {
        Tmpl g = new Tmpl();
        if (s == null) return g;
        for (String kv : s.split(";")) {
            int i = kv.indexOf('=');
            if (i <= 0) continue;
            String k = kv.substring(0, i), v = kv.substring(i + 1);
            try {
                switch (k) {
                    case "points": g.points = Double.parseDouble(v); break;
                    case "seen": g.lastSeen = Long.parseLong(v); break;
                    default: break;
                }
            } catch (NumberFormatException ignored) { }
        }
        return g;
    }
}
