package com.clearblue.minitools;

import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;

/** 城市时间 45 个、颜色补充 15 个，共 60 个。 */
final class More5 {

    private More5() {}

    /** {中文, 繁体, 英文, 时区} */
    private static final String[][] CITY = {
            {"北京", "北京", "Beijing", "Asia/Shanghai"},
            {"上海", "上海", "Shanghai", "Asia/Shanghai"},
            {"广州", "廣州", "Guangzhou", "Asia/Shanghai"},
            {"深圳", "深圳", "Shenzhen", "Asia/Shanghai"},
            {"成都", "成都", "Chengdu", "Asia/Shanghai"},
            {"重庆", "重慶", "Chongqing", "Asia/Shanghai"},
            {"杭州", "杭州", "Hangzhou", "Asia/Shanghai"},
            {"南京", "南京", "Nanjing", "Asia/Shanghai"},
            {"武汉", "武漢", "Wuhan", "Asia/Shanghai"},
            {"西安", "西安", "Xi'an", "Asia/Shanghai"},
            {"天津", "天津", "Tianjin", "Asia/Shanghai"},
            {"苏州", "蘇州", "Suzhou", "Asia/Shanghai"},
            {"长沙", "長沙", "Changsha", "Asia/Shanghai"},
            {"郑州", "鄭州", "Zhengzhou", "Asia/Shanghai"},
            {"青岛", "青島", "Qingdao", "Asia/Shanghai"},
            {"大连", "大連", "Dalian", "Asia/Shanghai"},
            {"厦门", "廈門", "Xiamen", "Asia/Shanghai"},
            {"昆明", "昆明", "Kunming", "Asia/Shanghai"},
            {"哈尔滨", "哈爾濱", "Harbin", "Asia/Shanghai"},
            {"沈阳", "瀋陽", "Shenyang", "Asia/Shanghai"},
            {"乌鲁木齐", "烏魯木齊", "Urumqi", "Asia/Urumqi"},
            {"拉萨", "拉薩", "Lhasa", "Asia/Shanghai"},
            {"香港", "香港", "Hong Kong", "Asia/Hong_Kong"},
            {"澳门", "澳門", "Macau", "Asia/Macau"},
            {"台北", "台北", "Taipei", "Asia/Taipei"},
            {"东京", "東京", "Tokyo", "Asia/Tokyo"},
            {"首尔", "首爾", "Seoul", "Asia/Seoul"},
            {"新加坡", "新加坡", "Singapore", "Asia/Singapore"},
            {"曼谷", "曼谷", "Bangkok", "Asia/Bangkok"},
            {"吉隆坡", "吉隆坡", "Kuala Lumpur", "Asia/Kuala_Lumpur"},
            {"雅加达", "雅加達", "Jakarta", "Asia/Jakarta"},
            {"迪拜", "杜拜", "Dubai", "Asia/Dubai"},
            {"孟买", "孟買", "Mumbai", "Asia/Kolkata"},
            {"悉尼", "雪梨", "Sydney", "Australia/Sydney"},
            {"墨尔本", "墨爾本", "Melbourne", "Australia/Melbourne"},
            {"奥克兰", "奧克蘭", "Auckland", "Pacific/Auckland"},
            {"伦敦", "倫敦", "London", "Europe/London"},
            {"巴黎", "巴黎", "Paris", "Europe/Paris"},
            {"柏林", "柏林", "Berlin", "Europe/Berlin"},
            {"罗马", "羅馬", "Rome", "Europe/Rome"},
            {"莫斯科", "莫斯科", "Moscow", "Europe/Moscow"},
            {"纽约", "紐約", "New York", "America/New_York"},
            {"洛杉矶", "洛杉磯", "Los Angeles", "America/Los_Angeles"},
            {"芝加哥", "芝加哥", "Chicago", "America/Chicago"},
            {"多伦多", "多倫多", "Toronto", "America/Toronto"},
    };

    static void addAll() {
        for (int i = 0; i < CITY.length; i++) {
            final String[] ct = CITY[i];
            final String tz = ct[3];
            Tools.add(new Tool("city." + i, "city",
                    ct[0] + "现在几点", ct[1] + "現在幾點", "Time in " + ct[2],
                    "看" + ct[0] + "当地的当前时间、日期和与本机的时差。",
                    "看" + ct[1] + "當地的目前時間、日期和與本機的時差。",
                    "Local time, date and offset for " + ct[2] + ".",
                    new Tool.In[]{new Tool.In("备注（可不填）", "備註（可不填）", "Note (optional)",
                            "留空即可", "留空即可", "Leave empty", false)},
                    (c, in) -> {
                        TimeZone zone = TimeZone.getTimeZone(tz);
                        Calendar k = Calendar.getInstance(zone);
                        String time = String.format(Locale.US, "%02d:%02d",
                                k.get(Calendar.HOUR_OF_DAY), k.get(Calendar.MINUTE));
                        String date = Kit.date(k.getTimeInMillis(), "yyyy-MM-dd");
                        int offset = zone.getOffset(k.getTimeInMillis()) / 3600000;
                        int local = TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 3600000;
                        double diff = offset - local;
                        return ct[0] + " " + time + L.t(c, "（", "（", " (") + date + "）"
                                + "\nUTC" + (offset >= 0 ? "+" : "") + offset
                                + L.t(c, "\n与本机时差 ", "\n與本機時差 ", "\nOffset from you: ")
                                + (diff == 0 ? L.t(c, "0 小时", "0 小時", "0 h")
                                : (diff > 0 ? "+" : "") + Gen.f(diff, 1) + L.t(c, " 小时", " 小時", " h"));
                    }, false));
        }
        colors();
    }

    private static Tool.In in(String zh, String tw, String en, String hint) {
        return new Tool.In(zh, tw, en, hint, hint, hint, false);
    }

    private static void col(String id, String zh, String tw, String en, String dzh, String dtw, String den,
                            Tool.In[] ins, Tool.Fn fn) {
        Tools.add(new Tool("c5." + id, "color", zh, tw, en, dzh, dtw, den, ins, fn, false));
    }

    private static void colors() {
        col("cmyk", "HEX 转 CMYK", "HEX 轉 CMYK", "HEX to CMYK",
                "印刷时要用 CMYK，把屏幕颜色换算过去。", "印刷時要用 CMYK，把螢幕顏色換算過去。", "Convert a screen colour to print CMYK.",
                new Tool.In[]{in("颜色", "顏色", "Colour", "例如 #16B98C")}, (c, in) -> {
                    int v = Kit.color(Gen.d(in, 0));
                    double r = Kit.channel(v, 16) / 255.0, g = Kit.channel(v, 8) / 255.0, b = Kit.channel(v, 0) / 255.0;
                    double k = 1 - Math.max(r, Math.max(g, b));
                    if (k >= 1) return "C 0  M 0  Y 0  K 100";
                    double cc = (1 - r - k) / (1 - k), m = (1 - g - k) / (1 - k), y = (1 - b - k) / (1 - k);
                    return String.format(Locale.US, "C %.0f  M %.0f  Y %.0f  K %.0f", cc * 100, m * 100, y * 100, k * 100);
                });
        col("fromcmyk", "CMYK 转 HEX", "CMYK 轉 HEX", "CMYK to HEX",
                "输入四个百分比，得到对应的十六进制颜色。", "輸入四個百分比，得到對應的十六進位顏色。", "Four percentages in, hex colour out.",
                new Tool.In[]{in("C（0-100）", "C（0-100）", "C 0-100", "例如 20"), in("M（0-100）", "M（0-100）", "M 0-100", "例如 30"),
                        in("Y（0-100）", "Y（0-100）", "Y 0-100", "例如 40"), in("K（0-100）", "K（0-100）", "K 0-100", "例如 5")},
                (c, in) -> {
                    double k = Gen.n(in, 3) / 100;
                    if (k < 0 || k > 1) throw new IllegalArgumentException("range");
                    int r = (int) Math.round(255 * (1 - Gen.n(in, 0) / 100) * (1 - k));
                    int g = (int) Math.round(255 * (1 - Gen.n(in, 1) / 100) * (1 - k));
                    int b = (int) Math.round(255 * (1 - Gen.n(in, 2) / 100) * (1 - k));
                    return String.format(Locale.US, "#%02X%02X%02X", Kit.clamp(r), Kit.clamp(g), Kit.clamp(b));
                });
        col("darker", "颜色加深", "顏色加深", "Darken",
                "按百分比把颜色调暗，做按下状态很好看。", "按百分比把顏色調暗，做按下狀態很好看。", "Darken a colour by a percentage.",
                new Tool.In[]{in("颜色", "顏色", "Colour", "例如 #16B98C"), in("加深（%）", "加深（%）", "Percent", "例如 20")},
                (c, in) -> {
                    int v = Kit.color(Gen.d(in, 0));
                    double k = 1 - Gen.n(in, 1) / 100;
                    if (k <= 0) throw new IllegalArgumentException("range");
                    return Kit.hexOf(Kit.rgb((int) (Kit.channel(v, 16) * k), (int) (Kit.channel(v, 8) * k), (int) (Kit.channel(v, 0) * k)));
                });
        col("lighter", "颜色变浅", "顏色變淺", "Lighten",
                "按百分比往白色方向调。", "按百分比往白色方向調。", "Blend towards white by a percentage.",
                new Tool.In[]{in("颜色", "顏色", "Colour", "例如 #16B98C"), in("变浅（%）", "變淺（%）", "Percent", "例如 30")},
                (c, in) -> {
                    int v = Kit.color(Gen.d(in, 0));
                    double t = Gen.n(in, 1) / 100;
                    if (t < 0 || t > 1) throw new IllegalArgumentException("range");
                    int r = (int) (Kit.channel(v, 16) + (255 - Kit.channel(v, 16)) * t);
                    int g = (int) (Kit.channel(v, 8) + (255 - Kit.channel(v, 8)) * t);
                    int b = (int) (Kit.channel(v, 0) + (255 - Kit.channel(v, 0)) * t);
                    return Kit.hexOf(Kit.rgb(r, g, b));
                });
        col("complement", "互补色", "互補色", "Complementary",
                "色相转 180 度，做对比色搭配。", "色相轉 180 度，做對比色搭配。", "Hue rotated 180 degrees.",
                new Tool.In[]{in("颜色", "顏色", "Colour", "例如 #16B98C")}, (c, in) -> {
                    int v = Kit.color(Gen.d(in, 0));
                    double[] h = Kit.hsl(v);
                    return Kit.hexOf(Kit.fromHsl((h[0] + 180) % 360, h[1], h[2]));
                });
        col("triad", "三分配色", "三分配色", "Triadic palette",
                "色相三等分，三色一起用不突兀。", "色相三等分，三色一起用不突兀。", "Hue split into thirds.",
                new Tool.In[]{in("颜色", "顏色", "Colour", "例如 #16B98C")}, (c, in) -> {
                    int v = Kit.color(Gen.d(in, 0));
                    double[] h = Kit.hsl(v);
                    StringBuilder sb = new StringBuilder();
                    for (int i = 1; i <= 2; i++) {
                        sb.append(Kit.hexOf(Kit.fromHsl((h[0] + i * 120) % 360, h[1], h[2]))).append('\n');
                    }
                    return sb.toString().trim();
                });
        col("mix", "两色中间色", "兩色中間色", "Mix two colours",
                "按比例混合两个颜色。", "按比例混合兩個顏色。", "Blend two colours by a ratio.",
                new Tool.In[]{in("颜色 A", "顏色 A", "Colour A", "例如 #16B98C"), in("颜色 B", "顏色 B", "Colour B", "例如 #FFF5FAF8"),
                        in("A 占比（%）", "A 佔比（%）", "A percent", "例如 50")},
                (c, in) -> {
                    int a = Kit.color(Gen.d(in, 0)), b = Kit.color(Gen.d(in, 1));
                    double t = Gen.n(in, 2) / 100;
                    if (t < 0 || t > 1) throw new IllegalArgumentException("range");
                    return Kit.hexOf(Kit.rgb(
                            (int) (Kit.channel(a, 16) * t + Kit.channel(b, 16) * (1 - t)),
                            (int) (Kit.channel(a, 8) * t + Kit.channel(b, 8) * (1 - t)),
                            (int) (Kit.channel(a, 0) * t + Kit.channel(b, 0) * (1 - t))));
                });
        col("kelvin", "色温转颜色", "色溫轉顏色", "Colour temperature",
                "按开尔文温度给出常见的灯光颜色。", "按克耳文溫度給出常見的燈光顏色。", "Approximate RGB for a colour temperature.",
                new Tool.In[]{in("色温（K）", "色溫（K）", "Kelvin", "例如 4000")}, (c, in) -> {
                    double k = Gen.n(in, 0);
                    if (k < 1000 || k > 40000) throw new IllegalArgumentException("range");
                    double t = k / 100;
                    int r, g, b;
                    if (t <= 66) r = 255; else r = (int) Kit.clamp((int) Math.round(329.698727446 * Math.pow(t - 60, -0.1332047592)));
                    if (t <= 66) g = (int) Kit.clamp((int) Math.round(99.4708025861 * Math.log(t) - 161.1195681661));
                    else g = (int) Kit.clamp((int) Math.round(288.1221695283 * Math.pow(t - 60, -0.0755148492)));
                    if (t >= 66) b = 255;
                    else if (t <= 19) b = 0;
                    else b = (int) Kit.clamp((int) Math.round(138.5177312231 * Math.log(t - 10) - 305.0447927307));
                    return Kit.hexOf(Kit.rgb(r, g, b));
                });
        col("wcag", "WCAG 对比度", "WCAG 對比度", "WCAG contrast",
                "算文字和背景的对比度，看够不够 AA 标准。", "算文字和背景的對比度，看夠不夠 AA 標準。", "Contrast ratio between text and background.",
                new Tool.In[]{in("文字色", "文字色", "Text", "例如 #0B1A16"), in("背景色", "背景色", "Background", "例如 #FFF5FAF8")},
                (c, in) -> {
                    double l1 = Kit.luminance(Kit.color(Gen.d(in, 0)));
                    double l2 = Kit.luminance(Kit.color(Gen.d(in, 1)));
                    double ratio = (Math.max(l1, l2) + 0.05) / (Math.min(l1, l2) + 0.05);
                    String band = ratio >= 7 ? "AAA" : ratio >= 4.5 ? "AA" : ratio >= 3 ? L.t(c, "大字勉强", "大字勉強", "Large text only") : L.t(c, "不合格", "不合格", "Fails");
                    return Gen.f(ratio, 2) + ":1 · " + band;
                });
        col("rgbpct", "颜色转百分比", "顏色轉百分比", "Colour to percentages",
                "把颜色换成 CSS 的 rgb 百分比写法。", "把顏色換成 CSS 的 rgb 百分比寫法。", "Colour as CSS percentages.",
                new Tool.In[]{in("颜色", "顏色", "Colour", "例如 #16B98C")}, (c, in) -> {
                    int v = Kit.color(Gen.d(in, 0));
                    return String.format(Locale.US, "rgb(%.0f%%, %.0f%%, %.0f%%)",
                            Kit.channel(v, 16) / 2.55, Kit.channel(v, 8) / 2.55, Kit.channel(v, 0) / 2.55);
                });
        col("hex3", "三位色扩成六位", "三位色擴成六位", "Short hex to full",
                "把 #abc 补成 #aabbcc。", "把 #abc 補成 #aabbcc。", "Expand #abc into #aabbcc.",
                new Tool.In[]{in("颜色", "顏色", "Colour", "例如 #abc")}, (c, in) -> {
                    String s = Gen.d(in, 0).replace("#", "");
                    if (s.length() != 3) throw new IllegalArgumentException("format");
                    StringBuilder sb = new StringBuilder("#");
                    for (char ch : s.toCharArray()) sb.append(ch).append(ch);
                    return sb.toString().toLowerCase(Locale.ROOT);
                });
        col("alpha", "半透明叠色", "半透明疊色", "Alpha blend",
                "半透明颜色盖在底色上，算最终颜色。", "半透明顏色蓋在底色上，算最終顏色。", "Blend a translucent colour over a background.",
                new Tool.In[]{in("前景色", "前景色", "Foreground", "例如 #16B98C"), in("背景色", "背景色", "Background", "例如 #FFFFFF"),
                        in("不透明度（%）", "不透明度（%）", "Opacity %", "例如 40")},
                (c, in) -> {
                    int f = Kit.color(Gen.d(in, 0)), b = Kit.color(Gen.d(in, 1));
                    double a = Gen.n(in, 2) / 100;
                    if (a < 0 || a > 1) throw new IllegalArgumentException("range");
                    return Kit.hexOf(Kit.rgb(
                            (int) (Kit.channel(f, 16) * a + Kit.channel(b, 16) * (1 - a)),
                            (int) (Kit.channel(f, 8) * a + Kit.channel(b, 8) * (1 - a)),
                            (int) (Kit.channel(f, 0) * a + Kit.channel(b, 0) * (1 - a))));
                });
        col("palette", "随机配色方案", "隨機配色方案", "Random palette",
                "按一个基色生成五个协调的浅色，做卡片背景。", "按一個基色產生五個協調的淺色，做卡片背景。", "Five harmonious tints from one base colour.",
                new Tool.In[]{in("基色", "基色", "Base", "例如 #16B98C")}, (c, in) -> {
                    int v = Kit.color(Gen.d(in, 0));
                    double[] h = Kit.hsl(v);
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < 5; i++) {
                        double l = 0.94 - i * 0.12;
                        sb.append(Kit.hexOf(Kit.fromHsl((h[0] + i * 8) % 360, Math.max(0.2, h[1] * 0.7), Math.min(0.95, Math.max(0.2, l)))));
                        if (i < 4) sb.append('\n');
                    }
                    return sb.toString();
                });
        col("hex2hsl", "HEX 转 HSL", "HEX 轉 HSL", "HEX to HSL",
                "输出色相、饱和度、亮度，调色时好算。", "輸出色相、飽和度、亮度，調色時好算。", "Hue, saturation and lightness.",
                new Tool.In[]{in("颜色", "顏色", "Colour", "例如 #16B98C")}, (c, in) -> {
                    double[] h = Kit.hsl(Kit.color(Gen.d(in, 0)));
                    return String.format(Locale.US, "H %.0f°  S %.0f%%  L %.0f%%", h[0], h[1] * 100, h[2] * 100);
                });
        col("hsl2", "HSL 转 HEX", "HSL 轉 HEX", "HSL to HEX",
                "输入色相、饱和度、亮度，得到颜色。", "輸入色相、飽和度、亮度，得到顏色。", "Hue, saturation and lightness in, hex out.",
                new Tool.In[]{in("色相（0-360）", "色相（0-360）", "Hue", "例如 165"), in("饱和度（%）", "飽和度（%）", "Saturation", "例如 78"),
                        in("亮度（%）", "亮度（%）", "Lightness", "例如 40")},
                (c, in) -> {
                    double h = Gen.n(in, 0), s = Gen.n(in, 1) / 100, l = Gen.n(in, 2) / 100;
                    if (h < 0 || h > 360 || s < 0 || s > 1 || l < 0 || l > 1) throw new IllegalArgumentException("range");
                    return Kit.hexOf(Kit.fromHsl(h, s, l));
                });
        col("luminance", "相对亮度", "相對亮度", "Relative luminance",
                "按 WCAG 公式算颜色的相对亮度。", "按 WCAG 公式算顏色的相對亮度。", "WCAG relative luminance.",
                new Tool.In[]{in("颜色", "顏色", "Colour", "例如 #16B98C")}, (c, in) ->
                        Gen.f(Kit.luminance(Kit.color(Gen.d(in, 0))), 4));
    }
}
