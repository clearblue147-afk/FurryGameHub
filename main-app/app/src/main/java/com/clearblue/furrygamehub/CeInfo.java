package com.clearblue.furrygamehub;

import android.app.Activity;
import android.content.Context;

/** CE 版（社区版）的固定信息：主页和关于页共用同一份地址与文案。 */
public final class CeInfo {

    public static final String URL = "https://furrygame.vip.cpolar.cn/";
    public static final String DOMAIN = "furrygame.vip.cpolar.cn";

    /** CE 精简版安装包：直链，可直接交给下载中心或系统浏览器。 */
    public static final String LITE_APK_URL = "https://furrygame.vip.cpolar.cn/apk/FGH-tiny.apk";

    /** 主软件关于页的精简版下载入口。 */
    public static final String MAIN_LITE_URL = "https://wwanx.lanzout.com/i7wwe4i2u4cb";
    /** 分享页不设统一口令；留空表示不在界面写出任何提取码，由分享页本身决定。 */
    public static final String MAIN_LITE_PASSWORD = "";

    private CeInfo() {
    }

    public static String title(Context c) {
        return L10n.tr(c, "FurryGameHub CE（社区版）", "FurryGameHub CE（社群版）",
                "FurryGameHub CE (Community Edition)");
    }

    public static String maker(Context c) {
        return L10n.tr(c, "由 Furrime 制作 · 数据库连接服务器 · 插件互通",
                "由 Furrime 製作 · 資料庫連線伺服器 · 外掛互通",
                "Made by Furrime · server-backed database · shared plugins");
    }

    public static String intro(Context c) {
        return L10n.tr(c,
                "CE 版由社区维护者 Furrime 整理发布。数据库连接服务器，小改动不必重新发安装包，插件与主软件保持互通。",
                "CE 版由社群維護者 Furrime 整理發布。資料庫連線伺服器，小改動不必重新發安裝包，外掛與主軟體保持互通。",
                "The CE edition is published by community maintainer Furrime. Its database lives on a server, so small changes no longer need a new build, and its plugins interoperate with the main app.");
    }

    public static String dataNote(Context c) {
        return L10n.tr(c,
                "数据库放在服务器上，修一条小数据、补一个链接不需要重新发安装包；CE 版与主软件的插件入口保持互通。",
                "資料庫放在伺服器上，修一條小資料、補一個連結不需要重新發安裝包；CE 版與主軟體的安裝包入口保持互通。",
                "The database lives on the server, so fixing a row or adding a link does not need a new APK; the CE build and the main app share plugin entry points.");
    }

    public static void open(Activity a) {
        DetailActivity.open(a, DetailActivity.TYPE_CE, -1, title(a));
    }
}
