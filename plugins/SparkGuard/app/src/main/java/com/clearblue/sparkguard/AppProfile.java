package com.clearblue.sparkguard;

import java.util.ArrayList;
import java.util.List;

/** 各 App 的包名、消息入口标签和“是否必须先点消息”的差异。 */
public final class AppProfile {
    public final String id, name, pkg;
    public final String[] searchLabels;
    public final String[] messageLabels;
    public final boolean messageFirst;

    private AppProfile(String id, String name, String pkg, boolean messageFirst,
                       String[] searchLabels, String[] messageLabels) {
        this.id = id; this.name = name; this.pkg = pkg;
        this.messageFirst = messageFirst;
        this.searchLabels = searchLabels;
        this.messageLabels = messageLabels;
    }

    public static final AppProfile DOUYIN = new AppProfile(
            "douyin", "抖音", "com.ss.android.ugc.aweme", true,
            new String[]{"搜索", "搜索用户", "搜索朋友"},
            new String[]{"消息", "私信", "消息列表"});
    public static final AppProfile DUOSHAN = new AppProfile(
            "duoshan", "多闪", "com.luna.music", true,
            new String[]{"搜索", "搜索用户", "搜索朋友"},
            new String[]{"消息", "私信", "消息列表"});
    public static final AppProfile QQ = new AppProfile(
            "qq", "QQ", "com.tencent.mobileqq", false,
            new String[]{"搜索", "搜索联系人", "搜索好友"},
            new String[]{"消息", "聊天", "联系人"});
    public static final AppProfile WECHAT = new AppProfile(
            "wechat", "微信", "com.tencent.mm", false,
            new String[]{"搜索", "搜索联系人"},
            new String[]{"微信", "聊天", "通讯录"});
    public static final AppProfile XHS = new AppProfile(
            "xhs", "小红书", "com.xingin.xhs", true,
            new String[]{"搜索", "搜索用户", "搜索笔记"},
            new String[]{"消息", "私信", "消息列表"});
    public static final AppProfile BILI = new AppProfile(
            "bili", "哔哩哔哩", "tv.danmaku.bili", true,
            new String[]{"搜索", "搜索用户"},
            new String[]{"信封", "消息", "私信", "通知"});
    public static final AppProfile WEIBO = new AppProfile(
            "weibo", "微博", "com.sina.weibo", true,
            new String[]{"搜索", "搜索用户"},
            new String[]{"消息", "私信", "聊天"});
    public static final AppProfile KUAISHOU = new AppProfile(
            "kuaishou", "快手", "com.smile.gifmaker", true,
            new String[]{"搜索", "搜索用户"},
            new String[]{"消息", "私信", "消息列表"});

    public static final List<AppProfile> ALL = new ArrayList<AppProfile>();
    static {
        ALL.add(DOUYIN); ALL.add(DUOSHAN); ALL.add(QQ); ALL.add(WECHAT);
        ALL.add(XHS); ALL.add(BILI); ALL.add(WEIBO); ALL.add(KUAISHOU);
    }

    public static AppProfile byId(String id) {
        for (AppProfile p : ALL) if (p.id.equals(id)) return p;
        return DOUYIN;
    }

    public static AppProfile byPkg(String pkg) {
        for (AppProfile p : ALL) if (p.pkg.equals(pkg)) return p;
        return null;
    }
}
