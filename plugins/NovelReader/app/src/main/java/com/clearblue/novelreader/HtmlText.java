package com.clearblue.novelreader;

import android.text.Html;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 把殆知阁等网页正文转成阅读器可用的纯文本。 */
public final class HtmlText {
    private HtmlText() { }

    private static final Pattern CONTENT = Pattern.compile(
            "<div\\s+class=\"text-content\"[^>]*>(.*?)<div\\s+class=\"document-meta\"",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern FALLBACK = Pattern.compile(
            "<div\\s+class=\"markdown-content\"[^>]*>(.*?)</div>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

    public static String extract(String html) {
        if (html == null) return "";
        Matcher m = CONTENT.matcher(html);
        String body;
        if (m.find()) body = m.group(1);
        else {
            Matcher f = FALLBACK.matcher(html);
            body = f.find() ? f.group(1) : html;
        }
        body = body.replaceAll("(?i)<br\\s*/?>", "\n");
        body = body.replaceAll("(?i)</p\\s*>", "\n");
        body = body.replaceAll("(?i)</h[1-6]\\s*>", "\n");
        body = body.replaceAll("(?i)</div\\s*>", "\n");
        body = body.replaceAll("(?s)<script.*?</script>", "");
        body = body.replaceAll("(?s)<style.*?</style>", "");
        body = body.replaceAll("<[^>]+>", "");
        // android.text.Html 只用来解码 &nbsp; / &amp; 等实体。
        String decoded;
        try { decoded = Html.fromHtml(body, Html.FROM_HTML_MODE_LEGACY).toString(); }
        catch (Throwable t) { decoded = body; }
        decoded = decoded.replace('\u00a0', ' ').replace('\r', '\n');
        String[] lines = decoded.split("\\n", -1);
        StringBuilder out = new StringBuilder(decoded.length());
        int blank = 0;
        for (String line : lines) {
            String s = line.trim();
            if (s.length() == 0) { blank++; continue; }
            if (s.startsWith("# -*-") || s.startsWith("#+") || s.startsWith("<pb:")) continue;
            if (blank > 0 && out.length() > 0) out.append('\n');
            out.append(s).append('\n');
            blank = 0;
        }
        return out.toString().trim();
    }
}
