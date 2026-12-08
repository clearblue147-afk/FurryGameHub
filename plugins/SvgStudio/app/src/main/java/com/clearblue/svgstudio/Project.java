package com.clearblue.svgstudio;

/** 一个 SVG 项目：底图、画布尺寸和上层 SVG 代码都独立保存。 */
public final class Project {
    public String id;
    public String name;
    public String imagePath;
    public String code;
    /** 矢量绘制状态（点、控制点、填充），关闭矢量模式后仍保留，方便再次编辑。 */
    public String vector;
    public int width;
    public int height;
    public long created;
    public long updated;
    public boolean sample;

    public Project() {}

    public Project(String id, String name, int width, int height) {
        this.id = id;
        this.name = name;
        this.width = width;
        this.height = height;
        this.created = System.currentTimeMillis();
        this.updated = created;
    }

    public String sizeText() {
        return width + " × " + height;
    }
}
