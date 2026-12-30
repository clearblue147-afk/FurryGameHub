package com.clearblue.furrygamehub.wallpaper;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;

import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 液态玻璃背景选择器：12 张内置照片 + 随机 + 自定义上传。
 * 点缩略图只换当前页面背景做临时预览，按「应用」才写入偏好；
 * 列表放在固定高度的滚动区里，横屏也不会把「应用 / 取消」挤出屏幕。
 */
public final class WallpaperPicker {
    public static final int REQ_CUSTOM = 2006;

    private static WeakReference<Activity> pendingActivity = new WeakReference<Activity>(null);
    private static Runnable pendingAfter;

    private WallpaperPicker() {}

    public static void show(final Activity a, final Palette p, final Runnable afterApply) {
        final LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, a.getString(R.string.wallpaper_title)));
        body.addView(Sheet.note(a, p, a.getString(R.string.wallpaper_note)));

        final String original = WallpaperStore.key(a);
        final String[] selected = new String[]{original};
        final Dialog[] holder = new Dialog[1];
        final View[] tiles = new View[WallpaperStore.WALLS.length];
        final List<View> extraTiles = new ArrayList<View>();
        final List<String> extraKeys = new ArrayList<String>();
        final boolean[] hasOnlineHead = new boolean[1];

        /* 不只信 Configuration：分屏/自由窗口下方向可能滞后，宽大于高就按横屏排。
           这样横屏打开时不会继续用竖屏三列，内容也不会被挤出屏幕。 */
        int screenW = a.getResources().getDisplayMetrics().widthPixels;
        int screenH = a.getResources().getDisplayMetrics().heightPixels;
        boolean land = a.getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE || screenW > screenH;
        int cols = land ? 4 : 3;
        final LinearLayout grid = Ui.col(a);
        /* 网格整体退出玻璃按压层：缩略图自己会吃掉竖向 MOVE，导致外层 ScrollView 收不到滑动。
           选中描边仍然保留，只是不再做倾斜/光斑。 */
        grid.setTag(R.id.tag_glass_skip_touch, Boolean.TRUE);

        /* 内置图网格：横屏 4 列、竖屏 3 列；缩略图 CENTER_CROP，不拉伸 */
        for (int base = 0; base < WallpaperStore.WALLS.length; base += cols) {
            LinearLayout row = Ui.row(a);
            row.setGravity(Gravity.TOP);
            for (int col = 0; col < cols; col++) {
                int idx = base + col;
                if (col > 0) row.addView(Ui.hspacer(a, 8));
                if (idx < WallpaperStore.WALLS.length) {
                    final int index = idx;
                    View tile = tile(a, p, index + 1, WallpaperStore.WALLS[index], land,
                            new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            selected[0] = WallpaperStore.optionKey(index);
                            GlassWallpaperView.preview(a, WallpaperStore.option(a, index));
                            markSelected(tiles, index);
                            markExtra(extraTiles, extraKeys, null);
                        }
                    }, new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            final String key = WallpaperStore.optionKey(index);
                            WallpaperPreview.showRes(a, p, WallpaperStore.WALLS[index],
                                    String.format(java.util.Locale.US, "%02d", index + 1), new Runnable() {
                                        @Override public void run() {
                                            selected[0] = key;
                                            GlassWallpaperView.preview(a, WallpaperStore.option(a, index));
                                            markSelected(tiles, index);
                                            markExtra(extraTiles, extraKeys, null);
                                        }
                                    }, new Runnable() {
                                        @Override public void run() {
                                            selected[0] = key;
                                            WallpaperStore.setKey(a, key);
                                            GlassWallpaperView.cancelPreview(a);
                                            if (holder[0] != null) holder[0].dismiss();
                                            afterApply.run();
                                        }
                                    });
                        }
                    });
                    tiles[index] = tile;
                    row.addView(tile, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                } else {
                    row.addView(new View(a), new LinearLayout.LayoutParams(0, 1, 1f));
                }
            }
            grid.addView(row);
            grid.addView(Ui.spacer(a, 8));
        }

        /* 已下载的在线壁纸：跟内置图同一种缩略图，点一下即可直接选用。 */
        List<WallpaperStore.Online> online = WallpaperStore.online(a);
        if (!online.isEmpty()) {
            TextView onlineHead = Ui.tv(a, a.getString(R.string.wallpaper_online_section), 12.5f, p.textSub, true);
            onlineHead.setPadding(Ui.dp(a, 3), Ui.dp(a, 4), 0, Ui.dp(a, 8));
            grid.addView(onlineHead);
            hasOnlineHead[0] = true;
            for (int base = 0; base < online.size(); base += cols) {
                LinearLayout row = Ui.row(a);
                row.setGravity(Gravity.TOP);
                for (int col = 0; col < cols; col++) {
                    int idx = base + col;
                    if (col > 0) row.addView(Ui.hspacer(a, 8));
                    if (idx < online.size()) {
                        final WallpaperStore.Online item = online.get(idx);
                        View cell = tileFile(a, p, item.author, item.file, land,
                                new View.OnClickListener() {
                            @Override public void onClick(View v) {
                                WallpaperPreview.showLocal(a, p, item, new Runnable() {
                                    @Override public void run() {
                                        selected[0] = item.key;
                                        GlassWallpaperView.preview(a, WallpaperStore.resolve(a, item.key));
                                        markSelected(tiles, -1);
                                        markExtra(extraTiles, extraKeys, item.key);
                                    }
                                }, new Runnable() {
                                    @Override public void run() {
                                        selected[0] = item.key;
                                        WallpaperStore.setKey(a, item.key);
                                        GlassWallpaperView.cancelPreview(a);
                                        if (holder[0] != null) holder[0].dismiss();
                                        afterApply.run();
                                    }
                                });
                            }
                        });
                        extraTiles.add(cell);
                        extraKeys.add(item.key);
                        row.addView(cell, new LinearLayout.LayoutParams(0,
                                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                    } else {
                        row.addView(new View(a), new LinearLayout.LayoutParams(0, 1, 1f));
                    }
                }
                grid.addView(row);
                grid.addView(Ui.spacer(a, 8));
            }
        }

        /* 随机：每次启动抽一张，同一次启动内保持不变 */
        LinearLayout randomRow = Ui.row(a);
        randomRow.setGravity(Gravity.CENTER_VERTICAL);
        randomRow.setPadding(Ui.dp(a, 12), Ui.dp(a, 7), Ui.dp(a, 12), Ui.dp(a, 7));
        randomRow.setBackground(GlassStyle.row(a, p.primary));
        TextView q = Ui.tv(a, "?", 22, p.primary, true);
        randomRow.addView(q, new LinearLayout.LayoutParams(Ui.dp(a, 36), Ui.dp(a, 36)));
        TextView rt = Ui.tv(a, a.getString(R.string.wallpaper_random), 14, p.text, true);
        rt.setMaxLines(2);
        randomRow.addView(rt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        randomRow.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                selected[0] = WallpaperStore.RANDOM;
                GlassWallpaperView.preview(a, WallpaperStore.resolve(a, WallpaperStore.RANDOM));
                markSelected(tiles, -1);
                markExtra(extraTiles, extraKeys, null);
            }
        });
        Ui.glassPress(a, randomRow);

        /* 自定义：从系统相册挑一张，等比缩小后保存到应用目录 */
        LinearLayout custom = Sheet.row(a, p, a.getString(R.string.wallpaper_custom_upload),
                land ? "" : a.getString(R.string.wallpaper_custom_hint), p.text);
        custom.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                selected[0] = WallpaperStore.CUSTOM;
                markSelected(tiles, -1);
                markExtra(extraTiles, extraKeys, null);
                if (holder[0] != null) holder[0].dismiss();
                pickCustom(a, afterApply);
            }
        });

        /* 下载完成不重开整页：把新图直接追加到当前弹窗的“在线壁纸”网格里。 */
        final Runnable refreshDownloads = new Runnable() {
            @Override public void run() {
                List<WallpaperStore.Online> latest = WallpaperStore.online(a);
                List<WallpaperStore.Online> fresh = new ArrayList<WallpaperStore.Online>();
                for (WallpaperStore.Online item : latest) {
                    if (!extraKeys.contains(item.key)) fresh.add(item);
                }
                if (fresh.isEmpty()) return;
                if (!hasOnlineHead[0]) {
                    TextView head = Ui.tv(a, a.getString(R.string.wallpaper_online_section),
                            12.5f, p.textSub, true);
                    head.setPadding(Ui.dp(a, 3), Ui.dp(a, 4), 0, Ui.dp(a, 8));
                    grid.addView(head);
                    hasOnlineHead[0] = true;
                }
                for (int base = 0; base < fresh.size(); base += cols) {
                    LinearLayout row = Ui.row(a);
                    row.setGravity(Gravity.TOP);
                    for (int col = 0; col < cols; col++) {
                        int idx = base + col;
                        if (col > 0) row.addView(Ui.hspacer(a, 8));
                        if (idx < fresh.size()) {
                            final WallpaperStore.Online item = fresh.get(idx);
                            View cell = tileFile(a, p, item.author, item.file, land,
                                    new View.OnClickListener() {
                                @Override public void onClick(View v) {
                                    WallpaperPreview.showLocal(a, p, item, new Runnable() {
                                        @Override public void run() {
                                            selected[0] = item.key;
                                            GlassWallpaperView.preview(a, WallpaperStore.resolve(a, item.key));
                                            markSelected(tiles, -1);
                                            markExtra(extraTiles, extraKeys, item.key);
                                        }
                                    }, new Runnable() {
                                        @Override public void run() {
                                            selected[0] = item.key;
                                            WallpaperStore.setKey(a, item.key);
                                            GlassWallpaperView.cancelPreview(a);
                                            if (holder[0] != null) holder[0].dismiss();
                                            afterApply.run();
                                        }
                                    });
                                }
                            });
                            extraTiles.add(cell);
                            extraKeys.add(item.key);
                            row.addView(cell, new LinearLayout.LayoutParams(0,
                                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                        } else {
                            row.addView(new View(a), new LinearLayout.LayoutParams(0, 1, 1f));
                        }
                    }
                    grid.addView(row);
                    grid.addView(Ui.spacer(a, 8));
                }
            }
        };

        /* 在线入口：公开图源只做“点击下载”，不会自动联网换背景。 */
        LinearLayout onlineEntry = Sheet.row(a, p, a.getString(R.string.wallpaper_online_entry),
                a.getString(R.string.wallpaper_online_entry_hint), p.primary);
        onlineEntry.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                OnlineWallpaperPicker.show(a, p, refreshDownloads);
            }
        });

        LinearLayout apply = Sheet.row(a, p, a.getString(R.string.wallpaper_apply), "", p.primary);
        apply.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                WallpaperStore.setKey(a, selected[0]);
                GlassWallpaperView.cancelPreview(a);
                if (holder[0] != null) holder[0].dismiss();
                afterApply.run();
            }
        });

        LinearLayout cancel = Sheet.row(a, p, a.getString(R.string.wallpaper_cancel), "", p.textSub);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                GlassWallpaperView.cancelPreview(a);
                if (holder[0] != null) holder[0].dismiss();
            }
        });

        if (land) {
            /* 横屏：左边滚动网格，右边随机 / 在线 / 自定义，底部固定应用与取消。
               右侧自己也是滚动区，矮窗口下不会被裁掉。 */
            GlassTouch.detach(randomRow);
            GlassTouch.detach(onlineEntry);
            GlassTouch.detach(custom);
            LinearLayout mid = Ui.row(a);
            mid.setGravity(Gravity.TOP);
            ScrollView sv = new ScrollView(a);
            sv.setFillViewport(false);
            sv.setClipToPadding(false);
            sv.setVerticalScrollBarEnabled(true);
            sv.setScrollbarFadingEnabled(false);
            sv.addView(grid, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            mid.addView(sv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
            mid.addView(Ui.hspacer(a, 12));
            LinearLayout side = Ui.col(a);
            side.addView(randomRow, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            side.addView(Ui.spacer(a, 8));
            side.addView(onlineEntry, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            side.addView(Ui.spacer(a, 8));
            side.addView(custom, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            side.setTag(R.id.tag_glass_skip_touch, Boolean.TRUE);
            ScrollView sideScroll = new ScrollView(a);
            sideScroll.setFillViewport(false);
            sideScroll.setVerticalScrollBarEnabled(true);
            sideScroll.setScrollbarFadingEnabled(false);
            sideScroll.addView(side, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            mid.addView(sideScroll, new LinearLayout.LayoutParams(Ui.dp(a, 236),
                    ViewGroup.LayoutParams.MATCH_PARENT));
            body.addView(mid, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

            /* 应用/取消固定在底部，不跟右侧三行挤在同一列：横屏矮窗口下也一定点得到。 */
            LinearLayout landActions = Ui.row(a);
            landActions.setGravity(Gravity.CENTER_VERTICAL);
            landActions.addView(apply, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            landActions.addView(Ui.hspacer(a, 8));
            landActions.addView(cancel, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            body.addView(landActions);
        } else {
            /* 只让 12 图网格滚动：随机与自定义固定在上方，不会被「应用」压住 */
            ScrollView sv = new ScrollView(a);
            sv.setFillViewport(false);
            sv.setClipToPadding(false);
            sv.setVerticalScrollBarEnabled(true);
            sv.setScrollbarFadingEnabled(false);
            sv.addView(grid, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            body.addView(onlineEntry);
            body.addView(Ui.spacer(a, 6));
            body.addView(sv, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
            body.addView(Ui.spacer(a, 6));
            body.addView(randomRow);
            body.addView(Ui.spacer(a, 6));
            body.addView(custom);
            body.addView(Ui.spacer(a, 6));
            body.addView(apply);
            body.addView(cancel);
        }

        int currentIndex = WallpaperStore.optionIndex(original);
        markSelected(tiles, currentIndex);
        markExtra(extraTiles, extraKeys, original);
        holder[0] = Sheet.show(a, p, body, Sheet.heightDp(a, land ? 0.86f : 0.90f));
    }

    /** 只画一个选中的描边，不改变图片本身的比例。 */
    private static void markSelected(View[] tiles, int index) {
        for (int i = 0; i < tiles.length; i++) {
            View cell = tiles[i];
            if (cell == null) continue;
            Object ringObj = cell.getTag();
            if (ringObj instanceof View) ((View) ringObj).setVisibility(i == index ? View.VISIBLE : View.GONE);
        }
    }

    /** 在线下载图也共用同一个选中描边，但按 key 而不是内置序号判断。 */
    private static void markExtra(List<View> tiles, List<String> keys, String selectedKey) {
        for (int i = 0; i < tiles.size(); i++) {
            View cell = tiles.get(i);
            Object ringObj = cell.getTag();
            if (ringObj instanceof View) {
                ((View) ringObj).setVisibility(
                        keys.get(i).equals(selectedKey) ? View.VISIBLE : View.GONE);
            }
        }
    }

    /** 已下载图片的缩略图：从本地文件读，不联网；点一下即临时预览。 */
    private static View tileFile(Activity a, Palette p, String author, File file, boolean land,
                                 View.OnClickListener l) {
        LinearLayout cell = Ui.col(a);
        cell.setPadding(Ui.dp(a, 2), Ui.dp(a, 2), Ui.dp(a, 2), Ui.dp(a, 4));
        FrameLayout box = new FrameLayout(a);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(Ui.dp(a, 14));
        bg.setColor(p.chipBg);
        box.setBackground(bg);
        box.setClipToOutline(true);
        ImageView iv = new ImageView(a);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        try {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = 4;
            iv.setImageBitmap(BitmapFactory.decodeFile(file.getAbsolutePath(), opts));
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "WallpaperPicker"); }
        box.addView(iv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        TextView label = Ui.tv(a, author == null || author.length() == 0 ? "ONLINE" : author,
                10.5f, 0xFFFFFFFF, true);
        label.setShadowLayer(Ui.dp(a, 3), 0, 0, 0x99000000);
        label.setMaxLines(1);
        label.setEllipsize(android.text.TextUtils.TruncateAt.END);
        label.setPadding(Ui.dp(a, 6), Ui.dp(a, 4), Ui.dp(a, 6), 0);
        box.addView(label);
        View ring = new View(a);
        GradientDrawable ringBg = new GradientDrawable();
        ringBg.setCornerRadius(Ui.dp(a, 14));
        ringBg.setColor(0x00000000);
        ringBg.setStroke(Ui.dp(a, 2), p.primary);
        ring.setBackground(ringBg);
        ring.setVisibility(View.GONE);
        box.addView(ring, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        cell.addView(box, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(a, 58)));
        cell.setTag(ring);
        cell.setOnClickListener(l);
        return cell;
    }

    /** 单个缩略图：图片本身 CENTER_CROP，绝不拉伸；外包一层点击与选中描边。 */
    private static View tile(Activity a, Palette p, int number, int resId, boolean land,
                            View.OnClickListener l, View.OnClickListener lookClick) {
        LinearLayout cell = Ui.col(a);
        cell.setPadding(Ui.dp(a, 2), Ui.dp(a, 2), Ui.dp(a, 2), Ui.dp(a, 4));
        FrameLayout box = new FrameLayout(a);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(Ui.dp(a, 14));
        bg.setColor(p.chipBg);
        box.setBackground(bg);
        box.setClipToOutline(true);
        ImageView iv = new ImageView(a);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        iv.setImageResource(resId);
        box.addView(iv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        TextView n = Ui.tv(a, String.format(java.util.Locale.US, "%02d", number), 10.5f, 0xFFFFFFFF, true);
        n.setShadowLayer(Ui.dp(a, 3), 0, 0, 0x99000000);
        n.setPadding(Ui.dp(a, 6), Ui.dp(a, 4), 0, 0);
        box.addView(n);
        TextView look = Ui.tv(a, a.getString(R.string.wallpaper_online_view), 10, 0xFFFFFFFF, true);
        GradientDrawable lookBg = new GradientDrawable();
        lookBg.setCornerRadius(Ui.dp(a, 7));
        lookBg.setColor(0x99000000);
        look.setBackground(lookBg);
        look.setPadding(Ui.dp(a, 5), Ui.dp(a, 2), Ui.dp(a, 5), Ui.dp(a, 2));
        FrameLayout.LayoutParams lookLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lookLp.gravity = Gravity.BOTTOM | Gravity.END;
        lookLp.rightMargin = Ui.dp(a, 4);
        lookLp.bottomMargin = Ui.dp(a, 4);
        look.setOnClickListener(lookClick);
        box.addView(look, lookLp);
        View ring = new View(a);
        GradientDrawable ringBg = new GradientDrawable();
        ringBg.setCornerRadius(Ui.dp(a, 14));
        ringBg.setColor(0x00000000);
        ringBg.setStroke(Ui.dp(a, 2), p.primary);
        ring.setBackground(ringBg);
        ring.setVisibility(View.GONE);
        box.addView(ring, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        cell.addView(box, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(a, 58)));
        cell.setTag(ring);
        cell.setOnClickListener(l);
        return cell;
    }

    /** 设置页的“清除图片数据”：列出已下载在线壁纸和自定义图片，允许逐项勾选删除。 */
    public static void clearData(final Activity a, final Palette p, final Runnable after) {
        List<WallpaperStore.Online> online = WallpaperStore.online(a);
        boolean hasCustom = WallpaperStore.hasCustom(a);
        final Dialog[] holder = new Dialog[1];

        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, a.getString(R.string.clear_images_title)));
        body.addView(Sheet.note(a, p, a.getString(R.string.clear_images_note)));

        if (online.isEmpty() && !hasCustom) {
            body.addView(Sheet.note(a, p, a.getString(R.string.clear_images_none)));
            LinearLayout close = Sheet.row(a, p, a.getString(R.string.clear_images_cancel), null, p.textSub);
            close.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (holder[0] != null) holder[0].dismiss();
                }
            });
            body.addView(close);
            holder[0] = Sheet.show(a, p, body);
            return;
        }

        final Set<String> chosen = new LinkedHashSet<String>();
        final boolean[] customChosen = new boolean[1];

        LinearLayout checks = Ui.col(a);
        for (final WallpaperStore.Online item : online) {
            CheckBox cb = new CheckBox(a);
            cb.setText(a.getString(R.string.wallpaper_online_label, item.author)
                    + "  ·  " + item.id);
            cb.setTextSize(14);
            cb.setTextColor(p.text);
            cb.setPadding(Ui.dp(a, 2), Ui.dp(a, 2), Ui.dp(a, 2), Ui.dp(a, 2));
            LinearLayout row = Ui.row(a);
            row.setPadding(Ui.dp(a, 8), Ui.dp(a, 5), Ui.dp(a, 8), Ui.dp(a, 5));
            row.setBackground(GlassStyle.row(a, p.primary));
            row.addView(cb, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    cb.setChecked(!cb.isChecked());
                }
            });
            cb.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
                @Override public void onCheckedChanged(android.widget.CompoundButton buttonView, boolean isChecked) {
                    if (isChecked) chosen.add(item.key);
                    else chosen.remove(item.key);
                }
            });
            checks.addView(row);
            checks.addView(Ui.spacer(a, 6));
        }

        if (hasCustom) {
            CheckBox cb = new CheckBox(a);
            cb.setText(a.getString(R.string.clear_images_custom));
            cb.setTextSize(14);
            cb.setTextColor(p.text);
            cb.setPadding(Ui.dp(a, 2), Ui.dp(a, 2), Ui.dp(a, 2), Ui.dp(a, 2));
            LinearLayout row = Ui.row(a);
            row.setPadding(Ui.dp(a, 8), Ui.dp(a, 5), Ui.dp(a, 8), Ui.dp(a, 5));
            row.setBackground(GlassStyle.row(a, p.primary));
            row.addView(cb, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    cb.setChecked(!cb.isChecked());
                }
            });
            cb.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
                @Override public void onCheckedChanged(android.widget.CompoundButton buttonView, boolean isChecked) {
                    customChosen[0] = isChecked;
                }
            });
            checks.addView(row);
        }

        ScrollView sv = new ScrollView(a);
        sv.setFillViewport(false);
        sv.setClipToPadding(false);
        sv.addView(checks, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        body.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout clear = Sheet.row(a, p, a.getString(R.string.clear_images_ok), null, p.primary);
        clear.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (chosen.isEmpty() && !customChosen[0]) {
                    Toast.makeText(a, a.getString(R.string.clear_images_selected), Toast.LENGTH_SHORT).show();
                    return;
                }
                String current = WallpaperStore.key(a);
                boolean clearCustom = customChosen[0];
                int n = WallpaperStore.removeOnline(a, chosen);
                if (clearCustom) {
                    WallpaperStore.removeCustom(a);
                    n++;
                    if (WallpaperStore.CUSTOM.equals(current)) {
                        WallpaperStore.setKey(a, WallpaperStore.RANDOM);
                    }
                }
                if (chosen.contains(current)) {
                    WallpaperStore.setKey(a, WallpaperStore.RANDOM);
                }
                if (holder[0] != null) holder[0].dismiss();
                Toast.makeText(a, a.getString(R.string.clear_images_done, n), Toast.LENGTH_SHORT).show();
                if (after != null) after.run();
            }
        });
        body.addView(clear);

        LinearLayout cancel = Sheet.row(a, p, a.getString(R.string.clear_images_cancel), null, p.textSub);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
            }
        });
        body.addView(cancel);

        holder[0] = Sheet.show(a, p, body, Sheet.heightDp(a, 0.78f));
    }

    /** 打开系统图片选择器；结果由 Activity 转发到 {@link #onResult}。 */
    public static void pickCustom(Activity a, Runnable after) {
        pendingActivity = new WeakReference<Activity>(a);
        pendingAfter = after;
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("image/*");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            a.startActivityForResult(i, REQ_CUSTOM);
        } catch (Throwable t) {
            Toast.makeText(a, a.getString(R.string.wallpaper_custom_failed), Toast.LENGTH_SHORT).show();
        }
    }

    /** MainActivity 收到结果后转发；处理过返回 true。 */
    public static boolean onResult(Activity a, int requestCode, int resultCode, Intent data) {
        if (requestCode != REQ_CUSTOM) return false;
        if (resultCode != Activity.RESULT_OK || data == null || data.getData() == null) {
            GlassWallpaperView.cancelPreview(a);
            return true;
        }
        Uri uri = data.getData();
        boolean ok = WallpaperStore.saveCustom(a, uri);
        if (!ok) {
            Toast.makeText(a, a.getString(R.string.wallpaper_custom_failed), Toast.LENGTH_LONG).show();
            GlassWallpaperView.cancelPreview(a);
            return true;
        }
        GlassWallpaperView.cancelPreview(a);
        Runnable after = pendingAfter;
        pendingAfter = null;
        if (after != null) after.run();
        return true;
    }
}
