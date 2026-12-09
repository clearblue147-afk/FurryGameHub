package com.clearblue.homedeck;

/** 只保存一次拖拽的状态，落点计算由 CellLayout，提交由 Launcher 回调。 */
final class DragController {
    String pkg;
    int from = -1;
    boolean handled;

    void begin(String pkg, int page) {
        this.pkg = pkg;
        this.from = page;
        this.handled = false;
    }

    boolean active() {
        return pkg != null && from >= 0;
    }

    void clear() {
        pkg = null;
        from = -1;
        handled = false;
    }
}
