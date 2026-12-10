package com.clearblue.furrygamehub;

import android.content.Context;

/** 当前版本的更新公告；旧版本公告已从小包内删除，只保留本版。 */
public final class LegalNotice {
    private static final String VERSION = "1.6.0499";

    private LegalNotice() {}

    public static String text(Context c) {
        int lang = LocaleHelper.langIndex(c);   // 0 简体 / 1 繁體 / 2 English
        if (lang == 1) {
            return "FurryGameHub獸遊聚集v1.6版本來襲\n\n啟語\n—歡迎大家觀看本次更新公告\n—本次版本簡約版並沒有跟隨更新\n—那麼好開始本次公告內容\n\n優化\n—優化了主軟體下載安裝包等會被存進私有目錄在主軟體中無法直接清除問題\n—優化了部分問題\n\n新增\n—新增兩款新外掛「MC 皮膚工坊」「獨立桌面」\n\n—MC 皮膚工坊\n——橫屏操作繪畫我的世界皮膚的軟體\n——從中間分開，右側為繪畫區，左側為 3D 預覽區，即時預覽\n——繪畫區有多種格式（16 32 64 128 256 512 1024），也可同時建立多個專案\n——缺點：直接匯入其他軟體繪畫出來的 MC 皮膚，可能會導致皮膚人物的左右側第 2 層皮膚消失\n——也可以直接匯入圖片（像素長寬對應於你建立畫布時所選的長寬），它會自動變成像素紋理並覆蓋\n\n—獨立桌面\n——風格較為簡單的桌面\n——分為兩欄，左欄為按字母 A~Z + # 進行分類，右側那一欄可以上下拖動，左側會直接將那個應用選擇並有震動提示\n——左側置頂那個應用是頁面裡面用來設定頁面一些參數的，可以直接匯入圖片並簡單設定\n——也可以直接顯示系統應用（正常應用需要使用者自己將應用匯入顯示進來，系統的則不用，則會直接顯示）\n——桌面可以直接設定成預設顯示\n\n結語\n—啊啊啊啊啊啊啊啊啊！好無聊，好無聊，好無聊，好無聊，好無聊，好無聊\n—不抽風了，不抽了\n—在這裡感謝大家使用本軟體，本軟體的程式碼已上傳至 GitHub（https://github.com/clearblue147-afk/FurryGameHub）想要研究的、想自己改版的、想參考的，都可以去看看。當你搞出來自己版本，可以來聯絡我，或者是自己進行宣傳。聯絡我的話，我會在官方版本裡新增上你的訪問以及下載連結（你自己版本的下載連結需要你自己維護）。在軟體裡面也可以直接去訪問\n—好了就到這裡了，1.7 版本見（先透露一下，1.7 版本會上線一個新風格，敬請期待）\n\nFurryGameHub獸遊聚集感謝你的使用、回饋、投稿與建議";
        }
        if (lang == 0) {
            return "FurryGameHub兽游聚集v1.6版本来袭\n\n启语\n—欢迎大家观看本次更新公告\n—本次版本简约版并没有跟随更新\n—那么好开始本次公告内容\n\n优化\n—优化了主软件下载安装包等会被存进私有目录在主软件中无法直接清除问题\n—优化了部分问题\n\n新增\n—新增两款新插件“mc皮肤工坊”“独立桌面”\n\n—mc皮肤工坊\n——横屏操作绘画我的世界皮肤的软件\n——从中间分开，右侧为绘画区左侧为3D预览区，实时预览\n——绘画区有多种格式(16 32 64 128 256 512 1024)也可同时创建多个项目\n——缺点直接导入其他软件绘画出来的MC皮肤的话可能会导致皮肤的人物的左右侧的第2层皮肤消失\n——也可以直接导入图片(像素长宽对应于你创建画布时所选的长宽)，它会自动变成像素纹理并覆盖\n\n—独立桌面\n——风格较为简单的桌面\n——分为两栏，左栏为按字母A~Z+#进行分类右侧那一栏可以上下拖动，左侧会直接将那个应用，选择并有震动提示\n——左侧置顶那个应用是页面里面用来设置页面一些参数的，可以直接导入图片并简单设置\n——也可以直接显示系统应用(正常应用需要用户自己将应用导入显示进来，系统的则不用，则会直接显示)\n——桌面可以直接设置成默认显示\n\n结语\n—啊啊啊啊啊啊啊啊啊！好无聊，好无聊，好无聊，好无聊，好无聊，好无聊\n—不抽风了，不抽了\n—在这里感谢大家使用本软件，本软件的代码已上传至GitHub(https://github.com/clearblue147-afk/FurryGameHub)想要研究的想自己改版的，想参考的，都可以去看看，当你搞出来自己版本，可以来联系我，或者是自己进行宣传联系我的话，我会在官方版本里添加上你的访问以及下载链接(你自己版本的下载链接需要你自己维护)在软件里面也可以直接去访问\n—好了就到这里了1.7版本见(先透露一下，1.7版本会上线一个新风格，敬请期待)\n\nFurryGameHub兽游聚集感谢你的使用、反馈、投稿与建议";
        }
        return "FurryGameHub v1.6 is here\n\nOpening\n— Welcome to this update announcement\n— This release does not include the Lite edition\n— Alright, let’s get into it\n\nImprovements\n— Fixed downloaded installers being placed in a private directory that the main app could not clear directly\n— Fixed several other issues\n\nNew\n— Two new plugins: “MC Skin Studio” and “HomeDeck”\n\n— MC Skin Studio\n—— A landscape Minecraft skin editor\n—— Split down the middle: paint area on the right, 3D preview on the left, updating in real time\n—— Canvas sizes: 16 32 64 128 256 512 1024; multiple projects can be created\n—— Known limitation: importing a skin painted in another app may drop the second skin layer on the left and right sides\n—— You can also import an image whose pixel width and height match the canvas you chose; it is converted to pixel texture and applied over the skin\n\n— HomeDeck\n—— A simpler home screen\n—— Two columns: the left is grouped by A–Z + #; the right scrolls vertically and selecting an app on the left gives a vibration hint\n—— The pinned app at the top left opens page settings; you can import an image and adjust basic parameters\n—— It can show system apps directly; regular apps must be imported by the user before they appear\n—— It can be set as the default home screen\n\nClosing\n— Ahhh! So bored, so bored, so bored, so bored, so bored, so bored\n— Okay, no more nonsense\n— Thanks for using this app. The source code is on GitHub (https://github.com/clearblue147-afk/FurryGameHub). Anyone who wants to study it, fork it, or use it as a reference is welcome. If you make your own version, contact me or promote it yourself. If you contact me, I will add your link and download page to the official build (you maintain your own download link). It is also reachable inside the app\n— That’s all for now. See you in 1.7 (a hint: 1.7 will bring a new style, stay tuned)\n\nFurryGameHub thanks you for using, reporting, contributing and suggesting";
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
        return lang == 2 ? "Got it" : lang == 1 ? "知道了" : "知道了";
    }
}
