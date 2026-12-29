package com.clearblue.furrygamehub.page;

import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.clearblue.furrygamehub.data.Audit;
import com.clearblue.furrygamehub.data.ExportProvider;
import com.clearblue.furrygamehub.ui.FlowLayout;
import com.clearblue.furrygamehub.ui.GlassPages;
import com.clearblue.furrygamehub.ui.Sheet;
import com.clearblue.furrygamehub.ui.Ui;

/** 管理层「操作审计」：本机 300 条，按动作和时间筛。 */
final class MgmtAuditPanel {

    private final MgmtActivity a;

    MgmtAuditPanel(MgmtActivity a) {
        this.a = a;
    }

    void build() {
        View mark = new View(a);
        a.anchor("audit", mark);
        a.col.addView(mark);
        LinearLayout box = a.card();
        box.addView(a.sectionTitle(a.tr("操作审计", "操作審計", "Audit log")));
        box.addView(Ui.tv(a, a.tr("本机留最近 300 条，云端保留最近 80 条；每条都写清年月日时分、动作、对象。",
                        "本機留最近 300 條，雲端保留最近 80 條；每條都寫清年月日時分、動作、對象。",
                        "Last 300 on a phone, last 80 kept on the cloud; every entry has full date, action and target."),
                11, a.p.textSub));
        box.addView(Ui.spacer(a, 8));

        /* 按动作筛选：发称号 / 撤称号 / 注销 / 清账 / 自注销，各看各的 */
        final String[] auditFilter = new String[]{""};
        final Runnable[] paintRef = new Runnable[1];
        final Runnable[] chipsRef = new Runnable[1];
        final FlowLayout auditChips = new FlowLayout(a, Ui.dp(a, 8), Ui.dp(a, 8));
        final FlowLayout timeChips = new FlowLayout(a, Ui.dp(a, 8), Ui.dp(a, 8));
        final LinearLayout list = Ui.col(a);
        box.addView(auditChips);
        box.addView(timeChips);
        box.addView(list);
        final Runnable paintChips = new Runnable() {
            @Override public void run() {
                auditChips.removeAllViews();
                String[][] acts = {
                        {"", a.tr("全部", "全部", "All")},
                        {Audit.GRANT, a.tr("发称号", "發稱號", "Grant")},
                        {Audit.REVOKE, a.tr("撤称号", "撤稱號", "Revoke")},
                        {Audit.KILL, a.tr("注销", "註銷", "Account revoke")},
                        {Audit.PURGE, a.tr("清账", "清賬", "Purge")},
                        {Audit.SELF_WIPE, a.tr("自注销", "自註銷", "Self-removal")}
                };
                for (final String[] act : acts) {
                    TextView c = a.pill(act[1], act[0].equals(auditFilter[0]));
                    c.setTextSize(11f);
                    c.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            auditFilter[0] = act[0];
                            if (chipsRef[0] != null) chipsRef[0].run();
                            if (paintRef[0] != null) paintRef[0].run();
                        }
                    });
                    auditChips.addView(c);
                }
            }
        };
        /* 按时间筛：全部 / 今天 / 近 7 天 / 近 30 天。和上面的动作筛选叠加生效。 */
        final int[] timeFilter = new int[]{0};
        final Runnable[] timeRef = new Runnable[1];
        final Runnable paintTime = new Runnable() {
            @Override public void run() {
                timeChips.removeAllViews();
                String[] labels = {a.tr("全部时间", "全部時間", "Any time"),
                        a.tr("今天", "今天", "Today"),
                        a.tr("近 7 天", "近 7 天", "Last 7 days"),
                        a.tr("近 30 天", "近 30 天", "Last 30 days")};
                for (int i = 0; i < labels.length; i++) {
                    final int mode = i;
                    TextView c = a.pill(labels[i], mode == timeFilter[0]);
                    c.setTextSize(11f);
                    c.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            timeFilter[0] = mode;
                            if (timeRef[0] != null) timeRef[0].run();
                            if (paintRef[0] != null) paintRef[0].run();
                        }
                    });
                    timeChips.addView(c);
                }
            }
        };
        final Runnable paint = new Runnable() {
            @Override public void run() {
                list.removeAllViews();
                org.json.JSONArray all = Audit.recent(a, 200);
                long since = a.auditSince(timeFilter[0]);
                org.json.JSONArray pick = new org.json.JSONArray();
                for (int i = 0; i < all.length() && pick.length() < 14; i++) {
                    org.json.JSONObject o = all.optJSONObject(i);
                    if (o == null) continue;
                    if (auditFilter[0].length() > 0 && !auditFilter[0].equals(o.optString("act", ""))) continue;
                    if (since > 0 && o.optLong("at", 0) < since) continue;
                    pick.put(o);
                }
                if (pick.length() == 0) {
                    list.addView(Ui.tv(a, timeFilter[0] > 0 && auditFilter[0].length() == 0
                                    ? a.tr("这段时间没有记录，放宽到「全部时间」再看。",
                                    "這段時間沒有記錄，放寬到「全部時間」再看。",
                                    "Nothing in a period; switch back to any time.")
                                    : auditFilter[0].length() == 0
                                    ? a.tr("还没有记录。发一次称号或注销一个账号就会出现在这里。",
                                    "還沒有記錄。發一次稱號或註銷一個帳號就會出現在這裡。",
                                    "Nothing yet. Grant a title or revoke an account and it shows up here.")
                                    : a.tr("这个动作还没有记录。", "這個動作還沒有記錄。", "No entries for a action yet."),
                            11.5f, a.p.textSub));
                    return;
                }
                for (int i = 0; i < pick.length(); i++) {
                    org.json.JSONObject o = pick.optJSONObject(i);
                    if (o == null) continue;
                    LinearLayout row = Ui.col(a);
                    row.setPadding(0, Ui.dp(a, 7), 0, Ui.dp(a, 7));
                    TextView head = Ui.tv(a,
                            com.clearblue.furrygamehub.data.When.stamp(o.optLong("at", 0)) + "　"
                                    + Audit.name(a, o.optString("act", ""))
                                    + "　" + o.optString("id", ""),
                            12, a.p.text, true);
                    if (a.glass) GlassPages.legible(a, a.p, head);
                    row.addView(head);
                    String d = o.optString("d", "");
                    if (d.length() > 0) {
                        TextView sub = Ui.tv(a, d, 11, a.p.textSub);
                        sub.setPadding(0, Ui.dp(a, 2), 0, 0);
                        if (a.glass) GlassPages.legible(a, a.p, sub);
                        row.addView(sub);
                    }
                    list.addView(row);
                    if (i != pick.length() - 1) list.addView(a.divider());
                }
            }
        };
        paintRef[0] = paint;
        chipsRef[0] = paintChips;
        timeRef[0] = paintTime;
        paintChips.run();
        paintTime.run();
        paint.run();

        FlowLayout btns = new FlowLayout(a, Ui.dp(a, 8), Ui.dp(a, 8));
        btns.setPadding(0, Ui.dp(a, 10), 0, 0);
        TextView csv = a.pill(a.tr("导出 CSV", "匯出 CSV", "Export CSV"), false);
        csv.setTextSize(11.5f);
        csv.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    java.io.File dir = new java.io.File(a.getCacheDir(), "link-export");
                    if (!dir.exists()) dir.mkdirs();
                    String name = "fgh-audit-" + new java.text.SimpleDateFormat("yyyyMMdd-HHmm",
                            java.util.Locale.US).format(new java.util.Date()) + ".csv";
                    java.io.File f = new java.io.File(dir, name);
                    java.io.FileOutputStream fo = new java.io.FileOutputStream(f);
                    fo.write(Audit.csv(a).getBytes("UTF-8"));
                    fo.flush();
                    fo.close();
                    android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_SEND);
                    i.setType("text/csv");
                    i.putExtra(android.content.Intent.EXTRA_STREAM,
                            ExportProvider.uriFor(a, f));
                    i.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    a.startActivity(android.content.Intent.createChooser(i,
                            a.tr("导出审计记录", "匯出審計記錄", "Export audit log")));
                } catch (Throwable t) {
                    a.tip(a.tr("导出失败：缓存目录不可写", "匯出失敗：快取目錄不可寫", "Export failed: cache is not writable"));
                }
            }
        });
        TextView clear = a.pill(a.tr("清空本机记录", "清空本機記錄", "Clear on a phone"), false);
        clear.setTextSize(11.5f);
        clear.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                LinearLayout body = Sheet.body(a, a.p);
                body.addView(Sheet.title(a, a.p,
                        a.tr("清空本机审计记录？", "清空本機審計記錄？", "Clear the local audit log?")));
                body.addView(Sheet.note(a, a.p,
                        a.tr("只清这台手机上的记录，云端那份保留消息不动；清掉之后无法恢复。",
                                "只清這台手機上的記錄，雲端那份保留訊息不動；清掉之後無法恢復。",
                                "Only clears a phone's copy; the cloud message stays. This cannot be undone.")));
                FlowLayout r = new FlowLayout(a, Ui.dp(a, 8), Ui.dp(a, 8));
                TextView yes = a.pill(a.tr("确认清空", "確認清空", "Clear"), false);
                yes.setTextColor(0xFFFF4D4F);
                yes.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        Audit.clear(a);
                        Sheet.dismissTop(a);
                        paint.run();
                        a.tip(a.tr("本机审计记录已清空", "本機審計記錄已清空", "Local audit log cleared"));
                    }
                });
                TextView no = a.pill(a.tr("取消", "取消", "Cancel"), true);
                no.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { Sheet.dismissTop(a); }
                });
                r.addView(yes);
                r.addView(no);
                body.addView(r);
                Sheet.show(a, a.p, body);
            }
        });
        btns.addView(csv);
        btns.addView(clear);
        box.addView(btns);
        /* 卡片本身要挂进本块容器：原来只往 card 里塞内容、没把 card 交给 col，
           整块就是一片空白（用户看到「点开闪一下就没了」）。 */
        a.col.addView(box);
        a.col.addView(Ui.spacer(a, 12));
    }

    /**
     * 更新这一块：更新锁、最低版本、邀请名单、手动查一次最新版本。
     * 以前这几颗按钮混在「公告」底下，找起来像在公告里翻更新，所以单独拎成一块。
     */
}
