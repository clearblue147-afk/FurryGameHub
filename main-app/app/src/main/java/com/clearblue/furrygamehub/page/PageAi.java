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
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * AI 官网页：栏式列表（图标 + 名称 + 简介），点击进入该站点自己的详情页。
 * 拟人立绘不再作为列表卡片背景，统一在详情页里作为插图展示。
 */
public class PageAi extends FrameLayout {

    private final Activity a;
    private final Palette p;
    private static int scrollPos = 0;

    public PageAi(Activity a, Palette p, LayoutCfg cfg, Pages.Host host) {
        super(a);
        this.a = a;
        this.p = p;
        DataStore d = DataStore.get(a);

        Pages.PageShell shell = Pages.shell(this, a, p, cfg);
        Pages.header(a, p, shell.header, a.getString(R.string.ai_title), a.getString(R.string.ai_subtitle, d.aiSites.size()));

        for (int i = 0; i < d.aiSites.size(); i++) shell.body.addView(row(d.aiSites.get(i), i));
        if (shell.scroll != null) {
            shell.scroll.post(new Runnable() {
                @Override public void run() { shell.scroll.scrollTo(0, scrollPos); }
            });
            if (android.os.Build.VERSION.SDK_INT >= 23) {
                shell.scroll.setOnScrollChangeListener(new View.OnScrollChangeListener() {
                    @Override public void onScrollChange(View v, int x, int y, int ox, int oy) {
                        scrollPos = y;
                    }
                });
            }
        }
        Fx.appearOnScroll(shell.body, LocaleHelper.animFactor(a));
    }

    /** 栏式行：图标（有则显示）+ 名称 + 简介。 */
    private View row(DataStore.AiSite s, final int index) {
        LinearLayout wrap = Ui.col(a);
        wrap.setPadding(Ui.dp(a, 2), Ui.dp(a, 4), Ui.dp(a, 2), Ui.dp(a, 4));

        LinearLayout r = Ui.row(a);
        r.setMinimumHeight(Ui.dp(a, 76));
        r.setPadding(Ui.dp(a, 14), Ui.dp(a, 10), Ui.dp(a, 14), Ui.dp(a, 10));

        int icon = Ui.drawable(a, s.iconRes);
        if (icon != 0) {
            ImageView iv = new ImageView(a);
            iv.setImageResource(icon);
            r.addView(iv, new LinearLayout.LayoutParams(Ui.dp(a, 42), Ui.dp(a, 42)));
            r.addView(Ui.hspacer(a, 12));
        }

        LinearLayout t = Ui.col(a);
        t.addView(Ui.tv(a, s.name, 15, p.text, true));
        if (nz(s.desc).length() > 0) {
            TextView d = Ui.tv(a, s.desc, 12.5f, p.textSub);
            d.setMaxLines(2);
            d.setEllipsize(TextUtils.TruncateAt.END);
            t.addView(d);
        }
        r.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (!SeenStore.isSeen(a, DetailActivity.TYPE_AI, index)) {
            TextView badge = Ui.tv(a, L10n.newBadge(a), 10.5f, p.primary, true);
            badge.setPadding(Ui.dp(a, 7), Ui.dp(a, 3), Ui.dp(a, 7), Ui.dp(a, 3));
            badge.setBackground(Ui.bg(a, p.surfaceAlt, 8));
            r.addView(badge);
        }

        Ui.clickable(a, r, p, 12);
        r.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                DetailActivity.open(a, DetailActivity.TYPE_AI, index, s.name);
            }
        });

        wrap.addView(r, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return wrap;
    }

    /** 库里的空字段是 NULL，任何字符串判断先过这里，避免 .length() 撞 null。 */
    private static String nz(String v) { return v == null ? "" : v; }
}