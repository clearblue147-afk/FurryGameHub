package com.clearblue.videowatermark;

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
    private static final String TW_FROM = "两个仅传伪体关内册写冲几创动区单参双叠后启围图处实宽对导尔层带帧干开当录径态护择换据数无时显暂机权条栅横没浅滤点烧状独环画盖码竖类红纹线组细织绝统缓编缘缩网联节范视览记设访证误读调败质轨转软输边还这进适选里铺锁错长问间阵随静预频颜验黄";
    private static final String TW_TO = "兩個僅傳僞體關內冊寫衝幾創動區單參雙疊後啓圍圖處實寬對導爾層帶幀幹開當錄徑態護擇換據數無時顯暫機權條柵橫沒淺濾點燒狀獨環畫蓋碼豎類紅紋線組細織絕統緩編緣縮網聯節範視覽記設訪證誤讀調敗質軌轉軟輸邊還這進適選裏鋪鎖錯長問間陣隨靜預頻顏驗黃";

    static {
        init0();
        init1();
        init2();
        for (int i = 0; i < TW_FROM.length(); i++) TW_CHAR.put(TW_FROM.charAt(i), TW_TO.charAt(i));
        sortKeys(EN_KEYS, EN);
        sortKeys(TW_KEYS, TW);
    }

    private static void init0() {
        EN.put("白", "White");
        EN.put("紫", "Purple");
        EN.put("青", "Cyan");
        EN.put("黄", "Yellow");
        EN.put("黑", "Black");
        EN.put(" 帧", "Frame");
        EN.put(" 组", "Group");
        EN.put("上半", "Top");
        EN.put("中间", "Centre");
        EN.put("全屏", "Fullscreen");
        EN.put("加粗", "Harder");
        EN.put("叠加", "Overlay");
        EN.put("右下", "Bottom Right");
        EN.put("品红", "Magenta");
        EN.put("导出", "Export");
        EN.put("居中", "Centred");
        EN.put("左上", "Top Left");
        EN.put("平铺", "Tiled");
        EN.put("播放", "Play");
        EN.put("斜体", "Italic");
        EN.put("暂停", "Pause");
        EN.put("正常", "Normal");
        EN.put("浅色", "Light");
        EN.put("深色", "Dark");
        EN.put("清除", "Clear");
        EN.put("滤色", "Filter");
        EN.put("竖排", "Platoon");
        EN.put("素材", "Materials");
        EN.put("预览", "Preview");
        EN.put("三重锁", "Triple lock.");
        EN.put("原帧率", "Original Frame Rate");
        EN.put("原画质", "Original");
        EN.put("摩尔纹", "Morse");
        EN.put("交叉网纹", "Crossline");
        EN.put("单个居中", "Centred individually");
        EN.put("图片位置", "Image Location");
        EN.put("图片宽度", "Image width");
        EN.put("图片旋转", "Rotate Picture");
        EN.put("图片水印", "Image Watermark");
        EN.put("对角两处", "Two corners.");
        EN.put("导出帧率", "Export Frame Rate");
        EN.put("已导入：", "Imported:");
        EN.put("平铺数量", "Number of layouts");
        EN.put("底部横条", "Bottom strip");
        EN.put("径向干涉", "Radial Interference");
        EN.put("指纹点阵", "Fingerprints.");
        EN.put("整体旋转", "Whole rotation");
        EN.put("文字大小", "Text Size");
        EN.put("文字排版", "Text Layout");
        EN.put("文字水印", "Text Watermark");
        EN.put("文字颜色", "Text Colour");
        EN.put("斜向条带", "Tilt strips");
        EN.put("斜纹阵列", "Slope Array");
        EN.put("未知错误", "Unknown error");
        EN.put("正片叠底", "Fragmented");
        EN.put("波纹干涉", "Ripple Interference");
        EN.put("线条粗细", "Thin Line");
        EN.put("织物斜纹", "fabric slash");
        EN.put("缩放密度", "Zoom density");
        EN.put("覆盖范围", "Coverage");
        EN.put("跟随系统", "Follow system");
        EN.put("保存到相册", "Save to Album");
        EN.put("唯一指纹：", "Only fingerprints:");
        EN.put("图片水印_", "Photo Watermark");
        EN.put("图片透明度", "Picture Transparency");
        EN.put("导出分辨率", "Export Resolution");
        EN.put("导出失败：", "Export failed:");
        EN.put("摩尔纹形态", "Morse");
        EN.put("摩尔纹颜色", "Morse Color");
        EN.put("文字透明度", "Text Transparency");
        EN.put("显示哪几层", "Show which floors?");
        EN.put("正在处理…", "Processing...");
        EN.put("自研防伪层", "Self-improvement");
        EN.put("视频水印_", "Video watermark");
        EN.put("图片已导出：", "Image exported:");
        EN.put("导入透明水印", "Import transparent watermarks");
        EN.put("摩尔纹透明度", "Morse Transparency");
        EN.put("文字覆盖方式", "Text Overwrite");
        EN.put("更换透明水印", "Change transparent watermarks");
        EN.put("正在写入音频", "Writing audio");
        EN.put("正在处理第 ", "Processing first");
        EN.put("没有视频轨道", "No video track");
        EN.put("相册插入失败", "Album Insertion Failed");
        EN.put("视频已导出：", "Video has been exported:");
        EN.put("随机刷新纹理", "Randomly refresh texture");
        EN.put("媒体权限已授予", "Media access granted");
        EN.put("导入素材后生成", "Generate after importing material");
        EN.put("导出文件不存在", "Export file does not exist");
        EN.put("摩尔纹覆盖方式", "Molse Overwrite");
        EN.put("摩尔纹（上层）", "Molse (upper)");
        EN.put("正在读取图片…", "Reading pictures...");
        EN.put("视频预览失败：", "Video preview failed:");
        EN.put(" 生成透明水印…", "Generate transparent watermarks...");
        EN.put("先导入视频或图片", "Import videos or pictures first");
        EN.put("写入相册目录失败", "Writing album directory failed");
        EN.put("无法创建相册目录", "Cannot create album directory");
        EN.put("正在保存到相册…", "Saving to Album...");
        EN.put("正在按素材比例 ", "In proportion to material");
        EN.put("相册未能完成写入", "Album failed to write");
        EN.put("导入视频 / 图片", "Import Video / Picture");
        EN.put("无法打开相册输出流", "Could not open album output stream");
        EN.put("正在写入 PNG…", "Writing PNG...");
        EN.put("正在合成水印图层…", "Synthetic watermark layer...");
        EN.put("视频水印摩尔纹保护", "Video Watermark & Moiré Guard");
        EN.put("还没有导入透明水印", "Not yet imported transparent watermarks");
        EN.put("/视频水印摩尔纹保护", "/Video Watermark Morse protection");
        EN.put("导出文件是 0 字节", "Export file is 0 bytes");
        EN.put("导出视频没有有效时长", "Export video does not have a valid duration");
        EN.put("导出视频没有有效画面", "Export video no valid image");
        EN.put("导出透明水印 PNG", "Export Transparent Watermarks PNG");
        EN.put("授予所有文件访问权限", "Grant access to all files");
        EN.put("编码器输入缓冲区超时", "Encoder input buffer timeout");
        EN.put("这个文件没有视频轨道", "This file has no video track.");
        EN.put("仅供验证 · 禁止传播", "For verification only.");
        EN.put("编码器没有输出视频格式", "Encoder does not have output video format");
        EN.put("编码器输入缓冲区不可写", "Encoder enter buffer unwritten");
        EN.put("尺寸：—    时长：—", "Dimensions: - Length: -");
        EN.put("无法打开所有文件访问设置", "Could not open all file access settings");
        EN.put("图片水印（透明底 PNG）", "Photo watermark (transparent bottom PNG)");
        EN.put("相册记录没有数据，保存失败", "Album record without data; saving failed");
        EN.put("文字内容、排版、数量、透明度和颜色", "Text content, layout, quantity, transparency and colour");
        EN.put("有权限被拒绝，导入仍可用系统选择器", "Permission denied, import still system selector");
        EN.put("先导入素材，再按上面的参数实时预览。", "Import material first, then press the parameters above for a real-time preview.");
        EN.put("当前系统不需要单独授予所有文件访问权限", "The current system does not require separate access to all files");
        EN.put("水印文字，例如：仅供验证 · 禁止传播", "Watermarking text, e.g., for validation only .");
        EN.put("可只显示单个，也可以平铺、竖排或斜向条带", "It can be shown only individually, and it can also be paved, vertically or tilted. And...");
        EN.put("\n相册：Pictures/视频水印摩尔纹保护", "Photo album: Pictures/Video Watermark Morse protection");
        EN.put("双频波状细线，可调粗细、密度、范围和叠加方式", "Double-frequency wave-like fine lines with finer, denser, more extensive and superimposed");
        EN.put("尺寸：%d × %d    类型：图片\n%s", "Dimension: %d x %d type: pictures\nOther Organiser");
        EN.put("已导入视频；导出按选择的分辨率/帧率重编码。", "imported video; export to the selected resolution/ frame recoding.");
        EN.put("编码器不支持 YUV420 Flexible", "The encoder does not support YUV420 Flexible");
        EN.put("边缘微文 + 指纹点阵，关掉后不启用自研算法", "Edge Microtext + Fingerprint Point, turn off and no self-study algorithms are enabled");
        EN.put("还没有素材\n点下方“导入视频 / 图片”开始", "No material yet.\nStart of Import Video/ Pictures below point");
        EN.put("透明底 PNG，可调大小、透明度、旋转和位置", "Transparency bottom PNG, resizeable, transparent, rotated and positioned");
        EN.put("每一层都是独立开关，可以只开一层，也可以四层全开", "Each floor is a stand-alone switch that can open only one floor or all four floors.");
        EN.put("画面按原始长宽比显示；高度可调，点滑杆就固定高度", "The image is shown by the original width ratio; the height is adjustable and the point slider is fixed to the height");
        EN.put("已导入图片，可以直接保存 PNG；各层按开关叠加。", "Imported pictures to save PNG directly; layers press switches.");
        EN.put("透明水印 PNG 已保存，可直接拿去其他软件叠加。", "Transparent watermark PNG has been saved and can be taken directly to other software superimposed.");
        EN.put("主水印偏移/角度由指纹推导；边缘微文和指纹点阵可单独关掉", "Main watermark offsets/angle is guided by fingerprints; edges microtext and fingerprint lines can be closed separately");
        EN.put("水印先合成静态图层，整段只生成一次；可单独选分辨率和帧率", "Watermarks synthesize static layers only once, and the entire segment is produced only once; separate resolutions and frames are available");
    }

    private static void init1() {
        EN.put("透明水印已保存到相册：Pictures/视频水印摩尔纹保护", "Transparent watermarks saved to album: Pictures/video watermarks protection");
        EN.put("尺寸：%d × %d    时长：%s    类型：视频\n%s", "Dimension: %d x %d Length: %s Type: Video\nOther Organiser");
        EN.put(" MB，水印已烧进画面）\n相册：Movies/视频水印摩尔纹保护", "MB, the watermark is burning into the picture.\nPhoto album: Movies/Video Watermark Morse Protection");
        EN.put("文字 / 图片 / 自研防伪 / 摩尔纹，四层独立开关，可任意叠加", "Text / Picture / Self-research Counterfeit / Molseine, four-storey independent switches, with any overlap");
        EN.put("透明底图层，可直接拿到剪映等其他软件里叠加，不用等整段视频重编码。", "Transparency floors, which can be superimposed directly into other software, such as a clipping, without waiting for full video re-encoding.");
        EN.put("独立一层：只受“图片水印”开关和图片透明度控制，不跟文字/摩尔纹联动", "A stand-alone layer: controlled only by the Photo Waterprint switch and image transparency, without text/molecular movement");
        EN.put("真正的双频干涉：同心环或交叉光栅，透明度、粗细、密度、范围和叠加都可调", "Real double-frequency interference: concentric rings or cross-breathers, transparency, fineness, density, scope and coding");
        EN.put("预览区按素材原始长宽比自动适配，水印位置跟随画面内容，不需要手动调宽高。", "The preview area corresponds to the original width of the material as opposed to automatic alignment, and the watermark position follows the content of the image and does not need to be increased manually.");
        EN.put("按上面选择的分辨率和帧率重编码；文字/图片/防伪/摩尔纹按开关合成后写进导出文件。", "Encoding with the resolution and frame re-coding selected above; text/photo/forfeiture/molse after synthesising the file with a switch.");
        TW.put("白", "白");
        TW.put("紫", "紫");
        TW.put("青", "青");
        TW.put("黄", "黃");
        TW.put("黑", "黑");
        TW.put(" 帧", " 幀");
        TW.put(" 组", " 組");
        TW.put("上半", "上半");
        TW.put("中间", "中間");
        TW.put("全屏", "全屏");
        TW.put("加粗", "加粗");
        TW.put("叠加", "疊加");
        TW.put("右下", "右下");
        TW.put("品红", "品紅");
        TW.put("导出", "匯出");
        TW.put("居中", "居中");
        TW.put("左上", "左上");
        TW.put("平铺", "平鋪");
        TW.put("播放", "播放");
        TW.put("斜体", "斜體");
        TW.put("暂停", "暫停");
        TW.put("正常", "正常");
        TW.put("浅色", "淺色");
        TW.put("深色", "深色");
        TW.put("清除", "清除");
        TW.put("滤色", "濾色");
        TW.put("竖排", "豎排");
        TW.put("素材", "素材");
        TW.put("预览", "預覽");
        TW.put("三重锁", "三重鎖");
        TW.put("原帧率", "原幀率");
        TW.put("原画质", "原畫質");
        TW.put("摩尔纹", "摩爾紋");
        TW.put("交叉网纹", "交叉網紋");
        TW.put("单个居中", "單個居中");
        TW.put("图片位置", "圖片位置");
        TW.put("图片宽度", "圖片寬度");
        TW.put("图片旋转", "圖片旋轉");
        TW.put("图片水印", "圖片水印");
        TW.put("对角两处", "對角兩處");
        TW.put("导出帧率", "匯出幀率");
        TW.put("已导入：", "已匯入：");
        TW.put("平铺数量", "平鋪數量");
        TW.put("底部横条", "底部橫條");
        TW.put("径向干涉", "徑向干涉");
        TW.put("指纹点阵", "指紋點陣");
        TW.put("整体旋转", "整體旋轉");
        TW.put("文字大小", "文字大小");
        TW.put("文字排版", "文字排版");
        TW.put("文字水印", "文字水印");
        TW.put("文字颜色", "文字顏色");
        TW.put("斜向条带", "斜向條帶");
        TW.put("斜纹阵列", "斜紋陣列");
        TW.put("未知错误", "未知錯誤");
        TW.put("正片叠底", "正片疊底");
        TW.put("波纹干涉", "波紋干涉");
        TW.put("线条粗细", "線條粗細");
        TW.put("织物斜纹", "織物斜紋");
        TW.put("缩放密度", "縮放密度");
        TW.put("覆盖范围", "覆蓋範圍");
        TW.put("跟随系统", "跟隨系統");
        TW.put("保存到相册", "儲存到相簿");
        TW.put("唯一指纹：", "唯一指紋：");
        TW.put("图片水印_", "圖片水印_");
        TW.put("图片透明度", "圖片透明度");
        TW.put("导出分辨率", "匯出解析度");
        TW.put("导出失败：", "匯出失敗：");
        TW.put("摩尔纹形态", "摩爾紋形態");
        TW.put("摩尔纹颜色", "摩爾紋顏色");
        TW.put("文字透明度", "文字透明度");
        TW.put("显示哪几层", "顯示哪幾層");
        TW.put("正在处理…", "正在處理…");
        TW.put("自研防伪层", "自研防偽層");
        TW.put("视频水印_", "影片水印_");
        TW.put("图片已导出：", "圖片已匯出：");
        TW.put("导入透明水印", "匯入透明水印");
        TW.put("摩尔纹透明度", "摩爾紋透明度");
        TW.put("文字覆盖方式", "文字覆蓋方式");
        TW.put("更换透明水印", "更換透明水印");
        TW.put("正在写入音频", "正在寫入音訊");
        TW.put("正在处理第 ", "正在處理第 ");
        TW.put("没有视频轨道", "沒有影片軌道");
        TW.put("相册插入失败", "相簿插入失敗");
        TW.put("视频已导出：", "影片已匯出：");
        TW.put("随机刷新纹理", "隨機重新整理紋理");
        TW.put("媒体权限已授予", "媒體許可權已授予");
        TW.put("导入素材后生成", "匯入素材後生成");
        TW.put("导出文件不存在", "匯出檔案不存在");
        TW.put("摩尔纹覆盖方式", "摩爾紋覆蓋方式");
        TW.put("摩尔纹（上层）", "摩爾紋（上層）");
        TW.put("正在读取图片…", "正在讀取圖片…");
        TW.put("视频预览失败：", "影片預覽失敗：");
        TW.put(" 生成透明水印…", " 生成透明水印…");
        TW.put("先导入视频或图片", "先匯入影片或圖片");
        TW.put("写入相册目录失败", "寫入相簿目錄失敗");
        TW.put("无法创建相册目录", "無法建立相簿目錄");
        TW.put("正在保存到相册…", "正在儲存到相簿…");
        TW.put("正在按素材比例 ", "正在按素材比例 ");
        TW.put("相册未能完成写入", "相簿未能完成寫入");
        TW.put("导入视频 / 图片", "匯入影片 / 圖片");
        TW.put("无法打开相册输出流", "無法開啟相簿輸出流");
        TW.put("正在写入 PNG…", "正在寫入 PNG…");
        TW.put("正在合成水印图层…", "正在合成水印圖層…");
        TW.put("视频水印摩尔纹保护", "影片水印摩爾紋保護");
        TW.put("还没有导入透明水印", "還沒有匯入透明水印");
        TW.put("/视频水印摩尔纹保护", "/影片水印摩爾紋保護");
        TW.put("导出文件是 0 字节", "匯出檔案是 0 位元組");
        TW.put("导出视频没有有效时长", "匯出影片沒有有效時長");
        TW.put("导出视频没有有效画面", "匯出影片沒有有效畫面");
        TW.put("导出透明水印 PNG", "匯出透明水印 PNG");
        TW.put("授予所有文件访问权限", "授予所有檔案訪問許可權");
        TW.put("编码器输入缓冲区超时", "編碼器輸入緩衝區超時");
        TW.put("这个文件没有视频轨道", "這個檔案沒有影片軌道");
        TW.put("仅供验证 · 禁止传播", "僅供驗證 · 禁止傳播");
        TW.put("编码器没有输出视频格式", "編碼器沒有輸出影片格式");
        TW.put("编码器输入缓冲区不可写", "編碼器輸入緩衝區不可寫");
        TW.put("尺寸：—    时长：—", "尺寸：—    時長：—");
        TW.put("无法打开所有文件访问设置", "無法開啟所有檔案訪問設定");
        TW.put("图片水印（透明底 PNG）", "圖片水印（透明底 PNG）");
        TW.put("相册记录没有数据，保存失败", "相簿記錄沒有資料，儲存失敗");
        TW.put("文字内容、排版、数量、透明度和颜色", "文字內容、排版、數量、透明度和顏色");
        TW.put("有权限被拒绝，导入仍可用系统选择器", "有許可權被拒絕，匯入仍可用系統選擇器");
        TW.put("先导入素材，再按上面的参数实时预览。", "先匯入素材，再按上面的引數實時預覽。");
        TW.put("当前系统不需要单独授予所有文件访问权限", "當前系統不需要單獨授予所有檔案訪問許可權");
        TW.put("水印文字，例如：仅供验证 · 禁止传播", "水印文字，例如：僅供驗證 · 禁止傳播");
        TW.put("可只显示单个，也可以平铺、竖排或斜向条带", "可只顯示單個，也可以平鋪、豎排或斜向條帶");
        TW.put("\n相册：Pictures/视频水印摩尔纹保护", "\n相簿：Pictures/影片水印摩爾紋保護");
        TW.put("双频波状细线，可调粗细、密度、范围和叠加方式", "雙頻波狀細線，可調粗細、密度、範圍和疊加方式");
        TW.put("尺寸：%d × %d    类型：图片\n%s", "尺寸：%d × %d    型別：圖片\n%s");
        TW.put("已导入视频；导出按选择的分辨率/帧率重编码。", "已匯入影片；匯出按選擇的解析度/幀率重編碼。");
        TW.put("编码器不支持 YUV420 Flexible", "編碼器不支援 YUV420 Flexible");
    }

    private static void init2() {
        TW.put("边缘微文 + 指纹点阵，关掉后不启用自研算法", "邊緣微文 + 指紋點陣，關掉後不啟用自研演算法");
        TW.put("还没有素材\n点下方“导入视频 / 图片”开始", "還沒有素材\n點下方“匯入影片 / 圖片”開始");
        TW.put("透明底 PNG，可调大小、透明度、旋转和位置", "透明底 PNG，可調大小、透明度、旋轉和位置");
        TW.put("每一层都是独立开关，可以只开一层，也可以四层全开", "每一層都是獨立開關，可以只開一層，也可以四層全開");
        TW.put("画面按原始长宽比显示；高度可调，点滑杆就固定高度", "畫面按原始長寬比顯示；高度可調，點滑桿就固定高度");
        TW.put("已导入图片，可以直接保存 PNG；各层按开关叠加。", "已匯入圖片，可以直接儲存 PNG；各層按開關疊加。");
        TW.put("透明水印 PNG 已保存，可直接拿去其他软件叠加。", "透明水印 PNG 已儲存，可直接拿去其他軟體疊加。");
        TW.put("主水印偏移/角度由指纹推导；边缘微文和指纹点阵可单独关掉", "主水印偏移/角度由指紋推導；邊緣微文和指紋點陣可單獨關掉");
        TW.put("水印先合成静态图层，整段只生成一次；可单独选分辨率和帧率", "水印先合成靜態圖層，整段只生成一次；可單獨選解析度和幀率");
        TW.put("透明水印已保存到相册：Pictures/视频水印摩尔纹保护", "透明水印已儲存到相簿：Pictures/影片水印摩爾紋保護");
        TW.put("尺寸：%d × %d    时长：%s    类型：视频\n%s", "尺寸：%d × %d    時長：%s    型別：影片\n%s");
        TW.put(" MB，水印已烧进画面）\n相册：Movies/视频水印摩尔纹保护", " MB，水印已燒進畫面）\n相簿：Movies/影片水印摩爾紋保護");
        TW.put("文字 / 图片 / 自研防伪 / 摩尔纹，四层独立开关，可任意叠加", "文字 / 圖片 / 自研防偽 / 摩爾紋，四層獨立開關，可任意疊加");
        TW.put("透明底图层，可直接拿到剪映等其他软件里叠加，不用等整段视频重编码。", "透明底圖層，可直接拿到剪映等其他軟體裡疊加，不用等整段影片重編碼。");
        TW.put("独立一层：只受“图片水印”开关和图片透明度控制，不跟文字/摩尔纹联动", "獨立一層：只受“圖片水印”開關和圖片透明度控制，不跟文字/摩爾紋聯動");
        TW.put("真正的双频干涉：同心环或交叉光栅，透明度、粗细、密度、范围和叠加都可调", "真正的雙頻干涉：同心環或交叉光柵，透明度、粗細、密度、範圍和疊加都可調");
        TW.put("预览区按素材原始长宽比自动适配，水印位置跟随画面内容，不需要手动调宽高。", "預覽區按素材原始長寬比自動適配，水印位置跟隨畫面內容，不需要手動調寬高。");
        TW.put("按上面选择的分辨率和帧率重编码；文字/图片/防伪/摩尔纹按开关合成后写进导出文件。", "按上面選擇的解析度和幀率重編碼；文字/圖片/防偽/摩爾紋按開關合成後寫進匯出檔案。");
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
