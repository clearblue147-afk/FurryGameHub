package com.clearblue.adskip;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.VpnService;
import android.os.Build;
import android.os.ParcelFileDescriptor;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;
import java.util.Arrays;

/**
 * 本地 DNS 级广告拦截：不改系统 DNS，不转发流量到外部服务器。
 * 只把系统正在使用的 DNS 地址 /32 路由进本地 VPN，读到 DNS 查询后：
 * - 命中广告域 -> 直接返回 NXDOMAIN，广告 SDK 拿不到素材，开屏广告不会渲染；
 * - 其他域名 -> 用受保护的 UDP socket 转发给原 DNS，再把结果写回。
 * 这样广告在加载阶段就失败，不是等广告显示后再去点“跳过”。
 */
public class AdBlockVpnService extends VpnService {
    public static final String ACTION_START = "com.clearblue.adskip.START";
    public static final String ACTION_STOP = "com.clearblue.adskip.STOP";
    public static final String ACTION_RELOAD = "com.clearblue.adskip.RELOAD";
    private static final String CH = "adblock_vpn";
    private static final int NID = 201;
    private static final int DNS_PORT = 53;

    private ParcelFileDescriptor tun;
    private Thread pump;
    private volatile boolean running;
    private volatile int generation;
    private volatile boolean rebuilding;
    private String dnsSignature = "";
    private ConnectivityManager.NetworkCallback networkCallback;
    private Set<String> blocked = new HashSet<String>();
    private Set<String> allowed = new HashSet<String>();
    private final Object writeLock = new Object();
    private final AtomicLong queries = new AtomicLong();
    private final AtomicLong hits = new AtomicLong();
    private volatile long lastFlush;
    private String upstream = "223.5.5.5";
    private final ExecutorService pool = Executors.newFixedThreadPool(4);
    private String lastPkg;
    private long lastPkgAt;
    private String lastLabel;

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        String act = intent == null ? ACTION_START : intent.getAction();
        if (ACTION_STOP.equals(act) || !Prefs.enabled(this)) {
            Prefs.setVpn(this, false);
            Prefs.setEnabled(this, false);
            Prefs.setStatus(this, "未开启：打开开关并允许 VPN 后生效");
            shutdownTunnel();
            stopSelf();
            return START_NOT_STICKY;
        }
        if (ACTION_RELOAD.equals(act)) {
            loadRules();
            Prefs.setRules(this, blocked.size());
            Prefs.setStatus(this, "规则已重新加载：屏蔽 " + blocked.size() + " 条，放行 " + allowed.size() + " 条");
            return START_NOT_STICKY;
        }
        startForegroundCompat();
        if (tun != null) return START_NOT_STICKY;
        try {
            loadRules();
            tun = buildTunnel();
            if (tun == null) {
                Prefs.setStatus(this, "VPN 建立失败：系统没有可用 DNS 或未授权");
                stopSelf();
                return START_NOT_STICKY;
            }
            running = true;
            Prefs.setVpn(this, true);
            Prefs.setRules(this, blocked.size());
            String dnsNow = Prefs.dnsInfo(this);
            Prefs.setStatus(this, dnsNow != null && dnsNow.contains("私人 DNS:") && !dnsNow.contains("未启用")
                    ? "已保护；系统私人 DNS 已开启，部分查询可能绕过本机规则"
                    : "已保护：DNS 级广告拦截已开启，开屏广告在加载阶段被拦掉");
            registerNetworkWatch();
            AdLogDB.cleanup(this);
            AdLogDB.startSession(this);
            pump = new Thread(() -> pump(tun, generation), "adblock-dns");
            pump.start();
        } catch (Throwable t) {
            Prefs.setStatus(this, "启动失败：" + t.getClass().getSimpleName());
            stopSelf();
        }
        return START_NOT_STICKY;
    }

    private void loadRules() {
        blocked.clear();
        allowed.clear();
        readAssets("ad_block.txt", blocked);
        readAssets("ad_allow.txt", allowed);
        parseCustom(Prefs.customBlock(this), blocked);
        parseCustom(Prefs.customAllow(this), allowed);
    }

    private void parseCustom(String text, Set<String> out) {
        if (text == null) return;
        for (String raw : text.split("[\\s,，;；]+")) {
            String s = raw.trim().toLowerCase(Locale.ROOT);
            if (s.startsWith("*.")) s = s.substring(2);
            if (s.startsWith("http://") || s.startsWith("https://")) {
                try { s = new java.net.URL(s).getHost(); } catch (Throwable t) { continue; }
            }
            if (s.length() == 0 || s.length() > 253 || s.indexOf('/') >= 0 || s.indexOf(':') >= 0) continue;
            out.add(s);
        }
    }

    private void readAssets(String name, Set<String> out) {
        InputStream in = null;
        try {
            in = getAssets().open(name);
            BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"));
            String line;
            while ((line = r.readLine()) != null) {
                String s = line.trim().toLowerCase(Locale.ROOT);
                if (s.length() > 0 && s.length() < 254) out.add(s);
            }
            r.close();
        } catch (Throwable ignored) {
        } finally {
            try { if (in != null) in.close(); } catch (Throwable ignored) {}
        }
    }

    private ParcelFileDescriptor buildTunnel() throws Exception {
        Builder b = new Builder();
        b.setSession("FGH 开屏广告拦截");
        b.addAddress("10.10.0.1", 24);
        // 兜底 DNS：有些系统只认 VPN 网络里声明的 DNS。
        b.addDnsServer("10.10.0.2");
        b.addRoute("10.10.0.0", 24);
        // 把系统当前使用的 DNS 逐个 /32 路由进来，应用继续用原 DNS，不会察觉 DNS 被换。
        List<String> dns = currentDns();
        boolean routed = false;
        for (String ip : dns) {
            if (!ip.startsWith("10.10.") && isIpv4(ip)) upstream = ip;
            try {
                if (isIpv4(ip)) { b.addRoute(ip, 32); routed = true; }
            } catch (Throwable ignored) {}
        }
        if (!routed) {
            // 系统只给 IPv6 DNS 时，用 VPN 自带 DNS 兜底，至少让新查询走本地。
            upstream = "223.5.5.5";
            try { b.addRoute("223.5.5.5", 32); } catch (Throwable ignored) {}
            dns.add("223.5.5.5");
        }
        String privateDns = "";
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
            LinkProperties lp = cm.getLinkProperties(cm.getActiveNetwork());
            privateDns = privateDnsName(lp);
        } catch (Throwable ignored) {}
        dnsSignature = signature(dns, privateDns);
        Prefs.setDnsInfo(this, "DNS " + android.text.TextUtils.join(" / ", dns)
                + (privateDns == null || privateDns.length() == 0 ? " · 未启用私人 DNS" : " · 私人 DNS: " + privateDns));
        if (privateDns != null && privateDns.length() > 0) {
            Prefs.setStatus(this, "已保护；系统私人 DNS 已开启，部分查询可能绕过本机规则");
        }
        b.setBlocking(true);
        if (Build.VERSION.SDK_INT >= 29) {
            try { b.setMetered(false); } catch (Throwable ignored) {}
        }
        return b.establish();
    }

    private List<String> currentDns() {
        List<String> out = new ArrayList<String>();
        try {
            android.net.ConnectivityManager cm =
                    (android.net.ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
            android.net.Network n = cm.getActiveNetwork();
            android.net.LinkProperties lp = cm.getLinkProperties(n);
            if (lp != null) {
                for (InetAddress a : lp.getDnsServers()) {
                    if (a != null && a.getHostAddress() != null) out.add(a.getHostAddress());
                }
            }
        } catch (Throwable ignored) {}
        if (out.isEmpty()) {
            out.add("8.8.8.8");
            out.add("1.1.1.1");
            out.add("114.114.114.114");
            out.add("223.5.5.5");
        }
        return out;
    }

    private boolean isIpv4(String ip) {
        if (ip == null || ip.indexOf(':') >= 0) return false;
        String[] p = ip.split("\\.", -1);
        return p.length == 4;
    }

    private void pump(ParcelFileDescriptor tunnel, int gen) {
        try {
            FileInputStream in = new FileInputStream(tunnel.getFileDescriptor());
            FileOutputStream out = new FileOutputStream(tunnel.getFileDescriptor());
            byte[] buf = new byte[16384];
            while (running && gen == generation && !Thread.currentThread().isInterrupted()) {
                if (!Prefs.enabled(AdBlockVpnService.this)) {
                    // 双保险：即使系统没有及时销毁服务，关闭开关后也不再拦截/记录任何 DNS。
                    shutdownTunnel();
                    stopSelf();
                    break;
                }
                int n = in.read(buf);
                if (n <= 0) break;
                final byte[] copy = Arrays.copyOf(buf, n);
                pool.execute(() -> { try { handle(copy, copy.length, out); } catch (Throwable ignored) {} });
            }
        } catch (Throwable ignored) {
        } finally {
            if (gen == generation) running = false;
        }
    }

    private void handle(byte[] p, int len, FileOutputStream out) throws Exception {
        if (!Prefs.enabled(this)) return;
        if (len < 28 || ((p[0] >> 4) & 0xF) != 4) return;
        int ihl = (p[0] & 0xF) * 4;
        if (ihl < 20 || len < ihl + 8) return;
        int proto = p[9] & 0xFF;
        if (proto != 17) return; // 只处理 UDP DNS；TCP DNS 交给系统正常走
        int dstPort = ((p[ihl + 2] & 0xFF) << 8) | (p[ihl + 3] & 0xFF);
        if (dstPort != DNS_PORT) return;
        int dnsOff = ihl + 8;
        int dnsLen = len - dnsOff;
        if (dnsLen < 12) return;
        byte[] dns = new byte[dnsLen];
        System.arraycopy(p, dnsOff, dns, 0, dnsLen);
        String domain = questionName(dns);
        if (domain == null) return;
        queries.incrementAndGet();
        String clean = domain.toLowerCase(Locale.ROOT);
        boolean hit = isBlocked(clean);
        byte[] answer;
        String pkg = foregroundPkg();
        String label = labelFor(pkg);
        AdLogDB.record(this, clean, pkg, label, hit);
        if (hit) {
            hits.incrementAndGet();
            answer = nxdomain(dns);
        } else {
            answer = forward(dns, p, ihl);
        }
        if (answer == null) return;
        byte[] ip = ipv4Response(p, ihl, answer.length);
        byte[] udp = new byte[8 + answer.length];
        int sp = ((p[ihl] & 0xFF) << 8) | (p[ihl + 1] & 0xFF);
        int dp = ((p[ihl + 2] & 0xFF) << 8) | (p[ihl + 3] & 0xFF);
        udp[0] = (byte)(dp >> 8); udp[1] = (byte)dp;
        udp[2] = (byte)(sp >> 8); udp[3] = (byte)sp;
        udp[4] = 0; udp[5] = 0; // UDP checksum 0 在 IPv4 下合法
        udp[6] = (byte)((answer.length + 8) >> 8); udp[7] = (byte)(answer.length + 8);
        System.arraycopy(answer, 0, udp, 8, answer.length);
        byte[] full = new byte[ip.length + udp.length];
        System.arraycopy(ip, 0, full, 0, ip.length);
        System.arraycopy(udp, 0, full, ip.length, udp.length);
        synchronized (writeLock) { out.write(full); }
        if (System.currentTimeMillis() - lastFlush > 1000) flushStats();
    }

    private byte[] forward(byte[] dns, byte[] ipPkt, int ihl) {
        DatagramSocket s = null;
        try {
            s = new DatagramSocket();
            protect(s);
            byte[] src = new byte[4];
            System.arraycopy(ipPkt, 16, src, 0, 4); // 原 DNS 服务器地址
            String dst = (src[0] == 10 && src[1] == 10) ? upstream : bytesToIp(src);
            InetAddress to = InetAddress.getByName(dst);
            s.setSoTimeout(2500);
            DatagramPacket q = new DatagramPacket(dns, dns.length, to, DNS_PORT);
            s.send(q);
            byte[] rb = new byte[2048];
            DatagramPacket r = new DatagramPacket(rb, rb.length);
            s.receive(r);
            byte[] res = new byte[r.getLength()];
            System.arraycopy(r.getData(), r.getOffset(), res, 0, res.length);
            return res;
        } catch (Throwable t) {
            return servfail(dns);
        } finally {
            try { if (s != null) s.close(); } catch (Throwable ignored) {}
        }
    }

    private String bytesToIp(byte[] b) {
        return (b[0] & 0xFF) + "." + (b[1] & 0xFF) + "." + (b[2] & 0xFF) + "." + (b[3] & 0xFF);
    }

    private byte[] nxdomain(byte[] q) {
        byte[] r = new byte[q.length];
        System.arraycopy(q, 0, r, 0, q.length);
        r[2] = (byte)0x81; // QR + RD
        r[3] = (byte)0x83; // RA + NXDOMAIN
        r[6] = 0; r[7] = 0; // ANCOUNT
        r[8] = 0; r[9] = 0; // NSCOUNT
        r[10] = 0; r[11] = 0; // ARCOUNT
        return r;
    }

    private byte[] servfail(byte[] q) {
        byte[] r = new byte[q.length];
        System.arraycopy(q, 0, r, 0, q.length);
        r[2] = (byte)0x81;
        r[3] = (byte)0x82;
        r[6] = 0; r[7] = 0; r[8] = 0; r[9] = 0; r[10] = 0; r[11] = 0;
        return r;
    }

    private boolean isBlocked(String domain) {
        // 放行规则优先：逐级检查 allow，再逐级检查 block。
        String q = domain;
        while (q != null && q.length() > 0) {
            if (allowed.contains(q)) return false;
            int dot = q.indexOf('.');
            q = dot < 0 ? null : q.substring(dot + 1);
        }
        q = domain;
        while (q != null && q.length() > 0) {
            if (blocked.contains(q)) return true;
            int dot = q.indexOf('.');
            q = dot < 0 ? null : q.substring(dot + 1);
        }
        return false;
    }

    private String questionName(byte[] d) {
        try {
            int i = 12;
            StringBuilder b = new StringBuilder();
            while (i < d.length) {
                int l = d[i++] & 0xFF;
                if (l == 0) return b.length() == 0 ? null : b.toString();
                if ((l & 0xC0) != 0 || i + l > d.length || b.length() > 240) return null;
                if (b.length() > 0) b.append('.');
                for (int j = 0; j < l; j++) b.append((char) d[i + j]);
                i += l;
            }
        } catch (Throwable ignored) {}
        return null;
    }

    /** 构造只用于回写 TUN 的 IPv4 头：源=原 DNS 地址，目的=发起查询的本机地址。 */
    private byte[] ipv4Response(byte[] req, int ihl, int payloadLen) {
        byte[] h = new byte[20];
        h[0] = 0x45;
        h[1] = 0;
        int total = 20 + 8 + payloadLen;
        h[2] = (byte)(total >> 8); h[3] = (byte)total;
        h[4] = (byte)(System.nanoTime() & 0xFF);
        h[5] = 0;
        h[6] = 0x40; h[7] = 0;
        h[8] = 64; h[9] = 17;
        System.arraycopy(req, 16, h, 12, 4); // src = DNS
        System.arraycopy(req, 12, h, 16, 4); // dst = 本机
        h[10] = 0; h[11] = 0;
        int sum = 0;
        for (int i = 0; i < 20; i += 2) sum += ((h[i] & 0xFF) << 8) | (h[i + 1] & 0xFF);
        while ((sum >> 16) != 0) sum = (sum & 0xFFFF) + (sum >> 16);
        int c = (~sum) & 0xFFFF;
        h[10] = (byte)(c >> 8); h[11] = (byte)c;
        return h;
    }

    private String foregroundPkg() {
        long now = System.currentTimeMillis();
        if (now - lastPkgAt > 2000) {
            long since = lastPkgAt;
            lastPkgAt = now;
            String cur = AppTracker.current(this);
            if (cur != null) {
                lastPkg = cur;
                lastLabel = AppTracker.label(this, cur);
            } else if (now - since > 10000) {
                // 超过 10 秒没有新的前台信息，避免把后台查询错误归到上一个应用。
                lastPkg = null;
                lastLabel = null;
            }
        }
        return lastPkg;
    }

    private String labelFor(String pkg) {
        if (pkg == null) return "后台/系统";
        return lastLabel == null ? AppTracker.label(this, pkg) : lastLabel;
    }

    private synchronized void flushStats() {
        lastFlush = System.currentTimeMillis();
        AdLogDB.flush(this);
        Prefs.setStats(this, queries.get(), hits.get());
        if (Prefs.enabled(this)) {
            Prefs.setStatus(this, "已保护：已查询 " + queries.get() + " 次，拦截 " + hits.get() + " 个广告域名");
            if (Build.VERSION.SDK_INT >= 26) {
                NotificationManager nm = getSystemService(NotificationManager.class);
                if (nm != null) nm.notify(NID, buildNotification());
            }
        } else {
            Prefs.setStatus(this, "未开启：打开开关并允许 VPN 后生效");
        }
    }

    private void startForegroundCompat() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CH, "开屏广告拦截",
                    NotificationManager.IMPORTANCE_LOW);
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) nm.createNotificationChannel(ch);
        }
        Notification n = buildNotification();
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NID, n);
        }
    }

    private Notification buildNotification() {
        Intent stop = new Intent(this, AdBlockVpnService.class).setAction(ACTION_STOP);
        PendingIntent pi = PendingIntent.getService(this, 9, stop,
                Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CH) : new Notification.Builder(this);
        b.setSmallIcon(android.R.drawable.ic_menu_close_clear_cancel)
                .setContentTitle("开屏广告拦截已保护")
                .setContentText("查询 " + queries.get() + " · 拦截 " + hits.get() + " · 规则 " + blocked.size())
                .setOngoing(true)
                .addAction(android.R.drawable.ic_menu_close_clear_cancel, "停止", pi);
        return b.build();
    }

    private String privateDnsName(LinkProperties lp) {
        if (Build.VERSION.SDK_INT < 28 || lp == null) return "";
        try {
            String s = lp.getPrivateDnsServerName();
            return s == null ? "" : s;
        } catch (Throwable t) { return ""; }
    }

    private String signature(List<String> dns, String privateDns) {
        List<String> copy = new ArrayList<String>(dns);
        java.util.Collections.sort(copy);
        return android.text.TextUtils.join(",", copy) + "|" + (privateDns == null ? "" : privateDns);
    }

    private void registerNetworkWatch() {
        if (Build.VERSION.SDK_INT < 24) return;
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
            if (cm == null) return;
            if (networkCallback != null) return;
            networkCallback = new ConnectivityManager.NetworkCallback() {
                @Override public void onLinkPropertiesChanged(Network network, LinkProperties lp) {
                    checkNetwork(lp);
                }
                @Override public void onAvailable(Network network) {
                    try { checkNetwork(((ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE)).getLinkProperties(network)); }
                    catch (Throwable ignored) {}
                }
                @Override public void onLost(Network network) {
                    Prefs.setStatus(AdBlockVpnService.this, "网络已断开，等待重新连接");
                }
            };
            cm.registerDefaultNetworkCallback(networkCallback);
        } catch (Throwable ignored) {}
    }

    private void checkNetwork(LinkProperties lp) {
        if (!Prefs.enabled(this)) return;
        if (lp == null) return;
        List<String> dns = new ArrayList<String>();
        for (InetAddress a : lp.getDnsServers()) if (a != null && a.getHostAddress() != null) dns.add(a.getHostAddress());
        String pd = privateDnsName(lp);
        String sig = signature(dns, pd);
        String info = "DNS " + android.text.TextUtils.join(" / ", dns)
                + (pd.length() == 0 ? " · 未启用私人 DNS" : " · 私人 DNS: " + pd);
        Prefs.setDnsInfo(this, info);
        if (!sig.equals(dnsSignature) && !rebuilding) {
            dnsSignature = sig;
            new Thread(() -> rebuildTunnel(), "adblock-rebuild").start();
        }
    }

    private void rebuildTunnel() {
        if (!Prefs.enabled(this)) { shutdownTunnel(); stopSelf(); return; }
        if (!running || rebuilding) return;
        rebuilding = true;
        try {
            generation++;
            running = false;
            ParcelFileDescriptor old = tun;
            try { if (old != null) old.close(); } catch (Throwable ignored) {}
            ParcelFileDescriptor next = buildTunnel();
            if (next == null) {
                Prefs.setStatus(this, "DNS 已变化，但 VPN 重建失败；请关掉再打开总开关");
                stopSelf();
                return;
            }
            tun = next;
            running = true;
            pump = new Thread(() -> pump(next, generation), "adblock-dns");
            pump.start();
            Prefs.setStatus(this, "网络 DNS 已变化，VPN 已自动重建");
        } catch (Throwable t) {
            Prefs.setStatus(this, "DNS 已变化，VPN 重建失败：" + t.getClass().getSimpleName());
            stopSelf();
        } finally {
            rebuilding = false;
        }
    }

    private void shutdownTunnel() {
        running = false;
        generation++;
        try { if (networkCallback != null) ((ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE)).unregisterNetworkCallback(networkCallback); } catch (Throwable ignored) {}
        networkCallback = null;
        try { pool.shutdownNow(); } catch (Throwable ignored) {}
        if (pump != null) pump.interrupt();
        pump = null;
        try { if (tun != null) tun.close(); } catch (Throwable ignored) {}
        tun = null;
        try { stopForeground(true); } catch (Throwable ignored) {}
        try {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) nm.cancel(NID);
        } catch (Throwable ignored) {}
    }

    @Override public void onRevoke() {
        shutdownTunnel();
        stopSelf();
        super.onRevoke();
    }

    @Override public void onDestroy() {
        shutdownTunnel();
        flushStats();
        AdLogDB.endSession(this);
        SensorGuard.restoreAll(this);
        Prefs.setVpn(this, false);
        try {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) nm.cancel(NID);
            stopForeground(true);
        } catch (Throwable ignored) {}
        super.onDestroy();
    }
}
