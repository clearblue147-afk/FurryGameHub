package com.clearblue.minitools;

import android.content.Context;
import android.graphics.Canvas;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** 另外两种排版的适配器：单列清单 / 双列卡片，球都是 20px。 */
class ToolAdapter extends BaseAdapter {

    static final int LIST = 0;
    static final int CARD = 1;

    interface OnPick {
        void onPick(Tool t);
    }

    private final Context c;
    private final Palette p;
    private final int mode;
    private final OnPick pick;
    private final List<Tool> data = new ArrayList<>();

    ToolAdapter(Context c, Palette p, int mode, OnPick pick) {
        this.c = c;
        this.p = p;
        this.mode = mode;
        this.pick = pick;
    }

    void setData(List<Tool> list) {
        data.clear();
        data.addAll(list);
        notifyDataSetChanged();
    }

    @Override
    public int getCount() {
        return mode == LIST ? data.size() : (data.size() + 1) / 2;
    }

    @Override
    public Object getItem(int position) {
        return mode == LIST ? data.get(position) : data.get(Math.min(position * 2, data.size() - 1));
    }

    @Override
    public long getItemId(int position) { return position; }

    static View ball(Context c, final Palette p, final Tool t) {
        View v = new View(c) {
            @Override
            protected void onDraw(Canvas cv) {
                Orb.draw(cv, getWidth() / 2f, getHeight() / 2f,
                        Math.min(getWidth(), getHeight()) / 2f, t, p);
            }
        };
        return v;
    }

    private String catName(String id) {
        for (Tools.Cat cat : Tools.CATS) if (cat.id.equals(id)) return cat.name(c);
        return id;
    }

    private int catTint(String id) {
        for (Tools.Cat cat : Tools.CATS) if (cat.id.equals(id)) return cat.tint;
        return p.primary;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        View v = build(position);
        if (position < 12) {
            v.setAlpha(0f);
            v.setTranslationY(Ui.dp(c, 10));
            v.animate().alpha(1f).translationY(0f)
                    .setStartDelay(position * 22L)
                    .setDuration(220)
                    .setInterpolator(new android.view.animation.DecelerateInterpolator())
                    .start();
        }
        return v;
    }

    private View build(int position) {
        if (mode == LIST) return listRow(data.get(position));
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        int gap = Ui.dp(c, 9);
        row.setPadding(gap, Ui.dp(c, 4), gap, Ui.dp(c, 4));
        for (int k = 0; k < 2; k++) {
            int idx = position * 2 + k;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (k == 0) lp.rightMargin = gap / 2; else lp.leftMargin = gap / 2;
            if (idx < data.size()) {
                row.addView(card(data.get(idx)), lp);
            } else {
                row.addView(new View(c), lp);
            }
        }
        return row;
    }

    private View listRow(final Tool t) {
        LinearLayout wrap = new LinearLayout(c);
        wrap.setOrientation(LinearLayout.HORIZONTAL);
        wrap.setGravity(Gravity.CENTER_VERTICAL);
        wrap.setPadding(Ui.dp(c, 16), Ui.dp(c, 10), Ui.dp(c, 14), Ui.dp(c, 10));
        wrap.setBackgroundColor(p.surface);

        wrap.addView(ball(c, p, t), new LinearLayout.LayoutParams(OrbGrid.BALL_PX, OrbGrid.BALL_PX));
        wrap.addView(Ui.hspacer(c, 13));

        LinearLayout col = Ui.col(c);
        col.addView(Ui.tv(c, t.name(c), 13.5f, p.text, true));
        TextView desc = Ui.tv(c, t.desc(c), 11f, p.textSub, false);
        desc.setMaxLines(1);
        desc.setEllipsize(TextUtils.TruncateAt.END);
        desc.setPadding(0, Ui.dp(c, 2), 0, 0);
        col.addView(desc);
        wrap.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView tag = Ui.tv(c, catName(t.cat), 9.5f, catTint(t.cat), true);
        tag.setBackground(Ui.bg(c, (catTint(t.cat) & 0x00FFFFFF) | 0x14000000, 7));
        tag.setPadding(Ui.dp(c, 7), Ui.dp(c, 2), Ui.dp(c, 7), Ui.dp(c, 2));
        wrap.addView(tag);

        wrap.setOnClickListener(v -> pick.onPick(t));
        Ui.clickable(wrap, p);
        return wrap;
    }

    private View card(final Tool t) {
        LinearLayout card = Ui.col(c);
        card.setBackground(Ui.strokeBg(c, p.surface, 14, p.divider, 1));
        card.setPadding(Ui.dp(c, 12), Ui.dp(c, 11), Ui.dp(c, 12), Ui.dp(c, 12));
        card.setMinimumHeight(Ui.dp(c, 96));

        LinearLayout top = Ui.row(c);
        top.addView(ball(c, p, t), new LinearLayout.LayoutParams(OrbGrid.BALL_PX, OrbGrid.BALL_PX));
        top.addView(Ui.hspacer(c, 8));
        TextView name = Ui.tv(c, t.name(c), 12.5f, p.text, true);
        name.setMaxLines(1);
        name.setEllipsize(TextUtils.TruncateAt.END);
        top.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(top);

        TextView desc = Ui.tv(c, t.desc(c), 10.5f, p.textSub, false);
        desc.setMaxLines(2);
        desc.setEllipsize(TextUtils.TruncateAt.END);
        desc.setPadding(0, Ui.dp(c, 6), 0, 0);
        card.addView(desc);

        TextView tag = Ui.tv(c, catName(t.cat), 9.5f, catTint(t.cat), true);
        tag.setBackground(Ui.bg(c, (catTint(t.cat) & 0x00FFFFFF) | 0x14000000, 7));
        tag.setPadding(Ui.dp(c, 7), Ui.dp(c, 2), Ui.dp(c, 7), Ui.dp(c, 2));
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tl.topMargin = Ui.dp(c, 8);
        card.addView(tag, tl);

        card.setOnClickListener(v -> pick.onPick(t));
        Ui.clickable(card, p);
        return card;
    }
}
