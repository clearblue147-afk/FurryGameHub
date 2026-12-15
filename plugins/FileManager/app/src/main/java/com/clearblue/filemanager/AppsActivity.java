package com.clearblue.filemanager;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.PermissionInfo;
import android.net.Uri;
import android.os.AsyncTask;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** 应用管理：装机应用列表、备份成 APK、看权限、卸载。 */
public class AppsActivity extends Activity {

    private Palette p;
    private LinearLayout listBox;
    private TextView tip;
    private boolean userOnly = true;

    private static class AppItem {
        String label;
        String pkg;
        long size;
        boolean system;
        android.graphics.drawable.Drawable icon;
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
        titles.addView(Ui.tv(this, getString(R.string.apps_title), 17, p.text, true));
        tip = Ui.tv(this, "", 11.5f, p.textSub);
        titles.addView(tip);
        bar.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView filter = Ui.tv(this, getString(R.string.apps_filter_user), 11.5f, p.chipText, true);
        Ui.pad(filter, this, 10, 6, 10, 6);
        filter.setBackground(Ui.bg(this, p.chipBg, 10));
        final TextView f = filter;
        filter.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                userOnly = !userOnly;
                f.setText(userOnly ? R.string.apps_filter_user : R.string.apps_filter_all);
                load();
            }
        });
        bar.addView(filter);
        root.addView(bar);

        listBox = Ui.col(this);
        Ui.pad(listBox, this, 12, 0, 12, 24);
        ScrollView sv = Ui.scroll(this);
        sv.addView(listBox, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return root;
    }

    private void load() {
        tip.setText(getString(R.string.apps_loading));
        listBox.removeAllViews();
        new AsyncTask<Void, Void, List<AppItem>>() {
            @Override
            protected List<AppItem> doInBackground(Void... voids) {
                PackageManager pm = getPackageManager();
                List<ApplicationInfo> apps = pm.getInstalledApplications(0);
                List<AppItem> out = new ArrayList<AppItem>();
                for (ApplicationInfo ai : apps) {
                    if (userOnly && (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0) continue;
                    AppItem it = new AppItem();
                    it.label = String.valueOf(ai.loadLabel(pm));
                    it.pkg = ai.packageName;
                    it.system = (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
                    try {
                        it.size = new File(ai.sourceDir).length();
                    } catch (Throwable ignored) {
                    }
                    try {
                        it.icon = ai.loadIcon(pm);
                    } catch (Throwable ignored) {
                    }
                    out.add(it);
                }
                Collections.sort(out, new Comparator<AppItem>() {
                    @Override
                    public int compare(AppItem a, AppItem b) {
                        return a.label.compareToIgnoreCase(b.label);
                    }
                });
                return out;
            }

            @Override
            protected void onPostExecute(List<AppItem> items) {
                tip.setText(getString(R.string.apps_count, items.size()));
                for (AppItem it : items) listBox.addView(row(it));
            }
        }.execute();
    }

    private View row(final AppItem it) {
        LinearLayout row = Ui.row(this);
        Ui.pad(row, this, 4, 9, 4, 9);

        FrameLayout iconBox = new FrameLayout(this);
        ImageView iv = new ImageView(this);
        if (it.icon != null) iv.setImageDrawable(it.icon);
        iconBox.addView(iv, new FrameLayout.LayoutParams(Ui.dp(this, 34), Ui.dp(this, 34),
                Gravity.CENTER));
        row.addView(iconBox, new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40)));
        row.addView(Ui.hspacer(this, 8));

        LinearLayout texts = Ui.col(this);
        TextView title = Ui.tv(this, it.label, 13, p.text);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        texts.addView(title);
        texts.addView(Ui.tv(this, it.pkg, 10.5f, p.textSub));
        row.addView(texts, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(Ui.tv(this, Files.human(it.size), 11, p.textSub));
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showActions(it);
            }
        });
        return row;
    }

    private void showActions(final AppItem it) {
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, it.label));
        body.addView(Sheet.note(this, p, it.pkg + " · " + Files.human(it.size)));
        final android.app.AlertDialog[] h = new android.app.AlertDialog[1];

        body.addView(Sheet.tap(Sheet.row(this, p, getString(R.string.apps_backup), null, p.primary),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        h[0].dismiss();
                        backup(it);
                    }
                }));
        body.addView(Sheet.tap(Sheet.row(this, p, getString(R.string.apps_perms), null, p.text),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        h[0].dismiss();
                        showPermissions(it);
                    }
                }));
        body.addView(Sheet.tap(Sheet.row(this, p, getString(R.string.apps_info), null, p.text),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        h[0].dismiss();
                        Intent i = new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.parse("package:" + it.pkg));
                        try {
                            startActivity(i);
                        } catch (Throwable t) {
                            Tr.toast(AppsActivity.this, R.string.status_failed,
                                    Toast.LENGTH_SHORT).show();
                        }
                    }
                }));
        body.addView(Sheet.tap(Sheet.row(this, p, getString(R.string.apps_uninstall), null, p.danger),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        h[0].dismiss();
                        Intent i = new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + it.pkg));
                        try {
                            startActivity(i);
                        } catch (Throwable t) {
                            Tr.toast(AppsActivity.this, R.string.status_failed,
                                    Toast.LENGTH_SHORT).show();
                        }
                    }
                }));
        body.addView(Sheet.tap(Sheet.row(this, p, getString(R.string.action_close), null, p.textSub),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        h[0].dismiss();
                    }
                }));
        h[0] = Sheet.show(this, p, body);
    }

    private void backup(final AppItem it) {
        try {
            PackageInfo info = getPackageManager().getPackageInfo(it.pkg, 0);
            String src = info.applicationInfo.sourceDir;
            File out = new File(Files.root(), it.pkg + "-" + info.versionName + ".apk");
            out = Files.uniqueTarget(Files.root(), out.getName());
            boolean ok = Files.copy(new File(src), Files.root()) != null;
            Tr.toast(this, ok ? getString(R.string.apps_backup_done, out.getName())
                    : getString(R.string.status_failed), Toast.LENGTH_LONG).show();
        } catch (Throwable t) {
            Tr.toast(this, R.string.status_failed, Toast.LENGTH_SHORT).show();
        }
    }

    private void showPermissions(AppItem it) {
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, getString(R.string.apps_perms)));
        LinearLayout list = Ui.col(this);
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(it.pkg,
                    PackageManager.GET_PERMISSIONS);
            String[] perms = pi.requestedPermissions;
            if (perms == null || perms.length == 0) {
                list.addView(Ui.tv(this, getString(R.string.apps_no_perms), 12, p.textSub));
            } else {
                for (String perm : perms) {
                    String label = perm;
                    try {
                        PermissionInfo pii = getPackageManager().getPermissionInfo(perm, 0);
                        CharSequence l = pii.loadLabel(getPackageManager());
                        if (l != null && l.length() > 0) label = l.toString();
                    } catch (Throwable ignored) {
                    }
                    LinearLayout r = Ui.col(this);
                    Ui.pad(r, this, 0, 5, 0, 5);
                    r.addView(Ui.tv(this, label, 12, p.text));
                    r.addView(Ui.tv(this, perm, 10, p.textSub));
                    list.addView(r);
                }
            }
        } catch (Throwable t) {
            list.addView(Ui.tv(this, getString(R.string.status_failed), 12, p.textSub));
        }
        final android.app.AlertDialog[] h = new android.app.AlertDialog[1];
        body.addView(Sheet.scroll(this, list, Sheet.heightDp(this, 0.55f)));
        body.addView(Sheet.tap(Sheet.row(this, p, getString(R.string.action_close), null, p.textSub),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        h[0].dismiss();
                    }
                }));
        h[0] = Sheet.show(this, p, body);
    }
}
