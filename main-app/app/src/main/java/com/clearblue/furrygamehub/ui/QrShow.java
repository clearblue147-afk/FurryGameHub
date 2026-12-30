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
import android.app.Dialog;
import android.graphics.Bitmap;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;

/**
 * 把链接生成二维码，方便另一台设备直接扫码打开；不调用相机。
 *
 * 第二版加了「保存图片 / 分享图片」：只有码没有图的时候，想发到微信里只能让对方再扫屏幕，
 * 截屏还会把周围界面一起截进去。给了 id 就顺带把 PNG 写进缓存、走系统分享。
 */
public final class QrShow {
    private QrShow() {}

    public static void show(final Activity a, final Palette p, String title, final String url) {
        show(a, p, title, url, null);
    }

    /** @param id 存图用的文件名主干（合集号/名片 ID），传 null 只给复制链接 */
    public static void show(final Activity a, final Palette p, String title, final String url, final String id) {
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, title == null ? "二维码" : title));
        Bitmap bmp = QrCode.make(url, 560);
        if (bmp == null) {
            body.addView(Sheet.note(a, p, "这条链接无法生成二维码。"));
        } else {
            ImageView iv = new ImageView(a);
            iv.setImageBitmap(bmp);
            iv.setAdjustViewBounds(true);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            LinearLayout wrap = new LinearLayout(a);
            wrap.setGravity(Gravity.CENTER);
            wrap.setPadding(Ui.dp(a, 6), Ui.dp(a, 8), Ui.dp(a, 6), Ui.dp(a, 8));
            wrap.setBackground(Ui.bg(a, 0xFFFFFFFF, 14));
            wrap.addView(iv, new LinearLayout.LayoutParams(Ui.dp(a, 230), Ui.dp(a, 230)));
            body.addView(wrap);
        }
        body.addView(Sheet.note(a, p, url));
        final Dialog[] holder = new Dialog[1];
        final TextView out = Ui.tv(a, "", 11.5f, p.textSub);
        if (id != null && id.length() > 0) {
            final File f = QrShare.savePng(a, id, url);
            LinearLayout save = Sheet.row(a, p, "保存图片", null, p.text);
            save.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (f == null) { out.setText("保存失败：这台手机的存储暂时不可写。"); return; }
                    out.setText("已写入应用缓存：" + f.getAbsolutePath());
                }
            });
            body.addView(save);
            LinearLayout sh = Sheet.row(a, p, "分享图片", null, p.text);
            sh.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (!QrShare.share(a, f, url, "分享二维码")) out.setText("这台手机没有能接收图片的应用。");
                }
            });
            body.addView(sh);
        }
        LinearLayout copy = Sheet.row(a, p, "复制链接", null, p.primary);
        copy.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Plugins.copyToClipboard(a, url, R.string.link_copied);
                if (holder[0] != null) holder[0].dismiss();
            }
        });
        body.addView(copy);
        LinearLayout scan = Sheet.row(a, p, "扫一扫别人的", null, p.text);
        scan.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
                QrScanActivity.open(a);
            }
        });
        body.addView(scan);
        LinearLayout close = Sheet.row(a, p, "关闭", null, p.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (holder[0] != null) holder[0].dismiss(); }
        });
        body.addView(close);
        out.setPadding(0, Ui.dp(a, 6), 0, 0);
        body.addView(out);
        holder[0] = Sheet.show(a, p, body);
    }
}
