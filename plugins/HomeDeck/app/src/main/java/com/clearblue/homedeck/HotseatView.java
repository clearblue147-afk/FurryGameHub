package com.clearblue.homedeck;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * AOSP 风格 Hotseat：上方固定应用槽，下方保留桌面入口。
 * 只呈现和转发点击，不直接改配置；应用图标永远保留原色。
 */
final class HotseatView extends LinearLayout {

    interface Host {
        DeskConfig cfg();
        void openPanel();
        void openDrawer();
        void openRecents();
        void openSearch();
        void backToSystem();
        void launchApp(String pkg);
        void appMenu(String pkg);
    }

    private final Host host;
    private final LinearLayout appRow;
    private final LinearLayout controlRow;
    private final List<TextView> glyphs = new ArrayList<>();
    private final List<View> tiles = new ArrayList<>();

    HotseatView(Context c, Host host) {
        super(c);
        this.host = host;
        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER_HORIZONTAL);
        appRow = new LinearLayout(c);
        appRow.setOrientation(HORIZONTAL);
        appRow.setGravity(Gravity.CENTER);
        addView(appRow, new LinearLayout.LayoutParams(-1, -2));
        controlRow = new LinearLayout(c);
        controlRow.setOrientation(HORIZONTAL);
        controlRow.setGravity(Gravity.CENTER);
        addView(controlRow, new LinearLayout.LayoutParams(-1, -2));
    }

    void rebuild() {
        appRow.removeAllViews();
        controlRow.removeAllViews();
        glyphs.clear();
        tiles.clear();
        DeskConfig cfg = host.cfg();

        // 底栏不再显示任何应用图标，也不再显示“后台”等功能入口。
        appRow.setVisibility(View.GONE);
        controlRow.setVisibility(View.GONE);
        setVisibility(View.GONE);
    }

    void recolor(int accent, int text, int panel, int stroke) {
        for (int i = 0; i < tiles.size(); i++) {
            View tile = tiles.get(i);
            GradientDrawable gd = new GradientDrawable();
            gd.setColor(panel);
            gd.setCornerRadius(dp(16));
            gd.setStroke(dp(1), stroke);
            tile.setBackground(gd);
            glyphs.get(i).setTextColor(accent);
            if (tile instanceof LinearLayout) {
                LinearLayout row = (LinearLayout) tile;
                if (row.getChildCount() > 1 && row.getChildAt(1) instanceof TextView) {
                    ((TextView) row.getChildAt(1)).setTextColor(text);
                }
            }
        }
        for (int i = 0; i < appRow.getChildCount(); i++) {
            View slot = appRow.getChildAt(i);
            if (slot instanceof LinearLayout) {
                LinearLayout row = (LinearLayout) slot;
                if (row.getChildCount() > 1 && row.getChildAt(1) instanceof TextView) {
                    ((TextView) row.getChildAt(1)).setTextColor(text);
                }
            }
        }
    }

    private void addApp(final DeskConfig.DeskItem item) {
        LinearLayout slot = new LinearLayout(getContext());
        slot.setOrientation(VERTICAL);
        slot.setGravity(Gravity.CENTER);
        slot.setPadding(dp(5), dp(1), dp(5), dp(3));
        ImageView icon = new ImageView(getContext());
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        if (getResources().getConfiguration().orientation
                == android.content.res.Configuration.ORIENTATION_LANDSCAPE) {
            icon.setRotation(90f);
        }
        IconCache.load(getContext(), icon, item.pkg);
        slot.addView(icon, new LinearLayout.LayoutParams(dp(42), dp(42)));
        TextView label = new TextView(getContext());
        label.setText(item.label != null && !item.label.isEmpty()
                ? item.label : IconCache.label(getContext().getPackageManager(), item.pkg));
        label.setTextSize(9.5f);
        label.setGravity(Gravity.CENTER);
        label.setMaxLines(1);
        label.setEllipsize(TextUtils.TruncateAt.END);
        label.setTextColor(0xFFF2F5F7);
        slot.addView(label, new LinearLayout.LayoutParams(-1, -2));
        slot.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { host.launchApp(item.pkg); }
        });
        slot.setOnLongClickListener(new OnLongClickListener() {
            @Override public boolean onLongClick(View v) {
                host.appMenu(item.pkg);
                return true;
            }
        });
        appRow.addView(slot, new LinearLayout.LayoutParams(0, -2, 1f));
    }

    private void addGap() {
        View v = new View(getContext());
        controlRow.addView(v, new LinearLayout.LayoutParams(dp(8), 1));
    }

    private void addTile(String glyph, String title, OnClickListener click) {
        LinearLayout tile = new LinearLayout(getContext());
        tile.setOrientation(HORIZONTAL);
        tile.setGravity(Gravity.CENTER_VERTICAL);
        tile.setPadding(dp(9), dp(7), dp(9), dp(7));
        tile.setOnClickListener(click);
        tile.setContentDescription(title);

        TextView g = new TextView(getContext());
        g.setText(glyph);
        g.setTextSize(16);
        g.setGravity(Gravity.CENTER);
        tile.addView(g);

        TextView t = new TextView(getContext());
        t.setText(title);
        t.setTextSize(10.5f);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setMaxLines(1);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setPadding(dp(5), 0, 0, 0);
        tile.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));

        controlRow.addView(tile, new LinearLayout.LayoutParams(0, -2, 1f));
        glyphs.add(g);
        tiles.add(tile);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
