package com.clearblue.furrygamehub.edition;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.wallpaper.*;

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
        return L10n.tr(c, "由 Furrime（QQ：3369205186）制作 · 数据库连接服务器 · 插件互通",
                "由 Furrime（QQ：3369205186）製作 · 資料庫連線伺服器 · 外掛互通",
                "Made by Furrime (QQ: 3369205186) · server-backed database · shared plugins");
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


    /** 官方精简版：主软件自己的轻量安装包，有独立详情页。 */
    public static String liteTitle(Context c) {
        return L10n.tr(c, "官方精简版", "官方精簡版", "Official Lite edition");
    }

    public static String liteTag(Context c) {
        return L10n.tr(c, "主软件轻量安装包 · 由 ClearBlue 制作", "主軟體輕量安裝包 · 由 ClearBlue 製作",
                "Lightweight main app build · by ClearBlue");
    }

    public static String liteIntro(Context c) {
        return L10n.tr(c,
                "官方精简版是主软件自身的轻量安装包，在保留全部入口的前提下压掉体积较大的内容，适合存储紧张或只想先装上用的设备。它和完整版共用同一套包名之外的资源结构，可以单独安装，不必先装完整版。",
                "官方精簡版是主軟體自身的輕量安裝包，在保留全部入口的前提下壓掉體積較大的內容，適合儲存緊張或只想先裝上用的裝置。它和完整版共用同一套資源結構，可以單獨安裝，不必先裝完整版。",
                "The official Lite edition is a lightweight build of the main app itself. It keeps every entry point but drops the bulkiest content, which suits devices short on storage or users who just want to install and look around. It can be installed on its own, without installing the full build first.");
    }

    public static String liteNote(Context c) {
        return L10n.tr(c,
                "安装包放在蓝奏云，打开下载页时可复制提取码；主软件不代收费用，也不保证网盘长期可用，文件被替换时请以包名和签名为准。",
                "安裝包放在藍奏雲，開啟下載頁時可複製提取碼；主軟體不代收費用，也不保證網盤長期可用，檔案被替換時請以包名和簽名為準。",
                "The package is hosted on Lanzou Cloud; copy the access code when the download page opens. The app collects no fees and cannot guarantee the host stays online, so verify the package name and signature if a file looks replaced.");
    }

    public static void open(Activity a) {
        DetailActivity.open(a, DetailActivity.TYPE_CE, -1, title(a));
    }

    /** 官方精简版自己的详情页。 */
    public static void openLite(Activity a) {
        DetailActivity.open(a, DetailActivity.TYPE_LITE, -1, liteTitle(a));
    }
}
