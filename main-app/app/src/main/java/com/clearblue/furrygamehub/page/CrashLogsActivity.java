package com.clearblue.furrygamehub.page;

import com.clearblue.furrygamehub.R;
import com.clearblue.furrygamehub.L10n;
import com.clearblue.furrygamehub.LocaleHelper;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.app.Activity;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * 崩溃日志：同一个人装过的软件崩了，会把一份精简记录发到云端；
 * 管理层（或带「官方」称号的人）在这里能看到是谁、什么设备、什么时候、哪一版、崩在哪。
 *
 * 上面是云端收到的（按时间倒序），下面是这台设备自己的崩溃文件。
 */
public class CrashLogsActivity extends Activity implements com.clearblue.furrygamehub.ui.Refreshable {

    public static void open(Activity from) {
        from.startActivity(new Intent(from, CrashLogsActivity.class));
    }

    private Palette p;
    private boolean glass;
    private BounceScrollView scroll;
    private GlassParallax parallax;
    private LinearLayout col;
    private LinearLayout cloudBox;
    private LinearLayout localBox;

    @Override public void reload() {
        try { recreate(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CrashLogsActivity"); }
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        try { CrashLog.install(getApplicationContext()); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CrashLogsActivity"); }
        try { AppLog.init(getApplicationContext()); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CrashLogsActivity"); }
        applyTheme();
        p = Palette.of(this);
        LayoutCfg cfg = LayoutCfg.compute(this);
        Ui.setScale(cfg.textScale * LocaleHelper.fontFactor(this));
        setContentView(build());
        com.clearblue.furrygamehub.ui.GlassLayer.attach(this);
        renderLocal();
        loadCloud();
    }

    @Override public void onConfigurationChanged(android.content.res.Configuration nc) {
        super.onConfigurationChanged(nc);
        try { recreate(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CrashLogsActivity"); }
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
        FrameLayout root = new FrameLayout(this);
        if (!SpringStyle.paintPaper(this, root)) root.setBackgroundColor(p.bg);
        if (glass) {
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
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);
        col = Ui.col(this);
        int pad = Ui.dp(this, glass ? 18 : 22);
        col.setPadding(pad + SystemBars.left(), Ui.dp(this, glass ? 14 : 18) + SystemBars.top(),
                pad + SystemBars.right(), Ui.dp(this, 28) + SystemBars.bottom());

        TextView back = Ui.tv(this, "← " + tr("返回", "返回", "Back"), 13, p.textSub);
        back.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 10));
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        if (glass) GlassPages.legible(this, p, back);
        col.addView(back);
        TextView bigTitle = Ui.tv(this, tr("崩溃日志", "崩潰日誌", "Crash log"), 24, p.text, true);
        if (glass) GlassPages.legible(this, p, bigTitle);
        col.addView(bigTitle);
        TextView note = Ui.tv(this, tr("别人装着的软件崩了会自动发一份到这里：谁、什么设备、什么时候、哪一版、崩在哪一行。",
                        "別人裝著的軟體崩了會自動發一份到這裡：誰、什麼裝置、什麼時候、哪一版、崩在哪一行。",
                        "When someone's build crashes it sends a copy here: who, which device, when, which build and where."),
                12, p.textSub);
        note.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 12));
        if (glass) GlassPages.legible(this, p, note);
        col.addView(note);

        if (!CrashReport.canRead(this)) {
            LinearLayout box = card();
            box.addView(Ui.tv(this, tr("这个页面只对管理层和带「官方」称号的人可见。",
                            "這個頁面只對管理層和帶「官方」稱號的人可見。",
                            "This page is visible only to the management layer and official-titled users."),
                    13, p.textSub));
            col.addView(box);
        } else {
            LinearLayout tool = Ui.row(this);
            tool.setGravity(Gravity.CENTER_VERTICAL);
            TextView refresh = pill(tr("重新拉取", "重新拉取", "Refresh"), p.primary, true);
            refresh.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { loadCloud(); }
            });
            tool.addView(refresh);
            TextView local = pill(tr("清掉本机文件", "清掉本機檔案", "Clear local files"), p.textSub, false);
            local.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    int n = CrashLog.clear(CrashLogsActivity.this);
                    Toast.makeText(CrashLogsActivity.this,
                            tr("已清掉 " + n + " 份本机日志", "已清掉 " + n + " 份本機日誌",
                                    "Removed " + n + " local files"), Toast.LENGTH_SHORT).show();
                    renderLocal();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.leftMargin = Ui.dp(this, 8);
            tool.addView(local, lp);
            TextView export = pill(tr("导出全部", "匯出全部", "Export all"), p.textSub, false);
            export.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { exportAll(); }
            });
            LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            elp.leftMargin = Ui.dp(this, 8);
            tool.addView(export, elp);
            TextView wipe = pill(tr("清空崩溃日志", "清空崩潰日誌", "Clear crash log"), p.textSub, false);
            wipe.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { wipeSheet(); }
            });
            LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            wlp.leftMargin = Ui.dp(this, 8);
            tool.addView(wipe, wlp);
            col.addView(tool);
            col.addView(Ui.spacer(this, 10));

            cloudBox = Ui.col(this);
            col.addView(cloudBox);
            showCloudNote(tr("正在汇总云端崩溃记录…", "正在彙整雲端崩潰記錄…", "Collecting cloud crash records…"));

            col.addView(Ui.spacer(this, 14));
            col.addView(Ui.tv(this, tr("这台设备的崩溃文件", "這台裝置的崩潰檔案", "Crash files on this device"),
                    15, p.text, true));
            localBox = Ui.col(this);
            col.addView(localBox);
        }

        scroll.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return root;
    }

    /** 「清空崩溃日志」：云端那批保留消息、本机那些文件，分开选，别一把全扫光。 */
    private void wipeSheet() {
        final android.app.Dialog[] hold = new android.app.Dialog[1];
        LinearLayout box = Sheet.body(this, p);
        box.addView(Sheet.title(this, p, tr("清空崩溃日志", "清空崩潰日誌", "Clear crash log")));
        box.addView(Sheet.note(this, p, tr("云端的是所有人报上来的记录，清掉之后别人的也看不到了；本机的是这台设备自己留下的文件。",
                "雲端的是所有人報上來的記錄，清掉之後別人的也看不到了；本機的是這台裝置自己留下的檔案。",
                "Cloud records are everyone's reports — clearing them removes them for everyone. Local files are this device's own.")));
        LinearLayout onlyCloud = Sheet.row(this, p, tr("只清云端记录", "只清雲端記錄", "Cloud records only"),
                tr("本机文件留着，导出还能用", "本機檔案留著，匯出還能用",
                        "Local files stay, exports still work"), p.primary);
        LinearLayout both = Sheet.row(this, p, tr("云端和本机一起清", "雲端和本機一起清", "Cloud and local together"),
                tr("两边都清干净", "兩邊都清乾淨", "Wipe both sides"), p.text);
        LinearLayout onlyLocal = Sheet.row(this, p, tr("只清本机文件", "只清本機檔案", "Local files only"),
                tr("云端记录还在", "雲端記錄還在", "Cloud records stay"), p.text);
        box.addView(onlyCloud);
        box.addView(both);
        box.addView(onlyLocal);
        hold[0] = Sheet.showUntracked(this, box);
        /* 以前这个框没登记进返回链：按返回是直接把整页退掉、弹窗跟着消失，
           看着像「弹窗自己没了」。登记成一层后，返回先关框，框关不掉才轮到页面。 */
        final com.clearblue.furrygamehub.ui.BackStack.Layer layer =
                com.clearblue.furrygamehub.ui.BackStack.ofDialog(hold[0]);
        com.clearblue.furrygamehub.ui.BackStack.push(layer);
        hold[0].setOnDismissListener(new android.content.DialogInterface.OnDismissListener() {
            @Override public void onDismiss(android.content.DialogInterface d) {
                com.clearblue.furrygamehub.ui.BackStack.pop(layer);
            }
        });
        onlyCloud.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { doWipe(true, false, hold); }
        });
        both.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { doWipe(true, true, hold); }
        });
        onlyLocal.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { doWipe(false, true, hold); }
        });
    }

    private void doWipe(boolean cloud, boolean local, final android.app.Dialog[] hold) {
        if (hold[0] != null) hold[0].dismiss();
        if (local) {
            int n = CrashLog.clear(this);
            renderLocal();
            if (!cloud) {
                Toast.makeText(this, tr("已清掉 " + n + " 份本机日志", "已清掉 " + n + " 份本機日誌",
                        "Removed " + n + " local files"), Toast.LENGTH_SHORT).show();
                return;
            }
        }
        if (cloud) {
            List<JSONObject> list = lastRaw != null && !lastRaw.isEmpty() ? lastRaw : lastCloud;
            if (list == null || list.isEmpty()) {
                showCloudNote(tr("云端本来就没有记录。", "雲端本來就沒有記錄。", "Nothing in the cloud."));
                return;
            }
            showCloudNote(tr("正在清空云端记录…", "正在清空雲端記錄…", "Clearing cloud records…"));
            CrashReport.wipeCloud(this, list, new CrashReport.Wipe() {
                @Override public void done(final int cleared, final String err) {
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            lastCloud = null;
                            Toast.makeText(CrashLogsActivity.this,
                                    err == null ? tr("已清掉云端 " + cleared + " 条", "已清掉雲端 " + cleared + " 條",
                                            "Cleared " + cleared + " cloud records") : err,
                                    Toast.LENGTH_SHORT).show();
                            loadCloud();
                        }
                    });
                }
            });
        }
    }

    /** 最近一次拉回来的云端记录，导出用它，不再重复请求。 */
    private List<JSONObject> lastCloud;
    /** 同一次拉取的全部原始条目（含重复主题），清空云端时按它逐条清。 */
    private List<JSONObject> lastRaw;

    /** 把当前筛选结果写成 txt，放到缓存目录再走分享。 */
    private void exportCloud() {
        List<JSONObject> list = filterCloud(cloudAll);
        if (list.isEmpty()) {
            Toast.makeText(this, tr("没有可导出的记录", "沒有可匯出的記錄", "Nothing to export"),
                    Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            StringBuilder b = new StringBuilder();
            java.text.SimpleDateFormat f = new java.text.SimpleDateFormat(
                    "yyyy-MM-dd HH:mm:ss", Locale.getDefault());
            b.append("FGH crash records, ").append(list.size()).append(" entries\n\n");
            for (JSONObject o : list) {
                b.append(f.format(new Date(o.optLong("at", 0L)))).append("  ")
                        .append(o.optString("id", "")).append("  ")
                        .append(o.optString("n", "")).append("  ")
                        .append(o.optString("dv", "")).append("  ")
                        .append(o.optString("os", "")).append("  v")
                        .append(o.optString("ver", "")).append("\n")
                        .append("  ").append(o.optString("msg", "")).append("\n")
                        .append(o.optString("st", "")).append("\n\n");
            }
            java.io.File out = new java.io.File(getCacheDir(), "crash-cloud.txt");
            java.io.FileOutputStream fo = new java.io.FileOutputStream(out);
            fo.write(b.toString().getBytes("UTF-8"));
            fo.flush();
            fo.close();
            Toast.makeText(this, tr("已导出 ", "已匯出 ", "Saved ") + out.getName(),
                    Toast.LENGTH_SHORT).show();
            android.net.Uri uri = com.clearblue.furrygamehub.data.ExportProvider.uriFor(this, out);
            android.content.Intent it = new android.content.Intent(android.content.Intent.ACTION_SEND);
            it.setType("text/plain");
            it.putExtra(android.content.Intent.EXTRA_STREAM, uri);
            it.setClipData(android.content.ClipData.newRawUri("crash", uri));
            it.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(android.content.Intent.createChooser(it,
                    tr("分享崩溃记录", "分享崩潰記錄", "Share crash records")));
        } catch (Throwable t) {
            Toast.makeText(this, tr("导出失败：", "匯出失敗：", "Export failed: ") + t.getMessage(),
                    Toast.LENGTH_LONG).show();
        }
    }

    private void showCloudNote(String text) {
        if (cloudBox == null) return;
        cloudBox.removeAllViews();
        LinearLayout box = card();
        boolean busy = text != null && (text.contains("正在") || text.contains("Collecting") || text.contains("Clearing"));
        if (busy) {
            box.addView(Spin.row(this, p, text, 12.5f, Spin.colorOf(this, p)));
        } else {
            TextView tv = Ui.tv(this, text, 12.5f, p.textSub);
            if (glass) GlassPages.legible(this, p, tv);
            box.addView(tv);
        }
        cloudBox.addView(box);
    }

    private void loadCloud() {
        if (cloudBox == null) return;
        showCloudNote(tr("正在汇总云端崩溃记录…", "正在彙整雲端崩潰記錄…", "Collecting cloud crash records…"));
        new Thread(new Runnable() {
            @Override public void run() {
                final List<JSONObject> raw = CrashReport.fetchAllRaw(CrashLogsActivity.this);
                final List<JSONObject> list = CrashReport.dedupe(raw);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        lastRaw = raw;
                        renderCloud(list);
                    }
                });
            }
        }).start();
    }

    /** 全部云端条目：筛选、分页都基于它，重新画时不再联网。 */
    private List<JSONObject> cloudAll;
    private static final int PAGE = 20;
    private int pageNo;
    /** 0 全部 / 1 今天 / 2 最近七天。 */
    private int filterDays;
    /** 版本筛选：空＝全部；否则只留这个版本号报上来的。 */
    private String filterVer = "";

    private void renderCloud(List<JSONObject> all) {
        cloudAll = all;
        pageNo = 0;
        drawCloud();
    }

    private List<JSONObject> filterCloud(List<JSONObject> all) {
        if (all == null) return new ArrayList<JSONObject>();
        if (filterDays == 0 && filterVer.length() == 0) return all;
        long now = System.currentTimeMillis();
        long from = filterDays == 1 ? startOfToday() : now - 7L * 24 * 3600 * 1000;
        List<JSONObject> out = new ArrayList<JSONObject>();
        for (JSONObject o : all) {
            if (o == null) continue;
            if (o.optLong("at", 0L) < from) continue;
            if (filterVer.length() > 0 && !filterVer.equals(o.optString("ver", ""))) continue;
            out.add(o);
        }
        return out;
    }

    private long startOfToday() {
        java.util.Calendar cal = java.util.Calendar.getInstance();
        cal.set(java.util.Calendar.HOUR_OF_DAY, 0);
        cal.set(java.util.Calendar.MINUTE, 0);
        cal.set(java.util.Calendar.SECOND, 0);
        cal.set(java.util.Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
    }

    private void drawCloud() {
        cloudBox.removeAllViews();
        List<JSONObject> filtered = filterCloud(cloudAll);
        int pages = Math.max(1, (filtered.size() + PAGE - 1) / PAGE);
        if (pageNo >= pages) pageNo = pages - 1;
        if (pageNo < 0) pageNo = 0;
        int from = pageNo * PAGE;
        int to = Math.min(filtered.size(), from + PAGE);
        List<JSONObject> list = new ArrayList<JSONObject>(filtered.subList(from, to));
        if (list.isEmpty()) {
            showCloudNote(tr("云端还没有崩溃记录（或者这次没连上）。",
                    "雲端還沒有崩潰記錄（或者這次沒連上）。",
                    "No crash records in the cloud yet (or it could not be reached)."));
            return;
        }
        lastCloud = list;
        /* 同一个设备、同一个版本、同一个异常合成一组：一条一条列，管理层根本看不出「到底几个问题」 */
        final java.util.LinkedHashMap<String, java.util.List<JSONObject>> groups =
                new java.util.LinkedHashMap<String, java.util.List<JSONObject>>();
        for (JSONObject o : list) {
            String key = o.optString("dv", "") + "|" + o.optString("ver", "") + "|" + o.optString("msg", "");
            java.util.List<JSONObject> g = groups.get(key);
            if (g == null) {
                g = new java.util.ArrayList<JSONObject>();
                groups.put(key, g);
            }
            g.add(o);
        }
        LinearLayout head = card();
        head.addView(Ui.tv(this, tr("云端收到 " + list.size() + " 条，归成 " + groups.size() + " 个问题",
                        "雲端收到 " + list.size() + " 條，歸成 " + groups.size() + " 個問題",
                        list.size() + " reports, grouped into " + groups.size() + " issues"),
                13, p.primary, true));
        head.addView(Ui.tv(this, tr("同一台机器、同一个版本、同一个异常只算一个问题；组内按时间排。",
                        "同一台機器、同一個版本、同一個異常只算一個問題；組內依時間排。",
                        "Same device, same build, same exception counts once; entries sorted by time."),
                10.5f, p.textSub));
        /* 时间筛选 */
        LinearLayout chips = Ui.row(this);
        chips.setPadding(0, Ui.dp(this, 8), 0, 0);
        final String[] names = {tr("全部", "全部", "All"), tr("今天", "今天", "Today"),
                tr("最近七天", "最近七天", "7 days")};
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            TextView chip = pill(names[i], filterDays == i ? p.primary : p.textSub, false);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    filterDays = idx;
                    pageNo = 0;
                    drawCloud();
                }
            });
            chips.addView(chip);
            chips.addView(Ui.spacer(this, 6));
        }
        head.addView(chips);

        /* 版本筛选：只想知道某一版崩没崩，就点版本号；版本号从云端记录里现取 */
        java.util.LinkedHashSet<String> vers = new java.util.LinkedHashSet<String>();
        for (JSONObject o : (cloudAll == null ? new ArrayList<JSONObject>() : cloudAll)) {
            String v = o == null ? "" : o.optString("ver", "");
            if (v.length() > 0) vers.add(v);
        }
        if (vers.size() > 1) {
            LinearLayout vchips = Ui.row(this);
            vchips.setPadding(0, Ui.dp(this, 6), 0, 0);
            TextView allChip = pill(tr("全部版本", "全部版本", "All builds"),
                    filterVer.length() == 0 ? p.primary : p.textSub, false);
            allChip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    filterVer = "";
                    pageNo = 0;
                    drawCloud();
                }
            });
            vchips.addView(allChip);
            vchips.addView(Ui.spacer(this, 6));
            int shown = 0;
            for (final String v : vers) {
                if (shown++ >= 5) break;
                TextView c = pill(v, v.equals(filterVer) ? p.primary : p.textSub, false);
                c.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View vv) {
                        filterVer = v;
                        pageNo = 0;
                        drawCloud();
                    }
                });
                vchips.addView(c);
                vchips.addView(Ui.spacer(this, 6));
            }
            head.addView(vchips);
        }

        /* 分页：每页 20 条，筛完再看翻页 */
        if (pages > 1) {
            LinearLayout pager = Ui.row(this);
            pager.setGravity(Gravity.CENTER_VERTICAL);
            pager.setPadding(0, Ui.dp(this, 8), 0, 0);
            TextView prev = pill(tr("‹ 上一页", "‹ 上一頁", "‹ Prev"), p.textSub, false);
            prev.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (pageNo > 0) { pageNo--; drawCloud(); }
                }
            });
            TextView next = pill(tr("下一页 ›", "下一頁 ›", "Next ›"), p.textSub, false);
            next.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    pageNo++;
                    drawCloud();
                }
            });
            TextView num = Ui.tv(this, (pageNo + 1) + " / " + pages, 12, p.textSub);
            num.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 8), 0);
            pager.addView(prev);
            pager.addView(num);
            pager.addView(next);
            head.addView(pager);
        }

        TextView export = pill(tr("导出云端记录", "匯出雲端記錄", "Export cloud records"), p.primary, false);
        export.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { exportCloud(); }
        });
        LinearLayout tools = Ui.row(this);
        tools.setPadding(0, Ui.dp(this, 8), 0, 0);
        tools.addView(export);
        head.addView(tools);

        cloudBox.addView(head);
        cloudBox.addView(Ui.spacer(this, 8));
        for (java.util.Map.Entry<String, java.util.List<JSONObject>> e : groups.entrySet()) {
            java.util.List<JSONObject> g = e.getValue();
            cloudBox.addView(groupCard(g));
            cloudBox.addView(Ui.spacer(this, 8));
            /* 组里最新的那条默认展开，其余折叠起来 */
            cloudBox.addView(row(g.get(0)));
            if (g.size() > 1) {
                final LinearLayout rest = Ui.col(this);
                rest.setVisibility(View.GONE);
                for (int i = 1; i < g.size(); i++) {
                    rest.addView(row(g.get(i)));
                    rest.addView(Ui.spacer(this, 8));
                }
                final TextView toggle = pill(tr("展开这一组的另外 " + (g.size() - 1) + " 条",
                        "展開這一組的另外 " + (g.size() - 1) + " 條",
                        "Show the other " + (g.size() - 1) + " in this group"), p.primary, false);
                toggle.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        boolean open = rest.getVisibility() == View.VISIBLE;
                        rest.setVisibility(open ? View.GONE : View.VISIBLE);
                        toggle.setText(open
                                ? tr("展开这一组的另外 " + (rest.getChildCount() / 2) + " 条",
                                "展開這一組的另外 " + (rest.getChildCount() / 2) + " 條",
                                "Show the other " + (rest.getChildCount() / 2) + " in this group")
                                : tr("收起这一组", "收起這一組", "Collapse group"));
                    }
                });
                cloudBox.addView(toggle);
                cloudBox.addView(Ui.spacer(this, 6));
                cloudBox.addView(rest);
            }
            cloudBox.addView(Ui.spacer(this, 6));
        }
    }

    /** 一组问题的抬头：次数、几个人、设备、版本、异常。 */
    private View groupCard(java.util.List<JSONObject> g) {
        LinearLayout box = card();
        JSONObject first = g.get(0);
        java.util.LinkedHashSet<String> users = new java.util.LinkedHashSet<String>();
        for (JSONObject o : g) {
            String id = o.optString("id", "");
            if (id.length() > 0) users.add(id);
        }
        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView cnt = Ui.tv(this, tr(g.size() + " 次", g.size() + " 次", g.size() + "x"), 15, p.primary, true);
        head.addView(cnt);
        head.addView(Ui.hspacer(this, 8));
        TextView who = Ui.tv(this, tr(users.size() + " 人", users.size() + " 人", users.size() + " user(s)"),
                12, p.text, true);
        head.addView(who, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(Ui.tv(this, timeOf(first.optLong("at", 0L)), 10.5f, p.textSub));
        box.addView(head);
        TextView meta = Ui.tv(this, first.optString("dv", "") + " · " + first.optString("ver", "")
                        + "\n" + first.optString("msg", ""), 11, p.textSub);
        meta.setPadding(0, Ui.dp(this, 4), 0, 0);
        box.addView(meta);
        return box;
    }

    /** 把云端这批崩溃写成一份文本，落在软件的导出目录里，顺手弹出分享。 */
    private void exportAll() {
        List<JSONObject> list = lastCloud;
        if (list == null || list.isEmpty()) {
            Toast.makeText(this, tr("还没有可导出的记录", "還沒有可匯出的記錄", "Nothing to export yet"),
                    Toast.LENGTH_SHORT).show();
            return;
        }
        StringBuilder b = new StringBuilder();
        b.append("FurryGameHub 崩溃导出 · ").append(timeOf(System.currentTimeMillis())).append("\n");
        for (int i = 0; i < list.size(); i++) {
            JSONObject o = list.get(i);
            b.append("\n#").append(i + 1).append("\n");
            b.append("用户：").append(o.optString("n", "")).append("（").append(o.optString("id", "")).append("）\n");
            b.append("设备：").append(o.optString("dv", "")).append(" · ").append(o.optString("os", "")).append("\n");
            b.append("版本：").append(o.optString("ver", "")).append("\n");
            b.append("时间：").append(timeOf(o.optLong("at", 0L))).append("\n");
            b.append("线程：").append(o.optString("thr", "")).append("\n");
            b.append("异常：").append(o.optString("msg", "")).append("\n");
            b.append("屏幕：").append(o.optString("scr", "")).append("\n");
            String pg = o.optString("pg", "");
            if (pg.length() > 0) b.append("页面：").append(pg).append("\n");
            String path = o.optString("path", "");
            if (path.length() > 0) b.append("路径：").append(path).append("\n");
            String mem = o.optString("mem", "");
            if (mem.length() > 0) b.append("内存：").append(mem).append("\n");
            b.append(o.optString("st", "")).append("\n");
        }
        try {
            String stamp = new java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.US)
                    .format(new java.util.Date());
            /* 两份：一份留在外部导出目录给用户，一份放缓存里走 ExportProvider 分享 */
            java.io.File dir = new java.io.File(getExternalFilesDir(null), "exports");
            if (!dir.exists()) dir.mkdirs();
            java.io.File keep = new java.io.File(dir, "crash-" + stamp + ".txt");
            java.io.FileOutputStream fo = new java.io.FileOutputStream(keep);
            fo.write(b.toString().getBytes("UTF-8"));
            fo.flush();
            fo.close();
            java.io.File cacheDir = new java.io.File(getCacheDir(), "link-export");
            if (!cacheDir.exists()) cacheDir.mkdirs();
            java.io.File out = new java.io.File(cacheDir, keep.getName());
            java.io.FileOutputStream fo2 = new java.io.FileOutputStream(out);
            fo2.write(b.toString().getBytes("UTF-8"));
            fo2.flush();
            fo2.close();
            final java.io.File finalOut = out;
            Toast.makeText(this, tr("已导出到 ", "已匯出到 ", "Saved to ") + out.getName(),
                    Toast.LENGTH_LONG).show();
            TextView openIt = pill(tr("分享这份文件", "分享這份檔案", "Share this file"), p.primary, false);
            openIt.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    try {
                        android.net.Uri uri = com.clearblue.furrygamehub.data.ExportProvider
                                .uriFor(CrashLogsActivity.this, finalOut);
                        android.content.Intent it = new android.content.Intent(android.content.Intent.ACTION_SEND);
                        it.setType("text/plain");
                        it.putExtra(android.content.Intent.EXTRA_STREAM, uri);
                        it.setClipData(android.content.ClipData.newRawUri("crash", uri));
                        it.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        startActivity(android.content.Intent.createChooser(it,
                                tr("分享崩溃日志", "分享崩潰日誌", "Share crash log")));
                    } catch (Throwable t) {
                        Toast.makeText(CrashLogsActivity.this, String.valueOf(t.getMessage()),
                                Toast.LENGTH_SHORT).show();
                    }
                }
            });
            if (cloudBox != null) cloudBox.addView(openIt, 0);
        } catch (Throwable t) {
            Toast.makeText(this, tr("导出失败：", "匯出失敗：", "Export failed: ") + t.getMessage(),
                    Toast.LENGTH_LONG).show();
        }
    }

    private View row(final JSONObject o) {
        LinearLayout box = card();
        String id = o.optString("id", "");
        String name = o.optString("n", "");
        if (name.length() == 0) name = id;
        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView who = Ui.tv(this, name + (id.length() > 0 ? "（" + id + "）" : ""), 14, p.text, true);
        if (glass) GlassPages.legible(this, p, who);
        head.addView(who, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        String ti = o.optString("ti", "");
        if (ti.length() > 0) head.addView(TitleLook.chip(this, p, ti, TitleLook.unpack("")));
        box.addView(head);

        String dv = o.optString("dv", "");
        String os = o.optString("os", "");
        String ver = o.optString("ver", "");
        String scr = o.optString("scr", "");
        String mem = o.optString("mem", "");
        String pg = o.optString("pg", "");
        String path = o.optString("path", "");
        TextView meta = Ui.tv(this, dv + " · " + os + (scr.length() > 0 ? " · " + scr : "")
                        + (ver.length() > 0 ? "\n" + tr("版本 ", "版本 ", "build ") + ver : "")
                        + (mem.length() > 0 ? " · " + tr("剩余内存 ", "剩餘記憶體 ", "free RAM ") + mem : "")
                        + (pg.length() > 0 ? "\n" + tr("页面 ", "頁面 ", "page ") + pg : "")
                        + (path.length() > 0 ? "\n" + tr("路径 ", "路徑 ", "path ") + path : ""),
                10.5f, p.textSub);
        meta.setPadding(0, Ui.dp(this, 4), 0, 0);
        if (glass) GlassPages.legible(this, p, meta);
        box.addView(meta);

        TextView when = Ui.tv(this, timeOf(o.optLong("at", 0L)), 10.5f, p.textSub);
        when.setPadding(0, Ui.dp(this, 2), 0, 0);
        box.addView(when);

        TextView msg = Ui.tv(this, o.optString("msg", ""), 12, 0xFFD93B3B);
        msg.setPadding(0, Ui.dp(this, 6), 0, 0);
        msg.setTextIsSelectable(true);
        box.addView(msg);

        final TextView stack = Ui.tv(this, o.optString("st", ""), 9.5f, p.textSub);
        stack.setPadding(0, Ui.dp(this, 4), 0, 0);
        stack.setTextIsSelectable(true);
        stack.setVisibility(View.GONE);
        box.addView(stack);

        LinearLayout tool = Ui.row(this);
        tool.setGravity(Gravity.CENTER_VERTICAL);
        final TextView more = pill(tr("看堆栈", "看堆疊", "Stack"), p.primary, false);
        more.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean open = stack.getVisibility() == View.VISIBLE;
                stack.setVisibility(open ? View.GONE : View.VISIBLE);
                more.setText(open ? tr("看堆栈", "看堆疊", "Stack") : tr("收起", "收起", "Hide"));
            }
        });
        tool.addView(more);
        TextView copy = pill(tr("复制这条", "複製這條", "Copy"), p.textSub, false);
        copy.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    android.content.ClipboardManager cm = (android.content.ClipboardManager)
                            getSystemService(android.content.Context.CLIPBOARD_SERVICE);
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("fgh", o.toString()));
                    Toast.makeText(CrashLogsActivity.this, tr("已复制", "已複製", "Copied"),
                            Toast.LENGTH_SHORT).show();
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CrashLogsActivity"); }
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = Ui.dp(this, 8);
        tool.addView(copy, lp);
        tool.setPadding(0, Ui.dp(this, 8), 0, 0);
        box.addView(tool);
        return box;
    }

    private void renderLocal() {
        if (localBox == null) return;
        localBox.removeAllViews();
        List<java.io.File> files = new ArrayList<>(CrashLog.recent(this));
        if (files.isEmpty()) {
            LinearLayout box = card();
            box.addView(Ui.tv(this, tr("这台设备没有留下崩溃文件。", "這台裝置沒有留下崩潰檔案。",
                    "No crash files on this device."), 12.5f, p.textSub));
            localBox.addView(box);
            return;
        }
        int n = Math.min(files.size(), 20);
        for (int i = 0; i < n; i++) {
            final java.io.File f = files.get(i);
            LinearLayout box = card();
            box.addView(Ui.tv(this, f.getName(), 12.5f, p.text, true));
            String body = CrashLog.read(f);
            TextView tv = Ui.tv(this, body.length() > 4000 ? body.substring(0, 4000) : body,
                    9.5f, p.textSub);
            tv.setTextIsSelectable(true);
            tv.setPadding(0, Ui.dp(this, 4), 0, 0);
            box.addView(tv);
            localBox.addView(box);
            localBox.addView(Ui.spacer(this, 8));
        }
    }

    private String timeOf(long at) {
        if (at <= 0) return "";
        return new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new Date(at)) + " · " + agoOf(at);
    }

    /** 距今多久：几小时前 / 几天前，超过一天就只写天，免得数字太长。 */
    private String agoOf(long at) {
        long d = System.currentTimeMillis() - at;
        if (d < 60L * 1000L) return tr("刚刚", "剛剛", "just now");
        if (d < 3600L * 1000L) return (d / 60000L) + tr(" 分钟前", " 分鐘前", " min ago");
        if (d < 86400L * 1000L) return (d / 3600000L) + tr(" 小时前", " 小時前", " h ago");
        return (d / 86400000L) + tr(" 天前", " 天前", " d ago");
    }

    private LinearLayout card() {
        LinearLayout box = Ui.col(this);
        box.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
        if (glass) box.setBackground(GlassStyle.panel(this, 20));
        else box.setBackground(Ui.bg(this, p.surface, 18));
        return box;
    }

    private TextView pill(String text, int color, boolean bold) {
        TextView t = Ui.tv(this, text, 12.5f, color, bold);
        t.setGravity(Gravity.CENTER);
        t.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 8));
        t.setBackground(Ui.bg(this, 0x12000000, 18f));
        return t;
    }
}
