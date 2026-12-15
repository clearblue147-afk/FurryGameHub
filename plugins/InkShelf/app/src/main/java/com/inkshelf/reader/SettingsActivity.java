package com.inkshelf.reader;

import androidx.activity.ComponentActivity;
import com.inkshelf.core.ui.InkTr;

import com.inkshelf.feature.settings.SettingsData;
import com.inkshelf.feature.settings.SettingsViewFactory;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 墨阁设置：主题、阅读模式、应用锁、无痕、备份与数据。 */
public class SettingsActivity extends ComponentActivity {
    private Palette p;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        InkTr.setLanguage(LocaleHelper.language(this));
        p = Palette.of(this);
        getWindow().setStatusBarColor(p.bg); getWindow().setNavigationBarColor(p.bg);
        getWindow().getDecorView().setSystemUiVisibility(p.dark ? 0
                : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        render();
    }

    private void render() {
        SettingsData d = new SettingsData();
        String mode = Palette.mode(this);
        d.themeIndex = "light".equals(mode) ? 0 : "dark".equals(mode) ? 1 : "auto".equals(mode) ? 2 : 3;

        d.add("阅读器", "reader_mode", "默认阅读模式", modeLabel());
        d.add("", "shelf_list", "书架布局", Store.sp(this).getBoolean("shelf_list", false) ? "列表" : "网格");
        d.add("", "reader_dual", "双页阅读", Store.sp(this).getBoolean("reader_dual", false) ? "左右两页并排" : "单页");
        d.add("", "incognito", "无痕阅读", Store.sp(this).getBoolean("incognito", false) ? "不写历史与统计" : "正常记录");
        int ratio = Store.sp(this).getInt("reader_tap_ratio", 30);
        d.add("", "reader_tap", "阅读点击区", "左 " + ratio + "% / 右 " + ratio + "% · 中区呼出菜单");
        d.add("", "lock", "应用锁", Lock.enabled(this) ? "已开启 · 打开墨阁需 PIN" : "未开启");
        d.add("", "", "屏幕常亮", "阅读时保持常亮");
        d.add("", "", "双击缩放", "双击在 1x / 2x 之间切换");

        d.add("数据", "allow_nsfw", "18+ 仓库内容", Store.allowNsfw(this) ? "允许显示与安装" : "全局隐藏");
        d.add("", "extensions", "扩展宿主", "扫描已安装 APK · DexClassLoader 加载源");
        d.add("", "default_category", "默认分类", Store.defaultCategory(this));
        d.add("", "auto_backup", "自动备份", Backup.autoSummary(this));
        d.add("", "external_backup", "外部自动备份", Backup.externalSummary(this));
        d.add("", "backup_full", "备份与恢复", "ZIP + CRC 的完整快照");
        d.add("", "reset_stats", "清除阅读统计", "不会删除书架");
        d.add("", "downloads", "下载队列", downloadLabel());
        d.add("", "auto_update", "自动检查更新", autoLabel());
        d.add("", "check_updates", "检查全部 MangaDex 更新", "逐个检查书架中的在线作品");
        d.add("", "clear_history", "清空阅读历史", "不会删除书架");

        d.add("关于", "anilist_token", "AniList 追踪", Tracker.token(this).length() > 0 ? "Token 已保存 · 可同步" : "未填写 Token · 只能本地追踪");
        d.add("", "", "墨阁版本", versionName() + " · 单机版");
        d.add("", "crash_log", "崩溃日志", CrashLog.read(this).length() > 0 ? "有最近一次记录" : "暂无");
        d.add("", "about", "开源许可与免责声明", "Apache-2.0 / 参考说明");

        setContentView(SettingsViewFactory.create(this, d, p.dark, this::onAction));
    }

    private void onAction(String id) {
        if (id.startsWith("theme:")) {
            int i = Integer.parseInt(id.substring(6));
            Palette.setMode(this, i == 0 ? "light" : i == 1 ? "dark" : i == 2 ? "auto" : "amoled");
            recreate();
            return;
        }
        switch (id) {
            case "reader_mode": modeDialog(); break;
            case "shelf_list": {
                boolean list = Store.sp(this).getBoolean("shelf_list", false);
                Store.sp(this).edit().putBoolean("shelf_list", !list).apply(); render(); break;
            }
            case "reader_dual": {
                boolean dual = Store.sp(this).getBoolean("reader_dual", false);
                Store.sp(this).edit().putBoolean("reader_dual", !dual).apply(); render(); break;
            }
            case "incognito": {
                boolean off = Store.sp(this).getBoolean("incognito", false);
                Store.sp(this).edit().putBoolean("incognito", !off).apply(); render(); break;
            }
            case "reader_tap": {
                int r = Store.sp(this).getInt("reader_tap_ratio", 30);
                int next = r >= 40 ? 20 : (r >= 30 ? 40 : 30);
                Store.sp(this).edit().putInt("reader_tap_ratio", next).apply();
                Tr.toast(this, "点击区改为 " + next + "%", android.widget.Toast.LENGTH_SHORT).show();
                render(); break;
            }
            case "lock": lockDialog(); break;
            case "allow_nsfw":
                Store.setAllowNsfw(this, !Store.allowNsfw(this));
                render(); break;
            case "default_category": categoryDialog(); break;
            case "auto_backup": autoBackupDialog(); break;
            case "external_backup": externalBackupDialog(); break;
            case "backup_full": backup(); break;
            case "reset_stats": Store.resetStats(this); render(); break;
            case "downloads": toggleDownloads(); break;
            case "auto_update": {
                int h = Store.autoUpdateHours(this);
                int next = h == 0 ? 6 : (h >= 24 ? 0 : (h >= 12 ? 24 : (h >= 6 ? 12 : 6)));
                Store.setAutoUpdateHours(this, next);
                render(); break;
            }
            case "check_updates": checkAllUpdates(); break;
            case "clear_history": clearHistoryDialog(); break;
            case "anilist_token": trackerDialog(); break;
            case "crash_log": crashDialog(); break;
            case "extensions": startActivity(new android.content.Intent(this, ExtensionActivity.class)); break;
            case "about": startActivity(new android.content.Intent(this, AboutActivity.class)); break;
        }
    }

    private void autoBackupDialog() {
        new android.app.AlertDialog.Builder(this).setTitle("自动备份")
                .setMessage("每天首次打开时自动留一份本机备份，最多保留 7 份。\n\n不会上传，也不占用外部存储。")
                .setPositiveButton("立即备份", (d, w) -> { Backup.autoNow(this); render(); })
                .setNegativeButton("关闭", null).show();
    }

    private void externalBackupDialog() {
        if (Store.sp(this).getString("backup_tree_uri", "").length() == 0) {
            new android.app.AlertDialog.Builder(this).setTitle("外部自动备份")
                    .setMessage("选择一个文件夹；每天首次打开墨阁时写一份 JSON 快照到该目录。使用的是系统 SAF 权限，不申请存储权限。")
                    .setPositiveButton("选择文件夹", (d, w) -> Backup.chooseExternal(this))
                    .setNegativeButton("取消", null).show();
        } else {
            new android.app.AlertDialog.Builder(this).setTitle("外部自动备份")
                    .setMessage(Backup.externalSummary(this))
                    .setPositiveButton("立即写入", (d, w) -> {
                        boolean ok = Backup.writeExternalForce(this);
                        Tr.toast(this, ok ? "已写入外部目录" : "写入失败，请重新选择目录",
                                android.widget.Toast.LENGTH_SHORT).show(); render();
                    })
                    .setNeutralButton("更换目录", (d, w) -> Backup.chooseExternal(this))
                    .setNegativeButton("关闭", (d, w) -> { Backup.clearExternal(this); render(); }).show();
        }
    }

    private void clearHistoryDialog() {
        new android.app.AlertDialog.Builder(this)
                .setMessage("只删除阅读时间线，不删除书架条目。")
                .setPositiveButton("清空", (d, w) -> { Store.clearHistory(this); render(); })
                .setNegativeButton("取消", null).show();
    }

    private String modeLabel() {
        String m = Store.sp(this).getString("reader_mode", "webtoon");
        if ("rtl".equals(m)) return "RTL 分页";
        if ("vertical".equals(m)) return "上下分页";
        if ("webtoon".equals(m)) return "长条 Webtoon";
        return "左右分页";
    }

    private void modeDialog() {
        String[] labels = {"左右分页", "RTL 分页", "上下分页", "长条 Webtoon"};
        String[] keys = {"ltr", "rtl", "vertical", "webtoon"};
        String cur = Store.sp(this).getString("reader_mode", "webtoon");
        int checked = 0; for (int i = 0; i < keys.length; i++) if (keys[i].equals(cur)) checked = i;
        new android.app.AlertDialog.Builder(this).setTitle("默认阅读模式")
                .setSingleChoiceItems(labels, checked, (d, w) -> {
                    Store.sp(this).edit().putString("reader_mode", keys[w]).apply(); d.dismiss(); render();
                }).show();
    }


    /** 全局逐本检查 MangaDex 更新；只处理在线作品，串行避免同时打 API。 */

    /** AniList Token 只存在本机 SharedPreferences；不写入日志、不上传。 */
    private void trackerDialog() {
        android.widget.EditText e = new TrEditText(this);
        e.setSingleLine(true);
        e.setHint("粘贴 AniList Token");
        e.setText(Tracker.token(this));
        e.setTextColor(p.text); e.setHintTextColor(p.textSub);
        e.setBackground(Ui.bg(this, p.surfaceAlt, 10));
        e.setPadding(Ui.dp(this, 10), Ui.dp(this, 9), Ui.dp(this, 10), Ui.dp(this, 9));
        LinearLayout box = Ui.col(this);
        box.setPadding(Ui.dp(this, 20), Ui.dp(this, 6), Ui.dp(this, 20), 0);
        box.addView(Ui.tv(this, "在 AniList 开发者设置创建 Token 后粘贴；墨阁只用它更新状态、评分和进度。", 10.5f, p.textSub));
        box.addView(Ui.spacer(this, 6)); box.addView(e);
        new android.app.AlertDialog.Builder(this).setTitle("AniList 追踪")
                .setView(box)
                .setPositiveButton("保存", (d, w) -> {
                    Tracker.setToken(this, e.getText().toString());
                    Tr.toast(this, Tracker.token(this).length() > 0 ? "Token 已保存" : "已清空 Token",
                            android.widget.Toast.LENGTH_SHORT).show();
                    render();
                })
                .setNeutralButton("清除", (d, w) -> { Tracker.setToken(this, ""); render(); })
                .setNegativeButton("取消", null).show();
    }

    private void crashDialog() {
        final String log = CrashLog.read(this);
        if (log.length() == 0) {
            Tr.toast(this, "还没有崩溃记录", android.widget.Toast.LENGTH_SHORT).show();
            return;
        }
        String shown = log.length() > 16000 ? log.substring(0, 16000) + "\n…（已截断，分享可看完整内容）" : log;
        new android.app.AlertDialog.Builder(this).setTitle("最近崩溃日志")
                .setMessage(shown)
                .setPositiveButton("分享/导出", (d, w) -> {
                    android.content.Intent send = new android.content.Intent(android.content.Intent.ACTION_SEND);
                    send.setType("text/plain");
                    send.putExtra(android.content.Intent.EXTRA_SUBJECT, "墨阁崩溃日志");
                    send.putExtra(android.content.Intent.EXTRA_TEXT, log);
                    startActivity(android.content.Intent.createChooser(send, "导出崩溃日志"));
                })
                .setNeutralButton("清空", (d, w) -> { CrashLog.clear(this); render(); })
                .setNegativeButton("关闭", null).show();
    }


    private String autoLabel() {
        int h = Store.autoUpdateHours(this);
        if (h <= 0) return "已关闭";
        long last = Store.lastUpdateCheck(this);
        String when = last == 0 ? "尚未检查" : "上次 " + new java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.CHINA).format(new java.util.Date(last));
        return "每 " + h + " 小时 · " + when;
    }

    private String downloadLabel() {
        int n = DownloadQueue.size(this);
        if (DownloadQueue.paused(this)) return "已暂停 · " + n + " 章待处理";
        return n == 0 ? "空闲" : "运行中 · " + n + " 章待处理";
    }

    private void toggleDownloads() {
        if (DownloadQueue.paused(this)) {
            DownloadQueue.resume(this);
            Tr.toast(this, "已继续下载队列", android.widget.Toast.LENGTH_SHORT).show();
        } else if (DownloadQueue.size(this) == 0) {
            Tr.toast(this, "队列是空的", android.widget.Toast.LENGTH_SHORT).show();
        } else {
            DownloadQueue.pause(this);
            stopService(new android.content.Intent(this, DownloadService.class));
            Tr.toast(this, "已暂停，队列保留", android.widget.Toast.LENGTH_SHORT).show();
        }
        render();
    }

    private void checkAllUpdates() {
        java.util.List<Store.Manga> queue = new java.util.ArrayList<>();
        for (Store.Manga m : Store.library(this)) {
            if ("MangaDex".equals(m.source)) queue.add(m);
        }
        if (queue.isEmpty()) {
            Tr.toast(this, "书架里还没有 MangaDex 作品", android.widget.Toast.LENGTH_SHORT).show();
            return;
        }
        final android.app.AlertDialog d = new android.app.AlertDialog.Builder(this)
                .setTitle("检查全部更新").setMessage("准备检查…").setCancelable(false).create();
        d.show();
        SpringStyle.animateDialog(d);
        Store.setLastUpdateCheck(this, System.currentTimeMillis());
        final int[] added = {0};
        checkNext(queue, 0, d, added);
    }

    private void checkNext(final java.util.List<Store.Manga> queue, final int index,
                           final android.app.AlertDialog d, final int[] added) {
        if (index >= queue.size()) {
            d.dismiss();
            Tr.toast(this, "检查完成，共发现 " + added[0] + " 个新章节",
                    android.widget.Toast.LENGTH_LONG).show();
            render();
            return;
        }
        final Store.Manga m = queue.get(index);
        final int before = m.chapters.size();
        d.setMessage("正在检查 " + (index + 1) + " / " + queue.size() + "：\n" + m.title);
        MangaDexSource.refresh(m, (next, error) -> runOnUiThread(() -> {
            if (next != null) {
                int delta = Math.max(0, next.chapters.size() - before);
                added[0] += delta;
                Store.save(this, m);
            }
            checkNext(queue, index + 1, d, added);
        }));
    }

    private void backup() { Backup.dialog(this, p); }

    private String versionName() {
        try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Throwable t) { return "1.4.0034"; }
    }

    private void lockDialog() {
        if (Lock.enabled(this)) {
            new android.app.AlertDialog.Builder(this).setTitle("应用锁")
                    .setItems(new String[]{"修改 PIN", "关闭应用锁"}, (d, w) -> {
                        if (w == 0) askPin(true); else { Lock.clear(this); render(); }
                    }).show();
        } else askPin(false);
    }

    private void askPin(boolean change) {
        android.widget.EditText e = new TrEditText(this);
        e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        e.setHint("4 位以上数字 PIN");
        android.widget.LinearLayout box = Ui.col(this);
        box.setPadding(Ui.dp(this, 20), Ui.dp(this, 4), Ui.dp(this, 20), 0);
        box.addView(e);
        new android.app.AlertDialog.Builder(this)
                .setTitle(change ? "修改 PIN" : "设置应用锁")
                .setView(box)
                .setPositiveButton("保存", (d, w) -> {
                    String pin = e.getText().toString().trim();
                    if (pin.length() < 4) { Tr.toast(this, "至少 4 位", android.widget.Toast.LENGTH_SHORT).show(); return; }
                    Lock.setPin(this, pin); render();
                })
                .setNegativeButton("取消", null).show();
    }

    private void categoryDialog() {
        java.util.List<String> cats = Store.categories(this);
        new android.app.AlertDialog.Builder(this).setTitle("默认分类")
                .setItems(cats.toArray(new String[0]), (d, w) -> {
                    Store.setDefaultCategory(this, cats.get(w));
                    render();
                }).show();
    }

    @Override protected void onActivityResult(int req, int res, android.content.Intent data) {
        super.onActivityResult(req, res, data);
        if (req == Backup.REQ_EXPORT && res == RESULT_OK && data != null && data.getData() != null)
            Backup.write(this, data.getData());
        if (req == Backup.REQ_IMPORT && res == RESULT_OK && data != null && data.getData() != null)
            Backup.restore(this, data.getData());
        if (req == Backup.REQ_TREE && res == RESULT_OK && data != null && data.getData() != null) {
            Backup.setExternalTree(this, data.getData());
            Tr.toast(this, "外部自动备份已设置", android.widget.Toast.LENGTH_SHORT).show();
            render();
        }
    }

}
