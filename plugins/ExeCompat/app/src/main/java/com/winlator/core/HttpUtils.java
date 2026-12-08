package com.winlator.core;

import android.app.Activity;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

public abstract class HttpUtils {

    public static class ProgressInfo {
        public int percent;
        public long downloaded;
        public long total;
        public long bytesPerSecond;
        public long remainingSeconds;
    }
    private static void downloadAsync(String url, Callback<String> onDownloadComplete) {
        try {
            HttpURLConnection connection = (HttpURLConnection)(new URL(url)).openConnection();
            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) {
                onDownloadComplete.call(null);
                return;
            }

            byte[] bytes;
            try (InputStream inStream = connection.getInputStream()) {
                bytes = StreamUtils.copyToByteArray(inStream);
            }
            onDownloadComplete.call(new String(bytes, StandardCharsets.UTF_8));
        }
        catch (Exception e) {
            onDownloadComplete.call(null);
        }
    }

    public static void download(final String url, final Callback<String> onDownloadComplete) {
        Executors.newSingleThreadExecutor().execute(() -> downloadAsync(url, onDownloadComplete));
    }

    private static void downloadAsync(String url, File destination, AtomicBoolean interruptRef, Callback<Integer> onPublishProgress, Callback<Boolean> onDownloadComplete) {
        try {
            interruptRef.set(false);
            HttpURLConnection connection = (HttpURLConnection)(new URL(url)).openConnection();
            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) {
                onDownloadComplete.call(false);
                return;
            }

            int contentLength = connection.getContentLength();
            try (InputStream inStream = new BufferedInputStream(connection.getInputStream(), StreamUtils.BUFFER_SIZE);
                 OutputStream outStream = new FileOutputStream(destination)) {

                byte[] buffer = new byte[1024];
                int totalSize = 0;
                int bytesRead;
                while ((bytesRead = inStream.read(buffer)) != -1 && !interruptRef.get()) {
                    totalSize += bytesRead;
                    if (onPublishProgress != null) {
                        int progress = (int)(((float)totalSize / contentLength) * 100);
                        onPublishProgress.call(progress);
                    }
                    outStream.write(buffer, 0, bytesRead);
                }

            }

            onDownloadComplete.call(!interruptRef.get());
        }
        catch (Exception e) {
            onDownloadComplete.call(false);
        }
    }


    public static void downloadTextMirrors(final String[] urls, final Callback<String> onComplete) {
        Executors.newSingleThreadExecutor().execute(() -> {
            for (String url : urls) {
                String text = downloadTextSync(url);
                if (text != null && !text.trim().isEmpty()) { onComplete.call(text); return; }
            }
            onComplete.call(null);
        });
    }

    private static String downloadTextSync(String url) {
        try {
            HttpURLConnection c = (HttpURLConnection)(new URL(url)).openConnection();
            c.setConnectTimeout(8000);
            c.setReadTimeout(15000);
            c.setInstanceFollowRedirects(true);
            c.setRequestProperty("User-Agent", "FurryGameHub-ExeCompat");
            if (c.getResponseCode() != HttpURLConnection.HTTP_OK) return null;
            try (InputStream in = c.getInputStream()) {
                byte[] bytes = StreamUtils.copyToByteArray(in);
                if (bytes.length == 0 || bytes.length > 2 * 1024 * 1024) return null;
                String text = new String(bytes, StandardCharsets.UTF_8);
                String trimmed = text.trim();
                if (trimmed.startsWith("<")) return null;
                return text;
            }
        }
        catch (Exception e) { return null; }
    }

    public static void downloadMirrors(final Activity activity, final String[] urls, final File destination,
                                       final String title, final Callback<Boolean> onComplete) {
        final DownloadProgressDialog dialog = new DownloadProgressDialog(activity);
        final AtomicBoolean cancel = new AtomicBoolean();
        dialog.show(() -> cancel.set(true));
        if (title != null) dialog.setTitle(title);
        Executors.newSingleThreadExecutor().execute(() -> {
            boolean ok = false;
            for (int i = 0; i < urls.length && !cancel.get(); i++) {
                final int index = i;
                final int total = urls.length;
                activity.runOnUiThread(() -> {
                    if (title != null) dialog.setTitle(title + "  ·  " + MirrorSources.label(index, total));
                });
                if (downloadSync(urls[i], destination, cancel, (p) -> activity.runOnUiThread(() -> dialog.setProgress(p)))) {
                    if (!destination.getName().endsWith(".txz") || looksLikeXz(destination)) {
                        ok = true;
                        break;
                    }
                    destination.delete();
                }
            }
            if (ok && destination.getName().endsWith(".txz") && !looksLikeXz(destination)) ok = false;
            if (!ok && destination.isFile()) destination.delete();
            if (ok) showHash(activity, dialog, destination);
            final boolean result = ok;
            activity.runOnUiThread(() -> { dialog.close(); onComplete.call(result); });
        });
    }

    private static void showHash(Activity activity, DownloadProgressDialog dialog, File file) {
        try {
            String sha = sha256(file);
            if (sha == null) return;
            try (FileOutputStream out = new FileOutputStream(file.getPath() + ".sha256")) {
                out.write((sha + "  " + file.getName() + "\n").getBytes(StandardCharsets.UTF_8));
            }
            activity.runOnUiThread(() -> dialog.setDetail(com.winlator.execompat.ExeText.sha256(sha.substring(0, 16) + "…")));
            Thread.sleep(450);
        } catch (Exception ignored) {}
    }

    public static String sha256(File file) {
        try (FileInputStream in = new FileInputStream(file)) {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) != -1) md.update(buf, 0, n);
            StringBuilder sb = new StringBuilder();
            for (byte b : md.digest()) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) { return null; }
    }

    private static boolean looksLikeXz(File file) {
        if (!file.isFile() || file.length() < 32) return false;
        try (FileInputStream in = new FileInputStream(file)) {
            byte[] h = new byte[6];
            if (in.read(h) != 6) return false;
            return h[0] == (byte)0xFD && h[1] == 0x37 && h[2] == 0x7A && h[3] == 0x58 && h[4] == 0x5A && h[5] == 0x00;
        } catch (Exception e) { return false; }
    }

    private static boolean downloadSync(String url, File destination, AtomicBoolean cancel, Callback<ProgressInfo> progress) {
        File part = new File(destination.getPath() + ".part");
        HttpURLConnection c = null;
        try {
            long existing = part.isFile() ? part.length() : 0;
            c = (HttpURLConnection)(new URL(url)).openConnection();
            c.setConnectTimeout(10000);
            c.setReadTimeout(30000);
            c.setInstanceFollowRedirects(true);
            c.setRequestProperty("User-Agent", "FurryGameHub-ExeCompat");
            if (existing > 0) c.setRequestProperty("Range", "bytes=" + existing + "-");
            int code = c.getResponseCode();
            if (code == 416 && part.isFile() && part.length() > 0) {
                if (destination.isFile()) destination.delete();
                return part.renameTo(destination);
            }
            if (code != HttpURLConnection.HTTP_OK && code != HttpURLConnection.HTTP_PARTIAL) return false;
            String contentType = c.getContentType();
            if (contentType != null && contentType.toLowerCase().contains("text/html")) return false;
            if (code == HttpURLConnection.HTTP_OK) existing = 0;
            long contentLength = c.getContentLengthLong();
            if (contentLength <= 0) return false;
            long total = existing + contentLength;
            long startedAt = System.currentTimeMillis();
            long startBytes = existing;
            long lastNotify = 0;
            try (InputStream in = new BufferedInputStream(c.getInputStream(), StreamUtils.BUFFER_SIZE);
                 OutputStream out = new FileOutputStream(part, existing > 0)) {
                byte[] buffer = new byte[16384];
                long totalSize = existing;
                int n;
                while ((n = in.read(buffer)) != -1 && !cancel.get()) {
                    totalSize += n;
                    out.write(buffer, 0, n);
                    long now = System.currentTimeMillis();
                    if (progress != null && (now - lastNotify >= 250 || totalSize >= total)) {
                        lastNotify = now;
                        long elapsed = Math.max(1, now - startedAt);
                        long speed = (totalSize - startBytes) * 1000 / elapsed;
                        ProgressInfo info = new ProgressInfo();
                        info.percent = (int)Math.min(100, totalSize * 100 / total);
                        info.downloaded = totalSize;
                        info.total = total;
                        info.bytesPerSecond = speed;
                        info.remainingSeconds = speed > 0 ? Math.max(0, (total - totalSize) / speed) : -1;
                        progress.call(info);
                    }
                }
            }
            if (cancel.get() || part.length() != total) { part.delete(); return false; }
            if (destination.isFile() && !destination.delete()) return false;
            return part.renameTo(destination);
        }
        catch (Exception e) {
            // Keep the valid partial file so the next mirror can resume it.
            return false;
        }
        finally { if (c != null) c.disconnect(); }
    }

    public static void download(final Activity activity, final String url, final File destination, final Callback<Boolean> onDownloadComplete) {
        download(activity, url, destination, null, onDownloadComplete);
    }

    public static void download(final Activity activity, final String url, final File destination, final String title, final Callback<Boolean> onDownloadComplete) {
        final DownloadProgressDialog dialog = new DownloadProgressDialog(activity);
        final AtomicBoolean interruptRef = new AtomicBoolean();
        dialog.show(() -> interruptRef.set(true));
        if (title != null) dialog.setTitle(title);
        Executors.newSingleThreadExecutor().execute(() -> {
            boolean success = downloadSync(url, destination, interruptRef,
                    (p) -> activity.runOnUiThread(() -> dialog.setProgress(p)));
            if (!success && destination.isFile()) destination.delete();
            if (success) showHash(activity, dialog, destination);
            final boolean result = success;
            activity.runOnUiThread(() -> {
                dialog.close();
                onDownloadComplete.call(result);
            });
        });
    }
}
