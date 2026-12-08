package com.clearblue.multiwindow;

import android.graphics.drawable.Drawable;

/** 画布格子：可以空着，也可以绑定一个可启动应用。 */
public final class GridCell {
    public AppInfo app;

    public GridCell(AppInfo app) {
        this.app = app;
    }

    public boolean filled() {
        return app != null;
    }

    public String label() {
        return app == null ? "" : app.label;
    }

    public Drawable icon() {
        return app == null ? null : app.icon;
    }
}
