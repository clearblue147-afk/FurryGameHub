package com.clearblue.fakecall;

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
    private static final String TW_FROM = "个产仅会伪关内册写决击则删别务动台号后吗听启国图声备实对将库开录态总扬拟拦拨择挂断时显机权条来构标样检没浅点状现电盖码称约线结统联观览认讯记许设识词试话语说请读败账费载输边还这进选里钟铃闭间随静页项预";
    private static final String TW_TO = "個產僅會僞關內冊寫決擊則刪別務動臺號後嗎聽啓國圖聲備實對將庫開錄態總揚擬攔撥擇掛斷時顯機權條來構標樣檢沒淺點狀現電蓋碼稱約線結統聯觀覽認訊記許設識詞試話語說請讀敗賬費載輸邊還這進選裏鍾鈴閉間隨靜頁項預";

    static {
        init0();
        init1();
        for (int i = 0; i < TW_FROM.length(); i++) TW_CHAR.put(TW_FROM.charAt(i), TW_TO.charAt(i));
        sortKeys(EN_KEYS, EN);
        sortKeys(TW_KEYS, TW);
    }

    private static void init0() {
        EN.put("未", "Not");
        EN.put("系", "Yes");
        EN.put(" 秒", " sec");
        EN.put("关闭", "Close");
        EN.put("外观", "Appearance");
        EN.put("已接", "Received");
        EN.put("挂断", "Hang up.");
        EN.put("接听", "Answer.");
        EN.put("未接", "Not answered");
        EN.put("来电", "Call.");
        EN.put("浅色", "Light");
        EN.put("深色", "Dark");
        EN.put("立即", "Immediately");
        EN.put("结束", "End");
        EN.put("铃声", "Ring");
        EN.put("震动", "Vibration");
        EN.put("静音", "Mute");
        EN.put(" 秒）", "sec)");
        EN.put("假来电", "Fake Call");
        EN.put("已关闭", "Closed");
        EN.put("已开启", "Enabled");
        EN.put("已静音", "Muted");
        EN.put("扬声器", "Speaker");
        EN.put("预约 ", "Appointments");
        EN.put("1 分钟", "1 minute");
        EN.put("10 秒", "10 sec");
        EN.put("30 秒", "30 sec");
        EN.put("扬声器开", "Louder on.");
        EN.put("最近记录", "Recent Record");
        EN.put("未知号码", "Unknown number");
        EN.put("未知来电", "Unknown caller");
        EN.put("来电信息", "Call for information.");
        EN.put("来电号码", "Call number.");
        EN.put("来电名称", "Call Name");
        EN.put("来电方式", "Call mode");
        EN.put("来电时间", "Call time");
        EN.put("模拟来电", "Simulation Call");
        EN.put("模拟语音", "Simulate voice");
        EN.put("模拟选项", "Simulation Options");
        EN.put("清空记录", "Clear Record");
        EN.put("跟随系统", "Follow system");
        EN.put("取消预约（", "Cancel appointment (%1)");
        EN.put("外观 · ", "Appearance · ");
        EN.put("来电将在 ", "The call will be made.");
        EN.put("模拟通话中", "Simulating call.");
        EN.put(" 秒后打进来", "Call in in a second.");
        EN.put("开始模拟来电", "Start simulation call.");
        EN.put("本机模拟来电", "It's a simulation call.");
        EN.put("模拟语音台词", "Simulation of voice lines");
        EN.put("结束模拟来电", "Ending Simulation Call");
        EN.put("5 秒自动接听", "5 seconds automatic.");
        EN.put("输入号码后预览", "Preview after input number");
        EN.put("写入系统通话记录", "Write system call records");
        EN.put("插件界面（备用）", "Plugin interface (backup)");
        EN.put("系统识别（留空）", "System Recognition (Looming)");
        EN.put("通话中 · 模拟", "Simulation on call");
        EN.put("你现在方便说话吗？", "Can you talk now?");
        EN.put("先输入一个来电号码", "Enter a call number first.");
        EN.put("电话账号注册失败：", "Phone account registration failed:");
        EN.put("系统来电启动失败：", "System call failed:");
        EN.put("假来电的系统来电路线", "Fake call route.");
        EN.put("假来电 · 仅本机模拟", "Fake call. Only automap.");
        EN.put("Telecom 自管来电", "Telecom, call yourself.");
        EN.put("写入系统通讯录（留记录）", "Write system address book (recording)");
        EN.put("好，那就这样，我先挂了。", "Okay, that's it. I gotta go.");
        EN.put("  ·  点击“结束”挂断", "• Click \" End\" to hang up");
        EN.put("喂，你好，我这边信号不太好。", "Hey, hey, I got a bad signal.");
        EN.put("  ·  点击下方“结束”可挂断", "• Click \"End\" below to hang");
        EN.put(" 秒后出现；请保持本页面在前台。", "appears in seconds; please keep this page at the front desk.");
        EN.put("允许通讯录权限后，再点一次开始模拟", "Once you have access to the address book, click again to start the simulation.");
        EN.put("这台设备没有 Telecom 服务", "This device has no Telecom service");
        EN.put("还没有记录。模拟一次来电后会显示在这里。", "No record yet. Simulate a call and show it here.");
        EN.put("选择浅色、深色，或跟随系统。改完立即生效。", "Select light, dark, or follow the system. The modification is effective immediately.");
        EN.put("例如 13800000000 或 95555", "For example, 138,000,000 or 9555555");
        EN.put("本机模拟 · 不拨真电话 · 可留通讯录记录", "It's a simulation.");
        EN.put("系统自管来电需要 Android 8.0 及以上", "The system's own caller needs Android 8.0 and above.");
        EN.put("预约期间请保持本页面在前台，避免系统拦截后台启动。", "Please maintain this page at the front desk during your appointment to avoid the system intercepting backstage.");
        EN.put("对方声音由系统 TTS 模拟；不会产生真实通话和话费。", "The sound of the other is simulated by the system TTS; no real call and call charges are incurred.");
        EN.put("系统来电没有起来；检查电话状态权限和系统电话账号后再试。", "No system calls were made; telephone access and system telephone account numbers were checked and tested.");
        EN.put("允许电话状态、通知、通话记录和通讯录权限后，再点一次开始模拟", "Once telephone status, notification, call logs and address access are allowed, the simulation is started again");
        EN.put("系统没允许这个电话账号，请在系统设置里启用“假来电”电话账号", "The system does not allow this phone account. Please activate the false call account in the system settings.");
        EN.put("留空：官方号码自动用机构表名称，普通号码只显示号码；填写则覆盖", "Empty: official number automatically uses the name of the organizational table, the normal number only shows the number; the filling is overwritten");
        EN.put("接听后由系统 TTS 朗读，一行一句；没有中文语音包时会用系统默认音色。", "After listening, read by the system TTS, one line sentence; the system defaults the sound when there is no Chinese voice pack.");
        EN.put("喂，你好，我这边信号不太好。\n你现在方便说话吗？\n好，那就这样，我先挂了。", "Hey, hey, I got a bad signal.\nCan you talk now?\nOkay, that's it. I gotta go.");
        EN.put("说明：本插件只做“来电界面 + 声音”的模拟，不会建立真实通话、不会产生话费，也不会写入系统通话记录。所有记录只在本机，卸载即删除。", "Note: This plugin is only a simulation of the \"Advocacy Interface + Sound\" that does not create a real call, does not generate call charges, and does not write in the system call record. All records are only in this machine and are unloaded and deleted.");
        EN.put("开启通话记录会把这次模拟写进系统电话记录；开启通讯录会把名称和号码写成一条联系人，系统电话按联系人显示。官方图标仍由系统号码识别库决定，插件不存也不伪造图标。", "This simulation is recorded in the system telephone record by opening the call record; the name and number are written into a contact and the system telephone is displayed by contact. The official icon is still determined by the System Number Identification Library, and the plugin does not contain or forge the icon.");
        EN.put("官方号码名称来自你提供的《全国机构电话号码总表》，普通手机号不在表内、名称留空只显示号码。插件不存放也不伪造官方图标，图标是否出现由系统电话的号码识别库决定；填写名称会覆盖官方名称。", "The name of the official number is taken from the list of national agency telephone numbers that you have provided, and the normal mobile number is not on the list and the name is left blank. The plugin does not store or falsify an official icon, the presence of which is determined by the number library of the system phone; the name is filled out over the official name.");
        TW.put("未", "未");
        TW.put("系", "系");
        TW.put(" 秒", " 秒");
        TW.put("关闭", "關閉");
        TW.put("外观", "外觀");
        TW.put("已接", "已接");
        TW.put("挂断", "結束通話");
        TW.put("接听", "接聽");
        TW.put("未接", "未接");
        TW.put("来电", "來電");
        TW.put("浅色", "淺色");
        TW.put("深色", "深色");
        TW.put("立即", "立即");
        TW.put("结束", "結束");
        TW.put("铃声", "鈴聲");
        TW.put("震动", "震動");
        TW.put("静音", "靜音");
        TW.put(" 秒）", " 秒）");
        TW.put("假来电", "假來電");
        TW.put("已关闭", "已關閉");
        TW.put("已开启", "已開啟");
        TW.put("已静音", "已靜音");
        TW.put("扬声器", "揚聲器");
        TW.put("预约 ", "預約 ");
        TW.put("1 分钟", "1 分鐘");
        TW.put("10 秒", "10 秒");
        TW.put("30 秒", "30 秒");
        TW.put("扬声器开", "揚聲器開");
        TW.put("最近记录", "最近記錄");
        TW.put("未知号码", "未知號碼");
        TW.put("未知来电", "未知來電");
        TW.put("来电信息", "來電資訊");
        TW.put("来电号码", "來電號碼");
        TW.put("来电名称", "來電名稱");
        TW.put("来电方式", "來電方式");
        TW.put("来电时间", "來電時間");
        TW.put("模拟来电", "模擬來電");
        TW.put("模拟语音", "模擬語音");
        TW.put("模拟选项", "模擬選項");
        TW.put("清空记录", "清空記錄");
        TW.put("跟随系统", "跟隨系統");
        TW.put("取消预约（", "取消預約（");
        TW.put("外观 · ", "外觀 · ");
        TW.put("来电将在 ", "來電將在 ");
        TW.put("模拟通话中", "模擬通話中");
        TW.put(" 秒后打进来", " 秒後打進來");
        TW.put("开始模拟来电", "開始模擬來電");
        TW.put("本机模拟来电", "本機模擬來電");
        TW.put("模拟语音台词", "模擬語音臺詞");
        TW.put("结束模拟来电", "結束模擬來電");
        TW.put("5 秒自动接听", "5 秒自動接聽");
        TW.put("输入号码后预览", "輸入號碼後預覽");
        TW.put("写入系统通话记录", "寫入系統通話記錄");
    }

    private static void init1() {
        TW.put("插件界面（备用）", "外掛介面（備用）");
        TW.put("系统识别（留空）", "系統識別（留空）");
        TW.put("通话中 · 模拟", "通話中 · 模擬");
        TW.put("你现在方便说话吗？", "你現在方便說話嗎？");
        TW.put("先输入一个来电号码", "先輸入一個來電號碼");
        TW.put("电话账号注册失败：", "電話賬號註冊失敗：");
        TW.put("系统来电启动失败：", "系統來電啟動失敗：");
        TW.put("假来电的系统来电路线", "假來電的系統來電路線");
        TW.put("假来电 · 仅本机模拟", "假來電 · 僅本機模擬");
        TW.put("Telecom 自管来电", "Telecom 自管來電");
        TW.put("写入系统通讯录（留记录）", "寫入系統通訊錄（留記錄）");
        TW.put("好，那就这样，我先挂了。", "好，那就這樣，我先掛了。");
        TW.put("  ·  点击“结束”挂断", "  ·  點選“結束”結束通話");
        TW.put("喂，你好，我这边信号不太好。", "喂，你好，我這邊訊號不太好。");
        TW.put("  ·  点击下方“结束”可挂断", "  ·  點選下方“結束”可結束通話");
        TW.put(" 秒后出现；请保持本页面在前台。", " 秒後出現；請保持本頁面在前臺。");
        TW.put("允许通讯录权限后，再点一次开始模拟", "允許通訊錄許可權後，再點一次開始模擬");
        TW.put("这台设备没有 Telecom 服务", "這臺裝置沒有 Telecom 服務");
        TW.put("还没有记录。模拟一次来电后会显示在这里。", "還沒有記錄。模擬一次來電後會顯示在這裡。");
        TW.put("选择浅色、深色，或跟随系统。改完立即生效。", "選擇淺色、深色，或跟隨系統。改完立即生效。");
        TW.put("例如 13800000000 或 95555", "例如 13800000000 或 95555");
        TW.put("本机模拟 · 不拨真电话 · 可留通讯录记录", "本機模擬 · 不撥真電話 · 可留通訊錄記錄");
        TW.put("系统自管来电需要 Android 8.0 及以上", "系統自管來電需要 Android 8.0 及以上");
        TW.put("预约期间请保持本页面在前台，避免系统拦截后台启动。", "預約期間請保持本頁面在前臺，避免系統攔截後臺啟動。");
        TW.put("对方声音由系统 TTS 模拟；不会产生真实通话和话费。", "對方聲音由系統 TTS 模擬；不會產生真實通話和話費。");
        TW.put("系统来电没有起来；检查电话状态权限和系统电话账号后再试。", "系統來電沒有起來；檢查電話狀態許可權和系統電話賬號後再試。");
        TW.put("允许电话状态、通知、通话记录和通讯录权限后，再点一次开始模拟", "允許電話狀態、通知、通話記錄和通訊錄許可權後，再點一次開始模擬");
        TW.put("系统没允许这个电话账号，请在系统设置里启用“假来电”电话账号", "系統沒允許這個電話賬號，請在系統設定裡啟用“假來電”電話賬號");
        TW.put("留空：官方号码自动用机构表名称，普通号码只显示号码；填写则覆盖", "留空：官方號碼自動用機構表名稱，普通號碼只顯示號碼；填寫則覆蓋");
        TW.put("接听后由系统 TTS 朗读，一行一句；没有中文语音包时会用系统默认音色。", "接聽後由系統 TTS 朗讀，一行一句；沒有中文語音包時會用系統預設音色。");
        TW.put("喂，你好，我这边信号不太好。\n你现在方便说话吗？\n好，那就这样，我先挂了。", "喂，你好，我這邊訊號不太好。\n你現在方便說話嗎？\n好，那就這樣，我先掛了。");
        TW.put("说明：本插件只做“来电界面 + 声音”的模拟，不会建立真实通话、不会产生话费，也不会写入系统通话记录。所有记录只在本机，卸载即删除。", "說明：本外掛只做“來電介面 + 聲音”的模擬，不會建立真實通話、不會產生話費，也不會寫入系統通話記錄。所有記錄只在本機，解除安裝即刪除。");
        TW.put("开启通话记录会把这次模拟写进系统电话记录；开启通讯录会把名称和号码写成一条联系人，系统电话按联系人显示。官方图标仍由系统号码识别库决定，插件不存也不伪造图标。", "開啟通話記錄會把這次模擬寫進系統電話記錄；開啟通訊錄會把名稱和號碼寫成一條聯絡人，系統電話按聯絡人顯示。官方圖示仍由系統號碼識別庫決定，外掛不存也不偽造圖示。");
        TW.put("官方号码名称来自你提供的《全国机构电话号码总表》，普通手机号不在表内、名称留空只显示号码。插件不存放也不伪造官方图标，图标是否出现由系统电话的号码识别库决定；填写名称会覆盖官方名称。", "官方號碼名稱來自你提供的《全國機構電話號碼總表》，普通手機號不在表內、名稱留空只顯示號碼。外掛不存放也不偽造官方圖示，圖示是否出現由系統電話的號碼識別庫決定；填寫名稱會覆蓋官方名稱。");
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
