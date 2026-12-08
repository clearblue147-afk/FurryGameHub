package com.clearblue.loudalarm;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.content.res.AssetFileDescriptor;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.media.ToneGenerator;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.speech.tts.TextToSpeech;

import java.util.Locale;

public class AlarmService extends Service {
    public static final String ACTION_START = "com.clearblue.loudalarm.START";
    public static final String ACTION_STOP = "com.clearblue.loudalarm.STOP";
    private static final String CHANNEL = "loud_alarm";
    private static final int NOTIF_ID = 7001;

    private Alarm alarm;
    private MediaPlayer player;
    private ToneGenerator tone;
    private Vibrator vibrator;
    private TextToSpeech tts;
    private PowerManager.WakeLock wake;
    private AudioManager audio;
    private Handler handler;
    private Runnable pulse;
    private Runnable guard;
    private Runnable timeout;
    private boolean ringing;

    @Override public void onCreate() {
        super.onCreate();
        handler = new Handler(Looper.getMainLooper());
        audio = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        if (Build.VERSION.SDK_INT >= 31) {
            VibratorManager vm = (VibratorManager) getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
            vibrator = vm == null ? null : vm.getDefaultVibrator();
        } else {
            vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        }
        createChannel();
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopAlarm();
            return START_NOT_STICKY;
        }
        int id = intent == null ? -1 : intent.getIntExtra("id", -1);
        if (id == -1) {
            alarm = new Alarm(-1);
            alarm.label = "试响";
            alarm.durationSec = 10;
        } else {
            alarm = AlarmStore.find(this, id);
        }
        if (alarm == null) {
            stopSelf();
            return START_NOT_STICKY;
        }
        startForeground(NOTIF_ID, notification());
        acquireWake();
        startRinging();
        return START_NOT_STICKY;
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        NotificationChannel ch = new NotificationChannel(CHANNEL, "闹钟", NotificationManager.IMPORTANCE_HIGH);
        ch.setDescription("到点响铃，锁屏全屏显示");
        ch.setSound(null, null);
        ch.enableVibration(false);
        ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        try {
            ch.setBypassDnd(true);
        } catch (Throwable ignored) {
        }
        nm.createNotificationChannel(ch);
    }

    private Notification notification() {
        Intent open = new Intent(this, AlarmActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        open.putExtra("id", alarm == null ? -1 : alarm.id);
        int pflags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) pflags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pi = PendingIntent.getActivity(this, 88, open, pflags);

        Intent stop = new Intent(this, AlarmService.class);
        stop.setAction(ACTION_STOP);
        PendingIntent stopPi = PendingIntent.getService(this, 89, stop,
                (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0) | PendingIntent.FLAG_UPDATE_CURRENT);

        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL) : new Notification.Builder(this);
        b.setContentTitle("真“闹”钟 · " + (alarm == null ? "起床" : alarm.label))
                .setContentText(alarm == null ? "" : alarm.timeText() + "  正在响")
                .setSmallIcon(R.drawable.ic_alarm_launcher)
                .setCategory(Notification.CATEGORY_ALARM)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setPriority(Notification.PRIORITY_MAX)
                .setOngoing(true)
                .setAutoCancel(false)
                .setContentIntent(pi)
                .setFullScreenIntent(pi, true)
                .addAction(0, "停止", stopPi);
        return b.build();
    }

    private void acquireWake() {
        try {
            PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
            if (pm == null) return;
            if (wake != null && wake.isHeld()) wake.release();
            wake = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "LoudAlarm:ring");
            wake.setReferenceCounted(false);
            long ms = Math.max(60000, (alarm == null ? 600 : alarm.durationSec) * 1000L + 30000);
            wake.acquire(ms);
        } catch (Throwable ignored) {
        }
    }

    private void startRinging() {
        if (ringing) return;
        ringing = true;
        int max = audio == null ? 7 : audio.getStreamMaxVolume(AudioManager.STREAM_ALARM);
        try {
            if (audio != null) audio.setStreamVolume(AudioManager.STREAM_ALARM, max, 0);
        } catch (Throwable ignored) {
        }
        try {
            player = openAlarmPlayer();
            player.setLooping(true);
            player.prepare();
            player.start();
        } catch (Throwable t) {
            try {
                if (player != null) { player.release(); player = null; }
                Uri uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
                if (uri == null) uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
                player = new MediaPlayer();
                player.setAudioAttributes(alarmAttributes());
                player.setDataSource(this, uri);
                player.setLooping(true);
                player.prepare();
                player.start();
            } catch (Throwable again) {
                try {
                    tone = new ToneGenerator(AudioManager.STREAM_ALARM, 100);
                    tone.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 1500);
                } catch (Throwable ignored) {
                }
            }
        }

        try {
            long[] pattern = {0, 900, 350, 900, 350, 1400};
            if (Build.VERSION.SDK_INT >= 26) {
                vibrator.vibrate(VibrationEffect.createWaveform(pattern, 0));
            } else {
                vibrator.vibrate(pattern, 0);
            }
        } catch (Throwable ignored) {
        }

        if (alarm == null || AlarmSounds.SYSTEM.equals(alarm.sound)) {
            pulse = new Runnable() {
                @Override public void run() {
                    if (!ringing) return;
                    try {
                        if (tone == null) tone = new ToneGenerator(AudioManager.STREAM_ALARM, 100);
                        tone.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 1200);
                    } catch (Throwable ignored) {
                    }
                    handler.postDelayed(this, 1700);
                }
            };
            handler.postDelayed(pulse, 1200);
        }

        guard = new Runnable() {
            @Override public void run() {
                if (!ringing) return;
                try {
                    if (audio != null) {
                        int max = audio.getStreamMaxVolume(AudioManager.STREAM_ALARM);
                        if (audio.getStreamVolume(AudioManager.STREAM_ALARM) < max) {
                            audio.setStreamVolume(AudioManager.STREAM_ALARM, max, 0);
                        }
                    }
                } catch (Throwable ignored) {
                }
                handler.postDelayed(this, 500);
            }
        };
        handler.postDelayed(guard, 500);

        if (alarm != null && alarm.voice) speak(alarm.label + "，起床了");

        int duration = alarm == null ? 600 : Math.max(10, Math.min(900, alarm.durationSec));
        timeout = new Runnable() {
            @Override public void run() { stopAlarm(); }
        };
        handler.postDelayed(timeout, duration * 1000L);
    }

    private AudioAttributes alarmAttributes() {
        return new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
    }

    /** 选中的内置音源、用户本地音频，或系统默认闹铃。 */
    private MediaPlayer openAlarmPlayer() throws Exception {
        MediaPlayer mp = new MediaPlayer();
        mp.setAudioAttributes(alarmAttributes());
        String sound = alarm == null ? AlarmSounds.SYSTEM : alarm.sound;
        int raw = AlarmSounds.raw(sound);
        if (AlarmSounds.CUSTOM.equals(sound) && alarm != null
                && alarm.customUri != null && alarm.customUri.length() > 0) {
            mp.setDataSource(this, Uri.parse(alarm.customUri));
            return mp;
        }
        if (raw != 0) {
            AssetFileDescriptor afd = getResources().openRawResourceFd(raw);
            if (afd == null) throw new java.io.IOException("raw sound not found");
            try {
                mp.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
            } finally {
                afd.close();
            }
            return mp;
        }
        Uri uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
        if (uri == null) uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
        mp.setDataSource(this, uri);
        return mp;
    }

    private void speak(String text) {
        try {
            tts = new TextToSpeech(this, status -> {
                try {
                    if (status == TextToSpeech.SUCCESS && tts != null) {
                        tts.setLanguage(Locale.CHINA);
                        tts.setSpeechRate(0.9f);
                        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "loud_alarm_voice");
                    }
                } catch (Throwable ignored) {
                }
            });
        } catch (Throwable ignored) {
        }
    }

    private void stopAlarm() {
        ringing = false;
        if (handler != null) {
            if (pulse != null) handler.removeCallbacks(pulse);
            if (guard != null) handler.removeCallbacks(guard);
            if (timeout != null) handler.removeCallbacks(timeout);
        }
        try { if (player != null) { player.stop(); player.release(); } } catch (Throwable ignored) { player = null; }
        try { if (tone != null) { tone.stopTone(); tone.release(); } } catch (Throwable ignored) { tone = null; }
        try { if (vibrator != null) vibrator.cancel(); } catch (Throwable ignored) {}
        try { if (tts != null) { tts.stop(); tts.shutdown(); } } catch (Throwable ignored) { tts = null; }
        try { if (wake != null && wake.isHeld()) wake.release(); } catch (Throwable ignored) {}
        try { stopForeground(true); } catch (Throwable ignored) {}
        stopSelf();
    }

    @Override public void onDestroy() {
        stopAlarm();
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
