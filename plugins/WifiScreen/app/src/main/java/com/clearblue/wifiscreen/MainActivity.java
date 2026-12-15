package com.clearblue.wifiscreen;

import android.Manifest;
import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

public class MainActivity extends Activity {
    private static final int REQ_CAPTURE = 101;
    private static final int REQ_NOTIFY = 102;
    private Palette p;
    private EditText password;
    private Switch allowAll, allowRecord, allowShot;
    private TextView status, viewerCount, urlView, accessStatus, overlayStatus;
    private ImageView qr;
    private LinearLayout viewersBox;
    private TextView startBtn, stopBtn;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean lastRunning;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        
        SpringStyle.install(this);
if (LocaleHelper.applyIntent(this, getIntent())) { recreate(); return; }
        p = Palette.of(this);
        getWindow().setStatusBarColor(p.bg);
        getWindow().setNavigationBarColor(p.bg);
        if (Build.VERSION.SDK_INT >= 23) {
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        }
        buildUi();
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIFY);
        }
        handler.post(refresh);
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(p.bg);
        LinearLayout root = Ui.col(this);
        Ui.pad(root, this, 16, 18, 16, 24);
        scroll.addView(root, new ScrollView.LayoutParams(-1, -2));

        TextView title = Ui.tv(this, "WIFI 共享屏幕", 24, p.text, true);
        root.addView(title);
        TextView sub = Ui.tv(this, "同一局域网共享屏幕 · 浏览器只读 · App 可控", 12, p.textSub, false);
        sub.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 14));
        root.addView(sub);

        LinearLayout card = card();
        root.addView(card);
        card.addView(Ui.tv(this, "房间设置", 15, p.text, true));
        card.addView(Ui.spacer(this, 10));
        card.addView(Ui.tv(this, "留空即公开房间；填写后为密码房间。二维码会带上房间号和密码。", 11, p.textSub, false));
        password = new TrEditText(this);
        password.setHint("访问密码（可留空）");
        password.setTextSize(14);
        password.setSingleLine(true);
        password.setTextColor(p.text);
        password.setHintTextColor(p.textSub);
        password.setBackground(Ui.strokeBg(this, p.surfaceAlt, 10, p.divider, 1));
        password.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 12), 0);
        password.setMinHeight(Ui.dp(this, 46));
        card.addView(password, new LinearLayout.LayoutParams(-1, Ui.dp(this, 48)));
        card.addView(Ui.spacer(this, 10));

        allowAll = check("房间内所有 App / 电脑端观看者都可以控制屏幕（浏览器除外）");
        allowAll.setChecked(false);
        allowAll.setOnCheckedChangeListener((b, on) -> {
            ShareService s = ShareService.get();
            if (s != null) s.setAllControl(on);
        });
        card.addView(allowAll);
        allowRecord = check("允许录制本次共享（不开启时 App 观看端禁止常规录屏）");
        card.addView(allowRecord);
        allowShot = check("允许截屏（不开启时 App 观看端禁止常规截屏）");
        card.addView(allowShot);

        card.addView(Ui.spacer(this, 12));
        LinearLayout row = Ui.row(this);
        startBtn = Ui.button(this, p, "开始共享", p.primary, p.onPrimary, 12);
        startBtn.setOnClickListener(v -> requestStart());
        row.addView(startBtn, new LinearLayout.LayoutParams(0, Ui.dp(this, 48), 1));
        TextView join = Ui.button(this, p, "加入房间", p.surfaceAlt, p.text, 12);
        join.setOnClickListener(v -> startActivity(new Intent(this, ViewerActivity.class)));
        LinearLayout.LayoutParams jp = new LinearLayout.LayoutParams(0, Ui.dp(this, 48), 1);
        jp.leftMargin = Ui.dp(this, 8);
        row.addView(join, jp);
        card.addView(row);
        TextView diag = Ui.button(this, p, "网络自检（连不上时先看这里）", p.surfaceAlt, p.text, 12);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1, Ui.dp(this, 44));
        dlp.topMargin = Ui.dp(this, 8);
        card.addView(diag, dlp);
        diag.setOnClickListener(v -> {
            String ip = NetInfo.localIp(this);
            StringBuilder sb = new StringBuilder();
            if (ip == null || ip.length() == 0 || ip.startsWith("127.")) {
                sb.append("没有拿到局域网 IPv4 地址。先确认手机连着 WiFi，而不是只开了移动数据。\n");
            } else {
                sb.append("本机局域网 IP：").append(ip).append("\n")
                        .append("二维码和连接地址都使用这个 IP；换了 WiFi 会变。\n");
            }
            sb.append("\n对方连不上时按顺序查：\n")
                    .append("1. 两台设备是否在同一个 WiFi/路由器下；\n")
                    .append("2. 路由器是否开了 AP 隔离或访客网络隔离；\n")
                    .append("3. 电脑防火墙是否拦截了本机端口；\n")
                    .append("4. 共享端是否还在前台运行，通知是否被系统清掉。\n")
                    .append("\n浏览器端只读；想控制屏幕要用 App 观看端。");
            new android.app.AlertDialog.Builder(this)
                    .setTitle("网络自检")
                    .setMessage(sb.toString())
                    .setPositiveButton("知道了", null)
                    .show();
        });

        LinearLayout perm = card();
        root.addView(perm);
        perm.addView(Ui.tv(this, "必要授权", 15, p.text, true));
        accessStatus = Ui.tv(this, "", 12, p.textSub, false);
        overlayStatus = Ui.tv(this, "", 12, p.textSub, false);
        perm.addView(accessStatus);
        perm.addView(overlayStatus);
        perm.addView(Ui.spacer(this, 8));
        LinearLayout prow = Ui.row(this);
        TextView acc = Ui.button(this, p, "无障碍控制授权", p.surfaceAlt, p.text, 10);
        acc.setOnClickListener(v -> {
            try { startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); }
            catch (Throwable t) { toast("无法打开无障碍设置"); }
        });
        prow.addView(acc, new LinearLayout.LayoutParams(0, Ui.dp(this, 42), 1));
        TextView ov = Ui.button(this, p, "悬浮点击授权", p.surfaceAlt, p.text, 10);
        ov.setOnClickListener(v -> requestOverlay());
        LinearLayout.LayoutParams op = new LinearLayout.LayoutParams(0, Ui.dp(this, 42), 1);
        op.leftMargin = Ui.dp(this, 8);
        prow.addView(ov, op);
        perm.addView(prow);

        LinearLayout live = card();
        root.addView(live);
        live.addView(Ui.tv(this, "共享房间", 15, p.text, true));
        status = Ui.tv(this, "未开始共享", 13, p.textSub, false);
        status.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
        live.addView(status);
        urlView = Ui.tv(this, "", 11, p.textSub, false);
        urlView.setTextIsSelectable(true);
        live.addView(urlView);
        qr = new ImageView(this);
        qr.setAdjustViewBounds(true);
        qr.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams qp = new LinearLayout.LayoutParams(Ui.dp(this, 190), Ui.dp(this, 190));
        qp.gravity = Gravity.CENTER_HORIZONTAL;
        qp.topMargin = Ui.dp(this, 10);
        live.addView(qr, qp);
        LinearLayout lrow = Ui.row(this);
        TextView open = Ui.button(this, p, "浏览器打开", p.primary, p.onPrimary, 10);
        open.setOnClickListener(v -> openWatch());
        lrow.addView(open, new LinearLayout.LayoutParams(0, Ui.dp(this, 42), 1));
        TextView copy = Ui.button(this, p, "复制链接", p.surfaceAlt, p.text, 10);
        copy.setOnClickListener(v -> copyWatch());
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, Ui.dp(this, 42), 1);
        cp.leftMargin = Ui.dp(this, 8);
        lrow.addView(copy, cp);
        live.addView(lrow);
        TextView hint = Ui.tv(this, "浏览器端只读，不能控制或接收点击；App 观看端才支持授权控制。", 11, p.textSub, false);
        hint.setPadding(0, Ui.dp(this, 8), 0, 0);
        live.addView(hint);

        LinearLayout vs = card();
        root.addView(vs);
        LinearLayout vh = Ui.row(this);
        vh.addView(Ui.tv(this, "观看者", 15, p.text, true), new LinearLayout.LayoutParams(0, -2, 1));
        viewerCount = Ui.tv(this, "0 人", 12, p.textSub, false);
        vh.addView(viewerCount);
        vs.addView(vh);
        vs.addView(Ui.tv(this, "勾选某位观看者后，他才能在 App 内控制屏幕；未勾选只能看和显示点击位置。", 11, p.textSub, false));
        viewersBox = Ui.col(this);
        viewersBox.setPadding(0, Ui.dp(this, 8), 0, 0);
        vs.addView(viewersBox);
        vs.addView(Ui.tv(this, "提示：控制需要共享端开启无障碍服务；点击位置需要悬浮窗权限。", 11, p.textSub, false));

        stopBtn = Ui.button(this, p, "停止共享", p.danger, 0xFFFFFFFF, 12);
        stopBtn.setOnClickListener(v -> stopSharing());
        root.addView(stopBtn, new LinearLayout.LayoutParams(-1, Ui.dp(this, 48)));
        stopBtn.setVisibility(View.GONE);

        setContentView(scroll);
    }

    private LinearLayout card() {
        LinearLayout l = Ui.col(this);
        l.setBackground(Ui.bg(this, p.surface, 16));
        Ui.pad(l, this, 14, 14, 14, 14);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = Ui.dp(this, 12);
        l.setLayoutParams(lp);
        return l;
    }

    private Switch check(String text) {
        Switch s = new TrSwitch(this);
        s.setText(text);
        s.setTextSize(12);
        s.setTextColor(p.text);
        s.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
        return s;
    }

    private void requestStart() {
        if (ShareService.isRunning()) return;
        MediaProjectionManager mpm = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
        startActivityForResult(mpm.createScreenCaptureIntent(), REQ_CAPTURE);
    }

    @Override protected void onActivityResult(int req, int result, Intent data) {
        super.onActivityResult(req, result, data);
        if (req == REQ_CAPTURE) {
            if (result != RESULT_OK || data == null) { toast("没有获得屏幕共享授权"); return; }
            String pw = password.getText() == null ? "" : password.getText().toString().trim();
            ShareService.start(this, result, data, pw, allowRecord.isChecked(), allowShot.isChecked(), allowAll.isChecked());
            handler.postDelayed(refresh, 400);
        }
    }

    private void stopSharing() {
        try {
            Intent i = new Intent(this, ShareService.class).setAction(ShareService.ACTION_STOP);
            startService(i);
        } catch (Throwable ignored) {}
        toast("已停止共享");
        handler.postDelayed(refresh, 500);
    }

    private Runnable refresh = new Runnable() {
        @Override public void run() {
            ShareService s = ShareService.get();
            boolean running = s != null && ShareService.isRunning();
            if (lastRunning != running) {
                lastRunning = running;
                password.setEnabled(!running);
                allowRecord.setEnabled(!running);
                allowShot.setEnabled(!running);
                startBtn.setVisibility(running ? View.GONE : View.VISIBLE);
                stopBtn.setVisibility(running ? View.VISIBLE : View.GONE);
            }
            accessStatus.setText(ControlAccessibilityService.ready()
                    ? "无障碍控制：已开启" : "无障碍控制：未开启（观看者无法操作）");
            accessStatus.setTextColor(ControlAccessibilityService.ready() ? p.primary : p.warn);
            boolean overlay = Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(MainActivity.this);
            overlayStatus.setText(overlay ? "悬浮点击指示：已授权" : "悬浮点击指示：未授权（观看者点击不会显示）");
            overlayStatus.setTextColor(overlay ? p.primary : p.warn);
            if (running) {
                String url = s.watchUrl();
                status.setText("正在共享 · 房间 " + s.roomCode() + " · " + s.appViewerCount() + " 人观看");
                urlView.setText(url);
                if (qr.getDrawable() == null) {
                    Bitmap bmp = QrCode.make(url, 512);
                    if (bmp != null) qr.setImageBitmap(bmp);
                }
                viewerCount.setText(s.appViewerCount() + " 人");
                rebuildViewers(s);
            } else {
                status.setText("未开始共享");
                urlView.setText("");
                qr.setImageDrawable(null);
                viewerCount.setText("0 人");
                viewersBox.removeAllViews();
            }
            handler.postDelayed(this, 700);
        }
    };

    private void rebuildViewers(ShareService s) {
        List<ShareService.Viewer> list = s.viewerList();
        viewersBox.removeAllViews();
        if (list.isEmpty()) {
            viewersBox.addView(Ui.tv(this, "还没有 App 观看者", 12, p.textSub, false));
            return;
        }
        for (ShareService.Viewer v : list) {
            LinearLayout row = Ui.row(this);
            View dot = new View(this);
            dot.setBackground(Ui.circle(this, v.color));
            row.addView(dot, new LinearLayout.LayoutParams(Ui.dp(this, 10), Ui.dp(this, 10)));
            TextView name = Ui.tv(this, v.name + (v.app ? "" : "（浏览器）"), 12, p.text, false);
            name.setPadding(Ui.dp(this, 8), 0, 0, 0);
            row.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
            if (v.app) {
                CheckBox cb = new TrCheckBox(this);
                cb.setText("允许控制");
                cb.setTextSize(11);
                cb.setTextColor(p.textSub);
                cb.setChecked(s.controlAllowed(v.id));
                cb.setOnCheckedChangeListener((b, on) -> s.setControl(v.id, on));
                row.addView(cb);
            } else {
                row.addView(Ui.tv(this, "浏览器只读", 11, p.textSub, false));
            }
            viewersBox.addView(row);
        }
    }

    private void openWatch() {
        ShareService s = ShareService.get();
        if (s == null || !ShareService.isRunning()) { toast("请先开始共享"); return; }
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(s.watchUrl()))); }
        catch (Throwable t) { toast("没有可用的浏览器"); }
    }

    private void copyWatch() {
        ShareService s = ShareService.get();
        if (s == null || !ShareService.isRunning()) { toast("请先开始共享"); return; }
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("WIFI共享屏幕", s.watchUrl()));
        toast("链接已复制");
    }

    private void requestOverlay() {
        if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(this)) {
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName())));
            } catch (Throwable t) { toast("无法打开悬浮窗设置"); }
        } else {
            toast("悬浮窗权限已授权");
        }
    }

    private void toast(String s) { Tr.toast(this, s, Toast.LENGTH_SHORT).show(); }

    @Override protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
