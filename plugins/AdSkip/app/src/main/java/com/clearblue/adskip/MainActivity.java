package com.clearblue.adskip;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.VpnService;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import rikka.shizuku.Shizuku;

/**
 * 开屏广告拦截主界面：
 * 概览 / 拦截 / 防护 / 设置四个底部页签，开关统一用自绘辉光开关。
 */
public class MainActivity extends Activity {
    private Palette p;
    private FrameLayout contentHost;
    private LinearLayout bottomBar;
    private TextView topStatus;

    private GlowSwitch master, sensor, adWindow, fastSkip;
    private TextView status, note, sensorStatus, dnsInfo, versionLine;
    private TextView qVal, hitVal, rateVal, threatVal, savedVal, sessionVal, totalVal;
    private LinearLayout rangeRow, tabRow, listBox, chartHost, permissionList;
    private TextView[] rangeChips = new TextView[0];
    private TextView[] tabChips = new TextView[0];
    private String view = "recent";
    private String searchText = "";
    private String chartMode = "line";
    private String lastChartSig;
    private long lastListAt;
    private boolean syncing;
    private int tab = 0;
    private TrendChart trend;
    private DonutChart donut;

    private static final String[] RANGE_KEYS = {"30m", "1h", "2h", "4h", "8h", "16h", "1d", "2d", "5d", "10d", "15d", "30d", "custom"};
    private static final String[] RANGE_LABELS = {"30分钟", "1小时", "2小时", "4小时", "8小时", "16小时", "1天", "2天", "5天", "10天", "15天", "30天", "自定义"};
    private static final String[] TAB_KEYS = {"recent", "top", "events"};
    private static final String[] TAB_LABELS = {"最近拦截", "拦截最多", "运行日志"};
    private static final String[] NAV_LABELS = {"概览", "拦截", "防护", "设置"};
    private static final String[] NAV_GLYPHS = {"◎", "▤", "◈", "⚙"};

    private final Handler tick = new Handler(Looper.getMainLooper());
    private final Runnable refreshTask = new Runnable() {
        @Override public void run() {
            refresh();
            tick.postDelayed(this, 1000);
        }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        
        SpringStyle.install(this);
if (LocaleHelper.applyIntent(this, getIntent())) { recreate(); return; }
        Prefs.migrate(this);
        p = Palette.of(this);
        getWindow().setStatusBarColor(p.bg);
        getWindow().setNavigationBarColor(p.bg);
        getWindow().getDecorView().setSystemUiVisibility(p.dark ? 0
                : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        setContentView(shell());
        showTab(0);
        try {
            Shizuku.addRequestPermissionResultListener((requestCode, grantResult) ->
                    runOnUiThread(this::refresh));
        } catch (Throwable ignored) {}
        askNotification();
        showOnboarding();
    }

    @Override protected void onResume() {
                super.onResume();
        if (((android.view.ViewGroup) findViewById(android.R.id.content)).getChildCount() == 0) return;
        refresh();
        tick.removeCallbacks(refreshTask);
        tick.post(refreshTask);
    }

    @Override protected void onPause() {
        tick.removeCallbacks(refreshTask);
        super.onPause();
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == AdBlockVpn.REQ_VPN) {
            if (res == RESULT_OK) {
                Prefs.setEnabled(this, true);
                AdBlockVpn.start(this);
                Prefs.setStatus(this, "正在建立本地 VPN…");
            } else {
                Prefs.setEnabled(this, false);
                Prefs.setVpn(this, false);
                Prefs.setStatus(this, "VPN 授权被拒绝，广告拦截不会工作");
                Tr.toast(this, "需要允许 VPN 才能拦截广告", Toast.LENGTH_LONG).show();
            }
            refresh();
        }
    }

    private View shell() {
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(p.bg);

        LinearLayout header = Ui.row(this);
        Ui.pad(header, this, 18, 14, 18, 8);
        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_adskip);
        header.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 38), Ui.dp(this, 38)));
        LinearLayout title = Ui.col(this);
        title.setPadding(Ui.dp(this, 10), 0, 0, 0);
        title.addView(Ui.tv(this, "开屏广告拦截", 21, p.text, true));
        topStatus = Ui.tv(this, "本地 DNS 拦截 · 不经过外部服务器", 11.5f, p.textSub, false);
        title.addView(topStatus);
        header.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView mode = Ui.tv(this, Palette.label(Palette.mode(this)), 10.5f, p.primary, true);
        mode.setGravity(Gravity.CENTER);
        mode.setPadding(Ui.dp(this, 9), Ui.dp(this, 5), Ui.dp(this, 9), Ui.dp(this, 5));
        mode.setBackground(Ui.bg(this, p.surfaceAlt, 9));
        mode.setOnClickListener(v -> showTab(3));
        header.addView(mode);
        root.addView(header);

        contentHost = new FrameLayout(this);
        root.addView(contentHost, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        View divider = new View(this);
        divider.setBackgroundColor(p.divider);
        root.addView(divider, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 1)));
        bottomBar = Ui.row(this);
        bottomBar.setPadding(Ui.dp(this, 8), Ui.dp(this, 5), Ui.dp(this, 8), Ui.dp(this, 8));
        bottomBar.setBackgroundColor(p.surface);
        buildNav();
        root.addView(bottomBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return root;
    }

    private void buildNav() {
        bottomBar.removeAllViews();
        for (int i = 0; i < NAV_LABELS.length; i++) {
            final int idx = i;
            LinearLayout cell = Ui.col(this);
            cell.setGravity(Gravity.CENTER);
            cell.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 3));
            boolean on = idx == tab;
            if (on) cell.setBackground(Ui.bg(this, p.surfaceAlt, 14));
            TextView glyph = Ui.tv(this, NAV_GLYPHS[i], 17, on ? p.primary : p.textSub, on);
            glyph.setGravity(Gravity.CENTER);
            TextView label = Ui.tv(this, NAV_LABELS[i], 11.5f, on ? p.primary : p.textSub, on);
            label.setGravity(Gravity.CENTER);
            cell.addView(glyph); cell.addView(label);
            cell.setOnClickListener(v -> showTab(idx));
            bottomBar.addView(cell, new LinearLayout.LayoutParams(0, Ui.dp(this, 54), 1f));
        }
    }

    private void showTab(int idx) {
        tab = idx;
        master = null; sensor = null; adWindow = null; fastSkip = null;
        trend = null; donut = null; listBox = null; rangeRow = null; tabRow = null;
        contentHost.removeAllViews();
        View page;
        if (idx == 0) page = overview();
        else if (idx == 1) page = logsPage();
        else if (idx == 2) page = protectPage();
        else page = settingsPage();
        contentHost.addView(page, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        page.setAlpha(0f);
        page.setTranslationY(Ui.dp(this, 6));
        page.animate().alpha(1f).translationY(0f).setDuration(160)
                .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
        buildNav();
        refresh();
    }

    private ScrollView scrollPage() {
        ScrollView sv = new ScrollView(this);
        sv.setClipToPadding(false);
        sv.setPadding(0, 0, 0, Ui.dp(this, 8));
        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 16), Ui.dp(this, 4), Ui.dp(this, 16), Ui.dp(this, 20));
        sv.addView(col, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return sv;
    }

    private LinearLayout pageCol(ScrollView sv) {
        return (LinearLayout) sv.getChildAt(0);
    }

    // ---------------------------------------------------------------- 概览

    private View overview() {
        ScrollView sv = scrollPage();
        LinearLayout col = pageCol(sv);
        col.addView(powerCard());
        col.addView(Ui.spacer(this, 10));
        col.addView(chartCard());
        col.addView(Ui.spacer(this, 10));
        col.addView(recentCard());
        return sv;
    }

    private View powerCard() {
        LinearLayout card = card();
        LinearLayout top = Ui.row(this);
        LinearLayout left = Ui.col(this);
        left.addView(Ui.tv(this, "广告拦截", 18, p.text, true));
        TextView sub = Ui.tv(this, "本地 VPN 只接管 DNS；拦截后直接放行应用主页", 11.5f, p.textSub, false);
        sub.setPadding(0, Ui.dp(this, 4), 0, 0);
        left.addView(sub);
        top.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        master = glowSwitch();
        top.addView(master);
        card.addView(top);

        status = Ui.tv(this, "", 15, p.text, true);
        status.setPadding(0, Ui.dp(this, 15), 0, Ui.dp(this, 2));
        card.addView(status);
        note = Ui.tv(this, "", 11.5f, p.textSub, false);
        card.addView(note);

        LinearLayout chips = Ui.row(this);
        chips.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 2));
        TextView vpnChip = miniChip("VPN", "本地");
        TextView ruleChip = miniChip("规则", "读取中");
        TextView appChip = miniChip("应用识别", "待授权");
        chips.addView(vpnChip, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        chips.addView(Ui.hspacer(this, 6));
        chips.addView(ruleChip, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        chips.addView(Ui.hspacer(this, 6));
        chips.addView(appChip, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(chips);

        TextView stop = button("关闭并停止 VPN", p.dark ? 0xFF3B2626 : 0xFFFDECEC,
                p.danger, v -> stopVpn());
        stop.setVisibility(View.GONE);
        card.addView(Ui.spacer(this, 8));
        card.addView(stop);
        card.setTag(new Object[]{vpnChip, ruleChip, appChip, stop});

        master.setOnCheckedChangeListener((v, on) -> {
            if (syncing) return;
            if (on) startVpnWithPermission();
            else stopVpn();
        });
        return card;
    }

    private GlowSwitch glowSwitch() {
        GlowSwitch s = new GlowSwitch(this);
        s.setColors(p.primary, p.dark ? 0xFF46544F : 0xFFC7D4CF, 0xFFFFFFFF);
        s.setContentDescription("开关");
        return s;
    }

    private TextView miniChip(String label, String value) {
        LinearLayout unused = null;
        TextView t = Ui.tv(this, label + " · " + value, 10.5f, p.textSub, false);
        t.setGravity(Gravity.CENTER);
        t.setMaxLines(1);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setPadding(Ui.dp(this, 6), Ui.dp(this, 7), Ui.dp(this, 6), Ui.dp(this, 7));
        t.setBackground(Ui.bg(this, p.surfaceAlt, 9));
        return t;
    }

    private View chartCard() {
        LinearLayout card = card();
        LinearLayout head = Ui.row(this);
        LinearLayout left = Ui.col(this);
        left.addView(Ui.tv(this, "拦截趋势", 17, p.text, true));
        left.addView(Ui.tv(this, "折线和扇形两种视图，各自独立动画", 10.5f, p.textSub, false));
        head.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView lineChip = chartChip("折线");
        TextView ringChip = chartChip("扇形");
        head.addView(lineChip); head.addView(Ui.hspacer(this, 5)); head.addView(ringChip);
        card.addView(head);
        lineChip.setOnClickListener(v -> setChartMode("line"));
        ringChip.setOnClickListener(v -> setChartMode("ring"));
        card.addView(Ui.spacer(this, 10));

        chartHost = new LinearLayout(this);
        chartHost.setOrientation(LinearLayout.VERTICAL);
        chartHost.setMinimumHeight(Ui.dp(this, 150));
        card.addView(chartHost, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 150)));
        card.addView(Ui.spacer(this, 8));

        LinearLayout row1 = Ui.row(this);
        qVal = statBox(row1, "总查询数", p.text);
        hitVal = statBox(row1, "拦截数量", p.primary);
        card.addView(row1);
        card.addView(Ui.spacer(this, 6));
        LinearLayout row2 = Ui.row(this);
        rateVal = statBox(row2, "拦截率", p.text);
        savedVal = statBox(row2, "节省流量(估)", p.text);
        card.addView(row2);

        chartHost.setTag(new TextView[]{lineChip, ringChip});
        styleChartChips();
        renderChart();
        return card;
    }

    private TextView chartChip(String label) {
        TextView t = Ui.tv(this, label, 11, p.textSub, false);
        t.setGravity(Gravity.CENTER);
        t.setPadding(Ui.dp(this, 11), Ui.dp(this, 6), Ui.dp(this, 11), Ui.dp(this, 6));
        t.setBackground(Ui.bg(this, p.surfaceAlt, 9));
        return t;
    }

    private void setChartMode(String mode) {
        if (chartMode.equals(mode)) return;
        chartMode = mode;
        styleChartChips();
        if (chartHost == null) return;
        chartHost.animate().alpha(0f).setDuration(110).withEndAction(() -> {
            chartHost.removeAllViews();
            renderChart();
            chartHost.setAlpha(0f);
            chartHost.animate().alpha(1f).setDuration(180)
                    .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
        }).start();
    }

    private void styleChartChips() {
        if (chartHost == null || !(chartHost.getTag() instanceof TextView[])) return;
        TextView[] chips = (TextView[]) chartHost.getTag();
        String[] keys = {"line", "ring"};
        for (int i = 0; i < chips.length; i++) {
            boolean on = keys[i].equals(chartMode);
            chips[i].setTextColor(on ? p.onPrimary : p.textSub);
            chips[i].setTypeface(Typeface.DEFAULT, on ? Typeface.BOLD : Typeface.NORMAL);
            chips[i].setBackground(Ui.bg(this, on ? p.primary : p.surfaceAlt, 9));
        }
    }

    private void renderChart() {
        if (chartHost == null) return;
        lastChartSig = null;
        chartHost.removeAllViews();
        long[] r = rangeStartEnd();
        AdLogDB.Stats s = AdLogDB.stats(this, r[0], r[1]);
        if ("ring".equals(chartMode)) {
            donut = new DonutChart(this);
            donut.setColors(p.primary, p.surfaceAlt, p.text, p.textSub);
            chartHost.addView(donut, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 150)));
            donut.setData(s.blocked, s.queries);
            TextView legend = Ui.tv(this, "总查询 " + s.queries + "  ·  已拦截 " + s.blocked
                    + "  ·  拦截率 " + String.format(Locale.CHINA, "%.1f%%", s.rate), 10.5f, p.textSub, false);
            legend.setGravity(Gravity.CENTER);
            chartHost.addView(legend);
        } else {
            trend = new TrendChart(this);
            trend.setColors(p.primary, p.divider, p.textSub);
            int[] values = AdLogDB.hitSeries(this, r[0], r[1], 60);
            float[] f = new float[values.length];
            for (int i = 0; i < values.length; i++) f[i] = values[i];
            chartHost.addView(trend, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 150)));
            trend.setData(f);
        }
    }

    private View recentCard() {
        LinearLayout card = card();
        LinearLayout head = Ui.row(this);
        head.addView(Ui.tv(this, "最近拦截", 17, p.text, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView more = Ui.tv(this, "查看全部", 11.5f, p.primary, true);
        more.setOnClickListener(v -> showTab(1));
        head.addView(more);
        card.addView(head);
        card.addView(Ui.spacer(this, 5));
        LinearLayout box = Ui.col(this);
        card.addView(box);
        box.setTag("recent");
        return card;
    }

    private TextView statBox(LinearLayout row, String label, int color) {
        LinearLayout box = Ui.col(this);
        box.setBackground(Ui.bg(this, p.surfaceAlt, 13));
        box.setPadding(Ui.dp(this, 9), Ui.dp(this, 9), Ui.dp(this, 9), Ui.dp(this, 9));
        TextView value = Ui.tv(this, "0", 19, color, true);
        box.addView(value);
        box.addView(Ui.tv(this, label, 10, p.textSub, false));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(Ui.dp(this, 3), 0, Ui.dp(this, 3), 0);
        row.addView(box, lp);
        return value;
    }

    // ---------------------------------------------------------------- 拦截日志

    private View logsPage() {
        ScrollView sv = scrollPage();
        LinearLayout col = pageCol(sv);
        LinearLayout card = card();
        card.addView(Ui.tv(this, "拦截记录", 18, p.text, true));
        rangeRow = Ui.row(this);
        HorizontalScrollView rh = new HorizontalScrollView(this);
        rh.setHorizontalScrollBarEnabled(false);
        rangeChips = new TextView[RANGE_KEYS.length];
        for (int i = 0; i < RANGE_KEYS.length; i++) {
            final String key = RANGE_KEYS[i];
            TextView chip = Ui.tv(this, RANGE_LABELS[i], 11, p.text, false);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6));
            chip.setOnClickListener(v -> {
                if ("custom".equals(key)) showCustomDialog();
                else {
                    Prefs.setRangeKey(this, key);
                    styleRangeChips(); lastListAt = 0; refresh();
                }
            });
            rangeChips[i] = chip; rangeRow.addView(chip);
            if (i < RANGE_KEYS.length - 1) rangeRow.addView(Ui.hspacer(this, 5));
        }
        rh.addView(rangeRow);
        card.addView(rh, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        styleRangeChips();
        card.addView(Ui.spacer(this, 8));

        tabRow = Ui.row(this);
        tabChips = new TextView[TAB_KEYS.length];
        for (int i = 0; i < TAB_KEYS.length; i++) {
            final String key = TAB_KEYS[i];
            TextView chip = Ui.tv(this, TAB_LABELS[i], 11, p.text, false);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(Ui.dp(this, 11), Ui.dp(this, 7), Ui.dp(this, 11), Ui.dp(this, 7));
            chip.setOnClickListener(v -> { view = key; styleTabs(); lastListAt = 0; renderList(); });
            tabChips[i] = chip; tabRow.addView(chip);
            if (i < TAB_KEYS.length - 1) tabRow.addView(Ui.hspacer(this, 5));
        }
        card.addView(tabRow);
        styleTabs();
        card.addView(Ui.spacer(this, 8));

        EditText search = new TrEditText(this);
        search.setHint("搜索应用名、包名、域名");
        search.setSingleLine(true);
        search.setText(searchText);
        search.setTextSize(12); search.setTextColor(p.text); search.setHintTextColor(p.textSub);
        search.setBackground(Ui.bg(this, p.surfaceAlt, 10));
        search.setPadding(Ui.dp(this, 10), Ui.dp(this, 7), Ui.dp(this, 10), Ui.dp(this, 7));
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {
                searchText = s == null ? "" : s.toString().trim().toLowerCase();
                lastListAt = 0; renderList();
            }
            public void afterTextChanged(Editable e) {}
        });
        card.addView(search);
        card.addView(Ui.spacer(this, 6));
        listBox = Ui.col(this);
        card.addView(listBox);
        col.addView(card);
        return sv;
    }

    private void renderList() {
        if (listBox == null) return;
        listBox.removeAllViews();
        long[] r = rangeStartEnd();
        if ("events".equals(view)) {
            List<String> ev = AdLogDB.events(this, 80);
            if (ev.isEmpty()) listBox.addView(empty("还没有运行日志"));
            for (String e : ev) {
                if (searchText.length() > 0 && !e.toLowerCase().contains(searchText)) continue;
                listBox.addView(logLine(e));
            }
            return;
        }
        if ("top".equals(view)) {
            List<AdLogDB.LogEntry> top = AdLogDB.top(this, r[0], r[1], 80);
            if (top.isEmpty()) listBox.addView(empty("这个时间段还没有拦截记录"));
            int rank = 0;
            for (AdLogDB.LogEntry e : top) {
                String app = e.label == null || e.label.length() == 0 ? AppTracker.label(this, e.pkg) : e.label;
                if (searchText.length() > 0
                        && !(e.domain + " " + e.pkg + " " + app).toLowerCase().contains(searchText)) continue;
                rank++;
                listBox.addView(rankRow(rank, e));
                listBox.addView(divider());
            }
            return;
        }
        List<AdLogDB.LogEntry> recent = AdLogDB.recent(this, r[0], r[1], 100);
        if (recent.isEmpty()) listBox.addView(empty("这个时间段还没有拦截记录"));
        for (AdLogDB.LogEntry e : recent) {
            String app = e.label == null || e.label.length() == 0 ? AppTracker.label(this, e.pkg) : e.label;
            if (searchText.length() > 0
                    && !(e.domain + " " + e.pkg + " " + app).toLowerCase().contains(searchText)) continue;
            listBox.addView(appRow(e));
            listBox.addView(divider());
        }
    }

    private View rankRow(int rank, AdLogDB.LogEntry e) {
        LinearLayout row = Ui.row(this);
        row.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        TextView no = Ui.tv(this, String.valueOf(rank), 13, p.primary, true);
        no.setGravity(Gravity.CENTER);
        no.setWidth(Ui.dp(this, 24));
        row.addView(no);
        ImageView icon = new ImageView(this);
        icon.setImageDrawable(AppTracker.icon(this, e.pkg));
        row.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 34), Ui.dp(this, 34)));
        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 9), 0, 0, 0);
        col.addView(Ui.tv(this, e.domain, 12.5f, p.text, true));
        col.addView(Ui.tv(this, appName(e) + " · 拦截 " + e.count + " 次", 10.5f, p.textSub, false));
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    private View appRow(AdLogDB.LogEntry e) {
        LinearLayout row = Ui.row(this);
        row.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        ImageView icon = new ImageView(this);
        icon.setImageDrawable(AppTracker.icon(this, e.pkg));
        row.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 38), Ui.dp(this, 38)));
        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 9), 0, 0, 0);
        TextView app = Ui.tv(this, appName(e), 12.5f, p.text, true);
        TextView domain = Ui.tv(this, e.domain, 11.5f, p.primary, false);
        TextView meta = Ui.tv(this, (e.pkg == null ? "" : e.pkg) + "  ·  "
                + new SimpleDateFormat("MM-dd HH:mm:ss", Locale.CHINA).format(new Date(e.ts)),
                9.5f, p.textSub, false);
        meta.setMaxLines(1);
        meta.setEllipsize(TextUtils.TruncateAt.END);
        col.addView(app); col.addView(domain); col.addView(meta);
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.setOnLongClickListener(v -> {
            new TrAlertDialogBuilder(this).setTitle(e.domain)
                    .setMessage("把这个域名加入自定义屏蔽？\n\n只影响 DNS 查询；已有缓存或 IP 直连不受影响。")
                    .setPositiveButton("加入屏蔽", (d, w) -> {
                        String cur = Prefs.customBlock(this);
                        Prefs.setCustomBlock(this, cur + "\n" + e.domain);
                        AdBlockVpn.reload(this);
                        Tr.toast(this, "已加入自定义屏蔽", Toast.LENGTH_SHORT).show();
                    }).setNegativeButton("取消", null).show();
            return true;
        });
        return row;
    }

    private String appName(AdLogDB.LogEntry e) {
        if (e.label != null && e.label.length() > 0) return e.label;
        String s = AppTracker.label(this, e.pkg);
        return s == null || s.length() == 0 ? "后台/系统" : s;
    }

    // ---------------------------------------------------------------- 防护

    private View protectPage() {
        ScrollView sv = scrollPage();
        LinearLayout col = pageCol(sv);

        LinearLayout card = card();
        card.addView(Ui.tv(this, "应用内防护", 18, p.text, true));
        TextView intro = Ui.tv(this, "开屏广告被 DNS 拦截后，下面的“极速跳过”负责把还停在广告页的应用直接送回主页；需要无障碍权限。", 11.5f, p.textSub, false);
        intro.setPadding(0, Ui.dp(this, 5), 0, Ui.dp(this, 10));
        card.addView(intro);

        sensor = addSwitchRow(card, "冻结摇一摇传感器", "广告页临时冻结加速度计/陀螺仪和定位，离开后恢复", Prefs.sensorGuard(this));
        fastSkip = addSwitchRow(card, "极速跳过开屏广告", "识别到“跳过/关闭”自动点击；找不到就直接返回主页", Prefs.fastSkip(this));
        adWindow = addSwitchRow(card, "广告窗口识别", "无障碍只读窗口类型与按钮文字，不读输入、不点其他内容", Prefs.adWindow(this));
        sensorStatus = Ui.tv(this, "", 11.5f, p.textSub, false);
        sensorStatus.setPadding(0, Ui.dp(this, 9), 0, Ui.dp(this, 4));
        card.addView(sensorStatus);

        LinearLayout btns = Ui.row(this);
        TextView auth = button("授权 Shizuku", p.primary, p.onPrimary, v -> {
            if (!Shizuku.pingBinder()) {
                Tr.toast(this, "Shizuku 未连接：先打开 Shizuku 应用并启动服务", Toast.LENGTH_LONG).show();
                return;
            }
            ShizukuShell.request(this);
        });
        btns.addView(auth, new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1f));
        btns.addView(Ui.hspacer(this, 6));
        TextView acc = button("开启广告窗口识别", p.surfaceAlt, p.text, v ->
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        btns.addView(acc, new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1f));
        card.addView(btns);
        col.addView(card);
        col.addView(Ui.spacer(this, 10));

        LinearLayout about = card();
        about.addView(Ui.tv(this, "为什么需要这些权限", 16, p.text, true));
        about.addView(Ui.tv(this, "VPN：在本机 DNS 阶段丢弃广告请求，流量不离开设备。\n"
                + "使用情况访问：把域名归到具体应用，日志才能显示应用图标和名字。\n"
                + "无障碍：识别广告页并点“跳过/关闭”；不监听输入内容。\n"
                + "Shizuku：只用于临时冻结广告页的传感器和定位。", 11.5f, p.textSub, false));
        TextView perm = button("查看权限中心", p.surfaceAlt, p.text, v -> showTab(3));
        about.addView(Ui.spacer(this, 8));
        about.addView(perm);
        col.addView(about);

        sensor.setOnCheckedChangeListener((v, on) -> {
            if (syncing) return;
            Prefs.setSensorGuard(this, on);
            if (!on) SensorGuard.restoreAll(this);
            else if (!SensorGuard.ready()) ShizukuShell.request(this);
            refresh();
        });
        fastSkip.setOnCheckedChangeListener((v, on) -> {
            if (syncing) return;
            Prefs.setFastSkip(this, on);
            if (on && !accessibilityEnabled()) {
                Tr.toast(this, "极速跳过还需要开启“广告窗口识别”无障碍服务", Toast.LENGTH_LONG).show();
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            }
            refresh();
        });
        adWindow.setOnCheckedChangeListener((v, on) -> {
            if (syncing) return;
            Prefs.setAdWindow(this, on);
            if (on && !accessibilityEnabled()) {
                Tr.toast(this, "还需要开启“广告窗口识别”无障碍服务", Toast.LENGTH_LONG).show();
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            }
            refresh();
        });
        return sv;
    }

    private GlowSwitch addSwitchRow(LinearLayout card, String title, String sub, boolean checked) {
        LinearLayout row = Ui.row(this);
        row.setPadding(0, Ui.dp(this, 9), 0, Ui.dp(this, 9));
        LinearLayout txt = Ui.col(this);
        txt.addView(Ui.tv(this, title, 14, p.text, true));
        TextView d = Ui.tv(this, sub, 10.5f, p.textSub, false);
        d.setPadding(0, Ui.dp(this, 3), 0, 0);
        txt.addView(d);
        row.addView(txt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        GlowSwitch sw = glowSwitch();
        sw.setChecked(checked, false);
        row.addView(sw);
        card.addView(row);
        return sw;
    }

    // ---------------------------------------------------------------- 设置

    private View settingsPage() {
        ScrollView sv = scrollPage();
        LinearLayout col = pageCol(sv);

        LinearLayout perm = card();
        perm.addView(Ui.tv(this, "权限中心", 18, p.text, true));
        perm.addView(Ui.tv(this, "所有授权集中在这里，不用在各个页面来回找。", 11.5f, p.textSub, false));
        perm.addView(Ui.spacer(this, 6));
        permissionList = Ui.col(this);
        perm.addView(permissionList);
        buildPermissionRows();
        col.addView(perm);
        col.addView(Ui.spacer(this, 10));

        LinearLayout theme = card();
        theme.addView(Ui.tv(this, "外观", 16, p.text, true));
        LinearLayout row = Ui.row(this);
        row.setPadding(0, Ui.dp(this, 8), 0, 0);
        row.addView(themeChip("浅色", "light"));
        row.addView(Ui.hspacer(this, 8));
        row.addView(themeChip("深色", "dark"));
        row.addView(Ui.hspacer(this, 8));
        row.addView(themeChip("跟随系统", "auto"));
        theme.addView(row);
        col.addView(theme);
        col.addView(Ui.spacer(this, 10));

        LinearLayout rules = card();
        rules.addView(Ui.tv(this, "规则与网络", 16, p.text, true));
        dnsInfo = Ui.tv(this, "DNS：读取中", 10.5f, p.textSub, false);
        dnsInfo.setPadding(0, Ui.dp(this, 5), 0, Ui.dp(this, 6));
        rules.addView(dnsInfo);
        LinearLayout custom = Ui.row(this);
        custom.addView(button("自定义屏蔽", p.surfaceAlt, p.text, v -> customRulesDialog(true)),
                new LinearLayout.LayoutParams(0, Ui.dp(this, 42), 1f));
        custom.addView(Ui.hspacer(this, 6));
        custom.addView(button("自定义放行", p.surfaceAlt, p.text, v -> customRulesDialog(false)),
                new LinearLayout.LayoutParams(0, Ui.dp(this, 42), 1f));
        rules.addView(custom);
        rules.addView(Ui.spacer(this, 6));
        rules.addView(button("重新加载规则", p.surfaceAlt, p.text, v -> {
            AdBlockVpn.reload(this);
            Tr.toast(this, "已请求重新加载", Toast.LENGTH_SHORT).show();
        }));
        rules.addView(Ui.spacer(this, 6));
        rules.addView(button("清空日志与统计", p.surfaceAlt, p.textSub, v -> {
            AdLogDB.clearLogs(this);
            Prefs.resetStats(this);
            lastListAt = 0; refresh();
            Tr.toast(this, "已清空", Toast.LENGTH_SHORT).show();
        }));
        col.addView(rules);
        col.addView(Ui.spacer(this, 10));

        LinearLayout about = card();
        about.addView(Ui.tv(this, "关于", 16, p.text, true));
        versionLine = Ui.tv(this, "版本 " + versionName(), 11.5f, p.textSub, false);
        versionLine.setPadding(0, Ui.dp(this, 4), 0, 0);
        about.addView(versionLine);
        about.addView(Ui.tv(this, "本地 DNS 拦截，不导出日志，不接受远程规则下发。", 10.5f, p.textSub, false));
        col.addView(about);
        return sv;
    }

    private void buildPermissionRows() {
        if (permissionList == null) return;
        permissionList.removeAllViews();
        addPermissionRow("VPN 授权", Prefs.enabled(this) ? "已请求；可关闭" : "未授权",
                vpnPrepared() ? "已授权" : "点击允许", () -> {
                    Intent ask = AdBlockVpn.prepare(this);
                    if (ask != null) startActivityForResult(ask, AdBlockVpn.REQ_VPN);
                    else Tr.toast(this, "VPN 权限已授权", Toast.LENGTH_SHORT).show();
                });
        addPermissionRow("使用情况访问", AppTracker.hasAccess(this) ? "已授权" : "未授权",
                AppTracker.hasAccess(this) ? "已授权" : "去开启",
                () -> startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)));
        addPermissionRow("通知", notificationGranted() ? "已授权" : "未授权",
                notificationGranted() ? "已授权" : "去开启", this::askNotification);
        addPermissionRow("广告窗口识别", accessibilityEnabled() ? "已开启" : "未开启",
                accessibilityEnabled() ? "已开启" : "去开启",
                () -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        addPermissionRow("Shizuku", SensorGuard.ready() ? "已连接" : "未连接",
                SensorGuard.ready() ? "已连接" : "去授权", () -> {
                    if (!Shizuku.pingBinder()) {
                        Tr.toast(this, "先打开 Shizuku 并启动服务", Toast.LENGTH_LONG).show();
                        return;
                    }
                    ShizukuShell.request(this);
                });
    }

    private void addPermissionRow(String title, String state, String action, Runnable run) {
        LinearLayout row = Ui.row(this);
        row.setPadding(0, Ui.dp(this, 9), 0, Ui.dp(this, 9));
        LinearLayout txt = Ui.col(this);
        txt.addView(Ui.tv(this, title, 13, p.text, true));
        TextView s = Ui.tv(this, state, 10.5f,
                "已授权".equals(state) || "已开启".equals(state) || "已连接".equals(state) || "已请求；可关闭".equals(state)
                        ? p.primary : p.textSub, false);
        txt.addView(s);
        row.addView(txt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView b = Ui.tv(this, action, 11, p.primary, true);
        b.setGravity(Gravity.CENTER);
        b.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6));
        b.setBackground(Ui.bg(this, p.surfaceAlt, 8));
        b.setOnClickListener(v -> { run.run(); refresh(); });
        row.addView(b);
        permissionList.addView(row);
        permissionList.addView(divider());
    }

    // ---------------------------------------------------------------- 刷新

    private void refresh() {
        if (p == null) return;
        boolean running = Prefs.vpnRunning(this);
        boolean enabled = Prefs.enabled(this);
        syncing = true;
        if (master != null) master.setChecked(enabled, true);
        if (sensor != null) sensor.setChecked(Prefs.sensorGuard(this), false);
        if (adWindow != null) adWindow.setChecked(Prefs.adWindow(this), false);
        if (fastSkip != null) fastSkip.setChecked(Prefs.fastSkip(this), false);
        syncing = false;

        String stat = running ? "已保护" : (enabled ? "正在建立 VPN…" : "未开启");
        if (status != null) {
            status.setText("● " + stat);
            status.setTextColor(running ? p.primary : (enabled ? p.warn : p.textSub));
        }
        if (topStatus != null) {
            topStatus.setText(running ? "已保护 · 广告请求在 DNS 阶段被丢弃"
                    : enabled ? "正在建立本地 DNS 拦截…" : "已停止 · 下面是历史统计");
        }
        if (note != null) note.setText(Prefs.status(this));

        if (contentHost != null && tab == 0 && master != null) {
            LinearLayout power = null;
            if (status != null && status.getParent() instanceof LinearLayout) power = (LinearLayout) status.getParent();
            if (power != null && power.getTag() instanceof Object[]) {
                Object[] arr = (Object[]) power.getTag();
                ((TextView) arr[0]).setText("VPN · " + (running ? "运行中" : (enabled ? "启动中" : "已关闭")));
                ((TextView) arr[1]).setText("规则 · " + Prefs.rules(this));
                ((TextView) arr[2]).setText("应用识别 · " + (AppTracker.hasAccess(this) ? "已授权" : "待授权"));
                ((TextView) arr[3]).setVisibility((running || enabled) ? View.VISIBLE : View.GONE);
            }
        }

        long[] r = rangeStartEnd();
        AdLogDB.Stats s = AdLogDB.stats(this, r[0], r[1]);
        if (qVal != null) qVal.setText(String.valueOf(s.queries));
        if (hitVal != null) hitVal.setText(String.valueOf(s.blocked));
        if (rateVal != null) rateVal.setText(String.format(Locale.CHINA, "%.1f%%", s.rate));
        if (savedVal != null) savedVal.setText(formatBytes(s.savedBytes));
        if (threatVal != null) threatVal.setText(String.valueOf(s.threats));
        if (sessionVal != null) sessionVal.setText(formatDuration(s.sessionMs));
        if (totalVal != null) totalVal.setText(formatDuration(s.totalMs));
        if (dnsInfo != null) dnsInfo.setText(Prefs.dnsInfo(this));
        if (sensorStatus != null) {
            sensorStatus.setText("Shizuku：" + (SensorGuard.ready() ? "已连接" : "未授权/未启动")
                    + " · 广告窗口识别：" + (accessibilityEnabled() ? "已开启" : "未开启")
                    + "\n应用识别：" + (AppTracker.hasAccess(this) ? "已授权" : "未授权（日志只能显示未知应用）"));
            sensorStatus.setTextColor(SensorGuard.ready() ? p.textSub : p.warn);
        }

        if (tab == 0) updateOverview();
        if (tab == 1 && System.currentTimeMillis() - lastListAt > 3000) {
            lastListAt = System.currentTimeMillis();
            renderList();
        }
        if (tab == 3 && permissionList != null && System.currentTimeMillis() - lastListAt > 3000) {
            lastListAt = System.currentTimeMillis();
            buildPermissionRows();
        }
    }

    private void updateOverview() {
        if (chartHost != null) {
            AdLogDB.Stats s = AdLogDB.stats(this, rangeStartEnd()[0], rangeStartEnd()[1]);
            if ("ring".equals(chartMode) && donut != null) {
                String sig = "r:" + s.blocked + ":" + s.queries;
                if (!sig.equals(lastChartSig)) {
                    lastChartSig = sig;
                    donut.setData(s.blocked, s.queries);
                }
            }
            if ("line".equals(chartMode) && trend != null) {
                int[] values = AdLogDB.hitSeries(this, rangeStartEnd()[0], rangeStartEnd()[1], 60);
                StringBuilder sig = new StringBuilder("l");
                float[] f = new float[values.length];
                for (int i = 0; i < values.length; i++) { f[i] = values[i]; sig.append('.').append(values[i]); }
                if (!sig.toString().equals(lastChartSig)) {
                    lastChartSig = sig.toString();
                    trend.setData(f);
                }
            }
        }
        // 概览的最近拦截
        if (contentHost != null) {
            LinearLayout box = findTagged(contentHost, "recent");
            if (box != null) {
                box.removeAllViews();
                List<AdLogDB.LogEntry> recent = AdLogDB.recent(this, rangeStartEnd()[0], rangeStartEnd()[1], 5);
                if (recent.isEmpty()) box.addView(empty("还没有拦截记录"));
                for (AdLogDB.LogEntry e : recent) {
                    box.addView(appRow(e));
                    box.addView(divider());
                }
            }
        }
    }

    private LinearLayout findTagged(View v, String tag) {
        if (v == null) return null;
        if (tag.equals(v.getTag()) && v instanceof LinearLayout) return (LinearLayout) v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                LinearLayout hit = findTagged(g.getChildAt(i), tag);
                if (hit != null) return hit;
            }
        }
        return null;
    }

    // ---------------------------------------------------------------- 操作

    private void startVpnWithPermission() {
        Prefs.setEnabled(this, true);
        Intent ask = AdBlockVpn.prepare(this);
        if (ask != null) {
            Prefs.setStatus(this, "等待 VPN 授权…");
            startActivityForResult(ask, AdBlockVpn.REQ_VPN);
        } else {
            AdBlockVpn.start(this);
            Prefs.setStatus(this, "正在建立本地 VPN…");
        }
        refresh();
    }

    private void stopVpn() {
        Prefs.setEnabled(this, false);
        Prefs.setVpn(this, false);
        Prefs.setStatus(this, "正在关闭 VPN…");
        if (master != null) master.setChecked(false, false);
        AdBlockVpn.stop(this);
        Tr.toast(this, "已关闭广告拦截，VPN 正在停止", Toast.LENGTH_SHORT).show();
        refresh();
        tick.postDelayed(this::refresh, 700);
    }

    private boolean vpnPrepared() {
        try { return VpnService.prepare(this) == null; } catch (Throwable t) { return false; }
    }

    private boolean notificationGranted() {
        try {
            return Build.VERSION.SDK_INT < 33 || checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                    == android.content.pm.PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) { return false; }
    }

    private void showOnboarding() {
        if (Prefs.onboarded(this)) return;
        Prefs.setOnboarded(this, true);
        new TrAlertDialogBuilder(this)
                .setIcon(R.drawable.ic_adskip)
                .setTitle("开屏广告拦截")
                .setMessage("首次使用需要集中授权 4 项权限：\n\n"
                        + "1. VPN：在本机 DNS 阶段拦截广告域名\n"
                        + "2. 使用情况访问：显示应用图标、应用名和包名\n"
                        + "3. 无障碍：识别广告窗口并点“跳过/关闭”\n"
                        + "4. 通知：保持前台拦截服务\n\n"
                        + "所有授权统一放在“设置 → 权限中心”，点一下就能逐项开启。")
                .setNegativeButton("稍后", null)
                .setPositiveButton("去权限中心", (d, w) -> showTab(3))
                .show();
    }

    // ---------------------------------------------------------------- 公共 UI

    private LinearLayout card() {
        LinearLayout c = Ui.col(this);
        c.setBackground(Ui.strokeBg(this, p.surface, 18, p.divider, 1));
        c.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14));
        return c;
    }

    private TextView button(String text, int fill, int color, View.OnClickListener l) {
        TextView t = Ui.tv(this, text, 12.5f, color, true);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(Ui.dp(this, 42));
        t.setBackground(Ui.bg(this, fill, 11));
        t.setClickable(true);
        t.setOnClickListener(l);
        return t;
    }

    private TextView themeChip(String label, String mode) {
        boolean on = mode.equals(Palette.mode(this));
        TextView t = Ui.chip(this, p, label, on);
        t.setOnClickListener(v -> { Palette.setMode(this, mode); recreate(); });
        return t;
    }

    private void styleRangeChips() {
        if (rangeChips == null) return;
        String sel = Prefs.rangeKey(this);
        for (int i = 0; i < rangeChips.length; i++) {
            boolean on = RANGE_KEYS[i].equals(sel);
            rangeChips[i].setTextColor(on ? p.onPrimary : p.text);
            rangeChips[i].setTypeface(Typeface.DEFAULT, on ? Typeface.BOLD : Typeface.NORMAL);
            rangeChips[i].setBackground(Ui.bg(this, on ? p.primary : p.surfaceAlt, 12));
        }
    }

    private void styleTabs() {
        if (tabChips == null) return;
        for (int i = 0; i < tabChips.length; i++) {
            boolean on = TAB_KEYS[i].equals(view);
            tabChips[i].setTextColor(on ? p.onPrimary : p.text);
            tabChips[i].setTypeface(Typeface.DEFAULT, on ? Typeface.BOLD : Typeface.NORMAL);
            tabChips[i].setBackground(Ui.bg(this, on ? p.primary : p.surfaceAlt, 12));
        }
    }

    private long[] rangeStartEnd() {
        String key = Prefs.rangeKey(this);
        if ("custom".equals(key)) {
            long s = Prefs.customStart(this), e = Prefs.customEnd(this);
            if (s > 0 && e > s) return new long[]{s, e};
            return new long[]{System.currentTimeMillis() - 3600000L, System.currentTimeMillis()};
        }
        long now = System.currentTimeMillis();
        long span;
        switch (key) {
            case "30m": span = 30L * 60000; break;
            case "2h": span = 2L * 3600000; break;
            case "4h": span = 4L * 3600000; break;
            case "8h": span = 8L * 3600000; break;
            case "16h": span = 16L * 3600000; break;
            case "1d": span = 24L * 3600000; break;
            case "2d": span = 2L * 24 * 3600000; break;
            case "5d": span = 5L * 24 * 3600000; break;
            case "10d": span = 10L * 24 * 3600000; break;
            case "15d": span = 15L * 24 * 3600000; break;
            case "30d": span = 30L * 24 * 3600000; break;
            case "1h":
            default: span = 3600000L; break;
        }
        return new long[]{now - span, now};
    }

    /** 把用户写的 http://、路径、空白清掉，非法行丢弃；返回规范后的文本与丢弃行数。 */
    private String[] normalizeDomains(String raw) {
        StringBuilder ok = new StringBuilder();
        int bad = 0;
        for (String one : raw.split("[\\n,，;； ]+")) {
            String d = one.trim().toLowerCase(java.util.Locale.ROOT);
            if (d.length() == 0) continue;
            d = d.replaceFirst("^https?://", "");
            int cut = d.indexOf('/');
            if (cut >= 0) d = d.substring(0, cut);
            cut = d.indexOf(':');
            if (cut >= 0) d = d.substring(0, cut);
            if (!d.matches("[a-z0-9][a-z0-9.-]*[a-z0-9]")) { bad++; continue; }
            if (ok.length() > 0) ok.append('\n');
            ok.append(d);
        }
        return new String[]{ok.toString(), String.valueOf(bad)};
    }

    private void customRulesDialog(boolean block) {
        LinearLayout box = Ui.col(this);
        box.setPadding(Ui.dp(this, 18), Ui.dp(this, 8), Ui.dp(this, 18), 0);
        box.addView(Ui.tv(this, "每行一个域名，也支持逗号/空格分隔；放行优先。只写域名，不要写 http:// 或路径。", 11, p.textSub, false));
        EditText e = new TrEditText(this);
        e.setSingleLine(false); e.setMinLines(6); e.setGravity(Gravity.TOP);
        e.setTextSize(12); e.setTextColor(p.text); e.setHintTextColor(p.textSub);
        e.setBackground(Ui.bg(this, p.surfaceAlt, 10));
        e.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
        e.setText(block ? Prefs.customBlock(this) : Prefs.customAllow(this));
        box.addView(e);
        AlertDialog d = new TrAlertDialogBuilder(this)
                .setTitle(block ? "自定义屏蔽域名" : "自定义放行域名")
                .setView(box).setNegativeButton("取消", null).setPositiveButton("保存", null).create();
        d.setOnShowListener(x -> d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String[] r = normalizeDomains(e.getText().toString());
            if (block) Prefs.setCustomBlock(this, r[0]); else Prefs.setCustomAllow(this, r[0]);
            AdBlockVpn.reload(this);
            d.dismiss(); lastListAt = 0; refresh();
            int bad = Integer.parseInt(r[1]);
            Tr.toast(this, "已保存 " + (r[0].isEmpty() ? 0 : r[0].split("\n").length)
                    + " 条规则" + (bad > 0 ? "，丢弃 " + bad + " 条无效行" : ""), Toast.LENGTH_SHORT).show();
        }));
        d.show();
        SpringStyle.animateDialog(d);
    }

    private View divider() {
        View v = new View(this);
        v.setBackgroundColor(p.divider);
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 1)));
        return v;
    }

    private TextView empty(String s) {
        TextView t = Ui.tv(this, s, 11.5f, p.textSub, false);
        t.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));
        return t;
    }

    private TextView logLine(String s) {
        TextView t = Ui.tv(this, s, 11, p.textSub, false);
        t.setPadding(0, Ui.dp(this, 5), 0, Ui.dp(this, 5));
        return t;
    }

    private void showCustomDialog() {
        LinearLayout box = Ui.col(this);
        box.setPadding(Ui.dp(this, 18), Ui.dp(this, 8), Ui.dp(this, 18), 0);
        EditText start = dateField("开始时间");
        EditText end = dateField("结束时间");
        long[] nowR = rangeStartEnd();
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA);
        start.setText(f.format(new Date(Prefs.customStart(this) > 0 ? Prefs.customStart(this) : nowR[0])));
        end.setText(f.format(new Date(Prefs.customEnd(this) > 0 ? Prefs.customEnd(this) : nowR[1])));
        box.addView(Ui.tv(this, "开始时间（可手动输入，也可点“选择”）", 11, p.textSub, false));
        box.addView(start); box.addView(chooseRow(start));
        box.addView(Ui.tv(this, "结束时间", 11, p.textSub, false));
        box.addView(end); box.addView(chooseRow(end));
        AlertDialog d = new TrAlertDialogBuilder(this)
                .setTitle("自定义统计时间").setView(box)
                .setNegativeButton("取消", null).setPositiveButton("应用", null).create();
        d.setOnShowListener(x -> d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            long s = parseDate(start.getText().toString());
            long e = parseDate(end.getText().toString());
            if (s <= 0 || e <= 0 || e <= s) {
                Tr.toast(this, "时间格式不对，或结束时间早于开始时间", Toast.LENGTH_LONG).show();
                return;
            }
            Prefs.setCustom(this, s, e); Prefs.setRangeKey(this, "custom");
            styleRangeChips(); lastListAt = 0; d.dismiss(); refresh();
        }));
        d.show();
        SpringStyle.animateDialog(d);
    }

    private EditText dateField(String hint) {
        EditText e = new TrEditText(this);
        e.setHint(hint); e.setSingleLine(true); e.setTextSize(13);
        e.setTextColor(p.text); e.setHintTextColor(p.textSub);
        e.setInputType(InputType.TYPE_CLASS_TEXT);
        e.setBackground(Ui.bg(this, p.surfaceAlt, 10));
        e.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
        return e;
    }

    private View chooseRow(EditText target) {
        TextView b = button("选择日期/时间", p.surfaceAlt, p.text, v -> pickDateTime(target));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 38));
        lp.setMargins(0, Ui.dp(this, 4), 0, Ui.dp(this, 8));
        b.setLayoutParams(lp);
        return b;
    }

    private void pickDateTime(EditText target) {
        Calendar cal = Calendar.getInstance();
        long cur = parseDate(target.getText().toString());
        if (cur > 0) cal.setTimeInMillis(cur);
        new DatePickerDialog(this, (view, y, m, d) -> {
            Calendar c2 = Calendar.getInstance();
            c2.set(y, m, d, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE));
            new TimePickerDialog(this, (tv, h, min) -> {
                c2.set(Calendar.HOUR_OF_DAY, h);
                c2.set(Calendar.MINUTE, min);
                target.setText(new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA)
                        .format(new Date(c2.getTimeInMillis())));
            }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), true).show();
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
    }

    private long parseDate(String s) {
        try {
            return new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA).parse(s.trim()).getTime();
        } catch (Throwable t) { return -1; }
    }

    private String formatBytes(long b) {
        if (b < 1024) return b + " B";
        if (b < 1024 * 1024) return String.format(Locale.CHINA, "%.1f KB", b / 1024f);
        if (b < 1024L * 1024 * 1024) return String.format(Locale.CHINA, "%.1f MB", b / 1048576f);
        return String.format(Locale.CHINA, "%.2f GB", b / 1073741824f);
    }

    private String formatDuration(long ms) {
        if (ms <= 0) return "0分";
        long min = ms / 60000;
        if (min < 60) return min + "分";
        long h = min / 60, m = min % 60;
        if (h < 24) return h + "时" + m + "分";
        return (h / 24) + "天" + (h % 24) + "时";
    }

    private boolean accessibilityEnabled() {
        try {
            String flat = Settings.Secure.getString(getContentResolver(),
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            if (flat == null) return false;
            ComponentName me = new ComponentName(this, AdGuardAccessibilityService.class);
            return flat.contains(me.flattenToString()) || flat.contains(me.flattenToShortString());
        } catch (Throwable t) { return false; }
    }

    private String versionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Throwable t) { return "1.4.0014"; }
    }

    private void askNotification() {
        try {
            if (Build.VERSION.SDK_INT >= 33 && !notificationGranted()) {
                requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 7201);
            }
        } catch (Throwable ignored) {}
    }
}
