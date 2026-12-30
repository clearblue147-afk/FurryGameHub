package com.clearblue.furrygamehub.page;

import com.clearblue.furrygamehub.L10n;
import com.clearblue.furrygamehub.data.Backup;
import com.clearblue.furrygamehub.ui.Bars;
import com.clearblue.furrygamehub.ui.Palette;
import com.clearblue.furrygamehub.ui.Sheet;
import com.clearblue.furrygamehub.ui.Spin;
import com.clearblue.furrygamehub.ui.Ui;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.InputStream;

/**
 * 本机备份：把设置、资料、收藏、合集、留言账本、审计这些整包存成一个 JSON 文件，
 * 换机或重装之后整包放回去。
 *
 * 授权信息不进来，见 Backup 里的说明。恢复是整包覆盖同名文件，会先问一句。
 */
public class BackupActivity extends Activity {

    private static final int PICK = 4201;

    private Palette p;
    private TextView status;
    private View spin;
    private LinearLayout body;

    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(com.clearblue.furrygamehub.LocaleHelper.wrap(base));
    }

    private String tr(String zh, String tw, String en) {
        return L10n.tr(this, zh, tw, en);
    }

    public static void open(Activity a) {
        try {
            a.startActivity(new Intent(a, BackupActivity.class));
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "BackupActivity"); }
    }

    @Override protected void onCreate(Bundle st) {
        super.onCreate(st);
        p = Palette.of(this);
        Bars.edgeToEdge(getWindow());
        try { Bars.sync(this); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "BackupActivity"); }
        setContentView(build());
        com.clearblue.furrygamehub.ui.GlassLayer.attach(this);
    }

    private View build() {
        LinearLayout root = Ui.col(this);
        if (!com.clearblue.furrygamehub.ui.SpringStyle.paintPaper(this, root)) root.setBackgroundColor(p.bg);

        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 6));
        TextView back = Ui.tv(this, "‹", 26, p.text, true);
        back.setPadding(Ui.dp(this, 6), 0, Ui.dp(this, 10), 0);
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        head.addView(back);
        head.addView(Ui.tv(this, tr("本机备份", "本機備份", "Local backup"), 17, p.text, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(head);

        status = Ui.tv(this, "", 11, p.textSub);
        status.setPadding(Ui.dp(this, 14), 0, Ui.dp(this, 14), Ui.dp(this, 4));
        root.addView(status);

        ScrollView sv = new ScrollView(this);
        body = Ui.col(this);
        body.setPadding(Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 20));
        sv.addView(body, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        render();
        return root;
    }

    private void render() {
        body.removeAllViews();

        LinearLayout noteCard = Ui.col(this);
        noteCard.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        noteCard.setBackground(com.clearblue.furrygamehub.ui.Pages.cardBg(this, p, 12));
        noteCard.addView(Ui.tv(this, tr(
                "备份包含：设置、个人资料、收藏、我的合集、留言账本、审计记录、下载记录。\n"
                        + "不包含：管理层授权、云端数据、精选图本体。恢复会整包覆盖本机同名数据。",
                "備份包含：設定、個人資料、收藏、我的合集、留言帳本、審計記錄、下載記錄。\n"
                        + "不包含：管理層授權、雲端資料、精選圖本體。恢復會整包覆蓋本機同名資料。",
                "Backup covers settings, profile, favourites, lists, message ledger, audit and downloads.\n"
                        + "It excludes management activation, cloud data and photo bodies. Restore overwrites local data."),
                11.5f, p.textSub));
        body.addView(noteCard);
        body.addView(Ui.spacer(this, 10));

        LinearLayout exp = pageRow(tr("导出到文件", "匯出到檔案", "Export to file"),
                tr("存到本应用的外部文件目录，可用文件管理找到并另存",
                        "存到本應用的外部檔案目錄，可用檔案管理找到並另存",
                        "Saved under this app's external files folder"));
        exp.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { doExport(); }
        });
        body.addView(exp);
        body.addView(Ui.spacer(this, 8));

        LinearLayout imp = pageRow(tr("从备份恢复", "從備份恢復", "Restore from a backup"),
                tr("选一个 .json 备份文件，整包放回去", "選一個 .json 備份檔，整包放回去",
                        "Pick a .json backup and put it back"));
        imp.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { askRestore(); }
        });
        body.addView(imp);
    }

    private LinearLayout pageRow(String title, String sub) {
        LinearLayout r = Ui.col(this);
        r.setPadding(Ui.dp(this, 12), Ui.dp(this, 11), Ui.dp(this, 12), Ui.dp(this, 11));
        r.setBackground(com.clearblue.furrygamehub.ui.Pages.cardBg(this, p, 12));
        r.addView(Ui.tv(this, title, 13.5f, p.text, true));
        r.addView(Ui.tv(this, sub, 11, p.textSub));
        Ui.clickable(this, r, p, 12);
        return r;
    }

    private void doExport() {
        status.setText(tr("正在打包…", "正在打包…", "Packing…"));
        spin = new Spin(this, Spin.colorOf(this, p), 2.2f);
        final String json = Backup.exportJson(this);
        final String path = Backup.write(this, json);
        if (path.length() == 0) {
            status.setText(tr("没写成文件，存储可能不可用", "沒寫成檔案，儲存可能不可用",
                    "Could not write the file; storage unavailable"));
            return;
        }
        status.setText(tr("已导出：", "已匯出：", "Exported: ") + path);
        com.clearblue.furrygamehub.data.Audit.noteLocal(this, "backup.export", path);
    }

    private void askRestore() {
        LinearLayout box = Sheet.body(this, p);
        box.addView(Sheet.title(this, p, tr("从备份恢复？", "從備份恢復？", "Restore from backup?")));
        box.addView(Sheet.note(this, p, tr(
                "会先清空本机同名数据再写回去，恢复完要重开软件才全生效。",
                "會先清空本機同名資料再寫回去，恢復完要重開軟體才全生效。",
                "Local data with the same name is cleared first; restart the app afterwards.")));
        LinearLayout go = Sheet.row(this, p, tr("选文件", "選檔案", "Pick a file"), null, p.primary);
        go.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Sheet.dismissTop(BackupActivity.this);
                try {
                    Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                    i.addCategory(Intent.CATEGORY_OPENABLE);
                    i.setType("*/*");
                    startActivityForResult(i, PICK);
                } catch (Throwable t) {
                    status.setText(tr("这台设备没有文件选择器", "這台裝置沒有檔案選擇器",
                            "No file picker on this device"));
                }
            }
        });
        box.addView(go);
        LinearLayout no = Sheet.row(this, p, tr("算了", "算了", "Cancel"), null, p.textSub);
        no.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Sheet.dismissTop(BackupActivity.this); }
        });
        box.addView(no);
        Sheet.show(this, p, box);
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != PICK || res != RESULT_OK || data == null) return;
        Uri u = data.getData();
        if (u == null) return;
        status.setText(tr("正在读取备份…", "正在讀取備份…", "Reading the backup…"));
        String text = "";
        try {
            InputStream in = getContentResolver().openInputStream(u);
            if (in != null) {
                java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int r;
                int total = 0;
                while ((r = in.read(buf)) > 0) {
                    total += r;
                    if (total > 8 * 1024 * 1024) break;
                    bo.write(buf, 0, r);
                }
                in.close();
                text = new String(bo.toByteArray(), "UTF-8");
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "BackupActivity"); }
        if (text.trim().length() == 0) {
            status.setText(tr("这个文件读不出来，可能不是备份", "這個檔案讀不出來，可能不是備份",
                    "Cannot read that file; it may not be a backup"));
            return;
        }
        int n = Backup.restore(this, text);
        if (n < 0) {
            status.setText(tr("不是本软件的备份文件", "不是本軟體的備份檔案", "Not a backup from this app"));
            return;
        }
        status.setText(tr("已恢复 " + n + " 项，重开软件后全部生效",
                "已恢復 " + n + " 項，重開軟體後全部生效",
                "Restored " + n + " entries; restart the app to apply"));
        com.clearblue.furrygamehub.data.Audit.noteLocal(this, "backup.restore", String.valueOf(n));
    }

    @Override public void onConfigurationChanged(android.content.res.Configuration nc) {
        super.onConfigurationChanged(nc);
        /* 清单里声明了 configChanges，系统不会重建；不重建的话横屏后还是竖屏那套宽度，
           内容被拉扁、搜索框被挤。这里主动按新窗口重算一次。 */
        Ui.rebuildOnConfigChange(this);
    }
}
