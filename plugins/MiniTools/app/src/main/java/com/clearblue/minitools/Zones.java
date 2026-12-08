package com.clearblue.minitools;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.TimeZone;

/**
 * 世界时区：把系统里所有 IANA 区域时区各做成一个工具，每个时区一个独立工具，
 * 给出当地时间、日期和与本机的时差。时区表来自系统，不联网。
 */
final class Zones {

    private Zones() {}

    static void addAll() {
        String[] ids = TimeZone.getAvailableIDs();
        List<String> keep = new ArrayList<String>();
        for (String id : ids) {
            if (id.indexOf('/') < 0) continue;          // 跳过 CET、EST 这类缩写别名
            if (id.startsWith("SystemV/")) continue;    // 历史遗留，无现实意义
            if (id.startsWith("Etc/")) continue;        // UTC 正负偏移已由时差工具覆盖
            keep.add(id);
        }
        Collections.sort(keep);
        for (String zone : keep) {
            final String zoneId = zone;
            String city = zone.substring(zone.lastIndexOf('/') + 1).replace('_', ' ');
            String area = zone.substring(0, zone.indexOf('/')).replace('_', ' ');
            Tools.add(new Tool("tz." + key(zone), "zone",
                    city + " 现在几点", city + " 現在幾點", "Time in " + city,
                    area + " · " + zone + "：当地时间、日期、星期和与你手机的时差。",
                    area + " · " + zone + "：當地時間、日期、星期和與你手機的時差。",
                    area + " · " + zone + ": local time, date, weekday and the offset from your phone.",
                    new Tool.In[]{new Tool.In("留空即可", "留空即可", "Leave empty",
                            "这个工具不需要输入", "這個工具不需要輸入", "No input needed", false)},
                    (c, in) -> {
                        TimeZone tz = TimeZone.getTimeZone(zoneId);
                        Calendar now = Calendar.getInstance(tz);
                        Calendar here = Calendar.getInstance();
                        int diff = (tz.getOffset(now.getTimeInMillis())
                                - TimeZone.getDefault().getOffset(here.getTimeInMillis())) / 60000;
                        StringBuilder sb = new StringBuilder();
                        sb.append(L.t(c, "当地时间：", "當地時間：", "Local time: "))
                                .append(Kit.date(now.getTimeInMillis(), "HH:mm"))
                                .append('\n');
                        sb.append(L.t(c, "日期：", "日期：", "Date: "))
                                .append(Kit.date(now.getTimeInMillis(), "yyyy-MM-dd"))
                                .append('\n');
                        sb.append(Kit.date(now.getTimeInMillis(), "EEE"));
                        sb.append('\n');
                        String sign = diff > 0 ? "+" : diff < 0 ? "−" : "±";
                        int abs = Math.abs(diff);
                        sb.append(L.t(c, "比本机", "比本機", "Vs your phone: "))
                                .append(sign)
                                .append(abs / 60).append(L.t(c, " 小时 ", " 小時 ", "h "))
                                .append(abs % 60).append(L.t(c, " 分", " 分", "m"));
                        sb.append("\n").append(zoneId);
                        return sb.toString();
                    }, false));
        }
    }

    private static String key(String zone) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < zone.length(); i++) {
            char ch = zone.charAt(i);
            sb.append(Character.isLetterOrDigit(ch) ? Character.toLowerCase(ch) : '_');
        }
        return sb.toString();
    }

    /** 给自检用：不依赖界面也能列出时区数量。 */
    static int count() {
        int n = 0;
        for (String id : Arrays.asList(TimeZone.getAvailableIDs())) {
            if (id.indexOf('/') < 0 || id.startsWith("SystemV/") || id.startsWith("Etc/")) continue;
            n++;
        }
        return n;
    }
}
