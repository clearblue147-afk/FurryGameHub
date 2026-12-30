package com.clearblue.furrygamehub.data;

import com.clearblue.furrygamehub.core.Bg;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.view.View;

import org.json.JSONObject;

import java.util.List;

/**
 * 在线状态：每五分钟（北京时间 00:00、00:05 …… 整点格）往自己的主题上发一条心跳，
 * 同时把别人的心跳读一遍。五分钟内收到过就算在线（绿点），超过就是离线（灰点）。
 *
 * <p>心跳只在本进程活着的时候发——前台、后台都算；被清掉后台、进程没了就自然停，
 * 于是「当前是否有人打开软件」就是「最近五分钟有没有心跳」。</p>
 *
 * <p>载荷是 AES/GCM 加密后再 base64 的，前缀 o1:；公共通道上别人拿到的只是乱码，
 * 解不出 ID 和时间。</p>
 */
public final class Online {

    /** 一个人的在线心跳：fgh/on/v1/<ID>。 */
    public static final String TOPIC = "fgh/on/v1/";
    private static final String PREF = "fgh_online";
    private static final long GAP = 2L * 60 * 1000;
    /** 判定在线的时间窗：两分钟一轮，留一分钟余量，发和读不再错开一分钟。 */
    private static final long FRESH = GAP + 60 * 1000L;

    private static final Handler H = new Handler(Looper.getMainLooper());
    private static boolean started = false;
    private static boolean busy = false;
    /** 每次 pulse 递增；兜底闸只清「自己那一轮」的 busy，不误清后来新起的一轮。 */
    private static volatile int pulseSeq = 0;
    /** 上一次心跳真正走通的时间（发出去过或读到过别人的）。0 表示这台手机上从没通过。 */
    private static volatile long lastOk = 0L;

    private Online() {
    }

    /* ------------------------------------------------------------ 节奏 */

    /** 打开软件时调一次：立刻发一条，然后卡着每五分钟的整点格往下走。 */
    public static void start(final Context c) {
        if (started) return;
        started = true;
        H.postDelayed(new Runnable() {
            @Override public void run() {
                pulse(c);
            }
        }, 2500);
        schedule(c);
    }

    /** 软件在后台时把心跳放到十五分钟一格：前台五分钟要有反馈，后台没必要这么勤。 */
    private static boolean background = false;

    public static void setBackground(boolean bg) {
        background = bg;
    }

    private static long gapMs() {
        return background ? GAP * 3 : GAP;
    }

    private static void schedule(final Context c) {
        H.postDelayed(new Runnable() {
            @Override public void run() {
                if (!background) pulse(c);
                schedule(c);
            }
        }, bgSlotMs() + 200);
    }

    private static long bgSlotMs() {
        long now = System.currentTimeMillis();
        long gap = gapMs();
        long next = (now / gap + 1) * gap;
        return Math.max(1000L, next - now);
    }

    /* ------------------------------------------------------------ 收发 */

    /**
     * 上传自己的心跳、读回别人的心跳，两条线程同时跑。
     * 以前是先发再读串在一条线程里，发一轮要走完所有服务器，读完又一轮，
     * 结果「发」和「查」能差出去一分钟，就出现过两边看到的在线人数不一样。
     */
    public static void pulse(final Context c) {
        if (busy) return;
        busy = true;
        final int seq = ++pulseSeq;
        final Context app = c.getApplicationContext();
        /* 心跳是「长时间走完一串服务器」的后台漫步：占着 Bg 的 4 个工人之一会让点一下的
           点赞/留言排在它后面，所以这两条仍留在自己的短命线程里，不进池子。 */
        /* 这两条以前漏了 .start()：线程对象建出来就扔了，心跳一次都没真正发过，
           busy 也再没被放回去 —— 表现就是「在线」永远空、别人也看不到我在线。 */
        Thread up = new Thread(new Runnable() {
            @Override public void run() {
                try { upload(app); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Online"); }
            }
        }, "fgh-online-up");
        up.start();
        Thread down = new Thread(new Runnable() {
            @Override public void run() {
                try {
                    /* 稍等一下，让自己的心跳和别人的都落上去再读 */
                    Thread.sleep(1200L);
                    pull(app);
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Online"); } finally {
                    if (seq == pulseSeq) busy = false;
                }
            }
        }, "fgh-online-down");
        down.start();
        /* 兜底闸：万一这两条卡在握手上一去不回，也不能让 busy 永久为 true 把之后的心跳全挡掉 */
        H.postDelayed(new Runnable() {
            @Override public void run() {
                if (seq == pulseSeq) busy = false;
            }
        }, 60 * 1000L);
    }

    private static void upload(Context c) {
        /* 被管理层注销的 ID 不再上报心跳，不然还会在别人的在线名单里亮着 */
        try {
            if (Kill.flagged(c, ProfileStore.id(c))) return;
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Online"); }
        String id = ProfileStore.id(c);
        if (id.length() == 0) return;
        try {
            JSONObject o = new JSONObject();
            o.put("id", id);
            o.put("at", System.currentTimeMillis());
            o.put("v", 1);
            byte[] payload = ("o1:" + crypt(o.toString(), c, true)).getBytes("UTF-8");
            String topic = TOPIC + id;
            /* 每条服务器都要发：大家连的不是同一台，只发一台＝别人那边的「在线」永远看不到我 */
            int ok = 0;
            for (String hp : CloudCard.orderLive(c)) {
                String host = CloudCard.hostOf(hp);
                int port = CloudCard.portOf(hp);
                if (host.length() == 0) continue;
                Mq m = null;
                try {
                    m = Mq.openAuto(host, port, 5000);
                    m.publishRetained(topic, payload);
                    ok++;
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Online"); } finally {
                    if (m != null) m.close();
                }
            }
            if (ok > 0) {
                mark(c, id, System.currentTimeMillis());
                lastOk = System.currentTimeMillis();
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Online"); }
    }

    private static void pull(Context c) {
        /* 在线名单分散在每台服务器上：全部读回来按「谁的时间更新」合并，
           以前读一台拿到就 return，才会出现「我这边只看到我自己在线」。 */
        JSONObject table = new JSONObject();
        int servers = 0;
        for (String hp : CloudCard.orderLive(c)) {
            if (servers >= 8) break;
            String host = CloudCard.hostOf(hp);
            int port = CloudCard.portOf(hp);
            if (host.length() == 0) continue;
            Mq m = null;
            try {
                m = Mq.openAuto(host, port, 4500);
                servers++;
                List<byte[]> all = m.fetchAll(TOPIC + "+", 1200, 5000);
                if (all == null) continue;
                for (byte[] raw : all) {
                    JSONObject o = decode(c, raw);
                    if (o == null) continue;
                    String id = o.optString("id", "");
                    long at = o.optLong("at", 0L);
                    if (id.length() == 0 || at <= 0) continue;
                    if (at > table.optLong(id, 0L)) table.put(id, at);
                }
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Online"); } finally {
                if (m != null) m.close();
            }
        }
        if (servers > 0) lastOk = System.currentTimeMillis();
        if (table.length() > 0) merge(c, table);
    }

    private static JSONObject decode(Context c, byte[] raw) {
        try {
            String text = new String(raw, "UTF-8").trim();
            if (text.startsWith("o1:")) text = crypt(text.substring(3), c, false);
            if (text == null || text.length() == 0) return null;
            return new JSONObject(text);
        } catch (Throwable t) {
            return null;
        }
    }

    /**
     * 在线这条通道最近是不是真的通过（十分钟内发出去过或读到过）。
     * 云端一台都连不上时它就是 false —— 界面据此说明「在线」为什么是空的，而不是让人以为没人用。
     */
    public static boolean reachable() {
        return System.currentTimeMillis() - lastOk < 10 * 60 * 1000L;
    }

    /* ------------------------------------------------------------ 表 */

    public static void mark(Context c, String id, long at) {
        try {
            SharedPreferences sp = c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
            if (at > sp.getLong(id, 0L)) sp.edit().putLong(id, at).apply();
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Online"); }
    }

    private static void merge(Context c, JSONObject table) {
        try {
            SharedPreferences sp = c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
            SharedPreferences.Editor e = sp.edit();
            java.util.Iterator<String> it = table.keys();
            while (it.hasNext()) {
                String id = it.next();
                long at = table.optLong(id, 0L);
                if (at > sp.getLong(id, 0L)) e.putLong(id, at);
            }
            e.apply();
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Online"); }
    }

    /** 最后一次心跳的时间；没有就是 0。 */
    public static long lastSeen(Context c, String id) {
        if (id == null || id.length() == 0) return 0L;
        try {
            return c.getSharedPreferences(PREF, Context.MODE_PRIVATE).getLong(id, 0L);
        } catch (Throwable t) {
            return 0L;
        }
    }

    /** 本机心跳表的全部记录（ID → 最后时间），给管理层的在线明细用。 */
    public static java.util.LinkedHashMap<String, Long> table(Context c) {
        java.util.LinkedHashMap<String, Long> out = new java.util.LinkedHashMap<String, Long>();
        try {
            android.content.SharedPreferences sp = c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
            long now = System.currentTimeMillis();
            java.util.ArrayList<java.util.Map.Entry<String, ?>> list =
                    new java.util.ArrayList<java.util.Map.Entry<String, ?>>(sp.getAll().entrySet());
            /* 最近心跳排前面：表里人多了也不用自己找 */
            java.util.Collections.sort(list, new java.util.Comparator<java.util.Map.Entry<String, ?>>() {
                @Override public int compare(java.util.Map.Entry<String, ?> a, java.util.Map.Entry<String, ?> b) {
                    long x = a.getValue() instanceof Long ? (Long) a.getValue() : 0L;
                    long y = b.getValue() instanceof Long ? (Long) b.getValue() : 0L;
                    return x == y ? 0 : (x > y ? -1 : 1);
                }
            });
            for (java.util.Map.Entry<String, ?> e : list) {
                if (!(e.getValue() instanceof Long)) continue;
                long at = (Long) e.getValue();
                if (at <= 0) continue;
                out.put(e.getKey(), at);
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Online"); }
        return out;
    }

    /** 五分钟内有过心跳就算在线。 */
    public static boolean isOnline(Context c, String id) {
        long at = lastSeen(c, id);
        return at > 0 && System.currentTimeMillis() - at <= FRESH;
    }

    /** 现在有几个在线（本机表里的）。 */
    public static int count(Context c) {
        try {
            SharedPreferences sp = c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
            long now = System.currentTimeMillis();
            int n = 0;
            for (java.util.Map.Entry<String, ?> e : sp.getAll().entrySet()) {
                if (!(e.getValue() instanceof Long)) continue;
                long at = (Long) e.getValue();
                if (at > 0 && now - at <= FRESH) n++;
            }
            return n;
        } catch (Throwable t) {
            return 0;
        }
    }

    /** 绿点 / 灰点，8dp 的小圆。 */
    public static View dot(Context c, boolean online) {
        View v = new View(c);
        int dp = Math.max(2, (int) (c.getResources().getDisplayMetrics().density * 8));
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(online ? 0xFF2ECC71 : 0xFFB6BEC4);
        v.setBackground(g);
        v.setLayoutParams(new android.widget.LinearLayout.LayoutParams(dp, dp));
        return v;
    }

    /* ------------------------------------------------------------ 加密 */

    /** 固定口令派生的 AES/GCM：两边设备都算得出来，公共通道上看不懂。 */
    private static byte[] key() {
        byte[] seed = "FGH-online-2026-ClearBlue-heartbeat!".getBytes();
        byte[] k = new byte[32];
        for (int i = 0; i < k.length; i++) k[i] = seed[i % seed.length];
        return k;
    }

    private static String crypt(String text, Context c, boolean enc) {
        try {
            javax.crypto.Cipher cp = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");
            if (enc) {
                byte[] iv = new byte[12];
                new java.security.SecureRandom().nextBytes(iv);
                cp.init(javax.crypto.Cipher.ENCRYPT_MODE,
                        new javax.crypto.spec.SecretKeySpec(key(), "AES"),
                        new javax.crypto.spec.GCMParameterSpec(128, iv));
                byte[] ct = cp.doFinal(text.getBytes("UTF-8"));
                byte[] out = new byte[iv.length + ct.length];
                System.arraycopy(iv, 0, out, 0, iv.length);
                System.arraycopy(ct, 0, out, iv.length, ct.length);
                return Base64.encodeToString(out, Base64.NO_WRAP);
            }
            byte[] all = Base64.decode(text, Base64.NO_WRAP);
            if (all.length <= 12) return "";
            byte[] iv = new byte[12];
            System.arraycopy(all, 0, iv, 0, 12);
            byte[] ct = new byte[all.length - 12];
            System.arraycopy(all, 12, ct, 0, ct.length);
            cp.init(javax.crypto.Cipher.DECRYPT_MODE,
                    new javax.crypto.spec.SecretKeySpec(key(), "AES"),
                    new javax.crypto.spec.GCMParameterSpec(128, iv));
            return new String(cp.doFinal(ct), "UTF-8");
        } catch (Throwable t) {
            return "";
        }
    }
}
