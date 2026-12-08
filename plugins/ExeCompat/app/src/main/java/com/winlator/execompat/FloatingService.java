package com.winlator.execompat;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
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
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.winlator.R;

/** 后台悬浮球：导入进度、游戏状态、快捷入口；可拖到屏幕边缘吸附。 */
public class FloatingService extends Service {
    private static final String CHANNEL = "execompat_float";
    private static final int NOTIFICATION_ID = 102;
    private static final String PREF = "float_pos";

    private WindowManager wm;
    private View root;
    private OrbView orb;
    private LinearLayout panel;
    private TextView status;
    private ProgressBar bar;
    private TextView gameBtn;
    private TextView cancelBtn;
    private TextView name;
    private WindowManager.LayoutParams params;
    private SharedPreferences prefs;
    private boolean anchorRight;
    private boolean expanded;
    private boolean panelAnimating;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private NotificationManager nm;

    public static boolean start(Context c) {
        if (!Settings.canDrawOverlays(c)) return false;
        try {
            Intent i = new Intent(c, FloatingService.class);
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i);
            else c.startService(i);
            return true;
        } catch (Exception e) { return false; }
    }

    public static void stop(Context c) {
        try { c.stopService(new Intent(c, FloatingService.class)); } catch (Exception ignoredException0) { Logs.ignore(ignoredException0); }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        createChannel();
        nm = getSystemService(NotificationManager.class);
        SharedPreferences sp = getSharedPreferences("execompat_float", MODE_PRIVATE);
        if (!FloatState.importing && !FloatState.game && sp.getBoolean("importing", false)) {
            FloatState.importing = true;
            FloatState.interrupted = true;
            FloatState.status = ExeText.t("上次导入中断，打开插件恢复",
                    "上次匯入中斷，開啟外掛恢復",
                    "Last import interrupted; open the app to resume");
            FloatState.progress = -1;
        }
        startForeground(NOTIFICATION_ID, notification());
        FloatState.bind(this);
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        prefs = getSharedPreferences("execompat", MODE_PRIVATE);
        if (Settings.canDrawOverlays(this)) show();
    }

    public void persistState() {
        try {
            getSharedPreferences("execompat_float", MODE_PRIVATE).edit()
                    .putBoolean("importing", FloatState.importing)
                    .putString("status", FloatState.status == null ? "" : FloatState.status)
                    .apply();
        } catch (Exception ignoredException1) { Logs.ignore(ignoredException1); }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        persistState();
        if (root == null && Settings.canDrawOverlays(this)) show();
        return START_STICKY;
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) { return null; }

    @Override
    public void onDestroy() {
        FloatState.bind(null);
        if (root != null && wm != null) {
            try { wm.removeView(root); } catch (Exception ignoredException2) { Logs.ignore(ignoredException2); }
        }
        root = null;
        super.onDestroy();
    }

    private Notification notification() {
        return notification(ExeText.floatingIdle());
    }

    private Notification notification(String text) {
        Intent open = new Intent(this, ExeCompatActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(this, 11, open,
                PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));
        return new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_exe)
                .setContentTitle(ExeText.floatingTitle())
                .setContentText(text)
                .setContentIntent(pi)
                .setOngoing(true)
                .setPriority(Notification.PRIORITY_LOW)
                .build();
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = getSystemService(NotificationManager.class);
        NotificationChannel ch = new NotificationChannel(CHANNEL,
                ExeText.floatingTitle(), NotificationManager.IMPORTANCE_LOW);
        ch.setShowBadge(false);
        nm.createNotificationChannel(ch);
    }

    private void show() {
        if (root != null) return;
        root = new LinearLayout(this);
        ((LinearLayout) root).setOrientation(LinearLayout.VERTICAL);
        ((LinearLayout) root).setClipChildren(false);
        ((LinearLayout) root).setClipToPadding(false);

        int size = ExeUi.dp(this, 58);
        orb = new OrbView(this);
        orb.setElevation(ExeUi.dp(this, 10));
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(size, size);
        olp.gravity = Gravity.END;
        ((LinearLayout) root).addView(orb, olp);

        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(ExeUi.dp(this, 14), ExeUi.dp(this, 12), ExeUi.dp(this, 14), ExeUi.dp(this, 12));
        panel.setBackground(ExeUi.box(0xF2151A21, ExeUi.AMBER, ExeUi.dp(this, 16)));
        panel.setElevation(ExeUi.dp(this, 12));
        panel.setPivotY(0f);
        panel.setAlpha(0f);
        panel.setScaleY(0.82f);
        panel.setTranslationY(-ExeUi.dp(this, 10));
        panel.setVisibility(View.GONE);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(ExeUi.dp(this, 268), ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.topMargin = ExeUi.dp(this, 8);
        ((LinearLayout) root).addView(panel, plp);

        panel.addView(ExeUi.label(this, "EXE COMPAT / FLOATING"));
        name = ExeUi.text(this, ExeText.floatingTitle(), 17, ExeUi.AMBER, ExeUi.display());
        name.setPadding(0, ExeUi.dp(this, 6), 0, 0);
        panel.addView(name);

        status = ExeUi.body(this, ExeText.floatingIdle());
        status.setTextSize(11);
        status.setTextColor(ExeUi.TEXT);
        status.setPadding(0, ExeUi.dp(this, 5), 0, 0);
        panel.addView(status);

        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setProgressTintList(android.content.res.ColorStateList.valueOf(ExeUi.AMBER));
        bar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(ExeUi.LINE));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ExeUi.dp(this, 4));
        blp.topMargin = ExeUi.dp(this, 8);
        panel.addView(bar, blp);

        LinearLayout row1 = ExeUi.row(this);
        row1.setPadding(0, ExeUi.dp(this, 10), 0, 0);
        TextView open = ExeUi.button(this, ExeText.floatingOpen(), false);
        open.setOnClickListener(v -> openApp());
        row1.addView(open, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row1.addView(ExeUi.spacer(this, 8));
        gameBtn = ExeUi.button(this, ExeText.floatingBackGame(), true);
        gameBtn.setOnClickListener(v -> backToGame());
        row1.addView(gameBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        panel.addView(row1);

        LinearLayout row2 = ExeUi.row(this);
        row2.setPadding(0, ExeUi.dp(this, 8), 0, 0);
        TextView importBtn = ExeUi.button(this, ExeText.floatingImport(), false);
        importBtn.setOnClickListener(v -> openApp("import"));
        row2.addView(importBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row2.addView(ExeUi.spacer(this, 8));
        TextView settingsBtn = ExeUi.button(this, ExeText.floatingSettings(), false);
        settingsBtn.setOnClickListener(v -> openApp("settings"));
        row2.addView(settingsBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        panel.addView(row2);

        LinearLayout row3 = ExeUi.row(this);
        row3.setPadding(0, ExeUi.dp(this, 8), 0, 0);
        cancelBtn = ExeUi.button(this, ExeText.floatingCancelImport(), false);
        cancelBtn.setOnClickListener(v -> {
            FloatState.importCancel = true;
            toast(ExeText.floatingCancelling());
        });
        row3.addView(cancelBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row3.addView(ExeUi.spacer(this, 8));
        TextView exportBtn = ExeUi.button(this, ExeText.floatingExport(), false);
        exportBtn.setOnClickListener(v -> openApp("export"));
        row3.addView(exportBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        panel.addView(row3);

        LinearLayout row4 = ExeUi.row(this);
        row4.setPadding(0, ExeUi.dp(this, 8), 0, 0);
        TextView close = ExeUi.button(this, ExeText.floatingClose(), false);
        close.setOnClickListener(v -> stopSelf());
        row4.addView(close, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        panel.addView(row4);

        TextView hint = ExeUi.body(this, ExeText.floatingHint());
        hint.setTextSize(10);
        hint.setTextColor(ExeUi.DIM);
        hint.setPadding(0, ExeUi.dp(this, 8), 0, 0);
        panel.addView(hint);

        params = new WindowManager.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                        : WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.START;
        params.x = prefs.getInt(PREF + "_x", 0);
        params.y = prefs.getInt(PREF + "_y", ExeUi.dp(this, 120));
        anchorRight = prefs.getBoolean(PREF + "_right", false);

        orb.setOnTouchListener(new View.OnTouchListener() {
            private float dx, dy, rawX, rawY;
            private boolean moved;
            @Override public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        dx = params.x; dy = params.y;
                        rawX = e.getRawX(); rawY = e.getRawY();
                        moved = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        int nx = (int)(dx + e.getRawX() - rawX);
                        int ny = (int)(dy + e.getRawY() - rawY);
                        if (Math.abs(nx - (int)dx) > ExeUi.dp(FloatingService.this, 5)
                                || Math.abs(ny - (int)dy) > ExeUi.dp(FloatingService.this, 5)) moved = true;
                        params.x = nx; params.y = ny;
                        anchorRight = nx + size / 2 > screenWidth() / 2;
                        safeUpdate();
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (!moved) toggle();
                        else snap();
                        return true;
                }
                return false;
            }
        });

        try { wm.addView(root, params); } catch (Exception e) { root = null; stopSelf(); return; }
        root.setAlpha(0f);
        root.setScaleX(0.72f);
        root.setScaleY(0.72f);
        root.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(320)
                .setInterpolator(new OvershootInterpolator(0.9f)).start();
        root.post(() -> { reposition(); refresh(); orb.playEntrance(); });
    }

    private void toggle() {
        if (panel == null || root == null || panelAnimating) return;
        panelAnimating = true;
        if (!expanded) {
            expanded = true;
            panel.setVisibility(View.VISIBLE);
            panel.setAlpha(0f);
            panel.setScaleY(0.80f);
            panel.setTranslationY(-ExeUi.dp(this, 12));
            orb.setExpanded(true);
            root.post(() -> {
                reposition();
                panel.animate().alpha(1f).scaleY(1f).translationY(0f)
                        .setDuration(280).setInterpolator(new OvershootInterpolator(0.8f))
                        .withEndAction(() -> {
                            panelAnimating = false;
                            root.post(FloatingService.this::reposition);
                        }).start();
            });
        }
        else {
            expanded = false;
            orb.setExpanded(false);
            panel.animate().alpha(0f).scaleY(0.80f).translationY(-ExeUi.dp(this, 10))
                    .setDuration(180)
                    .withEndAction(() -> {
                        panel.setVisibility(View.GONE);
                        panelAnimating = false;
                        if (orb != null) orb.setWorking(FloatState.importing);
            if (root != null) root.post(FloatingService.this::reposition);
                    }).start();
        }
    }

    private void snap() {
        root.post(this::reposition);
        prefs.edit()
                .putInt(PREF + "_x", params.x)
                .putInt(PREF + "_y", params.y)
                .putBoolean(PREF + "_right", anchorRight)
                .apply();
    }

    private void reposition() {
        if (root == null || params == null) return;
        root.measure(View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int w = root.getMeasuredWidth();
        int h = root.getMeasuredHeight();
        params.x = anchorRight ? Math.max(0, screenWidth() - w) : 0;
        params.y = Math.max(0, Math.min(params.y, screenHeight() - h));
        safeUpdate();
        root.postDelayed(() -> prefs.edit()
                .putInt(PREF + "_x", params.x)
                .putInt(PREF + "_y", params.y)
                .putBoolean(PREF + "_right", anchorRight).apply(), 80);
    }

    private void safeUpdate() {
        try { wm.updateViewLayout(root, params); } catch (Exception ignoredException4) { Logs.ignore(ignoredException4); }
    }

    private int screenWidth() {
        return getResources().getDisplayMetrics().widthPixels;
    }

    private int screenHeight() {
        return getResources().getDisplayMetrics().heightPixels;
    }

    public void refresh() {
        ui.post(() -> {
            if (panel == null || status == null) return;
            if (FloatState.importing) {
                name.setText(ExeText.floatingImporting());
                status.setText(FloatState.status == null || FloatState.status.isEmpty()
                        ? ExeText.floatingWorking() : FloatState.status);
                bar.setVisibility(View.VISIBLE);
                if (FloatState.progress >= 0) {
                    bar.setIndeterminate(false);
                    bar.setProgress(FloatState.progress);
                } else bar.setIndeterminate(true);
            }
            else if (FloatState.game) {
                name.setText(ExeText.floatingGame());
                status.setText(FloatState.gameName == null || FloatState.gameName.isEmpty()
                        ? ExeText.floatingGameHint() : FloatState.gameName);
                bar.setVisibility(View.GONE);
            }
            else {
                name.setText(ExeText.floatingTitle());
                status.setText(ExeText.floatingIdle());
                bar.setVisibility(View.GONE);
            }
            gameBtn.setVisibility(FloatState.game ? View.VISIBLE : View.GONE);
            cancelBtn.setVisibility(FloatState.importing ? View.VISIBLE : View.GONE);
            if (nm != null) {
                String text = FloatState.importing
                        ? (FloatState.status == null || FloatState.status.isEmpty() ? ExeText.floatingWorking() : FloatState.status)
                        : (FloatState.game ? ExeText.floatingGameHint() : ExeText.floatingIdle());
                try { nm.notify(NOTIFICATION_ID, notification(text)); } catch (Exception ignoredException5) { Logs.ignore(ignoredException5); }
            }
            if (orb != null) orb.setWorking(FloatState.importing);
            if (root != null) root.post(FloatingService.this::reposition);
        });
    }

    private void openApp() { openApp(""); }

    private void openApp(String action) {
        try {
            Intent i = new Intent(this, ExeCompatActivity.class);
            if (action != null && !action.isEmpty()) i.putExtra("float_action", action);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(i);
        } catch (Exception e) { toast(ExeText.floatingOpenFail()); }
    }

    private void backToGame() {
        if (!FloatState.game || FloatState.gameExec == null || FloatState.gameExec.isEmpty()) {
            openApp();
            return;
        }
        try {
            Intent i = new Intent(this, com.winlator.XServerDisplayActivity.class);
            i.putExtra("container_id", FloatState.gameContainer);
            i.putExtra("exec_path", FloatState.gameExec);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(i);
        } catch (Exception e) { toast(ExeText.floatingOpenFail()); }
    }

    private void toast(String s) {
        android.widget.Toast.makeText(this, s, android.widget.Toast.LENGTH_SHORT).show();
    }

    /** Dedicated floating-orb graphic: not the launcher icon. */
    static class OrbView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final Path path = new Path();
        private float expand;
        private float entrance = 1f;
        private boolean working;
        private ValueAnimator pulse;
        private float pulseValue;
        private ValueAnimator expandAnim;

        OrbView(Context c) { super(c); stroke.setStyle(Paint.Style.STROKE); }

        void setExpanded(boolean on) {
            if (expandAnim != null) expandAnim.cancel();
            expandAnim = ValueAnimator.ofFloat(expand, on ? 1f : 0f);
            expandAnim.setDuration(240);
            expandAnim.addUpdateListener(a -> { expand = (float) a.getAnimatedValue(); invalidate(); });
            expandAnim.start();
        }

        void setWorking(boolean on) { working = on; invalidate(); }

        void playEntrance() {
            entrance = 0f;
            ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
            a.setDuration(360);
            a.setInterpolator(new OvershootInterpolator(0.7f));
            a.addUpdateListener(v -> { entrance = (float) v.getAnimatedValue(); invalidate(); });
            a.start();
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            pulse = ValueAnimator.ofFloat(0f, 1f);
            pulse.setDuration(1600);
            pulse.setRepeatCount(ValueAnimator.INFINITE);
            pulse.setRepeatMode(ValueAnimator.REVERSE);
            pulse.addUpdateListener(a -> { pulseValue = (float) a.getAnimatedValue(); invalidate(); });
            pulse.start();
        }

        @Override protected void onDetachedFromWindow() {
            if (pulse != null) pulse.cancel();
            super.onDetachedFromWindow();
        }

        @Override protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight();
            float cx = w / 2f, cy = h / 2f;
            float r = Math.min(w, h) / 2f - ExeUi.dp(getContext(), 3);
            float scale = 0.88f + entrance * 0.12f;
            canvas.save();
            canvas.scale(scale, scale, cx, cy);

            // soft breathing halo
            float halo = 0.55f + pulseValue * 0.45f;
            paint.setShader(new RadialGradient(cx, cy, r * 1.55f,
                    new int[]{0x55FFB020, 0x22FF7A2F, 0x00000000},
                    new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
            paint.setAlpha((int)(120 * halo));
            canvas.drawCircle(cx, cy, r * 1.42f, paint);

            // amber/orange body
            paint.setShader(new LinearGradient(cx - r, cy - r, cx + r, cy + r,
                    new int[]{0xFFFFD36A, 0xFFFFB020, 0xFFFF6B35},
                    new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
            paint.setAlpha(255);
            canvas.drawCircle(cx, cy, r, paint);
            paint.setShader(null);

            stroke.setColor(0xFFFFE2A8);
            stroke.setStrokeWidth(ExeUi.dp(getContext(), 1.4f));
            canvas.drawCircle(cx, cy, r, stroke);

            // dark inner disc
            paint.setColor(0xF20B0D10);
            canvas.drawCircle(cx, cy, r * 0.735f, paint);
            stroke.setColor(0x66FFD36A);
            stroke.setStrokeWidth(ExeUi.dp(getContext(), 1f));
            canvas.drawCircle(cx, cy, r * 0.735f, stroke);

            // two stacked windows + run mark, drawn rather than using an app icon
            float s = r * 0.46f;
            rect.set(cx - s * 0.72f, cy - s * 0.78f, cx + s * 0.55f, cy + s * 0.28f);
            stroke.setColor(0x88FFB020);
            stroke.setStrokeWidth(ExeUi.dp(getContext(), 1.4f));
            canvas.drawRoundRect(rect, s * 0.18f, s * 0.18f, stroke);
            rect.set(cx - s * 0.48f, cy - s * 0.52f, cx + s * 0.82f, cy + s * 0.58f);
            paint.setColor(0xFF151A21);
            canvas.drawRoundRect(rect, s * 0.18f, s * 0.18f, paint);
            stroke.setColor(0xFFFFE2A8);
            canvas.drawRoundRect(rect, s * 0.18f, s * 0.18f, stroke);

            path.reset();
            path.moveTo(cx - s * 0.12f, cy - s * 0.23f);
            path.lineTo(cx + s * 0.30f, cy + s * 0.02f);
            path.lineTo(cx - s * 0.12f, cy + s * 0.27f);
            path.close();
            paint.setColor(0xFFFFB020);
            canvas.drawPath(path, paint);
            paint.setColor(0xFF0B0D10);
            canvas.drawRect(cx - s * 0.34f, cy + s * 0.40f, cx + s * 0.38f, cy + s * 0.47f, paint);

            // expanding indicator follows panel state
            paint.setColor(0xFFFFE2A8);
            paint.setAlpha((int)(70 + 185 * expand));
            float chevY = cy + r * 0.58f;
            path.reset();
            path.moveTo(cx - r * 0.11f, chevY - r * 0.04f + r * 0.07f * expand);
            path.lineTo(cx, chevY + r * 0.03f + r * 0.07f * expand);
            path.lineTo(cx + r * 0.11f, chevY - r * 0.04f + r * 0.07f * expand);
            path.close();
            canvas.drawPath(path, paint);

            if (working) {
                stroke.setColor(0xFFFFE2A8);
                stroke.setStrokeWidth(ExeUi.dp(getContext(), 2f));
                rect.set(cx - r * 0.88f, cy - r * 0.88f, cx + r * 0.88f, cy + r * 0.88f);
                float start = (System.currentTimeMillis() / 7f) % 360f;
                canvas.drawArc(rect, start, 74f, false, stroke);
            }

            canvas.restore();
        }
    }
}
