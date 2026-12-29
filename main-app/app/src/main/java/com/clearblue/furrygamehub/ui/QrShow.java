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

/** 把链接生成二维码，方便另一台设备直接扫码打开；不调用相机。 */
public final class QrShow {
    private QrShow() {}

    public static void show(final Activity a, final Palette p, String title, final String url) {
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
        LinearLayout copy = Sheet.row(a, p, "复制链接", null, p.primary);
        copy.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Plugins.copyToClipboard(a, url, R.string.link_copied);
                if (holder[0] != null) holder[0].dismiss();
            }
        });
        body.addView(copy);
        LinearLayout close = Sheet.row(a, p, "关闭", null, p.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (holder[0] != null) holder[0].dismiss(); }
        });
        body.addView(close);
        holder[0] = Sheet.show(a, p, body);
    }
}
