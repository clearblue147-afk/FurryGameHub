package com.clearblue.loudalarm;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.res.AssetFileDescriptor;
import android.database.Cursor;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.TimePicker;
import android.widget.Toast;

public class AlarmEditActivity extends Activity {
    private Palette p;
    private Alarm alarm;
    private TimePicker picker;
    private EditText label;
    private CheckBox[] days;
    private Switch voice;
    private int duration = 600;
    private TextView durationText;

    private String soundId = AlarmSounds.SYSTEM;
    private String customUri = "";
    private String customName = "";
    private boolean scaryPreviewed;
    private LinearLayout soundList;
    private TextView soundStatus;
    private MediaPlayer preview;
    private Handler handler;
    private Runnable previewStop;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        
        SpringStyle.install(this);
p = Palette.of(this);
        handler = new Handler(Looper.getMainLooper());
        int id = getIntent() == null ? -1 : getIntent().getIntExtra("id", -1);
        alarm = id == -1 ? new Alarm(AlarmStore.nextId(this)) : AlarmStore.find(this, id);
        if (alarm == null) alarm = new Alarm(AlarmStore.nextId(this));
        soundId = alarm.sound == null ? AlarmSounds.SYSTEM : alarm.sound;
        customUri = alarm.customUri == null ? "" : alarm.customUri;
        scaryPreviewed = AlarmSounds.SCARY.equals(soundId);
        setContentView(build());
    }

    private View build() {
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(p.bg);
        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 18), Ui.dp(this, 18), Ui.dp(this, 18), Ui.dp(this, 28));
        sv.addView(col, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        col.addView(Ui.tv(this, alarm.id > 0 ? "编辑闹钟" : "新建闹钟", 26, p.text, true));
        TextView sub = Ui.tv(this, "到点全屏、最大音量、脉冲响铃；默认不贪睡。", 12.5f, p.textSub, false);
        sub.setPadding(0, Ui.dp(this, 5), 0, Ui.dp(this, 12));
        col.addView(sub);

        LinearLayout card = card();
        picker = new TimePicker(this);
        picker.setIs24HourView(true);
        picker.setHour(alarm.hour);
        picker.setMinute(alarm.minute);
        card.addView(picker);
        col.addView(card);
        col.addView(Ui.spacer(this, 10));

        LinearLayout labelCard = card();
        labelCard.addView(Ui.tv(this, "标签", 13, p.textSub, true));
        label = new TrEditText(this);
        label.setText(alarm.label == null ? "起床" : alarm.label);
        label.setHint("例如：起床 / 开会 / 吃药");
        label.setTextSize(15);
        label.setTextColor(p.text);
        label.setHintTextColor(p.textSub);
        label.setSingleLine(true);
        label.setBackground(Ui.strokeBg(this, p.surfaceAlt, 12, p.divider, 1));
        label.setPadding(Ui.dp(this, 12), Ui.dp(this, 9), Ui.dp(this, 12), Ui.dp(this, 9));
        labelCard.addView(label, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 46)));
        col.addView(labelCard);
        col.addView(Ui.spacer(this, 10));

        LinearLayout repeatCard = card();
        repeatCard.addView(Ui.tv(this, "重复", 13, p.textSub, true));
        LinearLayout row = Ui.row(this);
        row.setPadding(0, Ui.dp(this, 6), 0, 0);
        days = new CheckBox[7];
        String[] names = {"日", "一", "二", "三", "四", "五", "六"};
        for (int i = 0; i < 7; i++) {
            days[i] = new TrCheckBox(this);
            days[i].setText(names[i]);
            days[i].setTextColor(p.text);
            days[i].setTextSize(13);
            days[i].setChecked((alarm.repeatMask & (1 << i)) != 0);
            days[i].setButtonTintList(android.content.res.ColorStateList.valueOf(p.primary));
            row.addView(days[i], new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        repeatCard.addView(row);
        TextView repeatHint = Ui.tv(this, "一个都不选 = 只响一次；选中的星期每天到点响。", 11.5f, p.textSub, false);
        repeatHint.setPadding(0, Ui.dp(this, 4), 0, 0);
        repeatCard.addView(repeatHint);
        col.addView(repeatCard);
        col.addView(Ui.spacer(this, 10));

        LinearLayout soundCard = card();
        soundCard.addView(Ui.tv(this, "闹铃声音", 16, p.text, true));
        TextView soundHint = Ui.tv(this, "每个都能先试听再选；本地音频从手机文件里选。", 11.5f, p.textSub, false);
        soundHint.setPadding(0, Ui.dp(this, 5), 0, Ui.dp(this, 6));
        soundCard.addView(soundHint);
        soundStatus = Ui.tv(this, "", 12, p.primary, true);
        soundStatus.setPadding(0, 0, 0, Ui.dp(this, 6));
        soundCard.addView(soundStatus);
        soundList = Ui.col(this);
        soundCard.addView(soundList);
        col.addView(soundCard);
        col.addView(Ui.spacer(this, 10));
        renderSounds();

        LinearLayout optCard = card();
        voice = new TrSwitch(this);
        voice.setText("响铃时语音喊“起床了”");
        voice.setTextColor(p.text);
        voice.setTextSize(13.5f);
        voice.setChecked(alarm.voice);
        optCard.addView(voice);
        optCard.addView(Ui.spacer(this, 10));
        optCard.addView(Ui.tv(this, "响铃时长（到点自动停，防止无限吵）", 13, p.textSub, true));
        LinearLayout durRow = Ui.row(this);
        durRow.setPadding(0, Ui.dp(this, 6), 0, 0);
        String[] labels = {"5 分钟", "10 分钟", "15 分钟"};
        final int[] values = {300, 600, 900};
        if (alarm.durationSec > 0) duration = alarm.durationSec;
        durationText = Ui.tv(this, "", 13, p.primary, true);
        final TextView[] chips = new TextView[3];
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            chips[i] = Ui.chip(this, p, labels[i], duration == values[i]);
            chips[i].setOnClickListener(x -> {
                duration = values[idx];
                for (int k = 0; k < chips.length; k++) {
                    boolean on = duration == values[k];
                    chips[k].setTextColor(on ? p.onPrimary : p.text);
                    chips[k].setBackground(Ui.bg(this, on ? p.primary : p.surfaceAlt, 12));
                }
                durationText.setText("当前：" + (duration / 60) + " 分钟");
            });
            durRow.addView(chips[i]);
            durRow.addView(Ui.hspacer(this, 8));
        }
        durationText.setText("当前：" + (duration / 60) + " 分钟");
        optCard.addView(durRow);
        optCard.addView(durationText);
        col.addView(optCard);
        col.addView(Ui.spacer(this, 16));

        TextView save = Ui.button(this, p, "保存并启用", p.primary, p.onPrimary, 16);
        save.setOnClickListener(v -> save());
        col.addView(save, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 54)));

        TextView del = Ui.tv(this, "删除这个闹钟", 12.5f, p.danger, true);
        del.setGravity(Gravity.CENTER);
        del.setMinHeight(Ui.dp(this, 44));
        del.setOnClickListener(v -> {
            stopPreview();
            AlarmStore.delete(this, alarm.id);
            AlarmScheduler.cancel(this, alarm.id);
            setResult(RESULT_OK);
            finish();
        });
        col.addView(del);
        return sv;
    }

    private LinearLayout card() {
        LinearLayout c = Ui.col(this);
        c.setBackground(Ui.bg(this, p.surface, 18));
        c.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        return c;
    }

    private void renderSounds() {
        if (soundList == null) return;
        soundList.removeAllViews();
        for (int i = 0; i < AlarmSounds.IDS.length; i++) {
            final String id = AlarmSounds.IDS[i];
            soundList.addView(soundRow(id));
        }
        if (soundStatus != null) {
            String current = AlarmSounds.label(soundId);
            if (AlarmSounds.CUSTOM.equals(soundId) && customName.length() > 0) {
                current = "本地音频 · " + customName;
            }
            soundStatus.setText("当前：" + current);
        }
    }

    private View soundRow(final String id) {
        final boolean selected = id.equals(soundId);
        final boolean scary = AlarmSounds.isScary(id);
        LinearLayout row = Ui.row(this);
        row.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8));
        row.setBackground(Ui.bg(this, selected ? p.surfaceAlt : p.surface, 12));
        row.setOnClickListener(v -> selectSound(id));

        LinearLayout info = Ui.col(this);
        TextView title = Ui.tv(this, AlarmSounds.label(id), 14, selected ? p.primary : p.text, true);
        info.addView(title);
        String note = AlarmSounds.note(id);
        if (scary && scaryPreviewed) note = "已试听，可以选它了";
        if (AlarmSounds.CUSTOM.equals(id) && customName.length() > 0) {
            note = "已选：" + customName;
        }
        TextView noteView = Ui.tv(this, note, 10.5f, p.textSub, false);
        noteView.setPadding(0, Ui.dp(this, 2), 0, 0);
        info.addView(noteView);
        row.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView previewBtn = Ui.tv(this, "试听", 12, p.primary, true);
        previewBtn.setGravity(Gravity.CENTER);
        previewBtn.setMinWidth(Ui.dp(this, 48));
        previewBtn.setMinHeight(Ui.dp(this, 40));
        previewBtn.setBackground(Ui.bg(this, p.surfaceAlt, 10));
        previewBtn.setPadding(Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8), Ui.dp(this, 4));
        previewBtn.setOnClickListener(v -> previewSound(id));
        row.addView(previewBtn);

        TextView selectBtn = Ui.tv(this, selected ? "已选" : "选择", 12,
                selected ? p.primary : p.textSub, true);
        selectBtn.setGravity(Gravity.CENTER);
        selectBtn.setMinWidth(Ui.dp(this, 52));
        selectBtn.setMinHeight(Ui.dp(this, 40));
        selectBtn.setPadding(Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4));
        selectBtn.setOnClickListener(v -> selectSound(id));
        row.addView(selectBtn);
        return row;
    }

    private void selectSound(String id) {
        if (AlarmSounds.SCARY.equals(id) && !scaryPreviewed) {
            showScaryWarning();
            return;
        }
        if (AlarmSounds.CUSTOM.equals(id) && customUri.length() == 0) {
            chooseCustomAudio();
            return;
        }
        soundId = id;
        if (!AlarmSounds.SCARY.equals(id)) scaryPreviewed = false;
        renderSounds();
    }

    private void previewSound(String id) {
        if (AlarmSounds.CUSTOM.equals(id) && customUri.length() == 0) {
            chooseCustomAudio();
            return;
        }
        if (AlarmSounds.SCARY.equals(id)) {
            showScaryWarning();
            return;
        }
        startPreview(id, false);
    }

    /** 惊吓录音不先警告、不在低音量下试听，就不允许选中。 */
    private void showScaryWarning() {
        new TrAlertDialogBuilder(this)
                .setTitle("先试听，再选它")
                .setMessage("这段音频非常吵，可能直接把人吓醒。不戴耳机都会嫌吵，戴耳机可能伤耳朵。\n\n"
                        + "请先摘下耳机，把手机音量调低。试听只放 3 秒，音量限制在 25%；确认能接受后再选择。")
                .setPositiveButton("摘掉耳机，试听 3 秒", (d, w) -> startPreview(AlarmSounds.SCARY, true))
                .setNegativeButton("先不选", null)
                .show();
    }

    private void startPreview(final String id, final boolean scary) {
        stopPreview();
        MediaPlayer mp = null;
        try {
            mp = new MediaPlayer();
            mp.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build());
            int raw = AlarmSounds.raw(id);
            if (raw != 0) {
                AssetFileDescriptor afd = getResources().openRawResourceFd(raw);
                if (afd == null) throw new java.io.IOException("raw sound not found");
                try {
                    mp.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
                } finally {
                    afd.close();
                }
            } else if (AlarmSounds.CUSTOM.equals(id)) {
                mp.setDataSource(this, Uri.parse(customUri));
            } else {
                Uri uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
                if (uri == null) uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
                mp.setDataSource(this, uri);
            }
            mp.prepare();
            mp.setLooping(false);
            mp.setVolume(scary ? 0.25f : 0.55f, scary ? 0.25f : 0.55f);
            mp.start();
            preview = mp;
            mp = null;
            int seconds = scary ? 3 : 6;
            if (soundStatus != null) {
                soundStatus.setText(scary ? "正在试听 3 秒（音量 25%）" : "正在试听（音量已限制）");
            }
            previewStop = () -> {
                stopPreview();
                if (scary) {
                    scaryPreviewed = true;
                    Tr.toast(this, "试听结束；确认能接受后，再点“选择”。", Toast.LENGTH_SHORT).show();
                }
                renderSounds();
            };
            handler.postDelayed(previewStop, seconds * 1000L);
        } catch (Throwable t) {
            try { if (mp != null) mp.release(); } catch (Throwable ignored) {}
            stopPreview();
            Tr.toast(this, "这段音频暂时无法试听，请换一个音源。", Toast.LENGTH_SHORT).show();
        }
    }

    private void stopPreview() {
        if (handler != null) {
            if (previewStop != null) handler.removeCallbacks(previewStop);
            previewStop = null;
        }
        try {
            if (preview != null) {
                preview.stop();
                preview.release();
            }
        } catch (Throwable ignored) {
        }
        preview = null;
    }

    private void chooseCustomAudio() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("audio/*");
        try {
            startActivityForResult(i, 31);
        } catch (Throwable t) {
            Tr.toast(this, "当前系统没有可用的文件选择器。", Toast.LENGTH_SHORT).show();
        }
    }

    private String displayName(Uri uri) {
        Cursor c = null;
        try {
            c = getContentResolver().query(uri, null, null, null, null);
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) {
                    String name = c.getString(idx);
                    if (name != null && name.length() > 0) return name;
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (c != null) c.close();
        }
        String last = uri.getLastPathSegment();
        return last == null ? "本地音频" : last;
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != 31 || resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        try {
            int flags = data.getFlags() & Intent.FLAG_GRANT_READ_URI_PERMISSION;
            getContentResolver().takePersistableUriPermission(uri, flags);
        } catch (Throwable ignored) {
        }
        customUri = uri.toString();
        customName = displayName(uri);
        soundId = AlarmSounds.CUSTOM;
        scaryPreviewed = false;
        renderSounds();
        Tr.toast(this, "已选择本地音频；建议先点“试听”确认音量。", Toast.LENGTH_SHORT).show();
    }

    private void save() {
        stopPreview();
        alarm.hour = picker.getHour();
        alarm.minute = picker.getMinute();
        alarm.label = label.getText().toString().trim();
        if (alarm.label.length() == 0) alarm.label = "起床";
        int mask = 0;
        for (int i = 0; i < 7; i++) if (days[i].isChecked()) mask |= (1 << i);
        alarm.repeatMask = mask;
        alarm.voice = voice.isChecked();
        alarm.sound = soundId;
        alarm.customUri = customUri;
        alarm.durationSec = duration;
        alarm.enabled = true;
        AlarmStore.put(this, alarm);
        AlarmScheduler.schedule(this, alarm);
        setResult(RESULT_OK);
        finish();
    }

    @Override protected void onPause() {
        stopPreview();
        super.onPause();
    }

    @Override protected void onDestroy() {
        stopPreview();
        if (handler != null) handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
