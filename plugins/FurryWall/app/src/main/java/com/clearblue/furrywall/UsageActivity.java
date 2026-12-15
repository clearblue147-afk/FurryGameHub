package com.clearblue.furrywall;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONObject;

import java.util.List;

/** 本机使用记录：显示实际应用过的壁纸，点卡片可再次预览。 */
public final class UsageActivity extends Activity {
    private GridLayout grid;
    private TextView empty;
    private TextView count;

    @Override protected void attachBaseContext(Context base) {
        super.attachBaseContext(LocaleHelper.wrap(base));
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        
        SpringStyle.install(this);
getWindow().setStatusBarColor(MintPalette.BG);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(MintPalette.BG);

        LinearLayout page = MintUi.col(this);
        root.addView(page, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout top = MintUi.row(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(MintUi.dp(this, 12), MintUi.dp(this, 10), MintUi.dp(this, 12), MintUi.dp(this, 8));
        TextView back = MintUi.tv(this, "‹", 22, MintPalette.TEXT, true);
        back.setGravity(Gravity.CENTER);
        back.setPadding(MintUi.dp(this, 8), 0, MintUi.dp(this, 8), 0);
        back.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { finish(); } });
        top.addView(back);
        LinearLayout titles = MintUi.col(this);
        titles.addView(MintUi.tv(this, "使用记录", 21, MintPalette.TEXT, true));
        count = MintUi.tv(this, "", 10, MintPalette.TEXT_SUB);
        titles.addView(count);
        top.addView(titles, new LinearLayout.LayoutParams(0, -2, 1f));
        page.addView(top, new LinearLayout.LayoutParams(-1, -2));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        LinearLayout content = MintUi.col(this);
        content.setPadding(MintUi.dp(this, 12), MintUi.dp(this, 6), MintUi.dp(this, 12), MintUi.dp(this, 24));
        empty = MintUi.tv(this, "还没有使用记录。\n应用壁纸后会在这里出现。", 13, MintPalette.TEXT_SUB);
        empty.setGravity(Gravity.CENTER);
        empty.setPadding(0, MintUi.dp(this, 80), 0, 0);
        content.addView(empty, new LinearLayout.LayoutParams(-1, -2));
        grid = new GridLayout(this);
        grid.setColumnCount(2);
        grid.setAlignmentMode(GridLayout.ALIGN_BOUNDS);
        content.addView(grid, new LinearLayout.LayoutParams(-1, -2));
        scroll.addView(content, new FrameLayout.LayoutParams(-1, -2));
        page.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        setContentView(root);
    }

    @Override protected void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        if (grid == null) return;
        List<WallpaperItem> items = UsageLog.list(this);
        count.setText(items.size() + " 张 · 只存在本机");
        empty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        grid.removeAllViews();
        for (WallpaperItem w : items) grid.addView(new WallCard(this, w, cardListener), cardParams());
    }

    private final WallCard.Listener cardListener = new WallCard.Listener() {
        @Override public void onOpen(WallpaperItem item) { open(item); }
        @Override public void onFavorite(WallpaperItem item, boolean nowFavorite) { }
        @Override public void onQuickApply(WallpaperItem item) { open(item); }
    };

    private void open(WallpaperItem item) {
        try {
            Intent i = new Intent(this, ViewerActivity.class);
            i.putExtra("item", item.toJson().toString());
            startActivity(i);
        } catch (Throwable ignored) {
        }
    }

    private GridLayout.LayoutParams cardParams() {
        GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
        lp.width = 0;
        lp.height = GridLayout.LayoutParams.WRAP_CONTENT;
        lp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
        lp.setMargins(MintUi.dp(this, 4), MintUi.dp(this, 4), MintUi.dp(this, 4), MintUi.dp(this, 4));
        return lp;
    }
}
