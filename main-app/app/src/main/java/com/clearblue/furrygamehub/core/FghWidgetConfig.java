package com.clearblue.furrygamehub.core;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 添加桌面小组件时选择点击后打开哪里。 */
public class FghWidgetConfig extends Activity {
    private int id = AppWidgetManager.INVALID_APPWIDGET_ID;
    private Palette p;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Intent i = getIntent();
        if (i != null) id = i.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
        setResult(RESULT_CANCELED);
        p = Palette.of(this);
        LinearLayout root = Ui.col(this);
        FrameLayout page = new FrameLayout(this);
        if (!com.clearblue.furrygamehub.ui.SpringStyle.paintPaper(this, page)) page.setBackgroundColor(p.bg);
        if (com.clearblue.furrygamehub.ui.GlassStyle.on(this)) {
            page.addView(new com.clearblue.furrygamehub.ui.GlassWallpaperView(this,
                            com.clearblue.furrygamehub.wallpaper.WallpaperStore.resolve(this)),
                    new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT));
            page.addView(new com.clearblue.furrygamehub.ui.GlassSheenView(this),
                    new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT));
        }
        root.setPadding(Ui.dp(this, 20), Ui.dp(this, 24), Ui.dp(this, 20), Ui.dp(this, 20));
        root.addView(Ui.tv(this, "小组件点击后打开", 22, p.text, true));
        root.addView(Ui.tv(this, "以后可以在桌面长按小组件重新选择。", 12.5f, p.textSub));
        root.addView(Ui.spacer(this, 14));
        root.addView(choice("主软件首页", 0));
        root.addView(choice("下载中心", 1));
        root.addView(choice("维护中心", 2));
        page.addView(root, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        GlassPages.legibleTree(this, p, page);
        setContentView(page);
        com.clearblue.furrygamehub.ui.GlassLayer.attach(this);
    }

    private TextView choice(String label, final int target) {
        TextView t = Ui.tv(this, label, 15, p.text, true);
        t.setPadding(Ui.dp(this, 14), Ui.dp(this, 13), Ui.dp(this, 14), Ui.dp(this, 13));
        t.setBackground(Ui.bg(this, p.surfaceAlt, 12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, 8);
        t.setLayoutParams(lp);
        t.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                getSharedPreferences("fgh_widget", MODE_PRIVATE).edit()
                        .putInt("target", target).apply();
                if (id != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    Intent r = new Intent();
                    r.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
                    setResult(RESULT_OK, r);
                }
                finish();
            }
        });
        return t;
    }

    @Override public void onConfigurationChanged(android.content.res.Configuration nc) {
        super.onConfigurationChanged(nc);
        /* 清单里声明了 configChanges，系统不会重建；不重建的话横屏后还是竖屏那套宽度，
           内容被拉扁、搜索框被挤。这里主动按新窗口重算一次。 */
        Ui.rebuildOnConfigChange(this);
    }
}
