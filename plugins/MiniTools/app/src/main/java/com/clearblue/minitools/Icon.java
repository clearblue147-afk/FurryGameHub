package com.clearblue.minitools;

/**
 * 每个工具的图标字形：按功能关键词挑一个最贴切的符号，匹配不上再退回分类符号。
 * 球色取自分类色，所以「同类同色、同功能同形」，看一个球就知道大概是干什么的。
 */
public final class Icon {

    private Icon() {}

    /** {关键词（小写，命中任一即可）, 字形}，从上往下匹配，先写最具体的。 */
    private static final String[][] RULES = {
            {"md5|sha1|sha256|sha512|digest|哈希|摘要", "#"},
            {"base64", "64"},
            {"base32", "32"},
            {"base58", "58"},
            {"a85|base85|ascii85", "85"},
            {"base62", "62"},
            {"quoted-printable|qp.", "=XX"},
            {"jwt", "JWT"},
            {"uuid", "ID"},
            {"regex|正则", ".*"},
            {"json", "{}"},
            {"yaml", "Y"},
            {"xml|html", "<>"},
            {"csv", ","},
            {"sql", "SQL"},
            {"morse|摩斯", ".-"},
            {"url", "%"},
            {"ua", "UA"},
            {"cookie", "C"},
            {"mime", "M"},
            {"http", "200"},
            {"crc|adler|校验", "✓"},
            {"端口|port", ":"},
            {"子网|掩码|cidr", "/"},
            {"ipv6|ipv4|ip.", "IP"},
            {"mac", "M"},
            {"bmi|体脂|体重|理想体重", "kg"},
            {"心率|心脏", "♥"},
            {"血压", "120"},
            {"饮水|水分|喝水", "水"},
            {"睡眠", "☾"},
            {"步数|步行", "步"},
            {"热量|卡路里|kcal", "卡"},
            {"蛋白", "蛋"},
            {"血糖", "糖"},
            {"体温", "℃"},
            {"配速|跑步|游泳", "km"},
            {"汇率", "¥$"},
            {"利息|复利|房贷|贷款|还款|利率", "%"},
            {"税", "税"},
            {"折扣|打折", "％"},
            {"分账|aa|小费", "½"},
            {"roi|回本|盈亏", "ROI"},
            {"折旧", "↓"},
            {"通胀|购买力", "CPI"},
            {"存款|存钱|定投", "¥"},
            {"时间戳|timestamp", "ts"},
            {"时区|timezone", "TZ"},
            {"星期|周几|weekday", "週"},
            {"星座", "★"},
            {"生肖|干支", "肖"},
            {"闰年", "29"},
            {"工作日", "工"},
            {"季节", "季"},
            {"月相", "☾"},
            {"倒计时|countdown", "⏳"},
            {"年龄|生日", "岁"},
            {"阶乘", "!"},
            {"组合|排列", "C"},
            {"对数|log", "ln"},
            {"平方根|开方|sqrt", "√"},
            {"次方|幂|pow", "^"},
            {"方差|标准差", "σ"},
            {"均值|中位|众数", "μ"},
            {"质数", "p"},
            {"公约|公倍|gcd|lcm", "G"},
            {"斐波那契", "F"},
            {"罗马", "IV"},
            {"三角", "▲"},
            {"矩形|面积|周长", "□"},
            {"圆|球|圆柱|圆锥", "○"},
            {"随机|抽签|骰", "?"},
            {"密码|口令", "***"},
            {"token|短id", "tk"},
            {"对比度", "◐"},
            {"加深|变暗", "−"},
            {"变浅|调亮", "＋"},
            {"互补", "◑"},
            {"混合|叠色|blend", "⊕"},
            {"配色|调色板|palette", "◔"},
            {"cmyk", "C"},
            {"hsl", "H"},
            {"hex|#", "#"},
            {"灰度", "灰"},
            {"色温", "K"},
            {"亮度|luminance", "lx"},
            {"度数|弧度|角度", "°"},
            {"温度|摄氏|华氏", "℃"},
            {"压力|帕|psi", "Pa"},
            {"能量|焦|卡|瓦时", "J"},
            {"功率|瓦|马力", "W"},
            {"电压|伏", "V"},
            {"电流|安", "A"},
            {"电阻|欧", "Ω"},
            {"电容|法", "F"},
            {"电感|亨", "H"},
            {"电荷|库仑", "C"},
            {"光通|流明", "lm"},
            {"照度|lux", "lx"},
            {"辐射|希沃特|戈瑞", "Sv"},
            {"扭矩|牛米", "Nm"},
            {"密度", "ρ"},
            {"黏度|粘度", "η"},
            {"流量", "Q"},
            {"油耗|燃油|加油", "油"},
            {"电费|电耗|充电|电池", "电"},
            {"水费|燃气|煤气", "水"},
            {"房租|租金|合租|分摊", "屋"},
            {"装修|涂料|瓷砖|地板|窗帘|墙纸", "刷"},
            {"空调|风扇|净化器", "风"},
            {"做饭|烹饪|烤箱|面团|米饭|咖啡", "厨"},
            {"宠物|狗|猫|鱼缸", "宠"},
            {"打印|纸张|像素|dpi|分辨率", "打"},
            {"行李|快递|体积重", "箱"},
            {"出行|打车|通勤|停车|过路", "车"},
            {"笔记|记|音量|音符|和弦|bpm", "♪"},
            {"照片|摄影|曝光|景深|焦距", "◉"},
            {"视频|帧率|码率", "▶"},
            {"游戏|抽卡|掉落|经验", "游"},
            {"gpa|学分|成绩|绩点", "A+"},
            {"数据量|字节|kb|mb|gb", "B"},
            {"速度|km/h|mph|节", "→"},
            {"力|牛顿|达因", "N"},
            {"频率|赫兹|hz", "Hz"},
    };

    private static final java.util.HashMap<String, String> CACHE = new java.util.HashMap<String, String>();

    /** 分类兜底字形。 */
    public static String catGlyph(String cat) {
        if (cat.equals("text")) return "T";
        if (cat.equals("code")) return "</>";
        if (cat.equals("calc")) return "±";
        if (cat.equals("base")) return "01";
        if (cat.equals("math")) return "∑";
        if (cat.equals("money")) return "¥";
        if (cat.equals("time")) return "时";
        if (cat.equals("city")) return "城";
        if (cat.equals("zone")) return "TZ";
        if (cat.equals("rand")) return "?";
        if (cat.equals("color")) return "色";
        if (cat.equals("dev")) return "{}";
        if (cat.equals("net")) return "IP";
        if (cat.equals("health")) return "健";
        if (cat.equals("life")) return "家";
        if (cat.equals("music")) return "♪";
        if (cat.equals("u.len")) return "m";
        if (cat.equals("u.mass")) return "kg";
        if (cat.equals("u.area")) return "m²";
        if (cat.equals("u.vol")) return "L";
        if (cat.equals("u.speed")) return "km";
        if (cat.equals("u.temp")) return "℃";
        if (cat.equals("u.press")) return "Pa";
        if (cat.equals("u.energy")) return "J";
        if (cat.equals("u.power")) return "W";
        if (cat.equals("u.data")) return "B";
        if (cat.equals("u.time")) return "s";
        if (cat.equals("u.angle")) return "°";
        if (cat.equals("u.force")) return "N";
        if (cat.equals("u.freq")) return "Hz";
        if (cat.equals("u.illum")) return "lx";
        if (cat.equals("u.rad")) return "Sv";
        if (cat.equals("u.torque")) return "Nm";
        if (cat.equals("u.density")) return "ρ";
        if (cat.equals("u.visc")) return "η";
        if (cat.equals("u.flow")) return "Q";
        if (cat.equals("u.cook")) return "勺";
        if (cat.equals("u.rate")) return "¥$";
        if (cat.equals("u.fuel")) return "油";
        if (cat.equals("u.volt")) return "V";
        if (cat.equals("u.amp")) return "A";
        if (cat.equals("u.ohm")) return "Ω";
        if (cat.equals("u.cap")) return "F";
        if (cat.equals("u.ind")) return "H";
        if (cat.equals("u.charge")) return "C";
        if (cat.equals("u.lum")) return "cd";
        if (cat.equals("u.avel")) return "ω";
        if (cat.equals("u.therm")) return "λ";
        return "•";
    }

    /** 工具字形：先按关键词，再按分类。 */
    public static String glyph(Tool t) {
        String cached = CACHE.get(t.id);
        if (cached != null) return cached;
        String hay = (t.id + " " + t.zh).toLowerCase(java.util.Locale.US);
        String g = null;
        for (String[] rule : RULES) {
            String[] keys = rule[0].split("\\|");
            for (String k : keys) {
                if (hay.contains(k)) { g = rule[1]; break; }
            }
            if (g != null) break;
        }
        if (g == null) g = catGlyph(t.cat);
        CACHE.put(t.id, g);
        return g;
    }

    /** 球的颜色：分类色，再按 id 轻微调整明度，同一类里也有层次。 */
    public static int color(Tool t, Palette p) {
        int base = p.primary;
        for (Tools.Cat c : Tools.CATS) if (c.id.equals(t.cat)) { base = c.tint; break; }
        float[] hsv = new float[3];
        android.graphics.Color.colorToHSV(base, hsv);
        int h = t.id.hashCode();
        hsv[2] = Math.max(0.45f, Math.min(0.95f, hsv[2] + ((Math.abs(h / 7) % 5) - 2) * 0.05f));
        hsv[1] = Math.max(0.30f, hsv[1] - 0.08f);
        return android.graphics.Color.HSVToColor(hsv);
    }
}
