package com.jh.claudebuddy;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * ntfy 중계 서버의 주제(topic)를 계속 듣는다(JSON 줄 스트림).
 * 배경화면이 보일 때만 켜서 배터리를 아낀다. 끊기면 2초부터 최대 60초까지 늘려 가며 다시 잇는다.
 */
public class Feed {
    public interface Listener { void onMessage(String body, long whenMs); }

    private final String server, topic;
    private final Listener listener;
    private volatile boolean running;
    private volatile boolean connected;
    private volatile HttpURLConnection conn;
    private Thread thread;
    private long lastId = 0;     // 마지막으로 받은 메시지 시각(초): 다시 이을 때 놓친 것만 받는다

    public Feed(String server, String topic, Listener l) {
        this.server = server.endsWith("/") ? server.substring(0, server.length() - 1) : server;
        this.topic = topic;
        this.listener = l;
    }

    public boolean connected() { return connected; }

    public synchronized void start() {
        if (running || topic == null || topic.isEmpty()) return;
        running = true;
        thread = new Thread(this::loop, "buddy-feed");
        thread.setDaemon(true);
        thread.start();
    }

    public synchronized void stop() {
        running = false;
        connected = false;
        HttpURLConnection c = conn;
        if (c != null) try { c.disconnect(); } catch (Exception ignored) {}
        if (thread != null) thread.interrupt();
        thread = null;
    }

    private void loop() {
        long wait = 2000;
        while (running) {
            try {
                // 처음엔 가장 최근 소식 하나, 다시 이을 땐 놓친 소식부터
                String since = lastId > 0 ? String.valueOf(lastId + 1) : "latest";
                URL u = new URL(server + "/" + topic + "/json?since=" + since);
                HttpURLConnection c = (HttpURLConnection) u.openConnection();
                conn = c;
                c.setConnectTimeout(15_000);
                c.setReadTimeout(100_000);   // ntfy는 45초마다 keepalive를 보낸다
                c.setRequestProperty("User-Agent", "work-buddy-wallpaper");
                if (c.getResponseCode() != 200) throw new Exception("http " + c.getResponseCode());
                BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8));
                connected = true;
                wait = 2000;
                String line;
                while (running && (line = r.readLine()) != null) {
                    JSONObject o = new JSONObject(line);
                    if (!"message".equals(o.optString("event"))) continue;
                    long t = o.optLong("time", System.currentTimeMillis() / 1000);
                    lastId = Math.max(lastId, t);
                    listener.onMessage(o.optString("message"), t * 1000);
                }
            } catch (Exception ignored) {
            } finally {
                connected = false;
                HttpURLConnection c = conn;
                if (c != null) try { c.disconnect(); } catch (Exception ignored) {}
                conn = null;
            }
            if (!running) break;
            try { Thread.sleep(wait); } catch (InterruptedException ie) { break; }
            wait = Math.min(60_000, wait * 2);
        }
    }

    /** 폰에서 시험 소식 하나 보내기(설정 화면의 "시험 신호"). 성공하면 true. 메인 스레드에서 부르지 말 것. */
    public static boolean send(String server, String topic, String body) {
        try {
            String s = server.endsWith("/") ? server.substring(0, server.length() - 1) : server;
            HttpURLConnection c = (HttpURLConnection) new URL(s + "/" + topic).openConnection();
            c.setConnectTimeout(10_000);
            c.setReadTimeout(10_000);
            c.setDoOutput(true);
            c.setRequestMethod("POST");
            c.getOutputStream().write(body.getBytes(StandardCharsets.UTF_8));
            int code = c.getResponseCode();
            c.disconnect();
            return code == 200;
        } catch (Exception e) {
            return false;
        }
    }
}
