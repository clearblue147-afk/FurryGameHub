package com.clearblue.furrygamehub.link;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.app.Activity;
import android.app.Dialog;
import android.content.ClipData;
import android.content.Intent;
import android.content.res.Configuration;
import android.net.Uri;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 链接体检页：所有入口按状态排序，失效项可直接跳回原详情页。 */
public class LinkHealthActivity extends Activity implements com.clearblue.furrygamehub.ui.Refreshable {
    private static final String FILTER_ALL = "all";
    private static final int PAGE_SIZE = 30;

    private Palette p;
    private LayoutCfg cfg;
    private FrameLayout root;
    private LinearLayout list;
    private LinearLayout head;
    private String filter = FILTER_ALL;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean ticking;
    private boolean wasRunning;
    private TextView summaryView;
    private TextView progressView;
    /** 真实进度条：准备阶段不定长，开跑后按完成条数走。 */
    private ProgressBar runBar;
    /** 正在整理待检清单（可能上百万条），这期间界面看着像没动，必须有可见进度。 */
    private volatile boolean preparingWork;
    /** 页面里自己的一块加载卡：不依赖浮层，进页面第一眼就能看到在动。 */
    /** 实测速度采样：界面每 tick 拿一次进度，自己算条/秒，比写死的分钟数靠谱。 */
    private double speedNow;
    private int lastSampleDone = -1;
    private long lastSampleMs;
    private long lastSpeedSaveMs;
    private LinearLayout loadCard;
    private TextView loadLabel;
    private TextView loadPct;
    private ProgressBar loadBar;
    private List<LinkHealth.Target> targets = new ArrayList<LinkHealth.Target>();
    private Map<String, LinkHealth.Target> targetMap;
    private boolean synced;
    private boolean syncing;
    private boolean loadingTargets;
    private LoadingGate gate;
    private int totalCount, checkedCount, badCount, issueCount;
    private Map<String, Integer> counts = new HashMap<String, Integer>();
    private int page = 0;
    private int lastVersion = -1;
    private LinearLayout pageBar;
    private TextView pageLabel;
    private LinearLayout chipRow;
    private final Map<String, TextView> chipViews = new HashMap<String, TextView>();
    private final Map<String, String> chipLabels = new HashMap<String, String>();
    private TextView runButton;
    private TextView modeView;
    private TextView exportButton;
    private TextView historyButton;
    private BounceScrollView scroll;
    private HorizontalScrollView chipScroll;
    private GlassParallax backdropParallax;
    private String mode = LinkHealth.MODE_BALANCED;
    private String scope = LinkHealth.SCOPE_ALL;
    private boolean resetScrollOnNextFill;
    private boolean exporting;
    /** 当前这一页最后一帧的签名；相同就不重建 View。 */
    private String lastPageSig;

    /** 下拉刷新：这一页把自己重建一遍，数据重新读。 */
    @Override public void reload() {
        try { recreate(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LinkHealthActivity"); }
    }

    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LocaleHelper.wrap(base));
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        CrashLog.install(getApplicationContext());
        AppLog.init(getApplicationContext());
        applyTheme();
        p = Palette.of(this);
        cfg = LayoutCfg.compute(this);
        mode = LinkHealth.mode(this);
        scope = LinkHealth.scope(this);
        Ui.setScale(cfg.textScale * LocaleHelper.fontFactor(this));
        build();
        Perms.askNotifications(this);
        // 不再自动开跑：这里只读取上次留下的结果，用户点「开始检测」才真正请求网络。
    }

    @Override protected void onResume() {
        super.onResume();
        if (backdropParallax != null) backdropParallax.start();
        if (GlassStyle.on(this)) {
            GlassWallpaperView.resync(this);
            if (scroll != null) GlassPageCapture.resumePage(this, scroll);
        }
        // 首次进入交给 build() 的 post 去建列表；之后回来只刷新进度文字，不重建整页。
        if (summaryView == null) {
            handler.post(new Runnable() {
                @Override public void run() { if (!isFinishing()) fill(); }
            });
        } else {
            updateProgress();
        }
        tick();
    }

    @Override protected void onPause() {
        GlassPageCapture.setActive(false);
        if (backdropParallax != null) backdropParallax.stop();
        super.onPause();
    }

    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && !Sheet.hasVisible(this)) GlassBlur.reset(this);
    }

    @Override public void onConfigurationChanged(Configuration nc) {
        super.onConfigurationChanged(nc);
        if (backdropParallax != null) backdropParallax.stop();
        applyTheme();
        p = Palette.of(this);
        cfg = LayoutCfg.compute(this, nc);
        Ui.setScale(cfg.textScale * LocaleHelper.fontFactor(this));
        build();
        if (backdropParallax != null) backdropParallax.start();
        if (GlassStyle.on(this) && scroll != null) GlassPageCapture.focus(scroll);
        fill();
    }

    @Override protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private void applyTheme() {
        String t = LocaleHelper.theme(this);
        boolean dark;
        if ("dark".equals(t)) dark = true;
        else if ("light".equals(t)) dark = false;
        else dark = Palette.systemDark(this);
        setTheme(dark ? R.style.Theme_FGH_Dark : R.style.Theme_FGH_Light);
    }

    private void build() {
        boolean glass = GlassStyle.on(this);
        /* 浮层要等 setContentView 之后再建：先建会被 setContentView 连同整棵旧视图一起换掉，
           于是“加载中”的浮层成了孤儿，进度写进去也没人看得见。 */
        gate = null;
        // 配置变化重建时，旧的视图引用必须清空，否则 buildHeader 会以为页头已经存在。
        summaryView = null;
        progressView = null;
        loadCard = null;
        speedNow = 0;
        lastSampleDone = -1;
        lastSampleMs = 0;
        lastSpeedSaveMs = 0;
        loadLabel = null;
        loadPct = null;
        loadBar = null;
        lastPageSig = null;
        chipRow = null;
        chipScroll = null;
        modeView = null;
        exportButton = null;
        chipViews.clear();
        chipLabels.clear();
        root = new FrameLayout(this);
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
        scroll = sv;
        sv.setFillViewport(true);
        sv.setClipToPadding(false);
        sv.setVerticalScrollBarEnabled(false);
        if (glass) sv.setTag(R.id.tag_glass_page_root, Boolean.TRUE);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, glass ? 18 : Math.max(16, cfg.pad));
        col.setPadding(pad + SystemBars.left(), Ui.dp(this, 14) + SystemBars.top(),
                pad + SystemBars.right(), Ui.dp(this, 26) + SystemBars.bottom());
        sv.addView(col, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(sv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        if (glass) {
            top.setBackground(GlassStyle.panel(this, 22));
            top.setPadding(Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8), Ui.dp(this, 4));
            top.setMinimumHeight(Ui.dp(this, 50));
        }
        TextView back = Ui.tv(this, "‹", 30, p.text, true);
        back.setGravity(Gravity.CENTER);
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        top.addView(back, new LinearLayout.LayoutParams(Ui.dp(this, 38), Ui.dp(this, 44)));
        TextView title = Ui.tv(this, L10n.tr(this, "链接体检", "連結體檢", "Link check"), 23, p.text, true);
        if (glass) GlassPages.legible(this, p, title);
        top.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        runButton = Ui.tv(this, "", 13, glass ? p.text : p.onPrimary, true);
        runButton.setGravity(Gravity.CENTER);
        runButton.setPadding(Ui.dp(this, 13), Ui.dp(this, 8), Ui.dp(this, 13), Ui.dp(this, 8));
        runButton.setBackground(glass ? GlassStyle.button(this, p.primary, true)
                : Ui.bg(this, p.primary, 18));
        if (glass) Ui.glassPress(this, runButton);
        runButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (LinkHealth.isRunning()) {
                    if (LinkHealth.isPaused()) LinkHealth.resume(LinkHealthActivity.this);
                    else LinkHealth.pause(LinkHealthActivity.this);
                    setRunLabel();
                    updateProgress();
                    fill();
                    tick();
                    return;
                }
                pickMode(true);
            }
        });
        top.addView(runButton);
        col.addView(top);

        TextView intro = Ui.tv(this, L10n.tr(this,
                "不会自动检测。软件里的全部链接会先按页面列出，未检测的标记为「未检测」；点右上角「开始检测」后选择精准、均衡或极速，检测中的链接会逐条更新状态。已查结果会保留，每页 30 条，可用「导出并分享」把全部结果发给创作者。",
                "不會自動檢測。軟體裡的全部連結會先按頁面列出，未檢測的標記為「未檢測」；點右上角「開始檢測」後選擇精準、均衡或極速，檢測中的連結會逐條更新狀態。已查結果會保留，每頁 30 條，可用「匯出並分享」把全部結果發給創作者。",
                "Every link in the app is listed up front with its page, unchecked links are marked Unchecked. Tap Start and choose Accurate, Balanced, or Fast; statuses update as each link finishes. Results are kept, 30 per page, and Export shares the full file."),
                12, p.textSub);
        if (glass) {
            LinearLayout introBox = new LinearLayout(this);
            introBox.setOrientation(LinearLayout.VERTICAL);
            introBox.setBackground(GlassStyle.row(this, p.primary));
            introBox.setPadding(Ui.dp(this, 13), Ui.dp(this, 10), Ui.dp(this, 13), Ui.dp(this, 10));
            intro.setPadding(0, 0, 0, 0);
            introBox.addView(intro);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            ilp.topMargin = Ui.dp(this, 12);
            ilp.bottomMargin = Ui.dp(this, 4);
            col.addView(introBox, ilp);
        } else {
            intro.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 12));
            col.addView(intro);
        }

        head = new LinearLayout(this);
        head.setOrientation(LinearLayout.VERTICAL);
        if (glass) {
            head.setBackground(GlassStyle.panel(this, 22));
            head.setPadding(Ui.dp(this, 13), Ui.dp(this, 11), Ui.dp(this, 13), Ui.dp(this, 5));
        }
        col.addView(head);

        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        col.addView(list);

        pageBar = new LinearLayout(this);
        pageBar.setGravity(Gravity.CENTER_VERTICAL);
        pageBar.setPadding(0, Ui.dp(this, 10), 0, 0);
        col.addView(pageBar);

        if (glass) GlassPageCapture.attach(sv);
        GlassPages.legibleTree(this, p, root);
        setContentView(root);
        com.clearblue.furrygamehub.ui.GlassLayer.attach(this);
        /* 页面落地之后再把浮层挂到页面根容器上，保证它真的在屏幕上、且盖在内容之上。 */
        gate = new LoadingGate(this, p, root);
        gate.show(L10n.tr(this, "正在加载全部链接", "正在載入全部連結", "Loading all links"));
        /* 再挂一块页面内的进度卡：浮层万一没画出来，这里也能看到到底在干什么。 */
        buildLoadCard();
        // 先让首帧画出来，再在下一轮消息里建列表，避免一进页面就卡住。
        handler.post(new Runnable() {
            @Override public void run() { if (!isFinishing()) fill(); }
        });
    }

    private void tick() {
        if (ticking) return;
        ticking = true;
        handler.postDelayed(new Runnable() {
            @Override public void run() {
                ticking = false;
                if (isFinishing()) return;
                boolean running = LinkHealth.isRunning();
                if (running) {
                    wasRunning = true;
                    updateProgress();
                    int v = LinkHealth.version();
                    if (v != lastVersion) {
                        // 只重建当前这一页的 30 行；查完一条，下一条就出现。
                        lastVersion = v;
                        fill();
                    }
                    tick();
                } else if (wasRunning || summaryView == null) {
                    wasRunning = false;
                    lastVersion = LinkHealth.version();
                    fill();
                }
            }
        }, 900);
    }

    private void pickMode(final boolean startAfter) {
        if (LinkHealth.isRunning()) {
            Toast.makeText(this, L10n.tr(this, "检测正在进行", "檢測正在進行", "Check already running"),
                    Toast.LENGTH_SHORT).show();
            return;
        }
        final Dialog[] holder = new Dialog[1];
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, L10n.tr(this,
                "选择检测范围", "選擇檢測範圍", "Choose a scan range")));
        final TextView[] scopeChips = new TextView[4];
        LinearLayout scopeBar = Ui.row(this);
        scopeBar.setPadding(0, 0, 0, Ui.dp(this, 4));
        String[] scopeKeys = {LinkHealth.SCOPE_ALL, LinkHealth.SCOPE_UNCHECKED,
                LinkHealth.SCOPE_ISSUES, LinkHealth.SCOPE_FILTER};
        for (int i = 0; i < scopeKeys.length; i++) {
            final String key = scopeKeys[i];
            TextView chip = Ui.tv(this, LinkHealth.scopeLabel(this, key), 12,
                    p.text, key.equals(scope));
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(Ui.dp(this, 6), Ui.dp(this, 7), Ui.dp(this, 6), Ui.dp(this, 7));
            styleScopeChip(chip, key.equals(scope));
            chip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    scope = key;
                    LinkHealth.setScope(LinkHealthActivity.this, scope);
                    for (int j = 0; j < scopeKeys.length; j++) {
                        if (scopeChips[j] != null) styleScopeChip(scopeChips[j], scopeKeys[j].equals(scope));
                    }
                    refreshModeView();
                }
            });
            scopeChips[i] = chip;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) lp.leftMargin = Ui.dp(this, 5);
            scopeBar.addView(chip, lp);
        }
        body.addView(scopeBar);
        body.addView(Sheet.note(this, p, L10n.tr(this,
                "只测子集时不会删掉其他链接的已有结果；第一次全量后，日常可以只测未检测或失效/异常。",
                "只測子集時不會刪掉其他連結的已有結果；第一次全量後，日常可以只測未檢測或失效/異常。",
                "A subset scan keeps results for the other links. After one full scan, daily checks can target unchecked or dead/issue links only.")));
        body.addView(Sheet.title(this, p, L10n.tr(this,
                "选择检测方式", "選擇檢測方式", "Choose a scan mode")));
        String accurate = L10n.tr(this, "全量 GET 并二次确认 404/410，最准，但耗时最长；适合最终核查。",
                "全量 GET 並二次確認 404/410，最準，但耗時最長；適合最終核查。",
                "Full GET with 404/410 re-check. Most accurate, slowest. Best for a final audit.");
        String balanced = L10n.tr(this, "HEAD 快筛，只对文件站和可疑链接补 GET；精度和速度平衡，推荐日常使用。",
                "HEAD 快篩，只對檔案站和可疑連結補 GET；精度和速度平衡，推薦日常使用。",
                "HEAD pre-screen, GET only for file hosts and suspicious links. Balanced and recommended.");
        String fast = L10n.tr(this, "只发 HEAD，最快；可能漏掉“200 但正文说文件不存在”的软失效。",
                "只發 HEAD，最快；可能漏掉「200 但正文說檔案不存在」的軟失效。",
                "HEAD only. Fastest, but may miss soft-dead pages that return 200 with a file-missing message.");
        final int pending = targets == null ? 0 : targets.size();
        addModeRow(body, holder, LinkHealth.MODE_ACCURATE, LinkHealth.modeLabel(this, LinkHealth.MODE_ACCURATE, pending), accurate, startAfter);
        addModeRow(body, holder, LinkHealth.MODE_BALANCED, LinkHealth.modeLabel(this, LinkHealth.MODE_BALANCED, pending) + L10n.tr(this, " · 推荐", " · 推薦", " · Recommended"), balanced, startAfter);
        addModeRow(body, holder, LinkHealth.MODE_FAST, LinkHealth.modeLabel(this, LinkHealth.MODE_FAST, pending), fast, startAfter);
        LinearLayout cancel = Sheet.row(this, p, L10n.tr(this, "取消", "取消", "Cancel"), null, p.textSub);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (holder[0] != null) holder[0].dismiss(); }
        });
        body.addView(cancel, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        holder[0] = Sheet.show(this, p, body);
    }

    private void addModeRow(LinearLayout body, final Dialog[] holder, final String value,
                            String label, String desc, final boolean startAfter) {
        LinearLayout row = Sheet.row(this, p, label, desc, p.text);
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                mode = value;
                LinkHealth.setMode(LinkHealthActivity.this, mode);
                if (holder[0] != null) holder[0].dismiss();
                refreshModeView();
                if (startAfter) startRun();
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 6);
        body.addView(row, lp);
    }

    private void startRun() {
        if (targets == null || targets.isEmpty()) {
            /* 清单还没从库里读出来：给出可见的等待提示，而不是只弹一句就算完。 */
            preparingWork = true;
            updateProgress();
            Toast.makeText(this, L10n.tr(this, "正在准备链接列表，请稍候再点。",
                    "正在準備連結列表，請稍候再點。", "Preparing the link list. Try again in a moment."),
                    Toast.LENGTH_SHORT).show();
            handler.postDelayed(new Runnable() {
                @Override public void run() {
                    if (preparingWork && !LinkHealth.isRunning()) {
                        preparingWork = false;
                        updateProgress();
                    }
                }
            }, 4000);
            return;
        }
        /* 整理清单可能要遍历上百万条，放到后台线程做，界面立刻给出进度，不会被当成卡死。 */
        preparingWork = true;
        updateProgress();
        final List<LinkHealth.Target> snapshot = new ArrayList<LinkHealth.Target>(targets);
        new Thread(new Runnable() {
            @Override public void run() {
                final List<LinkHealth.Target> work = buildWork(snapshot);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        preparingWork = false;
                        if (isFinishing()) return;
                        startWork(work);
                    }
                });
            }
        }).start();
    }

    /** 按当前范围筛出真正要检测的链接。 */
    private List<LinkHealth.Target> buildWork(List<LinkHealth.Target> all) {
        List<LinkHealth.Target> work = new ArrayList<LinkHealth.Target>();
        if (LinkHealth.SCOPE_ALL.equals(scope)) {
            work.addAll(all);
            return work;
        }
        Map<String, LinkHealth.Result> known = LinkHealth.results(this);
        for (LinkHealth.Target t : all) {
                LinkHealth.Result r = known.get(t.url);
                String st = r == null || r.status == null ? LinkHealth.UNKNOWN : r.status;
                boolean take;
                if (LinkHealth.SCOPE_UNCHECKED.equals(scope)) {
                    take = LinkHealth.UNKNOWN.equals(st);
                } else if (LinkHealth.SCOPE_ISSUES.equals(scope)) {
                    take = LinkHealth.isIssue(st);
                } else {
                    take = FILTER_ALL.equals(filter) || filter.equals(st);
                }
                if (take) work.add(t);
        }
        return work;
    }

    private void startWork(List<LinkHealth.Target> work) {
        if (work.isEmpty()) {
            Toast.makeText(this, L10n.tr(this, "这个范围里没有需要检测的链接。",
                    "這個範圍裡沒有需要檢測的連結。", "No links to check in this range."),
                    Toast.LENGTH_SHORT).show();
            return;
        }
        LinkHealth.start(this, work, true, mode, LinkHealth.SCOPE_ALL.equals(scope));
        wasRunning = true;
        page = 0;
        lastPageSig = null;
        lastVersion = LinkHealth.version();
        updateProgress();
        fill();
        tick();
    }

    private void styleScopeChip(TextView chip, boolean on) {
        boolean glass = GlassStyle.on(this);
        chip.setTextColor(glass ? p.text : (on ? p.onPrimary : p.text));
        chip.setTypeface(Typeface.DEFAULT, on ? Typeface.BOLD : Typeface.NORMAL);
        chip.setBackground(glass
                ? (on ? GlassStyle.selection(this, 14) : GlassStyle.row(this, p.primary))
                : Ui.bg(this, on ? p.primary : p.chipBg, 14));
    }

    private void refreshModeView() {
        if (modeView == null) return;
        modeView.setText(L10n.tr(this, "范围：", "範圍：", "Range: ")
                + LinkHealth.scopeLabel(this, scope) + " · "
                + LinkHealth.modeLabel(this, mode, targets == null ? 0 : targets.size())
                + L10n.tr(this, "　点此切换", "　點此切換", "  · tap to change"));
    }

    private void exportCsv() { export(0); }

    private void exportArchive(long round) { export(round); }

    private void export(final long round) {
        if (exporting) return;
        if (round == 0 && totalCount == 0) {
            Toast.makeText(this, L10n.tr(this, "还没有链接列表。", "還沒有連結列表。",
                    "No links yet."), Toast.LENGTH_SHORT).show();
            return;
        }
        exporting = true;
        if (exportButton != null) exportButton.setText(L10n.tr(this, "正在导出…", "正在匯出…", "Exporting…"));
        final Map<String, LinkHealth.Target> map = targetMap;
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    final File[] files = round > 0
                            ? LinkHealthExporter.writeArchive(LinkHealthActivity.this, map, round)
                            : LinkHealthExporter.writeAll(LinkHealthActivity.this, map);
                    handler.post(new Runnable() {
                        @Override public void run() {
                            exporting = false;
                            if (exportButton != null) exportButton.setText(L10n.tr(LinkHealthActivity.this,
                                    "导出并分享", "匯出並分享", "Export"));
                            if (!isFinishing()) share(files);
                        }
                    });
                } catch (final Exception e) {
                    handler.post(new Runnable() {
                        @Override public void run() {
                            exporting = false;
                            if (exportButton != null) exportButton.setText(L10n.tr(LinkHealthActivity.this,
                                    "导出并分享", "匯出並分享", "Export"));
                            if (!isFinishing()) Toast.makeText(LinkHealthActivity.this,
                                    L10n.tr(LinkHealthActivity.this, "导出失败：", "匯出失敗：", "Export failed: ")
                                            + e.getMessage(), Toast.LENGTH_LONG).show();
                        }
                    });
                }
            }
        }, "link-export").start();
    }


    private void showDiff() {
        Toast.makeText(this, L10n.tr(this, "正在对比最近两轮…", "正在對比最近兩輪…", "Comparing latest two rounds…"),
                Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() {
            @Override public void run() {
                final LinkStore.RoundDiff d = LinkStore.get(LinkHealthActivity.this).diffLatestTwo();
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (isFinishing()) return;
                        if (d == null) {
                            Toast.makeText(LinkHealthActivity.this,
                                    L10n.tr(LinkHealthActivity.this, "至少需要两轮完整结果才能对比。",
                                            "至少需要兩輪完整結果才能對比。",
                                            "Two complete rounds are needed for comparison."),
                                    Toast.LENGTH_LONG).show();
                            return;
                        }
                        showDiffSheet(d);
                    }
                });
            }
        }, "link-diff").start();
    }

    private void showDiffSheet(final LinkStore.RoundDiff d) {
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, L10n.tr(this, "最近两轮对比", "最近兩輪對比", "Latest two rounds")));
        String summary = L10n.tr(this,
                "第 " + d.olderRound + " 轮 → 第 " + d.newerRound + " 轮\n"
                        + "新增失效 " + d.newDead + " 条 · 已恢复 " + d.recovered + " 条 · 新增异常 " + d.newIssue + " 条\n"
                        + "（新增异常包括超时、被挡、验证码、限流、DNS/TLS/连接失败等，不等同于失效）",
                "第 " + d.olderRound + " 輪 → 第 " + d.newerRound + " 輪\n"
                        + "新增失效 " + d.newDead + " 條 · 已恢復 " + d.recovered + " 條 · 新增異常 " + d.newIssue + " 條\n"
                        + "（新增異常包括逾時、被擋、驗證碼、限流、DNS/TLS/連線失敗等，不等同於失效）",
                "Round " + d.olderRound + " → round " + d.newerRound + "\n"
                        + "New dead " + d.newDead + " · recovered " + d.recovered + " · new issues " + d.newIssue + "\n"
                        + "(Issues include timeout, blocked, captcha, rate limit, DNS/TLS/connect failures; not the same as dead.)");
        body.addView(Ui.tv(this, summary, 11.5f, p.textSub));

        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        addDiffSection(list, L10n.tr(this, "新增失效", "新增失效", "New dead"), d.deadRows, 0xFFC62828);
        addDiffSection(list, L10n.tr(this, "已恢复", "已恢復", "Recovered"), d.recoveredRows, 0xFF16A34A);
        addDiffSection(list, L10n.tr(this, "新增异常", "新增異常", "New issues"), d.issueRows, p.textSub);
        if (d.newDead == 0 && d.recovered == 0 && d.newIssue == 0) {
            list.addView(Ui.tv(this, L10n.tr(this, "两轮之间没有变化。", "兩輪之間沒有變化。", "No changes between the two rounds."),
                    11.5f, p.textSub));
        }
        ScrollView sv = Sheet.scroll(this, list, Sheet.heightDp(this, 0.55f));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = Ui.dp(this, 8);
        body.addView(sv, slp);
        Sheet.show(this, p, body);
    }

    private void addDiffSection(LinearLayout box, String title, java.util.List<LinkHealth.Result> rows, int color) {
        if (rows == null || rows.isEmpty()) return;
        box.addView(Ui.tv(this, title + "（最多列 60 条）", 11f, color, true));
        for (LinkHealth.Result r : rows) {
            TextView tv = Ui.tv(this, LinkHealth.displayUrl(r.url, r.status), 10.5f, color);
            tv.setSingleLine(false);
            tv.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
            box.addView(tv);
        }
    }


    private void showDomains() {
        Toast.makeText(this, L10n.tr(this, "正在按域名汇总…", "正在按網域彙總…", "Grouping by domain…"),
                Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() {
            @Override public void run() {
                final java.util.List<LinkStore.HostStat> stats = LinkStore.get(LinkHealthActivity.this).hostStats(80);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (isFinishing()) return;
                        showDomainSheet(stats);
                    }
                });
            }
        }, "link-domains").start();
    }

    private void showDomainSheet(java.util.List<LinkStore.HostStat> stats) {
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, L10n.tr(this, "按域名聚合", "按網域聚合", "By domain")));
        body.addView(Ui.tv(this, L10n.tr(this,
                "按失效数从多到少排列；同一站点的链接集中修，不用在四万条里逐条翻。",
                "按失效數從多到少排列；同一站點的連結集中修，不用在四萬條裡逐條翻。",
                "Sorted by dead count; fix one host at a time instead of scrolling through 40,000 rows."),
                11.5f, p.textSub));
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        if (stats == null || stats.isEmpty()) {
            list.addView(Ui.tv(this, L10n.tr(this, "还没有检测结果。先跑一轮再来看。",
                    "還沒有檢測結果。先跑一輪再來看。", "No results yet. Run a scan first."), 11.5f, p.textSub));
        } else {
            for (LinkStore.HostStat h : stats) {
                String sub = L10n.tr(this,
                        "共 " + h.total + " 条 · 失效 " + h.dead + " · 异常 " + h.issue,
                        "共 " + h.total + " 條 · 失效 " + h.dead + " · 異常 " + h.issue,
                        h.total + " links · dead " + h.dead + " · issues " + h.issue);
                LinearLayout row = Sheet.row(this, p, h.host, sub,
                        h.dead > 0 ? 0xFFC62828 : p.text);
                list.addView(row);
            }
        }
        ScrollView sv = Sheet.scroll(this, list, Sheet.heightDp(this, 0.55f));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = Ui.dp(this, 8);
        body.addView(sv, slp);
        Sheet.show(this, p, body);
    }

    private void showHistory() {
        final java.util.List<LinkStore.Round> rounds = LinkStore.get(this).archiveRounds();
        if (rounds.isEmpty()) {
            Toast.makeText(this, L10n.tr(this, "还没有历史结果；完成一轮后再次检测会自动保存上一轮。",
                    "還沒有歷史結果；完成一輪後再次檢測會自動儲存上一輪。",
                    "No history yet. Starting a new round after a finished one saves it automatically."),
                    Toast.LENGTH_LONG).show();
            return;
        }
        final Dialog[] holder = new Dialog[1];
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, L10n.tr(this, "历史检测结果", "歷史檢測結果", "Detection history")));
        body.addView(Ui.tv(this, L10n.tr(this,
                "只保留最近 " + LinkStore.MAX_ARCHIVE_ROUNDS + " 轮，超过自动删除最旧一轮。点任意一轮即可导出该轮的 CSV / JSON；未跑完的轮次会标明「未完成」。",
                "只保留最近 " + LinkStore.MAX_ARCHIVE_ROUNDS + " 輪，超過自動刪除最舊一輪。點任意一輪即可匯出該輪的 CSV / JSON；未跑完的輪次會標明「未完成」。",
                "Only the latest " + LinkStore.MAX_ARCHIVE_ROUNDS + " rounds are kept; older ones are removed automatically. Tap a round to export its CSV / JSON. Interrupted rounds are marked Incomplete."),
                11.5f, p.textSub));
        LinearLayout roundsBox = new LinearLayout(this);
        roundsBox.setOrientation(LinearLayout.VERTICAL);
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US);
        for (final LinkStore.Round r : rounds) {
            String label = L10n.tr(this, "第 " + r.id + " 轮", "第 " + r.id + " 輪", "Round " + r.id);
            String status = r.complete
                    ? L10n.tr(this, " · 完整", " · 完整", " · complete")
                    : L10n.tr(this, " · 未完成（检测中断）", " · 未完成（檢測中斷）", " · incomplete");
            String sub = fmt.format(new Date(r.archivedAt))
                    + status
                    + L10n.tr(this, " · 已查 ", " · 已查 ", " · checked ") + r.checked
                    + L10n.tr(this, " · 失效 ", " · 失效 ", " · dead ") + r.dead
                    + L10n.tr(this, " · 点此导出", " · 點此匯出", " · tap to export");
            LinearLayout row = Sheet.row(this, p, label, sub, p.text);
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (holder[0] != null) holder[0].dismiss();
                    exportArchive(r.id);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(this, 5);
            roundsBox.addView(row, lp);
        }
        // 固定高度滚动：历史轮次再多也不会把弹层顶出屏幕。
        ScrollView sv = Sheet.scroll(this, roundsBox, Sheet.heightDp(this, 0.55f));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = Ui.dp(this, 8);
        body.addView(sv, slp);

        if (rounds.size() >= 2) {
            LinearLayout diff = Sheet.row(this, p,
                    L10n.tr(this, "对比最近两轮", "對比最近兩輪", "Compare latest two rounds"),
                    L10n.tr(this, "新增失效 / 已恢复 / 新增异常（只看完整轮次）",
                            "新增失效 / 已恢復 / 新增異常（只看完整輪次）",
                            "New dead / recovered / new issues (complete rounds only)"),
                    p.primary);
            diff.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (holder[0] != null) holder[0].dismiss();
                    showDiff();
                }
            });
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            dlp.topMargin = Ui.dp(this, 7);
            body.addView(diff, dlp);
        }

        LinearLayout clear = Sheet.row(this, p,
                L10n.tr(this, "清空全部历史", "清空全部歷史", "Clear all history"), null, 0xFFC62828);
        clear.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
                confirmClearHistory();
            }
        });
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = Ui.dp(this, 8);
        body.addView(clear, clp);
        LinearLayout cancel = Sheet.row(this, p, L10n.tr(this, "关闭", "關閉", "Close"), null, p.textSub);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (holder[0] != null) holder[0].dismiss(); }
        });
        body.addView(cancel, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        holder[0] = Sheet.show(this, p, body);
    }

    private void confirmClearHistory() {
        final Dialog[] holder = new Dialog[1];
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, L10n.tr(this, "清空历史结果？",
                "清空歷史結果？", "Clear all history?")));
        body.addView(Ui.tv(this, L10n.tr(this,
                "会删除全部已归档轮次；当前这一轮的检测结果不受影响。删除后无法恢复。",
                "會刪除全部已歸檔輪次；目前這一輪的檢測結果不受影響。刪除後無法恢復。",
                "All archived rounds will be deleted. The current round is not affected. This cannot be undone."),
                12, p.textSub));
        LinearLayout ok = Sheet.row(this, p, L10n.tr(this, "确认清空", "確認清空", "Clear"), null, 0xFFC62828);
        ok.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                LinkStore.get(LinkHealthActivity.this).clearArchive();
                if (holder[0] != null) holder[0].dismiss();
                Toast.makeText(LinkHealthActivity.this, L10n.tr(LinkHealthActivity.this,
                        "历史结果已清空", "歷史結果已清空", "History cleared"), Toast.LENGTH_SHORT).show();
            }
        });
        body.addView(ok);
        LinearLayout cancel = Sheet.row(this, p, L10n.tr(this, "取消", "取消", "Cancel"), null, p.textSub);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (holder[0] != null) holder[0].dismiss(); }
        });
        body.addView(cancel);
        holder[0] = Sheet.show(this, p, body);
    }

    private void share(File[] files) {
        ArrayList<Uri> uris = new ArrayList<Uri>();
        ClipData clip = null;
        for (File f : files) {
            Uri u = ExportProvider.uriFor(this, f);
            uris.add(u);
            ClipData.Item item = new ClipData.Item(u);
            if (clip == null) clip = new ClipData("link-health", new String[]{"text/csv", "application/json"}, item);
            else clip.addItem(item);
        }
        Intent send = new Intent(Intent.ACTION_SEND_MULTIPLE);
        send.setType("*/*");
        send.putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris);
        send.putExtra(Intent.EXTRA_SUBJECT, L10n.tr(this, "FurryGameHub 链接体检结果",
                "FurryGameHub 連結體檢結果", "FurryGameHub link check results"));
        send.setClipData(clip);
        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(Intent.createChooser(send, L10n.tr(this, "分享链接体检结果",
                "分享連結體檢結果", "Share link check results")));
    }

    private void setRunLabel() {
        if (runButton == null) return;
        if (LinkHealth.isRunning()) {
            runButton.setText(LinkHealth.isPaused()
                    ? L10n.tr(this, "继续", "繼續", "Resume")
                    : L10n.tr(this, "暂停", "暫停", "Pause"));
        } else runButton.setText(checkedCount > 0
                ? L10n.tr(this, "重新检测", "重新檢測", "Recheck")
                : L10n.tr(this, "开始检测", "開始檢測", "Start"));
    }

    /** 页面内加载卡：标题 + 进度条 + 百分比，贴在页面顶部，列表还没出来时先看它。 */
    private void buildLoadCard() {
        if (root == null) return;
        loadCard = Ui.col(this);
        int pad = Ui.dp(this, 14);
        loadCard.setPadding(pad, pad, pad, pad);
        loadCard.setBackground(GlassStyle.on(this) ? GlassStyle.row(this, p.primary)
                : Ui.bgStroke(this, p.surface, 14, p.divider, 1));
        LinearLayout lr = Ui.row(this);
        lr.setGravity(android.view.Gravity.CENTER_VERTICAL);
        Spin ls = new Spin(this, Spin.colorOf(this, p), 2.4f);
        lr.addView(ls, new LinearLayout.LayoutParams(Ui.dp(this, 16), Ui.dp(this, 16)));
        loadLabel = Ui.tv(this, L10n.tr(this, "正在加载全部链接…", "正在載入全部連結…", "Loading all links…"),
                13, p.text, true);
        loadLabel.setPadding(Ui.dp(this, 9), 0, 0, 0);
        lr.addView(loadLabel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        loadCard.addView(lr);
        loadBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        loadBar.setMax(1000);
        loadBar.setProgress(0);
        loadBar.setIndeterminate(true);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 4));
        bp.topMargin = Ui.dp(this, 8);
        loadCard.addView(loadBar, bp);
        loadPct = Ui.tv(this, "", 11.5f, p.textSub);
        loadPct.setPadding(0, Ui.dp(this, 6), 0, 0);
        loadCard.addView(loadPct);

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = SystemBars.top() + Ui.dp(this, 74);
        lp.leftMargin = Ui.dp(this, 16);
        lp.rightMargin = Ui.dp(this, 16);
        root.addView(loadCard, lp);
    }

    /** 更新页面内加载卡：total <= 0 表示还不知道总量，走不定长。 */
    private void showLoadCard(String text, int done, int total) {
        if (loadCard == null) return;
        loadCard.setVisibility(View.VISIBLE);
        loadCard.bringToFront();
        if (loadLabel != null) loadLabel.setText(text);
        if (loadBar != null) {
            if (total > 0) {
                loadBar.setIndeterminate(false);
                loadBar.setProgress((int) Math.min(1000L, Math.round(done * 1000.0 / total)));
            } else {
                loadBar.setIndeterminate(true);
            }
        }
        if (loadPct != null) {
            if (total > 0) {
                int pct = (int) Math.min(100L, Math.round(done * 100.0 / total));
                loadPct.setText(String.format(java.util.Locale.US, "%,d / %,d（%d%%）", done, total, pct));
            } else {
                loadPct.setText(done > 0 ? String.format(java.util.Locale.US, "%,d", done) : "");
            }
        }
    }

    private void hideLoadCard() {
        if (loadCard != null) loadCard.setVisibility(View.GONE);
    }

    /** 每秒只改这一行文字与进度条，不动列表。 */
    private void updateProgress() {
        if (progressView == null) return;
        if (preparingWork && !LinkHealth.isRunning()) {
            progressView.setVisibility(View.VISIBLE);
            progressView.setText(L10n.tr(this, "正在整理待检清单（全库约 " + totalCount + " 条链接）…",
                    "正在整理待檢清單（全庫約 " + totalCount + " 條連結）…",
                    "Collecting links to check (" + totalCount + " in the library)…"));
            if (runBar != null) {
                runBar.setVisibility(View.VISIBLE);
                runBar.setIndeterminate(true);
            }
            return;
        }
        if (LinkHealth.isRunning()) {
            if (runBar != null) runBar.setVisibility(View.VISIBLE);
            progressView.setVisibility(View.VISIBLE);
            if (LinkHealth.isPreparing()) {
                progressView.setText(L10n.tr(this, "正在保存上一轮并准备新一轮…",
                        "正在儲存上一輪並準備新一輪…", "Saving the previous round…"));
                if (runBar != null) runBar.setIndeterminate(true);
            } else {
                if (runBar != null) runBar.setIndeterminate(false);
                sampleSpeed();
                final int pDone = LinkHealth.progressDone(), pTotal = LinkHealth.progressTotal();
                String eta = "";
                if (!LinkHealth.isPaused() && speedNow > 0 && pTotal > pDone) {
                    long left = (long) Math.round((pTotal - pDone) / speedNow);
                    eta = L10n.tr(this, " · " + String.format(java.util.Locale.US, "%.1f", speedNow) + " 条/秒 · 预计剩余 ",
                            " · " + String.format(java.util.Locale.US, "%.1f", speedNow) + " 條/秒 · 預計剩餘 ",
                            " · " + String.format(java.util.Locale.US, "%.1f", speedNow) + "/s · about ")
                            + LinkHealth.duration(this, left) + L10n.tr(this, " 左右", " 左右", " left");
                }
                progressView.setText(L10n.tr(this, LinkHealth.isPaused() ? "已暂停 " : "正在检测 ",
                                LinkHealth.isPaused() ? "已暫停 " : "正在檢測 ",
                                LinkHealth.isPaused() ? "Paused " : "Checking ")
                        + LinkHealth.group(pDone) + " / " + LinkHealth.group(pTotal) + eta
                        + (LinkHealth.isPaused() ? "" : "")
                        + (LinkHealth.isPaused()
                        ? L10n.tr(this, " · 进度已停在点击时，继续后接着跑",
                                " · 進度已停在點擊時，繼續後接著跑",
                                " · frozen at the tap; resumes where it stopped")
                        : ""));
                if (runBar != null) {
                    int tot = LinkHealth.progressTotal();
                    runBar.setIndeterminate(false);
                    runBar.setProgress(tot > 0 ? (int) Math.min(100, LinkHealth.progressDone() * 100L / tot) : 0);
                }
            }
        } else {
            /* 还没开跑就把“这一轮大概要多久”摆出来，按上一次实测速度算。 */
            if (targets != null && !targets.isEmpty()) {
                int pending = targets.size();
                double sps = LinkHealth.speed(this, mode);
                progressView.setVisibility(View.VISIBLE);
                if (runBar != null) runBar.setVisibility(View.GONE);
                if (sps > 0) {
                    progressView.setText(L10n.tr(this, "待检 ", "待檢 ", "") + LinkHealth.group(pending)
                            + L10n.tr(this, " 条 · 上次实测 ", " 條 · 上次實測 ",
                            " to check · measured ") + String.format(java.util.Locale.US, "%.1f", sps)
                            + L10n.tr(this, " 条/秒 · 约需 ", " 條/秒 · 約需 ", "/s · about ")
                            + LinkHealth.duration(this, (long) Math.round(pending / sps)));
                } else {
                    progressView.setText(L10n.tr(this, "待检 ", "待檢 ", "") + LinkHealth.group(pending)
                            + L10n.tr(this, " 条 · 还没有实测速度，跑过一轮后这里按真实速度给预计时长",
                            " 條 · 還沒有實測速度，跑過一輪後這裡按真實速度給預計時長",
                            " to check · no measured speed yet; after one round this shows a real estimate"));
                }
            } else {
                progressView.setVisibility(View.GONE);
                if (runBar != null) runBar.setVisibility(View.GONE);
            }
        }
    }

    /** 从两次采样之间走过的条数算真实速度；平滑一下，别被某一秒的抖动带偏。 */
    private void sampleSpeed() {
        int done = LinkHealth.progressDone();
        long now = System.currentTimeMillis();
        if (lastSampleDone < 0 || done < lastSampleDone) {
            lastSampleDone = done;
            lastSampleMs = now;
            return;
        }
        long dt = now - lastSampleMs;
        if (dt < 700) return;
        double inst = (done - lastSampleDone) * 1000.0 / dt;
        if (inst > 0) speedNow = speedNow <= 0 ? inst : speedNow * 0.7 + inst * 0.3;
        lastSampleDone = done;
        lastSampleMs = now;
        if (speedNow > 0 && now - lastSpeedSaveMs > 5000) {
            lastSpeedSaveMs = now;
            LinkHealth.setSpeed(this, mode, speedNow);
        }
    }

    /** 取总数也别让缺库把主线程带崩：库包没导入时按 0 处理，浮层只显示“正在加载…”。 */
    private int appTotalSafe() {
        try { return DataStore.get(this).appTotal(); } catch (Throwable t) { return 0; }
    }

    /**
     * 收集体检清单：库包没导入、库文件损坏、表缺失时都不能把这条后台线程带崩，
     * 退化成“只有内置链接”的一轮体检；真出错时返回空表，界面给空态而不是闪退。
     */
    private List<LinkHealth.Target> targetsSafe(LinkHealth.LoadProgress lp) {
        try {
            return LinkHealth.uniqueTargets(this, lp);
        } catch (Throwable t) {
            try { AppLog.add("LH", "targets failed " + t.getClass().getSimpleName()); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LinkHealthActivity"); }
        }
        try {
            return LinkHealth.uniqueTargets(this);
        } catch (Throwable t) {
            try { AppLog.add("LH", "targets failed again " + t.getClass().getSimpleName()); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LinkHealthActivity"); }
            return new java.util.ArrayList<LinkHealth.Target>();
        }
    }

    private void fill() {
        if (head == null || list == null) return;
        if (targetMap == null) {
            if (loadingTargets) return;
            loadingTargets = true;
            /* 总量也在后台线程里取：之前在主线程读库，浮层还没画出来就被卡住了，
               用户只看到一页空白，才觉得“根本没有进度”。 */
            showLoadCard(L10n.tr(this, "正在加载全部链接…", "正在載入全部連結…", "Loading all links…"), 0, 0);
            if (gate != null) gate.progress(L10n.tr(this, "正在加载全部链接", "正在載入全部連結", "Loading all links"), 0, 1);
            new Thread(new Runnable() {
                @Override public void run() {
                    final int allGuess = appTotalSafe();
                    handler.post(new Runnable() {
                        @Override public void run() {
                            if (!isFinishing()) showLoadCard(L10n.tr(LinkHealthActivity.this,
                                    "正在加载全部链接…", "正在載入全部連結…", "Loading all links…"), 0, allGuess);
                        }
                    });
                    // 不再只取前 5000 条：全库流式收，扫到哪就把"已加载 N / 总数（%）"写回浮层。
                    final List<LinkHealth.Target> ts = targetsSafe(
                            new LinkHealth.LoadProgress() {
                                @Override public void onProgress(final int done, final int total) {
                                    handler.post(new Runnable() {
                                        @Override public void run() {
                                            if (isFinishing()) return;
                                            showLoadCard(L10n.tr(LinkHealthActivity.this, "正在加载全部链接",
                                                            "正在載入全部連結", "Loading all links"),
                                                    done, total);
                                            if (gate != null) {
                                                gate.progress(L10n.tr(LinkHealthActivity.this, "正在加载全部链接",
                                                                "正在載入全部連結", "Loading all links"),
                                                        done, total);
                                            }
                                        }
                                    });
                                }
                            });
                    final Map<String, LinkHealth.Target> map = new HashMap<String, LinkHealth.Target>();
                    for (LinkHealth.Target t : ts) map.put(t.url, t);
                    handler.post(new Runnable() {
                        @Override public void run() {
                            loadingTargets = false;
                            if (isFinishing()) return;
                            targets = ts;
                            targetMap = map;
                            if (gate != null) gate.hide();
                            showLoadCard(L10n.tr(LinkHealthActivity.this, "正在建立链接索引…",
                                    "正在建立連結索引…", "Indexing links…"), 0, 0);
                            fill();
                        }
                    });
                }
            }, "link-health-targets").start();
            return;
        }
        if (!synced) {
            if (syncing) return;
            syncing = true;
            final List<LinkHealth.Target> ts = targets;
            /* 八万条目落库也要时间：这一步同样给浮层，避免停在一个空页面上没反应。 */
            showLoadCard(L10n.tr(this, "正在建立链接索引…", "正在建立連結索引…", "Indexing links…"), 0, Math.max(1, ts.size()));
            if (gate != null) gate.progress(L10n.tr(this, "正在建立链接索引", "正在建立連結索引", "Indexing links"),
                    0, Math.max(1, ts.size()));
            LinkHealth.syncTargetsAsync(this, ts, new LinkHealth.LoadProgress() {
                @Override public void onProgress(final int done, final int total) {
                    handler.post(new Runnable() {
                        @Override public void run() {
                            if (isFinishing()) return;
                            showLoadCard(L10n.tr(LinkHealthActivity.this, "正在建立链接索引…",
                                            "正在建立連結索引…", "Indexing links…"), done, total);
                            if (gate != null) {
                                gate.progress(L10n.tr(LinkHealthActivity.this, "正在建立链接索引",
                                                "正在建立連結索引", "Indexing links"), done, total);
                            }
                        }
                    });
                }
            }, new Runnable() {
                @Override public void run() {
                    syncing = false;
                    synced = true;
                    if (gate != null) gate.hide();
                    hideLoadCard();
                    if (!isFinishing()) fill();
                }
            });
            return;
        }
        /* 走到这里说明清单与索引都已就绪：把“加载中”浮层与页面内加载卡都收掉。 */
        if (gate != null) gate.hide();
        hideLoadCard();
        totalCount = targets.size();
        // 归档上一轮时先不读旧状态，页面直接显示“准备中”，避免新一轮里闪出上一轮结果。
        counts = LinkHealth.isPreparing() ? new HashMap<String, Integer>()
                : LinkStore.get(this).counts();
        checkedCount = 0;
        for (Map.Entry<String, Integer> e : counts.entrySet())
            if (!LinkHealth.UNKNOWN.equals(e.getKey())) checkedCount += e.getValue();
        // 新一轮检测时以本轮进度为准，否则旧结果会让“已查”提前显示成全部完成。
        if (LinkHealth.isRunning()) checkedCount = LinkHealth.progressDone();
        badCount = cnt(LinkHealth.DEAD);
        issueCount = 0;
        for (String st : new String[]{LinkHealth.SUSPECT, LinkHealth.BLOCKED, LinkHealth.CAPTCHA,
                LinkHealth.RATE, LinkHealth.TIMEOUT, LinkHealth.DNS, LinkHealth.TLS,
                LinkHealth.CONNECT, LinkHealth.SERVER, LinkHealth.INVALID})
            issueCount += cnt(st);
        lastVersion = LinkHealth.version();
        int keepY = resetScrollOnNextFill ? 0 : (scroll == null ? 0 : scroll.getScrollY());
        resetScrollOnNextFill = false;
        buildHeader();
        buildPage();
        restoreScroll(keepY);
        setRunLabel();
        updateProgress();
    }

    private void buildHeader() {
        if (summaryView != null && chipRow != null) {
            // 检测中每 900ms 只更新文字和计数，不重建横向分类条，
            // 否则用户刚往右滑就会被 removeAllViews 拉回最左边。
            updateHeaderTexts();
            return;
        }
        head.removeAllViews();
        chipViews.clear();
        chipLabels.clear();
        summaryView = Ui.tv(this, "", 13, p.textSub, true);
        head.addView(summaryView);
        progressView = Ui.tv(this, "", 11.5f, p.textSub);
        progressView.setPadding(0, Ui.dp(this, 4), 0, 0);
        head.addView(progressView);
        if (runBar == null) runBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        runBar.setMax(100);
        runBar.setProgress(0);
        runBar.setVisibility(View.GONE);
        head.addView(runBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 3)));

        LinearLayout tools = new LinearLayout(this);
        tools.setGravity(Gravity.CENTER_VERTICAL);
        tools.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 2));
        modeView = Ui.tv(this, "", 11.5f, GlassStyle.on(this) ? p.text : p.textSub);
        modeView.setSingleLine(true);
        if (GlassStyle.on(this)) {
            modeView.setBackground(GlassStyle.row(this, p.primary));
            modeView.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6));
        }
        modeView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        modeView.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { pickMode(false); }
        });
        tools.addView(modeView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        exportButton = Ui.tv(this, L10n.tr(this, "导出并分享", "匯出並分享", "Export"), 11.5f, p.text, true);
        exportButton.setGravity(Gravity.CENTER);
        exportButton.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6));
        exportButton.setBackground(GlassStyle.on(this)
                ? GlassStyle.button(this, p.primary, false) : Ui.bg(this, p.chipBg, 15));
        exportButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { exportCsv(); }
        });
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        elp.rightMargin = Ui.dp(this, 6);
        tools.addView(exportButton, elp);
        historyButton = Ui.tv(this, L10n.tr(this, "历史", "歷史", "History"), 11.5f, p.text, true);
        historyButton.setGravity(Gravity.CENTER);
        historyButton.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6));
        historyButton.setBackground(GlassStyle.on(this)
                ? GlassStyle.row(this, p.primary) : Ui.bg(this, p.chipBg, 15));
        historyButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showHistory(); }
        });
        tools.addView(historyButton, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView domainButton = Ui.tv(this, L10n.tr(this, "按域名", "按網域", "Domains"), 11.5f, p.text, true);
        domainButton.setGravity(Gravity.CENTER);
        domainButton.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6));
        domainButton.setBackground(GlassStyle.on(this)
                ? GlassStyle.row(this, p.primary) : Ui.bg(this, p.chipBg, 15));
        domainButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showDomains(); }
        });
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.leftMargin = Ui.dp(this, 6);
        tools.addView(domainButton, dlp);
        head.addView(tools);
        refreshModeView();

        HorizontalScrollView hs = new HorizontalScrollView(this);
        chipScroll = hs;
        hs.setHorizontalScrollBarEnabled(false);
        chipRow = new LinearLayout(this);
        chipRow.setOrientation(LinearLayout.HORIZONTAL);
        chipRow.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 12));
        addChip(chipRow, FILTER_ALL, L10n.tr(this, "全部", "全部", "All"), totalCount);
        addChip(chipRow, LinkHealth.DEAD, L10n.tr(this, "确认失效", "確認失效", "Dead"), badCount);
        addChip(chipRow, LinkHealth.SUSPECT, L10n.tr(this, "疑似失效", "疑似失效", "Suspect"), cnt(LinkHealth.SUSPECT));
        addChip(chipRow, LinkHealth.BLOCKED, L10n.tr(this, "受限/需登录", "受限/需登入", "Restricted"), cnt(LinkHealth.BLOCKED));
        addChip(chipRow, LinkHealth.CAPTCHA, L10n.tr(this, "反爬验证", "反爬驗證", "Bot check"), cnt(LinkHealth.CAPTCHA));
        addChip(chipRow, LinkHealth.RATE, L10n.tr(this, "限流", "限流", "Rate"), cnt(LinkHealth.RATE));
        addChip(chipRow, LinkHealth.TIMEOUT, L10n.tr(this, "超时", "逾時", "Timeout"), cnt(LinkHealth.TIMEOUT));
        addChip(chipRow, LinkHealth.CONNECT, L10n.tr(this, "连接失败", "連線失敗", "Connect"), cnt(LinkHealth.CONNECT));
        addChip(chipRow, LinkHealth.DNS, L10n.tr(this, "DNS", "DNS", "DNS"), cnt(LinkHealth.DNS));
        addChip(chipRow, LinkHealth.TLS, L10n.tr(this, "TLS", "TLS", "TLS"), cnt(LinkHealth.TLS));
        addChip(chipRow, LinkHealth.SERVER, L10n.tr(this, "服务端异常", "伺服器異常", "Server"), cnt(LinkHealth.SERVER));
        addChip(chipRow, LinkHealth.INVALID, L10n.tr(this, "地址错误", "位址錯誤", "Bad URL"), cnt(LinkHealth.INVALID));
        addChip(chipRow, LinkHealth.UNKNOWN, L10n.tr(this, "未检测", "未檢測", "Unchecked"), cnt(LinkHealth.UNKNOWN));
        addChip(chipRow, LinkHealth.OK, L10n.tr(this, "正常", "正常", "OK"), cnt(LinkHealth.OK));
        hs.addView(chipRow, new HorizontalScrollView.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        head.addView(hs);
        updateHeaderTexts();
    }

    private int headerTotal() {
        return LinkHealth.isRunning() && LinkHealth.progressTotal() > 0
                ? LinkHealth.progressTotal() : totalCount;
    }

    private void updateHeaderTexts() {
        if (summaryView != null) {
            summaryView.setText(L10n.tr(this, "已查 ", "已查 ", "Checked ") + checkedCount + " / " + headerTotal()
                    + L10n.tr(this, "，确认失效 ", "，確認失效 ", ", dead ") + badCount
                    + L10n.tr(this, "，异常 ", "，異常 ", ", issues ") + issueCount);
            summaryView.setTextColor(badCount > 0 ? 0xFFC43B2E : p.textSub);
        }
        updateProgress();
        refreshModeView();
        if (exportButton != null && !exporting) {
            exportButton.setText(L10n.tr(this, "导出并分享", "匯出並分享", "Export"));
        }
        for (Map.Entry<String, TextView> e : chipViews.entrySet()) {
            boolean on = e.getKey().equals(filter);
            TextView chip = e.getValue();
            String label = chipLabels.get(e.getKey());
            chip.setText(label + " " + (FILTER_ALL.equals(e.getKey()) ? totalCount : cnt(e.getKey())));
            boolean glass = GlassStyle.on(this);
            chip.setTextColor(glass ? p.text : (on ? p.onPrimary : p.text));
            chip.setTypeface(Typeface.DEFAULT, on ? Typeface.BOLD : Typeface.NORMAL);
            chip.setBackground(glass
                    ? (on ? GlassStyle.selection(this, 17) : GlassStyle.row(this, p.primary))
                    : Ui.bg(this, on ? p.primary : p.chipBg, 17));
        }
    }

    private void buildPage() {
        if (LinkHealth.isPreparing()) {
            String sig = "preparing|" + filter + "|" + page;
            if (sig.equals(lastPageSig)) return;
            lastPageSig = sig;
            list.removeAllViews();
            list.addView(note(L10n.tr(this, "正在归档上一轮结果，稍后显示新一轮。",
                    "正在歸檔上一輪結果，稍後顯示新一輪。",
                    "Archiving the previous round; the new round will appear shortly.")));
            pageBar.setVisibility(View.GONE);
            return;
        }
        int count = filterCount();
        if (count == 0) {
            String sig = "empty|" + filter + "|" + page + "|" + LinkHealth.isRunning()
                    + "|" + checkedCount;
            if (sig.equals(lastPageSig)) return;
            lastPageSig = sig;
            list.removeAllViews();
            if (LinkHealth.isRunning()) {
                list.addView(note(L10n.tr(this, "正在逐条检测，查完一条就会出现在这里。",
                        "正在逐條檢測，查完一條就會出現在這裡。",
                        "Checking one by one; rows appear here as each link finishes.")));
            } else {
                list.addView(note(checkedCount == 0
                        ? L10n.tr(this, "还没有检测结果，点右上角「开始检测」。",
                                "還沒有檢測結果，點右上角「開始檢測」。",
                                "No results yet. Tap Start in the top right.")
                        : L10n.tr(this, "这个分类暂时没有条目。", "這個分類暫時沒有條目。", "No items in this filter.")));
            }
            pageBar.setVisibility(View.GONE);
            return;
        }
        int pages = (count + PAGE_SIZE - 1) / PAGE_SIZE;
        if (page >= pages) page = pages - 1;
        if (page < 0) page = 0;
        List<LinkHealth.Result> pageResults = LinkStore.get(this).page(filter, page * PAGE_SIZE, PAGE_SIZE);
        // SQLite 已经按状态排好序，只取当前页 30 条，不再把四万条读进内存。
        StringBuilder sig = new StringBuilder();
        sig.append(filter).append('|').append(page).append('|').append(count);
        for (LinkHealth.Result r : pageResults) {
            if (targetMap.get(r.url) == null) continue;
            sig.append('|').append(r.url).append('=').append(r.status);
        }
        // 状态没变就不拆整页。检测中每 900ms 重建 30 行会让列表闪、滑动位置发飘。
        if (sig.toString().equals(lastPageSig)) return;
        lastPageSig = sig.toString();
        list.removeAllViews();
        for (LinkHealth.Result r : pageResults) {
            LinkHealth.Target t = targetMap.get(r.url);
            if (t == null) continue;
            Row row = new Row();
            row.target = t;
            row.result = r;
            list.addView(rowView(row));
        }
        refreshPageBar(count, pages);
    }

    private void refreshPageBar(int size, int pages) {
        pageBar.removeAllViews();
        pageBar.setVisibility(View.VISIBLE);
        TextView prev = pageButton(L10n.tr(this, "‹ 上一页", "‹ 上一頁", "‹ Prev"), page > 0);
        prev.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (page > 0) { page--; lastPageSig = null; fill(); }
            }
        });
        pageBar.addView(prev);
        pageLabel = Ui.tv(this, L10n.tr(this, "第 ", "第 ", "Page ") + (page + 1) + " / " + pages
                + L10n.tr(this, " 页 · 共 " + size + " 条", " 頁 · 共 " + size + " 條", " · " + size + " items"),
                12, p.textSub, true);
        pageLabel.setGravity(Gravity.CENTER);
        pageBar.addView(pageLabel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView next = pageButton(L10n.tr(this, "下一页 ›", "下一頁 ›", "Next ›"), page < pages - 1);
        next.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (page < pages - 1) { page++; lastPageSig = null; fill(); }
            }
        });
        pageBar.addView(next);
    }

    private void restoreScroll(final int y) {
        if (scroll != null && y > 0) {
            scroll.post(new Runnable() {
                @Override public void run() {
                    View child = scroll.getChildAt(0);
                    int max = child == null ? 0 : Math.max(0, child.getHeight() - scroll.getHeight());
                    scroll.scrollTo(0, Math.min(y, max));
                }
            });
        }
    }

    private int cnt(String status) {
        Integer n = counts.get(status);
        return n == null ? 0 : n;
    }

    private int filterCount() {
        if (FILTER_ALL.equals(filter)) return totalCount;
        return cnt(filter);
    }

    private TextView pageButton(String text, boolean enabled) {
        TextView b = Ui.tv(this, text, 12.5f, enabled ? p.text : p.textSub, enabled);
        b.setGravity(Gravity.CENTER);
        b.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 8));
        b.setBackground(GlassStyle.on(this) ? GlassStyle.row(this, p.primary)
                : Ui.bg(this, p.chipBg, 16));
        if (GlassStyle.on(this)) Ui.glassPress(this, b);
        b.setAlpha(enabled ? 1f : 0.45f);
        return b;
    }

    private void addChip(LinearLayout row, final String key, String text, int n) {
        boolean on = key.equals(filter);
        boolean glass = GlassStyle.on(this);
        TextView chip = Ui.tv(this, text + " " + n, 12.5f,
                glass ? p.text : (on ? p.onPrimary : p.text), on);
        chip.setGravity(Gravity.CENTER);
        chip.setPadding(Ui.dp(this, 12), Ui.dp(this, 7), Ui.dp(this, 12), Ui.dp(this, 7));
        chip.setBackground(glass
                ? (on ? GlassStyle.selection(this, 17) : GlassStyle.row(this, p.primary))
                : Ui.bg(this, on ? p.primary : p.chipBg, 17));
        chip.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                filter = key;
                page = 0;
                lastPageSig = null;
                resetScrollOnNextFill = true;
                fill();
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = Ui.dp(this, 8);
        row.addView(chip, lp);
        chipViews.put(key, chip);
        chipLabels.put(key, text);
    }

    private TextView note(String s) {
        TextView t = Ui.tv(this, s, 13, p.textSub);
        t.setPadding(Ui.dp(this, 4), Ui.dp(this, 18), Ui.dp(this, 4), Ui.dp(this, 18));
        return t;
    }

    private View rowView(final Row row) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        box.setBackground(GlassStyle.on(this) ? GlassStyle.row(this, p.primary)
                : Ui.bg(this, p.surface, 13));

        LinearLayout titleLine = new LinearLayout(this);
        titleLine.setGravity(Gravity.CENTER_VERTICAL);
        titleLine.setPadding(Ui.dp(this, 23), 0, 0, 0);
        TextView title = Ui.tv(this, row.target.title, 13.5f, p.text, true);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        titleLine.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView section = Ui.tv(this, row.target.section, 10.5f, p.textSub);
        section.setSingleLine(true);
        section.setPadding(Ui.dp(this, 7), 0, 0, 0);
        titleLine.addView(section, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        box.addView(titleLine);

        if (row.target.page != null && row.target.page.length() > 0) {
            TextView page = Ui.tv(this, L10n.tr(this, "页面：", "頁面：", "Page: ") + row.target.page,
                    10.5f, p.textSub);
            page.setSingleLine(true);
            page.setEllipsize(android.text.TextUtils.TruncateAt.END);
            page.setPadding(Ui.dp(this, 23), Ui.dp(this, 2), 0, 0);
            box.addView(page);
        }

        LinearLayout urlLine = new LinearLayout(this);
        urlLine.setGravity(Gravity.CENTER_VERTICAL);
        ImageView icon = new ImageView(this);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        /* 应用条目在库里存的是 @d:<id>（图标已是库内 BLOB），直接走 Ui.icon 才能解码出来；
           插件条目仍是 plugin:key 形式，继续按资源名找 drawable。 */
        String iconKey = row.target.iconRes == null ? "" : row.target.iconRes;
        if (iconKey.startsWith("plugin:")) {
            int ic = LinkHealth.iconFor(this, row.target);
            if (ic != 0) icon.setImageResource(ic);
        } else {
            Ui.icon(icon, iconKey);
        }
        urlLine.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 30), Ui.dp(this, 30)));
        String shownStatus = row.result == null ? LinkHealth.UNKNOWN : row.result.status;
        TextView url = Ui.tv(this, LinkHealth.displayUrl(row.target.url, shownStatus), 11,
                statusColor(shownStatus));
        url.setSingleLine(true);
        url.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        url.setPadding(Ui.dp(this, 8), 0, 0, 0);
        urlLine.addView(url, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView st = Ui.tv(this, LinkHealth.statusLabel(this,
                row.result == null ? LinkHealth.UNKNOWN : row.result.status), 10.5f,
                statusColor(row.result == null ? LinkHealth.UNKNOWN : row.result.status), true);
        st.setPadding(Ui.dp(this, 7), 0, 0, 0);
        applyStatusBadge(st, row.result == null ? LinkHealth.UNKNOWN : row.result.status);
        urlLine.addView(st);
        LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        ulp.topMargin = Ui.dp(this, 4);
        box.addView(urlLine, ulp);

        if (row.result != null && row.result.message != null && row.result.message.length() > 0
                && LinkHealth.isBad(row.result.status)) {
            TextView why = Ui.tv(this, row.result.message, 10, p.textSub);
            why.setPadding(Ui.dp(this, 23), Ui.dp(this, 3), 0, 0);
            why.setSingleLine(true);
            why.setEllipsize(android.text.TextUtils.TruncateAt.END);
            box.addView(why);
        }

        box.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                LinkHealth.Target t = row.target;
                if (t.detailType != null && t.detailType.length() > 0 && t.detailIndex >= 0) {
                    DetailActivity.open(LinkHealthActivity.this, t.detailType, t.detailIndex, t.title);
                } else if (t.detailType != null && t.detailType.length() > 0) {
                    DetailActivity.open(LinkHealthActivity.this, t.detailType, t.detailIndex, t.title);
                } else if (Pages.isUrl(t.url)) {
                    WebSheet.showWeb(LinkHealthActivity.this, p, t.url);
                }
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, 7);
        box.setLayoutParams(lp);
        return box;
    }

    private void applyStatusBadge(TextView st, String status) {
        st.setBackground(null);
        if (LinkHealth.OK.equals(status)) {
            // “白”代表正常：浅色主题用白色小胶囊托住深色字，深色主题直接用白字。
            st.setTextColor(p.dark ? 0xFFFFFFFF : 0xFF111111);
            if (!p.dark) {
                android.graphics.drawable.GradientDrawable g =
                        new android.graphics.drawable.GradientDrawable();
                g.setColor(0xFFFFFFFF);
                g.setStroke(1, p.divider);
                g.setCornerRadius(Ui.dp(this, 10));
                st.setBackground(g);
                st.setPadding(Ui.dp(this, 7), Ui.dp(this, 1), Ui.dp(this, 7), Ui.dp(this, 1));
            }
        }
    }

    private int statusColor(String status) {
        if (LinkHealth.OK.equals(status)) return p.dark ? 0xFFFFFFFF : p.text;
        if (LinkHealth.DEAD.equals(status)) return 0xFFC62828;
        if (LinkHealth.SUSPECT.equals(status)) return 0xFF2E7D32;
        if (LinkHealth.BLOCKED.equals(status)) return 0xFF558B2F;
        if (LinkHealth.CAPTCHA.equals(status)) return 0xFF7B4FA0;
        if (LinkHealth.RATE.equals(status)) return 0xFFD98200;
        if (LinkHealth.TIMEOUT.equals(status)) return 0xFF3F6FB5;
        if (LinkHealth.CONNECT.equals(status)) return 0xFF5C6B73;
        if (LinkHealth.DNS.equals(status)) return 0xFF6A5ACD;
        if (LinkHealth.TLS.equals(status)) return 0xFF8A4B8A;
        if (LinkHealth.SERVER.equals(status)) return 0xFF5C6B73;
        if (LinkHealth.INVALID.equals(status)) return 0xFF9A4A4A;
        return p.textSub;
    }

    private static class Row {
        LinkHealth.Target target;
        LinkHealth.Result result;
    }
}
