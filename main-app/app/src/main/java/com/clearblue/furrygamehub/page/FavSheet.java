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
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * 收藏总页：应用、AI 官网、Furry 站点与网页收藏统一在这里看。
 * 入口只放在左侧侧栏和软件库顶栏的最右一栏，维护中心不再单独放收藏页。
 */
public final class FavSheet {

    private FavSheet() {}

    public static int total(Activity a) {
        int n = FavStore.list(a).size();
        try {
            n += WebStore.favorites(a).size();
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "FavSheet"); }
        return n;
    }

    public static void show(final Activity a, final Palette p) {
        final LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, L10n.tr(a, "收藏", "收藏", "Favourites")));

        List<FavStore.Item> items = FavStore.list(a);
        List<WebStore.Item> webs = new ArrayList<WebStore.Item>();
        try {
            webs.addAll(WebStore.favorites(a));
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "FavSheet"); }

        body.addView(Sheet.note(a, p, L10n.tr(a,
                "应用、AI 官网、Furry 站点和网页收藏都在这里；点条目直接打开，点右侧 ✕ 取消收藏。",
                "應用、AI 官網、Furry 站點和網頁收藏都在這裡；點條目直接開啟，點右側 ✕ 取消收藏。",
                "Apps, AI sites, Furry sites and web pages are all here. Tap a row to open it, tap ✕ to remove it.")));

        if (items.isEmpty() && webs.isEmpty()) {
            body.addView(Sheet.note(a, p, L10n.tr(a,
                    "还没有收藏。详情页右上角的“☆ 收藏”和网页工具条上的“收藏”都可以加入。",
                    "還沒有收藏。詳情頁右上角的「☆ 收藏」和網頁工具條上的「收藏」都可以加入。",
                    "Nothing saved yet. Use ☆ Save on a detail page or Save in the web toolbar.")));
        }

        if (!items.isEmpty()) {
            body.addView(sectionLabel(a, p, L10n.tr(a, "应用与站点", "應用與站點", "Apps & sites"), items.size()));
            for (final FavStore.Item it : items) {
                body.addView(favRow(a, p, it.title, typeLabel(a, it.type) + " · " + when(it.time),
                        new View.OnClickListener() {
                            @Override public void onClick(View v) {
                                DetailActivity.open(a, it.type, it.index, it.title);
                                Sheet.dismissTop(a);
                            }
                        },
                        new View.OnClickListener() {
                            @Override public void onClick(View v) {
                                FavStore.remove(a, it.type, it.index);
                                Toast.makeText(a, L10n.tr(a, "已取消收藏", "已取消收藏", "Removed"), Toast.LENGTH_SHORT).show();
                                Sheet.dismissTop(a);
                                show(a, p);
                            }
                        }));
            }
        }

        if (!webs.isEmpty()) {
            body.addView(sectionLabel(a, p, L10n.tr(a, "网页收藏", "網頁收藏", "Web pages"), webs.size()));
            for (final WebStore.Item it : webs) {
                body.addView(favRow(a, p, it.title, it.url,
                        new View.OnClickListener() {
                            @Override public void onClick(View v) {
                                Sheet.dismissTop(a);
                                WebSheet.openSingle(a, p, it.title, it.url);
                            }
                        },
                        new View.OnClickListener() {
                            @Override public void onClick(View v) {
                                WebStore.removeFav(a, it.url);
                                Toast.makeText(a, L10n.tr(a, "已取消收藏", "已取消收藏", "Removed"), Toast.LENGTH_SHORT).show();
                                Sheet.dismissTop(a);
                                show(a, p);
                            }
                        }));
            }
        }

        /* 批量操作：收藏多了以后一条条点不现实，给“全部复制链接”和“清空”。 */
        if (!items.isEmpty() || !webs.isEmpty()) {
            body.addView(sectionLabel(a, p, L10n.tr(a, "批量操作", "批次操作", "Batch"), items.size() + webs.size()));
            LinearLayout brow = Ui.row(a);
            LinearLayout copyAll = Sheet.row(a, p, L10n.tr(a, "复制全部链接", "複製全部連結", "Copy all links"), null, p.primary);
            copyAll.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { copyAllLinks(a, items, webs); }
            });
            brow.addView(copyAll);
            brow.addView(Ui.hspacer(a, 8));
            LinearLayout wipe = Sheet.row(a, p, L10n.tr(a, "清空收藏", "清空收藏", "Clear all"), null, p.textSub);
            wipe.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    FavStore.clear(a);
                    try {
                        WebStore.clearFavorites(a);
                    } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "FavSheet"); }
                    Toast.makeText(a, L10n.tr(a, "已清空收藏", "已清空收藏", "Cleared"), Toast.LENGTH_SHORT).show();
                    Sheet.dismissTop(a);
                    show(a, p);
                }
            });
            brow.addView(wipe);
            body.addView(brow);
        }

        LinearLayout close = Sheet.row(a, p, L10n.tr(a, "关闭", "關閉", "Close"), null, p.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Sheet.dismissTop(a); }
        });
        body.addView(close);

        ScrollView sc = new ScrollView(a);
        sc.setFillViewport(true);
        sc.setClipToPadding(false);
        sc.addView(body, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        Sheet.show(a, p, sc, Sheet.heightDp(a, 0.78f));
    }

    /** 侧栏用的整行入口：★ 收藏 · N 项。 */
    public static View entryRow(final Activity a, final Palette p) {
        int n = total(a);
        LinearLayout row = Ui.row(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(a, 12), Ui.dp(a, 11), Ui.dp(a, 12), Ui.dp(a, 11));
        row.setBackground(GlassStyle.on(a) ? GlassStyle.row(a, p.primary)
                : Ui.bgStroke(a, p.surfaceAlt, 13, p.divider, 1));
        TextView star = Ui.tv(a, "★", 15, p.primary, true);
        row.addView(star);
        LinearLayout col = Ui.col(a);
        col.setPadding(Ui.dp(a, 10), 0, 0, 0);
        col.addView(Ui.tv(a, L10n.tr(a, "收藏", "收藏", "Favourites"), 13f, p.text, true));
        col.addView(Ui.tv(a, n == 0 ? L10n.tr(a, "暂无收藏", "暫無收藏", "Nothing saved")
                : L10n.tr(a, "共 " + n + " 项", "共 " + n + " 項", n + " saved"), 11f, p.textSub));
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView arrow = Ui.tv(a, "›", 18, p.textSub, false);
        row.addView(arrow);
        row.setClickable(true);
        row.setContentDescription(L10n.tr(a, "打开收藏", "開啟收藏", "Open favourites"));
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { show(a, p); }
        });
        return row;
    }

    /** 软件库顶栏最右一栏用的小胶囊。 */
    public static TextView chip(final Activity a, final Palette p) {
        int n = total(a);
        TextView t = Ui.tv(a, n > 0 ? "★ " + n : "★", 12.5f, p.primary, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(Ui.dp(a, 12), Ui.dp(a, 9), Ui.dp(a, 12), Ui.dp(a, 9));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0x00000000);
        bg.setCornerRadius(Ui.dp(a, 11));
        bg.setStroke(Ui.dp(a, 1), (p.primary & 0x00FFFFFF) | 0x55000000);
        t.setBackground(bg);
        t.setClickable(true);
        t.setContentDescription(L10n.tr(a, "收藏", "收藏", "Favourites"));
        t.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { show(a, p); }
        });
        return t;
    }

    private static TextView sectionLabel(Activity a, Palette p, String title, int n) {
        TextView t = Ui.tv(a, title + "  " + n, 11.5f, p.textSub, true);
        t.setLetterSpacing(0.06f);
        t.setPadding(0, Ui.dp(a, 12), 0, Ui.dp(a, 4));
        return t;
    }

    private static View favRow(final Activity a, final Palette p, String title, String sub,
                               View.OnClickListener open, final View.OnClickListener remove) {
        LinearLayout r = Ui.row(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(Ui.dp(a, 2), Ui.dp(a, 8), Ui.dp(a, 2), Ui.dp(a, 8));
        LinearLayout col = Ui.col(a);
        TextView t = Ui.tv(a, title == null || title.length() == 0 ? "—" : title, 13.5f, p.text, true);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        col.addView(t);
        TextView s = Ui.tv(a, sub == null ? "" : sub, 11, p.textSub);
        s.setSingleLine(true);
        s.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        col.addView(s);
        r.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView del = Ui.tv(a, "✕", 14, p.textSub, true);
        del.setGravity(Gravity.CENTER);
        del.setPadding(Ui.dp(a, 10), Ui.dp(a, 4), Ui.dp(a, 6), Ui.dp(a, 4));
        del.setContentDescription(L10n.tr(a, "取消收藏", "取消收藏", "Remove"));
        del.setOnClickListener(remove);
        r.addView(del);
        r.setClickable(true);
        r.setOnClickListener(open);
        Ui.clickable(a, r, p, 10);
        return r;
    }

    /** 把收藏里的应用主链接和网页链接拼成“标题<TAB>链接”逐行文本，写进剪贴板。 */
    private static void copyAllLinks(Activity a, List<FavStore.Item> items, List<WebStore.Item> webs) {
        StringBuilder sb = new StringBuilder();
        AppDb db = null;
        for (FavStore.Item it : items) {
            String url = null;
            if (DetailActivity.TYPE_APP.equals(it.type)) {
                try {
                    if (db == null) db = AppDb.get(a);
                    DataStore.Software s = db.byId(it.index);
                    if (s != null) url = Pages.isUrl(s.link) ? s.link
                            : (Pages.isUrl(s.backupLink) ? s.backupLink : null);
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "FavSheet"); }
            } else if (DetailActivity.TYPE_CE.equals(it.type)) {
                url = CeInfo.URL;
            } else if (DetailActivity.TYPE_SL.equals(it.type)) {
                url = Editions.SL_URL;
            }
            if (url == null) continue;
            sb.append(it.title == null ? "" : it.title).append('\t').append(url).append('\n');
        }
        for (WebStore.Item it : webs) {
            if (!Pages.isUrl(it.url)) continue;
            sb.append(it.title == null ? "" : it.title).append('\t').append(it.url).append('\n');
        }
        if (sb.length() == 0) {
            Toast.makeText(a, L10n.tr(a, "没有可复制的链接", "沒有可複製的連結", "No links to copy"), Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            android.content.ClipboardManager cm = (android.content.ClipboardManager)
                    a.getSystemService(Activity.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(android.content.ClipData.newPlainText("fgh-fav-links", sb.toString()));
            Toast.makeText(a, L10n.tr(a, "已复制 " + sb.toString().split("\n").length + " 行", "已複製 " + sb.toString().split("\n").length + " 行", "Copied"), Toast.LENGTH_SHORT).show();
        } catch (Throwable t) {
            Toast.makeText(a, L10n.tr(a, "复制失败", "複製失敗", "Copy failed"), Toast.LENGTH_SHORT).show();
        }
    }

    private static String typeLabel(Activity a, String type) {
        if (DetailActivity.TYPE_AI.equals(type)) return L10n.tr(a, "AI 官网", "AI 官網", "AI site");
        if (DetailActivity.TYPE_FURRY.equals(type)) return L10n.tr(a, "Furry 站点", "Furry 站點", "Furry site");
        return L10n.tr(a, "应用", "應用", "App");
    }

    private static String when(long time) {
        if (time <= 0) return "";
        try {
            return new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(new Date(time));
        } catch (Throwable t) {
            return "";
        }
    }
}
