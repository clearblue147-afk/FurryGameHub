package com.clearblue.furrygamehub.ui;

/**
 * 页面的「下拉刷新」真正要做的事：重载这一页的数据。
 * 任何 Activity 实现它，页面里的 LinePullRefresh 就会在松手后调到这里。
 */
public interface Refreshable {
    void reload();
}
