package com.clearblue.furrygamehub;

import android.content.Context;

/** 当前版本的更新公告；旧版本公告已从小包内删除，只保留本版。 */
public final class LegalNotice {
    private static final String VERSION = "1.5.0459";

    private LegalNotice() {}

    public static String text(Context c) {
        int lang = LocaleHelper.langIndex(c);   // 0 简体 / 1 繁體 / 2 English
        if (lang == 1) {
            return "這一版在關於頁的官方賬號區補了 X、YouTube、微信和獸頻道：\n\n· 關於頁「官方賬號 / 群聊 / 頻道」新增 X、YouTube、微信與獸頻道：X 與 YouTube 點開直接進主頁，微信點開可複製微信號 Clear_Blue-FGH 或檢視二維碼\n· 獸頻道圖示保留：fursuit.tv/@ClearBlueFGH，點開直接進主頁\n· 關於頁新增 Instagram 與 Facebook 兩個官方賬號，圖示用平台自己的品牌圖標\n· 圖標條改成五行：抖音、QQ、X、YouTube，第 5 格「+N」點一下逐格展開其餘平台，再點收回\n· 微信、獸頻道等其餘圖示同樣用各平台官方圖標，不再手繪\n· 二維碼是原圖裁出來的，只留碼本身，深色模式下也看得清\n· 收藏總頁保留：應用、AI 官網、Furry 站點、網頁分開列，入口在左側側欄和軟體庫頂欄最右一欄\n· 底欄拖動阻力已修：往左或往右拖到底都能落到第一項或最後一項\n\nFurryGameHub 本體 1.5.0459（463）。";
        }
        if (lang == 0) {
            return "这一版在关于页的官方账号区补了 X、YouTube、微信和兽频道：\n\n· 关于页「官方账号 / 群聊 / 频道」新增 X、YouTube、微信与兽频道：X 与 YouTube 点开直接进主页，微信点开可复制微信号 Clear_Blue-FGH 或查看二维码\n· 兽频道图标保留：fursuit.tv/@ClearBlueFGH，点开直接进主页\n· 关于页新增 Instagram 与 Facebook 两个官方账号，图标用平台自己的品牌图标\n· 图标条改成五行：抖音、QQ、X、YouTube，第 5 格「+N」点一下逐格展开其余平台，再点收回\n· 微信、兽频道等其余图标同样用各平台官方图标，不再手绘\n· 二维码是原图裁出来的，只留码本身，深色模式下也看得清\n· 收藏总页保留：应用、AI 官网、Furry 站点、网页分开列，入口在左侧侧栏和软件库顶栏最右一栏\n· 底栏拖动阻力已修：往左或往右拖到底都能落到第一项或最后一项\n\nFurryGameHub 本体 1.5.0459（463）。";
        }
        return "This build adds X, YouTube, WeChat and Fursuit TV to the official accounts on the About page:\n\n· X and YouTube icons open their profiles directly; the WeChat icon offers copying the ID Clear_Blue-FGH or viewing the QR code\n· The Fursuit TV icon opens fursuit.tv/@ClearBlueFGH directly\n· Instagram and Facebook profiles are added with their official brand icons\n· The icon row now shows Douyin, QQ, X and YouTube, with a +N cell that expands the rest one by one and collapses again on tap\n· WeChat, Fursuit TV, X and YouTube keep their official brand icons\n· The QR image is cropped from the original card so it stays readable in dark mode\n· The favourites page stays: apps, AI sites, Furry sites and web pages, reachable from the left panel and the library header\n· Bottom bar drag now reaches the first and last tab instead of stopping short\n\nFurryGameHub 1.5.0459 (463).";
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
