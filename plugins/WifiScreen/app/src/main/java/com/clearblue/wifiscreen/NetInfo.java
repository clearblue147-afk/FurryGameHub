package com.clearblue.wifiscreen;

import android.content.Context;
import android.net.wifi.WifiManager;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.Collections;
import java.util.Locale;

public final class NetInfo {
    private NetInfo() {}

    public static boolean sameLan(Context c, InetAddress remote) {
        if (remote == null || !(remote instanceof Inet4Address)) return false;
        String rip = remote.getHostAddress();
        if (rip != null && rip.startsWith("127.")) return true;  // 本机浏览器自测也放行
        String local = localIp(c);
        int mask = netmask(c);
        int a = ipToInt(local);
        int b = ipToInt(remote.getHostAddress());
        if (a == 0 || b == 0) return false;
        if ((a & mask) == (b & mask)) return true;
        // 有些路由器实际是 /16，但 DHCP 只报 /24；前三段相同就当作同一个局域网，别把正常连接挡在门外。
        return ((a >> 8) == (b >> 8));
    }

    public static int netmask(Context c) {
        try {
            WifiManager wm = (WifiManager) c.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            if (wm != null) {
                android.net.DhcpInfo d = wm.getDhcpInfo();
                if (d != null && d.netmask != 0) return d.netmask;
            }
        } catch (Throwable ignored) {}
        return 0xFFFFFF00; // 一般家庭/办公 Wi-Fi 的 /24
    }

    public static int ipToInt(String ip) {
        if (ip == null) return 0;
        String[] p = ip.split("\\.");
        if (p.length != 4) return 0;
        try {
            return (Integer.parseInt(p[0]) & 0xff) << 24
                    | (Integer.parseInt(p[1]) & 0xff) << 16
                    | (Integer.parseInt(p[2]) & 0xff) << 8
                    | (Integer.parseInt(p[3]) & 0xff);
        } catch (Throwable t) { return 0; }
    }

    /**
     * 取本机在局域网里的地址。
     *
     * 老实现先问 WifiManager.getIpAddress()，Android 10 以后这个方法经常返回 0，
     * 再退回遍历网卡，于是会拿到移动数据（rmnet）或 VPN（tun）的地址——那样二维码、
     * 浏览器链接和“同网段校验”全都是错的，表现就是浏览器打不开、手机对手机连不上。
     * 这里按网卡名挑：优先 wlan / wifi / ap / swlan，明确排除 rmnet / tun / ppp / clat。
     */
    public static String localIp(Context c) {
        final java.util.List<String> fallback = new java.util.ArrayList<>();
        try {
            for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (n == null || !n.isUp() || n.isLoopback()) continue;
                String name = n.getName() == null ? "" : n.getName().toLowerCase(Locale.US);
                boolean wifi = name.startsWith("wlan") || name.contains("wifi")
                        || name.startsWith("ap") || name.startsWith("swlan") || name.startsWith("softap");
                boolean mobile = name.startsWith("rmnet") || name.startsWith("ccmni")
                        || name.startsWith("pdp") || name.startsWith("clat");
                boolean vpn = name.startsWith("tun") || name.startsWith("ppp") || name.startsWith("tap");
                for (InetAddress a : Collections.list(n.getInetAddresses())) {
                    if (!(a instanceof Inet4Address) || a.isLoopbackAddress()) continue;
                    String ip = a.getHostAddress();
                    if (ip == null || ip.startsWith("0.") || ip.equals("0.0.0.0")) continue;
                    if (wifi && !mobile && !vpn) return ip;
                    if (!mobile && !vpn) fallback.add(ip);
                }
            }
        } catch (Throwable ignored) {
        }
        if (!fallback.isEmpty()) return fallback.get(0);
        try {
            WifiManager wm = (WifiManager) c.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            if (wm != null) {
                int ip = wm.getConnectionInfo().getIpAddress();
                if (ip != 0) {
                    return String.format(java.util.Locale.US, "%d.%d.%d.%d",
                            (ip & 0xff), (ip >> 8 & 0xff), (ip >> 16 & 0xff), (ip >> 24 & 0xff));
                }
            }
        } catch (Throwable ignored) {
        }
        return "127.0.0.1";
    }
}
