package com.inkshelf.reader;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** AniList 追踪：令牌手动粘贴，只在本机保存；所有请求直接走 graphql.anilist.co。 */
public final class Tracker {
    private static final String API = "https://graphql.anilist.co";
    private Tracker() {}

    public interface SearchCb { void on(List<Item> items, String error); }
    public interface SaveCb { void on(boolean ok, String message); }

    public static final class Item {
        public int id; public String title, cover;
    }

    public static String token(android.content.Context c) {
        return Store.sp(c).getString("anilist_token", "");
    }

    public static void setToken(android.content.Context c, String token) {
        Store.sp(c).edit().putString("anilist_token", token == null ? "" : token.trim()).apply();
    }

    public static String statusLabel(String s) {
        if ("CURRENT".equals(s)) return "在读";
        if ("COMPLETED".equals(s)) return "已读";
        if ("PAUSED".equals(s)) return "搁置";
        if ("DROPPED".equals(s)) return "放弃";
        if ("PLANNING".equals(s)) return "想读";
        return "未追踪";
    }

    public static void search(final String title, final SearchCb cb) {
        new Thread(() -> {
            try {
                JSONObject vars = new JSONObject();
                vars.put("search", title == null ? "" : title.trim());
                String q = "query($search:String){Page(perPage:8){media(search:$search,type:MANGA){"
                        + "id title{romaji native english} coverImage{medium}}}}";
                JSONObject root = post(q, vars, null);
                JSONObject page = root.optJSONObject("data");
                if (page == null) throw new Exception(error(root));
                JSONObject pg = page.optJSONObject("Page");
                JSONArray arr = pg == null ? null : pg.optJSONArray("media");
                List<Item> out = new ArrayList<>();
                if (arr != null) for (int i = 0; i < arr.length(); i++) {
                    JSONObject m = arr.optJSONObject(i); if (m == null) continue;
                    Item it = new Item();
                    it.id = m.optInt("id");
                    JSONObject t = m.optJSONObject("title");
                    it.title = t == null ? "" : first(t.optString("romaji"), t.optString("english"), t.optString("native"));
                    it.cover = m.optJSONObject("coverImage") == null ? "" : m.optJSONObject("coverImage").optString("medium");
                    if (it.id > 0) out.add(it);
                }
                cb.on(out, null);
            } catch (Throwable t) { cb.on(null, msg(t)); }
        }, "anilist-search").start();
    }

    public static void save(final String token, final int mediaId, final String status,
                            final int score, final int progress, final SaveCb cb) {
        new Thread(() -> {
            try {
                if (token == null || token.length() == 0) throw new Exception("还没有填写 AniList Token");
                JSONObject vars = new JSONObject();
                vars.put("mediaId", mediaId); vars.put("status", status);
                vars.put("score", score <= 0 ? JSONObject.NULL : score * 10);
                vars.put("progress", Math.max(0, progress));
                String q = "mutation($mediaId:Int,$status:MediaListStatus,$score:Int,$progress:Int){"
                        + "SaveMediaListEntry(mediaId:$mediaId,status:$status,scoreRaw:$score,progress:$progress){id status score progress}}";
                JSONObject root = post(q, vars, token);
                JSONObject data = root.optJSONObject("data");
                if (data == null || data.optJSONObject("SaveMediaListEntry") == null) throw new Exception(error(root));
                JSONObject e = data.optJSONObject("SaveMediaListEntry");
                cb.on(true, "已同步 AniList：" + statusLabel(e.optString("status"))
                        + " · 进度 " + e.optInt("progress") + " · 评分 " + e.optInt("score"));
            } catch (Throwable t) { cb.on(false, msg(t)); }
        }, "anilist-save").start();
    }

    private static JSONObject post(String query, JSONObject vars, String token) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(API).openConnection();
        c.setConnectTimeout(15000); c.setReadTimeout(20000);
        c.setRequestMethod("POST");
        c.setRequestProperty("Content-Type", "application/json");
        c.setRequestProperty("Accept", "application/json");
        if (token != null && token.length() > 0) c.setRequestProperty("Authorization", "Bearer " + token);
        c.setDoOutput(true);
        JSONObject body = new JSONObject();
        body.put("query", query); body.put("variables", vars == null ? new JSONObject() : vars);
        OutputStream out = c.getOutputStream();
        out.write(body.toString().getBytes(StandardCharsets.UTF_8)); out.close();
        int code = c.getResponseCode();
        BufferedReader r = new BufferedReader(new InputStreamReader(
                code >= 400 ? c.getErrorStream() : c.getInputStream(), StandardCharsets.UTF_8));
        StringBuilder b = new StringBuilder(); String line;
        while ((line = r.readLine()) != null) b.append(line);
        r.close(); c.disconnect();
        JSONObject root = new JSONObject(b.toString());
        if (code >= 400 && root.optJSONArray("errors") == null) throw new Exception("HTTP " + code);
        return root;
    }

    private static String error(JSONObject root) {
        JSONArray e = root.optJSONArray("errors");
        if (e != null && e.length() > 0) {
            JSONObject o = e.optJSONObject(0);
            return o == null ? "AniList 请求失败" : o.optString("message", "AniList 请求失败");
        }
        return "AniList 返回空数据";
    }

    private static String first(String... s) {
        for (String x : s) if (x != null && x.length() > 0) return x;
        return "";
    }

    private static String msg(Throwable t) {
        return t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
    }
}
