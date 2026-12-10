package com.clearblue.furrygamehub;

import android.content.Context;

/** 当前版本的更新公告；旧版本公告已从小包内删除，只保留本版。 */
public final class LegalNotice {
    private static final String VERSION = "1.5.0496";

    private LegalNotice() {}

    public static String text(Context c) {
        int lang = LocaleHelper.langIndex(c);   // 0 简体 / 1 繁體 / 2 English
        if (lang == 1) {
            return "這一版換掉了全部外掛下載位址，同時改了「一鍵更新」的顯示條件：\n\n· 25 個外掛的下載頁與提取碼全部更新；EXE 相容繼續使用迅雷分享頁，其餘 24 個使用藍奏雲\n· 直連外掛點擊後由主軟體直接下載 APK；網盤外掛會開啟瀏覽器頁面並顯示提取碼\n· 「一鍵更新」只在偵測到 2 個及以上直連更新時顯示；只有 1 個或沒有直連時不顯示，避免把網頁當成 APK 下載\n· 協議與條款複核到 2026-12-11.1，補充直連與網盤下載說明\n· 開源資訊、更新公告、README、CODE_MAP 和 GitHub 簡介同步到 1.5.0496\n\nFurryGameHub 本體 1.5.0496（500）。";
        }
        if (lang == 0) {
            return "这一版换掉了全部插件下载地址，同时改了“一键更新”的显示条件：\n\n· 25 个插件的下载页与提取码全部更新；EXE兼容继续使用迅雷分享页，其余 24 个使用蓝奏云\n· 直链插件点击后由主软件直接下载 APK；网盘插件会打开浏览器页面并显示提取码\n· “一键更新”只在检测到 2 个及以上直链更新时显示；只有 1 个或没有直链时不显示，避免把网页当成 APK 下载\n· 协议与条款复核到 2026-12-11.1，补充直链与网盘下载说明\n· 开源信息、更新公告、README、CODE_MAP 和 GitHub 简介同步到 1.5.0496\n\nFurryGameHub 本体 1.5.0496（500）。";
        }
        return "This build replaces every plugin download address and changes when the one-tap update appears:\n\n· All 25 plugin download pages and extraction codes are updated; EXE Compat keeps its Xunlei share page, the other 24 use Lancun\n· A direct-link plugin downloads its APK inside the main app; a cloud-share plugin opens the browser page and shows the extraction code\n· One-tap update appears only when at least two direct-link updates are found; with one or none it stays hidden, so a web page is never treated as an APK\n· Terms are re-checked through 2026-12-11.1 and now explain direct links versus cloud-share pages\n· Open-source info, update notice, README, CODE_MAP and the GitHub description now follow 1.5.0496\n\nFurryGameHub 1.5.0496 (500).";
    }

    public static String title(Context c) {
        int lang = LocaleHelper.langIndex(c);
        return lang == 2 ? "What's new in " + VERSION : lang == 1 ? VERSION + " 這次更新了什麼" : VERSION + " 这次更新了什么";
    }

    public static String tag(Context c) {
        return LocaleHelper.langIndex(c) == 2 ? "UPDATE" : "更新";
    }

    public static String ok(Context c) {
        int lang = LocaleHelper.langIndex(c);
        return lang == 2 ? "Got it" : lang == 1 ? "知道了" : "知道了";
    }
}
