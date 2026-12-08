package com.inkshelf.reader;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.activity.ComponentActivity;

import com.inkshelf.feature.history.HistoryData;
import com.inkshelf.feature.history.HistoryViewFactory;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** 阅读历史：数据与分组由 app 生成，列表渲染在 feature-history。 */
public class HistoryActivity extends ComponentActivity {
    private Palette p;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        p = Palette.of(this);
        getWindow().setStatusBarColor(p.bg); getWindow().setNavigationBarColor(p.bg);
        getWindow().getDecorView().setSystemUiVisibility(p.dark ? 0
                : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        render();
    }

    private void render() {
        HistoryData d = new HistoryData();
        List<Store.HistoryEntry> hs = Store.history(this);
        SimpleDateFormat day = new SimpleDateFormat("yyyy-MM-dd", Locale.CHINA);
        SimpleDateFormat time = new SimpleDateFormat("HH:mm", Locale.CHINA);
        String lastDay = "";
        for (Store.HistoryEntry h : hs) {
            HistoryData.Row row = new HistoryData.Row();
            row.id = h.id; row.title = h.title; row.cover = h.cover;
            String dd = day.format(new Date(h.at));
            row.day = dd.equals(lastDay) ? "" : dd;
            lastDay = dd;
            row.time = time.format(new Date(h.at));
            row.subtitle = "继续阅读";
            d.rows.add(row);
        }
        setContentView(HistoryViewFactory.create(this, d, p.dark, this::onAction));
    }

    private void onAction(String id) {
        if (id.equals("clear")) { confirmClear(); return; }
        if (!id.startsWith("open:")) return;
        String bookId = id.substring(5);
        Store.Manga m = Store.manga(bookId, this);
        if (m == null || (m.pages.isEmpty() && m.chapters.isEmpty())) {
            new TrAlertDialogBuilder(this).setMessage("这本已不在书架，或原文件夹已不可访问。")
                    .setPositiveButton("知道了", null).show();
            return;
        }
        startActivity(new Intent(this, ReaderActivity.class).putExtra("id", m.id));
    }

    private void confirmClear() {
        new TrAlertDialogBuilder(this).setTitle("清空历史")
                .setMessage("只会删除阅读时间线，不会删除书架条目和原文件夹。")
                .setPositiveButton("清空", (d, w) -> { Store.clearHistory(this); render(); })
                .setNegativeButton("取消", null).show();
    }
}
