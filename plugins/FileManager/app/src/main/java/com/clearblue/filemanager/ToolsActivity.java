package com.clearblue.filemanager;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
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

/** 工具中心：把文件管理器里那些「小众但好用」的功能都摆在一页。 */
public class ToolsActivity extends Activity {

    public static final String EXTRA_DIR = "dir";

    private Palette p;
    private File dir;
    private LinearLayout statusRow;
    private TextView statusView;

    public static void start(Context c, File dir) {
        Intent i = new Intent(c, ToolsActivity.class);
        i.putExtra(EXTRA_DIR, dir == null ? null : dir.getAbsolutePath());
        c.startActivity(i);
    }

    @Override
    protected void attachBaseContext(Context base) {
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
        Ui.pad(bar, this, 12, 12, 14, 10);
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
        titles.addView(Ui.tv(this, getString(R.string.tools_title), 18, p.text, true));
        TextView pathTv = Ui.tv(this, dir.getAbsolutePath(), 11.5f, p.textSub);
        pathTv.setSingleLine(true);
        pathTv.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        titles.addView(pathTv);
        bar.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(bar);
        root.addView(Ui.divider(this, p));

        LinearLayout body = Ui.col(this);
        Ui.pad(body, this, 14, 12, 14, 20);

        statusRow = Ui.col(this);
        statusView = Ui.tv(this, "", 12, p.textSub);
        statusRow.addView(statusView);
        statusRow.setVisibility(View.GONE);
        body.addView(statusRow);

        body.addView(group(getString(R.string.tools_group_analysis)));
        body.addView(entry(GlyphView.FOLDER, getString(R.string.tools_analyzer),
                getString(R.string.tools_analyzer_sub), new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        Intent i = new Intent(ToolsActivity.this, AnalyzerActivity.class);
                        i.putExtra(AnalyzerActivity.EXTRA_DIR, dir.getAbsolutePath());
                        startActivity(i);
                    }
                }));
        body.addView(entry(GlyphView.SEARCH, getString(R.string.tools_search),
                getString(R.string.tools_search_sub), new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        Intent i = new Intent(ToolsActivity.this, SearchActivity.class);
                        i.putExtra(SearchActivity.EXTRA_DIR, dir.getAbsolutePath());
                        startActivity(i);
                    }
                }));

        body.addView(group(getString(R.string.tools_group_browse)));
        body.addView(entry(GlyphView.COPY, getString(R.string.tools_dual),
                getString(R.string.tools_dual_sub), new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        Intent i = new Intent(ToolsActivity.this, DualPaneActivity.class);
                        i.putExtra(DualPaneActivity.EXTRA_DIR, dir.getAbsolutePath());
                        startActivity(i);
                    }
                }));
        body.addView(entry(GlyphView.FOLDER, getString(R.string.tools_gallery),
                getString(R.string.tools_gallery_sub), new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        Intent i = new Intent(ToolsActivity.this, GalleryActivity.class);
                        i.putExtra(GalleryActivity.EXTRA_DIR, dir.getAbsolutePath());
                        startActivity(i);
                    }
                }));
        body.addView(entry(GlyphView.INFO, getString(R.string.tools_apps),
                getString(R.string.tools_apps_sub), new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        startActivity(new Intent(ToolsActivity.this, AppsActivity.class));
                    }
                }));

        body.addView(entry(GlyphView.ZIP, getString(R.string.tools_archive),
                getString(R.string.tools_archive_sub), new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        pickArchive();
                    }
                }));

        body.addView(group(getString(R.string.tools_group_transfer)));
        body.addView(entry(GlyphView.SHARE, getString(R.string.tools_remote),
                getString(R.string.tools_remote_sub), new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        Intent i = new Intent(ToolsActivity.this, RemoteActivity.class);
                        i.putExtra(RemoteActivity.EXTRA_DIR, dir.getAbsolutePath());
                        startActivity(i);
                    }
                }));
        body.addView(entry(GlyphView.SHARE, getString(R.string.tools_server),
                getString(R.string.tools_server_sub), new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        Intent i = new Intent(ToolsActivity.this, WebServerActivity.class);
                        i.putExtra(WebServerActivity.EXTRA_DIR, dir.getAbsolutePath());
                        startActivity(i);
                    }
                }));

        body.addView(group(getString(R.string.tools_group_tools)));
        body.addView(entry(GlyphView.INFO, getString(R.string.tools_checksum),
                getString(R.string.tools_checksum_sub), new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showChecksum();
                    }
                }));
        body.addView(entry(GlyphView.COPY, getString(R.string.tools_split),
                getString(R.string.tools_split_sub), new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showSplit();
                    }
                }));
        body.addView(entry(GlyphView.FILE, getString(R.string.tools_merge),
                getString(R.string.tools_merge_sub), new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        doMerge();
                    }
                }));
        body.addView(entry(GlyphView.STAR, getString(R.string.tools_encrypt),
                getString(R.string.tools_encrypt_sub), new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showCrypto(true);
                    }
                }));
        body.addView(entry(GlyphView.STAR, getString(R.string.tools_decrypt),
                getString(R.string.tools_decrypt_sub), new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showCrypto(false);
                    }
                }));
        body.addView(entry(GlyphView.ZIP, getString(R.string.tools_targz),
                getString(R.string.tools_targz_sub), new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        packDirTarGz();
                    }
                }));

        LinearLayout wrap = Ui.col(this);
        wrap.addView(body);
        ScrollView sv = Ui.scroll(this);
        sv.addView(wrap, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return root;
    }

    private View group(CharSequence title) {
        TextView t = Ui.tv(this, title, 12, p.textSub, true);
        Ui.pad(t, this, 4, 14, 0, 6);
        return t;
    }

    private View entry(int glyph, CharSequence title, CharSequence sub, View.OnClickListener l) {
        LinearLayout row = Ui.row(this);
        Ui.rowSurface(this, row, p, 14);
        Ui.pad(row, this, 12, 11, 12, 11);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, 8);
        row.setLayoutParams(lp);

        FrameLayout icon = new FrameLayout(this);
        icon.setBackground(Ui.bg(this, p.surfaceAlt, 11));
        GlyphView g = new GlyphView(this);
        g.setGlyph(glyph);
        g.setTint(p.primary);
        icon.addView(g, new FrameLayout.LayoutParams(Ui.dp(this, 18), Ui.dp(this, 18), Gravity.CENTER));
        row.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 34), Ui.dp(this, 34)));
        row.addView(Ui.hspacer(this, 11));

        LinearLayout texts = Ui.col(this);
        texts.addView(Ui.tv(this, title, 14, p.text, true));
        texts.addView(Ui.tv(this, sub, 11.5f, p.textSub));
        row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.setOnClickListener(l);
        Ui.clickable(this, row, p, 14);
        return row;
    }

    // ---------- 校验和 ----------

    private void showChecksum() {
        pickFile(getString(R.string.tools_checksum));
    }

    private View kv(String k, String v) {
        LinearLayout row = Ui.col(this);
        Ui.pad(row, this, 0, 6, 0, 6);
        row.addView(Ui.tv(this, k, 11.5f, p.textSub));
        TextView val = Ui.tv(this, v == null ? "—" : v, 12, p.text);
        val.setTextIsSelectable(true);
        row.addView(val);
        return row;
    }

    // ---------- 拆分 ----------

    private void showSplit() {
        pickFile(getString(R.string.tools_split));
    }

    private void doMerge() {
        List<File> parts = new ArrayList<File>();
        File[] kids = dir.listFiles();
        if (kids != null) {
            for (File k : kids) {
                if (k.isFile() && k.getName().matches(".*\\.part\\d+$")) parts.add(k);
            }
        }
        if (parts.size() < 2) {
            toast(R.string.tools_merge_none);
            return;
        }
        final List<File> list = parts;
        setStatus(getString(R.string.tools_working));
        new Thread(new Runnable() {
            @Override
            public void run() {
                File out = Files.merge(list, dir, null);
                final String name = out == null ? null : out.getName();
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        setStatus(name == null ? getString(R.string.status_failed)
                                : getString(R.string.tools_merge_done, name));
                    }
                });
            }
        }, "fm-merge").start();
    }

    // ---------- 加密 / 解密 ----------

    private void showCrypto(boolean encrypt) {
        pickFile(getString(encrypt ? R.string.tools_encrypt : R.string.tools_decrypt));
    }

    /** 选一个压缩包进归档浏览。 */
    private void pickArchive() {
        File[] kids = dir.listFiles();
        final java.util.List<File> archives = new ArrayList<File>();
        if (kids != null) {
            for (File k : kids) if (k.isFile() && Files.isArchive(k)) archives.add(k);
        }
        if (archives.isEmpty()) {
            toast(R.string.tools_no_files);
            return;
        }
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, getString(R.string.tools_archive)));
        LinearLayout list = Ui.col(this);
        final android.app.AlertDialog[] h = new android.app.AlertDialog[1];
        for (final File f : archives) {
            LinearLayout row = Sheet.row(this, p, f.getName(), Files.human(f.length()), p.text);
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    h[0].dismiss();
                    ArchiveActivity.start(ToolsActivity.this, f);
                }
            });
            list.addView(row);
        }
        body.addView(Sheet.scroll(this, list, Sheet.heightDp(this, 0.55f)));
        h[0] = Sheet.show(this, p, body);
    }

    private void packDirTarGz() {
        setStatus(getString(R.string.tools_working));
        final File target = dir;
        new Thread(new Runnable() {
            @Override
            public void run() {
                File out = Files.tarGz(java.util.Collections.singletonList(target),
                        target.getParentFile() == null ? target : target.getParentFile(),
                        target.getName());
                final String name = out == null ? null : out.getName();
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        setStatus(name == null ? getString(R.string.status_failed)
                                : getString(R.string.tools_targz_done, name));
                    }
                });
            }
        }, "fm-targz").start();
    }

    // ---------- 选择文件 ----------

    private File pickFile(CharSequence title) {
        List<File> files = new ArrayList<File>();
        File[] kids = dir.listFiles();
        if (kids != null) {
            for (File k : kids) if (k.isFile()) files.add(k);
        }
        if (files.size() == 0) {
            toast(R.string.tools_no_files);
            return null;
        }
        final File[] chosen = new File[1];
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, title));
        LinearLayout list = Ui.col(this);
        final android.app.AlertDialog[] h = new android.app.AlertDialog[1];
        for (final File f : files) {
            LinearLayout row = Sheet.row(this, p, f.getName(), Files.human(f.length()), p.text);
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    chosen[0] = f;
                    h[0].dismiss();
                    onPicked(f, title);
                }
            });
            list.addView(row);
        }
        body.addView(Sheet.scroll(this, list, Sheet.heightDp(this, 0.55f)));
        h[0] = Sheet.show(this, p, body);
        return null;
    }

    /** 选中后按调用方决定干什么（用「标题」反查，避免再存一份状态）。 */
    private void onPicked(File f, CharSequence title) {
        String t = title.toString();
        if (t.equals(getString(R.string.tools_checksum))) {
            runChecksum(f);
        } else if (t.equals(getString(R.string.tools_split))) {
            runSplit(f);
        } else if (t.equals(getString(R.string.tools_encrypt))
                || t.equals(getString(R.string.tools_decrypt))) {
            runCrypto(f, t.equals(getString(R.string.tools_encrypt)));
        }
    }

    private void runChecksum(final File f) {
        setStatus(getString(R.string.tools_working));
        new Thread(new Runnable() {
            @Override
            public void run() {
                final String md5 = Files.checksum(f, "MD5");
                final String sha1 = Files.checksum(f, "SHA-1");
                final String sha256 = Files.checksum(f, "SHA-256");
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        LinearLayout body = Sheet.body(ToolsActivity.this, p);
                        body.addView(Sheet.title(ToolsActivity.this, p, f.getName()));
                        LinearLayout list = Ui.col(ToolsActivity.this);
                        list.addView(kv("MD5", md5));
                        list.addView(kv("SHA-1", sha1));
                        list.addView(kv("SHA-256", sha256));
                        body.addView(Sheet.scroll(ToolsActivity.this, list,
                                Sheet.heightDp(ToolsActivity.this, 0.4f)));
                        final android.app.AlertDialog[] h = new android.app.AlertDialog[1];
                        body.addView(Sheet.tap(Sheet.row(ToolsActivity.this, p,
                                getString(R.string.tools_copy_hash), null, p.primary),
                                new View.OnClickListener() {
                                    @Override
                                    public void onClick(View v) {
                                        android.content.ClipboardManager cm =
                                                (android.content.ClipboardManager) getSystemService(
                                                        Context.CLIPBOARD_SERVICE);
                                        if (cm != null) {
                                            cm.setPrimaryClip(android.content.ClipData.newPlainText(
                                                    "sha256", sha256 == null ? "" : sha256));
                                            toast(R.string.tools_copied);
                                        }
                                        h[0].dismiss();
                                    }
                                }));
                        body.addView(Sheet.tap(Sheet.row(ToolsActivity.this, p,
                                getString(R.string.action_close), null, p.textSub),
                                new View.OnClickListener() {
                                    @Override
                                    public void onClick(View v) {
                                        h[0].dismiss();
                                    }
                                }));
                        setStatus("");
                        h[0] = Sheet.show(ToolsActivity.this, p, body);
                    }
                });
            }
        }, "fm-checksum").start();
    }

    private void runSplit(final File f) {
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, getString(R.string.tools_split)));
        body.addView(Sheet.note(this, p, getString(R.string.tools_split_note)));
        final EditText mb = numInput("4");
        body.addView(mb);
        final android.app.AlertDialog[] h = new android.app.AlertDialog[1];
        body.addView(Sheet.tap(Sheet.row(this, p, getString(R.string.action_ok), null, p.primary),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        long partBytes = (long) (parseInt(mb.getText().toString(), 4) * 1024 * 1024);
                        h[0].dismiss();
                        setStatus(getString(R.string.tools_working));
                        new Thread(new Runnable() {
                            @Override
                            public void run() {
                                final List<File> parts = Files.split(f,
                                        f.getParentFile(), partBytes);
                                runOnUiThread(new Runnable() {
                                    @Override
                                    public void run() {
                                        setStatus(getString(R.string.tools_split_done, parts.size()));
                                    }
                                });
                            }
                        }, "fm-split").start();
                    }
                }));
        body.addView(Sheet.tap(Sheet.row(this, p, getString(R.string.action_cancel), null, p.textSub),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        h[0].dismiss();
                    }
                }));
        h[0] = Sheet.show(this, p, body);
    }

    private void runCrypto(final File f, final boolean encrypt) {
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, getString(encrypt
                ? R.string.tools_encrypt : R.string.tools_decrypt)));
        body.addView(Sheet.note(this, p, getString(R.string.tools_crypto_note)));
        final EditText pass = new TrEditText(this);
        pass.setSingleLine(true);
        pass.setHint(getString(R.string.tools_password));
        pass.setTextColor(p.text);
        pass.setHintTextColor(p.textSub);
        pass.setBackground(Ui.bg(this, p.surfaceAlt, 12));
        Ui.pad(pass, this, 12, 10, 12, 10);
        body.addView(pass);
        final android.app.AlertDialog[] h = new android.app.AlertDialog[1];
        body.addView(Sheet.tap(Sheet.row(this, p, getString(R.string.action_ok), null, p.primary),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        String pw = pass.getText().toString();
                        h[0].dismiss();
                        if (pw.length() == 0) {
                            toast(R.string.tools_password_empty);
                            return;
                        }
                        setStatus(getString(R.string.tools_working));
                        new Thread(new Runnable() {
                            @Override
                            public void run() {
                                File out = encrypt ? Files.aesEncrypt(f, pw)
                                        : Files.aesDecrypt(f, pw);
                                final String name = out == null ? null : out.getName();
                                runOnUiThread(new Runnable() {
                                    @Override
                                    public void run() {
                                        setStatus(name == null
                                                ? getString(encrypt ? R.string.tools_encrypt_fail
                                                : R.string.tools_decrypt_fail)
                                                : getString(R.string.tools_crypto_done, name));
                                    }
                                });
                            }
                        }, "fm-crypto").start();
                    }
                }));
        body.addView(Sheet.tap(Sheet.row(this, p, getString(R.string.action_cancel), null, p.textSub),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        h[0].dismiss();
                    }
                }));
        h[0] = Sheet.show(this, p, body);
    }

    private EditText numInput(String initial) {
        EditText e = new TrEditText(this);
        e.setText(initial);
        e.setSingleLine(true);
        e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        e.setTextColor(p.text);
        e.setBackground(Ui.bg(this, p.surfaceAlt, 12));
        Ui.pad(e, this, 12, 10, 12, 10);
        return e;
    }

    private int parseInt(String s, int fallback) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Throwable t) {
            return fallback;
        }
    }

    private void setStatus(String s) {
        if (statusView == null) return;
        statusView.setText(s);
        statusRow.setVisibility(s == null || s.length() == 0 ? View.GONE : View.VISIBLE);
    }

    private void toast(int res) {
        Tr.toast(this, res, Toast.LENGTH_SHORT).show();
    }
}
