package com.clearblue.adskip;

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
    private static final String TW_FROM = "与丢两个临为么义于仪优会传体关内写况冻击则别务动势历发变台号后听启响图备复对导峰并广应开弃归录径总护拦择据摇数断无时显机权条来极标样没浅点独现画监碍离种类级线经结绕络绝统缓网节观规视览计记许设访识询该请读负责败趋转载较输过运还这进远连选里钟钮闭问间阶随页项";
    private static final String TW_TO = "與丟兩個臨爲麼義於儀優會傳體關內寫況凍擊則別務動勢歷發變臺號後聽啓響圖備復對導峯並廣應開棄歸錄徑總護攔擇據搖數斷無時顯機權條來極標樣沒淺點獨現畫監礙離種類級線經結繞絡絕統緩網節觀規視覽計記許設訪識詢該請讀負責敗趨轉載較輸過運還這進遠連選裏鍾鈕閉問間階隨頁項";

    static {
        init0();
        init1();
        init2();
        for (int i = 0; i < TW_FROM.length(); i++) TW_CHAR.put(TW_FROM.charAt(i), TW_TO.charAt(i));
        sortKeys(EN_KEYS, EN);
        sortKeys(TW_KEYS, TW);
    }

    private static void init0() {
        EN.put("分", "min");
        EN.put("天", "days");
        EN.put("时", "Time");
        EN.put(" 条", " items");
        EN.put(" 次", "Minor");
        EN.put("0分", "0 minutes");
        EN.put("1天", "1 day");
        EN.put("2天", "2 days");
        EN.put("5天", "5 days");
        EN.put("保存", "Save");
        EN.put("停止", "Stop");
        EN.put("关于", "About");
        EN.put("取消", "Cancel");
        EN.put("外观", "Appearance");
        EN.put("应用", "Apps");
        EN.put("开关", "Switch");
        EN.put("扇形", "Fan");
        EN.put("折线", "Line");
        EN.put("拦截", "Intercept.");
        EN.put("本地", "Local");
        EN.put("概览", "Overview");
        EN.put("浅色", "Light");
        EN.put("深色", "Dark");
        EN.put("稍后", "Later.");
        EN.put("规则", "Rule");
        EN.put("设置", "Settings");
        EN.put("跳过", "Skip");
        EN.put("较早", "Earlier");
        EN.put("通知", "Notifications");
        EN.put("防护", "Protection");
        EN.put("10天", "10 days");
        EN.put("15天", "15 days");
        EN.put("1小时", "1 hour");
        EN.put("2小时", "Two hours.");
        EN.put("30天", "30 days");
        EN.put("4小时", "Four hours.");
        EN.put("8小时", "Eight hours.");
        EN.put("去开启", "Turn it on.");
        EN.put("去授权", "To authorize.");
        EN.put("启动中", "Starting");
        EN.put("已保护", "Protected");
        EN.put("已关闭", "Closed");
        EN.put("已开启", "Enabled");
        EN.put("已拦截", "Intercepted");
        EN.put("已授权", "Authorized");
        EN.put("已清空", "Cleared");
        EN.put("已连接", "Connected");
        EN.put("待授权", "To be authorized");
        EN.put("拦截率", "Interception rate");
        EN.put("摇一摇", "Shake it.");
        EN.put("未启用", "Not enabled");
        EN.put("未开启", "Unopened");
        EN.put("未授权", "Unauthorized");
        EN.put("未连接", "Not connected");
        EN.put("查询 ", "Question");
        EN.put("版本 ", "Version");
        EN.put("自定义", "Custom");
        EN.put("读取中", "Reading");
        EN.put("运行中", "Running");
        EN.put("16小时", "Sixteen hours.");
        EN.put("30分钟", "Thirty minutes.");
        EN.put("关闭广告", "Close Advertising");
        EN.put("加入屏蔽", "Add Block");
        EN.put("尚未读取", "Not read yet");
        EN.put("广告拦截", "Interception of advertising");
        EN.put("广告窗口", "Advertising Window");
        EN.put("应用识别", "Apply Identification");
        EN.put("开始时间", "Start Time");
        EN.put("总查询 ", "General queries");
        EN.put("总查询数", "Total queries");
        EN.put("拦截数量", "Number of interceptions");
        EN.put("拦截最多", "Most intercepted.");
        EN.put("拦截记录", "Interception records");
        EN.put("拦截趋势", "Interception trends");
        EN.put("最近拦截", "We've been intercepting.");
        EN.put("权限中心", "Competence Centre");
        EN.put("极速跳过", "Speed Skip");
        EN.put("查看全部", "View All");
        EN.put("点击允许", "Click permission");
        EN.put("结束时间", "End Time");
        EN.put("跟随系统", "Follow system");
        EN.put("跳过广告", "Skip Advertising");
        EN.put("运行日志", "Run Log");
        EN.put("去权限中心", "Go to Access.");
        EN.put("后台/系统", "Backstage/system");
        EN.put("启动失败：", "Launch failed:");
        EN.put("应用内防护", "Application protection");
        EN.put("摇一摇防护", "Shake it off.");
        EN.put("自定义屏蔽", "Custom Block");
        EN.put("自定义放行", "Custom Release");
        EN.put("规则 · ", "Rule .");
        EN.put("规则与网络", "Rules and Networks");
        EN.put("跳过此广告", "Skip this ad");
        EN.put("\n应用识别：", "Application Identification:");
        EN.put(" · 拦截 ", ":: Interception");
        EN.put(" · 规则 ", "• Rules");
        EN.put(" 个广告域名", "Advertising domain name");
        EN.put(" 条，放行 ", "Article, release.");
        EN.put(" 次，拦截 ", "Repeat, intercept.");
        EN.put("VPN 授权", "VPN Authorization");
        EN.put("使用情况访问", "Use access");
        EN.put("广告窗口识别", "Advertising window recognition");
        EN.put("开始本次运行", "Start this run");
        EN.put("开屏广告拦截", "Open-screen ad intercept.");
        EN.put("开屏广告跳过", "Open Advertising Skipped");
        EN.put("本次运行结束", "End of run");
        EN.put("查看权限中心", "View Permission Center");
        EN.put("重新加载规则", "Reload Rules");
        EN.put("DNS：读取中", "DNS: Reading");
        EN.put("已请求重新加载", "Reload requested");
        EN.put("已请求；可关闭", "requested;can close");
        EN.put("应用识别 · ", "Application Identification .");
        EN.put("未授权/未启动", "Unauthorized/not started");
        EN.put("清空日志与统计", "Empty Log and Statistics");
        EN.put("私人 DNS:", "Private DNS:");
        EN.put("自定义屏蔽域名", "Custom block domain name");
        EN.put("自定义放行域名", "Custom Release Domain Name");
        EN.put("自定义统计时间", "Custom Statistics Time");
        EN.put("节省流量(估)", "Flow savings (estimated)");
        EN.put("还没有拦截数据", "There's no intercept yet.");
        EN.put("还没有拦截记录", "There are no intercepts yet.");
        EN.put("还没有运行日志", "No running log yet");
        EN.put("选择日期/时间", "Date/time selected");
        EN.put("冻结摇一摇传感器", "Freezing the rocking sensors");
        EN.put("已保护：已查询 ", "Protected: Queryed");
        EN.put("已加入自定义屏蔽", "Custom Block has been added");
        EN.put("开启广告窗口识别", "Open Advertising Window Recognition");
        EN.put("极速跳过开屏广告", "Jumping fast over the screen ad.");
        EN.put("现在 · 峰值 ", "Now... peak.");
        EN.put("  ·  已拦截 ", ":: Intercepted");
        EN.put("  ·  拦截率 ", ":: Interception rate");
        EN.put("VPN 权限已授权", "VPN Permissions Authorized");
        EN.put("为什么需要这些权限", "Why do you need these privileges?");
        EN.put("关闭并停止 VPN", "Close and Stop VPN");
        EN.put("已保护，统计已清零", "It's protected. The statistics are clean.");
        EN.put("开屏广告拦截已保护", "Opened ads are protected.");
        EN.put("正在关闭 VPN…", "Closing VPN...");
        EN.put("正在建立 VPN…", "Creating VPN...");
        EN.put(" · 广告窗口识别：", ":: Advertising window recognition:");
        EN.put("FGH 开屏广告拦截", "FGH Open Advertisement Interception");
    }

    private static void init1() {
        EN.put("授权 Shizuku", "Authority, Shizuku.");
        EN.put("等待 VPN 授权…", "Waiting for VPN authorization...");
        EN.put(" · 私人 DNS: ", "• Private DNS:");
        EN.put("已临时冻结传感器/定位", "Sensor/positioning temporarily frozen");
        EN.put("已恢复传感器/定位权限", "Sensor/positioning privileges restored");
        EN.put("搜索应用名、包名、域名", "Search for applications, package names, domain names");
        EN.put("正在建立本地 VPN…", "Creating local VPN...");
        EN.put("规则已重新加载：屏蔽 ", "Rules reloaded: shield");
        EN.put(" · 未启用私人 DNS", "No private DNS enabled");
        EN.put("网络已断开，等待重新连接", "Network has been disconnected pending reconnection");
        EN.put("这个时间段还没有拦截记录", "There are no intercepts at this time.");
        EN.put("已停止 · 下面是历史统计", "Stopped. Here's history statistics.");
        EN.put("广告跳转落地页，已自动返回", "Advertisement jumps to page, returns automatically");
        EN.put("正在建立本地 DNS 拦截…", "Creating local DNS intercept...");
        EN.put("未授权（日志只能显示未知应用）", "Unauthorized (logs only show unknown applications)");
        EN.put("需要允许 VPN 才能拦截广告", "We need to allow VPN to intercept the ad.");
        EN.put("4. 通知：保持前台拦截服务\n\n", "Notification: maintenance of front-office interception services");
        EN.put("已保存，规则会在下一次加载时生效", "Saved. The rules will take effect at the next loading.");
        EN.put("已关闭广告拦截，VPN 正在停止", "Closed ad intercept, VPN stopping.");
        EN.put("广告没有跳过按钮，已返回应用主页", "Advertisement did not skip the button and returned to apply homepage");
        EN.put("折线和扇形两种视图，各自独立动画", "Animated independently with two views: a line and a fan");
        EN.put("DNS 已变化，VPN 重建失败：", "DNS changed, VPN reconstruction failed:");
        EN.put("先打开 Shizuku 并启动服务", "Open Shizuku and start service first");
        EN.put("VPN 授权被拒绝，广告拦截不会工作", "VPN denied permission. Advertisement intercept won't work.");
        EN.put("已自动跳过开屏广告，直接进入应用主页", "Automatically skip open-screened ads and go directly to the application home page");
        EN.put("时间格式不对，或结束时间早于开始时间", "The time format is not correct, or the end is earlier than the beginning");
        EN.put("识别到广告页，传感器/定位已临时冻结", "Identification to ad page, sensor/position temporarily frozen");
        EN.put("还需要开启“广告窗口识别”无障碍服务", "Access to Advertising Window Identification is also required");
        EN.put("开始时间（可手动输入，也可点“选择”）", "Start time (to enter manually or click Selection)");
        EN.put("未开启：打开开关并允许 VPN 后生效", "Not started: effective after opening switch and allowing VPN");
        EN.put("首次使用需要集中授权 4 项权限：\n\n", "The first use requires centralized authorization of 4 lines of authority:");
        EN.put("本地 DNS 拦截 · 不经过外部服务器", "Local DNS, intercept. No external servers.");
        EN.put("网络 DNS 已变化，VPN 已自动重建", "Network DNS changed, VPN automatically rebuilt");
        EN.put("已保护 · 广告请求在 DNS 阶段被丢弃", "Protected . Advertising request abandoned at DNS stage");
        EN.put("所有授权集中在这里，不用在各个页面来回找。", "All the authorizations are here, not on every page.");
        EN.put("极速跳过还需要开启“广告窗口识别”无障碍服务", "We need to open the \"advertising window recognition\" barrier-free service to jump fast.");
        EN.put("3. 无障碍：识别广告窗口并点“跳过/关闭”\n", "Accessibility: identify advertising windows and click \"jumping/closing\"");
        EN.put("1. VPN：在本机 DNS 阶段拦截广告域名\n", "1. VPN: Intercept advertising domain names at the DNS stage");
        EN.put("2. 使用情况访问：显示应用图标、应用名和包名\n", "2. Access: display of application icons, application names and package names");
        EN.put("VPN 建立失败：系统没有可用 DNS 或未授权", "VPN creation failed: system is not available DNS or unauthorized");
        EN.put("广告页临时冻结加速度计/陀螺仪和定位，离开后恢复", "Advertising pages temporarily frozen accelerometers/gyroscopes and positioning, restored after departure");
        EN.put("识别到“跳过/关闭”自动点击；找不到就直接返回主页", "Automatic click recognized; return to main if not found Page");
        EN.put("Shizuku：只用于临时冻结广告页的传感器和定位。", "Shizuku: Sensors and positioning only for temporary freezing of advertising pages.");
        EN.put("无障碍只读窗口类型与按钮文字，不读输入、不点其他内容", "Accessibility-only window type and button text without reading input or other content");
        EN.put("本地 DNS 拦截，不导出日志，不接受远程规则下发。", "Local DNS intercept, do not export logs, do not accept remote distribution.");
        EN.put("本地 VPN 只接管 DNS；拦截后直接放行应用主页", "Local VPN only takes over DNS; post-stop direct release application home page");
        EN.put("DNS 已变化，但 VPN 重建失败；请关掉再打开总开关", "DNS has changed, but VPN reconstruction failed; please turn off and open the drive Off");
        EN.put("无障碍：识别广告页并点“跳过/关闭”；不监听输入内容。\n", "Accessibility: Recognize advertising pages and click \" Skip/Close\"; do not listen to input.");
        EN.put("已保护：DNS 级广告拦截已开启，开屏广告在加载阶段被拦掉", "Protected: DNS-level ad-stopped and screen-opened ad stopped during loading");
        EN.put("已保护；系统私人 DNS 已开启，部分查询可能绕过本机规则", "Protected; private DNS system is open, and some queries may bypass the rules");
        EN.put("VPN：在本机 DNS 阶段丢弃广告请求，流量不离开设备。\n", "VPN: Discarding advertising requests at this stage of the DNS and not leaving the equipment.");
        EN.put("所有授权统一放在“设置 → 权限中心”，点一下就能逐项开启。", "All the authorizations are placed in the \"Standing the Permission Centre\" and can be opened item by item at a single point.");
        EN.put("Shizuku 未连接：先打开 Shizuku 应用并启动服务", "Shizuku not connected: open Shizuku application and start service first");
        EN.put("使用情况访问：把域名归到具体应用，日志才能显示应用图标和名字。\n", "Use access: If domain names are assigned to specific applications, the log will display the applicable icons and names.");
        EN.put("把这个域名加入自定义屏蔽？\n\n只影响 DNS 查询；已有缓存或 IP 直连不受影响。", "Add this domain name to the custom shield?\n\nOnly affect DNS queries; Cache already exists or IP links are not affected.");
        EN.put("每行一个域名，也支持逗号/空格分隔；放行优先。只写域名，不要写 http:// 或路径。", "One domain name per row also supports comma/space separation; release priority. Write domain names only, do not write http:// or path.");
        EN.put("开屏广告被 DNS 拦截后，下面的“极速跳过”负责把还停在广告页的应用直接送回主页；需要无障碍权限。", "After the opening ad was stopped by the DNS, the “extreme jump” below is responsible for the direct return of applications that are still parked on the advertising page to the home page; accessibility is required.");
        EN.put("只监听窗口类型和“摇一摇/跳过广告”等字样，用于识别广告页并临时冻结该应用的传感器和定位；不点击、不读取输入框、不上传内容。", "Monitor only the type of window and the words \"scrambling/jumping advertising\" for the purpose of identifying the page and temporarily freezing the sensor and positioning of the application; without clicking, without reading input frames and without uploading content.");
        TW.put("分", "分");
        TW.put("天", "天");
        TW.put("时", "時");
        TW.put(" 条", " 條");
        TW.put(" 次", " 次");
        TW.put("0分", "0分");
        TW.put("1天", "1天");
        TW.put("2天", "2天");
        TW.put("5天", "5天");
        TW.put("保存", "儲存");
        TW.put("停止", "停止");
        TW.put("关于", "關於");
        TW.put("取消", "取消");
        TW.put("外观", "外觀");
        TW.put("应用", "應用");
        TW.put("开关", "開關");
        TW.put("扇形", "扇形");
        TW.put("折线", "折線");
        TW.put("拦截", "攔截");
        TW.put("本地", "本地");
        TW.put("概览", "概覽");
        TW.put("浅色", "淺色");
        TW.put("深色", "深色");
        TW.put("稍后", "稍後");
        TW.put("规则", "規則");
        TW.put("设置", "設定");
        TW.put("跳过", "跳過");
        TW.put("较早", "較早");
        TW.put("通知", "通知");
        TW.put("防护", "防護");
        TW.put("10天", "10天");
        TW.put("15天", "15天");
        TW.put("1小时", "1小時");
        TW.put("2小时", "2小時");
        TW.put("30天", "30天");
        TW.put("4小时", "4小時");
        TW.put("8小时", "8小時");
        TW.put("去开启", "去開啟");
        TW.put("去授权", "去授權");
        TW.put("启动中", "啟動中");
        TW.put("已保护", "已保護");
        TW.put("已关闭", "已關閉");
        TW.put("已开启", "已開啟");
        TW.put("已拦截", "已攔截");
        TW.put("已授权", "已授權");
        TW.put("已清空", "已清空");
        TW.put("已连接", "已連線");
        TW.put("待授权", "待授權");
        TW.put("拦截率", "攔截率");
        TW.put("摇一摇", "搖一搖");
        TW.put("未启用", "未啟用");
        TW.put("未开启", "未開啟");
        TW.put("未授权", "未授權");
        TW.put("未连接", "未連線");
        TW.put("查询 ", "查詢 ");
        TW.put("版本 ", "版本 ");
        TW.put("自定义", "自定義");
        TW.put("读取中", "讀取中");
        TW.put("运行中", "執行中");
        TW.put("16小时", "16小時");
        TW.put("30分钟", "30分鐘");
        TW.put("关闭广告", "關閉廣告");
        TW.put("加入屏蔽", "加入遮蔽");
        TW.put("尚未读取", "尚未讀取");
        TW.put("广告拦截", "廣告攔截");
        TW.put("广告窗口", "廣告視窗");
        TW.put("应用识别", "應用識別");
        TW.put("开始时间", "開始時間");
        TW.put("总查询 ", "總查詢 ");
        TW.put("总查询数", "總查詢數");
        TW.put("拦截数量", "攔截數量");
        TW.put("拦截最多", "攔截最多");
        TW.put("拦截记录", "攔截記錄");
        TW.put("拦截趋势", "攔截趨勢");
        TW.put("最近拦截", "最近攔截");
        TW.put("权限中心", "許可權中心");
        TW.put("极速跳过", "極速跳過");
        TW.put("查看全部", "檢視全部");
        TW.put("点击允许", "點選允許");
        TW.put("结束时间", "結束時間");
        TW.put("跟随系统", "跟隨系統");
        TW.put("跳过广告", "跳過廣告");
    }

    private static void init2() {
        TW.put("运行日志", "執行日誌");
        TW.put("去权限中心", "去許可權中心");
        TW.put("后台/系统", "後臺/系統");
        TW.put("启动失败：", "啟動失敗：");
        TW.put("应用内防护", "應用內防護");
        TW.put("摇一摇防护", "搖一搖防護");
        TW.put("自定义屏蔽", "自定義遮蔽");
        TW.put("自定义放行", "自定義放行");
        TW.put("规则 · ", "規則 · ");
        TW.put("规则与网络", "規則與網路");
        TW.put("跳过此广告", "跳過此廣告");
        TW.put("\n应用识别：", "\n應用識別：");
        TW.put(" · 拦截 ", " · 攔截 ");
        TW.put(" · 规则 ", " · 規則 ");
        TW.put(" 个广告域名", " 個廣告域名");
        TW.put(" 条，放行 ", " 條，放行 ");
        TW.put(" 次，拦截 ", " 次，攔截 ");
        TW.put("VPN 授权", "VPN 授權");
        TW.put("使用情况访问", "使用情況訪問");
        TW.put("广告窗口识别", "廣告視窗識別");
        TW.put("开始本次运行", "開始本次執行");
        TW.put("开屏广告拦截", "開屏廣告攔截");
        TW.put("开屏广告跳过", "開屏廣告跳過");
        TW.put("本次运行结束", "本次執行結束");
        TW.put("查看权限中心", "檢視許可權中心");
        TW.put("重新加载规则", "重新載入規則");
        TW.put("DNS：读取中", "DNS：讀取中");
        TW.put("已请求重新加载", "已請求重新載入");
        TW.put("已请求；可关闭", "已請求；可關閉");
        TW.put("应用识别 · ", "應用識別 · ");
        TW.put("未授权/未启动", "未授權/未啟動");
        TW.put("清空日志与统计", "清空日誌與統計");
        TW.put("私人 DNS:", "私人 DNS:");
        TW.put("自定义屏蔽域名", "自定義遮蔽域名");
        TW.put("自定义放行域名", "自定義放行域名");
        TW.put("自定义统计时间", "自定義統計時間");
        TW.put("节省流量(估)", "節省流量(估)");
        TW.put("还没有拦截数据", "還沒有攔截資料");
        TW.put("还没有拦截记录", "還沒有攔截記錄");
        TW.put("还没有运行日志", "還沒有執行日誌");
        TW.put("选择日期/时间", "選擇日期/時間");
        TW.put("冻结摇一摇传感器", "凍結搖一搖感測器");
        TW.put("已保护：已查询 ", "已保護：已查詢 ");
        TW.put("已加入自定义屏蔽", "已加入自定義遮蔽");
        TW.put("开启广告窗口识别", "開啟廣告視窗識別");
        TW.put("极速跳过开屏广告", "極速跳過開屏廣告");
        TW.put("现在 · 峰值 ", "現在 · 峰值 ");
        TW.put("  ·  已拦截 ", "  ·  已攔截 ");
        TW.put("  ·  拦截率 ", "  ·  攔截率 ");
        TW.put("VPN 权限已授权", "VPN 許可權已授權");
        TW.put("为什么需要这些权限", "為什麼需要這些許可權");
        TW.put("关闭并停止 VPN", "關閉並停止 VPN");
        TW.put("已保护，统计已清零", "已保護，統計已清零");
        TW.put("开屏广告拦截已保护", "開屏廣告攔截已保護");
        TW.put("正在关闭 VPN…", "正在關閉 VPN…");
        TW.put("正在建立 VPN…", "正在建立 VPN…");
        TW.put(" · 广告窗口识别：", " · 廣告視窗識別：");
        TW.put("FGH 开屏广告拦截", "FGH 開屏廣告攔截");
        TW.put("授权 Shizuku", "授權 Shizuku");
        TW.put("等待 VPN 授权…", "等待 VPN 授權…");
        TW.put(" · 私人 DNS: ", " · 私人 DNS: ");
        TW.put("已临时冻结传感器/定位", "已臨時凍結感測器/定位");
        TW.put("已恢复传感器/定位权限", "已恢復感測器/定位許可權");
        TW.put("搜索应用名、包名、域名", "搜尋應用名、包名、域名");
        TW.put("正在建立本地 VPN…", "正在建立本地 VPN…");
        TW.put("规则已重新加载：屏蔽 ", "規則已重新載入：遮蔽 ");
        TW.put(" · 未启用私人 DNS", " · 未啟用私人 DNS");
        TW.put("网络已断开，等待重新连接", "網路已斷開，等待重新連線");
        TW.put("这个时间段还没有拦截记录", "這個時間段還沒有攔截記錄");
        TW.put("已停止 · 下面是历史统计", "已停止 · 下面是歷史統計");
        TW.put("广告跳转落地页，已自动返回", "廣告跳轉落地頁，已自動返回");
        TW.put("正在建立本地 DNS 拦截…", "正在建立本地 DNS 攔截…");
        TW.put("未授权（日志只能显示未知应用）", "未授權（日誌只能顯示未知應用）");
        TW.put("需要允许 VPN 才能拦截广告", "需要允許 VPN 才能攔截廣告");
        TW.put("4. 通知：保持前台拦截服务\n\n", "4. 通知：保持前臺攔截服務\n\n");
        TW.put("已保存，规则会在下一次加载时生效", "已儲存，規則會在下一次載入時生效");
        TW.put("已关闭广告拦截，VPN 正在停止", "已關閉廣告攔截，VPN 正在停止");
        TW.put("广告没有跳过按钮，已返回应用主页", "廣告沒有跳過按鈕，已返回應用主頁");
        TW.put("折线和扇形两种视图，各自独立动画", "折線和扇形兩種檢視，各自獨立動畫");
        TW.put("DNS 已变化，VPN 重建失败：", "DNS 已變化，VPN 重建失敗：");
        TW.put("先打开 Shizuku 并启动服务", "先開啟 Shizuku 並啟動服務");
        TW.put("VPN 授权被拒绝，广告拦截不会工作", "VPN 授權被拒絕，廣告攔截不會工作");
        TW.put("已自动跳过开屏广告，直接进入应用主页", "已自動跳過開屏廣告，直接進入應用主頁");
        TW.put("时间格式不对，或结束时间早于开始时间", "時間格式不對，或結束時間早於開始時間");
        TW.put("识别到广告页，传感器/定位已临时冻结", "識別到廣告頁，感測器/定位已臨時凍結");
        TW.put("还需要开启“广告窗口识别”无障碍服务", "還需要開啟“廣告視窗識別”無障礙服務");
        TW.put("开始时间（可手动输入，也可点“选择”）", "開始時間（可手動輸入，也可點“選擇”）");
        TW.put("未开启：打开开关并允许 VPN 后生效", "未開啟：開啟開關並允許 VPN 後生效");
        TW.put("首次使用需要集中授权 4 项权限：\n\n", "首次使用需要集中授權 4 項許可權：\n\n");
        TW.put("本地 DNS 拦截 · 不经过外部服务器", "本地 DNS 攔截 · 不經過外部伺服器");
        TW.put("网络 DNS 已变化，VPN 已自动重建", "網路 DNS 已變化，VPN 已自動重建");
        TW.put("已保护 · 广告请求在 DNS 阶段被丢弃", "已保護 · 廣告請求在 DNS 階段被丟棄");
        TW.put("所有授权集中在这里，不用在各个页面来回找。", "所有授權集中在這裡，不用在各個頁面來回找。");
        TW.put("极速跳过还需要开启“广告窗口识别”无障碍服务", "極速跳過還需要開啟“廣告視窗識別”無障礙服務");
        TW.put("3. 无障碍：识别广告窗口并点“跳过/关闭”\n", "3. 無障礙：識別廣告視窗並點“跳過/關閉”\n");
        TW.put("1. VPN：在本机 DNS 阶段拦截广告域名\n", "1. VPN：在本機 DNS 階段攔截廣告域名\n");
        TW.put("2. 使用情况访问：显示应用图标、应用名和包名\n", "2. 使用情況訪問：顯示應用圖示、應用名和包名\n");
        TW.put("VPN 建立失败：系统没有可用 DNS 或未授权", "VPN 建立失敗：系統沒有可用 DNS 或未授權");
        TW.put("广告页临时冻结加速度计/陀螺仪和定位，离开后恢复", "廣告頁臨時凍結加速度計/陀螺儀和定位，離開後恢復");
        TW.put("识别到“跳过/关闭”自动点击；找不到就直接返回主页", "識別到“跳過/關閉”自動點選；找不到就直接返回主頁");
        TW.put("Shizuku：只用于临时冻结广告页的传感器和定位。", "Shizuku：只用於臨時凍結廣告頁的感測器和定位。");
        TW.put("无障碍只读窗口类型与按钮文字，不读输入、不点其他内容", "無障礙只讀視窗型別與按鈕文字，不讀輸入、不點其他內容");
        TW.put("本地 DNS 拦截，不导出日志，不接受远程规则下发。", "本地 DNS 攔截，不匯出日誌，不接受遠端規則下發。");
        TW.put("本地 VPN 只接管 DNS；拦截后直接放行应用主页", "本地 VPN 只接管 DNS；攔截後直接放行應用主頁");
        TW.put("DNS 已变化，但 VPN 重建失败；请关掉再打开总开关", "DNS 已變化，但 VPN 重建失敗；請關掉再開啟總開關");
        TW.put("无障碍：识别广告页并点“跳过/关闭”；不监听输入内容。\n", "無障礙：識別廣告頁並點“跳過/關閉”；不監聽輸入內容。\n");
        TW.put("已保护：DNS 级广告拦截已开启，开屏广告在加载阶段被拦掉", "已保護：DNS 級廣告攔截已開啟，開屏廣告在載入階段被攔掉");
        TW.put("已保护；系统私人 DNS 已开启，部分查询可能绕过本机规则", "已保護；系統私人 DNS 已開啟，部分查詢可能繞過本機規則");
        TW.put("VPN：在本机 DNS 阶段丢弃广告请求，流量不离开设备。\n", "VPN：在本機 DNS 階段丟棄廣告請求，流量不離開裝置。\n");
        TW.put("所有授权统一放在“设置 → 权限中心”，点一下就能逐项开启。", "所有授權統一放在“設定 → 許可權中心”，點一下就能逐項開啟。");
        TW.put("Shizuku 未连接：先打开 Shizuku 应用并启动服务", "Shizuku 未連線：先開啟 Shizuku 應用並啟動服務");
        TW.put("使用情况访问：把域名归到具体应用，日志才能显示应用图标和名字。\n", "使用情況訪問：把域名歸到具體應用，日誌才能顯示應用圖示和名字。\n");
        TW.put("把这个域名加入自定义屏蔽？\n\n只影响 DNS 查询；已有缓存或 IP 直连不受影响。", "把這個域名加入自定義遮蔽？\n\n隻影響 DNS 查詢；已有快取或 IP 直連不受影響。");
        TW.put("每行一个域名，也支持逗号/空格分隔；放行优先。只写域名，不要写 http:// 或路径。", "每行一個域名，也支援逗號/空格分隔；放行優先。只寫域名，不要寫 http:// 或路徑。");
        TW.put("开屏广告被 DNS 拦截后，下面的“极速跳过”负责把还停在广告页的应用直接送回主页；需要无障碍权限。", "開屏廣告被 DNS 攔截後，下面的“極速跳過”負責把還停在廣告頁的應用直接送回主頁；需要無障礙許可權。");
        TW.put("只监听窗口类型和“摇一摇/跳过广告”等字样，用于识别广告页并临时冻结该应用的传感器和定位；不点击、不读取输入框、不上传内容。", "只監聽視窗型別和“搖一搖/跳過廣告”等字樣，用於識別廣告頁並臨時凍結該應用的感測器和定位；不點選、不讀取輸入框、不上傳內容。");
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
