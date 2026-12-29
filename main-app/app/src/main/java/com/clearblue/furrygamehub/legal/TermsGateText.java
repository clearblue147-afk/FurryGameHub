package com.clearblue.furrygamehub.legal;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.app.Activity;

/** 首次使用说明的三语文案，随主软件语言切换。 */
public final class TermsGateText {
    private TermsGateText() {}

    static String tag(Activity a) { return pick(a, "首次使用", "首次使用", "First use"); }
    static String kicker(Activity a) { return pick(a, "开始使用前", "開始使用前", "Before you start"); }
    static String title(Activity a) { return pick(a, "先把这几条\n说清楚。", "先把這幾條\n說清楚。", "A few things\nbefore you start."); }
    static String lead(Activity a) { return pick(a, "这个软件不要求实名，不注册就一个字节都不上传；注册之后，只有你同意公开的那部分资料会传上云。下面几条不是套话，是会直接影响你怎么用它的内容。", "這個軟體不要求實名，不註冊就一個位元組都不上傳；註冊之後，只有你同意公開的那部分資料會傳上雲。下面幾條不是套話，是會直接影響你怎麼用它的內容。", "This app requires no real-name registration and uploads nothing unless you register; after registering, only the profile you agree to publish goes online. These points are not boilerplate; they directly affect how you use it."); }
    static String agree(Activity a) { return pick(a, "我已读完并同意上述说明、全部条款与隐私政策", "我已讀完並同意上述說明、全部條款與隱私政策", "I have read and agree to the notes above, all terms and the privacy policy"); }
    static String hint(Activity a) { return pick(a, "先勾选这一项，下面的按钮才能点", "先勾選這一項，下面的按鈕才能點", "Tick this box first to enable the button below"); }
    static String go(Activity a) { return pick(a, "同意并继续", "同意並繼續", "Agree and continue"); }
    static String quit(Activity a) { return pick(a, "不同意，退出并卸载", "不同意，退出並卸載", "Disagree: exit and uninstall"); }
    static String user(Activity a) { return pick(a, "《用户协议》", "《使用者協議》", "User Agreement"); }
    static String priv(Activity a) { return pick(a, "《隐私政策》", "《隱私政策》", "Privacy Policy"); }
    static String userDoc(Activity a) { return pick(a, "用户服务与使用协议", "使用者服務與使用協議", "User Service and Use Agreement"); }
    static String privDoc(Activity a) { return pick(a, "隐私政策", "隱私政策", "Privacy Policy"); }
    static String legal(Activity a) {
        int lang = LocaleHelper.langIndex(a);
        if (lang == 2) return "Read all " + Legal.countLabel(a) + "  ›";
        if (lang == 1) return "查看完整的 " + Legal.countLabel(a) + " 協議與條款  ›";
        return "查看完整的 " + Legal.countLabel(a) + " 协议与条款  ›";
    }

    static String[][] points(Activity a) {
        int lang = LocaleHelper.langIndex(a);
        if (lang == 2) return POINTS_EN;
        if (lang == 1) return POINTS_TW;
        return POINTS_ZH;
    }

    private static String pick(Activity a, String zh, String tw, String en) {
        int lang = LocaleHelper.langIndex(a);
        return lang == 2 ? en : lang == 1 ? tw : zh;
    }

    private static final String[][] POINTS_ZH = {
            new String[]{"01", "内容、工具和插件入口", "主软件负责内容索引、页面工具和插件入口；点开第三方条目后会跳到对方页面，对方的内容、收费和安全性跟这个软件没有关系。"},
            new String[]{"02", "标“未审”的先自己判断", "没有实际验证过的应用会标出来。装不装、给什么权限，最后要你自己决定。"},
            new String[]{"03", "二十六个插件都是独立安装包", "视频音频、文件管理、灵动岛、翻译、性能提升、金属探测、假来电、视频水印摩尔纹保护、火花续期、真“闹”钟、WIFI共享屏幕、强制赋予权限、关闭 WIFI 权限、关闭应用、开屏广告、墨阁、澄野壁纸、多窗工坊、字海、SVG 工坊、墨卷、EXE 兼容、MC 皮肤工坊、小功能、独立桌面、存储实验室，二十六个插件分别安装、分别签名。插件有自己的权限和数据，卸载主软件不会带走插件，卸载插件也不影响主软件。"},
            new String[]{"04", "数据只放在本机", "设置、收藏、条款状态、插件列表都在应用私有目录，按账号分开存；金属探测的记录和 CSV/JSON、假来电的通话记录也只写到本机。不注册就没有任何上传；注册后只有你打开的公开分栏会传到第三方公开托管，作者也读不到你本机的东西。卸载或清数据会一起删除，重要内容自己导出留一份。"},
            new String[]{"05", "性能插件会改系统参数", "“性能提升”插件可能修改 CPU/GPU 调频、温控、刷新率、后台进程、悬浮窗和 200 项分类开关；部分功能需要 Shizuku 或 root。开启后可能发热、耗电、后台消息中断，甚至让系统不稳定。每项操作前都有二次确认，重要数据请先备份；出问题可在插件里恢复默认或卸载。"},
            new String[]{"06", "假来电只是本地模拟", "“假来电”可通过系统 Telecom 自管来电，也可以只用插件界面；按开关播放本机铃声/震动/TTS，并可写系统通话记录和通讯录联系人，但不拨运营商真电话、不产生话费。不要拿它冒充公安、银行、医院、客服或紧急号码去骗人；由此产生的纠纷由使用者自己承担。"},
            new String[]{"07", "金属探测只做辅助参考", "“金属探测”真实读取磁力计、加速度计和陀螺仪，不伪造读数；手机内部磁铁、倾斜、附近音箱/无线充电板都会干扰。它不能判断金属种类、深度和精确距离，金/银/铜/铝基本测不到，不能当专业探测设备。"},
            new String[]{"08", "视频水印摩尔纹保护只处理你选的素材", "“视频水印摩尔纹保护”只处理你主动导入的视频或图片，水印在下、摩尔纹在上，导出会真实重编码并保留原音频。请只对自己拥有权利或已获得授权的素材使用，不要用它遮盖他人版权标识或规避平台审核。"},
            new String[]{"09", "真“闹”钟的音源与听力安全", "「真“闹”钟」可选系统闹钟、脉冲双音、高低警报、机械老铃、低频硬蜂鸣、极吵·惊吓录音或本地音频；每个都能试听，试听音量已限制。极吵录音必须先试听 3 秒、音量 25%，并摘掉耳机；正式响铃会拉满闹钟音量，可能伤听力，不要贴耳。不要用于骚扰、恶作剧或替代医疗、消防等紧急提醒。"},
            new String[]{"10", "下载中心和网盘密码", "插件下载地址分直链和网盘页：直链由主软件直接下载，点击就能装；蓝奏云、迅雷等网盘页会打开浏览器并显示提取码。下载任务、进度和文件只存在本机；一键更新只在有 2 个及以上直链更新时出现，网盘页需要逐个打开。网盘页面、验证码、广告和文件安全由网盘控制，主软件不担保其完整性与安全性。"},
            new String[]{"11", "关于页的作品与账号清单", "关于页的作品、账号和群聊链接来自随软件打包的本地清单，主软件不联网维护这份清单；第三方站点是否还能打开、内容是否变化，由对方决定，主软件不担保长期有效。"},
            new String[]{"12", "成人内容、标签与筛选", "本软件索引的部分条目属于成人内容、含成人内容或存在低概率成人剧情，只适合 18 岁以上。列表和详情会标出分级；应用页侧栏可以选择全年龄、成人向、含成人内容、可选、低概率或待核。标签由版本内置，不能手动修改；没有选择任何标签时全部显示，想避开成人内容请主动选全年龄。"},
            new String[]{"13", "不要钱、没有服务器、纯公益", "主软件和作者提供的插件入口不收费，没有会员、充值或付费内容；账号只为本机登录与云名片校验存在。作者没有用于收集数据或远程控制的服务器，所有记录都在本机；云名片落在第三方公开代码托管上，作者读不到你本机的数据。第三方平台自己的收费与作者无关。"},
            new String[]{"14", "资源库、分类与多语言", "资源库按批次扩充，新增条目默认未审；分类只收软件和游戏，不收录纯网站或索引页；GitHub 只作来源平台，仓库要有源码、Release 或可构建安装包。标签新增来源、许可、语言、内容形态和获取方式。旧标签继续保留并做同义归一，新旧标签都能筛选；简中、繁中、英文界面和简介随版本内置，翻译差异以来源页为准。批量新增不代表已完成安全、版权或分级审核，发现问题请走反馈。"},
    };

    private static final String[][] POINTS_TW = {
            new String[]{"01", "內容、工具和外掛入口", "主軟體負責內容索引、頁面工具和外掛入口；點開第三方條目後會跳到對方頁面，對方的內容、收費和安全性跟這個軟體沒有關係。"},
            new String[]{"02", "標“未審”的先自己判斷", "沒有實際驗證過的應用會標出來。裝不裝、給什麼許可權，最後要你自己決定。"},
            new String[]{"03", "二十六個外掛都是獨立安裝包", "影片音訊、檔案管理、靈動島、翻譯、效能提升、金屬探測、假來電、影片水印摩爾紋保護、火花續期、真“鬧”鍾、WIFI共享螢幕、強制賦予許可權、關閉 WIFI 許可權、關閉應用、開屏廣告、墨閣、澄野壁紙、多窗工坊、字海、SVG 工坊、墨卷、EXE 相容、MC 皮膚工坊、小功能、獨立桌面，二十六個外掛分別安裝、分別簽名。外掛有自己的許可權和資料，解除安裝主軟體不會帶走外掛，解除安裝外掛也不影響主軟體。"},
            new String[]{"04", "資料只放在本機", "設定、收藏、條款狀態、外掛列表都在應用私有目錄，按賬號分開存；金屬探測的記錄和 CSV/JSON、假來電的通話記錄也只寫到本機。不註冊就沒有任何上傳；註冊後只有你開啟的公開分欄會傳到第三方公開託管，作者也讀不到你本機的東西。解除安裝或清資料會一起刪除，重要內容自己匯出留一份。"},
            new String[]{"05", "效能外掛會改系統引數", "“效能提升”外掛可能修改 CPU/GPU 調頻、溫控、重新整理率、後臺程序、懸浮窗和 200 項分類開關；部分功能需要 Shizuku 或 root。開啟後可能發熱、耗電、後臺訊息中斷，甚至讓系統不穩定。每項操作前都有二次確認，重要資料請先備份；出問題可在外掛裡恢復預設或解除安裝。"},
            new String[]{"06", "假來電只是本地模擬", "“假來電”可透過系統 Telecom 自管來電，也可以只用外掛介面；按開關播放本機鈴聲/震動/TTS，並可寫系統通話記錄和通訊錄聯絡人，但不撥運營商真電話、不產生話費。不要拿它冒充公安、銀行、醫院、客服或緊急號碼去騙人；由此產生的糾紛由使用者自己承擔。"},
            new String[]{"07", "金屬探測只做輔助參考", "“金屬探測”真實讀取磁力計、加速度計和陀螺儀，不偽造讀數；手機內部磁鐵、傾斜、附近音箱/無線充電板都會干擾。它不能判斷金屬種類、深度和精確距離，金/銀/銅/鋁基本測不到，不能當專業探測裝置。"},
            new String[]{"08", "影片水印摩爾紋保護只處理你選的素材", "“影片水印摩爾紋保護”只處理你主動匯入的影片或圖片，水印在下、摩爾紋在上，匯出會真實重編碼並保留原音訊。請只對自己擁有權利或已獲得授權的素材使用，不要用它遮蓋他人版權標識或規避平臺稽核。"},
            new String[]{"09", "真“鬧”鐘的音源與聽力安全", "「真“鬧”鍾」可選系統鬧鐘、脈衝雙音、高低警報、機械老鈴、低頻硬蜂鳴、極吵·驚嚇錄音或本地音訊；每個都能試聽，試聽音量已限制。極吵錄音必須先試聽 3 秒、音量 25%，並摘掉耳機；正式響鈴會拉滿鬧鐘音量，可能傷聽力，不要貼耳。不要用於騷擾、惡作劇或替代醫療、消防等緊急提醒。"},
            new String[]{"10", "下載中心和網盤密碼", "外掛下載位址分直連和網盤頁：直連由主軟體直接下載，點擊就能裝；藍奏雲、迅雷等網盤頁會開啟瀏覽器並顯示提取碼。下載任務、進度和檔案只存在本機；一鍵更新只在有 2 個及以上直連更新時出現，網盤頁需要逐個開啟。網盤頁面、驗證碼、廣告和檔案安全由網盤控制，主軟體不擔保其完整性與安全性。"},
            new String[]{"11", "關於頁的作品與賬號清單", "關於頁的作品、賬號和群聊連結來自隨軟體打包的本地清單，主軟體不聯網維護這份清單；第三方站點是否還能開啟、內容是否變化，由對方決定，主軟體不擔保長期有效。"},
            new String[]{"12", "成人內容、標籤與篩選", "本軟體索引的部分條目屬於成人內容、含成人內容或存在低機率成人劇情，只適合 18 歲以上。列表和詳情會標出分級；應用頁側欄可以選擇全年齡、成人向、含成人內容、可選、低機率或待核。標籤由版本內建，不能手動修改；沒有選擇任何標籤時全部顯示，想避開成人內容請主動選全年齡。"},
            new String[]{"13", "不要錢、沒有伺服器、純公益", "主軟體和作者提供的外掛入口不收費，沒有會員、儲值或付費內容；賬號只為本機登入與雲名片校驗存在。作者沒有用於收集資料或遠端控制的伺服器，所有記錄都在本機；雲名片落在第三方公開程式碼託管上，作者讀不到你本機的資料。第三方平臺自己的收費與作者無關。"},
            new String[]{"14", "資源庫、分類與多語言", "資源庫按批次擴充，新增條目預設未審；分類只收軟體和遊戲，不收錄純網站或索引頁；GitHub 只作來源平台，倉庫要有原始碼、Release 或可建置安裝包。標籤新增來源、許可、語言、內容形態和取得方式。舊標籤繼續保留並做同義歸一，新舊標籤都能篩選；簡中、繁中、英文介面和簡介隨版本內建，翻譯差異以來源頁為準。批次新增不代表已完成安全、版權或分級稽核，發現問題請走反饋。"},
    };

    private static final String[][] POINTS_EN = {
            new String[]{"01", "Content, tools and plugin entries", "The main app indexes content, provides page tools and launches plugins. Tapping a third-party entry takes you to that provider's page; its content, charges and safety are between you and that provider."},
            new String[]{"02", "Check “unreviewed” apps yourself", "Apps that have not been verified are marked. Whether to install and which permissions to grant is your decision."},
            new String[]{"03", "All 26 plugins are separate APKs", "Video/audio, file manager, dynamic island, translator, performance, metal detector, fake call, video watermark/moiré, spark renewal, loud alarm, Wi-Fi Screen, permission force, Wi-Fi block, Close App, Ad Skip, InkShelf, ChengYe Wallpaper, Window Lab, Zi Hai, SVG Studio, NoveScroll, EXE Compat, MC Skin Studio, Mini Tools, HomeDeck and Storage Lab are installed and signed separately. Each plugin has its own permissions and data; uninstalling the main app does not remove plugins, and uninstalling a plugin does not affect the main app."},
            new String[]{"04", "Data stays on this device", "Settings, favorites, terms state and the plugin list live in the app's private directory, kept per account. Metal-detector records/CSV exports and fake-call records also stay local. Nothing is uploaded unless you register; after registering, only the public sections you enabled go to third-party public hosting, and the author still cannot read anything on your device. Uninstalling or clearing data removes it, so export anything important."},
            new String[]{"05", "The performance plugin changes system settings", "Performance may change CPU/GPU frequency, thermal limits, refresh rate, background processes, overlay and 200 category switches; some features need Shizuku or root. It may cause heat, battery drain, interrupted background messages or instability. Every action has a second confirmation; back up important data, and use restore-default or uninstall if problems appear."},
            new String[]{"06", "Fake Call is local simulation only", "Fake Call can use a self-managed Telecom call or only the plugin UI; it plays a local ringtone/vibration/TTS according to your switches and may write a call log or contact, but it does not place carrier calls or create charges. Do not impersonate police, banks, hospitals, support staff or emergency numbers; you bear any dispute."},
            new String[]{"07", "Metal Detector is a rough reference", "It reads the real magnetometer, accelerometer and gyroscope without faking readings; phone magnets, tilting, nearby speakers and wireless chargers interfere. It cannot identify metal type, depth or exact distance; gold, silver, copper and aluminium are essentially undetectable. It is not professional detection equipment."},
            new String[]{"08", "Watermark/moiré only processes media you choose", "It only processes videos or images you explicitly import, draws the watermark below and moiré above, and re-encodes while keeping the original audio. Use only media you own or are authorised to use; do not hide others' copyright notices or evade platform review."},
            new String[]{"09", "Loud Alarm: sound sources and hearing safety", "Sources include system alarm, double pulse, high/low alarm, mechanical bell, low buzzer, scare recording and local audio; all can be previewed at limited volume. The scare recording must be previewed for 3 seconds at 25% with headphones removed. The real alarm raises volume to maximum and may damage hearing; do not hold it to your ear. Do not use it for harassment, pranks or medical/fire emergency alerts."},
            new String[]{"10", "Download center and cloud passwords", "Plugin links are either direct or cloud-share pages: a direct link is downloaded by the app and can be installed immediately; Lancun, Xunlei and similar pages open in a browser and show the extraction code. Tasks, progress and files stay local. One-tap update appears only when at least two direct-link updates exist; cloud-share pages must be opened one by one. The service controls its pages, captcha, ads and file safety; the app does not guarantee their integrity or safety."},
            new String[]{"11", "About-page works and account list", "The works, accounts and group links on About come from a local list bundled with the app; the app does not maintain it online. Whether third-party sites still open or change is up to them, and the app does not guarantee permanent availability."},
            new String[]{"12", "Adult content, tags and filtering", "Some indexed entries are adult content, contain adult content, or have low-probability adult scenes; they are for adults 18+ only. Ratings appear in lists and details; the sidebar filters all ages, adult, contains adult, optional, low-probability or pending. Tags are built into the version and cannot be edited. With no tag selected, everything is shown; choose All ages to avoid adult entries."},
            new String[]{"13", "Free, no server, public-interest", "The main app and author-provided plugin entries are free; there are no memberships, top-ups or paid content. The account exists only for local sign-in and cloud-card verification. The author has no server for collecting data or remote control; all records stay on this device, and cloud cards live on third-party public code hosting that the author cannot read back from your device. Third-party charges are unrelated to the author."},
            new String[]{"14", "Library, categories and languages", "The library is expanded in batches; new entries start as Unreviewed. The library only accepts software and games, not pure websites or index pages. GitHub is a source platform only; a repository must provide source code, a Release or a buildable installer. New source, license, language, content and access tags are added. Legacy tags are kept and normalized so old and new filters both work. Simplified Chinese, Traditional Chinese and English UI and descriptions ship with the build; the source page controls if translations differ. A bulk addition is not a completed safety, copyright or rating review; report problems through feedback."},
    };
}
