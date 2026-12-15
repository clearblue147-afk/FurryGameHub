package com.inkshelf.reader;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/** 在线搜索结果详情：独立页面，先看简介，再决定是否加入书架。 */
public class OnlineDetailActivity extends Activity {
    private Palette p;
    private String id, title, author, cover, desc;
    private List<String> languages = new ArrayList<>();
    private TextView addButton;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        
        SpringStyle.install(this);
p = Palette.of(this);
        getWindow().setStatusBarColor(p.bg);
        getWindow().setNavigationBarColor(p.bg);
        getWindow().getDecorView().setSystemUiVisibility(p.dark ? 0
                : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        id = getIntent().getStringExtra("id");
        title = getIntent().getStringExtra("title");
        author = getIntent().getStringExtra("author");
        cover = getIntent().getStringExtra("cover");
        desc = getIntent().getStringExtra("desc");
        ArrayList<String> ls = getIntent().getStringArrayListExtra("languages");
        if (ls != null) languages = ls;
        if (id == null || id.length() == 0) { finish(); return; }
        render();
    }

    private void render() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(p.bg);
        root.setPadding(0, statusHeight(), 0, 0);

        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(false);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 18), Ui.dp(this, 8), Ui.dp(this, 18), Ui.dp(this, 110));

        LinearLayout top = Ui.row(this);
        TextView back = Ui.tv(this, "‹", 27, p.primary, true);
        back.setGravity(Gravity.CENTER);
        back.setOnClickListener(v -> finish());
        top.addView(back, new LinearLayout.LayoutParams(Ui.dp(this, 38), Ui.dp(this, 42)));
        top.addView(Ui.tv(this, "作品详情", 18, p.text, true));
        col.addView(top);

        ImageView coverView = new ImageView(this);
        coverView.setScaleType(ImageView.ScaleType.CENTER_CROP);
        coverView.setBackground(Ui.bg(this, p.surfaceAlt, 16));
        ImageLoader.load(this, coverView, cover, p.surfaceAlt);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(Ui.dp(this, 128), Ui.dp(this, 178));
        clp.gravity = Gravity.CENTER_HORIZONTAL;
        clp.topMargin = Ui.dp(this, 14);
        col.addView(coverView, clp);

        TextView titleView = Ui.tv(this, title == null ? "未命名" : title, 21, p.text, true);
        titleView.setGravity(Gravity.CENTER);
        titleView.setPadding(0, Ui.dp(this, 16), 0, 0);
        col.addView(titleView);
        TextView authorView = Ui.tv(this, author == null || author.length() == 0 ? "作者未知" : author, 12, p.primary, true);
        authorView.setGravity(Gravity.CENTER);
        authorView.setPadding(0, Ui.dp(this, 6), 0, 0);
        col.addView(authorView);

        String langText = MangaDexSource.langLabels(languages);
        if (langText.length() > 0) {
            TextView lang = Ui.tv(this, "语言：" + langText, 10.5f, p.textSub);
            lang.setGravity(Gravity.CENTER);
            lang.setPadding(Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 4));
            col.addView(lang);
        }

        View line = new View(this);
        line.setBackgroundColor(p.divider);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 1));
        llp.topMargin = Ui.dp(this, 18);
        col.addView(line, llp);

        TextView head = Ui.tv(this, "简介", 15, p.text, true);
        head.setPadding(0, Ui.dp(this, 16), 0, Ui.dp(this, 6));
        col.addView(head);
        TextView body = Ui.tv(this, desc == null || desc.trim().length() == 0 ? "这部作品暂未提供简介。" : desc, 13, p.textSub);
        body.setLineSpacing(Ui.dp(this, 4), 1f);
        col.addView(body);

        TextView note = Ui.tv(this, "内容来自 MangaDex 公共 API；加入书架后才会下载章节与图片。", 10, p.textSub);
        note.setPadding(0, Ui.dp(this, 22), 0, 0);
        col.addView(note);
        sv.addView(col);
        root.addView(sv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout bottom = Ui.col(this);
        bottom.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 14));
        bottom.setBackground(Ui.bg(this, p.surface, 0));
        addButton = Ui.button(this, p, "加入书架", p.primary, p.onPrimary, 14);
        addButton.setOnClickListener(v -> addToShelf());
        bottom.addView(addButton, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 48)));
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.gravity = Gravity.BOTTOM;
        root.addView(bottom, blp);

        setContentView(root);
    }

    private void addToShelf() {
        if (addButton != null) { addButton.setEnabled(false); addButton.setText("正在读取章节…"); }
        MangaDexSource.loadManga(id, (manga, error) -> runOnUiThread(() -> {
            if (error != null || manga == null) {
                Tr.toast(this, "加载失败：" + error, Toast.LENGTH_LONG).show();
                if (addButton != null) { addButton.setEnabled(true); addButton.setText("加入书架"); }
                return;
            }
            if (manga.chapters.isEmpty()) {
                Tr.toast(this, "这部作品没有可读章节", Toast.LENGTH_SHORT).show();
                if (addButton != null) { addButton.setEnabled(true); addButton.setText("加入书架"); }
                return;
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
            Intent i = new Intent(this, BookDetailActivity.class);
            i.putExtra("id", manga.id);
            startActivity(i);
            finish();
        }));
    }

    private int statusHeight() {
        int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
        return id > 0 ? getResources().getDimensionPixelSize(id) : Ui.dp(this, 24);
    }
}
