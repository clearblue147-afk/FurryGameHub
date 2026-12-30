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
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.net.Uri;

import java.io.File;
import java.io.FileOutputStream;

/**
 * 名片二维码的「存图 / 分享」：白底 + 一圈留白 + 写进缓存目录 + 交给 ExportProvider。
 *
 * 之前这套逻辑埋在名片页里（{@code CloudCardActivity.saveQrPng}），
 * 独立二维码页也要用同一份，就提出来，避免两处各写一份、改一处忘一处。
 * 留白是给扫码器用的：码贴边时很多相机认不出来。
 */
public final class QrShare {

    private QrShare() {}

    /** 生成白底二维码 PNG（720 + 48dp 边距留白），失败返回 null。 */
    public static File savePng(Context c, String id, String link) {
        try {
            int px = 720;
            Bitmap qr = QrCode.make(link, px);
            if (qr == null) return null;
            int margin = 48;
            Bitmap out = Bitmap.createBitmap(px + margin * 2, px + margin * 2, Bitmap.Config.ARGB_8888);
            Canvas cv = new Canvas(out);
            cv.drawColor(0xFFFFFFFF);
            cv.drawBitmap(qr, margin, margin, null);
            File dir = new File(c.getCacheDir(), "link-export");
            if (!dir.exists()) dir.mkdirs();
            String safe = ProfileStore.clean(id == null ? "" : id, 32).replace(" ", "");
            if (safe.length() == 0) safe = "card";
            File f = new File(dir, "fgh-card-" + safe + ".png");
            FileOutputStream fo = new FileOutputStream(f);
            out.compress(Bitmap.CompressFormat.PNG, 100, fo);
            fo.flush();
            fo.close();
            return f;
        } catch (Throwable t) {
            Err.silent(t, "QrShare.savePng");
            return null;
        }
    }

    /**
     * 调系统分享把 PNG 发出去。返回 false 表示这台设备上没有能收图片的应用。
     * link 会作为附带文字一起发，对方在纯文字环境里也能手点。
     */
    public static boolean share(Activity a, File f, String link, String chooserTitle) {
        if (f == null) return false;
        try {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("image/png");
            Uri u = ExportProvider.uriFor(a, f);
            i.putExtra(Intent.EXTRA_STREAM, u);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            i.putExtra(Intent.EXTRA_TEXT, link);
            a.startActivity(Intent.createChooser(i, chooserTitle));
            return true;
        } catch (Throwable t) {
            Err.silent(t, "QrShare.share");
            return false;
        }
    }
}
