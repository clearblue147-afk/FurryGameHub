package com.clearblue.furrywall;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/** 本地文件单独分类页；只从系统文件选择器导入，不扫描全盘。 */
public class UploadActivity extends Activity {
    private GridLayout grid;
    private TextView status;
    private static final int PICK = 913;
    private boolean multiMode = false;

    @Override protected void attachBaseContext(Context base) { super.attachBaseContext(LocaleHelper.wrap(base)); }

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        
        SpringStyle.install(this);
getWindow().setStatusBarColor(MintPalette.BG);
        getWindow().setNavigationBarColor(MintPalette.BG);
        if (Build.VERSION.SDK_INT >= 26) getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        FrameLayout root = new FrameLayout(this);
        MintBackground bg = new MintBackground(this);
        root.addView(bg, new FrameLayout.LayoutParams(-1, -1)); bg.start();
        LinearLayout shell = MintUi.col(this);
        LinearLayout top = MintUi.row(this);
        top.setPadding(MintUi.dp(this, 12), MintUi.dp(this, 10), MintUi.dp(this, 14), MintUi.dp(this, 8));
        TextView back = MintUi.tv(this, "‹", 26, MintPalette.PRIMARY, true);
        back.setGravity(Gravity.CENTER);
        back.setLayoutParams(new LinearLayout.LayoutParams(MintUi.dp(this, 42), MintUi.dp(this, 42)));
        back.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { finish(); } });
        top.addView(back);
        LinearLayout col = MintUi.col(this);
        col.addView(MintUi.tv(this, "我的上传", 20, MintPalette.TEXT, true));
        col.addView(MintUi.tv(this, "本地文件 · 不经过作者服务器", 11, MintPalette.TEXT_SUB));
        top.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView add = MintUi.tv(this, "＋ 导入", 11, MintPalette.PRIMARY, true);
        add.setPadding(MintUi.dp(this, 12), MintUi.dp(this, 7), MintUi.dp(this, 12), MintUi.dp(this, 7));
        add.setBackground(MintUi.stroke(this, MintPalette.SURFACE, 14, MintPalette.PRIMARY, 1));
        add.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { pick(false); } });
        TextView layers = MintUi.tv(this, "＋ 多层", 11, MintPalette.PRIMARY_DEEP, true);
        layers.setPadding(MintUi.dp(this, 10), MintUi.dp(this, 7), MintUi.dp(this, 10), MintUi.dp(this, 7));
        layers.setBackground(MintUi.stroke(this, MintPalette.SURFACE, 14, MintPalette.DIVIDER, 1));
        layers.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { pick(true); } });
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(-2, MintUi.dp(this, 36));
        mlp.rightMargin = MintUi.dp(this, 6);
        top.addView(layers, mlp);
        top.addView(add);
        shell.addView(top);
        status = MintUi.tv(this, "", 11, MintPalette.TEXT_SUB);
        status.setPadding(MintUi.dp(this, 16), 0, 0, MintUi.dp(this, 6));
        shell.addView(status);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout content = MintUi.col(this);
        content.setPadding(MintUi.dp(this, 14), 0, MintUi.dp(this, 14), MintUi.dp(this, 18));
        grid = new GridLayout(this);
        grid.setColumnCount(getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE ? 3 : 2);
        grid.setUseDefaultMargins(false);
        grid.setAlignmentMode(GridLayout.ALIGN_BOUNDS);
        content.addView(grid);
        scroll.addView(content, new FrameLayout.LayoutParams(-1, -2));
        shell.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        root.addView(shell);
        setContentView(root);
        refresh();
    }

    private void pick(boolean layers) {
        multiMode = layers;
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"image/*", "video/*"});
        i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        startActivityForResult(i, PICK);
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != PICK || resultCode != RESULT_OK || data == null) return;
        List<Uri> uris = new ArrayList<Uri>();
        if (data.getClipData() != null) {
            for (int i = 0; i < data.getClipData().getItemCount(); i++) uris.add(data.getClipData().getItemAt(i).getUri());
        } else if (data.getData() != null) uris.add(data.getData());
        int ok = 0;
        List<String> names = new ArrayList<String>();
        List<String> mimes = new ArrayList<String>();
        for (Uri uri : uris) {
            String name = null, mime = null;
            try {
                android.database.Cursor c = getContentResolver().query(uri, null, null, null, null);
                if (c != null) {
                    int ni = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                    if (c.moveToFirst() && ni >= 0) name = c.getString(ni);
                    c.close();
                }
                mime = getContentResolver().getType(uri);
            } catch (Throwable ignored) {}
            names.add(name == null ? "layer" : name);
            mimes.add(mime == null ? "image/*" : mime);
        }
        boolean allImages = true;
        for (String m : mimes) if (!m.startsWith("image/")) allImages = false;
        if (multiMode && allImages && uris.size() > 1) {
            if (Uploads.importLayers(this, uris, names, mimes) != null) ok = 1;
        } else {
            for (int i = 0; i < uris.size(); i++) {
                if (Uploads.importUri(this, uris.get(i), names.get(i), mimes.get(i)) != null) ok++;
            }
        }
        refresh();
        Toast.makeText(this, L.tr(this, ok > 0 ? (multiMode && uris.size() > 1 ? ("已合成 " + uris.size() + " 层") : ("已导入 " + ok + " 个文件")) : "导入失败"), Toast.LENGTH_LONG).show();
    }

    private void refresh() {
        if (grid == null) return;
        List<WallpaperItem> all = Uploads.list(this);
        grid.removeAllViews();
        status.setText(all.size() + " 个本地文件 · 只保存在本机");
        if (all.isEmpty()) {
            TextView empty = MintUi.tv(this, "还没有上传。\n点右上角“＋ 导入”选择图片、GIF 或视频。", 13, MintPalette.TEXT_SUB);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, MintUi.dp(this, 50), 0, MintUi.dp(this, 50));
            grid.addView(empty, new GridLayout.LayoutParams());
            return;
        }
        for (WallpaperItem it : all) {
            WallCard card = new WallCard(this, it, new WallCard.Listener() {
                @Override public void onOpen(WallpaperItem item) {
                    Intent i = new Intent(UploadActivity.this, ViewerActivity.class);
                    i.putExtra("item", item.toJson().toString()); startActivity(i);
                }
                @Override public void onFavorite(WallpaperItem item, boolean nowFavorite) {}
                @Override public void onQuickApply(WallpaperItem item) { Toast.makeText(UploadActivity.this, "打开预览页后可应用", Toast.LENGTH_SHORT).show(); }
            });
            card.setOnLongClickListener(new View.OnLongClickListener() {
                @Override public boolean onLongClick(View v) {
                    new android.app.AlertDialog.Builder(UploadActivity.this)
                            .setTitle(L.tr(UploadActivity.this, "删除本地文件？"))
                            .setMessage(it.title)
                            .setPositiveButton(L.tr(UploadActivity.this, "删除"), new android.content.DialogInterface.OnClickListener() {
                                @Override public void onClick(android.content.DialogInterface d, int w) {
                                    Uploads.remove(UploadActivity.this, it); refresh();
                                }
                            })
                            .setNegativeButton(L.tr(UploadActivity.this, "取消"), null).show();
                    return true;
                }
            });
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = 0; lp.height = GridLayout.LayoutParams.WRAP_CONTENT;
            lp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            lp.setMargins(MintUi.dp(this, 4), MintUi.dp(this, 4), MintUi.dp(this, 4), MintUi.dp(this, 4));
            grid.addView(card, lp);
        }
    }

    @Override public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        recreate();
    }
}
