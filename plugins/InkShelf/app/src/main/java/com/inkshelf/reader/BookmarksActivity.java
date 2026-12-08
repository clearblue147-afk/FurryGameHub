package com.inkshelf.reader;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.activity.ComponentActivity;

import com.inkshelf.feature.bookmarks.BookmarkData;
import com.inkshelf.feature.bookmarks.BookmarksViewFactory;

import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** 书签列表：数据从 Store 读出，渲染在 feature-bookmarks；长按删除改为行尾 ×。 */
public class BookmarksActivity extends ComponentActivity {
    private Palette p;
    private final List<BookmarkData.Row> rows = new ArrayList<>();

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        p = Palette.of(this);
        getWindow().setStatusBarColor(p.bg); getWindow().setNavigationBarColor(p.bg);
        getWindow().getDecorView().setSystemUiVisibility(p.dark ? 0
                : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        render();
    }

    private void render() {
        rows.clear();
        BookmarkData d = new BookmarkData();
        List<JSONObject> marks = Store.bookmarks(this);
        SimpleDateFormat fmt = new SimpleDateFormat("MM-dd HH:mm", Locale.CHINA);
        for (JSONObject o : marks) {
            BookmarkData.Row row = new BookmarkData.Row();
            row.at = o.optLong("at");
            row.id = o.optString("id");
            row.title = o.optString("title", "未命名");
            row.chapterTitle = o.optString("chapterTitle", "章节");
            row.page = o.optInt("page");
            row.chapter = o.optInt("chapter");
            row.time = fmt.format(new Date(row.at));
            d.rows.add(row); rows.add(row);
        }
        setContentView(BookmarksViewFactory.create(this, d, p.dark, this::onAction));
    }

    private void onAction(String action) {
        if (action.equals("clear")) { confirmClear(); return; }
        if (action.startsWith("delete:")) {
            long at = Long.parseLong(action.substring(7));
            new TrAlertDialogBuilder(this).setTitle("删除书签").setMessage("只删除这一条书签。")
                    .setPositiveButton("删除", (d, w) -> { Store.removeBookmark(this, at); render(); })
                    .setNegativeButton("取消", null).show();
            return;
        }
        if (!action.startsWith("open:")) return;
        long at = Long.parseLong(action.substring(5));
        BookmarkData.Row row = null;
        for (BookmarkData.Row r : rows) if (r.at == at) { row = r; break; }
        if (row == null) return;
        Intent i = new Intent(this, ReaderActivity.class);
        i.putExtra("id", row.id);
        i.putExtra("chapter", row.chapter);
        i.putExtra("page", row.page);
        startActivity(i);
    }

    private void confirmClear() {
        new TrAlertDialogBuilder(this).setMessage("清空全部书签？不会删除书架。")
                .setPositiveButton("清空", (d, w) -> { Store.clearBookmarks(this); render(); })
                .setNegativeButton("取消", null).show();
    }
}
