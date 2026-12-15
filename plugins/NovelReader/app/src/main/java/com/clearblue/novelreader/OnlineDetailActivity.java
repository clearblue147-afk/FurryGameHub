package com.clearblue.novelreader;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.text.format.Formatter;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** 在线书详情：独立整页，不再用 Dialog 盖在列表上。 */
public final class OnlineDetailActivity extends Activity {
    private Palette p;
    private Catalog.Meta meta;
    private String onlineId, title, author, lang, sourceName;
    private LinearLayout content;
    private TextView state;
    private Dialog downloadDialog;
    private ProgressBar downloadBar;
    private TextView downloadLine, downloadSub;
    private int lastDownloadPercent = -1;

    @Override protected void attachBaseContext(Context base) { super.attachBaseContext(LocaleHelper.wrap(base)); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        
        SpringStyle.install(this);
p = Palette.of(this);
        Intent i = getIntent();
        onlineId = i.getStringExtra("onlineId");
        title = i.getStringExtra("title");
        author = i.getStringExtra("author");
        lang = i.getStringExtra("lang");
        sourceName = i.getStringExtra("sourceName");
        setContentView(build());
        meta = Catalog.find(onlineId);
        if (meta == null && !Catalog.state().equals("ready")) {
            Catalog.load(this, (ok, msg) -> { meta = Catalog.find(onlineId); render(); });
        } else render();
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
        TextView h = Ui.medium(this, L10n.t(this, "书籍详情", "書籍詳情", "Book details"), 16, p.text);
        head.addView(h, Ui.lp(0, -2, 1));
        root.addView(head);

        ScrollView sv = new ScrollView(this);
        content = Ui.col(this);
        Ui.pad(content, this, 16, 8, 16, 28);
        sv.addView(content, new ScrollView.LayoutParams(-1, -2));
        root.addView(sv, Ui.lp(-1, 0, 1));
        return root;
    }

    private void render() {
        content.removeAllViews();
        String t = meta != null ? meta.title : safe(title);
        String a = meta != null ? meta.author : safe(author);
        String lg = meta != null ? meta.lang : safe(lang);
        String src = meta != null ? meta.sourceName() : safe(sourceName);
        LinearLayout hero = Ui.row(this);
        hero.setGravity(Gravity.TOP);
        LinearLayout info = Ui.col(this);
        info.addView(Ui.medium(this, t, 23, p.text));
        info.addView(Ui.spacer(this, 5));
        info.addView(Ui.text(this, a, 13, p.textSub, false));
        info.addView(Ui.spacer(this, 8));
        TextView tag = Ui.text(this, Book.langName(lg) + "  ·  " + src, 12, p.primaryDeep, false);
        info.addView(tag);
        info.addView(Ui.spacer(this, 8));
        boolean have = Store.findByOnline(this, onlineId) != null;
        info.addView(Ui.text(this, have ? L10n.t(this, "已在书架", "已在書架", "In your library") : L10n.t(this, "在线可下载", "線上可下載", "Available online"), 11.5f, p.textSub, false));
        hero.addView(info, Ui.lp(0, -2, 1));
        content.addView(hero);
        content.addView(Ui.spacer(this, 16));

        content.addView(sectionTitle(L10n.t(this, "简介", "簡介", "About")));
        LinearLayout about = card();
        String desc = meta != null ? buildDescription(meta) : L10n.t(this,
                "这条在线书目来自公开在线书库；书名、作者、语言均按来源原样显示。",
                "這條線上書目來自公開線上書庫；書名、作者、語言均按來源原樣顯示。",
                "This catalogue record comes from a public online library; title, author and language are shown exactly as provided.");
        about.addView(Ui.text(this, desc, 13, p.textSub, false));
        content.addView(about);
        content.addView(Ui.spacer(this, 10));

        content.addView(sectionTitle(L10n.t(this, "来源信息", "來源資訊", "Source")));
        LinearLayout srcCard = card();
        srcCard.addView(row2(L10n.t(this, "书库", "書庫", "Library"), src));
        srcCard.addView(row2(L10n.t(this, "条目编号", "條目編號", "Record ID"), onlineId));
        srcCard.addView(row2(L10n.t(this, "语言", "語言", "Language"), Book.langName(lg)));
        content.addView(srcCard);
        content.addView(Ui.spacer(this, 18));

        state = Ui.text(this, "", 12, p.textSub, false);
        TextView download = Ui.button(this, p, have ? L10n.t(this, "打开阅读", "開啟閱讀", "Open book")
                : L10n.t(this, "下载到书架并阅读", "下載到書架並閱讀", "Download and read"), p.primary, Color.WHITE, 16);
        download.setOnClickListener(v -> {
            if (have) {
                Book book = Store.findByOnline(this, onlineId);
                if (book != null) { openReader(book); return; }
            }
            if (meta == null) { state.setText(L10n.t(this, "目录尚未加载完成，请稍后重试。", "目錄尚未載入完成，請稍後重試。", "Catalogue is still loading.")); return; }
            download.setEnabled(false);
            download.setText(L10n.t(this, "下载中…", "下載中…", "Downloading…"));
            showDownloadDialog();
            Catalog.download(this, meta,
                    (done, total, unit, bytes) -> updateDownloadProgress(done, total, unit, bytes),
                    (book, err) -> {
                        dismissDownloadDialog();
                        if (book == null) {
                            download.setEnabled(true);
                            download.setText(L10n.t(this, "重试下载", "重試下載", "Retry"));
                            state.setText(L10n.t(this, "下载失败：", "下載失敗：", "Download failed: ") + err);
                            return;
                        }
                        openReader(book);
                    });
        });
        content.addView(download, Ui.lp(-1, Ui.dp(this, 50), 0));
        content.addView(Ui.spacer(this, 8));
        content.addView(state);
        if (!"zh".equals(lg)) {
            content.addView(Ui.spacer(this, 8));
            LinearLayout note = card();
            note.addView(Ui.text(this, L10n.t(this,
                    "本条目原文为 " + Book.langName(lg) + "；来源没有中文译本时不会编造译文。",
                    "本條目原文為 " + Book.langName(lg) + "；來源沒有中文譯本時不會編造譯文。",
                    "The original language is " + Book.langName(lg) + "; no translation is fabricated."), 12.5f, p.textSub, false));
            content.addView(note);
        }
    }

    private void showDownloadDialog() {
        if (downloadDialog != null || isFinishing()) return;
        lastDownloadPercent = -1;
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = Ui.col(this);
        root.setBackground(Ui.bg(this, p.surface, 20));
        Ui.pad(root, this, 22, 20, 22, 18);

        root.addView(Ui.medium(this, L10n.t(this, "正在下载", "正在下載", "Downloading"), 18, p.text));
        root.addView(Ui.spacer(this, 9));
        downloadLine = Ui.text(this, L10n.t(this, "已连接，准备下载…", "已連線，準備下載…", "Connected, preparing…"),
                14, p.text, true);
        root.addView(downloadLine);
        root.addView(Ui.spacer(this, 14));

        downloadBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        downloadBar.setMax(100);
        downloadBar.setProgress(0);
        downloadBar.setIndeterminate(true);
        downloadBar.setProgressTintList(ColorStateList.valueOf(p.primary));
        downloadBar.setProgressBackgroundTintList(ColorStateList.valueOf(p.surfaceAlt));
        downloadBar.setIndeterminateTintList(ColorStateList.valueOf(p.primary));
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(-1, Ui.dp(this, 8));
        root.addView(downloadBar, barLp);
        root.addView(Ui.spacer(this, 10));

        downloadSub = Ui.text(this, L10n.t(this, "请稍候，下载完成后会自动打开阅读。", "請稍候，下載完成後會自動開啟閱讀。", "Please wait; the book opens when the download finishes."),
                12, p.textSub, false);
        root.addView(downloadSub);

        d.setContentView(root);
        d.setCancelable(false);
        d.show();
        SpringStyle.animateDialog(d);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.setDimAmount(0.45f);
            int width = getResources().getDisplayMetrics().widthPixels;
            w.setLayout((int) (width * 0.88), WindowManager.LayoutParams.WRAP_CONTENT);
        }
        downloadDialog = d;
    }

    private void updateDownloadProgress(long done, long total, String unit, long bytes) {
        if (isFinishing() || downloadDialog == null || downloadBar == null) return;
        if ("stage".equals(unit)) {
            downloadBar.setIndeterminate(false);
            downloadBar.setProgress(100);
            downloadLine.setText(L10n.t(this, "下载完成，正在整理段落…", "下載完成，正在整理段落…", "Download complete; formatting paragraphs…"));
            downloadSub.setText(L10n.t(this, "马上打开阅读，不会让你干等。", "馬上開啟閱讀，不會讓你乾等。", "Opening the reader in a moment."));
            return;
        }
        int pct;
        if (total > 0) pct = (int) Math.max(0, Math.min(100, done * 100L / total));
        else pct = 0;
        if (pct < lastDownloadPercent) pct = lastDownloadPercent;
        else lastDownloadPercent = pct;
        if (total > 0) {
            downloadBar.setIndeterminate(false);
            downloadBar.setProgress(pct);
        } else {
            downloadBar.setIndeterminate(true);
        }
        if ("vol".equals(unit)) {
            downloadLine.setText(L10n.t(this,
                    "已下载 " + done + "/" + total + " 卷 · " + pct + "%",
                    "已下載 " + done + "/" + total + " 卷 · " + pct + "%",
                    "Downloaded " + done + "/" + total + " volumes · " + pct + "%"));
            downloadSub.setText(L10n.t(this,
                    "已接收 " + Formatter.formatShortFileSize(this, Math.max(0, bytes)),
                    "已接收 " + Formatter.formatShortFileSize(this, Math.max(0, bytes)),
                    "Received " + Formatter.formatShortFileSize(this, Math.max(0, bytes))));
        } else {
            if (total > 0) {
                downloadLine.setText(L10n.t(this,
                        "已下载 " + Formatter.formatShortFileSize(this, done) + " / "
                                + Formatter.formatShortFileSize(this, total) + " · " + pct + "%",
                        "已下載 " + Formatter.formatShortFileSize(this, done) + " / "
                                + Formatter.formatShortFileSize(this, total) + " · " + pct + "%",
                        "Downloaded " + Formatter.formatShortFileSize(this, done) + " / "
                                + Formatter.formatShortFileSize(this, total) + " · " + pct + "%"));
                downloadSub.setText(L10n.t(this, "正在接收正文，进度会实时更新。", "正在接收正文，進度會即時更新。", "Receiving the text; progress updates live."));
            } else {
                downloadLine.setText(L10n.t(this,
                        "已下载 " + Formatter.formatShortFileSize(this, done) + " · 正在计算总大小…",
                        "已下載 " + Formatter.formatShortFileSize(this, done) + " · 正在計算總大小…",
                        "Downloaded " + Formatter.formatShortFileSize(this, done) + " · calculating total size…"));
                downloadSub.setText(L10n.t(this, "服务器没有给出总大小，仍会持续显示已接收的数据。", "伺服器沒有給出總大小，仍會持續顯示已接收的資料。", "The server gave no total size; received data is still shown live."));
            }
        }
    }

    private void dismissDownloadDialog() {
        if (downloadDialog != null) {
            try { downloadDialog.dismiss(); } catch (Throwable ignored) { }
            downloadDialog = null;
        }
        downloadBar = null;
        downloadLine = null;
        downloadSub = null;
    }

    @Override protected void onDestroy() {
        dismissDownloadDialog();
        super.onDestroy();
    }

    private String buildDescription(Catalog.Meta m) {
        if (m.isDzg()) {
            return L10n.t(this,
                    "中文古籍开放库条目。正文由来源网页转为可读纯文本；来源未提供的内容不补写，书名与作者不改动。",
                    "中文古籍開放庫條目。正文由來源網頁轉為可讀純文字；來源未提供的內容不補寫，書名與作者不改動。",
                    "A Chinese classical text from an open library. Body text is converted from the source page; nothing is invented.");
        }
        if (m.isCn()) {
            return L10n.t(this,
                    "中文网络小说开放语料条目。正文按来源数据集中的行偏移直接读取，不在本地保存目录；书名、作者按来源原样显示，来源没有封面时不显示封面。",
                    "中文網路小說開放語料條目。正文按來源資料集中的行偏移直接讀取，不在本地儲存目錄；書名、作者按來源原樣顯示，來源沒有封面時不顯示封面。",
                    "An open Chinese web-novel corpus record. The full text is read directly from the source dataset by byte offset; title and author are shown as provided, and covers are not shown at all; the layout is text-only.");
        }
        if ("pg".equals(m.sourceId)) {
            return L10n.t(this,
                    "Project Gutenberg 公版书目。正文与封面均取自 Project Gutenberg；没有封面时本页不显示封面。",
                    "Project Gutenberg 公版書目。正文與封面均取自 Project Gutenberg；沒有封面時本頁不顯示封面。",
                    "A public-domain Project Gutenberg book. Text comes from Project Gutenberg; covers are not shown.");
        }
        return L10n.t(this,
                "公开在线书目；书名、作者、语言按来源原样显示，封面只使用来源原始封面。",
                "公開線上書目；書名、作者、語言按來源原樣顯示，封面只使用來源原始封面。",
                "Public online record; title, author and language are shown as provided, and covers are not shown.");
    }

    private LinearLayout sectionTitle(String s) {
        LinearLayout l = Ui.row(this);
        l.addView(Ui.medium(this, s, 15, p.text));
        return l;
    }

    private LinearLayout row2(String k, String v) {
        LinearLayout r = Ui.row(this);
        r.setPadding(0, Ui.dp(this, 5), 0, Ui.dp(this, 5));
        TextView key = Ui.text(this, k, 12, p.textSub, false);
        key.setMinWidth(Ui.dp(this, 74));
        r.addView(key);
        r.addView(Ui.text(this, v == null ? "" : v, 12.5f, p.text, false), Ui.lp(0, -2, 1));
        return r;
    }

    private LinearLayout card() {
        LinearLayout c = Ui.col(this);
        c.setBackground(Ui.strokeBg(this, p.surface, 16, p.divider, 0.7f));
        Ui.pad(c, this, 14, 13, 14, 13);
        return c;
    }

    private void openReader(Book book) {
        Intent i = new Intent(this, ReaderActivity.class);
        i.putExtra("book", book.id);
        i.putExtra("chapter", book.lastRead > 0 ? book.progressChapter : 0);
        i.putExtra("percent", book.lastRead > 0 ? book.progressPercent : 0);
        i.putExtra("offset", book.lastRead > 0 ? book.progressOffset : 0);
        i.putExtra("fgh_lang", LocaleHelper.language(this));
        startActivity(i);
        finish();
    }

    private String safe(String s) { return s == null ? "" : s; }
}
