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
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * 公告记录：本机收到过的公告都留在这里（新的在前），没读过的那条标「未读」。
 *
 * 存在的意义：公告是「推上去就盖掉上一条」，如果当时手机在后台、没连上、或者弹窗
 * 被别的页面挡掉了，用户就没机会再看到；这里补一份本机记录，还能自己清掉。
 */
public class AnnounceLogActivity extends Activity {

    public static void open(Activity from) {
        from.startActivity(new Intent(from, AnnounceLogActivity.class));
    }

    private Palette p;
    private boolean glass;
    private BounceScrollView scroll;
    private GlassParallax parallax;
    private LinearLayout col;
    private LinearLayout listBox;
    /** 只看未读：公告一多，翻起来太累。 */
    private boolean unreadOnly = false;
    /** 关键词：标题或正文里带这几个字才留下。 */
    private String query = "";
    /** 时间段：0 全部 / 1 今天 / 2 近 7 天 / 3 近 30 天。 */
    private int range = 0;
    /** 当前时间段起点（0 = 不限）。 */
    private long rangeFrom = 0L;
    private Spin spin;
    private TextView state;

    @Override
    protected void onCreate(Bundle state0) {
        super.onCreate(state0);
        try { AppLog.init(getApplicationContext()); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "AnnounceLogActivity"); }
        applyTheme();
        p = Palette.of(this);
        LayoutCfg cfg = LayoutCfg.compute(this);
        Ui.setScale(cfg.textScale * LocaleHelper.fontFactor(this));
        setContentView(build());
        com.clearblue.furrygamehub.ui.GlassLayer.attach(this);
        render();
    }

    @Override public void onConfigurationChanged(android.content.res.Configuration nc) {
        super.onConfigurationChanged(nc);
        try { recreate(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "AnnounceLogActivity"); }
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

        TextView bigTitle = Ui.tv(this, tr("公告记录", "公告記錄", "Notices"), 24, p.text, true);
        if (glass) GlassPages.legible(this, p, bigTitle);
        col.addView(bigTitle);

        TextView note = Ui.tv(this, tr("管理层推过的公告在这台设备上都留了一份，新的在前；没弹出来过的会标「未读」。",
                        "管理層推過的公告在這台裝置上都留了一份，新的在前；沒彈出來過的會標「未讀」。",
                        "Every notice pushed by the team is kept on this device, newest first; ones never shown are marked unread."),
                12, p.textSub);
        note.setLineSpacing(Ui.dp(this, 3), 1f);
        note.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 12));
        if (glass) GlassPages.legible(this, p, note);
        col.addView(note);

        LinearLayout tool = Ui.row(this);
        tool.setGravity(Gravity.CENTER_VERTICAL);

        TextView refresh = pill(tr("重新拉取", "重新拉取", "Fetch again"), true);
        refresh.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { fetchNow(); }
        });
        tool.addView(refresh);

        final TextView onlyUnread = pill(tr("只看未读", "只看未讀", "Unread only"), false);
        onlyUnread.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                unreadOnly = !unreadOnly;
                onlyUnread.setText(unreadOnly ? tr("✓ 只看未读", "✓ 只看未讀", "✓ Unread only")
                        : tr("只看未读", "只看未讀", "Unread only"));
                render();
            }
        });
        LinearLayout.LayoutParams up = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        up.leftMargin = Ui.dp(this, 8);
        tool.addView(onlyUnread, up);

        TextView readAll = pill(tr("全部标成已读", "全部標成已讀", "Mark all read"), false);
        readAll.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                JSONArray arr = Announce.inbox(AnnounceLogActivity.this);
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o != null) Announce.markLocalRead(AnnounceLogActivity.this, o.optString("id", ""));
                }
                render();
            }
        });
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.leftMargin = Ui.dp(this, 8);
        tool.addView(readAll, rp);

        TextView clear = pill(tr("清除本机记录", "清除本機記錄", "Clear local"), false);
        clear.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { clearSheet(); }
        });
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cp.leftMargin = Ui.dp(this, 8);        tool.addView(clear, cp);
        col.addView(tool);

        /* 关键词：公告一多，按字找比一条条翻快 */
        LinearLayout srow = Ui.row(this);
        srow.setGravity(Gravity.CENTER_VERTICAL);
        srow.setPadding(0, Ui.dp(this, 8), 0, 0);
        final android.widget.EditText kw = new android.widget.EditText(this);
        kw.setTextSize(13f);
        kw.setTextColor(p.text);
        kw.setHintTextColor(p.textSub);
        kw.setHint(tr("搜标题或正文", "搜標題或內文", "Search title or body"));
        kw.setBackground(null);
        kw.setSingleLine(true);
        kw.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        kw.setText(query);
        kw.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
        kw.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int af) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) {}
            @Override public void afterTextChanged(android.text.Editable e) {
                query = e == null ? "" : e.toString().trim();
                render();
            }
        });
        srow.addView(kw, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView wipe = pill(tr("清空", "清空", "Clear"), false);
        wipe.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { kw.setText(""); query = ""; render(); }
        });
        srow.addView(wipe);
        col.addView(srow);

        /* 时间段：一条条往回翻太慢，直接按天圈 */
        LinearLayout rrow = Ui.row(this);
        rrow.setPadding(0, Ui.dp(this, 8), 0, 0);
        String[] rl = {tr("全部时间", "全部時間", "Any time"), tr("今天", "今天", "Today"),
                tr("近 7 天", "近 7 天", "7 days"), tr("近 30 天", "近 30 天", "30 days")};
        for (int i = 0; i < rl.length; i++) {
            final int mode = i;
            TextView c = pill(rl[i], mode == range);
            c.setTextSize(10.5f);
            c.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { range = mode; render(); }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = Ui.dp(this, 6);
            rrow.addView(c, lp);
        }
        col.addView(rrow);

        final java.util.Calendar today = java.util.Calendar.getInstance();
        today.set(java.util.Calendar.HOUR_OF_DAY, 0);
        today.set(java.util.Calendar.MINUTE, 0);
        today.set(java.util.Calendar.SECOND, 0);
        today.set(java.util.Calendar.MILLISECOND, 0);
        long from = range == 0 ? 0L : range == 1 ? today.getTimeInMillis()
                : range == 2 ? today.getTimeInMillis() - 6L * 86400000L
                : today.getTimeInMillis() - 29L * 86400000L;
        rangeFrom = from;


        LinearLayout stat = Ui.row(this);
        stat.setGravity(Gravity.CENTER_VERTICAL);
        stat.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 2));
        spin = new Spin(this, Spin.colorOf(this, p), 2.2f);
        spin.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 14), Ui.dp(this, 14)));
        spin.setVisibility(View.GONE);
        stat.addView(spin);
        state = Ui.tv(this, "", 11.5f, p.textSub);
        state.setPadding(Ui.dp(this, 8), 0, 0, 0);
        stat.addView(state, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(stat);

        listBox = Ui.col(this);
        col.addView(listBox);

        scroll.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return root;
    }

    private void render() {
        if (listBox == null) return;
        listBox.removeAllViews();
        JSONArray arr = Announce.inbox(this);
        int unread = Announce.unread(this);
        state.setText(tr("共 " + arr.length() + " 条，其中未读 " + unread + " 条",
                "共 " + arr.length() + " 條，其中未讀 " + unread + " 條",
                arr.length() + " notices, " + unread + " unread"));
        if (arr.length() == 0) {
            LinearLayout box = card();
            box.addView(Ui.tv(this, tr("还没有收到过公告。管理层推一条，弹出来看过之后这里就会留一份。",
                            "還沒有收到過公告。管理層推一條，彈出來看過之後這裡就會留一份。",
                            "No notices yet. Once the team pushes one and you see it, a copy stays here."),
                    12.5f, p.textSub));
            listBox.addView(box);
            return;
        }
        int shown = 0;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            if (unreadOnly && o.optInt("rd", 0) == 1) continue;
            if (query.length() > 0) {
                String hay = (o.optString("t", "") + " " + o.optString("b", "")).toLowerCase(java.util.Locale.ROOT);
                if (hay.indexOf(query.toLowerCase(java.util.Locale.ROOT)) < 0) continue;
            }
            if (rangeFrom > 0L && o.optLong("at", 0L) < rangeFrom) continue;
            listBox.addView(cardOf(o));
            shown++;
        }
        if (shown == 0 && (unreadOnly || query.length() > 0)) {
            listBox.addView(Ui.tv(this, query.length() > 0
                            ? tr("没有含「" + query + "」的公告。", "沒有含「" + query + "」的公告。",
                            "No notice contains \"" + query + "\".")
                            : tr("没有未读公告了。", "沒有未讀公告了。", "No unread notices left."),
                    11.5f, p.textSub));
        }
    }

    private LinearLayout cardOf(final JSONObject o) {
        LinearLayout box = card();
        boolean read = o.optInt("rd", 0) == 1;
        LinearLayout top = Ui.row(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        String t = o.optString("t", "");
        if (t.length() == 0) t = tr("（无标题）", "（無標題）", "(no title)");
        TextView title = Ui.tv(this, t, 15, p.text, true);
        top.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView tag = Ui.tv(this, read ? tr("已读", "已讀", "Read") : tr("未读", "未讀", "Unread"),
                10.5f, read ? p.textSub : p.primary, true);
        tag.setPadding(Ui.dp(this, 8), Ui.dp(this, 2), Ui.dp(this, 8), Ui.dp(this, 2));
        tag.setBackground(Ui.bg(this, read ? p.surfaceAlt : p.chipBg, 8));
        top.addView(tag);
        box.addView(top);

        TextView when = Ui.tv(this, When.stamp(o.optLong("at", 0L)), 11, p.textSub);
        when.setPadding(0, Ui.dp(this, 4), 0, 0);
        box.addView(when);
        String win = Announce.windowText(this, o) + " · " + Announce.audienceText(this, o);
        if (win.length() > 0) {
            TextView wv = Ui.tv(this, win, 11, p.textSub);
            wv.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 8));
            box.addView(wv);
        }

        String b = o.optString("b", "");
        TextView body = Ui.tv(this, b.length() == 0 ? tr("（没有正文）", "（沒有內文）", "(no text)") : b, 13, p.text);
        body.setLineSpacing(Ui.dp(this, 3), 1f);
        body.setPadding(0, 0, 0, Ui.dp(this, 6));
        box.addView(body);

        TextView mark = Ui.tv(this, read ? tr("再次标成未读", "再次標成未讀", "Mark unread")
                : tr("标成已读", "標成已讀", "Mark read"), 11.5f, p.primary, true);
        mark.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 2));
        mark.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String id = o.optString("id", "");
                if (o.optInt("rd", 0) == 1) {
                    /* 本机想再当未读看一次：只改本机这一份，不动云端已读统计 */
                    JSONArray arr = Announce.inbox(AnnounceLogActivity.this);
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject x = arr.optJSONObject(i);
                        if (x != null && id.equals(x.optString("id", ""))) {
                            try { x.put("rd", 0); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "AnnounceLogActivity"); }
                        }
                    }
                    try {
                        AnnounceLogActivity.this.getSharedPreferences("fgh_ann", MODE_PRIVATE)
                                .edit().putString("inbox", arr.toString()).apply();
                    } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "AnnounceLogActivity"); }
                    render();
                } else {
                    Announce.markLocalRead(AnnounceLogActivity.this, id);
                    render();
                }
            }
        });
        box.addView(mark);
        return box;
    }

    private void fetchNow() {
        if (spin != null) spin.setVisibility(View.VISIBLE);
        if (state != null) state.setText(tr("正在问云端有没有新公告…", "正在問雲端有沒有新公告…", "Asking the cloud for new notices…"));
        new Thread(new Runnable() {
            @Override public void run() {
                final JSONObject ann = Announce.fetch(AnnounceLogActivity.this);
                if (ann != null) Announce.recv(AnnounceLogActivity.this, ann);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (spin != null) spin.setVisibility(View.GONE);
                        render();
                        if (ann == null) {
                            Toast.makeText(AnnounceLogActivity.this,
                                    tr("没拉到公告：云端没有，或者这次没连上",
                                            "沒拉到公告：雲端沒有，或者這次沒連上",
                                            "Nothing fetched: no notice in the cloud, or it could not be reached"),
                                    Toast.LENGTH_SHORT).show();
                        }
                    }
                });
            }
        }).start();
    }

    /** 清除：本机记录和云端那条分开选，别一把把别人的也扫了。 */
    private void clearSheet() {
        final android.app.Dialog[] hold = new android.app.Dialog[1];
        LinearLayout box = Sheet.body(this, p);
        box.addView(Sheet.title(this, p, tr("清除公告", "清除公告", "Clear notices")));
        box.addView(Sheet.note(this, p, tr("「清除本机记录」只清这台设备上的清单；「撤下云端公告」会连云端那条一起删掉，所有人都看不到了。",
                "「清除本機記錄」只清這台裝置上的清單；「撤下雲端公告」會連雲端那條一起刪掉，所有人都看不到了。",
                "Clear local removes this device's list only. Withdraw removes the cloud notice for everyone.")));
        LinearLayout local = Sheet.row(this, p, tr("只清本机记录", "只清本機記錄", "Local only"),
                tr("云端那条还在，别的手机照样能收到", "雲端那條還在，別的手機照樣能收到",
                        "The cloud copy stays and other phones still get it"), p.text);
        box.addView(local);
        LinearLayout both = null;
        if (Mgmt.on(this)) {
            both = Sheet.row(this, p, tr("撤下云端公告并清本机", "撤下雲端公告並清本機", "Withdraw cloud and clear local"),
                    tr("所有人都收不到这条了，撤不回来", "所有人都收不到這條了，撤不回來",
                            "Nobody will get this anymore; it cannot be restored"), p.primary);
            box.addView(both);
        }
        TextView cancel = Ui.tv(this, tr("先不清", "先不清", "Cancel"), 13, p.textSub, true);
        cancel.setGravity(Gravity.CENTER);
        cancel.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 12));
        box.addView(cancel);
        final android.app.Dialog d = Sheet.show(this, p, box);
        hold[0] = d;
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (d != null) d.dismiss(); }
        });
        local.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (d != null) d.dismiss();
                Announce.clearLocal(AnnounceLogActivity.this);
                render();
                Toast.makeText(AnnounceLogActivity.this,
                        tr("本机公告记录已清空", "本機公告記錄已清空", "Local notices cleared"),
                        Toast.LENGTH_SHORT).show();
            }
        });
        if (both != null) {
            both.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (d != null) d.dismiss();
                    if (spin != null) spin.setVisibility(View.VISIBLE);
                    if (state != null) state.setText(tr("正在撤下云端公告…", "正在撤下雲端公告…", "Withdrawing the cloud notice…"));
                    Announce.clearCloud(AnnounceLogActivity.this, new CloudCard.Done() {
                        @Override public void ok(final String m) {
                            runOnUiThread(new Runnable() {
                                @Override public void run() {
                                    if (spin != null) spin.setVisibility(View.GONE);
                                    render();
                                    Toast.makeText(AnnounceLogActivity.this, m, Toast.LENGTH_SHORT).show();
                                }
                            });
                        }
                        @Override public void fail(final String m) {
                            runOnUiThread(new Runnable() {
                                @Override public void run() {
                                    if (spin != null) spin.setVisibility(View.GONE);
                                    render();
                                    Toast.makeText(AnnounceLogActivity.this, m, Toast.LENGTH_SHORT).show();
                                }
                            });
                        }
                    });
                }
            });
        }
    }

    private LinearLayout card() {
        LinearLayout box = Ui.col(this);
        box.setBackground(glass ? GlassStyle.panel(this, 16f) : Ui.bg(this, p.surface, 16));
        box.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, 10);
        box.setLayoutParams(lp);
        return box;
    }

    private TextView pill(String text, boolean primary) {
        TextView t = Ui.tv(this, text, 12.5f,
                primary ? (p.dark ? 0xFF07130F : 0xFFFFFFFF) : p.text, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(Ui.dp(this, 13), Ui.dp(this, 7), Ui.dp(this, 13), Ui.dp(this, 7));
        t.setBackground(Ui.bg(this, primary ? p.primary : p.surfaceAlt, 12));
        return t;
    }
}
