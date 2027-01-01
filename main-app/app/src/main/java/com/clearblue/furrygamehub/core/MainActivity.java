package com.clearblue.furrygamehub.core;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.net.Uri;
import android.content.res.Configuration;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.ViewConfiguration;
import android.view.HapticFeedbackConstants;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.ScrollView;
import android.widget.EditText;
import android.widget.Toast;
import android.text.Editable;
import android.text.TextWatcher;

/** 外壳：8 项导航（底部导航条 / 宽屏左侧导航栏）+ 页面容器 + 首次启动语言选择。 */
public class MainActivity extends Activity implements Pages.Host, com.clearblue.furrygamehub.ui.Refreshable {
    /** 进程内只记一次启动日志。 */
    private static boolean launchLogged;

    private static final int TAB_COUNT = 8;

    private static final int[] TAB_TITLES = {
            R.string.tab_home, R.string.tab_apps, R.string.tab_ai, R.string.tab_furry,
            R.string.tab_plugins, R.string.tab_settings, R.string.tab_me, R.string.tab_users};

    static final int[] NAV_ICON = {
            R.drawable.ic_nav_home, R.drawable.ic_nav_apps, R.drawable.ic_nav_ai,
            R.drawable.ic_nav_furry, R.drawable.ic_nav_plug, R.drawable.ic_nav_settings,
            R.drawable.ic_nav_me, R.drawable.ic_nav_users};

    static final int[] NAV_ICON_ON = {
            R.drawable.ic_nav_home_on, R.drawable.ic_nav_apps_on, R.drawable.ic_nav_ai_on,
            R.drawable.ic_nav_furry_on, R.drawable.ic_nav_plug_on, R.drawable.ic_nav_settings_on,
            R.drawable.ic_nav_me_on, R.drawable.ic_nav_users_on};

    /** 每次启动软件都会重置：进入 furry 外国部分时是否需要再次弹出提醒。 */
    public static boolean foreignWarned = false;

    /** 保存当前栏目用的键：转屏或界面重建后据此回到原来的栏目。 */
    private static final String STATE_TAB = "fgh_current_tab";
    /** 外部（关于子页、通知、深链）指定落到哪个栏目。 */
    public static final String EXTRA_TAB = "fgh_tab";

    private Palette p;
    private boolean regAsked;
    private LayoutCfg cfg;
    private FrameLayout content;
    private FrameLayout rootView;
    private LinearLayout nav;
    /** 小屏手机的底栏：一屏 5 格、可左右滑、首尾相接。 */
    private com.clearblue.furrygamehub.ui.NavCarousel navCarousel;

    /**
     * 悬浮底栏实际占掉的高度（含它离屏底那段缝隙），页面里的抽屉按这个值往上让位。
     * -1 表示还没量过，调用方自己退回保守值。
     */
    private static volatile int bottomBarInsetPx = -1;

    /** 给页面用的只读值：抽屉底部要抬多高才不压住底栏与系统导航。 */
    public static int bottomBarInset() { return bottomBarInsetPx; }
    private FrameLayout navHost;
    private View navGlow;
    private ValueAnimator navAnim;
    private final View[] navItems = new View[TAB_COUNT];
    private final ImageView[] navIcons = new ImageView[TAB_COUNT];
    private final TextView[] navLabels = new TextView[TAB_COUNT];
    private int current = Pages.TAB_HOME;
    /** 防止「等布局再定位」被反复排队。 */
    private boolean navRepositionDone;
    /** 系统安全区变化后，页面根容器的内边距要按新值重建一次。 */
    private boolean safeAreaRebuildPending;
    /** 长按导航后，选中的圆形透镜跟着手指横向拖动，松手落到最近的一项。 */
    private boolean navDragActive;
    private int navDragTarget;
    private View navDragItem;
    private float navDragLastX, navDragLastT, navDragVelocity;

    /** 底栏当前实际显示的栏目序列；-1 表示「更多」，宽屏侧边导航固定 7 项。 */
    private int[] navPosTab = new int[]{0, 1, 2, 3, 4, 5, 6};
    /** 拖动起点中心：阻力按离起点的距离累加，越远越“黏”。 */
    private float navDragAnchor;

    /** 返回键状态：已拦截一次、正在等待二次确认。 */
    private boolean exitArmed;
    /** 首启解压进度条：皮肤、字号都跟随当前主题，解完立刻换成真正的界面。 */
    private View prepRoot;
    private final android.os.Handler prepHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private android.widget.ProgressBar prepBar;
    private android.widget.TextView prepLabel;
    private int prepTries;

    private View buildPrepSplash() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(p.bg);
        LinearLayout col = Ui.col(this);
        col.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
        col.setPadding(Ui.dp(this, 28), 0, Ui.dp(this, 28), 0);
        TextView title = Ui.tv(this, "FurryGameHub", 20, p.text, true);
        title.setGravity(android.view.Gravity.CENTER);
        prepLabel = Ui.tv(this, L10n.tr(this, "正在准备应用库…", "正在準備應用庫…", "Preparing library…"),
                13, p.primary);
        prepLabel.setGravity(android.view.Gravity.CENTER);
        prepBar = new android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        prepBar.setMax(100);
        prepBar.setProgress(0);
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(
                Ui.dp(this, 200), Ui.dp(this, 4));
        barLp.topMargin = Ui.dp(this, 14);
        /* 解压大库时进度条是真实的百分比，但"百分比不动"的几秒里屏幕是静的：
           再加一个自绘转圈，任何时刻都能看出进程还活着 */
        com.clearblue.furrygamehub.ui.Spin prepSpin =
                new com.clearblue.furrygamehub.ui.Spin(this, com.clearblue.furrygamehub.ui.Spin.colorOf(this, p), 2.6f);
        prepSpin.setContentDescription(L10n.tr(this, "正在加载，请稍候", "正在載入，請稍候", "Loading, please wait"));
        LinearLayout.LayoutParams spinLp = new LinearLayout.LayoutParams(
                Ui.dp(this, 28), Ui.dp(this, 28));
        spinLp.topMargin = Ui.dp(this, 16);
        col.addView(title);
        col.addView(prepLabel, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        col.addView(prepSpin, spinLp);
        col.addView(prepBar, barLp);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = android.view.Gravity.CENTER;
        root.addView(col, lp);
        prepRoot = root;
        return root;
    }

    /** 只在内存里记一次，避免每次回到前台重复弹同一个提示。 */
    private boolean killedShown = false;
    /** 前台时每分钟问一次自己的 ID 有没有被管理层注销：不用等重启才提示。 */
    private final Runnable killTick = new Runnable() {
        @Override public void run() {
            try {
                if (isFinishing() || isDestroyed()) return;
                checkKilled();
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
            try { prepHandler.postDelayed(this, 45L * 1000L); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
        }
    };

    /**
     * 问云端「我这个 ID 有没有被管理层注销」。
     * 有就拦一次、提示重新注册，并把本地标记立起来：之后不会再往云上传任何东西。
     */
    private void checkKilled() {
        final String id = com.clearblue.furrygamehub.data.ProfileStore.id(this);
        if (id == null || id.length() == 0) return;
        /* 自己注销掉的账号已经不注册了，别再拿它去问云端 */
        if (!com.clearblue.furrygamehub.data.Account.registered(this)) return;
        if (com.clearblue.furrygamehub.data.Kill.flagged(this, id)) {
            showKilled(id);
            return;
        }
        new Thread(new Runnable() {
            @Override public void run() {
                final org.json.JSONObject k = com.clearblue.furrygamehub.data.Kill.read(MainActivity.this, id);
                if (k == null) return;
                runOnUiThread(new Runnable() {
                    @Override public void run() { showKilled(id); }
                });
            }
        }).start();
    }

    /**
     * 被管理层注销。
     * 有别的账号：当场切过去，弹窗里写清楚切到了哪个号；
     * 只有这一个号：当场发新 ID 并清掉旧资料，可以「先看看」，但看到的是空的新账号。
     * 旧账号的云端资料不在这里删，留给管理层在「已注销用户」里手动清。
     */
    private void showKilled(final String id) {
        if (killedShown || isFinishing()) return;
        killedShown = true;

        /* 先把身份处理掉，再弹窗：弹窗只是告知结果，不是一个可以点掉就继续用旧号的提示 */
        java.util.ArrayList<String> others = new java.util.ArrayList<>();
        try {
            org.json.JSONArray all = com.clearblue.furrygamehub.data.Account.all(this);
            for (int i = 0; i < all.length(); i++) {
                org.json.JSONObject o = all.optJSONObject(i);
                if (o == null) continue;
                String oid = o.optString("id", "");
                if (oid.length() > 0 && !oid.equals(id)) others.add(oid);
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
        String switched = "";
        String fresh = "";
        try {
            if (!others.isEmpty()) {
                switched = others.get(new java.util.Random().nextInt(others.size()));
                com.clearblue.furrygamehub.data.Account.activate(this, switched);
                com.clearblue.furrygamehub.data.ProfileStore.setId(this, switched);
                getSharedPreferences("fgh_profile", MODE_PRIVATE)
                        .edit().putBoolean("need_register", false).apply();
            } else {
                /* 只有这一个号：作废旧身份，发一个新 ID，旧资料全部清掉（什么都看不到） */
                com.clearblue.furrygamehub.data.Account.remove(this, id);
                com.clearblue.furrygamehub.data.AgeCheck.clear(this, id);
                com.clearblue.furrygamehub.data.ProfileStore.dropAccount(this, id);
                CloudCard.wipeMine(this, null);
                fresh = com.clearblue.furrygamehub.data.ProfileStore.newId();
                com.clearblue.furrygamehub.data.ProfileStore.setId(this, fresh);
                com.clearblue.furrygamehub.data.ProfileStore.touch(this);
                com.clearblue.furrygamehub.data.Account.activate(this, fresh);
                getSharedPreferences("fgh_profile", MODE_PRIVATE)
                        .edit().putBoolean("need_register", true).apply();
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }

        final Palette pj = Palette.of(this);
        LinearLayout body = com.clearblue.furrygamehub.ui.Sheet.body(this, pj);
        body.addView(com.clearblue.furrygamehub.ui.Sheet.title(this, pj,
                L10n.tr(this, "账号已注销", "帳號已註銷", "Account revoked")));
        body.addView(com.clearblue.furrygamehub.ui.Sheet.note(this, pj,
                com.clearblue.furrygamehub.data.Kill.killedText(this) + "\n"
                        + (switched.length() > 0
                        ? L10n.tr(this, "已自动切到这个手机上的另一个账号：" + switched + "。旧账号的云端资料由管理层手动清除。",
                        "已自動切到這個手機上的另一個帳號：" + switched + "。舊帳號的雲端資料由管理層手動清除。",
                        "Switched to another account on this phone: " + switched
                                + ". Only management can clear the old cloud data.")
                        : L10n.tr(this, "旧账号的资料已在本机清除，新 ID：" + fresh
                                        + "。可以先用它看看，但要重新注册（设密码）才能往云上传；旧账号的云端资料由管理层手动清除。",
                        "舊帳號的資料已在本機清除，新 ID：" + fresh
                                + "。可以先用它看看，但要重新註冊（設密碼）才能往雲上傳；舊帳號的雲端資料由管理層手動清除。",
                        "The old account's local data is cleared. New ID: " + fresh
                                + ". You can look around, but register (set a password) before uploading again;"
                                + " only management can clear the old cloud data."))));
        final android.app.Dialog[] hold = new android.app.Dialog[1];

        if (switched.length() > 0) {
            LinearLayout go = com.clearblue.furrygamehub.ui.Sheet.row(this, pj,
                    L10n.tr(this, "进入这个账号", "進入這個帳號", "Use this account"), null, pj.primary);
            go.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (hold[0] != null) hold[0].dismiss();
                    killedShown = false;
                    try { recreate(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
                }
            });
            body.addView(go);
        } else {
            LinearLayout go = com.clearblue.furrygamehub.ui.Sheet.row(this, pj,
                    L10n.tr(this, "注册新账号 / 登录", "註冊新帳號 / 登入", "Register or log in"), null, pj.primary);
            go.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (hold[0] != null) hold[0].dismiss();
                    killedShown = false;
                    com.clearblue.furrygamehub.page.RegSheet.open(MainActivity.this, Palette.of(MainActivity.this));
                    try { recreate(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
                }
            });
            body.addView(go);
            LinearLayout look = com.clearblue.furrygamehub.ui.Sheet.row(this, pj,
                    L10n.tr(this, "先看看（不上传）", "先看看（不上傳）", "Look around (no upload)"), null, pj.textSub);
            look.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (hold[0] != null) hold[0].dismiss();
                    killedShown = false;
                    try { recreate(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
                }
            });
            body.addView(look);
        }

        hold[0] = com.clearblue.furrygamehub.ui.Sheet.show(this, pj, body);
        try {
            hold[0].setCanceledOnTouchOutside(false);
            hold[0].setCancelable(false);
            hold[0].setOnKeyListener(new android.content.DialogInterface.OnKeyListener() {
                @Override public boolean onKey(android.content.DialogInterface d, int code, android.view.KeyEvent e) {
                    return code == android.view.KeyEvent.KEYCODE_BACK;
                }
            });
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
    }

    /** 引导页只在这一次启动里尝试弹一次，返回后不再追着弹。 */
    private boolean onboardTried = false;

    /** 每 160ms 读一次解压进度；就绪或超时（30s）都重走 onCreate。 */
    private void pollPrep() {
        prepHandler.postDelayed(new Runnable() {
            @Override public void run() {
                prepTries++;
                int pct = com.clearblue.furrygamehub.data.AppDb.prepPct();
                if (prepBar != null && pct > 0) prepBar.setProgress(Math.min(100, pct));
                if (prepLabel != null && pct > 0) {
                    prepLabel.setText(L10n.tr(MainActivity.this,
                            "正在准备应用库 " + pct + "%", "正在準備應用庫 " + pct + "%",
                            "Preparing library " + pct + "%"));
                }
                if (com.clearblue.furrygamehub.data.AppDb.prepared()) {
                    if (rootView == null) enterMain();
                    else recreate();
                } else if (prepTries < 190) {
                    pollPrep();
                } else {
                    /* 解压失败或超时：把原因写在这张准备页上，别让用户进去看到 0 条。 */
                    String err = com.clearblue.furrygamehub.data.AppDb.prepError();
                    if (prepLabel != null && err != null) {
                        prepLabel.setText(L10n.tr(MainActivity.this,
                                "应用库解压失败（" + err + "）\n请确认剩余存储空间大于 200MB 后重试",
                                "應用庫解壓失敗（" + err + "）\n請確認剩餘儲存空間大於 200MB 後重試",
                                "Library unpack failed (" + err + ")\nFree at least 200MB of storage and try again"));
                        prepLabel.setTextColor(0xFFE05252);
                        prepLabel.setOnClickListener(new View.OnClickListener() {
                            @Override public void onClick(View v) {
                                com.clearblue.furrygamehub.data.AppDb.reset();
                                prepTries = 0;
                                pollPrep();
                            }
                        });
                    } else {
                        recreate();
                    }
                }
            }
        }, 160);
    }

    /** 本次启动时私有目录里是否已有应用库；没有就只在应用库页给导入卡片。 */
    private boolean hadLibrary;

    /** 首次 onResume 不重建页面（onCreate 已经建过），之后从系统界面返回时才需要刷新。 */
    private boolean firstResumeDone;
    /** 「确定要退出软件吗？」弹窗；它自行处理返回键，不参与 {@link Sheet#dismissTop()}。 */
    private Dialog exitDialog;
    private GlassParallax backdropParallax;
    /** 左右两个独立侧栏页：左栏是全站目录，右栏是工具与外观。 */
    private FrameLayout leftSideLayer, rightSideLayer;
    private LinearLayout leftSidePanel, rightSidePanel;
    private int sideOpen; // 0 关，1 左，2 右

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(LocaleHelper.wrap(base));
    }

    /** 排到主线程稍后再跑；Activity 已经关了就不跑。 */
    private void later(long ms, final Runnable r) {
        try {
            prepHandler.postDelayed(new Runnable() {
                @Override public void run() {
                    if (isFinishing() || isDestroyed()) return;
                    try { r.run(); } catch (Throwable ignored) {
                        com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity.later");
                    }
                }
            }, ms);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity.later"); }
    }

    /** 冷启动打点：从进 onCreate 到第一次 onResume 结束的毫秒数，写进运行日志备查。 */
    private long bootAt;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Boot.onActivityCreate(Boot.ageMs());
        if (state == null) bootAt = android.os.SystemClock.uptimeMillis();
        /* 横屏右键/三键栏也铺到导航栏后面，避免侧栏底部出现一条被截断的黑带；
           实际底部高度仍由 applySystemBarInsets 让给导航项。 */
        /* API 30 起改成 setDecorFitsSystemWindows(false)，系统栏的 LAYOUT_* 标志在 35/36 上失效 */
        com.clearblue.furrygamehub.ui.Bars.edgeToEdge(getWindow());
        /* 先把「旧版那份全局资料归哪个账号」封下来，再让任何页面去读，不然会被当前账号抢走 */
        try {
            com.clearblue.furrygamehub.data.ProfileStore.sealLegacy(this);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
        /* 偏好设置满七天没备就悄悄备一份，只留最近四份 */
        try { com.clearblue.furrygamehub.core.BackupAll.autoBackupPrefs(this); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
        /* 过期称号静默清一次：只动本机缓存，不发云端，不打扰任何人 */
        try {
            new Thread(new Runnable() {
                @Override public void run() {
                    com.clearblue.furrygamehub.data.TitleStore.pruneAll(MainActivity.this);
                }
            }, "fgh-title-prune").start();
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
        /* 自己那份称号跟云端对一次（管理层可能在别的机器上给我发了称号）。
           两分钟内只对一次：以前是十分钟，管理层那边发完半天看不到。 */
        try {
            long last = getSharedPreferences("fgh_mgmt", MODE_PRIVATE).getLong("ti_sync_at", 0L);
            if (System.currentTimeMillis() - last > 2L * 60L * 1000L) {
                getSharedPreferences("fgh_mgmt", MODE_PRIVATE).edit()
                        .putLong("ti_sync_at", System.currentTimeMillis()).apply();
                com.clearblue.furrygamehub.data.CloudCard.syncMyTitle(this, null);
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
        /* 冷启动时先换一张随机背景，再建界面；转屏走 configChanges，不会重抽 */
        if (state == null) WallpaperStore.reroll();
        /* 崩溃捕获与专属目录树要在界面构建之前就位：建页过程中的异常也要能落盘。
           Application 已经装过一次；这里兜底给直接 new Activity 的测试/特殊情况。
           目录创建失败不能阻止进入主界面。 */
        try {
            CrashLog.install(getApplicationContext());
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
        try {
            AppLog.init(getApplicationContext());
            /* 主题/语言切换会 recreate 一次，onCreate 再来一遍；启动日志只留一条，不然一次开机记两三条。 */
            if (state == null && !launchLogged) {
                launchLogged = true;
                AppLog.add("APP", "主软件启动 " + versionName(this));
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
        try {
            Storage.ensureTree(this);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
        /* 转屏或界面重建后仍停在原来那个栏目 */
        if (state != null) current = state.getInt(STATE_TAB, Pages.TAB_HOME);
        else {
            int want = getIntent() == null ? -1 : getIntent().getIntExtra(EXTRA_TAB, -1);
            if (want >= 0 && want < TAB_COUNT) {
                current = want;
            } else {
                /* 界面重建（换风格、注册弹层关掉后 recreate）时回到原来那个栏目，
                   以前一律回主页，注册完就停在主页、点「个人」还切不回来 */
                int last = getSharedPreferences("fgh_state", MODE_PRIVATE)
                        .getInt("last_tab", Pages.TAB_HOME);
                if (last >= 0 && last < TAB_COUNT) current = last;
            }
        }
        SystemBars.reset();
        applyTheme();
        p = Palette.of(this);
        cfg = LayoutCfg.compute(this);
        Ui.setScale(cfg.textScale * LocaleHelper.fontFactor(this));
        /* 库还没导入时不拦启动：软件照常进主界面，插件、工具、外链都能用，
           只有「应用库」那一页显示导入卡片。有库但还没打开时才走解压准备页。 */
        hadLibrary = com.clearblue.furrygamehub.data.LibraryPack.present(this);
        /* 首次启动要就地把 73MB 库从 xz 解到私有目录，这段跑在后台线程；
           没就绪时先画一张准备页，解压完 recreate() 走正常流程，主线程不会被卡住。 */
        if (hadLibrary && !com.clearblue.furrygamehub.data.AppDb.prepared()) {
            try {
                setContentView(buildPrepSplash());
                pollPrep();
                return;
            } catch (Throwable ignored) {
                /* 准备页画不出来就继续走正常流程，让后台线程慢慢就绪 */
            }
        }
        enterMain();
    }

    /**
     * 真正进入主界面。冷启动与「解压准备页跑完」都走这一条，
     * 不再用 recreate() —— 重建会把 Activity 拆一遍再建一遍，等于把入口的活干两遍。
     */
    private void enterMain() {
        try {
            setContentView(buildRoot());
            Boot.onUiSet(Boot.ageMs());
            final android.view.View decor = getWindow().getDecorView();
            decor.post(new Runnable() {
                @Override public void run() {
                    Boot.onFirstFrame(Boot.ageMs());
                    /* 首帧后再看 2 秒：这段正是「进去了却被系统判定无响应」的窗口，
                       把最长的一帧间隔记下来，配合 UiWatch 的主线程栈就能定位。 */
                    decor.postDelayed(new Runnable() {
                        @Override public void run() { Boot.reportOnce(); }
                    }, 2000L);
                }
            });
        } catch (Throwable t) {
            /* 页面构建失败时给一个能操作的兜底页，而不是让启动直接闪退。 */
            try { CrashLog.write(this, Thread.currentThread(), t); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
            showEmergencyPage(t);
            return;
        }
        syncPluginShortcuts();
        if (rootView != null) rootView.requestApplyInsets();
        /* 账号可能被管理层注销了：界面上来了再去云端问一次，免得挡着启动 */
        new android.os.Handler(getMainLooper()).postDelayed(new Runnable() {
            @Override public void run() { checkKilled(); }
        }, 1200);
        /* 之后每 45 秒再问一次：人还开着软件的时候被注销，也能当场看到提示 */
        prepHandler.postDelayed(killTick, 45000L);
        /* 云端名片/目录被清掉了，本机有资料就补回去 */
        new android.os.Handler(getMainLooper()).postDelayed(new Runnable() {
            @Override public void run() {
                try { com.clearblue.furrygamehub.data.CloudCard.ensureCloud(MainActivity.this); }
                catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
            }
        }, 8000);
        /* 刚注销完、还没有别账号：新 ID 得先走一遍注册才算能用云端，直接把注册表带出来 */
        new android.os.Handler(getMainLooper()).postDelayed(new Runnable() {
            @Override public void run() {
                try {
                    android.content.SharedPreferences sp = getSharedPreferences("fgh_profile", MODE_PRIVATE);
                    if (!sp.getBoolean("need_register", false)) return;
                    sp.edit().putBoolean("need_register", false).apply();
                    com.clearblue.furrygamehub.page.RegSheet.open(MainActivity.this, Palette.of(MainActivity.this));
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
            }
        }, 2200);
        if (getIntent() != null && getIntent().getBooleanExtra("open_doctor", false)) {
            getIntent().removeExtra("open_doctor");
            if (rootView != null) rootView.postDelayed(new Runnable() {
                @Override public void run() { PluginDoctor.showAll(MainActivity.this, p); }
            }, 700);
        }
        if (getIntent() != null && getIntent().getBooleanExtra("open_maintenance", false)) {
            getIntent().removeExtra("open_maintenance");
            if (rootView != null) rootView.postDelayed(new Runnable() {
                @Override public void run() { Maintenance.showCenter(MainActivity.this, p); }
            }, 700);
        }
        if (getIntent() != null) handleShare(getIntent());
        if (getIntent() != null) handleDeepLink(getIntent());
        /* 等第一帧真正挂到窗口后再弹条款/更新公告：此前 decor 还没进入硬件绘制，
           背景模糊偶尔会贴不上去，公告看起来就像一块不透明的板。 */
        if (rootView != null) rootView.post(new Runnable() {
            @Override public void run() {
                if (!LocaleHelper.hasLanguage(MainActivity.this)) firstRun();
                else termsGate();
            }
        });
        else if (!LocaleHelper.hasLanguage(this)) firstRun();
        else termsGate();
        if (rootView != null) rootView.postDelayed(new Runnable() {
            @Override public void run() { CrashGate.maybeShow(MainActivity.this, p); }
        }, 1200);
        // 链接检测改为用户手动触发，启动时不再自动跑整库。
    }

    /** 启动兜底页：主界面构建异常时仍能让用户进入并选择精简模式，而不是直接闪退。 */
    private void showEmergencyPage(Throwable error) {
        try {
            LinearLayout page = Ui.col(this);
            page.setPadding(Ui.dp(this, 24), Ui.dp(this, 40), Ui.dp(this, 24), Ui.dp(this, 24));
            page.addView(Ui.tv(this, "FurryGameHub", 26, p == null ? 0xFF111111 : p.text, true));
            page.addView(Ui.spacer(this, 10));
            page.addView(Ui.tv(this,
                    L10n.tr(this, "界面加载失败，已记录崩溃日志。可以先用精简模式重试。",
                            "介面載入失敗，已記錄崩潰記錄。可以先用精簡模式重試。",
                            "The interface failed to load. A crash log was saved. Try again in safe mode."),
                    14, p == null ? 0xFF555555 : p.textSub));
            page.addView(Ui.spacer(this, 18));
            TextView retry = Ui.tv(this, L10n.tr(this, "以精简模式重试", "以精簡模式重試", "Retry in safe mode"),
                    15, 0xFFFFFFFF, true);
            retry.setGravity(Gravity.CENTER);
            retry.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 12));
            retry.setBackground(Ui.bg(this, p == null ? 0xFF16B98C : p.primary, 14));
            retry.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    getSharedPreferences("fgh_state", MODE_PRIVATE).edit()
                            .putBoolean("safe_mode", true).apply();
                    recreate();
                }
            });
            page.addView(retry, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            ScrollView sv = new ScrollView(this);
            sv.addView(page);
            setContentView(sv);
        } catch (Throwable ignored) {
            /* 兜底页也失败时，至少保留系统默认错误界面 */
        }
    }

    /**
     * 长按桌面图标时出现的“快捷方式”菜单：只有装了的插件才放进去，
     * 插件被卸掉后再进来会自动消失。不是往桌面强行钉图标，钉图标仍然走插件页那个按钮。
     */
    private void syncPluginShortcuts() {
        if (Build.VERSION.SDK_INT < 25) return;
        try {
            android.content.pm.ShortcutManager sm =
                    (android.content.pm.ShortcutManager) getSystemService(SHORTCUT_SERVICE);
            if (sm == null) return;
            int max = Math.max(0, sm.getMaxShortcutCountPerActivity());
            java.util.List<android.content.pm.ShortcutInfo> list = new java.util.ArrayList<>();
            int rank = 0;
            for (PluginWare.Item it : PluginWare.all()) {
                if (!it.isInstalled(this)) continue;
                if (list.size() >= max) break;
                Intent target = new Intent(this, ShortcutLaunchActivity.class);
                target.putExtra(ShortcutLaunchActivity.EXTRA_PKG, it.pkgForDevice());
                target.putExtra(ShortcutLaunchActivity.EXTRA_ACT, it.activity);
                target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                android.graphics.drawable.Icon icon =
                        android.graphics.drawable.Icon.createWithResource(this, it.iconRes);
                list.add(new android.content.pm.ShortcutInfo.Builder(this, "plugin_" + it.key)
                        .setShortLabel(it.name(this))
                        .setLongLabel(it.name(this))
                        .setIcon(icon)
                        .setIntent(target)
                        .setRank(rank++)
                        .build());
            }
            sm.setDynamicShortcuts(list);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
    }

    /** 首次打开：必须读过条款并勾选同意；不同意就去系统卸载页。 */
    private void termsGate() {
        android.content.SharedPreferences sp = getSharedPreferences("fgh_state", MODE_PRIVATE);
        /* 刚装好第一次打开：先走四页引导（注册 / 头像背景 / 名称简介标签 / 自动上传）。
           条款勾选就在引导第一页上，所以不再单独弹那一整页。 */
        boolean termsOk = sp.getBoolean("terms_ok", false)
                && TermsGate.TERMS_VERSION.equals(sp.getString("terms_version", ""));
        if (!termsOk && !onboardTried) {
            onboardTried = true;
            try {
                if (com.clearblue.furrygamehub.page.OnboardActivity.shouldShow(this)) {
                    startActivityForResult(new android.content.Intent(this,
                            com.clearblue.furrygamehub.page.OnboardActivity.class),
                            com.clearblue.furrygamehub.page.OnboardActivity.REQ);
                    return;
                }
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
        }
        if (termsOk) {
            updateNotice();
            scheduleFirstSync();
            scheduleUpdateCheck();
            return;
        }
        TermsGate.show(this, p, new Runnable() {
            @Override
            public void run() {
                updateNotice();
                scheduleFirstSync();
                scheduleUpdateCheck();
            }
        });
    }

    /**
     * 条款同意、进到主页面之后再等 5 秒，才放行第一次自动上传。
     * 之前是新装一启动就往上发，用户还没看完条款，内容就已经出去了。
     */
    private void scheduleFirstSync() {
        final android.content.SharedPreferences sp = getSharedPreferences("fgh_state", MODE_PRIVATE);
        if (com.clearblue.furrygamehub.data.CloudCard.syncReady(this)) return;
        if (sp.getBoolean("sync_ready_scheduled", false)) return;
        sp.edit().putBoolean("sync_ready_scheduled", true).apply();
        new android.os.Handler(getMainLooper()).postDelayed(new Runnable() {
            @Override public void run() {
                try {
                    com.clearblue.furrygamehub.data.CloudCard.setSyncReady(MainActivity.this);
                    com.clearblue.furrygamehub.data.CloudCard.autoSync(MainActivity.this);
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
            }
        }, 5000);
    }

    /**
     * 每次打开软件都查一次更新：没有新版本什么都不弹，有才弹「立即更新 / 暂不更新」。
     * 之前这行挂在「首次同步」里，老用户那条路直接 return，于是永远查不到。
     */
    private void scheduleUpdateCheck() {
        new android.os.Handler(getMainLooper()).postDelayed(new Runnable() {
            @Override public void run() {
                try {
                    com.clearblue.furrygamehub.data.Updater.autoCheck(MainActivity.this);
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
            }
        }, 3000);
    }

    /** 每个版本第一次打开：只写这一版真实改动，样式跟软件里的卡片一致。 */
    private void updateNotice() {
        android.content.SharedPreferences sp = getSharedPreferences("fgh_state", MODE_PRIVATE);
        String seen = sp.getString("notice_version", "");
        String now = versionName(this) + "-notice";
        if (now.equals(seen)) return;
        final android.content.SharedPreferences state = sp;
        final String shown = now;
        /* 设置页的“更新公告”入口也调用同一个 UpdateNotice，不再各写一份。 */
        UpdateNotice.show(this, p, new Runnable() {
            @Override public void run() {
                state.edit().putString("notice_version", shown).apply();
            }
        });
    }

    private String versionName(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
        } catch (Throwable e) {
            return "1.1.0177";
        }
    }

    private void applyTheme() {
        if (Build.VERSION.SDK_INT >= 26) {
            try {
                getWindow().setColorMode(ActivityInfo.COLOR_MODE_WIDE_COLOR_GAMUT);
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
        }
        String t = LocaleHelper.theme(this);
        boolean dark;
        if ("dark".equals(t)) dark = true;
        else if ("light".equals(t)) dark = false;
        else dark = Palette.systemDark(this);
        setTheme(dark ? R.style.Theme_FGH_Dark : R.style.Theme_FGH_Light);
    }

    private View buildRoot() {
        boolean glass = GlassStyle.on(this);
        boolean spring = SpringStyle.on(this);
        /* 新春风格也要服从排版与侧栏设置：是否侧栏由「排版」决定，靠左/靠右由「侧栏位置」决定。
           侧栏只用图标，所以宽度压到 64dp；但左右方向和横竖屏切换不再写死。 */
        if (spring) {
            cfg.railRight = LocaleHelper.navSideIsRight(this);
            if (cfg.rail) cfg.railWidthDp = Math.min(cfg.railWidthDp, 64);
        }
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(p.bg);
        if (spring) {
            /* 新春底景独立一层：宣纸、远山、窗棂、宫灯、云纹、印章全部自绘。
               页面与导航仍在它上面，横竖屏都以真实宽高重绘，不拉伸位图。 */
            SpringStyle.Backdrop backdrop = new SpringStyle.Backdrop(this);
            root.addView(backdrop, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            backdropParallax = null;
        } else if (glass) {
            /* 壁纸和光泽放进同一个背景层：整层做最多 4° 的轻微 3D 反馈，
               页面文字不跟着转，避免发虚。 */
            FrameLayout backdrop = new FrameLayout(this);
            backdrop.setClipChildren(false);
            backdrop.addView(new GlassWallpaperView(this, WallpaperStore.resolve(this)), new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            backdrop.addView(new GlassSheenView(this), new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            root.addView(backdrop, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            backdropParallax = new GlassParallax(this, backdrop);
        } else {
            backdropParallax = null;
        }

        LinearLayout shell = cfg.rail ? Ui.row(this) : Ui.col(this);
        shell.setClipChildren(false);
        shell.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        nav = cfg.rail ? Ui.col(this) : Ui.row(this);

        /* 导航用一层 FrameLayout 托着：底下一块会滑动的色块，上面才是各个导航项 */
        navHost = new FrameLayout(this);
        if (spring) {
            navHost.setClipChildren(true);
            navHost.setBackground(SpringStyle.panel(this, cfg.rail ? 22 : 26));
            navHost.setElevation(Ui.dp(this, 6));
        } else if (glass) {
            /* 选中透镜在端点会向外扩一点，不能让它被导航容器裁掉。 */
            navHost.setClipChildren(false);
            navHost.setClipToPadding(false);
            navHost.setBackground(GlassStyle.panel(this, cfg.rail ? 24 : 28));
            navHost.setElevation(Ui.dp(this, 10));
            navHost.setTranslationZ(Ui.dp(this, 4));
        } else {
            navHost.setBackgroundColor(p.dark ? 0xFF1B1713 : 0xFFFFFFFF);
        }
        navHost.setTag(R.id.tag_glass_nav_overlay, Boolean.TRUE);
        navGlow = new View(this);
        navGlow.setBackground(spring ? SpringStyle.selection(this)
                : glass ? GlassStyle.selection(this, 20)
                : Ui.bg(this, (p.primary & 0x00FFFFFF) | 0x2A000000, 12));
        navGlow.setAlpha(0f);
        navGlow.setTag(R.id.tag_glass_nav_glow, Boolean.TRUE);
        GlassPageCapture.setNavHost(navHost);
        GlassPageCapture.setNavGlow(navGlow);
        if (glass && !cfg.rail) nav.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 8), 0);
        navHost.addView(navGlow, new FrameLayout.LayoutParams(0, 0));
        nav.setClipChildren(false);
        if (navCarouselMode()) {
            navCarousel = new com.clearblue.furrygamehub.ui.NavCarousel(this, planNavTabs(),
                    tabTitles(), NAV_ICON, NAV_ICON_ON, p.primary, p.textSub,
                    spring ? SpringStyle.selection(this) : Ui.bg(this, (p.primary & 0x00FFFFFF) | 0x2A000000, 12),
                    LocaleHelper.animFactor(this));
            navCarousel.setOnPick(new com.clearblue.furrygamehub.ui.NavCarousel.OnPick() {
                @Override public void onPick(int tab) { setTab(tab); }
            });
            navHost.addView(navCarousel, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        } else {
            navHost.addView(nav, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        navHost.post(new Runnable() {
            @Override public void run() { GlassPageCapture.requestNav(); }
        });
        if (glass) {
            /* 一整条导航都能接手势：从图标之间的空隙起手也能拖胶囊，不再只认图标那一小块。 */
            View swipe = new View(this);
            swipe.setBackgroundColor(0x00000000);
            swipe.setClickable(true);
            final int slop = ViewConfiguration.get(this).getScaledTouchSlop();
            final float[] down = new float[2];
            final boolean[] moved = new boolean[1];
            final int[] pressed = new int[1];
            final Runnable[] press = new Runnable[1];
            press[0] = new Runnable() {
                @Override public void run() {
                    int i = pressed[0];
                    int tab = navTabAt(i);
                    if (tab >= 0) beginNavDrag(navItems[i], tab);
                }
            };
            swipe.setOnTouchListener(new View.OnTouchListener() {
                @Override public boolean onTouch(View v, MotionEvent e) {
                    switch (e.getActionMasked()) {
                        case MotionEvent.ACTION_DOWN:
                            pressed[0] = nearestNavIndex(e.getRawX(), e.getRawY());
                            down[0] = e.getRawX();
                            down[1] = e.getRawY();
                            moved[0] = false;
                            swipe.postDelayed(press[0], 300);
                            return true;
                        case MotionEvent.ACTION_MOVE: {
                            float dx = e.getRawX() - down[0];
                            float dy = e.getRawY() - down[1];
                            if (navDragActive) {
                                moveNavDrag(e.getRawX(), e.getRawY());
                            } else if (Math.abs(dx) > slop || Math.abs(dy) > slop) {
                                moved[0] = true;
                                swipe.removeCallbacks(press[0]);
                                float primary = cfg.rail ? dy : dx;
                                float cross = cfg.rail ? dx : dy;
                                if (Math.abs(primary) > slop * 1.35f && Math.abs(primary) > Math.abs(cross) * 1.2f) {
                                    int tab0 = navTabAt(pressed[0]);
                                    if (tab0 >= 0) beginNavDrag(navItems[pressed[0]], tab0);
                                    moveNavDrag(e.getRawX(), e.getRawY());
                                }
                            }
                            return true;
                        }
                        case MotionEvent.ACTION_UP:
                            swipe.removeCallbacks(press[0]);
                            if (navDragActive) finishNavDrag();
                            else if (!moved[0] && navTabAt(pressed[0]) >= 0) setTab(navTabAt(pressed[0]));
                            return true;
                        case MotionEvent.ACTION_CANCEL:
                            swipe.removeCallbacks(press[0]);
                            if (navDragActive) cancelNavDrag();
                            return true;
                        default:
                            return true;
                    }
                }
            });
            navHost.addView(swipe, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }

        content = new EdgeFadeLayout(this);
        /* 页面快照采集器的锚点：这个容器里的真实文字/图标会被玻璃折射。 */
        content.setTag(R.id.tag_glass_page_root, Boolean.TRUE);
        /* 可用宽度一变（首次布局、转屏、侧边导航出现/消失）就重新收敛页面宽度 */
        content.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int left, int top, int right, int bottom,
                                       int oldLeft, int oldTop, int oldRight, int oldBottom) {
                if ((right - left) == (oldRight - oldLeft)) return;
                ViewGroup g = (ViewGroup) v;
                for (int i = 0; i < g.getChildCount(); i++) fitPageWidth(g.getChildAt(i));
            }
        });

        boolean overlayNav = glass && !cfg.rail;
        GlassPageCapture.setOverlayNeeded(overlayNav);
        GlassPageCapture.setRailMode(glass && cfg.rail);
        if (cfg.rail) {
            int railGap = adaptiveEdgeGapPx();
            LinearLayout.LayoutParams navLp = new LinearLayout.LayoutParams(
                    Ui.dp(this, cfg.railWidthDp()), ViewGroup.LayoutParams.MATCH_PARENT);
            /* 横屏侧栏不再只有玻璃风格让位：薄荷/新春侧栏原来贴着屏幕上下沿，
               第一项「主页」直接画到状态栏时间底下、最后一项压进系统手势条。
               现在三种风格都让出系统栏 + 一段呼吸位；玻璃仍在容器上留边距（面板要浮起来），
               另外两种把内边距加在条目容器里，面板底色照旧铺满整条。 */
            if (glass) {
                navLp.topMargin = SystemBars.top() + railGap;
                navLp.bottomMargin = SystemBars.bottom() + railGap;
                if (cfg.railRight) navLp.rightMargin = SystemBars.right() + railGap;
                else navLp.leftMargin = SystemBars.left() + railGap;
            } else {
                nav.setPadding(Ui.dp(this, 4), SystemBars.top() + railGap,
                        Ui.dp(this, 4), SystemBars.bottom() + railGap);
            }
            LinearLayout.LayoutParams contentLp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
            if (cfg.railRight) {
                /* 默认给右撇子：导航栏在屏幕右侧 */
                shell.addView(content, contentLp);
                shell.addView(navHost, navLp);
            } else {
                shell.addView(navHost, navLp);
                shell.addView(content, contentLp);
            }
        } else if (overlayNav) {
            /* 玻璃模式：页面铺满整屏，导航浮在最上面——底下的真实内容会穿过导航玻璃，
               而不是把页面截断在导航上方、只剩壁纸可反射。 */
            shell.addView(content, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        } else {
            shell.addView(content, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
            /* 轮播底栏要放得下 23dp 的图标 + 一行文字，比普通底栏高一点，
               不然选中的名字会被底栏下缘切掉一半。 */
            LinearLayout.LayoutParams navLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, navCarouselMode() ? 74 : 68));
            shell.addView(navHost, navLp);
        }
        root.addView(shell);
        /* 横屏左右各留一段基础边距（档位可在设置里改），竖屏这里是 0，观感不变。 */
        shiftContentFor(0);
        if (overlayNav) {
            FrameLayout.LayoutParams navLp = new FrameLayout.LayoutParams(
                    glassNavWidthPx(), Ui.dp(this, 58));
            navLp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
            navLp.bottomMargin = Ui.dp(this, 12);
            root.addView(navHost, navLp);
        }

        installSidePanels(root, glass);

        /* 三键导航 / 手势导航：把系统栏实际占用的位置让给导航栏，避免被遮挡 */
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                int bottom;
                int left;
                int right;
                int top;
                if (Build.VERSION.SDK_INT >= 30) {
                    android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
                    bottom = bars.bottom;
                    left = bars.left;
                    right = bars.right;
                    top = bars.top;
                } else {
                    bottom = insets.getSystemWindowInsetBottom();
                    left = insets.getSystemWindowInsetLeft();
                    right = insets.getSystemWindowInsetRight();
                    top = insets.getSystemWindowInsetTop();
                }
                applySystemBarInsets(bottom, left, right, top);
                return insets;
            }
        });
        rootView = root;

        GlassPageCapture.onCaptured = new Runnable() {
            @Override public void run() {
                if (navHost != null) navHost.invalidate();
                if (navGlow != null) navGlow.invalidate();
            }
        };
        refreshNav();
        renderPage();
        if (GlassStyle.on(this)) GlassPageCapture.attach(content);
        return root;
    }

    /** 左右侧栏不是弹窗，是两块可以独立滚动、独立返回的页面。 */
    private void installSidePanels(final FrameLayout root, boolean glass) {
        final int panelW = sidePanelWidthPx();
        int scrim = 0x99000000;

        leftSideLayer = sideLayer(panelW, scrim, true);
        leftSidePanel = sideBody(true, glass, panelW);
        leftSideLayer.addView(leftSidePanel, new FrameLayout.LayoutParams(
                panelW, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.START));
        leftSidePanel.setTranslationX(-panelW);

        rightSideLayer = sideLayer(panelW, scrim, false);
        rightSidePanel = sideBody(false, glass, panelW);
        rightSideLayer.addView(rightSidePanel, new FrameLayout.LayoutParams(
                panelW, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.END));
        rightSidePanel.setTranslationX(panelW);

        leftSideLayer.setVisibility(View.GONE);
        rightSideLayer.setVisibility(View.GONE);

        // 两侧各留一个可见的窄把手，点一下就能展开；同时保留边缘滑动。
        TextView left = Ui.tv(this, "☰", 15, p.textSub, true);
        left.setGravity(Gravity.CENTER);
        left.setBackground(Ui.bg(this, (p.surface & 0x00FFFFFF) | 0xCC000000, 11));
        left.setElevation(Ui.dp(this, 6));
        left.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openSide(1); }
        });
        FrameLayout.LayoutParams llp = new FrameLayout.LayoutParams(
                Ui.dp(this, 24), Ui.dp(this, 62), Gravity.START | Gravity.CENTER_VERTICAL);
        root.addView(left, llp);

        TextView right = Ui.tv(this, "⋯", 15, p.textSub, true);
        right.setGravity(Gravity.CENTER);
        right.setBackground(Ui.bg(this, (p.surface & 0x00FFFFFF) | 0xCC000000, 11));
        right.setElevation(Ui.dp(this, 6));
        right.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openSide(2); }
        });
        FrameLayout.LayoutParams rlp = new FrameLayout.LayoutParams(
                Ui.dp(this, 24), Ui.dp(this, 62), Gravity.END | Gravity.CENTER_VERTICAL);
        root.addView(right, rlp);

        edgeSwipe(root, true);
        edgeSwipe(root, false);

        // 侧栏最后加，盖住把手和边缘手势层；关掉时再把把手露出来。
        root.addView(leftSideLayer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(rightSideLayer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private FrameLayout sideLayer(final int panelW, int scrimColor, final boolean left) {
        FrameLayout layer = new FrameLayout(this);
        layer.setVisibility(View.GONE);
        View scrim = new View(this);
        scrim.setBackgroundColor(scrimColor);
        /* 宽屏分栏：正文让位后侧栏不再压暗页面，也不拦截正文点击 */
        if (splitMode()) scrim.setVisibility(View.GONE);
        scrim.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { closeSide(); }
        });
        layer.addView(scrim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return layer;
    }

    /**
     * 侧栏底部要同时让出系统三键/手势条和悬浮底栏；只留 18dp 会让最后几行压到导航上。
     * 竖屏悬浮底栏约 58dp 高、离底 12dp，再留一点呼吸位；横屏侧栏模式没有底栏，只让系统栏。
     */
    private int sidePanelBottomPadding() {
        int system = SystemBars.bottom();
        int appNav = (cfg != null && !cfg.rail) ? Ui.dp(this, 78) : 0;
        return Ui.dp(this, 18) + system + appNav;
    }

    /** 平板/三折叠这种宽屏：侧栏不再是压暗的抽屉，而是占一侧、正文自动让位的分栏。 */
    private boolean splitMode() {
        return cfg != null && cfg.twoPane;
    }

    /**
     * 侧栏宽度：小屏最多占 86% 宽，别把正文挤没；平板/折叠屏展开时分栏用更宽的一列。
     * 320dp 的小屏手机拿到 275dp 左右，够放下标题和两行说明；大屏直接给 360dp。
     */
    private int sidePanelWidthPx() {
        int screen = getResources().getDisplayMetrics().widthPixels;
        int want = Ui.dp(this, splitMode() ? 360 : 312);
        if (splitMode()) return Math.min(want, Math.round(screen * 0.5f));
        int cap = Math.round(screen * 0.86f);
        return Math.max(Ui.dp(this, 252), Math.min(want, cap));
    }

    /** 横屏时正文两侧的基础边距：侧栏贴着屏幕一侧，正文再贴边文字就全堆到左边了。 */
    private int landEdgeBasePx() {
        return (cfg != null && cfg.landscape) ? LayoutCfg.landMarginPx(this) : 0;
    }

    /** 分栏模式下把正文让出一侧；非分栏保持原样，不改变手机上的抽屉行为。 */
    private void shiftContentFor(int which) {
        if (content == null) return;
        int base = landEdgeBasePx();
        if (!splitMode()) {
            if (content.getPaddingLeft() != base) {
                content.setPadding(base, content.getPaddingTop(), base, content.getPaddingBottom());
            }
            return;
        }
        int w = sidePanelWidthPx();
        int left = (which == 1 ? w : 0) + base;
        int right = (which == 2 ? w : 0) + base;
        content.setPadding(left, content.getPaddingTop(), right, content.getPaddingBottom());
    }

    /** 左侧栏顶部的全站搜索：应用、插件、设置项、最近记录一起搜，结果点一下就到。 */
    private View sideSearchBox() {
        LinearLayout box = Ui.col(this);
        box.setPadding(0, Ui.dp(this, 4), 0, 0);
        final EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setTextSize(13);
        input.setTextColor(p.text);
        input.setHintTextColor(p.textSub);
        input.setHint(L10n.tr(this, "搜索应用、插件、设置", "搜尋應用、外掛、設定", "Search apps, plugins, settings"));
        input.setBackground(Ui.bgStroke(this, p.surfaceAlt, 11, p.divider, 1));
        input.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        input.setContentDescription(input.getHint());
        box.addView(input, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        final LinearLayout out = Ui.col(this);
        box.addView(out);
        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence cs, int st, int c, int a) {}
            @Override public void onTextChanged(CharSequence cs, int st, int b, int c) {}
            @Override public void afterTextChanged(Editable e) { renderSideSearch(out, e.toString()); }
        });
        return box;
    }

    private void renderSideSearch(LinearLayout out, String raw) {
        out.removeAllViews();
        String q = raw == null ? "" : raw.trim().toLowerCase(java.util.Locale.ROOT);
        if (q.length() == 0) {
            TextView tip = Ui.tv(this, L10n.tr(this, "输入关键词：应用名、插件名或设置项",
                            "輸入關鍵字：應用名稱、外掛名稱或設定項目",
                            "Type an app, plugin or settings name"),
                    11.5f, p.textSub);
            tip.setPadding(Ui.dp(this, 4), Ui.dp(this, 6), Ui.dp(this, 4), Ui.dp(this, 2));
            out.addView(tip);
            return;
        }
        int shown = 0;
        final int MAX = 14;

        // 侧栏搜索直接走 SQLite 查询（百万级条目也只取前几条），不再把全库读进内存。
        for (final DataStore.Software soft : DataStore.get(this).db().quick(q, MAX)) {
            if (shown >= MAX) break;
            out.addView(sideResultRow(soft.name, L10n.tr(this, "应用", "應用", "App"), new View.OnClickListener() {
                @Override public void onClick(View v) {
                    PageApps.setSearch(soft.name);
                    closeSide();
                    setTab(Pages.TAB_APPS);
                }
            }));
            shown++;
        }

        for (final PluginWare.Item it : PluginWare.all()) {
            if (shown >= MAX) break;
            String name = it.name(this);
            if (name == null || !name.toLowerCase(java.util.Locale.ROOT).contains(q)) continue;
            out.addView(sideResultRow(name, L10n.tr(this, "插件", "外掛", "Plugin"), new View.OnClickListener() {
                @Override public void onClick(View v) {
                    PagePlugins.setSearch(it.name(MainActivity.this));
                    closeSide();
                    setTab(Pages.TAB_PLUGINS);
                }
            }));
            shown++;
        }

        String[][] settings = {
                {"settings_language", "语言"}, {"settings_theme", "主题"},
                {"settings_layout", "排版"}, {"settings_nav_side", "侧栏位置"},
                {"settings_font_size", "字号"}, {"settings_anim_speed", "动画速度"},
                {"settings_storage", "存储位置"}};
        for (String[] row : settings) {
            if (shown >= MAX) break;
            int id = getResources().getIdentifier(row[0], "string", getPackageName());
            if (id == 0) continue;
            final String label = getString(id);
            if (!label.toLowerCase(java.util.Locale.ROOT).contains(q)) continue;
            out.addView(sideResultRow(label, L10n.tr(this, "设置", "設定", "Settings"), new View.OnClickListener() {
                @Override public void onClick(View v) { closeSide(); setTab(Pages.TAB_SETTINGS); }
            }));
            shown++;
        }

        for (final Recent.Entry e : Recent.list(this)) {
            if (shown >= MAX) break;
            if (e.label == null || !e.label.toLowerCase(java.util.Locale.ROOT).contains(q)) continue;
            out.addView(sideResultRow(e.label, L10n.tr(this, "最近", "最近", "Recent"), new View.OnClickListener() {
                @Override public void onClick(View v) { closeSide(); Recent.open(MainActivity.this, e); }
            }));
            shown++;
        }

        if (shown == 0) {
            TextView none = Ui.tv(this, L10n.tr(this, "没有匹配的条目", "沒有符合的條目", "Nothing matched"),
                    11.5f, p.textSub);
            none.setPadding(Ui.dp(this, 4), Ui.dp(this, 6), Ui.dp(this, 4), Ui.dp(this, 2));
            out.addView(none);
        }
    }

    private View sideResultRow(String title, String type, View.OnClickListener l) {
        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 10), Ui.dp(this, 9), Ui.dp(this, 8), Ui.dp(this, 9));
        row.setBackground(Ui.bg(this, p.surfaceAlt, 10));
        TextView t = Ui.tv(this, title, 13.5f, p.text, true);
        t.setMaxLines(1);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        row.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView tag = Ui.tv(this, type, 10, p.textSub);
        tag.setPadding(Ui.dp(this, 6), 0, Ui.dp(this, 2), 0);
        row.addView(tag);
        row.setClickable(true);
        row.setContentDescription(title + " " + type);
        row.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 6);
        row.setLayoutParams(lp);
        return row;
    }

    /** 最近条目：点开、星标固定到最上面、叉号单独删掉。 */
    private View recentRow(final Recent.Entry e) {
        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8));
        row.setBackground(Ui.bg(this, p.surfaceAlt, 10));
        LinearLayout text = Ui.col(this);
        TextView t = Ui.tv(this, e.label, 13.5f, p.text, true);
        t.setMaxLines(1);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        text.addView(t);
        TextView sub = Ui.tv(this, recentTypeLabel(e.type), 10.5f, p.textSub);
        text.addView(sub);
        row.addView(text, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        boolean pin = Recent.isPinned(this, e);
        TextView star = Ui.tv(this, pin ? "★" : "☆", 15, pin ? p.primary : p.textSub, true);
        star.setGravity(Gravity.CENTER);
        star.setPadding(Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8), Ui.dp(this, 4));
        star.setContentDescription(L10n.tr(this, "固定或取消固定", "固定或取消固定", "Pin or unpin"));
        star.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Recent.togglePin(MainActivity.this, e);
                rebuildLeftPanel();
                leftSidePanel.setTranslationX(0f);
            }
        });
        row.addView(star);

        TextView del = Ui.tv(this, "✕", 13, p.textSub, true);
        del.setGravity(Gravity.CENTER);
        del.setPadding(Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8), Ui.dp(this, 4));
        del.setContentDescription(L10n.tr(this, "从最近记录移除", "從最近記錄移除", "Remove from recents"));
        del.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Recent.remove(MainActivity.this, e);
                rebuildLeftPanel();
                leftSidePanel.setTranslationX(0f);
            }
        });
        row.addView(del);

        row.setClickable(true);
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { closeSide(); Recent.open(MainActivity.this, e); }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 6);
        row.setLayoutParams(lp);
        return row;
    }

    /** 右侧栏顶部的动作台：常用的四个动作做成方块，不用再滚动找。 */
    private View sideActionGrid() {
        LinearLayout grid = Ui.col(this);
        LinearLayout r1 = Ui.row(this);
        r1.addView(sideTile(L10n.tr(this, "搜索", "搜尋", "Search"), new View.OnClickListener() {
            @Override public void onClick(View v) { openSide(1); }
        }), tileLp());
        r1.addView(Ui.hspacer(this, 8));
        r1.addView(sideTile(L10n.tr(this, "下载", "下載", "Downloads"), new View.OnClickListener() {
            @Override public void onClick(View v) { closeSide(); Downloads.open(MainActivity.this); }
        }), tileLp());
        grid.addView(r1);
        LinearLayout r2 = Ui.row(this);
        r2.setPadding(0, Ui.dp(this, 8), 0, 0);
        r2.addView(sideTile(L10n.tr(this, "维护", "維護", "Maintain"), new View.OnClickListener() {
            @Override public void onClick(View v) { closeSide(); Maintenance.showCenter(MainActivity.this, p); }
        }), tileLp());
        r2.addView(Ui.hspacer(this, 8));
        r2.addView(sideTile(L10n.tr(this, "公告", "公告", "Notice"), new View.OnClickListener() {
            @Override public void onClick(View v) { closeSide(); UpdateNotice.show(MainActivity.this, p, null); }
        }), tileLp());
        grid.addView(r2);
        LinearLayout r3 = Ui.row(this);
        r3.setPadding(0, Ui.dp(this, 8), 0, 0);
        r3.addView(sideTile(L10n.tr(this, "账号", "帳號", "Account"), new View.OnClickListener() {
            @Override public void onClick(View v) {
                closeSide();
                com.clearblue.furrygamehub.page.RegSheet.open(MainActivity.this, p);
            }
        }), tileLp());
        r3.addView(Ui.hspacer(this, 8));
        r3.addView(sideTile(L10n.tr(this, "检测更新", "檢測更新", "Check update"), new View.OnClickListener() {
            @Override public void onClick(View v) { closeSide(); checkUpdate(); }
        }), tileLp());
        grid.addView(r3);
        return grid;
    }

    private LinearLayout.LayoutParams tileLp() {
        return new LinearLayout.LayoutParams(0, Ui.dp(this, 54), 1f);
    }

    private View sideTile(String label, View.OnClickListener l) {
        LinearLayout tile = Ui.col(this);
        tile.setGravity(Gravity.CENTER);
        tile.setBackground(Ui.bg(this, p.surfaceAlt, 13));
        TextView t = Ui.tv(this, label, 13.5f, p.text, true);
        t.setGravity(Gravity.CENTER);
        tile.addView(t);
        tile.setClickable(true);
        tile.setContentDescription(label);
        tile.setOnClickListener(l);
        return tile;
    }

    private LinearLayout sideBody(boolean left, boolean glass, int panelW) {
        LinearLayout panel = Ui.col(this);
        panel.setBackground(glass ? GlassStyle.panel(this, 26) : Ui.bg(this, p.surface, 0));
        panel.setPadding(Ui.dp(this, 18), Ui.dp(this, 18) + SystemBars.top(),
                Ui.dp(this, 16), Ui.dp(this, 8) + SystemBars.bottom());
        panel.setElevation(Ui.dp(this, 16));
        panel.setClipChildren(false);

        /* 顶上只留一颗关闭按钮：标题和说明都放进滚动区，上滑时跟着一起走，
           不会有一块固定高度的标题区压住下面的内容。 */
        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
        TextView closeBtn = Ui.tv(this, "✕", 17, p.textSub, true);
        closeBtn.setGravity(Gravity.CENTER);
        closeBtn.setPadding(Ui.dp(this, 8), Ui.dp(this, 3), Ui.dp(this, 8), Ui.dp(this, 3));
        closeBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { closeSide(); }
        });
        head.addView(closeBtn);
        panel.addView(head);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(false);
        LinearLayout body = Ui.col(this);
        scroll.addView(body);
        panel.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        TextView title = Ui.tv(this, left ? L10n.tr(this, "全站目录", "全站目錄", "Site index")
                : L10n.tr(this, "工具侧栏", "工具側欄", "Tool rail"), 25, p.text, true);
        body.addView(title);

        TextView sub = Ui.tv(this, left
                ? L10n.tr(this, "左侧独立页 · 目录不占用正文", "左側獨立頁 · 目錄不佔用正文", "Left page · index without covering content")
                : L10n.tr(this, "右侧独立页 · 工具随时可取", "右側獨立頁 · 工具隨時可取", "Right page · tools at hand"),
                11.5f, p.textSub);
        sub.setPadding(0, Ui.dp(this, 5), 0, Ui.dp(this, 10));
        body.addView(sub);

        if (left) {
            body.addView(sideSearchBox());
            sideSection(body, L10n.tr(this, "翻 页", "翻 頁", "PAGES"));
            /* 只认 planNavTabs() 一处来源：底栏加了栏目、这里自动跟着有，不会再漏项。 */
            int[] tabs = planNavTabs();
            for (int tab : tabs) {
                final int t = tab;
                body.addView(sideRow(navTitle(t), "", new View.OnClickListener() {
                    @Override public void onClick(View v) { setTab(t); closeSide(); }
                }));
            }
            /* 改版：CE 版、兽聊版与官方精简版各有独立页，这里也留入口，不用先跑主页找卡片。 */
            sideSection(body, L10n.tr(this, "改 版", "改 版", "EDITIONS"));
            body.addView(sideRow(L10n.tr(this, "CE 版（社区版）", "CE 版（社群版）", "CE edition"),
                    CeInfo.DOMAIN, new View.OnClickListener() {
                        @Override public void onClick(View v) { closeSide(); CeInfo.open(MainActivity.this); }
                    }));
            body.addView(sideRow(L10n.tr(this, "兽聊版", "獸聊版", "Shouliao edition"),
                    Editions.SL_DOMAIN, new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            closeSide();
                            DetailActivity.open(MainActivity.this, DetailActivity.TYPE_SL, -1,
                                    Editions.SL_NAME);
                        }
                    }));
            body.addView(sideRow(CeInfo.liteTitle(this),
                    L10n.tr(this, "主软件自己的轻量安装包", "主軟體自己的輕量安裝包", "The app's own lightweight build"),
                    new View.OnClickListener() {
                        @Override public void onClick(View v) { closeSide(); CeInfo.openLite(MainActivity.this); }
                    }));
            sideSection(body, L10n.tr(this, "账 号", "帳 號", "ACCOUNT"));
            body.addView(sideRow(L10n.tr(this, "账号与切换", "帳號與切換", "Account & switching"),
                    com.clearblue.furrygamehub.data.Account.registered(this)
                            ? L10n.tr(this, "切换账号、修改密码、登出", "切換帳號、修改密碼、登出",
                            "Switch account, change password, log out")
                            : L10n.tr(this, "还没注册，点一下补密码", "還沒註冊，點一下補密碼",
                            "Not registered yet — tap to set a password"),
                    new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            closeSide();
                            com.clearblue.furrygamehub.page.RegSheet.open(MainActivity.this, p);
                        }
                    }));
            sideSection(body, L10n.tr(this, "最 近 打 开", "最 近 打 開", "RECENTLY OPENED"));
            java.util.List<Recent.Entry> recents = Recent.list(this);
            if (recents.isEmpty()) {
                TextView hint = Ui.tv(this, L10n.tr(this,
                        "打开软件、AI、Furry 站点、插件或网页后，会在这里按时间列出，最多 10 条。",
                        "開啟軟體、AI、Furry 站點、外掛或網頁後，會在這裡按時間列出，最多 10 條。",
                        "Apps, AI, Furry sites, plugins and web pages you open appear here, newest first, up to 10."),
                        11.5f, p.textSub);
                hint.setLineSpacing(Ui.dp(this, 4), 1f);
                hint.setPadding(Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 10));
                body.addView(hint);
            } else {
                for (final Recent.Entry e : recents) {
                    body.addView(recentRow(e));
                }
            }
        } else {
            sideSection(body, L10n.tr(this, "快 捷", "快 捷", "QUICK"));
            LinearLayout favWrap = Ui.col(MainActivity.this);
            favWrap.setPadding(0, Ui.dp(MainActivity.this, 2), 0, Ui.dp(MainActivity.this, 10));
            favWrap.addView(FavSheet.entryRow(MainActivity.this, p));
            body.addView(favWrap);
            body.addView(sideActionGrid());
            sideSection(body, L10n.tr(this, "外 观", "外 觀", "APPEARANCE"));
            body.addView(languagePicker());
            /* 三套风格各占一行：薄荷纸张、液态玻璃、新春风格；当前那套在副标题里写「现在用的」。 */
            body.addView(styleRow(GlassStyle.MINT,
                    L10n.tr(this, "薄荷纸张", "薄荷紙張", "Mint paper"),
                    L10n.tr(this, "默认视觉 · 纸感卡片与薄荷绿", "預設視覺 · 紙感卡片與薄荷綠",
                            "Default look · paper cards and mint green")));
            body.addView(styleRow(GlassStyle.GLASS,
                    L10n.tr(this, "液态玻璃", "液態玻璃", "Liquid glass"),
                    L10n.tr(this, "整屏透镜与模糊，翻页带流光", "整屏透鏡與模糊，翻頁帶流光",
                            "Full-screen lens and blur, with a light sweep on page turns")));
            body.addView(styleRow(SpringStyle.SPRING,
                    L10n.tr(this, "新春风格 2027", "新春風格 2027", "Spring style 2027"),
                    L10n.tr(this, "宣纸与朱红，宫灯、卷轴、云纹三套动效", "宣紙與朱紅，宮燈、卷軸、雲紋三套動效",
                            "Rice paper and vermilion, with lantern, scroll and cloud motion")));
            body.addView(sideRow(L10n.tr(this, "侧栏靠左 / 靠右", "側欄靠左 / 靠右", "Rail side"),
                    LocaleHelper.navSideIsRight(MainActivity.this)
                            ? L10n.tr(this, "现在靠右", "現在靠右", "Right now")
                            : L10n.tr(this, "现在靠左", "現在靠左", "Left now"),
                    new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            LocaleHelper.setNavSide(MainActivity.this,
                                    LocaleHelper.navSideIsRight(MainActivity.this)
                                            ? LocaleHelper.SIDE_LEFT : LocaleHelper.SIDE_RIGHT);
                            recreate();
                        }
                    }));
        }
        /* ScrollView 自己的 padding 在部分 ROM 上不会挡住绘制；在内容末尾再留一段真实空白，
           这样滚到底时最后一条一定停在悬浮底栏和系统三键上方，横竖屏都一样。 */
        body.addView(Ui.spacer(this, sidePanelBottomPadding()));
        return panel;
    }

    private void sideSection(LinearLayout body, String title) {
        TextView t = Ui.tv(this, title, 10, p.primary, true);
        t.setLetterSpacing(0.16f);
        t.setPadding(Ui.dp(this, 4), Ui.dp(this, 16), 0, Ui.dp(this, 6));
        body.addView(t);
    }

    /** 侧栏里的一行风格选项：当前在用的那套标「现在用的」，点另一套就换并重建界面。 */
    private View styleRow(final String style, String name, String desc) {
        final boolean cur = style.equals(LocaleHelper.style(this));
        return sideRow(name, cur ? L10n.tr(this, "现在用的", "現在用的", "In use") : desc,
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        if (style.equals(LocaleHelper.style(MainActivity.this))) {
                            closeSide();
                            return;
                        }
                        LocaleHelper.setStyle(MainActivity.this, style);
                        recreate();
                    }
                });
    }

    /** 右侧栏那颗「检测更新」：与设置页同一套检查逻辑，查到新版才弹更新页。 */
    private void checkUpdate() {
        Toast.makeText(this, L10n.tr(this, "正在检查…", "正在檢查…", "Checking…"),
                Toast.LENGTH_SHORT).show();
        com.clearblue.furrygamehub.data.Updater.check(this,
                new com.clearblue.furrygamehub.data.Updater.Check() {
            @Override public void done(final org.json.JSONObject latest, final String err) {
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (latest == null) {
                            Toast.makeText(MainActivity.this, L10n.tr(MainActivity.this,
                                            "查不到，可能网络不通：", "查不到，可能網路不通：",
                                            "Cannot reach: ") + err, Toast.LENGTH_LONG).show();
                        } else if (!com.clearblue.furrygamehub.data.Updater.isNewer(MainActivity.this, latest)) {
                            Toast.makeText(MainActivity.this, L10n.tr(MainActivity.this,
                                    "已经是最新版本", "已經是最新版本", "Already the latest")
                                    + "\n" + com.clearblue.furrygamehub.data.Updater.lastCheckText(MainActivity.this),
                                    Toast.LENGTH_LONG).show();
                        } else {
                            com.clearblue.furrygamehub.data.Updater.show(MainActivity.this, p, latest, true);
                        }
                    }
                });
            }
        });
    }

    private View sideRow(String title, String sub, View.OnClickListener l) {
        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 13), Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12));
        row.setBackground(Ui.bg(this, p.surfaceAlt, 12));
        LinearLayout text = Ui.col(this);
        text.addView(Ui.tv(this, title, 14.5f, p.text, true));
        if (sub != null && sub.length() > 0) {
            TextView s = Ui.tv(this, sub, 10.5f, p.textSub);
            s.setPadding(0, Ui.dp(this, 2), 0, 0);
            text.addView(s);
        }
        row.addView(text, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(Ui.tv(this, "›", 17, p.primary, true));
        row.setClickable(true);
        row.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, 7);
        row.setLayoutParams(lp);
        return row;
    }

    private String recentTypeLabel(String type) {
        if (DetailActivity.TYPE_APP.equals(type)) return L10n.tr(this, "软件", "軟體", "App");
        if (DetailActivity.TYPE_AI.equals(type)) return L10n.tr(this, "AI 站点", "AI 站點", "AI site");
        if (DetailActivity.TYPE_FURRY.equals(type)) return L10n.tr(this, "Furry 站点", "Furry 站點", "Furry site");
        if (DetailActivity.TYPE_PLUGIN.equals(type) || "plugin".equals(type)) return L10n.tr(this, "插件", "外掛", "Plugin");
        if ("web".equals(type)) return L10n.tr(this, "网站", "網站", "Website");
        if ("tab".equals(type)) return L10n.tr(this, "页面", "頁面", "Page");
        return type == null ? "" : type;
    }

    /** 语言不再循环切换：点开后向下展开简体 / 繁體 / English，点哪一项就立刻切到哪一项。 */
    private View languagePicker() {
        LinearLayout box = Ui.col(this);
        String current = LocaleHelper.langIndex(this) == 1
                ? L10n.tr(this, "繁體", "繁體", "Traditional Chinese")
                : (LocaleHelper.langIndex(this) == 2
                        ? "English" : L10n.tr(this, "简体", "簡體", "Simplified Chinese"));
        View head = sideRow(L10n.tr(this, "切换语言", "切換語言", "Switch language"),
                L10n.tr(this, "当前：", "目前：", "Current: ") + current,
                null);
        final LinearLayout choices = Ui.col(this);
        choices.setVisibility(View.GONE);
        for (int i = 0; i < 3; i++) {
            final String code = LocaleHelper.langCode(i);
            String label = i == 0 ? "简体" : (i == 1 ? "繁體" : "English");
            choices.addView(languageOption(label, code));
        }
        head.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { toggleExpand(choices); }
        });
        box.addView(head);
        box.addView(choices);
        return box;
    }

    private View languageOption(String label, final String code) {
        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 24), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        boolean on = code.equals(LocaleHelper.language(this));
        TextView name = Ui.tv(this, label, 13.5f, on ? p.primary : p.text, on);
        row.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (on) row.addView(Ui.tv(this, "✓", 13.5f, p.primary, true));
        row.setBackground(Ui.bg(this, on ? p.surfaceAlt : 0x00000000, 9));
        row.setClickable(true);
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (code.equals(LocaleHelper.language(MainActivity.this))) return;
                LocaleHelper.setLanguage(MainActivity.this, code);
                recreate();
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, 3);
        row.setLayoutParams(lp);
        return row;
    }

    private void toggleExpand(final View target) {
        if (target.getVisibility() == View.VISIBLE) {
            final int h = target.getHeight();
            ValueAnimator a = ValueAnimator.ofInt(h, 0);
            a.setDuration(180);
            a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override public void onAnimationUpdate(ValueAnimator v) {
                    target.getLayoutParams().height = (Integer) v.getAnimatedValue();
                    target.requestLayout();
                }
            });
            a.addListener(new AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(Animator animation) {
                    target.setVisibility(View.GONE);
                    target.getLayoutParams().height = ViewGroup.LayoutParams.WRAP_CONTENT;
                    target.requestLayout();
                }
            });
            a.start();
            return;
        }
        target.setVisibility(View.VISIBLE);
        target.measure(View.MeasureSpec.makeMeasureSpec(Ui.dp(MainActivity.this, 300),
                View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0,
                View.MeasureSpec.UNSPECIFIED));
        final int h = target.getMeasuredHeight();
        target.getLayoutParams().height = 0;
        target.setAlpha(0f);
        target.requestLayout();
        ValueAnimator a = ValueAnimator.ofInt(0, h);
        a.setDuration(200);
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator v) {
                target.getLayoutParams().height = (Integer) v.getAnimatedValue();
                target.setAlpha(v.getAnimatedFraction());
                target.requestLayout();
            }
        });
        a.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                target.getLayoutParams().height = ViewGroup.LayoutParams.WRAP_CONTENT;
                target.setAlpha(1f);
                target.requestLayout();
            }
        });
        a.start();
    }

    private void edgeSwipe(final FrameLayout root, final boolean left) {
        View edge = new View(this);
        edge.setBackgroundColor(0x00000000);
        edge.setOnTouchListener(new View.OnTouchListener() {
            float downX, downY;
            boolean moved;
            @Override public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = e.getRawX(); downY = e.getRawY(); moved = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        if (Math.abs(e.getRawX() - downX) > Ui.dp(MainActivity.this, 18)) moved = true;
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (!moved) openSide(left ? 1 : 2);
                        return true;
                    default:
                        return true;
                }
            }
        });
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                Ui.dp(this, 10), ViewGroup.LayoutParams.MATCH_PARENT,
                left ? Gravity.START : Gravity.END);
        root.addView(edge, lp);
    }

    private void rebuildLeftPanel() {
        if (leftSideLayer == null) return;
        int panelW = sidePanelWidthPx();
        if (leftSidePanel != null) leftSideLayer.removeView(leftSidePanel);
        leftSidePanel = sideBody(true, GlassStyle.on(this), panelW);
        leftSideLayer.addView(leftSidePanel, new FrameLayout.LayoutParams(
                panelW, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.START));
        leftSidePanel.setTranslationX(-panelW);
    }

    private void rebuildRightPanel() {
        if (rightSideLayer == null) return;
        int panelW = sidePanelWidthPx();
        if (rightSidePanel != null) rightSideLayer.removeView(rightSidePanel);
        rightSidePanel = sideBody(false, GlassStyle.on(this), panelW);
        rightSideLayer.addView(rightSidePanel, new FrameLayout.LayoutParams(
                panelW, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.END));
        rightSidePanel.setTranslationX(panelW);
    }

    private void openSide(int which) {
        closeSideNow();
        if (which == 1) rebuildLeftPanel();
        else if (which == 2) rebuildRightPanel();
        sideOpen = which;
        FrameLayout layer = which == 1 ? leftSideLayer : rightSideLayer;
        LinearLayout panel = which == 1 ? leftSidePanel : rightSidePanel;
        if (layer == null || panel == null) return;
        layer.setVisibility(View.VISIBLE);
        layer.setAlpha(0f);
        layer.animate().alpha(1f).setDuration(180).start();
        int w = sidePanelWidthPx();
        panel.setTranslationX(which == 1 ? -w : w);
        panel.animate().translationX(0f).setDuration(240).start();
        shiftContentFor(which);
    }

    private void closeSide() {
        if (sideOpen == 0) return;
        final int which = sideOpen;
        sideOpen = 0;
        FrameLayout layer = which == 1 ? leftSideLayer : rightSideLayer;
        LinearLayout panel = which == 1 ? leftSidePanel : rightSidePanel;
        if (layer == null || panel == null) return;
        panel.animate().translationX(which == 1 ? -panel.getWidth() : panel.getWidth())
                .setDuration(200).start();
        shiftContentFor(0);
        layer.animate().alpha(0f).setDuration(180).withEndAction(new Runnable() {
            @Override public void run() {
                if (sideOpen == 0) layer.setVisibility(View.GONE);
            }
        }).start();
    }

    private void closeSideNow() {
        sideOpen = 0;
        shiftContentFor(0);
        if (leftSideLayer != null) { leftSideLayer.setVisibility(View.GONE); leftSideLayer.setAlpha(1f); }
        if (rightSideLayer != null) { rightSideLayer.setVisibility(View.GONE); rightSideLayer.setAlpha(1f); }
    }

    private int glassNavWidthPx() {
        int screenDp = Math.round(getResources().getDisplayMetrics().widthPixels
                / getResources().getDisplayMetrics().density);
        return Ui.dp(this, Math.min(336, Math.max(280, screenDp - 24)));
    }

    /** 截图/测试用：手动生成一次真实页面层快照。 */
    void glassCaptureNow() {
        if (content != null) GlassPageCapture.captureNow(content);
    }

    /** 把系统栏底部高度让给底部导航条：三键导航与手势导航都按实际高度适配，导航条不被遮挡。 */
    public void applySystemBarInsets(int bottomPx) {
        applySystemBarInsets(bottomPx, 0, 0, 0);
    }

    public void applySystemBarInsets(int bottomPx, int leftPx, int rightPx) {
        applySystemBarInsets(bottomPx, leftPx, rightPx, 0);
    }

    /** 屏幕越小缝越窄、屏幕越大缝越宽，避免固定 8dp 在窄屏挤内容、在大屏又太贴边。 */
    int adaptiveEdgeGapPx() {
        int min = Math.min(getResources().getDisplayMetrics().widthPixels,
                getResources().getDisplayMetrics().heightPixels);
        return Math.max(Ui.dp(this, 4), Math.min(Ui.dp(this, 14), min / 60));
    }

    /**
     * 底部导航条让出底部高度；侧边导航栏让出所在那一侧的系统栏宽度，并整体加宽相应尺寸。
     * 同时把整个页面容器按系统栏安全区缩进，所有页面的标题、卡片、列表都不会被状态栏/挖孔压住。
     */
    public void applySystemBarInsets(int bottomPx, int leftPx, int rightPx, int topPx) {
        if (nav == null) return;
        int oldTop = SystemBars.top();
        int oldLeft = SystemBars.left();
        int oldRight = SystemBars.right();
        SystemBars.set(topPx, bottomPx, leftPx, rightPx);
        // 侧栏是独立页面，也要避开状态栏和底部导航条。
        if (leftSidePanel != null) {
            leftSidePanel.setPadding(Ui.dp(this, 18), Ui.dp(this, 18) + topPx,
                    Ui.dp(this, 16), Ui.dp(this, 8) + bottomPx);
        }
        if (rightSidePanel != null) {
            rightSidePanel.setPadding(Ui.dp(this, 18), Ui.dp(this, 18) + topPx,
                    Ui.dp(this, 16), Ui.dp(this, 8) + bottomPx);
        }
        if (content != null && (oldTop != SystemBars.top() || oldLeft != SystemBars.left()
                || oldRight != SystemBars.right()) && !safeAreaRebuildPending) {
            safeAreaRebuildPending = true;
            content.post(new Runnable() {
                @Override public void run() {
                    safeAreaRebuildPending = false;
                    if (!isFinishing()) renderPage();
                }
            });
        }
        int bottom = Math.max(0, bottomPx);
        if (cfg.rail) {
            int left = Math.max(0, leftPx);
            int right = Math.max(0, rightPx);
            if (navHost.getLayoutParams() instanceof LinearLayout.LayoutParams) {
                LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) navHost.getLayoutParams();
                lp.width = Ui.dp(this, cfg.railWidthDp()) + left + right;
                int gap = adaptiveEdgeGapPx();
                /* 侧栏边距 = 真实系统 inset + 随屏幕尺寸变化的缝，不再写死 8dp。 */
                lp.topMargin = Math.max(0, topPx) + gap;
                lp.leftMargin = 0;
                lp.rightMargin = 0;
                if (cfg.railRight) lp.rightMargin = right + gap;
                else lp.leftMargin = left + gap;
                navHost.setLayoutParams(lp);
            }
            nav.setPadding(left, nav.getPaddingTop(), right, bottom);
            return;
        }
        nav.setPadding(nav.getPaddingLeft(), nav.getPaddingTop(), nav.getPaddingRight(), bottom);
        ViewGroup.LayoutParams raw = navHost.getLayoutParams();
        if (raw instanceof LinearLayout.LayoutParams) {
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) raw;
            lp.height = Ui.dp(this, GlassStyle.on(this) ? 58 : 68) + bottom;
            navHost.setLayoutParams(lp);
        } else if (raw instanceof FrameLayout.LayoutParams) {
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) raw;
            lp.width = glassNavWidthPx();
            lp.height = Ui.dp(this, 58) + bottom;
            lp.bottomMargin = Ui.dp(this, 12);
            navHost.setLayoutParams(lp);
        }
        /* 量一次底栏顶边到屏幕底的距离：抽屉用它决定抬多高，不再写死 84dp 这类临界值。 */
        navHost.post(new Runnable() {
            @Override public void run() {
                try {
                    int[] loc = new int[2];
                    navHost.getLocationOnScreen(loc);
                    int h = getResources().getDisplayMetrics().heightPixels;
                    int inset = h - loc[1];
                    if (inset > 0) bottomBarInsetPx = inset;
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
            }
        });
    }

    /** 位置 → 栏目；-1 是「更多」。 */
    private int navTabAt(int pos) {
        if (pos < 0 || pos >= navPosTab.length) return -1;
        return navPosTab[pos];
    }

    /** 栏目 → 位置；不在当前底栏里时返回 -1。 */
    private int navPosOf(int tab) {
        for (int p = 0; p < navPosTab.length; p++) if (navPosTab[p] == tab) return p;
        return -1;
    }

    /**
     * 显示几项由设备自己决定：越窄的屏留得越少，其余收进「更多」；
     * 宽屏与侧边导航保持 7 项全展开。
     */
    private int[] planNavTabs() {
        if (cfg != null && cfg.rail) {
            return new int[]{Pages.TAB_HOME, Pages.TAB_APPS, Pages.TAB_AI, Pages.TAB_USERS,
                    Pages.TAB_FURRY, Pages.TAB_PLUGINS, Pages.TAB_SETTINGS, Pages.TAB_ME};
        }
        // 底部导航固定 7 项：栏目顺序不再随屏宽变成 5 项 + 「更多」，
        // 避免同一台手机转屏或改排版后某些栏目突然找不到入口。
        return new int[]{Pages.TAB_HOME, Pages.TAB_APPS, Pages.TAB_AI, Pages.TAB_USERS,
                Pages.TAB_FURRY, Pages.TAB_PLUGINS, Pages.TAB_SETTINGS, Pages.TAB_ME};
    }

    /** 窄屏收进「更多」的那几项：点开一张小表选页，不占底栏位置。 */
    private View navMoreItem() {
        LinearLayout item = cfg.rail ? Ui.row(this) : Ui.col(this);
        item.setGravity(Gravity.CENTER);
        TextView dots = Ui.tv(this, "⋯", GlassStyle.on(this) ? 20 : 23, p.textSub, true);
        dots.setGravity(Gravity.CENTER);
        item.addView(dots, new LinearLayout.LayoutParams(
                Ui.dp(this, 24), Ui.dp(this, 24)));
        TextView label = Ui.tv(this, L10n.tr(this, "更多", "更多", "More"),
                cfg.rail ? 11 : 10.5f, p.textSub, false);
        label.setGravity(Gravity.CENTER);
        label.setSingleLine(true);
        label.setMaxLines(1);
        label.setEllipsize(android.text.TextUtils.TruncateAt.END);
        item.setContentDescription(L10n.tr(this, "更多页面", "更多頁面", "More pages"));
        if (cfg.rail && !SpringStyle.on(this)) {
            label.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 6), 0);
            item.addView(label, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            item.setMinimumHeight(Ui.dp(this, GlassStyle.on(this) ? 44 : 56));
            item.setPadding(Ui.dp(this, 8), Ui.dp(this, GlassStyle.on(this) ? 6 : 12),
                    Ui.dp(this, 4), Ui.dp(this, GlassStyle.on(this) ? 6 : 12));
            item.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        } else {
            item.setPadding(0, Ui.dp(this, GlassStyle.on(this) ? 5 : 9), 0,
                    Ui.dp(this, GlassStyle.on(this) ? 5 : 7));
            item.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        }
        item.setClickable(true);
        item.setFocusable(true);
        Ui.glassPress(this, item);
        item.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showHiddenTabs(); }
        });
        return item;
    }

    private void showHiddenTabs() {
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, L10n.tr(this, "更多页面", "更多頁面", "More pages")));
        for (int tab = 0; tab < TAB_COUNT; tab++) {
            if (navPosOf(tab) >= 0) continue;
            final int target = tab;
            LinearLayout row = Sheet.row(this, p, getString(TAB_TITLES[tab]), null,
                    tab == current ? p.primary : p.text);
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { Sheet.dismissTop(MainActivity.this); setTab(target); }
            });
            body.addView(row);
        }
        LinearLayout close = Sheet.row(this, p, L10n.tr(this, "关闭", "關閉", "Close"), null, p.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Sheet.dismissTop(MainActivity.this); }
        });
        body.addView(close);
        Sheet.show(this, p, body);
    }

    /**
     * 小屏手机（竖屏 < 420dp）的底栏改成「一屏 5 格 + 左右滑动 + 首尾相接」，
     * 玻璃胶囊和侧边栏不动：那两套有自己的透镜与拖动逻辑。
     */
    private boolean navCarouselMode() {
        if (cfg == null || cfg.rail) return false;
        if (GlassStyle.on(this)) return false;
        return getResources().getDisplayMetrics().widthPixels < Ui.dp(this, 420);
    }

    private String[] tabTitles() {
        String[] out = new String[TAB_COUNT];
        for (int i = 0; i < TAB_COUNT; i++) out[i] = getString(TAB_TITLES[i]);
        return out;
    }

    private void refreshNav() {
        nav.removeAllViews();
        navPosTab = planNavTabs();
        for (int p = 0; p < TAB_COUNT; p++) {
            navItems[p] = null;
            navIcons[p] = null;
            navLabels[p] = null;
        }
        if (navCarousel != null) {
            updateNavSelection(false);
            return;
        }
        for (int p = 0; p < navPosTab.length; p++) {
            int tab = navPosTab[p];
            navItems[p] = tab < 0 ? navMoreItem() : navItem(tab, p);
            nav.addView(navItems[p]);
        }
        updateNavSelection(false);
        nav.post(new Runnable() {
            @Override public void run() { applyNavFit(); }
        });
        if (navGlow != null) navGlow.post(new Runnable() {
            @Override
            public void run() {
                moveNavGlow(false);
            }
        });
    }

    /**
     * 底栏自适应：按「每格实际拿到的宽度」决定图标大小与字号。
     * 320dp 这类小屏 8 格只有 38dp 左右，字号要压到 8sp 并允许省略；
     * 更窄（分屏、内屏折叠的一半）就直接只留图标，文字收进无障碍描述，避免出现一条竖线。
     * 平板/大屏反过来放大，并把整条底栏居中收到 720dp 内，不然 8 个图标散得太开。
     */
    private void applyNavFit() {
        if (cfg == null || cfg.rail || nav == null || navCarousel != null) return;
        int count = navPosTab == null ? TAB_COUNT : navPosTab.length;
        int w = nav.getWidth() - nav.getPaddingLeft() - nav.getPaddingRight();
        if (w <= 0 || count <= 0) return;

        /* 大屏收窄：内容宽度封顶 720dp，两侧留白，图标不会横跨整块平板 */
        int cap = Ui.dp(this, 720);
        if (w > cap + Ui.dp(this, 40)) {
            int pad = (nav.getWidth() - cap) / 2;
            if (Math.abs(nav.getPaddingLeft() - pad) > Ui.dp(this, 2)) {
                nav.setPadding(pad, nav.getPaddingTop(), pad, nav.getPaddingBottom());
                nav.post(new Runnable() {
                    @Override public void run() { applyNavFit(); }
                });
                return;
            }
            w = cap;
        }

        int per = w / count;
        int iconDp;
        float sp;
        if (per >= Ui.dp(this, 56)) { iconDp = 25; sp = 11.5f; }
        else if (per >= Ui.dp(this, 48)) { iconDp = 23; sp = 11f; }
        else if (per >= Ui.dp(this, 40)) { iconDp = 21; sp = 10f; }
        else if (per >= Ui.dp(this, 33)) { iconDp = 19; sp = 9f; }
        else { iconDp = 18; sp = 8f; }

        for (int pos = 0; pos < count; pos++) {
            ImageView iv = navIcons[pos];
            TextView label = navLabels[pos];
            if (iv != null) {
                ViewGroup.LayoutParams lp = iv.getLayoutParams();
                if (lp != null && (lp.width != Ui.dp(this, iconDp) || lp.height != Ui.dp(this, iconDp))) {
                    lp.width = Ui.dp(this, iconDp);
                    lp.height = Ui.dp(this, iconDp);
                    iv.setLayoutParams(lp);
                }
            }
            if (label == null) continue;
            /* 先用候选字号量一遍，放不下就逐档缩小，缩到 7.5sp 仍不行才只留图标 */
            float size = sp;
            int limit = per - Ui.dp(this, 5);
            while (size > 7.5f) {
                label.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, size);
                if (label.getPaint().measureText(label.getText().toString()) <= limit) break;
                size -= 0.5f;
            }
            label.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, size);
            boolean fits = label.getPaint().measureText(label.getText().toString()) <= limit;
            /* 文字只给「当前选中」的那一格显示：以前这里会把能量下的字全放出来，
               只要有页面触发一次全局重载（换风格、改字号、转屏），底栏就整条都冒出文字。 */
            boolean on = navTabAt(pos) == current;
            if (!fits || size <= 7.6f || !on || (SpringStyle.on(this) && cfg.rail)) {
                if (label.getVisibility() != View.GONE) label.setVisibility(View.GONE);
            } else if (label.getVisibility() != View.VISIBLE) {
                label.setVisibility(View.VISIBLE);
            }
        }
    }

    /** 底栏 8 项时每格只有 40 多 dp，图标和字都要缩一点，不然字被截、点到隔壁。 */
    private boolean navTight() {
        if (cfg == null || cfg.rail) return false;
        int w = getResources().getDisplayMetrics().widthPixels;
        int tabs = planNavTabs().length;
        return tabs >= 8 && w < Ui.dp(this, 400);
    }

    private View navItem(final int index, final int pos) {
        LinearLayout item = cfg.rail ? Ui.row(this) : Ui.col(this);
        item.setGravity(Gravity.CENTER);
        boolean tight = navTight();

        ImageView iv = new ImageView(this);
        iv.setContentDescription(getString(TAB_TITLES[index]));
        item.setContentDescription(getString(TAB_TITLES[index]));
        navIcons[pos] = iv;
        int iconDp = tight ? (GlassStyle.on(this) ? 19 : 21) : (GlassStyle.on(this) ? 22 : 24);
        item.addView(iv, new LinearLayout.LayoutParams(Ui.dp(this, iconDp), Ui.dp(this, iconDp)));

        TextView label = Ui.tv(this, getString(TAB_TITLES[index]),
                cfg.rail ? 11 : (tight ? 9f : 10.5f), p.textSub, false);
        label.setGravity(Gravity.CENTER);
        /* 单行：窄屏上宁可略微省略，也不能折成竖着的一列字 */
        label.setSingleLine(true);
        label.setMaxLines(1);
        label.setEllipsize(android.text.TextUtils.TruncateAt.END);
        navLabels[pos] = label;
        if (SpringStyle.on(this) && cfg.rail) {
            /* 侧栏只留图标，避免文字把 64dp 的宽度撑爆；底栏仍然显示文字。 */
            label.setVisibility(View.GONE);
            item.setPadding(Ui.dp(this, 5), Ui.dp(this, 9), Ui.dp(this, 5), Ui.dp(this, 9));
        }
        if (cfg.rail && !SpringStyle.on(this)) {
            label.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 6), 0);
            item.addView(label, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        } else {
            label.setPadding(0, Ui.dp(this, 3), 0, 0);
            item.addView(label, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        if (cfg.rail) {
            boolean glassRail = GlassStyle.on(this);
            item.setMinimumHeight(Ui.dp(this, glassRail ? 44 : 56));
            item.setPadding(Ui.dp(this, 8), Ui.dp(this, glassRail ? 6 : 12),
                    Ui.dp(this, 4), Ui.dp(this, glassRail ? 6 : 12));
            item.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        } else {
            /* 底栏一律等分：以前玻璃风格写死 40dp，8 项在 320dp 屏上直接溢出，
               最右边那项被裁成一条竖线。改成权重后每一格都拿 1/n，挤不动。 */
            item.setPadding(Ui.dp(this, 2), Ui.dp(this, GlassStyle.on(this) ? 5 : 9),
                    Ui.dp(this, 2), Ui.dp(this, GlassStyle.on(this) ? 5 : 7));
            item.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        }
        /* 导航项不带任何自己的底色：选中只靠底下那块会滑动的色块 + 图标文字变色，
           也避免按压时冒出很大一个圆形波纹盖住滑块 */
        item.setBackground(null);
        item.setClickable(true);
        item.setFocusable(true);
        if (GlassStyle.on(this) && !cfg.rail) installGlassNavDrag(item, index);
        else Ui.glassPress(this, item);
        item.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setTab(index);
            }
        });
        return item;
    }

    /** 长按/横向越过阈值时进入拖动：胶囊展开并跟手，图标按邻项缩放。 */
    private void beginNavDrag(View item, int index) {
        if (item == null || navGlow == null) return;
        navDragActive = true;
        navDragTarget = index;
        navDragItem = item;
        item.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS,
                HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING);
        navGlow.animate().cancel();
        /* 侧栏的选中胶囊必须跟导航项同宽同高，不能套用底栏的 48×44；
           否则一长按就缩成一颗圆球，既不像导航，也接不上下方的映射。 */
        int margin = cfg.rail ? Ui.dp(this, 3) : 0;
        int w = cfg.rail ? Math.max(1, item.getWidth() - margin * 2) : Ui.dp(this, 48);
        int h = cfg.rail ? Math.max(1, item.getHeight() - margin * 2) : Ui.dp(this, 44);
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) navGlow.getLayoutParams();
        if (lp.width != w || lp.height != h) {
            lp.width = w; lp.height = h; navGlow.setLayoutParams(lp);
        }
        navGlow.setAlpha(1f);
        navGlow.setPivotX(w / 2f);
        navGlow.setPivotY(h / 2f);
        if (cfg.rail) {
            navGlow.setTranslationX(item.getX() + margin);
            navGlow.setTranslationY(item.getY() + margin);
            navDragLastX = item.getY() + item.getHeight() / 2f;
        } else {
            navGlow.setTranslationX(item.getX());
            navGlow.setTranslationY(item.getY() + (item.getHeight() - h) / 2f);
            navDragLastX = item.getX() + item.getWidth() / 2f;
        }
        navDragAnchor = navDragLastX;
        if (content != null) GlassPageCapture.request(content);
        navGlow.setScaleX(1f);
        navGlow.setScaleY(1f);
        /* 选中胶囊要盖在图标上方，才有液态玻璃折射；图标由导航图标层提供，
           不会再出现只剩背景或图标被直接盖住的情况。 */
        navGlow.setTranslationZ(Ui.dp(this, 8));
        if (cfg.rail) {
            navGlow.animate().scaleX(1.02f).scaleY(1.08f)
                    .setDuration(160).setInterpolator(GlassAnim.spring()).start();
        } else {
            navGlow.animate().scaleX(1.08f).scaleY(1.02f)
                    .setDuration(160).setInterpolator(GlassAnim.spring()).start();
        }
        navDragLastT = 0f;
        navDragVelocity = 0f;
        tintNavDrag(index);
    }

    /** 长按底部导航：圆形透镜跟手左右拖动，松手落在最近项；短按仍按普通切换。 */
    private void installGlassNavDrag(final View item, final int index) {
        final int slop = ViewConfiguration.get(this).getScaledTouchSlop();
        final float[] down = new float[2];
        final boolean[] moved = new boolean[1];
        final Runnable[] longPress = new Runnable[1];
        longPress[0] = new Runnable() {
            @Override public void run() {
                if (!item.isAttachedToWindow()) return;
                beginNavDrag(item, index);
            }
        };
        item.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        down[0] = e.getRawX(); down[1] = e.getRawY();
                        moved[0] = false;
                        item.postDelayed(longPress[0], 300);
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        if (navDragActive) {
                            moveNavDrag(e.getRawX(), e.getRawY());
                        } else if (Math.abs(e.getRawX() - down[0]) > slop
                                || Math.abs(e.getRawY() - down[1]) > slop) {
                            moved[0] = true;
                            item.removeCallbacks(longPress[0]);
                            /* 横向先动：不必等长按，选中胶囊立刻跟手左右滑；
                               竖向先动仍然让给滚动/其它手势，不抢。 */
                            float primary = cfg.rail ? (e.getRawY() - down[1]) : (e.getRawX() - down[0]);
                            float cross = cfg.rail ? (e.getRawX() - down[0]) : (e.getRawY() - down[1]);
                            if (Math.abs(primary) > slop * 1.6f
                                    && Math.abs(primary) > Math.abs(cross) * 1.2f) {
                                longPress[0].run();
                                moveNavDrag(e.getRawX(), e.getRawY());
                            }
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                        item.removeCallbacks(longPress[0]);
                        if (navDragActive) {
                            finishNavDrag();
                        } else if (!moved[0]) {
                            setTab(index);
                        }
                        return true;
                    case MotionEvent.ACTION_CANCEL:
                        item.removeCallbacks(longPress[0]);
                        if (navDragActive) cancelNavDrag();
                        return true;
                    default:
                        return true;
                }
            }
        });
    }

    private int nearestNavIndex(float rawX, float rawY) {
        if (nav == null || navItems == null) return 0;
        int[] loc = new int[2];
        nav.getLocationOnScreen(loc);
        float x = cfg.rail ? rawY - loc[1] : rawX - loc[0];
        int best = 0;
        float bestD = Float.MAX_VALUE;
        for (int i = 0; i < navPosTab.length; i++) {
            View it = navItems[i];
            if (it == null || navTabAt(i) < 0) continue;
            float c = cfg.rail ? it.getY() + it.getHeight() / 2f : it.getX() + it.getWidth() / 2f;
            float d = Math.abs(c - x);
            if (d < bestD) { bestD = d; best = i; }
        }
        return best;
    }

    private void moveNavDrag(float rawX, float rawY) {
        if (navGlow == null || nav == null || navDragItem == null) return;
        int[] loc = new int[2];
        nav.getLocationOnScreen(loc);
        boolean rail = cfg.rail;
        float x = rail ? rawY - loc[1] : rawX - loc[0];
        /* 夹在第一项中心到最后一项中心之间：拖到两端时胶囊完整显示，
           而不是把中心夹到容器边缘、让半个胶囊被父容器裁掉。 */
        float minX = Float.MAX_VALUE, maxX = -Float.MAX_VALUE;
        for (int i = 0; i < navPosTab.length; i++) {
            View it = navItems[i];
            if (it == null || navTabAt(i) < 0) continue;
            if ((rail ? it.getHeight() : it.getWidth()) <= 0) continue;
            float c = rail ? it.getY() + it.getHeight() / 2f : it.getX() + it.getWidth() / 2f;
            if (c < minX) minX = c;
            if (c > maxX) maxX = c;
        }
        int size = Math.max(1, rail ? navGlow.getHeight() : navGlow.getWidth());
        if (minX <= maxX) x = Math.max(minX, Math.min(maxX, x));
        else x = Math.max(0f, Math.min(rail ? nav.getHeight() : nav.getWidth(), x));
        /* 液态玻璃的手感：拖动不是 1:1 跟手，离起点越远阻力越大，
           像在水里划，靠近两端要更用力；松手仍按最近一项吸附。 */
        /* 压缩只做「同向可达」的归一化：以起点到该方向端点的距离为标尺，
           t=±1 时映射结果正好是端点，所以拖到底一定能选到首/末项；
           中段导数大于 1 起步轻快，越靠近端点导数越小、越拖越黏。 */
        float loEdge = (minX <= maxX) ? minX : 0f;
        float hiEdge = (minX <= maxX) ? maxX : (rail ? nav.getHeight() : nav.getWidth());
        float over = x - navDragAnchor;
        float reach = over >= 0f ? (hiEdge - navDragAnchor) : (navDragAnchor - loEdge);
        if (reach > 1f) {
            float t = Math.max(-1f, Math.min(1f, over / reach));
            final float k = 1.8f;
            x = navDragAnchor + reach * (float) (Math.tanh(k * t) / Math.tanh(k));
        }
        if (rail) {
            navGlow.setTranslationY(x - size / 2f);
        } else {
            navGlow.setTranslationX(x - size / 2f);
        }
        navGlow.invalidate();
        GlassPageCapture.request(navGlow);
        long now = android.os.SystemClock.uptimeMillis();
        if (navDragLastT > 0f) {
            float v = (x - navDragLastX) / Math.max(1f, now - navDragLastT);
            navDragVelocity = navDragVelocity * 0.7f + v * 0.3f;
        }
        navDragLastX = x;
        navDragLastT = now;
        float vx = Math.min(0.24f, Math.abs(navDragVelocity) * 0.055f);
        if (rail) {
            /* 侧栏只沿纵向拉伸胶囊，横向略微收窄，不再出现圆球。 */
            navGlow.setScaleX(1f - vx * 0.55f);
            navGlow.setScaleY(1.04f + vx);
        } else {
            navGlow.setScaleX(1.04f + vx);
            navGlow.setScaleY(1f - vx * 0.55f);
        }
        int best = 0;
        float bestD = Float.MAX_VALUE;
        for (int i = 0; i < navPosTab.length; i++) {
            View it = navItems[i];
            if (it == null || navTabAt(i) < 0) continue;
            float c = rail ? it.getY() + it.getHeight() / 2f : it.getX() + it.getWidth() / 2f;
            float d = Math.abs(c - x);
            if (d < bestD) { bestD = d; best = i; }
        }
        navDragTarget = navTabAt(best);
        tintNavDrag(best);
        /* 拖动时胶囊每一帧都重新采样；页面层没变也要让玻璃自己重绘，
           否则滑动中的胶囊会停在旧偏移，看起来像没渲染底图。 */
        if (content != null) GlassPageCapture.request(content);
        if (navGlow != null) navGlow.postInvalidateOnAnimation();
        if (navHost != null) navHost.postInvalidateOnAnimation();
    }

    private int navTintLast = -1;

    private void tintNavDrag(int target) {
        boolean changed = navTintLast != target;
        navTintLast = target;
        int targetPos = navPosOf(target);
        for (int i = 0; i < navPosTab.length; i++) {
            int tab = navTabAt(i);
            if (tab < 0 || navIcons[i] == null) continue;
            navIcons[i].setImageResource(tab == target ? NAV_ICON_ON[tab] : NAV_ICON[tab]);
            navIcons[i].setColorFilter(tab == target ? p.primary : p.textSub);
            float scale = tab == target ? 1.16f
                    : (Math.abs(i - targetPos) == 1 ? 1.05f : 0.94f);
            navIcons[i].animate().scaleX(scale).scaleY(scale)
                    .setDuration(170).setInterpolator(GlassAnim.spring()).start();
        }
        if (changed) GlassPageCapture.requestNav();
    }

    private void finishNavDrag() {
        navDragActive = false;
        int target = navDragTarget;
        navDragVelocity = 0f;
        navDragLastT = 0f;
        if (navGlow != null) {
            navGlow.setTranslationZ(0f);
            navGlow.setScaleX(1f);
            navGlow.setScaleY(1f);
        }
        navDragItem = null;
        if (target != current) setTab(target);
        else updateNavSelection(true);
    }

    private void cancelNavDrag() {
        navDragActive = false;
        navDragItem = null;
        if (navGlow != null) {
            navGlow.setTranslationZ(0f);
            navGlow.setScaleX(1f);
            navGlow.setScaleY(1f);
        }
        updateNavSelection(false);
    }

    /** 只更新选中项的外观，不再重建整条导航，色块才有东西可以「滑」。 */
    private void updateNavSelection(boolean animate) {
        if (navCarousel != null) {
            navCarousel.setSelected(current, animate);
            navTintLast = current;
            com.clearblue.furrygamehub.ui.GlassPageCapture.requestNav();
            return;
        }
        final boolean springNav = SpringStyle.on(this);
        for (int i = 0; i < navPosTab.length; i++) {
            int tab = navTabAt(i);
            if (tab < 0 || navIcons[i] == null || navLabels[i] == null) continue;
            boolean on = tab == current;
            navIcons[i].setImageResource(on ? NAV_ICON_ON[tab] : NAV_ICON[tab]);
            navIcons[i].animate().cancel();
            float iconScale = on ? 1.08f : 1f;
            navIcons[i].setScaleX(iconScale);
            navIcons[i].setScaleY(iconScale);
            if (GlassStyle.on(this)) navIcons[i].setColorFilter(on ? p.primary : p.textSub);
            navLabels[i].setTextColor(on ? p.primary : p.textSub);
            /* 新春下底部导航的文字也要宋体，别在这里被 DEFAULT 拉回无衬线。 */
            navLabels[i].setTypeface(springNav ? com.clearblue.furrygamehub.ui.SpringStyle.typeface(this, on)
                            : android.graphics.Typeface.DEFAULT,
                    on ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
            if (GlassStyle.on(this)) navLabels[i].setVisibility(View.GONE);
            else if (SpringStyle.on(this) && cfg.rail) navLabels[i].setVisibility(View.GONE);
            else if (!cfg.rail) navLabels[i].setVisibility(on ? View.VISIBLE : View.GONE);
        }
        navTintLast = current;
        GlassPageCapture.requestNav();
        moveNavGlow(animate);
    }

    /**
     * 底下那块浅色底跟着选中项走：用户点哪一项，就按功能一览那一套（略过头再收住）滑过去。
     */
    private void moveNavGlow(boolean animate) {
        if (navCarousel != null) return;
        int navPos = navPosOf(current);
        if (navGlow == null || navPos < 0 || navItems[navPos] == null) return;
        final View item = navItems[navPos];
        if (item.getWidth() <= 0 || item.getHeight() <= 0) {
            /* 导航项还没量出宽度：等它布局好再来定位一次，别把色块留在 0 尺寸上 */
            navGlow.setAlpha(0f);
            if (!navRepositionDone) {
                navRepositionDone = true;
                nav.post(new Runnable() {
                    @Override
                    public void run() {
                        navRepositionDone = false;
                        moveNavGlow(false);
                    }
                });
                nav.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        moveNavGlow(false);
                    }
                }, 120);
            }
            return;
        }

        final boolean glassNav = GlassStyle.on(this) && !cfg.rail;
        final float w = glassNav ? Ui.dp(this, 48) : Math.max(1, item.getWidth() - Ui.dp(this, 6));
        final float h = glassNav ? Ui.dp(this, 44) : Math.max(1, item.getHeight() - Ui.dp(this, 6));
        final float left = glassNav ? item.getX() : item.getX() + Ui.dp(this, 3);
        final float top = glassNav ? item.getY() + (item.getHeight() - h) / 2f : item.getY() + Ui.dp(this, 3);

        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) navGlow.getLayoutParams();
        if (lp.width != (int) w || lp.height != (int) h) {
            lp.width = (int) w;
            lp.height = (int) h;
            navGlow.setLayoutParams(lp);
        }
        navGlow.setAlpha(1f);
        navGlow.setPivotX(w / 2f);
        navGlow.setPivotY(h / 2f);

        float factor = LocaleHelper.animFactor(this);
        if (!animate || factor <= 0f) {
            navGlow.setTranslationX(left);
            navGlow.setTranslationY(top);
            navGlow.setScaleX(1f);
            navGlow.setScaleY(1f);
            return;
        }

        /* 先把还在跑的旧动画停住，再从它的真实停点起跑：
           快速连点时胶囊从中间当前位置直接滑向新的一项，不会先弹回上一项再走。 */
        if (navAnim != null) {
            ValueAnimator old = navAnim;
            navAnim = null;          /* 先摘引用：cancel 会走一次 onAnimationEnd，不能让它把位置钉到旧目标 */
            old.cancel();
        }
        final float fromX = navGlow.getTranslationX();
        final float fromY = navGlow.getTranslationY();
        final float dx = left - fromX;
        final float dy = top - fromY;
        if (Math.abs(dx) < 1f && Math.abs(dy) < 1f) {
            navGlow.setTranslationX(left);
            navGlow.setTranslationY(top);
            navGlow.setScaleX(1f);
            navGlow.setScaleY(1f);
            return;
        }
        final ValueAnimator anim = ValueAnimator.ofFloat(0f, 1f);
        navAnim = anim;
        anim.setDuration((long) ((GlassStyle.on(this) ? 430 : 300) * factor));
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator v) {
                float t = (float) v.getAnimatedValue();
                // 先快后慢：起步就冲出去，尾巴慢慢收住，不再是慢-快-慢那种顿一下
                float e = 1f - (float) Math.pow(1f - t, 3.2f);
                e = e + 0.06f * (float) Math.sin(Math.PI * t);
                if (GlassStyle.on(MainActivity.this)) e = GlassAnim.spring().getInterpolation(t);
                navGlow.setTranslationX(fromX + dx * e);
                navGlow.setTranslationY(fromY + dy * e);
                float squash = (float) Math.sin(Math.PI * t);
                if (GlassStyle.on(MainActivity.this)) {
                    navGlow.setScaleX(1f + 0.10f * squash);
                    navGlow.setScaleY(1f - 0.07f * squash);
                } else {
                    navGlow.setScaleX(1f + 0.06f * squash);
                    navGlow.setScaleY(1f - 0.07f * squash);
                }
            }
        });
        anim.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator v) {
                if (navAnim != anim) return;   /* 被新的一次点击接管了：停在当前位置，由新动画接手 */
                navAnim = null;
                navGlow.setTranslationX(left);
                navGlow.setTranslationY(top);
                navGlow.setScaleX(1f);
                navGlow.setScaleY(1f);
            }
        });
        anim.start();
    }

    /** 把当前底栏记下来：界面要重建之前先调一下，重建后还停在这一栏。 */
    public void rememberTab() {
        try {
            getSharedPreferences("fgh_state", MODE_PRIVATE).edit().putInt("last_tab", current).apply();
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
    }

    private void setTab(int index) {
        if (index < 0 || index >= TAB_COUNT) return;
        if (index == current) {
            /* 正在翻页或已经在目标页：不要再重建一次，否则会闪一下、把轨道清掉。
               但选中态一定要重新对一遍——界面重建后可能出现「页面已经是这一栏、
               底栏还亮着主页」，这时候点一下就该把底栏纠正过来。 */
            updateNavSelection(false);
            if (pageAnim == null) renderPage();
            return;
        }
        int from = current;
        /* 离开之前先把这一页滚到哪儿记下来（列表不用抢滚动监听，也就不会顶掉逐行渐入） */
        if (content != null && content.getChildCount() > 0) {
            PageMemory.capture(from, content.getChildAt(content.getChildCount() - 1));
        }
        current = index;
        markWhereAndWatch();
        getSharedPreferences("fgh_state", MODE_PRIVATE).edit().putInt("last_tab", index).apply();
        updateNavSelection(true);
        /* 进「我的」时如果还没注册，直接把注册表摆出来（一次启动只提一次） */
        if (index == Pages.TAB_ME && !com.clearblue.furrygamehub.page.RegSheet.asked(this)
                && !com.clearblue.furrygamehub.data.Account.registered(this)) {
            regAsked = true;
            com.clearblue.furrygamehub.page.RegSheet.markAsked(this);
            content.postDelayed(new Runnable() {
                @Override public void run() {
                    try {
                        com.clearblue.furrygamehub.page.RegSheet.open(MainActivity.this, p);
                    } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
                }
            }, 260);
        }
        pageTurn(from, index);
    }

    /**
     * 翻页：从原来那一页开始，按导航顺序把中间经过的每一页都摆出来，
     * 整体像一叠纸一样横着推过去——旧页向左滑出、中间那些依次掠过、目标页最后落进来。
     */
    private FrameLayout pageTrack;
    private final java.util.HashMap<Integer, FrameLayout> trackPages =
            new java.util.HashMap<Integer, FrameLayout>();
    private Animator pageAnim;
    private FrameLayout landedHolder;
    private int trackBase;
    private int trackAvail;
    private int trackInset;
    private int trackPageW;
    private int nToOfTrack;
    private boolean firstPageBuilt = false;

    /**
     * 翻页：从原来那一页开始，按导航顺序把中间经过的每一页都摆出来，
     * 整体像一叠纸一样横着推过去。中途又点了别的项时不重来——
     * 轨道留在原处，只把终点改到新目标，让动画从当前位置继续（所以连点不会回弹、不会瞬跳）。
     */
    private void pageTurn(final int from, final int to) {
        float factor = LocaleHelper.animFactor(this);
        final int avail = contentAvail();
        if (avail <= 0 || factor <= 0f) {
            renderPage();
            return;
        }
        /* 动画一律按底栏“位置”算：后加的「用户」栏编号是 7、却排在第三位，
           按编号算距离会被当成跨了七页，动画退化成原地平移。 */
        int pf0 = navPosOf(from), pt0 = navPosOf(to);
        final int pf = pf0 < 0 ? from : pf0, pt = pt0 < 0 ? to : pt0;
        if (GlassStyle.on(this)) {
            glassPageTurn(from, to, pf, pt, factor);
            return;
        }
        if (SpringStyle.on(this)) {
            springPageTurn(from, to, pf, pt, factor);
            return;
        }
        if (LocaleHelper.mintSlide(this) && Math.abs(pt - pf) >= 3) {
            /* 薄荷风格：三格以上不铺中间页，直接旧页出去、新页从另一侧进来，中途不会露出空白 */
            mintTurn(from, to, pf, pt, factor);
            return;
        }
        /* 跨多个栏目时不再把中间每一页都完整 build 出来：首页到关于页会一次性构造 7 个页面，
           应用列表、插件列表全在 UI 线程上量算，低端机很容易 ANR。这里只让旧页与目标页
           做一次横向交接，视觉上仍是左右切换，但不再为中间页付构造成本。 */
        final int pw = Math.max(1, Math.min(pageWidth(), avail));
        final int inset = (avail - pw) / 2;

        /* 目标页先落位（先藏着），翻页期间由上层那条轨道盖住 */
        if (landedHolder != null) content.removeView(landedHolder);
        FrameLayout landed = buildHolder(to);
        landedHolder = landed;
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        content.addView(landed, lp);
        fitPageWidth(landed);
        landed.setVisibility(View.INVISIBLE);

        boolean resuming = pageTrack != null && pageTrack.getParent() == content;
        if (!resuming) {
            /* 开一条新轨道前先把上一页的静态内容撤掉（只留刚摆好的目标页与轨道，否则会两层叠着） */
            for (int i = content.getChildCount() - 1; i >= 0; i--) {
                View c = content.getChildAt(i);
                if (c != landed && c != pageTrack) content.removeView(c);
            }
            if (pageTrack != null) content.removeView(pageTrack);
            pageTrack = new FrameLayout(this);
            pageTrack.setClipChildren(false);
            trackPages.clear();
            trackBase = pf;
            trackAvail = avail;
            trackInset = inset;
            trackPageW = pw;
            content.setClipChildren(false);
            content.addView(pageTrack, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }

        /* 把起点到目标之间的每一页都摆出来（双向都可能） */
        int nTo = pt - trackBase;
        nToOfTrack = nTo;
        ensureTrackPages(Math.min(0, nTo), Math.max(0, nTo));

        final float txFrom = pageTrack.getTranslationX();
        final float txTo = -nTo * (float) trackAvail;
        if (pageAnim != null) {
            Animator old = pageAnim;
            pageAnim = null;         /* 同上：先摘引用再 cancel，免得旧动画的结束回调把轨道清掉 */
            old.cancel();
        }
        if (Math.abs(txTo - txFrom) < 1f) {
            finishTurn();
            return;
        }

        final int dist = Math.max(1, Math.round(Math.abs(txTo - txFrom) / trackAvail));
        final ValueAnimator anim = ValueAnimator.ofFloat(0f, 1f);
        pageAnim = anim;
        // 先快后慢：起步立刻推出去，尾巴减速收住，不再慢-快-慢顿一下
        anim.setDuration((long) ((520 + 180 * dist) * factor));
        anim.setInterpolator(Fx.ease(this));
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator v) {
                pageTrack.setTranslationX(txFrom + (txTo - txFrom) * (float) v.getAnimatedValue());
            }
        });
        anim.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator v) {
                if (pageAnim != anim) return;   /* 又被新的一次点击接管：由新动画继续 */
                pageAnim = null;
                finishTurn();
            }
        });
        anim.start();
    }

    /**
     * 液态玻璃翻页：背景照片与流光始终留在 root，不参与动画；只让页面内容做
     * 34dp 的横向让位 + 轻微缩放淡入淡出，用 iOS 的阻尼弹簧收住。
     */
    /** 液态玻璃翻页：保留原来的横向让位 + 弹簧收束。 */
    private void glassPageTurn(final int from, final int to, final int pf, final int pt, final float factor) {
        if (content == null) { renderPage(); return; }
        FrameLayout oldFound = landedHolder;
        if (oldFound == null && content.getChildCount() > 0) {
            View last = content.getChildAt(content.getChildCount() - 1);
            if (last instanceof FrameLayout) oldFound = (FrameLayout) last;
        }
        final FrameLayout old = oldFound;
        if (pageAnim != null) { Animator a = pageAnim; pageAnim = null; a.cancel(); }
        for (int i = content.getChildCount() - 1; i >= 0; i--) {
            View c = content.getChildAt(i);
            if (c != old) content.removeView(c);
        }
        final FrameLayout next = buildHolder(to);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        content.addView(next, lp);
        fitPageWidth(next);
        float dir = pt >= pf ? 1f : -1f;
        final float span = Ui.dp(this, 34);
        next.setAlpha(0f); next.setTranslationX(dir * span);
        if (old != null) old.setAlpha(1f);
        final AnimatorSet set = new AnimatorSet();
        Animator a1 = ValueAnimator.ofFloat(0f, 1f); a1.setDuration((long) (360 * factor));
        ((ValueAnimator) a1).addUpdateListener(v -> {
            float t = (float) v.getAnimatedValue();
            next.setAlpha(t); next.setTranslationX(dir * span * (1f - t));
            if (old != null) old.setAlpha(1f - 0.62f * t);
        });
        set.playTogether(a1);
        pageAnim = set;
        set.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator v) {
                if (pageAnim != set) return;
                pageAnim = null;
                for (int i = content.getChildCount() - 1; i >= 0; i--) {
                    View c = content.getChildAt(i);
                    if (c != next) content.removeView(c);
                }
                next.setAlpha(1f); next.setTranslationX(0f);
            }
        });
        set.start();
    }

    /**
     * 薄荷风格的栏目切换：一格、两格直接整页左右横移（旧页整页滑出、新页整页滑进来），
     * 三格及以上换成「环出环入」——旧页从行进方向那一侧出去，新页从相反方向进来，
     * 像环一样绕过去，中途始终有一整页在画面上，不会刷过去看到一片空白。
     * 想回到原来那条轨道（跨多栏时中间页只画占位卡），可在设置里把「栏目左右横移」关掉。
     */
    private void mintTurn(final int from, final int to, final int pf, final int pt, final float factor) {
        /* 上一次可能停在轨道模式：先把轨道摘掉，免得它盖在上面 */
        pageTrack = null;
        trackPages.clear();
        FrameLayout oldFound = landedHolder;
        if (oldFound == null && content.getChildCount() > 0) {
            View last = content.getChildAt(content.getChildCount() - 1);
            if (last instanceof FrameLayout) oldFound = (FrameLayout) last;
        }
        final FrameLayout old = oldFound;
        if (pageAnim != null) {
            Animator a = pageAnim;
            pageAnim = null;
            a.cancel();
        }
        if (old != null) {
            old.animate().cancel();
            old.setAlpha(1f);
            old.setTranslationX(0f);
            old.setTranslationY(0f);
            old.setScaleX(1f);
            old.setScaleY(1f);
            old.setRotation(0f);
        }
        for (int i = content.getChildCount() - 1; i >= 0; i--) {
            View c = content.getChildAt(i);
            if (c != old) content.removeView(c);
        }
        final FrameLayout next = buildHolder(to);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        content.addView(next, lp);
        fitPageWidth(next);
        landedHolder = next;

        final int w = Math.max(1, content.getWidth() > 0 ? content.getWidth() : fallbackContentWidth());
        final int dist = Math.abs(pt - pf);
        final float dir = pt >= pf ? 1f : -1f;
        /* 一格两格：普通的整页左右横移；三格以上：环出环入（旧页和新页从相反两侧走） */
        final boolean wrap = dist >= 3;
        final float oldOut = wrap ? dir : -dir;
        final float nextIn = wrap ? -dir : dir;

        next.setAlpha(1f);
        next.setTranslationY(0f);
        next.setScaleX(1f);
        next.setScaleY(1f);
        next.setRotation(0f);
        next.setTranslationX(nextIn * w);
        if (old != null) old.setTranslationX(0f);
        content.setClipChildren(true);

        final long duration = (long) ((430 + 70 * Math.min(dist, 4)) * Math.max(0.5f, factor));
        final ValueAnimator anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(duration);
        anim.setInterpolator(Fx.ease(this));
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator v) {
                float t = Math.max(0f, Math.min(1f, (float) v.getAnimatedValue()));
                next.setTranslationX(nextIn * w * (1f - t));
                if (old != null) old.setTranslationX(oldOut * w * t);
            }
        });
        pageAnim = anim;
        anim.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator v) {
                if (pageAnim != anim) return;
                pageAnim = null;
                if (old != null && old.getParent() == content) content.removeView(old);
                next.setTranslationX(0f);
                next.setTranslationY(0f);
                next.setAlpha(1f);
                next.setScaleX(1f);
                next.setScaleY(1f);
                next.setRotation(0f);
                CardBoard board = (CardBoard) findIn(next, CardBoard.class);
                if (board != null) board.syncToMemory();
            }
        });
        anim.start();
    }

    private void springPageTurn(final int from, final int to, final int pf, final int pt, final float factor) {
        if (content == null) { renderPage(); return; }
        SpringStyle.setPageTurnRunning(true);
        FrameLayout oldFound = landedHolder;
        if (oldFound == null && content.getChildCount() > 0) {
            View last = content.getChildAt(content.getChildCount() - 1);
            if (last instanceof FrameLayout) oldFound = (FrameLayout) last;
        }
        final FrameLayout old = oldFound;
        if (pageAnim != null) {
            Animator a = pageAnim;
            pageAnim = null;
            a.cancel();
        }
        if (old != null) {
            old.animate().cancel();
            old.setAlpha(1f);
            old.setScaleX(1f);
            old.setScaleY(1f);
            old.setTranslationX(0f);
            old.setTranslationY(0f);
            old.setRotation(0f);
            old.setPivotX(old.getWidth() > 0 ? old.getWidth() * 0.5f : content.getWidth() * 0.5f);
            old.setPivotY(old.getHeight() > 0 ? old.getHeight() * 0.5f : content.getHeight() * 0.5f);
        }
        for (int i = content.getChildCount() - 1; i >= 0; i--) {
            View c = content.getChildAt(i);
            if (c != old) content.removeView(c);
        }

        final FrameLayout next = buildHolder(to);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        content.addView(next, lp);
        fitPageWidth(next);
        final int w = content.getWidth() > 0 ? content.getWidth() : fallbackContentWidth();
        final int h = content.getHeight() > 0 ? content.getHeight()
                : getResources().getDisplayMetrics().heightPixels;
        final String motion = SpringStyle.motion(this);
        final float dir = pt >= pf ? 1f : -1f;
        final float cx = w * 0.5f, cy = h * 0.5f;
        next.setAlpha(1f);
        next.setTranslationX(0f);
        next.setTranslationY(0f);
        next.setScaleX(1f);
        next.setScaleY(1f);
        next.setRotation(0f);
        next.setPivotX(cx);
        next.setPivotY(cy);
        next.setClipBounds(null);
        if (old != null) {
            old.setAlpha(1f);
            old.setTranslationX(0f);
            old.setTranslationY(0f);
            old.setScaleX(1f);
            old.setScaleY(1f);
            old.setRotation(0f);
            old.setPivotX(cx);
            old.setPivotY(cy);
        }

        final android.graphics.Rect clip = new android.graphics.Rect();
        final boolean rippleClip = SpringStyle.MOTION_RIPPLE.equals(motion);
        final float[] rippleRadius = new float[]{0f};
        if (rippleClip) {
            next.setOutlineProvider(new android.view.ViewOutlineProvider() {
                @Override public void getOutline(View v, android.graphics.Outline o) {
                    float r = Math.max(0.5f, rippleRadius[0]);
                    o.setOval((int) (cx - r * 1.08f), (int) (cy - r * 0.82f),
                            (int) (cx + r * 1.08f), (int) (cy + r * 0.82f));
                }
            });
            next.setClipToOutline(true);
        }

        if (SpringStyle.MOTION_SCROLL.equals(motion)) {
            clip.set(0, 0, w, 0); next.setClipBounds(clip);
        } else if (SpringStyle.MOTION_LANTERN.equals(motion)) {
            clip.set((int) cx, 0, (int) cx, h); next.setClipBounds(clip);
        } else if (SpringStyle.MOTION_CLOUD.equals(motion)) {
            clip.set(w, 0, w, h); next.setClipBounds(clip);
        } else if (SpringStyle.MOTION_INK.equals(motion)) {
            next.setAlpha(0f); next.setScaleX(1.03f); next.setScaleY(1.03f);
        } else if (SpringStyle.MOTION_BAMBOO.equals(motion)) {
            next.setScaleY(0.97f); next.setPivotY(h);
        } else if (SpringStyle.MOTION_FAN.equals(motion)) {
            /* 新页从一侧底角展开，旧页必须从相反底角折回去，不能绕页面中心转。 */
            next.setPivotX(dir > 0 ? 0f : w); next.setPivotY(h);
            next.setRotation(dir * 14f); next.setAlpha(0.35f);
            if (old != null) { old.setPivotX(dir > 0 ? w : 0f); old.setPivotY(h); }
        } else if (SpringStyle.MOTION_SEAL.equals(motion)) {
            next.setScaleX(1.36f); next.setScaleY(1.36f); next.setAlpha(0.14f);
        } else if (SpringStyle.MOTION_RIPPLE.equals(motion)) {
            next.setScaleX(1.04f); next.setScaleY(1.04f);
        } else if (SpringStyle.MOTION_SMOKE.equals(motion)) {
            next.setAlpha(0.08f); next.setTranslationY(-h * 0.05f);
        } else if (SpringStyle.MOTION_STAR.equals(motion)) {
            next.setAlpha(0f);
        } else if (SpringStyle.MOTION_PETAL.equals(motion)) {
            next.setAlpha(0.18f); next.setTranslationY(-h * 0.16f);
            next.setRotation(dir * 4f); next.setPivotX(cx); next.setPivotY(0f);
        }
        landedHolder = next;

        final SpringStyle.TurnOverlay veil = new SpringStyle.TurnOverlay(this, motion, dir);
        content.addView(veil, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        content.setClipChildren(true);

        long dur = 520;
        if (SpringStyle.MOTION_LANTERN.equals(motion)) dur = 560;
        else if (SpringStyle.MOTION_CLOUD.equals(motion)) dur = 500;
        else if (SpringStyle.MOTION_INK.equals(motion)) dur = 580;
        else if (SpringStyle.MOTION_BAMBOO.equals(motion)) dur = 620;
        else if (SpringStyle.MOTION_FAN.equals(motion)) dur = 540;
        else if (SpringStyle.MOTION_SEAL.equals(motion)) dur = 460;
        else if (SpringStyle.MOTION_RIPPLE.equals(motion)) dur = 760;
        else if (SpringStyle.MOTION_SMOKE.equals(motion)) dur = 600;
        else if (SpringStyle.MOTION_STAR.equals(motion)) dur = 480;
        else if (SpringStyle.MOTION_PETAL.equals(motion)) dur = 660;
        else if (SpringStyle.MOTION_GATE.equals(motion)) dur = 560;
        final long duration = (long) (dur * Math.max(0.5f, factor));

        final ValueAnimator veilAnim = ValueAnimator.ofFloat(0f, 1f);
        veilAnim.setDuration(duration);
        veilAnim.setInterpolator(SpringStyle.MOTION_FAN.equals(motion)
                ? new android.view.animation.AccelerateDecelerateInterpolator()
                : new android.view.animation.DecelerateInterpolator(1.4f));
        veilAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator v) {
                veil.setProgress((float) v.getAnimatedValue());
            }
        });

        final ValueAnimator contentAnim = ValueAnimator.ofFloat(0f, 1f);
        contentAnim.setDuration(duration);
        contentAnim.setInterpolator(SpringStyle.MOTION_SEAL.equals(motion)
                ? new android.view.animation.OvershootInterpolator(1.15f)
                : SpringStyle.MOTION_PETAL.equals(motion)
                ? new android.view.animation.BounceInterpolator()
                : new android.view.animation.DecelerateInterpolator(1.5f));
        contentAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator v) {
                float t = Math.max(0f, Math.min(1f, (float) v.getAnimatedValue()));
                if (SpringStyle.MOTION_SCROLL.equals(motion)) {
                    clip.set(0, 0, w, (int) (h * t));
                    next.setClipBounds(clip);
                    next.setAlpha(1f);
                    if (old != null) old.setTranslationY(-h * 0.12f * t);
                } else if (SpringStyle.MOTION_LANTERN.equals(motion)) {
                    int half = (int) (w * 0.5f * t);
                    clip.set((int) cx - half, 0, (int) cx + half, h);
                    next.setClipBounds(clip);
                    next.setAlpha(1f);
                    if (old != null) old.setAlpha(1f - 0.9f * t);
                } else if (SpringStyle.MOTION_CLOUD.equals(motion)) {
                    clip.set((int) (w * (1f - t)), 0, w, h);
                    next.setClipBounds(clip);
                    next.setAlpha(1f);
                    if (old != null) old.setAlpha(1f - 0.5f * t);
                } else if (SpringStyle.MOTION_INK.equals(motion)) {
                    next.setAlpha(t);
                    float s = 1.03f - 0.03f * t;
                    next.setScaleX(s); next.setScaleY(s);
                    if (old != null) old.setAlpha(1f - 0.92f * t);
                } else if (SpringStyle.MOTION_BAMBOO.equals(motion)) {
                    next.setScaleY(0.97f + 0.03f * t);
                    next.setAlpha(1f);
                    if (old != null) old.setAlpha(1f - t);
                } else if (SpringStyle.MOTION_FAN.equals(motion)) {
                    next.setRotation(dir * 14f * (1f - t));
                    next.setAlpha(0.35f + 0.65f * t);
                    if (old != null) {
                        /* 旧页沿自己那条底边向外折，方向和新页相反 */
                        old.setRotation(dir * 9f * t);
                        old.setAlpha(1f - 0.78f * t);
                    }
                } else if (SpringStyle.MOTION_SEAL.equals(motion)) {
                    float s = 1.36f - 0.36f * t;
                    next.setScaleX(s); next.setScaleY(s);
                    next.setAlpha(0.14f + 0.86f * Math.min(1f, t * 1.6f));
                    if (old != null) {
                        old.setScaleX(1f - 0.12f * t); old.setScaleY(1f - 0.12f * t);
                        old.setAlpha(1f - 0.9f * t);
                    }
                } else if (SpringStyle.MOTION_RIPPLE.equals(motion)) {
                    rippleRadius[0] = (float) Math.hypot(w, h) * 0.58f * t;
                    next.invalidateOutline();
                    next.setScaleX(1.055f - 0.055f * t);
                    next.setScaleY(1.02f - 0.02f * t);
                    next.setTranslationY((float) Math.sin(t * Math.PI * 3.4) * h * 0.006f * (1f - t));
                    next.setAlpha(1f);
                    if (old != null) old.setAlpha(1f - 0.85f * t);
                } else if (SpringStyle.MOTION_SMOKE.equals(motion)) {
                    next.setAlpha(t);
                    next.setTranslationY(-h * 0.05f * (1f - t));
                    if (old != null) old.setAlpha(1f - t);
                } else if (SpringStyle.MOTION_STAR.equals(motion)) {
                    next.setAlpha(t);
                    if (old != null) old.setAlpha(1f - t);
                } else if (SpringStyle.MOTION_PETAL.equals(motion)) {
                    next.setAlpha(0.18f + 0.82f * t);
                    next.setTranslationY(-h * 0.16f * (1f - t));
                    next.setRotation(dir * 4f * (1f - t));
                    if (old != null) {
                        old.setTranslationY(h * 0.08f * t);
                        old.setAlpha(1f - 0.9f * t);
                    }
                } else if (SpringStyle.MOTION_GATE.equals(motion)) {
                    next.setAlpha(1f);
                    if (old != null) old.setAlpha(1f - 0.95f * t);
                }
            }
        });
        final android.animation.AnimatorSet set = new android.animation.AnimatorSet();
        set.playTogether(contentAnim, veilAnim);
        pageAnim = set;
        set.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator v) {
                if (pageAnim != set) return;
                pageAnim = null;
                for (int i = content.getChildCount() - 1; i >= 0; i--) {
                    View c = content.getChildAt(i);
                    if (c != next) content.removeView(c);
                }
                next.setAlpha(1f);
                next.setTranslationX(0f);
                next.setTranslationY(0f);
                next.setScaleX(1f);
                next.setScaleY(1f);
                next.setRotation(0f);
                next.setClipBounds(null);
                next.setClipToOutline(false);
                next.setPivotX(next.getWidth() / 2f);
                next.setPivotY(next.getHeight() / 2f);
                SpringStyle.setPageTurnRunning(false);
                CardBoard board = (CardBoard) findIn(next, CardBoard.class);
                if (board != null) board.syncToMemory();
            }
        });
        set.start();
    }

    private void ensureTrackPages(int lo, int hi) {
        for (int n = lo; n <= hi; n++) {
            if (trackPages.containsKey(n)) continue;
            int tab = navTabAt(trackBase + n);
            if (tab < 0 || tab >= TAB_COUNT) continue;
            boolean end = n == 0 || n == nToOfTrack;
            FrameLayout holder = (end || Math.abs(nToOfTrack) <= 2) ? buildHolder(tab) : buildCue(tab);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(trackPageW,
                    ViewGroup.LayoutParams.MATCH_PARENT);
            holder.setTranslationX(n * (float) trackAvail + trackInset);
            pageTrack.addView(holder, lp);
            trackPages.put(n, holder);
        }
    }

    /** 轨道中间的“掠过去”页：只画一张同风格的空白卡和栏目名，不查库、不建列表，
        这样跨三栏以上也不会因为一次 build 六七页而卡住，纸页横推的观感还在。 */
    private FrameLayout buildCue(int tab) {
        FrameLayout holder = new FrameLayout(this);
        LinearLayout card = Ui.col(this);
        card.setGravity(android.view.Gravity.CENTER);
        card.setPadding(Ui.dp(this, 16), Ui.dp(this, 24), Ui.dp(this, 16), Ui.dp(this, 24));
        card.setBackground(Ui.bg(this, p.surface, 18));
        TextView t = Ui.tv(this, navTitle(tab), 16, p.textSub, true);
        card.addView(t);
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = Ui.dp(this, 120);
        clp.leftMargin = Ui.dp(this, 24);
        clp.rightMargin = Ui.dp(this, 24);
        holder.addView(card, clp);
        return holder;
    }

    private String navTitle(int tab) {
        if (tab == Pages.TAB_HOME) return L10n.tr(this, "首页", "首頁", "Home");
        if (tab == Pages.TAB_APPS) return L10n.tr(this, "应用库", "應用庫", "Apps");
        if (tab == Pages.TAB_AI) return L10n.tr(this, "AI 搜索", "AI 搜尋", "AI search");
        if (tab == Pages.TAB_USERS) return L10n.tr(this, "用户", "用戶", "Users");
        if (tab == Pages.TAB_FURRY) return L10n.tr(this, "兽圈", "獸圈", "Furry");
        if (tab == Pages.TAB_PLUGINS) return L10n.tr(this, "插件", "外掛", "Plugins");
        if (tab == Pages.TAB_SETTINGS) return L10n.tr(this, "设置", "設定", "Settings");
        if (tab == Pages.TAB_ME) return L10n.tr(this, "个人", "個人", "Me");
        return L10n.tr(this, "更多", "更多", "More");
    }

    private void finishTurn() {
        if (landedHolder != null) {
            CardBoard board = (CardBoard) findIn(landedHolder, CardBoard.class);
            if (board != null) board.syncToMemory();
            landedHolder.setVisibility(View.VISIBLE);
        }
        if (pageTrack != null) content.removeView(pageTrack);
        pageTrack = null;
        trackPages.clear();
        content.setClipChildren(true);
    }

    private View findIn(View v, Class<?> cls) {
        if (cls.isInstance(v)) return v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View r = findIn(g.getChildAt(i), cls);
                if (r != null) return r;
            }
        }
        return null;
    }

    /** 单独造一页（连带外边一层壳），给翻页过程摆放用。 */
    private FrameLayout buildHolder(int tab) {
        FrameLayout holder = new FrameLayout(this);
        try {
            return buildHolderInner(holder, tab);
        } catch (Throwable t) {
            try { com.clearblue.furrygamehub.core.CrashLog.write(this, Thread.currentThread(), t); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
            View page = Pages.build(this, p, cfg, -1, this);
            holder.setTag(page);
            holder.addView(page, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            return holder;
        }
    }

    private FrameLayout buildHolderInner(FrameLayout holder, int tab) {
        View page = Pages.build(this, p, cfg, tab, this);
        /* 记住这一页的实例：数据变了以后交给它自己刷新被改的那一块，不再整页重建 */
        holder.setTag(page);
        /* 页面自己没带下拉刷新外壳的（个人、设置、插件、用户等），在这里统一补一层，
           刷新动作就是重建当前栏目，于是每个页面都能真正下拉刷新。 */
        if (findIn(page, com.clearblue.furrygamehub.ui.LinePullRefresh.class) == null) {
            com.clearblue.furrygamehub.ui.LinePullRefresh wrap =
                    new com.clearblue.furrygamehub.ui.LinePullRefresh(this, p, page);
            holder.addView(wrap, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        } else {
            holder.addView(page, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        GlassTouch.installClickableTree(page);
        GlassTouch.installSurfaces(page);
        PageMemory.attach(holder, tab);
        return holder;
    }

    /** 内容区可用宽度（已按最大宽度档位收过）。 */
    /** 侧栏分栏时 content 有内边距，页面宽度必须按「去掉内边距后的可用宽度」算，否则右侧会被切掉。 */
    private int contentAvail() {
        int padL = content == null ? 0 : content.getPaddingLeft();
        int padR = content == null ? 0 : content.getPaddingRight();
        int w = content == null ? 0 : content.getWidth() - padL - padR;
        if (w <= 0) w = fallbackContentWidth() - padL - padR;
        return Math.max(1, w);
    }

    private int pageWidth() {
        int avail = contentAvail();
        int want = cfg.maxW > 0 ? Math.min(Ui.dp(this, cfg.maxW), Math.max(1, avail)) : avail;
        return Math.max(1, want);
    }

    /** 下拉刷新：把当前栏目整页重建一次（数据全部重新读库/重新联网）。 */
    @Override public void reload() {
        renderPage();
    }

    /** 给页面外壳里的 LinePullRefresh 用，语义同上。 */
    public void reloadCurrent() {
        renderPage();
    }

    private void renderPage() {
        GlassPageCapture.setAnimating(false);
        boolean wasSpringTurn = SpringStyle.isPageTurnRunning();
        boolean firstBuild = !firstPageBuilt;
        firstPageBuilt = true;
        /* 直接换页：把翻页的临时轨道收掉，别留下半截动画 */
        if (pageAnim != null) {
            Animator old = pageAnim;
            pageAnim = null;
            old.cancel();
        }
        SpringStyle.setPageTurnRunning(false);
        if (pageTrack != null) content.removeView(pageTrack);
        pageTrack = null;
        trackPages.clear();
        landedHolder = null;

        FrameLayout holder = buildHolder(current);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        content.removeAllViews();
        content.addView(holder, lp);
        /* 内容区最多用满可用宽度：内容宽度一旦超出能用的空间就会两头被屏幕切掉 */
        fitPageWidth(holder);
        /* 这一页刚画完：把数据版本记成已看过，免得启动时后台同步的那几笔写入又触发一次重画 */
        com.clearblue.furrygamehub.data.Rev.markRendered(this);
        if (SpringStyle.on(this)) {
            /* 只有冷启动首屏做一次入场；后续切页的动效完全交给 springPageTurn，
               否则 renderPage 被安全区/尺寸变化触发时，会在翻页上再叠一层默认入场。 */
            if (firstBuild && !wasSpringTurn) {
                SpringStyle.enterPage(holder, this, LocaleHelper.animFactor(this));
            } else {
                holder.setAlpha(1f);
                holder.setTranslationX(0f);
                holder.setTranslationY(0f);
                holder.setScaleX(1f);
                holder.setScaleY(1f);
                holder.setRotation(0f);
            }
        } else {
            Fx.enterPage(holder, LocaleHelper.animFactor(this));
        }
    }

    /**
     * 收敛页面宽度：设了最大宽度（宽屏档位）时取「最大宽度」与「当前可用宽度」的较小值，
     * 手机横屏、折叠屏、平板上都不会再出现内容超出屏幕被切掉的情况。
     */
    private void fitPageWidth(View holder) {
        if (holder == null || !(holder.getLayoutParams() instanceof FrameLayout.LayoutParams)) return;
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) holder.getLayoutParams();

        int avail = contentAvail();

        int want = cfg.maxW > 0
                ? Math.min(Ui.dp(this, cfg.maxW), Math.max(1, avail))
                : ViewGroup.LayoutParams.MATCH_PARENT;
        if (lp.width != want) {
            lp.width = want;
            holder.setLayoutParams(lp);
        }
    }

    /** 内容区还没量出宽度时，用屏幕宽度减去侧边导航栏估一个可用宽度。 */
    private int fallbackContentWidth() {
        int w = getResources().getDisplayMetrics().widthPixels;
        if (cfg.rail) w -= Ui.dp(this, cfg.railWidthDp());
        return Math.max(1, w);
    }

    @Override
    protected void onPause() {
        /* 页面快照是 4~10MB/帧的重活：退到后台后必须停掉实时刷新，
           否则后台仍在按帧分配整屏 ARGB 位图，低端机会被 GC 拖到无响应甚至 OOM。 */
        GlassPageCapture.setActive(false);
        if (backdropParallax != null) backdropParallax.stop();
        try { com.clearblue.furrygamehub.data.Online.setBackground(true); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
        /* 这一屏停留期间的掉帧统计收尾，写进最近二十屏 */
        try { com.clearblue.furrygamehub.ui.FrameWatch.end(this); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
        /* 退到后台就不再轮询公告，回到前台 onResume 会重新开始 */
        annForeground = false;
        stopAnnPoll();
        /* 被注销巡检也一起停：后台每 45 秒一次云端读取，纯属白耗电 */
        try { prepHandler.removeCallbacks(killTick); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
        /* 浏览记录是五分钟合并的，退到后台前把攒着的那一批补发掉 */
        try { com.clearblue.furrygamehub.data.CloudCard.flushHistory(this); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
        super.onPause();
    }

    private android.net.ConnectivityManager.NetworkCallback netCallback;

    @Override
    protected void onDestroy() {
        GlassPageCapture.setActive(false);
        /* 注销网络回调，别让 Activity 泄漏 */
        try {
            if (netCallback != null) {
                android.net.ConnectivityManager cm =
                        (android.net.ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
                if (cm != null) cm.unregisterNetworkCallback(netCallback);
                netCallback = null;
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
        super.onDestroy();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        /* 任何 Dialog（包括没走 GlassSheet 的直接 Dialog）关闭后，焦点回到 Activity 时再清一次，
           防止某个弹窗漏掉 onDismiss 的 pop，把模糊永久留在页面上。 */
        if (hasFocus && !Sheet.hasVisible(this)) GlassBlur.reset(this);
        /* 弹窗里改完数据（改名、换称号、改主题、动等级…）关掉之后，当前这一页要跟着变；
           数据版本号没动就不重画，免得随便看个说明弹窗也把页面刷掉。 */
        if (hasFocus) {
            com.clearblue.furrygamehub.data.Rev.touchScoped(this,
                    new com.clearblue.furrygamehub.data.Rev.Scoped() {
                @Override public void refresh(java.util.Set<String> scopes) {
                    refreshScopes(scopes);
                }
            });
        }
    }

    /**
     * 只刷新被改过的那一块。
     * 主题/语言、换账号这种必须整页换皮的才重建；其余交给当前页面的 lightRefresh，
     * 页面自己决定重建哪一截（简介文字、称号行、等级卡、用户列表…），弹窗和滚动位置都不动。
     */
    private void refreshScopes(java.util.Set<String> scopes) {
        if (scopes == null || scopes.isEmpty()) return;
        if (scopes.contains(com.clearblue.furrygamehub.data.Rev.ALL)
                || scopes.contains(com.clearblue.furrygamehub.data.Rev.THEME)
                || scopes.contains(com.clearblue.furrygamehub.data.Rev.ACCOUNT)) {
            renderPage();
            return;
        }
        com.clearblue.furrygamehub.ui.LightPage page = currentLightPage();
        if (page != null) page.lightRefresh(scopes);
        com.clearblue.furrygamehub.data.Rev.markRendered(this);
    }

    /** 找当前摆在前台的那一页（翻页过程中可能有几层，取最上面能自己刷新的那张）。 */
    private com.clearblue.furrygamehub.ui.LightPage currentLightPage() {
        if (content == null) return null;
        for (int i = content.getChildCount() - 1; i >= 0; i--) {
            View c = content.getChildAt(i);
            if (c.getVisibility() != View.VISIBLE) continue;
            Object tag = c.getTag();
            if (tag instanceof com.clearblue.furrygamehub.ui.LightPage) {
                return (com.clearblue.furrygamehub.ui.LightPage) tag;
            }
        }
        return null;
    }

    /** 公告轮询：在前台时每 60 秒问一次云端，离线期间推的，上线几秒内也能补到。 */
    private final android.os.Handler annHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private Runnable annTick;
    private boolean annChecking;
    private boolean annShowing;
    private boolean annForeground;

    /** 留言提醒：一次启动只扫一轮，别把打开软件变成一堆网络请求。 */
    private static boolean msgScanned = false;

    private void scanMsgOnce() {
        if (msgScanned) return;
        msgScanned = true;
        final android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
        h.postDelayed(new Runnable() {
            @Override public void run() {
                try {
                    com.clearblue.furrygamehub.data.MsgWatch.scan(MainActivity.this, null);
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
            }
        }, 20 * 1000L);
    }

    private void startAnnPoll() {
        stopAnnPoll();
        scanMsgOnce();
        annTick = new Runnable() {
            @Override public void run() {
                if (!annForeground) return;
                if (!annShowing) checkAnnounce();
                /* 更新锁也顺手刷新（超过 5 分钟才真的联网），不然管理层改了要等重启才生效 */
                try { com.clearblue.furrygamehub.data.UpdateLock.refreshIfStale(MainActivity.this, 5 * 60 * 1000L); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
                /* 定时公告：管理层的手机到点自己推一条 */
                try {
                    if (com.clearblue.furrygamehub.data.Mgmt.on(MainActivity.this)
                            && com.clearblue.furrygamehub.data.AnnSched.due(MainActivity.this) != null) {
                        com.clearblue.furrygamehub.data.AnnSched.fireIfDue(MainActivity.this);
                    }
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
                annHandler.postDelayed(this, 60 * 1000L);
            }
        };
        annHandler.postDelayed(annTick, 15 * 1000L);
    }

    private void stopAnnPoll() {
        if (annTick != null) annHandler.removeCallbacks(annTick);
        annTick = null;
    }

    /** 新公告弹一页；同一个 ID 只弹一次。整个流程都吞异常，网络不好不能拦住进主界面。 */
    private void checkAnnounce() {
        if (annChecking || annShowing) return;
        annChecking = true;
        new Thread(new Runnable() {
            @Override public void run() {
                org.json.JSONObject ann = null;
                try {
                    ann = com.clearblue.furrygamehub.data.Announce.fetch(MainActivity.this);
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
                if (ann != null) {
                    /* 读到就先落一份本机记录：这次没弹成，也能在「设置 → 公告记录」里看到 */
                    try { com.clearblue.furrygamehub.data.Announce.recv(MainActivity.this, ann); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
                }
                final org.json.JSONObject got = ann;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        annChecking = false;
                        if (got == null) return;
                        String id = got.optString("id", "");
                        if (id.length() == 0) return;
                        boolean need = com.clearblue.furrygamehub.data.Announce.needShow(MainActivity.this, got);
                        if (!need) {
                            /* 看过、过期或还没到展示时间：补发一次已读就行，不再弹 */
                            if (com.clearblue.furrygamehub.data.Announce.seen(MainActivity.this, id)) {
                                com.clearblue.furrygamehub.data.Announce.markRead(MainActivity.this, got);
                            }
                            return;
                        }
                        if (!annForeground || isFinishing() || annShowing) return;
                        try { showAnnounce(got); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
                    }
                });
            }
        }).start();
    }

    private void showAnnounce(final org.json.JSONObject ann) {
        if (isFinishing()) return;
        annShowing = true;
        String title = ann.optString("t", "");
        String body = ann.optString("b", "");
        if (title.length() == 0) title = L10n.tr(this, "管理层的公告", "管理層的公告", "Notice from the team");
        LinearLayout box = Sheet.body(this, p);
        box.addView(Sheet.title(this, p, title));
        TextView when = Ui.tv(this, com.clearblue.furrygamehub.data.When.stamp(ann.optLong("at", 0L)),
                11.5f, p.textSub);
        String win = com.clearblue.furrygamehub.data.Announce.windowText(this, ann);
        if (win.length() > 0) when.setText(com.clearblue.furrygamehub.data.When.stamp(ann.optLong("at", 0L)) + " · " + win);
        when.setPadding(0, 0, 0, Ui.dp(this, 8));
        box.addView(when);
        TextView txt = Ui.tv(this, body.length() == 0 ? L10n.tr(this, "（没有正文）", "（沒有內文）", "(no text)") : body,
                14, p.text);
        txt.setLineSpacing(Ui.dp(this, 3), 1f);
        txt.setPadding(0, 0, 0, Ui.dp(this, 12));
        box.addView(txt);
        TextView ok = Ui.tv(this, L10n.tr(this, "知道了", "知道了", "Got it"), 15,
                p.dark ? 0xFF0B1F19 : 0xFFFFFFFF, true);
        ok.setGravity(Gravity.CENTER);
        ok.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 12));
        ok.setBackground(Ui.bg(this, p.primary, 14));
        box.addView(ok);
        final android.app.Dialog d = Sheet.show(this, p, box);
        if (d != null) {
            d.setOnDismissListener(new android.content.DialogInterface.OnDismissListener() {
                @Override public void onDismiss(android.content.DialogInterface di) {
                    annShowing = false;
                    /* 真的弹出来、用户关掉了才算读过：没弹成的不能提前记成已读 */
                    try { com.clearblue.furrygamehub.data.Announce.markRead(MainActivity.this, ann); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
                }
            });
            ok.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { d.dismiss(); }
            });
        } else {
            annShowing = false;
        }
    }

    private boolean xpPulled = false;

    @Override
    protected void onResume() {
        super.onResume();
        markWhereAndWatch();
        /* 「有没有被管理层注销」的巡检：只在开着软件时每 45 秒问一次，
           退到后台就摘掉（见 onPause），不再在后台替一个看不见的界面轮询云端 */
        try {
            prepHandler.removeCallbacks(killTick);
            prepHandler.postDelayed(killTick, 45000L);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
        try { com.clearblue.furrygamehub.data.Online.setBackground(false); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
        /* 等级：经验只在「签到」页按一下才给，打开应用不送；
           顺带把管理层改过的等级从云端拉回来一次 */
        try {
            final String xpId = com.clearblue.furrygamehub.data.ProfileStore.id(this);
            if (xpId != null && xpId.length() > 0 && !xpPulled) {
                xpPulled = true;
                com.clearblue.furrygamehub.data.Xp.pull(this, xpId);
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
        if (bootAt > 0) {
            long cost = android.os.SystemClock.uptimeMillis() - bootAt;
            bootAt = 0;
            try { AppLog.add("BOOT", "冷启动到首屏 " + cost + "ms · " + versionName(this)); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
            /* 顺手留一条给「启动耗时」看板：时间|毫秒|版本，只留最近 10 条 */
            try {
                java.text.SimpleDateFormat sf = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.CHINA);
                String line = sf.format(new java.util.Date()) + "|" + cost + "|" + versionName(this);
                android.content.SharedPreferences sp = getSharedPreferences("fgh_state", 0);
                String raw = sp.getString("boot_log", "");
                java.util.List<String> keep = new java.util.ArrayList<String>();
                if (raw != null && !raw.isEmpty()) {
                    for (String l : raw.split("\n")) if (!l.trim().isEmpty()) keep.add(l.trim());
                }
                keep.add(line);
                while (keep.size() > 10) keep.remove(0);
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < keep.size(); i++) {
                    if (i > 0) sb.append('\n');
                    sb.append(keep.get(i));
                }
                sp.edit().putString("boot_log", sb.toString()).apply();
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
        }
        /* 每次启动问一次云端有没有新公告：有新的就弹一页，顺手回一条已读；
           在前台还每 60 秒问一次，在线的人不用重启也能收到 */
        annForeground = true;
        checkAnnounce();
        startAnnPoll();
        /* 下面几件都排到首帧之后：它们各自要读偏好、连云端，堆在进屏那一刻会跟建页撞车。
           排序按「用户多久会用到」：更新锁 2s、水印 1.2s、统计 1.8s、崩溃补发 2.5s。 */
        later(2000L, new Runnable() {
            @Override public void run() {
                try { com.clearblue.furrygamehub.data.UpdateLock.refreshIfStale(MainActivity.this, 5 * 60 * 1000L); }
                catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
            }
        });
        /* 管理层设了最低版本就把这台挡住；先按缓存判断，不让它拖慢首屏 */
        try {
            com.clearblue.furrygamehub.data.MinVersion.refreshIfStale(this, 10 * 60 * 1000L);
            if (com.clearblue.furrygamehub.data.MinVersion.blocked(this)) {
                com.clearblue.furrygamehub.data.MinVersion.enforce(this);
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
        /* 回到前台先核一次「这个 ID 是否已被管理层注销」 */
        try { checkKilled(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
        /* 应用库的在场状态变了（导入成功，或在设置里删掉/替换）：重建页面，其它页面不受影响。 */
        boolean libNow = com.clearblue.furrygamehub.data.LibraryPack.present(this);
        if (libNow != hadLibrary) {
            hadLibrary = libNow;
            try { com.clearblue.furrygamehub.data.AppDb.reset(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
            try { com.clearblue.furrygamehub.data.DataStore.reset(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
            if (content != null) renderPage();
        }
        /* 在线心跳：前台、后台都发，进程被清掉自然就停；五分钟一格，按北京时间整点。 */
        try { com.clearblue.furrygamehub.data.Online.start(this); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
        /* 上次崩了没发出去的崩溃记录、以及排队的：启动后补发一次。 */
        later(2500L, new Runnable() {
            @Override public void run() {
                try { com.clearblue.furrygamehub.data.CrashReport.flush(MainActivity.this); }
                catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
            }
        });
        /* 订阅的合集隔半小时自动核一次有没有更新，别等用户自己去点「拉一轮」。 */
        try {
            final android.app.Activity self = this;
            getWindow().getDecorView().postDelayed(new Runnable() {
                @Override public void run() {
                    new Thread(new Runnable() {
                        @Override public void run() {
                            try { com.clearblue.furrygamehub.data.ColSub.refreshIfStale(self, 30 * 60 * 1000L); }
                            catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
                        }
                    }).start();
                }
            }, 4000);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
        /* 水印策略：管理层统一开关的那条保留消息，每次打开都读一次，读不到就沿用上次的。 */
        /* 剪贴板里要是放着自家链接，进软件后轻轻问一句要不要打开；
           1.4 秒后才查，给首屏、公告、更新弹层留出位置，别两层叠一起。 */
        try {
            getWindow().getDecorView().postDelayed(new Runnable() {
                @Override public void run() {
                    try { com.clearblue.furrygamehub.ui.ClipWatch.check(MainActivity.this); }
                    catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
                }
            }, 1400);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
        later(1200L, new Runnable() {
            @Override public void run() {
                try { com.clearblue.furrygamehub.data.CloudCard.applyWm(MainActivity.this); }
                catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
            }
        });
        /* 统计记录：先把本地快照补回 pref，再按时间戳跟云端双向对一次（半小时最多一次）。 */
        later(1800L, new Runnable() {
            @Override public void run() {
                try {
                    com.clearblue.furrygamehub.data.Stats.restore(MainActivity.this);
                    com.clearblue.furrygamehub.data.Stats.syncCloudIfDue(MainActivity.this);
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
            }
        });
        /* 回到前台就补一次：上次 GitHub 没连上时存下的那份（只留最新一次），通了就直接替换上去。 */
        try {
            if (CloudCard.hasPending(this)) CloudCard.retryPending(this, null);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
        /* 网断了改完内容，等网络回来自己补传一次：注册一次常驻网络回调即可。 */
        try {
            if (netCallback == null) {
                android.net.ConnectivityManager cm =
                        (android.net.ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
                if (cm != null) {
                    netCallback = new android.net.ConnectivityManager.NetworkCallback() {
                        @Override public void onAvailable(android.net.Network n) {
                            try {
                                if (CloudCard.hasPending(MainActivity.this)) {
                                    CloudCard.retryPending(MainActivity.this, null);
                                }
                            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
                        }
                    };
                    /* registerDefaultNetworkCallback 是 7.0（API 24）才有的；5.x/6.x 上
                       没有这个入口，别硬调（lint 也不认 try/catch 兜底）。 */
                    if (android.os.Build.VERSION.SDK_INT >= 24) {
                        cm.registerDefaultNetworkCallback(netCallback);
                    }
                }
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
        /* 只有玻璃风格才需要页面快照；薄荷/浅色风格不要再启动这个重循环。 */
        GlassPageCapture.setActive(false);
        if (GlassStyle.on(this)) GlassPageCapture.setActive(true);
        /* 从弹窗/详情/浏览器回来后兜底清模糊：任何一次弹层异常都不能把页面永久糊住。 */
        if (!Sheet.hasVisible(this)) GlassBlur.reset(this);
        if (backdropParallax != null) backdropParallax.start();
        if (GlassStyle.on(this)) {
            /* 详情页是半透明 Activity，它自己的壁纸层会把 GlassBackdrop 改成详情页的尺寸/裁切。
               回到主页必须先按主页的 GlassWallpaperView 重建壁纸快照，再做页面快照；
               否则玻璃里的壁纸会整体缩放上移。 */
            GlassWallpaperView.resync(this);
            if (content != null) GlassPageCapture.resume(content);
        }
        // 插件可能在后台被装上/卸掉，回来时刷新一次长按菜单
        syncPluginShortcuts();
        /* 用户可能刚从系统设置里授权存储：重新判定一次，不用重开软件 */
        Storage.refreshRoot();
        /* 一键更新：从系统安装界面回来后检查当前插件是否装完，再自动打开下一个 */
        PluginBatchInstaller.onHostResume(this);
        /* 从系统安装 / 卸载界面回到插件页时，重新构建该页让「已安装 / 未安装」状态立刻正确 */
        if (firstResumeDone && current == Pages.TAB_PLUGINS && content != null) {
            renderPage();
            return;
        }
        firstResumeDone = true;
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, android.content.Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == com.clearblue.furrygamehub.page.OnboardActivity.REQ) {
            /* 引导页回来：条款若已勾选就直接进主流程，没勾就退回老的条款页 */
            try { termsGate(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
            return;
        }
        if (PluginBatchInstaller.onActivityResult(this, requestCode, resultCode, data)) return;
        if (WallpaperPicker.onResult(this, requestCode, resultCode, data)) return;
        if (com.clearblue.furrygamehub.page.ProfileEdit.onResult(this, requestCode, resultCode, data)) return;
        if (com.clearblue.furrygamehub.page.PhotoPicks.onResult(this, requestCode, resultCode, data)) return;
    }

    @Override
    protected void onNewIntent(android.content.Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent != null) handleShare(intent);
        if (intent != null) handleDeepLink(intent);
    }

    /** 给个人资料裁剪这类浮层用的根容器（盖在底栏之上，退出即移除）。 */
    public FrameLayout overlayHost() {
        return rootView != null ? rootView : content;
    }

    private void handleDeepLink(android.content.Intent intent) {
        try {
            if (!android.content.Intent.ACTION_VIEW.equals(intent.getAction())) return;
            android.net.Uri u = intent.getData();
            if (u == null || !"furrygamehub".equals(u.getScheme())) return;
            intent.setAction(null);
            /* furrygamehub://card/<ID>：扫码或点链接直接开这张名片，不再让人回到「用户」页手输 ID */
            String host = u.getHost();
            String cardId = null;
            if ("card".equals(host)) {
                java.util.List<String> seg = u.getPathSegments();
                if (seg != null && seg.size() > 0) cardId = seg.get(seg.size() - 1);
            }
            if (cardId == null || cardId.length() == 0) cardId = u.getQueryParameter("card");
            if (cardId != null && cardId.length() > 0) {
                final String cid = cardId;
                if (rootView != null) rootView.postDelayed(new Runnable() {
                    @Override public void run() {
                        com.clearblue.furrygamehub.page.CloudCardActivity.open(MainActivity.this, cid);
                    }
                }, 350);
                return;
            }
            /* furrygamehub://col/<合集号>：扫码或点链接直接开这条合集 */
            if ("col".equals(host)) {
                java.util.List<String> seg = u.getPathSegments();
                String colUid = (seg != null && seg.size() > 0) ? seg.get(seg.size() - 1) : u.getQueryParameter("col");
                if (colUid != null && colUid.length() > 0) {
                    final String cid2 = colUid;
                    if (rootView != null) rootView.postDelayed(new Runnable() {
                        @Override public void run() {
                            com.clearblue.furrygamehub.page.ColActivity.openCode(MainActivity.this, cid2);
                        }
                    }, 350);
                    return;
                }
            }
            String tab = u.getQueryParameter("tab");
            String plugin = u.getQueryParameter("plugin");
            if (plugin != null) {
                for (int i = 0; i < PluginWare.all().size(); i++) {
                    PluginWare.Item it = PluginWare.at(i);
                    if (plugin.equals(it.key) || plugin.equals(it.pkgForDevice())) {
                        final int idx = i;
                        final String title = it.name(this);
                        if (rootView != null) rootView.postDelayed(new Runnable() {
                            @Override public void run() {
                                DetailActivity.open(MainActivity.this, DetailActivity.TYPE_PLUGIN, idx, title);
                            }
                        }, 500);
                        return;
                    }
                }
            }
            if ("download".equals(tab) || u.getQueryParameter("download") != null) {
                Downloads.open(this);
                return;
            }
            if (tab != null) {
                int idx = Pages.TAB_PLUGINS;
                if ("home".equals(tab)) idx = Pages.TAB_HOME;
                else if ("apps".equals(tab)) idx = Pages.TAB_APPS;
                else if ("ai".equals(tab)) idx = Pages.TAB_AI;
                else if ("furry".equals(tab)) idx = Pages.TAB_FURRY;
                else if ("settings".equals(tab)) idx = Pages.TAB_SETTINGS;
                else if ("plugins".equals(tab)) idx = Pages.TAB_PLUGINS;
                openTab(idx);
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
    }

    private void handleShare(android.content.Intent intent) {
        try {
            if (!android.content.Intent.ACTION_SEND.equals(intent.getAction())) return;
            CharSequence text = intent.getCharSequenceExtra(android.content.Intent.EXTRA_TEXT);
            if (text == null) return;
            java.util.regex.Matcher m = java.util.regex.Pattern
                    .compile("https?://[^\\s<>\"']+").matcher(text.toString());
            if (!m.find()) return;
            String url = m.group();
            intent.setAction(null);
            AppLog.add("SHARE", "收到分享链接 " + url);
            if (rootView != null) rootView.postDelayed(new Runnable() {
                @Override public void run() {
                    WebSheet.openSingle(MainActivity.this, p, L10n.tr(MainActivity.this, "分享的链接", "分享的連結", "Shared link"), url);
                }
            }, 500);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
    }

    @Override
    public void openTab(int index) {
        setTab(index);
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt(STATE_TAB, current);
    }

    @Override
    public void onConfigurationChanged(Configuration nc) {
        super.onConfigurationChanged(nc);
        /* 转屏与系统变化后整页重算：排版比例、字号缩放、导航位置与系统栏安全区全部重新来一遍 */
        SystemBars.reset();
        p = Palette.of(this);
        cfg = LayoutCfg.compute(this, nc);
        Ui.setScale(cfg.textScale * LocaleHelper.fontFactor(this));
        if (backdropParallax != null) backdropParallax.stop();
        setContentView(buildRoot());
        if (backdropParallax != null) backdropParallax.start();
        syncPluginShortcuts();
        if (rootView != null) rootView.requestApplyInsets();
        if (getIntent() != null && getIntent().getBooleanExtra("open_doctor", false)) {
            getIntent().removeExtra("open_doctor");
            if (rootView != null) rootView.postDelayed(new Runnable() {
                @Override public void run() { PluginDoctor.showAll(MainActivity.this, p); }
            }, 700);
        }
        if (getIntent() != null && getIntent().getBooleanExtra("open_maintenance", false)) {
            getIntent().removeExtra("open_maintenance");
            if (rootView != null) rootView.postDelayed(new Runnable() {
                @Override public void run() { Maintenance.showCenter(MainActivity.this, p); }
            }, 700);
        }
        if (getIntent() != null) handleShare(getIntent());
        if (getIntent() != null) handleDeepLink(getIntent());
    }

    /**
     * 系统返回键 / 返回手势：
     * 屏幕上还有弹窗时，只关掉最上面的弹窗；否则拦截一次并询问是否退出，再按一次才真正退出。
     */
    /** 记下面包屑并开始量这一屏的帧：崩溃现场与流畅度看板都靠这两样。 */
    private void markWhereAndWatch() {
        try {
            String tabName = current >= 0 && current < TAB_COUNT
                    ? getString(TAB_TITLES[current]) : getString(R.string.app_name);
            com.clearblue.furrygamehub.ui.Breadcrumb.add(tabName);
            com.clearblue.furrygamehub.ui.FrameWatch.begin(getWindow().getDecorView(), tabName);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MainActivity"); }
    }

    @Override
    public void onBackPressed() {
        if (sideOpen != 0) { closeSide(); return; }
        /* 统一收口：登记过的层（抽屉、页内展开）先吃，其次才是弹窗 */
        if (com.clearblue.furrygamehub.ui.BackStack.handle(this)) return;
        if (exitArmed) {
            exitArmed = false;
            finish();
            return;
        }
        exitArmed = true;
        showExitConfirm();
    }

    private void showExitConfirm() {
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, getString(R.string.exit_title)));
        body.addView(Sheet.note(this, p, getString(R.string.exit_message)));

        LinearLayout yes = Sheet.row(this, p, getString(R.string.exit_yes), null, p.primary);
        LinearLayout no = Sheet.row(this, p, getString(R.string.exit_no), null, p.textSub);
        body.addView(yes);
        body.addView(no);

        final Dialog d = Sheet.showUntracked(this, body);
        exitDialog = d;
        /* 退出确认框自带返回键处理：再次返回即退出，因此不能由默认的「先关弹窗」逻辑接手。 */
        d.setCancelable(false);
        d.setCanceledOnTouchOutside(false);
        d.setOnKeyListener(new DialogInterface.OnKeyListener() {
            @Override
            public boolean onKey(DialogInterface dialog, int keyCode, KeyEvent event) {
                if (keyCode == KeyEvent.KEYCODE_BACK) {
                    exitArmed = false;
                    dialog.dismiss();
                    finish();
                    return true;
                }
                return false;
            }
        });
        d.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface dialog) {
                exitArmed = false;
                exitDialog = null;
            }
        });
        yes.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                exitArmed = false;
                d.dismiss();
                finish();
            }
        });
        no.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                exitArmed = false;
                d.dismiss();
            }
        });
    }

    private void firstRun() {
        final LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, getString(R.string.first_launch_title)));
        body.addView(Sheet.note(this, p, getString(R.string.first_launch_desc)));

        final Dialog[] holder = new Dialog[1];
        String[] items = {
                getString(R.string.lang_zh_cn), getString(R.string.lang_zh_tw), getString(R.string.lang_en)};
        for (int i = 0; i < items.length; i++) {
            final int index = i;
            LinearLayout row = Sheet.row(this, p, items[i], null, p.text);
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    LocaleHelper.setLanguage(MainActivity.this, LocaleHelper.langCode(index));
                    if (holder[0] != null) holder[0].dismiss();
                    try {
                        recreate();
                    } catch (Exception ignored) {
                        // 语言已写入，重建失败时下次启动即生效
                    }
                }
            });
            body.addView(row);
        }
        holder[0] = Sheet.show(this, p, body);
        /* 语言可稍后在设置里再改：允许返回键关掉这个弹窗，但不允许点外部误关。 */
        holder[0].setCanceledOnTouchOutside(false);
    }
}
