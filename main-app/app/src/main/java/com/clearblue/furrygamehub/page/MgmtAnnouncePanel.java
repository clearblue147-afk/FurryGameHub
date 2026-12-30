package com.clearblue.furrygamehub.page;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import com.clearblue.furrygamehub.core.Bg;
import com.clearblue.furrygamehub.data.CloudCard;
import com.clearblue.furrygamehub.ui.FlowLayout;
import com.clearblue.furrygamehub.ui.Sheet;
import com.clearblue.furrygamehub.ui.Spin;
import com.clearblue.furrygamehub.ui.Ui;

/**
 * 管理层「公告」：写一条推上云端，带推送范围与展示时间段，下面显示已读情况，另有本机常用模板。
 *
 * 从 MgmtActivity 整块搬出（904 行里属于公告的这部分），撰写草稿、范围选择、时间段都在面板字段上，
 * 页面重建不再把写了一半的公告清空。
 */
final class MgmtAnnouncePanel {

    private final MgmtActivity a;

    MgmtAnnouncePanel(MgmtActivity a) {
        this.a = a;
    }

    void build() {
        View mark = new View(a);
        a.anchor("announce", mark);
        a.col.addView(mark);
        LinearLayout box = a.card();
        box.addView(a.sectionTitle(a.tr("公告推送", "公告推送", "Push a notice")));
        box.addView(Ui.tv(a, a.tr("推上去会盖掉上一条；打开软件的人都会看到一页，关掉时自动回一条已读。",
                        "推上去會蓋掉上一條；開啟軟體的人都會看到一頁，關掉時自動回一條已讀。",
                        "Pushing replaces the previous notice. Everyone sees it on next launch; closing it reports a read."),
                11, a.p.textSub));
        box.addView(Ui.spacer(a, 8));
        final EditText title = a.input("", a.tr("标题，比如「今晚维护」", "標題，比如「今晚維護」", "Title, e.g. Maintenance tonight"));
        title.setSingleLine(true);
        box.addView(title, a.wrapLp());
        final EditText body = a.input("", a.tr("正文（可换行）", "內文（可換行）", "Body (line breaks allowed)"));
        body.setSingleLine(false);
        body.setMinLines(3);
        body.setGravity(Gravity.TOP | Gravity.START);
        body.setHorizontallyScrolling(false);
        body.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        box.addView(body, a.wrapLp());

        /* 模板：常推的就那几种，点一下先把架子填好，再改具体字 */
        FlowLayout tplRow = new FlowLayout(a, Ui.dp(a, 8), Ui.dp(a, 8));
        tplRow.setPadding(0, Ui.dp(a, 8), 0, 0);
        String[][] tpls = {
                {a.tr("维护通知", "維護通知", "Maintenance"), a.tr("今晚维护", "今晚維護", "Maintenance tonight"),
                        a.tr("今晚 23:00 起做一次短维护，预计 30 分钟。这段时间里名片、称号、云端同步可能连不上，等维护完再试就好。",
                                "今晚 23:00 起做一次短維護，預計 30 分鐘。這段時間裡名片、稱號、雲端同步可能連不上，等維護完再試就好。",
                                "Short maintenance from 23:00 tonight, about 30 minutes. Cards, titles and cloud sync may be unavailable; try again afterwards.")},
                {a.tr("活动预告", "活動預告", "Event"), a.tr("活动预告", "活動預告", "Event announcement"),
                        a.tr("这周末有活动，具体玩法、时间、奖励都会在活动页写清楚。想参加的话先把软件更新到最新版，老版本可能看不到活动入口。",
                                "這週末有活動，具體玩法、時間、獎勵都會在活動頁寫清楚。想參加的話先把軟體更新到最新版，老版本可能看不到活動入口。",
                                "Event a weekend. Details, schedule and rewards are on the event page. Update to the latest build first; older builds may not show the entry.")},
                {a.tr("强制更新", "強制更新", "Update"), a.tr("请更新到最新版", "請更新到最新版", "Please update"),
                        a.tr("这一版修了称号同步和注销相关的问题，建议所有人都更新。旧版本会出现称号不显示、撤不掉的情况。到「设置 → 检测更新」里更新就行。",
                                "這一版修了稱號同步和註銷相關的問題，建議所有人都更新。舊版本會出現稱號不顯示、撤不掉的情況。到「設定 → 檢測更新」裡更新就行。",
                                "This build fixes title sync and account deletion issues; everyone should update. Older builds may show missing or unremovable titles. Use Settings → Check for updates.")}
        };
        for (int i = 0; i < tpls.length; i++) {
            final String[] t = tpls[i];
            TextView chip = a.pill(t[0], false);
            chip.setTextSize(11f);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    title.setText(t[1]);
                    body.setText(t[2]);
                    a.tip(a.tr("已套用模板，按需要改字", "已套用模板，按需要改字", "Template applied; edit as needed"));
                }
            });
            tplRow.addView(chip);
        }

        /* 自己存的模板：常发的那几条不必每次重敲。点一下套用，长按删掉一条。 */
        final org.json.JSONArray saved = a.annTpls();
        for (int i = 0; i < saved.length(); i++) {
            final org.json.JSONObject o = saved.optJSONObject(i);
            if (o == null) continue;
            final int idx = i;
            final String t1 = o.optString("t", "");
            final String b1 = o.optString("b", "");
            TextView chip = a.pill((t1.length() == 0 ? a.tr("未命名", "未命名", "Untitled") : t1) + " ·",
                    false);
            chip.setTextSize(11f);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    title.setText(t1);
                    body.setText(b1);
                    a.tip(a.tr("已套用自己存的模板", "已套用自己存的模板", "Applied your saved template"));
                }
            });
            chip.setOnLongClickListener(new View.OnLongClickListener() {
                @Override public boolean onLongClick(View v) {
                    a.annTplDel(idx);
                    a.tip(a.tr("删掉了这条模板", "刪掉了這條模板", "Template deleted"));
                    return true;
                }
            });
            tplRow.addView(chip);
        }
        TextView saveTpl = a.pill(a.tr("＋ 存为模板", "＋ 存為模板", "+ Save as template"), false);
        saveTpl.setTextSize(11f);
        saveTpl.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String t = title.getText() == null ? "" : title.getText().toString().trim();
                String b = body.getText() == null ? "" : body.getText().toString().trim();
                if (t.length() == 0 && b.length() == 0) {
                    a.tip(a.tr("标题正文都空着，没东西可存", "標題內文都空著，沒東西可存",
                            "Nothing to save"));
                    return;
                }
                a.tip(a.annTplSave(t, b));
            }
        });
        tplRow.addView(saveTpl);
        box.addView(tplRow);

        /* 正文里常要写日期和版本号：给两个小按钮，省得手打错 */
        FlowLayout insRow = new FlowLayout(a, Ui.dp(a, 8), Ui.dp(a, 8));
        insRow.setPadding(0, Ui.dp(a, 6), 0, 0);
        TextView insDate = a.pill(a.tr("插入今天日期", "插入今天日期", "Insert today"), false);
        insDate.setTextSize(11f);
        insDate.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String d = com.clearblue.furrygamehub.data.When.stamp(System.currentTimeMillis());
                if (d.length() > 10) d = d.substring(0, 10);
                body.append(d);
                body.setSelection(body.length());
            }
        });
        TextView insVer = a.pill(a.tr("插入版本号", "插入版本號", "Insert build"), false);
        insVer.setTextSize(11f);
        insVer.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String vn = "";
                try {
                    vn = a.getPackageManager().getPackageInfo(a.getPackageName(), 0).versionName;
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MgmtAnnouncePanel"); }
                body.append(a.tr("（当前版本 ", "（目前版本 ", "(current build ") + vn
                        + a.tr("）", "）", ")"));
                body.setSelection(body.length());
            }
        });
        insRow.addView(insDate);
        insRow.addView(insVer);
        box.addView(insRow);

        /* 展示时间段与重复：可以只在某几天显示，也可以每天/每周再弹一次 */
        final long[] win = new long[]{0L, 0L};
        final String[] rep = new String[]{""};
        final TextView schedLine = Ui.tv(a, "", 11.5f, a.p.textSub);
        schedLine.setPadding(0, Ui.dp(a, 6), 0, 0);
        LinearLayout schedBtns = Ui.row(a);
        schedBtns.setGravity(android.view.Gravity.CENTER_VERTICAL);
        TextView windowBtn = a.pill(a.tr("展示时间段", "展示時間段", "Show window"), false);
        windowBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                windowSheet(win, new Runnable() {
                    @Override public void run() { schedLine.setText(schedText(win, rep)); }
                });
            }
        });
        schedBtns.addView(windowBtn);
        schedBtns.addView(Ui.hspacer(a, 8));
        TextView repBtn = a.pill(a.tr("重复", "重複", "Repeat"), false);
        repBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (rep[0].length() == 0) rep[0] = "d";
                else if ("d".equals(rep[0])) rep[0] = "w";
                else rep[0] = "";
                schedLine.setText(schedText(win, rep));
            }
        });
        schedBtns.addView(repBtn);
        box.addView(schedBtns);
        schedLine.setText(schedText(win, rep));
        box.addView(schedLine);

        /* 受众：全体 / 只给更新邀请名单 / 更新完成之后才展示 */
        final String[] aud = new String[]{"all"};
        final int[] after = new int[]{0};
        final int[] before = new int[]{0};
        final TextView audLine = Ui.tv(a, "", 11.5f, a.p.textSub);
        audLine.setPadding(0, Ui.dp(a, 6), 0, 0);
        LinearLayout audBtns = Ui.row(a);
        audBtns.setGravity(android.view.Gravity.CENTER_VERTICAL);
        TextView audBtn = a.pill(a.tr("推送范围", "推送範圍", "Audience"), false);
        audBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                /* 四档循环：全体 → 只给邀请名单 → 更新完之后 → 只给旧版本 → 全体 */
                if ("all".equals(aud[0]) && after[0] == 0 && before[0] == 0) {
                    aud[0] = "inv";
                } else if ("inv".equals(aud[0])) {
                    aud[0] = "all";
                    after[0] = targetCode();
                    before[0] = 0;
                } else if (after[0] > 0) {
                    aud[0] = "all";
                    after[0] = 0;
                    before[0] = Math.max(1, targetCode() - 1);
                } else {
                    aud[0] = "all";
                    after[0] = 0;
                    before[0] = 0;
                }
                audLine.setText(audText(aud, after, before));
            }
        });
        audBtns.addView(audBtn);
        box.addView(audBtns);
        audLine.setText(audText(aud, after, before));
        box.addView(audLine);

        LinearLayout pushRow = Ui.row(a);
        pushRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        pushRow.setPadding(0, Ui.dp(a, 8), 0, 0);
        final Spin pushSpin = new Spin(a, Spin.colorOf(a, a.p), 2.2f);
        pushSpin.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(a, 14), Ui.dp(a, 14)));
        pushSpin.setVisibility(View.GONE);
        pushRow.addView(pushSpin);
        final TextView state = Ui.tv(a, "", 11.5f, a.p.textSub);
        state.setPadding(Ui.dp(a, 8), 0, 0, 0);
        pushRow.addView(state, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        box.addView(pushRow);

        /* 六颗按钮横着排会在手机上挤出屏幕，改成会自己换行的容器 */
        com.clearblue.furrygamehub.ui.FlowLayout btns =
                new com.clearblue.furrygamehub.ui.FlowLayout(a, Ui.dp(a, 8), Ui.dp(a, 8));
        TextView send = a.pill(a.tr("推上去", "推上去", "Push"), true);
        send.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String t = title.getText() == null ? "" : title.getText().toString().trim();
                String b = body.getText() == null ? "" : body.getText().toString().trim();
                if (t.length() == 0 && b.length() == 0) {
                    Toast.makeText(a, a.tr("标题和正文都空着，没东西可推",
                            "標題和內文都空著，沒東西可推", "Nothing to push"), Toast.LENGTH_SHORT).show();
                    return;
                }
                a.setSpinText(state, a.tr("正在推…", "正在推…", "Pushing…"));
                com.clearblue.furrygamehub.data.Announce.publish(a, t, b,
                        win[0], win[1], rep[0], aud[0], after[0], before[0],
                        new com.clearblue.furrygamehub.data.CloudCard.Done() {
                    @Override public void ok(String m) {
                        a.runOnUiThread(new Runnable() {
                            @Override public void run() { a.setSpinText(state, m); loadReads(); }
                        });
                    }
                    @Override public void fail(String m) {
                        a.runOnUiThread(new Runnable() {
                            @Override public void run() { a.setSpinText(state, m); }
                        });
                    }
                });
            }
        });
        btns.addView(send);
        TextView sched = a.pill(a.tr("定时…", "定時…", "Schedule…"), false);
        sched.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String t = title.getText() == null ? "" : title.getText().toString().trim();
                String b = body.getText() == null ? "" : body.getText().toString().trim();
                if (t.length() == 0 && b.length() == 0) {
                    a.tip(a.tr("标题正文都空着，没什么可定时的", "標題內文都空著，沒什麼可定時的",
                            "Nothing to schedule"));
                    return;
                }
                final org.json.JSONObject pending = com.clearblue.furrygamehub.data.AnnSched.peek(a);
                LinearLayout sbox = Sheet.body(a, a.p);
                sbox.addView(Sheet.title(a, a.p, a.tr("定时发布", "定時發布", "Schedule")));
                sbox.addView(Sheet.note(a, a.p, a.tr(
                        "没有服务器，到点由这台手机自己推：到点时没人开软件，就等下次打开补发，正文里会注明原定时间。",
                        "沒有伺服器，到點由這台手機自己推：到點時沒人開軟體，就等下次開啟補發，內文裡會註明原定時間。",
                        "Without a server a phone pushes it at that moment; if nobody opens the app then, it fires on next launch and notes the original time.")));
                if (pending != null) {
                    sbox.addView(Sheet.note(a, a.p, a.tr(
                            "现在有一条待发：" + com.clearblue.furrygamehub.data.When.stamp(pending.optLong("at", 0L)),
                            "現在有一條待發：" + com.clearblue.furrygamehub.data.When.stamp(pending.optLong("at", 0L)),
                            "Pending: " + com.clearblue.furrygamehub.data.When.stamp(pending.optLong("at", 0L)))));
                }
                final EditText when = a.input("",
                        a.tr("时间，格式 2026-12-30 21:00", "時間，格式 2026-12-30 21:00",
                                "Time, e.g. 2026-12-30 21:00"));
                when.setText(new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US)
                        .format(new java.util.Date(System.currentTimeMillis() + 3L * 3600 * 1000)));
                sbox.addView(when, a.wrapLp());
                LinearLayout go = Sheet.row(a, a.p, a.tr("就这个时间", "就這個時間", "Set it"), null, a.p.primary);
                go.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v2) {
                        String s = when.getText() == null ? "" : when.getText().toString().trim();
                        long at = 0L;
                        try {
                            java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US);
                            f.setLenient(false);
                            at = f.parse(s).getTime();
                        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MgmtAnnouncePanel"); }
                        if (at <= System.currentTimeMillis()) {
                            a.tip(a.tr("时间要写未来的，格式 2026-12-30 21:00", "時間要寫未來的，格式 2026-12-30 21:00",
                                    "Use a future time in 2026-12-30 21:00 form"));
                            return;
                        }
                        com.clearblue.furrygamehub.data.AnnSched.save(a,
                                title.getText().toString().trim(), body.getText().toString().trim(), at,
                                win[0], win[1], rep[0], aud[0], after[0], before[0]);
                        Sheet.dismissTop(a);
                        a.setSpinText(state, a.tr("已定在 " + com.clearblue.furrygamehub.data.When.stamp(at) + " 推送",
                                "已定在 " + com.clearblue.furrygamehub.data.When.stamp(at) + " 推送",
                                "Scheduled for " + com.clearblue.furrygamehub.data.When.stamp(at)));
                    }
                });
                sbox.addView(go);
                if (pending != null) {
                    LinearLayout cancel = Sheet.row(a, a.p,
                            a.tr("取消那条待发", "取消那條待發", "Cancel the pending one"), null, 0xFFD93B3B);
                    cancel.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v2) {
                            com.clearblue.furrygamehub.data.AnnSched.clear(a);
                            Sheet.dismissTop(a);
                            a.setSpinText(state, a.tr("已取消待发的公告", "已取消待發的公告", "Pending notice cancelled"));
                        }
                    });
                    sbox.addView(cancel);
                }
                LinearLayout close = Sheet.row(a, a.p, a.tr("关闭", "關閉", "Close"), null, a.p.textSub);
                close.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v2) { Sheet.dismissTop(a); }
                });
                sbox.addView(close);
                Sheet.show(a, a.p, sbox);
            }
        });
        btns.addView(sched);
        btns.addView(Ui.hspacer(a, 8));
        TextView check = a.pill(a.tr("看已读", "看已讀", "Check reads"), false);
        check.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { loadReads(); }
        });
        btns.addView(check);
        btns.addView(Ui.hspacer(a, 8));
        /* 核对云端：把云端保存的那一条读回来，确认到底推出去没有、是哪一条 */
        TextView verify = a.pill(a.tr("核对云端", "核對雲端", "Check cloud"), false);
        verify.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                a.setSpinText(state, a.tr("正在连云端读公告…", "正在連雲端讀公告…", "Reading the cloud notice…"));
                Bg.run("mgmt", new Runnable() {
                    @Override public void run() {
                        org.json.JSONObject cur = com.clearblue.furrygamehub.data.Announce.fetch(a);
                        final String msg;
                        if (cur == null) {
                            msg = a.tr("云端现在没有公告（可能是空的，也可能没连上）。",
                                    "雲端現在沒有公告（可能是空的，也可能沒連上）。",
                                    "No notice on the cloud right now (either none, or we could not connect).");
                        } else {
                            msg = a.tr("云端：", "雲端：", "Cloud: ") + cur.optString("t", "")
                                    + "　" + com.clearblue.furrygamehub.data.When.stamp(cur.optLong("at", 0))
                                    + "　" + a.tr("受众 ", "受眾 ", "audience ")
                                    + com.clearblue.furrygamehub.data.Announce.audienceText(a, cur)
                                    + "\n" + a.tr("窗口：", "視窗：", "Window: ")
                                    + com.clearblue.furrygamehub.data.Announce.windowText(a, cur);
                        }
                        a.runOnUiThread(new Runnable() {
                            @Override public void run() { a.setSpinText(state, msg); }
                        });
                    }
                });
            }
        });
        btns.addView(verify);
        btns.addView(Ui.hspacer(a, 8));
        /* 撤下公告：以前推错了只能拿新公告盖住，撤不干净；这里直接清云端那条 */
        TextView pull = a.pill(a.tr("撤下公告", "撤下公告", "Withdraw"), false);
        pull.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                a.setSpinText(state, a.tr("正在撤下云端公告…", "正在撤下雲端公告…", "Withdrawing…"));
                com.clearblue.furrygamehub.data.Announce.clearCloud(a,
                        new com.clearblue.furrygamehub.data.CloudCard.Done() {
                    @Override public void ok(final String m) {
                        a.runOnUiThread(new Runnable() {
                            @Override public void run() { a.setSpinText(state, m); loadReads(); }
                        });
                    }
                    @Override public void fail(final String m) {
                        a.runOnUiThread(new Runnable() {
                            @Override public void run() { a.setSpinText(state, m); }
                        });
                    }
                });
            }
        });
        btns.addView(pull);
        btns.addView(Ui.hspacer(a, 8));
        TextView records = a.pill(a.tr("已读记录", "已讀記錄", "Read records"), false);
        records.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                com.clearblue.furrygamehub.page.AnnounceReadActivity.open(a);
            }
        });
        btns.addView(records);
        box.addView(btns);

        readBox = Ui.col(a);
        box.addView(readBox);
        a.col.addView(box);
        a.col.addView(Ui.spacer(a, 12));
        loadReads();
    }

    /** 推送范围的人话描述。 */
    private String audText(String[] aud, int[] after, int[] before) {
        if (before != null && before[0] > 0) {
            return a.tr("只给 " + before[0] + " 及更旧的版本看，更新过的人不会再被这条打扰",
                    "只給 " + before[0] + " 及更舊的版本看，更新過的人不會再被這條打擾",
                    "Only builds " + before[0] + " and older; updated users are not bothered");
        }
        if ("inv".equals(aud[0])) {
            return a.tr("只发给更新邀请名单里的人（更新锁已开全员时等于全体）",
                    "只發給更新邀請名單裡的人（更新鎖已開全員時等於全體）",
                    "Only accounts invited to update (equals everyone when the lock is open)");
        }
        if (after[0] > 0) {
            return a.tr("更新到 " + after[0] + " 之后才展示，用来做「更新完成后的推送」",
                    "更新到 " + after[0] + " 之後才展示，用來做「更新完成後的推送」",
                    "Shows only after updating to build " + after[0]);
        }
        return a.tr("全体用户都能收到", "全體使用者都能收到", "Everyone receives it");
    }

    /** 「更新完成后推送」用的版本号：本机版本与最近一次查到的最新版本，取大的那个。 */
    private int targetCode() {
        int cur = com.clearblue.furrygamehub.data.Updater.currentCode(a);
        int known = 0;
        try {
            known = a.getSharedPreferences("fgh_cloud", android.content.Context.MODE_PRIVATE).getInt("upd_code", 0);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MgmtAnnouncePanel"); }
        return Math.max(cur, known);
    }

    /** 展示时间段的人话描述（标题行用）。 */
    private String schedText(long[] win, String[] rep) {
        String w;
        if (win[0] <= 0 && win[1] <= 0) w = a.tr("长期有效", "長期有效", "Always on");
        else {
            String from = win[0] > 0 ? timeText(win[0]) : a.tr("现在", "現在", "now");
            String to = win[1] > 0 ? timeText(win[1]) : a.tr("不限", "不限", "no end");
            w = from + " → " + to;
        }
        String r = rep[0].length() == 0 ? a.tr("只弹一次", "只彈一次", "once")
                : ("d".equals(rep[0]) ? a.tr("每天再弹一次", "每天再彈一次", "daily again")
                : a.tr("每周再弹一次", "每週再彈一次", "weekly again"));
        return w + " · " + r;
    }

    /** 选展示时间段：开始、结束分开挑日子，也可以一键清成长期有效。 */
    private void windowSheet(final long[] win, final Runnable after) {
        final android.app.Dialog[] hold = new android.app.Dialog[1];
        LinearLayout box = Sheet.body(a, a.p);
        box.addView(Sheet.title(a, a.p, a.tr("展示时间段", "展示時間段", "Show window")));
        box.addView(Sheet.note(a, a.p, a.tr("只在选定的日子里弹；结束那天按整天算。过期之后不再弹，但「公告记录」里还能查到。",
                "只在選定的日子裡彈；結束那天按整天算。過期之後不再彈，但「公告記錄」裡還能查到。",
                "Only shows within the chosen days. After it ends it stops popping up but stays in the notice list.")));
        LinearLayout startRow = Sheet.row(a, a.p, a.tr("开始时间", "開始時間", "Start"),
                win[0] > 0 ? timeText(win[0]) : a.tr("立即", "立即", "immediately"), a.p.text);
        LinearLayout endRow = Sheet.row(a, a.p, a.tr("结束时间", "結束時間", "End"),
                win[1] > 0 ? timeText(win[1]) : a.tr("不限", "不限", "no end"), a.p.text);
        LinearLayout clearRow = Sheet.row(a, a.p, a.tr("清成长期有效", "清成永久有效", "Clear to always-on"),
                a.tr("开始、结束都不要", "開始、結束都不要", "No start, no end"), a.p.textSub);
        box.addView(startRow);
        box.addView(endRow);
        box.addView(clearRow);
        TextView cancel = Ui.tv(a, a.tr("取消", "取消", "Cancel"), 13, a.p.textSub, true);
        cancel.setGravity(android.view.Gravity.CENTER);
        cancel.setPadding(0, Ui.dp(a, 12), 0, Ui.dp(a, 12));
        box.addView(cancel);
        final android.app.Dialog d = Sheet.show(a, a.p, box);
        hold[0] = d;
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (d != null) d.dismiss(); }
        });
        startRow.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                pickDate(win[0] > 0 ? win[0] : System.currentTimeMillis(), true, win, after, d);
            }
        });
        endRow.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                pickDate(win[1] > 0 ? win[1] : System.currentTimeMillis(), false, win, after, d);
            }
        });
        clearRow.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                win[0] = 0;
                win[1] = 0;
                if (d != null) d.dismiss();
                if (after != null) after.run();
            }
        });
    }

    /** 打开系统日期选择器，选完写回 win[0]（开始）或 win[1]（结束）。 */
    private void pickDate(long init, final boolean start, final long[] win,
                          final Runnable after, final android.app.Dialog sheet) {
        java.util.Calendar cal = java.util.Calendar.getInstance();
        cal.setTimeInMillis(init);
        android.app.DatePickerDialog dp = new android.app.DatePickerDialog(a,
                new android.app.DatePickerDialog.OnDateSetListener() {
                    @Override public void onDateSet(android.widget.DatePicker view, int y, int m, int day) {
                        java.util.Calendar c2 = java.util.Calendar.getInstance();
                        c2.set(y, m, day, start ? 0 : 23, start ? 0 : 59, start ? 0 : 59);
                        c2.set(java.util.Calendar.MILLISECOND, start ? 0 : 999);
                        if (start) win[0] = c2.getTimeInMillis();
                        else win[1] = c2.getTimeInMillis();
                        if (win[0] > 0 && win[1] > 0 && win[1] < win[0]) win[1] = 0;
                        if (sheet != null) sheet.dismiss();
                        if (after != null) after.run();
                    }
                }, cal.get(java.util.Calendar.YEAR), cal.get(java.util.Calendar.MONTH),
                cal.get(java.util.Calendar.DAY_OF_MONTH));
        dp.show();
    }

    private LinearLayout readBox;

    /** 拉当前那条公告的已读情况。 */
    private void loadReads() {
        if (readBox == null) return;
        readBox.removeAllViews();
        readBox.addView(Ui.tv(a, a.tr("正在查云端那条公告…", "正在查雲端那條公告…", "Reading the current notice…"),
                11.5f, a.p.textSub));
        Bg.run("mgmt", new Runnable() {
            @Override public void run() {
                final org.json.JSONObject ann = com.clearblue.furrygamehub.data.Announce.fetch(a);
                final java.util.List<org.json.JSONObject> reads = ann == null ? null
                        : com.clearblue.furrygamehub.data.Announce.reads(a, ann.optString("id", ""));
                a.runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (readBox == null) return;
                        readBox.removeAllViews();
                        if (ann == null) {
                            readBox.addView(Ui.tv(a, a.tr("云端还没有公告，或者这次没连上。",
                                    "雲端還沒有公告，或者這次沒連上。",
                                    "No notice in the cloud, or it could not be reached."), 11.5f, a.p.textSub));
                            return;
                        }
                        readBox.addView(a.divider());
                        readBox.addView(Ui.tv(a, a.tr("当前公告：", "當前公告：", "Current: ")
                                + ann.optString("t", ""), 12.5f, a.p.text, true));
                        readBox.addView(Ui.tv(a, timeText(ann.optLong("at", 0L))
                                + " · " + ann.optString("by", ""), 10.5f, a.p.textSub));
                        int n = reads == null ? 0 : reads.size();
                        readBox.addView(Ui.tv(a, a.tr("已读 " + n + " 人",
                                "已讀 " + n + " 人", n + " read"), 12.5f, a.p.primary, true));
                        if (n == 0) return;
                        for (org.json.JSONObject o : reads) {
                            String who = o.optString("n", "");
                            String id = o.optString("u", "");
                            if (who.length() == 0) who = id;
                            readBox.addView(Ui.tv(a,
                                    "· " + who + (id.length() > 0 ? "（" + id + "）" : "") + "  "
                                            + timeText(o.optLong("at", 0L)), 11, a.p.textSub));
                        }
                    }
                });
            }
        });
    }

    private String timeText(long at) {
        if (at <= 0) return "";
        try {
            return com.clearblue.furrygamehub.data.When.stamp(at);
        } catch (Throwable t) {
            return "";
        }
    }
}
