package com.clearblue.homedeck;

import android.app.Activity;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * 「应用移动」：把本机已安装的应用挑进指定页。
 * 只记录包名，应用自己的图标与原桌面位置都不改。
 */
public class AppPickerActivity extends Activity {

    static final String EXTRA_PAGE = "page";
    static final String EXTRA_FOLDER = "folder";

    private DeskConfig cfg;
    private int pageIndex;
    private LinearLayout list;
    private TextView countView;
    private String folderId;
    private final List<Row> rows = new ArrayList<>();
    private final List<Row> visible = new ArrayList<>();

    private static final class Row {
        String pkg;
        String label;
        TextView mark;
        LinearLayout row;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        cfg = DeskConfig.load(this);
        pageIndex = DeskConfig.clamp(getIntent().getIntExtra(EXTRA_PAGE, 0), 0, cfg.pageCount() - 1);
        folderId = getIntent().getStringExtra(EXTRA_FOLDER);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pal = cfg.page(pageIndex).palette;
        root.setBackgroundColor(Palette.c(pal, 1));
        setContentView(root);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setPadding(dp(18), dp(18), dp(18), dp(6));
        root.addView(head, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(this);
        title.setText(folderId != null ? getString(R.string.picker_folder_title)
                : getString(R.string.picker_title) + " · " + getString(R.string.page_n, pageIndex + 1));
        title.setTextSize(19);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(Palette.readable(Palette.c(pal, 3), Palette.c(pal, 1)));
        titleRow.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));

        TextView done = new TextView(this);
        done.setText(R.string.picker_done);
        done.setTextSize(12);
        done.setTypeface(Typeface.DEFAULT_BOLD);
        done.setTextColor(Palette.onAccent(Palette.c(pal, 5)));
        done.setPadding(dp(16), dp(9), dp(16), dp(9));
        GradientDrawable gd = new GradientDrawable();
        gd.setCornerRadius(dp(16));
        gd.setColor(Palette.c(pal, 5));
        done.setBackground(gd);
        done.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        titleRow.addView(done);
        head.addView(titleRow);

        TextView hint = new TextView(this);
        hint.setText(R.string.picker_hint);
        hint.setTextSize(11);
        hint.setTextColor(Palette.c(pal, 4));
        hint.setPadding(0, dp(6), 0, 0);
        head.addView(hint);

        EditText search = new EditText(this);
        search.setHint(R.string.search_hint);
        search.setTextSize(12);
        search.setSingleLine(true);
        search.setTextColor(Palette.c(pal, 3));
        search.setHintTextColor(Palette.c(pal, 4));
        head.addView(search, new LinearLayout.LayoutParams(-1, -2));

        countView = new TextView(this);
        countView.setTextSize(11);
        countView.setTextColor(Palette.c(pal, 5));
        countView.setPadding(0, dp(6), 0, 0);
        head.addView(countView);

        ScrollView scroll = new ScrollView(this);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(14), 0, dp(14), dp(24));
        scroll.addView(list, new LinearLayout.LayoutParams(-1, -2));

        loadAsync();

        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                filter(s.toString());
            }
        });
    }

    private void loadAsync() {
        countView.setText(R.string.loading_apps);
        LoaderTask.load(this, new LoaderTask.Callback() {
            @Override
            public void onLoaded(List<AppInfo> apps) {
                rows.clear();
                for (AppInfo a : apps) {
                    Row r = new Row();
                    r.pkg = a.pkg;
                    r.label = a.label;
                    rows.add(r);
                }
                filter("");
                countView.setText(getString(R.string.picker_all_count, rows.size()));
            }
        });
    }

    private void filter(String query) {
        visible.clear();
        String q = query == null ? "" : query.trim().toLowerCase(Locale.getDefault());
        for (Row r : rows) {
            if (q.isEmpty() || r.label.toLowerCase(Locale.getDefault()).contains(q)
                    || r.pkg.toLowerCase(Locale.getDefault()).contains(q)) {
                visible.add(r);
            }
        }
        list.removeAllViews();
        PackageManager pm = getPackageManager();
        for (Row r : visible) {
            list.addView(makeRow(r, pm));
        }
        if (visible.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(R.string.picker_empty);
            empty.setTextColor(Palette.c(cfg.page(pageIndex).palette, 4));
            empty.setTextSize(12);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, dp(40), 0, 0);
            list.addView(empty, new LinearLayout.LayoutParams(-1, -2));
        }
        updateCount();
    }

    private View makeRow(final Row r, PackageManager pm) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(9), dp(12), dp(9));
        r.row = row;

        ImageView icon = new ImageView(this);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(38), dp(38));
        ilp.rightMargin = dp(12);
        row.addView(icon, ilp);
        IconCache.load(this, icon, r.pkg);

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView name = new TextView(this);
        name.setText(r.label);
        name.setTextSize(13);
        name.setTextColor(Palette.readable(Palette.c(cfg.page(pageIndex).palette, 3),
                Palette.c(cfg.page(pageIndex).palette, 1)));
        name.setMaxLines(1);
        name.setEllipsize(TextUtils.TruncateAt.END);
        texts.addView(name);
        TextView sub = new TextView(this);
        sub.setText(r.pkg);
        sub.setTextSize(9);
        sub.setTextColor(Palette.c(cfg.page(pageIndex).palette, 4));
        sub.setMaxLines(1);
        texts.addView(sub);
        row.addView(texts, new LinearLayout.LayoutParams(0, -2, 1f));

        TextView mark = new TextView(this);
        mark.setTextSize(10);
        mark.setGravity(Gravity.CENTER);
        mark.setPadding(dp(8), dp(4), dp(8), dp(4));
        r.mark = mark;
        row.addView(mark);

        paintState(r);
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (folderId != null) {
                    if (cfg.inFolderDirect(folderId, r.pkg)) {
                        cfg.removeFromFolder(folderId, r.pkg);
                    } else {
                        if (cfg.containsAnywhere(r.pkg)) cfg.removeAppEverywhere(r.pkg);
                        cfg.addAppToFolder(folderId, r.pkg);
                    }
                } else if (cfg.containsAnywhere(r.pkg)) {
                    int[] loc = cfg.locate(r.pkg);
                    int page = loc == null ? 0 : loc[0];
                    toast(getString(R.string.picker_already, page + 1));
                    return;
                } else {
                    cfg.addApp(pageIndex, r.pkg);
                }
                cfg.save(AppPickerActivity.this);
                paintState(r);
                updateCount();
            }
        });

        row.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                if (folderId == null && cfg.containsAnywhere(r.pkg)) {
                    new HdDialog.Builder(AppPickerActivity.this)
                            .setTitle(R.string.picker_remove)
                            .setMessage(r.label)
                            .setPositiveButton(android.R.string.ok, new DialogInterface.OnClickListener() {
                                @Override
                                public void onClick(DialogInterface d, int w) {
                                    cfg.removeAppEverywhere(r.pkg);
                                    cfg.save(AppPickerActivity.this);
                                    paintState(r);
                                    updateCount();
                                }
                            })
                            .setNegativeButton(android.R.string.cancel, null)
                            .show();
                    return true;
                }
                return false;
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(7);
        row.setLayoutParams(lp);
        return row;
    }

    private void paintState(Row r) {
        int pal = cfg.page(pageIndex).palette;
        boolean on = folderId != null ? cfg.inFolderDirect(folderId, r.pkg) : cfg.containsAnywhere(r.pkg);
        r.mark.setText(on ? getString(R.string.in_desk) : getString(R.string.add_to_desk));
        r.mark.setTextColor(on ? Palette.onAccent(Palette.c(pal, 5)) : Palette.c(pal, 5));
        GradientDrawable gd = new GradientDrawable();
        gd.setCornerRadius(dp(10));
        gd.setColor(on ? Palette.c(pal, 5) : 0x14FFFFFF);
        if (!on) gd.setStroke(dp(1), Palette.c(pal, 7));
        r.mark.setBackground(gd);

        GradientDrawable rowBg = new GradientDrawable();
        rowBg.setCornerRadius(dp(14));
        rowBg.setColor(on ? withAlpha(Palette.c(pal, 5), 0x2A) : 0x0FFFFFFF);
        r.row.setBackground(rowBg);
    }

    private void updateCount() {
        int n = 0;
        for (Row r : rows) {
            if (folderId != null ? cfg.inFolderDirect(folderId, r.pkg) : cfg.containsAnywhere(r.pkg)) n++;
        }
        countView.setText(getString(R.string.picker_count, n));
    }

    private int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | (alpha << 24);
    }

    private void toast(String msg) {
        HdToast.show(this, msg);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
