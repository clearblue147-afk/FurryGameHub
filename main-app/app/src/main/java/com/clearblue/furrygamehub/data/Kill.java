package com.clearblue.furrygamehub.data;

import android.content.Context;

import com.clearblue.furrygamehub.L10n;

import org.json.JSONObject;

import java.util.List;

/**
 * 管理层注销账号。
 *
 * 只在云端留一条「已注销」的保留消息（fgh/kill/v1/&lt;ID&gt;），带签名，防止有人随便发一条把别人顶掉。
 * 账号本机数据不动：注销是"这个 ID 不能再用了"，不是"帮你把设备上的东西删了"。
 * 对方设备下次启动/下次上传时读到这条消息，就提示「你的账号已注销，请重新注册登录」。
 */
public final class Kill {

    private Kill() {}

    public static String topic(String id) {
        return "fgh/kill/v1/" + id;
    }

    /** 本机（或任意设备）读某个 ID 的注销标记；没被注销返回 null。 */
    public static JSONObject read(Context c, String id) {
        if (id == null || id.length() == 0) return null;
        /* 多台 broker 各存一份保留消息：只读第一台有内容就返回，别的机器连的另一台
           上那条注销标记就永远读不到 —— 表现就是「管理层点了注销，跟没注销一样」。全读。 */
        final String topic = topic(id);
        java.util.ArrayList<String> hosts = new java.util.ArrayList<String>();
        java.util.ArrayList<Integer> ports = new java.util.ArrayList<Integer>();
        for (String hp : CloudCard.orderLive(c)) {
            if (hosts.size() >= 8) break;
            String host = CloudCard.hostOf(hp);
            if (host.length() == 0) continue;
            hosts.add(host);
            ports.add(CloudCard.portOf(hp));
        }
        final JSONObject[] best = new JSONObject[1];
        final Object lock = new Object();
        java.util.ArrayList<Thread> ts = new java.util.ArrayList<Thread>();
        for (int i = 0; i < hosts.size(); i++) {
            final String host = hosts.get(i);
            final int port = ports.get(i);
            Thread t = new Thread(new Runnable() {
                @Override public void run() {
                    Mq m = null;
                    try {
                        m = Mq.openAuto(host, port, 3000);
                        byte[] raw = m.fetchBrokerOnly(topic, 2000);
                        if (raw == null || raw.length == 0) return;
                        String text = new String(raw, "UTF-8").trim();
                        if (text.length() == 0 || "null".equals(text)) return;
                        JSONObject o = new JSONObject(text);
                        if (!id.equals(o.optString("id", ""))) return;
                        long at = o.optLong("at", 0L);
                        String sig = o.optString("sg", "");
                        if (sig.length() > 0 && !Sig.ok(sigText(id, at), sig)) return;
                        if (at <= 0L) return;
                        synchronized (lock) {
                            if (best[0] == null || at > best[0].optLong("at", 0L)) best[0] = o;
                        }
                    } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Kill"); } finally {
                        if (m != null) m.close();
                    }
                }
            });
            t.start();
            ts.add(t);
        }
        long deadline = System.currentTimeMillis() + 6500L;
        for (Thread t : ts) {
            try {
                long left = deadline - System.currentTimeMillis();
                if (left > 0) t.join(left);
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Kill"); }
        }
        /* 云端那批读不到，再补读 Gitee 镜像：注销标记留在这里，一样作数 */
        org.json.JSONObject mir = com.clearblue.furrygamehub.data.Mirrors.json(c, topic);
        if (mir != null) {
            String sg = mir.optString("sg", "");
            String sid = mir.optString("id", "");
            long at = mir.optLong("at", 0L);
            boolean ok = (sid.length() == 0 || id.equals(sid)) && at > 0L
                    && (sg.length() == 0 || Sig.ok(sigText(id, at), sg));
            if (ok && (best[0] == null || at >= best[0].optLong("at", 0L))) best[0] = mir;
        }
        if (best[0] == null) return null;
        flag(c, id, true);
        return best[0];
    }


    /** 本机记一笔「这个 ID 已注销」：上传前只看这个标记，不必每次都连云端。 */
    public static void flag(Context c, String id, boolean on) {
        c.getSharedPreferences("fgh_profile", Context.MODE_PRIVATE)
                .edit().putBoolean("killed|" + id, on).apply();
    }

    public static boolean flagged(Context c, String id) {
        if (id == null || id.length() == 0) return false;
        return c.getSharedPreferences("fgh_profile", Context.MODE_PRIVATE)
                .getBoolean("killed|" + id, false);
    }

    private static String sigText(String id, long at) {
        return "kill|" + id + "|" + at;
    }

    /** 管理层点确认后调用：往云端所有候选服务器发保留消息，至少一条成功就算成功。 */
    public static String publish(Context c, String id) {
        if (id == null || id.length() == 0) return "ID 为空";
        long at = System.currentTimeMillis();
        JSONObject body = new JSONObject();
        try {
            body.put("id", id);
            body.put("at", at);
            body.put("by", "mgmt");
            body.put("sg", Sig.sign(sigText(id, at)));
        } catch (Throwable t) {
            return "打包失败";
        }
        byte[] payload;
        try {
            payload = body.toString().getBytes("UTF-8");
        } catch (Throwable t) {
            return "打包失败";
        }
        int ok = 0;
        String last = "";
        List<String> servers = CloudCard.orderLive(c);
        for (String hp : servers) {
            String host = CloudCard.hostOf(hp);
            int port = CloudCard.portOf(hp);
            if (host.length() == 0) continue;
            Mq m = null;
            try {
                m = Mq.openAuto(host, port, 6000);
                m.publishRetained(topic(id), payload);
                ok++;
            } catch (Throwable t) {
                last = t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
            } finally {
                if (m != null) m.close();
            }
        }
        return ok > 0 ? null : (last.length() == 0 ? "没有配置云端服务器" : last);
    }

    /** 界面提示文案统一在这里，三语只写一遍。 */
    public static String killedText(Context c) {
        return L10n.tr(c, "你的账号已注销，请重新注册登录", "你的帳號已註銷，請重新註冊登入",
                "This account has been revoked. Please register again and log in.");
    }
}
