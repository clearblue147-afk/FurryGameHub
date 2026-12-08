package com.clearblue.sparkguard;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

/** 内置的火花界面识别库；样本图片由无障碍服务采集到 files/samples。 */
public final class SparkDb {
    public static final class State {
        public String name;
        public String note;
        public List<String> markers = new ArrayList<String>();
    }

    public static final class AppRule {
        public String id;
        public String name;
        public String pkg;
        public List<State> states = new ArrayList<State>();
    }

    public static List<AppRule> apps(Context c) {
        List<AppRule> out = new ArrayList<AppRule>();
        try {
            BufferedReader r = new BufferedReader(new InputStreamReader(
                    c.getAssets().open("spark_db.json"), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) sb.append(line);
            r.close();
            JSONObject root = new JSONObject(sb.toString());
            JSONArray arr = root.getJSONArray("apps");
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                AppRule a = new AppRule();
                a.id = o.getString("id");
                a.name = o.getString("name");
                a.pkg = o.getString("package");
                JSONArray st = o.optJSONArray("states");
                if (st != null) for (int j = 0; j < st.length(); j++) {
                    JSONObject so = st.getJSONObject(j);
                    State s = new State();
                    s.name = so.getString("name");
                    s.note = so.optString("note", "");
                    JSONArray mk = so.optJSONArray("markers");
                    if (mk != null) for (int k = 0; k < mk.length(); k++)
                        s.markers.add(mk.getString(k));
                    a.states.add(s);
                }
                out.add(a);
            }
        } catch (Throwable ignored) {}
        if (out.isEmpty()) {
            AppRule d = new AppRule();
            d.id = "douyin"; d.name = "抖音"; d.pkg = "com.ss.android.ugc.aweme";
            State s = new State(); s.name = "有火花"; s.note = "内置兜底规则";
            s.markers.add("火花"); s.markers.add("聊得火热");
            d.states.add(s);
            out.add(d);
        }
        return out;
    }

    public static int sampleCount(Context c) {
        int n = 0;
        try {
            java.io.File dir = c.getExternalFilesDir("samples");
            if (dir != null && dir.isDirectory()) {
                java.io.File[] files = dir.listFiles();
                if (files != null) for (java.io.File f : files)
                    if (f.getName().endsWith(".png")) n++;
            }
        } catch (Throwable ignored) {}
        return n;
    }
}
