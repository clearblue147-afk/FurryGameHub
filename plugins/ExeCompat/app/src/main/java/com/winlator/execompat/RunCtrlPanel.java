package com.winlator.execompat;

import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.winlator.core.AppUtils;
import com.winlator.inputcontrols.ControlsProfile;
import com.winlator.inputcontrols.InputControlsManager;
import com.winlator.widget.InputControlsView;
import com.winlator.widget.TouchpadView;
import com.winlator.xserver.Pointer;
import com.winlator.xserver.XKeycode;
import com.winlator.xserver.XServer;

import java.util.ArrayList;

/**
 * 1.4.0052：运行中浮层控制台（底部固定、三页签、不滚动）。
 *
 *  1. 面板贴屏幕底部：横屏占一半高、竖屏占三分之一高，内容按行等分权重，不滚动、不溢出。
 *  2. 三页签：键盘（只有键盘键）/ 快捷键（组合键）/ 鼠标（左右中键、双击、滚轮、灵敏度、输入方式）。
 *     键盘页不再混入鼠标按钮。
 *  3. 悬浮球按 margin 拖动并记住位置；展开时球自动让到面板上沿之上。
 */
public class RunCtrlPanel {

    private final AppCompatActivity activity;
    private final XServer xServer;
    private final InputControlsView inputControlsView;
    private final TouchpadView touchpadView;
    private final InputControlsManager manager;
    private final Runnable openLayoutEditor;
    private final Runnable showKeyboard;

    private FrameLayout container;
    private LinearLayout panel;
    private TextView handle;
    private TextView sensLabel;
    private boolean expanded = false;
    private float sensitivity;
    private final SharedPreferences prefs;

    private LinearLayout pageKeyboard, pageShortcut, pageMouse;
    private TextView tabKeyboard, tabShortcut, tabMouse;

    public RunCtrlPanel(AppCompatActivity activity, XServer xServer, InputControlsView inputControlsView,
                        TouchpadView touchpadView, InputControlsManager manager,
                        Runnable openLayoutEditor, Runnable showKeyboard, float initialSensitivity) {
        this.activity = activity;
        this.xServer = xServer;
        this.inputControlsView = inputControlsView;
        this.touchpadView = touchpadView;
        this.manager = manager;
        this.openLayoutEditor = openLayoutEditor;
        this.showKeyboard = showKeyboard;
        this.sensitivity = initialSensitivity <= 0 ? 1.0f : initialSensitivity;
        this.prefs = activity.getSharedPreferences("execompat_run", 0);
    }

    private int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, activity.getResources().getDisplayMetrics());
    }

    private int screenW() {
        return activity.getResources().getDisplayMetrics().widthPixels;
    }

    private int screenH() {
        return activity.getResources().getDisplayMetrics().heightPixels;
    }

    private boolean landscape() {
        return screenW() > screenH();
    }

    /** 横屏一半、竖屏三分之一。 */
    private int panelHeight() {
        return landscape() ? (int) (screenH() * 0.5f) : (int) (screenH() / 3f);
    }

    private GradientDrawable bg(int color, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(dp(radiusDp));
        d.setColor(color);
        d.setStroke(dp(1), 0x55FFFFFF);
        return d;
    }

    private int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    public View build() {
        container = new FrameLayout(activity);
        container.setClickable(false);
        container.setFocusable(false);

        final int ph = panelHeight();
        panel = new LinearLayout(activity);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setVisibility(View.GONE);
        panel.setBackground(bg(0xF20B1220, 14));
        panel.setPadding(dp(4), dp(4), dp(4), dp(4));

        FrameLayout.LayoutParams panelLp = new FrameLayout.LayoutParams(screenW() - dp(8), ph);
        panelLp.gravity = Gravity.BOTTOM | Gravity.START;
        panelLp.leftMargin = dp(4);
        panelLp.bottomMargin = dp(4);
        container.addView(panel, panelLp);

        LinearLayout tabBar = new LinearLayout(activity);
        tabBar.setOrientation(LinearLayout.HORIZONTAL);
        tabKeyboard = tab("键盘", true);
        tabShortcut = tab("快捷键", false);
        tabMouse = tab("鼠标", false);
        tabBar.addView(tabKeyboard);
        tabBar.addView(tabShortcut);
        tabBar.addView(tabMouse);
        TextView close = new TextView(activity);
        close.setText("✕");
        close.setTextColor(0xFFFF8A80);
        close.setTextSize(14);
        close.setGravity(Gravity.CENTER);
        close.setBackground(bg(0x33FF8A80, 8));
        close.setOnClickListener(v -> { if (expanded) toggle(); });
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(dp(34), dp(28));
        cLp.setMargins(dp(2), dp(2), dp(2), dp(2));
        tabBar.addView(close, cLp);
        panel.addView(tabBar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(30)));

        FrameLayout content = new FrameLayout(activity);
        panel.addView(content, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        pageKeyboard = keyboardPage();
        pageShortcut = shortcutPage();
        pageMouse = mousePage();
        content.addView(pageKeyboard, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        content.addView(pageShortcut, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        content.addView(pageMouse, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        pageShortcut.setVisibility(View.GONE);
        pageMouse.setVisibility(View.GONE);

        handle = new TextView(activity);
        handle.setText("⌨");
        handle.setTextColor(0xFFFFD24A);
        handle.setTextSize(20);
        handle.setGravity(Gravity.CENTER);
        handle.setBackground(bg(0xF20E1620, 26));
        FrameLayout.LayoutParams hLp = new FrameLayout.LayoutParams(dp(50), dp(50));
        hLp.gravity = Gravity.TOP | Gravity.START;
        int sx = prefs.getInt("ball_x", -1);
        int sy = prefs.getInt("ball_y", -1);
        hLp.leftMargin = sx < 0 ? dp(6) : clamp(sx, 0, screenW() - dp(50));
        hLp.topMargin = sy < 0 ? screenH() - ph - dp(62) : clamp(sy, 0, screenH() - dp(50));
        container.addView(handle, hLp);
        installDrag(handle);
        return container;
    }

    private TextView tab(String label, boolean active) {
        TextView tv = new TextView(activity);
        tv.setText(label);
        tv.setTextSize(12);
        tv.setGravity(Gravity.CENTER);
        tv.setTextColor(active ? 0xFF0B1220 : 0xFFBFD4F5);
        tv.setBackground(bg(active ? 0xFF8FB8FF : 0x1AFFFFFF, 8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(28));
        lp.weight = 1;
        lp.setMargins(dp(2), dp(2), dp(2), dp(2));
        tv.setLayoutParams(lp);
        tv.setOnClickListener(v -> selectTab(label));
        return tv;
    }

    private void selectTab(String which) {
        boolean kb = which.equals("键盘");
        boolean sc = which.equals("快捷键");
        pageKeyboard.setVisibility(kb ? View.VISIBLE : View.GONE);
        pageShortcut.setVisibility(sc ? View.VISIBLE : View.GONE);
        pageMouse.setVisibility(!kb && !sc ? View.VISIBLE : View.GONE);
        paintTab(tabKeyboard, kb);
        paintTab(tabShortcut, sc);
        paintTab(tabMouse, !kb && !sc);
    }

    private void paintTab(TextView tv, boolean active) {
        tv.setTextColor(active ? 0xFF0B1220 : 0xFFBFD4F5);
        tv.setBackground(bg(active ? 0xFF8FB8FF : 0x1AFFFFFF, 8));
    }

    private void installDrag(final TextView ball) {
        ball.setOnTouchListener(new View.OnTouchListener() {
            float downX, downY;
            int startLeft, startTop;
            boolean moved;

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) v.getLayoutParams();
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = e.getRawX();
                        downY = e.getRawY();
                        startLeft = lp.leftMargin;
                        startTop = lp.topMargin;
                        moved = false;
                        return true;
                    case MotionEvent.ACTION_MOVE: {
                        int dx = (int) (e.getRawX() - downX);
                        int dy = (int) (e.getRawY() - downY);
                        if (Math.abs(dx) > dp(5) || Math.abs(dy) > dp(5)) moved = true;
                        lp.leftMargin = clamp(startLeft + dx, 0, screenW() - v.getWidth());
                        lp.topMargin = clamp(startTop + dy, 0, screenH() - v.getHeight());
                        v.setLayoutParams(lp);
                        return true;
                    }
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        if (moved) prefs.edit().putInt("ball_x", lp.leftMargin).putInt("ball_y", lp.topMargin).apply();
                        else toggle();
                        return true;
                }
                return false;
            }
        });
    }

    private void toggle() {
        expanded = !expanded;
        panel.setVisibility(expanded ? View.VISIBLE : View.GONE);
        handle.setText(expanded ? "✕" : "⌨");
        handle.setTextColor(expanded ? 0xFFFF8A80 : 0xFFFFD24A);
        if (expanded) {
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) handle.getLayoutParams();
            lp.topMargin = Math.max(0, screenH() - panelHeight() - dp(56));
            if (lp.leftMargin > screenW() - dp(50)) lp.leftMargin = screenW() - dp(50);
            handle.setLayoutParams(lp);
        }
    }

    private LinearLayout page() {
        LinearLayout l = new LinearLayout(activity);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    /** 一行：所有子键等高、按权重分宽。 */
    private LinearLayout addRow(LinearLayout page) {
        LinearLayout r = new LinearLayout(activity);
        r.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0);
        lp.weight = 1;
        r.setLayoutParams(lp);
        page.addView(r);
        return r;
    }

    private TextView key(String label, float weight, int bgColor, float textSize) {
        TextView tv = new TextView(activity);
        tv.setText(label);
        tv.setTextColor(0xFFF2F6FF);
        tv.setTextSize(textSize);
        tv.setGravity(Gravity.CENTER);
        tv.setSingleLine(true);
        tv.setBackground(bg(bgColor, 6));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT);
        lp.weight = weight;
        lp.setMargins(dp(1), dp(1), dp(1), dp(1));
        tv.setLayoutParams(lp);
        return tv;
    }

    /** 键盘页：只有键盘键，不含任何鼠标按钮。 */
    private LinearLayout keyboardPage() {
        LinearLayout page = page();

        LinearLayout r1 = addRow(page);
        for (char c : "1234567890".toCharArray()) r1.addView(charKey(String.valueOf(c)));

        LinearLayout r2 = addRow(page);
        for (char c : "qwertyuiop".toCharArray()) r2.addView(charKey(String.valueOf(c)));

        LinearLayout r3 = addRow(page);
        for (char c : "asdfghjkl".toCharArray()) r3.addView(charKey(String.valueOf(c)));
        r3.addView(namedKey("BKSP", 1.3f));

        LinearLayout r4 = addRow(page);
        r4.addView(namedKey("SHIFT", 1.3f));
        for (char c : "zxcvbnm".toCharArray()) r4.addView(charKey(String.valueOf(c)));
        r4.addView(namedKey("ENTER", 1.5f));

        LinearLayout r5 = addRow(page);
        r5.addView(namedKey("TAB", 1.2f));
        r5.addView(namedKey("CTRL", 1.1f));
        r5.addView(namedKey("ALT", 1.0f));
        TextView space = key("SPACE", 3.6f, 0x2EFFFFFF, 11);
        space.setOnClickListener(v -> tapSpecial("SPACE"));
        r5.addView(space);
        r5.addView(namedKey("ESC", 1.1f));
        r5.addView(namedKey("DEL", 1.0f));

        LinearLayout r6 = addRow(page);
        r6.addView(namedKey("←", 1));
        r6.addView(namedKey("↑", 1));
        r6.addView(namedKey("↓", 1));
        r6.addView(namedKey("→", 1));
        r6.addView(namedKey("HOME", 1.2f));
        r6.addView(namedKey("END", 1.2f));
        r6.addView(namedKey("PGUP", 1.2f));
        r6.addView(namedKey("PGDN", 1.2f));

        LinearLayout r7 = addRow(page);
        for (int i = 1; i <= 6; i++) r7.addView(namedKey("F" + i, 1));
        r7.addView(namedKey("INS", 1.2f));
        r7.addView(namedKey("PRTSC", 1.4f));

        LinearLayout r8 = addRow(page);
        for (int i = 7; i <= 12; i++) r8.addView(namedKey("F" + i, 1));
        r8.addView(namedKey("CAPS", 1.2f));
        r8.addView(namedKey("NUM", 1.2f));
        return page;
    }

    private LinearLayout shortcutPage() {
        String[] labels = {
                "Ctrl+C", "Ctrl+V", "Ctrl+X", "Ctrl+A",
                "Ctrl+Z", "Ctrl+S", "Ctrl+W", "Ctrl+F",
                "Ctrl+P", "Alt+Tab", "Alt+F4", "Ctrl+Alt+Del"
        };
        LinearLayout page = page();
        for (int i = 0; i < labels.length; i += 4) {
            LinearLayout r = addRow(page);
            for (int j = 0; j < 4; j++) {
                final String label = labels[i + j];
                TextView tv = key(label, 1, 0x2EFFFFFF, 10);
                tv.setOnClickListener(v -> combo(label));
                r.addView(tv);
            }
        }
        LinearLayout extra = addRow(page);
        TextView hint = key(ExeText.t("点按即发送", "點按即送出", "Tap to send"), 1, 0x12FFFFFF, 10);
        extra.addView(hint);
        return page;
    }

    /** 鼠标页：鼠标键 + 灵敏度 + 输入方式。 */
    private LinearLayout mousePage() {
        LinearLayout page = page();

        LinearLayout r1 = addRow(page);
        TextView left = key(ExeText.t("左键", "左鍵", "Left"), 1, 0x3D4A8CFF, 12);
        left.setOnClickListener(v -> click(Pointer.Button.BUTTON_LEFT));
        r1.addView(left);
        TextView right = key(ExeText.t("右键", "右鍵", "Right"), 1, 0x3D4A8CFF, 12);
        right.setOnClickListener(v -> click(Pointer.Button.BUTTON_RIGHT));
        r1.addView(right);
        TextView middle = key(ExeText.t("中键", "中鍵", "Middle"), 1, 0x2EFFFFFF, 12);
        middle.setOnClickListener(v -> click(Pointer.Button.BUTTON_MIDDLE));
        r1.addView(middle);
        TextView dbl = key(ExeText.t("双击", "雙擊", "Double"), 1, 0x2EFFFFFF, 12);
        dbl.setOnClickListener(v -> {
            click(Pointer.Button.BUTTON_LEFT);
            AppUtils.runDelayed(() -> click(Pointer.Button.BUTTON_LEFT), 130);
        });
        r1.addView(dbl);

        LinearLayout r2 = addRow(page);
        TextView wheelUp = key(ExeText.t("滚轮上", "滾輪上", "Wheel up"), 1, 0x2EFFFFFF, 11);
        wheelUp.setOnClickListener(v -> click(Pointer.Button.BUTTON_SCROLL_UP));
        r2.addView(wheelUp);
        TextView wheelDown = key(ExeText.t("滚轮下", "滾輪下", "Wheel down"), 1, 0x2EFFFFFF, 11);
        wheelDown.setOnClickListener(v -> click(Pointer.Button.BUTTON_SCROLL_DOWN));
        r2.addView(wheelDown);
        TextView mode = key(ExeText.t("相对/直接", "相對/直接", "Relative"), 1, 0x1AFFFFFF, 11);
        mode.setOnClickListener(v -> {
            try {
                boolean relative = !xServer.isRelativeMouseMovement();
                xServer.setRelativeMouseMovement(relative);
                prefs.edit().putBoolean("run_relative_mouse", relative).apply();
                AppUtils.showToast(activity, relative
                        ? ExeText.t("已切到相对鼠标", "已切到相對滑鼠", "Relative mouse")
                        : ExeText.t("已切到直接点击", "已切到直接點擊", "Direct touch"));
            }
            catch (Throwable ignored) {}
        });
        r2.addView(mode);

        LinearLayout r3 = addRow(page);
        TextView minus = key("−", 1, 0x2EFFFFFF, 14);
        minus.setOnClickListener(v -> changeSensitivity(-0.1f));
        r3.addView(minus);
        sensLabel = key(fmtSens(), 2, 0x1AFFFFFF, 11);
        r3.addView(sensLabel);
        TextView plus = key("+", 1, 0x2EFFFFFF, 14);
        plus.setOnClickListener(v -> changeSensitivity(0.1f));
        r3.addView(plus);
        TextView reset = key(ExeText.t("复位", "復位", "Reset"), 1, 0x2EFFFFFF, 11);
        reset.setOnClickListener(v -> {
            sensitivity = 1.0f;
            applySensitivity();
        });
        r3.addView(reset);

        LinearLayout r4 = addRow(page);
        TextView kb = key(ExeText.t("实体键盘", "實體鍵盤", "Soft keyboard"), 1.4f, 0x1AFFFFFF, 11);
        kb.setOnClickListener(v -> { if (showKeyboard != null) showKeyboard.run(); });
        r4.addView(kb);
        TextView edit = key(ExeText.t("布局编辑", "佈局編輯", "Edit layout"), 1, 0x1AFFFFFF, 11);
        edit.setOnClickListener(v -> { if (openLayoutEditor != null) openLayoutEditor.run(); });
        r4.addView(edit);
        TextView legacy = key(ExeText.t("旧按键层", "舊按鍵層", "Legacy pad"), 1, 0x1AFFFFFF, 11);
        legacy.setOnClickListener(v -> toggleLegacyPad());
        r4.addView(legacy);
        return page;
    }

    /** 旧按键层：加载 LegacyPad 生成的通用配置（WASD、数字、方向键、鼠标左右中键与滚轮）。 */
    private void toggleLegacyPad() {
        try {
            if (inputControlsView == null) return;
            boolean show = inputControlsView.getVisibility() != View.VISIBLE;
            if (show) {
                ControlsProfile profile = LegacyPad.ensure(activity, manager, screenW(), screenH());
                if (profile == null) {
                    AppUtils.showToast(activity, ExeText.t("旧按键层配置生成失败", "舊按鍵層配置產生失敗", "Legacy pad profile failed"));
                    return;
                }
                inputControlsView.setProfile(profile);
            }
            inputControlsView.setVisibility(show ? View.VISIBLE : View.GONE);
            AppUtils.showToast(activity, show
                    ? ExeText.t("已显示旧按键层（含鼠标键）", "已顯示舊按鍵層（含滑鼠鍵）", "Legacy pad shown")
                    : ExeText.t("已隐藏旧按键层", "已隱藏舊按鍵層", "Legacy pad hidden"));
        }
        catch (Throwable ignored) {}
    }

    private TextView charKey(final String c) {
        TextView tv = key(c.toUpperCase(), 1, 0x2EFFFFFF, 12);
        tv.setOnClickListener(v -> typeChar(c.charAt(0)));
        return tv;
    }

    private TextView namedKey(final String label, float weight) {
        TextView tv = key(label, weight, label.length() > 2 ? 0x1AFFFFFF : 0x2EFFFFFF, 10);
        tv.setOnClickListener(v -> tapSpecial(label));
        return tv;
    }

    private String fmtSens() {
        return ExeText.t("速度 ", "速度 ", "Speed ") + (Math.round(sensitivity * 10) / 10.0f);
    }

    private void changeSensitivity(float delta) {
        sensitivity = Math.max(0.2f, Math.min(3.0f, Math.round((sensitivity + delta) * 10) / 10.0f));
        applySensitivity();
    }

    private void applySensitivity() {
        try {
            touchpadView.setSensitivity(sensitivity);
            prefs.edit().putFloat("run_cursor_speed", sensitivity).apply();
        }
        catch (Throwable ignored) {}
        if (sensLabel != null) sensLabel.setText(fmtSens());
    }

    private void typeChar(char c) {
        XKeycode code = letterCode(c);
        if (code == null) return;
        final int keysym = c;
        try {
            xServer.injectKeyPress(code, keysym);
            AppUtils.runDelayed(() -> { try { xServer.injectKeyRelease(code); } catch (Throwable ignored) {} }, 40);
        }
        catch (Throwable ignored) {}
    }

    private int keysymOf(String label) {
        switch (label) {
            case "BKSP": return 0xFF08;
            case "DEL": return 0xFFFF;
            case "ENTER": return 0xFF0D;
            case "TAB": return 0xFF09;
            case "ESC": return 0xFF1B;
            case "SPACE": return 0x0020;
            case "←": return 0xFF51;
            case "↑": return 0xFF52;
            case "→": return 0xFF53;
            case "↓": return 0xFF54;
            case "HOME": return 0xFF50;
            case "END": return 0xFF57;
            case "PGUP": return 0xFF55;
            case "PGDN": return 0xFF56;
            case "INS": return 0xFF63;
            case "PRTSC": return 0xFF61;
            case "CAPS": return 0xFFE5;
            case "NUM": return 0xFF7F;
            case "SHIFT": return 0xFFE1;
            case "CTRL": return 0xFFE3;
            case "ALT": return 0xFFE9;
            default: return 0;
        }
    }

    private XKeycode codeOf(String label) {
        switch (label) {
            case "BKSP": return XKeycode.KEY_BKSP;
            case "DEL": return XKeycode.KEY_DEL;
            case "ENTER": return XKeycode.KEY_ENTER;
            case "TAB": return XKeycode.KEY_TAB;
            case "ESC": return XKeycode.KEY_ESC;
            case "SPACE": return XKeycode.KEY_SPACE;
            case "←": return XKeycode.KEY_LEFT;
            case "↑": return XKeycode.KEY_UP;
            case "→": return XKeycode.KEY_RIGHT;
            case "↓": return XKeycode.KEY_DOWN;
            case "HOME": return XKeycode.KEY_HOME;
            case "END": return XKeycode.KEY_END;
            case "PGUP": return XKeycode.KEY_PRIOR;
            case "PGDN": return XKeycode.KEY_NEXT;
            case "INS": return XKeycode.KEY_INSERT;
            case "PRTSC": return XKeycode.KEY_PRTSCN;
            case "CAPS": return XKeycode.KEY_CAPS_LOCK;
            case "NUM": return XKeycode.KEY_NUM_LOCK;
            case "SHIFT": return XKeycode.KEY_SHIFT_L;
            case "CTRL": return XKeycode.KEY_CTRL_L;
            case "ALT": return XKeycode.KEY_ALT_L;
            case "F1": return XKeycode.KEY_F1;
            case "F2": return XKeycode.KEY_F2;
            case "F3": return XKeycode.KEY_F3;
            case "F4": return XKeycode.KEY_F4;
            case "F5": return XKeycode.KEY_F5;
            case "F6": return XKeycode.KEY_F6;
            case "F7": return XKeycode.KEY_F7;
            case "F8": return XKeycode.KEY_F8;
            case "F9": return XKeycode.KEY_F9;
            case "F10": return XKeycode.KEY_F10;
            case "F11": return XKeycode.KEY_F11;
            case "F12": return XKeycode.KEY_F12;
            default: return null;
        }
    }

    private void tapSpecial(String label) {
        XKeycode code = codeOf(label);
        if (code == null) return;
        final int keysym = keysymOf(label);
        final boolean modifier = label.equals("CTRL") || label.equals("ALT") || label.equals("SHIFT");
        try {
            xServer.injectKeyPress(code, keysym);
            if (modifier) {
                AppUtils.runDelayed(() -> { try { xServer.injectKeyRelease(code); } catch (Throwable ignored) {} }, 600);
            }
            else {
                AppUtils.runDelayed(() -> { try { xServer.injectKeyRelease(code); } catch (Throwable ignored) {} }, 60);
            }
        }
        catch (Throwable ignored) {}
    }

    private void click(Pointer.Button button) {
        try {
            xServer.injectPointerButtonPress(button);
            AppUtils.runDelayed(() -> {
                try { xServer.injectPointerButtonRelease(button); } catch (Throwable ignored) {}
            }, 50);
        }
        catch (Throwable ignored) {}
    }

    private XKeycode letterCode(char c) {
        switch (Character.toLowerCase(c)) {
            case 'a': return XKeycode.KEY_A;
            case 'b': return XKeycode.KEY_B;
            case 'c': return XKeycode.KEY_C;
            case 'd': return XKeycode.KEY_D;
            case 'e': return XKeycode.KEY_E;
            case 'f': return XKeycode.KEY_F;
            case 'g': return XKeycode.KEY_G;
            case 'h': return XKeycode.KEY_H;
            case 'i': return XKeycode.KEY_I;
            case 'j': return XKeycode.KEY_J;
            case 'k': return XKeycode.KEY_K;
            case 'l': return XKeycode.KEY_L;
            case 'm': return XKeycode.KEY_M;
            case 'n': return XKeycode.KEY_N;
            case 'o': return XKeycode.KEY_O;
            case 'p': return XKeycode.KEY_P;
            case 'q': return XKeycode.KEY_Q;
            case 'r': return XKeycode.KEY_R;
            case 's': return XKeycode.KEY_S;
            case 't': return XKeycode.KEY_T;
            case 'u': return XKeycode.KEY_U;
            case 'v': return XKeycode.KEY_V;
            case 'w': return XKeycode.KEY_W;
            case 'x': return XKeycode.KEY_X;
            case 'y': return XKeycode.KEY_Y;
            case 'z': return XKeycode.KEY_Z;
            default: return null;
        }
    }

    private void combo(String label) {
        String[] parts = label.split("\\+");
        ArrayList<XKeycode> hold = new ArrayList<>();
        XKeycode main = null;
        for (String part : parts) {
            String p = part.trim();
            if (p.equalsIgnoreCase("Ctrl")) hold.add(XKeycode.KEY_CTRL_L);
            else if (p.equalsIgnoreCase("Alt")) hold.add(XKeycode.KEY_ALT_L);
            else if (p.equalsIgnoreCase("Shift")) hold.add(XKeycode.KEY_SHIFT_L);
            else if (p.equalsIgnoreCase("Del")) main = XKeycode.KEY_DEL;
            else if (p.equalsIgnoreCase("Tab")) main = XKeycode.KEY_TAB;
            else if (p.equalsIgnoreCase("F4")) main = XKeycode.KEY_F4;
            else if (p.length() == 1) main = letterCode(p.charAt(0));
        }
        if (main == null) return;
        final XKeycode target = main;
        try {
            for (XKeycode k : hold) xServer.injectKeyPress(k);
            AppUtils.runDelayed(() -> {
                try {
                    xServer.injectKeyPress(target);
                    AppUtils.runDelayed(() -> {
                        try { xServer.injectKeyRelease(target); } catch (Throwable ignored) {}
                        for (XKeycode k : hold) {
                            try { xServer.injectKeyRelease(k); } catch (Throwable ignored) {}
                        }
                    }, 60);
                }
                catch (Throwable ignored) {}
            }, 40);
        }
        catch (Throwable ignored) {}
    }
}
