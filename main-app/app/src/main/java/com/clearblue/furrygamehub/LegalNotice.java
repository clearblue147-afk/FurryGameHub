package com.clearblue.furrygamehub;

import android.content.Context;

/** 当前版本的更新公告；旧版本公告已从小包内删除，只保留本版。 */
public final class LegalNotice {
    private static final String VERSION = "1.7.0559";

    private LegalNotice() {}

    public static String tag(Context c) {
        return L10n.tr(c, "更新公告", "更新公告", "Update notice");
    }

    public static String title(Context c) {
        return L10n.tr(c, "1.7 版本来袭", "1.7 版本來襲", "1.7 is here");
    }

    public static String ok(Context c) {
        return L10n.tr(c, "知道了", "知道了", "Got it");
    }

    public static String text(Context c) {
        int lang = LocaleHelper.langIndex(c);
        if (lang == 1) {
            return "FurryGameHub獸遊聚集1.7版本來襲\n\n"
                    + "新增特定主題\n"
                    + "—新增全新2027新年風格，主軟體內有9種動畫效果\n"
                    + "—插件除了exe相容和最新插件外，都進行了新春風格製作\n\n"
                    + "優化與修復\n"
                    + "—全部插件都進行了一定量的優化\n"
                    + "—主軟體修復更新後機率崩潰\n\n"
                    + "修改與強化\n"
                    + "—exe插件已修改為兩個包，按需下載，Linux已升級為滿血(需要自行下載資源)在指令欄內輸入 #EXE-Linux_FGH_? 即可查看全部指令\n"
                    + "—修改了主軟體內連結顯示\"正常—純白(或預設顏色) / 疑似失效—深綠 / 已失效—紅 / 受限/需登入—橄欖綠 / 反爬驗證—紫 / 請求過多—橙 / 逾時—藍 / 網域解析失敗—藍紫 / 憑證/協定錯誤—紫紅 / 連線失敗—灰藍 / 伺服器異常—灰藍 / 位址錯誤—暗紅 / 未檢測/待複查—次要文字灰\"，並且增加檢測頁面，可以手動選擇三種檢測方式，其中一種進行全部連結檢測(檢測完成後，看似異常很多，實際上，大部分都是連線逾時，或者是攔截等實際真正失效的，看，真正顯示失效的那個頁不要因為爆出來2萬、3萬多個連結就來找我)\n\n"
                    + "新增\n"
                    + "—新增一個插件\"儲存管理\"，功能自行探索我懶得說了(切記不要亂搞，這玩意兒真能把一些外部儲存給搞壞)\n\n"
                    + "結束語\n"
                    + "—也是原上上個版本公告裡面說的那個大餅了，後面版本會對這個新風格繼續進行優化，目前可能還有一點問題\n"
                    + "—新風格並不是限時的，而是永久的不用擔心過完年後新風格就消失了這種情況\n"
                    + "—還有感謝各位用自己的時間做出本軟體的其他版本(目前已知還有兩個版本，他們還沒有弄完，所以這個更新還沒有加下載，一個是獸聊FGH，還有一個版本還沒有簡稱)\n"
                    + "—也感謝大家對本軟體的支持，還有求求各位能不能說一說這個軟體的bug我光在自己慢慢慢慢找你們要是說出來我就直接就能快速找到並修復\n"
                    + "—嗯……好的，在這裡感謝大家使用與陪伴再見\n\n"
                    + "FurryGameHub獸遊聚集以及各類改版歡迎你來使用";
        }
        if (lang == 0) {
            return "FurryGameHub兽游聚集1.7版本来袭\n\n"
                    + "新增特定主题\n"
                    + "—新增全新2027新年风格，主软件内有9种动画效果\n"
                    + "—插件除了exe兼容和最新插件外，都进行了新春风格制作\n\n"
                    + "优化与修复\n"
                    + "—全部插件都进行了一定量的优化\n"
                    + "—主软件修复更新后概率崩溃\n\n"
                    + "修改与强化\n"
                    + "—exe插件已修改为两个包，按需下载，Linux已升级为满血(需要自行下载资源)在指令栏内输入 #EXE-Linux_FGH_? 即可查看全部指令\n"
                    + "—修改了主软件内链接显示\"正常—纯白(或默认颜色) / 疑似失效—深绿 / 已失效—红 / 受限/需登录—橄榄绿 / 反爬验证—紫 / 请求过多—橙 / 超时—蓝 / 域名解析失败—蓝紫 / 证书/协议错误—紫红 / 连接失败—灰蓝 / 服务端异常—灰蓝 / 地址错误—暗红 / 未检测/待复查—次要文字灰\"，并且增加检测页面，可以手动选择三种检测方式，其中一种进行全部链接检测(检测完成后，看似异常很多，实际上，大部分都是连接超时，或者是拦截等实际真正失效的，看，真正显示失效的那个页不要因为爆出来2万,3万多个链接就来找我)\n\n"
                    + "新增\n"
                    + "—新增一个插件\"存储管理\"，功能自行探索我懒得说了(切记不要乱搞，这玩意儿真能把一些外部储存给搞坏)\n\n"
                    + "结束语\n"
                    + "—也是原上上个版本公告里面说的那个大饼了，后面版本会对这个新风格继续进行优化，目前可能还有一点问题\n"
                    + "—新风格并不是限时的，而是永久的不用担心过完年后新风格就消失了这种情况\n"
                    + "—还有感谢各位用自己的时间做出本软件的其他版本(目前已知还有两个版本，他们还没有弄完，所以这个更新还没有加下载，一个是兽聊FGH，还有一个版本还没有简称)\n"
                    + "—也感谢大家对本软件的支持，还有求求各位能不能说一说这个软件的bug我光在自己慢慢慢慢找你们要是说出来我就直接就能快速找到并修复\n"
                    + "—嗯……好的，在这里感谢大家使用与陪伴再见\n\n"
                    + "FurryGameHub兽游聚集以及各类改版欢迎你来使用";
        }
        return "FurryGameHub 1.7 is here\n\n"
                + "New themes\n"
                + "— A brand-new 2027 New Year style with 9 animation effects in the main app\n"
                + "— All plugins except ExeCompat and the newest plugin have been given a New Year style\n\n"
                + "Optimizations and fixes\n"
                + "— All plugins received a set of optimizations\n"
                + "— Fixed a chance of crashing after the main app update\n\n"
                + "Changes and enhancements\n"
                + "— ExeCompat is now split into two packages, download only what you need. Linux is now full-featured (resources must be downloaded separately). Enter #EXE-Linux_FGH_? in the command bar to see all commands\n"
                + "— Updated link status colors: \"OK—white (or default color) / Suspected dead—dark green / Dead—red / Restricted/login—olive green / Bot check—purple / Rate limited—orange / Timeout—blue / DNS failed—blue-violet / Certificate/protocol error—mauve / Connection failed—slate blue / Server error—slate blue / Bad URL—dark red / Not checked—secondary text gray\". Added a check page with three manually selectable modes, one of which checks every link. After a full check it may look like there are many issues, but most are timeouts or blocks; only the links shown as actually dead are the real ones. Look at the page that shows real dead links, and don't come to me just because 20,000 or 30,000 links were reported\n\n"
                + "New\n"
                + "— Added a \"Storage Manager\" plugin. Explore its features yourself, I'm too lazy to explain (seriously, don't mess around; this thing can really break some external storage)\n\n"
                + "Closing\n"
                + "— This is the big promise I mentioned two announcements ago. Later versions will keep improving this new style; there may still be a few issues for now\n"
                + "— The new style is not limited-time. It is permanent, so don't worry that it will disappear after the New Year\n"
                + "— Thanks to everyone who spent their own time making other versions of this app (I know of two more versions, both unfinished, so this update does not add downloads for them yet: one is 兽聊 FGH, and the other has no short name yet)\n"
                + "— Thanks for supporting this app. Also, please report bugs. I'm slowly finding them myself; if you speak up, I can find and fix them much faster\n"
                + "— Well... thank you all for using and staying with me. See you\n\n"
                + "FurryGameHub and all its remixed versions welcome you";
    }
}
