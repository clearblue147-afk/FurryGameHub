package com.clearblue.filemanager;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 文件管理插件的主界面：一条路径栏 + 分类筛选 + 文件列表 + 多选操作条。
 * 与主软件完全独立——自己的配色取自同一套调色板，但设置、收藏、剪贴板都只存在本插件里。
 */
public class MainActivity extends Activity {

    private Palette p;

    /** 回收站 / 其它临时弹层，用来在异步回调里关掉。 */
    private static final int REQ_TREE = 9001;
    private AlertDialog dialogRef;
    private FrameLayout rootView;

    /** 打开过哪些文件，最多记 20 条。 */
    private File dir;
    /** 当前分类筛选：CAT_ALL 表示看整个目录。 */
    private int category = Files.CAT_ALL;
    /** 排序方式与方向。 */
    private int sort = Files.SORT_NAME;
    private boolean asc = true;
    private boolean showHidden = false;
    /** 搜索关键字（非空时列表换成搜索结果）。 */
    private String query = "";
    /** 正在显示的行。 */
    private final List<File> rows = new ArrayList<File>();
    /** 多选集合。 */
    private final Set<File> selected = new LinkedHashSet<File>();
    /** 剪贴板：待复制 / 待移动的条目。 */
    private final List<File> clip = new ArrayList<File>();
    private boolean clipCut = false;

    private boolean loading = false;
    private String status = "";

    private TextView statusView;
    private TextView pathView;
    private TextView chipView;
    private TextView selectTitle;
    private LinearLayout listBox;
    private LinearLayout selectionBar;
    private LinearLayout actionRow;
    private EditText searchBox;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        
        SpringStyle.install(this);
if (LocaleHelper.applyIntent(this, getIntent())) { recreate(); return; }
        try {
            rikka.shizuku.Shizuku.addRequestPermissionResultListener(permListener);
        } catch (Throwable ignored) {
        }
        installCrashLogger();
        applyTheme();
        dir = Files.root();
        File pendingOpen = null;
        String startPath = getIntent() == null ? null : getIntent().getStringExtra("fgh_path");
        if (startPath != null && !startPath.isEmpty()) {
            File start = new File(startPath);
            if (start.isDirectory()) dir = start;
            else if (start.isFile()) { dir = start.getParentFile(); pendingOpen = start; }
        }
        status = getString(R.string.status_idle);
        try {
            refresh();
            if (pendingOpen != null && pendingOpen.exists()) openWith(pendingOpen);
        } catch (Throwable t) {
            /* 任何机型上的意外都别让插件直接闪退：换成一张能看懂的提示页 */
            showFallback(t);
            return;
        }
        askPermissionIfNeeded();
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        String path = intent == null ? null : intent.getStringExtra("fgh_path");
        if (path == null || path.isEmpty()) return;
        File f = new File(path);
        File pending = null;
        if (f.isDirectory()) dir = f;
        else if (f.isFile()) { dir = f.getParentFile(); pending = f; }
        try {
            refresh();
            if (pending != null && pending.exists()) openWith(pending);
        } catch (Throwable ignored) {}
    }

    /** 记一份崩溃日志到插件自己的目录，方便出问题时定位（不涉及主软件）。 */
    private void installCrashLogger() {
        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            @Override
            public void uncaughtException(Thread t, Throwable e) {
                try {
                    File dir = new File(getFilesDir(), "crash");
                    if (!dir.exists()) dir.mkdirs();
                    File f = new File(dir, "crash-" + System.currentTimeMillis() + ".txt");
                    java.io.PrintWriter w = new java.io.PrintWriter(
                            new java.io.OutputStreamWriter(new java.io.FileOutputStream(f), "UTF-8"));
                    w.println("thread=" + t.getName());
                    e.printStackTrace(w);
                    w.close();
                } catch (Throwable ignored) {
                }
                if (prev != null) prev.uncaughtException(t, e);
            }
        });
    }

    /** 出错时的兜底页：说明发生了什么，并给「重试」与「去授权」。 */
    private void showFallback(Throwable t) {
        try {
            p = Palette.of(this);
        } catch (Throwable ignored) {
        }
        LinearLayout col = Ui.col(this);
        Ui.pad(col, this, 20, 40, 20, 20);
        col.addView(Ui.tv(this, getString(R.string.app_name), 20, p.text, true));
        col.addView(Ui.spacer(this, 10));
        col.addView(Ui.tv(this, getString(R.string.fallback_message), 13.5f, p.textSub));
        col.addView(Ui.spacer(this, 10));
        final String detail = t.getClass().getSimpleName() + ": " + t.getMessage();
        TextView d = Ui.tv(this, detail, 12, p.textSub);
        d.setTextIsSelectable(true);
        col.addView(d);
        col.addView(Ui.spacer(this, 16));
        TextView retry = Ui.tv(this, getString(R.string.fallback_retry), 14, p.onPrimary, true);
        Ui.pad(retry, this, 16, 12, 16, 12);
        retry.setBackground(Ui.bg(this, p.primary, 12));
        retry.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                refresh();
                askPermissionIfNeeded();
            }
        });
        col.addView(retry);
        setContentView(col);
    }

    /** 缺权限就向用户索要：旧系统弹系统授权框，新系统去「所有文件访问」页面。 */
    private void askPermissionIfNeeded() {
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                if (!hasPermission() && !LocaleHelper.askedPermission(this)) {
                    LocaleHelper.setAskedPermission(this, true);
                    showPermissionSheet();
                }
                return;
            }
            if (checkCallingOrSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    != PackageManager.PERMISSION_GRANTED) {
                if (LocaleHelper.askedPermission(this)) return;
                LocaleHelper.setAskedPermission(this, true);
                requestPermissions(new String[]{
                        android.Manifest.permission.READ_EXTERNAL_STORAGE,
                        android.Manifest.permission.WRITE_EXTERNAL_STORAGE}, 101);
            }
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        if (code == 101) {
            status = getString(hasPermission() ? R.string.status_perm_ok : R.string.status_perm_denied);
            refresh();
        }
    }

    private void applyTheme() {
        String t = LocaleHelper.theme(this);
        boolean dark;
        if ("dark".equals(t)) dark = true;
        else if ("light".equals(t)) dark = false;
        else dark = Palette.systemDark(this);
        setTheme(dark ? R.style.Theme_FM_Dark : R.style.Theme_FM_Light);
    }

    private void refresh() {
        p = Palette.of(this);
        setContentView(build());
        reload();
    }

    /** 只重建列表与底栏，不动整页（滚动位置和输入框都保住）。 */
    private void refreshListOnly() {
        if (listBox == null) return;
        listBox.removeAllViews();
        fillList();
    }

    // ---------- 页面骨架 ----------

    private View build() {
        FrameLayout root = new FrameLayout(this);
        rootView = root;
        root.setBackgroundColor(p.bg);

        LinearLayout page = Ui.col(this);
        root.addView(page, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        page.addView(header(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        page.addView(pathBar(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        page.addView(categoryBar(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout body = Ui.col(this);
        Ui.pad(body, this, 14, 8, 14, 16);
        body.addView(actionBar());
        listBox = Ui.col(this);
        body.addView(listBox, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        ScrollView sv = Ui.scroll(this);
        sv.addView(body, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        boolean land = getResources().getConfiguration().orientation
                == android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        if (land) {
            /* 横屏别把一整排卡片拉成超宽条：限宽后居中 */
            LinearLayout holder = Ui.col(this);
            holder.setGravity(Gravity.CENTER_HORIZONTAL);
            holder.addView(sv, new LinearLayout.LayoutParams(
                    Ui.dp(this, 620), 0, 1f));
            page.addView(holder, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        } else {
            page.addView(sv, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        }

        page.addView(bottomBar(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        Anim.appearOnScroll(listBox, LocaleHelper.animFactor(this));
        return root;
    }

    /** 页头：图标 + 名称 + 可用空间。 */
    private View header() {
        LinearLayout row = Ui.row(this);
        Ui.pad(row, this, 14, 10, 14, 10);

        FrameLayout icon = new FrameLayout(this);
        icon.setBackground(Ui.bg(this, p.primary, 11));
        GlyphView g = new GlyphView(this);
        g.setGlyph(GlyphView.FOLDER);
        g.setTint(p.onPrimary);
        icon.addView(g, new FrameLayout.LayoutParams(Ui.dp(this, 22), Ui.dp(this, 22), Gravity.CENTER));
        row.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 36), Ui.dp(this, 36)));
        row.addView(Ui.hspacer(this, 11));

        LinearLayout titles = Ui.col(this);
        titles.addView(Ui.tv(this, getString(R.string.app_name), 19, p.text, true));
        titles.addView(Ui.tv(this, getString(R.string.plugin_subtitle), 11.5f, p.textSub));
        row.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        chipView = Ui.tv(this, headerChip(), 12, p.chipText, true);
        Ui.pad(chipView, this, 12, 6, 12, 6);
        chipView.setBackground(Ui.bg(this, p.chipBg, 20));
        chipView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!hasPermission()) showPermissionSheet();
            }
        });
        row.addView(chipView);
        return row;
    }

    private String headerChip() {
        if (!hasPermission()) return getString(R.string.chip_no_perm);
        long[] sp = Files.space();
        return getString(R.string.chip_free, Files.human(sp[1]));
    }

    /** 路径栏：回上一级 / 根 / 当前路径 / 收藏当前位置。 */
    private View pathBar() {
        LinearLayout wrap = Ui.col(this);
        wrap.setBackgroundColor(p.surface);
        wrap.addView(Ui.divider(this, p));

        LinearLayout row = Ui.row(this);
        Ui.pad(row, this, 12, 8, 12, 8);

        row.addView(iconButton(GlyphView.UP, getString(R.string.action_up), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                up();
            }
        }));
        row.addView(Ui.hspacer(this, 6));
        row.addView(iconButton(GlyphView.HOME, getString(R.string.action_root), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                navigate(Files.root());
            }
        }));
        row.addView(Ui.hspacer(this, 10));

        pathView = Ui.tv(this, "", 12.5f, p.textSub);
        pathView.setSingleLine(true);
        pathView.setEllipsize(android.text.TextUtils.TruncateAt.START);
        row.addView(pathView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        row.addView(iconButton(GlyphView.STAR, getString(R.string.cat_fav), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleFavorite();
            }
        }));
        row.addView(iconButton(GlyphView.SORT, getString(R.string.action_tools), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                ToolsActivity.start(MainActivity.this, dir);
            }
        }));
        row.addView(iconButton(GlyphView.REFRESH, getString(R.string.action_refresh), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                reload();
            }
        }));
        wrap.addView(row);
        wrap.addView(Ui.divider(this, p));
        return wrap;
    }

    private View iconButton(int glyph, CharSequence desc, View.OnClickListener l) {
        FrameLayout box = new FrameLayout(this);
        GlyphView g = new GlyphView(this);
        g.setGlyph(glyph);
        g.setTint(p.primary);
        box.addView(g, new FrameLayout.LayoutParams(Ui.dp(this, 20), Ui.dp(this, 20), Gravity.CENTER));
        box.setContentDescription(desc);
        Ui.clickable(this, box, p, 12);
        box.setOnClickListener(l);
        box.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 38), Ui.dp(this, 38)));
        return box;
    }

    /** 分类筛选条：全部 / 图片 / 视频 / 音频 / 文档 / 安装包 / 压缩包 / 收藏。 */
    private View categoryBar() {
        int[] cats = {Files.CAT_ALL, Files.CAT_IMAGE, Files.CAT_VIDEO, Files.CAT_AUDIO,
                Files.CAT_DOC, Files.CAT_APK, Files.CAT_ZIP, Files.CAT_FAV};
        int[] labels = {R.string.cat_all, R.string.cat_image, R.string.cat_video, R.string.cat_audio,
                R.string.cat_doc, R.string.cat_apk, R.string.cat_zip, R.string.cat_fav};

        HorizontalScrollView strip = new HorizontalScrollView(this);
        strip.setHorizontalScrollBarEnabled(false);
        strip.setBackgroundColor(p.surface);

        LinearLayout chips = Ui.row(this);
        Ui.pad(chips, this, 12, 6, 12, 10);
        for (int i = 0; i < cats.length; i++) {
            final int cat = cats[i];
            boolean on = category == cat;
            TextView chip = Ui.tv(this, getString(labels[i]), 13, on ? p.onPrimary : p.chipText, on);
            Ui.pad(chip, this, 14, 7, 14, 7);
            chip.setBackground(Ui.bg(this, on ? p.primary : p.chipBg, 18));
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (category == cat) return;
                    category = cat;
                    selected.clear();
                    refresh();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = Ui.dp(this, 8);
            chips.addView(chip, lp);
        }
        strip.addView(chips, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return strip;
    }

    /** 工具行：搜索框 + 排序 + 新建 + 显示隐藏 + 粘贴。 */
    private View actionBar() {
        LinearLayout col = Ui.col(this);

        LinearLayout searchRow = Ui.row(this);
        LinearLayout field = Ui.row(this);
        field.setBackground(Ui.bg(this, p.surfaceAlt, 14));
        Ui.pad(field, this, 12, 0, 6, 0);
        GlyphView glass = new GlyphView(this);
        glass.setGlyph(GlyphView.SEARCH);
        glass.setTint(p.textSub);
        field.addView(glass, new LinearLayout.LayoutParams(Ui.dp(this, 18), Ui.dp(this, 18)));
        field.addView(Ui.hspacer(this, 8));

        searchBox = new TrEditText(this);
        searchBox.setBackground(null);
        searchBox.setSingleLine(true);
        searchBox.setTextSize(13.5f);
        searchBox.setTextColor(p.text);
        searchBox.setHintTextColor(p.textSub);
        searchBox.setHint(getString(R.string.action_search_hint));
        searchBox.setText(query);
        searchBox.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                query = s.toString();
                if (query.trim().length() == 0) reload();
                else doSearch();
            }
        });
        field.addView(searchBox, new LinearLayout.LayoutParams(0, Ui.dp(this, 38), 1f));
        searchRow.addView(field, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        searchRow.addView(Ui.hspacer(this, 6));
        TextView menu = Ui.tv(this, "≡", 20, p.text, true);
        menu.setGravity(Gravity.CENTER);
        menu.setBackground(Ui.bg(this, p.surfaceAlt, 12));
        menu.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), 0);
        menu.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { showToolsDrawer(); }
        });
        searchRow.addView(menu, new LinearLayout.LayoutParams(
                Ui.dp(this, 38), Ui.dp(this, 38)));
        searchRow.addView(Ui.hspacer(this, 6));
        searchRow.addView(iconButton(GlyphView.SORT, getString(R.string.action_sort), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showSortSheet();
            }
        }));
        col.addView(searchRow);

        // 常用动作直接放出来；压缩、批量重命名、回收站、隐藏文件仍收在侧边栏
        LinearLayout quick = Ui.row(this);
        Ui.pad(quick, this, 2, 8, 2, 2);
        quick.addView(smallChip(GlyphView.FOLDER, "新建文件夹", new View.OnClickListener() {
            @Override public void onClick(View v) { showNewFolder(); }
        }));
        quick.addView(smallChip(GlyphView.FILE, "新建文件", new View.OnClickListener() {
            @Override public void onClick(View v) { showNewFile(); }
        }));
        quick.addView(smallChip(GlyphView.COPY, "粘贴", new View.OnClickListener() {
            @Override public void onClick(View v) { paste(); }
        }));
        HorizontalScrollView qs = new HorizontalScrollView(this);
        qs.setHorizontalScrollBarEnabled(false);
        qs.addView(quick);
        col.addView(qs);

        return col;
    }

    /** 工具全部收进左侧抽屉，主页只留搜索和排序，避免一排 chips 把页面撑乱。 */
    private void showToolsDrawer() {
        if (rootView == null) return;
        final FrameLayout layer = new FrameLayout(this);
        View scrim = new View(this);
        scrim.setBackgroundColor(0x88000000);
        scrim.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { rootView.removeView(layer); }
        });
        layer.addView(scrim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout panel = Ui.col(this);
        panel.setBackground(Ui.bg(this, p.surface, 0));
        Ui.pad(panel, this, 16, 20, 16, 18);
        panel.setClickable(true);
        panel.addView(Ui.tv(this, "工具", 18, p.text, true));
        panel.addView(Ui.tv(this, "收起在这里，不占主页", 11.5f, p.textSub));
        panel.addView(Ui.spacer(this, 10));

        addDrawerItem(panel, "新建文件夹", new Runnable() {
            @Override public void run() { showNewFolder(); }
        });
        addDrawerItem(panel, "新建文件", new Runnable() {
            @Override public void run() { showNewFile(); }
        });
        addDrawerItem(panel, "存储概览", new Runnable() {
            @Override public void run() {
                new android.app.AlertDialog.Builder(MainActivity.this)
                        .setView(overviewCard())
                        .setPositiveButton("关闭", null).show();
            }
        });
        addDrawerItem(panel, "压缩选中", new Runnable() {
            @Override public void run() { compressSelected(); }
        });
        addDrawerItem(panel, "批量重命名", new Runnable() {
            @Override public void run() { showBatchRename(); }
        });
        addDrawerItem(panel, "回收站", new Runnable() {
            @Override public void run() { showTrash(); }
        });
        addDrawerItem(panel, showHidden ? "隐藏文件：已显示" : "隐藏文件：未显示", new Runnable() {
            @Override
            public void run() {
                showHidden = !showHidden;
                status = showHidden ? getString(R.string.status_hidden_on)
                        : getString(R.string.status_hidden_off);
                refresh();
            }
        });
        addDrawerItem(panel, "粘贴", new Runnable() {
            @Override public void run() { paste(); }
        });
        if (selected.size() > 0 || selectMode()) {
            addDrawerItem(panel, "全选", new Runnable() {
                @Override public void run() { selectAll(); }
            });
        }
        addDrawerItem(panel, "申请 Android/data 访问", new Runnable() {
            @Override public void run() { requestAndroidData(); }
        });

        panel.addView(Ui.spacer(this, 8));
        panel.addView(Ui.tv(this, "Android 11 起系统禁止第三方应用直接读写 Android/data，"
                + "这里会尝试用系统的目录选择器授权；选不到就只能靠 root 或 Shizuku。",
                11, p.textSub));

        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(
                Ui.dp(this, 278), ViewGroup.LayoutParams.MATCH_PARENT);
        layer.addView(panel, plp);
        panel.setTranslationX(-Ui.dp(this, 290));
        layer.setAlpha(0f);
        rootView.addView(layer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        layer.animate().alpha(1f).setDuration(180).start();
        panel.animate().translationX(0).setDuration(260)
                .setInterpolator(new android.view.animation.DecelerateInterpolator(1.4f)).start();
    }

    private void addDrawerItem(LinearLayout panel, String label, final Runnable action) {
        TextView row = Ui.tv(this, label, 14.5f, p.text);
        row.setPadding(Ui.dp(this, 4), Ui.dp(this, 13), Ui.dp(this, 4), Ui.dp(this, 13));
        row.setBackground(Ui.bg(this, p.surfaceAlt, 10));
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                // 先收起抽屉，再执行，避免对话框被压在抽屉下面
                View layer = (View) v.getParent().getParent();
                if (rootView != null) rootView.removeView(layer);
                action.run();
            }
        });
        panel.addView(row);
    }

    /** 尝试用系统目录选择器拿 Android/data；Android 11+ 多半选不到，会明确提示。 */
    private void requestAndroidData() {
        // 装了 Shizuku 且服务在跑，就在本页直接读 Android/data，不再跳单独的浏览页
        try {
            if (rikka.shizuku.Shizuku.pingBinder()) {
                if (ShizukuFs.ready()) {
                    openAndroidData();
                } else {
                    rikka.shizuku.Shizuku.requestPermission(3001);
                    Tr.toast(this, "请在弹出的窗口里给 Shizuku 授权", Toast.LENGTH_SHORT).show();
                }
                return;
            }
        } catch (Throwable ignored) {
        }
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try {
            startActivityForResult(i, REQ_TREE);
        } catch (Throwable t) {
            Tr.toast(this, "系统没有目录选择器", Toast.LENGTH_SHORT).show();
        }
    }

    private void openAndroidData() {
        File base = Files.root();
        if (base == null) base = new File("/storage/emulated/0");
        File target = new File(base, "Android/data");
        if (!target.exists()) {
            Tr.toast(this, "这台设备没有 Android/data 目录", Toast.LENGTH_SHORT).show();
            return;
        }
        category = Files.CAT_ALL;
        query = "";
        if (searchBox != null) searchBox.setText("");
        navigate(target);
    }

    @Override
    protected void onDestroy() {
        try {
            rikka.shizuku.Shizuku.removeRequestPermissionResultListener(permListener);
        } catch (Throwable ignored) {
        }
        super.onDestroy();
    }

    private final rikka.shizuku.Shizuku.OnRequestPermissionResultListener permListener =
            new rikka.shizuku.Shizuku.OnRequestPermissionResultListener() {
                @Override
                public void onRequestPermissionResult(int id, int result) {
                    if (id == 3001
                            && result == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                        runOnUiThread(new Runnable() {
                            @Override public void run() { openAndroidData(); }
                        });
                    }
                }
            };

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_TREE || resultCode != RESULT_OK || data == null) return;
        Uri uri = data.getData();
        if (uri == null) return;
        try {
            getContentResolver().takePersistableUriPermission(uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            getSharedPreferences("fm", MODE_PRIVATE).edit()
                    .putString("android_data_uri", uri.toString()).apply();
            Tr.toast(this, "已拿到目录授权，但 Android/data 通常仍需 root 才能完整读写",
                    Toast.LENGTH_LONG).show();
        } catch (Throwable t) {
            Tr.toast(this, "系统拒绝授权 Android/data，这是 Android 11+ 的限制",
                    Toast.LENGTH_LONG).show();
        }
    }

    private View smallChip(int glyph, CharSequence label, View.OnClickListener l) {
        LinearLayout chip = Ui.row(this);
        chip.setBackground(Ui.bg(this, p.chipBg, 16));
        Ui.pad(chip, this, 10, 6, 12, 6);
        GlyphView g = new GlyphView(this);
        g.setGlyph(glyph);
        g.setTint(p.chipText);
        chip.addView(g, new LinearLayout.LayoutParams(Ui.dp(this, 15), Ui.dp(this, 15)));
        chip.addView(Ui.hspacer(this, 6));
        chip.addView(Ui.tv(this, label, 12.5f, p.chipText));
        Ui.clickable(this, chip, p, 16);
        chip.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = Ui.dp(this, 8);
        chip.setLayoutParams(lp);
        return chip;
    }

    /** 底栏：多选时给操作条，否则给最近操作与快捷入口。 */
    private View bottomBar() {
        LinearLayout bar = Ui.col(this);
        bar.setBackgroundColor(p.surface);
        bar.addView(Ui.divider(this, p));

        statusView = Ui.tv(this, status, 12.5f, p.text, true);
        statusView.setSingleLine(true);
        statusView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        Ui.pad(statusView, this, 14, 9, 14, 9);
        bar.addView(statusView);

        selectionBar = buildSelectionBar();
        bar.addView(selectionBar);
        selectionBar.setVisibility(selectMode() ? View.VISIBLE : View.GONE);
        statusView.setVisibility(selectMode() ? View.GONE : View.VISIBLE);
        return bar;
    }

    private LinearLayout buildSelectionBar() {
        LinearLayout wrap = Ui.col(this);
        wrap.setBackgroundColor(p.surface);

        LinearLayout head = Ui.row(this);
        Ui.pad(head, this, 14, 4, 14, 4);
        selectTitle = Ui.tv(this, getString(R.string.select_title, selected.size()), 13, p.primary, true);
        head.addView(selectTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView cancel = Ui.tv(this, getString(R.string.action_cancel), 13, p.textSub);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                clearSelection();
                refreshListOnly();
                updateSelectionBar();
            }
        });
        head.addView(cancel);
        wrap.addView(head);

        LinearLayout tools = Ui.row(this);
        Ui.pad(tools, this, 12, 0, 12, 8);
        tools.addView(smallChip(GlyphView.COPY, getString(R.string.action_copy), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setClip(false);
            }
        }));
        tools.addView(smallChip(GlyphView.MOVE, getString(R.string.action_move), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setClip(true);
            }
        }));
        tools.addView(smallChip(GlyphView.SHARE, getString(R.string.action_share), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                shareSelected();
            }
        }));
        tools.addView(smallChip(GlyphView.RENAME, getString(R.string.action_rename), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showRename();
            }
        }));
        tools.addView(smallChip(GlyphView.INFO, getString(R.string.action_info), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (selected.size() == 1) showInfo(selected.iterator().next());
            }
        }));
        tools.addView(smallChip(GlyphView.TRASH, getString(R.string.action_delete), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmDelete();
            }
        }));
        HorizontalScrollView strip = new HorizontalScrollView(this);
        strip.setHorizontalScrollBarEnabled(false);
        strip.addView(tools, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        wrap.addView(strip);
        return wrap;
    }

    // ---------- 数据 ----------

    /** 有没有拿到「管理所有文件」/读写存储的权限。 */
    private boolean hasPermission() {
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                return Environment.isExternalStorageManager();
            } catch (Throwable t) {
                /* 少数环境（含自检框架）不支持这个判断，退回看目录能不能读 */
                return dir != null && dir.canRead();
            }
        }
        int r = checkCallingOrSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE);
        return r == PackageManager.PERMISSION_GRANTED || dir != null;
    }

    private boolean selectMode() {
        return !selected.isEmpty();
    }

    private void clearSelection() {
        selected.clear();
    }

    private void updateSelectionBar() {
        if (selectionBar == null) return;
        selectionBar.setVisibility(selectMode() ? View.VISIBLE : View.GONE);
        if (statusView != null && !selectMode()) statusView.setVisibility(View.VISIBLE);
        if (statusView != null && selectMode()) statusView.setVisibility(View.GONE);
        if (selectTitle != null) {
            selectTitle.setText(getString(R.string.select_title, selected.size()));
        }
    }

    private void selectAll() {
        selected.clear();
        for (File f : rows) selected.add(f);
        refreshListOnly();
        updateSelectionBar();
        status = getString(R.string.status_selected, selected.size());
        if (statusView != null) statusView.setText(status);
    }

    /** 重新读当前目录 / 分类 / 搜索。全部 IO 放到后台，回主线程再摆界面。 */
    private void reload() {
        if (dir == null) dir = Files.root();
        if (pathView != null) pathView.setText(displayPath());
        if (chipView != null) chipView.setText(headerChip());
        loading = true;
        status = getString(R.string.status_loading);
        if (statusView != null) statusView.setText(status);

        final File target = dir;
        final int cat = category;
        final String q = query;
        final boolean hidden = showHidden;
        final int order = sort;
        final boolean ascending = asc;

        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<File> data = new ArrayList<File>();
                if (q != null && q.trim().length() > 0) {
                    data.addAll(Files.search(target, q, hidden, 400));
                    Files.sort(data, order, ascending);
                } else if (cat == Files.CAT_FAV) {
                    List<String> favs = LocaleHelper.favorites(MainActivity.this);
                    for (String path : favs) {
                        File f = new File(path);
                        if (f.exists()) data.add(f);
                    }
                } else if (cat == Files.CAT_ALL) {
                    if (ShizukuFs.inside(target) && ShizukuFs.ready()) {
                        data.addAll(ShizukuFs.list(target));
                        Files.sort(data, order, ascending);
                    } else {
                        data.addAll(Files.list(target, hidden, order));
                        if (!ascending) Files.sort(data, order, false);
                    }
                } else {
                    List<File> all = new ArrayList<File>();
                    collectByCategory(target, cat, hidden, all, 0);
                    data.addAll(all);
                    Files.sort(data, order, ascending);
                }
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        rows.clear();
                        rows.addAll(data);
                        loading = false;
                        if (q != null && q.trim().length() > 0) {
                            status = data.isEmpty()
                                    ? getString(R.string.status_search_none)
                                    : getString(R.string.status_search, displayPath(), data.size());
                        } else if (cat == Files.CAT_ALL) {
                            status = data.isEmpty()
                                    ? getString(R.string.status_empty) : getString(R.string.status_idle);
                        } else {
                            status = getString(R.string.status_search, catName(cat), data.size());
                        }
                        if (statusView != null) statusView.setText(status);
                        refreshListOnly();
                        updateSelectionBar();
                    }
                });
            }
        }, "fm-load").start();
    }

    private String catName(int cat) {
        switch (cat) {
            case Files.CAT_IMAGE: return getString(R.string.cat_image);
            case Files.CAT_VIDEO: return getString(R.string.cat_video);
            case Files.CAT_AUDIO: return getString(R.string.cat_audio);
            case Files.CAT_DOC: return getString(R.string.cat_doc);
            case Files.CAT_APK: return getString(R.string.cat_apk);
            case Files.CAT_ZIP: return getString(R.string.cat_zip);
            case Files.CAT_FAV: return getString(R.string.cat_fav);
            default: return getString(R.string.cat_all);
        }
    }

    /** 在当前目录里按分类收条目（有深度上限和条数上限，避免整盘扫太久）。 */
    private void collectByCategory(File d, int cat, boolean hidden, List<File> out, int depth) {
        if (d == null || depth > 6 || out.size() > 300) return;
        File[] kids = d.listFiles();
        if (kids == null) return;
        for (File k : kids) {
            if (out.size() > 300) return;
            if (!hidden && k.getName().startsWith(".")) continue;
            if (k.isDirectory()) {
                collectByCategory(k, cat, hidden, out, depth + 1);
            } else if (Files.categoryOf(k) == cat) {
                out.add(k);
            }
        }
    }

    private String displayPath() {
        if (dir == null) return "/";
        String abs = dir.getAbsolutePath();
        String rootPath = Files.root().getAbsolutePath();
        if (abs.equals(rootPath)) return getString(R.string.action_root);
        if (abs.startsWith(rootPath)) {
            String rel = abs.substring(rootPath.length());
            return getString(R.string.action_root) + rel;
        }
        return abs;
    }

    // ---------- 列表 ----------

    private void fillList() {
        if (listBox == null) return;
        if (loading) {
            listBox.addView(Ui.tv(this, getString(R.string.status_loading), 13, p.textSub));
            return;
        }
        if (!hasPermission()) {
            LinearLayout hint = card();
            hint.addView(Ui.tv(this, getString(R.string.status_outside), 13, p.textSub));
            hint.addView(Ui.spacer(this, 10));
            hint.addView(pill(getString(R.string.perm_go), p.primary, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showPermissionSheet();
                }
            }));
            listBox.addView(hint);
            return;
        }

        if (rows.isEmpty()) {
            LinearLayout empty = card();
            empty.addView(Ui.tv(this, getString(R.string.status_empty), 13, p.textSub));
            listBox.addView(empty);
            return;
        }
        LinearLayout group = card();
        for (int i = 0; i < rows.size(); i++) {
            group.addView(fileRow(rows.get(i)));
            if (i < rows.size() - 1) {
                View line = Ui.divider(this, p);
                Ui.pad(line, this, 56, 0, 0, 0);
                View sep = new View(this);
                sep.setBackgroundColor(p.divider);
                group.addView(sep, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(this, 1))));
            }
        }
        listBox.addView(group);
    }

    /** 一行文件：图标块 + 名称 + 副信息 + 右箭头；长按进入多选。 */
    private View fileRow(final File f) {
        boolean on = selected.contains(f);
        LinearLayout row = Ui.row(this);
        Ui.pad(row, this, 10, 9, 10, 9);
        if (on) row.setBackgroundColor(p.primary & 0x22FFFFFF);

        int cat = Files.categoryOf(f);
        int glyph = glyphOf(f, cat);
        FrameLayout icon = new FrameLayout(this);
        icon.setBackground(Ui.bg(this, on ? p.chipText : p.surfaceAlt, 12));
        GlyphView g = new GlyphView(this);
        g.setGlyph(glyph);
        g.setTint(f.isDirectory() ? p.primary : colorOf(cat));
        icon.addView(g, new FrameLayout.LayoutParams(Ui.dp(this, 20), Ui.dp(this, 20), Gravity.CENTER));
        row.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40)));
        row.addView(Ui.hspacer(this, 12));

        LinearLayout names = Ui.col(this);
        TextView name = Ui.tv(this, f.getName(), 14.5f, p.text, on);
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        names.addView(name);
        names.addView(Ui.tv(this, subLine(f), 11.5f, p.textSub));
        row.addView(names, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (on) {
            TextView tick = Ui.tv(this, "✓", 15, p.primary, true);
            row.addView(tick);
        } else if (f.isDirectory()) {
            row.addView(Ui.tv(this, getString(R.string.row_go), 15, p.textSub));
        }
        Ui.clickable(this, row, p, 12);
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (selectMode()) {
                    toggleSelect(f);
                    return;
                }
                if (f.isDirectory()) navigate(f);
                else openWith(f);
            }
        });
        row.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                toggleSelect(f);
                return true;
            }
        });
        return row;
    }

    private void toggleSelect(File f) {
        if (selected.contains(f)) selected.remove(f);
        else selected.add(f);
        refreshListOnly();
        updateSelectionBar();
        status = selectMode()
                ? getString(R.string.status_selected, selected.size()) : getString(R.string.status_idle);
        if (statusView != null) statusView.setText(status);
    }

    private int glyphOf(File f, int cat) {
        if (f.isDirectory()) return GlyphView.FOLDER;
        switch (cat) {
            case Files.CAT_IMAGE: return GlyphView.IMAGE;
            case Files.CAT_VIDEO: return GlyphView.VIDEO;
            case Files.CAT_AUDIO: return GlyphView.AUDIO;
            case Files.CAT_DOC: return GlyphView.DOC;
            case Files.CAT_APK: return GlyphView.APK;
            case Files.CAT_ZIP: return GlyphView.ZIP;
            default: return GlyphView.FILE;
        }
    }

    private int colorOf(int cat) {
        switch (cat) {
            case Files.CAT_IMAGE: return 0xFF3E8BFF;
            case Files.CAT_VIDEO: return 0xFF7A5CFA;
            case Files.CAT_AUDIO: return 0xFFF08A2C;
            case Files.CAT_DOC: return 0xFF16B98C;
            case Files.CAT_APK: return 0xFFE2557B;
            case Files.CAT_ZIP: return 0xFF8A7B3E;
            default: return p.textSub;
        }
    }

    private String subLine(File f) {
        StringBuilder sb = new StringBuilder();
        if (f.isDirectory()) {
            File[] kids = f.listFiles();
            sb.append(getString(R.string.row_dir));
            if (kids != null) sb.append(" · ").append(getString(R.string.row_more, kids.length));
        } else {
            sb.append(Files.human(f.length()));
        }
        sb.append(" · ").append(Files.humanTime(f.lastModified()));
        return sb.toString();
    }

    // ---------- 导航 ----------

    private void navigate(File target) {
        if (target == null || !target.isDirectory()) return;
        dir = target;
        category = Files.CAT_ALL;
        query = "";
        if (searchBox != null) searchBox.setText("");
        clearSelection();
        refresh();
    }

    private void up() {
        if (dir == null) return;
        File parent = dir.getParentFile();
        if (parent == null) return;
        navigate(parent);
    }

    private void doSearch() {
        selected.clear();
        reload();
    }

    /** 存储概览卡：容量条 + 分类统计（只扫常用目录，够看个大概）。 */
    private View overviewCard() {
        LinearLayout card = card();
        card.addView(section(getString(R.string.section_overview)));

        long[] sp = Files.space();
        long total = sp[0];
        long free = sp[1];
        long used = Math.max(0, total - free);

        LinearLayout line = Ui.row(this);
        line.addView(Ui.tv(this, getString(R.string.overview_free), 13, p.textSub));
        line.addView(Ui.hspacer(this, 8));
        View filler = new View(this);
        line.addView(filler, new LinearLayout.LayoutParams(0, 1, 1f));
        line.addView(Ui.tv(this, Files.human(free), 15, p.primary, true));
        card.addView(line);

        card.addView(Ui.spacer(this, 8));
        float ratio = total > 0 ? Math.max(0f, Math.min(1f, (float) used / (float) total)) : 0f;
        LinearLayout progress = Ui.row(this);
        progress.setBackground(Ui.bg(this, p.surfaceAlt, 8));
        View fill = new View(this);
        fill.setBackground(Ui.bg(this, p.primary, 8));
        progress.addView(fill, new LinearLayout.LayoutParams(0, Ui.dp(this, 8), Math.max(0.001f, ratio)));
        View rest = new View(this);
        progress.addView(rest, new LinearLayout.LayoutParams(0, Ui.dp(this, 8), Math.max(0.001f, 1f - ratio)));
        card.addView(progress, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 8)));

        card.addView(Ui.spacer(this, 6));
        card.addView(Ui.tv(this, getString(R.string.label_used, Files.human(used), Files.human(total)),
                11.5f, p.textSub));
        card.addView(Ui.spacer(this, 10));

        final TextView stats = Ui.tv(this, getString(R.string.overview_calc), 12.5f, p.textSub);
        card.addView(stats);
        new Thread(new Runnable() {
            @Override
            public void run() {
                final Files.Stats[] st = Files.scan(MainActivity.this, 400);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        StringBuilder sb = new StringBuilder();
                        String[] names = {getString(R.string.cat_image), getString(R.string.cat_video),
                                getString(R.string.cat_audio), getString(R.string.cat_doc),
                                getString(R.string.cat_apk), getString(R.string.cat_zip)};
                        for (int i = 1; i <= 6; i++) {
                            if (st[i].count == 0) continue;
                            if (sb.length() > 0) sb.append("\n");
                            sb.append(names[i - 1]).append("：")
                                    .append(getString(R.string.overview_line, st[i].count,
                                            Files.human(st[i].bytes)));
                        }
                        stats.setText(sb.length() == 0 ? getString(R.string.status_empty) : sb.toString());
                        stats.setLineSpacing(Ui.dp(MainActivity.this, 2), 1f);
                    }
                });
            }
        }, "fm-scan").start();
        return card;
    }


    // ---------- 小控件 ----------

    private LinearLayout card() {
        LinearLayout c = Ui.col(this);
        c.setBackground(Ui.bg(this, p.surface, 16));
        Ui.pad(c, this, 14, 12, 14, 12);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, 4);
        c.setLayoutParams(lp);
        return c;
    }

    private View section(CharSequence title) {
        LinearLayout r = Ui.row(this);
        Ui.pad(r, this, 0, 0, 0, 8);
        View bar = new View(this);
        bar.setBackground(Ui.bg(this, p.primary, 2));
        r.addView(bar, new LinearLayout.LayoutParams(Ui.dp(this, 4), Ui.dp(this, 18)));
        r.addView(Ui.hspacer(this, 10));
        r.addView(Ui.tv(this, title, 16, p.text, true));
        return r;
    }

    private View pill(CharSequence label, int color, final View.OnClickListener l) {
        TextView t = Ui.tv(this, label, 14, color == p.primary ? p.onPrimary : color, true);
        t.setGravity(Gravity.CENTER);
        Ui.pad(t, this, 16, 11, 16, 11);
        t.setBackground(Ui.bg(this, color == p.primary ? p.primary : p.chipBg, 14));
        t.setOnClickListener(l);
        Ui.clickable(this, t, p, 14);
        return t;
    }

    private void toast(int res) {
        Tr.toast(this, res, Toast.LENGTH_SHORT).show();
    }

    // ---------- 操作：复制 / 移动 / 粘贴 / 分享 ----------

    private void setClip(boolean cut) {
        clip.clear();
        clip.addAll(selected);
        clipCut = cut;
        status = cut ? getString(R.string.status_cut_clip) : getString(R.string.status_copied_clip);
        clearSelection();
        refreshListOnly();
        updateSelectionBar();
        if (statusView != null) statusView.setText(status);
    }

    private void paste() {
        if (clip.isEmpty()) {
            toast(R.string.status_clipboard_empty);
            return;
        }
        final List<File> items = new ArrayList<File>(clip);
        final boolean cut = clipCut;
        final File targetDir = dir;
        status = getString(R.string.status_loading);
        if (statusView != null) statusView.setText(status);
        new Thread(new Runnable() {
            @Override
            public void run() {
                int ok = 0;
                int fail = 0;
                for (File f : items) {
                    File r = cut ? Files.move(f, targetDir) : Files.copy(f, targetDir);
                    if (r != null) ok++;
                    else fail++;
                }
                final int okF = ok;
                final int failF = fail;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        clip.clear();
                        clipCut = false;
                        status = failF == 0
                                ? getString(R.string.status_pasted, okF)
                                : getString(R.string.status_partial, failF);
                        reload();
                    }
                });
            }
        }, "fm-paste").start();
    }

    private void shareSelected() {
        List<File> files = new ArrayList<File>(selected);
        if (files.isEmpty()) return;
        try {
            if (files.size() == 1) {
                File f = files.get(0);
                Intent i = new Intent(Intent.ACTION_SEND);
                i.setType(mimeOf(f));
                i.putExtra(Intent.EXTRA_STREAM, FmProvider.uriFor(this, f));
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                startActivity(Intent.createChooser(i, getString(R.string.action_share)));
            } else {
                ArrayList<Uri> uris = new ArrayList<Uri>();
                for (File f : files) {
                    if (f.isFile()) uris.add(FmProvider.uriFor(this, f));
                }
                if (uris.isEmpty()) {
                    toast(R.string.status_failed);
                    return;
                }
                Intent i = new Intent(Intent.ACTION_SEND_MULTIPLE);
                i.setType("*/*");
                i.putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris);
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                startActivity(Intent.createChooser(i, getString(R.string.action_share)));
            }
        } catch (Throwable t) {
            toast(R.string.status_failed);
        }
    }

    private String mimeOf(File f) {
        int cat = Files.categoryOf(f);
        switch (cat) {
            case Files.CAT_IMAGE: return "image/*";
            case Files.CAT_VIDEO: return "video/*";
            case Files.CAT_AUDIO: return "audio/*";
            case Files.CAT_APK: return "application/vnd.android.package-archive";
            case Files.CAT_ZIP: return "application/zip";
            case Files.CAT_DOC: return "application/octet-stream";
            default: return "*/*";
        }
    }

    private void openEditor(File f) {
        try {
            Intent i = new Intent(this, EditorActivity.class);
            i.putExtra(EditorActivity.EXTRA_PATH, f.getAbsolutePath());
            startActivity(i);
            addRecent(f);
        } catch (Throwable t) {
            toast(R.string.status_failed);
        }
    }

    private void openImage(File f) {
        try {
            Intent i = new Intent(this, ImageActivity.class);
            i.putExtra(ImageActivity.EXTRA_PATH, f.getAbsolutePath());
            startActivity(i);
            addRecent(f);
        } catch (Throwable t) {
            toast(R.string.status_failed);
        }
    }

    /** 最近打开：只记路径，最多 20 条，存在插件自己的 prefs 里。 */
    private void addRecent(File f) {
        try {
            java.util.ArrayList<String> list = new java.util.ArrayList<String>();
            list.add(f.getAbsolutePath());
            for (String s : getPreferences(MODE_PRIVATE)
                    .getString("recent", "").split("\n")) {
                if (s.length() > 0 && !s.equals(f.getAbsolutePath()) && list.size() < 20) list.add(s);
            }
            StringBuilder sb = new StringBuilder();
            for (String s : list) {
                if (sb.length() > 0) sb.append("\n");
                sb.append(s);
            }
            getPreferences(MODE_PRIVATE).edit().putString("recent", sb.toString()).apply();
        } catch (Throwable ignored) {
        }
    }

    /** 压缩选中的条目到当前目录。 */
    private void compressSelected() {
        if (selected.isEmpty()) return;
        final List<File> items = new ArrayList<File>(selected);
        final File dest = dir;
        status = getString(R.string.status_loading);
        if (statusView != null) statusView.setText(status);
        new Thread(new Runnable() {
            @Override
            public void run() {
                String base = items.size() == 1 ? items.get(0).getName() : "打包";
                IslandProgress.send(MainActivity.this, "压缩 " + base, 0);
                final File zip = Files.zip(items, dest, base);
                IslandProgress.send(MainActivity.this, "压缩", -1);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (zip == null) {
                            toast(R.string.status_failed);
                            return;
                        }
                        status = getString(R.string.status_zipped, zip.getName());
                        clearSelection();
                        reload();
                    }
                });
            }
        }, "fm-zip").start();
    }

    /** 解压一个压缩包到它所在目录。 */
    private void extract(final File zipFile) {
        IslandProgress.send(this, "解压 " + zipFile.getName(), 0);
        status = getString(R.string.status_loading);
        if (statusView != null) statusView.setText(status);
        new Thread(new Runnable() {
            @Override
            public void run() {
                String n = zipFile.getName();
                String base = n;
                String lower = n.toLowerCase();
                for (String suffix : new String[]{".tar.gz", ".tgz", ".zip", ".rar", ".7z",
                        ".tar", ".gz"}) {
                    if (lower.endsWith(suffix)) {
                        base = n.substring(0, n.length() - suffix.length());
                        break;
                    }
                }
                File out = Files.uniqueTarget(zipFile.getParentFile(), base);
                if (!out.exists()) out.mkdirs();
                final int count = Files.extractArchive(zipFile, out);
                IslandProgress.send(MainActivity.this, "解压", -1);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (count <= 0) {
                            toast(R.string.unzip_failed);
                            return;
                        }
                        status = getString(R.string.status_unzipped, count);
                        clearSelection();
                        reload();
                    }
                });
            }
        }, "fm-unzip").start();
    }

    /** 批量重命名：统一前缀 + 序号，扩展名不变。 */
    private void showBatchRename() {
        if (selected.isEmpty()) return;
        final EditText input = nameInput("文件");
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, getString(R.string.batch_rename)));
        body.addView(Sheet.note(this, p, getString(R.string.batch_rename_note, selected.size())));
        body.addView(input);
        final AlertDialog[] holder = new AlertDialog[1];
        body.addView(Sheet.tap(Sheet.row(this, p, getString(R.string.action_ok), null, p.primary),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        String base = Files.cleanName(input.getText().toString());
                        if (holder[0] != null) holder[0].dismiss();
                        if (base.length() == 0) {
                            toast(R.string.dialog_bad_name);
                            return;
                        }
                        int i = 1;
                        int ok = 0;
                        for (File f : new ArrayList<File>(selected)) {
                            String ext = Files.ext(f.getName());
                            String name = base + "_" + (i < 10 ? "0" : "") + i
                                    + (ext.length() > 0 ? "." + ext : "");
                            File r = Files.rename(f, name);
                            if (r != null) ok++;
                            i++;
                        }
                        status = getString(R.string.status_renamed_many, ok);
                        clearSelection();
                        reload();
                    }
                }));
        body.addView(Sheet.tap(Sheet.row(this, p, getString(R.string.action_cancel), null, p.textSub),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (holder[0] != null) holder[0].dismiss();
                    }
                }));
        holder[0] = Sheet.show(this, p, body);
    }

    private File trashDir() {
        File t = new File(getFilesDir(), "trash");
        if (!t.exists()) t.mkdirs();
        return t;
    }

    /** 回收站：列出、恢复、清空。 */
    private void showTrash() {
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, getString(R.string.trash_title)));
        int purged = Files.purgeTrash(trashDir(), 30);
        if (purged > 0) body.addView(Sheet.note(this, p, getString(R.string.trash_purged, purged, 30)));
        File[] entries = trashDir().listFiles();
        if (entries == null || entries.length == 0) {
            body.addView(Sheet.note(this, p, getString(R.string.trash_empty)));
        } else {
            LinearLayout list = Ui.col(this);
            java.util.Arrays.sort(entries, new java.util.Comparator<File>() {
                @Override
                public int compare(File a, File b) {
                    return Long.compare(Files.trashStamp(b), Files.trashStamp(a));
                }
            });
            for (final File e : entries) {
                LinearLayout row = Sheet.row(this, p, Files.trashOriginalName(e),
                        Files.human(Files.deepSize(e, 6)), p.text);
                row.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        File back = Files.restore(e, dir);
                        if (back == null) {
                            toast(R.string.status_failed);
                            return;
                        }
                        status = getString(R.string.status_restored, back.getName());
                        if (dialogRef != null) dialogRef.dismiss();
                        reload();
                    }
                });
                list.addView(row);
            }
            body.addView(Sheet.scroll(this, list, Sheet.heightDp(this, 0.5f)));
            body.addView(Sheet.tap(Sheet.row(this, p, getString(R.string.trash_clear), null, p.danger),
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            Files.delete(java.util.Arrays.asList(trashDir().listFiles()));
                            if (dialogRef != null) dialogRef.dismiss();
                            toast(R.string.trash_cleared);
                        }
                    }));
        }
        body.addView(Sheet.tap(Sheet.row(this, p, getString(R.string.action_close), null, p.textSub),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (dialogRef != null) dialogRef.dismiss();
                    }
                }));
        dialogRef = Sheet.show(this, p, body);
    }

    // ---------- 操作：新建 / 重命名 / 删除 / 详情 ----------

    private void showNewFolder() {
        final EditText input = nameInput("");
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, getString(R.string.dialog_new_folder)));
        body.addView(input);

        final AlertDialog[] holder = new AlertDialog[1];
        body.addView(Sheet.tap(Sheet.row(this, p, getString(R.string.action_ok), null, p.primary), new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        String name = input.getText().toString();
                        if (Files.cleanName(name).length() == 0) {
                            toast(R.string.dialog_bad_name);
                            return;
                        }
                        File made = Files.newFolder(dir, name);
                        if (holder[0] != null) holder[0].dismiss();
                        if (made == null) {
                            toast(R.string.dialog_exists);
                            return;
                        }
                        status = getString(R.string.status_created, made.getName());
                        reload();
                    }
                }));
        body.addView(Sheet.tap(Sheet.row(this, p, getString(R.string.action_cancel), null, p.textSub), new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (holder[0] != null) holder[0].dismiss();
                    }
                }));
        holder[0] = Sheet.show(this, p, body);
    }

    private void showNewFile() {
        final EditText input = nameInput("");
        input.setHint(getString(R.string.new_file_hint));
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, getString(R.string.action_new_file)));
        body.addView(Sheet.note(this, p, getString(R.string.new_file_note)));
        body.addView(input);
        final AlertDialog[] holder = new AlertDialog[1];
        body.addView(Sheet.tap(Sheet.row(this, p, getString(R.string.action_create), null, p.primary),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        File made = Files.newFile(dir, input.getText().toString());
                        if (holder[0] != null) holder[0].dismiss();
                        if (made == null) {
                            toast(R.string.dialog_exists);
                            return;
                        }
                        status = getString(R.string.status_created, made.getName());
                        reload();
                    }
                }));
        body.addView(Sheet.tap(Sheet.row(this, p, getString(R.string.action_cancel), null, p.textSub),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (holder[0] != null) holder[0].dismiss();
                    }
                }));
        holder[0] = Sheet.show(this, p, body);
    }

    private void showRename() {
        if (selected.size() != 1) {
            toast(R.string.status_failed);
            return;
        }
        final File target = selected.iterator().next();
        final EditText input = nameInput(target.getName());
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, getString(R.string.dialog_rename)));
        body.addView(input);

        final AlertDialog[] holder = new AlertDialog[1];
        body.addView(Sheet.tap(Sheet.row(this, p, getString(R.string.action_ok), null, p.primary), new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        String name = input.getText().toString();
                        if (Files.cleanName(name).length() == 0) {
                            toast(R.string.dialog_bad_name);
                            return;
                        }
                        File renamed = Files.rename(target, name);
                        if (holder[0] != null) holder[0].dismiss();
                        if (renamed == null) {
                            toast(R.string.dialog_exists);
                            return;
                        }
                        status = getString(R.string.status_renamed, renamed.getName());
                        clearSelection();
                        reload();
                    }
                }));
        body.addView(Sheet.tap(Sheet.row(this, p, getString(R.string.action_cancel), null, p.textSub), new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (holder[0] != null) holder[0].dismiss();
                    }
                }));
        holder[0] = Sheet.show(this, p, body);
    }

    private EditText nameInput(String initial) {
        EditText e = new TrEditText(this);
        e.setText(initial);
        e.setSingleLine(true);
        e.setHint(getString(R.string.dialog_name_hint));
        e.setSelection(e.getText().length());
        e.setTextColor(p.text);
        e.setHintTextColor(p.textSub);
        e.setBackground(Ui.bg(this, p.surfaceAlt, 12));
        Ui.pad(e, this, 12, 10, 12, 10);
        return e;
    }

    private void confirmDelete() {
        final List<File> items = new ArrayList<File>(selected);
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, getString(R.string.delete_title)));
        body.addView(Sheet.note(this, p, getString(R.string.delete_message, items.size())));

        final AlertDialog[] holder = new AlertDialog[1];
        body.addView(Sheet.tap(Sheet.row(this, p, getString(R.string.action_delete), null, p.danger), new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (holder[0] != null) holder[0].dismiss();
                        doDelete(items);
                    }
                }));
        body.addView(Sheet.tap(Sheet.row(this, p, getString(R.string.action_cancel), null, p.textSub), new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (holder[0] != null) holder[0].dismiss();
                    }
                }));
        holder[0] = Sheet.show(this, p, body);
    }

    private void doDelete(final List<File> items) {
        status = getString(R.string.status_loading);
        if (statusView != null) statusView.setText(status);
        new Thread(new Runnable() {
            @Override
            public void run() {
                final int ok = Files.moveToTrash(items, trashDir());
                final int bad = items.size() - ok;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        status = bad == 0
                                ? getString(R.string.status_trashed, ok)
                                : getString(R.string.status_partial, bad);
                        clearSelection();
                        reload();
                    }
                });
            }
        }, "fm-delete").start();
    }

    private void showInfo(final File f) {
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, getString(R.string.detail_title)));

        LinearLayout list = Ui.col(this);
        list.addView(kv(getString(R.string.detail_name), f.getName()));
        list.addView(kv(getString(R.string.detail_path), f.getAbsolutePath()));
        list.addView(kv(getString(R.string.detail_type), f.isDirectory()
                ? getString(R.string.row_dir) : Files.ext(f.getName()) + " · " + getString(R.string.row_file)));
        list.addView(kv(getString(R.string.detail_size), f.isDirectory()
                ? Files.human(Files.deepSize(f, 4)) : Files.human(f.length())));
        list.addView(kv(getString(R.string.detail_time), Files.humanTime(f.lastModified())));
        list.addView(kv(getString(R.string.detail_readable),
                f.canRead() ? getString(R.string.detail_yes) : getString(R.string.detail_no)));
        list.addView(kv(getString(R.string.detail_writable),
                f.canWrite() ? getString(R.string.detail_yes) : getString(R.string.detail_no)));
        // 这里不能再把 kv() 强转成 TextView：kv 返回的是一整行 LinearLayout，
        // 强转会在点开详情的瞬间抛 ClassCastException，整个插件直接崩。
        LinearLayout sumRow = Ui.col(this);
        Ui.pad(sumRow, this, 0, 6, 0, 6);
        sumRow.addView(Ui.tv(this, "SHA-256", 11.5f, p.textSub));
        final TextView sum = Ui.tv(this, f.isFile() ? "计算中…" : "目录不计算", 13.5f, p.text);
        sum.setTextIsSelectable(true);
        sumRow.addView(sum);
        list.addView(sumRow);
        if (f.isFile()) {
            new Thread(new Runnable() {
                @Override
                public void run() {
                    final String h = Files.sha256(f);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (!isFinishing() && !isDestroyed()) {
                                sum.setText(h == null ? "读不出来" : h);
                            }
                        }
                    });
                }
            }, "fm-sha").start();
        }
        body.addView(Sheet.scroll(this, list, Sheet.heightDp(this, 0.5f)));

        final AlertDialog[] holder = new AlertDialog[1];
        if (f.isFile()) {
            if (Files.isTexty(f)) {
                body.addView(Sheet.tap(Sheet.row(this, p,
                        getString(R.string.action_edit_text), null, p.primary),
                        new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                holder[0].dismiss();
                                openEditor(f);
                            }
                        }));
            }
            if (Files.isArchive(f)) {
                body.addView(Sheet.tap(Sheet.row(this, p,
                        getString(R.string.archive_browse), null, p.text),
                        new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                holder[0].dismiss();
                                ArchiveActivity.start(MainActivity.this, f);
                            }
                        }));
                body.addView(Sheet.tap(Sheet.row(this, p,
                        getString(R.string.action_extract), null, p.text),
                        new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                holder[0].dismiss();
                                extract(f);
                            }
                        }));
            }
            if (Files.isHtml(f)) {
                body.addView(Sheet.tap(Sheet.row(this, p,
                        getString(R.string.html_preview), null, p.primary),
                        new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                holder[0].dismiss();
                                HtmlActivity.start(MainActivity.this, f);
                            }
                        }));
            }
            body.addView(Sheet.tap(Sheet.row(this, p, getString(R.string.action_open), null, p.primary),
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            if (holder[0] != null) holder[0].dismiss();
                            openWith(f);
                        }
                    }));
        }
        body.addView(Sheet.tap(Sheet.row(this, p, getString(R.string.action_close), null, p.textSub), new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (holder[0] != null) holder[0].dismiss();
                    }
                }));
        holder[0] = Sheet.show(this, p, body);
    }

    /** 交给系统里能打开这类文件的应用（分享用的同一个只读 URI）。 */
    private void openWith(File f) {
        if (f instanceof ShizukuFs.Entry) {
            File cache = new File(getExternalCacheDir(), "shizuku");
            if (!cache.exists()) cache.mkdirs();
            File copy = new File(cache, f.getName());
            if (!ShizukuFs.copyTo(f, copy)) {
                toast(R.string.status_failed);
                return;
            }
            f = copy;
        }
        if (Files.isArchive(f)) {
            // 点压缩包直接进条目列表，先看内容再说，不强制解压
            ArchiveActivity.start(this, f);
            addRecent(f);
            return;
        }
        if (Files.isTexty(f)) {
            openEditor(f);
            return;
        }
        if (Files.isHtml(f)) {
            HtmlActivity.start(this, f);
            addRecent(f);
            return;
        }
        int cat = Files.categoryOf(f);
        if (cat == Files.CAT_IMAGE) {
            openImage(f);
            return;
        }
        if (cat == Files.CAT_VIDEO || cat == Files.CAT_AUDIO) {
            try {
                Intent i = new Intent(this, PlayerActivity.class);
                i.putExtra(PlayerActivity.EXTRA_PATH, f.getAbsolutePath());
                startActivity(i);
                addRecent(f);
            } catch (Throwable t) {
                toast(R.string.status_failed);
            }
            return;
        }
        // 装不出来的类型：先给「十六进制看字节」或「交给系统应用」，别直接失败
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, f.getName()));
        body.addView(Sheet.note(this, p, Files.human(f.length()) + " · "
                + (Files.ext(f.getName()).length() == 0 ? getString(R.string.detail_type_unknown)
                : Files.ext(f.getName()))));
        final android.app.AlertDialog[] h = new android.app.AlertDialog[1];
        final File target = f;
        body.addView(Sheet.tap(Sheet.row(this, p, getString(R.string.detail_hex), null, p.primary),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        h[0].dismiss();
                        Intent i = new Intent(MainActivity.this, HexActivity.class);
                        i.putExtra(HexActivity.EXTRA_PATH, target.getAbsolutePath());
                        startActivity(i);
                    }
                }));
        body.addView(Sheet.tap(Sheet.row(this, p, getString(R.string.detail_editor), null, p.text),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        h[0].dismiss();
                        openEditor(target);
                    }
                }));
        body.addView(Sheet.tap(Sheet.row(this, p, getString(R.string.detail_system_open), null, p.text),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        h[0].dismiss();
                        systemOpen(target);
                    }
                }));
        body.addView(Sheet.tap(Sheet.row(this, p, getString(R.string.action_close), null, p.textSub),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        h[0].dismiss();
                    }
                }));
        h[0] = Sheet.show(this, p, body);
    }

    private void systemOpen(File f) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(FmProvider.uriFor(this, f), mimeOf(f));
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(i);
        } catch (Throwable t) {
            toast(R.string.status_failed);
        }
    }

    private View kv(String k, String v) {
        LinearLayout row = Ui.col(this);
        Ui.pad(row, this, 0, 6, 0, 6);
        row.addView(Ui.tv(this, k, 11.5f, p.textSub));
        TextView val = Ui.tv(this, v, 13.5f, p.text);
        val.setTextIsSelectable(true);
        row.addView(val);
        return row;
    }

    // ---------- 操作：排序 / 权限 / 收藏 ----------

    private void showSortSheet() {
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, getString(R.string.sort_title)));
        int[] sorts = {Files.SORT_NAME, Files.SORT_SIZE, Files.SORT_TIME, Files.SORT_TYPE};
        int[] labels = {R.string.sort_name, R.string.sort_size, R.string.sort_time, R.string.sort_type};
        final AlertDialog[] holder = new AlertDialog[1];
        for (int i = 0; i < sorts.length; i++) {
            final int s = sorts[i];
            LinearLayout row = Sheet.row(this, p, getString(labels[i]), null,
                    sort == s ? p.primary : p.text);
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (sort == s) asc = !asc;
                    else {
                        sort = s;
                        asc = true;
                    }
                    if (holder[0] != null) holder[0].dismiss();
                    status = getString(R.string.status_sort, sortName());
                    reload();
                }
            });
            body.addView(row);
        }
        body.addView(Sheet.tap(Sheet.row(this, p, getString(R.string.action_close), null, p.textSub),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (holder[0] != null) holder[0].dismiss();
                    }
                }));
        holder[0] = Sheet.show(this, p, body);
    }

    private String sortName() {
        switch (sort) {
            case Files.SORT_SIZE: return getString(R.string.sort_size);
            case Files.SORT_TIME: return getString(R.string.sort_time);
            case Files.SORT_TYPE: return getString(R.string.sort_type);
            default: return getString(R.string.sort_name);
        }
    }

    private void showPermissionSheet() {
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, getString(R.string.perm_title)));
        body.addView(Sheet.note(this, p, getString(R.string.perm_message)));

        final AlertDialog[] holder = new AlertDialog[1];
        body.addView(Sheet.tap(Sheet.row(this, p, getString(R.string.perm_go), null, p.primary), new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (holder[0] != null) holder[0].dismiss();
                        jumpPermission();
                    }
                }));
        body.addView(Sheet.tap(Sheet.row(this, p, getString(R.string.perm_app_dir), null, p.text), new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (holder[0] != null) holder[0].dismiss();
                        navigate(getFilesDir());
                    }
                }));
        body.addView(Sheet.tap(Sheet.row(this, p, getString(R.string.action_close), null, p.textSub), new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (holder[0] != null) holder[0].dismiss();
                    }
                }));
        holder[0] = Sheet.show(this, p, body);
    }

    private void jumpPermission() {
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                Intent i = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
                i.setData(Uri.parse("package:" + getPackageName()));
                startActivity(i);
            } else {
                Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                i.setData(Uri.parse("package:" + getPackageName()));
                startActivity(i);
            }
        } catch (ActivityNotFoundException e) {
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
            } catch (Throwable t) {
                toast(R.string.status_failed);
            }
        }
    }

    private void toggleFavorite() {
        if (dir == null) return;
        String path = dir.getAbsolutePath();
        boolean on = LocaleHelper.isFavorite(this, path);
        LocaleHelper.setFavorite(this, path, !on);
        status = getString(on ? R.string.status_fav_removed : R.string.status_fav_added);
        if (chipView != null) chipView.setText(headerChip());
        if (category == Files.CAT_FAV) reload();
        if (statusView != null) statusView.setText(status);
    }

    @Override
    protected void onResume() {
                super.onResume();
        if (((android.view.ViewGroup) findViewById(android.R.id.content)).getChildCount() == 0) return;
        if (chipView != null) chipView.setText(headerChip());
    }

    @Override
    public void onBackPressed() {
        if (selectMode()) {
            clearSelection();
            refreshListOnly();
            updateSelectionBar();
            return;
        }
        if (dir != null && !dir.equals(Files.root()) && dir.getParentFile() != null) {
            up();
            return;
        }
        super.onBackPressed();
    }

}
