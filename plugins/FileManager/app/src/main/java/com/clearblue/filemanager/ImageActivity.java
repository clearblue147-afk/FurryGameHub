package com.clearblue.filemanager;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.graphics.PointF;
import android.os.Bundle;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;

/** 内置图片查看器：双指缩放、拖动、双击放大，深色底不刺眼。 */
public class ImageActivity extends Activity {

    public static final String EXTRA_PATH = "path";

    private ImageView view;
    private final Matrix matrix = new Matrix();
    private float scale = 1f;
    private float baseScale = 1f;
    private final PointF last = new PointF();
    private float downX;
    private float downY;
    private float startDist = 0f;
    private long lastTap = 0L;

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LocaleHelper.wrap(base));
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        
        SpringStyle.install(this);
String path = getIntent() == null ? null : getIntent().getStringExtra(EXTRA_PATH);
        if (path == null) {
            finish();
            return;
        }
        File f = new File(path);
        setContentView(build(f));
    }

    private View build(File f) {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF0B0F0E);

        Bitmap bmp = decode(f);
        if (bmp == null) {
            Tr.toast(this, R.string.status_failed, Toast.LENGTH_SHORT).show();
            finish();
            return root;
        }

        view = new ImageView(this);
        view.setImageBitmap(bmp);
        view.setScaleType(ImageView.ScaleType.MATRIX);
        root.addView(view, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        view.post(new Runnable() {
            @Override
            public void run() {
                fit();
            }
        });

        {
            android.widget.LinearLayout bar = Ui.row(this);
            Ui.pad(bar, this, 12, 24, 12, 8);
            TextView back = Ui.tv(this, getString(R.string.action_back), 14, 0xFFEAFBF5, true);
            Ui.pad(back, this, 10, 8, 10, 8);
            back.setBackground(Ui.bg(this, 0x33FFFFFF, 12));
            back.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    finish();
                }
            });
            bar.addView(back);
            bar.addView(Ui.hspacer(this, 10));
            TextView name = Ui.tv(this, f.getName(), 13, 0xFFD5E8E1);
            name.setSingleLine(true);
            name.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
            bar.addView(name, new android.widget.LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView fit = Ui.tv(this, getString(R.string.image_fit), 12.5f, 0xFFEAFBF5);
            Ui.pad(fit, this, 10, 8, 10, 8);
            fit.setBackground(Ui.bg(this, 0x33FFFFFF, 12));
            fit.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    fit();
                }
            });
            bar.addView(fit);
            FrameLayout.LayoutParams barLp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            barLp.gravity = Gravity.TOP;
            root.addView(bar, barLp);
        }

        view.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = e.getX();
                        downY = e.getY();
                        last.set(e.getX(), e.getY());
                        if (e.getPointerCount() == 1) {
                            long now = System.currentTimeMillis();
                            if (now - lastTap < 320) {
                                doubleTap(e.getX(), e.getY());
                                lastTap = 0;
                            } else {
                                lastTap = now;
                            }
                        }
                        return true;
                    case MotionEvent.ACTION_POINTER_DOWN:
                        if (e.getPointerCount() >= 2) startDist = distance(e);
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        if (e.getPointerCount() >= 2 && startDist > 0) {
                            float d = distance(e);
                            float factor = d / startDist;
                            if (factor > 0.05f) {
                                zoom(factor, midX(e), midY(e));
                                startDist = d;
                            }
                        } else if (e.getPointerCount() == 1) {
                            matrix.postTranslate(e.getX() - last.x, e.getY() - last.y);
                            last.set(e.getX(), e.getY());
                            view.setImageMatrix(matrix);
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        startDist = 0f;
                        return true;
                    default:
                        return true;
                }
            }
        });
        return root;
    }

    private float distance(MotionEvent e) {
        float dx = e.getX(0) - e.getX(1);
        float dy = e.getY(0) - e.getY(1);
        return (float) Math.hypot(dx, dy);
    }

    private float midX(MotionEvent e) {
        return (e.getX(0) + e.getX(1)) / 2f;
    }

    private float midY(MotionEvent e) {
        return (e.getY(0) + e.getY(1)) / 2f;
    }

    private void zoom(float factor, float cx, float cy) {
        float target = scale * factor;
        if (target < baseScale * 0.8f) factor = baseScale * 0.8f / scale;
        if (target > baseScale * 6f) factor = baseScale * 6f / scale;
        matrix.postScale(factor, factor, cx, cy);
        scale *= factor;
        view.setImageMatrix(matrix);
    }

    private void doubleTap(float x, float y) {
        float factor = scale > baseScale * 1.4f ? baseScale / scale : 2.4f;
        zoom(factor, x, y);
    }

    /** 让图片按「完整显示」铺在屏幕里。 */
    private void fit() {
        if (view == null || view.getDrawable() == null) return;
        int vw = view.getWidth();
        int vh = view.getHeight();
        int dw = view.getDrawable().getIntrinsicWidth();
        int dh = view.getDrawable().getIntrinsicHeight();
        if (vw <= 0 || vh <= 0 || dw <= 0 || dh <= 0) return;
        float s = Math.min((float) vw / dw, (float) vh / dh);
        matrix.reset();
        matrix.postScale(s, s);
        matrix.postTranslate((vw - dw * s) / 2f, (vh - dh * s) / 2f);
        scale = s;
        baseScale = s;
        view.setImageMatrix(matrix);
    }

    private Bitmap decode(File f) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(f.getAbsolutePath(), o);
            int sample = 1;
            while ((o.outWidth / sample) > 2600 || (o.outHeight / sample) > 2600) sample *= 2;
            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = sample;
            return BitmapFactory.decodeFile(f.getAbsolutePath(), o2);
        } catch (Throwable t) {
            return null;
        }
    }
}
