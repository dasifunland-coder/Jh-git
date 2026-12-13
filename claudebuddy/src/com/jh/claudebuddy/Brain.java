package com.jh.claudebuddy;

import org.json.JSONObject;

import java.util.Locale;

/**
 * PC에서 온 소식(이벤트)을 받아 캐릭터가 지금 무엇을 할지(자세)와 말풍선 문구를 정한다.
 * 안드로이드 그림과 상관없는 순수 자바라 시험하기 쉽다. 시간은 모두 밀리초(System.currentTimeMillis 기준).
 *
 * 소식 모양(PC 훅 스크립트가 ntfy로 보냄): {"e":"prompt|tool|ask|stop|end", "t":"Edit", "d":"player.gd"}
 */
public class Brain {
    public enum Pose { THINK, TYPE, READ, ASK, DONE, WALK, SLEEP }

    /** 일하는 자세가 새 소식 없이 이만큼 지나면 쉬러 간다(긴 명령은 소식 없이 몇 분 걸릴 수 있다). */
    static final long WORK_TIMEOUT = 10 * 60_000L;
    static final long ASK_TIMEOUT = 30 * 60_000L;
    static final long DONE_SHOW = 15_000L;
    static final long WALK_TO_SLEEP = 5 * 60_000L;

    Pose base = Pose.SLEEP;      // 마지막 소식이 정한 자세
    String text = "";            // 마지막 소식 말풍선
    long at = 0;                 // 마지막 소식 시각(0 = 아직 소식 없음)
    int toolsToday = 0;
    int dayKey = -1;

    /** ntfy 메시지 본문(우리 JSON)을 받는다. 알아볼 수 없으면 false. */
    public boolean onMessage(String body, long when) {
        try {
            JSONObject o = new JSONObject(body);
            return onEvent(o.optString("e"), o.optString("t"), o.optString("d"), when);
        } catch (Exception ex) {
            return false;
        }
    }

    public boolean onEvent(String e, String tool, String detail, long when) {
        if (when < at) return false;   // 늦게 도착한 옛 소식
        detail = clean(detail);
        switch (e == null ? "" : e) {
            case "prompt":
                base = Pose.THINK; text = "생각 중…"; break;
            case "tool":
                base = poseFor(tool); text = labelFor(tool, detail); countTool(when); break;
            case "ask":
                base = Pose.ASK;
                text = detail.toLowerCase(Locale.ROOT).contains("permission") ? "허락이 필요해요!" : "확인해 주세요!";
                break;
            case "stop":
                base = Pose.DONE; text = "다 했어요!"; break;
            case "end":
                base = Pose.WALK; text = "오늘 일 끝!"; break;
            default:
                return false;
        }
        at = when;
        return true;
    }

    private void countTool(long when) {
        int k = (int) (when / 86_400_000L);   // 날이 바뀌면 다시 센다(UTC 기준이면 충분)
        if (k != dayKey) { dayKey = k; toolsToday = 0; }
        toolsToday++;
    }

    static Pose poseFor(String tool) {
        if (tool == null) return Pose.TYPE;
        switch (tool) {
            case "Read": case "Grep": case "Glob": case "WebFetch": case "WebSearch":
            case "NotebookRead": case "LS":
                return Pose.READ;
            case "Task": case "Agent": case "TodoWrite": case "ExitPlanMode":
                return Pose.THINK;
            default:
                return Pose.TYPE;
        }
    }

    static String labelFor(String tool, String d) {
        String t = tool == null ? "" : tool;
        boolean has = d != null && !d.isEmpty();
        switch (t) {
            case "Edit": case "MultiEdit": case "NotebookEdit":
                return has ? "파일 고치는 중: " + d : "파일 고치는 중";
            case "Write":
                return has ? "파일 만드는 중: " + d : "파일 만드는 중";
            case "Read": case "NotebookRead":
                return has ? "파일 읽는 중: " + d : "파일 읽는 중";
            case "Bash": case "PowerShell":
                return has ? "명령 실행 중: " + d : "명령 실행 중";
            case "Grep": case "Glob": case "LS":
                return "코드 찾아보는 중";
            case "WebFetch": case "WebSearch":
                return "웹 찾아보는 중";
            case "Task": case "Agent":
                return "도우미 보내는 중";
            case "TodoWrite":
                return "할 일 정리 중";
            case "ExitPlanMode":
                return "계획 세우는 중";
            default:
                if (t.startsWith("mcp__")) return "연결된 도구 쓰는 중";
                return t.isEmpty() ? "작업 중" : "작업 중: " + t;
        }
    }

    /** 말풍선이 넘치지 않게 파일 이름 등을 다듬는다. */
    static String clean(String d) {
        if (d == null) return "";
        d = d.replace('\n', ' ').trim();
        if (d.length() > 28) d = d.substring(0, 27) + "…";
        return d;
    }

    /** 지금 자세(시간이 지나면 쉬거나 잔다). */
    public Pose pose(long now) {
        if (at == 0) return Pose.SLEEP;
        long age = now - at;
        switch (base) {
            case THINK: case TYPE: case READ:
                if (age < WORK_TIMEOUT) return base;
                return age < WORK_TIMEOUT + WALK_TO_SLEEP ? Pose.WALK : Pose.SLEEP;
            case ASK:
                if (age < ASK_TIMEOUT) return Pose.ASK;
                return age < ASK_TIMEOUT + WALK_TO_SLEEP ? Pose.WALK : Pose.SLEEP;
            case DONE:
                if (age < DONE_SHOW) return Pose.DONE;
                return age < DONE_SHOW + WALK_TO_SLEEP ? Pose.WALK : Pose.SLEEP;
            case WALK:
                return age < WALK_TO_SLEEP ? Pose.WALK : Pose.SLEEP;
            default:
                return Pose.SLEEP;
        }
    }

    /** 말풍선 첫 줄. null이면 말풍선 없음(자는 중). */
    public String bubble(long now, boolean connected) {
        Pose p = pose(now);
        if (at == 0) return connected ? "PC 소식 기다리는 중" : "PC와 이어지는 중…";
        if (p == Pose.SLEEP) return null;
        if (p == Pose.WALK && base != Pose.WALK) return base == Pose.DONE ? "다 했어요! 다음 일 기다리는 중" : "조용하네… 산책 중";
        return text;
    }

    /** 말풍선 둘째 줄: 연결 상태와 마지막 소식이 언제였는지. */
    public String sub(long now, boolean connected) {
        String c = connected ? "연결됨" : "다시 잇는 중";
        if (at == 0) return c;
        return c + " · " + ago(now - at) + (toolsToday > 0 ? " · 오늘 도구 " + toolsToday + "번" : "");
    }

    static String ago(long ms) {
        long s = Math.max(0, ms / 1000);
        if (s < 10) return "방금";
        if (s < 60) return s + "초 전";
        long m = s / 60;
        if (m < 60) return m + "분 전";
        long h = m / 60;
        if (h < 24) return h + "시간 전";
        return (h / 24) + "일 전";
    }

    // ---- 가짜 상태(시험 보기) ----
    private static final String[][] DEMO = {
            {"prompt", "", ""},
            {"tool", "Read", "player.gd"},
            {"tool", "Grep", ""},
            {"tool", "Edit", "player.gd"},
            {"tool", "Bash", "gradle"},
            {"ask", "", "Claude needs your permission to use Bash"},
            {"tool", "Write", "README.md"},
            {"stop", "", ""},
    };
    private int demoStep = 0;
    private long demoNext = 0;

    /** 가짜 상태 켜 두면 몇 초마다 다음 소식을 흉내 낸다. */
    public void demoTick(long now) {
        if (now < demoNext) return;
        String[] ev = DEMO[demoStep % DEMO.length];
        onEvent(ev[0], ev[1], ev[2], now);
        demoNext = now + (ev[0].equals("stop") ? 25_000 : ev[0].equals("ask") ? 9_000 : 6_000);
        demoStep++;
    }
}
