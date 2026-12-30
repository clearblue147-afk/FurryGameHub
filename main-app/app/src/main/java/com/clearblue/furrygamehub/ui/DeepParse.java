package com.clearblue.furrygamehub.ui;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;

/**
 * 一段文字到底是「名片链接」「合集链接」「普通网址」还是「一条合集号」，全在这一处判断。
 *
 * 之前扫码结果、深链入口、粘贴板各自 if-else 判断一遍，加一种码要改三处；
 * 现在统一成 {@link #of(String)} + {@link #open(Activity)}，输入页、扫一扫、剪贴板提示共用。
 */
public final class DeepParse {

    public static final int NONE = 0;
    public static final int CARD = 1;
    public static final int COL = 2;
    public static final int WEB = 3;
    public static final int APP = 4;      // 其他自家深链（tab、plugin、download…），交给 MainActivity 路由
    public static final int PLAIN = 5;    // 纯文本，只能复制

    public final int kind;
    public final String value;
    public final String raw;

    private DeepParse(int kind, String value, String raw) {
        this.kind = kind;
        this.value = value == null ? "" : value;
        this.raw = raw == null ? "" : raw;
    }

    public static DeepParse of(String input) {
        String s = input == null ? "" : input.trim();
        /* 粘贴进来的经常带引号、句号、换行，先剥掉两头 */
        while (s.length() > 0 && "\"'“”‘’.。,，、；;：)）]".indexOf(s.charAt(s.length() - 1)) >= 0) {
            s = s.substring(0, s.length() - 1).trim();
        }
        while (s.length() > 0 && "\"'“”‘’(（[".indexOf(s.charAt(0)) >= 0) {
            s = s.substring(1).trim();
        }
        if (s.length() == 0) return new DeepParse(NONE, "", s);

        String low = s.toLowerCase(java.util.Locale.ROOT);
        if (low.startsWith("furrygamehub://") || low.startsWith("fgh://")) {
            Uri u = null;
            try { u = Uri.parse(s); } catch (Throwable t) { u = null; }
            String host = u == null ? "" : u.getHost();
            String last = "";
            if (u != null) {
                java.util.List<String> seg = u.getPathSegments();
                if (seg != null && !seg.isEmpty()) last = seg.get(seg.size() - 1);
            }
            if ("card".equals(host) && last.length() > 0) return new DeepParse(CARD, last, s);
            if ("col".equals(host) && last.length() > 0) return new DeepParse(COL, last, s);
            if (host != null && host.length() > 0) return new DeepParse(APP, s, s);
            /* ?card= / ?col= 这种老写法 */
            if (u != null) {
                String qc = u.getQueryParameter("card");
                if (qc != null && qc.length() > 0) return new DeepParse(CARD, qc, s);
                String ql = u.getQueryParameter("col");
                if (ql != null && ql.length() > 0) return new DeepParse(COL, ql, s);
            }
            return new DeepParse(APP, s, s);
        }
        if (low.startsWith("http://") || low.startsWith("https://")) return new DeepParse(WEB, s, s);

        /* 光秃秃一串合集号：本软件里合集号是 8～14 位十六进制，别的纯文本不瞎猜 */
        if (s.matches("^[0-9a-f]{8,14}$")) return new DeepParse(COL, s, s);
        if (s.matches("^[A-Za-z0-9_-]{6,24}$") && s.contains("-")) return new DeepParse(NONE, s, s);
        return new DeepParse(PLAIN, s, s);
    }

    /** 给用户看的一句人话。 */
    public String describe(Context c) {
        switch (kind) {
            case CARD:
                return L10n.tr(c, "一张名片：", "一張名片：", "A card: ") + value;
            case COL:
                return L10n.tr(c, "一条合集：", "一條合集：", "A collection: ") + value;
            case WEB:
                return L10n.tr(c, "一个网页：", "一個網頁：", "A web page: ") + value;
            case APP:
                return L10n.tr(c, "软件内跳转：", "軟體內跳轉：", "An in-app link: ") + value;
            case PLAIN:
                return L10n.tr(c, "普通文本，没有可跳转的内容。", "普通文字，沒有可跳轉的內容。",
                        "Plain text with nothing to open.");
            default:
                return L10n.tr(c, "没检测到内容。", "沒偵測到內容。", "Nothing detected.");
        }
    }

    /** 能不能打开（PLAIN/NONE 只能复制）。 */
    public boolean openable() {
        return kind == CARD || kind == COL || kind == WEB || kind == APP;
    }

    public void open(Activity a) {
        try {
            if (kind == CARD) {
                CloudCardActivity.open(a, value);
            } else if (kind == COL) {
                ColActivity.openCode(a, value);
            } else if (kind == WEB) {
                WebSheet.openSingle(a, Palette.of(a),
                        L10n.tr(a, "网页", "網頁", "Web page"), value);
            } else if (kind == APP) {
                Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(raw));
                i.setClass(a, MainActivity.class);
                i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
                a.startActivity(i);
            }
        } catch (Throwable t) {
            Err.silent(t, "DeepParse.open");
        }
    }
}
