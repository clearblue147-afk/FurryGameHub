package com.clearblue.furrygamehub.page;

import com.clearblue.furrygamehub.core.Bg;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.app.Activity;
import java.io.File;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import android.widget.ScrollView;
import android.widget.Toast;

/** 设置：语言 / 主题 / 排版比例（可手动切换设备排版）、日志目录与存储权限，以及关于入口。 */
public class PageSettings extends FrameLayout implements com.clearblue.furrygamehub.ui.LightPage {

    /** 申请存储权限的请求码（旧系统需要运行时授权）。 */
    public static final int REQ_STORAGE = 1001;

    private static final String[] LAYOUT_VALUES = {
            LayoutCfg.AUTO, LayoutCfg.PHONE, LayoutCfg.LARGE_PHONE, LayoutCfg.TABLET, LayoutCfg.FOLD2, LayoutCfg.FOLD3};

    private final Palette p;
    private final Activity a;

    /**
     * 设置页每一行都是静态入口，改资料、发称号、签到都影响不到它，所以这里只要把版本记成已看过，
     * 不再整页重建——以前一回来就重建，滚动位置全丢。
     */
    @Override
    public void lightRefresh(java.util.Set<String> scopes) {
        com.clearblue.furrygamehub.data.Rev.markRendered(a);
    }

    public PageSettings(final Activity a, Palette p, LayoutCfg cfg, final Pages.Host host) {
        super(a);
        this.a = a;
        this.p = p;
        Pages.PageShell shell = Pages.shell(this, a, p, cfg);
        LinearLayout col = shell.body;
        Pages.header(a, p, shell.header, a.getString(R.string.settings_title), null);

        /* 设置项搜索：条目越加越多，往下翻太慢，直接按字筛 */
        LinearLayout sbox = Ui.col(a);
        sbox.setPadding(0, Ui.dp(a, 2), 0, Ui.dp(a, 6));
        LinearLayout srow = Ui.row(a);
        srow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        final android.widget.EditText kw = new android.widget.EditText(a);
        kw.setTextSize(13.5f);
        kw.setTextColor(p.text);
        kw.setHintTextColor(p.textSub);
        kw.setHint(L10n.tr(a, "搜索设置项，例如「备份」「称号」「密度」", "搜尋設定項，例如「備份」「稱號」「密度」",
                "Search settings, e.g. backup, title, density"));
        kw.setBackground(null);
        kw.setSingleLine(true);
        kw.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        kw.setPadding(0, Ui.dp(a, 6), 0, Ui.dp(a, 6));
        /* 同一行右侧还有「命中 N 项」；横屏或窄窗时给输入框留个下限 */
        kw.setMinWidth(Ui.dp(a, 96));
        srow.addView(kw, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final TextView hitInfo = Ui.tv(a, "", 10.5f, p.textSub);
        srow.addView(hitInfo);
        sbox.addView(srow);
        col.addView(sbox);
        final View searchBox = sbox;
        kw.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int af) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) {}
            @Override public void afterTextChanged(android.text.Editable e) {
                String q = e == null ? "" : e.toString().trim().toLowerCase(java.util.Locale.ROOT);
                int hits = 0;
                int from = col.indexOfChild(searchBox) + 1;
                for (int i = from; i < col.getChildCount(); i++) {
                    View c = col.getChildAt(i);
                    if (q.length() == 0) {
                        c.setVisibility(View.VISIBLE);
                        hits++;
                        continue;
                    }
                    String text = collectText(c);
                    boolean ok = text.toLowerCase(java.util.Locale.ROOT).contains(q);
                    c.setVisibility(ok ? View.VISIBLE : View.GONE);
                    if (ok) hits++;
                }
                hitInfo.setText(q.length() == 0 ? "" : L10n.tr(a, "命中 ", "命中 ", "") + hits
                        + L10n.tr(a, " 项", " 項", " matches"));
            }
        });

        if (GlassStyle.on(a)) {
            /* 画质入口放到设置页最上方，保证任何屏幕方向、任何滚动位置都能第一眼看到。 */
            rowText(a, col, L10n.tr(a, "液态玻璃画质", "液態玻璃畫質", "Liquid glass quality"), GlassQuality.label(a),
                    new View.OnClickListener() {
                        @Override public void onClick(View v) { qualityDialog(a); }
                    });
        }
        {
            /* 精简模式以前只有「进」没有「出」：崩溃兜底开了之后就一直静音、动效全关，
               找不到地方关掉。这里给它一个开关，开着的状态下才出现。 */
            boolean safe = a.getSharedPreferences("fgh_state", Activity.MODE_PRIVATE)
                    .getBoolean("safe_mode", false);
            if (safe) {
                rowText(a, col, L10n.tr(a, "精简模式（已开启）", "精簡模式（已開啟）", "Safe mode (on)"),
                        L10n.tr(a, "点一下恢复动效与完整界面", "點一下恢復動效與完整介面", "Tap to restore motion and the full UI"),
                        new View.OnClickListener() {
                            @Override public void onClick(View v) {
                                a.getSharedPreferences("fgh_state", Activity.MODE_PRIVATE).edit()
                                        .putBoolean("safe_mode", false).apply();
                                Toast.makeText(a, L10n.tr(a, "已退出精简模式，界面重新载入",
                                                "已退出精簡模式，介面重新載入", "Safe mode off; reloading"),
                                        Toast.LENGTH_SHORT).show();
                                try { a.recreate(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageSettings"); }
                            }
                        });
            }
        }
        /* 账号：没注册就写着「未注册」，点开就是注册表/登录/账号管理 */
        boolean reg = com.clearblue.furrygamehub.data.Account.registered(a);
        rowText(a, col, L10n.tr(a, "账号", "帳號", "Account"),
                reg ? (com.clearblue.furrygamehub.data.ProfileStore.id(a)
                        + L10n.tr(a, " · 已注册，改动会自动上传", " · 已註冊，改動會自動上傳",
                        " · registered, changes upload automatically"))
                        : L10n.tr(a, "未注册 · 点这里注册或登录，未注册不上传任何内容",
                        "未註冊 · 點這裡註冊或登入，未註冊不上傳任何內容",
                        "Not registered · tap to register or log in; nothing is uploaded until then"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        com.clearblue.furrygamehub.page.RegSheet.open(a, p);
                    }
                });
        /* 云名片：以前只能在个人页最底下点进去，设置里补一条直达 */
        rowText(a, col, L10n.tr(a, "云名片", "雲名片", "Cloud card"),
                L10n.tr(a, "发布、公开开关、精选照片是否上名片",
                        "發布、公開開關、精選照片是否上名片",
                        "Publish, section switches, whether highlights go on the card"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        com.clearblue.furrygamehub.page.CloudCardActivity.open(a, com.clearblue.furrygamehub.data.ProfileStore.id(a));
                    }
                });
        /* 公开内容撤回：以前只在个人页的公开设置里，放到设置里更好找 */
        rowText(a, col, L10n.tr(a, "撤回我公开的内容", "撤回我公開的內容", "Withdraw public data"),
                L10n.tr(a, "名片、目录、统计一次清空，自己发的崩溃记录也清掉",
                        "名片、目錄、統計一次清空，自己發的崩潰記錄也清掉",
                        "Clears card, directory, stats and your own crash reports"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        withdraw(a);
                    }
                });
        /* 公告记录：以前公告只在启动时弹一次，弹不出来就彻底看不到了，也没地方清 */
        rowText(a, col, L10n.tr(a, "公告记录", "公告記錄", "Notices"),
                com.clearblue.furrygamehub.data.Announce.unread(a) > 0
                        ? L10n.tr(a, "未读 " + com.clearblue.furrygamehub.data.Announce.unread(a)
                                + " 条 · 管理层推过的公告都留了一份，可以清",
                        "未讀 " + com.clearblue.furrygamehub.data.Announce.unread(a)
                                + " 條 · 管理層推過的公告都留了一份，可以清",
                        com.clearblue.furrygamehub.data.Announce.unread(a)
                                + " unread · every pushed notice is kept here and can be cleared")
                        : L10n.tr(a, "管理层推过的公告都留了一份，可以清",
                        "管理層推過的公告都留了一份，可以清",
                        "Every pushed notice is kept here and can be cleared"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        com.clearblue.furrygamehub.page.AnnounceLogActivity.open(a);
                    }
                });
        /* 称号快到期提醒：只在个人页那一行补一句，不弹窗、不打扰 */
        rowText(a, col, L10n.tr(a, "称号到期提醒", "稱號到期提醒", "Title expiry reminder"),
                com.clearblue.furrygamehub.data.TitleStore.remind(a)
                        ? L10n.tr(a, "开 · 快到期的称号会在个人页提示", "開 · 快到期的稱號會在個人頁提示",
                        "On · expiring titles are noted on your profile")
                        : L10n.tr(a, "关 · 不在个人页提示", "關 · 不在個人頁提示", "Off · no note on your profile"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        boolean now = !com.clearblue.furrygamehub.data.TitleStore.remind(a);
                        com.clearblue.furrygamehub.data.TitleStore.setRemind(a, now);
                        Toast.makeText(a, now ? L10n.tr(a, "已开启称号到期提醒", "已開啟稱號到期提醒", "Reminder on")
                                        : L10n.tr(a, "已关闭称号到期提醒", "已關閉稱號到期提醒", "Reminder off"),
                                Toast.LENGTH_SHORT).show();
                        try { a.recreate(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageSettings"); }
                    }
                });
        /* 崩溃日志：管理层或有「官方」称号才看得到，跟管理层页里的入口同一个权限口径 */
        if (com.clearblue.furrygamehub.data.Mgmt.on(a)
                || com.clearblue.furrygamehub.data.TitleStore.self(a).contains("官方")
                || com.clearblue.furrygamehub.data.TitleStore.self(a).toLowerCase(java.util.Locale.ROOT).contains("official")) {
            rowText(a, col, L10n.tr(a, "崩溃日志", "崩潰日誌", "Crash records"),
                    L10n.tr(a, "谁、什么设备、什么时候、崩在哪；可筛选、导出、清空",
                            "誰、什麼裝置、什麼時候、崩在哪；可篩選、匯出、清空",
                            "Who, which device, when and where; filter, export, clear"),
                    new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            com.clearblue.furrygamehub.page.CrashLogsActivity.open(a);
                        }
                    });
        }
        /* 渲染自检：排查「背景图/壁纸到底有没有画」时不用再猜 */
        rowText(a, col, L10n.tr(a, "渲染自检", "渲染自檢", "Render check"),
                L10n.tr(a, "当前风格、背景图、壁纸是否真的画出来了",
                        "當前風格、背景圖、壁紙是否真的畫出來了",
                        "Which style is on, and whether cover and wallpaper are actually drawn"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        com.clearblue.furrygamehub.core.Maintenance.showRenderCheck(a, p);
                    }
                });

        /* 管理层：只有拿激活文件解开过才出现，平时根本看不到这一行 */
        if (com.clearblue.furrygamehub.data.Mgmt.on(a)) {
            rowText(a, col, L10n.tr(a, "管理层", "管理層", "Management"),
                    L10n.tr(a, "发称号 · 看下载与安装总数、在线与用户数",
                            "發稱號 · 看下載與安裝總數、線上與使用者數",
                            "Grant titles · download/install totals, online and user counts"),
                    new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            com.clearblue.furrygamehub.page.MgmtActivity.open(a);
                        }
                    });
        }
        /* 更新锁：只有管理层能看到，平时所有人查更新都是「已是最新」 */
        if (com.clearblue.furrygamehub.data.Mgmt.on(a)) {
            rowText(a, col, L10n.tr(a, "更新锁", "更新鎖", "Update lock"),
                    com.clearblue.furrygamehub.data.UpdateLock.cachedOpen(a)
                            ? L10n.tr(a, "全员更新已开启 · 点这里改成只邀请某些账号",
                            "全員更新已開啟 · 點這裡改成只邀請某些帳號",
                            "Everyone can update · tap to switch to invited-only")
                            : L10n.tr(a, "已锁定 · 只有邀请名单里的账号能更新",
                            "已鎖定 · 只有邀請名單裡的帳號能更新",
                            "Locked · only invited accounts can update")
                            + " · " + L10n.tr(a, "最低版本 ", "最低版本 ", "min ")
                            + com.clearblue.furrygamehub.data.MinVersion.label(a),
                    new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            com.clearblue.furrygamehub.page.UpdateLockActivity.open(a);
                        }
                    });
        }
        row(a, col, R.string.settings_language, langLabel(a), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                languageDialog(a);
            }
        });
        row(a, col, R.string.settings_style, styleLabel(a), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                styleDialog(a);
            }
        });
        rowText(a, col, L10n.tr(a, "四种风格并排看", "四種風格並排看", "Compare the four styles"),
                L10n.tr(a, "薄荷 · 深色 · 液态玻璃 · 新春 2027，一屏对比再决定",
                        "薄荷 · 深色 · 液態玻璃 · 新春 2027，一屏對比再決定",
                        "Mint, dark, liquid glass and Spring 2027 side by side"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) { showStylePreview(a); }
                });
        boolean contrastOn = LocaleHelper.contrast(a);
        rowText(a, col, L10n.tr(a, "高对比度", "高對比度", "High contrast"),
                contrastOn ? L10n.tr(a, "开 · 正文纯黑纯白，次要字更实",
                        "開 · 正文純黑純白，次要字更實",
                        "On · body text pure black or white, secondary text firmer")
                        : L10n.tr(a, "关 · 跟随当前风格的文字灰度",
                        "關 · 跟隨目前風格的文字灰階",
                        "Off · follow the current style's text tones"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        LocaleHelper.setContrast(a, !LocaleHelper.contrast(a));
                        try { a.recreate(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageSettings"); }
                    }
                });
        if (!SpringStyle.on(a) && !GlassStyle.on(a)) {
            boolean mintSlide = LocaleHelper.mintSlide(a);
            rowText(a, col, L10n.tr(a, "栏目左右横移", "欄目左右橫移", "Tab slide"),
                    mintSlide ? L10n.tr(a, "开 · 一格两格整页横移，三格以上环入环出",
                            "開 · 一格兩格整頁橫移，三格以上環入環出",
                            "On · whole-page slide for 1–2 tabs, wrap for 3+")
                            : L10n.tr(a, "关 · 跨多栏时中间页只画占位卡",
                            "關 · 跨多欄時中間頁只畫佔位卡",
                            "Off · placeholder cards when crossing several tabs"),
                    new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            LocaleHelper.setMintSlide(a, !LocaleHelper.mintSlide(a));
                            try { a.recreate(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageSettings"); }
                        }
                    });
        }
        if (SpringStyle.on(a)) {
            rowText(a, col, L10n.tr(a, "新春动效", "新春動效", "Spring motion"), springMotionLabel(a),
                    new View.OnClickListener() {
                        @Override public void onClick(View v) { springMotionDialog(a); }
                    });
        }
        if (GlassStyle.on(a)) {
            row(a, col, R.string.settings_glass_wallpaper, WallpaperStore.label(a), new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    WallpaperPicker.show(a, p, new Runnable() {
                        @Override public void run() {
                            try { a.recreate(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageSettings"); }
                        }
                    });
                }
            });
            row(a, col, R.string.settings_clear_images, WallpaperStore.dataLabel(a), new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    WallpaperPicker.clearData(a, p, new Runnable() {
                        @Override public void run() {
                            try { a.recreate(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageSettings"); }
                        }
                    });
                }
            });
        }
        row(a, col, R.string.settings_legal, Legal.countLabel(a), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Legal.showList(a, p);
            }
        });
        rowText(a, col, L10n.tr(a, "链接体检", "連結體檢", "Link check"),
                LinkHealth.isRunning()
                        ? L10n.tr(a, "检测中 ", "檢測中 ", "Checking ") + LinkHealth.progressDone() + "/" + LinkHealth.progressTotal()
                        : LinkHealth.deadCount(a) > 0
                        ? L10n.tr(a, "失效 ", "失效 ", "Dead ") + LinkHealth.deadCount(a)
                        : LinkHealth.issueCount(a) > 0
                        ? L10n.tr(a, "异常 ", "異常 ", "Issues ") + LinkHealth.issueCount(a)
                        : LinkHealth.checkedCount(a) > 0
                        ? L10n.tr(a, "无失效", "無失效", "No dead links")
                        : L10n.tr(a, "打开检测", "開啟檢測", "Open check"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        a.startActivity(new android.content.Intent(a, LinkHealthActivity.class));
                    }
                });
        row(a, col, L10n.tr(a, "新手引导（重新看一遍）", "新手引導（重新看一遍）", "First-run guide (replay)"),
                L10n.tr(a, "注册 → 头像背景 → 名称简介标签 → 自动上传，共四页",
                        "註冊 → 頭像背景 → 名稱簡介標籤 → 自動上傳，共四頁",
                        "Sign-up, avatar and cover, name/bio/tags, auto upload — four pages"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        try {
                            a.getSharedPreferences("fgh_state", android.app.Activity.MODE_PRIVATE).edit()
                                    .putBoolean("onboard_done", false).apply();
                            a.startActivity(new android.content.Intent(a,
                                    com.clearblue.furrygamehub.page.OnboardActivity.class));
                        } catch (Throwable t) {
                            android.widget.Toast.makeText(a, L10n.tr(a, "打不开引导", "打不開引導", "Cannot open the guide"),
                                    android.widget.Toast.LENGTH_SHORT).show();
                        }
                    }
                });
        row(a, col, R.string.settings_profile,
                L10n.tr(a, "名称、简介、标签、头像、背景图、精选图片",
                        "名稱、簡介、標籤、頭像、背景圖、精選圖片",
                        "Name, bio, tags, avatar, cover, highlights"),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        ProfileEdit.showMenu(a, p, null);
                    }
                });
        row(a, col, R.string.settings_theme, themeLabel(a), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                themeDialog(a);
            }
        });
        row(a, col, R.string.settings_layout, layoutLabel(a), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                layoutDialog(a);
            }
        });
        row(a, col, R.string.settings_nav_side, navSideLabel(a), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                navSideDialog(a);
            }
        });
        row(a, col, R.string.settings_font_size, fontLabel(a), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                fontDialog(a);
            }
        });
        row(a, col, L10n.tr(a, "界面密度", "介面密度", "Density"),
                densityLabel(a), new View.OnClickListener() {
                    @Override public void onClick(View v) { densityDialog(a); }
                });

        /* 横屏抽屉：宽度怎么算、点哪里能收回、标签面板贴哪一侧 —— 都放在这里自己定 */
        row(a, col, L10n.tr(a, "横屏抽屉宽度", "橫屏抽屜寬度", "Landscape drawer width"),
                drawerWidthLabel(a), new View.OnClickListener() {
                    @Override public void onClick(View v) { drawerWidthDialog(a); }
                });
        /* 横屏正文左右让出多少：侧栏已经占了一侧，正文再贴边字就全堆在左边 */
        row(a, col, L10n.tr(a, "横屏页边距", "橫屏頁邊距", "Landscape page margins"),
                landPadLabel(a), new View.OnClickListener() {
                    @Override public void onClick(View v) { landPadDialog(a); }
                });
        row(a, col, L10n.tr(a, "抽屉展开后点任意处收回", "抽屜展開後點任意處收回",
                        "Close drawer on any tap"),
                com.clearblue.furrygamehub.data.DrawerCfg.tapClose(a)
                        ? L10n.tr(a, "开", "開", "On") : L10n.tr(a, "关", "關", "Off"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        com.clearblue.furrygamehub.data.DrawerCfg.setTapClose(a,
                                !com.clearblue.furrygamehub.data.DrawerCfg.tapClose(a));
                        try { a.recreate(); } catch (Throwable ignored) {
                            com.clearblue.furrygamehub.core.Err.silent(ignored, "PageSettings");
                        }
                    }
                });
        row(a, col, L10n.tr(a, "剪贴板链接提示", "剪貼簿連結提示", "Clipboard link prompt"),
                com.clearblue.furrygamehub.ui.ClipWatch.enabled(a)
                        ? L10n.tr(a, "开", "開", "On") : L10n.tr(a, "关", "關", "Off"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        boolean on = !com.clearblue.furrygamehub.ui.ClipWatch.enabled(a);
                        com.clearblue.furrygamehub.ui.ClipWatch.setEnabled(a, on);
                        try { a.recreate(); } catch (Throwable ignored) {
                            com.clearblue.furrygamehub.core.Err.silent(ignored, "PageSettings");
                        }
                    }
                });
        row(a, col, L10n.tr(a, "自动上传名片", "自動上傳名片", "Auto-upload card"),
                com.clearblue.furrygamehub.data.CloudCard.autoOff(a)
                        ? L10n.tr(a, "关（只手动上传）", "關（只手動上傳）", "Off (manual only)")
                        : L10n.tr(a, "开", "開", "On"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        com.clearblue.furrygamehub.data.CloudCard.setAutoOff(a,
                                !com.clearblue.furrygamehub.data.CloudCard.autoOff(a));
                        try { a.recreate(); } catch (Throwable ignored) {
                            com.clearblue.furrygamehub.core.Err.silent(ignored, "PageSettings");
                        }
                    }
                });
        row(a, col, L10n.tr(a, "横屏标签面板位置", "橫屏標籤面板位置", "Landscape tag panel side"),
                com.clearblue.furrygamehub.data.DrawerCfg.tagsSide(a) == 1
                        ? L10n.tr(a, "左侧", "左側", "Left") : L10n.tr(a, "右侧", "右側", "Right"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) { tagsSideDialog(a); }
                });
        if (!SpringStyle.on(a)) {
            /* 新春风格锁定宣纸/朱砂/鎏金配色，自定义文字色在这套风格下没有意义。 */
            row(a, col, R.string.settings_text_color, textColorLabel(a), new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    textColorDialog(a);
                }
            });
        }
        row(a, col, R.string.settings_anim_speed, animLabel(a), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                animDialog(a);
            }
        });

        /* 从维护中心搬过来的：数据备份、本机崩溃、离线快照、偏好整理、界面适配、导出收藏。
           这几项都属于「数据与诊断」，放在设置里比埋在维护中心更好找。 */
        Pages.sectionTitle(a, p, col, L10n.tr(a, "数据、诊断与备份", "資料、診斷與備份", "Data, diagnostics & backup"));
        rowText(a, col, L10n.tr(a, "启动耗时", "啟動耗時", "Startup timing"),
                bootSub(a),
                new View.OnClickListener() {
                    @Override public void onClick(View v) { showBoot(a); }
                });
        rowText(a, col, L10n.tr(a, "本机备份与恢复", "本機備份與恢復", "Local backup & restore"),
                L10n.tr(a, "设置、收藏、合集、留言账本整包存成一个文件，换机再放回去",
                        "設定、收藏、合集、留言帳本整包存成一個檔案，換機再放回去",
                        "Pack settings, favourites, lists and the message ledger into one file"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        com.clearblue.furrygamehub.page.BackupActivity.open(a);
                    }
                });
        rowText(a, col, L10n.tr(a, "导出我的云端资料", "匯出我的雲端資料", "Export my cloud profile"),
                L10n.tr(a, "名片、称号、精选图索引与下载记录一份带走，随时可查",
                        "名片、稱號、精選圖索引與下載記錄一份帶走，隨時可查",
                        "Take a copy of your card, title, photo index and download records"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) { exportMyCloud(a); }
                });
        rowText(a, col, L10n.tr(a, "页面流畅度", "頁面流暢度", "Frame smoothness"),
                smoothSub(a),
                new View.OnClickListener() {
                    @Override public void onClick(View v) { showSmooth(a); }
                });
        rowText(a, col, L10n.tr(a, "换机迁移向导", "換機遷移嚮導", "Move to a new phone"),
                L10n.tr(a, "三步：旧机备份 → 传文件 → 新机恢复",
                        "三步：舊機備份 → 傳檔案 → 新機還原",
                        "Three steps: back up here, send the file, restore there"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) { migrateWizard(a); }
                });
        rowText(a, col, L10n.tr(a, "全量备份 / 恢复", "完整備份 / 還原", "Full backup / restore"),
                L10n.tr(a, "收藏、最近、下载记录、插件清单一起导出或读回",
                        "收藏、最近、下載記錄、外掛清單一起匯出或讀回",
                        "Export or restore favourites, recents, downloads and the plugin list"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        com.clearblue.furrygamehub.core.Maintenance.showBackup(a, p);
                    }
                });
        rowText(a, col, L10n.tr(a, "运行日志", "執行記錄", "Run log"),
                L10n.tr(a, "搜索运行日志、导出分享报告", "搜尋執行記錄、匯出分享報告",
                        "Search the run log and share a report"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        com.clearblue.furrygamehub.core.Maintenance.showLogs(a, p);
                    }
                });
        rowText(a, col, L10n.tr(a, "本机崩溃记录", "本機崩潰記錄", "Local crash records"),
                L10n.tr(a, "这台设备上的崩溃，可查看、复制、清空",
                        "這台裝置上的崩潰，可檢視、複製、清空",
                        "Crashes on this device: view, copy, clear"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        com.clearblue.furrygamehub.core.Maintenance.showCrashes(a, p);
                    }
                });
        rowText(a, col, L10n.tr(a, "离线快照", "離線快照", "Offline snapshots"),
                L10n.tr(a, "断网时还能打开的网页快照", "斷網時還能開啟的網頁快照",
                        "Web snapshots that still open without network"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        com.clearblue.furrygamehub.core.Maintenance.showSnapshots(a, p);
                    }
                });
        rowText(a, col, L10n.tr(a, "偏好数据整理", "偏好資料整理", "Tidy preferences"),
                L10n.tr(a, "清掉迁移后留下的旧键，腾出空间",
                        "清掉遷移後留下的舊鍵，騰出空間",
                        "Drop pre-migration keys that are no longer read"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        com.clearblue.furrygamehub.core.Maintenance.showTidyPrefs(a, p);
                    }
                });
        rowText(a, col, L10n.tr(a, "界面适配检查", "介面適配檢查", "Layout check"),
                L10n.tr(a, "大字体、横屏、按钮裁切风险",
                        "大字體、橫屏、按鈕裁切風險",
                        "Large font, landscape and button clipping risks"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        com.clearblue.furrygamehub.core.Maintenance.showLayoutAudit(a, p);
                    }
                });
        rowText(a, col, L10n.tr(a, "导出收藏", "匯出收藏", "Export favourites"),
                L10n.tr(a, "把内容收藏和网页收藏导出成文本",
                        "將內容收藏與網頁收藏匯出成文字",
                        "Export content and web favourites as text"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        com.clearblue.furrygamehub.core.Maintenance.exportFavourites(a, p);
                    }
                });

        Pages.sectionTitle(a, p, col, L10n.tr(a, "诊断与维护", "診斷與維護", "Diagnostics & maintenance"));
        rowText(a, col, L10n.tr(a, "软件自检", "軟體自檢", "Self-check"), L10n.tr(a, "插件、权限、安装包、日志", "外掛、權限、安裝包、記錄", "Plugins, permissions, packages, logs"), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PluginDoctor.showAll(a, p);
            }
        });
        rowText(a, col, L10n.tr(a, "存储占用", "儲存占用", "Storage usage"), L10n.tr(a, "安装包、日志、缓存、名片副本、审计、图片瘦身", "安裝包、記錄、快取、名片副本、審計、圖片瘦身", "Packages, logs, cache, card copies, audit, image slimming"), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showStorage(a);
            }
        });
        rowText(a, col, L10n.tr(a, "清理日常日志", "清理日常記錄", "Clear daily logs"), L10n.tr(a, "删除日志文件与目录", "刪除記錄檔案與目錄", "Delete log files and folders"), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int n = Storage.wipeLogs(a);
                Toast.makeText(a, n > 0 ? L10n.tr(a, "已清理 ", "已清理 ", "Cleared ") + n + L10n.tr(a, " 个日志文件，日志目录也已删除", " 個記錄檔案，記錄目錄也已刪除", " log files; log folder removed")
                        : L10n.tr(a, "没有可清理的日志，目录已删除", "沒有可清理的記錄，目錄已刪除", "No logs to clear; folder removed"), Toast.LENGTH_SHORT).show();
            }
        });
        rowText(a, col, L10n.tr(a, "清理缓存", "清理快取", "Clear cache"), L10n.tr(a, "删除预览图、临时安装包与缓存文件", "刪除預覽圖、暫存安裝包與快取檔案", "Delete previews, temporary packages and cache"), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                long n = wipeCache(a);
                Toast.makeText(a, n > 0 ? L10n.tr(a, "已清理 ", "已清理 ", "Cleared ") + (n / 1024) + L10n.tr(a, " KB 缓存", " KB 快取", " KB cache")
                        : L10n.tr(a, "没有可清理的缓存", "沒有可清理的快取", "No cache to clear"), Toast.LENGTH_SHORT).show();
            }
        });
        rowText(a, col, L10n.tr(a, "备份偏好设置", "備份偏好設定", "Back up preferences"),
                L10n.tr(a, "所有 fgh_* 偏好打包成 zip；满七天会自动备一份，留最近 4 份",
                        "所有 fgh_* 偏好打包成 zip；滿七天會自動備一份，留最近 4 份",
                        "Zips every fgh_* preference; one is taken automatically every seven days, keeping the last four"),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        try {
                            File out = com.clearblue.furrygamehub.core.BackupAll.exportPrefsOnly(a);
                            Toast.makeText(a, L10n.tr(a, "已备份到 ", "已備份到 ", "Backed up to ") + out.getAbsolutePath(),
                                    Toast.LENGTH_LONG).show();
                        } catch (Throwable t) {
                            Toast.makeText(a, L10n.tr(a, "备份失败：存储没权限或目录不可写",
                                    "備份失敗：儲存沒權限或目錄不可寫",
                                    "Backup failed: no storage permission or folder not writable"),
                                    Toast.LENGTH_LONG).show();
                        }
                    }
                });
        rowText(a, col, L10n.tr(a, "恢复偏好设置", "還原偏好設定", "Restore preferences"),
                L10n.tr(a, "从备份目录读回偏好；字号、主题会立刻生效",
                        "從備份目錄讀回偏好；字號、主題會立刻生效",
                        "Reads the preference backup back; text size and theme apply at once"),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        try {
                            int n = com.clearblue.furrygamehub.core.BackupAll.restorePrefsOnly(a);
                            Toast.makeText(a, L10n.tr(a, "已恢复 ", "已還原 ", "Restored ") + n
                                    + L10n.tr(a, " 项偏好，界面会重建一次", " 項偏好，介面會重建一次",
                                    " preferences; the screen will rebuild once"), Toast.LENGTH_LONG).show();
                            try { a.recreate(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageSettings"); }
                        } catch (Throwable t) {
                            Toast.makeText(a, L10n.tr(a, "恢复失败：备份目录里还没有偏好备份",
                                    "還原失敗：備份目錄裡還沒有偏好備份",
                                    "Restore failed: no preference backup in the folder"),
                                    Toast.LENGTH_LONG).show();
                        }
                    }
                });
        rowText(a, col, L10n.tr(a, "维护中心", "維護中心", "Maintenance"),
                L10n.tr(a, "搜索、最近使用、使用统计、网络诊断、任务队列、扫码",
                        "搜尋、最近使用、使用統計、網路診斷、任務佇列、掃碼",
                        "Search, recents, usage stats, network check, queue, QR scan"),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        Maintenance.showCenter(a, p);
                    }
                });
        row(a, col, R.string.settings_storage, storageLabel(a), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                askStorage(a);
            }
        });
        /* 版本检查放最下面：平时不必看，需要时往下翻一下就到 */
        updateRow(a, col, p);

        col.addView(rule(a));
        LinearLayout tip = Ui.col(a);
        tip.setPadding(Ui.dp(a, 2), Ui.dp(a, 14), Ui.dp(a, 2), Ui.dp(a, 14));
        tip.addView(Ui.tv(a, a.getString(R.string.settings_layout_desc), 12.5f, p.textSub));
        tip.addView(Ui.spacer(a, 6));
        tip.addView(Ui.tv(a, a.getString(R.string.settings_current) + " · "
                + a.getString(LayoutCfg.labelRes(cfg.mode)), 13, p.text, true));
        tip.addView(Ui.spacer(a, 8));
        tip.addView(Ui.tv(a, a.getString(R.string.settings_nav_side_hint), 12.5f, p.textSub));
        col.addView(tip);
        col.addView(rule(a));
        Fx.appearOnScroll(col, LocaleHelper.animFactor(a));
    }

    /** 设置页最下面一行的「检测更新」：点一下查最新（长按=预览更新弹窗）。 */
    /** 记住这次检查的结果，供「上次检查」那行显示。 */
    private void rememberCheck(Activity a, org.json.JSONObject latest) {
        try {
            android.content.SharedPreferences.Editor e = a.getSharedPreferences("fgh_state", Activity.MODE_PRIVATE).edit();
            e.putLong("upd_at", System.currentTimeMillis());
            if (latest == null) {
                e.putString("upd_name", "");
                e.putLong("upd_code", 0L);
            } else {
                e.putString("upd_name", latest.optString("name", ""));
                e.putLong("upd_code", latest.optLong("code", 0L));
            }
            e.apply();
            /* 不在点完立刻整页重建：那时更新弹窗可能正弹出来，一重建弹窗就没了。
               等一会儿，确认没有弹窗的时候再刷新这一行（有弹窗就这次不刷，下次进页面自己会对上）。 */
            try {
                new android.os.Handler(a.getMainLooper()).postDelayed(new Runnable() {
                    @Override public void run() {
                        try {
                            if (com.clearblue.furrygamehub.ui.Sheet.hasVisible(a)) return;
                            if (a.isFinishing()) return;
                            a.recreate();
                        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageSettings"); }
                    }
                }, 1200L);
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageSettings"); }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageSettings"); }
    }

    /** 上次检查更新的结果：时间、云端版本，查不到也留一条，免得「点了没反应」看不出所以然。 */
    private String updateSub(Activity a) {
        String base = L10n.tr(a, "当前 ", "目前 ", "Now ") + com.clearblue.furrygamehub.data.Updater.currentName(a);
        try {
            android.content.SharedPreferences sp = a.getSharedPreferences("fgh_state", Activity.MODE_PRIVATE);
            long at = sp.getLong("upd_at", 0L);
            if (at <= 0L) return base + L10n.tr(a, " · 点一下查最新", " · 點一下查最新", " · tap to check");
            String name = sp.getString("upd_name", "");
            long ms = sp.getLong("upd_at", 0L);
            String when = com.clearblue.furrygamehub.data.When.stamp(ms);
            if (name.length() == 0) {
                return base + " · " + L10n.tr(a, "上次检查 ", "上次檢查 ", "last checked ") + when
                        + L10n.tr(a, " · 没查通", " · 沒查通", " · could not reach");
            }
            return base + " · " + L10n.tr(a, "上次检查 ", "上次檢查 ", "last checked ") + when
                    + L10n.tr(a, " · 云端 ", " · 雲端 ", " · cloud ") + name
                    + "（" + sp.getLong("upd_code", 0L) + "）";
        } catch (Throwable t) {
            return base;
        }
    }

    private void updateRow(final Activity a, LinearLayout col, Palette p) {
        rowText(a, col, L10n.tr(a, "检测更新", "檢測更新", "Check for updates"),
                updateSub(a),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        Toast.makeText(a, L10n.tr(a, "正在检查…", "正在檢查…", "Checking…"),
                                Toast.LENGTH_SHORT).show();
                        com.clearblue.furrygamehub.data.Updater.check(a,
                                new com.clearblue.furrygamehub.data.Updater.Check() {
                            @Override public void done(final org.json.JSONObject latest, final String err) {
                                a.runOnUiThread(new Runnable() {
                                    @Override public void run() {
                                        if (latest == null) {
                                            rememberCheck(a, null);
                                            Toast.makeText(a, L10n.tr(a, "查不到，可能网络不通：",
                                                            "查不到，可能網路不通：", "Cannot reach: ") + err,
                                                    Toast.LENGTH_LONG).show();
                                        } else if (!com.clearblue.furrygamehub.data.Updater.isNewer(a, latest)) {
                                            rememberCheck(a, latest);
                                            Toast.makeText(a, L10n.tr(a, "已经是最新版本",
                                                            "已經是最新版本", "Already the latest"),
                                                    Toast.LENGTH_SHORT).show();
                                        } else {
                                            rememberCheck(a, latest);
                                            com.clearblue.furrygamehub.data.Updater.show(a, p, latest, true);
                                        }
                                    }
                                });
                            }
                        });
                    }
                }, new View.OnLongClickListener() {
                    /* 长按 = 预览更新弹窗：不看版本新旧，直接把弹窗画出来验界面。 */
                    @Override public boolean onLongClick(View v) {
                        com.clearblue.furrygamehub.data.Updater.check(a,
                                new com.clearblue.furrygamehub.data.Updater.Check() {
                            @Override public void done(final org.json.JSONObject latest, final String err) {
                                a.runOnUiThread(new Runnable() {
                                    @Override public void run() {
                                        if (latest == null) {
                                            Toast.makeText(a, L10n.tr(a, "查不到，可能网络不通：",
                                                            "查不到，可能網路不通：", "Cannot reach: ") + err,
                                                    Toast.LENGTH_LONG).show();
                                        } else {
                                            com.clearblue.furrygamehub.data.Updater.show(a, p, latest, true);
                                        }
                                    }
                                });
                            }
                        });
                        return true;
                    }
                });
        tidyDashes(a, col);
    }

    /**
     * 薄荷风格的虚线整理：只画在「两个设置项之间」。
     * 原来每行后面都挂一条，于是分组标题前、整页最底下都留着一根悬空的虚线，
     * 一页四五个分组就会看到七八根位置不对的线。这里先全拆掉，再在相邻两行之间补一条，
     * 左右各收 2dp 跟文字左边缘对齐，避免线比文字更宽、看起来往右歪。
     */
    private void tidyDashes(Activity a, LinearLayout col) {
        if (GlassStyle.on(a) || SpringStyle.on(a)) return;
        java.util.List<View> dashes = new ArrayList<View>();
        for (int i = 0; i < col.getChildCount(); i++) {
            View c = col.getChildAt(i);
            if ("fg_dash".equals(c.getTag())) dashes.add(c);
        }
        for (View d : dashes) col.removeView(d);
        /* 重新插：从后往前插，避免下标被自己改乱 */
        for (int i = col.getChildCount() - 1; i > 0; i--) {
            View cur = col.getChildAt(i);
            if (!"fg_row".equals(cur.getTag())) continue;
            View prev = col.getChildAt(i - 1);
            if (prev != null && "fg_row".equals(prev.getTag())) {
                View line = rule(a);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(a, 1)));
                lp.leftMargin = Ui.dp(a, 2);
                lp.rightMargin = Ui.dp(a, 2);
                line.setLayoutParams(lp);
                col.addView(line, i);
            }
        }
    }

    /** 液态玻璃专属三档画质：只改玻璃材质采样，不影响薄荷。 */
    private void qualityDialog(final Activity a) {
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, L10n.tr(a, "液态玻璃画质", "液態玻璃畫質", "Liquid glass quality")));
        body.addView(Sheet.note(a, p, L10n.tr(a, "只影响液态玻璃；薄荷模式不显示此档位。", "只影響液態玻璃；薄荷模式不顯示此檔位。", "Only affects liquid glass; hidden in mint mode.")));
        String[] names = GlassQuality.labels(a);
        String[] desc = GlassQuality.details(a);
        final int[] values = {GlassQuality.SMOOTH, GlassQuality.STANDARD,
                GlassQuality.ULTRA, GlassQuality.EXPERIMENTAL};
        final Dialog[] holder = new Dialog[1];
        for (int i = 0; i < values.length; i++) {
            final int v = values[i];
            LinearLayout r = Sheet.row(a, p, names[i], desc[i],
                    v == GlassQuality.get(a) ? p.primary : p.text);
            r.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View view) {
                    GlassQuality.set(a, v);
                    if (holder[0] != null) holder[0].dismiss();
                    try { a.recreate(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageSettings"); }
                }
            });
            body.addView(r);
        }
        holder[0] = Sheet.show(a, p, body);
    }

    /** 设置里的公告入口：直接复用首次启动的同一个 UpdateNotice 组件。 */
    /** 给个人页用的公开入口：公告只看不改设置，自己取一份配色就行。 */
    public static void showAnnouncementPublic(final Activity a) {
        UpdateNotice.show(a, Palette.of(a), null);
    }

    /**
     * 设置项：纯文字一行，不给白底；按下时才浮出一层浅色，松手即消失；
     * 项与项之间用一道虚线隔开。
     */
    private void rowText(Activity a, LinearLayout col, CharSequence titleText, CharSequence value,
                         View.OnClickListener l) {
        rowText(a, col, titleText, value, l, null);
    }

    private void rowText(Activity a, LinearLayout col, CharSequence titleText, CharSequence value,
                         View.OnClickListener l, View.OnLongClickListener longL) {
        boolean glass = GlassStyle.on(a);
        boolean spring = SpringStyle.on(a);
        LinearLayout r = Ui.row(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(Ui.dp(a, spring ? 8 : glass ? 13 : 2), Ui.dp(a, spring ? 15 : glass ? 12 : 13),
                Ui.dp(a, spring ? 8 : glass ? 13 : 2), Ui.dp(a, spring ? 15 : glass ? 12 : 13));
        TextView title = Ui.tv(a, titleText, spring ? 14.5f : 15,
                spring ? SpringStyle.ink(a) : p.text, true);
        if (spring) title.setTypeface(SpringStyle.typeface(a, true));
        /* 小屏上标题宁可省略尾巴，也不能被右侧长值挤成竖排 */
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        r.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (value != null && value.length() > 0) {
            TextView v = Ui.tv(a, value, spring ? 11 : 12.5f,
                    spring ? SpringStyle.subInk(a) : p.textSub);
            if (spring) v.setTypeface(SpringStyle.typeface(a, false));
            /* 设置值单独一行、不换行：放不下就左右滑，别把字号挤小或截成省略号 */
            v.setSingleLine(true);
            v.setEllipsize(null);
            v.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
            v.setPadding(Ui.dp(a, 12), 0, 0, 0);
            android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(a);
            hs.setHorizontalScrollBarEnabled(false);
            hs.setFillViewport(true);
            hs.setOverScrollMode(View.OVER_SCROLL_NEVER);
            hs.addView(v, new android.widget.FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            r.addView(hs, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        if (glass) {
            r.setBackground(GlassStyle.row(a, p.primary));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = Ui.dp(a, 6);
            r.setLayoutParams(lp);
        } else if (spring) {
            r.setBackground(null);
        } else {
            r.setBackground(Ui.pressTint(a, 10f, Ui.tint(a, p.dark ? 0x22FFFFFF : 0x1F16B98C)));
        }
        r.setClickable(true);
        r.setFocusable(true);
        r.setOnClickListener(l);
        if (longL != null) r.setOnLongClickListener(longL);
        Ui.glassPress(a, r);
        col.addView(r);
        if (spring) addInkRule(a, col);
    }

    private void addInkRule(Activity a, LinearLayout col) {
        View line = new View(a);
        line.setBackgroundColor(SpringStyle.divider(a));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, SpringStyle.dp(a, 0.8f));
        lp.leftMargin = SpringStyle.dp(a, 8);
        col.addView(line, lp);
    }

    private void row(Activity a, LinearLayout col, int titleRes, CharSequence value, View.OnClickListener l) {
        row(a, col, a.getString(titleRes), value, l);
    }

    /** 标题直接给文字的重载：涨落/密度这种没必要占一条资源。 */
    private void row(Activity a, LinearLayout col, CharSequence titleText, CharSequence value,
                     View.OnClickListener l) {
        boolean glass = GlassStyle.on(a);
        boolean spring = SpringStyle.on(a);
        LinearLayout r = Ui.row(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(Ui.dp(a, spring ? 8 : glass ? 13 : 2), Ui.dp(a, spring ? 15 : glass ? 12 : 13),
                Ui.dp(a, spring ? 8 : glass ? 13 : 2), Ui.dp(a, spring ? 15 : glass ? 12 : 13));

        TextView title = Ui.tv(a, titleText, spring ? 14.5f : 15,
                spring ? SpringStyle.ink(a) : p.text, true);
        if (spring) title.setTypeface(SpringStyle.typeface(a, true));
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        r.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (value != null && value.length() > 0) {
            TextView v = Ui.tv(a, value, spring ? 11 : 12.5f,
                    spring ? SpringStyle.subInk(a) : p.textSub);
            if (spring) v.setTypeface(SpringStyle.typeface(a, false));
            /* 设置值单独一行、不换行：放不下就左右滑，别把字号挤小或截成省略号 */
            v.setSingleLine(true);
            v.setEllipsize(null);
            v.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
            v.setPadding(Ui.dp(a, 12), 0, 0, 0);
            android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(a);
            hs.setHorizontalScrollBarEnabled(false);
            hs.setFillViewport(true);
            hs.setOverScrollMode(View.OVER_SCROLL_NEVER);
            hs.addView(v, new android.widget.FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            r.addView(hs, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }

        if (glass) {
            /* iOS 分组列表：每一项是一块薄玻璃，项与项之间用留白分开。 */
            r.setBackground(GlassStyle.row(a, p.primary));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = Ui.dp(a, 6);
            r.setLayoutParams(lp);
        } else if (spring) {
            r.setBackground(null);
        } else {
            /* 按压底色：按住才浮出一层浅色，松开立刻消失，不扩散成大圆 */
            r.setBackground(Ui.pressTint(a, 10f, Ui.tint(a, p.dark ? 0x22FFFFFF : 0x1F16B98C)));
        }
        r.setClickable(true);
        r.setFocusable(true);
        r.setOnClickListener(l);
        Ui.glassPress(a, r);
        r.setTag("fg_row");
        col.addView(r);
        if (spring) addInkRule(a, col);

        if (!glass) {
            View dash = rule(a);
            dash.setTag("fg_dash");
            col.addView(dash);
        }
    }

    /** 虚线分隔：设置项之间的那道线。 */
    private View rule(Activity a) {
        Deco.DashLine line = new Deco.DashLine(a, p.divider, 1f);
        /* 虚线 View 自身没有内容，必须给高度，否则在竖排里会塌成 0 */
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(a, 1)));
        lp.topMargin = Ui.dp(a, 2);
        lp.bottomMargin = Ui.dp(a, 2);
        line.setLayoutParams(lp);
        return line;
    }

    /** 存储状态：已写进外部存储的 FurryGameHub 主目录，还是退回了应用自己的目录。 */
    private void showStorage(final Activity a) {
        if (!Sheet.canShow(a)) return;
        /* 递归统计公共目录、外部私有目录、内部私有目录和缓存，文件多时能在 UI 线程卡十几秒。
           这里先弹一个“正在统计”的轻量弹层，把扫描放到后台线程。 */
        LinearLayout loadingBody = Sheet.body(a, p);
        loadingBody.addView(Sheet.title(a, p, L10n.tr(a, "存储占用", "儲存占用", "Storage usage")));
        loadingBody.addView(Spin.row(a, p, L10n.tr(a, "正在统计安装包、日志、缓存、个人资料图片…",
                        "正在統計安裝包、記錄、快取、個人資料圖片…",
                        "Counting packages, logs, cache and profile images…"),
                13, Spin.colorOf(a, p)));
        loadingBody.addView(Sheet.note(a, p,
                L10n.tr(a, "目录里文件多时会慢一点，转圈在动就说明没卡住。",
                        "目錄裡檔案多時會慢一點，轉圈在動就說明沒卡住。",
                        "Busy folders take a moment; as long as the ring keeps turning it is not stuck.")));
        final Dialog[] loading = new Dialog[1];
        loading[0] = Sheet.show(a, p, loadingBody);

        new Thread(new Runnable() {
            @Override public void run() {
                long apkBytes = 0, privateBytes = 0, logBytes = 0, cacheBytes = 0;
                int apkCount = 0, privateCount = 0;
                try {
                    apkBytes = Storage.packageSize(a);
                    apkCount = Storage.packageCount(a);
                    privateBytes = Storage.privatePackageSize(a);
                    privateCount = Storage.privatePackageCount(a);
                    logBytes = dirSize(Storage.logDir(a));
                    cacheBytes = dirSize(a.getCacheDir());
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageSettings"); }
                final long fb = apkBytes, fpb = privateBytes, flb = logBytes, fcb = cacheBytes;
                final int fac = apkCount, fpc = privateCount;
                a.runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (loading[0] != null && loading[0].isShowing()) {
                            try { loading[0].dismiss(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageSettings"); }
                        }
                        if (a.isFinishing()) return;
                        showStorageValues(a, fb, fac, fpb, fpc, flb, fcb);
                    }
                });
            }
        }, "fgh-storage-size").start();
    }

    /** 存储占用主面板：只接收后台算好的数值，不在 UI 线程再扫一次目录。 */
    /** 备份目录里多少个备份文件、一共多大（偏好备份与全量备份都算）。 */
    private int backupCount(Activity a) {
        File dir = new File(Storage.root(a), "备份");
        File[] fs = dir.listFiles();
        if (fs == null) return 0;
        int n = 0;
        for (File f : fs) {
            if (f.isFile()) n++;
            else if (f.isDirectory()) {
                File[] sub = f.listFiles();
                if (sub != null) n += sub.length;
            }
        }
        return n;
    }

    private long backupBytes(Activity a) {
        return dirSize(new File(Storage.root(a), "备份"));
    }

    /** 把一个 View 子树里所有文字拼起来，给设置项搜索用。 */
    private static String collectText(View v) {
        StringBuilder b = new StringBuilder();
        if (v instanceof TextView) {
            CharSequence t = ((TextView) v).getText();
            if (t != null) b.append(t).append(' ');
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) b.append(collectText(g.getChildAt(i)));
        }
        return b.toString();
    }

    private void showStorageValues(final Activity a, long apkBytes, int apkCount,
                                   long privateBytes, int privateCount,
                                   long logBytes, long cacheBytes) {
        long profileBytes = dirSize(new File(a.getFilesDir(), "profile"));
        int photoCount = 0;
        try {
            File[] ph = new File(a.getFilesDir(), "profile/photos").listFiles();
            if (ph != null) for (File k : ph) if (k.isFile()) photoCount++;
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageSettings"); }
        long wallBytes = 0;
        try {
            File wf = com.clearblue.furrygamehub.wallpaper.WallpaperStore.customFile(a);
            if (wf != null && wf.isFile()) wallBytes = wf.length();
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageSettings"); }
        /* 名片离线副本：断网还能看名片的代价，占用很小，但要让人看得见、能清 */
        long cardBytes = dirSize(new File(a.getFilesDir(), "cardcache"));
        int cardCount = com.clearblue.furrygamehub.data.CardCache.count(a);
        int ucCount = com.clearblue.furrygamehub.data.CloudCard.userCacheCount(a);
        long ucBytes = com.clearblue.furrygamehub.data.CloudCard.userCacheBytes(a);
        Runtime rt = Runtime.getRuntime();
        long ramUsed = rt.totalMemory() - rt.freeMemory();
        long ramMax = rt.maxMemory();
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, L10n.tr(a, "存储占用", "儲存占用", "Storage usage")));
        body.addView(Sheet.note(a, p,
                L10n.tr(a, "插件安装包：", "外掛安裝包：", "Plugin packages: ") + apkCount + L10n.tr(a, " 个 · ", " 個 · ", " · ") + Downloads.mb(apkBytes)
                        + "\n" + L10n.tr(a, "其中私有目录：", "其中私有目錄：", "Private directory: ") + privateCount
                        + L10n.tr(a, " 个 · ", " 個 · ", " · ") + Downloads.mb(privateBytes)
                        + "\n" + L10n.tr(a, "日志与崩溃记录：", "記錄與崩潰記錄：", "Logs & crash records: ") + Downloads.mb(logBytes)
                        + "\n" + L10n.tr(a, "应用缓存：", "應用快取：", "App cache: ") + Downloads.mb(cacheBytes)
                        + "\n" + L10n.tr(a, "个人资料图片（头像、背景图、精选图、竖版大图）：",
                                "個人資料圖片（頭像、背景圖、精選圖、直式大圖）：",
                                "Profile images (avatar, cover, highlights, big shots): ")
                        + Downloads.mb(profileBytes) + L10n.tr(a, " · ", " · ", " · ") + photoCount
                        + L10n.tr(a, " 张精选", " 張精選", " highlights")
                        + "\n" + L10n.tr(a, "壁纸：", "壁紙：", "Wallpaper: ") + Downloads.mb(wallBytes)
                        + "\n" + L10n.tr(a, "本机用户名单快照：", "本機使用者名單快照：", "Local user list snapshot: ")
                        + ucCount + L10n.tr(a, " 位 · ", " 位 · ", " entries · ") + Downloads.mb(ucBytes)
                        + "\n" + L10n.tr(a, "名片离线副本：", "名片離線副本：", "Card offline copies: ")
                        + cardCount + L10n.tr(a, " 张 · ", " 張 · ", " · ") + Downloads.mb(cardBytes)
                        + "\n" + L10n.tr(a, "操作审计（本机）：", "操作審計（本機）：", "Audit log (this phone): ")
                        + com.clearblue.furrygamehub.data.Audit.recent(a, 300).length()
                        + L10n.tr(a, " 条 · 管理层可导出或清空", " 條 · 管理層可匯出或清空", " entries · export or clear in Management")
                        + "\n" + L10n.tr(a, "偏好备份：", "偏好備份：", "Preference backups: ")
                        + backupCount(a) + L10n.tr(a, " 份 · ", " 份 · ", " files · ") + Downloads.mb(backupBytes(a))
                        + "\n" + L10n.tr(a, "本机个人信息加密：", "本機個人資訊加密：", "Local personal data encryption: ")
                        + L10n.tr(a, "名单快照 / 自己的名片 / 名片副本 / 待发草稿 · AES-256-GCM 密文存放，密钥在系统 Keystore",
                                "名單快照 / 自己的名片 / 名片副本 / 待發草稿 · AES-256-GCM 密文存放，金鑰在系統 Keystore",
                                "List snapshot / own card / card copies / drafts · stored as AES-256-GCM ciphertext, key held in the system Keystore")
                        + "\n" + L10n.tr(a, "运行内存：", "執行記憶體：", "RAM in use: ")
                        + (ramUsed / 1048576) + " MB / " + (ramMax / 1048576)
                        + L10n.tr(a, " MB（本进程上限，不是整机）", " MB（本程序上限，不是整機）", " MB (this process cap, not the whole device)")
                        + "\n\n" + L10n.tr(a,
                        "私有目录是系统文件管理器看不到的那部分。下载、插件更新或切换存储目录后，旧 APK 和 .part 可能同时留在多个位置；下面可以按范围清理。",
                        "私有目錄是系統檔案管理員看不到的那部分。下載、外掛更新或切換儲存目錄後，舊 APK 和 .part 可能同時留在多個位置；下面可以按範圍清理。",
                        "The private directory is not visible in the system file manager. After downloads, plugin updates or storage-root changes, old APKs and .part files may remain in several places; clean by scope below.")));

        LinearLayout cleanApk = Sheet.row(a, p, L10n.tr(a, "清理下载残留（.part / .prev）", "清理下載殘留（.part / .prev）", "Clean download leftovers (.part / .prev)"), L10n.tr(a, "保留已经下完的 APK", "保留已經下完的 APK", "Keep completed APKs"), p.text);
        cleanApk.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                final long[] out = new long[]{0};
                runStorageTask(a, L10n.tr(a, "正在清理下载残留…", "正在清理下載殘留…", "Cleaning download leftovers…"),
                        out, new Runnable() {
                            @Override public void run() { out[0] = Storage.wipePackageLeftovers(a); }
                        }, new Runnable() {
                            @Override public void run() {
                                Toast.makeText(a, out[0] > 0
                                        ? L10n.tr(a, "已释放 ", "已釋放 ", "Released ") + Downloads.mb(out[0])
                                        : L10n.tr(a, "没有下载残留", "沒有下載殘留", "No download leftovers"), Toast.LENGTH_SHORT).show();
                            }
                        });
            }
        });
        body.addView(cleanApk);

        LinearLayout cleanUsers = Sheet.row(a, p,
                L10n.tr(a, "清理本机用户名单快照", "清理本機使用者名單快照", "Clear local user list snapshot"),
                L10n.tr(a, "当前 ", "目前 ", "Now ") + com.clearblue.furrygamehub.data.CloudCard.userCacheCount(a)
                        + L10n.tr(a, " 位 · 清掉后断网就没有名单，回到用户页会重新从云端读",
                        " 位 · 清掉後斷網就沒有名單，回到使用者頁會重新從雲端讀",
                        " entries · without it, offline shows no list; reopening reads the cloud again"), p.text);
        cleanUsers.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                com.clearblue.furrygamehub.data.CloudCard.clearUserCache(a);
                Toast.makeText(a, L10n.tr(a, "已清掉本机名单快照，回到用户页会重新从云端读",
                                "已清掉本機名單快照，回到使用者頁會重新從雲端讀",
                                "Local snapshot cleared; reopening the users page reads the cloud again"),
                        Toast.LENGTH_SHORT).show();
                try { a.recreate(); } catch (Throwable ignored) {
                    com.clearblue.furrygamehub.core.Err.silent(ignored, "PageSettings");
                }
            }
        });
        body.addView(cleanUsers);

        LinearLayout cleanCard = Sheet.row(a, p, L10n.tr(a, "清理名片离线副本", "清理名片離線副本", "Clear offline card copies"),
                L10n.tr(a, "当前 ", "目前 ", "Now ") + com.clearblue.furrygamehub.data.CardCache.count(a)
                        + L10n.tr(a, " 张 · 清掉后断网就看不了别人的名片", " 張 · 清掉後斷網就看不了別人的名片",
                        " copies · offline cards stop opening once cleared"), p.text);
        cleanCard.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                final long[] out = new long[]{0};
                runStorageTask(a, L10n.tr(a, "正在清理名片副本…", "正在清理名片離線副本…", "Clearing offline cards…"),
                        out, new Runnable() {
                            @Override public void run() {
                                out[0] = dirSize(new File(a.getFilesDir(), "cardcache"));
                                com.clearblue.furrygamehub.data.CardCache.clear(a);
                            }
                        }, new Runnable() {
                            @Override public void run() {
                                Toast.makeText(a, out[0] > 0
                                        ? L10n.tr(a, "已清掉名片副本，释放 ", "已清掉名片副本，釋放 ", "Cleared offline cards, freed ")
                                        + Downloads.mb(out[0])
                                        : L10n.tr(a, "本来就没有名片副本", "本來就沒有名片副本", "No offline copies to clear"),
                                        Toast.LENGTH_SHORT).show();
                            }
                        });
            }
        });
        body.addView(cleanCard);

        /* 图片瘦身：头像/背景图/精选图存久了会到几 MB，压一下不影响看，上传和渲染都轻松 */
        LinearLayout slim = Sheet.row(a, p, L10n.tr(a, "图片瘦身（长边 1600）", "圖片瘦身（長邊 1600）", "Slim images (long side 1600)"),
                L10n.tr(a, "只压超过 300KB 的，压完更小才替换", "只壓超過 300KB 的，壓完更小才替換",
                        "Only files over 300KB, replaced only when smaller"), p.text);
        slim.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                LinearLayout body = Sheet.body(a, p);
                body.addView(Sheet.title(a, p, L10n.tr(a, "图片瘦身", "圖片瘦身", "Slim images")));
                body.addView(Sheet.note(a, p, L10n.tr(a,
                        "会把头像、背景图、精选图里超过 300KB 的缩到长边 1600 并重新压缩；PNG 还是 PNG（透明底不丢），JPEG 还是 JPEG。压完比原来大就放弃这一张。",
                        "會把頭像、背景圖、精選圖裡超過 300KB 的縮到長邊 1600 並重新壓縮；PNG 還是 PNG（透明底不丟），JPEG 還是 JPEG。壓完比原來大就放棄這一張。",
                        "Avatar, cover and highlights over 300KB are scaled to 1600 on the long side and re-compressed; PNG stays PNG (transparency kept), JPEG stays JPEG, and any file that grows is left alone.")));
                LinearLayout yes = Sheet.row(a, p, L10n.tr(a, "开始瘦身", "開始瘦身", "Slim now"), null, p.primary);
                yes.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        Sheet.dismissTop(a);
                        final long[] out = new long[]{0};
                        runStorageTask(a, L10n.tr(a, "正在压图，图片多会慢一点…", "正在壓圖，圖片多會慢一點…",
                                "Compressing images, may take a moment…"), out, new Runnable() {
                            @Override public void run() {
                                long[] r = com.clearblue.furrygamehub.data.ImageSlim.slim(a);
                                out[0] = r[1];
                            }
                        }, new Runnable() {
                            @Override public void run() {
                                Toast.makeText(a, out[0] > 0
                                        ? L10n.tr(a, "已省下 ", "已省下 ", "Saved ") + Downloads.mb(out[0])
                                        : L10n.tr(a, "没有需要瘦身的图片", "沒有需要瘦身的圖片", "Nothing needed slimming"),
                                        Toast.LENGTH_SHORT).show();
                            }
                        });
                    }
                });
                body.addView(yes);
                LinearLayout no = Sheet.row(a, p, L10n.tr(a, "取消", "取消", "Cancel"), null, p.textSub);
                no.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { Sheet.dismissTop(a); }
                });
                body.addView(no);
                Sheet.show(a, p, body);
            }
        });
        body.addView(slim);

        LinearLayout cleanPrivate = Sheet.row(a, p, L10n.tr(a, "清理私有目录安装包", "清理私有目錄安裝包", "Clean private packages"), L10n.tr(a, "当前 " , "目前 ", "Now ") + Downloads.mb(privateBytes), p.text);
        cleanPrivate.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (Downloads.hasRunning()) {
                    Toast.makeText(a, L10n.tr(a, "请先暂停正在进行的下载", "請先暫停正在進行的下載", "Pause active downloads first"), Toast.LENGTH_SHORT).show();
                    return;
                }
                confirmCleanPrivate(a, privateBytes, privateCount);
            }
        });
        body.addView(cleanPrivate);

        LinearLayout cleanLogs = Sheet.row(a, p, L10n.tr(a, "清理日志与崩溃记录", "清理記錄與崩潰記錄", "Clear logs and crash records"), null, p.text);
        cleanLogs.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                final long[] out = new long[]{0};
                runStorageTask(a, L10n.tr(a, "正在清理日志…", "正在清理記錄…", "Clearing logs…"),
                        out, new Runnable() {
                            @Override public void run() { out[0] = Storage.wipeLogs(a); }
                        }, new Runnable() {
                            @Override public void run() {
                                Toast.makeText(a, L10n.tr(a, "已清理日志", "已清理記錄", "Logs cleared"), Toast.LENGTH_SHORT).show();
                            }
                        });
            }
        });
        body.addView(cleanLogs);

        LinearLayout cleanCards = Sheet.row(a, p,
                L10n.tr(a, "清空名片离线副本", "清空名片離線副本", "Clear card offline copies"),
                L10n.tr(a, "当前 ", "目前 ", "Now ") + cardCount + L10n.tr(a, " 张；清掉后断网就看不了旧名片",
                        " 張；清掉後斷網就看不了舊名片", " · offline cards will need network"), p.text);
        cleanCards.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                com.clearblue.furrygamehub.data.CardCache.clear(a);
                Toast.makeText(a, L10n.tr(a, "名片离线副本已清空", "名片離線副本已清空", "Card offline copies cleared"),
                        Toast.LENGTH_SHORT).show();
            }
        });
        body.addView(cleanCards);

        LinearLayout cleanCache = Sheet.row(a, p, L10n.tr(a, "清理应用缓存", "清理應用快取", "Clear app cache"), null, p.text);
        cleanCache.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                final long[] out = new long[]{0};
                runStorageTask(a, L10n.tr(a, "正在清理缓存…", "正在清理快取…", "Clearing cache…"),
                        out, new Runnable() {
                            @Override public void run() { out[0] = wipeCache(a); }
                        }, new Runnable() {
                            @Override public void run() {
                                Toast.makeText(a, L10n.tr(a, "已释放 ", "已釋放 ", "Released ") + Downloads.mb(out[0]), Toast.LENGTH_SHORT).show();
                            }
                        });
            }
        });
        body.addView(cleanCache);

        final Dialog[] holder = new Dialog[1];
        LinearLayout close = Sheet.row(a, p, L10n.tr(a, "关闭", "關閉", "Close"), null, p.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (holder[0] != null) holder[0].dismiss(); }
        });
        body.addView(close);
        holder[0] = Sheet.show(a, p, body);
    }

    /**
     * 清理类操作统一进后台：先显示轻量进度弹层，完成后回 UI 线程关掉并提示。
     * 这样删除成百上千个文件时不会再让主线程无响应。
     */
    private void runStorageTask(final Activity a, String title, final long[] out,
                                final Runnable work, final Runnable after) {
        if (!Sheet.canShow(a)) return;
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, L10n.tr(a, "请稍候", "請稍候", "Please wait")));
        body.addView(Spin.row(a, p, title, 13, Spin.colorOf(a, p)));
        final Dialog[] hold = new Dialog[1];
        hold[0] = Sheet.show(a, p, body);
        new Thread(new Runnable() {
            @Override public void run() {
                try { work.run(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageSettings"); }
                a.runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (hold[0] != null && hold[0].isShowing()) {
                            try { hold[0].dismiss(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageSettings"); }
                        }
                        if (!a.isFinishing() && after != null) after.run();
                    }
                });
            }
        }, "fgh-storage-task").start();
    }

    /** 二次确认后清理私有目录安装包；会同时把下载中心里已失效的任务标成失败。 */
    private void confirmCleanPrivate(final Activity a, long bytes, int count) {
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, L10n.tr(a, "清理私有目录安装包", "清理私有目錄安裝包", "Clean private packages")));
        body.addView(Sheet.note(a, p,
                L10n.tr(a, "将删除 ", "將刪除 ", "Will delete ") + count + L10n.tr(a, " 个文件，约 ", " 個檔案，約 ", " files, about ") + Downloads.mb(bytes)
                        + "\n" + L10n.tr(a,
                        "公共目录里的副本不会被动；已经装好的插件不受影响，只是下载中心里待安装的任务需要重新下载。",
                        "公共目錄裡的副本不會被動；已經裝好的外掛不受影響，只是下載中心裡待安裝的任務需要重新下載。",
                        "Copies in the public directory are not touched; installed plugins keep working, but pending install tasks in Downloads must be downloaded again.")));
        final Dialog[] hold = new Dialog[1];
        LinearLayout ok = Sheet.row(a, p, L10n.tr(a, "确认清理", "確認清理", "Confirm cleanup"), null, p.primary);
        ok.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (hold[0] != null) hold[0].dismiss();
                final long[] out = new long[]{0};
                runStorageTask(a, L10n.tr(a, "正在清理私有目录安装包…", "正在清理私有目錄安裝包…", "Cleaning private packages…"),
                        out, new Runnable() {
                            @Override public void run() {
                                out[0] = Storage.wipePrivatePackages(a);
                                Downloads.reconcileAfterCleanup(a);
                            }
                        }, new Runnable() {
                            @Override public void run() {
                                Toast.makeText(a, L10n.tr(a, "已释放 ", "已釋放 ", "Released ") + Downloads.mb(out[0]), Toast.LENGTH_SHORT).show();
                            }
                        });
            }
        });
        body.addView(ok);
        LinearLayout cancel = Sheet.row(a, p, L10n.tr(a, "取消", "取消", "Cancel"), null, p.textSub);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (hold[0] != null) hold[0].dismiss(); }
        });
        body.addView(cancel);
        hold[0] = Sheet.show(a, p, body);
    }

    private long dirSize(File f) {
        if (f == null || !f.exists()) return 0;
        if (f.isFile()) return f.length();
        File[] fs = f.listFiles();
        long n = 0;
        if (fs != null) for (File k : fs) n += dirSize(k);
        return n;
    }

    private String storageLabel(Activity a) {
        return a.getString(Storage.usesPublicRoot(a)
                ? R.string.settings_storage_public
                : R.string.settings_storage_private);
    }

    /** 点存储权限：能授权就引导授权（新系统跳「所有文件访问」，旧系统申请读写权限），否则复制路径。 */
    /** 清掉 cacheDir 下的所有东西，返回释放的字节数。 */
    private long wipeCache(Activity a) {
        long[] total = new long[]{0};
        deleteTree(a.getCacheDir(), total);
        try {
            File ext = a.getExternalCacheDir();
            if (ext != null) deleteTree(ext, total);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageSettings"); }
        return total[0];
    }

    private void deleteTree(File f, long[] total) {
        if (f == null) return;
        if (f.isDirectory()) {
            File[] kids = f.listFiles();
            if (kids != null) for (File k : kids) deleteTree(k, total);
        } else {
            total[0] += Math.max(0, f.length());
            f.delete();
        }
    }

    private void askStorage(Activity a) {
        if (Storage.usesPublicRoot(a)) {
            copyPath(a, Storage.appDir(a).getAbsolutePath());
            return;
        }
        if (Build.VERSION.SDK_INT >= 30) {
            if (openAllFiles(a)) return;
        } else if (Build.VERSION.SDK_INT >= 23
                && a.checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != PackageManager.PERMISSION_GRANTED) {
            a.requestPermissions(new String[]{android.Manifest.permission.WRITE_EXTERNAL_STORAGE}, REQ_STORAGE);
            return;
        }
        Toast.makeText(a, a.getString(R.string.settings_storage_manual), Toast.LENGTH_LONG).show();
        copyPath(a, Storage.appDir(a).getAbsolutePath());
    }

    private boolean openAllFiles(Activity a) {
        try {
            Intent i = new Intent("android.settings.MANAGE_APP_ALL_FILES_ACCESS_PERMISSION");
            i.setData(Uri.parse("package:" + a.getPackageName()));
            a.startActivity(i);
            return true;
        } catch (Throwable t) {
            try {
                a.startActivity(new Intent("android.settings.MANAGE_ALL_FILES_ACCESS_PERMISSION"));
                return true;
            } catch (Throwable t2) {
                return false;
            }
        }
    }

    private void copyPath(Activity a, String path) {
        try {
            ClipboardManager cm = (ClipboardManager) a.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("path", path));
            Toast.makeText(a, a.getString(R.string.settings_log_dir_copied), Toast.LENGTH_SHORT).show();
        } catch (Throwable t) {
            /* 复制失败不影响其它设置 */
        }
    }

    /** 导航栏位置：侧边导航靠左还是靠右（竖屏手机的底部导航条不受影响）。 */
    private void navSideDialog(Activity a) {
        String[] labels = {a.getString(R.string.nav_side_right), a.getString(R.string.nav_side_left)};
        String[] values = {LocaleHelper.SIDE_RIGHT, LocaleHelper.SIDE_LEFT};
        choose(a, R.string.settings_nav_side, labels, values, LocaleHelper.navSideIndex(a), new Apply() {
            @Override
            public void apply(Activity act, String value) {
                LocaleHelper.setNavSide(act, value);
            }
        });
    }

    private String navSideLabel(Activity a) {
        return a.getString(LocaleHelper.navSideIsRight(a)
                ? R.string.nav_side_right : R.string.nav_side_left);
    }

    private String langLabel(Activity a) {
        int i = LocaleHelper.langIndex(a);
        if (i == 1) return a.getString(R.string.lang_zh_tw);
        if (i == 2) return a.getString(R.string.lang_en);
        return a.getString(R.string.lang_zh_cn);
    }

    /** 设置页里的撤回：跟个人页那个是同一套逻辑，先确认再发空消息。 */
    private void withdraw(final Activity a) {
        LinearLayout body = Ui.col(a);
        body.setPadding(Ui.dp(a, 18), Ui.dp(a, 16), Ui.dp(a, 18), Ui.dp(a, 14));
        body.addView(Sheet.title(a, p, L10n.tr(a, "撤回我公开的内容", "撤回我公開的內容",
                "Withdraw public data")));
        body.addView(Sheet.note(a, p, L10n.tr(a,
                "会把云端的名片、用户目录、统计三条消息写成空，并清掉自己发过的崩溃记录。"
                        + "GitHub 仓库里已经提交过的旧文件只能被空内容覆盖，历史抹不掉。",
                "會把雲端的名片、使用者目錄、統計三條訊息寫成空，並清掉自己發過的崩潰記錄。"
                        + "GitHub 倉庫裡已經提交過的舊檔案只能被空內容覆蓋，歷史抹不掉。",
                "Card, directory entry and stats are overwritten with empty payloads, and your own crash "
                        + "reports are cleared. Files already committed to the public repo can only be overwritten.")));
        final android.app.Dialog[] hold = new android.app.Dialog[1];
        LinearLayout yes = Sheet.row(a, p, L10n.tr(a, "确认撤回", "確認撤回", "Withdraw"),
                null, 0xFFFF5A5A);
        yes.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (hold[0] != null) hold[0].dismiss();
                com.clearblue.furrygamehub.data.CloudCard.wipeMine(a,
                        new com.clearblue.furrygamehub.data.CloudCard.Done() {
                            @Override public void ok(String msg) {
                                final String line = msg;
                                Bg.ui(new Runnable() { @Override public void run() {
                                    Toast.makeText(a, line, Toast.LENGTH_LONG).show();
                                } });
                            }

                            @Override public void fail(String msg) {
                                final String line = L10n.tr(a, "撤回失败：", "撤回失敗：", "Failed: ") + msg;
                                Bg.ui(new Runnable() { @Override public void run() {
                                    Toast.makeText(a, line, Toast.LENGTH_LONG).show();
                                } });
                            }
                        });
            }
        });
        body.addView(yes);
        hold[0] = Sheet.show(a, p, body);
    }

    private String styleLabel(Activity a) {
        if (SpringStyle.on(a)) return L10n.tr(a, "新春风格(2027)", "新春風格(2027)", "Spring style (2027)");
        return a.getString(GlassStyle.on(a) ? R.string.style_glass_experimental : R.string.style_mint);
    }

    private String springMotionLabel(Activity a) {
        return SpringStyle.motionLabel(a, SpringStyle.motion(a));
    }

    private String themeLabel(Activity a) {
        String t = LocaleHelper.theme(a);
        String v = "dark".equals(t) ? a.getString(R.string.settings_theme_dark)
                : "light".equals(t) ? a.getString(R.string.settings_theme_light)
                : a.getString(R.string.settings_theme_auto);
        return v + (("auto".equals(t) || t == null || t.length() == 0)
                ? " · " + a.getString(Palette.systemDark(a) ? R.string.settings_theme_dark : R.string.settings_theme_light) : "");
    }

    private String layoutLabel(Activity a) {
        String pref = LocaleHelper.layout(a);
        String base = a.getString(LayoutCfg.labelRes(pref));
        if (!LayoutCfg.AUTO.equals(pref)) return base;
        return base + " · " + a.getString(LayoutCfg.labelRes(LayoutCfg.auto(a)));
    }

    private interface Apply {
        void apply(Activity a, String value);
    }

    /** 单选项弹窗：选项为自绘行，点选后写入偏好并重建界面。 */
    private void choose(final Activity a, int titleRes, String[] labels, String[] values, int current,
                        final Apply apply) {
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, a.getString(titleRes)));

        final Dialog[] holder = new Dialog[1];
        for (int i = 0; i < labels.length; i++) {
            final String value = values[i];
            LinearLayout row = Sheet.choice(a, p, labels[i], i == current);
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (holder[0] != null) holder[0].dismiss();
                    apply.apply(a, value);
                    try {
                        a.recreate();
                    } catch (Exception ignored) {
                        // 偏好已写入，重建失败时下次启动即生效
                    }
                }
            });
            body.addView(row);
        }
        holder[0] = Sheet.show(a, p, body);
    }

    private void languageDialog(final Activity a) {
        String[] labels = {a.getString(R.string.lang_zh_cn), a.getString(R.string.lang_zh_tw), a.getString(R.string.lang_en)};
        String[] values = {LocaleHelper.LANG_ZH_CN, LocaleHelper.LANG_ZH_TW, LocaleHelper.LANG_EN};
        choose(a, R.string.settings_language, labels, values, LocaleHelper.langIndex(a), new Apply() {
            @Override
            public void apply(Activity act, String value) {
                LocaleHelper.setLanguage(act, value);
            }
        });
    }

    private void styleDialog(final Activity a) {
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, a.getString(R.string.settings_style)));

        final Dialog[] holder = new Dialog[1];

        LinearLayout mint = Sheet.choice(a, p, a.getString(R.string.style_mint),
                !GlassStyle.on(a) && !SpringStyle.on(a));
        mint.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
                LocaleHelper.setStyle(a, GlassStyle.MINT);
                try { a.recreate(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageSettings"); }
            }
        });
        body.addView(mint);

        LinearLayout spring = Sheet.choice(a, p, L10n.tr(a, "新春风格(2027)", "新春風格(2027)", "Spring style (2027)"),
                SpringStyle.on(a));
        spring.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
                LocaleHelper.setStyle(a, SpringStyle.SPRING);
                try { a.recreate(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageSettings"); }
            }
        });
        body.addView(spring);

        LinearLayout glass = Sheet.choice(a, p, a.getString(R.string.style_glass_experimental), GlassStyle.on(a));
        glass.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
                if (GlassStyle.on(a)) return;
                confirmExperimentalGlass(a);
            }
        });
        body.addView(glass);

        holder[0] = Sheet.show(a, p, body);
    }

    private void springMotionDialog(final Activity a) {
        String cur = SpringStyle.motion(a);
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, L10n.tr(a, "新春动效", "新春動效", "Spring motion")));
        body.addView(Sheet.note(a, p, L10n.tr(a,
                "共 12 套独立动效，选中后立即保存并重建页面。",
                "共 12 套獨立動效，選中後立即儲存並重建頁面。",
                "12 independent motion sets; the choice saves instantly and rebuilds the page.")));
        final Dialog[] holder = new Dialog[1];
        for (final String value : SpringStyle.MOTIONS) {
            LinearLayout row = Sheet.choice(a, p, SpringStyle.motionLabel(a, value), value.equals(cur));
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (holder[0] != null) holder[0].dismiss();
                    SpringStyle.setMotion(a, value);
                    try { a.recreate(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageSettings"); }
                }
            });
            body.addView(row);
        }
        holder[0] = Sheet.show(a, p, body);
    }

    /** 液态玻璃仍是实验级：先明确告诉用户风险，点“仍要开启”才真正切换。 */
    private void confirmExperimentalGlass(final Activity a) {
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, a.getString(R.string.glass_exp_title)));
        body.addView(Sheet.note(a, p, a.getString(R.string.glass_exp_body)));

        final Dialog[] holder = new Dialog[1];
        LinearLayout yes = Sheet.row(a, p, a.getString(R.string.glass_exp_yes), null, p.primary);
        yes.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
                LocaleHelper.setStyle(a, GlassStyle.GLASS);
                try { a.recreate(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageSettings"); }
            }
        });
        body.addView(yes);

        LinearLayout cancel = Sheet.row(a, p, a.getString(R.string.glass_exp_cancel), null, p.textSub);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
            }
        });
        body.addView(cancel);

        holder[0] = Sheet.show(a, p, body);
    }

    private void themeDialog(final Activity a) {
        String[] labels = {a.getString(R.string.settings_theme_auto), a.getString(R.string.settings_theme_light),
                a.getString(R.string.settings_theme_dark)};
        String[] values = {"auto", "light", "dark"};
        String t = LocaleHelper.theme(a);
        int cur = "light".equals(t) ? 1 : "dark".equals(t) ? 2 : 0;
        choose(a, R.string.settings_theme, labels, values, cur, new Apply() {
            @Override
            public void apply(Activity act, String value) {
                LocaleHelper.setTheme(act, value);
            }
        });
    }

    private void layoutDialog(final Activity a) {
        String[] labels = new String[LAYOUT_VALUES.length];
        for (int i = 0; i < LAYOUT_VALUES.length; i++) labels[i] = a.getString(LayoutCfg.labelRes(LAYOUT_VALUES[i]));
        String pref = LocaleHelper.layout(a);
        int cur = 0;
        for (int i = 0; i < LAYOUT_VALUES.length; i++) if (LAYOUT_VALUES[i].equals(pref)) cur = i;
        choose(a, R.string.settings_layout, labels, LAYOUT_VALUES, cur, new Apply() {
            @Override
            public void apply(Activity act, String value) {
                LocaleHelper.setLayout(act, value);
            }
        });
    }

    // ---------- 横屏抽屉 ----------

    private String drawerWidthLabel(Activity a) {
        int m = com.clearblue.furrygamehub.data.DrawerCfg.widthMode(a);
        if (m == com.clearblue.furrygamehub.data.DrawerCfg.NARROW) return L10n.tr(a, "窄", "窄", "Narrow");
        if (m == com.clearblue.furrygamehub.data.DrawerCfg.WIDE) return L10n.tr(a, "宽", "寬", "Wide");
        return L10n.tr(a, "跟随屏幕", "跟隨螢幕", "Match screen");
    }

    private void drawerWidthDialog(final Activity a) {
        final Dialog[] holder = new Dialog[1];
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, L10n.tr(a, "横屏抽屉宽度", "橫屏抽屜寬度", "Landscape drawer width")));
        body.addView(Sheet.note(a, p, L10n.tr(a,
                "「跟随屏幕」会按实际屏幕宽度分档：小屏约三分之一，折叠/小平板约三成并封顶，平板按一栏宽给。",
                "「跟隨螢幕」會依實際螢幕寬度分檔：小屏約三分之一，折疊/小平板約三成並封頂，平板依一欄寬給。",
                "Match screen sizes the drawer by real screen width: about 1/3 on phones, "
                        + "about 30% capped on foldables, a single-column width on tablets.")));
        final int[] picked = new int[]{com.clearblue.furrygamehub.data.DrawerCfg.widthMode(a)};
        String[] labels = {
                L10n.tr(a, "跟随屏幕", "跟隨螢幕", "Match screen"),
                L10n.tr(a, "窄一点 · 列表多留位置", "窄一點 · 列表多留位置", "Narrower"),
                L10n.tr(a, "宽一点 · 一次看全筛选", "寬一點 · 一次看全篩選", "Wider")};
        for (int i = 0; i < labels.length; i++) {
            final int mode = i;
            LinearLayout row = Sheet.choice(a, p, labels[i], i == picked[0]);
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    com.clearblue.furrygamehub.data.DrawerCfg.setWidthMode(a, mode);
                    if (holder[0] != null) holder[0].dismiss();
                    try { a.recreate(); } catch (Throwable ignored) {
                        com.clearblue.furrygamehub.core.Err.silent(ignored, "PageSettings");
                    }
                }
            });
            body.addView(row);
        }
        holder[0] = Sheet.show(a, p, body);
    }

    private String landPadLabel(Activity a) {
        int idx = com.clearblue.furrygamehub.ui.LayoutCfg.landMarginIdx(a);
        if (idx == 0) return L10n.tr(a, "紧凑", "緊湊", "Tight");
        if (idx == 2) return L10n.tr(a, "宽松", "寬鬆", "Roomy");
        return L10n.tr(a, "标准", "標準", "Standard");
    }

    private void landPadDialog(final Activity a) {
        final Dialog[] holder = new Dialog[1];
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, L10n.tr(a, "横屏页边距", "橫屏頁邊距", "Landscape page margins")));
        body.addView(Sheet.note(a, p, L10n.tr(a,
                "横屏时正文左右各让出这么多，免得文字贴着侧边导航或屏幕边缘。竖屏不受影响。",
                "橫屏時正文左右各讓出這麼多，免得文字貼著側邊導覽或螢幕邊緣。直向不受影響。",
                "How much room the content keeps on both sides in landscape, so text does not hug "
                        + "the side rail or the screen edge. Portrait is unaffected.")));
        int cur = com.clearblue.furrygamehub.ui.LayoutCfg.landMarginIdx(a);
        String[] labels = {
                L10n.tr(a, "紧凑 · 8", "緊湊 · 8", "Tight · 8"),
                L10n.tr(a, "标准 · 18", "標準 · 18", "Standard · 18"),
                L10n.tr(a, "宽松 · 30", "寬鬆 · 30", "Roomy · 30")};
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            LinearLayout row = Sheet.choice(a, p, labels[i], i == cur);
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    com.clearblue.furrygamehub.ui.LayoutCfg.setLandMarginIdx(a, idx);
                    if (holder[0] != null) holder[0].dismiss();
                    try { a.recreate(); } catch (Throwable ignored) {
                        com.clearblue.furrygamehub.core.Err.silent(ignored, "PageSettings");
                    }
                }
            });
            body.addView(row);
        }
        holder[0] = Sheet.show(a, p, body);
    }

    private void tagsSideDialog(final Activity a) {
        final Dialog[] holder = new Dialog[1];
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, L10n.tr(a, "横屏标签面板位置", "橫屏標籤面板位置", "Tag panel side")));
        body.addView(Sheet.note(a, p, L10n.tr(a,
                "标签面板跟功能抽屉各占一边，免得叠在一起看不清；两个都放在左边时会互相自动让位。",
                "標籤面板跟功能抽屜各佔一邊，免得疊在一起看不清；兩個都放左邊時會互相自動讓位。",
                "The tag panel and the function drawer each take one side; if both are on the left, "
                        + "opening one closes the other.")));
        int cur = com.clearblue.furrygamehub.data.DrawerCfg.tagsSide(a);
        String[] labels = {L10n.tr(a, "右侧", "右側", "Right"), L10n.tr(a, "左侧", "左側", "Left")};
        for (int i = 0; i < labels.length; i++) {
            final int side = i;
            LinearLayout row = Sheet.choice(a, p, labels[i], i == cur);
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    com.clearblue.furrygamehub.data.DrawerCfg.setTagsSide(a, side);
                    if (holder[0] != null) holder[0].dismiss();
                    try { a.recreate(); } catch (Throwable ignored) {
                        com.clearblue.furrygamehub.core.Err.silent(ignored, "PageSettings");
                    }
                }
            });
            body.addView(row);
        }
        holder[0] = Sheet.show(a, p, body);
    }

    // ---------- 字号 / 字体颜色 / 动画速度 ----------

    private static final String[] FONT_VALUES = {"small", "normal", "large", "xlarge"};
    private static final String[] TEXT_COLOR_VALUES = {"auto", "black", "white", "mint"};
    private static final String[] ANIM_VALUES = {"off", "slow", "normal", "fast"};

    private String densityLabel(Activity a) {
        int v = com.clearblue.furrygamehub.ui.LayoutCfg.density(a);
        if (v == 0) return L10n.tr(a, "紧凑", "緊湊", "Compact");
        if (v == 2) return L10n.tr(a, "宽松", "寬鬆", "Roomy");
        return L10n.tr(a, "标准", "標準", "Normal");
    }

    /** 密度：在自动算出来的比例上再整体缩一点/放一点，卡片和格子一起动。选之前能先看小样。 */
    private void densityDialog(final Activity a) {
        final Dialog[] holder = new Dialog[1];
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, L10n.tr(a, "界面密度", "介面密度", "Density")));
        body.addView(Sheet.note(a, p, L10n.tr(a, "只动整体比例，不改字号档；选完点「应用」才生效。",
                "只動整體比例，不改字號檔；選完點「套用」才生效。",
                "Scales the whole layout, not the text size. Nothing changes until you tap Apply.")));
        body.addView(Sheet.note(a, p, L10n.tr(a, "当前字号档：", "目前字號檔：", "Current text size: ")
                + fontLabel(a)));

        /* 小样：三行示例，按当前选中的密度换字号与间距，先看再决定 */
        final LinearLayout sample = Ui.col(a);
        sample.setPadding(Ui.dp(a, 12), Ui.dp(a, 10), Ui.dp(a, 12), Ui.dp(a, 10));
        try {
            sample.setBackground(com.clearblue.furrygamehub.ui.Pages.cardBg(a, p, Ui.dp(a, 14)));
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageSettings"); }
        body.addView(sample);

        final int[] picked = new int[]{com.clearblue.furrygamehub.ui.LayoutCfg.density(a)};
        final Runnable[] repaint = new Runnable[1];
        final TextView pickedLabel = Ui.tv(a, "", 11.5f, p.textSub);
        body.addView(pickedLabel);
        final Runnable paintSample = new Runnable() {
            @Override public void run() {
                String[] nm = {L10n.tr(a, "紧凑", "緊湊", "Compact"), L10n.tr(a, "标准", "標準", "Normal"),
                        L10n.tr(a, "宽松", "寬鬆", "Roomy")};
                pickedLabel.setText(L10n.tr(a, "已选：", "已選：", "Selected: ") + nm[picked[0]]
                        + L10n.tr(a, "（还没应用）", "（還沒套用）", " (not applied yet)"));
                sample.removeAllViews();
                float sz = picked[0] == 0 ? 11f : (picked[0] == 2 ? 13.5f : 12.2f);
                int gap = picked[0] == 0 ? 4 : (picked[0] == 2 ? 9 : 6);
                String[] lines = {
                        L10n.tr(a, "标题：示例内容", "標題：範例內容", "Heading: sample"),
                        L10n.tr(a, "正文一行，看看挤不挤", "正文一行，看看擠不擠", "Body line: is it cramped?"),
                        L10n.tr(a, "次要说明一行", "次要說明一行", "Secondary line")};
                for (int i = 0; i < lines.length; i++) {
                    TextView t = Ui.tv(a, lines[i], i == 0 ? sz + 1.2f : sz, i == 0 ? p.text : p.textSub, i == 0);
                    t.setPadding(0, Ui.dp(a, gap), 0, Ui.dp(a, gap));
                    sample.addView(t);
                }
            }
        };
        repaint[0] = paintSample;

        String[] labels = new String[]{L10n.tr(a, "紧凑 · 一屏多看一点", "緊湊 · 一屏多看一點", "Compact · more per screen"),
                L10n.tr(a, "标准", "標準", "Normal"),
                L10n.tr(a, "宽松 · 更好点", "寬鬆 · 更好點", "Roomy · easier to tap")};
        for (int i = 0; i < labels.length; i++) {
            final int mode = i;
            final LinearLayout row = Sheet.choice(a, p, labels[i], i == picked[0]);
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    picked[0] = mode;
                    if (repaint[0] != null) repaint[0].run();
                }
            });
            body.addView(row);
        }
        LinearLayout fix = Sheet.row(a, p, L10n.tr(a, "恢复标准搭配", "恢復標準搭配", "Reset to standard"),
                L10n.tr(a, "标准密度 + 标准字号 + 自动字色", "標準密度 + 標準字號 + 自動字色",
                        "Normal density, normal text size, automatic text colour"), p.textSub);
        fix.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                com.clearblue.furrygamehub.ui.LayoutCfg.setDensity(a, 1);
                LocaleHelper.setFont(a, "normal");
                LocaleHelper.setTextColor(a, "auto");
                if (holder[0] != null) holder[0].dismiss();
                try { a.recreate(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageSettings"); }
            }
        });
        body.addView(fix);

        LinearLayout apply = Sheet.row(a, p, L10n.tr(a, "应用", "套用", "Apply"), null, p.primary);
        apply.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                com.clearblue.furrygamehub.ui.LayoutCfg.setDensity(a, picked[0]);
                if (holder[0] != null) holder[0].dismiss();
                try { a.recreate(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageSettings"); }
            }
        });
        body.addView(apply);

        paintSample.run();
        holder[0] = Sheet.show(a, p, body);
    }

    private String fontLabel(Activity a) {
        String v = LocaleHelper.font(a);
        if ("small".equals(v)) return a.getString(R.string.font_small);
        if ("large".equals(v)) return a.getString(R.string.font_large);
        if ("xlarge".equals(v)) return a.getString(R.string.font_xlarge);
        return a.getString(R.string.font_normal);
    }

    private String textColorLabel(Activity a) {
        String v = LocaleHelper.textColor(a);
        if ("black".equals(v)) return a.getString(R.string.color_black);
        if ("white".equals(v)) return a.getString(R.string.color_white);
        if ("mint".equals(v)) return a.getString(R.string.color_mint);
        return a.getString(R.string.color_auto);
    }

    private String animLabel(Activity a) {
        String v = LocaleHelper.animSpeed(a);
        if ("off".equals(v)) return a.getString(R.string.anim_off);
        if ("slow".equals(v)) return a.getString(R.string.anim_slow);
        if ("fast".equals(v)) return a.getString(R.string.anim_fast);
        return a.getString(R.string.anim_normal);
    }

    private void fontDialog(final Activity a) {
        String[] labels = {a.getString(R.string.font_small), a.getString(R.string.font_normal),
                a.getString(R.string.font_large), a.getString(R.string.font_xlarge)};
        choose(a, R.string.settings_font_size, labels, FONT_VALUES,
                indexOf(FONT_VALUES, LocaleHelper.font(a)), new Apply() {
                    @Override
                    public void apply(Activity act, String value) {
                        LocaleHelper.setFont(act, value);
                    }
                });
    }

    private void textColorDialog(final Activity a) {
        String[] labels = {a.getString(R.string.color_auto), a.getString(R.string.color_black),
                a.getString(R.string.color_white), a.getString(R.string.color_mint)};
        choose(a, R.string.settings_text_color, labels, TEXT_COLOR_VALUES,
                indexOf(TEXT_COLOR_VALUES, LocaleHelper.textColor(a)), new Apply() {
                    @Override
                    public void apply(Activity act, String value) {
                        LocaleHelper.setTextColor(act, value);
                    }
                });
    }

    private void animDialog(final Activity a) {
        String[] labels = {a.getString(R.string.anim_off), a.getString(R.string.anim_slow),
                a.getString(R.string.anim_normal), a.getString(R.string.anim_fast)};
        choose(a, R.string.settings_anim_speed, labels, ANIM_VALUES,
                indexOf(ANIM_VALUES, LocaleHelper.animSpeed(a)), new Apply() {
                    @Override
                    public void apply(Activity act, String value) {
                        LocaleHelper.setAnimSpeed(act, value);
                    }
                });
    }

    private static int indexOf(String[] values, String v) {
        for (int i = 0; i < values.length; i++) if (values[i].equals(v)) return i;
        return 0;
    }

    /* ── 启动耗时：主界面每次冷启动把毫秒数追加进 fgh_state 的 boot_log ── */

    /**
     * 把自己的云端资料导出成一份 JSON。
     * 数据都在公共 broker 的保留消息里，最好的回答就是"随时能拿走一份"：
     * 名片、称号、精选图槽位与说明、收藏、下载安装记录，都不含别人的东西。
     */
    private void exportMyCloud(final Activity a) {
        try {
            org.json.JSONObject o = new org.json.JSONObject();
            o.put("app", "FurryGameHub");
            try {
                o.put("version", a.getPackageManager().getPackageInfo(a.getPackageName(), 0).versionName);
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageSettings"); }
            o.put("exported_at", new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss",
                    java.util.Locale.CHINA).format(new java.util.Date()));
            o.put("id", ProfileStore.id(a));
            o.put("name", ProfileStore.name(a));
            o.put("bio", ProfileStore.bio(a));
            try { o.put("tags", new org.json.JSONArray(ProfileStore.tags(a))); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageSettings"); }
            o.put("title", TitleStore.self(a));
            o.put("card_order", new org.json.JSONArray(ProfileStore.sectionOrder(a)));
            org.json.JSONArray photos = new org.json.JSONArray();
            try {
                for (Integer slot : PhotoStore.slots(a)) {
                    org.json.JSONObject one = new org.json.JSONObject();
                    one.put("slot", slot);
                    one.put("desc", PhotoStore.desc(a, slot));
                    java.io.File f = PhotoStore.file(a, slot);
                    one.put("bytes", f == null ? 0 : f.length());
                    photos.put(one);
                }
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageSettings"); }
            o.put("photos", photos);
            try { o.put("activity", Stats.localAll(a)); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageSettings"); }

            String stamp = new java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.US)
                    .format(new java.util.Date());
            byte[] bytes = o.toString(2).getBytes("UTF-8");
            java.io.File dir = new java.io.File(a.getExternalFilesDir(null), "exports");
            if (!dir.exists()) dir.mkdirs();
            java.io.File keep = new java.io.File(dir, "profile-" + stamp + ".json");
            java.io.FileOutputStream fo = new java.io.FileOutputStream(keep);
            fo.write(bytes);
            fo.flush();
            fo.close();
            java.io.File cacheDir = new java.io.File(a.getCacheDir(), "link-export");
            if (!cacheDir.exists()) cacheDir.mkdirs();
            java.io.File out = new java.io.File(cacheDir, keep.getName());
            java.io.FileOutputStream fo2 = new java.io.FileOutputStream(out);
            fo2.write(bytes);
            fo2.flush();
            fo2.close();

            final Palette pl = Palette.of(a);
            final LinearLayout body = Sheet.body(a, pl);
            body.addView(Sheet.title(a, pl, L10n.tr(a, "已导出", "已匯出", "Exported")));
            body.addView(Sheet.note(a, pl, L10n.tr(a, "文件：" + keep.getName() + "\n位置：应用专属目录 exports 下，卸载软件会一并删除",
                    "檔案：" + keep.getName() + "\n位置：應用專屬目錄 exports 下，解除安裝會一併刪除",
                    "File: " + keep.getName() + "\nLocation: the app's exports folder, removed with the app")));
            LinearLayout share = Sheet.row(a, pl, L10n.tr(a, "分享这份文件", "分享這份檔案", "Share this file"), null, pl.primary);
            share.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    try {
                        android.net.Uri uri = com.clearblue.furrygamehub.data.ExportProvider.uriFor(a, out);
                        android.content.Intent it = new android.content.Intent(android.content.Intent.ACTION_SEND);
                        it.setType("application/json");
                        it.putExtra(android.content.Intent.EXTRA_STREAM, uri);
                        it.setClipData(android.content.ClipData.newRawUri("profile", uri));
                        it.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        a.startActivity(android.content.Intent.createChooser(it,
                                L10n.tr(a, "分享资料", "分享資料", "Share profile")));
                    } catch (Throwable t) {
                        Toast.makeText(a, String.valueOf(t.getMessage()), Toast.LENGTH_SHORT).show();
                    }
                }
            });
            body.addView(share);
            LinearLayout close = Sheet.row(a, pl, L10n.tr(a, "关闭", "關閉", "Close"), null, pl.textSub);
            close.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { Sheet.dismissTop(a); }
            });
            body.addView(close);
            Sheet.show(a, pl, body);
        } catch (Throwable t) {
            Toast.makeText(a, L10n.tr(a, "导出失败：", "匯出失敗：", "Export failed: ") + t.getMessage(),
                    Toast.LENGTH_LONG).show();
        }
    }

    /** 掉帧概览：没有数据时给一句"等一会儿就有了"，别显示空白。 */
    private String smoothSub(Activity a) {
        String s;
        try { s = com.clearblue.furrygamehub.ui.FrameWatch.summary(a); } catch (Throwable t) { s = ""; }
        if (s == null || s.length() == 0) {
            return L10n.tr(a, "多翻几页之后开始统计", "多翻幾頁之後開始統計", "Starts counting after you browse a few pages");
        }
        return s;
    }

    /** 每一屏一行：帧数、慢帧、最慢，能直接看出哪一页在拖后腿。 */
    private void showSmooth(Activity a) {
        final Palette pl = Palette.of(a);
        final LinearLayout body = Sheet.body(a, pl);
        body.addView(Sheet.title(a, pl, L10n.tr(a, "页面流畅度", "頁面流暢度", "Frame smoothness")));
        body.addView(Sheet.note(a, pl, L10n.tr(a, "每屏停留期间超过 40 ms 的帧算慢帧；本机统计，不上传",
                "每屏停留期間超過 40 ms 的幀算慢幀；本機統計，不上傳",
                "Frames over 40 ms while a screen is open count as slow; kept on this device only")));
        String detail;
        try { detail = com.clearblue.furrygamehub.ui.FrameWatch.detail(a); } catch (Throwable t) { detail = ""; }
        if (detail == null || detail.length() == 0) {
            body.addView(Sheet.row(a, pl, L10n.tr(a, "还没有记录", "還沒有記錄", "No records yet"), null, pl.textSub));
        } else {
            String[] lines = detail.split("\n");
            for (int i = lines.length - 1; i >= 0; i--) {
                if (lines[i].trim().length() == 0) continue;
                body.addView(Sheet.row(a, pl, lines[i], null, pl.text));
            }
        }
        LinearLayout clear = Sheet.row(a, pl, L10n.tr(a, "清空记录", "清空記錄", "Clear records"), null, pl.textSub);
        clear.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { com.clearblue.furrygamehub.ui.FrameWatch.clear(a); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageSettings"); }
                Sheet.dismissTop(a);
            }
        });
        body.addView(clear);
        LinearLayout close = Sheet.row(a, pl, L10n.tr(a, "关闭", "關閉", "Close"), null, pl.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Sheet.dismissTop(a); }
        });
        body.addView(close);
        Sheet.show(a, pl, body);
    }

    private String bootSub(Activity a) {
        java.util.List<String> rows = bootRows(a);
        if (rows.isEmpty()) return L10n.tr(a, "还没有记录，下次启动开始统计", "還沒有記錄，下次啟動開始統計", "No records yet; the next cold start will be recorded");
        String last = rows.get(rows.size() - 1);
        String[] p = last.split("\\|");
        String ms = p.length > 1 ? p[1] : "?";
        return L10n.tr(a, "最近一次 " + ms + " ms · 共 " + rows.size() + " 次",
                "最近一次 " + ms + " ms · 共 " + rows.size() + " 次",
                "Last " + ms + " ms · " + rows.size() + " runs");
    }

    private java.util.List<String> bootRows(Activity a) {
        java.util.List<String> out = new java.util.ArrayList<>();
        try {
            String raw = a.getSharedPreferences("fgh_state", 0).getString("boot_log", "");
            if (raw != null && !raw.isEmpty()) {
                for (String line : raw.split("\n")) if (!line.trim().isEmpty()) out.add(line.trim());
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageSettings"); }
        return out;
    }

    private void showBoot(Activity a) {
        final Palette pl = Palette.of(a);
        final LinearLayout body = Sheet.body(a, pl);
        body.addView(Sheet.title(a, pl, L10n.tr(a, "启动耗时", "啟動耗時", "Startup timing")));
        body.addView(Sheet.note(a, pl, L10n.tr(a, "从点开图标到首屏画完的毫秒数，最近 10 次",
                "從點開圖示到首屏畫完的毫秒數，最近 10 次",
                "Milliseconds from tapping the icon to the first screen, last 10 runs")));
        java.util.List<String> rows = bootRows(a);
        if (rows.isEmpty()) {
            body.addView(Sheet.row(a, pl, L10n.tr(a, "还没有记录", "還沒有記錄", "No records yet"), null, pl.textSub));
        } else {
            for (int i = rows.size() - 1; i >= 0; i--) {
                String[] q = rows.get(i).split("\\|");
                String at = q.length > 0 ? q[0] : "";
                String ms = q.length > 1 ? q[1] : "?";
                String ver = q.length > 2 ? q[2] : "";
                body.addView(Sheet.row(a, pl, ms + " ms",
                        at + (ver.isEmpty() ? "" : " · " + ver), pl.text));
            }
        }
        LinearLayout clear = Sheet.row(a, pl, L10n.tr(a, "清空记录", "清空記錄", "Clear records"), null, pl.textSub);
        clear.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { a.getSharedPreferences("fgh_state", 0).edit().remove("boot_log").apply(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageSettings"); }
                Sheet.dismissTop(a);
            }
        });
        body.addView(clear);
        LinearLayout close = Sheet.row(a, pl, L10n.tr(a, "关闭", "關閉", "Close"), null, pl.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Sheet.dismissTop(a); }
        });
        body.addView(close);
        Sheet.show(a, pl, body);
    }

    /* ── 换机迁移向导：三步，复用已有的全量备份导出/恢复 ── */
    private void migrateWizard(final Activity a) {
        final Palette pl = Palette.of(a);
        final LinearLayout body = Sheet.body(a, pl);
        body.addView(Sheet.title(a, pl, L10n.tr(a, "换机迁移向导", "換機遷移嚮導", "Move to a new phone")));
        body.addView(Sheet.note(a, pl, L10n.tr(a, "换手机时按这三步走，账号和数据都不会丢",
                "換手機時按這三步走，帳號和資料都不會丟",
                "Follow these three steps and nothing is lost")));

        LinearLayout s1 = Sheet.row(a, pl,
                L10n.tr(a, "第一步 · 在这台旧机备份", "第一步 · 在這台舊機備份", "Step 1 · back up on this phone"),
                L10n.tr(a, "收藏、最近、下载记录、插件清单打包成一个文件",
                        "收藏、最近、下載記錄、外掛清單打包成一個檔案",
                        "Favourites, recents, downloads and plugins in one file"),
                pl.text);
        s1.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Sheet.dismissTop(a);
                com.clearblue.furrygamehub.core.Maintenance.showBackup(a, pl);
            }
        });
        body.addView(s1);

        LinearLayout s2 = Sheet.row(a, pl,
                L10n.tr(a, "第二步 · 把备份文件传到新机", "第二步 · 把備份檔案傳到新機", "Step 2 · send the file over"),
                L10n.tr(a, "备份在「备份」目录，互传 / 网盘 / 数据线都行",
                        "備份在「備份」目錄，互傳 / 網盤 / 傳輸線都行",
                        "It sits in the 备份 folder; use any transfer or cable"),
                pl.text);
        s2.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Sheet.dismissTop(a);
                try {
                    Intent i = new Intent(Intent.ACTION_VIEW);
                    i.setDataAndType(Uri.parse("content://com.clearblue.furrygamehub.export/"),
                            "resource/folder");
                    a.startActivity(i);
                } catch (Throwable t) {
                    Toast.makeText(a, L10n.tr(a, "备份文件在「FurryGameHub/备份」里",
                            "備份檔案在「FurryGameHub/備份」裡",
                            "Backups live in FurryGameHub/备份"), Toast.LENGTH_LONG).show();
                }
            }
        });
        body.addView(s2);

        LinearLayout s3 = Sheet.row(a, pl,
                L10n.tr(a, "第三步 · 在新机恢复", "第三步 · 在新機還原", "Step 3 · restore on the new phone"),
                L10n.tr(a, "新机装好后进「全量备份 / 恢复」读回这个文件",
                        "新機裝好後進「完整備份 / 還原」讀回這個檔案",
                        "After installing there, open Full backup / restore"),
                pl.text);
        s3.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Sheet.dismissTop(a);
                com.clearblue.furrygamehub.core.Maintenance.showBackup(a, pl);
            }
        });
        body.addView(s3);

        LinearLayout close = Sheet.row(a, pl, L10n.tr(a, "关闭", "關閉", "Close"), null, pl.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Sheet.dismissTop(a); }
        });
        body.addView(close);
        Sheet.show(a, pl, body);
    }


    /* ── 四风格并排预览：同一套内容用四种配色各画一小块 ── */
    /**
     * 预览小卡的卡面必须按「被预览的那套风格」画，不能把 sp.bg 平涂一块：
     * 新春的底色和弹窗底色几乎同色，平涂等于卡面隐形；液态玻璃平涂只是一块黑。
     */
    private static android.graphics.drawable.Drawable previewCardBg(Activity a, int kind, Palette sp) {
        int r = Ui.dp(a, 14);
        if (kind == 2) {
            /* 深色壁纸 + 一层半透明白玻璃 + 冷色亮边，示意「整屏透镜」 */
            android.graphics.drawable.GradientDrawable wall = new android.graphics.drawable.GradientDrawable(
                    android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{0xFF22384A, 0xFF0A1116});
            wall.setCornerRadius(r);
            android.graphics.drawable.GradientDrawable pane = new android.graphics.drawable.GradientDrawable(
                    android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{0x38FFFFFF, 0x12FFFFFF});
            pane.setCornerRadius(r);
            pane.setStroke(Math.max(1, Ui.dp(a, 1)), 0x66CFE9FF);
            return new android.graphics.drawable.LayerDrawable(
                    new android.graphics.drawable.Drawable[]{wall, pane});
        }
        if (kind == 3) {
            /* 宣纸底 + 鎏金细边，方正小角：跟真·新春的卡片同一种做法 */
            android.graphics.drawable.GradientDrawable paper = new android.graphics.drawable.GradientDrawable(
                    android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{0xFFFDF7EA, 0xFFF3E5CC});
            paper.setCornerRadius(Ui.dp(a, 2));
            paper.setStroke(Math.max(1, Ui.dp(a, 1)), 0x80A97832);
            return paper;
        }
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
        d.setColor(sp.bg);
        d.setCornerRadius(r);
        d.setStroke(Math.max(1, Ui.dp(a, 1)), sp.dark ? 0x1AFFFFFF : 0x14000000);
        return d;
    }

    /** 把一棵视图树里的文字统一换成宋体（保留原有粗细）。 */
    private static void serifTree(android.view.View v, android.graphics.Typeface tf) {
        if (v instanceof TextView) {
            TextView t = (TextView) v;
            int style = t.getTypeface() == null ? android.graphics.Typeface.NORMAL
                    : t.getTypeface().getStyle();
            t.setTypeface(tf, style);
        }
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) serifTree(g.getChildAt(i), tf);
        }
    }

    private void showStylePreview(Activity a) {
        final Palette base = Palette.of(a);
        final LinearLayout body = Sheet.body(a, base);
        body.addView(Sheet.title(a, base, L10n.tr(a, "四种风格并排看", "四種風格並排看", "Compare the four styles")));
        body.addView(Sheet.note(a, base, L10n.tr(a, "同一句话、同一个按钮，四种风格分别是这样；点任意一块就切过去。",
                "同一句話、同一個按鈕，四種風格分別是這樣；點任意一塊就切過去。",
                "Same text and button, drawn four ways. Tap a card to switch.")));
        String[] names = {
                L10n.tr(a, "薄荷", "薄荷", "Mint"),
                L10n.tr(a, "深色", "深色", "Dark"),
                L10n.tr(a, "液态玻璃", "液態玻璃", "Liquid glass"),
                L10n.tr(a, "新春 2027", "新春 2027", "Spring 2027")
        };
        for (int k = 0; k < 4; k++) {
            final int kind = k;
            final Palette sp = Palette.preview(k);
            LinearLayout card = Ui.col(a);
            card.setPadding(Ui.dp(a, 14), Ui.dp(a, 12), Ui.dp(a, 14), Ui.dp(a, 12));
            card.setBackground(previewCardBg(a, kind, sp));
            LinearLayout head = Ui.row(a);
            head.setGravity(Gravity.CENTER_VERTICAL);
            head.addView(Ui.tv(a, names[k], 14, sp.text, true),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            View dot = new View(a);
            android.graphics.drawable.GradientDrawable dg = new android.graphics.drawable.GradientDrawable();
            dg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            dg.setColor(sp.primary);
            dot.setBackground(dg);
            head.addView(dot, new LinearLayout.LayoutParams(Ui.dp(a, 14), Ui.dp(a, 14)));
            card.addView(head);
            TextView bodyText = Ui.tv(a, L10n.tr(a, "正文示例：今天也在找游戏。", "正文示例：今天也在找遊戲。",
                    "Body sample: still hunting for games."), 12.5f, sp.text);
            bodyText.setPadding(0, Ui.dp(a, 8), 0, 0);
            card.addView(bodyText);
            TextView subText = Ui.tv(a, L10n.tr(a, "次要文字：上次更新 2026-12-29 09:48",
                    "次要文字：上次更新 2026-12-29 09:48",
                    "Secondary: last updated 2026-12-29 09:48"), 11f, sp.textSub);
            subText.setPadding(0, Ui.dp(a, 3), 0, Ui.dp(a, 8));
            card.addView(subText);
            LinearLayout btnRow = Ui.row(a);
            TextView btn = Ui.tv(a, L10n.tr(a, "主按钮", "主按鈕", "Primary"), 12f, sp.onPrimary, true);
            btn.setPadding(Ui.dp(a, 14), Ui.dp(a, 7), Ui.dp(a, 14), Ui.dp(a, 7));
            btn.setBackground(Ui.bg(a, sp.primary, 10));
            btnRow.addView(btn);
            btnRow.addView(Ui.hspacer(a, 8));
            TextView chip = Ui.tv(a, L10n.tr(a, "标签", "標籤", "Chip"), 11.5f, sp.chipText);
            chip.setPadding(Ui.dp(a, 12), Ui.dp(a, 6), Ui.dp(a, 12), Ui.dp(a, 6));
            chip.setBackground(Ui.bg(a, sp.chipBg, 10));
            btnRow.addView(chip);
            /* 预览里的新春块用宋体，才和真·新春页面一致 */
            if (kind == 3) serifTree(card, com.clearblue.furrygamehub.ui.SpringStyle.typeface(a, false));
            card.addView(btnRow);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(a, 10);
            body.addView(card, lp);
            card.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    showStylePreviewApply(a, kind, names[kind]);
                }
            });
        }
        LinearLayout close = Sheet.row(a, base, L10n.tr(a, "关闭", "關閉", "Close"), null, base.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Sheet.dismissTop(a); }
        });
        body.addView(close);
        Sheet.show(a, base, body);
    }

    /** 预览页点了某一块：确认后再真的切风格。 */
    private void showStylePreviewApply(final Activity a, final int kind, String name) {
        final Palette base = Palette.of(a);
        final LinearLayout body = Sheet.body(a, base);
        body.addView(Sheet.title(a, base, name));
        body.addView(Sheet.note(a, base, L10n.tr(a, "切过去后整页会重新画一遍；随时可以再切回来。",
                "切過去後整頁會重新畫一遍；隨時可以再切回來。",
                "The app repaints with this style; you can switch back any time.")));
        LinearLayout go = Sheet.row(a, base, L10n.tr(a, "就用这套", "就用這套", "Use this"), null, base.primary);
        go.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Sheet.dismissTop(a);
                applyStyleKind(a, kind);
            }
        });
        body.addView(go);
        LinearLayout cancel = Sheet.row(a, base, L10n.tr(a, "再看看", "再看看", "Keep looking"), null, base.textSub);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Sheet.dismissTop(a); }
        });
        body.addView(cancel);
        Sheet.show(a, base, body);
    }

    private void applyStyleKind(Activity a, int kind) {
        SpringStyle.setOn(a, kind == 3);
        LocaleHelper.setStyle(a, kind == 2 ? GlassStyle.GLASS : GlassStyle.MINT);
        LocaleHelper.setTheme(a, (kind == 1 || kind == 2) ? "dark" : "light");
        try { a.recreate(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageSettings"); }
    }

}
