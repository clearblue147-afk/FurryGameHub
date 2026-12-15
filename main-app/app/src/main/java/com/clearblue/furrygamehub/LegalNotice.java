package com.clearblue.furrygamehub;

import android.content.Context;

/** 当前版本的更新公告；旧版本公告已从小包内删除，只保留本版。 */
public final class LegalNotice {
    private static final String VERSION = "1.6.0530";

    private LegalNotice() {}

    public static String text(Context c) {
        int lang = LocaleHelper.langIndex(c);
        if (lang == 1) {
            return "FurryGameHub 獸遊聚集 " + VERSION + " 更新公告\n\n"
                    + "開頭\n"
                    + "—這次不寫「優化了部分問題」這種看不出內容的話。\n"
                    + "—下面只寫實際改了什麼、哪裡要注意、哪些地方仍然有限制。\n\n"
                    + "這次改了什麼\n"
                    + "—外掛本輪先更新了四個：影片音訊提取器（字幕軌匯出）、檔案管理（回收站 30 天自動清理）、動態島（通知過濾）、翻譯（術語表匯入匯出）。\n"
                    + "—26 個外掛這次是一個一個改完的，不是只換版本號：關閉應用加了自保護，開屏廣告攔截會先清洗自訂網域規則，墨閣重複匯入同一個資料夾會保留閱讀進度，動態壁紙能清影片快取，多視窗工坊能重設分割版面。\n"
                    + "—字海的標題列會顯示這次檢索命中多少條，超過 2000 條時寫明只列前 2000 條；清空搜尋框後回到全庫字數統計。\n"
                    + "—SVG 工坊匯出前先算這次要寫多少、內部儲存還剩多少，空間不夠直接說需要多少 MB、只剩多少 MB。\n"
                    + "—墨卷的書籤可以長按刪除單條，也可以一次清空全部；只刪書籤，不動閱讀進度和章節。\n"
                    + "—小工具在結果欄加了「清空輸入」，換算法、換單位時不用一個個刪輸入框。\n"
                    + "—MC 皮膚工坊在畫布全空時不允許匯出，避免匯出全透明空白圖。\n"
                    + "—獨立桌面的橫屏選項現在真的能用：方向變了會按橫屏重新排桌面，導覽列改到左側。\n"
                    + "—儲存管理點 root 狀態可以重新檢測，插拔或重新授權後不用退出外掛。\n"
                    + "—主軟體新增連結體檢：開啟軟體後在背景補查過期連結，不影響正常使用。\n"
                    + "—設定裡單獨加了「連結體檢」入口，軟體庫頁面也有一個小標識。\n"
                    + "—點進去看全部連結、失效連結、受限連結和逾時；每一條都能跳回對應詳情頁。\n"
                    + "—失效列表裡每一條左邊有 15×15 的軟體圖示，圖示中心與連結文字中心對齊。\n"
                    + "—所有外掛簡介重寫：只按現有功能寫，不再寫「多少項」「多少點」，也不再把版本更新流水帳塞進簡介。\n"
                    + "—26 個外掛的版本號、版本代碼和下載位址一次校正到目前安裝包，主軟體顯示的「最新版」不再落後一版。\n"
                    + "—外掛列表裡去掉明文網盤密碼：現在全部走 CDN 直鏈，下載不再彈網頁、不再要求輸入提取碼。\n"
                    + "—外掛安裝前繼續校驗包名、版本、簽名和架構；下載失敗保留斷點檔，下次點安裝可以續傳。\n\n"
                    + "EXE 相容\n"
                    + "—拆成 ARM64 與 x86_64 兩個安裝包，使用兩個不同包名，可以同時裝在一台裝置上，不再互相覆蓋。\n"
                    + "—ARM64 包名是 com.clearblue.execompat，x86_64 包名是 com.clearblue.execompat.x86，桌面名稱分別帶架構後綴。\n"
                    + "—主軟體按裝置架構選擇對應包；兩個包的資料、設定和 Linux 子系統各自獨立。\n"
                    + "—ARM64 包保留 Wine、Box64 和 Linux 終端；x86_64 包保留 x86_64 的 Wine 與系統檔案。\n"
                    + "—Linux 子系統目前只有 ARM64 版，x86_64 裝置打不開 Linux 終端；介面會直接寫明，不再假裝可用。\n"
                    + "—取消 EXE 相容裡的新春風格。之前那套風格會讓相容工具箱的主題對不上，打開就崩。\n"
                    + "—修好相容工具箱因為主題不是 AppCompat 而啟動崩潰的問題。\n"
                    + "—終端底部加了下載進度條：顯示正在下載的資源名和百分比，下完自動消失或切到下一項。\n"
                    + "—常用快捷指令改成可收起；橫屏時資訊卡和快捷指令全部放在左欄，終端和輸入放右欄，不再擋住結果。\n"
                    + "—終端輸出改成合併刷新，避免一次把大量文字塞進主執行緒造成無回應。\n\n"
                    + "要注意\n"
                    + "—EXE 相容的 targetSdk 升到 34，補上前台服務類型與通知權限流程，Android 14 上不再靠舊相容行為執行。\n—EXE 相容的兩個包現在可以共存，但同一台裝置只會按目前架構啟動對應版本；不要用另一個架構的包去開同一套容器。\n"
                    + "—x86_64 包只解決 Windows EXE 和 Wine 這條線，Linux 終端不在這個包裡。\n"
                    + "—連結體檢是背景任務，第一次打開可能要多等一會兒；查的是回應狀態，不會下載檔案，也不會把網址傳到作者伺服器。\n"
                    + "—連結失效不一定代表軟體下架：有的站點會擋自動請求，顯示「受限」而不是「失效」，點進詳情頁仍可手動打開。\n\n"
                    + "結尾\n"
                    + "—原始碼仍在 GitHub：https://github.com/clearblue147-afk/FurryGameHub\n"
                    + "—有問題請帶上版本、頁面、操作步驟和日誌，只寫「有 bug」沒辦法定位。\n"
                    + "—這次就到這裡。\n\n"
                    + "FurryGameHub 獸遊聚集感謝你的使用、回饋、投稿與建議";
        }
        if (lang == 0) {
            return "FurryGameHub 兽游聚集 " + VERSION + " 更新公告\n\n"
                    + "开头\n"
                    + "—这次不写“优化了部分问题”这种看不出内容的话。\n"
                    + "—下面只写实际改了什么、哪里要注意、哪些地方仍然有限制。\n\n"
                    + "这次改了什么\n"
                    + "—26 个插件这次是一个一个改完的，不是只换版本号：关闭应用加了自保护，开屏广告拦截会先清洗自定义域名规则，墨阁重复导入同一文件夹会保留阅读进度，动态壁纸能清视频缓存，多窗工坊能重置分屏布局。\n"
                    + "—字海的标题栏会显示这次检索命中了多少条，超过 2000 条时写明只列前 2000 条；清空搜索框后回到全库字数统计。\n"
                    + "—SVG 工坊导出前先算这次要写多少、内部存储还剩多少，空间不够直接说需要多少 MB、只剩多少 MB，不再写到一半才报“导出失败”。\n"
                    + "—墨卷的书签可以长按删除单条，也可以一次清空全部；只删书签，不动阅读进度和章节。\n"
                    + "—小工具在结果栏加了“清空输入”，换算法、换单位时不用一个个删输入框。\n"
                    + "—MC 皮肤工坊在画布全空时不允许导出，避免导出全透明空白图。\n"
                    + "—独立桌面的横屏选项现在真的能用了：方向变了会按横屏重新排桌面，导航栏改到左侧，不再出现转了屏却还是竖屏布局。\n"
                    + "—存储管理点 root 状态可以重新检测，插拔或重新授权后不用退出插件。\n"
                    + "—主软件新增链接体检：打开软件后在后台补查过期链接，不影响正常使用。\n"
                    + "—设置里单独加了“链接体检”入口，软件库页面也有一个小标识。\n"
                    + "—点进去看全部链接、失效链接、受限链接和超时；每一条都能跳回对应详情页。\n"
                    + "—失效列表里每一条左边有 15×15 的软件图标，图标中心与链接文字中心对齐。\n"
                    + "—所有插件简介重写：只按现有功能写，不再写“多少项”“多少点”，也不再把版本更新流水账塞进简介。\n"
                    + "—26 个插件的版本号、版本代码和下载地址一次性校正到当前安装包，主软件显示的“最新版”不再落后一版。\n"
                    + "—插件列表里去掉明文网盘密码：现在全部走 CDN 直链，下载不再弹网页、不再要求输入提取码。\n"
                    + "—插件安装前继续校验包名、版本、签名和架构；下载失败保留断点文件，下次点安装可以续传。\n\n"
                    + "EXE 兼容\n"
                    + "—拆成 ARM64 与 x86_64 两个安装包，使用两个不同包名，可以同时装在一台设备上，不再互相覆盖。\n"
                    + "—ARM64 包名是 com.clearblue.execompat，x86_64 包名是 com.clearblue.execompat.x86，桌面名称分别带架构后缀。\n"
                    + "—主软件按设备架构选择对应包；两个包的数据、设置和 Linux 子系统各自独立。\n"
                    + "—ARM64 包保留 Wine、Box64 和 Linux 终端；x86_64 包保留 x86_64 的 Wine 与系统文件。\n"
                    + "—Linux 子系统目前只有 ARM64 版，x86_64 设备打不开 Linux 终端；界面会直接写明，不再假装可用。\n"
                    + "—取消 EXE 兼容里的新春风格。之前那套风格会让兼容工具箱的主题对不上，打开就崩。\n"
                    + "—修好兼容工具箱因为主题不是 AppCompat 而启动崩溃的问题。\n"
                    + "—终端底部加了下载进度条：显示正在下载的资源名和百分比，下完自动消失或切到下一项。\n"
                    + "—常用快捷指令改成可收起；横屏时信息卡和快捷指令全部放在左栏，终端和输入放右栏，不再挡住结果。\n"
                    + "—终端输出改成合并刷新，避免一次把大量文字塞进主线程造成无响应。\n\n"
                    + "要注意\n"
                    + "—EXE 兼容的 targetSdk 升到 34，补上了前台服务类型与通知权限流程，Android 14 上不再靠旧兼容行为运行。\n—EXE 兼容的两个包现在可以共存，但同一台设备只会按当前架构启动对应版本；不要用另一个架构的包去开同一套容器。\n"
                    + "—x86_64 包只解决 Windows EXE 和 Wine 这条线，Linux 终端不在这个包里。\n"
                    + "—链接体检是后台任务，第一次打开可能要多等一会儿；查的是响应状态，不会下载文件，也不会把网址传到作者服务器。\n"
                    + "—链接失效不一定代表软件下架：有的站点会挡自动请求，显示“受限”而不是“失效”，点进详情页仍可手动打开。\n\n"
                    + "结尾\n"
                    + "—源码仍在 GitHub：https://github.com/clearblue147-afk/FurryGameHub\n"
                    + "—有问题请带上版本、页面、操作步骤和日志，只写“有 bug”没办法定位。\n"
                    + "—这次就到这里。\n\n"
                    + "FurryGameHub 兽游聚集感谢你的使用、反馈、投稿与建议";
        }
        return "FurryGameHub " + VERSION + " update announcement\n\n"
                + "Opening\n"
                + "— No vague “fixed several issues” lines this time.\n"
                + "— Only what actually changed, what to watch out for, and what is still limited.\n\n"
                + "What changed\n"
                + "— Four plugins were updated first in this round: Video Audio Extractor (subtitle track export), File Manager (30-day trash auto-purge), Dynamic Island (notification filters), Translator (glossary import/export).\n"
                + "— The main app now checks links in the background after launch without blocking normal use.\n"
                + "— A dedicated Link check entry is in Settings, and a small badge is on the library page.\n"
                + "— Open it to review all links, dead links, restricted links and timeouts; each row opens its original detail page.\n"
                + "— Dead rows show a 15×15 app icon at the left, with the icon center aligned to the center of the URL line.\n"
                + "— Every plugin description was rewritten around its actual features. No “N tools / N points” counters and no version changelog pasted into the intro.\n"
                + "— All 26 plugins were updated one by one, not just version-bumped: Close App protects itself and the launcher, Ad Skip cleans custom domain rules first, InkShelf keeps reading progress when the same folder is imported again, Furry Wall can clear its video cache, and Multi Window can reset its split layout.\n"
                + "— ZiHai now shows how many entries the current search matched, notes when only the first 2000 are listed, and returns to the whole-library count when the query is cleared.\n"
                + "— SVG Studio checks the bytes to write and the free space inside internal storage before exporting, and reports the needed and remaining MB instead of failing halfway.\n"
                + "— Novel Reader bookmarks can be deleted one by one with a long press or cleared all at once; reading progress and chapters are untouched.\n"
                + "— Mini Tools adds “Clear input” in the result bar, so switching units no longer means deleting every field.\n"
                + "— MC Skin Studio refuses to export a completely empty canvas, so no transparent blank PNG is saved.\n"
                + "— Home Deck’s landscape option now actually works: a real orientation change rebuilds the desktop in landscape and moves navigation to the left side.\n"
                + "— Storage Manager’s root status can be re-checked by tapping it, so replugging a drive or granting root again does not require restarting the plugin.\n"
                + "— All 26 plugin versions, version codes and download URLs are now corrected to their current packages, so the main app no longer shows a stale “latest” version.\n"
                + "— Plain-text netdisk passwords are gone. Plugins now use direct CDN links, so downloads no longer open a web page or ask for an extraction code.\n"
                + "— Install still checks package name, version, signature and ABI first. Failed downloads keep a .part file so the next install can resume.\n\n"
                + "EXE Compat\n"
                + "— Split into ARM64 and x86_64 packages with different package names, so both can be installed on the same device without overwriting each other.\n"
                + "— ARM64 uses com.clearblue.execompat; x86_64 uses com.clearblue.execompat.x86. Their launcher names carry the ABI suffix.\n"
                + "— The main app picks the package for the device ABI. Each package keeps its own data, settings and Linux subsystem.\n"
                + "— The ARM64 package keeps Wine, Box64 and the Linux terminal. The x86_64 package keeps x86_64 Wine and system files.\n"
                + "— The Linux subsystem is ARM64-only for now. x86_64 devices cannot open the Linux terminal, and the UI says so instead of offering a dead entry.\n"
                + "— Removed the Spring style from EXE Compat. It broke the toolbox theme and crashed on open.\n"
                + "— Fixed the toolbox crash caused by a non-AppCompat theme.\n"
                + "— Added a download bar at the bottom of the terminal: it shows the resource name and percentage, then disappears or moves to the next item.\n"
                + "— Common shortcuts can now collapse. In landscape, the info card and shortcuts sit in the left column while the terminal and input stay on the right.\n"
                + "— Terminal output is batched, so a large block of text no longer freezes the main thread.\n\n"
                + "Notes\n"
                + "— EXE Compat now targets SDK 34, with foreground service types and notification permission flow, so Android 14 no longer relies on legacy compatibility behavior.\n— The two EXE Compat packages can now coexist, but a device only launches the build for its own ABI. Do not use the other ABI build to open the same container.\n"
                + "— The x86_64 package covers Windows EXE and Wine only; it does not include a usable Linux terminal.\n"
                + "— Link check is a background job and may take a while on first launch. It reads response status only, downloads no files, and sends no URLs to the author server.\n"
                + "— A failed link does not always mean the app is gone: some sites reject automated requests and appear as “Restricted”. You can still open the detail page manually.\n\n"
                + "Closing\n"
                + "— Source code remains at https://github.com/clearblue147-afk/FurryGameHub\n"
                + "— For bugs, include the version, page, steps and logs. “There is a bug” alone cannot be located.\n"
                + "— That is all for this release.\n\n"
                + "FurryGameHub thanks you for using, reporting, contributing and suggesting";
    }

    public static String title(Context c) {
        int lang = LocaleHelper.langIndex(c);
        return lang == 2 ? "What's new in " + VERSION : lang == 1 ? VERSION + " 這次更新了什麼" : VERSION + " 这次更新了什么";
    }

    public static String tag(Context c) {
        return LocaleHelper.langIndex(c) == 2 ? "UPDATE" : "更新";
    }

    public static String ok(Context c) {
        int lang = LocaleHelper.langIndex(c);
        return lang == 2 ? "Got it" : "知道了";
    }
}
