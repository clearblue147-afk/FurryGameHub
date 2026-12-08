package com.clearblue.zihai;

import android.content.Context;
import android.graphics.Typeface;

import java.util.HashMap;
import java.util.Map;

/** 字海的多字体分工：楷/宋/黑/窄黑/等宽各司其职，不靠一种字体排所有内容。 */
public final class Fonts {
    private Fonts() {}

    /** 系统字体名；asset: 前缀表示随插件打包的字体。 */
    public static final String HANZI = "serif";              // 单字：系统宋体骨架
    public static final String POETRY = "asset:kaiti";       // 诗词：文鼎楷体
    public static final String FICTION = "asset:songti";     // 小说：文鼎简报宋
    public static final String BOOK = "asset:songti";        // 典籍：书版宋
    public static final String IDIOM = "sans-serif-medium";  // 成语：黑体
    public static final String PHRASE = "sans-serif-condensed"; // 短句：窄黑
    public static final String META = "monospace";           // 编号、卷次、年代
    public static final String UI = "sans-serif";

    private static final Map<String, Typeface> CACHE = new HashMap<>();
    private static Context app;

    public static void init(Context c) {
        if (c != null && app == null) app = c.getApplicationContext();
    }

    public static Typeface get(String family, boolean bold) {
        if (family == null) family = UI;
        String key = family + (bold ? "#b" : "#n");
        Typeface cached = CACHE.get(key);
        if (cached != null) return cached;
        Typeface base = null;
        if (family.startsWith("asset:") && app != null) {
            String file = "fonts/" + family.substring(6) + ".ttf";
            try {
                base = Typeface.createFromAsset(app.getAssets(), file);
            } catch (Throwable ignored) {
                base = null;
            }
        }
        if (base == null) base = Typeface.create(family.startsWith("asset:") ? UI : family, Typeface.NORMAL);
        Typeface out = bold ? Typeface.create(base, Typeface.BOLD) : base;
        CACHE.put(key, out);
        return out;
    }
}
