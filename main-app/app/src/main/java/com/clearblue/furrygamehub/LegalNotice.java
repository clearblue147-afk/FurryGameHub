package com.clearblue.furrygamehub;

import android.content.Context;

/** 当前版本的更新公告；旧版本公告已从小包内删除，只保留本版。 */
public final class LegalNotice {
    private static final String VERSION = "1.6.0497";

    private LegalNotice() {}

    public static String text(Context c) {
        int lang = LocaleHelper.langIndex(c);   // 0 简体 / 1 繁體 / 2 English
        if (lang == 1) {
            return "這一版把主軟體推進到 1.6 版本線：\n\n· 版本號由 1.5.0496（500）升到 1.6.0497（501）\n· 25 個外掛下載頁與提取碼沿用上一版，沒有再次改動；直連直接下載、網盤頁顯示提取碼的規則不變\n· 「一鍵更新」仍然只在偵測到 2 個及以上直連更新時顯示\n· 協議與條款版本更新到 2026-12-11.2，僅同步版本引用，規則沒有變化\n· 開源資訊、更新公告、README、CODE_MAP、GitHub 簡介與倉庫原始碼同步到 1.6.0497\n\nFurryGameHub 本體 1.6.0497（501）。";
        }
        if (lang == 0) {
            return "这一版把主软件推进到 1.6 版本线：\n\n· 版本号由 1.5.0496（500）升到 1.6.0497（501）\n· 25 个插件下载页与提取码沿用上一版，没有再次改动；直链直接下载、网盘页显示提取码的规则不变\n· “一键更新”仍然只在检测到 2 个及以上直链更新时显示\n· 协议与条款版本更新到 2026-12-11.2，仅同步版本引用，规则没有变化\n· 开源信息、更新公告、README、CODE_MAP、GitHub 简介与仓库源码同步到 1.6.0497\n\nFurryGameHub 本体 1.6.0497（501）。";
        }
        return "This build moves the main app onto the 1.6 line:\n\n· Version goes from 1.5.0496 (500) to 1.6.0497 (501)\n· The 25 plugin download pages and extraction codes stay as the previous release; direct links still download in-app and cloud pages still show the code\n· One-tap update still appears only when at least two direct-link updates exist\n· The terms version moves to 2026-12-11.2 only to follow the version reference; no rule changed\n· Open-source info, update notice, README, CODE_MAP, the GitHub description and repository source now follow 1.6.0497\n\nFurryGameHub 1.6.0497 (501).";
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
