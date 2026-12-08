package com.clearblue.minitools;

import java.util.Calendar;
import java.util.Locale;

/** 几何计算 32 个、补充数学 40 个、日期补充 20 个，共 92 个。 */
final class More2 {

    private More2() {}

    private interface F {
        double[] calc(double[] p) throws Exception;
    }

    private static Tool.In in(String zh, String tw, String en) {
        return new Tool.In(zh, tw, en, "输入数字", "輸入數字", "A number", false);
    }

    private static void shape(String key, String zh, String tw, String en,
                              Tool.In[] ins, String[] ozh, String[] otw, String[] oen, final F f) {
        for (int k = 0; k < ozh.length; k++) {
            final int idx = k;
            Tools.add(new Tool("geo." + key + "." + k, "math",
                    zh + "·" + ozh[k], tw + "·" + otw[k], en + " " + oen[k],
                    "按输入的尺寸算" + zh + "的" + ozh[k] + "。", "按輸入的尺寸算" + tw + "的" + otw[k] + "。",
                    "Compute the " + oen[k].toLowerCase(Locale.US) + " of a " + en.toLowerCase(Locale.US) + ".",
                    ins, (c, in) -> {
                        double[] p = new double[in.length];
                        for (int i = 0; i < in.length; i++) p[i] = Gen.n(in, i);
                        double[] r = f.calc(p);
                        if (Double.isNaN(r[idx]) || r[idx] <= 0) throw new IllegalArgumentException("size");
                        return Gen.f(r[idx]);
                    }, false));
        }
    }

    static void addAll() {
        String[] a2zh = {"面积", "周长"}, a2tw = {"面積", "周長"}, a2en = {"area", "perimeter"};
        String[] a3zh = {"体积", "表面积"}, a3tw = {"體積", "表面積"}, a3en = {"volume", "surface area"};

        shape("square", "正方形", "正方形", "Square",
                new Tool.In[]{in("边长", "邊長", "Side")}, a2zh, a2tw, a2en,
                p -> new double[]{p[0] * p[0], 4 * p[0]});
        shape("rect", "长方形", "長方形", "Rectangle",
                new Tool.In[]{in("长", "長", "Length"), in("宽", "寬", "Width")}, a2zh, a2tw, a2en,
                p -> new double[]{p[0] * p[1], 2 * (p[0] + p[1])});
        shape("circle", "圆", "圓", "Circle",
                new Tool.In[]{in("半径", "半徑", "Radius")}, a2zh, a2tw, a2en,
                p -> new double[]{Math.PI * p[0] * p[0], 2 * Math.PI * p[0]});
        shape("triangle", "三角形", "三角形", "Triangle",
                new Tool.In[]{in("边 a", "邊 a", "Side a"), in("边 b", "邊 b", "Side b"), in("边 c", "邊 c", "Side c")},
                a2zh, a2tw, a2en, p -> {
                    double s = (p[0] + p[1] + p[2]) / 2;
                    double ar = Math.sqrt(Math.max(0, s * (s - p[0]) * (s - p[1]) * (s - p[2])));
                    return new double[]{ar, p[0] + p[1] + p[2]};
                });
        shape("trapezoid", "梯形", "梯形", "Trapezoid",
                new Tool.In[]{in("上底", "上底", "Top side"), in("下底", "下底", "Bottom side"), in("高", "高", "Height"), in("腰", "腰", "Leg")},
                a2zh, a2tw, a2en, p -> new double[]{(p[0] + p[1]) / 2 * p[2], p[0] + p[1] + 2 * p[3]});
        shape("parallelogram", "平行四边形", "平行四邊形", "Parallelogram",
                new Tool.In[]{in("底", "底", "Base"), in("高", "高", "Height"), in("斜边", "斜邊", "Slant side")},
                a2zh, a2tw, a2en, p -> new double[]{p[0] * p[1], 2 * (p[0] + p[2])});
        shape("rhombus", "菱形", "菱形", "Rhombus",
                new Tool.In[]{in("对角线 1", "對角線 1", "Diagonal 1"), in("对角线 2", "對角線 2", "Diagonal 2")},
                a2zh, a2tw, a2en, p -> new double[]{p[0] * p[1] / 2,
                        4 * Math.hypot(p[0] / 2, p[1] / 2)});
        shape("sector", "扇形", "扇形", "Sector",
                new Tool.In[]{in("半径", "半徑", "Radius"), in("圆心角（度）", "圓心角（度）", "Angle in degrees")},
                new String[]{"面积", "弧长"}, new String[]{"面積", "弧長"}, new String[]{"area", "arc length"},
                p -> new double[]{Math.PI * p[0] * p[0] * p[1] / 360, 2 * Math.PI * p[0] * p[1] / 360});
        shape("ellipse", "椭圆", "橢圓", "Ellipse",
                new Tool.In[]{in("长半轴", "長半軸", "Semi-major"), in("短半轴", "短半軸", "Semi-minor")},
                a2zh, a2tw, a2en, p -> {
                    double a = p[0], b = p[1];
                    double h = Math.pow(a - b, 2) / Math.pow(a + b, 2);
                    return new double[]{Math.PI * a * b, Math.PI * (a + b) * (1 + 3 * h / (10 + Math.sqrt(4 - 3 * h)))};
                });
        shape("polygon", "正多边形", "正多邊形", "Regular polygon",
                new Tool.In[]{in("边数", "邊數", "Sides"), in("边长", "邊長", "Side")},
                a2zh, a2tw, a2en, p -> {
                    double n = p[0];
                    if (n < 3 || n > 100) throw new IllegalArgumentException("sides");
                    return new double[]{n * p[1] * p[1] / (4 * Math.tan(Math.PI / n)), n * p[1]};
                });
        shape("sphere", "球", "球", "Sphere",
                new Tool.In[]{in("半径", "半徑", "Radius")}, a3zh, a3tw, a3en,
                p -> new double[]{4.0 / 3 * Math.PI * Math.pow(p[0], 3), 4 * Math.PI * p[0] * p[0]});
        shape("cylinder", "圆柱", "圓柱", "Cylinder",
                new Tool.In[]{in("半径", "半徑", "Radius"), in("高", "高", "Height")}, a3zh, a3tw, a3en,
                p -> new double[]{Math.PI * p[0] * p[0] * p[1], 2 * Math.PI * p[0] * (p[0] + p[1])});
        shape("cone", "圆锥", "圓錐", "Cone",
                new Tool.In[]{in("半径", "半徑", "Radius"), in("高", "高", "Height")}, a3zh, a3tw, a3en,
                p -> {
                    double l = Math.hypot(p[0], p[1]);
                    return new double[]{Math.PI * p[0] * p[0] * p[1] / 3, Math.PI * p[0] * (p[0] + l)};
                });
        shape("box", "长方体", "長方體", "Cuboid",
                new Tool.In[]{in("长", "長", "Length"), in("宽", "寬", "Width"), in("高", "高", "Height")},
                a3zh, a3tw, a3en,
                p -> new double[]{p[0] * p[1] * p[2], 2 * (p[0] * p[1] + p[1] * p[2] + p[2] * p[0])});
        shape("cube", "正方体", "正方體", "Cube",
                new Tool.In[]{in("边长", "邊長", "Side")}, a3zh, a3tw, a3en,
                p -> new double[]{Math.pow(p[0], 3), 6 * p[0] * p[0]});
        shape("frustum", "圆台", "圓台", "Frustum",
                new Tool.In[]{in("上半径", "上半徑", "Top radius"), in("下半径", "下半徑", "Bottom radius"), in("高", "高", "Height")},
                a3zh, a3tw, a3en, p -> {
                    double l = Math.hypot(p[1] - p[0], p[2]);
                    return new double[]{
                            Math.PI * p[2] / 3 * (p[0] * p[0] + p[0] * p[1] + p[1] * p[1]),
                            Math.PI * ((p[0] + p[1]) * l + p[0] * p[0] + p[1] * p[1])};
                });

        // ---------------- 补充数学 40 ----------------
        math();
    }

    private static void m(String id, String zh, String tw, String en, String dzh, String dtw, String den,
                          Tool.In[] ins, Tool.Fn fn) {
        Tools.add(new Tool("mx." + id, "math", zh, tw, en, dzh, dtw, den, ins, fn, false));
    }

    private static void math() {
        m("fact", "阶乘", "階乘", "Factorial",
                "n 的阶乘，最大 170，再大就溢出了。", "n 的階乘，最大 170，再大就溢出了。",
                "n factorial, up to 170 before it overflows.", new Tool.In[]{in("n", "n", "n")}, (c, in) -> {
                    int n = (int) Gen.n(in, 0);
                    if (n < 0 || n > 170) throw new IllegalArgumentException("range");
                    double r = 1;
                    for (int i = 2; i <= n; i++) r *= i;
                    return Gen.f(r);
                });
        m("comb", "组合数 C(n,k)", "組合數 C(n,k)", "Combinations",
                "从 n 个里取 k 个有多少种，顺序无关。", "從 n 個裡取 k 個有多少種，順序無關。",
                "How many unordered ways to pick k of n.", new Tool.In[]{in("n", "n", "n"), in("k", "k", "k")}, (c, in) -> {
                    long n = (long) Gen.n(in, 0), k = (long) Gen.n(in, 1);
                    if (n < 0 || k < 0 || k > n || n > 1000) throw new IllegalArgumentException("range");
                    double r = 1;
                    for (long i = 1; i <= k; i++) r = r * (n - k + i) / i;
                    return Gen.f(Math.round(r));
                });
        m("perm", "排列数 P(n,k)", "排列數 P(n,k)", "Permutations",
                "从 n 个里取 k 个排成一列，顺序有关。", "從 n 個裡取 k 個排成一列，順序有關。",
                "Ordered arrangements of k items chosen from n.", new Tool.In[]{in("n", "n", "n"), in("k", "k", "k")}, (c, in) -> {
                    long n = (long) Gen.n(in, 0), k = (long) Gen.n(in, 1);
                    if (n < 0 || k < 0 || k > n || n > 170) throw new IllegalArgumentException("range");
                    double r = 1;
                    for (long i = 0; i < k; i++) r *= (n - i);
                    return Gen.f(r);
                });
        m("gcd", "最大公约数", "最大公因數", "Greatest common divisor",
                "两个整数的最大公约数。", "兩個整數的最大公因數。",
                "GCD of two integers.", new Tool.In[]{in("a", "a", "a"), in("b", "b", "b")}, (c, in) -> {
                    long a = Math.abs((long) Gen.n(in, 0)), b = Math.abs((long) Gen.n(in, 1));
                    while (b != 0) { long t = a % b; a = b; b = t; }
                    return String.valueOf(a);
                });
        m("lcm", "最小公倍数", "最小公倍數", "Least common multiple",
                "两个整数的最小公倍数。", "兩個整數的最小公倍數。",
                "LCM of two integers.", new Tool.In[]{in("a", "a", "a"), in("b", "b", "b")}, (c, in) -> {
                    long a = Math.abs((long) Gen.n(in, 0)), b = Math.abs((long) Gen.n(in, 1));
                    if (a == 0 || b == 0) return "0";
                    long x = a, y = b;
                    while (y != 0) { long t = x % y; x = y; y = t; }
                    return String.valueOf(a / x * b);
                });
        m("prime", "是不是质数", "是不是質數", "Prime check",
                "判断一个整数是否质数。", "判斷一個整數是否質數。",
                "Tell whether an integer is prime.", new Tool.In[]{in("n", "n", "n")}, (c, in) -> {
                    long n = (long) Gen.n(in, 0);
                    if (n < 2) return L.t(c, "不是质数", "不是質數", "Not prime");
                    if (n % 2 == 0) return n == 2 ? L.t(c, "是质数", "是質數", "Prime") : L.t(c, "不是质数", "不是質數", "Not prime");
                    for (long i = 3; i * i <= n; i += 2) if (n % i == 0) return L.t(c, "不是质数", "不是質數", "Not prime");
                    return L.t(c, "是质数", "是質數", "Prime");
                });
        m("factors", "质因数分解", "質因數分解", "Prime factorisation",
                "把整数拆成质因数相乘。", "把整數拆成質因數相乘。",
                "Break an integer into its prime factors.", new Tool.In[]{in("n", "n", "n")}, (c, in) -> {
                    long n = Math.abs((long) Gen.n(in, 0));
                    if (n < 2 || n > 1e15) throw new IllegalArgumentException("range");
                    StringBuilder sb = new StringBuilder();
                    for (long i = 2; i * i <= n; i++) {
                        int k = 0;
                        while (n % i == 0) { n /= i; k++; }
                        if (k > 0) sb.append(sb.length() > 0 ? " × " : "").append(i).append(k > 1 ? "^" + k : "");
                    }
                    if (n > 1) sb.append(sb.length() > 0 ? " × " : "").append(n);
                    return sb.toString();
                });
        m("divisors", "约数列表", "因數列表", "Divisors",
                "列出整数的所有正约数。", "列出整數的所有正因數。",
                "List all positive divisors.", new Tool.In[]{in("n", "n", "n")}, (c, in) -> {
                    long n = Math.abs((long) Gen.n(in, 0));
                    if (n < 1 || n > 1e12) throw new IllegalArgumentException("range");
                    StringBuilder sb = new StringBuilder();
                    for (long i = 1; i * i <= n; i++) {
                        if (n % i == 0) {
                            if (sb.length() > 0) sb.append(", ");
                            sb.append(i);
                        }
                    }
                    return sb.toString();
                });
        m("sqrt", "平方根", "平方根", "Square root",
                "精确到 10 位小数。", "精確到 10 位小數。", "Accurate to ten decimal places.",
                new Tool.In[]{in("n", "n", "n")}, (c, in) -> {
                    double v = Gen.n(in, 0);
                    if (v < 0) throw new IllegalArgumentException("neg");
                    return String.format(Locale.US, "%.10f", Math.sqrt(v)).replaceAll("0+$", "").replaceAll("\\.$", "");
                });
        m("nroot", "开 n 次方", "開 n 次方", "nth root",
                "求一个数的 n 次方根。", "求一個數的 n 次方根。",
                "The nth root of a number.", new Tool.In[]{in("被开方数", "被開方數", "Radicand"), in("n", "n", "n")}, (c, in) -> {
                    double v = Gen.n(in, 0), n = Gen.n(in, 1);
                    if (n == 0) throw new IllegalArgumentException("zero");
                    if (v < 0 && Math.abs(n % 2) != 1) throw new IllegalArgumentException("neg");
                    double r = v < 0 ? -Math.pow(-v, 1 / n) : Math.pow(v, 1 / n);
                    return Gen.f(r);
                });
        m("pow", "幂运算", "冪運算", "Power",
                "底数的指数次方。", "底數的指數次方。", "Base raised to a power.",
                new Tool.In[]{in("底数", "底數", "Base"), in("指数", "指數", "Exponent")}, (c, in) ->
                        Gen.f(Math.pow(Gen.n(in, 0), Gen.n(in, 1))));
        m("log", "对数", "對數", "Logarithm",
                "同时给出自然对数、常用对数和以 2 为底的对数。", "同時給出自然對數、常用對數和以 2 為底的對數。",
                "Natural log, base 10 and base 2 at once.", new Tool.In[]{in("n", "n", "n")}, (c, in) -> {
                    double v = Gen.n(in, 0);
                    if (v <= 0) throw new IllegalArgumentException("range");
                    return "ln = " + Gen.f(Math.log(v)) + "\nlg = " + Gen.f(Math.log10(v)) + "\nlog2 = " + Gen.f(Math.log(v) / Math.log(2));
                });
        m("sin", "正弦 sin", "正弦 sin", "Sine",
                "输入角度，输出正弦值。", "輸入角度，輸出正弦值。", "Sine of an angle in degrees.",
                new Tool.In[]{in("角度", "角度", "Degrees")}, (c, in) ->
                        Gen.f(Math.sin(Math.toRadians(Gen.n(in, 0)))));
        m("cos", "余弦 cos", "餘弦 cos", "Cosine",
                "输入角度，输出余弦值。", "輸入角度，輸出餘弦值。", "Cosine of an angle in degrees.",
                new Tool.In[]{in("角度", "角度", "Degrees")}, (c, in) ->
                        Gen.f(Math.cos(Math.toRadians(Gen.n(in, 0)))));
        m("tan", "正切 tan", "正切 tan", "Tangent",
                "输入角度，输出正切值，90 度附近会很大。", "輸入角度，輸出正切值，90 度附近會很大。",
                "Tangent of an angle in degrees.", new Tool.In[]{in("角度", "角度", "Degrees")}, (c, in) ->
                        Gen.f(Math.tan(Math.toRadians(Gen.n(in, 0)))));
        m("asin", "反正弦", "反正弦", "Arcsine",
                "输入 -1 到 1，输出角度。", "輸入 -1 到 1，輸出角度。", "Angle whose sine is the given value.",
                new Tool.In[]{in("值", "值", "Value")}, (c, in) -> {
                    double v = Gen.n(in, 0);
                    if (v < -1 || v > 1) throw new IllegalArgumentException("range");
                    return Gen.f(Math.toDegrees(Math.asin(v))) + "°";
                });
        m("atan2", "坐标方位角", "座標方位角", "Bearing from coordinates",
                "由 (x, y) 求与 x 轴夹角，逆时针为正。", "由 (x, y) 求與 x 軸夾角，逆時針為正。",
                "Angle from the x axis for a point, counter-clockwise positive.",
                new Tool.In[]{in("x", "x", "x"), in("y", "y", "y")}, (c, in) ->
                        Gen.f(Math.toDegrees(Math.atan2(Gen.n(in, 1), Gen.n(in, 0)))) + "°");
        m("hypot", "直角三角形斜边", "直角三角形斜邊", "Hypotenuse",
                "两条直角边求斜边。", "兩條直角邊求斜邊。", "Hypotenuse from two legs.",
                new Tool.In[]{in("直角边 a", "直角邊 a", "Leg a"), in("直角边 b", "直角邊 b", "Leg b")}, (c, in) ->
                        Gen.f(Math.hypot(Gen.n(in, 0), Gen.n(in, 1))));
        m("quad", "一元二次方程", "一元二次方程", "Quadratic roots",
                "输入 a、b、c，解 ax²+bx+c=0。", "輸入 a、b、c，解 ax²+bx+c=0。",
                "Solve ax² + bx + c = 0.",
                new Tool.In[]{in("a", "a", "a"), in("b", "b", "b"), in("c", "c", "c")}, (c, in) -> {
                    double a = Gen.n(in, 0), b = Gen.n(in, 1), cc = Gen.n(in, 2);
                    if (a == 0) throw new IllegalArgumentException("zero");
                    double d = b * b - 4 * a * cc;
                    if (d < 0) return L.t(c, "没有实数解，判别式 = ", "沒有實數解，判別式 = ", "No real roots; discriminant = ") + Gen.f(d);
                    double r1 = (-b + Math.sqrt(d)) / (2 * a), r2 = (-b - Math.sqrt(d)) / (2 * a);
                    return "x1 = " + Gen.f(r1) + "\nx2 = " + Gen.f(r2);
                });
        m("mean", "平均数", "平均數", "Mean",
                "一行一个数字，输出平均数。", "一行一個數字，輸出平均數。", "One number per line; prints the mean.",
                new Tool.In[]{Gen.txt()}, (c, in) -> {
                    double[] a = nums(Gen.s(in, 0));
                    double s = 0;
                    for (double v : a) s += v;
                    return Gen.f(s / a.length);
                });
        m("median", "中位数", "中位數", "Median",
                "一行一个数字，输出中位数。", "一行一個數字，輸出中位數。", "One number per line; prints the median.",
                new Tool.In[]{Gen.txt()}, (c, in) -> {
                    double[] a = nums(Gen.s(in, 0));
                    java.util.Arrays.sort(a);
                    int n = a.length;
                    return Gen.f(n % 2 == 1 ? a[n / 2] : (a[n / 2 - 1] + a[n / 2]) / 2);
                });
        m("mode", "众数", "眾數", "Mode",
                "出现次数最多的数字，可能不止一个。", "出現次數最多的數字，可能不止一個。",
                "Most frequent value, possibly several.", new Tool.In[]{Gen.txt()}, (c, in) -> {
                    double[] a = nums(Gen.s(in, 0));
                    java.util.TreeMap<Double, Integer> m = new java.util.TreeMap<>();
                    for (double v : a) m.put(v, m.containsKey(v) ? m.get(v) + 1 : 1);
                    int best = 0;
                    for (int v : m.values()) best = Math.max(best, v);
                    StringBuilder sb = new StringBuilder();
                    for (java.util.Map.Entry<Double, Integer> e : m.entrySet()) {
                        if (e.getValue() == best) sb.append(sb.length() > 0 ? ", " : "").append(Gen.f(e.getKey()));
                    }
                    return sb + "（" + best + " 次）";
                });
        m("variance", "方差与标准差", "變異數與標準差", "Variance",
                "给一组数，输出总体方差和标准差。", "給一組數，輸出母體變異數和標準差。",
                "Population variance and standard deviation.", new Tool.In[]{Gen.txt()}, (c, in) -> {
                    double[] a = nums(Gen.s(in, 0));
                    double s = 0;
                    for (double v : a) s += v;
                    double mean = s / a.length, q = 0;
                    for (double v : a) q += (v - mean) * (v - mean);
                    double var = q / a.length;
                    return "σ² = " + Gen.f(var) + "\nσ = " + Gen.f(Math.sqrt(var));
                });
        m("sum", "求和", "求和", "Sum",
                "一行一个数字，累加。", "一行一個數字，累加。", "One number per line; prints the sum.",
                new Tool.In[]{Gen.txt()}, (c, in) -> {
                    double[] a = nums(Gen.s(in, 0));
                    double s = 0;
                    for (double v : a) s += v;
                    return Gen.f(s);
                });
        m("pct", "百分比变化", "百分比變化", "Percentage change",
                "从旧值到新值涨了或跌了百分之几。", "從舊值到新值漲了或跌了百分之幾。",
                "Percentage change from an old value to a new one.",
                new Tool.In[]{in("旧值", "舊值", "Old value"), in("新值", "新值", "New value")}, (c, in) -> {
                    double o = Gen.n(in, 0), n = Gen.n(in, 1);
                    if (o == 0) throw new IllegalArgumentException("zero");
                    double p = (n - o) / Math.abs(o) * 100;
                    return (p >= 0 ? "+" : "") + Gen.f(p) + "%";
                });
        m("interp", "线性插值", "線性插值", "Linear interpolation",
                "给出 (x1,y1) 与 (x2,y2)，求 x 对应的 y。", "給出 (x1,y1) 與 (x2,y2)，求 x 對應的 y。",
                "Interpolate y at x between two known points.",
                new Tool.In[]{in("x1", "x1", "x1"), in("y1", "y1", "y1"), in("x2", "x2", "x2"), in("y2", "y2", "y2"), in("x", "x", "x")},
                (c, in) -> {
                    double x1 = Gen.n(in, 0), y1 = Gen.n(in, 1), x2 = Gen.n(in, 2), y2 = Gen.n(in, 3), x = Gen.n(in, 4);
                    if (x1 == x2) throw new IllegalArgumentException("same");
                    return Gen.f(y1 + (y2 - y1) * (x - x1) / (x2 - x1));
                });
        m("ratio", "按比例分配", "按比例分配", "Split by ratio",
                "把总数按比例拆开，例如 300 按 1:2 分。", "把總數按比例拆開，例如 300 按 1:2 分。",
                "Split a total by a ratio such as 1:2.",
                new Tool.In[]{in("总数", "總數", "Total"), new Tool.In("比例", "比例", "Ratio", "例如 1:2:3", "例如 1:2:3", "e.g. 1:2:3", false)},
                (c, in) -> {
                    double total = Gen.n(in, 0);
                    String[] parts = Gen.d(in, 1).split(":");
                    double sum = 0;
                    for (String p : parts) sum += Gen.n(new String[]{p}, 0);
                    if (sum == 0) throw new IllegalArgumentException("zero");
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < parts.length; i++) {
                        sb.append(i > 0 ? "\n" : "").append(Gen.f(total * Gen.n(new String[]{parts[i]}, 0) / sum));
                    }
                    return sb.toString();
                });
        m("round", "四舍五入到指定位", "四捨五入到指定位", "Round to places",
                "把数字保留到指定小数位。", "把數字保留到指定小數位。", "Round a number to n decimal places.",
                new Tool.In[]{in("数字", "數字", "Number"), in("小数位", "小數位", "Places")}, (c, in) -> {
                    double v = Gen.n(in, 0);
                    int p = (int) Gen.n(in, 1);
                    if (p < 0 || p > 12) throw new IllegalArgumentException("range");
                    return java.math.BigDecimal.valueOf(v).setScale(p, java.math.RoundingMode.HALF_UP).toPlainString();
                });
        m("fib", "斐波那契数列", "斐波那契數列", "Fibonacci",
                "输出前 n 项。", "輸出前 n 項。", "Print the first n Fibonacci numbers.",
                new Tool.In[]{in("项数", "項數", "Count")}, (c, in) -> {
                    int n = (int) Gen.n(in, 0);
                    if (n < 1 || n > 90) throw new IllegalArgumentException("range");
                    StringBuilder sb = new StringBuilder();
                    long a = 0, b = 1;
                    for (int i = 0; i < n; i++) {
                        sb.append(i > 0 ? ", " : "").append(a);
                        long t = a + b; a = b; b = t;
                    }
                    return sb.toString();
                });
        m("armstrong", "水仙花数判断", "阿姆斯壯數判斷", "Narcissistic number",
                "各位数字的位数次幂之和是否等于自身。", "各位數字的位數次冪之和是否等於自身。",
                "Check whether the sum of digits each raised to the digit count equals the number.", new Tool.In[]{in("n", "n", "n")}, (c, in) -> {
                    String s = String.valueOf(Math.abs((long) Gen.n(in, 0)));
                    long v = Long.parseLong(s), sum = 0;
                    for (int i = 0; i < s.length(); i++) sum += Math.round(Math.pow(s.charAt(i) - '0', s.length()));
                    return sum == v ? L.t(c, "是", "是", "Yes") : L.t(c, "不是", "不是", "No");
                });
        m("roman", "整数转罗马数字", "整數轉羅馬數字", "To Roman numerals",
                "1 到 3999 之间的整数转罗马数字。", "1 到 3999 之間的整數轉羅馬數字。",
                "Turn an integer 1–3999 into Roman numerals.", new Tool.In[]{in("n", "n", "n")}, (c, in) -> {
                    int n = (int) Gen.n(in, 0);
                    if (n < 1 || n > 3999) throw new IllegalArgumentException("range");
                    int[] val = {1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1};
                    String[] sym = {"M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I"};
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < val.length; i++) while (n >= val[i]) { sb.append(sym[i]); n -= val[i]; }
                    return sb.toString();
                });
        m("roman2", "罗马数字转整数", "羅馬數字轉整數", "From Roman numerals",
                "把罗马数字还原成整数。", "把羅馬數字還原成整數。", "Turn Roman numerals back into an integer.",
                new Tool.In[]{new Tool.In("罗马数字", "羅馬數字", "Roman", "例如 XIV", "例如 XIV", "e.g. XIV", false)}, (c, in) -> {
                    String s = Gen.d(in, 0).toUpperCase(Locale.US);
                    int[] v = new int[128];
                    v['I'] = 1; v['V'] = 5; v['X'] = 10; v['L'] = 50; v['C'] = 100; v['D'] = 500; v['M'] = 1000;
                    int sum = 0;
                    for (int i = 0; i < s.length(); i++) {
                        int cur = v[s.charAt(i)];
                        if (cur == 0) throw new IllegalArgumentException("char");
                        if (i + 1 < s.length() && cur < v[s.charAt(i + 1)]) sum -= cur; else sum += cur;
                    }
                    return String.valueOf(sum);
                });
        m("recur", "循环小数展开", "循環小數展開", "Decimal expansion",
                "把分数展开成小数，标出循环节。", "把分數展開成小數，標出循環節。", "Expand a fraction into decimals and mark the repeating part.",
                new Tool.In[]{in("分子", "分子", "Numerator"), in("分母", "分母", "Denominator")}, (c, in) -> {
                    long a = (long) Gen.n(in, 0), b = (long) Gen.n(in, 1);
                    if (b == 0) throw new IllegalArgumentException("zero");
                    long ip = a / b, rem = Math.abs(a % b);
                    StringBuilder sb = new StringBuilder().append(ip == 0 && a < 0 ? "-0" : String.valueOf(ip));
                    if (rem == 0) return sb.toString();
                    sb.append('.');
                    java.util.HashMap<Long, Integer> seen = new java.util.HashMap<>();
                    StringBuilder fs = new StringBuilder();
                    int guard = 0;
                    while (rem != 0 && guard++ < 200) {
                        if (seen.containsKey(rem)) {
                            int at = seen.get(rem);
                            fs.insert(at, '(');
                            fs.append(')');
                            break;
                        }
                        seen.put(rem, fs.length());
                        rem *= 10;
                        fs.append(rem / b);
                        rem %= b;
                    }
                    return sb.append(fs).toString();
                });
        m("angle", "角度弧度互转", "角度弧度互轉", "Degrees and radians",
                "同时给出弧度与角度。", "同時給出弧度與角度。", "Show both radians and degrees.",
                new Tool.In[]{in("角度", "角度", "Degrees")}, (c, in) -> {
                    double d = Gen.n(in, 0);
                    return Gen.f(Math.toRadians(d)) + " rad\n" + Gen.f(d) + "°";
                });
        m("sigmoid", "逻辑函数", "邏輯函數", "Sigmoid",
                "1 / (1 + e^-x)，机器学习里常用。", "1 / (1 + e^-x)，機器學習裡常用。",
                "1 / (1 + e^-x), common in machine learning.", new Tool.In[]{in("x", "x", "x")}, (c, in) ->
                        Gen.f(1 / (1 + Math.exp(-Gen.n(in, 0)))));
        m("dv", "欧氏距离", "歐氏距離", "Euclidean distance",
                "两点 (x1,y1)、(x2,y2) 之间的直线距离。", "兩點 (x1,y1)、(x2,y2) 之間的直線距離。",
                "Straight-line distance between two points.",
                new Tool.In[]{in("x1", "x1", "x1"), in("y1", "y1", "y1"), in("x2", "x2", "x2"), in("y2", "y2", "y2")},
                (c, in) -> Gen.f(Math.hypot(Gen.n(in, 2) - Gen.n(in, 0), Gen.n(in, 3) - Gen.n(in, 1))));
        m("slope", "两点斜率与截距", "兩點斜率與截距", "Slope and intercept",
                "由两点求直线 y = kx + b。", "由兩點求直線 y = kx + b。", "Line through two points as y = kx + b.",
                new Tool.In[]{in("x1", "x1", "x1"), in("y1", "y1", "y1"), in("x2", "x2", "x2"), in("y2", "y2", "y2")},
                (c, in) -> {
                    double x1 = Gen.n(in, 0), y1 = Gen.n(in, 1), x2 = Gen.n(in, 2), y2 = Gen.n(in, 3);
                    if (x1 == x2) return L.t(c, "垂直线，没有斜率", "垂直線，沒有斜率", "Vertical line, no slope");
                    double k = (y2 - y1) / (x2 - x1);
                    return "k = " + Gen.f(k) + "\nb = " + Gen.f(y1 - k * x1);
                });
        m("clamp", "区间夹取", "區間夾取", "Clamp",
                "把数字限制在上下限之间。", "把數字限制在上下限之間。", "Clamp a number into a range.",
                new Tool.In[]{in("值", "值", "Value"), in("下限", "下限", "Min"), in("上限", "上限", "Max")},
                (c, in) -> {
                    double v = Gen.n(in, 0), lo = Gen.n(in, 1), hi = Gen.n(in, 2);
                    if (lo > hi) throw new IllegalArgumentException("range");
                    return Gen.f(Math.max(lo, Math.min(hi, v)));
                });

        // ---------------- 日期补充 20 ----------------
        date();
    }

    private static double[] nums(String src) {
        String[] parts = src.split("[\\s,，;；]+");
        java.util.List<Double> out = new java.util.ArrayList<>();
        for (String p : parts) {
            if (p.trim().isEmpty()) continue;
            out.add(Double.parseDouble(p.trim()));
        }
        if (out.isEmpty()) throw new IllegalArgumentException("empty");
        double[] a = new double[out.size()];
        for (int i = 0; i < a.length; i++) a[i] = out.get(i);
        return a;
    }

    private static Calendar cal(String s) {
        long ms = Kit.flexibleDate(s);
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(ms);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c;
    }

    private static void d(String id, String zh, String tw, String en, String dzh, String dtw, String den,
                         Tool.Fn fn) {
        Tools.add(new Tool("dd." + id, "time", zh, tw, en, dzh, dtw, den,
                new Tool.In[]{new Tool.In("日期", "日期", "Date", "例如 2026-12-06", "例如 2026-12-06", "e.g. 2026-12-06", false)}, fn, false));
    }

    private static final String[] CN_NUM = {"零", "一", "二", "三", "四", "五", "六", "七", "八", "九", "十"};
    private static final String[] ANIMAL = {"鼠", "牛", "虎", "兔", "龙", "蛇", "马", "羊", "猴", "鸡", "狗", "猪"};
    private static final String[] ANIMAL_TW = {"鼠", "牛", "虎", "兔", "龍", "蛇", "馬", "羊", "猴", "雞", "狗", "豬"};
    private static final String[] GAN = {"甲", "乙", "丙", "丁", "戊", "己", "庚", "辛", "壬", "癸"};
    private static final String[] ZHI = {"子", "丑", "寅", "卯", "辰", "巳", "午", "未", "申", "酉", "戌", "亥"};
    private static final String[] STAR = {"摩羯", "水瓶", "双鱼", "白羊", "金牛", "双子", "巨蟹", "狮子", "处女", "天秤", "天蝎", "射手"};

    private static void date() {
        d("weekday", "这天星期几", "這天星期幾", "Weekday of a date",
                "给出中文、繁中和英文的星期。", "給出中文、繁中和英文的星期。", "Weekday in Chinese and English.", (c, in) -> {
                    Calendar k = cal(Gen.d(in, 0));
                    String[] zh = {"星期日", "星期一", "星期二", "星期三", "星期四", "星期五", "星期六"};
                    String[] tw = {"星期日", "星期一", "星期二", "星期三", "星期四", "星期五", "星期六"};
                    String[] en = {"Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"};
                    int w = k.get(Calendar.DAY_OF_WEEK) - 1;
                    return zh[w] + " / " + tw[w] + " / " + en[w];
                });
        d("doy", "当年第几天", "當年第幾天", "Day of year",
                "这天是这一年的第几天。", "這天是這一年的第幾天。", "Which day of the year this is.", (c, in) ->
                        String.valueOf(cal(Gen.d(in, 0)).get(Calendar.DAY_OF_YEAR)));
        d("weekno", "第几周", "第幾週", "Week number",
                "按 ISO 规则算周数。", "按 ISO 規則算週數。", "ISO week number.", (c, in) ->
                        String.valueOf(cal(Gen.d(in, 0)).get(Calendar.WEEK_OF_YEAR)));
        d("adddays", "往后加天数", "往後加天數", "Add days",
                "输入日期和天数，得到之后的日期。", "輸入日期和天數，得到之後的日期。", "Date plus a number of days.",
                (c, in) -> {
                    Calendar k = cal(Gen.d(in, 0));
                    k.add(Calendar.DAY_OF_MONTH, (int) Gen.n(in, 1));
                    return Kit.date(k.getTimeInMillis(), "yyyy-MM-dd");
                });
        d("monthdays", "当月天数", "當月天數", "Days in month",
                "这天所在月份有多少天。", "這天所在月份有多少天。", "How many days the month has.", (c, in) ->
                        String.valueOf(cal(Gen.d(in, 0)).getActualMaximum(Calendar.DAY_OF_MONTH)));
        d("leap", "是否闰年", "是否閏年", "Leap year",
                "判断这天所在年份是否闰年。", "判斷這天所在年份是否閏年。", "Whether the year is a leap year.", (c, in) -> {
                    int y = cal(Gen.d(in, 0)).get(Calendar.YEAR);
                    boolean leap = (y % 4 == 0 && y % 100 != 0) || y % 400 == 0;
                    return y + " " + L.t(c, leap ? "是闰年" : "不是闰年", leap ? "是閏年" : "不是閏年", leap ? "is a leap year" : "is not a leap year");
                });
        d("ganzhi", "干支纪年", "干支紀年", "Sexagenary year",
                "按年份算天干地支。", "按年份算天干地支。", "Heavenly stem and earthly branch for the year.", (c, in) -> {
                    int y = cal(Gen.d(in, 0)).get(Calendar.YEAR);
                    int g = (y - 4) % 10, z = (y - 4) % 12;
                    return GAN[g] + ZHI[z] + "年";
                });
        d("animal", "生肖", "生肖", "Chinese zodiac",
                "按年份算生肖。", "按年份算生肖。", "Chinese zodiac animal for the year.", (c, in) -> {
                    int y = cal(Gen.d(in, 0)).get(Calendar.YEAR);
                    int a = (y - 4) % 12;
                    return L.t(c, ANIMAL[a], ANIMAL_TW[a], "Year of the " + a);
                });
        d("star", "星座", "星座", "Star sign",
                "按日期算太阳星座。", "按日期算太陽星座。", "Sun sign for a date.", (c, in) -> {
                    Calendar k = cal(Gen.d(in, 0));
                    int m = k.get(Calendar.MONTH) + 1, day = k.get(Calendar.DAY_OF_MONTH);
                    int idx;
                    int[] cut = {20, 19, 21, 20, 21, 22, 23, 23, 23, 24, 23, 22};
                    idx = day < cut[m - 1] ? m - 1 : m;
                    return STAR[idx % 12] + "座";
                });
        d("quarter", "第几季度", "第幾季度", "Quarter",
                "这天属于第几季度。", "這天屬於第幾季度。", "Which quarter the date falls in.", (c, in) ->
                        "Q" + (cal(Gen.d(in, 0)).get(Calendar.MONTH) / 3 + 1));
        d("daysleft", "距年底", "距年底", "Days to year end",
                "这天距离 12 月 31 日还有几天。", "這天距離 12 月 31 日還有幾天。", "Days left until 31 December.", (c, in) -> {
                    Calendar k = cal(Gen.d(in, 0));
                    int left = k.getActualMaximum(Calendar.DAY_OF_YEAR) - k.get(Calendar.DAY_OF_YEAR);
                    return left + L.t(c, " 天", " 天", " days");
                });
        d("monthbegin", "月初月末", "月初月末", "Month edges",
                "给出当月第一天和最后一天的日期。", "給出當月第一天和最後一天的日期。", "First and last day of the month.", (c, in) -> {
                    Calendar k = cal(Gen.d(in, 0));
                    Calendar a = (Calendar) k.clone();
                    a.set(Calendar.DAY_OF_MONTH, 1);
                    Calendar b = (Calendar) k.clone();
                    b.set(Calendar.DAY_OF_MONTH, k.getActualMaximum(Calendar.DAY_OF_MONTH));
                    return Kit.date(a.getTimeInMillis(), "yyyy-MM-dd") + " ~ " + Kit.date(b.getTimeInMillis(), "yyyy-MM-dd");
                });
        d("age", "精确年龄", "精確年齡", "Exact age",
                "输入出生日期，算到今天的岁数和总天数。", "輸入出生日期，算到今天的歲數和總天數。",
                "Years and total days since a birth date.", (c, in) -> {
                    Calendar b = cal(Gen.d(in, 0));
                    Calendar now = Calendar.getInstance();
                    int years = now.get(Calendar.YEAR) - b.get(Calendar.YEAR);
                    if (now.get(Calendar.DAY_OF_YEAR) < b.get(Calendar.DAY_OF_YEAR)) years--;
                    long days = (System.currentTimeMillis() - b.getTimeInMillis()) / 86400000L;
                    return years + L.t(c, " 岁 / ", " 歲 / ", " years / ") + days + L.t(c, " 天", " 天", " days");
                });
        d("bday", "距下次生日", "距下次生日", "Days to birthday",
                "输入出生日期，算距离下一次生日还有几天。", "輸入出生日期，算距離下一次生日還有幾天。",
                "Days until the next birthday.", (c, in) -> {
                    Calendar b = cal(Gen.d(in, 0));
                    Calendar now = Calendar.getInstance();
                    now.set(Calendar.HOUR_OF_DAY, 0);
                    now.set(Calendar.MINUTE, 0);
                    now.set(Calendar.SECOND, 0);
                    now.set(Calendar.MILLISECOND, 0);
                    Calendar next = Calendar.getInstance();
                    next.set(now.get(Calendar.YEAR), b.get(Calendar.MONTH), b.get(Calendar.DAY_OF_MONTH), 0, 0, 0);
                    next.set(Calendar.MILLISECOND, 0);
                    if (next.before(now)) next.add(Calendar.YEAR, 1);
                    long d = Math.round((next.getTimeInMillis() - now.getTimeInMillis()) / 86400000.0);
                    return d + L.t(c, " 天", " 天", " days");
                });
        d("biz", "区间工作日数", "區間工作日數", "Business days",
                "两个日期之间有多少个工作日（不含周末）。", "兩個日期之間有多少個工作日（不含週末）。",
                "Weekdays between two dates, weekends excluded.", (c, in) -> {
                    Calendar a = cal(Gen.d(in, 0)), b = cal(Gen.d(in, 1));
                    if (b.before(a)) { Calendar t = a; a = b; b = t; }
                    int count = 0;
                    while (a.before(b)) {
                        int w = a.get(Calendar.DAY_OF_WEEK);
                        if (w != Calendar.SATURDAY && w != Calendar.SUNDAY) count++;
                        a.add(Calendar.DAY_OF_MONTH, 1);
                    }
                    return String.valueOf(count);
                });
        d("gap2", "两个日期差几天", "兩個日期差幾天", "Days between",
                "两个日期相差多少天。", "兩個日期相差多少天。", "Number of days between two dates.", (c, in) -> {
                    Calendar a = cal(Gen.d(in, 0)), b = cal(Gen.d(in, 1));
                    long d = Math.round((b.getTimeInMillis() - a.getTimeInMillis()) / 86400000.0);
                    return Math.abs(d) + L.t(c, " 天", " 天", " days");
                });
        d("iso", "ISO 周与日期", "ISO 週與日期", "ISO week and date",
                "给出 ISO 年-周与完整日期。", "給出 ISO 年-週與完整日期。", "ISO year-week plus the full date.", (c, in) -> {
                    Calendar k = cal(Gen.d(in, 0));
                    int week = k.get(Calendar.WEEK_OF_YEAR);
                    int year = k.get(Calendar.YEAR);
                    return year + "-W" + String.format(Locale.US, "%02d", week) + " · " + Kit.date(k.getTimeInMillis(), "yyyy-MM-dd");
                });
        d("season", "季节", "季節", "Season",
                "按月份给出北半球的季节。", "按月份給出北半球的季節。", "Northern hemisphere season by month.", (c, in) -> {
                    int m = cal(Gen.d(in, 0)).get(Calendar.MONTH) + 1;
                    String zh = m <= 2 || m == 12 ? "冬季" : m <= 5 ? "春季" : m <= 8 ? "夏季" : "秋季";
                    String tw = m <= 2 || m == 12 ? "冬季" : m <= 5 ? "春季" : m <= 8 ? "夏季" : "秋季";
                    String en = m <= 2 || m == 12 ? "Winter" : m <= 5 ? "Spring" : m <= 8 ? "Summer" : "Autumn";
                    return L.t(c, zh, tw, en);
                });
        d("nextmonth", "下个月同一天", "下個月同一天", "Same day next month",
                "自动处理月末溢出，比如 1 月 31 日的下个月取 2 月最后一天。", "自動處理月末溢出，例如 1 月 31 日的下個月取 2 月最後一天。",
                "Same day next month, clamped to the month end.", (c, in) -> {
                    Calendar k = cal(Gen.d(in, 0));
                    int day = k.get(Calendar.DAY_OF_MONTH);
                    k.set(Calendar.DAY_OF_MONTH, 1);
                    k.add(Calendar.MONTH, 1);
                    k.set(Calendar.DAY_OF_MONTH, Math.min(day, k.getActualMaximum(Calendar.DAY_OF_MONTH)));
                    return Kit.date(k.getTimeInMillis(), "yyyy-MM-dd");
                });
    }
}
