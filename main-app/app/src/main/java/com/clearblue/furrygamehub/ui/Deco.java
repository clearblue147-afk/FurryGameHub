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

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;
import android.widget.FrameLayout;

/**
 * 主页上的纯绘制装饰：斜纹底纹与淡淡的手机轮廓。
 * 只用 framework 的 Canvas，不引入任何图片资源，深浅主题都靠传入的颜色自行适配。
 */
public final class Deco {

    private Deco() {
    }

    /** 45° 斜纹：铺在页头薄荷面板与深色卡上，圆角内裁切，线条不会画到圆角外面。 */
    public static class Hatch extends View {

        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path clip = new Path();
        private final RectF box = new RectF();
        private final float gap;
        private final float radius;

        public Hatch(Context c, int color, float radiusDp, float gapDp, float strokeDp) {
            super(c);
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(color);
            paint.setStrokeWidth(Math.max(1f, Ui.dp(c, strokeDp)));
            paint.setStrokeCap(Paint.Cap.BUTT);
            gap = Math.max(Ui.dp(c, 4), Ui.dp(c, gapDp));
            radius = Ui.dp(c, radiusDp);
            setWillNotDraw(false);
        }

        @Override
        protected void onDraw(Canvas cv) {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0 || gap <= 0) return;
            box.set(0, 0, w, h);
            clip.reset();
            clip.addRoundRect(box, radius, radius, Path.Direction.CW);
            cv.save();
            cv.clipPath(clip);
            for (float x = -h; x <= w + h; x += gap) {
                cv.drawLine(x, h, x + h, 0, paint);
            }
            cv.restore();
        }
    }

    /**
     * 薄荷面板：圆角底色 + 斜纹都画在 onDraw 里，不再放一个 MATCH_PARENT 的装饰子 view——
     * 否则在 wrap_content 的容器里，那个子 view 会被撑到父容器的最大高度，面板跟着变成整屏高。
     */
    public static class Panel extends FrameLayout {

        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path clip = new Path();
        private final RectF box = new RectF();
        private final float gap;
        private final float radius;
        private final Path band = new Path();

        public Panel(Context c, int bgColor, float radiusDp, int hatchColor, float gapDp, float strokeDp) {
            super(c);
            setBackground(Ui.bg(c, bgColor, radiusDp));
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(hatchColor);
            paint.setStrokeWidth(Math.max(1f, Ui.dp(c, strokeDp)));
            gap = Math.max(Ui.dp(c, 4), Ui.dp(c, gapDp));
            radius = Ui.dp(c, radiusDp);
            setWillNotDraw(false);
        }

        @Override
        protected void onDraw(Canvas cv) {
            super.onDraw(cv);
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0 || gap <= 0) return;
            box.set(0, 0, w, h);
            clip.reset();
            clip.addRoundRect(box, radius, radius, Path.Direction.CW);
            cv.save();
            cv.clipPath(clip);
            /* 斜纹只铺右侧那条斜带，左边整片留白给标题，与参考图一致 */
            band.reset();
            band.moveTo(w * 0.40f, 0);
            band.lineTo(w, 0);
            band.lineTo(w, h);
            band.lineTo(w * 0.74f, h);
            cv.clipPath(band);
            for (float x = -h; x <= w + h; x += gap) {
                cv.drawLine(x, h, x + h, 0, paint);
            }
            cv.restore();
        }
    }

    /** 分段虚线：功能一览每个格子里标题下面那道细虚线。 */
    public static class DashLine extends View {

        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        public DashLine(Context c, int color, float strokeDp) {
            super(c);
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(color);
            paint.setStrokeWidth(Math.max(1f, Ui.dp(c, strokeDp)));
            paint.setAlpha(0x99);
            paint.setPathEffect(new android.graphics.DashPathEffect(
                    new float[]{Ui.dp(c, 4), Ui.dp(c, 4)}, 0f));
            setWillNotDraw(false);
        }

        @Override
        protected void onDraw(Canvas cv) {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;
            cv.drawLine(0, h / 2f, w, h / 2f, paint);
        }
    }

    /**
     * 软件详情卡右侧那台淡手机：按智能手机的画法——圆角机身、几乎铺满的屏幕、
     * 顶部居中的前置摄像头开孔、状态栏、底部手势条，右侧还有电源与音量键。
     */
    /**
     * 软件详情右侧那台淡设备：按识别出的机型与方向换画法——
     * 竖屏手机是窄长机身、顶部居中打孔、右侧电源与音量键；
     * 横屏手机把机身横过来、孔位与按键跟着转到侧边；
     * 平板竖屏是宽机身、屏占比更高、边框更细；
     * 平板横屏再横过来，内容改成左右两栏。
     */
    public static class GhostPhone extends View {

        public static final int PHONE_PORTRAIT = 0;
        public static final int PHONE_LANDSCAPE = 1;
        public static final int TABLET_PORTRAIT = 2;
        public static final int TABLET_LANDSCAPE = 3;

        private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint soft = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint accent = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint solid = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path shape = new Path();
        private final RectF box = new RectF();
        private final int form;

        public GhostPhone(Context c, int lineColor, int accentColor) {
            this(c, lineColor, accentColor, PHONE_PORTRAIT);
        }

        public GhostPhone(Context c, int lineColor, int accentColor, int form) {
            super(c);
            this.form = form;
            line.setStyle(Paint.Style.STROKE);
            line.setColor(lineColor);
            line.setStrokeWidth(Math.max(1f, Ui.dp(c, 1.1f)));
            soft.setStyle(Paint.Style.FILL);
            soft.setColor((accentColor & 0x00FFFFFF) | 0x1F000000);
            accent.setStyle(Paint.Style.FILL);
            accent.setColor((accentColor & 0x00FFFFFF) | 0x55000000);
            solid.setStyle(Paint.Style.FILL);
            solid.setColor(lineColor);
            setWillNotDraw(false);
        }

        @Override
        protected void onDraw(Canvas cv) {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;
            Context c = getContext();

            boolean tablet = form == TABLET_PORTRAIT || form == TABLET_LANDSCAPE;
            boolean land = form == PHONE_LANDSCAPE || form == TABLET_LANDSCAPE;

            float edge = Ui.dp(c, tablet ? 2f : 3f);
            float bodyRadius = Ui.dp(c, tablet ? 9f : 13f);
            float bezel = Ui.dp(c, tablet ? 5f : 3f);

            /* 机身 */
            box.set(edge, edge, w - edge, h - edge);
            round(cv, box, bodyRadius);
            cv.drawPath(shape, line);

            /* 实体键：竖屏在右侧竖排，横屏转到上侧横排 */
            if (land) {
                sideKey(cv, w / 2f + Ui.dp(c, tablet ? 2f : 6f), 0, Ui.dp(c, tablet ? 18f : 16f),
                        edge, c);
                sideKey(cv, w / 2f - Ui.dp(c, tablet ? 22f : 22f), 0, Ui.dp(c, tablet ? 28f : 22f),
                        edge, c);
            } else {
                sideKey(cv, w - edge, h - Ui.dp(c, tablet ? 46f : 42f), edge,
                        Ui.dp(c, tablet ? 16f : 14f), c);
                sideKey(cv, w - edge, h - Ui.dp(c, tablet ? 70f : 62f), edge,
                        Ui.dp(c, tablet ? 24f : 20f), c);
            }

            /* 屏幕 */
            float sl = edge + bezel;
            float st = edge + (land ? Ui.dp(c, 3f) : Ui.dp(c, 5f));
            float sr = w - edge - bezel;
            float sb = h - edge - (land ? Ui.dp(c, 4f) : Ui.dp(c, 7f));
            box.set(sl, st, sr, sb);
            round(cv, box, bodyRadius - Ui.dp(c, 3f));
            cv.drawPath(shape, soft);
            cv.drawPath(shape, line);

            /* 前摄：竖屏顶部居中，横屏贴左侧居中 */
            if (land) {
                cv.drawCircle(sl + Ui.dp(c, 5), (st + sb) / 2f, Ui.dp(c, 1.6f), solid);
            } else {
                cv.drawCircle((sl + sr) / 2f, st + Ui.dp(c, 5), Ui.dp(c, 1.6f), solid);
            }

            /* 状态栏：竖屏在顶部一行，横屏贴屏幕左侧一列 */
            float inner = Ui.dp(c, 6);
            if (land) {
                rrect(cv, sl + Ui.dp(c, 10), st + inner, sl + Ui.dp(c, 12),
                        sb - inner, Ui.dp(c, 1), solid);
            } else {
                rrect(cv, sl + inner, st + Ui.dp(c, 9), sr - inner, st + Ui.dp(c, 10.4f),
                        Ui.dp(c, 1), solid);
            }

            /* 内容：手机一列、平板两列；横屏时内容横向铺开 */
            if (land) {
                contentLandscape(cv, c, sl + Ui.dp(c, 14), st + Ui.dp(c, 10),
                        sr - Ui.dp(c, 8), sb - Ui.dp(c, 8), tablet);
            } else if (tablet) {
                contentTablet(cv, c, sl + inner, st + Ui.dp(c, 16), sr - inner, sb - Ui.dp(c, 12));
            } else {
                contentPhone(cv, c, sl + inner, st + Ui.dp(c, 16), sr - inner, sb - Ui.dp(c, 12));
            }

            /* 底部手势条（横屏改在右侧竖条） */
            if (land) {
                rrect(cv, sr - Ui.dp(c, 7), (st + sb) / 2f - Ui.dp(c, 9),
                        sr - Ui.dp(c, 5), (st + sb) / 2f + Ui.dp(c, 9), Ui.dp(c, 1), accent);
            } else {
                rrect(cv, (sl + sr) / 2f - Ui.dp(c, tablet ? 12f : 9f), sb - Ui.dp(c, 5),
                        (sl + sr) / 2f + Ui.dp(c, tablet ? 12f : 9f), sb - Ui.dp(c, 3),
                        Ui.dp(c, 1), accent);
            }
        }

        /** 竖屏手机的内容：一个图标块 + 两行文字 + 两块内容条。 */
        private void contentPhone(Canvas cv, Context c, float l, float t, float r, float b) {
            float ww = r - l;
            rrect(cv, l, t, l + Ui.dp(c, 9), t + Ui.dp(c, 9), Ui.dp(c, 3), accent);
            rrect(cv, l + Ui.dp(c, 11), t + Ui.dp(c, 1), r, t + Ui.dp(c, 3.4f), Ui.dp(c, 1), solid);
            rrect(cv, l + Ui.dp(c, 11), t + Ui.dp(c, 5.6f), r - Ui.dp(c, 8), t + Ui.dp(c, 8),
                    Ui.dp(c, 1), solid);
            float y = t + Ui.dp(c, 16);
            rrect(cv, l, y, r, y + Math.min(Ui.dp(c, 12), (b - y) * 0.35f), Ui.dp(c, 4), soft);
            float y2 = y + Math.min(Ui.dp(c, 16), (b - y) * 0.45f);
            if (y2 < b - Ui.dp(c, 6)) {
                rrect(cv, l, y2, r, Math.min(b - Ui.dp(c, 4), y2 + Ui.dp(c, 12)), Ui.dp(c, 4), soft);
            }
            /* 底部一列小方块，像缩略图 */
            float thumb = (ww - Ui.dp(c, 4)) / 2f;
            float ty = Math.min(b - Ui.dp(c, 14), y2 + Ui.dp(c, 18));
            if (ty > y2) {
                rrect(cv, l, ty, l + thumb, ty + Ui.dp(c, 10), Ui.dp(c, 3), accent);
                rrect(cv, l + thumb + Ui.dp(c, 4), ty, r, ty + Ui.dp(c, 10), Ui.dp(c, 3), accent);
            }
        }

        /** 竖屏平板：缩放版的手机内容，改两列，屏更大、留白更多。 */
        private void contentTablet(Canvas cv, Context c, float l, float t, float r, float b) {
            float ww = r - l;
            float half = (ww - Ui.dp(c, 8)) / 2f;
            float icon = Ui.dp(c, 11);
            rrect(cv, l, t, l + icon, t + icon, Ui.dp(c, 3), accent);
            rrect(cv, l + icon + Ui.dp(c, 8), t + Ui.dp(c, 1), l + half, t + Ui.dp(c, 4),
                    Ui.dp(c, 1), solid);
            rrect(cv, l + icon + Ui.dp(c, 8), t + Ui.dp(c, 6), l + half - Ui.dp(c, 6),
                    t + Ui.dp(c, 9), Ui.dp(c, 1), solid);

            float y = t + icon + Ui.dp(c, 10);
            rrect(cv, l, y, l + half, y + Ui.dp(c, 16), Ui.dp(c, 4), soft);
            rrect(cv, l + half + Ui.dp(c, 8), y, r, y + Ui.dp(c, 16), Ui.dp(c, 4), soft);
            float y2 = y + Ui.dp(c, 20);
            if (y2 < b - Ui.dp(c, 8)) {
                rrect(cv, l, y2, l + half, Math.min(b, y2 + Ui.dp(c, 12)), Ui.dp(c, 4), accent);
                rrect(cv, l + half + Ui.dp(c, 8), y2, r, Math.min(b, y2 + Ui.dp(c, 12)),
                        Ui.dp(c, 4), accent);
            }
        }

        /** 横屏：内容横向铺成两栏，像把手机横过来看视频/列表。 */
        private void contentLandscape(Canvas cv, Context c, float l, float t, float r, float b,
                                      boolean tablet) {
            float hh = b - t;
            float rowH = Math.max(Ui.dp(c, 8), hh * 0.26f);
            float y = t;
            rrect(cv, l, y, l + Ui.dp(c, 10), y + Ui.dp(c, 10), Ui.dp(c, 3), accent);
            rrect(cv, l + Ui.dp(c, 13), y + Ui.dp(c, 1), r, y + rowH * 0.45f, Ui.dp(c, 1), solid);
            rrect(cv, l + Ui.dp(c, 13), y + rowH * 0.75f, r - Ui.dp(c, 10), y + rowH,
                    Ui.dp(c, 1), solid);

            y += rowH + Ui.dp(c, 6);
            float rest = b - y;
            if (rest > Ui.dp(c, 10)) {
                float col = (r - l - Ui.dp(c, 6)) / 2f;
                rrect(cv, l, y, l + col, b, Ui.dp(c, 4), soft);
                rrect(cv, l + col + Ui.dp(c, 6), y, r, b,
                        Ui.dp(c, tablet ? 6 : 4), soft);
            }
        }

        private void sideKey(Canvas cv, float x, float top, float wide, float tall, Context c) {
            box.set(x, top, x + wide, top + tall);
            round(cv, box, Ui.dp(c, 1.4f));
            cv.drawPath(shape, line);
        }

        private void rrect(Canvas cv, float l, float t, float r, float b, float radius, Paint paint) {
            if (r <= l || b <= t) return;
            box.set(l, t, r, b);
            round(cv, box, radius);
            cv.drawPath(shape, paint);
        }

        private void round(Canvas cv, RectF r, float radius) {
            shape.reset();
            shape.addRoundRect(r, radius, radius, Path.Direction.CW);
        }
    }
}
