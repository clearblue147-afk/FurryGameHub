package com.clearblue.furrygamehub.page;

import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.clearblue.furrygamehub.ui.FlowLayout;
import com.clearblue.furrygamehub.ui.Ui;
import com.clearblue.furrygamehub.core.Bg;

/**
 * 管理层「更新与版本」这一块（更新锁、最低版本、邀请名单、手动查一次版本）。
 * 从 4,800 行的 MgmtActivity 里搬出来，行为一字未改：仍然是点开这一块才构建，
 * 按钮里的闭包通过页面引用 a 回调，刷新时整块重建。
 */
final class MgmtUpdatePanel {

    private final MgmtActivity a;

    MgmtUpdatePanel(MgmtActivity a) {
        this.a = a;
    }

    void build() {
        View mark = new View(a);
        a.anchor("update", mark);
        a.col.addView(mark);
        LinearLayout box = a.card();
        box.addView(a.sectionTitle(a.tr("更新与版本", "更新與版本", "Updates and versions")));
        boolean open = false;
        try { open = com.clearblue.furrygamehub.data.UpdateLock.cachedOpen(a); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MgmtUpdatePanel"); }
        int invited = 0;
        try { invited = com.clearblue.furrygamehub.data.UpdateLock.cachedInvited(a).size(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MgmtUpdatePanel"); }
        box.addView(Ui.tv(a, (open ? a.tr("更新锁：已开全员更新", "更新鎖：已開全員更新", "Update lock: open to everyone")
                        : a.tr("更新锁：锁着（只有邀请名单里的人能查到新版）", "更新鎖：鎖著（只有邀請名單裡的人能查到新版）",
                        "Update lock: closed (only invited accounts can see a new build)"))
                + "\n" + a.tr("邀请名单：", "邀請名單：", "Invited: ") + invited + a.tr(" 个账号", " 個帳號", " accounts")
                + "\n" + com.clearblue.furrygamehub.data.MinVersion.label(a),
                11.5f, a.p.textSub));
        box.addView(Ui.spacer(a, 8));

        FlowLayout btns = new FlowLayout(a, Ui.dp(a, 8), Ui.dp(a, 8));
        TextView lock = a.pill(a.tr("更新锁与邀请名单", "更新鎖與邀請名單", "Lock and invites"), false);
        lock.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                com.clearblue.furrygamehub.page.UpdateLockActivity.open(a);
            }
        });
        btns.addView(lock);
        TextView check = a.pill(a.tr("查一次最新版本", "查一次最新版本", "Check latest"), false);
        check.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Toast.makeText(a, a.tr("正在检查…", "正在檢查…", "Checking…"),
                        Toast.LENGTH_SHORT).show();
                com.clearblue.furrygamehub.data.Updater.check(a,
                        new com.clearblue.furrygamehub.data.Updater.Check() {
                    @Override public void done(final org.json.JSONObject latest, final String err) {
                        a.runOnUiThread(new Runnable() {
                            @Override public void run() {
                                if (latest == null) {
                                    Toast.makeText(a, a.tr("查不到，可能网络不通：",
                                                    "查不到，可能網路不通：", "Cannot reach: ") + err,
                                            Toast.LENGTH_LONG).show();
                                } else if (!com.clearblue.furrygamehub.data.Updater.isNewer(a, latest)) {
                                    Toast.makeText(a, a.tr("已经是最新版本", "已經是最新版本",
                                            "Already the latest"), Toast.LENGTH_SHORT).show();
                                } else {
                                    com.clearblue.furrygamehub.data.Updater.show(a, a.p, latest, true);
                                }
                            }
                        });
                    }
                });
            }
        });
        btns.addView(check);
        TextView refresh = a.pill(a.tr("重新读一遍锁状态", "重新讀一遍鎖狀態", "Reload lock"), false);
        refresh.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Toast.makeText(a, a.tr("正在读…", "正在讀…", "Reading…"), Toast.LENGTH_SHORT).show();
                Bg.run("mgmt", new Runnable() {
                    @Override public void run() {
                        try { com.clearblue.furrygamehub.data.UpdateLock.refresh(a); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MgmtUpdatePanel"); }
                        try { com.clearblue.furrygamehub.data.MinVersion.refresh(a); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MgmtUpdatePanel"); }
                        a.runOnUiThread(new Runnable() {
                            @Override public void run() { a.refreshUpdateBox(); }
                        });
                    }
                });
            }
        });
        btns.addView(refresh);
        box.addView(btns);
        a.col.addView(box);
        a.col.addView(Ui.spacer(a, 12));
    
    }
}
