package com.clearblue.furrygamehub.ui;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.Manifest;
import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * 扫一扫。
 *
 * 以前只有「拍一张 / 相册选一张」：系统相机回来的常常是缩略图，糊得认不出码，
 * 用户会以为这功能坏了。现在默认进页面就开实况预览（{@link CameraScanView}），
 * 对上焦、码进框就自己跳；相册留作兜底（图已经在手机里的情况），相机被占用或没权限时也能用。
 */
public class QrScanActivity extends Activity {
    private static final int ALBUM = 1002;
    private static final int REQ_CAMERA = 2001;

    private Palette p;
    private CameraScanView scanner;
    private boolean resultOpen;

    /** 从别处（个人页、名片页、桌面快捷方式）打开扫一扫，统一走这里。 */
    public static void open(Activity from) {
        try { from.startActivity(new Intent(from, QrScanActivity.class)); }
        catch (Throwable t) { Err.silent(t, "QrScanActivity.open"); }
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try { setTheme(android.R.style.Theme_DeviceDefault_Light_NoActionBar); }
        catch (Throwable ignored) { Err.silent(ignored, "QrScanActivity"); }
        p = Palette.of(this);
        rebuild();
    }

    private void rebuild() {
        FrameLayout host = new FrameLayout(this);
        host.setBackgroundColor(0xFF101314);

        boolean cam = hasCamera();
        boolean granted = cam && (Build.VERSION.SDK_INT < 23
                || checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED);

        if (granted) {
            scanner = new CameraScanView(this, p, new CameraScanView.Listener() {
                @Override public void onCode(String text) { showResult(text); }

                @Override public void onCameraFail(String why) {
                    /* 相机起不来不该把页面卡在黑屏：提示一句，相册按钮就在顶上 */
                    if (resultOpen) return;
                    Toast.makeText(QrScanActivity.this, why, Toast.LENGTH_LONG).show();
                }
            });
            host.addView(scanner, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        } else {
            LinearLayout col = Ui.col(this);
            col.setGravity(Gravity.CENTER);
            col.setPadding(Ui.dp(this, 26), Ui.dp(this, 26), Ui.dp(this, 26), Ui.dp(this, 26));
            TextView head = Ui.tv(this, cam
                            ? L10n.tr(this, "还没开相机权限", "還沒開相機權限", "Camera not granted")
                            : L10n.tr(this, "这台设备没有相机", "這台裝置沒有相機", "No camera here"),
                    20, 0xFFFFFFFF, true);
            head.setGravity(Gravity.CENTER);
            col.addView(head);
            TextView note = Ui.tv(this, L10n.tr(this,
                            "扫一扫要用相机。也可以直接从相册选一张二维码图片。",
                            "掃一掃要用相機。也可以直接從相簿選一張二維碼圖片。",
                            "Scanning needs the camera. You can also pick a QR image from the gallery."),
                    12.5f, 0xFFBFC7C9);
            note.setGravity(Gravity.CENTER);
            note.setPadding(0, Ui.dp(this, 8), 0, 0);
            col.addView(note);
            col.addView(Ui.spacer(this, 16));
            if (cam) {
                col.addView(roundBtn(L10n.tr(this, "去开启相机权限", "去開啟相機權限", "Grant camera"), true,
                        new View.OnClickListener() {
                            @Override public void onClick(View v) { askCamera(); }
                        }));
                col.addView(Ui.spacer(this, 8));
            }
            col.addView(roundBtn(L10n.tr(this, "从相册选图", "從相簿選圖", "Pick from gallery"), !cam,
                    new View.OnClickListener() {
                        @Override public void onClick(View v) { pickAlbum(); }
                    }));
            host.addView(col, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.CENTER));
        }

        /* 顶部一条：返回 + 标题 + 相册（压在预览上，半透明底，不抢画面） */
        LinearLayout bar = Ui.row(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(Ui.dp(this, 10) + SystemBars.left(), Ui.dp(this, 10) + SystemBars.top(),
                Ui.dp(this, 10) + SystemBars.right(), Ui.dp(this, 10));
        bar.setBackgroundColor(0x66000000);
        TextView back = Ui.tv(this, "‹ " + L10n.tr(this, "返回", "返回", "Back"), 13.5f, 0xFFFFFFFF, true);
        back.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 6));
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        bar.addView(back);
        TextView title = Ui.tv(this, L10n.tr(this, "扫一扫", "掃一掃", "Scan"), 15, 0xFFFFFFFF, true);
        title.setPadding(Ui.dp(this, 6), 0, 0, 0);
        bar.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView album = Ui.tv(this, L10n.tr(this, "相册", "相簿", "Album"), 13, 0xFFFFFFFF, true);
        album.setPadding(Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6));
        album.setBackground(Ui.bg(this, 0x33FFFFFF, 12));
        album.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { pickAlbum(); }
        });
        bar.addView(album);
        host.addView(bar, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP));
        TextView manual = Ui.tv(this, L10n.tr(this, "码看不清？手动输入", "碼看不清？手動輸入",
                "Code unreadable? Type it"), 12.5f, 0xFFFFFFFF, true);
        manual.setGravity(Gravity.CENTER);
        manual.setPadding(Ui.dp(this, 14), Ui.dp(this, 9), Ui.dp(this, 14), Ui.dp(this, 9));
        manual.setBackground(Ui.bg(this, 0x33FFFFFF, 14));
        manual.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { CodeInputActivity.open(QrScanActivity.this); }
        });
        FrameLayout.LayoutParams mlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        mlp.bottomMargin = Ui.dp(this, 150) + SystemBars.bottom();
        host.addView(manual, mlp);

        setContentView(host);

        if (cam && !granted) askCamera();
    }

    private boolean hasCamera() {
        try {
            PackageManager pm = getPackageManager();
            /* 前摄、外接相机也算：只要系统报有任意一路相机就放进来，别只认后摄 */
            return pm.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY);
        } catch (Throwable t) {
            return false;
        }
    }

    private void askCamera() {
        if (Build.VERSION.SDK_INT >= 23) {
            try {
                requestPermissions(new String[]{Manifest.permission.CAMERA}, REQ_CAMERA);
                return;
            } catch (Throwable t) { Err.silent(t, "QrScanActivity.ask"); }
        }
        rebuild();
    }

    @Override public void onRequestPermissionsResult(int req, String[] perms, int[] res) {
        super.onRequestPermissionsResult(req, perms, res);
        if (req != REQ_CAMERA) return;
        boolean granted = res != null && res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED;
        if (!granted) {
            Toast.makeText(this, L10n.tr(this, "没给相机权限，可以先用相册识别",
                    "沒給相機權限，可以先用相簿識別",
                    "No camera permission; the gallery still works"), Toast.LENGTH_LONG).show();
        }
        rebuild();
    }

    private void pickAlbum() {
        try {
            Intent i = new Intent(Intent.ACTION_GET_CONTENT);
            i.setType("image/*");
            startActivityForResult(Intent.createChooser(i,
                    L10n.tr(this, "选择二维码图片", "選擇二維碼圖片", "Pick a QR image")), ALBUM);
        } catch (Throwable t) {
            Toast.makeText(this, L10n.tr(this, "没有可用的相册", "沒有可用的相簿", "No gallery app"),
                    Toast.LENGTH_SHORT).show();
        }
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != ALBUM || res != RESULT_OK || data == null) return;
        Bitmap bmp = null;
        try {
            Uri u = data.getData();
            if (u != null) {
                /* 先只读尺寸、再按 2 的幂降采样：直接 decode 一张 4000px 的图，
                   在低端机上就是一次几十 MB 的分配，扫码不该为了认一张图把内存打满。 */
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inJustDecodeBounds = true;
                java.io.InputStream in = getContentResolver().openInputStream(u);
                BitmapFactory.decodeStream(in, null, o);
                if (in != null) in.close();
                int sample = 1;
                int max = Math.max(o.outWidth, o.outHeight);
                while (max / sample > 1600) sample *= 2;
                BitmapFactory.Options o2 = new BitmapFactory.Options();
                o2.inSampleSize = sample;
                in = getContentResolver().openInputStream(u);
                bmp = BitmapFactory.decodeStream(in, null, o2);
                if (in != null) in.close();
            }
        } catch (Throwable ignored) { Err.silent(ignored, "QrScanActivity.album"); }
        String text = QrDecode.from(bmp);
        if (text == null || text.length() == 0) {
            Toast.makeText(this, L10n.tr(this, "没有识别到二维码，换一张更清晰的图片试试",
                    "沒有識別到二維碼，換一張更清晰的圖片試試",
                    "No QR found; try a sharper image"), Toast.LENGTH_LONG).show();
            return;
        }
        showResult(text);
    }

    private TextView roundBtn(String s, boolean primary, View.OnClickListener l) {
        TextView t = Ui.tv(this, s, 14.5f, primary ? 0xFF0E1412 : 0xFFFFFFFF, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(Ui.dp(this, 18), Ui.dp(this, 13), Ui.dp(this, 18), Ui.dp(this, 13));
        t.setBackground(Ui.bg(this, primary ? 0xFF5FE0A8 : 0x33FFFFFF, 14));
        t.setOnClickListener(l);
        t.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return t;
    }

    @Override protected void onResume() {
        super.onResume();
        resultOpen = false;
        if (scanner != null) scanner.resumeScanning();
    }

    @Override protected void onPause() {
        super.onPause();
        if (scanner != null) scanner.stop();
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        if (scanner != null) scanner.release();
    }

    /** 识别结果：统一交给 DeepParse 判断类型，这里只摆按钮。 */
    private void showResult(String result) {
        if (result == null || result.length() == 0) return;
        resultOpen = true;
        if (scanner != null) scanner.stop();
        final DeepParse dp = DeepParse.of(result);
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, L10n.tr(this, "识别结果", "識別結果", "Result")));
        body.addView(Sheet.note(this, p, dp.describe(this)));
        body.addView(Sheet.note(this, p, result));
        final Dialog[] holder = new Dialog[1];
        if (dp.kind == DeepParse.COL) {
            body.addView(action(L10n.tr(this, "打开这条合集", "打開這條合集", "Open this collection"), true,
                    new Runnable() {
                        @Override public void run() {
                            ColActivity.openCode(QrScanActivity.this, dp.value);
                            finish();
                        }
                    }, holder));
        } else if (dp.kind == DeepParse.CARD) {
            body.addView(action(L10n.tr(this, "打开这张名片", "打開這張名片", "Open this card"), true,
                    new Runnable() {
                        @Override public void run() {
                            CloudCardActivity.open(QrScanActivity.this, dp.value);
                            finish();
                        }
                    }, holder));
        } else if (dp.kind == DeepParse.WEB) {
            body.addView(action(L10n.tr(this, "在应用内打开", "在應用內打開", "Open in app"), true,
                    new Runnable() {
                        @Override public void run() {
                            WebSheet.openSingle(QrScanActivity.this, p,
                                    L10n.tr(QrScanActivity.this, "扫码结果", "掃碼結果", "Scan result"), dp.value);
                        }
                    }, holder));
        } else if (dp.kind == DeepParse.APP) {
            body.addView(action(L10n.tr(this, "在软件里打开", "在軟體裡打開", "Open in app"), true,
                    new Runnable() {
                        @Override public void run() { dp.open(QrScanActivity.this); finish(); }
                    }, holder));
        }
        body.addView(action(L10n.tr(this, "复制内容", "複製內容", "Copy"), false, new Runnable() {
            @Override public void run() {
                Plugins.copyToClipboard(QrScanActivity.this, result, R.string.link_copied);
            }
        }, holder));
        body.addView(action(L10n.tr(this, "继续扫", "繼續掃", "Scan again"), false, new Runnable() {
            @Override public void run() {
                resultOpen = false;
                if (scanner != null) scanner.resumeScanning();
            }
        }, holder));
        body.addView(action(L10n.tr(this, "关闭", "關閉", "Close"), false, null, holder));
        holder[0] = Sheet.show(this, p, body);
    }

    private LinearLayout action(String label, boolean primary, final Runnable then,
                                final Dialog[] holder) {
        LinearLayout row = Sheet.row(this, p, label, null, primary ? p.primary : p.text);
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
                if (then != null) then.run();
            }
        });
        return row;
    }
}
