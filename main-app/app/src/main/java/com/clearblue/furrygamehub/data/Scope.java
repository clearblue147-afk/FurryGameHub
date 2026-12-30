package com.clearblue.furrygamehub.data;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Map;

/**
 * 按账号分开的本机数据文件。
 *
 * 以前收藏、网页历史、已看、最近打开都只有一份全局文件，谁登进来看到的都是同一个列表，
 * 跟「换账号就换一套资料」对不上。现在每个账号一份：<原文件名>_<账号ID>。
 *
 * 老版本那份全局文件保留着不动，第一次被「旧资料真正的主人」打开时整份复制过去，
 * 这之后两边互不影响；别的账号从空白开始。
 */
public final class Scope {

    private static final String LEGACY_FLAG = "scope_legacy_copied";

    private Scope() {
    }

    public static SharedPreferences sp(Context c, String base) {
        String id = ProfileStore.id(c);
        if (id.length() == 0) return c.getSharedPreferences(base, Context.MODE_PRIVATE);
        SharedPreferences out = c.getSharedPreferences(base + "_" + id, Context.MODE_PRIVATE);
        try {
            if (!out.getBoolean(LEGACY_FLAG, false)
                    && id.equals(ProfileStore.owner(c))) {
                copyLegacy(c, base, out);
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Scope"); }
        return out;
    }

    /** 把老版本的全局文件整份搬过来（只搬一次）。 */
    private static void copyLegacy(Context c, String base, SharedPreferences out) {
        SharedPreferences old = c.getSharedPreferences(base, Context.MODE_PRIVATE);
        Map<String, ?> all = old.getAll();
        SharedPreferences.Editor e = out.edit().putBoolean(LEGACY_FLAG, true);
        for (Map.Entry<String, ?> en : all.entrySet()) {
            String k = en.getKey();
            if (LEGACY_FLAG.equals(k)) continue;
            Object v = en.getValue();
            if (v instanceof String) e.putString(k, (String) v);
            else if (v instanceof Integer) e.putInt(k, (Integer) v);
            else if (v instanceof Long) e.putLong(k, (Long) v);
            else if (v instanceof Boolean) e.putBoolean(k, (Boolean) v);
            else if (v instanceof Float) e.putFloat(k, (Float) v);
        }
        e.apply();
    }

    /** 移除某个账号的这几份文件（删账号时用）。 */
    public static void drop(Context c, String id, String[] bases) {
        if (id == null || id.length() == 0) return;
        for (String base : bases) {
            try {
                c.getSharedPreferences(base + "_" + id, Context.MODE_PRIVATE)
                        .edit().clear().apply();
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Scope"); }
        }
    }
}
