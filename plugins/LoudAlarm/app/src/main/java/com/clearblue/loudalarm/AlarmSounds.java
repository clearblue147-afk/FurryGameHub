package com.clearblue.loudalarm;

/** 内置闹铃与自定义音频的统一入口。 */
public final class AlarmSounds {
    public static final String SYSTEM = "system";
    public static final String PULSE = "pulse";
    public static final String SIREN = "siren";
    public static final String BELL = "bell";
    public static final String BUZZ = "buzz";
    public static final String SCARY = "scary";
    public static final String CUSTOM = "custom";

    public static final String[] IDS = {SYSTEM, SCARY, PULSE, SIREN, BELL, BUZZ, CUSTOM};

    private AlarmSounds() {}

    public static String label(String id) {
        if (SCARY.equals(id)) return "极吵·惊吓录音";
        if (PULSE.equals(id)) return "脉冲双音";
        if (SIREN.equals(id)) return "高低警报";
        if (BELL.equals(id)) return "机械老铃";
        if (BUZZ.equals(id)) return "低频硬蜂鸣";
        if (CUSTOM.equals(id)) return "本地音频";
        return "系统闹钟";
    }

    public static String note(String id) {
        if (SCARY.equals(id)) return "必须先试听；非常吵，戴耳机可能伤耳朵";
        if (CUSTOM.equals(id)) return "从手机里选一段音频，建议先试听";
        return "内置音源，可直接试听";
    }

    public static int raw(String id) {
        if (SCARY.equals(id)) return R.raw.alarm_scare;
        if (PULSE.equals(id)) return R.raw.alarm_pulse;
        if (SIREN.equals(id)) return R.raw.alarm_siren;
        if (BELL.equals(id)) return R.raw.alarm_bell;
        if (BUZZ.equals(id)) return R.raw.alarm_buzz;
        return 0;
    }

    public static boolean isScary(String id) {
        return SCARY.equals(id);
    }
}
