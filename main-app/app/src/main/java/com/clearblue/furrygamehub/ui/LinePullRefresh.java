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
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

/**
 * 下拉刷新：不用系统圆形转圈，也不抄大厂那套。
 * 顶部是一排会随手指拉伸、回弹、跑动的彩色细线；松手达到阈值才刷新。
 */
public class LinePullRefresh extends FrameLayout {

    private final Palette p;
    private final View content;
    private final RefreshLineView bar;
    private final int barH;
    private final int slop;

    private Runnable onRefresh;
    private float downY;
    private float downX;
    private float pull;
    private boolean armed;
    private boolean dragging;
    private boolean refreshing;

    public LinePullRefresh(Context c, Palette p, View content) {
        super(c);
        this.p = p;
        this.content = content;
        barH = Ui.dp(c, 76);
        slop = Ui.dp(c, 8);
        setClipChildren(true);

        bar = new RefreshLineView(c, p);
        // 内容先加，彩线后加：下拉时彩线必须压在内容上，不能被列表盖住。
        addView(content, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        addView(bar, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, barH));
        bar.setTranslationY(-barH);
    }

    /** 由内层滚动体（BounceScrollView）代跑：手指已经在它那边被接管，这里只负责画彩线和触发。 */
    public void externalPull(float ratio) {
        if (refreshing) return;
        float px = Math.max(0, Math.min(1f, ratio)) * barH;
        pull = px;
        bar.setProgress(Math.max(0f, Math.min(1f, ratio)));
        bar.setTranslationY(-barH + px);
        content.setTranslationY(px * 0.35f);
        requestGlass();
    }

    /** 松手：够了就跑刷新，不够就缩回去。 */
    public void externalRelease(boolean fire) {
        if (refreshing) return;
        if (fire) {
            armed = true;
            final Runnable r = action();
            armed = false;
            if (r != null) {
                /* 页面重建会拆掉正在派发触摸的整棵视图树：放到下一帧更稳 */
                post(new Runnable() {
                    @Override public void run() {
                        try { r.run(); } catch (Throwable ignored) {}
                    }
                });
                postDelayed(new Runnable() {
                    @Override public void run() { reset(); }
                }, 700);
                return;
            }
        }
        pull = 0;
        bar.setTranslationY(-barH);
        bar.setProgress(0f);
        content.setTranslationY(0f);
    }

    /** 真正要做的事：不传就用「当前页重载」，传了就用调用方的。 */
    public void setOnRefresh(Runnable r) {
        onRefresh = r;
    }

    private Runnable action() {
        if (onRefresh != null) return onRefresh;
        Context c = getContext();
        if (c instanceof Refreshable) {
            final Refreshable r = (Refreshable) c;
            return new Runnable() {
                @Override public void run() { r.reload(); }
            };
        }
        if (c instanceof Activity && c instanceof Pages.Host) {
            /* 页面挂在主界面上但自己不是 Refreshable：让宿主重画当前栏目 */
            final Activity a = (Activity) c;
            return new Runnable() {
                @Override public void run() {
                    if (a instanceof MainActivity) ((MainActivity) a).reloadCurrent();
                }
            };
        }
        return null;
    }

    /** 内容是否已经帖在顶部：往外层容器里找真正的滚动体，而不是问外壳自己。 */
    private boolean atTop() {
        if (content.canScrollVertically(-1)) return false;
        View inner = findScroll(content);
        return inner == null || !inner.canScrollVertically(-1);
    }

    private static View findScroll(View v) {
        if (v == null) return null;
        if (v instanceof android.widget.ScrollView
                || v instanceof android.widget.ListView
                || v instanceof android.widget.GridView
                || v.getClass().getName().contains("RecyclerView")) return v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View r = findScroll(g.getChildAt(i));
                if (r != null) return r;
            }
        }
        return null;
    }

    private void setPull(float px) {
        pull = Math.max(0, Math.min(px, barH * 1.35f));
        bar.setProgress(pull / barH);
        bar.setTranslationY(-barH + pull);
        content.setTranslationY(pull * 0.35f);
        requestGlass();
    }

    private void requestGlass() {
        View page = GlassPageCapture.findRoot(this);
        if (page != null) GlassPageCapture.requestScroll(page);
    }

    private void reset() {
        refreshing = false;
        pull = 0;
        bar.setState(RefreshLineView.STATE_PULL);
        bar.animate().translationY(-barH).setDuration(220).start();
        final View page = GlassPageCapture.findRoot(this);
        content.animate().translationY(0).setDuration(220)
                .withEndAction(new Runnable() {
                    @Override public void run() {
                        if (page != null) GlassPageCapture.request(page);
                    }
                }).start();
    }

    private void startRefresh() {
        if (refreshing) return;
        refreshing = true;
        bar.setState(RefreshLineView.STATE_RUNNING);
        bar.animate().translationY(0).setDuration(180).start();
        final View page = GlassPageCapture.findRoot(this);
        content.animate().translationY(barH * 0.55f).setDuration(180)
                .withEndAction(new Runnable() {
                    @Override public void run() {
                        if (page != null) GlassPageCapture.request(page);
                    }
                }).start();
        final Runnable act = action();
        if (act != null) {
            /* 回调可能同步就把整页重建掉，这里放到下一帧，先让彩线动画跑起来 */
            post(new Runnable() {
                @Override public void run() {
                    try { act.run(); } catch (Throwable ignored) {}
                }
            });
        }
        postDelayed(new Runnable() {
            @Override
            public void run() {
                bar.setState(RefreshLineView.STATE_DONE);
                postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        reset();
                    }
                }, 360);
            }
        }, 820);
    }

    /** 内层是自绘回弹滚动体时，手势归它管：它会把拉伸量和松手回传给这里，避免两层抢同一个手势。 */
    private boolean innerBounce() {
        View inner = findScroll(content);
        return inner instanceof BounceScrollView;
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        if (innerBounce()) return false;
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downY = ev.getY();
                downX = ev.getX();
                armed = !refreshing && atTop();
                dragging = false;
                return false;
            case MotionEvent.ACTION_MOVE:
                float dy = ev.getY() - downY;
                float dx = ev.getX() - downX;
                if (armed && dy > slop && Math.abs(dy) > Math.abs(dx)) {
                    dragging = true;
                    bar.setState(RefreshLineView.STATE_PULL);
                    return true;
                }
                return false;
            default:
                return false;
        }
    }

    /** 无障碍：TalkBack 只认 performClick，覆写了 onTouchEvent 的类必须补上这一条，行为不变。 */
    @Override public boolean performClick() {
        return super.performClick();
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (refreshing) return true;
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downY = ev.getY();
                return true;
            case MotionEvent.ACTION_MOVE:
                if (dragging || pull > 0) {
                    setPull(ev.getY() - downY);
                    bar.setState(pull >= barH * 0.62f
                            ? RefreshLineView.STATE_READY : RefreshLineView.STATE_PULL);
                    return true;
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (pull >= barH * 0.62f) startRefresh();
                else reset();
                dragging = false;
                armed = false;
                return true;
        }
        return super.onTouchEvent(ev);
    }

    /** 顶部不是圆环：是三段渐变彩条 + 会跑的菱形粒子，拉、放、刷新各有不同动作。 */
    private static class RefreshLineView extends View {
        static final int STATE_PULL = 0;
        static final int STATE_READY = 1;
        static final int STATE_RUNNING = 2;
        static final int STATE_DONE = 3;

        private final Palette p;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private float progress;
        private int state = STATE_PULL;
        private long start;

        RefreshLineView(Context c, Palette p) {
            super(c);
            this.p = p;
            paint.setStrokeCap(Paint.Cap.ROUND);
            textPaint.setTextSize(Ui.dp(c, 11.5f));
            textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            textPaint.setTextAlign(Paint.Align.CENTER);
            start = System.currentTimeMillis();
        }

        void setProgress(float v) {
            progress = Math.max(0f, Math.min(1.2f, v));
            invalidate();
        }

        void setState(int s) {
            state = s;
            if (s == STATE_RUNNING) progress = 1f;
            if (s == STATE_DONE) progress = 0f;
            start = System.currentTimeMillis();
            invalidate();
        }

        private CharSequence label(Context c) {
            switch (state) {
                case STATE_READY: return c.getString(R.string.refresh_release);
                case STATE_RUNNING: return c.getString(R.string.refresh_running);
                case STATE_DONE: return c.getString(R.string.refresh_done);
                default: return c.getString(R.string.refresh_pull);
            }
        }

        private void diamond(Canvas canvas, float x, float y, float r) {
            path.reset();
            path.moveTo(x, y - r); path.lineTo(x + r, y);
            path.lineTo(x, y + r); path.lineTo(x - r, y);
            path.close();
            canvas.drawPath(path, paint);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            Context c = getContext();
            float w = getWidth();
            float cx = w / 2f;
            float t = (System.currentTimeMillis() - start) / 1000f;
            float pv = (state == STATE_RUNNING) ? 1f : Math.max(0f, Math.min(1f, progress));
            int alpha = (int) (110 + 130 * pv);

            // 三段彩条：从中心向两边生长，刷新时像三条并排的墨线在呼吸。
            int[] colors = {p.primary, p.deep, p.chipText};
            paint.setStyle(Paint.Style.FILL);
            for (int i = 0; i < 3; i++) {
                float y = Ui.dp(c, 17 + i * 10);
                float wave = (state == STATE_RUNNING)
                        ? (float) Math.sin(t * 5.0f + i * 1.3f) * Ui.dp(c, 7) : 0f;
                float breathe = (state == STATE_RUNNING)
                        ? 0.86f + 0.14f * (float) Math.sin(t * 3.4f + i) : 1f;
                float len = Math.max(Ui.dp(c, 18), w * (0.20f + 0.56f * pv) * breathe)
                        * (1f - i * 0.10f);
                float left = cx - len / 2f + wave;
                float right = cx + len / 2f + wave;
                LinearGradient sh = new LinearGradient(left, 0, right, 0,
                        new int[]{colors[i], p.primary, colors[i]},
                        new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP);
                paint.setShader(sh);
                paint.setAlpha(i == 0 ? alpha : alpha / 2 + 60);
                canvas.drawRoundRect(left, y, right, y + Ui.dp(c, 3.2f),
                        Ui.dp(c, 4), Ui.dp(c, 4), paint);
            }
            paint.setShader(null);

            // 刷新时的小菱形从左往右穿过三条线；不是圆点，也不是转圈。
            if (state == STATE_RUNNING || state == STATE_READY || state == STATE_PULL) {
                paint.setColor(p.primary);
                paint.setAlpha(alpha);
                float baseY = Ui.dp(c, 47);
                int n = 5;
                for (int i = 0; i < n; i++) {
                    float q = (t * 0.55f + i / (float) n) % 1f;
                    float x = w * (0.18f + 0.64f * q);
                    float y = baseY + (float) Math.sin((q + i * 0.2f) * Math.PI * 2f) * Ui.dp(c, 3);
                    diamond(canvas, x, y, Ui.dp(c, 2.6f));
                }
            } else {
                // 完成时：三条短线在中心合拢，像把彩线收进一个结。
                paint.setColor(p.deep);
                paint.setAlpha(80);
                for (int i = 0; i < 3; i++) {
                    float len = Ui.dp(c, 16 + i * 6);
                    canvas.drawRoundRect(cx - len / 2, Ui.dp(c, 45 + i * 3),
                            cx + len / 2, Ui.dp(c, 47.5f + i * 3),
                            Ui.dp(c, 2), Ui.dp(c, 2), paint);
                }
            }

            textPaint.setColor(p.textSub);
            textPaint.setAlpha(Math.max(120, alpha));
            canvas.drawText(label(c).toString(), cx, Ui.dp(c, 68), textPaint);
            if (state == STATE_RUNNING) postInvalidateOnAnimation();
        }
    }
}
