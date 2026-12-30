package com.clearblue.furrygamehub.data;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.List;

/**
 * 管理层操作审计：发称号、撤称号、注销账号、彻底清账，每做一次都留一条。
 *
 * 以前这些动作点完就没了痕迹，事后只记得「我确实点过」，说不清是哪天、发给谁、当时写了什么。
 * 本机保留最近 300 条（带年月日时分），同时把最近 80 条发到云端保留主题，
 * 换手机或重装后还能在管理层里翻到；云端那份只是副本，本机这份才是完整的。
 */
public final class Audit {

    public static final String TOPIC = "fgh/audit/v1";

    private static final String PREF = "fgh_audit";
    private static final String KEY = "log";
    private static final int MAX_LOCAL = 500;
    private static final int MAX_CLOUD = 80;

    /** 动作代号：界面按这个翻成三语文案。 */
    public static final String GRANT = "grant";
    public static final String REVOKE = "revoke";
    public static final String KILL = "kill";
    public static final String PURGE = "purge";
    public static final String SELF_WIPE = "selfwipe";
    /** 用户侧操作（只记本机，不推云端，免得把管理层的审计刷满）。 */
    public static final String COL_PUB = "col.pub";
    public static final String COL_UNPUB = "col.unpub";
    public static final String MSG_SEND = "msg.send";
    public static final String MSG_DEL = "msg.del";

    private Audit() {
    }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    public static String name(Context c, String act) {
        if (GRANT.equals(act)) return com.clearblue.furrygamehub.L10n.tr(c, "发称号", "發稱號", "Grant title");
        if (REVOKE.equals(act)) return com.clearblue.furrygamehub.L10n.tr(c, "撤称号", "撤稱號", "Revoke title");
        if (KILL.equals(act)) return com.clearblue.furrygamehub.L10n.tr(c, "管理层注销", "管理層註銷", "Revoke account");
        if (PURGE.equals(act)) return com.clearblue.furrygamehub.L10n.tr(c, "彻底清账", "徹底清帳", "Purge cloud data");
        if (SELF_WIPE.equals(act)) return com.clearblue.furrygamehub.L10n.tr(c, "用户自注销", "使用者自註銷", "User deleted account");
        if (COL_PUB.equals(act)) return com.clearblue.furrygamehub.L10n.tr(c, "合集发布", "合集發布", "Collection published");
        if (COL_UNPUB.equals(act)) return com.clearblue.furrygamehub.L10n.tr(c, "合集撤回", "合集撤回", "Collection withdrawn");
        if (MSG_SEND.equals(act)) return com.clearblue.furrygamehub.L10n.tr(c, "发留言", "發留言", "Message sent");
        if (MSG_DEL.equals(act)) return com.clearblue.furrygamehub.L10n.tr(c, "删留言", "刪留言", "Message deleted");
        return act == null ? "" : act;
    }

    /** 只记本机、不推云端：用户自己的合集与留言动作，留在本机够查了。 */
    public static void noteLocal(Context c, String act, String detail) {
        if (c == null) return;
        try {
            JSONArray a = list(c);
            JSONObject o = new JSONObject();
            o.put("at", System.currentTimeMillis());
            o.put("act", act == null ? "" : act);
            o.put("id", com.clearblue.furrygamehub.data.ProfileStore.id(c));
            o.put("by", "local");
            o.put("d", detail == null ? "" : detail);
            a.put(o);
            while (a.length() > MAX_LOCAL) a.remove(0);
            sp(c).edit().putString(KEY, a.toString()).apply();
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Audit"); }
    }

    /** 记一条。detail 写人话，比如「称号=测试员 · 配色 #2A211C/#F0D08A」。 */
    public static void note(Context c, String act, String id, String detail) {
        if (c == null) return;
        try {
            JSONArray a = list(c);
            JSONObject o = new JSONObject();
            o.put("at", System.currentTimeMillis());
            o.put("act", act == null ? "" : act);
            o.put("id", id == null ? "" : id);
            o.put("by", Mgmt.maskedKey(c));
            o.put("d", detail == null ? "" : detail);
            a.put(o);
            while (a.length() > MAX_LOCAL) a.remove(0);
            sp(c).edit().putString(KEY, a.toString()).apply();
            publish(c, a);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Audit"); }
    }

    public static JSONArray list(Context c) {
        try {
            return new JSONArray(sp(c).getString(KEY, "[]"));
        } catch (Throwable t) {
            return new JSONArray();
        }
    }

    /** 最近 n 条，新的在前。 */
    public static JSONArray recent(Context c, int n) {
        JSONArray all = list(c);
        JSONArray out = new JSONArray();
        for (int i = all.length() - 1; i >= 0 && out.length() < n; i--) {
            JSONObject o = all.optJSONObject(i);
            if (o != null) out.put(o);
        }
        return out;
    }

    public static void clear(Context c) {
        sp(c).edit().remove(KEY).apply();
    }

    /** 导出为一行一条的 CSV，直接用 Excel 打开。 */
    public static String csv(Context c) {
        StringBuilder sb = new StringBuilder();
        sb.append("time,action,id,by,detail\n");
        JSONArray all = list(c);
        for (int i = 0; i < all.length(); i++) {
            JSONObject o = all.optJSONObject(i);
            if (o == null) continue;
            sb.append(esc(When.stampSec(o.optLong("at", 0)))).append(',')
                    .append(esc(name(c, o.optString("act", "")))).append(',')
                    .append(esc(o.optString("id", ""))).append(',')
                    .append(esc(o.optString("by", ""))).append(',')
                    .append(esc(o.optString("d", ""))).append('\n');
        }
        return sb.toString();
    }

    private static String esc(String s) {
        if (s == null) return "";
        String v = s.replace("\"", "\"\"");
        if (v.indexOf(',') >= 0 || v.indexOf('\n') >= 0 || v.indexOf('"') >= 0) {
            return "\"" + v + "\"";
        }
        return v;
    }

    /** 把最近 80 条发到云端保留主题：逐台 broker 都发，失败就算了，本机那份不受影响。 */
    private static void publish(final Context c, final JSONArray all) {
        final JSONArray tail = new JSONArray();
        int from = Math.max(0, all.length() - MAX_CLOUD);
        for (int i = from; i < all.length(); i++) {
            JSONObject o = all.optJSONObject(i);
            if (o != null) tail.put(o);
        }
        if (tail.length() == 0) return;
        new Thread(new Runnable() {
            @Override public void run() {
                JSONObject body = new JSONObject();
                byte[] payload = null;
                try {
                    body.put("at", System.currentTimeMillis());
                    body.put("items", tail);
                    payload = body.toString().getBytes("UTF-8");
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Audit"); }
                if (payload == null) return;
                List<String> servers = CloudCard.orderLive(c);
                for (String hp : servers) {
                    String host = CloudCard.hostOf(hp);
                    int port = CloudCard.portOf(hp);
                    if (host.length() == 0) continue;
                    Mq m = null;
                    try {
                        m = Mq.openAuto(host, port, 6000);
                        m.publishRetained(TOPIC, payload);
                    } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Audit"); } finally {
                        try { if (m != null) m.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Audit"); }
                    }
                }
            }
        }).start();
    }
}
