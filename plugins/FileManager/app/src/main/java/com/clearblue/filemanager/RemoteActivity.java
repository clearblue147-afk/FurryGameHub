package com.clearblue.filemanager;

import android.app.Activity;
import android.os.Bundle;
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

/** 远程连接：FTP / SFTP / SMB / WebDAV 登录后浏览目录，点文件就下载到本地。 */
public class RemoteActivity extends Activity {

    public static final String EXTRA_DIR = "dir";

    private Palette p;
    private File localDir;
    private RemoteClient.Conn conn = new RemoteClient.Conn();
    private String currentPath = "/";

    private EditText hostBox;
    private EditText portBox;
    private EditText userBox;
    private EditText passBox;
    private TextView pathView;
    private TextView statusView;
    private LinearLayout listBox;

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
        localDir = path == null ? Files.root() : new File(path);
        if (!localDir.isDirectory()) localDir = Files.root();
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
        titles.addView(Ui.tv(this, getString(R.string.remote_title), 17, p.text, true));
        titles.addView(Ui.tv(this, getString(R.string.remote_local, localDir.getAbsolutePath()),
                11.5f, p.textSub));
        bar.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(bar);

        LinearLayout body = Ui.col(this);
        Ui.pad(body, this, 14, 4, 14, 12);

        LinearLayout protos = Ui.row(this);
        protos.addView(protoChip("FTP", "ftp"));
        protos.addView(Ui.hspacer(this, 6));
        protos.addView(protoChip("SFTP", "sftp"));
        protos.addView(Ui.hspacer(this, 6));
        protos.addView(protoChip("SMB", "smb"));
        protos.addView(Ui.hspacer(this, 6));
        protos.addView(protoChip("WebDAV", "webdav"));
        body.addView(protos);

        hostBox = input(getString(R.string.remote_host), false);
        body.addView(hostBox);
        portBox = input(getString(R.string.remote_port), true);
        portBox.setText(String.valueOf(RemoteClient.defaultPort(conn.proto)));
        body.addView(portBox);
        userBox = input(getString(R.string.remote_user), false);
        body.addView(userBox);
        passBox = input(getString(R.string.remote_pass), true);
        body.addView(passBox);

        TextView connect = Ui.tv(this, getString(R.string.remote_connect), 13, p.onPrimary, true);
        connect.setGravity(android.view.Gravity.CENTER);
        Ui.pad(connect, this, 0, 11, 0, 11);
        connect.setBackground(Ui.bg(this, p.primary, 13));
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cl.topMargin = Ui.dp(this, 10);
        body.addView(connect, cl);
        connect.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                connectAndList("/");
            }
        });

        pathView = Ui.tv(this, "", 11.5f, p.primary, true);
        pathView.setSingleLine(true);
        pathView.setEllipsize(android.text.TextUtils.TruncateAt.START);
        Ui.pad(pathView, this, 0, 12, 0, 4);
        body.addView(pathView);
        statusView = Ui.tv(this, "", 11.5f, p.textSub);
        body.addView(statusView);

        listBox = Ui.col(this);
        body.addView(listBox);

        ScrollView sv = Ui.scroll(this);
        sv.addView(body, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return root;
    }

    private TextView protoChip(CharSequence label, final String proto) {
        final TextView t = Ui.tv(this, label, 12.5f,
                conn.proto.equals(proto) ? p.onPrimary : p.chipText, true);
        Ui.pad(t, this, 13, 7, 13, 7);
        t.setBackground(Ui.bg(this, conn.proto.equals(proto) ? p.primary : p.chipBg, 11));
        t.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                conn.proto = proto;
                if (portBox != null) portBox.setText(String.valueOf(RemoteClient.defaultPort(proto)));
                setContentView(build());
            }
        });
        return t;
    }

    private EditText input(String hint, boolean password) {
        EditText e = new TrEditText(this);
        e.setSingleLine(true);
        e.setHint(hint);
        e.setTextSize(13);
        e.setTextColor(p.text);
        e.setHintTextColor(p.textSub);
        if (password) e.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        e.setBackground(Ui.bg(this, p.surfaceAlt, 12));
        Ui.pad(e, this, 12, 9, 12, 9);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 6);
        e.setLayoutParams(lp);
        return e;
    }

    private void connectAndList(final String path) {
        conn.host = hostBox.getText().toString().trim();
        try {
            conn.port = Integer.parseInt(portBox.getText().toString().trim());
        } catch (Throwable t) {
            conn.port = RemoteClient.defaultPort(conn.proto);
        }
        conn.user = userBox.getText().toString().trim();
        conn.pass = passBox.getText().toString();
        if (conn.host.length() == 0) {
            toast(R.string.remote_need_host);
            return;
        }
        currentPath = path;
        statusView.setText(getString(R.string.remote_working));
        listBox.removeAllViews();
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final List<RemoteClient.Entry> list = RemoteClient.list(conn, currentPath);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            pathView.setText(currentPath);
                            statusView.setText(getString(R.string.remote_count, list.size()));
                            for (RemoteClient.Entry e : list) listBox.addView(row(e));
                            if (list.isEmpty()) {
                                listBox.addView(Ui.tv(RemoteActivity.this,
                                        getString(R.string.an_none), 12, p.textSub));
                            }
                        }
                    });
                } catch (final Throwable t) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            statusView.setText(getString(R.string.remote_fail,
                                    t.getMessage() == null ? t.getClass().getSimpleName()
                                            : t.getMessage()));
                        }
                    });
                }
            }
        }, "fm-remote").start();
    }

    private View row(final RemoteClient.Entry e) {
        LinearLayout row = Ui.row(this);
        Ui.pad(row, this, 0, 9, 0, 9);
        FrameLayout icon = new FrameLayout(this);
        GlyphView g = new GlyphView(this);
        g.setGlyph(e.dir ? GlyphView.FOLDER : GlyphView.FILE);
        g.setTint(p.primary);
        icon.addView(g, new FrameLayout.LayoutParams(Ui.dp(this, 17), Ui.dp(this, 17),
                android.view.Gravity.CENTER));
        row.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 26), Ui.dp(this, 26)));
        row.addView(Ui.hspacer(this, 8));
        LinearLayout texts = Ui.col(this);
        texts.addView(Ui.tv(this, e.name, 12.5f, p.text));
        texts.addView(Ui.tv(this, e.dir ? getString(R.string.dual_dir) : Files.human(e.size),
                10.5f, p.textSub));
        row.addView(texts, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (e.dir) connectAndList(e.path);
                else download(e);
            }
        });
        return row;
    }

    private void download(final RemoteClient.Entry e) {
        statusView.setText(getString(R.string.remote_downloading, e.name));
        new Thread(new Runnable() {
            @Override
            public void run() {
                File target = Files.uniqueTarget(localDir, Files.cleanName(e.name));
                boolean ok = false;
                try {
                    ok = RemoteClient.download(conn, e.path, target);
                } catch (Throwable ignored) {
                }
                final boolean done = ok;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (done) {
                            statusView.setText(getString(R.string.remote_done, e.name));
                            toast(R.string.remote_done_short);
                        } else {
                            statusView.setText(getString(R.string.status_failed));
                        }
                    }
                });
            }
        }, "fm-remote-dl").start();
    }

    private void toast(int res) {
        Tr.toast(this, res, Toast.LENGTH_SHORT).show();
    }
}
