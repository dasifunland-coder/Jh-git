package com.jh.idlewarrior;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Firebase 무료 구간(Spark)으로 도는 서버. SDK 없이 REST로만 주고받아 APK가 가볍다.
 * 로그인: 익명 로그인(사람마다 번호 하나). 데이터:
 *   players/{uid}            nick, best, enh, reb, clan, at
 *   clans/{code}             name, leader, at
 *   clans/{code}/members/{uid}  nick, week, pts (그 주의 공성 피해 누계)
 * 공성 보스 체력은 혈맹원 수로 정하고, 피해는 혈맹원들의 이번 주 pts를 더한 값. 서버 규칙은 저장소 firestore.rules.
 * 키와 프로젝트 이름은 빌드할 때 환경 변수로 넣는다 (코드에는 없음).
 */
final class Firestore implements Net.Backend {
    private final String key, project;
    private final Net.Store st;
    private String idToken;
    private long idExp;

    Firestore(String key, String project, Net.Store st) {
        this.key = key;
        this.project = project;
        this.st = st;
    }

    @Override public boolean online() { return true; }

    private String root() { return "projects/" + project + "/databases/(default)/documents"; }
    private String api() { return "https://firestore.googleapis.com/v1/"; }

    // ---------- 로그인 ----------

    @Override public synchronized String uid() throws Exception {
        auth();
        return st.get("fb.uid");
    }

    private synchronized void auth() throws Exception {
        if (idToken != null && System.currentTimeMillis() < idExp) return;
        String rt = st.get("fb.rt");
        JSONObject r = null;
        if (rt != null) {
            try {
                r = (JSONObject) http("POST", "https://securetoken.googleapis.com/v1/token?key=" + enc(key),
                        "grant_type=refresh_token&refresh_token=" + enc(rt), "application/x-www-form-urlencoded", false);
                idToken = r.getString("id_token");
                st.put("fb.rt", r.getString("refresh_token"));
                st.put("fb.uid", r.getString("user_id"));
            } catch (Http e) {
                if (e.code != 400) throw e;
                st.put("fb.rt", null);   // 로그인이 풀렸다: 새로 만든다
                r = null;
            }
        }
        if (r == null) {
            r = (JSONObject) http("POST", "https://identitytoolkit.googleapis.com/v1/accounts:signUp?key=" + enc(key),
                    "{\"returnSecureToken\":true}", "application/json", false);
            idToken = r.getString("idToken");
            st.put("fb.rt", r.getString("refreshToken"));
            st.put("fb.uid", r.getString("localId"));
        }
        long sec = r.has("expires_in") ? r.optLong("expires_in", 3600) : r.optLong("expiresIn", 3600);
        idExp = System.currentTimeMillis() + Math.max(300, sec - 120) * 1000L;
    }

    // ---------- 랭킹 ----------

    @Override public void push(Net.Entry me) throws Exception {
        auth();
        JSONObject f = new JSONObject()
                .put("nick", str(me.nick)).put("best", num(me.best)).put("enh", num(me.enh)).put("reb", num(me.reb))
                .put("clan", str(me.clan)).put("at", num(System.currentTimeMillis()));
        commit(new JSONArray().put(upsert("players/" + me.uid, f)));
    }

    @Override public Net.Board top(int board, Net.Entry me) throws Exception {
        auth();
        String k = Net.BOARD_KEY[board];
        JSONObject q = new JSONObject().put("structuredQuery", new JSONObject()
                .put("from", new JSONArray().put(new JSONObject().put("collectionId", "players")))
                .put("orderBy", new JSONArray().put(new JSONObject().put("field", field(k)).put("direction", "DESCENDING")))
                .put("limit", 30));
        JSONArray rows = (JSONArray) http("POST", api() + root() + ":runQuery", q.toString(), "application/json", true);
        List<Net.Entry> all = new ArrayList<>();
        boolean meIn = false;
        for (int i = 0; i < rows.length(); i++) {
            JSONObject doc = rows.getJSONObject(i).optJSONObject("document");
            if (doc == null) continue;
            Net.Entry e = entry(doc);
            if (e.uid.equals(me.uid)) { e = me; meIn = true; }
            all.add(e);
        }
        Net.Board bd = Net.rank(all, board, me);
        if (!meIn) bd.top.remove(me);
        long above = count(k, me.score(board));
        bd.myRank = above >= 0 ? above + 1 : 0;
        bd.total = count(null, 0);
        return bd;
    }

    static Net.Entry entry(JSONObject doc) {
        JSONObject f = doc.optJSONObject("fields");
        if (f == null) f = new JSONObject();
        Net.Entry e = new Net.Entry();
        String name = doc.optString("name");
        e.uid = name.substring(name.lastIndexOf('/') + 1);
        e.nick = sval(f, "nick");
        if (e.nick.isEmpty()) e.nick = Net.defaultNick(e.uid);
        e.clan = sval(f, "clan");
        e.best = lval(f, "best");
        e.enh = lval(f, "enh");
        e.reb = lval(f, "reb");
        return e;
    }

    /** players에서 k가 v보다 큰 사람 수 (k가 null이면 전체). 실패하면 -1 */
    private long count(String k, long v) {
        try {
            JSONObject sq = new JSONObject().put("from", new JSONArray().put(new JSONObject().put("collectionId", "players")));
            if (k != null) sq.put("where", new JSONObject().put("fieldFilter", new JSONObject()
                    .put("field", field(k)).put("op", "GREATER_THAN").put("value", num(v))));
            JSONObject q = new JSONObject().put("structuredAggregationQuery", new JSONObject()
                    .put("structuredQuery", sq)
                    .put("aggregations", new JSONArray().put(new JSONObject().put("alias", "n").put("count", new JSONObject()))));
            JSONArray r = (JSONArray) http("POST", api() + root() + ":runAggregationQuery", q.toString(), "application/json", true);
            return lval(r.getJSONObject(0).getJSONObject("result").getJSONObject("aggregateFields"), "n");
        } catch (Exception e) {
            return -1;
        }
    }

    // ---------- 혈맹 ----------

    @Override public Net.Clan create(String name, Net.Entry me, long week) throws Exception {
        auth();
        Random r = new Random();
        for (int tries = 0; tries < 4; tries++) {
            String code = Net.newCode(r);
            JSONArray w = new JSONArray()
                    .put(new JSONObject().put("update", doc("clans/" + code, new JSONObject()
                            .put("name", str(name)).put("leader", str(me.uid)).put("at", num(System.currentTimeMillis()))))
                            .put("currentDocument", new JSONObject().put("exists", false)))
                    .put(memberWrite(code, me, week, 0));
            try {
                commit(w);
                return clan(code, me.uid, week);
            } catch (Http e) {
                if (e.code != 400 && e.code != 409) throw e;   // 같은 코드가 이미 있으면 다른 코드로
            }
        }
        throw new Net.Err("혈맹을 만들지 못했어요. 잠시 뒤 다시 해 주세요");
    }

    @Override public Net.Clan join(String code, Net.Entry me, long week) throws Exception {
        auth();
        Net.Clan c = clan(code, me.uid, week);
        if (c == null) return null;
        boolean already = false;
        for (Net.Member m : c.members) if (m.uid.equals(me.uid)) already = true;
        if (already) return c;
        if (c.members.size() >= Net.MAX_MEMBERS) throw new Net.Err("혈맹이 꽉 찼어요 (" + Net.MAX_MEMBERS + "명)");
        commit(new JSONArray().put(memberWrite(code, me, week, 0)));
        return clan(code, me.uid, week);
    }

    @Override public void leave(String code, String uid) throws Exception {
        auth();
        commit(new JSONArray().put(new JSONObject().put("delete", root() + "/clans/" + code + "/members/" + uid)));
    }

    @Override public Net.Clan clan(String code, String uid, long week) throws Exception {
        auth();
        JSONObject d;
        try {
            d = (JSONObject) http("GET", api() + root() + "/clans/" + code, null, null, true);
        } catch (Http e) {
            if (e.code == 404) return null;
            throw e;
        }
        Net.Clan c = new Net.Clan();
        c.code = code;
        c.week = week;
        JSONObject f = d.optJSONObject("fields");
        c.name = sval(f, "name");
        c.leader = sval(f, "leader");
        JSONObject list = (JSONObject) http("GET", api() + root() + "/clans/" + code + "/members?pageSize=50", null, null, true);
        JSONArray docs = list.optJSONArray("documents");
        if (docs != null) for (int i = 0; i < docs.length(); i++) {
            JSONObject md = docs.getJSONObject(i);
            JSONObject mf = md.optJSONObject("fields");
            Net.Member m = new Net.Member();
            String n = md.optString("name");
            m.uid = n.substring(n.lastIndexOf('/') + 1);
            m.nick = sval(mf, "nick");
            if (m.nick.isEmpty()) m.nick = Net.defaultNick(m.uid);
            m.pts = lval(mf, "week") == week ? lval(mf, "pts") : 0;   // 지난주 피해는 세지 않는다
            m.me = m.uid.equals(uid);
            c.members.add(m);
        }
        c.sort();
        return c;
    }

    @Override public void siege(String code, Net.Entry me, long week, long weekPts) throws Exception {
        auth();
        commit(new JSONArray().put(upsert("clans/" + code + "/members/" + me.uid,
                new JSONObject().put("nick", str(me.nick)).put("week", num(week)).put("pts", num(weekPts)))));
    }

    private JSONObject memberWrite(String code, Net.Entry me, long week, long pts) throws JSONException {
        return new JSONObject().put("update", doc("clans/" + code + "/members/" + me.uid, new JSONObject()
                .put("nick", str(me.nick)).put("week", num(week)).put("pts", num(pts))));
    }

    private void commit(JSONArray writes) throws Exception {
        http("POST", api() + root() + ":commit", new JSONObject().put("writes", writes).toString(), "application/json", true);
    }

    /** 문서의 이 필드들만 쓴다 (없으면 만든다) */
    private JSONObject upsert(String path, JSONObject fields) throws JSONException {
        JSONArray ks = new JSONArray();
        java.util.Iterator<String> it = fields.keys();
        while (it.hasNext()) ks.put(it.next());
        return new JSONObject().put("update", doc(path, fields)).put("updateMask", new JSONObject().put("fieldPaths", ks));
    }

    private JSONObject doc(String path, JSONObject fields) throws JSONException {
        return new JSONObject().put("name", root() + "/" + path).put("fields", fields);
    }

    // ---------- 값 바꾸기 ----------

    static JSONObject str(String s) throws JSONException { return new JSONObject().put("stringValue", s == null ? "" : s); }
    static JSONObject num(long v) throws JSONException { return new JSONObject().put("integerValue", String.valueOf(v)); }
    static JSONObject field(String k) throws JSONException { return new JSONObject().put("fieldPath", k); }

    static String sval(JSONObject f, String k) {
        if (f == null) return "";
        JSONObject v = f.optJSONObject(k);
        return v == null ? "" : v.optString("stringValue", "");
    }

    static long lval(JSONObject f, String k) {
        if (f == null) return 0;
        JSONObject v = f.optJSONObject(k);
        if (v == null) return 0;
        if (v.has("integerValue")) {
            try { return Long.parseLong(v.optString("integerValue")); } catch (NumberFormatException e) { return 0; }
        }
        return Math.round(v.optDouble("doubleValue", 0));
    }

    private static String enc(String s) throws java.io.UnsupportedEncodingException { return URLEncoder.encode(s, "UTF-8"); }

    // ---------- HTTP ----------

    static final class Http extends Net.Err {
        final int code;
        Http(int code, String body) {
            super(code == 403 || code == 401 ? "서버가 요청을 막았어요 (규칙 확인 필요)" : "서버 응답 " + code);
            this.code = code;
        }
    }

    private Object http(String method, String url, String body, String type, boolean authed) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        try {
            c.setConnectTimeout(8000);
            c.setReadTimeout(10000);
            c.setRequestMethod(method);
            if (authed) c.setRequestProperty("Authorization", "Bearer " + idToken);
            if (body != null) {
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", type + "; charset=utf-8");
                try (OutputStream o = c.getOutputStream()) { o.write(body.getBytes(StandardCharsets.UTF_8)); }
            }
            int code = c.getResponseCode();
            String text = read(code >= 400 ? c.getErrorStream() : c.getInputStream());
            if (code >= 400) throw new Http(code, text);
            text = text.trim();
            if (text.isEmpty()) return new JSONObject();
            return text.startsWith("[") ? new JSONArray(text) : new JSONObject(text);
        } catch (java.io.IOException e) {
            throw new Net.Err("서버에 연결하지 못했어요. 인터넷을 확인해 주세요");
        } finally {
            c.disconnect();
        }
    }

    private static String read(InputStream in) throws java.io.IOException {
        if (in == null) return "";
        try (InputStream i = in) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = i.read(buf)) > 0) b.write(buf, 0, n);
            return b.toString("UTF-8");
        }
    }
}
