package com.clearblue.furrygamehub.page;

import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.clearblue.furrygamehub.ui.GlassPages;
import com.clearblue.furrygamehub.ui.Ui;

/** 管理层页脚：崩溃日志入口、经验盒、已注销用户入口、关闭管理层。 */
final class MgmtFooterPanel {

    private final MgmtActivity a;

    MgmtFooterPanel(MgmtActivity a) {
        this.a = a;
    }

    void buildTombBox() {
        LinearLayout box = a.card();
        box.addView(a.sectionTitle(a.tr("已注销用户", "已註銷使用者", "Revoked users")));
        TextView note = Ui.tv(a, a.tr("自己注销掉的账号会记在这里的账本里。名片、四栏、称号已经清空，但账本上还留着这一笔；点进去可以逐个把云端剩下的记录也删干净，删掉之后就是真的全没了。",
                        "自己註銷掉的帳號會記在這裡的帳本裡。名片、四欄、稱號已經清空，但帳本上還留著這一筆；點進去可以逐個把雲端剩下的記錄也刪乾淨，刪掉之後就是真的全沒了。",
                        "Accounts that deleted themselves are listed in the cloud ledger. Their card, sections and title are already cleared, but the ledger entry remains; open it to wipe what is left so nothing survives."),
                11.5f, a.p.textSub);
        note.setPadding(0, Ui.dp(a, 2), 0, Ui.dp(a, 10));
        note.setLineSpacing(Ui.dp(a, 3), 1f);
        if (a.glass) GlassPages.legible(a, a.p, note);
        box.addView(note);
        TextView open = a.pill(a.tr("打开已注销用户", "打開已註銷使用者", "Open revoked users"), true);
        open.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { TombActivity.open(a); }
        });
        box.addView(open);
        a.col.addView(box);
        a.col.addView(Ui.spacer(a, 12));
    }

    void build() {
        /* 崩溃日志：别人崩了报上来的都在这，谁、什么设备、什么时候、崩在哪一行 */
        LinearLayout box = a.card();
        box.addView(a.sectionTitle(a.tr("崩溃日志", "崩潰日誌", "Crash log")));
        TextView cnote = Ui.tv(a, a.tr("装机的人崩了会自动发一份上来；点进去能看是谁、什么设备、哪一版、崩在哪。",
                        "裝機的人崩了會自動發一份上來；點進去能看是誰、什麼裝置、哪一版、崩在哪。",
                        "Crashes from other installs are reported here; open it to see who, which device, which build and where."),
                11.5f, a.p.textSub);
        cnote.setPadding(0, Ui.dp(a, 2), 0, Ui.dp(a, 10));
        if (a.glass) GlassPages.legible(a, a.p, cnote);
        box.addView(cnote);
        TextView open = a.pill(a.tr("打开崩溃日志", "打開崩潰日誌", "Open crash log"), true);
        open.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { CrashLogsActivity.open(a); }
        });
        box.addView(open);
        a.col.addView(box);
        a.col.addView(Ui.spacer(a, 12));

        a.buildXpBox();

        buildTombBox();

        TextView off = Ui.tv(a, a.tr("关闭管理层", "關閉管理層", "Turn off management"), 13.5f, 0xFFFF5A5A, true);
        off.setGravity(Gravity.CENTER);
        off.setPadding(0, Ui.dp(a, 18), 0, Ui.dp(a, 10));
        off.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { a.offSheet(); }
        });
        a.col.addView(off);
        TextView tip = Ui.tv(a, a.tr("关掉之后设置里的入口就消失，要再用得重新拿激活文件。称号不会因此丢失。",
                "關掉之後設定裡的入口就消失，要再用得重新拿啟用檔案。稱號不會因此遺失。",
                "Once off, the settings entry disappears and you need the activation file again. Titles are kept."),
                11, a.p.textSub);
        tip.setGravity(Gravity.CENTER);
        tip.setLineSpacing(Ui.dp(a, 3), 1f);
        if (a.glass) GlassPages.legible(a, a.p, tip);
        a.col.addView(tip);
    }
}
