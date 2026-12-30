package com.clearblue.furrygamehub.ui;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.app.Activity;
import android.content.Context;
import android.os.Build;
import android.view.MotionEvent;
import android.view.View;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.text.Editable;
import android.text.TextWatcher;
import android.graphics.drawable.GradientDrawable;
import java.util.WeakHashMap;

/**
 * 搜索框的键盘兜底。
 *
 * Android 上按返回键收起键盘后，EditText 仍然持有焦点，再点它时系统不一定会重新弹 IME；
 * 这里在点击、触摸抬起、重新获得焦点三个时机都显式 showSoftInput，保证还能输入和删除。
 */
public final class SearchBox {
    /** 已经包过叉号按钮的输入框，避免重复包一层。 */
    private static final WeakHashMap<EditText, FrameLayout> WRAPPED = new WeakHashMap<>();
    private SearchBox() {
    }

    public static void fix(final Activity activity, final EditText input) {
        if (activity == null || input == null) return;
        input.setFocusable(true);
        input.setFocusableInTouchMode(true);
        input.setCursorVisible(true);
        input.setShowSoftInputOnFocus(true);

        // 有些页面容器会把子控件的焦点吃掉；只放开祖先的 descendantFocusability。
        ViewParentWalker.allow(activity, input);

        input.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (event.getAction() == MotionEvent.ACTION_UP) {
                    show(activity, input);
                }
                return false;
            }
        });
        input.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                show(activity, input);
            }
        });
        input.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                if (hasFocus) show(activity, input);
            }
        });
        installClear(activity, input);
    }

    /**
     * 在输入框右侧放一个真正的叉号按钮，而不是只画在 EditText 上。
     * 画出来的叉号在液态玻璃页里会被父卡片的触摸层抢走，点不到；这里把输入框
     * 原地包进 FrameLayout，叉号是独立可点的子控件，任何主题下都稳定。
     */
    private static void installClear(final Activity a, final EditText input) {
        if (input == null || WRAPPED.containsKey(input)) return;
        final View parent = input.getParent() instanceof View ? (View) input.getParent() : null;
        if (!(parent instanceof ViewGroup)) {
            input.post(new Runnable() {
                @Override public void run() { installClear(a, input); }
            });
            return;
        }
        final ViewGroup group = (ViewGroup) parent;
        final int index = group.indexOfChild(input);
        final ViewGroup.LayoutParams oldLp = input.getLayoutParams();
        group.removeView(input);

        final FrameLayout box = new FrameLayout(a);
        box.setClipChildren(false);
        box.setClipToPadding(false);
        box.setLayoutParams(copyLp(oldLp));
        box.addView(input, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        final TextView clear = new TextView(a);
        clear.setText("✕");
        clear.setTextSize(16f);
        clear.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        clear.setGravity(Gravity.CENTER);
        clear.setTextColor(input.getCurrentTextColor());
        clear.setContentDescription(a.getString(R.string.clear_search));
        GradientDrawable bg = new GradientDrawable();
        /* 深色主题下 6% 黑等于看不见：跟着明暗走，新春用金色淡块，玻璃/深色用淡白 */
        Palette sp = Palette.of(a);
        bg.setColor(SpringStyle.on(a) ? (SpringStyle.dark(a) ? 0x33D8B26A : 0x22A97832)
                : GlassStyle.on(a) ? (GlassStyle.dark(a) ? 0x33FFFFFF : 0x1F000000)
                : (sp.dark ? 0x26FFFFFF : 0x14000000));
        bg.setCornerRadius(dp(a, 16));
        clear.setBackground(bg);
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                dp(a, 32), dp(a, 32), Gravity.END | Gravity.CENTER_VERTICAL);
        clp.rightMargin = dp(a, 6);
        box.addView(clear, clp);

        clear.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                input.setText("");
                input.setSelection(0);
                input.requestFocus();
            }
        });
        clear.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) {
                input.setText("");
                input.setSelection(0);
                return true;
            }
        });
        final Runnable sync = new Runnable() {
            @Override public void run() {
                clear.setVisibility(input.length() == 0 ? View.GONE : View.VISIBLE);
            }
        };
        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int af) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) {}
            @Override public void afterTextChanged(Editable s) { sync.run(); }
        });
        sync.run();

        group.addView(box, index, copyLp(oldLp));
        WRAPPED.put(input, box);
        if (input instanceof SearchEditText) ((SearchEditText) input).setClearOverlay(true);
        // 右侧留出叉号的位置，文字不会压到按钮下面。
        int right = Math.max(input.getPaddingRight(), dp(a, 40));
        input.setPadding(input.getPaddingLeft(), input.getPaddingTop(), right, input.getPaddingBottom());
    }

    private static int dp(Context c, float v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    private static ViewGroup.LayoutParams copyLp(ViewGroup.LayoutParams lp) {
        if (lp instanceof LinearLayout.LayoutParams) {
            LinearLayout.LayoutParams s = (LinearLayout.LayoutParams) lp;
            LinearLayout.LayoutParams n = new LinearLayout.LayoutParams(s.width, s.height, s.weight);
            n.gravity = s.gravity;
            n.leftMargin = s.leftMargin; n.topMargin = s.topMargin;
            n.rightMargin = s.rightMargin; n.bottomMargin = s.bottomMargin;
            return n;
        }
        if (lp instanceof FrameLayout.LayoutParams) {
            FrameLayout.LayoutParams s = (FrameLayout.LayoutParams) lp;
            FrameLayout.LayoutParams n = new FrameLayout.LayoutParams(s.width, s.height, s.gravity);
            n.leftMargin = s.leftMargin; n.topMargin = s.topMargin;
            n.rightMargin = s.rightMargin; n.bottomMargin = s.bottomMargin;
            return n;
        }
        return new ViewGroup.LayoutParams(lp.width, lp.height);
    }

    public static void show(final Activity activity, final EditText input) {
        if (activity == null || input == null || input.getWindowToken() == null) return;
        boolean alreadyFocused = input.hasFocus();
        if (!alreadyFocused) input.requestFocus();
        input.setCursorVisible(true);
        // 有些 ROM 在“键盘刚被收起又点回来”时把光标复位到 0，导致能输入却退格删不掉；
        // 只在这种明显异常的位置把光标放回末尾，用户在中间点的位置不会被强行改走。
        if (input.length() > 0 && input.getSelectionStart() == 0 && input.getSelectionEnd() == 0) {
            input.setSelection(input.length());
        }
        final InputMethodManager imm =
                (InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm == null) return;
        // 系统在“已聚焦但 IME 刚被收起”的状态下会忽略一次 show，延迟再补一次。
        input.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (activity.isFinishing()) return;
                if (input.length() > 0 && input.getSelectionStart() == 0 && input.getSelectionEnd() == 0) {
                    input.setSelection(input.length());
                }
                imm.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT);
            }
        }, 60L);
        input.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (activity.isFinishing()) return;
                if (input.length() > 0 && input.getSelectionStart() == 0 && input.getSelectionEnd() == 0) {
                    input.setSelection(input.length());
                }
                if (!imm.isActive(input)) {
                    imm.toggleSoftInput(InputMethodManager.SHOW_IMPLICIT, 0);
                }
            }
        }, 220L);
    }

    private static final class ViewParentWalker {
        static void allow(Activity a, View v) {
            ViewGroup.LayoutParams lp = v.getLayoutParams();
            View parent = v;
            for (int depth = 0; depth < 12; depth++) {
                if (!(parent.getParent() instanceof View)) break;
                parent = (View) parent.getParent();
                if (parent instanceof ViewGroup) {
                    ViewGroup g = (ViewGroup) parent;
                    if (g.getDescendantFocusability() == ViewGroup.FOCUS_BLOCK_DESCENDANTS) {
                        g.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);
                    }
                }
                if (parent == a.getWindow().getDecorView()) break;
            }
        }
    }
}
