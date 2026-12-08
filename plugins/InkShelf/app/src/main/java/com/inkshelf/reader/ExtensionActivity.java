package com.inkshelf.reader;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.activity.ComponentActivity;

import com.inkshelf.extension.ExtensionRuntime;
import com.inkshelf.extension.LoadedExtension;
import com.inkshelf.extension.LoadedSource;
import com.inkshelf.feature.extensions.ExtensionData;
import com.inkshelf.feature.extensions.ExtensionsViewFactory;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

/** 扩展宿主：扫描已安装 APK，或用系统文件选择器直接试加载。 */
public class ExtensionActivity extends ComponentActivity {
    private Palette p;
    private List<LoadedExtension> loaded = new ArrayList<>();
    private LoadedExtension adhoc;
    private boolean scanning;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        p = Palette.of(this);
        getWindow().setStatusBarColor(p.bg); getWindow().setNavigationBarColor(p.bg);
        getWindow().getDecorView().setSystemUiVisibility(p.dark ? 0
                : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        ExtensionRuntime.init(this);
        ExtensionRuntime.configureVersion(com.inkshelf.reader.BuildConfig.VERSION_NAME, com.inkshelf.reader.BuildConfig.VERSION_CODE);
        scan();
    }

    private void scan() {
        if (scanning) return;
        scanning = true;
        render();
        new Thread(() -> {
            List<LoadedExtension> result = ExtensionRuntime.scan();
            runOnUiThread(() -> { loaded = result; scanning = false; render(); });
        }, "ext-scan").start();
    }

    private void render() {
        ExtensionData d = new ExtensionData();
        d.installedCount = loaded.size();
        d.sourceCount = 0; d.failedCount = 0;
        for (LoadedExtension e : loaded) {
            d.sourceCount += e.sources.size();
            if (e.error != null) d.failedCount++;
            ExtensionData.Row row = new ExtensionData.Row();
            row.title = e.label == null || e.label.isEmpty() ? e.packageName : e.label;
            row.subtitle = e.packageName + (e.versionName == null || e.versionName.isEmpty() ? "" : " · v" + e.versionName);
            row.ok = e.error == null && !e.sources.isEmpty();
            row.error = e.error;
            if (row.ok) {
                StringBuilder sb = new StringBuilder();
                for (LoadedSource s : e.sources) {
                    if (sb.length() > 0) sb.append("、");
                    sb.append(s.getName()).append(" (").append(s.getLang()).append(")");
                    if (sb.length() > 220) { sb.append("…"); break; }
                }
                row.detail = e.sources.size() + " 个源：" + sb;
            } else {
                row.detail = "未加载";
            }
            row.key = String.valueOf(d.rows.size());
            d.rows.add(row);
        }
        if (adhoc != null) {
            d.adhocName = adhoc.label + " · " + adhoc.packageName;
            d.adhocStatus = adhoc.error == null ? ("试加载成功，" + adhoc.sources.size() + " 个源") : adhoc.error;
        }
        setContentView(ExtensionsViewFactory.create(this, d, p.dark, this::onAction));
    }

    private void onAction(String id) {
        if (id.equals("rescan")) { scan(); return; }
        if (id.startsWith("open:")) {
            int idx = Integer.parseInt(id.substring(5));
            if (idx < 0 || idx >= loaded.size()) return;
            LoadedExtension e = loaded.get(idx);
            if (e.sources.isEmpty()) return;
            String[] names = new String[e.sources.size()];
            for (int i = 0; i < e.sources.size(); i++) names[i] = e.sources.get(i).getName() + " · " + e.sources.get(i).getLang();
            new android.app.AlertDialog.Builder(this).setTitle("选择扩展源").setItems(names, (d, w) -> {
                LoadedSource src = e.sources.get(w);
                Intent i = new Intent(this, ExtensionBrowseActivity.class);
                i.putExtra("pkg", e.packageName); i.putExtra("sourceId", src.getId());
                i.putExtra("sourceName", src.getName()); startActivity(i);
            }).setNegativeButton("取消", null).show();
            return;
        }
        if (id.equals("pick")) {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/vnd.android.package-archive", "application/octet-stream"});
            startActivityForResult(i, 7001);
        }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != 7001 || resultCode != Activity.RESULT_OK || data == null || data.getData() == null) return;
        final Uri uri = data.getData();
        Tr.toast(this, "正在复制并加载 APK…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            File out = new File(getCacheDir(), "adhoc-extension.apk");
            try (InputStream in = getContentResolver().openInputStream(uri);
                 OutputStream os = new FileOutputStream(out)) {
                byte[] buf = new byte[8192]; int n;
                while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
                LoadedExtension e = ExtensionRuntime.loadApk(out);
                runOnUiThread(() -> { adhoc = e; render(); });
            } catch (Throwable t) {
                runOnUiThread(() -> Tr.toast(this, "读取 APK 失败：" + t.getMessage(), Toast.LENGTH_LONG).show());
            }
        }, "ext-adhoc").start();
    }
}
