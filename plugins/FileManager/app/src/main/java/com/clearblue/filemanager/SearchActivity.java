package com.clearblue.filemanager;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** 全盘搜索：递归子目录，支持正则、最小体积与扩展名过滤。 */
public class SearchActivity extends Activity {

    public static final String EXTRA_DIR = "dir";

    private Palette p;
    private File dir;
    private EditText keyword;
    private EditText extBox;
    private EditText sizeBox;
    private boolean regex;
    private LinearLayout listBox;
    private TextView tip;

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
        titles.addView(Ui.tv(this, getString(R.string.search_title), 17, p.text, true));
        TextView pathTv = Ui.tv(this, dir.getAbsolutePath(), 11.5f, p.textSub);
        pathTv.setSingleLine(true);
        pathTv.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        titles.addView(pathTv);
        bar.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(bar);

        LinearLayout body = Ui.col(this);
        Ui.pad(body, this, 14, 4, 14, 8);

        keyword = new TrEditText(this);
        keyword.setSingleLine(true);
        keyword.setHint(getString(R.string.search_hint));
        keyword.setTextColor(p.text);
        keyword.setHintTextColor(p.textSub);
        keyword.setTextSize(14);
        keyword.setBackground(Ui.bg(this, p.surfaceAlt, 14));
        Ui.pad(keyword, this, 14, 10, 14, 10);
        body.addView(keyword);
        keyword.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (s.length() > 1) doSearch();
            }
        });

        LinearLayout opts = Ui.row(this);
        Ui.pad(opts, this, 0, 8, 0, 0);
        extBox = mini("后缀，如 pdf");
        sizeBox = mini("最小体积 MB");
        opts.addView(extBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        opts.addView(Ui.hspacer(this, 6));
        opts.addView(sizeBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        opts.addView(Ui.hspacer(this, 6));
        final TextView rx = Ui.tv(this, getString(R.string.search_regex), 12, p.chipText, true);
        Ui.pad(rx, this, 10, 8, 10, 8);
        rx.setBackground(Ui.bg(this, p.chipBg, 10));
        rx.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                regex = !regex;
                rx.setTextColor(regex ? p.onPrimary : p.chipText);
                rx.setBackground(Ui.bg(SearchActivity.this, regex ? p.primary : p.chipBg, 10));
                doSearch();
            }
        });
        opts.addView(rx);
        body.addView(opts);

        TextView go = Ui.tv(this, getString(R.string.search_go), 13, p.onPrimary, true);
        Ui.pad(go, this, 16, 9, 16, 9);
        go.setBackground(Ui.bg(this, p.primary, 12));
        go.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                doSearch();
            }
        });
        LinearLayout.LayoutParams goLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        goLp.topMargin = Ui.dp(this, 10);
        body.addView(go, goLp);

        tip = Ui.tv(this, "", 11.5f, p.textSub);
        Ui.pad(tip, this, 0, 8, 0, 4);
        body.addView(tip);

        listBox = Ui.col(this);
        body.addView(listBox);
        ScrollView sv = Ui.scroll(this);
        sv.addView(body, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return root;
    }

    private EditText mini(String hint) {
        EditText e = new TrEditText(this);
        e.setSingleLine(true);
        e.setHint(hint);
        e.setTextSize(11.5f);
        e.setTextColor(p.text);
        e.setHintTextColor(p.textSub);
        e.setBackground(Ui.bg(this, p.surfaceAlt, 10));
        Ui.pad(e, this, 10, 7, 10, 7);
        return e;
    }

    private void doSearch() {
        final String q = keyword.getText().toString().trim();
        final String ext = extBox.getText().toString().trim().replace(".", "");
        long minBytes = 0;
        try {
            minBytes = (long) (Double.parseDouble(sizeBox.getText().toString().trim())
                    * 1024 * 1024);
        } catch (Throwable ignored) {
        }
        final long min = minBytes;
        tip.setText(getString(R.string.search_working));
        listBox.removeAllViews();
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<File> hits = Files.deepSearch(dir, q, regex, min, ext, 120);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        tip.setText(getString(R.string.search_result, hits.size()));
                        for (File f : hits) listBox.addView(row(f));
                        if (hits.isEmpty()) {
                            listBox.addView(Ui.tv(SearchActivity.this,
                                    getString(R.string.search_none), 12.5f, p.textSub));
                        }
                    }
                });
            }
        }, "fm-search").start();
    }

    private View row(final File f) {
        LinearLayout row = Ui.row(this);
        Ui.pad(row, this, 0, 9, 0, 9);
        LinearLayout texts = Ui.col(this);
        texts.addView(Ui.tv(this, f.getName(), 12.5f, p.text));
        texts.addView(Ui.tv(this, f.getParent() == null ? "" : f.getParent(), 10.5f, p.textSub));
        row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(Ui.tv(this, Files.human(f.length()), 11.5f, p.textSub));
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                open(f);
            }
        });
        return row;
    }

    private void open(File f) {
        if (Files.isTexty(f)) {
            Intent i = new Intent(this, EditorActivity.class);
            i.putExtra(EditorActivity.EXTRA_PATH, f.getAbsolutePath());
            startActivity(i);
        } else if (Files.categoryOf(f) == Files.CAT_IMAGE) {
            Intent i = new Intent(this, ImageActivity.class);
            i.putExtra(ImageActivity.EXTRA_PATH, f.getAbsolutePath());
            startActivity(i);
        } else {
            try {
                Intent i = new Intent(Intent.ACTION_VIEW);
                i.setDataAndType(FmProvider.uriFor(this, f), "*/*");
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                startActivity(i);
            } catch (Throwable t) {
                Tr.toast(this, R.string.status_failed, Toast.LENGTH_SHORT).show();
            }
        }
    }
}
