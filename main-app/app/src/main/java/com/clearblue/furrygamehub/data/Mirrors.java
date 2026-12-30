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

    /**
     * 载荷上限。以前卡在 200KB，报错上报（带设备信息与堆栈）、合集（带条目）经常整条超限，
     * 结果恰恰是「网络差的时候最需要的那份日志」永远传不上 Gitee。
     * 名片带图那类本来就走自己的 u/ 通道（OWN 列表），不受这里影响，所以上限放到 1.5MB。
     */
    private static final int MAX_BYTES = 1536 * 1024;

    /**
     * 读缓存只放小载荷。上限提到 1.5MB 之后，若还照着「400 条」缓存整份正文，
     * 极端情况能占到几百 MB 直接 OOM；超过这个字节数的只在本次调用里用，不进缓存。
     */
    private static final int MEMO_MAX_BYTES = 64 * 1024;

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
    /** 失败时那份内容的哈希：内容换了就不再按失败去重挡住 */
    private static final java.util.HashMap<String, Long> FAIL_HASH =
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
            /* 只有「同一条内容刚刚失败过」才压掉；内容变了说明是新状态，必须立刻再试一次 */
            Long fh = FAIL_HASH.get(topic);
            boolean sameContent = fh != null && fh.longValue() == h;
            if (f != null && sameContent && System.currentTimeMillis() - f < 2 * 60 * 1000L) return false;
        }
        String err = CloudCard.mirrorPut(c, path(topic), body);
        if (err != null) {
            synchronized (FAIL) {
                if (FAIL.size() > 400) { FAIL.clear(); FAIL_HASH.clear(); }
                FAIL.put(topic, System.currentTimeMillis());
                FAIL_HASH.put(topic, h);
            }
            com.clearblue.furrygamehub.core.AppLog.add("publish",
                    "Gitee 镜像 " + topic + " 没成：" + err);
            return false;
        }
        synchronized (WROTE) {
            if (WROTE.size() > 400) WROTE.clear();
            WROTE.put(topic, new Mark(h, System.currentTimeMillis()));
        }
        /* 刚写进去的这份就是最新值：读缓存立刻换成它，并把「查空 5 分钟」的记录清掉，
           否则「保存完马上回读」会读到旧内容甚至读到「没有」。 */
        if (body.length <= MEMO_MAX_BYTES) {
            synchronized (MEMO) {
                if (MEMO.size() > 400) { MEMO.clear(); MEMO_AT.clear(); }
                MEMO.put(topic, body.clone());
                MEMO_AT.put(topic, System.currentTimeMillis());
            }
        }
        synchronized (MISS) { MISS.remove(topic); }
        synchronized (FAIL) { FAIL.remove(topic); FAIL_HASH.remove(topic); }
        /* 报错主题顺手登记进 Gitee 索引：否则这些记录写进去了，页面上却列不出来 */
        if (topic.startsWith(CRASH_PREFIX)) touchCrashIndex(c, topic);
        else if (topic.startsWith(READ_PREFIX)) touchReadIndex(c, topic);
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
        if (value.length <= MEMO_MAX_BYTES) {
            synchronized (MEMO) {
                if (MEMO.size() > 400) { MEMO.clear(); MEMO_AT.clear(); }
                MEMO.put(topic, value);
                MEMO_AT.put(topic, now);
            }
        } else if (value.length == 0) {
            synchronized (MEMO) { MEMO.put(topic, value); MEMO_AT.put(topic, now); }
        }
        return value.clone();
    }

    /** 设置/调试用：这一层现在记住了多少条（不占太多内存，超了自动清）。 */
    public static int cacheSize() {
        synchronized (WROTE) {
            return WROTE.size();
        }
    }

    /** 崩溃/报错主题前缀：这类记录云端靠通配读，Gitee 读不了通配，所以要自己记一份索引。 */
    private static final String CRASH_PREFIX = "fgh/crash/v1/";
    private static final String CRASH_INDEX = "r/_crash_index.json";

    /** 同一进程里同时来两条报错，索引的读-改-写要排好队，否则后写的会把前一条挤掉。 */
    private static final Object CRASH_INDEX_LOCK = new Object();

    /** 把刚镜像成功的报错主题登记进 Gitee 索引（最多 60 条，新的排前面）。 */
    private static void touchCrashIndex(Context c, String topic) {
        try {
            java.util.ArrayList<String> topics = crashTopics(c);
            topics.remove(topic);
            topics.add(0, topic);
            while (topics.size() > 60) topics.remove(topics.size() - 1);
            org.json.JSONArray arr = new org.json.JSONArray();
            for (String t : topics) arr.put(t);
            org.json.JSONObject box = new org.json.JSONObject();
            box.put("t", arr);
            box.put("at", System.currentTimeMillis());
            synchronized (CRASH_INDEX_LOCK) {
                /* 用合并写入：另一台手机刚登记的主题会被并进来，不会被这次覆盖掉 */
                CloudCard.gtPutMerged(c, CRASH_INDEX, "t", "", box, "crash index");
            }
        } catch (Throwable t) {
            com.clearblue.furrygamehub.core.Err.silent(t, "Mirrors");
        }
    }

    /** 公告已读回执前缀：和报错一样，Gitee 读不了通配，只能自己记一份主题索引。 */
    private static final String READ_PREFIX = "fgh/annr/v1/";
    private static final String READ_INDEX = "r/_annr_index.json";
    private static final Object READ_INDEX_LOCK = new Object();

    /** 把刚镜像成功的已读回执登记进索引（最多 80 条，新的在前），台账要能列出来。 */
    private static void touchReadIndex(Context c, String topic) {
        try {
            java.util.ArrayList<String> topics = readTopics(c);
            topics.remove(topic);
            topics.add(0, topic);
            while (topics.size() > 80) topics.remove(topics.size() - 1);
            org.json.JSONArray arr = new org.json.JSONArray();
            for (String t : topics) arr.put(t);
            org.json.JSONObject box = new org.json.JSONObject();
            box.put("t", arr);
            box.put("at", System.currentTimeMillis());
            synchronized (READ_INDEX_LOCK) {
                CloudCard.gtPutMerged(c, READ_INDEX, "t", "", box, "read index");
            }
        } catch (Throwable t) {
            com.clearblue.furrygamehub.core.Err.silent(t, "Mirrors");
        }
    }

    /** 从 Gitee 索引里读出已镜像的已读回执主题（新的在前）。 */
    public static java.util.ArrayList<String> readTopics(Context c) {
        java.util.ArrayList<String> out = new java.util.ArrayList<String>();
        try {
            byte[] raw = CloudCard.mirrorRead(c, READ_INDEX);
            if (raw == null || raw.length == 0) return out;
            org.json.JSONObject box = new org.json.JSONObject(new String(raw, "UTF-8"));
            org.json.JSONArray arr = box.optJSONArray("t");
            if (arr == null) return out;
            for (int i = 0; i < arr.length(); i++) {
                String t = arr.optString(i, "");
                if (t.length() > 0 && !out.contains(t)) out.add(t);
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Mirrors"); }
        return out;
    }

    /** 从 Gitee 索引里读出已镜像的报错主题（新的在前）。 */
    public static java.util.ArrayList<String> crashTopics(Context c) {
        java.util.ArrayList<String> out = new java.util.ArrayList<String>();
        try {
            byte[] raw = CloudCard.mirrorRead(c, CRASH_INDEX);
            if (raw == null || raw.length == 0) return out;
            org.json.JSONObject box = new org.json.JSONObject(new String(raw, "UTF-8"));
            org.json.JSONArray arr = box.optJSONArray("t");
            if (arr == null) return out;
            for (int i = 0; i < arr.length(); i++) {
                String t = arr.optString(i, "");
                if (t.length() > 0 && !out.contains(t)) out.add(t);
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Mirrors"); }
        return out;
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
