package com.clearblue.furrygamehub.data;

import android.content.Context;

/**
 * 上传通道的「Gitee 优先 → 云端 → GitHub」统一入口。
 *
 * 以前每个模块（报错上报、公告、管理层各类操作、留言、合集、统计、等级……）
 * 都自己写一段「逐台 broker 发保留消息」，Gitee 只有名片/称号/统计/开关那几处单独接。
 * 这一层挂在 {@link Mq#publishRetained} 与 {@link Mq#fetchRetained} 上，
 * 所以所有上传口自动变成同一优先级，不用挨个改业务代码：
 *
 * 1）先按主题写一份镜像到 Gitee 的 `r/` 目录（路径见 {@link #path(String)}）；
 * 2）照旧发云端 broker；
 * 3）填了 GitHub token 就再镜像一份到 GitHub（后台线程，失败只记日志）。
 *
 * 目录约定：镜像统一在 `r/` 下，不动现有的 `u/`（名片）、`t/`（称号）、`s/`（统计）、
 * `wm.json`（开关）、`v/`（版本）——那些各有自己的写法和读取路径，绝不混进这一层。
 * 空载荷（清主题）记成墓碑 {"d":1}，读的时候还原成「已清空」，语义和保留消息一致。
 */
public final class Mirrors {

    /** 镜像根目录：单独一块，和业务数据分开，避免把已有数据搅乱。 */
    private static final String ROOT = "r/";

    /** 这些主题本来就有自己的 Gitee 读写路径，不再重复镜像。 */
    private static final String[] OWN = {
            "fgh/card/v1/", "fgh/idx/v1/", "fgh/st/v1/", "fgh/ti/v1/", "fgh/wm/v1",
            /* 在线心跳每次内容都带新时间戳，镜像只会把仓库刷成一片提交，跳过 */
            "fgh/on/v1/", "fgh/rel/v1"
    };

    /** 太大的载荷（名片带图）镜像成本高，交给各自通道。 */
    private static final int MAX_BYTES = 200 * 1024;

    /** 同主题同内容 90 秒内不重复写：业务代码常常逐台 broker 循环，会调很多次。 */
    private static final long DEDUPE_MS = 90 * 1000L;

    private static final class Mark {
        final long hash;
        final long at;

        Mark(long hash, long at) {
            this.hash = hash;
            this.at = at;
        }
    }

    private static final java.util.HashMap<String, Mark> WROTE =
            new java.util.HashMap<String, Mark>();
    private static final java.util.HashMap<String, byte[]> MEMO =
            new java.util.HashMap<String, byte[]>();
    private static final java.util.HashMap<String, Long> MEMO_AT =
            new java.util.HashMap<String, Long>();
    private static final java.util.HashMap<String, Long> MISS =
            new java.util.HashMap<String, Long>();
    /** 写失败的主题也记一笔：逐台 broker 循环时别再对着同一个写不通的主题连打 8 次。 */
    private static final java.util.HashMap<String, Long> FAIL =
            new java.util.HashMap<String, Long>();

    private Mirrors() {}

    /**
     * 主线程上一次 Gitee 写入可能卡十几秒（连接 + 上传），那会直接触发「应用无响应」。
     * 这些上传口正常都在后台线程，万一有谁在主线程发，就只做后台镜像，不当成同步结果。
     */
    public static boolean onMainThread() {
        try {
            return android.os.Looper.myLooper() == android.os.Looper.getMainLooper();
        } catch (Throwable t) {
            return false;
        }
    }

    /** 这个主题本来就有自己的 Gitee 通道吗（名片、称号、统计、开关）。 */
    public static boolean ownChannel(String topic) {
        if (topic == null) return true;
        for (int i = 0; i < OWN.length; i++) {
            if (topic.startsWith(OWN[i])) return true;
        }
        return false;
    }

    /** 主题 → Gitee 路径：`fgh/col/v1/abc` → `r/fgh_col_v1_abc.json`。 */
    public static String path(String topic) {
        String clean = topic == null ? "" : topic.trim();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < clean.length(); i++) {
            char ch = clean.charAt(i);
            boolean safe = (ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z')
                    || (ch >= '0' && ch <= '9') || ch == '-' || ch == '_' || ch == '.';
            sb.append(safe ? ch : '_');
        }
        String name = sb.toString();
        if (name.length() > 96) {
            /* 太长就留尾巴：主题末尾一般是 ID，区分度都在那儿 */
            name = name.substring(name.length() - 88) + "_" + Integer.toHexString(clean.hashCode());
        }
        if (name.length() == 0) name = "empty";
        return ROOT + name + ".json";
    }

    private static long hash(byte[] b) {
        long h = 1125899906842597L;
        if (b != null) {
            for (int i = 0; i < b.length; i++) h = 31 * h + (b[i] & 0xff);
        }
        return h;
    }

    /**
     * 发之前先落 Gitee。返回 true 表示「Gitee 上已经有了这份内容」，
     * 这样即使云端 broker 全不通，调用方也能当成功处理。
     */
    public static boolean put(Context c, String topic, byte[] payload) {
        if (c == null || topic == null || topic.length() == 0) return false;
        if (ownChannel(topic)) return false;
        if (payload != null && payload.length > MAX_BYTES) return false;
        byte[] body = payload;
        if (body == null || body.length == 0) {
            body = ("{\"d\":1,\"at\":" + System.currentTimeMillis() + "}").getBytes();
        }
        long h = hash(body);
        synchronized (WROTE) {
            Mark m = WROTE.get(topic);
            if (m != null && m.hash == h && System.currentTimeMillis() - m.at < DEDUPE_MS) {
                return true;   /* 刚写过同一份，别再花一次往返 */
            }
        }
        synchronized (FAIL) {
            Long f = FAIL.get(topic);
            if (f != null && System.currentTimeMillis() - f < 2 * 60 * 1000L) return false;
        }
        String err = CloudCard.mirrorPut(c, path(topic), body);
        if (err != null) {
            synchronized (FAIL) {
                if (FAIL.size() > 400) FAIL.clear();
                FAIL.put(topic, System.currentTimeMillis());
            }
            com.clearblue.furrygamehub.core.AppLog.add("publish",
                    "Gitee 镜像 " + topic + " 没成：" + err);
            return false;
        }
        synchronized (WROTE) {
            if (WROTE.size() > 400) WROTE.clear();
            WROTE.put(topic, new Mark(h, System.currentTimeMillis()));
        }
        /* 第三路：GitHub 只做附带镜像，失败不影响任何结论 */
        try { CloudCard.mirrorGithub(c, path(topic), body); } catch (Throwable ignored) {
            com.clearblue.furrygamehub.core.Err.silent(ignored, "Mirrors");
        }
        return true;
    }

    /**
     * 云端读不到时的兜底读。返回 null = 没有（或没开通），空数组 = 这条已被清空。
     * 有内容缓存 60 秒，查空缓存 5 分钟，避免业务代码逐台 broker 循环时反复打 Gitee。
     */
    public static byte[] get(Context c, String topic) {
        if (c == null || topic == null || topic.length() == 0) return null;
        if (ownChannel(topic)) return null;
        long now = System.currentTimeMillis();
        synchronized (MEMO) {
            Long at = MEMO_AT.get(topic);
            if (at != null && now - at < 60 * 1000L) {
                byte[] v = MEMO.get(topic);
                return v == null ? null : v.clone();
            }
        }
        synchronized (MISS) {
            Long at = MISS.get(topic);
            if (at != null && now - at < 5 * 60 * 1000L) return null;
        }
        byte[] raw = CloudCard.mirrorRead(c, path(topic));
        if (raw == null || raw.length == 0) {
            synchronized (MISS) {
                if (MISS.size() > 400) MISS.clear();
                MISS.put(topic, now);
            }
            return null;
        }
        byte[] value = raw;
        try {
            String text = new String(raw, "UTF-8").trim();
            if (text.startsWith("{\"d\":1")) value = new byte[0];   /* 墓碑：这条已经被清掉 */
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Mirrors"); }
        synchronized (MEMO) {
            if (MEMO.size() > 400) { MEMO.clear(); MEMO_AT.clear(); }
            MEMO.put(topic, value);
            MEMO_AT.put(topic, now);
        }
        return value.clone();
    }

    /** 设置/调试用：这一层现在记住了多少条（不占太多内存，超了自动清）。 */
    public static int cacheSize() {
        synchronized (WROTE) {
            return WROTE.size();
        }
    }

    /** 本机刚才是不是真的把这条写进过 Gitee（用来给「已写入哪里」一个实在的说法）。 */
    public static boolean has(Context c, String topic) {
        if (topic == null) return false;
        synchronized (WROTE) { return WROTE.containsKey(topic); }
    }

    /**
     * 读一份镜像并解析成 JSON（没有或不是 JSON 就返回 null）。
     * 管理层各面板「多台 broker 并行读 + 最后补一份镜像」时统一走这里。
     */
    public static org.json.JSONObject json(Context c, String topic) {
        try {
            byte[] raw = get(c, topic);
            if (raw == null || raw.length == 0) return null;
            String text = new String(raw, "UTF-8").trim();
            if (text.length() == 0 || text.charAt(0) != '{') return null;
            return new org.json.JSONObject(text);
        } catch (Throwable t) {
            return null;
        }
    }
}
