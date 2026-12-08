package com.clearblue.zihai;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.Editable;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputConnectionWrapper;
import android.widget.EditText;

/** 带右侧叉号的搜索框；同时兜底 IME 退格。 */
public class SearchEditText extends EditText {
    private final Paint xPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean xDown;
    private int reserved;

    public SearchEditText(Context c) { super(c); init(); }

    private void init() {
        reserved = dp(34);
        xPaint.setColor(0xFF6F837B);
        xPaint.setStrokeWidth(dp(1.7f));
        xPaint.setStyle(Paint.Style.STROKE);
        setSingleLine(true);
    }

    public void setClearColor(int c) { xPaint.setColor(c); }

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override public void setPadding(int l, int t, int r, int b) {
        super.setPadding(l, t, r + reserved, b);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (length() == 0) return;
        float cx = getWidth() - reserved / 2f - dp(3);
        float cy = getHeight() / 2f;
        float r = dp(5.2f);
        xPaint.setAlpha(isFocused() ? 210 : 150);
        canvas.drawLine(cx - r, cy - r, cx + r, cy + r, xPaint);
        canvas.drawLine(cx + r, cy - r, cx - r, cy + r, xPaint);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX(), y = e.getY();
        boolean inX = length() > 0 && x >= getWidth() - reserved - dp(4)
                && y >= 0 && y <= getHeight();
        if (inX) {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { xDown = true; return true; }
            if (e.getActionMasked() == MotionEvent.ACTION_UP) {
                if (xDown) { xDown = false; setText(""); }
                return true;
            }
            if (e.getActionMasked() == MotionEvent.ACTION_CANCEL) { xDown = false; return true; }
            return true;
        }
        return super.onTouchEvent(e);
    }

    @Override public InputConnection onCreateInputConnection(EditorInfo outAttrs) {
        InputConnection base = super.onCreateInputConnection(outAttrs);
        if (base == null) return null;
        return new InputConnectionWrapper(base, true) {
            @Override public boolean deleteSurroundingText(int before, int after) {
                if (before > 0 && deleteBefore(before)) return true;
                if (after > 0 && deleteAfter(after)) return true;
                return super.deleteSurroundingText(before, after);
            }
            @Override public boolean sendKeyEvent(KeyEvent event) {
                if (event.getKeyCode() == KeyEvent.KEYCODE_DEL
                        && event.getAction() == KeyEvent.ACTION_DOWN) {
                    if (deleteBefore(1)) return true;
                }
                return super.sendKeyEvent(event);
            }
        };
    }

    private boolean deleteBefore(int count) {
        Editable ed = getText();
        if (ed == null) return false;
        int s = getSelectionStart(), e = getSelectionEnd();
        if (s < 0 || e < 0) { s = e = ed.length(); }
        if (s != e) { ed.delete(Math.min(s, e), Math.max(s, e)); return true; }
        if (s == 0) return true;
        ed.delete(Math.max(0, s - count), s);
        return true;
    }

    private boolean deleteAfter(int count) {
        Editable ed = getText();
        if (ed == null) return false;
        int s = getSelectionStart(), e = getSelectionEnd();
        if (s < 0 || e < 0) return false;
        if (s != e) { ed.delete(Math.min(s, e), Math.max(s, e)); return true; }
        if (s >= ed.length()) return true;
        ed.delete(s, Math.min(ed.length(), s + count));
        return true;
    }
}
