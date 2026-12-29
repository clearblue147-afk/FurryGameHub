package com.clearblue.furrygamehub.page;

import com.clearblue.furrygamehub.R;
import com.clearblue.furrygamehub.L10n;
import com.clearblue.furrygamehub.LocaleHelper;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.util.Base64;
import android.widget.ImageView;
import android.text.TextUtils;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 管理层：只有拿激活文件解开的设备才进得来。
 *
 * 三件事：看概况（下载/安装/在线/用户数）、给账号发称号、关掉管理层。
 * 明确不显示任何账号的密码：这里只读 ID / 名称 / 盐哈希（哈希也不给人看），没有输入框能取密码。
 */
public class MgmtActivity extends Activity implements com.clearblue.furrygamehub.ui.Refreshable {

    /** 选激活文件用来注销账号：每次都重新选一遍，不吃缓存。 */
    private static final int REQ_KILL_KEY = 9517;
    private String killWaiting = null;

    /** 在线判定：用户目录里最近这么久上传过，就当作在线（保留消息不是心跳，只能是近似）。 */
    private static final long ONLINE_MS = 20L * 60L * 1000L;

    private Palette p;
    private boolean glass;
    private BounceScrollView scroll;
    private GlassParallax parallax;
    private LinearLayout col;
    /** 顶部分类导航条：点一下滚到对应那块，不用一直往下翻。 */
    private LinearLayout navBar;
    private final java.util.LinkedHashMap<String, View> anchors =
            new java.util.LinkedHashMap<String, View>();
    private final java.util.LinkedHashMap<String, TextView> navChips =
            new java.util.LinkedHashMap<String, TextView>();
    /** 用户列表的即时筛选词（名称 / ID 都匹配）。 */
    private String userQuery = "";
    /** 只看在线：查「现在到底谁开着软件」时不用一个个数绿点。 */
    private boolean userOnlyOnline = false;
    private EditText userSearch;
    private TextView userCountView;
    private TextView backTop;

    public static void open(android.app.Activity from) {
        from.startActivity(new android.content.Intent(from, MgmtActivity.class));
    }

    @Override public void reload() {
        try { recreate(); } catch (Throwable ignored) {}
    }

    /** 状态文字 + 同一行里的转圈一起更新：不是等待态就把圈收起来。 */
    private void setSpinText(TextView t, CharSequence text) {
        if (t == null) return;
        t.setText(text);
        String s = text == null ? "" : text.toString();
        boolean busy = s.contains("正在") || s.contains("Reading") || s.contains("Pushing");
        android.view.ViewParent par = t.getParent();
        if (par instanceof LinearLayout) {
            LinearLayout row = (LinearLayout) par;
            for (int i = 0; i < row.getChildCount(); i++) {
                View c = row.getChildAt(i);
                if (c instanceof Spin) c.setVisibility(busy ? View.VISIBLE : View.GONE);
            }
        }
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        try { CrashLog.install(getApplicationContext()); } catch (Throwable ignored) {}
        try { AppLog.init(getApplicationContext()); } catch (Throwable ignored) {}
        if (!Mgmt.on(this)) {
            Toast.makeText(this, tr("管理层没激活", "管理層沒啟用", "Management layer is not unlocked"),
                    Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        applyTheme();
        p = Palette.of(this);
        LayoutCfg cfg = LayoutCfg.compute(this);
        Ui.setScale(cfg.textScale * LocaleHelper.fontFactor(this));
        /* 整页兜底：任何一块出问题都不许把管理层面直接崩掉，改成一个能复制原因的错误页 */
        View root = null;
        try {
            root = build();
        } catch (Throwable t) {
            try { AppLog.add("mgmt", "build failed: " + t); } catch (Throwable ignored) {}
            try { root = brokenPage(t); } catch (Throwable ignored) {}
        }
        if (root == null) {
            try { root = new TextView(this); ((TextView) root).setText("管理层加载失败"); } catch (Throwable ignored) {}
        }
        setContentView(root);
    }

    /** 出错时给一页能看、能复制的东西，比直接闪退有用。 */
    private View brokenPage(Throwable t) {
        android.widget.ScrollView sv = new android.widget.ScrollView(this);
        LinearLayout box = Ui.col(this);
        box.setPadding(Ui.dp(this, 20), Ui.dp(this, 40), Ui.dp(this, 20), Ui.dp(this, 40));
        TextView t1 = Ui.tv(this, tr("管理层这一页没加载出来", "管理層這一頁沒載入出來",
                "This page failed to load"), 18, p.text, true);
        box.addView(t1);
        StringBuilder sb = new StringBuilder();
        sb.append(t.toString()).append("\n");
        for (StackTraceElement e : t.getStackTrace()) sb.append("  at ").append(e).append("\n");
        final String msg = sb.toString();
        TextView t2 = Ui.tv(this, msg, 10.5f, p.textSub);
        t2.setTextIsSelectable(true);
        t2.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));
        box.addView(t2);
        TextView copy = Ui.tv(this, tr("复制错误信息", "複製錯誤資訊", "Copy the error"), 13, p.primary, true);
        copy.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        copy.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    android.content.ClipboardManager cm = (android.content.ClipboardManager)
                            getSystemService(android.content.Context.CLIPBOARD_SERVICE);
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("fgh", msg));
                    Toast.makeText(MgmtActivity.this, tr("已复制", "已複製", "Copied"),
                            Toast.LENGTH_SHORT).show();
                } catch (Throwable ignored) {}
            }
        });
        box.addView(copy);
        TextView back = Ui.tv(this, tr("返回", "返回", "Back"), 13, p.textSub);
        back.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        box.addView(back);
        sv.addView(box);
        return sv;
    }

    /** 一块内容单独兜底：挂了就挂这一块，其余照常显示。 */
    /**
     * 折叠区块：除「概况」「用户」以外的块默认收起，点标题才建。
     * 这一页原本一进来就把称号表、公告、健康、审计、账号、表格全画出来（几千个控件），
     * 中端机光测量布局就要好几秒，表现就是「点进去过一会整页无响应」。收起后首屏只有两块。
     */
    private final java.util.LinkedHashMap<String, LinearLayout> secBody =
            new java.util.LinkedHashMap<String, LinearLayout>();
    private final java.util.LinkedHashMap<String, Runnable> secBuild =
            new java.util.LinkedHashMap<String, Runnable>();
    private final java.util.LinkedHashMap<String, TextView> secHead =
            new java.util.LinkedHashMap<String, TextView>();
    private final java.util.LinkedHashMap<String, String> secName =
            new java.util.LinkedHashMap<String, String>();
    /** 这一块的内容是否已经建过：建过就不再重建，收起来再点开直接显示原来的。 */
    private final java.util.HashSet<String> secBuilt = new java.util.HashSet<String>();
    /** 正在排队／正在建：避免连点标题排出一堆重复任务。 */
    private final java.util.HashSet<String> secBusy = new java.util.HashSet<String>();

    private LinearLayout section(String key, String title, Runnable build) {
        LinearLayout body = Ui.col(this);
        body.setVisibility(View.GONE);
        TextView head = Ui.tv(this, "▸ " + title, 15.5f, p.text, true);
        head.setPadding(Ui.dp(this, 6), Ui.dp(this, 11), Ui.dp(this, 6), Ui.dp(this, 11));
        head.setBackground(Ui.pressTint(this, 14f,
                SpringStyle.on(this) ? 0x22C08A2E : (p.dark ? 0x22FFFFFF : 0x1016B98C)));
        final String k = key;
        head.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { toggleSection(k); }
        });
        col.addView(head);
        col.addView(body);
        secBody.put(key, body);
        secBuild.put(key, build);
        secHead.put(key, head);
        secName.put(key, title);
        return body;
    }

    private boolean sectionOpen(String key) {
        LinearLayout b = secBody.get(key);
        return b != null && b.getVisibility() == View.VISIBLE;
    }

    /** 展开／收起一块。展开时才真正建内容，并且只建一次；建之前在块里先摆一行「载入中」。 */
    private void toggleSection(final String key) {
        final LinearLayout body = secBody.get(key);
        if (body == null) return;
        boolean open = body.getVisibility() != View.VISIBLE;
        if (open) {
            body.setVisibility(View.VISIBLE);
            if (secBuilt.contains(key) || secBusy.contains(key)) {
                if (secBusy.contains(key)) {
                    body.removeAllViews();
                    body.addView(loadingRow());
                }
            } else {
                secBusy.add(key);
                body.removeAllViews();
                body.addView(loadingRow());
                /* 不再在这一下里直接把整块画出来：一块少说几十个控件，连点几块就是
                   几百次插入，每次插入整页重新测量，几轮下来主线程就被吃满、系统判无响应。
                   排队一次只建一块，中间让主线程喘一口气。 */
                part("建块 " + key, new Runnable() {
                    @Override public void run() {
                        body.removeAllViews();
                        buildSection(key);
                        secBuilt.add(key);
                        secBusy.remove(key);
                    }
                });
                if (!partsBuilding) startParts();
            }
        } else {
            body.setVisibility(View.GONE);
        }
        TextView h = secHead.get(key);
        if (h != null) h.setText((open ? "▾ " : "▸ ") + secName.get(key));
    }

    /** 块的占位行：一行会转的圈 + 文字，别让人以为卡死了。 */
    private View loadingRow() {
        LinearLayout r = Ui.row(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(Ui.dp(this, 4), Ui.dp(this, 14), Ui.dp(this, 4), Ui.dp(this, 14));
        r.addView(new com.clearblue.furrygamehub.ui.Spin(this, com.clearblue.furrygamehub.ui.Spin.colorOf(this, p), 2.2f),
                new LinearLayout.LayoutParams(Ui.dp(this, 18), Ui.dp(this, 18)));
        TextView t = Ui.tv(this, tr("载入中…", "載入中…", "Loading…"), 12.5f, p.textSub);
        t.setPadding(Ui.dp(this, 10), 0, 0, 0);
        r.addView(t);
        return r;
    }

    /** 建某一块的内容：先建在一个没挂到窗口上的容器里，建完一次性塞进去。
        这样整块只触发一次测量／布局，而不是每加一个控件就整页重量一遍。 */
    private void buildSection(final String key) {
        final LinearLayout body = secBody.get(key);
        final Runnable build = secBuild.get(key);
        if (body == null || build == null) return;
        LinearLayout box = Ui.col(this);
        final LinearLayout saved = col;
        col = box;
        try { runPart(key, build); } finally { col = saved; }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        body.addView(box, lp);
    }

    /** 只重建某一块（不改动别的块、不丢展开状态、不整页闪刷）。 */
    private void rebuildSection(final String key) {
        final LinearLayout body = secBody.get(key);
        final Runnable build = secBuild.get(key);
        if (body == null || build == null) return;
        body.removeAllViews();
        buildSection(key);
        secBuilt.add(key);
    }

    /** 排队待建的区块：一次只建一块，中间让主线程喘一口气，避免一次性布局几千个控件被系统判无响应。 */
    private final java.util.ArrayDeque<Runnable> partQueue = new java.util.ArrayDeque<Runnable>();
    private boolean partsBuilding;

    private void startParts() {
        partsBuilding = true;
        final android.os.Handler h = new android.os.Handler(getMainLooper());
        h.post(new Runnable() {
            @Override public void run() {
                Runnable next = partQueue.poll();
                if (next == null) {
                    partsBuilding = false;
                    return;
                }
                try { next.run(); } catch (Throwable ignored) {}
                h.postDelayed(this, 16);
            }
        });
    }

    /** 还排着队的区块立刻全部建出来（点导航跳转时用，不然跳过去是一片空白）。 */
    private void drainParts() {
        Runnable next;
        while ((next = partQueue.poll()) != null) {
            try { next.run(); } catch (Throwable ignored) {}
        }
        partsBuilding = false;
    }

    private void part(final String name, final Runnable run) {
        final Runnable wrapped = new Runnable() { @Override public void run() { runPart(name, run); } };
        partQueue.add(wrapped);
        if (!partsBuilding) startParts();
    }

    private void runPart(String name, Runnable run) {
        try {
            run.run();
        } catch (Throwable t) {
            try { AppLog.add("mgmt", "section " + name + ": " + t); } catch (Throwable ignored) {}
            try {
                LinearLayout box = card();
                box.addView(Ui.tv(this, tr("这一块没画出来：", "這一塊沒畫出來：", "Section failed: ")
                        + name, 12, 0xFFD93B3B));
                box.addView(Ui.tv(this, String.valueOf(t), 10.5f, p.textSub));
                col.addView(box);
                col.addView(Ui.spacer(this, 12));
            } catch (Throwable ignored) {}
        }
    }

    private final android.os.Handler tick = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            /* 这个定时器原来在主线程里直接读本机目录文件：几百个号时一次能卡住将近一秒，
               而且它是在进页面 5 分钟后才第一次触发 —— 正好对得上「点进去滑一会没事、过一会无响应」。
               现在文件读放在后台，主线程只做计数和重画。 */
            Bg.run("mgmt-tick", new Runnable() {
                @Override public void run() {
                    final JSONArray users;
                    try {
                        users = CloudCard.loadUserCache(MgmtActivity.this);
                    } catch (Throwable t) {
                        return;
                    }
                    Bg.ui(new Runnable() {
                        @Override public void run() {
                            if (isFinishing()) return;
                            try {
                                refreshCounts(users);
                                refreshUsers();
                            } catch (Throwable ignored) {
                            }
                        }
                    });
                }
            });
            tick.postDelayed(this, 5L * 60 * 1000);
        }
    };

    /** 折叠展开、转屏、换字号档：整页重算。 */
    @Override public void onConfigurationChanged(android.content.res.Configuration nc) {
        super.onConfigurationChanged(nc);
        try { recreate(); } catch (Throwable ignored) {}
    }

    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        /* 弹窗里改完数据关掉以后，这一页跟着重画；版本号没变就不动 */
        if (hasFocus) {
            com.clearblue.furrygamehub.data.Rev.touch(this, new Runnable() {
                @Override public void run() {
                    /* 管理层改完东西：只刷新用户列表与计数，不整页重建，省得滚动位置和展开状态全丢 */
                    refreshUsers();
                    paintUserCount();
                }
            });
        }
    }

    @Override protected void onResume() {
        super.onResume();
        tick.removeCallbacks(ticker);
        tick.postDelayed(ticker, 5L * 60 * 1000);
        if (parallax != null) parallax.start();
        if (glass && scroll != null) {
            GlassWallpaperView.resync(this);
            GlassPageCapture.resumePage(this, scroll);
        }
    }

    @Override protected void onDestroy() {
        /* 页面关了就把所有还挂着的延时任务摘掉，免得关掉之后还弹提示 */
        try { tick.removeCallbacksAndMessages(null); } catch (Throwable ignored) {}
        super.onDestroy();
    }

    @Override protected void onPause() {
        tick.removeCallbacks(ticker);
        if (parallax != null) parallax.stop();
        if (glass) GlassPageCapture.setActive(false);
        super.onPause();
    }

    private void applyTheme() {
        String t = LocaleHelper.theme(this);
        boolean dark;
        if ("dark".equals(t)) dark = true;
        else if ("light".equals(t)) dark = false;
        else dark = Palette.systemDark(this);
        setTheme(dark ? R.style.Theme_FGH_Dark : R.style.Theme_FGH_Light);
    }

    private String tr(String zh, String tw, String en) {
        return L10n.tr(this, zh, tw, en);
    }

    /** 给每一块登记一个锚点，顶部导航点它就能滚过去。 */
    private void anchor(String key, View v) {
        if (v == null) return;
        anchors.put(key, v);
    }

    /** 顶部固定导航：横向滚动的分类胶囊，玻璃 / 新春 / 薄荷各用自己的底。 */
    private View navStrip() {
        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        hs.setFillViewport(false);
        navBar = Ui.row(this);
        navBar.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6));
        if (glass) navBar.setBackground(GlassStyle.panel(this, 20));
        else if (SpringStyle.on(this)) navBar.setBackground(SpringStyle.panel(this, 20));
        else navBar.setBackground(Ui.bg(this, p.surface, 20));
        hs.addView(navBar, new android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        String[][] items = new String[][]{
                {"overview", tr("概况", "概況", "Overview")},
                {"users", tr("用户", "使用者", "Users")},
                {"titles", tr("称号", "稱號", "Titles")},
                {"announce", tr("公告", "公告", "Notice")},
                {"update", tr("更新", "更新", "Updates")},
                {"collections", tr("合集", "合集", "Collections")},
                {"health", tr("健康", "健康", "Health")},
                {"audit", tr("审计", "審計", "Audit")},
                {"account", tr("账号", "帳號", "Account")},
                {"table", tr("表格", "表格", "Table")}
        };
        for (final String[] it : items) {
            final TextView chip = Ui.tv(this, it[1], 12, p.textSub, true);
            chip.setSingleLine(true);
            chip.setPadding(Ui.dp(this, 12), Ui.dp(this, 7), Ui.dp(this, 12), Ui.dp(this, 7));
            chip.setBackground(chipBg(false));
            if (glass) GlassPages.legible(this, p, chip);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { jumpTo(it[0]); }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = Ui.dp(this, 6);
            navBar.addView(chip, lp);
            navChips.put(it[0], chip);
        }
        /* 一开始停在概况，先把第一片点亮，别让人看着一片全灰不知道自己在哪 */
        TextView first = navChips.get("overview");
        if (first != null) {
            first.setBackground(chipBg(true));
            first.setTextColor(p.dark ? 0xFF07130F : 0xFFFFFFFF);
        }
        return hs;
    }

    /** 视图在滚动内容里的纵向位置：块内容现在套了一层容器，不能只取 getTop。 */
    private int contentTop(View v) {
        int top = 0;
        View c = v;
        while (c != null && c != scroll) {
            top += c.getTop();
            android.view.ViewParent up = c.getParent();
            c = (up instanceof View) ? (View) up : null;
        }
        return top;
    }

    /** 等某一块建完再滚过去：最多等 4 秒，超时就直接滚到它现在的位置。 */
    private void waitThenJump(final String key, final int round) {
        if (scroll == null) return;
        scroll.postDelayed(new Runnable() {
            @Override public void run() {
                if (isFinishing()) return;
                if (secBuilt.contains(key) || round >= 32) {
                    jumpTo(key);
                } else {
                    waitThenJump(key, round + 1);
                }
            }
        }, 120L);
    }

    private android.graphics.drawable.Drawable chipBg(boolean on) {
        int base;
        if (on) base = p.primary;
        else if (SpringStyle.on(this)) base = 0x14C08A2E;
        else base = p.dark ? 0x1FFFFFFF : 0x0F000000;
        int pressed = Ui.mix(base, p.dark ? 0xFFFFFFFF : 0xFF000000, 0.18f);
        return Ui.stateBg(this, base, pressed, 16f);
    }

    /** 滚到某一块：留出导航条的高度，别让标题被压住。 */
    private void jumpTo(final String key) {
        /* 目标块还收着：点开它（会排队建），等这一块真建完再滚过去。 */
        if (secBody.containsKey(key) && !sectionOpen(key)) {
            toggleSection(key);
            waitThenJump(key, 0);
            return;
        }
        if (secBody.containsKey(key) && !secBuilt.contains(key)) {
            waitThenJump(key, 0);
            return;
        }
        final View v = anchors.get(key);
        if (v == null || scroll == null) return;
        final int offset = Ui.dp(this, 8) + (navBar != null ? navBar.getHeight() : 0);
        try {
            scroll.smoothScrollTo(0, Math.max(0, contentTop(v) - offset));
            for (java.util.Map.Entry<String, TextView> e : navChips.entrySet()) {
                boolean on = e.getKey().equals(key);
                e.getValue().setBackground(chipBg(on));
                e.getValue().setTextColor(on ? (p.dark ? 0xFF07130F : 0xFFFFFFFF) : p.textSub);
            }
        } catch (Throwable ignored) {
        }
    }

    private View build() {
        /* 管理层这一页故意不做玻璃：不开壁纸层、不开流光、不开视差、不做页面快照，卡片用实底。
           这一页控件上千，只要挂一层全屏折射或整页快照，滑两下就会把主线程吃满，
           然后就是系统弹「无响应」。宁可这一页朴素，也不要它卡。 */
        glass = false;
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
            /* 管理层这一页卡片太多：陀螺仪每帧都让每张玻璃卡重绘，滑一会儿就把主线程吃满。
               这里不要视差，玻璃照样有底色折射，只是不再跟着手抖。 */
            parallax = null;
        } else {
            parallax = null;
        }

        scroll = new BounceScrollView(this);
        scroll.setOnPull(new BounceScrollView.OnPull() {
            @Override public void onPull() {
                /* 管理层整页重建一次：概况、用户、健康、账号、称号、公告全部重新读云端 */
                Toast.makeText(MgmtActivity.this,
                        tr("正在刷新管理数据…", "正在重新整理管理資料…", "Refreshing management data…"),
                        Toast.LENGTH_SHORT).show();
                new android.os.Handler(getMainLooper()).postDelayed(new Runnable() {
                    @Override public void run() {
                        try { recreate(); } catch (Throwable ignored) {}
                    }
                }, 220);
            }
        });
        scroll.setFillViewport(true);
        scroll.setOnScrollChanged(new BounceScrollView.OnScrollChanged() {
            @Override public void onScroll(int y) {
                if (backTop != null) backTop.setVisibility(y > Ui.dp(MgmtActivity.this, 420)
                        ? View.VISIBLE : View.GONE);
            }
        });
        scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);
        if (glass) scroll.setTag(R.id.tag_glass_page_root, Boolean.TRUE);
        col = Ui.col(this);
        int pad = Ui.dp(this, glass ? 18 : 22);
        col.setPadding(pad + SystemBars.left(), Ui.dp(this, glass ? 14 : 18) + SystemBars.top(),
                pad + SystemBars.right(), Ui.dp(this, 28) + SystemBars.bottom());
        scroll.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        if (glass) {
            LinearLayout top = Ui.row(this);
            top.setGravity(Gravity.CENTER_VERTICAL);
            top.setBackground(GlassStyle.panel(this, 22));
            top.setPadding(Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 14), Ui.dp(this, 4));
            top.setMinimumHeight(Ui.dp(this, 50));
            TextView back = Ui.tv(this, "‹", 30, p.text, true);
            back.setGravity(Gravity.CENTER);
            back.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { finish(); }
            });
            top.addView(back, new LinearLayout.LayoutParams(Ui.dp(this, 38), Ui.dp(this, 44)));
            TextView title = Ui.tv(this, tr("管理层", "管理層", "Management"), 22, p.text, true);
            GlassPages.legible(this, p, title);
            top.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            col.addView(top);
            col.addView(Ui.spacer(this, 14));
        } else {
            TextView back = Ui.tv(this, "← " + tr("返回", "返回", "Back"), 13, p.textSub);
            back.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 12));
            back.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { finish(); }
            });
            col.addView(back);
            col.addView(Ui.tv(this, tr("管理层", "管理層", "Management"), 24, p.text, true));
            col.addView(Ui.spacer(this, 10));
        }

        /* 页面上不摆整串密钥：知道密钥的人少一个是一个，这里只显示掩码 */
        TextView who = Ui.tv(this, tr("本机管理员 · 已激活 · 密钥 ", "本機管理員 · 已啟用 · 金鑰 ",
                        "Admin on this device · active · key ")
                + Mgmt.maskedKey(this), 11, p.textSub);
        who.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 10));
        if (glass) GlassPages.legible(this, p, who);
        col.addView(who);

        section("overview", tr("概况", "概況", "Overview"), new Runnable() { @Override public void run() { buildOverview(); } });
        section("users", tr("用户", "使用者", "Users"), new Runnable() { @Override public void run() { buildUsers(); } });
        section("titles", tr("称号", "稱號", "Titles"), new Runnable() { @Override public void run() { buildGrant(); buildTitleCheck(); } });
        section("announce", tr("公告", "公告", "Notice"), new Runnable() { @Override public void run() { buildAnnounce(); } });
        section("update", tr("更新", "更新", "Updates"), new Runnable() { @Override public void run() { buildUpdate(); } });
        section("collections", tr("合集", "合集", "Collections"), new Runnable() { @Override public void run() { buildCollections(); } });
        section("health", tr("健康", "健康", "Health"), new Runnable() { @Override public void run() { buildHealth(); } });
        section("audit", tr("审计", "審計", "Audit"), new Runnable() { @Override public void run() { buildAudit(); } });
        section("account", tr("账号", "帳號", "Account"), new Runnable() { @Override public void run() { buildAccounts(); } });
        section("table", tr("表格", "表格", "Table"), new Runnable() { @Override public void run() { buildTable(); } });
        part("页脚", new Runnable() { @Override public void run() { buildFooter(); } });
        /* 首屏只建概况和用户；其余等用户点开再建 */
        part("概况", new Runnable() { @Override public void run() { if (!sectionOpen("overview")) toggleSection("overview"); } });
        part("用户", new Runnable() { @Override public void run() { if (!sectionOpen("users")) toggleSection("users"); } });

        /* 顶部导航 + 回到顶部：都是浮在内容上的，不参与滚动 */
        View nav = navStrip();
        if (nav != null) {
            FrameLayout.LayoutParams nlp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            nlp.gravity = Gravity.TOP;
            nlp.topMargin = SystemBars.top() + Ui.dp(this, 4);
            nlp.leftMargin = Ui.dp(this, glass ? 10 : 14);
            nlp.rightMargin = Ui.dp(this, glass ? 10 : 14);
            root.addView(nav, nlp);
            /* 内容顶部留出导航条的高度，否则第一块会被它压住 */
            int extra = Ui.dp(this, 58);
            col.setPadding(col.getPaddingLeft(), col.getPaddingTop() + extra,
                    col.getPaddingRight(), col.getPaddingBottom());
        }
        backTop = Ui.tv(this, "↑ " + tr("顶部", "頂部", "Top"), 11.5f,
                glass ? 0xFFFFFFFF : (p.dark ? 0xFF07130F : 0xFFFFFFFF), true);
        backTop.setGravity(Gravity.CENTER);
        backTop.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        backTop.setBackground(Ui.pressable(this, p, p.primary, 18f));
        backTop.setVisibility(View.GONE);
        backTop.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { scroll.smoothScrollTo(0, 0); } catch (Throwable ignored) {}
            }
        });
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.gravity = Gravity.BOTTOM | Gravity.END;
        blp.rightMargin = Ui.dp(this, 16) + SystemBars.right();
        blp.bottomMargin = Ui.dp(this, 20) + SystemBars.bottom();
        root.addView(backTop, blp);
        /* 整页滚动容器必须挂到根上，不然只有背景、什么都没有 */
        root.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        /* 导航条和「回到顶部」要压在滚动内容之上，否则手势全被 ScrollView 吃掉 */
        if (nav != null) nav.bringToFront();
        if (backTop != null) backTop.bringToFront();
        startParts();
        return root;
    }

    /** 概况：主软件下载人数、安装次数、在线、注册用户数。 */
    private void buildOverview() {
        View mark = new View(this);
        anchor("overview", mark);
        col.addView(mark);
        LinearLayout box = card();
        box.addView(sectionTitle(tr("概况", "概況", "Overview")));

        dlView = fixed("—");
        instView = fixed("—");
        onlineView = fixed("—");
        regView = fixed("—");
        photoView = fixed("—");
        revokedView = fixed("—");

        /* 四个关键数做成 2×2 数字格：一眼能扫完，不用一条条往下读长说明 */
        LinearLayout g1 = Ui.row(this);
        g1.addView(tile(tr("总下载", "總下載", "Downloads"), dlView), tileLp());
        g1.addView(Ui.hspacer(this, 8));
        g1.addView(tile(tr("总安装", "總安裝", "Installs"), instView), tileLp());
        box.addView(g1);
        LinearLayout g2 = Ui.row(this);
        g2.addView(tile(tr("当前在线", "當前在線", "Online now"), onlineView), tileLp());
        g2.addView(Ui.hspacer(this, 8));
        g2.addView(tile(tr("总用户（已注册）", "總使用者（已註冊）", "Registered"), regView), tileLp());
        box.addView(g2);
        LinearLayout g3 = Ui.row(this);
        g3.addView(tile(tr("开了精选图的用户", "開了精選圖的使用者", "With highlights"), photoView), tileLp());
        g3.addView(Ui.hspacer(this, 8));
        g3.addView(tile(tr("已注销（待清）", "已註銷（待清）", "Revoked (pending)"), revokedView), tileLp());
        box.addView(g3);

        TextView legend = Ui.tv(this, tr("下载 / 安装只算软件内检测更新那一路；在线看五分钟心跳；注册只算带注册标记的；精选图按各人目录里最新的发布算，"
                        + "老版本没上报的等下次发布会自动出现。",
                        "下載 / 安裝只算軟體內檢測更新那一路；線上看五分鐘心跳；註冊只算帶註冊標記的；精選圖按各人目錄裡最新的發布算，"
                                + "舊版本沒上報的等下次發布會自動出現。",
                        "Downloads/installs count in-app updates only. Online is a five-minute heartbeat. Registered counts entries with the flag. "
                                + "Highlights follow each person's latest publish; older builds appear after they publish again."),
                10.5f, p.textSub);
        legend.setPadding(0, Ui.dp(this, 8), 0, 0);
        legend.setLineSpacing(Ui.dp(this, 2), 1f);
        if (glass) GlassPages.legible(this, p, legend);
        box.addView(legend);

        unknownView = Ui.tv(this, "", 10.5f, p.textSub);
        unknownView.setPadding(0, Ui.dp(this, 6), 0, 0);
        if (glass) GlassPages.legible(this, p, unknownView);
        box.addView(unknownView);
        refreshCounts(CloudCard.loadUserCache(this));

        /* 在线明细：光看一个数字对不上时，这里能看到到底是谁、最后一次心跳是哪天几点 */
        box.addView(divider());
        TextView onTitle = Ui.tv(this, tr("在线的人（五分钟心跳）", "線上的人（五分鐘心跳）", "Online now (5-min heartbeat)"),
                12.5f, p.text, true);
        onTitle.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 4));
        if (glass) GlassPages.legible(this, p, onTitle);
        box.addView(onTitle);
        java.util.LinkedHashMap<String, Long> onTable = com.clearblue.furrygamehub.data.Online.table(this);
        long nowTs = System.currentTimeMillis();
        int onShown = 0;
        for (java.util.Map.Entry<String, Long> e : onTable.entrySet()) {
            long at = e.getValue() == null ? 0L : e.getValue();
            if (nowTs - at > 5L * 60 * 1000) continue;
            if (onShown >= 8) break;
            String oid = e.getKey();
            LinearLayout orow = Ui.row(this);
            orow.setGravity(Gravity.CENTER_VERTICAL);
            orow.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
            orow.addView(com.clearblue.furrygamehub.data.Online.dot(this, true));
            orow.addView(Ui.hspacer(this, 8));
            String ti = com.clearblue.furrygamehub.data.TitleStore.remote(this, oid);
            TextView nm = Ui.tv(this, oid, 12, p.text);
            orow.addView(nm, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            if (ti.length() > 0) {
                orow.addView(com.clearblue.furrygamehub.ui.TitleLook.chip(this, p, ti,
                        com.clearblue.furrygamehub.data.TitleStore.remoteStyle(this, oid)));
                orow.addView(Ui.hspacer(this, 6));
            }
            long ago = Math.max(0L, (nowTs - at) / 1000L);
            String rel = ago < 60 ? tr("刚刚", "剛剛", "just now")
                    : (ago / 60) + tr(" 分钟前", " 分鐘前", " min ago");
            orow.addView(Ui.tv(this, rel + "　" + com.clearblue.furrygamehub.data.When.stamp(at), 10.5f, p.textSub));
            box.addView(orow);
            onShown++;
        }
        if (onShown == 0) {
            TextView none = Ui.tv(this, tr("此刻没有别人的心跳；如果你自己在线，点一下上面「刷新」再看。",
                            "此刻沒有別人的心跳；如果你自己也在線，點一下上面「重新整理」再看。",
                            "No one else is heartbeating right now; if you are online, tap Refresh above."),
                    10.5f, p.textSub);
            none.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
            box.addView(none);
        }

        String ver = "";
        try {
            ver = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            ver += "（" + getPackageManager().getPackageInfo(getPackageName(), 0).versionCode + "）";
        } catch (Throwable ignored) {
        }
        TextView self = Ui.tv(this, tr("这台设备上装着 ", "這台裝置上裝著 ", "This device runs ")
                + ver, 11, p.textSub);
        self.setPadding(0, Ui.dp(this, 10), 0, 0);
        if (glass) GlassPages.legible(this, p, self);
        box.addView(self);

        LinearLayout noteRow = Ui.row(this);
        noteRow.setGravity(Gravity.CENTER_VERTICAL);
        noteRow.setPadding(0, Ui.dp(this, 10), 0, 0);
        noteSpin = new Spin(this, Spin.colorOf(this, p), 2.2f);
        noteRow.addView(noteSpin, new LinearLayout.LayoutParams(Ui.dp(this, 14), Ui.dp(this, 14)));
        noteView = Ui.tv(this, tr("正在汇总云端记录…", "正在彙整雲端記錄…", "Collecting cloud records…"),
                11, p.textSub);
        noteView.setPadding(Ui.dp(this, 8), 0, 0, 0);
        noteView.setLineSpacing(Ui.dp(this, 3), 1f);
        if (glass) GlassPages.legible(this, p, noteView);
        noteRow.addView(noteView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        box.addView(noteRow);

        /* 统计明细导出：每个账号下了几次、装了几次、最近一次什么时候，离线留档用 */
        TextView csvBtn = pill(tr("导出统计明细 CSV", "匯出統計明細 CSV", "Export stats CSV"), false);
        LinearLayout csvRow = Ui.row(this);
        csvRow.setGravity(Gravity.CENTER_VERTICAL);
        csvRow.setPadding(0, Ui.dp(this, 8), 0, 0);
        csvRow.addView(csvBtn);
        csvBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    JSONObject all = com.clearblue.furrygamehub.data.Stats.localAll(MgmtActivity.this);
                    Bg.run("mgmt", new Runnable() {
                        @Override public void run() {
                            String msg;
                            try {
                                java.io.File dir = new java.io.File(com.clearblue.furrygamehub.core.Storage.root(MgmtActivity.this), "导出");
                                if (!dir.exists()) dir.mkdirs();
                                String stamp = new java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.US)
                                        .format(new java.util.Date());
                                java.io.File out = new java.io.File(dir, "FGH-统计明细-" + stamp + ".csv");
                                java.io.OutputStreamWriter w = new java.io.OutputStreamWriter(
                                        new java.io.FileOutputStream(out, false), "UTF-8");
                                w.write("id,dlc,inst,dev,at\n");
                                java.util.Iterator<String> it = all.keys();
                                int n = 0;
                                while (it.hasNext()) {
                                    String id = it.next();
                                    JSONObject one = all.optJSONObject(id);
                                    if (one == null) continue;
                                    w.write(q(id) + "," + one.optInt("dlc", 0) + ","
                                            + one.optInt("inst", 0) + "," + q(one.optString("dev", ""))
                                            + "," + one.optLong("at", 0L) + "\n");
                                    n++;
                                }
                                w.close();
                                msg = tr("已导出 " + n + " 条到 ", "已匯出 " + n + " 條到 ", "Exported " + n + " rows to ")
                                        + out.getAbsolutePath();
                            } catch (Throwable t) {
                                msg = tr("导出失败：", "匯出失敗：", "Export failed: ") + t.getMessage();
                            }
                            final String m = msg;
                            runOnUiThread(new Runnable() {
                                @Override public void run() {
                                    Toast.makeText(MgmtActivity.this, m, Toast.LENGTH_LONG).show();
                                }
                            });
                        }
                    });
                } catch (Throwable t) {
                    Toast.makeText(MgmtActivity.this, tr("导出失败", "匯出失敗", "Export failed"),
                            Toast.LENGTH_SHORT).show();
                }
            }
        });
        box.addView(csvRow);

        box.addView(divider());
        box.addView(wmRow());
        col.addView(box);
        col.addView(Ui.spacer(this, 12));
        /* 统计那一轮再晚一点：进来先把页面交出去，别一开始就三件事一起抢 */
        new android.os.Handler(getMainLooper()).postDelayed(new Runnable() {
            @Override public void run() {
                try { if (!isFinishing()) loadStats(); } catch (Throwable ignored) {}
            }
        }, 1500L);
    }

    /** 管理层统一开关精选图水印：发一条保留消息，所有人打开软件都会读到。 */
    private View wmRow() {
        LinearLayout r = Ui.row(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 2));
        if (!glass) {
            int tint = SpringStyle.on(this) ? 0x1FC08A2E : (p.dark ? 0x22FFFFFF : 0x1416B98C);
            r.setBackground(Ui.pressTint(this, 12f, tint));
        }
        LinearLayout txt = Ui.col(this);
        txt.addView(Ui.tv(this, tr("精选图统一水印", "精選圖統一浮水印", "Enforce highlight watermark"),
                13.5f, p.text, true));
        TextView sub = Ui.tv(this, tr("打开后所有人都按双角水印处理，个人设置改不了",
                        "打開後所有人都按雙角浮水印處理，個人設定改不了",
                        "When on, everyone uses the two-corner watermark and cannot change it"),
                10.5f, p.textSub);
        sub.setPadding(0, Ui.dp(this, 2), 0, 0);
        txt.addView(sub);
        r.addView(txt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        boolean on = PhotoStore.forced(this);
        final TextView state = Ui.tv(this, on ? tr("已开启", "已開啟", "On") : tr("已关闭", "已關閉", "Off"),
                11.5f, on ? p.primary : p.textSub, true);
        state.setPadding(Ui.dp(this, 8), Ui.dp(this, 4), 0, Ui.dp(this, 4));
        r.addView(state);
        r.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                final boolean next = !PhotoStore.forced(MgmtActivity.this);
                PhotoStore.setForced(MgmtActivity.this, next);
                setSpinText(state, next ? tr("已开启", "已開啟", "On") : tr("已关闭", "已關閉", "Off"));
                state.setTextColor(next ? p.primary : p.textSub);
                CloudCard.publishWm(MgmtActivity.this, next, new CloudCard.Done() {
                    @Override public void ok(String msg) {
                        Toast.makeText(MgmtActivity.this, tr("已下发到云端", "已下發到雲端", "Pushed to cloud"),
                                Toast.LENGTH_SHORT).show();
                    }
                    @Override public void fail(String msg) {
                        Toast.makeText(MgmtActivity.this, tr("云端没连上，本机先生效，下次再发",
                                        "雲端沒連上，本機先生效，下次再發",
                                        "Cloud unreachable: applied locally, will retry"),
                                Toast.LENGTH_LONG).show();
                    }
                });
            }
        });
        Ui.glassPress(this, r);
        return r;
    }

    private TextView dlView;
    private TextView instView;
    private TextView noteView;
    private Spin noteSpin;

    private TextView fixed(String v) {
        TextView t = Ui.tv(this, v, 20, p.primary, true);
        if (glass) GlassPages.legible(this, p, t);
        return t;
    }

    /** 本机先算一遍，云端那些条目拿到再合并刷新。 */
    private void loadStats() {
        /* 打开管理层就先对一次账：云端被清了会把本地那份补上去，云端更新就拉下来 */
        Stats.restore(this);
        /* 只在过期时才整轮对账：以前每次打开管理层都跑一遍完整对账（又一轮八台服务器），
           跟用户目录那轮叠在一起，后台线程把 CPU 抢光，主线程连滑动都排不进去 */
        Stats.syncCloudIfDue(this);
        JSONObject local = Stats.localAll(this);
        applyStats(local, false);
        Bg.run("mgmt", new Runnable() {
            @Override public void run() {
                final JSONArray cloud = CloudCard.fetchAllStats(MgmtActivity.this);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        JSONObject merged = Stats.localAll(MgmtActivity.this);
                        try {
                            for (int i = 0; i < cloud.length(); i++) {
                                JSONObject o = cloud.optJSONObject(i);
                                if (o == null) continue;
                                String id = o.optString("id", "");
                                if (id.length() == 0) continue;
                                JSONObject one = merged.optJSONObject(id);
                                int instC = o.optInt("inst", 0);
                                int dlcC = o.optInt("dlc", o.optInt("dl", 0));
                                if (one == null) {
                                    one = new JSONObject();
                                    one.put("id", id);
                                    one.put("dlc", dlcC);
                                    one.put("inst", instC);
                                    merged.put(id, one);
                                } else {
                                    /* 两边取大的：本机下了三次、云端只记两次时不能少算 */
                                    one.put("dlc", Math.max(one.optInt("dlc", 0), dlcC));
                                    one.put("inst", Math.max(one.optInt("inst", 0), instC));
                                }
                            }
                        } catch (Throwable t) {
                            AppLog.add("mgmt-stats", String.valueOf(t));
                        }
                        applyStats(merged, cloud.length() > 0);
                    }
                });
            }
        });
    }

    private void applyStats(JSONObject all, boolean cloudOk) {
        long downloads = 0;
        long installs = 0;
        java.util.HashSet<String> devs = new java.util.HashSet<>();
        java.util.Iterator<String> it = all.keys();
        while (it.hasNext()) {
            JSONObject o = all.optJSONObject(it.next());
            if (o == null) continue;
            String dv = o.optString("dev", "");
            if (dv.length() > 0) devs.add(dv);
            downloads += Math.max(0, o.optInt("dlc", o.optInt("dl", 0)));
            installs += Math.max(0, o.optInt("inst", 0));
        }
        if (dlView != null) dlView.setText(String.valueOf(downloads));
        if (instView != null) instView.setText(String.valueOf(installs));
        if (noteSpin != null) noteSpin.setVisibility(View.GONE);
        if (noteView != null) {
            noteView.setText((cloudOk
                    ? tr("已合并云端记录 · ", "已合併雲端記錄 · ", "Cloud records merged · ")
                    : tr("这次只算到本机记录（云端没连上）· ", "這次只算到本機記錄（雲端沒連上）· ",
                    "Local records only this time (cloud unreachable) · "))
                    + tr("本机：下载 ", "本機：下載 ", "this device: downloads ")
                    + Stats.downloads(this)
                    + tr(" · 安装 ", " · 安裝 ", " · installs ") + Stats.installed(this)
                    + tr(" 次。只统计软件内检测更新的下载与安装，应用库里的下载不算。",
                    " 次。只統計軟體內檢測更新的下載與安裝，應用庫裡的下載不算。",
                    " installs. Only in-app updater downloads and installs count; library downloads do not.")
                    + (devs.isEmpty() ? "" : tr(" · 上去过云的设备 " + devs.size() + " 台",
                    " · 上去過雲的裝置 " + devs.size() + " 台",
                    " · " + devs.size() + " devices reported to the cloud")));
        }
    }

    /** 目录里还算「活人」的条数：注销掉的不计。 */
    private static int aliveCount(JSONArray users) {
        int n = 0;
        for (int i = 0; users != null && i < users.length(); i++) {
            JSONObject o = users.optJSONObject(i);
            if (o == null) continue;
            if (o.optInt("kl", 0) == 1 || o.optInt("tomb", 0) == 1) continue;
            n++;
        }
        return n;
    }

    private TextView onlineView;
    private TextView regView;
    private TextView unknownView;
    private TextView photoView;
    /** 已注销：账本里还留着、等管理层手动清的那些号。 */
    private TextView revokedView;

    /** 在线 / 已注册 / 无标记三个数都从同一份目录算，刷新列表后要跟着重算，别让概况停在旧数上。 */
    private void refreshCounts(JSONArray users) {
        int reg = 0, unknown = 0;
        /* 在线不再按「20 分钟内有上传」估，而是看五分钟心跳表 */
        int online = com.clearblue.furrygamehub.data.Online.count(this);
        for (int i = 0; users != null && i < users.length(); i++) {
            JSONObject o = users.optJSONObject(i);
            if (o == null) continue;
            /* 已注销的号（kl/tomb）不算人：注销了就不该再占一个名额 */
            if (o.optInt("kl", 0) == 1 || o.optInt("tomb", 0) == 1) continue;
            int rg = o.optInt("rg", -1);
            if (rg == 1) reg++;
            else if (rg < 0) unknown++;
        }
        int withPhoto = 0;
        for (int i = 0; users != null && i < users.length(); i++) {
            JSONObject o = users.optJSONObject(i);
            if (o == null) continue;
            if (o.optInt("kl", 0) == 1 || o.optInt("tomb", 0) == 1) continue;
            /* 开没开看 ph，几张看 phn：只要开了就算一个人，哪怕一张还没传 */
            if (o.optInt("ph", 0) > 0 || o.optInt("phn", 0) > 0) withPhoto++;
        }
        int revoked = 0;
        for (int i = 0; users != null && i < users.length(); i++) {
            JSONObject o = users.optJSONObject(i);
            if (o == null) continue;
            if (o.optInt("kl", 0) == 1 || o.optInt("tomb", 0) == 1 || o.optInt("del", 0) == 1) revoked++;
        }
        if (revokedView != null) revokedView.setText(String.valueOf(revoked));
        if (photoView != null) photoView.setText(String.valueOf(withPhoto));
        if (onlineView != null) onlineView.setText(String.valueOf(online));
        if (regView != null) regView.setText(String.valueOf(reg));
        if (unknownView != null) {
            if (unknown > 0) {
                unknownView.setText(tr("另有 ", "另有 ", "") + unknown
                        + tr(" 位旧版本用户没有注册标记，未计入；他们下次上传后就带上了",
                        " 位舊版使用者沒有註冊標記，未計入；他們下次上傳後就帶上了",
                        " older entries without the flag are left out until they publish again"));
            } else {
                unknownView.setText("");
            }
        }
    }

    /** 用户列表：云端目录里所有人，能直接看着名字发称号，不用去记 ID。 */
    private void buildUsers() {
        View mark = new View(this);
        anchor("users", mark);
        col.addView(mark);
        LinearLayout box = card();
        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = sectionTitle(tr("用户列表", "使用者列表", "Users"));
        head.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final TextView refresh = pill(tr("刷新", "重新整理", "Refresh"), false);
        head.addView(refresh);
        TextView batch = pill(tr("批量", "批量", "Batch"), false);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.leftMargin = Ui.dp(this, 6);
        head.addView(batch, blp);
        batch.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { batchTitle(); }
        });
        box.addView(head);

        LinearLayout dirRow = Ui.row(this);
        dirRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        dirRow.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 6));
        final Spin dirSpin = new Spin(this, Spin.colorOf(this, p), 2.2f);
        dirSpin.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 14), Ui.dp(this, 14)));
        dirRow.addView(dirSpin);
        final TextView state = Ui.tv(this, tr("正在读云端目录…", "正在讀雲端目錄…", "Reading the cloud directory…"),
                11, p.textSub);
        state.setPadding(Ui.dp(this, 8), 0, 0, 0);
        dirRow.addView(state, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        box.addView(dirRow);
        /* 状态行下面补一句操作说明，免得没人知道点名字能看名片 */
        TextView hintRow = Ui.tv(this, tr("点名字或头像看对方名片，点右边的按钮发称号",
                        "點名字或頭像看對方名片，點右邊的按鈕發稱號",
                        "Tap a name or avatar to open their card; tap the button to grant a title"),
                11, p.textSub);
        hintRow.setPadding(0, 0, 0, Ui.dp(this, 4));
        if (glass) GlassPages.legible(this, p, hintRow);
        box.addView(hintRow);
        if (glass) GlassPages.legible(this, p, state);

        /* 即时筛选：人一多翻起来费劲，按名字或 ID 直接缩小列表，不打乱原有分组 */
        LinearLayout findRow = Ui.row(this);
        findRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        findRow.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
        findRow.setBackground(Ui.pressable(this, p, p.dark ? 0x14FFFFFF : 0x0A000000, 12f));
        findRow.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6));
        userSearch = input(userQuery, tr("搜名字或 ID", "搜名字或 ID", "Name or ID"));
        userSearch.setSingleLine(true);
        userSearch.setInputType(InputType.TYPE_CLASS_TEXT);
        userSearch.setTextSize(12.5f);
        try {
            userSearch.addTextChangedListener(new android.text.TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
                @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
                @Override public void afterTextChanged(android.text.Editable e) {
                    userQuery = e == null ? "" : e.toString().trim();
                    renderUsers(usersBox, lastUsers);
                    paintUserCount();
                }
            });
        } catch (Throwable ignored) {
        }
        findRow.addView(userSearch, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final TextView onlyOn = pill(tr("只看在线", "只看線上", "Online only"), false);
        onlyOn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                userOnlyOnline = !userOnlyOnline;
                onlyOn.setTextColor(userOnlyOnline ? p.primary : p.textSub);
                onlyOn.setBackground(chipBg(userOnlyOnline));
                renderUsers(usersBox, lastUsers);
                paintUserCount();
            }
        });
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        olp.leftMargin = Ui.dp(this, 6);
        findRow.addView(onlyOn, olp);
        TextView clear = pill("×", false);
        clear.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                userQuery = "";
                if (userSearch != null) userSearch.setText("");
            }
        });
        LinearLayout.LayoutParams clp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp2.leftMargin = Ui.dp(this, 6);
        findRow.addView(clear, clp2);
        box.addView(findRow);

        userCountView = Ui.tv(this, "", 11, p.textSub);
        userCountView.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 2));
        if (glass) GlassPages.legible(this, p, userCountView);
        box.addView(userCountView);

        final LinearLayout list = Ui.col(this);
        usersBox = list;
        box.addView(list);
        col.addView(box);
        col.addView(Ui.spacer(this, 12));

        final Runnable[] load = new Runnable[1];
        load[0] = new Runnable() {
            @Override public void run() {
                refresh.setEnabled(false);
                setSpinText(state, tr("正在读云端目录…", "正在讀雲端目錄…", "Reading the cloud directory…"));
                CloudCard.mqListUsers(MgmtActivity.this, 0, new CloudCard.ListDone() {
                    @Override public void ok(final JSONArray users) {
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                refresh.setEnabled(true);
                                renderUsers(list, users);
                                refreshCounts(users);
                                setSpinText(state, tr("共 ", "共 ", "") + aliveCount(users)
                                        + tr(" 位（本机快照 + 云端合并）", " 位（本機快照 + 雲端合併）",
                                        " people (local snapshot merged with cloud)"));
                            }
                        });
                    }
                    @Override public void fail(final String msg) {
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                refresh.setEnabled(true);
                                setSpinText(state, tr("云端没连上：", "雲端沒連上：", "Cloud unreachable: ") + msg);
                                JSONArray cache = CloudCard.loadUserCache(MgmtActivity.this);
                                renderUsers(list, cache);
                                refreshCounts(cache);
                            }
                        });
                    }
                    @Override public void note(final String text) {
                    }
                    @Override public void status(final String text, final int kind) {
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                if (text != null && text.length() > 0 && state != null) setSpinText(state, text);
                            }
                        });
                    }
                });
            }
        };
        refresh.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { load[0].run(); }
        });

        /* 先拿本机快照铺一遍，不用等网络 */
        renderUsers(list, CloudCard.loadUserCache(this));
        /* 云端那一轮晚半秒再起：刚进来的头一屏留给滑动，别让握手和解析跟手指抢主线程 */
        new android.os.Handler(getMainLooper()).postDelayed(new Runnable() {
            @Override public void run() {
                try { if (load[0] != null && !isFinishing()) load[0].run(); } catch (Throwable ignored) {}
            }
        }, 600L);
    }

    /** 批量发称号：勾人 + 填一条称号，一次发完；失败的单独列出来。 */
    private void batchTitle() {
        final JSONArray all = lastUsers == null ? CloudCard.loadUserCache(this) : lastUsers;
        if (all == null || all.length() == 0) {
            Toast.makeText(this, tr("还没有用户可发", "還沒有使用者可發", "No users yet"), Toast.LENGTH_SHORT).show();
            return;
        }
        final android.app.Dialog[] hold = new android.app.Dialog[1];
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, tr("批量发称号", "批量發稱號", "Grant in bulk")));
        body.addView(Sheet.note(this, p, tr("勾上要给称号的人，填一条称号，一次发完。原来有称号的会被这条替换。",
                "勾上要給稱號的人，填一條稱號，一次發完。原來有稱號的會被這條替換。",
                "Tick who gets it, type one title, send once. Existing titles are replaced.")));

        final java.util.List<String> ids = new java.util.ArrayList<String>();
        final java.util.List<android.widget.CheckBox> boxes = new java.util.ArrayList<android.widget.CheckBox>();
        LinearLayout scrollWrap = Ui.col(this);
        android.widget.ScrollView sv = new android.widget.ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        for (int i = 0; i < all.length(); i++) {
            JSONObject o = all.optJSONObject(i);
            if (o == null) continue;
            final String id = o.optString("id", "");
            if (id.length() == 0) continue;
            /* 已注销 / 已清干净的号不再出现在批量名单里 */
            if (o.optInt("kl", 0) == 1 || o.optInt("tomb", 0) == 1 || o.optInt("del", 0) == 1) continue;
            String n = o.optString("n", "");
            if (n.length() == 0 || n.equals(id)) n = id;
            android.widget.CheckBox cb = new android.widget.CheckBox(this);
            cb.setText(n + "  ·  " + id);
            cb.setTextSize(12);
            cb.setTextColor(p.text);
            try { cb.setButtonTintList(android.content.res.ColorStateList.valueOf(p.primary)); } catch (Throwable ignored) {}
            scrollWrap.addView(cb);
            ids.add(id);
            boxes.add(cb);
        }
        sv.addView(scrollWrap);
        body.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 210)));

        final EditText field = input("", tr("称号，比如「官方」", "稱號，比如「官方」", "Title, e.g. 官方"));
        field.setSingleLine(true);
        body.addView(field, wrapLp());

        /* 批量发也支持有效期：一次给一批人同一个到期时间 */
        final long[] bExp = new long[]{0L};
        FlowLayout bExpRow = new FlowLayout(this, Ui.dp(this, 8), Ui.dp(this, 8));
        bExpRow.setPadding(0, Ui.dp(this, 8), 0, 0);
        final long[] bDays = new long[]{0L, 7L, 30L, 90L};
        final String[] bNames = {tr("永久", "永久", "Forever"), tr("7 天", "7 天", "7 days"),
                tr("30 天", "30 天", "30 days"), tr("90 天", "90 天", "90 days")};
        final java.util.List<TextView> bChips = new java.util.ArrayList<TextView>();
        for (int i = 0; i < bDays.length; i++) {
            final int bi = i;
            TextView c = pill(bi == 0 ? "✓ " + bNames[bi] : bNames[bi], bi == 0);
            c.setTextSize(11f);
            c.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    bExp[0] = bDays[bi] == 0L ? 0L : System.currentTimeMillis() + bDays[bi] * 86400000L;
                    for (int k = 0; k < bChips.size(); k++) {
                        bChips.get(k).setText(k == bi ? "✓ " + bNames[k] : bNames[k]);
                    }
                }
            });
            bChips.add(c);
            bExpRow.addView(c);
        }
        body.addView(bExpRow);

        final TextView out = Ui.tv(this, "", 11.5f, p.textSub);
        out.setPadding(0, Ui.dp(this, 8), 0, 0);
        body.addView(out);

        LinearLayout btns = Ui.row(this);
        btns.setGravity(Gravity.CENTER_VERTICAL);
        TextView send = pill(tr("发给勾选的人", "發給勾選的人", "Send to ticked"), true);
        send.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String t = com.clearblue.furrygamehub.data.TitleStore.clean(
                        field.getText() == null ? "" : field.getText().toString());
                if (t.length() == 0) {
                    Toast.makeText(MgmtActivity.this, tr("先填一条称号", "先填一條稱號", "Type a title first"),
                            Toast.LENGTH_SHORT).show();
                    return;
                }
                int picked = 0;
                final java.util.List<String> targets = new java.util.ArrayList<String>();
                for (int i = 0; i < boxes.size(); i++) {
                    if (boxes.get(i).isChecked()) {
                        picked++;
                        targets.add(ids.get(i));
                    }
                }
                if (picked == 0) {
                    Toast.makeText(MgmtActivity.this, tr("至少勾一个人", "至少勾一個人", "Tick at least one person"),
                            Toast.LENGTH_SHORT).show();
                    return;
                }
                out.setText(tr("正在发…", "正在發…", "Sending…"));
                final int[] def = lastLook(MgmtActivity.this);
                final int[] done = new int[]{0};
                final int[] bad = new int[]{0};
                for (final String id : targets) {
                    final String one = id;
                    try {
                        com.clearblue.furrygamehub.data.TitleStore.put(MgmtActivity.this, id, t, def, bExp[0]);
                    } catch (Throwable ignored) {}
                    CloudCard.publishTitle(MgmtActivity.this, id, t, def, bExp[0], new CloudCard.Done() {
                        @Override public void ok(String m) {
                            Audit.note(MgmtActivity.this, Audit.GRANT, one,
                                    tr("批量发放 · 称号=", "批量發放 · 稱號=", "Batch · title=") + t
                                            + " · " + TitleLook.pack(def));
                            tickOne(true);
                        }
                        @Override public void fail(String m) { tickOne(false); }

                        private void tickOne(boolean good) {
                            synchronized (done) {
                                done[0]++;
                                if (!good) bad[0]++;
                                final String txt = tr("已发 ", "已發 ", "Sent ") + done[0] + "/" + targets.size()
                                        + (bad[0] > 0 ? tr("，失败 ", "，失敗 ", ", failed ") + bad[0] : "");
                                runOnUiThread(new Runnable() {
                                    @Override public void run() {
                                        out.setText(txt);
                                        if (done[0] == targets.size()) refreshUsers();
                                    }
                                });
                            }
                            if (!good) {
                                runOnUiThread(new Runnable() {
                                    @Override public void run() {
                                        if (out.getText().toString().indexOf(one) < 0) {
                                            out.setText(out.getText() + tr(" · ", " · ", " · ") + one);
                                        }
                                    }
                                });
                            }
                        }
                    });
                }
            }
        });
        btns.addView(send);
        btns.addView(Ui.hspacer(this, 8));
        /* 批量撤销：勾谁撤谁，不用一个一个点 */
        TextView revokeSel = pill(tr("撤销勾选的人", "撤銷勾選的人", "Revoke ticked"), false);
        revokeSel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                final java.util.List<String> targets = new java.util.ArrayList<String>();
                for (int i = 0; i < boxes.size(); i++) {
                    if (boxes.get(i).isChecked()) targets.add(ids.get(i));
                }
                if (targets.isEmpty()) {
                    Toast.makeText(MgmtActivity.this, tr("至少勾一个人", "至少勾一個人", "Tick at least one person"),
                            Toast.LENGTH_SHORT).show();
                    return;
                }
                revokeSel.setEnabled(false);
                out.setText(tr("正在撤销…", "正在撤銷…", "Revoking…"));
                /* 逐个发要等云端回调，放在后台线程串着走；主线程只负责改字，不然勾十个人界面就冻住 */
                final java.util.List<String> seq = new java.util.ArrayList<String>(targets);
                Bg.run("mgmt", new Runnable() {
                    @Override public void run() {
                        int bad = 0;
                        for (int n = 0; n < seq.size(); n++) {
                            final String one = seq.get(n);
                            try { TitleStore.forget(MgmtActivity.this, one); } catch (Throwable ignored) {}
                            final Object lock = new Object();
                            final boolean[] ok = new boolean[]{false};
                            final String[] msg = new String[]{""};
                            CloudCard.publishTitle(MgmtActivity.this, one, "", new CloudCard.Done() {
                                @Override public void ok(String m) { synchronized (lock) { ok[0] = true; lock.notifyAll(); } }
                                @Override public void fail(String m) { synchronized (lock) { msg[0] = m; lock.notifyAll(); } }
                            });
                            synchronized (lock) {
                                try { lock.wait(10000L); } catch (Throwable ignored) {}
                            }
                            final boolean good = ok[0];
                            if (!good) bad++;
                            final int num = n + 1;
                            final int badNow = bad;
                            final boolean last = (num == seq.size());
                            runOnUiThread(new Runnable() {
                                @Override public void run() {
                                    String txt = tr("已撤 ", "已撤 ", "Revoked ") + num + "/" + seq.size()
                                            + (badNow > 0 ? tr("，失败 ", "，失敗 ", ", failed ") + badNow : "");
                                    if (!good) txt = txt + tr(" · ", " · ", " · ") + one;
                                    out.setText(txt);
                                    if (good) {
                                        Audit.note(MgmtActivity.this, Audit.REVOKE, one,
                                                tr("批量撤销 · 空载荷", "批量撤銷 · 空載荷", "Batch revoke · empty payload"));
                                    } else {
                                        Audit.note(MgmtActivity.this, Audit.REVOKE, one,
                                                tr("批量撤销失败 · 云端没回应", "批量撤銷失敗 · 雲端沒回應",
                                                        "Batch revoke failed · cloud silent"));
                                    }
                                    if (last) {
                                        revokeSel.setEnabled(true);
                                        refreshUsers();
                                    }
                                }
                            });
                        }
                    }
                });
            }
        });
        btns.addView(revokeSel);
        btns.addView(Ui.hspacer(this, 8));
        TextView close = pill(tr("关闭", "關閉", "Close"), false);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (hold[0] != null) hold[0].dismiss();
            }
        });
        btns.addView(close);
        body.addView(btns);
        hold[0] = Sheet.show(this, p, body);
    }

    private LinearLayout usersBox;
    private JSONArray lastUsers;
    /** 上次画出来的目录指纹：五分钟定时器回来时目录没变就不重画，省掉一批头像解码。 */
    private long lastUsersSig = Long.MIN_VALUE;

    /** 发完称号就地重画这一块，不整页 recreate：不然往下翻着给人发称号会一次次弹回顶部。 */
    /** 上次重建名单的时间：焦点回来、云端回调、定时器可能同时到，别连着画好几遍。 */
    private long lastUsersPaintAt;

    private void refreshUsers() {
        if (usersBox == null) return;
        if (usersSig(lastUsers) == lastUsersSig) return;
        long now = android.os.SystemClock.uptimeMillis();
        /* 800ms 内已经画过就不再画：名单重建要解码头像，连着来几次就是明显掉帧 */
        if (now - lastUsersPaintAt < 800L) return;
        lastUsersPaintAt = now;
        renderUsers(usersBox, lastUsers);
    }

    private static long usersSig(JSONArray users) {
        long sig = 17;
        for (int i = 0; users != null && i < users.length(); i++) {
            JSONObject o = users.optJSONObject(i);
            if (o == null) continue;
            sig = sig * 31 + o.optLong("at", 0L);
            sig = sig * 31 + o.optInt("kl", 0) + o.optInt("tomb", 0);
            sig = sig * 31 + o.optString("ti", "").hashCode();
        }
        return sig;
    }

    /** 筛选结果数量：让人一眼知道「筛掉了几个」，而不是以为列表坏了。 */
    private void paintUserCount() {
        if (userCountView == null) return;
        int total = 0, shown = 0;
        String q = userQuery == null ? "" : userQuery.toLowerCase(java.util.Locale.ROOT);
        for (int i = 0; lastUsers != null && i < lastUsers.length(); i++) {
            JSONObject o = lastUsers.optJSONObject(i);
            if (o == null || o.optString("id", "").length() == 0) continue;
            if (o.optInt("del", 0) == 1) continue;
            if (o.optInt("kl", 0) == 1 || o.optInt("tomb", 0) == 1) continue;
            total++;
            boolean hit = q.length() == 0 || o.optString("n", "").toLowerCase(java.util.Locale.ROOT).contains(q)
                    || o.optString("id", "").toLowerCase(java.util.Locale.ROOT).contains(q);
            if (hit && userOnlyOnline) hit = com.clearblue.furrygamehub.data.Online.isOnline(this, o.optString("id", ""));
            if (hit) shown++;
        }
        userCountView.setText(q.length() == 0
                ? tr("共 ", "共 ", "") + total + tr(" 位", " 位", " people")
                : tr("筛选出 ", "篩選出 ", "") + shown + tr(" / 共 ", " / 共 ", " of ") + total
                  + tr(" 位", " 位", " people"));
    }

    private void renderUsers(LinearLayout list, JSONArray users) {
        list.removeAllViews();
        lastUsers = users;
        lastUsersSig = usersSig(users);
        if (users == null || users.length() == 0) {
            TextView empty = Ui.tv(this, tr("还没有人上传过名片", "還沒有人上傳過名片", "Nobody has published a card yet"),
                    12, p.textSub);
            empty.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 4));
            list.addView(empty);
            return;
        }
        java.util.List<JSONObject> rows = new java.util.ArrayList<JSONObject>();
        String q = userQuery == null ? "" : userQuery.toLowerCase(java.util.Locale.ROOT);
        for (int i = 0; i < users.length(); i++) {
            JSONObject o = users.optJSONObject(i);
            if (o == null || o.optString("id", "").length() == 0) continue;
            /* del=1：管理层已经清干净的号，列表里不再出现 */
            if (o.optInt("del", 0) == 1) continue;
            /* 已注销的号只在「已注销用户」页里处理，普通用户列表不再混进来 */
            if (o.optInt("kl", 0) == 1 || o.optInt("tomb", 0) == 1) continue;
            if (q.length() > 0) {
                String n0 = o.optString("n", "");
                if (!n0.toLowerCase(java.util.Locale.ROOT).contains(q)
                        && !o.optString("id", "").toLowerCase(java.util.Locale.ROOT).contains(q)) continue;
            }
            if (userOnlyOnline && !com.clearblue.furrygamehub.data.Online.isOnline(this, o.optString("id", ""))) continue;
            rows.add(o);
        }
        paintUserCount();
        java.util.Collections.sort(rows, new java.util.Comparator<JSONObject>() {
            @Override public int compare(JSONObject x, JSONObject y) {
                long a = x.optLong("at", 0L), b = y.optLong("at", 0L);
                return a == b ? 0 : (a < b ? 1 : -1);
            }
        });
        final int totalRows = rows.size();
        pendingRowsList = rows;
        pendingList = list;
        pendingCursor = 0;
        pendingSplit = totalRows > 40;
        pendingView = null;
        /* 超过 40 人时分批挂行：一次往主线程塞三百个 View、每行还要解头像，那几百毫秒空白
           在手上就是「点了一下没反应」。分批时底部显示进度，不会看见空列表。 */
        if (pendingSplit) {
            pendingView = Ui.tv(this, "", 11, p.textSub);
            pendingView.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
            list.addView(pendingView);
        }
        renderStep();
    }

    private java.util.List<JSONObject> pendingRowsList;
    private LinearLayout pendingList;
    private int pendingCursor;
    private boolean pendingSplit;
    private TextView pendingView;

    /** 分批把用户行挂到列表里，每批 10 行、间隔 12ms，让主线程能喘口气。 */
    private void renderStep() {
        if (isFinishing() || pendingList == null || pendingRowsList == null) return;
        final java.util.List<JSONObject> rows = pendingRowsList;
        int totalRows = rows.size();
        int end = pendingSplit ? Math.min(pendingCursor + 10, totalRows) : totalRows;
        for (int i = pendingCursor; i < end; i++) {
                JSONObject o = rows.get(i);
                final String id = o.optString("id", "");
                if (i > 0) pendingList.addView(divider());
                String name = o.optString("n", "");
                if (name.length() == 0 || name.equals(id)) name = id;
                /* 目录里那一条是云端真身：撤销之后 ti 会被删掉，这里要优先听它的 */
                String local = TitleStore.indexTi(o);
                if (local.length() == 0) local = TitleStore.get(this, id);
                String ti = local.length() > 0 ? local : TitleStore.remote(this, id);
                int[] look;
                if (local.length() > 0) look = TitleStore.style(this, id);
                else if (ti.length() > 0) look = TitleStore.remoteStyle(this, id);
                else {
                    ti = TitleStore.indexTi(o);
                    look = TitleLook.unpack(o.optString("ts", ""));
                }

                LinearLayout r = Ui.row(this);
                r.setGravity(Gravity.CENTER_VERTICAL);
                r.setPadding(Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8));
                if (ti.length() == 0) look = TitleLook.plain();
                /* 整行可点、按下有底色变化：以前只有名字和头像能点，点空白没反应 */
                if (glass && rows.size() <= 40) r.setBackground(GlassStyle.row(this, p.primary));
                else {
                    int tint = SpringStyle.on(this) ? 0x22C08A2E : (p.dark ? 0x26FFFFFF : 0x1A16B98C);
                    r.setBackground(Ui.pressTint(this, 12f, tint));
                }
                r.setClickable(true);
                r.setFocusable(true);
                int px = Ui.dp(this, 50);
                ImageView av = new ImageView(this);
                Bitmap bmp = decodeAvatar(o.optString("a", ""));
                Bitmap base = bmp != null ? bmp
                        : com.clearblue.furrygamehub.ui.DefaultAvatar.bitmap(px,
                        com.clearblue.furrygamehub.ui.DefaultAvatar.tintFor(id));
                av.setImageBitmap(TitleLook.avatar(base, px, look, ti.length() > 0));
                r.addView(av, new LinearLayout.LayoutParams(px, px));
                r.addView(Ui.hspacer(this, 10));

                LinearLayout box2 = Ui.col(this);
                LinearLayout nameRow = Ui.row(this);
                nameRow.setGravity(Gravity.CENTER_VERTICAL);
                View onDot = com.clearblue.furrygamehub.data.Online.dot(this,
                        com.clearblue.furrygamehub.data.Online.isOnline(this, id));
                nameRow.addView(onDot);
                nameRow.addView(Ui.hspacer(this, 5));
                TextView n = Ui.tv(this, name, 14, p.text, true);
                n.setSingleLine(true);
                n.setEllipsize(TextUtils.TruncateAt.END);
                String day = dateOf(o.optLong("at", 0L));
                String killed = o.optInt("kl", 0) == 1
                        ? tr(" · 已注销，资料待清", " · 已註銷，資料待清", " · revoked, data pending") : "";
                TextView sub = Ui.tv(this, id + (day.length() > 0 ? " · " + day : "") + killed, 10.5f, p.textSub);
                sub.setPadding(0, Ui.dp(this, 2), 0, 0);
                if (glass) {
                    GlassPages.legible(this, p, n);
                    GlassPages.legible(this, p, sub);
                }
                n.setMaxWidth((int) (getResources().getDisplayMetrics().widthPixels * 0.46f));
                nameRow.addView(n, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                if (ti.length() > 0) {
                    nameRow.addView(Ui.hspacer(this, 6));
                    nameRow.addView(TitleLook.chip(this, p, ti, look));
                }
                box2.addView(nameRow);
                box2.addView(sub);
                /* 点名字/头像看对方名片（没发布过名片的那页会自己写「没有这个 ID 的名片」） */
                View.OnClickListener peek = new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        userSheet(id, o);
                    }
                };
                box2.setOnClickListener(peek);
                av.setOnClickListener(peek);
                r.setOnClickListener(peek);
                r.addView(box2, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                TextView b = pill(ti.length() > 0 ? tr("改称号", "改稱號", "Title") : tr("发称号", "發稱號", "Grant"),
                        ti.length() == 0);
                b.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { titleSheet(id); }
                });
                r.addView(b);
                TextView plus = pill("＋", false);
                plus.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { titleSheet(id, true); }
                });
                LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                plp.leftMargin = Ui.dp(this, 6);
                r.addView(plus, plp);
                pendingList.addView(r);
        
                
        }
        pendingCursor = end;
        if (pendingCursor < totalRows) {
            if (pendingView != null) {
                pendingView.setText(tr("正在铺开名单 ", "正在展開名單 ", "Loading ")
                        + pendingCursor + "/" + totalRows);
            }
            Bg.later(new Runnable() {
                @Override public void run() { renderStep(); }
            }, 12);
        } else {
            if (pendingView != null && pendingList != null) {
                try { pendingList.removeView(pendingView); } catch (Throwable ignored) {}
            }
            pendingView = null;
            pendingList = null;
            pendingRowsList = null;
        }
    }

    /** 公告：写一条推上云端，所有人下次打开就看到；下面显示这条被多少人读了、谁读了。 */
    private void buildAnnounce() {
        View mark = new View(this);
        anchor("announce", mark);
        col.addView(mark);
        LinearLayout box = card();
        box.addView(sectionTitle(tr("公告推送", "公告推送", "Push a notice")));
        box.addView(Ui.tv(this, tr("推上去会盖掉上一条；打开软件的人都会看到一页，关掉时自动回一条已读。",
                        "推上去會蓋掉上一條；開啟軟體的人都會看到一頁，關掉時自動回一條已讀。",
                        "Pushing replaces the previous notice. Everyone sees it on next launch; closing it reports a read."),
                11, p.textSub));
        box.addView(Ui.spacer(this, 8));
        final EditText title = input("", tr("标题，比如「今晚维护」", "標題，比如「今晚維護」", "Title, e.g. Maintenance tonight"));
        title.setSingleLine(true);
        box.addView(title, wrapLp());
        final EditText body = input("", tr("正文（可换行）", "內文（可換行）", "Body (line breaks allowed)"));
        body.setSingleLine(false);
        body.setMinLines(3);
        body.setGravity(Gravity.TOP | Gravity.START);
        body.setHorizontallyScrolling(false);
        body.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        box.addView(body, wrapLp());

        /* 模板：常推的就那几种，点一下先把架子填好，再改具体字 */
        FlowLayout tplRow = new FlowLayout(this, Ui.dp(this, 8), Ui.dp(this, 8));
        tplRow.setPadding(0, Ui.dp(this, 8), 0, 0);
        String[][] tpls = {
                {tr("维护通知", "維護通知", "Maintenance"), tr("今晚维护", "今晚維護", "Maintenance tonight"),
                        tr("今晚 23:00 起做一次短维护，预计 30 分钟。这段时间里名片、称号、云端同步可能连不上，等维护完再试就好。",
                                "今晚 23:00 起做一次短維護，預計 30 分鐘。這段時間裡名片、稱號、雲端同步可能連不上，等維護完再試就好。",
                                "Short maintenance from 23:00 tonight, about 30 minutes. Cards, titles and cloud sync may be unavailable; try again afterwards.")},
                {tr("活动预告", "活動預告", "Event"), tr("活动预告", "活動預告", "Event announcement"),
                        tr("这周末有活动，具体玩法、时间、奖励都会在活动页写清楚。想参加的话先把软件更新到最新版，老版本可能看不到活动入口。",
                                "這週末有活動，具體玩法、時間、獎勵都會在活動頁寫清楚。想參加的話先把軟體更新到最新版，老版本可能看不到活動入口。",
                                "Event this weekend. Details, schedule and rewards are on the event page. Update to the latest build first; older builds may not show the entry.")},
                {tr("强制更新", "強制更新", "Update"), tr("请更新到最新版", "請更新到最新版", "Please update"),
                        tr("这一版修了称号同步和注销相关的问题，建议所有人都更新。旧版本会出现称号不显示、撤不掉的情况。到「设置 → 检测更新」里更新就行。",
                                "這一版修了稱號同步和註銷相關的問題，建議所有人都更新。舊版本會出現稱號不顯示、撤不掉的情況。到「設定 → 檢測更新」裡更新就行。",
                                "This build fixes title sync and account deletion issues; everyone should update. Older builds may show missing or unremovable titles. Use Settings → Check for updates.")}
        };
        for (int i = 0; i < tpls.length; i++) {
            final String[] t = tpls[i];
            TextView chip = pill(t[0], false);
            chip.setTextSize(11f);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    title.setText(t[1]);
                    body.setText(t[2]);
                    tip(tr("已套用模板，按需要改字", "已套用模板，按需要改字", "Template applied; edit as needed"));
                }
            });
            tplRow.addView(chip);
        }

        /* 自己存的模板：常发的那几条不必每次重敲。点一下套用，长按删掉一条。 */
        final org.json.JSONArray saved = annTpls();
        for (int i = 0; i < saved.length(); i++) {
            final org.json.JSONObject o = saved.optJSONObject(i);
            if (o == null) continue;
            final int idx = i;
            final String t1 = o.optString("t", "");
            final String b1 = o.optString("b", "");
            TextView chip = pill((t1.length() == 0 ? tr("未命名", "未命名", "Untitled") : t1) + " ·",
                    false);
            chip.setTextSize(11f);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    title.setText(t1);
                    body.setText(b1);
                    tip(tr("已套用自己存的模板", "已套用自己存的模板", "Applied your saved template"));
                }
            });
            chip.setOnLongClickListener(new View.OnLongClickListener() {
                @Override public boolean onLongClick(View v) {
                    annTplDel(idx);
                    tip(tr("删掉了这条模板", "刪掉了這條模板", "Template deleted"));
                    return true;
                }
            });
            tplRow.addView(chip);
        }
        TextView saveTpl = pill(tr("＋ 存为模板", "＋ 存為模板", "+ Save as template"), false);
        saveTpl.setTextSize(11f);
        saveTpl.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String t = title.getText() == null ? "" : title.getText().toString().trim();
                String b = body.getText() == null ? "" : body.getText().toString().trim();
                if (t.length() == 0 && b.length() == 0) {
                    tip(tr("标题正文都空着，没东西可存", "標題內文都空著，沒東西可存",
                            "Nothing to save"));
                    return;
                }
                tip(annTplSave(t, b));
            }
        });
        tplRow.addView(saveTpl);
        box.addView(tplRow);

        /* 正文里常要写日期和版本号：给两个小按钮，省得手打错 */
        FlowLayout insRow = new FlowLayout(this, Ui.dp(this, 8), Ui.dp(this, 8));
        insRow.setPadding(0, Ui.dp(this, 6), 0, 0);
        TextView insDate = pill(tr("插入今天日期", "插入今天日期", "Insert today"), false);
        insDate.setTextSize(11f);
        insDate.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String d = com.clearblue.furrygamehub.data.When.stamp(System.currentTimeMillis());
                if (d.length() > 10) d = d.substring(0, 10);
                body.append(d);
                body.setSelection(body.length());
            }
        });
        TextView insVer = pill(tr("插入版本号", "插入版本號", "Insert build"), false);
        insVer.setTextSize(11f);
        insVer.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String vn = "";
                try {
                    vn = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
                } catch (Throwable ignored) {}
                body.append(tr("（当前版本 ", "（目前版本 ", "(current build ") + vn
                        + tr("）", "）", ")"));
                body.setSelection(body.length());
            }
        });
        insRow.addView(insDate);
        insRow.addView(insVer);
        box.addView(insRow);

        /* 展示时间段与重复：可以只在某几天显示，也可以每天/每周再弹一次 */
        final long[] win = new long[]{0L, 0L};
        final String[] rep = new String[]{""};
        final TextView schedLine = Ui.tv(this, "", 11.5f, p.textSub);
        schedLine.setPadding(0, Ui.dp(this, 6), 0, 0);
        LinearLayout schedBtns = Ui.row(this);
        schedBtns.setGravity(android.view.Gravity.CENTER_VERTICAL);
        TextView windowBtn = pill(tr("展示时间段", "展示時間段", "Show window"), false);
        windowBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                windowSheet(win, new Runnable() {
                    @Override public void run() { schedLine.setText(schedText(win, rep)); }
                });
            }
        });
        schedBtns.addView(windowBtn);
        schedBtns.addView(Ui.hspacer(this, 8));
        TextView repBtn = pill(tr("重复", "重複", "Repeat"), false);
        repBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (rep[0].length() == 0) rep[0] = "d";
                else if ("d".equals(rep[0])) rep[0] = "w";
                else rep[0] = "";
                schedLine.setText(schedText(win, rep));
            }
        });
        schedBtns.addView(repBtn);
        box.addView(schedBtns);
        schedLine.setText(schedText(win, rep));
        box.addView(schedLine);

        /* 受众：全体 / 只给更新邀请名单 / 更新完成之后才展示 */
        final String[] aud = new String[]{"all"};
        final int[] after = new int[]{0};
        final int[] before = new int[]{0};
        final TextView audLine = Ui.tv(this, "", 11.5f, p.textSub);
        audLine.setPadding(0, Ui.dp(this, 6), 0, 0);
        LinearLayout audBtns = Ui.row(this);
        audBtns.setGravity(android.view.Gravity.CENTER_VERTICAL);
        TextView audBtn = pill(tr("推送范围", "推送範圍", "Audience"), false);
        audBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                /* 四档循环：全体 → 只给邀请名单 → 更新完之后 → 只给旧版本 → 全体 */
                if ("all".equals(aud[0]) && after[0] == 0 && before[0] == 0) {
                    aud[0] = "inv";
                } else if ("inv".equals(aud[0])) {
                    aud[0] = "all";
                    after[0] = targetCode();
                    before[0] = 0;
                } else if (after[0] > 0) {
                    aud[0] = "all";
                    after[0] = 0;
                    before[0] = Math.max(1, targetCode() - 1);
                } else {
                    aud[0] = "all";
                    after[0] = 0;
                    before[0] = 0;
                }
                audLine.setText(audText(aud, after, before));
            }
        });
        audBtns.addView(audBtn);
        box.addView(audBtns);
        audLine.setText(audText(aud, after, before));
        box.addView(audLine);

        LinearLayout pushRow = Ui.row(this);
        pushRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        pushRow.setPadding(0, Ui.dp(this, 8), 0, 0);
        final Spin pushSpin = new Spin(this, Spin.colorOf(this, p), 2.2f);
        pushSpin.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 14), Ui.dp(this, 14)));
        pushSpin.setVisibility(View.GONE);
        pushRow.addView(pushSpin);
        final TextView state = Ui.tv(this, "", 11.5f, p.textSub);
        state.setPadding(Ui.dp(this, 8), 0, 0, 0);
        pushRow.addView(state, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        box.addView(pushRow);

        /* 六颗按钮横着排会在手机上挤出屏幕，改成会自己换行的容器 */
        com.clearblue.furrygamehub.ui.FlowLayout btns =
                new com.clearblue.furrygamehub.ui.FlowLayout(this, Ui.dp(this, 8), Ui.dp(this, 8));
        TextView send = pill(tr("推上去", "推上去", "Push"), true);
        send.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String t = title.getText() == null ? "" : title.getText().toString().trim();
                String b = body.getText() == null ? "" : body.getText().toString().trim();
                if (t.length() == 0 && b.length() == 0) {
                    Toast.makeText(MgmtActivity.this, tr("标题和正文都空着，没东西可推",
                            "標題和內文都空著，沒東西可推", "Nothing to push"), Toast.LENGTH_SHORT).show();
                    return;
                }
                setSpinText(state, tr("正在推…", "正在推…", "Pushing…"));
                com.clearblue.furrygamehub.data.Announce.publish(MgmtActivity.this, t, b,
                        win[0], win[1], rep[0], aud[0], after[0], before[0],
                        new com.clearblue.furrygamehub.data.CloudCard.Done() {
                    @Override public void ok(String m) {
                        runOnUiThread(new Runnable() {
                            @Override public void run() { setSpinText(state, m); loadReads(); }
                        });
                    }
                    @Override public void fail(String m) {
                        runOnUiThread(new Runnable() {
                            @Override public void run() { setSpinText(state, m); }
                        });
                    }
                });
            }
        });
        btns.addView(send);
        TextView sched = pill(tr("定时…", "定時…", "Schedule…"), false);
        sched.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String t = title.getText() == null ? "" : title.getText().toString().trim();
                String b = body.getText() == null ? "" : body.getText().toString().trim();
                if (t.length() == 0 && b.length() == 0) {
                    tip(tr("标题正文都空着，没什么可定时的", "標題內文都空著，沒什麼可定時的",
                            "Nothing to schedule"));
                    return;
                }
                final org.json.JSONObject pending = com.clearblue.furrygamehub.data.AnnSched.peek(MgmtActivity.this);
                LinearLayout sbox = Sheet.body(MgmtActivity.this, p);
                sbox.addView(Sheet.title(MgmtActivity.this, p, tr("定时发布", "定時發布", "Schedule")));
                sbox.addView(Sheet.note(MgmtActivity.this, p, tr(
                        "没有服务器，到点由这台手机自己推：到点时没人开软件，就等下次打开补发，正文里会注明原定时间。",
                        "沒有伺服器，到點由這台手機自己推：到點時沒人開軟體，就等下次開啟補發，內文裡會註明原定時間。",
                        "Without a server this phone pushes it at that moment; if nobody opens the app then, it fires on next launch and notes the original time.")));
                if (pending != null) {
                    sbox.addView(Sheet.note(MgmtActivity.this, p, tr(
                            "现在有一条待发：" + com.clearblue.furrygamehub.data.When.stamp(pending.optLong("at", 0L)),
                            "現在有一條待發：" + com.clearblue.furrygamehub.data.When.stamp(pending.optLong("at", 0L)),
                            "Pending: " + com.clearblue.furrygamehub.data.When.stamp(pending.optLong("at", 0L)))));
                }
                final EditText when = input("",
                        tr("时间，格式 2026-12-30 21:00", "時間，格式 2026-12-30 21:00",
                                "Time, e.g. 2026-12-30 21:00"));
                when.setText(new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US)
                        .format(new java.util.Date(System.currentTimeMillis() + 3L * 3600 * 1000)));
                sbox.addView(when, wrapLp());
                LinearLayout go = Sheet.row(MgmtActivity.this, p, tr("就这个时间", "就這個時間", "Set it"), null, p.primary);
                go.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v2) {
                        String s = when.getText() == null ? "" : when.getText().toString().trim();
                        long at = 0L;
                        try {
                            java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US);
                            f.setLenient(false);
                            at = f.parse(s).getTime();
                        } catch (Throwable ignored) {}
                        if (at <= System.currentTimeMillis()) {
                            tip(tr("时间要写未来的，格式 2026-12-30 21:00", "時間要寫未來的，格式 2026-12-30 21:00",
                                    "Use a future time in 2026-12-30 21:00 form"));
                            return;
                        }
                        com.clearblue.furrygamehub.data.AnnSched.save(MgmtActivity.this,
                                title.getText().toString().trim(), body.getText().toString().trim(), at,
                                win[0], win[1], rep[0], aud[0], after[0], before[0]);
                        Sheet.dismissTop(MgmtActivity.this);
                        setSpinText(state, tr("已定在 " + com.clearblue.furrygamehub.data.When.stamp(at) + " 推送",
                                "已定在 " + com.clearblue.furrygamehub.data.When.stamp(at) + " 推送",
                                "Scheduled for " + com.clearblue.furrygamehub.data.When.stamp(at)));
                    }
                });
                sbox.addView(go);
                if (pending != null) {
                    LinearLayout cancel = Sheet.row(MgmtActivity.this, p,
                            tr("取消那条待发", "取消那條待發", "Cancel the pending one"), null, 0xFFD93B3B);
                    cancel.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v2) {
                            com.clearblue.furrygamehub.data.AnnSched.clear(MgmtActivity.this);
                            Sheet.dismissTop(MgmtActivity.this);
                            setSpinText(state, tr("已取消待发的公告", "已取消待發的公告", "Pending notice cancelled"));
                        }
                    });
                    sbox.addView(cancel);
                }
                LinearLayout close = Sheet.row(MgmtActivity.this, p, tr("关闭", "關閉", "Close"), null, p.textSub);
                close.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v2) { Sheet.dismissTop(MgmtActivity.this); }
                });
                sbox.addView(close);
                Sheet.show(MgmtActivity.this, p, sbox);
            }
        });
        btns.addView(sched);
        btns.addView(Ui.hspacer(this, 8));
        TextView check = pill(tr("看已读", "看已讀", "Check reads"), false);
        check.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { loadReads(); }
        });
        btns.addView(check);
        btns.addView(Ui.hspacer(this, 8));
        /* 核对云端：把云端保存的那一条读回来，确认到底推出去没有、是哪一条 */
        TextView verify = pill(tr("核对云端", "核對雲端", "Check cloud"), false);
        verify.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                setSpinText(state, tr("正在连云端读公告…", "正在連雲端讀公告…", "Reading the cloud notice…"));
                Bg.run("mgmt", new Runnable() {
                    @Override public void run() {
                        org.json.JSONObject cur = com.clearblue.furrygamehub.data.Announce.fetch(MgmtActivity.this);
                        final String msg;
                        if (cur == null) {
                            msg = tr("云端现在没有公告（可能是空的，也可能没连上）。",
                                    "雲端現在沒有公告（可能是空的，也可能沒連上）。",
                                    "No notice on the cloud right now (either none, or we could not connect).");
                        } else {
                            msg = tr("云端：", "雲端：", "Cloud: ") + cur.optString("t", "")
                                    + "　" + com.clearblue.furrygamehub.data.When.stamp(cur.optLong("at", 0))
                                    + "　" + tr("受众 ", "受眾 ", "audience ")
                                    + com.clearblue.furrygamehub.data.Announce.audienceText(MgmtActivity.this, cur)
                                    + "\n" + tr("窗口：", "視窗：", "Window: ")
                                    + com.clearblue.furrygamehub.data.Announce.windowText(MgmtActivity.this, cur);
                        }
                        runOnUiThread(new Runnable() {
                            @Override public void run() { setSpinText(state, msg); }
                        });
                    }
                });
            }
        });
        btns.addView(verify);
        btns.addView(Ui.hspacer(this, 8));
        /* 撤下公告：以前推错了只能拿新公告盖住，撤不干净；这里直接清云端那条 */
        TextView pull = pill(tr("撤下公告", "撤下公告", "Withdraw"), false);
        pull.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                setSpinText(state, tr("正在撤下云端公告…", "正在撤下雲端公告…", "Withdrawing…"));
                com.clearblue.furrygamehub.data.Announce.clearCloud(MgmtActivity.this,
                        new com.clearblue.furrygamehub.data.CloudCard.Done() {
                    @Override public void ok(final String m) {
                        runOnUiThread(new Runnable() {
                            @Override public void run() { setSpinText(state, m); loadReads(); }
                        });
                    }
                    @Override public void fail(final String m) {
                        runOnUiThread(new Runnable() {
                            @Override public void run() { setSpinText(state, m); }
                        });
                    }
                });
            }
        });
        btns.addView(pull);
        btns.addView(Ui.hspacer(this, 8));
        TextView records = pill(tr("已读记录", "已讀記錄", "Read records"), false);
        records.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                com.clearblue.furrygamehub.page.AnnounceReadActivity.open(MgmtActivity.this);
            }
        });
        btns.addView(records);
        box.addView(btns);

        readBox = Ui.col(this);
        box.addView(readBox);
        col.addView(box);
        col.addView(Ui.spacer(this, 12));
        loadReads();
    }

    /** 推送范围的人话描述。 */
    private String audText(String[] aud, int[] after, int[] before) {
        if (before != null && before[0] > 0) {
            return tr("只给 " + before[0] + " 及更旧的版本看，更新过的人不会再被这条打扰",
                    "只給 " + before[0] + " 及更舊的版本看，更新過的人不會再被這條打擾",
                    "Only builds " + before[0] + " and older; updated users are not bothered");
        }
        if ("inv".equals(aud[0])) {
            return tr("只发给更新邀请名单里的人（更新锁已开全员时等于全体）",
                    "只發給更新邀請名單裡的人（更新鎖已開全員時等於全體）",
                    "Only accounts invited to update (equals everyone when the lock is open)");
        }
        if (after[0] > 0) {
            return tr("更新到 " + after[0] + " 之后才展示，用来做「更新完成后的推送」",
                    "更新到 " + after[0] + " 之後才展示，用來做「更新完成後的推送」",
                    "Shows only after updating to build " + after[0]);
        }
        return tr("全体用户都能收到", "全體使用者都能收到", "Everyone receives it");
    }

    /** 「更新完成后推送」用的版本号：本机版本与最近一次查到的最新版本，取大的那个。 */
    private int targetCode() {
        int cur = com.clearblue.furrygamehub.data.Updater.currentCode(this);
        int known = 0;
        try {
            known = getSharedPreferences("fgh_cloud", MODE_PRIVATE).getInt("upd_code", 0);
        } catch (Throwable ignored) {
        }
        return Math.max(cur, known);
    }

    /** 展示时间段的人话描述（标题行用）。 */
    private String schedText(long[] win, String[] rep) {
        String w;
        if (win[0] <= 0 && win[1] <= 0) w = tr("长期有效", "長期有效", "Always on");
        else {
            String a = win[0] > 0 ? timeText(win[0]) : tr("现在", "現在", "now");
            String b = win[1] > 0 ? timeText(win[1]) : tr("不限", "不限", "no end");
            w = a + " → " + b;
        }
        String r = rep[0].length() == 0 ? tr("只弹一次", "只彈一次", "once")
                : ("d".equals(rep[0]) ? tr("每天再弹一次", "每天再彈一次", "daily again")
                : tr("每周再弹一次", "每週再彈一次", "weekly again"));
        return w + " · " + r;
    }

    /** 选展示时间段：开始、结束分开挑日子，也可以一键清成长期有效。 */
    private void windowSheet(final long[] win, final Runnable after) {
        final android.app.Dialog[] hold = new android.app.Dialog[1];
        LinearLayout box = Sheet.body(this, p);
        box.addView(Sheet.title(this, p, tr("展示时间段", "展示時間段", "Show window")));
        box.addView(Sheet.note(this, p, tr("只在选定的日子里弹；结束那天按整天算。过期之后不再弹，但「公告记录」里还能查到。",
                "只在選定的日子裡彈；結束那天按整天算。過期之後不再彈，但「公告記錄」裡還能查到。",
                "Only shows within the chosen days. After it ends it stops popping up but stays in the notice list.")));
        LinearLayout startRow = Sheet.row(this, p, tr("开始时间", "開始時間", "Start"),
                win[0] > 0 ? timeText(win[0]) : tr("立即", "立即", "immediately"), p.text);
        LinearLayout endRow = Sheet.row(this, p, tr("结束时间", "結束時間", "End"),
                win[1] > 0 ? timeText(win[1]) : tr("不限", "不限", "no end"), p.text);
        LinearLayout clearRow = Sheet.row(this, p, tr("清成长期有效", "清成永久有效", "Clear to always-on"),
                tr("开始、结束都不要", "開始、結束都不要", "No start, no end"), p.textSub);
        box.addView(startRow);
        box.addView(endRow);
        box.addView(clearRow);
        TextView cancel = Ui.tv(this, tr("取消", "取消", "Cancel"), 13, p.textSub, true);
        cancel.setGravity(android.view.Gravity.CENTER);
        cancel.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 12));
        box.addView(cancel);
        final android.app.Dialog d = Sheet.show(this, p, box);
        hold[0] = d;
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (d != null) d.dismiss(); }
        });
        startRow.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                pickDate(win[0] > 0 ? win[0] : System.currentTimeMillis(), true, win, after, d);
            }
        });
        endRow.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                pickDate(win[1] > 0 ? win[1] : System.currentTimeMillis(), false, win, after, d);
            }
        });
        clearRow.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                win[0] = 0;
                win[1] = 0;
                if (d != null) d.dismiss();
                if (after != null) after.run();
            }
        });
    }

    /** 打开系统日期选择器，选完写回 win[0]（开始）或 win[1]（结束）。 */
    private void pickDate(long init, final boolean start, final long[] win,
                          final Runnable after, final android.app.Dialog sheet) {
        java.util.Calendar cal = java.util.Calendar.getInstance();
        cal.setTimeInMillis(init);
        android.app.DatePickerDialog dp = new android.app.DatePickerDialog(this,
                new android.app.DatePickerDialog.OnDateSetListener() {
                    @Override public void onDateSet(android.widget.DatePicker view, int y, int m, int day) {
                        java.util.Calendar c2 = java.util.Calendar.getInstance();
                        c2.set(y, m, day, start ? 0 : 23, start ? 0 : 59, start ? 0 : 59);
                        c2.set(java.util.Calendar.MILLISECOND, start ? 0 : 999);
                        if (start) win[0] = c2.getTimeInMillis();
                        else win[1] = c2.getTimeInMillis();
                        if (win[0] > 0 && win[1] > 0 && win[1] < win[0]) win[1] = 0;
                        if (sheet != null) sheet.dismiss();
                        if (after != null) after.run();
                    }
                }, cal.get(java.util.Calendar.YEAR), cal.get(java.util.Calendar.MONTH),
                cal.get(java.util.Calendar.DAY_OF_MONTH));
        dp.show();
    }

    private LinearLayout readBox;

    /** 拉当前那条公告的已读情况。 */
    private void loadReads() {
        if (readBox == null) return;
        readBox.removeAllViews();
        readBox.addView(Ui.tv(this, tr("正在查云端那条公告…", "正在查雲端那條公告…", "Reading the current notice…"),
                11.5f, p.textSub));
        Bg.run("mgmt", new Runnable() {
            @Override public void run() {
                final org.json.JSONObject ann = com.clearblue.furrygamehub.data.Announce.fetch(MgmtActivity.this);
                final java.util.List<org.json.JSONObject> reads = ann == null ? null
                        : com.clearblue.furrygamehub.data.Announce.reads(MgmtActivity.this, ann.optString("id", ""));
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (readBox == null) return;
                        readBox.removeAllViews();
                        if (ann == null) {
                            readBox.addView(Ui.tv(MgmtActivity.this, tr("云端还没有公告，或者这次没连上。",
                                    "雲端還沒有公告，或者這次沒連上。",
                                    "No notice in the cloud, or it could not be reached."), 11.5f, p.textSub));
                            return;
                        }
                        readBox.addView(divider());
                        readBox.addView(Ui.tv(MgmtActivity.this, tr("当前公告：", "當前公告：", "Current: ")
                                + ann.optString("t", ""), 12.5f, p.text, true));
                        readBox.addView(Ui.tv(MgmtActivity.this, timeText(ann.optLong("at", 0L))
                                + " · " + ann.optString("by", ""), 10.5f, p.textSub));
                        int n = reads == null ? 0 : reads.size();
                        readBox.addView(Ui.tv(MgmtActivity.this, tr("已读 " + n + " 人",
                                "已讀 " + n + " 人", n + " read"), 12.5f, p.primary, true));
                        if (n == 0) return;
                        for (org.json.JSONObject o : reads) {
                            String who = o.optString("n", "");
                            String id = o.optString("u", "");
                            if (who.length() == 0) who = id;
                            readBox.addView(Ui.tv(MgmtActivity.this,
                                    "· " + who + (id.length() > 0 ? "（" + id + "）" : "") + "  "
                                            + timeText(o.optLong("at", 0L)), 11, p.textSub));
                        }
                    }
                });
            }
        });
    }

    private String timeText(long at) {
        if (at <= 0) return "";
        try {
            return com.clearblue.furrygamehub.data.When.stamp(at);
        } catch (Throwable t) {
            return "";
        }
    }

    /** 用户详情：本机看得到的东西整合在一张卡里，进名片只是其中一个按钮。 */
    private void userSheet(final String id, final JSONObject o) {
        final android.app.Dialog[] hold = new android.app.Dialog[1];
        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout body = card();
        body.setPadding(Ui.dp(this, 18), Ui.dp(this, 18), Ui.dp(this, 18), Ui.dp(this, 18));

        String name = o.optString("n", "");
        if (name.length() == 0 || name.equals(id)) name = id;
        body.addView(Ui.tv(this, name, 17, p.text, true));
        body.addView(Ui.tv(this, id, 11.5f, p.textSub));
        body.addView(divider());

        /* 详情页也听云端：列表对象里带着目录的 ti，撤销过就是空 */
        String ti = TitleStore.indexTi(o);
        if (ti.length() == 0) ti = TitleStore.get(this, id);
        if (ti.length() == 0) ti = TitleStore.remote(this, id);
        if (ti.length() == 0) ti = TitleStore.indexTi(o);
        body.addView(infoRow(tr("称号", "稱號", "Title"), ti.length() == 0 ? tr("无", "無", "none") : ti));
        long tex = TitleStore.exp(this, id);
        if (tex <= 0L) tex = TitleStore.remoteExp(this, id);
        if (ti.length() > 0) {
            body.addView(infoRow(tr("称号到期", "稱號到期", "Title expires"),
                    tex > 0L ? com.clearblue.furrygamehub.data.When.stamp(tex) : tr("永久", "永久", "never")));
        }
        body.addView(infoRow(tr("名片上传", "名片上傳", "Card uploaded"), dateOf(o.optLong("at", 0L))));
        body.addView(infoRow(tr("最近在线", "最近在線", "Last seen"),
                Online.isOnline(this, id) ? tr("此刻在线", "此刻在線", "online now")
                        : (Online.lastSeen(this, id) <= 0 ? tr("不知道", "不知道", "unknown")
                        : dateOf(Online.lastSeen(this, id)))));
        body.addView(infoRow(tr("收藏", "收藏", "Favourites"), String.valueOf(o.optInt("r", 0))));
        body.addView(infoRow(tr("推荐", "推薦", "Recommendations"), String.valueOf(o.optInt("rg", 0))));
        body.addView(infoRow(tr("精选照片", "精選照片", "Highlights"),
                (o.optInt("ph", 0) > 0 || o.optInt("phn", 0) > 0 ? tr("已开启", "已開啟", "on") : tr("未开启", "未開啟", "off"))
                        + " · " + o.optInt("phn", 0) + tr(" 张", " 張", " photos")));
        body.addView(infoRow(tr("本机下载/安装", "本機下載/安裝", "Local downloads/installs"),
                Stats.localDlc(this, id) + " / " + Stats.localInst(this, id)));

        body.addView(Ui.spacer(this, 12));
        LinearLayout btns = Ui.row(this);
        btns.setGravity(Gravity.CENTER_VERTICAL);
        TextView cardBtn = pill(tr("看名片", "看名片", "Open card"), true);
        cardBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (hold[0] != null) hold[0].dismiss();
                CloudCardActivity.open(MgmtActivity.this, id);
            }
        });
        btns.addView(cardBtn);
        btns.addView(Ui.hspacer(this, 8));
        TextView tiBtn = pill(tr("发称号", "發稱號", "Grant title"), false);
        tiBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (hold[0] != null) hold[0].dismiss();
                titleSheet(id);
            }
        });
        btns.addView(tiBtn);
        btns.addView(Ui.hspacer(this, 8));
        TextView copyBtn = pill(tr("复制 ID", "複製 ID", "Copy ID"), false);
        copyBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                ((android.app.Activity) MgmtActivity.this).getSystemService(android.content.Context.CLIPBOARD_SERVICE);
                android.content.ClipboardManager cm = (android.content.ClipboardManager)
                        getSystemService(android.content.Context.CLIPBOARD_SERVICE);
                cm.setPrimaryClip(android.content.ClipData.newPlainText("id", id));
                copyBtn.setText(tr("已复制", "已複製", "Copied"));
            }
        });
        btns.addView(copyBtn);
        body.addView(btns);

        body.addView(Ui.spacer(this, 12));
        final TextView killBtn = pill(tr("注销这个账号", "註銷這個帳號", "Revoke this account"), false);
        killBtn.setTextColor(0xFFFF5A5A);
        killBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (hold[0] != null) hold[0].dismiss();
                pickKeyForKill(id);
            }
        });
        body.addView(killBtn);
        body.addView(Ui.tv(this, tr("只有管理层能用；每次注销都要重新挑一遍激活文件验证。注销后对方打开软件会看到「你的账号已注销，请重新注册登录」。",
                        "只有管理層能用；每次註銷都要重新挑一遍啟用檔案驗證。註銷後對方開啟軟體會看到「你的帳號已註銷，請重新註冊登入」。",
                        "Management only, and it asks for the activation file every time. The other side is told the account was revoked and must register again."),
                10.5f, p.textSub));

        body.addView(Ui.spacer(this, 10));
        TextView close = pill(tr("关闭", "關閉", "Close"), false);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (hold[0] != null) hold[0].dismiss(); }
        });
        body.addView(close);

        scroll.addView(body);
        hold[0] = Sheet.show(this, p, scroll);
    }

    private void tip(String text) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show();
    }

    /** 选激活文件：不做缓存，每次都让管理层亲手点一次。 */
    private void pickKeyForKill(final String id) {
        killWaiting = id;
        try {
            android.content.Intent it = new android.content.Intent(android.content.Intent.ACTION_GET_CONTENT);
            it.setType("*/*");
            it.addCategory(android.content.Intent.CATEGORY_OPENABLE);
            startActivityForResult(android.content.Intent.createChooser(it,
                    tr("选择管理层激活文件", "選擇管理層啟用檔案", "Pick the management key")), REQ_KILL_KEY);
        } catch (Throwable t) {
            tip(tr("这台设备没有文件选择器", "這台裝置沒有檔案選擇器", "No file picker on this device"));
        }
    }

    @Override
    protected void onActivityResult(int req, int res, android.content.Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_KILL_KEY) return;
        final String id = killWaiting;
        killWaiting = null;
        if (res != RESULT_OK || data == null || data.getData() == null || id == null) return;
        byte[] bytes = null;
        java.io.InputStream in = null;
        try {
            in = getContentResolver().openInputStream(data.getData());
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                if (out.size() > 4 * 1024 * 1024) break;
            }
            bytes = out.toByteArray();
        } catch (Throwable ignored) {
            bytes = null;
        } finally {
            if (in != null) try { in.close(); } catch (Throwable ignored) {}
        }
        if (bytes == null || bytes.length == 0) {
            tip(tr("文件读不出来，换一个再试", "檔案讀不出來，換一個再試", "Could not read the file; try another"));
            return;
        }
        final byte[] fileBytes = bytes;
        String key = Mgmt.read(bytes);
        if (key == null) {
            /* v1/v2 已整代作废：认出是旧文件就直说是哪一种，别让人反复来回试 */
            String head = "";
            try { head = new String(bytes, "UTF-8").trim(); } catch (Throwable ignored) {}
            boolean oldV2 = head.startsWith(Mgmt.V2_HEAD);
            boolean oldV1 = head.contains(Mgmt.V1_MARK);
            if (oldV2 || oldV1) {
                tip(tr("这是旧版激活文件，已经作废了；用新发的这份（第一行是 FGH-MGMT-3）重新激活一次就行，数据不动",
                        "這是舊版啟用檔案，已經作廢了；用新發的這份（第一行是 FGH-MGMT-3）重新啟用一次就行，資料不動",
                        "That is an older key file and has been retired. Activate once with the new file "
                                + "(first line FGH-MGMT-3); your data is untouched."));
            } else {
                tip(tr("这不是有效的管理层激活文件", "這不是有效的管理層啟用檔案",
                        "That is not a valid management key file"));
            }
            return;
        }
        if (!Mgmt.on(this)) {
            tip(tr("本机管理层还没激活过，先去设置里激活", "本機管理層還沒啟用過，先去設定裡啟用",
                    "Activate the management layer in Settings first"));
            return;
        }
        if (!key.equals(Mgmt.key(this))) {
            /* 换了一把密钥：允许用它重新激活，但要说清楚会顶掉本机原来那串 */
            final String nk = key;
            LinearLayout box = Sheet.body(this, p);
            box.addView(Sheet.title(this, p, tr("这份文件的密钥跟本机不一样",
                    "這份檔案的密鑰跟本機不一樣", "This key differs from the device's")));
            box.addView(Sheet.note(this, p, tr(
                    "选「换成这把」就把它设为本机的管理层密钥，原来的那串作废；这一步只是重新激活，不会删任何数据。",
                    "選「換成這把」就把它設為本機的管理層密鑰，原來的那串作廢；這一步只是重新啟用，不會刪任何資料。",
                    "Choose to replace it: this key becomes the device's management key and the old one stops working. "
                            + "No data is deleted.")));
            LinearLayout go = Sheet.row(this, p, tr("换成这把并继续", "換成這把並繼續", "Replace and continue"),
                    null, p.primary);
            go.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Sheet.dismissTop(MgmtActivity.this);
                    if (Mgmt.activate(MgmtActivity.this, fileBytes)) {
                        refreshKeyLine();
                        confirmKill(id);
                    } else {
                        tip(tr("换不了，文件可能被改过", "換不了，檔案可能被改過", "Could not switch; the file may be altered"));
                    }
                }
            });
            box.addView(go);
            LinearLayout cancel = Sheet.row(this, p, tr("算了", "算了", "Cancel"), null, p.textSub);
            cancel.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { Sheet.dismissTop(MgmtActivity.this); }
            });
            box.addView(cancel);
            Sheet.show(this, p, box);
            return;
        }
        confirmKill(id);
    }

    /** 换完密钥把页头那行掩码刷新一下（整页重建，管理层页重建代价可接受）。 */
    private void refreshKeyLine() {
        try { recreate(); } catch (Throwable ignored) {}
    }

    private void confirmKill(final String id) {
        LinearLayout body = card();
        body.setPadding(Ui.dp(this, 18), Ui.dp(this, 18), Ui.dp(this, 18), Ui.dp(this, 18));
        body.addView(Ui.tv(this, tr("确认注销 " + id + " ？", "確認註銷 " + id + " ？",
                "Revoke " + id + "?"), 16, p.text, true));
        body.addView(Ui.tv(this, tr("注销后这个 ID 不能再上传；对方打开软件会被强制中断当前账号"
                        + "（有别的账号就切过去，没有就发一个新 ID 并清掉本机旧资料），并看到「你的账号已注销，请重新注册登录」。"
                        + "云端资料不会被删，会进「已注销用户」页等你手动清。这一步收不回来。",
                "註銷後這個 ID 不能再上傳，別人看它的名片會顯示已註銷；對方下次開啟軟體會看到「你的帳號已註銷，請重新註冊登入」。"
                        + "本機資料不會被刪。這一步做錯了只能讓對方重新註冊一個新 ID，收不回來。",
                        "After this the ID cannot upload again and its card reads as revoked; the owner sees the revoked notice next launch."
                                + " Local data is untouched. It cannot be undone — the person would need a new ID."),
                11.5f, p.textSub));
        final android.app.Dialog[] hold = new android.app.Dialog[1];
        LinearLayout row = Ui.row(this);
        row.setPadding(0, Ui.dp(this, 14), 0, 0);
        TextView no = pill(tr("取消", "取消", "Cancel"), false);
        no.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (hold[0] != null) hold[0].dismiss(); }
        });
        TextView yes = pillDanger(tr("确认注销", "確認註銷", "Revoke"));
        yes.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (hold[0] != null) hold[0].dismiss();
                /* 发云端标记要连好几台，先摆一个带转圈的等待层，别只丢一句 Toast */
                final android.app.Dialog[] wait = new android.app.Dialog[1];
                LinearLayout wb = Sheet.body(MgmtActivity.this, p);
                wb.addView(Sheet.title(MgmtActivity.this, p, tr("正在注销…", "正在註銷…", "Revoking…")));
                LinearLayout wr = Ui.row(MgmtActivity.this);
                wr.setGravity(Gravity.CENTER_VERTICAL);
                wr.addView(Spin.of(MgmtActivity.this, p, 18, Spin.colorOf(MgmtActivity.this, p)));
                wr.addView(Ui.hspacer(MgmtActivity.this, 8));
                wr.addView(Ui.tv(MgmtActivity.this, tr("正在把注销标记发到云端…", "正在把註銷標記發到雲端…",
                        "Sending the revoke flag…"), 12, p.textSub));
                wb.addView(wr);
                try {
                    wait[0] = Sheet.showUntracked(MgmtActivity.this, wb);
                    wait[0].setCanceledOnTouchOutside(false);
                    wait[0].setCancelable(false);
                } catch (Throwable ignored) {}
                Bg.run("mgmt", new Runnable() {
                    @Override public void run() {
                        final String err = Kill.publish(MgmtActivity.this, id);
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                if (wait[0] != null) { try { wait[0].dismiss(); } catch (Throwable ignored) {} }
                                if (err == null) {
                                    Kill.flag(MgmtActivity.this, id, true);
                                    Audit.note(MgmtActivity.this, Audit.KILL, id,
                                            tr("管理层注销 · 云端已回读确认", "管理層註銷 · 雲端已回讀確認",
                                                    "Management revoke · confirmed on the cloud"));
                                    /* 登记进「已注销用户」：资料先留着让管理层看得见，清不清由管理层决定 */
                                    Bg.run("mgmt", new Runnable() {
                                        @Override public void run() {
                                            try { com.clearblue.furrygamehub.data.Wipe.record(MgmtActivity.this, id); }
                                            catch (Throwable ignored) {}
                                            try { CloudCard.markKilledIndex(MgmtActivity.this, id); }
                                            catch (Throwable ignored) {}
                                            try { TitleStore.forget(MgmtActivity.this, id); }
                                            catch (Throwable ignored) {}
                                        }
                                    });
                                    tip(tr("已发出，正在云端回读核对：" + id, "已發出，正在雲端回讀核對：" + id,
                                            "Sent, verifying against the cloud: " + id));
                                    verifyKill(id);
                                } else {
                                    tip(tr("没发出去：" + err + "；联网后再试一次",
                                            "沒發出去：" + err + "；聯網後再試一次",
                                            "Not delivered: " + err + " — retry when online"));
                                }
                            }
                        });
                    }
                });
            }
        });
        row.addView(no);
        row.addView(Ui.hspacer(this, 8));
        row.addView(yes);
        body.addView(row);
        android.widget.ScrollView sc = new android.widget.ScrollView(this);
        sc.setVerticalScrollBarEnabled(false);
        sc.addView(body);
        hold[0] = Sheet.show(this, p, sc);
    }

    /** 注销标记发出去之后立刻回读一次：只在界面上说「已注销」没用，要让管理层看到云端到底有没有。 */
    private void verifyKill(final String id) {
        Bg.run("mgmt", new Runnable() {
            @Override public void run() {
                final boolean ok = Kill.read(MgmtActivity.this, id) != null;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        tip(ok ? tr("云端回读：注销标记已在 · " + id + "（对方手机开着的话一分钟内会弹提示）",
                                        "雲端回讀：註銷標記已在 · " + id + "（對方手機開著的話一分鐘內會彈提示）",
                                        "Cloud reads back the revoke flag for " + id
                                                + " (the other phone shows the notice within a minute)")
                                : tr("云端回读：没读到注销标记 · " + id + "，多半是没连上服务器，联网后再点一次",
                                        "雲端回讀：沒讀到註銷標記 · " + id + "，多半是沒連上伺服器，聯網後再點一次",
                                        "Cloud does not read the revoke flag for " + id
                                                + " — likely offline; retry when connected"));
                    }
                });
            }
        });
    }

    private View infoRow(String label, String value) {
        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, Ui.dp(this, 7), 0, Ui.dp(this, 7));
        TextView l = Ui.tv(this, label, 12, p.textSub);
        row.addView(l, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView r = Ui.tv(this, value == null ? "" : value, 12.5f, p.text, true);
        r.setSingleLine(true);
        r.setEllipsize(TextUtils.TruncateAt.END);
        r.setMaxWidth((int) (getResources().getDisplayMetrics().widthPixels * 0.55f));
        row.addView(r);
        return row;
    }

    /** 操作审计：发称号、撤称号、注销、清账都在这本账上，时间带年月日。 */
    /** 时间筛选的起点：0 表示不限，1 今天零点，2 七天内，3 三十天内。 */
    private long auditSince(int mode) {
        if (mode <= 0) return 0;
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.set(java.util.Calendar.HOUR_OF_DAY, 0);
        c.set(java.util.Calendar.MINUTE, 0);
        c.set(java.util.Calendar.SECOND, 0);
        c.set(java.util.Calendar.MILLISECOND, 0);
        long start = c.getTimeInMillis();
        if (mode == 2) return start - 6L * 24L * 60L * 60L * 1000L;
        if (mode == 3) return start - 29L * 24L * 60L * 60L * 1000L;
        return start;
    }

    private void buildAudit() {
        View mark = new View(this);
        anchor("audit", mark);
        col.addView(mark);
        LinearLayout box = card();
        box.addView(sectionTitle(tr("操作审计", "操作審計", "Audit log")));
        box.addView(Ui.tv(this, tr("本机留最近 300 条，云端保留最近 80 条；每条都写清年月日时分、动作、对象。",
                        "本機留最近 300 條，雲端保留最近 80 條；每條都寫清年月日時分、動作、對象。",
                        "Last 300 on this phone, last 80 kept on the cloud; every entry has full date, action and target."),
                11, p.textSub));
        box.addView(Ui.spacer(this, 8));

        /* 按动作筛选：发称号 / 撤称号 / 注销 / 清账 / 自注销，各看各的 */
        final String[] auditFilter = new String[]{""};
        final Runnable[] paintRef = new Runnable[1];
        final Runnable[] chipsRef = new Runnable[1];
        final FlowLayout auditChips = new FlowLayout(this, Ui.dp(this, 8), Ui.dp(this, 8));
        final FlowLayout timeChips = new FlowLayout(this, Ui.dp(this, 8), Ui.dp(this, 8));
        final LinearLayout list = Ui.col(this);
        box.addView(auditChips);
        box.addView(timeChips);
        box.addView(list);
        final Runnable paintChips = new Runnable() {
            @Override public void run() {
                auditChips.removeAllViews();
                String[][] acts = {
                        {"", tr("全部", "全部", "All")},
                        {Audit.GRANT, tr("发称号", "發稱號", "Grant")},
                        {Audit.REVOKE, tr("撤称号", "撤稱號", "Revoke")},
                        {Audit.KILL, tr("注销", "註銷", "Account revoke")},
                        {Audit.PURGE, tr("清账", "清賬", "Purge")},
                        {Audit.SELF_WIPE, tr("自注销", "自註銷", "Self-removal")}
                };
                for (final String[] act : acts) {
                    TextView c = pill(act[1], act[0].equals(auditFilter[0]));
                    c.setTextSize(11f);
                    c.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            auditFilter[0] = act[0];
                            if (chipsRef[0] != null) chipsRef[0].run();
                            if (paintRef[0] != null) paintRef[0].run();
                        }
                    });
                    auditChips.addView(c);
                }
            }
        };
        /* 按时间筛：全部 / 今天 / 近 7 天 / 近 30 天。和上面的动作筛选叠加生效。 */
        final int[] timeFilter = new int[]{0};
        final Runnable[] timeRef = new Runnable[1];
        final Runnable paintTime = new Runnable() {
            @Override public void run() {
                timeChips.removeAllViews();
                String[] labels = {tr("全部时间", "全部時間", "Any time"),
                        tr("今天", "今天", "Today"),
                        tr("近 7 天", "近 7 天", "Last 7 days"),
                        tr("近 30 天", "近 30 天", "Last 30 days")};
                for (int i = 0; i < labels.length; i++) {
                    final int mode = i;
                    TextView c = pill(labels[i], mode == timeFilter[0]);
                    c.setTextSize(11f);
                    c.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            timeFilter[0] = mode;
                            if (timeRef[0] != null) timeRef[0].run();
                            if (paintRef[0] != null) paintRef[0].run();
                        }
                    });
                    timeChips.addView(c);
                }
            }
        };
        final Runnable paint = new Runnable() {
            @Override public void run() {
                list.removeAllViews();
                org.json.JSONArray all = Audit.recent(MgmtActivity.this, 200);
                long since = auditSince(timeFilter[0]);
                org.json.JSONArray a = new org.json.JSONArray();
                for (int i = 0; i < all.length() && a.length() < 14; i++) {
                    org.json.JSONObject o = all.optJSONObject(i);
                    if (o == null) continue;
                    if (auditFilter[0].length() > 0 && !auditFilter[0].equals(o.optString("act", ""))) continue;
                    if (since > 0 && o.optLong("at", 0) < since) continue;
                    a.put(o);
                }
                if (a.length() == 0) {
                    list.addView(Ui.tv(MgmtActivity.this, timeFilter[0] > 0 && auditFilter[0].length() == 0
                                    ? tr("这段时间没有记录，放宽到「全部时间」再看。",
                                    "這段時間沒有記錄，放寬到「全部時間」再看。",
                                    "Nothing in this period; switch back to any time.")
                                    : auditFilter[0].length() == 0
                                    ? tr("还没有记录。发一次称号或注销一个账号就会出现在这里。",
                                    "還沒有記錄。發一次稱號或註銷一個帳號就會出現在這裡。",
                                    "Nothing yet. Grant a title or revoke an account and it shows up here.")
                                    : tr("这个动作还没有记录。", "這個動作還沒有記錄。", "No entries for this action yet."),
                            11.5f, p.textSub));
                    return;
                }
                for (int i = 0; i < a.length(); i++) {
                    org.json.JSONObject o = a.optJSONObject(i);
                    if (o == null) continue;
                    LinearLayout row = Ui.col(MgmtActivity.this);
                    row.setPadding(0, Ui.dp(MgmtActivity.this, 7), 0, Ui.dp(MgmtActivity.this, 7));
                    TextView head = Ui.tv(MgmtActivity.this,
                            com.clearblue.furrygamehub.data.When.stamp(o.optLong("at", 0)) + "　"
                                    + Audit.name(MgmtActivity.this, o.optString("act", ""))
                                    + "　" + o.optString("id", ""),
                            12, p.text, true);
                    if (glass) GlassPages.legible(MgmtActivity.this, p, head);
                    row.addView(head);
                    String d = o.optString("d", "");
                    if (d.length() > 0) {
                        TextView sub = Ui.tv(MgmtActivity.this, d, 11, p.textSub);
                        sub.setPadding(0, Ui.dp(MgmtActivity.this, 2), 0, 0);
                        if (glass) GlassPages.legible(MgmtActivity.this, p, sub);
                        row.addView(sub);
                    }
                    list.addView(row);
                    if (i != a.length() - 1) list.addView(divider());
                }
            }
        };
        paintRef[0] = paint;
        chipsRef[0] = paintChips;
        timeRef[0] = paintTime;
        paintChips.run();
        paintTime.run();
        paint.run();

        FlowLayout btns = new FlowLayout(this, Ui.dp(this, 8), Ui.dp(this, 8));
        btns.setPadding(0, Ui.dp(this, 10), 0, 0);
        TextView csv = pill(tr("导出 CSV", "匯出 CSV", "Export CSV"), false);
        csv.setTextSize(11.5f);
        csv.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    java.io.File dir = new java.io.File(getCacheDir(), "link-export");
                    if (!dir.exists()) dir.mkdirs();
                    String name = "fgh-audit-" + new java.text.SimpleDateFormat("yyyyMMdd-HHmm",
                            java.util.Locale.US).format(new java.util.Date()) + ".csv";
                    java.io.File f = new java.io.File(dir, name);
                    java.io.FileOutputStream fo = new java.io.FileOutputStream(f);
                    fo.write(Audit.csv(MgmtActivity.this).getBytes("UTF-8"));
                    fo.flush();
                    fo.close();
                    android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_SEND);
                    i.setType("text/csv");
                    i.putExtra(android.content.Intent.EXTRA_STREAM,
                            ExportProvider.uriFor(MgmtActivity.this, f));
                    i.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    startActivity(android.content.Intent.createChooser(i,
                            tr("导出审计记录", "匯出審計記錄", "Export audit log")));
                } catch (Throwable t) {
                    tip(tr("导出失败：缓存目录不可写", "匯出失敗：快取目錄不可寫", "Export failed: cache is not writable"));
                }
            }
        });
        TextView clear = pill(tr("清空本机记录", "清空本機記錄", "Clear on this phone"), false);
        clear.setTextSize(11.5f);
        clear.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                LinearLayout body = Sheet.body(MgmtActivity.this, p);
                body.addView(Sheet.title(MgmtActivity.this, p,
                        tr("清空本机审计记录？", "清空本機審計記錄？", "Clear the local audit log?")));
                body.addView(Sheet.note(MgmtActivity.this, p,
                        tr("只清这台手机上的记录，云端那份保留消息不动；清掉之后无法恢复。",
                                "只清這台手機上的記錄，雲端那份保留訊息不動；清掉之後無法恢復。",
                                "Only clears this phone's copy; the cloud message stays. This cannot be undone.")));
                FlowLayout r = new FlowLayout(MgmtActivity.this, Ui.dp(MgmtActivity.this, 8), Ui.dp(MgmtActivity.this, 8));
                TextView yes = pill(tr("确认清空", "確認清空", "Clear"), false);
                yes.setTextColor(0xFFFF4D4F);
                yes.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        Audit.clear(MgmtActivity.this);
                        Sheet.dismissTop(MgmtActivity.this);
                        paint.run();
                        tip(tr("本机审计记录已清空", "本機審計記錄已清空", "Local audit log cleared"));
                    }
                });
                TextView no = pill(tr("取消", "取消", "Cancel"), true);
                no.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { Sheet.dismissTop(MgmtActivity.this); }
                });
                r.addView(yes);
                r.addView(no);
                body.addView(r);
                Sheet.show(MgmtActivity.this, p, body);
            }
        });
        btns.addView(csv);
        btns.addView(clear);
        box.addView(btns);
        /* 卡片本身要挂进本块容器：原来只往 card 里塞内容、没把 card 交给 col，
           整块就是一片空白（用户看到「点开闪一下就没了」）。 */
        col.addView(box);
        col.addView(Ui.spacer(this, 12));
    }

    /**
     * 更新这一块：更新锁、最低版本、邀请名单、手动查一次最新版本。
     * 以前这几颗按钮混在「公告」底下，找起来像在公告里翻更新，所以单独拎成一块。
     */
    private void buildUpdate() {
        View mark = new View(this);
        anchor("update", mark);
        col.addView(mark);
        LinearLayout box = card();
        box.addView(sectionTitle(tr("更新与版本", "更新與版本", "Updates and versions")));
        boolean open = false;
        try { open = com.clearblue.furrygamehub.data.UpdateLock.cachedOpen(this); } catch (Throwable ignored) {}
        int invited = 0;
        try { invited = com.clearblue.furrygamehub.data.UpdateLock.cachedInvited(this).size(); } catch (Throwable ignored) {}
        box.addView(Ui.tv(this, (open ? tr("更新锁：已开全员更新", "更新鎖：已開全員更新", "Update lock: open to everyone")
                        : tr("更新锁：锁着（只有邀请名单里的人能查到新版）", "更新鎖：鎖著（只有邀請名單裡的人能查到新版）",
                        "Update lock: closed (only invited accounts can see a new build)"))
                + "\n" + tr("邀请名单：", "邀請名單：", "Invited: ") + invited + tr(" 个账号", " 個帳號", " accounts")
                + "\n" + com.clearblue.furrygamehub.data.MinVersion.label(this),
                11.5f, p.textSub));
        box.addView(Ui.spacer(this, 8));

        FlowLayout btns = new FlowLayout(this, Ui.dp(this, 8), Ui.dp(this, 8));
        TextView lock = pill(tr("更新锁与邀请名单", "更新鎖與邀請名單", "Lock and invites"), false);
        lock.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                com.clearblue.furrygamehub.page.UpdateLockActivity.open(MgmtActivity.this);
            }
        });
        btns.addView(lock);
        TextView check = pill(tr("查一次最新版本", "查一次最新版本", "Check latest"), false);
        check.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Toast.makeText(MgmtActivity.this, tr("正在检查…", "正在檢查…", "Checking…"),
                        Toast.LENGTH_SHORT).show();
                com.clearblue.furrygamehub.data.Updater.check(MgmtActivity.this,
                        new com.clearblue.furrygamehub.data.Updater.Check() {
                    @Override public void done(final org.json.JSONObject latest, final String err) {
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                if (latest == null) {
                                    Toast.makeText(MgmtActivity.this, tr("查不到，可能网络不通：",
                                                    "查不到，可能網路不通：", "Cannot reach: ") + err,
                                            Toast.LENGTH_LONG).show();
                                } else if (!com.clearblue.furrygamehub.data.Updater.isNewer(MgmtActivity.this, latest)) {
                                    Toast.makeText(MgmtActivity.this, tr("已经是最新版本", "已經是最新版本",
                                            "Already the latest"), Toast.LENGTH_SHORT).show();
                                } else {
                                    com.clearblue.furrygamehub.data.Updater.show(MgmtActivity.this, p, latest, true);
                                }
                            }
                        });
                    }
                });
            }
        });
        btns.addView(check);
        TextView refresh = pill(tr("重新读一遍锁状态", "重新讀一遍鎖狀態", "Reload lock"), false);
        refresh.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Toast.makeText(MgmtActivity.this, tr("正在读…", "正在讀…", "Reading…"), Toast.LENGTH_SHORT).show();
                Bg.run("mgmt", new Runnable() {
                    @Override public void run() {
                        try { com.clearblue.furrygamehub.data.UpdateLock.refresh(MgmtActivity.this); } catch (Throwable ignored) {}
                        try { com.clearblue.furrygamehub.data.MinVersion.refresh(MgmtActivity.this); } catch (Throwable ignored) {}
                        runOnUiThread(new Runnable() {
                            @Override public void run() { refreshUpdateBox(); }
                        });
                    }
                });
            }
        });
        btns.addView(refresh);
        box.addView(btns);
        updateBox = box;
        col.addView(box);
        col.addView(Ui.spacer(this, 12));
    }

    private LinearLayout updateBox;

    /** 只重画「更新」这一张卡的说明文字，不整页重建。 */
    private void refreshUpdateBox() {
        if (updateBox == null) return;
        try { rebuildSection("update"); } catch (Throwable ignored) {}
    }

    /** 合集这一块：本机的每条合集都能在这里改名、设置显示、置顶换序、撤下云端、删除。 */
    private void buildCollections() {
        View mark = new View(this);
        anchor("collections", mark);
        col.addView(mark);
        LinearLayout box = card();
        box.addView(sectionTitle(tr("我的合集", "我的合集", "My collections")));
        /* 搜索与筛选：合集多了以后一条条翻很费劲，先能筛 */
        final EditText q = input(colQuery, tr("搜合集名字或合集号", "搜合集名字或合集號", "Search name or code"));
        q.setSingleLine(true);
        q.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s2, int a2, int b2, int c2) {}
            @Override public void onTextChanged(CharSequence s2, int a2, int b2, int c2) {}
            @Override public void afterTextChanged(android.text.Editable e2) {
                colQuery = e2 == null ? "" : e2.toString();
                refreshColRows();
            }
        });
        box.addView(q, wrapLp());
        FlowLayout chips = new FlowLayout(this, Ui.dp(this, 6), Ui.dp(this, 6));
        chips.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 4));
        String[][] modes = {{"all", tr("全部", "全部", "All")}, {"pub", tr("公开", "公開", "Public")},
                {"local", tr("仅本机", "僅本機", "Local")}, {"hidden", tr("已隐藏", "已隱藏", "Hidden")}};
        for (int i = 0; i < modes.length; i++) {
            final String mode = modes[i][0];
            TextView chip = pill(modes[i][1], mode.equals(colMode));
            chip.setTextSize(11f);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    colMode = mode;
                    rebuildSection("collections");
                }
            });
            chips.addView(chip);
        }
        box.addView(chips);
        colRows = Ui.col(this);
        box.addView(colRows);
        box.addView(Ui.tv(this, tr("这里管的是这台手机上的合集：改名、设置显示、置顶换序、撤下云端、删除。"
                        + "公开的改完会自动重发一次，别人那边看到的是新名字。",
                        "這裡管的是這台手機上的合集：改名、設定顯示、置頂換序、撤下雲端、刪除。"
                                + "公開的改完會自動重發一次，別人那邊看到的是新名字。",
                        "These are the collections on this phone: rename, show/hide, pin and reorder, remove from the "
                                + "cloud, delete. Public ones are republished after a change."),
                11, p.textSub));
        box.addView(Ui.spacer(this, 6));
        fillColRows();
        LinearLayout foot = Ui.row(this);
        foot.setPadding(0, Ui.dp(this, 8), 0, 0);
        TextView go = pill(tr("打开我的合集", "打開我的合集", "Open my collections"), false);
        go.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    startActivity(new android.content.Intent(MgmtActivity.this,
                            com.clearblue.furrygamehub.page.ColActivity.class));
                } catch (Throwable ignored) {}
            }
        });
        foot.addView(go);
        TextView disc = pill(tr("公开合集", "公開合集", "Public lists"), false);
        disc.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    startActivity(new android.content.Intent(MgmtActivity.this,
                            com.clearblue.furrygamehub.page.ColDiscoverActivity.class));
                } catch (Throwable ignored) {}
            }
        });
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp2.leftMargin = Ui.dp(this, 8);
        foot.addView(disc, lp2);
        box.addView(foot);
        col.addView(box);
        col.addView(Ui.spacer(this, 12));
    }

    private String colQuery = "";
    private String colMode = "all";
    private LinearLayout colRows;

    /** 按搜索词与筛选重画合集那几行（不动别的块）。 */
    private void refreshColRows() {
        if (colRows == null) return;
        fillColRows();
    }

    private void fillColRows() {
        if (colRows == null) return;
        colRows.removeAllViews();
        java.util.List<Col.One> list = Col.sorted(this);
        String q = colQuery == null ? "" : colQuery.trim().toLowerCase(java.util.Locale.ROOT);
        int shown = 0;
        for (int i = 0; i < list.size(); i++) {
            final Col.One o = list.get(i);
            if ("pub".equals(colMode) && !o.pub) continue;
            if ("local".equals(colMode) && o.pub) continue;
            if ("hidden".equals(colMode) && o.show) continue;
            if (q.length() > 0) {
                String hay = (o.name + " " + o.uid + " " + o.note).toLowerCase(java.util.Locale.ROOT);
                if (!hay.contains(q)) continue;
            }
            if (shown++ > 0) colRows.addView(divider());
            LinearLayout row = Ui.row(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, Ui.dp(this, 7), 0, Ui.dp(this, 7));
            LinearLayout left = Ui.col(this);
            String nm = (o.pin ? "★ " : "") + (o.name.length() == 0 ? tr("未命名", "未命名", "Untitled") : o.name)
                    + (o.show ? "" : tr("（已隐藏）", "（已隱藏）", " (hidden)"));
            left.addView(Ui.tv(this, nm, 13, o.show ? p.text : p.textSub, true));
            left.addView(Ui.tv(this, o.uid + " · " + o.items.size() + tr(" 条 · ", " 條 · ", " items · ")
                    + (o.pub ? tr("公开", "公開", "public") : tr("仅本机", "僅本機", "local only")),
                    10.5f, p.textSub));
            row.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView show = pill(o.show ? tr("隐藏", "隱藏", "Hide") : tr("显示", "顯示", "Show"), false);
            show.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Col.setShow(MgmtActivity.this, o.uid, !o.show);
                    fillColRows();
                }
            });
            row.addView(show);
            TextView open = pill(tr("管理", "管理", "Open"), true);
            open.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { collectionSheet(o.uid); }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.leftMargin = Ui.dp(this, 6);
            row.addView(open, lp);
            colRows.addView(row);
        }
        if (shown == 0) {
            colRows.addView(Ui.tv(this, list.isEmpty()
                            ? tr("这台手机还没有合集。到「我的合集」页新建一条。",
                            "這台手機還沒有合集。到「我的合集」頁新建一條。",
                            "No collections on this phone yet.")
                            : tr("这个条件下没有合集。换个筛选或清空搜索词再看看。",
                            "這個條件下沒有合集。換個篩選或清空搜尋字再看看。",
                            "Nothing matches. Change the filter or clear the search."),
                    12, p.textSub));
        }
    }

    /** 弹窗里的一行（带点按反馈）：管理层没有 ColActivity 里那套 addRow，这里自带一份。 */
    private void sheetRow(LinearLayout box, String label, int color, final Runnable run) {
        LinearLayout r = Sheet.row(this, p, label, null, color);
        r.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { run.run(); } catch (Throwable ignored) {}
            }
        });
        box.addView(r);
    }

    /** 管理层里的合集设置：和管理页同一套，但只做「管理」不带着人去翻条目。 */
    private void collectionSheet(final String uid) {
        final Col.One o = Col.byUid(this, uid);
        if (o == null) return;
        LinearLayout box = Sheet.body(this, p);
        box.addView(Sheet.title(this, p, o.name.length() == 0 ? tr("未命名", "未命名", "Untitled") : o.name));
        box.addView(Sheet.note(this, p, o.uid + " · " + o.items.size() + tr(" 条", " 條", " items")
                + "\n" + (o.pub ? tr("公开：云端有这一条", "公開：雲端有這一條", "Public: a cloud copy exists")
                        : tr("仅本机：云端没有", "僅本機：雲端沒有", "Local only: nothing on the cloud"))));

        sheetRow(box, o.pin ? tr("取消置顶", "取消置頂", "Unpin") : tr("置顶", "置頂", "Pin"), p.text, new Runnable() {
            @Override public void run() {
                Col.setPin(MgmtActivity.this, uid, !o.pin);
                Sheet.dismissTop(MgmtActivity.this);
                rebuildSection("collections");
            }
        });
        sheetRow(box, tr("往上挪一位", "往上挪一位", "Move up"), p.textSub, new Runnable() {
            @Override public void run() {
                Col.move(MgmtActivity.this, uid, -1);
                Sheet.dismissTop(MgmtActivity.this);
                rebuildSection("collections");
            }
        });
        sheetRow(box, tr("往下挪一位", "往下挪一位", "Move down"), p.textSub, new Runnable() {
            @Override public void run() {
                Col.move(MgmtActivity.this, uid, 1);
                Sheet.dismissTop(MgmtActivity.this);
                rebuildSection("collections");
            }
        });
        sheetRow(box, o.show ? tr("隐藏这条合集", "隱藏這條合集", "Hide this list")
                : tr("重新显示这条合集", "重新顯示這條合集", "Show this list"), p.textSub, new Runnable() {
            @Override public void run() {
                Col.setShow(MgmtActivity.this, uid, !o.show);
                Sheet.dismissTop(MgmtActivity.this);
                rebuildSection("collections");
            }
        });
        if (o.pub) {
            sheetRow(box, tr("从云端撤下（本机保留）", "從雲端撤下（本機保留）", "Remove from cloud, keep locally"),
                    p.textSub, new Runnable() {
                @Override public void run() {
                    Col.unpublish(MgmtActivity.this, uid, new CloudCard.Done() {
                        @Override public void ok(String m) {
                            runOnUiThread(new Runnable() {
                                @Override public void run() {
                                    Toast.makeText(MgmtActivity.this, tr("已从云端撤下", "已從雲端撤下",
                                            "Removed from the cloud"), Toast.LENGTH_SHORT).show();
                                }
                            });
                        }
                        @Override public void fail(String m) {
                            runOnUiThread(new Runnable() {
                                @Override public void run() {
                                    Toast.makeText(MgmtActivity.this, tr("撤回失败，稍后再试", "撤回失敗，稍後再試",
                                            "Could not remove; try again"), Toast.LENGTH_SHORT).show();
                                }
                            });
                        }
                    });
                }
            });
        }
        sheetRow(box, tr("彻底删除（本机与云端都清）", "徹底刪除（本機與雲端都清）",
                "Delete everywhere"), 0xFFD93B3B, new Runnable() {
            @Override public void run() {
                if (o.pub) Col.unpublish(MgmtActivity.this, uid, null);
                com.clearblue.furrygamehub.data.Msg.clear(MgmtActivity.this,
                        com.clearblue.furrygamehub.data.Msg.COL, uid);
                Col.remove(MgmtActivity.this, uid);
                Sheet.dismissTop(MgmtActivity.this);
                rebuildSection("collections");
            }
        });
        LinearLayout close = Sheet.row(this, p, tr("关闭", "關閉", "Close"), null, p.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Sheet.dismissTop(MgmtActivity.this); }
        });
        box.addView(close);
        Sheet.show(this, p, box);
    }

    /** 数据健康：库到底缺了什么，一眼看数，不用去翻链接体检。 */
    private void buildHealth() {
        View mark = new View(this);
        anchor("health", mark);
        col.addView(mark);
        LinearLayout box = card();
        box.addView(sectionTitle(tr("数据健康", "資料健康", "Data health")));
        box.addView(Ui.tv(this, tr("这几个数只读本机库，不联网；缺图标、缺简介、缺链接的条目多，说明库要补。",
                        "這幾個數只讀本機庫，不聯網；缺圖標、缺簡介、缺連結的條目多，說明庫要補。",
                        "These read the local library only, no network. High missing counts mean the library needs a pass."),
                11, p.textSub));
        box.addView(Ui.spacer(this, 8));

        final LinearLayout out = Ui.col(this);
        box.addView(out);
        final Spin healthSpin = new Spin(this, Spin.colorOf(this, p), 2.2f);
        LinearLayout hRow = Ui.row(this);
        hRow.setGravity(Gravity.CENTER_VERTICAL);
        hRow.addView(healthSpin, new LinearLayout.LayoutParams(Ui.dp(this, 16), Ui.dp(this, 16)));
        hRow.addView(Ui.hspacer(this, 8));
        hRow.addView(Ui.tv(this, tr("正在数…", "正在數…", "Counting…"), 12, p.textSub));
        out.addView(hRow);
        /* 同上：健康这张卡原来没挂进 col，整块永远是空的 */
        col.addView(box);
        col.addView(Ui.spacer(this, 12));
        Bg.run("mgmt", new Runnable() {
            @Override public void run() {
                final java.util.List<long[]> v = com.clearblue.furrygamehub.data.AppDb.healthCounts(MgmtActivity.this);
                /* 下面这几份数据都在后台线程先读好：目录快照、本机称号、链接体检结果原来是在
                   UI 线程里现读现解析的，目录一大就是主线程几百毫秒起步，叠上数数据库那几条 COUNT 就是无响应。 */
                final JSONArray ucCache = com.clearblue.furrygamehub.data.CloudCard.loadUserCache(MgmtActivity.this);
                final java.util.List<String> myOwners;
                try {
                    myOwners = com.clearblue.furrygamehub.data.TitleStore.owners(MgmtActivity.this);
                } catch (Throwable t) {
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            if (healthSpin != null) healthSpin.setVisibility(View.GONE);
                            out.removeAllViews();
                            out.addView(Ui.tv(MgmtActivity.this, tr("库还没准备好", "庫還沒準備好", "Library not ready"),
                                    12, p.textSub));
                        }
                    });
                    return;
                }
                final int[] linkStat = new int[3];
                try {
                    java.util.Map<String, com.clearblue.furrygamehub.data.LinkHealth.Result> res =
                            com.clearblue.furrygamehub.data.LinkHealth.results(MgmtActivity.this);
                    for (com.clearblue.furrygamehub.data.LinkHealth.Result r : res.values()) {
                        if (r == null) continue;
                        if (com.clearblue.furrygamehub.data.LinkHealth.OK.equals(r.status)) linkStat[0]++;
                        else if (com.clearblue.furrygamehub.data.LinkHealth.DEAD.equals(r.status)) linkStat[1]++;
                        else if (com.clearblue.furrygamehub.data.LinkHealth.SUSPECT.equals(r.status)) linkStat[2]++;
                    }
                } catch (Throwable ignored) {
                }
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (healthSpin != null) healthSpin.setVisibility(View.GONE);
                        out.removeAllViews();
                        if (v.isEmpty()) {
                            out.addView(Ui.tv(MgmtActivity.this, tr("库还没准备好", "庫還沒準備好", "Library not ready"),
                                    12, p.textSub));
                            return;
                        }
                        long[] a = v.get(0);
                        long[] ic = v.get(1);
                        long[] noIcon = v.get(2);
                        long[] noDesc = v.get(3);
                        long[] noLink = v.get(4);
                        long[] noLinks = v.get(5);
                        long[] noTags = v.get(6);
                        long total = a[0];
                        out.addView(infoRow(tr("条目总数", "條目總數", "Entries"), String.valueOf(total)));
                        out.addView(infoRow(tr("图标数", "圖標數", "Icons"), String.valueOf(ic[0])));
                        out.addView(infoRow(tr("缺图标", "缺圖標", "Missing icons"), String.valueOf(noIcon[0])));
                        out.addView(infoRow(tr("缺简介", "缺簡介", "Missing description"), String.valueOf(noDesc[0])));
                        out.addView(infoRow(tr("缺主链接", "缺主連結", "Missing main link"), String.valueOf(noLink[0])));
                        out.addView(infoRow(tr("缺多平台链接", "缺多平台連結", "No platform links"), String.valueOf(noLinks[0])));
                        out.addView(infoRow(tr("无标签", "無標籤", "No tags"), String.valueOf(noTags[0])));
                        long dup = v.size() > 7 ? v.get(7)[0] : 0;
                        out.addView(infoRow(tr("重复条目（同包名多出）", "重複條目（同包名多出）", "Duplicates (same package)"),
                                String.valueOf(dup < 0 ? 0 : dup)));

                        /* 链接体检的结论：查过多少、失效多少、疑似被替换多少。
                           体检本身跑在 LinkHealthActivity，这里只读它的结果，不重复扫。 */
                        int okN = linkStat[0], deadN = linkStat[1], suspectN = linkStat[2];
                        out.addView(infoRow(tr("已查链接 · 可达", "已查連結 · 可達", "Checked · reachable"), String.valueOf(okN)));
                        out.addView(infoRow(tr("已查链接 · 失效", "已查連結 · 失效", "Checked · dead"), String.valueOf(deadN)));
                        out.addView(infoRow(tr("已查链接 · 疑似替换", "已查連結 · 疑似替換", "Checked · suspected swap"),
                                String.valueOf(suspectN)));
                        if (okN + deadN + suspectN == 0) {
                            out.addView(Ui.tv(MgmtActivity.this, tr("还没体检过任何链接：点下面的按钮去跑一遍，跑完这里就有数。",
                                            "還沒體檢過任何連結：點下面的按鈕去跑一遍，跑完這裡就有數。",
                                            "No link has been checked yet. Run a pass below and these numbers fill in."),
                                    10.5f, p.textSub));
                        }
                        TextView audit = pill(tr("去批量审计链接", "去批量審計連結", "Run a link audit"), false);
                        audit.setOnClickListener(new View.OnClickListener() {
                            @Override public void onClick(View v) {
                                try {
                                    startActivity(new android.content.Intent(MgmtActivity.this,
                                            com.clearblue.furrygamehub.link.LinkHealthActivity.class));
                                } catch (Throwable ignored) {
                                }
                            }
                        });
                        LinearLayout auditRow = Ui.row(MgmtActivity.this);
                        auditRow.setPadding(0, Ui.dp(MgmtActivity.this, 8), 0, 0);
                        auditRow.addView(audit);
                        out.addView(auditRow);
                        if (total <= 0) return;
                        long bad = noIcon[0] + noDesc[0] + noLink[0];
                        String verdict;
                        if (bad == 0) verdict = tr("各项都齐，库是健康的。", "各項都齊，庫是健康的。",
                                "Everything is filled in; the library looks healthy.");
                        else verdict = tr("合计 ", "合計 ", "Total ") + bad + tr(" 条待补（约 ",
                                " 條待補（約 ", " entries to fill (about ")
                                + (bad * 100 / total) + tr("%）", "%）", "%)");
                        out.addView(infoRow(tr("结论", "結論", "Summary"), verdict));

                        /* 本机与目录对不上：一边有称号一边没有，多半是撤销没发出去或者目录没更新 */
                        JSONArray ucT = ucCache;
                        java.util.List<String> mine = myOwners;
                        java.util.List<String> onlyMine = new java.util.ArrayList<String>();
                        int onlyCloud = 0;
                        for (String id : mine) {
                            String cloud = "";
                            for (int k = 0; ucT != null && k < ucT.length(); k++) {
                                JSONObject uu = ucT.optJSONObject(k);
                                if (uu != null && id.equals(uu.optString("id", ""))) {
                                    cloud = uu.optString("ti", "");
                                    break;
                                }
                            }
                            if (cloud.length() == 0) onlyMine.add(id);
                        }
                        for (int k = 0; ucT != null && k < ucT.length(); k++) {
                            JSONObject uu = ucT.optJSONObject(k);
                            if (uu == null) continue;
                            String cid = uu.optString("id", "");
                            if (cid.length() == 0 || mine.contains(cid)) continue;
                            if (uu.optString("ti", "").length() > 0) onlyCloud++;
                        }
                        if (!onlyMine.isEmpty() || onlyCloud > 0) {
                            out.addView(infoRow(tr("称号本机有、目录没有", "稱號本機有、目錄沒有", "Title here, none in directory"),
                                    onlyMine.size() + tr(" 个", " 個", "")));
                            out.addView(infoRow(tr("目录有称号、本机没记录", "目錄有稱號、本機沒記錄", "Title in directory, none here"),
                                    onlyCloud + tr(" 个", " 個", "")));
                            out.addView(Ui.tv(MgmtActivity.this, tr("前者说明撤销可能没发出去，或者目录还没刷新；后者是别人刚发的，重启后一般会自己同步。",
                                            "前者說明撤銷可能沒發出去，或者目錄還沒刷新；後者是別人剛發的，重啟後一般會自己同步。",
                                            "The first group usually means a revoke never reached the cloud; the second is freshly granted and syncs by itself."),
                                    10.5f, p.textSub));
                        }

                        /* 目录里还挂着已经过期的称号：别的手机读目录就会看到一条过期称号 */
                        final java.util.List<String> dead = new java.util.ArrayList<String>();
                        JSONArray uc = ucCache;
                        long now = System.currentTimeMillis();
                        for (int i = 0; uc != null && i < uc.length(); i++) {
                            JSONObject u = uc.optJSONObject(i);
                            if (u == null) continue;
                            long tex = u.optLong("tex", 0L);
                            if (tex > 0L && tex <= now && u.optString("ti", "").length() > 0) {
                                dead.add(u.optString("id", ""));
                            }
                        }
                        if (!dead.isEmpty()) {
                            out.addView(infoRow(tr("目录里过期的称号", "目錄裡過期的稱號", "Expired titles in directory"),
                                    dead.size() + tr(" 个", " 個", "")));
                            TextView fix = pill(tr("清理这些过期称号", "清理這些過期稱號", "Clear expired titles"), false);
                            fix.setOnClickListener(new View.OnClickListener() {
                                @Override public void onClick(View v) {
                                    fix.setEnabled(false);
                                    fix.setText(tr("正在清理…", "正在清理…", "Clearing…"));
                                    Bg.run("mgmt", new Runnable() {
                                        @Override public void run() {
                                            int ok = 0, bad = 0;
                                            for (String id : dead) {
                                                final Object lock = new Object();
                                                final boolean[] good = new boolean[]{false};
                                                CloudCard.publishTitle(MgmtActivity.this, id, "", new CloudCard.Done() {
                                                    @Override public void ok(String m) { synchronized (lock) { good[0] = true; lock.notifyAll(); } }
                                                    @Override public void fail(String m) { synchronized (lock) { lock.notifyAll(); } }
                                                });
                                                synchronized (lock) {
                                                    try { lock.wait(10000L); } catch (Throwable ignored) {}
                                                }
                                                if (good[0]) ok++; else bad++;
                                            }
                                            final int okF = ok, badF = bad;
                                            runOnUiThread(new Runnable() {
                                                @Override public void run() {
                                                    Toast.makeText(MgmtActivity.this,
                                                            tr("已清 " + okF + " 个", "已清 " + okF + " 個", "Cleared " + okF)
                                                                    + (badF > 0 ? tr("，失败 " + badF, "，失敗 " + badF, ", failed " + badF) : ""),
                                                            Toast.LENGTH_LONG).show();
                                                    try { recreate(); } catch (Throwable ignored) {}
                                                }
                                            });
                                        }
                                    });
                                }
                            });
                            out.addView(fix);
                        }
                    }
                });
            }
        });
    }

    private String dateOf(long at) {
        if (at <= 0) return "";
        return com.clearblue.furrygamehub.data.When.stamp(at);
    }

    /** CSV 里一个字段：逗号、引号、换行一律转义。 */
    private static String q(String v) {
        if (v == null) return "";
        return "\"" + v.replace("\"", "\"\"").replace("\n", " ") + "\"";
    }

    /** 对比度只写一位小数，1.7:1 这种读起来比 1.7241 直观。 */
    private static String fmt1(double v) {
        return String.format(java.util.Locale.US, "%.1f", v);
    }

    /**
     * 名片头像解码：同一个 base64 只解一次，并且按小尺寸采样。
     *
     * 以前每次重建名单都把每个人的整张名片图重新解一遍（还是全尺寸），
     * 人一多、焦点回来几次，主线程就被这些解码吃满了——表现就是「刚进来能滑，过一会整个页面不动」。
     */
    private static final android.util.LruCache<String, Bitmap> AV_CACHE =
            new android.util.LruCache<String, Bitmap>(12 * 1024 * 1024) {
                @Override protected int sizeOf(String k, Bitmap b) {
                    return b == null ? 0 : b.getByteCount();
                }
            };

    private Bitmap decodeAvatar(String b64) {
        if (b64 == null || b64.length() == 0) return null;
        String key = Integer.toHexString(b64.hashCode()) + ":" + b64.length();
        Bitmap hit = AV_CACHE.get(key);
        if (hit != null && !hit.isRecycled()) return hit;
        try {
            byte[] raw = Base64.decode(b64, Base64.NO_WRAP);
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(raw, 0, raw.length, o);
            int side = Math.max(1, Math.min(o.outWidth, o.outHeight));
            int sample = 1;
            /* 只留到头像够用的尺寸（96px 上限），别为了 50dp 的圆圈解一张 512 的图 */
            int want = Math.max(96, Ui.dp(this, 50) * 2);
            while (side / (sample * 2) >= want) sample *= 2;
            o.inJustDecodeBounds = false;
            o.inSampleSize = sample;
            o.inPreferredConfig = Bitmap.Config.ARGB_8888;
            Bitmap bmp = BitmapFactory.decodeByteArray(raw, 0, raw.length, o);
            if (bmp != null) AV_CACHE.put(key, bmp);
            return bmp;
        } catch (Throwable t) {
            return null;
        }
    }

    private Bitmap circle(Bitmap src, int sizePx) {
        if (src == null) return null;
        Bitmap out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        android.graphics.BitmapShader shader = new android.graphics.BitmapShader(
                src, android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP);
        float scale = sizePx / (float) Math.min(src.getWidth(), src.getHeight());
        android.graphics.Matrix m = new android.graphics.Matrix();
        m.postScale(scale, scale);
        m.postTranslate((sizePx - src.getWidth() * scale) / 2f, (sizePx - src.getHeight() * scale) / 2f);
        shader.setLocalMatrix(m);
        paint.setShader(shader);
        c.drawCircle(sizePx / 2f, sizePx / 2f, sizePx / 2f, paint);
        return out;
    }

    /** 本机账号：能发称号，看不到密码。 */
    private void buildAccounts() {
        View mark = new View(this);
        anchor("account", mark);
        col.addView(mark);
        LinearLayout box = card();
        box.addView(sectionTitle(tr("本机账号", "本機帳號", "Accounts on this device")));
        TextView hint = Ui.tv(this, tr("可以给任意账号发称号；密码在这台设备上只存盐与哈希，管理层也读不出来。",
                "可以給任意帳號發稱號；密碼在這台裝置上只存鹽與雜湊，管理層也讀不出來。",
                "You can grant titles to any account. Passwords are stored only as salt + hash, unreadable even here."),
                11, p.textSub);
        hint.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 8));
        if (glass) GlassPages.legible(this, p, hint);
        box.addView(hint);

        String cur = ProfileStore.id(this);
        JSONArray all = Account.all(this);
        for (int i = 0; all != null && i < all.length(); i++) {
            JSONObject a = all.optJSONObject(i);
            if (a == null) continue;
            final String id = a.optString("id", "");
            if (id.length() == 0) continue;
            if (i > 0) box.addView(divider());
            String name = a.optString("n", "");
            if (name.length() == 0) name = id;
            box.addView(accountRow(id, name, id.equals(cur), a.optLong("cre", a.optLong("at", 0))));
        }
        col.addView(box);
        col.addView(Ui.spacer(this, 12));
    }

    private View accountRow(final String id, String name, boolean isCur, long created) {
        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, Ui.dp(this, 9), 0, Ui.dp(this, 9));
        LinearLayout left = Ui.col(this);
        TextView n = Ui.tv(this, name + (isCur ? tr(" · 当前", " · 目前", " · current") : ""),
                13.5f, p.text, true);
        String ti = TitleStore.shown(this, id);
        TextView sub = Ui.tv(this, id + (ti.length() > 0 ? " · " + ti : "")
                        + (created > 0 ? " · " + com.clearblue.furrygamehub.data.When.stamp(created).substring(0, 10) : ""),
                11, p.textSub);
        sub.setPadding(0, Ui.dp(this, 2), 0, 0);
        if (glass) {
            GlassPages.legible(this, p, n);
            GlassPages.legible(this, p, sub);
        }
        LinearLayout nameLine = Ui.row(this);
        nameLine.setGravity(Gravity.CENTER_VERTICAL);
        nameLine.addView(com.clearblue.furrygamehub.data.Online.dot(this,
                com.clearblue.furrygamehub.data.Online.isOnline(this, id)));
        nameLine.addView(Ui.hspacer(this, 5));
        nameLine.addView(n);
        left.addView(nameLine);
        left.addView(sub);
        row.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView b = pill(ti.length() > 0 ? tr("改称号", "改稱號", "Title") : tr("发称号", "發稱號", "Grant"),
                ti.length() == 0);
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { titleSheet(id); }
        });
        row.addView(b);
        TextView plus = pill("＋", false);
        plus.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { titleSheet(id, true); }
        });
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.leftMargin = Ui.dp(this, 6);
        row.addView(plus, plp);
        return row;
    }

    /** 按 ID 发称号（本机没这个账号也行，等对方上传时就能对上）。 */
    private void buildGrant() {
        View mark = new View(this);
        anchor("titles", mark);
        col.addView(mark);
        LinearLayout box = card();
        box.addView(sectionTitle(tr("按 ID 发称号", "按 ID 發稱號", "Grant by ID")));
        final EditText idIn = input("", tr("对方用户 ID", "對方使用者 ID", "Their user ID"));
        idIn.setSingleLine(true);
        box.addView(idIn, wrapLp());
        TextView go = pill(tr("按这个 ID 发称号", "按這個 ID 發稱號", "Grant to this ID"), true);
        LinearLayout r = Ui.row(this);
        r.setPadding(0, Ui.dp(this, 10), 0, 0);
        r.addView(go);
        box.addView(r);
        go.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String id = idIn.getText() == null ? "" : idIn.getText().toString().trim()
                        .replace(" ", "");
                if (id.length() < 3) {
                    Toast.makeText(MgmtActivity.this, tr("ID 太短", "ID 太短", "ID is too short"),
                            Toast.LENGTH_SHORT).show();
                    return;
                }
                titleSheet(id);
            }
        });
        col.addView(box);
        col.addView(Ui.spacer(this, 12));
    }

    /** 已发出的称号，可以就地撤销。 */
    private void buildTable() {
        JSONObject all = TitleStore.all(this);
        java.util.Iterator<String> it = all.keys();
        java.util.List<String> ids = new java.util.ArrayList<String>();
        while (it.hasNext()) ids.add(it.next());
        if (ids.isEmpty()) return;

        View mark = new View(this);
        anchor("table", mark);
        col.addView(mark);
        LinearLayout box = card();
        box.addView(sectionTitle(tr("已发出的称号", "已發出的稱號", "Titles granted")));
        /* 限时的排前面、快到期的更靠前，永久的最后；同一档里按 ID 排 */
        /* 每条都现读一次本机存档，排序要比较 log n 轮，称号多了就是上千次 JSON 解析堆在主线程上。
           这里先一次性把到期的时刻取出来放进表，排序只查表。 */
        final java.util.HashMap<String, Long> expOf = new java.util.HashMap<String, Long>();
        for (int i = 0; i < ids.size(); i++) {
            String id = ids.get(i);
            long e = TitleStore.exp(this, id);
            if (e <= 0L) e = TitleStore.remoteExp(this, id);
            expOf.put(id, e);
        }
        java.util.Collections.sort(ids, new java.util.Comparator<String>() {
            @Override public int compare(String a, String b) {
                Long oa = expOf.get(a), ob = expOf.get(b);
                long ea = oa == null ? 0L : oa;
                long eb = ob == null ? 0L : ob;
                if (ea == 0L && eb != 0L) return 1;
                if (eb == 0L && ea != 0L) return -1;
                if (ea != eb) return ea < eb ? -1 : 1;
                return a.compareTo(b);
            }
        });
        /* 七天之内到期的一律先提醒一次，别等过期了才发现 */
        final long soonAt = System.currentTimeMillis() + 7L * 86400000L;
        java.util.List<String> soon = new java.util.ArrayList<String>();
        for (int i = 0; i < ids.size(); i++) {
            String id = ids.get(i);
            long e = TitleStore.exp(this, id);
            if (e <= 0L) e = TitleStore.remoteExp(this, id);
            if (e > 0L && e <= soonAt) soon.add(id + " · " + TitleStore.shown(this, id) + " · "
                    + com.clearblue.furrygamehub.data.When.stamp(e));
        }
        if (!soon.isEmpty()) {
            LinearLayout warn = Ui.col(this);
            warn.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 6));
            warn.addView(Ui.tv(this, tr(soon.size() + " 个称号将在 7 天内到期", soon.size() + " 個稱號將在 7 天內到期",
                    soon.size() + " titles expire within 7 days"), 12, 0xFFC8861A, true));
            for (int i = 0; i < soon.size(); i++) {
                warn.addView(Ui.tv(this, soon.get(i), 11, p.textSub));
            }
            box.addView(warn);
        }
        for (int i = 0; i < ids.size(); i++) {
            final String id = ids.get(i);
            if (i > 0) box.addView(divider());
            LinearLayout row = Ui.row(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
            LinearLayout left = Ui.col(this);
            LinearLayout tRow = Ui.row(this);
            tRow.setGravity(Gravity.CENTER_VERTICAL);
            String ti = TitleStore.shown(this, id);
            long exp = TitleStore.exp(this, id);
            if (exp <= 0L) exp = TitleStore.remoteExp(this, id);
            String subTxt = id + (exp > 0L ? " · " + tr("到期 ", "到期 ", "expires ")
                    + com.clearblue.furrygamehub.data.When.stamp(exp).substring(0, 10) : "");
            TextView sub = Ui.tv(this, subTxt, 11, p.textSub);
            sub.setPadding(0, Ui.dp(this, 2), 0, 0);
            if (glass) {
                GlassPages.legible(this, p, sub);
            }
            if (ti.length() > 0) {
                tRow.addView(TitleLook.chip(this, p, ti, TitleStore.shownStyle(this, id)));
            } else {
                tRow.addView(Ui.tv(this, tr("（没有称号）", "（沒有稱號）", "(no title)"), 11, p.textSub));
            }
            left.addView(tRow);
            left.addView(sub);
            row.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView del = pill(tr("撤销", "撤銷", "Revoke"), false);
            del.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    revokeTitle(id);
                }
            });
            TextView plus2 = pill("＋", false);
            plus2.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { titleSheet(id, true); }
            });
            LinearLayout.LayoutParams plp2 = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            plp2.leftMargin = Ui.dp(this, 6);
            row.addView(plus2, plp2);
            row.addView(del);
            box.addView(row);
        }
        col.addView(box);
        col.addView(Ui.spacer(this, 12));
    }

    /**
     * 称号一致性自检：把「云端称号主题」和「本机存的」逐个人对一遍。
     * 用户反复遇到「我这有、他那没有」「撤不掉」，根子就是三处副本各说各的，
     * 这里不猜，直接把不一致列出来，并给两种修法：以云端为准，或以本机重发。
     */
    private void buildTitleCheck() {
        LinearLayout box = card();
        box.addView(sectionTitle(tr("称号一致性自检", "稱號一致性自檢", "Title consistency check")));
        box.addView(Ui.tv(this, tr("逐个账号读一次云端称号，跟本机这份比文字和配色。查到不一致会列出原因，可以按云端改本机，也可以把本机这条重发上去。",
                        "逐個帳號讀一次雲端稱號，跟本機這份比文字和配色。查到不一致會列出原因，可以按雲端改本機，也可以把本機這條重發上去。",
                        "Reads each account's cloud title and compares text and colours with this phone's copy. Mismatches can be fixed either way."),
                11, p.textSub));

        final LinearLayout out = Ui.col(this);
        out.setPadding(0, Ui.dp(this, 8), 0, 0);
        box.addView(out);
        final TextView go = pill(tr("开始检查", "開始檢查", "Run check"), true);
        LinearLayout r = Ui.row(this);
        r.setPadding(0, Ui.dp(this, 10), 0, 0);
        r.addView(go);
        box.addView(r);
        col.addView(box);
        col.addView(Ui.spacer(this, 12));

        final Runnable[] run = new Runnable[1];
        go.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                go.setEnabled(false);
                out.removeAllViews();
                LinearLayout st = Ui.row(MgmtActivity.this);
                st.setGravity(Gravity.CENTER_VERTICAL);
                final Spin sp = new Spin(MgmtActivity.this, Spin.colorOf(MgmtActivity.this, p), 2.2f);
                st.addView(sp, new LinearLayout.LayoutParams(Ui.dp(MgmtActivity.this, 16), Ui.dp(MgmtActivity.this, 16)));
                st.addView(Ui.hspacer(MgmtActivity.this, 8));
                final TextView msg = Ui.tv(MgmtActivity.this, tr("正在收集名单…", "正在收集名單…", "Collecting…"),
                        12, p.textSub);
                st.addView(msg);
                out.addView(st);
                final String[] doneMsg = new String[]{""};
                run[0] = new Runnable() {
                    @Override public void run() {
                        /* 名单：本机记着的称号 + 目录里带 ti 的人，最多查 12 个，免得把公共 broker 拖死 */
                        java.util.LinkedHashMap<String, String> ids = new java.util.LinkedHashMap<String, String>();
                        JSONObject mine = TitleStore.all(MgmtActivity.this);
                        java.util.Iterator<String> it = mine.keys();
                        while (it.hasNext()) {
                            String k = it.next();
                            if (ids.size() >= 12) break;
                            ids.put(k, "local");
                        }
                        JSONArray users = CloudCard.loadUserCache(MgmtActivity.this);
                        for (int i = 0; users != null && i < users.length() && ids.size() < 12; i++) {
                            JSONObject o = users.optJSONObject(i);
                            if (o == null) continue;
                            if (o.optInt("kl", 0) == 1 || o.optInt("tomb", 0) == 1) continue;
                            String id = o.optString("id", "");
                            if (id.length() == 0 || ids.containsKey(id)) continue;
                            if (o.optString("ti", "").length() > 0) ids.put(id, "idx");
                        }
                        final java.util.List<String> order = new java.util.ArrayList<String>(ids.keySet());
                        final int total = order.size();
                        if (total == 0) {
                            runOnUiThread(new Runnable() {
                                @Override public void run() {
                                    out.removeAllViews();
                                    out.addView(Ui.tv(MgmtActivity.this,
                                            tr("本机和目录里都没有称号记录，没得比。", "本機和目錄裡都沒有稱號記錄，沒得比。",
                                                    "No titles on this phone or in the directory, nothing to compare."),
                                            11.5f, p.textSub));
                                    go.setEnabled(true);
                                }
                            });
                            return;
                        }
                        final java.util.List<String[]> bad = new java.util.ArrayList<String[]>();
                        int okCount = 0;
                        for (int i = 0; i < total; i++) {
                            final String id = order.get(i);
                            final int at = i;
                            runOnUiThread(new Runnable() {
                                @Override public void run() {
                                    msg.setText(tr("正在读云端称号 " + (at + 1) + "/" + total + "…",
                                            "正在讀雲端稱號 " + (at + 1) + "/" + total + "…",
                                            "Reading cloud titles " + (at + 1) + "/" + total + "…"));
                                }
                            });
                            JSONObject cloud = null;
                            try { cloud = CloudCard.fetchTitle(MgmtActivity.this, id); } catch (Throwable ignored) {}
                            String ct = "", cs = "", reason = ""; String tlJson = "";
                            if (cloud != null) {
                                JSONArray tl = cloud.optJSONArray("tl");
                                if (tl != null && tl.length() == 0) {
                                    ct = "";
                                } else if (tl != null) {
                                    try { tlJson = tl.toString(); } catch (Throwable ignored) {}
                                    int sel = cloud.optInt("sel", 0);
                                    if (sel < 0 || sel >= tl.length()) sel = 0;
                                    JSONObject e = tl.optJSONObject(sel);
                                    if (e != null) { ct = TitleStore.clean(e.optString("t", "")); cs = e.optString("s", ""); }
                                } else {
                                    ct = TitleStore.clean(cloud.optString("t", ""));
                                    cs = cloud.optString("s", "");
                                }
                            }
                            String lt = TitleStore.shown(MgmtActivity.this, id);
                            String ls = com.clearblue.furrygamehub.ui.TitleLook.pack(
                                    TitleStore.shownStyle(MgmtActivity.this, id));
                            if (cloud == null) {
                                if (lt.length() > 0) reason = tr("读不到云端这份（可能网络断了）", "讀不到雲端這份（可能網路斷了）", "Cloud copy unreadable (network?)");
                            } else if (ct.length() == 0 && lt.length() == 0) {
                                okCount++;
                                continue;
                            } else if (ct.length() == 0) {
                                reason = tr("本机有、云端是空的", "本機有、雲端是空的", "On this phone only");
                            } else if (lt.length() == 0) {
                                reason = tr("云端有、本机没有", "雲端有、本機沒有", "On the cloud only");
                            } else if (!ct.equals(lt)) {
                                reason = tr("文字不同：云端 " + ct + " / 本机 " + lt,
                                        "文字不同：雲端 " + ct + " / 本機 " + lt,
                                        "Text differs: cloud " + ct + " / local " + lt);
                            } else if (cs.length() > 0 && !cs.equals(ls)) {
                                reason = tr("文字一样、配色不同", "文字一樣、配色不同", "Same text, different colours");
                            } else {
                                okCount++;
                                continue;
                            }
                            bad.add(new String[]{id, ct, cs, lt, ls, reason, tlJson});
                        }
                        final int okFinal = okCount;
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                out.removeAllViews();
                                TextView summary = Ui.tv(MgmtActivity.this,
                                        tr("一致 " + okFinal + " 个，不一致 " + bad.size() + " 个。",
                                                "一致 " + okFinal + " 個，不一致 " + bad.size() + " 個。",
                                                okFinal + " consistent, " + bad.size() + " mismatched."),
                                        12, p.text, true);
                                if (glass) GlassPages.legible(MgmtActivity.this, p, summary);
                                out.addView(summary);
                                if (bad.isEmpty()) {
                                    out.addView(Ui.tv(MgmtActivity.this,
                                            tr("三处副本是一致的，暂时没有要修的。", "三處副本是一致的，暫時沒有要修的。",
                                                    "All copies agree; nothing to fix right now."),
                                            11, p.textSub));
                                } else {
                                    /* 不一致的可以导出成 CSV，发给别人或留档 */
                                    TextView csvOut = pill(tr("导出不一致清单", "匯出不一致清單", "Export mismatches"), false);
                                    csvOut.setTextSize(11f);
                                    csvOut.setOnClickListener(new View.OnClickListener() {
                                        @Override public void onClick(View v) {
                                            try {
                                                StringBuilder sb = new StringBuilder();
                                                sb.append("id,reason,cloud,local,expiry\n");
                                                for (String[] b : bad) {
                                                    sb.append(q(b[0])).append(',').append(q(b[5])).append(',')
                                                            .append(q(b[1])).append(',').append(q(b[3])).append(',')
                                                            .append(q(TitleStore.exp(MgmtActivity.this, b[0]) > 0L
                                                                    ? com.clearblue.furrygamehub.data.When.stamp(
                                                                    TitleStore.exp(MgmtActivity.this, b[0])) : ""))
                                                            .append('\n');
                                                }
                                                java.io.File dir = new java.io.File(getCacheDir(), "link-export");
                                                if (!dir.exists()) dir.mkdirs();
                                                java.io.File f = new java.io.File(dir, "fgh-titlecheck-"
                                                        + new java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.US)
                                                        .format(new java.util.Date()) + ".csv");
                                                java.io.FileOutputStream fo = new java.io.FileOutputStream(f);
                                                fo.write(sb.toString().getBytes("UTF-8"));
                                                fo.flush();
                                                fo.close();
                                                android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_SEND);
                                                i.setType("text/csv");
                                                i.putExtra(android.content.Intent.EXTRA_STREAM,
                                                        ExportProvider.uriFor(MgmtActivity.this, f));
                                                i.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
                                                startActivity(android.content.Intent.createChooser(i,
                                                        tr("导出称号自检", "匯出稱號自檢", "Export title check")));
                                            } catch (Throwable t) {
                                                tip(tr("导出失败：缓存目录不可写", "匯出失敗：快取目錄不可寫",
                                                        "Export failed: cache is not writable"));
                                            }
                                        }
                                    });
                                    out.addView(csvOut);
                                }
                                for (int i = 0; i < bad.size(); i++) {
                                    final String[] b = bad.get(i);
                                    LinearLayout row = Ui.col(MgmtActivity.this);
                                    row.setPadding(0, Ui.dp(MgmtActivity.this, 9), 0, Ui.dp(MgmtActivity.this, 9));
                                    row.addView(Ui.tv(MgmtActivity.this, b[0], 12.5f, p.text, true));
                                    TextView why = Ui.tv(MgmtActivity.this, b[5], 11, 0xFFC8861A);
                                    why.setPadding(0, Ui.dp(MgmtActivity.this, 3), 0, Ui.dp(MgmtActivity.this, 6));
                                    row.addView(why);
                                    FlowLayout btns = new FlowLayout(MgmtActivity.this, Ui.dp(MgmtActivity.this, 8),
                                            Ui.dp(MgmtActivity.this, 8));
                                    TextView useCloud = pill(tr("按云端改本机", "按雲端改本機", "Use cloud copy"), false);
                                    useCloud.setTextSize(11f);
                                    useCloud.setOnClickListener(new View.OnClickListener() {
                                        @Override public void onClick(View v) {
                                            if (b[1].length() == 0 && b[6].length() == 0) {
                                                TitleStore.forget(MgmtActivity.this, b[0]);
                                            } else if (b[6].length() > 0) {
                                                /* 云端是整份列表：整份搬过来，别只搬现在显示那一条 */
                                                try {
                                                    JSONArray tl = new JSONArray(b[6]);
                                                    int sel = 0;
                                                    for (int k = 0; k < tl.length(); k++) {
                                                        JSONObject e = tl.optJSONObject(k);
                                                        if (e != null && TitleStore.clean(e.optString("t", "")).equals(b[1])) {
                                                            sel = k;
                                                            break;
                                                        }
                                                    }
                                                    TitleStore.setRemoteList(MgmtActivity.this, b[0], tl, sel);
                                                    TitleStore.mergeFromRemote(MgmtActivity.this, b[0], tl);
                                                    TitleStore.select(MgmtActivity.this, b[0], sel);
                                                } catch (Throwable ignored) {
                                                    int[] look = b[2].length() == 0
                                                            ? com.clearblue.furrygamehub.ui.TitleLook.defaults()
                                                            : com.clearblue.furrygamehub.ui.TitleLook.unpack(b[2]);
                                                    TitleStore.setRemote(MgmtActivity.this, b[0], b[1], look);
                                                    TitleStore.set(MgmtActivity.this, b[0], b[1]);
                                                    TitleStore.setStyle(MgmtActivity.this, b[0], look);
                                                }
                                            } else {
                                                int[] look = b[2].length() == 0 ? com.clearblue.furrygamehub.ui.TitleLook.defaults()
                                                        : com.clearblue.furrygamehub.ui.TitleLook.unpack(b[2]);
                                                TitleStore.setRemote(MgmtActivity.this, b[0], b[1], look);
                                                TitleStore.set(MgmtActivity.this, b[0], b[1]);
                                                TitleStore.setStyle(MgmtActivity.this, b[0], look);
                                            }
                                            Audit.note(MgmtActivity.this, Audit.GRANT, b[0],
                                                    tr("自检修复 · 按云端改本机 · ", "自檢修復 · 按雲端改本機 · ",
                                                            "Self-check fix · adopted cloud · ") + b[1]);
                                            tip(tr("已按云端对齐：" + b[0], "已按雲端對齊：" + b[0], "Aligned to cloud: " + b[0]));
                                        }
                                    });
                                    TextView useLocal = pill(tr("把本机重发上去", "把本機重發上去", "Republish local"), true);
                                    useLocal.setTextSize(11f);
                                    useLocal.setOnClickListener(new View.OnClickListener() {
                                        @Override public void onClick(View v) {
                                            if (b[3].length() == 0) {
                                                revokeTitle(b[0]);
                                                return;
                                            }
                                            final int[] look = b[4].length() == 0
                                                    ? com.clearblue.furrygamehub.ui.TitleLook.defaults()
                                                    : com.clearblue.furrygamehub.ui.TitleLook.unpack(b[4]);
                                            final String t = b[3];
                                            final String tid = b[0];
                                            CloudCard.publishTitle(MgmtActivity.this, tid, t, look, new CloudCard.Done() {
                                                @Override public void ok(String m) {
                                                    Audit.note(MgmtActivity.this, Audit.GRANT, tid,
                                                            tr("自检修复 · 按本机重发 · ", "自檢修復 · 按本機重發 · ",
                                                                    "Self-check fix · republished local · ") + t);
                                                    runOnUiThread(new Runnable() {
                                                        @Override public void run() {
                                                            tip(tr("已把本机这条重发：" + tid, "已把本機這條重發：" + tid,
                                                                    "Republished from this phone: " + tid));
                                                        }
                                                    });
                                                }
                                                @Override public void fail(final String m) {
                                                    runOnUiThread(new Runnable() {
                                                        @Override public void run() {
                                                            tip(tr("重发失败：" + m, "重發失敗：" + m, "Republish failed: " + m));
                                                        }
                                                    });
                                                }
                                            });
                                        }
                                    });
                                    btns.addView(useCloud);
                                    btns.addView(useLocal);
                                    row.addView(btns);
                                    out.addView(row);
                                    if (i != bad.size() - 1) out.addView(divider());
                                }
                                go.setEnabled(true);
                            }
                        });
                    }
                };
                Bg.run("mgmt", run[0]);
            }
        });
    }


    /** 等级与经验：只改一个账号的数值，别的设置一律不动。 */
    private void buildXpBox() {
        LinearLayout box = card();
        box.addView(sectionTitle(tr("等级与经验", "等級與經驗", "Levels & XP")));
        TextView note = Ui.tv(this, tr("留言要 10 级才解锁（点赞不限等级，随时可以点）。这里可以直接改某个账号的等级或经验；改别人时会把数值发到云端，那台手机下次启动自己拉回来。只影响等级，不碰其他设置。",
                        "留言要 10 級才解鎖（點讚不限等級，隨時可以點）。這裡可以直接改某個帳號的等級或經驗；改別人時會把數值發到雲端，那台手機下次啟動自己拉回來。只影響等級，不碰其他設定。",
                        "Posting unlocks at level 10; liking is never gated. You can set a level or XP total here; for another account the value goes to the cloud and that phone picks it up next launch. Nothing else is touched."),
                11.5f, p.textSub);
        note.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 10));
        note.setLineSpacing(Ui.dp(this, 3), 1f);
        if (glass) GlassPages.legible(this, p, note);
        box.addView(note);
        TextView open = pill(tr("管理等级与经验", "管理等級與經驗", "Manage levels"), true);
        open.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showXpSheet(); }
        });
        box.addView(open);
        col.addView(box);
        col.addView(Ui.spacer(this, 12));
    }

    private void showXpSheet() {
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, tr("等级与经验", "等級與經驗", "Levels & XP")));
        body.addView(Sheet.note(this, p, tr("填账号 ID；等级按 1—100 算，经验是总经验。改别人会把数值发到云端。",
                "填帳號 ID；等級按 1—100 算，經驗是總經驗。改別人會把數值發到雲端。",
                "Enter an account ID; level is 1–100, XP is the running total. Editing someone else publishes it.")));
        final String me = com.clearblue.furrygamehub.data.ProfileStore.id(this);
        final EditText idIn = input(me, tr("账号 ID", "帳號 ID", "Account ID"));
        idIn.setSingleLine(true);
        body.addView(idIn);
        final EditText lvIn = input("" + com.clearblue.furrygamehub.data.Xp.level(this, me),
                tr("等级（1—100）", "等級（1—100）", "Level (1–100)"));
        lvIn.setSingleLine(true);
        lvIn.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        body.addView(lvIn);
        final EditText xpIn = input("" + com.clearblue.furrygamehub.data.Xp.total(this, me),
                tr("总经验", "總經驗", "Total XP"));
        xpIn.setSingleLine(true);
        xpIn.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        body.addView(xpIn);

        TextView byLevel = pill(tr("按等级覆盖", "按等級覆蓋", "Apply level"), true);
        byLevel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String id = idIn.getText() == null ? "" : idIn.getText().toString().trim();
                if (id.length() == 0) return;
                int lv;
                try { lv = Integer.parseInt(lvIn.getText().toString().trim()); } catch (Throwable e) { lv = 1; }
                applyXp(id, lv, -1L);
                Sheet.dismissTop(MgmtActivity.this);
            }
        });
        body.addView(byLevel);
        TextView byXp = pill(tr("按经验覆盖", "按經驗覆蓋", "Apply XP"), false);
        byXp.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String id = idIn.getText() == null ? "" : idIn.getText().toString().trim();
                if (id.length() == 0) return;
                long xp;
                try { xp = Long.parseLong(xpIn.getText().toString().trim()); } catch (Throwable e) { xp = 0L; }
                applyXp(id, 0, xp);
                Sheet.dismissTop(MgmtActivity.this);
            }
        });
        body.addView(byXp);
        TextView close = pill(tr("关闭", "關閉", "Close"), false);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Sheet.dismissTop(MgmtActivity.this); }
        });
        body.addView(close);
        Sheet.show(this, p, body);
    }

    /** lv>0 按等级写；否则按总经验写。改自己就当场生效，改别人就发到云端等它启动拉。 */
    private void applyXp(final String id, int lv, long xp) {
        final String me = com.clearblue.furrygamehub.data.ProfileStore.id(this);
        if (id.equals(me)) {
            long before = com.clearblue.furrygamehub.data.Xp.total(this, id);
            if (lv > 0) com.clearblue.furrygamehub.data.Xp.setLevel(this, id, lv);
            else com.clearblue.furrygamehub.data.Xp.setTotal(this, id, xp);
            com.clearblue.furrygamehub.data.Xp.log(this, id,
                    (int) (com.clearblue.furrygamehub.data.Xp.total(this, id) - before), "管理层调整");
            android.widget.Toast.makeText(this, tr("已改：", "已改：", "Done: ")
                    + com.clearblue.furrygamehub.data.Xp.line(this, id), android.widget.Toast.LENGTH_SHORT).show();
            return;
        }
        long total = lv > 0 ? 0L : Math.max(0L, xp);
        if (lv > 0) {
            for (int i = 1; i < Math.max(1, Math.min(100, lv)); i++) {
                total += com.clearblue.furrygamehub.data.Xp.needFor(i);
            }
        }
        final int level = lv > 0 ? lv : com.clearblue.furrygamehub.data.Xp.levelOf(total);
        final long totalFinal = total;
        com.clearblue.furrygamehub.data.Xp.publish(this, id, totalFinal, level, new com.clearblue.furrygamehub.data.CloudCard.Done() {
            @Override public void ok(String msg) {
                android.widget.Toast.makeText(MgmtActivity.this, tr("已发到云端，等那台手机启动时拉取",
                        "已發到雲端，等那台手機啟動時拉取", "Sent; that phone picks it up next launch"),
                        android.widget.Toast.LENGTH_SHORT).show();
            }
            @Override public void fail(String msg) {
                android.widget.Toast.makeText(MgmtActivity.this, tr("没发出去，检查网络",
                        "沒發出去，檢查網路", "Not sent; check the network"),
                        android.widget.Toast.LENGTH_SHORT).show();
            }
        });
    }

    /** 已注销用户：自己注销掉的账号都记在云端账本里，管理层去那一页手动清干净。 */
    private void buildTombBox() {
        LinearLayout box = card();
        box.addView(sectionTitle(tr("已注销用户", "已註銷使用者", "Revoked users")));
        TextView note = Ui.tv(this, tr("自己注销掉的账号会记在这里的账本里。名片、四栏、称号已经清空，但账本上还留着这一笔；点进去可以逐个把云端剩下的记录也删干净，删掉之后就是真的全没了。",
                        "自己註銷掉的帳號會記在這裡的帳本裡。名片、四欄、稱號已經清空，但帳本上還留著這一筆；點進去可以逐個把雲端剩下的記錄也刪乾淨，刪掉之後就是真的全沒了。",
                        "Accounts that deleted themselves are listed in the cloud ledger. Their card, sections and title are already cleared, but the ledger entry remains; open it to wipe what is left so nothing survives."),
                11.5f, p.textSub);
        note.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 10));
        note.setLineSpacing(Ui.dp(this, 3), 1f);
        if (glass) GlassPages.legible(this, p, note);
        box.addView(note);
        TextView open = pill(tr("打开已注销用户", "打開已註銷使用者", "Open revoked users"), true);
        open.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { TombActivity.open(MgmtActivity.this); }
        });
        box.addView(open);
        col.addView(box);
        col.addView(Ui.spacer(this, 12));
    }

    private void buildFooter() {
        /* 崩溃日志：别人崩了报上来的都在这，谁、什么设备、什么时候、崩在哪一行 */
        LinearLayout box = card();
        box.addView(sectionTitle(tr("崩溃日志", "崩潰日誌", "Crash log")));
        TextView cnote = Ui.tv(this, tr("装机的人崩了会自动发一份上来；点进去能看是谁、什么设备、哪一版、崩在哪。",
                        "裝機的人崩了會自動發一份上來；點進去能看是誰、什麼裝置、哪一版、崩在哪。",
                        "Crashes from other installs are reported here; open it to see who, which device, which build and where."),
                11.5f, p.textSub);
        cnote.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 10));
        if (glass) GlassPages.legible(this, p, cnote);
        box.addView(cnote);
        TextView open = pill(tr("打开崩溃日志", "打開崩潰日誌", "Open crash log"), true);
        open.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { CrashLogsActivity.open(MgmtActivity.this); }
        });
        box.addView(open);
        col.addView(box);
        col.addView(Ui.spacer(this, 12));

        buildXpBox();

        buildTombBox();

        TextView off = Ui.tv(this, tr("关闭管理层", "關閉管理層", "Turn off management"), 13.5f, 0xFFFF5A5A, true);
        off.setGravity(Gravity.CENTER);
        off.setPadding(0, Ui.dp(this, 18), 0, Ui.dp(this, 10));
        off.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { offSheet(); }
        });
        col.addView(off);
        TextView tip = Ui.tv(this, tr("关掉之后设置里的入口就消失，要再用得重新拿激活文件。称号不会因此丢失。",
                "關掉之後設定裡的入口就消失，要再用得重新拿啟用檔案。稱號不會因此遺失。",
                "Once off, the settings entry disappears and you need the activation file again. Titles are kept."),
                11, p.textSub);
        tip.setGravity(Gravity.CENTER);
        tip.setLineSpacing(Ui.dp(this, 3), 1f);
        if (glass) GlassPages.legible(this, p, tip);
        col.addView(tip);
    }

    private void offSheet() {
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, tr("关掉管理层？", "關掉管理層？", "Turn off management?")));
        body.addView(Sheet.note(this, p, tr("设置里的「管理层」入口会消失，已发的称号、下载记录都还在。再用要重新选一次激活文件。",
                "設定裡的「管理層」入口會消失，已發的稱號、下載記錄都還在。再用要重新選一次啟用檔案。",
                "The settings entry disappears; titles and download counts stay. You would need the activation file again.")));
        TextView yes = Ui.tv(this, tr("确认关闭", "確認關閉", "Yes, turn it off"), 14, 0xFFFF5A5A, true);
        yes.setPadding(0, Ui.dp(this, 14), 0, Ui.dp(this, 4));
        yes.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Mgmt.off(MgmtActivity.this);
                Sheet.dismissTop(MgmtActivity.this);
                Toast.makeText(MgmtActivity.this, tr("管理层已关闭", "管理層已關閉", "Management turned off"),
                        Toast.LENGTH_SHORT).show();
                finish();
            }
        });
        body.addView(yes);
        TextView no = Ui.tv(this, tr("先算了", "先算了", "Not now"), 13, p.textSub);
        no.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 2));
        no.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Sheet.dismissTop(MgmtActivity.this); }
        });
        body.addView(no);
        Sheet.show(this, p, body);
    }

    /** 发称号的小弹层：文字 + 四样颜色（色块底、文字色、圆标色、头像框那一圈），下面有实时预览。 */
    private void titleSheet(final String id) {
        titleSheet(id, false);
    }

    /** blank=true：不预填现有称号和配色，直接写新的（就是「再加一个称号」）。 */
    private void titleSheet(final String id, final boolean blank) {
        final LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, tr("给 ", "給 ", "Title for ") + id));
        final EditText in = input(blank ? "" : TitleStore.get(this, id),
                tr("称号（最多 10 字，显示在名字后面）", "稱號（最多 10 字，顯示在名字後面）",
                        "Title (max 10 chars, shown after the name)"));
        in.setSingleLine(true);
        in.setInputType(InputType.TYPE_CLASS_TEXT);
        body.addView(in, wrapLp());

        /* 预设称号：平时只摆前五个，点「更多」把剩下的逐个补出来；
           「自定义」永远压在最后，点了就能自己起一个名字。 */
        final FlowLayout presets = new FlowLayout(this, Ui.dp(this, 8), Ui.dp(this, 8));
        presets.setPadding(0, Ui.dp(this, 10), 0, 0);
        final String[] P = TitleStore.PRESETS;
        final int FIRST = 5;

        final TextView customPill = pill(tr("自定义", "自訂", "Custom"), false);
        customPill.setTextSize(11.5f);
        customPill.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { customNameSheet(in); }
        });
        final TextView morePill = pill(tr("更多 ∨", "更多 ∨", "More ∨"), false);
        morePill.setTextSize(11.5f);

        final android.os.Handler ph = new android.os.Handler(android.os.Looper.getMainLooper());
        final Runnable[] reveal = new Runnable[1];
        final int[] at = {Math.min(FIRST, P.length)};
        reveal[0] = new Runnable() {
            @Override public void run() {
                if (at[0] >= P.length) return;
                final String t = P[at[0]++];
                presets.removeView(customPill);
                TextView c = pill(t, false);
                c.setTextSize(11.5f);
                c.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        in.setText(t);
                        in.setSelection(in.getText() == null ? 0 : in.getText().length());
                    }
                });
                presets.addView(c);
                presets.addView(customPill);
                if (at[0] < P.length) ph.postDelayed(reveal[0], 90);
            }
        };
        for (int i = 0; i < Math.min(FIRST, P.length); i++) {
            final String t = P[i];
            TextView c = pill(t, false);
            c.setTextSize(11.5f);
            c.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    in.setText(t);
                    in.setSelection(in.getText() == null ? 0 : in.getText().length());
                }
            });
            presets.addView(c);
        }
        if (P.length > FIRST) {
            morePill.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    presets.removeView(morePill);
                    reveal[0].run();
                }
            });
            presets.addView(morePill);
        }
        presets.addView(customPill);
        body.addView(presets);

        /* 这个人已经有的称号：一个账号可以有多个，点一下载入到上面接着改，长按删掉一个 */
        final org.json.JSONArray mine = TitleStore.shownList(this, id);
        if (mine.length() > 0) {
            TextView mineTip = Ui.tv(this, tr("对方现在有 " + mine.length() + " 个称号：点一下载入，长按删掉一个",
                            "對方現在有 " + mine.length() + " 個稱號：點一下載入，長按刪掉一個",
                            "This account has " + mine.length() + " titles: tap to load, long-press to delete one"),
                    11, p.textSub);
            mineTip.setPadding(0, Ui.dp(this, 12), 0, 0);
            body.addView(mineTip);
        }
        final FlowLayout mineRow = new FlowLayout(this, Ui.dp(this, 8), Ui.dp(this, 8));
        mineRow.setPadding(0, Ui.dp(this, 7), 0, 0);
        body.addView(mineRow);

        /* 当前这套配色：本机发过的接着改，没发过就是默认那套 */
        /* 新称号的配色默认接上一次发出去时选的那套：一直是写死的金色，
           才会出现「两条称号明明不是一种颜色，发出去却一模一样」 */
        final int[] look = !blank && TitleStore.get(this, id).length() > 0
                ? TitleStore.style(this, id) : lastLook(this);

        final int ppx = Ui.dp(this, 46);
        LinearLayout prevBox = Ui.row(this);
        prevBox.setGravity(Gravity.CENTER_VERTICAL);
        prevBox.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 4));
        final ImageView prevAv = new ImageView(this);
        prevAv.setLayoutParams(new LinearLayout.LayoutParams(ppx, ppx));
        final LinearLayout chipBox = Ui.row(this);
        chipBox.setGravity(Gravity.CENTER_VERTICAL);
        prevBox.addView(prevAv);
        prevBox.addView(Ui.hspacer(this, Ui.dp(this, 10)));
        prevBox.addView(chipBox);
        body.addView(prevBox);
        TextView prevTip = Ui.tv(this, tr("预览：头像右下角的小圆标与外面那一圈都会跟着走",
                "預覽：頭像右下角的小圓標與外面那一圈都會跟著走",
                "Preview: the corner badge and the outer ring follow these colours"), 10.5f, p.textSub);
        body.addView(prevTip);

        final TextView contrastWarn = Ui.tv(this, "", 11, 0xFFC8861A);
        contrastWarn.setPadding(0, Ui.dp(this, 8), 0, 0);
        contrastWarn.setVisibility(View.GONE);
        final TextView fixFg = pill(tr("字色改成白/黑", "字色改成白/黑", "Fix text colour"), false);
        fixFg.setTextSize(11f);
        fixFg.setVisibility(View.GONE);

        final Runnable refresh = new Runnable() {
            @Override public void run() {
                String t = in.getText() == null ? "" : TitleStore.clean(in.getText().toString());
                Bitmap base = com.clearblue.furrygamehub.ui.DefaultAvatar.bitmap(ppx,
                        com.clearblue.furrygamehub.ui.DefaultAvatar.tintFor(id));
                prevAv.setImageBitmap(TitleLook.avatar(base, ppx, look, t.length() > 0));
                chipBox.removeAllViews();
                if (t.length() > 0) chipBox.addView(TitleLook.chip(MgmtActivity.this, p, t, look));
                /* 底色和字色挨太近时提前提醒：发出去以后在别人屏幕上就是一块糊住的色斑 */
                double ratio = TitleLook.contrast(look[1], look[0]);
                if (ratio < 3.0) {
                    contrastWarn.setText(tr("这套配色对比度只有 " + fmt1(ratio) + ":1，浅底白字在户外基本看不清，建议换个字色。",
                            "這套配色對比度只有 " + fmt1(ratio) + ":1，淺底白字在戶外基本看不清，建議換個字色。",
                            "Contrast is only " + fmt1(ratio) + ":1; light text on a light chip is unreadable outdoors."));
                    contrastWarn.setVisibility(View.VISIBLE);
                    fixFg.setVisibility(View.VISIBLE);
                } else {
                    contrastWarn.setVisibility(View.GONE);
                    fixFg.setVisibility(View.GONE);
                }
            }
        };
        in.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {
            }
            @Override public void afterTextChanged(android.text.Editable e) {
                refresh.run();
            }
        });
        refresh.run();

        final Runnable fillMine = new Runnable() {
            @Override public void run() {
                mineRow.removeAllViews();
                for (int i = 0; i < mine.length(); i++) {
                    final org.json.JSONObject it = mine.optJSONObject(i);
                    if (it == null) continue;
                    final String t = TitleStore.clean(it.optString("t", ""));
                    if (t.length() == 0) continue;
                    final int at = i;
                    final int[] lk = TitleLook.unpack(it.optString("s", ""));
                    TextView chip = TitleLook.chip(MgmtActivity.this, p, t, lk);
                    chip.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            in.setText(t);
                            in.setSelection(in.getText() == null ? 0 : in.getText().length());
                            System.arraycopy(lk, 0, look, 0, Math.min(lk.length, look.length));
                            refresh.run();
                        }
                    });
                    chip.setOnLongClickListener(new View.OnLongClickListener() {
                        @Override public boolean onLongClick(View v) {
                            TitleStore.removeAt(MgmtActivity.this, id, at);
                            String rest = TitleStore.get(MgmtActivity.this, id);
                            if (rest.length() == 0) CloudCard.publishTitle(MgmtActivity.this, id, "", null);
                            else CloudCard.publishTitle(MgmtActivity.this, id, rest,
                                    TitleStore.style(MgmtActivity.this, id), null);
                            Sheet.dismissTop(MgmtActivity.this);
                            refreshUsers();
                            Toast.makeText(MgmtActivity.this, tr("已删掉「" + t + "」",
                                    "已刪掉「" + t + "」", "Removed " + t + ""),
                                    Toast.LENGTH_SHORT).show();
                            return true;
                        }
                    });
                    mineRow.addView(chip);
                }
            }
        };
        fillMine.run();

        body.addView(colorRow(tr("称号底色", "稱號底色", "Chip background"), TitleLook.BG, look, 0, refresh));
        body.addView(colorRow(tr("文字颜色", "文字顏色", "Chip text"), TitleLook.FG, look, 1, refresh));
        body.addView(colorRow(tr("右下角圆标", "右下角圓標", "Corner badge"), TitleLook.ICON, look, 2, refresh));
        body.addView(colorRow(tr("圆标里的勾", "圓標裡的勾", "Badge tick"), TitleLook.TICK, look, 4, refresh));
        body.addView(colorRow(tr("头像框（那一圈）", "頭像框（那一圈）", "Avatar ring"), TitleLook.RING, look, 3, refresh));

        body.addView(contrastWarn);
        LinearLayout fixRow = Ui.row(this);
        fixRow.setPadding(0, Ui.dp(this, 6), 0, 0);
        fixRow.addView(fixFg);
        body.addView(fixRow);
        fixFg.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                /* 底色亮就用深字，底色暗就用白字：只换字色，其他四个颜色不动 */
                look[1] = TitleLook.lightBg(look[0]) ? 0xFF111111 : 0xFFFFFFFF;
                refresh.run();
            }
        });

        TextView ok = pill(tr("发出去", "發出去", "Grant"), true);
        TextView more = pill(tr("再加一个", "再加一個", "Add another"), false);
        LinearLayout r = Ui.row(this);
        r.setPadding(0, Ui.dp(this, 12), 0, 0);
        r.addView(ok);
        r.addView(Ui.hspacer(this, 8));
        r.addView(more);
        r.addView(Ui.hspacer(this, 8));
        TextView clear = pill(tr("撤销全部", "撤銷全部", "Revoke all"), false);
        r.addView(clear);
        body.addView(r);

        /* 再加一个：清空输入框、配色回到默认，写好发出去就是追加，不会顶掉已有的 */
        more.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                in.setText("");
                int[] def = TitleLook.defaults();
                System.arraycopy(def, 0, look, 0, Math.min(def.length, look.length));
                refresh.run();
                in.requestFocus();
                Toast.makeText(MgmtActivity.this, tr("写下一个称号，发出去会追加到对方的称号列表",
                                "寫下一個稱號，發出去會追加到對方的稱號列表",
                                "Type the next title; Grant appends it to their list"),
                        Toast.LENGTH_SHORT).show();
            }
        });

        /* 有效期：永久 / 7 / 30 / 90 天。到期之后各端都当没有这条，不用再手动撤 */
        final long[] expHold = new long[]{0L};
        final TextView expLine = Ui.tv(this, "", 11.5f, p.textSub);
        expLine.setPadding(0, Ui.dp(this, 8), 0, 0);
        final FlowLayout expRow = new FlowLayout(this, Ui.dp(this, 8), Ui.dp(this, 8));
        expRow.setPadding(0, Ui.dp(this, 6), 0, 0);
        final long[] days = new long[]{0L, 7L, 30L, 90L};
        final String[] dayNames = {tr("永久", "永久", "Forever"), tr("7 天", "7 天", "7 days"),
                tr("30 天", "30 天", "30 days"), tr("90 天", "90 天", "90 days")};
        final java.util.List<TextView> expChips = new java.util.ArrayList<TextView>();
        for (int i = 0; i < days.length; i++) {
            final int idx = i;
            TextView chip = pill(i == 0 ? "✓ " + dayNames[i] : dayNames[i], i == 0);
            chip.setTextSize(11f);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    expHold[0] = days[idx] == 0L ? 0L : System.currentTimeMillis() + days[idx] * 86400000L;
                    for (int k = 0; k < expChips.size(); k++) {
                        TextView c = expChips.get(k);
                        c.setText(k == idx ? "✓ " + dayNames[k] : dayNames[k]);
                    }
                    expLine.setText(days[idx] == 0L
                            ? tr("到期时间：永久有效", "到期時間：永久有效", "Expires: never")
                            : tr("到期时间：", "到期時間：", "Expires: ")
                            + com.clearblue.furrygamehub.data.When.stamp(expHold[0]));
                }
            });
            expChips.add(chip);
            expRow.addView(chip);
        }
        body.addView(Sheet.note(this, p, tr("有效期到了，各端都按「没有这个称号」显示，不用再手动撤。",
                "有效期到了，各端都按「沒有這個稱號」顯示，不用再手動撤。",
                "Once expired, every device treats the title as gone; no manual revoke needed.")));
        body.addView(expRow);
        body.addView(expLine);

        ok.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String t = in.getText() == null ? "" : in.getText().toString();
                if (TitleStore.clean(t).length() == 0) {
                    Toast.makeText(MgmtActivity.this, tr("称号不能空", "稱號不能空", "Title cannot be empty"),
                            Toast.LENGTH_SHORT).show();
                    return;
                }
                final String text = TitleStore.clean(t);
                TitleStore.put(MgmtActivity.this, id, text, look, expHold[0]);
                Sheet.dismissTop(MgmtActivity.this);
                Toast.makeText(MgmtActivity.this, tr("已保存，正在发到云端…",
                                "已儲存，正在發到雲端…", "Saved, sending to the cloud…"),
                        Toast.LENGTH_SHORT).show();
                saveLastLook(MgmtActivity.this, look);
                Audit.note(MgmtActivity.this, Audit.GRANT, id,
                        tr("称号=", "稱號=", "title=") + text + " · " + TitleLook.pack(look)
                                + (expHold[0] > 0L ? " · " + tr("到期 ", "到期 ", "expires ")
                                + com.clearblue.furrygamehub.data.When.stamp(expHold[0]) : ""));
                CloudCard.publishTitle(MgmtActivity.this, id, text, look, expHold[0], new CloudCard.Done() {
                    @Override public void ok(final String msg) {
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                refreshUsers();
                                Toast.makeText(MgmtActivity.this, tr("称号已分发 · 正在云端回读核对…",
                                                        "稱號已分發 · 正在雲端回讀核對…",
                                                        "Title granted · verifying against the cloud…"),
                                                Toast.LENGTH_SHORT).show();
                                verifyTitle(id, text);
                            }
                        });
                    }
                    @Override public void fail(final String msg) {
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                refreshUsers();
                                Toast.makeText(MgmtActivity.this, tr("云端这次没发出去：", "雲端這次沒發出去：",
                                                        "Could not reach the cloud: ") + msg,
                                                Toast.LENGTH_LONG).show();
                            }
                        });
                    }
                });
                refreshUsers();
            }
        });
        clear.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Sheet.dismissTop(MgmtActivity.this);
                revokeTitle(id);
            }
        });
        Sheet.show(this, p, body);
    }

    private static final String MGMT_LOOK = "ti_last_look";

    private static int[] lastLook(android.content.Context c) {
        String s = c.getSharedPreferences("fgh_mgmt", android.content.Context.MODE_PRIVATE).getString(MGMT_LOOK, "");
        return s == null || s.length() == 0 ? TitleLook.defaults() : TitleLook.unpack(s);
    }

    private static void saveLastLook(android.content.Context c, int[] look) {
        try {
            c.getSharedPreferences("fgh_mgmt", android.content.Context.MODE_PRIVATE).edit()
                    .putString(MGMT_LOOK, TitleLook.pack(look)).apply();
        } catch (Throwable ignored) {
        }
    }

    /** 撤销一个账号的称号：本地立刻清干净，云端发不出去就一直重试，最后如实告诉结果。 */
    private void revokeTitle(final String id) {
        TitleStore.forget(MgmtActivity.this, id);
        /* 本机目录快照也要抹：列表读的是这份快照，光清缓存的话本机还挂着旧称号 */
        CloudCard.patchUserCacheTitle(MgmtActivity.this, id, "", "");
        Audit.note(MgmtActivity.this, Audit.REVOKE, id,
                tr("撤销对方全部称号 · 已发出空载荷", "撤銷對方全部稱號 · 已發出空載荷",
                        "Revoked all titles · empty payload sent"));
        refreshUsers();
        Bg.run("mgmt", new Runnable() {
            @Override public void run() {
                String err = "";
                for (int attempt = 0; attempt < 3; attempt++) {
                    final Object lock = new Object();
                    final boolean[] done = new boolean[]{false};
                    final String[] msg = new String[]{""};
                    CloudCard.publishTitle(MgmtActivity.this, id, "", new CloudCard.Done() {
                        @Override public void ok(String m) {
                            synchronized (lock) { done[0] = true; msg[0] = m; lock.notifyAll(); }
                        }
                        @Override public void fail(String m) {
                            synchronized (lock) { done[0] = false; msg[0] = m; lock.notifyAll(); }
                        }
                    });
                    synchronized (lock) {
                        try { lock.wait(12000L); } catch (Throwable ignored) {}
                    }
                    if (done[0]) { err = ""; break; }
                    err = msg[0];
                    try { Thread.sleep(1500L); } catch (Throwable ignored) {}
                }
                final String e = err;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        refreshUsers();
                        Toast.makeText(MgmtActivity.this, e.length() == 0
                                        ? tr("已撤销称号，云端也清掉了", "已撤銷稱號，雲端也清掉了",
                                        "Title revoked, cloud cleared")
                                        : tr("本机已撤掉，但云端发不出去：" + e + "；换网络再点一次撤销",
                                        "本機已撤掉，但雲端發不出去：" + e + "；換網路再點一次撤銷",
                                        "Cleared locally, cloud not reached: " + e + ". Retry when online."),
                                Toast.LENGTH_LONG).show();
                    }
                });
            }
        });
    }

    /**
     * 发完称号立刻回读一次：多台 broker 上保留的消息可能新旧不一，
     * 只在界面上说「已发出」没有意义，要让管理层看到云端现在到底是什么。
     */
    private void verifyTitle(final String id, final String want) {
        Bg.run("mgmt", new Runnable() {
            @Override public void run() {
                org.json.JSONObject o = CloudCard.fetchTitle(MgmtActivity.this, id);
                String back = "";
                if (o != null) {
                    org.json.JSONArray tl = o.optJSONArray("tl");
                    if (tl != null && tl.length() == 0) back = "";
                    else if (tl != null) back = TitleStore.clean(o.optString("t", ""));
                    else back = TitleStore.clean(o.optString("t", ""));
                }
                final boolean same = TitleStore.clean(want).equals(back);
                final String shown = back.length() == 0
                        ? tr("无称号", "無稱號", "no title") : back;
                final boolean okNow = same;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        Toast.makeText(MgmtActivity.this,
                                tr("云端回读：" + shown + (okNow ? " · 一致" : " · 不一致，对方手机可能还读不到，稍等再刷新"),
                                        "雲端回讀：" + shown + (okNow ? " · 一致" : " · 不一致，對方手機可能還讀不到，稍等再重新整理"),
                                        "Cloud reads back: " + shown + (okNow ? " · matches"
                                                : " · mismatch, the other phone may not see it yet — refresh in a moment")),
                                Toast.LENGTH_LONG).show();
                    }
                });
            }
        });
    }

    /** 一排色点：点哪个就把 look[index] 换成它，然后重画这排与预览。 */
    private View colorRow(final String label, final int[] palette, final int[] look, final int index,
                          final Runnable onChange) {
        LinearLayout box = Ui.col(this);
        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(0, Ui.dp(this, 10), 0, 0);
        TextView l = Ui.tv(this, label, 11.5f, p.textSub);
        head.addView(l);
        final TextView hex = Ui.tv(this, colorText(look[index]), 10.5f, p.textSub);
        hex.setPadding(Ui.dp(this, 8), 0, 0, 0);
        hex.setClickable(true);
        head.addView(hex);
        box.addView(head);
        final FlowLayout flow = new FlowLayout(this, Ui.dp(this, 8), Ui.dp(this, 8));
        flow.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 2));
        final Runnable[] redraw = new Runnable[1];
        redraw[0] = new Runnable() {
            @Override public void run() {
                flow.removeAllViews();
                for (int i = 0; i < palette.length; i++) {
                    final int color = palette[i];
                    TextView dot = TitleLook.dot(MgmtActivity.this, p, color, look[index] == color);
                    dot.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            look[index] = color;
                            redraw[0].run();
                            onChange.run();
                        }
                    });
                    flow.addView(dot);
                    if (i == 0 && index == 3) {
                        TextView none = Ui.tv(MgmtActivity.this, tr("不描框", "不描框", "No ring"),
                                10.5f, p.textSub);
                        none.setPadding(Ui.dp(MgmtActivity.this, 6), 0, Ui.dp(MgmtActivity.this, 8), 0);
                        flow.addView(none);
                    }
                }
                /* 预设里没有的颜色：三原色滑杆 + 手输色码 */
                TextView custom = pill(tr("自定义…", "自訂…", "Custom…"), false);
                boolean inPreset = false;
                for (int c : palette) if (c == look[index]) inPreset = true;
                if (!inPreset) custom.setTextSize(10.5f);
                custom.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        colorSheet(label, look[index], new ColorDone() {
                            @Override public void picked(int color) {
                                look[index] = color;
                                redraw[0].run();
                                onChange.run();
                            }
                        });
                    }
                });
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                clp.leftMargin = Ui.dp(MgmtActivity.this, 2);
                flow.addView(custom, clp);
                hex.setText(colorText(look[index]));
            }
        };
        redraw[0].run();
        hex.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                colorSheet(label, look[index], new ColorDone() {
                    @Override public void picked(int color) {
                        look[index] = color;
                        redraw[0].run();
                        onChange.run();
                    }
                });
            }
        });
        box.addView(flow);
        return box;
    }

    /** 自定义称号名：写什么都行，确定后填进输入框，配色照上面那一排走。 */
    private void customNameSheet(final EditText in) {
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, tr("自定义称号", "自訂稱號", "Custom title")));
        body.addView(Sheet.note(this, p, tr("最多 10 个字，确定后会填到上面的输入框，配色仍按你选的来。",
                "最多 10 個字，確定後會填到上面的輸入框，配色仍按你選的來。",
                "Up to 10 characters; it fills the field above and keeps the colours you picked.")));
        final EditText t = input(in.getText() == null ? "" : in.getText().toString(),
                tr("称号名，例如「档案管理员」", "稱號名，例如「檔案管理員」",
                        "Title, e.g. Archivist"));
        t.setSingleLine(true);
        t.setInputType(InputType.TYPE_CLASS_TEXT);
        body.addView(t, wrapLp());
        LinearLayout r = Ui.row(this);
        r.setPadding(0, Ui.dp(this, 12), 0, 0);
        TextView ok = pill(tr("就用这个", "就用這個", "Use it"), true);
        ok.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String v2 = TitleStore.clean(t.getText() == null ? "" : t.getText().toString());
                if (v2.length() == 0) {
                    Toast.makeText(MgmtActivity.this, tr("称号不能空", "稱號不能空", "Title cannot be empty"),
                            Toast.LENGTH_SHORT).show();
                    return;
                }
                in.setText(v2);
                in.setSelection(v2.length());
                Sheet.dismissTop(MgmtActivity.this);
            }
        });
        r.addView(ok);
        TextView cancel = pill(tr("取消", "取消", "Cancel"), false);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Sheet.dismissTop(MgmtActivity.this); }
        });
        r.addView(Ui.hspacer(this, 8));
        r.addView(cancel);
        body.addView(r);
        Sheet.show(this, p, body);
    }

    /** 颜色显示成 #RRGGBB；0 表示「自动/不描」。 */
    private String colorText(int color) {
        if (color == 0) return tr("自动", "自動", "Auto");
        return String.format(Locale.US, "#%06X", 0xFFFFFF & color);
    }

    private interface ColorDone { void picked(int color); }

    /**
     * 自定义颜色：三条滑杆走红绿蓝，也可以直接在框里敲色码（#RRGGBB / RRGGBB / #RGB 都认）。
     * 上面一块实时预览，确定后回到称号那排色点。
     */
    private void colorSheet(String label, final int init, final ColorDone cb) {
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, label));

        int alpha = (init >>> 24) & 0xFF;
        final int a = alpha == 0 ? 0xFF : alpha;
        final int[] rgb = {(init >> 16) & 0xFF, (init >> 8) & 0xFF, init & 0xFF};

        final View prev = new View(this);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 34));
        plp.topMargin = Ui.dp(this, 10);
        GradientDrawable pg = new GradientDrawable();
        pg.setCornerRadius(Ui.dp(this, 10));
        pg.setColor(Color.rgb(rgb[0], rgb[1], rgb[2]));
        prev.setBackground(pg);
        body.addView(prev, plp);

        final EditText hexIn = input(String.format(Locale.US, "#%02X%02X%02X", rgb[0], rgb[1], rgb[2]),
                tr("色码，例如 #2A211C 或 #39C", "色碼，例如 #2A211C 或 #39C",
                        "Hex code, e.g. #2A211C or #39C"));
        hexIn.setSingleLine(true);
        hexIn.setInputType(InputType.TYPE_CLASS_TEXT);
        body.addView(hexIn, wrapLp());

        final TextView[] val = new TextView[3];
        final SeekBar[] bars = new SeekBar[3];
        String[] names = {tr("红 R", "紅 R", "Red R"), tr("绿 G", "綠 G", "Green G"),
                tr("蓝 B", "藍 B", "Blue B")};
        final boolean[] guard = {false};
        final Runnable paint = new Runnable() {
            @Override public void run() {
                GradientDrawable g2 = new GradientDrawable();
                g2.setCornerRadius(Ui.dp(MgmtActivity.this, 10));
                g2.setColor(Color.rgb(rgb[0], rgb[1], rgb[2]));
                prev.setBackground(g2);
                guard[0] = true;
                hexIn.setText(String.format(Locale.US, "#%02X%02X%02X", rgb[0], rgb[1], rgb[2]));
                hexIn.setSelection(hexIn.getText() == null ? 0 : hexIn.getText().length());
                guard[0] = false;
            }
        };
        for (int i = 0; i < 3; i++) {
            final int at = i;
            LinearLayout row = Ui.row(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, Ui.dp(this, 6), 0, 0);
            TextView n = Ui.tv(this, names[i], 11.5f, p.textSub);
            n.setWidth(Ui.dp(this, 46));
            row.addView(n);
            SeekBar sb = new SeekBar(this);
            sb.setMax(255);
            sb.setProgress(rgb[i]);
            val[i] = Ui.tv(this, String.valueOf(rgb[i]), 11.5f, p.text);
            val[i].setWidth(Ui.dp(this, 34));
            val[i].setGravity(Gravity.END);
            sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar s, int v, boolean fromUser) {
                    rgb[at] = v;
                    val[at].setText(String.valueOf(v));
                    if (fromUser) paint.run();
                }
                @Override public void onStartTrackingTouch(SeekBar s) {
                }
                @Override public void onStopTrackingTouch(SeekBar s) {
                }
            });
            row.addView(sb, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(val[i]);
            bars[i] = sb;
            body.addView(row);
        }
        hexIn.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int x, int y, int z) {
            }
            @Override public void onTextChanged(CharSequence s, int x, int y, int z) {
            }
            @Override public void afterTextChanged(android.text.Editable e) {
                if (guard[0]) return;
                int c = parseColor(e == null ? "" : e.toString());
                if (c == 0) return;
                rgb[0] = (c >> 16) & 0xFF;
                rgb[1] = (c >> 8) & 0xFF;
                rgb[2] = c & 0xFF;
                guard[0] = true;
                for (int i = 0; i < 3; i++) {
                    bars[i].setProgress(rgb[i]);
                    val[i].setText(String.valueOf(rgb[i]));
                }
                GradientDrawable g3 = new GradientDrawable();
                g3.setCornerRadius(Ui.dp(MgmtActivity.this, 10));
                g3.setColor(Color.rgb(rgb[0], rgb[1], rgb[2]));
                prev.setBackground(g3);
                guard[0] = false;
            }
        });

        LinearLayout r = Ui.row(this);
        r.setPadding(0, Ui.dp(this, 12), 0, 0);
        TextView ok = pill(tr("用这个颜色", "用這個顏色", "Use this"), true);
        ok.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                int c = (a << 24) | (rgb[0] << 16) | (rgb[1] << 8) | rgb[2];
                Sheet.dismissTop(MgmtActivity.this);
                cb.picked(c);
            }
        });
        r.addView(ok);
        TextView cancel = pill(tr("取消", "取消", "Cancel"), false);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Sheet.dismissTop(MgmtActivity.this); }
        });
        r.addView(Ui.hspacer(this, 8));
        r.addView(cancel);
        body.addView(r);
        body.addView(Ui.tv(this, tr("拖动三条滑杆或直接敲色码，确定后这份配色会跟着称号一起发出去。",
                        "拖動三條滑桿或直接敲色碼，確定後這份配色會跟著稱號一起發出去。",
                        "Drag the three sliders or type a hex code; the colour travels with the title."),
                10.5f, p.textSub));
        Sheet.show(this, p, body);
    }

    /** 认 #RRGGBB / RRGGBB / #RGB；认不出返回 0。 */
    private int parseColor(String raw) {
        if (raw == null) return 0;
        String v = raw.trim().replace("#", "").replace(" ", "");
        if (v.length() == 3) {
            v = "" + v.charAt(0) + v.charAt(0) + v.charAt(1) + v.charAt(1) + v.charAt(2) + v.charAt(2);
        }
        if (v.length() != 6) return 0;
        try {
            return (int) (0xFF000000L | Long.parseLong(v, 16));
        } catch (Throwable t) {
            return 0;
        }
    }

    // ---------------------------------------------------------------- 小工具

    private LinearLayout.LayoutParams tileLp() {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    }

    /** 数字格：标签在上、数字在下，按压有底色变化（不参与点击也能看到反馈一致性）。 */
    private LinearLayout tile(String label, TextView value) {
        LinearLayout t = Ui.col(this);
        int base;
        if (SpringStyle.on(this)) base = 0x14C08A2E;
        else base = p.dark ? 0x14FFFFFF : 0x0A000000;
        t.setBackground(SpringStyle.on(this)
                ? Ui.bgStroke(this, base, 14f, SpringStyle.goldSoft(this), 1f)
                : Ui.bg(this, base, 14f));
        t.setPadding(Ui.dp(this, 10), Ui.dp(this, 9), Ui.dp(this, 10), Ui.dp(this, 9));
        TextView l = Ui.tv(this, label, 11, p.textSub, true);
        if (glass) GlassPages.legible(this, p, l);
        t.addView(l);
        if (value != null) {
            value.setTextSize(21);
            value.setPadding(0, Ui.dp(this, 2), 0, 0);
            t.addView(value);
        }
        return t;
    }

    private LinearLayout card() {
        LinearLayout c = Ui.col(this);
        c.setPadding(Ui.dp(this, 14), Ui.dp(this, 13), Ui.dp(this, 14), Ui.dp(this, 13));
        if (glass) c.setBackground(GlassStyle.panel(this, 16f));
        else if (SpringStyle.on(this)) c.setBackground(SpringStyle.panel(this, 16f));
        else c.setBackground(Ui.bg(this, p.surface, 16));
        return c;
    }

    private TextView sectionTitle(String t) {
        TextView v = Ui.tv(this, t, 13.5f, p.text, true);
        if (glass) GlassPages.legible(this, p, v);
        if (SpringStyle.on(this)) {
            v.setTypeface(SpringStyle.typeface(this, true));
            v.setTextColor(SpringStyle.accent(this));
        }
        return v;
    }

    /** 值已经是控件（异步刷新用）的重载。 */
    private View stat(String label, TextView v, String sub) {
        return statRow(label, v, sub);
    }

    private View statRow(String label, TextView v, String sub) {
        LinearLayout box = Ui.col(this);
        box.setPadding(0, Ui.dp(this, 9), 0, Ui.dp(this, 9));
        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView l = Ui.tv(this, label, 13, p.text, true);
        if (glass) {
            GlassPages.legible(this, p, l);
            GlassPages.legible(this, p, v);
        }
        row.addView(l, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(v);
        box.addView(row);
        TextView s = Ui.tv(this, sub, 11, p.textSub);
        s.setPadding(0, Ui.dp(this, 2), 0, 0);
        if (glass) GlassPages.legible(this, p, s);
        box.addView(s);
        return box;
    }

    private View stat(String label, String value, String sub) {
        LinearLayout box = Ui.col(this);
        box.setPadding(0, Ui.dp(this, 9), 0, Ui.dp(this, 9));
        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView l = Ui.tv(this, label, 13, p.text, true);
        TextView v = Ui.tv(this, value, 20, p.primary, true);
        if (glass) {
            GlassPages.legible(this, p, l);
            GlassPages.legible(this, p, v);
        }
        row.addView(l, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(v);
        box.addView(row);
        TextView s = Ui.tv(this, sub, 11, p.textSub);
        s.setPadding(0, Ui.dp(this, 2), 0, 0);
        if (glass) GlassPages.legible(this, p, s);
        box.addView(s);
        return box;
    }

    private View divider() {
        View v = new View(this);
        int c = SpringStyle.on(this) ? (0x33C08A2E) : p.divider;
        if (c == 0) c = p.dark ? 0x22FFFFFF : 0x14000000;
        v.setBackgroundColor(c);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(this, 1)));
        v.setLayoutParams(lp);
        return v;
    }

    private EditText input(String value, String hint) {
        EditText e = new EditText(this);
        e.setTextSize(14);
        e.setTextColor(p.text);
        e.setHintTextColor(p.textSub);
        e.setHint(hint);
        e.setBackground(null);
        e.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
        if (value != null && value.length() > 0) e.setText(value);
        return e;
    }

    private LinearLayout.LayoutParams wrapLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 6);
        return lp;
    }

    /** 危险动作的按键：红底白字，按下去更深，跟普通按钮一眼分得开。 */
    private TextView pillDanger(String text) {
        TextView t = Ui.tv(this, text, 12.5f, 0xFFFFFFFF, true);
        t.setSingleLine(true);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(Ui.dp(this, 32));
        t.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 8));
        t.setBackground(Ui.stateBg(this, 0xFFD9483F, 0xFFB3352D, 20f));
        t.setClickable(true);
        if (glass) Ui.glassPress(this, t);
        return t;
    }

    private TextView pill(String text, boolean primary) {
        boolean spring = SpringStyle.on(this);
        int base = primary ? p.primary : (p.dark ? 0x24FFFFFF : 0x12000000);
        int ink = primary ? (p.dark ? 0xFF07130F : 0xFFFFFFFF) : (spring ? p.text : p.textSub);
        TextView t = Ui.tv(this, text, 12.5f, ink, true);
        t.setSingleLine(true);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(Ui.dp(this, 32));
        t.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 8));
        int pressed = Ui.mix(base, p.dark ? 0xFFFFFFFF : 0xFF000000, 0.16f);
        android.graphics.drawable.StateListDrawable sl = new android.graphics.drawable.StateListDrawable();
        android.graphics.drawable.GradientDrawable n = Ui.bg(this, base, 20f);
        android.graphics.drawable.GradientDrawable pr = Ui.bg(this, pressed, 20f);
        if (spring && !primary) {
            int gold = SpringStyle.goldSoft(this);
            n.setStroke(Math.max(1, Ui.dp(this, 1)), gold);
            pr.setStroke(Math.max(1, Ui.dp(this, 1)), gold);
        }
        sl.addState(new int[]{android.R.attr.state_pressed, android.R.attr.state_enabled}, pr);
        sl.addState(new int[]{android.R.attr.state_enabled}, n);
        sl.addState(new int[0], n);
        t.setBackground(sl);
        t.setClickable(true);
        if (glass) {
            GlassPages.legible(this, p, t);
            Ui.glassPress(this, t);
        }
        return t;
    }

    // ---- 公告模板：自己存的常用文案（本机，最多 8 条） ----

    private android.content.SharedPreferences annTplPref() {
        return getSharedPreferences("fgh_ann_tpl", MODE_PRIVATE);
    }

    private org.json.JSONArray annTpls() {
        try {
            return new org.json.JSONArray(annTplPref().getString("list", "[]"));
        } catch (Throwable t) {
            return new org.json.JSONArray();
        }
    }

    private String annTplSave(String t, String b) {
        try {
            org.json.JSONArray a = annTpls();
            for (int i = 0; i < a.length(); i++) {
                org.json.JSONObject o = a.optJSONObject(i);
                if (o == null) continue;
                if (t.equals(o.optString("t", "")) && b.equals(o.optString("b", ""))) {
                    return tr("这条已经存过了", "這條已經存過了", "Already saved");
                }
            }
            org.json.JSONObject o = new org.json.JSONObject();
            o.put("t", t);
            o.put("b", b);
            a.put(o);
            while (a.length() > 8) a.remove(0);
            annTplPref().edit().putString("list", a.toString()).apply();
            return tr("已存为模板，下次打开管理层还能用", "已存為模板，下次打開管理層還能用",
                    "Saved; it stays next time");
        } catch (Throwable e) {
            return tr("没存上", "沒存上", "Not saved");
        }
    }

    private void annTplDel(int idx) {
        try {
            org.json.JSONArray a = annTpls();
            if (idx < 0 || idx >= a.length()) return;
            a.remove(idx);
            annTplPref().edit().putString("list", a.toString()).apply();
        } catch (Throwable ignored) {}
    }
}
