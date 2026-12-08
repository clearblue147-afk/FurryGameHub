package com.winlator.execompat;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;
import android.os.SystemClock;

import androidx.annotation.Nullable;

import com.winlator.R;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** 真正的导入前台服务：单文件/压缩包/文件夹/批量队列都在 Service 线程跑。 */
public class ImportJobService extends Service {
    public static final String ACTION_START = "com.winlator.execompat.IMPORT_START";
    public static final String ACTION_START_BATCH = "com.winlator.execompat.IMPORT_START_BATCH";
    public static final String ACTION_CANCEL = "com.winlator.execompat.IMPORT_CANCEL";
    public static final String ACTION_RESULT = "com.winlator.execompat.IMPORT_RESULT";
    private static final String CHANNEL = "execompat_import";
    private static volatile boolean cancel;
    private static final int NOTIFY_ID = 102;
    private Thread worker;
    private volatile boolean running;
    private PowerManager.WakeLock wakeLock;
    private PendingImportStore pending;
    private volatile String currentUri;

    public static void start(Context c, String mode, Uri uri, String name) {
        Intent i = new Intent(c, ImportJobService.class);
        i.setAction(ACTION_START);
        i.putExtra("mode", mode);
        i.putExtra("uri", uri.toString());
        i.putExtra("name", name);
        if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i);
    }

    public static void startBatch(Context c, List<Uri> uris, List<String> modes, List<String> names) {
        Intent i = new Intent(c, ImportJobService.class);
        i.setAction(ACTION_START_BATCH);
        ArrayList<String> u = new ArrayList<>();
        ArrayList<String> m = new ArrayList<>();
        ArrayList<String> n = new ArrayList<>();
        for (int k = 0; k < uris.size(); k++) {
            u.add(uris.get(k) == null ? "" : uris.get(k).toString());
            m.add(k < modes.size() ? modes.get(k) : "single");
            n.add(k < names.size() ? names.get(k) : "");
        }
        i.putStringArrayListExtra("uris", u);
        i.putStringArrayListExtra("modes", m);
        i.putStringArrayListExtra("names", n);
        if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        pending = new PendingImportStore(this);
        createChannel();
        startForeground(NOTIFY_ID, buildNotification(0, getString(R.string.execompat_bg_text), false));
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_CANCEL.equals(intent.getAction())) {
            cancel = true;
            FloatState.importCancel = true;
            return START_REDELIVER_INTENT;
        }
        if (intent == null) return START_REDELIVER_INTENT;

        if (ACTION_START_BATCH.equals(intent.getAction())) {
            if (running) return START_REDELIVER_INTENT;
            new File(getFilesDir(), "execompat_import_result.json").delete();
            new File(getFilesDir(), "execompat_import_results.json").delete();
            ArrayList<String> uris = intent.getStringArrayListExtra("uris");
            ArrayList<String> modes = intent.getStringArrayListExtra("modes");
            ArrayList<String> names = intent.getStringArrayListExtra("names");
            if (uris == null || uris.isEmpty()) { stopSelf(); return START_REDELIVER_INTENT; }
            cancel = false;
            FloatState.importCancel = false;
            running = true;
            acquireWake();
            worker = new Thread(() -> runBatch(uris, modes, names), "execompat-import-batch");
            worker.start();
            return START_REDELIVER_INTENT;
        }

        if (!ACTION_START.equals(intent.getAction())) return START_REDELIVER_INTENT;
        final String mode = intent.getStringExtra("mode");
        final String uri = intent.getStringExtra("uri");
        final String name = intent.getStringExtra("name");
        if (mode == null || uri == null || running) return START_REDELIVER_INTENT;
        new File(getFilesDir(), "execompat_import_results.json").delete();
        cancel = false;
        FloatState.importCancel = false;
        running = true;
        acquireWake();
        worker = new Thread(() -> runSingle(mode, Uri.parse(uri), name), "execompat-import");
        worker.start();
        return START_REDELIVER_INTENT;
    }

    private void acquireWake() {
        try {
            if (wakeLock == null) {
                PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
                wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "execompat:import");
                wakeLock.setReferenceCounted(false);
            }
            wakeLock.acquire(6L * 60 * 60 * 1000);
        } catch (Exception e) { Logs.warn("wake lock", e); }
    }

    private void releaseWake() {
        try { if (wakeLock != null && wakeLock.isHeld()) wakeLock.release(); }
        catch (Exception ignoredException0) { Logs.ignore(ignoredException0); }
    }

    private void runSingle(String mode, Uri uri, String name) {
        JSONObject result = importOne(mode, uri, name);
        try { writeResult(result); } catch (Exception e) { Logs.warn("write result", e); }
        notifyResult(result, false);
        finishService();
    }

    private void runBatch(List<String> uris, List<String> modes, List<String> names) {
        JSONArray results = new JSONArray();
        for (int i = 0; i < uris.size(); i++) {
            if (cancel || FloatState.importCancel) break;
            String u = uris.get(i);
            if (u == null || u.isEmpty()) continue;
            String mode = i < modes.size() ? modes.get(i) : "single";
            String name = i < names.size() ? names.get(i) : "";
            updateNotification(-1, ExeText.t("批量导入 " + (i + 1) + "/" + uris.size(),
                    "批次匯入 " + (i + 1) + "/" + uris.size(),
                    "Batch import " + (i + 1) + "/" + uris.size()), false);
            JSONObject r = importOne(mode, Uri.parse(u), name);
            try {
                r.put("batchIndex", i);
                r.put("batchTotal", uris.size());
            } catch (Exception ignoredException1) { Logs.ignore(ignoredException1); }
            results.put(r);
        }
        try { writeResults(results); } catch (Exception e) { Logs.warn("write batch results", e); }
        JSONObject tail = new JSONObject();
        try {
            tail.put("status", cancel || FloatState.importCancel ? "cancelled" : "batch_done");
            tail.put("batchDone", results.length());
            tail.put("batchTotal", uris.size());
        } catch (Exception ignoredException2) { Logs.ignore(ignoredException2); }
        notifyResult(tail, true);
        finishService();
    }

    private JSONObject importOne(String mode, Uri uri, String name) {
        JSONObject result = new JSONObject();
        currentUri = uri.toString();
        try {
            final PendingImportStore store = pending;
            final String source = currentUri;
            final long[] lastPersistAt = {0};
            final int[] lastPersistPct = {-1};
            final long[] lastNotifyAt = {0};
            final int[] lastNotifyPct = {-100};
            PackageImporter.Progress p = new PackageImporter.Progress() {
                @Override public void on(int percent, String msg) {
                    FloatState.setProgress(percent, msg);
                    long now = SystemClock.elapsedRealtime();
                    if (percent != lastNotifyPct[0] || now - lastNotifyAt[0] >= 700 || percent >= 100) {
                        updateNotification(percent, msg == null ? "…" : msg, false);
                        lastNotifyPct[0] = percent;
                        lastNotifyAt[0] = now;
                    }
                    if (store != null && source != null &&
                            (percent != lastPersistPct[0] || now - lastPersistAt[0] >= 700 || percent >= 100)) {
                        store.update(source, percent, -1, -1, "running", "");
                        lastPersistPct[0] = percent;
                        lastPersistAt[0] = now;
                    }
                }
                @Override public void onBytes(long done, long total, String msg) {
                    if (store == null || source == null) return;
                    int pct = total > 0 ? (int) Math.min(100, done * 100 / total) : -1;
                    long now = SystemClock.elapsedRealtime();
                    if (pct == lastPersistPct[0] && now - lastPersistAt[0] < 700 && (total <= 0 || done < total)) return;
                    lastPersistPct[0] = pct;
                    lastPersistAt[0] = now;
                    store.update(source, pct, done, total, "running", "");
                }

                @Override public boolean isCancelled() {
                    return cancel || FloatState.importCancel;
                }
            };
            PackageImporter.Imported im;
            if ("folder".equals(mode)) im = PackageImporter.tree(this, uri, name, p);
            else if ("zip".equals(mode)) im = PackageImporter.zip(this, uri, name, p);
            else if ("msi".equals(mode)) im = PackageImporter.msi(this, uri, name, p);
            else im = PackageImporter.single(this, uri, name, p);
            im.sourceUri = uri.toString();
            if (pending != null) pending.update(im.sourceUri, 100, -1, -1, "done", im.root.getAbsolutePath());

            result.put("status", "ok");
            result.put("root", im.root.getAbsolutePath());
            result.put("displayName", im.displayName);
            result.put("mode", mode);
            result.put("sourceUri", im.sourceUri);
            if ("folder".equals(mode) || "zip".equals(mode)) {
                List<File> candidates = PackageImporter.scanLaunchFiles(im.root);
                JSONArray arr = new JSONArray();
                for (File f : candidates) arr.put(f.getAbsolutePath());
                result.put("candidates", arr);
                if (candidates.isEmpty()) {
                    result.put("status", "no_launch");
                    PackageImporter.deleteRecursive(im.root);
                }
            } else {
                File launch = im.root.isDirectory() ? firstFile(im.root) : im.root;
                if (launch == null) {
                    result.put("status", "no_launch");
                    PackageImporter.deleteRecursive(im.root);
                } else result.put("launch", launch.getAbsolutePath());
            }
            result.put("time", System.currentTimeMillis());
        } catch (Exception ex) {
            try {
                result.put("status", "error");
                result.put("message", ex.getMessage() == null ? ex.toString() : ex.getMessage());
                result.put("cancelled", cancel || ex instanceof PackageImporter.CancelledException);
                result.put("sourceUri", currentUri);
                result.put("time", System.currentTimeMillis());
                if (pending != null) pending.update(currentUri, -1, -1, -1,
                        cancel || ex instanceof PackageImporter.CancelledException ? "cancelled" : "error", "");
            } catch (Exception ignoredException3) { Logs.ignore(ignoredException3); }
        }
        return result;
    }

    private void finishService() {
        running = false;
        currentUri = null;
        releaseWake();
        stopForeground(false);
        stopSelf();
    }

    private File firstFile(File dir) {
        File[] fs = dir == null ? null : dir.listFiles();
        if (fs == null) return null;
        for (File f : fs) if (f.isFile() && LaunchKind.supported(f)) return f;
        return null;
    }

    private void notifyResult(JSONObject result, boolean batch) {
        String status = result.optString("status");
        String title;
        if ("batch_done".equals(status)) {
            title = ExeText.t("批量导入完成 " + result.optInt("batchDone") + "/" + result.optInt("batchTotal"),
                    "批次匯入完成 " + result.optInt("batchDone") + "/" + result.optInt("batchTotal"),
                    "Batch import complete " + result.optInt("batchDone") + "/" + result.optInt("batchTotal"));
        } else if ("ok".equals(status)) {
            title = ExeText.t("导入完成，点击选择启动文件", "匯入完成，點擊選擇啟動檔", "Import complete; tap to choose a launcher");
        } else if ("no_launch".equals(status)) {
            title = ExeText.t("没有找到启动文件", "沒有找到啟動檔", "No launch file found");
        } else if ("cancelled".equals(status)) {
            title = ExeText.cancelled();
        } else {
            title = ExeText.t("导入失败", "匯入失敗", "Import failed");
        }
        Notification n = buildNotification(-1, title, true);
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm != null) nm.notify(NOTIFY_ID, n);
        sendBroadcast(new Intent(ACTION_RESULT).setPackage(getPackageName()));
    }

    private Notification buildNotification(int percent, String text, boolean done) {
        Intent intent = new Intent(this, ExeCompatActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(this, 20, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));
        Notification.Builder b = new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_exe)
                .setContentTitle(getString(R.string.execompat_bg_title))
                .setContentText(text)
                .setContentIntent(pi)
                .setOngoing(!done)
                .setPriority(Notification.PRIORITY_LOW);
        if (!done) {
            Intent ci = new Intent(this, ImportJobService.class).setAction(ACTION_CANCEL);
            PendingIntent cp = PendingIntent.getService(this, 21, ci,
                    PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));
            b.addAction(new Notification.Action.Builder(android.R.drawable.ic_delete,
                    ExeText.cancel(), cp).build());
        }
        if (percent >= 0) b.setProgress(100, percent, false);
        else if (!done) b.setProgress(0, 0, true);
        return b.build();
    }

    private void updateNotification(int percent, String text, boolean done) {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm != null) nm.notify(NOTIFY_ID, buildNotification(percent, text, done));
    }

    public static JSONObject takeResult(Context c) {
        File f = new File(c.getFilesDir(), "execompat_import_result.json");
        if (!f.isFile()) return null;
        try {
            String text = readText(f);
            JSONObject out = new JSONObject(text);
            f.delete();
            return out;
        } catch (Exception ignoredException4) { Logs.ignore(ignoredException4); f.delete(); return null; }
    }

    public static JSONArray takeResults(Context c) {
        File f = new File(c.getFilesDir(), "execompat_import_results.json");
        if (!f.isFile()) return null;
        try {
            String text = readText(f);
            JSONArray out = new JSONArray(text);
            f.delete();
            return out;
        } catch (Exception ignoredException5) { Logs.ignore(ignoredException5); f.delete(); return null; }
    }

    private static String readText(File f) throws Exception {
        byte[] b = new byte[(int) f.length()];
        try (FileInputStream in = new FileInputStream(f)) { in.read(b); }
        return new String(b, StandardCharsets.UTF_8);
    }

    private void writeResult(JSONObject o) throws Exception {
        File f = new File(getFilesDir(), "execompat_import_result.json");
        File tmp = new File(getFilesDir(), "execompat_import_result.json.tmp");
        try (FileOutputStream out = new FileOutputStream(tmp)) {
            out.write(o.toString().getBytes(StandardCharsets.UTF_8));
        }
        if (!tmp.renameTo(f)) {
            try (FileOutputStream out = new FileOutputStream(f)) { out.write(o.toString().getBytes(StandardCharsets.UTF_8)); }
            tmp.delete();
        }
    }

    private void writeResults(JSONArray arr) throws Exception {
        File f = new File(getFilesDir(), "execompat_import_results.json");
        File tmp = new File(getFilesDir(), "execompat_import_results.json.tmp");
        try (FileOutputStream out = new FileOutputStream(tmp)) {
            out.write(arr.toString().getBytes(StandardCharsets.UTF_8));
        }
        if (!tmp.renameTo(f)) {
            try (FileOutputStream out = new FileOutputStream(f)) { out.write(arr.toString().getBytes(StandardCharsets.UTF_8)); }
            tmp.delete();
        }
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = getSystemService(NotificationManager.class);
        NotificationChannel ch = new NotificationChannel(CHANNEL, getString(R.string.execompat_bg_channel), NotificationManager.IMPORTANCE_LOW);
        ch.setShowBadge(false);
        nm.createNotificationChannel(ch);
    }

    @Nullable @Override public IBinder onBind(Intent intent) { return null; }

    @Override public void onDestroy() {
        cancel = true;
        if (worker != null) worker.interrupt();
        releaseWake();
        super.onDestroy();
    }
}
