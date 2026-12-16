package com.clearblue.furrygamehub;

import android.content.Context;

/** 当前版本的更新公告；旧版本公告已从小包内删除，只保留本版。 */
public final class LegalNotice {
    private static final String VERSION = "1.7.0558";

    private LegalNotice() {}

    public static String tag(Context c) {
        return L10n.tr(c, "更新公告", "更新公告", "Update notice");
    }

    public static String title(Context c) {
        return L10n.tr(c, "1.7.0558 · 1.7 版本线", "1.7.0558 · 1.7 版本線", "1.7.0558 · 1.7 release line");
    }

    public static String ok(Context c) {
        return L10n.tr(c, "知道了", "知道了", "Got it");
    }

    public static String text(Context c) {
        int lang = LocaleHelper.langIndex(c);
        if (lang == 1) {
            return "啟語\n"
                    + "—主軟體進入 1.7 版本線，這一版沿用 1.6 收尾的全部修復與採集邏輯。\n"
                    + "—這次修的是連結體檢的計數、卡頓、後台被中斷，以及主軟體啟動時解析大庫的卡頓。\n"
                    + "—下面只列實際改動和仍然存在的邊界，不寫空話。\n\n"
                    + "修復\n"
                    + "—液態玻璃面板的豎向拉絲：快照位圖不再按 density 二次縮放，按螢幕像素 1:1 採樣。\n"
                    + "—二級頁面採集沒打開：詳情、下載、連結體檢、維護、開源統一走 resumePage，進入時打開採集、退出時關閉，不再復用主頁舊快照。\n"
                    + "—到頂/到底繼續拖時不採集：回彈位移現在計入頁面簽名，BounceScrollView 和下拉刷新在拖動、鬆手回彈時都會補拍。\n"
                    + "—「正在檢測」和「已檢測」對不上：進度計數改成原子累加，頁頭和進度條使用同一個分母，不會再出現已檢測超過總數。\n"
                    + "—檢測中列表反覆重建導致閃爍：目前 30 行的網址和狀態沒變化時不再重建，翻頁、篩選、轉屏才刷新。\n"
                    + "—每 5 條寫一次 SQLite 造成九千多次提交：改成每 200 條一批，並開啟 WAL，寫入不再阻塞頁面讀取。\n"
                    + "—侧欄搜尋只搜 84 條已審庫：改成覆蓋 84 條加 18,478 條未審，共 18,562 條。\n"
                    + "—Android 13 以上收不到下載/檢測通知：進入下載頁和連結體檢頁時申請一次通知權限，拒絕後不再反覆彈。\n"
                    + "—素材庫解析失敗被靜默忽略：software、unreviewed、aisites、furry、about 任一檔案壞掉都會寫入日誌，不再假裝正常。\n\n"
                    + "優化\n"
                    + "—液態玻璃頁面快照改為自適應節流：滾動約 90ms 一次，3D 晃動 120ms，靜止 800ms，手指停下會補拍尾幀。\n"
                    + "—啟動時在背景預讀 18,478 條未審庫，第一次打開應用頁不必在主執行緒等整包解析。\n"
                    + "—連結體檢加入「全部 / 未檢測 / 失效異常 / 當前分類」四種範圍；只測新增或異常時，不會刪掉其他連結的既有結果。\n"
                    + "—檢測改為前景服務，切後台或鎖屏後不容易被系統直接殺掉，通知欄顯示目前進度。\n"
                    + "—暫停後通知欄保留「繼續」按鈕，回來點一下接著跑，不必重新開始。\n\n"
                    + "新增\n"
                    + "—應用列表卡片新增健康圓點：綠正常、橙異常、紅失效；沒有結果時不顯示。\n"
                    + "—連結體檢新增「按網域」聚合，按失效數排序，同一站點集中修。\n"
                    + "—歷史彈層增加「對比最近兩輪」，列出新增失效、已恢復、新增異常，最多各列 60 條。\n"
                    + "—「新增異常」只收超時、被擋、驗證碼、限流、DNS/TLS/連線失敗等，不混進「已失效」。\n\n"
                    + "結語\n"
                    + "—原始碼仍在 GitHub：https://github.com/clearblue147-afk/FurryGameHub\n"
                    + "—有問題請帶上版本、頁面、操作步驟和日誌，只寫「有 bug」沒辦法定位。\n\n"
                    + "FurryGameHub感謝您的使用";
        }
        if (lang == 0) {
            return "启语\n"
                    + "—主软件进入 1.7 版本线，这一版沿用 1.6 收尾的全部修复与采集逻辑。\n"
                    + "—这次修的是链接体检的计数、卡顿、后台中断，以及主软件启动时解析大库的卡顿。\n"
                    + "—下面只列实际改动和仍然存在的边界，不写空话。\n\n"
                    + "修复\n"
                    + "—液态玻璃面板的竖向拉丝：快照位图不再按 density 二次缩放，按屏幕像素 1:1 采样。\n"
                    + "—二级页面采集没打开：详情、下载、链接体检、维护、开源统一走 resumePage，进入时打开采集、退出时关闭，不再复用主页旧快照。\n"
                    + "—到顶/到底继续拖时不采集：回弹位移现在计入页面签名，BounceScrollView 和下拉刷新在拖动、松手回弹时都会补拍。\n"
                    + "—「正在检测」和「已检测」对不上：进度计数改成原子累加，页头和进度条使用同一个分母，不会再出现已检测超过总数。\n"
                    + "—检测中列表反复重建导致闪烁：当前 30 行的网址和状态没变化时不再重建，翻页、筛选、转屏才刷新。\n"
                    + "—每 5 条写一次 SQLite 造成九千多次提交：改成每 200 条一批，并开启 WAL，写入不再阻塞页面读取。\n"
                    + "—侧栏搜索只搜 84 条已审库：改成覆盖 84 条加 18,478 条未审，共 18,562 条。\n"
                    + "—Android 13 以上收不到下载/检测通知：进入下载页和链接体检页时申请一次通知权限，拒绝后不再反复弹。\n"
                    + "—素材库解析失败被静默忽略：software、unreviewed、aisites、furry、about 任一文件坏掉都会写入日志，不再假装正常。\n\n"
                    + "优化\n"
                    + "—液态玻璃页面快照改为自适应节流：滚动约 90ms 一次，3D 晃动 120ms，静止 800ms，手指停下会补拍尾帧。\n"
                    + "—启动时在后台预读 18,478 条未审库，第一次打开应用页不必在主线程等整包解析。\n"
                    + "—链接体检加入「全部 / 未检测 / 失效异常 / 当前分类」四种范围；只测新增或异常时，不会删掉其他链接的既有结果。\n"
                    + "—检测改为前台服务，切后台或锁屏后不容易被系统直接杀掉，通知栏显示当前进度。\n"
                    + "—暂停后通知栏保留「继续」按钮，回来点一下接着跑，不必重新开始。\n\n"
                    + "新增\n"
                    + "—应用列表卡片新增健康圆点：绿正常、橙异常、红失效；没有结果时不显示。\n"
                    + "—链接体检新增「按域名」聚合，按失效数排序，同一站点集中修。\n"
                    + "—历史弹层增加「对比最近两轮」，列出新增失效、已恢复、新增异常，最多各列 60 条。\n"
                    + "—「新增异常」只收超时、被挡、验证码、限流、DNS/TLS/连接失败等，不混进「已失效」。\n\n"
                    + "结语\n"
                    + "—源码仍在 GitHub：https://github.com/clearblue147-afk/FurryGameHub\n"
                    + "—有问题请带上版本、页面、操作步骤和日志，只写「有 bug」没办法定位。\n\n"
                    + "FurryGameHub感谢您的使用";
        }
        return "Opening\n"
                + "— Main app enters the 1.7 line; this build keeps all the fixes and capture behavior from the 1.6 closeout.\n"
                + "— This build fixes Link Check counting, list flicker, background interruption, and the startup cost of parsing the large library.\n"
                + "— Only real changes and remaining limits are listed below.\n\n"
                + "Fixes\n"
                + "— Vertical streaking in glass panels: snapshots are no longer rescaled by bitmap density and are sampled 1:1 in screen pixels.\n"
                + "— Secondary pages never started page capture: Detail, Downloads, Link Check, Maintenance and Open Source now share resumePage, opening capture on resume and closing it on pause instead of reusing the main page's stale snapshot.\n"
                + "— Overscroll at the top or bottom did not capture: bounce translation is now part of the page signature, and BounceScrollView plus pull-to-refresh capture while dragging and when the bounce settles.\n"
                + "— Checked and total counts no longer disagree: progress is now an atomic counter and the header and bar share the same denominator.\n"
                + "— The list no longer rebuilds on every tick: it only refreshes when the current 30 rows actually change, or when paging, filtering or rotation happens.\n"
                + "— SQLite writes now go in batches of 200 with WAL enabled, instead of one transaction every five rows.\n"
                + "— Side search now covers all 18,562 entries (84 reviewed plus 18,478 unreviewed), not only the reviewed list.\n"
                + "— Android 13+ now asks once for notification permission on the download and Link Check pages, so download and scan notices can appear.\n"
                + "— Asset parse failures are no longer silent: software, unreviewed, aisites, furry and about errors are written to the log.\n\n"
                + "Improvements\n"
                + "— Glass page snapshots are now adaptively throttled: about 90ms while scrolling, 120ms during 3D motion, 800ms when idle, with a trailing capture after the finger stops.\n"
                + "— The 18,478-entry unreviewed library is preloaded in the background so opening Apps does not block on the full parse.\n"
                + "— Link Check now offers four scopes: All, Unchecked, Issues, and Current filter. A partial scan no longer deletes results for links it did not test.\n"
                + "— Scans run in a foreground service, so backgrounding or locking the screen is less likely to kill them; the notification shows live progress.\n"
                + "— Pause leaves a Resume action in the notification, so you can continue later without starting over.\n\n"
                + "New\n"
                + "— App cards now show a health dot: green OK, amber issue, red dead; hidden when unchecked.\n"
                + "— Link Check can group results by domain and sort by dead count, so one host can be fixed at a time.\n"
                + "— History can compare the latest two rounds and lists new dead, recovered and new issues, up to 60 each.\n"
                + "— New issues only include timeout, blocked, captcha, rate limit, DNS/TLS/connect failures; they are not counted as dead.\n\n"
                + "Closing\n"
                + "— Source is still on GitHub: https://github.com/clearblue147-afk/FurryGameHub\n"
                + "— When reporting a problem, include the version, page, steps and log. “There is a bug” alone cannot be located.\n\n"
                + "FurryGameHub thanks you for using";
    }

}
