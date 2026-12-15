package com.clearblue.filemanager;

import android.app.Activity;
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

/** 双栏浏览：两台「窗格」并排，选中文件直接复制/移动到另一栏，省得来回翻。 */
public class DualPaneActivity extends Activity {

    public static final String EXTRA_DIR = "dir";

    private Palette p;
    private File leftDir;
    private File rightDir;
    private LinearLayout leftBox;
    private LinearLayout rightBox;
    private TextView leftPath;
    private TextView rightPath;
    private File selected;
    private TextView selectedLabel;

    private boolean selectRight = false;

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
        leftDir = path == null ? Files.root() : new File(path);
        if (!leftDir.isDirectory()) leftDir = Files.root();
        rightDir = Files.root();
        setContentView(build());
        reloadBoth();
    }

    private View build() {
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(p.bg);

        LinearLayout bar = Ui.row(this);
        Ui.pad(bar, this, 12, 12, 14, 6);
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
        titles.addView(Ui.tv(this, getString(R.string.dual_title), 17, p.text, true));
        selectedLabel = Ui.tv(this, getString(R.string.dual_none_selected), 11.5f, p.textSub);
        titles.addView(selectedLabel);
        bar.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(bar);

        leftPath = pathLabel();
        rightPath = pathLabel();
        root.addView(pane(getString(R.string.dual_left), leftPath, true));
        root.addView(Ui.divider(this, p));
        root.addView(pane(getString(R.string.dual_right), rightPath, false));

        LinearLayout bottom = Ui.row(this);
        Ui.pad(bottom, this, 10, 8, 10, 10);
        bottom.setBackgroundColor(p.surface);
        bottom.addView(op(getString(R.string.dual_copy), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                transfer(false);
            }
        }));
        bottom.addView(Ui.hspacer(this, 8));
        bottom.addView(op(getString(R.string.dual_move), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                transfer(true);
            }
        }));
        bottom.addView(Ui.hspacer(this, 8));
        bottom.addView(op(getString(R.string.dual_up), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                up(selectRight);
            }
        }));
        root.addView(bottom);
        return root;
    }

    private TextView pathLabel() {
        TextView t = Ui.tv(this, "", 11.5f, p.textSub);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.START);
        Ui.pad(t, this, 14, 5, 14, 5);
        return t;
    }

    private View pane(CharSequence title, final TextView path, final boolean isLeft) {
        LinearLayout wrap = Ui.col(this);
        wrap.addView(Ui.tv(this, title, 11, p.textSub, true));
        wrap.addView(path);

        LinearLayout box = Ui.col(this);
        Ui.pad(box, this, 8, 0, 8, 4);
        if (isLeft) leftBox = box;
        else rightBox = box;

        ScrollView sv = Ui.scroll(this);
        sv.addView(box, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        wrap.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        wrap.addView(Ui.divider(this, p));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        wrap.setLayoutParams(lp);
        wrap.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                selectRight = !isLeft;
                refreshHighlight();
            }
        });
        return wrap;
    }

    private View op(CharSequence label, View.OnClickListener l) {
        TextView t = Ui.tv(this, label, 12.5f, p.onPrimary, true);
        t.setGravity(android.view.Gravity.CENTER);
        Ui.pad(t, this, 10, 10, 10, 10);
        t.setBackground(Ui.bg(this, p.primary, 11));
        t.setOnClickListener(l);
        t.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return t;
    }

    private void reloadBoth() {
        leftPath.setText(leftDir.getAbsolutePath());
        rightPath.setText(rightDir.getAbsolutePath());
        fill(leftBox, leftDir, true);
        fill(rightBox, rightDir, false);
        refreshHighlight();
    }

    private void fill(final LinearLayout box, final File dir, final boolean isLeft) {
        box.removeAllViews();
        File[] kids = dir.listFiles();
        List<File> list = new ArrayList<File>();
        if (kids != null) for (File k : kids) if (!k.getName().startsWith(".")) list.add(k);
        java.util.Collections.sort(list, new java.util.Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                if (a.isDirectory() != b.isDirectory()) return a.isDirectory() ? -1 : 1;
                return a.getName().compareToIgnoreCase(b.getName());
            }
        });
        if (list.isEmpty()) {
            box.addView(Ui.tv(this, getString(R.string.an_none), 12, p.textSub));
            return;
        }
        for (final File f : list) {
            LinearLayout row = Ui.row(this);
            Ui.pad(row, this, 8, 8, 8, 8);
            row.setBackground(Ui.bg(this, f.equals(selected) ? p.surfaceAlt
                    : android.graphics.Color.TRANSPARENT, 9));
            FrameLayout icon = new FrameLayout(this);
            GlyphView g = new GlyphView(this);
            String name = f.getName();
            String ext = Files.ext(name);
            int glyph = f.isDirectory() ? GlyphView.FOLDER
                    : Files.categoryOf(f) == Files.CAT_IMAGE ? GlyphView.IMAGE
                    : Files.categoryOf(f) == Files.CAT_VIDEO ? GlyphView.VIDEO
                    : Files.categoryOf(f) == Files.CAT_AUDIO ? GlyphView.AUDIO
                    : Files.categoryOf(f) == Files.CAT_APK ? GlyphView.APK
                    : Files.categoryOf(f) == Files.CAT_ZIP ? GlyphView.ZIP : GlyphView.FILE;
            g.setGlyph(glyph);
            g.setTint(p.primary);
            icon.addView(g, new FrameLayout.LayoutParams(Ui.dp(this, 16), Ui.dp(this, 16),
                    android.view.Gravity.CENTER));
            row.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 26), Ui.dp(this, 26)));
            row.addView(Ui.hspacer(this, 6));
            LinearLayout texts = Ui.col(this);
            TextView n = Ui.tv(this, name, 12, p.text);
            n.setSingleLine(true);
            n.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
            texts.addView(n);
            texts.addView(Ui.tv(this, f.isDirectory() ? getString(R.string.dual_dir)
                    : Files.human(f.length()) + (ext.length() > 0 ? " · " + ext : ""),
                    10, p.textSub));
            row.addView(texts, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    selectRight = !isLeft;
                    if (f.isDirectory()) {
                        if (isLeft) leftDir = f;
                        else rightDir = f;
                        reloadBoth();
                    } else {
                        selected = f;
                        selectedLabel.setText(getString(R.string.dual_selected, f.getName()));
                        refreshHighlight();
                    }
                }
            });
            box.addView(row);
        }
    }

    private void refreshHighlight() {
        // 只提示「选中了谁」，高亮细化交给 reloadBoth 重新铺
        if (selected != null) {
            selectedLabel.setText(getString(R.string.dual_selected, selected.getName()));
        }
    }

    private void up(boolean right) {
        File dir = right ? rightDir : leftDir;
        File parent = dir.getParentFile();
        if (parent == null || !parent.isDirectory()) {
            toast(R.string.dual_no_up);
            return;
        }
        if (right) rightDir = parent;
        else leftDir = parent;
        reloadBoth();
    }

    private void transfer(final boolean move) {
        if (selected == null) {
            toast(R.string.dual_none_selected);
            return;
        }
        final File src = selected;
        final File target = Files.isInside(leftDir, src) ? rightDir : leftDir;
        if (target.equals(src.getParentFile())) {
            toast(R.string.dual_same_dir);
            return;
        }
        final boolean doMove = move;
        new Thread(new Runnable() {
            @Override
            public void run() {
                File out = null;
                if (doMove) {
                    if (Files.moveTo(src, new File(target, src.getName()))) out = new File(target,
                            src.getName());
                } else {
                    out = Files.copy(src, target);
                }
                final boolean ok = out != null;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        toast(ok ? R.string.dual_done : R.string.status_failed);
                        if (ok) {
                            selected = null;
                            selectedLabel.setText(getString(R.string.dual_none_selected));
                            reloadBoth();
                        }
                    }
                });
            }
        }, "fm-dual").start();
    }

    private void toast(int res) {
        Tr.toast(this, res, Toast.LENGTH_SHORT).show();
    }
}
