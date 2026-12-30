package com.clearblue.furrygamehub.page;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.TextUtils;
import android.text.InputType;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import com.clearblue.furrygamehub.core.Bg;
import com.clearblue.furrygamehub.data.Audit;
import com.clearblue.furrygamehub.data.CloudCard;
import com.clearblue.furrygamehub.data.TitleStore;
import com.clearblue.furrygamehub.ui.TitleLook;
import com.clearblue.furrygamehub.ui.FlowLayout;
import com.clearblue.furrygamehub.ui.GlassPages;
import com.clearblue.furrygamehub.ui.GlassStyle;
import com.clearblue.furrygamehub.ui.Sheet;
import com.clearblue.furrygamehub.ui.SpringStyle;
import com.clearblue.furrygamehub.ui.Spin;
import com.clearblue.furrygamehub.ui.Ui;

/**
 * 管理层「用户」：名单、搜索、筛选、分批铺开与名片弹窗。
 *
 * 原来这 600 多行和页面状态绑在一起，页面一重建筛选全丢；现在词、筛选、列表、分批游标都在这里，
 * 主线程只按批 addView，人再多也不会一口气挂几百行。
 */
final class MgmtUsersPanel {

    private final MgmtActivity a;

    MgmtUsersPanel(MgmtActivity a) {
        this.a = a;
    }

    /** 外部（定时器、焦点回来）叫它刷新，别直接碰内部字段。 */
    void refresh() { refreshUsers(); }

    /** 外部只更新人数那一行。 */
    void count() { paintUserCount(); }

    void build() {
        View mark = new View(a);
        a.anchor("users", mark);
        a.col.addView(mark);
        LinearLayout box = a.card();
        LinearLayout head = Ui.row(a);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = a.sectionTitle(a.tr("用户列表", "使用者列表", "Users"));
        head.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final TextView refresh = a.pill(a.tr("刷新", "重新整理", "Refresh"), false);
        head.addView(refresh);
        TextView batch = a.pill(a.tr("批量", "批量", "Batch"), false);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.leftMargin = Ui.dp(a, 6);
        head.addView(batch, blp);
        batch.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { batchTitle(); }
        });
        box.addView(head);

        LinearLayout dirRow = Ui.row(a);
        dirRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        dirRow.setPadding(0, Ui.dp(a, 4), 0, Ui.dp(a, 6));
        final Spin dirSpin = new Spin(a, Spin.colorOf(a, a.p), 2.2f);
        dirSpin.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(a, 14), Ui.dp(a, 14)));
        dirRow.addView(dirSpin);
        final TextView state = Ui.tv(a, a.tr("正在读云端目录…", "正在讀雲端目錄…", "Reading the cloud directory…"),
                11, a.p.textSub);
        state.setPadding(Ui.dp(a, 8), 0, 0, 0);
        dirRow.addView(state, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        box.addView(dirRow);
        /* 状态行下面补一句操作说明，免得没人知道点名字能看名片 */
        TextView hintRow = Ui.tv(a, a.tr("点名字或头像看对方名片，点右边的按钮发称号",
                        "點名字或頭像看對方名片，點右邊的按鈕發稱號",
                        "Tap a name or avatar to open their card; tap the button to grant a title"),
                11, a.p.textSub);
        hintRow.setPadding(0, 0, 0, Ui.dp(a, 4));
        if (a.glass) GlassPages.legible(a, a.p, hintRow);
        box.addView(hintRow);
        if (a.glass) GlassPages.legible(a, a.p, state);

        /* 即时筛选：人一多翻起来费劲，按名字或 ID 直接缩小列表，不打乱原有分组 */
        LinearLayout findRow = Ui.row(a);
        findRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        findRow.setPadding(0, Ui.dp(a, 6), 0, Ui.dp(a, 6));
        findRow.setBackground(Ui.pressable(a, a.p, a.p.dark ? 0x14FFFFFF : 0x0A000000, 12f));
        findRow.setPadding(Ui.dp(a, 10), Ui.dp(a, 6), Ui.dp(a, 10), Ui.dp(a, 6));
        a.userSearch = a.input(a.userQuery, a.tr("搜名字或 ID", "搜名字或 ID", "Name or ID"));
        a.userSearch.setSingleLine(true);
        a.userSearch.setInputType(InputType.TYPE_CLASS_TEXT);
        a.userSearch.setTextSize(12.5f);
        try {
            a.userSearch.addTextChangedListener(new android.text.TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
                @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
                @Override public void afterTextChanged(android.text.Editable e) {
                    a.userQuery = e == null ? "" : e.toString().trim();
                    renderUsers(usersBox, lastUsers);
                    paintUserCount();
                }
            });
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MgmtUsersPanel"); }
        findRow.addView(a.userSearch, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final TextView onlyOn = a.pill(a.tr("只看在线", "只看線上", "Online only"), false);
        onlyOn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                a.userOnlyOnline = !a.userOnlyOnline;
                onlyOn.setTextColor(a.userOnlyOnline ? a.p.primary : a.p.textSub);
                onlyOn.setBackground(a.chipBg(a.userOnlyOnline));
                renderUsers(usersBox, lastUsers);
                paintUserCount();
            }
        });
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        olp.leftMargin = Ui.dp(a, 6);
        findRow.addView(onlyOn, olp);
        TextView clear = a.pill("×", false);
        clear.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                a.userQuery = "";
                if (a.userSearch != null) a.userSearch.setText("");
            }
        });
        LinearLayout.LayoutParams clp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp2.leftMargin = Ui.dp(a, 6);
        findRow.addView(clear, clp2);
        box.addView(findRow);

        a.userCountView = Ui.tv(a, "", 11, a.p.textSub);
        a.userCountView.setPadding(0, Ui.dp(a, 2), 0, Ui.dp(a, 2));
        if (a.glass) GlassPages.legible(a, a.p, a.userCountView);
        box.addView(a.userCountView);

        final LinearLayout list = Ui.col(a);
        usersBox = list;
        box.addView(list);
        a.col.addView(box);
        a.col.addView(Ui.spacer(a, 12));

        final Runnable[] load = new Runnable[1];
        load[0] = new Runnable() {
            @Override public void run() {
                refresh.setEnabled(false);
                a.setSpinText(state, a.tr("正在读目录（Gitee 优先）…", "正在讀目錄（Gitee 優先）…",
                        "Reading directory (Gitee first)…"));
                /* 管理层不用手动选来源，但必须按「Gitee → 云端 → GitHub」试：
                   国内网络里 Gitee 最稳，云端常常连不上；三家都不通才报错。 */
                CloudCard.listUsersAuto(a, 0, new CloudCard.ListAuto() {
                    @Override public void ok(final JSONArray users, final String src) {
                        a.runOnUiThread(new Runnable() {
                            @Override public void run() {
                                refresh.setEnabled(true);
                                renderUsers(list, users);
                                a.refreshCounts(users);
                                a.setSpinText(state, a.tr("共 ", "共 ", "") + a.aliveCount(users)
                                        + a.tr(" 位 · 来源 ", " 位 · 來源 ", " people · from ") + src
                                        + a.tr("（已跟本机快照合并）", "（已跟本機快照合併）",
                                        " (merged with the local snapshot)"));
                            }
                        });
                    }
                    @Override public void fail(final String msg) {
                        a.runOnUiThread(new Runnable() {
                            @Override public void run() {
                                refresh.setEnabled(true);
                                a.setSpinText(state, a.tr("Gitee、云端、GitHub 都没读到：", "Gitee、雲端、GitHub 都沒讀到：",
                                        "Gitee, cloud and GitHub all failed: ") + msg);
                                JSONArray cache = CloudCard.loadUserCache(a);
                                renderUsers(list, cache);
                                a.refreshCounts(cache);
                            }
                        });
                    }
                    @Override public void status(final String text, final int kind) {
                        a.runOnUiThread(new Runnable() {
                            @Override public void run() {
                                if (text != null && text.length() > 0 && state != null) a.setSpinText(state, text);
                            }
                        });
                    }
                });
            }
        };
        refresh.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { load[0].run(); }
        });

        /* 先拿本机快照铺一遍，不用等网络 */
        renderUsers(list, CloudCard.loadUserCache(a));
        /* 云端那一轮晚半秒再起：刚进来的头一屏留给滑动，别让握手和解析跟手指抢主线程 */
        new android.os.Handler(a.getMainLooper()).postDelayed(new Runnable() {
            @Override public void run() {
                try { if (load[0] != null && !a.isFinishing()) load[0].run(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MgmtUsersPanel"); }
            }
        }, 600L);
    }

    /** 批量发称号：勾人 + 填一条称号，一次发完；失败的单独列出来。 */
    private void batchTitle() {
        final JSONArray all = lastUsers == null ? CloudCard.loadUserCache(a) : lastUsers;
        if (all == null || all.length() == 0) {
            Toast.makeText(a, a.tr("还没有用户可发", "還沒有使用者可發", "No users yet"), Toast.LENGTH_SHORT).show();
            return;
        }
        final android.app.Dialog[] hold = new android.app.Dialog[1];
        LinearLayout body = Sheet.body(a, a.p);
        body.addView(Sheet.title(a, a.p, a.tr("批量发称号", "批量發稱號", "Grant in bulk")));
        body.addView(Sheet.note(a, a.p, a.tr("勾上要给称号的人，填一条称号，一次发完。原来有称号的会被这条替换。",
                "勾上要給稱號的人，填一條稱號，一次發完。原來有稱號的會被這條替換。",
                "Tick who gets it, type one title, send once. Existing titles are replaced.")));

        final java.util.List<String> ids = new java.util.ArrayList<String>();
        final java.util.List<android.widget.CheckBox> boxes = new java.util.ArrayList<android.widget.CheckBox>();
        LinearLayout scrollWrap = Ui.col(a);
        android.widget.ScrollView sv = new android.widget.ScrollView(a);
        sv.setVerticalScrollBarEnabled(false);
        for (int i = 0; i < all.length(); i++) {
            JSONObject o = all.optJSONObject(i);
            if (o == null) continue;
            final String id = o.optString("id", "");
            if (id.length() == 0) continue;
            /* 已注销 / 已清干净的号不再出现在批量名单里 */
            if (o.optInt("kl", 0) == 1 || o.optInt("tomb", 0) == 1 || o.optInt("del", 0) == 1) continue;
            String n = o.optString("n", "");
            if (n.length() == 0 || n.equals(id)) n = id;
            android.widget.CheckBox cb = new android.widget.CheckBox(a);
            cb.setText(n + "  ·  " + id);
            cb.setTextSize(12);
            cb.setTextColor(a.p.text);
            try { cb.setButtonTintList(android.content.res.ColorStateList.valueOf(a.p.primary)); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MgmtUsersPanel"); }
            scrollWrap.addView(cb);
            ids.add(id);
            boxes.add(cb);
        }
        sv.addView(scrollWrap);
        body.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(a, 210)));

        final EditText field = a.input("", a.tr("称号，比如「官方」", "稱號，比如「官方」", "Title, e.g. 官方"));
        field.setSingleLine(true);
        body.addView(field, a.wrapLp());

        /* 批量发也支持有效期：一次给一批人同一个到期时间 */
        final long[] bExp = new long[]{0L};
        FlowLayout bExpRow = new FlowLayout(a, Ui.dp(a, 8), Ui.dp(a, 8));
        bExpRow.setPadding(0, Ui.dp(a, 8), 0, 0);
        final long[] bDays = new long[]{0L, 7L, 30L, 90L};
        final String[] bNames = {a.tr("永久", "永久", "Forever"), a.tr("7 天", "7 天", "7 days"),
                a.tr("30 天", "30 天", "30 days"), a.tr("90 天", "90 天", "90 days")};
        final java.util.List<TextView> bChips = new java.util.ArrayList<TextView>();
        for (int i = 0; i < bDays.length; i++) {
            final int bi = i;
            TextView c = a.pill(bi == 0 ? "✓ " + bNames[bi] : bNames[bi], bi == 0);
            c.setTextSize(11f);
            c.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    bExp[0] = bDays[bi] == 0L ? 0L : System.currentTimeMillis() + bDays[bi] * 86400000L;
                    for (int k = 0; k < bChips.size(); k++) {
                        bChips.get(k).setText(k == bi ? "✓ " + bNames[k] : bNames[k]);
                    }
                }
            });
            bChips.add(c);
            bExpRow.addView(c);
        }
        body.addView(bExpRow);

        final TextView out = Ui.tv(a, "", 11.5f, a.p.textSub);
        out.setPadding(0, Ui.dp(a, 8), 0, 0);
        body.addView(out);

        LinearLayout btns = Ui.row(a);
        btns.setGravity(Gravity.CENTER_VERTICAL);
        TextView send = a.pill(a.tr("发给勾选的人", "發給勾選的人", "Send to ticked"), true);
        send.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String t = com.clearblue.furrygamehub.data.TitleStore.clean(
                        field.getText() == null ? "" : field.getText().toString());
                if (t.length() == 0) {
                    Toast.makeText(a, a.tr("先填一条称号", "先填一條稱號", "Type a title first"),
                            Toast.LENGTH_SHORT).show();
                    return;
                }
                int picked = 0;
                final java.util.List<String> targets = new java.util.ArrayList<String>();
                for (int i = 0; i < boxes.size(); i++) {
                    if (boxes.get(i).isChecked()) {
                        picked++;
                        targets.add(ids.get(i));
                    }
                }
                if (picked == 0) {
                    Toast.makeText(a, a.tr("至少勾一个人", "至少勾一個人", "Tick at least one person"),
                            Toast.LENGTH_SHORT).show();
                    return;
                }
                out.setText(a.tr("正在发…", "正在發…", "Sending…"));
                final int[] def = a.lastLook(a);
                final int[] done = new int[]{0};
                final int[] bad = new int[]{0};
                for (final String id : targets) {
                    final String one = id;
                    try {
                        com.clearblue.furrygamehub.data.TitleStore.put(a, id, t, def, bExp[0]);
                    } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MgmtUsersPanel"); }
                    CloudCard.publishTitle(a, id, t, def, bExp[0], new CloudCard.Done() {
                        @Override public void ok(String m) {
                            Audit.note(a, Audit.GRANT, one,
                                    a.tr("批量发放 · 称号=", "批量發放 · 稱號=", "Batch · title=") + t
                                            + " · " + TitleLook.pack(def));
                            tickOne(true);
                        }
                        @Override public void fail(String m) { tickOne(false); }

                        private void tickOne(boolean good) {
                            synchronized (done) {
                                done[0]++;
                                if (!good) bad[0]++;
                                final String txt = a.tr("已发 ", "已發 ", "Sent ") + done[0] + "/" + targets.size()
                                        + (bad[0] > 0 ? a.tr("，失败 ", "，失敗 ", ", failed ") + bad[0] : "");
                                a.runOnUiThread(new Runnable() {
                                    @Override public void run() {
                                        out.setText(txt);
                                        if (done[0] == targets.size()) refreshUsers();
                                    }
                                });
                            }
                            if (!good) {
                                a.runOnUiThread(new Runnable() {
                                    @Override public void run() {
                                        if (out.getText().toString().indexOf(one) < 0) {
                                            out.setText(out.getText() + a.tr(" · ", " · ", " · ") + one);
                                        }
                                    }
                                });
                            }
                        }
                    });
                }
            }
        });
        btns.addView(send);
        btns.addView(Ui.hspacer(a, 8));
        /* 批量撤销：勾谁撤谁，不用一个一个点 */
        TextView revokeSel = a.pill(a.tr("撤销勾选的人", "撤銷勾選的人", "Revoke ticked"), false);
        revokeSel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                final java.util.List<String> targets = new java.util.ArrayList<String>();
                for (int i = 0; i < boxes.size(); i++) {
                    if (boxes.get(i).isChecked()) targets.add(ids.get(i));
                }
                if (targets.isEmpty()) {
                    Toast.makeText(a, a.tr("至少勾一个人", "至少勾一個人", "Tick at least one person"),
                            Toast.LENGTH_SHORT).show();
                    return;
                }
                revokeSel.setEnabled(false);
                out.setText(a.tr("正在撤销…", "正在撤銷…", "Revoking…"));
                /* 逐个发要等云端回调，放在后台线程串着走；主线程只负责改字，不然勾十个人界面就冻住 */
                final java.util.List<String> seq = new java.util.ArrayList<String>(targets);
                Bg.run("mgmt", new Runnable() {
                    @Override public void run() {
                        int bad = 0;
                        for (int n = 0; n < seq.size(); n++) {
                            final String one = seq.get(n);
                            try { TitleStore.forget(a, one); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MgmtUsersPanel"); }
                            final Object lock = new Object();
                            final boolean[] ok = new boolean[]{false};
                            final String[] msg = new String[]{""};
                            CloudCard.publishTitle(a, one, "", new CloudCard.Done() {
                                @Override public void ok(String m) { synchronized (lock) { ok[0] = true; lock.notifyAll(); } }
                                @Override public void fail(String m) { synchronized (lock) { msg[0] = m; lock.notifyAll(); } }
                            });
                            synchronized (lock) {
                                try { lock.wait(10000L); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MgmtUsersPanel"); }
                            }
                            final boolean good = ok[0];
                            if (!good) bad++;
                            final int num = n + 1;
                            final int badNow = bad;
                            final boolean last = (num == seq.size());
                            a.runOnUiThread(new Runnable() {
                                @Override public void run() {
                                    String txt = a.tr("已撤 ", "已撤 ", "Revoked ") + num + "/" + seq.size()
                                            + (badNow > 0 ? a.tr("，失败 ", "，失敗 ", ", failed ") + badNow : "");
                                    if (!good) txt = txt + a.tr(" · ", " · ", " · ") + one;
                                    out.setText(txt);
                                    if (good) {
                                        Audit.note(a, Audit.REVOKE, one,
                                                a.tr("批量撤销 · 空载荷", "批量撤銷 · 空載荷", "Batch revoke · empty payload"));
                                    } else {
                                        Audit.note(a, Audit.REVOKE, one,
                                                a.tr("批量撤销失败 · 云端没回应", "批量撤銷失敗 · 雲端沒回應",
                                                        "Batch revoke failed · cloud silent"));
                                    }
                                    if (last) {
                                        revokeSel.setEnabled(true);
                                        refreshUsers();
                                    }
                                }
                            });
                        }
                    }
                });
            }
        });
        btns.addView(revokeSel);
        btns.addView(Ui.hspacer(a, 8));
        TextView close = a.pill(a.tr("关闭", "關閉", "Close"), false);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (hold[0] != null) hold[0].dismiss();
            }
        });
        btns.addView(close);
        body.addView(btns);
        hold[0] = Sheet.show(a, a.p, body);
    }

    private LinearLayout usersBox;
    private JSONArray lastUsers;
    /** 上次画出来的目录指纹：五分钟定时器回来时目录没变就不重画，省掉一批头像解码。 */
    private long lastUsersSig = Long.MIN_VALUE;

    /** 发完称号就地重画这一块，不整页 recreate：不然往下翻着给人发称号会一次次弹回顶部。 */
    /** 上次重建名单的时间：焦点回来、云端回调、定时器可能同时到，别连着画好几遍。 */
    private long lastUsersPaintAt;

    private void refreshUsers() {
        if (usersBox == null) return;
        if (usersSig(lastUsers) == lastUsersSig) return;
        long now = android.os.SystemClock.uptimeMillis();
        /* 800ms 内已经画过就不再画：名单重建要解码头像，连着来几次就是明显掉帧 */
        if (now - lastUsersPaintAt < 800L) return;
        lastUsersPaintAt = now;
        renderUsers(usersBox, lastUsers);
    }

    private static long usersSig(JSONArray users) {
        long sig = 17;
        for (int i = 0; users != null && i < users.length(); i++) {
            JSONObject o = users.optJSONObject(i);
            if (o == null) continue;
            sig = sig * 31 + o.optLong("at", 0L);
            sig = sig * 31 + o.optInt("kl", 0) + o.optInt("tomb", 0);
            sig = sig * 31 + o.optString("ti", "").hashCode();
        }
        return sig;
    }

    /** 筛选结果数量：让人一眼知道「筛掉了几个」，而不是以为列表坏了。 */
    private void paintUserCount() {
        if (a.userCountView == null) return;
        int total = 0, shown = 0;
        String q = a.userQuery == null ? "" : a.userQuery.toLowerCase(java.util.Locale.ROOT);
        for (int i = 0; lastUsers != null && i < lastUsers.length(); i++) {
            JSONObject o = lastUsers.optJSONObject(i);
            if (o == null || o.optString("id", "").length() == 0) continue;
            if (o.optInt("del", 0) == 1) continue;
            if (o.optInt("kl", 0) == 1 || o.optInt("tomb", 0) == 1) continue;
            total++;
            boolean hit = q.length() == 0 || o.optString("n", "").toLowerCase(java.util.Locale.ROOT).contains(q)
                    || o.optString("id", "").toLowerCase(java.util.Locale.ROOT).contains(q);
            if (hit && a.userOnlyOnline) hit = com.clearblue.furrygamehub.data.Online.isOnline(a, o.optString("id", ""));
            if (hit) shown++;
        }
        a.userCountView.setText(q.length() == 0
                ? a.tr("共 ", "共 ", "") + total + a.tr(" 位", " 位", " people")
                : a.tr("筛选出 ", "篩選出 ", "") + shown + a.tr(" / 共 ", " / 共 ", " of ") + total
                  + a.tr(" 位", " 位", " people"));
    }

    private void renderUsers(LinearLayout list, JSONArray users) {
        list.removeAllViews();
        lastUsers = users;
        lastUsersSig = usersSig(users);
        if (users == null || users.length() == 0) {
            TextView empty = Ui.tv(a, a.tr("还没有人上传过名片", "還沒有人上傳過名片", "Nobody has published a card yet"),
                    12, a.p.textSub);
            empty.setPadding(0, Ui.dp(a, 6), 0, Ui.dp(a, 4));
            list.addView(empty);
            return;
        }
        java.util.List<JSONObject> rows = new java.util.ArrayList<JSONObject>();
        String q = a.userQuery == null ? "" : a.userQuery.toLowerCase(java.util.Locale.ROOT);
        for (int i = 0; i < users.length(); i++) {
            JSONObject o = users.optJSONObject(i);
            if (o == null || o.optString("id", "").length() == 0) continue;
            /* del=1：管理层已经清干净的号，列表里不再出现 */
            if (o.optInt("del", 0) == 1) continue;
            /* 已注销的号只在「已注销用户」页里处理，普通用户列表不再混进来 */
            if (o.optInt("kl", 0) == 1 || o.optInt("tomb", 0) == 1) continue;
            if (q.length() > 0) {
                String n0 = o.optString("n", "");
                if (!n0.toLowerCase(java.util.Locale.ROOT).contains(q)
                        && !o.optString("id", "").toLowerCase(java.util.Locale.ROOT).contains(q)) continue;
            }
            if (a.userOnlyOnline && !com.clearblue.furrygamehub.data.Online.isOnline(a, o.optString("id", ""))) continue;
            rows.add(o);
        }
        paintUserCount();
        java.util.Collections.sort(rows, new java.util.Comparator<JSONObject>() {
            @Override public int compare(JSONObject x, JSONObject y) {
                long a = x.optLong("at", 0L), b = y.optLong("at", 0L);
                return a == b ? 0 : (a < b ? 1 : -1);
            }
        });
        final int totalRows = rows.size();
        pendingRowsList = rows;
        pendingList = list;
        pendingCursor = 0;
        pendingSplit = totalRows > 40;
        pendingView = null;
        /* 超过 40 人时分批挂行：一次往主线程塞三百个 View、每行还要解头像，那几百毫秒空白
           在手上就是「点了一下没反应」。分批时底部显示进度，不会看见空列表。 */
        if (pendingSplit) {
            pendingView = Ui.tv(a, "", 11, a.p.textSub);
            pendingView.setPadding(0, Ui.dp(a, 6), 0, Ui.dp(a, 6));
            list.addView(pendingView);
        }
        renderStep();
    }

    private java.util.List<JSONObject> pendingRowsList;
    private LinearLayout pendingList;
    private int pendingCursor;
    private boolean pendingSplit;
    private TextView pendingView;

    /** 分批把用户行挂到列表里，每批 10 行、间隔 12ms，让主线程能喘口气。 */
    private void renderStep() {
        if (a.isFinishing() || pendingList == null || pendingRowsList == null) return;
        final java.util.List<JSONObject> rows = pendingRowsList;
        int totalRows = rows.size();
        int end = pendingSplit ? Math.min(pendingCursor + 10, totalRows) : totalRows;
        for (int i = pendingCursor; i < end; i++) {
                JSONObject o = rows.get(i);
                final String id = o.optString("id", "");
                if (i > 0) pendingList.addView(a.divider());
                String name = o.optString("n", "");
                if (name.length() == 0 || name.equals(id)) name = id;
                /* 目录里那一条是云端真身：撤销之后 ti 会被删掉，这里要优先听它的 */
                String local = TitleStore.indexTi(o);
                if (local.length() == 0) local = TitleStore.get(a, id);
                String ti = local.length() > 0 ? local : TitleStore.remote(a, id);
                int[] look;
                if (local.length() > 0) look = TitleStore.style(a, id);
                else if (ti.length() > 0) look = TitleStore.remoteStyle(a, id);
                else {
                    ti = TitleStore.indexTi(o);
                    look = TitleLook.unpack(o.optString("ts", ""));
                }

                LinearLayout r = Ui.row(a);
                r.setGravity(Gravity.CENTER_VERTICAL);
                r.setPadding(Ui.dp(a, 6), Ui.dp(a, 8), Ui.dp(a, 6), Ui.dp(a, 8));
                if (ti.length() == 0) look = TitleLook.plain();
                /* 整行可点、按下有底色变化：以前只有名字和头像能点，点空白没反应 */
                if (a.glass && rows.size() <= 40) r.setBackground(GlassStyle.row(a, a.p.primary));
                else {
                    int tint = SpringStyle.on(a) ? 0x22C08A2E : (a.p.dark ? 0x26FFFFFF : 0x1A16B98C);
                    r.setBackground(Ui.pressTint(a, 12f, tint));
                }
                r.setClickable(true);
                r.setFocusable(true);
                int px = Ui.dp(a, 50);
                ImageView av = new ImageView(a);
                Bitmap bmp = a.decodeAvatar(o.optString("a", ""));
                Bitmap base = bmp != null ? bmp
                        : com.clearblue.furrygamehub.ui.DefaultAvatar.bitmap(px,
                        com.clearblue.furrygamehub.ui.DefaultAvatar.tintFor(id));
                av.setImageBitmap(TitleLook.avatar(base, px, look, ti.length() > 0));
                r.addView(av, new LinearLayout.LayoutParams(px, px));
                r.addView(Ui.hspacer(a, 10));

                LinearLayout box2 = Ui.col(a);
                LinearLayout nameRow = Ui.row(a);
                nameRow.setGravity(Gravity.CENTER_VERTICAL);
                View onDot = com.clearblue.furrygamehub.data.Online.dot(a,
                        com.clearblue.furrygamehub.data.Online.isOnline(a, id));
                nameRow.addView(onDot);
                nameRow.addView(Ui.hspacer(a, 5));
                TextView n = Ui.tv(a, name, 14, a.p.text, true);
                n.setSingleLine(true);
                n.setEllipsize(TextUtils.TruncateAt.END);
                String day = a.dateOf(o.optLong("at", 0L));
                String killed = o.optInt("kl", 0) == 1
                        ? a.tr(" · 已注销，资料待清", " · 已註銷，資料待清", " · revoked, data pending") : "";
                TextView sub = Ui.tv(a, id + (day.length() > 0 ? " · " + day : "") + killed, 10.5f, a.p.textSub);
                sub.setPadding(0, Ui.dp(a, 2), 0, 0);
                if (a.glass) {
                    GlassPages.legible(a, a.p, n);
                    GlassPages.legible(a, a.p, sub);
                }
                n.setMaxWidth((int) (a.getResources().getDisplayMetrics().widthPixels * 0.46f));
                nameRow.addView(n, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                if (ti.length() > 0) {
                    nameRow.addView(Ui.hspacer(a, 6));
                    nameRow.addView(TitleLook.chip(a, a.p, ti, look));
                }
                box2.addView(nameRow);
                box2.addView(sub);
                /* 点名字/头像看对方名片（没发布过名片的那页会自己写「没有这个 ID 的名片」） */
                View.OnClickListener peek = new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        a.userSheet(id, o);
                    }
                };
                box2.setOnClickListener(peek);
                av.setOnClickListener(peek);
                r.setOnClickListener(peek);
                r.addView(box2, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                TextView b = a.pill(ti.length() > 0 ? a.tr("改称号", "改稱號", "Title") : a.tr("发称号", "發稱號", "Grant"),
                        ti.length() == 0);
                b.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { a.titleSheet(id); }
                });
                r.addView(b);
                TextView plus = a.pill("＋", false);
                plus.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { a.titleSheet(id, true); }
                });
                LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                plp.leftMargin = Ui.dp(a, 6);
                r.addView(plus, plp);
                pendingList.addView(r);
        
                
        }
        pendingCursor = end;
        if (pendingCursor < totalRows) {
            if (pendingView != null) {
                pendingView.setText(a.tr("正在铺开名单 ", "正在展開名單 ", "Loading ")
                        + pendingCursor + "/" + totalRows);
            }
            Bg.later(new Runnable() {
                @Override public void run() { renderStep(); }
            }, 12);
        } else {
            if (pendingView != null && pendingList != null) {
                try { pendingList.removeView(pendingView); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MgmtUsersPanel"); }
            }
            pendingView = null;
            pendingList = null;
            pendingRowsList = null;
        }
    }
}
