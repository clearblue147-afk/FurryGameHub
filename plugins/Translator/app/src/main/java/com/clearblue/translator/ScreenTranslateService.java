package com.clearblue.translator;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 悬浮截图翻译：不持续录屏、不建 MediaProjection。
 * 全屏翻译 = 临时截一张图 -> OCR -> 统一翻成中文；
 * 区域翻译 = 临时截一张图 -> 拖动框选 -> 只翻译选区内文字。
 */
public class ScreenTranslateService extends Service {
    public static final String ACTION_START = "com.clearblue.translator.SCREEN_START";
    public static final String ACTION_STOP = "com.clearblue.translator.SCREEN_STOP";
    private static final String CH = "screen_shot_translate";
    private static final int NID = 88;

    private WindowManager wm;
    private LinearLayout panel;
    private TextView statusText;
    private TextView accessBtn;
    private WindowManager.LayoutParams panelParams;
    private View regionOverlay;
    private View translateOverlay;
    private TextRecognizer recognizer;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newCachedThreadPool();
    private volatile boolean running;
    private boolean busy;

    @Override public void onCreate() {
        super.onCreate();
        createChannel();
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        startAsForeground();
        if (running) {
            if (panel == null || !panel.isAttachedToWindow()) createPanel();
            return START_STICKY;
        }
        running = true;
        Store.setScreenTarget(this, "zh-CN");
        applyTheme();
        createPanel();
        h.postDelayed(new Runnable() {
            @Override public void run() {
                if (!running) return;
                refreshReadyState();
                h.postDelayed(this, 1000);
            }
        }, 200);
        return START_STICKY;
    }

    @Override public void onDestroy() {
        running = false;
        h.removeCallbacksAndMessages(null);
        try { if (translateOverlay != null && wm != null) wm.removeView(translateOverlay); } catch (Throwable ignored) {}
        translateOverlay = null;
        try { if (regionOverlay != null && wm != null) wm.removeView(regionOverlay); } catch (Throwable ignored) {}
        try { if (panel != null && wm != null) wm.removeView(panel); } catch (Throwable ignored) {}
        try { if (recognizer != null) recognizer.close(); } catch (Throwable ignored) {}
        io.shutdownNow();
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    private void startAsForeground() {
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CH) : new Notification.Builder(this);
        Intent stop = new Intent(this, ScreenTranslateService.class).setAction(ACTION_STOP);
        PendingIntent pi = PendingIntent.getService(this, 7, stop,
                PendingIntent.FLAG_IMMUTABLE);
        b.setSmallIcon(android.R.drawable.ic_menu_view)
                .setContentTitle(Tr.s(this, "截图翻译正在运行"))
                .setContentText(Tr.s(this, "点全屏或区域翻译，临时截图后翻译成中文"))
                .setOngoing(true)
                .addAction(android.R.drawable.ic_menu_close_clear_cancel, "停止", pi);
        Notification n = b.build();
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NID, n);
        }
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CH, "截图翻译",
                    NotificationManager.IMPORTANCE_LOW);
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) nm.createNotificationChannel(ch);
        }
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private GradientDrawable round(int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radius * getResources().getDisplayMetrics().density);
        return g;
    }

    private TextView action(String text, int bg, int fg) {
        TextView t = new TrTextView(this);
        t.setText(text);
        t.setTextSize(11.5f);
        t.setGravity(Gravity.CENTER);
        t.setTextColor(fg);
        t.setPadding(dp(4), 0, dp(4), 0);
        t.setBackground(round(bg, 10));
        t.setClickable(true);
        return t;
    }

    private void applyTheme() {
        try {
            recognizer = TextRecognition.getClient(
                    new ChineseTextRecognizerOptions.Builder().build());
        } catch (Throwable ignored) {
            recognizer = null;
        }
    }

    private void createPanel() {
        try {
            wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
            panel = new LinearLayout(this);
            panel.setOrientation(LinearLayout.VERTICAL);
            panel.setPadding(dp(10), dp(10), dp(10), dp(10));
            GradientDrawable g = new GradientDrawable();
            g.setColor(0xEE0B1A19);
            g.setCornerRadius(dp(16));
            g.setStroke(dp(1), 0x803DD6B5);
            panel.setBackground(g);

            LinearLayout titleRow = new LinearLayout(this);
            titleRow.setOrientation(LinearLayout.HORIZONTAL);
            titleRow.setGravity(Gravity.CENTER_VERTICAL);
            TextView title = new TrTextView(this);
            title.setText("截图翻译");
            title.setTextColor(0xFFE6F5F1);
            title.setTextSize(13);
            title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            titleRow.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView hide = action("×", 0xFF173533, 0xFFE6F5F1);
            hide.setOnClickListener(v -> stopSelf());
            titleRow.addView(hide, new LinearLayout.LayoutParams(dp(32), dp(32)));
            panel.addView(titleRow);

            ScrollView resultScroll = new ScrollView(this);
            statusText = new TrTextView(this);
            statusText.setTextColor(0xFFE6F5F1);
            statusText.setTextSize(11.5f);
            statusText.setLineSpacing(dp(2), 1f);
            statusText.setText("已就绪。\n点『全屏翻译』临时截一张图，或点『区域翻译』截图后框选。");
            statusText.setPadding(dp(6), dp(4), dp(6), dp(4));
            resultScroll.addView(statusText);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(92));
            rlp.topMargin = dp(6);
            panel.addView(resultScroll, rlp);

            LinearLayout buttons = new LinearLayout(this);
            buttons.setOrientation(LinearLayout.HORIZONTAL);
            buttons.setPadding(0, dp(8), 0, 0);
            TextView full = action("全屏翻译", 0xFF16B98C, 0xFFFFFFFF);
            full.setOnClickListener(v -> fullShot());
            buttons.addView(full, new LinearLayout.LayoutParams(0, dp(38), 1f));
            TextView region = action("区域翻译", 0x333DD6B5, 0xFFE6F5F1);
            region.setOnClickListener(v -> regionShot());
            buttons.addView(region, new LinearLayout.LayoutParams(0, dp(38), 1f));
            panel.addView(buttons);

            LinearLayout bottom = new LinearLayout(this);
            bottom.setOrientation(LinearLayout.HORIZONTAL);
            bottom.setPadding(0, dp(6), 0, 0);
            accessBtn = action("开启无障碍", 0x333DD6B5, 0xFFE6F5F1);
            accessBtn.setOnClickListener(v -> openAccessibility());
            bottom.addView(accessBtn, new LinearLayout.LayoutParams(0, dp(38), 1f));
            TextView exit = action("退出", 0xFF173533, 0xFF9DB8B2);
            exit.setOnClickListener(v -> stopSelf());
            bottom.addView(exit, new LinearLayout.LayoutParams(0, dp(38), 1f));
            panel.addView(bottom);

            title.setOnTouchListener(new View.OnTouchListener() {
                private int startX, startY;
                private float downX, downY;
                @Override public boolean onTouch(View v, MotionEvent e) {
                    switch (e.getActionMasked()) {
                        case MotionEvent.ACTION_DOWN:
                            startX = panelParams.x; startY = panelParams.y;
                            downX = e.getRawX(); downY = e.getRawY();
                            return true;
                        case MotionEvent.ACTION_MOVE:
                            panelParams.x = startX + (int) (e.getRawX() - downX);
                            panelParams.y = startY + (int) (e.getRawY() - downY);
                            try { wm.updateViewLayout(panel, panelParams); } catch (Throwable ignored) {}
                            return true;
                        default:
                            return false;
                    }
                }
            });

            int type = Build.VERSION.SDK_INT >= 26
                    ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                    : WindowManager.LayoutParams.TYPE_PHONE;
            panelParams = new WindowManager.LayoutParams(
                    dp(280), WindowManager.LayoutParams.WRAP_CONTENT,
                    type,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                    PixelFormat.TRANSLUCENT);
            panelParams.gravity = Gravity.TOP | Gravity.START;
            panelParams.x = dp(12);
            panelParams.y = dp(72);
            wm.addView(panel, panelParams);
        } catch (Throwable t) {
            stopSelf();
        }
    }

    private void refreshReadyState() {
        if (accessBtn == null) return;
        accessBtn.setText(ShotAccessibilityService.ready() ? "无障碍已就绪" : "开启无障碍");
        if (statusText != null && !ShotAccessibilityService.ready()) {
            statusText.setText("无障碍截屏未开启。\n点『开启无障碍』，在系统设置里找到本应用的截屏服务并打开。");
        }
    }

    private boolean ensureReady() {
        if (ShotAccessibilityService.ready()) return true;
        if (statusText != null) statusText.setText("无障碍截屏未开启，无法临时截图。\n点『开启无障碍』打开系统设置。");
        openAccessibility();
        return false;
    }

    private void openAccessibility() {
        try {
            Intent i = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Throwable t) {
            if (statusText != null) statusText.setText("请到系统设置 → 无障碍 → 已安装服务里开启截屏服务");
        }
    }

    private void fullShot() {
        if (!ensureReady()) return;
        status("正在临时截图…");
        captureShot(new ShotAccessibilityService.Callback() {
            @Override public void onShot(Bitmap bitmap) { ocrAndTranslate(bitmap, 0, 0); }
            @Override public void onFail(String message) { status(message); }
        });
    }

    private void regionShot() {
        if (!ensureReady()) return;
        status("正在临时截图…");
        captureShot(new ShotAccessibilityService.Callback() {
            @Override public void onShot(Bitmap bitmap) {
                showRegion(bitmap);
            }
            @Override public void onFail(String message) { status(message); }
        });
    }

    /** 截图前隐藏悬浮窗，避免把面板本身截进去。 */
    private void captureShot(final ShotAccessibilityService.Callback cb) {
        if (panel != null) panel.setVisibility(View.GONE);
        ShotAccessibilityService.capture(new ShotAccessibilityService.Callback() {
            @Override public void onShot(Bitmap bitmap) {
                if (panel != null) panel.setVisibility(View.VISIBLE);
                cb.onShot(bitmap);
            }
            @Override public void onFail(String message) {
                if (panel != null) panel.setVisibility(View.VISIBLE);
                cb.onFail(message);
            }
        });
    }

    private void showRegion(final Bitmap shot) {
        try {
            RegionShotView v = new RegionShotView(this, shot, new RegionShotView.Callback() {
                @Override public void onRect(Rect crop) {
                    try { if (regionOverlay != null && wm != null) wm.removeView(regionOverlay); }
                    catch (Throwable ignored) {}
                    regionOverlay = null;
                    if (crop == null) { status("已取消区域选择"); return; }
                    try {
                        Bitmap selected = Bitmap.createBitmap(shot, crop.left, crop.top,
                                crop.width(), crop.height());
                        ocrAndTranslate(selected, crop.left, crop.top);
                    } catch (Throwable t) {
                        status("区域裁剪失败：" + t.getClass().getSimpleName());
                    }
                }
            });
            regionOverlay = v;
            int type = Build.VERSION.SDK_INT >= 26
                    ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                    : WindowManager.LayoutParams.TYPE_PHONE;
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT,
                    type,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                            | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT);
            wm.addView(v, lp);
            status("拖动框选要翻译的区域，松手后识别");
        } catch (Throwable t) {
            status("打开区域选择失败：" + t.getClass().getSimpleName());
        }
    }

    private void ocrAndTranslate(final Bitmap bitmap, final int offsetX, final int offsetY) {
        if (bitmap == null) { status("截图结果为空"); return; }
        if (recognizer == null) {
            recognizer = TextRecognition.getClient(new ChineseTextRecognizerOptions.Builder().build());
        }
        busy = true;
        status("正在识别文字…");
        recognizer.process(InputImage.fromBitmap(bitmap, 0))
                .addOnSuccessListener(text -> {
                    busy = false;
                    if (text == null) { status("这张截图里没有识别到文字"); return; }
                    List<OcrBox> boxes = new ArrayList<>();
                    for (com.google.mlkit.vision.text.Text.TextBlock block : text.getTextBlocks()) {
                        String t = block.getText() == null ? "" : block.getText().trim();
                        Rect r = block.getBoundingBox();
                        if (t.length() > 0 && r != null && r.width() > 0 && r.height() > 0) {
                            boxes.add(new OcrBox(t, r));
                        }
                    }
                    if (boxes.isEmpty()) {
                        String raw = text.getText() == null ? "" : text.getText().trim();
                        if (raw.length() == 0) { status("这张截图里没有识别到文字"); return; }
                        translate(raw);
                        return;
                    }
                    translateBoxes(boxes, bitmap.getWidth(), bitmap.getHeight(), offsetX, offsetY);
                })
                .addOnFailureListener(e -> {
                    busy = false;
                    status("OCR 识别失败：" + e.getClass().getSimpleName());
                });
    }

    private static final class OcrBox {
        final String text;
        final Rect rect;
        String out;
        OcrBox(String t, Rect r) { text = t; rect = r; }
    }

    /** 按 OCR 文本块逐段翻译，完成后把译文贴回原来的位置。 */
    private void translateBoxes(final List<OcrBox> boxes, final int bitmapW, final int bitmapH,
                                final int offsetX, final int offsetY) {
        status("正在逐段翻译…");
        final AtomicInteger remain = new AtomicInteger(boxes.size());
        final List<OcrBox> done = Collections.synchronizedList(new ArrayList<OcrBox>());
        final ExecutorService pool = Executors.newFixedThreadPool(Math.min(6, Math.max(1, boxes.size())));
        for (final OcrBox box : boxes) {
            pool.execute(new Runnable() {
                @Override public void run() {
                    try {
                        String src = Detect.guess(box.text);
                        String out = src.startsWith("zh")
                                ? box.text : Endpoints.translateFast(box.text, "auto", "zh-CN");
                        if (Store.validTranslation(out)) {
                            box.out = out.trim();
                            done.add(box);
                        }
                    } catch (Throwable ignored) {
                    } finally {
                        if (remain.decrementAndGet() == 0) {
                            pool.shutdownNow();
                            h.post(new Runnable() {
                                @Override public void run() {
                                    if (!running) return;
                                    if (done.isEmpty()) {
                                        status("逐段翻译失败：网络通道暂时不可用，也没有可用的本地中文模型。");
                                        return;
                                    }
                                    Collections.sort(done, new Comparator<OcrBox>() {
                                        @Override public int compare(OcrBox a, OcrBox b) {
                                            return a.rect.top - b.rect.top;
                                        }
                                    });
                                    showTextOverlay(done, bitmapW, bitmapH, offsetX, offsetY);
                                    status("已显示 " + done.size() + " 段译文 · "
                                            + (Store.screenOverlayMode(ScreenTranslateService.this).equals("replace")
                                            ? "直接替换" : "原文旁边"));
                                }
                            });
                        }
                    }
                }
            });
        }
    }

    /** 全屏透明覆盖层：把译文按 OCR 框的位置贴回屏幕，可切换覆盖原文或显示在原文旁边。 */
    private void showTextOverlay(final List<OcrBox> boxes, final int bitmapW, final int bitmapH,
                                 final int offsetX, final int offsetY) {
        removeTranslateOverlay();
        if (wm == null) wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        if (wm == null || boxes.isEmpty()) return;
        final String mode = Store.screenOverlayMode(this);
        final boolean replace = "replace".equals(mode);
        int screenW = getResources().getDisplayMetrics().widthPixels;
        int screenH = getResources().getDisplayMetrics().heightPixels;
        float sx = bitmapW <= 0 ? 1f : screenW / (float) bitmapW;
        float sy = bitmapH <= 0 ? 1f : screenH / (float) bitmapH;
        float density = getResources().getDisplayMetrics().density;

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0x00000000);
        root.setClickable(true);
        root.setOnClickListener(v -> removeTranslateOverlay());

        for (OcrBox box : boxes) {
            if (box.out == null) continue;
            int left = (int) ((box.rect.left + offsetX) * sx);
            int top = (int) ((box.rect.top + offsetY) * sy);
            int right = (int) ((box.rect.right + offsetX) * sx);
            int bottom = (int) ((box.rect.bottom + offsetY) * sy);
            int maxTextW = Math.max(dp(72), screenW * 2 / 3);
            int x = left, y = top;
            int width = FrameLayout.LayoutParams.WRAP_CONTENT;
            if (replace) {
                width = Math.max(dp(36), right - left);
            } else {
                x = right + dp(4);
                if (x + dp(96) > screenW) {
                    x = left;
                    y = bottom + dp(2);
                }
            }
            if (x < 0) x = 0;
            if (y < 0) y = 0;
            if (x >= screenW) continue;

            TextView tv = new TrTextView(this);
            tv.setText(box.out);
            tv.setTextColor(0xFFFFFFFF);
            float sp = replace
                    ? Math.max(8.5f, Math.min(15f, Math.max(1, box.rect.height()) * sy / density * 0.72f))
                    : 10.5f;
            tv.setTextSize(sp);
            tv.setLineSpacing(dp(1), 1f);
            tv.setPadding(dp(4), dp(2), dp(4), dp(2));
            tv.setMaxWidth(Math.min(maxTextW, Math.max(dp(48), screenW - x - dp(6))));
            tv.setBackground(round(replace ? 0xE60B1A19 : 0xCC0B1A19, 6));
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    width, FrameLayout.LayoutParams.WRAP_CONTENT);
            lp.leftMargin = x;
            lp.topMargin = y;
            if (replace) lp.width = Math.min(Math.max(width, dp(36)), screenW - x - dp(4));
            root.addView(tv, lp);
        }

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        TextView toggle = new TrTextView(this);
        toggle.setText(Tr.s(this, replace ? "对照显示" : "直接替换"));
        toggle.setTextColor(0xFFE6F5F1);
        toggle.setTextSize(11);
        toggle.setGravity(Gravity.CENTER);
        toggle.setPadding(dp(8), dp(5), dp(8), dp(5));
        toggle.setBackground(round(0xE616B98C, 10));
        toggle.setOnClickListener(v -> {
            Store.setScreenOverlayMode(this, replace ? "beside" : "replace");
            showTextOverlay(boxes, bitmapW, bitmapH, offsetX, offsetY);
        });
        TextView close = new TrTextView(this);
        close.setText("×");
        close.setTextColor(0xFFE6F5F1);
        close.setTextSize(16);
        close.setGravity(Gravity.CENTER);
        close.setPadding(dp(7), 0, dp(7), dp(2));
        close.setBackground(round(0xE6173533, 10));
        close.setOnClickListener(v -> removeTranslateOverlay());
        bar.addView(toggle, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(30)));
        LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(dp(24), dp(30));
        gap.leftMargin = dp(6);
        bar.addView(close, gap);
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        blp.gravity = Gravity.TOP | Gravity.END;
        blp.topMargin = dp(8);
        blp.rightMargin = dp(8);
        root.addView(bar, blp);

        try {
            int type = Build.VERSION.SDK_INT >= 26
                    ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                    : WindowManager.LayoutParams.TYPE_PHONE;
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT,
                    type,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                            | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.TOP | Gravity.START;
            wm.addView(root, lp);
            translateOverlay = root;
        } catch (Throwable t) {
            status("显示屏幕上译文失败：" + t.getClass().getSimpleName());
        }
    }

    private void removeTranslateOverlay() {
        try {
            if (translateOverlay != null && wm != null) wm.removeView(translateOverlay);
        } catch (Throwable ignored) {
        }
        translateOverlay = null;
    }

    private volatile int translateSeq;

    private void translate(final String raw) {
        final int seq = ++translateSeq;
        final String src = Detect.guess(raw);
        // 截图里本来就是中文：OCR 的结果就是译文，直接显示，不再走网络。
        if (src.startsWith("zh")) {
            status("→ 中文\n" + clip(raw));
            return;
        }
        status("正在翻译成中文…");
        io.execute(() -> {
            String out = null;
            try {
                out = Endpoints.translateScreen(raw, "auto", "zh-CN");
                if (out == null) out = LocalEngine.translateQuick(raw, src, "zh-CN");
            } catch (Throwable ignored) {}
            final String result = Store.validTranslation(out) ? out : null;
            h.post(() -> {
                if (!running || seq != translateSeq) return;
                if (result == null) {
                    status("翻译失败：网络通道暂时不可用，本地也没有已下载的中文模型。\n识别到 "
                            + raw.length() + " 字");
                } else {
                    status("→ 中文\n" + clip(result));
                }
            });
        });
    }

    private String clip(String s) {
        if (s == null) return "";
        return s.length() > 700 ? s.substring(0, 700) + "…" : s;
    }

    private void status(final String text) {
        if (!running || statusText == null) return;
        h.post(() -> {
            try { statusText.setText(text); } catch (Throwable ignored) {}
        });
    }

    private static final class RegionShotView extends View {
        interface Callback { void onRect(Rect rect); }
        private final Bitmap shot;
        private final Callback callback;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float sx, sy, ex, ey;
        private boolean down;

        RegionShotView(Context c, Bitmap b, Callback cb) {
            super(c);
            shot = b;
            callback = cb;
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (shot != null) {
                canvas.drawBitmap(shot, null, new Rect(0, 0, getWidth(), getHeight()), paint);
            }
            canvas.drawColor(0x66000000);
            if (!down) return;
            float l = Math.min(sx, ex), t = Math.min(sy, ey);
            float r = Math.max(sx, ex), b = Math.max(sy, ey);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0x3316B98C);
            canvas.drawRect(l, t, r, b, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(2));
            paint.setColor(0xFF3DD6B5);
            canvas.drawRect(l, t, r, b, paint);
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    sx = ex = e.getX(); sy = ey = e.getY(); down = true; invalidate(); return true;
                case MotionEvent.ACTION_MOVE:
                    ex = e.getX(); ey = e.getY(); invalidate(); return true;
                case MotionEvent.ACTION_UP:
                    ex = e.getX(); ey = e.getY(); down = false; invalidate();
                    Rect view = new Rect((int) Math.min(sx, ex), (int) Math.min(sy, ey),
                            (int) Math.max(sx, ex), (int) Math.max(sy, ey));
                    if (view.width() <= dp(24) || view.height() <= dp(24) || shot == null
                            || getWidth() <= 0 || getHeight() <= 0) {
                        callback.onRect(null);
                        return true;
                    }
                    float scaleX = shot.getWidth() / (float) getWidth();
                    float scaleY = shot.getHeight() / (float) getHeight();
                    Rect crop = new Rect(
                            Math.max(0, (int) (view.left * scaleX)),
                            Math.max(0, (int) (view.top * scaleY)),
                            Math.min(shot.getWidth(), (int) (view.right * scaleX)),
                            Math.min(shot.getHeight(), (int) (view.bottom * scaleY)));
                    callback.onRect(crop);
                    return true;
                default: return false;
            }
        }

        private int dp(int v) {
            return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
        }
    }
}
