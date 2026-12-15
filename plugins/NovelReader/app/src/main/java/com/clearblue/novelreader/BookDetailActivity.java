package com.clearblue.novelreader;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** 本地书详情：独立整页。 */
public final class BookDetailActivity extends Activity {
    private static final int REQ_COVER = 0x4E03;
    private Palette p;
    private Book book;
    private TextView status;
    private boolean firstResume = true;

    @Override protected void attachBaseContext(Context base) { super.attachBaseContext(LocaleHelper.wrap(base)); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        
        SpringStyle.install(this);
p = Palette.of(this);
        book = Store.find(this, getIntent().getStringExtra("book"));
        if (book == null) { Toast.makeText(this, L10n.t(this, "书不存在", "書不存在", "Book not found"), Toast.LENGTH_SHORT).show(); finish(); return; }
        setContentView(build());
    }

    @Override protected void onResume() {
        super.onResume();
        if (firstResume) { firstResume = false; return; }
        Book fresh = Store.find(this, getIntent().getStringExtra("book"));
        if (fresh == null) { finish(); return; }
        book = fresh;
        setContentView(build());
    }

    private View build() {
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(p.bg);
        LinearLayout head = Ui.row(this);
        Ui.pad(head, this, 14, 12, 14, 8);
        TextView back = Ui.chip(this, p, "‹ " + L10n.t(this, "返回", "返回", "Back"), false);
        back.setOnClickListener(v -> finish());
        head.addView(back);
        head.addView(Ui.hspacer(this, 10));
        head.addView(Ui.medium(this, L10n.t(this, "书籍详情", "書籍詳情", "Book details"), 16, p.text), Ui.lp(0, -2, 1));
        root.addView(head);

        ScrollView sv = new ScrollView(this);
        LinearLayout page = Ui.col(this);
        Ui.pad(page, this, 16, 8, 16, 28);
        sv.addView(page, new ScrollView.LayoutParams(-1, -2));
        root.addView(sv, Ui.lp(-1, 0, 1));

        LinearLayout hero = Ui.row(this);
        hero.setGravity(Gravity.TOP);
        LinearLayout info = Ui.col(this);
        info.addView(Ui.medium(this, book.title, 23, p.text));
        info.addView(Ui.spacer(this, 5));
        info.addView(Ui.text(this, book.author, 13, p.textSub, false));
        info.addView(Ui.spacer(this, 8));
        info.addView(Ui.text(this, book.count() + L10n.t(this, " 章", " 章", " chapters") + "  ·  " + Book.langName(book.lang), 12, p.primaryDeep, false));
        info.addView(Ui.spacer(this, 6));
        info.addView(Ui.text(this, book.source, 11.5f, p.textSub, false));
        hero.addView(info, Ui.lp(0, -2, 1));
        page.addView(hero);
        page.addView(Ui.spacer(this, 16));

        page.addView(sectionTitle(L10n.t(this, "简介", "簡介", "About")));
        LinearLayout about = card();
        String desc = book.description;
        if (desc == null || desc.trim().length() == 0) {
            desc = L10n.t(this,
                    "本地导入的书。正文只保存在本机；封面不显示，版面只用文字。",
                    "本地匯入的書。正文只保存在本機；封面不顯示，版面只用文字。",
                    "A locally imported book. Text stays on this device; covers are not shown and the layout uses text only.");
        }
        about.addView(Ui.text(this, desc, 13, p.textSub, false));
        page.addView(about);
        page.addView(Ui.spacer(this, 10));

        page.addView(sectionTitle(L10n.t(this, "阅读状态", "閱讀狀態", "Reading status")));
        LinearLayout st = card();
        st.addView(row2(L10n.t(this, "进度", "進度", "Progress"), book.lastRead > 0
                ? L10n.t(this, "第 ", "第 ", "Chapter ") + (book.progressChapter + 1) + L10n.t(this, " 章 · ", " 章 · ", " · ") + book.progressPercent + "%"
                : L10n.t(this, "尚未开始", "尚未開始", "Not started")));
        st.addView(row2(L10n.t(this, "章节", "章節", "Chapters"), String.valueOf(book.count())));
        st.addView(row2(L10n.t(this, "导入时间", "匯入時間", "Imported"), formatTime(book.created)));
        page.addView(st);
        page.addView(Ui.spacer(this, 18));

        TextView read = Ui.button(this, p, book.lastRead > 0 ? L10n.t(this, "继续阅读", "繼續閱讀", "Continue reading") : L10n.t(this, "开始阅读", "開始閱讀", "Start reading"), p.primary, Color.WHITE, 16);
        read.setOnClickListener(v -> {
            Intent i = new Intent(this, ReaderActivity.class);
            i.putExtra("book", book.id);
            i.putExtra("chapter", book.progressChapter);
            i.putExtra("percent", book.progressPercent);
            i.putExtra("offset", book.progressOffset);
            i.putExtra("fgh_lang", LocaleHelper.language(this));
            startActivity(i);
        });
        page.addView(read, Ui.lp(-1, Ui.dp(this, 50), 0));
        page.addView(Ui.spacer(this, 10));
        LinearLayout row = Ui.row(this);
        TextView chapters = Ui.button(this, p, L10n.t(this, "目录", "目錄", "Contents") + "（" + book.count() + "）", p.surfaceAlt, p.primaryDeep, 14);
        chapters.setOnClickListener(v -> showChapters());
        row.addView(chapters, Ui.lp(0, Ui.dp(this, 44), 1));
        page.addView(row);
        page.addView(Ui.spacer(this, 10));
        TextView del = Ui.text(this, L10n.t(this, "删除这本书", "刪除這本書", "Delete this book"), 12.5f, p.danger, false);
        del.setGravity(Gravity.CENTER);
        del.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setMessage(L10n.t(this, "只删除插件内的书与缓存，不会删原 ZIP。", "只刪除插件內的書與快取，不會刪原 ZIP。", "Only the copy inside this plugin is removed; the original ZIP is untouched."))
                .setPositiveButton(L10n.t(this, "删除", "刪除", "Delete"), (d, w) -> { Store.remove(this, book); finish(); })
                .setNegativeButton(L10n.t(this, "取消", "取消", "Cancel"), null).show());
        page.addView(del, Ui.lp(-1, Ui.dp(this, 42), 0));
        status = Ui.text(this, "", 12, p.textSub, false);
        page.addView(status);
        return root;
    }

    private void showChapters() {
        if (book.count() == 0) return;
        LinearLayout page = Ui.col(this);
        page.setBackgroundColor(p.bg);
        Ui.pad(page, this, 16, 12, 16, 20);
        LinearLayout top = Ui.row(this);
        TextView back = Ui.chip(this, p, "‹ " + L10n.t(this, "目录", "目錄", "Contents"), false);
        top.addView(back);
        top.addView(Ui.medium(this, book.title, 17, p.text), Ui.lp(0, -2, 1));
        page.addView(top);
        ScrollView sv = new ScrollView(this);
        LinearLayout list = Ui.col(this);
        for (int i = 0; i < book.count(); i++) {
            TextView t = Ui.text(this, (i + 1) + ". " + book.chapterTitle(i), 13, i == book.progressChapter ? p.primaryDeep : p.text, i == book.progressChapter);
            t.setPadding(Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10));
            t.setBackground(Ui.bg(this, i == book.progressChapter ? p.surfaceAlt : Color.TRANSPARENT, 10));
            final int idx = i;
            t.setOnClickListener(v -> {
                Intent i2 = new Intent(this, ReaderActivity.class);
                i2.putExtra("book", book.id); i2.putExtra("chapter", idx);
                i2.putExtra("fgh_lang", LocaleHelper.language(this));
                startActivity(i2);
            });
            list.addView(t);
        }
        sv.addView(list);
        page.addView(sv, Ui.lp(-1, 0, 1));
        android.app.Dialog d = new android.app.Dialog(this);
        d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        d.setContentView(page);
        d.getWindow().setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT);
        back.setOnClickListener(v -> d.dismiss());
        d.show();
        SpringStyle.animateDialog(d);
    }

    private void pickCover() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("image/*");
        try { startActivityForResult(i, REQ_COVER); } catch (Throwable t) { toast("No image picker"); }
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_COVER || res != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        Catalog.run(() -> {
            try {
                Importer.setCover(this, book, uri);
                Catalog.ui(() -> { Toast.makeText(this, L10n.t(this, "封面已更新", "封面已更新", "Cover updated"), Toast.LENGTH_SHORT).show(); recreate(); });
            } catch (Throwable t) {
                Catalog.ui(() -> toast("Cover failed: " + t.getMessage()));
            }
        });
    }

    private LinearLayout sectionTitle(String s) {
        LinearLayout l = Ui.row(this);
        l.addView(Ui.medium(this, s, 15, p.text));
        return l;
    }

    private LinearLayout card() {
        LinearLayout c = Ui.col(this);
        c.setBackground(Ui.strokeBg(this, p.surface, 16, p.divider, 0.7f));
        Ui.pad(c, this, 14, 13, 14, 13);
        return c;
    }

    private LinearLayout row2(String k, String v) {
        LinearLayout r = Ui.row(this);
        r.setPadding(0, Ui.dp(this, 5), 0, Ui.dp(this, 5));
        TextView key = Ui.text(this, k, 12, p.textSub, false);
        key.setMinWidth(Ui.dp(this, 78));
        r.addView(key);
        r.addView(Ui.text(this, v, 12.5f, p.text, false), Ui.lp(0, -2, 1));
        return r;
    }

    private String formatTime(long ms) {
        if (ms <= 0) return "-";
        return new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US).format(new java.util.Date(ms));
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
}
