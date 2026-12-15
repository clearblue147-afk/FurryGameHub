package com.clearblue.wifiscreen;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.hardware.Camera;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.PlanarYUVLuminanceSource;
import com.google.zxing.Result;
import com.google.zxing.common.HybridBinarizer;

import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 扫码加入：Camera1 预览 + zxing 解码。
 * 只认本站二维码里那种 http 链接（或手输的地址），扫到别的东西不会误跳转。
 */
public class ScannerActivity extends Activity implements SurfaceHolder.Callback {
    public static final String EXTRA_RESULT = "result";

    private Palette palette;
    private SurfaceView preview;
    private Camera camera;
    private TextView hint;
    private boolean decoding;
    private boolean decoded;
    private final AtomicBoolean frameBusy = new AtomicBoolean(false);
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private MultiFormatReader reader;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        
        SpringStyle.install(this);
palette = Palette.of(this);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        getWindow().setStatusBarColor(Color.BLACK);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        preview = new SurfaceView(this);
        preview.getHolder().addCallback(this);
        root.addView(preview, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(12), dp(10), dp(12), dp(10));
        bar.setBackgroundColor(0xCC0B1A16);
        TextView t = new TextView(this);
        t.setText("扫描共享屏幕二维码");
        t.setTextColor(Color.WHITE);
        t.setTextSize(15);
        bar.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        TextView close = new TextView(this);
        close.setText("关闭");
        close.setTextColor(0xFF63E6BE);
        close.setTextSize(13);
        close.setPadding(dp(10), dp(6), dp(10), dp(6));
        close.setOnClickListener(v -> finish());
        bar.addView(close);
        root.addView(bar, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));

        hint = new TextView(this);
        hint.setText("把共享端「开始共享」后显示的二维码放进框里");
        hint.setTextColor(0xFFD3EAE3);
        hint.setTextSize(12);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(dp(16), dp(10), dp(16), dp(18));
        hint.setBackgroundColor(0x99000000);
        root.addView(hint, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));

        setContentView(root);
        requestCamera();
    }

    private void requestCamera() {
        if (Build.VERSION.SDK_INT >= 23
                && checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, 21);
        }
    }

    @Override public void onRequestPermissionsResult(int code, String[] p, int[] r) {
        super.onRequestPermissionsResult(code, p, r);
        if (code == 21 && (r.length == 0 || r[0] != PackageManager.PERMISSION_GRANTED)) {
            toast("没有相机权限，扫不了码；可以先点「关闭」改用手输地址。");
        }
    }

    @Override public void surfaceCreated(SurfaceHolder h) {
        openCamera(h);
    }

    @Override public void surfaceChanged(SurfaceHolder h, int format, int w, int ht) {
        if (camera != null) {
            try {
                Camera.Parameters ps = camera.getParameters();
                Camera.Size best = null;
                for (Camera.Size s : ps.getSupportedPreviewSizes()) {
                    if (s.width <= 1280 && (best == null || s.width * s.height > best.width * best.height)) best = s;
                }
                if (best != null) {
                    ps.setPreviewSize(best.width, best.height);
                    ps.setPreviewFormat(android.graphics.ImageFormat.NV21);
                    camera.setParameters(ps);
                }
                camera.setDisplayOrientation(displayRotation());
                camera.startPreview();
            } catch (Throwable ignored) {}
        }
    }

    @Override public void surfaceDestroyed(SurfaceHolder h) { releaseCamera(); }

    private int displayRotation() {
        Camera.CameraInfo info = new Camera.CameraInfo();
        Camera.getCameraInfo(0, info);
        int r = getWindowManager().getDefaultDisplay().getRotation();
        int deg = r == Surface.ROTATION_90 ? 90 : r == Surface.ROTATION_180 ? 180 : r == Surface.ROTATION_270 ? 270 : 0;
        if (info.facing == Camera.CameraInfo.CAMERA_FACING_FRONT) return (360 - ((info.orientation + deg) % 360)) % 360;
        return (info.orientation - deg + 360) % 360;
    }

    private void openCamera(SurfaceHolder holder) {
        if (camera != null || decoded) return;
        try {
            camera = Camera.open(0);
            Camera.Parameters ps = camera.getParameters();
            ps.setFocusMode(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE);
            camera.setParameters(ps);
            camera.setPreviewDisplay(holder);
            camera.setDisplayOrientation(displayRotation());
            camera.setPreviewCallback(new Camera.PreviewCallback() {
                @Override public void onPreviewFrame(byte[] data, Camera cam) {
                    if (decoded || data == null || !frameBusy.compareAndSet(false, true)) return;
                    Camera.Size size;
                    try { size = cam.getParameters().getPreviewSize(); } catch (Throwable t) { frameBusy.set(false); return; }
                    io.execute(() -> {
                        try { decode(data, size.width, size.height); }
                        catch (Throwable ignored) {}
                        finally { frameBusy.set(false); }
                    });
                }
            });
            camera.startPreview();
        } catch (Throwable t) {
            toast("打不开相机：" + t.getMessage());
            releaseCamera();
        }
    }

    private void decode(byte[] yuv, int w, int h) {
        if (decoded || decoding) return;
        decoding = true;
        try {
            if (reader == null) {
                reader = new MultiFormatReader();
                Map<DecodeHintType, Object> hints = new EnumMap<>(DecodeHintType.class);
                hints.put(DecodeHintType.TRY_HARDER, Boolean.TRUE);
                reader.setHints(hints);
            }
            // 只取中间一块，速度快、也不容易被边缘杂物干扰
            int cw = w / 2, ch = h / 2;
            PlanarYUVLuminanceSource src = new PlanarYUVLuminanceSource(
                    yuv, w, h, (w - cw) / 2, (h - ch) / 2, cw, ch, false);
            BinaryBitmap bitmap = new BinaryBitmap(new HybridBinarizer(src));
            Result r = reader.decodeWithState(bitmap);
            String text = r == null ? null : r.getText();
            if (text != null && !text.trim().isEmpty()) {
                decoded = true;
                ui.post(() -> {
                    Intent data = new Intent();
                    data.putExtra(EXTRA_RESULT, text.trim());
                    setResult(RESULT_OK, data);
                    finish();
                });
            }
        } catch (Throwable ignored) {
        } finally {
            decoding = false;
        }
    }

    private void releaseCamera() {
        if (camera != null) {
            try { camera.setPreviewCallback(null); } catch (Throwable ignored) {}
            try { camera.stopPreview(); } catch (Throwable ignored) {}
            try { camera.release(); } catch (Throwable ignored) {}
            camera = null;
        }
    }

    @Override protected void onPause() {
        super.onPause();
        releaseCamera();
    }

    @Override protected void onDestroy() {
        releaseCamera();
        try { io.shutdownNow(); } catch (Throwable ignored) {}
        super.onDestroy();
    }

    private void toast(String s) { Tr.toast(this, s, Toast.LENGTH_SHORT).show(); }
    private int dp(float v) { return Ui.dp(this, v); }
}
