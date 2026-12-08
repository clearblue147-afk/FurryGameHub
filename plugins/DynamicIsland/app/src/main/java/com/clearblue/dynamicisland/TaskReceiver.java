package com.clearblue.dynamicisland;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import org.json.JSONArray;
import org.json.JSONObject;

/** 固定布局页面入口：外部应用只填字段，页面由岛渲染。 */
public class TaskReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        if (i == null) return;
        String token = i.getStringExtra("token");
        JSONObject grant = AuthStore.grantFor(c, token);
        if (grant == null) return;
        String page = i.getStringExtra("page");
        if (page == null) page = "task";
        if (!AuthStore.canUse(c, token, page)) return;
        if (!AuthStore.rateOk(c, token)) return;

        JSONObject out = new JSONObject();
        try {
            String raw = i.getStringExtra("page_data");
            JSONObject data;
            JSONArray items;
            if (raw != null && raw.length() > 0) {
                data = new JSONObject(raw);
                items = data.optJSONArray("items");
            } else {
                // 兼容翻译插件旧格式：tasks 数组
                data = new JSONObject();
                String tasks = i.getStringExtra("tasks");
                items = tasks == null ? new JSONArray() : new JSONArray(tasks);
                data.put("title", "任务");
            }
            if (items == null) items = new JSONArray();
            if (items.length() == 0 && data.optInt("pct", -1) < 0
                    && data.optString("body", "").length() == 0) {
                IslandPageStore.clear(c, grant.optString("pkg"));
                startService(c);
                return;
            }
            out.put("page", page);
            out.put("pkg", grant.optString("pkg"));
            out.put("app", AuthStore.label(c, grant.optString("pkg")));
            out.put("title", data.optString("title", pageName(page)));
            out.put("body", data.optString("body", ""));
            out.put("pct", data.optInt("pct", -1));
            out.put("eta", data.optLong("eta", -1));
            out.put("items", items);
            out.put("updated", System.currentTimeMillis());
            JSONObject old = IslandPageStore.get(c);
            if (old != null && IslandPageStore.priority(old.optString("page"))
                    > IslandPageStore.priority(page)
                    && old.optLong("updated", 0) + 8000 > System.currentTimeMillis()) {
                return;
            }
            IslandPageStore.set(c, out);
            AuthStore.audit(c, token, page, out.optString("title"));
            startService(c);
        } catch (Throwable ignored) {
        }
    }

    private String pageName(String page) {
        if ("task".equals(page)) return "任务";
        if ("queue".equals(page)) return "队列";
        if ("progress".equals(page)) return "进度";
        if ("notice".equals(page)) return "通知";
        if ("system".equals(page)) return "系统";
        if ("record".equals(page)) return "录音";
        if ("nav".equals(page)) return "导航";
        if ("clipboard".equals(page)) return "剪贴板";
        if ("media".equals(page)) return "媒体";
        return page;
    }

    private void startService(Context c) {
        try {
            Intent svc = new Intent(c, IslandService.class);
            svc.setAction(IslandService.ACTION_TASK);
            c.startService(svc);
        } catch (Throwable ignored) {
        }
    }
}
