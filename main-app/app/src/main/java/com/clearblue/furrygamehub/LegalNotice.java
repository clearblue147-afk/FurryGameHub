package com.clearblue.furrygamehub;

import android.content.Context;

/** 当前版本的更新公告；旧版本公告已从小包内删除，只保留本版。 */
public final class LegalNotice {
    private static final String VERSION = "1.5.0495";

    private LegalNotice() {}

    public static String text(Context c) {
        int lang = LocaleHelper.langIndex(c);   // 0 简体 / 1 繁體 / 2 English
        if (lang == 1) {
            return "這一版把協議、開源資訊和原始碼同步重新整理了一遍：\n\n· 協議與條款全量複核：25 個外掛清單補齊，新增「獨立桌面」專項協議；EXE 相容更新到 1.5.0060；應用庫複核為 18,562 條（已審 84 / 未審 18,478）\n· 條款版本升到 2026-12-10.1，本次啟動需要重新確認一次\n· 「開源資訊」頁補齊主軟體功能原始碼索引，外掛改為 25 個完整對照，EXE 相容的實際原始碼包名與入口單獨標明\n· GitHub 倉庫同步主軟體、精簡版和全部 25 個外掛最新原始碼，重寫 README 與 docs/CODE_MAP.md，更新倉庫簡介\n· 更新公告版本號跟隨本次 1.5.0495，不再保留舊版 1.5.0459 的內容\n\nFurryGameHub 本體 1.5.0495（499）。";
        }
        if (lang == 0) {
            return "这一版把协议、开源信息和源码同步重新整理了一遍：\n\n· 协议与条款全量复核：25 个插件清单补齐，新增「独立桌面」专项协议；EXE兼容更新到 1.5.0060；应用库复核为 18,562 条（已审 84 / 未审 18,478）\n· 条款版本升到 2026-12-10.1，本次启动需要重新确认一次\n· 「开源信息」页补齐主软件功能源码索引，插件改为 25 个完整对照，EXE兼容的实际源码包名与入口单独标明\n· GitHub 仓库同步主软件、精简版和全部 25 个插件最新源码，重写 README 与 docs/CODE_MAP.md，更新仓库简介\n· 更新公告版本号跟随本次 1.5.0495，不再保留旧版 1.5.0459 的内容\n\nFurryGameHub 本体 1.5.0495（499）。";
        }
        return "This build reworks the agreements, open-source information and source sync:\n\n· Every agreement is reviewed: the list now covers 25 plugins, adds the HomeDeck special agreement, updates EXE Compat to 1.5.0060 and re-checks the 18,562-entry library (84 reviewed / 18,478 unreviewed)\n· The terms version is now 2026-12-10.1, so this launch asks for confirmation once\n· The Open Source page adds a main-app source index, expands the plugin table to all 25 and shows EXE Compat's real source package and entry class\n· The GitHub repo now carries the latest main app, lite build and all 25 plugins, with a rewritten README, docs/CODE_MAP.md and updated repository description\n· The update notice now follows 1.5.0495 instead of keeping the old 1.5.0459 text\n\nFurryGameHub 1.5.0495 (499).";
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
