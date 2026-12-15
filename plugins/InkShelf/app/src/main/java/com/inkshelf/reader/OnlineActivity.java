package com.inkshelf.reader;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.activity.ComponentActivity;

import com.inkshelf.feature.online.OnlineData;
import com.inkshelf.feature.online.OnlineViewFactory;

import java.util.ArrayList;
import java.util.List;

/** MangaDex 公共 API 搜索；15 部一页，页码固定在上方，加载完成后再替换列表。 */
public class OnlineActivity extends ComponentActivity {
    private static final int PAGE_SIZE = 15;
    private Palette p;
    private int searchRequest;
    private int page = 1;
    private int totalPages = 1;
    private boolean latestMode;
    private boolean loading;
    private String queryText = "";
    private String language = "";
    private final List<MangaDexSource.Result> rows = new ArrayList<>();

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        p = Palette.of(this);
        getWindow().setStatusBarColor(p.bg); getWindow().setNavigationBarColor(p.bg);
        getWindow().getDecorView().setSystemUiVisibility(p.dark ? 0
                : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        search("");
    }

    private void search(String q) {
        queryText = q == null ? "" : q.trim();
        latestMode = false;
        language = "";
        totalPages = 1;
        loadPage(1);
    }

    private void latest() {
        queryText = "";
        latestMode = true;
        language = "";
        totalPages = 1;
        loadPage(1);
    }

    private void filterLanguage(String code) {
        language = code == null ? "" : code;
        totalPages = 1;
        loadPage(1);
    }

    private void loadPage(int wanted) {
        if (loading) return;
        page = Math.max(1, Math.min(Math.max(1, totalPages), wanted));
        loading = true;
        rows.clear();
        render(loadingText());
        final int request = ++searchRequest;
        final int offset = (page - 1) * PAGE_SIZE;
        MangaDexSource.SearchCb cb = (list, error) -> runOnUiThread(() -> {
            if (request != searchRequest) return;
            loading = false;
            handle(list, error);
        });
        if (latestMode) MangaDexSource.latest(offset, language, cb);
        else MangaDexSource.search(queryText, offset, language, cb);
    }

    private String loadingText() {
        return "正在加载第 " + page + " 页，共 " + Math.max(1, totalPages) + " 页…";
    }

    private void handle(List<MangaDexSource.Result> list, String error) {
        if (error != null) {
            render("加载失败：" + error + "\n点页码重试，或重新搜索。");
            return;
        }
        rows.clear();
        if (list != null) rows.addAll(list);
        int total = MangaDexSource.lastTotal;
        totalPages = Math.max(1, (total + PAGE_SIZE - 1) / PAGE_SIZE);
        if (page > totalPages) page = totalPages;
        String status;
        if (rows.isEmpty()) status = "第 " + page + " / " + totalPages + " 页没有结果。换个关键词或语言试试。";
        else status = "MangaDex 共 " + total + " 部 · 第 " + page + " / " + totalPages + " 页 · 本页 " + rows.size() + " 部";
        render(status);
    }

    private void render(String status) {
        OnlineData d = new OnlineData();
        d.query = queryText; d.status = status; d.language = language;
        d.page = page; d.totalPages = totalPages; d.loading = loading;
        d.loadingText = loadingText();
        for (MangaDexSource.Result r : rows) {
            OnlineData.Row row = new OnlineData.Row();
            row.id = r.id; row.title = r.title; row.author = r.author; row.desc = r.desc; row.cover = r.cover;
            row.languages = langNames(r.languages);
            d.rows.add(row);
        }
        setContentView(OnlineViewFactory.create(this, d, p.dark, this::onAction));
    }

    private void onAction(String action) {
        if (action.equals("latest")) { latest(); return; }
        if (action.startsWith("search:")) { search(action.substring(7)); return; }
        if (action.startsWith("lang:")) { filterLanguage(action.substring(5)); return; }
        if (action.startsWith("page:")) {
            try { loadPage(Integer.parseInt(action.substring(5).trim())); }
            catch (Throwable ignored) { Tr.toast(this, "请输入正确页码", Toast.LENGTH_SHORT).show(); }
            return;
        }
        if (action.startsWith("detail:")) { showDetail(action.substring(7)); return; }
        if (!action.startsWith("add:")) return;
        addToShelf(action.substring(4));
    }

    private MangaDexSource.Result find(String id) {
        for (MangaDexSource.Result r : rows) if (r.id.equals(id)) return r;
        return null;
    }

    /** 打开独立详情页；先看简介，再决定加入书架。 */
    private void showDetail(String id) {
        MangaDexSource.Result r = find(id);
        if (r == null) return;
        Intent i = new Intent(this, OnlineDetailActivity.class);
        i.putExtra("id", r.id);
        i.putExtra("title", r.title);
        i.putExtra("author", r.author);
        i.putExtra("cover", r.cover);
        i.putExtra("desc", r.desc);
        i.putStringArrayListExtra("languages", new ArrayList<>(r.languages));
        startActivity(i);
    }

    private void addToShelf(String id) {
        AlertDialog d = new TrAlertDialogBuilder(this).setTitle("加入书架")
                .setMessage("正在读取章节…").setCancelable(false).create();
        d.show();
        SpringStyle.animateDialog(d);
        MangaDexSource.loadManga(id, (manga, error) -> runOnUiThread(() -> {
            d.dismiss();
            if (error != null || manga == null) {
                Tr.toast(this, "加载失败：" + error, Toast.LENGTH_LONG).show(); return;
            }
            if (manga.chapters.isEmpty()) {
                Tr.toast(this, "这部作品没有可读章节", Toast.LENGTH_SHORT).show(); return;
            }
            Store.Manga old = Store.manga(manga.id, this);
            if (old != null) {
                for (Store.Chapter fresh : manga.chapters) {
                    for (Store.Chapter saved : old.chapters) {
                        if (fresh.remoteId != null && fresh.remoteId.equals(saved.remoteId)) {
                            fresh.pages.clear(); fresh.pages.addAll(saved.pages);
                            fresh.read = saved.read;
                            if (saved.pageCount > 0) fresh.pageCount = saved.pageCount;
                            break;
                        }
                    }
                }
                manga.chapterIndex = old.chapterIndex;
                manga.pageIndex = old.pageIndex;
                manga.readingMs = old.readingMs;
                manga.category = old.category;
                manga.favorite = old.favorite;
            }
            Store.save(this, manga);
            Tr.toast(this, "已加入书架：" + manga.chapters.size() + " 章", Toast.LENGTH_SHORT).show();
            Intent i = new Intent(this, BookDetailActivity.class); i.putExtra("id", manga.id); startActivity(i);
        }));
    }

    private String langNames(List<String> codes) {
        return MangaDexSource.langLabels(codes);
    }

}
