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
import android.graphics.RectF;
import android.hardware.Camera;
import android.view.Gravity;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.PlanarYUVLuminanceSource;
import com.google.zxing.common.HybridBinarizer;

import java.util.EnumMap;
import java.util.Map;

/**
 * 实况扫码：相机预览 + 连续解码，不用再「先拍一张再看能不能认出来」。
 *
 * 以前扫码页只能调系统相机拍一张缩略图回来解码，缩略图本身常常糊得认不出二维码，
 * 用户会以为「这软件扫不了码」。这里改成自己开预览流：
 * 1. 预览回调里的 NV21 数据只拷一次字节，立刻甩给一条解码线程；
 * 2. 解码线程忙就直接丢帧，绝不排队（排队只会延迟越来越长，像卡住）；
 * 3. 只解画面中间那块方形区域，四周的杂物不参与，速度与准确率都更好。
 *
 * 相机 API 用的是 framework 自带的 android.hardware.Camera（不引 CameraX / AndroidX），
 * 与整个应用「纯 framework 自绘」的取向一致；minSdk 21 上也能跑。
 */
public class CameraScanView extends FrameLayout implements SurfaceHolder.Callback {

    public interface Listener {
        /** 解到一个码（同一次预览只回调一次，由外层负责关页面或继续扫）。 */
        void onCode(String text);

        /** 相机起不来（被占用、没权限、坏了），外层可以显示相册兜底。 */
        void onCameraFail(String why);
    }

    private static final long RETRY_MS = 900L;

    private final Context ctx;
    private final Palette pal;
    private final Listener listener;

    private SurfaceView surface;
    private Overlay overlay;
    private TextView tip;
    private TextView torch;

    private Camera camera;
    private boolean torchOn;
    private boolean decoding;
    private boolean delivered;
    private boolean opened;
    private volatile boolean running;

    private java.util.concurrent.ExecutorService worker;

    public CameraScanView(Context c, Palette p, Listener l) {
        super(c);
        this.ctx = c;
        this.pal = p;
        this.listener = l;
        setClipChildren(true);
        setBackgroundColor(0xFF000000);

        surface = new SurfaceView(c);
        surface.getHolder().addCallback(this);
        surface.getHolder().setType(SurfaceHolder.SURFACE_TYPE_PUSH_BUFFERS);
        addView(surface, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        overlay = new Overlay(c, p);
        addView(overlay, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        tip = Ui.tv(c, L10n.tr(c, "把二维码放进框里，识别到会自动打开", "把二維碼放進框裡，識別到會自動開啟",
                "Put the code inside the frame; it opens by itself"), 12.5f, 0xFFFFFFFF);
        tip.setGravity(Gravity.CENTER);
        tip.setShadowLayer(Ui.dp(c, 3), 0, Ui.dp(c, 1), 0x99000000);
        LayoutParams tlp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        tlp.bottomMargin = Ui.dp(c, 84) + SystemBars.bottom();
        addView(tip, tlp);

        torch = Ui.tv(c, L10n.tr(c, "手电筒", "手電筒", "Flashlight"), 12.5f, 0xFFFFFFFF, true);
        torch.setGravity(Gravity.CENTER);
        torch.setPadding(Ui.dp(c, 16), Ui.dp(c, 9), Ui.dp(c, 16), Ui.dp(c, 9));
        torch.setBackground(Ui.bg(c, 0x33FFFFFF, 14));
        torch.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { toggleTorch(); }
        });
        LayoutParams flp = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        flp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        flp.bottomMargin = Ui.dp(c, 26) + SystemBars.bottom();
        addView(torch, flp);

        worker = java.util.concurrent.Executors.newSingleThreadExecutor(new java.util.concurrent.ThreadFactory() {
            @Override public Thread newThread(Runnable r) {
                Thread t = new Thread(r, "fgh-scan");
                t.setDaemon(true);
                return t;
            }
        });
    }

    // ---------- 相机 ----------

    @Override public void surfaceCreated(SurfaceHolder h) {
        openCamera();
    }

    @Override public void surfaceChanged(SurfaceHolder h, int format, int w, int ht) {
        fitPreview(w, ht);
    }

    /** 把相机预览的尺寸/方向套到当前 view 尺寸上；w/ht 是 Surface 的实际宽高。 */
    private void fitPreview(int w, int ht) {
        if (camera == null) return;
        try {
            Camera.Parameters pr = camera.getParameters();
            /* 预览尺寸别要太大：解码只要中间那块，1080p 逐帧转灰度纯属浪费电。 */
            Camera.Size best = pickSize(pr.getSupportedPreviewSizes());
            if (best != null) pr.setPreviewSize(best.width, best.height);
            pr.setPreviewFormat(android.graphics.ImageFormat.NV21);
            camera.setParameters(pr);
            camera.setDisplayOrientation(90);
            camera.setPreviewDisplay(surface.getHolder());
            camera.startPreview();
            running = true;
            startFrames();
            overlay.onFrameSize(best == null ? w : best.width, best == null ? ht : best.height);
        } catch (Throwable t) {
            codeFail("相机预览启动失败：" + t);
        }
    }

    @Override public void surfaceDestroyed(SurfaceHolder h) {
        stop();
    }

    private Camera.Size pickSize(java.util.List<Camera.Size> sizes) {
        if (sizes == null || sizes.isEmpty()) return null;
        Camera.Size best = null;
        for (Camera.Size s : sizes) {
            if (s.width > 1280 || s.height > 1280) continue;
            if (best == null) { best = s; continue; }
            /* 取「不超过 1280、但尽量大」的那档：太小了离远了认不出，太大了白耗电。 */
            long area = (long) s.width * s.height;
            long bestArea = (long) best.width * best.height;
            if (area > bestArea) best = s;
        }
        return best == null ? sizes.get(0) : best;
    }

    private void openCamera() {
        if (opened) return;
        opened = true;
        try {
            camera = Camera.open();
        } catch (Throwable t) {
            codeFail("打不开相机：" + t);
            return;
        }
        if (camera == null) {
            codeFail("这台设备没有可用相机");
            return;
        }
        try {
            Camera.Parameters pr = camera.getParameters();
            if (pr.getSupportedFocusModes() != null
                    && pr.getSupportedFocusModes().contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE)) {
                pr.setFocusMode(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE);
            }
            camera.setParameters(pr);
        } catch (Throwable t) {
            Err.silent(t, "CameraScanView.autoFocus");
        }
        surface.requestLayout();
        try {
            /* 拿不到真 surface 回调时，用当前视图尺寸直接套一次预览比例 */
            fitPreview(surface.getWidth(), surface.getHeight());
        } catch (Throwable t) { Err.silent(t, "CameraScanView.fitPreview"); }
    }

    private void startFrames() {
        if (camera == null) return;
        try {
            camera.setPreviewCallback(new Camera.PreviewCallback() {
                @Override public void onPreviewFrame(final byte[] data, Camera cam) {
                    if (data == null || delivered || !running) return;
                    if (decoding) return;   /* 上一帧还没解完：直接丢这帧，绝不排队 */
                    decoding = true;
                    final Camera.Size sz = cam.getParameters().getPreviewSize();
                    worker.execute(new Runnable() {
                        @Override public void run() {
                            try { decode(data, sz.width, sz.height); }
                            catch (Throwable t) { Err.silent(t, "CameraScanView.decode"); }
                            finally { decoding = false; }
                        }
                    });
                }
            });
        } catch (Throwable t) {
            codeFail("收不到预览数据：" + t);
        }
    }

    /** 只解中间那块正方形：边缘的字、手、桌面全都排除，能少一半误判。 */
    private void decode(byte[] nv21, int w, int h) {
        try {
            int side = Math.min(w, h);
            int left = (w - side) / 2;
            int top = (h - side) / 2;
            PlanarYUVLuminanceSource src = new PlanarYUVLuminanceSource(
                    nv21, w, h, left, top, side, side, false);
            BinaryBitmap bitmap = new BinaryBitmap(new HybridBinarizer(src));
            Map<DecodeHintType, Object> hints = new EnumMap<DecodeHintType, Object>(DecodeHintType.class);
            hints.put(DecodeHintType.TRY_HARDER, Boolean.TRUE);
            hints.put(DecodeHintType.CHARACTER_SET, "UTF-8");
            String text = null;
            try {
                MultiFormatReader reader = new MultiFormatReader();
                reader.setHints(hints);
                text = reader.decodeWithState(bitmap).getText();
            } catch (com.google.zxing.NotFoundException nf) {
                /* 这一帧没对上焦/没进框：正常情况，等下一帧 */
            } catch (Throwable t) {
                Err.silent(t, "CameraScanView.decodeFrame");
            }
            if (text == null || text.length() == 0 || delivered) return;
            delivered = true;
            final String got = text;
            post(new Runnable() {
                @Override public void run() { if (listener != null) listener.onCode(got); }
            });
        } catch (Throwable t) {
            Err.silent(t, "CameraScanView.decode");
        }
    }

    private void toggleTorch() {
        if (camera == null) return;
        try {
            Camera.Parameters pr = camera.getParameters();
            if (pr.getSupportedFlashModes() == null
                    || !pr.getSupportedFlashModes().contains(Camera.Parameters.FLASH_MODE_TORCH)) {
                tip.setText(L10n.tr(ctx, "这台设备没有手电筒", "這台裝置沒有手電筒", "No flashlight here"));
                return;
            }
            torchOn = !torchOn;
            pr.setFlashMode(torchOn ? Camera.Parameters.FLASH_MODE_TORCH : Camera.Parameters.FLASH_MODE_OFF);
            camera.setParameters(pr);
            torch.setText(torchOn ? L10n.tr(ctx, "关手电筒", "關手電筒", "Flash off")
                    : L10n.tr(ctx, "手电筒", "手電筒", "Flashlight"));
            torch.setBackground(Ui.bg(ctx, torchOn ? 0x55FFFFFF : 0x33FFFFFF, 14));
        } catch (Throwable t) {
            Err.silent(t, "CameraScanView.torch");
        }
    }

    /** 手动恢复：扫到一个码之后如果外层没关页面（例如结果弹层被关掉），可以继续扫。 */
    public void resumeScanning() {
        delivered = false;
        running = true;
        startFrames();
    }

    public void stop() {
        running = false;
        delivered = true;
        try {
            if (camera != null) {
                camera.setPreviewCallback(null);
                camera.stopPreview();
                camera.release();
            }
        } catch (Throwable t) {
            Err.silent(t, "CameraScanView.stop");
        } finally {
            camera = null;
            opened = false;
        }
        if (worker != null && !worker.isShutdown()) worker.shutdownNow();
    }

    public void release() {
        stop();
    }

    private void codeFail(final String why) {
        post(new Runnable() {
            @Override public void run() {
                if (tip != null) tip.setText(why);
                if (listener != null) listener.onCameraFail(why);
            }
        });
    }

    // ---------- 覆盖层：取景框 ----------

    /** 四角框 + 一条上下走的细线；只画，不吃触摸。 */
    private static class Overlay extends View {
        private final Palette p;
        private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint dim = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF box = new RectF();
        private int pw = 1280, ph = 960;
        private float t;
        private boolean tick;

        Overlay(Context c, Palette p) {
            super(c);
            this.p = p;
            line.setStyle(Paint.Style.STROKE);
            line.setStrokeWidth(Ui.dp(c, 3));
            line.setStrokeCap(Paint.Cap.ROUND);
            line.setColor(0xFFFFFFFF);
            dim.setColor(0x66000000);
            bar.setColor(0xCC33D68A);
            setWillNotDraw(false);
        }

        void onFrameSize(int w, int h) { pw = Math.max(1, w); ph = Math.max(1, h); }

        @Override protected void onDraw(Canvas cv) {
            int w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            float side = Math.min(w, h) * 0.62f;
            float cx = w / 2f, cy = h / 2f;
            box.set(cx - side / 2, cy - side / 2, cx + side / 2, cy + side / 2);
            /* 框外压一层暗色，视线自然集中到中间 */
            cv.drawRect(0, 0, w, box.top, dim);
            cv.drawRect(0, box.bottom, w, h, dim);
            cv.drawRect(0, box.top, box.left, box.bottom, dim);
            cv.drawRect(box.right, box.top, w, box.bottom, dim);
            float arm = side * 0.22f;
            float r = Ui.dp(getContext(), 12);
            /* 四个角各两段圆弧线（不是整框，留出缺口更像取景器） */
            drawCorner(cv, box.left, box.top, arm, r, 1, 1);
            drawCorner(cv, box.right, box.top, arm, r, -1, 1);
            drawCorner(cv, box.left, box.bottom, arm, r, 1, -1);
            drawCorner(cv, box.right, box.bottom, arm, r, -1, -1);
            /* 一条来回走的扫描线 */
            if (!tick) { t += 0.012f; if (t > 1f) { t = 1f; tick = true; } }
            else { t -= 0.012f; if (t < 0f) { t = 0f; tick = false; } }
            float y = box.top + box.height() * t;
            cv.drawRect(box.left + Ui.dp(getContext(), 6), y - Ui.dp(getContext(), 1),
                    box.right - Ui.dp(getContext(), 6), y + Ui.dp(getContext(), 1), bar);
            invalidate();
        }

        private void drawCorner(Canvas cv, float x, float y, float arm, float r, int sx, int sy) {
            cv.drawLine(x, y + sy * r, x, y + sy * arm, line);
            cv.drawLine(x + sx * r, y, x + sx * arm, y, line);
        }
    }
}
