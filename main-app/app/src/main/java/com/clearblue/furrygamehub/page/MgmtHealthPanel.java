package com.clearblue.furrygamehub.page;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import com.clearblue.furrygamehub.core.Bg;
import com.clearblue.furrygamehub.data.CloudCard;
import com.clearblue.furrygamehub.ui.GlassPages;
import com.clearblue.furrygamehub.ui.Sheet;
import com.clearblue.furrygamehub.ui.Spin;
import com.clearblue.furrygamehub.ui.Ui;

/** 管理层「数据健康」：只读本机库的几组计数，全部在后台线程算完再回主线程贴。 */
final class MgmtHealthPanel {

    private final MgmtActivity a;

    MgmtHealthPanel(MgmtActivity a) {
        this.a = a;
    }

    void build() {
        View mark = new View(a);
        a.anchor("health", mark);
        a.col.addView(mark);
        LinearLayout box = a.card();
        box.addView(a.sectionTitle(a.tr("数据健康", "資料健康", "Data health")));
        box.addView(Ui.tv(a, a.tr("这几个数只读本机库，不联网；缺图标、缺简介、缺链接的条目多，说明库要补。",
                        "這幾個數只讀本機庫，不聯網；缺圖標、缺簡介、缺連結的條目多，說明庫要補。",
                        "These read the local library only, no network. High missing counts mean the library needs a pass."),
                11, a.p.textSub));
        box.addView(Ui.spacer(a, 8));

        final LinearLayout out = Ui.col(a);
        box.addView(out);
        final Spin healthSpin = new Spin(a, Spin.colorOf(a, a.p), 2.2f);
        LinearLayout hRow = Ui.row(a);
        hRow.setGravity(Gravity.CENTER_VERTICAL);
        hRow.addView(healthSpin, new LinearLayout.LayoutParams(Ui.dp(a, 16), Ui.dp(a, 16)));
        hRow.addView(Ui.hspacer(a, 8));
        hRow.addView(Ui.tv(a, a.tr("正在数…", "正在數…", "Counting…"), 12, a.p.textSub));
        out.addView(hRow);
        /* 同上：健康这张卡原来没挂进 col，整块永远是空的 */
        a.col.addView(box);
        a.col.addView(Ui.spacer(a, 12));
        /* ---- Gitee 数据通道：管理层所有上传口的第一站，通不通要在这里一眼看得出来 ---- */
        LinearLayout gbox = a.card();
        gbox.addView(a.sectionTitle(a.tr("Gitee 数据通道", "Gitee 資料通道", "Gitee data channel")));
        gbox.addView(Ui.tv(a, a.tr("管理层所有上传（公告、审计、封禁、清号、称号、等级、统计、报错）都先落这里，再走云端与 GitHub。",
                        "管理層所有上傳（公告、審計、封禁、清號、稱號、等級、統計、報錯）都先落這裡，再走雲端與 GitHub。",
                        "Every management upload lands here first, then goes to the cloud and GitHub."),
                11, a.p.textSub));
        final TextView gName = Ui.tv(a, "", 11.5f, a.p.text);
        gName.setPadding(0, Ui.dp(a, 6), 0, 0);
        if (a.glass) GlassPages.legible(a, a.p, gName);
        gbox.addView(gName);
        final TextView gState = Ui.tv(a, a.tr("正在检测…", "正在檢測…", "Checking…"), 11.5f, a.p.textSub);
        gState.setPadding(0, Ui.dp(a, 2), 0, Ui.dp(a, 6));
        if (a.glass) GlassPages.legible(a, a.p, gState);
        gbox.addView(gState);
        final TextView gBtn = a.pill(a.tr("重新检测", "重新檢測", "Check again"), false);
        gBtn.setTextSize(11.5f);
        gbox.addView(gBtn);
        a.col.addView(gbox);
        a.col.addView(Ui.spacer(a, 12));
        gName.setText(com.clearblue.furrygamehub.data.CloudCard.gtOwner(a) + "/"
                + com.clearblue.furrygamehub.data.CloudCard.gtRepo(a));
        final Runnable gCheck = new Runnable() {
            @Override public void run() {
                gBtn.setEnabled(false);
                gState.setTextColor(a.p.textSub);
                gState.setText(a.tr("正在连 gitee.com…", "正在連 gitee.com…", "Contacting gitee.com…"));
                Bg.run("mgmt", new Runnable() {
                    @Override public void run() {
                        final String err = com.clearblue.furrygamehub.data.CloudCard.gtCheck(a);
                        a.runOnUiThread(new Runnable() {
                            @Override public void run() {
                                gBtn.setEnabled(true);
                                if (err == null) {
                                    gState.setTextColor(a.p.primary);
                                    gState.setText(a.tr("通了 · 令牌可用，读写都走这条", "通了 · 令牌可用，讀寫都走這條",
                                            "OK · token works, reads and writes go through here"));
                                } else {
                                    gState.setTextColor(0xFFB8860B);
                                    gState.setText(err);
                                }
                            }
                        });
                    }
                });
            }
        };
        gBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { gCheck.run(); }
        });
        new android.os.Handler(a.getMainLooper()).postDelayed(new Runnable() {
            @Override public void run() { try { gCheck.run(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MgmtHealthPanel"); } }
        }, 900L);

        Bg.run("mgmt", new Runnable() {
            @Override public void run() {
                final java.util.List<long[]> v = com.clearblue.furrygamehub.data.AppDb.healthCounts(a);
                /* 下面这几份数据都在后台线程先读好：目录快照、本机称号、链接体检结果原来是在
                   UI 线程里现读现解析的，目录一大就是主线程几百毫秒起步，叠上数数据库那几条 COUNT 就是无响应。 */
                final JSONArray ucCache = com.clearblue.furrygamehub.data.CloudCard.loadUserCache(a);
                final java.util.List<String> myOwners;
                try {
                    myOwners = com.clearblue.furrygamehub.data.TitleStore.owners(a);
                } catch (Throwable t) {
                    a.runOnUiThread(new Runnable() {
                        @Override public void run() {
                            if (healthSpin != null) healthSpin.setVisibility(View.GONE);
                            out.removeAllViews();
                            out.addView(Ui.tv(a, a.tr("库还没准备好", "庫還沒準備好", "Library not ready"),
                                    12, a.p.textSub));
                        }
                    });
                    return;
                }
                final int[] linkStat = new int[3];
                try {
                    java.util.Map<String, com.clearblue.furrygamehub.data.LinkHealth.Result> res =
                            com.clearblue.furrygamehub.data.LinkHealth.results(a);
                    for (com.clearblue.furrygamehub.data.LinkHealth.Result r : res.values()) {
                        if (r == null) continue;
                        if (com.clearblue.furrygamehub.data.LinkHealth.OK.equals(r.status)) linkStat[0]++;
                        else if (com.clearblue.furrygamehub.data.LinkHealth.DEAD.equals(r.status)) linkStat[1]++;
                        else if (com.clearblue.furrygamehub.data.LinkHealth.SUSPECT.equals(r.status)) linkStat[2]++;
                    }
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MgmtHealthPanel"); }
                a.runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (healthSpin != null) healthSpin.setVisibility(View.GONE);
                        out.removeAllViews();
                        if (v.isEmpty()) {
                            out.addView(Ui.tv(a, a.tr("库还没准备好", "庫還沒準備好", "Library not ready"),
                                    12, a.p.textSub));
                            return;
                        }
                        long[] cnt = v.get(0);
                        long[] ic = v.get(1);
                        long[] noIcon = v.get(2);
                        long[] noDesc = v.get(3);
                        long[] noLink = v.get(4);
                        long[] noLinks = v.get(5);
                        long[] noTags = v.get(6);
                        long total = cnt[0];
                        out.addView(a.infoRow(a.tr("条目总数", "條目總數", "Entries"), String.valueOf(total)));
                        out.addView(a.infoRow(a.tr("图标数", "圖標數", "Icons"), String.valueOf(ic[0])));
                        out.addView(a.infoRow(a.tr("缺图标", "缺圖標", "Missing icons"), String.valueOf(noIcon[0])));
                        out.addView(a.infoRow(a.tr("缺简介", "缺簡介", "Missing description"), String.valueOf(noDesc[0])));
                        out.addView(a.infoRow(a.tr("缺主链接", "缺主連結", "Missing main link"), String.valueOf(noLink[0])));
                        out.addView(a.infoRow(a.tr("缺多平台链接", "缺多平台連結", "No platform links"), String.valueOf(noLinks[0])));
                        out.addView(a.infoRow(a.tr("无标签", "無標籤", "No tags"), String.valueOf(noTags[0])));
                        long dup = v.size() > 7 ? v.get(7)[0] : 0;
                        out.addView(a.infoRow(a.tr("重复条目（同包名多出）", "重複條目（同包名多出）", "Duplicates (same package)"),
                                String.valueOf(dup < 0 ? 0 : dup)));

                        /* 链接体检的结论：查过多少、失效多少、疑似被替换多少。
                           体检本身跑在 LinkHealthActivity，这里只读它的结果，不重复扫。 */
                        int okN = linkStat[0], deadN = linkStat[1], suspectN = linkStat[2];
                        out.addView(a.infoRow(a.tr("已查链接 · 可达", "已查連結 · 可達", "Checked · reachable"), String.valueOf(okN)));
                        out.addView(a.infoRow(a.tr("已查链接 · 失效", "已查連結 · 失效", "Checked · dead"), String.valueOf(deadN)));
                        out.addView(a.infoRow(a.tr("已查链接 · 疑似替换", "已查連結 · 疑似替換", "Checked · suspected swap"),
                                String.valueOf(suspectN)));
                        if (okN + deadN + suspectN == 0) {
                            out.addView(Ui.tv(a, a.tr("还没体检过任何链接：点下面的按钮去跑一遍，跑完这里就有数。",
                                            "還沒體檢過任何連結：點下面的按鈕去跑一遍，跑完這裡就有數。",
                                            "No link has been checked yet. Run a pass below and these numbers fill in."),
                                    10.5f, a.p.textSub));
                        }
                        TextView audit = a.pill(a.tr("去批量审计链接", "去批量審計連結", "Run a link audit"), false);
                        audit.setOnClickListener(new View.OnClickListener() {
                            @Override public void onClick(View v) {
                                try {
                                    a.startActivity(new android.content.Intent(a,
                                            com.clearblue.furrygamehub.link.LinkHealthActivity.class));
                                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MgmtHealthPanel"); }
                            }
                        });
                        LinearLayout auditRow = Ui.row(a);
                        auditRow.setPadding(0, Ui.dp(a, 8), 0, 0);
                        auditRow.addView(audit);
                        out.addView(auditRow);
                        if (total <= 0) return;
                        long bad = noIcon[0] + noDesc[0] + noLink[0];
                        String verdict;
                        if (bad == 0) verdict = a.tr("各项都齐，库是健康的。", "各項都齊，庫是健康的。",
                                "Everything is filled in; the library looks healthy.");
                        else verdict = a.tr("合计 ", "合計 ", "Total ") + bad + a.tr(" 条待补（约 ",
                                " 條待補（約 ", " entries to fill (about ")
                                + (bad * 100 / total) + a.tr("%）", "%）", "%)");
                        out.addView(a.infoRow(a.tr("结论", "結論", "Summary"), verdict));

                        /* 本机与目录对不上：一边有称号一边没有，多半是撤销没发出去或者目录没更新 */
                        JSONArray ucT = ucCache;
                        java.util.List<String> mine = myOwners;
                        java.util.List<String> onlyMine = new java.util.ArrayList<String>();
                        int onlyCloud = 0;
                        for (String id : mine) {
                            String cloud = "";
                            for (int k = 0; ucT != null && k < ucT.length(); k++) {
                                JSONObject uu = ucT.optJSONObject(k);
                                if (uu != null && id.equals(uu.optString("id", ""))) {
                                    cloud = uu.optString("ti", "");
                                    break;
                                }
                            }
                            if (cloud.length() == 0) onlyMine.add(id);
                        }
                        for (int k = 0; ucT != null && k < ucT.length(); k++) {
                            JSONObject uu = ucT.optJSONObject(k);
                            if (uu == null) continue;
                            String cid = uu.optString("id", "");
                            if (cid.length() == 0 || mine.contains(cid)) continue;
                            if (uu.optString("ti", "").length() > 0) onlyCloud++;
                        }
                        if (!onlyMine.isEmpty() || onlyCloud > 0) {
                            out.addView(a.infoRow(a.tr("称号本机有、目录没有", "稱號本機有、目錄沒有", "Title here, none in directory"),
                                    onlyMine.size() + a.tr(" 个", " 個", "")));
                            out.addView(a.infoRow(a.tr("目录有称号、本机没记录", "目錄有稱號、本機沒記錄", "Title in directory, none here"),
                                    onlyCloud + a.tr(" 个", " 個", "")));
                            out.addView(Ui.tv(a, a.tr("前者说明撤销可能没发出去，或者目录还没刷新；后者是别人刚发的，重启后一般会自己同步。",
                                            "前者說明撤銷可能沒發出去，或者目錄還沒刷新；後者是別人剛發的，重啟後一般會自己同步。",
                                            "The first group usually means a revoke never reached the cloud; the second is freshly granted and syncs by itself."),
                                    10.5f, a.p.textSub));
                        }

                        /* 目录里还挂着已经过期的称号：别的手机读目录就会看到一条过期称号 */
                        final java.util.List<String> dead = new java.util.ArrayList<String>();
                        JSONArray uc = ucCache;
                        long now = System.currentTimeMillis();
                        for (int i = 0; uc != null && i < uc.length(); i++) {
                            JSONObject u = uc.optJSONObject(i);
                            if (u == null) continue;
                            long tex = u.optLong("tex", 0L);
                            if (tex > 0L && tex <= now && u.optString("ti", "").length() > 0) {
                                dead.add(u.optString("id", ""));
                            }
                        }
                        if (!dead.isEmpty()) {
                            out.addView(a.infoRow(a.tr("目录里过期的称号", "目錄裡過期的稱號", "Expired titles in directory"),
                                    dead.size() + a.tr(" 个", " 個", "")));
                            TextView fix = a.pill(a.tr("清理这些过期称号", "清理這些過期稱號", "Clear expired titles"), false);
                            fix.setOnClickListener(new View.OnClickListener() {
                                @Override public void onClick(View v) {
                                    fix.setEnabled(false);
                                    fix.setText(a.tr("正在清理…", "正在清理…", "Clearing…"));
                                    Bg.run("mgmt", new Runnable() {
                                        @Override public void run() {
                                            int ok = 0, bad = 0;
                                            for (String id : dead) {
                                                final Object lock = new Object();
                                                final boolean[] good = new boolean[]{false};
                                                CloudCard.publishTitle(a, id, "", new CloudCard.Done() {
                                                    @Override public void ok(String m) { synchronized (lock) { good[0] = true; lock.notifyAll(); } }
                                                    @Override public void fail(String m) { synchronized (lock) { lock.notifyAll(); } }
                                                });
                                                synchronized (lock) {
                                                    try { lock.wait(10000L); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MgmtHealthPanel"); }
                                                }
                                                if (good[0]) ok++; else bad++;
                                            }
                                            final int okF = ok, badF = bad;
                                            a.runOnUiThread(new Runnable() {
                                                @Override public void run() {
                                                    Toast.makeText(a,
                                                            a.tr("已清 " + okF + " 个", "已清 " + okF + " 個", "Cleared " + okF)
                                                                    + (badF > 0 ? a.tr("，失败 " + badF, "，失敗 " + badF, ", failed " + badF) : ""),
                                                            Toast.LENGTH_LONG).show();
                                                    try { a.recreate(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MgmtHealthPanel"); }
                                                }
                                            });
                                        }
                                    });
                                }
                            });
                            out.addView(fix);
                        }
                    }
                });
            }
        });
    }

    private String dateOf(long at) {
        if (at <= 0) return "";
        return com.clearblue.furrygamehub.data.When.stamp(at);
    }

    /** CSV 里一个字段：逗号、引号、换行一律转义。 */
    private static String q(String v) {
        if (v == null) return "";
        return "\"" + v.replace("\"", "\"\"").replace("\n", " ") + "\"";
    }

}
