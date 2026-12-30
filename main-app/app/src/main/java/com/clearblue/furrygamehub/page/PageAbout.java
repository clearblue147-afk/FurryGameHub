package com.clearblue.furrygamehub.page;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 关于页：官方账号 + 其他作品（按类别分组、默认收起，点标题展开），条目点击进入详情页。 */
public class PageAbout extends FrameLayout {

    /** 分组固定顺序。 */
    private static final String[] GROUP_ORDER = {"ranks", "games", "tools", "render", "algo", "physics", "sim", "misc"};

    /** 宣群：名称 + QQ 群邀请链接 + 简介，来自作者提供的宣群.txt。 */
    private static final String[][] PROMO_GROUPS = {
            {"死了活了活了死了", "https://qun.qq.com/universal-share/share?ac=1&authKey=Q2DOW9a5Gie9mpYvqkDs1cMQBmwYF1R34xHFSFhTLwOE%2FgLixqGrTi5Ghi2ulfCL&busi_data=eyJncm91cENvZGUiOiIxMDQyMzk1MDEzIiwidG9rZW4iOiJOT2JrK2w5YVVVazB4ektrYVZrNndzNStYSnFReWFXNkJUaklBU29nVE1xaGs0TlhwZmxwVFBEYnNRV3VLa3VCIiwidWluIjoiNTUxMzc5ODMxIn0%3D&data=4hvs_WwkncmEfrpk9i5LChKo_1K4U31nqKt9XLVxRGchCohspjyHzzMUTE6vc3gkSRvSi5WfWyU5IuUkpBtrOA&svctype=4&tempid=h5_group_info", "作者宣传群 · 群内主题与群规以群公告为准"},
            {"🧊️灰碳狼堡🧊️", "https://qun.qq.com/universal-share/share?ac=1&authKey=PsRObUESUkRSTiIY%2BGJ%2BqPO2Q5eLSJp3kgUBu0IYhEVcVgrAZIkvyvSJY2UOunPE&busi_data=eyJncm91cENvZGUiOiIxMDY3Mjg2NzkzIiwidG9rZW4iOiIzYklSQ0w4cjQwaDdXYmZhTDdhdXZWNngrb0hOOHY4TnpuOHV6UGFwTU9KUVN4K2VZR2gzV3IxV0IvMmlOSDdyIiwidWluIjoiNTUxMzc5ODMxIn0%3D&data=7pFAKftD44f6Hv7XUSNFzX5aP5yKodEVCG87dzc_Ug8p12fsOD-NonnSDRV-9AkNOeJpnYf0C4tqzPZ0ch884g&svctype=4&tempid=h5_group_info", "Furry 交流群 · 群内主题与群规以群公告为准"},
            {"兽屿少年·官方群", "https://qun.qq.com/universal-share/share?ac=1&authKey=Uegvdj%2BrFGULQpQZzT4DPU7knHlkW%2BC3%2B7UR1DixjXI648kTIB002B%2BJOXy8zT8V&busi_data=eyJncm91cENvZGUiOiI1MzMyNjA3NTYiLCJ0b2tlbiI6IkdoL09mZ283aFB3cUE1NVdoSENSVVBmMHVnSXphWlA3K1VKYmRySkNMSXFQWXg1Y1duMWdtRVM0Wjlld1UzZWciLCJ1aW4iOiI1NTEzNzk4MzEifQ%3D%3D&data=tEjiI_stBu5Af4v4S8s03TlZWxwXw-WlIIyehbjrXsOmxpYbVxngoJzi-U9_rML_JcJE_P4qlL7uaaT-hv5rYw&svctype=4&tempid=h5_group_info", "《兽屿少年》官方群 · 作品交流与活动以群公告为准"}
    };

    /** 官方账号 / 群聊 / 频道：按平台分类，关于页最下面只显示真实平台图标。 */
    private static final class Platform {
        final String id, zh, tw, en;
        final int iconRes;
        Platform(String id, int iconRes, String zh, String tw, String en) {
            this.id = id; this.iconRes = iconRes;
            this.zh = zh; this.tw = tw; this.en = en;
        }
        String name(Activity a) { return L10n.tr(a, zh, tw, en); }
    }

    private static final class Acc {
        final String platform, zh, tw, en, subZh, subTw, subEn, url;
        /** 0=打开网址，1=复制这段文字（微信号），2=弹出二维码图片。 */
        final int mode;
        Acc(String platform, String zh, String tw, String en,
            String subZh, String subTw, String subEn, String url) {
            this(platform, zh, tw, en, subZh, subTw, subEn, url, 0);
        }
        Acc(String platform, String zh, String tw, String en,
            String subZh, String subTw, String subEn, String url, int mode) {
            this.platform = platform; this.zh = zh; this.tw = tw; this.en = en;
            this.subZh = subZh; this.subTw = subTw; this.subEn = subEn; this.url = url;
            this.mode = mode;
        }
        String name(Activity a) { return L10n.tr(a, zh, tw, en); }
        String sub(Activity a) { return L10n.tr(a, subZh, subTw, subEn); }
    }

    private static final Platform[] PLATFORMS = {
            new Platform("douyin", R.drawable.ic_platform_douyin, "抖音", "抖音", "Douyin"),
            new Platform("xhs", R.drawable.ic_platform_xhs, "小红书", "小紅書", "Xiaohongshu"),
            new Platform("bili", R.drawable.ic_platform_bili, "B站", "B站", "Bilibili"),
            new Platform("toutiao", R.drawable.ic_platform_toutiao, "今日头条", "今日頭條", "Toutiao"),
            new Platform("xigua", R.drawable.ic_platform_xigua, "西瓜视频", "西瓜視頻", "Xigua Video"),
            new Platform("qq", R.drawable.ic_platform_qq, "QQ", "QQ", "QQ"),
            new Platform("itch", R.drawable.ic_platform_itch, "itch.io", "itch.io", "itch.io"),
            new Platform("wechat", R.drawable.ic_platform_wechat, "微信", "微信", "WeChat"),
            new Platform("fursuit", R.drawable.ic_platform_fursuit, "兽频道", "獸頻道", "Fursuit TV"),
            new Platform("x", R.drawable.ic_platform_x, "X", "X", "X"),
            new Platform("youtube", R.drawable.ic_platform_youtube, "YouTube", "YouTube", "YouTube"),
            new Platform("instagram", R.drawable.ic_platform_instagram, "Instagram", "Instagram", "Instagram"),
            new Platform("facebook", R.drawable.ic_platform_facebook, "Facebook", "Facebook", "Facebook")
    };

    private static final List<Acc> OFFICIAL = new ArrayList<Acc>();
    static {
        OFFICIAL.add(new Acc("douyin", "ClearBlue 抖音号", "ClearBlue 抖音號", "ClearBlue on Douyin",
                "ClearBlue＝清蓝", "ClearBlue＝清藍", "ClearBlue (Qinglan)",
                "https://v.douyin.com/A69fD1qZ4r0/"));
        OFFICIAL.add(new Acc("douyin", "兽游聚集抖音群聊", "獸遊聚集抖音群聊", "Furry Game Hub Douyin group 1",
                "Furry Game Hub · 一群", "Furry Game Hub · 一群", "Furry Game Hub · Group 1",
                "https://v.douyin.com/group/423222298570"));
        OFFICIAL.add(new Acc("douyin", "兽游聚集抖音群聊二群", "獸遊聚集抖音群聊二群", "Furry Game Hub Douyin group 2",
                "Furry Game Hub · 二群", "Furry Game Hub · 二群", "Furry Game Hub · Group 2",
                "https://v.douyin.com/group/286785584693"));
        OFFICIAL.add(new Acc("douyin", "兽游聚集抖音群聊三群", "獸遊聚集抖音群聊三群", "Furry Game Hub Douyin group 3",
                "Furry Game Hub · 三群", "Furry Game Hub · 三群", "Furry Game Hub · Group 3",
                "https://v.douyin.com/group/914660105561"));
        OFFICIAL.add(new Acc("douyin", "兽游聚集抖音群聊四群", "獸遊聚集抖音群聊四群", "Furry Game Hub Douyin group 4",
                "Furry Game Hub · 四群", "Furry Game Hub · 四群", "Furry Game Hub · Group 4",
                "https://v.douyin.com/group/324226742102"));
        OFFICIAL.add(new Acc("douyin", "兽游聚集抖音群聊五群", "獸遊聚集抖音群聊五群", "Furry Game Hub Douyin group 5",
                "Furry Game Hub · 五群", "Furry Game Hub · 五群", "Furry Game Hub · Group 5",
                "https://v.douyin.com/group/599039407795"));

        OFFICIAL.add(new Acc("xhs", "剑客-清蓝小红书", "劍客-清藍小紅書", "Jianke Qinglan on Xiaohongshu",
                "小红书号：剑客-清蓝", "小紅書號：劍客-清藍", "Xiaohongshu ID: Jianke Qinglan",
                "https://xhslink.cn/o/3GUzXLpJINb"));
        OFFICIAL.add(new Acc("bili", "剑客-清蓝 B站", "劍客-清藍 B站", "Jianke Qinglan on Bilibili",
                "B站 · 剑客-清蓝", "B站 · 劍客-清藍", "Bilibili · Jianke Qinglan",
                "https://b23.tv/mx4Mtzd"));
        OFFICIAL.add(new Acc("toutiao", "剑客-清蓝今日头条", "劍客-清藍今日頭條", "Jianke Qinglan on Toutiao",
                "今日头条", "今日頭條", "Toutiao",
                "https://profile.zjurl.cn/rogue/ugc/profile/?app=news_article&category_new=profile&module_name=Android_tt_url&share_did=MS4wLjACAAAAYvzIjzqjNZjxfHM1b5lm7NlDjJOsWdCbyQp8tOacR0LS_MNoEWgg8LPKdYPWwO6-&share_token=011c24f4-34fe-4481-8297-6776a0936456&share_uid=MS4wLjABAAAAZujzVKYHfnWPD9RxUj3Ft-EVy_xmm5Fn9Q-q39pyYuxcxmBt5fABSXTsQvYuLaVl&timestamp=1791850727&tt_from=copy_link&upstream_biz=Android_url&user_id=2876798254461644&utm_campaign=client_share&utm_medium=toutiao_android&utm_source=copy_link"));
        OFFICIAL.add(new Acc("xigua", "剑客-清蓝西瓜视频", "劍客-清藍西瓜視頻", "Jianke Qinglan on Xigua Video",
                "西瓜视频", "西瓜視頻", "Xigua Video",
                "https://v.douyin.com/45NGOfieoPg/"));

        OFFICIAL.add(new Acc("qq", "ClearBlue 清蓝 QQ", "ClearBlue 清藍 QQ", "ClearBlue on QQ",
                "QQ · ClearBlue清蓝", "QQ · ClearBlue清藍", "QQ · ClearBlue",
                "https://qm.qq.com/q/V2eYXVWp66"));
        OFFICIAL.add(new Acc("qq", "兽游聚集 QQ 一群", "獸遊聚集 QQ 一群", "Furry Game Hub QQ group 1",
                "Furry Game Hub 兽游聚集", "Furry Game Hub 獸遊聚集", "Furry Game Hub",
                "https://qun.qq.com/universal-share/share?ac=1&authKey=3abfHCSr%2BfLWJVUh81ACe%2BrJprqsA9ZIucQNdQWy7NUU1bwVBByyuHg7isx7xjAy&busi_data=eyJncm91cENvZGUiOiIxMDczMzY5NzI0IiwidG9rZW4iOiI5TTlwcXF1eWpQTzRucmFLRkpJY3N2bDNyQnBpUHVKSXFuWFBtOXdBL054WXhkRVVjTGJRTnNMRm1qRk9hSWtZIiwidWluIjoiNTUxMzc5ODMxIn0%3D&data=gsOUAMcO_3VrnNOcJ0xSykUTGHp5-H884mAm05oXaguRK2lI7RfUPpkr2kp2ah_2v1z00GU29c4y7erPFqDT7w&svctype=4&tempid=h5_group_info"));
        OFFICIAL.add(new Acc("qq", "兽游聚集 QQ 二群", "獸遊聚集 QQ 二群", "Furry Game Hub QQ group 2",
                "群号 1139684073 · 点击加入", "群號 1139684073 · 點擊加入", "Group 1139684073 · tap to join",
                "https://qm.qq.com/q/OVCvFj43Cg"));
        OFFICIAL.add(new Acc("qq", "兽游聚集 QQ 三群", "獸遊聚集 QQ 三群", "Furry Game Hub QQ group 3",
                "群号 1134620799 · 点击加入", "群號 1134620799 · 點擊加入", "Group 1134620799 · tap to join",
                "https://qm.qq.com/q/1MAq6pHy76"));
        OFFICIAL.add(new Acc("qq", "兽游聚集 QQ 四群", "獸遊聚集 QQ 四群", "Furry Game Hub QQ group 4",
                "群号 1139687403 · 点击加入", "群號 1139687403 · 點擊加入", "Group 1139687403 · tap to join",
                "https://qm.qq.com/q/brlYh29yKs"));
        OFFICIAL.add(new Acc("qq", "兽游聚集 QQ 五群", "獸遊聚集 QQ 五群", "Furry Game Hub QQ group 5",
                "群号 1142125526 · 点击加入", "群號 1142125526 · 點擊加入", "Group 1142125526 · tap to join",
                "https://qm.qq.com/q/7oaji1hh9S"));
        OFFICIAL.add(new Acc("qq", "兽游聚集 QQ 频道", "獸遊聚集 QQ 頻道", "FurryGameHub QQ channel",
                "FurryGameHub 兽游聚集", "FurryGameHub 獸遊聚集", "FurryGameHub",
                "https://pd.qq.com/s/wbri7rc?b=9"));

        OFFICIAL.add(new Acc("itch", "itch 官方账号", "itch 官方帳號", "Official itch.io account",
                "clearblue-fgh.itch.io", "clearblue-fgh.itch.io", "clearblue-fgh.itch.io",
                "https://clearblue-fgh.itch.io/"));

        OFFICIAL.add(new Acc("wechat", "ClearBlue 微信", "ClearBlue 微信", "ClearBlue on WeChat",
                "微信号 Clear_Blue-FGH", "微信號 Clear_Blue-FGH", "WeChat ID Clear_Blue-FGH",
                "Clear_Blue-FGH", 1));
        OFFICIAL.add(new Acc("wechat", "微信二维码", "微信二維碼", "WeChat QR code",
                "扫码添加好友", "掃碼新增好友", "Scan to add me",
                "", 2));
        OFFICIAL.add(new Acc("fursuit", "ClearBlue 兽频道", "ClearBlue 獸頻道", "ClearBlue on Fursuit TV",
                "@ClearBlueFGH", "@ClearBlueFGH", "@ClearBlueFGH",
                "https://fursuit.tv/@ClearBlueFGH"));
        OFFICIAL.add(new Acc("x", "ClearBlue X", "ClearBlue X", "ClearBlue on X",
                "@ClearBlueFGH", "@ClearBlueFGH", "@ClearBlueFGH",
                "https://x.com/ClearBlueFGH"));
        OFFICIAL.add(new Acc("youtube", "ClearBlue YouTube", "ClearBlue YouTube", "ClearBlue on YouTube",
                "@cb_fgh-t2o", "@cb_fgh-t2o", "@cb_fgh-t2o",
                "https://youtube.com/@cb_fgh-t2o?si=cQLrhy-T3Xei59zg"));
        OFFICIAL.add(new Acc("instagram", "ClearBlue Instagram", "ClearBlue Instagram", "ClearBlue on Instagram",
                "@clearbluefgh", "@clearbluefgh", "@clearbluefgh",
                "https://www.instagram.com/clearbluefgh?dmpr=MXU1cTE0OXY0bm1pNw=="));
        OFFICIAL.add(new Acc("facebook", "ClearBlue Facebook", "ClearBlue Facebook", "ClearBlue on Facebook",
                "ClearBlue FGH", "ClearBlue FGH", "ClearBlue FGH",
                "https://www.facebook.com/profile.php?id=61597561071225"));
    }

    /** 链接体检用：把关于页真正展示的宣群、官方账号链接交出去，并带页面位置。 */
    public static List<String[]> linkRows(android.content.Context c) {
        List<String[]> out = new ArrayList<String[]>();
        for (String[] g : PROMO_GROUPS) {
            out.add(new String[]{g[0], L10n.tr(c, "关于页 · 宣群", "關於頁 · 宣群", "About · promo groups"),
                    L10n.tr(c, "宣群", "宣群", "Promo group"), g[1]});
        }
        for (Acc acc : OFFICIAL) {
            if (acc.mode == 0 && Pages.isUrl(acc.url)) {
                out.add(new String[]{L10n.tr(c, acc.zh, acc.tw, acc.en),
                        L10n.tr(c, "关于页 · 官方账号", "關於頁 · 官方帳號", "About · official accounts"),
                        L10n.tr(c, "官方账号", "官方帳號", "Official account"), acc.url});
            }
        }
        return out;
    }

    private final Activity a;
    private final Palette p;
    private final Pages.PageShell shell;
    private ValueAnimator promoAnim;

    public PageAbout(final Activity a, final Palette p, LayoutCfg cfg, Pages.Host host) {
        super(a);
        this.a = a;
        this.p = p;
        boolean glass = GlassStyle.on(a);
        DataStore d = DataStore.get(a);

        shell = Pages.shell(this, a, p, cfg);
        LinearLayout col = shell.body;
        Pages.header(a, p, shell.header, a.getString(R.string.about_title), null);

        LinearLayout info = Pages.card(a, p);
        info.addView(Pages.kv(a, p, a.getString(R.string.about_app_name), a.getString(R.string.app_name)));
        info.addView(Pages.kv(a, p, a.getString(R.string.about_version), versionName(a)));
        info.addView(Pages.kv(a, p, L10n.tr(a, "内容清单", "內容清單", "Content list"),
                d.works.size() + L10n.tr(a, " 个作品 · ", " 個作品 · ", " works · ")
                        + OFFICIAL.size() + L10n.tr(a, " 个官方入口，按平台分类", " 個官方入口，按平台分類", " official entries, grouped by platform")));
        col.addView(info);
        /* 关于页也放一个更新入口：不同人找「更新」的位置不一样，两边都能点。 */
        LinearLayout updRow = Ui.row(a);
        updRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        updRow.setPadding(Ui.dp(a, 14), Ui.dp(a, 12), Ui.dp(a, 14), Ui.dp(a, 12));
        updRow.setBackground(Ui.pressTint(a, 12f, Ui.tint(a, p.dark ? 0x22FFFFFF : 0x1F16B98C)));
        TextView updTitle = Ui.tv(a, L10n.tr(a, "检测更新", "檢測更新", "Check for updates"), 14.5f, p.text, true);
        updTitle.setSingleLine(true);
        updTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        updRow.addView(updTitle,
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView updValue = Ui.tv(a, L10n.tr(a, "当前 ", "目前 ", "Now ") + versionName(a),
                11.5f, p.textSub);
        updValue.setSingleLine(true);
        updValue.setEllipsize(android.text.TextUtils.TruncateAt.END);
        updRow.addView(updValue,
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        updRow.setClickable(true);
        updRow.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                android.widget.Toast.makeText(a, L10n.tr(a, "正在检查…", "正在檢查…", "Checking…"),
                        android.widget.Toast.LENGTH_SHORT).show();
                com.clearblue.furrygamehub.data.Updater.check(a,
                        new com.clearblue.furrygamehub.data.Updater.Check() {
                    @Override public void done(final org.json.JSONObject latest, final String err) {
                        a.runOnUiThread(new Runnable() {
                            @Override public void run() {
                                if (latest == null) {
                                    android.widget.Toast.makeText(a, L10n.tr(a, "查不到，可能网络不通：",
                                            "查不到，可能網路不通：", "Cannot reach: ") + err,
                                            android.widget.Toast.LENGTH_LONG).show();
                                } else if (!com.clearblue.furrygamehub.data.Updater.isNewer(a, latest)) {
                                    android.widget.Toast.makeText(a, L10n.tr(a, "已经是最新版本",
                                            "已經是最新版本", "Already the latest"),
                                            android.widget.Toast.LENGTH_SHORT).show();
                                } else {
                                    com.clearblue.furrygamehub.data.Updater.show(a, p, latest, true);
                                }
                            }
                        });
                    }
                });
            }
        });
        col.addView(updRow);
        col.addView(Ui.spacer(a, 6));

        /* 精简版：独立安装包，只有应用/网站索引；卡片整块可点，链接和密码都直白写出。 */
        Pages.sectionTitle(a, p, col, L10n.tr(a, "精简版", "精簡版", "Lite edition"));
        LinearLayout lite = Pages.card(a, p);
        if (!glass && !SpringStyle.on(a)) lite.setBackground(Ui.bgStroke(a, p.surfaceAlt, 14, p.primary, 1));

        LinearLayout liteHead = Ui.row(a);
        TextView liteBadge = Ui.tv(a, "Lite", 14, p.onPrimary, true);
        liteBadge.setGravity(android.view.Gravity.CENTER);
        liteBadge.setBackground(Ui.bg(a, p.primary, 11));
        liteHead.addView(liteBadge, new LinearLayout.LayoutParams(Ui.dp(a, 46), Ui.dp(a, 42)));
        liteHead.addView(Ui.hspacer(a, 11));
        LinearLayout liteTitle = Ui.col(a);
        liteTitle.addView(Ui.tv(a, "Furry Game Hub zip 兽游聚集", 15, p.text, true));
        TextView liteSub = Ui.tv(a, L10n.tr(a, "只保留应用与网站索引 · 零权限",
                "只保留應用與網站索引 · 零權限", "Apps and sites only · no permissions"),
                11.5f, p.textSub);
        liteSub.setPadding(0, Ui.dp(a, 3), 0, 0);
        liteTitle.addView(liteSub);
        liteHead.addView(liteTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        liteHead.addView(Ui.tv(a, "›", 21, p.primary, true));
        lite.addView(liteHead);

        String appCount = String.format(java.util.Locale.US, "%,d", d.appTotal());
        String siteCount = String.valueOf(d.furryTotal() + d.aiSites.size());
        TextView liteIntro = Ui.tv(a, L10n.tr(a,
                "主软件的精简安装包，保留 " + appCount + " 条应用与 " + siteCount + " 个网站，去掉插件、二维码、下载、壁纸与其他作品。",
                "主軟體的精簡安裝包，保留 " + appCount + " 條應用與 " + siteCount + " 個網站，移除外掛、QR Code、下載、壁紙與其他作品。",
                "A trimmed build of the main app: " + appCount + " apps and " + siteCount + " sites remain; plugins, QR codes, downloads, wallpapers and other works are removed."),
                12.5f, p.textSub);
        liteIntro.setLineSpacing(Ui.dp(a, 4), 1f);
        liteIntro.setPadding(0, Ui.dp(a, 10), 0, 0);
        lite.addView(liteIntro);

        TextView liteLink = Ui.tv(a, CeInfo.MAIN_LITE_URL, 11.5f, p.primary, false);
        liteLink.setPadding(0, Ui.dp(a, 9), 0, 0);
        liteLink.setMaxLines(2);
        liteLink.setEllipsize(TextUtils.TruncateAt.END);
        lite.addView(liteLink);

        TextView litePass = Ui.tv(a, L10n.tr(a, "打开分享页后按页面提示获取", "開啟分享頁後依頁面提示取得", "Open the share page and follow its prompt"),
                12, p.textSub, true);
        litePass.setPadding(0, Ui.dp(a, 3), 0, 0);
        lite.addView(litePass);

        TextView liteOpen = Ui.tv(a, L10n.tr(a, "前往下载", "前往下載", "Download"), 12.5f, p.primary, true);
        liteOpen.setPadding(0, Ui.dp(a, 9), 0, 0);
        lite.addView(liteOpen);

        Ui.clickable(a, lite, p, 14);
        lite.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                CeInfo.openLite(a);
            }
        });
        col.addView(lite);
        col.addView(Ui.spacer(a, 4));

        /* CE 版也在关于页给一张卡：简介、地址和入口与主页一致，点整卡进入同一个简介页。 */
        Pages.sectionTitle(a, p, col, L10n.tr(a, "CE版", "CE版", "CE edition"));
        LinearLayout ce = Pages.card(a, p);
        if (!glass && !SpringStyle.on(a)) ce.setBackground(Ui.bgStroke(a, p.surfaceAlt, 14, p.primary, 1));

        LinearLayout ceHead = Ui.row(a);
        TextView ceBadge = Ui.tv(a, "CE", 15, p.onPrimary, true);
        ceBadge.setGravity(android.view.Gravity.CENTER);
        ceBadge.setBackground(Ui.bg(a, p.primary, 11));
        ceHead.addView(ceBadge, new LinearLayout.LayoutParams(Ui.dp(a, 42), Ui.dp(a, 42)));
        ceHead.addView(Ui.hspacer(a, 11));
        LinearLayout ceTitle = Ui.col(a);
        ceTitle.addView(Ui.tv(a, CeInfo.title(a), 15, p.text, true));
        TextView ceSub = Ui.tv(a, L10n.tr(a, "社区版 · 由 Furrime（QQ：3369205186）制作", "社群版 · 由 Furrime（QQ：3369205186）製作", "Community edition · by Furrime (QQ: 3369205186)"), 11.5f, p.textSub);
        ceSub.setPadding(0, Ui.dp(a, 3), 0, 0);
        ceTitle.addView(ceSub);
        ceHead.addView(ceTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ceHead.addView(Ui.tv(a, "›", 21, p.primary, true));
        ce.addView(ceHead);

        TextView ceIntro = Ui.tv(a, CeInfo.intro(a), 12.5f, p.textSub);
        ceIntro.setLineSpacing(Ui.dp(a, 4), 1f);
        ceIntro.setPadding(0, Ui.dp(a, 10), 0, 0);
        ce.addView(ceIntro);

        TextView ceOpen = Ui.tv(a, L10n.tr(a, "查看 CE 版介绍", "檢視 CE 版介紹", "Open CE introduction"), 12.5f, p.primary, true);
        ceOpen.setPadding(0, Ui.dp(a, 10), 0, 0);
        ce.addView(ceOpen);

        Ui.clickable(a, ce, p, 14);
        ce.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                CeInfo.open(a);
            }
        });
        col.addView(ce);
        col.addView(Ui.spacer(a, 4));

        /* 兽聊版：WNBA 改编制作与维护，独立增加软件内聊天；入口与主页改版下载一致。 */
        Pages.sectionTitle(a, p, col, L10n.tr(a, "兽聊版", "獸聊版", "Shouliao edition"));
        col.addView(Editions.compactCard(a, p, Editions.shouliao(a)));
        col.addView(Ui.spacer(a, 4));

        /* 共创者：放在官方账号上面，只说明贡献关系，不把两个人的账号混成同一个人。 */
        Pages.sectionTitle(a, p, col, L10n.tr(a, "共创者", "共創者", "Co-creators"));
        LinearLayout creators = Pages.card(a, p);
        creators.addView(creatorRow("ClearBlue", L10n.tr(a, "软件作者", "軟體作者", "Main app author"),
                L10n.tr(a, "主软件与附属插件", "主軟體與附屬外掛", "Main app and bundled plugins")));
        if (!GlassStyle.on(a)) creators.addView(dividerLine());
        creators.addView(creatorRow("Furrime（QQ：" + Editions.FURRIME_QQ + "）",
                L10n.tr(a, "CE版作者", "CE版作者", "CE edition author"),
                L10n.tr(a, "社区版制作与维护", "社群版製作與維護", "Builds and maintains the community edition")));
        creators.addView(dividerLine());
        creators.addView(creatorRow("WNBA（QQ：" + Editions.WNBA_QQ + "）",
                L10n.tr(a, "兽聊版作者", "獸聊版作者", "Shouliao edition author"),
                L10n.tr(a, "兽聊改版制作与维护，独立增加软件内聊天，与主软件共享了部分技术",
                        "獸聊改版製作與維護，獨立增加軟體內聊天，與主軟體共享了部分技術",
                        "Builds and maintains the Shouliao edition and its in-app chat; shared part of its technology with the main app")));
        TextView creatorCount = Ui.tv(a, L10n.tr(a, "目前三名共创者", "目前三名共創者", "Three co-creators at present"), 11.5f, p.textSub);
        creatorCount.setPadding(0, Ui.dp(a, 8), 0, 0);
        creators.addView(creatorCount);
        col.addView(creators);
        col.addView(Ui.spacer(a, 4));

        /* 宣群：标题保持原来的「官方宣群」，三个群收在卡里默认不展开，点标题时按高度展开。 */
        Pages.sectionTitle(a, p, col, a.getString(R.string.about_group));
        LinearLayout promo = Pages.card(a, p);
        if (!glass && !SpringStyle.on(a)) promo.setBackground(Ui.bgStroke(a, p.surfaceAlt, 14, p.primary, 1));

        LinearLayout promoHead = Ui.row(a);
        promoHead.setPadding(Ui.dp(a, 2), Ui.dp(a, 5), Ui.dp(a, 2), Ui.dp(a, 5));
        promoHead.setMinimumHeight(Ui.dp(a, 48));
        TextView linkBadge = Ui.tv(a, "LINK", 11, p.onPrimary, true);
        linkBadge.setGravity(android.view.Gravity.CENTER);
        linkBadge.setPadding(Ui.dp(a, 10), Ui.dp(a, 5), Ui.dp(a, 10), Ui.dp(a, 5));
        linkBadge.setBackground(Ui.bg(a, p.primary, 8));
        promoHead.addView(linkBadge);
        promoHead.addView(Ui.hspacer(a, 8));
        promoHead.addView(Ui.tv(a, a.getString(R.string.about_group_title), 15, p.text, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        promoHead.addView(Ui.tv(a, String.valueOf(PROMO_GROUPS.length)
                + L10n.tr(a, " 个群", " 個群", " groups"), 12, p.textSub));
        final TextView promoArrow = Ui.tv(a, "▸", 15, p.primary, true);
        promoArrow.setPadding(Ui.dp(a, 8), 0, 0, 0);
        promoHead.addView(promoArrow);
        promo.addView(promoHead);

        final LinearLayout promoList = Ui.col(a);
        promoList.setPadding(0, Ui.dp(a, 8), 0, 0);
        promoList.setVisibility(View.GONE);
        for (int i = 0; i < PROMO_GROUPS.length; i++) {
            final String groupName = PROMO_GROUPS[i][0];
            final String groupUrl = PROMO_GROUPS[i][1];
            final String groupDesc = PROMO_GROUPS[i][2];
            LinearLayout row = Ui.row(a);
            /* 一行主文本约 20dp 高；上下各留 18dp，两个群之间就不会挤在一起。 */
            row.setPadding(Ui.dp(a, 2), Ui.dp(a, 18), Ui.dp(a, 2), Ui.dp(a, 18));
            row.setMinimumHeight(Ui.dp(a, 88));

            TextView badge = Ui.tv(a, "QQ", 11, p.onPrimary, true);
            badge.setGravity(android.view.Gravity.CENTER);
            badge.setPadding(Ui.dp(a, 7), Ui.dp(a, 4), Ui.dp(a, 7), Ui.dp(a, 4));
            badge.setBackground(Ui.bg(a, p.primary, 8));
            row.addView(badge);
            row.addView(Ui.hspacer(a, 12));

            LinearLayout text = Ui.col(a);
            text.addView(Ui.tv(a, groupName, 14.5f, p.text, true));
            if (groupDesc.length() > 0) {
                TextView desc = Ui.tv(a, groupDesc, 12, p.textSub);
                desc.setMaxLines(2);
                desc.setEllipsize(TextUtils.TruncateAt.END);
                desc.setPadding(0, Ui.dp(a, 6), 0, 0);
                text.addView(desc);
            }
            TextView hint = Ui.tv(a, L10n.tr(a, "点击可打开或复制链接", "點選可開啟或複製連結", "Tap to open or copy the link"),
                    10.8f, p.primary, true);
            hint.setPadding(0, Ui.dp(a, 6), 0, 0);
            text.addView(hint);
            row.addView(text, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(Ui.tv(a, "›", 19, p.primary, true));

            Ui.clickable(a, row, p, 10);
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    WebSheet.openSingle(a, p, groupName, groupUrl);
                }
            });
            promoList.addView(row);
            if (i < PROMO_GROUPS.length - 1) promoList.addView(dividerLine());
        }
        promoList.addView(dividerLine());
        TextView ask = Ui.tv(a, L10n.tr(a, "想宣群，找作者", "想宣群，找作者", "Want to promote a group? Contact the author."),
                12.5f, p.primary, true);
        ask.setGravity(android.view.Gravity.CENTER);
        ask.setPadding(0, Ui.dp(a, 18), 0, Ui.dp(a, 8));
        promoList.addView(ask);
        promo.addView(promoList);

        Ui.clickable(a, promoHead, p, 10);
        promoHead.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean expand = promoList.getVisibility() != View.VISIBLE;
                float factor = LocaleHelper.animFactor(a);
                promoArrow.animate().rotation(expand ? 90f : 0f)
                        .setDuration(factor <= 0f ? 0 : (long) (260 * factor)).start();
                animatePromoList(promoList, expand, factor, promo);
            }
        });
        col.addView(promo);
        col.addView(Ui.spacer(a, 4));

        Pages.sectionTitle(a, p, col, a.getString(R.string.about_works));
        col.addView(Ui.tv(a, a.getString(R.string.about_works_hint)
                + L10n.tr(a, " · 共 ", " · 共 ", " · total ") + d.works.size()
                + L10n.tr(a, " 个", " 個", ""), 12, p.textSub));
        col.addView(Ui.spacer(a, 6));
        for (Map.Entry<String, List<DataStore.Work>> e : groupWorks(d.works).entrySet()) {
            col.addView(groupBlock(e.getKey(), e.getValue(), d.works));
        }

        /* 开源信息：在官方账号上面单独一栏，点开是独立整页，列出仓库目录与命名对照。 */
        col.addView(Ui.spacer(a, 14));
        Pages.sectionTitle(a, p, col, L10n.tr(a, "开源", "開源", "Open source"));
        LinearLayout oss = Pages.card(a, p);
        LinearLayout ossRow = Ui.row(a);
        ossRow.setPadding(Ui.dp(a, 2), Ui.dp(a, 14), Ui.dp(a, 2), Ui.dp(a, 14));
        TextView ghBadge = Ui.tv(a, "GH", 11, p.onPrimary, true);
        ghBadge.setGravity(android.view.Gravity.CENTER);
        ghBadge.setPadding(Ui.dp(a, 9), Ui.dp(a, 5), Ui.dp(a, 9), Ui.dp(a, 5));
        ghBadge.setBackground(Ui.bg(a, p.primary, 8));
        ossRow.addView(ghBadge);
        ossRow.addView(Ui.hspacer(a, 12));

        LinearLayout ossText = Ui.col(a);
        ossText.addView(Ui.tv(a, L10n.tr(a, "开源信息 · GitHub 项目库", "開源資訊 · GitHub 專案庫",
                "Open source · GitHub repository"), 14.5f, p.text, true));
        TextView ossDesc = Ui.tv(a, L10n.tr(a,
                "主软件、精简版与 26 个插件的源码目录、文件夹含义与完整路径",
                "主軟體、精簡版與 25 個外掛的原始碼目錄、資料夾含義與完整路徑",
                "Folder layout, what each directory holds, and full paths for the main app, lite build and 25 plugins"),
                12, p.textSub);
        ossDesc.setMaxLines(2);
        ossDesc.setEllipsize(TextUtils.TruncateAt.END);
        ossDesc.setPadding(0, Ui.dp(a, 6), 0, 0);
        ossText.addView(ossDesc);
        TextView ossHint = Ui.tv(a, L10n.tr(a, "点击查看完整说明", "點選查看完整說明", "Tap for the full breakdown"),
                10.8f, p.primary, true);
        ossHint.setPadding(0, Ui.dp(a, 6), 0, 0);
        ossText.addView(ossHint);
        ossRow.addView(ossText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ossRow.addView(Ui.tv(a, "›", 19, p.primary, true));
        Ui.clickable(a, ossRow, p, 10);
        ossRow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                OpenSourceActivity.open(a);
            }
        });
        oss.addView(ossRow);
        col.addView(oss);
        col.addView(Ui.spacer(a, 4));

        /* 官方账号 / 群聊 / 频道放到页面最下面，按平台分类，只显示横向图标。 */
        col.addView(Ui.spacer(a, 14));
        Pages.sectionTitle(a, p, col, L10n.tr(a, "官方账号 / 群聊 / 频道", "官方帳號 / 群聊 / 頻道", "Official accounts / groups / channels"));
        TextView officialHint = Ui.tv(a, L10n.tr(a, "按平台分类 · 点击图标展开详情", "按平台分類 · 點選圖示展開詳情", "Grouped by platform · Tap an icon for details"),
                12, p.textSub);
        officialHint.setPadding(Ui.dp(a, 2), 0, 0, Ui.dp(a, 8));
        col.addView(officialHint);
        col.addView(officialIcons());
        Fx.appearOnScroll(col, LocaleHelper.animFactor(a));
    }

    /** 按类别归组，去掉空组，保持固定顺序。 */
    private LinkedHashMap<String, List<DataStore.Work>> groupWorks(List<DataStore.Work> works) {
        LinkedHashMap<String, List<DataStore.Work>> all = new LinkedHashMap<String, List<DataStore.Work>>();
        for (String k : GROUP_ORDER) all.put(k, new ArrayList<DataStore.Work>());
        for (DataStore.Work w : works) {
            String g = (w.group == null || !all.containsKey(w.group)) ? "misc" : w.group;
            all.get(g).add(w);
        }
        LinkedHashMap<String, List<DataStore.Work>> out = new LinkedHashMap<String, List<DataStore.Work>>();
        for (String k : GROUP_ORDER) {
            if (!all.get(k).isEmpty()) out.put(k, all.get(k));
        }
        return out;
    }

    /** 分组块：标题行（可点，默认收起）+ 组内条目。 */
    private View groupBlock(String key, List<DataStore.Work> list, final List<DataStore.Work> all) {
        LinearLayout block = Ui.col(a);

        final LinearLayout items = Ui.col(a);
        final boolean[] built = {false};
        items.setVisibility(View.GONE);

        LinearLayout head = Ui.row(a);
        head.setPadding(Ui.dp(a, 12), Ui.dp(a, 12), Ui.dp(a, 12), Ui.dp(a, 12));
        head.setMinimumHeight(Ui.dp(a, 52));

        final TextView arrow = Ui.tv(a, "▸", 13, p.primary, true);
        head.addView(arrow);
        head.addView(Ui.hspacer(a, 10));
        head.addView(Ui.tv(a, a.getString(groupLabelRes(key)), 14.5f, p.text, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(Ui.tv(a, String.valueOf(list.size()), 12.5f, p.textSub));

        Ui.clickable(a, head, p, 12);
        head.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean expand = items.getVisibility() != View.VISIBLE;
                if (expand && !built[0]) {
                    for (DataStore.Work w : list) {
                        items.addView(workRow(w, all.indexOf(w), false));
                    }
                    built[0] = true;
                }
                items.setVisibility(expand ? View.VISIBLE : View.GONE);
                arrow.setText(expand ? "▾" : "▸");
            }
        });

        block.addView(head);
        block.addView(items);
        block.addView(Ui.spacer(a, 8));
        return block;
    }

    /** 宣群展开/收起按真实高度做动画，不再瞬间切换 GONE / VISIBLE。 */
    /** 独立页宿主（不在主界面底栏下）用：把该页的滚动区交出去，玻璃抓取要挂在它上面。 */
    public View scroller() {
        return shell == null ? null : shell.scroll;
    }

    /**
     * 独立页没有悬浮底栏：原来给底栏留的 112dp 会变成一大块死空，滚到底还差一截，
     * 看起来就像「滑不动、自己弹回去」。这里改成只让出系统导航栏。
     */
    public void fitStandalone() {
        if (shell == null || shell.body == null) return;
        shell.body.setPadding(0, 0, 0, Ui.dp(a, 22) + SystemBars.bottom());
    }

    private void animatePromoList(final LinearLayout content, final boolean expand,
                                  final float factor, final View container) {
        if (GlassStyle.on(a)) {
            animatePromoListGlass(content, expand, factor, container);
            return;
        }
        final ValueAnimator old = promoAnim;
        promoAnim = null;
        if (old != null) old.cancel();

        final LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) content.getLayoutParams();
        if (lp == null) return;

        if (factor <= 0f) {
            content.setVisibility(expand ? View.VISIBLE : View.GONE);
            lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            content.requestLayout();
            return;
        }

        if (expand) {
            content.setVisibility(View.VISIBLE);
            int width = container.getWidth() - container.getPaddingLeft() - container.getPaddingRight();
            if (width <= 0) {
                lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                content.requestLayout();
                return;
            }
            content.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            final int target = Math.max(1, content.getMeasuredHeight());
            lp.height = 0;
            content.requestLayout();

            final ValueAnimator anim = ValueAnimator.ofInt(0, target);
            promoAnim = anim;
            anim.setDuration((long) ((GlassStyle.on(a) ? 430 : 320) * factor));
            anim.setInterpolator(Fx.ease(getContext()));
            anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator a) {
                    lp.height = (Integer) a.getAnimatedValue();
                    content.requestLayout();
                }
            });
            anim.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(android.animation.Animator animation) {
                    if (promoAnim != anim) return;
                    lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                    content.requestLayout();
                    promoAnim = null;
                }
            });
            anim.start();
            return;
        }

        final int start = Math.max(1, content.getHeight());
        final ValueAnimator anim = ValueAnimator.ofInt(start, 0);
        promoAnim = anim;
        anim.setDuration((long) ((GlassStyle.on(a) ? 360 : 280) * factor));
        anim.setInterpolator(Fx.ease(getContext()));
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                lp.height = (Integer) a.getAnimatedValue();
                content.requestLayout();
            }
        });
        anim.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                if (promoAnim != anim) return;
                content.setVisibility(View.GONE);
                lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                content.requestLayout();
                promoAnim = null;
            }
        });
        anim.start();
    }

    /** 液态玻璃专属展开：高度用 iOS ease，内容同时从 0.975 放大并淡入；不复用薄荷的高度动画。 */
    private void animatePromoListGlass(final LinearLayout content, final boolean expand,
                                       final float factor, final View container) {
        ValueAnimator old = promoAnim;
        promoAnim = null;
        if (old != null) old.cancel();
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) content.getLayoutParams();
        if (lp == null) return;
        if (factor <= 0f) {
            content.setVisibility(expand ? View.VISIBLE : View.GONE);
            lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            content.requestLayout();
            return;
        }
        if (expand) {
            content.setVisibility(View.VISIBLE);
            int width = container.getWidth() - container.getPaddingLeft() - container.getPaddingRight();
            if (width <= 0) {
                lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                content.requestLayout();
                return;
            }
            content.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            int target = Math.max(1, content.getMeasuredHeight());
            lp.height = 0;
            content.setAlpha(0.92f);
            content.setScaleX(0.975f);
            content.setScaleY(0.975f);
            content.setPivotY(0f);
            content.requestLayout();
            promoAnim = GlassAnim.height(content, lp, 0, target, factor, new Runnable() {
                @Override public void run() {
                    lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                    content.requestLayout();
                    promoAnim = null;
                }
            });
            content.animate().alpha(1f).scaleX(1f).scaleY(1f)
                    .setDuration((long) (520 * factor)).setInterpolator(GlassAnim.spring()).start();
            return;
        }
        int start = Math.max(1, content.getHeight());
        content.animate().alpha(0.92f).scaleX(0.985f).scaleY(0.985f)
                .setDuration((long) (360 * factor)).setInterpolator(GlassAnim.ease()).start();
        promoAnim = GlassAnim.height(content, lp, start, 0, factor, new Runnable() {
            @Override public void run() {
                content.setVisibility(View.GONE);
                content.setAlpha(1f);
                content.setScaleX(1f);
                content.setScaleY(1f);
                promoAnim = null;
            }
        });
    }

    /** 横向平台图标行：只显示真实 App 图标，尺寸等于旧图标的半径。 */
    /** 图标条展开状态；页面重建后默认收起到前四项。 */
    private boolean officialExpanded;
    private final List<ValueAnimator> officialAnims = new ArrayList<ValueAnimator>();

    /**
     * 图标条：默认只露抖音、QQ、X、YouTube 四项，第 5 格是「+N」，
     * 点了以后按顺序一格一格把剩下的平台插进来，第 5 格跟着往右移；再点收回。
     */
    private View officialIcons() {
        final HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        hs.setFillViewport(false);
        hs.setSmoothScrollingEnabled(true);

        final LinearLayout row = Ui.row(a);
        row.setPadding(Ui.dp(a, 2), Ui.dp(a, 2), Ui.dp(a, 4), Ui.dp(a, 2));

        final String[] leadIds = {"douyin", "qq", "x", "youtube"};
        final List<Platform> lead = new ArrayList<Platform>();
        for (String id : leadIds) for (Platform plat : PLATFORMS)
            if (plat.id.equals(id) && countFor(id) > 0) { lead.add(plat); break; }
        final List<Platform> rest = new ArrayList<Platform>();
        for (Platform plat : PLATFORMS) {
            if (countFor(plat.id) <= 0) continue;
            boolean isLead = false;
            for (Platform l : lead) if (l.id.equals(plat.id)) isLead = true;
            if (!isLead) rest.add(plat);
        }

        final int cell = Ui.dp(a, 41);           // 29dp 图标 + 12dp 间距
        final List<View> restCells = new ArrayList<View>();
        for (Platform plat : lead) row.addView(platformCell(plat, cell));
        for (Platform plat : rest) {
            View v = platformCell(plat, 0);
            v.setVisibility(View.GONE);
            restCells.add(v);
            row.addView(v);
        }

        final TextView more = Ui.tv(a, rest.isEmpty() ? "·" : "+" + rest.size(), 12.5f, p.primary, true);
        more.setGravity(Gravity.CENTER);
        more.setContentDescription(L10n.tr(a, "展开更多平台", "展開更多平台", "Show more platforms"));
        more.setClickable(true);
        row.addView(more, new LinearLayout.LayoutParams(cell, cell));

        more.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                for (ValueAnimator running : officialAnims) running.cancel();
                officialAnims.clear();
                if (!officialExpanded) {
                    officialExpanded = true;
                    more.setText("−");
                    more.setContentDescription(L10n.tr(a, "收起更多平台", "收起更多平台", "Hide extra platforms"));
                    for (int i = 0; i < restCells.size(); i++) {
                        final View cellView = restCells.get(i);
                        cellView.setVisibility(View.VISIBLE);
                        animateCell(cellView, cell, i * 55L, true);
                    }
                    hs.postDelayed(new Runnable() {
                        @Override public void run() { hs.smoothScrollTo(row.getWidth(), 0); }
                    }, restCells.size() * 55L + 240L);
                } else {
                    officialExpanded = false;
                    more.setText("+" + restCells.size());
                    more.setContentDescription(L10n.tr(a, "展开更多平台", "展開更多平台", "Show more platforms"));
                    for (int i = restCells.size() - 1; i >= 0; i--) {
                        final View cellView = restCells.get(i);
                        animateCell(cellView, cell, (restCells.size() - 1 - i) * 40L, false);
                    }
                    hs.smoothScrollTo(0, 0);
                }
            }
        });

        hs.addView(row, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return hs;
    }

    /** 一格图标：外层宽度可动画，里面是固定 29dp 的品牌图标 + 12dp 间距。 */
    private View platformCell(final Platform plat, int widthPx) {
        LinearLayout box = Ui.row(a);
        box.setGravity(Gravity.CENTER_VERTICAL);
        ImageView icon = new ImageView(a);
        icon.setImageResource(plat.iconRes);
        icon.setScaleType(ImageView.ScaleType.CENTER_CROP);
        icon.setContentDescription(plat.name(a));
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(Ui.dp(a, 29), Ui.dp(a, 29));
        ilp.rightMargin = widthPx > 0 ? Ui.dp(a, 12) : Ui.dp(a, 12);
        box.addView(icon, ilp);
        box.setLayoutParams(new LinearLayout.LayoutParams(widthPx, Ui.dp(a, 29)));
        icon.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showPlatform(plat); }
        });
        return box;
    }

    /** 单格从 0 展开到满宽（或反向收回），带一点横移和淡入，形成一格接一格出现的观感。 */
    private void animateCell(final View v, int fullWidth, long delay, final boolean expand) {
        final LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) v.getLayoutParams();
        final int from = expand ? 0 : fullWidth;
        final int to = expand ? fullWidth : 0;
        ValueAnimator anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(220);
        anim.setStartDelay(delay);
        anim.setInterpolator(new DecelerateInterpolator());
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator animation) {
                float f = (Float) animation.getAnimatedValue();
                lp.width = (int) (from + (to - from) * f);
                v.setLayoutParams(lp);
                v.setAlpha(expand ? f : 1f - f);
                v.setTranslationX(Ui.dp(a, 6) * (1f - f));
            }
        });
        anim.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                v.setAlpha(1f);
                v.setTranslationX(0f);
                if (!expand) {
                    lp.width = 0;
                    v.setLayoutParams(lp);
                    v.setVisibility(View.GONE);
                }
            }
        });
        officialAnims.add(anim);
        anim.start();
    }

    private int countFor(String platform) {
        int n = 0;
        for (Acc acc : OFFICIAL) if (acc.platform.equals(platform)) n++;
        return n;
    }

    /** 点击平台图标后展开的详情页：按平台只列该平台的账号、群聊和频道。 */
    private void showPlatform(Platform plat) {
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, plat.name(a) + " · " + countFor(plat.id)
                + L10n.tr(a, " 个入口", " 個入口", " entries")));
        body.addView(Sheet.note(a, p, L10n.tr(a, "同一平台下的账号、群聊和频道都在这里；点击条目可打开或复制链接。",
                "同一平台下的帳號、群聊和頻道都在這裡；點選條目可開啟或複製連結。",
                "Accounts, groups and channels on this platform are listed here; tap an entry to open or copy the link.")));

        final Dialog[] holder = new Dialog[1];
        for (final Acc acc : OFFICIAL) {
            if (!acc.platform.equals(plat.id)) continue;
            String subLine = acc.sub(a);
            if (acc.mode == 0 && Pages.isUrl(acc.url)) subLine = subLine + "\n" + shorten(acc.url);
            LinearLayout row = Sheet.row(a, p, acc.name(a), subLine, p.text);
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (acc.mode == 1) {
                        copyText(acc.url);
                        Toast.makeText(a, L10n.tr(a, "已复制微信号：" + acc.url, "已複製微信號：" + acc.url,
                                "WeChat ID copied: " + acc.url), Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (holder[0] != null) holder[0].dismiss();
                    if (acc.mode == 2) {
                        showWechatQr();
                    } else {
                        WebSheet.openSingle(a, p, acc.name(a), acc.url);
                    }
                }
            });
            body.addView(row);
            body.addView(dividerLine());
        }
        LinearLayout close = Sheet.row(a, p, L10n.tr(a, "关闭", "關閉", "Close"), "", p.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (holder[0] != null) holder[0].dismiss(); }
        });
        body.addView(close);
        holder[0] = Sheet.show(a, p, body);
    }

    /** 共创者一行：名字 + 角色 + 一句负责范围，不提供账号入口。 */
    private View creatorRow(String name, String role, String note) {
        LinearLayout row = Ui.row(a);
        row.setPadding(Ui.dp(a, 2), Ui.dp(a, 10), Ui.dp(a, 2), Ui.dp(a, 10));
        row.setMinimumHeight(Ui.dp(a, 56));

        LinearLayout text = Ui.col(a);
        text.addView(Ui.tv(a, name, 15, p.text, true));
        TextView roleView = Ui.tv(a, role, 12, p.primary, true);
        roleView.setPadding(0, Ui.dp(a, 3), 0, 0);
        text.addView(roleView);
        TextView noteView = Ui.tv(a, note, 11.5f, p.textSub);
        noteView.setPadding(0, Ui.dp(a, 2), 0, 0);
        text.addView(noteView);
        row.addView(text, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    /** 复制微信号到剪贴板；Android 10 起应用不可读剪贴板，只负责写入。 */
    private void copyText(String text) {
        try {
            ClipboardManager cm = (ClipboardManager) a.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("Clear_Blue-FGH", text));
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageAbout"); }
    }

    /** 微信二维码：原图裁掉了头像和说明，只留二维码本体。 */
    private void showWechatQr() {
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, L10n.tr(a, "微信二维码", "微信二維碼", "WeChat QR code")));
        body.addView(Sheet.note(a, p, L10n.tr(a,
                "用微信扫一扫添加好友；微信号 Clear_Blue-FGH 也可以直接复制。",
                "用微信掃一掃新增好友；微信號 Clear_Blue-FGH 也可以直接複製。",
                "Scan with WeChat to add me, or copy the ID Clear_Blue-FGH.")));
        ImageView qr = new ImageView(a);
        qr.setImageResource(R.drawable.qr_wechat);
        qr.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int size = Math.min(Ui.dp(a, 268),
                a.getResources().getDisplayMetrics().widthPixels - Ui.dp(a, 96));
        LinearLayout.LayoutParams qlp = new LinearLayout.LayoutParams(size, size);
        qlp.gravity = android.view.Gravity.CENTER_HORIZONTAL;
        qlp.topMargin = Ui.dp(a, 6);
        qr.setBackgroundColor(0xFFFFFFFF);
        body.addView(qr, qlp);
        LinearLayout close = Sheet.row(a, p, L10n.tr(a, "关闭", "關閉", "Close"), null, p.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Sheet.dismissTop(a); }
        });
        body.addView(close);
        Sheet.show(a, p, body);
    }

    private View dividerLine() {
        View v = new View(a);
        v.setBackgroundColor(p.divider);
        v.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(a, 1))));
        return v;
    }

    private String versionName(Activity a) {
        try {
            return a.getPackageManager().getPackageInfo(a.getPackageName(), 0).versionName;
        } catch (Throwable ignored) {
            return "未知版本";
        }
    }

    private static int groupLabelRes(String key) {
        if ("ranks".equals(key)) return R.string.group_ranks;
        if ("games".equals(key)) return R.string.group_games;
        if ("tools".equals(key)) return R.string.group_tools;
        if ("render".equals(key)) return R.string.group_render;
        if ("algo".equals(key)) return R.string.group_algo;
        if ("physics".equals(key)) return R.string.group_physics;
        if ("sim".equals(key)) return R.string.group_sim;
        return R.string.group_misc;
    }

    /** 栏式行：名称 + 说明 + 首条链接；点击进入该条目自己的详情页。 */
    private View workRow(final DataStore.Work w, final int index, final boolean account) {
        LinearLayout wrap = Ui.col(a);
        wrap.setPadding(Ui.dp(a, 2), Ui.dp(a, 4), Ui.dp(a, 2), Ui.dp(a, 4));

        LinearLayout r = Ui.col(a);
        r.setMinimumHeight(Ui.dp(a, 68));
        r.setPadding(Ui.dp(a, 14), Ui.dp(a, 11), Ui.dp(a, 14), Ui.dp(a, 11));
        r.addView(Ui.tv(a, w.name, 14.5f, p.text, true));
        if (w.desc.length() > 0) {
            TextView sub = Ui.tv(a, w.desc, 12, p.textSub);
            sub.setMaxLines(2);
            sub.setEllipsize(TextUtils.TruncateAt.END);
            r.addView(sub);
        }
        String first = firstLink(w);
        if (Pages.isUrl(first)) {
            TextView url = Ui.tv(a, shorten(first), 11.5f, p.primary);
            url.setMaxLines(1);
            url.setEllipsize(TextUtils.TruncateAt.END);
            url.setPadding(0, Ui.dp(a, 3), 0, 0);
            r.addView(url);
        }
        Ui.clickable(a, r, p, 12);
        r.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                DetailActivity.open(a, account ? DetailActivity.TYPE_ACCOUNT : DetailActivity.TYPE_WORK,
                        index, w.name);
            }
        });

        wrap.addView(r, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return wrap;
    }

    private String firstLink(DataStore.Work w) {
        if (Pages.isUrl(w.link)) return w.link;
        for (String u : w.links) if (Pages.isUrl(u)) return u;
        return "";
    }

    private LinkedHashMap<String, String> linkMap(DataStore.Work w) {
        LinkedHashMap<String, String> map = new LinkedHashMap<String, String>();
        if (Pages.isUrl(w.link)) map.put(shorten(w.link), w.link);
        for (String u : w.links) if (Pages.isUrl(u)) map.put(shorten(u), u);
        return map;
    }

    private static String shorten(String url) {
        if (url == null) return "";
        return url.length() > 46 ? url.substring(0, 44) + "…" : url;
    }
}