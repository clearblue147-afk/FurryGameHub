package com.clearblue.wifiscreen;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.content.pm.ActivityInfo;
import android.graphics.Color;
import android.graphics.RectF;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** App 观看端：显示 MJPEG；点击/滑动可发给主持人，主持人授权后才执行控制。 */
public class ViewerActivity extends Activity {
    private Palette palette;
    private MjpegView video;
    private FrameLayout videoBox;
    private LinearLayout joinBox;
    private EditText ip, pw;
    private TextView badge, tip, joinBtn;
    private String base, token;
    private boolean controlAllowed, shotAllowed, recordAllowed;
    private boolean overlayStarted;
    private String roomCode;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private static final int REQ_SCAN = 31;
    private float downX, downY;
    private long downAt;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        
        SpringStyle.install(this);
palette = Palette.of(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        getWindow().setStatusBarColor(palette.bg);
        getWindow().setNavigationBarColor(palette.bg);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
        build();
        String initial = getIntent() == null ? null : getIntent().getStringExtra("url");
        if (initial != null && !initial.isEmpty()) ip.setText(initial);
    }

    private void build() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(palette.bg);

        videoBox = new FrameLayout(this);
        video = new MjpegView(this);
        videoBox.addView(video, new FrameLayout.LayoutParams(-1, -1));
        videoBox.setVisibility(View.GONE);
        root.addView(videoBox, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(10), dp(8), dp(10), dp(8));
        top.setBackgroundColor(palette.surface);
        badge = new TrTextView(this);
        badge.setTextColor(palette.text);
        badge.setTextSize(12);
        top.addView(badge, new LinearLayout.LayoutParams(0, -2, 1));
        TextView floatBtn = new TrTextView(this);
        floatBtn.setText("小窗");
        floatBtn.setTextColor(palette.chipText);
        floatBtn.setTextSize(12);
        floatBtn.setPadding(dp(10), dp(6), dp(10), dp(6));
        floatBtn.setOnClickListener(v -> openOverlay());
        top.addView(floatBtn);
        TextView back = new TrTextView(this);
        back.setText("退出");
        back.setTextColor(palette.text);
        back.setTextSize(12);
        back.setPadding(dp(10), dp(6), dp(10), dp(6));
        back.setOnClickListener(v -> finish());
        top.addView(back);
        FrameLayout.LayoutParams tp = new FrameLayout.LayoutParams(-1, -2, Gravity.TOP);
        root.addView(top, tp);

        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.VERTICAL);
        bottom.setPadding(dp(12), dp(8), dp(12), dp(14));
        bottom.setBackgroundColor(palette.surface);
        tip = new TrTextView(this);
        tip.setTextColor(palette.textSub);
        tip.setTextSize(11);
        tip.setText("点击屏幕会显示点击位置；主持人授权后可远程点击/滑动。");
        bottom.addView(tip);
        FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        root.addView(bottom, bp);

        joinBox = new LinearLayout(this);
        joinBox.setOrientation(LinearLayout.VERTICAL);
        joinBox.setGravity(Gravity.CENTER);
        joinBox.setPadding(dp(24), dp(24), dp(24), dp(24));
        joinBox.setBackgroundColor(palette.bg);
        TextView title = new TrTextView(this);
        title.setText("加入共享房间");
        title.setTextColor(palette.text);
        title.setTextSize(22);
        title.setGravity(Gravity.CENTER);
        joinBox.addView(title);
        TextView hint = new TrTextView(this);
        hint.setText("同一 Wi-Fi 下输入共享端显示的地址；共享端可以是手机，也可以是电脑端「共享电脑屏幕」的地址。");
        hint.setTextColor(palette.textSub);
        hint.setTextSize(12);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, dp(8), 0, dp(12));
        joinBox.addView(hint);

        ip = new TrEditText(this);
        ip.setHint("共享端地址 / 完整链接");
        ip.setTextSize(15);
        ip.setSingleLine(true);
        ip.setTextColor(palette.text);
        ip.setHintTextColor(palette.textSub);
        ip.setBackground(Ui.strokeBg(this, palette.surfaceAlt, 10, palette.divider, 1));
        ip.setPadding(dp(12), 0, dp(12), 0);
        joinBox.addView(ip, new LinearLayout.LayoutParams(-1, dp(48)));

        pw = new TrEditText(this);
        pw.setHint("访问密码（公开房间留空）");
        pw.setTextSize(15);
        pw.setSingleLine(true);
        pw.setTextColor(palette.text);
        pw.setHintTextColor(palette.textSub);
        pw.setBackground(Ui.strokeBg(this, palette.surfaceAlt, 10, palette.divider, 1));
        pw.setPadding(dp(12), 0, dp(12), 0);
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(-1, dp(48));
        pp.topMargin = dp(10);
        joinBox.addView(pw, pp);

        joinBtn = Ui.button(this, palette, "连接观看", palette.primary, palette.onPrimary, 12);
        LinearLayout.LayoutParams jp = new LinearLayout.LayoutParams(-1, dp(48));
        jp.topMargin = dp(14);
        joinBox.addView(joinBtn, jp);
        joinBtn.setOnClickListener(v -> connect());

        TextView scanBtn = Ui.button(this, palette, "扫码加入（扫共享端二维码）", palette.surfaceAlt, palette.text, 12);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, dp(46));
        sp.topMargin = dp(10);
        joinBox.addView(scanBtn, sp);
        scanBtn.setOnClickListener(v -> openScanner());
        root.addView(joinBox, new FrameLayout.LayoutParams(-1, -1));

        video.setOnTouchListener((v, e) -> handleTouch(e));
        setContentView(root);
    }

    private void openScanner() {
        try {
            startActivityForResult(new Intent(this, ScannerActivity.class), REQ_SCAN);
        } catch (Throwable t) {
            toast("打不开扫码页：" + t.getMessage());
        }
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_SCAN || res != RESULT_OK || data == null) return;
        String text = data.getStringExtra(ScannerActivity.EXTRA_RESULT);
        if (text == null || text.trim().isEmpty()) return;
        String[] parsed = parseLink(text.trim());
        if (parsed == null) { toast("这个二维码不是共享屏幕的房间码"); return; }
        ip.setText(text.trim());
        if (parsed[2] != null && !parsed[2].isEmpty()) pw.setText(parsed[2]);
        connect();
    }

    /** 从二维码链接里取出 地址 / 房间号 / 密码；不是本站链接返回 null。 */
    private String[] parseLink(String text) {
        String t = text;
        if (!t.startsWith("http://") && !t.startsWith("https://")) {
            if (!t.matches("^(\\d{1,3}\\.){3}\\d{1,3}(:\\d+)?(/?$|/?\\?.*)") ) return null;
            t = "http://" + t;
        }
        try {
            Uri u = Uri.parse(t);
            String host = u.getHost();
            if (host == null || host.isEmpty()) return null;
            int port = u.getPort();
            String base = port > 0 ? "http://" + host + ":" + port : "http://" + host;
            return new String[]{base, u.getQueryParameter("room"), u.getQueryParameter("pw"),
                    port > 0 ? String.valueOf(port) : ""};
        } catch (Throwable e) {
            return null;
        }
    }

    private void connect() {
        String raw = ip.getText() == null ? "" : ip.getText().toString().trim();
        if (raw.isEmpty()) { toast("请输入共享端地址，或点「扫码加入」"); return; }
        String pwd = pw.getText() == null ? "" : pw.getText().toString().trim();
        // 粘贴完整链接时保留房间号和密码，别被 base() 截掉
        String[] parsed = parseLink(raw);
        if (parsed != null) {
            base = parsed[0];
            if (pwd.isEmpty() && parsed[2] != null) pwd = parsed[2];
        } else {
            base = HttpApi.base(raw);
        }
        final String pwd0 = pwd;
        joinBtn.setText("连接中…");
        io.execute(() -> {
            try {
                JSONObject o = joinAnyPort(base, pwd0);
                if (!o.optBoolean("ok")) {
                    String err = o.optString("error");
                    String msg = "password".equals(err) ? "访问密码不对，请核对共享端显示的密码"
                            : "pair".equals(err) ? "房间号不匹配"
                            : "对方拒绝了加入（房间可能已关闭）";
                    ui.post(() -> { toast(msg); joinBtn.setText("连接观看"); });
                    return;
                }
                token = o.optString("token");
                controlAllowed = o.optBoolean("control");
                shotAllowed = o.optBoolean("screenshot", true);
                recordAllowed = o.optBoolean("recording", false);
                roomCode = o.optString("room");
                ui.post(() -> enterRoom());
            } catch (Throwable t) {
                ui.post(() -> { toast("连接失败：" + t.getMessage()); joinBtn.setText("连接观看"); });
            }
        });
    }

    /** 地址里没写端口时，依次试 8088–8098：共享端口被占用时共享端会自动往后挪，跟着试才不会“连不上”。 */
    private JSONObject joinAnyPort(String b, String pwd) throws Exception {
        boolean hasPort = b.matches("^http://[^/:]+:\\d+$");
        if (hasPort) return HttpApi.join(b, Build.MODEL, pwd, true);
        Exception last = null;
        for (int port = 8088; port <= 8098; port++) {
            try {
                JSONObject o = HttpApi.join(b + ":" + port, Build.MODEL, pwd, true);
                if (o.optBoolean("ok") || "password".equals(o.optString("error"))) {
                    base = b + ":" + port;
                    return o;
                }
            } catch (Exception e) {
                last = e;
            }
        }
        if (last != null) throw last;
        throw new Exception("没有找到共享端口");
    }

    private void enterRoom() {
        joinBox.setVisibility(View.GONE);
        videoBox.setVisibility(View.VISIBLE);
        applySecure();
        video.start(base + "/stream?token=" + token);
        tip.setText(controlAllowed
                ? "已获得控制权限：点击或滑动会直接操作共享方屏幕。"
                : "只读观看：你的点击只会在共享方屏幕上显示位置，不会操作。");
        badge.setText(controlAllowed ? "可控 · " + (shotAllowed ? "可截屏" : "禁止截屏") : "只读 · 点击位置可见");
        ui.postDelayed(poll, 1200);
    }

    private final Runnable poll = new Runnable() {
        @Override public void run() {
            if (token == null) return;
            io.execute(() -> {
                try {
                    JSONObject o = HttpApi.get(base + "/state?token=" + token);
                    boolean c = o.optBoolean("control");
                    boolean s = o.optBoolean("screenshot", true);
                    boolean r = o.optBoolean("recording", false);
                    ui.post(() -> {
                        boolean changed = controlAllowed != c;
                        controlAllowed = c;
                        if (shotAllowed != s || recordAllowed != r) {
                            shotAllowed = s; recordAllowed = r; applySecure();
                        }
                        badge.setText(c ? "可控 · " + (s ? "可截屏" : "禁止截屏") : "只读 · 点击位置可见");
                        if (changed) {
                            tip.setText(c ? "已获得控制权限：点击或滑动会直接操作共享方屏幕。"
                                    : "只读观看：你的点击只会在共享方屏幕上显示位置，不会操作。");
                        }
                    });
                } catch (Throwable ignored) {}
            });
            ui.postDelayed(this, 1200);
        }
    };

    private void applySecure() {
        if (!shotAllowed || !recordAllowed) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
            if (tip != null) tip.post(() -> tip.setText("当前房间禁止截屏/录屏（仅对 App 观看端生效）。"));
        } else {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        }
    }

    private boolean handleTouch(MotionEvent e) {
        if (token == null) return false;
        if (e.getAction() == MotionEvent.ACTION_DOWN) {
            downX = e.getX(); downY = e.getY(); downAt = System.currentTimeMillis();
            return true;
        }
        if (e.getAction() == MotionEvent.ACTION_UP) {
            RectF r = video.imageRect();
            if (r.width() <= 1 || r.height() <= 1) return true;
            if (downX < r.left || downX > r.right || downY < r.top || downY > r.bottom) return true;
            float nx = (downX - r.left) / r.width();
            float ny = (downY - r.top) / r.height();
            float ex = e.getX(), ey = e.getY();
            if (ex < r.left || ex > r.right || ey < r.top || ey > r.bottom) { ex = downX; ey = downY; }
            float nx2 = (ex - r.left) / r.width();
            float ny2 = (ey - r.top) / r.height();
            try {
                String body = "token=" + token + "&x=" + nx + "&y=" + ny
                        + "&x2=" + nx2 + "&y2=" + ny2;
                if (controlAllowed) {
                    boolean swipe = Math.abs(ex - downX) > dp(18) || Math.abs(ey - downY) > dp(18);
                    body += "&action=" + (swipe ? "swipe" : "tap");
                    HttpApi.post(base + "/control", body);
                } else {
                    body += "&action=pointer";
                    HttpApi.post(base + "/pointer", body);
                }
            } catch (Throwable ignored) {}
            return true;
        }
        return true;
    }

    private void openOverlay() {
        if (token == null || base == null) { toast("请先连接房间"); return; }
        if (Build.VERSION.SDK_INT >= 23 && !android.provider.Settings.canDrawOverlays(this)) {
            toast("请先授予悬浮窗权限，再点小窗");
            try {
                startActivity(new android.content.Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        android.net.Uri.parse("package:" + getPackageName())));
            } catch (Throwable ignored) {}
            return;
        }
        overlayStarted = true;
        OverlayViewerService.start(this, base, token, !shotAllowed || !recordAllowed, roomCode);
        toast("小窗已开启；可拖动、右下角缩放，退出应用后仍会显示");
    }

    private void toast(String s) { Tr.toast(this, s, Toast.LENGTH_SHORT).show(); }
    private int dp(float v) { return Ui.dp(this, v); }

    @Override protected void onDestroy() {
        ui.removeCallbacksAndMessages(null);
        if (video != null) video.stop();
        if (base != null && token != null && !overlayStarted) {
            final String b = base, t = token;
            try { io.execute(() -> { try { HttpApi.post(b + "/leave", "token=" + t); } catch (Throwable ignored) {} }); }
            catch (Throwable ignored) {}
        }
        io.shutdown();
        super.onDestroy();
    }
}
