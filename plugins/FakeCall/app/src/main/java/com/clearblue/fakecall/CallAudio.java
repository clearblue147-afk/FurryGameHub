package com.clearblue.fakecall;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.speech.tts.TextToSpeech;

import java.util.List;
import java.util.Locale;

/** 系统来电路线使用：铃声、震动、TTS 都由本机播放，不建立真实通话。 */
public final class CallAudio {
    private final Context c;
    private Ringtone ringtone;
    private Vibrator vibrator;
    private TextToSpeech tts;
    private boolean ttsReady, muted, stopped;
    private int line;
    private final List<String> lines;
    private final Handler ui = new Handler(Looper.getMainLooper());

    public CallAudio(Context c) {
        this.c = c.getApplicationContext();
        this.lines = CallSession.lines();
    }

    public void startIncoming() {
        stopped = false;
        if (CallSession.ring) {
            try {
                ringtone = RingtoneManager.getRingtone(c,
                        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE));
                if (ringtone != null) {
                    try { if (Build.VERSION.SDK_INT >= 28) ringtone.setLooping(true); } catch (Throwable ignored) {}
                    ringtone.play();
                }
            } catch (Throwable ignored) {}
        }
        if (CallSession.vibrate) {
            try {
                vibrator = (Vibrator) c.getSystemService(Context.VIBRATOR_SERVICE);
                if (vibrator != null) {
                    long[] pattern = {0, 800, 500, 800, 500};
                    if (Build.VERSION.SDK_INT >= 26) {
                        vibrator.vibrate(VibrationEffect.createWaveform(pattern, 0));
                    } else {
                        vibrator.vibrate(pattern, 0);
                    }
                }
            } catch (Throwable ignored) {}
        }
    }

    public void stopIncoming() {
        try { if (ringtone != null && ringtone.isPlaying()) ringtone.stop(); } catch (Throwable ignored) {}
        ringtone = null;
        try { if (vibrator != null) vibrator.cancel(); } catch (Throwable ignored) {}
        vibrator = null;
    }

    public void startVoice() {
        if (!CallSession.voice || muted) return;
        tts = new TextToSpeech(c, new TextToSpeech.OnInitListener() {
            @Override public void onInit(int status) {
                if (status == TextToSpeech.SUCCESS) {
                    ttsReady = true;
                    try { tts.setLanguage(Locale.CHINA); } catch (Throwable ignored) {}
                    try {
                        tts.setAudioAttributes(new AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
                    } catch (Throwable ignored) {}
                    speak();
                }
            }
        });
    }

    private void speak() {
        if (stopped || muted || !ttsReady || tts == null || lines.isEmpty()) return;
        String s = lines.get(line % lines.size());
        line++;
        try { tts.speak(s, TextToSpeech.QUEUE_FLUSH, null, "syscall"); } catch (Throwable ignored) {}
        ui.postDelayed(new Runnable() {
            @Override public void run() { if (!stopped && !muted) speak(); }
        }, 4200);
    }

    public void mute(boolean m) {
        muted = m;
        if (m && tts != null) { try { tts.stop(); } catch (Throwable ignored) {} }
        if (!m) speak();
    }

    public void stopAll() {
        stopped = true;
        stopIncoming();
        try { if (tts != null) { tts.stop(); tts.shutdown(); } } catch (Throwable ignored) {}
        tts = null;
        ui.removeCallbacksAndMessages(null);
    }
}
