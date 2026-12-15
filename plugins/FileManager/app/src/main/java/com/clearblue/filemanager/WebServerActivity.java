package com.clearblue.filemanager;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.util.Collections;
import java.util.Enumeration;

/**
 * 内置 HTTP 服务器：开一个端口，同一 Wi‑Fi 下手机浏览器或电脑就能浏览当前目录、
 * 下载文件、上传文件，省掉数据线和第三方传输工具。
 */
public class WebServerActivity extends Activity {

    public static final String EXTRA_DIR = "dir";

    private Palette p;
    private File dir;
    private ServerSocket server;
    private String pin;
    private File baseDir;
    private Thread thread;
    private volatile boolean running;
    private TextView addressView;
    private TextView stateView;
    private TextView logView;
    private int port = 8899;

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LocaleHelper.wrap(base));
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        
        SpringStyle.install(this);
String t = LocaleHelper.theme(this);
        boolean dark = "dark".equals(t) || (!"light".equals(t) && Palette.systemDark(this));
        setTheme(dark ? R.style.Theme_FM_Dark : R.style.Theme_FM_Light);
        p = Palette.of(this);
        String path = getIntent() == null ? null : getIntent().getStringExtra(EXTRA_DIR);
        dir = path == null ? null : new File(path);
        if (dir == null || !dir.isDirectory()) dir = Files.root();
        baseDir = dir;
        setContentView(build());
    }

    private View build() {
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(p.bg);

        LinearLayout bar = Ui.row(this);
        Ui.pad(bar, this, 12, 12, 14, 8);
        TextView back = Ui.tv(this, getString(R.string.action_back), 13.5f, p.textSub);
        Ui.pad(back, this, 8, 6, 8, 6);
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        bar.addView(back);
        LinearLayout titles = Ui.col(this);
        Ui.pad(titles, this, 8, 0, 0, 0);
        titles.addView(Ui.tv(this, getString(R.string.server_title), 17, p.text, true));
        TextView pathTv = Ui.tv(this, dir.getAbsolutePath(), 11.5f, p.textSub);
        pathTv.setSingleLine(true);
        pathTv.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        titles.addView(pathTv);
        bar.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(bar);

        LinearLayout body = Ui.col(this);
        Ui.pad(body, this, 14, 6, 14, 20);

        addressView = Ui.tv(this, getString(R.string.server_idle), 16, p.text, true);
        addressView.setTextIsSelectable(true);
        body.addView(addressView);
        stateView = Ui.tv(this, "", 11.5f, p.textSub);
        Ui.pad(stateView, this, 0, 6, 0, 0);
        body.addView(stateView);

        final TextView start = Ui.tv(this, getString(R.string.server_start), 13.5f, p.onPrimary, true);
        start.setGravity(android.view.Gravity.CENTER);
        Ui.pad(start, this, 0, 11, 0, 11);
        start.setBackground(Ui.bg(this, p.primary, 13));
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sl.topMargin = Ui.dp(this, 14);
        body.addView(start, sl);
        start.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (running) {
                    stopServer();
                    start.setText(getString(R.string.server_start));
                } else {
                    startServer();
                    start.setText(getString(R.string.server_stop));
                }
            }
        });

        logView = Ui.tv(this, "", 11.5f, p.textSub);
        Ui.pad(logView, this, 0, 14, 0, 0);
        body.addView(logView);
        body.addView(Ui.tv(this, getString(R.string.server_hint), 11, p.textSub));
        ScrollView sv = Ui.scroll(this);
        sv.addView(body, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return root;
    }

    /** 用包里的自签名证书起 HTTPS；证书只在首次访问时会被浏览器提示一次。 */
    private ServerSocket makeSocket(int p) throws IOException {
        try {
            java.security.KeyStore ks = java.security.KeyStore.getInstance("JKS");
            java.io.InputStream in = getAssets().open("server.jks");
            ks.load(in, "fmhttps2026".toCharArray());
            in.close();
            javax.net.ssl.KeyManagerFactory kmf =
                    javax.net.ssl.KeyManagerFactory.getInstance("SunX509");
            kmf.init(ks, "fmhttps2026".toCharArray());
            javax.net.ssl.SSLContext sc = javax.net.ssl.SSLContext.getInstance("TLS");
            sc.init(kmf.getKeyManagers(), null, null);
            return sc.getServerSocketFactory().createServerSocket(p);
        } catch (Throwable t) {
            return new ServerSocket(p);
        }
    }

    private void startServer() {
        try {
            server = makeSocket(port);
        } catch (IOException e) {
            // 端口被占就往后找，最多试 20 个
            boolean bound = false;
            for (int i = 0; i < 20 && !bound; i++) {
                try {
                    port += 1;
                    server = makeSocket(port);
                    bound = true;
                } catch (IOException ignored) {
                }
            }
            if (!bound) {
                Tr.toast(this, R.string.server_fail, Toast.LENGTH_SHORT).show();
                return;
            }
        }
        running = true;
        String ip = null;
        try {
            Enumeration<NetworkInterface> nets = NetworkInterface.getNetworkInterfaces();
            for (NetworkInterface n : Collections.list(nets)) {
                for (InetAddress a : Collections.list(n.getInetAddresses())) {
                    if (a.isLoopbackAddress() || a.getAddress().length != 4) continue;
                    String host = a.getHostAddress();
                    if (host != null && !host.startsWith("127.")) {
                        ip = host;
                        break;
                    }
                }
                if (ip != null) break;
            }
        } catch (Throwable ignored) {
        }
        pin = String.format(java.util.Locale.ROOT, "%04d",
                new java.util.Random().nextInt(10000));
        addressView.setText("https://" + (ip == null ? "127.0.0.1" : ip) + ":" + port
                + "    访问密码 " + pin);
        stateView.setText(getString(R.string.server_running));
        thread = new Thread(new Runnable() {
            @Override
            public void run() {
                while (running) {
                    try {
                        final Socket s = server.accept();
                        new Thread(new Runnable() {
                            @Override
                            public void run() {
                                handle(s);
                            }
                        }, "fm-http").start();
                    } catch (Throwable t) {
                        break;
                    }
                }
            }
        }, "fm-server");
        thread.start();
    }

    private void stopServer() {
        running = false;
        try {
            if (server != null) server.close();
        } catch (Throwable ignored) {
        }
        server = null;
        addressView.setText(getString(R.string.server_idle));
        stateView.setText(getString(R.string.server_stopped));
    }

    private void log(final String line) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                String old = logView.getText().toString();
                logView.setText(line + (old.length() == 0 ? "" : "\n" + old));
            }
        });
    }

    private void handle(Socket s) {
        InputStream in = null;
        OutputStream out = null;
        try {
            in = new BufferedInputStream(s.getInputStream());
            out = new BufferedOutputStream(s.getOutputStream());
            String requestLine = readLine(in);
            if (requestLine == null) return;
            String[] parts = requestLine.split(" ");
            if (parts.length < 2) return;
            String method = parts[0];
            String target = parts[1];
            int contentLength = 0;
            String contentType = "";
            String cookie = "";
            String line;
            while ((line = readLine(in)) != null && line.length() > 0) {
                int colon = line.indexOf(':');
                if (colon <= 0) continue;
                String k = line.substring(0, colon).trim().toLowerCase();
                String v = line.substring(colon + 1).trim();
                if (k.equals("content-length")) {
                    try {
                        contentLength = Integer.parseInt(v);
                    } catch (Throwable ignored) {
                    }
                } else if (k.equals("content-type")) {
                    contentType = v;
                } else if (k.equals("cookie")) {
                    cookie = v;
                }
            }
            String path = target;
            String query = "";
            int q = target.indexOf('?');
            if (q >= 0) {
                path = target.substring(0, q);
                query = target.substring(q + 1);
            }
            String queryPin = param(query, "pin");
            boolean authed = pin != null && (pin.equals(queryPin)
                    || (cookie != null && cookie.contains("fm_pin=" + pin)));
            log(method + " " + target);
            if (!authed) {
                if (pin != null && pin.equals(queryPin) && "GET".equals(method)) {
                    send(out, 302, "Found", "text/plain", "login ok".getBytes(),
                            "Location: /\r\nSet-Cookie: fm_pin=" + pin + "; Path=/\r\n");
                    return;
                }
                send(out, 401, "Unauthorized", "text/html; charset=utf-8",
                        loginPage().getBytes("UTF-8"), null);
                return;
            }
            // 进子目录：只取单层名字，挡掉 ../ 和绝对路径
            String sub = param(query, "p");
            if (sub != null && sub.length() > 0 && !sub.contains("/")
                    && !sub.contains("\\") && !"..".equals(sub)) {
                File nd = new File(dir, sub);
                if (nd.isDirectory() && nd.getAbsolutePath().startsWith(baseDir.getAbsolutePath())) {
                    dir = nd;
                }
            } else if (sub == null || sub.length() == 0) {
                dir = baseDir;
            }
            if ("POST".equals(method) && target.startsWith("/upload")) {
                receiveUpload(in, contentType, contentLength);
                send(out, 302, "Found", "text/plain", "upload ok".getBytes(),
                        "Location: /\r\n");
                return;
            }
            if ("GET".equals(method) && target.startsWith("/dl/")) {
                String name = URLDecoder.decode(target.substring(4), "UTF-8");
                File f = new File(dir, name);
                if (f.getAbsolutePath().startsWith(dir.getAbsolutePath()) && f.isFile()) {
                    sendFile(out, f);
                } else {
                    send(out, 404, "Not Found", "text/plain", "no such file".getBytes(), null);
                }
                return;
            }
            String html = listing();
            send(out, 200, "OK", "text/html; charset=utf-8", html.getBytes("UTF-8"), null);
        } catch (Throwable t) {
            // 家用场景，出错就断开
        } finally {
            try {
                if (out != null) out.flush();
            } catch (Throwable ignored) {
            }
            try {
                if (in != null) in.close();
            } catch (Throwable ignored) {
            }
            try {
                if (s != null) s.close();
            } catch (Throwable ignored) {
            }
        }
    }

    private String readLine(InputStream in) throws IOException {
        StringBuilder sb = new StringBuilder();
        int c;
        while ((c = in.read()) != -1) {
            if (c == '\n') break;
            if (c != '\r') sb.append((char) c);
            if (sb.length() > 4096) break;
        }
        return sb.length() == 0 && c == -1 ? null : sb.toString();
    }

    private String loginPage() {
        return "<!doctype html><meta charset=utf-8><title>需要密码</title>"
                + "<style>body{font-family:system-ui;background:#0f1513;color:#eaf5f0;"
                + "padding:40px 20px}input,button{font-size:18px;padding:10px;border-radius:10px;"
                + "border:1px solid #2c4a40;background:#16211e;color:#eaf5f0}"
                + "button{background:#16e0a6;color:#062018;border:0;margin-left:8px}</style>"
                + "<h2>File Manager</h2><p>输入手机上显示的 4 位访问密码</p>"
                + "<form method=get action=/><input name=pin maxlength=4 "
                + "inputmode=numeric autofocus><button>进入</button></form>";
    }

    private String param(String query, String key) {
        if (query == null || query.length() == 0) return null;
        for (String kv : query.split("&")) {
            int e = kv.indexOf('=');
            if (e < 0) continue;
            try {
                if (key.equals(URLDecoder.decode(kv.substring(0, e), "UTF-8"))) {
                    return URLDecoder.decode(kv.substring(e + 1), "UTF-8");
                }
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private String listing() throws IOException {
        File[] kids = dir.listFiles();
        StringBuilder sb = new StringBuilder();
        sb.append("<!doctype html><meta charset=utf-8>")
                .append("<title>").append(esc(dir.getName())).append("</title>")
                .append("<style>body{font-family:system-ui;background:#0f1513;color:#eaf5f0;")
                .append("padding:18px}a{color:#63e0b0;text-decoration:none;display:block;")
                .append("padding:9px 0;border-bottom:1px solid #21302b}small{color:#7e948c}")
                .append("h2{font-weight:600}.up{color:#9fb3ac}</style>")
                .append("<h2>").append(esc(dir.getName())).append("</h2>");
        sb.append("<form method=post action=/upload enctype=multipart/form-data>")
                .append("<input type=file name=f><button>上传到手机</button></form><br>");
        if (kids != null) {
            java.util.List<File> list = new java.util.ArrayList<File>();
            for (File k : kids) if (!k.getName().startsWith(".")) list.add(k);
            java.util.Collections.sort(list, new java.util.Comparator<File>() {
                @Override
                public int compare(File a, File b) {
                    if (a.isDirectory() != b.isDirectory()) return a.isDirectory() ? -1 : 1;
                    return a.getName().compareToIgnoreCase(b.getName());
                }
            });
            for (File k : list) {
                if (k.isDirectory()) {
                    sb.append("<a href=\"/?pin=").append(pin).append("&p=")
                            .append(URLEncoder.encode(k.getName(), "UTF-8"))
                            .append("\">📁 ").append(esc(k.getName())).append("</a>");
                } else {
                    sb.append("<a href=\"/dl/").append(URLEncoder.encode(k.getName(), "UTF-8"))
                            .append("\">📄 ").append(esc(k.getName()))
                            .append("</a><small>").append(Files.human(k.length())).append("</small>");
                }
            }
        }
        sb.append("<br><small>File Manager 内置服务器 · 只能在同一 Wi‑Fi 内访问</small>");
        return sb.toString();
    }

    private String esc(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private void receiveUpload(InputStream in, String contentType, int length) throws IOException {
        String boundary = null;
        for (String seg : contentType.split(";")) {
            seg = seg.trim();
            if (seg.toLowerCase().startsWith("boundary=")) {
                boundary = seg.substring(9);
                if (boundary.startsWith("\"")) boundary = boundary.substring(1);
                if (boundary.endsWith("\"")) boundary = boundary.substring(0,
                        boundary.length() - 1);
            }
        }
        if (boundary == null || length <= 0) return;
        byte[] body = new byte[Math.min(length, 200 * 1024 * 1024)];
        int read = 0;
        while (read < body.length) {
            int n = in.read(body, read, body.length - read);
            if (n <= 0) break;
            read += n;
        }
        String head = new String(body, 0, Math.min(read, 8192), "ISO-8859-1");
        int nameIdx = head.indexOf("filename=\"");
        String fileName = null;
        if (nameIdx >= 0) {
            int start = nameIdx + 10;
            int end = head.indexOf('"', start);
            if (end > start) fileName = head.substring(start, end);
        }
        if (fileName == null || fileName.length() == 0) return;
        int dataStart = head.indexOf("\r\n\r\n");
        if (dataStart < 0) return;
        dataStart += 4;
        int dataEnd = read;
        String tail = new String(body, Math.max(0, read - 1024), Math.min(1024, read),
                "ISO-8859-1");
        int tailIdx = tail.indexOf("--" + boundary);
        if (tailIdx >= 0) {
            dataEnd = read - 1024 + tailIdx - 2;
        }
        if (dataEnd <= dataStart) return;
        File out = Files.uniqueTarget(dir, Files.cleanName(fileName));
        FileOutputStream fos = new FileOutputStream(out, false);
        try {
            fos.write(body, dataStart, dataEnd - dataStart);
            fos.flush();
        } finally {
            fos.close();
        }
        log("接收 " + out.getName());
    }

    private void sendFile(OutputStream out, File f) throws IOException {
        FileInputStream in = new FileInputStream(f);
        try {
            String header = "HTTP/1.1 200 OK\r\nContent-Type: application/octet-stream\r\n"
                    + "Content-Length: " + f.length() + "\r\n"
                    + "Content-Disposition: attachment; filename=\""
                    + URLEncoder.encode(f.getName(), "UTF-8") + "\"\r\n"
                    + "Connection: close\r\n\r\n";
            out.write(header.getBytes("UTF-8"));
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        } finally {
            in.close();
        }
    }

    private void send(OutputStream out, int code, String reason, String type, byte[] body,
                      String extra) throws IOException {
        StringBuilder h = new StringBuilder();
        h.append("HTTP/1.1 ").append(code).append(' ').append(reason).append("\r\n");
        h.append("Content-Type: ").append(type).append("\r\n");
        h.append("Content-Length: ").append(body.length).append("\r\n");
        if (extra != null) h.append(extra);
        h.append("Connection: close\r\n\r\n");
        out.write(h.toString().getBytes("UTF-8"));
        out.write(body);
    }

    @Override
    protected void onDestroy() {
        stopServer();
        super.onDestroy();
    }
}
