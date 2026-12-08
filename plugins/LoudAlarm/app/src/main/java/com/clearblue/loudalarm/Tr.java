package com.clearblue.loudalarm;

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
    private static final String TW_FROM = "个产从优会伤关内冲删动单双台吃后吓听启响国声复够并床开弹强当录惊报择换无时显暂机杀权极标梦检没浅满点独电确签结统继续编脉药认议许设证试语请调贪辑运还这迟选里钟铃锁键长闹随须频鸣";
    private static final String TW_TO = "個產從優會傷關內衝刪動單雙臺喫後嚇聽啓響國聲復夠並牀開彈強當錄驚報擇換無時顯暫機殺權極標夢檢沒淺滿點獨電確籤結統繼續編脈藥認議許設證試語請調貪輯運還這遲選裏鍾鈴鎖鍵長鬧隨須頻鳴";

    static {
        init0();
        init1();
        for (int i = 0; i < TW_FROM.length(); i++) TW_CHAR.put(TW_FROM.charAt(i), TW_TO.charAt(i));
        sortKeys(EN_KEYS, EN);
        sortKeys(TW_KEYS, TW);
    }

    private static void init0() {
        EN.put("一", "One.");
        EN.put("三", "III");
        EN.put("二", "Two.");
        EN.put("五", "Five.");
        EN.put("六", "Six.");
        EN.put("四", "Four.");
        EN.put("日", "Day");
        EN.put(" 响", "Ring");
        EN.put("停止", "Stop");
        EN.put("已选", "Selected");
        EN.put("标签", "Label");
        EN.put("每周", "Weekly");
        EN.put("浅色", "Light");
        EN.put("深色", "Dark");
        EN.put("试听", "Test");
        EN.put("试响", "Try it.");
        EN.put("起床", "Get up.");
        EN.put("选择", "Selection");
        EN.put("重复", "Repeat");
        EN.put("闹钟", "Alarm clock");
        EN.put(" 分钟", "min");
        EN.put("一键响", "One click.");
        EN.put("先不选", "No choice.");
        EN.put("已选：", "Selected:");
        EN.put("当前：", "Currently:");
        EN.put("5 分钟", "5 min");
        EN.put("全屏通知", "Fullscreen notification");
        EN.put("只响一次", "Just once.");
        EN.put("已设置：", "Set:");
        EN.put("我的闹钟", "My alarm clock.");
        EN.put("新建闹钟", "New Alarm Bell");
        EN.put("本地音频", "Local Audio");
        EN.put("机械老铃", "Old mechanical bell");
        EN.put("电池优化", "Battery optimization");
        EN.put("精确闹钟", "Precision alarm clock");
        EN.put("系统闹钟", "System Alarm clock");
        EN.put("编辑闹钟", "Edit alarm clock");
        EN.put("脉冲双音", "Pulse Double");
        EN.put("设置闹钟", "Set an alarm clock");
        EN.put("跟随系统", "Follow system");
        EN.put("通知权限", "Permission to notify");
        EN.put("闹铃声音", "Ring");
        EN.put("高低警报", "High and low alert.");
        EN.put("＋ 新建", "+ New");
        EN.put("，起床了", "Wake up.");
        EN.put("  正在响", "It's ringing.");
        EN.put("1 分钟后", "One minute.");
        EN.put("10 分钟", "10 min");
        EN.put("15 分钟", "15 min");
        EN.put("5 分钟后", "Five minutes.");
        EN.put("低频硬蜂鸣", "Low-frequency hard buzz");
        EN.put("保存并启用", "Save and Enable");
        EN.put("真“闹”钟", "Really Loud Alarm");
        EN.put("继续按住…", "Keep holding...");
        EN.put("10 分钟后", "Ten minutes.");
        EN.put("删除这个闹钟", "Remove this alarm clock");
        EN.put("响铃权限检查", "Ringing Permission Check");
        EN.put("系统闹钟设置", "System Alarm Settings");
        EN.put("通知：已允许", "Notification: permitted");
        EN.put(" 分钟快速闹钟", "Minute fast alarm clock");
        EN.put("先试听，再选它", "Try it first, then choose it.");
        EN.put("本地音频 · ", "Local audio...");
        EN.put("极吵·惊吓录音", "It's loud and scary.");
        EN.put("全屏通知：已允许", "Fullscreen notification: allowed");
        EN.put("电池优化：已忽略", "Battery optimization: ignored");
        EN.put("真“闹”钟 · ", "It's a real clock.");
        EN.put("精确闹钟：已允许", "Accurate alarm clock: allowed");
        EN.put("长按 3 秒停止", "Long press 3 seconds to stop");
        EN.put("已试听，可以选它了", "It's tested. You can choose it.");
        EN.put("内置音源，可直接试听", "Internal sound source, directly tested");
        EN.put("到点响铃，锁屏全屏显示", "To ring the bell. Lock the screen full.");
        EN.put("响铃时语音喊“起床了”", "When the bell rings, the voice says, \"Get up.\"");
        EN.put("摘掉耳机，试听 3 秒", "Take off your headset and try it for three seconds.");
        EN.put("正在试听（音量已限制）", "Testing (volume limited)");
        EN.put("当前系统不需要单独授权通知", "The current system does not require individual authorization notification");
        EN.put("真“闹”钟  ·  正在响", "It's a real clock. It's ringing.");
        EN.put("从手机里选一段音频，建议先试听", "Pick a sound from your phone.");
        EN.put("例如：起床 / 开会 / 吃药", "For example, get up / meet / take a pill");
        EN.put("当前系统不需要单独授权全屏通知", "The current system does not require a single full-screen notification");
        EN.put("当前系统不需要单独授权精确闹钟", "The current system does not require a single authorized precise alarm clock");
        EN.put("当前系统没有可用的文件选择器。", "There is no file selector available for the current system.");
        EN.put("试响 10 秒（先听够不够吵）", "Ten seconds.");
        EN.put("正在试听 3 秒（音量 25%）", "Testing 3 seconds (25% of volume)");
        EN.put("电池优化：仍受限（后台可能被杀）", "Battery optimization: still restricted (possibly killed backstage)");
        EN.put("精确闹钟：未允许（到点可能延迟）", "Accurate alarm clock: not allowed (points may be delayed)");
        EN.put("通知：未允许（全屏提醒可能不弹）", "Notification: Not permitted (full screen alarm may not be activated)");
        EN.put("响铃时长（到点自动停，防止无限吵）", "Ring the bell for a while.");
        EN.put("必须先试听；非常吵，戴耳机可能伤耳朵", "You have to test it first; it's loud. Headphones can hurt your ears.");
        EN.put("这段音频暂时无法试听，请换一个音源。", "This audio cannot be tested for the time being, please change the sound source.");
        EN.put("全屏通知：未允许（锁屏可能只显示通知）", "Fullscreen notice: not allowed (lock screen may show only notifications)");
        EN.put("试听结束；确认能接受后，再点“选择”。", "End of audition; after confirmation of acceptance, add a \"option\".");
        EN.put("音量已调至最大 · 脉冲响铃 · 强震", "The volume has moved to the maximum... the pulse ring... the strong shock.");
        EN.put("到点全屏、最大音量、脉冲响铃；默认不贪睡。", "To full screen, maximum volume, pulse ringing bell; default not to sleep.");
        EN.put("已选择本地音频；建议先点“试听”确认音量。", "Local audio is selected; it is recommended that the volume be confirmed first by an \" audition \" .");
        EN.put("每个都能先试听再选；本地音频从手机文件里选。", "Each can be tested before selection; local audio is selected from a mobile phone file.");
        EN.put("半梦半醒时不会一碰就关；响满设定时长会自动停。", "Half-dreams don't turn off once they're awake; it stops when it's full.");
        EN.put("一个都不选 = 只响一次；选中的星期每天到点响。", "None = only once; the chosen week goes up and down.");
        EN.put("还没有闹钟。点右上角“新建”，或先用上面的“一键响”。", "There's no alarm clock. \"New\" at the top right of the dot, or use the \"one click\" above.");
        EN.put("不是普通闹钟：到点全屏、闹钟音量拉满、脉冲响铃、强震，长按 3 秒才停。", "Not an ordinary alarm clock: full screen, full alarm volume, pulse bells, strong shock, 3 seconds long.");
        EN.put("这段音频非常吵，可能直接把人吓醒。不戴耳机都会嫌吵，戴耳机可能伤耳朵。\n\n", "It's very loud. It's probably just a shock. Without headphones, it's loud.");
        EN.put("请先摘下耳机，把手机音量调低。试听只放 3 秒，音量限制在 25%；确认能接受后再选择。", "Please remove your headphones and turn your cell phone down. Only 3 seconds for the audition, with a volume limit of 25 per cent; to be accepted before selection.");
        EN.put("提示：国产系统还需要在“自启动/后台运行”里允许本插件；手机没电或被强制停止时，任何闹钟都无法保证响。", "Caution: The national production system also needs to allow a copy of the plug-in in “self-start/backstage operation”; no alarm clock is guaranteed when a mobile phone is without electricity or forced to stop.");
        TW.put("一", "一");
        TW.put("三", "三");
        TW.put("二", "二");
        TW.put("五", "五");
        TW.put("六", "六");
        TW.put("四", "四");
        TW.put("日", "日");
        TW.put(" 响", " 響");
        TW.put("停止", "停止");
        TW.put("已选", "已選");
        TW.put("标签", "標籤");
        TW.put("每周", "每週");
        TW.put("浅色", "淺色");
        TW.put("深色", "深色");
        TW.put("试听", "試聽");
        TW.put("试响", "試響");
        TW.put("起床", "起床");
        TW.put("选择", "選擇");
        TW.put("重复", "重複");
        TW.put("闹钟", "鬧鐘");
        TW.put(" 分钟", " 分鐘");
        TW.put("一键响", "一鍵響");
        TW.put("先不选", "先不選");
        TW.put("已选：", "已選：");
        TW.put("当前：", "當前：");
        TW.put("5 分钟", "5 分鐘");
        TW.put("全屏通知", "全屏通知");
        TW.put("只响一次", "只響一次");
        TW.put("已设置：", "已設定：");
        TW.put("我的闹钟", "我的鬧鐘");
        TW.put("新建闹钟", "新建鬧鐘");
        TW.put("本地音频", "本地音訊");
        TW.put("机械老铃", "機械老鈴");
        TW.put("电池优化", "電池最佳化");
        TW.put("精确闹钟", "精確鬧鐘");
        TW.put("系统闹钟", "系統鬧鐘");
        TW.put("编辑闹钟", "編輯鬧鐘");
        TW.put("脉冲双音", "脈衝雙音");
    }

    private static void init1() {
        TW.put("设置闹钟", "設定鬧鐘");
        TW.put("跟随系统", "跟隨系統");
        TW.put("通知权限", "通知許可權");
        TW.put("闹铃声音", "鬧鈴聲音");
        TW.put("高低警报", "高低警報");
        TW.put("＋ 新建", "＋ 新建");
        TW.put("，起床了", "，起床了");
        TW.put("  正在响", "  正在響");
        TW.put("1 分钟后", "1 分鐘後");
        TW.put("10 分钟", "10 分鐘");
        TW.put("15 分钟", "15 分鐘");
        TW.put("5 分钟后", "5 分鐘後");
        TW.put("低频硬蜂鸣", "低頻硬蜂鳴");
        TW.put("保存并启用", "儲存並啟用");
        TW.put("真“闹”钟", "真“鬧”鍾");
        TW.put("继续按住…", "繼續按住…");
        TW.put("10 分钟后", "10 分鐘後");
        TW.put("删除这个闹钟", "刪除這個鬧鐘");
        TW.put("响铃权限检查", "響鈴許可權檢查");
        TW.put("系统闹钟设置", "系統鬧鐘設定");
        TW.put("通知：已允许", "通知：已允許");
        TW.put(" 分钟快速闹钟", " 分鐘快速鬧鐘");
        TW.put("先试听，再选它", "先試聽，再選它");
        TW.put("本地音频 · ", "本地音訊 · ");
        TW.put("极吵·惊吓录音", "極吵·驚嚇錄音");
        TW.put("全屏通知：已允许", "全屏通知：已允許");
        TW.put("电池优化：已忽略", "電池最佳化：已忽略");
        TW.put("真“闹”钟 · ", "真“鬧”鍾 · ");
        TW.put("精确闹钟：已允许", "精確鬧鐘：已允許");
        TW.put("长按 3 秒停止", "長按 3 秒停止");
        TW.put("已试听，可以选它了", "已試聽，可以選它了");
        TW.put("内置音源，可直接试听", "內建音源，可直接試聽");
        TW.put("到点响铃，锁屏全屏显示", "到點響鈴，鎖屏全屏顯示");
        TW.put("响铃时语音喊“起床了”", "響鈴時語音喊“起床了”");
        TW.put("摘掉耳机，试听 3 秒", "摘掉耳機，試聽 3 秒");
        TW.put("正在试听（音量已限制）", "正在試聽（音量已限制）");
        TW.put("当前系统不需要单独授权通知", "當前系統不需要單獨授權通知");
        TW.put("真“闹”钟  ·  正在响", "真“鬧”鍾  ·  正在響");
        TW.put("从手机里选一段音频，建议先试听", "從手機裡選一段音訊，建議先試聽");
        TW.put("例如：起床 / 开会 / 吃药", "例如：起床 / 開會 / 吃藥");
        TW.put("当前系统不需要单独授权全屏通知", "當前系統不需要單獨授權全屏通知");
        TW.put("当前系统不需要单独授权精确闹钟", "當前系統不需要單獨授權精確鬧鐘");
        TW.put("当前系统没有可用的文件选择器。", "當前系統沒有可用的檔案選擇器。");
        TW.put("试响 10 秒（先听够不够吵）", "試響 10 秒（先聽夠不夠吵）");
        TW.put("正在试听 3 秒（音量 25%）", "正在試聽 3 秒（音量 25%）");
        TW.put("电池优化：仍受限（后台可能被杀）", "電池最佳化：仍受限（後臺可能被殺）");
        TW.put("精确闹钟：未允许（到点可能延迟）", "精確鬧鐘：未允許（到點可能延遲）");
        TW.put("通知：未允许（全屏提醒可能不弹）", "通知：未允許（全屏提醒可能不彈）");
        TW.put("响铃时长（到点自动停，防止无限吵）", "響鈴時長（到點自動停，防止無限吵）");
        TW.put("必须先试听；非常吵，戴耳机可能伤耳朵", "必須先試聽；非常吵，戴耳機可能傷耳朵");
        TW.put("这段音频暂时无法试听，请换一个音源。", "這段音訊暫時無法試聽，請換一個音源。");
        TW.put("全屏通知：未允许（锁屏可能只显示通知）", "全屏通知：未允許（鎖屏可能只顯示通知）");
        TW.put("试听结束；确认能接受后，再点“选择”。", "試聽結束；確認能接受後，再點“選擇”。");
        TW.put("音量已调至最大 · 脉冲响铃 · 强震", "音量已調至最大 · 脈衝響鈴 · 強震");
        TW.put("到点全屏、最大音量、脉冲响铃；默认不贪睡。", "到點全屏、最大音量、脈衝響鈴；預設不貪睡。");
        TW.put("已选择本地音频；建议先点“试听”确认音量。", "已選擇本地音訊；建議先點“試聽”確認音量。");
        TW.put("每个都能先试听再选；本地音频从手机文件里选。", "每個都能先試聽再選；本地音訊從手機檔案裡選。");
        TW.put("半梦半醒时不会一碰就关；响满设定时长会自动停。", "半夢半醒時不會一碰就關；響滿設定時長會自動停。");
        TW.put("一个都不选 = 只响一次；选中的星期每天到点响。", "一個都不選 = 只響一次；選中的星期每天到點響。");
        TW.put("还没有闹钟。点右上角“新建”，或先用上面的“一键响”。", "還沒有鬧鐘。點右上角“新建”，或先用上面的“一鍵響”。");
        TW.put("不是普通闹钟：到点全屏、闹钟音量拉满、脉冲响铃、强震，长按 3 秒才停。", "不是普通鬧鐘：到點全屏、鬧鐘音量拉滿、脈衝響鈴、強震，長按 3 秒才停。");
        TW.put("这段音频非常吵，可能直接把人吓醒。不戴耳机都会嫌吵，戴耳机可能伤耳朵。\n\n", "這段音訊非常吵，可能直接把人嚇醒。不戴耳機都會嫌吵，戴耳機可能傷耳朵。\n\n");
        TW.put("请先摘下耳机，把手机音量调低。试听只放 3 秒，音量限制在 25%；确认能接受后再选择。", "請先摘下耳機，把手機音量調低。試聽只放 3 秒，音量限制在 25%；確認能接受後再選擇。");
        TW.put("提示：国产系统还需要在“自启动/后台运行”里允许本插件；手机没电或被强制停止时，任何闹钟都无法保证响。", "提示：國產系統還需要在“自啟動/後臺執行”裡允許本外掛；手機沒電或被強制停止時，任何鬧鐘都無法保證響。");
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
