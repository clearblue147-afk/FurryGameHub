package com.inkshelf.reader;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.ComponentActivity;

import com.inkshelf.feature.detail.BookDetailData;
import com.inkshelf.feature.detail.BookDetailViewFactory;

/** 详情页：数据由 app 读 Store，渲染在 feature-detail 的 Compose 页面。 */
public class BookDetailActivity extends ComponentActivity {
    private Store.Manga manga;
    private Palette p;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        p = Palette.of(this);
        getWindow().setStatusBarColor(p.bg);
        getWindow().setNavigationBarColor(p.bg);
        getWindow().getDecorView().setSystemUiVisibility(p.dark ? 0
                : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        manga = Store.manga(getIntent().getStringExtra("id"), this);
        if (manga == null) { finish(); return; }
        render();
    }

    private void render() {
        BookDetailData d = new BookDetailData();
        d.title = manga.title; d.source = manga.source; d.author = manga.author == null ? "" : manga.author;
        d.cover = manga.cover; d.path = manga.path == null ? "" : manga.path;
        d.desc = manga.desc == null ? "" : manga.desc;
        d.chapterCount = manga.chapters.size(); d.totalPages = manga.total;
        d.mangaDex = "MangaDex".equals(manga.source);
        java.util.List<String> meta = new java.util.ArrayList<>();
        if (manga.volume != null && manga.volume.length() > 0) meta.add("第 " + manga.volume + " 卷");
        if (manga.year > 0) meta.add(String.valueOf(manga.year));
        d.meta = android.text.TextUtils.join(" · ", meta);
        if (manga.trackStatus != null && manga.trackStatus.length() > 0) {
            d.trackLine = "AniList · " + Tracker.statusLabel(manga.trackStatus)
                    + (manga.trackScore > 0 ? " · " + manga.trackScore + " 分" : "")
                    + " · 进度 " + manga.trackProgress + "/" + manga.chapters.size();
        } else if (manga.anilistId > 0) {
            d.trackLine = "AniList · 已绑定（未设状态）";
        } else {
            d.trackLine = "";
        }
        d.progressPercent = manga.total <= 0 ? 0 : (int) ((manga.total - manga.unread) * 100f / manga.total);
        d.progressText = d.progressPercent + "% 已读";
        int ci = Math.max(0, Math.min(manga.chapterIndex, Math.max(0, manga.chapters.size() - 1)));
        d.cacheLabel = OfflineCache.chapterCached(this, manga, ci) ? "已缓存" : "缓存本章";
        for (int i = 0; i < manga.chapters.size(); i++) {
            Store.Chapter ch = manga.chapters.get(i);
            int pages = ch.pages.isEmpty() ? ch.pageCount : ch.pages.size();
            String pageText = pages > 0 ? pages + " 页" : "在线章节";
            d.chapters.add(new BookDetailData.ChapterRow(ch.title, pageText, ch.read, i == manga.chapterIndex));
        }
        setContentView(BookDetailViewFactory.create(this, d, p.dark, this::onAction));
    }

    private void onAction(String id) {
        if (id.startsWith("chapter:")) {
            int index = Integer.parseInt(id.substring(8));
            manga.chapterIndex = index; manga.pageIndex = 0; Store.save(this, manga); open(index, 0); return;
        }
        switch (id) {
            case "continue": open(manga.chapterIndex, manga.pageIndex); break;
            case "restart": open(0, 0); break;
            case "cache_current": cacheCurrent(); break;
            case "cache_all": cacheAll(); break;
            case "refresh": refresh(); break;
            case "track": trackDialog(); break;
        }
    }

    /** 未绑定先按书名搜 AniList；绑定后设置状态、评分与已读章节进度。 */
    private void trackDialog() {
        if (manga.anilistId <= 0) {
            Tr.toast(this, "正在 AniList 搜索同名漫画…", android.widget.Toast.LENGTH_SHORT).show();
            Tracker.search(manga.title, (items, error) -> runOnUiThread(() -> {
                if (error != null) {
                    new TrAlertDialogBuilder(this).setTitle("AniList 搜索失败").setMessage(error)
                            .setPositiveButton("重试", (d, w) -> trackDialog())
                            .setNegativeButton("关闭", null).show();
                    return;
                }
                if (items == null || items.isEmpty()) {
                    Tr.toast(this, "AniList 没搜到同名漫画，可先在设置里填 Token 再重试",
                            android.widget.Toast.LENGTH_LONG).show();
                    return;
                }
                String[] names = new String[items.size()];
                for (int i = 0; i < items.size(); i++) names[i] = items.get(i).title + "  (#" + items.get(i).id + ")";
                new TrAlertDialogBuilder(this).setTitle("选择 AniList 作品")
                        .setItems(names, (d, w) -> {
                            manga.anilistId = items.get(w).id;
                            Store.save(this, manga);
                            trackDialog();
                        }).setNegativeButton("取消", null).show();
            }));
            return;
        }
        final String[] statuses = {"PLANNING", "CURRENT", "COMPLETED", "PAUSED", "DROPPED", ""};
        String[] labels = {"想读", "在读", "已读", "搁置", "放弃", "清除追踪"};
        int checked = 0;
        for (int i = 0; i < statuses.length; i++) if (statuses[i].equals(manga.trackStatus)) checked = i;
        new TrAlertDialogBuilder(this).setTitle("AniList 状态")
                .setSingleChoiceItems(labels, checked, (d, w) -> {
                    d.dismiss();
                    if (w == 5) {
                        manga.trackStatus = ""; Store.save(this, manga); render();
                        Tr.toast(this, "已清除本地追踪状态", android.widget.Toast.LENGTH_SHORT).show();
                        return;
                    }
                    manga.trackStatus = statuses[w];
                    askScore();
                }).show();
    }

    private void askScore() {
        String[] labels = new String[11];
        labels[0] = "不评分";
        for (int i = 1; i <= 10; i++) labels[i] = i + " 分";
        new TrAlertDialogBuilder(this).setTitle("AniList 评分")
                .setSingleChoiceItems(labels, Math.max(0, Math.min(10, manga.trackScore)), (d, w) -> {
                    manga.trackScore = w; d.dismiss(); saveTracker();
                }).setNegativeButton("取消", null).show();
    }

    private void saveTracker() {
        manga.trackProgress = Store.readChapters(manga);
        Store.save(this, manga);
        render();
        String token = Tracker.token(this);
        if (token == null || token.length() == 0) {
            Tr.toast(this, "已保存本地追踪；到设置里填 AniList Token 后可同步",
                    android.widget.Toast.LENGTH_LONG).show();
            return;
        }
        Tracker.save(token, manga.anilistId, manga.trackStatus, manga.trackScore, manga.trackProgress,
                (ok, message) -> runOnUiThread(() -> {
                    Tr.toast(this, message, android.widget.Toast.LENGTH_LONG).show();
                    if (ok) render();
                }));
    }

    private void refresh() {
        final int before = manga.chapters.size();
        Tr.toast(this, "正在检查 MangaDex 更新…", android.widget.Toast.LENGTH_SHORT).show();
        MangaDexSource.refresh(manga, (next, error) -> runOnUiThread(() -> {
            if (error != null || next == null) {
                Tr.toast(this, "检查失败：" + error, android.widget.Toast.LENGTH_LONG).show(); return;
            }
            Store.save(this, next);
            int added = next.chapters.size() - before;
            Tr.toast(this, added > 0 ? "发现 " + added + " 个新章节" : "没有新章节，已同步",
                    android.widget.Toast.LENGTH_LONG).show();
            manga = next;
            render();
        }));
    }

    private void cacheCurrent() {
        if (manga.chapters.isEmpty()) return;
        int ci = Math.max(0, Math.min(manga.chapterIndex, manga.chapters.size() - 1));
        final int chapterNo = ci;
        if (manga.chapters.get(ci).pages.isEmpty() && manga.chapters.get(ci).remoteId != null
                && manga.chapters.get(ci).remoteId.length() > 0) {
            Tr.toast(this, "正在加载在线章节…", android.widget.Toast.LENGTH_SHORT).show();
            RemoteSource.loadPages(this, manga, manga.chapters.get(ci), (pages, error) -> runOnUiThread(() -> {
                if (error != null || pages == null) {
                    Tr.toast(this, "加载失败：" + error, android.widget.Toast.LENGTH_LONG).show(); return;
                }
                manga.chapters.get(chapterNo).pages.clear();
                manga.chapters.get(chapterNo).pages.addAll(pages);
                Store.save(this, manga);
                doCache(chapterNo);
            }));
            return;
        }
        doCache(ci);
    }

    private void doCache(int ci) {
        if (OfflineCache.chapterCached(this, manga, ci)) {
            new TrAlertDialogBuilder(this).setTitle("已缓存").setMessage("这一章已经在应用私有目录里，断网也能读。")
                    .setPositiveButton("知道了", null).show();
            return;
        }
        ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        TextView msg = Ui.tv(this, "准备缓存…", 11, p.textSub);
        LinearLayout box = Ui.col(this);
        box.setPadding(Ui.dp(this, 20), Ui.dp(this, 14), Ui.dp(this, 20), Ui.dp(this, 8));
        box.addView(Ui.tv(this, "缓存：" + manga.chapters.get(ci).title, 14, p.text, true));
        box.addView(bar); box.addView(msg);
        AlertDialog d = new TrAlertDialogBuilder(this).setView(box).setCancelable(false).create();
        d.show();
        SpringStyle.animateDialog(d);
        OfflineCache.cache(this, manga, ci, new OfflineCache.Callback() {
            @Override public void onProgress(int done, int total, String message) {
                bar.setProgress(total <= 0 ? 0 : done * 100 / total);
                msg.setText(message);
            }
            @Override public void onDone(boolean ok, String message) {
                d.dismiss();
                Tr.toast(BookDetailActivity.this, message, android.widget.Toast.LENGTH_LONG).show();
                if (ok) render();
            }
        });
    }

    private void cacheAll() {
        if (manga.chapters.isEmpty()) return;
        boolean readable = false;
        for (Store.Chapter ch : manga.chapters)
            if (!ch.pages.isEmpty() || (ch.remoteId != null && ch.remoteId.length() > 0)) { readable = true; break; }
        if (!readable) {
            Tr.toast(this, "没有可缓存的章节", android.widget.Toast.LENGTH_SHORT).show(); return;
        }
        int added = DownloadQueue.enqueueManga(this, manga);
        Tr.toast(this, added == 0 ? "全部章节都已缓存"
                : "已加入后台队列：" + added + " 章，可在通知栏查看进度", android.widget.Toast.LENGTH_LONG).show();
        render();
    }

    private void open(int chapter, int page) {
        Intent i = new Intent(this, ReaderActivity.class);
        i.putExtra("id", manga.id);
        i.putExtra("chapter", chapter);
        i.putExtra("page", page);
        startActivity(i);
    }
}
