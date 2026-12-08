package com.clearblue.furrywall;

import android.app.Activity;
import android.app.Dialog;
import android.content.DialogInterface;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 应用前的横/竖预览：两张卡片都用预览和桌面同一套 Depth3D，不做另一套示意动画。 */
public final class OrientationPreviewSheet {
    private OrientationPreviewSheet() {}

    public static Dialog show(final Activity a, final WallpaperItem item) {
        LinearLayout body = MintUi.body(a);
        body.addView(MintUi.tv(a, "先看真实方向：横图横向完整显示，竖图竖向完整显示；3D 反馈与预览/桌面一致。",
                11, MintPalette.TEXT_SUB));
        body.addView(MintUi.spacer(a, 10));

        final LayerCanvasView landView = new LayerCanvasView(a);
        final LayerCanvasView portView = new LayerCanvasView(a);
        landView.setRotate90(needsRotate(item));
        portView.setRotate90(false);
        landView.setItem(item);
        portView.setItem(item);

        LinearLayout row = MintUi.row(a);
        row.setGravity(Gravity.TOP);
        LinearLayout landCard = card(a, "横屏展示", "竖图顺时针转 90°，左右贴边", landView, 0.56f);
        LinearLayout portCard = card(a, "竖屏展示", "保持原方向，竖向展示", portView, 1.0f);
        row.addView(landCard, new LinearLayout.LayoutParams(0, -2, 1f));
        View gap = MintUi.hspacer(a, 10);
        row.addView(gap);
        row.addView(portCard, new LinearLayout.LayoutParams(0, -2, 1f));
        body.addView(row);

        body.addView(MintUi.spacer(a, 10));
        TextView note = MintUi.tv(a, "点卡片后进入系统动态壁纸确认；3D 会由同一个桌面服务继续生效。",
                10, MintPalette.TEXT_SUB);
        body.addView(note);

        final Dialog[] holder = new Dialog[1];
        final ShakeParallax[] shake = new ShakeParallax[1];
        int effect = FwPrefs.bool(a, FwPrefs.KEY_3D, false)
                ? FwPrefs.integer(a, FwPrefs.KEY_EFFECT, 2) : 0;
        if (effect > 0) {
            shake[0] = new ShakeParallax(a, new ShakeParallax.Listener() {
                @Override public void onParallax(float dx, float dy, float ax, float ay) {
                    landView.setDepth(dx, dy, ax, ay);
                    portView.setDepth(dx, dy, ax, ay);
                }
            });
            shake[0].setEffect(effect);
        }

        View.OnClickListener choose = new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean landscape = v == landCard;
                apply(a, item, landscape);
                if (holder[0] != null) holder[0].dismiss();
            }
        };
        MintUi.clickable(a, landCard);
        MintUi.clickable(a, portCard);
        landCard.setOnClickListener(choose);
        portCard.setOnClickListener(choose);

        holder[0] = MintSheet.show(a, "横屏 / 竖屏预览", body, 0.74f, true);
        holder[0].setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override public void onDismiss(DialogInterface d) {
                if (shake[0] != null) shake[0].stop();
            }
        });
        if (shake[0] != null) shake[0].start();
        return holder[0];
    }

    private static LinearLayout card(Activity a, String title, String sub, LayerCanvasView view,
                                     float previewRatio) {
        LinearLayout card = MintUi.card(a);
        card.setPadding(MintUi.dp(a, 8), MintUi.dp(a, 8), MintUi.dp(a, 8), MintUi.dp(a, 8));
        TextView t = MintUi.tv(a, title, 14, MintPalette.TEXT, true);
        t.setGravity(Gravity.CENTER);
        card.addView(t);
        TextView s = MintUi.tv(a, sub, 9, MintPalette.TEXT_SUB);
        s.setGravity(Gravity.CENTER);
        card.addView(s);
        card.addView(MintUi.spacer(a, 6));
        FrameLayout frame = new FrameLayout(a);
        frame.setBackgroundColor(Color.BLACK);
        view.setBackgroundColor(Color.BLACK);
        frame.addView(view, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        int h = Math.max(MintUi.dp(a, 110), Math.round(MintUi.dp(a, 190) * previewRatio));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, h);
        card.addView(frame, lp);
        return card;
    }

    private static boolean needsRotate(WallpaperItem item) {
        return item != null && item.portrait();
    }

    private static void apply(Activity a, WallpaperItem item, boolean landscape) {
        WallpaperConfig cfg = WallpaperConfig.read(a);
        cfg.effect = FwPrefs.bool(a, FwPrefs.KEY_3D, false)
                ? FwPrefs.integer(a, FwPrefs.KEY_EFFECT, 2) : 0;
        cfg.mode = WallpaperConfig.MODE_SINGLE;
        if (landscape) {
            cfg.landscape = item;
            cfg.portrait = null;
            cfg.rotateLandscape = needsRotate(item);
        } else {
            cfg.rotateLandscape = false;
            cfg.portrait = item;
            cfg.landscape = null;
        }
        cfg.save(a);
        WallpaperSetter.launchLive(a);
    }
}
