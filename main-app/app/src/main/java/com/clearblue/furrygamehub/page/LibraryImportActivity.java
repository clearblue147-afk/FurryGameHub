package com.clearblue.furrygamehub.page;

import com.clearblue.furrygamehub.R;
import com.clearblue.furrygamehub.L10n;
import com.clearblue.furrygamehub.LocaleHelper;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.ui.*;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/**
 * 应用库的导入页：主软件不再随包带库，这里给三条路——
 * 浏览器下载库包、从本地文件导入、以及导入后自动替换旧库。
 *
 * 导入全程在后台线程做，进度按已读取的压缩字节回填；成功后才回去重建列表，
 * 失败按错误码给三语提示，不会留下半个库。
 */
public class LibraryImportActivity extends Activity {

    private static final int PICK_LIB = 4301;

    private Palette p;
    private LayoutCfg cfg;
    private TextView status;
    private TextView info;
    private ProgressBar bar;
    private TextView pickBtn;
    private volatile boolean running;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        try { CrashLog.install(getApplicationContext()); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LibraryImportActivity"); }
        try { AppLog.init(getApplicationContext()); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LibraryImportActivity"); }
        applyTheme();
        p = Palette.of(this);
        cfg = LayoutCfg.compute(this);
        Ui.setScale(cfg.textScale * LocaleHelper.fontFactor(this));
        android.view.View content = build();
        GlassPages.legibleTree(this, p, content);
        setContentView(content);
        com.clearblue.furrygamehub.ui.GlassLayer.attach(this);
        refreshInfo();
    }

    private void applyTheme() {
        String t = LocaleHelper.theme(this);
        boolean dark;
        if ("dark".equals(t)) dark = true;
        else if ("light".equals(t)) dark = false;
        else dark = Palette.systemDark(this);
        setTheme(dark ? R.style.Theme_FGH_Dark : R.style.Theme_FGH_Light);
    }

    private String tr(String zh, String tw, String en) {
        return L10n.tr(this, zh, tw, en);
    }

    private View build() {
        FrameLayout root = new FrameLayout(this);
        if (!com.clearblue.furrygamehub.ui.SpringStyle.paintPaper(this, root)) root.setBackgroundColor(p.bg);
        if (GlassStyle.on(this)) {
            root.addView(new GlassWallpaperView(this, com.clearblue.furrygamehub.wallpaper.WallpaperStore.resolve(this)),
                    new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT));
            root.addView(new GlassSheenView(this),
                    new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT));
        }

        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 22), Ui.dp(this, 18), Ui.dp(this, 22), Ui.dp(this, 28));

        TextView back = Ui.tv(this, "← " + tr("返回", "返回", "Back"), 13, p.textSub);
        back.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 12));
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        col.addView(back);

        TextView title = Ui.tv(this, tr("应用库", "應用庫", "App library"), 24, p.text, true);
        col.addView(title);

        TextView sub = Ui.tv(this,
                tr("应用条目与图标打包成独立库包，主软件只保留骨架。导入后即可正常搜索、筛选。",
                        "應用條目與圖示打包成獨立庫包，主軟體只保留骨架。匯入後即可正常搜尋、篩選。",
                        "Entries and icons ship as a separate library package; the app itself stays slim. Import it to enable search and filters."),
                13, p.textSub);
        sub.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 14));
        col.addView(sub);

        info = Ui.tv(this, "", 13, p.primary);
        LinearLayout infoCard = Ui.col(this);
        infoCard.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        infoCard.setBackground(Ui.bg(this, p.surface, 14));
        infoCard.addView(info);
        col.addView(infoCard);
        col.addView(Ui.spacer(this, 16));

        dlBtn(col, tr("浏览器下载库包", "瀏覽器下載庫包", "Download in browser"),
                tr("打开下载链接，存到手机后回到这里选「从本地导入」。", "開啟下載連結，存到手機後回到這裡選「從本機匯入」。",
                        "Opens the download link; save the file, then import it below."),
                new View.OnClickListener() {
                    @Override public void onClick(View v) { openRepo(); }
                });

        pickBtn = dlBtn(col, tr("从本地导入", "從本機匯入", "Import from storage"),
                tr("选 .fghlib / .xz / .db 文件，导入时自动校验与解压。", "選 .fghlib / .xz / .db 檔案，匯入時自動校驗與解壓。",
                        "Pick a .fghlib / .xz / .db file; it is verified and unpacked on import."),
                new View.OnClickListener() {
                    @Override public void onClick(View v) { pickFile(); }
                });

        col.addView(Ui.spacer(this, 8));

        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setProgress(0);
        bar.setVisibility(View.GONE);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 4));
        col.addView(bar, blp);

        LinearLayout stRow = Ui.row(this);
        stRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        stRow.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        Spin stSpin = new Spin(this, Spin.colorOf(this, p), 2.4f);
        stSpin.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 16), Ui.dp(this, 16)));
        stRow.addView(stSpin);
        status = Ui.tv(this, "", 12, p.textSub);
        status.setPadding(Ui.dp(this, 9), 0, 0, 0);
        stRow.addView(status, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(stRow);

        TextView note = Ui.tv(this,
                tr("需要的空间：库包 600MB 左右，导入时要再解出一份，建议留 2GB。",
                        "需要的空間：庫包 600MB 左右，匯入時要再解出一份，建議留 2GB。",
                        "Space: the package is around 600MB and is unpacked once more, so keep about 2GB free."),
                12, p.textSub);
        note.setPadding(0, Ui.dp(this, 6), 0, 0);
        col.addView(note);

        sv.addView(col);
        root.addView(sv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return root;
    }

    private TextView dlBtn(LinearLayout col, String title, String desc, View.OnClickListener click) {
        LinearLayout card = Ui.col(this);
        card.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
        GradientDrawable bg = Ui.bg(this, p.surface, 16);
        card.setBackground(bg);
        TextView t = Ui.tv(this, title, 15, p.text, true);
        TextView d = Ui.tv(this, desc, 12, p.textSub);
        d.setPadding(0, Ui.dp(this, 4), 0, 0);
        card.addView(t);
        card.addView(d);
        card.setOnClickListener(click);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, 10);
        col.addView(card, lp);
        return t;
    }

    private void refreshInfo() {
        int total = LibraryPack.total(this);
        long free = LibraryPack.freeBytes(this);
        String freeText = free > 0
                ? String.format(java.util.Locale.US, "%.1f GB", free / 1073741824.0)
                : "?";
        if (total > 0) {
            info.setText(tr("当前已导入 " + total + " 条 · 剩余空间 " + freeText,
                    "目前已匯入 " + total + " 條 · 剩餘空間 " + freeText,
                    "Imported: " + total + " entries · free " + freeText));
        } else {
            info.setText(tr("还没有导入应用库 · 剩余空间 " + freeText,
                    "還沒有匯入應用庫 · 剩餘空間 " + freeText,
                    "No library yet · free " + freeText));
        }
        if (pickBtn != null) {
            pickBtn.setText(total > 0
                    ? tr("导入新库（替换现有）", "匯入新庫（替換現有）", "Import new library (replace)")
                    : tr("从本地导入", "從本機匯入", "Import from storage"));
        }
    }

    private void openRepo() {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(LibraryPack.REPO_URL));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Throwable t) {
            Toast.makeText(this, tr("没有可用的浏览器，请手动打开下载链接",
                    "沒有可用的瀏覽器，請手動開啟下載連結",
                    "No browser available; open the download link manually"), Toast.LENGTH_LONG).show();
        }
    }

    private void pickFile() {
        if (running) return;
        try {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            startActivityForResult(i, PICK_LIB);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, tr("系统里没有文件选择器", "系統裡沒有檔案選擇器",
                    "No file picker on this device"), Toast.LENGTH_LONG).show();
        }
    }

    /** 状态文字 + 转圈一起更新：不再是等待态就把圈收起来，别让完成状态还在转。 */
    private void setStatusText(CharSequence text) {
        if (status == null) return;
        status.setText(text);
        String t = text == null ? "" : text.toString();
        boolean busy = t.contains("正在") || t.contains("Unpack") || t.contains("Import") || t.contains("Reading");
        android.view.ViewParent par = status.getParent();
        if (par instanceof LinearLayout) {
            LinearLayout row = (LinearLayout) par;
            for (int i = 0; i < row.getChildCount(); i++) {
                View c = row.getChildAt(i);
                if (c instanceof Spin) c.setVisibility(busy ? View.VISIBLE : View.GONE);
            }
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != PICK_LIB || res != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        long size = 0;
        Cursor cur = null;
        try {
            cur = getContentResolver().query(uri, null, null, null, null);
            if (cur != null && cur.moveToFirst()) {
                int idx = cur.getColumnIndex(OpenableColumns.SIZE);
                if (idx >= 0 && !cur.isNull(idx)) size = cur.getLong(idx);
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LibraryImportActivity"); } finally { if (cur != null) try { cur.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LibraryImportActivity"); } }
        startImport(uri, size);
    }

    private void startImport(final Uri uri, final long size) {
        running = true;
        bar.setVisibility(View.VISIBLE);
        bar.setIndeterminate(size <= 0);
        bar.setProgress(0);
        status.setTextColor(p.textSub);
        setStatusText(tr("正在解压并校验…", "正在解壓並校驗…", "Unpacking and verifying…"));
        final long t0 = System.currentTimeMillis();
        new Thread(new Runnable() {
            @Override public void run() {
                final String err = LibraryPack.importUri(LibraryImportActivity.this, uri, size,
                        new LibraryPack.Progress() {
                            @Override public void on(final int pct, final long done, final long total) {
                                runOnUiThread(new Runnable() {
                                    @Override public void run() {
                                        if (pct >= 0) {
                                            bar.setIndeterminate(false);
                                            bar.setProgress(pct);
                                            setStatusText(tr("正在解压 " + pct + "%（已写入 " + mb(done) + "）",
                                                    "正在解壓 " + pct + "%（已寫入 " + mb(done) + "）",
                                                    "Unpacking " + pct + "% (" + mb(done) + " written)"));
                                        } else {
                                            setStatusText(tr("已写入 " + mb(done),
                                                    "已寫入 " + mb(done), mb(done) + " written"));
                                        }
                                    }
                                });
                            }
                        });
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        running = false;
                        bar.setIndeterminate(false);
                        if (err == null) {
                            bar.setProgress(100);
                            long cost = (System.currentTimeMillis() - t0) / 1000;
                            status.setTextColor(0xFF2E9E63);
                            setStatusText(tr("导入完成，共 " + LibraryPack.total(LibraryImportActivity.this)
                                            + " 条，用时 " + cost + " 秒",
                                    "匯入完成，共 " + LibraryPack.total(LibraryImportActivity.this)
                                            + " 條，用時 " + cost + " 秒",
                                    "Imported " + LibraryPack.total(LibraryImportActivity.this)
                                            + " entries in " + cost + "s"));
                            try { AppDb.reset(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LibraryImportActivity"); }
                            /* 导入完把源压缩包删掉：库已经在私有目录里了，再留一份等于白占几百兆。
                               删不动（外置卡只读、云盘挂载）就跳过，不打扰用户。 */
                            try {
                                android.provider.DocumentsContract.deleteDocument(
                                        getContentResolver(), uri);
                            } catch (Throwable ignored) {
                                try {
                                    java.io.File f = new java.io.File(uri.getPath() == null ? "" : uri.getPath());
                                    if (f.exists()) f.delete();
                                } catch (Throwable ignored2) { com.clearblue.furrygamehub.core.Err.silent(ignored2, "LibraryImportActivity"); }
                            }
                            refreshInfo();
                            Toast.makeText(LibraryImportActivity.this,
                                    tr("应用库已就绪", "應用庫已就緒", "Library ready"),
                                    Toast.LENGTH_SHORT).show();
                            setResult(RESULT_OK);
                            status.postDelayed(new Runnable() {
                                @Override public void run() { finish(); }
                            }, 900);
                        } else {
                            bar.setProgress(0);
                            status.setTextColor(0xFFE05252);
                            setStatusText(errText(err));
                            refreshInfo();
                        }
                    }
                });
            }
        }, "library-import").start();
    }

    private String mb(long b) {
        return String.format(java.util.Locale.US, "%.0f MB", b / 1048576.0);
    }

    private String errText(String code) {
        if ("space".equals(code)) {
            return tr("空间不够：导入要先解压一份完整的库，空库导入约需 1.4GB，替换旧库要再多一份旧库的大小",
                    "空間不夠：匯入要先解壓一份完整的庫，空庫匯入約需 1.4GB，替換舊庫要再多一份舊庫的大小",
                    "Not enough space: a fresh import needs about 1.4GB, plus a copy of the old library when replacing");
        }
        if ("short".equals(code)) {
            return tr("文件不完整：像是没下载完，重新下一遍再导入",
                    "檔案不完整：像是沒下載完，重新下一遍再匯入",
                    "File is incomplete; download it again");
        }
        if ("format".equals(code)) {
            return tr("不是应用库文件：请选 .fghlib / .xz / .db",
                    "不是應用庫檔案：請選 .fghlib / .xz / .db",
                    "Not a library file; pick .fghlib / .xz / .db");
        }
        if ("empty".equals(code)) {
            return tr("库里没有条目：文件可能是空库或别的软件的库",
                    "庫裡沒有條目：檔案可能是空庫或別的軟體的庫",
                    "The database has no entries; it may be empty or from another app");
        }
        if ("partial".equals(code)) {
            return tr("这份包不完整：解压出来的条目比应有的少，重新下一遍再导入",
                    "這份包不完整：解壓出來的條目比應有的少，重新下一遍再匯入",
                    "This package is incomplete: fewer entries than recorded; download it again");
        }
        if ("replace".equals(code)) {
            return tr("旧库删不掉：先关掉其它正在读库的页面再试",
                    "舊庫刪不掉：先關掉其它正在讀庫的頁面再試",
                    "Cannot replace the old library; close other pages reading it");
        }
        return tr("导入失败：请确认文件可读后重试",
                "匯入失敗：請確認檔案可讀後重試",
                "Import failed; check the file and try again");
    }

    @Override public void onConfigurationChanged(android.content.res.Configuration nc) {
        super.onConfigurationChanged(nc);
        /* 清单里声明了 configChanges，系统不会重建；不重建的话横屏后还是竖屏那套宽度，
           内容被拉扁、搜索框被挤。这里主动按新窗口重算一次。 */
        Ui.rebuildOnConfigChange(this);
    }
}
