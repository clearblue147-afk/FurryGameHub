package com.clearblue.fakecall;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.media.AudioManager;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.speech.tts.TextToSpeech;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** 全屏假来电界面：铃声 + 震动 + TTS 语音，接听后计时。 */
public class FakeCallActivity extends Activity {

    private static final String EX_NUMBER = "number";
    private static final String EX_NAME = "name";
    private static final String EX_RING = "ring";
    private static final String EX_VIBRATE = "vibrate";
    private static final String EX_VOICE = "voice";
    private static final String EX_AUTO = "auto";
    private static final String EX_SCRIPT = "script";
    private static final String EX_SYSTEM = "system_call";

    private Palette p;
    private String number = "", name = "未知来电", script = "";
    private boolean ringOn = true, vibrateOn = true, voiceOn = true, auto = false;
    private boolean accepted, logged, muted, speaker, systemMode;
    private int seconds;
    private long startedAt;
    private Ringtone ringtone;
    private Vibrator vibrator;
    private TextToSpeech tts;
    private boolean ttsReady;
    private int lineIndex;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final List<String> lines = new ArrayList<String>();

    private TextView state, timer, acceptBtn, declineBtn, muteBtn, speakerBtn, endBtn;
    private LinearLayout incomingBar, activeBar, avatarBox;

    public static void start(Activity a, String number, String name, boolean ring, boolean vibrate,
                             boolean voice, boolean auto, String script) {
        Intent i = new Intent(a, FakeCallActivity.class);
        i.putExtra(EX_NUMBER, number);
        i.putExtra(EX_NAME, name);
        i.putExtra(EX_RING, ring);
        i.putExtra(EX_VIBRATE, vibrate);
        i.putExtra(EX_VOICE, voice);
        i.putExtra(EX_AUTO, auto);
        i.putExtra(EX_SCRIPT, script);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        a.startActivity(i);
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        
        SpringStyle.install(this);
p = Palette.of(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED);
        getWindow().setStatusBarColor(p.bg);
        getWindow().setNavigationBarColor(p.bg);
        getWindow().getDecorView().setSystemUiVisibility(p.dark ? 0
                : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        setVolumeControlStream(AudioManager.STREAM_RING);

        Intent i = getIntent();
        number = safe(i.getStringExtra(EX_NUMBER), "未知号码");
        name = safe(i.getStringExtra(EX_NAME), "未知来电");
        script = safe(i.getStringExtra(EX_SCRIPT), "");
        ringOn = i.getBooleanExtra(EX_RING, true);
        vibrateOn = i.getBooleanExtra(EX_VIBRATE, true);
        voiceOn = i.getBooleanExtra(EX_VOICE, true);
        auto = i.getBooleanExtra(EX_AUTO, false);
        systemMode = i.getBooleanExtra(EX_SYSTEM, false);
        splitScript();

        build();
        if (!systemMode) playIncoming();
        if (auto) ui.postDelayed(new Runnable() {
            @Override public void run() { if (!accepted && !isFinishing()) accept(); }
        }, 5000);
    }

    private String safe(String s, String d) { return s == null || s.length() == 0 ? d : s; }

    private void splitScript() {
        lines.clear();
        String[] raw = script.split("[\\n。！？!?]");
        for (String s : raw) {
            String t = s.trim();
            if (t.length() > 0) lines.add(t);
        }
        if (lines.isEmpty()) {
            lines.add("喂，你好，我这边信号不太好。");
            lines.add("你现在方便说话吗？");
            lines.add("好，那就这样，我先挂了。");
        }
    }

    private void build() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(p.bg);
        setContentView(root, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout page = Ui.col(this);
        page.setPadding(Ui.dp(this, 24), Ui.dp(this, 30), Ui.dp(this, 24), Ui.dp(this, 24));
        page.setGravity(Gravity.CENTER_HORIZONTAL);
        root.addView(page, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        TextView tag = Ui.tv(this, "模拟来电", 12, p.chipText, true);
        tag.setGravity(Gravity.CENTER);
        tag.setPadding(Ui.dp(this, 12), Ui.dp(this, 5), Ui.dp(this, 12), Ui.dp(this, 5));
        tag.setBackground(Ui.bg(this, p.chipBg, 12));
        page.addView(tag);

        View topSpace = new View(this);
        page.addView(topSpace, new LinearLayout.LayoutParams(1, 0, 0.28f));

        avatarBox = Ui.col(this);
        avatarBox.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView avatar = Ui.tv(this, name.substring(0, 1), 34, p.onPrimary, true);
        avatar.setGravity(Gravity.CENTER);
        avatar.setBackground(Ui.circle(this, p.primary));
        avatarBox.addView(avatar, new LinearLayout.LayoutParams(Ui.dp(this, 108), Ui.dp(this, 108)));
        TextView nm = Ui.tv(this, name, 28, p.text, true);
        nm.setPadding(0, Ui.dp(this, 18), 0, 0);
        avatarBox.addView(nm);
        TextView num = Ui.tv(this, number, 17, p.textSub, false);
        num.setPadding(0, Ui.dp(this, 5), 0, 0);
        avatarBox.addView(num);
        state = Ui.tv(this, "来电", 13, p.textSub, false);
        state.setPadding(0, Ui.dp(this, 10), 0, 0);
        avatarBox.addView(state);
        timer = Ui.tv(this, "", 14, p.primary, true);
        timer.setPadding(0, Ui.dp(this, 8), 0, 0);
        avatarBox.addView(timer);
        page.addView(avatarBox);

        View midSpace = new View(this);
        page.addView(midSpace, new LinearLayout.LayoutParams(1, 0, 0.42f));

        // 接听 / 挂断
        incomingBar = Ui.row(this);
        incomingBar.setGravity(Gravity.CENTER);
        declineBtn = circleButton("挂断", p.danger, Color.WHITE);
        declineBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { decline(); }
        });
        acceptBtn = circleButton("接听", p.primary, p.onPrimary);
        acceptBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { accept(); }
        });
        incomingBar.addView(declineBtn, new LinearLayout.LayoutParams(Ui.dp(this, 78), Ui.dp(this, 78)));
        incomingBar.addView(Ui.hspacer(this, 46));
        incomingBar.addView(acceptBtn, new LinearLayout.LayoutParams(Ui.dp(this, 78), Ui.dp(this, 78)));
        page.addView(incomingBar);

        // 接通后的控制
        activeBar = Ui.col(this);
        activeBar.setVisibility(View.GONE);
        LinearLayout tools = Ui.row(this);
        tools.setGravity(Gravity.CENTER);
        muteBtn = circleButton("静音", p.surfaceAlt, p.text);
        muteBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                muted = !muted;
                muteBtn.setText(muted ? "已静音" : "静音");
                if (muted) { if (tts != null) tts.stop(); }
                else speakNext();
            }
        });
        speakerBtn = circleButton("扬声器", p.surfaceAlt, p.text);
        speakerBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                speaker = !speaker;
                AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
                try { am.setSpeakerphoneOn(speaker); } catch (Throwable ignored) {}
                speakerBtn.setText(speaker ? "扬声器开" : "扬声器");
            }
        });
        endBtn = circleButton("结束", p.danger, Color.WHITE);
        endBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { decline(); }
        });
        tools.addView(muteBtn, new LinearLayout.LayoutParams(Ui.dp(this, 64), Ui.dp(this, 64)));
        tools.addView(Ui.hspacer(this, 12));
        tools.addView(speakerBtn, new LinearLayout.LayoutParams(Ui.dp(this, 64), Ui.dp(this, 64)));
        tools.addView(Ui.hspacer(this, 12));
        tools.addView(endBtn, new LinearLayout.LayoutParams(Ui.dp(this, 64), Ui.dp(this, 64)));
        activeBar.addView(tools);

        TextView hint = Ui.tv(this, "对方声音由系统 TTS 模拟；不会产生真实通话和话费。", 11.5f, p.textSub, false);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, Ui.dp(this, 20), 0, 0);
        activeBar.addView(hint);
        page.addView(activeBar);

        TextView foot = Ui.tv(this, "假来电 · 仅本机模拟", 11, p.textSub, false);
        foot.setGravity(Gravity.CENTER);
        foot.setPadding(0, Ui.dp(this, 18), 0, 0);
        page.addView(foot);
    }

    private TextView circleButton(String text, int fill, int color) {
        TextView t = Ui.tv(this, text, 13, color, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.circle(this, fill));
        t.setClickable(true);
        t.setMinWidth(Ui.dp(this, 64));
        return t;
    }

    private void playIncoming() {
        if (ringOn) {
            try {
                ringtone = RingtoneManager.getRingtone(this,
                        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE));
                if (ringtone != null) {
                    try { ringtone.setLooping(true); } catch (Throwable ignored) {}
                    ringtone.play();
                }
            } catch (Throwable ignored) {}
        }
        if (vibrateOn) {
            try {
                vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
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
        ui.post(tickRunnable);
    }

    private final Runnable tickRunnable = new Runnable() {
        @Override public void run() {
            if (accepted) {
                seconds = (int) ((System.currentTimeMillis() - startedAt) / 1000);
                timer.setText(String.format(Locale.CHINA, "%02d:%02d", seconds / 60, seconds % 60));
                ui.postDelayed(this, 1000);
            }
        }
    };

    private void accept() {
        if (accepted) return;
        if (systemMode) {
            accepted = true;
            FakeCallConnectionService.answerCurrent();
            finish();
            return;
        }
        accepted = true;
        startedAt = System.currentTimeMillis();
        stopIncoming();
        incomingBar.setVisibility(View.GONE);
        activeBar.setVisibility(View.VISIBLE);
        state.setText("通话中 · 模拟");
        timer.setText("00:00");
        ui.post(tickRunnable);
        if (!systemMode && voiceOn) startTts();
    }

    private void startTts() {
        if (tts != null) {
            ttsReady = true;
            speakNext();
            return;
        }
        tts = new TextToSpeech(this, new TextToSpeech.OnInitListener() {
            @Override public void onInit(int status) {
                if (status == TextToSpeech.SUCCESS) {
                    ttsReady = true;
                    try { tts.setLanguage(Locale.CHINA); } catch (Throwable ignored) {}
                    speakNext();
                }
            }
        });
    }

    private void speakNext() {
        if (!voiceOn || muted || !ttsReady || tts == null || lines.isEmpty()) return;
        String line = lines.get(lineIndex % lines.size());
        lineIndex++;
        try { tts.speak(line, TextToSpeech.QUEUE_FLUSH, null, "fakecall"); } catch (Throwable ignored) {}
        ui.postDelayed(new Runnable() {
            @Override public void run() { if (accepted && !muted) speakNext(); }
        }, 4200);
    }

    private void stopIncoming() {
        try { if (ringtone != null && ringtone.isPlaying()) ringtone.stop(); } catch (Throwable ignored) {}
        ringtone = null;
        try { if (vibrator != null) vibrator.cancel(); } catch (Throwable ignored) {}
        vibrator = null;
    }

    private void decline() {
        stopIncoming();
        if (systemMode) {
            FakeCallConnectionService.hangupCurrent();
            finish();
            return;
        }
        if (!logged) {
            logged = true;
            CallLog.add(this, number, name, accepted ? seconds : 0, !accepted);
        }
        finish();
    }

    @Override public void onBackPressed() { decline(); }

    @Override protected void onDestroy() {
        stopIncoming();
        try {
            if (tts != null) { tts.stop(); tts.shutdown(); }
        } catch (Throwable ignored) {}
        ui.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
