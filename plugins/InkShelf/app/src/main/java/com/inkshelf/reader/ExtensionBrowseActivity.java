package com.inkshelf.reader;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

import androidx.activity.ComponentActivity;

import com.inkshelf.extension.ExtChapter;
import com.inkshelf.extension.ExtManga;
import com.inkshelf.extension.ExtensionRuntime;
import com.inkshelf.feature.online.OnlineData;
import com.inkshelf.feature.online.OnlineViewFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 单个扩展源的搜索/热门页；结果可加入书架，阅读时由 RemoteSource 调扩展取图片。 */
public class ExtensionBrowseActivity extends ComponentActivity {
    private Palette p;
    private String pkg;
    private long sourceId;
    private String sourceName;
    private final Map<String, ExtManga> results = new HashMap<>();
    private int requestNo;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        p = Palette.of(this);
        getWindow().setStatusBarColor(p.bg); getWindow().setNavigationBarColor(p.bg);
        pkg = getIntent().getStringExtra("pkg");
        sourceId = getIntent().getLongExtra("sourceId", 0);
        sourceName = getIntent().getStringExtra("sourceName");
        search("");
    }

    private void search(String q) {
        int req = ++requestNo;
        render("正在搜索…", q);
        ExtensionRuntime.search(pkg, sourceId, q, (list, error) -> runOnUiThread(() -> {
            if (req != requestNo) return;
            results.clear();
            if (list != null) for (ExtManga m : list) results.put(m.url, m);
            String status = error != null ? "加载失败：" + error
                    : (list == null || list.isEmpty() ? "没有结果，换个关键词或看热门。" : "找到 " + list.size() + " 部；点一部加入书架。");
            render(status, q);
        }));
    }

    private void render(String status, String query) {
        OnlineData d = new OnlineData();
        d.query = query; d.status = (sourceName == null ? "" : sourceName + " · ") + status;
        for (ExtManga m : results.values()) {
            OnlineData.Row r = new OnlineData.Row();
            r.id = m.url; r.title = m.title; r.author = m.author; r.desc = m.description; r.cover = m.cover;
            d.rows.add(r);
        }
        setContentView(OnlineViewFactory.create(this, d, p.dark, this::onAction));
    }

    private void onAction(String action) {
        if (action.startsWith("search:")) { search(action.substring(7)); return; }
        if (action.equals("latest")) { search(""); return; }
        if (!action.startsWith("add:")) return;
        String url = action.substring(4);
        ExtManga m = results.get(url);
        if (m == null) return;
        AlertDialog d = new TrAlertDialogBuilder(this).setTitle("加入书架").setMessage("正在读取章节…")
                .setCancelable(false).create();
        d.show();
        SpringStyle.animateDialog(d);
        ExtensionRuntime.loadChapters(pkg, sourceId, m.url, m.title, m.author, m.description, m.cover, (chapters, error) -> runOnUiThread(() -> {
            d.dismiss();
            if (error != null || chapters == null || chapters.isEmpty()) {
                Tr.toast(this, "读取章节失败：" + (error == null ? "没有章节" : error), Toast.LENGTH_LONG).show();
                return;
            }
            Store.Manga manga = new Store.Manga();
            manga.id = "ext:" + pkg + ":" + sourceId + ":" + Integer.toHexString(m.url.hashCode());
            manga.title = m.title; manga.author = m.author; manga.cover = m.cover;
            manga.source = "扩展 · " + sourceName;
            manga.extPkg = pkg; manga.extSourceId = sourceId;
            manga.category = Store.defaultCategory(this); manga.favorite = true;
            manga.updated = System.currentTimeMillis();
            for (int i = 0; i < chapters.size(); i++) {
                ExtChapter ec = chapters.get(i);
                Store.Chapter ch = new Store.Chapter();
                ch.id = manga.id + "-c" + i; ch.title = ec.title; ch.remoteId = ec.url;
                ch.pageCount = 0;
                manga.chapters.add(ch);
            }
            manga.total = 0; manga.unread = manga.chapters.size();
            Store.save(this, manga);
            Tr.toast(this, "已加入书架：" + manga.chapters.size() + " 章", Toast.LENGTH_SHORT).show();
            Intent i = new Intent(this, BookDetailActivity.class); i.putExtra("id", manga.id); startActivity(i);
        }));
    }
}
