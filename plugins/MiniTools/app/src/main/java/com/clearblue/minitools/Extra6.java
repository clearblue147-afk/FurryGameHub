package com.clearblue.minitools;

import android.content.Context;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 扩展第六批：随机、颜色、开发、网络、健康、生活。 */
final class Extra6 {

    static void addAll() {
        rand();
        color();
        dev();
        net();
        health();
        life();
    }

    private static Tool.In I(String zh, String tw, String en, String hz, String htw, String hen) {
        return Extra.I(zh, tw, en, hz, htw, hen);
    }

    private static Tool.In M(String zh, String tw, String en, String hz, String htw, String hen) {
        return Extra.M(zh, tw, en, hz, htw, hen);
    }

    private static String T(Context c, String zh, String tw, String en) { return L.t(c, zh, tw, en); }

    private static final Random RND = new Random();

    private static void rand() {
        Tools.add(Tools.t("rand.phone", "rand", "随机手机号", "隨機手機號碼", "Random phone",
                "生成测试用的号码，别拿去骚扰别人", "產生測試用的號碼，別拿去騷擾別人", "Test numbers only.",
                new Tool.In[0], (c, in) -> {
                    String[] head = {"138", "139", "150", "156", "176", "185", "186", "199"};
                    StringBuilder sb = new StringBuilder(head[RND.nextInt(head.length)]);
                    for (int i = 0; i < 8; i++) sb.append(RND.nextInt(10));
                    return sb.toString() + "\n" + T(c, "仅用于测试数据。", "僅用於測試資料。", "For test data only.");
                }));

        Tools.add(Tools.t("rand.email", "rand", "随机邮箱", "隨機信箱", "Random email",
                "生成看起来正常的邮箱地址", "產生看起來正常的信箱位址", "A plausible-looking address.",
                new Tool.In[0], (c, in) -> {
                    String[] names = {"lin", "chen", "moss", "reed", "cloud", "plum"};
                    String[] hosts = {"example.com", "mail.test", "demo.org"};
                    return names[RND.nextInt(names.length)] + (100 + RND.nextInt(900))
                            + "@" + hosts[RND.nextInt(hosts.length)];
                }));

        Tools.add(Tools.t("rand.mac", "rand", "随机 MAC", "隨機 MAC", "Random MAC",
                "生成一个本地管理地址段的 MAC", "產生一個本機管理位址段的 MAC", "A locally administered MAC address.",
                new Tool.In[0], (c, in) -> {
                    StringBuilder sb = new StringBuilder("02");
                    for (int i = 0; i < 5; i++) sb.append(':').append(String.format(Locale.US, "%02X", RND.nextInt(256)));
                    return sb.toString();
                }));

        Tools.add(Tools.t("rand.ip", "rand", "随机内网 IP", "隨機內網 IP", "Random private IP",
                "从 192.168.x.x 里挑一个", "從 192.168.x.x 裡挑一個", "A 192.168.x.x address.",
                new Tool.In[0], (c, in) -> "192.168." + (1 + RND.nextInt(254)) + "." + (2 + RND.nextInt(253))));

        Tools.add(Tools.tLong("rand.pickone", "rand", "随机抽一个", "隨機抽一個", "Pick one",
                "从名单里抽一个，抽签、点名都能用", "從名單裡抽一個，抽籤、點名都能用", "Draw one name from a list.",
                new Tool.In[]{M("名单", "名單", "Names", "一行一个", "一行一個", "one per line")},
                (c, in) -> {
                    List<String> list = new ArrayList<>();
                    for (String x : Kit.splitLines(in[0])) if (!x.trim().isEmpty()) list.add(x.trim());
                    if (list.isEmpty()) throw new IllegalArgumentException("empty");
                    return list.get(RND.nextInt(list.size())) + "\n" + T(c, "共 ", "共 ", "of ") + list.size() + T(c, " 个候选", " 個候選", " candidates");
                }));
    }

    private static void color() {
        Tools.add(Tools.t("color.mixrate", "color", "按比例混色", "依比例混色", "Mix colours",
                "两种颜色按比例调和，比如 30% 的橙色", "兩種顏色依比例調和，比如 30% 的橘色", "Blend two colours by percentage.",
                new Tool.In[]{I("颜色 A", "顏色 A", "Colour A", "#16B98C", "#16B98C", "#16B98C"),
                        I("颜色 B", "顏色 B", "Colour B", "#E4A11B", "#E4A11B", "#E4A11B"),
                        I("A 占比 %", "A 佔比 %", "A share %", "例如 70", "例如 70", "e.g. 70")},
                (c, in) -> {
                    int a = Kit.color(in[0]), b = Kit.color(in[1]);
                    double t = Math.max(0, Math.min(100, Extra.n(in, 2))) / 100;
                    int col = Kit.rgb(
                            (int) Math.round(Kit.channel(a, 16) * t + Kit.channel(b, 16) * (1 - t)),
                            (int) Math.round(Kit.channel(a, 8) * t + Kit.channel(b, 8) * (1 - t)),
                            (int) Math.round(Kit.channel(a, 0) * t + Kit.channel(b, 0) * (1 - t)));
                    return Kit.hexOf(col);
                }));

        Tools.add(Tools.t("color.shorthex", "color", "十六进制缩写", "十六進位縮寫", "Short hex",
                "#AABBCC 能缩成 #ABC 就缩，不能就说不能", "#AABBCC 能縮成 #ABC 就縮，不能就說不能", "Shrink #AABBCC to #ABC when possible.",
                new Tool.In[]{I("颜色", "顏色", "Colour", "#AABBCC", "#AABBCC", "#AABBCC")},
                (c, in) -> {
                    int col = Kit.color(in[0]);
                    String hex = Kit.hexOf(col);
                    String r = hex.substring(1, 3), g = hex.substring(3, 5), b = hex.substring(5, 7);
                    boolean shortable = r.charAt(0) == r.charAt(1) && g.charAt(0) == g.charAt(1) && b.charAt(0) == b.charAt(1);
                    return hex + (shortable ? "\n#" + r.charAt(0) + g.charAt(0) + b.charAt(0) : "\n" + T(c, "这个颜色不能缩写。", "這個顏色不能縮寫。", "Not shortenable."));
                }));

        Tools.add(Tools.tLong("color.channels", "color", "RGB 通道拆分", "RGB 通道拆分", "Split channels",
                "分别给出红绿蓝的十进制和百分比", "分別給出紅綠藍的十進位和百分比", "Red, green and blue values.",
                new Tool.In[]{I("颜色", "顏色", "Colour", "#16B98C", "#16B98C", "#16B98C")},
                (c, in) -> {
                    int col = Kit.color(in[0]);
                    int r = Kit.channel(col, 16), g = Kit.channel(col, 8), b = Kit.channel(col, 0);
                    return T(c, "红：", "紅：", "Red: ") + r + "  " + Kit.fmt(r / 2.55, 1) + "%"
                            + "\n" + T(c, "绿：", "綠：", "Green: ") + g + "  " + Kit.fmt(g / 2.55, 1) + "%"
                            + "\n" + T(c, "蓝：", "藍：", "Blue: ") + b + "  " + Kit.fmt(b / 2.55, 1) + "%"
                            + "\n" + T(c, "亮度：", "亮度：", "Luminance: ") + Kit.fmt(Kit.luminance(col) * 100, 1) + "%";
                }));

        Tools.add(Tools.t("color.gray", "color", "灰度转换", "灰階轉換", "Grayscale",
                "按人眼感光权重转成灰阶", "依人眼感光權重轉成灰階", "Perceptual grayscale.",
                new Tool.In[]{I("颜色", "顏色", "Colour", "#16B98C", "#16B98C", "#16B98C")},
                (c, in) -> {
                    int col = Kit.color(in[0]);
                    int y = (int) Math.round(0.2126 * Kit.channel(col, 16) + 0.7152 * Kit.channel(col, 8) + 0.0722 * Kit.channel(col, 0));
                    return Kit.hexOf(Kit.rgb(y, y, y)) + "\n" + T(c, "灰阶值：", "灰階值：", "Level: ") + y;
                }));

        Tools.add(Tools.tLong("color.harmony", "color", "和谐配色方案", "和諧配色方案", "Colour scheme",
                "给一个主色，出一套同色系深浅搭配", "給一個主色，出一套同色系深淺搭配", "A tonal set around one base colour.",
                new Tool.In[]{I("主色", "主色", "Base", "#16B98C", "#16B98C", "#16B98C")},
                (c, in) -> {
                    double[] h = Kit.hsl(Kit.color(in[0]));
                    StringBuilder sb = new StringBuilder();
                    String[] names = {T(c, "最浅 ", "最淺 ", "Lightest "), " ", " ", T(c, "主色 ", "主色 ", "Base "), " ", " ", T(c, "最深 ", "最深 ", "Darkest ")};
                    double[] ls = {95, 85, 72, h[2], 42, 30, 20};
                    for (int i = 0; i < ls.length; i++) {
                        sb.append(names[i]).append(Kit.hexOf(Kit.fromHsl(h[0], h[1], ls[i]))).append('\n');
                    }
                    return sb.toString().trim();
                }));
    }

    private static void dev() {
        Tools.add(Tools.tLong("dev.jsonpath", "dev", "JSON 取值", "JSON 取值", "JSON path",
                "用 a.b.0.c 这种路径取出嵌套字段", "用 a.b.0.c 這種路徑取出巢狀欄位", "Read a nested field with a dotted path.",
                new Tool.In[]{M("JSON", "JSON", "JSON", "{\"a\":{\"b\":1}}", "{\"a\":{\"b\":1}}", "{\"a\":{\"b\":1}}"),
                        I("路径", "路徑", "Path", "a.b", "a.b", "a.b")},
                (c, in) -> {
                    Object cur = new org.json.JSONTokener(in[0].trim()).nextValue();
                    for (String part : in[1].trim().split("\\.")) {
                        if (part.isEmpty()) continue;
                        if (cur instanceof org.json.JSONObject) cur = ((org.json.JSONObject) cur).get(part);
                        else if (cur instanceof org.json.JSONArray) cur = ((org.json.JSONArray) cur).get(Integer.parseInt(part));
                        else throw new IllegalArgumentException("json:path");
                    }
                    if (cur instanceof org.json.JSONObject || cur instanceof org.json.JSONArray)
                        return Kit.jsonPretty(cur.toString());
                    return String.valueOf(cur);
                }));

        Tools.add(Tools.t("dev.jsonlen", "dev", "JSON 条目数", "JSON 條目數", "JSON size",
                "对象数键、数组数项，给出层级概况", "物件數鍵、陣列數項，給出層級概況", "Keys or items, plus a quick shape summary.",
                new Tool.In[]{Tools.textIn()}, (c, in) -> {
                    String s = in[0].trim();
                    if (s.startsWith("{")) {
                        org.json.JSONObject o = new org.json.JSONObject(s);
                        return T(c, "对象，", "物件，", "Object with ") + o.length() + T(c, " 个键。", " 個鍵。", " keys.");
                    }
                    org.json.JSONArray a = new org.json.JSONArray(s);
                    return T(c, "数组，", "陣列，", "Array with ") + a.length() + T(c, " 项。", " 項。", " items.");
                }));

        Tools.add(Tools.tLong("dev.htmlattr", "dev", "提取 HTML 属性", "提取 HTML 屬性", "HTML attributes",
                "把 href、src 这些属性值全捞出来", "把 href、src 這些屬性值全撈出來", "Pull out href, src and similar values.",
                new Tool.In[]{Tools.textIn()}, (c, in) -> {
                    Matcher m = Pattern.compile("(href|src|alt|title|value)\\s*=\\s*[\"']([^\"']*)[\"']", Pattern.CASE_INSENSITIVE).matcher(in[0]);
                    StringBuilder sb = new StringBuilder();
                    int n = 0;
                    while (m.find() && n < 100) {
                        sb.append(m.group(1).toLowerCase(Locale.US)).append(" = ").append(m.group(2)).append('\n');
                        n++;
                    }
                    return n == 0 ? T(c, "没有找到这些属性。", "沒有找到這些屬性。", "No such attributes found.") : sb.toString().trim();
                }));

        Tools.add(Tools.t("dev.unixperm", "dev", "Unix 权限换算", "Unix 權限換算", "Unix permissions",
                "755 转成 rwxr-xr-x，也能反过来", "755 轉成 rwxr-xr-x，也能反過來", "755 to rwxr-xr-x and back.",
                new Tool.In[]{Tools.lineIn()}, (c, in) -> {
                    String s = in[0].trim();
                    if (s.matches("[0-7]{3,4}")) {
                        StringBuilder sb = new StringBuilder();
                        for (char ch : s.toCharArray()) {
                            int d = ch - '0';
                            sb.append((d & 4) != 0 ? 'r' : '-').append((d & 2) != 0 ? 'w' : '-').append((d & 1) != 0 ? 'x' : '-');
                        }
                        return s + "  =  " + sb;
                    }
                    if (s.matches("[rwx-]{9}")) {
                        int mode = 0;
                        for (int i = 0; i < 3; i++) {
                            int d = 0;
                            if (s.charAt(i * 3) == 'r') d |= 4;
                            if (s.charAt(i * 3 + 1) == 'w') d |= 2;
                            if (s.charAt(i * 3 + 2) == 'x') d |= 1;
                            mode = mode * 10 + d;
                        }
                        return s + "  =  " + mode;
                    }
                    throw new IllegalArgumentException("perm");
                }));

        Tools.add(Tools.tLong("dev.regexgroups", "dev", "正则分组提取", "正則分組提取", "Regex groups",
                "按分组把每一处匹配拆成列，方便导表", "依分組把每一處匹配拆成欄，方便匯出表格", "Turn each match's groups into columns.",
                new Tool.In[]{M("文本", "文字", "Text", "粘贴文本…", "貼上文字…", "paste text…"),
                        I("正则（带分组）", "正則（帶分組）", "Pattern with groups", "(\\w+)@(\\w+)", "(\\w+)@(\\w+)", "(\\w+)@(\\w+)")},
                (c, in) -> {
                    Matcher m = Pattern.compile(in[1]).matcher(in[0]);
                    StringBuilder sb = new StringBuilder();
                    int n = 0;
                    while (m.find() && n < 100) {
                        for (int g = 1; g <= m.groupCount(); g++) {
                            sb.append(m.group(g));
                            if (g < m.groupCount()) sb.append('\t');
                        }
                        sb.append('\n');
                        n++;
                    }
                    return n == 0 ? T(c, "没有匹配。", "沒有匹配。", "No match.") : sb.toString().trim();
                }));

        Tools.add(Tools.t("dev.constcase", "dev", "常量命名", "常數命名", "Constant case",
                "转成 UPPER_SNAKE_CASE，适合写常量", "轉成 UPPER_SNAKE_CASE，適合寫常數", "Convert to UPPER_SNAKE_CASE.",
                new Tool.In[]{Tools.lineIn()}, (c, in) -> {
                    String s = in[0].trim()
                            .replaceAll("([a-z0-9])([A-Z])", "$1_$2")
                            .replaceAll("[\\s\\-]+", "_")
                            .toUpperCase(Locale.US);
                    return s;
                }));

        Tools.add(Tools.tLong("dev.replace", "dev", "批量替换", "批次替換", "Replace all",
                "把文本里所有 A 换成 B，纯文本不认正则", "把文字裡所有 A 換成 B，純文字不認正則", "Replace every A with B, literally.",
                new Tool.In[]{M("文本", "文字", "Text", "粘贴文本…", "貼上文字…", "paste text…"),
                        I("查找", "尋找", "Find", "要替换的内容", "要替換的內容", "text to find"),
                        I("替换成", "替換成", "Replace", "留空表示删除", "留空表示刪除", "blank deletes")},
                (c, in) -> {
                    if (in[1].isEmpty()) throw new IllegalArgumentException("empty");
                    return in[0].replace(in[1], in.length > 2 ? in[2] : "");
                }));

        Tools.add(Tools.t("dev.shell", "dev", "Shell 转义", "Shell 轉義", "Shell escape",
                "把字符串包成单引号，安全丢给 shell", "把字串包成單引號，安全丟給 shell", "Wrap in single quotes for the shell.",
                new Tool.In[]{Tools.lineIn()}, (c, in) ->
                "'" + in[0].replace("'", "'\\''") + "'"));
    }

    private static void net() {
        Tools.add(Tools.tLong("net.urlparse", "net", "URL 拆解", "URL 拆解", "Parse URL",
                "把协议、主机、端口、路径、参数分开列", "把協定、主機、埠、路徑、參數分開列", "Split a URL into its parts.",
                new Tool.In[]{Tools.lineIn()}, (c, in) -> {
                    java.net.URL u;
                    try { u = new java.net.URL(in[0].trim()); }
                    catch (java.net.MalformedURLException e) { throw new IllegalArgumentException("url"); }
                    StringBuilder sb = new StringBuilder();
                    sb.append(T(c, "协议：", "協定：", "Scheme: ")).append(u.getProtocol()).append('\n');
                    sb.append(T(c, "主机：", "主機：", "Host: ")).append(u.getHost()).append('\n');
                    sb.append(T(c, "端口：", "埠：", "Port: ")).append(u.getPort() < 0 ? T(c, "默认", "預設", "default") : String.valueOf(u.getPort())).append('\n');
                    sb.append(T(c, "路径：", "路徑：", "Path: ")).append(u.getPath()).append('\n');
                    if (u.getQuery() != null) sb.append(T(c, "参数：", "參數：", "Query: ")).append(u.getQuery()).append('\n');
                    if (u.getRef() != null) sb.append(T(c, "锚点：", "錨點：", "Fragment: ")).append(u.getRef()).append('\n');
                    return sb.toString().trim();
                }));

        Tools.add(Tools.t("net.port", "net", "端口服务查询", "埠服務查詢", "Port lookup",
                "常见端口对应什么服务", "常見埠對應什麼服務", "Which service a port usually belongs to.",
                new Tool.In[]{Tools.lineIn()}, (c, in) -> {
                    int p = (int) Extra.n(in, 0);
                    String[] table = {"21 FTP", "22 SSH", "23 Telnet", "25 SMTP", "53 DNS", "80 HTTP", "110 POP3",
                            "143 IMAP", "443 HTTPS", "445 SMB", "3306 MySQL", "3389 远程桌面", "5432 PostgreSQL",
                            "6379 Redis", "8080 HTTP 备用", "8443 HTTPS 备用", "27017 MongoDB"};
                    for (String row : table) {
                        if (row.startsWith(p + " ")) return row;
                    }
                    return T(c, "没有收录这个端口。", "沒有收錄這個埠。", "Port not in the list.");
                }));

        Tools.add(Tools.t("net.ipcheck", "net", "IP 合法性", "IP 合法性", "Validate IP",
                "检查是不是合法的 IPv4，并说明是公网还是内网", "檢查是不是合法的 IPv4，並說明是公網還是內網", "Valid IPv4 plus public or private.",
                new Tool.In[]{Tools.lineIn()}, (c, in) -> {
                    long v = Extra3.ipToLong(in[0].trim());
                    boolean priv = (v >> 24) == 10 || (v >> 20) == ((172 << 4) | 1)
                            || (v >> 16) == ((192 << 8) | 168) || (v >> 24) == 127;
                    String kind = (v >> 24) == 127 ? T(c, "本机回环", "本機回環", "loopback")
                            : priv ? T(c, "内网地址", "內網位址", "private") : T(c, "公网地址", "公網位址", "public");
                    return T(c, "合法 IPv4，", "合法 IPv4，", "Valid IPv4, ") + kind;
                }));

        Tools.add(Tools.t("net.httpstatus", "net", "HTTP 状态码", "HTTP 狀態碼", "HTTP status",
                "查状态码的含义，比如 404、502", "查狀態碼的含義，比如 404、502", "What a status code means.",
                new Tool.In[]{Tools.lineIn()}, (c, in) -> {
                    int code = (int) Extra.n(in, 0);
                    String m;
                    switch (code) {
                        case 200: m = "OK 请求成功"; break;
                        case 201: m = "Created 已创建"; break;
                        case 204: m = "No Content 无内容"; break;
                        case 301: m = "Moved Permanently 永久跳转"; break;
                        case 302: m = "Found 临时跳转"; break;
                        case 304: m = "Not Modified 未修改"; break;
                        case 400: m = "Bad Request 参数有问题"; break;
                        case 401: m = "Unauthorized 未认证"; break;
                        case 403: m = "Forbidden 无权限"; break;
                        case 404: m = "Not Found 找不到"; break;
                        case 405: m = "Method Not Allowed 方法不允许"; break;
                        case 408: m = "Request Timeout 超时"; break;
                        case 409: m = "Conflict 冲突"; break;
                        case 413: m = "Payload Too Large 太大"; break;
                        case 429: m = "Too Many Requests 限流"; break;
                        case 500: m = "Internal Server Error 服务器错误"; break;
                        case 502: m = "Bad Gateway 网关错误"; break;
                        case 503: m = "Service Unavailable 暂不可用"; break;
                        case 504: m = "Gateway Timeout 网关超时"; break;
                        default:
                            if (code >= 100 && code < 200) m = "信息响应";
                            else if (code >= 200 && code < 300) m = "成功";
                            else if (code >= 300 && code < 400) m = "重定向";
                            else if (code >= 400 && code < 500) m = "客户端错误";
                            else if (code >= 500 && code < 600) m = "服务端错误";
                            else m = "未知范围";
                    }
                    return code + "  " + m;
                }));

        Tools.add(Tools.tLong("net.mime", "net", "MIME 类型", "MIME 類型", "MIME type",
                "按扩展名查内容类型，写上传接口常用", "依副檔名查內容類型，寫上傳介面常用", "Content type for a file extension.",
                new Tool.In[]{I("扩展名", "副檔名", "Extension", "例如 png 或 .js", "例如 png 或 .js", "e.g. png or .js")},
                (c, in) -> {
                    String e = in[0].trim().toLowerCase(Locale.US).replace(".", "");
                    String m;
                    switch (e) {
                        case "png": m = "image/png"; break;
                        case "jpg": case "jpeg": m = "image/jpeg"; break;
                        case "gif": m = "image/gif"; break;
                        case "webp": m = "image/webp"; break;
                        case "svg": m = "image/svg+xml"; break;
                        case "pdf": m = "application/pdf"; break;
                        case "json": m = "application/json"; break;
                        case "xml": m = "application/xml"; break;
                        case "zip": m = "application/zip"; break;
                        case "apk": m = "application/vnd.android.package-archive"; break;
                        case "txt": case "md": m = "text/plain"; break;
                        case "html": case "htm": m = "text/html"; break;
                        case "css": m = "text/css"; break;
                        case "js": m = "text/javascript"; break;
                        case "mp3": m = "audio/mpeg"; break;
                        case "wav": m = "audio/wav"; break;
                        case "mp4": m = "video/mp4"; break;
                        case "webm": m = "video/webm"; break;
                        case "csv": m = "text/csv"; break;
                        default: m = "application/octet-stream";
                    }
                    return e + "  →  " + m;
                }));

        Tools.add(Tools.t("net.subnetcontains", "net", "网段包含判断", "網段包含判斷", "Subnet contains",
                "看某个 IP 在不在这个网段里", "看某個 IP 在不在這個網段裡", "Whether an IP sits inside a subnet.",
                new Tool.In[]{I("IP", "IP", "IP", "192.168.1.20", "192.168.1.20", "192.168.1.20"),
                        I("网段/前缀", "網段/前綴", "Subnet/prefix", "192.168.1.0/24", "192.168.1.0/24", "192.168.1.0/24")},
                (c, in) -> {
                    String net = in[1].trim();
                    int prefix = net.contains("/") ? Integer.parseInt(net.substring(net.indexOf('/') + 1)) : 24;
                    long mask = prefix == 0 ? 0 : (0xFFFFFFFFL << (32 - prefix)) & 0xFFFFFFFFL;
                    long target = Extra3.ipToLong(in[0].trim());
                    long base = Extra3.ipToLong(net.contains("/") ? net.substring(0, net.indexOf('/')) : net);
                    boolean inNet = (target & mask) == (base & mask);
                    return (inNet ? T(c, "在网段内。", "在網段內。", "Inside the subnet.")
                            : T(c, "不在这个网段里。", "不在這個網段裡。", "Outside the subnet."))
                            + "\n" + T(c, "网络号：", "網路號：", "Network: ") + Extra3.longToIp(base & mask);
                }));
    }

    private static void health() {
        Tools.add(Tools.t("health.ideal", "health", "标准体重范围", "標準體重範圍", "Healthy weight",
                "按身高和 BMI 18.5–24 算参考体重区间", "依身高和 BMI 18.5–24 算參考體重區間", "Healthy weight range for a height.",
                new Tool.In[]{I("身高 cm", "身高 cm", "Height cm", "例如 170", "例如 170", "e.g. 170")},
                (c, in) -> {
                    double h = Extra.n(in, 0) / 100;
                    if (h <= 0) throw new IllegalArgumentException("zero");
                    return Kit.fmt(18.5 * h * h, 1) + " – " + Kit.fmt(24 * h * h, 1) + " kg"
                            + "\n" + T(c, "中间值约：", "中間值約：", "Middle ≈ ") + Kit.fmt(21.25 * h * h, 1) + " kg";
                }));

        Tools.add(Tools.t("health.protein", "health", "每日蛋白质", "每日蛋白質", "Daily protein",
                "按体重和活动量估算每天吃多少蛋白", "依體重和活動量估算每天吃多少蛋白", "Protein target by weight and activity.",
                new Tool.In[]{I("体重 kg", "體重 kg", "Weight kg", "例如 70", "例如 70", "e.g. 70"),
                        I("活动量（0 久坐 1 健身 2 增肌）", "活動量（0 久坐 1 健身 2 增肌）", "Activity 0-2", "1", "1", "1")},
                (c, in) -> {
                    double w = Extra.n(in, 0);
                    int level = (int) Extra.n(in, 1);
                    double low = level == 0 ? 0.8 : level == 1 ? 1.2 : 1.6;
                    double high = level == 0 ? 1.0 : level == 1 ? 1.6 : 2.0;
                    return T(c, "建议每天 ", "建議每天 ", "Target ") + Kit.fmt(w * low, 0) + " – " + Kit.fmt(w * high, 0) + " g"
                            + "\n" + T(c, "约合鸡胸肉 ", "約合雞胸肉 ", "≈ chicken breast ") + Kit.fmt(w * low / 0.24, 0) + " – " + Kit.fmt(w * high / 0.24, 0) + " g"
                            + "\n" + T(c, "分 3–4 餐吃更好吸收。", "分 3–4 餐吃更好吸收。", "Split across 3–4 meals.");
                }));

        Tools.add(Tools.t("health.bsa", "health", "体表面积", "體表面積", "Body surface area",
                "临床常用的体表面积估算，用于用药参考", "臨床常用的體表面積估算，用於用藥參考", "Common clinical BSA estimate.",
                new Tool.In[]{I("身高 cm", "身高 cm", "Height cm", "例如 175", "例如 175", "e.g. 175"),
                        I("体重 kg", "體重 kg", "Weight kg", "例如 70", "例如 70", "e.g. 70")},
                (c, in) -> {
                    double h = Extra.n(in, 0), w = Extra.n(in, 1);
                    double bsa = Math.sqrt(h * w / 3600.0);
                    return T(c, "体表面积：", "體表面積：", "BSA: ") + Kit.fmt(bsa, 3) + " m²\n"
                            + T(c, "（Mosteller 公式，仅供估算）", "（Mosteller 公式，僅供估算）", "(Mosteller formula, estimate only)");
                }));

        Tools.add(Tools.t("health.karvonen", "health", "心率储备区间", "心率儲備區間", "Heart rate reserve",
                "按静息心率和年龄算运动目标心率", "依靜息心率和年齡算運動目標心率", "Target heart rate from resting HR and age.",
                new Tool.In[]{I("年龄", "年齡", "Age", "例如 28", "例如 28", "e.g. 28"),
                        I("静息心率", "靜息心率", "Resting HR", "例如 62", "例如 62", "e.g. 62"),
                        I("强度 %", "強度 %", "Intensity %", "例如 70", "例如 70", "e.g. 70")},
                (c, in) -> {
                    double age = Extra.n(in, 0), rest = Extra.n(in, 1), pct = Extra.n(in, 2) / 100;
                    double max = 208 - 0.7 * age;
                    double target = (max - rest) * pct + rest;
                    return T(c, "目标心率：", "目標心率：", "Target HR: ") + Kit.fmt(target, 0) + " bpm"
                            + "\n" + T(c, "最大心率：", "最大心率：", "Max HR: ") + Kit.fmt(max, 0)
                            + "\n" + T(c, "储备心率：", "儲備心率：", "Reserve: ") + Kit.fmt(max - rest, 0);
                }));
    }

    private static void life() {
        Tools.add(Tools.t("life.data", "life", "流量费用", "流量費用", "Data cost",
                "用了多少 GB，单价多少，超了怎么算", "用了多少 GB，單價多少，超了怎麼算", "Data usage cost with overage.",
                new Tool.In[]{I("用量 GB", "用量 GB", "Used GB", "例如 25", "例如 25", "e.g. 25"),
                        I("套餐内 GB", "套餐內 GB", "Included GB", "例如 20", "例如 20", "e.g. 20"),
                        I("套餐月费", "套餐月費", "Monthly", "例如 39", "例如 39", "e.g. 39"),
                        I("超出单价 元/GB", "超出單價 元/GB", "Overage per GB", "例如 5", "例如 5", "e.g. 5")},
                (c, in) -> {
                    double used = Extra.n(in, 0), inc = Extra.n(in, 1), fee = Extra.n(in, 2), over = Extra.n(in, 3);
                    double extra = Math.max(0, used - inc);
                    return T(c, "超出：", "超出：", "Overage: ") + Kit.fmt(extra, 2) + " GB"
                            + "\n" + T(c, "超出费用：", "超出費用：", "Extra cost: ") + Kit.money(extra * over)
                            + "\n" + T(c, "本月合计：", "本月合計：", "Total: ") + Kit.money(fee + extra * over);
                }));

        Tools.add(Tools.t("life.rent", "life", "房租分摊", "房租分攤", "Split rent",
                "整租总价按房间面积或人数分摊", "整租總價依房間面積或人數分攤", "Split rent by room area or people.",
                new Tool.In[]{I("总租金", "總租金", "Rent", "例如 3600", "例如 3600", "e.g. 3600"),
                        I("你的面积占比 %", "你的面積佔比 %", "Your share %", "例如 35", "例如 35", "e.g. 35"),
                        I("水电燃气总额", "水電燃氣總額", "Utilities", "例如 300，可填 0", "例如 300，可填 0", "e.g. 300, or 0")},
                (c, in) -> {
                    double rent = Extra.n(in, 0), share = Extra.n(in, 1) / 100;
                    double util = in.length > 2 && !in[2].trim().isEmpty() ? Extra.n(in, 2) : 0;
                    double mine = rent * share + util * share;
                    return T(c, "你应付：", "你應付：", "You pay: ") + Kit.money(mine)
                            + "\n" + T(c, "其中房租：", "其中房租：", "Rent: ") + Kit.money(rent * share)
                            + "\n" + T(c, "其中水电：", "其中水電：", "Utilities: ") + Kit.money(util * share);
                }));

        Tools.add(Tools.t("life.taxi", "life", "打车费估价", "計程車費估價", "Taxi estimate",
                "起步价加里程费，估算一趟车钱", "起步價加里程費，估算一趟車錢", "Base fare plus distance charge.",
                new Tool.In[]{I("里程 km", "里程 km", "Distance km", "例如 12", "例如 12", "e.g. 12"),
                        I("起步价", "起步價", "Base fare", "例如 10", "例如 10", "e.g. 10"),
                        I("每公里", "每公里", "Per km", "例如 2.3", "例如 2.3", "e.g. 2.3"),
                        I("等候费", "等候費", "Waiting", "可填 0", "可填 0", "may be 0")},
                (c, in) -> {
                    double km = Extra.n(in, 0), base = Extra.n(in, 1), per = Extra.n(in, 2);
                    double wait = in.length > 3 && !in[3].trim().isEmpty() ? Extra.n(in, 3) : 0;
                    return T(c, "估算车费：", "估算車費：", "Estimate: ") + Kit.money(base + Math.max(0, km - 3) * per + wait)
                            + "\n" + T(c, "（含 3 公里起步，各地规则不同）", "（含 3 公里起步，各地規則不同）", "(3 km included; local rules vary)");
                }));

        Tools.add(Tools.t("life.pet", "life", "宠物年龄换算", "寵物年齡換算", "Pet age",
                "猫狗年龄换成人类年龄，粗略参考", "貓狗年齡換成人類年齡，粗略參考", "Pet years to human years, roughly.",
                new Tool.In[]{I("宠物岁数", "寵物歲數", "Pet years", "例如 3", "例如 3", "e.g. 3"),
                        I("猫还是狗", "貓還是狗", "Cat or dog", "猫", "貓", "cat")},
                (c, in) -> {
                    double y = Extra.n(in, 0);
                    boolean cat = in[1].contains("猫") || in[1].contains("貓") || in[1].toLowerCase(Locale.US).startsWith("c");
                    double human = y <= 1 ? 15 * y : 15 + (Math.min(y, 2) - 1) * 9 + Math.max(0, y - 2) * (cat ? 4 : 5);
                    return T(c, "约相当于人类 ", "約相當於人類 ", "≈ human age ") + Kit.fmt(human, 0) + T(c, " 岁", " 歲", "")
                            + "\n" + (cat ? T(c, "按猫的曲线估算。", "依貓的曲線估算。", "Cat curve.")
                            : T(c, "按狗的曲线估算，大型犬会更早衰老。", "依狗的曲線估算，大型犬會更早衰老。", "Dog curve; large breeds age faster."));
                }));

        Tools.add(Tools.t("life.cake", "life", "蛋糕尺寸", "蛋糕尺寸", "Cake size",
                "几寸的蛋糕够几个人吃", "幾寸的蛋糕夠幾個人吃", "How many people a cake size serves.",
                new Tool.In[]{I("蛋糕直径 英寸", "蛋糕直徑 英寸", "Inches", "例如 8", "例如 8", "e.g. 8")},
                (c, in) -> {
                    double inch = Extra.n(in, 0);
                    double cm = inch * 2.54;
                    int people = (int) Math.max(1, Math.round(cm / 4.0));
                    return T(c, "直径约 ", "直徑約 ", "Diameter ≈ ") + Kit.fmt(cm, 1) + " cm"
                            + "\n" + T(c, "约够 ", "約夠 ", "Serves ≈ ") + people + T(c, " 人", " 人", " people")
                            + "\n" + T(c, "（按每人 4 cm 直径估）", "（依每人 4 cm 直徑估）", "(4 cm per person)");
                }));

        Tools.add(Tools.t("life.sleepdur", "life", "睡眠时长", "睡眠時長", "Sleep duration",
                "几点睡、几点起，睡了多久", "幾點睡、幾點起，睡了多久", "Hours slept between bedtime and wake time.",
                new Tool.In[]{I("入睡 HH:mm", "入睡 HH:mm", "Bedtime HH:mm", "23:20", "23:20", "23:20"),
                        I("起床 HH:mm", "起床 HH:mm", "Wake HH:mm", "07:05", "07:05", "07:05")},
                (c, in) -> {
                    int a = Extra2m(in[0]), b = Extra2m(in[1]);
                    int d = b - a;
                    if (d <= 0) d += 1440;
                    return T(c, "睡眠 ", "睡眠 ", "Slept ") + d / 60 + T(c, " 小时 ", " 小時 ", " h ") + d % 60 + T(c, " 分钟", " 分鐘", " min")
                            + "\n" + T(c, "约 ", "約 ", "≈ ") + Kit.fmt(d / 90.0, 1) + T(c, " 个睡眠周期", " 個睡眠週期", " sleep cycles");
                }));

        Tools.add(Tools.t("life.workhours", "life", "打卡工时", "打卡工時", "Work hours",
                "上班打卡到下班打卡，扣掉午休", "上班打卡到下班打卡，扣掉午休", "Clock-in to clock-out minus lunch.",
                new Tool.In[]{I("上班 HH:mm", "上班 HH:mm", "In HH:mm", "09:00", "09:00", "09:00"),
                        I("下班 HH:mm", "下班 HH:mm", "Out HH:mm", "18:30", "18:30", "18:30"),
                        I("午休 分钟", "午休 分鐘", "Lunch min", "例如 60", "例如 60", "e.g. 60")},
                (c, in) -> {
                    int a = Extra2m(in[0]), b = Extra2m(in[1]);
                    int lunch = (int) Extra.n(in, 2);
                    int d = b - a - lunch;
                    if (d < 0) d += 1440;
                    return T(c, "工时：", "工時：", "Worked: ") + d / 60 + T(c, " 小时 ", " 小時 ", " h ") + d % 60 + T(c, " 分钟", " 分鐘", " min")
                            + "\n" + T(c, "折合 ", "折合 ", "≈ ") + Kit.fmt(d / 60.0, 2) + T(c, " 小时", " 小時", " h");
                }));

        Tools.add(Tools.t("life.warranty", "life", "保修到期", "保固到期", "Warranty end",
                "购买日期加保修月数，到期前好记着修", "購買日期加保固月數，到期前好記著修", "Purchase date plus warranty months.",
                new Tool.In[]{I("购买日期", "購買日期", "Purchase", "2026-06-01", "2026-06-01", "2026-06-01"),
                        I("保修月数", "保固月數", "Months", "例如 12", "例如 12", "e.g. 12")},
                (c, in) -> {
                    Calendar cal = Calendar.getInstance(Locale.US);
                    cal.setTimeInMillis(Kit.flexibleDate(in[0]));
                    cal.add(Calendar.MONTH, (int) Extra.n(in, 1));
                    long end = cal.getTimeInMillis();
                    long left = Math.round((end - System.currentTimeMillis()) / 86400000.0);
                    return T(c, "到期：", "到期：", "Ends: ") + Kit.date(end, "yyyy-MM-dd")
                            + "\n" + (left >= 0 ? T(c, "还剩 ", "還剩 ", "Left ") + left + T(c, " 天", " 天", " days")
                            : T(c, "已过保 ", "已過保 ", "Expired ") + (-left) + T(c, " 天", " 天", " days ago"));
                }));
    }

    private static int Extra2m(String hhmm) {
        String[] p = hhmm.trim().split(":");
        if (p.length < 2) throw new IllegalArgumentException("date");
        return Integer.parseInt(p[0].trim()) * 60 + Integer.parseInt(p[1].trim());
    }

    private Extra6() {}
}
