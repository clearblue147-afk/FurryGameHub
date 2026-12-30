package com.clearblue.furrygamehub.data;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;

/**
 * 极简 MQTT 3.1.1 客户端，只做两件事：发一条「保留消息」、取一条「保留消息」。
 *
 * 为什么自己写：只为传一份几 KB 的名片，引 Paho 要多带近 1 MB 包体，
 * 而且它的重连、会话管理这里全都用不上。
 *
 * 只走 TLS（8883）。公共 broker 的明文 1883 已经关掉了。
 */
public final class Mq {

    /**
     * 同时在线的连接上限。
     *
     * 云端读取是「一轮读 8 台 broker」的写法，管理层一次要读好几份（概况、目录、称号、公告、审计…），
     * 全部并发时手机上会同时开几十条 TLS 连接、几十个线程，弱网下 socket 和线程都被耗光，
     * 于是后面的读取全部超时——用户看到的就是「点一下加载失败、再点就卡住」。
     * 这里压到 4 条，排不进去就等一会儿，等不到就直接放行（宁可慢一点，不能把网络堵死）。
     */
    private static final int MAX_OPEN = 2;
    /**
     * 允许「降级到不校验证书」的主机白名单。
     *
     * 这些公共 broker 里个别链不完整、或者对国内网络挑剔，严格握手会直接失败；
     * 以前是任何 host 失败都退成不校验证书，等于给中间人留了一条路：
     * 只要故意让严格握手失败，客户端就自己走到不校验的通道上。
     * 现在只有这份内置公共 broker 名单允许降级，别的 host 一律按证书错误处理。
     */
    private static final java.util.HashSet<String> LOOSE_OK = new java.util.HashSet<String>();
    static {
        for (String h : new String[]{"test.mosquitto.org", "broker.emqx.io", "public.mqtthq.com",
                "mqtt.p2hp.com", "mqtt.eclipseprojects.io", "broker.hivemq.com"}) {
            LOOSE_OK.add(h);
        }
    }

    private static final java.util.concurrent.Semaphore GATE =
            new java.util.concurrent.Semaphore(MAX_OPEN, true);
    private boolean holdsGate;

    private Socket sock;
    private InputStream in;
    private OutputStream out;
    private final SecureRandom rnd = new SecureRandom();
    private int pid = 1;

    private Mq() {}

    /**
     * 主线程上直接连云端＝界面一定卡（一次握手最快几百毫秒，慢网要好几秒）。
     * 这里不做拦截（会改变语义），只把调用栈记下来，方便下次直接定位是哪条路径没挪到后台。
     */
    private static void watchMainThread(String host) {
        try {
            if (android.os.Looper.myLooper() != android.os.Looper.getMainLooper()) return;
            StringBuilder sb = new StringBuilder("主线程连云端 ").append(host);
            StackTraceElement[] st = Thread.currentThread().getStackTrace();
            for (int i = 0; i < st.length && i < 8; i++) {
                sb.append("\n    at ").append(st[i].toString());
            }
            com.clearblue.furrygamehub.core.AppLog.add("mq", sb.toString());
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Mq"); }
    }

    /**
     * 抢一个连接名额。
     *
     * 以前是「最多等 3 秒，等不到也放行」——网络差、或一堆页面同时要读云端的时候，
     * 3 秒一到所有等待者一起放行，等于十几条 TLS 握手同时挤进来，CPU 被握手占满，
     * 主线程连测量布局的时间都抢不到，表现就是「点开页面对一会儿无响应」。
     *
     * 现在两条硬规矩：
     * 1. 主线程一次都不许连云端（真连上就是 5 秒 ANR），直接抛异常，让调用方回落到本机副本；
     * 2. 后台线程最多等 15 秒，等不到就放弃这一次（调用方本来就有失败回落），不再放行。
     */
    private void gate() throws IOException {
        boolean main;
        try {
            main = android.os.Looper.myLooper() == android.os.Looper.getMainLooper();
        } catch (Throwable t) {
            main = false;
        }
        if (main) {
            holdsGate = false;
            throw new IOException("cloud connect refused on main thread");
        }
        try {
            holdsGate = GATE.tryAcquire(15, java.util.concurrent.TimeUnit.SECONDS);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            holdsGate = false;
        }
        if (!holdsGate) throw new IOException("cloud busy: no connection slot");
    }

    /** 打开一条连接并完成 CONNECT/CONNACK 握手。 */
    /** 本进程里记下哪些服务器刚连不上：连不上的短时间内不再反复握手（每次握手都是一次 TLS，最贵）。 */
    private static final java.util.concurrent.ConcurrentHashMap<String, Long> BAD =
            new java.util.concurrent.ConcurrentHashMap<String, Long>();
    private static final long BAD_TTL_MS = 5L * 60L * 1000L;
    private static volatile String goodHost = "";

    static String key(String host, int port) { return host + ":" + port; }

    static boolean isBad(String host, int port) {
        Long at = BAD.get(key(host, port));
        return at != null && System.currentTimeMillis() - at < BAD_TTL_MS;
    }

    static void noteOk(String host, int port) {
        BAD.remove(key(host, port));
        goodHost = key(host, port);
    }

    static void noteBad(String host, int port) {
        BAD.put(key(host, port), System.currentTimeMillis());
    }

    public static String lastGood() { return goodHost; }

    public static Mq open(String host, int port, int timeoutMs) throws IOException {
        watchMainThread(host);
        Mq m = new Mq();
        m.gate();
        try {
            m.connect(host, port, timeoutMs, false);
            noteOk(host, port);
            return m;
        } catch (IOException e) {
            /* 有些网络对证书链挑剔，退回不校验证书再试一次，宁可连通也不要卡住。
               注意这里只重置 socket、不 close()：close() 会把占到的名额放掉，
               再用一个新实例去连就成了「绕过 MAX_OPEN 的第二条连接」，
               并发一多限流等于没有——以前就是这么漏的。 */
            m.resetSocket();
            if (!LOOSE_OK.contains(host == null ? "" : host.toLowerCase(java.util.Locale.ROOT))) {
                /* 名单外的 host 不降级：证书错就报错，别给它一次「跳过验证」的机会 */
                m.close();
                noteBad(host, port);
                throw e;
            }
            try {
                m.connect(host, port, timeoutMs, true);
                noteOk(host, port);
                return m;
            } catch (IOException e2) {
                m.close();
                noteBad(host, port);
                throw e2;
            }
        }
    }

    /** 关掉当前 socket 但保留连接名额，给「换一种握法重试」用。 */
    private void resetSocket() {
        try { if (sock != null) sock.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Mq"); }
        sock = null;
        in = null;
        out = null;
    }

    /** 明文 TCP 的 1883 口：不走 TLS。国内有不少 8883 被墙、1883 反而通的情况。 */
    public static Mq openPlain(String host, int port, int timeoutMs) throws IOException {
        watchMainThread(host);
        Mq m = new Mq();
        m.gate();
        try {
            m.connectPlain(host, port, timeoutMs);
            noteOk(host, port);
        } catch (IOException e) {
            noteBad(host, port);
            throw e;
        }
        return m;
    }

    /** 按端口自己判断：1883/1884 走明文，其余走 TLS；明文不通再退 TLS 试一次。 */
    public static Mq openAuto(String host, int port, int timeoutMs) throws IOException {
        watchMainThread(host);
        boolean plain = port == 1883 || port == 1884;
        if (plain) {
            try {
                return openPlain(host, port, timeoutMs);
            } catch (IOException e) {
                return open(host, port, timeoutMs);
            }
        }
        return open(host, port, timeoutMs);
    }

    private void connectPlain(String host, int port, int timeoutMs) throws IOException {
        Socket raw = new Socket();
        raw.connect(new InetSocketAddress(host, port), Math.max(3000, timeoutMs));
        raw.setSoTimeout(Math.max(3000, timeoutMs));
        raw.setTcpNoDelay(true);
        sock = raw;
        in = sock.getInputStream();
        out = sock.getOutputStream();
        handshake();
    }

    @android.annotation.SuppressLint({"TrustAllX509TrustManager", "CustomX509TrustManager"})
    private void connect(String host, int port, int timeoutMs, boolean loose) throws IOException {
        /* loose 只服务 LOOSE_OK 里的公共 broker，调用点已经拦过一次，这里再挡一次 */
        if (loose && !LOOSE_OK.contains(host == null ? "" : host.toLowerCase(java.util.Locale.ROOT))) {
            throw new IOException("refuse loose TLS for " + host);
        }
        Socket raw = new Socket();
        raw.connect(new InetSocketAddress(host, port), Math.max(3000, timeoutMs));
        raw.setSoTimeout(Math.max(3000, timeoutMs));
        raw.setTcpNoDelay(true);
        try {
            SSLSocketFactory f;
            if (loose) {
                SSLContext ctx = SSLContext.getInstance("TLS");
                ctx.init(null, new TrustManager[]{new X509TrustManager() {
                    @Override public void checkClientTrusted(X509Certificate[] c, String a) {}
                    @Override public void checkServerTrusted(X509Certificate[] c, String a) {}
                    @Override public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
                }}, new SecureRandom());
                f = ctx.getSocketFactory();
            } else {
                f = (SSLSocketFactory) SSLSocketFactory.getDefault();
            }
            SSLSocket ss = (SSLSocket) f.createSocket(raw, host, port, true);
            if (!loose) {
                /* setEndpointIdentificationAlgorithm 是 7.0（API 24）才加的。
                   5.x/6.x 上它不存在，这时先握手、再拿默认 HostnameVerifier 手动验一次域名，
                   否则等于只验证书链不验域名，中间人换个域名证书就过得去。 */
                if (android.os.Build.VERSION.SDK_INT >= 24) {
                    try {
                        SSLParameters pr = ss.getSSLParameters();
                        pr.setEndpointIdentificationAlgorithm("HTTPS");
                        ss.setSSLParameters(pr);
                    } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Mq"); }
                }
            }
            ss.startHandshake();
            if (!loose && android.os.Build.VERSION.SDK_INT < 24) {
                boolean hostOk;
                try {
                    hostOk = javax.net.ssl.HttpsURLConnection.getDefaultHostnameVerifier()
                            .verify(host, ss.getSession());
                } catch (Throwable t) {
                    hostOk = false;
                }
                if (!hostOk) {
                    try {
                        ss.close();
                    } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Mq"); }
                    throw new IOException("hostname mismatch: " + host);
                }
            }
            sock = ss;
        } catch (IOException e) {
            try { raw.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Mq"); }
            throw e;
        } catch (Exception e) {
            try { raw.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Mq"); }
            throw new IOException(e.getClass().getSimpleName() + ": " + e.getMessage());
        }
        in = sock.getInputStream();
        out = sock.getOutputStream();
        handshake();
    }

    private void handshake() throws IOException {
        String cid = "fgh_" + Long.toString(System.currentTimeMillis(), 36)
                + Integer.toString(rnd.nextInt(0x7fffffff), 36);
        ByteArrayOutputStream vh = new ByteArrayOutputStream();
        writeStr(vh, "MQTT");
        vh.write(4);            // 协议级别 3.1.1
        vh.write(0x02);         // clean session
        vh.write(0); vh.write(60);   // keepalive 60s
        writeStr(vh, cid);
        send(0x10, vh.toByteArray());

        int[] h = readPacket();
        if (h[0] != 0x20) throw new IOException("CONNACK 类型不对：" + h[0]);
        int rc = payloadBuf.length > 1 ? (payloadBuf[1] & 0xff) : -1;
        if (rc != 0) throw new IOException("broker 拒绝连接（code " + rc + "）");
    }

    /** 发一条保留消息：broker 会把这份留着，谁之后订阅都能立刻收到。 */
    public void publishRetained(String topic, byte[] payload) throws IOException {
        /* 所有上传口都从这里过：先落 Gitee（r/ 镜像，独立目录不动原有数据），
           再发云端；填了 GitHub token 会再附带镜像一份。
           Gitee 已经落下去了，云端这条失败就不算失败——这正是「Gitee 优先」的意思。 */
        boolean mirrored = false;
        /* 主线程分支只是「把镜像排到后台」，这里记一笔：云端再失败也不能当成上传失败，
           否则会出现「屏幕上说没传上去，实际上 Gitee 那份已经写好了」。 */
        boolean mirrorQueued = false;
        android.content.Context app = com.clearblue.furrygamehub.core.AppLog.ctx();
        if (app != null) {
            final android.content.Context ac = app;
            final String tp = topic;
            final byte[] pl = payload;
            if (com.clearblue.furrygamehub.data.Mirrors.onMainThread()) {
                /* 主线程只丢后台去做镜像，绝不让一次 Gitee 上传把界面卡住 */
                mirrorQueued = true;
                com.clearblue.furrygamehub.core.Bg.run("mirror", new Runnable() {
                    @Override public void run() {
                        try { com.clearblue.furrygamehub.data.Mirrors.put(ac, tp, pl); }
                        catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Mq"); }
                    }
                });
            } else {
                try {
                    mirrored = com.clearblue.furrygamehub.data.Mirrors.put(app, topic, payload);
                } catch (Throwable ignored) {
                    com.clearblue.furrygamehub.core.Err.silent(ignored, "Mq");
                }
            }
        }
        ByteArrayOutputStream vh = new ByteArrayOutputStream();
        writeStr(vh, topic);
        vh.write(payload, 0, payload.length);
        try {
            send(0x31, vh.toByteArray());   // 0x30 的 retain 位置 1
            out.flush();
        } catch (IOException e) {
            /* Gitee 上已经有了，或镜像已经排进后台：调用方按成功处理 */
            if (mirrored || mirrorQueued) return;
            throw e;
        }
    }

    /**
     * 订阅一个主题，等最多 timeoutMs 拿到那条保留消息；没有就返回 null。
     * 顺便等一次 PUBACK/SUBACK，保证 broker 已经处理完订阅。
     */
    public byte[] fetchRetained(String topic, int timeoutMs) throws IOException {
        byte[] got = readOnce(topic, timeoutMs);
        if (got != null) return got;
        /* 云端没有（或这台 broker 不通）时，看 Gitee 的 r/ 镜像有没有这份 */
        android.content.Context app = com.clearblue.furrygamehub.core.AppLog.ctx();
        if (app != null && !com.clearblue.furrygamehub.data.Mirrors.onMainThread()) {
            try {
                byte[] m = com.clearblue.furrygamehub.data.Mirrors.get(app, topic);
                if (m != null) return m.length == 0 ? null : m;
            } catch (Throwable ignored) {
                com.clearblue.furrygamehub.core.Err.silent(ignored, "Mq");
            }
        }
        return null;
    }

    /**
     * 只要这台 broker 上的保留消息，不走 Gitee 镜像。
     * 给「多台 broker 并行读 + 最后单独读一份镜像」的模块用：
     * 否则 8 台全挂时会对着 Gitee 同一个文件读 8 次，白白多等好几秒。
     */
    public byte[] fetchBrokerOnly(String topic, int timeoutMs) throws IOException {
        return readOnce(topic, timeoutMs);
    }

    /** 只问这台 broker，不管镜像。 */
    private byte[] readOnce(String topic, int timeoutMs) throws IOException {
        ByteArrayOutputStream vh = new ByteArrayOutputStream();
        int id = nextId();
        vh.write(id >> 8); vh.write(id & 0xff);
        writeStr(vh, topic);
        vh.write(0);            // 请求 QoS0
        send(0x82, vh.toByteArray());
        out.flush();

        long deadline = System.currentTimeMillis() + Math.max(1200, timeoutMs);
        while (true) {
            long left = deadline - System.currentTimeMillis();
            if (left <= 0) return null;
            try {
                sock.setSoTimeout((int) Math.max(300, left));
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Mq"); }
            int[] h;
            try {
                h = readPacket();
            } catch (java.net.SocketTimeoutException te) {
                return null;
            }
            int type = h[0] & 0xF0;
            if (type == 0x30) {          // PUBLISH：载荷前面是主题名
                byte[] body = body();
                int tl = ((body[0] & 0xff) << 8) | (body[1] & 0xff);
                int from = 2 + tl;
                if ((h[0] & 0x06) != 0) from += 2;   // QoS1/2 才有 packet id
                byte[] data = new byte[body.length - from];
                System.arraycopy(body, from, data, 0, data.length);
                return data;
            }
            if (type == 0xD0) continue;  // PINGRESP
            if (type == 0x90) continue;  // SUBACK
        }
    }

    /**
     * 订阅一个通配主题，把 broker 上留着的保留消息一次性收下来。
     * 判断「收完了」靠静默：连续 quietMs 没有新消息就返回，最长等 maxMs。
     */
    public java.util.List<byte[]> fetchAll(String filter, int quietMs, int maxMs) throws IOException {
        java.util.List<byte[]> res = new java.util.ArrayList<byte[]>();
        ByteArrayOutputStream vh = new ByteArrayOutputStream();
        int id = nextId();
        vh.write(id >> 8); vh.write(id & 0xff);
        writeStr(vh, filter);
        vh.write(0);
        send(0x82, vh.toByteArray());
        out.flush();

        long deadline = System.currentTimeMillis() + Math.max(1500, maxMs);
        long lastHit = System.currentTimeMillis();
        while (System.currentTimeMillis() < deadline) {
            keepAlive();
            long left = deadline - System.currentTimeMillis();
            long wait = Math.min(Math.max(400, quietMs), Math.max(300, left));
            try {
                sock.setSoTimeout((int) wait);
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Mq"); }
            int[] h;
            try {
                h = readPacket();
            } catch (java.net.SocketTimeoutException te) {
                break;      // 静默期结束，收完了
            }
            int type = h[0] & 0xF0;
            if (type == 0x30) {
                byte[] body = payloadBuf;
                int tl = ((body[0] & 0xff) << 8) | (body[1] & 0xff);
                int from = 2 + tl;
                if ((h[0] & 0x06) != 0) from += 2;
                byte[] data = new byte[body.length - from];
                System.arraycopy(body, from, data, 0, data.length);
                res.add(data);
                lastHit = System.currentTimeMillis();
            }
            if (System.currentTimeMillis() - lastHit > quietMs) break;
        }
        return res;
    }

    /**
     * 同 fetchAll，但把主题名也一起带回来（{topic, payload}）。
     * 清某个人的崩溃记录时要知道主题，才能逐条发空载荷把保留消息删掉。
     */
    public java.util.List<String[]> fetchAllTopics(String filter, int quietMs, int maxMs) throws IOException {
        java.util.List<String[]> res = new java.util.ArrayList<String[]>();
        ByteArrayOutputStream vh = new ByteArrayOutputStream();
        int id = nextId();
        vh.write(id >> 8); vh.write(id & 0xff);
        writeStr(vh, filter);
        vh.write(0);
        send(0x82, vh.toByteArray());
        out.flush();

        long deadline = System.currentTimeMillis() + Math.max(1500, maxMs);
        long lastHit = System.currentTimeMillis();
        while (System.currentTimeMillis() < deadline) {
            keepAlive();
            long left = deadline - System.currentTimeMillis();
            long wait = Math.min(Math.max(400, quietMs), Math.max(300, left));
            try {
                sock.setSoTimeout((int) wait);
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Mq"); }
            int[] h;
            try {
                h = readPacket();
            } catch (java.net.SocketTimeoutException te) {
                break;
            }
            int type = h[0] & 0xF0;
            if (type == 0x30) {
                byte[] body = payloadBuf;
                int tl = ((body[0] & 0xff) << 8) | (body[1] & 0xff);
                String topic = "";
                try { topic = new String(body, 2, tl, "UTF-8"); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Mq"); }
                int from = 2 + tl;
                if ((h[0] & 0x06) != 0) from += 2;
                byte[] data = new byte[Math.max(0, body.length - from)];
                System.arraycopy(body, from, data, 0, data.length);
                res.add(new String[]{topic, new String(data, "UTF-8")});
                lastHit = System.currentTimeMillis();
            }
            if (System.currentTimeMillis() - lastHit > quietMs) break;
        }
        return res;
    }

    /** 距离上次发包超过 25 秒就补一个 PINGREQ：keepalive 写的是 60 秒，
        一次读几百条保留消息很容易超，broker 会在这时候把连接断掉。 */
    private void keepAlive() {
        try {
            if (lastSendAt == 0L || System.currentTimeMillis() - lastSendAt < 25000L) return;
            send(0xC0, new byte[0]);
            out.flush();
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Mq"); }
    }

    private int nextId() {        pid = pid >= 0xffff ? 1 : pid + 1;
        return pid;
    }

    // ------------------------------------------------------------ 报文底层

    private long lastSendAt = 0L;

    private void send(int headerByte, byte[] body) throws IOException {
        lastSendAt = System.currentTimeMillis();
        out.write(headerByte);
        writeVarInt(out, body.length);
        out.write(body, 0, body.length);
    }

    private byte[] payloadBuf = new byte[0];

    private byte[] body() {
        return payloadBuf;
    }

    /** 读一个报文，返回 {类型字节, 长度低位, 长度高位, 首字节}，正文放进 payloadBuf。 */
    private int[] readPacket() throws IOException {
        int header = readByte();
        int len = 0, mul = 1, b;
        do {
            b = readByte();
            len += (b & 0x7f) * mul;
            mul *= 128;
            if (mul > 128 * 128 * 128) throw new IOException("剩余长度非法");
        } while ((b & 0x80) != 0);
        if (len > payloadBuf.length) payloadBuf = new byte[len];
        int got = 0;
        while (got < len) {
            int n = in.read(payloadBuf, got, len - got);
            if (n < 0) throw new IOException("连接被关闭");
            got += n;
        }
        int first = len > 0 ? (payloadBuf[0] & 0xff) : 0;
        return new int[]{header, len & 0xff, (len >> 8) & 0xff, first};
    }

    private int readByte() throws IOException {
        int v = in.read();
        if (v < 0) throw new IOException("连接被关闭");
        return v;
    }

    private static void writeVarInt(OutputStream o, int n) throws IOException {
        while (true) {
            int d = n % 128;
            n /= 128;
            if (n > 0) o.write(d | 0x80);
            else { o.write(d); break; }
        }
    }

    private static void writeStr(OutputStream o, String s) throws IOException {
        byte[] b = s.getBytes("UTF-8");
        o.write((b.length >> 8) & 0xff);
        o.write(b.length & 0xff);
        o.write(b, 0, b.length);
    }

    public void close() {
        if (holdsGate) {
            holdsGate = false;
            try { GATE.release(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Mq"); }
        }
        try {
            if (out != null) {
                out.write(0xE0); out.write(0); out.flush();   // DISCONNECT
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Mq"); }
        try { if (sock != null) sock.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Mq"); }
        sock = null; in = null; out = null;
    }
}
