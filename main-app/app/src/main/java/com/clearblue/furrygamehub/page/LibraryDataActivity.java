package com.clearblue.furrygamehub.page;

import com.clearblue.furrygamehub.R;
import com.clearblue.furrygamehub.L10n;
import com.clearblue.furrygamehub.LocaleHelper;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.app.Activity;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.DocumentsContract;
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

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * 应用库数据管理：把已经导入到私有目录的那份库「取出来 / 删掉 / 换掉」。
 *
 * 1）取出：选一个文件夹，把 apps.db 原样复制过去，导出的 .db 可以直接再导入回来；
 * 2）删除：关掉连接、删掉库与残留临时文件，回到应用库页会重新出现导入入口；
 * 3）替换：选新的库包（.xz / .fghlib / .db），确认后走 LibraryPack 的导入校验，
 *    校验不过旧库不动，通过了才原子替换。
 *
 * 三个动作都会先 AppDb.reset() 关掉正在使用的连接，避免文件被占住删不掉、复制到半份数据。
 */
public class LibraryDataActivity extends Activity implements com.clearblue.furrygamehub.ui.Refreshable {

    private static final int PICK_DIR = 4401;
    private static final int PICK_LIB = 4402;

    private Palette p;
    private LayoutCfg cfg;
    private TextView info;
    private TextView status;
    private ProgressBar bar;
    private com.clearblue.furrygamehub.ui.Spin spin;
    private volatile boolean running;
    /** 整个页面的根容器，确认抽屉直接挂在它上面，不走系统弹窗。 */
    private FrameLayout root;
    private FrameLayout confirmLayer;
    /** 液态玻璃：整页要铺壁纸层，卡片走玻璃材质，滚动时背景跟手。 */
    private boolean glass;
    private BounceScrollView scroll;
    private GlassParallax parallax;

    /** 下拉刷新：这一页把自己重建一遍，数据重新读。 */
    @Override public void reload() {
        try { recreate(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LibraryDataActivity"); }
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        try { CrashLog.install(getApplicationContext()); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LibraryDataActivity"); }
        try { AppLog.init(getApplicationContext()); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LibraryDataActivity"); }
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

    @Override protected void onResume() {
        super.onResume();
        if (parallax != null) parallax.start();
        if (glass && scroll != null) {
            GlassWallpaperView.resync(this);
            GlassPageCapture.resumePage(this, scroll);
        }
    }

    @Override protected void onPause() {
        if (parallax != null) parallax.stop();
        if (glass) GlassPageCapture.setActive(false);
        super.onPause();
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
        glass = GlassStyle.on(this);
        root = new FrameLayout(this);
        if (!com.clearblue.furrygamehub.ui.SpringStyle.paintPaper(this, root)) root.setBackgroundColor(p.bg);
        if (glass) {
            /* 玻璃风格要先铺壁纸与高光，卡片才有东西可透；不铺就是一片死灰。 */
            FrameLayout backdrop = new FrameLayout(this);
            backdrop.setClipChildren(false);
            backdrop.addView(new GlassWallpaperView(this, WallpaperStore.resolve(this)),
                    new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT));
            backdrop.addView(new GlassSheenView(this),
                    new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT));
            root.addView(backdrop, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            parallax = new GlassParallax(this, backdrop);
        } else {
            parallax = null;
        }

        scroll = new BounceScrollView(this);
        BounceScrollView sv = scroll;
        sv.setFillViewport(true);
        sv.setClipToPadding(false);
        sv.setVerticalScrollBarEnabled(false);
        if (glass) sv.setTag(R.id.tag_glass_page_root, Boolean.TRUE);
        LinearLayout col = Ui.col(this);
        int pad = Ui.dp(this, glass ? 18 : 22);
        col.setPadding(pad + SystemBars.left(), Ui.dp(this, glass ? 14 : 18) + SystemBars.top(),
                pad + SystemBars.right(), Ui.dp(this, 28) + SystemBars.bottom());

        if (glass) {
            LinearLayout top = Ui.row(this);
            top.setGravity(Gravity.CENTER_VERTICAL);
            top.setBackground(GlassStyle.panel(this, 22));
            top.setPadding(Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 14), Ui.dp(this, 4));
            top.setMinimumHeight(Ui.dp(this, 50));
            TextView gback = Ui.tv(this, "‹", 30, p.text, true);
            gback.setGravity(Gravity.CENTER);
            gback.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (!running) finish();
                }
            });
            top.addView(gback, new LinearLayout.LayoutParams(Ui.dp(this, 38), Ui.dp(this, 44)));
            TextView gtitle = Ui.tv(this, tr("应用库数据", "應用庫資料", "Library data"), 22, p.text, true);
            GlassPages.legible(this, p, gtitle);
            top.addView(gtitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            col.addView(top);
            col.addView(Ui.spacer(this, 14));
        } else {
            TextView back = Ui.tv(this, "← " + tr("返回", "返回", "Back"), 13, p.textSub);
            back.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 12));
            back.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (!running) finish();
                }
            });
            col.addView(back);

            col.addView(Ui.tv(this, tr("应用库数据", "應用庫資料", "Library data"), 24, p.text, true));
        }

        TextView sub = Ui.tv(this,
                tr("已经导入的应用条目与图标都在私有目录的一份库里，这里可以把它取出来备份、删掉腾空间，或者换成新的库包。",
                        "已經匯入的應用條目與圖示都在私有目錄的一份庫裡，這裡可以把它取出來備份、刪掉騰空間，或者換成新的庫包。",
                        "Imported entries and icons live in one database in private storage; here you can export it, delete it, or swap in a new package."),
                13, p.textSub);
        sub.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 14));
        col.addView(sub);

        info = Ui.tv(this, "", 13, p.primary);
        LinearLayout infoCard = Ui.col(this);
        infoCard.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        infoCard.setBackground(glass ? GlassStyle.panel(this, 14) : Ui.bg(this, p.surface, 14));
        infoCard.addView(info);
        col.addView(infoCard);
        col.addView(Ui.spacer(this, 16));

        card(col, tr("取出应用库", "取出應用庫", "Export library"),
                tr("选一个文件夹，把当前库原样复制过去，导出的 .db 以后可以直接导入回来。", "選一個資料夾，把目前庫原樣複製過去，匯出的 .db 以後可以直接匯入回來。",
                        "Pick a folder and copy the current database there; the .db can be imported again later."),
                new View.OnClickListener() {
                    @Override public void onClick(View v) { pickDir(); }
                });

        card(col, tr("删除应用库", "刪除應用庫", "Delete library"),
                tr("删掉已导入的库与残留临时文件，腾出空间；主软件其它功能照常可用。", "刪掉已匯入的庫與殘留暫存檔，騰出空間；主軟體其它功能照常可用。",
                        "Removes the imported database and leftovers to free space; the rest of the app keeps working."),
                new View.OnClickListener() {
                    @Override public void onClick(View v) { askDelete(); }
                });

        card(col, tr("替换应用库", "替換應用庫", "Replace library"),
                tr("选最新的库包，确认后先校验再替换；校验不通过旧库不动。", "選最新的庫包，確認後先校驗再替換；校驗不通過舊庫不動。",
                        "Pick the newest package; it is verified before replacing, and a bad file leaves the old one untouched."),
                new View.OnClickListener() {
                    @Override public void onClick(View v) { pickPack(); }
                });

        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setProgress(0);
        if (glass) {
            bar.setProgressTintList(android.content.res.ColorStateList.valueOf(p.primary));
            bar.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(p.primary));
        }
        bar.setVisibility(View.GONE);
        col.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 4)));

        /* 取出 / 删除 / 替换三种动作都可能安静地等上十几秒：
           给一个自绘转圈，系统进度条在部分定制 ROM 上根本不转 */
        spin = new com.clearblue.furrygamehub.ui.Spin(this,
                com.clearblue.furrygamehub.ui.Spin.colorOf(this, p), 2.6f);
        spin.setContentDescription(tr("正在处理，请稍候", "正在處理，請稍候", "Working, please wait"));
        spin.setVisibility(View.GONE);
        LinearLayout.LayoutParams spinLp = new LinearLayout.LayoutParams(
                Ui.dp(this, 26), Ui.dp(this, 26));
        spinLp.topMargin = Ui.dp(this, 10);
        spinLp.gravity = Gravity.CENTER_HORIZONTAL;
        col.addView(spin, spinLp);

        status = Ui.tv(this, "", 12, p.textSub);
        status.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        col.addView(status);

        TextView note = Ui.tv(this,
                tr("取出时要有一份等大的空闲空间（库约 1.1GB）；替换时按库包的 2.2 倍另加 200MB 预留。",
                        "取出時要有一份等大的空閒空間（庫約 1.1GB）；替換時按庫包的 2.2 倍另加 200MB 預留。",
                        "Export needs free space equal to the database (about 1.1GB); replacing reserves 2.2x the package plus 200MB."),
                12, p.textSub);
        note.setPadding(0, Ui.dp(this, 6), 0, 0);
        col.addView(note);

        sv.addView(col);
        root.addView(sv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (glass) {
            /* 首帧抓早了会得到半张帧，卡片里就是拉丝；画完一帧后补拍两次。 */
            sv.getViewTreeObserver().addOnPreDrawListener(new android.view.ViewTreeObserver.OnPreDrawListener() {
                @Override public boolean onPreDraw() {
                    try { sv.getViewTreeObserver().removeOnPreDrawListener(this); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LibraryDataActivity"); }
                    sv.postDelayed(new Runnable() {
                        @Override public void run() {
                            if (!isFinishing()) GlassPageCapture.resumePage(LibraryDataActivity.this, sv);
                        }
                    }, 48);
                    sv.postDelayed(new Runnable() {
                        @Override public void run() {
                            if (!isFinishing()) GlassPageCapture.resumePage(LibraryDataActivity.this, sv);
                        }
                    }, 240);
                    sv.postDelayed(new Runnable() {
                        @Override public void run() {
                            if (!isFinishing()) GlassPageCapture.resumePage(LibraryDataActivity.this, sv);
                        }
                    }, 800);
                    return true;
                }
            });
        }
        return root;
    }

    private TextView card(LinearLayout col, String title, String desc, View.OnClickListener click) {
        LinearLayout card = Ui.col(this);
        card.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
        card.setBackground(glass ? GlassStyle.row(this, p.primary) : Ui.bg(this, p.surface, 16));
        if (glass) Ui.glassPress(this, card);
        card.addView(Ui.tv(this, title, 15, p.text, true));
        TextView d = Ui.tv(this, desc, 12, p.textSub);
        d.setPadding(0, Ui.dp(this, 4), 0, 0);
        card.addView(d);
        card.setOnClickListener(click);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, 10);
        col.addView(card, lp);
        return null;
    }

    private void refreshInfo() {
        int total = LibraryPack.total(this);
        File f = LibraryPack.target(this);
        long size = f != null && f.exists() ? f.length() : 0;
        long free = LibraryPack.freeBytes(this);
        String sizeText = size > 0 ? String.format(java.util.Locale.US, "%.2f GB", size / 1073741824.0) : "—";
        String freeText = free > 0 ? String.format(java.util.Locale.US, "%.1f GB", free / 1073741824.0) : "?";
        if (total > 0) {
            info.setText(tr("已导入 " + total + " 条 · 库文件 " + sizeText + " · 剩余空间 " + freeText,
                    "已匯入 " + total + " 條 · 庫檔案 " + sizeText + " · 剩餘空間 " + freeText,
                    "Imported: " + total + " entries · file " + sizeText + " · free " + freeText));
        } else {
            info.setText(tr("当前没有导入应用库 · 剩余空间 " + freeText,
                    "目前沒有匯入應用庫 · 剩餘空間 " + freeText,
                    "No library imported · free " + freeText));
        }
    }

    // ---------------- 取出 ----------------

    private void pickDir() {
        if (running) return;
        if (!LibraryPack.present(this)) {
            Toast.makeText(this, tr("还没有导入应用库，没有可取出的数据",
                    "還沒有匯入應用庫，沒有可取出的資料",
                    "No library imported, nothing to export"), Toast.LENGTH_LONG).show();
            return;
        }
        try {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                    | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                    | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            startActivityForResult(i, PICK_DIR);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, tr("系统里没有文件夹选择器", "系統裡沒有資料夾選擇器",
                    "No folder picker on this device"), Toast.LENGTH_LONG).show();
        }
    }

    private void exportTo(final Uri tree) {
        startBusy(tr("正在取出应用库…", "正在取出應用庫…", "Exporting library…"));
        new Thread(new Runnable() {
            @Override public void run() {
                File src = LibraryPack.target(LibraryDataActivity.this);
                String err = null;
                long done = 0;
                long total = src.length();
                OutputStream out = null;
                FileInputStream in = null;
                try {
                    /* 先关连接并合并 WAL，否则复制出来的可能是少了最后几次写入的库。 */
                    AppDb.reset();
                    checkpoint(src);
                    ContentResolver cr = getContentResolver();
                    String docId = DocumentsContract.getTreeDocumentId(tree);
                    Uri dir = DocumentsContract.buildDocumentUriUsingTree(tree, docId);
                    String name = "FurryGameHub-library-" + LibraryPack.total(LibraryDataActivity.this) + ".db";
                    Uri dst = DocumentsContract.createDocument(cr, dir, "application/octet-stream", name);
                    if (dst == null) throw new java.io.IOException("create");
                    out = cr.openOutputStream(dst, "w");
                    if (out == null) throw new java.io.IOException("open");
                    in = new FileInputStream(src);
                    byte[] buf = new byte[1 << 16];
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        out.write(buf, 0, n);
                        done += n;
                        progress(done, total);
                    }
                    out.flush();
                    try {
                        if (out instanceof FileOutputStream) ((FileOutputStream) out).getFD().sync();
                    } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LibraryDataActivity"); }
                } catch (Throwable t) {
                    err = t.getClass().getSimpleName();
                } finally {
                    if (in != null) try { in.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LibraryDataActivity"); }
                    if (out != null) try { out.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LibraryDataActivity"); }
                }
                final String ferr = err;
                final long fdone = done;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        stopBusy();
                        if (ferr == null) {
                            status.setTextColor(0xFF2E9E63);
                            status.setText(tr("已取出 " + mb(fdone) + " 到所选文件夹",
                                    "已取出 " + mb(fdone) + " 到所選資料夾",
                                    "Exported " + mb(fdone) + " to the chosen folder"));
                            Toast.makeText(LibraryDataActivity.this,
                                    tr("应用库已取出", "應用庫已取出", "Library exported"),
                                    Toast.LENGTH_SHORT).show();
                        } else {
                            status.setTextColor(0xFFE05252);
                            status.setText(tr("取出失败：" + ferr + "（换个文件夹再试）",
                                    "取出失敗：" + ferr + "（換個資料夾再試）",
                                    "Export failed: " + ferr + " (try another folder)"));
                        }
                        refreshInfo();
                    }
                });
            }
        }).start();
    }

    /** 把 -wal / -shm 里的内容写回主库，复制时才不会丢数据。 */
    private static void checkpoint(File dbFile) {
        if (dbFile == null || !dbFile.exists()) return;
        SQLiteDatabase d = null;
        try {
            d = SQLiteDatabase.openDatabase(dbFile.getPath(), null, SQLiteDatabase.OPEN_READWRITE);
            d.execSQL("PRAGMA wal_checkpoint(TRUNCATE)");
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LibraryDataActivity"); } finally {
            if (d != null) try { d.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LibraryDataActivity"); }
        }
    }

    // ---------------- 删除 ----------------

    private void askDelete() {
        if (running) return;
        if (!LibraryPack.present(this)) {
            Toast.makeText(this, tr("当前没有导入应用库", "目前沒有匯入應用庫", "No library imported"),
                    Toast.LENGTH_SHORT).show();
            return;
        }
        showConfirm(tr("删除应用库？", "刪除應用庫？", "Delete the library?"),
                tr("会删掉已导入的库文件与临时残留，腾出空间。条目与图标都要重新导入才能再看到；收藏与设置不受影响。",
                        "會刪掉已匯入的庫檔案與暫存殘留，騰出空間。條目與圖示都要重新匯入才能再看到；收藏與設定不受影響。",
                        "The imported database and leftovers are removed to free space. Entries and icons need a re-import to come back; favourites and settings are untouched."),
                tr("删除", "刪除", "Delete"), 0xFFE05252,
                new Runnable() {
                    @Override public void run() { doDelete(); }
                });
    }

    private void doDelete() {
        startBusy(tr("正在删除应用库…", "正在刪除應用庫…", "Deleting library…"));
        new Thread(new Runnable() {
            @Override public void run() {
                String err = null;
                try {
                    AppDb.reset();
                    DataStore.reset();
                    File dst = LibraryPack.target(LibraryDataActivity.this);
                    File dir = dst.getParentFile();
                    if (dst.exists() && !dst.delete()) err = "locked";
                    /* 顺手把整库大小的 .old / .new 残留也清掉，不然「删了库还占着几百兆」 */
                    LibraryPack.dropLeftover(dst);
                    if (dir != null) {
                        File[] junk = dir.listFiles();
                        if (junk != null) {
                            for (File f : junk) {
                                String n = f.getName();
                                if (n.startsWith("apps.db-") || n.startsWith("apps.db.")) {
                                    try { f.delete(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LibraryDataActivity"); }
                                }
                            }
                        }
                    }
                    getSharedPreferences("fgh_db", Context.MODE_PRIVATE).edit().putInt("ver", 0).apply();
                } catch (Throwable t) {
                    err = t.getClass().getSimpleName();
                }
                final String ferr = err;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        stopBusy();
                        refreshInfo();
                        if (ferr == null) {
                            status.setTextColor(0xFF2E9E63);
                            status.setText(tr("已删除，重启应用或回到应用库页即可重新导入",
                                    "已刪除，重啟應用或回到應用庫頁即可重新匯入",
                                    "Deleted; reopen the apps page or restart to import again"));
                            setResult(RESULT_OK);
                        } else {
                            status.setTextColor(0xFFE05252);
                            status.setText(tr("删除失败：" + ferr + "，可能有其它页面正在读库，重启后再试",
                                    "刪除失敗：" + ferr + "，可能有其它頁面正在讀庫，重啟後再試",
                                    "Delete failed: " + ferr + "; another page may still hold the database, retry after a restart"));
                        }
                    }
                });
            }
        }).start();
    }

    // ---------------- 替换 ----------------

    private void pickPack() {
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

    private void askReplace(final Uri uri, final long size) {
        final boolean has = LibraryPack.present(this);
        showConfirm(tr("替换应用库？", "替換應用庫？", "Replace the library?"),
                has ? tr("先解压校验新库包，校验通过才替换现有库，失败则旧库不动。整个过程需要几百兆到 2GB 的空闲空间。",
                        "先解壓校驗新庫包，校驗通過才替換現有庫，失敗則舊庫不動。整個過程需要幾百兆到 2GB 的空閒空間。",
                        "The new package is unpacked and verified first; only a valid one replaces the current library. Expect several hundred MB to 2GB of free space.")
                        : tr("当前还没有库，这次会直接导入；校验不通过不会留下半个库。",
                        "目前還沒有庫，這次會直接匯入；校驗不通過不會留下半個庫。",
                        "There is no library yet, so this imports it directly; a bad file leaves nothing behind."),
                has ? tr("替换", "替換", "Replace") : tr("导入", "匯入", "Import"), p.primary,
                new Runnable() {
                    @Override public void run() { doReplace(uri, size); }
                });
    }

    private void doReplace(final Uri uri, final long size) {
        startBusy(tr("正在解压并校验新库包…", "正在解壓並校驗新庫包…", "Unpacking and verifying…"));
        new Thread(new Runnable() {
            @Override public void run() {
                AppDb.reset();
                final String err = LibraryPack.importUri(LibraryDataActivity.this, uri, size,
                        new LibraryPack.Progress() {
                            @Override public void on(final int pct, final long done, final long total) {
                                runOnUiThread(new Runnable() {
                                    @Override public void run() {
                                        if (pct >= 0) {
                                            bar.setIndeterminate(false);
                                            bar.setProgress(pct);
                                            status.setText(tr("正在解压 " + pct + "%（已写入 " + mb(done) + "）",
                                                    "正在解壓 " + pct + "%（已寫入 " + mb(done) + "）",
                                                    "Unpacking " + pct + "% (" + mb(done) + " written)"));
                                        } else {
                                            status.setText(tr("已写入 " + mb(done),
                                                    "已寫入 " + mb(done), mb(done) + " written"));
                                        }
                                    }
                                });
                            }
                        });
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        stopBusy();
                        if (err == null) {
                            bar.setProgress(100);
                            status.setTextColor(0xFF2E9E63);
                            status.setText(tr("替换完成，共 " + LibraryPack.total(LibraryDataActivity.this) + " 条",
                                    "替換完成，共 " + LibraryPack.total(LibraryDataActivity.this) + " 條",
                                    "Replaced; " + LibraryPack.total(LibraryDataActivity.this) + " entries"));
                            try { AppDb.reset(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LibraryDataActivity"); }
                            try {
                                android.provider.DocumentsContract.deleteDocument(getContentResolver(), uri);
                            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LibraryDataActivity"); }
                            setResult(RESULT_OK);
                        } else {
                            status.setTextColor(0xFFE05252);
                            status.setText(errText(err));
                        }
                        refreshInfo();
                    }
                });
            }
        }).start();
    }

    /**
     * 确认条：从页面底部升起的抽屉，挂在页面根容器上，不是系统 Dialog。
     * 点空白处或「取消」收起，点主按钮先收起再执行。
     */
    private void showConfirm(String title, String desc, String okLabel, int okColor, final Runnable ok) {
        if (confirmLayer != null) return;
        confirmLayer = new FrameLayout(this);
        confirmLayer.setBackgroundColor(0x66000000);
        confirmLayer.setClickable(true);
        confirmLayer.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dismissConfirm(); }
        });

        final LinearLayout card = Ui.col(this);
        card.setBackground(GlassStyle.on(this) ? GlassStyle.panel(this, 20) : Ui.bg(this, p.surface, 20));
        card.setPadding(Ui.dp(this, 20), Ui.dp(this, 18), Ui.dp(this, 20), Ui.dp(this, 16));
        card.setClickable(true);
        card.addView(Ui.tv(this, title, 18, p.text, true));
        TextView d = Ui.tv(this, desc, 13, p.textSub);
        d.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 16));
        card.addView(d);

        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.END);
        TextView cancel = Ui.tv(this, tr("取消", "取消", "Cancel"), 14, p.textSub, true);
        cancel.setPadding(Ui.dp(this, 18), Ui.dp(this, 10), Ui.dp(this, 18), Ui.dp(this, 10));
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dismissConfirm(); }
        });
        TextView go = Ui.tv(this, okLabel, 14, 0xFFFFFFFF, true);
        go.setGravity(Gravity.CENTER);
        go.setPadding(Ui.dp(this, 22), Ui.dp(this, 11), Ui.dp(this, 22), Ui.dp(this, 11));
        go.setBackground(Ui.bg(this, okColor, 10));
        go.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                dismissConfirm();
                ok.run();
            }
        });
        row.addView(cancel);
        row.addView(Ui.hspacer(this, 10));
        row.addView(go);
        card.addView(row);

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.BOTTOM;
        /* 底部只让出系统导航栏，抽屉贴着它上方，不压住手势条。 */
        lp.bottomMargin = SystemBars.bottom() + Ui.dp(this, 12);
        lp.leftMargin = Ui.dp(this, 12);
        lp.rightMargin = Ui.dp(this, 12);
        confirmLayer.addView(card, lp);
        root.addView(confirmLayer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        card.setTranslationY(Ui.dp(this, 260));
        card.animate().translationY(0f).setDuration(240)
                .setInterpolator(Fx.ease(this)).start();
    }

    private void dismissConfirm() {
        if (confirmLayer == null) return;
        final FrameLayout layer = confirmLayer;
        confirmLayer = null;
        layer.animate().alpha(0f).setDuration(160).withEndAction(new Runnable() {
            @Override public void run() { root.removeView(layer); }
        }).start();
    }

    private String errText(String err) {
        if ("space".equals(err)) return tr("空间不够：先清理空间再替换", "空間不夠：先清理空間再替換", "Not enough space; free some and retry");
        if ("short".equals(err)) return tr("文件太小，不像一份完整的库", "檔案太小，不像一份完整的庫", "File too small to be a full library");
        if ("format".equals(err)) return tr("不是有效的库文件（要 .xz 或 .db）", "不是有效的庫檔案（要 .xz 或 .db）", "Not a valid library file (.xz or .db)");
        if ("empty".equals(err)) return tr("库内容不完整，条目数异常", "庫內容不完整，條目數異常", "Library looks incomplete");
        if ("partial".equals(err)) return tr("这份库不完整，条目数比应有的少；重新导入一遍", "這份庫不完整，條目數比應有的少；重新匯入一遍", "This library is incomplete; import it again");
        if ("replace".equals(err)) return tr("旧库被占用，删不掉；重启后再试", "舊庫被佔用，刪不掉；重啟後再試", "Old library is locked; retry after restart");
        return tr("导入失败：" + err, "匯入失敗：" + err, "Import failed: " + err);
    }

    // ---------------- 公共 ----------------

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        if (req == PICK_DIR) {
            exportTo(uri);
        } else if (req == PICK_LIB) {
            long size = 0;
            Cursor cur = null;
            try {
                cur = getContentResolver().query(uri, null, null, null, null);
                if (cur != null && cur.moveToFirst()) {
                    int idx = cur.getColumnIndex(OpenableColumns.SIZE);
                    if (idx >= 0 && !cur.isNull(idx)) size = cur.getLong(idx);
                }
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LibraryDataActivity"); } finally { if (cur != null) try { cur.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LibraryDataActivity"); } }
            askReplace(uri, size);
        }
    }

    private void startBusy(String text) {
        running = true;
        if (spin != null) spin.setVisibility(View.VISIBLE);
        bar.setVisibility(View.VISIBLE);
        bar.setIndeterminate(true);
        bar.setProgress(0);
        status.setTextColor(p.textSub);
        status.setText(text);
    }

    private void stopBusy() {
        running = false;
        bar.setIndeterminate(false);
        if (spin != null) spin.setVisibility(View.GONE);
    }

    private void progress(final long done, final long total) {
        if (total <= 0) return;
        final int pct = (int) Math.min(100, done * 100 / total);
        runOnUiThread(new Runnable() {
            @Override public void run() {
                bar.setIndeterminate(false);
                bar.setProgress(pct);
                status.setText(tr("正在复制 " + pct + "%（已写出 " + mb(done) + "）",
                        "正在複製 " + pct + "%（已寫出 " + mb(done) + "）",
                        "Copying " + pct + "% (" + mb(done) + " written)"));
            }
        });
    }

    private static String mb(long b) {
        return String.format(java.util.Locale.US, "%.0f MB", b / 1048576.0);
    }

    @Override
    public void onBackPressed() {
        if (running) {
            Toast.makeText(this, tr("正在处理，完成后会自动回到这里",
                    "正在處理，完成後會自動回到這裡",
                    "Working; it returns here when done"), Toast.LENGTH_SHORT).show();
            return;
        }
        if (com.clearblue.furrygamehub.ui.BackStack.handle(this)) return;
        super.onBackPressed();
    }

    @Override public void onConfigurationChanged(android.content.res.Configuration nc) {
        super.onConfigurationChanged(nc);
        /* 清单里声明了 configChanges，系统不会重建；不重建的话横屏后还是竖屏那套宽度，
           内容被拉扁、搜索框被挤。这里主动按新窗口重算一次。 */
        Ui.rebuildOnConfigChange(this);
    }
}
