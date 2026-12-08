package com.clearblue.furrywall;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Typeface;
import android.os.Build;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.LinkedHashSet;
import java.util.Set;

/** 公开图源侧边栏：动漫角色优先，多选、全选、国内/国外筛选、可选 Key。 */
public final class SourceSheet {
    private SourceSheet() {}

    public static void show(final Activity a, final Runnable onChange) {
        final LinearLayout body = MintUi.body(a);
        final Set<String> selected = SourceRegistry.selected(a);
        String region = "all";

        TextView total = MintUi.tv(a, "", 12, MintPalette.TEXT_SUB);
        final LinearLayout list = MintUi.col(a);
        final ScrollView scroll = new ScrollView(a);
        scroll.setFillViewport(true);
        scroll.addView(list);
        final Dialog[] holder = new Dialog[1];

        final Runnable[] rebuildRef = new Runnable[1];
        final Runnable rebuild = new Runnable() {
            @Override public void run() {
                total.setText(L.tr(a, "选择启用的公开源"));
                list.removeAllViews();
                for (final SourceDef d : SourceRegistry.ordered(a)) {
                    if (!"all".equals(region) && !region.equals(d.region)) continue;
                    LinearLayout row = MintUi.row(a);
                    row.setPadding(MintUi.dp(a, 8), MintUi.dp(a, 9), MintUi.dp(a, 8), MintUi.dp(a, 9));
                    row.setBackground(MintUi.ripple(a, MintUi.stroke(a, MintPalette.SURFACE, 14,
                            selected.contains(d.id) ? 0x6616B98C : MintPalette.DIVIDER, 1), 0x2216B98C));
                    CheckBox cb = new CheckBox(a);
                    cb.setChecked(selected.contains(d.id));
                    if (Build.VERSION.SDK_INT >= 21) {
                        cb.setButtonTintList(new android.content.res.ColorStateList(
                                new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
                                new int[]{MintPalette.PRIMARY, 0xFFB9D8CE}));
                    }
                    cb.setClickable(false);
                    cb.setFocusable(false);
                    row.addView(cb, new LinearLayout.LayoutParams(MintUi.dp(a, 36), MintUi.dp(a, 42)));
                    LinearLayout info = MintUi.col(a);
                    LinearLayout nameRow = MintUi.row(a);
                    nameRow.addView(MintUi.tv(a, d.label(a), 14, MintPalette.TEXT, true));
                    TextView reg = MintUi.tv(a, "CN".equals(d.region) ? "国内" : "国外", 9,
                            MintPalette.CHIP_TEXT, true);
                    reg.setPadding(MintUi.dp(a, 6), MintUi.dp(a, 2), MintUi.dp(a, 6), MintUi.dp(a, 2));
                    reg.setBackground(MintUi.bg(a, MintPalette.SURFACE_ALT, 7));
                    LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-2, -2);
                    rlp.leftMargin = MintUi.dp(a, 6);
                    nameRow.addView(reg, rlp);
                    if (d.needsKey) {
                        TextView k = MintUi.tv(a, d.ready(a) ? "已填 Key" : "需 Key", 9,
                                d.ready(a) ? MintPalette.PRIMARY : MintPalette.WARM, true);
                        k.setPadding(MintUi.dp(a, 6), MintUi.dp(a, 2), MintUi.dp(a, 6), MintUi.dp(a, 2));
                        k.setBackground(MintUi.bg(a, d.ready(a) ? 0x2216B98C : 0x22FFB45C, 7));
                        LinearLayout.LayoutParams klp = new LinearLayout.LayoutParams(-2, -2);
                        klp.leftMargin = MintUi.dp(a, 5);
                        nameRow.addView(k, klp);
                    }
                    info.addView(nameRow);
                    String sub = d.kind + (d.needsKey ? (" · " + d.keyName) : " · 免 Key");
                    TextView s = MintUi.tv(a, sub, 10, MintPalette.TEXT_SUB);
                    s.setMaxLines(1);
                    info.addView(s);
                    row.addView(info, new LinearLayout.LayoutParams(0, -2, 1f));

                    if (d.needsKey) {
                        TextView keyBtn = MintUi.tv(a, d.ready(a) ? "改 Key" : "填 Key", 10, MintPalette.PRIMARY, true);
                        keyBtn.setPadding(MintUi.dp(a, 8), MintUi.dp(a, 5), MintUi.dp(a, 8), MintUi.dp(a, 5));
                        keyBtn.setBackground(MintUi.stroke(a, MintPalette.SURFACE, 10, MintPalette.PRIMARY, 1));
                        final SourceDef def = d;
                        keyBtn.setOnClickListener(new View.OnClickListener() {
                            @Override public void onClick(View v) { keyDialog(a, def, rebuildRef[0]); }
                        });
                        row.addView(keyBtn);
                    }
                    row.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            if (selected.contains(d.id)) selected.remove(d.id);
                            else selected.add(d.id);
                            SourceRegistry.saveSelected(a, selected);
                            rebuildRef[0].run();
                            if (onChange != null) onChange.run();
                        }
                    });
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
                    lp.bottomMargin = MintUi.dp(a, 6);
                    list.addView(row, lp);
                }
            }
        };

        LinearLayout actions = MintUi.row(a);
        TextView all = action(a, "全选");
        TextView none = action(a, "清空");
        TextView free = action(a, "只选免 Key");
        actions.addView(all); actions.addView(none); actions.addView(free);
        all.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                selected.clear();
                for (SourceDef d : SourceRegistry.ALL) selected.add(d.id);
                SourceRegistry.saveSelected(a, selected); rebuild.run(); if (onChange != null) onChange.run();
            }
        });
        none.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                selected.clear(); SourceRegistry.saveSelected(a, selected); rebuild.run();
                if (onChange != null) onChange.run();
            }
        });
        free.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                selected.clear();
                for (SourceDef d : SourceRegistry.ALL) if (!d.needsKey) selected.add(d.id);
                SourceRegistry.saveSelected(a, selected); rebuild.run(); if (onChange != null) onChange.run();
            }
        });

        LinearLayout regions = MintUi.row(a);
        // 地区筛选
        final String[] ids = {"all", "CN", "GLOBAL"};
        final String[] labels = {"全部", "国内", "国外"};
        final TextView[] regionViews = new TextView[3];
        for (int i = 0; i < 3; i++) {
            final String id = ids[i];
            final TextView t = action(a, labels[i]);
            regionViews[i] = t;
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    // region 是局部变量，用 holder 重设
                    for (int j = 0; j < 3; j++) {
                        regionViews[j].setTextColor(j == indexOf(ids, id) ? MintPalette.ON_PRIMARY : MintPalette.CHIP_TEXT);
                        regionViews[j].setBackground(MintUi.bg(a, j == indexOf(ids, id) ? MintPalette.PRIMARY : MintPalette.SURFACE_ALT, 14));
                    }
                    rebuildRegion(a, list, id, selected, onChange, total);
                }
            });
            regions.addView(t);
        }
        // 默认全部高亮
        regionViews[0].setTextColor(MintPalette.ON_PRIMARY);
        regionViews[0].setBackground(MintUi.bg(a, MintPalette.PRIMARY, 14));

        body.addView(total);
        body.addView(actions);
        body.addView(regions);
        body.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        body.addView(MintUi.tv(a, "动漫角色优先；失败/超时的源会自动跳过，不会卡住整页；Key 只保存在本机。", 10, MintPalette.TEXT_SUB));
        rebuildRef[0] = rebuild;
        rebuild.run();
        holder[0] = MintSheet.showSide(a, "公开图源", body);
    }

    private static int indexOf(String[] a, String v) {
        for (int i = 0; i < a.length; i++) if (a[i].equals(v)) return i;
        return 0;
    }

    private static void rebuildRegion(Activity a, LinearLayout list, String region, Set<String> selected,
                                      Runnable onChange, TextView total) {
        // 复用 rebuild 的简化版：重新调用整体 sheet 太重，这里直接重建列表
        list.removeAllViews();
        for (final SourceDef d : SourceRegistry.ordered(a)) {
            if (!"all".equals(region) && !region.equals(d.region)) continue;
            LinearLayout row = MintUi.row(a);
            row.setPadding(MintUi.dp(a, 8), MintUi.dp(a, 9), MintUi.dp(a, 8), MintUi.dp(a, 9));
            row.setBackground(MintUi.stroke(a, MintPalette.SURFACE, 14,
                    selected.contains(d.id) ? 0x6616B98C : MintPalette.DIVIDER, 1));
            CheckBox cb = new CheckBox(a);
            cb.setChecked(selected.contains(d.id));
            if (Build.VERSION.SDK_INT >= 21) cb.setButtonTintList(new android.content.res.ColorStateList(
                    new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
                    new int[]{MintPalette.PRIMARY, 0xFFB9D8CE}));
            cb.setClickable(false); cb.setFocusable(false);
            row.addView(cb, new LinearLayout.LayoutParams(MintUi.dp(a, 36), MintUi.dp(a, 42)));
            LinearLayout info = MintUi.col(a);
            info.addView(MintUi.tv(a, d.label(a), 14, MintPalette.TEXT, true));
            info.addView(MintUi.tv(a, (d.needsKey ? "需 Key" : "免 Key"), 10, MintPalette.TEXT_SUB));
            row.addView(info, new LinearLayout.LayoutParams(0, -2, 1f));
            if (d.needsKey) {
                TextView key = MintUi.tv(a, d.ready(a) ? "改 Key" : "填 Key", 10, MintPalette.PRIMARY, true);
                key.setPadding(MintUi.dp(a, 8), MintUi.dp(a, 5), MintUi.dp(a, 8), MintUi.dp(a, 5));
                key.setBackground(MintUi.stroke(a, MintPalette.SURFACE, 10, MintPalette.PRIMARY, 1));
                key.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { keyDialog(a, d, new Runnable() { public void run() {} }); }
                });
                row.addView(key);
            }
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (selected.contains(d.id)) selected.remove(d.id); else selected.add(d.id);
                    SourceRegistry.saveSelected(a, selected);
                    if (onChange != null) onChange.run();
                    rebuildRegion(a, list, region, selected, onChange, total);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.bottomMargin = MintUi.dp(a, 6);
            list.addView(row, lp);
        }
        total.setText(L.tr(a, "选择启用的公开源"));
    }

    private static TextView action(Activity a, String text) {
        TextView t = MintUi.tv(a, text, 11, MintPalette.CHIP_TEXT, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(MintUi.dp(a, 12), MintUi.dp(a, 7), MintUi.dp(a, 12), MintUi.dp(a, 7));
        t.setBackground(MintUi.bg(a, MintPalette.SURFACE_ALT, 14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.rightMargin = MintUi.dp(a, 7);
        t.setLayoutParams(lp);
        return t;
    }

    private static void keyDialog(final Activity a, final SourceDef d, final Runnable refresh) {
        LinearLayout body = MintUi.body(a);
        body.addView(MintUi.tv(a, d.keyName + " 只保存在本机，不会上传。", 12, MintPalette.TEXT_SUB));
        EditText e = new EditText(a);
        e.setSingleLine(true);
        e.setText(FwPrefs.str(a, "source_key_" + d.id, ""));
        e.setHint(L.tr(a, "粘贴 Key"));
        e.setTextSize(14);
        e.setTextColor(MintPalette.TEXT);
        e.setBackground(MintUi.stroke(a, MintPalette.SURFACE_SOFT, 14, MintPalette.DIVIDER, 1));
        e.setPadding(MintUi.dp(a, 12), 0, MintUi.dp(a, 12), 0);
        e.setInputType(InputType.TYPE_CLASS_TEXT);
        body.addView(e, new LinearLayout.LayoutParams(-1, MintUi.dp(a, 46)));
        TextView ok = MintUi.tv(a, L.tr(a, "保存 Key"), 14, MintPalette.ON_PRIMARY, true);
        ok.setGravity(Gravity.CENTER);
        ok.setBackground(MintUi.ripple(a, MintUi.bg(a, MintPalette.PRIMARY, 14), 0x33FFFFFF));
        body.addView(ok, new LinearLayout.LayoutParams(-1, MintUi.dp(a, 46)));
        final Dialog dialog = MintSheet.show(a, "填写 " + d.label(a) + " Key", body, 0.42f, false);
        ok.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                FwPrefs.set(a, "source_key_" + d.id, e.getText().toString().trim());
                if (refresh != null) refresh.run();
                dialog.dismiss();
            }
        });
    }
}
