package com.clearblue.furrygamehub.ui;

import com.clearblue.furrygamehub.core.Bg;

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
 * 合集分享卡：二维码 + 保存 / 分享 / 复制链接，外加一句「云端那边到底有没有」。
 *
 * 关键差别在云端那一步：以前把链接给出去，对方扫了只看到「没找到这条合集」，
 * 因为作者从没点过「发到云端」。现在打开这个弹层就先确认一次云端副本
 * （{@link Col#ensureCloud}：已有就不重复上传，缺了才补），并把结果显示出来，
 * 分享的人自己就能看出「对方能不能看到」，不用等对方反馈。
 */
public final class ColShare {
    private ColShare() {}

    public static void open(final Activity a, final Palette p, final Col.One o) {
        if (o == null) return;
        final String link = "furrygamehub://col/" + o.uid;
        LinearLayout body = Sheet.body(a, p);
        String nm = o.name == null || o.name.length() == 0 ? "未命名" : o.name;
        body.addView(Sheet.title(a, p, "分享合集「" + nm + "」"));

        Bitmap bmp = QrCode.make(link, 560);
        LinearLayout wrap = new LinearLayout(a);
        wrap.setGravity(Gravity.CENTER);
        wrap.setPadding(Ui.dp(a, 8), Ui.dp(a, 8), Ui.dp(a, 8), Ui.dp(a, 8));
        wrap.setBackground(Ui.bg(a, 0xFFFFFFFF, 14));
        if (bmp != null) {
            ImageView iv = new ImageView(a);
            iv.setImageBitmap(bmp);
            iv.setAdjustViewBounds(true);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            wrap.addView(iv, new LinearLayout.LayoutParams(Ui.dp(a, 220), Ui.dp(a, 220)));
        } else {
            wrap.addView(Ui.tv(a, "二维码没能生成", 12, 0xFF333333));
        }
        LinearLayout wrapRow = new LinearLayout(a);
        wrapRow.setGravity(Gravity.CENTER);
        wrapRow.addView(wrap);
        body.addView(wrapRow);
        body.addView(Sheet.note(a, p, link));

        /* 云端状态行：先占位，确认完再改字，别让弹层等人 */
        final TextView cloud = Ui.tv(a, "", 12, p.textSub);
        cloud.setPadding(0, Ui.dp(a, 6), 0, Ui.dp(a, 2));
        body.addView(cloud);
        final TextView out = Ui.tv(a, "", 11.5f, p.textSub);
        body.addView(out);

        if (!o.pub) {
            cloud.setText("这条合集现在不是公开的，别人扫了看不到内容。先在合集里点「发到云端」再分享。");
        } else {
            cloud.setText("正在确认云端副本…");
            Col.ensureCloud(a, o, new CloudCard.Done() {
                @Override public void ok(String msg) {
                    final String line = "upload".equals(msg)
                            ? "已上传到云端：对方扫码就能看到这条合集，不用等你在线。"
                            : "云端已有这份合集：对方扫码直接从云端读，不用等你在线。";
                    Bg.ui(new Runnable() { @Override public void run() {
                        if (a.isFinishing() || cloud == null) return;
                        cloud.setText(line);
                    } });
                }
                @Override public void fail(String msg) {
                    final String line = "云端没发成功（网络或服务器忙），对方扫了可能看不到。稍后再点一次分享即可。";
                    Bg.ui(new Runnable() { @Override public void run() {
                        if (a.isFinishing() || cloud == null) return;
                        cloud.setText(line);
                    } });
                }
            });
        }

        final Dialog[] holder = new Dialog[1];
        final File png = QrShare.savePng(a, o.uid, link);

        LinearLayout save = Sheet.row(a, p, "保存图片", "白底大图，扫码器更好认", p.text);
        save.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (png == null) { out.setText("保存失败：这台手机的存储暂时不可写。"); return; }
                out.setText("已写入应用缓存：" + png.getAbsolutePath());
            }
        });
        body.addView(save);

        LinearLayout share = Sheet.row(a, p, "分享图片", "发到聊天里，对方直接扫图", p.text);
        share.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (!QrShare.share(a, png, link, "分享合集二维码")) out.setText("这台手机没有能接收图片的应用。");
            }
        });
        body.addView(share);

        LinearLayout copy = Sheet.row(a, p, "复制链接", null, p.primary);
        copy.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Plugins.copyToClipboard(a, link, R.string.link_copied);
                if (holder[0] != null) holder[0].dismiss();
            }
        });
        body.addView(copy);

        LinearLayout prev = Sheet.row(a, p, "先看看别人扫到的是什么", null, p.text);
        prev.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
                ColActivity.openCode(a, o.uid);
            }
        });
        body.addView(prev);

        LinearLayout close = Sheet.row(a, p, "关闭", null, p.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (holder[0] != null) holder[0].dismiss(); }
        });
        body.addView(close);
        holder[0] = Sheet.show(a, p, body);
    }
}
