package com.clearblue.minitools;

/**
 * CSS 具名颜色：148 个标准色各做成一个工具，给出 HEX、RGB、HSL、CMYK 与黑白对比度。
 * 数据是 CSS Color Module 的标准表，不需要联网。
 */
final class CssColors {

    private CssColors() {}

    private static final String DATA =
            "aliceblue F0F8FF 爱丽丝蓝 愛麗絲藍\n"
            + "antiquewhite FAEBD7 古董白 古董白\n"
            + "aqua 00FFFF 水蓝 水藍\n"
            + "aquamarine 7FFFD4 碧绿 碧綠\n"
            + "azure F0FFFF 天蓝 天藍\n"
            + "beige F5F5DC 米色 米色\n"
            + "bisque FFE4C4 橘黄 橘黃\n"
            + "black 000000 黑 黑\n"
            + "blanchedalmond FFEBCD 杏仁白 杏仁白\n"
            + "blue 0000FF 蓝 藍\n"
            + "blueviolet 8A2BE2 蓝紫 藍紫\n"
            + "brown A52A2A 棕 棕\n"
            + "burlywood DEB887 硬木色 硬木色\n"
            + "cadetblue 5F9EA0 军校蓝 軍校藍\n"
            + "chartreuse 7FFF00 黄绿 黃綠\n"
            + "chocolate D2691E 巧克力色 巧克力色\n"
            + "coral FF7F50 珊瑚色 珊瑚色\n"
            + "cornflowerblue 6495ED 矢车菊蓝 矢車菊藍\n"
            + "cornsilk FFF8DC 玉米丝色 玉米絲色\n"
            + "crimson DC143C 深红 深紅\n"
            + "cyan 00FFFF 青 青\n"
            + "darkblue 00008B 深蓝 深藍\n"
            + "darkcyan 008B8B 深青 深青\n"
            + "darkgoldenrod B8860B 暗金菊 暗金菊\n"
            + "darkgray A9A9A9 深灰 深灰\n"
            + "darkgreen 006400 深绿 深綠\n"
            + "darkkhaki BDB76B 暗卡其 暗卡其\n"
            + "darkmagenta 8B008B 深洋红 深洋紅\n"
            + "darkolivegreen 556B2F 深橄榄绿 深橄欖綠\n"
            + "darkorange FF8C00 深橙 深橙\n"
            + "darkorchid 9932CC 深兰 深蘭\n"
            + "darkred 8B0000 深红 深紅\n"
            + "darksalmon E9967A 深鲑 深鮭\n"
            + "darkseagreen 8FBC8F 深海绿 深海綠\n"
            + "darkslateblue 483D8B 深石板蓝 深石板藍\n"
            + "darkslategray 2F4F4F 深石板灰 深石板灰\n"
            + "darkturquoise 00CED1 深绿松石 深綠松石\n"
            + "darkviolet 9400D3 深紫罗兰 深紫羅蘭\n"
            + "deeppink FF1493 深粉 深粉\n"
            + "deepskyblue 00BFFF 深天蓝 深天藍\n"
            + "dimgray 696969 暗灰 暗灰\n"
            + "dodgerblue 1E90FF 道奇蓝 道奇藍\n"
            + "firebrick B22222 砖红 磚紅\n"
            + "floralwhite FFFAF0 花白 花白\n"
            + "forestgreen 228B22 森林绿 森林綠\n"
            + "fuchsia FF00FF 洋红 洋紅\n"
            + "gainsboro DCDCDC 庚斯博罗灰 庚斯博羅灰\n"
            + "ghostwhite F8F8FF 幽灵白 幽靈白\n"
            + "gold FFD700 金 金\n"
            + "goldenrod DAA520 金菊 金菊\n"
            + "gray 808080 灰 灰\n"
            + "green 008000 绿 綠\n"
            + "greenyellow ADFF2F 黄绿 黃綠\n"
            + "honeydew F0FFF0 蜜瓜 蜜瓜\n"
            + "hotpink FF69B4 亮粉 亮粉\n"
            + "indianred CD5C5C 印度红 印度紅\n"
            + "indigo 4B0082 靛 靛\n"
            + "ivory FFFFF0 象牙 象牙\n"
            + "khaki F0E68C 卡其 卡其\n"
            + "lavender E6E6FA 薰衣草 薰衣草\n"
            + "lavenderblush FFF0F5 薰衣草粉 薰衣草粉\n"
            + "lawngreen 7CFC00 草坪绿 草坪綠\n"
            + "lemonchiffon FFFACD 柠檬绸 檸檬綢\n"
            + "lightblue ADD8E6 浅蓝 淺藍\n"
            + "lightcoral F08080 浅珊瑚 淺珊瑚\n"
            + "lightcyan E0FFFF 浅青 淺青\n"
            + "lightgoldenrodyellow FAFAD2 浅金菊黄 淺金菊黃\n"
            + "lightgray D3D3D3 浅灰 淺灰\n"
            + "lightgreen 90EE90 浅绿 淺綠\n"
            + "lightpink FFB6C1 浅粉 淺粉\n"
            + "lightsalmon FFA07A 浅鲑 淺鮭\n"
            + "lightseagreen 20B2AA 浅海绿 淺海綠\n"
            + "lightskyblue 87CEFA 浅天蓝 淺天藍\n"
            + "lightslategray 778899 浅石板灰 淺石板灰\n"
            + "lightsteelblue B0C4DE 浅钢蓝 淺鋼藍\n"
            + "lightyellow FFFFE0 浅黄 淺黃\n"
            + "lime 00FF00 柠檬绿 檸檬綠\n"
            + "limegreen 32CD32 柠檬绿 檸檬綠\n"
            + "linen FAF0E6 亚麻 亞麻\n"
            + "magenta FF00FF 洋红 洋紅\n"
            + "maroon 800000 褐红 褐紅\n"
            + "mediumaquamarine 66CDAA 中碧绿 中碧綠\n"
            + "mediumblue 0000CD 中蓝 中藍\n"
            + "mediumorchid BA55D3 中兰 中蘭\n"
            + "mediumpurple 9370DB 中紫 中紫\n"
            + "mediumseagreen 3CB371 中海绿 中海綠\n"
            + "mediumslateblue 7B68EE 中石板蓝 中石板藍\n"
            + "mediumspringgreen 00FA9A 中春绿 中春綠\n"
            + "mediumturquoise 48D1CC 中绿松石 中綠松石\n"
            + "mediumvioletred C71585 中紫红 中紫紅\n"
            + "midnightblue 191970 午夜蓝 午夜藍\n"
            + "mintcream F5FFFA 薄荷奶油 薄荷奶油\n"
            + "mistyrose FFE4E1 雾玫瑰 霧玫瑰\n"
            + "moccasin FFE4B5 莫卡辛 莫卡辛\n"
            + "navajowhite FFDEAD 纳瓦霍白 納瓦霍白\n"
            + "navy 000080 藏青 藏青\n"
            + "oldlace FDF5E6 旧蕾丝 舊蕾絲\n"
            + "olive 808000 橄榄 橄欖\n"
            + "olivedrab 6B8E23 橄榄褐 橄欖褐\n"
            + "orange FFA500 橙 橙\n"
            + "orangered FF4500 橙红 橙紅\n"
            + "orchid DA70D6 兰 蘭\n"
            + "palegoldenrod EEE8AA 浅金菊 淺金菊\n"
            + "palegreen 98FB98 浅绿 淺綠\n"
            + "paleturquoise AFEEEE 浅绿松石 淺綠松石\n"
            + "palevioletred DB7093 浅紫红 淺紫紅\n"
            + "papayawhip FFEFD5 木瓜白 木瓜白\n"
            + "peachpuff FFDAB9 桃色 桃色\n"
            + "peru CD853F 秘鲁色 秘魯色\n"
            + "pink FFC0CB 粉 粉\n"
            + "plum DDA0DD 李紫 李紫\n"
            + "powderblue B0E0E6 粉蓝 粉藍\n"
            + "purple 800080 紫 紫\n"
            + "rebeccapurple 663399 丽贝卡紫 麗貝卡紫\n"
            + "red FF0000 红 紅\n"
            + "rosybrown BC8F8F 玫瑰褐 玫瑰褐\n"
            + "royalblue 4169E1 宝蓝 寶藍\n"
            + "saddlebrown 8B4513 马鞍褐 馬鞍褐\n"
            + "salmon FA8072 鲑 鮭\n"
            + "sandybrown F4A460 沙褐 沙褐\n"
            + "seagreen 2E8B57 海绿 海綠\n"
            + "seashell FFF5EE 海贝 海貝\n"
            + "sienna A0522D 赭 赭\n"
            + "silver C0C0C0 银 銀\n"
            + "skyblue 87CEEB 天蓝 天藍\n"
            + "slateblue 6A5ACD 石板蓝 石板藍\n"
            + "slategray 708090 石板灰 石板灰\n"
            + "snow FFFAFA 雪 雪\n"
            + "springgreen 00FF7F 春绿 春綠\n"
            + "steelblue 4682B4 钢蓝 鋼藍\n"
            + "tan D2B48C 晒褐 曬褐\n"
            + "teal 008080 青 青\n"
            + "thistle D8BFD8 蓟 薊\n"
            + "tomato FF6347 番茄 番茄\n"
            + "turquoise 40E0D0 绿松石 綠松石\n"
            + "violet EE82EE 紫罗兰 紫羅蘭\n"
            + "wheat F5DEB3 麦色 麥色\n"
            + "white FFFFFF 白 白\n"
            + "whitesmoke F5F5F5 烟白 煙白\n"
            + "yellow FFFF00 黄 黃\n"
            + "yellowgreen 9ACD32 黄绿 黃綠";

    private static double wcag(int a, int b) {
        double la = Kit.luminance(a), lb = Kit.luminance(b);
        double hi = Math.max(la, lb), lo = Math.min(la, lb);
        return (hi + 0.05) / (lo + 0.05);
    }

    static void addAll() {
        String[] lines = DATA.split("\n");
        for (String line : lines) {
            final String[] f = line.trim().split(" ");
            if (f.length < 4) continue;
            final String name = f[0];
            final int hex = (int) Long.parseLong(f[1], 16);
            final int r = (hex >> 16) & 0xFF, g = (hex >> 8) & 0xFF, b = hex & 0xFF;
            Tools.add(new Tool("cn." + name, "color",
                    f[2], f[3], "CSS " + name,
                    "CSS 具名颜色 " + name + "：给出 HEX、RGB、HSL、CMYK 和黑白对比度。",
                    "CSS 具名顏色 " + name + "：給出 HEX、RGB、HSL、CMYK 和黑白對比度。",
                    "The CSS named colour " + name + ": HEX, RGB, HSL, CMYK, contrast on black and white.",
                    new Tool.In[]{new Tool.In("留空即可", "留空即可", "Leave empty",
                            "这个工具不需要输入", "這個工具不需要輸入", "No input needed", false)},
                    (c, in) -> {
                        StringBuilder sb = new StringBuilder();
                        sb.append("HEX  #").append(String.format("%02X%02X%02X", r, g, b)).append('\n');
                        sb.append("RGB  rgb(").append(r).append(", ").append(g).append(", ").append(b).append(")\n");
                        float[] hsl = new float[3];
                        android.graphics.Color.RGBToHSV(r, g, b, hsl);
                        sb.append("HSL  ").append(Math.round(hsl[0])).append("°, ")
                                .append(Math.round(hsl[1] * 100)).append("%, ")
                                .append(Math.round(hsl[2] * 100)).append("%\n");
                        double k = 1 - Math.max(r, Math.max(g, b)) / 255.0;
                        double den = 1 - k;
                        if (den <= 0) den = 1;
                        double cy = (1 - r / 255.0 - k) / den;
                        double mg = (1 - g / 255.0 - k) / den;
                        double yl = (1 - b / 255.0 - k) / den;
                        sb.append("CMYK ").append(Math.round(cy * 100)).append("%, ")
                                .append(Math.round(mg * 100)).append("%, ")
                                .append(Math.round(yl * 100)).append("%, ")
                                .append(Math.round(k * 100)).append("%\n");
                        int color = Kit.rgb(r, g, b);
                        sb.append(L.t(c, "黑底对比度 ", "黑底對比度 ", "On black  "))
                                .append(Gen.f(wcag(color, 0x000000), 2)).append(":1\n");
                        sb.append(L.t(c, "白底对比度 ", "白底對比度 ", "On white  "))
                                .append(Gen.f(wcag(color, 0xFFFFFF), 2)).append(":1");
                        return sb.toString();
                    }, true));
        }
    }
}
