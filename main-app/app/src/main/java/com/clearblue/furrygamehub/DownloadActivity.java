package com.clearblue.furrygamehub;

import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.app.Activity;
import android.content.res.Configuration;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** 下载中心：任务、直链、插件三段，不做一堆重复的大白卡。 */
public class DownloadActivity extends Activity {

    private Palette p;
    private LayoutCfg cfg;
    private LinearLayout taskList;
    private LinearLayout pluginList;
    private TextView count;
    private SearchEditText urlInput;
    private String pluginSig;
    private ScrollView pageRoot;
    private GlassParallax backdropParallax;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            renderTasks();
            renderPlugins();
            ui.postDelayed(this, 600);
        }
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        CrashLog.install(getApplicationContext());
        AppLog.init(getApplicationContext());
        Storage.ensureTree(this);
        Downloads.init(this);
        applyTheme();
        p = Palette.of(this);
        cfg = LayoutCfg.compute(this);
        Ui.setScale(cfg.textScale * LocaleHelper.fontFactor(this));
        android.view.View content = build();
        GlassPages.legibleTree(this, p, content);
        setContentView(content);
        Perms.askNotifications(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (backdropParallax != null) backdropParallax.start();
        if (pageRoot != null) GlassPageCapture.resumePage(this, pageRoot);
        ui.removeCallbacks(tick);
        ui.post(tick);
        takeClipboard();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && !Sheet.hasVisible(this)) GlassBlur.reset(this);
    }

    private void takeClipboard() {
        try {
            if (urlInput == null || urlInput.getText().length() > 0) return;
            android.content.ClipboardManager cm = (android.content.ClipboardManager)
                    getSystemService(android.content.Context.CLIPBOARD_SERVICE);
            if (cm == null || cm.getPrimaryClip() == null || cm.getPrimaryClip().getItemCount() == 0) return;
            CharSequence text = cm.getPrimaryClip().getItemAt(0).getText();
            if (text == null) return;
            String s = text.toString().trim();
            if (!Pages.isUrl(s)) return;
            String last = getSharedPreferences("download_center", MODE_PRIVATE)
                    .getString("last_clipboard_url", "");
            if (s.equals(last)) return;
            urlInput.setText(s);
            getSharedPreferences("download_center", MODE_PRIVATE).edit()
                    .putString("last_clipboard_url", s).apply();
            Toast.makeText(this, L10n.tr(DownloadActivity.this, "已从剪贴板填入链接", "已從剪貼簿填入連結", "Link pasted from clipboard"), Toast.LENGTH_SHORT).show();
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "DownloadActivity"); }
    }

    @Override
    protected void onPause() {
        GlassPageCapture.setActive(false);
        if (backdropParallax != null) backdropParallax.stop();
        ui.removeCallbacks(tick);
        super.onPause();
    }

    @Override
    public void onConfigurationChanged(Configuration nc) {
        super.onConfigurationChanged(nc);
        if (backdropParallax != null) backdropParallax.stop();
        applyTheme();
        p = Palette.of(this);
        cfg = LayoutCfg.compute(this, nc);
        Ui.setScale(cfg.textScale * LocaleHelper.fontFactor(this));
        setContentView(build());
        if (backdropParallax != null) backdropParallax.start();
    }

    private void applyTheme() {
        String t = LocaleHelper.theme(this);
        boolean dark;
        if ("dark".equals(t)) dark = true;
        else if ("light".equals(t)) dark = false;
        else dark = Palette.systemDark(this);
        setTheme(dark ? R.style.Theme_FGH_Dark : R.style.Theme_FGH_Light);
    }

    private View build() {
        FrameLayout root = new FrameLayout(this);
        if (!com.clearblue.furrygamehub.ui.SpringStyle.paintPaper(this, root)) root.setBackgroundColor(p.bg);

        /* 下载中心以前是一个纯色底，玻璃卡没有壁纸可折射。
           这里补上和主页一致的背景层：壁纸 + 光泽 + 背景 3D。 */
        if (GlassStyle.on(this)) {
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

        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        pageRoot = sv;
        sv.setTag(R.id.tag_glass_page_root, Boolean.TRUE);
        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, cfg.pad), Ui.dp(this, cfg.pad * 0.72f),
                Ui.dp(this, cfg.pad), Ui.dp(this, cfg.pad));
        sv.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = Ui.tv(this, "◀", 17, p.primary, true);
        back.setPadding(Ui.dp(this, 2), Ui.dp(this, 4), Ui.dp(this, 10), Ui.dp(this, 4));
        Ui.clickable(this, back, p, 10);
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        head.addView(back);
        LinearLayout titles = Ui.col(this);
        titles.addView(Ui.tv(this, L10n.tr(DownloadActivity.this, "下载中心", "下載中心", "Downloads"), 21, p.text, true));
        count = Ui.tv(this, "", 11.5f, p.textSub);
        titles.addView(count);
        head.addView(titles, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final TextView wifi = Ui.tv(this, Downloads.wifiOnly(this) ? L10n.tr(DownloadActivity.this, "仅 Wi-Fi · 开", "僅 Wi-Fi · 開", "Wi-Fi only · on") : L10n.tr(DownloadActivity.this, "仅 Wi-Fi · 关", "僅 Wi-Fi · 關", "Wi-Fi only · off"),
                11.5f, Downloads.wifiOnly(this) ? p.primary : p.textSub, true);
        wifi.setPadding(Ui.dp(this, 8), Ui.dp(this, 5), Ui.dp(this, 8), Ui.dp(this, 5));
        wifi.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean on = !Downloads.wifiOnly(DownloadActivity.this);
                Downloads.setWifiOnly(DownloadActivity.this, on);
                wifi.setText(on ? L10n.tr(DownloadActivity.this, "仅 Wi-Fi · 开", "僅 Wi-Fi · 開", "Wi-Fi only · on") : L10n.tr(DownloadActivity.this, "仅 Wi-Fi · 关", "僅 Wi-Fi · 關", "Wi-Fi only · off"));
                wifi.setTextColor(on ? p.primary : p.textSub);
                Toast.makeText(DownloadActivity.this, on ? L10n.tr(DownloadActivity.this, "以后只用 Wi-Fi 下载", "以後只用 Wi-Fi 下載", "Use Wi-Fi only from now on") : L10n.tr(DownloadActivity.this, "允许使用移动网络下载", "允許使用行動網路下載", "Allow mobile data downloads"),
                        Toast.LENGTH_SHORT).show();
            }
        });
        head.addView(wifi);
        col.addView(head);
        col.addView(Ui.spacer(this, 8));

        taskList = cfg.twoPane ? Ui.row(this) : Ui.col(this);
        col.addView(taskList);

        addLinkCard(col);
        addPluginSection(col);

        root.addView(sv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (GlassStyle.on(this)) GlassPageCapture.attach(sv);
        renderTasks();
        renderPlugins();
        return root;
    }

    private void addLinkCard(LinearLayout col) {
        col.addView(Ui.spacer(this, 12));
        LinearLayout card = Pages.card(this, p);
        card.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        card.addView(Ui.tv(this, L10n.tr(DownloadActivity.this, "从链接下载", "從連結下載", "Download from link"), 15, p.text, true));
        card.addView(Ui.tv(this, L10n.tr(DownloadActivity.this, "直接填 APK 或文件地址；网页里的下载按钮也会被接住。", "直接填 APK 或檔案位址；網頁裡的下載按鈕也會被接住。", "Paste an APK or file URL; download buttons in the web page are also captured."),
                11.5f, p.textSub));
        card.addView(Ui.spacer(this, 8));

        LinearLayout inputRow = Ui.row(this);
        inputRow.setGravity(Gravity.CENTER_VERTICAL);
        urlInput = new SearchEditText(this);
        urlInput.setSingleLine(true);
        urlInput.setHint(L10n.tr(DownloadActivity.this, "粘贴下载链接", "貼上下載連結", "Paste download link"));
        urlInput.setHintTextColor(p.textSub);
        urlInput.setTextColor(p.text);
        urlInput.setTextSize(13);
        urlInput.setBackground(Ui.bgStroke(this, p.surfaceAlt, 12, p.divider, 1));
        urlInput.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        inputRow.addView(urlInput, new LinearLayout.LayoutParams(0, Ui.dp(this, 40), 1f));
        SearchBox.fix(this, urlInput);
        inputRow.addView(Ui.hspacer(this, 8));

        TextView add = Ui.tv(this, L10n.tr(DownloadActivity.this, "添加", "新增", "Add"), 13, p.primary, true);
        add.setGravity(Gravity.CENTER);
        add.setBackground(Ui.bg(this, p.surfaceAlt, 12));
        add.setPadding(Ui.dp(this, 16), Ui.dp(this, 9), Ui.dp(this, 16), Ui.dp(this, 9));
        add.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String u = urlInput.getText().toString().trim();
                if (!Pages.isUrl(u)) {
                    Toast.makeText(DownloadActivity.this, L10n.tr(DownloadActivity.this, "链接格式不对", "連結格式不對", "Invalid link format"), Toast.LENGTH_SHORT).show();
                    return;
                }
                Downloads.Task t = Downloads.add(DownloadActivity.this, L10n.tr(DownloadActivity.this, "链接任务", "連結任務", "Link task"), L10n.tr(DownloadActivity.this, "直链下载", "直鏈下載", "Direct download"), u, null);
                if (t == null) return;
                Downloads.start(DownloadActivity.this, t.id);
                urlInput.setText("");
                renderTasks();
            }
        });
        inputRow.addView(add, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 40)));
        card.addView(inputRow);
        col.addView(card);
    }

    private void addPluginSection(LinearLayout col) {
        col.addView(Ui.spacer(this, 16));
        LinearLayout titleRow = Ui.row(this);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        titleRow.addView(Ui.tv(this, L10n.tr(DownloadActivity.this, "插件安装包", "外掛安裝包", "Plugin packages"), 15, p.text, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        titleRow.addView(Ui.tv(this, L10n.tr(DownloadActivity.this, "点右侧下载 / 更新", "點右側下載 / 更新", "Tap download / update on the right"), 11.5f, p.textSub));
        col.addView(titleRow);
        col.addView(Ui.spacer(this, 8));

        pluginList = Ui.col(this);
        pluginList.setBackground(Ui.bg(this, p.surface, 14));
        pluginList.setPadding(Ui.dp(this, 12), Ui.dp(this, 4), Ui.dp(this, 12), Ui.dp(this, 4));
        col.addView(pluginList);
    }

    private void renderPlugins() {
        if (pluginList == null) return;
        List<PluginWare.Item> all = PluginWare.all();
        StringBuilder sig = new StringBuilder();
        for (PluginWare.Item ware : all) {
            Downloads.Task t = taskForUrl(ware.urlForDevice());
            sig.append(ware.key).append(':').append(ware.isInstalled(this) ? 1 : 0)
                    .append(':').append(t == null ? -1 : t.state).append(';');
        }
        if (sig.toString().equals(pluginSig)) return;
        pluginSig = sig.toString();
        pluginList.removeAllViews();
        for (int i = 0; i < all.size(); i++) {
            PluginWare.Item ware = all.get(i);
            LinearLayout row = Ui.row(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, Ui.dp(this, 7), 0, Ui.dp(this, 7));

            ImageView icon = new ImageView(this);
            icon.setImageResource(ware.iconRes);
            row.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 36), Ui.dp(this, 36)));
            row.addView(Ui.hspacer(this, 10));
            LinearLayout info = Ui.col(this);
            info.addView(Ui.tv(this, ware.name(this), 14, p.text, true));
            info.addView(Ui.tv(this, "v" + ware.latestName, 10.5f, p.textSub));
            row.addView(info, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(pluginAction(ware));
            pluginList.addView(row);
            if (i != all.size() - 1) {
                View line = new View(this);
                line.setBackgroundColor(p.divider);
                pluginList.addView(line, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 1)));
            }
        }
    }

    private TextView pluginAction(final PluginWare.Item ware) {
        Downloads.Task t = taskForUrl(ware.urlForDevice());
        String label;
        int state = t == null ? -1 : t.state;
        if (ware.isInstalled(this)) label = L10n.tr(DownloadActivity.this, "打开", "開啟", "Open");
        else if (ware.needsPassword()) label = L10n.tr(DownloadActivity.this, "打开网页", "開啟網頁", "Open page");
        else if (state == Downloads.STATE_RUNNING) label = L10n.tr(DownloadActivity.this, "暂停", "暫停", "Pause");
        else if (state == Downloads.STATE_DONE) label = Downloads.isPackage(DownloadActivity.this, t)
                ? L10n.tr(DownloadActivity.this, "安装", "安裝", "Install")
                : L10n.tr(DownloadActivity.this, "外部打开", "外部開啟", "Open with");
        else if (state == Downloads.STATE_PAUSED || state == Downloads.STATE_FAILED) label = L10n.tr(DownloadActivity.this, "继续", "繼續", "Resume");
        else label = L10n.tr(DownloadActivity.this, "下载", "下載", "Download");
        TextView b = Ui.tv(this, label, 12, p.primary, true);
        b.setGravity(Gravity.CENTER);
        b.setBackground(Ui.bg(this, p.surfaceAlt, 10));
        b.setPadding(Ui.dp(this, 11), Ui.dp(this, 6), Ui.dp(this, 11), Ui.dp(this, 6));
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (ware.isInstalled(DownloadActivity.this)) {
                    if (!ware.open(DownloadActivity.this)) {
                        Toast.makeText(DownloadActivity.this, L10n.tr(DownloadActivity.this, "打开失败", "開啟失敗", "Could not open"), Toast.LENGTH_SHORT).show();
                    }
                    return;
                }
                if (ware.needsPassword()) {
                    WebSheet.showWebWithPassword(DownloadActivity.this, p, ware.name(DownloadActivity.this),
                            ware.urlForDevice(), ware.password());
                    return;
                }
                Downloads.Task task = taskForUrl(ware.urlForDevice());
                if (task == null) {
                    task = Downloads.add(DownloadActivity.this, ware.name(DownloadActivity.this),
                            L10n.tr(DownloadActivity.this, "插件 · v", "外掛 · v", "Plugin · v") + ware.latestName, ware.urlForDevice(), ware.pkgForDevice());
                }
                if (task == null) return;
                if (task.state == Downloads.STATE_DONE) {
                    if (Downloads.isPackage(DownloadActivity.this, task)) Downloads.install(DownloadActivity.this, task);
                    else if (!Downloads.openExternal(DownloadActivity.this, task))
                        Toast.makeText(DownloadActivity.this, L10n.tr(DownloadActivity.this, "没有能打开这个文件的应用", "沒有能開啟這個檔案的應用", "No app can open this file"), Toast.LENGTH_SHORT).show();
                }
                else if (task.state == Downloads.STATE_RUNNING) Downloads.pause(task.id);
                else Downloads.resume(DownloadActivity.this, task.id);
                renderTasks();
                renderPlugins();
            }
        });
        return b;
    }

    private Downloads.Task taskForUrl(String url) {
        if (url == null) return null;
        for (Downloads.Task t : Downloads.all()) if (url.equals(t.url)) return t;
        return null;
    }

    private void renderTasks() {
        if (taskList == null) return;
        List<Downloads.Task> tasks = Downloads.all();
        Collections.sort(tasks, new Comparator<Downloads.Task>() {
            @Override public int compare(Downloads.Task a, Downloads.Task b) {
                return Long.compare(b.updated, a.updated);
            }
        });
        taskList.removeAllViews();
        LinearLayout leftCol = null, rightCol = null;
        if (cfg.twoPane) {
            leftCol = Ui.col(this);
            rightCol = Ui.col(this);
            taskList.addView(leftCol, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            taskList.addView(Ui.hspacer(this, 10));
            taskList.addView(rightCol, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        if (count != null) {
            count.setText(tasks.isEmpty() ? L10n.tr(DownloadActivity.this, "暂无下载任务 · 长按任务可重下或删除", "暫無下載任務 · 長按任務可重新下載或刪除", "No downloads · long-press a task to retry or delete")
                    : tasks.size() + L10n.tr(DownloadActivity.this, " 个任务 · 点 ⋮ 或长按可重下 / 删除", " 個任務 · 點 ⋮ 或長按可重新下載 / 刪除", " tasks · tap ⋮ or long-press to retry / delete"));
        }
        if (tasks.isEmpty()) {
            TextView empty = Ui.tv(this, L10n.tr(DownloadActivity.this, "暂无下载任务", "暫無下載任務", "No downloads"), 12.5f, p.textSub);
            empty.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 4));
            taskList.addView(empty);
            return;
        }
        for (int i = 0; i < tasks.size(); i++) {
            final Downloads.Task t = tasks.get(i);
            LinearLayout card = Pages.card(this, p);
            if (t.id.equals(Downloads.lastDoneId)) {
                card.setBackground(Ui.bgStroke(this, p.surfaceAlt, 16, p.primary, 2));
            }
            card.setPadding(Ui.dp(this, 12), Ui.dp(this, 10),
                    Ui.dp(this, 12), Ui.dp(this, 10));

            LinearLayout head = Ui.row(this);
            head.setGravity(Gravity.CENTER_VERTICAL);
            ImageView icon = new ImageView(this);
            icon.setImageResource(iconFor(t));
            head.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 34), Ui.dp(this, 34)));
            head.addView(Ui.hspacer(this, 10));
            LinearLayout info = Ui.col(this);
            info.addView(Ui.tv(this, t.title, 14, p.text, true));
            info.addView(Ui.tv(this, t.sub == null ? "" : t.sub, 10.5f, p.textSub));
            head.addView(info, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView more = Ui.tv(this, "⋮", 20, p.textSub, true);
            more.setGravity(Gravity.CENTER);
            more.setPadding(Ui.dp(this, 12), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4));
            more.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { taskMenu(t); }
            });
            head.addView(more);
            card.addView(head);

            ProgressBar bar = new ProgressBar(this, null,
                    android.R.attr.progressBarStyleHorizontal);
            bar.setMax(100);
            bar.setProgress(t.percent());
            bar.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 2));
            try { bar.getProgressDrawable().setTint(p.primary); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "DownloadActivity"); }
            card.addView(bar, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 7)));

            LinearLayout foot = Ui.row(this);
            foot.setGravity(Gravity.CENTER_VERTICAL);
            TextView state = Ui.tv(this, Downloads.status(t), 11.5f, p.textSub);
            foot.addView(state, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            foot.addView(taskButton(t));
            card.addView(foot);

            // 长按放在整张卡和标题区上，触发面积比只挂一个角大得多。
            View.OnLongClickListener menu = new View.OnLongClickListener() {
                @Override public boolean onLongClick(View v) {
                    taskMenu(t);
                    return true;
                }
            };
            card.setOnLongClickListener(menu);
            head.setOnLongClickListener(menu);
            info.setOnLongClickListener(menu);
            state.setOnLongClickListener(menu);

            if (cfg.twoPane) {
                LinearLayout target = i % 2 == 0 ? leftCol : rightCol;
                target.addView(card);
                target.addView(Ui.spacer(this, 7));
            } else {
                taskList.addView(card);
                taskList.addView(Ui.spacer(this, 7));
            }
        }
    }

    private TextView taskButton(final Downloads.Task t) {
        String label;
        final boolean pkg = t.state == Downloads.STATE_DONE && Downloads.isPackage(this, t);
        if (t.state == Downloads.STATE_RUNNING) label = L10n.tr(DownloadActivity.this, "暂停", "暫停", "Pause");
        else if (t.state == Downloads.STATE_DONE) label = pkg
                ? L10n.tr(DownloadActivity.this, "安装", "安裝", "Install")
                : L10n.tr(DownloadActivity.this, "外部打开", "外部開啟", "Open with");
        else if (t.state == Downloads.STATE_PAUSED || t.state == Downloads.STATE_FAILED) label = L10n.tr(DownloadActivity.this, "继续", "繼續", "Resume");
        else label = L10n.tr(DownloadActivity.this, "开始", "開始", "Start");
        TextView b = Ui.tv(this, label, 12, p.primary, true);
        b.setGravity(Gravity.CENTER);
        b.setBackground(Ui.bg(this, p.surfaceAlt, 10));
        b.setPadding(Ui.dp(this, 11), Ui.dp(this, 6), Ui.dp(this, 11), Ui.dp(this, 6));
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (t.state == Downloads.STATE_RUNNING) Downloads.pause(t.id);
                else if (t.state == Downloads.STATE_DONE) {
                    if (Downloads.isPackage(DownloadActivity.this, t)) {
                        if (!Downloads.install(DownloadActivity.this, t)) {
                            Toast.makeText(DownloadActivity.this, L10n.tr(DownloadActivity.this, "安装包不存在或已损坏", "安裝包不存在或已損壞", "The package is missing or corrupted"),
                                    Toast.LENGTH_SHORT).show();
                        }
                    }
                    else if (!Downloads.openExternal(DownloadActivity.this, t)) {
                        Toast.makeText(DownloadActivity.this, L10n.tr(DownloadActivity.this, "没有能打开这个文件的应用", "沒有能開啟這個檔案的應用", "No app can open this file"),
                                Toast.LENGTH_SHORT).show();
                    }
                } else Downloads.resume(DownloadActivity.this, t.id);
                renderTasks();
            }
        });
        return b;
    }

    private void taskMenu(final Downloads.Task t) {
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, t.title));
        body.addView(Sheet.note(this, p, Downloads.status(t)));
        final android.app.Dialog[] holder = new android.app.Dialog[1];
        final View.OnClickListener dismiss = new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
            }
        };

        // 1、2 任何状态都显示；3 只在下载完成后显示。
        LinearLayout restart = Sheet.row(this, p,
                L10n.tr(DownloadActivity.this, "1. 重新下载（删除旧进度，从头开始）", "1. 重新下載（刪除舊進度，從頭開始）", "1. Download again (discard old progress)"), null, p.primary);
        restart.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Downloads.restart(DownloadActivity.this, t.id);
                dismiss.onClick(v);
                renderTasks();
                renderPlugins();
            }
        });
        body.addView(restart);

        LinearLayout delete = Sheet.row(this, p,
                L10n.tr(DownloadActivity.this, "2. 删除任务并删除已下载内容", "2. 刪除任務並刪除已下載內容", "2. Delete the task and downloaded data"), null, p.text);
        delete.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Downloads.delete(DownloadActivity.this, t.id);
                dismiss.onClick(v);
                renderTasks();
                renderPlugins();
            }
        });
        body.addView(delete);

        if (t.state == Downloads.STATE_DONE) {
            LinearLayout keep = Sheet.row(this, p,
                    L10n.tr(DownloadActivity.this, "3. 删除任务记录（保留已下载文件）", "3. 刪除任務記錄（保留已下載檔案）", "3. Delete the task record (keep downloaded file)"), null, p.primary);
            keep.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Downloads.forget(t.id);
                    dismiss.onClick(v);
                    renderTasks();
                    renderPlugins();
                }
            });
            body.addView(keep);
        }

        LinearLayout cancel = Sheet.row(this, p, L10n.tr(DownloadActivity.this, "取消", "取消", "Cancel"), null, p.textSub);
        cancel.setOnClickListener(dismiss);
        body.addView(cancel);
        holder[0] = Sheet.show(this, p, body);
    }

    private int iconFor(Downloads.Task t) {
        if (t.pkg != null) {
            for (PluginWare.Item it : PluginWare.all()) {
                if (t.pkg.equals(it.pkgForDevice())) return it.iconRes;
            }
        }
        return R.drawable.ic_nav_plug;
    }
}
