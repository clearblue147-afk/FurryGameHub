package com.clearblue.metaldetect;

import android.content.Context;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 插件三语运行时词典：简中原文 -> 英文 / 繁体。只翻译含汉字的界面文案。 */
public final class Tr {
    private static final Map<String, String> EN = new HashMap<String, String>();
    private static final Map<String, String> TW = new HashMap<String, String>();
    private static final List<String> EN_KEYS = new ArrayList<String>();
    private static final List<String> TW_KEYS = new ArrayList<String>();
    private static final Map<Character, Character> TW_CHAR = new HashMap<Character, Character>();
    private static final Map<String, String> CACHE = new HashMap<String, String>();
    private static final String TW_FROM = "与专业丝为么乐仅仪会传伪体倾关准几动单厂参发变台号后响场声备娱实对导属峰币干并应开强归当录态总扫扰报择换据数断无时暂机标样检横没浅测灵点环现电画种竖类约线绘统继续缓观触计议记设误说读败贴踪转轴辅过这进连适选采钟钢铁铃铜铝银镍闭间阈随静页";
    private static final String TW_TO = "與專業絲爲麼樂僅儀會傳僞體傾關準幾動單廠參發變臺號後響場聲備娛實對導屬峯幣幹並應開強歸當錄態總掃擾報擇換據數斷無時暫機標樣檢橫沒淺測靈點環現電畫種豎類約線繪統繼續緩觀觸計議記設誤說讀敗貼蹤轉軸輔過這進連適選採鍾鋼鐵鈴銅鋁銀鎳閉間閾隨靜頁";

    static {
        init0();
        init1();
        for (int i = 0; i < TW_FROM.length(); i++) TW_CHAR.put(TW_FROM.charAt(i), TW_TO.charAt(i));
        sortKeys(EN_KEYS, EN);
        sortKeys(TW_KEYS, TW);
    }

    private static void init0() {
        EN.put("中", "Medium");
        EN.put("低", "Low");
        EN.put("强", "Strong");
        EN.put("高", "High");
        EN.put("关闭", "Close");
        EN.put("命中", "Hit.");
        EN.put("声音", "Sound");
        EN.put("外观", "Appearance");
        EN.put("接近", "Close");
        EN.put("暂停", "Pause");
        EN.put("校准", "Calibration");
        EN.put("横屏", "Screen");
        EN.put("浅色", "Light");
        EN.put("深色", "Dark");
        EN.put("竖屏", "Screen");
        EN.put("等待", "Wait");
        EN.put("继续", "Continue");
        EN.put("震动", "Vibration");
        EN.put("8 字", "8 Words");
        EN.put("不可靠", "Unreliable");
        EN.put("已停止", "Stopped");
        EN.put("知道了", "Okay.");
        EN.put("阈值 ", "threshold");
        EN.put("\n厂商：", "Vendor:");
        EN.put("\n精度：", "Precision:");
        EN.put("传感器：", "Sensors:");
        EN.put("使用说明", "Description of use");
        EN.put("停止探测", "Stop detection.");
        EN.put("加速度计", "Speed scale");
        EN.put("单手模式", "Single Hand Mode");
        EN.put("实时读数", "Read in real time");
        EN.put("尚未开始", "Not started");
        EN.put("已导出：", "Exported:");
        EN.put("开始探测", "Start detection.");
        EN.put("探测控制", "Detection control");
        EN.put("探测记录", "Detection records");
        EN.put("接近金属", "Approaching Metal");
        EN.put("无磁力计", "No magnetometer");
        EN.put("校准中…", "Calibration...");
        EN.put("校准归零", "Calibration to zero.");
        EN.put("磁场干扰", "Magnetic interference");
        EN.put("等待校准", "Waiting for calibration");
        EN.put("跟随系统", "Follow system");
        EN.put("退出单手", "Exit Single Hand");
        EN.put("金属探测", "Metal Detector");
        EN.put("8 字校准", "8 Word calibration");
        EN.put("Δ 当前 ", "Current");
        EN.put("基线 B₀", "Baseline B0");
        EN.put("导出失败：", "Export failed:");
        EN.put("无加速度计", "No accelerometer");
        EN.put("未发现金属", "No metal found");
        EN.put("标准 10", "Standard 10");
        EN.put("磁力计在线", "Magnetometers online");
        EN.put("设备与原理", "Equipment and rationale");
        EN.put("高灵敏 5", "Smart five.");
        EN.put("，无陀螺仪", "No gyro.");
        EN.put("\n姿态抑制：", "Posture:");
        EN.put(" + 陀螺仪", "+Gyroscope");
        EN.put("切 30 秒", "Cut 30 seconds");
        EN.put("切 5 分钟", "Cut 5 minutes");
        EN.put("基线自动跟踪", "Automatic baseline tracking");
        EN.put("导出 CSV", "Export CSV");
        EN.put("当前磁场 B", "Current magnetic field B");
        EN.put("抗干扰 25", "Anti-interference 25");
        EN.put("检测到金属!", "I've detected metal!");
        EN.put("磁场偏差曲线", "Magnetic field deviation curve");
        EN.put("    量程：", "Scale:");
        EN.put("导出 JSON", "Export JSON");
        EN.put("最近 30 秒", "Recent 30 seconds");
        EN.put("最近 5 分钟", "Recent 5 Minutes");
        EN.put("移动中，已忽略", "Moving, ignored");
        EN.put("自适应噪声阈值", "Self-adapted noise threshold");
        EN.put("设备没有磁力计", "The device has no magnetometer.");
        EN.put("金属探测怎么用", "How do metal detection work?");
        EN.put("姿态变化，已忽略", "Posture changes ignored");
        EN.put("峰值 Δ · 命中", "Peak, Zoo, hit.");
        EN.put("强信号！检测到金属", "Strong signal. I've got metal.");
        EN.put("校准中 %.1fs", "Calibration %.1fs");
        EN.put("命中时间线：暂无命中", "Timeline hit: missed");
        EN.put("8 字校准 %.1fs", "8 Word calibration %.1fs");
        EN.put("Δ 磁场偏差 (μT)", "Magnetic field deviation (miT)");
        EN.put("三轴 X / Y / Z", "Three-axis X/ Y / Z");
        EN.put("命中时间线（最新在前）\n", "Timeline hit (most recent)");
        EN.put("采样太少，保留原硬铁校准", "Too few samples. Keep the original hard iron calibration.");
        EN.put("%d / 动态 %d μT", "%d/ Dynamic %d μT");
        EN.put("8 字校准完成，重新取基线", "8 Word calibration completed and baselines retrieved");
        EN.put("转动幅度不足，保留原硬铁校准", "We're not moving enough. We'll keep the original iron calibration.");
        EN.put("灵敏度阈值（Δ 超过它就报警）", "Sensitivity threshold.");
        EN.put("磁力计法 · 实时地磁畸变检测", "Magnetometers. Real-time geomagnetic malformation detection.");
        EN.put("这台设备没有磁力计，无法探测金属", "This device has no magnetometer. It can't detect metal.");
        EN.put("缓慢转动手机画 8 字，约 8 秒", "Rolling mobile phone drawings 8 words, about 8 seconds");
        EN.put("选择浅色、深色，或跟随系统。切换后整页重绘。", "Select light, dark, or follow the system. Switches the entire page.");
        EN.put("    采样：SENSOR_DELAY_GAME", "Sample: SENSOR DELAY GAME");
        EN.put("5. 数据只保存在本机，可导出 CSV/JSON。", "5. Data are stored only in this machine and can be exported from CSV/JSON.");
        EN.put("硬铁校准：未校准，倾斜可能误报，建议点“8 字校准”", "Hard iron calibration: not calibrated, tilt may be misreported, recommendation point “8 word calibration”");
        EN.put("1. 进入页面先静止约 2 秒，自动校准基线 B₀。\n\n", "1. Access to the page will be static for approximately 2 seconds, automatically calibrating the baseline B0.");
        EN.put("本次探测  %s  ·  命中 %d  ·  峰值 %.1f μT", "%s %d %f %T");
        EN.put("硬铁校准：已保存  o = (%.1f, %.1f, %.1f) μT", "Hard iron calibration: saved o = (%1f, %1f, %1f) μT");
        EN.put("数据受传感器精度与环境磁场影响，仅供娱乐与辅助参考，不作为专业探测依据。", "Data are influenced by sensor accuracy and environmental magnetic fields and are used only for recreational and auxiliary purposes and not as a basis for professional detection.");
        EN.put("4. 铁、钢、镍最灵敏；金、银、铜、铝几乎测不到，也不能判断深度和金属种类。\n\n", "Iron, steel, nickel are the most sensitive; gold, silver, copper, aluminium can hardly be measured, nor can they be judged in depth or metal type.");
        EN.put("这台设备没有磁力计，无法进行金属探测。\n没有真实传感器数据时，页面不会伪造读数。", "The equipment had no magnetometer and could not be detected.\nThe page does not forge readings without real sensor data.");
        EN.put("2. 手机倾斜时 Δ 也变化？点“8 字校准”，慢慢转动手机画 8 字，约 8 秒。\n\n", "2. When the cell phone is tilted, so is it? Dot \"8\" calibration, slowly moving mobile phone drawing 8 words, about 8 seconds.");
        EN.put("3. 扫查时贴着物体表面缓慢平移，Δ 连续超过阈值并响铃才是命中；移动或翻转手机时报警会自动忽略。\n\n", "3. The object ' s surface is slowly smoothed when sweeps are carried out, and it is hit when successive thresholds are exceeded and the bell rings; the alarm is automatically ignored when mobile phones are moved or turned over.");
        EN.put("手机三轴磁力计测的是环境磁场（含地磁，通常 25–65 μT）。铁磁金属靠近时会扭曲地磁场，校正后的总强度 B 随之变化。\n\nB = √(x² + y² + z²)    Δ = |B − B₀|\n\nB₀ 是校准后的基线；Δ 连续超过阈值才判定“检测到金属”，同时触发声音、震动和屏幕提示。\n\n校准：进入页面先静止约 2 秒自动取基线。换位置或基线被拉偏时点“校准归零”。如果倾斜手机也会报警，点“8 字校准”转动手机采集硬铁偏移。\n\n扫查：手机贴着被查物体表面，沿表面缓慢平移（约 5 cm/s），Δ 跳升并伴随提示音就是命中点。\n\n灵敏：铁、钢、镍等铁磁金属最灵敏（硬币、螺丝、剪刀、钢筋都能测到）；金、银、铜、铝等非铁磁金属几乎不改变静态地磁，本方法对其不灵敏。\n\n干扰：磁铁、音箱、电机、无线充电板、金属桌面都会把基线拉偏；换位置重新校准即可。", "The three-axis magnetometer of the mobile phone is measured by the environmental magnetic field (geomagnetic, usually 25-65 μT). The iron and magnetic metal distorts the geomagnetic field as it approaches, and the calibrated total strength B changes.\n\nB = (x2 + y2 + z2)\n\nB0 is the baseline after calibration; Δ Δ `Metallic detected' after successive thresholds and triggers sound, vibration and screen tips.\n\nCalibration: Enter the page for approximately 2 seconds to automatically take the baseline. The change of location or baseline is slashed to the point of “correction to zero”. If the tilt cell phone also calls the police, click the 8-word calibration mobile phone to collect the hard iron deviation.\n\nScanning: Cell phones are attached to the surface of the object under examination, slowly smoothing down the surface (about 5 cm/s), and cylindrical jumps with hints are hit points.\n\nSensitivity: Iron magnets such as iron, steel, nickel are the most sensitive (coins, screws, scissors, steel bars can be detected); non-iron magnets such as gold, silver, copper, aluminium hardly change static geomagnetics, and this method is not sensitive to them.\n\nInterferences: Magnetics, acoustics, electrics, wireless charge boards, metal desktops all pull the baseline; re-correction is sufficient.");
        TW.put("中", "中");
        TW.put("低", "低");
        TW.put("强", "強");
        TW.put("高", "高");
        TW.put("关闭", "關閉");
        TW.put("命中", "命中");
        TW.put("声音", "聲音");
        TW.put("外观", "外觀");
        TW.put("接近", "接近");
        TW.put("暂停", "暫停");
        TW.put("校准", "校準");
        TW.put("横屏", "橫屏");
        TW.put("浅色", "淺色");
        TW.put("深色", "深色");
        TW.put("竖屏", "豎屏");
        TW.put("等待", "等待");
        TW.put("继续", "繼續");
        TW.put("震动", "震動");
        TW.put("8 字", "8 字");
        TW.put("不可靠", "不可靠");
        TW.put("已停止", "已停止");
        TW.put("知道了", "知道了");
        TW.put("阈值 ", "閾值 ");
        TW.put("\n厂商：", "\n廠商：");
        TW.put("\n精度：", "\n精度：");
        TW.put("传感器：", "感測器：");
        TW.put("使用说明", "使用說明");
        TW.put("停止探测", "停止探測");
        TW.put("加速度计", "加速度計");
        TW.put("单手模式", "單手模式");
        TW.put("实时读数", "實時讀數");
        TW.put("尚未开始", "尚未開始");
        TW.put("已导出：", "已匯出：");
        TW.put("开始探测", "開始探測");
        TW.put("探测控制", "探測控制");
        TW.put("探测记录", "探測記錄");
    }

    private static void init1() {
        TW.put("接近金属", "接近金屬");
        TW.put("无磁力计", "無磁力計");
        TW.put("校准中…", "校準中…");
        TW.put("校准归零", "校準歸零");
        TW.put("磁场干扰", "磁場干擾");
        TW.put("等待校准", "等待校準");
        TW.put("跟随系统", "跟隨系統");
        TW.put("退出单手", "退出單手");
        TW.put("金属探测", "金屬探測");
        TW.put("8 字校准", "8 字校準");
        TW.put("Δ 当前 ", "Δ 當前 ");
        TW.put("基线 B₀", "基線 B₀");
        TW.put("导出失败：", "匯出失敗：");
        TW.put("无加速度计", "無加速度計");
        TW.put("未发现金属", "未發現金屬");
        TW.put("标准 10", "標準 10");
        TW.put("磁力计在线", "磁力計線上");
        TW.put("设备与原理", "裝置與原理");
        TW.put("高灵敏 5", "高靈敏 5");
        TW.put("，无陀螺仪", "，無陀螺儀");
        TW.put("\n姿态抑制：", "\n姿態抑制：");
        TW.put(" + 陀螺仪", " + 陀螺儀");
        TW.put("切 30 秒", "切 30 秒");
        TW.put("切 5 分钟", "切 5 分鐘");
        TW.put("基线自动跟踪", "基線自動跟蹤");
        TW.put("导出 CSV", "匯出 CSV");
        TW.put("当前磁场 B", "當前磁場 B");
        TW.put("抗干扰 25", "抗干擾 25");
        TW.put("检测到金属!", "檢測到金屬!");
        TW.put("磁场偏差曲线", "磁場偏差曲線");
        TW.put("    量程：", "    量程：");
        TW.put("导出 JSON", "匯出 JSON");
        TW.put("最近 30 秒", "最近 30 秒");
        TW.put("最近 5 分钟", "最近 5 分鐘");
        TW.put("移动中，已忽略", "移動中，已忽略");
        TW.put("自适应噪声阈值", "自適應噪聲閾值");
        TW.put("设备没有磁力计", "裝置沒有磁力計");
        TW.put("金属探测怎么用", "金屬探測怎麼用");
        TW.put("姿态变化，已忽略", "姿態變化，已忽略");
        TW.put("峰值 Δ · 命中", "峰值 Δ · 命中");
        TW.put("强信号！检测到金属", "強訊號！檢測到金屬");
        TW.put("校准中 %.1fs", "校準中 %.1fs");
        TW.put("命中时间线：暂无命中", "命中時間線：暫無命中");
        TW.put("8 字校准 %.1fs", "8 字校準 %.1fs");
        TW.put("Δ 磁场偏差 (μT)", "Δ 磁場偏差 (μT)");
        TW.put("三轴 X / Y / Z", "三軸 X / Y / Z");
        TW.put("命中时间线（最新在前）\n", "命中時間線（最新在前）\n");
        TW.put("采样太少，保留原硬铁校准", "取樣太少，保留原硬鐵校準");
        TW.put("%d / 动态 %d μT", "%d / 動態 %d μT");
        TW.put("8 字校准完成，重新取基线", "8 字校準完成，重新取基線");
        TW.put("转动幅度不足，保留原硬铁校准", "轉動幅度不足，保留原硬鐵校準");
        TW.put("灵敏度阈值（Δ 超过它就报警）", "靈敏度閾值（Δ 超過它就報警）");
        TW.put("磁力计法 · 实时地磁畸变检测", "磁力計法 · 實時地磁畸變檢測");
        TW.put("这台设备没有磁力计，无法探测金属", "這臺裝置沒有磁力計，無法探測金屬");
        TW.put("缓慢转动手机画 8 字，约 8 秒", "緩慢轉動手機畫 8 字，約 8 秒");
        TW.put("选择浅色、深色，或跟随系统。切换后整页重绘。", "選擇淺色、深色，或跟隨系統。切換後整頁重繪。");
        TW.put("    采样：SENSOR_DELAY_GAME", "    取樣：SENSOR_DELAY_GAME");
        TW.put("5. 数据只保存在本机，可导出 CSV/JSON。", "5. 資料只儲存在本機，可匯出 CSV/JSON。");
        TW.put("硬铁校准：未校准，倾斜可能误报，建议点“8 字校准”", "硬鐵校準：未校準，傾斜可能誤報，建議點“8 字校準”");
        TW.put("1. 进入页面先静止约 2 秒，自动校准基线 B₀。\n\n", "1. 進入頁面先靜止約 2 秒，自動校準基線 B₀。\n\n");
        TW.put("本次探测  %s  ·  命中 %d  ·  峰值 %.1f μT", "本次探測  %s  ·  命中 %d  ·  峰值 %.1f μT");
        TW.put("硬铁校准：已保存  o = (%.1f, %.1f, %.1f) μT", "硬鐵校準：已儲存  o = (%.1f, %.1f, %.1f) μT");
        TW.put("数据受传感器精度与环境磁场影响，仅供娱乐与辅助参考，不作为专业探测依据。", "資料受感測器精度與環境磁場影響，僅供娛樂與輔助參考，不作為專業探測依據。");
        TW.put("4. 铁、钢、镍最灵敏；金、银、铜、铝几乎测不到，也不能判断深度和金属种类。\n\n", "4. 鐵、鋼、鎳最靈敏；金、銀、銅、鋁幾乎測不到，也不能判斷深度和金屬種類。\n\n");
        TW.put("这台设备没有磁力计，无法进行金属探测。\n没有真实传感器数据时，页面不会伪造读数。", "這臺裝置沒有磁力計，無法進行金屬探測。\n沒有真實感測器資料時，頁面不會偽造讀數。");
        TW.put("2. 手机倾斜时 Δ 也变化？点“8 字校准”，慢慢转动手机画 8 字，约 8 秒。\n\n", "2. 手機傾斜時 Δ 也變化？點“8 字校準”，慢慢轉動手機畫 8 字，約 8 秒。\n\n");
        TW.put("3. 扫查时贴着物体表面缓慢平移，Δ 连续超过阈值并响铃才是命中；移动或翻转手机时报警会自动忽略。\n\n", "3. 掃查時貼著物體表面緩慢平移，Δ 連續超過閾值並響鈴才是命中；移動或翻轉手機時報警會自動忽略。\n\n");
        TW.put("手机三轴磁力计测的是环境磁场（含地磁，通常 25–65 μT）。铁磁金属靠近时会扭曲地磁场，校正后的总强度 B 随之变化。\n\nB = √(x² + y² + z²)    Δ = |B − B₀|\n\nB₀ 是校准后的基线；Δ 连续超过阈值才判定“检测到金属”，同时触发声音、震动和屏幕提示。\n\n校准：进入页面先静止约 2 秒自动取基线。换位置或基线被拉偏时点“校准归零”。如果倾斜手机也会报警，点“8 字校准”转动手机采集硬铁偏移。\n\n扫查：手机贴着被查物体表面，沿表面缓慢平移（约 5 cm/s），Δ 跳升并伴随提示音就是命中点。\n\n灵敏：铁、钢、镍等铁磁金属最灵敏（硬币、螺丝、剪刀、钢筋都能测到）；金、银、铜、铝等非铁磁金属几乎不改变静态地磁，本方法对其不灵敏。\n\n干扰：磁铁、音箱、电机、无线充电板、金属桌面都会把基线拉偏；换位置重新校准即可。", "手機三軸磁力計測的是環境磁場（含地磁，通常 25–65 μT）。鐵磁金屬靠近時會扭曲地磁場，校正後的總強度 B 隨之變化。\n\nB = √(x² + y² + z²)    Δ = |B − B₀|\n\nB₀ 是校準後的基線；Δ 連續超過閾值才判定“檢測到金屬”，同時觸發聲音、震動和螢幕提示。\n\n校準：進入頁面先靜止約 2 秒自動取基線。換位置或基線被拉偏時點“校準歸零”。如果傾斜手機也會報警，點“8 字校準”轉動手機採集硬鐵偏移。\n\n掃查：手機貼著被查物體表面，沿表面緩慢平移（約 5 cm/s），Δ 跳升並伴隨提示音就是命中點。\n\n靈敏：鐵、鋼、鎳等鐵磁金屬最靈敏（硬幣、螺絲、剪刀、鋼筋都能測到）；金、銀、銅、鋁等非鐵磁金屬幾乎不改變靜態地磁，本方法對其不靈敏。\n\n干擾：磁鐵、音箱、電機、無線充電板、金屬桌面都會把基線拉偏；換位置重新校準即可。");
    }

    private Tr() {}

    private static void sortKeys(List<String> out, Map<String, String> map) {
        for (String k : map.keySet()) if (k != null && k.length() > 1) out.add(k);
        Collections.sort(out, new Comparator<String>() {
            @Override public int compare(String a, String b) { return b.length() - a.length(); }
        });
    }

    private static boolean hasHan(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= 0x4E00 && c <= 0x9FFF) return true;
        }
        return false;
    }

    public static CharSequence t(Context c, CharSequence text) {
        if (text == null) return null;
        String s = text.toString();
        int lang = LocaleHelper.langIndex(c);
        if (lang == 0 || s.length() == 0 || !hasHan(s)) return text;
        String key = (lang == 1 ? "t" : "e") + s;
        String hit = CACHE.get(key);
        if (hit != null) return hit;
        if (CACHE.size() > 1200) CACHE.clear();
        String out = lang == 1 ? tw(s) : en(s);
        CACHE.put(key, out);
        return out;
    }

    public static String s(Context c, String text) {
        if (text == null) return null;
        return t(c, text).toString();
    }

    public static Toast toast(Context c, CharSequence text, int duration) {
        return Toast.makeText(c, t(c, text), duration);
    }

    public static Toast toast(Context c, int resId, int duration) {
        return Toast.makeText(c, t(c, c.getString(resId)), duration);
    }

    private static String en(String s) {
        String v = EN.get(s);
        if (v != null) return v;
        s = patterns(s);
        return subst(s, EN, EN_KEYS, null);
    }

    private static String tw(String s) {
        String v = TW.get(s);
        if (v != null) return v;
        return subst(s, TW, TW_KEYS, TW_CHAR);
    }

    /** 常见“数字 + 量词”状态句，词典碎片拼出来容易别扭，先整体处理。 */
    private static String patterns(String s) {
        s = s.replaceAll("已选\\s*(\\d+)\\s*项", "Selected $1 items");
        s = s.replaceAll("共\\s*(\\d+)\\s*项", "$1 items");
        s = s.replaceAll("找到\\s*(\\d+)\\s*个", "$1 found");
        s = s.replaceAll("已选\\s*(\\d+)\\s*个", "Selected $1");
        s = s.replaceAll("第\\s*(\\d+)\\s*项", "Item $1");
        s = s.replaceAll("(\\d+)\\s*个文件", "$1 files");
        s = s.replaceAll("(\\d+)\\s*条", "$1 items");
        s = s.replaceAll("(\\d+)\\s*项", "$1 items");
        s = s.replaceAll("(\\d+)\\s*秒", "$1 sec");
        s = s.replaceAll("(\\d+)\\s*分钟", "$1 min");
        s = s.replaceAll("(\\d+)\\s*小时", "$1 h");
        return s;
    }

    private static String subst(String s, Map<String, String> map, List<String> keys,
                                Map<Character, Character> chars) {
        StringBuilder out = new StringBuilder(s.length() + 8);
        int i = 0;
        while (i < s.length()) {
            String hit = null;
            for (int j = 0; j < keys.size(); j++) {
                String k = keys.get(j);
                if (k.length() <= s.length() - i && s.startsWith(k, i)) { hit = k; break; }
            }
            if (hit != null) {
                out.append(map.get(hit));
                i += hit.length();
            } else {
                char c = s.charAt(i);
                Character tc = chars == null ? null : chars.get(c);
                out.append(tc == null ? c : tc.charValue());
                i++;
            }
        }
        return out.toString();
    }
}
