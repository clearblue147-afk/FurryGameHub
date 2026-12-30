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

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/** 用相机拍照或从相册选图识别二维码；识别到链接后可在应用内打开。 */
public class QrScanActivity extends Activity {
    private static final int CAMERA = 1001;
    private static final int ALBUM = 1002;
    private Palette p;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try { setTheme(android.R.style.Theme_DeviceDefault_Light_NoActionBar); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "QrScanActivity"); }
        p = Palette.of(this);
        FrameLayout page = new FrameLayout(this);
        if (!SpringStyle.paintPaper(this, page)) page.setBackgroundColor(p.bg);
        if (GlassStyle.on(this)) {
            page.addView(new GlassWallpaperView(this, com.clearblue.furrygamehub.wallpaper.WallpaperStore.resolve(this)),
                    new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT));
            page.addView(new GlassSheenView(this),
                    new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT));
        }
        LinearLayout root = Ui.col(this);
        root.setPadding(Ui.dp(this, 18), Ui.dp(this, 24), Ui.dp(this, 18), Ui.dp(this, 18));

        TextView back = Ui.tv(this, "‹ 返回", 13, p.primary, true);
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        root.addView(back);
        root.addView(Ui.spacer(this, 16));
        root.addView(Ui.tv(this, "扫描二维码", 25, p.text, true));
        root.addView(Ui.tv(this, "用相机拍一张，或从相册选择二维码图片；识别后可直接打开链接。", 12.5f, p.textSub));
        root.addView(Ui.spacer(this, 18));

        root.addView(btn("拍照识别", p.primary, new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    Intent i = new Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE);
                    startActivityForResult(i, CAMERA);
                } catch (Throwable t) {
                    Toast.makeText(QrScanActivity.this, "没有可用的相机", Toast.LENGTH_SHORT).show();
                }
            }
        }));
        root.addView(btn("从相册选择", p.text, new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(Intent.ACTION_GET_CONTENT);
                i.setType("image/*");
                startActivityForResult(Intent.createChooser(i, "选择二维码图片"), ALBUM);
            }
        }));
        root.addView(Ui.spacer(this, 12));
        root.addView(Ui.tv(this, "只在识别时读取这一张图片，不保存、不上传。", 11.5f, p.textSub));

        page.addView(root, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        GlassPages.legibleTree(this, p, page);
        setContentView(page);
    }

    private TextView btn(String text, int color, View.OnClickListener l) {
        TextView t = Ui.tv(this, text, 15, color, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
        t.setBackground(Ui.bg(this, p.surfaceAlt, 14));
        t.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, 10);
        t.setLayoutParams(lp);
        return t;
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null) return;
        Bitmap bmp = null;
        try {
            if (req == CAMERA) {
                Object o = data.getExtras() == null ? null : data.getExtras().get("data");
                if (o instanceof Bitmap) bmp = (Bitmap) o;
            } else if (req == ALBUM) {
                Uri u = data.getData();
                if (u != null) {
                    java.io.InputStream in = getContentResolver().openInputStream(u);
                    bmp = BitmapFactory.decodeStream(in);
                    if (in != null) in.close();
                }
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "QrScanActivity"); }
        String text = QrDecode.from(bmp);
        if (text == null || text.length() == 0) {
            Toast.makeText(this, "没有识别到二维码，换一张更清晰的照片试试", Toast.LENGTH_LONG).show();
            return;
        }
        final String result = text;
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, "识别结果"));
        body.addView(Sheet.note(this, p, result));
        final android.app.Dialog[] holder = new android.app.Dialog[1];
        /* 合集二维码：扫到 furrygamehub://col/<合集号> 直接开那条合集 */
        if (result.startsWith("furrygamehub://col/")) {
            final String cuid = result.substring("furrygamehub://col/".length()).trim();
            if (cuid.length() > 0) {
                LinearLayout openCol = Sheet.row(this, p, "打开这条合集", null, p.primary);
                openCol.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        if (holder[0] != null) holder[0].dismiss();
                        com.clearblue.furrygamehub.page.ColActivity.openCode(QrScanActivity.this, cuid);
                        finish();
                    }
                });
                body.addView(openCol);
            }
        }
        /* 名片二维码：扫到 furrygamehub://card/<ID> 直接开名片，不用再回「用户」页手输 */
        if (result.startsWith("furrygamehub://card/")) {
            final String cid = result.substring("furrygamehub://card/".length()).trim();
            if (cid.length() > 0) {
                LinearLayout openCard = Sheet.row(this, p, "打开这张名片", null, p.primary);
                openCard.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        if (holder[0] != null) holder[0].dismiss();
                        CloudCardActivity.open(QrScanActivity.this, cid);
                        finish();
                    }
                });
                body.addView(openCard);
            }
        }
        if (result.startsWith("http://") || result.startsWith("https://")) {
            LinearLayout open = Sheet.row(this, p, "在应用内打开", null, p.primary);
            open.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (holder[0] != null) holder[0].dismiss();
                    WebSheet.openSingle(QrScanActivity.this, p, "扫码结果", result);
                }
            });
            body.addView(open);
        }
        LinearLayout copy = Sheet.row(this, p, "复制内容", null, p.text);
        copy.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Plugins.copyToClipboard(QrScanActivity.this, result, R.string.link_copied);
                if (holder[0] != null) holder[0].dismiss();
            }
        });
        body.addView(copy);
        LinearLayout close = Sheet.row(this, p, "关闭", null, p.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (holder[0] != null) holder[0].dismiss(); }
        });
        body.addView(close);
        holder[0] = Sheet.show(this, p, body);
    }
}
