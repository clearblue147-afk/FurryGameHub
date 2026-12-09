package com.clearblue.homedeck;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * 文件夹展开层：侧边栏滑到文件夹里的应用时自动打开，并给那个应用套框。
 * 滑出文件夹内容后由外面负责关掉。
 */
final class FolderSheetView extends FrameLayout {

    interface Callback {
        void onLaunch(String pkg);

        void onDismiss();

        void onItemLongPress(String pkg);

        void onRename();

        void onDissolve();

        void onOpenFolder(DeskConfig.DeskItem folder);

        void onFolderLongPress(DeskConfig.DeskItem folder);

        void onAddApps();
    }

    private final LinearLayout grid;
    private final List<TextView> labels = new ArrayList<>();
    private final List<View> cells = new ArrayList<>();
    private final List<String> pkgs = new ArrayList<>();
    private final List<DeskConfig.DeskItem> subs = new ArrayList<>();
    private final List<View> allCells = new ArrayList<>();
    private final String title;
    private final Callback cb;
    private final int palette;
    private final int cols;
    private final int iconDp;
    private final int labelSp;
    private final int radiusDp;
    private String focused;

    FolderSheetView(Context c, String title, List<String> apps, List<DeskConfig.DeskItem> subFolders,
                    int palette, int cols, int iconDp, int labelSp, int radiusDp, final Callback cb) {
        super(c);
        this.palette = palette;
        this.cols = cols;
        this.iconDp = iconDp;
        this.labelSp = labelSp;
        this.radiusDp = radiusDp;
        this.title = title;
        this.cb = cb;
        pkgs.addAll(apps);
        if (subFolders != null) subs.addAll(subFolders);

        setBackgroundColor(0x66000000);
        setClickable(true);
        setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                cb.onDismiss();
            }
        });

        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(14), dp(16), dp(16));
        card.setBackground(round(Palette.c(palette, 2), 22, Palette.c(palette, 7), 1));
        card.setClickable(true);
        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                // 吃掉点击，避免点到卡片就关闭
            }
        });

        LinearLayout headRow = new LinearLayout(c);
        headRow.setOrientation(LinearLayout.HORIZONTAL);
        headRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView head = new TextView(c);
        head.setText(title);
        head.setTextSize(14);
        head.setMaxLines(1);
        head.setEllipsize(TextUtils.TruncateAt.END);
        head.setTypeface(Typeface.DEFAULT_BOLD);
        head.setTextColor(Palette.readable(Palette.c(palette, 3), Palette.c(palette, 2)));
        headRow.addView(head, new LinearLayout.LayoutParams(0, -2, 1f));

        TextView rename = new TextView(c);
        rename.setText(R.string.folder_rename_short);
        styleHeaderButton(rename);
        rename.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                cb.onRename();
            }
        });
        headRow.addView(rename);

        TextView add = new TextView(c);
        add.setText(R.string.folder_add_short);
        styleHeaderButton(add);
        add.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                cb.onAddApps();
            }
        });
        headRow.addView(add);

        TextView dissolve = new TextView(c);
        dissolve.setText(R.string.folder_dissolve_short);
        styleHeaderButton(dissolve);
        dissolve.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                cb.onDissolve();
            }
        });
        headRow.addView(dissolve);

        card.addView(headRow);

        ScrollView sv = new ScrollView(c);
        sv.setVerticalScrollBarEnabled(false);
        card.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));

        grid = new LinearLayout(c);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setPadding(0, dp(10), 0, 0);
        sv.addView(grid, new LinearLayout.LayoutParams(-1, -2));

        build();

        int total = pkgs.size() + subs.size();
        int rows = (total + cols - 1) / cols;
        int maxH = (int) (getResources().getDisplayMetrics().heightPixels * 0.62f);
        int wantH = Math.max(dp(150), dp(58) + rows * dp(96) + dp(30));
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(-1, Math.min(maxH, wantH));
        clp.gravity = Gravity.CENTER;
        clp.leftMargin = dp(22);
        clp.rightMargin = dp(22);
        addView(card, clp);

        setAlpha(0f);
        animate().alpha(1f).setDuration(180).start();
    }

    private void build() {
        grid.removeAllViews();
        cells.clear();
        labels.clear();
        allCells.clear();
        if (pkgs.isEmpty() && subs.isEmpty()) {
            TextView empty = new TextView(getContext());
            empty.setText(R.string.folder_empty);
            empty.setTextSize(11);
            empty.setTextColor(Palette.c(palette, 4));
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, dp(18), 0, dp(18));
            grid.addView(empty, new LinearLayout.LayoutParams(-1, -2));
            return;
        }
        int total = pkgs.size() + subs.size();
        int rows = (total + cols - 1) / cols;
        for (int r = 0; r < rows; r++) {
            LinearLayout row = new LinearLayout(getContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int c = 0; c < cols; c++) {
                int i = r * cols + c;
                View cell;
                if (i < subs.size()) {
                    cell = makeFolderCell(subs.get(i));
                } else if (i - subs.size() < pkgs.size()) {
                    cell = makeCell(pkgs.get(i - subs.size()));
                } else {
                    cell = new View(getContext());
                }
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
                lp.bottomMargin = dp(10);
                row.addView(cell, lp);
            }
            grid.addView(row, new LinearLayout.LayoutParams(-1, -2));
        }
    }

    private View makeFolderCell(final DeskConfig.DeskItem folder) {
        LinearLayout box = new LinearLayout(getContext());
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(dp(2), dp(6), dp(2), dp(6));

        FrameLayout frame = new FrameLayout(getContext());
        LinearLayout mini = new LinearLayout(getContext());
        mini.setOrientation(LinearLayout.VERTICAL);
        mini.setPadding(dp(3), dp(3), dp(3), dp(3));
        int size = dp(iconDp) / 2 - dp(2);
        List<String> preview = folder.apps();
        int n = 0;
        for (int r = 0; r < 2; r++) {
            LinearLayout row = new LinearLayout(getContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int c = 0; c < 2; c++) {
                ImageView iv = new ImageView(getContext());
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
                lp.rightMargin = dp(2);
                lp.bottomMargin = dp(2);
                row.addView(iv, lp);
                if (n < preview.size()) IconCache.load(getContext(), iv, preview.get(n));
                n++;
            }
            mini.addView(row, new LinearLayout.LayoutParams(-2, -2));
        }
        frame.addView(mini, new FrameLayout.LayoutParams(dp(iconDp), dp(iconDp)));
        if (preview.size() > 4) {
            TextView more = new TextView(getContext());
            more.setText("+" + (preview.size() - 4));
            more.setTextSize(8);
            more.setTextColor(0xFFFFFFFF);
            more.setPadding(dp(3), 0, dp(3), 0);
            GradientDrawable gd = new GradientDrawable();
            gd.setCornerRadius(dp(6));
            gd.setColor(0xCC20242B);
            more.setBackground(gd);
            FrameLayout.LayoutParams mlp = new FrameLayout.LayoutParams(-2, -2);
            mlp.gravity = Gravity.TOP | Gravity.END;
            frame.addView(more, mlp);
        }
        TextView badge = new TextView(getContext());
        badge.setText("\u25A3");
        badge.setTextSize(8);
        badge.setTextColor(0xFFFFFFFF);
        badge.setPadding(dp(3), 0, dp(3), 0);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(6));
        bg.setColor(0xCC2B313A);
        badge.setBackground(bg);
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(-2, -2);
        blp.gravity = Gravity.BOTTOM | Gravity.START;
        frame.addView(badge, blp);
        box.addView(frame);

        TextView label = new TextView(getContext());
        label.setTextSize(labelSp);
        label.setTextColor(Palette.readable(Palette.c(palette, 3), Palette.c(palette, 2)));
        label.setGravity(Gravity.CENTER);
        label.setMaxLines(1);
        label.setEllipsize(TextUtils.TruncateAt.END);
        label.setText(folder.name == null || folder.name.isEmpty()
                ? getContext().getString(R.string.folder_default) : folder.name);
        box.addView(label, new LinearLayout.LayoutParams(-1, -2));

        box.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                cb.onOpenFolder(folder);
            }
        });
        box.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                cb.onFolderLongPress(folder);
                return true;
            }
        });
        cells.add(box);
        allCells.add(box);
        return box;
    }

    private View makeCell(final String pkg) {
        LinearLayout box = new LinearLayout(getContext());
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(dp(2), dp(6), dp(2), dp(6));

        ImageView icon = new ImageView(getContext());
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(iconDp), dp(iconDp));
        box.addView(icon, ilp);
        IconCache.load(getContext(), icon, pkg);

        TextView label = new TextView(getContext());
        label.setTextSize(labelSp);
        label.setTextColor(Palette.readable(Palette.c(palette, 3), Palette.c(palette, 2)));
        label.setGravity(Gravity.CENTER);
        label.setMaxLines(1);
        label.setEllipsize(TextUtils.TruncateAt.END);
        label.setText(IconCache.label(getContext().getPackageManager(), pkg));
        box.addView(label, new LinearLayout.LayoutParams(-1, -2));
        labels.add(label);

        box.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                cb.onLaunch(pkg);
            }
        });
        box.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                cb.onItemLongPress(pkg);
                return true;
            }
        });
        cells.add(box);
        allCells.add(box);
        return box;
    }

    void setFocus(String pkg) {
        focused = pkg;
        for (int i = 0; i < cells.size(); i++) {
            boolean on = i >= subs.size() && i - subs.size() < pkgs.size()
                    && pkgs.get(i - subs.size()).equals(pkg);
            View cell = cells.get(i);
            if (on) {
                cell.setBackground(round(withAlpha(Palette.c(palette, 5), 0x33), 14,
                        Palette.c(palette, 5), 2));
            } else {
                cell.setBackgroundColor(0);
            }
        }
    }

    String focusedPkg() {
        return focused;
    }

    private void styleHeaderButton(TextView t) {
        t.setTextSize(10);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(8), dp(4), dp(8), dp(4));
        t.setTextColor(Palette.c(palette, 5));
        GradientDrawable gd = new GradientDrawable();
        gd.setCornerRadius(dp(9));
        gd.setColor(0x1FFFFFFF);
        gd.setStroke(dp(1), Palette.c(palette, 7));
        t.setBackground(gd);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.leftMargin = dp(4);
        t.setLayoutParams(lp);
    }

    private int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | (alpha << 24);
    }

    private GradientDrawable round(int color, int radiusDp, int strokeColor, int strokeDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setCornerRadius(dp(radiusDp));
        gd.setColor(color);
        if (strokeDp > 0) gd.setStroke(dp(strokeDp), strokeColor);
        return gd;
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
