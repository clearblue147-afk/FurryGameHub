package com.clearblue.homedeck;

/** Launcher3 风格的轻量应用条目，不持有 Drawable，避免 Loader 反复分配内存。 */
final class AppInfo {
    final String pkg;
    final String label;
    final boolean noIcon;

    AppInfo(String pkg, String label) {
        this(pkg, label, false);
    }

    AppInfo(String pkg, String label, boolean noIcon) {
        this.pkg = pkg;
        this.label = label;
        this.noIcon = noIcon;
    }
}
