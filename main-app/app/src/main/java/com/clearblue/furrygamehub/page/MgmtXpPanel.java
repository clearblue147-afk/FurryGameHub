package com.clearblue.furrygamehub.page;

import com.clearblue.furrygamehub.core.Bg;

import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.clearblue.furrygamehub.data.Xp;
import com.clearblue.furrygamehub.ui.GlassPages;
import com.clearblue.furrygamehub.ui.Sheet;
import com.clearblue.furrygamehub.ui.Ui;

/** 管理层「等级与经验」：直接改某个账号的等级或经验，改完按同一套曲线重算。 */
final class MgmtXpPanel {

    private final MgmtActivity a;

    MgmtXpPanel(MgmtActivity a) {
        this.a = a;
    }

    void build() {
        LinearLayout box = a.card();
        box.addView(a.sectionTitle(a.tr("等级与经验", "等級與經驗", "Levels & XP")));
        TextView note = Ui.tv(a, a.tr("留言要 10 级才解锁（点赞不限等级，随时可以点）。这里可以直接改某个账号的等级或经验；改别人时会把数值发到云端，那台手机下次启动自己拉回来。只影响等级，不碰其他设置。",
                        "留言要 10 級才解鎖（點讚不限等級，隨時可以點）。這裡可以直接改某個帳號的等級或經驗；改別人時會把數值發到雲端，那台手機下次啟動自己拉回來。只影響等級，不碰其他設定。",
                        "Posting unlocks at level 10; liking is never gated. You can set a level or XP total here; for another account the value goes to the cloud and that phone picks it up next launch. Nothing else is touched."),
                11.5f, a.p.textSub);
        note.setPadding(0, Ui.dp(a, 2), 0, Ui.dp(a, 10));
        note.setLineSpacing(Ui.dp(a, 3), 1f);
        if (a.glass) GlassPages.legible(a, a.p, note);
        box.addView(note);
        TextView open = a.pill(a.tr("管理等级与经验", "管理等級與經驗", "Manage levels"), true);
        open.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showXpSheet(); }
        });
        box.addView(open);
        a.col.addView(box);
        a.col.addView(Ui.spacer(a, 12));
    }

    void showXpSheet() {
        LinearLayout body = Sheet.body(a, a.p);
        body.addView(Sheet.title(a, a.p, a.tr("等级与经验", "等級與經驗", "Levels & XP")));
        body.addView(Sheet.note(a, a.p, a.tr("填账号 ID；等级按 1—100 算，经验是总经验。改别人会把数值发到云端。",
                "填帳號 ID；等級按 1—100 算，經驗是總經驗。改別人會把數值發到雲端。",
                "Enter an account ID; level is 1–100, XP is the running total. Editing someone else publishes it.")));
        final String me = com.clearblue.furrygamehub.data.ProfileStore.id(a);
        final EditText idIn = a.input(me, a.tr("账号 ID", "帳號 ID", "Account ID"));
        idIn.setSingleLine(true);
        body.addView(idIn);
        final EditText lvIn = a.input("" + com.clearblue.furrygamehub.data.Xp.level(a, me),
                a.tr("等级（1—100）", "等級（1—100）", "Level (1–100)"));
        lvIn.setSingleLine(true);
        lvIn.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        body.addView(lvIn);
        final EditText xpIn = a.input("" + com.clearblue.furrygamehub.data.Xp.total(a, me),
                a.tr("总经验", "總經驗", "Total XP"));
        xpIn.setSingleLine(true);
        xpIn.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        body.addView(xpIn);

        TextView byLevel = a.pill(a.tr("按等级覆盖", "按等級覆蓋", "Apply level"), true);
        byLevel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String id = idIn.getText() == null ? "" : idIn.getText().toString().trim();
                if (id.length() == 0) return;
                int lv;
                try { lv = Integer.parseInt(lvIn.getText().toString().trim()); } catch (Throwable e) { lv = 1; }
                applyXp(id, lv, -1L);
                Sheet.dismissTop(a);
            }
        });
        body.addView(byLevel);
        TextView byXp = a.pill(a.tr("按经验覆盖", "按經驗覆蓋", "Apply XP"), false);
        byXp.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String id = idIn.getText() == null ? "" : idIn.getText().toString().trim();
                if (id.length() == 0) return;
                long xp;
                try { xp = Long.parseLong(xpIn.getText().toString().trim()); } catch (Throwable e) { xp = 0L; }
                applyXp(id, 0, xp);
                Sheet.dismissTop(a);
            }
        });
        body.addView(byXp);
        TextView close = a.pill(a.tr("关闭", "關閉", "Close"), false);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Sheet.dismissTop(a); }
        });
        body.addView(close);
        Sheet.show(a, a.p, body);
    }

    /** lv>0 按等级写；否则按总经验写。改自己就当场生效，改别人就发到云端等它启动拉。 */
    void applyXp(final String id, int lv, long xp) {
        final String me = com.clearblue.furrygamehub.data.ProfileStore.id(a);
        if (id.equals(me)) {
            long before = com.clearblue.furrygamehub.data.Xp.total(a, id);
            if (lv > 0) com.clearblue.furrygamehub.data.Xp.setLevel(a, id, lv);
            else com.clearblue.furrygamehub.data.Xp.setTotal(a, id, xp);
            com.clearblue.furrygamehub.data.Xp.log(a, id,
                    (int) (com.clearblue.furrygamehub.data.Xp.total(a, id) - before), "管理层调整");
            android.widget.Toast.makeText(a, a.tr("已改：", "已改：", "Done: ")
                    + com.clearblue.furrygamehub.data.Xp.line(a, id), android.widget.Toast.LENGTH_SHORT).show();
            return;
        }
        long total = lv > 0 ? 0L : Math.max(0L, xp);
        if (lv > 0) {
            for (int i = 1; i < Math.max(1, Math.min(100, lv)); i++) {
                total += com.clearblue.furrygamehub.data.Xp.needFor(i);
            }
        }
        final int level = lv > 0 ? lv : com.clearblue.furrygamehub.data.Xp.levelOf(total);
        final long totalFinal = total;
        com.clearblue.furrygamehub.data.Xp.publish(a, id, totalFinal, level, new com.clearblue.furrygamehub.data.CloudCard.Done() {
            @Override public void ok(String msg) {
                final String line = a.tr("已发到云端，等那台手机启动时拉取",
                        "已發到雲端，等那台手機啟動時拉取", "Sent; that phone picks it up next launch");
                Bg.ui(new Runnable() { @Override public void run() {
                    android.widget.Toast.makeText(a, line,
                            android.widget.Toast.LENGTH_SHORT).show();
                } });
            }
            @Override public void fail(String msg) {
                final String line = a.tr("没发出去，检查网络",
                        "沒發出去，檢查網路", "Not sent; check the network");
                Bg.ui(new Runnable() { @Override public void run() {
                    android.widget.Toast.makeText(a, line,
                            android.widget.Toast.LENGTH_SHORT).show();
                } });
            }
        });
    }

    /** 已注销用户：自己注销掉的账号都记在云端账本里，管理层去那一页手动清干净。 */
}
