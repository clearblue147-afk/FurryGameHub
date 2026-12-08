package com.clearblue.wifiscreen;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.ConnectivityManager;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.MediaRecorder;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.WindowManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.ByteBuffer;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 局域网屏幕共享服务：MediaProjection 采集 -> JPEG -> 内置 HTTP/MJPEG。
 * 浏览器只读；App 观看端才能发送指针/控制命令。
 */
public class ShareService extends Service {
    private static final String TAG = "WifiScreen";
    public static final String ACTION_STOP = "com.clearblue.wifiscreen.STOP";
    private static final int NOTIFY_ID = 0x5701;
    private static final String CHANNEL = "wifi_screen";
    public static volatile ShareService instance;

    private MediaProjection projection;
    private VirtualDisplay display;
    private VirtualDisplay recordDisplay;
    private ImageReader reader;
    private HandlerThread captureThread;
    private Handler captureHandler;
    private volatile Frame latest;
    private long frameSeq;
    private long lastFrameAt;
    private int captureW, captureH, screenW, screenH, port;
    private String roomCode, password;
    private String shareIp;
    private BroadcastReceiver networkReceiver;
    private volatile boolean running;
    private volatile boolean stopping;
    private volatile boolean allowRecording;
    private volatile boolean allowScreenshot;
    private volatile boolean allowAllControl;
    private ServerSocket serverSocket;
    private Thread acceptThread;
    private MediaRecorder recorder;
    private String recordPath;
    private String recordError;
    private PointerOverlay pointerOverlay;
    private final Map<String, Viewer> viewers = new ConcurrentHashMap<>();
    private final java.util.Set<String> controllers = ConcurrentHashMap.newKeySet();
    private final List<Socket> clientSockets = new CopyOnWriteArrayList<>();

    public static final class Viewer {
        public final String id, name;
        public final boolean app;
        public final boolean pc;
        public final long joinedAt;
        public final int color;
        Viewer(String id, String name, boolean app, boolean pc, int color) {
            this.id = id; this.name = name; this.app = app; this.pc = pc; this.color = color;
            this.joinedAt = System.currentTimeMillis();
        }
    }

    private static final class Frame {
        final byte[] jpeg; final long seq;
        Frame(byte[] jpeg, long seq) { this.jpeg = jpeg; this.seq = seq; }
    }

    public static void start(Context c, int resultCode, Intent data, String password,
                             boolean allowRecording, boolean allowScreenshot, boolean allowAllControl) {
        Intent i = new Intent(c, ShareService.class);
        i.putExtra("resultCode", resultCode);
        i.putExtra("data", data);
        i.putExtra("password", password == null ? "" : password);
        i.putExtra("allowRecording", allowRecording);
        i.putExtra("allowScreenshot", allowScreenshot);
        i.putExtra("allowAllControl", allowAllControl);
        if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i);
    }

    public static ShareService get() { return instance; }
    public static boolean isRunning() { ShareService s = instance; return s != null && s.running; }

    public String roomCode() { return roomCode == null ? "" : roomCode; }
    public String password() { return password == null ? "" : password; }
    public boolean passwordRequired() { return password != null && !password.isEmpty(); }
    public int port() { return port; }
    public String localIp() { return NetInfo.localIp(this); }
    public String streamUrl() { return "http://" + localIp() + ":" + port + "/stream"; }
    public String watchUrl() {
        String base = "http://" + localIp() + ":" + port + "/?room=" + enc(roomCode);
        if (passwordRequired()) base += "&pw=" + enc(password);
        return base;
    }
    public boolean recording() { return allowRecording; }
    public boolean screenshotAllowed() { return allowScreenshot; }
    public String recordingPath() { return recordPath; }
    public String recordingError() { return recordError; }
    public boolean allControl() { return allowAllControl; }
    public void setAllControl(boolean on) { allowAllControl = on; }
    public boolean controlAllowed(String id) {
        Viewer v = id == null ? null : viewers.get(id);
        // 浏览器永远只读；只有 App / 电脑端观看者可以进入控制名单。
        return v != null && v.app && (allowAllControl || controllers.contains(id));
    }
    public void setControl(String id, boolean on) {
        if (id == null) return;
        if (on) controllers.add(id); else controllers.remove(id);
    }
    public void kick(String id) {
        if (id == null) return;
        viewers.remove(id); controllers.remove(id);
    }
    public void setRoomOptions(boolean recording, boolean screenshot) {
        allowRecording = recording; allowScreenshot = screenshot;
    }
    public List<Viewer> viewerList() { return new ArrayList<>(viewers.values()); }
    public int appViewerCount() { return viewers.size(); }

    public String stateJson(String token) {
        Viewer v = token == null ? null : viewers.get(token);
        JSONObject o = new JSONObject();
        try {
            o.put("ok", true);
            o.put("room", roomCode);
            o.put("control", v != null && controlAllowed(v.id));
            o.put("recording", allowRecording);
            o.put("screenshot", allowScreenshot);
            o.put("viewers", viewers.size());
        } catch (Exception ignored) {}
        return o.toString();
    }

    @Override public void onCreate() {
        super.onCreate();
        instance = this;
        makeChannel();
        captureThread = new HandlerThread("wifi-screen-capture");
        captureThread.start();
        captureHandler = new Handler(captureThread.getLooper());
        if (Build.VERSION.SDK_INT >= 23 && Settings.canDrawOverlays(this)) {
            pointerOverlay = new PointerOverlay(this);
            pointerOverlay.attach();
        }
        networkReceiver = new BroadcastReceiver() {
            @Override public void onReceive(Context context, Intent intent) {
                if (!running || shareIp == null) return;
                String now = localIp();
                if (!shareIp.equals(now)) {
                    Log.i(TAG, "网络切换，停止共享 " + shareIp + " -> " + now);
                    stopSharing();
                }
            }
        };
        try { registerReceiver(networkReceiver, new IntentFilter(ConnectivityManager.CONNECTIVITY_ACTION)); }
        catch (Throwable ignored) {}
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopSharing();
            return START_NOT_STICKY;
        }
        if (running) return START_STICKY;
        if (intent == null) { stopSelf(); return START_NOT_STICKY; }
        password = intent.getStringExtra("password");
        allowRecording = intent.getBooleanExtra("allowRecording", false);
        allowScreenshot = intent.getBooleanExtra("allowScreenshot", true);
        allowAllControl = intent.getBooleanExtra("allowAllControl", false);
        roomCode = String.valueOf(100000 + (int) (Math.random() * 900000));
        startForegroundCompat();
        running = true;
        shareIp = localIp();
        port = openServer();
        if (port <= 0) {
            stopSharing();
            return START_NOT_STICKY;
        }
        int resultCode = intent.getIntExtra("resultCode", 0);
        Intent data = Build.VERSION.SDK_INT >= 33
                ? intent.getParcelableExtra("data", Intent.class)
                : (Intent) intent.getParcelableExtra("data");
        if (data == null) {
            stopSharing();
            return START_NOT_STICKY;
        }
        startCapture(resultCode, data);
        updateNotification();
        return START_STICKY;
    }

    private void startForegroundCompat() {
        Notification n = notification("正在共享屏幕", "房间 " + roomCode + " · 等待观看者");
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(NOTIFY_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
            } else {
                startForeground(NOTIFY_ID, n);
            }
        } catch (Throwable t) {
            Log.w(TAG, "startForeground failed", t);
        }
    }

    private void makeChannel() {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm == null) return;
        NotificationChannel ch = new NotificationChannel(CHANNEL, "屏幕共享", NotificationManager.IMPORTANCE_LOW);
        ch.setShowBadge(false);
        nm.createNotificationChannel(ch);
    }

    private Notification notification(String title, String text) {
        Intent open = new Intent(this, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(this, 1, open,
                Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        Intent stop = new Intent(this, ShareService.class).setAction(ACTION_STOP);
        PendingIntent sp = PendingIntent.getService(this, 2, stop,
                Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL)
                : new Notification.Builder(this);
        b.setSmallIcon(android.R.drawable.ic_menu_share)
                .setContentTitle(title)
                .setContentText(text)
                .setOngoing(true)
                .setContentIntent(pi)
                .addAction(new Notification.Action.Builder(
                        android.R.drawable.ic_menu_close_clear_cancel, "停止共享", sp).build());
        return b.build();
    }

    private void updateNotification() {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) nm.notify(NOTIFY_ID, notification("正在共享屏幕",
                    "房间 " + roomCode + " · " + viewers.size() + " 人观看"));
        } catch (Throwable ignored) {}
    }

    private int openServer() {
        for (int p = 8088; p <= 8098; p++) {
            try {
                serverSocket = new ServerSocket(p);
                serverSocket.setReuseAddress(true);
                port = p;
                acceptThread = new Thread(this::acceptLoop, "wifi-screen-http");
                acceptThread.start();
                return p;
            } catch (Throwable ignored) {
            }
        }
        return -1;
    }

    private void acceptLoop() {
        while (running && serverSocket != null && !serverSocket.isClosed()) {
            try {
                Socket s = serverSocket.accept();
                clientSockets.add(s);
                new Thread(() -> handleClient(s), "wifi-screen-client").start();
            } catch (Throwable ignored) {
                if (!running) break;
            }
        }
    }

    private void startCapture(int resultCode, Intent data) {
        try {
            MediaProjectionManager mpm = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
            projection = mpm.getMediaProjection(resultCode, data);
            if (projection == null) { stopSharing(); return; }
            projection.registerCallback(new MediaProjection.Callback() {
                @Override public void onStop() { stopSharing(); }
            }, captureHandler);
            DisplayMetrics dm = new DisplayMetrics();
            WindowManager wm = (WindowManager) getSystemService(WINDOW_SERVICE);
            if (wm == null) { stopSharing(); return; }
            wm.getDefaultDisplay().getRealMetrics(dm);
            screenW = dm.widthPixels; screenH = dm.heightPixels;
            int max = 1280;
            float scale = Math.min(1f, max / (float) Math.max(screenW, screenH));
            captureW = even(Math.round(screenW * scale));
            captureH = even(Math.round(screenH * scale));
            reader = ImageReader.newInstance(captureW, captureH, PixelFormat.RGBA_8888, 3);
            reader.setOnImageAvailableListener(r -> { Image im = r.acquireLatestImage(); if (im != null) onImage(im); }, captureHandler);
            display = projection.createVirtualDisplay("WifiScreen",
                    captureW, captureH, dm.densityDpi,
                    DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                    reader.getSurface(), null, captureHandler);
            if (allowRecording) startRecorder(dm.densityDpi);
        } catch (Throwable t) {
            Log.e(TAG, "startCapture", t);
            stopSharing();
        }
    }

    private static int even(int n) { return Math.max(2, n / 2 * 2); }

    private void onImage(Image image) {
        if (image == null) return;
        try {
            long now = System.currentTimeMillis();
            if (now - lastFrameAt < 60) return;
            lastFrameAt = now;
            Image.Plane plane = image.getPlanes()[0];
            ByteBuffer buf = plane.getBuffer();
            int rowStride = plane.getRowStride();
            int pixelStride = plane.getPixelStride();
            int paddedW = rowStride / Math.max(1, pixelStride);
            Bitmap padded = Bitmap.createBitmap(paddedW, captureH, Bitmap.Config.ARGB_8888);
            padded.copyPixelsFromBuffer(buf);
            Bitmap out;
            if (paddedW == captureW) {
                out = padded;
            } else {
                out = Bitmap.createBitmap(padded, 0, 0, captureW, captureH);
                padded.recycle();
            }
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            out.compress(Bitmap.CompressFormat.JPEG, 62, baos);
            out.recycle();
            latest = new Frame(baos.toByteArray(), ++frameSeq);
        } catch (Throwable t) {
            Log.w(TAG, "frame", t);
        } finally {
            try { image.close(); } catch (Throwable ignored) {}
        }
    }

    private void startRecorder(int dpi) {
        try {
            File dir = new File(getExternalFilesDir(Environment.DIRECTORY_MOVIES), "WifiScreen");
            if (!dir.exists()) dir.mkdirs();
            String name = "share_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date()) + ".mp4";
            File file = new File(dir, name);
            recorder = new MediaRecorder();
            recorder.setVideoSource(MediaRecorder.VideoSource.SURFACE);
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            recorder.setVideoEncoder(MediaRecorder.VideoEncoder.H264);
            recorder.setVideoSize(captureW, captureH);
            recorder.setVideoFrameRate(30);
            recorder.setVideoEncodingBitRate(4 * 1024 * 1024);
            recorder.setOutputFile(file.getAbsolutePath());
            recorder.prepare();
            recorder.start();
            recordDisplay = projection.createVirtualDisplay("WifiScreenRec",
                    captureW, captureH, dpi, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                    recorder.getSurface(), null, captureHandler);
            recordPath = file.getAbsolutePath();
        } catch (Throwable t) {
            recordError = t.getMessage();
            allowRecording = false;
            try { if (recorder != null) { recorder.reset(); recorder.release(); } } catch (Throwable ignored) {}
            recorder = null;
        }
    }

    private void stopRecorder() {
        if (recordDisplay != null) {
            try { recordDisplay.release(); } catch (Throwable ignored) {}
            recordDisplay = null;
        }
        if (recorder != null) {
            try { recorder.stop(); } catch (Throwable ignored) {}
            try { recorder.reset(); } catch (Throwable ignored) {}
            try { recorder.release(); } catch (Throwable ignored) {}
            recorder = null;
        }
    }

    private void stopSharing() {
        if (stopping) return;
        stopping = true;
        running = false;
        try { if (acceptThread != null) acceptThread.interrupt(); } catch (Throwable ignored) {}
        acceptThread = null;
        try { if (serverSocket != null) serverSocket.close(); } catch (Throwable ignored) {}
        serverSocket = null;
        for (Socket s : clientSockets) { try { s.close(); } catch (Throwable ignored) {} }
        clientSockets.clear();
        stopRecorder();
        try { if (display != null) display.release(); } catch (Throwable ignored) {}
        display = null;
        try { if (reader != null) reader.close(); } catch (Throwable ignored) {}
        reader = null;
        try { if (projection != null) projection.stop(); } catch (Throwable ignored) {}
        projection = null;
        if (pointerOverlay != null) { pointerOverlay.destroy(); pointerOverlay = null; }
        viewers.clear(); controllers.clear();
        if (captureThread != null) { captureThread.quitSafely(); captureThread = null; }
        try { stopForeground(true); } catch (Throwable ignored) {}
        if (instance == this) instance = null;
        try { stopSelf(); } catch (Throwable ignored) {}
    }

    @Override public void onDestroy() {
        if (networkReceiver != null) {
            try { unregisterReceiver(networkReceiver); } catch (Throwable ignored) {}
            networkReceiver = null;
        }
        stopSharing();
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    // ================= HTTP =================

    private void handleClient(Socket socket) {
        try {
            if (!NetInfo.sameLan(this, socket.getInetAddress())) {
                respond(socket, 403, "text/plain", "同网络才能加入这个共享房间");
                return;
            }
            socket.setSoTimeout(8000);
            BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), "UTF-8"));
            String request = in.readLine();
            if (request == null) return;
            Map<String, String> headers = new ConcurrentHashMap<>();
            String line;
            while ((line = in.readLine()) != null && !line.isEmpty()) {
                int colon = line.indexOf(':');
                if (colon > 0) headers.put(line.substring(0, colon).trim().toLowerCase(Locale.US), line.substring(colon + 1).trim());
            }
            int length = 0;
            try { length = Integer.parseInt(headers.getOrDefault("content-length", "0")); } catch (Throwable ignored) {}
            StringBuilder body = new StringBuilder();
            for (int i = 0; i < length; i++) {
                int ch = in.read();
                if (ch < 0) break;
                body.append((char) ch);
            }
            String[] parts = request.split(" ");
            if (parts.length < 2) return;
            String method = parts[0], path = parts[1];
            String pathOnly = path, query = "";
            int q = path.indexOf('?');
            if (q >= 0) { pathOnly = path.substring(0, q); query = path.substring(q + 1); }
            if ("GET".equals(method)) {
                if ("/".equals(pathOnly) || "/watch".equals(pathOnly)) {
                    serveWatch(socket, query);
                } else if ("/stream".equals(pathOnly)) {
                    serveStream(socket, query);
                } else if ("/frame".equals(pathOnly)) {
                    serveFrame(socket, query);
                } else if ("/state".equals(pathOnly)) {
                    String token = param(query, "token");
                    respond(socket, 200, "application/json", stateJson(token));
                } else if ("/favicon.ico".equals(pathOnly)) {
                    respond(socket, 200, "image/x-icon", "");
                } else if ("/info".equals(pathOnly)) {
                    JSONObject o = new JSONObject();
                    try {
                        o.put("room", roomCode);
                        o.put("password", passwordRequired());
                        o.put("recording", allowRecording);
                        o.put("screenshot", allowScreenshot);
                    } catch (Exception ignored) {}
                    respond(socket, 200, "application/json", o.toString());
                } else {
                    respond(socket, 404, "text/plain", "not found");
                }
            } else if ("POST".equals(method)) {
                String form = body.toString();
                if ("/join".equals(pathOnly)) {
                    handleJoin(socket, form);
                } else if ("/pointer".equals(pathOnly)) {
                    handlePointer(socket, form, false);
                } else if ("/control".equals(pathOnly)) {
                    handlePointer(socket, form, true);
                } else if ("/leave".equals(pathOnly)) {
                    String token = param(form, "token");
                    viewers.remove(token); controllers.remove(token);
                    respond(socket, 200, "application/json", "{\"ok\":true}");
                } else {
                    respond(socket, 404, "text/plain", "not found");
                }
            }
        } catch (Throwable t) {
            Log.w(TAG, "client", t);
        } finally {
            try { socket.close(); } catch (Throwable ignored) {}
            clientSockets.remove(socket);
        }
    }

    private void handleJoin(Socket socket, String form) {
        if (passwordRequired() && !password.equals(param(form, "pw"))) {
            respond(socket, 403, "application/json", "{\"ok\":false,\"error\":\"password\"}");
            return;
        }
        String name = param(form, "name");
        if (name == null || name.trim().isEmpty()) name = "观看者";
        name = name.trim();
        if (name.length() > 16) name = name.substring(0, 16);
        boolean app = "1".equals(param(form, "app"));
        boolean pc = "pc".equals(param(form, "type"));
        if (pc) {
            String pair = param(form, "room");
            if (pair == null || !pair.trim().equals(roomCode)) {
                respond(socket, 403, "application/json", "{\"ok\":false,\"error\":\"pair\"}");
                return;
            }
        }
        String id = UUID.randomUUID().toString().substring(0, 8);
        int color = COLORS[Math.abs(id.hashCode()) % COLORS.length];
        viewers.put(id, new Viewer(id, name, app, pc, color));
        JSONObject o = new JSONObject();
        try {
            o.put("ok", true);
            o.put("token", id);
            o.put("room", roomCode);
            o.put("control", controlAllowed(id));
            o.put("recording", allowRecording);
            o.put("screenshot", allowScreenshot);
            o.put("viewers", viewers.size());
            o.put("stream", streamUrl());
        } catch (Exception ignored) {}
        updateNotification();
        respond(socket, 200, "application/json", o.toString());
    }

    private void handlePointer(Socket socket, String form, boolean control) {
        String token = param(form, "token");
        Viewer v = token == null ? null : viewers.get(token);
        if (v == null) { respond(socket, 403, "application/json", "{\"ok\":false,\"error\":\"viewer\"}"); return; }
        float x = parseFloat(param(form, "x"), 0f);
        float y = parseFloat(param(form, "y"), 0f);
        String action = param(form, "action");
        if (pointerOverlay != null) {
            if (v.pc) pointerOverlay.showCursor(v.id, x, y, v.name, v.color);
            else pointerOverlay.show(x, y, v.name, v.color);
        }
        boolean gesture = false;
        if (control && controlAllowed(v.id)) {
            if ("swipe".equals(action)) {
                gesture = ControlAccessibilityService.swipe(x, y,
                        parseFloat(param(form, "x2"), x), parseFloat(param(form, "y2"), y));
            } else if ("tap".equals(action)) {
                gesture = ControlAccessibilityService.tap(x, y);
            } else if ("back".equals(action)) {
                gesture = ControlAccessibilityService.back();
            }
        }
        JSONObject o = new JSONObject();
        try { o.put("ok", true); o.put("gesture", gesture); o.put("control", controlAllowed(v.id)); }
        catch (Exception ignored) {}
        respond(socket, 200, "application/json", o.toString());
    }

    private static final int[] COLORS = {0xFFFF6B6B, 0xFF4DABF7, 0xFFFFD43B, 0xFF63E6BE, 0xFFDA77F2, 0xFFFF922B};

    private void serveWatch(Socket socket, String query) {
        String room = param(query, "room");
        if (room != null && !room.isEmpty() && !room.equals(roomCode)) {
            respond(socket, 404, "text/html; charset=UTF-8", page("房间不存在", "<p>房间号不正确。</p>"));
            return;
        }
        String pw = param(query, "pw");
        if (passwordRequired() && !password.equals(pw)) {
            String form = "<p>房间已设置密码，输入后进入只读观看。</p>"
                    + "<form method='get' action='/'>"
                    + "<input type='hidden' name='room' value='" + esc(roomCode) + "'>"
                    + "<input name='pw' placeholder='访问密码' autofocus>"
                    + "<button>进入观看</button></form>";
            respond(socket, 200, "text/html; charset=UTF-8", page("需要密码", form));
            return;
        }
        String frame = "/frame?pw=" + enc(passwordRequired() ? password : "");
        String html = "<div class='bar'><strong>WIFI 共享屏幕</strong><span>房间 " + esc(roomCode)
                + " · 只读观看</span></div>"
                + "<div class='stage'><img id='v' alt='屏幕画面'><div id='msg'>等待画面…</div></div>"
                + "<div class='tip'>浏览器端只能观看，不能控制共享方；仅同一局域网可加入，切换网络会断开。浏览器无法被共享端强制禁止系统截屏/录屏。</div>"
                + "<script>(function(){var u='" + frame + "',img=document.getElementById('v'),msg=document.getElementById('msg');"
                + "function next(){var q=u+(u.indexOf('?')>=0?'&':'?')+'t='+Date.now();img.src=q;}"
                + "img.onload=function(){msg.style.display='none';setTimeout(next,60);};"
                + "img.onerror=function(){msg.textContent='共享端没有画面或已停止共享，正在重试…';msg.style.display='block';setTimeout(next,1200);};"
                + "next();})();</script>";
        respond(socket, 200, "text/html; charset=UTF-8", page("WIFI 共享屏幕", html));
    }

    private String page(String title, String body) {
        return "<!doctype html><html><head><meta charset='utf-8'>"
                + "<meta name='viewport' content='width=device-width,initial-scale=1'>"
                + "<title>" + esc(title) + "</title><style>"
                + "*{box-sizing:border-box}body{margin:0;background:#f2fbf8;color:#0b1a16;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI','PingFang SC','Microsoft YaHei',sans-serif}"
                + ".bar{display:flex;justify-content:space-between;gap:12px;padding:12px 16px;background:#fff;border-bottom:1px solid #d3eae3;font-size:14px}"
                + ".stage{display:flex;align-items:center;justify-content:center;min-height:calc(100vh - 110px);background:#07110e}"
                + ".stage img{max-width:100%;max-height:calc(100vh - 110px);object-fit:contain}"
                + ".tip{padding:10px 16px;color:#5a6b66;font-size:12px;line-height:1.5;background:#fff;border-top:1px solid #d3eae3}"
                + "form{max-width:360px;margin:16vh auto;padding:20px;background:#fff;border:1px solid #d3eae3;border-radius:16px;box-shadow:0 2px 10px rgba(13,110,92,.05)}"
                + "form p{color:#5a6b66;font-size:13px;line-height:1.7}"
                + "input{width:100%;padding:12px;margin:10px 0;border-radius:10px;border:1px solid #d3eae3;background:#e4f6f0;color:#0b1a16}"
                + "button{width:100%;padding:12px;border:0;border-radius:10px;background:#16b98c;color:#fff;font-size:16px;font-weight:600}"
                + "</style></head><body>" + body + "</body></html>";
    }

    private void serveFrame(Socket socket, String query) {
        String pw = param(query, "pw");
        String token = param(query, "token");
        if (passwordRequired() && !password.equals(pw) && (token == null || !viewers.containsKey(token))) {
            respond(socket, 403, "text/plain", "forbidden");
            return;
        }
        Frame f = latest;
        if (f == null) {
            respond(socket, 204, "text/plain", "");
            return;
        }
        respondBytes(socket, 200, "image/jpeg", f.jpeg);
    }

    private void respondBytes(Socket socket, int code, String type, byte[] data) {
        try {
            OutputStream out = socket.getOutputStream();
            String status = code == 200 ? "OK" : code == 204 ? "No Content" : code == 403 ? "Forbidden" : "Error";
            out.write(("HTTP/1.1 " + code + " " + status + "\r\n"
                    + "Content-Type: " + type + "\r\n"
                    + "Content-Length: " + data.length + "\r\n"
                    + "Access-Control-Allow-Origin: *\r\n"
                    + "Cache-Control: no-store, no-cache, must-revalidate\r\n"
                    + "Pragma: no-cache\r\n"
                    + "Connection: close\r\n"
                    + "\r\n").getBytes("UTF-8"));
            out.write(data);
            out.flush();
        } catch (Throwable ignored) {
        }
    }

    private void serveStream(Socket socket, String query) {
        String pw = param(query, "pw");
        String token = param(query, "token");
        if (passwordRequired() && !password.equals(pw) && (token == null || !viewers.containsKey(token))) {
            respond(socket, 403, "text/plain", "forbidden");
            return;
        }
        if (token != null && !viewers.containsKey(token)) {
            respond(socket, 403, "text/plain", "viewer expired");
            return;
        }
        String browserId = null;
        try {
            browserId = token != null ? null
                    : "web" + UUID.randomUUID().toString().substring(0, 6);
            if (browserId != null) {
                viewers.put(browserId, new Viewer(browserId, "浏览器", false, false,
                        COLORS[Math.abs(browserId.hashCode()) % COLORS.length]));
                updateNotification();
            }
            OutputStream out = socket.getOutputStream();
            out.write(("HTTP/1.1 200 OK\r\nContent-Type: multipart/x-mixed-replace; boundary=frame\r\n"
                    + "Access-Control-Allow-Origin: *\r\n"
                    + "Cache-Control: no-cache, no-store\r\nConnection: close\r\n\r\n").getBytes("UTF-8"));
            out.flush();
            long lastSeq = -1;
            while (running) {
                if (token != null && !viewers.containsKey(token)) break;
                Frame f = latest;
                if (f != null && f.seq != lastSeq) {
                    lastSeq = f.seq;
                    out.write(("--frame\r\nContent-Type: image/jpeg\r\nContent-Length: " + f.jpeg.length + "\r\n\r\n").getBytes("UTF-8"));
                    out.write(f.jpeg);
                    out.write("\r\n".getBytes("UTF-8"));
                    out.flush();
                }
                Thread.sleep(40);
            }
        } catch (Throwable ignored) {
        } finally {
            if (browserId != null) {
                viewers.remove(browserId);
                updateNotification();
            }
        }
    }

    private void respond(Socket socket, int code, String type, String body) {
        try {
            OutputStream out = socket.getOutputStream();
            byte[] data = body == null ? new byte[0] : body.getBytes("UTF-8");
            String status = code == 200 ? "OK" : code == 403 ? "Forbidden" : code == 404 ? "Not Found" : "Error";
            // 注意：所有头必须在空行之前发完，空行之后就是 body，否则 JSON 会被头文字污染导致对方解析失败。
            out.write(("HTTP/1.1 " + code + " " + status + "\r\n"
                    + "Content-Type: " + type + "\r\n"
                    + "Content-Length: " + data.length + "\r\n"
                    + "Access-Control-Allow-Origin: *\r\n"
                    + "Access-Control-Allow-Headers: Content-Type\r\n"
                    + "Cache-Control: no-store\r\n"
                    + "Connection: close\r\n"
                    + "\r\n").getBytes("UTF-8"));
            out.write(data);
            out.flush();
        } catch (Throwable ignored) {}
    }

    private static String param(String query, String key) {
        if (query == null || query.isEmpty()) return null;
        for (String p : query.split("&")) {
            int eq = p.indexOf('=');
            String k = eq >= 0 ? p.substring(0, eq) : p;
            String v = eq >= 0 ? p.substring(eq + 1) : "";
            try {
                if (k.equals(key)) return URLDecoder.decode(v, "UTF-8");
            } catch (Throwable ignored) {}
        }
        return null;
    }

    private static float parseFloat(String s, float def) {
        try { return Float.parseFloat(s); } catch (Throwable t) { return def; }
    }

    private static String enc(String s) {
        try { return URLEncoder.encode(s == null ? "" : s, "UTF-8"); }
        catch (Throwable t) { return ""; }
    }

    private static String esc(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("'", "&#39;").replace("\"", "&quot;");
    }
}
