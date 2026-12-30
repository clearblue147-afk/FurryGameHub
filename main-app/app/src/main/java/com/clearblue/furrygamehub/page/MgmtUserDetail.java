package com.clearblue.furrygamehub.page;

import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import com.clearblue.furrygamehub.data.CloudCard;
import com.clearblue.furrygamehub.core.Bg;
import com.clearblue.furrygamehub.data.Stats;
import com.clearblue.furrygamehub.data.Online;
import com.clearblue.furrygamehub.data.Kill;
import com.clearblue.furrygamehub.data.Audit;
import com.clearblue.furrygamehub.data.Mgmt;
import com.clearblue.furrygamehub.data.TitleStore;
import com.clearblue.furrygamehub.ui.Sheet;
import com.clearblue.furrygamehub.ui.Spin;
import com.clearblue.furrygamehub.ui.Ui;

/**
 * 管理层「用户详情」：本机看得到的东西整合成一张卡，进名片只是其中一个按钮；
 * 注销账号与激活文件校验也在这里，激活文件不做缓存，每次都让管理层亲手点一次。
 */
final class MgmtUserDetail {

    private final MgmtActivity a;

    MgmtUserDetail(MgmtActivity a) {
        this.a = a;
    }

    /** 用户详情：本机看得到的东西整合在一张卡里，进名片只是其中一个按钮。 */
    void userSheet(final String id, final JSONObject o) {
        final android.app.Dialog[] hold = new android.app.Dialog[1];
        android.widget.ScrollView scroll = new android.widget.ScrollView(a);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout body = a.card();
        body.setPadding(Ui.dp(a, 18), Ui.dp(a, 18), Ui.dp(a, 18), Ui.dp(a, 18));

        String name = o.optString("n", "");
        if (name.length() == 0 || name.equals(id)) name = id;
        body.addView(Ui.tv(a, name, 17, a.p.text, true));
        body.addView(Ui.tv(a, id, 11.5f, a.p.textSub));
        body.addView(a.divider());

        /* 详情页也听云端：列表对象里带着目录的 ti，撤销过就是空 */
        String ti = TitleStore.indexTi(o);
        if (ti.length() == 0) ti = TitleStore.get(a, id);
        if (ti.length() == 0) ti = TitleStore.remote(a, id);
        if (ti.length() == 0) ti = TitleStore.indexTi(o);
        body.addView(infoRow(a.tr("称号", "稱號", "Title"), ti.length() == 0 ? a.tr("无", "無", "none") : ti));
        long tex = TitleStore.exp(a, id);
        if (tex <= 0L) tex = TitleStore.remoteExp(a, id);
        if (ti.length() > 0) {
            body.addView(infoRow(a.tr("称号到期", "稱號到期", "Title expires"),
                    tex > 0L ? com.clearblue.furrygamehub.data.When.stamp(tex) : a.tr("永久", "永久", "never")));
        }
        body.addView(infoRow(a.tr("名片上传", "名片上傳", "Card uploaded"), a.dateOf(o.optLong("at", 0L))));
        body.addView(infoRow(a.tr("最近在线", "最近在線", "Last seen"),
                Online.isOnline(a, id) ? a.tr("此刻在线", "此刻在線", "online now")
                        : (Online.lastSeen(a, id) <= 0 ? a.tr("不知道", "不知道", "unknown")
                        : a.dateOf(Online.lastSeen(a, id)))));
        body.addView(infoRow(a.tr("收藏", "收藏", "Favourites"), String.valueOf(o.optInt("r", 0))));
        body.addView(infoRow(a.tr("推荐", "推薦", "Recommendations"), String.valueOf(o.optInt("rg", 0))));
        body.addView(infoRow(a.tr("精选照片", "精選照片", "Highlights"),
                (o.optInt("ph", 0) > 0 || o.optInt("phn", 0) > 0 ? a.tr("已开启", "已開啟", "on") : a.tr("未开启", "未開啟", "off"))
                        + " · " + o.optInt("phn", 0) + a.tr(" 张", " 張", " photos")));
        body.addView(infoRow(a.tr("本机下载/安装", "本機下載/安裝", "Local downloads/installs"),
                Stats.localDlc(a, id) + " / " + Stats.localInst(a, id)));

        body.addView(Ui.spacer(a, 12));
        LinearLayout btns = Ui.row(a);
        btns.setGravity(Gravity.CENTER_VERTICAL);
        TextView cardBtn = a.pill(a.tr("看名片", "看名片", "Open card"), true);
        cardBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (hold[0] != null) hold[0].dismiss();
                CloudCardActivity.open(a, id);
            }
        });
        btns.addView(cardBtn);
        btns.addView(Ui.hspacer(a, 8));
        TextView tiBtn = a.pill(a.tr("发称号", "發稱號", "Grant title"), false);
        tiBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (hold[0] != null) hold[0].dismiss();
                a.titleSheet(id);
            }
        });
        btns.addView(tiBtn);
        btns.addView(Ui.hspacer(a, 8));
        TextView copyBtn = a.pill(a.tr("复制 ID", "複製 ID", "Copy ID"), false);
        copyBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                ((android.app.Activity) a).getSystemService(android.content.Context.CLIPBOARD_SERVICE);
                android.content.ClipboardManager cm = (android.content.ClipboardManager)
                        a.getSystemService(android.content.Context.CLIPBOARD_SERVICE);
                cm.setPrimaryClip(android.content.ClipData.newPlainText("id", id));
                copyBtn.setText(a.tr("已复制", "已複製", "Copied"));
            }
        });
        btns.addView(copyBtn);
        body.addView(btns);

        body.addView(Ui.spacer(a, 12));
        final TextView killBtn = a.pill(a.tr("注销这个账号", "註銷這個帳號", "Revoke a account"), false);
        killBtn.setTextColor(0xFFFF5A5A);
        killBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (hold[0] != null) hold[0].dismiss();
                pickKeyForKill(id);
            }
        });
        body.addView(killBtn);
        body.addView(Ui.tv(a, a.tr("只有管理层能用；每次注销都要重新挑一遍激活文件验证。注销后对方打开软件会看到「你的账号已注销，请重新注册登录」。",
                        "只有管理層能用；每次註銷都要重新挑一遍啟用檔案驗證。註銷後對方開啟軟體會看到「你的帳號已註銷，請重新註冊登入」。",
                        "Management only, and it asks for the activation file every time. The other side is told the account was revoked and must register again."),
                10.5f, a.p.textSub));

        body.addView(Ui.spacer(a, 10));
        TextView close = a.pill(a.tr("关闭", "關閉", "Close"), false);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (hold[0] != null) hold[0].dismiss(); }
        });
        body.addView(close);

        scroll.addView(body);
        hold[0] = Sheet.show(a, a.p, scroll);
    }

    void tip(String text) {
        Toast.makeText(a, text, Toast.LENGTH_SHORT).show();
    }

    /** 选激活文件：不做缓存，每次都让管理层亲手点一次。 */
    void pickKeyForKill(final String id) {
        a.killWaiting = id;
        try {
            android.content.Intent it = new android.content.Intent(android.content.Intent.ACTION_GET_CONTENT);
            it.setType("*/*");
            it.addCategory(android.content.Intent.CATEGORY_OPENABLE);
            a.startActivityForResult(android.content.Intent.createChooser(it,
                    a.tr("选择管理层激活文件", "選擇管理層啟用檔案", "Pick the management key")), a.REQ_KILL_KEY);
        } catch (Throwable t) {
            tip(a.tr("这台设备没有文件选择器", "這台裝置沒有檔案選擇器", "No file picker on a device"));
        }
    }

    /** 文件选完回来接着走：Activity 的 onActivityResult 收到 a.REQ_KILL_KEY 就转到这里。 */
    void onKeyPicked(int res, android.content.Intent data) {
        final String id = a.killWaiting;
        a.killWaiting = null;
        if (res != a.RESULT_OK || data == null || data.getData() == null || id == null) return;
        byte[] bytes = null;
        java.io.InputStream in = null;
        try {
            in = a.getContentResolver().openInputStream(data.getData());
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                if (out.size() > 4 * 1024 * 1024) break;
            }
            bytes = out.toByteArray();
        } catch (Throwable ignored) {
            bytes = null;
        } finally {
            if (in != null) try { in.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MgmtUserDetail"); }
        }
        if (bytes == null || bytes.length == 0) {
            tip(a.tr("文件读不出来，换一个再试", "檔案讀不出來，換一個再試", "Could not read the file; try another"));
            return;
        }
        final byte[] fileBytes = bytes;
        String key = Mgmt.read(bytes);
        if (key == null) {
            /* v1/v2 已整代作废：认出是旧文件就直说是哪一种，别让人反复来回试 */
            String head = "";
            try { head = new String(bytes, "UTF-8").trim(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MgmtUserDetail"); }
            boolean oldV2 = head.startsWith(Mgmt.V2_HEAD);
            boolean oldV1 = head.contains(Mgmt.V1_MARK);
            if (oldV2 || oldV1) {
                tip(a.tr("这是旧版激活文件，已经作废了；用新发的这份（第一行是 FGH-MGMT-3）重新激活一次就行，数据不动",
                        "這是舊版啟用檔案，已經作廢了；用新發的這份（第一行是 FGH-MGMT-3）重新啟用一次就行，資料不動",
                        "That is an older key file and has been retired. Activate once with the new file "
                                + "(first line FGH-MGMT-3); your data is untouched."));
            } else {
                tip(a.tr("这不是有效的管理层激活文件", "這不是有效的管理層啟用檔案",
                        "That is not a valid management key file"));
            }
            return;
        }
        if (!Mgmt.on(a)) {
            tip(a.tr("本机管理层还没激活过，先去设置里激活", "本機管理層還沒啟用過，先去設定裡啟用",
                    "Activate the management layer in Settings first"));
            return;
        }
        if (!key.equals(Mgmt.key(a))) {
            /* 换了一把密钥：允许用它重新激活，但要说清楚会顶掉本机原来那串 */
            final String nk = key;
            LinearLayout box = Sheet.body(a, a.p);
            box.addView(Sheet.title(a, a.p, a.tr("这份文件的密钥跟本机不一样",
                    "這份檔案的密鑰跟本機不一樣", "This key differs from the device's")));
            box.addView(Sheet.note(a, a.p, a.tr(
                    "选「换成这把」就把它设为本机的管理层密钥，原来的那串作废；这一步只是重新激活，不会删任何数据。",
                    "選「換成這把」就把它設為本機的管理層密鑰，原來的那串作廢；這一步只是重新啟用，不會刪任何資料。",
                    "Choose to replace it: a key becomes the device's management key and the old one stops working. "
                            + "No data is deleted.")));
            LinearLayout go = Sheet.row(a, a.p, a.tr("换成这把并继续", "換成這把並繼續", "Replace and continue"),
                    null, a.p.primary);
            go.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Sheet.dismissTop(a);
                    if (Mgmt.activate(a, fileBytes)) {
                        refreshKeyLine();
                        confirmKill(id);
                    } else {
                        tip(a.tr("换不了，文件可能被改过", "換不了，檔案可能被改過", "Could not switch; the file may be altered"));
                    }
                }
            });
            box.addView(go);
            LinearLayout cancel = Sheet.row(a, a.p, a.tr("算了", "算了", "Cancel"), null, a.p.textSub);
            cancel.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { Sheet.dismissTop(a); }
            });
            box.addView(cancel);
            Sheet.show(a, a.p, box);
            return;
        }
        confirmKill(id);
    }

    /** 换完密钥把页头那行掩码刷新一下（整页重建，管理层页重建代价可接受）。 */
    void refreshKeyLine() {
        try { a.recreate(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MgmtUserDetail"); }
    }

    void confirmKill(final String id) {
        LinearLayout body = a.card();
        body.setPadding(Ui.dp(a, 18), Ui.dp(a, 18), Ui.dp(a, 18), Ui.dp(a, 18));
        body.addView(Ui.tv(a, a.tr("确认注销 " + id + " ？", "確認註銷 " + id + " ？",
                "Revoke " + id + "?"), 16, a.p.text, true));
        body.addView(Ui.tv(a, a.tr("注销后这个 ID 不能再上传；对方打开软件会被强制中断当前账号"
                        + "（有别的账号就切过去，没有就发一个新 ID 并清掉本机旧资料），并看到「你的账号已注销，请重新注册登录」。"
                        + "云端资料不会被删，会进「已注销用户」页等你手动清。这一步收不回来。",
                "註銷後這個 ID 不能再上傳，別人看它的名片會顯示已註銷；對方下次開啟軟體會看到「你的帳號已註銷，請重新註冊登入」。"
                        + "本機資料不會被刪。這一步做錯了只能讓對方重新註冊一個新 ID，收不回來。",
                        "After a the ID cannot upload again and its card reads as revoked; the owner sees the revoked notice next launch."
                                + " Local data is untouched. It cannot be undone — the person would need a new ID."),
                11.5f, a.p.textSub));
        final android.app.Dialog[] hold = new android.app.Dialog[1];
        LinearLayout row = Ui.row(a);
        row.setPadding(0, Ui.dp(a, 14), 0, 0);
        TextView no = a.pill(a.tr("取消", "取消", "Cancel"), false);
        no.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (hold[0] != null) hold[0].dismiss(); }
        });
        TextView yes = a.pillDanger(a.tr("确认注销", "確認註銷", "Revoke"));
        yes.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (hold[0] != null) hold[0].dismiss();
                /* 发云端标记要连好几台，先摆一个带转圈的等待层，别只丢一句 Toast */
                final android.app.Dialog[] wait = new android.app.Dialog[1];
                LinearLayout wb = Sheet.body(a, a.p);
                wb.addView(Sheet.title(a, a.p, a.tr("正在注销…", "正在註銷…", "Revoking…")));
                LinearLayout wr = Ui.row(a);
                wr.setGravity(Gravity.CENTER_VERTICAL);
                wr.addView(Spin.of(a, a.p, 18, Spin.colorOf(a, a.p)));
                wr.addView(Ui.hspacer(a, 8));
                wr.addView(Ui.tv(a, a.tr("正在把注销标记发到云端…", "正在把註銷標記發到雲端…",
                        "Sending the revoke flag…"), 12, a.p.textSub));
                wb.addView(wr);
                try {
                    wait[0] = Sheet.showUntracked(a, wb);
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
                    } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MgmtUserDetail"); }
                    wait[0].setCanceledOnTouchOutside(false);
                    wait[0].setCancelable(false);
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MgmtUserDetail"); }
                Bg.run("mgmt", new Runnable() {
                    @Override public void run() {
                        final String err = Kill.publish(a, id);
                        a.runOnUiThread(new Runnable() {
                            @Override public void run() {
                                if (wait[0] != null) { try { wait[0].dismiss(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MgmtUserDetail"); } }
                                if (err == null) {
                                    Kill.flag(a, id, true);
                                    Audit.note(a, Audit.KILL, id,
                                            a.tr("管理层注销 · 云端已回读确认", "管理層註銷 · 雲端已回讀確認",
                                                    "Management revoke · confirmed on the cloud"));
                                    /* 登记进「已注销用户」：资料先留着让管理层看得见，清不清由管理层决定 */
                                    Bg.run("mgmt", new Runnable() {
                                        @Override public void run() {
                                            try { com.clearblue.furrygamehub.data.Wipe.record(a, id); }
                                            catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MgmtUserDetail"); }
                                            try { CloudCard.markKilledIndex(a, id); }
                                            catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MgmtUserDetail"); }
                                            try { TitleStore.forget(a, id); }
                                            catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MgmtUserDetail"); }
                                        }
                                    });
                                    tip(a.tr("已发出，正在云端回读核对：" + id, "已發出，正在雲端回讀核對：" + id,
                                            "Sent, verifying against the cloud: " + id));
                                    verifyKill(id);
                                } else {
                                    tip(a.tr("没发出去：" + err + "；联网后再试一次",
                                            "沒發出去：" + err + "；聯網後再試一次",
                                            "Not delivered: " + err + " — retry when online"));
                                }
                            }
                        });
                    }
                });
            }
        });
        row.addView(no);
        row.addView(Ui.hspacer(a, 8));
        row.addView(yes);
        body.addView(row);
        android.widget.ScrollView sc = new android.widget.ScrollView(a);
        sc.setVerticalScrollBarEnabled(false);
        sc.addView(body);
        hold[0] = Sheet.show(a, a.p, sc);
    }

    /** 注销标记发出去之后立刻回读一次：只在界面上说「已注销」没用，要让管理层看到云端到底有没有。 */
    void verifyKill(final String id) {
        Bg.run("mgmt", new Runnable() {
            @Override public void run() {
                final boolean ok = Kill.read(a, id) != null;
                a.runOnUiThread(new Runnable() {
                    @Override public void run() {
                        tip(ok ? a.tr("云端回读：注销标记已在 · " + id + "（对方手机开着的话一分钟内会弹提示）",
                                        "雲端回讀：註銷標記已在 · " + id + "（對方手機開著的話一分鐘內會彈提示）",
                                        "Cloud reads back the revoke flag for " + id
                                                + " (the other phone shows the notice within a minute)")
                                : a.tr("云端回读：没读到注销标记 · " + id + "，多半是没连上服务器，联网后再点一次",
                                        "雲端回讀：沒讀到註銷標記 · " + id + "，多半是沒連上伺服器，聯網後再點一次",
                                        "Cloud does not read the revoke flag for " + id
                                                + " — likely offline; retry when connected"));
                    }
                });
            }
        });
    }

    View infoRow(String label, String value) {
        LinearLayout row = Ui.row(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, Ui.dp(a, 7), 0, Ui.dp(a, 7));
        TextView l = Ui.tv(a, label, 12, a.p.textSub);
        row.addView(l, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView r = Ui.tv(a, value == null ? "" : value, 12.5f, a.p.text, true);
        r.setSingleLine(true);
        r.setEllipsize(TextUtils.TruncateAt.END);
        r.setMaxWidth((int) (a.getResources().getDisplayMetrics().widthPixels * 0.55f));
        row.addView(r);
        return row;
    }
}
