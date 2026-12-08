package com.clearblue.loudalarm;

import org.json.JSONObject;

import java.util.Calendar;

public class Alarm {
    public int id;
    public int hour = 7;
    public int minute = 30;
    public int repeatMask = 0; // bit0=周日 ... bit6=周六；0=只响一次
    public String label = "起床";
    public boolean enabled = true;
    public boolean voice = false;
    public String sound = AlarmSounds.SYSTEM;
    public String customUri = "";
    public int durationSec = 600;
    public long lastTriggered = 0;

    public Alarm() {}

    public Alarm(int id) { this.id = id; }

    public boolean repeatsOn(int calendarDay) {
        if (repeatMask == 0) return false;
        return (repeatMask & (1 << (calendarDay - 1))) != 0;
    }

    public String timeText() {
        return String.format(java.util.Locale.CHINA, "%02d:%02d", hour, minute);
    }

    public String repeatText() {
        if (repeatMask == 0) return "只响一次";
        String[] names = {"日", "一", "二", "三", "四", "五", "六"};
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 7; i++) {
            if ((repeatMask & (1 << i)) != 0) sb.append(names[i]);
        }
        return "每周" + sb;
    }

    public JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("id", id);
            o.put("hour", hour);
            o.put("minute", minute);
            o.put("repeat", repeatMask);
            o.put("label", label == null ? "" : label);
            o.put("enabled", enabled);
            o.put("voice", voice);
            o.put("sound", sound == null ? AlarmSounds.SYSTEM : sound);
            o.put("customUri", customUri == null ? "" : customUri);
            o.put("duration", durationSec);
            o.put("last", lastTriggered);
        } catch (Throwable ignored) {
        }
        return o;
    }

    public static Alarm fromJson(JSONObject o) {
        Alarm a = new Alarm();
        a.id = o.optInt("id", 0);
        a.hour = o.optInt("hour", 7);
        a.minute = o.optInt("minute", 30);
        a.repeatMask = o.optInt("repeat", 0);
        a.label = o.optString("label", "起床");
        a.enabled = o.optBoolean("enabled", true);
        a.voice = o.optBoolean("voice", false);
        a.sound = o.optString("sound", AlarmSounds.SYSTEM);
        a.customUri = o.optString("customUri", "");
        a.durationSec = o.optInt("duration", 600);
        a.lastTriggered = o.optLong("last", 0);
        return a;
    }

    public long nextMillis() {
        Calendar now = Calendar.getInstance();
        Calendar c = Calendar.getInstance();
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        c.set(Calendar.HOUR_OF_DAY, hour);
        c.set(Calendar.MINUTE, minute);
        if (repeatMask == 0) {
            if (!c.after(now)) c.add(Calendar.DAY_OF_YEAR, 1);
            return c.getTimeInMillis();
        }
        for (int i = 0; i < 8; i++) {
            Calendar t = (Calendar) c.clone();
            t.add(Calendar.DAY_OF_YEAR, i);
            if (repeatsOn(t.get(Calendar.DAY_OF_WEEK)) && t.after(now)) {
                return t.getTimeInMillis();
            }
        }
        Calendar t = (Calendar) c.clone();
        t.add(Calendar.DAY_OF_YEAR, 8);
        return t.getTimeInMillis();
    }
}
