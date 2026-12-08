package com.clearblue.minitools;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** 小工具共用的计算与格式化函数。 */
public final class Kit {
    private Kit() {}

    // ---------- 数字 ----------

    public static double num(String s) {
        String t = s == null ? "" : s.trim().replace(",", "").replace("，", "");
        if (t.length() == 0) throw new IllegalArgumentException("empty");
        return Double.parseDouble(t);
    }

    /** 去掉多余的小数 0，最多保留 8 位。 */
    public static String fmt(double v) {
        if (Double.isNaN(v) || Double.isInfinite(v)) return "—";
        BigDecimal b = new BigDecimal(v).setScale(8, RoundingMode.HALF_UP).stripTrailingZeros();
        String s = b.toPlainString();
        return s.contains(".") || s.length() < 16 ? s : s;
    }

    public static String fmt(double v, int scale) {
        if (Double.isNaN(v) || Double.isInfinite(v)) return "—";
        return new BigDecimal(v).setScale(scale, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    public static String money(double v) {
        return String.format(Locale.US, "%,.2f", v);
    }

    // ---------- 编码 ----------

    public static String hex(byte[] data) {
        StringBuilder sb = new StringBuilder();
        for (byte b : data) sb.append(String.format(Locale.US, "%02x", b & 0xFF));
        return sb.toString();
    }

    public static byte[] unhex(String s) {
        String t = s.replaceAll("[^0-9a-fA-F]", "");
        if (t.length() % 2 != 0) throw new IllegalArgumentException("hex");
        byte[] out = new byte[t.length() / 2];
        for (int i = 0; i < out.length; i++)
            out[i] = (byte) Integer.parseInt(t.substring(i * 2, i * 2 + 2), 16);
        return out;
    }

    public static String digest(String algo, String text) {
        try {
            MessageDigest md = MessageDigest.getInstance(algo);
            return hex(md.digest(text.getBytes("UTF-8")));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    // ---------- 颜色 ----------

    public static int color(String s) {
        String t = s.trim();
        if (t.startsWith("#")) t = t.substring(1);
        if (t.length() == 3) t = "" + t.charAt(0) + t.charAt(0) + t.charAt(1) + t.charAt(1) + t.charAt(2) + t.charAt(2);
        if (t.length() == 8) t = t.substring(2);
        if (t.length() != 6) throw new IllegalArgumentException("color");
        return (int) (0xFF000000L | Long.parseLong(t, 16));
    }

    public static String hexOf(int color) {
        return String.format(Locale.US, "#%06X", color & 0xFFFFFF);
    }

    public static int clamp(int v) {
        return v < 0 ? 0 : v > 255 ? 255 : v;
    }

    /** shift 直接传 16 / 8 / 0，分别取红、绿、蓝。 */
    public static int channel(int color, int shift) {
        return (color >> shift) & 0xFF;
    }

    public static int rgb(int r, int g, int b) {
        return 0xFF000000 | (clamp(r) << 16) | (clamp(g) << 8) | clamp(b);
    }

    public static double[] hsl(int color) {
        double r = channel(color, 16) / 255.0, g = channel(color, 8) / 255.0, b = channel(color, 0) / 255.0;
        double max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b));
        double l = (max + min) / 2, h = 0, s = 0;
        if (max != min) {
            double d = max - min;
            s = l > 0.5 ? d / (2 - max - min) : d / (max + min);
            if (max == r) h = (g - b) / d + (g < b ? 6 : 0);
            else if (max == g) h = (b - r) / d + 2;
            else h = (r - g) / d + 4;
            h /= 6;
        }
        return new double[]{h * 360, s * 100, l * 100};
    }

    public static int fromHsl(double h, double s, double l) {
        h = ((h % 360) + 360) % 360 / 360.0;
        s = Math.max(0, Math.min(100, s)) / 100.0;
        l = Math.max(0, Math.min(100, l)) / 100.0;
        double r, g, b;
        if (s == 0) {
            r = g = b = l;
        } else {
            double q = l < 0.5 ? l * (1 + s) : l + s - l * s;
            double p = 2 * l - q;
            r = hue(p, q, h + 1.0 / 3);
            g = hue(p, q, h);
            b = hue(p, q, h - 1.0 / 3);
        }
        return rgb((int) Math.round(r * 255), (int) Math.round(g * 255), (int) Math.round(b * 255));
    }

    private static double hue(double p, double q, double t) {
        if (t < 0) t += 1;
        if (t > 1) t -= 1;
        if (t < 1.0 / 6) return p + (q - p) * 6 * t;
        if (t < 1.0 / 2) return q;
        if (t < 2.0 / 3) return p + (q - p) * (2.0 / 3 - t) * 6;
        return p;
    }

    public static double luminance(int color) {
        double r = channel(color, 16) / 255.0, g = channel(color, 8) / 255.0, b = channel(color, 0) / 255.0;
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    // ---------- 表达式 ----------

    /** 支持 + - * / % ^ 括号、百分号后缀和 sqrt/abs/log/ln/sin/cos/tan 的简单四则计算器。 */
    public static double eval(String src) {
        final String s = src.replace("×", "*").replace("÷", "/").replace("（", "(").replace("）", ")")
                .replace(" ", "").replace("\n", "");
        final int[] p = {0};
        double v = expr(s, p);
        if (p[0] < s.length()) throw new IllegalArgumentException("syntax");
        return v;
    }

    private static double expr(String s, int[] p) {
        double v = term(s, p);
        while (p[0] < s.length()) {
            char c = s.charAt(p[0]);
            if (c == '+') { p[0]++; v += term(s, p); }
            else if (c == '-') { p[0]++; v -= term(s, p); }
            else break;
        }
        return v;
    }

    private static double term(String s, int[] p) {
        double v = power(s, p);
        while (p[0] < s.length()) {
            char c = s.charAt(p[0]);
            if (c == '*') { p[0]++; v *= power(s, p); }
            else if (c == '/') { p[0]++; v /= power(s, p); }
            else if (c == '%') { p[0]++; v %= power(s, p); }
            else break;
        }
        return v;
    }

    private static double power(String s, int[] p) {
        double v = unary(s, p);
        if (p[0] < s.length() && s.charAt(p[0]) == '^') {
            p[0]++;
            v = Math.pow(v, power(s, p));
        }
        return v;
    }

    private static double unary(String s, int[] p) {
        if (p[0] < s.length() && s.charAt(p[0]) == '-') { p[0]++; return -unary(s, p); }
        if (p[0] < s.length() && s.charAt(p[0]) == '+') { p[0]++; return unary(s, p); }
        return atom(s, p);
    }

    private static double atom(String s, int[] p) {
        if (p[0] >= s.length()) throw new IllegalArgumentException("syntax");
        char c = s.charAt(p[0]);
        if (c == '(') {
            p[0]++;
            double v = expr(s, p);
            if (p[0] < s.length() && s.charAt(p[0]) == ')') p[0]++;
            return v;
        }
        if (Character.isLetter(c)) {
            int st = p[0];
            while (p[0] < s.length() && Character.isLetter(s.charAt(p[0]))) p[0]++;
            String fn = s.substring(st, p[0]).toLowerCase(Locale.US);
            if (fn.equals("pi")) return Math.PI;
            if (fn.equals("e")) return Math.E;
            if (p[0] < s.length() && s.charAt(p[0]) == '(') {
                p[0]++;
                double v = expr(s, p);
                if (p[0] < s.length() && s.charAt(p[0]) == ')') p[0]++;
                switch (fn) {
                    case "sqrt": return Math.sqrt(v);
                    case "abs": return Math.abs(v);
                    case "log": return Math.log10(v);
                    case "ln": return Math.log(v);
                    case "sin": return Math.sin(Math.toRadians(v));
                    case "cos": return Math.cos(Math.toRadians(v));
                    case "tan": return Math.tan(Math.toRadians(v));
                    default: throw new IllegalArgumentException("fn");
                }
            }
            throw new IllegalArgumentException("name");
        }
        int st = p[0];
        while (p[0] < s.length() && (Character.isDigit(s.charAt(p[0])) || s.charAt(p[0]) == '.')) p[0]++;
        if (st == p[0]) throw new IllegalArgumentException("syntax");
        double v = Double.parseDouble(s.substring(st, p[0]));
        if (p[0] < s.length() && s.charAt(p[0]) == '%') { p[0]++; v /= 100; }
        return v;
    }

    // ---------- JSON ----------

    public static String jsonPretty(String src) {
        StringBuilder out = new StringBuilder();
        int depth = 0;
        boolean inStr = false, esc = false;
        for (int i = 0; i < src.length(); i++) {
            char c = src.charAt(i);
            if (inStr) {
                out.append(c);
                if (esc) esc = false;
                else if (c == '\\') esc = true;
                else if (c == '"') inStr = false;
                continue;
            }
            switch (c) {
                case '"': inStr = true; out.append(c); break;
                case '{': case '[':
                    out.append(c).append('\n');
                    depth++;
                    indent(out, depth);
                    break;
                case '}': case ']':
                    out.append('\n');
                    depth = Math.max(0, depth - 1);
                    indent(out, depth);
                    out.append(c);
                    break;
                case ',':
                    out.append(c).append('\n');
                    indent(out, depth);
                    break;
                case ':':
                    out.append(": ");
                    break;
                case ' ': case '\n': case '\r': case '\t':
                    break;
                default:
                    out.append(c);
            }
        }
        return out.toString();
    }

    private static void indent(StringBuilder sb, int depth) {
        for (int i = 0; i < depth; i++) sb.append("  ");
    }

    public static String jsonMinify(String src) {
        StringBuilder out = new StringBuilder();
        boolean inStr = false, esc = false;
        for (int i = 0; i < src.length(); i++) {
            char c = src.charAt(i);
            if (inStr) {
                out.append(c);
                if (esc) esc = false;
                else if (c == '\\') esc = true;
                else if (c == '"') inStr = false;
                continue;
            }
            if (c == '"') { inStr = true; out.append(c); }
            else if (c != ' ' && c != '\n' && c != '\r' && c != '\t') out.append(c);
        }
        return out.toString();
    }

    // ---------- 日期 ----------

    public static Date parse(long ms) {
        return new Date(ms);
    }

    public static String date(long ms, String pattern) {
        return new SimpleDateFormat(pattern, Locale.US).format(new Date(ms));
    }

    public static long parseDate(String s, String pattern) {
        try {
            Date d = new SimpleDateFormat(pattern, Locale.US).parse(s.trim());
            if (d == null) throw new IllegalArgumentException("date");
            return d.getTime();
        } catch (java.text.ParseException e) {
            throw new IllegalArgumentException("date");
        }
    }

    /** 尽量宽松地解析 2026-12-06 / 2026/12/6 / 2026.12.06 这类日期。 */
    public static long flexibleDate(String s) {
        String t = s.trim().replace('/', '-').replace('.', '-').replace("年", "-").replace("月", "-").replace("日", "");
        String[] p = t.split("-");
        if (p.length == 3) {
            int y = Integer.parseInt(p[0].trim());
            int m = Integer.parseInt(p[1].trim());
            int d = Integer.parseInt(p[2].trim());
            java.util.Calendar c = java.util.Calendar.getInstance();
            c.clear();
            c.set(y, m - 1, d, 0, 0, 0);
            return c.getTimeInMillis();
        }
        throw new IllegalArgumentException("date");
    }

    public static String[] splitLines(String s) {
        return s.replace("\r\n", "\n").replace('\r', '\n').split("\n", -1);
    }

    public static String join(List<String> list, String sep) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append(sep);
            sb.append(list.get(i));
        }
        return sb.toString();
    }

    public static List<String> lines(String s) {
        List<String> out = new ArrayList<>();
        for (String x : splitLines(s)) out.add(x);
        return out;
    }

    /** 把任意字符串处理过程中的异常折成提示文字。 */
    public static String safe(Tool.Fn fn, android.content.Context c, String[] in) {
        try {
            return fn.run(c, in);
        } catch (NumberFormatException e) {
            return L.t(c, "请输入数字。", "請輸入數字。", "Please enter a number.");
        } catch (org.json.JSONException e) {
            return L.t(c, "JSON 格式有问题，检查括号和引号。", "JSON 格式有問題，檢查括號和引號。", "That JSON does not parse; check brackets and quotes.");
        } catch (java.net.MalformedURLException e) {
            return L.t(c, "网址格式不对，记得带上 https://。", "網址格式不對，記得帶上 https://。", "Bad URL; include https://.");
        } catch (IllegalArgumentException e) {
            String k = e.getMessage();
            if ("hex".equals(k)) return L.t(c, "不是有效的十六进制。", "不是有效的十六進位。", "Not valid hexadecimal.");
            if ("color".equals(k)) return L.t(c, "颜色格式应为 #RRGGBB。", "顏色格式應為 #RRGGBB。", "Use a #RRGGBB color.");
            if ("date".equals(k)) return L.t(c, "日期格式应为 2026-12-06 这种。", "日期格式應為 2026-12-06 這種。", "Use a date like 2026-12-06.");
            if ("syntax".equals(k) || "fn".equals(k) || "name".equals(k))
                return L.t(c, "表达式看不懂，检查括号和运算符。", "表達式看不懂，檢查括號和運算子。", "Cannot parse the expression; check brackets and operators.");
            if ("empty".equals(k)) return L.t(c, "输入不能为空。", "輸入不能為空。", "Input is empty.");
            if ("morse".equals(k)) return L.t(c, "不像摩斯电码，用空格分词、/ 分单词。", "不像摩斯電碼，用空白分詞、/ 分單詞。", "Not Morse; separate letters by spaces and words by /.");
            if ("oct".equals(k)) return L.t(c, "不是有效的八进制。", "不是有效的八進位。", "Not valid octal.");
            return L.t(c, "输入有问题：" , "輸入有問題：", "Invalid input: ") + k;
        } catch (Throwable e) {
            return L.t(c, "计算出错：", "計算出錯：", "Calculation failed: ") + e.getClass().getSimpleName();
        }
    }
}
