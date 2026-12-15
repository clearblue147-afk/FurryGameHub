package com.inkshelf.reader;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONArray;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** 仓库列表 / 详情；内容直接显示，也保留手输地址。 */
public class RepoActivity extends Activity {
    private Palette p;
    private String detailUrl;
    private LinearLayout body;
    private TextView loading;
    private LinearLayout extList;
    private String query = "";
    private int sortMode;
    private boolean onlyUpdates;
    private String langFilter = "";
    private boolean hideNsfw;
    private boolean selectMode;
    private int visibleLimit = 80;
    private Dialog batchDialog;
    private ProgressBar batchBar;
    private TextView batchTitle;
    private TextView batchMsg;
    private int batchTotal;
    private boolean batchPaused;
    private boolean batchCancelled;
    private TextView batchPauseBtn;
    private boolean batchAwaiting;
    private java.util.List<Store.Ext> batchQueue;
    private int batchIndex;
    private int batchWaitTicks;
    private boolean batchResumed;
    private final java.util.Set<String> selectedPkgs = new java.util.HashSet<>();
    private LinearLayout bulkBar;
    private static final int REQ_EXPORT = 3201;
    private static final int REQ_IMPORT = 3202;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        
        SpringStyle.install(this);
p = Palette.of(this);
        getWindow().setStatusBarColor(p.bg);
        getWindow().setNavigationBarColor(p.bg);
        getWindow().getDecorView().setSystemUiVisibility(p.dark ? 0
                : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        detailUrl = getIntent().getStringExtra("url");
        hideNsfw = !Store.allowNsfw(this);
        buildShell();
        if (detailUrl != null) showDetail(Store.repo(this, detailUrl), false, null);
        else showList();
    }

    private void buildShell() {
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setBackgroundColor(p.bg);
        int status = getResources().getIdentifier("status_bar_height", "dimen", "android");
        root.setPadding(0, status > 0 ? getResources().getDimensionPixelSize(status) : Ui.dp(this, 24), 0, 0);
        setContentView(root);
        LinearLayout head = Ui.row(this); head.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 10));
        TextView back = Ui.tv(this, "‹", 30, p.primary, true); back.setGravity(Gravity.CENTER);
        back.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40)));
        back.setOnClickListener(v -> finish());
        head.addView(back);
        head.addView(Ui.hspacer(this, 6));
        root.addView(head);
        ScrollView sv = new ScrollView(this); sv.setFillViewport(true); sv.setBackgroundColor(p.bg);
        body = Ui.col(this); body.setPadding(Ui.dp(this, 18), 0, Ui.dp(this, 18), Ui.dp(this, 28));
        sv.addView(body, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
    }

    private void clear() { body.removeAllViews(); }

    private TextView action(String s, int fill, int color, View.OnClickListener l) {
        TextView t = Ui.button(this, p, s, fill, color, 13);
        t.setPadding(Ui.dp(this, 14), 0, Ui.dp(this, 14), 0);
        t.setOnClickListener(l); return t;
    }

    private void showList() {
        clear(); detailUrl = null;
        LinearLayout head = Ui.row(this);
        LinearLayout t = Ui.col(this);
        t.addView(Ui.tv(this, "扩展仓库", 24, p.text, true));
        t.addView(Ui.tv(this, "index.json 实时拉取 · 内容直接显示", 11, p.textSub));
        head.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(action("添加", p.primary, p.onPrimary, v -> addDialog()));
        body.addView(head);
        body.addView(Ui.spacer(this, 8));
        LinearLayout tools = Ui.row(this);
        tools.addView(action("刷新全部", p.surfaceAlt, p.text, v -> refreshAll()));
        tools.addView(Ui.hspacer(this, 6));
        tools.addView(action("导出", p.surfaceAlt, p.text, v -> exportRepos()));
        tools.addView(Ui.hspacer(this, 6));
        tools.addView(action("导入", p.surfaceAlt, p.text, v -> importRepos()));
        body.addView(tools);
        body.addView(Ui.spacer(this, 10));

        List<Store.Repo> repos = Store.repos(this);
        java.util.Collections.sort(repos, (a, b) -> {
            if (a.priority != b.priority) return Integer.compare(b.priority, a.priority);
            return a.name.compareToIgnoreCase(b.name);
        });
        if (repos.isEmpty()) {
            LinearLayout empty = card();
            empty.addView(Ui.tv(this, "仓库列表为空", 17, p.text, true));
            empty.addView(Ui.tv(this, "墨阁不内置任何默认图源或站点。手动输入一个 index.json 地址，或从剪贴板识别。", 12, p.textSub));
            empty.addView(Ui.spacer(this, 10));
            empty.addView(action("手输地址", p.primary, p.onPrimary, v -> addDialog()));
            empty.addView(Ui.spacer(this, 8));
            empty.addView(action("从剪贴板识别", p.surfaceAlt, p.text, v -> fromClipboard()));
            body.addView(empty);
            return;
        }
        for (Store.Repo r : repos) {
            LinearLayout card = card();
            LinearLayout row = Ui.row(this);
            LinearLayout info = Ui.col(this);
            info.addView(Ui.tv(this, r.name, 16, p.text, true));
            info.addView(Ui.tv(this, r.url, 10.5f, p.textSub));
            int installed = 0, updatable = 0;
            for (Store.Ext e : r.exts) {
                int code = installedCode(e.pkg);
                if (code > 0) installed++;
                if (code > 0 && code < e.code) updatable++;
            }
            info.addView(Ui.tv(this, (r.enabled ? "已启用" : "已停用") + (r.priority > 0 ? " · 置顶" : "")
                    + " · " + r.exts.size() + " 个扩展 · 已装 " + installed + (updatable > 0 ? " · " + updatable + " 可更新" : ""), 10.5f, p.textSub));
            info.addView(Ui.tv(this, (r.synced > 0
                    ? "同步于 " + new SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(new Date(r.synced)) : "尚未同步")
                    + (r.fingerprint.length() > 0 ? " · 指纹已绑定" : " · 未提供指纹"), 10.5f,
                    r.fingerprint.length() > 0 ? p.primary : p.warn));
            row.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(Ui.tv(this, "›", 24, p.primary, true));
            card.addView(row);
            card.setOnClickListener(v -> showDetail(r, false, null));
            card.setOnLongClickListener(v -> { repoMenu(r); return true; });
            body.addView(card);
            body.addView(Ui.spacer(this, 10));
        }
    }

    private void repoMenu(Store.Repo r) {
        new TrAlertDialogBuilder(this).setTitle(r.name)
                .setItems(new String[]{"查看扩展", "刷新", r.enabled ? "停用仓库" : "启用仓库",
                        "置顶", "复制地址", "删除仓库"}, (d, w) -> {
                    if (w == 0) showDetail(r, false, null);
                    else if (w == 1) fetch(r.url);
                    else if (w == 2) { r.enabled = !r.enabled; Store.saveRepo(this, r); showList(); }
                    else if (w == 3) { r.priority = r.priority > 0 ? 0 : 1000 + (int)(System.currentTimeMillis() / 1000 % 1000); Store.saveRepo(this, r); showList(); }
                    else if (w == 4) copy(r.url);
                    else new TrAlertDialogBuilder(this).setMessage("已安装扩展仍保留；只删除这个仓库来源。")
                            .setPositiveButton("删除", (dd, ww) -> { Store.removeRepo(this, r.url); showList(); })
                            .setNegativeButton("取消", null).show();
                }).show();
    }

    private void refreshAll() {
        List<Store.Repo> repos = Store.repos(this);
        java.util.List<Store.Repo> enabled = new java.util.ArrayList<>();
        for (Store.Repo r : repos) if (r.enabled) enabled.add(r);
        if (enabled.isEmpty()) { Tr.toast(this, "没有启用的仓库", Toast.LENGTH_SHORT).show(); return; }
        final java.util.concurrent.atomic.AtomicInteger left = new java.util.concurrent.atomic.AtomicInteger(enabled.size());
        Tr.toast(this, "正在刷新 " + enabled.size() + " 个仓库", Toast.LENGTH_SHORT).show();
        for (Store.Repo r : enabled) {
            RepoClient.fetch(this, r.url, (repo, error, offline) -> {
                if (left.decrementAndGet() == 0) runOnUiThread(this::showList);
            });
        }
    }

    private void exportRepos() {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/json");
        i.putExtra(Intent.EXTRA_TITLE, "inkshelf-repos.json");
        startActivityForResult(i, REQ_EXPORT);
    }

    private void importRepos() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/json");
        startActivityForResult(i, REQ_IMPORT);
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null || data.getData() == null) return;
        try {
            if (req == REQ_EXPORT) {
                java.io.OutputStream out = getContentResolver().openOutputStream(data.getData());
                out.write(Store.reposJson(this).getBytes("UTF-8")); out.close();
                Tr.toast(this, "仓库列表已导出", Toast.LENGTH_SHORT).show();
            } else if (req == REQ_IMPORT) {
                java.io.BufferedReader br = new java.io.BufferedReader(new java.io.InputStreamReader(
                        getContentResolver().openInputStream(data.getData()), "UTF-8"));
                StringBuilder b = new StringBuilder(); String line;
                while ((line = br.readLine()) != null) b.append(line).append('\n');
                br.close();
                Store.mergeRepos(this, new JSONArray(b.toString()));
                showList();
                Tr.toast(this, "仓库列表已导入", Toast.LENGTH_SHORT).show();
            }
        } catch (Throwable t) {
            Tr.toast(this, "文件处理失败：" + t.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void showDetail(Store.Repo r, boolean offline, String error) {
        if (r != null && r.synced == 0 && r.exts.isEmpty()) {
            // 官方仓库首次打开自动同步：1,700+ 扩展、两万余图源一次拉取。
            fetch(r.url);
            return;
        }
        clear(); detailUrl = r == null ? null : r.url;
        LinearLayout head = Ui.row(this);
        LinearLayout t = Ui.col(this);
        t.addView(Ui.tv(this, r == null ? "仓库详情" : r.name, 23, p.text, true));
        if (r != null) t.addView(Ui.tv(this, r.url, 10.5f, p.textSub));
        head.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(action("刷新", p.primary, p.onPrimary, v -> { if (r != null) fetch(r.url); }));
        head.addView(Ui.hspacer(this, 6));
        head.addView(action("全部安装", p.surfaceAlt, p.text, v -> { if (r != null) installAll(r); }));
        body.addView(head);
        body.addView(Ui.spacer(this, 10));

        if (r != null) {
            LinearLayout info = card();
            info.addView(Ui.tv(this, "签名指纹", 12, p.text, true));
            TextView fp = Ui.tv(this, r.fingerprint.length() == 0 ? "仓库未提供指纹；安装时只能校验 APK 自身，无法强绑定来源。" : r.fingerprint,
                    10.5f, r.fingerprint.length() == 0 ? p.warn : p.textSub, false);
            fp.setOnClickListener(v -> { if (r.fingerprint.length() > 0) copy(r.fingerprint); });
            info.addView(fp);
            info.addView(Ui.spacer(this, 8));
            int sourceTotal = 0;
            for (Store.Ext e : r.exts) sourceTotal += e.sources.size();
            info.addView(Ui.tv(this, "最后同步 " + (r.synced > 0
                    ? new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA).format(new Date(r.synced)) : "尚未同步")
                    + " · " + r.exts.size() + " 个扩展 · " + sourceTotal + " 个图源", 10.5f, p.textSub));
            body.addView(info);
            body.addView(Ui.spacer(this, 10));
        }
        if (offline) body.addView(note("离线缓存：网络请求失败，以下内容是上次同步结果。"));
        if (error != null) body.addView(note("错误：" + error));
        if (r == null) {
            body.addView(note("仓库还没有内容。返回列表重试，或检查 index.json 地址。"));
            return;
        }
        if (r.exts.isEmpty()) {
            body.addView(note("这个仓库的 index.json 里没有可识别扩展。"));
            return;
        }
        EditText search = new TrEditText(this);
        search.setHint("搜索扩展名 / 包名 / 图源");
        search.setSingleLine(true);
        search.setText(query);
        search.setTextColor(p.text); search.setHintTextColor(p.textSub);
        search.setBackground(Ui.bg(this, p.surfaceAlt, 10));
        search.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
        search.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) { query = s.toString().trim().toLowerCase(); visibleLimit = 80; renderExtList(r); }
            public void afterTextChanged(android.text.Editable e) {}
        });
        body.addView(search);
        LinearLayout tools = Ui.row(this);
        tools.setPadding(0, Ui.dp(this, 6), 0, 0);
        TextView only = Ui.chip(this, p, "只看可更新", onlyUpdates);
        only.setOnClickListener(v -> { onlyUpdates = !onlyUpdates; only.setBackground(Ui.bg(this, onlyUpdates ? p.primary : p.surfaceAlt, 12)); only.setTextColor(onlyUpdates ? p.onPrimary : p.text); renderExtList(r); });
        tools.addView(only);
        tools.addView(Ui.hspacer(this, 6));
        TextView sort = Ui.chip(this, p, sortLabel(), false);
        sort.setOnClickListener(v -> { sortMode = (sortMode + 1) % 3; sort.setText(sortLabel()); renderExtList(r); });
        tools.addView(sort);
        tools.addView(Ui.hspacer(this, 6));
        TextView lang = Ui.chip(this, p, langFilter.length() == 0 ? "语言" : langFilter, false);
        lang.setOnClickListener(v -> langDialog(r, lang));
        tools.addView(lang);
        tools.addView(Ui.hspacer(this, 6));
        boolean globalNsfw = Store.allowNsfw(this);
        TextView nsfw = Ui.chip(this, p, !globalNsfw ? "全局隐藏18+" : (hideNsfw ? "隐藏18+" : "含18+"), hideNsfw || !globalNsfw);
        nsfw.setOnClickListener(v -> {
            if (!Store.allowNsfw(this)) {
                Tr.toast(this, "18+ 内容已在设置里全局关闭", Toast.LENGTH_SHORT).show();
                startActivity(new Intent(this, SettingsActivity.class));
                return;
            }
            hideNsfw = !hideNsfw; nsfw.setText(hideNsfw ? "隐藏18+" : "含18+");
            nsfw.setBackground(Ui.bg(this, hideNsfw ? p.primary : p.surfaceAlt, 12));
            nsfw.setTextColor(hideNsfw ? p.onPrimary : p.text);
            renderExtList(r);
        });
        tools.addView(nsfw);
        tools.addView(Ui.hspacer(this, 1), new LinearLayout.LayoutParams(0, 1, 1f));
        tools.addView(Ui.tv(this, r.exts.size() + " 个", 10.5f, p.textSub));
        body.addView(tools);
        body.addView(Ui.spacer(this, 6));
        extList = Ui.col(this);
        body.addView(extList);
        bulkBar = Ui.col(this);
        body.addView(bulkBar);
        renderExtList(r);
    }

    private void langDialog(Store.Repo r, TextView chip) {
        java.util.LinkedHashSet<String> set = new java.util.LinkedHashSet<>();
        for (Store.Ext e : r.exts) if (e.lang != null && e.lang.length() > 0) set.add(e.lang);
        String[] items = new String[set.size() + 1];
        items[0] = "全部语言";
        int i = 1;
        for (String s : set) items[i++] = s;
        new TrAlertDialogBuilder(this).setTitle("按语言筛选")
                .setItems(items, (d, w) -> {
                    langFilter = w == 0 ? "" : items[w];
                    chip.setText(langFilter.length() == 0 ? "语言" : langFilter);
                    renderExtList(r);
                }).show();
    }

    private String sortLabel() {
        return sortMode == 0 ? "按名称" : sortMode == 1 ? "按版本" : "按体积";
    }

    private void renderExtList(Store.Repo r) {
        if (extList == null) return;
        extList.removeAllViews();
        java.util.ArrayList<Store.Ext> list = new java.util.ArrayList<>();
        for (Store.Ext e : r.exts) {
            String hay = (e.name + " " + e.pkg + " " + TextUtils.join(" ", e.sources)).toLowerCase();
            if (query.length() > 0 && !hay.contains(query)) continue;
            if (onlyUpdates && installedCode(e.pkg) >= e.code) continue;
            if (hideNsfw && e.nsfw > 0) continue;
            if (langFilter.length() > 0 && !langFilter.equalsIgnoreCase(e.lang)) continue;
            list.add(e);
        }
        if (sortMode == 0) java.util.Collections.sort(list, (a, b) -> a.name.compareToIgnoreCase(b.name));
        else if (sortMode == 1) java.util.Collections.sort(list, (a, b) -> Integer.compare(b.code, a.code));
        else java.util.Collections.sort(list, (a, b) -> Long.compare(b.size, a.size));
        if (list.isEmpty()) extList.addView(note(query.length() > 0 ? "没有匹配的扩展。" : "没有可更新的扩展。"));
        else {
            int shown = 0;
            for (Store.Ext e : list) {
                if (shown++ >= visibleLimit) break;
                extList.addView(extCard(r, e));
            }
            if (list.size() > visibleLimit) {
                int remain = list.size() - visibleLimit;
                TextView more = action("显示更多（剩余 " + remain + "）", p.surfaceAlt, p.text, v -> {
                    visibleLimit += 80;
                    renderExtList(r);
                });
                extList.addView(more);
            }
        }
        renderBulk(r);
    }

    private View extCard(Store.Repo r, Store.Ext e) {
        LinearLayout card = card();
        LinearLayout row = Ui.row(this);
        if (selectMode) {
            CheckBox cb = new TrCheckBox(this);
            cb.setChecked(selectedPkgs.contains(e.pkg));
            cb.setButtonTintList(android.content.res.ColorStateList.valueOf(p.primary));
            cb.setOnCheckedChangeListener((b, checked) -> {
                if (checked) selectedPkgs.add(e.pkg); else selectedPkgs.remove(e.pkg);
                renderBulk(r);
            });
            row.addView(cb, new LinearLayout.LayoutParams(Ui.dp(this, 36), ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        ImageView icon = new ImageView(this);
        icon.setBackgroundColor(p.surfaceAlt);
        ImageLoader.load(this, icon, e.icon, p.surfaceAlt);
        row.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));
        row.addView(Ui.hspacer(this, 10));
        LinearLayout info = Ui.col(this);
        info.addView(Ui.tv(this, e.name, 15, p.text, true));
        info.addView(Ui.tv(this, e.pkg, 10, p.textSub));
        info.addView(Ui.tv(this, e.lang + " · " + e.version + " (" + e.code + ")"
                + (e.nsfw > 0 ? " · 18+" : " · 安全") + (e.size > 0 ? " · " + (e.size / 1024) + " KB" : ""),
                10.5f, p.textSub));
        row.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        int code = installedCode(e.pkg);
        java.io.File cachedApk = new java.io.File(getCacheDir(), "ext/" + e.pkg + "-" + e.code + ".apk");
        String state = code > 0 ? (code < e.code ? "可更新" : "已安装")
                : (cachedApk.isFile() ? "已下载" : "未安装");
        TextView badge = Ui.tv(this, state, 10, code < e.code ? p.primary : p.textSub, true);
        row.addView(badge);
        card.addView(row);
        if (!e.sources.isEmpty()) {
            card.addView(Ui.spacer(this, 6));
            card.addView(Ui.tv(this, "图源：" + TextUtils.join(" / ", e.sources), 10.5f, p.textSub));
        }
        if (!selectMode) {
            card.addView(Ui.spacer(this, 8));
            LinearLayout btns = Ui.row(this);
            String installLabel = code > 0 ? (code < e.code ? "更新" : "重新安装")
                    : (cachedApk.isFile() ? "继续安装" : "安装");
            TextView install = action(installLabel,
                    code <= 0 || code < e.code ? p.primary : p.surfaceAlt,
                    code <= 0 || code < e.code ? p.onPrimary : p.text, v -> confirmInstall(e));
            btns.addView(install, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            btns.addView(Ui.hspacer(this, 8));
            TextView details = action("详情", p.surfaceAlt, p.text, v -> extDetails(r, e));
            btns.addView(details, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            card.addView(btns);
        } else {
            card.setOnClickListener(v -> {
                if (selectedPkgs.contains(e.pkg)) selectedPkgs.remove(e.pkg);
                else selectedPkgs.add(e.pkg);
                renderExtList(r);
            });
        }
        card.setOnLongClickListener(v -> {
            if (!selectMode) {
                selectMode = true; selectedPkgs.clear(); selectedPkgs.add(e.pkg); renderExtList(r);
            }
            return true;
        });
        if (selectMode && selectedPkgs.contains(e.pkg)) card.setBackground(Ui.strokeBg(this, p.surface, p.primary, 16, 2f));
        return card;
    }

    private void renderBulk(final Store.Repo r) {
        if (bulkBar == null) return;
        bulkBar.removeAllViews();
        if (!selectMode) return;
        LinearLayout bar = Ui.row(this);
        bar.setPadding(Ui.dp(this, 12), Ui.dp(this, 9), Ui.dp(this, 12), Ui.dp(this, 9));
        bar.setBackground(Ui.bg(this, p.surfaceAlt, 14));
        TextView all = action(selectedPkgs.isEmpty() ? "全选" : "清空", p.surface, p.text, v -> {
            if (selectedPkgs.isEmpty()) for (Store.Ext e : r.exts) {
                if (!hideNsfw || e.nsfw <= 0) selectedPkgs.add(e.pkg);
            }
            else selectedPkgs.clear();
            renderExtList(r);
        });
        bar.addView(all);
        bar.addView(Ui.hspacer(this, 8));
        bar.addView(Ui.tv(this, "已选 " + selectedPkgs.size(), 11, p.textSub, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView go = action("安装选中", p.primary, p.onPrimary, v -> installSelected(r));
        bar.addView(go);
        bar.addView(Ui.hspacer(this, 8));
        bar.addView(action("退出", p.surface, p.text, v -> { selectMode = false; selectedPkgs.clear(); renderExtList(r); }));
        bulkBar.addView(bar);
    }

    private void installSelected(final Store.Repo r) {
        java.util.List<Store.Ext> queue = new java.util.ArrayList<>();
        for (Store.Ext e : r.exts) {
            if (!selectedPkgs.contains(e.pkg)) continue;
            if (!Store.allowNsfw(this) && e.nsfw > 0) continue;
            int code = installedCode(e.pkg);
            if (code <= 0 || code < e.code) queue.add(e);
        }
        if (queue.isEmpty()) { Tr.toast(this, "选中的扩展都已是最新版本", Toast.LENGTH_SHORT).show(); return; }
        new TrAlertDialogBuilder(this).setTitle("安装选中")
                .setMessage("将下载 " + queue.size() + " 个扩展，全部下载进度会合并成一条进度条；系统安装确认仍需逐个点“安装”。")
                .setPositiveButton("开始", (d, w) -> startBatch(queue)).setNegativeButton("取消", null).show();
    }

    /** 仓库详情批量安装：只处理未安装/可更新的扩展，逐个走系统安装器。 */
    private boolean ensureInstallPermission() {
        if (Build.VERSION.SDK_INT < 26) return true;
        try { if (getPackageManager().canRequestPackageInstalls()) return true; } catch (Throwable ignored) {}
        new TrAlertDialogBuilder(this).setTitle("需要“安装未知应用”权限")
                .setMessage("安装扩展必须允许墨阁安装未知应用。没有这个权限，系统会拒绝启动安装器。\n\n去授权页打开“允许安装未知应用”，再回来安装。")
                .setPositiveButton("去授权", (d, w) -> {
                    try {
                        startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                android.net.Uri.parse("package:" + getPackageName())));
                    } catch (Throwable t) { startActivity(new Intent(this, PermissionsActivity.class)); }
                })
                .setNeutralButton("查看全部权限", (d, w) -> startActivity(new Intent(this, PermissionsActivity.class)))
                .setNegativeButton("取消", null).show();
        return false;
    }

    private void installAll(final Store.Repo r) {
        final java.util.List<Store.Ext> queue = new java.util.ArrayList<>();
        boolean allowNsfw = Store.allowNsfw(this);
        for (Store.Ext e : r.exts) {
            if (e.nsfw > 0 && (hideNsfw || !allowNsfw)) continue;
            int code = installedCode(e.pkg);
            if (code <= 0 || code < e.code) queue.add(e);
        }
        if (queue.isEmpty()) { Tr.toast(this, "没有需要安装的扩展", Toast.LENGTH_SHORT).show(); return; }
        if (!ensureInstallPermission()) return;
        new TrAlertDialogBuilder(this).setTitle("批量安装")
                .setMessage("将下载 " + queue.size() + " 个扩展，全部进度合并成一条；系统安装确认仍需逐个点“安装”。")
                .setPositiveButton("开始", (d, w) -> startBatch(queue)).setNegativeButton("取消", null).show();
    }

    /** 一个总进度条承载整批下载，实时显示当前扩展名与第几个。 */
    private void startBatch(final java.util.List<Store.Ext> queue) {
        if (!ensureInstallPermission()) return;
        ExtInstaller.abandonSessions(this);
        batchTotal = Math.max(1, queue.size());
        batchPaused = false;
        batchCancelled = false;
        batchAwaiting = false;
        batchResumed = false;
        batchQueue = queue;
        batchIndex = 0;
        batchWaitTicks = 0;
        LinearLayout box = Ui.col(this);
        box.setPadding(Ui.dp(this, 20), Ui.dp(this, 18), Ui.dp(this, 20), Ui.dp(this, 14));
        box.setBackground(Ui.bg(this, p.surface, 24));
        batchTitle = Ui.tv(this, "正在下载扩展", 18, p.text, true);
        batchMsg = Ui.tv(this, "0 / " + queue.size() + " 个 · 准备连接", 11.5f, p.textSub);
        batchBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        batchBar.setMax(100);
        batchBar.setProgress(0);
        batchBar.setProgressTintList(android.content.res.ColorStateList.valueOf(p.primary));
        batchBar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(p.surfaceAlt));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 8));
        blp.topMargin = Ui.dp(this, 14);
        box.addView(batchTitle);
        box.addView(batchBar, blp);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.topMargin = Ui.dp(this, 10);
        box.addView(batchMsg, mlp);

        LinearLayout actions = Ui.row(this);
        actions.setPadding(0, Ui.dp(this, 8), 0, 0);
        batchPauseBtn = Ui.button(this, p, "暂停", p.surfaceAlt, p.text, 13);
        batchPauseBtn.setOnClickListener(v -> {
            batchPaused = !batchPaused;
            batchPauseBtn.setText(batchPaused ? "继续" : "暂停");
            if (batchMsg != null) batchMsg.setText(batchPaused ? "已暂停，当前任务完成后停住" : "继续下载…");
        });
        actions.addView(batchPauseBtn, new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1f));
        actions.addView(Ui.hspacer(this, 8));
        TextView cancel = Ui.button(this, p, "取消", p.surfaceAlt, p.danger, 13);
        cancel.setOnClickListener(v -> {
            batchCancelled = true;
            ExtInstaller.cancelAll();
            if (batchDialog != null) batchDialog.dismiss();
            batchDialog = null;
            Tr.toast(this, "已取消批量下载", Toast.LENGTH_SHORT).show();
        });
        actions.addView(cancel, new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1f));
        box.addView(actions);

        batchDialog = new Dialog(this, R.style.Theme_InkShelf_Dialog);
        batchDialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        batchDialog.setContentView(box);
        batchDialog.setCancelable(false);
        android.view.Window w = batchDialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
            w.setLayout((int)(getResources().getDisplayMetrics().widthPixels * 0.90f), ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.CENTER);
            w.setDimAmount(0.55f);
            w.addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.setWindowAnimations(R.style.InkDialogAnimation);
        }
        batchDialog.show();
        installNext(queue, 0);
    }

    private void installNext(final java.util.List<Store.Ext> queue, final int index) {
        if (isFinishing() || batchCancelled) return;
        if (batchPaused && index < queue.size()) {
            if (batchMsg != null) batchMsg.setText("已暂停 · 当前已完成 " + index + " / " + queue.size());
            if (batchDialog != null) batchDialog.getWindow().getDecorView().postDelayed(
                    () -> installNext(queue, index), 450);
            return;
        }
        if (index >= queue.size()) {
            if (batchBar != null) batchBar.setProgress(100);
            if (batchTitle != null) batchTitle.setText("下载任务完成");
            if (batchMsg != null) batchMsg.setText("已处理 " + queue.size() + " 个扩展；如系统仍弹出安装页，请确认最后几个。");
            if (batchDialog != null) batchDialog.getWindow().getDecorView().postDelayed(() -> {
                if (batchDialog != null) { batchDialog.dismiss(); batchDialog = null; }
                selectMode = false; selectedPkgs.clear();
                showDetail(Store.repo(this, detailUrl), false, null);
            }, 1200);
            return;
        }
        final Store.Ext e = queue.get(index);
        if (batchTitle != null) batchTitle.setText(e.name);
        if (batchMsg != null) batchMsg.setText("第 " + (index + 1) + " / " + queue.size() + " 个 · 准备连接");
        ExtInstaller.downloadAndInstall(this, e, (stage, percent, message) -> runOnUiThread(() -> {
            if (batchCancelled) return;
            if (batchBar != null) batchBar.setProgress(Math.min(99, (index * 100 + percent) / batchTotal));
            if (batchTitle != null) batchTitle.setText(e.name);
            if (batchMsg != null) batchMsg.setText("第 " + (index + 1) + " / " + queue.size() + " 个 · " + stage + " · " + message);
        }), (ok, message) -> runOnUiThread(() -> {
            if (batchCancelled) return;
            if (batchMsg != null) batchMsg.setText(ok ? "已提交安装 " + e.name + " · 等待系统确认" : "失败：" + message);
            if (batchBar != null) batchBar.setProgress(Math.min(100, ((index + 1) * 100) / batchTotal));
            if (ok) {
                batchAwaiting = true;
                batchQueue = queue;
                batchIndex = index + 1;
                if (batchMsg != null) batchMsg.setText("等待系统安装确认 · 第 " + (index + 1) + " / " + queue.size()
                        + " 个完成后自动继续");
                batchWaitTicks = 0;
                batchResumed = false;
                if (batchDialog != null) batchDialog.getWindow().getDecorView().postDelayed(
                        this::continueBatchAfterInstall, 1600);
            } else if (batchDialog != null) {
                batchDialog.getWindow().getDecorView().postDelayed(() -> installNext(queue, index + 1), 450);
            }
        }));
    }

    private void confirmInstall(final Store.Ext e) {
        if (!ensureInstallPermission()) return;
        String msg = "包名：" + e.pkg + "\n版本：" + e.version + " (" + e.code + ")\n"
                + "仓库指纹：" + (e.fingerprint.length() == 0 ? "未提供（无法强绑定）" : e.fingerprint)
                + "\n\n安装前会校验 APK 包名与签名。";
        new TrAlertDialogBuilder(this).setTitle("安装扩展").setMessage(msg)
                .setPositiveButton("下载并安装", (d, w) -> download(e))
                .setNegativeButton("取消", null).show();
    }

    private void download(final Store.Ext e) {
        final Dialog[] holder = new Dialog[1];
        LinearLayout box = Ui.col(this);
        box.setPadding(Ui.dp(this, 20), Ui.dp(this, 16), Ui.dp(this, 20), Ui.dp(this, 8));
        TextView title = Ui.tv(this, "准备下载", 15, p.text, true);
        ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        TextView msg = Ui.tv(this, "等待服务器…", 11, p.textSub);
        box.addView(title); box.addView(bar); box.addView(msg);
        AlertDialog d = new TrAlertDialogBuilder(this).setView(box).setCancelable(false)
                .setNegativeButton("取消", (x, w) -> {
                    ExtInstaller.cancelAll();
                    holder[0].dismiss();
                    Tr.toast(this, "已取消下载", Toast.LENGTH_SHORT).show();
                }).create();
        holder[0] = d; d.show();
        ExtInstaller.downloadAndInstall(this, e, (stage, percent, message) -> runOnUiThread(() -> {
            title.setText(stage); bar.setProgress(percent); msg.setText(message);
        }), (ok, message) -> runOnUiThread(() -> {
            if (holder[0] != null) holder[0].dismiss();
            Tr.toast(this, message, ok ? Toast.LENGTH_LONG : Toast.LENGTH_LONG).show();
            if (ok) { showDetail(Store.repo(this, detailUrl), false, null); }
        }));
    }

    private void extDetails(Store.Repo r, Store.Ext e) {
        String msg = e.name + "\n\n包名：" + e.pkg + "\n版本：" + e.version + " (" + e.code + ")\n语言：" + e.lang
                + "\n分级：" + (e.nsfw > 0 ? "18+" : "安全") + "\n大小：" + (e.size > 0 ? e.size / 1024 + " KB" : "未知")
                + "\n来源：" + r.name + "\n指纹：" + (e.fingerprint.length() == 0 ? "未提供" : e.fingerprint)
                + "\n图源：" + (e.sources.isEmpty() ? "未声明" : TextUtils.join(" / ", e.sources));
        AlertDialog.Builder builder = new TrAlertDialogBuilder(this).setTitle("扩展详情").setMessage(msg)
                .setPositiveButton("关闭", null)
                .setNeutralButton("应用信息", (x, w) -> appInfo(e.pkg));
        if (installedCode(e.pkg) > 0) builder.setNegativeButton("卸载", (x, w) -> uninstall(e));
        builder.show();
    }

    private void appInfo(String pkg) {
        try {
            startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    android.net.Uri.parse("package:" + pkg)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Throwable t) { Tr.toast(this, "无法打开应用信息", Toast.LENGTH_SHORT).show(); }
    }

    private void uninstall(Store.Ext e) {
        new TrAlertDialogBuilder(this).setTitle("卸载扩展")
                .setMessage("会移除 " + e.name + "；已下载的本地漫画不受影响。")
                .setPositiveButton("卸载", (d, w) -> {
                    try {
                        startActivity(new Intent(Intent.ACTION_DELETE, android.net.Uri.parse("package:" + e.pkg)));
                    } catch (Throwable t) { Tr.toast(this, "系统卸载器无法启动", Toast.LENGTH_SHORT).show(); }
                }).setNegativeButton("取消", null).show();
    }

    private int installedCode(String pkg) {
        try { return getPackageManager().getPackageInfo(pkg, 0).versionCode; } catch (Throwable t) { return 0; }
    }

    /** 等系统安装会话结束（用户确认或取消）再开下一个，避免 Too many active sessions。 */
    private void continueBatchAfterInstall() {
        if (!batchAwaiting || batchCancelled || isFinishing() || batchDialog == null) return;
        if (batchPaused) {
            if (batchMsg != null) batchMsg.setText("已暂停 · 当前已完成 " + batchIndex + " / " + batchTotal);
            return;
        }
        int active = ExtInstaller.activeSessions(this);
        boolean installed = false;
        try { installed = batchIndex > 0 && installedCode(batchQueue.get(batchIndex - 1).pkg) > 0; }
        catch (Throwable ignored) {}
        if (active > 0 && batchWaitTicks++ < 90) {
            if (batchMsg != null) batchMsg.setText("等待系统安装确认… · 还有 " + active + " 个安装会话");
            batchDialog.getWindow().getDecorView().postDelayed(this::continueBatchAfterInstall, 1000);
            return;
        }
        if (!installed && !batchResumed && batchWaitTicks++ < 90) {
            if (batchMsg != null) batchMsg.setText("等待系统安装确认…");
            batchDialog.getWindow().getDecorView().postDelayed(this::continueBatchAfterInstall, 1000);
            return;
        }
        if (active > 0) {
            ExtInstaller.abandonSessions(this);
            if (batchMsg != null) batchMsg.setText("安装确认超时，已清理挂起会话，继续下一个");
            batchDialog.getWindow().getDecorView().postDelayed(() -> installNext(batchQueue, batchIndex), 450);
            return;
        }
        batchAwaiting = false;
        if (!batchPaused) installNext(batchQueue, batchIndex);
    }

    private boolean firstResume = true;

    @Override protected void onResume() {
        super.onResume();
        if (firstResume) { firstResume = false; return; }
        if (batchAwaiting && batchDialog != null && !batchCancelled) {
            batchResumed = true;
            continueBatchAfterInstall();
            return;
        }
        if (detailUrl != null && !selectMode && batchDialog == null)
            showDetail(Store.repo(this, detailUrl), false, null);
    }

    private void addDialog() {
        LinearLayout box = Ui.col(this);
        box.setPadding(Ui.dp(this, 18), Ui.dp(this, 8), Ui.dp(this, 18), 0);
        EditText url = new TrEditText(this);
        url.setHint("https://example.com/index.json");
        url.setSingleLine(true);
        url.setTextColor(p.text); url.setHintTextColor(p.textSub);
        url.setBackground(Ui.bg(this, p.surfaceAlt, 10));
        url.setPadding(Ui.dp(this, 10), Ui.dp(this, 9), Ui.dp(this, 10), Ui.dp(this, 9));
        box.addView(Ui.tv(this, "仓库地址（必须指向 index.json）", 11, p.textSub));
        box.addView(url);
        box.addView(Ui.spacer(this, 6));
        box.addView(action("粘贴剪贴板", p.surfaceAlt, p.text, v -> {
            try {
                ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                ClipData clip = cm.getPrimaryClip();
                if (clip != null && clip.getItemCount() > 0) url.setText(clip.getItemAt(0).coerceToText(this).toString().trim());
            } catch (Throwable ignored) {}
        }));
        AlertDialog d = new TrAlertDialogBuilder(this).setTitle("添加仓库").setView(box)
                .setNegativeButton("取消", null).setPositiveButton("添加并拉取", null).create();
        d.setOnShowListener(x -> d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String s = url.getText().toString().trim();
            if (!s.startsWith("http")) { Tr.toast(this, "地址必须以 http 开头", Toast.LENGTH_SHORT).show(); return; }
            d.dismiss(); fetch(s);
        }));
        d.show();
        SpringStyle.animateDialog(d);
    }

    private void fromClipboard() {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            ClipData clip = cm.getPrimaryClip();
            if (clip == null || clip.getItemCount() == 0) { addDialog(); return; }
            String s = clip.getItemAt(0).coerceToText(this).toString().trim();
            if (s.startsWith("http")) fetch(s); else addDialog();
        } catch (Throwable t) { addDialog(); }
    }

    private void fetch(final String url) {
        clear();
        LinearLayout box = card();
        box.addView(Ui.tv(this, "正在拉取仓库", 16, p.text, true));
        loading = Ui.tv(this, "请求 " + url, 11, p.textSub);
        box.addView(loading);
        box.addView(Ui.spacer(this, 8));
        ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setIndeterminate(true);
        box.addView(bar);
        body.addView(box);
        RepoClient.fetch(this, url, (repo, error, offline) -> {
            if (repo == null) {
                clear();
                LinearLayout e = card();
                e.addView(Ui.tv(this, "仓库拉取失败", 16, p.danger, true));
                e.addView(Ui.tv(this, error == null ? "未知错误" : error, 12, p.textSub));
                e.addView(Ui.spacer(this, 8));
                e.addView(action("重试", p.primary, p.onPrimary, v -> fetch(url)));
                e.addView(Ui.spacer(this, 6));
                e.addView(action("返回列表", p.surfaceAlt, p.text, v -> showList()));
                body.addView(e);
                return;
            }
            showDetail(repo, offline, error);
        });
    }

    private LinearLayout note(String s) {
        LinearLayout l = Ui.col(this);
        l.setBackground(Ui.bg(this, p.surfaceAlt, 12));
        l.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        l.addView(Ui.tv(this, s, 11.5f, p.textSub));
        return l;
    }

    private LinearLayout card() {
        LinearLayout c = Ui.col(this);
        c.setBackground(Ui.bg(this, p.surface, 16));
        c.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        return c;
    }

    private void copy(String s) {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("InkShelf", s));
            Tr.toast(this, "已复制", Toast.LENGTH_SHORT).show();
        } catch (Throwable ignored) {}
    }
}
