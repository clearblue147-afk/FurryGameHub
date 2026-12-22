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

import android.content.Context;

/** 当前版本的更新公告；旧版本公告已从小包内删除，只保留本版。 */
public final class LegalNotice {
    private static final String VERSION = "1.7.0599";

    private LegalNotice() {}

    public static String tag(Context c) {
        return L10n.tr(c, "更新公告", "更新公告", "Update notice");
    }

    public static String title(Context c) {
        return L10n.tr(c, "1.7 版本更新（新增 888 条·同链接去重）", "1.7 版本更新（新增 888 條·同連結去重）", "1.7 update (888 new entries, link-level dedupe)");
    }

    public static String ok(Context c) {
        return L10n.tr(c, "知道了", "知道了", "Got it");
    }

    public static String text(Context c) {
        int lang = LocaleHelper.langIndex(c);
        if (lang == 1) {
            return "FurryGameHub獸遊聚集 1.7.0599\n"
                    + "\n"
                    + "啟語\n"
                    + "—這一版補進 888 條新條目，重點是同連結去重與同軟體合併，簡介一律用原文\n"
                    + "\n"
                    + "修復\n"
                    + "—修掉同一條目重複入庫的問題：連結按店鋪 ID 歸一比對，App Store 認 id、BOOTH 認商品號、GameBanana 認稿件號、Modrinth 認 slug、SideQuest 認 app 號、GitHub 認倉庫路徑、Roblox 認 place 號、豌豆莢認包名\n"
                    + "—修掉同一軟體多平台並存的問題：同名同作品只留一條，其餘平台連結併入備用連結\n"
                    + "\n"
                    + "優化\n"
                    + "—簡介不做機器翻譯，日文原樣存日文、英文原樣存英文，簡體、繁體、英文三欄統一填原文，避免譯文失真\n"
                    + "—標籤按來源與內容雙重判定：模組類只掛模組與所在平台，VR 只掛 Quest，網頁遊戲只掛 Web，不再一律寫 Windows\n"
                    + "—關鍵詞噪音先過濾再入庫：只命中 OC、設子且正文無獸、原創角色跡象的條目直接丟棄\n"
                    + "\n"
                    + "新增\n"
                    + "—新增 888 條：BOOTH 444、GameBanana 194、Modrinth 84、GitHub 77、Roblox 37、App Store 27、Kongregate 14、SideQuest 9、豌豆莢 1、Game Jolt 1\n"
                    + "—新增來源標籤：GameBanana、Modrinth、SideQuest、Kongregate\n"
                    + "—新增平台標籤：Quest\n"
                    + "—應用庫總量 120862 條，內建圖標 115283 張\n"
                    + "\n"
                    + "結語\n"
                    + "—新入庫的 888 條裡 730 條配到真實圖標，其餘按預設佔位顯示，不自造圖\n"
                    + "—遊戲平台圖片域名被擋，GameBanana 有 158 條只能先佔位，等能抓到再補\n"
                    + "—裝好首次啟動會重建應用庫，等進度走完再操作\n"
                    + "—FurryGameHub獸遊聚集以及各類改版歡迎你使用\n"
                    + "\n";
        }
        if (lang == 0) {
            return "FurryGameHub兽游聚集 1.7.0599\n"
                    + "\n"
                    + "启语\n"
                    + "—这一版补进 888 条新条目，重点是同链接去重与同软件合并，简介一律用原文\n"
                    + "\n"
                    + "修复\n"
                    + "—修掉同一条目重复入库的问题：链接按店铺 ID 归一比对，App Store 认 id、BOOTH 认商品号、GameBanana 认稿件号、Modrinth 认 slug、SideQuest 认 app 号、GitHub 认仓库路径、Roblox 认 place 号、豌豆荚认包名\n"
                    + "—修掉同一软件多平台并存的问题：同名同作品只留一条，其余平台链接并入备用链接\n"
                    + "\n"
                    + "优化\n"
                    + "—简介不做机器翻译，日文原样存日文、英文原样存英文，简体、繁体、英文三栏统一填原文，避免译文失真\n"
                    + "—标签按来源与内容双重判定：模组类只挂模组与所在平台，VR 只挂 Quest，网页游戏只挂 Web，不再一律写 Windows\n"
                    + "—关键词噪音先过滤再入库：只命中 OC、设子且正文无兽、原创角色迹象的条目直接丢弃\n"
                    + "\n"
                    + "新增\n"
                    + "—新增 888 条：BOOTH 444、GameBanana 194、Modrinth 84、GitHub 77、Roblox 37、App Store 27、Kongregate 14、SideQuest 9、豌豆荚 1、Game Jolt 1\n"
                    + "—新增来源标签：GameBanana、Modrinth、SideQuest、Kongregate\n"
                    + "—新增平台标签：Quest\n"
                    + "—应用库总量 120862 条，内置图标 115283 张\n"
                    + "\n"
                    + "结语\n"
                    + "—新入库的 888 条里 730 条配到真实图标，其余按默认占位显示，不自造图\n"
                    + "—游戏平台图片域名被挡，GameBanana 有 158 条只能先占位，等能抓到再补\n"
                    + "—装好首次启动会重建应用库，等进度走完再操作\n"
                    + "—FurryGameHub兽游聚集以及各类改版欢迎你使用\n"
                    + "\n";
        }
        return "FurryGameHub 1.7.0599\n"
                    + "\n"
                    + "Opening\n"
                    + "— This build adds 888 new entries, centred on link-level dedupe and merging the same title across stores, with descriptions kept in their original language\n"
                    + "\n"
                    + "Fixed\n"
                    + "— The same item no longer enters the library twice: links are normalised by store ID, App Store by id, BOOTH by item number, GameBanana by submission number, Modrinth by slug, SideQuest by app id, GitHub by repository path, Roblox by place id, Wandoujia by package name\n"
                    + "— The same title no longer sits in several platform copies; one entry is kept and the other store links become backups\n"
                    + "\n"
                    + "Improved\n"
                    + "— Descriptions are not machine-translated: Japanese stays Japanese, English stays English, and the simplified, traditional and English fields all carry the original text so nothing drifts\n"
                    + "— Tags follow both source and content: mods carry only the mod mark plus their platform, VR carries Quest only, browser games carry Web only, instead of everything being marked Windows\n"
                    + "— Keyword noise is filtered before insertion: entries that match OC or shezi alone with no furry or original-character trace in the body are dropped\n"
                    + "\n"
                    + "Added\n"
                    + "— 888 new entries: BOOTH 444, GameBanana 194, Modrinth 84, GitHub 77, Roblox 37, App Store 27, Kongregate 14, SideQuest 9, Wandoujia 1, Game Jolt 1\n"
                    + "— New source tags: GameBanana, Modrinth, SideQuest, Kongregate\n"
                    + "— New platform tag: Quest\n"
                    + "— Library total 120,862 entries, 115,283 built-in icons\n"
                    + "\n"
                    + "Closing\n"
                    + "— 730 of the 888 entries got a real icon; the rest show the default placeholder rather than an invented image\n"
                    + "— The image host of one game platform is blocked, so 158 GameBanana entries stay on the placeholder until it can be reached\n"
                    + "— The first launch after updating rebuilds the library; wait for the progress to finish\n"
                    + "— FurryGameHub and all its remixed editions welcome you\n"
                    + "\n";
    }
}
