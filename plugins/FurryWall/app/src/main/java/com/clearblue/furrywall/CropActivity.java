package com.clearblue.furrywall;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;

/** 单张应用入口：先按手机屏幕比例裁剪，图片可缩放/拖动，也可切换横/竖比例。 */
public final class CropActivity extends Activity {
    private static final String EXTRA_ITEM = "item";
    private final Handler ui = new Handler(Looper.getMainLooper());
    private WallpaperItem item;
    private CropView cropView;
    private TextView loading;
    private TextView ratioButton;
    private float ratio;
    private Bitmap source;

    public static void start(Activity a, WallpaperItem item) {
        Intent i = new Intent(a, CropActivity.class);
        i.putExtra(EXTRA_ITEM, item.toJson().toString());
        a.startActivity(i);
    }

    @Override protected void attachBaseContext(Context base) {
        super.attachBaseContext(LocaleHelper.wrap(base));
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        
        SpringStyle.install(this);
requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_FULLSCREEN);
        getWindow().setStatusBarColor(Color.BLACK);
        try {
            item = WallpaperItem.fromJson(new JSONObject(getIntent().getStringExtra(EXTRA_ITEM)));
        } catch (Throwable ignored) { item = null; }
        if (item == null) { finish(); return; }

        DisplayMetrics dm = getResources().getDisplayMetrics();
        ratio = dm.widthPixels / (float) dm.heightPixels;

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        cropView = new CropView(this);
        root.addView(cropView, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(10), dp(8), dp(10), dp(8));
        top.setBackgroundColor(0x99000000);
        TextView close = text("×", 22, Color.WHITE, true);
        close.setGravity(Gravity.CENTER);
        close.setPadding(dp(8), 0, dp(8), 0);
        close.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { finish(); } });
        top.addView(close);
        TextView title = text("裁剪壁纸", 16, Color.WHITE, true);
        top.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));
        ratioButton = text("切换横竖比例", 12, 0xFF9FE8D5, true);
        ratioButton.setPadding(dp(10), dp(7), dp(10), dp(7));
        ratioButton.setBackground(round(0x2216B98C, 12));
        ratioButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                ratio = 1f / ratio;
                cropView.setAspectRatio(ratio);
                ratioButton.setText(ratio < 1f ? "切换横屏比例" : "切换竖屏比例");
            }
        });
        top.addView(ratioButton);
        root.addView(top, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));

        LinearLayout bottom = new LinearLayout(this);
        bottom.setGravity(Gravity.CENTER);
        bottom.setPadding(dp(14), dp(10), dp(14), dp(14));
        bottom.setBackgroundColor(0x99000000);
        TextView cancel = text("取消", 14, 0xFFB9CBC5, true);
        cancel.setGravity(Gravity.CENTER);
        cancel.setBackground(round(0x22FFFFFF, 14));
        cancel.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { finish(); } });
        TextView apply = text("用这块区域做壁纸", 14, Color.WHITE, true);
        apply.setGravity(Gravity.CENTER);
        apply.setBackground(round(0xFF16B98C, 14));
        apply.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { applyCrop(); } });
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, dp(46), 1f);
        clp.rightMargin = dp(8);
        bottom.addView(cancel, clp);
        bottom.addView(apply, new LinearLayout.LayoutParams(0, dp(46), 1.5f));
        root.addView(bottom, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));

        loading = text("正在读取图片…", 13, 0xFFB9CBC5, false);
        loading.setGravity(Gravity.CENTER);
        root.addView(loading, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        setContentView(root);

        new Thread(new Runnable() {
            @Override public void run() {
                final Bitmap bmp = item.hasLayers() ? LayerRenderer.composite(CropActivity.this, item, 2160)
                        : ImageLoader.full(CropActivity.this, item, 2160);
                ui.post(new Runnable() {
                    @Override public void run() {
                        if (isFinishing() || isDestroyed()) return;
                        if (bmp == null) {
                            loading.setText("图片读取失败");
                            return;
                        }
                        source = bmp;
                        loading.setVisibility(View.GONE);
                        cropView.setAspectRatio(ratio);
                        cropView.setBitmap(bmp);
                        ratioButton.setText(ratio < 1f ? "切换横屏比例" : "切换竖屏比例");
                    }
                });
            }
        }, "fw-crop-load").start();
    }

    private void applyCrop() {
        Bitmap out = cropView == null ? null : cropView.getCropBitmap();
        if (out == null) { Toast.makeText(this, "没有可裁剪的图片", Toast.LENGTH_SHORT).show(); return; }
        try {
            File dir = new File(getFilesDir(), "crops");
            dir.mkdirs();
            File f = new File(dir, "crop-" + System.currentTimeMillis() + ".png");
            FileOutputStream os = new FileOutputStream(f);
            out.compress(Bitmap.CompressFormat.PNG, 100, os);
            os.close();
            WallpaperItem crop = new WallpaperItem();
            crop.key = "crop:" + System.currentTimeMillis();
            crop.sourceId = "local";
            crop.sourceName = "裁剪";
            crop.title = (item.title == null ? "裁剪壁纸" : item.title) + " · 裁剪";
            crop.author = "本地";
            crop.license = "用户本地裁剪";
            crop.kind = WallpaperItem.IMAGE;
            crop.localPath = f.getAbsolutePath();
            crop.width = out.getWidth();
            crop.height = out.getHeight();
            crop.depth = true;
            crop.tags.add(crop.width >= crop.height ? "landscape" : "portrait");
            out.recycle();

            WallpaperConfig cfg = WallpaperConfig.read(this);
            cfg.mode = WallpaperConfig.MODE_SINGLE;
            cfg.portrait = crop;
            cfg.landscape = null;
            cfg.rotateLandscape = false;
            cfg.effect = FwPrefs.bool(this, FwPrefs.KEY_3D, false)
                    ? FwPrefs.integer(this, FwPrefs.KEY_EFFECT, 2) : 0;
            cfg.save(this);
            WallpaperSetter.launchLive(this);
            Toast.makeText(this, "裁剪完成，进入系统确认", Toast.LENGTH_SHORT).show();
            finish();
        } catch (Throwable t) {
            Toast.makeText(this, "保存裁剪失败：" + t.getClass().getSimpleName(), Toast.LENGTH_LONG).show();
        }
    }

    @Override protected void onDestroy() {
        if (source != null && !source.isRecycled()) source.recycle();
        super.onDestroy();
    }

    private TextView text(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(sp); t.setTextColor(color);
        if (bold) t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        return t;
    }

    private GradientDrawable round(int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color); g.setCornerRadius(dp(radius)); return g;
    }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
