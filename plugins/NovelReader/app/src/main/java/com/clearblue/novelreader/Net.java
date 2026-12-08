package com.clearblue.novelreader;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** 只允许 HTTPS，统一超时和 UA；所有调用都在后台线程。网络抖动会自动重试。 */
public final class Net {
    private Net() { }
    private static final int ATTEMPTS = 4;
    private static final long REPORT_STEP = 64L * 1024;

    /** 下载进度：done 是已接收字节，total 为服务器给出的总字节；total<=0 表示总长未知。 */
    public interface Progress { void onProgress(long done, long total); }

    public static String getText(String url, long max) throws Exception {
        return getText(url, max, null);
    }

    public static String getText(String url, long max, Progress p) throws Exception {
        byte[] b = getBytes(url, max, p);
        return Txt.decode(b);
    }

    /**
     * 只取一段字节；用于从公开语料的大 JSONL 中按行偏移取一本书。
     * 服务器必须返回 206；若返回 200 说明忽略了 Range，立即中止，避免把几 GB 分片整个读下来。
     */
    public static byte[] getRangeBytes(String url, long start, long length, long max) throws Exception {
        return getRangeBytes(url, start, length, max, null);
    }

    public static byte[] getRangeBytes(String url, long start, long length, long max, Progress p) throws Exception {
        Exception last = null;
        for (int attempt = 0; attempt < ATTEMPTS; attempt++) {
            try { return getRangeOnce(url, start, length, max, p); }
            catch (Exception e) {
                last = e;
                if (!retryable(e) || attempt == ATTEMPTS - 1) break;
                sleep(600L * (attempt + 1));
            }
        }
        throw last == null ? new Exception("下载失败") : last;
    }

    private static byte[] getRangeOnce(String url, long start, long length, long max, Progress p) throws Exception {
        if (url == null) throw new Exception("地址为空");
        if (!url.startsWith("https://")) throw new Exception("仅支持 HTTPS");
        if (start < 0 || length <= 0) throw new Exception("正文定位信息无效");
        String current = url;
        for (int hop = 0; hop < 6; hop++) {
            HttpURLConnection c = (HttpURLConnection) new URL(current).openConnection();
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(30000);
            c.setReadTimeout(60000);
            c.setRequestProperty("User-Agent", "NovelReader/1.4.0018 (Android)");
            c.setRequestProperty("Accept", "*/*");
            c.setRequestProperty("Accept-Encoding", "identity");
            c.setRequestProperty("Connection", "close");
            c.setRequestProperty("Range", "bytes=" + start + "-" + (start + length - 1));
            int code = c.getResponseCode();
            if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                String loc = c.getHeaderField("Location");
                c.disconnect();
                if (loc == null || loc.length() == 0) throw new Exception("重定向缺少地址");
                current = new URL(new URL(current), loc).toString();
                continue;
            }
            if (code == 200) {
                c.disconnect();
                throw new Exception("服务器未按范围返回，已中止");
            }
            if (code != 206) { c.disconnect(); throw new Exception("HTTP " + code); }
            long len = c.getContentLengthLong();
            if (max > 0 && len > max) { c.disconnect(); throw new Exception("文件过大"); }
            long expected = len > 0 ? len : length;
            if (p != null) p.onProgress(0, expected);
            try (InputStream in = c.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] buf = new byte[8192]; int n; long total = 0, lastReport = 0;
                while ((n = in.read(buf)) > 0) {
                    total += n;
                    if (max > 0 && total > max) throw new Exception("文件过大");
                    out.write(buf, 0, n);
                    if (p != null && total - lastReport >= REPORT_STEP) {
                        lastReport = total;
                        p.onProgress(total, expected);
                    }
                }
                byte[] got = out.toByteArray();
                if (got.length == 0) throw new Exception("返回内容为空");
                if (p != null) p.onProgress(total, Math.max(expected, total));
                return got;
            } finally { c.disconnect(); }
        }
        throw new Exception("重定向次数过多");
    }

    public static byte[] getBytes(String url, long max) throws Exception {
        return getBytes(url, max, null);
    }

    public static byte[] getBytes(String url, long max, Progress p) throws Exception {
        Exception last = null;
        for (int attempt = 0; attempt < ATTEMPTS; attempt++) {
            try { return getBytesOnce(url, max, p); }
            catch (Exception e) {
                last = e;
                if (!retryable(e) || attempt == ATTEMPTS - 1) break;
                sleep(600L * (attempt + 1));
            }
        }
        throw last == null ? new Exception("下载失败") : last;
    }

    private static byte[] getBytesOnce(String url, long max, Progress p) throws Exception {
        if (url == null) throw new Exception("地址为空");
        // 仅对 Project Gutenberg 的老式公共镜像放行 HTTP；殆知阁等其余来源走 HTTPS。
        boolean plainPg = url.startsWith("http://www.gutenberg.lib.md.us/");
        if (!url.startsWith("https://") && !plainPg) throw new Exception("仅支持 HTTPS");
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setInstanceFollowRedirects(true);
        c.setConnectTimeout(30000);
        c.setReadTimeout(60000);
        c.setRequestProperty("User-Agent", "NovelReader/1.4.0018 (Android)");
        c.setRequestProperty("Accept", "*/*");
        c.setRequestProperty("Accept-Encoding", "identity");
        c.setRequestProperty("Connection", "close");
        int code = c.getResponseCode();
        if (code < 200 || code >= 300) { c.disconnect(); throw new Exception("HTTP " + code); }
        long len = c.getContentLengthLong();
        if (max > 0 && len > max) { c.disconnect(); throw new Exception("文件过大"); }
        if (p != null) p.onProgress(0, len);
        try (InputStream in = c.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192]; int n;
            long total = 0, lastReport = 0;
            while ((n = in.read(buf)) > 0) {
                total += n;
                if (max > 0 && total > max) throw new Exception("文件过大");
                out.write(buf, 0, n);
                if (p != null && total - lastReport >= REPORT_STEP) {
                    lastReport = total;
                    p.onProgress(total, len);
                }
            }
            byte[] got = out.toByteArray();
            if (got.length == 0) throw new Exception("返回内容为空");
            if (p != null) p.onProgress(total, len > 0 ? len : total);
            return got;
        } finally { c.disconnect(); }
    }

    private static boolean retryable(Exception e) {
        String m = e.getMessage() == null ? "" : e.getMessage();
        if (m.contains("仅支持 HTTPS") || m.contains("地址为空") || m.contains("文件过大")
                || m.contains("正文定位信息无效")) return false;
        if (m.startsWith("HTTP 4")) return false; // 404/403 重试无意义
        return true;
    }

    private static void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
    }
}
