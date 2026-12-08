package com.winlator.execompat;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.StatFs;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.winlator.MainActivity;
import com.winlator.R;
import com.winlator.XServerDisplayActivity;
import com.winlator.container.Container;
import com.winlator.container.ContainerManager;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * ExeCompat 桌面模式：把容器里的 Windows 当成一台“手机里的电脑”来用。
 *
 * 这一层是原生的 Windows 桌面外壳，不依赖 wine 自带 explorer：
 * - 桌面图标（导入的 exe / 系统图标），单击打开、长按菜单；
 * - 底部任务栏：开始、搜索、任务视图、时钟、电池；
 * - 开始菜单：已固定、所有应用、Windows 工具（cmd / regedit / control / taskmgr …）、系统入口；
 * - 独立整页：控制面板、任务管理器、运行、个性化、Wine 工具；
 * - 文件入口复用容器文件管理器，直接看 C: 盘。
 */
public class WinDesktopActivity extends AppCompatActivity {

    // 主软件统一配色：纸白 + 薄荷绿，圆角、1px 描边、无渐变。
    private static final int PAPER = 0xFFF2FBF8;
    private static final int CARD = 0xFFFFFFFF;
    private static final int SOFT = 0xFFE4F6F0;
    private static final int LINE = 0xFFD3EAE3;
    private static final int INK = 0xFF0B1A16;
    private static final int SUB = 0xFF5A6B66;
    private static final int MINT = 0xFF16B98C;
    private static final int MINT_DARK = 0xFF0F5F4A;

    private SharedPreferences prefs;
    private AppStore store;
    private final List<AppStore.AppEntry> apps = new ArrayList<>();
    private ContainerManager containerManager;
    private Container container;

    private FrameLayout root;
    private FrameLayout pageHost;
    private LinearLayout startMenu;
    private View desktopLayer;
    private TextView clockView;
    private TextView dateView;
    private TextView batteryView;
    private GridLayout iconGrid;
    private boolean startOpen;
    private View currentPage;

    private final Handler ticker = new Handler(Looper.getMainLooper());
    private final Runnable clockTick = new Runnable() {
        @Override public void run() {
            updateClock();
            ticker.postDelayed(this, 20000);
        }
    };

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("win_desktop", MODE_PRIVATE);
        store = new AppStore(this);
        containerManager = new ContainerManager(this);

        Window w = getWindow();
        w.setStatusBarColor(CARD);
        w.setNavigationBarColor(CARD);
        if (Build.VERSION.SDK_INT >= 23) {
            w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                    | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        }

        root = new FrameLayout(this);
        root.setBackgroundColor(PAPER);
        setContentView(root);

        reloadData();
        buildDesktop();
        startMenu = buildStartMenu();
        root.addView(startMenu);
        startMenu.setVisibility(View.GONE);

        pageHost = new FrameLayout(this);
        pageHost.setBackgroundColor(PAPER);
        pageHost.setVisibility(View.GONE);
        root.addView(pageHost, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        ticker.post(clockTick);

        // 从引导页/清理入口直接落到对应页面。
        String page = getIntent() == null ? null : getIntent().getStringExtra("open_page");
        if ("cleanup".equals(page)) showPage("cleanup");
        else if ("linux".equals(page)) showPage("linux");
    }

    @Override protected void onResume() {
        super.onResume();
        if (iconGrid != null) { reloadData(); renderIcons(); }
    }

    @Override protected void onDestroy() {
        ticker.removeCallbacks(clockTick);
        super.onDestroy();
    }

    @Override public void onBackPressed() {
        if (currentPage != null) { closePage(); return; }
        if (startOpen) { toggleStart(false); return; }
        moveTaskToBack(true);
    }

    // ───────────────────────── 数据 ─────────────────────────

    private void reloadData() {
        apps.clear();
        try { apps.addAll(store.load()); } catch (Throwable ignored) {}
        Collections.sort(apps, new Comparator<AppStore.AppEntry>() {
            @Override public int compare(AppStore.AppEntry a, AppStore.AppEntry b) {
                return (a.name == null ? "" : a.name).compareToIgnoreCase(b.name == null ? "" : b.name);
            }
        });
        container = pickContainer();
    }

    private Container pickContainer() {
        try {
            ArrayList<Container> list = containerManager.getContainers();
            if (list == null || list.isEmpty()) return null;
            int last = prefs.getInt("last_container", -1);
            if (last < 0) last = getSharedPreferences("execompat", MODE_PRIVATE).getInt("last_game_container", -1);
            for (Container c : list) if (c.id == last) return c;
            return list.get(0);
        } catch (Throwable t) {
            return null;
        }
    }

    // ───────────────────────── 桌面 ─────────────────────────

    private void buildDesktop() {
        desktopLayer = buildDesktopLayer();
        root.addView(desktopLayer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private View buildDesktopLayer() {
        FrameLayout layer = new FrameLayout(this);

        ImageView wallpaper = new ImageView(this);
        wallpaper.setScaleType(ImageView.ScaleType.CENTER_CROP);
        Bitmap wp = loadWallpaper(prefs.getInt("wall", 1));
        if (wp != null) wallpaper.setImageBitmap(wp);
        else wallpaper.setBackgroundColor(SOFT);
        layer.addView(wallpaper, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // 让纸白桌面上的图标和文字始终可读。
        View scrim = new View(this);
        scrim.setBackgroundColor(0x59FFFFFF);
        layer.addView(scrim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(14);
        column.setPadding(pad, dp(16), pad, dp(84));
        scroll.addView(column, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // 桌面标题：像 Windows 的“桌面”角标，同时给一句可点的提示。
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = text("桌面", 13, MINT_DARK, true);
        title.setLetterSpacing(0.08f);
        head.addView(title);
        TextView hint = text("  " + (apps.isEmpty() ? "还没有导入程序 · 点开始菜单导入" : apps.size() + " 个程序"), 11, SUB, false);
        head.addView(hint);
        column.addView(head, lp(-1, -2, 0, dp(10)));

        iconGrid = new GridLayout(this);
        iconGrid.setColumnCount(4);
        column.addView(iconGrid, lp(-1, -2, 0, 0));

        renderIcons();
        layer.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // 长按桌面空白：桌面菜单（独立页面，不弹窗）。
        scroll.setOnLongClickListener(v -> { showPage("personalize"); return true; });

        layer.addView(buildTaskbar(), taskbarParams());
        return layer;
    }

    private void renderIcons() {
        if (iconGrid == null) return;
        iconGrid.removeAllViews();
        int size = iconSize();

        if (prefs.getBoolean("show_system", true)) {
            addIcon("此电脑", null, "🖥", () -> openFileManager());
            addIcon("控制面板", null, "⚙", () -> showPage("control"));
            addIcon("任务管理器", null, "📊", () -> showPage("taskmgr"));
            addIcon("运行", null, "▶", () -> showPage("run"));
            addIcon("个性化", null, "🎨", () -> showPage("personalize"));
            addIcon("EXE 兼容", null, "🧩", () -> startActivity(new Intent(this, ExeCompatActivity.class)));
            addIcon("Linux 终端", null, "❯", () -> startActivity(new Intent(this, LinuxTerminalActivity.class)));
            addIcon("共享文件夹", null, "🔗", () -> openShare());
        }
        for (final AppStore.AppEntry e : apps) {
            addIcon(displayName(e), iconOf(e), null, new AppIconAction(e));
        }
        if (apps.isEmpty() && !prefs.getBoolean("show_system", true)) {
            TextView empty = text("桌面是空的。点左下角开始菜单，先导入一个 exe。", 12, SUB, false);
            empty.setPadding(dp(6), dp(10), dp(6), dp(10));
            iconGrid.addView(empty, new GridLayout.LayoutParams());
        }
    }

    private void addIcon(String label, Bitmap bmp, String glyph, final Runnable action) {
        int cellW = Math.max(dp(72), (getResources().getDisplayMetrics().widthPixels - dp(28)) / 4);
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        cell.setPadding(0, dp(6), 0, dp(10));
        cell.setClickable(true);

        FrameLayout tile = new FrameLayout(this);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(CARD);
        bg.setCornerRadius(dp(16));
        bg.setStroke(dp(1), LINE);
        tile.setBackground(bg);
        int s = iconSize();
        LinearLayout.LayoutParams tileLp = new LinearLayout.LayoutParams(s, s);
        tileLp.gravity = Gravity.CENTER_HORIZONTAL;
        if (bmp != null) {
            ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            iv.setImageBitmap(bmp);
            int in = dp(8);
            tile.addView(iv, new FrameLayout.LayoutParams(s - in * 2, s - in * 2, Gravity.CENTER));
        } else {
            TextView g = text(glyph == null ? "▣" : glyph, 24, glyph == null ? MINT : MINT_DARK, false);
            g.setGravity(Gravity.CENTER);
            tile.addView(g, new FrameLayout.LayoutParams(s, s, Gravity.CENTER));
        }
        cell.addView(tile, tileLp);

        TextView tv = text(label == null ? "" : label, 11, INK, false);
        tv.setGravity(Gravity.CENTER);
        tv.setMaxLines(2);
        tv.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams tvLp = new LinearLayout.LayoutParams(cellW, ViewGroup.LayoutParams.WRAP_CONTENT);
        tvLp.topMargin = dp(5);
        cell.addView(tv, tvLp);

        cell.setOnClickListener(v -> action.run());
        cell.setOnLongClickListener(v -> {
            if (action instanceof AppIconAction) {
                showAppMenu(((AppIconAction) action).entry);
                return true;
            }
            return false;
        });

        GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
        lp.width = cellW;
        lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
        iconGrid.addView(cell, lp);
    }

    /** 包一层，便于长按桌面图标时拿到对应的应用记录。 */
    private final class AppIconAction implements Runnable {
        final AppStore.AppEntry entry;
        AppIconAction(AppStore.AppEntry e) { entry = e; }
        @Override public void run() { runApp(entry); }
    }

    private void showAppMenu(final AppStore.AppEntry e) {
        FrameLayout page = newPage("程序");
        LinearLayout body = pageBody(page);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        Bitmap bmp = iconOf(e);
        FrameLayout icon = new FrameLayout(this);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(SOFT);
        bg.setCornerRadius(dp(14));
        icon.setBackground(bg);
        if (bmp != null) {
            ImageView iv = new ImageView(this);
            iv.setImageBitmap(bmp);
            int in = dp(6);
            icon.addView(iv, new FrameLayout.LayoutParams(dp(48) - in * 2, dp(48) - in * 2, Gravity.CENTER));
        } else {
            TextView g = text("▣", 22, MINT_DARK, false);
            g.setGravity(Gravity.CENTER);
            icon.addView(g, new FrameLayout.LayoutParams(dp(48), dp(48), Gravity.CENTER));
        }
        head.addView(icon, new LinearLayout.LayoutParams(dp(48), dp(48)));
        LinearLayout names = new LinearLayout(this);
        names.setOrientation(LinearLayout.VERTICAL);
        names.setPadding(dp(12), 0, 0, 0);
        names.addView(text(displayName(e), 16, INK, true));
        names.addView(text(shortPath(e), 10, SUB, false));
        head.addView(names, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        body.addView(head, lp(-1, -2, 0, dp(12)));

        body.addView(row("▶", "打开", "在容器 " + (container == null ? "-" : container.getName()) + " 里运行", () -> {
            closePage();
            runApp(e);
        }), lp(-1, -2, 0, dp(8)));
        body.addView(row("✎", "程序设置", "参数、工作目录、环境变量、容器绑定", () -> {
            closePage();
            startActivity(new Intent(this, ExeCompatActivity.class));
            Toast.makeText(this, "在 EXE 兼容首页长按该程序可改设置", Toast.LENGTH_LONG).show();
        }), lp(-1, -2, 0, dp(8)));
        body.addView(row("🗑", "从桌面移除", "只从列表移除，不删硬盘上的文件", () -> {
            List<AppStore.AppEntry> keep = new ArrayList<>();
            for (AppStore.AppEntry x : apps) if (!x.id.equals(e.id)) keep.add(x);
            store.save(keep);
            closePage();
            reloadData();
            renderIcons();
            Toast.makeText(this, "已从桌面移除", Toast.LENGTH_SHORT).show();
        }), lp(-1, -2, 0, 8));
        openPageOverlay(page);
    }

    private int iconSize() {
        int idx = prefs.getInt("icon_size", 1);
        return idx == 0 ? dp(46) : idx == 2 ? dp(60) : dp(52);
    }

    private Bitmap loadWallpaper(int idx) {
        try {
            String name = "wallpapers/wallpaper-" + Math.max(1, Math.min(3, idx)) + "/image.png";
            return BitmapFactory.decodeStream(getAssets().open(name));
        } catch (Throwable t) {
            return null;
        }
    }

    private Bitmap iconOf(AppStore.AppEntry e) {
        try {
            if (e.iconPath != null && !e.iconPath.isEmpty()) {
                File f = new File(e.iconPath);
                if (f.isFile()) return BitmapFactory.decodeFile(f.getPath());
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private String displayName(AppStore.AppEntry e) {
        if (e.name != null && !e.name.trim().isEmpty()) return e.name.trim();
        if (e.launchName != null && !e.launchName.trim().isEmpty()) return e.launchName;
        return "未命名程序";
    }

    private String shortPath(AppStore.AppEntry e) {
        File f = e.launch();
        String p = f == null ? "" : f.getAbsolutePath();
        if (p.length() > 46) p = "…" + p.substring(p.length() - 44);
        return p;
    }

    // ───────────────────────── 任务栏 ─────────────────────────

    private FrameLayout.LayoutParams taskbarParams() {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(58), Gravity.BOTTOM);
        return lp;
    }

    private View buildTaskbar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(8), dp(6), dp(10), dp(6));

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFFF9FEFC);
        bg.setStroke(dp(1), LINE);
        bar.setBackground(bg);

        // 开始按钮：四个薄荷方块
        FrameLayout startBtn = new FrameLayout(this);
        startBtn.setBackground(roundBg(SOFT, 12, 0));
        startBtn.setClickable(true);
        startBtn.addView(new StartGlyph(this), new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER));
        startBtn.setOnClickListener(v -> toggleStart(!startOpen));
        bar.addView(startBtn, new LinearLayout.LayoutParams(dp(42), dp(42)));

        // 搜索
        TextView search = text("搜索程序", 12, SUB, false);
        search.setGravity(Gravity.CENTER_VERTICAL);
        search.setPadding(dp(12), 0, dp(12), 0);
        search.setBackground(roundBg(SOFT, 18, 0));
        search.setClickable(true);
        search.setOnClickListener(v -> { toggleStart(true); });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, dp(36), 1f);
        slp.leftMargin = dp(8);
        bar.addView(search, slp);

        // 任务视图
        TextView tasks = text("▦", 16, MINT_DARK, false);
        tasks.setGravity(Gravity.CENTER);
        tasks.setBackground(roundBg(SOFT, 12, 0));
        tasks.setClickable(true);
        tasks.setOnClickListener(v -> showPage("taskmgr"));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(dp(38), dp(36));
        tlp.leftMargin = dp(6);
        bar.addView(tasks, tlp);

        // 时钟 / 日期 / 电量
        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.HORIZONTAL);
        right.setGravity(Gravity.CENTER_VERTICAL);
        right.setPadding(dp(8), 0, 0, 0);
        LinearLayout clockCol = new LinearLayout(this);
        clockCol.setOrientation(LinearLayout.VERTICAL);
        clockCol.setGravity(Gravity.CENTER_HORIZONTAL);
        clockView = text("--:--", 12, INK, true);
        dateView = text("----/--/--", 9, SUB, false);
        clockCol.addView(clockView);
        clockCol.addView(dateView);
        right.addView(clockCol);
        batteryView = text("100%", 10, SUB, false);
        batteryView.setPadding(dp(8), 0, 0, 0);
        right.addView(batteryView);
        right.setClickable(true);
        right.setOnClickListener(v -> showPage("taskmgr"));
        bar.addView(right);

        FrameLayout wrap = new FrameLayout(this);
        wrap.addView(bar, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        updateClock();
        return wrap;
    }

    private void updateClock() {
        if (clockView == null) return;
        Date now = new Date();
        clockView.setText(new SimpleDateFormat("HH:mm", Locale.getDefault()).format(now));
        dateView.setText(new SimpleDateFormat("M月d日 E", Locale.CHINA).format(now));
        try {
            int level = getBatteryPercent();
            batteryView.setText(level < 0 ? "" : level + "%");
        } catch (Throwable ignored) {}
    }

    private int getBatteryPercent() {
        try {
            android.content.IntentFilter filter = new android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED);
            android.content.Intent battery = registerReceiver(null, filter);
            if (battery == null) return -1;
            int level = battery.getIntExtra("level", -1);
            int scale = battery.getIntExtra("scale", 100);
            if (level < 0 || scale <= 0) return -1;
            return Math.round(level * 100f / scale);
        } catch (Throwable t) {
            return -1;
        }
    }

    /** 四格方块“开始”图标，用代码画，避免缺图。 */
    private static final class StartGlyph extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        StartGlyph(Context c) { super(c); }
        @Override protected void onDraw(Canvas canvas) {
            paint.setColor(WinDesktopActivity.MINT);
            float w = getWidth() / 2f, gap = w * 0.16f, s = w - gap;
            RectF r = new RectF();
            r.set(0, 0, s, s); canvas.drawRoundRect(r, s * 0.22f, s * 0.22f, paint);
            r.set(w, 0, w + s, s); canvas.drawRoundRect(r, s * 0.22f, s * 0.22f, paint);
            r.set(0, w, s, w + s); canvas.drawRoundRect(r, s * 0.22f, s * 0.22f, paint);
            r.set(w, w, w + s, w + s); canvas.drawRoundRect(r, s * 0.22f, s * 0.22f, paint);
        }
    }

    // ───────────────────────── 开始菜单 ─────────────────────────

    private void toggleStart(boolean open) {
        startOpen = open;
        startMenu.setVisibility(open ? View.VISIBLE : View.GONE);
        if (open) startMenu.bringToFront();
    }

    private LinearLayout buildStartMenu() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(16), dp(14), dp(16), dp(10));

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(CARD);
        bg.setCornerRadii(new float[]{dp(20), dp(20), dp(20), dp(20), 0, 0, 0, 0});
        bg.setStroke(dp(1), LINE);
        panel.setBackground(bg);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = text("开始", 20, INK, true);
        head.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView close = text("收起", 12, MINT_DARK, false);
        close.setPadding(dp(10), dp(6), dp(4), dp(6));
        close.setOnClickListener(v -> toggleStart(false));
        head.addView(close);
        panel.addView(head, lp(-1, -2, 0, dp(10)));

        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        sv.addView(body, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // 已固定
        body.addView(section("已固定"));
        GridLayout pinned = new GridLayout(this);
        pinned.setColumnCount(4);
        List<AppStore.AppEntry> pin = apps.subList(0, Math.min(8, apps.size()));
        if (pin.isEmpty()) {
            TextView empty = text("还没有导入程序。用「EXE 兼容」导入 exe 后会出现在这里。", 12, SUB, false);
            empty.setPadding(dp(4), dp(4), dp(4), dp(10));
            body.addView(empty);
        } else {
            for (final AppStore.AppEntry e : pin) {
                LinearLayout cell = new LinearLayout(this);
                cell.setOrientation(LinearLayout.VERTICAL);
                cell.setGravity(Gravity.CENTER_HORIZONTAL);
                cell.setPadding(0, dp(4), 0, dp(8));
                FrameLayout tile = new FrameLayout(this);
                tile.setBackground(roundBg(SOFT, 14, 0));
                Bitmap bmp = iconOf(e);
                if (bmp != null) {
                    ImageView iv = new ImageView(this);
                    iv.setImageBitmap(bmp);
                    int in = dp(7);
                    tile.addView(iv, new FrameLayout.LayoutParams(dp(44) - in * 2, dp(44) - in * 2, Gravity.CENTER));
                } else {
                    TextView g = text("▣", 19, MINT_DARK, false);
                    g.setGravity(Gravity.CENTER);
                    tile.addView(g, new FrameLayout.LayoutParams(dp(44), dp(44), Gravity.CENTER));
                }
                cell.addView(tile, new LinearLayout.LayoutParams(dp(44), dp(44)));
                TextView name = text(displayName(e), 10, INK, false);
                name.setMaxLines(1);
                name.setEllipsize(android.text.TextUtils.TruncateAt.END);
                name.setGravity(Gravity.CENTER);
                LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                        Math.max(dp(64), (getResources().getDisplayMetrics().widthPixels - dp(80)) / 4),
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                nlp.topMargin = dp(4);
                cell.addView(name, nlp);
                cell.setOnClickListener(v -> { toggleStart(false); runApp(e); });
                GridLayout.LayoutParams glp = new GridLayout.LayoutParams();
                glp.width = Math.max(dp(64), (getResources().getDisplayMetrics().widthPixels - dp(80)) / 4);
                pinned.addView(cell, glp);
            }
            body.addView(pinned);
        }

        // 所有应用
        body.addView(section("所有程序"));
        if (apps.isEmpty()) {
            body.addView(row("＋", "导入 exe / 压缩包", "打开 EXE 兼容首页", () -> {
                toggleStart(false);
                startActivity(new Intent(this, ExeCompatActivity.class));
            }), lp(-1, -2, 0, dp(6)));
        } else {
            for (final AppStore.AppEntry e : apps) {
                body.addView(row(iconOf(e) != null ? null : "▣", displayName(e),
                        (container == null ? "" : container.getName()) + " · " + e.kind, () -> {
                            toggleStart(false);
                            runApp(e);
                        }), lp(-1, -2, 0, dp(5)));
            }
        }

        // Linux
        body.addView(section("Linux 系统"));
        body.addView(row("❯", "Linux 终端", "Ubuntu 22.04 · root · apt 可用", () -> {
            toggleStart(false);
            startActivity(new Intent(this, LinuxTerminalActivity.class));
        }), lp(-1, -2, 0, dp(5)));
        body.addView(row("ℹ", "Linux 系统信息", "发行版、内核、磁盘、挂载点", () -> {
            toggleStart(false);
            showPage("linux");
        }), lp(-1, -2, 0, dp(5)));
        body.addView(row("🔗", "共享文件夹", "C:\\Share 与 Linux /mnt/share 同一目录", () -> {
            toggleStart(false);
            openShare();
        }), lp(-1, -2, 0, dp(5)));
        body.addView(row("🧹", "清理 Windows 捆绑应用", "扫雷、winefile、IE 空壳等", () -> {
            toggleStart(false);
            showPage("cleanup");
        }), lp(-1, -2, 0, dp(5)));

        // Windows 工具
        body.addView(section("Linux"));
        body.addView(row("❯", "Linux 终端", "内置 Ubuntu 22.04，apt 装软件", () -> startActivity(new Intent(this, LinuxTerminalActivity.class))), lp(-1, -2, 0, dp(6)));
        body.addView(row("ℹ", "Linux 系统信息", "发行版、内核、磁盘与挂载", () -> showPage("linux")), lp(-1, -2, 0, dp(6)));
        body.addView(row("🧹", "清理 Windows 捆绑应用", "只删名单内的 demo，不碰系统 DLL", () -> showPage("cleanup")), lp(-1, -2, 0, dp(6)));

        body.addView(section("Windows 工具"));
        addToolRow(body, "命令提示符", "cmd.exe", "cmd.exe");
        addToolRow(body, "注册表编辑器", "regedit.exe", "regedit.exe");
        addToolRow(body, "控制面板（Wine）", "control.exe", "control.exe");
        addToolRow(body, "任务管理器（Wine）", "taskmgr.exe", "taskmgr.exe");
        addToolRow(body, "记事本", "notepad.exe", "notepad.exe");
        addToolRow(body, "Wine 配置", "winecfg.exe", "winecfg.exe");
        addToolRow(body, "资源管理器", "explorer.exe", "explorer.exe");

        // 系统入口
        body.addView(section("系统"));
        body.addView(row("🖥", "此电脑", "浏览容器 C: 盘与文件", this::openFileManager), lp(-1, -2, 0, dp(5)));
        body.addView(row("⚙", "控制面板", "容器、显示、输入、音频、环境变量", () -> { toggleStart(false); showPage("control"); }), lp(-1, -2, 0, dp(5)));
        body.addView(row("📊", "任务管理器", "内存、存储、容器与上次运行", () -> { toggleStart(false); showPage("taskmgr"); }), lp(-1, -2, 0, dp(5)));
        body.addView(row("▶", "运行", "直接执行命令或 exe 路径", () -> { toggleStart(false); showPage("run"); }), lp(-1, -2, 0, dp(5)));
        body.addView(row("🎨", "个性化", "壁纸、图标大小、桌面图标", () -> { toggleStart(false); showPage("personalize"); }), lp(-1, -2, 0, dp(5)));
        body.addView(row("🧩", "EXE 兼容（导入/管理）", "导入 exe、看兼容报告", () -> {
            toggleStart(false);
            startActivity(new Intent(this, ExeCompatActivity.class));
        }), lp(-1, -2, 0, dp(5)));
        body.addView(row("⏻", "退出桌面", "回到手机桌面（容器不受影响）", () -> {
            toggleStart(false);
            moveTaskToBack(true);
        }), lp(-1, -2, 0, dp(5)));

        panel.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        TextView foot = text("ExeCompat 桌面 · " + appVersion() + " · 容器 "
                + (container == null ? "未创建" : container.getName()), 9, SUB, false);
        foot.setGravity(Gravity.CENTER_HORIZONTAL);
        foot.setPadding(0, dp(6), 0, dp(2));
        panel.addView(foot);

        FrameLayout.LayoutParams panelLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                Math.round(getResources().getDisplayMetrics().heightPixels * 0.64f), Gravity.BOTTOM);
        panelLp.bottomMargin = dp(58);
        panel.setLayoutParams(panelLp);
        return panel;
    }

    private void addToolRow(LinearLayout body, String title, String subtitle, String exe) {
        body.addView(row("▤", title, subtitle, () -> {
            toggleStart(false);
            launchBuiltin(exe);
        }), lp(-1, -2, 0, dp(5)));
    }

    // ───────────────────────── 启动 ─────────────────────────

    private void runApp(AppStore.AppEntry e) {
        try {
            Intent i = new Intent(this, ExeCompatActivity.class);
            i.setAction("run_app");
            i.putExtra("app_id", e.id);
            startActivity(i);
        } catch (Throwable t) {
            Toast.makeText(this, "启动失败：" + t.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    /** 启动 Wine 自带程序（cmd / regedit / control / taskmgr / notepad / winecfg / explorer）。 */
    private void launchBuiltin(String exe) {
        if (container == null) {
            Toast.makeText(this, "还没有容器，先在 EXE 兼容里创建一个。", Toast.LENGTH_LONG).show();
            return;
        }
        File f = new File(container.getRootDir(), ".wine/drive_c/windows/system32/" + exe);
        if (!f.isFile()) {
            File alt = new File(container.getRootDir(), ".wine/drive_c/windows/" + exe);
            if (alt.isFile()) f = alt;
        }
        if (!f.isFile()) {
            Toast.makeText(this, "容器里没有 " + exe + "，请先完整初始化容器。", Toast.LENGTH_LONG).show();
            return;
        }
        launchExe(f.getAbsolutePath(), "");
    }

    private void launchExe(String path, String args) {
        if (container == null) {
            Toast.makeText(this, "还没有容器。", Toast.LENGTH_LONG).show();
            return;
        }
        try {
            FloatingService.start(this);
        } catch (Throwable ignored) {}
        Intent i = new Intent(this, XServerDisplayActivity.class);
        i.putExtra("container_id", container.id);
        i.putExtra("exec_path", path);
        if (args != null && !args.isEmpty()) i.putExtra("exec_args", args);
        startActivity(i);
    }

    private void openFileManager() {
        try {
            Intent i = new Intent(this, MainActivity.class);
            if (container != null) {
                i.putExtra("container_id", container.id);
                i.putExtra("start_path", new File(container.getRootDir(), ".wine/drive_c").getAbsolutePath());
            }
            startActivity(i);
        } catch (Throwable t) {
            Toast.makeText(this, "打不开文件管理器：" + t.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    // ───────────────────────── 整页系统面板 ─────────────────────────

    private void showPage(String name) {
        if (startOpen) toggleStart(false);
        View page;
        if ("control".equals(name)) page = buildControlPage();
        else if ("taskmgr".equals(name)) page = buildTaskManagerPage();
        else if ("run".equals(name)) page = buildRunPage();
        else if ("personalize".equals(name)) page = buildPersonalizePage();
        else if ("linux".equals(name)) page = buildLinuxPage();
        else if ("cleanup".equals(name)) page = buildCleanupPage();
        else page = buildControlPage();
        openPageOverlay(page);
    }

    private void openPageOverlay(View page) {
        pageHost.removeAllViews();
        pageHost.addView(page, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        pageHost.setVisibility(View.VISIBLE);
        pageHost.bringToFront();
        currentPage = page;
    }

    private void closePage() {
        pageHost.removeAllViews();
        pageHost.setVisibility(View.GONE);
        currentPage = null;
        reloadData();
        renderIcons();
    }

    private FrameLayout newPage(String title) {
        FrameLayout page = new FrameLayout(this);
        page.setBackgroundColor(PAPER);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        page.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(12), dp(10), dp(12), dp(10));
        bar.setBackgroundColor(CARD);
        TextView back = text("‹ 返回", 14, MINT_DARK, true);
        back.setPadding(dp(6), dp(8), dp(12), dp(8));
        back.setOnClickListener(v -> closePage());
        bar.addView(back);
        TextView t = text(title, 15, INK, true);
        bar.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView ver = text(appVersion(), 10, SUB, false);
        bar.addView(ver);
        col.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        View divider = new View(this);
        divider.setBackgroundColor(LINE);
        col.addView(divider, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
        return page;
    }

    /** 页面主体：滚动容器，统一内边距。 */
    private LinearLayout pageBody(FrameLayout page) {
        LinearLayout col = (LinearLayout) page.getChildAt(0);
        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        sv.setFillViewport(true);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(14);
        body.setPadding(pad, dp(14), pad, dp(24));
        sv.addView(body, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        col.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return body;
    }

    private View buildControlPage() {
        FrameLayout page = newPage("控制面板");
        LinearLayout body = pageBody(page);

        body.addView(section("容器"));
        body.addView(row("🖥", "容器与镜像", container == null ? "还没有容器" : container.getName() + " · " + container.getScreenSize(),
                () -> startMain(R.id.menu_item_containers)), lp(-1, -2, 0, dp(6)));
        body.addView(row("📁", "容器文件（C: 盘）", "浏览、导入、删除容器里的文件", this::openFileManager), lp(-1, -2, 0, dp(6)));

        body.addView(section("系统设置"));
        body.addView(row("⚙", "全局设置", "显示、音频、DirectX、Box64 预设", () -> startMain(R.id.menu_item_settings)), lp(-1, -2, 0, dp(6)));
        body.addView(row("🎮", "输入控制", "按键层、手柄映射、改键", () -> startMain(R.id.menu_item_input_controls)), lp(-1, -2, 0, dp(6)));
        body.addView(row("🎨", "桌面个性化", "壁纸、图标大小、系统图标", () -> showPage("personalize")), lp(-1, -2, 0, dp(6)));

        body.addView(section("Windows 工具"));
        String[][] tools = {
                {"命令提示符", "cmd.exe"},
                {"注册表编辑器", "regedit.exe"},
                {"控制面板", "control.exe"},
                {"任务管理器", "taskmgr.exe"},
                {"记事本", "notepad.exe"},
                {"Wine 配置", "winecfg.exe"},
                {"资源管理器", "explorer.exe"},
        };
        for (String[] tool : tools) {
            final String exe = tool[1];
            body.addView(row("▤", tool[0], exe, () -> launchBuiltin(exe)), lp(-1, -2, 0, dp(5)));
        }

        body.addView(section("关于"));
        body.addView(card("ExeCompat " + appVersion(),
                "手机里的 Windows 运行环境：Wine + Box64 + XServer，桌面是本机原生外壳，程序跑在容器里。"), lp(-1, -2, 0, dp(6)));
        return page;
    }

    private void startMain(int menuItemId) {
        Intent i = new Intent(this, MainActivity.class);
        i.putExtra("selected_menu_item_id", menuItemId);
        try { startActivity(i); } catch (Throwable t) {
            Toast.makeText(this, "打不开：" + t.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private View buildTaskManagerPage() {
        FrameLayout page = newPage("任务管理器");
        LinearLayout body = pageBody(page);

        ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        int usedPct = -1, totalMb = -1, availMb = -1;
        if (am != null) {
            am.getMemoryInfo(mi);
            totalMb = (int) (mi.totalMem / (1024 * 1024));
            availMb = (int) (mi.availMem / (1024 * 1024));
            usedPct = totalMb > 0 ? Math.round((totalMb - availMb) * 100f / totalMb) : -1;
        }
        Runtime rt = Runtime.getRuntime();
        long appUsedMb = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024);

        body.addView(section("本机"));
        body.addView(card("内存",
                (totalMb < 0 ? "未知" : "已用 " + usedPct + "% · " + (totalMb - availMb) + " / " + totalMb + " MB")
                        + "\n本应用占用约 " + appUsedMb + " MB"), lp(-1, -2, 0, dp(6)));

        try {
            StatFs data = new StatFs(Environment.getDataDirectory().getPath());
            long free = data.getAvailableBytes() / (1024L * 1024L * 1024L);
            long total = data.getTotalBytes() / (1024L * 1024L * 1024L);
            body.addView(card("存储", "可用 " + free + " GB / 共 " + total + " GB"), lp(-1, -2, 0, dp(6)));
        } catch (Throwable ignored) {}

        body.addView(section("容器与会话"));
        ArrayList<Container> list = new ArrayList<>();
        try { list.addAll(containerManager.getContainers()); } catch (Throwable ignored) {}
        if (list.isEmpty()) {
            body.addView(card("容器", "还没有容器。先在「容器与镜像」里创建一个。"), lp(-1, -2, 0, dp(6)));
        } else {
            for (Container c : list) {
                final Container cc = c;
                body.addView(row("▣", c.getName(), "ID " + c.id + " · " + c.getScreenSize(),
                        () -> {
                            container = cc;
                            prefs.edit().putInt("last_container", cc.id).apply();
                            Toast.makeText(this, "已切换当前容器：" + cc.getName(), Toast.LENGTH_SHORT).show();
                            closePage();
                        }), lp(-1, -2, 0, dp(5)));
            }
        }

        String lastExec = getSharedPreferences("execompat", MODE_PRIVATE).getString("last_game_exec", "");
        body.addView(card("上次运行", lastExec == null || lastExec.isEmpty() ? "还没有运行记录" : lastExec),
                lp(-1, -2, 0, dp(6)));

        body.addView(section("操作"));
        body.addView(row("⟳", "刷新", "重新读取内存、存储和容器", () -> { closePage(); showPage("taskmgr"); }), lp(-1, -2, 0, dp(5)));
        body.addView(row("⏻", "退出桌面", "把 ExeCompat 切到后台，容器不会被销毁", () -> moveTaskToBack(true)), lp(-1, -2, 0, dp(5)));
        return page;
    }

    private View buildRunPage() {
        FrameLayout page = newPage("运行");
        LinearLayout body = pageBody(page);

        body.addView(card("输入要运行的程序",
                "支持三种写法：\n· cmd / taskmgr / regedit（Wine 自带程序）\n· C:\\Program Files\\App\\app.exe（容器里的路径）\n· 完整 exe 名，会自动在 system32 里找"), lp(-1, -2, 0, dp(10)));

        final EditText input = new EditText(this);
        input.setHint("例如 cmd 或 C:\\Program Files\\App\\app.exe");
        input.setTextSize(13);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setTextColor(INK);
        input.setHintTextColor(0xFF98A2B3);
        input.setBackground(roundBg(SOFT, 12, LINE));
        input.setPadding(dp(12), dp(10), dp(12), dp(10));
        body.addView(input, lp(-1, -2, 0, dp(10)));

        final TextView result = text("", 11, SUB, false);
        result.setPadding(dp(2), dp(4), dp(2), dp(8));
        body.addView(result);

        TextView run = text("运行", 14, Color.WHITE, true);
        run.setGravity(Gravity.CENTER);
        run.setBackground(roundBg(MINT, 14, 0));
        run.setPadding(0, dp(12), 0, dp(12));
        run.setOnClickListener(v -> {
            String cmd = input.getText() == null ? "" : input.getText().toString().trim();
            if (cmd.isEmpty()) { result.setText("先输入要运行的程序。"); return; }
            File exe = resolveCommand(cmd);
            if (exe == null || !exe.isFile()) {
                result.setText("找不到：" + cmd + "\n容器：" + (container == null ? "无" : container.getName()));
                return;
            }
            result.setText("正在启动：" + exe.getName());
            launchExe(exe.getAbsolutePath(), "");
        });
        body.addView(run, lp(-1, -2, 0, dp(12)));

        body.addView(section("常用"));
        String[][] quick = {{"命令提示符", "cmd"}, {"任务管理器", "taskmgr"}, {"注册表", "regedit"}, {"Wine 配置", "winecfg"}, {"记事本", "notepad"}};
        for (String[] q : quick) {
            final String cmd = q[1];
            body.addView(row("▶", q[0], cmd, () -> {
                input.setText(cmd);
                Editable ed = input.getText();
                if (ed != null) input.setSelection(ed.length());
            }), lp(-1, -2, 0, dp(5)));
        }
        return page;
    }

    private File resolveCommand(String cmd) {
        if (container == null) return null;
        String c = cmd.trim();
        String lower = c.toLowerCase(Locale.US);
        if (lower.startsWith("c:\\")) {
            String rel = c.substring(3).replace('\\', '/');
            File f = new File(container.getRootDir(), ".wine/drive_c/" + rel);
            if (f.isFile()) return f;
            if (!lower.endsWith(".exe")) {
                File f2 = new File(container.getRootDir(), ".wine/drive_c/" + rel + ".exe");
                if (f2.isFile()) return f2;
            }
            return f;
        }
        String name = c.contains(" ") ? c : (lower.endsWith(".exe") ? c : c + ".exe");
        File f = new File(container.getRootDir(), ".wine/drive_c/windows/system32/" + name);
        if (f.isFile()) return f;
        File alt = new File(container.getRootDir(), ".wine/drive_c/windows/" + name);
        if (alt.isFile()) return alt;
        return f;
    }

    private void openShare() {
        File share = LinuxSystem.shareDir(this);
        try {
            Intent i = new Intent(this, MainActivity.class);
            if (container != null) i.putExtra("container_id", container.id);
            i.putExtra("start_path", share.getAbsolutePath());
            startActivity(i);
        } catch (Throwable t) {
            Toast.makeText(this, "打不开共享目录：" + t.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private View buildLinuxPage() {
        FrameLayout page = newPage("Linux 系统");
        LinearLayout body = pageBody(page);

        boolean ok = LinuxSystem.installed(this);
        File root = LinuxSystem.root(this);
        long size = LinuxSystem.dirSize(root);
        File dc = LinuxSystem.driveC(this);

        body.addView(section("系统"));
        body.addView(card(ok ? "Ubuntu 22.04 LTS · arm64 · 已安装" : "Ubuntu 22.04 LTS · arm64 · 未安装",
                "原生 arm64 用户态，跑在 proot 里，不经过 box64，也不吃 Wine 兼容层。\n"
                        + "根目录：" + root.getAbsolutePath() + "\n"
                        + "占用：" + (ok ? LinuxSystem.humanSize(size) : "—")), lp(-1, -2, 0, dp(8)));

        body.addView(section("挂载"));
        body.addView(card("/mnt/c",
                dc == null ? "没有找到 Windows 容器，先创建容器后 Linux 才能看到 C: 盘。"
                        : "指向 " + dc.getAbsolutePath() + "（可读可写）"), lp(-1, -2, 0, dp(6)));
        body.addView(card("/mnt/share",
                "与 Windows 的 C:\\Share 是同一个目录：" + LinuxSystem.shareDir(this).getAbsolutePath()), lp(-1, -2, 0, dp(8)));

        body.addView(section("操作"));
        body.addView(row("❯", "打开终端", ok ? "进入 root shell" : "首次会先安装系统", () -> {
            closePage();
            startActivity(new Intent(this, LinuxTerminalActivity.class));
        }), lp(-1, -2, 0, dp(6)));
        body.addView(row("🔗", "打开共享文件夹", "C:\\Share", this::openShare), lp(-1, -2, 0, dp(6)));
        body.addView(row("⟳", "重新安装 Linux", "删除现有 rootfs 后重新解压（/root 里的东西会没）", () -> {
            LinuxSystem.deleteTree(root);
            closePage();
            Toast.makeText(this, "已删除，打开终端会重新安装", Toast.LENGTH_LONG).show();
        }), lp(-1, -2, 0, dp(6)));
        body.addView(row("🗑", "删除 Linux 释放空间", ok ? "回收约 " + LinuxSystem.humanSize(size) : "当前未安装", () -> {
            LinuxSystem.deleteTree(root);
            closePage();
            Toast.makeText(this, "已删除 Linux 系统", Toast.LENGTH_SHORT).show();
        }), lp(-1, -2, 0, dp(6)));

        body.addView(section("说明"));
        body.addView(card("能做什么", "apt 装包、python3、gcc、curl、git、编译、跑脚本、访问 C: 盘和共享目录。\n"
                + "root 是 proot 的假 root：能装包改 /etc，但改不了手机系统。\n"
                + "没有真 PTY，vim/top 这类全屏程序会一行行刷，不建议在手机上用。"), lp(-1, -2, 0, 8));
        return page;
    }

    private View buildCleanupPage() {
        FrameLayout page = newPage("清理捆绑应用");
        LinearLayout body = pageBody(page);

        final LinearLayout listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);

        final Runnable[] refresh = new Runnable[1];
        refresh[0] = () -> {
            listBox.removeAllViews();
            java.util.List<String[]> items = WinCleanup.scan(container);
            if (items.isEmpty()) {
                listBox.addView(card("没有可清理的条目",
                        "Wine 前缀里没有扫雷、winefile、IE 空壳这些 demo，或者还没创建容器。"), lp(-1, -2, 0, dp(6)));
            } else {
                for (final String[] it : items) {
                    listBox.addView(row("🗑", it[0], it[1] + " · " + it[2], () -> {}), lp(-1, -2, 0, dp(5)));
                }
            }
        };

        body.addView(card("清理什么",
                "只删名单里的东西：扫雷 winemine、winefile、wineconsole、IE / Windows Media Player 空壳、"
                        + "写字板、以及开始菜单里指向它们的快捷方式。系统 DLL、Wine 组件、你装的程序都不动。"), lp(-1, -2, 0, dp(10)));

        final TextView result = text("", 12, MINT_DARK, false);
        result.setPadding(dp(2), dp(4), dp(2), dp(10));
        body.addView(result);

        TextView go = text("一键清理", 14, Color.WHITE, true);
        go.setGravity(Gravity.CENTER);
        go.setBackground(roundBg(MINT, 14, 0));
        go.setPadding(0, dp(12), 0, dp(12));
        go.setOnClickListener(v -> {
            if (container == null) { result.setText("还没有容器。"); return; }
            result.setText("正在清理…");
            new Thread(() -> {
                WinCleanup.Result r = WinCleanup.clean(container);
                runOnUiThread(() -> {
                    result.setText(r.summary());
                    refresh[0].run();
                });
            }, "win-clean").start();
        });
        body.addView(go, lp(-1, -2, 0, dp(10)));

        body.addView(section("当前可清理"));
        body.addView(listBox);
        refresh[0].run();
        return page;
    }

    private View buildPersonalizePage() {
        FrameLayout page = newPage("个性化");
        LinearLayout body = pageBody(page);

        body.addView(section("壁纸"));
        final int[] walls = {1, 2, 3};
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout rowWall = new LinearLayout(this);
        rowWall.setOrientation(LinearLayout.HORIZONTAL);
        for (final int idx : walls) {
            FrameLayout thumb = new FrameLayout(this);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(SOFT);
            bg.setCornerRadius(dp(12));
            bg.setStroke(dp(prefs.getInt("wall", 1) == idx ? 2 : 1),
                    prefs.getInt("wall", 1) == idx ? MINT : LINE);
            thumb.setBackground(bg);
            Bitmap bmp = loadWallpaper(idx);
            if (bmp != null) {
                ImageView iv = new ImageView(this);
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                iv.setImageBitmap(bmp);
                FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(dp(104), dp(150), Gravity.CENTER);
                thumb.addView(iv, ilp);
            } else {
                TextView t = text("壁纸 " + idx, 12, SUB, false);
                t.setGravity(Gravity.CENTER);
                thumb.addView(t, new FrameLayout.LayoutParams(dp(104), dp(150), Gravity.CENTER));
            }
            thumb.setOnClickListener(v -> {
                prefs.edit().putInt("wall", idx).apply();
                rebuildDesktop();
                showPage("personalize");
            });
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(dp(104), dp(150));
            tlp.rightMargin = dp(10);
            rowWall.addView(thumb, tlp);
        }
        hs.addView(rowWall);
        body.addView(hs, lp(-1, -2, 0, dp(12)));

        body.addView(section("图标大小"));
        LinearLayout sizes = new LinearLayout(this);
        sizes.setOrientation(LinearLayout.HORIZONTAL);
        String[] names = {"小", "中", "大"};
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            boolean on = prefs.getInt("icon_size", 1) == i;
            TextView chip = text(names[i], 13, on ? Color.WHITE : MINT_DARK, on);
            chip.setGravity(Gravity.CENTER);
            chip.setBackground(roundBg(on ? MINT : SOFT, 14, on ? 0 : LINE));
            chip.setOnClickListener(v -> {
                prefs.edit().putInt("icon_size", idx).apply();
                rebuildDesktop();
                showPage("personalize");
            });
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, dp(38), 1f);
            clp.rightMargin = dp(8);
            sizes.addView(chip, clp);
        }
        body.addView(sizes, lp(-1, -2, 0, dp(12)));

        body.addView(section("桌面"));
        body.addView(toggleRow("显示系统图标", "此电脑、控制面板、任务管理器等", "show_system",
                prefs.getBoolean("show_system", true)), lp(-1, -2, 0, dp(6)));
        body.addView(row("⟳", "刷新桌面", "重新读取程序列表", () -> { reloadData(); renderIcons(); Toast.makeText(this, "已刷新", Toast.LENGTH_SHORT).show(); }), lp(-1, -2, 0, dp(6)));
        return page;
    }

    private View toggleRow(String title, String subtitle, final String key, boolean checked) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(10), dp(12), dp(10));
        row.setBackground(roundBg(CARD, 12, LINE));

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.addView(text(title, 13.5f, INK, true));
        texts.addView(text(subtitle, 10.5f, SUB, false));
        row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        final TextView sw = text(checked ? "开" : "关", 12, checked ? Color.WHITE : SUB, true);
        sw.setGravity(Gravity.CENTER);
        sw.setBackground(roundBg(checked ? MINT : SOFT, 12, checked ? 0 : LINE));
        row.addView(sw, new LinearLayout.LayoutParams(dp(52), dp(30)));
        row.setClickable(true);
        row.setOnClickListener(v -> {
            boolean now = !prefs.getBoolean(key, true);
            prefs.edit().putBoolean(key, now).apply();
            sw.setText(now ? "开" : "关");
            sw.setTextColor(now ? Color.WHITE : SUB);
            sw.setBackground(roundBg(now ? MINT : SOFT, 12, now ? 0 : LINE));
            rebuildDesktop();
        });
        return row;
    }

    private void rebuildDesktop() {
        if (desktopLayer != null) root.removeView(desktopLayer);
        buildDesktop();
        startMenu.bringToFront();
        if (pageHost != null && pageHost.getVisibility() == View.VISIBLE) pageHost.bringToFront();
    }

    // ───────────────────────── 小部件 ─────────────────────────

    private TextView section(String s) {
        TextView t = text(s.toUpperCase(Locale.US), 10, SUB, true);
        t.setLetterSpacing(0.14f);
        t.setPadding(dp(4), dp(14), dp(4), dp(7));
        return t;
    }

    private View row(String glyphOrNull, String title, String subtitle, final Runnable action) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(10), dp(9), dp(12), dp(9));
        row.setBackground(roundBg(CARD, 12, LINE));
        row.setClickable(true);

        FrameLayout iconBox = new FrameLayout(this);
        iconBox.setBackground(roundBg(SOFT, 10, 0));
        TextView g = text(glyphOrNull == null ? "▣" : glyphOrNull, 15, MINT_DARK, false);
        g.setGravity(Gravity.CENTER);
        iconBox.addView(g, new FrameLayout.LayoutParams(dp(34), dp(34), Gravity.CENTER));
        row.addView(iconBox, new LinearLayout.LayoutParams(dp(34), dp(34)));

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(dp(11), 0, 0, 0);
        TextView t1 = text(title, 13.5f, INK, false);
        t1.setMaxLines(1);
        t1.setEllipsize(android.text.TextUtils.TruncateAt.END);
        texts.addView(t1);
        if (subtitle != null && !subtitle.isEmpty()) {
            TextView t2 = text(subtitle, 10, SUB, false);
            t2.setMaxLines(1);
            t2.setEllipsize(android.text.TextUtils.TruncateAt.END);
            texts.addView(t2);
        }
        row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        TextView arrow = text("›", 16, 0xFF98A2B3, false);
        row.addView(arrow);
        row.setOnClickListener(v -> action.run());
        return row;
    }

    private View card(String title, String bodyText) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(13), dp(12), dp(13), dp(12));
        card.setBackground(roundBg(CARD, 12, LINE));
        card.addView(text(title, 13, MINT_DARK, true));
        TextView b = text(bodyText, 11.5f, SUB, false);
        b.setLineSpacing(dp(3), 1f);
        b.setPadding(0, dp(5), 0, 0);
        card.addView(b);
        return card;
    }

    private TextView text(String s, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s == null ? "" : s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private GradientDrawable roundBg(int color, int radiusDp, int strokeColor) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radiusDp));
        if (strokeColor != 0) d.setStroke(dp(1), strokeColor);
        return d;
    }

    private LinearLayout.LayoutParams lp(int w, int h, int top, int bottom) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.topMargin = top;
        p.bottomMargin = bottom;
        return p;
    }

    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                getResources().getDisplayMetrics()));
    }

    private String appVersion() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Throwable t) {
            return "1.5.0056";
        }
    }

    @Override public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        rebuildDesktop();
    }
}
