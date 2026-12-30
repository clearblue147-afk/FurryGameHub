package com.clearblue.furrygamehub.ui;

import android.app.Activity;
import android.graphics.drawable.ColorDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

/**
 * 液态玻璃的「壁纸底层」通用挂件。
 *
 * 以前只有主界面和少数几个页面自己铺 {@link GlassWallpaperView}，其余独立页（合集、合集发现、
 * 留言板、备份、公告记录、关于、设置相关子页……）在玻璃风格下透的是纯色底 {@code p.bg}，
 * 玻璃面板后面是死板的一层色，完全没有「透镜」的味道。
 *
 * 这里的做法不要求各页改结构：在 {@code setContentView} 之后调用一次 {@link #attach(Activity)}，
 * 它把「壁纸 + 光泽」插到内容容器的第 0 层，并把原来那层纯色底清成透明（只清纯色底，
 * 页面自己画的纸纹/图片背景一律不动）。文字顺手补一层柔和阴影，压在壁纸上也不糊。
 */
public final class GlassLayer {

    private static final String TAG = "fgh_glass_layer";

    private GlassLayer() {
    }

    public static void attach(Activity a) {
        if (a == null) return;
        try {
            if (!GlassStyle.on(a)) return;
            FrameLayout content = a.findViewById(android.R.id.content);
            if (content == null) return;
            if (content.findViewWithTag(TAG) != null) return;
            FrameLayout layer = new FrameLayout(a);
            layer.setTag(TAG);
            layer.setClipChildren(false);
            layer.addView(new GlassWallpaperView(a,
                            com.clearblue.furrygamehub.wallpaper.WallpaperStore.resolve(a)),
                    new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT));
            layer.addView(new GlassSheenView(a),
                    new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT));
            content.addView(layer, 0, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            Palette p = Palette.of(a);
            int n = content.getChildCount();
            for (int i = 0; i < n; i++) {
                View v = content.getChildAt(i);
                if (v == layer) continue;
                /* 只清「纯色底」：那是各页自己刷的 p.bg，不清就永远盖住壁纸 */
                if (v.getBackground() instanceof ColorDrawable) v.setBackgroundColor(0x00000000);
                GlassPages.legibleTree(a, p, v);
            }
        } catch (Throwable ignored) {
            com.clearblue.furrygamehub.core.Err.silent(ignored, "GlassLayer");
        }
    }
}
