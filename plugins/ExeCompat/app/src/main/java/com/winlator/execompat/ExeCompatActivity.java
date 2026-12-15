package com.winlator.execompat;

import android.Manifest;
import android.app.Activity;
import android.app.Dialog;
import android.app.ProgressDialog;
import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.drawable.Icon;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.EditText;
import android.text.InputType;
import android.content.DialogInterface;
import java.util.concurrent.atomic.AtomicBoolean;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.documentfile.provider.DocumentFile;
import androidx.core.content.FileProvider;

import com.winlator.MainActivity;
import com.winlator.R;
import com.winlator.XServerDisplayActivity;
import com.winlator.container.Container;
import com.winlator.container.ContainerManager;
import com.winlator.core.StringUtils;
import com.winlator.core.WineUtils;
import com.winlator.xenvironment.RootFS;
import com.winlator.xenvironment.RootFSInstaller;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;

public class ExeCompatActivity extends AppCompatActivity {
    private boolean engineInitializing = false;
    private static final int REQ_IMPORT_SINGLE = 2001;
    private static final int REQ_IMPORT_ZIP = 2003;
    private static final int REQ_IMPORT_MSI = 2004;
    private static final int REQ_IMPORT_FOLDER = 2005;
    private static final int REQ_STORAGE = 2006;
    private static final int REQ_ALL_FILES = 2007;
    private static final int REQ_NOTIFICATION = 2002;
    private static final int REQ_PUBLIC_TREE = 2009;
    private static final int REQ_PUBLIC_TREE_FONTS = 2010;
    private static final int REQ_IMPORT_RECORDS = 2008;

    private FrameLayout content;
    private TextView tabEngine, tabCompat, tabSettings;
    private int page;
    private SharedPreferences prefs;
    private AppStore store;
    private final List<AppStore.AppEntry> apps = new ArrayList<>();
    private AppStore.AppEntry pendingEntry;
    private String searchQuery = "";
    private boolean floatSuppressed;
    private int filterMode = 0;
    private int sortMode = 0;
    private boolean selectionMode = false;
    private final java.util.LinkedHashSet<String> selectedIds = new java.util.LinkedHashSet<>();
    private final List<Uri> folderQueueUris = new ArrayList<>();
    private final List<String> folderQueueNames = new ArrayList<>();
    private final List<Uri> batchUris = new ArrayList<>();
    private final List<String> batchModes = new ArrayList<>();
    private final List<String> batchNames = new ArrayList<>();
    private int batchIndex = 0;
    private int batchDone = 0;
    private boolean batchActive = false;
    private String batchMode = "single";
    private PendingImportStore pendingStore;
    private android.content.BroadcastReceiver importJobReceiver;
    private boolean pendingChecked;
    private Container pendingFontContainer;
    private boolean serviceBatch;
    private int serviceBatchDone;
    private int serviceBatchTotal;
    private final List<org.json.JSONObject> serviceResults = new ArrayList<>();
    private static final java.util.concurrent.ExecutorService IO =
            java.util.concurrent.Executors.newFixedThreadPool(2);

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(ExeUi.BG);
        getWindow().setNavigationBarColor(ExeUi.BG);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);

        prefs = getSharedPreferences("execompat", MODE_PRIVATE);
        if (!prefs.contains("floating")) prefs.edit().putBoolean("floating", true).apply();
        if (!prefs.contains("autofill_dll")) prefs.edit().putBoolean("autofill_dll", true).apply();
        store = new AppStore(this);
        store.setOnSaveError(() -> runOnUiThread(() -> Toast.makeText(this,
                ExeText.t("记录写入失败，请检查存储空间或权限", "記錄寫入失敗，請檢查儲存空間或權限", "Failed to save records; check storage space or permissions"),
                Toast.LENGTH_LONG).show()));
        pendingStore = new PendingImportStore(this);
        reloadApps();
        if (FloatState.interrupted) FloatState.finishImport();
        applyIconSetting();
        if (prefs.getBoolean("background", false)) startBackground(false);

        buildShell();
        selectPage(0);
        checkPendingImports();
        restoreServiceBatchState();
        handleIncoming(getIntent());
        handleFloatAction(getIntent());
        handleRunIntent(getIntent());
    }

    private void handleFloatAction(Intent intent) {
        if (intent == null) return;
        String action = intent.getStringExtra("float_action");
        if (action == null) return;
        intent.removeExtra("float_action");
        if ("settings".equals(action)) selectPage(2);
        else if ("import".equals(action)) chooseImportMode();
        else if ("export".equals(action)) exportRecords();
    }

    private void handleRunIntent(Intent intent) {
        if (intent == null || !"run_app".equals(intent.getAction())) return;
        String id = intent.getStringExtra("app_id");
        if (id == null) return;
        for (AppStore.AppEntry e : apps) {
            if (id.equals(e.id)) { confirmRun(e); return; }
        }
        Toast.makeText(this, ExeText.packageMissing(), Toast.LENGTH_SHORT).show();
    }

    private void pinShortcut(AppStore.AppEntry e) {
        try {
            ShortcutManager sm = (ShortcutManager) getSystemService(SHORTCUT_SERVICE);
            if (sm == null || !sm.isRequestPinShortcutSupported()) {
                showInfo(ExeText.warning(), ExeText.shortcutUnsupported());
                return;
            }
            Intent i = new Intent(this, ExeCompatActivity.class);
            i.setAction("run_app");
            i.putExtra("app_id", e.id);
            ShortcutInfo info = new ShortcutInfo.Builder(this, "exe-" + e.id)
                    .setShortLabel(e.name)
                    .setLongLabel(e.name)
                    .setIcon(Icon.createWithResource(this, R.drawable.ic_exe_compat))
                    .setIntent(i)
                    .build();
            boolean ok = sm.requestPinShortcut(info, null);
            Toast.makeText(this, ok ? ExeText.shortcutRequested() : ExeText.shortcutUnsupported(), Toast.LENGTH_SHORT).show();
        } catch (Exception ex) {
            Toast.makeText(this, ExeText.shortcutUnsupported(), Toast.LENGTH_SHORT).show();
        }
    }

    private void takePersist(Uri uri) {
        if (uri == null) return;
        try {
            getContentResolver().takePersistableUriPermission(uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        } catch (Exception ignoredException0) { Logs.ignore(ignoredException0);
            try {
                getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Exception ignoredException1) { Logs.ignore(ignoredException1); }
        }
    }

    private void checkPendingImports() {
        if (pendingChecked || pendingStore == null) return;
        pendingChecked = true;
        final List<PendingImportStore.Task> tasks = pendingStore.load();
        if (tasks.isEmpty()) return;
        showDialog(ExeText.pendingTitle(),
                ExeText.pendingBody(tasks.size()),
                ExeText.pendingRetry(), ExeText.pendingClear(),
                () -> retryPending(tasks),
                () -> pendingStore.clear());
    }

    private void retryPending(List<PendingImportStore.Task> tasks) {
        batchUris.clear();
        batchModes.clear();
        for (PendingImportStore.Task t : tasks) {
            if (t.uri == null || t.uri.isEmpty()) continue;
            batchUris.add(Uri.parse(t.uri));
            batchModes.add(t.mode == null || t.mode.isEmpty() ? "single" : t.mode);
        }
        if (batchUris.isEmpty()) { pendingStore.clear(); return; }
        batchIndex = 0;
        batchDone = 0;
        batchActive = false;
        batchMode = batchModes.get(0);
        startBatch(batchMode);
    }

    private void importRecords(Uri uri) {
        try {
            String text;
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                if (in == null) throw new Exception("无法读取 JSON");
                java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
                text = bos.toString("UTF-8");
            }
            org.json.JSONArray arr = new org.json.JSONArray(text);
            int added = 0, skipped = 0, missing = 0;
            for (int i = 0; i < arr.length(); i++) {
                try {
                    AppStore.AppEntry e = AppStore.fromJson(arr.getJSONObject(i), i);
                    boolean exists = false;
                    for (AppStore.AppEntry a : apps) {
                        String ar = a.rootPath == null ? "" : a.rootPath;
                        String er = e.rootPath == null ? "" : e.rootPath;
                        if ((a.launchPath != null && a.launchPath.equals(e.launchPath))
                                || (a.name != null && e.name != null && a.name.equals(e.name) && ar.equals(er))) {
                            exists = true;
                            break;
                        }
                    }
                    if (exists) { skipped++; continue; }
                    if (!e.launch().isFile() && !e.runner().isFile() && (e.publicUri == null || e.publicUri.isEmpty())
                            && !"container".equals(e.mode)) missing++;
                    e.id = "import-" + Long.toHexString(System.nanoTime()) + "-" + i;
                    e.time = e.time > 0 ? e.time : System.currentTimeMillis();
                    apps.add(e);
                    added++;
                } catch (Exception ignoredException2) { Logs.ignore(ignoredException2); skipped++; }
            }
            if (added > 0) {
                apps.sort((a, b) -> Long.compare(b.time, a.time));
                store.save(apps);
                renderHome();
            }
            showInfo(ExeText.t("记录导入完成", "記錄匯入完成", "Records imported"),
                    ExeText.t("新增 " + added + " 条，跳过 " + skipped + " 条，文件缺失 " + missing + " 条。缺失记录仍保留，卡片会显示“文件缺失”。",
                            "新增 " + added + " 條，跳過 " + skipped + " 條，檔案遺失 " + missing + " 條。遺失記錄仍保留，卡片會顯示「檔案缺失」。",
                            "Added " + added + ", skipped " + skipped + ", missing files " + missing + ". Missing records are kept and marked on the card."));
        } catch (Exception ex) {
            showInfo(ExeText.warning(), ExeText.t("记录 JSON 读取失败：", "記錄 JSON 讀取失敗：", "Failed to read records JSON: ") + safeMessage(ex));
        }
    }

    private void exportRecords() {
        if (apps.isEmpty()) {
            showInfo(ExeText.exportTitle(), ExeText.exportEmpty());
            return;
        }
        try {
            org.json.JSONArray arr = new org.json.JSONArray();
            for (AppStore.AppEntry e : apps) {
                JSONObject o = new JSONObject();
                o.put("id", e.id);
                o.put("name", e.name);
                o.put("path", e.path);
                o.put("rootPath", e.rootPath);
                o.put("launchPath", e.launchPath);
                o.put("runnerPath", e.runnerPath);
                o.put("launchName", e.launchName);
                o.put("kind", e.kind);
                o.put("reason", e.reason);
                o.put("needsFiles", e.needsFiles);
                o.put("depNote", e.depNote);
                o.put("hash", e.hash);
                o.put("lastRun", e.lastRun);
                o.put("mode", e.mode);
                o.put("arch", e.arch);
                o.put("verdict", e.verdict);
                o.put("size", e.size);
                o.put("time", e.time);
                o.put("containerId", e.containerId);
                o.put("args", e.args);
                o.put("cwd", e.cwd);
                o.put("env", e.env);
                o.put("screenSize", e.screenSize);
                o.put("dxWrapper", e.dxWrapper);
                o.put("box64Preset", e.box64Preset);
                o.put("publicDir", e.publicDirName);
                o.put("publicUri", e.publicUri);
                o.put("localRootPath", e.localRootPath);
                o.put("isPublic", e.isPublic);
                o.put("containerPath", e.containerPath);
                o.put("fileVersion", e.fileVersion);
                o.put("company", e.company);
                o.put("signed", e.signed);
                o.put("targetPath", e.targetPath);
                o.put("sourceUri", e.sourceUri);
                arr.put(o);
            }
            File dir = new File(getExternalFilesDir(null), "exports");
            if (!dir.isDirectory()) dir.mkdirs();
            File out = new File(dir, "execompat-apps.json");
            try (FileOutputStream fos = new FileOutputStream(out)) {
                fos.write(arr.toString(2).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            }
            Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".FileProvider", out);
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("application/json");
            send.putExtra(Intent.EXTRA_STREAM, uri);
            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(send, ExeText.exportTitle()));
        } catch (Exception ex) {
            showInfo(ExeText.exportTitle(), ExeText.exportFailed() + safeMessage(ex));
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        floatSuppressed = false;
        if (importJobReceiver == null) {
            importJobReceiver = new android.content.BroadcastReceiver() {
                @Override public void onReceive(android.content.Context context, Intent intent) { handleBackgroundResult(); }
            };
        }
        try { registerReceiver(importJobReceiver, new android.content.IntentFilter(ImportJobService.ACTION_RESULT)); } catch (Exception ignoredException3) { Logs.ignore(ignoredException3); }
        handleBackgroundResult();
        if (pendingEntry != null && Build.VERSION.SDK_INT >= 30 && Environment.isExternalStorageManager()) {
            AppStore.AppEntry e = pendingEntry;
            pendingEntry = null;
            moveEntry(e);
        }
        int scanId = prefs.getInt("msi_scan_container", -1);
        long scanAt = prefs.getLong("msi_scan_at", 0);
        if (scanId >= 0 && System.currentTimeMillis() - scanAt > 2000 && !FloatState.importing) {
            prefs.edit().remove("msi_scan_container").remove("msi_scan_at").apply();
            try {
                for (Container c : new ContainerManager(this).getContainers()) {
                    if (c.id == scanId) {
                        Toast.makeText(this, ExeText.t("MSI 安装返回，正在扫描容器内新程序",
                                "MSI 安裝返回，正在掃描容器內新程式",
                                "Returned from MSI; scanning the container for new programs"), Toast.LENGTH_SHORT).show();
                        scanContainer(c);
                        break;
                    }
                }
            } catch (Exception ignoredException4) { Logs.ignore(ignoredException4); }
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        try { if (importJobReceiver != null) unregisterReceiver(importJobReceiver); } catch (Exception ignoredException5) { Logs.ignore(ignoredException5); }
        if (!floatSuppressed && prefs.getBoolean("floating", true) && !isFinishing()) FloatingService.start(this);
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (!FloatState.game && !FloatState.importing) FloatingService.stop(this);
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (!floatSuppressed && prefs.getBoolean("floating", true) && !isFinishing()) FloatingService.start(this);
    }

    @Override
    protected void onDestroy() {
        if (!FloatState.game && !FloatState.importing) FloatingService.stop(this);
        super.onDestroy();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIncoming(intent);
        handleFloatAction(intent);
        handleRunIntent(intent);
    }

    private String lastIncoming;
    private void handleIncoming(Intent intent) {
        if (intent == null) return;
        String action = intent.getAction();
        if (!Intent.ACTION_VIEW.equals(action) && !Intent.ACTION_SEND.equals(action)
                && !Intent.ACTION_SEND_MULTIPLE.equals(action)) return;
        if (Intent.ACTION_SEND_MULTIPLE.equals(action)) {
            batchUris.clear();
            batchModes.clear();
            android.content.ClipData clip = intent.getClipData();
            if (clip != null) for (int i = 0; i < clip.getItemCount(); i++) {
                Uri u = clip.getItemAt(i).getUri();
                if (u == null) continue;
                batchUris.add(u);
                batchModes.add(modeForName(queryName(u), "single"));
                takePersist(u);
            }
            if (batchUris.isEmpty()) {
                java.util.ArrayList<Uri> extra = null;
                try { extra = intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM); } catch (Exception ignoredException6) { Logs.ignore(ignoredException6); }
                if (extra != null) for (Uri u : extra) {
                    if (u == null) continue;
                    batchUris.add(u);
                    batchModes.add(modeForName(queryName(u), "single"));
                    takePersist(u);
                }
            }
            if (!batchUris.isEmpty()) {
                String key = action + "|" + batchUris.size() + "|" + batchUris.get(0);
                if (!key.equals(lastIncoming)) {
                    lastIncoming = key;
                    startBatch("single");
                }
            }
            return;
        }
        Uri uri = intent.getData();
        if (uri == null && intent.hasExtra(Intent.EXTRA_STREAM)) {
            try { uri = intent.getParcelableExtra(Intent.EXTRA_STREAM); } catch (Exception ignoredException7) { Logs.ignore(ignoredException7); }
        }
        if (uri == null) return;
        String key = action + "|" + uri;
        if (key.equals(lastIncoming)) return;
        lastIncoming = key;
        String name = queryName(uri);
        if (name == null || name.isEmpty()) name = "shared_file";
        if (PackageImporter.isArchive(name)) beginImport("zip", uri, name);
        else {
            String kind = LaunchKind.of(name);
            if (LaunchKind.MSI.equals(kind)) beginImport("msi", uri, name);
            else if (!kind.isEmpty()) beginImport("single", uri, name);
            else showInfo(ExeText.unsupported(), ExeText.notExe());
        }
    }

    private void reloadApps() {
        apps.clear();
        apps.addAll(store.load());
    }

    private void buildShell() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(ExeUi.BG);

        root.addView(header());
        root.addView(tabs());

        content = new FrameLayout(this);
        content.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        root.addView(content);

        setContentView(root);
    }

    private String versionName() {
        try {
            String v = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            if (v != null && !v.isEmpty()) return v;
        } catch (Exception ignoredException8) { Logs.ignore(ignoredException8); }
        return "1.4.0010";
    }

    private View header() {
        LinearLayout h = new LinearLayout(this);
        h.setOrientation(LinearLayout.VERTICAL);
        h.setPadding(ExeUi.dp(this, 20), ExeUi.dp(this, 22), ExeUi.dp(this, 20), ExeUi.dp(this, 16));
        h.setBackground(ExeUi.gradient(0xFF171C24, ExeUi.BG, 0));

        LinearLayout top = ExeUi.row(this);
        TextView kicker = ExeUi.label(this, ExeText.kicker());
        kicker.setTextColor(ExeUi.AMBER);
        top.addView(kicker, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView ver = ExeUi.text(this, "v" + versionName() + " / " + RuntimeArch.label(), 10, ExeUi.DIM, ExeUi.mono());
        top.addView(ver);

        TextView tool = ExeUi.text(this, ExeText.t("工具箱", "工具箱", "Tools"), 11, ExeUi.AMBER, ExeUi.mono());
        tool.setPadding(0, ExeUi.dp(this, 4), ExeUi.dp(this, 10), ExeUi.dp(this, 4));
        tool.setClickable(true);
        tool.setOnClickListener(x -> startActivity(new Intent(this, CompatToolboxActivity.class)));
        top.addView(tool);

        TextView desk = ExeUi.text(this, "桌面 ›", 11, ExeUi.AMBER, ExeUi.mono());
        desk.setPadding(ExeUi.dp(this, 10), ExeUi.dp(this, 4), 0, ExeUi.dp(this, 4));
        desk.setClickable(true);
        desk.setOnClickListener(x -> startActivity(new Intent(this, WinDesktopActivity.class)));
        top.addView(desk);
        h.addView(top);

        TextView title = ExeUi.title(this, ExeText.appName());
        title.setTextSize(34);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.topMargin = ExeUi.dp(this, 10);
        h.addView(title, tp);

        TextView sub = ExeUi.body(this, ExeText.subtitle());
        sub.setTextColor(ExeUi.MUTED);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sp.topMargin = ExeUi.dp(this, 6);
        h.addView(sub, sp);

        View line = new View(this);
        line.setBackgroundColor(ExeUi.AMBER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ExeUi.dp(this, 46), ExeUi.dp(this, 3));
        lp.topMargin = ExeUi.dp(this, 14);
        h.addView(line, lp);
        return h;
    }

    private View tabs() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setPadding(ExeUi.dp(this, 14), 0, ExeUi.dp(this, 14), 0);
        bar.setBackgroundColor(ExeUi.BG);
        tabEngine = tab(ExeText.tabEngine());
        tabCompat = tab(ExeText.tabCompat());
        tabSettings = tab(ExeText.tabSettings());
        bar.addView(tabEngine, weight());
        bar.addView(tabCompat, weight());
        bar.addView(tabSettings, weight());
        return bar;
    }

    private LinearLayout.LayoutParams weight() {
        return new LinearLayout.LayoutParams(0, ExeUi.dp(this, 48), 1f);
    }

    private TextView tab(String s) {
        TextView v = ExeUi.text(this, s, 11, ExeUi.MUTED, ExeUi.mono());
        v.setGravity(Gravity.CENTER);
        v.setLetterSpacing(0.08f);
        v.setClickable(true);
        v.setOnClickListener(x -> {
            int p = v == tabEngine ? 0 : (v == tabCompat ? 1 : 2);
            selectPage(p);
        });
        return v;
    }

    private int pageTransitionToken;

    private void selectPage(int p) {
        if (p < 0 || p > 2) return;
        if (p == page && content != null && content.getChildCount() > 0) return;
        int from = page;
        final int direction = p >= from ? 1 : -1;
        page = p;
        tintTab(tabEngine, p == 0);
        tintTab(tabCompat, p == 1);
        tintTab(tabSettings, p == 2);
        final int token = ++pageTransitionToken;
        View old = content == null ? null : content.getChildAt(0);
        if (old != null) {
            old.animate().alpha(0f).translationY(-direction * ExeUi.dp(this, 22))
                    .setDuration(135).setInterpolator(new android.view.animation.AccelerateInterpolator())
                    .withEndAction(() -> renderPage(p, direction, token)).start();
        }
        else renderPage(p, direction, token);
    }

    private void renderPage(int p, int direction, int token) {
        if (token != pageTransitionToken || content == null) return;
        if (p == 0) renderHome();
        else if (p == 1) renderCompat();
        else renderSettings();
        View fresh = content.getChildAt(0);
        if (fresh != null) {
            fresh.setAlpha(0f);
            fresh.setTranslationY(direction * ExeUi.dp(this, 34));
            fresh.animate().alpha(1f).translationY(0f)
                    .setDuration(280).setInterpolator(new android.view.animation.DecelerateInterpolator())
                    .start();
        }
    }

    private void tintTab(TextView v, boolean on) {
        v.setTextColor(on ? ExeUi.AMBER : ExeUi.MUTED);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.TRANSPARENT);
        if (on) bg.setStroke(0, 0);
        v.setBackground(bg);
    }

    private ScrollView beginPage() {
        content.removeAllViews();
        ScrollView sc = ExeUi.scroll(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(ExeUi.dp(this, 18), ExeUi.dp(this, 14), ExeUi.dp(this, 18), ExeUi.dp(this, 30));
        sc.addView(body, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        content.addView(sc, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return sc;
    }

    private LinearLayout pageBody(ScrollView sc) {
        return (LinearLayout)((ViewGroup)sc.getChildAt(0));
    }

    private void renderHome() {
        ScrollView sc = beginPage();
        LinearLayout body = pageBody(sc);
        body.addView(engineCard());
        body.addView(ExeUi.spacer(this, 14));
        body.addView(importCard());
        body.addView(ExeUi.spacer(this, 22));
        body.addView(sectionTitle(ExeText.importedTitle(apps.size())));
        body.addView(selectionBarOrManage());
        body.addView(ExeUi.spacer(this, 8));
        body.addView(filterRow());
        body.addView(sortRow());
        body.addView(ExeUi.spacer(this, 8));
        List<AppStore.AppEntry> visible = filteredApps();
        if (apps.isEmpty()) {
            LinearLayout empty = ExeUi.card(this);
            empty.addView(ExeUi.body(this, ExeText.emptyApps()));
            body.addView(empty);
        }
        else if (visible.isEmpty()) {
            LinearLayout empty = ExeUi.card(this);
            empty.addView(ExeUi.body(this, ExeText.noSearchResult()));
            body.addView(empty);
        }
        else for (AppStore.AppEntry e : visible) body.addView(appRow(e));
    }

    private View selectionBarOrManage() {
        LinearLayout card = ExeUi.card(this);
        if (!selectionMode) {
            TextView manage = ExeUi.text(this, ExeText.t("批量管理", "批次管理", "Batch manage"), 12, ExeUi.AMBER, ExeUi.mono());
            manage.setPadding(0, ExeUi.dp(this, 4), 0, ExeUi.dp(this, 4));
            manage.setOnClickListener(v -> {
                selectionMode = true;
                selectedIds.clear();
                renderHome();
            });
            card.addView(manage);
            TextView hint = ExeUi.body(this, ExeText.t("点“批量管理”后选择多个应用；也可长按卡片直接进入。",
                    "點「批次管理」後選擇多個應用；也可長按卡片直接進入。",
                    "Tap Batch manage to select multiple apps, or long-press a card."));
            hint.setTextSize(10);
            hint.setTextColor(ExeUi.DIM);
            hint.setPadding(0, ExeUi.dp(this, 4), 0, 0);
            card.addView(hint);
            return card;
        }
        TextView count = ExeUi.text(this, ExeText.t("已选 " + selectedIds.size() + " 个", "已選 " + selectedIds.size() + " 個", "Selected " + selectedIds.size()),
                12, ExeUi.AMBER, ExeUi.mono());
        card.addView(count);
        LinearLayout row = ExeUi.row(this);
        row.setPadding(0, ExeUi.dp(this, 8), 0, 0);
        TextView del = ExeUi.button(this, ExeText.t("删除", "刪除", "Delete"), false);
        del.setOnClickListener(v -> batchDelete());
        row.addView(del, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(ExeUi.spacer(this, 6));
        TextView container = ExeUi.button(this, ExeText.t("改容器", "改容器", "Container"), false);
        container.setOnClickListener(v -> batchChangeContainer());
        row.addView(container, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(row);
        LinearLayout row2 = ExeUi.row(this);
        row2.setPadding(0, ExeUi.dp(this, 6), 0, 0);
        TextView rename = ExeUi.button(this, ExeText.t("重命名", "重新命名", "Rename"), false);
        rename.setOnClickListener(v -> batchRename());
        row2.addView(rename, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row2.addView(ExeUi.spacer(this, 6));
        TextView cancel = ExeUi.button(this, ExeText.cancel(), false);
        cancel.setOnClickListener(v -> {
            selectionMode = false;
            selectedIds.clear();
            renderHome();
        });
        row2.addView(cancel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(row2);
        return card;
    }

    private List<AppStore.AppEntry> filteredApps() {
        ArrayList<AppStore.AppEntry> out = new ArrayList<>();
        String q = searchQuery == null ? "" : searchQuery.trim().toLowerCase(java.util.Locale.ENGLISH);
        for (AppStore.AppEntry e : apps) {
            if (filterMode == 1 && e.verdict != 0) continue;
            if (filterMode == 2 && e.verdict != 1) continue;
            if (filterMode == 3 && e.verdict != 2) continue;
            if (!q.isEmpty()) {
                String all = (e.name + " " + e.launchName + " " + e.kind + " " + e.arch + " " + e.reason + " " + e.depNote
                        + " " + e.fileVersion + " " + e.company + " " + e.mode + " " + e.containerId + " " + e.rootPath)
                        .toLowerCase(java.util.Locale.ENGLISH);
                if (!all.contains(q)) continue;
            }
            out.add(e);
        }
        if (sortMode == 1) out.sort((a, b) -> {
            String x = a.name == null ? "" : a.name.toLowerCase(java.util.Locale.ENGLISH);
            String y = b.name == null ? "" : b.name.toLowerCase(java.util.Locale.ENGLISH);
            return x.compareTo(y);
        });
        else if (sortMode == 2) out.sort((a, b) -> Long.compare(b.size, a.size));
        return out;
    }

    private View sortRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, ExeUi.dp(this, 5), 0, 0);
        pointLabel(row, "SORT /", false);
        String[] labels = {ExeText.sortRecent(), ExeText.sortName(), ExeText.sortSize()};
        for (int i = 0; i < labels.length; i++) {
            final int mode = i;
            TextView chip = ExeUi.text(this, labels[i], 10,
                    sortMode == i ? ExeUi.AMBER : ExeUi.DIM, ExeUi.mono());
            chip.setPadding(ExeUi.dp(this, 9), ExeUi.dp(this, 7), ExeUi.dp(this, 9), ExeUi.dp(this, 7));
            chip.setClickable(true);
            chip.setOnClickListener(v -> { sortMode = mode; renderHome(); });
            row.addView(chip);
        }
        return row;
    }

    private void pointLabel(LinearLayout row, String text, boolean amber) {
        TextView t = ExeUi.text(this, text, 9, amber ? ExeUi.AMBER : ExeUi.DIM, ExeUi.mono());
        t.setPadding(0, ExeUi.dp(this, 7), ExeUi.dp(this, 8), ExeUi.dp(this, 7));
        row.addView(t);
    }

    private View filterRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        TextView search = ExeUi.pill(this,
                searchQuery == null || searchQuery.isEmpty() ? ExeText.search() : "⌕ " + searchQuery,
                ExeUi.AMBER);
        search.setClickable(true);
        search.setOnClickListener(v -> showSearchDialog());
        row.addView(search);

        String[] labels = {ExeText.filterAll(), ExeText.filterGood(), ExeText.filterMaybe(), ExeText.filterNo()};
        for (int i = 0; i < labels.length; i++) {
            final int mode = i;
            TextView chip = ExeUi.text(this, labels[i], 10,
                    filterMode == i ? ExeUi.AMBER : ExeUi.DIM, ExeUi.mono());
            chip.setPadding(ExeUi.dp(this, 8), ExeUi.dp(this, 8), ExeUi.dp(this, 8), ExeUi.dp(this, 8));
            chip.setClickable(true);
            chip.setOnClickListener(v -> {
                filterMode = mode;
                renderHome();
            });
            row.addView(chip);
        }
        return row;
    }

    private void showSearchDialog() {
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(ExeUi.dp(this, 18), ExeUi.dp(this, 18), ExeUi.dp(this, 18), ExeUi.dp(this, 14));
        root.setBackground(ExeUi.box(0xFF151A21, ExeUi.AMBER, ExeUi.dp(this, 16)));
        root.addView(ExeUi.label(this, "SEARCH / FILTER"));
        TextView title = ExeUi.text(this, ExeText.searchTitle(), 21, ExeUi.TEXT, ExeUi.display());
        title.setPadding(0, ExeUi.dp(this, 8), 0, 0);
        root.addView(title);
        EditText input = new EditText(this);
        input.setText(searchQuery == null ? "" : searchQuery);
        input.setHint(ExeText.searchHint());
        input.setSingleLine(true);
        input.setTextColor(ExeUi.TEXT);
        input.setHintTextColor(ExeUi.DIM);
        input.setTextSize(14);
        input.setPadding(ExeUi.dp(this, 12), ExeUi.dp(this, 10), ExeUi.dp(this, 12), ExeUi.dp(this, 10));
        input.setBackground(ExeUi.box(0xFF1B222C, ExeUi.LINE, ExeUi.dp(this, 10)));
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ilp.topMargin = ExeUi.dp(this, 12);
        root.addView(input, ilp);
        LinearLayout buttons = ExeUi.row(this);
        buttons.setPadding(0, ExeUi.dp(this, 12), 0, 0);
        TextView clear = ExeUi.button(this, ExeText.clear(), false);
        clear.setOnClickListener(v -> {
            searchQuery = "";
            filterMode = 0;
            d.dismiss();
            renderHome();
        });
        buttons.addView(clear, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        buttons.addView(ExeUi.spacer(this, 10));
        TextView ok = ExeUi.button(this, ExeText.search(), true);
        ok.setOnClickListener(v -> {
            searchQuery = input.getText() == null ? "" : input.getText().toString().trim();
            d.dismiss();
            renderHome();
        });
        buttons.addView(ok, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(buttons);
        d.setContentView(root);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout((int)(getResources().getDisplayMetrics().widthPixels * 0.92f), ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        d.show();
    }

    private View sectionTitle(String s) {
        TextView t = ExeUi.text(this, s, 18, ExeUi.TEXT, ExeUi.display());
        return t;
    }

    private View engineCard() {
        RootFS root = RootFS.find(this);
        boolean ready = root.isValid();
        int n = 0;
        try { n = new ContainerManager(this).getContainers().size(); } catch (Exception ignoredException9) { Logs.ignore(ignoredException9); }

        LinearLayout card = ExeUi.card(this);
        LinearLayout head = ExeUi.row(this);
        head.addView(ExeUi.label(this, ExeText.engineTitle()), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        int color = !ready ? ExeUi.RED : (n == 0 ? ExeUi.AMBER : ExeUi.GREEN);
        head.addView(ExeUi.pill(this, ready ? "READY" : "SETUP", color));
        card.addView(head);

        TextView status = ExeUi.text(this, !ready ? ExeText.engineNoRoot() : (n == 0 ? ExeText.engineNoContainer() : ExeText.engineReady(n)), 20, ExeUi.TEXT, ExeUi.display());
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sp.topMargin = ExeUi.dp(this, 10);
        card.addView(status, sp);

        TextView hint = ExeUi.body(this, !ready ? ExeText.engineInitHint() : (n == 0 ? ExeText.engineContainerHint() : ExeText.engineReadyHint()));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hp.topMargin = ExeUi.dp(this, 6);
        card.addView(hint, hp);

        LinearLayout buttons = ExeUi.row(this);
        buttons.setPadding(0, ExeUi.dp(this, 14), 0, 0);
        if (!ready) {
            TextView b = ExeUi.button(this, ExeText.btnInit(), true);
            b.setOnClickListener(v -> initEngine());
            buttons.addView(b, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        else if (n == 0) {
            TextView b = ExeUi.button(this, ExeText.btnCreate(), true);
            b.setOnClickListener(v -> createContainer());
            buttons.addView(b, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            buttons.addView(ExeUi.spacer(this, 10));
            TextView o = ExeUi.button(this, ExeText.btnOpen(), false);
            o.setOnClickListener(v -> openEngine());
            buttons.addView(o, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        else {
            TextView b = ExeUi.button(this, ExeText.btnOpen(), true);
            b.setOnClickListener(v -> openEngine());
            buttons.addView(b, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            buttons.addView(ExeUi.spacer(this, 10));
            TextView r = ExeUi.button(this, ExeText.btnRefresh(), false);
            r.setOnClickListener(v -> renderHome());
            buttons.addView(r, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        card.addView(buttons);
        return card;
    }

    private View importCard() {
        LinearLayout card = ExeUi.card(this);
        card.addView(ExeUi.label(this, "IMPORT / LOCAL ONLY"));
        TextView t = ExeUi.text(this, ExeText.btnImport(), 19, ExeUi.AMBER, ExeUi.display());
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.topMargin = ExeUi.dp(this, 8);
        card.addView(t, tp);
        card.addView(ExeUi.body(this, ExeText.importHint()));
        TextView b = ExeUi.button(this, "+  " + ExeText.btnImport(), true);
        b.setOnClickListener(v -> chooseImportMode());
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bp.topMargin = ExeUi.dp(this, 14);
        card.addView(b, bp);
        return card;
    }

    private View appRow(AppStore.AppEntry e) {
        LinearLayout card = ExeUi.card(this);
        final boolean selected = e.id != null && selectedIds.contains(e.id);
        if (selectionMode) {
            card.setBackground(ExeUi.box(selected ? 0xFF2A2418 : 0xFF151A21, selected ? ExeUi.AMBER : ExeUi.LINE, ExeUi.dp(this, 16)));
            card.setClickable(true);
            card.setOnClickListener(v -> toggleSelection(e));
        }
        card.setOnLongClickListener(v -> {
            selectionMode = true;
            if (e.id != null) selectedIds.add(e.id);
            renderHome();
            return true;
        });
        LinearLayout top = ExeUi.row(this);

        if (e.iconPath != null && !e.iconPath.isEmpty() && new File(e.iconPath).isFile()) {
            android.widget.ImageView icon = new android.widget.ImageView(this);
            icon.setImageBitmap(android.graphics.BitmapFactory.decodeFile(e.iconPath));
            icon.setScaleType(android.widget.ImageView.ScaleType.CENTER_INSIDE);
            icon.setBackground(ExeUi.box(0xFF10151B, ExeUi.LINE, ExeUi.dp(this, 10)));
            icon.setPadding(ExeUi.dp(this, 4), ExeUi.dp(this, 4), ExeUi.dp(this, 4), ExeUi.dp(this, 4));
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(ExeUi.dp(this, 44), ExeUi.dp(this, 44));
            ilp.rightMargin = ExeUi.dp(this, 10);
            top.addView(icon, ilp);
        }

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        top.addView(texts, tlp);

        TextView name = ExeUi.text(this, e.name, 16, ExeUi.TEXT, ExeUi.display());
        name.setMaxLines(1);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        texts.addView(name);

        int vc = e.verdict == 0 ? ExeUi.GREEN : (e.verdict == 1 ? ExeUi.AMBER : ExeUi.RED);
        LinearLayout meta = ExeUi.row(this);
        meta.setPadding(0, ExeUi.dp(this, 6), 0, 0);
        meta.addView(ExeUi.pill(this, e.arch, ExeUi.AMBER));
        meta.addView(ExeUi.spacer(this, 6));
        meta.addView(ExeUi.pill(this, ExeText.verdict(e.verdict), vc));
        meta.addView(ExeUi.spacer(this, 6));
        meta.addView(ExeUi.pill(this, e.needsFiles ? ExeText.needsFiles() : ExeText.standalone(),
                e.needsFiles ? ExeUi.AMBER : ExeUi.GREEN));
        if (!e.launch().isFile() || !e.runner().isFile()) {
            meta.addView(ExeUi.spacer(this, 6));
            meta.addView(ExeUi.pill(this, ExeText.t("文件缺失", "檔案缺失", "missing"), ExeUi.RED));
        }
        if (selectionMode) {
            meta.addView(ExeUi.spacer(this, 6));
            meta.addView(ExeUi.pill(this, selected ? ExeText.t("已选", "已選", "selected") : ExeText.t("未选", "未選", "not selected"),
                    selected ? ExeUi.AMBER : ExeUi.DIM));
        }
        if (e.fileVersion != null && !e.fileVersion.isEmpty()) {
            meta.addView(ExeUi.spacer(this, 6));
            meta.addView(ExeUi.pill(this, "v" + e.fileVersion, ExeUi.DIM));
        }
        meta.addView(ExeUi.spacer(this, 8));
        meta.addView(ExeUi.text(this, size(e.size), 10, ExeUi.DIM, ExeUi.mono()));
        texts.addView(meta);
        if (e.launchName != null && !e.launchName.isEmpty()) {
            TextView launch = ExeUi.text(this, e.launchName + "  ·  " + ExeText.modeName(e.mode), 10, ExeUi.DIM, ExeUi.mono());
            launch.setPadding(0, ExeUi.dp(this, 5), 0, 0);
            launch.setMaxLines(1);
            launch.setEllipsize(android.text.TextUtils.TruncateAt.END);
            texts.addView(launch);
        }

        if (e.reason != null && !e.reason.isEmpty()) {
            TextView why = ExeUi.body(this, e.reason);
            why.setTextSize(11);
            why.setPadding(0, ExeUi.dp(this, 7), 0, 0);
            texts.addView(why);
        }

        TextView run = ExeUi.button(this, ExeText.run(), true);
        run.setOnClickListener(v -> confirmRun(e));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ExeUi.dp(this, 78), ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.leftMargin = ExeUi.dp(this, 12);
        top.addView(run, rlp);
        card.addView(top);

        LinearLayout actions = ExeUi.row(this);
        actions.setPadding(0, ExeUi.dp(this, 10), 0, 0);
        TextView detail = ExeUi.text(this, ExeText.detail(), 10, ExeUi.MUTED, ExeUi.mono());
        detail.setPadding(0, ExeUi.dp(this, 8), ExeUi.dp(this, 20), 0);
        detail.setOnClickListener(v -> showDetail(e));
        actions.addView(detail, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView edit = ExeUi.text(this, ExeText.appSettings(), 10, ExeUi.AMBER, ExeUi.mono());
        edit.setPadding(0, ExeUi.dp(this, 8), ExeUi.dp(this, 18), 0);
        edit.setOnClickListener(v -> showAppSettings(e));
        actions.addView(edit);
        TextView shortcut = ExeUi.text(this, ExeText.shortcut(), 10, ExeUi.AMBER, ExeUi.mono());
        shortcut.setPadding(0, ExeUi.dp(this, 8), ExeUi.dp(this, 16), 0);
        shortcut.setOnClickListener(v -> pinShortcut(e));
        actions.addView(shortcut);
        TextView del = ExeUi.text(this, ExeText.remove(), 10, ExeUi.RED, ExeUi.mono());
        del.setPadding(0, ExeUi.dp(this, 8), 0, 0);
        del.setOnClickListener(v -> confirmDelete(e));
        actions.addView(del);
        card.addView(actions);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = ExeUi.dp(this, 10);
        card.setLayoutParams(lp);
        return card;
    }

    private void toggleSelection(AppStore.AppEntry e) {
        if (e == null || e.id == null) return;
        if (selectedIds.contains(e.id)) selectedIds.remove(e.id);
        else selectedIds.add(e.id);
        if (selectedIds.isEmpty()) selectionMode = false;
        renderHome();
    }

    private void renderCompat() {
        ScrollView sc = beginPage();
        LinearLayout body = pageBody(sc);
        body.addView(ExeUi.label(this, "COMPATIBILITY MATRIX"));
        TextView t = ExeUi.text(this, ExeText.compatTitle(), 26, ExeUi.TEXT, ExeUi.display());
        t.setPadding(0, ExeUi.dp(this, 8), 0, 0);
        body.addView(t);
        TextView lead = ExeUi.body(this, ExeText.compatLead());
        lead.setPadding(0, ExeUi.dp(this, 8), 0, ExeUi.dp(this, 14));
        body.addView(lead);
        addCompatBlock(body, ExeText.compatYes(), ExeUi.GREEN, ExeText.yesList());
        addCompatBlock(body, ExeText.compatMaybe(), ExeUi.AMBER, ExeText.maybeList());
        addCompatBlock(body, ExeText.compatNo(), ExeUi.RED, ExeText.noList());
    }

    private void addCompatBlock(LinearLayout parent, String title, int color, String[] items) {
        LinearLayout card = ExeUi.card(this);
        LinearLayout head = ExeUi.row(this);
        head.addView(ExeUi.dot(this, color));
        TextView h = ExeUi.text(this, title, 16, color, ExeUi.display());
        head.addView(h, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(ExeUi.pill(this, String.valueOf(items.length), color));
        card.addView(head);
        for (String s : items) {
            LinearLayout r = ExeUi.row(this);
            r.setPadding(0, ExeUi.dp(this, 9), 0, 0);
            TextView dash = ExeUi.text(this, "—", 12, color, ExeUi.mono());
            r.addView(dash, new LinearLayout.LayoutParams(ExeUi.dp(this, 18), ViewGroup.LayoutParams.WRAP_CONTENT));
            TextView txt = ExeUi.body(this, s);
            txt.setTextColor(ExeUi.TEXT);
            txt.setTextSize(12);
            r.addView(txt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            card.addView(r);
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = ExeUi.dp(this, 12);
        parent.addView(card, lp);
    }

    private void chooseFontContainer() {
        final java.util.List<Container> cs;
        try { cs = new ContainerManager(this).getContainers(); }
        catch (Exception ex) { showInfo(ExeText.warning(), safeMessage(ex)); return; }
        if (cs.isEmpty()) { showInfo(ExeText.scanContainer(), ExeText.t("还没有容器，请先在主软件创建容器", "還沒有容器，請先在主軟體建立容器", "No container yet; create one in the main app first")); return; }
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(ExeUi.dp(this, 18), ExeUi.dp(this, 18), ExeUi.dp(this, 18), ExeUi.dp(this, 12));
        root.setBackground(ExeUi.box(0xFF151A21, ExeUi.AMBER, ExeUi.dp(this, 18)));
        root.addView(ExeUi.label(this, "FONTS / PREFIX"));
        TextView title = ExeUi.text(this, ExeText.t("选择要导出字体的容器", "選擇要匯出字型的容器", "Choose a container to export fonts from"), 21, ExeUi.TEXT, ExeUi.display());
        title.setPadding(0, ExeUi.dp(this, 8), 0, ExeUi.dp(this, 8));
        root.addView(title);
        for (final Container c : cs) {
            TextView row = ExeUi.text(this, c.getName() + "  ·  ID " + c.id, 14, ExeUi.AMBER, ExeUi.display());
            row.setPadding(ExeUi.dp(this, 12), ExeUi.dp(this, 12), ExeUi.dp(this, 12), ExeUi.dp(this, 12));
            row.setBackground(ExeUi.box(0xFF1B222C, ExeUi.LINE, ExeUi.dp(this, 10)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = ExeUi.dp(this, 8);
            row.setLayoutParams(lp);
            row.setOnClickListener(v -> { d.dismiss(); exportFonts(c); });
            root.addView(row);
        }
        TextView cancel = ExeUi.button(this, ExeText.cancel(), false);
        cancel.setOnClickListener(v -> d.dismiss());
        root.addView(cancel);
        d.setContentView(root);
        d.show();
    }

    private void exportFonts(final Container c) {
        if (PublicStore.tree(this) == null) {
            pendingFontContainer = c;
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                    | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            floatSuppressed = true;
            Toast.makeText(this, ExeText.t("先选择公共目录，字体将直接写入，不再需要“所有文件访问”权限。",
                    "先選擇公共目錄，字型將直接寫入，不再需要「所有檔案存取」權限。",
                    "Choose a public folder first; fonts will be written there without All Files Access."),
                    Toast.LENGTH_LONG).show();
            startActivityForResult(i, REQ_PUBLIC_TREE_FONTS);
            return;
        }
        doExportFontsSaf(c);
    }

    private void doExportFontsSaf(final Container c) {
        final ProgressDialog pd = progress(ExeText.t("正在导出字体…", "正在匯出字型…", "Exporting fonts…"), false, true);
        IO.execute(() -> {
            try {
                int n = PrefixFonts.export(this, c, PublicStore.treeUri(this));
                runOnUiThread(() -> {
                    if (pd.isShowing()) pd.dismiss();
                    Toast.makeText(this, ExeText.t("已导出 " + n + " 个字体到公共目录",
                            "已匯出 " + n + " 個字型到公共目錄",
                            "Exported " + n + " font(s) to the public folder"), Toast.LENGTH_LONG).show();
                });
            } catch (Exception ex) {
                runOnUiThread(() -> { if (pd.isShowing()) pd.dismiss(); showInfo(ExeText.warning(), safeMessage(ex)); });
            }
        });
    }

    private void chooseScanContainer() {
        List<Container> cs = new ContainerManager(this).getContainers();
        if (cs.isEmpty()) { showInfo(ExeText.warning(), ExeText.scanEmpty()); return; }
        if (cs.size() == 1) { scanContainer(cs.get(0)); return; }
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(ExeUi.dp(this, 18), ExeUi.dp(this, 18), ExeUi.dp(this, 18), ExeUi.dp(this, 12));
        root.setBackground(ExeUi.box(0xFF151A21, ExeUi.AMBER, ExeUi.dp(this, 18)));
        root.addView(ExeUi.label(this, "SCAN / CONTAINER"));
        TextView title = ExeUi.text(this, ExeText.scanContainer(), 21, ExeUi.TEXT, ExeUi.display());
        title.setPadding(0, ExeUi.dp(this, 8), 0, ExeUi.dp(this, 8));
        root.addView(title);
        for (final Container c : cs) {
            TextView row = ExeUi.text(this, c.getName() + "  ·  ID " + c.id, 14, ExeUi.AMBER, ExeUi.display());
            row.setPadding(ExeUi.dp(this, 12), ExeUi.dp(this, 12), ExeUi.dp(this, 12), ExeUi.dp(this, 12));
            row.setBackground(ExeUi.box(0xFF1B222C, ExeUi.LINE, ExeUi.dp(this, 10)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = ExeUi.dp(this, 8);
            row.setLayoutParams(lp);
            row.setOnClickListener(v -> { d.dismiss(); scanContainer(c); });
            root.addView(row);
        }
        TextView cancel = ExeUi.button(this, ExeText.cancel(), false);
        cancel.setOnClickListener(v -> d.dismiss());
        root.addView(cancel);
        d.setContentView(root);
        d.show();
    }

    private void scanContainer(final Container c) {
        final ProgressDialog pd = progress(ExeText.scanContainer(), false, true);
        final AtomicBoolean cancel = new AtomicBoolean(false);
        pd.setButton(DialogInterface.BUTTON_NEGATIVE, ExeText.cancel(), (dialog, which) -> { cancel.set(true); dialog.dismiss(); });
        IO.execute(() -> {
            final java.util.List<AppStore.AppEntry> found = new java.util.ArrayList<>();
            try {
                File drive = new File(c.getRootDir(), ".wine/drive_c");
                String[] roots = {"Program Files", "Program Files (x86)", "Users"};
                for (String r : roots) {
                    File dir = new File(drive, r);
                    if (dir.isDirectory()) scanProgramDir(dir, c, found, 0, cancel);
                }
                for (PrefixRegistry.Item item : PrefixRegistry.scan(c)) {
                    if (cancel.get()) throw new PackageImporter.CancelledException();
                    addScannedExe(item.exe, item.name, c, found, false, item.version, item.publisher);
                }
                runOnUiThread(() -> {
                    if (pd.isShowing()) pd.dismiss();
                    if (found.isEmpty()) { showInfo(ExeText.scanContainer(), ExeText.scanEmpty()); return; }
                    showScanResults(found);
                });
            } catch (Exception ex) {
                runOnUiThread(() -> {
                    if (pd.isShowing()) pd.dismiss();
                    if (cancel.get() || ex instanceof PackageImporter.CancelledException) Toast.makeText(this, ExeText.cancelled(), Toast.LENGTH_SHORT).show();
                    else showInfo(ExeText.warning(), safeMessage(ex));
                });
            }
        });
    }

    private void addScannedExe(File f, String displayName, Container c, java.util.List<AppStore.AppEntry> out, boolean fromLnk) {
        addScannedExe(f, displayName, c, out, fromLnk, "", "");
    }

    private void addScannedExe(File f, String displayName, Container c, java.util.List<AppStore.AppEntry> out,
                               boolean fromLnk, String registryVersion, String registryPublisher) {
        for (AppStore.AppEntry old : out) if (old.launchPath != null && old.launchPath.equals(f.getAbsolutePath())) return;
        PeInspector.Info info = PeInspector.inspect(f);
        if (!info.arch.equals("x86") && !info.arch.equals("x64")) return;
        AppStore.AppEntry e = new AppStore.AppEntry();
        e.id = "c" + c.id + "-" + Long.toHexString(f.getAbsolutePath().hashCode()) + "-" + out.size();
        e.name = displayName == null || displayName.isEmpty() ? f.getName().replaceFirst("(?i)\\.exe$", "") : displayName;
        e.path = f.getAbsolutePath();
        e.rootPath = f.getParentFile().getAbsolutePath();
        e.launchPath = f.getAbsolutePath();
        e.runnerPath = f.getAbsolutePath();
        e.launchName = f.getName();
        e.kind = "EXE";
        e.mode = "container";
        e.arch = info.arch;
        e.verdict = info.verdict;
        e.reason = info.reason;
        e.needsFiles = info.needsFiles;
        e.depNote = fromLnk
                ? ExeText.t("来自容器开始菜单快捷方式，不复制文件", "來自容器開始功能表捷徑，不複製檔案", "From a container Start Menu shortcut; no copy")
                : ExeText.t("已在容器内，不复制文件", "已在容器內，不複製檔案", "Already inside the container; no copy");
        e.fileVersion = registryVersion == null || registryVersion.isEmpty() ? info.fileVersion : registryVersion;
        e.company = registryPublisher == null || registryPublisher.isEmpty() ? info.company : registryPublisher;
        e.signed = info.signed;
        Authenticode.Info auth = Authenticode.verify(f);
        e.authState = auth.state;
        e.authDetail = auth.detail;
        File iconRoot = new File(getCacheDir(), "execompat_icons/" + Integer.toHexString(f.getAbsolutePath().hashCode()));
        File icon = PeIconExtractor.save(f, iconRoot);
        if (icon != null) e.iconPath = icon.getAbsolutePath();
        e.size = f.length();
        e.time = System.currentTimeMillis();
        e.isPublic = false;
        e.containerId = c.id;
        e.containerPath = "";
        e.hash = "";
        e.args = "";
        e.cwd = "";
        e.env = "";
        out.add(e);
    }

    private void scanProgramDir(File dir, Container c, java.util.List<AppStore.AppEntry> out,
                                int depth, AtomicBoolean cancel) throws Exception {
        if (dir == null || depth > 7 || out.size() >= 500 || cancel.get()) return;
        File[] fs = dir.listFiles();
        if (fs == null) return;
        for (File f : fs) {
            if (cancel.get()) throw new PackageImporter.CancelledException();
            String n = f.getName();
            String low = n.toLowerCase(java.util.Locale.ENGLISH);
            if (f.isDirectory()) {
                if (low.equals("windows") || low.equals("winsxs") || low.equals("system32")
                        || low.equals("syswow64") || low.equals("installer")) continue;
                scanProgramDir(f, c, out, depth + 1, cancel);
            }
            else if (low.endsWith(".exe") && f.length() > 4096
                    && !low.contains("unins") && !low.contains("uninstall") && !low.contains("setup")
                    && !low.contains("update") && !low.contains("crash") && !low.contains("vcredist")
                    && !low.contains("dxsetup") && !low.contains("dotnet") && !low.contains("rundll")) {
                addScannedExe(f, f.getName().replaceFirst("(?i)\\.exe$", ""), c, out, false);
            }
            else if (low.endsWith(".lnk")) {
                LnkParser.Result lnk = LnkParser.parse(f);
                if (lnk.ok) {
                    String win = lnk.target.trim();
                    if (win.startsWith("\"") && win.endsWith("\"") && win.length() > 2) win = win.substring(1, win.length() - 1);
                    if (win.length() > 3 && win.charAt(1) == ':' && win.charAt(2) == '\\') {
                        File actual = new File(new File(c.getRootDir(), ".wine/drive_c"), win.substring(3).replace('\\', '/'));
                        if (actual.isFile() && actual.getName().toLowerCase(java.util.Locale.ENGLISH).endsWith(".exe")) {
                            addScannedExe(actual, f.getName().replaceFirst("(?i)\\.lnk$", ""), c, out, true);
                        }
                    }
                }
            }
        }
    }

    private void showScanResults(final java.util.List<AppStore.AppEntry> found) {
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(ExeUi.dp(this, 18), ExeUi.dp(this, 18), ExeUi.dp(this, 18), ExeUi.dp(this, 12));
        root.setBackground(ExeUi.box(0xFF151A21, ExeUi.AMBER, ExeUi.dp(this, 18)));
        root.addView(ExeUi.label(this, "SCAN / RESULT"));
        TextView title = ExeUi.text(this, ExeText.scanContainer() + "  ·  " + found.size(), 20, ExeUi.TEXT, ExeUi.display());
        title.setPadding(0, ExeUi.dp(this, 8), 0, ExeUi.dp(this, 8));
        root.addView(title);
        ScrollView sv = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        for (final AppStore.AppEntry e : found) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(ExeUi.dp(this, 12), ExeUi.dp(this, 10), ExeUi.dp(this, 12), ExeUi.dp(this, 10));
            row.setBackground(ExeUi.box(0xFF1B222C, ExeUi.LINE, ExeUi.dp(this, 10)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = ExeUi.dp(this, 8);
            row.setLayoutParams(lp);
            row.addView(ExeUi.text(this, e.name, 14, ExeUi.TEXT, ExeUi.display()));
            row.addView(ExeUi.text(this, e.rootPath, 9, ExeUi.DIM, ExeUi.mono()));
            LinearLayout meta = ExeUi.row(this);
            meta.addView(ExeUi.pill(this, e.arch, ExeUi.AMBER));
            meta.addView(ExeUi.spacer(this, 6));
            meta.addView(ExeUi.pill(this, ExeText.verdict(e.verdict), e.verdict == 0 ? ExeUi.GREEN : (e.verdict == 1 ? ExeUi.AMBER : ExeUi.RED)));
            row.addView(meta);
            TextView add = ExeUi.text(this, "+ " + ExeText.t("登记", "登記", "Register"), 11, ExeUi.AMBER, ExeUi.mono());
            add.setPadding(0, ExeUi.dp(this, 8), 0, 0);
            add.setOnClickListener(v -> {
                for (AppStore.AppEntry a : apps) if (a.launchPath != null && a.launchPath.equals(e.launchPath)) return;
                apps.add(0, e);
                store.save(apps);
                Toast.makeText(this, ExeText.saved(), Toast.LENGTH_SHORT).show();
                d.dismiss();
                renderHome();
            });
            row.addView(add);
            list.addView(row);
        }
        sv.addView(list);
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        TextView addAll = ExeUi.button(this, ExeText.scanAddAll(), true);
        addAll.setOnClickListener(v -> {
            for (AppStore.AppEntry e : found) {
                boolean exists = false;
                for (AppStore.AppEntry a : apps) if (a.launchPath != null && a.launchPath.equals(e.launchPath)) { exists = true; break; }
                if (!exists) apps.add(0, e);
            }
            store.save(apps);
            d.dismiss();
            renderHome();
        });
        root.addView(addAll);
        d.setContentView(root);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout((int)(getResources().getDisplayMetrics().widthPixels * 0.94f),
                    (int)(getResources().getDisplayMetrics().heightPixels * 0.82f));
        }
        d.show();
    }

    private void renderSettings() {
        ScrollView sc = beginPage();
        LinearLayout body = pageBody(sc);
        body.addView(ExeUi.label(this, "PREFERENCES"));
        TextView t = ExeUi.text(this, ExeText.settingsTitle(), 26, ExeUi.TEXT, ExeUi.display());
        t.setPadding(0, ExeUi.dp(this, 8), 0, ExeUi.dp(this, 12));
        body.addView(t);

        LinearLayout card = ExeUi.card(this);
        card.addView(toggleRow(ExeText.iconToggle(), ExeText.iconHint(), "show_icon", v -> applyIconSetting()));
        card.addView(ExeUi.divider(this));
        card.addView(toggleRow(ExeText.dynarecToggle(), ExeText.dynarecHint(), "box64_dynarec", true,
                v -> Toast.makeText(this, ExeText.dynarecToggle(), Toast.LENGTH_SHORT).show()));
        card.addView(ExeUi.divider(this));
        card.addView(toggleRow(ExeText.bgToggle(), ExeText.bgHint(), "background", v -> {
            if (v) {
                if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIFICATION);
                }
                startBackground(true);
            }
            else stopBackground();
        }));
        card.addView(ExeUi.divider(this));
        card.addView(toggleRow(ExeText.floatingToggle(), ExeText.floatingToggleHint(), "floating", v -> {
            if (!v) {
                FloatingService.stop(this);
                return;
            }
            if (!Settings.canDrawOverlays(this)) {
                showDialog(ExeText.floatingToggle(), ExeText.floatingPermissionHint(),
                        ExeText.floatingGrant(), ExeText.cancel(), () -> {
                            try {
                                floatSuppressed = true;
                                Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                        Uri.parse("package:" + getPackageName()));
                                startActivity(i);
                            } catch (Exception ex) { showInfo(ExeText.warning(), ExeText.floatingPermissionDenied()); }
                        }, null);
            }
            else Toast.makeText(this, ExeText.floatingToggle(), Toast.LENGTH_SHORT).show();
        }));
        card.addView(ExeUi.divider(this));
        card.addView(toggleRow(ExeText.t("缺 DLL 自动补齐", "缺 DLL 自動補齊", "Auto-fill missing DLLs"),
                ExeText.t("启动前从容器 system32/SysWOW64 复制同名非系统 DLL 到程序目录；找不到的仍会提示。",
                        "啟動前從容器 system32/SysWOW64 複製同名非系統 DLL 到程式目錄；找不到的仍會提示。",
                        "Before launch, copy same-name non-system DLLs from container system32/SysWOW64 to the app folder; missing ones are still reported."),
                "autofill_dll", v -> {}));
        if (prefs.getBoolean("floating", true) && !Settings.canDrawOverlays(this)) {
            card.addView(ExeUi.divider(this));
            TextView grantFloat = ExeUi.text(this, ExeText.floatingGrant(), 13, ExeUi.AMBER, ExeUi.display());
            grantFloat.setPadding(0, ExeUi.dp(this, 6), 0, ExeUi.dp(this, 4));
            grantFloat.setOnClickListener(v -> {
                try {
                    floatSuppressed = true;
                    startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:" + getPackageName())));
                } catch (Exception ex) { showInfo(ExeText.warning(), ExeText.floatingPermissionDenied()); }
            });
            card.addView(grantFloat);
            TextView grantHint = ExeUi.body(this, ExeText.floatingPermissionHint());
            grantHint.setTextSize(11);
            grantHint.setTextColor(ExeUi.DIM);
            card.addView(grantHint);
        }
        body.addView(card);

        body.addView(ExeUi.spacer(this, 14));
        LinearLayout arch = ExeUi.card(this);
        arch.addView(ExeUi.label(this, "RUNTIME ARCH"));
        arch.addView(ExeUi.text(this, ExeText.t("运行架构", "執行架構", "Runtime architecture"), 18, ExeUi.TEXT, ExeUi.display()));
        TextView archHint = ExeUi.body(this, ExeText.t(
                "本安装包只带一套系统文件，当前包含：" + RuntimeArch.bundleLabel()
                        + "。另一套不会下载也不会占用手机空间；换架构请安装对应安装包。",
                "本安裝包只帶一套系統檔案，目前包含：" + RuntimeArch.bundleLabel()
                        + "。另一套不會下載也不會佔用空間；換架構請安裝對應安裝包。",
                        "This package contains only one runtime: " + RuntimeArch.bundleLabel()
                        + ". The other one is neither downloaded nor stored. Install the matching package to switch."));
        archHint.setTextSize(11);
        archHint.setTextColor(ExeUi.DIM);
        arch.addView(archHint);
        TextView archNow = ExeUi.text(this, ExeText.t("当前：", "目前：", "Current: ") + RuntimeArch.label()
                + (RuntimeArch.isAuto() ? ExeText.t("（自动）", "（自動）", " (auto)") : ""), 13, ExeUi.AMBER, ExeUi.mono());
        archNow.setPadding(0, ExeUi.dp(this, 8), 0, ExeUi.dp(this, 8));
        arch.addView(archNow);
        LinearLayout archBtns = ExeUi.row(this);
        TextView autoBtn = ExeUi.button(this, ExeText.t("自动", "自動", "Auto"), RuntimeArch.isAuto());
        autoBtn.setOnClickListener(v -> { RuntimeArch.set(this, RuntimeArch.AUTO); Toast.makeText(this, ExeText.t("已切换为自动", "已切換為自動", "Set to auto"), Toast.LENGTH_SHORT).show(); renderSettings(); });
        archBtns.addView(autoBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        archBtns.addView(ExeUi.spacer(this, 8));
        boolean armOn = RuntimeArch.hasBundle(RuntimeArch.ARM64);
        boolean x86On = RuntimeArch.hasBundle(RuntimeArch.X86_64);
        TextView armBtn = ExeUi.button(this, armOn ? "ARM64" : "ARM64（本包不含）",
                armOn && !RuntimeArch.isX86() && !RuntimeArch.isAuto());
        armBtn.setEnabled(armOn);
        armBtn.setAlpha(armOn ? 1f : 0.45f);
        armBtn.setOnClickListener(v -> { if (!armOn) return; RuntimeArch.set(this, RuntimeArch.ARM64); Toast.makeText(this, ExeText.t("已选择 ARM64，请重新初始化", "已選擇 ARM64，請重新初始化", "ARM64 selected; re-initialize"), Toast.LENGTH_SHORT).show(); renderSettings(); });
        archBtns.addView(armBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        archBtns.addView(ExeUi.spacer(this, 8));
        TextView x86Btn = ExeUi.button(this, x86On ? "x86_64" : "x86_64（本包不含）",
                x86On && RuntimeArch.isX86() && !RuntimeArch.isAuto());
        x86Btn.setEnabled(x86On);
        x86Btn.setAlpha(x86On ? 1f : 0.45f);
        x86Btn.setOnClickListener(v -> { if (!x86On) return; RuntimeArch.set(this, RuntimeArch.X86_64); Toast.makeText(this, ExeText.t("已选择 x86_64，请重新初始化", "已選擇 x86_64，請重新初始化", "x86_64 selected; re-initialize"), Toast.LENGTH_SHORT).show(); renderSettings(); });
        archBtns.addView(x86Btn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        arch.addView(archBtns);
        body.addView(arch);

        body.addView(ExeUi.spacer(this, 14));
        LinearLayout crash = ExeUi.card(this);
        crash.addView(ExeUi.label(this, "CRASH LOG"));
        crash.addView(ExeUi.text(this, ExeText.t("崩溃日志", "崩潰日誌", "Crash log"), 18, ExeUi.TEXT, ExeUi.display()));
        TextView crashHint = ExeUi.body(this, CrashStore.hasCrash(this)
                ? ExeText.t("已保存上次崩溃/无响应日志；主线程卡住超过 7 秒也会被强制停止并打开诊断页。",
                        "已儲存上次崩潰/無回應日誌；主執行緒卡住超過 7 秒也會被強制停止並開啟診斷頁。",
                        "Last crash/ANR is saved. A main thread blocked over 7s is also stopped and opened in the crash page.")
                : ExeText.t("暂无崩溃日志；崩溃或无响应时会强制停止并打开诊断页。",
                        "暫無崩潰日誌；崩潰或無回應時會強制停止並開啟診斷頁。",
                        "No crash log yet. Crashes and ANRs stop the app and open the crash page."));
        crashHint.setTextSize(11);
        crashHint.setTextColor(ExeUi.DIM);
        crash.addView(crashHint);
        LinearLayout crashBtns = ExeUi.row(this);
        crashBtns.setPadding(0, ExeUi.dp(this, 10), 0, 0);
        TextView viewCrash = ExeUi.button(this, ExeText.t("查看日志", "檢視日誌", "View log"), false);
        viewCrash.setOnClickListener(v -> {
            if (!CrashStore.hasCrash(this)) {
                Toast.makeText(this, ExeText.t("还没有崩溃日志", "還沒有崩潰日誌", "No crash log yet"), Toast.LENGTH_SHORT).show();
                return;
            }
            Intent ci = new Intent(this, CrashReportActivity.class);
            startActivity(ci);
        });
        crashBtns.addView(viewCrash, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        crashBtns.addView(ExeUi.spacer(this, 8));
        TextView clearCrash = ExeUi.button(this, ExeText.t("清除日志", "清除日誌", "Clear log"), false);
        clearCrash.setOnClickListener(v -> {
            CrashStore.clear(this);
            renderSettings();
            Toast.makeText(this, ExeText.t("已清除", "已清除", "Cleared"), Toast.LENGTH_SHORT).show();
        });
        crashBtns.addView(clearCrash, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        crash.addView(crashBtns);
        body.addView(crash);

        body.addView(ExeUi.spacer(this, 14));
        LinearLayout pub = ExeUi.card(this);
        pub.addView(ExeUi.label(this, "PUBLIC FOLDER / SAF"));
        TextView pt = ExeUi.text(this, ExeText.publicTitle(), 17, ExeUi.AMBER, ExeUi.display());
        pt.setPadding(0, ExeUi.dp(this, 8), 0, 0);
        pub.addView(pt);
        Uri tree = PublicStore.treeUri(this);
        TextView pp = ExeUi.body(this, tree == null ? ExeText.publicDefaultHint() : ExeText.publicSelected(tree.toString()));
        pp.setTextSize(11);
        pp.setTextColor(ExeUi.DIM);
        pub.addView(pp);
        LinearLayout pbtns = ExeUi.row(this);
        pbtns.setPadding(0, ExeUi.dp(this, 10), 0, 0);
        TextView choose = ExeUi.button(this, ExeText.selectPublic(), false);
        choose.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                    | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            startActivityForResult(i, REQ_PUBLIC_TREE);
        });
        pbtns.addView(choose, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        pbtns.addView(ExeUi.spacer(this, 8));
        TextView resetPublic = ExeUi.button(this, ExeText.defaultPublic(), false);
        resetPublic.setOnClickListener(v -> {
            PublicStore.setTreeUri(this, null);
            renderSettings();
        });
        pbtns.addView(resetPublic, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        pub.addView(pbtns);

        LinearLayout batchRow = ExeUi.row(this);
        batchRow.setPadding(0, ExeUi.dp(this, 10), 0, 0);
        TextView batchMove = ExeUi.text(this, ExeText.batchMovePublic(), 10, ExeUi.AMBER, ExeUi.mono());
        batchMove.setPadding(0, ExeUi.dp(this, 6), ExeUi.dp(this, 12), 0);
        batchMove.setOnClickListener(v -> confirmMoveAllToPublic());
        batchRow.addView(batchMove, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView batchRestore = ExeUi.text(this, ExeText.batchRestore(), 10, ExeUi.DIM, ExeUi.mono());
        batchRestore.setPadding(0, ExeUi.dp(this, 6), 0, 0);
        batchRestore.setOnClickListener(v -> confirmRestoreAllToLocal());
        batchRow.addView(batchRestore, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        pub.addView(batchRow);
        TextView cleanCache = ExeUi.text(this, ExeText.cleanContainerCache(), 10, ExeUi.RED, ExeUi.mono());
        cleanCache.setPadding(0, ExeUi.dp(this, 8), 0, 0);
        cleanCache.setOnClickListener(v -> confirmCleanContainerCopies());
        pub.addView(cleanCache);
        body.addView(pub);

        body.addView(ExeUi.spacer(this, 14));
        LinearLayout sec = ExeUi.card(this);
        sec.addView(ExeUi.label(this, "SECURITY / LOCAL ONLY"));
        TextView st = ExeUi.text(this, ExeText.securityTitle(), 17, ExeUi.AMBER, ExeUi.display());
        st.setPadding(0, ExeUi.dp(this, 8), 0, 0);
        sec.addView(st);
        sec.addView(ExeUi.body(this, ExeText.securityBody()));
        body.addView(sec);

        body.addView(ExeUi.spacer(this, 20));
        body.addView(sectionTitle(ExeText.projectTitle()));
        LinearLayout info = ExeUi.card(this);
        info.addView(ExeUi.body(this, ExeText.engineLine()));
        info.addView(ExeUi.spacer(this, 6));
        info.addView(ExeUi.body(this, ExeText.engineVersion()));
        info.addView(ExeUi.spacer(this, 6));
        info.addView(ExeUi.body(this, ExeText.licenseLine()));
        info.addView(ExeUi.spacer(this, 8));
        TextView src = ExeUi.text(this, ExeText.sourceLine(), 11, ExeUi.AMBER, ExeUi.mono());
        src.setOnClickListener(v -> showInfo("SOURCE / LICENSE", ExeText.sourceLine() + "\n\nGPL-3.0 · Wine LGPL · Box64 MIT · DXVK zlib"));
        info.addView(src);
        TextView scan = ExeUi.text(this, ExeText.scanContainer(), 11, ExeUi.AMBER, ExeUi.mono());
        scan.setPadding(0, ExeUi.dp(this, 12), 0, 0);
        scan.setOnClickListener(v -> chooseScanContainer());
        info.addView(scan);
        TextView scanHint = ExeUi.body(this, ExeText.scanContainerHint());
        scanHint.setTextSize(10);
        scanHint.setTextColor(ExeUi.DIM);
        scanHint.setPadding(0, ExeUi.dp(this, 4), 0, 0);
        info.addView(scanHint);
        TextView exportFonts = ExeUi.text(this, ExeText.t("导出容器字体", "匯出容器字型", "Export container fonts"), 11, ExeUi.AMBER, ExeUi.mono());
        exportFonts.setPadding(0, ExeUi.dp(this, 10), 0, 0);
        exportFonts.setOnClickListener(v -> chooseFontContainer());
        info.addView(exportFonts);
        body.addView(info);

        body.addView(ExeUi.spacer(this, 18));
        LinearLayout data = ExeUi.card(this);
        data.addView(ExeUi.label(this, "RECORDS / JSON"));
        TextView importRecords = ExeUi.text(this, ExeText.t("导入记录 JSON", "匯入記錄 JSON", "Import records JSON"), 13, ExeUi.AMBER, ExeUi.display());
        importRecords.setPadding(0, ExeUi.dp(this, 8), 0, 0);
        importRecords.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("application/json");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            floatSuppressed = true;
            startActivityForResult(i, REQ_IMPORT_RECORDS);
        });
        data.addView(importRecords);
        data.addView(ExeUi.body(this, ExeText.t("读取由本插件导出的 execompat-apps.json，恢复应用配置；缺失文件会标记但不删除记录。",
                "讀取由本外掛匯出的 execompat-apps.json，恢復應用設定；遺失檔案會標記但不刪除記錄。",
                "Reads execompat-apps.json exported by this plugin and restores app profiles; missing files are marked, not deleted.")));
        TextView exportRecords = ExeUi.text(this, ExeText.t("导出记录 JSON", "匯出記錄 JSON", "Export records JSON"), 13, ExeUi.AMBER, ExeUi.display());
        exportRecords.setPadding(0, ExeUi.dp(this, 10), 0, 0);
        exportRecords.setOnClickListener(v -> exportRecords());
        data.addView(exportRecords);
        TextView cleanInvalid = ExeUi.text(this, ExeText.t("清理失效记录", "清理失效記錄", "Remove missing records"), 13, ExeUi.RED, ExeUi.display());
        cleanInvalid.setPadding(0, ExeUi.dp(this, 12), 0, 0);
        cleanInvalid.setOnClickListener(v -> confirmCleanInvalid());
        data.addView(cleanInvalid);
        body.addView(data);

        body.addView(ExeUi.spacer(this, 18));
        LinearLayout reset = ExeUi.card(this);
        reset.addView(ExeUi.label(this, "DATA"));
        TextView resetTitle = ExeUi.text(this, ExeText.resetApps(), 16, ExeUi.RED, ExeUi.display());
        resetTitle.setPadding(0, ExeUi.dp(this, 8), 0, 0);
        resetTitle.setOnClickListener(v -> confirmClear());
        reset.addView(resetTitle);
        reset.addView(ExeUi.body(this, ExeText.resetAppsHint()));
        body.addView(reset);
    }

    private View toggleRow(String title, String hint, String key, ToggleListener listener) {
        return toggleRow(title, hint, key, false, listener);
    }

    private View toggleRow(String title, String hint, String key, boolean defaultOn, ToggleListener listener) {
        LinearLayout row = ExeUi.row(this);
        row.setPadding(0, ExeUi.dp(this, 4), 0, ExeUi.dp(this, 10));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.addView(ExeUi.text(this, title, 15, ExeUi.TEXT, ExeUi.display()));
        TextView h = ExeUi.body(this, hint);
        h.setTextSize(11);
        h.setPadding(0, ExeUi.dp(this, 5), 0, 0);
        texts.addView(h);
        row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Switch sw = new Switch(this);
        sw.setChecked(prefs.getBoolean(key, defaultOn));
        if (Build.VERSION.SDK_INT >= 23) {
            int[][] states = new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}};
            sw.setThumbTintList(new android.content.res.ColorStateList(states, new int[]{ExeUi.AMBER, ExeUi.DIM}));
            sw.setTrackTintList(new android.content.res.ColorStateList(states, new int[]{0x66FFB020, 0x332A323D}));
        }
        sw.setOnCheckedChangeListener((buttonView, isChecked) -> {
            prefs.edit().putBoolean(key, isChecked).apply();
            listener.onChanged(isChecked);
        });
        row.addView(sw);
        return row;
    }

    private interface ToggleListener { void onChanged(boolean v); }

    private void applyIconSetting() {
        boolean show = prefs.getBoolean("show_icon", false);
        ComponentName alias = new ComponentName(getPackageName(), "com.winlator.execompat.LauncherAlias");
        try {
            getPackageManager().setComponentEnabledSetting(alias,
                    show ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED : PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP);
        }
        catch (Exception ignoredException10) { Logs.ignore(ignoredException10); }
    }

    private void startBackground(boolean toast) {
        try {
            Intent i = new Intent(this, CompatBackgroundService.class);
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(i); else startService(i);
            if (toast) Toast.makeText(this, ExeText.bgToggle(), Toast.LENGTH_SHORT).show();
        }
        catch (Exception e) {
            if (toast) Toast.makeText(this, e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void stopBackground() {
        stopService(new Intent(this, CompatBackgroundService.class));
    }

    private void initEngine() {
        if (engineInitializing) {
            Toast.makeText(this, ExeText.t("正在初始化，请稍候…", "正在初始化，請稍候…", "Initializing, please wait…"), Toast.LENGTH_SHORT).show();
            return;
        }
        engineInitializing = true;
        RootFSInstaller.installIfNeeded(this, (success, message) -> {
            engineInitializing = false;
            if (!success) {
                showInfo(ExeText.t("初始化失败", "初始化失敗", "Initialization failed"),
                        (message == null ? "未知错误" : message)
                                + "\n\nABI：" + (Build.SUPPORTED_ABIS.length > 0 ? Build.SUPPORTED_ABIS[0] : "unknown")
                                + "\n可尝试：确认安装包完整、预留 1.2 GB 空间后重试。");
                return;
            }
            int n = 0;
            try { n = new ContainerManager(this).getContainers().size(); } catch (Exception ignored) { Logs.ignore(ignored); }
            if (n == 0) {
                Toast.makeText(this, ExeText.t("系统文件已安装，正在创建默认容器…", "系統檔案已安裝，正在建立預設容器…", "Runtime installed; creating the default container…"), Toast.LENGTH_SHORT).show();
                createContainer();
            }
            else {
                renderHome();
                Toast.makeText(this, ExeText.t("兼容引擎已就绪", "相容引擎已就緒", "Compatibility engine is ready"), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void openEngine() {
        RootFS root = RootFS.find(this);
        if (!root.isUsable()) { initEngine(); return; }
        int n = 0;
        try { n = new ContainerManager(this).getContainers().size(); } catch (Exception ignored) { Logs.ignore(ignored); }
        if (n == 0) { createContainer(); return; }
        Intent i = new Intent(this, MainActivity.class);
        i.putExtra("selected_menu_item_id", R.id.menu_item_containers);
        startActivity(i);
    }

    private void createContainer() {
        RootFS root = RootFS.find(this);
        if (!root.isValid()) { showInfo(ExeText.warning(), ExeText.needRoot()); return; }
        ProgressDialog pd = progress(ExeText.creating());
        try {
            JSONObject data = new JSONObject();
            data.put("name", "EXE兼容");
            data.put("screenSize", "1280x720");
            new ContainerManager(this).createContainerAsync(data, container -> {
                if (pd.isShowing()) pd.dismiss();
                if (container == null) Toast.makeText(this, ExeText.launchFailed() + "container", Toast.LENGTH_LONG).show();
                else renderHome();
            });
        }
        catch (Exception e) {
            if (pd.isShowing()) pd.dismiss();
            showInfo(ExeText.warning(), e.getMessage());
        }
    }

    private void chooseImportMode() {
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(ExeUi.dp(this, 20), ExeUi.dp(this, 20), ExeUi.dp(this, 20), ExeUi.dp(this, 16));
        root.setBackground(ExeUi.box(0xFF151A21, ExeUi.AMBER, ExeUi.dp(this, 18)));
        root.addView(ExeUi.label(this, "IMPORT MODE"));
        TextView title = ExeUi.text(this, ExeText.selectModeTitle(), 22, ExeUi.TEXT, ExeUi.display());
        title.setPadding(0, ExeUi.dp(this, 8), 0, 0);
        root.addView(title);
        TextView hint = ExeUi.body(this, ExeText.selectModeHint());
        hint.setPadding(0, ExeUi.dp(this, 8), 0, ExeUi.dp(this, 10));
        root.addView(hint);

        root.addView(modeRow(d, "single", ExeText.modeSingle(), ExeText.modeSingleHint(), REQ_IMPORT_SINGLE));
        root.addView(modeRow(d, "folder", ExeText.modeFolder(), ExeText.modeFolderHint(), REQ_IMPORT_FOLDER));
        root.addView(modeRow(d, "zip", ExeText.modeZip(), ExeText.modeZipHint(), REQ_IMPORT_ZIP));
        root.addView(modeRow(d, "msi", "MSI", ExeText.modeMsiHint(), REQ_IMPORT_MSI));

        d.setContentView(root);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout((int)(getResources().getDisplayMetrics().widthPixels * 0.92f), ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        d.show();
    }

    private View modeRow(final Dialog d, final String mode, String name, String hint, final int request) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(ExeUi.dp(this, 13), ExeUi.dp(this, 11), ExeUi.dp(this, 13), ExeUi.dp(this, 11));
        row.setBackground(ExeUi.box(0xFF1B222C, ExeUi.LINE, ExeUi.dp(this, 12)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = ExeUi.dp(this, 9);
        row.setLayoutParams(lp);

        TextView t = ExeUi.text(this, name, 16, ExeUi.AMBER, ExeUi.display());
        row.addView(t);
        TextView h = ExeUi.body(this, hint);
        h.setTextSize(11);
        h.setTextColor(ExeUi.MUTED);
        h.setPadding(0, ExeUi.dp(this, 4), 0, 0);
        row.addView(h);
        row.setClickable(true);
        row.setOnClickListener(v -> {
            d.dismiss();
            pickForMode(mode, request);
        });
        return row;
    }

    private void pickForMode(String mode, int request) {
        Intent i;
        if ("folder".equals(mode)) {
            i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            floatSuppressed = true;
            startActivityForResult(i, request);
            return;
        }
        i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        floatSuppressed = true;
        startActivityForResult(i, request);
    }

    private void handleFolderPicked(final Uri uri, final String name) {
        folderQueueUris.add(uri);
        folderQueueNames.add(name == null ? "" : name);
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(ExeUi.dp(this, 18), ExeUi.dp(this, 18), ExeUi.dp(this, 18), ExeUi.dp(this, 14));
        root.setBackground(ExeUi.box(0xFF151A21, ExeUi.AMBER, ExeUi.dp(this, 16)));
        root.addView(ExeUi.label(this, "FOLDER QUEUE"));
        TextView title = ExeUi.text(this, ExeText.t("已加入 " + folderQueueUris.size() + " 个文件夹",
                "已加入 " + folderQueueUris.size() + " 個資料夾",
                folderQueueUris.size() + " folder(s) queued"), 21, ExeUi.TEXT, ExeUi.display());
        title.setPadding(0, ExeUi.dp(this, 8), 0, 0);
        root.addView(title);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < folderQueueNames.size(); i++) {
            TextView row = ExeUi.text(this, (i + 1) + ". " + folderQueueNames.get(i), 12, ExeUi.DIM, ExeUi.mono());
            row.setPadding(0, ExeUi.dp(this, 5), 0, 0);
            list.addView(row);
        }
        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        sv.addView(list);
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        LinearLayout row = ExeUi.row(this);
        row.setPadding(0, ExeUi.dp(this, 10), 0, 0);
        TextView cancel = ExeUi.button(this, ExeText.cancel(), false);
        cancel.setOnClickListener(v -> {
            folderQueueUris.clear();
            folderQueueNames.clear();
            d.dismiss();
        });
        row.addView(cancel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(ExeUi.spacer(this, 6));
        TextView more = ExeUi.button(this, ExeText.t("继续添加", "繼續加入", "Add more"), false);
        more.setOnClickListener(v -> {
            d.dismiss();
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            floatSuppressed = true;
            startActivityForResult(i, REQ_IMPORT_FOLDER);
        });
        row.addView(more, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(row);
        TextView start = ExeUi.button(this, ExeText.t("开始导入", "開始匯入", "Start import"), true);
        start.setOnClickListener(v -> {
            d.dismiss();
            startFolderQueue();
        });
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sp.topMargin = ExeUi.dp(this, 8);
        root.addView(start, sp);
        d.setContentView(root);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout((int)(getResources().getDisplayMetrics().widthPixels * 0.92f),
                    (int)(getResources().getDisplayMetrics().heightPixels * 0.72f));
        }
        d.show();
    }

    private void startFolderQueue() {
        if (folderQueueUris.isEmpty()) return;
        batchUris.clear();
        batchModes.clear();
        batchNames.clear();
        for (int i = 0; i < folderQueueUris.size(); i++) {
            batchUris.add(folderQueueUris.get(i));
            batchModes.add("folder");
            batchNames.add(i < folderQueueNames.size() ? folderQueueNames.get(i) : "folder-" + (i + 1));
        }
        folderQueueUris.clear();
        folderQueueNames.clear();
        startBatch("folder");
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        floatSuppressed = false;
        if (requestCode == REQ_ALL_FILES) {
            // 全文件访问是系统设置页开关，返回结果码不可靠，统一回到 onResume 再判断。
            return;
        }
        if (resultCode != Activity.RESULT_OK || data == null) {
            if (batchActive) {
                batchActive = false;
                batchMode = "single";
                FloatState.finishImport();
                Toast.makeText(this, ExeText.cancelled(), Toast.LENGTH_SHORT).show();
            }
            return;
        }
        if ((requestCode == REQ_IMPORT_SINGLE || requestCode == REQ_IMPORT_ZIP || requestCode == REQ_IMPORT_MSI)
                && data.getClipData() != null && data.getClipData().getItemCount() > 1) {
            batchMode = requestCode == REQ_IMPORT_ZIP ? "zip" : (requestCode == REQ_IMPORT_MSI ? "msi" : "single");
            batchUris.clear();
            batchModes.clear();
            batchNames.clear();
            for (int i = 0; i < data.getClipData().getItemCount(); i++) {
                Uri u = data.getClipData().getItemAt(i).getUri();
                if (u != null) {
                    String pickedName = queryName(u);
                    batchUris.add(u);
                    batchModes.add(modeForName(pickedName, batchMode));
                    batchNames.add(pickedName == null ? "" : pickedName);
                    takePersist(u);
                }
            }
            if (!batchUris.isEmpty()) {
                batchIndex = 0;
                batchDone = 0;
                batchActive = true;
                batchNext();
                return;
            }
        }
        Uri uri = data.getData();
        if (uri == null && data.getClipData() != null && data.getClipData().getItemCount() > 0)
            uri = data.getClipData().getItemAt(0).getUri();
        if (uri == null) return;
        takePersist(uri);
        if (requestCode == REQ_PUBLIC_TREE || requestCode == REQ_PUBLIC_TREE_FONTS) {
            try {
                getContentResolver().takePersistableUriPermission(uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                PublicStore.setTreeUri(this, uri);
                Toast.makeText(this, ExeText.publicSaved(), Toast.LENGTH_SHORT).show();
                renderSettings();
                if (requestCode == REQ_PUBLIC_TREE_FONTS && pendingFontContainer != null) {
                    Container c = pendingFontContainer;
                    pendingFontContainer = null;
                    doExportFontsSaf(c);
                }
            } catch (Exception ex) {
                showInfo(ExeText.warning(), ExeText.publicPickFail());
            }
            return;
        }
        if (requestCode == REQ_IMPORT_RECORDS) {
            importRecords(uri);
            return;
        }
        if (requestCode == REQ_IMPORT_FOLDER) {
            String name = null;
            try {
                DocumentFile tree = DocumentFile.fromTreeUri(this, uri);
                if (tree != null) name = tree.getName();
            } catch (Exception ignoredException11) { Logs.ignore(ignoredException11); }
            if (name == null || name.isEmpty()) name = queryName(uri);
            if (name == null || name.isEmpty()) name = "folder-" + (folderQueueUris.size() + 1);
            handleFolderPicked(uri, name);
            return;
        }
        String name = queryName(uri);
        if (requestCode == REQ_IMPORT_ZIP) {
            if (name == null || !PackageImporter.isArchive(name)) {
                showInfo(ExeText.unsupported(), ExeText.modeZipHint());
                return;
            }
            beginImport("zip", uri, name);
            return;
        }
        if (requestCode == REQ_IMPORT_MSI) {
            String k = LaunchKind.of(name);
            if (name == null || !(name.toLowerCase(java.util.Locale.ENGLISH).endsWith(".msi")
                    || name.toLowerCase(java.util.Locale.ENGLISH).endsWith(".msp") || LaunchKind.MSI.equals(k))) {
                showInfo(ExeText.unsupported(), ExeText.modeMsiHint());
                return;
            }
            beginImport("msi", uri, name);
            return;
        }
        if (requestCode == REQ_IMPORT_SINGLE) {
            String kind = LaunchKind.of(name);
            if (name == null || kind.isEmpty()) {
                showInfo(ExeText.unsupported(), ExeText.notExe());
                return;
            }
            beginImport(LaunchKind.MSI.equals(kind) ? "msi" : "single", uri, name);
        }
    }

    private String modeForName(String name, String fallback) {
        if (name != null && PackageImporter.isArchive(name)) return "zip";
        if (name != null) {
            String low = name.toLowerCase(java.util.Locale.ENGLISH);
            if (low.endsWith(".msi") || low.endsWith(".msp")) return "msi";
        }
        String kind = LaunchKind.of(name == null ? "" : name);
        if (!kind.isEmpty()) return LaunchKind.MSI.equals(kind) ? "msi" : "single";
        return fallback == null || fallback.isEmpty() ? "single" : fallback;
    }

    private void finishBatchStep(boolean stop) {
        FloatState.finishImport();
        if (!batchActive) return;
        if (stop) {
            batchActive = false;
            batchMode = "single";
            Toast.makeText(this, ExeText.cancelled(), Toast.LENGTH_SHORT).show();
            renderHome();
            return;
        }
        batchNext();
    }

    private void startBatch(String fallback) {
        if (batchUris.isEmpty()) return;
        if (prefs.getBoolean("background", false)) {
            startServiceBatch();
            return;
        }
        batchIndex = 0;
        batchDone = 0;
        batchActive = true;
        batchMode = fallback == null || fallback.isEmpty() ? "single" : fallback;
        batchNext();
    }

    private void startServiceBatch() {
        serviceBatch = true;
        serviceBatchDone = 0;
        serviceBatchTotal = batchUris.size();
        saveServiceBatchState();
        batchActive = false;
        FloatState.beginImport("batch");
        try {
            ImportJobService.startBatch(this, batchUris, batchModes, batchNames);
            Toast.makeText(this, ExeText.t("批量导入已交给后台服务，可按通知栏取消。",
                    "批次匯入已交給後台服務，可按通知欄取消。",
                    "Batch import handed to the background service; cancel from the notification."),
                    Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            serviceBatch = false;
            clearServiceBatchState();
            FloatState.finishImport();
            showInfo(ExeText.warning(), safeMessage(e));
        }
        batchUris.clear();
        batchModes.clear();
        batchNames.clear();
    }

    private void saveServiceBatchState() {
        prefs.edit().putBoolean("service_batch_pending", true)
                .putInt("service_batch_done", serviceBatchDone)
                .putInt("service_batch_total", serviceBatchTotal).apply();
    }

    private void clearServiceBatchState() {
        prefs.edit().remove("service_batch_pending").remove("service_batch_done")
                .remove("service_batch_total").apply();
    }

    private void restoreServiceBatchState() {
        if (!prefs.getBoolean("service_batch_pending", false)) return;
        serviceBatch = true;
        serviceBatchDone = prefs.getInt("service_batch_done", 0);
        serviceBatchTotal = prefs.getInt("service_batch_total", serviceBatchDone);
        if (serviceBatchTotal < serviceBatchDone) serviceBatchTotal = serviceBatchDone;
    }

    private void markServiceBatchDone() {
        serviceBatchDone++;
        saveServiceBatchState();
    }

    private void processNextServiceResult() {
        if (!serviceBatch) return;
        if (serviceResults.isEmpty()) {
            serviceBatch = false;
            int n = serviceBatchDone;
            clearServiceBatchState();
            FloatState.finishImport();
            showInfo(ExeText.batchDone(), ExeText.batchDoneBody(n));
            renderHome();
            return;
        }
        JSONObject o = serviceResults.remove(0);
        String status = o.optString("status");
        String src = o.optString("sourceUri", "");
        if (pendingStore != null && !src.isEmpty()) pendingStore.remove(src);
        if ("error".equals(status)) {
            markServiceBatchDone();
            if (o.optBoolean("cancelled", false)) {
                serviceBatch = false;
                clearServiceBatchState();
                FloatState.finishImport();
                Toast.makeText(this, ExeText.cancelled(), Toast.LENGTH_SHORT).show();
                renderHome();
                return;
            }
            Toast.makeText(this, ExeText.importFailed() + o.optString("message", ""), Toast.LENGTH_SHORT).show();
            processNextServiceResult();
            return;
        }
        if ("no_launch".equals(status) || "cancelled".equals(status)) {
            markServiceBatchDone();
            if ("cancelled".equals(status)) {
                serviceBatch = false;
                clearServiceBatchState();
                FloatState.finishImport();
                Toast.makeText(this, ExeText.cancelled(), Toast.LENGTH_SHORT).show();
                renderHome();
                return;
            }
            Toast.makeText(this, ExeText.noLaunchFile(), Toast.LENGTH_SHORT).show();
            processNextServiceResult();
            return;
        }
        PackageImporter.Imported im = new PackageImporter.Imported();
        im.root = new File(o.optString("root", ""));
        im.displayName = o.optString("displayName", "");
        im.mode = o.optString("mode", "single");
        im.sourceUri = src;
        if (!im.root.exists()) {
            markServiceBatchDone();
            processNextServiceResult();
            return;
        }
        if (o.has("candidates")) {
            JSONArray arr = o.optJSONArray("candidates");
            java.util.List<File> candidates = new java.util.ArrayList<>();
            if (arr != null) for (int k = 0; k < arr.length(); k++) {
                File f = new File(arr.optString(k));
                if (f.isFile() && LaunchKind.supported(f)) candidates.add(f);
            }
            if (candidates.isEmpty()) {
                PackageImporter.deleteRecursive(im.root);
                markServiceBatchDone();
                processNextServiceResult();
                return;
            }
            if (candidates.size() > 1) {
                /* 后台批量不再替用户选第一个启动文件；回到前台后逐个弹选择器。 */
                runOnUiThread(() -> showLaunchPicker(im, candidates));
            } else {
                completeImport(im, candidates.get(0), im.mode);
            }
        } else {
            File launch = new File(o.optString("launch", ""));
            if (!launch.isFile()) {
                markServiceBatchDone();
                processNextServiceResult();
                return;
            }
            completeImport(im, launch, im.mode);
        }
    }

    private void batchNext() {
        if (!batchActive) return;
        if (FloatState.importCancel) {
            batchActive = false;
            batchMode = "single";
            FloatState.finishImport();
            Toast.makeText(this, ExeText.cancelled(), Toast.LENGTH_SHORT).show();
            renderHome();
            return;
        }
        if (batchIndex >= batchUris.size()) {
            batchActive = false;
            int n = batchDone;
            FloatState.finishImport();
            batchMode = "single";
            showInfo(ExeText.batchDone(), ExeText.batchDoneBody(n));
            renderHome();
            return;
        }
        int pos = batchIndex++;
        Uri uri = batchUris.get(pos);
        String mode = pos < batchModes.size() ? batchModes.get(pos) : batchMode;
        String name = pos < batchNames.size() ? batchNames.get(pos) : queryName(uri);
        if (name == null || name.isEmpty()) name = "app-" + (pos + 1);
        beginImport(mode, uri, name);
    }

    private void beginImport(final String mode, final Uri uri, final String name) {
        if (FloatState.importing) {
            Toast.makeText(this, ExeText.t("已有导入在进行，请等当前任务结束或取消后再试。",
                    "已有匯入正在進行，請等目前任務結束或取消後再試。",
                    "An import is already running; finish or cancel it first."), Toast.LENGTH_LONG).show();
            return;
        }
        if (pendingStore != null) pendingStore.add(new PendingImportStore.Task(mode, uri.toString(), name));
        if (prefs.getBoolean("background", false) && !batchActive) {
            FloatState.beginImport(name);
            try {
                ImportJobService.start(this, mode, uri, name);
                Toast.makeText(this, ExeText.t("已交给后台导入，可在通知栏查看进度",
                        "已交給後台匯入，可在通知欄查看進度",
                        "Import handed to the background service; check the notification"), Toast.LENGTH_SHORT).show();
            } catch (Exception ex) {
                FloatState.finishImport();
                showInfo(ExeText.warning(), safeMessage(ex));
            }
            return;
        }
        final AtomicBoolean cancel = new AtomicBoolean(false);
        final ProgressDialog pd = progress(ExeText.importing(), true, true);
        pd.setButton(DialogInterface.BUTTON_NEGATIVE, ExeText.cancel(), (dialog, which) -> {
            cancel.set(true);
            dialog.dismiss();
        });
        final PackageImporter.Progress progress = stage(pd, cancel);
        FloatState.beginImport(name);
        IO.execute(() -> {
            try {
                PackageImporter.Imported im;
                if ("folder".equals(mode)) im = PackageImporter.tree(this, uri, name, progress);
                else if ("zip".equals(mode)) im = PackageImporter.zip(this, uri, name, progress);
                else if ("msi".equals(mode)) im = PackageImporter.msi(this, uri, name, progress);
                else im = PackageImporter.single(this, uri, name, progress);
                im.sourceUri = uri.toString();

                if ("folder".equals(mode) || "zip".equals(mode)) {
                    progress.on(-1, ExeText.scanning());
                    java.util.List<File> list = PackageImporter.scanLaunchFiles(im.root);
                    final java.util.List<File> candidates = list;
                    runOnUiThread(() -> {
                        if (pd.isShowing()) pd.dismiss();
                        if (candidates.isEmpty()) {
                            if (pendingStore != null) pendingStore.remove(im.sourceUri);
                            boolean stop = FloatState.importCancel;
                            FloatState.finishImport();
                            showInfo(ExeText.unsupported(), ExeText.noLaunchFile());
                            PackageImporter.deleteRecursive(im.root);
                            finishBatchStep(stop);
                            return;
                        }
                        showLaunchPicker(im, candidates);
                    });
                }
                else {
                    final File launch = im.root.isDirectory()
                            ? firstFile(im.root) : im.root;
                    runOnUiThread(() -> {
                        if (pd.isShowing()) pd.dismiss();
                        if (launch == null) {
                            if (pendingStore != null) pendingStore.remove(im.sourceUri);
                            boolean stop = FloatState.importCancel;
                            FloatState.finishImport();
                            showInfo(ExeText.unsupported(), ExeText.noLaunchFile());
                            finishBatchStep(stop);
                            return;
                        }
                        completeImport(im, launch, mode);
                    });
                }
            }
            catch (Exception ex) {
                runOnUiThread(() -> {
                    if (pd.isShowing()) pd.dismiss();
                    if (pendingStore != null) pendingStore.remove(uri.toString());
                    if (ex instanceof PackageImporter.CancelledException || cancel.get() || FloatState.importCancel) {
                        Toast.makeText(this, ExeText.cancelled(), Toast.LENGTH_SHORT).show();
                    }
                    else showInfo(ExeText.warning(), ExeText.importFailed() + safeMessage(ex));
                    boolean stop = cancel.get() || ex instanceof PackageImporter.CancelledException || FloatState.importCancel;
                    finishBatchStep(stop);
                });
            }
        });
    }

    private void handleBackgroundResult() {
        JSONArray batch = ImportJobService.takeResults(this);
        if (batch != null) {
            if (!serviceBatch) {
                serviceBatch = true;
                serviceBatchDone = prefs.getInt("service_batch_done", 0);
                serviceBatchTotal = prefs.getInt("service_batch_total", 0);
                if (serviceBatchTotal < batch.length()) serviceBatchTotal = batch.length();
                saveServiceBatchState();
            }
            for (int i = 0; i < batch.length(); i++) {
                JSONObject r = batch.optJSONObject(i);
                if (r != null) serviceResults.add(r);
            }
            if (!serviceResults.isEmpty() && !FloatState.importing) FloatState.beginImport("batch");
            processNextServiceResult();
            return;
        }
        org.json.JSONObject o = ImportJobService.takeResult(this);
        if (o == null) return;
        final String status = o.optString("status");
        final String src = o.optString("sourceUri", "");
        if (pendingStore != null && !src.isEmpty()) pendingStore.remove(src);
        if ("error".equals(status)) {
            boolean cancelled = o.optBoolean("cancelled", false);
            if (cancelled) Toast.makeText(this, ExeText.cancelled(), Toast.LENGTH_SHORT).show();
            else showInfo(ExeText.warning(), ExeText.importFailed() + o.optString("message", ""));
            advanceServiceBatch(cancelled);
            return;
        }
        if ("no_launch".equals(status)) {
            showInfo(ExeText.unsupported(), ExeText.noLaunchFile());
            advanceServiceBatch(false);
            return;
        }
        PackageImporter.Imported im = new PackageImporter.Imported();
        im.root = new File(o.optString("root", ""));
        im.displayName = o.optString("displayName", "");
        im.mode = o.optString("mode", "single");
        im.sourceUri = src;
        if (!im.root.exists()) {
            showInfo(ExeText.warning(), ExeText.importFailed() + "missing root");
            advanceServiceBatch(false);
            return;
        }
        if (o.has("candidates")) {
            org.json.JSONArray arr = o.optJSONArray("candidates");
            java.util.List<File> candidates = new java.util.ArrayList<>();
            if (arr != null) for (int i = 0; i < arr.length(); i++) candidates.add(new File(arr.optString(i)));
            FloatState.finishImport();
            if (candidates.isEmpty()) {
                PackageImporter.deleteRecursive(im.root);
                showInfo(ExeText.unsupported(), ExeText.noLaunchFile());
                advanceServiceBatch(false);
            } else {
                runOnUiThread(() -> showLaunchPicker(im, candidates));
            }
        } else {
            File launch = new File(o.optString("launch", ""));
            if (!launch.isFile()) {
                showInfo(ExeText.unsupported(), ExeText.noLaunchFile());
                advanceServiceBatch(false);
                return;
            }
            runOnUiThread(() -> completeImport(im, launch, im.mode));
        }
    }

    private File firstFile(File root) {
        if (root == null) return null;
        if (root.isFile()) return root;
        File[] fs = root.listFiles();
        if (fs == null) return null;
        for (File f : fs) if (f.isFile() && LaunchKind.supported(f)) return f;
        return null;
    }

    private void advanceServiceBatch(boolean stop) {
        if (!serviceBatch) {
            FloatState.finishImport();
            return;
        }
        markServiceBatchDone();
        if (stop) {
            serviceBatch = false;
            clearServiceBatchState();
            FloatState.finishImport();
            renderHome();
        } else {
            processNextServiceResult();
        }
    }

    private void discardLaunchPicker(PackageImporter.Imported im) {
        if (pendingStore != null) pendingStore.remove(im.sourceUri);
        FloatState.finishImport();
        PackageImporter.deleteRecursive(im.root);
        if (serviceBatch) {
            markServiceBatchDone();
            processNextServiceResult();
        } else if (batchActive) {
            batchNext();
        }
    }

    private void showLaunchPicker(final PackageImporter.Imported im, final java.util.List<File> candidates) {
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(ExeUi.dp(this, 18), ExeUi.dp(this, 18), ExeUi.dp(this, 18), ExeUi.dp(this, 12));
        root.setBackground(ExeUi.box(0xFF151A21, ExeUi.AMBER, ExeUi.dp(this, 18)));
        root.addView(ExeUi.label(this, "LAUNCH FILE / MANUAL"));
        TextView title = ExeUi.text(this, ExeText.selectLaunchTitle(), 21, ExeUi.TEXT, ExeUi.display());
        title.setPadding(0, ExeUi.dp(this, 8), 0, 0);
        root.addView(title);
        TextView hint = ExeUi.body(this, ExeText.selectLaunchHint());
        hint.setTextSize(12);
        hint.setPadding(0, ExeUi.dp(this, 7), 0, ExeUi.dp(this, 8));
        root.addView(hint);

        EditText search = edit(ExeText.candidateSearch(), "", false);
        root.addView(search);

        final LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        sv.addView(list, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        final int[] page = {0};
        final String[] query = {""};
        final int pageSize = 80;
        final Context ctx = ExeCompatActivity.this;
        final Runnable[] render = new Runnable[1];
        render[0] = new Runnable() {
            @Override public void run() {
                list.removeAllViews();
                java.util.List<File> filtered = new java.util.ArrayList<>();
                String q = query[0].trim().toLowerCase(java.util.Locale.ENGLISH);
                for (File f : candidates) {
                    String all = (f.getName() + " " + PackageImporter.relative(im.root, f)).toLowerCase(java.util.Locale.ENGLISH);
                    if (q.isEmpty() || all.contains(q)) filtered.add(f);
                }
                int pages = Math.max(1, (filtered.size() + pageSize - 1) / pageSize);
                if (page[0] >= pages) page[0] = pages - 1;
                if (page[0] < 0) page[0] = 0;
                int start = page[0] * pageSize;
                int end = Math.min(filtered.size(), start + pageSize);
                TextView count = ExeUi.text(ctx, ExeText.candidateCount(filtered.size(), page[0] + 1, pages), 10, ExeUi.DIM, ExeUi.mono());
                count.setPadding(0, ExeUi.dp(ctx, 4), 0, ExeUi.dp(ctx, 6));
                list.addView(count);
                if (filtered.isEmpty()) {
                    list.addView(ExeUi.body(ctx, ExeText.noSearchResult()));
                }
                for (int i = start; i < end; i++) {
                    final File f = filtered.get(i);
                    LinearLayout row = new LinearLayout(ctx);
                    row.setOrientation(LinearLayout.VERTICAL);
                    row.setPadding(ExeUi.dp(ctx, 12), ExeUi.dp(ctx, 9), ExeUi.dp(ctx, 12), ExeUi.dp(ctx, 9));
                    row.setBackground(ExeUi.box(0xFF1B222C, ExeUi.LINE, ExeUi.dp(ctx, 10)));
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    lp.bottomMargin = ExeUi.dp(ctx, 8);
                    row.setLayoutParams(lp);
                    LinearLayout top = ExeUi.row(ctx);
                    top.addView(ExeUi.pill(ctx, LaunchKind.of(f.getName()), ExeUi.AMBER));
                    top.addView(ExeUi.spacer(ctx, 7));
                    TextView n = ExeUi.text(ctx, f.getName(), 14, ExeUi.TEXT, ExeUi.display());
                    n.setMaxLines(1);
                    n.setEllipsize(android.text.TextUtils.TruncateAt.END);
                    top.addView(n, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                    row.addView(top);
                    LinearLayout meta = ExeUi.row(ctx);
                    meta.setPadding(0, ExeUi.dp(ctx, 5), 0, 0);
                    TextView rel = ExeUi.text(ctx, PackageImporter.relative(im.root, f), 10, ExeUi.DIM, ExeUi.mono());
                    rel.setMaxLines(1);
                    rel.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
                    meta.addView(rel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                    meta.addView(ExeUi.text(ctx, size(f.length()), 10, ExeUi.DIM, ExeUi.mono()));
                    row.addView(meta);
                    row.setClickable(true);
                    row.setOnClickListener(v -> {
                        d.dismiss();
                        completeImport(im, f, im.mode);
                    });
                    list.addView(row);
                }
                LinearLayout pager = ExeUi.row(ctx);
                pager.setPadding(0, ExeUi.dp(ctx, 6), 0, 0);
                TextView prev = ExeUi.button(ctx, ExeText.prev(), false);
                prev.setEnabled(page[0] > 0);
                prev.setOnClickListener(v -> { if (page[0] > 0) { page[0]--; render[0].run(); } });
                pager.addView(prev, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                pager.addView(ExeUi.spacer(ctx, 8));
                TextView next = ExeUi.button(ctx, ExeText.next(), false);
                next.setEnabled(page[0] + 1 < pages);
                next.setOnClickListener(v -> { if (page[0] + 1 < pages) { page[0]++; render[0].run(); } });
                pager.addView(next, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                list.addView(pager);
            }
        };
        search.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(android.text.Editable s) {
                query[0] = s == null ? "" : s.toString();
                page[0] = 0;
                render[0].run();
            }
        });
        render[0].run();

        TextView cancel = ExeUi.button(this, ExeText.cancel(), false);
        cancel.setOnClickListener(v -> {
            d.dismiss();
            discardLaunchPicker(im);
        });
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = ExeUi.dp(this, 8);
        root.addView(cancel, clp);
        d.setContentView(root);
        d.setCancelable(true);
        final android.os.Handler watchHandler = new android.os.Handler(android.os.Looper.getMainLooper());
        final Runnable[] watcher = new Runnable[1];
        watcher[0] = () -> {
            if (!d.isShowing()) return;
            if (FloatState.importCancel) {
                batchActive = false;
                batchMode = "single";
                d.dismiss();
                discardLaunchPicker(im);
                Toast.makeText(this, ExeText.cancelled(), Toast.LENGTH_SHORT).show();
                return;
            }
            watchHandler.postDelayed(watcher[0], 300);
        };
        d.setOnDismissListener(dialog -> watchHandler.removeCallbacks(watcher[0]));
        watchHandler.postDelayed(watcher[0], 300);
        d.setOnCancelListener(dialog -> discardLaunchPicker(im));
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout((int)(getResources().getDisplayMetrics().widthPixels * 0.94f),
                    (int)(getResources().getDisplayMetrics().heightPixels * 0.82f));
        }
        d.show();
    }

    private void completeImport(final PackageImporter.Imported im, final File launch, final String mode) {
        final AtomicBoolean cancel = new AtomicBoolean(false);
        final ProgressDialog pd = progress(ExeText.analyzing(), true, true);
        pd.setButton(DialogInterface.BUTTON_NEGATIVE, ExeText.cancel(), (dialog, which) -> {
            cancel.set(true);
            dialog.dismiss();
        });
        final PackageImporter.Progress progress = stage(pd, cancel);
        IO.execute(() -> {
            try {
                PackageImporter.Analysis a = PackageImporter.analyze(im.root, launch, mode);
                // 0046：导入时就顺手把内置 JRE 解到 C:\ecx\jre（只解一次），
                // 这样 java -jar 类程序第一次点开就能直接跑，不用等启动时再解。
                try {
                    File driveC = PackageImporter.driveCRoot(launch);
                    if (driveC != null && !JreRuntime.ready(driveC)) {
                        progress.on(85, ExeText.t("准备内置 Java 运行环境", "準備內建 Java 執行環境", "Preparing bundled Java runtime"));
                        JreRuntime.ensure(this, driveC);
                    }
                }
                catch (Throwable ignored) {}
                progress.on(90, ExeText.preparing());
                File runner = PackageImporter.prepareRunner(im.root, launch, a.kind);
                final String hash = PackageImporter.sha256(launch);
                final File finalRunner = runner;
                final PackageImporter.Analysis finalA = a;
                runOnUiThread(() -> {
                    if (pd.isShowing()) pd.dismiss();
                    AppStore.AppEntry e = new AppStore.AppEntry();
                    e.id = System.currentTimeMillis() + "-" + Integer.toHexString(new java.util.Random().nextInt(0x7fffffff));
                    e.name = im.displayName;
                    e.path = launch.getAbsolutePath();
                    e.rootPath = im.root.getAbsolutePath();
                    e.launchPath = launch.getAbsolutePath();
                    e.runnerPath = finalRunner.getAbsolutePath();
                    e.launchName = launch.getName();
                    e.kind = finalA.kind;
                    e.mode = mode;
                    e.arch = finalA.arch;
                    e.verdict = finalA.verdict;
                    e.reason = finalA.reason;
                    e.needsFiles = finalA.needsFiles;
                    e.depNote = finalA.depNote;
                    e.fileVersion = finalA.fileVersion;
                    e.company = finalA.company;
                    e.signed = finalA.signed;
                    e.authState = finalA.authState;
                    e.authDetail = finalA.authDetail;
                    e.targetPath = finalA.targetPath;
                    e.iconPath = finalA.iconPath;
                    e.sourceUri = im.sourceUri;
                    e.size = finalA.size;
                    e.time = System.currentTimeMillis();
                    e.isPublic = false;
                    e.hash = hash;
                    AppStore.AppEntry dup = null;
                    if (hash != null && !hash.isEmpty()) {
                        for (AppStore.AppEntry old : apps) {
                            if (hash.equals(old.hash) && !old.root().getAbsolutePath().equals(im.root.getAbsolutePath())) { dup = old; break; }
                        }
                    }
                    if (pendingStore != null) pendingStore.remove(im.sourceUri);
                    if (serviceBatch) {
                        addEntry(e);
                        markServiceBatchDone();
                        processNextServiceResult();
                        return;
                    }
                    if (batchActive) {
                        addEntry(e);
                        batchDone++;
                        finishBatchStep(FloatState.importCancel);
                        return;
                    }
                    FloatState.finishImport();
                    if (dup != null) {
                        final AppStore.AppEntry old = dup;
                        showChoiceDialog(ExeText.duplicateTitle(),
                                ExeText.duplicateBody() + "\n" + e.name,
                                ExeText.replace(), ExeText.keepBoth(),
                                () -> {
                                    deleteAppFiles(old);
                                    apps.remove(old);
                                    addEntry(e);
                                    askMove(e);
                                },
                                () -> {
                                    PackageImporter.deleteRecursive(im.root);
                                    showDetail(old);
                                });
                    }
                    else {
                        addEntry(e);
                        askMove(e);
                    }
                });
            }
            catch (Exception ex) {
                if (!cancel.get()) PackageImporter.deleteRecursive(im.root);
                runOnUiThread(() -> {
                    boolean stop = cancel.get() || ex instanceof PackageImporter.CancelledException || FloatState.importCancel;
                    if (pd.isShowing()) pd.dismiss();
                    if (cancel.get() || ex instanceof PackageImporter.CancelledException)
                        Toast.makeText(this, ExeText.cancelled(), Toast.LENGTH_SHORT).show();
                    else showInfo(ExeText.warning(), ExeText.importFailed() + safeMessage(ex));
                    if (serviceBatch) {
                        markServiceBatchDone();
                        if (stop) {
                            serviceBatch = false;
                            clearServiceBatchState();
                            FloatState.finishImport();
                            renderHome();
                        } else processNextServiceResult();
                        return;
                    }
                    finishBatchStep(stop);
                });
            }
        });
    }

    private void askMove(final AppStore.AppEntry e) {
        showChoiceDialog(ExeText.moveTitle(),
                ExeText.moveBody() + "\n\n" + ExeText.launchFileLabel() + e.launchName
                        + "\n" + ExeText.depLabel() + (e.needsFiles ? ExeText.needsFiles() : ExeText.standalone())
                        + "\n" + ExeText.publicLabel(),
                ExeText.moveToPublic(), ExeText.keepLocal(),
                () -> ensureStorageThenMove(e), () -> showDetail(e));
    }

    private void ensureStorageThenMove(final AppStore.AppEntry e) {
        if (Build.VERSION.SDK_INT >= 30 && !Environment.isExternalStorageManager()) {
            pendingEntry = e;
            try {
                Intent i = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:" + getPackageName()));
                startActivityForResult(i, REQ_ALL_FILES);
            } catch (Exception ex) {
                try {
                    startActivityForResult(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION), REQ_ALL_FILES);
                } catch (Exception ex2) {
                    showInfo(ExeText.warning(), ExeText.storageDenied());
                }
            }
            return;
        }
        if (Build.VERSION.SDK_INT >= 23 && Build.VERSION.SDK_INT < 30
                && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != PackageManager.PERMISSION_GRANTED) {
            pendingEntry = e;
            requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, REQ_STORAGE);
            return;
        }
        moveEntry(e);
    }

    private void moveEntry(final AppStore.AppEntry e) {
        if (PublicStore.treeUri(this) != null) {
            moveEntrySaf(e);
            return;
        }
        final ProgressDialog pd = progress(ExeText.moving(), true);
        final PackageImporter.Progress progress = stage(pd);
        final File oldRoot = new File(e.rootPath);
        final File oldLaunch = new File(e.launchPath);
        final File oldRunner = e.runner() != null ? e.runner() : oldLaunch;
        IO.execute(() -> {
            try {
                File dest = PackageImporter.moveToPublic(oldRoot, e.name, progress);
                final String launchRel = PackageImporter.relative(oldRoot, oldLaunch);
                final String runnerRel = PackageImporter.relative(oldRoot, oldRunner);
                final File newLaunch = new File(dest, launchRel);
                final File newRunner = new File(dest, runnerRel);
                runOnUiThread(() -> {
                    if (pd.isShowing()) pd.dismiss();
                    e.rootPath = dest.getAbsolutePath();
                    e.launchPath = newLaunch.getAbsolutePath();
                    e.localRootPath = oldRoot.getAbsolutePath();
                    e.runnerPath = newRunner.getAbsolutePath();
                    e.path = e.launchPath;
                    e.isPublic = true;
                    commitEntry(e);
                });
            }
            catch (Exception ex) {
                runOnUiThread(() -> {
                    if (pd.isShowing()) pd.dismiss();
                    showInfo(ExeText.moveFailed(), safeMessage(ex));
                    commitEntry(e);
                });
            }
        });
    }

    private void confirmMoveAllToPublic() {
        if (apps.isEmpty()) { showInfo(ExeText.publicTitle(), ExeText.emptyApps()); return; }
        int count = 0;
        for (AppStore.AppEntry e : apps) if (!e.isPublic && !"container".equals(e.mode)) count++;
        if (count == 0) { showInfo(ExeText.publicTitle(), ExeText.t("没有可移动的应用", "沒有可移動的應用", "No app can be moved")); return; }
        showDialog(ExeText.moveTitle(), ExeText.t("将把 " + count + " 个应用移到公共目录；移动后会删除私有副本。确定继续？",
                "將把 " + count + " 個應用移到公共目錄；移動後會刪除私有副本。確定繼續？",
                "Move " + count + " app(s) to the public folder? Private copies will be deleted."),
                ExeText.moveToPublic(), ExeText.cancel(), () -> moveAllToPublic(), null);
    }

    private void confirmRestoreAllToLocal() {
        showDialog(ExeText.publicTitle(), ExeText.t("将把公共目录里的应用恢复到本地，可能覆盖同名本地文件。确定继续？",
                "將把公共目錄裡的應用恢復到本機，可能覆寫同名本機檔案。確定繼續？",
                "Restore public apps to local storage? Same-name local files may be overwritten."),
                ExeText.batchRestore(), ExeText.cancel(), () -> restoreAllToLocal(), null);
    }

    private void moveAllToPublic() {
        if (apps.isEmpty()) { showInfo(ExeText.publicTitle(), ExeText.emptyApps()); return; }
        final java.util.List<AppStore.AppEntry> list = new java.util.ArrayList<>(apps);
        final ProgressDialog pd = progress(ExeText.moving(), true, true);
        final AtomicBoolean cancel = new AtomicBoolean(false);
        pd.setButton(DialogInterface.BUTTON_NEGATIVE, ExeText.cancel(), (dialog, which) -> {
            cancel.set(true);
            dialog.dismiss();
        });
        final PackageImporter.Progress progress = stage(pd, cancel);
        IO.execute(() -> {
            int moved = 0;
            try {
                for (AppStore.AppEntry e : list) {
                    if (cancel.get()) throw new PackageImporter.CancelledException();
                    if (e.isPublic || "container".equals(e.mode)) continue;
                    File oldRoot = e.root();
                    if (!oldRoot.exists()) continue;
                    String localRoot = oldRoot.getAbsolutePath();
                    if (PublicStore.treeUri(this) != null) {
                        DocumentFile dir = PublicStore.moveToPublic(this, oldRoot, e.name, progress);
                        e.localRootPath = localRoot;
                        e.publicTreeUri = PublicStore.treeUri(this).toString();
                        e.publicDirName = dir.getName();
                        e.publicUri = dir.getUri().toString();
                        e.isPublic = true;
                    }
                    else {
                        String launchRel = PackageImporter.relative(oldRoot, new File(e.launchPath));
                        String runnerRel = PackageImporter.relative(oldRoot, e.runner());
                        File dest = PackageImporter.moveToPublic(oldRoot, e.name, progress);
                        e.localRootPath = localRoot;
                        e.rootPath = dest.getAbsolutePath();
                        e.launchPath = new File(dest, launchRel).getAbsolutePath();
                        e.runnerPath = new File(dest, runnerRel).getAbsolutePath();
                        e.path = e.launchPath;
                        e.isPublic = true;
                    }
                    moved++;
                }
                final int total = moved;
                runOnUiThread(() -> {
                    if (pd.isShowing()) pd.dismiss();
                    store.save(apps);
                    renderSettings();
                    Toast.makeText(this, ExeText.t("已移动 " + total + " 个应用到公共目录", "已移動 " + total + " 個應用到公共目錄", "Moved " + total + " app(s) to the public folder"), Toast.LENGTH_LONG).show();
                });
            } catch (Exception ex) {
                final int total = moved;
                runOnUiThread(() -> {
                    if (pd.isShowing()) pd.dismiss();
                    store.save(apps);
                    renderSettings();
                    if (cancel.get() || ex instanceof PackageImporter.CancelledException)
                        Toast.makeText(this, ExeText.cancelled() + " (" + total + ")", Toast.LENGTH_SHORT).show();
                    else showInfo(ExeText.moveFailed(), safeMessage(ex));
                });
            }
        });
    }

    private void restoreAllToLocal() {
        final java.util.List<AppStore.AppEntry> list = new java.util.ArrayList<>();
        for (AppStore.AppEntry e : apps) {
            boolean hasPublic = e.isPublic && ((e.publicTreeUri != null && !e.publicTreeUri.isEmpty())
                    || (e.localRootPath != null && !e.localRootPath.isEmpty()));
            if (hasPublic && (!e.launch().isFile() || !e.runner().isFile())) list.add(e);
        }
        if (list.isEmpty()) { showInfo(ExeText.publicTitle(), ExeText.t("没有需要恢复的应用", "沒有需要恢復的應用", "No app needs restoring")); return; }
        final ProgressDialog pd = progress(ExeText.restoring(), true, true);
        final AtomicBoolean cancel = new AtomicBoolean(false);
        pd.setButton(DialogInterface.BUTTON_NEGATIVE, ExeText.cancel(), (dialog, which) -> { cancel.set(true); dialog.dismiss(); });
        final PackageImporter.Progress progress = stage(pd, cancel);
        IO.execute(() -> {
            int done = 0;
            try {
                for (AppStore.AppEntry e : list) {
                    if (cancel.get()) throw new PackageImporter.CancelledException();
                    if (e.publicTreeUri != null && !e.publicTreeUri.isEmpty()) {
                        PublicStore.restoreToLocal(this, e.publicTreeUri, e.publicDirName, e.root(), progress);
                        e.isPublic = false;
                    }
                    else {
                        File source = e.root();
                        String localPath = e.localRootPath == null ? "" : e.localRootPath.trim();
                        File local = localPath.isEmpty()
                                ? new File(getExternalFilesDir(null), "imports/restored-" + safeName(e.id))
                                : new File(localPath);
                        if (!source.isDirectory()) throw new Exception(ExeText.t(
                                "公共副本不存在，无法恢复", "公共副本不存在，無法恢復", "Public copy is missing"));
                        if (local.getCanonicalPath().equals(source.getCanonicalPath())) throw new Exception(ExeText.t(
                                "本地路径和公共路径相同，已停止恢复",
                                "本機路徑和公共路徑相同，已停止恢復",
                                "Local and public paths are identical; restore stopped"));
                        PackageImporter.copyDir(source, local, progress);
                        PackageImporter.deleteRecursive(source);
                        String launchRel = PackageImporter.relative(source, e.launch());
                        String runnerRel = PackageImporter.relative(source, e.runner());
                        e.rootPath = local.getAbsolutePath();
                        e.launchPath = new File(local, launchRel).getAbsolutePath();
                        e.runnerPath = new File(local, runnerRel).getAbsolutePath();
                        e.path = e.launchPath;
                        e.isPublic = false;
                        e.publicUri = "";
                    }
                    done++;
                }
                final int total = done;
                runOnUiThread(() -> {
                    if (pd.isShowing()) pd.dismiss();
                    store.save(apps);
                    renderSettings();
                    Toast.makeText(this, ExeText.t("已恢复 " + total + " 个应用", "已恢復 " + total + " 個應用", "Restored " + total + " app(s)"), Toast.LENGTH_LONG).show();
                });
            } catch (Exception ex) {
                final int total = done;
                runOnUiThread(() -> {
                    if (pd.isShowing()) pd.dismiss();
                    store.save(apps);
                    renderSettings();
                    if (cancel.get() || ex instanceof PackageImporter.CancelledException)
                        Toast.makeText(this, ExeText.cancelled() + " (" + total + ")", Toast.LENGTH_SHORT).show();
                    else showInfo(ExeText.publicRestoreFail(), safeMessage(ex));
                });
            }
        });
    }

    private void confirmCleanContainerCopies() {
        showDialog(ExeText.cleanContainerCache(), ExeText.t("会删除各容器里为应用复制的副本，不删除原程序；下次启动会重新复制。", "會刪除各容器裡為應用複製的副本，不刪除原程式；下次啟動會重新複製。", "Removes per-app copies inside containers; source files are kept and will be copied again on next launch."),
                ExeText.remove(), ExeText.cancel(), () -> {
                    for (AppStore.AppEntry e : apps) {
                        deleteContainerCopy(e);
                        e.containerPath = "";
                    }
                    store.save(apps);
                    renderSettings();
                    Toast.makeText(this, ExeText.cleanContainerCache(), Toast.LENGTH_SHORT).show();
                });
    }

    private void moveEntrySaf(final AppStore.AppEntry e) {
        final ProgressDialog pd = progress(ExeText.moving(), true, true);
        final AtomicBoolean cancel = new AtomicBoolean(false);
        pd.setButton(DialogInterface.BUTTON_NEGATIVE, ExeText.cancel(), (dialog, which) -> {
            cancel.set(true);
            dialog.dismiss();
        });
        final PackageImporter.Progress progress = stage(pd, cancel);
        final String localRoot = e.root() == null ? "" : e.root().getAbsolutePath();
        IO.execute(() -> {
            try {
                DocumentFile dir = PublicStore.moveToPublic(this, e.root(), e.name, progress);
                final Uri tree = PublicStore.treeUri(this);
                runOnUiThread(() -> {
                    if (pd.isShowing()) pd.dismiss();
                    e.publicTreeUri = tree == null ? "" : tree.toString();
                    e.publicDirName = dir.getName();
                    e.publicUri = dir.getUri().toString();
                    e.isPublic = true;
                    e.localRootPath = localRoot;
                    store.save(apps);
                    showDetail(e);
                });
            } catch (Exception ex) {
                runOnUiThread(() -> {
                    if (pd.isShowing()) pd.dismiss();
                    if (cancel.get() || ex instanceof PackageImporter.CancelledException)
                        Toast.makeText(this, ExeText.cancelled(), Toast.LENGTH_SHORT).show();
                    else showInfo(ExeText.moveFailed(), safeMessage(ex));
                    commitEntry(e);
                });
            }
        });
    }

    private void addEntry(final AppStore.AppEntry e) {
        if (!apps.contains(e)) apps.add(0, e);
        store.save(apps);
        renderHome();
    }

    private void commitEntry(final AppStore.AppEntry e) {
        addEntry(e);
        if ("single".equals(e.mode) && e.needsFiles) {
            showDialog(ExeText.warning(), ExeText.needsFilesWarn(), ExeText.ok(), null, null);
        }
        else showDetail(e);
    }

    private String queryName(Uri uri) {
        try (Cursor c = getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) return c.getString(idx);
            }
        }
        catch (Exception ignoredException12) { Logs.ignore(ignoredException12); }
        String p = uri.getLastPathSegment();
        return p == null ? null : p.substring(p.lastIndexOf('/') + 1);
    }

    private String safeMessage(Exception e) {
        if (e == null) return "";
        String m = e.getMessage();
        return m == null ? e.getClass().getSimpleName() : m;
    }

    private PackageImporter.Progress stage(final ProgressDialog pd) {
        return stage(pd, null);
    }

    private PackageImporter.Progress stage(final ProgressDialog pd, final AtomicBoolean cancel) {
        return new PackageImporter.Progress() {
            @Override public void on(int percent, String message) {
                FloatState.setProgress(percent, message);
                runOnUiThread(() -> {
                    if (pd == null || !pd.isShowing()) return;
                    if (percent >= 0) {
                        pd.setIndeterminate(false);
                        pd.setProgress(Math.max(0, Math.min(100, percent)));
                    }
                    else pd.setIndeterminate(true);
                    if (message != null && !message.isEmpty()) pd.setMessage(message);
                });
            }
            @Override public boolean isCancelled() { return (cancel != null && cancel.get()) || FloatState.importCancel; }
        };
    }

    private void confirmRun(AppStore.AppEntry e) {
        if (e.verdict == PeInspector.NO) {
            showDialog(ExeText.warning(), e.reason + "\n\n"
                    + ExeText.t("继续可能失败或崩溃。", "繼續可能失敗或崩潰。", "It may fail or crash if you continue."),
                    ExeText.runAnyway(), ExeText.cancel(), () -> runApp(e));
        }
        else if (e.needsFiles && "single".equals(e.mode)) {
            showDialog(ExeText.warning(), ExeText.needsFilesWarn(), ExeText.runAnyway(), ExeText.cancel(), () -> runApp(e));
        }
        else runApp(e);
    }

    private void runApp(AppStore.AppEntry e) {
        if (e.publicTreeUri != null && !e.publicTreeUri.isEmpty()
                && (!e.launch().isFile() || !e.runner().isFile())) {
            restorePublicAndRun(e);
            return;
        }
        runAppNow(e);
    }

    private void restorePublicAndRun(final AppStore.AppEntry e) {
        final ProgressDialog pd = progress(ExeText.restoring(), true, true);
        final AtomicBoolean cancel = new AtomicBoolean(false);
        pd.setButton(DialogInterface.BUTTON_NEGATIVE, ExeText.cancel(), (dialog, which) -> { cancel.set(true); dialog.dismiss(); });
        final PackageImporter.Progress progress = stage(pd, cancel);
        IO.execute(() -> {
            try {
                PublicStore.restoreToLocal(this, e.publicTreeUri, e.publicDirName, e.root(), progress);
                runOnUiThread(() -> {
                    if (pd.isShowing()) pd.dismiss();
                    runAppNow(e);
                });
            } catch (Exception ex) {
                runOnUiThread(() -> {
                    if (pd.isShowing()) pd.dismiss();
                    if (cancel.get() || ex instanceof PackageImporter.CancelledException)
                        Toast.makeText(this, ExeText.cancelled(), Toast.LENGTH_SHORT).show();
                    else showInfo(ExeText.warning(), ExeText.publicRestoreFail() + safeMessage(ex));
                });
            }
        });
    }

    private void runAppNow(AppStore.AppEntry e) {
        RootFS root = RootFS.find(this);
        if (!root.isValid()) { showInfo(ExeText.warning(), ExeText.needRoot()); return; }
        try {
            if (root.getVersion() > 0 && root.getVersion() < RootFSInstaller.LATEST_VERSION) {
                showDialog(ExeText.warning(), ExeText.rootUpdateHint(), ExeText.btnInit(), ExeText.cancel(),
                        () -> openEngine(), null);
                return;
            }
        } catch (Exception ignoredException13) { Logs.ignore(ignoredException13); }
        File runner = e.runner();
        if (runner == null || !runner.isFile()) {
            File launch = e.launch();
            if (launch == null || !launch.isFile()) {
                showInfo(ExeText.warning(), ExeText.launchFailed() + "missing launch file");
                return;
            }
        }
        ContainerManager manager = new ContainerManager(this);
        List<Container> cs = manager.getContainers();
        if (cs.isEmpty()) {
            createAndRun(e);
            return;
        }
        Container chosen = null;
        if (e.containerId >= 0) {
            for (Container c : cs) if (c.id == e.containerId) { chosen = c; break; }
            if (chosen == null) e.containerId = -1;
        }
        if (chosen == null && cs.size() == 1) {
            chosen = cs.get(0);
            e.containerId = chosen.id;
            store.save(apps);
        }
        if (chosen != null) launchInContainer(e, chosen);
        else showContainerPicker(e, cs);
    }

    private void showContainerPicker(final AppStore.AppEntry e, final List<Container> cs) {
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(ExeUi.dp(this, 18), ExeUi.dp(this, 18), ExeUi.dp(this, 18), ExeUi.dp(this, 12));
        root.setBackground(ExeUi.box(0xFF151A21, ExeUi.AMBER, ExeUi.dp(this, 18)));
        root.addView(ExeUi.label(this, "CONTAINER / PER APP"));
        TextView title = ExeUi.text(this, ExeText.selectContainerTitle(), 21, ExeUi.TEXT, ExeUi.display());
        title.setPadding(0, ExeUi.dp(this, 8), 0, 0);
        root.addView(title);
        TextView hint = ExeUi.body(this, ExeText.selectContainerHint());
        hint.setTextSize(12);
        hint.setPadding(0, ExeUi.dp(this, 7), 0, ExeUi.dp(this, 10));
        root.addView(hint);
        ScrollView sv = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        for (final Container c : cs) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(ExeUi.dp(this, 12), ExeUi.dp(this, 10), ExeUi.dp(this, 12), ExeUi.dp(this, 10));
            row.setBackground(ExeUi.box(0xFF1B222C, ExeUi.LINE, ExeUi.dp(this, 10)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = ExeUi.dp(this, 8);
            row.setLayoutParams(lp);
            row.addView(ExeUi.text(this, c.getName(), 15, ExeUi.AMBER, ExeUi.display()));
            row.addView(ExeUi.text(this, "ID " + c.id + "  ·  " + c.getScreenSize(), 10, ExeUi.DIM, ExeUi.mono()));
            row.setClickable(true);
            row.setOnClickListener(v -> {
                d.dismiss();
                e.containerId = c.id;
                store.save(apps);
                launchInContainer(e, c);
            });
            list.addView(row);
        }
        sv.addView(list);
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        TextView cancel = ExeUi.button(this, ExeText.cancel(), false);
        cancel.setOnClickListener(v -> d.dismiss());
        root.addView(cancel);
        d.setContentView(root);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout((int)(getResources().getDisplayMetrics().widthPixels * 0.92f),
                    (int)(getResources().getDisplayMetrics().heightPixels * 0.62f));
        }
        d.show();
    }

    private void createAndRun(AppStore.AppEntry e) {
        ProgressDialog pd = progress(ExeText.creating(), false);
        try {
            JSONObject data = new JSONObject();
            data.put("name", "EXE兼容");
            data.put("screenSize", "1280x720");
            new ContainerManager(this).createContainerAsync(data, container -> {
                if (pd.isShowing()) pd.dismiss();
                if (container == null) showInfo(ExeText.warning(), ExeText.launchFailed() + "container");
                else {
                    e.containerId = container.id;
                    store.save(apps);
                    launchInContainer(e, container);
                }
            });
        }
        catch (Exception ex) {
            if (pd.isShowing()) pd.dismiss();
            showInfo(ExeText.warning(), ex.getMessage());
        }
    }

    private void launchInContainer(AppStore.AppEntry e, Container c) {
        final File srcRoot = e.root();
        final File srcRunner = e.runner() != null ? e.runner() : e.launch();
        final Container container = c;
        if ("container".equals(e.mode) && srcRunner != null
                && srcRunner.getAbsolutePath().startsWith(container.getRootDir().getAbsolutePath())) {
            e.containerId = container.id;
            e.lastRun = System.currentTimeMillis();
            store.save(apps);
            startRunner(e, container, srcRunner);
            return;
        }
        final File baseDir = new File(container.getRootDir(), ".wine/drive_c/Program Files/EXECompat");
        final File dst = new File(baseDir, safeName(e.name) + "_" + e.id);
        String rel = srcRoot.isDirectory() ? PackageImporter.relative(srcRoot, srcRunner) : srcRunner.getName();
        final File runnerInContainer = new File(dst, rel);
        boolean cached = dst.isDirectory() && runnerInContainer.isFile()
                && e.containerPath != null && e.containerPath.equals(dst.getAbsolutePath())
                && hashMarkerMatches(dst, e.hash);
        if (!cached) {
            final ProgressDialog pd = progress(ExeText.copying(), true, true);
            final AtomicBoolean cancel = new AtomicBoolean(false);
            pd.setButton(DialogInterface.BUTTON_NEGATIVE, ExeText.cancel(), (dialog, which) -> {
                cancel.set(true);
                dialog.dismiss();
            });
            final PackageImporter.Progress progress = stage(pd, cancel);
            IO.execute(() -> {
                try {
                    if (!baseDir.isDirectory()) baseDir.mkdirs();
                    if (dst.exists()) PackageImporter.deleteRecursive(dst);
                    dst.mkdirs();
                    if (srcRoot.isDirectory()) {
                        PackageImporter.copyToContainer(srcRoot, dst, progress);
                    }
                    else {
                        File target = new File(dst, srcRunner.getName());
                        copyFile(srcRunner, target, cancel);
                        File launch = e.launch();
                        if (launch != null && launch.isFile() && !launch.getAbsolutePath().equals(srcRunner.getAbsolutePath())) {
                            copyFile(launch, new File(dst, launch.getName()), cancel);
                        }
                    }
                    writeHashMarker(dst, e.hash);
                    e.containerPath = dst.getAbsolutePath();
                    e.containerId = container.id;
                    e.lastRun = System.currentTimeMillis();
                    store.save(apps);
                    runOnUiThread(() -> {
                        if (pd.isShowing()) pd.dismiss();
                        startRunner(e, container, runnerInContainer);
                    });
                }
                catch (Exception ex) {
                    runOnUiThread(() -> {
                        if (pd.isShowing()) pd.dismiss();
                        if (cancel.get() || ex instanceof PackageImporter.CancelledException) {
                            Toast.makeText(this, ExeText.cancelled(), Toast.LENGTH_SHORT).show();
                        }
                        else showInfo(ExeText.warning(), ExeText.launchFailed() + safeMessage(ex));
                    });
                }
            });
        }
        else {
            e.lastRun = System.currentTimeMillis();
            store.save(apps);
            startRunner(e, container, runnerInContainer);
        }
    }

    private void startRunner(AppStore.AppEntry e, Container container, File runnerInContainer) {
        if (!runnerInContainer.isFile()) {
            showInfo(ExeText.warning(), ExeText.launchFailed() + "runner missing");
            return;
        }
        File shortcut = null;
        try { shortcut = writeAppShortcut(e, container, runnerInContainer); }
        catch (Exception ex) { showInfo(ExeText.warning(), ExeText.shortcutCreateFailed() + safeMessage(ex)); }
        if ("MSI".equals(e.kind)) {
            prefs.edit().putInt("msi_scan_container", container.id)
                    .putLong("msi_scan_at", System.currentTimeMillis()).apply();
        }
        File dllTarget = runnerInContainer;
        if (prefs.getBoolean("autofill_dll", true) && ("EXE".equals(e.kind) || "SCR".equals(e.kind) || "CPL".equals(e.kind)) && dllTarget.isFile()) {
            DllFiller.Result fr = DllFiller.fill(dllTarget, container.getRootDir());
            if (fr.copied > 0 || fr.missing > 0) {
                Toast.makeText(this, fr.detail, Toast.LENGTH_LONG).show();
            }
        }
        // 0040：能读出入口本体就直接起 exe，不再经过 .bat，避免多余的 cmd 控制台窗口。
        // 读不出来（bat 里只有 call/相对路径特殊情况）就把旧 bat 就地升级成不 pause 的版本。
        String execArgs = "";
        if (runnerInContainer.getName().endsWith(".execompat_run.bat")) {
            String[] parsed = PackageImporter.parseRunnerTarget(runnerInContainer);
            File direct = null;
            if (parsed != null && parsed[0] != null) {
                direct = new File(parsed[0]);
                if (!direct.isAbsolute()) direct = new File(runnerInContainer.getParentFile(), parsed[0]);
                if (!direct.isFile()) direct = null;
            }
            if (direct != null) {
                execArgs = parsed[1] == null ? "" : parsed[1];
                runnerInContainer = direct;
            }
            else {
                PackageImporter.upgradeRunner(runnerInContainer);
            }
        }
        FloatState.beginGame(e.name, container.id, runnerInContainer.getAbsolutePath());
        prefs.edit().putLong("last_game_container", container.id)
                .putString("last_game_exec", runnerInContainer.getAbsolutePath()).apply();
        if (!FloatingService.start(this)) {
            Toast.makeText(this, ExeText.t("悬浮球未能启动，请检查悬浮窗权限。",
                    "懸浮球未能啟動，請檢查懸浮窗權限。",
                    "The floating orb could not start; check overlay permission."), Toast.LENGTH_LONG).show();
        }
        Intent i = new Intent(this, XServerDisplayActivity.class);
        i.putExtra("container_id", container.id);
        i.putExtra("exec_path", runnerInContainer.getAbsolutePath());
        if (!execArgs.isEmpty()) i.putExtra("exec_args", execArgs);
        if (shortcut != null) i.putExtra("shortcut_path", shortcut.getAbsolutePath());
        startActivity(i);
    }

    private File writeAppShortcut(AppStore.AppEntry e, Container container, File runnerInContainer) throws Exception {
        String dos = WineUtils.unixToDOSPath(runnerInContainer.getAbsolutePath(), container);
        if (dos == null || dos.isEmpty()) dos = runnerInContainer.getAbsolutePath().replace("/", "\\");
        dos = dos.replace('\\', '/');
        File file = new File(runnerInContainer.getParentFile(), "execompat-" + e.id + ".desktop");
        StringBuilder sb = new StringBuilder();
        sb.append("[Desktop Entry]\n");
        sb.append("Name=").append(nullToEmpty(e.name).replace("\n", " ")).append("\n");
        sb.append("Exec=wine ").append(StringUtils.escapeDOSPath(dos)).append("\n");
        sb.append("Type=Application\n");
        sb.append("\n[Extra Data]\n");
        if (e.args != null && !e.args.trim().isEmpty())
            sb.append("execArgs=").append(e.args.trim().replace("\n", " ")).append("\n");
        if (e.screenSize != null && !e.screenSize.trim().isEmpty())
            sb.append("screenSize=").append(e.screenSize.trim()).append("\n");
        if (e.dxWrapper != null && !e.dxWrapper.trim().isEmpty())
            sb.append("dxwrapper=").append(e.dxWrapper.trim()).append("\n");
        if (e.box64Preset != null && !e.box64Preset.trim().isEmpty())
            sb.append("box64Preset=").append(e.box64Preset.trim()).append("\n");
        if (e.env != null && !e.env.trim().isEmpty())
            sb.append("envVars=").append(e.env.trim().replace("\r", " ").replace("\n", " ")).append("\n");
        try (FileOutputStream out = new FileOutputStream(file)) {
            out.write(sb.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
        return file;
    }

    private String nullToEmpty(String s) { return s == null ? "" : s; }

    private void copyFile(File src, File dst, AtomicBoolean cancel) throws Exception {
        try (FileInputStream in = new FileInputStream(src); FileOutputStream out = new FileOutputStream(dst)) {
            byte[] buf = new byte[128 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) {
                if (cancel != null && cancel.get()) throw new PackageImporter.CancelledException();
                out.write(buf, 0, n);
            }
        }
    }

    private boolean hashMarkerMatches(File dst, String hash) {
        if (hash == null || hash.isEmpty()) return true;
        try {
            File marker = new File(dst, ".execompat_hash");
            if (!marker.isFile()) return false;
            String s = new String(java.nio.file.Files.readAllBytes(marker.toPath()), java.nio.charset.StandardCharsets.UTF_8).trim();
            return hash.equals(s);
        } catch (Exception e) { return false; }
    }

    private void writeHashMarker(File dst, String hash) {
        if (hash == null || hash.isEmpty()) return;
        try {
            File marker = new File(dst, ".execompat_hash");
            try (FileOutputStream out = new FileOutputStream(marker)) {
                out.write(hash.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            }
        } catch (Exception ignoredException14) { Logs.ignore(ignoredException14); }
    }

    private String safeName(String s) {
        if (s == null || s.isEmpty()) return "app";
        String n = s.replaceAll("[\\\\/:*?\"<>|]", "_").trim();
        return n.isEmpty() ? "app" : (n.length() > 40 ? n.substring(0, 40) : n);
    }

    private List<AppStore.AppEntry> selectedEntries() {
        ArrayList<AppStore.AppEntry> out = new ArrayList<>();
        for (AppStore.AppEntry e : apps) if (e.id != null && selectedIds.contains(e.id)) out.add(e);
        return out;
    }

    private void batchDelete() {
        final List<AppStore.AppEntry> target = selectedEntries();
        if (target.isEmpty()) return;
        showDialog(ExeText.deleteTitle(),
                ExeText.t("将删除选中的 " + target.size() + " 个记录，并清理本地/公共/容器副本。容器内登记程序不会删除原文件。",
                        "將刪除選中的 " + target.size() + " 個記錄，並清理本機/公共/容器副本。容器內登記程式不會刪除原檔案。",
                        "Delete " + target.size() + " selected records and their local/public/container copies. Container-registered programs keep their source files."),
                ExeText.remove(), ExeText.cancel(), () -> {
                    for (AppStore.AppEntry e : target) deleteAppFiles(e);
                    apps.removeAll(target);
                    selectedIds.clear();
                    selectionMode = false;
                    store.save(apps);
                    renderHome();
                    Toast.makeText(this, ExeText.t("已删除 " + target.size() + " 个", "已刪除 " + target.size() + " 個", "Deleted " + target.size()), Toast.LENGTH_SHORT).show();
                });
    }

    private void batchChangeContainer() {
        final List<AppStore.AppEntry> target = selectedEntries();
        if (target.isEmpty()) return;
        List<Container> cs;
        try { cs = new ContainerManager(this).getContainers(); }
        catch (Exception ex) { showInfo(ExeText.warning(), safeMessage(ex)); return; }
        if (cs.isEmpty()) { showInfo(ExeText.warning(), ExeText.engineNoContainer()); return; }
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(ExeUi.dp(this, 18), ExeUi.dp(this, 18), ExeUi.dp(this, 18), ExeUi.dp(this, 12));
        root.setBackground(ExeUi.box(0xFF151A21, ExeUi.AMBER, ExeUi.dp(this, 18)));
        root.addView(ExeUi.label(this, "BATCH / CONTAINER"));
        TextView title = ExeUi.text(this, ExeText.t("改容器  ·  " + target.size() + " 个", "改容器  ·  " + target.size() + " 個", "Change container  ·  " + target.size()), 21, ExeUi.TEXT, ExeUi.display());
        title.setPadding(0, ExeUi.dp(this, 8), 0, ExeUi.dp(this, 8));
        root.addView(title);
        TextView hint = ExeUi.body(this, ExeText.t("只改普通应用；容器内登记程序会跳过。下次启动会复制到新容器。",
                "只改一般應用；容器內登記程式會跳過。下次啟動會複製到新容器。",
                "Only regular apps are changed; container-registered apps are skipped. Files copy to the new container on next launch."));
        hint.setTextSize(11);
        hint.setTextColor(ExeUi.DIM);
        hint.setPadding(0, 0, 0, ExeUi.dp(this, 10));
        root.addView(hint);
        for (final Container c : cs) {
            TextView row = ExeUi.text(this, c.getName() + "  ·  ID " + c.id, 14, ExeUi.AMBER, ExeUi.display());
            row.setPadding(ExeUi.dp(this, 12), ExeUi.dp(this, 12), ExeUi.dp(this, 12), ExeUi.dp(this, 12));
            row.setBackground(ExeUi.box(0xFF1B222C, ExeUi.LINE, ExeUi.dp(this, 10)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = ExeUi.dp(this, 8);
            row.setLayoutParams(lp);
            row.setOnClickListener(v -> {
                d.dismiss();
                int changed = 0, skipped = 0;
                for (AppStore.AppEntry e : target) {
                    if ("container".equals(e.mode)) { skipped++; continue; }
                    if (e.containerId == c.id) continue;
                    deleteContainerCopy(e);
                    e.containerId = c.id;
                    e.containerPath = "";
                    changed++;
                }
                store.save(apps);
                selectedIds.clear();
                selectionMode = false;
                renderHome();
                Toast.makeText(this, ExeText.t("已改 " + changed + " 个，跳过 " + skipped + " 个",
                        "已改 " + changed + " 個，跳過 " + skipped + " 個",
                        "Changed " + changed + ", skipped " + skipped), Toast.LENGTH_SHORT).show();
            });
            root.addView(row);
        }
        TextView cancel = ExeUi.button(this, ExeText.cancel(), false);
        cancel.setOnClickListener(v -> d.dismiss());
        root.addView(cancel);
        d.setContentView(root);
        d.show();
    }

    private void batchRename() {
        final List<AppStore.AppEntry> target = selectedEntries();
        if (target.isEmpty()) return;
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(ExeUi.dp(this, 18), ExeUi.dp(this, 18), ExeUi.dp(this, 18), ExeUi.dp(this, 14));
        root.setBackground(ExeUi.box(0xFF151A21, ExeUi.AMBER, ExeUi.dp(this, 16)));
        root.addView(ExeUi.label(this, "BATCH / RENAME"));
        TextView title = ExeUi.text(this, ExeText.t("批量重命名  ·  " + target.size() + " 个", "批次重新命名  ·  " + target.size() + " 個", "Batch rename  ·  " + target.size()), 21, ExeUi.TEXT, ExeUi.display());
        title.setPadding(0, ExeUi.dp(this, 8), 0, 0);
        root.addView(title);
        TextView hint = ExeUi.body(this, ExeText.t("用 {name} 代表原名，{n} 代表序号（从 1 开始）。例如 {name}-{n}。",
                "用 {name} 代表原名，{n} 代表序號（從 1 開始）。例如 {name}-{n}。",
                "Use {name} for the old name and {n} for a 1-based index, e.g. {name}-{n}."));
        hint.setTextSize(11);
        hint.setTextColor(ExeUi.DIM);
        hint.setPadding(0, ExeUi.dp(this, 6), 0, 0);
        root.addView(hint);
        final EditText input = edit("{name}-{n}", "{name}-{n}", false);
        root.addView(input);
        LinearLayout buttons = ExeUi.row(this);
        buttons.setPadding(0, ExeUi.dp(this, 12), 0, 0);
        TextView cancel = ExeUi.button(this, ExeText.cancel(), false);
        cancel.setOnClickListener(v -> d.dismiss());
        buttons.addView(cancel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        buttons.addView(ExeUi.spacer(this, 8));
        TextView save = ExeUi.button(this, ExeText.t("应用", "套用", "Apply"), true);
        save.setOnClickListener(v -> {
            String pattern = input.getText() == null ? "" : input.getText().toString().trim();
            if (pattern.isEmpty()) return;
            int n = 0;
            for (AppStore.AppEntry e : target) {
                n++;
                String old = e.name == null ? "" : e.name;
                String name = pattern.replace("{name}", old).replace("{n}", String.valueOf(n)).trim();
                if (!name.isEmpty()) e.name = name;
            }
            store.save(apps);
            selectedIds.clear();
            selectionMode = false;
            d.dismiss();
            renderHome();
            Toast.makeText(this, ExeText.saved(), Toast.LENGTH_SHORT).show();
        });
        buttons.addView(save, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(buttons);
        d.setContentView(root);
        Window w = d.getWindow();
        if (w != null) w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        d.show();
    }

    private void confirmDelete(final AppStore.AppEntry e) {
        showDialog(ExeText.deleteTitle(), ExeText.deleteHint(), ExeText.remove(), ExeText.cancel(), () -> {
            deleteAppFiles(e);
            apps.remove(e);
            store.save(apps);
            renderHome();
        });
    }

    private void deleteAppFiles(AppStore.AppEntry e) {
        if (!"container".equals(e.mode)) {
            try { PackageImporter.deleteRecursive(e.root()); } catch (Exception ignoredException15) { Logs.ignore(ignoredException15); }
        }
        if (!"container".equals(e.mode)) try {
            if (e.publicTreeUri != null && !e.publicTreeUri.isEmpty())
                PublicStore.delete(this, e.publicTreeUri, e.publicDirName);
        } catch (Exception ignoredException16) { Logs.ignore(ignoredException16); }
        deleteContainerCopy(e);
    }

    private void deleteContainerCopy(AppStore.AppEntry e) {
        if (e == null || "container".equals(e.mode)) return;
        try {
            if (e.containerPath != null && !e.containerPath.isEmpty())
                PackageImporter.deleteRecursive(new File(e.containerPath));
        } catch (Exception ignoredException17) { Logs.ignore(ignoredException17); }
        try {
            List<Container> cs = new ContainerManager(this).getContainers();
            for (Container c : cs) {
                File base = new File(c.getRootDir(), ".wine/drive_c/Program Files/EXECompat");
                File guessed = new File(base, safeName(e.name) + "_" + e.id);
                if (guessed.exists()) PackageImporter.deleteRecursive(guessed);
            }
        } catch (Exception ignoredException18) { Logs.ignore(ignoredException18); }
    }

    private void confirmCleanInvalid() {
        final List<AppStore.AppEntry> dead = new ArrayList<>();
        for (AppStore.AppEntry e : apps) {
            if ("container".equals(e.mode)) continue;
            if ((e.publicUri == null || e.publicUri.isEmpty())
                    && (!e.launch().isFile() || !e.runner().isFile())) dead.add(e);
        }
        if (dead.isEmpty()) { showInfo(ExeText.t("没有失效记录", "沒有失效記錄", "No missing records"), ExeText.t("所有应用文件都还在。", "所有應用檔案都還在。", "All app files are still present.")); return; }
        showDialog(ExeText.t("清理失效记录", "清理失效記錄", "Remove missing records"),
                ExeText.t("将移除 " + dead.size() + " 条文件已缺失的记录；不会删除磁盘上任何残留文件。",
                        "將移除 " + dead.size() + " 條檔案已遺失的記錄；不會刪除磁碟上任何殘留檔案。",
                        "Removes " + dead.size() + " records whose files are missing; no leftover files on disk are deleted."),
                ExeText.remove(), ExeText.cancel(), () -> {
                    apps.removeAll(dead);
                    selectedIds.clear();
                    selectionMode = false;
                    store.save(apps);
                    renderHome();
                    Toast.makeText(this, ExeText.t("已清理 " + dead.size() + " 条", "已清理 " + dead.size() + " 條", "Removed " + dead.size()), Toast.LENGTH_SHORT).show();
                });
    }

    private void confirmClear() {
        showDialog(ExeText.resetApps(), ExeText.resetAppsHint(), ExeText.remove(), ExeText.cancel(), () -> {
            for (AppStore.AppEntry e : new ArrayList<>(apps)) deleteAppFiles(e);
            store.clearRecords();
            apps.clear();
            renderHome();
        });
    }

    private void showAppSettings(final AppStore.AppEntry e) {
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(ExeUi.dp(this, 18), ExeUi.dp(this, 18), ExeUi.dp(this, 18), ExeUi.dp(this, 14));
        root.setBackground(ExeUi.box(0xFF151A21, ExeUi.AMBER, ExeUi.dp(this, 16)));
        root.addView(ExeUi.label(this, "APP PROFILE / PER APP"));
        TextView title = ExeUi.text(this, ExeText.appSettingsTitle(), 21, ExeUi.TEXT, ExeUi.display());
        title.setPadding(0, ExeUi.dp(this, 8), 0, 0);
        root.addView(title);
        TextView hint = ExeUi.body(this, ExeText.appSettingsHint());
        hint.setTextSize(11);
        hint.setPadding(0, ExeUi.dp(this, 6), 0, ExeUi.dp(this, 10));
        root.addView(hint);

        EditText name = edit(ExeText.nameHint(), e.name, false);
        EditText args = edit(ExeText.argsHint(), e.args == null ? "" : e.args, false);
        EditText cwd = edit(ExeText.cwdHint(), e.cwd == null ? "" : e.cwd, false);
        EditText env = edit(ExeText.envHint(), e.env == null ? "" : e.env, true);
        EditText screen = edit(ExeText.screenSizeHint(), e.screenSize == null ? "" : e.screenSize, false);
        EditText dx = edit(ExeText.dxWrapperHint(), e.dxWrapper == null ? "" : e.dxWrapper, false);
        EditText box = edit(ExeText.box64Hint(), e.box64Preset == null ? "" : e.box64Preset, false);
        root.addView(name);
        root.addView(args);
        root.addView(cwd);
        root.addView(env);
        root.addView(screen);
        root.addView(dx);
        root.addView(box);

        TextView container = ExeUi.body(this,
                ExeText.containerLabel() + (e.containerId >= 0 ? ("ID " + e.containerId) : ExeText.autoContainer()));
        container.setTextSize(11);
        container.setTextColor(ExeUi.DIM);
        container.setPadding(0, ExeUi.dp(this, 4), 0, 0);
        root.addView(container);

        LinearLayout buttons = ExeUi.row(this);
        buttons.setPadding(0, ExeUi.dp(this, 12), 0, 0);
        TextView cancel = ExeUi.button(this, ExeText.cancel(), false);
        cancel.setOnClickListener(v -> d.dismiss());
        buttons.addView(cancel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        buttons.addView(ExeUi.spacer(this, 10));
        TextView save = ExeUi.button(this, ExeText.save(), true);
        save.setOnClickListener(v -> {
            String n = name.getText() == null ? "" : name.getText().toString().trim();
            if (!n.isEmpty()) e.name = n;
            e.args = args.getText() == null ? "" : args.getText().toString().trim();
            e.cwd = cwd.getText() == null ? "" : cwd.getText().toString().trim();
            e.env = env.getText() == null ? "" : env.getText().toString();
            e.screenSize = screen.getText() == null ? "" : screen.getText().toString().trim();
            if (!e.screenSize.isEmpty() && !e.screenSize.matches("\\d+x\\d+")) {
                showInfo(ExeText.warning(), ExeText.screenSizeInvalid());
                return;
            }
            e.dxWrapper = dx.getText() == null ? "" : dx.getText().toString().trim();
            e.box64Preset = box.getText() == null ? "" : box.getText().toString().trim();
            try {
                File runner;
                if (!e.root().isDirectory() && (!e.args.isEmpty() || !e.cwd.isEmpty() || !e.env.trim().isEmpty())) {
                    showInfo(ExeText.warning(), ExeText.t("公共副本不在本地，先恢复为本地副本再修改参数/目录/环境变量。",
                            "公共副本不在本機，先恢復為本機副本再修改參數/目錄/環境變數。",
                            "The public copy is not local; restore it locally before editing args, working directory or env vars."));
                    return;
                }
                if (!e.root().isDirectory()) runner = e.launch();
                else runner = PackageImporter.prepareRunner(e.root(), e.launch(), e.kind, e.args, e.cwd, e.env);
                File oldContainer = e.containerPath == null ? null : new File(e.containerPath);
                if (oldContainer != null) PackageImporter.deleteRecursive(oldContainer);
                e.containerPath = "";
                e.runnerPath = runner.getAbsolutePath();
                store.save(apps);
                d.dismiss();
                renderHome();
                Toast.makeText(this, ExeText.saved(), Toast.LENGTH_SHORT).show();
            } catch (Exception ex) {
                showInfo(ExeText.warning(), safeMessage(ex));
            }
        });
        buttons.addView(save, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(buttons);

        d.setContentView(root);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout((int)(getResources().getDisplayMetrics().widthPixels * 0.94f),
                    (int)(getResources().getDisplayMetrics().heightPixels * 0.92f));
        }
        d.show();
    }

    private EditText edit(String hint, String value, boolean multi) {
        EditText input = new EditText(this);
        input.setText(value == null ? "" : value);
        input.setHint(hint);
        input.setTextColor(ExeUi.TEXT);
        input.setHintTextColor(ExeUi.DIM);
        input.setTextSize(13);
        input.setSingleLine(!multi);
        if (multi) input.setMinLines(2);
        input.setPadding(ExeUi.dp(this, 12), ExeUi.dp(this, 9), ExeUi.dp(this, 12), ExeUi.dp(this, 9));
        input.setBackground(ExeUi.box(0xFF1B222C, ExeUi.LINE, ExeUi.dp(this, 9)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = ExeUi.dp(this, 8);
        input.setLayoutParams(lp);
        return input;
    }

    private void showDetail(AppStore.AppEntry e) {
        String msg = ExeText.modeLabel() + ExeText.modeName(e.mode) + "\n"
                + ExeText.launchFileLabel() + e.launchName + "\n"
                + ExeText.runnerLabel() + e.runner().getName() + "\n"
                + ExeText.t("架构：", "架構：", "Architecture: ") + e.arch + "\n"
                + ExeText.t("判定：", "判定：", "Verdict: ") + ExeText.verdict(e.verdict) + "\n"
                + ExeText.fileSize() + ": " + size(e.size) + "\n"
                + (e.fileVersion == null || e.fileVersion.isEmpty() ? "" : ExeText.t("版本：", "版本：", "Version: ") + e.fileVersion + "\n")
                + (e.company == null || e.company.isEmpty() ? "" : ExeText.t("发布者：", "發佈者：", "Publisher: ") + e.company + "\n")
                + ExeText.t("Authenticode：", "Authenticode：", "Authenticode: ") + (e.authDetail == null || e.authDetail.isEmpty()
                        ? (e.signed ? ExeText.t("有证书表", "有憑證表", "certificate table present") : ExeText.t("无签名", "無簽名", "unsigned"))
                        : e.authDetail) + "\n"
                + (e.targetPath == null || e.targetPath.isEmpty() ? "" : ExeText.t("快捷方式目标：", "捷徑目標：", "Shortcut target: ") + e.targetPath + "\n")
                + ExeText.locationLabel() + (e.isPublic ? ExeText.publicLocation() : ExeText.localLocation()) + "\n"
                + ExeText.depLabel() + (e.needsFiles ? ExeText.needsFiles() : ExeText.standalone()) + "\n"
                + (e.depNote == null || e.depNote.isEmpty() ? "" : "  " + e.depNote + "\n")
                + ExeText.t("路径：", "路徑：", "Path: ") + e.rootPath + "\n\n"
                + e.reason;
        showDialog(ExeText.detail(), msg, ExeText.openFolder(), ExeText.cancel(), () -> openFolder(e));
    }

    private void openFolder(AppStore.AppEntry e) {
        if (e.publicUri != null && !e.publicUri.isEmpty()) {
            try {
                Intent i = new Intent(Intent.ACTION_VIEW);
                i.setDataAndType(Uri.parse(e.publicUri), "resource/folder");
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(i);
                return;
            } catch (Exception ignoredException19) { Logs.ignore(ignoredException19); }
        }
        try {
            File root = e.root();
            File dir = root != null && root.isDirectory() ? root : (root == null ? null : root.getParentFile());
            if (dir == null || !dir.exists()) {
                showInfo(ExeText.openFolder(), ExeText.noFolderApp());
                return;
            }
            Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".FileProvider", dir);
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(uri, "resource/folder");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Exception ex) {
            try {
                File root = e.root();
                File dir = root != null && root.isDirectory() ? root : (root == null ? null : root.getParentFile());
                if (dir != null) {
                    Intent i = new Intent(Intent.ACTION_VIEW);
                    i.setDataAndType(FileProvider.getUriForFile(this, getPackageName() + ".FileProvider", dir), "*/*");
                    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(i);
                    return;
                }
            } catch (Exception ignoredException20) { Logs.ignore(ignoredException20); }
            try {
                String path = e.rootPath == null ? "" : e.rootPath;
                android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                if (cm != null && !path.isEmpty()) {
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("path", path));
                    Toast.makeText(this, ExeText.t("文件管理器未打开，路径已复制到剪贴板",
                            "檔案管理器未開啟，路徑已複製到剪貼簿",
                            "No file manager opened; the path was copied to the clipboard"), Toast.LENGTH_LONG).show();
                    return;
                }
            } catch (Exception ignoredException21) { Logs.ignore(ignoredException21); }
            Toast.makeText(this, ExeText.noFolderApp(), Toast.LENGTH_LONG).show();
        }
    }

    private ProgressDialog progress(String s) {
        return progress(s, false, false);
    }

    private ProgressDialog progress(String s, boolean determinate) {
        return progress(s, determinate, false);
    }

    private ProgressDialog progress(String s, boolean determinate, boolean cancelable) {
        ProgressDialog d = new ProgressDialog(this);
        d.setMessage(s);
        d.setCancelable(cancelable);
        d.setIndeterminate(!determinate);
        if (determinate) {
            d.setProgressStyle(ProgressDialog.STYLE_HORIZONTAL);
            d.setMax(100);
            d.setProgress(0);
        }
        d.show();
        return d;
    }

    private void showInfo(String title, String message) {
        showDialog(title, message, ExeText.ok(), null, null);
    }

    private void showChoiceDialog(String title, String message, String positive, String negative,
                                  Runnable action, Runnable negativeAction) {
        showDialog(title, message, positive, negative, action, negativeAction);
    }

    private void showDialog(String title, String message, String positive, String negative, Runnable action) {
        showDialog(title, message, positive, negative, action, null);
    }

    private void showDialog(String title, String message, String positive, String negative,
                            final Runnable action, final Runnable negativeAction) {
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(ExeUi.dp(this, 20), ExeUi.dp(this, 20), ExeUi.dp(this, 20), ExeUi.dp(this, 18));
        root.setBackground(ExeUi.box(0xFF151A21, ExeUi.AMBER, ExeUi.dp(this, 18)));
        TextView titleV = ExeUi.text(this, title, 21, ExeUi.TEXT, ExeUi.display());
        root.addView(titleV);
        TextView msg = ExeUi.body(this, message);
        msg.setTextColor(ExeUi.TEXT);
        msg.setPadding(0, ExeUi.dp(this, 12), 0, ExeUi.dp(this, 18));
        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        sv.addView(msg);
        root.addView(sv);
        LinearLayout buttons = ExeUi.row(this);
        if (negative != null) {
            TextView no = ExeUi.button(this, negative, false);
            no.setOnClickListener(v -> {
                d.dismiss();
                if (negativeAction != null) negativeAction.run();
            });
            buttons.addView(no, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            buttons.addView(ExeUi.spacer(this, 10));
        }
        TextView yes = ExeUi.button(this, positive, true);
        yes.setOnClickListener(v -> {
            d.dismiss();
            if (action != null) action.run();
        });
        buttons.addView(yes, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(buttons);
        d.setContentView(root);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout((int)(getResources().getDisplayMetrics().widthPixels * 0.9f), ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        d.show();
    }

    private String size(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format("%.1f KB", bytes / 1024f);
        if (bytes < 1024L * 1024 * 1024) return String.format("%.1f MB", bytes / 1048576f);
        return String.format("%.2f GB", bytes / 1073741824f);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_NOTIFICATION && prefs.getBoolean("background", false)) startBackground(false);
        if (requestCode == REQ_STORAGE) {
            final AppStore.AppEntry e = pendingEntry;
            pendingEntry = null;
            if (e == null) return;
            boolean granted = grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED;
            if (granted) moveEntry(e);
            else {
                commitEntry(e);
                Toast.makeText(this, ExeText.storageDenied(), Toast.LENGTH_LONG).show();
            }
        }
    }
}
