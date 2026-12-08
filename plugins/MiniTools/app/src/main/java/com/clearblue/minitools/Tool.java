package com.clearblue.minitools;

import android.content.Context;

/** 单个小工具的定义：名称、说明、输入框和计算函数。 */
public final class Tool {

    public interface Fn {
        String run(Context c, String[] in) throws Exception;
    }

    /** 一个输入框；label 三语，multi 表示多行文本。 */
    public static final class In {
        public final String zh, tw, en;
        public final boolean multi;
        public final String hintZh, hintTw, hintEn;
        /** true 表示这一栏要导入文件，而不是填文字。 */
        public final boolean file;
        /** 文件选择器的 MIME，例如 image/*、text/*。 */
        public final String mime;

        public In(String zh, String tw, String en, String hintZh, String hintTw, String hintEn, boolean multi) {
            this(zh, tw, en, hintZh, hintTw, hintEn, multi, false, "*/*");
        }

        public In(String zh, String tw, String en, String hintZh, String hintTw, String hintEn,
                  boolean multi, boolean file, String mime) {
            this.zh = zh; this.tw = tw; this.en = en;
            this.hintZh = hintZh; this.hintTw = hintTw; this.hintEn = hintEn;
            this.multi = multi;
            this.file = file;
            this.mime = mime == null ? "*/*" : mime;
        }

        /** 一行文件选择框。 */
        public static In pick(String zh, String tw, String en, String mime) {
            return new In(zh, tw, en, "点右侧选择文件", "點右側選擇檔案", "Pick a file", false, true, mime);
        }
    }

    public final String id;
    public final String cat;
    public final String zh, tw, en;
    public final String dzh, dtw, den;
    public final In[] inputs;
    public final Fn fn;
    /** 结果区高度权重：普通 1，长结果 2。 */
    public final boolean longResult;
    /** 需要联网：计算放到后台线程，避免卡界面。 */
    public final boolean bg;

    Tool(String id, String cat, String zh, String tw, String en,
         String dzh, String dtw, String den, In[] inputs, Fn fn) {
        this(id, cat, zh, tw, en, dzh, dtw, den, inputs, fn, false, false);
    }

    Tool(String id, String cat, String zh, String tw, String en,
         String dzh, String dtw, String den, In[] inputs, Fn fn, boolean longResult) {
        this(id, cat, zh, tw, en, dzh, dtw, den, inputs, fn, longResult, false);
    }

    Tool(String id, String cat, String zh, String tw, String en,
         String dzh, String dtw, String den, In[] inputs, Fn fn, boolean longResult, boolean bg) {
        this.id = id;
        this.cat = cat;
        this.zh = zh; this.tw = tw; this.en = en;
        this.dzh = dzh; this.dtw = dtw; this.den = den;
        this.inputs = inputs == null ? new In[0] : inputs;
        this.fn = fn;
        this.longResult = longResult;
        this.bg = bg;
    }

    public String name(Context c) { return L.t(c, zh, tw, en); }
    public String desc(Context c) { return L.t(c, dzh, dtw, den); }
    public String label(Context c, In in) { return L.t(c, in.zh, in.tw, in.en); }
    public String hint(Context c, In in) { return L.t(c, in.hintZh, in.hintTw, in.hintEn); }
}
