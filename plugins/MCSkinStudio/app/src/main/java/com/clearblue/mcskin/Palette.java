package com.clearblue.mcskin;

import android.content.Context;

/** 工坊配色：暖炭底 + 陶土橙 + 砂黄。与主软件的纸白薄荷完全相反，也不与其它插件的浅色卡面重复。 */
final class Palette {
    static final int BG = 0xFF1C1A17;
    static final int BG_DEEP = 0xFF14120F;
    static final int PANEL = 0xFF262320;
    static final int PANEL_ALT = 0xFF302C27;
    static final int RAISED = 0xFF3A352E;
    static final int LINE = 0xFF443E36;
    static final int LINE_SOFT = 0xFF362F28;
    static final int TEXT = 0xFFF2E9DC;
    static final int TEXT_SUB = 0xFFA79A88;
    static final int TEXT_DIM = 0xFF736A5D;
    static final int ACCENT = 0xFFD97742;
    static final int ACCENT_DEEP = 0xFFB85F32;
    static final int SAND = 0xFFE9C46A;
    static final int OLIVE = 0xFF7FA650;
    static final int DANGER = 0xFFC05A4A;
    static final int STAGE = 0xFF100F0D;

    private Palette() {}

    static Palette of(Context c) { return new Palette(); }
}
