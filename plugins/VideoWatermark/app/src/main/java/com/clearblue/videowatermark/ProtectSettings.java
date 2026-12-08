package com.clearblue.videowatermark;

/** 预览和导出共用的保护参数；单位按 1080p 基准，绘制时按实际尺寸缩放。 */
public class ProtectSettings {
    public String text = "仅供验证 · 禁止传播";
    public int textColor = 0xFFFFFFFF;
    public int textAlpha = 72;       // 0-100
    public int textSize = 46;        // 1080p 基准像素
    public int textCount = 4;        // 水印重复数量
    public int textPos = 0;          // 兼容旧设置：0 平铺 1 居中 2 左上 3 右下
    /** 排版：0 平铺 1 单个居中 2 左上 3 右下 4 竖排 5 斜向条带 6 底部横条 7 对角两处。 */
    public int textLayout = 0;
    public int textBlend = 0;        // 0 正常 1 正片叠底 2 滤色 3 叠加
    public float textRotation = -18f;
    public boolean bold = true;
    public boolean italic = false;

    public int moireColor = 0xFF37E8C4;
    public int moireAlpha = 32;      // 0-100
    public int moireThickness = 2;   // 1080p 基准像素
    public float moireScale = 1.0f;  // 0.5-2.0，越小越密
    public int moireCover = 0;       // 0 全屏 1 上半 2 右下角 3 中间
    public int moireBlend = 1;       // 默认正片叠底
    /** 摩尔纹形态：0 织物斜纹，1 交叉网纹，2 径向干涉，3 波纹干涉。 */
    public int moireStyle = 0;
    /** 随机纹理种子；点“随机刷新纹理”会换一套相位的摩尔纹。 */
    public int moireSeed = 20261114;

    /** 自研水印模式：0 三重锁（主水印 + 边缘微文 + 指纹点阵），1 指纹点阵，2 斜纹阵列。 */
    public int algorithm = 0;
    /** 每份素材的唯一指纹；同一素材导出和预览保持一致，换素材会重新生成。 */
    public String fingerprint = "";

    /** 图形水印：透明底 PNG，导入后可调大小、旋转、透明度和位置。 */
    public String watermarkUri = "";
    public android.graphics.Bitmap watermarkBitmap;
    public int watermarkAlpha = 85;
    public int watermarkSize = 34;      // 占画面宽度的百分比
    public float watermarkRotation = 0f;
    public int watermarkPos = 1;        // 0 左上 1 居中 2 右下 3 平铺
    /** 只显示图形水印，不再叠加文字。 */
    public boolean imageOnly = false;

    /** 四层独立开关：不再用“显示几种”的二选一，用户可以任意叠加。 */
    public boolean textEnabled = true;
    public boolean selfEnabled = true;
    public boolean imageEnabled = false;
    public boolean moireEnabled = true;
    /** 导出分辨率：0 原画质，1 1080p，2 720p，3 180p。 */
    public int exportResolution = 0;
    /** 导出帧率：0 原帧率，其余为 10/15/20/30/45。 */
    public int exportFps = 0;

    /** 仅预览时置 true：透明悬浮层不能和下面的视频/图片做正片叠底，强制按普通叠加显示，保证能看见。 */
    public transient boolean previewMode = false;
}
