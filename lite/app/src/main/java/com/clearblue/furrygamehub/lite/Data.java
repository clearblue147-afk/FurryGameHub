package com.clearblue.furrygamehub.lite;

import android.content.Context;
import android.content.res.AssetManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

/** Loads the compact index: name, platforms and link only. */
final class Data {

    static final class App {
        final String name;
        final String[] platforms;
        final String link;
        final boolean reviewed;

        App(String name, String[] platforms, String link, boolean reviewed) {
            this.name = name;
            this.platforms = platforms;
            this.link = link;
            this.reviewed = reviewed;
        }
    }

    static final class Site {
        final String name;
        final String link;

        Site(String name, String link) {
            this.name = name;
            this.link = link;
        }
    }

    final List<App> apps = new ArrayList<>(18200);
    final List<Site> domestic = new ArrayList<>(100);
    final List<Site> foreign = new ArrayList<>(180);
    int reviewed;
    int unreviewed;

    static Data load(Context c) {
        Data d = new Data();
        try {
            JSONArray reviewed = new JSONArray(read(c.getAssets(), "apps_reviewed.json"));
            for (int i = 0; i < reviewed.length(); i++) {
                Data.App app = app(reviewed.getJSONArray(i), true);
                d.apps.add(app);
                d.reviewed++;
            }
            JSONArray unreviewed = new JSONArray(read(c.getAssets(), "apps_unreviewed.json"));
            for (int i = 0; i < unreviewed.length(); i++) {
                Data.App app = app(unreviewed.getJSONArray(i), false);
                d.apps.add(app);
                d.unreviewed++;
            }
            JSONObject sites = new JSONObject(read(c.getAssets(), "sites.json"));
            readSites(sites.optJSONArray("domestic"), d.domestic);
            readSites(sites.optJSONArray("foreign"), d.foreign);
        } catch (Exception e) {
            throw new IllegalStateException("Cannot read bundled index", e);
        }
        return d;
    }

    private static App app(JSONArray row, boolean reviewed) {
        String name = row.optString(0, "");
        JSONArray p = row.optJSONArray(1);
        String[] platforms;
        if (p == null) {
            platforms = new String[0];
        } else {
            platforms = new String[p.length()];
            for (int i = 0; i < p.length(); i++) platforms[i] = p.optString(i, "");
        }
        return new App(name, platforms, row.optString(2, ""), reviewed);
    }

    private static void readSites(JSONArray arr, List<Site> out) {
        if (arr == null) return;
        for (int i = 0; i < arr.length(); i++) {
            JSONArray row = arr.optJSONArray(i);
            if (row == null) continue;
            String name = row.optString(0, "");
            String link = row.optString(1, "");
            if (!name.isEmpty() && !link.isEmpty()) out.add(new Site(name, link));
        }
    }

    private static String read(AssetManager am, String name) throws Exception {
        InputStream in = am.open(name);
        BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        StringBuilder b = new StringBuilder(2_000_000);
        char[] buf = new char[8192];
        int n;
        while ((n = r.read(buf)) >= 0) b.append(buf, 0, n);
        r.close();
        return b.toString();
    }

    /** One platform label, or several joined with " / ". */
    static String platformLabel(Context c, String[] platforms) {
        if (platforms == null || platforms.length == 0) return c.getString(R.string.platform_unknown);
        LinkedHashSet<Integer> ids = new LinkedHashSet<>();
        for (String p : platforms) {
            if (p == null) continue;
            String k = p.trim().toLowerCase(Locale.ROOT);
            int id;
            switch (k) {
                case "android": id = R.string.platform_android; break;
                case "windows": id = R.string.platform_windows; break;
                case "linux": id = R.string.platform_linux; break;
                case "macos":
                case "mac os":
                case "osx": id = R.string.platform_macos; break;
                case "ios": id = R.string.platform_ios; break;
                case "web":
                case "browser": id = R.string.platform_web; break;
                case "switch":
                case "nintendo switch": id = R.string.platform_switch; break;
                case "playstation": id = R.string.platform_playstation; break;
                case "ps vita":
                case "vita": id = R.string.platform_vita; break;
                case "nintendo ds":
                case "nds": id = R.string.platform_nds; break;
                case "roblox": id = R.string.platform_roblox; break;
                default: id = R.string.platform_other; break;
            }
            ids.add(id);
        }
        if (ids.isEmpty()) return c.getString(R.string.platform_unknown);
        StringBuilder b = new StringBuilder();
        for (int id : ids) {
            if (b.length() > 0) b.append(c.getString(R.string.platform_separator));
            b.append(c.getString(id));
        }
        return b.toString();
    }
}
