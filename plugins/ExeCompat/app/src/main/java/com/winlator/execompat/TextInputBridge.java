package com.winlator.execompat;

import android.content.Context;
import android.os.Build;
import android.text.InputType;
import android.view.KeyEvent;
import android.view.ViewGroup;
import android.view.inputmethod.BaseInputConnection;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;

import androidx.appcompat.app.AppCompatActivity;

import com.winlator.xserver.XKeycode;
import com.winlator.xserver.XServer;

/**
 * 1.4.0049：软键盘 / 实体键盘（IME）到 X 的文字桥。
 *
 * 之前点「实体键盘」只是把输入法唤起来，但屏幕里没有可编辑控件，
 * 提交的文字和退格都被 IME 自己吞掉了，所以「删不掉」。
 * 这里放一个 1dp 的隐藏输入框：把 commitText 逐字转成按键注入，
 * 把 deleteSurroundingText / KEYCODE_DEL 明确转成退格键，组合键原样转给 X。
 */
public class TextInputBridge {

    public static EditText install(AppCompatActivity activity, ViewGroup root, XServer xServer) {
        BridgedEditText input = new BridgedEditText(activity, xServer);
        input.setBackgroundColor(0x00000000);
        input.setTextColor(0x00000000);
        input.setCursorVisible(false);
        input.setAlpha(0.02f);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        input.setSingleLine(false);
        input.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_FLAG_NO_FULLSCREEN
                | EditorInfo.IME_ACTION_NONE);
        root.addView(input, new ViewGroup.LayoutParams(1, 1));
        return input;
    }

    private static void sendChar(XServer xServer, char c) {
        try {
            if (c == '\n' || c == '\r') {
                xServer.injectKeyPress(XKeycode.KEY_ENTER, 0xFF0D);
                xServer.injectKeyRelease(XKeycode.KEY_ENTER);
                return;
            }
            if (c == '\b') {
                backspace(xServer, 1);
                return;
            }
            // 交给 Keyboard 的自定义键码通道，按键位注入真实字符
            KeyEvent event = new KeyEvent(System.currentTimeMillis(), String.valueOf(c), 0, 0);
            xServer.keyboard.onKeyEvent(event);
        }
        catch (Throwable ignored) {}
    }

    private static void backspace(XServer xServer, int times) {
        for (int i = 0; i < Math.max(1, times); i++) {
            try {
                xServer.injectKeyPress(XKeycode.KEY_BKSP, 0xFF08);
                xServer.injectKeyRelease(XKeycode.KEY_BKSP);
            }
            catch (Throwable ignored) {}
        }
    }

    /** 自定义输入连接：把 IME 的删除与组合操作映射到 X。 */
    public static class BridgedEditText extends EditText {
        private final XServer xServer;

        public BridgedEditText(Context context, XServer xServer) {
            super(context);
            this.xServer = xServer;
        }

        @Override
        public InputConnection onCreateInputConnection(EditorInfo outAttrs) {
            InputConnection base = super.onCreateInputConnection(outAttrs);
            if (base == null) return null;
            outAttrs.inputType |= InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS;
            return new BaseInputConnection(this, true) {
                @Override
                public boolean commitText(CharSequence text, int newCursorPosition) {
                    if (text != null) for (int i = 0; i < text.length(); i++) sendChar(xServer, text.charAt(i));
                    return true;
                }

                @Override
                public boolean setComposingText(CharSequence text, int newCursorPosition) {
                    return true; // 组合中的拼音不上屏，等 commitText
                }

                @Override
                public boolean finishComposingText() {
                    return true;
                }

                @Override
                public boolean deleteSurroundingText(int beforeLength, int afterLength) {
                    backspace(xServer, beforeLength);
                    return true;
                }

                @Override
                public boolean sendKeyEvent(KeyEvent event) {
                    try {
                        if (event.getKeyCode() == KeyEvent.KEYCODE_DEL) {
                            if (event.getAction() == KeyEvent.ACTION_DOWN) backspace(xServer, 1);
                            return true;
                        }
                    }
                    catch (Throwable ignored) {}
                    return super.sendKeyEvent(event);
                }
            };
        }
    }

    public static void show(AppCompatActivity activity, EditText input) {
        try {
            input.requestFocus();
            InputMethodManager imm = (InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm == null) return;
            if (Build.VERSION.SDK_INT > Build.VERSION_CODES.Q) {
                activity.getWindow().getDecorView().postDelayed(
                        () -> imm.showSoftInput(input, InputMethodManager.SHOW_FORCED), 200L);
            }
            else imm.showSoftInput(input, InputMethodManager.SHOW_FORCED);
        }
        catch (Throwable ignored) {}
    }
}
