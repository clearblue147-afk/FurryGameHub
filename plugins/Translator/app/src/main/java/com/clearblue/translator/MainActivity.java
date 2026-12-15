package com.clearblue.translator;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.AbsListView;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 各种语言翻译：在线 4096 通道测速 + 离线模型 + 多目标同时翻译 + TXT 同目录导出。
 * 页面风格沿用前几款插件：深青底、圆角卡片、薄荷色主色。
 */
public class MainActivity extends Activity {

    private static int BG = 0xFF0B1A19;
    private static int CARD = 0xFF122A28;
    private static int CARD2 = 0xFF173533;
    private static int PRIMARY = 0xFF3DD6B5;
    private static int TEXT = 0xFFE6F5F1;
    private static int SUB = 0xFF9DB8B2;
    private static int LINE = 0xFF234643;
    private Palette p;

    private static final int REQ_TXT = 4101;
    private static final int REQ_SAVE = 4102;
    private static final int REQ_VOICE = 4103;
    private static final int REQ_BATCH = 4104;
    private static final int REQ_IMAGE = 4105;
    private static final int REQ_SCREEN = 4106;
    private static final int REQ_OVERLAY = 4107;
    private static final int REQ_GLOSSARY_IMPORT = 4108;
    private static final int REQ_GLOSSARY_EXPORT = 4109;
    private android.app.Dialog progressDialog;
    private boolean progressHidden;

    private String source = "auto";
    private final Set<String> targets = new LinkedHashSet<>();
    private boolean online = true;          // 第 4 行：联网 / 本地
    private boolean localWhenOnline = false; // 第 2 行：有网也先用本地
    private boolean orderOn = false;         // 第 3 行

    private EditText input;
    private LinearLayout resultBox;
    private TextView srcLabel, dstLabel, statusView, engineView, modeView, orderView, onlinePill, localPill;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final List<String> results = new ArrayList<>();
    private final List<String> resultLangs = new ArrayList<>();
    private final java.util.Map<String, String> outputs = new java.util.LinkedHashMap<>();
    private volatile boolean cancel;
    private TextView cancelBtn;
    private final java.util.concurrent.ExecutorService pool =
            java.util.concurrent.Executors.newFixedThreadPool(3);
    private String importedPath;
    private String importedName;
    private String importedExt = ".txt";
    private Subtitles subtitle;
    private Runnable langRender;

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        handleShare(intent);
    }

    private void handleShare(Intent i) {
        if (i == null || !Intent.ACTION_SEND.equals(i.getAction())) return;
        String t = i.getStringExtra(Intent.EXTRA_TEXT);
        if (t != null && t.length() > 0) input.setText(t);
    }

    protected void onCreate(Bundle b) {
        super.onCreate(b);
        
        SpringStyle.install(this);
if (LocaleHelper.applyIntent(this, getIntent())) { recreate(); return; }
        applyTheme();
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(p.dark ? 0
                : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        targets.add("en-US");
        targets.add("ja");
        Endpoints.init(this);
        Jobs.init(this);
        setContentView(build());
        handleShare(getIntent());
        Endpoints.rankAsync(new Runnable() {
            @Override public void run() {
                ui.post(new Runnable() {
                    @Override public void run() {
                        int usable = 0;
                        for (Endpoints.Ep e : Endpoints.pool()) if (!e.dead) usable++;
                        engineView.setText("在线通道 " + usable + "/" + Endpoints.pool().size() + " 可用 · 最快 "
                                + fastest() + " · 离线模型按需下载");
                    }
                });
            }
        });
    }

    private void applyTheme() {
        p = Palette.of(this);
        BG = p.bg; CARD = p.surface; CARD2 = p.surfaceAlt;
        TEXT = p.text; SUB = p.textSub; PRIMARY = p.primary; LINE = p.divider;
    }

    @Override public void onConfigurationChanged(android.content.res.Configuration c) {
        super.onConfigurationChanged(c);
        if ("auto".equals(Palette.mode(this)
        ) && ((c.uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES) != p.dark) {
            recreate();
        }
    }

    private String fastest() {
        for (Endpoints.Ep e : Endpoints.sorted()) {
            if (!e.dead && e.cost != Long.MAX_VALUE) return e.base.replace("https://", "");
        }
        return "等待测速";
    }

    // ---------- 页面 ----------

    private View build() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);

        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), dp(14), dp(16), dp(28));

        // 标题
        LinearLayout head = row();
        LinearLayout titles = col();
        TextView t = tv("各种语言翻译", 23, TEXT, true);
        titles.addView(t);
        titles.addView(tv("全球语言 · 方言 · 文言文 · 多目标同时输出", 12, SUB, false));
        head.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView chan = tv("通道", 12, PRIMARY, true);
        chan.setPadding(0, 0, dp(10), 0);
        chan.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showChannels(); }
        });
        head.addView(chan);
        TextView hist = tv("历史", 12, PRIMARY, true);
        hist.setPadding(0, 0, dp(10), 0);
        hist.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showHistory(); }
        });
        head.addView(hist);
        TextView gloss = tv("术语表", 12, PRIMARY, true);
        gloss.setPadding(0, 0, dp(10), 0);
        gloss.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showGlossary(); }
        });
        head.addView(gloss);
        TextView badge = tv("4096 通道", 11, PRIMARY, true);
        badge.setBackground(round(CARD2, 12));
        badge.setPadding(dp(9), dp(5), dp(9), dp(5));
        head.addView(badge);
        col.addView(head);
        LinearLayout appearance = row();
        appearance.setPadding(0, dp(8), 0, 0);
        TextView theme = tv("外观 · " + Palette.label(Palette.mode(this)), 11.5f, PRIMARY, true);
        theme.setPadding(dp(10), dp(6), dp(10), dp(6));
        theme.setBackground(round(CARD2, 12));
        theme.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showTheme(); }
        });
        appearance.addView(theme);
        TextView appearanceNote = tv("浅色 / 深色 / 跟随系统", 11, SUB, false);
        appearanceNote.setPadding(dp(8), 0, 0, 0);
        appearance.addView(appearanceNote);
        col.addView(appearance);
        col.addView(space(14));

        // 语言选择
        LinearLayout langCard = card();
        langCard.addView(section("翻译方向"));
        langCard.addView(langRow("原文语言", srcLabel = tv("", 14, TEXT, true), new View.OnClickListener() {
            @Override public void onClick(View v) { pickLangs(false); }
        }));
        langCard.addView(divider());
        langCard.addView(langRow("目标语言（可多选）", dstLabel = tv("", 14, TEXT, true), new View.OnClickListener() {
            @Override public void onClick(View v) { pickLangs(true); }
        }));
        langCard.addView(tv("方言与文言文走同一套语言表；接口不支持时会自动降到最接近的通用语言，并在结果里标明。",
                11.5f, SUB, false));
        col.addView(langCard);
        col.addView(space(12));

        // 输入
        LinearLayout inCard = card();
        LinearLayout inHead = row();
        inHead.addView(section("输入文本"), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView voice = tv("语音", 12, PRIMARY, true);
        voice.setPadding(0, 0, dp(12), 0);
        voice.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { voiceInput(); }
        });
        inHead.addView(voice);
        TextView clear = tv("清空", 12, PRIMARY, true);
        clear.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { input.setText(""); }
        });
        inHead.addView(clear);
        inCard.addView(inHead);
        input = new TrEditText(this);
        input.setHint("输入要翻译的内容，可粘贴整段文字或导入 TXT");
        input.setHintTextColor(0xFF6F8C86);
        input.setTextColor(TEXT);
        input.setTextSize(15);
        input.setGravity(Gravity.TOP);
        input.setBackground(round(CARD2, 14));
        input.setPadding(dp(12), dp(12), dp(12), dp(12));
        input.setMinLines(4);
        input.setMaxLines(9);
        inCard.addView(input, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        col.addView(inCard);
        col.addView(space(10));

        // 动作
        LinearLayout actions = row();
        actions.addView(primaryButton("翻译", new View.OnClickListener() {
            @Override public void onClick(View v) { translateAll(); }
        }), new LinearLayout.LayoutParams(0, dp(46), 1f));
        actions.addView(spaceH(8));
        actions.addView(ghostButton("导入 TXT", new View.OnClickListener() {
            @Override public void onClick(View v) { importTxt(); }
        }), new LinearLayout.LayoutParams(0, dp(46), 1f));
        actions.addView(spaceH(8));
        actions.addView(ghostButton("导出", new View.OnClickListener() {
            @Override public void onClick(View v) { export(); }
        }), new LinearLayout.LayoutParams(0, dp(46), 1f));
        col.addView(actions);
        col.addView(space(8));
        LinearLayout st = row();
        statusView = tv("", 11.5f, SUB, false);
        st.addView(statusView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        cancelBtn = tv("取消", 12, 0xFFFF8A80, true);
        cancelBtn.setVisibility(View.GONE);
        cancelBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                cancel = true;
                statusView.setText("正在取消…已完成的会保留");
            }
        });
        st.addView(cancelBtn);
        col.addView(st);
        LinearLayout more = col();
        more.setPadding(0, dp(2), 0, dp(2));
        LinearLayout moreTitle = row();
        moreTitle.addView(tv("更多功能", 12, SUB, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        moreTitle.addView(tv("点一下就能用", 10.5f, SUB, false));
        more.addView(moreTitle);
        more.addView(space(6));
        LinearLayout row1 = row();
        addTool(row1, "批量 TXT", new View.OnClickListener() {
            @Override public void onClick(View v) { batchTxt(); }
        });
        addTool(row1, "图片取字", new View.OnClickListener() {
            @Override public void onClick(View v) { pickImage(); }
        });
        addTool(row1, "对比", new View.OnClickListener() {
            @Override public void onClick(View v) { compareAll(); }
        });
        addTool(row1, "复制全部", new View.OnClickListener() {
            @Override public void onClick(View v) { copyAll(); }
        });
        more.addView(row1);
        more.addView(space(6));
        LinearLayout row2 = row();
        addTool(row2, "分享全部", new View.OnClickListener() {
            @Override public void onClick(View v) { shareAll(); }
        });
        addTool(row2, "任务", new View.OnClickListener() {
            @Override public void onClick(View v) { showTasks(); }
        });
        addTool(row2, "岛授权", new View.OnClickListener() {
            @Override public void onClick(View v) { requestIslandAuth(null); }
        });
        addTool(row2, "权限", new View.OnClickListener() {
            @Override public void onClick(View v) { showPermissions(); }
        });
        more.addView(row2);
        more.addView(space(6));
        LinearLayout row3 = row();
        addTool(row3, "屏幕翻译", new View.OnClickListener() {
            @Override public void onClick(View v) { startScreenTranslate(); }
        });
        addTool(row3, "停止屏幕", new View.OnClickListener() {
            @Override public void onClick(View v) { stopScreenTranslate(); }
        });
        addTool(row3, "记忆", new View.OnClickListener() {
            @Override public void onClick(View v) { showMemory(); }
        });
        View filler = new View(this);
        row3.addView(filler, new LinearLayout.LayoutParams(0, dp(40), 3f));
        more.addView(row3);
        col.addView(more);
        col.addView(tv("提示：联网翻译会把文本发给所选第三方公共通道；证件号、住址、私密内容请先切到本地翻译。",
                11, SUB, false));
        col.addView(space(12));

        // 结果
        resultBox = col();
        col.addView(resultBox);

        col.addView(space(14));

        // 最下面固定四行
        LinearLayout foot = card();
        foot.addView(section("翻译设置"));
        engineView = tv("在线通道测速中…", 12.5f, SUB, false);
        TextView dl = tv("下载离线模型", 12, PRIMARY, true);
        dl.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { downloadLocal(); }
        });
        dl.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) { showModels(); return true; }
        });
        foot.addView(footRow("① 引擎状态", engineView, dl));
        modeView = tv("", 12.5f, SUB, false);
        TextView modeTap = tv("切换", 12, PRIMARY, true);
        modeTap.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                localWhenOnline = !localWhenOnline;
                syncFooter();
            }
        });
        foot.addView(footRow("② 有网时优先本地", modeView, modeTap));
        orderView = tv("", 12.5f, SUB, false);
        TextView orderTap = tv("切换", 12, PRIMARY, true);
        orderTap.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { orderOn = !orderOn; syncFooter(); }
        });
        foot.addView(footRow("③ 语序适配", orderView, orderTap));
        LinearLayout onlineRow = row();
        onlineRow.setGravity(Gravity.CENTER_VERTICAL);
        onlineRow.addView(tv("④ 翻译来源", 13, TEXT, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        onlinePill = pill("联网翻译", true);
        localPill = pill("本地翻译", false);
        onlinePill.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { online = true; syncFooter(); }
        });
        localPill.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { online = false; syncFooter(); }
        });
        onlineRow.addView(onlinePill);
        onlineRow.addView(spaceH(6));
        onlineRow.addView(localPill);
        foot.addView(onlineRow);
        col.addView(foot);

        sv.addView(col, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        srcLabel.setText(Langs.byCode(source).zh);
        syncDst();
        syncFooter();
        return root;
    }

    private void syncFooter() {
        if (modeView != null) modeView.setText(localWhenOnline ? "已开启：有网也先走本地模型" : "关闭：有网先走在线，失败再本地");
        if (orderView != null) orderView.setText(orderOn ? "开启：简单句按目标语言主宾动调整" : "关闭：完全交给翻译引擎");
        if (onlinePill != null) {
            onlinePill.setBackground(round(online ? PRIMARY : CARD2, 14));
            onlinePill.setTextColor(online ? 0xFF07201C : SUB);
            localPill.setBackground(round(online ? CARD2 : PRIMARY, 14));
            localPill.setTextColor(online ? SUB : 0xFF07201C);
        }
    }

    private void syncDst() {
        StringBuilder sb = new StringBuilder();
        for (String c : targets) {
            if (sb.length() > 0) sb.append("、");
            sb.append(Langs.byCode(c).zh);
        }
        dstLabel.setText(sb.length() == 0 ? "点这里选择目标语言" : sb.toString());
    }

    // ---------- 语言选择 ----------

    private void showTheme() {
        final android.app.Dialog[] hold = new android.app.Dialog[1];
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, "外观"));
        body.addView(Sheet.note(this, p, "选择浅色、深色，或跟随系统。切换后立即重绘页面。"));
        String[] modes = {"auto", "light", "dark"};
        String[] labels = {"跟随系统", "浅色", "深色"};
        for (int i = 0; i < 3; i++) {
            final String mode = modes[i];
            LinearLayout row = Sheet.row(this, p, labels[i], mode.equals(Palette.mode(this)) ? "当前" : "", PRIMARY);
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Palette.setMode(MainActivity.this, mode);
                    if (hold[0] != null) hold[0].dismiss();
                    recreate();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(6);
            body.addView(row, lp);
        }
        LinearLayout close = Sheet.action(this, p, "关闭", false);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (hold[0] != null) hold[0].dismiss(); }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
        lp.topMargin = dp(12);
        body.addView(close, lp);
        hold[0] = Sheet.show(this, p, body);
    }

    private void pickLangs(final boolean multi) {
        final Dialog[] dlg = new Dialog[1];
        final LinearLayout box = Sheet.body(this, p);
        box.addView(Sheet.title(this, p, multi ? "选择目标语言（可多选）" : "选择原文语言"));

        EditText search = new TrEditText(this);
        search.setHint("搜索语言 / 国家 / 代码");
        search.setHintTextColor(p.textSub);
        search.setTextColor(p.text);
        search.setTextSize(14);
        search.setSingleLine(true);
        search.setBackground(Sheet.round(this, p.surfaceAlt, 12));
        search.setPadding(dp(12), dp(8), dp(12), dp(8));
        box.addView(search, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44)));

        final TextView counter = new TrTextView(this);
        counter.setTextColor(p.textSub);
        counter.setTextSize(11);
        counter.setPadding(dp(4), dp(8), dp(4), dp(4));
        box.addView(counter, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        final List<Langs.L> data = new ArrayList<>();
        final ListView list = new ListView(this);
        list.setDivider(new ColorDrawable(Color.TRANSPARENT));
        list.setDividerHeight(dp(6));
        list.setVerticalScrollBarEnabled(true);
        list.setClipToPadding(false);
        list.setPadding(0, 0, 0, 0);
        list.setSelector(new ColorDrawable(Color.TRANSPARENT));
        final boolean[] showAll = {!multi};
        final LangAdapter adapter = new LangAdapter(data, multi);
        adapter.bind(list);
        list.setAdapter(adapter);
        final LinearLayout[] okHolder = new LinearLayout[1];
        TextView clear = new TrTextView(this);
        clear.setText("清空已选");
        clear.setTextSize(11);
        clear.setTextColor(p.primary);
        clear.setGravity(Gravity.END);
        clear.setPadding(dp(4), 0, dp(4), dp(4));
        clear.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                targets.clear();
                syncDst();
                adapter.notifyDataSetChanged();
                if (okHolder[0] != null) ((TextView) okHolder[0].getChildAt(0)).setText("确定（已选 0）");
                counter.setText("已选 0 种 · 当前列表 " + data.size() + " 条");
            }
        });
        box.addView(clear, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(28)));
        final Runnable[] renderRef = new Runnable[1];
        final TextView allBtn = new TrTextView(this);
        allBtn.setTextSize(11);
        allBtn.setTextColor(p.primary);
        allBtn.setGravity(Gravity.START);
        allBtn.setPadding(dp(4), 0, dp(4), dp(4));
        allBtn.setText(showAll[0] ? "只看可翻译语言" : "显示全部语言（含接口不支持的）");
        allBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                showAll[0] = !showAll[0];
                allBtn.setText(showAll[0] ? "只看可翻译语言" : "显示全部语言（含接口不支持的）");
                if (renderRef[0] != null) renderRef[0].run();
            }
        });
        box.addView(allBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(28)));
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                Langs.L lang = data.get(position);
                if (multi) {
                    if (targets.contains(lang.code)) targets.remove(lang.code);
                    else targets.add(lang.code);
                    syncDst();
                    if (okHolder[0] != null) ((TextView) okHolder[0].getChildAt(0))
                            .setText("确定（已选 " + targets.size() + "）");
                    adapter.notifyDataSetChanged();
                    counter.setText("已选 " + targets.size() + " 种 · 当前列表 " + data.size() + " 条");
                } else {
                    source = lang.code;
                    srcLabel.setText(lang.zh);
                    if (dlg[0] != null) dlg[0].dismiss();
                }
            }
        });
        LinearLayout.LayoutParams listLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        listLp.topMargin = dp(4);
        box.addView(list, listLp);

        final LinearLayout ok = multi ? Sheet.action(this, p, "确定（已选 " + targets.size() + "）", true) : null;
        okHolder[0] = ok;
        if (ok != null) {
            ok.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    syncDst();
                    if (dlg[0] != null) dlg[0].dismiss();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
            lp.topMargin = dp(10);
            box.addView(ok, lp);
        }
        LinearLayout close = Sheet.action(this, p, "关闭", false);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                syncDst();
                if (dlg[0] != null) dlg[0].dismiss();
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        lp.topMargin = dp(8);
        box.addView(close, lp);

        final Runnable render = new Runnable() {
            @Override public void run() {
                String q = search.getText().toString().trim().toLowerCase(Locale.ROOT);
                data.clear();
                HashSet<String> variantBases = new HashSet<>();
                for (Langs.L x : Langs.all()) {
                    int dash = x.code.indexOf('-');
                    if (dash > 0) variantBases.add(x.code.substring(0, dash).toLowerCase(Locale.ROOT));
                }
                for (Langs.L l : Langs.all()) {
                    if (multi && "auto".equals(l.code)) continue;
                    if (multi && !showAll[0] && !Langs.translatable(l.code)) continue;
                    if (multi && !l.code.contains("-")
                            && variantBases.contains(l.code.toLowerCase(Locale.ROOT))) continue;
                    if (q.length() > 0 && !(l.zh.toLowerCase(Locale.ROOT).contains(q)
                            || l.en.toLowerCase(Locale.ROOT).contains(q)
                            || l.code.toLowerCase(Locale.ROOT).contains(q))) continue;
                    data.add(l);
                }
                adapter.notifyDataSetChanged();
                if (data.size() == 0) {
                    counter.setText("没有匹配的语言，换个关键词试试");
                } else {
                    counter.setText((showAll[0] ? "全部 " : "可翻译 ") + data.size() + " 条 · 已选 "
                            + targets.size() + " 种");
                }
            }
        };
        renderRef[0] = render;
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) { render.run(); }
        });
        render.run();
        int h = (int) (getResources().getDisplayMetrics().heightPixels * 0.78f);
        dlg[0] = Sheet.showFixed(this, p, box, h);
        final Dialog d = dlg[0];
        d.setOnDismissListener(new android.content.DialogInterface.OnDismissListener() {
            @Override public void onDismiss(android.content.DialogInterface dialog) { syncDst(); }
        });
    }

    private final class LangAdapter extends BaseAdapter {
        private final List<Langs.L> data;
        private final boolean multi;
        private ListView bound;
        LangAdapter(List<Langs.L> d, boolean m) { data = d; multi = m; }
        void bind(ListView v) { bound = v; }
        @Override public int getCount() { return data.size(); }
        @Override public Object getItem(int i) { return data.get(i); }
        @Override public long getItemId(int i) { return i; }
        @Override public View getView(int i, View convert, ViewGroup parent) {
            Langs.L l = data.get(i);
            boolean selected = multi ? targets.contains(l.code) : source.equals(l.code);
            LinearLayout row = new LinearLayout(MainActivity.this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(dp(12), dp(10), dp(12), dp(10));
            row.setBackground(Sheet.round(MainActivity.this,
                    selected ? p.primary : p.surfaceAlt, 10));
            row.setLayoutParams(new AbsListView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            TextView name = new TrTextView(MainActivity.this);
            name.setText((selected ? "✓  " : "") + l.zh);
            name.setTextSize(14);
            name.setTextColor(selected ? p.onPrimary : p.text);
            name.setTypeface(Typeface.DEFAULT_BOLD);
            row.addView(name);
            TextView meta = new TrTextView(MainActivity.this);
            meta.setText(l.code + (l.dialect ? " · 方言" : "") + " · " + (l.en == null ? "" : l.en)
                    + (Langs.translatable(l.code) ? " · 可翻译" : " · 接口不支持"));
            meta.setTextSize(10.5f);
            meta.setTextColor(selected ? p.onPrimary : p.textSub);
            meta.setPadding(0, dp(2), 0, 0);
            row.addView(meta);
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (bound != null) bound.performItemClick(v, i, i);
                }
            });
            return row;
        }
    }

    private String[] labels(List<Langs.L> ls) {
        String[] out = new String[ls.size()];
        for (int i = 0; i < ls.size(); i++) {
            Langs.L l = ls.get(i);
            out[i] = l.zh + "  ·  " + l.code + (l.dialect ? "  [方言]" : "");
        }
        return out;
    }

    // ---------- 翻译 ----------

    private void translateAll() {
        final String text = input.getText().toString().trim();
        if (text.length() == 0) {
            toast("先输入要翻译的内容");
            return;
        }
        if (targets.isEmpty()) {
            toast("先选至少一个目标语言");
            return;
        }
        if (!online && "auto".equals(source)) {
            toast("本地翻译需要先指定原文语言，自动检测只有联网通道能做");
            return;
        }
        if (!online) {
            boolean any = false;
            for (String c : targets) if (LocalEngine.supports(c)) any = true;
            if (!any) {
                toast("所选目标语言没有离线模型，请换语言或切回联网翻译");
                return;
            }
        }
        hideKeyboard();
        resultBox.removeAllViews();
        results.clear();
        resultLangs.clear();
        outputs.clear();
        cancel = false;
        cancelBtn.setVisibility(View.VISIBLE);
        statusView.setText("翻译中…");
        final List<String> ts = new ArrayList<>(targets);
        for (final String code : ts) {
            final Langs.L l = Langs.byCode(code);
            final LinearLayout card = card();
            TextView head = tv(l.zh + " · " + l.order + (l.dialect ? " · 方言" : "")
                    + (Endpoints.degraded(code) ? " · 接口不支持时会降级" : ""), 14, PRIMARY, true);
            card.addView(head);
            final TextView body = tv("翻译中…", 14, TEXT, false);
            body.setTextIsSelectable(true);
            body.setLineSpacing(dp(4), 1f);
            card.addView(body);
            LinearLayout ops = row();
            TextView copy = tv("复制", 12, PRIMARY, true);
            copy.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    android.content.ClipboardManager cm = (android.content.ClipboardManager)
                            getSystemService(CLIPBOARD_SERVICE);
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("翻译", body.getText()));
                    toast("已复制");
                }
            });
            ops.addView(copy);

            card.addView(ops);
            resultBox.addView(card);
            resultBox.addView(space(10));

            pool.execute(new Runnable() {
                @Override public void run() {
                    String src = "auto".equals(source) ? "auto" : source;
                    String out;
                    String used;
                    if (subtitle != null) {
                        String[] u = new String[1];
                        out = translateSubtitle(src, code, u);
                        used = u[0];
                    } else {
                        String prepared = orderOn ? Order.prepare(text, src, code) : text;
                        if (cancel) return;
                        String[] u = new String[1];
                        out = translatePlain(prepared, src, code, u);
                        used = u[0];
                    }
                    if (Store.validTranslation(out)) {
                        out = Store.applyGlossary(MainActivity.this, out);
                        if (Store.validTranslation(out)) {
                            Store.tmPut(MainActivity.this, src, code, text, out);
                            Store.addHistory(MainActivity.this, src, code, text, out);
                        } else {
                            out = null;
                        }
                    } else {
                        out = null;
                    }
                    final String fo = out;
                    final String fu = used;
                    ui.post(new Runnable() {
                        @Override public void run() {
                            if (cancel || outputs.size() >= targets.size()) {
                                cancelBtn.setVisibility(View.GONE);
                            }
                            if (cancel) {
                                body.setText("已取消");
                                return;
                            }
                            if (fo == null) {
                                body.setText("这条语言没有可用通道：在线通道全部失败，且本地没有对应模型。");
                                body.setTextColor(0xFFFF8A80);
                                statusView.setText("部分语言失败，可切换翻译来源重试");
                            } else {
                                body.setText(fo);
                                results.add(fo);
                                resultLangs.add(code);
                                outputs.put(code, fo);
                                if (results.size() == 1) statusView.setText("完成 · 使用 " + shortName(fu));
                            }
                        }
                    });
                }
            });
        }
    }

    private String onlineTranslate(String text, String src, String tl, String[] used) {
        StringBuilder all = new StringBuilder();
        int pos = 0;
        int guard = 0;
        while (pos < text.length() && !cancel && guard++ < 400) {
            int end = cutPoint(text, pos);
            String part = text.substring(pos, end);
            pos = end;
            String r = Endpoints.translate(part, src, tl, used);
            // 宁可整条报失败，也不要把半截结果拼给用户；否则就是“缺字/缺词”。
            if (r == null) return null;
            all.append(r);
            // 分段点原来是换行/空格时，补回分隔，避免两段粘成一个词。
            if (end < text.length()) {
                char edge = text.charAt(end - 1);
                if (edge == '\n' && !r.endsWith("\n")) all.append('\n');
                else if ((edge == ' ' || edge == '\t') && !r.endsWith(" ")
                        && !r.endsWith("\n")) all.append(' ');
            }
        }
        return all.toString();
    }

    /** 按 UTF-8 字节预算切段，优先句末/换行；避免把多字节汉字和单词切断。 */
    private int cutPoint(String text, int pos) {
        int maxBytes = 420;
        int end = pos;
        int bytes = 0;
        while (end < text.length()) {
            int cp = text.codePointAt(end);
            int n = cp <= 0x7f ? 1 : cp <= 0x7ff ? 2 : cp <= 0xffff ? 3 : 4;
            if (bytes + n > maxBytes) break;
            bytes += n;
            end += Character.charCount(cp);
        }
        if (end >= text.length()) return text.length();
        int floor = Math.max(pos + 40, end - 180);
        for (int i = end; i > floor; i--) {
            char ch = text.charAt(i - 1);
            if (ch == '\n' || ch == '。' || ch == '！' || ch == '？'
                    || ch == '.' || ch == '!' || ch == '?' || ch == '；' || ch == ';') {
                return i;
            }
        }
        for (int i = end; i > floor; i--) {
            char ch = text.charAt(i - 1);
            if (ch == ' ' || ch == '\t' || ch == '，' || ch == ',') return i;
        }
        return end;
    }

    private String shortName(String url) {
        if (url == null) return "本地模型";
        if ("local".equals(url)) return "本地模型";
        return url.replace("https://", "");
    }

    // ---------- TXT ----------

    private void voiceInput() {
        try {
            Intent i = new Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            i.putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            i.putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, "说一句要翻译的话");
            startActivityForResult(i, REQ_VOICE);
        } catch (Throwable t) {
            toast("这台设备没有语音识别入口");
        }
    }

    private void importTxt() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{
                "text/plain", "application/x-subrip", "text/vtt", "application/octet-stream"});
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        startActivityForResult(i, REQ_TXT);
    }

    private void batchTxt() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.setType("text/plain");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        startActivityForResult(i, REQ_BATCH);
    }

    private void startScreenTranslate() {
        // 屏幕/区域翻译统一输出中文，不再跟着目标语言列表走，避免选到无引擎的小语种后空转。
        String code = "zh-CN";
        Store.setScreenTarget(this, code);
        if (!android.provider.Settings.canDrawOverlays(this)) {
            toast("先授予悬浮窗权限，才能在其他应用/视频上显示译文");
            try {
                Intent i = new Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION);
                i.setData(Uri.parse("package:" + getPackageName()));
                startActivityForResult(i, REQ_OVERLAY);
            } catch (Throwable t) {
                toast("请到系统设置里授予本应用“显示在其他应用上层”");
            }
            return;
        }
        if (!ShotAccessibilityService.ready()) {
            toast("截图翻译需要在无障碍里开启本应用的截屏服务");
            try {
                startActivity(new Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS));
            } catch (Throwable ignored) {}
        }
        startScreenService(null);
    }

    private void requestProjection() {
        try {
            android.media.projection.MediaProjectionManager mpm =
                    (android.media.projection.MediaProjectionManager)
                            getSystemService(MEDIA_PROJECTION_SERVICE);
            if (mpm == null) { toast("这台设备不支持屏幕捕获"); return; }
            startActivityForResult(mpm.createScreenCaptureIntent(), REQ_SCREEN);
        } catch (Throwable t) {
            toast("打开屏幕捕获失败：" + t.getClass().getSimpleName());
        }
    }

    private void startScreenService(Intent data) {
        try {
            Intent i = new Intent(this, ScreenTranslateService.class);
            i.setAction(ScreenTranslateService.ACTION_START);
            if (data != null) i.putExtra("data", data);
            i.putExtra("target", Store.screenTarget(this));
            if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(i);
            else startService(i);
            statusView.setText("截图翻译已开启：悬浮窗里点全屏或区域翻译，临时截图后翻译成中文");
        } catch (Throwable t) {
            toast("启动屏幕翻译失败：" + t.getClass().getSimpleName());
        }
    }

    private void stopScreenTranslate() {
        try {
            stopService(new Intent(this, ScreenTranslateService.class));
            statusView.setText("屏幕翻译已停止");
            toast("屏幕翻译已停止");
        } catch (Throwable t) {
            toast("停止失败：" + t.getClass().getSimpleName());
        }
    }

    private void pickImage() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.setType("image/*");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(i, REQ_IMAGE);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_OVERLAY) {
            if (android.provider.Settings.canDrawOverlays(this)) requestProjection();
            else toast("没有悬浮窗权限，无法显示屏幕译文");
            return;
        }
        if (req == REQ_SCREEN) {
            if (res == RESULT_OK && data != null) startScreenService(data);
            else toast("没有授予屏幕捕获权限");
            return;
        }
        if (res != RESULT_OK || data == null) return;
        if (req == REQ_BATCH) {
            List<Uri> uris = new ArrayList<>();
            if (data.getClipData() != null) {
                for (int i = 0; i < data.getClipData().getItemCount(); i++) {
                    uris.add(data.getClipData().getItemAt(i).getUri());
                }
            } else if (data.getData() != null) {
                uris.add(data.getData());
            }
            if (!uris.isEmpty()) {
                if (uris.size() > 1 || TxtIo.size(this, uris.get(0)) > 4L * 1024 * 1024) {
                    startJobs(uris, null);
                } else {
                    batchTranslate(uris);
                }
            }
            return;
        }
        if (req == REQ_GLOSSARY_IMPORT) {
            String txt = TxtIo.read(this, data.getData());
            if (txt != null && glossaryEditor != null) {
                glossaryEditor.setText(txt);
                toast("已导入 " + txt.split("\n").length + " 行，点保存生效");
            } else {
                toast("这个文件读不出来");
            }
            return;
        }
        if (req == REQ_GLOSSARY_EXPORT) {
            try {
                java.io.OutputStream os = getContentResolver().openOutputStream(data.getData());
                String txt = glossaryEditor == null ? "" : glossaryEditor.getText().toString();
                os.write(txt.getBytes("UTF-8"));
                os.close();
                toast("术语表已导出");
            } catch (Throwable t) {
                toast("导出失败：" + t.getClass().getSimpleName());
            }
            return;
        }
        if (req == REQ_IMAGE) {
            if (data.getData() != null) ocr(data.getData());
            return;
        }
        if (data.getData() == null) return;
        if (req == REQ_SAVE) {
            try {
                java.io.OutputStream os = getContentResolver().openOutputStream(data.getData());
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < results.size(); i++) {
                    if (i > 0) sb.append("\n\n");
                    sb.append(results.get(i));
                }
                os.write(sb.toString().getBytes("UTF-8"));
                os.close();
                toast("已保存");
            } catch (Throwable t) {
                toast("保存失败：" + t.getClass().getSimpleName());
            }
            return;
        }
        if (req == REQ_VOICE) {
            try {
                ArrayList<String> r = data.getStringArrayListExtra(
                        android.speech.RecognizerIntent.EXTRA_RESULTS);
                if (r != null && r.size() > 0) input.setText(r.get(0));
            } catch (Throwable ignored) {
            }
            return;
        }
        if (req == REQ_TXT) {
            Uri u = data.getData();
            long sz = TxtIo.size(this, u);
            if (sz > 4L * 1024 * 1024) {
                startJobs(java.util.Collections.singletonList(u), null);
                return;
            }
            String text = TxtIo.read(this, u);
            if (text == null) { toast("这个 TXT 读不出来"); return; }
            importedPath = TxtIo.path(this, u);
            importedName = TxtIo.name(this, u);
            importedExt = importedName.toLowerCase(Locale.ROOT).endsWith(".txt") ? ".txt"
                    : Subtitles.ext(importedName);
            subtitle = Subtitles.supported(importedName)
                    ? Subtitles.parse(text, importedName) : null;
            input.setText(text);
            statusView.setText("已导入 " + importedName
                    + (subtitle != null ? "（字幕模式，保留时间轴）" : "")
                    + (importedPath == null ? "（拿不到原路径，导出会落到公共目录）" : "，翻译后可写回同目录"));
        }
    }

    private static final int REQ_ISLAND_AUTH = 9101;
    private java.util.List<Uri> pendingUris;

    private void requestIslandAuth(java.util.List<Uri> then) {
        pendingUris = then;
        try {
            Intent i = new Intent("com.clearblue.dynamicisland.AUTHORIZE");
            i.setPackage("com.clearblue.dynamicisland");
            i.putExtra("pkg", getPackageName());
            i.putExtra("pages", "task");
            startActivityForResult(i, REQ_ISLAND_AUTH);
        } catch (Throwable t) {
            toast("没有安装灵动岛，任务只能在翻译插件里看");
            if (then != null) startJobsNow(then, null);
        }
    }

    private void startJobs(java.util.List<Uri> uris, String extHint) {
        if (targets.isEmpty()) { toast("先选至少一个目标语言"); return; }
        String token = getSharedPreferences("island", MODE_PRIVATE).getString("token", "");
        if (token == null || token.length() == 0) {
            requestIslandAuth(uris);
            return;
        }
        startJobsNow(uris, extHint);
    }

    private void startJobsNow(java.util.List<Uri> uris, String extHint) {
        if (targets.isEmpty()) { toast("先选至少一个目标语言"); return; }
        if (android.os.Build.VERSION.SDK_INT >= 33
                && checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 7002);
        }
        String code = targets.iterator().next();
        String src = "auto".equals(source) ? "auto" : source;
        if (!online) { toast("大文件任务需要联网通道；本地模型一次只适合短文本"); return; }
        Jobs.Job first = null;
        for (Uri u : uris) {
            String name = TxtIo.name(this, u);
            Jobs.Job j = Jobs.start(this, u, name, code, src);
            if (first == null) first = j;
        }
        statusView.setText("已加入任务：" + uris.size() + " 个文件，可在「任务」里查看");
        if (first != null) showJobProgress(first);
    }

    private void showJobProgress(final Jobs.Job job) {
        if (isFinishing() || isDestroyed()) return;
        LinearLayout box = Sheet.body(this, p);
        box.addView(Sheet.title(this, p, job.name));
        final TextView state = tv("准备中…", 13, TEXT, false);
        box.addView(state);
        final android.widget.ProgressBar bar = new android.widget.ProgressBar(this,
                null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(18));
        blp.topMargin = dp(8);
        box.addView(bar, blp);
        final android.app.Dialog[] holder = new android.app.Dialog[1];
        LinearLayout hide = Sheet.action(this, p, "隐藏", false);
        hide.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                progressHidden = true;
                if (holder[0] != null) holder[0].dismiss();
            }
        });
        LinearLayout cancel = Sheet.action(this, p, "取消任务", true);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                job.cancel = true;
                if (holder[0] != null) holder[0].dismiss();
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        lp.topMargin = dp(8);
        box.addView(hide, lp);
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
        lp2.topMargin = dp(8);
        box.addView(cancel, lp2);
        holder[0] = Sheet.show(this, p, box);
        progressDialog = holder[0];
        progressHidden = false;
        final Runnable tick = new Runnable() {
            @Override public void run() {
                Jobs.Job now = Jobs.find(job.id);
                if (now == null || holder[0] == null || !holder[0].isShowing()) return;
                bar.setProgress(now.pct());
                state.setText(now.status + " · " + now.pct() + "%"
                        + (now.eta() >= 0 ? " · 预计 " + formatEta(now.eta()) : " · 估算中"));
                if (!"完成".equals(now.status) && !"已取消".equals(now.status)
                        && !now.status.startsWith("失败") && !now.status.contains("中断")) {
                    ui.postDelayed(this, 1000);
                } else {
                    statusView.setText(now.status + "：" + (now.output == null ? "" : now.output));
                }
            }
        };
        ui.postDelayed(tick, 1000);
    }

    private String formatEta(long ms) {
        long sec = Math.max(0, ms / 1000);
        if (sec < 60) return sec + " 秒";
        if (sec < 3600) return (sec / 60) + " 分 " + (sec % 60) + " 秒";
        return (sec / 3600) + " 小时 " + ((sec % 3600) / 60) + " 分";
    }

    private void showTasks() {
        final List<Jobs.Job> jobs = Jobs.all();
        if (jobs.isEmpty()) { toast("现在没有后台任务"); return; }
        String[] items = new String[jobs.size()];
        for (int i = 0; i < jobs.size(); i++) {
            Jobs.Job j = jobs.get(i);
            items[i] = j.name + "\n" + j.status + " · " + j.pct() + "%"
                    + (j.eta() >= 0 ? " · 预计 " + formatEta(j.eta()) : "");
        }
        sheetList("后台任务（点一条看进度）", items, null, new java.util.function.IntConsumer() {
            @Override public void accept(int which) { showJobProgress(jobs.get(which)); }
        }, new String[]{"取消全部"}, new Runnable[]{new Runnable() {
            @Override public void run() {
                for (Jobs.Job j : jobs) j.cancel = true;
                Jobs.push();
            }
        }});
    }

    private void showHistory() {
        List<org.json.JSONObject> list = Store.history(this);
        if (list.isEmpty()) { toast("还没有历史记录"); return; }
        String[] items = new String[list.size()];
        for (int i = 0; i < list.size(); i++) {
            org.json.JSONObject o = list.get(i);
            String a = o.optString("a");
            if (a.length() > 42) a = a.substring(0, 42) + "…";
            items[i] = Langs.byCode(o.optString("s")).zh + " → "
                    + Langs.byCode(o.optString("d")).zh + "\n" + a;
        }
        sheetList("翻译历史（点一条放回输入框）", items, null, new java.util.function.IntConsumer() {
            @Override public void accept(int which) {
                input.setText(list.get(which).optString("a"));
                source = list.get(which).optString("s");
                srcLabel.setText(Langs.byCode(source).zh);
            }
        }, null, null);
    }

    /** 术语表弹窗里正在编辑的输入框，供导入/导出回填。 */
    private EditText glossaryEditor;

    private void showGlossary() {
        final android.app.Dialog[] hold = new android.app.Dialog[1];
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, "术语表 / 固定译法"));
        body.addView(Sheet.note(this, p, "翻译完成后按这里的规则替换；人名、地名、圈内术语用它固定。"));
        EditText ed = new TrEditText(this);
        ed.setTextColor(TEXT);
        ed.setHintTextColor(p.textSub);
        ed.setHint("一行一条，格式：原词=固定译法");
        ed.setText(Store.glossaryRaw(this));
        ed.setMinLines(8);
        ed.setGravity(Gravity.TOP);
        ed.setBackground(round(CARD2, 12));
        ed.setPadding(dp(10), dp(10), dp(10), dp(10));
        body.addView(ed);
        glossaryEditor = ed;
        LinearLayout ioIn = Sheet.row(this, p, "从文件导入术语", null, p.primary);
        ioIn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                i.setType("text/plain");
                i.addCategory(Intent.CATEGORY_OPENABLE);
                startActivityForResult(i, REQ_GLOSSARY_IMPORT);
            }
        });
        body.addView(ioIn);
        LinearLayout ioOut = Sheet.row(this, p, "导出术语到文件", null, p.primary);
        ioOut.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                i.setType("text/plain");
                i.putExtra(Intent.EXTRA_TITLE, "fgh-glossary.txt");
                startActivityForResult(i, REQ_GLOSSARY_EXPORT);
            }
        });
        body.addView(ioOut);
        LinearLayout save = Sheet.action(this, p, "保存", true);
        save.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Store.setGlossary(MainActivity.this, ed.getText().toString());
                toast("术语表已保存");
                if (hold[0] != null) hold[0].dismiss();
            }
        });
        LinearLayout cancel = Sheet.action(this, p, "取消", false);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (hold[0] != null) hold[0].dismiss(); }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
        lp.topMargin = dp(10);
        body.addView(save, lp);
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        lp2.topMargin = dp(8);
        body.addView(cancel, lp2);
        hold[0] = Sheet.show(this, p, body);
    }

    private void showChannels() {
        final String[] items = new String[Endpoints.pool().size()];
        for (int i = 0; i < items.length; i++) {
            Endpoints.Ep e = Endpoints.pool().get(i);
            String state = e.dead ? "不可用" : (e.cost == Long.MAX_VALUE ? "未测速" : (e.cost + "ms"));
            items[i] = e.label() + "  ·  " + state;
        }
        sheetList("联网通道（可用 " + Endpoints.usable() + " 条）", items, null, null,
                new String[]{"添加自定义", "重新测速"}, new Runnable[]{new Runnable() {
                    @Override public void run() { addCustomChannel(); }
                }, new Runnable() {
                    @Override public void run() {
                        engineView.setText("正在重新测速…");
                        Endpoints.forceRank();
                        ui.postDelayed(new Runnable() {
                            @Override public void run() {
                                engineView.setText("在线通道 " + Endpoints.usable()
                                        + "/" + Endpoints.pool().size() + " 可用 · 最快 " + fastest());
                            }
                        }, 25000);
                    }
                }});
    }

    private void addCustomChannel() {
        final android.app.Dialog[] hold = new android.app.Dialog[1];
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, "添加自定义通道"));
        body.addView(Sheet.note(this, p, "前缀 l=LibreTranslate，v=Lingva，g=Google 风格，m=MyMemory；只接受 HTTPS。"));
        final EditText ed = new TrEditText(this);
        ed.setHint("l|https://你的LibreTranslate地址");
        ed.setTextColor(TEXT);
        ed.setHintTextColor(p.textSub);
        ed.setSingleLine(true);
        ed.setBackground(round(CARD2, 12));
        ed.setPadding(dp(10), dp(9), dp(10), dp(9));
        body.addView(ed);
        LinearLayout add = Sheet.action(this, p, "添加", true);
        add.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String raw = ed.getText().toString().trim();
                int i = raw.indexOf('|');
                if (i <= 0) { toast("格式应为 类型|地址"); return; }
                String k = raw.substring(0, i).trim();
                String u = raw.substring(i + 1).trim();
                if (!(k.equals("l") || k.equals("v") || k.equals("g") || k.equals("m"))
                        || !u.startsWith("https://")) {
                    toast("类型或地址不符合要求");
                    return;
                }
                Endpoints.addCustom(k, u);
                toast("已加入通道池，下次测速生效");
                if (hold[0] != null) hold[0].dismiss();
            }
        });
        LinearLayout cancel = Sheet.action(this, p, "取消", false);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (hold[0] != null) hold[0].dismiss(); }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
        lp.topMargin = dp(10);
        body.addView(add, lp);
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        lp2.topMargin = dp(8);
        body.addView(cancel, lp2);
        hold[0] = Sheet.show(this, p, body);
    }

    private void downloadLocal() {
        final String src = "auto".equals(source) ? "en-US" : source;
        final List<String> ts = new ArrayList<>(targets);
        if (ts.isEmpty()) { toast("先选目标语言"); return; }
        statusView.setText("正在下载离线模型…");
        new Thread(new Runnable() {
            @Override public void run() {
                int ok = 0;
                for (String c : ts) {
                    if (LocalEngine.supports(c) && LocalEngine.download(MainActivity.this, src, c)) {
                        Store.markModel(MainActivity.this, src + ">" + c);
                        ok++;
                    }
                }
                final int n = ok;
                ui.post(new Runnable() {
                    @Override public void run() {
                        statusView.setText(n > 0
                                ? "离线模型已就绪：" + n + " 个语言对，可断网使用"
                                : "没有可下载的模型；方言、文言文目前只有联网翻译");
                    }
                });
            }
        }).start();
    }

    private String translatePlain(String text, String src, String code, String[] used) {
        if (text == null || text.trim().length() == 0) return text;
        if ("auto".equals(src) && Detect.mixed(text)) {
            StringBuilder sb = new StringBuilder();
            for (String line : text.split("\n", -1)) {
                if (line.trim().length() == 0) { sb.append(line).append('\n'); continue; }
                String sl = Detect.guess(line);
                String r = translatePlain(line, sl, code, used);
                if (r == null) return null;
                sb.append(r).append('\n');
            }
            return sb.toString();
        }
        String out = Store.tmGet(MainActivity.this, src, code, text);
        if (!Store.validTranslation(out)) out = null;
        if (out != null) { if (used != null) used[0] = "本机记忆"; return out; }
        if (online && !localWhenOnline) {
            out = onlineTranslate(text, src, code, used);
        }
        if (out == null && !cancel) {
            out = LocalEngine.translate(MainActivity.this, text, src, code);
            if (out != null && used != null) used[0] = "local";
        }
        if (!Store.validTranslation(out)) return null;
        Store.tmPut(MainActivity.this, src, code, text, out);
        return out;
    }

    private String translateSubtitle(String src, String code, String[] used) {
        String[] arr = new String[subtitle.size()];
        for (int i = 0; i < arr.length && !cancel; i++) {
            String t = subtitle.cueText(i);
            if (t == null || t.trim().length() == 0) continue;
            arr[i] = translatePlain(t, src, code, used);
            if (arr[i] == null) return null;
        }
        return subtitle.render(arr);
    }

    private void batchTranslate(final List<Uri> uris) {
        if (targets.isEmpty()) { toast("先选目标语言"); return; }
        final String code = targets.iterator().next();
        final String src = "auto".equals(source) ? "auto" : source;
        statusView.setText("批量翻译中：0/" + uris.size());
        cancel = false;
        cancelBtn.setVisibility(View.VISIBLE);
        pool.execute(new Runnable() {
            @Override public void run() {
                int ok = 0;
                for (int i = 0; i < uris.size(); i++) {
                    if (cancel) break;
                    Uri u = uris.get(i);
                    final int idx = i + 1;
                    String text = TxtIo.read(MainActivity.this, u);
                    if (text == null) continue;
                    String out = translatePlain(text, src, code, null);
                    if (out == null) continue;
                    String name = TxtIo.name(MainActivity.this, u);
                    String path = TxtIo.path(MainActivity.this, u);
                    String ext = name.toLowerCase(Locale.ROOT).endsWith(".txt") ? ".txt" : Subtitles.ext(name);
                    String base = name;
                    if (base.toLowerCase(Locale.ROOT).endsWith(ext)) base = base.substring(0, base.length() - ext.length());
                    java.io.File f = TxtIo.saveExt(MainActivity.this, path,
                            base + "_翻译结果_" + code + ext, out);
                    if (f != null) ok++;
                    final int done = idx;
                    ui.post(new Runnable() {
                        @Override public void run() { statusView.setText("批量翻译中：" + done + "/" + uris.size()); }
                    });
                }
                final int n = ok;
                ui.post(new Runnable() {
                    @Override public void run() {
                        cancelBtn.setVisibility(View.GONE);
                        statusView.setText("批量完成：写出 " + n + "/" + uris.size()
                                + " 个文件，失败或跳过的没写");
                    }
                });
            }
        });
    }

    private void ocr(final Uri uri) {
        try {
            java.io.InputStream in = getContentResolver().openInputStream(uri);
            android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            android.graphics.BitmapFactory.decodeStream(in, null, o);
            in.close();
            int sample = 1;
            while (o.outWidth / sample > 2000 || o.outHeight / sample > 2000) sample *= 2;
            in = getContentResolver().openInputStream(uri);
            android.graphics.BitmapFactory.Options o2 = new android.graphics.BitmapFactory.Options();
            o2.inSampleSize = sample;
            final android.graphics.Bitmap bm = android.graphics.BitmapFactory.decodeStream(in, null, o2);
            in.close();
            if (bm == null) { toast("这张图片解不开"); return; }
            statusView.setText("正在识别图片文字…");
            com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions opts =
                    new com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions.Builder().build();
            com.google.mlkit.vision.text.TextRecognizer rec =
                    com.google.mlkit.vision.text.TextRecognition.getClient(opts);
            rec.process(com.google.mlkit.vision.common.InputImage.fromBitmap(bm, 0))
                    .addOnSuccessListener(new com.google.android.gms.tasks.OnSuccessListener<com.google.mlkit.vision.text.Text>() {
                        @Override public void onSuccess(com.google.mlkit.vision.text.Text text) {
                            String t = text.getText();
                            if (t == null || t.trim().length() == 0) {
                                statusView.setText("图片里没认到文字");
                            } else {
                                input.setText(t);
                                importedPath = null;
                                subtitle = null;
                                importedExt = ".txt";
                                statusView.setText("已从图片取字 " + t.length() + " 字，可直接翻译");
                            }
                        }
                    })
                    .addOnFailureListener(new com.google.android.gms.tasks.OnFailureListener() {
                        @Override public void onFailure(Exception e) {
                            statusView.setText("识别失败：" + e.getClass().getSimpleName());
                        }
                    });
        } catch (Throwable t) {
            toast("图片取字失败：" + t.getClass().getSimpleName());
        }
    }

    private void compareAll() {
        if (outputs.isEmpty()) { toast("先翻译再对比"); return; }
        final android.app.Dialog[] hold = new android.app.Dialog[1];
        LinearLayout box = Sheet.body(this, p);
        box.addView(Sheet.title(this, p, "多语言对比"));
        HorizontalScrollView hs = new HorizontalScrollView(this);
        LinearLayout cols = row();
        cols.setGravity(Gravity.TOP);
        for (String code : targets) {
            String t = outputs.get(code);
            if (t == null) continue;
            LinearLayout one = col();
            one.setBackground(round(CARD2, 14));
            one.setPadding(dp(12), dp(10), dp(12), dp(10));
            one.addView(tv(Langs.byCode(code).zh, 14, PRIMARY, true));
            TextView body = tv(t, 12.5f, TEXT, false);
            body.setTextIsSelectable(true);
            one.addView(body);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(250),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = dp(10);
            cols.addView(one, lp);
        }
        hs.addView(cols);
        box.addView(hs, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(390)));
        LinearLayout close = Sheet.action(this, p, "关闭", false);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (hold[0] != null) hold[0].dismiss(); }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        lp.topMargin = dp(10);
        box.addView(close, lp);
        hold[0] = Sheet.show(this, p, box);
    }

    private String allText() {
        StringBuilder sb = new StringBuilder();
        for (String code : targets) {
            String t = outputs.get(code);
            if (t == null) continue;
            if (sb.length() > 0) sb.append("\n\n");
            sb.append("【").append(Langs.byCode(code).zh).append("】\n").append(t);
        }
        return sb.toString();
    }

    private void copyAll() {
        if (outputs.isEmpty()) { toast("先翻译再复制"); return; }
        android.content.ClipboardManager cm = (android.content.ClipboardManager)
                getSystemService(CLIPBOARD_SERVICE);
        cm.setPrimaryClip(android.content.ClipData.newPlainText("翻译结果", allText()));
        toast("全部结果已复制");
    }

    private void shareAll() {
        if (outputs.isEmpty()) { toast("先翻译再分享"); return; }
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_TEXT, allText());
        startActivity(Intent.createChooser(i, "分享翻译结果"));
    }

    private void addTool(LinearLayout row, String label, View.OnClickListener l) {
        boolean hot = "任务".equals(label) || "岛授权".equals(label);
        TextView t = tv(label + "  ›", 12.5f, hot ? 0xFFFFFFFF : 0xFFEAFBF3, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(4), 0, dp(4), 0);
        GradientDrawable g = round(hot ? 0xFF1B6B58 : 0xFF17352F, 14);
        g.setStroke(dp(1), hot ? 0xFF6FE8C8 : 0xFF2E5A52);
        android.content.res.ColorStateList ripple = android.content.res.ColorStateList.valueOf(0x33FFFFFF);
        t.setBackground(new android.graphics.drawable.RippleDrawable(ripple, g, null));
        t.setElevation(dp(2));
        t.setOnClickListener(l);
        t.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, android.view.MotionEvent e) {
                if (e.getAction() == android.view.MotionEvent.ACTION_DOWN) {
                    v.animate().scaleX(0.95f).scaleY(0.95f).setDuration(80).start();
                } else if (e.getAction() == android.view.MotionEvent.ACTION_UP
                        || e.getAction() == android.view.MotionEvent.ACTION_CANCEL) {
                    v.animate().scaleX(1f).scaleY(1f).setDuration(130).start();
                }
                return false;
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(40), 1f);
        lp.rightMargin = dp(6);
        row.addView(t, lp);
    }

    private void showMemory() {
        sheetInfo("翻译记忆", "本机已记住 " + Store.memoryCount(this) + " 条译文。\n\n"
                + "相同句子、相同语言对再次翻译会直接命中记忆，不再请求通道。\n"
                + "清空只删本地记忆，不影响术语表和历史记录。",
                "清空记忆", new Runnable() {
                    @Override public void run() {
                        Store.clearMemory(MainActivity.this);
                        toast("翻译记忆已清空");
                    }
                }, "关闭");
    }

    private void showPermissions() {
        String[] items = {
                "存储权限（读写 TXT、保存翻译结果）",
                "通知权限（后台任务进度通知）",
                "忽略电池优化（划掉界面后任务继续跑）",
                "灵动岛任务页授权"
        };
        sheetList("需要什么授权", items, null, new java.util.function.IntConsumer() {
            @Override public void accept(int which) {
                if (which == 0) askStorage();
                else if (which == 1) askNotification();
                else if (which == 2) askBattery();
                else if (which == 3) requestIslandAuth(null);
            }
        }, null, null);
    }

    private void askStorage() {
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            try {
                Intent i = new Intent(android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
                i.setData(Uri.parse("package:" + getPackageName()));
                startActivity(i);
            } catch (Throwable t) {
                toast("请到系统设置里给本应用“所有文件访问权限”");
            }
        } else {
            requestPermissions(new String[]{
                    android.Manifest.permission.READ_EXTERNAL_STORAGE,
                    android.Manifest.permission.WRITE_EXTERNAL_STORAGE}, 7001);
        }
    }

    private void askNotification() {
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 7002);
        } else {
            toast("当前系统不需要单独申请通知权限");
        }
    }

    private void askBattery() {
        try {
            Intent i = new Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
            i.setData(Uri.parse("package:" + getPackageName()));
            startActivity(i);
        } catch (Throwable t) {
            toast("请到系统设置 → 电池 → 应用电池优化里允许后台运行");
        }
    }

    private void showModels() {
        List<String> ms = Store.models(this);
        if (ms.isEmpty()) { toast("还没有下载过离线语言对"); return; }
        sheetList("已下载的离线语言对", ms.toArray(new String[0]), null, null, null, null);
        statusView.setText("ML Kit 不提供模型大小和删除接口；要腾空间请在系统设置里清空本应用数据。");
    }

    private void export() {
        if (outputs.isEmpty()) {
            toast("先翻译再导出");
            return;
        }
        if (importedPath != null) {
            int n = 0;
            String where = null;
            int total = 0;
            for (String c : targets) if (outputs.containsKey(c)) total++;
            for (String code : targets) {
                String text = outputs.get(code);
                if (text == null) continue;
                String base = TxtIo.name(this, android.net.Uri.parse("file://" + importedPath));
                if (base.toLowerCase(Locale.ROOT).endsWith(".txt")) base = base.substring(0, base.length() - 4);
                String suffix = total == 1 ? "_翻译结果" : "_翻译结果_" + code;
                String file = base + suffix + importedExt;
                java.io.File out = TxtIo.saveExt(this, importedPath, file, text);
                if (out != null) { n++; where = out.getParent(); }
            }
            if (n > 0) toast("已写出 " + n + " 个文件到 " + where);
            else toast("写不进去：原目录和公共目录都不可写");
            return;
        }
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_TITLE, "翻译结果.txt");
        startActivityForResult(i, REQ_SAVE);
    }

    // ---------- 小工具 ----------

    private int dp(float v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    private TextView tv(String s, float sp, int color, boolean bold) {
        TextView t = new TrTextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    private LinearLayout col() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout row() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    private LinearLayout card() {
        LinearLayout c = col();
        c.setBackground(round(CARD, 18));
        c.setPadding(dp(14), dp(12), dp(14), dp(12));
        return c;
    }

    private GradientDrawable round(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        return g;
    }

    private View space(int h) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(h)));
        return v;
    }

    private View spaceH(int w) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(w), 1));
        return v;
    }

    private View divider() {
        View v = new View(this);
        v.setBackgroundColor(LINE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(1)));
        lp.topMargin = dp(9);
        lp.bottomMargin = dp(9);
        v.setLayoutParams(lp);
        return v;
    }

    private TextView section(String s) {
        TextView t = tv(s, 13, PRIMARY, true);
        t.setPadding(0, 0, 0, dp(6));
        return t;
    }

    private View langRow(String label, TextView value, View.OnClickListener click) {
        LinearLayout r = row();
        r.setPadding(0, dp(8), 0, dp(8));
        r.addView(tv(label, 12, SUB, false), new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        value.setGravity(Gravity.RIGHT);
        r.addView(value);
        TextView arrow = tv(" ›", 16, SUB, false);
        r.addView(arrow);
        r.setOnClickListener(click);
        return r;
    }

    private View footRow(String label, TextView value) {
        return footRow(label, value, null);
    }

    private View footRow(String label, TextView value, TextView action) {
        LinearLayout r = row();
        r.setPadding(0, dp(9), 0, dp(9));
        r.addView(tv(label, 13, TEXT, true), new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        value.setGravity(Gravity.RIGHT);
        r.addView(value);
        if (action != null) {
            action.setPadding(dp(10), dp(2), 0, dp(2));
            r.addView(action);
        }
        return r;
    }

    private TextView primaryButton(String s, View.OnClickListener l) {
        TextView b = tv(s, 14, 0xFF07201C, true);
        b.setGravity(Gravity.CENTER);
        b.setBackground(round(PRIMARY, 14));
        b.setOnClickListener(l);
        return b;
    }

    private TextView ghostButton(String s, View.OnClickListener l) {
        TextView b = tv(s, 14, TEXT, true);
        b.setGravity(Gravity.CENTER);
        b.setBackground(round(CARD2, 14));
        b.setOnClickListener(l);
        return b;
    }

    private TextView pill(String s, boolean on) {
        TextView p = tv(s, 12, on ? 0xFF07201C : SUB, true);
        p.setGravity(Gravity.CENTER);
        p.setPadding(dp(12), dp(7), dp(12), dp(7));
        p.setBackground(round(on ? PRIMARY : CARD2, 14));
        return p;
    }

    private void sheetInfo(String title, String message, String positive, final Runnable onPositive,
                           String negative) {
        final android.app.Dialog[] hold = new android.app.Dialog[1];
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, title));
        body.addView(Sheet.note(this, p, message));
        if (positive != null) {
            LinearLayout yes = Sheet.action(this, p, positive, true);
            yes.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (hold[0] != null) hold[0].dismiss();
                    if (onPositive != null) onPositive.run();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
            lp.topMargin = dp(10);
            body.addView(yes, lp);
        }
        LinearLayout no = Sheet.action(this, p, negative == null ? "关闭" : negative, false);
        no.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (hold[0] != null) hold[0].dismiss(); }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        lp.topMargin = dp(8);
        body.addView(no, lp);
        hold[0] = Sheet.show(this, p, body);
    }

    private void sheetList(String title, String[] items, final int[] clickResult,
                           final java.util.function.IntConsumer onClick,
                           String[] extraLabels, final Runnable[] extras) {
        final android.app.Dialog[] hold = new android.app.Dialog[1];
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, title));
        ListView list = new ListView(this);
        list.setDividerHeight(0);
        list.setAdapter(new ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, items) {
            @Override public View getView(int pos, View cv, ViewGroup parent) {
                TextView v = (TextView) super.getView(pos, cv, parent);
                v.setTextColor(TEXT);
                v.setTextSize(13.5f);
                v.setPadding(dp(8), dp(10), dp(8), dp(10));
                v.setSingleLine(false);
                return v;
            }
        });
        body.addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(360)));
        list.setOnItemClickListener(new android.widget.AdapterView.OnItemClickListener() {
            @Override public void onItemClick(android.widget.AdapterView<?> parent, View v, int pos, long id) {
                if (clickResult != null) clickResult[0] = pos;
                if (hold[0] != null) hold[0].dismiss();
                if (onClick != null) onClick.accept(pos);
            }
        });
        if (extraLabels != null) {
            for (int i = 0; i < extraLabels.length; i++) {
                final Runnable r = extras != null && i < extras.length ? extras[i] : null;
                LinearLayout row = Sheet.action(this, p, extraLabels[i], false);
                row.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        if (hold[0] != null) hold[0].dismiss();
                        if (r != null) r.run();
                    }
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
                lp.topMargin = dp(8);
                body.addView(row, lp);
            }
        }
        LinearLayout close = Sheet.action(this, p, "关闭", false);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (hold[0] != null) hold[0].dismiss(); }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        lp.topMargin = dp(8);
        body.addView(close, lp);
        hold[0] = Sheet.show(this, p, body);
    }

    @Override
    protected void onResume() {
                super.onResume();
        if (((android.view.ViewGroup) findViewById(android.R.id.content)).getChildCount() == 0) return;
        if (!progressHidden) {
            for (Jobs.Job j : Jobs.all()) {
                if ("翻译中".equals(j.status) || "准备中".equals(j.status)
                        || "上次任务已中断".equals(j.status)) {
                    if (progressDialog == null || !progressDialog.isShowing()) showJobProgress(j);
                    break;
                }
            }
        }
    }

    @Override
    protected void onDestroy() {
        try { pool.shutdownNow(); } catch (Throwable ignored) {}
        super.onDestroy();
    }

    private void hideKeyboard() {
        try {
            InputMethodManager im = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            im.hideSoftInputFromWindow(input.getWindowToken(), 0);
        } catch (Throwable ignored) {
        }
    }

    private void toast(String s) {
        Tr.toast(this, s, Toast.LENGTH_SHORT).show();
    }
}
