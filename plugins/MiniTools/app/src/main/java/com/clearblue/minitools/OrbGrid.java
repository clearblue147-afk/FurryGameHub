package com.clearblue.minitools;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.text.TextPaint;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/**
 * 圆球排版：一个自绘 View 铺满整页，每个工具一颗 40px 的球，
 * 球名写在球的正下方，文字中线与球心对齐，超宽自动换行、最多两行，最后一行省略号，绝不溢出屏幕。
 */
public class OrbGrid extends View {

    public interface OnPick {
        void onPick(Tool t);
    }

    /** 球的直径：20px 再加 20px。 */
    public static final int BALL_PX = 40;

    private final List<Tool> data = new ArrayList<>();
    private final TextPaint namePaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Paint emptyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Palette p;
    private OnPick onPick;
    private String emptyText = "";
    private int cols = 4;
    private int cellW;
    private int cellH;
    private float density;

    public OrbGrid(Context c, Palette p) {
        super(c);
        this.p = p;
        density = c.getResources().getDisplayMetrics().density;
        namePaint.setTextSize(10.5f * density);
        namePaint.setColor(p.text);
        namePaint.setTextAlign(Paint.Align.CENTER);
        emptyPaint.setColor(p.textSub);
        emptyPaint.setTextSize(13f * density);
        emptyPaint.setTextAlign(Paint.Align.CENTER);
        setBackgroundColor(0x00000000);
    }

    public void setOnPick(OnPick l) { onPick = l; }

    public void setPalette(Palette palette) {
        p = palette;
        namePaint.setColor(p.text);
        emptyPaint.setColor(p.textSub);
        invalidate();
    }

    public void setData(List<Tool> list, String empty) {
        data.clear();
        if (list != null) data.addAll(list);
        emptyText = empty == null ? "" : empty;
        requestLayout();
        invalidate();
        animate().cancel();
        setAlpha(0f);
        setTranslationY(dp(10));
        animate().alpha(1f).translationY(0f).setDuration(260).start();
    }

    public int size() { return data.size(); }

    private int dp(float v) { return (int) (v * density + 0.5f); }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int w = MeasureSpec.getSize(wSpec);
        if (w <= 0) w = getResources().getDisplayMetrics().widthPixels;
        cols = Math.max(2, w / dp(86));
        cellW = w / cols;
        cellH = BALL_PX + dp(6) + dp(15) * 2 + dp(10);
        int rows = (data.size() + cols - 1) / cols;
        setMeasuredDimension(w, Math.max(dp(140), rows * cellH + dp(8)));
    }

    private List<String> wrap(String s, float maxW, int maxLines) {
        List<String> out = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (namePaint.measureText(line.toString() + ch) > maxW && line.length() > 0) {
                out.add(line.toString());
                line.setLength(0);
                if (out.size() == maxLines) {
                    // 后面还有内容：把剩余部分塞进最后一行并省略
                    String rest = s.substring(i);
                    String last = out.remove(out.size() - 1);
                    out.add(ellipsize(last + rest, maxW));
                    return out;
                }
            }
            line.append(ch);
        }
        if (line.length() > 0) out.add(line.toString());
        return out;
    }

    private String ellipsize(String s, float maxW) {
        String dots = "…";
        if (namePaint.measureText(s) <= maxW) return s;
        int end = s.length();
        while (end > 0 && namePaint.measureText(s.substring(0, end) + dots) > maxW) end--;
        return s.substring(0, Math.max(0, end)) + dots;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (data.isEmpty()) {
            if (!emptyText.isEmpty()) {
                canvas.drawText(emptyText, getWidth() / 2f, dp(70), emptyPaint);
            }
            return;
        }
        int top = 0, bottom = getHeight();
        Rect clip = canvas.getClipBounds();
        if (clip != null) { top = clip.top; bottom = clip.bottom; }
        int firstRow = Math.max(0, top / cellH);
        int lastRow = Math.min((data.size() + cols - 1) / cols - 1, bottom / cellH + 1);
        float maxW = cellW - dp(8);
        for (int r = firstRow; r <= lastRow; r++) {
            for (int cIdx = 0; cIdx < cols; cIdx++) {
                int i = r * cols + cIdx;
                if (i >= data.size()) break;
                Tool t = data.get(i);
                float cx = cIdx * cellW + cellW / 2f;
                float cy = r * cellH + BALL_PX / 2f + dp(4);
                Orb.draw(canvas, cx, cy, BALL_PX / 2f, t, p);
                List<String> lines = wrap(t.name(getContext()), maxW, 2);
                float ty = cy + BALL_PX / 2f + dp(13);
                for (String line : lines) {
                    canvas.drawText(line, cx, ty, namePaint);
                    ty += dp(13);
                }
            }
        }
    }

    private int indexAt(float x, float y) {
        int c = (int) (x / cellW);
        int r = (int) (y / cellH);
        if (c < 0 || c >= cols || r < 0) return -1;
        int i = r * cols + c;
        return i < data.size() ? i : -1;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) return true;
        if (e.getActionMasked() == MotionEvent.ACTION_UP) {
            int i = indexAt(e.getX(), e.getY());
            if (i >= 0 && onPick != null) {
                performClick();
                onPick.onPick(data.get(i));
                return true;
            }
        }
        return super.onTouchEvent(e);
    }

    @Override
    public boolean performClick() { super.performClick(); return true; }
}
