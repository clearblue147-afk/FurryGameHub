package com.clearblue.furrygamehub.core;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

/**
 * 当前窗口的系统栏安全区缓存。
 *
 * 页面容器统一按这里的 top/left/right 让位，不再把状态栏、挖孔或手势条写成固定 dp；
 * 横竖屏、折叠屏、不同厂商的状态栏高度都会在 WindowInsets 回调里更新。
 */
public final class SystemBars {
    private static int top;
    private static int left;
    private static int right;
    private static int bottom;

    private SystemBars() {}

    public static void reset() {
        top = left = right = bottom = 0;
    }

    public static void set(int topPx, int bottomPx, int leftPx, int rightPx) {
        top = Math.max(0, topPx);
        bottom = Math.max(0, bottomPx);
        left = Math.max(0, leftPx);
        right = Math.max(0, rightPx);
    }

    public static int top() { return top; }
    public static int bottom() { return bottom; }
    public static int left() { return left; }
    public static int right() { return right; }
}
