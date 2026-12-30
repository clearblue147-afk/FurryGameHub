package com.clearblue.furrygamehub.wallpaper;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;

/** 单张壁纸大图预览：在线图先看大图再决定下载；已下载图可预览或直接应用。 */
public final class WallpaperPreview {
    private WallpaperPreview() {}

    static void showRemote(final Activity a, final Palette p, final OnlineWallpapers.Item item,
                           final Runnable onDownloaded) {
        final Dialog[] holder = new Dialog[1];
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, a.getString(R.string.wallpaper_online_by,
                item.author == null || item.author.length() == 0 ? "Lorem Picsum" : item.author)));
        body.addView(Sheet.note(a, p, a.getString(R.string.wallpaper_online_source_note)));

        final TextView status = Ui.tv(a, a.getString(R.string.wallpaper_preview_loading),
                12, p.textSub);
        status.setPadding(0, 0, 0, Ui.dp(a, 6));
        body.addView(status);

        final FrameLayout frame = new FrameLayout(a);
        frame.setBackgroundColor(p.chipBg);
        final ImageView iv = new ImageView(a);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        frame.addView(iv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        body.addView(frame, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(a, 300)));

        LinearLayout download = Sheet.row(a, p, a.getString(R.string.wallpaper_preview_download),
                null, p.primary);
        download.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                download.setEnabled(false);
                status.setText(a.getString(R.string.wallpaper_online_downloading));
                new Thread(new Runnable() {
                    @Override public void run() {
                        final boolean ok = OnlineWallpapers.download(a, item);
                        a.runOnUiThread(new Runnable() {
                            @Override public void run() {
                                download.setEnabled(true);
                                if (!ok) {
                                    status.setText(a.getString(R.string.wallpaper_online_download_failed));
                                    Toast.makeText(a, a.getString(R.string.wallpaper_online_download_failed),
                                            Toast.LENGTH_LONG).show();
                                    return;
                                }
                                Toast.makeText(a, a.getString(R.string.wallpaper_online_downloaded),
                                        Toast.LENGTH_SHORT).show();
                                if (holder[0] != null) holder[0].dismiss();
                                if (onDownloaded != null) onDownloaded.run();
                            }
                        });
                    }
                }, "fgh-wallpaper-download").start();
            }
        });
        body.addView(download);

        LinearLayout close = Sheet.row(a, p, a.getString(R.string.wallpaper_preview_close), null, p.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
            }
        });
        body.addView(close);

        holder[0] = Sheet.show(a, p, body, Sheet.heightDp(a, 0.82f));
        new Thread(new Runnable() {
            @Override public void run() {
                final Bitmap bmp = OnlineWallpapers.loadPreview(item);
                a.runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (holder[0] == null || !holder[0].isShowing()) {
                            if (bmp != null) bmp.recycle();
                            return;
                        }
                        if (bmp == null) {
                            status.setText(a.getString(R.string.wallpaper_preview_failed));
                        } else {
                            status.setVisibility(View.GONE);
                            iv.setImageBitmap(bmp);
                        }
                    }
                });
            }
        }, "fgh-wallpaper-preview").start();
    }

    static void showLocal(final Activity a, final Palette p, final WallpaperStore.Online item,
                          final Runnable onPreview, final Runnable onApply) {
        final Dialog[] holder = new Dialog[1];
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, a.getString(R.string.wallpaper_online_by,
                item.author == null || item.author.length() == 0 ? "Online" : item.author)));
        body.addView(Sheet.note(a, p, a.getString(R.string.wallpaper_preview_local_note)));

        FrameLayout frame = new FrameLayout(a);
        frame.setBackgroundColor(p.chipBg);
        ImageView iv = new ImageView(a);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        Bitmap bmp = decode(item.file);
        if (bmp != null) iv.setImageBitmap(bmp);
        frame.addView(iv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        body.addView(frame, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(a, 300)));

        LinearLayout preview = Sheet.row(a, p, a.getString(R.string.wallpaper_preview_effect),
                null, p.primary);
        preview.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
                if (onPreview != null) onPreview.run();
            }
        });
        body.addView(preview);

        LinearLayout apply = Sheet.row(a, p, a.getString(R.string.wallpaper_apply), null, p.text);
        apply.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
                if (onApply != null) onApply.run();
            }
        });
        body.addView(apply);

        LinearLayout close = Sheet.row(a, p, a.getString(R.string.wallpaper_preview_close), null, p.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
            }
        });
        body.addView(close);

        holder[0] = Sheet.show(a, p, body, Sheet.heightDp(a, 0.82f));
    }

    /** 内置 12 张的查看：只读本地资源，不联网；同样支持预览和应用。 */
    static void showRes(final Activity a, final Palette p, final int resId, final String title,
                        final Runnable onPreview, final Runnable onApply) {
        final Dialog[] holder = new Dialog[1];
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, title));
        body.addView(Sheet.note(a, p, a.getString(R.string.wallpaper_preview_builtin_note)));

        FrameLayout frame = new FrameLayout(a);
        frame.setBackgroundColor(p.chipBg);
        ImageView iv = new ImageView(a);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inSampleSize = 2;
            iv.setImageBitmap(BitmapFactory.decodeResource(a.getResources(), resId, o));
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "WallpaperPreview"); }
        frame.addView(iv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        body.addView(frame, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(a, 300)));

        LinearLayout preview = Sheet.row(a, p, a.getString(R.string.wallpaper_preview_effect),
                null, p.primary);
        preview.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
                if (onPreview != null) onPreview.run();
            }
        });
        body.addView(preview);

        LinearLayout apply = Sheet.row(a, p, a.getString(R.string.wallpaper_apply), null, p.text);
        apply.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
                if (onApply != null) onApply.run();
            }
        });
        body.addView(apply);

        LinearLayout close = Sheet.row(a, p, a.getString(R.string.wallpaper_preview_close), null, p.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
            }
        });
        body.addView(close);

        holder[0] = Sheet.show(a, p, body, Sheet.heightDp(a, 0.82f));
    }

    private static Bitmap decode(File f) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inSampleSize = 2;
            return BitmapFactory.decodeFile(f.getAbsolutePath(), o);
        } catch (Throwable t) {
            return null;
        }
    }
}
