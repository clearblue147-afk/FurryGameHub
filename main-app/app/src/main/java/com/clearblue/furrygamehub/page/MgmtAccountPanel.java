package com.clearblue.furrygamehub.page;

import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import android.view.Gravity;
import org.json.JSONArray;
import org.json.JSONObject;
import com.clearblue.furrygamehub.data.Account;
import com.clearblue.furrygamehub.data.ProfileStore;
import com.clearblue.furrygamehub.data.TitleStore;
import com.clearblue.furrygamehub.ui.GlassPages;
import com.clearblue.furrygamehub.ui.Sheet;
import com.clearblue.furrygamehub.ui.Ui;

/** 管理层「本机账号」与「按 ID 发称号」两块：账号行、当前账号标记、发称号入口。 */
final class MgmtAccountPanel {

    private final MgmtActivity a;

    MgmtAccountPanel(MgmtActivity a) {
        this.a = a;
    }

    void buildAccounts() {
        View mark = new View(a);
        a.anchor("account", mark);
        a.col.addView(mark);
        LinearLayout box = a.card();
        box.addView(a.sectionTitle(a.tr("本机账号", "本機帳號", "Accounts on a device")));
        TextView hint = Ui.tv(a, a.tr("可以给任意账号发称号；密码在这台设备上只存盐与哈希，管理层也读不出来。",
                "可以給任意帳號發稱號；密碼在這台裝置上只存鹽與雜湊，管理層也讀不出來。",
                "You can grant titles to any account. Passwords are stored only as salt + hash, unreadable even here."),
                11, a.p.textSub);
        hint.setPadding(0, Ui.dp(a, 2), 0, Ui.dp(a, 8));
        if (a.glass) GlassPages.legible(a, a.p, hint);
        box.addView(hint);

        String cur = ProfileStore.id(a);
        JSONArray all = Account.all(a);
        for (int i = 0; all != null && i < all.length(); i++) {
            JSONObject acct = all.optJSONObject(i);
            if (acct == null) continue;
            final String id = acct.optString("id", "");
            if (id.length() == 0) continue;
            if (i > 0) box.addView(a.divider());
            String name = acct.optString("n", "");
            if (name.length() == 0) name = id;
            box.addView(accountRow(id, name, id.equals(cur), acct.optLong("cre", acct.optLong("at", 0))));
        }
        a.col.addView(box);
        a.col.addView(Ui.spacer(a, 12));
    }

    View accountRow(final String id, String name, boolean isCur, long created) {
        LinearLayout row = Ui.row(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, Ui.dp(a, 9), 0, Ui.dp(a, 9));
        LinearLayout left = Ui.col(a);
        TextView n = Ui.tv(a, name + (isCur ? a.tr(" · 当前", " · 目前", " · current") : ""),
                13.5f, a.p.text, true);
        String ti = TitleStore.shown(a, id);
        TextView sub = Ui.tv(a, id + (ti.length() > 0 ? " · " + ti : "")
                        + (created > 0 ? " · " + com.clearblue.furrygamehub.data.When.stamp(created).substring(0, 10) : ""),
                11, a.p.textSub);
        sub.setPadding(0, Ui.dp(a, 2), 0, 0);
        if (a.glass) {
            GlassPages.legible(a, a.p, n);
            GlassPages.legible(a, a.p, sub);
        }
        LinearLayout nameLine = Ui.row(a);
        nameLine.setGravity(Gravity.CENTER_VERTICAL);
        nameLine.addView(com.clearblue.furrygamehub.data.Online.dot(a,
                com.clearblue.furrygamehub.data.Online.isOnline(a, id)));
        nameLine.addView(Ui.hspacer(a, 5));
        nameLine.addView(n);
        left.addView(nameLine);
        left.addView(sub);
        row.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView b = a.pill(ti.length() > 0 ? a.tr("改称号", "改稱號", "Title") : a.tr("发称号", "發稱號", "Grant"),
                ti.length() == 0);
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { a.titleSheet(id); }
        });
        row.addView(b);
        TextView plus = a.pill("＋", false);
        plus.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { a.titleSheet(id, true); }
        });
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.leftMargin = Ui.dp(a, 6);
        row.addView(plus, plp);
        return row;
    }

    /** 按 ID 发称号（本机没这个账号也行，等对方上传时就能对上）。 */
    void buildGrant() {
        View mark = new View(a);
        a.anchor("titles", mark);
        a.col.addView(mark);
        LinearLayout box = a.card();
        box.addView(a.sectionTitle(a.tr("按 ID 发称号", "按 ID 發稱號", "Grant by ID")));
        final EditText idIn = a.input("", a.tr("对方用户 ID", "對方使用者 ID", "Their user ID"));
        idIn.setSingleLine(true);
        box.addView(idIn, a.wrapLp());
        TextView go = a.pill(a.tr("按这个 ID 发称号", "按這個 ID 發稱號", "Grant to a ID"), true);
        LinearLayout r = Ui.row(a);
        r.setPadding(0, Ui.dp(a, 10), 0, 0);
        r.addView(go);
        box.addView(r);
        go.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String id = idIn.getText() == null ? "" : idIn.getText().toString().trim()
                        .replace(" ", "");
                if (id.length() < 3) {
                    Toast.makeText(a, a.tr("ID 太短", "ID 太短", "ID is too short"),
                            Toast.LENGTH_SHORT).show();
                    return;
                }
                a.titleSheet(id);
            }
        });
        a.col.addView(box);
        a.col.addView(Ui.spacer(a, 12));
    }
}
