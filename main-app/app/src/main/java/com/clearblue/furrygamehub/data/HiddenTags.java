package com.clearblue.furrygamehub.data;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.content.Context;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/** 用户自定义“不显示”的标签：命中任意一个隐藏标签的条目在列表、搜索、筛选中都不再出现。 */
public final class HiddenTags {

    private static final String PREF = "fgh_tags";
    private static final String KEY = "hidden";
    private static LinkedHashSet<String> cache;

    private HiddenTags() {}

    public static synchronized LinkedHashSet<String> get(Context c) {
        if (cache == null) {
            cache = new LinkedHashSet<String>();
            String raw = c.getApplicationContext()
                    .getSharedPreferences(PREF, Context.MODE_PRIVATE)
                    .getString(KEY, "");
            if (raw != null && raw.length() > 0) {
                String[] parts = raw.split("\n");
                for (String s : parts) {
                    String v = s.trim();
                    if (v.length() > 0) cache.add(v);
                }
            }
        }
        return cache;
    }

    public static boolean hidden(Context c, DataStore.Software s) {
        if (s == null) return false;
        LinkedHashSet<String> set = get(c);
        if (set.isEmpty()) return false;
        for (String t : s.tags) {
            if (set.contains(t) || set.contains(Pages.canonicalTag(t))) return true;
        }
        return false;
    }

    /** 切换隐藏状态，返回切换后是否处于隐藏。 */
    public static synchronized boolean toggle(Context c, String key) {
        if (key == null || key.length() == 0) return false;
        LinkedHashSet<String> set = get(c);
        boolean now;
        if (set.contains(key)) {
            set.remove(key);
            now = false;
        } else {
            set.add(key);
            now = true;
        }
        StringBuilder b = new StringBuilder();
        for (String s : set) {
            if (b.length() > 0) b.append('\n');
            b.append(s);
        }
        c.getApplicationContext().getSharedPreferences(PREF, Context.MODE_PRIVATE)
                .edit().putString(KEY, b.toString()).apply();
        return now;
    }

    public static List<String> list(Context c) {
        return new ArrayList<String>(get(c));
    }
}
