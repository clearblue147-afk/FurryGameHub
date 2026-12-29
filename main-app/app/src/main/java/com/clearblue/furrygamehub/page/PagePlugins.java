package com.clearblue.furrygamehub.page;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.app.Activity;
import android.app.Dialog;
import android.content.pm.PackageInfo;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * 插件页：列出当前提供的全部附属插件（视频音频提取器、文件管理），每个插件一张卡。
 * 主软件对它们只有三件事——打开、下载安装、卸载，另外能在权限管理里查看它们申请的权限；
 * 插件自己的数据与设置跟主软件完全分开，主软件既不读也不写。
 */
public class PagePlugins extends FrameLayout {

    private final Palette p;
    private LinearLayout pluginCategoryChips;
    private final java.util.List<Entry> entries = new java.util.ArrayList<Entry>();
    private static String category = "all";
    private static String statusFilter = "all";
    private static String query = "";
    private static int scrollPos = 0;

    /** 左侧栏全站搜索跳进来时用：只设关键词并清掉筛选，保证搜到的条目一定出现。 */
    public static void setSearch(String q) {
        resetMemory();
        query = q == null ? "" : q;
    }

    static void resetMemory() {
        category = "all";
        statusFilter = "all";
        query = "";
        scrollPos = 0;
    }
    private SearchEditText search;
    private BounceScrollView pageScroll;
    private TextView pluginEmpty;
    private LinearLayout pluginList;
    private LinearLayout pluginLeft;
    private LinearLayout pluginRight;
    private boolean pluginTwoPane;

    private static class Entry {
        LinearLayout box;
        TextView nameView;
        String nameRaw;
        String category;
        String text;
        String status;
    }

    public PagePlugins(final Activity a, Palette p, LayoutCfg cfg, Pages.Host host) {
        super(a);
        this.p = p;
        boolean glass = GlassStyle.on(a);
        Pages.PageShell shell = Pages.shell(this, a, p, cfg);
        pageScroll = shell.scroll;
        LinearLayout col = shell.body;

        Pages.header(a, p, shell.header, a.getString(R.string.plugins_title),
                a.getString(R.string.plugins_subtitle));

        int installedCount = 0;
        final java.util.ArrayList<PluginWare.Item> directUpdates = new java.util.ArrayList<PluginWare.Item>();
        for (PluginWare.Item ware : PluginWare.all()) {
            if (!ware.isInstalled(a)) continue;
            installedCount++;
            PackageInfo info = ware.info(a);
            if (info != null && info.versionCode < ware.latestCode
                    && PluginDoctor.signatureOk(a, ware.pkgForDevice())) {
                if (ware.isDirect()) directUpdates.add(ware);
            }
        }
        LinearLayout hero = Pages.card(a, p);
        if (glass) hero.setBackground(GlassStyle.row(a, p.primary));
        else if (!SpringStyle.on(a)) hero.setBackground(Ui.bg(a, p.surfaceAlt, 18));
        LinearLayout heroTop = Ui.row(a);
        heroTop.addView(Ui.tv(a, L10n.tr(a, "插件中心", "外掛中心", "Plugin center"), 19, p.text, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        heroTop.addView(Ui.tv(a, L10n.tr(a, "已安装", "已安裝", "installed") + " "
                + installedCount + " / " + PluginWare.all().size(), 11, p.primary, true));
        hero.addView(heroTop);
        hero.addView(Ui.tv(a, L10n.tr(a, "每个插件独立安装、独立设置；主软件只做入口、下载与权限查看。",
                "每個外掛獨立安裝、獨立設定；主軟體只做入口、下載與權限查看。",
                "Each plugin installs and stores settings independently; the host only provides entry, download and permission visibility."),
                12, p.textSub));
        LinearLayout heroChips = Ui.row(a);
        heroChips.setPadding(0, Ui.dp(a, 8), 0, 0);
        heroChips.addView(heroChip(a, p, glass, L10n.tr(a, "壁纸美化", "壁紙美化", "Wallpapers"), "wallpaper"));
        heroChips.addView(Ui.hspacer(a, 6));
        heroChips.addView(heroChip(a, p, glass, L10n.tr(a, "影音阅读", "影音閱讀", "Media"), "media"));
        heroChips.addView(Ui.hspacer(a, 6));
        heroChips.addView(heroChip(a, p, glass, L10n.tr(a, "系统权限", "系統權限", "System"), "system"));
        hero.addView(heroChips);
        col.addView(hero);
        col.addView(Ui.spacer(a, 10));

        if (directUpdates.size() > 1 || PluginBatchInstaller.isRunning()) {
            LinearLayout batch = Pages.card(a, p);
            if (!glass) batch.setBackground(Ui.bg(a, p.surfaceAlt, 18));
            batch.addView(Ui.tv(a, L10n.tr(a, "一键更新", "一鍵更新", "One-tap update"),
                    17, p.text, true));
            batch.addView(Ui.tv(a, L10n.tr(a,
                    "检测到 " + directUpdates.size() + " 个直链更新。全部包先下载完，再逐个打开系统安装界面；装完一个自动继续下一个。",
                    "偵測到 " + directUpdates.size() + " 個直連更新。全部包先下載完，再逐個開啟系統安裝介面；裝完一個自動繼續下一個。",
                    directUpdates.size() + " direct-link update(s). All packages download first, then the installer opens one by one; after one finishes, the next starts automatically."),
                    12.5f, p.textSub));
            batch.addView(Ui.spacer(a, 8));
            String label = PluginBatchInstaller.isRunning()
                    ? L10n.tr(a, "批量更新进行中 · 查看进度", "批次更新進行中 · 查看進度", "Batch update running · view status")
                    : L10n.tr(a, "一键更新 " + directUpdates.size() + " 个插件", "一鍵更新 " + directUpdates.size() + " 個外掛", "Update " + directUpdates.size() + " plugins");
            LinearLayout go = action(a, p, label, p.primary, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    PluginBatchInstaller.start(a, directUpdates);
                }
            });
            batch.addView(go);
            col.addView(batch);
            col.addView(Ui.spacer(a, 10));
        }

        col.addView(action(a, p, L10n.tr(a, "下载中心 · 查看进度 / 暂停 / 安装", "下載中心 · 查看進度 / 暫停 / 安裝", "Downloads · progress / pause / install"), p.primary,
                new View.OnClickListener() {
                    @Override public void onClick(View v) { Downloads.open(a); }
                }));
        col.addView(Ui.spacer(a, 10));

        // 搜索框 + 分类筛选；插件变多后不必再一条条往下翻。
        search = new SearchEditText(getContext());
        search.setHint(a.getString(R.string.plugins_search_hint));
        search.setHintTextColor(p.textSub);
        search.setTextColor(p.text);
        search.setTextSize(13);
        search.setSingleLine(true);
        search.setBackground(glass ? GlassStyle.row(a, p.primary) : Ui.bg(a, p.surfaceAlt, 14));
        search.setPadding(Ui.dp(a, 14), Ui.dp(a, 9), Ui.dp(a, 14), Ui.dp(a, 9));
        SearchBox.fix(a, search);
        if (query.length() > 0) search.setText(query);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int e) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) {
                query = s.toString().trim();
                applyFilter();
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        col.addView(search, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(a, 42)));

        LinearLayout cats = Ui.row(a);
        pluginCategoryChips = cats;
        cats.setPadding(0, Ui.dp(a, 10), 0, Ui.dp(a, 8));
        String[][] catRows = {
                {"all", L10n.tr(a, "全部", "全部", "All")},
                {"wallpaper", L10n.tr(a, "壁纸与美化", "壁紙與美化", "Wallpapers")},
                {"media", L10n.tr(a, "影音与阅读", "影音與閱讀", "Media & reading")},
                {"system", L10n.tr(a, "系统与权限", "系統與權限", "System & permissions")},
                {"utility", L10n.tr(a, "实用工具", "實用工具", "Utilities")},
                {"fun", L10n.tr(a, "趣味模拟", "趣味模擬", "Fun")}};
        for (final String[] cr : catRows) {
            final String key = cr[0];
            TextView chip = Ui.tv(a, cr[1], 12.5f,
                    key.equals(category) ? p.primary : p.textSub, true);
            chip.setGravity(Gravity.CENTER);
            chip.setTag(key);
            chip.setBackground(glass ? (key.equals(category) ? GlassStyle.selection(a, 12)
                    : GlassStyle.row(a, p.primary)) : Ui.bg(a, key.equals(category) ? p.surfaceAlt : 0x00000000, 12));
            chip.setPadding(Ui.dp(a, 12), Ui.dp(a, 7), Ui.dp(a, 12), Ui.dp(a, 7));
            chip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { selectCategory(key, a, p, glass); }
            });
            cats.addView(chip);
            cats.addView(Ui.hspacer(a, 6));
        }
        HorizontalScrollView catScroll = new HorizontalScrollView(a);
        catScroll.setHorizontalScrollBarEnabled(false);
        catScroll.addView(cats);
        col.addView(catScroll);

        LinearLayout states = Ui.row(a);
        states.setPadding(0, 0, 0, Ui.dp(a, 8));
        String[][] stateRows = {
                {"all", L10n.tr(a, "全部状态", "全部狀態", "All states")},
                {"installed", L10n.tr(a, "已安装", "已安裝", "Installed")},
                {"update", L10n.tr(a, "可更新", "可更新", "Update available")},
                {"error", L10n.tr(a, "异常", "異常", "Error")},
                {"missing", L10n.tr(a, "未安装", "未安裝", "Not installed")}};
        for (final String[] sr : stateRows) {
            final String key = sr[0];
            TextView chip = Ui.tv(a, sr[1], 11.5f,
                    key.equals(statusFilter) ? p.primary : p.textSub, true);
            chip.setGravity(Gravity.CENTER);
            chip.setTag(key);
            chip.setBackground(glass ? (key.equals(statusFilter) ? GlassStyle.selection(a, 10)
                    : GlassStyle.row(a, p.primary)) : Ui.bg(a, key.equals(statusFilter) ? p.surfaceAlt : 0x00000000, 10));
            chip.setPadding(Ui.dp(a, 10), Ui.dp(a, 5), Ui.dp(a, 10), Ui.dp(a, 5));
            chip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    statusFilter = key;
                    for (int i = 0; i < states.getChildCount(); i++) {
                        View child = states.getChildAt(i);
                        if (!(child instanceof TextView)) continue;
                        TextView t = (TextView) child;
                        boolean on = key.equals(t.getTag());
                        t.setTextColor(on ? p.primary : p.textSub);
                        t.setBackground(glass ? (on ? GlassStyle.selection(a, 10)
                                : GlassStyle.row(a, p.primary)) : Ui.bg(a, on ? p.surfaceAlt : 0x00000000, 10));
                    }
                    applyFilter();
                }
            });
            states.addView(chip);
            states.addView(Ui.hspacer(a, 5));
        }
        HorizontalScrollView stateScroll = new HorizontalScrollView(a);
        stateScroll.setHorizontalScrollBarEnabled(false);
        stateScroll.addView(states);
        col.addView(stateScroll);

        LinearLayout list;
        LinearLayout leftCol = null, rightCol = null;
        pluginTwoPane = cfg.twoPane;
        if (cfg.twoPane) {
            list = Ui.row(a);
            leftCol = Ui.col(a);
            rightCol = Ui.col(a);
            pluginLeft = leftCol;
            pluginRight = rightCol;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            list.addView(leftCol, lp);
            list.addView(Ui.hspacer(a, 12));
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            list.addView(rightCol, rp);
        } else {
            list = Ui.col(a);
        }
        pluginList = cfg.twoPane ? null : list;
        col.addView(list);

        for (int i = 0; i < PluginWare.all().size(); i++) {
            final int index = i;
            final PluginWare.Item ware = PluginWare.at(i);
            LinearLayout itemBox = Ui.col(a);
            Entry e = new Entry();
            e.box = itemBox;
            e.nameRaw = ware.name(a);
            e.category = categoryOf(ware);
            e.text = e.nameRaw.toLowerCase(java.util.Locale.ROOT); // 插件搜索只匹配名称，简介不参与
            itemBox.addView(pluginCard(a, ware, index, e));

            if (cfg.twoPane) (i % 2 == 0 ? leftCol : rightCol).addView(itemBox);
            else list.addView(itemBox);
            PackageInfo info = ware.info(a);
            boolean installed = ware.isInstalled(a) && info != null;
            if (!installed) e.status = ware.hasDownloaded(a) ? "downloaded" : "missing";
            else if (info.versionCode < ware.latestCode) e.status = "update";
            else if (!PluginDoctor.signatureOk(a, ware.pkgForDevice())) e.status = "error";
            else e.status = "installed";
            entries.add(e);
        }

        pluginEmpty = Ui.tv(a, L10n.tr(a, "没有匹配的插件，点这里清空筛选", "沒有符合的外掛，點這裡清除篩選", "No matching plugins. Tap to clear filters."), 12.5f, p.textSub);
        pluginEmpty.setGravity(Gravity.CENTER);
        pluginEmpty.setPadding(0, Ui.dp(a, 22), 0, Ui.dp(a, 22));
        pluginEmpty.setVisibility(View.GONE);
        pluginEmpty.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                category = "all";
                statusFilter = "all";
                query = "";
                if (search != null) search.setText("");
                applyFilter();
            }
        });
        col.addView(pluginEmpty);
        Pages.sectionTitle(a, p, col, a.getString(R.string.plugins_tools));
        col.addView(action(a, p, a.getString(R.string.action_plugin_apk_dir), p.text,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        Plugins.copyToClipboard(a, Storage.appDir(a).getAbsolutePath()
                                        + "/" + PluginInstaller.APK_DIR,
                                R.string.plugin_apk_dir_copied);
                    }
                }));
        col.addView(action(a, p, a.getString(R.string.plugins_perms_all), p.text,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showPermissions(a, null);
                    }
                }));

        col.addView(action(a, p, L10n.tr(a, "批量检查更新 / 批量处理", "批次檢查更新 / 批次處理", "Batch check / batch actions"), p.primary,
                new View.OnClickListener() {
                    @Override public void onClick(View v) { Maintenance.batch(a, p); }
                }));
        col.addView(action(a, p, L10n.tr(a, "软件自检（插件 / 签名 / 安装包）", "軟體自檢（外掛 / 簽章 / 安裝包）", "App self-check (plugins / signatures / packages)"), p.text,
                new View.OnClickListener() {
                    @Override public void onClick(View v) { PluginDoctor.showAll(a, p); }
                }));
        col.addView(action(a, p, L10n.tr(a, "插件资产库 · 查看、安装、删除本地 APK", "外掛資產庫 · 檢視、安裝、刪除本機 APK", "Plugin assets · view, install, delete local APKs"), p.text,
                new View.OnClickListener() {
                    @Override public void onClick(View v) { Maintenance.assets(a, p); }
                }));
        col.addView(action(a, p, L10n.tr(a, "插件冲突检测 · 无障碍服务是否互相抢占", "外掛衝突檢測 · 無障礙服務是否互相搶占", "Plugin conflicts · accessibility services competing"), p.text,
                new View.OnClickListener() {
                    @Override public void onClick(View v) { Maintenance.conflicts(a, p); }
                }));
        col.addView(action(a, p, L10n.tr(a, "批量链接体检 · 逐个检测下载地址", "批次連結體檢 · 逐個檢測下載位址", "Batch link check · test each download URL"), p.text,
                new View.OnClickListener() {
                    @Override public void onClick(View v) { Maintenance.showLinkCheck(a, p); }
                }));
        col.addView(Ui.spacer(a, 6));
        LinearLayout note = Pages.card(a, p);
        if (!glass && !SpringStyle.on(a)) note.setBackground(Ui.bg(a, p.surfaceAlt, 14));
        note.addView(Ui.tv(a, a.getString(R.string.plugins_note), 12.5f, p.textSub));
        col.addView(note);

        if (pageScroll != null) {
            pageScroll.post(new Runnable() {
                @Override public void run() { pageScroll.scrollTo(0, scrollPos); }
            });
            if (android.os.Build.VERSION.SDK_INT >= 23) {
                pageScroll.setOnScrollChangeListener(new View.OnScrollChangeListener() {
                    @Override public void onScrollChange(View v, int x, int y, int ox, int oy) {
                        scrollPos = y;
                    }
                });
            }
        }
        Fx.appearOnScroll(col, LocaleHelper.animFactor(a));
    }

    // ---------- 卡片 ----------

    private void applyFilter() {
        final String q = search == null ? "" : search.getText().toString().trim();
        java.util.List<Entry> visibleEntries = new java.util.ArrayList<Entry>();
        final java.util.IdentityHashMap<Entry, Integer> scores =
                new java.util.IdentityHashMap<Entry, Integer>();
        for (Entry e : entries) {
            boolean ok = "all".equals(category) || category.equals(e.category);
            if (ok && !"all".equals(statusFilter)) ok = statusFilter.equals(e.status);
            int rank = q.length() == 0 ? 0 : SmartSearch.score(q, e.text);
            if (ok && q.length() > 0 && rank <= 0) ok = false;
            if (!ok) continue;
            if (q.length() > 0) scores.put(e, rank);
            visibleEntries.add(e);
            e.nameView.setText(q.length() > 0
                    ? SmartSearch.highlight(e.nameRaw, q, p.primary, true) : e.nameRaw);
        }
        if (q.length() > 0) {
            final java.text.Collator col = java.text.Collator.getInstance(java.util.Locale.CHINA);
            java.util.Collections.sort(visibleEntries, new java.util.Comparator<Entry>() {
                @Override public int compare(Entry x, Entry y) {
                    int sx = scores.containsKey(x) ? scores.get(x) : 0;
                    int sy = scores.containsKey(y) ? scores.get(y) : 0;
                    if (sx != sy) return sy - sx;
                    return col.compare(x.nameRaw, y.nameRaw);
                }
            });
        }
        // 清掉旧位置，再按“命中优先”的顺序重新挂回列表；否则卡片顺序不会变。
        for (Entry e : entries) {
            if (e.box.getParent() instanceof ViewGroup) {
                ((ViewGroup) e.box.getParent()).removeView(e.box);
            }
            e.box.setVisibility(View.GONE);
        }
        if (pluginTwoPane && pluginLeft != null && pluginRight != null) {
            pluginLeft.removeAllViews();
            pluginRight.removeAllViews();
            for (int i = 0; i < visibleEntries.size(); i++) {
                Entry e = visibleEntries.get(i);
                e.box.setVisibility(View.VISIBLE);
                (i % 2 == 0 ? pluginLeft : pluginRight).addView(e.box);
            }
        } else if (pluginList != null) {
            pluginList.removeAllViews();
            for (Entry e : visibleEntries) {
                e.box.setVisibility(View.VISIBLE);
                pluginList.addView(e.box);
            }
        }
        if (pluginEmpty != null) pluginEmpty.setVisibility(visibleEntries.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private String categoryOf(PluginWare.Item ware) {
        if ("furrywall".equals(ware.key)) return "wallpaper";
        if ("video_watermark".equals(ware.key) || "video_audio".equals(ware.key)
                || "files".equals(ware.key) || "inkshelf".equals(ware.key)
                || "zihai".equals(ware.key) || "novelreader".equals(ware.key)) return "media";
        if ("island".equals(ware.key) || "perf".equals(ware.key)
                || "permforce".equals(ware.key) || "closeapp".equals(ware.key)
                || "wifiblock".equals(ware.key) || "adskip".equals(ware.key)) return "system";
        if ("translator".equals(ware.key) || "metal".equals(ware.key)
                || "spark".equals(ware.key) || "loudalarm".equals(ware.key)
                || "wifiscreen".equals(ware.key) || "svgstudio".equals(ware.key)) return "utility";
        return "fun";
    }

    private LinearLayout pluginCard(final Activity a, final PluginWare.Item ware, final int index, Entry entry) {
        boolean spring = SpringStyle.on(a);
        LinearLayout card = Pages.card(a, p);
        LinearLayout head = Ui.row(a);
        ImageView avatar = new ImageView(a);
        avatar.setImageResource(ware.iconRes);
        head.addView(avatar, new LinearLayout.LayoutParams(
                Ui.dp(a, spring ? 46 : 60), Ui.dp(a, spring ? 46 : 60)));
        head.addView(Ui.hspacer(a, spring ? 13 : 14));
        LinearLayout names = Ui.col(a);
        entry.nameView = Ui.tv(a, ware.name(a), spring ? 16 : 17,
                spring ? SpringStyle.ink(a) : p.text, true);
        if (spring) entry.nameView.setTypeface(SpringStyle.typeface(a, true));
        names.addView(entry.nameView);
        TextView meta = Ui.tv(a, pluginMeta(a, ware), spring ? 11 : 12.5f,
                spring ? SpringStyle.subInk(a) : p.textSub);
        if (spring) meta.setTypeface(SpringStyle.typeface(a, false));
        names.addView(meta);
        head.addView(names, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        PackageInfo info = ware.info(a);
        boolean installed = ware.isInstalled(a) && info != null;
        boolean downloaded = ware.hasDownloaded(a);
        String state = !installed ? (downloaded
                        ? L10n.tr(a, "已下载 · 待安装", "已下載 · 待安裝", "Downloaded · ready to install")
                        : L10n.tr(a, "未安装", "未安裝", "Not installed"))
                : (info.versionCode < ware.latestCode
                        ? L10n.tr(a, "可更新", "可更新", "Update available")
                        : (PluginDoctor.signatureOk(a, ware.pkgForDevice())
                        ? L10n.tr(a, "已安装", "已安裝", "Installed")
                        : L10n.tr(a, "异常", "異常", "Error")));
        int stateColor = (L10n.tr(a, "异常", "異常", "Error").equals(state)) ? 0xFFC0392B
                : (L10n.tr(a, "未安装", "未安裝", "Not installed").equals(state) ? p.textSub : p.primary);
        TextView badge = Ui.tv(a, state, 11, stateColor, true);
        badge.setPadding(Ui.dp(a, 8), Ui.dp(a, 4), Ui.dp(a, 8), Ui.dp(a, 4));
        if (spring) {
            badge.setBackground(SpringStyle.fill(a, SpringStyle.accent(a), 0));
            badge.setTextColor(SpringStyle.onAccent(a));
            badge.setTypeface(SpringStyle.typeface(a, true));
        } else {
            badge.setBackground(GlassStyle.on(a) ? GlassStyle.row(a, p.primary) : Ui.bg(a, p.surfaceAlt, 9));
        }
        head.addView(badge);
        card.addView(head);
        card.addView(Ui.spacer(a, 10));
        TextView desc = Ui.tv(a, a.getString(ware.descRes), spring ? 11.5f : 12.5f,
                spring ? SpringStyle.subInk(a) : p.textSub);
        if (spring) desc.setTypeface(SpringStyle.typeface(a, false));
        card.addView(desc);
        card.addView(Ui.spacer(a, 6));
        TextView hint = Ui.tv(a, a.getString(R.string.plugin_detail_hint), spring ? 11 : 12,
                spring ? SpringStyle.gold(a) : p.primary);
        if (spring) hint.setTypeface(SpringStyle.typeface(a, true));
        card.addView(hint);
        /* 整张卡可点：进入这个插件自己的详情页（同一套页面机制与转场） */
        Ui.clickable(a, card, p, 16);
        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                DetailActivity.open(a, DetailActivity.TYPE_PLUGIN, index, ware.name(a));
            }
        });
        return card;
    }

    private TextView heroChip(Activity a, Palette p, boolean glass, String label, String key) {
        TextView t = Ui.tv(a, label, 11, p.text, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(Ui.dp(a, 10), Ui.dp(a, 5), Ui.dp(a, 10), Ui.dp(a, 5));
        if (SpringStyle.on(a)) {
            t.setBackground(SpringStyle.fill(a, SpringStyle.surfaceAlt(a), 0));
            t.setTypeface(SpringStyle.typeface(a, true));
            t.setTextColor(SpringStyle.ink(a));
        } else {
            t.setBackground(glass ? GlassStyle.row(a, p.primary) : Ui.bg(a, p.surface, 10));
        }
        final String k = key;
        t.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { selectCategory(k, a, p, glass); }
        });
        return t;
    }

    private void selectCategory(String key, Activity a, Palette p, boolean glass) {
        category = key;
        if (pluginCategoryChips != null) for (int i = 0; i < pluginCategoryChips.getChildCount(); i++) {
            View child = pluginCategoryChips.getChildAt(i);
            if (!(child instanceof TextView)) continue;
            TextView t = (TextView) child;
            boolean on = key.equals(t.getTag());
            if (SpringStyle.on(a)) {
                t.setTextColor(on ? SpringStyle.accent(a) : SpringStyle.subInk(a));
                t.setBackground(on ? SpringStyle.fill(a, SpringStyle.surfaceAlt(a), 0) : null);
            } else {
                t.setTextColor(on ? p.primary : p.textSub);
                t.setBackground(glass ? (on ? GlassStyle.selection(a, 12)
                        : GlassStyle.row(a, p.primary)) : Ui.bg(a, on ? p.surfaceAlt : 0x00000000, 12));
            }
        }
        applyFilter();
    }

    private String categoryLabel(Activity a, String key) {
        if ("wallpaper".equals(key)) return L10n.tr(a, "壁纸与美化", "壁紙與美化", "Wallpapers");
        if ("media".equals(key)) return L10n.tr(a, "影音与阅读", "影音與閱讀", "Media & reading");
        if ("system".equals(key)) return L10n.tr(a, "系统与权限", "系統與權限", "System & permissions");
        if ("utility".equals(key)) return L10n.tr(a, "实用工具", "實用工具", "Utilities");
        if ("fun".equals(key)) return L10n.tr(a, "趣味模拟", "趣味模擬", "Fun");
        return L10n.tr(a, "全部", "全部", "All");
    }

    private String pluginMeta(Activity a, PluginWare.Item ware) {
        PackageInfo info = ware.info(a);
        StringBuilder sb = new StringBuilder();
        sb.append(ware.isInstalled(a)
                ? a.getString(R.string.plugin_installed) : a.getString(R.string.plugin_not_installed));
        if (info != null && info.versionName != null) {
            sb.append("  ·  ").append(info.versionName);
        }
        if (ware.hasDownloaded(a)) {
            sb.append("  ·  ").append(a.getString(R.string.plugin_downloaded));
        }
        sb.append("  ·  ").append(L10n.tr(a, "最新", "最新", "Latest")).append(" ").append(ware.latestName);
        sb.append("  ·  ").append(categoryLabel(a, categoryOf(ware)));
        return sb.toString();
    }

    private TextView pill(Activity a, CharSequence label, View.OnClickListener l) {
        TextView t = Ui.tv(a, label, 12.5f, p.text, true);
        Ui.pad(t, a, 14, 9, 14, 9);
        t.setBackground(GlassStyle.on(a) ? GlassStyle.row(a, p.primary) : Ui.bg(a, p.surfaceAlt, 12));
        t.setOnClickListener(l);
        Ui.clickable(a, t, p, 12);
        return t;
    }

    // ---------- 操作 ----------

    /** 检测更新：主软件只认识打包时写死的最新版本，没有服务器就不会自己发现新版。 */
    private void checkUpdate(final Activity a, final PluginWare.Item ware) {
        PackageInfo info = ware.info(a);
        if (!ware.isInstalled(a) || info == null) {
            LinearLayout body = Sheet.body(a, p);
            body.addView(Sheet.title(a, p, a.getString(R.string.plugin_update_new_title)));
            body.addView(Sheet.note(a, p,
                    a.getString(R.string.plugin_update_not_installed_body, ware.latestName)));
            final Dialog[] holder = new Dialog[1];
            LinearLayout yes = Sheet.row(a, p, a.getString(R.string.plugin_download_yes), null, p.primary);
            yes.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (holder[0] != null) holder[0].dismiss();
                    ware.downloadThenInstall(a);
                }
            });
            body.addView(yes);
            LinearLayout no = Sheet.row(a, p, a.getString(R.string.action_cancel), null, p.textSub);
            no.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { if (holder[0] != null) holder[0].dismiss(); }
            });
            body.addView(no);
            holder[0] = Sheet.show(a, p, body);
            return;
        }

        final String installedName = info.versionName == null
                ? String.valueOf(info.versionCode) : info.versionName;
        if (info.versionCode < ware.latestCode) {
            LinearLayout body = Sheet.body(a, p);
            body.addView(Sheet.title(a, p, a.getString(R.string.plugin_update_new_title)));
            body.addView(Sheet.note(a, p, a.getString(R.string.plugin_update_new_body,
                    installedName, ware.latestName)));
            final Dialog[] holder = new Dialog[1];
            LinearLayout yes = Sheet.row(a, p, a.getString(R.string.plugin_download_yes), null, p.primary);
            yes.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (holder[0] != null) holder[0].dismiss();
                    ware.downloadThenInstall(a);
                }
            });
            body.addView(yes);
            LinearLayout no = Sheet.row(a, p, a.getString(R.string.action_cancel), null, p.textSub);
            no.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { if (holder[0] != null) holder[0].dismiss(); }
            });
            body.addView(no);
            holder[0] = Sheet.show(a, p, body);
            return;
        }

        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, a.getString(R.string.plugin_update_latest_title)));
        body.addView(Sheet.note(a, p, info.versionCode > ware.latestCode
                ? a.getString(R.string.plugin_update_newer_body, installedName, ware.latestName)
                : a.getString(R.string.plugin_update_latest_body, installedName, ware.latestName)));
        final Dialog[] holder = new Dialog[1];
        LinearLayout close = Sheet.row(a, p, a.getString(R.string.action_close), null, p.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (holder[0] != null) holder[0].dismiss(); }
        });
        body.addView(close);
        holder[0] = Sheet.show(a, p, body);
    }

    /** 还没下载/安装时点了打开：提示先下载，确认后立即下载并直接唤起系统安装界面。 */
    private void showDownloadPrompt(final Activity a, final PluginWare.Item ware) {
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, a.getString(R.string.plugin_download_title)));
        body.addView(Sheet.note(a, p, a.getString(R.string.plugin_download_message)));

        final Dialog[] holder = new Dialog[1];
        LinearLayout yes = Sheet.row(a, p, a.getString(R.string.plugin_download_yes), null, p.primary);
        yes.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
                ware.downloadThenInstall(a);
            }
        });
        body.addView(yes);
        LinearLayout no = Sheet.row(a, p, a.getString(R.string.action_cancel), null, p.textSub);
        no.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
            }
        });
        body.addView(no);
        holder[0] = Sheet.show(a, p, body);
    }

    /** 卸载插件：先确认，再交给系统卸载界面；返回主软件后本页会自动刷新安装状态。 */
    private void showUninstall(final Activity a, final PluginWare.Item ware) {
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, a.getString(R.string.plugin_uninstall_title)));
        body.addView(Sheet.note(a, p, a.getString(R.string.plugin_uninstall_message)));

        final Dialog[] holder = new Dialog[1];
        LinearLayout yes = Sheet.row(a, p, a.getString(R.string.plugin_uninstall_yes), null, p.primary);
        yes.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
                if (!ware.uninstall(a)) {
                    Toast.makeText(a, R.string.plugin_uninstall_failed, Toast.LENGTH_LONG).show();
                }
            }
        });
        body.addView(yes);
        LinearLayout no = Sheet.row(a, p, a.getString(R.string.action_cancel), null, p.textSub);
        no.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
            }
        });
        body.addView(no);
        holder[0] = Sheet.show(a, p, body);
    }

    /**
     * 权限管理：本软件自己的权限逐条列出；插件权限要么只列指定那一个，要么把两个插件都列出来。
     * 主软件只「看得见」它们申请了什么，不会去改。
     */
    private void showPermissions(Activity a, PluginWare.Item only) {
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, a.getString(R.string.plugins_perms_all)));

        LinearLayout list = Ui.col(a);
        list.addView(Ui.tv(a, a.getString(R.string.perm_app), 14, p.text, true));
        java.util.List<PermissionAdmin.Item> own = PermissionAdmin.own(a);
        for (PermissionAdmin.Item item : own) list.addView(permRow(a, p, item.label));
        if (own.isEmpty()) list.addView(permRow(a, p, a.getString(R.string.perm_none)));

        java.util.List<PluginWare.Item> wares = only == null
                ? PluginWare.all() : java.util.Collections.singletonList(only);
        for (PluginWare.Item ware : wares) {
            list.addView(Ui.spacer(a, 10));
            list.addView(Ui.tv(a, ware.name(a) + " · " + a.getString(R.string.perm_plugin_suffix),
                    14, p.text, true));
            java.util.List<PermissionAdmin.Item> perms = PermissionAdmin.plugin(a, ware);
            for (PermissionAdmin.Item item : perms) list.addView(permRow(a, p, item.label));
            if (perms.isEmpty()) list.addView(permRow(a, p, a.getString(R.string.perm_plugin_unknown)));
        }

        body.addView(Sheet.scroll(a, list, Sheet.heightDp(a, 0.55f)));

        final Dialog[] holder = new Dialog[1];
        LinearLayout close = Sheet.row(a, p, a.getString(R.string.action_close), null, p.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
            }
        });
        body.addView(close);
        holder[0] = Sheet.show(a, p, body);
    }

    private LinearLayout action(Activity a, Palette p, CharSequence label, int color, View.OnClickListener l) {
        LinearLayout r = Sheet.row(a, p, label, null, color);
        r.setOnClickListener(l);
        return r;
    }

    private TextView permRow(Activity a, Palette p, String text) {
        TextView t = Ui.tv(a, "· " + text, 12.5f, p.textSub);
        t.setPadding(0, Ui.dp(a, 5), 0, 0);
        return t;
    }
}
