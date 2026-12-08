package com.clearblue.sparkguard;

import org.json.JSONObject;

public final class TaskItem {
    public String id;
    public String appId;
    public String contact;
    public String time;      // HH:mm
    public boolean enabled = true;
    public String lastResult = "";
    /** 每次任务连续执行次数；默认 1。 */
    public int runTimes = 1;

    public TaskItem() {}

    public TaskItem(String appId, String contact, String time) {
        this.id = String.valueOf(System.currentTimeMillis()) + "_" + Math.abs(contact.hashCode());
        this.appId = appId;
        this.contact = contact;
        this.time = time;
    }

    public AppProfile profile() { return AppProfile.byId(appId); }

    public JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("id", id); o.put("app", appId); o.put("contact", contact);
            o.put("time", time); o.put("enabled", enabled); o.put("last", lastResult);
            o.put("run_times", runTimes);
        } catch (Throwable ignored) {}
        return o;
    }

    public static TaskItem from(JSONObject o) {
        TaskItem t = new TaskItem();
        t.id = o.optString("id");
        t.appId = o.optString("app", "douyin");
        t.contact = o.optString("contact");
        t.time = o.optString("time", "09:00");
        t.enabled = o.optBoolean("enabled", true);
        t.lastResult = o.optString("last", "");
        t.runTimes = Math.max(1, o.optInt("run_times", 1));
        return t;
    }
}
