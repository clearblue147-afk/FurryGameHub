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
    static final int REQ_KILL_KEY = 9517;
    String killWaiting = null;

    /** 在线判定：用户目录里最近这么久上传过，就当作在线（保留消息不是心跳，只能是近似）。 */
    private static final long ONLINE_MS = 20L * 60L * 1000L;

    Palette p;
    boolean glass;
    private BounceScrollView scroll;
    private GlassParallax parallax;
    LinearLayout col;
    /** 顶部分类导航条：点一下滚到对应那块，不用一直往下翻。 */
    private LinearLayout navBar;
    private final java.util.LinkedHashMap<String, View> anchors =
            new java.util.LinkedHashMap<String, View>();
    private final java.util.LinkedHashMap<String, TextView> navChips =
            new java.util.LinkedHashMap<String, TextView>();
    /** 用户列表的即时筛选词（名称 / ID 都匹配）。 */
    String userQuery = "";
    /** 只看在线：查「现在到底谁开着软件」时不用一个个数绿点。 */
    boolean userOnlyOnline = false;
    EditText userSearch;
    TextView userCountView;
    private TextView backTop;

    public static void open(android.app.Activity from) {
        from.startActivity(new android.content.Intent(from, MgmtActivity.class));
    }

    @Override public void reload() {
        try { recreate(); } catch (Throwable ignored) {}
    }

    /** 状态文字 + 同一行里的转圈一起更新：不是等待态就把圈收起来。 */
    void setSpinText(TextView t, CharSequence text) {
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
    void rebuildSection(final String key) {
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
                                if (usersPanel != null) usersPanel.refresh();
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
                    if (usersPanel != null) {
                        usersPanel.refresh();
                        usersPanel.count();
                    }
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

    String tr(String zh, String tw, String en) {
        return L10n.tr(this, zh, tw, en);
    }

    /** 给每一块登记一个锚点，顶部导航点它就能滚过去。 */
    void anchor(String key, View v) {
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

    android.graphics.drawable.Drawable chipBg(boolean on) {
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
    /** 外部（定时器、用户面板）要的人数统计，转给概况面板算；面板还没建就现建一个空的。 */
    int aliveCount(org.json.JSONArray users) {
        if (overviewPanel == null) overviewPanel = new MgmtOverviewPanel(this);
        return overviewPanel.aliveCount(users);
    }

    void refreshCounts(org.json.JSONArray users) {
        if (overviewPanel == null) overviewPanel = new MgmtOverviewPanel(this);
        overviewPanel.refreshCounts(users);
    }

    private MgmtOverviewPanel overviewPanel;

    private void buildOverview() {
        /* 主体在 MgmtOverviewPanel：下载/安装/在线/用户数，读库与读云端都在后台线程 */
        if (overviewPanel == null) overviewPanel = new MgmtOverviewPanel(this);
        overviewPanel.build();
    }

    /** 用户列表：云端目录里所有人，能直接看着名字发称号，不用去记 ID。 */
    MgmtUsersPanel usersPanel;

    private void buildUsers() {
        /* 主体在 MgmtUsersPanel：名单、分批铺开、筛选、名片弹窗全部归它 */
        if (usersPanel == null) usersPanel = new MgmtUsersPanel(this);
        usersPanel.build();
    }

    /** 公告：写一条推上云端，所有人下次打开就看到；下面显示这条被多少人读了、谁读了。 */
    private MgmtAnnouncePanel announcePanel;

    private void buildAnnounce() {
        /* 主体在 MgmtAnnouncePanel：撰写、推送范围、展示时间段、模板与已读都在那边 */
        if (announcePanel == null) announcePanel = new MgmtAnnouncePanel(this);
        announcePanel.build();
    }

    @Override protected void onActivityResult(int req, int res, android.content.Intent data) {
        super.onActivityResult(req, res, data);
        /* 管理层激活文件选完回来：交给详情面板接着校验，别把这段留在面板里当普通方法（那样根本不会被系统调到） */
        if (req == REQ_KILL_KEY && detailPanel != null) detailPanel.onKeyPicked(res, data);
    }

    void tip(String text) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show();
    }

    View infoRow(String label, String value) {
        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, Ui.dp(this, 7), 0, Ui.dp(this, 7));
        TextView l = Ui.tv(this, label, 12, p.textSub);
        row.addView(l, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView val = Ui.tv(this, value == null ? "" : value, 12.5f, p.text, true);
        val.setSingleLine(true);
        val.setEllipsize(TextUtils.TruncateAt.END);
        val.setMaxWidth((int) (getResources().getDisplayMetrics().widthPixels * 0.55f));
        row.addView(val);
        return row;
    }

    private MgmtUserDetail detailPanel;

    void userSheet(final String id, final JSONObject o) {
        /* 详情卡、注销流程与激活文件校验都在 MgmtUserDetail */
        if (detailPanel == null) detailPanel = new MgmtUserDetail(this);
        detailPanel.userSheet(id, o);
    }

    /** 操作审计：发称号、撤称号、注销、清账都在这本账上，时间带年月日。 */
    /** 时间筛选的起点：0 表示不限，1 今天零点，2 七天内，3 三十天内。 */
    long auditSince(int mode) {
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

    private MgmtAuditPanel auditPanel;

    private void buildAudit() {
        /* 主体在 MgmtAuditPanel：筛选条和列表归它自己管 */
        if (auditPanel == null) auditPanel = new MgmtAuditPanel(this);
        auditPanel.build();
    }

    private void buildUpdate() {
        /* 主体搬到 MgmtUpdatePanel：这里只留一行，以后改「更新」那块不用再翻这个 4,800 行的文件 */
        new MgmtUpdatePanel(this).build();
    }

    /** 只重画「更新」这一块，不整页重建。 */
    void refreshUpdateBox() {
        try { rebuildSection("update"); } catch (Throwable ignored) {}
    }

    /** 合集这一块：本机的每条合集都能在这里改名、设置显示、置顶换序、撤下云端、删除。 */
    private MgmtCollectionsPanel collectionsPanel;

    private void buildCollections() {
        /* 主体在 MgmtCollectionsPanel：搜索词、筛选和行容器都由它自己拿着，刷新不会丢筛选状态 */
        if (collectionsPanel == null) collectionsPanel = new MgmtCollectionsPanel(this);
        collectionsPanel.build();
    }

    private MgmtHealthPanel healthPanel;

    String dateOf(long at) {
        if (at <= 0) return "";
        return com.clearblue.furrygamehub.data.When.stamp(at);
    }

    private void buildHealth() {
        /* 主体在 MgmtHealthPanel：一次只跑一份统计，离开页面就作废 */
        if (healthPanel == null) healthPanel = new MgmtHealthPanel(this);
        healthPanel.build();
    }

    private static String q(String v) {
        if (v == null) return "";
        return "\"" + v.replace("\"", "\"\"").replace("\n", " ") + "\"";
    }

    /** 对比度只写一位小数，1.7:1 这种读起来比 1.7241 直观。 */

    static String fmt1(double v) {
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

    Bitmap decodeAvatar(String b64) {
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

    private MgmtAccountPanel accountPanel;

    private void buildAccounts() {
        if (accountPanel == null) accountPanel = new MgmtAccountPanel(this);
        accountPanel.buildAccounts();
    }

    private void buildGrant() {
        if (accountPanel == null) accountPanel = new MgmtAccountPanel(this);
        accountPanel.buildGrant();
    }

    /** 已发出的称号，可以就地撤销。 */
    private MgmtTitlePanel titlePanel;

    private void buildTable() {
        /* 主体在 MgmtTitlePanel：已发称号列表与就地撤销 */
        titlePanel().buildTable();
    }

    private void buildTitleCheck() {
        /* 主体在 MgmtTitlePanel：称号体检（对本机名单逐条核对云端） */
        titlePanel().buildTitleCheck();
    }

    private MgmtTitlePanel titlePanel() {
        if (titlePanel == null) titlePanel = new MgmtTitlePanel(this);
        return titlePanel;
    }

    private MgmtXpPanel xpPanel;

    private void buildXpBox() {
        /* 主体在 MgmtXpPanel：直接改某个账号的等级与经验 */
        if (xpPanel == null) xpPanel = new MgmtXpPanel(this);
        xpPanel.build();
    }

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

    void titleSheet(final String id) {
        lookPanel().titleSheet(id);
    }

    void titleSheet(final String id, final boolean blank) {
        lookPanel().titleSheet(id, blank);
    }

    void offSheet() {
        lookPanel().offSheet();
    }

    private MgmtLookPanel lookPanel;

    private MgmtLookPanel lookPanel() {
        if (lookPanel == null) lookPanel = new MgmtLookPanel(this);
        return lookPanel;
    }

    private static final String MGMT_LOOK = "ti_last_look";

    int[] lastLook(android.content.Context c) {
        String s = c.getSharedPreferences("fgh_mgmt", android.content.Context.MODE_PRIVATE).getString(MGMT_LOOK, "");
        return s == null || s.length() == 0 ? TitleLook.defaults() : TitleLook.unpack(s);
    }

    static void saveLastLook(android.content.Context c, int[] look) {
        try {
            c.getSharedPreferences("fgh_mgmt", android.content.Context.MODE_PRIVATE).edit()
                    .putString(MGMT_LOOK, TitleLook.pack(look)).apply();
        } catch (Throwable ignored) {
        }
    }

    /** 撤销一个账号的称号：本地立刻清干净，云端发不出去就一直重试，最后如实告诉结果。 */
    void revokeTitle(final String id) {
        TitleStore.forget(MgmtActivity.this, id);
        /* 本机目录快照也要抹：列表读的是这份快照，光清缓存的话本机还挂着旧称号 */
        CloudCard.patchUserCacheTitle(MgmtActivity.this, id, "", "");
        Audit.note(MgmtActivity.this, Audit.REVOKE, id,
                tr("撤销对方全部称号 · 已发出空载荷", "撤銷對方全部稱號 · 已發出空載荷",
                        "Revoked all titles · empty payload sent"));
        if (usersPanel != null) usersPanel.refresh();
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
                        if (usersPanel != null) usersPanel.refresh();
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

    LinearLayout.LayoutParams tileLp() {
        return MgmtKit.tileLp();
    }

    /** 数字格：标签在上、数字在下，按压有底色变化（不参与点击也能看到反馈一致性）。 */
    LinearLayout tile(String label, TextView value) {
        return MgmtKit.tile(this, p, glass, label, value);
    }

    LinearLayout card() {
        return MgmtKit.card(this, p, glass);
    }

    TextView sectionTitle(String t) {
        return MgmtKit.sectionTitle(this, p, glass, t);
    }

    /** 值已经是控件（异步刷新用）的重载。 */
    View stat(String label, TextView v, String sub) {
        return statRow(label, v, sub);
    }

    View statRow(String label, TextView v, String sub) {
        return MgmtKit.statRow(this, p, glass, label, v, sub);
    }

    View stat(String label, String value, String sub) {
        return MgmtKit.stat(this, p, glass, label, value, sub);
    }

    View divider() {
        return MgmtKit.divider(this, p);
    }

    EditText input(String value, String hint) {
        return MgmtKit.input(this, p, value, hint);
    }

    LinearLayout.LayoutParams wrapLp() {
        return MgmtKit.wrapLp(this);
    }

    /** 危险动作的按键：红底白字，按下去更深，跟普通按钮一眼分得开。 */
    TextView pillDanger(String text) {
        return MgmtKit.pillDanger(this, p, glass, text);
    }

    TextView pill(String text, boolean primary) {
        return MgmtKit.pill(this, p, glass, text, primary);
    }

    // ---- 公告模板：自己存的常用文案（本机，最多 8 条） ----

    private android.content.SharedPreferences annTplPref() {
        return getSharedPreferences("fgh_ann_tpl", MODE_PRIVATE);
    }

    org.json.JSONArray annTpls() {
        try {
            return new org.json.JSONArray(annTplPref().getString("list", "[]"));
        } catch (Throwable t) {
            return new org.json.JSONArray();
        }
    }

    String annTplSave(String t, String b) {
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

    void annTplDel(int idx) {
        try {
            org.json.JSONArray a = annTpls();
            if (idx < 0 || idx >= a.length()) return;
            a.remove(idx);
            annTplPref().edit().putString("list", a.toString()).apply();
        } catch (Throwable ignored) {}
    }
}
