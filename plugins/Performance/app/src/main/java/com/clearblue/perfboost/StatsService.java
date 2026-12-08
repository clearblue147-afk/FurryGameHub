package com.clearblue.perfboost;

import android.app.ActivityManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;

import java.io.BufferedReader;
import java.io.FileReader;
import java.util.Locale;

/**
 * 左下角性能悬浮层：TYPE_APPLICATION_OVERLAY + FLAG_NOT_TOUCHABLE，
 * 只显示不接收触摸；CPU / GPU / 帧率 / 内存 / 温度每秒采样一次。
 */
public class StatsService extends Service {

    public static volatile boolean running;
    public static final String ACTION_START = "com.clearblue.perfboost.START_STATS";
    public static final String ACTION_STOP = "com.clearblue.perfboost.STOP_STATS";
    public static final String ACTION_RESTART = "com.clearblue.perfboost.RESTART_STATS";
    private static final String CHANNEL = "perf_stats";

    private WindowManager wm;
    private StatsView view;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Sampler sampler;

    public static void start(Context c) {
        Intent i = new Intent(c, StatsService.class);
        i.setAction(ACTION_START);
        if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i);
        else c.startService(i);
    }

    public static void stop(Context c) {
        Intent i = new Intent(c, StatsService.class);
        i.setAction(ACTION_STOP);
        c.startService(i);
    }

    public static void restart(Context c) {
        Intent i = new Intent(c, StatsService.class);
        i.setAction(ACTION_RESTART);
        c.startService(i);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (intent != null && ACTION_RESTART.equals(intent.getAction()) && view != null) {
            try { wm.removeView(view); } catch (Throwable ignored) {}
            view = null;
        }
        if (!Settings.canDrawOverlays(this)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        startForeground(9001, notification());
        showOverlay();
        return START_STICKY;
    }

    private Notification notification() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            NotificationChannel ch = new NotificationChannel(CHANNEL, "性能悬浮层",
                    NotificationManager.IMPORTANCE_LOW);
            ch.setShowBadge(false);
            nm.createNotificationChannel(ch);
        }
        PendingIntent pi = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class),
                PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23
                        ? PendingIntent.FLAG_IMMUTABLE : 0));
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL)
                : new Notification.Builder(this);
        b.setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("性能悬浮层正在显示")
                .setContentText("左下角 · 每秒刷新 · 不接收触摸")
                .setContentIntent(pi)
                .setOngoing(true);
        return b.build();
    }

    private void showOverlay() {
        if (view != null) return;
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        int format = Perf.prefs(this).getInt("stats_format", 0);
        int opacity = Perf.prefs(this).getInt("stats_opacity", 82);
        view = new StatsView(this, format);
        view.setAlpha(Math.max(0.18f, Math.min(1f, opacity / 100f)));
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                Build.VERSION.SDK_INT >= 26
                        ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                        : WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                android.graphics.PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.BOTTOM | Gravity.START;
        lp.x = dp(12);
        lp.y = dp(22);
        try {
            wm.addView(view, lp);
            running = true;
        } catch (Throwable t) {
            stopSelf();
            return;
        }
        sampler = new Sampler(this);
        handler.post(sample);
    }

    private final Runnable sample = new Runnable() {
        @Override public void run() {
            if (view == null) return;
            try {
                view.update(sampler.sample());
            } catch (Throwable ignored) {
            }
            handler.postDelayed(this, 1000);
        }
    };

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (view != null && wm != null) {
            try { wm.removeView(view); } catch (Throwable ignored) {}
        }
        view = null;
        running = false;
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }

    /** 一次采样的数据。 */
    static final class Snapshot {
        float cpu, gpu, fps, mem, temp;
    }

    static final class Sampler {
        private final Context c;
        private long lastTotal, lastIdle;
        private float lastCpu = 0;

        Sampler(Context c) { this.c = c; }

        Snapshot sample() {
            Snapshot s = new Snapshot();
            s.cpu = cpu();
            s.gpu = gpu();
            s.fps = refresh();
            s.mem = mem();
            s.temp = temp();
            return s;
        }

        private String readText(String path) {
            try {
                BufferedReader r = new BufferedReader(new FileReader(path));
                StringBuilder b = new StringBuilder();
                String line;
                while ((line = r.readLine()) != null) {
                    b.append(line).append('\n');
                }
                r.close();
                return b.toString();
            } catch (Throwable t) {
                return null;
            }
        }

        private float cpu() {
            String data = readText("/proc/stat");
            if (data == null || !data.startsWith("cpu")) {
                if (!Shell.canRun()) return -1;
                Shell.Result r = Shell.run("cat /proc/stat");
                if (!r.ok || !r.out.startsWith("cpu")) return -1;
                data = r.out;
            }
            String[] lines = data.split("\n");
            if (lines.length == 0) return -1;
            String[] p = lines[0].trim().split("\\s+");
            long total = 0, idle = 0;
            try {
                for (int i = 1; i < p.length; i++) {
                    long v = Long.parseLong(p[i]);
                    total += v;
                    if (i == 4 || i == 5) idle += v;
                }
            } catch (Throwable t) {
                return -1;
            }
            long dt = total - lastTotal;
            long di = idle - lastIdle;
            lastTotal = total;
            lastIdle = idle;
            if (dt <= 0) return lastCpu;
            float v = Math.max(0, Math.min(100, (dt - di) * 100f / dt));
            lastCpu = v;
            return v;
        }

        private float gpu() {
            String[] files = {
                    "/sys/class/kgsl/kgsl-3d0/gpu_busy_percentage",
                    "/sys/class/kgsl/kgsl-3d0/gpu_utilization",
                    "/sys/class/kgsl/kgsl-3d0/devfreq/gpu_load",
                    "/sys/class/kgsl/kgsl-3d0/devfreq/load",
                    "/sys/class/devfreq/gpufreq/gpu_load",
                    "/sys/class/misc/mali0/device/utilisation",
                    "/sys/kernel/gpu/gpu_busy"
            };
            for (String f : files) {
                String v = readText(f);
                if (v == null || v.trim().length() == 0) continue;
                float n = parsePercent(v);
                if (n >= 0) return n;
            }
            if (!Shell.canRun()) return -1;
            String cmd = "for f in " + join(files) + "; do if [ -r \"$f\" ]; then cat \"$f\"; echo; break; fi; done";
            Shell.Result r = Shell.run(cmd);
            if (!r.ok) return -1;
            for (String line : r.out.split("\n")) {
                float n = parsePercent(line);
                if (n >= 0) return n;
            }
            return -1;
        }

        private String join(String[] a) {
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < a.length; i++) {
                if (i > 0) b.append(' ');
                b.append('"').append(a[i]).append('"');
            }
            return b.toString();
        }

        private float parsePercent(String raw) {
            if (raw == null) return -1;
            String[] p = raw.replace("%", " ").trim().split("\\s+");
            for (String x : p) {
                try {
                    float n = Float.parseFloat(x);
                    if (n <= 1f) n *= 100f;
                    return Math.max(0, Math.min(100, n));
                } catch (Throwable ignored) {
                }
            }
            return -1;
        }

        private float refresh() {
            try {
                return c.getSystemService(WindowManager.class).getDefaultDisplay().getRefreshRate();
            } catch (Throwable t) {
                return 60;
            }
        }

        private float mem() {
            try {
                ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
                ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                am.getMemoryInfo(mi);
                if (mi.totalMem <= 0) return 0;
                return (mi.totalMem - mi.availMem) * 100f / mi.totalMem;
            } catch (Throwable t) {
                return 0;
            }
        }

        private float temp() {
            try {
                Intent i = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
                if (i == null) return 0;
                return i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f;
            } catch (Throwable t) {
                return 0;
            }
        }
    }

    /** 左下角卡片，5 种布局，三根曲线。 */
    static final class StatsView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF card = new RectF();
        private final Path path = new Path();
        private final float[] cpu = new float[60];
        private final float[] gpu = new float[60];
        private final float[] fps = new float[60];
        private int n;
        private Snapshot last;
        private float density;
        private final int format;

        StatsView(Context c, int format) {
            super(c);
            this.format = format;
            density = c.getResources().getDisplayMetrics().density;
            setLayerType(View.LAYER_TYPE_SOFTWARE, null);
            setBackgroundColor(Color.TRANSPARENT);
        }

        @Override protected void onMeasure(int w, int h) {
            int width;
            int height;
            if (format == 1) { width = (int) (150 * density); height = (int) (104 * density); }
            else if (format == 2) { width = (int) (310 * density); height = (int) (76 * density); }
            else if (format == 3) { width = (int) (getResources().getDisplayMetrics().widthPixels - 24 * density); height = (int) (54 * density); }
            else if (format == 4) { width = (int) (180 * density); height = (int) (94 * density); }
            else { width = (int) (216 * density); height = (int) (138 * density); }
            setMeasuredDimension(width, height);
        }

        void update(Snapshot s) {
            last = s;
            add(cpu, s.cpu);
            add(gpu, s.gpu < 0 ? 0 : s.gpu);
            add(fps, Math.min(100, s.fps / 120f * 100f));
            n = Math.min(60, n + 1);
            invalidate();
        }

        private void add(float[] a, float v) {
            for (int i = 0; i < a.length - 1; i++) a[i] = a[i + 1];
            a[a.length - 1] = v;
        }

        @Override protected void onDraw(Canvas canvas) {
            if (format == 1) { drawCompact(canvas); return; }
            if (format == 2) { drawHorizontal(canvas); return; }
            if (format == 3) { drawSqueezed(canvas); return; }
            if (format == 4) { drawTransparent(canvas); return; }
            drawStandard(canvas);
        }

        private void drawPanel(Canvas canvas, int w, int h, boolean panel) {
            if (!panel) return;
            card.set(0, 0, w, h);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xE6111C18);
            canvas.drawRoundRect(card, 14 * density, 14 * density, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1);
            paint.setColor(0x6657DFB8);
            canvas.drawRoundRect(card, 14 * density, 14 * density, paint);
            paint.setStyle(Paint.Style.FILL);
        }

        private void drawStandard(Canvas canvas) {
            int w = getWidth(), h = getHeight();
            drawPanel(canvas, w, h, true);

            float x = 12 * density;
            paint.setTypeface(Typeface.create("sans", Typeface.BOLD));
            paint.setTextSize(11 * density);
            paint.setColor(0xFF7BE7C4);
            canvas.drawText("性能监控", x, 18 * density, paint);
            paint.setTextSize(9 * density);
            paint.setTypeface(Typeface.create("sans", Typeface.NORMAL));
            paint.setColor(0x99FFFFFF);
            canvas.drawText("1s · 不可触摸", w - 78 * density, 18 * density, paint);

            Snapshot s = last;
            float cpuV = s == null ? -1 : s.cpu;
            float gpuV = s == null ? -1 : s.gpu;
            float memV = s == null ? 0 : s.mem;
            float tempV = s == null ? 0 : s.temp;
            paint.setTextSize(10 * density);
            paint.setColor(0xFFE8F2EC);
            canvas.drawText(String.format(Locale.US, "CPU %s   GPU %s   RAM %.0f%%",
                    cpuV < 0 ? "--" : String.format(Locale.US, "%.0f%%", cpuV),
                    gpuV < 0 ? "--" : String.format(Locale.US, "%.0f%%", gpuV), memV),
                    x, 33 * density, paint);
            paint.setColor(0xFFE9A65C);
            canvas.drawText(String.format(Locale.US, "FPS %.0f   %s%.1f°C",
                    s == null ? 0 : s.fps, tempV >= 45 ? "!" : "", tempV), x, 46 * density, paint);

            float top = 54 * density, bottom = h - 10 * density;
            float left = x, right = w - 12 * density;
            paint.setStrokeWidth(1);
            paint.setColor(0x22FFFFFF);
            for (int i = 0; i < 4; i++) {
                float y = top + (bottom - top) * i / 3f;
                canvas.drawLine(left, y, right, y, paint);
            }
            drawLine(canvas, cpu, left, right, top, bottom, 0xFF57DFB8);
            drawLine(canvas, gpu, left, right, top, bottom, 0xFFE9A65C);
            drawLine(canvas, fps, left, right, top, bottom, 0xFF8AB4F8);
        }

        private void drawCompact(Canvas canvas) {
            int w = getWidth(), h = getHeight();
            drawPanel(canvas, w, h, true);
            float x = 11 * density;
            Snapshot s = last;
            paint.setTypeface(Typeface.create("sans", Typeface.BOLD));
            paint.setTextSize(10 * density);
            paint.setColor(0xFF7BE7C4);
            canvas.drawText("性能监控", x, 16 * density, paint);
            paint.setTypeface(Typeface.create("sans", Typeface.NORMAL));
            paint.setTextSize(8.5f * density);
            paint.setColor(0xFFE8F2EC);
            canvas.drawText(String.format(Locale.US, "CPU %s  GPU %s",
                    s == null || s.cpu < 0 ? "--" : String.format(Locale.US, "%.0f%%", s.cpu),
                    s == null || s.gpu < 0 ? "--" : String.format(Locale.US, "%.0f%%", s.gpu)), x, 31 * density, paint);
            paint.setColor(0xFFE9A65C);
            canvas.drawText(String.format(Locale.US, "FPS %.0f  RAM %.0f%%", s == null ? 0 : s.fps,
                    s == null ? 0 : s.mem), x, 44 * density, paint);
            float top = 52 * density, bottom = h - 8 * density;
            float left = x, right = w - 10 * density;
            grid(canvas, left, right, top, bottom);
            drawLine(canvas, cpu, left, right, top, bottom, 0xFF57DFB8);
            drawLine(canvas, gpu, left, right, top, bottom, 0xFFE9A65C);
            drawLine(canvas, fps, left, right, top, bottom, 0xFF8AB4F8);
        }

        private void drawHorizontal(Canvas canvas) {
            int w = getWidth(), h = getHeight();
            drawPanel(canvas, w, h, true);
            float x = 11 * density;
            Snapshot s = last;
            paint.setTypeface(Typeface.create("sans", Typeface.BOLD));
            paint.setTextSize(10 * density);
            paint.setColor(0xFF7BE7C4);
            canvas.drawText("性能监控", x, 16 * density, paint);
            paint.setTypeface(Typeface.create("sans", Typeface.NORMAL));
            paint.setTextSize(9.5f * density);
            paint.setColor(0xFFE8F2EC);
            canvas.drawText(String.format(Locale.US, "CPU %s  GPU %s  FPS %.0f  RAM %.0f%%  %.1f°C",
                    s == null || s.cpu < 0 ? "--" : String.format(Locale.US, "%.0f%%", s.cpu),
                    s == null || s.gpu < 0 ? "--" : String.format(Locale.US, "%.0f%%", s.gpu),
                    s == null ? 0 : s.fps, s == null ? 0 : s.mem, s == null ? 0 : s.temp), x, 31 * density, paint);
            float top = 38 * density, bottom = h - 8 * density;
            float left = x, right = w - 10 * density;
            grid(canvas, left, right, top, bottom);
            drawLine(canvas, cpu, left, right, top, bottom, 0xFF57DFB8);
            drawLine(canvas, gpu, left, right, top, bottom, 0xFFE9A65C);
            drawLine(canvas, fps, left, right, top, bottom, 0xFF8AB4F8);
        }

        private void drawSqueezed(Canvas canvas) {
            int w = getWidth(), h = getHeight();
            drawPanel(canvas, w, h, true);
            float x = 10 * density;
            Snapshot s = last;
            paint.setTypeface(Typeface.create("sans", Typeface.NORMAL));
            paint.setTextSize(8.2f * density);
            paint.setColor(0xFFE8F2EC);
            String line = String.format(Locale.US, "CPU %s   GPU %s   FPS %.0f   RAM %.0f%%   %.1f°C",
                    s == null || s.cpu < 0 ? "--" : String.format(Locale.US, "%.0f%%", s.cpu),
                    s == null || s.gpu < 0 ? "--" : String.format(Locale.US, "%.0f%%", s.gpu),
                    s == null ? 0 : s.fps, s == null ? 0 : s.mem, s == null ? 0 : s.temp);
            canvas.drawText(line, x, 19 * density, paint);
            paint.setColor(0xFF7BE7C4);
            paint.setTextSize(7.5f * density);
            canvas.drawText("1s · 触摸穿透", x, 32 * density, paint);
            // 云电脑挤扁形态：只留一个很小的 FPS 波动图
            float left = w - 74 * density, right = w - 10 * density;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1);
            paint.setColor(0x22FFFFFF);
            canvas.drawLine(left, 8 * density, right, 8 * density, paint);
            drawLine(canvas, fps, left, right, 6 * density, 28 * density, 0xFF8AB4F8);
            paint.setStyle(Paint.Style.FILL);
        }

        private void drawTransparent(Canvas canvas) {
            int w = getWidth(), h = getHeight();
            float x = 10 * density;
            Snapshot s = last;
            paint.setTypeface(Typeface.create("sans", Typeface.BOLD));
            paint.setTextSize(10 * density);
            paint.setColor(0xFF7BE7C4);
            canvas.drawText("性能监控", x, 15 * density, paint);
            paint.setTypeface(Typeface.create("sans", Typeface.NORMAL));
            paint.setTextSize(8.5f * density);
            paint.setColor(0xFFFFFFFF);
            canvas.drawText(String.format(Locale.US, "CPU %s  GPU %s",
                    s == null || s.cpu < 0 ? "--" : String.format(Locale.US, "%.0f%%", s.cpu),
                    s == null || s.gpu < 0 ? "--" : String.format(Locale.US, "%.0f%%", s.gpu)), x, 29 * density, paint);
            paint.setColor(0xFFE9A65C);
            canvas.drawText(String.format(Locale.US, "FPS %.0f  RAM %.0f%%  %.1f°C", s == null ? 0 : s.fps,
                    s == null ? 0 : s.mem, s == null ? 0 : s.temp), x, 42 * density, paint);
            float top = 49 * density, bottom = h - 5 * density;
            float left = x, right = w - 8 * density;
            drawLine(canvas, cpu, left, right, top, bottom, 0xFF57DFB8);
            drawLine(canvas, gpu, left, right, top, bottom, 0xFFE9A65C);
            drawLine(canvas, fps, left, right, top, bottom, 0xFF8AB4F8);
        }

        private void grid(Canvas canvas, float left, float right, float top, float bottom) {
            paint.setStrokeWidth(1);
            paint.setColor(0x22FFFFFF);
            for (int i = 0; i < 4; i++) {
                float y = top + (bottom - top) * i / 3f;
                canvas.drawLine(left, y, right, y, paint);
            }
        }

        private void drawLine(Canvas canvas, float[] data, float left, float right,
                              float top, float bottom, int color) {
            if (n < 2) return;
            path.reset();
            float step = (right - left) / (data.length - 1);
            for (int i = 0; i < data.length; i++) {
                float val = Math.max(0, Math.min(100, data[i])) / 100f;
                float px = left + step * i;
                float py = bottom - (bottom - top) * val;
                if (i == 0) path.moveTo(px, py);
                else path.lineTo(px, py);
            }
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.5f * density);
            paint.setColor(color);
            canvas.drawPath(path, paint);
            paint.setStyle(Paint.Style.FILL);
        }
    }
}
