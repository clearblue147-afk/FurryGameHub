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

import java.util.List;

/**
 * 管理层专用：已注销用户。
 *
 * 账本在云端一条保留消息 fgh/tomb/v1 里，只记 ID 和注销时间。
 * 这里逐条列出来，管理层点「确认删除这些数据」并二次确认后，
 * 会把这个 ID 在云端的名片/索引/称号/统计/在线再清一遍、并从账本里删掉 —— 那之后云端就真的什么都不剩。
 */
public class TombActivity extends Activity {

    public static void open(Activity from) {
        from.startActivity(new Intent(from, TombActivity.class));
    }

    private Palette p;
    private boolean glass;
    private LinearLayout listBox;
    private TextView hint;
    private boolean running = false;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        applyTheme();
        p = Palette.of(this);
        LayoutCfg cfg = LayoutCfg.compute(this);
        Ui.setScale(cfg.textScale * LocaleHelper.fontFactor(this));
        if (!Mgmt.on(this)) {
            setContentView(buildDenied());
        com.clearblue.furrygamehub.ui.GlassLayer.attach(this);
            return;
        }
        setContentView(build());
        load();
    }

    @Override public void onConfigurationChanged(android.content.res.Configuration nc) {
        super.onConfigurationChanged(nc);
        try { recreate(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "TombActivity"); }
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

    private FrameLayout scaffold(String title, String sub) {
        glass = GlassStyle.on(this);
        FrameLayout root = new FrameLayout(this);
        if (!SpringStyle.paintPaper(this, root)) root.setBackgroundColor(p.bg);
        if (glass) {
            FrameLayout backdrop = new FrameLayout(this);
            backdrop.addView(new GlassWallpaperView(this, WallpaperStore.resolve(this)),
                    new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT));
            backdrop.addView(new GlassSheenView(this),
                    new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT));
            root.addView(backdrop, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        BounceScrollView scroll = new BounceScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout col = Ui.col(this);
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
        TextView big = Ui.tv(this, title, 24, p.text, true);
        if (glass) GlassPages.legible(this, p, big);
        col.addView(big);
        TextView note = Ui.tv(this, sub, 12, p.textSub);
        note.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 12));
        note.setLineSpacing(Ui.dp(this, 3), 1f);
        if (glass) GlassPages.legible(this, p, note);
        col.addView(note);

        listBox = Ui.col(this);
        col.addView(listBox);
        scroll.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return root;
    }

    private View build() {
        return scaffold(tr("已注销用户", "已註銷使用者", "Revoked users"),
                tr("这些 ID 是自己注销掉的。别处已经看不到他们的名片；这里点「确认删除这些数据」并确认之后，云端关于他们的一切也删干净，账本里不再留记录。",
                        "這些 ID 是自己註銷掉的。別處已經看不到他們的名片；這裡點「確認刪除這些資料」並確認之後，雲端關於他們的一切也刪乾淨，帳本裡不再留記錄。",
                        "These IDs deleted themselves. Their cards are already gone elsewhere; confirming here clears every remaining cloud record and removes the ledger entry."));
    }

    private View buildDenied() {
        LinearLayout body = Ui.col(this);
        body.setPadding(Ui.dp(this, 24), Ui.dp(this, 60), Ui.dp(this, 24), Ui.dp(this, 24));
        body.addView(Ui.tv(this, tr("这个页面只对管理层可见。", "這個頁面只對管理層可見。",
                "This page is management only."), 14, p.text));
        TextView back = Ui.tv(this, tr("返回", "返回", "Back"), 13, p.primary, true);
        back.setPadding(0, Ui.dp(this, 12), 0, 0);
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        body.addView(back);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(p.bg);
        root.addView(body);
        return root;
    }

    private void load() {
        listBox.removeAllViews();
        LinearLayout loading = Ui.row(this);
        loading.setGravity(Gravity.CENTER_VERTICAL);
        loading.addView(Spin.of(this, p, 18, Spin.colorOf(this, p)));
        loading.addView(Ui.hspacer(this, 8));
        hint = Ui.tv(this, tr("正在从云端拉取注销账本…", "正在從雲端拉取註銷帳本…", "Fetching the revocation ledger…"),
                12, p.textSub);
        loading.addView(hint);
        listBox.addView(loading);
        new Thread(new Runnable() {
            @Override public void run() {
                final List<String[]> rows = Wipe.list(TombActivity.this);
                /* 账本写入可能没赶上（离线、刚注销）：目录里带 kl=1 的也一并列出来，
                   否则管理层根本不知道有谁被注销、数据就没法清。 */
                try {
                    List<String[]> killed = com.clearblue.furrygamehub.data.CloudCard.killedIndexIds(TombActivity.this);
                    java.util.HashSet<String> had = new java.util.HashSet<String>();
                    for (String[] r : rows) had.add(r[0]);
                    for (String[] r : killed) if (!had.contains(r[0])) rows.add(r);
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "TombActivity"); }
                runOnUiThread(new Runnable() {
                    @Override public void run() { render(rows); }
                });
            }
        }).start();
    }

    private void render(List<String[]> rows) {
        listBox.removeAllViews();
        if (rows.isEmpty()) {
            LinearLayout box = card();
            box.addView(Ui.tv(this, tr("账本里现在是空的：没有自己注销掉的账号。",
                    "帳本裡現在是空的：沒有自己註銷掉的帳號。",
                    "The ledger is empty: nobody has deleted their account."), 12.5f, p.textSub));
            listBox.addView(box);
            return;
        }
        TextView rebuild = Ui.tv(this, tr("清掉本机残留（重建目录快照）", "清掉本機殘留（重建目錄快照）",
                        "Clear local leftovers (rebuild the snapshot)"), 11.5f, 0xFF6C8BD6, true);
        rebuild.setPadding(0, 0, 0, Ui.dp(this, 8));
        rebuild.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                com.clearblue.furrygamehub.data.CloudCard.clearUserCache(TombActivity.this);
                load();
                Toast.makeText(TombActivity.this, tr("本机目录快照已清空，正在重新拉取",
                        "本機目錄快照已清空，正在重新拉取", "Local snapshot cleared, re-fetching"),
                        Toast.LENGTH_SHORT).show();
            }
        });
        listBox.addView(rebuild);
        listBox.addView(Ui.tv(this, tr("共 " + rows.size() + " 个", "共 " + rows.size() + " 個",
                rows.size() + " in total"), 11.5f, p.textSub));
        listBox.addView(Ui.spacer(this, 8));
        for (final String[] r : rows) {
            LinearLayout box = card();
            box.addView(Ui.tv(this, r[0], 14, p.text, true));
            boolean byMgmt = r.length > 2 && "k".equals(r[2]);
            box.addView(Ui.tv(this, byMgmt
                            ? tr("管理层注销 · 资料还在，点下面清掉", "管理層註銷 · 資料還在，點下面清掉",
                            "Revoked by management · data remains, clear it below")
                            : tr("云端标签：已注销", "雲端標籤：已註銷", "Cloud tag: revoked"),
                    11, 0xFFFF5A5A));
            long at = 0L;
            try { at = Long.parseLong(r[1]); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "TombActivity"); }
            box.addView(Ui.tv(this, tr("注销时间 ", "註銷時間 ", "Deleted ")
                            + When.stamp(at), 11, p.textSub));
            TextView del = Ui.tv(this, tr("确认删除这些数据", "確認刪除這些資料", "Delete this data"),
                    12.5f, 0xFFFF5A5A, true);
            del.setGravity(Gravity.CENTER);
            del.setPadding(0, Ui.dp(this, 9), 0, Ui.dp(this, 9));
            GradientDrawable gd = new GradientDrawable();
            gd.setColor(0x14FF5A5A);
            gd.setCornerRadius(Ui.dp(this, 12));
            del.setBackground(gd);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(this, 10);
            del.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { ask(r[0]); }
            });
            box.addView(del, lp);
            listBox.addView(box);
            listBox.addView(Ui.spacer(this, 10));
        }
    }

    /** 删之前再问一次：这一步以后云端就不留任何痕迹了。 */
    private void ask(final String id) {
        if (running) return;
        final android.app.Dialog[] hold = new android.app.Dialog[1];
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, tr("删除 " + id + " 的云端数据？", "刪除 " + id + " 的雲端資料？",
                "Delete the cloud data of " + id + "?")));
        body.addView(Sheet.note(this, p, tr("会把这个 ID 剩下的名片、四栏、称号、统计、在线记录连同「已注销」标签一起清掉，再从账本里删掉。删完就真的什么都不剩，账本里也不会再有这一条。",
                "會把這個 ID 剩下的名片、四欄、稱號、統計、線上記錄連同「已註銷」標籤一起清掉，再從帳本裡刪掉。刪完就真的什麼都不剩，帳本裡也不會再有這一條。",
                "This clears whatever is left plus the 已注销 tag, then removes the ledger entry. Nothing will remain.")));
        /* 预演：这次到底会清哪些主题，逐条列出来，别让人盲点 */
        StringBuilder pv = new StringBuilder();
        java.util.List<String> topics = com.clearblue.furrygamehub.data.Wipe.preview(id);
        for (int i = 0; i < topics.size(); i++) {
            pv.append("· ").append(topics.get(i)).append('\n');
        }
        LinearLayout pvCard = Ui.col(this);
        pvCard.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
        pvCard.setBackground(com.clearblue.furrygamehub.ui.Pages.cardBg(this, p, 10));
        pvCard.addView(Ui.tv(this, tr("这次会清掉：", "這次會清掉：", "This will clear:"), 11, p.textSub, true));
        pvCard.addView(Ui.tv(this, pv.toString().trim(), 10.5f, p.textSub));
        body.addView(pvCard);
        LinearLayout no = Sheet.row(this, p, tr("先不删", "先不刪", "Not now"), null, p.textSub);
        body.addView(no);
        LinearLayout yes = Sheet.row(this, p, tr("确认删除", "確認刪除", "Delete"), null, 0xFFFF5A5A);
        body.addView(yes);
        hold[0] = Sheet.show(this, p, body);
        final android.app.Dialog d = hold[0];
        no.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { d.dismiss(); }
        });
        yes.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                d.dismiss();
                purge(id);
            }
        });
    }

    private void purge(final String id) {
        running = true;
        final android.app.Dialog[] wait = new android.app.Dialog[1];
        final android.widget.TextView[] status = new android.widget.TextView[1];
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, tr("正在删除…", "正在刪除…", "Deleting…")));
        /* 转圈 + 一行会变的进度：以前只写「正在删除」，网络慢的时候看着就像卡死 */
        LinearLayout row = Ui.row(this);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.addView(Spin.of(this, p, 18, Spin.colorOf(this, p)));
        row.addView(Ui.hspacer(this, 8));
        status[0] = Ui.tv(this, tr("正在清云端名片…", "正在清雲端名片…", "Clearing the cloud card…"), 12, p.textSub);
        row.addView(status[0]);
        body.addView(row);
        body.addView(Sheet.note(this, p, tr("会把这个账号在云端的目录、名片、称号、统计、在线、公告已读、崩溃记录全部清空，并登记进「已彻底删除」清单：之后用户列表和别人的本机快照里都不会再出现这个 ID。",
                "會把這個帳號在雲端的目錄、名片、稱號、統計、線上、公告已讀、崩潰記錄全部清空，並登記進「已徹底刪除」清單：之後使用者列表和別人的本機快照裡都不會再出現這個 ID。",
                "Clears this account's directory, card, titles, stats, online flag, read receipts and crash records, then records it as fully deleted so the ID never shows up again.")));
        wait[0] = Sheet.showUntracked(this, body);
        /* 云端正在清东西时按返回：这一步不能被退掉，否则线程还在跑、页面已经没了。
           登记成一层，返回先吃掉；框关掉后这一层自己失效。 */
        final com.clearblue.furrygamehub.ui.BackStack.Layer layer =
                new com.clearblue.furrygamehub.ui.BackStack.Layer() {
                    @Override public boolean back() {
                        return wait[0] != null && wait[0].isShowing();
                    }
                };
        com.clearblue.furrygamehub.ui.BackStack.push(layer);
        try {
            wait[0].setOnDismissListener(new android.content.DialogInterface.OnDismissListener() {
                @Override public void onDismiss(android.content.DialogInterface d) {
                    com.clearblue.furrygamehub.ui.BackStack.pop(layer);
                }
            });
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "TombActivity"); }
        try {
            wait[0].setCanceledOnTouchOutside(false);
            wait[0].setCancelable(false);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "TombActivity"); }
        new Thread(new Runnable() {
            @Override public void run() {
                final String err = Wipe.purge(TombActivity.this, id, new Wipe.Step() {
                    @Override public void at(final String topic) {
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                if (status[0] == null) return;
                                String label;
                                if (topic.contains("/card/")) label = tr("正在清云端名片…", "正在清雲端名片…", "Clearing the cloud card…");
                                else if (topic.contains("/ti/")) label = tr("正在清云端称号…", "正在清雲端稱號…", "Clearing the cloud title…");
                                else if (topic.contains("/st/")) label = tr("正在清云端统计…", "正在清雲端統計…", "Clearing the cloud stats…");
                                else if (topic.contains("/on/")) label = tr("正在清在线记录…", "正在清線上記錄…", "Clearing the online record…");
                                else if (topic.contains("/idx/")) label = tr("正在清目录标签…", "正在清目錄標籤…", "Clearing the directory entry…");
                                else if (topic.contains("/annr/")) label = tr("正在清公告已读…", "正在清公告已讀…", "Clearing read receipts…");
                                else if (topic.contains("/crash/")) label = tr("正在清崩溃记录…", "正在清崩潰記錄…", "Clearing crash records…");
                                else if (topic.contains("已彻底删除")) label = tr("正在登记「已彻底删除」…", "正在登記「已徹底刪除」…", "Recording the deletion…");
                                else label = tr("正在改写账本…", "正在改寫帳本…", "Rewriting the ledger…");
                                status[0].setText(label);
                            }
                        });
                    }
                });
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (wait[0] != null) wait[0].dismiss();
                        running = false;
                        try { com.clearblue.furrygamehub.data.TitleStore.forget(TombActivity.this, id); }
                        catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "TombActivity"); }
                        Toast.makeText(TombActivity.this, err == null
                                        ? tr("已彻底删除 " + id, "已徹底刪除 " + id, "Fully deleted " + id)
                                        : tr("没删干净：" + err, "沒刪乾淨：" + err, "Not fully cleared: " + err),
                                Toast.LENGTH_LONG).show();
                        if (err == null) load();
                    }
                });
            }
        }).start();
    }

    private LinearLayout card() {
        LinearLayout box = Ui.col(this);
        box.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
        if (glass) box.setBackground(GlassStyle.panel(this, 20));
        else box.setBackground(Ui.bg(this, p.surface, 18));
        return box;
    }
}
