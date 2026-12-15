package com.clearblue.mcskin;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

/** 项目面板：多项目切换、新建、复制、重命名、删除、转换格式（只能变大）。 */
final class ProjectsPanel {

    interface Host {
        /** 切换项目：调用方负责先保存当前项目。 */
        void switchTo(ProjectStore.Proj p);
        /** 项目信息变化后刷新界面（名称、档位）。 */
        void afterProjectChange();
        Skin currentSkin();
    }

    private static AlertDialog shown;

    private ProjectsPanel() {}

    static void show(final Activity a, final Host host) {
        final ProjectStore.Proj cur = ProjectStore.current(a);

        final AlertDialog[] holder = new AlertDialog[1];
        LinearLayout box = Ui.col(a);
        box.setBackgroundColor(Palette.PANEL);
        box.setPadding(Ui.dp(a, 14), Ui.dp(a, 12), Ui.dp(a, 14), Ui.dp(a, 12));

        TextView title = Ui.label(a, Tr.s(a, "项目", "專案", "Projects"), 16, Palette.TEXT, true);
        box.addView(title);
        TextView sub = Ui.label(a, Tr.s(a, "每个项目独立保存；画布格子数和导出分辨率都等于档位，只能通过转换变大",
                "每個專案獨立儲存；畫布格子數和匯出解析度都等於檔位，只能透過轉換變大",
                "Each project is stored separately; canvas cells and export resolution both equal the size tier, which can only grow via Convert"),
                10, Palette.TEXT_SUB, false);
        box.addView(sub);
        box.addView(Ui.hline(a, Palette.LINE), new LinearLayout.LayoutParams(-1, Ui.dp(a, 1)));

        final ScrollView sc = new ScrollView(a);
        final LinearLayout listBox = Ui.col(a);
        sc.addView(listBox);
        box.addView(sc, new LinearLayout.LayoutParams(-1, Ui.dp(a, 210)));

        fillList(a, listBox, cur, host);

        LinearLayout acts = Ui.row(a);
        acts.setPadding(0, Ui.dp(a, 8), 0, 0);
        acts.addView(chip(a, Tr.s(a, "新建", "新建", "New"), Palette.ACCENT, new View.OnClickListener() {
            @Override public void onClick(View v) { newProject(a, host); }
        }), lp(a, 0));
        acts.addView(chip(a, Tr.s(a, "复制当前", "複製目前", "Duplicate"), Palette.PANEL_ALT, new View.OnClickListener() {
            @Override public void onClick(View v) {
                ProjectStore.save(a, ProjectStore.current(a), host.currentSkin());
                ProjectStore.Proj p = ProjectStore.duplicate(a, ProjectStore.current(a), host.currentSkin());
                host.switchTo(p);
                host.afterProjectChange();
                toast(a, Tr.s(a, "已复制为「" + p.name + "」", "已複製為「" + p.name + "」", "Duplicated as " + p.name));
            }
        }), lp(a, 1));
        acts.addView(chip(a, Tr.s(a, "重命名", "重新命名", "Rename"), Palette.PANEL_ALT, new View.OnClickListener() {
            @Override public void onClick(View v) { rename(a, host); }
        }), lp(a, 1));
        acts.addView(chip(a, Tr.s(a, "删除", "刪除", "Delete"), Palette.PANEL_ALT, new View.OnClickListener() {
            @Override public void onClick(View v) { remove(a, host); }
        }), lp(a, 1));
        box.addView(acts);

        LinearLayout acts2 = Ui.row(a);
        acts2.setPadding(0, Ui.dp(a, 6), 0, 0);
        acts2.addView(chip(a, Tr.s(a, "转换格式（只能放大）", "轉換格式（只能放大）", "Convert (grow only)"), Palette.SAND, new View.OnClickListener() {
            @Override public void onClick(View v) { convert(a, host); }
        }), lpWeight(a, 2));
        acts2.addView(chip(a, Tr.s(a, "关闭", "關閉", "Close"), Palette.PANEL_ALT, new View.OnClickListener() {
            @Override public void onClick(View v) { if (holder[0] != null) holder[0].dismiss(); }
        }), lp(a, 1));
        box.addView(acts2);

        AlertDialog d = new AlertDialog.Builder(a).setView(box).create();
        holder[0] = d;
        shown = d;
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(Palette.PANEL));
            d.getWindow().setDimAmount(0.6f);
        }
        d.show();
        SpringStyle.animateDialog(d);
    }

    private static void fillList(final Activity a, LinearLayout listBox, final ProjectStore.Proj cur, final Host host) {
        listBox.removeAllViews();
        List<ProjectStore.Proj> list = ProjectStore.list(a);
        for (final ProjectStore.Proj p : list) {
            LinearLayout row = Ui.row(a);
            row.setBackground(new Ui.BlockBg(p.id == cur.id ? 0xFF33291F : Palette.PANEL_ALT, Palette.LINE, 1));
            row.setPadding(Ui.dp(a, 8), Ui.dp(a, 7), Ui.dp(a, 8), Ui.dp(a, 7));
            LinearLayout texts = Ui.col(a);
            TextView name = Ui.label(a, (p.id == cur.id ? "● " : "○ ") + p.name, 13, Palette.TEXT, true);
            texts.addView(name);
            texts.addView(Ui.label(a, p.meta(a) + (p.slim ? " · " + Tr.s(a, "纤细", "纖細", "Slim") : " · " + Tr.s(a, "经典", "經典", "Classic")),
                    10, Palette.TEXT_SUB, false));
            row.addView(texts, new LinearLayout.LayoutParams(0, -2, 1f));
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (p.id == ProjectStore.current(a).id) return;
                    host.switchTo(p);
                    toast(a, Tr.s(a, "已切到「" + p.name + "」", "已切到「" + p.name + "」", "Switched to " + p.name));
                    if (shown != null) shown.dismiss();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.bottomMargin = Ui.dp(a, 5);
            listBox.addView(row, lp);
        }
    }

    private static LinearLayout.LayoutParams lp(Activity a, int weight) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Ui.dp(a, 34), weight == 0 ? 1f : 1f);
        p.rightMargin = Ui.dp(a, 5);
        return p;
    }

    private static LinearLayout.LayoutParams lpWeight(Activity a, int weight) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Ui.dp(a, 34), weight);
        p.rightMargin = Ui.dp(a, 5);
        return p;
    }

    private static TextView chip(Activity a, String text, int bg, View.OnClickListener l) {
        TextView t = Ui.chip(a, text, bg, bg == Palette.ACCENT ? 0xFF1C1A17 : Palette.TEXT, 11);
        t.setGravity(Gravity.CENTER);
        t.setOnClickListener(l);
        return t;
    }

    private static void toast(Activity a, String s) {
        Toast.makeText(a, s, Toast.LENGTH_SHORT).show();
    }

    // ===================== 新建 =====================

    private static void newProject(final Activity a, final Host host) {
        LinearLayout box = Ui.col(a);
        box.setBackgroundColor(Palette.PANEL);
        box.setPadding(Ui.dp(a, 14), Ui.dp(a, 12), Ui.dp(a, 14), Ui.dp(a, 12));
        box.addView(Ui.label(a, Tr.s(a, "新建项目", "新建專案", "New project"), 15, Palette.TEXT, true));

        final EditText name = new EditText(a);
        name.setText(Tr.s(a, "未命名", "未命名", "Untitled"));
        name.setTextColor(Palette.TEXT);
        name.setHintTextColor(Palette.TEXT_DIM);
        name.setInputType(InputType.TYPE_CLASS_TEXT);
        name.setTextSize(13);
        name.setBackground(new Ui.BlockBg(Palette.PANEL_ALT, Palette.LINE, 1));
        name.setPadding(Ui.dp(a, 8), Ui.dp(a, 6), Ui.dp(a, 8), Ui.dp(a, 6));
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(-1, Ui.dp(a, 40));
        np.topMargin = Ui.dp(a, 8);
        box.addView(name, np);

        box.addView(Ui.label(a, Tr.s(a, "导出档位（之后只能往上调）", "匯出檔位（之後只能往上調）", "Export size (can only grow later)"),
                10, Palette.TEXT_SUB, false));

        final int[] pick = {64};
        LinearLayout sizeWrap = Ui.col(a);
        sizeWrap.setPadding(0, Ui.dp(a, 6), 0, 0);
        final TextView[] chips = new TextView[ProjectStore.SIZES.length];
        LinearLayout srow = null;
        for (int i = 0; i < ProjectStore.SIZES.length; i++) {
            if (i % 4 == 0) {
                srow = Ui.row(a);
                sizeWrap.addView(srow);
            }
            final int sz = ProjectStore.SIZES[i];
            TextView t = chip(a, String.valueOf(sz), sz == pick[0] ? Palette.SAND : Palette.PANEL_ALT,
                    new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            pick[0] = sz;
                            for (int k = 0; k < chips.length; k++) {
                                boolean on = ProjectStore.SIZES[k] == sz;
                                chips[k].setBackground(new Ui.BlockBg(on ? Palette.SAND : Palette.PANEL_ALT, Palette.LINE, 1));
                                chips[k].setTextColor(on ? 0xFF1C1A17 : Palette.TEXT_SUB);
                            }
                        }
                    });
            chips[i] = t;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(a, 30), 1f);
            lp.rightMargin = Ui.dp(a, 4);
            srow.addView(t, lp);
        }
        box.addView(sizeWrap);

        final boolean[] slimPick = {false};
        LinearLayout models = Ui.row(a);
        models.setPadding(0, Ui.dp(a, 8), 0, 0);
        final TextView classic = chip(a, Tr.s(a, "经典手臂", "經典手臂", "Classic arms"), Palette.PANEL_ALT, null);
        final TextView slimChip = chip(a, Tr.s(a, "纤细手臂", "纖細手臂", "Slim arms"), Palette.PANEL_ALT, null);
        classic.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                slimPick[0] = false;
                classic.setBackground(new Ui.BlockBg(Palette.OLIVE, Palette.LINE, 1));
                slimChip.setBackground(new Ui.BlockBg(Palette.PANEL_ALT, Palette.LINE, 1));
            }
        });
        slimChip.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                slimPick[0] = true;
                slimChip.setBackground(new Ui.BlockBg(Palette.OLIVE, Palette.LINE, 1));
                classic.setBackground(new Ui.BlockBg(Palette.PANEL_ALT, Palette.LINE, 1));
            }
        });
        classic.setBackground(new Ui.BlockBg(Palette.OLIVE, Palette.LINE, 1));
        models.addView(classic, new LinearLayout.LayoutParams(0, Ui.dp(a, 32), 1f));
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(0, Ui.dp(a, 32), 1f);
        mp.leftMargin = Ui.dp(a, 6);
        models.addView(slimChip, mp);
        box.addView(models);

        TextView ok = chip(a, Tr.s(a, "创建", "建立", "Create"), Palette.ACCENT, null);
        LinearLayout.LayoutParams op = new LinearLayout.LayoutParams(-1, Ui.dp(a, 38));
        op.topMargin = Ui.dp(a, 10);
        box.addView(ok, op);

        final AlertDialog d = new AlertDialog.Builder(a).setView(box).create();
        ok.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                ProjectStore.save(a, ProjectStore.current(a), host.currentSkin());
                ProjectStore.Proj p = ProjectStore.create(a, name.getText().toString(), pick[0], slimPick[0]);
                host.switchTo(p);
                host.afterProjectChange();
                d.dismiss();
                toast(a, Tr.s(a, "已创建「" + p.name + "」", "已建立「" + p.name + "」", "Created " + p.name));
            }
        });
        if (d.getWindow() != null) d.getWindow().setBackgroundDrawable(new ColorDrawable(Palette.PANEL));
        d.show();
        SpringStyle.animateDialog(d);
    }

    // ===================== 重命名 =====================

    private static void rename(final Activity a, final Host host) {
        final ProjectStore.Proj cur = ProjectStore.current(a);
        final EditText input = new EditText(a);
        input.setText(cur.name);
        input.setTextColor(Palette.TEXT);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setTextSize(14);
        input.setBackground(new Ui.BlockBg(Palette.PANEL_ALT, Palette.LINE, 1));
        input.setPadding(Ui.dp(a, 10), Ui.dp(a, 8), Ui.dp(a, 10), Ui.dp(a, 8));

        AlertDialog d = new AlertDialog.Builder(a)
                .setTitle(Tr.s(a, "重命名项目", "重新命名專案", "Rename project"))
                .setView(input)
                .setPositiveButton(Tr.s(a, "保存", "儲存", "Save"), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dlg, int which) {
                        ProjectStore.rename(a, cur, input.getText().toString());
                        host.afterProjectChange();
                    }
                })
                .setNegativeButton(Tr.s(a, "取消", "取消", "Cancel"), null)
                .create();
        if (d.getWindow() != null) d.getWindow().setBackgroundDrawable(new ColorDrawable(Palette.PANEL));
        d.show();
        SpringStyle.animateDialog(d);
    }

    // ===================== 删除 =====================

    private static void remove(final Activity a, final Host host) {
        final ProjectStore.Proj cur = ProjectStore.current(a);
        AlertDialog d = new AlertDialog.Builder(a)
                .setTitle(Tr.s(a, "删除项目", "刪除專案", "Delete project"))
                .setMessage(Tr.s(a, "删除「" + cur.name + "」后无法恢复。", "刪除「" + cur.name + "」後無法復原。",
                        "\"" + cur.name + "\" cannot be restored after deletion."))
                .setPositiveButton(Tr.s(a, "删除", "刪除", "Delete"), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dlg, int which) {
                        boolean ok = ProjectStore.delete(a, cur);
                        if (!ok) {
                            toast(a, Tr.s(a, "至少要保留一个项目", "至少要保留一個專案", "Keep at least one project"));
                            return;
                        }
                        ProjectStore.Proj next = ProjectStore.current(a);
                        host.switchTo(next);
                        host.afterProjectChange();
                        toast(a, Tr.s(a, "已删除", "已刪除", "Deleted"));
                    }
                })
                .setNegativeButton(Tr.s(a, "取消", "取消", "Cancel"), null)
                .create();
        if (d.getWindow() != null) d.getWindow().setBackgroundDrawable(new ColorDrawable(Palette.PANEL));
        d.show();
        SpringStyle.animateDialog(d);
    }

    // ===================== 转换格式 =====================

    static void convert(final Activity a, final Host host) {
        ProjectStore.Proj cur = ProjectStore.current(a);
        Integer[] bigger = ProjectStore.biggerThan(cur.size);
        if (bigger == null || bigger.length == 0) {
            toast(a, Tr.s(a, "已经是最大档位 " + cur.size + "，不能再往上调",
                    "已經是最大檔位 " + cur.size + "，不能再往上調",
                    "Already at the largest size " + cur.size));
            return;
        }
        LinearLayout box = Ui.col(a);
        box.setBackgroundColor(Palette.PANEL);
        box.setPadding(Ui.dp(a, 14), Ui.dp(a, 12), Ui.dp(a, 14), Ui.dp(a, 12));
        box.addView(Ui.label(a, Tr.s(a, "转换格式", "轉換格式", "Convert"), 15, Palette.TEXT, true));
        box.addView(Ui.label(a, Tr.s(a, "当前 " + cur.size + "，只能转成更大的档位；已画的像素会保留",
                "目前 " + cur.size + "，只能轉成更大的檔位；已畫的像素會保留",
                "Now " + cur.size + "; only larger sizes are allowed and pixels are kept"),
                10, Palette.TEXT_SUB, false));

        LinearLayout wrap = Ui.col(a);
        wrap.setPadding(0, Ui.dp(a, 8), 0, 0);
        LinearLayout crow = null;
        for (int i = 0; i < bigger.length; i++) {
            if (i % 4 == 0) {
                crow = Ui.row(a);
                wrap.addView(crow);
            }
            final Integer sz = bigger[i];
            TextView t = chip(a, String.valueOf(sz), Palette.PANEL_ALT, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    ProjectStore.save(a, cur, host.currentSkin());
                    if (ProjectStore.upgrade(a, cur, sz)) {
                        host.afterProjectChange();
                        toast(a, Tr.s(a, "已升级到 " + sz, "已升級到 " + sz, "Upgraded to " + sz));
                    }
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(a, 32), 1f);
            lp.rightMargin = Ui.dp(a, 4);
            crow.addView(t, lp);
        }
        box.addView(wrap);
        box.addView(Ui.label(a, Tr.s(a, "转换后画布格子数和导出分辨率一起变大，已经画的像素按比例保留。",
                "轉換後畫布格子數和匯出解析度一起變大，已經畫的像素按比例保留。",
                "After converting, canvas cells and export resolution both grow; existing pixels are kept in proportion."),
                9.5f, Palette.TEXT_DIM, false));

        AlertDialog d = new AlertDialog.Builder(a).setView(box).create();
        if (d.getWindow() != null) d.getWindow().setBackgroundDrawable(new ColorDrawable(Palette.PANEL));
        d.show();
        SpringStyle.animateDialog(d);
    }
}
