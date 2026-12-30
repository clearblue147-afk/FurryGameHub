package com.clearblue.furrygamehub.page;

import android.view.View;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;
import android.widget.TextView;

import com.clearblue.furrygamehub.data.CloudCard;
import com.clearblue.furrygamehub.data.Col;
import com.clearblue.furrygamehub.ui.FlowLayout;
import com.clearblue.furrygamehub.ui.Sheet;
import com.clearblue.furrygamehub.ui.Ui;

/**
 * 管理层「我的合集」这一块：改名、显示/隐藏、置顶换序、撤下云端、删除。
 *
 * 从 MgmtActivity 里整块搬出来，字段（搜索词、筛选、行容器）跟着一起搬，所以刷新时筛选状态仍在。
 * 行为未改，构建入口仍是「点开这一块才建」。
 */
final class MgmtCollectionsPanel {

    private final MgmtActivity a;

    MgmtCollectionsPanel(MgmtActivity a) {
        this.a = a;
    }

    void build() {
        View mark = new View(a);
        a.anchor("collections", mark);
        a.col.addView(mark);
        LinearLayout box = a.card();
        box.addView(a.sectionTitle(a.tr("我的合集", "我的合集", "My collections")));
        /* 搜索与筛选：合集多了以后一条条翻很费劲，先能筛 */
        final EditText q = a.input(colQuery, a.tr("搜合集名字或合集号", "搜合集名字或合集號", "Search name or code"));
        q.setSingleLine(true);
        q.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s2, int a2, int b2, int c2) {}
            @Override public void onTextChanged(CharSequence s2, int a2, int b2, int c2) {}
            @Override public void afterTextChanged(android.text.Editable e2) {
                colQuery = e2 == null ? "" : e2.toString();
                refreshColRows();
            }
        });
        box.addView(q, a.wrapLp());
        FlowLayout chips = new FlowLayout(a, Ui.dp(a, 6), Ui.dp(a, 6));
        chips.setPadding(0, Ui.dp(a, 6), 0, Ui.dp(a, 4));
        String[][] modes = {{"all", a.tr("全部", "全部", "All")}, {"pub", a.tr("公开", "公開", "Public")},
                {"local", a.tr("仅本机", "僅本機", "Local")}, {"hidden", a.tr("已隐藏", "已隱藏", "Hidden")}};
        for (int i = 0; i < modes.length; i++) {
            final String mode = modes[i][0];
            TextView chip = a.pill(modes[i][1], mode.equals(colMode));
            chip.setTextSize(11f);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    colMode = mode;
                    a.rebuildSection("collections");
                }
            });
            chips.addView(chip);
        }
        box.addView(chips);
        colRows = Ui.col(a);
        box.addView(colRows);
        box.addView(Ui.tv(a, a.tr("这里管的是这台手机上的合集：改名、设置显示、置顶换序、撤下云端、删除。"
                        + "公开的改完会自动重发一次，别人那边看到的是新名字。",
                        "這裡管的是這台手機上的合集：改名、設定顯示、置頂換序、撤下雲端、刪除。"
                                + "公開的改完會自動重發一次，別人那邊看到的是新名字。",
                        "These are the collections on a phone: rename, show/hide, pin and reorder, remove from the "
                                + "cloud, delete. Public ones are republished after a change."),
                11, a.p.textSub));
        box.addView(Ui.spacer(a, 6));
        fillColRows();
        LinearLayout foot = Ui.row(a);
        foot.setPadding(0, Ui.dp(a, 8), 0, 0);
        TextView go = a.pill(a.tr("打开我的合集", "打開我的合集", "Open my collections"), false);
        go.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    a.startActivity(new android.content.Intent(a,
                            com.clearblue.furrygamehub.page.ColActivity.class));
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MgmtCollectionsPanel"); }
            }
        });
        foot.addView(go);
        TextView disc = a.pill(a.tr("公开合集", "公開合集", "Public lists"), false);
        disc.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    a.startActivity(new android.content.Intent(a,
                            com.clearblue.furrygamehub.page.ColDiscoverActivity.class));
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MgmtCollectionsPanel"); }
            }
        });
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp2.leftMargin = Ui.dp(a, 8);
        foot.addView(disc, lp2);
        box.addView(foot);
        a.col.addView(box);
        a.col.addView(Ui.spacer(a, 12));
    }

    String colQuery = "";
    String colMode = "all";
    LinearLayout colRows;

    /** 按搜索词与筛选重画合集那几行（不动别的块）。 */
    void refreshColRows() {
        if (colRows == null) return;
        fillColRows();
    }

    void fillColRows() {
        if (colRows == null) return;
        colRows.removeAllViews();
        java.util.List<Col.One> list = Col.sorted(a);
        String q = colQuery == null ? "" : colQuery.trim().toLowerCase(java.util.Locale.ROOT);
        int shown = 0;
        for (int i = 0; i < list.size(); i++) {
            final Col.One o = list.get(i);
            if ("pub".equals(colMode) && !o.pub) continue;
            if ("local".equals(colMode) && o.pub) continue;
            if ("hidden".equals(colMode) && o.show) continue;
            if (q.length() > 0) {
                String hay = (o.name + " " + o.uid + " " + o.note).toLowerCase(java.util.Locale.ROOT);
                if (!hay.contains(q)) continue;
            }
            if (shown++ > 0) colRows.addView(a.divider());
            LinearLayout row = Ui.row(a);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, Ui.dp(a, 7), 0, Ui.dp(a, 7));
            LinearLayout left = Ui.col(a);
            String nm = (o.pin ? "★ " : "") + (o.name.length() == 0 ? a.tr("未命名", "未命名", "Untitled") : o.name)
                    + (o.show ? "" : a.tr("（已隐藏）", "（已隱藏）", " (hidden)"));
            left.addView(Ui.tv(a, nm, 13, o.show ? a.p.text : a.p.textSub, true));
            left.addView(Ui.tv(a, o.uid + " · " + o.items.size() + a.tr(" 条 · ", " 條 · ", " items · ")
                    + (o.pub ? a.tr("公开", "公開", "public") : a.tr("仅本机", "僅本機", "local only")),
                    10.5f, a.p.textSub));
            row.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView show = a.pill(o.show ? a.tr("隐藏", "隱藏", "Hide") : a.tr("显示", "顯示", "Show"), false);
            show.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Col.setShow(a, o.uid, !o.show);
                    fillColRows();
                }
            });
            row.addView(show);
            TextView open = a.pill(a.tr("管理", "管理", "Open"), true);
            open.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { collectionSheet(o.uid); }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.leftMargin = Ui.dp(a, 6);
            row.addView(open, lp);
            colRows.addView(row);
        }
        if (shown == 0) {
            colRows.addView(Ui.tv(a, list.isEmpty()
                            ? a.tr("这台手机还没有合集。到「我的合集」页新建一条。",
                            "這台手機還沒有合集。到「我的合集」頁新建一條。",
                            "No collections on a phone yet.")
                            : a.tr("这个条件下没有合集。换个筛选或清空搜索词再看看。",
                            "這個條件下沒有合集。換個篩選或清空搜尋字再看看。",
                            "Nothing matches. Change the filter or clear the search."),
                    12, a.p.textSub));
        }
    }

    /** 弹窗里的一行（带点按反馈）：管理层没有 ColActivity 里那套 addRow，这里自带一份。 */
    void sheetRow(LinearLayout box, String label, int color, final Runnable run) {
        LinearLayout r = Sheet.row(a, a.p, label, null, color);
        r.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { run.run(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MgmtCollectionsPanel"); }
            }
        });
        box.addView(r);
    }

    /** 管理层里的合集设置：和管理页同一套，但只做「管理」不带着人去翻条目。 */
    void collectionSheet(final String uid) {
        final Col.One o = Col.byUid(a, uid);
        if (o == null) return;
        LinearLayout box = Sheet.body(a, a.p);
        box.addView(Sheet.title(a, a.p, o.name.length() == 0 ? a.tr("未命名", "未命名", "Untitled") : o.name));
        box.addView(Sheet.note(a, a.p, o.uid + " · " + o.items.size() + a.tr(" 条", " 條", " items")
                + "\n" + (o.pub ? a.tr("公开：云端有这一条", "公開：雲端有這一條", "Public: a cloud copy exists")
                        : a.tr("仅本机：云端没有", "僅本機：雲端沒有", "Local only: nothing on the cloud"))));

        sheetRow(box, o.pin ? a.tr("取消置顶", "取消置頂", "Unpin") : a.tr("置顶", "置頂", "Pin"), a.p.text, new Runnable() {
            @Override public void run() {
                Col.setPin(a, uid, !o.pin);
                Sheet.dismissTop(a);
                a.rebuildSection("collections");
            }
        });
        sheetRow(box, a.tr("往上挪一位", "往上挪一位", "Move up"), a.p.textSub, new Runnable() {
            @Override public void run() {
                Col.move(a, uid, -1);
                Sheet.dismissTop(a);
                a.rebuildSection("collections");
            }
        });
        sheetRow(box, a.tr("往下挪一位", "往下挪一位", "Move down"), a.p.textSub, new Runnable() {
            @Override public void run() {
                Col.move(a, uid, 1);
                Sheet.dismissTop(a);
                a.rebuildSection("collections");
            }
        });
        sheetRow(box, o.show ? a.tr("隐藏这条合集", "隱藏這條合集", "Hide a list")
                : a.tr("重新显示这条合集", "重新顯示這條合集", "Show a list"), a.p.textSub, new Runnable() {
            @Override public void run() {
                Col.setShow(a, uid, !o.show);
                Sheet.dismissTop(a);
                a.rebuildSection("collections");
            }
        });
        if (o.pub) {
            sheetRow(box, a.tr("从云端撤下（本机保留）", "從雲端撤下（本機保留）", "Remove from cloud, keep locally"),
                    a.p.textSub, new Runnable() {
                @Override public void run() {
                    Col.unpublish(a, uid, new CloudCard.Done() {
                        @Override public void ok(String m) {
                            a.runOnUiThread(new Runnable() {
                                @Override public void run() {
                                    Toast.makeText(a, a.tr("已从云端撤下", "已從雲端撤下",
                                            "Removed from the cloud"), Toast.LENGTH_SHORT).show();
                                }
                            });
                        }
                        @Override public void fail(String m) {
                            a.runOnUiThread(new Runnable() {
                                @Override public void run() {
                                    Toast.makeText(a, a.tr("撤回失败，稍后再试", "撤回失敗，稍後再試",
                                            "Could not remove; try again"), Toast.LENGTH_SHORT).show();
                                }
                            });
                        }
                    });
                }
            });
        }
        sheetRow(box, a.tr("彻底删除（本机与云端都清）", "徹底刪除（本機與雲端都清）",
                "Delete everywhere"), 0xFFD93B3B, new Runnable() {
            @Override public void run() {
                if (o.pub) Col.unpublish(a, uid, null);
                com.clearblue.furrygamehub.data.Msg.clear(a,
                        com.clearblue.furrygamehub.data.Msg.COL, uid);
                Col.remove(a, uid);
                Sheet.dismissTop(a);
                a.rebuildSection("collections");
            }
        });
        LinearLayout close = Sheet.row(a, a.p, a.tr("关闭", "關閉", "Close"), null, a.p.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Sheet.dismissTop(a); }
        });
        box.addView(close);
        Sheet.show(a, a.p, box);
    }

    /** 数据健康：库到底缺了什么，一眼看数，不用去翻链接体检。 */
}
