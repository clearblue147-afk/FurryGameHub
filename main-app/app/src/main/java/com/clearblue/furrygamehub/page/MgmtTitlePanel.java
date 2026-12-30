package com.clearblue.furrygamehub.page;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import com.clearblue.furrygamehub.core.Bg;
import com.clearblue.furrygamehub.data.CloudCard;
import com.clearblue.furrygamehub.data.TitleStore;
import org.json.JSONArray;
import com.clearblue.furrygamehub.data.Audit;
import com.clearblue.furrygamehub.data.ExportProvider;
import com.clearblue.furrygamehub.ui.TitleLook;
import com.clearblue.furrygamehub.ui.FlowLayout;
import com.clearblue.furrygamehub.ui.GlassPages;
import com.clearblue.furrygamehub.ui.Sheet;
import com.clearblue.furrygamehub.ui.Spin;
import com.clearblue.furrygamehub.ui.Ui;

/** 管理层「已发出的称号」与「称号体检」：谁被发了什么、对不对得上云端，可就地撤销。 */
final class MgmtTitlePanel {

    private final MgmtActivity a;

    MgmtTitlePanel(MgmtActivity a) {
        this.a = a;
    }

    /** CSV 字段转义（与 Activity 那份同口径）。 */
    private static String q(String v) {
        if (v == null) return "";
        return "\"" + v.replace("\"", "\"\"").replace("\n", " ") + "\"";
    }

    void buildTable() {
        JSONObject all = TitleStore.all(a);
        java.util.Iterator<String> it = all.keys();
        java.util.List<String> ids = new java.util.ArrayList<String>();
        while (it.hasNext()) ids.add(it.next());
        if (ids.isEmpty()) return;

        View mark = new View(a);
        a.anchor("table", mark);
        a.col.addView(mark);
        LinearLayout box = a.card();
        box.addView(a.sectionTitle(a.tr("已发出的称号", "已發出的稱號", "Titles granted")));
        /* 限时的排前面、快到期的更靠前，永久的最后；同一档里按 ID 排 */
        /* 每条都现读一次本机存档，排序要比较 log n 轮，称号多了就是上千次 JSON 解析堆在主线程上。
           这里先一次性把到期的时刻取出来放进表，排序只查表。 */
        final java.util.HashMap<String, Long> expOf = new java.util.HashMap<String, Long>();
        for (int i = 0; i < ids.size(); i++) {
            String id = ids.get(i);
            long e = TitleStore.exp(a, id);
            if (e <= 0L) e = TitleStore.remoteExp(a, id);
            expOf.put(id, e);
        }
        java.util.Collections.sort(ids, new java.util.Comparator<String>() {
            @Override public int compare(String a, String b) {
                Long oa = expOf.get(a), ob = expOf.get(b);
                long ea = oa == null ? 0L : oa;
                long eb = ob == null ? 0L : ob;
                if (ea == 0L && eb != 0L) return 1;
                if (eb == 0L && ea != 0L) return -1;
                if (ea != eb) return ea < eb ? -1 : 1;
                return a.compareTo(b);
            }
        });
        /* 七天之内到期的一律先提醒一次，别等过期了才发现 */
        final long soonAt = System.currentTimeMillis() + 7L * 86400000L;
        java.util.List<String> soon = new java.util.ArrayList<String>();
        for (int i = 0; i < ids.size(); i++) {
            String id = ids.get(i);
            long e = TitleStore.exp(a, id);
            if (e <= 0L) e = TitleStore.remoteExp(a, id);
            if (e > 0L && e <= soonAt) soon.add(id + " · " + TitleStore.shown(a, id) + " · "
                    + com.clearblue.furrygamehub.data.When.stamp(e));
        }
        if (!soon.isEmpty()) {
            LinearLayout warn = Ui.col(a);
            warn.setPadding(0, Ui.dp(a, 4), 0, Ui.dp(a, 6));
            warn.addView(Ui.tv(a, a.tr(soon.size() + " 个称号将在 7 天内到期", soon.size() + " 個稱號將在 7 天內到期",
                    soon.size() + " titles expire within 7 days"), 12, 0xFFC8861A, true));
            for (int i = 0; i < soon.size(); i++) {
                warn.addView(Ui.tv(a, soon.get(i), 11, a.p.textSub));
            }
            box.addView(warn);
        }
        for (int i = 0; i < ids.size(); i++) {
            final String id = ids.get(i);
            if (i > 0) box.addView(a.divider());
            LinearLayout row = Ui.row(a);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, Ui.dp(a, 8), 0, Ui.dp(a, 8));
            LinearLayout left = Ui.col(a);
            LinearLayout tRow = Ui.row(a);
            tRow.setGravity(Gravity.CENTER_VERTICAL);
            String ti = TitleStore.shown(a, id);
            long exp = TitleStore.exp(a, id);
            if (exp <= 0L) exp = TitleStore.remoteExp(a, id);
            String subTxt = id + (exp > 0L ? " · " + a.tr("到期 ", "到期 ", "expires ")
                    + com.clearblue.furrygamehub.data.When.stamp(exp).substring(0, 10) : "");
            TextView sub = Ui.tv(a, subTxt, 11, a.p.textSub);
            sub.setPadding(0, Ui.dp(a, 2), 0, 0);
            if (a.glass) {
                GlassPages.legible(a, a.p, sub);
            }
            if (ti.length() > 0) {
                tRow.addView(TitleLook.chip(a, a.p, ti, TitleStore.shownStyle(a, id)));
            } else {
                tRow.addView(Ui.tv(a, a.tr("（没有称号）", "（沒有稱號）", "(no title)"), 11, a.p.textSub));
            }
            left.addView(tRow);
            left.addView(sub);
            row.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView del = a.pill(a.tr("撤销", "撤銷", "Revoke"), false);
            del.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    a.revokeTitle(id);
                }
            });
            TextView plus2 = a.pill("＋", false);
            plus2.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { a.titleSheet(id, true); }
            });
            LinearLayout.LayoutParams plp2 = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            plp2.leftMargin = Ui.dp(a, 6);
            row.addView(plus2, plp2);
            row.addView(del);
            box.addView(row);
        }
        a.col.addView(box);
        a.col.addView(Ui.spacer(a, 12));
    }

    /**
     * 称号一致性自检：把「云端称号主题」和「本机存的」逐个人对一遍。
     * 用户反复遇到「我这有、他那没有」「撤不掉」，根子就是三处副本各说各的，
     * 这里不猜，直接把不一致列出来，并给两种修法：以云端为准，或以本机重发。
     */
    void buildTitleCheck() {
        LinearLayout box = a.card();
        box.addView(a.sectionTitle(a.tr("称号一致性自检", "稱號一致性自檢", "Title consistency check")));
        box.addView(Ui.tv(a, a.tr("逐个账号读一次云端称号，跟本机这份比文字和配色。查到不一致会列出原因，可以按云端改本机，也可以把本机这条重发上去。",
                        "逐個帳號讀一次雲端稱號，跟本機這份比文字和配色。查到不一致會列出原因，可以按雲端改本機，也可以把本機這條重發上去。",
                        "Reads each account's cloud title and compares text and colours with a phone's copy. Mismatches can be fixed either way."),
                11, a.p.textSub));

        final LinearLayout out = Ui.col(a);
        out.setPadding(0, Ui.dp(a, 8), 0, 0);
        box.addView(out);
        final TextView go = a.pill(a.tr("开始检查", "開始檢查", "Run check"), true);
        LinearLayout r = Ui.row(a);
        r.setPadding(0, Ui.dp(a, 10), 0, 0);
        r.addView(go);
        box.addView(r);
        a.col.addView(box);
        a.col.addView(Ui.spacer(a, 12));

        final Runnable[] run = new Runnable[1];
        go.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                go.setEnabled(false);
                out.removeAllViews();
                LinearLayout st = Ui.row(a);
                st.setGravity(Gravity.CENTER_VERTICAL);
                final Spin sp = new Spin(a, Spin.colorOf(a, a.p), 2.2f);
                st.addView(sp, new LinearLayout.LayoutParams(Ui.dp(a, 16), Ui.dp(a, 16)));
                st.addView(Ui.hspacer(a, 8));
                final TextView msg = Ui.tv(a, a.tr("正在收集名单…", "正在收集名單…", "Collecting…"),
                        12, a.p.textSub);
                st.addView(msg);
                out.addView(st);
                final String[] doneMsg = new String[]{""};
                run[0] = new Runnable() {
                    @Override public void run() {
                        /* 名单：本机记着的称号 + 目录里带 ti 的人，最多查 12 个，免得把公共 broker 拖死 */
                        java.util.LinkedHashMap<String, String> ids = new java.util.LinkedHashMap<String, String>();
                        JSONObject mine = TitleStore.all(a);
                        java.util.Iterator<String> it = mine.keys();
                        while (it.hasNext()) {
                            String k = it.next();
                            if (ids.size() >= 12) break;
                            ids.put(k, "local");
                        }
                        JSONArray users = CloudCard.loadUserCache(a);
                        for (int i = 0; users != null && i < users.length() && ids.size() < 12; i++) {
                            JSONObject o = users.optJSONObject(i);
                            if (o == null) continue;
                            if (o.optInt("kl", 0) == 1 || o.optInt("tomb", 0) == 1) continue;
                            String id = o.optString("id", "");
                            if (id.length() == 0 || ids.containsKey(id)) continue;
                            if (o.optString("ti", "").length() > 0) ids.put(id, "idx");
                        }
                        final java.util.List<String> order = new java.util.ArrayList<String>(ids.keySet());
                        final int total = order.size();
                        if (total == 0) {
                            a.runOnUiThread(new Runnable() {
                                @Override public void run() {
                                    out.removeAllViews();
                                    out.addView(Ui.tv(a,
                                            a.tr("本机和目录里都没有称号记录，没得比。", "本機和目錄裡都沒有稱號記錄，沒得比。",
                                                    "No titles on a phone or in the directory, nothing to compare."),
                                            11.5f, a.p.textSub));
                                    go.setEnabled(true);
                                }
                            });
                            return;
                        }
                        final java.util.List<String[]> bad = new java.util.ArrayList<String[]>();
                        int okCount = 0;
                        for (int i = 0; i < total; i++) {
                            final String id = order.get(i);
                            final int at = i;
                            a.runOnUiThread(new Runnable() {
                                @Override public void run() {
                                    msg.setText(a.tr("正在读云端称号 " + (at + 1) + "/" + total + "…",
                                            "正在讀雲端稱號 " + (at + 1) + "/" + total + "…",
                                            "Reading cloud titles " + (at + 1) + "/" + total + "…"));
                                }
                            });
                            JSONObject cloud = null;
                            try { cloud = CloudCard.fetchTitle(a, id); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MgmtTitlePanel"); }
                            String ct = "", cs = "", reason = ""; String tlJson = "";
                            if (cloud != null) {
                                JSONArray tl = cloud.optJSONArray("tl");
                                if (tl != null && tl.length() == 0) {
                                    ct = "";
                                } else if (tl != null) {
                                    try { tlJson = tl.toString(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MgmtTitlePanel"); }
                                    int sel = cloud.optInt("sel", 0);
                                    if (sel < 0 || sel >= tl.length()) sel = 0;
                                    JSONObject e = tl.optJSONObject(sel);
                                    if (e != null) { ct = TitleStore.clean(e.optString("t", "")); cs = e.optString("s", ""); }
                                } else {
                                    ct = TitleStore.clean(cloud.optString("t", ""));
                                    cs = cloud.optString("s", "");
                                }
                            }
                            String lt = TitleStore.shown(a, id);
                            String ls = com.clearblue.furrygamehub.ui.TitleLook.pack(
                                    TitleStore.shownStyle(a, id));
                            if (cloud == null) {
                                if (lt.length() > 0) reason = a.tr("读不到云端这份（可能网络断了）", "讀不到雲端這份（可能網路斷了）", "Cloud copy unreadable (network?)");
                            } else if (ct.length() == 0 && lt.length() == 0) {
                                okCount++;
                                continue;
                            } else if (ct.length() == 0) {
                                reason = a.tr("本机有、云端是空的", "本機有、雲端是空的", "On a phone only");
                            } else if (lt.length() == 0) {
                                reason = a.tr("云端有、本机没有", "雲端有、本機沒有", "On the cloud only");
                            } else if (!ct.equals(lt)) {
                                reason = a.tr("文字不同：云端 " + ct + " / 本机 " + lt,
                                        "文字不同：雲端 " + ct + " / 本機 " + lt,
                                        "Text differs: cloud " + ct + " / local " + lt);
                            } else if (cs.length() > 0 && !cs.equals(ls)) {
                                reason = a.tr("文字一样、配色不同", "文字一樣、配色不同", "Same text, different colours");
                            } else {
                                okCount++;
                                continue;
                            }
                            bad.add(new String[]{id, ct, cs, lt, ls, reason, tlJson});
                        }
                        final int okFinal = okCount;
                        a.runOnUiThread(new Runnable() {
                            @Override public void run() {
                                out.removeAllViews();
                                TextView summary = Ui.tv(a,
                                        a.tr("一致 " + okFinal + " 个，不一致 " + bad.size() + " 个。",
                                                "一致 " + okFinal + " 個，不一致 " + bad.size() + " 個。",
                                                okFinal + " consistent, " + bad.size() + " mismatched."),
                                        12, a.p.text, true);
                                if (a.glass) GlassPages.legible(a, a.p, summary);
                                out.addView(summary);
                                if (bad.isEmpty()) {
                                    out.addView(Ui.tv(a,
                                            a.tr("三处副本是一致的，暂时没有要修的。", "三處副本是一致的，暫時沒有要修的。",
                                                    "All copies agree; nothing to fix right now."),
                                            11, a.p.textSub));
                                } else {
                                    /* 不一致的可以导出成 CSV，发给别人或留档 */
                                    TextView csvOut = a.pill(a.tr("导出不一致清单", "匯出不一致清單", "Export mismatches"), false);
                                    csvOut.setTextSize(11f);
                                    csvOut.setOnClickListener(new View.OnClickListener() {
                                        @Override public void onClick(View v) {
                                            try {
                                                StringBuilder sb = new StringBuilder();
                                                sb.append("id,reason,cloud,local,expiry\n");
                                                for (String[] b : bad) {
                                                    sb.append(q(b[0])).append(',').append(q(b[5])).append(',')
                                                            .append(q(b[1])).append(',').append(q(b[3])).append(',')
                                                            .append(q(TitleStore.exp(a, b[0]) > 0L
                                                                    ? com.clearblue.furrygamehub.data.When.stamp(
                                                                    TitleStore.exp(a, b[0])) : ""))
                                                            .append('\n');
                                                }
                                                java.io.File dir = new java.io.File(a.getCacheDir(), "link-export");
                                                if (!dir.exists()) dir.mkdirs();
                                                java.io.File f = new java.io.File(dir, "fgh-titlecheck-"
                                                        + new java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.US)
                                                        .format(new java.util.Date()) + ".csv");
                                                java.io.FileOutputStream fo = new java.io.FileOutputStream(f);
                                                fo.write(sb.toString().getBytes("UTF-8"));
                                                fo.flush();
                                                fo.close();
                                                android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_SEND);
                                                i.setType("text/csv");
                                                i.putExtra(android.content.Intent.EXTRA_STREAM,
                                                        ExportProvider.uriFor(a, f));
                                                i.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
                                                a.startActivity(android.content.Intent.createChooser(i,
                                                        a.tr("导出称号自检", "匯出稱號自檢", "Export title check")));
                                            } catch (Throwable t) {
                                                a.tip(a.tr("导出失败：缓存目录不可写", "匯出失敗：快取目錄不可寫",
                                                        "Export failed: cache is not writable"));
                                            }
                                        }
                                    });
                                    out.addView(csvOut);
                                }
                                for (int i = 0; i < bad.size(); i++) {
                                    final String[] b = bad.get(i);
                                    LinearLayout row = Ui.col(a);
                                    row.setPadding(0, Ui.dp(a, 9), 0, Ui.dp(a, 9));
                                    row.addView(Ui.tv(a, b[0], 12.5f, a.p.text, true));
                                    TextView why = Ui.tv(a, b[5], 11, 0xFFC8861A);
                                    why.setPadding(0, Ui.dp(a, 3), 0, Ui.dp(a, 6));
                                    row.addView(why);
                                    FlowLayout btns = new FlowLayout(a, Ui.dp(a, 8),
                                            Ui.dp(a, 8));
                                    TextView useCloud = a.pill(a.tr("按云端改本机", "按雲端改本機", "Use cloud copy"), false);
                                    useCloud.setTextSize(11f);
                                    useCloud.setOnClickListener(new View.OnClickListener() {
                                        @Override public void onClick(View v) {
                                            if (b[1].length() == 0 && b[6].length() == 0) {
                                                TitleStore.forget(a, b[0]);
                                            } else if (b[6].length() > 0) {
                                                /* 云端是整份列表：整份搬过来，别只搬现在显示那一条 */
                                                try {
                                                    JSONArray tl = new JSONArray(b[6]);
                                                    int sel = 0;
                                                    for (int k = 0; k < tl.length(); k++) {
                                                        JSONObject e = tl.optJSONObject(k);
                                                        if (e != null && TitleStore.clean(e.optString("t", "")).equals(b[1])) {
                                                            sel = k;
                                                            break;
                                                        }
                                                    }
                                                    TitleStore.setRemoteList(a, b[0], tl, sel);
                                                    TitleStore.mergeFromRemote(a, b[0], tl);
                                                    TitleStore.select(a, b[0], sel);
                                                } catch (Throwable ignored) {
                                                    int[] look = b[2].length() == 0
                                                            ? com.clearblue.furrygamehub.ui.TitleLook.defaults()
                                                            : com.clearblue.furrygamehub.ui.TitleLook.unpack(b[2]);
                                                    TitleStore.setRemote(a, b[0], b[1], look);
                                                    TitleStore.set(a, b[0], b[1]);
                                                    TitleStore.setStyle(a, b[0], look);
                                                }
                                            } else {
                                                int[] look = b[2].length() == 0 ? com.clearblue.furrygamehub.ui.TitleLook.defaults()
                                                        : com.clearblue.furrygamehub.ui.TitleLook.unpack(b[2]);
                                                TitleStore.setRemote(a, b[0], b[1], look);
                                                TitleStore.set(a, b[0], b[1]);
                                                TitleStore.setStyle(a, b[0], look);
                                            }
                                            Audit.note(a, Audit.GRANT, b[0],
                                                    a.tr("自检修复 · 按云端改本机 · ", "自檢修復 · 按雲端改本機 · ",
                                                            "Self-check fix · adopted cloud · ") + b[1]);
                                            a.tip(a.tr("已按云端对齐：" + b[0], "已按雲端對齊：" + b[0], "Aligned to cloud: " + b[0]));
                                        }
                                    });
                                    TextView useLocal = a.pill(a.tr("把本机重发上去", "把本機重發上去", "Republish local"), true);
                                    useLocal.setTextSize(11f);
                                    useLocal.setOnClickListener(new View.OnClickListener() {
                                        @Override public void onClick(View v) {
                                            if (b[3].length() == 0) {
                                                a.revokeTitle(b[0]);
                                                return;
                                            }
                                            final int[] look = b[4].length() == 0
                                                    ? com.clearblue.furrygamehub.ui.TitleLook.defaults()
                                                    : com.clearblue.furrygamehub.ui.TitleLook.unpack(b[4]);
                                            final String t = b[3];
                                            final String tid = b[0];
                                            CloudCard.publishTitle(a, tid, t, look, new CloudCard.Done() {
                                                @Override public void ok(String m) {
                                                    Audit.note(a, Audit.GRANT, tid,
                                                            a.tr("自检修复 · 按本机重发 · ", "自檢修復 · 按本機重發 · ",
                                                                    "Self-check fix · republished local · ") + t);
                                                    a.runOnUiThread(new Runnable() {
                                                        @Override public void run() {
                                                            a.tip(a.tr("已把本机这条重发：" + tid, "已把本機這條重發：" + tid,
                                                                    "Republished from a phone: " + tid));
                                                        }
                                                    });
                                                }
                                                @Override public void fail(final String m) {
                                                    a.runOnUiThread(new Runnable() {
                                                        @Override public void run() {
                                                            a.tip(a.tr("重发失败：" + m, "重發失敗：" + m, "Republish failed: " + m));
                                                        }
                                                    });
                                                }
                                            });
                                        }
                                    });
                                    btns.addView(useCloud);
                                    btns.addView(useLocal);
                                    row.addView(btns);
                                    out.addView(row);
                                    if (i != bad.size() - 1) out.addView(a.divider());
                                }
                                go.setEnabled(true);
                            }
                        });
                    }
                };
                Bg.run("mgmt", run[0]);
            }
        });
    }


    /** 等级与经验：只改一个账号的数值，别的设置一律不动。 */
}
