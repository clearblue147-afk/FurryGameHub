package com.clearblue.svgstudio;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

/** 不用输入颜色码：拖三条滑杆，或点薄荷色板，直接选颜色。 */
public final class ColorPickerDialog extends Dialog {
    public interface OnColor {
        void onColor(int color);
        void onPickFromBase();
    }

    private final Palette p;
    private final OnColor callback;
    private int color;
    private int h, s, v;
    private boolean updating;
    private View preview;
    private TextView code;
    private SeekBar hue, sat, val;

    public ColorPickerDialog(Context c, Palette p, int initial, OnColor callback) {
        super(c);
        this.p = p;
        this.callback = callback;
        this.color = initial;
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        getWindow().setDimAmount(0.45f);
        build();
        applyColor(initial, true);
    }

    private void build() {
        Context c = getContext();
        LinearLayout root = Ui.col(c);
        root.setPadding(dp(18), dp(16), dp(18), dp(16));
        GradientDrawable bg = Ui.bg(c, p.surface, 22);
        bg.setStroke(dp(1), p.divider);
        root.setBackground(bg);

        LinearLayout top = Ui.row(c);
        top.addView(Ui.text(c, L10n.t(c, "选择颜色", "選擇顏色", "Pick a color"), 17, p.text, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView close = Ui.text(c, "✕", 18, p.textSub, false);
        close.setGravity(Gravity.CENTER);
        close.setPadding(dp(8), dp(4), dp(8), dp(4));
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dismiss(); }
        });
        top.addView(close);
        root.addView(top);

        LinearLayout swatchRow = Ui.row(c);
        preview = new View(c);
        preview.setBackground(Ui.bg(c, color, 14));
        swatchRow.addView(preview, new LinearLayout.LayoutParams(dp(64), dp(52)));
        LinearLayout meta = Ui.col(c);
        Ui.pad(meta, c, 12, 0, 0, 0);
        meta.addView(Ui.text(c, L10n.t(c, "当前颜色", "目前顏色", "Current color"), 11, p.textSub, false));
        code = Ui.medium(c, "", 14, p.text);
        meta.addView(code);
        swatchRow.addView(meta, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(swatchRow, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        root.addView(Ui.spacer(c, 12));
        hue = slider(root, L10n.t(c, "色相", "色相", "Hue"), 360, h);
        sat = slider(root, L10n.t(c, "饱和度", "飽和度", "Saturation"), 255, s);
        val = slider(root, L10n.t(c, "明度", "明度", "Brightness"), 255, v);

        root.addView(Ui.spacer(c, 8));
        root.addView(Ui.text(c, L10n.t(c, "薄荷常用色", "薄荷常用色", "Mint palette"), 11, p.textSub, false));
        root.addView(Ui.spacer(c, 6));
        GridLayout grid = new GridLayout(c);
        grid.setColumnCount(6);
        int[] colors = {
                0xFF16B98C, 0xFF0C8A67, 0xFF57DFB8, 0xFFA9F0DD, 0xFF0B4D3E, 0xFFFFFFFF,
                0xFF101816, 0xFF5A6B66, 0xFFF3B63F, 0xFFE86A5C, 0xFF8E7CF0, 0xFF3D8BFD,
                0xFFFFB6D9, 0xFFE8C48A, 0xFF9AD9FF, 0xFFB6E36B, 0xFFF2FBF8, 0xFF000000
        };
        for (final int col : colors) {
            View b = new View(c);
            GradientDrawable d = Ui.circle(c, col);
            d.setStroke(dp(1), 0x33101816);
            b.setBackground(d);
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { applyColor(col, true); }
            });
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = 0;
            lp.height = dp(38);
            lp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            lp.setMargins(dp(3), dp(3), dp(3), dp(3));
            grid.addView(b, lp);
        }
        root.addView(grid);

        root.addView(Ui.spacer(c, 12));
        LinearLayout actions = Ui.row(c);
        TextView eyedrop = Ui.button(c, p, L10n.t(c, "从底图取色", "從底圖取色", "Pick from image"),
                p.chipBg, p.chipText, 14);
        eyedrop.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                dismiss();
                callback.onPickFromBase();
            }
        });
        actions.addView(eyedrop, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView ok = Ui.button(c, p, L10n.t(c, "使用这个颜色", "使用這個顏色", "Use color"),
                p.primary, p.onPrimary, 14);
        ok.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                dismiss();
                callback.onColor(color);
            }
        });
        LinearLayout.LayoutParams okLp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1.25f);
        okLp.leftMargin = dp(8);
        actions.addView(ok, okLp);
        root.addView(actions);

        ScrollView scroll = new ScrollView(c);
        scroll.setFillViewport(true);
        scroll.addView(root, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(scroll);
        int sh = c.getResources().getDisplayMetrics().heightPixels;
        getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                Math.min(Ui.dp(c, 640), (int) (sh * 0.9f)));
    }

    private SeekBar slider(LinearLayout root, String label, int max, int value) {
        Context c = getContext();
        LinearLayout row = Ui.row(c);
        TextView name = Ui.text(c, label, 12, p.textSub, false);
        name.setMinWidth(dp(54));
        row.addView(name);
        SeekBar bar = new SeekBar(c);
        bar.setMax(max);
        bar.setProgress(value);
        if (android.os.Build.VERSION.SDK_INT >= 21) {
            bar.setProgressTintList(android.content.res.ColorStateList.valueOf(p.primary));
            bar.setThumbTintList(android.content.res.ColorStateList.valueOf(p.primaryDeep));
        }
        row.addView(bar, new LinearLayout.LayoutParams(0, dp(40), 1f));
        root.addView(row);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar b, int progress, boolean fromUser) {
                if (updating) return;
                if (b == hue) h = progress;
                if (b == sat) s = progress;
                if (b == val) v = progress;
                color = Color.HSVToColor(new float[]{h, s / 255f, v / 255f});
                paintValues();
            }
            @Override public void onStartTrackingTouch(SeekBar b) {}
            @Override public void onStopTrackingTouch(SeekBar b) {}
        });
        return bar;
    }

    private void applyColor(int col, boolean syncBars) {
        color = col;
        float[] hsv = new float[3];
        Color.colorToHSV(col, hsv);
        h = Math.round(hsv[0]);
        s = Math.round(hsv[1] * 255);
        v = Math.round(hsv[2] * 255);
        if (syncBars) {
            updating = true;
            hue.setProgress(h);
            sat.setProgress(s);
            val.setProgress(v);
            updating = false;
        }
        paintValues();
    }

    private void paintValues() {
        preview.setBackground(Ui.bg(getContext(), color, 14));
        code.setText(String.format("#%06X", 0xFFFFFF & color));
    }

    private int dp(float v) {
        return Ui.dp(getContext(), v);
    }
}
