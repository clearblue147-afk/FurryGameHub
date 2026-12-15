package com.clearblue.loudalarm;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.animation.AlphaAnimation;
import android.view.animation.Animation;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

public class AlarmActivity extends Activity {
    private Alarm alarm;
    private FrameLayout root;
    private TextView stop;
    private Handler handler;
    private Runnable longPress;
    private boolean stopped;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        
        SpringStyle.install(this);
handler = new Handler(Looper.getMainLooper());
        setVolumeControlStream(AudioManager.STREAM_ALARM);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                | WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD);
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        }
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                android.app.KeyguardManager km = (android.app.KeyguardManager) getSystemService(KEYGUARD_SERVICE);
                if (km != null) km.requestDismissKeyguard(this, null);
            }
        } catch (Throwable ignored) {
        }

        int id = getIntent() == null ? -1 : getIntent().getIntExtra("id", -1);
        alarm = id == -1 ? new Alarm(-1) : AlarmStore.find(this, id);
        if (alarm == null) alarm = new Alarm(-1);
        build();
        startFlash();
        scheduleFinish();
    }

    private void build() {
        root = new FrameLayout(this);
        root.setBackgroundColor(0xFF101614);
        setContentView(root);

        View flash = new View(this);
        flash.setBackgroundColor(Color.WHITE);
        flash.setAlpha(0.06f);
        root.addView(flash, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        AlphaAnimation a = new AlphaAnimation(0.04f, 0.5f);
        a.setDuration(420);
        a.setRepeatMode(Animation.REVERSE);
        a.setRepeatCount(Animation.INFINITE);
        flash.startAnimation(a);

        LinearLayout col = Ui.col(this);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding(Ui.dp(this, 22), Ui.dp(this, 60), Ui.dp(this, 22), Ui.dp(this, 36));
        root.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        TextView tag = Ui.tv(this, "真“闹”钟  ·  正在响", 13, 0xFF57DFB8, true);
        tag.setLetterSpacing(0.08f);
        col.addView(tag);
        col.addView(Ui.spacer(this, 18));

        TextView time = Ui.tv(this, alarm.timeText(), 68, 0xFFFFFFFF, true);
        time.setGravity(Gravity.CENTER);
        col.addView(time);
        col.addView(Ui.spacer(this, 8));

        TextView label = Ui.tv(this, alarm.label == null ? "起床" : alarm.label, 22, 0xFFD8FFF4, true);
        label.setGravity(Gravity.CENTER);
        col.addView(label);
        col.addView(Ui.spacer(this, 10));

        TextView state = Ui.tv(this, "音量已调至最大 · 脉冲响铃 · 强震", 13, 0xFFB3C9C1, false);
        state.setGravity(Gravity.CENTER);
        col.addView(state);
        col.addView(Ui.spacer(this, 30));

        stop = Ui.tv(this, "长按 3 秒停止", 18, 0xFFFFFFFF, true);
        stop.setGravity(Gravity.CENTER);
        stop.setMinHeight(Ui.dp(this, 72));
        stop.setBackground(Ui.bg(this, 0xFF16B98C, 22));
        stop.setPadding(Ui.dp(this, 32), Ui.dp(this, 18), Ui.dp(this, 32), Ui.dp(this, 18));
        stop.setClickable(true);
        col.addView(stop, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 72)));

        TextView tip = Ui.tv(this, "半梦半醒时不会一碰就关；响满设定时长会自动停。", 11.5f, 0xFF8BA39A, false);
        tip.setGravity(Gravity.CENTER);
        tip.setPadding(0, Ui.dp(this, 14), 0, 0);
        col.addView(tip);

        longPress = () -> stopAlarm();
        stop.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    stop.setText("继续按住…");
                    handler.postDelayed(longPress, 3000);
                    return true;
                }
                if (e.getAction() == MotionEvent.ACTION_UP || e.getAction() == MotionEvent.ACTION_CANCEL) {
                    handler.removeCallbacks(longPress);
                    stop.setText("长按 3 秒停止");
                    return true;
                }
                return false;
            }
        });
    }

    private void startFlash() {
        // 屏幕闪烁已经由上面的 AlphaAnimation 完成；不申请相机权限。
    }

    private void scheduleFinish() {
        int sec = alarm == null ? 600 : (alarm.id == -1 ? 10 : Math.max(10, Math.min(900, alarm.durationSec)));
        handler.postDelayed(() -> {
            if (!stopped) finish();
        }, (sec + 2) * 1000L);
    }

    private void stopAlarm() {
        if (stopped) return;
        stopped = true;
        handler.removeCallbacksAndMessages(null);
        Intent i = new Intent(this, AlarmService.class);
        i.setAction(AlarmService.ACTION_STOP);
        try { startService(i); } catch (Throwable ignored) {}
        finish();
    }

    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        int k = event.getKeyCode();
        if (k == KeyEvent.KEYCODE_VOLUME_UP || k == KeyEvent.KEYCODE_VOLUME_DOWN
                || k == KeyEvent.KEYCODE_VOLUME_MUTE) {
            return true;
        }
        return super.dispatchKeyEvent(event);
    }

    @Override public void onBackPressed() {
        // 返回键不能关闭，必须长按停止。
    }

    @Override protected void onDestroy() {
        stopped = true;
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
