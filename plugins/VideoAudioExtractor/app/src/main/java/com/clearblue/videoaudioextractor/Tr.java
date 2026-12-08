package com.clearblue.videoaudioextractor;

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
    private static final String TW_FROM = "与两个为义于云会体余储关内写准击删务动区单参叠台号后响声处备复头实对导属峰带帧并应开异当录径执择损换数无时显机权条来标栈样检横没浅测溃点现画码确种线细结络统绪缓编缩网联节补视让设访试该说请读调败轨转软载较辑输还这进选采里链键长闭问间阈际随静页频题风齐";
    private static final String TW_TO = "與兩個爲義於雲會體餘儲關內寫準擊刪務動區單參疊臺號後響聲處備復頭實對導屬峯帶幀並應開異當錄徑執擇損換數無時顯機權條來標棧樣檢橫沒淺測潰點現畫碼確種線細結絡統緒緩編縮網聯節補視讓設訪試該說請讀調敗軌轉軟載較輯輸還這進選採裏鏈鍵長閉問間閾際隨靜頁頻題風齊";

    static {
        init0();
        init1();
        init2();
        init3();
        for (int i = 0; i < TW_FROM.length(); i++) TW_CHAR.put(TW_FROM.charAt(i), TW_TO.charAt(i));
        sortKeys(EN_KEYS, EN);
        sortKeys(TW_KEYS, TW);
    }

    private static void init0() {
        EN.put("倍", "Double");
        EN.put("关", "Off");
        EN.put("大", "Large");
        EN.put("小", "Small");
        EN.put("开", "Open");
        EN.put("快", "Come on.");
        EN.put("慢", "Slow");
        EN.put("秒", "sec");
        EN.put(" 等", "Wait.");
        EN.put("主题", "Theme");
        EN.put("停止", "Stop");
        EN.put("关闭", "Close");
        EN.put("删除", "Delete");
        EN.put("取消", "Cancel");
        EN.put("增益", "Gain");
        EN.put("字号", "Character");
        EN.put("导出", "Export");
        EN.put("就绪", "Ready");
        EN.put("峰值", "Peak");
        EN.put("工具", "Tools");
        EN.put("平滑", "Smooth");
        EN.put("应用", "Apps");
        EN.put("指数", "Index");
        EN.put("提取", "Extract");
        EN.put("撤回", "Withdrawn");
        EN.put("播放", "Play");
        EN.put("放大", "Zoom In");
        EN.put("整段", "The whole paragraph.");
        EN.put("日志", "Log");
        EN.put("时长", "Length");
        EN.put("曲线", "Curve");
        EN.put("最短", "Shortest");
        EN.put("未知", "Unknown");
        EN.put("标准", "Standard");
        EN.put("波形", "Wave");
        EN.put("浅色", "Light");
        EN.put("淡入", "Dilution");
        EN.put("淡出", "Fade out");
        EN.put("深色", "Dark");
        EN.put("点击", "Click");
        EN.put("特大", "Large");
        EN.put("确定", "OK");
        EN.put("线性", "Linear");
        EN.put("缓入", "Slow in.");
        EN.put("缓出", "Slow out.");
        EN.put("缩小", "Zoom Out");
        EN.put("补全", "Completion");
        EN.put("视角", "Perspective");
        EN.put("设置", "Settings");
        EN.put("说明", "Annotations");
        EN.put("轨道", "Track");
        EN.put("进度", "Progress");
        EN.put("选区", "Selection");
        EN.put("阈值", "threshold");
        EN.put("静音", "Mute");
        EN.put("音量", "Volume");
        EN.put("音频", "Audio");
        EN.put("关键帧", "Key frame");
        EN.put("单声道", "Mono");
        EN.put("可撤回", "Reversible");
        EN.put("导出 ", "Export");
        EN.put("已去除", "Removed");
        EN.put("已复制", "Copied");
        EN.put("已应用", "Applyd");
        EN.put("已补全", "Complete");
        EN.put("已裁剪", "Cropd");
        EN.put("已载入", "Loaded");
        EN.put("已静音", "Muted");
        EN.put("待应用", "To be applied");
        EN.put("未使用", "Unused");
        EN.put("未载入", "Not Loaded");
        EN.put("源文件", "Source File");
        EN.put("立体声", "stereo");
        EN.put("第二轨", "Track two.");
        EN.put("解码中", "Decoding");
        EN.put(" 个文件", "File");
        EN.put("动画速度", "Animation speed");
        EN.put("去除选中", "Remove Selection");
        EN.put("取消导出", "Cancel Export");
        EN.put("多轨编辑", "Multitrack Edit");
        EN.put("实际使用", "Actual use");
        EN.put("导出不了", "Can't Export");
        EN.put("导出失败", "Export failed");
        EN.put("导出目录", "Export Directory");
        EN.put("导出音频", "Export Audio");
        EN.put("居中跟随", "Centre Follow");
        EN.put("崩溃日志", "Collapse Log");
        EN.put("当前参数", "Current Parameter");
        EN.put("当前文件", "Current File");
        EN.put("当前素材", "Current Materials");
        EN.put("指定目录", "Specify directory");
        EN.put("整段显示", "Show whole paragraph");
        EN.put("日常日志", "Daily log");
        EN.put("日志目录", "Log Directory");
        EN.put("时间: ", "Time:");
        EN.put("显示倍数", "Show multiples");
        EN.put("显示区间", "Show interval");
        EN.put("最短静音", "Shortest Mute");
        EN.put("最近导出", "Recent Export");
        EN.put("最近操作", "Recent Operation");
        EN.put("机型: ", "Type:");
        EN.put("线程: ", "Thread:");
        EN.put("缓入缓出", "Slow in, slow out.");
        EN.put("跟随系统", "Follow system");
        EN.put("软件: ", "Software:");
        EN.put("选区操作", "Selection Operations");
        EN.put("静音阈值", "Mute threshold");
        EN.put("音频提取", "Audio extraction");
        EN.put("增加关键帧", "Add Key Frames");
        EN.put("已停止播放", "Stopped playing");
        EN.put("已取消选区", "Canceled Selection");
        EN.put("已合并素材", "Merged material");
        EN.put("应用关键帧", "Apply Key Frames");
        EN.put("正在导出…", "Exporting...");
        EN.put("目录与更多", "Directory with More");
        EN.put("自定义曲线", "Custom Curve");
        EN.put("还没有导入", "Not Imported");
        EN.put("还没有导出", "Not yet exported");
        EN.put("还没有提取", "No extraction yet.");
        EN.put("重置为原始", "Reset to Original");
        EN.put(" 个文件失败", "File Failed");
        EN.put("%1$d 条", "%1 d");
        EN.put("%1$d 步", "%1 d steps");
        EN.put("%1$d 段", "%1$d segment");
        EN.put("云端转码地址", "Cloud Code Address");
        EN.put("位置（毫秒）", "Position (ms)");
        EN.put("关键帧与曲线", "Key Frames and Curves");
        EN.put("去掉首尾静音", "Remove the silence.");
        EN.put("复制目录路径", "Copy directory path");
        EN.put("导出所选格式", "Export the selected format");
        EN.put("已去首尾静音", "Quieted on the tail");
        EN.put("异常堆栈:\n", "Unusual stack:");
        EN.put("最近一次提取", "Latest withdrawals");
        EN.put("没有写出文件", "No file written");
        EN.put("裁剪保留选中", "Crop Retention Selection");
        EN.put("选择导出格式", "Select Export Format");
        EN.put(" | 控件: ", "Controls:");
        EN.put(" | 操作: ", "Operation:");
        EN.put(" | 页面: ", "Page:");
        EN.put(" · 软件: ", "• Software:");
    }

    private static void init1() {
        EN.put("已切回整段显示", "Cutback to full display");
        EN.put("检测静音并补全", "Detect Mute and Complete");
        EN.put("正在解码音频…", "Decoding audio...");
        EN.put("视频音频提取器", "Video Audio Ripper");
        EN.put("请输入有效数值", "Please enter a valid value");
        EN.put("还没有载入音频", "No audio loaded yet.");
        EN.put("还没有选择文件", "File not selected");
        EN.put("选择音视频文件", "Select Audio/ Video File");
        EN.put("(无异常对象)\n", "(no abnormal object)");
        EN.put("已恢复到原始波形", "Restored to original waveform");
        EN.put("打不开文件选择器", "Could not open file selection");
        EN.put("批量导出多个文件", "Batch Export Multiple Files");
        EN.put("提取音频到工作区", "Extract audio to workspace");
        EN.put("播放失败，请重试", "Play failed, please try again");
        EN.put("没有可打开的链接", "No open links");
        EN.put("没有可撤回的操作", "No operation to withdraw");
        EN.put("没有找到音频轨道", "No audio tracks found.");
        EN.put("缺损补全（自动）", "Gap Completion (Automated)");
        EN.put("# 本次使用开始 ", "# This is the beginning of use");
        EN.put("先选择至少一种格式", "Select at least one format first");
        EN.put("导出格式（可多选）", "Export format (multi-optional)");
        EN.put("首尾没有检测到静音", "No silence detected at the end.");
        EN.put("已补全 %1$d 段", "Completed %$1.d");
        EN.put("已静音 %1$d 段", "Muted %1 d segment");
        EN.put("批量导出完成：写出 ", "Batch export complete: Write");
        EN.put("正在播放处理后的音频", "Playing processed audio");
        EN.put("再按一次返回键退出插件", "Press back again to exit the plugin");
        EN.put("合并到工作区（第二轨）", "Merge to workspace (track 2)");
        EN.put("已选 %1$d 种格式", "Selected %1nd format");
        EN.put("%1$d 个格式写入失败", "Could not close temporary folder: %s");
        EN.put("先在下面选好要导出的格式", "Select the format to be exported below.");
        EN.put("全段没有需要补全的短静音", "There are no short silents to complete for the entire segment.");
        EN.put("已写出 %1$d 个文件", "%1d files written");
        EN.put("已导出 %1$d 个文件", "Exported %1d files");
        EN.put("播放位置已跳到 %1$s", "Playback location jumped to %1 dollars");
        EN.put("WAV · 16 位 · ", "WAV 16 bits...");
        EN.put("WAV · 24 位 · ", "WAV 24 bits...");
        EN.put("先在「音频提取」里选择文件", "Select files first in Audio Extract");
        EN.put("合并失败，请换一个文件试试", "Merge failed. Try another file.");
        EN.put("已应用：淡入 %1$s 秒", "Applyd: faded to %1 dollars seconds");
        EN.put("已应用：淡出 %1$s 秒", "Applyd: Fade %1s seconds");
        EN.put("正在准备播放处理后的音频…", "Preparing to play processed audio...");
        EN.put("解码失败，请换一个文件试试", "Decoding failed. Please try another file.");
        EN.put("%1$d 个格式联网转码失败", "%1$d network transcode failed");
        EN.put("已去掉首尾静音 %1$s 秒", "End silent %1 s");
        EN.put("已取消，正在写的那一种会写完", "It's canceled. It's finished.");
        EN.put("视频音频提取器 · 附属插件", "Video audio extractor . Auxiliary plugin");
        EN.put("%1$d 个格式本机没有编码器", "%1$d format home without code Device");
        EN.put("WAV · 32 位浮点 · ", "WAV 32-bit floating point");
        EN.put("已选择 %1$s – %2$s", "%1 dollars - %2 dollars");
        EN.put("播放时视角跟随播放头：%1$s", "Play with view header: %1 dollars");
        EN.put("已把 %1$d 个关键帧写入波形", "%1 d key frame written to wave shape");
        EN.put("合并第二轨（再导入一段音频或视频）", "Merge Track 2 (import another audio or video)");
        EN.put("已提取：%1$s（时长 %2$s）", "Extracted: %1 dollars (%2 dollars in length)");
        EN.put("已撤回上一操作，还剩 %1$d 步", "Reverted previous operation, with %1 d steps remaining");
        EN.put("检测到 %1$d 段短静音，已补全", "%1 d short sound detected, completed");
        EN.put("还没有关键帧（不加也可以直接导出）", "No key frame yet.");
        EN.put("%1$d 个格式要联网，当前没有网络", "%1$d format to network, no network currently available");
        EN.put("先在波形上拖动选出一段，再执行该操作", "Drag and select a section of the wave and perform the operation");
        EN.put("可同时勾选多种格式，导出时一次写出。", "You can tick multiple formats at the same time and export them at a time.");
        EN.put("已放大到 %1$s 倍，显示 %2$s", "Zoom in to %1 dollars and show %2 dollars");
        EN.put("已裁剪：只保留 %1$s，其余不再显示", "Cropd: only %1 dollars are retained, the rest is not shown");
        EN.put("未配置（MP3 等需要联网的格式要填）", "Unconfigured (formats such as MP3 to be filled in)");
        EN.put("已应用：增益 ×%1$s，峰值 %2$s", "Applyd: gain x %1 dollars, peak %2 dollars");
        EN.put("已把「%1$s」合并进来，合并后 %2$s", "Merged '%1 'in %2'");
        EN.put("这个文件太长，整段解码会超出内存；先剪短再导", "This file is too long. The whole section decodes beyond memory; cut short and then direct.");
        EN.put("%1$d 个格式要联网转码，还没填云端转码地址", "%1d formats are networked and have not filled out cloud-end transcode addresses");
        EN.put("%1$d ms · 音量 %2$s · %3$s", "%1 d ms %2s %3s");
        EN.put("先在「音频提取」里选择文件，并点「提取音频到工作区」", "Select files in Audio Extract first and click \"Access Audio to Workspace\"");
        EN.put("地址要以 http:// 或 https:// 开头", "Address starts with http:// or https://");
        EN.put("文件落在下面的「导出目录」里，点目录行可以复制路径。", "The file is in the Export Directory below, and the point directory line can copy the path.");
        EN.put("还没有执行操作；灰色是原始波形，主色是处理后的波形。", "No operation has been carried out; grey is original waveform and primary colour is processed waveform.");
        EN.put("已去除选中 %1$s 秒，这一段不再出现在波形与导出里", "Selected %1 US$s seconds removed from wave shape and export");
        EN.put("FLAC · 16 位 · 44100 Hz · 立体声", "FLAC 16 bits 44100 Hz stereo");
        EN.put("采样率 %1$d Hz · %2$s · 时长 %3$s", "Sample rate %1d Hz %2s %3s");
        EN.put("自定义曲线：x1, y1, x2, y2 四个 0-1 数值", "Custom curve: x1, y1, x2, y2 four 0-1 values");
        EN.put("MP3 · 128 kbps · 44100 Hz · 立体声", "MP3 128 kbps 44100 Hz Stereo");
        EN.put("MP3 · 320 kbps · 44100 Hz · 立体声", "MP3 320 kbps 44100 Hz stereo");
        EN.put("M4A(AAC) · 192 kbps · 44100 Hz · 立体声", "M4A (AAC) 192 kbps 44100 Hz Stereo");
        EN.put("关键帧改动后点「应用关键帧」才会写进修后的波形；导出写出的就是这份波形。", "The key frame is changed to \"apply the key frame\" to write advanced waveforms; this is what's written.");
        EN.put("提取后会切到「多轨编辑」，可以直接在波形上做淡入淡出、静音、补全等处理，再在「导出」里写出文件。", "After extracting, you can cut to \"multitrack editing\" and you can fade out, silence, complete, etc. directly in the wave shape, and then write a file in \"export\".");
        EN.put("这台设备不让直接写指定的公共目录，已先落在「实际使用」的位置；授予「所有文件访问」权限后会自动切回指定目录。", "The device does not allow the specified public directory to be written directly, and has been placed in the \"Practical Use\" position; it automatically cuts back to the specified directory when \"All Files Access\" is granted.");
        EN.put("合并会把两段叠在重合的部分（音量取平均，不削波），较长的一段多出来的部分原样保留；采样率与声道自动对齐。合并这一步也能用「撤回」退回去。", "The merger would collide the two overlapping segments (average volume, no ripples), while the larger part would be retained in its original form; the sampling ratio would be automatically aligned with the acoustic. This is a step that can be taken back with a \"return.\"");
        EN.put("灰＝原始、主色＝处理结果｜拖动波形拉出选区、点一下定位播放头｜「视角」条拖两端横向拉长、拖中间平移｜「进度」条可精确跳转，放大后能在同一小段反复细调。", "Grey = raw, main colour = processing result drags the waveform out of the constituency, clicks the position to play the head \"sight\" and drags the \"program\" horizontal lengths, drags the \"program\" to the middle, and jumps precisely, and zooms into the same sub-section.");
        EN.put("填写可用的转码服务地址（http/https）。导出会 POST 一份 WAV 字节并带上 X-Target-Format 头，响应体即为转码后的文件。留空表示不使用联网转码。", "Enter the address of the transcode service available (http/https). Exporting POST a WAV byte with X-Target-Format headers, the response is a transcoded file. Leave empty means no network transcodes are used.");
        EN.put("本插件与主软件界面风格一致，但使用自己的一套设置与存储：偏好存在 vae_prefs，日志与导出音频落在共用主目录 FurryGameHub 下以插件自身名字命名的子目录里，与主软件互不读写。", "This plugin corresponds to the style of the main software interface, but uses its own set of settings and storage: there is a preference for vae prefs, and logs and export audio are located in a subdirectories named after the plugin under the common home directory FurryGameHub, without reading or writing with the main software.");
        EN.put("淡入 / 淡出 / 静音 / 补全都作用于选区，没有选区时作用于整段；「去除选中」把这一段真正删掉，「裁剪保留选中」只留下这一段——两者都会让被裁掉的部分不再显示。每一步都能点「撤回」退回去。", "Fades / fades / silent / patches all work on the constituency, and the entire section when there is no constituency; removes the selection and deletes the paragraph, leaving the \"crop-reserved selection\" only - both will leave the part that has been cut out unshowed. It's not like we're going to be able to go back with \"return\" every step.");
        TW.put("倍", "倍");
        TW.put("关", "關");
        TW.put("大", "大");
        TW.put("小", "小");
        TW.put("开", "開");
        TW.put("快", "快");
        TW.put("慢", "慢");
        TW.put("秒", "秒");
        TW.put(" 等", " 等");
        TW.put("主题", "主題");
        TW.put("停止", "停止");
        TW.put("关闭", "關閉");
        TW.put("删除", "刪除");
        TW.put("取消", "取消");
        TW.put("增益", "增益");
        TW.put("字号", "字號");
        TW.put("导出", "匯出");
        TW.put("就绪", "就緒");
        TW.put("峰值", "峰值");
        TW.put("工具", "工具");
        TW.put("平滑", "平滑");
        TW.put("应用", "應用");
        TW.put("指数", "指數");
        TW.put("提取", "提取");
        TW.put("撤回", "撤回");
        TW.put("播放", "播放");
        TW.put("放大", "放大");
        TW.put("整段", "整段");
        TW.put("日志", "日誌");
        TW.put("时长", "時長");
        TW.put("曲线", "曲線");
        TW.put("最短", "最短");
        TW.put("未知", "未知");
        TW.put("标准", "標準");
        TW.put("波形", "波形");
        TW.put("浅色", "淺色");
        TW.put("淡入", "淡入");
        TW.put("淡出", "淡出");
        TW.put("深色", "深色");
        TW.put("点击", "點選");
        TW.put("特大", "特大");
        TW.put("确定", "確定");
        TW.put("线性", "線性");
        TW.put("缓入", "緩入");
        TW.put("缓出", "緩出");
        TW.put("缩小", "縮小");
        TW.put("补全", "補全");
        TW.put("视角", "視角");
        TW.put("设置", "設定");
        TW.put("说明", "說明");
        TW.put("轨道", "軌道");
        TW.put("进度", "進度");
        TW.put("选区", "選區");
    }

    private static void init2() {
        TW.put("阈值", "閾值");
        TW.put("静音", "靜音");
        TW.put("音量", "音量");
        TW.put("音频", "音訊");
        TW.put("关键帧", "關鍵幀");
        TW.put("单声道", "單聲道");
        TW.put("可撤回", "可撤回");
        TW.put("导出 ", "匯出 ");
        TW.put("已去除", "已去除");
        TW.put("已复制", "已複製");
        TW.put("已应用", "已應用");
        TW.put("已补全", "已補全");
        TW.put("已裁剪", "已裁剪");
        TW.put("已载入", "已載入");
        TW.put("已静音", "已靜音");
        TW.put("待应用", "待應用");
        TW.put("未使用", "未使用");
        TW.put("未载入", "未載入");
        TW.put("源文件", "原始檔");
        TW.put("立体声", "立體聲");
        TW.put("第二轨", "第二軌");
        TW.put("解码中", "解碼中");
        TW.put(" 个文件", " 個檔案");
        TW.put("动画速度", "動畫速度");
        TW.put("去除选中", "去除選中");
        TW.put("取消导出", "取消匯出");
        TW.put("多轨编辑", "多軌編輯");
        TW.put("实际使用", "實際使用");
        TW.put("导出不了", "匯出不了");
        TW.put("导出失败", "匯出失敗");
        TW.put("导出目录", "匯出目錄");
        TW.put("导出音频", "匯出音訊");
        TW.put("居中跟随", "居中跟隨");
        TW.put("崩溃日志", "崩潰日誌");
        TW.put("当前参数", "當前引數");
        TW.put("当前文件", "當前檔案");
        TW.put("当前素材", "當前素材");
        TW.put("指定目录", "指定目錄");
        TW.put("整段显示", "整段顯示");
        TW.put("日常日志", "日常日誌");
        TW.put("日志目录", "日誌目錄");
        TW.put("时间: ", "時間: ");
        TW.put("显示倍数", "顯示倍數");
        TW.put("显示区间", "顯示區間");
        TW.put("最短静音", "最短靜音");
        TW.put("最近导出", "最近匯出");
        TW.put("最近操作", "最近操作");
        TW.put("机型: ", "機型: ");
        TW.put("线程: ", "執行緒: ");
        TW.put("缓入缓出", "緩入緩出");
        TW.put("跟随系统", "跟隨系統");
        TW.put("软件: ", "軟體: ");
        TW.put("选区操作", "選區操作");
        TW.put("静音阈值", "靜音閾值");
        TW.put("音频提取", "音訊提取");
        TW.put("增加关键帧", "增加關鍵幀");
        TW.put("已停止播放", "已停止播放");
        TW.put("已取消选区", "已取消選區");
        TW.put("已合并素材", "已合併素材");
        TW.put("应用关键帧", "應用關鍵幀");
        TW.put("正在导出…", "正在匯出…");
        TW.put("目录与更多", "目錄與更多");
        TW.put("自定义曲线", "自定義曲線");
        TW.put("还没有导入", "還沒有匯入");
        TW.put("还没有导出", "還沒有匯出");
        TW.put("还没有提取", "還沒有提取");
        TW.put("重置为原始", "重置為原始");
        TW.put(" 个文件失败", " 個檔案失敗");
        TW.put("%1$d 条", "%1$d 條");
        TW.put("%1$d 步", "%1$d 步");
        TW.put("%1$d 段", "%1$d 段");
        TW.put("云端转码地址", "雲端轉碼地址");
        TW.put("位置（毫秒）", "位置（毫秒）");
        TW.put("关键帧与曲线", "關鍵幀與曲線");
        TW.put("去掉首尾静音", "去掉首尾靜音");
        TW.put("复制目录路径", "複製目錄路徑");
        TW.put("导出所选格式", "匯出所選格式");
        TW.put("已去首尾静音", "已去首尾靜音");
        TW.put("异常堆栈:\n", "異常堆疊:\n");
        TW.put("最近一次提取", "最近一次提取");
        TW.put("没有写出文件", "沒有寫出檔案");
        TW.put("裁剪保留选中", "裁剪保留選中");
        TW.put("选择导出格式", "選擇匯出格式");
        TW.put(" | 控件: ", " | 控制元件: ");
        TW.put(" | 操作: ", " | 操作: ");
        TW.put(" | 页面: ", " | 頁面: ");
        TW.put(" · 软件: ", " · 軟體: ");
        TW.put("已切回整段显示", "已切回整段顯示");
        TW.put("检测静音并补全", "檢測靜音並補全");
        TW.put("正在解码音频…", "正在解碼音訊…");
        TW.put("视频音频提取器", "影片音訊提取器");
        TW.put("请输入有效数值", "請輸入有效數值");
        TW.put("还没有载入音频", "還沒有載入音訊");
        TW.put("还没有选择文件", "還沒有選擇檔案");
        TW.put("选择音视频文件", "選擇音影片檔案");
        TW.put("(无异常对象)\n", "(無異常物件)\n");
        TW.put("已恢复到原始波形", "已恢復到原始波形");
        TW.put("打不开文件选择器", "打不開檔案選擇器");
        TW.put("批量导出多个文件", "批次匯出多個檔案");
        TW.put("提取音频到工作区", "提取音訊到工作區");
        TW.put("播放失败，请重试", "播放失敗，請重試");
        TW.put("没有可打开的链接", "沒有可開啟的連結");
        TW.put("没有可撤回的操作", "沒有可撤回的操作");
        TW.put("没有找到音频轨道", "沒有找到音訊軌道");
        TW.put("缺损补全（自动）", "缺損補全（自動）");
        TW.put("# 本次使用开始 ", "# 本次使用開始 ");
        TW.put("先选择至少一种格式", "先選擇至少一種格式");
        TW.put("导出格式（可多选）", "匯出格式（可多選）");
        TW.put("首尾没有检测到静音", "首尾沒有檢測到靜音");
        TW.put("已补全 %1$d 段", "已補全 %1$d 段");
        TW.put("已静音 %1$d 段", "已靜音 %1$d 段");
        TW.put("批量导出完成：写出 ", "批次匯出完成：寫出 ");
        TW.put("正在播放处理后的音频", "正在播放處理後的音訊");
        TW.put("再按一次返回键退出插件", "再按一次返回鍵退出外掛");
        TW.put("合并到工作区（第二轨）", "合併到工作區（第二軌）");
        TW.put("已选 %1$d 种格式", "已選 %1$d 種格式");
        TW.put("%1$d 个格式写入失败", "%1$d 個格式寫入失敗");
        TW.put("先在下面选好要导出的格式", "先在下面選好要匯出的格式");
        TW.put("全段没有需要补全的短静音", "全段沒有需要補全的短靜音");
        TW.put("已写出 %1$d 个文件", "已寫出 %1$d 個檔案");
        TW.put("已导出 %1$d 个文件", "已匯出 %1$d 個檔案");
        TW.put("播放位置已跳到 %1$s", "播放位置已跳到 %1$s");
        TW.put("WAV · 16 位 · ", "WAV · 16 位 · ");
        TW.put("WAV · 24 位 · ", "WAV · 24 位 · ");
        TW.put("先在「音频提取」里选择文件", "先在「音訊提取」裡選擇檔案");
        TW.put("合并失败，请换一个文件试试", "合併失敗，請換一個檔案試試");
        TW.put("已应用：淡入 %1$s 秒", "已應用：淡入 %1$s 秒");
        TW.put("已应用：淡出 %1$s 秒", "已應用：淡出 %1$s 秒");
        TW.put("正在准备播放处理后的音频…", "正在準備播放處理後的音訊…");
        TW.put("解码失败，请换一个文件试试", "解碼失敗，請換一個檔案試試");
        TW.put("%1$d 个格式联网转码失败", "%1$d 個格式聯網轉碼失敗");
        TW.put("已去掉首尾静音 %1$s 秒", "已去掉首尾靜音 %1$s 秒");
        TW.put("已取消，正在写的那一种会写完", "已取消，正在寫的那一種會寫完");
        TW.put("视频音频提取器 · 附属插件", "影片音訊提取器 · 附屬外掛");
        TW.put("%1$d 个格式本机没有编码器", "%1$d 個格式本機沒有編碼器");
        TW.put("WAV · 32 位浮点 · ", "WAV · 32 位浮點 · ");
        TW.put("已选择 %1$s – %2$s", "已選擇 %1$s – %2$s");
        TW.put("播放时视角跟随播放头：%1$s", "播放時視角跟隨播放頭：%1$s");
        TW.put("已把 %1$d 个关键帧写入波形", "已把 %1$d 個關鍵幀寫入波形");
        TW.put("合并第二轨（再导入一段音频或视频）", "合併第二軌（再匯入一段音訊或影片）");
    }

    private static void init3() {
        TW.put("已提取：%1$s（时长 %2$s）", "已提取：%1$s（時長 %2$s）");
        TW.put("已撤回上一操作，还剩 %1$d 步", "已撤回上一操作，還剩 %1$d 步");
        TW.put("检测到 %1$d 段短静音，已补全", "檢測到 %1$d 段短靜音，已補全");
        TW.put("还没有关键帧（不加也可以直接导出）", "還沒有關鍵幀（不加也可以直接匯出）");
        TW.put("%1$d 个格式要联网，当前没有网络", "%1$d 個格式要聯網，當前沒有網路");
        TW.put("先在波形上拖动选出一段，再执行该操作", "先在波形上拖動選出一段，再執行該操作");
        TW.put("可同时勾选多种格式，导出时一次写出。", "可同時勾選多種格式，匯出時一次寫出。");
        TW.put("已放大到 %1$s 倍，显示 %2$s", "已放大到 %1$s 倍，顯示 %2$s");
        TW.put("已裁剪：只保留 %1$s，其余不再显示", "已裁剪：只保留 %1$s，其餘不再顯示");
        TW.put("未配置（MP3 等需要联网的格式要填）", "未配置（MP3 等需要聯網的格式要填）");
        TW.put("已应用：增益 ×%1$s，峰值 %2$s", "已應用：增益 ×%1$s，峰值 %2$s");
        TW.put("已把「%1$s」合并进来，合并后 %2$s", "已把「%1$s」合並進來，合併後 %2$s");
        TW.put("这个文件太长，整段解码会超出内存；先剪短再导", "這個檔案太長，整段解碼會超出記憶體；先剪短再導");
        TW.put("%1$d 个格式要联网转码，还没填云端转码地址", "%1$d 個格式要聯網轉碼，還沒填雲端轉碼地址");
        TW.put("%1$d ms · 音量 %2$s · %3$s", "%1$d ms · 音量 %2$s · %3$s");
        TW.put("先在「音频提取」里选择文件，并点「提取音频到工作区」", "先在「音訊提取」裡選擇檔案，並點「提取音訊到工作區」");
        TW.put("地址要以 http:// 或 https:// 开头", "地址要以 http:// 或 https:// 開頭");
        TW.put("文件落在下面的「导出目录」里，点目录行可以复制路径。", "檔案落在下面的「匯出目錄」裡，點目錄行可以複製路徑。");
        TW.put("还没有执行操作；灰色是原始波形，主色是处理后的波形。", "還沒有執行操作；灰色是原始波形，主色是處理後的波形。");
        TW.put("已去除选中 %1$s 秒，这一段不再出现在波形与导出里", "已去除選中 %1$s 秒，這一段不再出現在波形與匯出裡");
        TW.put("FLAC · 16 位 · 44100 Hz · 立体声", "FLAC · 16 位 · 44100 Hz · 立體聲");
        TW.put("采样率 %1$d Hz · %2$s · 时长 %3$s", "取樣率 %1$d Hz · %2$s · 時長 %3$s");
        TW.put("自定义曲线：x1, y1, x2, y2 四个 0-1 数值", "自定義曲線：x1, y1, x2, y2 四個 0-1 數值");
        TW.put("MP3 · 128 kbps · 44100 Hz · 立体声", "MP3 · 128 kbps · 44100 Hz · 立體聲");
        TW.put("MP3 · 320 kbps · 44100 Hz · 立体声", "MP3 · 320 kbps · 44100 Hz · 立體聲");
        TW.put("M4A(AAC) · 192 kbps · 44100 Hz · 立体声", "M4A(AAC) · 192 kbps · 44100 Hz · 立體聲");
        TW.put("关键帧改动后点「应用关键帧」才会写进修后的波形；导出写出的就是这份波形。", "關鍵幀改動後點「應用關鍵幀」才會寫進修後的波形；匯出寫出的就是這份波形。");
        TW.put("提取后会切到「多轨编辑」，可以直接在波形上做淡入淡出、静音、补全等处理，再在「导出」里写出文件。", "提取後會切到「多軌編輯」，可以直接在波形上做淡入淡出、靜音、補全等處理，再在「匯出」裡寫出檔案。");
        TW.put("这台设备不让直接写指定的公共目录，已先落在「实际使用」的位置；授予「所有文件访问」权限后会自动切回指定目录。", "這臺裝置不讓直接寫指定的公共目錄，已先落在「實際使用」的位置；授予「所有檔案訪問」許可權後會自動切回指定目錄。");
        TW.put("合并会把两段叠在重合的部分（音量取平均，不削波），较长的一段多出来的部分原样保留；采样率与声道自动对齐。合并这一步也能用「撤回」退回去。", "合併會把兩段疊在重合的部分（音量取平均，不削波），較長的一段多出來的部分原樣保留；取樣率與聲道自動對齊。合併這一步也能用「撤回」退回去。");
        TW.put("灰＝原始、主色＝处理结果｜拖动波形拉出选区、点一下定位播放头｜「视角」条拖两端横向拉长、拖中间平移｜「进度」条可精确跳转，放大后能在同一小段反复细调。", "灰＝原始、主色＝處理結果｜拖動波形拉出選區、點一下定位播放頭｜「視角」條拖兩端橫向拉長、拖中間平移｜「進度」條可精確跳轉，放大後能在同一小段反覆細調。");
        TW.put("填写可用的转码服务地址（http/https）。导出会 POST 一份 WAV 字节并带上 X-Target-Format 头，响应体即为转码后的文件。留空表示不使用联网转码。", "填寫可用的轉碼服務地址（http/https）。匯出會 POST 一份 WAV 位元組並帶上 X-Target-Format 頭，響應體即為轉碼後的檔案。留空表示不使用聯網轉碼。");
        TW.put("本插件与主软件界面风格一致，但使用自己的一套设置与存储：偏好存在 vae_prefs，日志与导出音频落在共用主目录 FurryGameHub 下以插件自身名字命名的子目录里，与主软件互不读写。", "本外掛與主軟體介面風格一致，但使用自己的一套設定與儲存：偏好存在 vae_prefs，日誌與匯出音訊落在共用主目錄 FurryGameHub 下以外掛自身名字命名的子目錄裡，與主軟體互不讀寫。");
        TW.put("淡入 / 淡出 / 静音 / 补全都作用于选区，没有选区时作用于整段；「去除选中」把这一段真正删掉，「裁剪保留选中」只留下这一段——两者都会让被裁掉的部分不再显示。每一步都能点「撤回」退回去。", "淡入 / 淡出 / 靜音 / 補全都作用於選區，沒有選區時作用於整段；「去除選中」把這一段真正刪掉，「裁剪保留選中」只留下這一段——兩者都會讓被裁掉的部分不再顯示。每一步都能點「撤回」退回去。");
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
