package com.clearblue.furrygamehub.legal;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.content.res.Configuration;
import android.graphics.Insets;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/**
 * 开源信息页：仓库入口 + 目录结构说明 + 主软件/精简版/插件的命名与完整路径对照。
 * 单独整页，从关于页「开源信息」进入。
 */
public class OpenSourceActivity extends Activity implements com.clearblue.furrygamehub.ui.Refreshable {
    public static final String REPO_URL = "https://github.com/clearblue147-afk/FurryGameHub";

    /** 隐藏入口的连点计数与时间窗（4 秒内连点十下才算）。 */
    private int secretTaps = 0;
    private long secretLast = 0L;
    private static final int REQ_KEY = 4321;

    private Palette p;
    private LayoutCfg cfg;
    private ScrollView pageRoot;
    private GlassParallax backdropParallax;

    /** 主软件 / 精简版：中文名、英文名、包名、完整路径。 */
    private static final String[][] MODULES = {
            {"兽游聚集", "FurryGameHub", "com.clearblue.furrygamehub", "main-app/"},
            {"精简版", "FurryGameHubLite", "com.clearblue.furrygamehublite", "lite/"}
    };

    /** 主软件功能源码索引：文件/目录 → 它在软件里负责的功能或样式。 */
    private static final String[][] SOURCE_INDEX = {
            {"MainActivity.java", "应用入口、首帧后条款/公告、深链、分享接收、插件快捷方式"},
            {"PageHome.java", "首页卡片、分区导航、侧栏入口与主页排版"},
            {"PageApps.java", "软件库列表、搜索、分类/平台/审核/标签筛选"},
            {"DetailActivity.java", "条目详情、收藏、分享、下载与举报入口"},
            {"PagePlugins.java + PluginWare.java", "插件中心、25 个下载地址/提取码、直链判定、版本检查与专项协议入口"},
            {"PluginBatchInstaller.java", "一键更新：只接收直链插件，全部下载后逐个打开系统安装界面"},
            {"Legal.java + TermsGate.java", "三语条款、分组正文、首次勾选与条款版本门禁"},
            {"UpdateNotice.java + LegalNotice.java", "当前版本更新公告、下载地址与一键更新规则说明"},
            {"OpenSourceActivity.java", "开源信息页、仓库入口与本页源码索引"},
            {"Palette.java + Ui.java + LayoutCfg.java", "配色、通用控件、字号/边距与响应式布局参数"},
            {"GlassStyle.java + GlassSheet.java + GlassPageCapture.java", "玻璃材质、弹窗、页面背景与模糊样式"},
            {"DataStore.java + Storage.java + FavStore.java + SeenStore.java", "本机设置、收藏、已看与导入导出数据层"},
            {"独立库包 .fghlib（xz 压缩的 SQLite）", "应用条目与图标（索引库，含 VNDB 条目），由用户导入"},
            {"assets/catalog/*.json", "AI 站点、Furry 站点与关于页内置数据"}
    };

    /** 26 个插件：中文名、英文名（目录名）、applicationId、源码包名、入口类。 */
    private static final String[][] PLUGINS = {
            {"开屏广告跳过", "AdSkip", "com.clearblue.adskip", "com.clearblue.adskip", ".MainActivity"},
            {"关闭应用", "CloseApp", "com.clearblue.closeapp", "com.clearblue.closeapp", ".MainActivity"},
            {"灵动岛", "DynamicIsland", "com.clearblue.dynamicisland", "com.clearblue.dynamicisland", ".MainActivity"},
            {"EXE 兼容", "ExeCompat", "com.clearblue.execompat", "com.winlator", "com.winlator.MainActivity"},
            {"假来电", "FakeCall", "com.clearblue.fakecall", "com.clearblue.fakecall", ".MainActivity"},
            {"文件管理", "FileManager", "com.clearblue.filemanager", "com.clearblue.filemanager", ".MainActivity"},
            {"独立桌面", "HomeDeck", "com.clearblue.homedeck", "com.clearblue.homedeck", ".DesktopActivity"},
            {"澄野壁纸", "FurryWall", "com.clearblue.furrywall", "com.clearblue.furrywall", ".MainActivity"},
            {"墨阁", "InkShelf", "com.inkshelf.reader", "com.inkshelf.reader", ".MainActivity"},
            {"真“闹”钟", "LoudAlarm", "com.clearblue.loudalarm", "com.clearblue.loudalarm", ".MainActivity"},
            {"MC 皮肤工坊", "MCSkinStudio", "com.clearblue.mcskin", "com.clearblue.mcskin", ".MainActivity"},
            {"金属探测", "MetalDetect", "com.clearblue.metaldetect", "com.clearblue.metaldetect", ".MainActivity"},
            {"小功能", "MiniTools", "com.clearblue.minitools", "com.clearblue.minitools", ".MainActivity"},
            {"多窗工坊", "MultiWindow", "com.clearblue.multiwindow", "com.clearblue.multiwindow", ".MainActivity"},
            {"墨卷", "NovelReader", "com.clearblue.novelreader", "com.clearblue.novelreader", ".MainActivity"},
            {"性能提升", "Performance", "com.clearblue.perfboost", "com.clearblue.perfboost", ".MainActivity"},
            {"强制赋予权限", "PermissionForce", "com.clearblue.permforce", "com.clearblue.permforce", ".MainActivity"},
            {"火花续期", "SparkGuard", "com.clearblue.sparkguard", "com.clearblue.sparkguard", ".MainActivity"},
            {"SVG 工坊", "SvgStudio", "com.clearblue.svgstudio", "com.clearblue.svgstudio", ".MainActivity"},
            {"各种语言翻译", "Translator", "com.clearblue.translator", "com.clearblue.translator", ".MainActivity"},
            {"视频音频提取器", "VideoAudioExtractor", "com.clearblue.videoaudioextractor", "com.clearblue.videoaudioextractor", ".MainActivity"},
            {"视频水印摩尔纹保护", "VideoWatermark", "com.clearblue.videowatermark", "com.clearblue.videowatermark", ".MainActivity"},
            {"关闭 WIFI 权限", "WifiBlock", "com.clearblue.wifiblock", "com.clearblue.wifiblock", ".MainActivity"},
            {"WIFI 共享屏幕", "WifiScreen", "com.clearblue.wifiscreen", "com.clearblue.wifiscreen", ".MainActivity"},
            {"字海", "ZiHai", "com.clearblue.zihai", "com.clearblue.zihai", ".MainActivity"},
            {"存储实验室", "StorageLab", "com.clearblue.storagelab", "com.clearblue.storagelab", ".DiskLabActivity"}
    };

    public static void open(Activity a) {
        a.startActivity(new android.content.Intent(a, OpenSourceActivity.class));
    }

    /** 下拉刷新：这一页把自己重建一遍，数据重新读。 */
    @Override public void reload() {
        try { recreate(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "OpenSourceActivity"); }
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        CrashLog.install(getApplicationContext());
        AppLog.init(getApplicationContext());
        applyTheme();
        p = Palette.of(this);
        cfg = LayoutCfg.compute(this);
        Ui.setScale(cfg.textScale * LocaleHelper.fontFactor(this));
        android.view.View content = build(cfg);
        GlassPages.legibleTree(this, p, content);
        setContentView(content);
        com.clearblue.furrygamehub.ui.GlassLayer.attach(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (backdropParallax != null) backdropParallax.start();
        if (GlassStyle.on(this)) {
            GlassWallpaperView.resync(this);
            if (pageRoot != null) GlassPageCapture.resumePage(this, pageRoot);
        }
    }

    @Override
    protected void onPause() {
        GlassPageCapture.setActive(false);
        if (backdropParallax != null) backdropParallax.stop();
        super.onPause();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && !Sheet.hasVisible(this)) GlassBlur.reset(this);
    }

    @Override
    public void onConfigurationChanged(Configuration nc) {
        super.onConfigurationChanged(nc);
        if (backdropParallax != null) backdropParallax.stop();
        applyTheme();
        p = Palette.of(this);
        cfg = LayoutCfg.compute(this, nc);
        Ui.setScale(cfg.textScale * LocaleHelper.fontFactor(this));
        android.view.View content = build(cfg);
        GlassPages.legibleTree(this, p, content);
        setContentView(content);
        if (backdropParallax != null) backdropParallax.start();
        if (GlassStyle.on(this) && pageRoot != null) GlassPageCapture.focus(pageRoot);
    }

    private void applyTheme() {
        String t = LocaleHelper.theme(this);
        boolean dark;
        if ("dark".equals(t)) dark = true;
        else if ("light".equals(t)) dark = false;
        else dark = Palette.systemDark(this);
        setTheme(dark ? R.style.Theme_FGH_Dark : R.style.Theme_FGH_Light);
    }

    private View build(LayoutCfg cfg) {
        boolean glass = GlassStyle.on(this);
        FrameLayout root = new FrameLayout(this);
        if (!com.clearblue.furrygamehub.ui.SpringStyle.paintPaper(this, root)) root.setBackgroundColor(p.bg);

        if (glass) {
            FrameLayout backdrop = new FrameLayout(this);
            backdrop.setClipChildren(false);
            backdrop.addView(new GlassWallpaperView(this, WallpaperStore.resolve(this)),
                    new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT));
            backdrop.addView(new GlassSheenView(this),
                    new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT));
            root.addView(backdrop, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            backdropParallax = new GlassParallax(this, backdrop);
        } else {
            backdropParallax = null;
        }

        BounceScrollView sv = new BounceScrollView(this);
        sv.setFillViewport(true);
        sv.setVerticalScrollBarEnabled(false);
        pageRoot = sv;
        if (glass) sv.setTag(R.id.tag_glass_page_root, Boolean.TRUE);
        applySystemBarInsets(sv);

        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, cfg.pad), Ui.dp(this, cfg.pad * 0.72f),
                Ui.dp(this, cfg.pad), Ui.dp(this, cfg.pad));

        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        if (glass) {
            head.setBackground(GlassStyle.panel(this, 22));
            head.setPadding(Ui.dp(this, 10), Ui.dp(this, 4), Ui.dp(this, 10), Ui.dp(this, 4));
            head.setMinimumHeight(Ui.dp(this, 48));
        }
        TextView back = Ui.tv(this, "◀", 16, p.primary, true);
        back.setPadding(Ui.dp(this, 2), Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 6));
        Ui.clickable(this, back, p, 10);
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        head.addView(back);
        head.addView(Ui.tv(this, L10n.tr(this, "开源信息", "開源資訊", "Open source"),
                24, p.text, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(head);
        col.addView(Ui.tv(this, L10n.tr(this,
                "主软件、精简版与全部插件的源码都公开在 GitHub，可按目录结构逐层查看。",
                "主軟體、精簡版與全部外掛的原始碼都公開在 GitHub，可依目錄結構逐層查看。",
                "Sources for the main app, the lite build and every plugin are public on GitHub."),
                13, p.textSub));
        col.addView(Ui.spacer(this, 10));

        /* 仓库入口 */
        Pages.sectionTitle(this, p, col, L10n.tr(this, "项目库", "專案庫", "Repository"));
        LinearLayout repo = Pages.card(this, p);
        repo.addView(Ui.tv(this, "github.com/clearblue147-afk/FurryGameHub", 14, p.text, true));
        TextView repoDesc = Ui.tv(this, L10n.tr(this,
                "公开仓库 · 默认分支 main · 三类目录：main-app、lite、plugins",
                "公開倉庫 · 預設分支 main · 三類目錄：main-app、lite、plugins",
                "Public repo · default branch main · three top-level folders"), 12, p.textSub);
        repoDesc.setLineSpacing(Ui.dp(this, 4), 1f);
        repoDesc.setPadding(0, Ui.dp(this, 8), 0, 0);
        repo.addView(repoDesc);

        LinearLayout repoBtns = Ui.row(this);
        repoBtns.setPadding(0, Ui.dp(this, 12), 0, 0);
        TextView open = Ui.tv(this, L10n.tr(this, "打开链接", "開啟連結", "Open link"), 12.5f, p.onPrimary, true);
        open.setGravity(Gravity.CENTER);
        open.setPadding(Ui.dp(this, 16), Ui.dp(this, 9), Ui.dp(this, 16), Ui.dp(this, 9));
        open.setBackground(Ui.bg(this, p.primary, 10));
        Ui.clickable(this, open, p, 10);
        open.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                WebSheet.openSingle(OpenSourceActivity.this, p, "FurryGameHub", REPO_URL);
            }
        });
        repoBtns.addView(open);
        repoBtns.addView(Ui.hspacer(this, 10));
        TextView copy = Ui.tv(this, L10n.tr(this, "复制链接", "複製連結", "Copy link"), 12.5f, p.primary, true);
        copy.setGravity(Gravity.CENTER);
        copy.setPadding(Ui.dp(this, 16), Ui.dp(this, 9), Ui.dp(this, 16), Ui.dp(this, 9));
        copy.setBackground(Ui.bgStroke(this, p.surfaceAlt, 10, p.primary, 1));
        Ui.clickable(this, copy, p, 10);
        copy.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                WebSheet.copy(OpenSourceActivity.this, REPO_URL);
            }
        });
        repoBtns.addView(copy);
        repo.addView(repoBtns);
        col.addView(repo);
        col.addView(Ui.spacer(this, 4));

        /* 顶层目录：每个文件夹代表什么 */
        Pages.sectionTitle(this, p, col, L10n.tr(this, "目录结构", "目錄結構", "Folder layout"));
        LinearLayout tree = Pages.card(this, p);
        tree.addView(treeRow("FurryGameHub/", L10n.tr(this,
                "仓库根目录，包含 README 与目录说明", "倉庫根目錄，包含 README 與目錄說明",
                "Repository root, with README and folder notes"), p));
        tree.addView(divider());
        tree.addView(treeRow("main-app/", L10n.tr(this,
                "主软件完整工程：app/build.gradle、app/src/main/java 为 Java 代码，res 为界面与图标，assets 为内置数据",
                "主軟體完整工程：app/build.gradle、app/src/main/java 為 Java 程式碼，res 為介面與圖示，assets 為內建資料",
                "Main app project: app/build.gradle, Java under app/src/main/java, UI/icons in res, bundled data in assets"), p));
        tree.addView(divider());
        tree.addView(treeRow("lite/", L10n.tr(this,
                "精简版工程，结构与主软件相同、体积更小", "精簡版工程，結構與主軟體相同、體積更小",
                "Lite build, same layout as the main app with a smaller footprint"), p));
        tree.addView(divider());
        tree.addView(treeRow("plugins/", L10n.tr(this,
                "插件集合：每个子目录是一个可单独编译的 Gradle 工程，目录名即英文名",
                "外掛集合：每個子目錄是一個可單獨編譯的 Gradle 工程，目錄名即英文名",
                "Plugins: each subfolder is a standalone Gradle project whose name is the English name"), p));
        tree.addView(divider());
        tree.addView(treeRow("plugins/<英文名>/app/src/main/java/<包名>/", L10n.tr(this,
                "插件源码的真实完整路径，Java 文件按包名分目录存放",
                "外掛原始碼的真實完整路徑，Java 檔案依包名分目錄存放",
                "Real path of plugin sources; Java files follow the package name"), p));
        col.addView(tree);
        col.addView(Ui.spacer(this, 4));

        /* 主软件 / 精简版对照 */
        Pages.sectionTitle(this, p, col, L10n.tr(this, "主软件与精简版", "主軟體與精簡版", "Main app & lite"));
        LinearLayout mods = Pages.card(this, p);
        for (int i = 0; i < MODULES.length; i++) {
            if (i > 0) mods.addView(divider());
            mods.addView(moduleRow(MODULES[i], p));
        }
        col.addView(mods);
        col.addView(Ui.spacer(this, 4));

        /* 主软件功能源码索引 */
        Pages.sectionTitle(this, p, col, L10n.tr(this, "主软件功能源码索引", "主軟體功能原始碼索引", "Main-app source index"));
        TextView srcHint = Ui.tv(this, L10n.tr(this,
                "文件名 → 对应功能或样式；完整路径与逐插件说明见仓库 docs/CODE_MAP.md",
                "檔案名 → 對應功能或樣式；完整路徑與逐外掛說明見倉庫 docs/CODE_MAP.md",
                "File name → feature or style; full paths and per-plugin notes are in docs/CODE_MAP.md"),
                12, p.textSub);
        srcHint.setLineSpacing(Ui.dp(this, 3), 1f);
        srcHint.setPadding(Ui.dp(this, 2), 0, 0, Ui.dp(this, 8));
        col.addView(srcHint);
        LinearLayout src = Pages.card(this, p);
        for (int i = 0; i < SOURCE_INDEX.length; i++) {
            if (i > 0) src.addView(divider());
            src.addView(sourceRow(SOURCE_INDEX[i], p));
        }
        col.addView(src);
        col.addView(Ui.spacer(this, 4));

        /* 插件对照 */
        Pages.sectionTitle(this, p, col, L10n.tr(this, "插件对照（" + PLUGINS.length + " 个）", "外掛對照（" + PLUGINS.length + " 個）", "Plugins (" + PLUGINS.length + ")"));
        TextView pluginHint = Ui.tv(this, L10n.tr(this,
                "中文名 · 英文名 · 完整路径，路径均相对于仓库根目录",
                "中文名 · 英文名 · 完整路徑，路徑均相對於倉庫根目錄",
                "Chinese name · English name · full path, relative to the repository root"),
                12, p.textSub);
        pluginHint.setPadding(Ui.dp(this, 2), 0, 0, Ui.dp(this, 8));
        col.addView(pluginHint);
        LinearLayout plugins = Pages.card(this, p);
        for (int i = 0; i < PLUGINS.length; i++) {
            if (i > 0) plugins.addView(divider());
            plugins.addView(pluginRow(PLUGINS[i], p));
        }
        col.addView(plugins);
        col.addView(Ui.spacer(this, 4));

        /* 其他说明：这行字连点十下是隐藏入口，平时谁都看不出来 */
        int titleStart = col.getChildCount();
        Pages.sectionTitle(this, p, col, L10n.tr(this, "其他说明", "其他說明", "Notes"));
        for (int i = titleStart; i < col.getChildCount(); i++) attachSecret(col.getChildAt(i));
        LinearLayout notes = Pages.card(this, p);
        notes.addView(noteLine(L10n.tr(this,
                "超过 100MB 的文件以分卷存放，构建前先运行 restore-blobs.sh 还原并做 SHA-256 校验。",
                "超過 100MB 的檔案以分卷存放，建置前先執行 restore-blobs.sh 還原並做 SHA-256 校驗。",
                "Files over 100MB are split into parts; run restore-blobs.sh before building, it verifies SHA-256."), p));
        notes.addView(divider());
        notes.addView(noteLine(L10n.tr(this,
                "仓库不含签名密钥与已发布安装包，编译前请换成自己的 keystore。",
                "倉庫不含簽章金鑰與已發布安裝包，編譯前請換成自己的 keystore。",
                "No signing keys or released APKs are stored; use your own keystore before building."), p));
        col.addView(notes);
        col.addView(Ui.spacer(this, 24));

        FrameLayout contentHost = new FrameLayout(this);
        int screenW = getResources().getDisplayMetrics().widthPixels;
        int maxW = cfg.maxW > 0 ? Ui.dp(this, cfg.maxW) : screenW;
        int colW = Math.min(Math.max(1, screenW - Ui.dp(this, cfg.pad * 2)), maxW);
        FrameLayout.LayoutParams colLp = new FrameLayout.LayoutParams(
                colW, ViewGroup.LayoutParams.WRAP_CONTENT);
        colLp.gravity = Gravity.CENTER_HORIZONTAL;
        contentHost.addView(col, colLp);
        sv.addView(contentHost, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        root.addView(sv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (glass) GlassPageCapture.attach(sv);
        return root;
    }

    /** 给「其他说明」这行字挂连点：十下之后要么进管理层，要么让你选激活文件。 */
    private void attachSecret(View v) {
        if (v == null) return;
        v.setClickable(true);
        v.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View x) {
                long now = System.currentTimeMillis();
                if (now - secretLast > 4000L) secretTaps = 0;
                secretLast = now;
                secretTaps++;
                if (secretTaps < 10) return;
                secretTaps = 0;
                if (com.clearblue.furrygamehub.data.Mgmt.on(OpenSourceActivity.this)) {
                    com.clearblue.furrygamehub.page.MgmtActivity.open(OpenSourceActivity.this);
                    return;
                }
                pickKeyFile();
            }
        });
    }

    private void pickKeyFile() {
        try {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            startActivityForResult(i, REQ_KEY);
        } catch (Throwable t) {
            Toast.makeText(this, L10n.tr(this, "这台设备没有文件选择器", "這台裝置沒有檔案選擇器",
                    "No file picker on this device"), Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_KEY || res != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        byte[] raw = null;
        InputStream in = null;
        try {
            in = getContentResolver().openInputStream(uri);
            if (in != null) {
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) > 0) {
                    bo.write(buf, 0, n);
                    if (bo.size() > 256 * 1024) break;
                }
                raw = bo.toByteArray();
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "OpenSourceActivity"); } finally {
            try { if (in != null) in.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "OpenSourceActivity"); }
        }
        if (com.clearblue.furrygamehub.data.Mgmt.activate(this, raw)) {
            Toast.makeText(this, L10n.tr(this, "管理层已激活 · 设置里多了「管理层」",
                            "管理層已啟用 · 設定裡多了「管理層」",
                            "Management unlocked · a settings entry was added"),
                    Toast.LENGTH_LONG).show();
            com.clearblue.furrygamehub.page.MgmtActivity.open(this);
        } else {
            Toast.makeText(this, L10n.tr(this, "这个文件不对，或者被改动过", "這個檔案不對，或者被改動過",
                    "That file is not valid or has been modified"), Toast.LENGTH_LONG).show();
        }
    }

    /** 目录行：路径（等宽感）+ 说明。 */
    private View treeRow(String path, String desc, Palette p) {
        LinearLayout box = Ui.col(this);
        box.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 12));
        TextView t = Ui.tv(this, path, 13.5f, p.primary, true);
        t.setTextIsSelectable(true);
        box.addView(t);
        TextView d = Ui.tv(this, desc, 12, p.textSub);
        d.setLineSpacing(Ui.dp(this, 4), 1f);
        d.setPadding(0, Ui.dp(this, 6), 0, 0);
        box.addView(d);
        return box;
    }

    /** 主软件 / 精简版行：中文名 + 英文名，包名与路径。 */
    private View moduleRow(String[] m, Palette p) {
        LinearLayout box = Ui.col(this);
        box.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 12));
        box.addView(Ui.tv(this, m[0] + " · " + m[1], 14, p.text, true));
        TextView pkg = Ui.tv(this, L10n.tr(this, "包名：", "套件名：", "Package: ") + m[2], 12, p.textSub);
        pkg.setTextIsSelectable(true);
        pkg.setPadding(0, Ui.dp(this, 6), 0, 0);
        box.addView(pkg);
        TextView path = Ui.tv(this, L10n.tr(this, "路径：", "路徑：", "Path: ") + m[3], 12, p.textSub);
        path.setTextIsSelectable(true);
        path.setPadding(0, Ui.dp(this, 3), 0, 0);
        box.addView(path);
        return box;
    }

    /** 主软件源码索引行：文件/目录 + 功能说明。 */
    private View sourceRow(String[] row, Palette p) {
        LinearLayout box = Ui.col(this);
        box.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 12));
        TextView file = Ui.tv(this, row[0], 13.5f, p.primary, true);
        file.setTextIsSelectable(true);
        box.addView(file);
        TextView desc = Ui.tv(this, row[1], 12, p.textSub);
        desc.setLineSpacing(Ui.dp(this, 4), 1f);
        desc.setPadding(0, Ui.dp(this, 6), 0, 0);
        box.addView(desc);
        return box;
    }

    /** 插件行：中文名 + 英文名，applicationId、源码入口与完整路径。 */
    private View pluginRow(String[] pl, Palette p) {
        LinearLayout box = Ui.col(this);
        box.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 12));
        box.addView(Ui.tv(this, pl[0] + " · " + pl[1], 14, p.text, true));
        String entry = pl[4].startsWith(".") ? pl[3] + pl[4] : pl[4];
        TextView id = Ui.tv(this, L10n.tr(this, "应用 ID：", "應用 ID：", "App ID: ") + pl[2]
                + "\n" + L10n.tr(this, "源码入口：", "原始碼入口：", "Source entry: ") + entry, 12, p.textSub);
        id.setLineSpacing(Ui.dp(this, 3), 1f);
        id.setPadding(0, Ui.dp(this, 6), 0, 0);
        id.setTextIsSelectable(true);
        box.addView(id);
        String path = "plugins/" + pl[1] + "/app/src/main/java/"
                + entry.replace('.', '/') + ".java";
        TextView pathV = Ui.tv(this, path, 12, p.textSub);
        pathV.setTextIsSelectable(true);
        pathV.setPadding(0, Ui.dp(this, 4), 0, 0);
        box.addView(pathV);
        return box;
    }

    private View noteLine(String text, Palette p) {
        TextView t = Ui.tv(this, text, 12.5f, p.textSub);
        t.setLineSpacing(Ui.dp(this, 4), 1f);
        t.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 12));
        return t;
    }

    private View divider() {
        View v = new View(this);
        v.setBackgroundColor(p.primary);
        v.setAlpha(0.10f);
        v.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 0.6f)));
        return v;
    }

    private void applySystemBarInsets(final View v) {
        v.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override public WindowInsets onApplyWindowInsets(View view, WindowInsets insets) {
                int top, bottom, left, right;
                if (Build.VERSION.SDK_INT >= 30) {
                    Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
                    top = bars.top;
                    bottom = bars.bottom;
                    left = bars.left;
                    right = bars.right;
                } else {
                    top = insets.getSystemWindowInsetTop();
                    bottom = insets.getSystemWindowInsetBottom();
                    left = insets.getSystemWindowInsetLeft();
                    right = insets.getSystemWindowInsetRight();
                }
                view.setPadding(Math.max(0, left), Math.max(0, top),
                        Math.max(0, right), Math.max(0, bottom));
                return insets;
            }
        });
        v.requestApplyInsets();
    }
}
