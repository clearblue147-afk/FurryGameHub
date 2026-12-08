package com.clearblue.novelreader;

import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 殆知阁：书籍首页可能只是简介 + 分卷链接，需要把同一本书的分卷依次拼接。 */
public final class Dzg {
    private Dzg() { }

    private static final Pattern HREF = Pattern.compile("href\\s*=\\s*\"([^\"]+\\.html)\"", Pattern.CASE_INSENSITIVE);

    /** 分卷下载进度：done/total 是已处理卷数，bytes 是累计收到的字节。 */
    public interface Progress { void onVolume(int done, int total, long bytes); }

    public static String download(String bookPath) throws Exception {
        return download(bookPath, null);
    }

    public static String download(String bookPath, Progress p) throws Exception {
        String base = "https://daizhige.org" + android.net.Uri.encode(bookPath, "/");
        String html = Txt.decode(Net.getBytes(base, 12L * 1024 * 1024));
        String landing = clean(HtmlText.extract(html));
        String prefix = bookPath.endsWith(".html") ? bookPath.substring(0, bookPath.length() - 5) + "/" : "";
        Set<String> parts = new LinkedHashSet<>();
        Matcher m = HREF.matcher(html);
        while (m.find()) {
            String href = m.group(1);
            try {
                URL u = new URL(base);
                String abs = new URL(u, href).toString();
                int q = abs.indexOf('#');
                if (q >= 0) abs = abs.substring(0, q);
                int qi = abs.indexOf('?');
                if (qi >= 0) abs = abs.substring(0, qi);
                String path = abs;
                int host = path.indexOf("://");
                if (host >= 0) {
                    int slash = path.indexOf('/', host + 3);
                    path = slash >= 0 ? path.substring(slash) : "/";
                }
                String dec = java.net.URLDecoder.decode(path, "UTF-8");
                if (prefix.length() > 0 && dec.startsWith(prefix) && dec.endsWith(".html") && !dec.equals(bookPath)) {
                    parts.add(abs);
                }
            } catch (Throwable ignored) { }
        }
        if (parts.isEmpty()) {
            if (landing.length() < 200) throw new Exception("正文为空或页面没有分卷");
            if (p != null) p.onVolume(1, 1, landing.length());
            return landing;
        }
        List<String> list = new ArrayList<>(parts);
        Collections.sort(list, new Comparator<String>() {
            @Override public int compare(String a, String b) { return Txt.naturalCompare(a, b); }
        });
        StringBuilder out = new StringBuilder();
        int ok = 0, processed = 0; Exception last = null;
        long received = 0;
        int total = Math.min(list.size(), 200);
        if (p != null) p.onVolume(0, total, 0);
        for (int i = 0; i < list.size() && i < 200; i++) {
            final int partIndex = i;
            final long baseBytes = received;
            try {
                Net.Progress np = p == null ? null : (done, size) -> p.onVolume(partIndex, total, baseBytes + done);
                String h = Txt.decode(Net.getBytes(list.get(i), 12L * 1024 * 1024, np));
                String t = clean(HtmlText.extract(h));
                processed++;
                received = baseBytes + h.getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
                if (t.length() < 80) {
                    if (p != null) p.onVolume(processed, total, received);
                    continue;
                }
                if (out.length() > 0) out.append("\n\n");
                out.append(t);
                ok++;
                if (p != null) p.onVolume(processed, total, received);
            } catch (Exception e) {
                processed++;
                if (p != null) p.onVolume(processed, total, received);
                last = e;
            }
        }
        if (ok == 0) throw new Exception("分卷正文下载失败" + (last == null ? "" : "：" + last.getMessage()));
        return out.toString();
    }

    private static String clean(String s) {
        if (s == null) return "";
        return s.replace("本栏汇录中医药学之书，旨在保存文献，以资考证，不以行医为务。其所载方论，皆成说于旧时，未必尽合今之医理。本站对其是非，不作判断。读者如有疾患，当咨今世医师，毋据古书自行诊治，以免延误。", "")
                .replaceAll("(?m)^\\s*#\\s*$", "").trim();
    }
}
