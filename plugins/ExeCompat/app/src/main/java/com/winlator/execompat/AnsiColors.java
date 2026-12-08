package com.winlator.execompat;

import android.graphics.Color;
import android.text.SpannableStringBuilder;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.graphics.Typeface;

/**
 * 终端 ANSI 解析：把 apt / gcc / curl 输出里的颜色真正显示出来。
 *
 * 支持的序列：
 * - 0 重置、1 加粗、2 变暗、22 取消加粗
 * - 30–37 前景、39 默认前景、90–97 高亮前景
 * - 40–47 / 100–107 背景（转成前景色的浅底不现实，这里直接忽略背景，只保留文字色）
 * - 38;5;n（256 色）与 38;2;r;g;b（真彩）
 *
 * 纸白背景上直接显示亮黄/亮白会看不清，所以配色统一换成“深色版”。
 */
public final class AnsiColors {

    private AnsiColors() {}

    private static final int[] FG = {
            0xFF3A3A3A, // 30 黑
            0xFFC0392B, // 31 红
            0xFF1E8449, // 32 绿
            0xFFB7791F, // 33 黄
            0xFF1F5FA8, // 34 蓝
            0xFF7D3C98, // 35 紫
            0xFF117A65, // 36 青
            0xFF5A6B66, // 37 白（浅底改灰）
    };

    private static final int[] FG_BRIGHT = {
            0xFF6B7B76, // 90
            0xFFE74C3C, // 91
            0xFF16B98C, // 92
            0xFFD68910, // 93
            0xFF2E86C1, // 94
            0xFFAF7AC5, // 95
            0xFF20B2AA, // 96
            0xFF0B1A16, // 97
    };

    /** 把带 ANSI 的一段文本追加到 sb，按 defaultColor 作为默认颜色。 */
    public static void append(SpannableStringBuilder sb, String text, int defaultColor, boolean bold) {
        if (text == null || text.isEmpty()) return;
        int color = defaultColor;
        boolean isBold = bold;
        int i = 0;
        int plainStart = 0;

        while (i < text.length()) {
            char c = text.charAt(i);
            if (c == 0x1B && i + 1 < text.length() && text.charAt(i + 1) == '[') {
                // 先落盘普通片段
                if (i > plainStart) push(sb, text.substring(plainStart, i), color, isBold);
                int j = i + 2;
                while (j < text.length()) {
                    char d = text.charAt(j);
                    if ((d >= '0' && d <= '9') || d == ';' || d == '?') j++;
                    else break;
                }
                String params = text.substring(i + 2, j);
                if (j < text.length()) {
                    char cmd = text.charAt(j);
                    if (cmd == 'm') {
                        Object[] r = applySgr(params, color, isBold);
                        color = (Integer) r[0];
                        isBold = (Boolean) r[1];
                        j++;
                    } else {
                        // 非 SGR（光标移动、清屏等）直接吞掉
                        j++;
                    }
                }
                i = j;
                plainStart = i;
                continue;
            }
            i++;
        }
        if (plainStart < text.length()) push(sb, text.substring(plainStart), color, isBold);
    }

    private static void push(SpannableStringBuilder sb, String s, int color, boolean bold) {
        if (s.isEmpty()) return;
        int start = sb.length();
        sb.append(s);
        sb.setSpan(new ForegroundColorSpan(color), start, sb.length(), SpannableStringBuilder.SPAN_EXCLUSIVE_EXCLUSIVE);
        if (bold) {
            sb.setSpan(new StyleSpan(Typeface.BOLD), start, sb.length(), SpannableStringBuilder.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }

    private static Object[] applySgr(String params, int color, boolean bold) {
        if (params.isEmpty()) return new Object[]{0xFF0B1A16, false};
        String[] parts = params.split(";");
        int k = 0;
        while (k < parts.length) {
            String p = parts[k];
            int n;
            try { n = p.isEmpty() ? 0 : Integer.parseInt(p); } catch (Exception e) { n = 0; }
            if (n == 0) { color = 0xFF0B1A16; bold = false; }
            else if (n == 1) bold = true;
            else if (n == 2) bold = false;
            else if (n == 22) bold = false;
            else if (n >= 30 && n <= 37) color = FG[n - 30];
            else if (n == 39) color = 0xFF0B1A16;
            else if (n >= 90 && n <= 97) color = FG_BRIGHT[n - 90];
            else if (n == 38) {
                if (k + 2 < parts.length && parts[k + 1].equals("5")) {
                    int idx = parseInt(parts[k + 2], 0);
                    color = xterm256(idx);
                    k += 2;
                } else if (k + 4 < parts.length && parts[k + 1].equals("2")) {
                    int r = parseInt(parts[k + 2], 0), g = parseInt(parts[k + 3], 0), b = parseInt(parts[k + 4], 0);
                    color = darker(Color.rgb(clamp(r), clamp(g), clamp(b)));
                    k += 4;
                }
            } else if (n >= 40 && n <= 47) {
                // 背景色忽略
            }
            k++;
        }
        return new Object[]{color, bold};
    }

    private static int parseInt(String s, int def) {
        try { return Integer.parseInt(s.trim()); } catch (Exception e) { return def; }
    }

    private static int clamp(int v) { return v < 0 ? 0 : Math.min(v, 255); }

    /** 真彩在纸白底上压暗一点，保证可读。 */
    private static int darker(int c) {
        int r = (int) (Color.red(c) * 0.72f);
        int g = (int) (Color.green(c) * 0.72f);
        int b = (int) (Color.blue(c) * 0.72f);
        return Color.rgb(r, g, b);
    }

    private static int xterm256(int idx) {
        if (idx < 0) idx = 0;
        if (idx < 8) return FG[idx];
        if (idx < 16) return FG_BRIGHT[idx - 8];
        if (idx < 232) {
            int v = idx - 16;
            int r = v / 36, g = (v % 36) / 6, b = v % 6;
            int[] steps = {0, 95, 135, 175, 215, 255};
            return darker(Color.rgb(steps[r], steps[g], steps[b]));
        }
        int gray = 8 + (idx - 232) * 10;
        return Color.rgb(gray, gray, gray);
    }

    /** 给没有 ANSI 的普通输出做语义上色：失败红、下载/安装绿、警告黄。 */
    public static int semanticColor(String line, int fallback) {
        if (line == null) return fallback;
        String l = line.toLowerCase(java.util.Locale.US);
        if (l.contains("失败") || l.contains("错误") || l.contains("无法") || l.contains("不能")
                || l.contains("error") || l.contains("failed") || l.contains("cannot")
                || l.contains("not found") || l.contains("permission denied") || l.contains("e: ")) {
            return 0xFFC0392B;
        }
        if (l.contains("警告") || l.contains("warning") || l.contains("w: ") || l.contains("弃用")) {
            return 0xFFB7791F;
        }
        if (l.contains("下载") || l.contains("获取") || l.contains("正在解压") || l.contains("正在设置")
                || l.contains("installing") || l.contains("get:") || l.contains("fetch")
                || l.contains("reading package") || l.contains("命中") || l.contains("hit:")) {
            return 0xFF117A65;
        }
        if (l.startsWith("root@furry")) return 0xFF0F5F4A;
        return fallback;
    }
}
