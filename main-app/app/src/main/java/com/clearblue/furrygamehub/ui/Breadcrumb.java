package com.clearblue.furrygamehub.ui;

import android.content.Context;

import com.clearblue.furrygamehub.L10n;

import java.util.ArrayList;

/**
 * 最近走过哪些页面的面包屑。
 *
 * 崩溃记录里只有堆栈，只能看出崩在哪个方法，看不出用户是怎么走到那一步的。
 * 这里在内存里留最近十二条"从哪来、到哪去"，崩溃时一起打包：
 * 复现路径有了，才谈得上修。
 *
 * 只在内存里，不落盘：崩溃当场能带上就够，平时不留用户的页面轨迹。
 */
public final class Breadcrumb {

    private static final int MAX = 12;
    private static final ArrayList<String> ITEMS = new ArrayList<String>();

    private Breadcrumb() {}

    /**
     * 记一次进入。label 给中文、繁体、英文三个版本，按当前语言取一条。
     * 同一条连续出现只记一次，避免列表页反复刷新把缓冲冲爆。
     */
    public static void mark(Context c, String zh, String tw, String en) {
        String t;
        if (c == null) {
            t = zh;
        } else {
            try {
                t = L10n.tr(c, zh, tw, en);
            } catch (Throwable x) {
                t = zh;
            }
        }
        add(t);
    }

    public static void add(String label) {
        if (label == null || label.length() == 0) return;
        if (!ITEMS.isEmpty() && ITEMS.get(ITEMS.size() - 1).equals(label)) return;
        ITEMS.add(label.length() > 24 ? label.substring(0, 24) : label);
        while (ITEMS.size() > MAX) ITEMS.remove(0);
    }

    /** 最近一条，也就是"现在在哪一页"。 */
    public static String last() {
        return ITEMS.isEmpty() ? "" : ITEMS.get(ITEMS.size() - 1);
    }

    /** 用箭头串起来的一条路径，给崩溃记录与反馈用。 */
    public static String trail() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < ITEMS.size(); i++) {
            if (i > 0) sb.append(" > ");
            sb.append(ITEMS.get(i));
        }
        return sb.toString();
    }

    public static void clear() {
        ITEMS.clear();
    }
}
