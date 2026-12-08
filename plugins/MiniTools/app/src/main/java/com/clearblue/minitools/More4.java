package com.clearblue.minitools;

import java.util.Locale;

/** 健康 30 个、金融 30 个、生活 40 个，共 100 个。 */
final class More4 {

    private More4() {}

    private static Tool.In in(String zh, String tw, String en) {
        return new Tool.In(zh, tw, en, "输入数字", "輸入數字", "A number", false);
    }

    private static Tool.In in(String zh, String tw, String en, String hint) {
        return new Tool.In(zh, tw, en, hint, hint, hint, false);
    }

    private static void h(String id, String zh, String tw, String en, String dzh, String dtw, String den,
                          Tool.In[] ins, Tool.Fn fn) {
        Tools.add(new Tool("h4." + id, "health", zh, tw, en, dzh, dtw, den, ins, fn, false));
    }

    private static void m(String id, String zh, String tw, String en, String dzh, String dtw, String den,
                          Tool.In[] ins, Tool.Fn fn) {
        Tools.add(new Tool("m4." + id, "money", zh, tw, en, dzh, dtw, den, ins, fn, false));
    }

    private static void l(String id, String zh, String tw, String en, String dzh, String dtw, String den,
                          Tool.In[] ins, Tool.Fn fn) {
        Tools.add(new Tool("l4." + id, "life", zh, tw, en, dzh, dtw, den, ins, fn, false));
    }

    static void addAll() {
        health();
        money();
        life();
    }

    private static void health() {
        h("bmi", "BMI 身体质量指数", "BMI 身體質量指數", "BMI",
                "身高体重算 BMI 并给区间。", "身高體重算 BMI 並給區間。", "BMI from height and weight, with the band.",
                new Tool.In[]{in("身高（厘米）", "身高（公分）", "Height in cm"), in("体重（千克）", "體重（公斤", "Weight in kg")},
                (c, in) -> {
                    double ht = Gen.n(in, 0) / 100, w = Gen.n(in, 1);
                    if (ht <= 0 || w <= 0) throw new IllegalArgumentException("zero");
                    double b = w / (ht * ht);
                    String band = b < 18.5 ? L.t(c, "偏瘦", "偏瘦", "Underweight")
                            : b < 24 ? L.t(c, "正常", "正常", "Normal")
                            : b < 28 ? L.t(c, "超重", "過重", "Overweight") : L.t(c, "肥胖", "肥胖", "Obese");
                    return "BMI = " + Gen.f(b) + "  " + band;
                });
        h("bf.navy", "体脂率（围度法）", "體脂率（圍度法）", "Body fat by tape",
                "按美国海军公式，用身高腰围颈围估算。", "按美國海軍公式，用身高腰圍頸圍估算。", "US Navy formula from height, waist and neck.",
                new Tool.In[]{in("身高（厘米）", "身高（公分）", "Height cm"), in("腰围（厘米）", "腰圍（公分）", "Waist cm"),
                        in("颈围（厘米）", "頸圍（公分", "Neck cm")},
                (c, in) -> {
                    double h = Gen.n(in, 0), w = Gen.n(in, 1), n = Gen.n(in, 2);
                    if (h <= 0 || w <= 0 || n <= 0) throw new IllegalArgumentException("zero");
                    double bf = 495 / (1.0324 - 0.19077 * Math.log10(w - n) + 0.15456 * Math.log10(h)) - 450;
                    if (bf < 0 || bf > 70) throw new IllegalArgumentException("range");
                    return Gen.f(bf) + "%";
                });
        h("bmr", "基础代谢率", "基礎代謝率", "BMR",
                "用 Mifflin-St Jeor 公式，男女系数不同。", "用 Mifflin-St Jeor 公式，男女係數不同。", "Mifflin-St Jeor formula for basal metabolic rate.",
                new Tool.In[]{in("体重（千克）", "體重（公斤）", "Weight kg"), in("身高（厘米）", "身高（公分）", "Height cm"),
                        in("年龄", "年齡", "Age"), in("性别（1 男 / 2 女）", "性別（1 男 / 2 女）", "Sex (1 male / 2 female)")},
                (c, in) -> {
                    double w = Gen.n(in, 0), h = Gen.n(in, 1), a = Gen.n(in, 2);
                    boolean male = Gen.n(in, 3) == 1;
                    double bmr = 10 * w + 6.25 * h - 5 * a + (male ? 5 : -161);
                    return Gen.f(bmr) + L.t(c, " 千卡/天", " 千卡/天", " kcal/day");
                });
        h("tdee", "每日总消耗", "每日總消耗", "TDEE",
                "基础代谢乘以活动系数，1.2 久坐、1.55 中等、1.725 高强度。", "基礎代謝乘以活動係數，1.2 久坐、1.55 中等、1.725 高強度。",
                "BMR times an activity factor: 1.2 sedentary, 1.55 moderate, 1.725 hard.",
                new Tool.In[]{in("体重（千克）", "體重（公斤）", "Weight kg"), in("身高（厘米）", "身高（公分）", "Height cm"),
                        in("年龄", "年齡", "Age"), in("性别（1 男 / 2 女）", "性別（1 男 / 2 女）", "Sex (1 male / 2 female)"),
                        in("活动系数", "活動係數", "Activity factor", "例如 1.55")},
                (c, in) -> {
                    double w = Gen.n(in, 0), h = Gen.n(in, 1), a = Gen.n(in, 2);
                    boolean male = Gen.n(in, 3) == 1;
                    double f = Gen.n(in, 4);
                    if (f < 1 || f > 2.5) throw new IllegalArgumentException("range");
                    double bmr = 10 * w + 6.25 * h - 5 * a + (male ? 5 : -161);
                    return Gen.f(bmr * f) + L.t(c, " 千卡/天", " 千卡/天", " kcal/day");
                });
        h("water", "每日饮水量", "每日飲水量", "Daily water",
                "按体重估算，另给出运动额外补充量。", "按體重估算，另給出運動額外補充量。", "Estimate daily water from body weight.",
                new Tool.In[]{in("体重（千克）", "體重（公斤）", "Weight kg"), in("运动分钟", "運動分鐘", "Exercise minutes")},
                (c, in) -> {
                    double w = Gen.n(in, 0), ex = Gen.n(in, 1);
                    double ml = w * 35 + ex * 8;
                    return Gen.f(ml) + " ml（" + Gen.f(ml / 250, 1) + L.t(c, " 杯）", " 杯）", " cups)");
                });
        h("protein", "每日蛋白质需求", "每日蛋白質需求", "Daily protein",
                "普通 0.8、增肌 1.6、减脂 2.0 克每公斤。", "普通 0.8、增肌 1.6、減脂 2.0 克每公斤。", "0.8 everyday, 1.6 to build muscle, 2.0 while cutting.",
                new Tool.In[]{in("体重（千克）", "體重（公斤", "Weight kg"), in("每公斤克数", "每公斤克數", "Grams per kg", "例如 1.6")},
                (c, in) -> {
                    double w = Gen.n(in, 0), g = Gen.n(in, 1);
                    if (g <= 0 || g > 4) throw new IllegalArgumentException("range");
                    return Gen.f(w * g) + L.t(c, " 克/天", " 克/天", " g/day");
                });
        h("hr.max", "最大心率与区间", "最大心率與區間", "Heart rate zones",
                "按 220 减年龄估算，给出五个训练区间。", "按 220 減年齡估算，給出五個訓練區間。", "220 minus age, with five training zones.",
                new Tool.In[]{in("年龄", "年齡", "Age")}, (c, in) -> {
                    double age = Gen.n(in, 0);
                    if (age < 5 || age > 100) throw new IllegalArgumentException("range");
                    int max = (int) Math.round(220 - age);
                    return L.t(c, "最大心率 ", "最大心率 ", "Max HR ") + max
                            + L.t(c, "\n热身 50-60%：", "\n熱身 50-60%：", "\nWarm-up 50-60%: ") + (int) (max * 0.5) + "-" + (int) (max * 0.6)
                            + L.t(c, "\n燃脂 60-70%：", "\n燃脂 60-70%：", "\nFat burn 60-70%: ") + (int) (max * 0.6) + "-" + (int) (max * 0.7)
                            + L.t(c, "\n有氧 70-80%：", "\n有氧 70-80%：", "\nAerobic 70-80%: ") + (int) (max * 0.7) + "-" + (int) (max * 0.8)
                            + L.t(c, "\n无氧 80-90%：", "\n無氧 80-90%：", "\nAnaerobic 80-90%: ") + (int) (max * 0.8) + "-" + (int) (max * 0.9)
                            + L.t(c, "\n极限 90-100%：", "\n極限 90-100%：", "\nMax 90-100%: ") + (int) (max * 0.9) + "-" + max;
                });
        h("steps", "步数换距离与热量", "步數換距離與熱量", "Steps to distance",
                "按步长估算公里数，再按体重估算热量。", "按步長估算公里數，再按體重估算熱量。", "Steps into kilometres and calories.",
                new Tool.In[]{in("步数", "步數", "Steps"), in("步长（厘米）", "步長（公分）", "Stride cm", "例如 70"),
                        in("体重（千克）", "體重（公斤", "Weight kg")},
                (c, in) -> {
                    double s = Gen.n(in, 0), st = Gen.n(in, 1) / 100, w = Gen.n(in, 2);
                    double km = s * st / 1000;
                    double kcal = w * km * 0.95;
                    return Gen.f(km, 2) + " km\n" + Gen.f(kcal, 1) + L.t(c, " 千卡", " 千卡", " kcal");
                });
        h("sleep.cycle", "睡眠周期安排", "睡眠週期安排", "Sleep cycles",
                "每个周期 90 分钟，倒推该几点睡。", "每個週期 90 分鐘，倒推該幾點睡。", "90-minute cycles, counted backwards from wake-up.",
                new Tool.In[]{in("起床时间（小时，24 制）", "起床時間（小時，24 制）", "Wake hour (24h)"), in("周期数", "週期數", "Cycles", "例如 5")},
                (c, in) -> {
                    double wake = Gen.n(in, 0), n = Gen.n(in, 1);
                    if (wake < 0 || wake >= 24 || n < 1 || n > 8) throw new IllegalArgumentException("range");
                    double total = n * 90 + 15;
                    double bed = wake * 60 - total;
                    while (bed < 0) bed += 1440;
                    return String.format(Locale.US, "%02d:%02d", (int) (bed / 60), (int) Math.round(bed % 60))
                            + L.t(c, " 上床（含 15 分钟入睡）", " 上床（含 15 分鐘入睡）", " bedtime, 15 min to fall asleep");
                });
        h("caffeine", "咖啡因代谢时间", "咖啡因代謝時間", "Caffeine clearance",
                "半衰期按 5 小时算，看几点能代谢掉。", "半衰期按 5 小時算，看幾點能代謝掉。", "With a 5-hour half-life, when it drops below a threshold.",
                new Tool.In[]{in("摄入量（毫克）", "攝取量（毫克）", "Dose mg"), in("已过小时", "已過小時", "Hours ago")},
                (c, in) -> {
                    double d = Gen.n(in, 0), t = Gen.n(in, 1);
                    if (d <= 0 || t < 0) throw new IllegalArgumentException("range");
                    double left = d * Math.pow(0.5, t / 5);
                    return L.t(c, "体内还剩 ", "體內還剩 ", "Still in your body: ") + Gen.f(left, 1) + " mg"
                            + L.t(c, "\n降到 50 mg 还需 ", "\n降到 50 mg 還需 ", "\nTo reach 50 mg: ") + Gen.f(5 * Math.log(left / 50) / Math.log(2), 1) + L.t(c, " 小时", " 小時", " h");
                });
        h("alcohol", "酒精代谢时间", "酒精代謝時間", "Alcohol clearance",
                "按每小时代谢 10 克纯酒精估算。", "按每小時代謝 10 克純酒精估算。", "Roughly 10 g of pure alcohol per hour.",
                new Tool.In[]{in("饮酒量（毫升）", "飲酒量（毫升）", "Volume ml"), in("酒精度（%）", "酒精度（%）", "ABV %")},
                (c, in) -> {
                    double v = Gen.n(in, 0), a = Gen.n(in, 1);
                    if (v <= 0 || a <= 0 || a > 100) throw new IllegalArgumentException("range");
                    double g = v * a / 100 * 0.789;
                    return L.t(c, "纯酒精 ", "純酒精 ", "Pure alcohol: ") + Gen.f(g, 1) + " g"
                            + L.t(c, "\n完全代谢约 ", "\n完全代謝約 ", "\nFully cleared in about ") + Gen.f(g / 10, 1) + L.t(c, " 小时", " 小時", " h");
                });
        h("glucose", "血糖单位换算", "血糖單位換算", "Blood glucose units",
                "mg/dL 与 mmol/L 互转，两个结果都给。", "mg/dL 與 mmol/L 互轉，兩個結果都給。", "mg/dL and mmol/L in one go.",
                new Tool.In[]{in("数值", "數值", "Value"), in("单位（1 为 mg/dL，2 为 mmol/L）", "單位（1 為 mg/dL，2 為 mmol/L）", "Unit (1 mg/dL, 2 mmol/L)")},
                (c, in) -> {
                    double v = Gen.n(in, 0);
                    boolean mg = Gen.n(in, 1) == 1;
                    double mmol = mg ? v / 18.0 : v;
                    double mgdl = mg ? v : v * 18.0;
                    return Gen.f(mgdl, 0) + " mg/dL\n" + Gen.f(mmol, 2) + " mmol/L";
                });
        h("bp", "血压分级", "血壓分級", "Blood pressure band",
                "按收缩压舒张压给出分级提示。", "按收縮壓舒張壓給出分級提示。", "Classify a blood pressure reading.",
                new Tool.In[]{in("收缩压", "收縮壓", "Systolic"), in("舒张压", "舒張壓", "Diastolic")},
                (c, in) -> {
                    double s = Gen.n(in, 0), d = Gen.n(in, 1);
                    if (s < 50 || d < 30) throw new IllegalArgumentException("range");
                    String band;
                    if (s >= 180 || d >= 120) band = L.t(c, "三级高血压，尽快就医", "三級高血壓，儘快就醫", "Grade 3, see a doctor soon");
                    else if (s >= 160 || d >= 100) band = L.t(c, "二级高血压", "二級高血壓", "Grade 2 hypertension");
                    else if (s >= 140 || d >= 90) band = L.t(c, "一级高血压", "一級高血壓", "Grade 1 hypertension");
                    else if (s >= 120 || d >= 80) band = L.t(c, "正常高值，注意作息", "正常高值，注意作息", "High normal, watch your habits");
                    else if (s < 90 || d < 60) band = L.t(c, "偏低", "偏低", "Low");
                    else band = L.t(c, "正常", "正常", "Normal");
                    return (int) s + "/" + (int) d + "  " + band;
                });
        h("whr", "腰臀比", "腰臀比", "Waist to hip ratio",
                "腰围除以臀围，给出风险提示。", "腰圍除以臀圍，給出風險提示。", "Waist over hip, with a risk note.",
                new Tool.In[]{in("腰围（厘米）", "腰圍（公分）", "Waist cm"), in("臀围（厘米）", "臀圍（公分）", "Hip cm"),
                        in("性别（1 男 / 2 女）", "性別（1 男 / 2 女）", "Sex (1 male / 2 female)")},
                (c, in) -> {
                    double w = Gen.n(in, 0), hp = Gen.n(in, 1);
                    boolean male = Gen.n(in, 2) == 1;
                    if (w <= 0 || hp <= 0) throw new IllegalArgumentException("zero");
                    double r = w / hp;
                    double limit = male ? 0.9 : 0.85;
                    return Gen.f(r, 2) + (r > limit ? L.t(c, " · 偏高", " · 偏高", " · high") : L.t(c, " · 正常", " · 正常", " · normal"));
                });
        h("ideal", "理想体重", "理想體重", "Ideal weight",
                "按 Devine 公式估算合理体重范围。", "按 Devine 公式估算合理體重範圍。", "Devine formula, plus a healthy range.",
                new Tool.In[]{in("身高（厘米）", "身高（公分）", "Height cm"), in("性别（1 男 / 2 女）", "性別（1 男 / 2 女）", "Sex (1 male / 2 female)")},
                (c, in) -> {
                    double h = Gen.n(in, 0);
                    if (h < 120 || h > 230) throw new IllegalArgumentException("range");
                    boolean male = Gen.n(in, 1) == 1;
                    double base = male ? 50 : 45.5;
                    double kg = base + 0.91 * (h / 2.54 - 60);
                    double lo = 18.5 * Math.pow(h / 100, 2), hi = 23.9 * Math.pow(h / 100, 2);
                    return L.t(c, "理想体重 ", "理想體重 ", "Ideal ") + Gen.f(kg, 1) + " kg"
                            + L.t(c, "\n健康范围 ", "\n健康範圍 ", "\nHealthy range ") + Gen.f(lo, 1) + "–" + Gen.f(hi, 1) + " kg";
                });
        h("bsa", "体表面积", "體表面積", "Body surface area",
                "Mosteller 公式，用药剂量常用。", "Mosteller 公式，用藥劑量常用。", "Mosteller formula, used for dosing.",
                new Tool.In[]{in("身高（厘米）", "身高（公分）", "Height cm"), in("体重（千克）", "體重（公斤", "Weight kg")},
                (c, in) -> Gen.f(Math.sqrt(Gen.n(in, 0) * Gen.n(in, 1) / 3600), 3) + " m²");
        h("deficit", "减重所需时间", "減重所需時間", "Time to lose weight",
                "按每天缺口算要多久减掉目标体重。", "按每天缺口算要多久減掉目標體重。", "How long a daily deficit takes to lose the target weight.",
                new Tool.In[]{in("目标减重（千克）", "目標減重（公斤）", "Target kg"), in("每日热量缺口（千卡）", "每日熱量缺口（千卡）", "Daily deficit kcal")},
                (c, in) -> {
                    double kg = Gen.n(in, 0), d = Gen.n(in, 1);
                    if (kg <= 0 || d < 100) throw new IllegalArgumentException("range");
                    double days = kg * 7700 / d;
                    return Gen.f(days / 7, 1) + L.t(c, " 周（约 ", " 週（約 ", " weeks (about ") + Gen.f(days, 0) + L.t(c, " 天）", " 天）", " days)");
                });
        h("macro", "三大营养素分配", "三大營養素分配", "Macro split",
                "按每日热量和目标比例算出克数。", "按每日熱量與目標比例算出克數。", "Grams of protein, carbs and fat for a calorie target.",
                new Tool.In[]{in("每日热量（千卡）", "每日熱量（千卡）", "Calories"), in("蛋白比例（%）", "蛋白比例（%）", "Protein %"),
                        in("脂肪比例（%）", "脂肪比例（%）", "Fat %")},
                (c, in) -> {
                    double kcal = Gen.n(in, 0), p = Gen.n(in, 1), f = Gen.n(in, 2);
                    if (p + f > 100) throw new IllegalArgumentException("range");
                    double c2 = 100 - p - f;
                    return L.t(c, "蛋白质 ", "蛋白質 ", "Protein ") + Gen.f(kcal * p / 100 / 4, 0) + " g"
                            + L.t(c, "\n碳水 ", "\n碳水 ", "\nCarbs ") + Gen.f(kcal * c2 / 100 / 4, 0) + " g"
                            + L.t(c, "\n脂肪 ", "\n脂肪 ", "\nFat ") + Gen.f(kcal * f / 100 / 9, 0) + " g";
                });
        h("1rm", "1RM 估算", "1RM 估算", "One-rep max",
                "按 Epley 公式由重量与次数估最大重量。", "按 Epley 公式由重量與次數估最大重量。", "Epley formula from weight and reps.",
                new Tool.In[]{in("重量（千克）", "重量（公斤）", "Weight kg"), in("次数", "次數", "Reps")},
                (c, in) -> {
                    double w = Gen.n(in, 0), r = Gen.n(in, 1);
                    if (w <= 0 || r < 1 || r > 20) throw new IllegalArgumentException("range");
                    double one = w * (1 + r / 30.0);
                    return "1RM ≈ " + Gen.f(one, 1) + " kg\n" + L.t(c, "该重量的 5 次约 ", "該重量的 5 次約 ", "About for 5 reps: ")
                            + Gen.f(one / (1 + 5 / 30.0), 1) + " kg";
                });
        h("running", "跑步热量", "跑步熱量", "Running calories",
                "按体重和距离估算消耗。", "按體重和距離估算消耗。", "Calories from weight and distance.",
                new Tool.In[]{in("体重（千克）", "體重（公斤", "Weight kg"), in("距离（公里）", "距離（公里）", "Distance km")},
                (c, in) -> Gen.f(Gen.n(in, 0) * Gen.n(in, 1) * 1.036, 0) + L.t(c, " 千卡", " 千卡", " kcal"));
        h("swim", "游泳配速", "游泳配速", "Swim pace",
                "按距离和用时算每百米配速。", "按距離和用時算每百米配速。", "Pace per 100 m from distance and time.",
                new Tool.In[]{in("距离（米）", "距離（公尺）", "Distance m"), in("用时（分钟）", "用時（分鐘）", "Minutes")},
                (c, in) -> {
                    double d = Gen.n(in, 0), t = Gen.n(in, 1);
                    if (d <= 0 || t <= 0) throw new IllegalArgumentException("zero");
                    double per100 = t * 60 / (d / 100);
                    return String.format(Locale.US, "%d:%02d", (int) (per100 / 60), (int) Math.round(per100 % 60)) + " /100m";
                });
        h("bmi.child", "儿童 BMI 提示", "兒童 BMI 提示", "Child BMI note",
                "算出 BMI，并提醒儿童要看百分位曲线。", "算出 BMI，並提醒兒童要看百分位曲線。", "Child BMI, with a note that percentiles are what matter.",
                new Tool.In[]{in("身高（厘米）", "身高（公分）", "Height cm"), in("体重（千克）", "體重（公斤", "Weight kg")},
                (c, in) -> {
                    double ht = Gen.n(in, 0) / 100, w = Gen.n(in, 1);
                    if (ht <= 0 || w <= 0) throw new IllegalArgumentException("zero");
                    return "BMI = " + Gen.f(w / (ht * ht), 1) + L.t(c, "\n儿童要看年龄性别百分位，单看 BMI 不准。", "\n兒童要看年齡性別百分位，單看 BMI 不準。",
                            "\nFor children, use age and sex percentiles; BMI alone is not enough.");
                });
        h("preg", "孕期周数", "孕期週數", "Pregnancy weeks",
                "输入末次月经日期，算孕周和预产期。", "輸入末次月經日期，算孕週和預產期。", "Weeks and due date from the last period.",
                new Tool.In[]{new Tool.In("末次月经日期", "末次月經日期", "Last period", "例如 2026-03-01", "例如 2026-03-01", "e.g. 2026-03-01", false)},
                (c, in) -> {
                    long ms = Kit.flexibleDate(Gen.d(in, 0));
                    long days = (System.currentTimeMillis() - ms) / 86400000L;
                    if (days < 0) throw new IllegalArgumentException("future");
                    return (days / 7) + L.t(c, " 周 ", " 週 ", " weeks ") + (days % 7) + L.t(c, " 天", " 天", " days")
                            + L.t(c, "\n预产期 ", "\n預產期 ", "\nDue ") + Kit.date(ms + 280L * 86400000L, "yyyy-MM-dd");
                });
        h("vo2", "VO₂max 估算", "VO₂max 估算", "VO2 max estimate",
                "用 12 分钟跑距离估算最大摄氧量。", "用 12 分鐘跑距離估算最大攝氧量。", "Estimate VO2 max from a 12-minute run.",
                new Tool.In[]{in("12 分钟跑（米）", "12 分鐘跑（公尺）", "12-min distance m")},
                (c, in) -> {
                    double d = Gen.n(in, 0);
                    if (d < 500) throw new IllegalArgumentException("range");
                    return Gen.f((d - 504.9) / 44.73, 1) + " ml/kg/min";
                });
        h("ffmi", "去脂体重指数", "去脂體重指數", "FFMI",
                "按体脂率算去脂体重指数。", "按體脂率算去脂體重指數。", "Fat-free mass index from body fat.",
                new Tool.In[]{in("体重（千克）", "體重（公斤", "Weight kg"), in("体脂率（%）", "體脂率（%）", "Body fat %"),
                        in("身高（米）", "身高（公尺）", "Height m", "例如 1.75")},
                (c, in) -> {
                    double w = Gen.n(in, 0), bf = Gen.n(in, 1), h = Gen.n(in, 2);
                    if (bf <= 0 || bf > 60 || h <= 0) throw new IllegalArgumentException("range");
                    double ffm = w * (1 - bf / 100);
                    return Gen.f(ffm / (h * h), 1) + L.t(c, "\n去脂体重 ", "\n去脂體重 ", "\nFat-free mass ") + Gen.f(ffm, 1) + " kg";
                });
        h("cal.burn", "日常活动热量", "日常活動熱量", "Activity calories",
                "按体重和分钟数估算步行情景消耗。", "按體重和分鐘數估算步行情景消耗。", "Energy burned by walking.",
                new Tool.In[]{in("体重（千克）", "體重（公斤", "Weight kg"), in("走路分钟", "走路分鐘", "Walk minutes")},
                (c, in) -> Gen.f(Gen.n(in, 0) * Gen.n(in, 1) * 0.05, 0) + L.t(c, " 千卡", " 千卡", " kcal"));
        h("bmi.range", "BMI 对应体重范围", "BMI 對應體重範圍", "Weight for BMI range",
                "给定身高，算 BMI 18.5 到 23.9 的体重区间。", "給定身高，算 BMI 18.5 到 23.9 的體重區間。", "Healthy weight range for a height.",
                new Tool.In[]{in("身高（厘米）", "身高（公分）", "Height cm")},
                (c, in) -> {
                    double h = Gen.n(in, 0) / 100;
                    if (h <= 0) throw new IllegalArgumentException("zero");
                    return Gen.f(18.5 * h * h, 1) + "–" + Gen.f(23.9 * h * h, 1) + " kg";
                });
        h("sleep.debt", "睡眠债", "睡眠債", "Sleep debt",
                "按你实际睡的和该睡的差，算累积缺觉。", "按你實際睡的和該睡的差，算累積缺覺。", "Accumulated sleep shortfall.",
                new Tool.In[]{in("目标睡眠（小时）", "目標睡眠（小時）", "Target hours"), in("实际睡眠（小时）", "實際睡眠（小時）", "Actual hours"),
                        in("天数", "天數", "Days")},
                (c, in) -> {
                    double t = Gen.n(in, 0), a = Gen.n(in, 1), d = Gen.n(in, 2);
                    double debt = (t - a) * d;
                    return L.t(c, "睡眠债 ", "睡眠債 ", "Sleep debt ") + Gen.f(debt, 1) + L.t(c, " 小时", " 小時", " h")
                            + (debt > 0 ? L.t(c, "\n建议几天内补回来，别一次猛睡。", "\n建議幾天內補回來，別一次猛睡。", "\nCatch up over several days, not all at once.") : "");
                });
        h("temp.body", "体温单位换算", "體溫單位換算", "Body temperature",
                "摄氏华氏互转。", "攝氏華氏互轉。", "Celsius and Fahrenheit together.",
                new Tool.In[]{in("数值", "數值", "Value"), in("单位（1 摄氏，2 华氏）", "單位（1 攝氏，2 華氏）", "Unit (1 C, 2 F)")},
                (c, in) -> {
                    double v = Gen.n(in, 0);
                    if (Gen.n(in, 1) == 1) return Gen.f(v, 1) + " °C\n" + Gen.f(v * 9 / 5 + 32, 1) + " °F";
                    return Gen.f(v, 1) + " °F\n" + Gen.f((v - 32) * 5 / 9, 1) + " °C";
                });
        h("eye", "近视度数换算", "近視度數換算", "Dioptre to dioptre",
                "把屈光度换成度数，或反过来。", "把屈光度換成度數，或反過來。", "Dioptres to degrees and back.",
                new Tool.In[]{in("数值", "數值", "Value"), in("单位（1 屈光度，2 度数）", "單位（1 屈光度，2 度數）", "Unit (1 dioptre, 2 degrees)")},
                (c, in) -> {
                    double v = Gen.n(in, 0);
                    double dpt = Gen.n(in, 1) == 1 ? v : v / 100;
                    return Gen.f(dpt, 2) + " D\n" + Gen.f(dpt * 100, 0) + L.t(c, " 度", " 度", " degrees");
                });
        h("step.goal", "步数目标达成率", "步數目標達成率", "Step goal",
                "今天走了多少，目标多少，还差多少。", "今天走了多少，目標多少，還差多少。", "Progress against a step goal.",
                new Tool.In[]{in("已走步数", "已走步數", "Steps"), in("目标步数", "目標步數", "Goal")},
                (c, in) -> {
                    double a = Gen.n(in, 0), g = Gen.n(in, 1);
                    if (g <= 0) throw new IllegalArgumentException("zero");
                    double p = a / g * 100;
                    return Gen.f(p, 1) + "%" + (a >= g ? L.t(c, " · 已达成", " · 已達成", " · done") : L.t(c, " · 还差 ", " · 還差 ", " · missing ") + Gen.f(g - a, 0));
                });
        h("pace2speed", "配速换速度", "配速換速度", "Pace to speed",
                "每公里几分钟换成每小时几公里。", "每公里幾分鐘換成每小時幾公里。", "Minutes per km into km/h.",
                new Tool.In[]{in("配速（分钟/公里）", "配速（分鐘/公里）", "Minutes per km")},
                (c, in) -> {
                    double p = Gen.n(in, 0);
                    if (p <= 0) throw new IllegalArgumentException("zero");
                    return Gen.f(60 / p, 2) + " km/h";
                });
        h("fibre", "每日膳食纤维", "每日膳食纖維", "Daily fibre",
                "按每 1000 千卡 14 克估算。", "按每 1000 千卡 14 克估算。", "About 14 g per 1000 kcal.",
                new Tool.In[]{in("每日热量（千卡）", "每日熱量（千卡）", "Calories")},
                (c, in) -> Gen.f(Gen.n(in, 0) / 1000 * 14, 0) + L.t(c, " 克/天", " 克/天", " g/day"));
        h("sodium", "每日钠上限", "每日鈉上限", "Sodium limit",
                "给出 2000 毫克钠对应的食盐量。", "給出 2000 毫克鈉對應的食鹽量。", "Sodium limit and the salt it equals.",
                new Tool.In[]{in("每日钠（毫克）", "每日鈉（毫克）", "Sodium mg")},
                (c, in) -> {
                    double na = Gen.n(in, 0);
                    return Gen.f(na * 2.54, 0) + L.t(c, " 毫克食盐", " 毫克食鹽", " mg of salt");
                });
        h("horowitz", "运动后过量氧耗", "運動後過量氧耗", "EPOC estimate",
                "按运动时长与强度粗估额外消耗。", "按運動時長與強度粗估額外消耗。", "Rough after-burn from session length and intensity.",
                new Tool.In[]{in("运动分钟", "運動分鐘", "Minutes"), in("强度（1 低 / 2 中 / 3 高）", "強度（1 低 / 2 中 / 3 高）", "Intensity 1-3")},
                (c, in) -> {
                    double t = Gen.n(in, 0), k = Gen.n(in, 1);
                    if (k < 1 || k > 3) throw new IllegalArgumentException("range");
                    return Gen.f(t * k * 2.5, 0) + L.t(c, " 千卡（估算）", " 千卡（估算）", " kcal (estimate)");
                });
        h("bmi2", "BMI 变化多少", "BMI 變化多少", "BMI change",
                "体重变几公斤，BMI 变多少。", "體重變幾公斤，BMI 變多少。", "How much BMI moves with a weight change.",
                new Tool.In[]{in("身高（厘米）", "身高（公分）", "Height cm"), in("体重变化（千克）", "體重變化（公斤）", "Weight change kg")},
                (c, in) -> {
                    double h = Gen.n(in, 0) / 100, dw = Gen.n(in, 1);
                    if (h <= 0) throw new IllegalArgumentException("zero");
                    return "ΔBMI = " + Gen.f(dw / (h * h), 2);
                });
    }

    private static void money() {
        m("loan", "等额本息月供", "等額本息月付", "Mortgage payment",
                "按本金、年利率、年数算每月还多少。", "按本金、年利率、年數算每月還多少。", "Monthly payment on an amortising loan.",
                new Tool.In[]{in("本金", "本金", "Principal"), in("年利率（%）", "年利率（%）", "Annual rate %"),
                        in("年数", "年數", "Years")},
                (c, in) -> {
                    double p = Gen.n(in, 0), r = Gen.n(in, 1) / 100 / 12, n = Gen.n(in, 2) * 12;
                    if (p <= 0 || n <= 0) throw new IllegalArgumentException("range");
                    double pay = r == 0 ? p / n : p * r * Math.pow(1 + r, n) / (Math.pow(1 + r, n) - 1);
                    double total = pay * n;
                    return L.t(c, "每月 ", "每月 ", "Monthly ") + Gen.f(pay, 2)
                            + L.t(c, "\n总还款 ", "\n總還款 ", "\nTotal ") + Gen.f(total, 2)
                            + L.t(c, "\n利息合计 ", "\n利息合計 ", "\nInterest ") + Gen.f(total - p, 2);
                });
        m("loan2", "等额本金首月", "等額本金首月", "Equal principal",
                "等额本金方式，首月最高、逐月递减。", "等額本金方式，首月最高、逐月遞減。", "Equal-principal loans start high and fall.",
                new Tool.In[]{in("本金", "本金", "Principal"), in("年利率（%）", "年利率（%）", "Annual rate %"),
                        in("年数", "年數", "Years")},
                (c, in) -> {
                    double p = Gen.n(in, 0), r = Gen.n(in, 1) / 100 / 12, n = Gen.n(in, 2) * 12;
                    if (p <= 0 || n <= 0) throw new IllegalArgumentException("range");
                    double first = p / n + p * r;
                    double total = p * r * (n + 1) / 2 + p;
                    return L.t(c, "首月 ", "首月 ", "First month ") + Gen.f(first, 2)
                            + L.t(c, "\n末月 ", "\n末月 ", "\nLast month ") + Gen.f(p / n + p / n * r, 2)
                            + L.t(c, "\n利息合计 ", "\n利息合計 ", "\nInterest ") + Gen.f(total - p, 2);
                });
        m("compound", "复利终值", "複利終值", "Compound interest",
                "按本金、年利率、年数、复利次数算终值。", "按本金、年利率、年數、複利次數算終值。", "Future value with periodic compounding.",
                new Tool.In[]{in("本金", "本金", "Principal"), in("年利率（%）", "年利率（%）", "Rate %"),
                        in("年数", "年數", "Years"), in("每年复利次数", "每年複利次數", "Compounds per year", "例如 12")},
                (c, in) -> {
                    double p = Gen.n(in, 0), r = Gen.n(in, 1) / 100, y = Gen.n(in, 2), n = Gen.n(in, 3);
                    if (p <= 0 || y < 0 || n <= 0) throw new IllegalArgumentException("range");
                    double fv = p * Math.pow(1 + r / n, n * y);
                    return Gen.f(fv, 2) + L.t(c, "\n收益 ", "\n收益 ", "\nGain ") + Gen.f(fv - p, 2);
                });
        m("sip", "定投终值", "定投終值", "SIP future value",
                "每月定投，按年化收益算到期本息。", "每月定投，按年化收益算到期本息。", "Monthly contributions with an annual return.",
                new Tool.In[]{in("每月投入", "每月投入", "Monthly"), in("年化收益（%）", "年化收益（%）", "Return %"),
                        in("年数", "年數", "Years")},
                (c, in) -> {
                    double pmt = Gen.n(in, 0), r = Gen.n(in, 1) / 100 / 12, n = Gen.n(in, 2) * 12;
                    if (pmt <= 0 || n <= 0) throw new IllegalArgumentException("range");
                    double fv = r == 0 ? pmt * n : pmt * (Math.pow(1 + r, n) - 1) / r * (1 + r);
                    return Gen.f(fv, 2) + L.t(c, "\n本金合计 ", "\n本金合計 ", "\nContributed ") + Gen.f(pmt * n, 2);
                });
        m("cagr", "年化收益率", "年化收益率", "CAGR",
                "期初、期末和年数，算年化复合收益。", "期初、期末和年數，算年化複合收益。", "Compound annual growth from start and end values.",
                new Tool.In[]{in("期初", "期初", "Start"), in("期末", "期末", "End"), in("年数", "年數", "Years")},
                (c, in) -> {
                    double a = Gen.n(in, 0), b = Gen.n(in, 1), y = Gen.n(in, 2);
                    if (a <= 0 || y <= 0) throw new IllegalArgumentException("range");
                    return Gen.f((Math.pow(b / a, 1 / y) - 1) * 100, 2) + "%";
                });
        m("rule72", "72 法则", "72 法則", "Rule of 72",
                "按年化收益估算本金翻倍要几年。", "按年化收益估算本金翻倍要幾年。", "Years for money to double at a given return.",
                new Tool.In[]{in("年化收益（%）", "年化收益（%）", "Rate %")},
                (c, in) -> {
                    double r = Gen.n(in, 0);
                    if (r <= 0) throw new IllegalArgumentException("range");
                    return L.t(c, "约 ", "約 ", "About ") + Gen.f(72 / r, 1) + L.t(c, " 年翻倍", " 年翻倍", " years to double")
                            + L.t(c, "\n精确值 ", "\n精確值 ", "\nExact ") + Gen.f(Math.log(2) / Math.log(1 + r / 100), 1) + L.t(c, " 年", " 年", " years");
                });
        m("inflation", "通胀后购买力", "通膨後購買力", "Purchasing power",
                "现在的钱过几年值多少。", "現在的錢過幾年值多少。", "What today's money is worth after inflation.",
                new Tool.In[]{in("金额", "金額", "Amount"), in("通胀率（%）", "通膨率（%）", "Inflation %"), in("年数", "年數", "Years")},
                (c, in) -> {
                    double a = Gen.n(in, 0), r = Gen.n(in, 1) / 100, y = Gen.n(in, 2);
                    return Gen.f(a / Math.pow(1 + r, y), 2) + L.t(c, " 的购买力", " 的購買力", " of buying power");
                });
        m("save", "存钱目标月存额", "存錢目標月存額", "Monthly saving",
                "想在几年内存够目标金额，每月要存多少。", "想在幾年內存夠目標金額，每月要存多少。", "Monthly amount needed to reach a goal.",
                new Tool.In[]{in("目标金额", "目標金額", "Goal"), in("年化收益（%）", "年化收益（%）", "Return %"), in("年数", "年數", "Years")},
                (c, in) -> {
                    double g = Gen.n(in, 0), r = Gen.n(in, 1) / 100 / 12, n = Gen.n(in, 2) * 12;
                    if (g <= 0 || n <= 0) throw new IllegalArgumentException("range");
                    double pmt = r == 0 ? g / n : g * r / (Math.pow(1 + r, n) - 1);
                    return Gen.f(pmt, 2) + L.t(c, " /月", " /月", " per month");
                });
        m("rent", "租金回报率", "租金回報率", "Rental yield",
                "年租金除以房价，给出毛回报率。", "年租金除以房價，給出毛回報率。", "Annual rent over price.", 
                new Tool.In[]{in("月租金", "月租金", "Monthly rent"), in("房价", "房價", "Price")},
                (c, in) -> {
                    double r = Gen.n(in, 0), p = Gen.n(in, 1);
                    if (p <= 0) throw new IllegalArgumentException("zero");
                    return Gen.f(r * 12 / p * 100, 2) + "%";
                });
        m("tax.cn", "个税速算（简化）", "個稅速算（簡化）", "Income tax estimate",
                "按月收入与起征点粗算，不考虑专项扣除。", "按月收入與起徵點粗算，不考慮專項扣除。", "Rough monthly tax, ignoring deductions.",
                new Tool.In[]{in("月收入", "月收入", "Monthly income"), in("起征点", "起徵點", "Threshold", "例如 5000")},
                (c, in) -> {
                    double income = Gen.n(in, 0), th = Gen.n(in, 1);
                    double taxable = income - th - income * 0.1;
                    if (taxable <= 0) return L.t(c, "不用缴税", "不用繳稅", "No tax due");
                    double[] cut = {3000, 12000, 25000, 35000, 55000, 80000};
                    double[] rate = {0.03, 0.1, 0.2, 0.25, 0.3, 0.35, 0.45};
                    double[] quick = {0, 210, 1410, 2660, 4410, 7160, 15160};
                    int i = 0;
                    while (i < cut.length && taxable > cut[i]) i++;
                    double tax = taxable * rate[i] - quick[i];
                    return L.t(c, "应缴 ", "應繳 ", "Tax ") + Gen.f(tax, 2) + L.t(c, "\n到手约 ", "\n到手約 ", "\nNet ") + Gen.f(income - tax - income * 0.1, 2);
                });
        m("vat", "含税与不含税", "含稅與不含稅", "VAT in and out",
                "按税率在含税价和不含税价之间换算。", "按稅率在含稅價和不含稅價之間換算。", "Convert between tax-inclusive and exclusive prices.",
                new Tool.In[]{in("金额", "金額", "Amount"), in("税率（%）", "稅率（%）", "Rate %"), in("输入是否含税（1 含 / 2 不含）", "輸入是否含稅（1 含 / 2 不含）", "1 inclusive, 2 exclusive")},
                (c, in) -> {
                    double a = Gen.n(in, 0), r = Gen.n(in, 1) / 100;
                    boolean inc = Gen.n(in, 2) == 1;
                    double net = inc ? a / (1 + r) : a;
                    double gross = net * (1 + r);
                    return L.t(c, "不含税 ", "不含稅 ", "Net ") + Gen.f(net, 2)
                            + L.t(c, "\n税额 ", "\n稅額 ", "\nTax ") + Gen.f(gross - net, 2)
                            + L.t(c, "\n含税 ", "\n含稅 ", "\nGross ") + Gen.f(gross, 2);
                });
        m("discount", "折扣价", "折扣價", "Discounted price",
                "原价打折，看实付多少、省了多少。", "原價打折，看實付多少、省了多少。", "Price after a discount, and the saving.",
                new Tool.In[]{in("原价", "原價", "Price"), in("折扣（几折）", "折扣（幾折）", "Discount in tenths", "例如 7.5")},
                (c, in) -> {
                    double p = Gen.n(in, 0), d = Gen.n(in, 1);
                    if (d <= 0 || d > 10) throw new IllegalArgumentException("range");
                    double pay = p * d / 10;
                    return L.t(c, "实付 ", "實付 ", "Pay ") + Gen.f(pay, 2) + L.t(c, "\n省 ", "\n省 ", "\nSaved ") + Gen.f(p - pay, 2);
                });
        m("installment", "分期实际年化", "分期實際年化", "Instalment APR",
                "手续费按总额一次收，折算真实年化利率。", "手續費按總額一次收，折算真實年化利率。", "Fee on the whole amount, converted to a true APR.",
                new Tool.In[]{in("分期总额", "分期總額", "Amount"), in("月手续费（%）", "月手續費（%）", "Monthly fee %"), in("期数", "期數", "Months")},
                (c, in) -> {
                    double a = Gen.n(in, 0), f = Gen.n(in, 1) / 100, n = Gen.n(in, 2);
                    if (a <= 0 || n <= 0) throw new IllegalArgumentException("range");
                    double fee = a * f * n;
                    double apr = 24 * n * f / (n + 1);
                    return L.t(c, "总手续费 ", "總手續費 ", "Total fee ") + Gen.f(fee, 2)
                            + L.t(c, "\n实际年化约 ", "\n實際年化約 ", "\nTrue APR about ") + Gen.f(apr * 100, 2) + "%";
                });
        m("break.even", "盈亏平衡点", "損益平衡點", "Break-even",
                "固定成本除以单件毛利，算要卖多少件。", "固定成本除以單件毛利，算要賣多少件。", "Fixed cost over unit margin.",
                new Tool.In[]{in("固定成本", "固定成本", "Fixed cost"), in("售价", "售價", "Price"), in("单件成本", "單件成本", "Unit cost")},
                (c, in) -> {
                    double f = Gen.n(in, 0), p = Gen.n(in, 1), cst = Gen.n(in, 2);
                    double margin = p - cst;
                    if (margin <= 0) throw new IllegalArgumentException("margin");
                    return Gen.f(Math.ceil(f / margin), 0) + L.t(c, " 件", " 件", " units");
                });
        m("roi", "投资回报率", "投資回報率", "ROI",
                "收益减成本除以成本。", "收益減成本除以成本。", "Gain over cost.",
                new Tool.In[]{in("投入", "投入", "Cost"), in("产出", "產出", "Return")},
                (c, in) -> {
                    double cst = Gen.n(in, 0), ret = Gen.n(in, 1);
                    if (cst == 0) throw new IllegalArgumentException("zero");
                    return Gen.f((ret - cst) / Math.abs(cst) * 100, 2) + "%";
                });
        m("stock", "股票成本价", "股票成本價", "Average share cost",
                "两次买入的价格和数量，算摊薄成本。", "兩次買入的價格和數量，算攤薄成本。", "Weighted average cost of two purchases.",
                new Tool.In[]{in("第一次价格", "第一次價格", "Price 1"), in("第一次数量", "第一次數量", "Qty 1"),
                        in("第二次价格", "第二次價格", "Price 2"), in("第二次数量", "第二次數量", "Qty 2")},
                (c, in) -> {
                    double p1 = Gen.n(in, 0), q1 = Gen.n(in, 1), p2 = Gen.n(in, 2), q2 = Gen.n(in, 3);
                    if (q1 + q2 <= 0) throw new IllegalArgumentException("zero");
                    return Gen.f((p1 * q1 + p2 * q2) / (q1 + q2), 4);
                });
        m("stock.pnl", "股票盈亏", "股票盈虧", "Position P&L",
                "持仓成本与现价，算盈亏额和比例。", "持倉成本與現價，算盈虧額和比例。", "Profit and percentage for a position.",
                new Tool.In[]{in("成本价", "成本價", "Cost"), in("现价", "現價", "Now"), in("股数", "股數", "Shares")},
                (c, in) -> {
                    double cst = Gen.n(in, 0), now = Gen.n(in, 1), q = Gen.n(in, 2);
                    double pnl = (now - cst) * q;
                    return (pnl >= 0 ? "+" : "") + Gen.f(pnl, 2) + " (" + Gen.f((now / cst - 1) * 100, 2) + "%)";
                });
        m("fx.markup", "换汇加价", "換匯加價", "FX markup",
                "银行牌价与中间价的差，算实际成本。", "銀行牌價與中間價的差，算實際成本。", "Bank rate versus mid rate.",
                new Tool.In[]{in("中间价", "中間價", "Mid"), in("银行买入价", "銀行買入價", "Bank buy"), in("金额", "金額", "Amount")},
                (c, in) -> {
                    double mid = Gen.n(in, 0), bank = Gen.n(in, 1), a = Gen.n(in, 2);
                    if (mid <= 0) throw new IllegalArgumentException("zero");
                    double pct = (mid - bank) / mid * 100;
                    return L.t(c, "点差 ", "點差 ", "Spread ") + Gen.f(pct, 3) + "%"
                            + L.t(c, "\n多付 ", "\n多付 ", "\nExtra cost ") + Gen.f(a * pct / 100, 2);
                });
        m("tip", "小费与分账", "小費與分帳", "Tip and split",
                "账单加小费后几个人平摊。", "帳單加小費後幾個人平攤。", "Bill plus tip, split between people.",
                new Tool.In[]{in("账单", "帳單", "Bill"), in("小费（%）", "小費（%）", "Tip %"), in("人数", "人數", "People")},
                (c, in) -> {
                    double b = Gen.n(in, 0), t = Gen.n(in, 1), n = Gen.n(in, 2);
                    if (n <= 0) throw new IllegalArgumentException("zero");
                    double total = b * (1 + t / 100);
                    return L.t(c, "合计 ", "合計 ", "Total ") + Gen.f(total, 2)
                            + L.t(c, "\n每人 ", "\n每人 ", "\nEach ") + Gen.f(total / n, 2);
                });
        m("depreciate", "直线折旧", "直線折舊", "Straight-line depreciation",
                "原值减残值除以年限，每年折旧额。", "原值減殘值除以年限，每年折舊額。", "Annual depreciation by the straight-line method.",
                new Tool.In[]{in("原值", "原值", "Cost"), in("残值", "殘值", "Salvage"), in("年限", "年限", "Years")},
                (c, in) -> {
                    double cst = Gen.n(in, 0), s = Gen.n(in, 1), y = Gen.n(in, 2);
                    if (y <= 0) throw new IllegalArgumentException("zero");
                    return Gen.f((cst - s) / y, 2) + L.t(c, " /年", " /年", " per year");
                });
        m("salary", "涨薪后月薪", "調薪後月薪", "Raise",
                "按涨幅算新月薪和年薪。", "按漲幅算新月薪和年薪。", "New salary after a percentage raise.",
                new Tool.In[]{in("当前月薪", "目前月薪", "Monthly"), in("涨幅（%）", "漲幅（%）", "Raise %")},
                (c, in) -> {
                    double s = Gen.n(in, 0), r = Gen.n(in, 1);
                    return Gen.f(s * (1 + r / 100), 2) + L.t(c, " /月\n", " /月\n", " per month\n") + Gen.f(s * 12 * (1 + r / 100), 2) + L.t(c, " /年", " /年", " per year");
                });
        m("bill.split", "AA 分账", "AA 分帳", "Split bill",
                "总额加服务费，几个人分，零头归谁。", "總額加服務費，幾個人分，零頭歸誰。", "Split a bill with a service charge.",
                new Tool.In[]{in("总额", "總額", "Total"), in("服务费（%）", "服務費（%）", "Service %"), in("人数", "人數", "People")},
                (c, in) -> {
                    double t = Gen.n(in, 0), s = Gen.n(in, 1), n = Gen.n(in, 2);
                    if (n <= 0) throw new IllegalArgumentException("zero");
                    double total = t * (1 + s / 100);
                    double each = Math.ceil(total / n * 100) / 100;
                    return L.t(c, "每人 ", "每人 ", "Each ") + Gen.f(each, 2) + L.t(c, "\n合计 ", "\n合計 ", "\nTotal ") + Gen.f(total, 2);
                });
        m("credit.min", "最低还款成本", "最低還款成本", "Minimum payment cost",
                "按最低还款比例，估算还清要多久。", "按最低還款比例，估算還清要多久。", "How long minimum payments take.",
                new Tool.In[]{in("欠款", "欠款", "Balance"), in("年利率（%）", "年利率（%）", "APR %"), in("最低还款比例（%）", "最低還款比例（%）", "Minimum %")},
                (c, in) -> {
                    double bal = Gen.n(in, 0), apr = Gen.n(in, 1) / 100 / 12, minPct = Gen.n(in, 2) / 100;
                    if (bal <= 0 || minPct <= apr) throw new IllegalArgumentException("range");
                    int months = (int) Math.ceil(Math.log(minPct / (minPct - apr)) / Math.log(1 + apr));
                    return L.t(c, "约 ", "約 ", "About ") + months + L.t(c, " 个月还清", " 個月還清", " months to clear")
                            + L.t(c, "\n首月还款 ", "\n首月還款 ", "\nFirst payment ") + Gen.f(bal * minPct, 2);
                });
        m("goal.balance", "提前还款省多少", "提前還款省多少", "Early repayment",
                "一次还掉一笔，估算省下的利息。", "一次還掉一筆，估算省下的利息。", "Interest saved by a lump-sum payment.",
                new Tool.In[]{in("剩余本金", "剩餘本金", "Balance"), in("年利率（%）", "年利率（%）", "Rate %"),
                        in("剩余月数", "剩餘月數", "Months left"), in("提前还款额", "提前還款額", "Lump sum")},
                (c, in) -> {
                    double p = Gen.n(in, 0), r = Gen.n(in, 1) / 100 / 12, n = Gen.n(in, 2), lump = Gen.n(in, 3);
                    if (p <= 0 || n <= 0 || lump <= 0) throw new IllegalArgumentException("range");
                    if (lump >= p) return L.t(c, "一次还清，省下全部剩余利息约 ", "一次還清，省下全部剩餘利息約 ", "Paid off; saves about ") + Gen.f(p * r * n / 2, 2);
                    double save = lump * r * n / 2;
                    return L.t(c, "大约省息 ", "大約省息 ", "Saves about ") + Gen.f(save, 2);
                });
        m("unit.price", "单位价格比较", "單位價格比較", "Unit price",
                "两个规格哪个更划算。", "兩個規格哪個更划算。", "Which pack is cheaper per unit.",
                new Tool.In[]{in("A 价格", "A 價格", "Price A"), in("A 数量", "A 數量", "Qty A"),
                        in("B 价格", "B 價格", "Price B"), in("B 数量", "B 數量", "Qty B")},
                (c, in) -> {
                    double pa = Gen.n(in, 0), qa = Gen.n(in, 1), pb = Gen.n(in, 2), qb = Gen.n(in, 3);
                    if (qa <= 0 || qb <= 0) throw new IllegalArgumentException("zero");
                    double ua = pa / qa, ub = pb / qb;
                    return "A: " + Gen.f(ua, 3) + " /单位\nB: " + Gen.f(ub, 3) + " /单位\n"
                            + (ua < ub ? "A" : "B") + L.t(c, " 更划算", " 更划算", " is cheaper");
                });
        m("points", "积分价值", "積分價值", "Points value",
                "积分能抵多少钱，折合每万分的价值。", "積分能抵多少錢，折合每萬分的價值。", "Cash value of loyalty points.",
                new Tool.In[]{in("积分数", "積分數", "Points"), in("抵扣金额", "抵扣金額", "Cash value")},
                (c, in) -> {
                    double p = Gen.n(in, 0), v = Gen.n(in, 1);
                    if (p <= 0) throw new IllegalArgumentException("zero");
                    return Gen.f(v / p * 10000, 2) + L.t(c, " 元 / 万分", " 元 / 萬分", " per 10k points");
                });
        m("hourly", "时薪折算", "時薪折算", "Hourly rate",
                "月薪按工时折成时薪。", "月薪按工時折成時薪。", "Monthly salary into an hourly rate.",
                new Tool.In[]{in("月薪", "月薪", "Monthly"), in("每周工时", "每週工時", "Hours per week")},
                (c, in) -> {
                    double m = Gen.n(in, 0), h = Gen.n(in, 1);
                    if (h <= 0) throw new IllegalArgumentException("zero");
                    return Gen.f(m / (h * 4.345), 2) + L.t(c, " /小时", " /小時", " per hour");
                });
        m("fund", "基金份额与成本", "基金份額與成本", "Fund units",
                "申购金额和净值，算份额和手续费。", "申購金額和淨值，算份額和手續費。", "Units bought and the fee.",
                new Tool.In[]{in("申购金额", "申購金額", "Amount"), in("净值", "淨值", "NAV"), in("手续费（%）", "手續費（%）", "Fee %")},
                (c, in) -> {
                    double a = Gen.n(in, 0), nav = Gen.n(in, 1), f = Gen.n(in, 2) / 100;
                    if (nav <= 0) throw new IllegalArgumentException("zero");
                    double net = a / (1 + f);
                    return L.t(c, "净申购 ", "淨申購 ", "Net ") + Gen.f(net, 2)
                            + L.t(c, "\n份额 ", "\n份額 ", "\nUnits ") + Gen.f(net / nav, 4)
                            + L.t(c, "\n手续费 ", "\n手續費 ", "\nFee ") + Gen.f(a - net, 2);
                });
        m("car.loan", "车贷月供", "車貸月付", "Car loan",
                "含首付的车贷月供估算。", "含首付的車貸月付估算。", "Car loan payment with a down payment.",
                new Tool.In[]{in("车价", "車價", "Price"), in("首付", "首付", "Down"), in("年利率（%）", "年利率（%）", "Rate %"), in("年数", "年數", "Years")},
                (c, in) -> {
                    double p = Gen.n(in, 0) - Gen.n(in, 1), r = Gen.n(in, 2) / 100 / 12, n = Gen.n(in, 3) * 12;
                    if (p <= 0 || n <= 0) throw new IllegalArgumentException("range");
                    double pay = r == 0 ? p / n : p * r * Math.pow(1 + r, n) / (Math.pow(1 + r, n) - 1);
                    return Gen.f(pay, 2) + L.t(c, " /月", " /月", " per month");
                });
        m("savings.rate", "存款利息", "存款利息", "Deposit interest",
                "单利计算到期利息和本息合计。", "單利計算到期利息和本息合計。", "Simple interest on a deposit.",
                new Tool.In[]{in("本金", "本金", "Principal"), in("年利率（%）", "年利率（%）", "Rate %"), in("月数", "月數", "Months")},
                (c, in) -> {
                    double p = Gen.n(in, 0), r = Gen.n(in, 1) / 100, m = Gen.n(in, 2);
                    double interest = p * r * m / 12;
                    return L.t(c, "利息 ", "利息 ", "Interest ") + Gen.f(interest, 2) + L.t(c, "\n本息 ", "\n本息 ", "\nTotal ") + Gen.f(p + interest, 2);
                });
        m("bond", "债券到期收益", "債券到期收益", "Bond yield",
                "买入价、面值、票息、年数，算年化。", "買入價、面值、票息、年數，算年化。", "Annualised yield to maturity, roughly.",
                new Tool.In[]{in("买入价", "買入價", "Price"), in("面值", "面值", "Face"), in("票息（%）", "票息（%）", "Coupon %"), in("年数", "年數", "Years")},
                (c, in) -> {
                    double p = Gen.n(in, 0), f = Gen.n(in, 1), cpn = Gen.n(in, 2) / 100, y = Gen.n(in, 3);
                    if (p <= 0 || y <= 0) throw new IllegalArgumentException("range");
                    double annual = (f * cpn + (f - p) / y) / ((f + p) / 2);
                    return Gen.f(annual * 100, 2) + "%";
                });
    }

    private static void life() {
        l("fuel", "油费计算", "油費計算", "Fuel cost",
                "按里程、油耗、油价算一趟要多少油钱。", "按里程、油耗、油價算一趟要多少油錢。", "Fuel cost from distance, consumption and price.",
                new Tool.In[]{in("里程（公里）", "里程（公里）", "Distance km"), in("油耗（升/百公里）", "油耗（升/百公里）", "L per 100 km"),
                        in("油价（元/升）", "油價（元/升）", "Price per litre")},
                (c, in) -> {
                    double d = Gen.n(in, 0), f = Gen.n(in, 1), p = Gen.n(in, 2);
                    double l = d / 100 * f;
                    return Gen.f(l, 2) + L.t(c, " 升 · ", " 升 · ", " L · ") + Gen.f(l * p, 2) + L.t(c, " 元", " 元", " yuan");
                });
        l("power.cost", "电费计算", "電費計算", "Electricity cost",
                "功率、小时、电价，算用多少度花多少钱。", "功率、小時、電價，算用多少度花多少錢。", "kWh and cost from watts and hours.",
                new Tool.In[]{in("功率（瓦）", "功率（瓦）", "Watts"), in("小时", "小時", "Hours"), in("电价（元/度）", "電價（元/度）", "Price per kWh")},
                (c, in) -> {
                    double w = Gen.n(in, 0), h = Gen.n(in, 1), p = Gen.n(in, 2);
                    double kwh = w * h / 1000;
                    return Gen.f(kwh, 3) + L.t(c, " 度 · ", " 度 · ", " kWh · ") + Gen.f(kwh * p, 2) + L.t(c, " 元", " 元", " yuan");
                });
        l("ac", "空调匹数", "空調匹數", "Air conditioner size",
                "按房间面积估算需要的制冷量。", "按房間面積估算需要的製冷量。", "Cooling capacity for a room size.",
                new Tool.In[]{in("面积（平方米）", "面積（平方公尺）", "Area m²"), in("每平方所需（瓦）", "每平方所需（瓦）", "Watts per m²", "默认 150")},
                (c, in) -> {
                    double a = Gen.n(in, 0);
                    double per = Gen.s(in, 1).trim().isEmpty() ? 150 : Gen.n(in, 1);
                    double w = a * per;
                    return Gen.f(w, 0) + L.t(c, " 瓦", " 瓦", " W") + "（≈" + Gen.f(w / 2324, 1) + L.t(c, " 匹）", " 匹）", " hp)");
                });
        l("paint", "油漆用量", "油漆用量", "Paint needed",
                "墙面面积除以每升涂刷面积，算要买几升。", "牆面面積除以每升塗刷面積，算要買幾升。", "Litres of paint for a wall area.",
                new Tool.In[]{in("墙面面积（平方米）", "牆面面積（平方公尺）", "Wall area m²"), in("每升涂刷（平方米）", "每升塗刷（平方公尺）", "m² per litre", "默认 10"), in("涂刷遍数", "塗刷遍數", "Coats", "默认 2")},
                (c, in) -> {
                    double a = Gen.n(in, 0);
                    double per = Gen.s(in, 1).trim().isEmpty() ? 10 : Gen.n(in, 1);
                    double coats = Gen.s(in, 2).trim().isEmpty() ? 2 : Gen.n(in, 2);
                    return Gen.f(a * coats / per, 1) + L.t(c, " 升", " 升", " L");
                });
        l("tile", "瓷砖数量", "瓷磚數量", "Tiles needed",
                "按面积和单块尺寸算块数，含 8% 损耗。", "按面積和單塊尺寸算塊數，含 8% 損耗。", "Tile count with 8% waste.",
                new Tool.In[]{in("面积（平方米）", "面積（平方公尺）", "Area m²"), in("砖长（厘米）", "磚長（公分）", "Tile length cm"), in("砖宽（厘米）", "磚寬（公分）", "Tile width cm")},
                (c, in) -> {
                    double a = Gen.n(in, 0), w = Gen.n(in, 1) / 100, h = Gen.n(in, 2) / 100;
                    if (w <= 0 || h <= 0) throw new IllegalArgumentException("zero");
                    double n = a / (w * h) * 1.08;
                    return Gen.f(Math.ceil(n), 0) + L.t(c, " 块（含损耗）", " 塊（含損耗）", " tiles including waste");
                });
        l("carpet", "地毯面积", "地毯面積", "Carpet area",
                "房间长宽算面积和周长。", "房間長寬算面積和周長。", "Area and perimeter of a room.",
                new Tool.In[]{in("长（米）", "長（公尺）", "Length m"), in("宽（米）", "寬（公尺）", "Width m")},
                (c, in) -> {
                    double a = Gen.n(in, 0), b = Gen.n(in, 1);
                    return Gen.f(a * b, 2) + " m²\n" + Gen.f(2 * (a + b), 2) + " m";
                });
        l("rice", "米饭水米比例", "米飯水米比例", "Rice and water",
                "按米量算水量，默认 1:1.2。", "按米量算水量，預設 1:1.2。", "Water for rice at 1:1.2.",
                new Tool.In[]{in("米量（杯）", "米量（杯）", "Cups of rice"), in("水米比", "水米比", "Ratio", "默认 1.2")},
                (c, in) -> {
                    double r = Gen.n(in, 0);
                    double k = Gen.s(in, 1).trim().isEmpty() ? 1.2 : Gen.n(in, 1);
                    return Gen.f(r * k, 2) + L.t(c, " 杯水", " 杯水", " cups of water");
                });
        l("coffee", "手冲咖啡粉水比", "手沖咖啡粉水比", "Pour-over ratio",
                "按粉量和比例算注水量。", "按粉量和比例算注水量。", "Water for a coffee dose.",
                new Tool.In[]{in("粉量（克）", "粉量（克）", "Grounds g"), in("比例 1:N", "比例 1:N", "Ratio 1:N", "默认 16")},
                (c, in) -> {
                    double g = Gen.n(in, 0);
                    double n = Gen.s(in, 1).trim().isEmpty() ? 16 : Gen.n(in, 1);
                    return Gen.f(g * n, 0) + L.t(c, " ml 水", " ml 水", " ml of water");
                });
        l("dough", "面团含水量", "麵團含水量", "Dough hydration",
                "按面粉量和水比算总重与含水量。", "按麵粉量和水比算總重與含水量。", "Dough weight and hydration.",
                new Tool.In[]{in("面粉（克）", "麵粉（克）", "Flour g"), in("含水量（%）", "含水量（%）", "Hydration %", "默认 65")},
                (c, in) -> {
                    double f = Gen.n(in, 0), h = Gen.n(in, 1);
                    double water = f * h / 100;
                    return Gen.f(water, 0) + L.t(c, " 克水 · 总重 ", " 克水 · 總重 ", " g water · total ") + Gen.f(f + water, 0) + " g";
                });
        l("oven", "烤箱温度换算", "烤箱溫度換算", "Oven temperature",
                "摄氏度与华氏度互转，顺带给气炸锅建议。", "攝氏度與華氏度互轉，順帶給氣炸鍋建議。", "Celsius and Fahrenheit, plus an air-fryer hint.",
                new Tool.In[]{in("温度", "溫度", "Temperature"), in("单位（1 摄氏，2 华氏）", "單位（1 攝氏，2 華氏）", "1 C, 2 F")},
                (c, in) -> {
                    double t = Gen.n(in, 0);
                    boolean cels = Gen.n(in, 1) == 1;
                    double cc = cels ? t : (t - 32) * 5 / 9;
                    return Gen.f(cc, 0) + " °C\n" + Gen.f(cc * 9 / 5 + 32, 0) + " °F"
                            + L.t(c, "\n气炸锅约 ", "\n氣炸鍋約 ", "\nAir fryer about ") + Gen.f(cc - 20, 0) + " °C";
                });
        l("dog.age", "狗狗年龄换算", "狗狗年齡換算", "Dog years",
                "按前两年各 12 岁、之后每年 4 岁估算。", "按前兩年各 12 歲、之後每年 4 歲估算。", "Two years for the first two, four a year after.",
                new Tool.In[]{in("狗龄（年）", "狗齡（年）", "Dog years")},
                (c, in) -> {
                    double y = Gen.n(in, 0);
                    double human = y <= 2 ? y * 12 : 24 + (y - 2) * 4;
                    return Gen.f(human, 1) + L.t(c, " 人类岁", " 人類歲", " human years");
                });
        l("cat.age", "猫猫年龄换算", "貓貓年齡換算", "Cat years",
                "第一年 15 岁、第二年 24 岁，之后每年 4 岁。", "第一年 15 歲、第二年 24 歲，之後每年 4 歲。", "15, 24, then four per year.",
                new Tool.In[]{in("猫龄（年）", "貓齡（年）", "Cat years")},
                (c, in) -> {
                    double y = Gen.n(in, 0);
                    double human = y <= 1 ? y * 15 : y <= 2 ? 24 : 24 + (y - 2) * 4;
                    return Gen.f(human, 1) + L.t(c, " 人类岁", " 人類歲", " human years");
                });
        l("fish.tank", "鱼缸水量", "魚缸水量", "Tank volume",
                "长宽高算水体升数，含底砂扣除建议。", "長寬高算水體升數，含底砂扣除建議。", "Litres in a tank from its dimensions.",
                new Tool.In[]{in("长（厘米）", "長（公分）", "Length cm"), in("宽（厘米）", "寬（公分）", "Width cm"), in("水位高（厘米）", "水位高（公分）", "Water height cm")},
                (c, in) -> {
                    double v = Gen.n(in, 0) * Gen.n(in, 1) * Gen.n(in, 2) / 1000;
                    return Gen.f(v, 1) + L.t(c, " 升（约）", " 升（約）", " L (approx)");
                });
        l("pot", "花盆用土量", "花盆用土量", "Potting soil",
                "按盆口直径和深度估算要买多少升土。", "按盆口直徑和深度估算要買多少升土。", "Litres of soil for a pot.",
                new Tool.In[]{in("直径（厘米）", "直徑（公分）", "Diameter cm"), in("深度（厘米）", "深度（公分）", "Depth cm")},
                (c, in) -> {
                    double r = Gen.n(in, 0) / 2 / 100, h = Gen.n(in, 1) / 100;
                    return Gen.f(Math.PI * r * r * h * 1000, 1) + L.t(c, " 升", " 升", " L");
                });
        l("battery", "充电时间估算", "充電時間估算", "Charging time",
                "电池容量和充电功率，算理论充满时间。", "電池容量和充電功率，算理論充滿時間。", "Theoretical charging time.",
                new Tool.In[]{in("电池容量（毫安时）", "電池容量（毫安時）", "mAh"), in("充电功率（瓦）", "充電功率（瓦）", "Watts"), in("电压（伏）", "電壓（伏）", "Volts", "默认 3.8")},
                (c, in) -> {
                    double mah = Gen.n(in, 0), w = Gen.n(in, 1);
                    double v = Gen.s(in, 2).trim().isEmpty() ? 3.8 : Gen.n(in, 2);
                    if (w <= 0) throw new IllegalArgumentException("zero");
                    double hours = mah / 1000 * v / w * 1.15;
                    return Gen.f(hours, 2) + L.t(c, " 小时（含损耗）", " 小時（含損耗）", " h including losses");
                });
        l("print", "打印成本", "列印成本", "Print cost",
                "页数乘以单页成本，含纸张和墨。", "頁數乘以單頁成本，含紙張和墨。", "Cost per print job.",
                new Tool.In[]{in("页数", "頁數", "Pages"), in("单页纸钱", "單頁紙錢", "Paper cost"), in("单页墨钱", "單頁墨錢", "Ink cost")},
                (c, in) -> {
                    double n = Gen.n(in, 0), p = Gen.n(in, 1), i = Gen.n(in, 2);
                    return Gen.f(n * (p + i), 2) + L.t(c, " 元", " 元", " yuan");
                });
        l("luggage", "行李额判断", "行李額判斷", "Baggage allowance",
                "按重量和件数看是否超限。", "按重量和件數看是否超限。", "Check weight and pieces against a limit.",
                new Tool.In[]{in("件数", "件數", "Pieces"), in("总重量（千克）", "總重量（公斤）", "Total kg"),
                        in("限件数", "限件數", "Pieces allowed"), in("限重（千克）", "限重（公斤）", "Kg allowed")},
                (c, in) -> {
                    double n = Gen.n(in, 0), kg = Gen.n(in, 1), ln = Gen.n(in, 2), lk = Gen.n(in, 3);
                    StringBuilder sb = new StringBuilder();
                    if (n > ln) sb.append(L.t(c, "件数超 ", "件數超 ", "Over by ")).append(Gen.f(n - ln, 0)).append(L.t(c, " 件\n", " 件\n", " pieces\n"));
                    if (kg > lk) sb.append(L.t(c, "重量超 ", "重量超 ", "Over by ")).append(Gen.f(kg - lk, 1)).append(" kg");
                    return sb.length() == 0 ? L.t(c, "没超，放心托运", "沒超，放心託運", "Within limits") : sb.toString().trim();
                });
        l("timezone", "时差换算", "時差換算", "Time difference",
                "两个时区之间差几个小时，几点对几点。", "兩個時區之間差幾個小時，幾點對幾點。", "Hours between two offsets.",
                new Tool.In[]{in("本地小时（0-23）", "本地小時（0-23）", "Local hour"), in("时差（小时）", "時差（小時）", "Offset hours", "例如 +8 或 -5")},
                (c, in) -> {
                    double h = Gen.n(in, 0), off = Gen.n(in, 1);
                    double t = h + off;
                    while (t < 0) t += 24;
                    while (t >= 24) t -= 24;
                    return String.format(Locale.US, "%02d:00", (int) t);
                });
        l("spf", "防晒可用时长", "防曬可用時長", "Sunscreen time",
                "SPF 乘以裸晒耐受分钟，估算补涂间隔。", "SPF 乘以裸曬耐受分鐘，估算補塗間隔。", "SPF times unprotected burn time.",
                new Tool.In[]{in("SPF", "SPF", "SPF"), in("裸晒耐受（分钟）", "裸曬耐受（分鐘）", "Minutes unprotected", "默认 15")},
                (c, in) -> {
                    double spf = Gen.n(in, 0);
                    double min = Gen.s(in, 1).trim().isEmpty() ? 15 : Gen.n(in, 1);
                    return Gen.f(spf * min / 60, 1) + L.t(c, " 小时（建议更短）", " 小時（建議更短）", " h (reapply sooner)");
                });
        l("split.weight", "快递体积重", "快遞體積重", "Volumetric weight",
                "长宽高除以 6000，和实重取大者。", "長寬高除以 6000，和實重取大者。", "Length×width×height over 6000, versus actual weight.",
                new Tool.In[]{in("长（厘米）", "長（公分）", "Length cm"), in("宽（厘米）", "寬（公分）", "Width cm"),
                        in("高（厘米）", "高（公分）", "Height cm"), in("实重（千克）", "實重（公斤）", "Actual kg")},
                (c, in) -> {
                    double vol = Gen.n(in, 0) * Gen.n(in, 1) * Gen.n(in, 2) / 6000;
                    double act = Gen.n(in, 3);
                    double bill = Math.max(vol, act);
                    return L.t(c, "体积重 ", "體積重 ", "Volumetric ") + Gen.f(vol, 2) + " kg"
                            + L.t(c, "\n计费重 ", "\n計費重 ", "\nChargeable ") + Gen.f(bill, 2) + " kg";
                });
        l("tip2", "服务费与税", "服務費與稅", "Service and tax",
                "账单加服务费和税，算最终价格。", "帳單加服務費和稅，算最終價格。", "Bill plus service and tax.",
                new Tool.In[]{in("账单", "帳單", "Bill"), in("服务费（%）", "服務費（%）", "Service %"), in("税率（%）", "稅率（%）", "Tax %")},
                (c, in) -> {
                    double b = Gen.n(in, 0), s = Gen.n(in, 1), t = Gen.n(in, 2);
                    double total = b * (1 + s / 100) * (1 + t / 100);
                    return Gen.f(total, 2) + L.t(c, " 元", " 元", " yuan");
                });
        l("mileage", "每公里成本", "每公里成本", "Cost per km",
                "车价折旧加用车费用，折成每公里。", "車價折舊加用車費用，折成每公里。", "Depreciation and running cost per kilometre.",
                new Tool.In[]{in("车价", "車價", "Car price"), in("预计里程（万公里）", "預計里程（萬公里）", "Total 10k km"), in("每公里油费", "每公里油費", "Fuel per km")},
                (c, in) -> {
                    double p = Gen.n(in, 0), km = Gen.n(in, 1) * 10000, f = Gen.n(in, 2);
                    if (km <= 0) throw new IllegalArgumentException("zero");
                    return Gen.f(p / km + f, 3) + L.t(c, " 元/公里", " 元/公里", " yuan/km");
                });
        l("parking", "停车费估算", "停車費估算", "Parking cost",
                "按小时单价和时长算停车费，含免费时长。", "按小時單價和時長算停車費，含免費時長。", "Parking cost with a free period.",
                new Tool.In[]{in("每小时单价", "每小時單價", "Rate"), in("停放分钟", "停放分鐘", "Minutes"), in("免费分钟", "免費分鐘", "Free minutes", "默认 15")},
                (c, in) -> {
                    double r = Gen.n(in, 0), min = Gen.n(in, 1);
                    double free = Gen.s(in, 2).trim().isEmpty() ? 15 : Gen.n(in, 2);
                    double bill = Math.max(0, min - free);
                    double hours = Math.ceil(bill / 60);
                    return Gen.f(hours * r, 2) + L.t(c, " 元（", " 元（", " yuan (") + Gen.f(hours, 0) + L.t(c, " 小时）", " 小時）", " h)");
                });
        l("fuel.ev", "电车电费对比", "電車電費對比", "EV versus petrol",
                "同样里程，电车和油车各花多少。", "同樣里程，電車和油車各花多少。", "Energy cost for the same distance.",
                new Tool.In[]{in("里程（公里）", "里程（公里）", "Distance km"), in("电耗（度/百公里）", "電耗（度/百公里）", "kWh per 100 km"),
                        in("电价（元/度）", "電價（元/度）", "Price per kWh"), in("油耗（升/百公里）", "油耗（升/百公里）", "L per 100 km"),
                        in("油价（元/升）", "油價（元/升）", "Price per litre")},
                (c, in) -> {
                    double d = Gen.n(in, 0);
                    double ev = d / 100 * Gen.n(in, 1) * Gen.n(in, 2);
                    double oil = d / 100 * Gen.n(in, 3) * Gen.n(in, 4);
                    return L.t(c, "电车 ", "電車 ", "EV ") + Gen.f(ev, 2) + L.t(c, " 元\n油车 ", " 元\n油車 ", " yuan\nPetrol ") + Gen.f(oil, 2) + L.t(c, " 元\n省 ", " 元\n省 ", " yuan\nSave ") + Gen.f(oil - ev, 2);
                });
        l("party", "聚会备料", "聚會備料", "Party quantities",
                "按人数估算饮料和主食份量。", "按人數估算飲料和主食份量。", "Drinks and food for a headcount.",
                new Tool.In[]{in("人数", "人數", "People"), in("每人饮品（杯）", "每人飲品（杯）", "Drinks each", "默认 2")},
                (c, in) -> {
                    double n = Gen.n(in, 0);
                    double per = Gen.s(in, 1).trim().isEmpty() ? 2 : Gen.n(in, 1);
                    double cups = n * per;
                    return Gen.f(cups, 0) + L.t(c, " 杯饮品（约 ", " 杯飲品（約 ", " drinks (about ") + Gen.f(cups * 0.25, 1) + L.t(c, " 升）", " 升）", " L)");
                });
        l("gift", "红包金额拆分", "紅包金額拆分", "Red packet split",
                "总额和人数，算每人平均和余数。", "總額和人數，算每人平均和餘數。", "Average per person and the remainder.",
                new Tool.In[]{in("总额", "總額", "Total"), in("人数", "人數", "People")},
                (c, in) -> {
                    double t = Gen.n(in, 0), n = Gen.n(in, 1);
                    if (n <= 0) throw new IllegalArgumentException("zero");
                    double each = Math.floor(t / n * 100) / 100;
                    return L.t(c, "每人 ", "每人 ", "Each ") + Gen.f(each, 2) + L.t(c, "\n余 ", "\n餘 ", "\nLeft ") + Gen.f(t - each * n, 2);
                });
        l("battery.life", "续航估算", "續航估算", "Battery runtime",
                "电池容量和平均功率，算能用几小时。", "電池容量和平均功率，算能用幾小時。", "Hours from capacity and average draw.",
                new Tool.In[]{in("容量（毫安时）", "容量（毫安時）", "mAh"), in("平均电流（毫安）", "平均電流（毫安）", "mA")},
                (c, in) -> {
                    double c1 = Gen.n(in, 0), i = Gen.n(in, 1);
                    if (i <= 0) throw new IllegalArgumentException("zero");
                    return Gen.f(c1 / i * 0.85, 1) + L.t(c, " 小时（按 85% 可用）", " 小時（按 85% 可用）", " h at 85% usable");
                });
        l("water.bill", "水费估算", "水費估算", "Water bill",
                "按用水吨数和单价算水费。", "按用水噸數和單價算水費。", "Water cost from cubic metres.",
                new Tool.In[]{in("用水量（吨）", "用水量（噸）", "Cubic metres"), in("单价（元/吨）", "單價（元/噸）", "Price")},
                (c, in) -> Gen.f(Gen.n(in, 0) * Gen.n(in, 1), 2) + L.t(c, " 元", " 元", " yuan"));
        l("gas", "燃气费估算", "燃氣費估算", "Gas bill",
                "按用气量和单价算燃气费。", "按用氣量和單價算燃氣費。", "Gas cost from volume.",
                new Tool.In[]{in("用气量（立方米）", "用氣量（立方公尺）", "Cubic metres"), in("单价（元/立方）", "單價（元/立方）", "Price")},
                (c, in) -> Gen.f(Gen.n(in, 0) * Gen.n(in, 1), 2) + L.t(c, " 元", " 元", " yuan"));
        l("rent.split", "合租分摊", "合租分攤", "Rent split",
                "房租水电按房间面积或人数分摊。", "房租水電按房間面積或人數分攤。", "Split rent and utilities.",
                new Tool.In[]{in("房租", "房租", "Rent"), in("水电", "水電", "Utilities"), in("人数", "人數", "People")},
                (c, in) -> {
                    double r = Gen.n(in, 0), u = Gen.n(in, 1), n = Gen.n(in, 2);
                    if (n <= 0) throw new IllegalArgumentException("zero");
                    return L.t(c, "每人 ", "每人 ", "Each ") + Gen.f((r + u) / n, 2) + L.t(c, " 元", " 元", " yuan");
                });
        l("commute", "通勤时间成本", "通勤時間成本", "Commute cost",
                "每天通勤多久，一年浪费多少小时。", "每天通勤多久，一年浪費多少小時。", "Hours lost commuting per year.",
                new Tool.In[]{in("单程分钟", "單程分鐘", "Minutes one way"), in("每年工作天", "每年工作天", "Workdays", "默认 250")},
                (c, in) -> {
                    double m = Gen.n(in, 0);
                    double d = Gen.s(in, 1).trim().isEmpty() ? 250 : Gen.n(in, 1);
                    double hours = m * 2 * d / 60;
                    return Gen.f(hours, 0) + L.t(c, " 小时/年（约 ", " 小時/年（約 ", " h/year (about ") + Gen.f(hours / 24, 1) + L.t(c, " 天）", " 天）", " days)");
                });
        l("grocery", "每餐成本", "每餐成本", "Cost per meal",
                "一周菜钱除以餐数，算每餐花多少。", "一週菜錢除以餐數，算每餐花多少。", "Weekly grocery spend per meal.",
                new Tool.In[]{in("一周菜钱", "一週菜錢", "Weekly spend"), in("每天餐数", "每天餐數", "Meals per day", "默认 3"), in("人数", "人數", "People")},
                (c, in) -> {
                    double s = Gen.n(in, 0);
                    double m = Gen.s(in, 1).trim().isEmpty() ? 3 : Gen.n(in, 1);
                    double p = Gen.n(in, 2);
                    if (m <= 0 || p <= 0) throw new IllegalArgumentException("zero");
                    return Gen.f(s / (m * 7 * p), 2) + L.t(c, " 元/餐/人", " 元/餐/人", " per meal per person");
                });
        l("phone.plan", "套餐够不够", "套餐夠不夠", "Data plan check",
                "按月流量和套餐流量看超没超。", "按月流量和套餐流量看超沒超。", "Monthly data versus your plan.",
                new Tool.In[]{in("每月用流量（GB）", "每月用流量（GB）", "Used GB"), in("套餐流量（GB）", "套餐流量（GB）", "Plan GB")},
                (c, in) -> {
                    double u = Gen.n(in, 0), p = Gen.n(in, 1);
                    if (p <= 0) throw new IllegalArgumentException("zero");
                    return u <= p ? L.t(c, "还够，剩 ", "還夠，剩 ", "Enough, ") + Gen.f(p - u, 1) + " GB"
                            : L.t(c, "超了 ", "超了 ", "Over by ") + Gen.f(u - p, 1) + " GB";
                });
        l("sleep", "睡眠时长评价", "睡眠時長評價", "Sleep length",
                "按睡眠小时数给个简单评价。", "按睡眠小時數給個簡單評價。", "A quick verdict on sleep length.",
                new Tool.In[]{in("睡眠小时", "睡眠小時", "Hours")},
                (c, in) -> {
                    double h = Gen.n(in, 0);
                    String v = h < 5 ? L.t(c, "太少了，注意补觉", "太少了，注意補覺", "Too little")
                            : h < 7 ? L.t(c, "偏少", "偏少", "A bit short")
                            : h <= 9 ? L.t(c, "合适", "合適", "About right") : L.t(c, "偏多", "偏多", "A bit long");
                    return Gen.f(h, 1) + L.t(c, " 小时 · ", " 小時 · ", " h · ") + v;
                });
        l("water.intake", "喝水提醒次数", "喝水提醒次數", "Water reminders",
                "把每日水量拆成每次一杯，看要喝几次。", "把每日水量拆成每次一杯，看要喝幾次。", "How many cups make up your target.",
                new Tool.In[]{in("每日水量（毫升）", "每日水量（毫升）", "ml per day"), in("每次（毫升）", "每次（毫升）", "Per cup", "默认 250")},
                (c, in) -> {
                    double t = Gen.n(in, 0);
                    double p = Gen.s(in, 1).trim().isEmpty() ? 250 : Gen.n(in, 1);
                    if (p <= 0) throw new IllegalArgumentException("zero");
                    return Gen.f(Math.ceil(t / p), 0) + L.t(c, " 杯", " 杯", " cups");
                });
        l("bag", "行李箱尺寸判断", "行李箱尺寸判斷", "Cabin bag check",
                "长宽高之和是否超过登机箱限制。", "長寬高之和是否超過登機箱限制。", "Whether the dimensions fit a cabin limit.",
                new Tool.In[]{in("长（厘米）", "長（公分）", "Length cm"), in("宽（厘米）", "寬（公分）", "Width cm"),
                        in("高（厘米）", "高（公分）", "Height cm"), in("限三边和", "限三邊和", "Sum limit", "默认 115")},
                (c, in) -> {
                    double s = Gen.n(in, 0) + Gen.n(in, 1) + Gen.n(in, 2);
                    double lim = Gen.s(in, 3).trim().isEmpty() ? 115 : Gen.n(in, 3);
                    return Gen.f(s, 0) + " cm · " + (s <= lim ? L.t(c, "可以登机", "可以登機", "Fits the cabin") : L.t(c, "超了 ", "超了 ", "Over by ") + Gen.f(s - lim, 0) + " cm");
                });
        l("solar", "太阳能发电估算", "太陽能發電估算", "Solar output",
                "按板面积、效率和日照小时估算日发电量。", "按板面積、效率和日照小時估算日發電量。", "Daily kWh from panel area, efficiency and sun hours.",
                new Tool.In[]{in("面积（平方米）", "面積（平方公尺）", "Area m²"), in("效率（%）", "效率（%）", "Efficiency %", "默认 20"), in("日照小时", "日照小時", "Sun hours", "默认 4")},
                (c, in) -> {
                    double a = Gen.n(in, 0);
                    double e = Gen.s(in, 1).trim().isEmpty() ? 20 : Gen.n(in, 1);
                    double h = Gen.s(in, 2).trim().isEmpty() ? 4 : Gen.n(in, 2);
                    return Gen.f(a * 1000 * e / 100 * h / 1000, 2) + L.t(c, " 度/天", " 度/天", " kWh per day");
                });
        l("pizza", "披萨性价比", "披薩性價比", "Pizza value",
                "两个尺寸哪个每平方厘米更便宜。", "兩個尺寸哪個每平方公分更便宜。", "Which pizza is cheaper per cm².",
                new Tool.In[]{in("小份直径（厘米）", "小份直徑（公分）", "Small diameter"), in("小份价格", "小份價格", "Small price"),
                        in("大份直径（厘米）", "大份直徑（公分）", "Large diameter"), in("大份价格", "大份價格", "Large price")},
                (c, in) -> {
                    double d1 = Gen.n(in, 0), p1 = Gen.n(in, 1), d2 = Gen.n(in, 2), p2 = Gen.n(in, 3);
                    double a1 = Math.PI * d1 * d1 / 4, a2 = Math.PI * d2 * d2 / 4;
                    double u1 = p1 / a1, u2 = p2 / a2;
                    return L.t(c, "小份 ", "小份 ", "Small ") + Gen.f(u1, 3) + L.t(c, " 元/cm²\n大份 ", " 元/cm²\n大份 ", " per cm²\nLarge ")
                            + Gen.f(u2, 3) + L.t(c, " 元/cm²\n", " 元/cm²\n", " per cm²\n")
                            + (u1 < u2 ? L.t(c, "小份更划算", "小份更划算", "Small is better value") : L.t(c, "大份更划算", "大份更划算", "Large is better value"));
                });
        l("plant", "浇水频率", "澆水頻率", "Watering frequency",
                "按温度和盆大小给个浇水间隔建议。", "按溫度和盆大小給個澆水間隔建議。", "Watering interval from temperature and pot size.",
                new Tool.In[]{in("气温（摄氏）", "氣溫（攝氏）", "Temperature C"), in("盆径（厘米）", "盆徑（公分）", "Pot cm")},
                (c, in) -> {
                    double t = Gen.n(in, 0), d = Gen.n(in, 1);
                    double days = Math.max(1, Math.round(14 - t / 3 - d / 5));
                    return L.t(c, "约 ", "約 ", "About ") + Gen.f(days, 0) + L.t(c, " 天浇一次", " 天澆一次", " days between waterings");
                });
        l("nap", "下午小睡建议", "下午小睡建議", "Nap length",
                "按睡眠周期给个不打盹过头的小睡时长。", "按睡眠週期給個不打盹過頭的小睡時長。", "A nap length that avoids grogginess.",
                new Tool.In[]{in("可用时间（分钟）", "可用時間（分鐘）", "Minutes available")},
                (c, in) -> {
                    double m = Gen.n(in, 0);
                    if (m < 10) return L.t(c, "眯 5 分钟就够", "瞇 5 分鐘就夠", "Five minutes is enough");
                    if (m < 30) return L.t(c, "睡 20 分钟", "睡 20 分鐘", "20 minutes");
                    if (m < 70) return L.t(c, "睡 20 分钟，别进深睡", "睡 20 分鐘，別進深睡", "20 minutes, stay out of deep sleep");
                    return L.t(c, "睡满 90 分钟一个周期", "睡滿 90 分鐘一個週期", "A full 90-minute cycle");
                });
        l("laundry", "洗衣液用量", "洗衣液用量", "Detergent dose",
                "按衣物重量和水质硬度调整用量。", "按衣物重量和水質硬度調整用量。", "Dose by load weight and water hardness.",
                new Tool.In[]{in("衣物重量（千克）", "衣物重量（公斤）", "Load kg"), in("硬度（1 软 / 2 中 / 3 硬）", "硬度（1 軟 / 2 中 / 3 硬）", "Hardness 1-3")},
                (c, in) -> {
                    double kg = Gen.n(in, 0), hd = Gen.n(in, 1);
                    if (hd < 1 || hd > 3) throw new IllegalArgumentException("range");
                    double ml = kg * 25 * (0.85 + hd * 0.15);
                    return Gen.f(ml, 0) + L.t(c, " ml", " ml", " ml");
                });
        l("sheet", "被套尺寸匹配", "被套尺寸匹配", "Duvet size",
                "按床宽给出常见被套尺寸建议。", "按床寬給出常見被套尺寸建議。", "Common duvet sizes for a bed width.",
                new Tool.In[]{in("床宽（厘米）", "床寬（公分）", "Bed width cm")},
                (c, in) -> {
                    double w = Gen.n(in, 0);
                    String s;
                    if (w < 110) s = "150×200 cm";
                    else if (w < 150) s = "200×230 cm";
                    else if (w < 190) s = "220×240 cm";
                    else s = "240×260 cm";
                    return s;
                });
        l("air", "空气净化适用面积", "空氣淨化適用面積", "Purifier coverage",
                "按 CADR 估算适用面积。", "按 CADR 估算適用面積。", "Room area a purifier can handle.",
                new Tool.In[]{in("CADR（立方米/小时）", "CADR（立方公尺/小時）", "CADR")},
                (c, in) -> Gen.f(Gen.n(in, 0) / 2.4, 0) + L.t(c, " 平方米", " 平方公尺", " m²"));
        l("fan", "风扇吹多远", "風扇吹多遠", "Fan throw",
                "按风扇直径和档位粗估送风距离。", "按風扇直徑和檔位粗估送風距離。", "Rough airflow throw from fan size.",
                new Tool.In[]{in("扇叶直径（厘米）", "扇葉直徑（公分）", "Blade cm"), in("档位（1-5）", "檔位（1-5）", "Speed 1-5")},
                (c, in) -> {
                    double d = Gen.n(in, 0), s = Gen.n(in, 1);
                    if (s < 1 || s > 5) throw new IllegalArgumentException("range");
                    return Gen.f(d * 0.25 * s, 1) + L.t(c, " 米左右", " 公尺左右", " m or so");
                });
    }
}
