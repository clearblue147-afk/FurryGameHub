package com.clearblue.furrywall;

import android.content.Context;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** 运行时的简体/繁体/英文替换；插件 UI 文字大多经 MintUi.tv，集中在这里。 */
public final class L {
    private static final String[][] D = {
            {"CLEARWILD · 公开图源", "CLEARWILD · 公開圖源", "CLEARWILD · PUBLIC SOURCES"},
            {"澄野壁纸库", "澄野壁紙庫", "Clearwild Wallpaper Library"},
            {"动漫角色 · 公开源 · 无作者服务器", "動漫角色 · 公開源 · 無作者伺服器", "Anime characters · public sources · no author server"},
            {"Safebooru 高清动漫 · Kitsu 角色 · 实时公开源", "Safebooru 高清動漫 · Kitsu 角色 · 即時公開源", "Safebooru HD anime · Kitsu characters · live public sources"},
            {"张", "張", "items"}, {"薄荷插件", "薄荷外掛", "Mint plugin"},
            {"动漫角色图鉴", "動漫角色圖鑑", "Anime Atlas"},
            {"Safebooru 高清动漫 · Kitsu 角色 · 公开源", "Safebooru 高清動漫 · Kitsu 角色 · 公開源", "Safebooru HD anime · Kitsu characters · public"},
            {"动态壁纸专区", "動態壁紙專區", "Live Wallpaper Zone"},
            {"真实循环短片 · 与静态完全分开", "真實循環短片 · 與靜態完全分開", "Real looping clips · fully separate"},
            {"循环动态壁纸", "循環動態壁紙", "Looping live wallpaper"},
            {"Mixkit 循环短片 · 无动漫片段 · 每页 10 张", "Mixkit 循環短片 · 無動漫片段 · 每頁 10 張", "Mixkit loops · no anime clips · 10 per page"},
            {"Safebooru / Kitsu / 公开源 · 每页 10 张", "Safebooru / Kitsu / 公開源 · 每頁 10 張", "Safebooru / Kitsu / public · 10 per page"},
            {"全部循环", "全部循環", "All loops"}, {"循环短片", "循環短片", "Loop clips"},
            {"选择启用的公开源", "選擇啟用的公開源", "Choose public sources"},
            {"静态壁纸", "靜態壁紙", "Static Wallpapers"}, {"动态壁纸", "動態壁紙", "Live Wallpapers"},
            {"静态", "靜態", "Static"}, {"动态", "動態", "Live"},
            {"动漫角色", "動漫角色", "Anime"}, {"兽人 / 动物", "獸人 / 動物", "Anthro / pets"},
            {"风景", "風景", "Scenery"}, {"宇宙", "宇宙", "Space"}, {"游戏", "遊戲", "Games"},
            {"纹理", "紋理", "Texture"}, {"城市", "城市", "City"},
            {"全部动态", "全部動態", "All live"}, {"动漫 GIF", "動漫 GIF", "Anime GIF"},
            {"动画短片", "動畫短片", "Animation clips"}, {"视频", "影片", "Video"}, {"全部动态", "全部動態", "All live"},
            {"3D 深度效果", "3D 深度效果", "3D depth"},
            {"手动开启；旋转幅度固定限制在 5° 内", "手動開啟；旋轉幅度固定限制在 5° 內", "Turn on manually; rotation is capped at 5°"},
            {"3D 反馈强度", "3D 回饋強度", "3D feedback strength"},
            {"3D 未开启", "3D 未開啟", "3D is off"},
            {"3D 已开启（≤5°）", "3D 已開啟（≤5°）", "3D on (≤5°)"},
            {"3D 已关闭", "3D 已關閉", "3D off"},
            {"3D 开", "3D 開", "3D on"}, {"3D 关", "3D 關", "3D off"},
            {"正在加载 · ", "正在載入 · ", "Loading · "},
            {"这个动态分类暂时没有内容，换「全部循环」或加图源试试",
                    "這個動態分類暫時沒有內容，換「全部動態」或加圖源試試",
                    "No live items here; try All loops or add a source"},
            {"这个静态分类暂时没有内容，换「动漫角色」或加图源试试",
                    "這個靜態分類暫時沒有內容，換「動漫角色」或加圖源試試",
                    "No static items here; try Anime or add a source"},
            {"澄野壁纸", "澄野壁紙", "Clearwild Wallpaper"},
            {"视频无法播放，已显示预览图\n换一个视频或检查网络", "影片無法播放，已顯示預覽圖\n換一個影片或檢查網路", "Video failed; showing preview\nTry another video or check the network"},
            {"播放画质", "播放畫質", "Playback quality"}, {"保存画质", "儲存畫質", "Save quality"},
            {"保存分辨率（原始 + 源真实拥有的更低档位）", "儲存解析度（原始 + 源真實擁有的更低檔位）", "Save resolution (original + real lower tiers)"},
            {"ClearBlue · 纯公益，无付费、无服务器", "ClearBlue · 純公益，無付費、無伺服器", "ClearBlue · non-profit, no payment, no server"},
            {"公开源 · 无作者服务器", "公開源 · 無作者伺服器", "Public sources · no author server"},
            {"公开源 · 无作者服务器 · 数据只在本机", "公開源 · 無作者伺服器 · 資料只在本機", "Public sources · no author server · local only"},
            {"发现", "發現", "Discover"}, {"收藏", "收藏", "Favorites"}, {"合集", "合集", "Collections"},
            {"设置", "設定", "Settings"}, {"图源", "圖源", "Sources"}, {"全部", "全部", "All"},
            {"竖屏", "直式", "Portrait"}, {"横屏", "橫式", "Landscape"}, {"动态", "動態", "Live"},
            {"毛孩子", "毛小孩", "Pets"}, {"动漫", "動漫", "Anime"}, {"艺术", "藝術", "Art"},
            {"太空", "太空", "Space"}, {"自然", "自然", "Nature"}, {"纹理", "紋理", "Texture"},
            {"搜索标题、作者或标签", "搜尋標題、作者或標籤", "Search title, author or tag"},
            {"准备加载公开图源…", "準備載入公開圖源…", "Preparing public sources…"},
            {"正在连接公开图源…", "正在連線公開圖源…", "Connecting to public sources…"},
            {"加载中…", "載入中…", "Loading…"},
            {"上一页", "上一頁", "Previous"}, {"下一页", "下一頁", "Next"}, {"页码", "頁碼", "Page"},
            {"跳转", "跳轉", "Go"}, {"第 1 页", "第 1 頁", "Page 1"},
            {"输入页码", "輸入頁碼", "Enter page"}, {"页码格式不对", "頁碼格式不對", "Invalid page number"},
            {"正在加载 · ", "正在載入 · ", "Loading · "},
            {"已选 ", "已選 ", "Selected "}, {" 源 · ", " 源 · ", " sources · "},
            {" 张 · ", " 張 · ", " items · "}, {"跳过", "跳過", "skipped"}, {"部分超时", "部分逾時", "some timed out"},
            {"没有可用的图源：请在图源侧边栏启用至少一个，或为需要 Key 的源填入 Key",
                    "沒有可用的圖源：請在圖源側邊欄啟用至少一個，或為需要 Key 的源填入 Key",
                    "No usable source: enable one in the source panel, or add a key for keyed sources"},
            {"这一页没有返回内容，检查网络或换一个分类；公开源不会伪造图片",
                    "這一頁沒有回傳內容，檢查網路或換一個分類；公開源不會偽造圖片",
                    "Nothing on this page. Check network or switch category; public sources never fabricate images"},
            {"已收藏", "已收藏", "Saved to favorites"}, {"取消收藏", "取消收藏", "Remove from favorites"},
            {"我的收藏", "我的收藏", "My favorites"},
            {"还没有收藏。\n在任意壁纸卡右上角点 ♡，或打开壁纸后收藏。",
                    "還沒有收藏。\n在任意壁紙卡右上角點 ♡，或開啟壁紙後收藏。",
                    "No favorites yet.\nTap ♡ on a card, or open a wallpaper and favorite it."},
            {"收藏只保存在本机；换设备不会同步。", "收藏只保存在本機；換裝置不會同步。", "Favorites stay on this device only."},
            {"合集与季", "合集與季", "Collections & seasons"},
            {"内置合集按季索引公开源；也可以把自己收藏/上传的壁纸放进自建合集。",
                    "內建合集按季索引公開源；也可以把自己收藏/上傳的壁紙放進自建合集。",
                    "Built-in seasons index public sources; you can also add favorites/uploads to your own collection."},
            {"＋ 新建", "＋ 新建", "＋ New"}, {"新建合集", "新建合集", "New collection"},
            {"名称", "名稱", "Name"}, {"季", "季", "Season"}, {"说明", "說明", "Note"}, {"创建", "建立", "Create"},
            {"先写合集名称", "先寫合集名稱", "Enter a collection name"},
            {"合集已创建", "合集已建立", "Collection created"},
            {"内置 · 自动索引", "內建 · 自動索引", "Built-in · auto index"},
            {"张自选", "張自選", " selected"},
            {"外观与入口", "外觀與入口", "Appearance & entry"},
            {"在桌面显示图标", "在桌面顯示圖示", "Show desktop icon"},
            {"关闭后仍可从主软件进入；部分桌面刷新后才变化",
                    "關閉後仍可從主軟體進入；部分桌面重新整理後才變化",
                    "Still reachable from the main app; some launchers need a refresh"},
            {"语言", "語言", "Language"}, {"跟随系统", "跟隨系統", "System"},
            {"简体中文", "簡體中文", "简体中文"}, {"繁體中文", "繁體中文", "繁體中文"}, {"English", "English", "English"},
            {"摇晃 / 3D 反馈", "搖晃 / 3D 回饋", "Shake / 3D feedback"},
            {"关闭", "關閉", "Off"}, {"轻微", "輕微", "Light"}, {"标准", "標準", "Standard"}, {"明显", "明顯", "Strong"},
            {"标准（推荐）", "標準（推薦）", "Standard (recommended)"},
            {"画质与播放", "畫質與播放", "Quality & playback"},
            {"播放分辨率上限", "播放解析度上限", "Playback resolution cap"},
            {"播放帧率上限", "播放幀率上限", "Playback frame rate cap"},
            {"保存分辨率上限", "儲存解析度上限", "Save resolution cap"},
            {"保存帧率上限", "儲存幀率上限", "Save frame rate cap"},
            {"自动 / 原始", "自動 / 原始", "Auto / original"}, {"原始", "原始", "Original"},
            {"只显示源真实拥有的档位；保存只能降档，不能升档。",
                    "只顯示源真實擁有的檔位；儲存只能降檔，不能升檔。",
                    "Only real source tiers are shown; saving can downscale, never upscale."},
            {"公开图源", "公開圖源", "Public sources"}, {"图源侧边栏", "圖源側邊欄", "Source panel"},
            {"已启用", "已啟用", "Enabled"}, {"个已启用", "個已啟用", " enabled"}, {"我的上传", "我的上傳", "My uploads"},
            {"个本地文件", "個本機檔案", " local files"},
            {"权限与存储", "權限與儲存", "Permissions & storage"},
            {"权限说明", "權限說明", "Permissions"},
            {"联网 / 设置壁纸 / 前台服务 / 通知 / 存储", "聯網 / 設定壁紙 / 前景服務 / 通知 / 儲存", "Network / wallpaper / foreground / notifications / storage"},
            {"清除封面缓存", "清除封面快取", "Clear cover cache"}, {"只清缩略图，不删收藏和上传", "只清縮圖，不刪收藏和上傳", "Thumbnails only; favorites and uploads stay"},
            {"封面缓存已清除", "封面快取已清除", "Cover cache cleared"},
            {"关于", "關於", "About"}, {"版本", "版本", "Version"}, {"作者与许可", "作者與授權", "Author & license"},
            {"公开源图片版权归原作者；本插件只做索引与播放，不转售、不二次分发。",
                    "公開源圖片版權歸原作者；本插件只做索引與播放，不轉售、不二次分發。",
                    "Public images belong to their authors; this plugin only indexes/plays, never resells or redistributes."},
            {"系统设置", "系統設定", "System settings"}, {"动态壁纸选择器", "動態壁紙選擇器", "Live wallpaper chooser"},
            {"应用壁纸", "套用壁紙", "Apply wallpaper"},
            {"更新当前方向，保留另一方向", "更新目前方向，保留另一方向", "Update current orientation, keep the other"},
            {"横竖双壁纸只换当前方向这一张", "橫直雙壁紙只換目前方向這張", "Dual wallpaper: replace only the current orientation"},
            {"只设这一个（清除另一方向）", "只設這一個（清除另一方向）", "Only this one (clear the other)"},
            {"单壁纸模式", "單壁紙模式", "Single wallpaper mode"},
            {"竖屏 + 横屏同一张", "直式 + 橫式同一張", "Portrait + landscape, same image"},
            {"旋转时交叉淡入", "旋轉時交叉淡入", "Cross-fade on rotation"},
            {"设为静态壁纸", "設為靜態壁紙", "Set as static wallpaper"},
            {"直接写系统壁纸，不需要动态服务", "直接寫系統壁紙，不需要動態服務", "Writes system wallpaper directly"},
            {"动态壁纸会打开系统选择器，必须由你确认；双壁纸由同一个服务按方向切换。",
                    "動態壁紙會開啟系統選擇器，必須由你確認；雙壁紙由同一個服務按方向切換。",
                    "Live wallpaper opens the system picker; dual mode switches by orientation in one service."},
            {"正在写入静态壁纸…", "正在寫入靜態壁紙…", "Writing static wallpaper…"},
            {"已设为静态壁纸", "已設為靜態壁紙", "Static wallpaper set"},
            {"设置失败：系统不允许或图片加载失败", "設定失敗：系統不允許或圖片載入失敗", "Failed: system refused or image failed to load"},
            {"壁纸", "壁紙", "Wallpaper"}, {"图片加载失败\n检查网络或换一个源", "圖片載入失敗\n檢查網路或換一個源", "Image failed\nCheck network or switch source"},
            {"视频无法播放\n可能源不支持直链，换一个视频源", "影片無法播放\n可能源不支援直鏈，換一個影片源", "Video failed\nSource may not support direct link"},
            {"没有视频地址", "沒有影片位址", "No video URL"},
            {"播放 ", "播放 ", "Play "}, {"保存按源档位", "儲存按源檔位", "save uses source tiers"},
            {"原帧率", "原幀率", "source fps"}, {"播放分辨率", "播放解析度", "Playback resolution"},
            {"播放帧率", "播放幀率", "Playback frame rate"},
            {"没有的档位不显示；视频播放分辨率是渲染上限，帧率由解码器决定。",
                    "沒有的檔位不顯示；影片播放解析度是渲染上限，幀率由解碼器決定。",
                    "Missing tiers are hidden; for video, resolution is a render cap and fps is decoder-led."},
            {"保存 GIF", "儲存 GIF", "Save GIF"},
            {"GIF 原样保存，不重新编码；不提供伪 2K/4K。", "GIF 原樣儲存，不重新編碼；不提供偽 2K/4K。", "GIF is saved as-is; no fake 2K/4K."},
            {"保存分辨率（只列源真实拥有的更低档位）", "儲存解析度（只列源真實擁有的更低檔位）", "Save resolution (only real lower tiers)"},
            {"保存帧率", "儲存幀率", "Save frame rate"}, {"开始保存", "開始儲存", "Start saving"},
            {"已保存到相册", "已儲存到相簿", "Saved to gallery"}, {"保存失败", "儲存失敗", "Save failed"},
            {"保存失败：无法写出文件", "儲存失敗：無法寫出檔案", "Save failed: cannot write file"},
            {"这个视频没有更低的可用档位，已隐藏保存", "這個影片沒有更低的可用檔位，已隱藏儲存", "No lower tier; save hidden"},
            {"这个源没有更低的可用档位，已隐藏保存", "這個源沒有更低的可用檔位，已隱藏儲存", "No lower tier; save hidden"},
            {"当前：", "目前：", "Current: "}, {"加入合集", "加入合集", "Add to collection"},
            {"更多", "更多", "More"}, {"保存到相册", "儲存到相簿", "Save to gallery"},
            {"查看原图 / 来源页", "查看原圖 / 來源頁", "View original / source page"},
            {"来源与许可", "來源與授權", "Source & license"},
            {"这个本地文件没有来源页", "這個本機檔案沒有來源頁", "This local file has no source page"},
            {"没有浏览器", "沒有瀏覽器", "No browser"},
            {"打开预览页后可应用", "開啟預覽頁後可套用", "Open preview to apply"},
            {"已加入 ", "已加入 ", "Added to "}, {"删除本地文件？", "刪除本機檔案？", "Delete local file?"},
            {"删除", "刪除", "Delete"}, {"取消", "取消", "Cancel"},
            {"还没有上传。\n点右上角“＋ 导入”选择图片、GIF 或视频。",
                    "還沒有上傳。\n點右上角「＋ 匯入」選擇圖片、GIF 或影片。",
                    "No uploads yet.\nTap “＋ Import” to pick images, GIFs or videos."},
            {"本地文件 · 不经过作者服务器", "本機檔案 · 不經過作者伺服器", "Local files · no author server"},
            {"＋ 导入", "＋ 匯入", "＋ Import"}, {"个本地文件 · 只保存在本机", "個本機檔案 · 只保存在本機", " local files · on this device only"},
            {"正在索引公开源…", "正在索引公開圖源…", "Indexing public sources…"},
            {"张 · 来自公开源索引", "張 · 來自公開圖源索引", " items · from public sources"},
            {"这个合集还没有内容。\n在内置合集页刷新，或在预览页“加入合集”。",
                    "這個合集還沒有內容。\n在內建合集頁重新整理，或在預覽頁「加入合集」。",
                    "This collection is empty.\nRefresh a built-in collection, or add from preview."},
            {"刷新", "重新整理", "Refresh"}, {"开始保存", "開始儲存", "Start saving"},
            {"默认", "預設", "Default"},
            {"兽人", "獸人", "Anthro"}, {"深空", "深空", "Deep space"}, {"博物馆", "博物館", "Museum"},
            {"毛孩子", "毛小孩", "Pets"}, {"3D 视差", "3D 視差", "3D parallax"},
            {"第 1 季", "第 1 季", "Season 1"}, {"第 2 季", "第 2 季", "Season 2"},
            {"兽人", "獸人", "Anthro"}, {"兽人 · 第 1 季", "獸人 · 第 1 季", "Anthro · Season 1"},
            {"兽人 · 第 2 季", "獸人 · 第 2 季", "Anthro · Season 2"},
            {"本地文件 · 不经过作者服务器", "本機檔案 · 不經過作者伺服器", "Local files · no author server"},
            {"＋ 导入", "＋ 匯入", "＋ Import"}, {"导入失败", "匯入失敗", "Import failed"},
            {"已导入 ", "已匯入 ", "Imported "}, {" 个文件", " 個檔案", " files"},
            {"删除本地文件？", "刪除本機檔案？", "Delete local file?"}, {"删除", "刪除", "Delete"},
            {"刷新", "重新整理", "Refresh"}, {"正在索引公开源…", "正在索引公開圖源…", "Indexing public sources…"},
            {"这个合集还没有内容。\n在内置合集页刷新，或在预览页“加入合集”。",
                    "這個合集還沒有內容。\n在內建合集頁重新整理，或在預覽頁「加入合集」。",
                    "This collection is empty.\nRefresh a built-in season, or use “Add to collection” in preview."},
            {"还没有上传。\n点右上角“＋ 导入”选择图片、GIF 或视频。",
                    "還沒有上傳。\n點右上角「＋ 匯入」選擇圖片、GIF 或影片。",
                    "No uploads yet.\nUse “＋ Import” to choose images, GIFs or videos."},
            {"公开兽人插画与动物摄影混编", "公開獸人插畫與動物攝影混編", "Public furry art and animal photography"},
            {"更多兽人、猫狗与毛茸茸", "更多獸人、貓狗與毛茸茸", "More furry, cats, dogs and fluff"},
            {"NASA 星云、行星与地球", "NASA 星雲、行星與地球", "NASA nebulas, planets and Earth"},
            {"NASA 月球、火星与宇航员", "NASA 月球、火星與太空人", "NASA Moon, Mars and astronauts"},
            {"大都会与克利夫兰艺术馆", "大都會與克利夫蘭藝術館", "The Met and Cleveland Museum"},
            {"芝加哥艺术馆与纹理", "芝加哥藝術館與紋理", "Art Institute Chicago and textures"},
            {"森林、海岸、山脉与湖泊", "森林、海岸、山脈與湖泊", "Forests, coasts, mountains and lakes"},
            {"风景大片与 4K 图源", "風景大片與 4K 圖源", "Landscapes and 4K sources"},
            {"猫、狗、狐狸与生物图库", "貓、狗、狐狸與生物圖庫", "Cats, dogs, foxes and biodiversity"},
            {"更多猫狗与野生动物", "更多貓狗與野生動物", "More cats, dogs and wildlife"},
            {"带深度/摇晃反馈的太空与风景", "帶深度/搖晃回饋的太空與風景", "Space and landscapes with depth/shake"},
            {"开启摇晃反馈，画面随手机轻晃", "開啟搖晃回饋，畫面隨手機輕晃", "Enable shake feedback; the image follows the phone"},
            {"NekosAPI / nekos.best / 360 动漫", "NekosAPI / nekos.best / 360 動漫", "NekosAPI / nekos.best / 360 anime"},
            {"动漫插画与 GIF 候选", "動漫插畫與 GIF 候選", "Anime art and GIF candidates"},
            {"粘贴 Key", "貼上 Key", "Paste key"}, {"保存 Key", "儲存 Key", "Save key"},
            {"填写 ", "填寫 ", "Enter "}, {" Key", " Key", " key"},
            {"全部状态", "全部狀態", "All states"}, {"已安装", "已安裝", "Installed"},
            {"可更新", "可更新", "Update available"}, {"异常", "異常", "Error"}, {"未安装", "未安裝", "Not installed"},
            {"已下载 · 待安装", "已下載 · 待安裝", "Downloaded · ready"}, {"最新", "最新", "Latest"},
            {"打开预览页后可应用", "開啟預覽頁後可套用", "Open preview to apply"}
    };

    private L() {}

    public static String tr(Context c, CharSequence s) {
        if (s == null) return "";
        String text = s.toString();
        int i = LocaleHelper.index(c);
        if (i == 0 || text.length() == 0) return text;
        // 精确优先
        for (String[] d : D) if (d[0].equals(text)) return d[i == 1 ? 1 : 2];
        // 组合串做子串替换；长词优先，避免“保存”先替换“保存分辨率”
        List<String[]> list = new ArrayList<String[]>();
        for (String[] d : D) list.add(d);
        list.sort(new Comparator<String[]>() {
            @Override public int compare(String[] a, String[] b) { return b[0].length() - a[0].length(); }
        });
        String out = text;
        for (String[] d : list) {
            if (d[0].length() > 0) out = out.replace(d[0], d[i == 1 ? 1 : 2]);
        }
        return out;
    }

    public static String pageStatus(Context c, int page, int sources, int count, int secs,
                                    int skipped, boolean timeout, boolean dynamic) {
        int i = LocaleHelper.index(c);
        StringBuilder b = new StringBuilder();
        b.append(page(c, page)).append(" · ");
        if (i == 1) b.append("已選 ").append(sources).append(" 源 · ").append(count).append(" 張 · ");
        else if (i == 2) b.append(sources).append(" sources · ").append(count).append(" items · ");
        else b.append("已选 ").append(sources).append(" 源 · ").append(count).append(" 张 · ");
        b.append(secs).append("s");
        if (skipped > 0) b.append(i == 2 ? " · skipped " : " · 跳过 ").append(skipped);
        if (timeout) b.append(i == 2 ? " · some timed out" : " · 部分超时");
        if (i == 2 && dynamic) b.append(" · looping clips");
        return b.toString();
    }

    public static String localSamples(Context c, int n) {
        int i = LocaleHelper.index(c);
        if (i == 1) return "本機樣張 · " + n + " 張 · Safebooru 高清";
        if (i == 2) return "Local samples · " + n + " items · Safebooru HD";
        return "本机样张 · " + n + " 张 · Safebooru 高清";
    }

    public static String page(Context c, int n) {
        int i = LocaleHelper.index(c);
        if (i == 1) return "第 " + n + " 頁";
        if (i == 2) return "Page " + n;
        return "第 " + n + " 页";
    }

    public static void toast(Context c, String s) {
        android.widget.Toast.makeText(c, tr(c, s), android.widget.Toast.LENGTH_SHORT).show();
    }

    public static String source(Context c, WallpaperItem w) {
        if (w == null) return "";
        SourceDef d = SourceRegistry.find(w.sourceId);
        return d == null ? w.sourceName : d.label(c);
    }

    /** 卡片底部只放短名，避免英文长名把分辨率挤掉。 */
    public static String shortSource(Context c, WallpaperItem w) {
        if (w == null) return "";
        if ("safebooru".equals(w.sourceId)) return "Safebooru";
        if ("mixkit".equals(w.sourceId)) return "Mixkit";
        if ("kitsu".equals(w.sourceId)) return "Kitsu";
        if ("360".equals(w.sourceId)) return "360";
        return source(c, w);
    }

    public static String resolution(Context c, WallpaperItem w) {
        if (w == null) return "";
        String r = w.width > 0 ? (Math.min(w.width, w.height) + "×" + Math.max(w.width, w.height)) : tr(c, "原始");
        String f = w.fps > 0 ? (" · " + Math.round(w.fps) + " fps") : "";
        return r + f;
    }
}
