package com.clearblue.perfboost;

import android.app.Activity;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.provider.Settings;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.widget.ProgressBar;
import android.widget.ImageView;
import android.view.animation.DecelerateInterpolator;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.CheckBox;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.content.DialogInterface;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import rikka.shizuku.Shizuku;

/**
 * 性能提升插件：主页四模式 + 更多优化 + 电量魔法师；品牌页按截图分四个入口。
 * 所有系统动作都经过 Perf / Shell，权限不足时只提示，不假装执行成功。
 */
public class MainActivity extends Activity {

    private static final int REQ_SHIZUKU = 4401;
    private static final int REQ_OVERLAY = 4403;
    private static final int REQ_NOTIF = 4404;

    private Palette p;
    private SharedPreferences sp;
    private LinearLayout pageHost;
    private BounceScrollView scroll;
    private FrameLayout stage;
    private LinearLayout track;
    private android.animation.ValueAnimator trackAnim;
    private float trackWidth;
    private LinearLayout bottom;
    private String page = "home";
    private String brand = "";

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final List<ToggleRow> modeRows = new ArrayList<ToggleRow>();
    private final List<ToggleRow> toggles = new ArrayList<ToggleRow>();
    private TextView heroStatus;
    private TextView heroDevice;
    private TextView noticeLine;
    private boolean rebuilding;
    private boolean pendingOverlay;
    private ToggleRow overlayRow;
    private int whitelistTab = 0;
    private java.util.List<WhitelistApp> whitelistApps;
    private boolean whitelistLoading;
    private LinearLayout whitelistBar;


    private final Shizuku.OnRequestPermissionResultListener permListener =
            new Shizuku.OnRequestPermissionResultListener() {
                @Override
                public void onRequestPermissionResult(int requestCode, int grantResult) {
                    if (requestCode != REQ_SHIZUKU) return;
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            if (grantResult == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                                toast("Shizuku 已授权");
                            } else {
                                toast("没有拿到 Shizuku 授权");
                            }
                            rebuild();
                        }
                    });
                }
            };

    @Override public void onConfigurationChanged(android.content.res.Configuration c) {
        super.onConfigurationChanged(c);
        if ("auto".equals(Palette.mode(this)
        ) && ((c.uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES) != p.dark) {
            recreate();
        }
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        
        SpringStyle.install(this);
if (LocaleHelper.applyIntent(this, getIntent())) { recreate(); return; }
        p = Palette.of(this);
        sp = Perf.prefs(this);
        try {
            Shizuku.addRequestPermissionResultListener(permListener);
        } catch (Throwable ignored) {
        }
        buildShell();
        rebuild();
        if (sp.getBoolean("overlay", false) && Settings.canDrawOverlays(this)) {
            try { StatsService.start(this); } catch (Throwable ignored) {}
        }
    }

    @Override
    protected void onDestroy() {
        try {
            Shizuku.removeRequestPermissionResultListener(permListener);
        } catch (Throwable ignored) {
        }
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if ("whitelist".equals(page)) {
            page = "advanced";
            brand = "";
            scroll.scrollTo(0, 0);
            rebuild();
            return;
        }
        if ("branddetail".equals(page)) {
            switchTo("brands");
            return;
        }
        if (!"home".equals(page)) {
            switchTo("home");
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_OVERLAY) {
            if (Settings.canDrawOverlays(this)) {
                pendingOverlay = true;
                startOverlayNow();
            } else {
                pendingOverlay = false;
                if (overlayRow != null) overlayRow.setOnSilently(false);
                toast("没有拿到悬浮窗权限，监控层不会显示");
            }
        }
    }

    private void buildShell() {
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(p.bg);
        setContentView(root, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        stage = new FrameLayout(this);
        root.addView(stage, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        scroll = new BounceScrollView(this);
        scroll.setFillViewport(true);
        stage.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        whitelistBar = Ui.col(this);
        whitelistBar.setBackgroundColor(p.bg);
        whitelistBar.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 8));
        whitelistBar.setVisibility(View.GONE);
        FrameLayout.LayoutParams wlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 94));
        wlp.gravity = Gravity.TOP;
        stage.addView(whitelistBar, wlp);

        pageHost = Ui.col(this);
        pageHost.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 18));
        scroll.addView(pageHost, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        bottom = Ui.row(this);
        bottom.setGravity(Gravity.CENTER);
        bottom.setPadding(Ui.dp(this, 14), Ui.dp(this, 6), Ui.dp(this, 14), Ui.dp(this, 8));
        bottom.setBackgroundColor(p.bg);
        root.addView(bottom, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 66)));
        buildBottom();
        Anim.appearOnScroll(pageHost, 1f);
    }

    private void buildBottom() {
        bottom.removeAllViews();
        LinearLayout wrap = Ui.row(this);
        wrap.setPadding(Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4));
        wrap.setBackground(Ui.bgStroke(this, p.surface, 18, p.divider, 1));
        wrap.addView(nav("首页", "home", page.equals("home")),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        wrap.addView(nav("高级", "advanced", page.equals("advanced")),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        wrap.addView(nav("品牌", "brands", page.equals("brands") || page.equals("branddetail")),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        wrap.addView(nav("监控", "monitor", page.equals("monitor")),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        bottom.addView(wrap, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 48)));
    }

    private View nav(String text, final String target, boolean active) {
        LinearLayout c = Ui.col(this);
        c.setGravity(Gravity.CENTER);
        c.setBackground(Ui.bg(this, active ? p.primary : Color.TRANSPARENT, 14));
        TextView label = Ui.tv(this, text, 13, active ? p.onPrimary : p.textSub, active);
        label.setGravity(Gravity.CENTER);
        c.addView(label);
        c.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                switchTo(target);
            }
        });
        return c;
    }

    private int pageIndex(String p) {
        if ("whitelist".equals(p)) return 1;
        if ("home".equals(p)) return 0;
        if ("advanced".equals(p)) return 1;
        if ("monitor".equals(p)) return 3;
        return 2;
    }

    private void switchTo(String target) {
        int from = pageIndex(page);
        int to = pageIndex(target);
        if (to == from && track == null) {
            page = target;
            brand = "";
            scroll.scrollTo(0, 0);
            rebuild();
            return;
        }
        float w = scroll.getWidth();
        if (w <= 0) w = getResources().getDisplayMetrics().widthPixels;
        trackWidth = Math.max(1, w);

        if (track == null) {
            /* 翻页时旧页先藏起来，避免轨道下面再露出一张一模一样的页面。 */
            scroll.setVisibility(View.INVISIBLE);
            track = new LinearLayout(this);
            track.setOrientation(LinearLayout.HORIZONTAL);
            track.setClipChildren(false);
            track.setBackgroundColor(p.bg);
            stage.addView(track, new FrameLayout.LayoutParams(
                    (int) (trackWidth * 4), ViewGroup.LayoutParams.MATCH_PARENT));
            /* 四页全部按真实页面排在一条横向轨道上，整条一起平移。 */
            for (int i = 0; i < 4; i++) {
                FrameLayout holder = buildHolder(i);
                holder.setBackgroundColor(p.bg);
                track.addView(holder, new LinearLayout.LayoutParams(
                        (int) trackWidth, ViewGroup.LayoutParams.MATCH_PARENT));
            }
            track.setTranslationX(-from * trackWidth);
        }

        page = target;
        brand = "";
        buildBottom();

        final float txFrom = track.getTranslationX();
        final float txTo = -to * trackWidth;
        if (trackAnim != null) {
            android.animation.ValueAnimator old = trackAnim;
            trackAnim = null;
            old.cancel();
        }
        if (Math.abs(txTo - txFrom) < 0.5f) {
            finishTrack();
            return;
        }
        int dist = Math.max(1, Math.round(Math.abs(txTo - txFrom) / trackWidth));
        final android.animation.ValueAnimator anim = android.animation.ValueAnimator.ofFloat(0f, 1f);
        trackAnim = anim;
        anim.setDuration((long) (520 + 180 * dist));
        anim.setInterpolator(new DecelerateInterpolator(2.2f));
        anim.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(android.animation.ValueAnimator v) {
                track.setTranslationX(txFrom + (txTo - txFrom) * (float) v.getAnimatedValue());
            }
        });
        anim.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator a) {
                if (trackAnim != anim) return;
                trackAnim = null;
                finishTrack();
            }
        });
        anim.start();
    }

    private void finishTrack() {
        if (track == null) return;
        scroll.scrollTo(0, 0);
        rebuild();
        scroll.setVisibility(View.VISIBLE);
        stage.removeView(track);
        track = null;
    }

    private String pageName(int i) {
        if (i == 0) return "home";
        if (i == 1) return "advanced";
        if (i == 2) return "brands";
        return "monitor";
    }

    private FrameLayout buildHolder(int tab) {
        FrameLayout holder = new FrameLayout(this);
        LinearLayout host = buildPageContent(tab);
        BounceScrollView pageScroll = new BounceScrollView(this);
        pageScroll.setFillViewport(true);
        pageScroll.setBackgroundColor(p.bg);
        pageScroll.addView(host, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        holder.addView(pageScroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return holder;
    }

    /** 按页构建真实内容，不切当前 pageHost。 */
    private LinearLayout buildPageContent(int index) {
        LinearLayout savedHost = pageHost;
        String savedPage = page;
        String savedBrand = brand;
        java.util.List<ToggleRow> savedToggles = new java.util.ArrayList<ToggleRow>(toggles);
        java.util.List<ToggleRow> savedModes = new java.util.ArrayList<ToggleRow>(modeRows);
        ToggleRow savedOverlay = overlayRow;
        try {
            LinearLayout host = Ui.col(this);
            host.setBackgroundColor(p.bg);
            host.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 18));
            pageHost = host;
            page = pageName(index);
            brand = "";
            if (index == 0) buildHome();
            else if (index == 1) buildAdvanced();
            else if (index == 2) buildBrandIndex();
            else buildMonitor();
            return host;
        } finally {
            pageHost = savedHost;
            page = savedPage;
            brand = savedBrand;
            toggles.clear(); toggles.addAll(savedToggles);
            modeRows.clear(); modeRows.addAll(savedModes);
            overlayRow = savedOverlay;
        }
    }

    private void rebuild() {
        if (rebuilding) return;
        rebuilding = true;
        boolean wl = "whitelist".equals(page);
        whitelistBar.setVisibility(wl ? View.VISIBLE : View.GONE);
        pageHost.setPadding(Ui.dp(this, 16), Ui.dp(this, wl ? 104 : 12), Ui.dp(this, 16), Ui.dp(this, 18));
        if (wl) buildWhitelistBar();
        pageHost.removeAllViews();
        modeRows.clear();
        toggles.clear();
        if ("branddetail".equals(page)) buildBrandDetail();
        else if ("whitelist".equals(page)) buildWhitelistPage();
        else if ("brands".equals(page)) buildBrandIndex();
        else if ("advanced".equals(page)) buildAdvanced();
        else if ("monitor".equals(page)) buildMonitor();
        else buildHome();
        buildBottom();
        pageHost.post(new Runnable() {
            @Override public void run() {
                Anim.revealVisibleNow(pageHost);
            }
        });
        rebuilding = false;
    }

    private void buildHome() {
        addHero("性能提升", "用 Shizuku 调系统参数，不支持的手机会直接说，不会把没执行当成成功。");

        if (!Shell.canRun()) {
            addPermissionCard();
        }

        TextView modeTitle = section("模式");
        pageHost.addView(modeTitle);
        String mode = sp.getString("mode", "");
        ToggleRow perf = toggle("性能模式", "让 CPU 尽量跑在高频；耗电和发热会明显一点。",
                Perf.MODE_PERFORMANCE.equals(mode), new ToggleAction() {
                    @Override
                    public void onChanged(ToggleRow row, boolean on) {
                        chooseMode(row, Perf.MODE_PERFORMANCE, on);
                    }
                });
        ToggleRow bal = toggle("均衡模式", "性能和耗电取中间，适合日常一直开着。",
                Perf.MODE_BALANCED.equals(mode), new ToggleAction() {
                    @Override
                    public void onChanged(ToggleRow row, boolean on) {
                        chooseMode(row, Perf.MODE_BALANCED, on);
                    }
                });
        ToggleRow tomb = toggle("墓碑模式", "冻结后台缓存进程，压住偷跑和内存占用。",
                Perf.MODE_TOMBSTONE.equals(mode), new ToggleAction() {
                    @Override
                    public void onChanged(ToggleRow row, boolean on) {
                        chooseMode(row, Perf.MODE_TOMBSTONE, on);
                    }
                });
        ToggleRow saver = toggle("省电模式", "打开系统省电限制，后台活动会被收紧。",
                Perf.MODE_BATTERY.equals(mode), new ToggleAction() {
                    @Override
                    public void onChanged(ToggleRow row, boolean on) {
                        chooseMode(row, Perf.MODE_BATTERY, on);
                    }
                });
        modeRows.add(perf);
        modeRows.add(bal);
        modeRows.add(tomb);
        modeRows.add(saver);
        pageHost.addView(perf);
        pageHost.addView(bal);
        pageHost.addView(tomb);
        pageHost.addView(saver);

        TextView modeNote = note("性能与均衡只能留一个；手动关掉会恢复默认，被另一个开关顶掉时不会再重复执行命令。");
        pageHost.addView(modeNote);

        pageHost.addView(section("执行方案与边界"));
        LinearLayout wayCard = card();
        wayCard.addView(Ui.tv(this, "Shizuku 方案", 13, p.text, true));
        wayCard.addView(Ui.tv(this, "能改系统设置、部分 sysfs 和 cmd 开关，不用 root。重启后部分值会回到系统默认；厂商私有调度不一定受控。",
                11.5f, p.textSub));
        wayCard.addView(Ui.tv(this, "Root 方案", 13, p.text, true));
        wayCard.addView(Ui.tv(this, "能直接写 CPU/GPU 频率、温控节点，权限最完整。写错节点可能死机或过热保护，所有动作都要二次确认，也只保证当前开机有效。",
                11.5f, p.textSub));
        wayCard.addView(Ui.tv(this, "普通方案", 13, p.text, true));
        wayCard.addView(Ui.tv(this, "没有 Shizuku 也没有 root 时只读取状态和曲线，不执行任何写入；页面不会把“没执行”显示成“已优化”。",
                11.5f, p.textSub));
        pageHost.addView(wayCard);

        pageHost.addView(section("更多优化"));
        ToggleRow wifi = toggle("WiFi 提升", "降低 WiFi 扫描节流，减少断流和重连等待。",
                sp.getBoolean("wifi", false), new ToggleAction() {
                    @Override
                    public void onChanged(ToggleRow row, boolean on) {
                        act(row, "WiFi 提升", "wifi", on);
                    }
                });
        ToggleRow touch = toggle("增强触控 Pro", "尝试打开系统触控灵敏度，部分 ROM 没有这个键。",
                sp.getBoolean("touch", false), new ToggleAction() {
                    @Override
                    public void onChanged(ToggleRow row, boolean on) {
                        act(row, "增强触控", "touch", on);
                    }
                });
        pageHost.addView(wifi);
        pageHost.addView(touch);

        pageHost.addView(linkRow("激活 Scene", "已安装 Scene 就打开它；插件只负责唤起，不替它执行脚本。", "打开", new Runnable() {
            @Override
            public void run() {
                Perf.Report r = Perf.scene(MainActivity.this);
                toast(r.detail);
            }
        }));
        float anim = sp.getFloat("anim_scale", 1f);
        pageHost.addView(linkRow("动画微调", String.format(Locale.US, "当前 %.2f，范围 0.00 - 10.00", anim), "调节", new Runnable() {
            @Override
            public void run() {
                showAnimationDialog();
            }
        }));

        pageHost.addView(batteryCard());
        pageHost.addView(note("高级性能、后台清理和监控在底栏单独成页，主页只保留日常用的模式和电量。"));
        pageHost.addView(note("提示：品牌专属页里的机型命令差异很大。能执行的会真的执行；没有公开接口的开关只会记录选择，并在下面写清楚，不会假装系统已经改了。"));
        pageHost.addView(section("最近一次动作"));
        noticeLine = Ui.tv(this, sp.getString("last_action", "还没有执行过动作"), 12, p.textSub);
        noticeLine.setPadding(Ui.dp(this, 2), 0, Ui.dp(this, 2), 0);
        pageHost.addView(noticeLine);
    }

    private void buildAdvanced() {
        addHero("高级性能", "CPU/GPU 调频、温控、渲染、后台与悬浮窗都在这一页；每项执行前都要你二次确认。");
        if (!Shell.canRun()) addPermissionCard();
        pageHost.addView(section("高级性能"));
        pageHost.addView(advancedCard());
        pageHost.addView(section("榨干性能目录 · 200 项"));
        pageHost.addView(catalogCard());
        pageHost.addView(section("后台与悬浮窗"));
        pageHost.addView(backstageCard());
        pageHost.addView(note("写不进去的项会直接提示失败，不会保留一个看起来开着的假开关。"));
    }

    private void buildMonitor() {
        addHero("性能监控", "左下角悬浮层，每秒刷新；5 种布局、透明度都可以改，触摸全部穿透。");
        pageHost.addView(section("悬浮层"));
        pageHost.addView(monitorCard());
        pageHost.addView(section("显示格式与透明度"));
        pageHost.addView(monitorSettingsCard());
        pageHost.addView(note("曲线来自本机 /proc/stat、GPU sysfs 和屏幕帧率采样；读不到的项会显示 --，不会补假数据。"));
        pageHost.addView(section("外观"));
        pageHost.addView(themeCard());
    }

    private LinearLayout themeCard() {
        LinearLayout card = card();
        card.addView(Ui.tv(this, "插件外观", 16, p.text, true));
        TextView d = Ui.tv(this, "当前：" + Palette.label(Palette.mode(this)) + "。切换后整页重绘。", 12.5f, p.textSub);
        d.setPadding(0, Ui.dp(this, 5), 0, Ui.dp(this, 8));
        card.addView(d);
        LinearLayout row = Ui.row(this);
        String[] modes = {"auto", "light", "dark"};
        String[] labels = {"跟随系统", "浅色", "深色"};
        for (int i = 0; i < 3; i++) {
            final String mode = modes[i];
            TextView b = Ui.tv(this, labels[i], 12.5f,
                    mode.equals(Palette.mode(this)) ? p.onPrimary : p.text, true);
            b.setGravity(Gravity.CENTER);
            b.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));
            b.setBackground(Ui.bg(this, mode.equals(Palette.mode(this)) ? p.primary : p.surfaceAlt, 12));
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Palette.setMode(MainActivity.this, mode);
                    recreate();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, 42), 1f);
            lp.rightMargin = Ui.dp(this, 8);
            row.addView(b, lp);
        }
        card.addView(row);
        return card;
    }

    private LinearLayout monitorSettingsCard() {
        LinearLayout card = card();
        card.addView(Ui.tv(this, "监控外观", 16, p.text, true));
        TextView d = Ui.tv(this, "格式切换和透明度会立即作用到正在显示的悬浮层。", 12.5f, p.textSub);
        d.setPadding(0, Ui.dp(this, 5), 0, Ui.dp(this, 8));
        card.addView(d);
        final String[] names = {"标准卡片", "紧凑竖条", "横向仪表条", "云电脑挤扁横条", "透明纯曲线"};
        final String[] descs = {
                "216×138 的深色卡片，三条曲线完整显示。",
                "150×104，字更小，适合边玩边瞄一眼。",
                "310×76，指标一行排开，曲线在下面。",
                "全部内容横向排列，FPS 只留一个很小的波动图。",
                "去掉卡片底色，只保留文字和曲线。"
        };
        int current = sp.getInt("stats_format", 0);
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            card.addView(radio(names[i] + " · " + descs[i], current == i, new Runnable() {
                @Override public void run() { setStatsFormat(idx); }
            }));
        }
        card.addView(Ui.tv(this, "透明度", 14, p.text, true));
        final TextView pct = Ui.tv(this, sp.getInt("stats_opacity", 82) + "%", 12, p.primary, true);
        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(pct, new LinearLayout.LayoutParams(Ui.dp(this, 48), ViewGroup.LayoutParams.WRAP_CONTENT));
        final SeekBar bar = new SeekBar(this);
        final int old = sp.getInt("stats_opacity", 82);
        bar.setMax(100);
        bar.setProgress(old);
        bar.setPadding(0, 0, 0, 0);
        row.addView(bar, new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1f));
        card.addView(row);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int value, boolean fromUser) {
                pct.setText(value + "%");
            }
            @Override public void onStartTrackingTouch(SeekBar sb) { }
            @Override public void onStopTrackingTouch(SeekBar sb) {
                final int value = sb.getProgress();
                confirmStyled("调整监控透明度", "把悬浮层透明度设为 " + value + "%？会立即重载悬浮层。", new Runnable() {
                    @Override public void run() { setStatsOpacity(value); }
                }, new Runnable() {
                    @Override public void run() { bar.setProgress(old); pct.setText(old + "%"); }
                });
            }
        });
        card.addView(note("透明度最低 18%，避免完全看不见；悬浮层始终在左下角，不接收点击。"));
        return card;
    }

    private void setStatsFormat(int format) {
        sp.edit().putInt("stats_format", format).apply();
        if (StatsService.running) StatsService.restart(this);
        toast("监控格式已切换；下次显示立即生效");
        rebuild();
    }

    private void setStatsOpacity(int opacity) {
        sp.edit().putInt("stats_opacity", opacity).apply();
        if (StatsService.running) StatsService.restart(this);
        toast("监控透明度已设为 " + opacity + "%");
        rebuild();
    }

    private void addHero(String title, String sub) {
        LinearLayout hero = Ui.col(this);
        hero.setPadding(Ui.dp(this, 18), Ui.dp(this, 16), Ui.dp(this, 18), Ui.dp(this, 16));
        hero.setBackground(Ui.bg(this, p.deep, 22));

        LinearLayout top = Ui.row(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView kicker = Ui.tv(this, "SYSTEM / PERF", 10, p.onPrimary, true);
        kicker.setLetterSpacing(0.08f);
        kicker.setBackground(Ui.bg(this, p.primary, 7));
        kicker.setPadding(Ui.dp(this, 8), Ui.dp(this, 3), Ui.dp(this, 8), Ui.dp(this, 3));
        top.addView(kicker);
        top.addView(Ui.tv(this, "  " + Perf.brandName(Perf.brandKey()), 11, 0xCCFFFFFF),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        hero.addView(top);

        TextView h = Ui.tv(this, title, 27, 0xFFFFFFFF, true);
        h.setPadding(0, Ui.dp(this, 11), 0, 0);
        hero.addView(h);
        TextView s = Ui.tv(this, sub, 13, 0xCCFFFFFF);
        s.setLineSpacing(Ui.dp(this, 3), 1f);
        s.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 12));
        hero.addView(s);

        LinearLayout statusRow = Ui.row(this);
        statusRow.setGravity(Gravity.CENTER_VERTICAL);
        View dot = new View(this);
        dot.setBackground(Ui.bg(this, Shell.canRun() ? 0xFF7BE7C4 : 0xFFE9A65C, 8));
        statusRow.addView(dot, new LinearLayout.LayoutParams(Ui.dp(this, 8), Ui.dp(this, 8)));
        heroStatus = Ui.tv(this, statusText(), 12, 0xE6FFFFFF, true);
        heroStatus.setPadding(Ui.dp(this, 7), 0, 0, 0);
        statusRow.addView(heroStatus, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView action = Ui.tv(this, Shell.canRun() ? "已连接" : "连接", 12, p.onPrimary, true);
        action.setGravity(Gravity.CENTER);
        action.setPadding(Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 6));
        action.setBackground(Ui.bg(this, p.primary, 12));
        action.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                requestShizuku();
            }
        });
        statusRow.addView(action);
        hero.addView(statusRow);

        heroDevice = Ui.tv(this, deviceText(), 11, 0x99FFFFFF);
        heroDevice.setPadding(0, Ui.dp(this, 9), 0, 0);
        hero.addView(heroDevice);
        pageHost.addView(hero);
    }

    private String statusText() {
        if (Shell.ready()) return "Shizuku 已连接，系统命令可以执行";
        if (Shell.hasService()) return "Shizuku 在跑，但还没给这个插件授权";
        if (Shell.rootAvailable()) return "Shizuku 不可用，检测到 root，可尝试 root 执行";
        return "Shizuku 服务未运行";
    }

    private String deviceText() {
        int bp = Perf.batteryPercent(this);
        String brand = Perf.brandName(Perf.brandKey());
        return "本机：" + brand + "  ·  电量 " + (bp < 0 ? "未知" : bp + "%") + "  ·  Android " + android.os.Build.VERSION.RELEASE;
    }

    private void addPermissionCard() {
        LinearLayout card = card();
        TextView t = Ui.tv(this, "先给执行权限", 15, p.text, true);
        card.addView(t);
        TextView d = Ui.tv(this, "这个插件改的是系统设置，优先走 Shizuku 的 shell；没装 Shizuku 但手机有 root 时，也可以直接用 root。两者都没有就只能看页面。", 13, p.textSub);
        d.setLineSpacing(Ui.dp(this, 3), 1f);
        d.setPadding(0, Ui.dp(this, 5), 0, Ui.dp(this, 10));
        card.addView(d);
        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView go = smallButton("请求 Shizuku 授权", p.primary, p.onPrimary);
        go.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                requestShizuku();
            }
        });
        row.addView(go);
        TextView open = smallButton("打开 Shizuku", p.surfaceAlt, p.text);
        open.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openShizuku();
            }
        });
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(0, Ui.dp(this, 38), 1f);
        olp.leftMargin = Ui.dp(this, 8);
        row.addView(open, olp);
        card.addView(row);
        pageHost.addView(card);
    }

    private void requestShizuku() {
        if (!Shell.hasService()) {
            toast("Shizuku 服务没在跑，先去打开 Shizuku");
            openShizuku();
            return;
        }
        if (Shell.hasPermission()) {
            toast("已经授权了");
            rebuild();
            return;
        }
        try {
            Shizuku.requestPermission(REQ_SHIZUKU);
        } catch (Throwable t) {
            toast("请求授权失败，去 Shizuku 里手动给权限");
        }
    }

    private void openShizuku() {
        Intent i = getPackageManager().getLaunchIntentForPackage("moe.shizuku.privileged.api");
        if (i == null) i = getPackageManager().getLaunchIntentForPackage("moe.shizuku.privileged.api.debug");
        if (i != null) {
            try {
                startActivity(i);
                return;
            } catch (Throwable ignored) {
            }
        }
        toast("没找到 Shizuku，先安装 Shizuku 并启动服务");
    }

    private void chooseMode(ToggleRow row, String id, boolean on) {
        if (!Shell.canRun()) {
            row.setOnSilently(false);
            toast("先拿 Shizuku 授权，再切模式");
            requestShizuku();
            return;
        }
        String old = sp.getString("mode", "");
        if (!on) {
            if (!id.equals(old)) {
                row.setOnSilently(false);
                return;
            }
            row.setEnabled(false);
            async("恢复默认", new Job() {
                @Override
                public Perf.Report run() {
                    return Perf.restore(id);
                }
            }, new Done() {
                @Override
                public void done(Perf.Report r) {
                    row.setEnabled(true);
                    row.setOnSilently(false);
                    if (r.ok) {
                        sp.edit().putString("mode", "").apply();
                        saveLast("关闭 " + modeName(id) + "，恢复默认");
                        toast("已恢复默认");
                    } else {
                        toast(r.detail);
                    }
                }
            });
            return;
        }
        if (id.equals(old)) {
            row.setOnSilently(true);
            return;
        }
        for (ToggleRow tr : modeRows) tr.setOnSilently(false);
        row.setOnSilently(true);
        row.setEnabled(false);
        async("切换 " + modeName(id), new Job() {
            @Override
            public Perf.Report run() {
                return Perf.mode(id);
            }
        }, new Done() {
            @Override
            public void done(Perf.Report r) {
                row.setEnabled(true);
                if (r.ok) {
                    sp.edit().putString("mode", id).apply();
                    saveLast("切到 " + modeName(id) + "：" + r.detail);
                    toast("已切到" + modeName(id));
                } else {
                    row.setOnSilently(false);
                    syncModes(old);
                    toast(r.detail);
                }
            }
        });
    }

    private void syncModes(String mode) {
        String[] ids = {Perf.MODE_PERFORMANCE, Perf.MODE_BALANCED, Perf.MODE_TOMBSTONE, Perf.MODE_BATTERY};
        for (int i = 0; i < modeRows.size() && i < ids.length; i++) {
            modeRows.get(i).setOnSilently(ids[i].equals(mode));
        }
    }

    private void act(final ToggleRow row, final String label,
                     final String key, final boolean on) {
        if (!Shell.canRun()) {
            row.setOnSilently(!on);
            toast("先拿 Shizuku 授权");
            requestShizuku();
            return;
        }
        row.setEnabled(false);
        async(label, new Job() {
            @Override
            public Perf.Report run() {
                if ("wifi".equals(key)) return Perf.wifi(on);
                if ("touch".equals(key)) return Perf.touch(on);
                return Perf.saveOnly(MainActivity.this, key, on);
            }
        }, new Done() {
            @Override
            public void done(Perf.Report r) {
                row.setEnabled(true);
                if (r.ok) {
                    row.setOnSilently(on);
                    sp.edit().putBoolean(key, on).apply();
                    saveLast(label + (on ? " 已打开：" : " 已关闭：") + r.detail);
                    toast(r.detail);
                } else {
                    row.setOnSilently(!on);
                    toast(r.detail);
                }
            }
        });
    }

    private LinearLayout batteryCard() {
        LinearLayout card = card();
        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(Ui.tv(this, "电量魔法师", 16, p.text, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final TextView pct = Ui.tv(this, Perf.batteryPercent(this) + "%", 16, p.primary, true);
        head.addView(pct);
        card.addView(head);
        TextView d = Ui.tv(this, "拖动滑杆写系统显示值，点下面的按钮恢复真实电量。", 12.5f, p.textSub);
        d.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 8));
        card.addView(d);

        final SeekBar bar = new SeekBar(this);
        bar.setMax(100);
        bar.setProgress(Math.max(0, Perf.batteryPercent(this)));
        try {
            bar.setProgressTintList(android.content.res.ColorStateList.valueOf(p.primary));
            bar.setThumbTintList(android.content.res.ColorStateList.valueOf(p.primary));
        } catch (Throwable ignored) {
        }
        card.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 38)));
        final TextView state = Ui.tv(this, "滑到目标数值，松手后自动执行", 11.5f, p.textSub);
        card.addView(state);

        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                pct.setText(progress + "%");
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) { }
            @Override public void onStopTrackingTouch(SeekBar seekBar) {
                final int v = seekBar.getProgress();
                confirmStyled("电量显示 " + v + "%", "会修改系统“显示电量”，不是真实电量；重启或恢复后会还原。确定继续？", new Runnable() {
                    @Override public void run() {
                        state.setText("正在写入 " + v + "% ...");
                        goJob("电量显示 " + v + "%", new Job() {
                            @Override public Perf.Report run() { return Perf.battery(v); }
                        }, new Done() {
                            @Override public void done(Perf.Report r) {
                                state.setText(r.ok ? "显示值已写成 " + v + "%" : r.detail);
                                saveLast("电量显示 " + v + "%：" + r.detail);
                                toast(r.ok ? "显示值已写成 " + v + "%" : r.detail);
                            }
                        });
                    }
                }, new Runnable() {
                    @Override public void run() {
                        int real = Math.max(0, Perf.batteryPercent(MainActivity.this));
                        pct.setText(real + "%");
                        seekBar.setProgress(real);
                    }
                });
            }
        });

        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView restore = textAction("恢复真实电量");
        restore.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                confirmStyled("恢复真实电量", "会重置 dumpsys battery，让系统回到真实电量显示。确定继续？", new Runnable() {
                    @Override public void run() {
                        goJob("恢复电量", new Job() {
                            @Override public Perf.Report run() { return Perf.resetBattery(); }
                        }, new Done() {
                            @Override public void done(Perf.Report r) {
                                toast(r.ok ? "已恢复真实电量" : r.detail);
                                saveLast("恢复真实电量：" + r.detail);
                                pct.setText(Math.max(0, Perf.batteryPercent(MainActivity.this)) + "%");
                                bar.setProgress(Math.max(0, Perf.batteryPercent(MainActivity.this)));
                            }
                        });
                    }
                }, null);
            }
        });
        row.addView(restore);
        row.addView(Ui.tv(this, "滑动后自动执行", 11, p.textSub),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(row);

        LinearLayout fake = Ui.row(this);
        fake.setGravity(Gravity.CENTER_VERTICAL);
        TextView charge = textAction("假充电");
        charge.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                confirmStyled("假充电", "只会让系统显示成“正在充电”，不会真的充电。确定继续？", new Runnable() {
                    @Override public void run() {
                        goJob("假充电", new Job() {
                            @Override public Perf.Report run() { return Perf.fakeCharging(true); }
                        }, new Done() {
                            @Override public void done(Perf.Report r) {
                                toast(r.ok ? "已显示为充电中" : r.detail);
                                saveLast("假充电：" + r.detail);
                            }
                        });
                    }
                }, null);
            }
        });
        fake.addView(charge);
        TextView uncharge = textAction("假不充电");
        uncharge.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                confirmStyled("假不充电", "只会让系统显示成“未充电”，不会改真实供电。确定继续？", new Runnable() {
                    @Override public void run() {
                        goJob("假不充电", new Job() {
                            @Override public Perf.Report run() { return Perf.fakeCharging(false); }
                        }, new Done() {
                            @Override public void done(Perf.Report r) {
                                toast(r.ok ? "已显示为未充电" : r.detail);
                                saveLast("假不充电：" + r.detail);
                            }
                        });
                    }
                }, null);
            }
        });
        LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ulp.leftMargin = Ui.dp(this, 24);
        fake.addView(uncharge, ulp);
        card.addView(fake);

        TextView warn = Ui.tv(this, "只改系统显示的调试值，不改真实电量；重启或点“恢复真实电量”会还原。", 11, p.amber());
        warn.setPadding(0, Ui.dp(this, 8), 0, 0);
        card.addView(warn);
        return card;
    }

    private void showAnimationDialog() {
        if (!Shell.canRun()) {
            toast("先拿 Shizuku 授权");
            requestShizuku();
            return;
        }
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = Ui.col(this);
        box.setPadding(Ui.dp(this, 18), Ui.dp(this, 16), Ui.dp(this, 18), Ui.dp(this, 12));
        box.setBackground(Ui.bg(this, p.surface, 22));
        box.addView(Ui.tv(this, "动画微调", 17, p.text, true));
        TextView sub = Ui.tv(this, "系统动画速度，1.00 是默认，0 会关闭动画。", 12.5f, p.textSub);
        sub.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 10));
        box.addView(sub);
        final TextView value = Ui.tv(this, "", 20, p.primary, true);
        box.addView(value);
        final SeekBar bar = new SeekBar(this);
        bar.setMax(1000);
        float old = sp.getFloat("anim_scale", 1f);
        bar.setProgress((int) (old * 100));
        try {
            bar.setProgressTintList(android.content.res.ColorStateList.valueOf(p.primary));
            bar.setThumbTintList(android.content.res.ColorStateList.valueOf(p.primary));
        } catch (Throwable ignored) {
        }
        box.addView(bar);
        final TextView v = value;
        v.setText(String.format(Locale.US, "%.2f", old));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                v.setText(String.format(Locale.US, "%.2f", progress / 100f));
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) { }
            @Override public void onStopTrackingTouch(SeekBar seekBar) { }
        });
        LinearLayout btns = Ui.row(this);
        btns.setGravity(Gravity.END);
        TextView cancel = smallButton("取消", p.surfaceAlt, p.text);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { d.dismiss(); }
        });
        btns.addView(cancel);
        TextView ok = smallButton("应用", p.primary, p.onPrimary);
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 40));
        olp.leftMargin = Ui.dp(this, 8);
        ok.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) {
                final float target = bar.getProgress() / 100f;
                d.dismiss();
                goJob("动画微调 " + String.format(Locale.US, "%.2f", target), new Job() {
                    @Override public Perf.Report run() {
                        return Perf.animation(target);
                    }
                }, new Done() {
                    @Override public void done(Perf.Report r) {
                        if (r.ok) {
                            sp.edit().putFloat("anim_scale", target).apply();
                            saveLast("动画 " + String.format(Locale.US, "%.2f", target) + "：" + r.detail);
                            toast("动画已调到 " + String.format(Locale.US, "%.2f", target));
                            rebuild();
                        } else {
                            toast(r.detail);
                        }
                    }
                });
            }
        });
        btns.addView(ok, olp);
        box.addView(btns);
        d.setContentView(box);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout((int) (getResources().getDisplayMetrics().widthPixels * 0.9f),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        d.show();
        SpringStyle.animateDialog(d);
    }

    private void buildBrandIndex() {
        addHero("品牌专属", "不自动识别，按你自己手机的品牌进去。不同 ROM 的命令不一样，能执行的就执行，不能执行的会写原因。");
        pageHost.addView(section("选择你的手机品牌"));
        LinearLayout grid = Ui.col(this);
        addBrandCard(grid, "vivo", "vivo / iQOO", "OriginOS 专属优化", 0);
        addBrandCard(grid, "oppo", "OPPO / 1+ / 真我", "ColorOS 专属优化", 1);
        addBrandCard(grid, "xiaomi", "小米 / 红米", "HyperOS / MIUI 专属优化", 2);
        addBrandCard(grid, "honor", "荣耀", "MagicOS 专属优化", 3);
        pageHost.addView(grid);
        pageHost.addView(note("本机检测到的是 " + Perf.brandName(Perf.brandKey()) + "，但这里不会替你自动切页。"));
    }

    private void addBrandCard(LinearLayout parent, final String key, String name, String desc, int index) {
        LinearLayout row = Ui.row(this);
        if (index % 2 == 0) row.setPadding(0, 0, Ui.dp(this, 5), 0);
        else row.setPadding(Ui.dp(this, 5), 0, 0, 0);
        LinearLayout card = Ui.col(this);
        card.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14));
        card.setBackground(Ui.bgStroke(this, p.surface, 18, p.divider, 1));
        card.setMinimumHeight(Ui.dp(this, 104));
        card.addView(Ui.tv(this, name, 16, p.text, true));
        TextView d = Ui.tv(this, desc, 11.5f, p.textSub);
        d.setPadding(0, Ui.dp(this, 4), 0, 0);
        card.addView(d);
        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                brand = key;
                page = "branddetail";
                scroll.scrollTo(0, 0);
                rebuild();
            }
        });
        row.addView(card, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        parent.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 112)));
        View gap = Ui.spacer(this, 10);
        parent.addView(gap);
    }

    private void buildBrandDetail() {
        LinearLayout back = Ui.row(this);
        back.setGravity(Gravity.CENTER_VERTICAL);
        back.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 6));
        TextView arrow = Ui.tv(this, "←", 20, p.primary, true);
        arrow.setPadding(0, 0, Ui.dp(this, 8), 0);
        back.addView(arrow);
        back.addView(Ui.tv(this, "品牌专属", 13, p.textSub));
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                page = "brands"; brand = ""; scroll.scrollTo(0, 0); rebuild();
            }
        });
        pageHost.addView(back);
        addHero(Perf.brandName(brand), "该品牌的专属动作，命令通过 Shizuku 执行。没有公开接口的开关只记录选择，不改系统。");

        if ("vivo".equals(brand)) {
            pageHost.addView(section("性能与调度"));
            pageHost.addView(brandToggle("vivo_super", "超级性能模式", "尽量拉高 CPU 频率，优先性能。", "super", "vivo", true));
            pageHost.addView(brandToggle("vivo_daily", "日常顺滑", "回到均衡调度，适合日常使用。", "daily", "vivo", true));
            pageHost.addView(brandToggle("vivo_dry", "超级性能模式【榨干】", "高性能模式再压一次，发热会明显。", "super", "vivo", false));
            pageHost.addView(brandToggle("vivo_orange", "超级性能模式(Orange5+)", "Orange5+ 机型的兼容入口，实际仍走公开高性能设置。", "super", "vivo", false));
            pageHost.addView(brandToggle("vivo_sched", "调度优化", "把 CPU 调到性能调度并锁最高频；关闭恢复默认。", "sched", "vivo", false));
            pageHost.addView(brandToggle("vivo_display", "显示优化", "拉满刷新率并关闭窗口模糊；关闭恢复。", "display", "vivo", false));

            pageHost.addView(section("全局高帧率"));
            pageHost.addView(brandToggle("vivo_interp", "全局高帧率", "把刷新率下限拉高，减少掉帧；这不是厂商的 MEMC 插帧。", "refresh", "vivo", true));
            pageHost.addView(note("真正的插帧由系统或 Scene 的脚本处理，插件只做公开的刷新率设置，不冒充插帧。"));
            pageHost.addView(section("插帧方案"));
            pageHost.addView(radio("方案一", "1".equals(sp.getString("vivo_plan", "1")), new Runnable() {
                @Override public void run() { savePlan("vivo", "1"); }
            }));
            pageHost.addView(radio("方案二", "2".equals(sp.getString("vivo_plan", "1")), new Runnable() {
                @Override public void run() { savePlan("vivo", "2"); }
            }));
            pageHost.addView(section("刷新率"));
            pageHost.addView(radio("120Hz", "120".equals(sp.getString("vivo_refresh", "120")), new Runnable() {
                @Override public void run() { setBrandRefresh("vivo", 120); }
            }));
            pageHost.addView(radio("144Hz", "144".equals(sp.getString("vivo_refresh", "120")), new Runnable() {
                @Override public void run() { setBrandRefresh("vivo", 144); }
            }));

            pageHost.addView(section("高温保护"));
            pageHost.addView(brandToggle("vivo_thermal", "高温保护", "开启保持系统温控；关闭会尝试解除温控降频，发热和稳定性风险很高。", "thermalProtect", "vivo", true));
            pageHost.addView(note("低档=恢复系统温控；高档=解除温控降频，属于高风险档位。"));
            pageHost.addView(radio("低档", !sp.getBoolean("vivo_thermal_release", false), new Runnable() {
                @Override public void run() { setThermal(false); }
            }));
            pageHost.addView(radio("高档", sp.getBoolean("vivo_thermal_release", false), new Runnable() {
                @Override public void run() { setThermal(true); }
            }));
        } else if ("oppo".equals(brand)) {
            pageHost.addView(section("性能"));
            pageHost.addView(brandToggle("oppo_super", "超级性能模式", "高性能调度，适合游戏和重负载。", "super", "oppo", true));
            pageHost.addView(brandToggle("oppo_pro", "超级性能模式 Pro", "再往高性能推一档，发热会更明显。", "super", "oppo", false));
            pageHost.addView(brandToggle("oppo_refresh", "全局高刷", "把刷新率下限拉到 120Hz。", "refresh", "oppo", true));
            pageHost.addView(brandToggle("oppo_seconds", "状态栏显示秒", "部分 ColorOS 版本支持这个系统键。", "seconds", "oppo", false));
            pageHost.addView(note("OPPO/1+/真我 的机型差异很大，Pro 和部分高刷开关可能只在一部分 ROM 上生效。"));
        } else if ("xiaomi".equals(brand)) {
            pageHost.addView(section("性能"));
            pageHost.addView(brandToggle("xiaomi_super", "超级性能模式【榨干】", "高性能调度，适合短时间重负载。", "super", "xiaomi", true));
            pageHost.addView(brandToggle("xiaomi_daily", "日常顺滑模式", "均衡调度，优先稳定和耗电。", "daily", "xiaomi", true));
            pageHost.addView(brandToggle("xiaomi_refresh", "全局高刷", "把刷新率下限拉到 120Hz。", "refresh", "xiaomi", true));
            pageHost.addView(note("HyperOS / MIUI 的高刷和性能模式是否真正生效，取决于机型和系统版本。"));
        } else if ("honor".equals(brand)) {
            pageHost.addView(section("性能"));
            pageHost.addView(brandToggle("honor_super", "超级性能模式【榨干】", "高性能调度，适合重负载。", "super", "honor", true));
            pageHost.addView(brandToggle("honor_daily", "日常模式", "均衡调度，优先稳定。", "daily", "honor", true));
            pageHost.addView(section("刷新率"));
            pageHost.addView(brandToggle("honor_120", "全局高刷 120Hz", "把刷新率下限拉到 120Hz。", "refresh120", "honor", false));
            pageHost.addView(brandToggle("honor_144", "全局高刷 144Hz", "把刷新率下限拉到 144Hz，部分屏幕不支持。", "refresh144", "honor", false));
            pageHost.addView(note("120Hz 和 144Hz 二选一；选一个会把另一个关掉。"));
        } else {
            pageHost.addView(section("通用入口"));
            pageHost.addView(brandToggle("other_super", "高性能模式", "尽量走高性能调度。", "super", "other", true));
            pageHost.addView(brandToggle("other_daily", "日常模式", "回到均衡调度。", "daily", "other", true));
            pageHost.addView(brandToggle("other_refresh", "全局高刷", "把刷新率下限拉到 120Hz。", "refresh", "other", true));
        }

        TextView diag = smallButton("查看当前温控状态", p.surfaceAlt, p.text);
        diag.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                new Thread(new Runnable() {
                    @Override public void run() {
                        final String s = Perf.thermalStatus();
                        ui.post(new Runnable() {
                            @Override public void run() { toast(s); }
                        });
                    }
                }, "thermal-read").start();
            }
        });
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 42));
        dlp.topMargin = Ui.dp(this, 10);
        pageHost.addView(diag, dlp);
    }

    private ToggleRow brandToggle(final String key, String title, String desc,
                                  final String action, final String b, boolean def) {
        final boolean initial = sp.getBoolean(key, def);
        ToggleRow row = toggle(title, desc, initial, new ToggleAction() {
            @Override public void onChanged(ToggleRow r, boolean on) {
                applyBrandToggle(r, key, action, b, on);
            }
        });
        row.key = key;
        return row;
    }

    private void applyBrandToggle(final ToggleRow row, final String key, final String action,
                                  final String b, final boolean on) {
        if (!Shell.canRun()) {
            row.setOnSilently(!on);
            toast("先拿 Shizuku 授权");
            requestShizuku();
            return;
        }
        row.setEnabled(false);
        async(key + (on ? " 打开" : " 关闭"), new Job() {
            @Override public Perf.Report run() {
                if ("thermalProtect".equals(action)) return on ? Perf.thermalOverride(false) : Perf.thermalOverride(true);
                if ("sched".equals(action)) return Perf.cpuLock(on);
                if ("display".equals(action)) return Perf.displayOptimize(MainActivity.this, on);
                if ("thermal".equals(action)) return Perf.thermalOverride(on);
                if ("seconds".equals(action)) return Perf.clockSeconds(on);
                if ("refresh120".equals(action)) return on ? Perf.refresh(120) : Perf.resetRefresh();
                if ("refresh144".equals(action)) return on ? Perf.refresh(144) : Perf.resetRefresh();
                if ("refresh".equals(action)) return on ? Perf.refresh(120) : Perf.resetRefresh();
                if (!on && ("super".equals(action) || "daily".equals(action))) return Perf.restore("");
                return Perf.brandAction(b, action, 120);
            }
        }, new Done() {
            @Override public void done(Perf.Report r) {
                row.setEnabled(true);
                if (r.ok) {
                    row.setOnSilently(on);
                    sp.edit().putBoolean(key, on).apply();
                    if ("thermalProtect".equals(action)) {
                        sp.edit().putBoolean("vivo_thermal_release", !on).apply();
                    }
                    // 同组的性能/日常互斥
                    if (key.endsWith("_super")) sp.edit().putBoolean(key.replace("_super", "_daily"), false).apply();
                    if (key.endsWith("_daily")) sp.edit().putBoolean(key.replace("_daily", "_super"), false).apply();
                    if (on && "honor_120".equals(key)) sp.edit().putBoolean("honor_144", false).apply();
                    if (on && "honor_144".equals(key)) sp.edit().putBoolean("honor_120", false).apply();
                    if (key.endsWith("_super")) syncToggle(key.replace("_super", "_daily"), false);
                    if (key.endsWith("_daily")) syncToggle(key.replace("_daily", "_super"), false);
                    if (on && "honor_120".equals(key)) syncToggle("honor_144", false);
                    if (on && "honor_144".equals(key)) syncToggle("honor_120", false);
                    saveLast(key + (on ? " 打开：" : " 关闭：") + r.detail);
                    toast(r.detail);
                } else {
                    row.setOnSilently(!on);
                    toast(r.detail);
                }
            }
        });
    }

    private void setBrandRefresh(final String b, final int hz) {
        if (!Shell.canRun()) {
            toast("先拿 Shizuku 授权"); requestShizuku(); return;
        }
        goJob(b + " " + hz + "Hz", new Job() {
            @Override public Perf.Report run() { return Perf.refresh(hz); }
        }, new Done() {
            @Override public void done(Perf.Report r) {
                if (r.ok) {
                    sp.edit().putString(b + "_refresh", String.valueOf(hz)).apply();
                    saveLast(b + " 刷新率 " + hz + "Hz：" + r.detail);
                    toast("刷新率已设为 " + hz + "Hz");
                    rebuild();
                } else toast(r.detail);
            }
        });
    }

    private void setThermal(final boolean release) {
        if (!Shell.canRun()) { toast("先拿 Shizuku 授权"); requestShizuku(); return; }
        goJob(release ? "解除温控" : "恢复温控", new Job() {
            @Override public Perf.Report run() { return Perf.thermalOverride(release); }
        }, new Done() {
            @Override public void done(Perf.Report r) {
                if (r.ok) {
                    sp.edit().putBoolean("vivo_thermal_release", release)
                            .putBoolean("vivo_thermal", !release).apply();
                    saveLast((release ? "解除温控" : "恢复温控") + "：" + r.detail);
                }
                toast(r.detail);
                rebuild();
            }
        });
    }

    private void savePlan(String b, String plan) {
        sp.edit().putString(b + "_plan", plan).apply();
        toast("方案" + plan + " 已记录；具体插帧由系统或 Scene 执行");
        rebuild();
    }

    private void saveThermal(String b, String level) {
        sp.edit().putString(b + "_thermal_level", level).apply();
        toast(Perf.thermalStatus());
        rebuild();
    }

    private TextView section(String text) {
        TextView t = Ui.tv(this, text, 12, p.textSub, true);
        t.setLetterSpacing(0.08f);
        t.setPadding(Ui.dp(this, 2), Ui.dp(this, 18), 0, Ui.dp(this, 8));
        return t;
    }

    private TextView note(String text) {
        TextView t = Ui.tv(this, text, 11.5f, p.textSub);
        t.setLineSpacing(Ui.dp(this, 3), 1f);
        t.setPadding(Ui.dp(this, 2), Ui.dp(this, 8), Ui.dp(this, 2), Ui.dp(this, 4));
        return t;
    }

    private LinearLayout card() {
        LinearLayout c = Ui.col(this);
        c.setPadding(Ui.dp(this, 15), Ui.dp(this, 14), Ui.dp(this, 15), Ui.dp(this, 14));
        c.setBackground(Ui.bgStroke(this, p.surface, 18, p.divider, 1));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, 10);
        c.setLayoutParams(lp);
        return c;
    }

    private LinearLayout linkRow(String title, String desc, String action, final Runnable click) {
        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 15), Ui.dp(this, 13), Ui.dp(this, 15), Ui.dp(this, 13));
        row.setMinimumHeight(Ui.dp(this, 58));
        row.setBackground(Ui.bgStroke(this, p.surface, 16, p.divider, 1));
        LinearLayout col = Ui.col(this);
        col.addView(Ui.tv(this, title, 15, p.text, true));
        TextView d = Ui.tv(this, desc, 11.5f, p.textSub);
        d.setPadding(0, Ui.dp(this, 3), 0, 0);
        col.addView(d);
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView chip = Ui.tv(this, action + "  ›", 12, p.primary, true);
        row.addView(chip);
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                confirmStyled(title, desc + "\n\n这个动作会直接执行系统或插件操作，确定继续？",
                        click, null);
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, 10);
        row.setLayoutParams(lp);
        return row;
    }

    private LinearLayout infoRow(String title, String desc, String badge) {
        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 15), Ui.dp(this, 13), Ui.dp(this, 15), Ui.dp(this, 13));
        row.setMinimumHeight(Ui.dp(this, 58));
        row.setBackground(Ui.bgStroke(this, p.surface, 16, p.divider, 1));
        LinearLayout col = Ui.col(this);
        col.addView(Ui.tv(this, title, 15, p.text, true));
        TextView d = Ui.tv(this, desc, 11.5f, p.textSub);
        d.setPadding(0, Ui.dp(this, 3), 0, 0);
        col.addView(d);
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView b = Ui.tv(this, badge, 11, p.textSub, true);
        b.setBackground(Ui.bg(this, p.surfaceAlt, 8));
        b.setPadding(Ui.dp(this, 7), Ui.dp(this, 4), Ui.dp(this, 7), Ui.dp(this, 4));
        row.addView(b);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, 10);
        row.setLayoutParams(lp);
        return row;
    }

    private ToggleRow toggle(String title, String desc, boolean initial, final ToggleAction action) {
        final String t = title;
        final String d = desc;
        ToggleRow row = new ToggleRow(this, p, title, desc, initial, new ToggleAction() {
            @Override public void onChanged(final ToggleRow row, final boolean on) {
                confirmStyled(t, confirmText(t, d, on), new Runnable() {
                    @Override public void run() { action.onChanged(row, on); }
                }, new Runnable() {
                    @Override public void run() { row.setOnSilently(!on); }
                });
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, 10);
        row.setLayoutParams(lp);
        toggles.add(row);
        return row;
    }

    private void syncToggle(String key, boolean on) {
        for (ToggleRow r : toggles) {
            if (key.equals(r.key)) {
                r.setOnSilently(on);
                return;
            }
        }
    }

    private View radio(final String title, boolean selected, final Runnable click) {
        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 15), Ui.dp(this, 13), Ui.dp(this, 15), Ui.dp(this, 13));
        row.setBackground(Ui.bgStroke(this, selected ? p.chipBg : p.surface, 14,
                selected ? p.primary : p.divider, 1));
        FrameLayout circle = new FrameLayout(this);
        circle.setBackground(Ui.bgStroke(this, Color.TRANSPARENT, 11,
                selected ? p.primary : p.textSub, 1.5f));
        if (selected) {
            View dot = new View(this);
            dot.setBackground(Ui.bg(this, p.primary, 6));
            FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(Ui.dp(this, 8), Ui.dp(this, 8));
            dlp.gravity = Gravity.CENTER;
            circle.addView(dot, dlp);
        }
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(Ui.dp(this, 22), Ui.dp(this, 22));
        clp.rightMargin = Ui.dp(this, 12);
        row.addView(circle, clp);
        row.addView(Ui.tv(this, title, 14, p.text, selected),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.setMinimumHeight(Ui.dp(this, 46));
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                confirmStyled("切换到「" + title + "」",
                        "这会写入系统设置；部分机型不支持时只会提示失败，不会假装成功。确定继续？",
                        click, null);
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, 8);
        row.setLayoutParams(lp);
        return row;
    }

    private TextView smallButton(String text, int bg, int fg) {
        TextView t = Ui.tv(this, text, 12, fg, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.bg(this, bg, 12));
        t.setPadding(Ui.dp(this, 14), 0, Ui.dp(this, 14), 0);
        t.setMinHeight(Ui.dp(this, 38));
        return t;
    }

    private TextView textAction(String text) {
        TextView t = Ui.tv(this, text, 12.5f, p.primary, true);
        t.setMinHeight(Ui.dp(this, 42));
        t.setGravity(Gravity.CENTER_VERTICAL);
        return t;
    }

    private LinearLayout monitorCard() {
        LinearLayout card = card();
        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(Ui.tv(this, "全局性能监控", 16, p.text, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView badge = Ui.tv(this, "每秒刷新", 10, p.primary, true);
        badge.setBackground(Ui.bg(this, p.chipBg, 7));
        badge.setPadding(Ui.dp(this, 7), Ui.dp(this, 3), Ui.dp(this, 7), Ui.dp(this, 3));
        head.addView(badge);
        card.addView(head);
        TextView d = Ui.tv(this, "固定在屏幕左下角，触摸会穿透，只显示不响应；展开后在别的应用上面也一直在。", 12.5f, p.textSub);
        d.setLineSpacing(Ui.dp(this, 3), 1f);
        d.setPadding(0, Ui.dp(this, 5), 0, Ui.dp(this, 9));
        card.addView(d);

        overlayRow = toggle("显示悬浮层", "CPU / GPU / 帧率 / 内存 / 温度五条线，1 秒采样一次。",
                sp.getBoolean("overlay", StatsService.running), new ToggleAction() {
                    @Override public void onChanged(ToggleRow row, boolean on) {
                        if (on) {
                            row.setOnSilently(true);
                            enableOverlay();
                        } else {
                            StatsService.stop(MainActivity.this);
                            sp.edit().putBoolean("overlay", false).apply();
                            row.setOnSilently(false);
                            toast("悬浮层已关闭");
                        }
                    }
                });
        card.addView(overlayRow);
        card.addView(note("位置固定左下角；不接收点击，所以不会挡住游戏或桌面操作。"));
        return card;
    }

    private void enableOverlay() {
        if (!Settings.canDrawOverlays(this)) {
            pendingOverlay = true;
            toast("先允许“显示在其他应用上层”");
            try {
                Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName()));
                startActivityForResult(i, REQ_OVERLAY);
            } catch (Throwable t) {
                pendingOverlay = false;
                if (overlayRow != null) overlayRow.setOnSilently(false);
                toast("打不开悬浮窗权限页，去系统设置里手动允许");
            }
            return;
        }
        startOverlayNow();
    }

    private void startOverlayNow() {
        if (android.os.Build.VERSION.SDK_INT >= 33
                && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, REQ_NOTIF);
        }
        try {
            StatsService.start(this);
            sp.edit().putBoolean("overlay", true).apply();
            if (overlayRow != null) overlayRow.setOnSilently(true);
            toast("监控层已显示在左下角，每秒刷新");
        } catch (Throwable t) {
            sp.edit().putBoolean("overlay", false).apply();
            if (overlayRow != null) overlayRow.setOnSilently(false);
            toast("悬浮层启动失败：" + t.getClass().getSimpleName());
        }
    }

    private LinearLayout advancedCard() {
        LinearLayout card = card();
        card.addView(Ui.tv(this, "高级性能", 16, p.text, true));
        TextView d = Ui.tv(this, "全部按键都要二次确认才执行。能写入的走 Shizuku/root，不能写入的会直接提示失败，不假装成功。", 12.5f, p.textSub);
        d.setLineSpacing(Ui.dp(this, 3), 1f);
        d.setPadding(0, Ui.dp(this, 5), 0, Ui.dp(this, 9));
        card.addView(d);

        LinearLayout grid = Ui.col(this);
        addPerfPair(grid,
                perfButton("CPU 锁最高频", "所有核心 min/max 拉到硬件上限", new Runnable() {
                    @Override public void run() { runPerf("CPU 锁最高频", new Job() {
                        @Override public Perf.Report run() { return Perf.cpuLock(true); }
                    }); }
                }),
                perfButton("CPU 恢复默认", "解锁频率，回到 schedutil", new Runnable() {
                    @Override public void run() { runPerf("CPU 恢复", new Job() {
                        @Override public Perf.Report run() { return Perf.cpuLock(false); }
                    }); }
                }));
        addPerfPair(grid,
                perfButton("GPU 锁最高频", "尝试锁高通/联发科 GPU 上限", new Runnable() {
                    @Override public void run() { runPerf("GPU 锁最高频", new Job() {
                        @Override public Perf.Report run() { return Perf.gpuLock(true); }
                    }); }
                }),
                perfButton("GPU 恢复默认", "恢复 GPU 调频策略", new Runnable() {
                    @Override public void run() { runPerf("GPU 恢复", new Job() {
                        @Override public Perf.Report run() { return Perf.gpuLock(false); }
                    }); }
                }));
        addPerfPair(grid,
                perfButton("固定性能模式", "cmd power 固定性能", new Runnable() {
                    @Override public void run() { runPerf("固定性能模式", new Job() {
                        @Override public Perf.Report run() { return Perf.fixedPerf(true); }
                    }); }
                }),
                perfButton("取消固定性能", "退出固定性能模式", new Runnable() {
                    @Override public void run() { runPerf("取消固定性能", new Job() {
                        @Override public Perf.Report run() { return Perf.fixedPerf(false); }
                    }); }
                }));
        addPerfPair(grid,
                perfButton("解除温控降频", "override 温控状态，风险最高", new Runnable() {
                    @Override public void run() { runPerf("解除温控", new Job() {
                        @Override public Perf.Report run() { return Perf.thermalOverride(true); }
                    }); }
                }),
                perfButton("恢复系统温控", "重置温控，回到系统保护", new Runnable() {
                    @Override public void run() { runPerf("恢复温控", new Job() {
                        @Override public Perf.Report run() { return Perf.thermalOverride(false); }
                    }); }
                }));
        addPerfPair(grid,
                perfButton("关闭窗口模糊", "减少 GPU 合成开销", new Runnable() {
                    @Override public void run() { runPerf("关闭窗口模糊", new Job() {
                        @Override public Perf.Report run() { return Perf.windowBlur(true); }
                    }); }
                }),
                perfButton("恢复窗口模糊", "回到系统默认效果", new Runnable() {
                    @Override public void run() { runPerf("恢复窗口模糊", new Job() {
                        @Override public Perf.Report run() { return Perf.windowBlur(false); }
                    }); }
                }));
        addPerfPair(grid,
                perfButton("Vulkan 渲染", "切换 HWUI 渲染器，重启或重开应用后生效", new Runnable() {
                    @Override public void run() { runPerf("Vulkan 渲染", new Job() {
                        @Override public Perf.Report run() { return Perf.vulkan(true); }
                    }); }
                }),
                perfButton("恢复 Skia 渲染", "回到系统默认 OpenGL/Skia", new Runnable() {
                    @Override public void run() { runPerf("恢复 Skia 渲染", new Job() {
                        @Override public Perf.Report run() { return Perf.vulkan(false); }
                    }); }
                }));
        addPerfPair(grid,
                perfButton("不保留活动", "退出页面就销毁，省内存", new Runnable() {
                    @Override public void run() { runPerf("不保留活动", new Job() {
                        @Override public Perf.Report run() { return Perf.alwaysFinish(true); }
                    }); }
                }),
                perfButton("恢复活动保留", "回到正常后台保留", new Runnable() {
                    @Override public void run() { runPerf("恢复活动保留", new Job() {
                        @Override public Perf.Report run() { return Perf.alwaysFinish(false); }
                    }); }
                }));
        addPerfPair(grid,
                perfButton("缓存进程清零", "max_cached_processes=0", new Runnable() {
                    @Override public void run() { runPerf("缓存进程清零", new Job() {
                        @Override public Perf.Report run() { return Perf.cacheLimit(true); }
                    }); }
                }),
                perfButton("恢复缓存进程", "删除自定义缓存限制", new Runnable() {
                    @Override public void run() { runPerf("恢复缓存进程", new Job() {
                        @Override public Perf.Report run() { return Perf.cacheLimit(false); }
                    }); }
                }));
        addPerfPair(grid,
                perfButton("强制 GPU 渲染", "界面全部交给 GPU，部分机型更卡", new Runnable() {
                    @Override public void run() { runPerf("强制 GPU 渲染", new Job() {
                        @Override public Perf.Report run() { return Perf.forceGpu(true); }
                    }); }
                }),
                perfButton("恢复默认渲染", "取消强制 GPU", new Runnable() {
                    @Override public void run() { runPerf("恢复默认渲染", new Job() {
                        @Override public Perf.Report run() { return Perf.forceGpu(false); }
                    }); }
                }));
        addPerfPair(grid,
                perfButton("清空页缓存", "drop_caches，通常需要 root", new Runnable() {
                    @Override public void run() { runPerf("清空页缓存", new Job() {
                        @Override public Perf.Report run() { return Perf.dropCaches(); }
                    }); }
                }),
                perfButton("DEX 预编译", "让系统后台做一次 dexopt", new Runnable() {
                    @Override public void run() { runPerf("DEX 预编译", new Job() {
                        @Override public Perf.Report run() { return Perf.dexopt(); }
                    }); }
                }));
        card.addView(grid);

        TextView reset = smallButton("恢复全部性能设置", p.surfaceAlt, p.text);
        reset.setGravity(Gravity.CENTER);
        reset.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                confirmStyled("恢复全部性能设置", "会取消固定性能、恢复温控、关掉模糊/Vulkan/强制 GPU/不保留活动，并恢复 CPU 默认调频。厂商私有调度不一定能恢复。", new Runnable() {
                    @Override public void run() {
                        runPerf("恢复全部性能设置", new Job() {
                            @Override public Perf.Report run() { return Perf.restorePerformance(MainActivity.this); }
                        });
                    }
                }, null);
            }
        });
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 44));
        rlp.topMargin = Ui.dp(this, 8);
        card.addView(reset, rlp);
        return card;
    }

    private LinearLayout catalogCard() {
        LinearLayout card = card();
        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(Ui.tv(this, "性能候选目录", 16, p.text, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView count = Ui.tv(this, PerfCatalog.size() + " 项", 10, p.primary, true);
        count.setBackground(Ui.bg(this, p.chipBg, 7));
        count.setPadding(Ui.dp(this, 7), Ui.dp(this, 3), Ui.dp(this, 7), Ui.dp(this, 3));
        head.addView(count);
        card.addView(head);
        TextView d = Ui.tv(this, "先选分类，再看该类 10 项。每条都能点；需 root/厂商的走 Shizuku 或 root，失败会回报；按应用项作用于当前前台应用。", 12.5f, p.textSub);
        d.setLineSpacing(Ui.dp(this, 3), 1f);
        d.setPadding(0, Ui.dp(this, 5), 0, Ui.dp(this, 8));
        card.addView(d);

        java.util.List<String> groups = new java.util.ArrayList<String>();
        for (PerfCatalog.Item it : PerfCatalog.items()) {
            if (!groups.contains(it.group)) groups.add(it.group);
        }
        String selected = sp.getString("catalog_group", groups.get(0));
        if (!groups.contains(selected)) selected = groups.get(0);

        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = Ui.row(this);
        chips.setPadding(0, 0, Ui.dp(this, 6), 0);
        for (int i = 0; i < groups.size(); i++) {
            final String g = groups.get(i);
            boolean on = g.equals(selected);
            TextView chip = Ui.tv(this, shortGroup(g), 10.5f, on ? p.onPrimary : p.textSub, on);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(Ui.dp(this, 10), Ui.dp(this, 7), Ui.dp(this, 10), Ui.dp(this, 7));
            chip.setBackground(Ui.bgStroke(this, on ? p.primary : p.surfaceAlt, 11,
                    on ? p.primary : p.divider, 1));
            chip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    sp.edit().putString("catalog_group", g).apply();
                    page = "advanced";
                    rebuild();
                }
            });
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.rightMargin = Ui.dp(this, 6);
            chips.addView(chip, clp);
        }
        hs.addView(chips, new HorizontalScrollView.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        card.addView(hs, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 40)));

        TextView title = Ui.tv(this, selected, 12, p.primary, true);
        title.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 6));
        card.addView(title);

        LinearLayout list = Ui.col(this);
        for (PerfCatalog.Item it : PerfCatalog.items()) {
            if (!it.group.equals(selected)) continue;
            String key = "cat::" + it.group + "::" + it.title;
            boolean initial = sp.getBoolean(key, false);
            final PerfCatalog.Item item = it;
            final String rowKey = key;
            ToggleRow row = new ToggleRow(this, p, item.title,
                    item.status + " · 开关执行真实命令，成功后记录状态", initial,
                    new ToggleAction() {
                        @Override public void onChanged(final ToggleRow r, final boolean on) {
                            confirmStyled(item.title,
                                    on ? "会走 Shizuku/root 执行开启命令，可能发热、耗电或失败；失败会回滚开关。\n\n确定开启？"
                                       : "会执行关闭/恢复命令，把这一项恢复到默认。\n\n确定关闭？",
                                    new Runnable() {
                                        @Override public void run() { applyCatalogToggle(r, item, rowKey, on); }
                                    },
                                    new Runnable() {
                                        @Override public void run() { r.setOnSilently(!on); }
                                    });
                        }
                    });
            row.key = key;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = Ui.dp(this, 8);
            list.addView(row, lp);
        }
        card.addView(list);
        card.addView(note("开关状态只在该项命令成功后写入；失败会回滚，不会把没执行的项显示成已开启。"));
        return card;
    }

    private void applyCatalogToggle(final ToggleRow row, final PerfCatalog.Item item,
                                    final String key, final boolean on) {
        if (!Shell.canRun()) {
            row.setOnSilently(!on);
            toast("先拿 Shizuku 授权；root 项还需要 root");
            requestShizuku();
            return;
        }
        row.setEnabled(false);
        async(item.title + (on ? " 开启" : " 关闭"), new Job() {
            @Override public Perf.Report run() {
                String cmd = on ? item.onCommand : item.offCommand;
                if (cmd == null) return new Perf.Report(false, 1, 0, "这一项没有可用命令");
                Shell.Result r = Shell.run(cmd);
                return new Perf.Report(r.ok, 1, r.ok ? 1 : 0, r.text());
            }
        }, new Done() {
            @Override public void done(Perf.Report r) {
                row.setEnabled(true);
                if (r.ok) {
                    row.setOnSilently(on);
                    sp.edit().putBoolean(key, on).apply();
                    saveLast(item.title + (on ? " 已开启：" : " 已关闭：") + r.detail);
                    toast((on ? "已开启：" : "已关闭：") + clip(r.detail));
                } else {
                    row.setOnSilently(!on);
                    toast("执行失败，开关已回滚：" + clip(r.detail));
                }
            }
        });
    }

    private String shortGroup(String group) {
        int dot = group.indexOf("·");
        if (dot < 0) return group;
        String rest = group.substring(dot + 1).trim();
        return group.substring(0, dot).trim() + " " + rest;
    }

    private void addPerfPair(LinearLayout grid, LinearLayout left, LinearLayout right) {
        LinearLayout row = Ui.row(this);
        row.addView(left, new LinearLayout.LayoutParams(0, Ui.dp(this, 62), 1f));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(0, Ui.dp(this, 62), 1f);
        rlp.leftMargin = Ui.dp(this, 8);
        row.addView(right, rlp);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, 8);
        grid.addView(row, lp);
    }

    private LinearLayout perfButton(String title, String hint, final Runnable action) {
        LinearLayout b = Ui.col(this);
        b.setPadding(Ui.dp(this, 11), Ui.dp(this, 7), Ui.dp(this, 11), Ui.dp(this, 7));
        b.setBackground(Ui.bgStroke(this, p.surfaceAlt, 13, p.divider, 1));
        b.setGravity(Gravity.CENTER_VERTICAL);
        b.addView(Ui.tv(this, title, 12.5f, p.text, true));
        TextView h = Ui.tv(this, hint, 9.5f, p.textSub);
        h.setPadding(0, Ui.dp(this, 3), 0, 0);
        b.addView(h);
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                confirmStyled(title, hint + "。\n\n这会直接执行系统命令，可能发热、耗电、重启或让部分应用异常；确定继续？", action, null);
            }
        });
        return b;
    }

    private void runPerf(String label, Job job) {
        goJob(label, job, new Done() {
            @Override public void done(Perf.Report r) {
                saveLast(label + "：" + r.detail);
                toast(r.detail);
            }
        });
    }

    private LinearLayout backstageCard() {
        LinearLayout card = card();
        card.addView(Ui.tv(this, "清理与悬浮窗", 16, p.text, true));
        TextView d = Ui.tv(this, "白名单同时免疫“杀后台”和“收回悬浮窗”；不选的应用会被处理。", 12.5f, p.textSub);
        d.setLineSpacing(Ui.dp(this, 3), 1f);
        d.setPadding(0, Ui.dp(this, 5), 0, Ui.dp(this, 8));
        card.addView(d);

        int n = AppCleaner.whitelist(this).size();
        card.addView(actionLineDirect("白名单", n + " 个应用免疫清理与悬浮窗收回", "管理", new Runnable() {
            @Override public void run() { openWhitelistPage(); }
        }));
        card.addView(actionLine("清理后台", "结束所有后台进程，包括没显示在任务列表里的；正在用的前台不动。", "立即清理", new Runnable() {
            @Override public void run() {
                goJob("清理后台", new Job() {
                    @Override public Perf.Report run() { return AppCleaner.killBackground(MainActivity.this); }
                }, new Done() {
                    @Override public void done(Perf.Report r) {
                        saveLast("清理后台：" + r.detail);
                        toast(r.detail);
                    }
                });
            }
        }));
        card.addView(actionLine("关闭悬浮窗", "收回未加入白名单应用的悬浮窗权限；并结束当前持有悬浮窗的进程。", "关闭", new Runnable() {
            @Override public void run() {
                goJob("关闭悬浮窗", new Job() {
                    @Override public Perf.Report run() { return AppCleaner.closeOverlays(MainActivity.this, true); }
                }, new Done() {
                    @Override public void done(Perf.Report r) {
                        saveLast("关闭悬浮窗：" + r.detail);
                        toast(r.detail);
                    }
                });
            }
        }));
        if (!Perf.prefs(this).getStringSet("overlay_saved", new java.util.HashSet<String>()).isEmpty()) {
            card.addView(actionLine("恢复悬浮窗权限", "只恢复这次收回的那批应用，不重新打开已经结束的进程。", "恢复", new Runnable() {
                @Override public void run() {
                    goJob("恢复悬浮窗", new Job() {
                        @Override public Perf.Report run() { return AppCleaner.restoreOverlays(MainActivity.this); }
                    }, new Done() {
                        @Override public void done(Perf.Report r) {
                            saveLast("恢复悬浮窗：" + r.detail);
                            toast(r.detail);
                            rebuild();
                        }
                    });
                }
            }));
        }

        TextView all = smallButton("一键极限性能", p.primary, p.onPrimary);
        all.setGravity(Gravity.CENTER);
        all.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                confirm("一键极限性能", "会同时切高性能、固定性能、解除温控、锁 CPU/GPU 最高频、关闭模糊和活动保留、清理后台并收回悬浮窗。发热、耗电、后台消息中断和系统不稳定都可能出现；白名单里的应用不动。", new Runnable() {
                    @Override public void run() {
                        goJob("一键极限性能", new Job() {
                            @Override public Perf.Report run() {
                                Perf.Report a = Perf.extreme(MainActivity.this);
                                Perf.Report b = AppCleaner.killBackground(MainActivity.this);
                                Perf.Report c = AppCleaner.closeOverlays(MainActivity.this, true);
                                return new Perf.Report(a.ok || b.ok || c.ok, a.total + b.total + c.total,
                                        a.success + b.success + c.success,
                                        "性能 " + a.detail + "；后台 " + b.detail + "；悬浮窗 " + c.detail);
                            }
                        }, new Done() {
                            @Override public void done(Perf.Report r) {
                                saveLast("一键极限性能：" + r.detail);
                                toast(r.ok ? "极限性能已执行" : r.detail);
                            }
                        });
                    }
                });
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 46));
        lp.topMargin = Ui.dp(this, 4);
        card.addView(all, lp);
        return card;
    }

    private LinearLayout actionLine(String title, String desc, String action, final Runnable click) {
        return actionLine(title, desc, action, click, true);
    }

    private LinearLayout actionLineDirect(String title, String desc, String action, final Runnable click) {
        return actionLine(title, desc, action, click, false);
    }

    private LinearLayout actionLine(String title, String desc, String action, final Runnable click, final boolean needConfirm) {
        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, Ui.dp(this, 9), 0, Ui.dp(this, 9));
        row.setMinimumHeight(Ui.dp(this, 58));
        LinearLayout col = Ui.col(this);
        col.addView(Ui.tv(this, title, 14, p.text, true));
        TextView d = Ui.tv(this, desc, 11.5f, p.textSub);
        d.setPadding(0, Ui.dp(this, 2), 0, 0);
        d.setLineSpacing(Ui.dp(this, 2), 1f);
        col.addView(d);
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView chip = Ui.tv(this, action, 12, p.primary, true);
        chip.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), 0, Ui.dp(this, 8));
        row.addView(chip);
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (needConfirm) confirmStyled(title, desc + "\n\n这个操作会直接执行，确定继续？", click, null);
                else click.run();
            }
        });
        return row;
    }

    private void openWhitelistPage() {
        whitelistTab = 0;
        whitelistApps = null;
        whitelistLoading = false;
        page = "whitelist";
        brand = "";
        scroll.scrollTo(0, 0);
        rebuild();
    }

    private static final class WhitelistApp {
        String pkg;
        String label;
        boolean system;
        Drawable icon;
    }

    private void buildWhitelistBar() {
        whitelistBar.removeAllViews();
        LinearLayout top = Ui.row(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = Ui.tv(this, "‹ 返回", 14, p.primary, true);
        back.setPadding(0, Ui.dp(this, 4), Ui.dp(this, 10), Ui.dp(this, 4));
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                page = "advanced";
                brand = "";
                scroll.scrollTo(0, 0);
                rebuild();
            }
        });
        top.addView(back);
        top.addView(Ui.tv(this, "白名单管理", 18, p.text, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        whitelistBar.addView(top);

        LinearLayout tabs = Ui.row(this);
        tabs.setPadding(0, Ui.dp(this, 4), 0, 0);
        addWhitelistTab(tabs, 0, "普通应用");
        addWhitelistTab(tabs, 1, "系统应用");
        whitelistBar.addView(tabs);
    }

    private void buildWhitelistPage() {
        java.util.Set<String> white = AppCleaner.whitelist(this);
        TextView sum = Ui.tv(this, "已加入 " + white.size() + " 个应用 · 白名单同时免疫后台清理和悬浮窗收回", 12, p.textSub);
        sum.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 10));
        pageHost.addView(sum);

        if (whitelistApps == null) {
            LinearLayout loading = Ui.col(this);
            loading.setGravity(Gravity.CENTER);
            loading.setPadding(0, Ui.dp(this, 36), 0, Ui.dp(this, 36));
            ProgressBar bar = new ProgressBar(this);
            loading.addView(bar, new LinearLayout.LayoutParams(Ui.dp(this, 30), Ui.dp(this, 30)));
            TextView t = Ui.tv(this, "正在读取应用列表…", 12.5f, p.textSub);
            t.setPadding(0, Ui.dp(this, 10), 0, 0);
            loading.addView(t);
            pageHost.addView(loading, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 150)));
            loadWhitelistApps();
            return;
        }

        int shown = 0;
        for (WhitelistApp app : whitelistApps) {
            if (app.system != (whitelistTab == 1)) continue;
            pageHost.addView(whitelistRow(app, white.contains(app.pkg)));
            shown++;
        }
        if (shown == 0) pageHost.addView(note("这个分类里没有可显示的应用。"));
    }

    private void addWhitelistTab(LinearLayout row, int tab, String text) {
        boolean on = whitelistTab == tab;
        TextView t = Ui.tv(this, text, 12.5f, on ? p.onPrimary : p.textSub, on);
        t.setGravity(Gravity.CENTER);
        t.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        t.setBackground(Ui.bg(this, on ? p.primary : p.surfaceAlt, 12));
        final int which = tab;
        t.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                whitelistTab = which;
                scroll.scrollTo(0, 0);
                rebuild();
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.rightMargin = Ui.dp(this, 8);
        row.addView(t, lp);
    }

    private LinearLayout whitelistRow(final WhitelistApp app, boolean inWhite) {
        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, Ui.dp(this, 7), 0, Ui.dp(this, 7));
        ImageView icon = new ImageView(this);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        icon.setImageDrawable(app.icon);
        row.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40)));
        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 8), 0);
        col.addView(Ui.tv(this, app.label, 13.5f, p.text, true));
        TextView pkg = Ui.tv(this, app.pkg, 10.5f, p.textSub);
        pkg.setPadding(0, Ui.dp(this, 2), 0, 0);
        col.addView(pkg);
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView btn = Ui.tv(this, inWhite ? "移除" : "加入", 12, inWhite ? p.primary : p.textSub, true);
        btn.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), 0, Ui.dp(this, 8));
        btn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                java.util.Set<String> next = new java.util.HashSet<String>(AppCleaner.whitelist(MainActivity.this));
                if (next.contains(app.pkg)) next.remove(app.pkg);
                else next.add(app.pkg);
                AppCleaner.saveWhitelist(MainActivity.this, next);
                toast((next.contains(app.pkg) ? "已加入白名单：" : "已移除白名单：") + app.label);
                rebuild();
            }
        });
        row.addView(btn);
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                btn.performClick();
            }
        });
        return row;
    }

    private void loadWhitelistApps() {
        if (whitelistLoading) return;
        whitelistLoading = true;
        final PackageManager pm = getPackageManager();
        final String self = getPackageName();
        new Thread(new Runnable() {
            @Override public void run() {
                java.util.List<WhitelistApp> out = new java.util.ArrayList<WhitelistApp>();
                try {
                    for (ApplicationInfo ai : pm.getInstalledApplications(PackageManager.GET_META_DATA)) {
                        if (self.equals(ai.packageName)) continue;
                        WhitelistApp w = new WhitelistApp();
                        w.pkg = ai.packageName;
                        w.label = String.valueOf(pm.getApplicationLabel(ai));
                        w.system = (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0
                                || (ai.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0;
                        try { w.icon = pm.getApplicationIcon(ai); } catch (Throwable ignored) {}
                        out.add(w);
                    }
                } catch (Throwable ignored) {
                }
                try { Thread.sleep(420); } catch (InterruptedException ignored) {}
                final java.util.List<WhitelistApp> result = out;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        whitelistApps = result;
                        whitelistLoading = false;
                        if ("whitelist".equals(page)) rebuild();
                    }
                });
            }
        }).start();
    }

    private void showWhitelist() {
        final java.util.List<String> pkgs = new java.util.ArrayList<String>();
        final java.util.List<String> labels = new java.util.ArrayList<String>();
        PackageManager pm = getPackageManager();
        for (ApplicationInfo ai : pm.getInstalledApplications(0)) {
            if (!ai.packageName.equals(getPackageName())) {
                pkgs.add(ai.packageName);
                labels.add(pm.getApplicationLabel(ai) + "\n" + ai.packageName);
            }
        }
        final java.util.Set<String> white = AppCleaner.whitelist(this);
        final boolean[] checked = new boolean[pkgs.size()];
        for (int i = 0; i < pkgs.size(); i++) checked[i] = white.contains(pkgs.get(i));

        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = Ui.col(this);
        box.setPadding(Ui.dp(this, 18), Ui.dp(this, 16), Ui.dp(this, 18), Ui.dp(this, 12));
        box.setBackground(Ui.bg(this, p.surface, 22));
        box.addView(Ui.tv(this, "白名单", 19, p.text, true));
        TextView sub = Ui.tv(this, "勾选的应用不会被清理后台，也不会被收回悬浮窗权限。", 12.5f, p.textSub);
        sub.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 8));
        box.addView(sub);
        ScrollView sv = new ScrollView(this);
        LinearLayout list = Ui.col(this);
        for (int i = 0; i < pkgs.size(); i++) {
            CheckBox cb = new TrCheckBox(this);
            cb.setText(labels.get(i));
            cb.setTextSize(12.5f);
            cb.setTextColor(p.text);
            try { cb.setButtonTintList(android.content.res.ColorStateList.valueOf(p.primary)); } catch (Throwable ignored) {}
            cb.setChecked(checked[i]);
            cb.setMinHeight(Ui.dp(this, 50));
            cb.setPadding(Ui.dp(this, 2), Ui.dp(this, 6), Ui.dp(this, 2), Ui.dp(this, 6));
            final int idx = i;
            cb.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
                @Override public void onCheckedChanged(android.widget.CompoundButton buttonView, boolean isChecked) {
                    checked[idx] = isChecked;
                }
            });
            list.addView(cb);
        }
        sv.addView(list);
        int h = (int) (getResources().getDisplayMetrics().heightPixels * 0.55f);
        box.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, h));
        LinearLayout btns = Ui.row(this);
        TextView cancel = smallButton("取消", p.surfaceAlt, p.text);
        cancel.setGravity(Gravity.CENTER);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { d.dismiss(); }
        });
        btns.addView(cancel, new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1f));
        TextView save = smallButton("保存", p.primary, p.onPrimary);
        save.setGravity(Gravity.CENTER);
        save.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                confirmStyled("保存白名单", "白名单会同时影响后台清理和悬浮窗收回；保存后立即生效。确定继续？", new Runnable() {
                    @Override public void run() {
                        java.util.Set<String> next = new java.util.HashSet<String>();
                        for (int i = 0; i < checked.length; i++) if (checked[i]) next.add(pkgs.get(i));
                        AppCleaner.saveWhitelist(MainActivity.this, next);
                        d.dismiss();
                        toast("白名单已保存：" + next.size() + " 个应用");
                        rebuild();
                    }
                }, null);
            }
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1f);
        slp.leftMargin = Ui.dp(this, 10);
        btns.addView(save, slp);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = Ui.dp(this, 10);
        box.addView(btns, blp);
        d.setContentView(box);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout((int) (getResources().getDisplayMetrics().widthPixels * 0.92f),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        d.show();
        SpringStyle.animateDialog(d);
    }

    private void confirm(String title, String msg, final Runnable yes) {
        confirmStyled(title, msg, yes, null);
    }

    private void confirmStyled(String title, String msg, final Runnable yes, final Runnable no) {
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = Ui.col(this);
        box.setPadding(Ui.dp(this, 20), Ui.dp(this, 18), Ui.dp(this, 20), Ui.dp(this, 16));
        box.setBackground(Ui.bg(this, p.surface, 22));

        TextView kicker = Ui.tv(this, "需要确认", 10, p.amber(), true);
        kicker.setLetterSpacing(0.08f);
        box.addView(kicker);
        TextView t = Ui.tv(this, title, 20, p.text, true);
        t.setPadding(0, Ui.dp(this, 7), 0, 0);
        box.addView(t);
        TextView m = Ui.tv(this, msg, 13, p.textSub);
        m.setLineSpacing(Ui.dp(this, 4), 1f);
        m.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 4));
        box.addView(m);

        LinearLayout btns = Ui.row(this);
        TextView cancel = smallButton("取消", p.surfaceAlt, p.text);
        cancel.setGravity(Gravity.CENTER);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { d.dismiss(); if (no != null) no.run(); }
        });
        btns.addView(cancel, new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1f));
        TextView ok = smallButton("继续", p.primary, p.onPrimary);
        ok.setGravity(Gravity.CENTER);
        ok.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { d.dismiss(); yes.run(); }
        });
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1f);
        olp.leftMargin = Ui.dp(this, 10);
        btns.addView(ok, olp);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = Ui.dp(this, 14);
        box.addView(btns, blp);

        d.setContentView(box);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout((int) (getResources().getDisplayMetrics().widthPixels * 0.88f),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        d.show();
        SpringStyle.animateDialog(d);
    }

    private String confirmText(String title, String desc, boolean on) {
        return "即将" + (on ? "开启" : "关闭") + "「" + title + "」。\n\n"
                + desc + "\n\n这会直接写入系统设置或执行 shell 命令，"
                + "可能出现发热、耗电、后台消息中断或界面重启；失败会自动回滚开关。";
    }

    private String modeName(String id) {
        if (Perf.MODE_PERFORMANCE.equals(id)) return "性能模式";
        if (Perf.MODE_BALANCED.equals(id)) return "均衡模式";
        if (Perf.MODE_TOMBSTONE.equals(id)) return "墓碑模式";
        if (Perf.MODE_BATTERY.equals(id)) return "省电模式";
        return "默认";
    }

    private String clip(String s) {
        if (s == null) return "";
        s = s.replace("\n", " ").trim();
        return s.length() > 120 ? s.substring(0, 120) + "…" : s;
    }

    private void saveLast(String s) {
        sp.edit().putString("last_action", s).apply();
        if (noticeLine != null) noticeLine.setText(s);
    }

    private void toast(String s) {
        Tr.toast(this, s, Toast.LENGTH_SHORT).show();
    }

    private void async(String label, final Job job, final Done done) {
        toast(label + "…");
        new Thread(new Runnable() {
            @Override public void run() {
                Perf.Report r;
                try {
                    r = job.run();
                } catch (Throwable t) {
                    r = new Perf.Report(false, 1, 0, "执行异常：" + t.getClass().getSimpleName());
                }
                final Perf.Report fr = r;
                ui.post(new Runnable() {
                    @Override public void run() { done.done(fr); }
                });
            }
        }, "perf-cmd").start();
    }

    private void goJob(String label, Job job, Done done) {
        async(label, job, done);
    }

    private interface Job { Perf.Report run(); }
    private interface Done { void done(Perf.Report r); }
    private interface ToggleAction { void onChanged(ToggleRow row, boolean on); }

    static class ToggleRow extends LinearLayout {
        final TextView title;
        final TextView desc;
        final FrameLayout track;
        final View thumb;
        final ToggleAction action;
        boolean on;
        String key;

        ToggleRow(Activity a, Palette p, String t, String d, boolean initial, ToggleAction act) {
            super(a);
            setOrientation(HORIZONTAL);
            setGravity(Gravity.CENTER_VERTICAL);
            setPadding(Ui.dp(a, 15), Ui.dp(a, 13), Ui.dp(a, 15), Ui.dp(a, 13));
            setMinimumHeight(Ui.dp(a, 56));
            setBackground(Ui.bgStroke(a, p.surface, 16, p.divider, 1));
            this.action = act;
            this.on = initial;

            LinearLayout col = Ui.col(a);
            title = Ui.tv(a, t, 15, p.text, true);
            col.addView(title);
            desc = Ui.tv(a, d, 11.5f, p.textSub);
            desc.setPadding(0, Ui.dp(a, 3), 0, 0);
            if (d != null && d.length() > 0) col.addView(desc);
            addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            track = new FrameLayout(a);
            track.setBackground(Ui.bgStroke(a, p.surfaceAlt, 13, p.divider, 1));
            thumb = new View(a);
            thumb.setBackground(Ui.bg(a, p.textSub, 11));
            FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(Ui.dp(a, 22), Ui.dp(a, 22));
            tlp.leftMargin = Ui.dp(a, 2);
            tlp.topMargin = Ui.dp(a, 2);
            track.addView(thumb, tlp);
            addView(track, new LinearLayout.LayoutParams(Ui.dp(a, 46), Ui.dp(a, 26)));

            setOnClickListener(new OnClickListener() {
                @Override public void onClick(View v) {
                    if (!isEnabled()) return;
                    on = !on;
                    paint(true);
                    if (action != null) action.onChanged(ToggleRow.this, on);
                }
            });
            paint(false);
        }

        void setOnSilently(boolean v) {
            on = v;
            paint(false);
        }

        private void paint(boolean animate) {
            Context c = getContext();
            Palette p = Palette.of(c);
            track.setBackground(Ui.bgStroke(c, on ? p.primary : p.surfaceAlt, 13,
                    on ? p.primary : p.divider, 1));
            thumb.setBackground(Ui.bg(c, on ? p.surface : p.textSub, 11));
            float tx = Ui.dp(c, on ? 20 : 0);
            if (animate) thumb.animate().translationX(tx).setDuration(140).start();
            else thumb.setTranslationX(tx);
            setBackground(Ui.bgStroke(c, on ? p.chipBg : p.surface, 16,
                    on ? p.primary : p.divider, 1));
        }
    }

}
