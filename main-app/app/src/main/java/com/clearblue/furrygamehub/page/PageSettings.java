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
import android.widget.ScrollView;
import android.widget.Toast;

/** 设置：语言 / 主题 / 排版比例（可手动切换设备排版）、日志目录与存储权限，以及关于入口。 */
public class PageSettings extends FrameLayout {

    /** 申请存储权限的请求码（旧系统需要运行时授权）。 */
    public static final int REQ_STORAGE = 1001;

    private static final String[] LAYOUT_VALUES = {
            LayoutCfg.AUTO, LayoutCfg.PHONE, LayoutCfg.LARGE_PHONE, LayoutCfg.TABLET, LayoutCfg.FOLD2, LayoutCfg.FOLD3};

    private final Palette p;

    public PageSettings(final Activity a, Palette p, LayoutCfg cfg, final Pages.Host host) {
        super(a);
        this.p = p;
        Pages.PageShell shell = Pages.shell(this, a, p, cfg);
        LinearLayout col = shell.body;
        Pages.header(a, p, shell.header, a.getString(R.string.settings_title), null);

        if (GlassStyle.on(a)) {
            /* 画质入口放到设置页最上方，保证任何屏幕方向、任何滚动位置都能第一眼看到。 */
            rowText(a, col, L10n.tr(a, "液态玻璃画质", "液態玻璃畫質", "Liquid glass quality"), GlassQuality.label(a),
                    new View.OnClickListener() {
                        @Override public void onClick(View v) { qualityDialog(a); }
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
                            try { a.recreate(); } catch (Throwable ignored) {}
                        }
                    });
                }
            });
            row(a, col, R.string.settings_clear_images, WallpaperStore.dataLabel(a), new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    WallpaperPicker.clearData(a, p, new Runnable() {
                        @Override public void run() {
                            try { a.recreate(); } catch (Throwable ignored) {}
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
        rowText(a, col, L10n.tr(a, "更新公告", "更新公告", "What's new"), L10n.tr(a, "查看", "查看", "View"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) { showAnnouncement(a); }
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

        col.addView(Ui.spacer(a, 8));
        rowText(a, col, L10n.tr(a, "维护中心", "維護中心", "Maintenance"), L10n.tr(a, "搜索、网络诊断、资产库、日志、冲突", "搜尋、網路診斷、資產庫、記錄、衝突", "Search, network check, assets, logs, conflicts"), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Maintenance.showCenter(a, p);
            }
        });
        rowText(a, col, L10n.tr(a, "软件自检", "軟體自檢", "Self-check"), L10n.tr(a, "插件、权限、安装包、日志", "外掛、權限、安裝包、記錄", "Plugins, permissions, packages, logs"), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PluginDoctor.showAll(a, p);
            }
        });
        rowText(a, col, L10n.tr(a, "存储占用", "儲存占用", "Storage usage"), L10n.tr(a, "查看安装包、日志与缓存", "查看安裝包、記錄與快取", "View packages, logs and cache"), new View.OnClickListener() {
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
        rowText(a, col, L10n.tr(a, "备份设置", "備份設定", "Back up settings"), L10n.tr(a, "导出一份当前设置到公共目录", "將目前設定匯出到公共目錄", "Export current settings to a public folder"), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    File dir = new File(Storage.root(a), "备份");
                    if (!dir.exists()) dir.mkdirs();
                    File out = new File(dir, "FurryGameHub-设置备份.txt");
                    StringBuilder b = new StringBuilder();
                    b.append("# FurryGameHub 设置备份 ").append(new java.util.Date()).append('\n');
                    java.util.Map<String, ?> all = a.getSharedPreferences("fgh_state", Activity.MODE_PRIVATE).getAll();
                    for (java.util.Map.Entry<String, ?> e : all.entrySet()) {
                        b.append(e.getKey()).append('=').append(String.valueOf(e.getValue())).append('\n');
                    }
                    java.io.FileOutputStream fo = new java.io.FileOutputStream(out, false);
                    fo.write(b.toString().getBytes("UTF-8"));
                    fo.close();
                    Toast.makeText(a, L10n.tr(a, "已备份到 ", "已備份到 ", "Backed up to ") + out.getAbsolutePath(), Toast.LENGTH_LONG).show();
                } catch (Throwable t) {
                    Toast.makeText(a, L10n.tr(a, "备份失败：存储没权限或目录不可写", "備份失敗：儲存沒權限或目錄不可寫", "Backup failed: no storage permission or folder is not writable"), Toast.LENGTH_LONG).show();
                }
            }
        });
        rowText(a, col, L10n.tr(a, "恢复设置", "還原設定", "Restore settings"), L10n.tr(a, "从备份目录读回上次导出的设置", "從備份目錄讀回上次匯出的設定", "Read the last exported settings from the backup folder"), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    File in = new File(new File(Storage.root(a), "备份"), "FurryGameHub-设置备份.txt");
                    if (!in.isFile()) {
                        Toast.makeText(a, L10n.tr(a, "备份目录里还没有设置备份", "備份目錄裡還沒有設定備份", "No settings backup in the backup folder"), Toast.LENGTH_LONG).show();
                        return;
                    }
                    java.io.BufferedReader br = new java.io.BufferedReader(
                            new java.io.InputStreamReader(new java.io.FileInputStream(in), "UTF-8"));
                    android.content.SharedPreferences.Editor ed =
                            a.getSharedPreferences("fgh_state", Activity.MODE_PRIVATE).edit();
                    String line;
                    int n = 0;
                    while ((line = br.readLine()) != null) {
                        if (line.startsWith("#") || line.trim().length() == 0) continue;
                        int eq = line.indexOf('=');
                        if (eq <= 0) continue;
                        ed.putString(line.substring(0, eq), line.substring(eq + 1));
                        n++;
                    }
                    br.close();
                    ed.apply();
                    Toast.makeText(a, L10n.tr(a, "已恢复 ", "已還原 ", "Restored ") + n + L10n.tr(a, " 项设置，切到别的页再回来或重开软件生效", " 項設定，切到別的頁再回來或重開軟體生效", " settings; switch pages or restart the app to apply"),
                            Toast.LENGTH_LONG).show();
                } catch (Throwable t) {
                    Toast.makeText(a, L10n.tr(a, "恢复失败：备份文件读不出来", "還原失敗：備份檔案讀不出來", "Restore failed: cannot read the backup file"), Toast.LENGTH_LONG).show();
                }
            }
        });
        row(a, col, R.string.settings_storage, storageLabel(a), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                askStorage(a);
            }
        });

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
        row(a, col, R.string.settings_about, null, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                host.openTab(Pages.TAB_ABOUT);
            }
        });
        Fx.appearOnScroll(col, LocaleHelper.animFactor(a));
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
                    try { a.recreate(); } catch (Throwable ignored) {}
                }
            });
            body.addView(r);
        }
        holder[0] = Sheet.show(a, p, body);
    }

    /** 设置里的公告入口：直接复用首次启动的同一个 UpdateNotice 组件。 */
    private void showAnnouncement(final Activity a) {
        UpdateNotice.show(a, p, null);
    }

    /**
     * 设置项：纯文字一行，不给白底；按下时才浮出一层浅色，松手即消失；
     * 项与项之间用一道虚线隔开。
     */
    private void rowText(Activity a, LinearLayout col, CharSequence titleText, CharSequence value,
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
        r.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (value != null && value.length() > 0) {
            TextView v = Ui.tv(a, value, spring ? 11 : 12.5f,
                    spring ? SpringStyle.subInk(a) : p.textSub);
            if (spring) v.setTypeface(SpringStyle.typeface(a, false));
            v.setMaxLines(2);
            v.setEllipsize(TextUtils.TruncateAt.END);
            v.setGravity(Gravity.END);
            v.setPadding(Ui.dp(a, 12), 0, 0, 0);
            r.addView(v);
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
            r.setBackground(Ui.pressTint(a, 10f, p.dark ? 0x22FFFFFF : 0x1F16B98C));
        }
        r.setClickable(true);
        r.setFocusable(true);
        r.setOnClickListener(l);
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
        boolean glass = GlassStyle.on(a);
        boolean spring = SpringStyle.on(a);
        LinearLayout r = Ui.row(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(Ui.dp(a, spring ? 8 : glass ? 13 : 2), Ui.dp(a, spring ? 15 : glass ? 12 : 13),
                Ui.dp(a, spring ? 8 : glass ? 13 : 2), Ui.dp(a, spring ? 15 : glass ? 12 : 13));

        TextView title = Ui.tv(a, a.getString(titleRes), spring ? 14.5f : 15,
                spring ? SpringStyle.ink(a) : p.text, true);
        if (spring) title.setTypeface(SpringStyle.typeface(a, true));
        r.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (value != null && value.length() > 0) {
            TextView v = Ui.tv(a, value, spring ? 11 : 12.5f,
                    spring ? SpringStyle.subInk(a) : p.textSub);
            if (spring) v.setTypeface(SpringStyle.typeface(a, false));
            v.setMaxLines(2);
            v.setEllipsize(TextUtils.TruncateAt.END);
            v.setGravity(Gravity.END);
            v.setPadding(Ui.dp(a, 12), 0, 0, 0);
            r.addView(v);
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
            r.setBackground(Ui.pressTint(a, 10f, p.dark ? 0x22FFFFFF : 0x1F16B98C));
        }
        r.setClickable(true);
        r.setFocusable(true);
        r.setOnClickListener(l);
        Ui.glassPress(a, r);
        col.addView(r);
        if (spring) addInkRule(a, col);

        if (!glass) col.addView(rule(a));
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
        loadingBody.addView(Sheet.note(a, p,
                L10n.tr(a, "正在统计安装包、日志和缓存，请稍候…", "正在統計安裝包、記錄和快取，請稍候…",
                        "Counting packages, logs and cache…")));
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
                } catch (Throwable ignored) {
                }
                final long fb = apkBytes, fpb = privateBytes, flb = logBytes, fcb = cacheBytes;
                final int fac = apkCount, fpc = privateCount;
                a.runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (loading[0] != null && loading[0].isShowing()) {
                            try { loading[0].dismiss(); } catch (Throwable ignored) {}
                        }
                        if (a.isFinishing()) return;
                        showStorageValues(a, fb, fac, fpb, fpc, flb, fcb);
                    }
                });
            }
        }, "fgh-storage-size").start();
    }

    /** 存储占用主面板：只接收后台算好的数值，不在 UI 线程再扫一次目录。 */
    private void showStorageValues(final Activity a, long apkBytes, int apkCount,
                                   long privateBytes, int privateCount,
                                   long logBytes, long cacheBytes) {
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, L10n.tr(a, "存储占用", "儲存占用", "Storage usage")));
        body.addView(Sheet.note(a, p,
                L10n.tr(a, "插件安装包：", "外掛安裝包：", "Plugin packages: ") + apkCount + L10n.tr(a, " 个 · ", " 個 · ", " · ") + Downloads.mb(apkBytes)
                        + "\n" + L10n.tr(a, "其中私有目录：", "其中私有目錄：", "Private directory: ") + privateCount
                        + L10n.tr(a, " 个 · ", " 個 · ", " · ") + Downloads.mb(privateBytes)
                        + "\n" + L10n.tr(a, "日志与崩溃记录：", "記錄與崩潰記錄：", "Logs & crash records: ") + Downloads.mb(logBytes)
                        + "\n" + L10n.tr(a, "应用缓存：", "應用快取：", "App cache: ") + Downloads.mb(cacheBytes)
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
        body.addView(Sheet.note(a, p, title));
        final Dialog[] hold = new Dialog[1];
        hold[0] = Sheet.show(a, p, body);
        new Thread(new Runnable() {
            @Override public void run() {
                try { work.run(); } catch (Throwable ignored) {}
                a.runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (hold[0] != null && hold[0].isShowing()) {
                            try { hold[0].dismiss(); } catch (Throwable ignored) {}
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
        } catch (Throwable ignored) {
        }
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
            Intent i = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
            i.setData(Uri.parse("package:" + a.getPackageName()));
            a.startActivity(i);
            return true;
        } catch (Throwable t) {
            try {
                a.startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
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
                try { a.recreate(); } catch (Throwable ignored) {}
            }
        });
        body.addView(mint);

        LinearLayout spring = Sheet.choice(a, p, L10n.tr(a, "新春风格(2027)", "新春風格(2027)", "Spring style (2027)"),
                SpringStyle.on(a));
        spring.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
                LocaleHelper.setStyle(a, SpringStyle.SPRING);
                try { a.recreate(); } catch (Throwable ignored) {}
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
                    try { a.recreate(); } catch (Throwable ignored) {}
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
                try { a.recreate(); } catch (Throwable ignored) {}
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

    // ---------- 字号 / 字体颜色 / 动画速度 ----------

    private static final String[] FONT_VALUES = {"small", "normal", "large", "xlarge"};
    private static final String[] TEXT_COLOR_VALUES = {"auto", "black", "white", "mint"};
    private static final String[] ANIM_VALUES = {"off", "slow", "normal", "fast"};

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
}