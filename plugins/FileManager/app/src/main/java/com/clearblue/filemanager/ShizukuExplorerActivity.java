package com.clearblue.filemanager;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

import rikka.shizuku.Shizuku;

/**
 * Shizuku 文件浏览：只有用户装了 Shizuku 并且服务在跑时才走这里。
 * 通过 Shizuku 的 shell 进程读写 Android/data、Android/obb，
 * 普通应用权限碰不到这两个目录。
 */
public class ShizukuExplorerActivity extends Activity {

    private static final String ROOT = "/storage/emulated/0/Android/data";
    private static final int REQ_PERM = 3001;

    private Palette p;
    private String path = ROOT;
    private LinearLayout list;
    private TextView pathView;
    private final List<String[]> entries = new ArrayList<String[]>();

    public static void start(Context c) {
        Intent i = new Intent(c, ShizukuExplorerActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        c.startActivity(i);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        
        SpringStyle.install(this);
String t = LocaleHelper.theme(this);
        boolean dark = "dark".equals(t) || (!"light".equals(t) && Palette.systemDark(this));
        setTheme(dark ? R.style.Theme_FM_Dark : R.style.Theme_FM_Light);
        p = Palette.of(this);
        setContentView(build());
        if (!ensurePermission()) return;
        load(path);
    }

    private View build() {
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(p.bg);
        LinearLayout bar = Ui.row(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        Ui.pad(bar, this, 12, 12, 12, 8);
        TextView back = Ui.tv(this, "‹", 24, p.text, true);
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        bar.addView(back, new LinearLayout.LayoutParams(Ui.dp(ShizukuExplorerActivity.this, 36),
                Ui.dp(ShizukuExplorerActivity.this, 36)));
        bar.addView(Ui.tv(this, "Shizuku · Android/data", 16, p.text, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView refresh = Ui.tv(this, "刷新", 12, p.primary, true);
        refresh.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { load(path); }
        });
        bar.addView(refresh);
        root.addView(bar);

        pathView = Ui.tv(this, ROOT, 11.5f, p.textSub);
        Ui.pad(pathView, this, 16, 0, 16, 8);
        root.addView(pathView);

        list = Ui.col(this);
        ScrollView sv = Ui.scroll(this);
        sv.addView(list, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return root;
    }

    private boolean ensurePermission() {
        if (!Shizuku.pingBinder()) {
            toast("Shizuku 服务没在运行，先去打开它");
            return false;
        }
        if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) return true;
        Shizuku.addRequestPermissionResultListener(new Shizuku.OnRequestPermissionResultListener() {
            @Override
            public void onRequestPermissionResult(int requestCode, int grantResult) {
                if (requestCode == REQ_PERM
                        && grantResult == PackageManager.PERMISSION_GRANTED) {
                    load(path);
                } else {
                    toast("没有拿到 Shizuku 授权");
                }
            }
        });
        Shizuku.requestPermission(REQ_PERM);
        return false;
    }

    private void load(final String dir) {
        new Thread(new Runnable() {
            @Override public void run() {
                final List<String[]> got = new ArrayList<String[]>();
                String out = sh("ls -la " + q(dir));
                if (out != null) {
                    for (String line : out.split("\\n")) {
                        if (line.trim().length() == 0 || line.startsWith("total ")) continue;
                        String[] f = line.split("\\s+", 8);
                        if (f.length < 8) continue;
                        String name = f[7];
                        if (".".equals(name) || "..".equals(name)) continue;
                        boolean isDir = f[0].startsWith("d");
                        got.add(new String[]{name, isDir ? "1" : "0"});
                    }
                }
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        path = dir;
                        pathView.setText(dir);
                        list.removeAllViews();
                        entries.clear();
                        entries.addAll(got);
                        if (got.isEmpty()) {
                            list.addView(Ui.tv(ShizukuExplorerActivity.this,
                                    "读不到内容。检查 Shizuku 是否运行、是否给了授权。", 13, p.textSub));
                            return;
                        }
                        for (final String[] e : got) {
                            list.addView(row(e[0], "1".equals(e[1])));
                        }
                    }
                });
            }
        }, "shizuku-ls").start();
    }

    private View row(final String name, final boolean dir) {
        LinearLayout r = Ui.row(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        Ui.pad(r, this, 16, 12, 16, 12);
        r.setBackground(Ui.bg(this, p.surface, 0));
        TextView icon = Ui.tv(this, dir ? "▸" : "·", 14, p.primary, true);
        r.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 22),
                ViewGroup.LayoutParams.WRAP_CONTENT));
        r.addView(Ui.tv(this, name, 14, p.text),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (dir) load(path.endsWith("/") ? path + name : path + "/" + name);
                else readFile(name);
            }
        });
        r.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) {
                actions(name, dir);
                return true;
            }
        });
        return r;
    }

    private void readFile(String name) {
        String full = path.endsWith("/") ? path + name : path + "/" + name;
        String text = sh("cat " + q(full) + " 2>/dev/null | head -c 200000");
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, name));
        body.addView(Sheet.note(this, p, text == null || text.length() == 0 ? "空文件或不是文本" : text));
        final AlertDialog[] hold = new AlertDialog[1];
        LinearLayout close = Sheet.row(this, p, "关闭", null, p.textSub);
        Sheet.tap(close, new View.OnClickListener() {
            @Override public void onClick(View v) { if (hold[0] != null) hold[0].dismiss(); }
        });
        body.addView(close);
        hold[0] = Sheet.show(this, p, body, Sheet.heightDp(this, 0.7f));
    }

    private void actions(final String name, final boolean dir) {
        final String full = path.endsWith("/") ? path + name : path + "/" + name;
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, name));
        final AlertDialog[] hold = new AlertDialog[1];
        String[] items = {"重命名", "删除", dir ? "进入" : "查看"};
        for (int i = 0; i < items.length; i++) {
            final int which = i;
            LinearLayout row = Sheet.row(this, p, items[i], null, p.text);
            Sheet.tap(row, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (hold[0] != null) hold[0].dismiss();
                    if (which == 0) rename(full, name);
                    else if (which == 1) { sh("rm -rf " + q(full)); load(path); }
                    else if (dir) load(full);
                    else readFile(name);
                }
            });
            body.addView(row);
        }
        LinearLayout close = Sheet.row(this, p, "取消", null, p.textSub);
        Sheet.tap(close, new View.OnClickListener() {
            @Override public void onClick(View v) { if (hold[0] != null) hold[0].dismiss(); }
        });
        body.addView(close);
        hold[0] = Sheet.show(this, p, body);
    }

    private void rename(final String full, String old) {
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, "重命名"));
        final EditText e = new TrEditText(this);
        e.setText(old);
        e.setSingleLine(true);
        e.setTextColor(p.text);
        e.setHintTextColor(p.textSub);
        e.setBackground(Ui.bg(this, p.surfaceAlt, 12));
        e.setPadding(Ui.dp(this, 12), Ui.dp(this, 9), Ui.dp(this, 12), Ui.dp(this, 9));
        body.addView(e);
        final AlertDialog[] hold = new AlertDialog[1];
        LinearLayout ok = Sheet.row(this, p, "确定", null, p.primary);
        Sheet.tap(ok, new View.OnClickListener() {
            @Override public void onClick(View v) {
                String nn = e.getText().toString().trim();
                if (nn.length() == 0) return;
                String to = path.endsWith("/") ? path + nn : path + "/" + nn;
                sh("mv " + q(full) + " " + q(to));
                if (hold[0] != null) hold[0].dismiss();
                load(path);
            }
        });
        LinearLayout cancel = Sheet.row(this, p, "取消", null, p.textSub);
        Sheet.tap(cancel, new View.OnClickListener() {
            @Override public void onClick(View v) { if (hold[0] != null) hold[0].dismiss(); }
        });
        body.addView(ok);
        body.addView(cancel);
        hold[0] = Sheet.show(this, p, body);
    }

    /** 通过 Shizuku 的 shell 进程执行；没有授权就返回 null。 */
    private String sh(String cmd) {
        try {
            java.lang.reflect.Method m = Shizuku.class.getDeclaredMethod(
                    "newProcess", String[].class, String[].class, String.class);
            m.setAccessible(true);
            Process proc = (Process) m.invoke(null,
                    new String[]{"sh", "-c", cmd}, null, null);
            BufferedReader r = new BufferedReader(new InputStreamReader(proc.getInputStream()));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) sb.append(line).append('\n');
            r.close();
            proc.waitFor();
            return sb.toString();
        } catch (Throwable t) {
            return null;
        }
    }

    private String q(String s) {
        return "'" + s.replace("'", "'\\''") + "'";
    }

    private void toast(String s) {
        Tr.toast(this, s, Toast.LENGTH_SHORT).show();
    }
}
