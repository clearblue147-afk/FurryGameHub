package com.clearblue.homedeck;

import android.app.Activity;
import android.app.Dialog;
import android.content.DialogInterface;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * 全自绘弹窗：不依赖系统 AlertDialog 的标题栏、按钮和背景。
 * 只借用 Dialog 的窗口与返回键，内容全部是桌面自己的配色和排版。
 */
public class HdDialog extends Dialog implements DialogInterface {

    private static final int BG = 0xFF151A21;
    private static final int BORDER = 0xFF2E3742;
    private static final int TEXT = 0xFFE7EEF2;
    private static final int SUB = 0xFFB9C4CC;
    private static final int ACCENT = 0xFF8AB4F8;

    private View cardView;

    private HdDialog(Activity activity, Builder b) {
        super(activity, android.R.style.Theme_Translucent_NoTitleBar);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        setCancelable(b.cancelable);
        setCanceledOnTouchOutside(b.cancelable);
        Window w = getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0x00000000));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        setContentView(build(activity, b), new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    @Override
    public void show() {
        super.show();
        View card = cardView;
        if (card != null) {
            card.setAlpha(0f);
            card.setScaleX(0.9f);
            card.setScaleY(0.9f);
            card.setTranslationY(dp(card.getContext(), 16));
            card.animate().alpha(1f).scaleX(1f).scaleY(1f).translationY(0f)
                    .setDuration(220).start();
        }
    }

    private View build(final Activity a, final Builder b) {
        FrameLayout root = new FrameLayout(a);
        root.setBackgroundColor(0xA6000000);
        root.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (b.cancelable) dismiss();
            }
        });

        LinearLayout card = new LinearLayout(a);
        this.cardView = card;
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(a, 20), dp(a, 18), dp(a, 20), dp(a, 12));
        card.setBackground(round(dp(a, 22), BG, BORDER));
        card.setClickable(true);
        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
            }
        });

        if (b.title != null && b.title.length() > 0) {
            TextView title = new TextView(a);
            title.setText(b.title);
            title.setTextSize(17);
            title.setTypeface(Typeface.DEFAULT_BOLD);
            title.setTextColor(TEXT);
            card.addView(title);
        }
        if (b.message != null && b.message.length() > 0) {
            TextView msg = new TextView(a);
            msg.setText(b.message);
            msg.setTextSize(12.5f);
            msg.setLineSpacing(dp(a, 4), 1f);
            msg.setTextColor(SUB);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = dp(a, 10);
            card.addView(msg, lp);
        }

        View body = b.view;
        if (body != null) {
            styleInputs(body);
            if (body instanceof EditText) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
                lp.topMargin = dp(a, 12);
                card.addView(body, lp);
            } else {
                MaxScrollView sv = new MaxScrollView(a);
                sv.setFillViewport(false);
                sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
                sv.maxHeight = Math.min(dp(a, 420),
                        (int) (a.getResources().getDisplayMetrics().heightPixels * 0.60f));
                sv.addView(body, new FrameLayout.LayoutParams(-1, -2));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
                lp.topMargin = dp(a, 12);
                card.addView(sv, lp);
            }
        } else if (b.items != null) {
            LinearLayout list = new LinearLayout(a);
            list.setOrientation(LinearLayout.VERTICAL);
            for (int i = 0; i < b.items.length; i++) {
                final int which = i;
                TextView row = new TextView(a);
                row.setText(b.items[i]);
                row.setTextSize(13);
                row.setTextColor(TEXT);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(a, 10), dp(a, 13), dp(a, 10), dp(a, 13));
                row.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        dismiss();
                        if (b.itemClick != null) b.itemClick.onClick(HdDialog.this, which);
                    }
                });
                list.addView(row, new LinearLayout.LayoutParams(-1, -2));
                if (i < b.items.length - 1) {
                    View line = new View(a);
                    line.setBackgroundColor(0x1FFFFFFF);
                    list.addView(line, new LinearLayout.LayoutParams(-1, 1));
                }
            }
            MaxScrollView sv = new MaxScrollView(a);
            sv.setFillViewport(false);
            sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
            sv.maxHeight = Math.min(dp(a, 430),
                    (int) (a.getResources().getDisplayMetrics().heightPixels * 0.60f));
            sv.addView(list, new FrameLayout.LayoutParams(-1, -2));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = dp(a, 6);
            card.addView(sv, lp);
        }

        LinearLayout bar = new LinearLayout(a);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        bar.setPadding(0, dp(a, 14), 0, 0);
        if (b.neutralText != null) addButton(a, bar, b.neutralText, SUB, 2, b.neutralClick, b.cancelable);
        if (b.negativeText != null) addButton(a, bar, b.negativeText, SUB, 1, b.negativeClick, b.cancelable);
        if (b.positiveText != null) addButton(a, bar, b.positiveText, ACCENT, 0, b.positiveClick, b.cancelable);
        card.addView(bar, new LinearLayout.LayoutParams(-1, -2));

        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(-1, -2);
        clp.gravity = Gravity.CENTER;
        clp.leftMargin = dp(a, 20);
        clp.rightMargin = dp(a, 20);
        root.addView(card, clp);
        return root;
    }

    private void addButton(Activity a, LinearLayout bar, CharSequence text, int color,
                           final int which, final DialogInterface.OnClickListener click,
                           final boolean cancelable) {
        TextView btn = new TextView(a);
        btn.setText(text);
        btn.setTextSize(13);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        btn.setTextColor(color);
        btn.setGravity(Gravity.CENTER);
        btn.setPadding(dp(a, 12), dp(a, 9), dp(a, 12), dp(a, 9));
        btn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dismiss();
                if (click != null) click.onClick(HdDialog.this, which);
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.leftMargin = dp(a, 8);
        bar.addView(btn, lp);
    }

    private void styleInputs(View v) {
        if (v instanceof EditText) {
            EditText e = (EditText) v;
            e.setTextColor(TEXT);
            e.setHintTextColor(SUB);
            e.setTextSize(13);
            e.setBackground(round(dp(e.getContext(), 12), 0xFF202730, 0xFF35404D));
            e.setPadding(dp(e.getContext(), 12), dp(e.getContext(), 10), dp(e.getContext(), 12), dp(e.getContext(), 10));
            e.setSingleLine(true);
        } else if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) styleInputs(g.getChildAt(i));
        }
    }

    private static GradientDrawable round(int radius, int fill, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(radius);
        if (stroke != 0) d.setStroke(1, stroke);
        return d;
    }

    private static int dp(android.content.Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    private static class MaxScrollView extends ScrollView {
        int maxHeight;

        MaxScrollView(android.content.Context c) {
            super(c);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            if (maxHeight > 0) {
                heightMeasureSpec = MeasureSpec.makeMeasureSpec(maxHeight, MeasureSpec.AT_MOST);
            }
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        }
    }

    public static class Builder {
        private final Activity activity;
        private CharSequence title;
        private CharSequence message;
        private View view;
        private String[] items;
        private DialogInterface.OnClickListener itemClick;
        private CharSequence positiveText;
        private CharSequence negativeText;
        private CharSequence neutralText;
        private DialogInterface.OnClickListener positiveClick;
        private DialogInterface.OnClickListener negativeClick;
        private DialogInterface.OnClickListener neutralClick;
        private boolean cancelable = true;

        public Builder(Activity a) {
            this.activity = a;
        }

        public Builder setTitle(int text) {
            this.title = activity.getString(text);
            return this;
        }

        public Builder setTitle(CharSequence text) {
            this.title = text;
            return this;
        }

        public Builder setMessage(int text) {
            this.message = activity.getString(text);
            return this;
        }

        public Builder setMessage(CharSequence text) {
            this.message = text;
            return this;
        }

        public Builder setView(View v) {
            this.view = v;
            return this;
        }

        public Builder setItems(String[] items, DialogInterface.OnClickListener click) {
            this.items = items;
            this.itemClick = click;
            return this;
        }

        public Builder setPositiveButton(int text, DialogInterface.OnClickListener click) {
            this.positiveText = activity.getString(text);
            this.positiveClick = click;
            return this;
        }

        public Builder setNegativeButton(int text, DialogInterface.OnClickListener click) {
            this.negativeText = activity.getString(text);
            this.negativeClick = click;
            return this;
        }

        public Builder setNeutralButton(int text, DialogInterface.OnClickListener click) {
            this.neutralText = activity.getString(text);
            this.neutralClick = click;
            return this;
        }

        public Builder setCancelable(boolean cancelable) {
            this.cancelable = cancelable;
            return this;
        }

        public HdDialog create() {
            return new HdDialog(activity, this);
        }

        public HdDialog show() {
            HdDialog d = create();
            d.show();
            return d;
        }
    }
}
