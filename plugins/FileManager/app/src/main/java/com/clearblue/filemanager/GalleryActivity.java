package com.clearblue.filemanager;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** 网格浏览：当前目录（含子目录）里的图片都铺成小格，点开就是大图查看器。 */
public class GalleryActivity extends Activity {

    public static final String EXTRA_DIR = "dir";

    private Palette p;
    private File dir;

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LocaleHelper.wrap(base));
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        
        SpringStyle.install(this);
String t = LocaleHelper.theme(this);
        boolean dark = "dark".equals(t) || (!"light".equals(t) && Palette.systemDark(this));
        setTheme(dark ? R.style.Theme_FM_Dark : R.style.Theme_FM_Light);
        p = Palette.of(this);
        String path = getIntent() == null ? null : getIntent().getStringExtra(EXTRA_DIR);
        dir = path == null ? Files.root() : new File(path);
        if (!dir.isDirectory()) dir = Files.root();
        setContentView(build());
        load();
    }

    private View build() {
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(p.bg);

        LinearLayout bar = Ui.row(this);
        Ui.pad(bar, this, 12, 12, 14, 8);
        TextView back = Ui.tv(this, getString(R.string.action_back), 13.5f, p.textSub);
        Ui.pad(back, this, 8, 6, 8, 6);
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        bar.addView(back);
        LinearLayout titles = Ui.col(this);
        Ui.pad(titles, this, 8, 0, 0, 0);
        titles.addView(Ui.tv(this, getString(R.string.gallery_title), 17, p.text, true));
        TextView pathTv = Ui.tv(this, dir.getAbsolutePath(), 11.5f, p.textSub);
        pathTv.setSingleLine(true);
        pathTv.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        titles.addView(pathTv);
        bar.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(bar);

        grid = new GridLayout(this);
        grid.setColumnCount(3);
        Ui.pad(grid, this, 10, 6, 10, 20);
        ScrollView sv = Ui.scroll(this);
        sv.addView(grid, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return root;
    }

    private GridLayout grid;

    private void load() {
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<File> images = new ArrayList<File>();
                collect(dir, images, 0);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (images.isEmpty()) {
                            grid.addView(Ui.tv(GalleryActivity.this,
                                    getString(R.string.gallery_none), 12.5f, p.textSub));
                            return;
                        }
                        int size = (getResources().getDisplayMetrics().widthPixels - Ui.dp(
                                GalleryActivity.this, 44)) / 3;
                        for (File f : images) grid.addView(cell(f, size));
                    }
                });
            }
        }, "fm-gallery").start();
    }

    private void collect(File d, List<File> out, int depth) {
        if (d == null || out.size() >= 400 || depth > 6) return;
        File[] kids = d.listFiles();
        if (kids == null) return;
        for (File k : kids) {
            if (k.getName().startsWith(".")) continue;
            if (k.isDirectory()) collect(k, out, depth + 1);
            else if (Files.categoryOf(k) == Files.CAT_IMAGE && k.length() < 30L * 1024 * 1024) {
                out.add(k);
            }
        }
    }

    private View cell(final File f, int size) {
        FrameLayout box = new FrameLayout(this);
        GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
                GridLayout.spec(GridLayout.UNDEFINED, 1f), GridLayout.spec(GridLayout.UNDEFINED, 1f));
        lp.width = size;
        lp.height = size;
        lp.setMargins(Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3));
        box.setLayoutParams(lp);
        box.setBackground(Ui.bg(this, p.surfaceAlt, 12));

        ImageView iv = new ImageView(this);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        iv.setImageBitmap(thumb(f));
        box.addView(iv, new FrameLayout.LayoutParams(size, size));

        TextView name = Ui.tv(this, f.getName(), 9.5f, 0xFFFFFFFF);
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        name.setBackgroundColor(0x66000000);
        name.setPadding(Ui.dp(this, 4), Ui.dp(this, 2), Ui.dp(this, 4), Ui.dp(this, 2));
        FrameLayout.LayoutParams nl = new FrameLayout.LayoutParams(size,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        box.addView(name, nl);

        box.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent i = new Intent(GalleryActivity.this, ImageActivity.class);
                i.putExtra(ImageActivity.EXTRA_PATH, f.getAbsolutePath());
                startActivity(i);
            }
        });
        return box;
    }

    private Bitmap thumb(File f) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(f.getAbsolutePath(), o);
            int sample = 1;
            int target = Ui.dp(this, 140);
            while (o.outWidth / sample > target * 2) sample *= 2;
            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = sample;
            return BitmapFactory.decodeFile(f.getAbsolutePath(), o2);
        } catch (Throwable t) {
            return null;
        }
    }
}
