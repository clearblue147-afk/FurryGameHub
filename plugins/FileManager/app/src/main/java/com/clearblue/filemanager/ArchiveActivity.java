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
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** 归档浏览：zip / rar / 7z / tar / tar.gz 都能列出内容，单独解一条或整包解开。 */
public class ArchiveActivity extends Activity {

    public static final String EXTRA_PATH = "path";

    private Palette p;
    private File archive;
    private TextView statusView;
    private LinearLayout listBox;
    private LinearLayout crumbBar;
    private java.util.List<String[]> all = new java.util.ArrayList<String[]>();
    /** 压缩包内的当前目录（'' 表示根）。 */
    private String prefix = "";

    public static void start(Activity a, File f) {
        Intent i = new Intent(a, ArchiveActivity.class);
        i.putExtra(EXTRA_PATH, f.getAbsolutePath());
        a.startActivity(i);
    }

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
        String path = getIntent() == null ? null : getIntent().getStringExtra(EXTRA_PATH);
        if (path == null) {
            finish();
            return;
        }
        archive = new File(path);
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
        TextView name = Ui.tv(this, archive.getName(), 16, p.text, true);
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        titles.addView(name);
        statusView = Ui.tv(this, "", 11.5f, p.textSub);
        titles.addView(statusView);
        bar.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView all = Ui.tv(this, getString(R.string.archive_extract_all), 12, p.onPrimary, true);
        Ui.pad(all, this, 10, 7, 10, 7);
        all.setBackground(Ui.bg(this, p.primary, 10));
        all.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                extractAll();
            }
        });
        bar.addView(all);
        root.addView(bar);

        crumbBar = Ui.row(this);
        Ui.pad(crumbBar, this, 14, 0, 14, 4);
        crumbBar.setVisibility(View.GONE);
        root.addView(crumbBar);

        listBox = Ui.col(this);
        Ui.pad(listBox, this, 14, 4, 14, 24);
        ScrollView sv = Ui.scroll(this);
        sv.addView(listBox, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return root;
    }

    private void load() {
        statusView.setText(getString(R.string.archive_reading));
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<String[]> entries = Files.archiveEntries(archive);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        all = entries;
                        statusView.setText(getString(R.string.archive_count, entries.size()));
                        renderDir();
                    }
                });
            }
        }, "fm-archive").start();
    }

    /** 把当前目录下的条目渲染出来：子目录可点进去，文件可点开预览（不落盘）。 */
    private void renderDir() {
        listBox.removeAllViews();
        java.util.List<String[]> dirEntries = new java.util.ArrayList<String[]>();
        java.util.List<String[]> files = new java.util.ArrayList<String[]>();
        java.util.TreeMap<String, String[]> subdirs = new java.util.TreeMap<String, String[]>();
        for (String[] e : all) {
            String name = e[0];
            if (!name.startsWith(prefix)) continue;
            String rest = name.substring(prefix.length());
            int slash = rest.indexOf('/');
            if (slash >= 0) {
                String dirName = rest.substring(0, slash + 1);
                if (!subdirs.containsKey(dirName)) {
                    subdirs.put(dirName, new String[]{prefix + dirName, "0", "1"});
                }
            } else if (rest.length() > 0) {
                files.add(e);
            }
            if (name.equals(prefix)) continue;
        }
        dirEntries.addAll(subdirs.values());
        dirEntries.addAll(files);

        for (String[] e : dirEntries) listBox.addView(row(e));
        if (dirEntries.isEmpty()) {
            listBox.addView(Ui.tv(this, getString(R.string.archive_unreadable), 12.5f, p.textSub));
        }
        rebuildCrumbs();
    }

    private void rebuildCrumbs() {
        crumbBar.removeAllViews();
        if (prefix.length() == 0) {
            crumbBar.setVisibility(View.GONE);
            return;
        }
        crumbBar.setVisibility(View.VISIBLE);
        TextView back = Ui.tv(this, getString(R.string.archive_up), 11.5f, p.primary, true);
        Ui.pad(back, this, 8, 4, 8, 4);
        back.setBackground(Ui.bg(this, p.chipBg, 9));
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String t = prefix.endsWith("/") ? prefix.substring(0, prefix.length() - 1) : prefix;
                int at = t.lastIndexOf('/');
                prefix = at < 0 ? "" : t.substring(0, at + 1);
                renderDir();
            }
        });
        crumbBar.addView(back);
        TextView where = Ui.tv(this, prefix, 11, p.textSub);
        where.setSingleLine(true);
        where.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.leftMargin = Ui.dp(this, 8);
        crumbBar.addView(where, lp);
    }

    private View row(final String[] e) {
        final String name = e[0];
        boolean dir = "1".equals(e[2]);
        LinearLayout row = Ui.row(this);
        Ui.pad(row, this, 0, 8, 0, 8);
        FrameLayout icon = new FrameLayout(this);
        GlyphView g = new GlyphView(this);
        g.setGlyph(dir ? GlyphView.FOLDER : GlyphView.FILE);
        g.setTint(p.primary);
        icon.addView(g, new FrameLayout.LayoutParams(Ui.dp(this, 16), Ui.dp(this, 16),
                android.view.Gravity.CENTER));
        row.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 24), Ui.dp(this, 24)));
        row.addView(Ui.hspacer(this, 6));
        LinearLayout texts = Ui.col(this);
        TextView n = Ui.tv(this, name, 12, p.text);
        n.setSingleLine(true);
        n.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        texts.addView(n);
        texts.addView(Ui.tv(this, dir ? getString(R.string.dual_dir)
                : Files.human(parseLong(e[1])), 10.5f, p.textSub));
        row.addView(texts, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (!dir) {
            TextView eye = Ui.tv(this, getString(R.string.archive_preview), 11.5f, p.primary, true);
            Ui.pad(eye, this, 9, 5, 9, 5);
            eye.setBackground(Ui.bg(this, p.chipBg, 9));
            row.addView(eye, eyeLp());
            TextView gap = Ui.tv(this, "", 0, 0);
            row.addView(gap, new LinearLayout.LayoutParams(Ui.dp(this, 6), 1));
        }
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (dir) {
                    prefix = name;
                    renderDir();
                } else {
                    previewEntry(name);
                }
            }
        });
        if (!dir) {
            TextView one = Ui.tv(this, getString(R.string.archive_extract_one), 11.5f,
                    p.chipText, true);
            Ui.pad(one, this, 9, 5, 9, 5);
            one.setBackground(Ui.bg(this, p.chipBg, 9));
            one.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    extractOne(name);
                }
            });
            row.addView(one);
        }
        return row;
    }

    private LinearLayout.LayoutParams eyeLp() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    /** 直接读取压缩包里的这一条到缓存目录并打开，不往用户目录解压。 */
    private void previewEntry(final String entry) {
        statusView.setText(getString(R.string.archive_reading));
        new Thread(new Runnable() {
            @Override
            public void run() {
                File dir = new File(getCacheDir(), "archive-preview");
                if (!dir.exists()) dir.mkdirs();
                for (File old : dir.listFiles() == null ? new File[0] : dir.listFiles()) old.delete();
                final boolean ok = Files.extractEntry(archive, entry, dir);
                final File got = new File(dir, new File(entry).getName());
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        statusView.setText(ok ? getString(R.string.archive_preview_note)
                               : getString(R.string.archive_failed));
                        if (!ok || !got.isFile()) {
                            toast(R.string.archive_preview_fail);
                            return;
                        }
                        openPreview(got, entry);
                    }
                });
            }
        }, "fm-archive-preview").start();
    }

    private void openPreview(File f, String entry) {
        int cat = Files.categoryOf(f);
        if (cat == Files.CAT_IMAGE) {
            Intent i = new Intent(this, ImageActivity.class);
            i.putExtra(ImageActivity.EXTRA_PATH, f.getAbsolutePath());
            startActivity(i);
            return;
        }
        if (cat == Files.CAT_VIDEO || cat == Files.CAT_AUDIO) {
            Intent i = new Intent(this, PlayerActivity.class);
            i.putExtra(PlayerActivity.EXTRA_PATH, f.getAbsolutePath());
            startActivity(i);
            return;
        }
        if (Files.isHtml(f)) {
            HtmlActivity.start(this, f);
            return;
        }
        if (Files.isTexty(f)) {
            String text;
            try {
                text = Files.readText(f, 2 * 1024 * 1024);
            } catch (Throwable t) {
                text = "";
            }
            if (text.length() > 20000) text = text.substring(0, 20000)
                    + "\n\n… " + getString(R.string.archive_truncated);
            LinearLayout body = Sheet.body(this, p);
            body.addView(Sheet.title(this, p, entry));
            body.addView(Sheet.note(this, p, getString(R.string.archive_preview_note)));
            TextView viewer = Ui.tv(this, text, 12.5f, p.text);
            viewer.setTextIsSelectable(true);
            viewer.setLineSpacing(Ui.dp(this, 3), 1f);
            body.addView(Sheet.scroll(this, viewer, Sheet.heightDp(this, 0.6f)));
            body.addView(Sheet.tap(Sheet.row(this, p, getString(R.string.action_close),
                    null, p.textSub), new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    // sheet 自己关
                }
            }));
            Sheet.show(this, p, body);
            return;
        }
        // 二进制：不预览，只问要不要解出来
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, entry));
        body.addView(Sheet.note(this, p, getString(R.string.archive_binary_note)));
        final android.app.AlertDialog[] h = new android.app.AlertDialog[1];
        body.addView(Sheet.tap(Sheet.row(this, p,
                getString(R.string.archive_extract_one), null, p.primary),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        h[0].dismiss();
                        extractOne(entry);
                    }
                }));
        h[0] = Sheet.show(this, p, body);
    }

    private long parseLong(String s) {
        try {
            return Long.parseLong(s);
        } catch (Throwable t) {
            return 0;
        }
    }

    private void extractAll() {
        statusView.setText(getString(R.string.archive_working));
        final File dest = archive.getParentFile() == null ? Files.root()
                : archive.getParentFile();
        new Thread(new Runnable() {
            @Override
            public void run() {
                final int count = Files.extractArchive(archive, dest);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        statusView.setText(count >= 0
                                ? getString(R.string.archive_extracted, count)
                                : getString(R.string.archive_failed));
                        toast(count >= 0 ? R.string.archive_extracted_short
                                : R.string.archive_failed);
                    }
                });
            }
        }, "fm-archive-x").start();
    }

    private void extractOne(final String entry) {
        statusView.setText(getString(R.string.archive_working));
        final File dest = archive.getParentFile() == null ? Files.root()
                : archive.getParentFile();
        new Thread(new Runnable() {
            @Override
            public void run() {
                final boolean ok = Files.extractEntry(archive, entry, dest);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        statusView.setText(ok ? getString(R.string.archive_extract_one_done)
                                : getString(R.string.archive_failed));
                    }
                });
            }
        }, "fm-archive-one").start();
    }

    private void toast(int res) {
        Tr.toast(this, res, Toast.LENGTH_SHORT).show();
    }
}
