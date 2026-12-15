package com.clearblue.filemanager;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** 存储分析：谁占地方、哪里有大文件、哪些是重复、哪些空目录。 */
public class AnalyzerActivity extends Activity {

    public static final String EXTRA_DIR = "dir";

    private Palette p;
    private File dir;
    private LinearLayout listBox;
    private TextView tip;
    private int mode = 0;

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
        reload();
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
        titles.addView(Ui.tv(this, getString(R.string.an_title), 17, p.text, true));
        TextView pathTv = Ui.tv(this, dir.getAbsolutePath(), 11.5f, p.textSub);
        pathTv.setSingleLine(true);
        pathTv.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        titles.addView(pathTv);
        bar.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(bar);

        LinearLayout chips = Ui.row(this);
        Ui.pad(chips, this, 12, 4, 12, 8);
        chips.addView(chip(getString(R.string.an_tab_size), 0));
        chips.addView(Ui.hspacer(this, 6));
        chips.addView(chip(getString(R.string.an_tab_large), 1));
        chips.addView(Ui.hspacer(this, 6));
        chips.addView(chip(getString(R.string.an_tab_dup), 2));
        chips.addView(Ui.hspacer(this, 6));
        chips.addView(chip(getString(R.string.an_tab_empty), 3));
        root.addView(chips);

        tip = Ui.tv(this, "", 11.5f, p.textSub);
        Ui.pad(tip, this, 16, 0, 16, 6);
        root.addView(tip);

        listBox = Ui.col(this);
        Ui.pad(listBox, this, 14, 0, 14, 24);
        ScrollView sv = Ui.scroll(this);
        sv.addView(listBox, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return root;
    }

    private View chip(CharSequence label, final int m) {
        final TextView t = Ui.tv(this, label, 12.5f, mode == m ? p.onPrimary : p.chipText, true);
        Ui.pad(t, this, 12, 7, 12, 7);
        t.setBackground(Ui.bg(this, mode == m ? p.primary : p.chipBg, 11));
        t.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                mode = m;
                recreateList();
            }
        });
        return t;
    }

    private void recreateList() {
        // 简单起见重建整页（几个筛选项而已，代价很小）
        setContentView(build());
        reload();
    }

    private void reload() {
        tip.setText(getString(R.string.an_working));
        listBox.removeAllViews();
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<View> views = new ArrayList<View>();
                final String[] tipText = new String[]{""};
                if (mode == 0) {
                    final List<Object[]> items = Files.childrenSizes(dir);
                    long total = 0;
                    for (Object[] o : items) total += (Long) o[1];
                    final long sum = total;
                    for (Object[] o : items) {
                        views.add(sizeRow((File) o[0], (Long) o[1], sum));
                    }
                    tipText[0] = getString(R.string.an_size_tip,
                            items.size(), Files.human(sum));
                } else if (mode == 1) {
                    List<File> items = Files.largeFiles(dir, 50L * 1024 * 1024, 40);
                    for (File f : items) views.add(fileRow(f));
                    tipText[0] = getString(R.string.an_large_tip, items.size());
                } else if (mode == 2) {
                    List<List<File>> groups = Files.duplicates(dir, 40);
                    int count = 0;
                    for (List<File> g : groups) {
                        count += g.size() - 1;
                        for (File f : g) views.add(fileRow(f));
                    }
                    tipText[0] = getString(R.string.an_dup_tip, groups.size(), count);
                } else {
                    List<File> items = Files.emptyDirs(dir, 60);
                    for (File f : items) views.add(fileRow(f));
                    tipText[0] = getString(R.string.an_empty_tip, items.size());
                }
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        tip.setText(tipText[0]);
                        for (View v : views) listBox.addView(v);
                        if (views.isEmpty()) {
                            listBox.addView(Ui.tv(AnalyzerActivity.this,
                                    getString(R.string.an_none), 12.5f, p.textSub));
                        }
                    }
                });
            }
        }, "fm-analyze").start();
    }

    private View sizeRow(final File f, long size, long total) {
        LinearLayout col = Ui.col(this);
        Ui.pad(col, this, 0, 7, 0, 7);
        LinearLayout top = Ui.row(this);
        top.addView(Ui.tv(this, f.getName(), 13, p.text));
        top.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        top.addView(Ui.tv(this, Files.human(size), 12, p.textSub));
        col.addView(top);

        View bar = new View(this);
        bar.setBackground(Ui.bg(this, p.primary, 4));
        int share = total <= 0 ? 0 : (int) Math.max(2, Math.min(100, size * 100 / total));
        LinearLayout barWrap = Ui.row(this);
        barWrap.setBackground(Ui.bg(this, p.surfaceAlt, 4));
        barWrap.addView(bar, new LinearLayout.LayoutParams(0, Ui.dp(this, 6), share));
        barWrap.addView(new View(this), new LinearLayout.LayoutParams(0, Ui.dp(this, 6), 100 - share));
        Ui.pad(barWrap, this, 0, 4, 0, 0);
        col.addView(barWrap);
        col.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (f.isDirectory()) {
                    dir = f;
                    recreateList();
                } else {
                    Intent i = new Intent(AnalyzerActivity.this, ToolsActivity.class);
                    i.putExtra(ToolsActivity.EXTRA_DIR, f.getParent());
                    startActivity(i);
                }
            }
        });
        return col;
    }

    private View fileRow(final File f) {
        LinearLayout row = Ui.row(this);
        Ui.pad(row, this, 0, 8, 0, 8);
        LinearLayout texts = Ui.col(this);
        texts.addView(Ui.tv(this, f.getName(), 12.5f, p.text));
        texts.addView(Ui.tv(this, f.getParent() == null ? "" : f.getParent(), 10.5f, p.textSub));
        row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(Ui.tv(this, Files.human(f.isDirectory()
                ? Files.deepSize(f, 6) : f.length()), 11.5f, p.textSub));
        return row;
    }
}
