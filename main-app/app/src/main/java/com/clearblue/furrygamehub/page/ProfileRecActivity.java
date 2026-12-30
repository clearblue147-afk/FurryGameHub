package com.clearblue.furrygamehub.page;

import com.clearblue.furrygamehub.R;
import com.clearblue.furrygamehub.L10n;
import com.clearblue.furrygamehub.LocaleHelper;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.app.Activity;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/**
 * 我的推荐：把自己觉得好用的条目挑出来，配一句推荐语。
 *
 * 一条推荐 = 库里的某个条目（type + index）+ 一句自定义推荐语（200 字以内，只允许常规字符）。
 * 列表按 50 条一页，翻页不动页面结构，只重建列表区。
 */
public class ProfileRecActivity extends Activity implements com.clearblue.furrygamehub.ui.Refreshable {

    private static final int PAGE = 50;

    private Palette p;
    private LayoutCfg cfg;
    private boolean glass;
    private BounceScrollView scroll;
    private GlassParallax parallax;
    private LinearLayout listBox;
    private LinearLayout pager;
    private int page;

    /** 下拉刷新：这一页把自己重建一遍，数据重新读。 */
    @Override public void reload() {
        try { recreate(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "ProfileRecActivity"); }
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        try { CrashLog.install(getApplicationContext()); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "ProfileRecActivity"); }
        try { AppLog.init(getApplicationContext()); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "ProfileRecActivity"); }
        applyTheme();
        p = Palette.of(this);
        cfg = LayoutCfg.compute(this);
        Ui.setScale(cfg.textScale * LocaleHelper.fontFactor(this));
        setContentView(build());
        com.clearblue.furrygamehub.ui.GlassLayer.attach(this);
        render();
    }

    @Override protected void onResume() {
        super.onResume();
        if (parallax != null) parallax.start();
        if (glass && scroll != null) {
            GlassWallpaperView.resync(this);
            GlassPageCapture.resumePage(this, scroll);
        }
        if (listBox != null) render();
    }

    @Override protected void onPause() {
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

    private String tr(String zh, String tw, String en) {
        return L10n.tr(this, zh, tw, en);
    }

    private View build() {
        glass = GlassStyle.on(this);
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
            parallax = new GlassParallax(this, backdrop);
        } else {
            parallax = null;
        }

        scroll = new BounceScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);
        if (glass) scroll.setTag(R.id.tag_glass_page_root, Boolean.TRUE);
        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, glass ? 18 : 22) + SystemBars.left(),
                Ui.dp(this, glass ? 14 : 18) + SystemBars.top(),
                Ui.dp(this, glass ? 18 : 22) + SystemBars.right(),
                Ui.dp(this, 26) + SystemBars.bottom());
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
            TextView title = Ui.tv(this, tr("我的推荐", "我的推薦", "My picks"), 22, p.text, true);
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
            col.addView(Ui.tv(this, tr("我的推荐", "我的推薦", "My picks"), 24, p.text, true));
        }

        TextView sub = Ui.tv(this,
                tr("在应用详情页右上角点「推荐」就能加一条，推荐语最多 200 字，只能用常规字符。这里按 50 条一页翻。",
                        "在應用詳情頁右上角點「推薦」就能加一條，推薦語最多 200 字，只能用常規字元。這裡按 50 條一頁翻。",
                        "Tap Recommend at the top of an app page to add one; the note is up to 200 characters of ordinary text. 50 per page."),
                13, p.textSub);
        sub.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 14));
        col.addView(sub);

        listBox = Ui.col(this);
        col.addView(listBox);
        pager = Ui.row(this);
        pager.setGravity(Gravity.CENTER_VERTICAL);
        pager.setPadding(0, Ui.dp(this, 14), 0, 0);
        col.addView(pager);

        root.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (glass) GlassPageCapture.attach(scroll);
        return root;
    }

    private void render() {
        if (listBox == null) return;
        listBox.removeAllViews();
        List<ProfileStore.Rec> all = ProfileStore.recs(this);
        if (all.isEmpty()) {
            LinearLayout card = card();
            TextView none = Ui.tv(this, tr("还没有推荐。去应用详情页点右上角「推荐」加一条。",
                    "還沒有推薦。去應用詳情頁點右上角「推薦」加一條。",
                    "No picks yet. Open an app page and tap Recommend at the top."), 13, p.textSub);
            if (glass) GlassPages.legible(this, p, none);
            card.addView(none);
            listBox.addView(card);
            pager.removeAllViews();
            return;
        }

        int pages = (all.size() + PAGE - 1) / PAGE;
        if (page >= pages) page = pages - 1;
        if (page < 0) page = 0;
        int from = page * PAGE;
        int to = Math.min(all.size(), from + PAGE);

        LinearLayout card = card();
        for (int i = from; i < to; i++) {
            final ProfileStore.Rec rec = all.get(i);
            LinearLayout r = Ui.col(this);
            r.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));

            LinearLayout headRow = Ui.row(this);
            headRow.setGravity(Gravity.CENTER_VERTICAL);
            TextView t = Ui.tv(this, rec.title, 14.5f, p.text, true);
            t.setSingleLine(true);
            if (glass) GlassPages.legible(this, p, t);
            headRow.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView edit = Ui.tv(this, tr("改推荐语", "改推薦語", "Edit note"), 11.5f, p.primary, true);
            edit.setPadding(Ui.dp(this, 8), Ui.dp(this, 5), Ui.dp(this, 6), Ui.dp(this, 5));
            edit.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    ProfileEdit.showRecNote(ProfileRecActivity.this, p, rec.type, rec.index, rec.title,
                            new Runnable() {
                                @Override public void run() { render(); }
                            });
                }
            });
            headRow.addView(edit);

            TextView del = Ui.tv(this, tr("移除", "移除", "Remove"), 11.5f, p.textSub, true);
            del.setPadding(Ui.dp(this, 6), Ui.dp(this, 5), Ui.dp(this, 2), Ui.dp(this, 5));
            del.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    ProfileStore.removeRec(ProfileRecActivity.this, rec.type, rec.index);
                    render();
                }
            });
            headRow.addView(del);
            r.addView(headRow);

            String desc = rec.desc == null ? "" : rec.desc.trim();
            TextView d = Ui.tv(this, desc.length() == 0 ? tr("（没有推荐语）", "（沒有推薦語）", "(no note)")
                    : desc, 12.5f, p.textSub);
            d.setPadding(0, Ui.dp(this, 4), 0, 0);
            d.setLineSpacing(Ui.dp(this, 2), 1f);
            if (glass) GlassPages.legible(this, p, d);
            r.addView(d);

            card.addView(r);
            if (i < to - 1) {
                View line = new View(this);
                line.setBackgroundColor(p.divider);
                card.addView(line, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(this, 0.8f))));
            }
        }
        listBox.addView(card);
        listBox.addView(Ui.spacer(this, 8));

        pager.removeAllViews();
        TextView info = Ui.tv(this, (page + 1) + " / " + pages + tr(" 页 · 共 ", " 頁 · 共 ", " of ")
                + all.size() + tr(" 条", " 條", ""), 12, p.textSub);
        pager.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (page > 0) pager.addView(btn(tr("上一页", "上一頁", "Prev"), new View.OnClickListener() {
            @Override public void onClick(View v) { page--; render(); }
        }));
        if (page < pages - 1) pager.addView(btn(tr("下一页", "下一頁", "Next"), new View.OnClickListener() {
            @Override public void onClick(View v) { page++; render(); }
        }));
    }

    private TextView btn(String text, View.OnClickListener l) {
        TextView t = Ui.tv(this, text, 12.5f, glass ? p.text : p.primary, true);
        t.setPadding(Ui.dp(this, 14), Ui.dp(this, 7), Ui.dp(this, 14), Ui.dp(this, 7));
        if (glass) {
            t.setBackground(GlassStyle.button(this, p.primary, false));
            Ui.glassPress(this, t);
        } else {
            t.setBackground(Ui.bg(this, Ui.tint(this, p.dark ? 0x22FFFFFF : 0x1416B98C), 18f));
        }
        t.setPadding(Ui.dp(this, 14), Ui.dp(this, 7), Ui.dp(this, 14), Ui.dp(this, 7));
        t.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = Ui.dp(this, 8);
        t.setLayoutParams(lp);
        return t;
    }

    private LinearLayout card() {
        LinearLayout c = Ui.col(this);
        c.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        c.setBackground(glass ? GlassStyle.panel(this, 16f) : Ui.bg(this, p.surface, 16));
        return c;
    }

    @Override public void onConfigurationChanged(android.content.res.Configuration nc) {
        super.onConfigurationChanged(nc);
        /* 清单里声明了 configChanges，系统不会重建；不重建的话横屏后还是竖屏那套宽度，
           内容被拉扁、搜索框被挤。这里主动按新窗口重算一次。 */
        Ui.rebuildOnConfigChange(this);
    }
}
