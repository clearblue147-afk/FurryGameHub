package com.clearblue.furrywall;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 网格里的壁纸卡：图片 + 标题 + 来源/方向徽标。 */
public final class WallCard extends LinearLayout {
    public interface Listener {
        void onOpen(WallpaperItem item);
        void onFavorite(WallpaperItem item, boolean nowFavorite);
        void onQuickApply(WallpaperItem item);
    }

    private final WallpaperItem item;
    private final ImageView image;
    private final TextView fav;

    public WallCard(Context c, WallpaperItem it, Listener l) {
        super(c);
        this.item = it;
        setOrientation(VERTICAL);
        setBackground(MintUi.stroke(c, MintPalette.SURFACE, 18, MintPalette.DIVIDER, 1));
        if (android.os.Build.VERSION.SDK_INT >= 21) setElevation(MintUi.dp(c, 2));
        setClipToOutline(true);

        FrameLayout frame = new FrameLayout(c);
        frame.setLayoutParams(new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, MintUi.dp(c, 176)));
        image = new ImageView(c);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        image.setBackgroundColor(MintPalette.SURFACE_ALT);
        frame.addView(image, new FrameLayout.LayoutParams(-1, -1));
        if (it.isLocal()) {
            Bitmap local = ImageLoader.get(c, it, 520);
            if (local != null) image.setImageBitmap(local);
        } else {
            ImageLoader.load(c, it, image, 520);
        }

        // 左上角方向/类型
        LinearLayout badges = MintUi.row(c);
        badges.setPadding(MintUi.dp(c, 8), MintUi.dp(c, 7), 0, 0);
        badges.addView(badge(c, it.orientationLabel(), MintPalette.PRIMARY));
        if (it.isVideo()) badges.addView(badge(c, "视频", MintPalette.WARM));
        else if (it.isGif()) badges.addView(badge(c, "GIF", MintPalette.WARM));
        else if (it.motion) badges.addView(badge(c, "动画", MintPalette.WARM));
        else if (it.depth) badges.addView(badge(c, "3D", MintPalette.PRIMARY_DEEP));
        frame.addView(badges, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP | Gravity.START));

        fav = MintUi.tv(c, Favorites.contains(c, it) ? "♥" : "♡", 19,
                Favorites.contains(c, it) ? MintPalette.PRIMARY : 0xCCFFFFFF, true);
        fav.setGravity(Gravity.CENTER);
        fav.setBackground(MintUi.ripple(c, MintUi.stroke(c, 0x66000000, 15, 0x33FFFFFF, 1), 0x44FFFFFF));
        FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(MintUi.dp(c, 34), MintUi.dp(c, 34),
                Gravity.TOP | Gravity.END);
        flp.topMargin = MintUi.dp(c, 7); flp.rightMargin = MintUi.dp(c, 7);
        frame.addView(fav, flp);
        fav.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) {
                boolean now = !Favorites.contains(getContext(), item);
                Favorites.toggle(getContext(), item);
                fav.setText(now ? "♥" : "♡");
                fav.setTextColor(now ? MintPalette.PRIMARY : 0xCCFFFFFF);
                MintAnim.pop(fav);
                if (l != null) l.onFavorite(item, now);
            }
        });
        addView(frame, new LayoutParams(-1, MintUi.dp(c, 176)));

        LinearLayout info = MintUi.col(c);
        info.setPadding(MintUi.dp(c, 10), MintUi.dp(c, 8), MintUi.dp(c, 10), MintUi.dp(c, 9));
        TextView title = MintUi.tv(c, it.title == null || it.title.length() == 0 ? "未命名" : it.title,
                12, MintPalette.TEXT, true);
        title.setMaxLines(2);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        info.addView(title);
        LinearLayout meta = MintUi.row(c);
        TextView s = MintUi.tv(c, L.shortSource(c, it) + " · " + it.resolutionLabel(), 10, MintPalette.TEXT_SUB);
        s.setMaxLines(1);
        s.setEllipsize(android.text.TextUtils.TruncateAt.END);
        meta.addView(s, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView q = MintUi.tv(c, "›", 18, MintPalette.PRIMARY, true);
        meta.addView(q);
        info.addView(meta, new LayoutParams(-1, -2));
        addView(info, new LayoutParams(-1, -2));

        setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) {
                if (l != null) l.onOpen(item);
            }
        });
        setOnLongClickListener(new OnLongClickListener() {
            @Override public boolean onLongClick(View v) {
                if (l != null) l.onQuickApply(item);
                return true;
            }
        });
        MintUi.press(this);
    }

    private TextView badge(Context c, String text, int color) {
        TextView t = MintUi.tv(c, text, 9, 0xFFFFFFFF, true);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(MintUi.dp(c, 8));
        t.setBackground(bg);
        t.setPadding(MintUi.dp(c, 7), MintUi.dp(c, 3), MintUi.dp(c, 7), MintUi.dp(c, 3));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.rightMargin = MintUi.dp(c, 5);
        t.setLayoutParams(lp);
        return t;
    }
}
