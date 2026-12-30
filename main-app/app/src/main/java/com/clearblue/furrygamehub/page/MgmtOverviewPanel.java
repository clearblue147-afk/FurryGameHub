package com.clearblue.furrygamehub.page;

import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import com.clearblue.furrygamehub.core.Bg;
import com.clearblue.furrygamehub.data.AppDb;
import com.clearblue.furrygamehub.data.CloudCard;
import com.clearblue.furrygamehub.data.Mgmt;
import android.view.Gravity;
import android.widget.Toast;
import com.clearblue.furrygamehub.core.AppLog;
import com.clearblue.furrygamehub.data.PhotoStore;
import com.clearblue.furrygamehub.data.Stats;
import com.clearblue.furrygamehub.ui.SpringStyle;
import com.clearblue.furrygamehub.ui.GlassPages;
import com.clearblue.furrygamehub.ui.Spin;
import com.clearblue.furrygamehub.ui.Ui;

/** 管理层「概况」：下载、安装、在线、注册人数与无法识别的旧条目数，只读本机库 + 云端目录。 */
final class MgmtOverviewPanel {

    private final MgmtActivity a;

    MgmtOverviewPanel(MgmtActivity a) {
        this.a = a;
    }

    /** CSV 里一个字段：逗号、引号、换行一律转义（与 Activity 那份同口径）。 */
    private static String q(String v) {
        if (v == null) return "";
        return "\"" + v.replace("\"", "\"\"").replace("\n", " ") + "\"";
    }

    void build() {
        View mark = new View(a);
        a.anchor("overview", mark);
        a.col.addView(mark);
        LinearLayout box = a.card();
        box.addView(a.sectionTitle(a.tr("概况", "概況", "Overview")));

        dlView = fixed("—");
        instView = fixed("—");
        onlineView = fixed("—");
        regView = fixed("—");
        photoView = fixed("—");
        revokedView = fixed("—");

        /* 四个关键数做成 2×2 数字格：一眼能扫完，不用一条条往下读长说明 */
        LinearLayout g1 = Ui.row(a);
        g1.addView(a.tile(a.tr("总下载", "總下載", "Downloads"), dlView), a.tileLp());
        g1.addView(Ui.hspacer(a, 8));
        g1.addView(a.tile(a.tr("总安装", "總安裝", "Installs"), instView), a.tileLp());
        box.addView(g1);
        LinearLayout g2 = Ui.row(a);
        g2.addView(a.tile(a.tr("当前在线", "當前在線", "Online now"), onlineView), a.tileLp());
        g2.addView(Ui.hspacer(a, 8));
        g2.addView(a.tile(a.tr("总用户（已注册）", "總使用者（已註冊）", "Registered"), regView), a.tileLp());
        box.addView(g2);
        LinearLayout g3 = Ui.row(a);
        g3.addView(a.tile(a.tr("开了精选图的用户", "開了精選圖的使用者", "With highlights"), photoView), a.tileLp());
        g3.addView(Ui.hspacer(a, 8));
        g3.addView(a.tile(a.tr("已注销（待清）", "已註銷（待清）", "Revoked (pending)"), revokedView), a.tileLp());
        box.addView(g3);

        TextView legend = Ui.tv(a, a.tr("下载 / 安装只算软件内检测更新那一路；在线看五分钟心跳；注册只算带注册标记的；精选图按各人目录里最新的发布算，"
                        + "老版本没上报的等下次发布会自动出现。",
                        "下載 / 安裝只算軟體內檢測更新那一路；線上看五分鐘心跳；註冊只算帶註冊標記的；精選圖按各人目錄裡最新的發布算，"
                                + "舊版本沒上報的等下次發布會自動出現。",
                        "Downloads/installs count in-app updates only. Online is a five-minute heartbeat. Registered counts entries with the flag. "
                                + "Highlights follow each person's latest publish; older builds appear after they publish again."),
                10.5f, a.p.textSub);
        legend.setPadding(0, Ui.dp(a, 8), 0, 0);
        legend.setLineSpacing(Ui.dp(a, 2), 1f);
        if (a.glass) GlassPages.legible(a, a.p, legend);
        box.addView(legend);

        unknownView = Ui.tv(a, "", 10.5f, a.p.textSub);
        unknownView.setPadding(0, Ui.dp(a, 6), 0, 0);
        if (a.glass) GlassPages.legible(a, a.p, unknownView);
        box.addView(unknownView);
        refreshCounts(CloudCard.loadUserCache(a));

        /* 在线明细：光看一个数字对不上时，这里能看到到底是谁、最后一次心跳是哪天几点 */
        box.addView(a.divider());
        TextView onTitle = Ui.tv(a, a.tr("在线的人（五分钟心跳）", "線上的人（五分鐘心跳）", "Online now (5-min heartbeat)"),
                12.5f, a.p.text, true);
        onTitle.setPadding(0, Ui.dp(a, 10), 0, Ui.dp(a, 4));
        if (a.glass) GlassPages.legible(a, a.p, onTitle);
        box.addView(onTitle);
        java.util.LinkedHashMap<String, Long> onTable = com.clearblue.furrygamehub.data.Online.table(a);
        long nowTs = System.currentTimeMillis();
        int onShown = 0;
        for (java.util.Map.Entry<String, Long> e : onTable.entrySet()) {
            long at = e.getValue() == null ? 0L : e.getValue();
            if (nowTs - at > 5L * 60 * 1000) continue;
            if (onShown >= 8) break;
            String oid = e.getKey();
            LinearLayout orow = Ui.row(a);
            orow.setGravity(Gravity.CENTER_VERTICAL);
            orow.setPadding(0, Ui.dp(a, 4), 0, Ui.dp(a, 4));
            orow.addView(com.clearblue.furrygamehub.data.Online.dot(a, true));
            orow.addView(Ui.hspacer(a, 8));
            String ti = com.clearblue.furrygamehub.data.TitleStore.remote(a, oid);
            TextView nm = Ui.tv(a, oid, 12, a.p.text);
            orow.addView(nm, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            if (ti.length() > 0) {
                orow.addView(com.clearblue.furrygamehub.ui.TitleLook.chip(a, a.p, ti,
                        com.clearblue.furrygamehub.data.TitleStore.remoteStyle(a, oid)));
                orow.addView(Ui.hspacer(a, 6));
            }
            long ago = Math.max(0L, (nowTs - at) / 1000L);
            String rel = ago < 60 ? a.tr("刚刚", "剛剛", "just now")
                    : (ago / 60) + a.tr(" 分钟前", " 分鐘前", " min ago");
            orow.addView(Ui.tv(a, rel + "　" + com.clearblue.furrygamehub.data.When.stamp(at), 10.5f, a.p.textSub));
            box.addView(orow);
            onShown++;
        }
        if (onShown == 0) {
            TextView none = Ui.tv(a, a.tr("此刻没有别人的心跳；如果你自己在线，点一下上面「刷新」再看。",
                            "此刻沒有別人的心跳；如果你自己也在線，點一下上面「重新整理」再看。",
                            "No one else is heartbeating right now; if you are online, tap Refresh above."),
                    10.5f, a.p.textSub);
            none.setPadding(0, Ui.dp(a, 4), 0, Ui.dp(a, 4));
            box.addView(none);
        }

        String ver = "";
        try {
            ver = a.getPackageManager().getPackageInfo(a.getPackageName(), 0).versionName;
            ver += "（" + a.getPackageManager().getPackageInfo(a.getPackageName(), 0).versionCode + "）";
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MgmtOverviewPanel"); }
        TextView self = Ui.tv(a, a.tr("这台设备上装着 ", "這台裝置上裝著 ", "This device runs ")
                + ver, 11, a.p.textSub);
        self.setPadding(0, Ui.dp(a, 10), 0, 0);
        if (a.glass) GlassPages.legible(a, a.p, self);
        box.addView(self);

        LinearLayout noteRow = Ui.row(a);
        noteRow.setGravity(Gravity.CENTER_VERTICAL);
        noteRow.setPadding(0, Ui.dp(a, 10), 0, 0);
        noteSpin = new Spin(a, Spin.colorOf(a, a.p), 2.2f);
        noteRow.addView(noteSpin, new LinearLayout.LayoutParams(Ui.dp(a, 14), Ui.dp(a, 14)));
        noteView = Ui.tv(a, a.tr("正在汇总云端记录…", "正在彙整雲端記錄…", "Collecting cloud records…"),
                11, a.p.textSub);
        noteView.setPadding(Ui.dp(a, 8), 0, 0, 0);
        noteView.setLineSpacing(Ui.dp(a, 3), 1f);
        if (a.glass) GlassPages.legible(a, a.p, noteView);
        noteRow.addView(noteView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        box.addView(noteRow);

        /* 统计明细导出：每个账号下了几次、装了几次、最近一次什么时候，离线留档用 */
        TextView csvBtn = a.pill(a.tr("导出统计明细 CSV", "匯出統計明細 CSV", "Export stats CSV"), false);
        LinearLayout csvRow = Ui.row(a);
        csvRow.setGravity(Gravity.CENTER_VERTICAL);
        csvRow.setPadding(0, Ui.dp(a, 8), 0, 0);
        csvRow.addView(csvBtn);
        csvBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    JSONObject all = com.clearblue.furrygamehub.data.Stats.localAll(a);
                    Bg.run("mgmt", new Runnable() {
                        @Override public void run() {
                            String msg;
                            try {
                                java.io.File dir = new java.io.File(com.clearblue.furrygamehub.core.Storage.root(a), "导出");
                                if (!dir.exists()) dir.mkdirs();
                                String stamp = new java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.US)
                                        .format(new java.util.Date());
                                java.io.File out = new java.io.File(dir, "FGH-统计明细-" + stamp + ".csv");
                                java.io.OutputStreamWriter w = new java.io.OutputStreamWriter(
                                        new java.io.FileOutputStream(out, false), "UTF-8");
                                w.write("id,dlc,inst,dev,at\n");
                                java.util.Iterator<String> it = all.keys();
                                int n = 0;
                                while (it.hasNext()) {
                                    String id = it.next();
                                    JSONObject one = all.optJSONObject(id);
                                    if (one == null) continue;
                                    w.write(q(id) + "," + one.optInt("dlc", 0) + ","
                                            + one.optInt("inst", 0) + "," + q(one.optString("dev", ""))
                                            + "," + one.optLong("at", 0L) + "\n");
                                    n++;
                                }
                                w.close();
                                msg = a.tr("已导出 " + n + " 条到 ", "已匯出 " + n + " 條到 ", "Exported " + n + " rows to ")
                                        + out.getAbsolutePath();
                            } catch (Throwable t) {
                                msg = a.tr("导出失败：", "匯出失敗：", "Export failed: ") + t.getMessage();
                            }
                            final String m = msg;
                            a.runOnUiThread(new Runnable() {
                                @Override public void run() {
                                    Toast.makeText(a, m, Toast.LENGTH_LONG).show();
                                }
                            });
                        }
                    });
                } catch (Throwable t) {
                    Toast.makeText(a, a.tr("导出失败", "匯出失敗", "Export failed"),
                            Toast.LENGTH_SHORT).show();
                }
            }
        });
        box.addView(csvRow);

        box.addView(a.divider());
        box.addView(wmRow());
        a.col.addView(box);
        a.col.addView(Ui.spacer(a, 12));
        /* 统计那一轮再晚一点：进来先把页面交出去，别一开始就三件事一起抢 */
        new android.os.Handler(a.getMainLooper()).postDelayed(new Runnable() {
            @Override public void run() {
                try { if (!a.isFinishing()) loadStats(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MgmtOverviewPanel"); }
            }
        }, 1500L);
    }

    /** 管理层统一开关精选图水印：发一条保留消息，所有人打开软件都会读到。 */
    View wmRow() {
        LinearLayout r = Ui.row(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(Ui.dp(a, 8), Ui.dp(a, 10), Ui.dp(a, 8), Ui.dp(a, 2));
        if (!a.glass) {
            int tint = SpringStyle.on(a) ? 0x1FC08A2E : (a.p.dark ? 0x22FFFFFF : 0x1416B98C);
            r.setBackground(Ui.pressTint(a, 12f, tint));
        }
        LinearLayout txt = Ui.col(a);
        txt.addView(Ui.tv(a, a.tr("精选图统一水印", "精選圖統一浮水印", "Enforce highlight watermark"),
                13.5f, a.p.text, true));
        TextView sub = Ui.tv(a, a.tr("打开后所有人都按双角水印处理，个人设置改不了",
                        "打開後所有人都按雙角浮水印處理，個人設定改不了",
                        "When on, everyone uses the two-corner watermark and cannot change it"),
                10.5f, a.p.textSub);
        sub.setPadding(0, Ui.dp(a, 2), 0, 0);
        txt.addView(sub);
        r.addView(txt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        boolean on = PhotoStore.forced(a);
        final TextView state = Ui.tv(a, on ? a.tr("已开启", "已開啟", "On") : a.tr("已关闭", "已關閉", "Off"),
                11.5f, on ? a.p.primary : a.p.textSub, true);
        state.setPadding(Ui.dp(a, 8), Ui.dp(a, 4), 0, Ui.dp(a, 4));
        r.addView(state);
        r.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                final boolean next = !PhotoStore.forced(a);
                PhotoStore.setForced(a, next);
                a.setSpinText(state, next ? a.tr("已开启", "已開啟", "On") : a.tr("已关闭", "已關閉", "Off"));
                state.setTextColor(next ? a.p.primary : a.p.textSub);
                CloudCard.publishWm(a, next, new CloudCard.Done() {
                    @Override public void ok(String msg) {
                        final String line = a.tr("已下发到云端", "已下發到雲端", "Pushed to cloud");
                        Bg.ui(new Runnable() { @Override public void run() {
                            Toast.makeText(a, line, Toast.LENGTH_SHORT).show();
                        } });
                    }
                    @Override public void fail(String msg) {
                        final String line = a.tr("云端没连上，本机先生效，下次再发",
                                "雲端沒連上，本機先生效，下次再發",
                                "Cloud unreachable: applied locally, will retry");
                        Bg.ui(new Runnable() { @Override public void run() {
                            Toast.makeText(a, line, Toast.LENGTH_LONG).show();
                        } });
                    }
                });
            }
        });
        Ui.glassPress(a, r);
        return r;
    }

    private TextView dlView;
    private TextView instView;
    private TextView noteView;
    private Spin noteSpin;

    private TextView fixed(String v) {
        TextView t = Ui.tv(a, v, 20, a.p.primary, true);
        if (a.glass) GlassPages.legible(a, a.p, t);
        return t;
    }

    /** 本机先算一遍，云端那些条目拿到再合并刷新。 */
    void loadStats() {
        /* 打开管理层就先对一次账：云端被清了会把本地那份补上去，云端更新就拉下来 */
        Stats.restore(a);
        /* 只在过期时才整轮对账：以前每次打开管理层都跑一遍完整对账（又一轮八台服务器），
           跟用户目录那轮叠在一起，后台线程把 CPU 抢光，主线程连滑动都排不进去 */
        Stats.syncCloudIfDue(a);
        JSONObject local = Stats.localAll(a);
        applyStats(local, false);
        Bg.run("mgmt", new Runnable() {
            @Override public void run() {
                final JSONArray cloud = CloudCard.fetchAllStats(a);
                a.runOnUiThread(new Runnable() {
                    @Override public void run() {
                        JSONObject merged = Stats.localAll(a);
                        try {
                            for (int i = 0; i < cloud.length(); i++) {
                                JSONObject o = cloud.optJSONObject(i);
                                if (o == null) continue;
                                String id = o.optString("id", "");
                                if (id.length() == 0) continue;
                                JSONObject one = merged.optJSONObject(id);
                                int instC = o.optInt("inst", 0);
                                int dlcC = o.optInt("dlc", o.optInt("dl", 0));
                                if (one == null) {
                                    one = new JSONObject();
                                    one.put("id", id);
                                    one.put("dlc", dlcC);
                                    one.put("inst", instC);
                                    merged.put(id, one);
                                } else {
                                    /* 两边取大的：本机下了三次、云端只记两次时不能少算 */
                                    one.put("dlc", Math.max(one.optInt("dlc", 0), dlcC));
                                    one.put("inst", Math.max(one.optInt("inst", 0), instC));
                                }
                            }
                        } catch (Throwable t) {
                            AppLog.add("mgmt-stats", String.valueOf(t));
                        }
                        applyStats(merged, cloud.length() > 0);
                    }
                });
            }
        });
    }

    void applyStats(JSONObject all, boolean cloudOk) {
        long downloads = 0;
        long installs = 0;
        java.util.HashSet<String> devs = new java.util.HashSet<>();
        java.util.Iterator<String> it = all.keys();
        while (it.hasNext()) {
            JSONObject o = all.optJSONObject(it.next());
            if (o == null) continue;
            String dv = o.optString("dev", "");
            if (dv.length() > 0) devs.add(dv);
            downloads += Math.max(0, o.optInt("dlc", o.optInt("dl", 0)));
            installs += Math.max(0, o.optInt("inst", 0));
        }
        if (dlView != null) dlView.setText(String.valueOf(downloads));
        if (instView != null) instView.setText(String.valueOf(installs));
        if (noteSpin != null) noteSpin.setVisibility(View.GONE);
        if (noteView != null) {
            noteView.setText((cloudOk
                    ? a.tr("已合并云端记录 · ", "已合併雲端記錄 · ", "Cloud records merged · ")
                    : a.tr("这次只算到本机记录（云端没连上）· ", "這次只算到本機記錄（雲端沒連上）· ",
                    "Local records only a time (cloud unreachable) · "))
                    + a.tr("本机：下载 ", "本機：下載 ", "a device: downloads ")
                    + Stats.downloads(a)
                    + a.tr(" · 安装 ", " · 安裝 ", " · installs ") + Stats.installed(a)
                    + a.tr(" 次。只统计软件内检测更新的下载与安装，应用库里的下载不算。",
                    " 次。只統計軟體內檢測更新的下載與安裝，應用庫裡的下載不算。",
                    " installs. Only in-app updater downloads and installs count; library downloads do not.")
                    + (devs.isEmpty() ? "" : a.tr(" · 上去过云的设备 " + devs.size() + " 台",
                    " · 上去過雲的裝置 " + devs.size() + " 台",
                    " · " + devs.size() + " devices reported to the cloud")));
        }
    }

    /** 目录里还算「活人」的条数：注销掉的不计。 */
    int aliveCount(JSONArray users) {
        int n = 0;
        for (int i = 0; users != null && i < users.length(); i++) {
            JSONObject o = users.optJSONObject(i);
            if (o == null) continue;
            if (o.optInt("kl", 0) == 1 || o.optInt("tomb", 0) == 1) continue;
            n++;
        }
        return n;
    }

    private TextView onlineView;
    private TextView regView;
    private TextView unknownView;
    private TextView photoView;
    /** 已注销：账本里还留着、等管理层手动清的那些号。 */
    private TextView revokedView;

    /** 在线 / 已注册 / 无标记三个数都从同一份目录算，刷新列表后要跟着重算，别让概况停在旧数上。 */
    void refreshCounts(JSONArray users) {
        int reg = 0, unknown = 0;
        /* 在线不再按「20 分钟内有上传」估，而是看五分钟心跳表 */
        int online = com.clearblue.furrygamehub.data.Online.count(a);
        for (int i = 0; users != null && i < users.length(); i++) {
            JSONObject o = users.optJSONObject(i);
            if (o == null) continue;
            /* 已注销的号（kl/tomb）不算人：注销了就不该再占一个名额 */
            if (o.optInt("kl", 0) == 1 || o.optInt("tomb", 0) == 1) continue;
            int rg = o.optInt("rg", -1);
            if (rg == 1) reg++;
            else if (rg < 0) unknown++;
        }
        int withPhoto = 0;
        for (int i = 0; users != null && i < users.length(); i++) {
            JSONObject o = users.optJSONObject(i);
            if (o == null) continue;
            if (o.optInt("kl", 0) == 1 || o.optInt("tomb", 0) == 1) continue;
            /* 开没开看 ph，几张看 phn：只要开了就算一个人，哪怕一张还没传 */
            if (o.optInt("ph", 0) > 0 || o.optInt("phn", 0) > 0) withPhoto++;
        }
        int revoked = 0;
        for (int i = 0; users != null && i < users.length(); i++) {
            JSONObject o = users.optJSONObject(i);
            if (o == null) continue;
            if (o.optInt("kl", 0) == 1 || o.optInt("tomb", 0) == 1 || o.optInt("del", 0) == 1) revoked++;
        }
        if (revokedView != null) revokedView.setText(String.valueOf(revoked));
        if (photoView != null) photoView.setText(String.valueOf(withPhoto));
        if (onlineView != null) {
            /* 在线靠云端心跳：云端不通时这里不是「0 人在线」，而是「算不出来」，得说清 */
            onlineView.setText(com.clearblue.furrygamehub.data.Online.reachable()
                    ? String.valueOf(online)
                    : a.tr("—（云端没通）", "—（雲端沒通）", "— (cloud down)"));
        }
        if (regView != null) regView.setText(String.valueOf(reg));
        if (unknownView != null) {
            if (unknown > 0) {
                unknownView.setText(a.tr("另有 ", "另有 ", "") + unknown
                        + a.tr(" 位旧版本用户没有注册标记，未计入；他们下次上传后就带上了",
                        " 位舊版使用者沒有註冊標記，未計入；他們下次上傳後就帶上了",
                        " older entries without the flag are left out until they publish again"));
            } else {
                unknownView.setText("");
            }
        }
    }
}
