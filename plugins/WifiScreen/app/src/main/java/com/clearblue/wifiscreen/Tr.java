package com.clearblue.wifiscreen;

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
    private static final String TW_FROM = "个为仅会关内写击创务动势号后启块复对带应开强当录悬执换断无时显机权没浅浏点电画码确碍络统维缩网脑获见观规览许设访误请读败输还这进远连选链错闭问间随页";
    private static final String TW_TO = "個爲僅會關內寫擊創務動勢號後啓塊復對帶應開強當錄懸執換斷無時顯機權沒淺瀏點電畫碼確礙絡統維縮網腦獲見觀規覽許設訪誤請讀敗輸還這進遠連選鏈錯閉問間隨頁";

    static {
        init0();
        init1();
        for (int i = 0; i < TW_FROM.length(); i++) TW_CHAR.put(TW_FROM.charAt(i), TW_TO.charAt(i));
        sortKeys(EN_KEYS, EN);
        sortKeys(TW_KEYS, TW);
    }

    private static void init0() {
        EN.put(" 人", "People");
        EN.put("小窗", "Little Window");
        EN.put("浅色", "Light");
        EN.put("深色", "Dark");
        EN.put("退出", "Exit");
        EN.put("0 人", "0 people");
        EN.put("可截屏", "Screenable");
        EN.put("房间 ", "Room.");
        EN.put("观看者", "Viewer");
        EN.put(" 人观看", "People watch");
        EN.put("停止共享", "Stop sharing");
        EN.put("允许控制", "Allow Control");
        EN.put("共享屏 ", "Share Screen");
        EN.put("共享房间", "Sharing rooms");
        EN.put("关闭小窗", "Close the window.");
        EN.put("加入房间", "Join the room.");
        EN.put("复制链接", "Copy Link");
        EN.put("屏幕共享", "Screen Sharing");
        EN.put("开始共享", "Start sharing");
        EN.put("必要授权", "Necessary authorizations");
        EN.put("房间设置", "Room Settings");
        EN.put("禁止截屏", "Blocked");
        EN.put("跟随系统", "Follow system");
        EN.put("连接中…", "Connecting...");
        EN.put("连接观看", "Connect Watch");
        EN.put("需要密码", "Password required");
        EN.put("可控 · ", "Controllable.");
        EN.put("已停止共享", "Shared Stopped");
        EN.put("房间不存在", "The room doesn't exist.");
        EN.put("未开始共享", "Share not started");
        EN.put("浏览器只读", "Browser Only");
        EN.put("浏览器打开", "Browser Open");
        EN.put("连接失败：", "Connection failed:");
        EN.put("链接已复制", "Link copied");
        EN.put("（浏览器）", "(Browser)");
        EN.put("共享屏幕小窗", "Share screen window");
        EN.put("加入共享房间", "Join shared rooms");
        EN.put("悬浮点击授权", "Suspended Click Authorization");
        EN.put("正在共享屏幕", "Sharing Screen");
        EN.put("请先开始共享", "Please start sharing.");
        EN.put("请先连接房间", "Please connect the room first.");
        EN.put("小窗创建失败：", "Could not close temporary folder: %s");
        EN.put("无障碍控制授权", "Accessibility control authorization");
        EN.put(" · 等待观看者", "• Waiting for viewers");
        EN.put("WIFI共享屏幕", "Wi-Fi Screen Share");
        EN.put("悬浮窗权限已授权", "Suspend window permission granted.");
        EN.put("没有可用的浏览器", "No browser available");
        EN.put("请输入共享端地址", "Please enter the shared port address");
        EN.put("WIFI 共享屏幕", "WIFI Shared Screen");
        EN.put("无法打开悬浮窗设置", "Could not open suspension window settings");
        EN.put("无法打开无障碍设置", "Unable to open accessibility settings");
        EN.put("无障碍控制：已开启", "Accessibility control: activated");
        EN.put("访问密码（可留空）", "Access Password (leaveable)");
        EN.put("请先授予悬浮窗权限", "Please grant the suspension window privileges first.");
        EN.put("密码错误或房间不存在", "Wrong password or room does not exist");
        EN.put("悬浮点击指示：已授权", "Suspended click indicator: authorized");
        EN.put("正在共享 · 房间 ", "Sharing room");
        EN.put("没有获得屏幕共享授权", "No screen share permission obtained");
        EN.put("网络切换，停止共享 ", "Network Switch, Stop Sharing");
        EN.put("WIFI 共享屏幕小窗", "WIFI Shared Screen Window");
        EN.put("只读 · 点击位置可见", "Read-only . Click position visible");
        EN.put("还没有 App 观看者", "No App Viewer");
        EN.put("共享端地址 / 完整链接", "Shareend Address / Full Chain Answer.");
        EN.put("访问密码（公开房间留空）", "Access password (open room left empty)");
        EN.put("同网络才能加入这个共享房间", "You can join this shared room on the Internet.");
        EN.put("<p>房间号不正确。</p>", "Room number is incorrect. </p>");
        EN.put("请先授予悬浮窗权限，再点小窗", "Please give the suspension window permission, and then light the window.");
        EN.put("小窗正在显示，点按可回到观看页", "The small window is showing. Click to return to view. Page");
        EN.put("无障碍控制：未开启（观看者无法操作）", "Accessibility control: not available (not operational by viewer)");
        EN.put("' alt='屏幕画面'></div>", "'Alt='screen'");
        EN.put(" · 只读观看</span></div>", "Read-only watch </span> </div>");
        EN.put("悬浮点击指示：未授权（观看者点击不会显示）", "Suspended click indicator: unauthorized (watcher clicks do not show)");
        EN.put("允许截屏（不开启时 App 观看端禁止常规截屏）", "Allow screenshot (App viewend forbids general screenshot without opening)");
        EN.put("已获得控制权限：点击或滑动会直接操作共享方屏幕。", "Controls obtained: Click or slide directly to the shared screen.");
        EN.put("<p>房间已设置密码，输入后进入只读观看。</p>", "Room <p> has a password set and enter to read-only view. </p>");
        EN.put("小窗已开启；可拖动、右下角缩放，退出应用后仍会显示", "Small windows are open; dragable, lower right corner scaled, and displays after exit application");
        EN.put("同一局域网共享屏幕 · 浏览器只读 · App 可控", "Same local area network shared screen. Browser read only. App controlable");
        EN.put("当前房间禁止截屏/录屏（仅对 App 观看端生效）。", "This room is currently closed.");
        EN.put("点击屏幕会显示点击位置；主持人授权后可远程点击/滑动。", "Click on the screen to show the click position; remote click/slide if authorized by the moderator.");
        EN.put("<button>进入观看</button></form>", "<button > <button > /form >");
        EN.put("允许录制本次共享（不开启时 App 观看端禁止常规录屏）", "Allow recording of this share (App viewer disables general recording without opening)");
        EN.put("只读观看：你的点击只会在共享方屏幕上显示位置，不会操作。", "Read-only watch: Your clicks will only show positions on the shared screen and will not operate.");
        EN.put("提示：控制需要共享端开启无障碍服务；点击位置需要悬浮窗权限。", "Hint: Control requires shared end-to-end access to services; click position requires window suspension.");
        EN.put("留空即公开房间；填写后为密码房间。二维码会带上房间号和密码。", "Open room if left vacant; password room when completed. Two-dimensional code will bring room numbers and passwords.");
        EN.put("房间内所有 App / 电脑端观看者都可以控制屏幕（浏览器除外）", "All App / computer viewers in the room can control the screen (except the browser)");
        EN.put("浏览器端只读，不能控制或接收点击；App 观看端才支持授权控制。", "Browser end read-only, unable to control or receive the click; App viewend supports authorized control.");
        EN.put("勾选某位观看者后，他才能在 App 内控制屏幕；未勾选只能看和显示点击位置。", "Checking for a viewer allows him to control the screen in App; without ticking, he can only see and show the click position.");
        EN.put("<input name='pw' placeholder='访问密码' autofocus>", "<input name='pw' placeholder='access password'autofocus>");
        EN.put("允许房间主持人授权的观看者远程点击和滑动这块屏幕。服务只执行房间内已授权的手势，不读取屏幕文字。", "Allow viewers authorized by the room host to click and slide this screen remotely. The service performs only authorized gestures in the room and does not read screen text.");
        EN.put("同一 Wi-Fi 下输入共享端显示的地址；共享端可以是手机，也可以是电脑端「共享电脑屏幕」的地址。", "Enter the address shown on the shared end under the same Wi-Fi; the shared end can be either a mobile phone or a computer-based \"shared computer screen\" address.");
        EN.put("<div class='bar'><strong>WIFI 共享屏幕</strong><span>房间 ", "<div class='bar'>strong>WIFI share the screen </strong>span's room");
        EN.put("<div class='tip'>浏览器端只能观看，不能控制共享方；仅同一局域网可加入，切换网络会断开。浏览器无法被共享端强制禁止系统截屏/录屏。</div>", "<div class='tip'> browser end can only be viewed and cannot control the sharer; only the same local area network can be joined and the network will be disconnected. The browser cannot be forced by the shared end to block the system screens/records. </div>");
        TW.put(" 人", " 人");
        TW.put("小窗", "小窗");
        TW.put("浅色", "淺色");
        TW.put("深色", "深色");
        TW.put("退出", "退出");
        TW.put("0 人", "0 人");
        TW.put("可截屏", "可截圖");
        TW.put("房间 ", "房間 ");
        TW.put("观看者", "觀看者");
        TW.put(" 人观看", " 人觀看");
        TW.put("停止共享", "停止共享");
        TW.put("允许控制", "允許控制");
        TW.put("共享屏 ", "共享屏 ");
        TW.put("共享房间", "共享房間");
        TW.put("关闭小窗", "關閉小窗");
        TW.put("加入房间", "加入房間");
        TW.put("复制链接", "複製連結");
        TW.put("屏幕共享", "螢幕共享");
        TW.put("开始共享", "開始共享");
        TW.put("必要授权", "必要授權");
        TW.put("房间设置", "房間設定");
        TW.put("禁止截屏", "禁止截圖");
        TW.put("跟随系统", "跟隨系統");
        TW.put("连接中…", "連線中…");
        TW.put("连接观看", "連線觀看");
        TW.put("需要密码", "需要密碼");
        TW.put("可控 · ", "可控 · ");
        TW.put("已停止共享", "已停止共享");
        TW.put("房间不存在", "房間不存在");
        TW.put("未开始共享", "未開始共享");
        TW.put("浏览器只读", "瀏覽器只讀");
        TW.put("浏览器打开", "瀏覽器開啟");
        TW.put("连接失败：", "連線失敗：");
        TW.put("链接已复制", "連結已複製");
        TW.put("（浏览器）", "（瀏覽器）");
        TW.put("共享屏幕小窗", "共享螢幕小窗");
        TW.put("加入共享房间", "加入共享房間");
        TW.put("悬浮点击授权", "懸浮點選授權");
        TW.put("正在共享屏幕", "正在共享螢幕");
        TW.put("请先开始共享", "請先開始共享");
        TW.put("请先连接房间", "請先連線房間");
        TW.put("小窗创建失败：", "小窗建立失敗：");
        TW.put("无障碍控制授权", "無障礙控制授權");
        TW.put(" · 等待观看者", " · 等待觀看者");
        TW.put("WIFI共享屏幕", "WIFI共享螢幕");
        TW.put("悬浮窗权限已授权", "懸浮窗許可權已授權");
        TW.put("没有可用的浏览器", "沒有可用的瀏覽器");
        TW.put("请输入共享端地址", "請輸入共享端地址");
    }

    private static void init1() {
        TW.put("WIFI 共享屏幕", "WIFI 共享螢幕");
        TW.put("无法打开悬浮窗设置", "無法開啟懸浮窗設定");
        TW.put("无法打开无障碍设置", "無法開啟無障礙設定");
        TW.put("无障碍控制：已开启", "無障礙控制：已開啟");
        TW.put("访问密码（可留空）", "訪問密碼（可留空）");
        TW.put("请先授予悬浮窗权限", "請先授予懸浮窗許可權");
        TW.put("密码错误或房间不存在", "密碼錯誤或房間不存在");
        TW.put("悬浮点击指示：已授权", "懸浮點選指示：已授權");
        TW.put("正在共享 · 房间 ", "正在共享 · 房間 ");
        TW.put("没有获得屏幕共享授权", "沒有獲得螢幕共享授權");
        TW.put("网络切换，停止共享 ", "網路切換，停止共享 ");
        TW.put("WIFI 共享屏幕小窗", "WIFI 共享螢幕小窗");
        TW.put("只读 · 点击位置可见", "只讀 · 點選位置可見");
        TW.put("还没有 App 观看者", "還沒有 App 觀看者");
        TW.put("共享端地址 / 完整链接", "共享端地址 / 完整連結");
        TW.put("访问密码（公开房间留空）", "訪問密碼（公開房間留空）");
        TW.put("同网络才能加入这个共享房间", "同網路才能加入這個共享房間");
        TW.put("<p>房间号不正确。</p>", "<p>房間號不正確。</p>");
        TW.put("请先授予悬浮窗权限，再点小窗", "請先授予懸浮窗許可權，再點小窗");
        TW.put("小窗正在显示，点按可回到观看页", "小窗正在顯示，點按可回到觀看頁");
        TW.put("无障碍控制：未开启（观看者无法操作）", "無障礙控制：未開啟（觀看者無法操作）");
        TW.put("' alt='屏幕画面'></div>", "' alt='螢幕畫面'></div>");
        TW.put(" · 只读观看</span></div>", " · 只讀觀看</span></div>");
        TW.put("悬浮点击指示：未授权（观看者点击不会显示）", "懸浮點選指示：未授權（觀看者點選不會顯示）");
        TW.put("允许截屏（不开启时 App 观看端禁止常规截屏）", "允許截圖（不開啟時 App 觀看端禁止常規截圖）");
        TW.put("已获得控制权限：点击或滑动会直接操作共享方屏幕。", "已獲得控制許可權：點選或滑動會直接操作共享方螢幕。");
        TW.put("<p>房间已设置密码，输入后进入只读观看。</p>", "<p>房間已設定密碼，輸入後進入只讀觀看。</p>");
        TW.put("小窗已开启；可拖动、右下角缩放，退出应用后仍会显示", "小窗已開啟；可拖動、右下角縮放，退出應用後仍會顯示");
        TW.put("同一局域网共享屏幕 · 浏览器只读 · App 可控", "同一區域網共享螢幕 · 瀏覽器只讀 · App 可控");
        TW.put("当前房间禁止截屏/录屏（仅对 App 观看端生效）。", "當前房間禁止截圖/錄屏（僅對 App 觀看端生效）。");
        TW.put("点击屏幕会显示点击位置；主持人授权后可远程点击/滑动。", "點選螢幕會顯示點選位置；主持人授權後可遠端點選/滑動。");
        TW.put("<button>进入观看</button></form>", "<button>進入觀看</button></form>");
        TW.put("允许录制本次共享（不开启时 App 观看端禁止常规录屏）", "允許錄製本次共享（不開啟時 App 觀看端禁止常規錄屏）");
        TW.put("只读观看：你的点击只会在共享方屏幕上显示位置，不会操作。", "只讀觀看：你的點選只會在共享方螢幕上顯示位置，不會操作。");
        TW.put("提示：控制需要共享端开启无障碍服务；点击位置需要悬浮窗权限。", "提示：控制需要共享端開啟無障礙服務；點選位置需要懸浮窗許可權。");
        TW.put("留空即公开房间；填写后为密码房间。二维码会带上房间号和密码。", "留空即公開房間；填寫後為密碼房間。二維碼會帶上房間號和密碼。");
        TW.put("房间内所有 App / 电脑端观看者都可以控制屏幕（浏览器除外）", "房間內所有 App / 電腦端觀看者都可以控制螢幕（瀏覽器除外）");
        TW.put("浏览器端只读，不能控制或接收点击；App 观看端才支持授权控制。", "瀏覽器端只讀，不能控制或接收點選；App 觀看端才支援授權控制。");
        TW.put("勾选某位观看者后，他才能在 App 内控制屏幕；未勾选只能看和显示点击位置。", "勾選某位觀看者後，他才能在 App 內控制螢幕；未勾選只能看和顯示點選位置。");
        TW.put("<input name='pw' placeholder='访问密码' autofocus>", "<input name='pw' placeholder='訪問密碼' autofocus>");
        TW.put("允许房间主持人授权的观看者远程点击和滑动这块屏幕。服务只执行房间内已授权的手势，不读取屏幕文字。", "允許房間主持人授權的觀看者遠端點選和滑動這塊螢幕。服務只執行房間內已授權的手勢，不讀取螢幕文字。");
        TW.put("同一 Wi-Fi 下输入共享端显示的地址；共享端可以是手机，也可以是电脑端「共享电脑屏幕」的地址。", "同一 Wi-Fi 下輸入共享端顯示的地址；共享端可以是手機，也可以是電腦端「共享電腦螢幕」的地址。");
        TW.put("<div class='bar'><strong>WIFI 共享屏幕</strong><span>房间 ", "<div class='bar'><strong>WIFI 共享螢幕</strong><span>房間 ");
        TW.put("<div class='tip'>浏览器端只能观看，不能控制共享方；仅同一局域网可加入，切换网络会断开。浏览器无法被共享端强制禁止系统截屏/录屏。</div>", "<div class='tip'>瀏覽器端只能觀看，不能控制共享方；僅同一區域網可加入，切換網路會斷開。瀏覽器無法被共享端強制禁止系統截圖/錄屏。</div>");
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
