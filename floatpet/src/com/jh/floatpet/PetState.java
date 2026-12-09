package com.jh.floatpet;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Map;
import java.util.Random;
import java.util.TimeZone;

/** 펫의 상태와 게임 규칙. 안드로이드 API에 의존하지 않는다. */
public class PetState {
    public static final int EGG = 0, BABY = 1, CHILD = 2, ADULT = 3;

    public static final int EV_HUNGRY = 1, EV_SAD = 2, EV_POOP = 4, EV_SICK = 8,
            EV_SLEEP = 16, EV_DEAD = 32, EV_GROW = 64, EV_WAKE = 128;

    static final long MIN = 60000L;
    public static final int EGG_MIN = 5;            // 알: 5분
    public static final int BABY_MIN = 24 * 60;     // 아기: 1일
    public static final int CHILD_MIN = 72 * 60;    // 어린이: 3일
    public static final int MAX = 4;                // 하트 최대치
    static final int SLEEP_HOUR = 22, WAKE_HOUR = 8;

    // 저장되는 값
    public long lastSim;
    public int stage, variant, hunger, happy, weight, poop, mistakes;
    public boolean sick, asleep, lightsOff, dead;
    public int ageMin, hungerT, happyT, poopT, neglectT, sickT, starveT, dirtyT, lightT, deathCause;

    // 저장되지 않는 값
    public transient String fx;
    private transient Random rnd = new Random();
    public transient TimeZone tz = TimeZone.getDefault();

    public void reset(long now) {
        lastSim = now;
        stage = EGG; variant = 0; hunger = 0; happy = 0; weight = 0; poop = 0; mistakes = 0;
        sick = asleep = lightsOff = dead = false;
        ageMin = hungerT = happyT = poopT = neglectT = sickT = starveT = dirtyT = lightT = deathCause = 0;
    }

    /** 마지막 계산 이후 흐른 실제 시간만큼 1분 단위로 진행한다. 새로 생긴 사건을 비트로 돌려준다. */
    public int simulate(long now) {
        if (lastSim == 0 || now < lastSim) { lastSim = now; return 0; }
        long steps = (now - lastSim) / MIN;
        if (steps <= 0) return 0;
        long run = Math.min(steps, 60L * 24 * 60);
        long t = lastSim + (steps - run) * MIN;
        int ev = 0;
        for (long i = 0; i < run; i++) {
            t += MIN;
            ev |= step(t);
        }
        lastSim += steps * MIN;
        return ev;
    }

    private int hourOf(long t) {
        return (int) (((t + tz.getOffset(t)) / 3600000L) % 24);
    }

    private int interval(int baby, int child, int adult) {
        return stage == BABY ? baby : stage == CHILD ? child : adult;
    }

    private int step(long t) {
        if (dead) return 0;
        int ev = 0;
        ageMin++;
        if (stage == EGG) {
            if (ageMin >= EGG_MIN) {
                stage = BABY; hunger = 2; happy = 2; weight = 5;
                ev |= EV_GROW;
            }
            return ev;
        }
        int hr = hourOf(t);
        boolean night = hr >= SLEEP_HOUR || hr < WAKE_HOUR;
        if (night && !asleep) {
            asleep = true; lightT = 0;
            if (!lightsOff) ev |= EV_SLEEP;
        } else if (!night && asleep) {
            asleep = false; lightsOff = false;
            ev |= EV_WAKE;
        }

        if (asleep) {
            if (!lightsOff && ++lightT == 60) mistakes++;
        } else {
            if (++hungerT >= interval(60, 120, 180)) {
                hungerT = 0;
                if (hunger > 0 && --hunger == 0) ev |= EV_HUNGRY;
            }
            if (++happyT >= interval(70, 140, 200)) {
                happyT = 0;
                if (happy > 0 && --happy == 0) ev |= EV_SAD;
            }
            if (++poopT >= 180) {
                poopT = 0;
                if (poop < 4) { poop++; ev |= EV_POOP; }
            }
            if (poop > 0) {
                if (++dirtyT >= 360 && !sick) { sick = true; sickT = 0; mistakes++; ev |= EV_SICK; }
            } else {
                dirtyT = 0;
            }
            if (!sick && rnd.nextInt(4 * 14 * 60) == 0) { sick = true; sickT = 0; ev |= EV_SICK; }
            if (hunger == 0 || happy == 0) {
                if (++neglectT % 120 == 0) mistakes++;
            } else {
                neglectT = 0;
            }
            if (sick && ++sickT >= 720) { die(1); return ev | EV_DEAD; }
            if (hunger == 0) {
                if (++starveT >= 720) { die(2); return ev | EV_DEAD; }
            } else {
                starveT = 0;
            }
        }

        if (stage == BABY && ageMin >= EGG_MIN + BABY_MIN) {
            stage = CHILD; ev |= EV_GROW;
        } else if (stage == CHILD && ageMin >= EGG_MIN + BABY_MIN + CHILD_MIN) {
            stage = ADULT;
            variant = mistakes <= 2 ? 0 : mistakes <= 6 ? 1 : 2;
            ev |= EV_GROW;
        }
        return ev;
    }

    private void die(int cause) {
        dead = true; deathCause = cause; asleep = false; lightsOff = false;
    }

    // ---------- 돌봄 행동 ----------

    private String blocked() {
        if (dead) return "몽글이는 하늘나라에 있어요…";
        if (stage == EGG) return "아직 알이에요. 조금만 기다려 주세요!";
        if (asleep) return "쉿! 자고 있어요 💤";
        return null;
    }

    public String feed() {
        String b = blocked(); if (b != null) return b;
        if (sick) return "아파서 먹기 싫대요. 약부터 주세요!";
        if (hunger >= MAX) return "배불러서 고개를 저어요!";
        hunger++; weight++; hungerT = 0; fx = "🍚";
        return "냠냠! 맛있게 먹었어요";
    }

    public String snack() {
        String b = blocked(); if (b != null) return b;
        if (sick) return "아파서 먹기 싫대요. 약부터 주세요!";
        if (happy < MAX) happy++;
        weight += 2; fx = "🍬";
        return "달콤해! 기분이 좋아졌어요";
    }

    /** 미니게임을 시작해도 되는지. 안 되면 이유를 돌려준다. */
    public String canPlay() {
        String b = blocked(); if (b != null) return b;
        if (sick) return "아파서 놀 수 없어요. 약부터 주세요!";
        return null;
    }

    public String played(boolean won) {
        if (weight > 1) weight--;
        happyT = 0;
        if (won) {
            if (happy < MAX) happy++;
            fx = "🎉";
            return "이겼다! 신나게 놀았어요";
        }
        fx = "💦";
        return "아쉽다… 다음엔 꼭 이겨요!";
    }

    public String clean() {
        if (dead) return blocked();
        if (poop == 0) return "이미 깨끗해요!";
        poop = 0; dirtyT = 0; fx = "✨";
        return "깨끗하게 치웠어요";
    }

    public String medicine() {
        String b = blocked(); if (b != null) return b;
        if (!sick) return "아프지 않아요!";
        sick = false; sickT = 0; fx = "💊";
        return "약을 먹고 나았어요";
    }

    public String light() {
        if (dead) return blocked();
        if (stage == EGG) return "아직 알이에요!";
        if (!asleep) return "아직 잘 시간이 아니에요 (밤 10시에 자요)";
        lightsOff = !lightsOff;
        return lightsOff ? "불을 껐어요. 잘 자요 🌙" : "불을 켰어요";
    }

    // ---------- 표시용 ----------

    /** 지금 돌봄이 필요한 이유. 없으면 null. */
    public String need() {
        if (dead) return "몽글이가 하늘나라로 떠났어요… 🪽";
        if (stage == EGG) return null;
        if (sick) return "몽글이가 아파요! 약을 주세요 💊";
        if (hunger == 0) return "배가 고파요! 밥을 주세요 🍚";
        if (asleep && !lightsOff) return "졸려요… 불을 꺼 주세요 💡";
        if (poop > 0) return "똥을 쌌어요! 치워 주세요 💩";
        if (happy == 0) return "심심해요! 놀아 주세요 🎮";
        return null;
    }

    public String name() {
        if (dead) return "하늘나라 몽글이";
        switch (stage) {
            case EGG: return "알";
            case BABY: return "아기 몽글이";
            case CHILD: return "꼬마 몽글이";
            default: return variant == 0 ? "별몽" : variant == 1 ? "몽실" : "뿔몽";
        }
    }

    public String ageText() {
        if (stage == EGG) return "곧 태어나요";
        int d = ageMin / 1440;
        return d == 0 ? (ageMin / 60) + "시간째" : (d + 1) + "일째";
    }

    // ---------- 저장 ----------

    public interface Sink { void put(String k, String v); }

    public void save(Sink out) {
        try {
            for (Field f : PetState.class.getDeclaredFields()) {
                int m = f.getModifiers();
                if (Modifier.isStatic(m) || Modifier.isTransient(m)) continue;
                out.put(f.getName(), String.valueOf(f.get(this)));
            }
        } catch (IllegalAccessException e) {
            throw new RuntimeException(e);
        }
    }

    public void load(Map<String, ?> in) {
        try {
            for (Field f : PetState.class.getDeclaredFields()) {
                int m = f.getModifiers();
                if (Modifier.isStatic(m) || Modifier.isTransient(m)) continue;
                Object v = in.get(f.getName());
                if (v == null) continue;
                String s = v.toString();
                if (f.getType() == int.class) f.setInt(this, Integer.parseInt(s));
                else if (f.getType() == long.class) f.setLong(this, Long.parseLong(s));
                else if (f.getType() == boolean.class) f.setBoolean(this, Boolean.parseBoolean(s));
            }
        } catch (IllegalAccessException e) {
            throw new RuntimeException(e);
        }
    }
}
