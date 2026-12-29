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
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

/**
 * 在线壁纸库：顶部分类 + 每页固定 20 张分页。
 * 分类来自免 Key 的公开图源；图片点击先看大图，下载完成后回到背景选择器。
 */
public final class OnlineWallpaperPicker {
    private OnlineWallpaperPicker() {}

    static void show(final Activity a, final Palette p, final Runnable onDownloaded) {
        final LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, a.getString(R.string.wallpaper_online_title)));
        body.addView(Sheet.note(a, p, a.getString(R.string.wallpaper_online_note)));

        final Dialog[] holder = new Dialog[1];

        LinearLayout catRow = Ui.row(a);
        catRow.setPadding(0, Ui.dp(a, 2), Ui.dp(a, 4), Ui.dp(a, 4));
        HorizontalScrollView catScroll = new HorizontalScrollView(a);
        catScroll.setHorizontalScrollBarEnabled(false);
        catScroll.setClipToPadding(false);
        catScroll.addView(catRow, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        body.addView(catScroll);

        final SearchEditText input = new SearchEditText(a);
        input.setTextSize(13);
        input.setTextColor(p.text);
        input.setGravity(Gravity.CENTER);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setMaxLines(1);
        input.setMaxEms(4);
        input.setPadding(Ui.dp(a, 2), Ui.dp(a, 3), Ui.dp(a, 2), Ui.dp(a, 3));
        input.setBackground(null);
        input.setImeOptions(EditorInfo.IME_ACTION_DONE);
        SearchBox.fix(a, input);

        final TextView prev = Ui.tv(a, "‹", 22, p.primary, true);
        prev.setGravity(Gravity.CENTER);
        prev.setPadding(Ui.dp(a, 8), 0, Ui.dp(a, 6), 0);
        final TextView next = Ui.tv(a, "›", 22, p.primary, true);
        next.setGravity(Gravity.CENTER);
        next.setPadding(Ui.dp(a, 6), 0, Ui.dp(a, 8), 0);

        /* 输入框和「跳转」放进同一个胶囊，视觉与点击都绑定在一起；
           点「跳转」直接走和 › 完全相同的 load(target)，不需要先按 ›。 */
        final TextView jump = Ui.tv(a, a.getString(R.string.wallpaper_page_jump), 12, p.onPrimary, true);
        jump.setGravity(Gravity.CENTER);
        jump.setPadding(Ui.dp(a, 6), 0, Ui.dp(a, 6), 0);
        jump.setBackground(Ui.bg(a, p.primary, 7));
        final LinearLayout jumpBox = Ui.row(a);
        jumpBox.setGravity(Gravity.CENTER_VERTICAL);
        jumpBox.setPadding(Ui.dp(a, 2), Ui.dp(a, 2), Ui.dp(a, 3), Ui.dp(a, 2));
        jumpBox.setBackground(Ui.bgStroke(a, p.surfaceAlt, 9, p.divider, 1));
        jumpBox.addView(input, new LinearLayout.LayoutParams(Ui.dp(a, 48), Ui.dp(a, 32)));
        jumpBox.addView(jump, new LinearLayout.LayoutParams(Ui.dp(a, 44), Ui.dp(a, 32)));

        final TextView total = Ui.tv(a, a.getString(R.string.wallpaper_page_total,
                OnlineWallpapers.defaultCategory().pages), 12.5f, p.textSub);

        LinearLayout pager = Ui.row(a);
        pager.setGravity(Gravity.CENTER_VERTICAL);
        pager.addView(prev);
        pager.addView(Ui.tv(a, a.getString(R.string.wallpaper_page_label) + " ",
                12.5f, p.textSub));
        pager.addView(jumpBox);
        pager.addView(Ui.hspacer(a, 8));
        pager.addView(total);
        pager.addView(new View(a), new LinearLayout.LayoutParams(0, 1, 1f));
        pager.addView(next);
        body.addView(pager);

        final TextView status = Ui.tv(a, a.getString(R.string.wallpaper_online_loading),
                12.5f, p.textSub);
        status.setPadding(0, Ui.dp(a, 4), 0, Ui.dp(a, 6));
        body.addView(status);

        final ScrollView sv = new ScrollView(a);
        sv.setFillViewport(false);
        sv.setClipToPadding(false);
        sv.setVerticalScrollBarEnabled(true);
        sv.setScrollbarFadingEnabled(false);
        final LinearLayout list = Ui.col(a);
        /* 列表整体退出玻璃按压层，缩略图不能抢走 ScrollView 的竖向滑动。 */
        list.setTag(R.id.tag_glass_skip_touch, Boolean.TRUE);
        sv.addView(list, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        body.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout retry = Sheet.row(a, p, a.getString(R.string.wallpaper_online_retry), null, p.primary);
        retry.setVisibility(View.GONE);
        body.addView(retry);

        LinearLayout close = Sheet.row(a, p, a.getString(R.string.wallpaper_cancel), null, p.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
            }
        });
        body.addView(close);

        final Pager pagerState = new Pager(a, p, status, list, sv, retry, holder, total, onDownloaded);
        pagerState.input = input;
        pagerState.prev = prev;
        pagerState.next = next;

        final TextView[] chips = new TextView[OnlineWallpapers.CATEGORIES.length];
        for (int i = 0; i < OnlineWallpapers.CATEGORIES.length; i++) {
            final OnlineWallpapers.Category cat = OnlineWallpapers.CATEGORIES[i];
            TextView chip = Ui.tv(a, a.getString(cat.labelRes), 12, p.chipText, true);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(Ui.dp(a, 12), Ui.dp(a, 7), Ui.dp(a, 12), Ui.dp(a, 7));
            chip.setBackground(chipBg(a, p, cat == pagerState.category));
            chip.setTextColor(cat == pagerState.category ? p.onPrimary : p.chipText);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    pagerState.select(cat, chips);
                }
            });
            chips[i] = chip;
            catRow.addView(chip);
            if (i < OnlineWallpapers.CATEGORIES.length - 1) catRow.addView(Ui.hspacer(a, 6));
        }

        prev.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (pagerState.page > 1) pagerState.load(pagerState.page - 1);
            }
        });
        next.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (pagerState.page < pagerState.category.pages) {
                    pagerState.load(pagerState.page + 1);
                }
            }
        });
        jump.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { pagerState.jump(); }
        });
        input.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(TextView v, int actionId, android.view.KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_DONE
                        || (event != null && event.getKeyCode() == android.view.KeyEvent.KEYCODE_ENTER
                        && event.getAction() == android.view.KeyEvent.ACTION_UP)) {
                    pagerState.jump();
                    return true;
                }
                return false;
            }
        });
        retry.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { pagerState.load(pagerState.page); }
        });

        holder[0] = Sheet.show(a, p, body, Sheet.heightDp(a, 0.74f));
        pagerState.load(1);
    }

    private static GradientDrawable chipBg(Activity a, Palette p, boolean on) {
        GradientDrawable d = Ui.bg(a, on ? p.primary : p.chipBg, 11);
        if (!on) d.setStroke(Math.max(1, Ui.dp(a, 1)), p.divider);
        return d;
    }

    private static final class Pager {
        final Activity a;
        final Palette p;
        final TextView status;
        final LinearLayout list;
        final LinearLayout retry;
        final ScrollView scroll;
        final Dialog[] holder;
        final TextView total;
        final Runnable onDownloaded;
        SearchEditText input;
        TextView prev;
        TextView next;
        OnlineWallpapers.Category category = OnlineWallpapers.defaultCategory();
        int page = 1;
        boolean loading;
        int requestSeq = 0;

        Pager(Activity a, Palette p, TextView status, LinearLayout list, ScrollView scroll,
              LinearLayout retry, Dialog[] holder, TextView total, Runnable onDownloaded) {
            this.a = a; this.p = p; this.status = status; this.list = list;
            this.scroll = scroll; this.retry = retry; this.holder = holder;
            this.total = total; this.onDownloaded = onDownloaded;
        }

        void select(OnlineWallpapers.Category cat, TextView[] chips) {
            if (cat == null) return;
            if (cat == category) {
                load(1);
                return;
            }
            category = cat;
            for (int i = 0; i < chips.length; i++) {
                boolean on = OnlineWallpapers.CATEGORIES[i] == cat;
                chips[i].setBackground(chipBg(a, p, on));
                chips[i].setTextColor(on ? p.onPrimary : p.chipText);
            }
            total.setText(a.getString(R.string.wallpaper_page_total, cat.pages));
            load(1);
        }

        void jump() {
            input.clearFocus();
            InputMethodManager imm = (InputMethodManager) a.getSystemService(Activity.INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(input.getWindowToken(), 0);
            int target;
            try {
                target = Integer.parseInt(input.getText().toString().trim());
            } catch (Throwable t) {
                target = -1;
            }
            if (target < 1 || target > category.pages) {
                Toast.makeText(a, a.getString(R.string.wallpaper_page_invalid,
                        category.pages), Toast.LENGTH_SHORT).show();
                input.setText(String.valueOf(page));
                return;
            }
            load(target);
        }

        void load(int target) {
            // 每次翻页立即生效：不等待、也不依赖上一页是否加载完成。
            // 每次点击都会作废旧请求，旧页晚到的结果直接丢弃。
            final int page = Math.max(1, Math.min(category.pages, target));
            final OnlineWallpapers.Category cat = category;
            final int seq = ++requestSeq;
            this.page = page;
            loading = true;
            input.setText(String.valueOf(page));
            prev.setAlpha(page > 1 ? 1f : 0.35f);
            next.setAlpha(page < cat.pages ? 1f : 0.35f);
            retry.setVisibility(View.GONE);
            list.removeAllViews();
            list.setVisibility(View.GONE);
            status.setVisibility(View.VISIBLE);

            // 已经预取过的页直接在 UI 线程铺出来，点击就是真正的“翻过去”。
            List<OnlineWallpapers.Item> cached = OnlineWallpapers.cachedPage(cat, page);
            if (cached != null && !cached.isEmpty()) {
                loading = false;
                status.setText(a.getString(R.string.wallpaper_current,
                        a.getString(cat.labelRes), page, cat.pages));
                fill(cached);
                list.setVisibility(View.VISIBLE);
                scroll.scrollTo(0, 0);
                OnlineWallpapers.prefetch(cat, page + 1);
                if (page > 1) OnlineWallpapers.prefetch(cat, page - 1);
                return;
            }

            status.setText(a.getString(R.string.wallpaper_current_loading,
                    a.getString(cat.labelRes), page, cat.pages));
            a.getWindow().getDecorView().postDelayed(new Runnable() {
                @Override public void run() {
                    if (seq == requestSeq && loading) {
                        status.setText(a.getString(R.string.wallpaper_current_slow,
                                a.getString(cat.labelRes), page, cat.pages));
                        retry.setVisibility(View.VISIBLE);
                    }
                }
            }, 12000);
            new Thread(new Runnable() {
                @Override public void run() {
                    final List<OnlineWallpapers.Item> items = OnlineWallpapers.loadPage(cat, page);
                    a.runOnUiThread(new Runnable() {
                        @Override public void run() {
                            if (seq != requestSeq) return;
                            loading = false;
                            if (holder[0] == null || !holder[0].isShowing()) return;
                            if (items.isEmpty()) {
                                status.setText(a.getString(R.string.wallpaper_current_empty,
                                        a.getString(cat.labelRes), page, cat.pages));
                                retry.setVisibility(View.VISIBLE);
                                return;
                            }
                            status.setText(a.getString(R.string.wallpaper_current,
                                    a.getString(cat.labelRes), page, cat.pages));
                            fill(items);
                            list.setVisibility(View.VISIBLE);
                            scroll.scrollTo(0, 0);
                            OnlineWallpapers.prefetch(cat, page + 1);
                            if (page > 1) OnlineWallpapers.prefetch(cat, page - 1);
                        }
                    });
                }
            }, "fgh-online-list").start();
        }

        void fill(List<OnlineWallpapers.Item> items) {
            int w = a.getResources().getDisplayMetrics().widthPixels;
            int h = a.getResources().getDisplayMetrics().heightPixels;
            int cols = (a.getResources().getConfiguration().orientation
                    == android.content.res.Configuration.ORIENTATION_LANDSCAPE || w > h) ? 3 : 2;
            for (int base = 0; base < items.size(); base += cols) {
                LinearLayout row = Ui.row(a);
                row.setGravity(Gravity.TOP);
                for (int col = 0; col < cols; col++) {
                    int index = base + col;
                    if (col > 0) row.addView(Ui.hspacer(a, 8));
                    if (index < items.size()) {
                        row.addView(cell(items.get(index)), new LinearLayout.LayoutParams(0,
                                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                    } else {
                        row.addView(new View(a), new LinearLayout.LayoutParams(0, 1, 1f));
                    }
                }
                list.addView(row);
                list.addView(Ui.spacer(a, 8));
            }
        }

        View cell(final OnlineWallpapers.Item item) {
            LinearLayout cell = Ui.col(a);
            cell.setPadding(Ui.dp(a, 5), Ui.dp(a, 5), Ui.dp(a, 5), Ui.dp(a, 7));
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(Ui.dp(a, 14));
            bg.setColor(p.dark ? 0x22FFFFFF : 0x14000000);
            cell.setBackground(bg);

            FrameLayout box = new FrameLayout(a);
            box.setClipToOutline(true);
            GradientDrawable thumbBg = new GradientDrawable();
            thumbBg.setCornerRadius(Ui.dp(a, 12));
            thumbBg.setColor(p.chipBg);
            box.setBackground(thumbBg);
            ImageView iv = new ImageView(a);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            box.addView(iv, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            cell.addView(box, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(a, 126)));
            OnlineWallpapers.loadThumb(iv, item);

            TextView author = Ui.tv(a, a.getString(R.string.wallpaper_online_by,
                    item.author == null || item.author.length() == 0 ? "Public" : item.author),
                    11.5f, p.textSub, true);
            author.setMaxLines(1);
            author.setEllipsize(android.text.TextUtils.TruncateAt.END);
            author.setPadding(0, Ui.dp(a, 4), 0, 0);
            cell.addView(author);

            TextView action = Ui.tv(a, a.getString(R.string.wallpaper_online_view),
                    12, p.primary, true);
            action.setGravity(Gravity.CENTER);
            action.setPadding(0, Ui.dp(a, 4), 0, 0);
            cell.addView(action);

            cell.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    WallpaperPreview.showRemote(a, p, item, new Runnable() {
                        @Override public void run() {
                            if (holder[0] != null) holder[0].dismiss();
                            if (onDownloaded != null) onDownloaded.run();
                        }
                    });
                }
            });
            return cell;
        }
    }
}
