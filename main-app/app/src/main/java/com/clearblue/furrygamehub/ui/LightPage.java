package com.clearblue.furrygamehub.ui;

import java.util.Set;

/**
 * 能「只刷新被改过的那一块」的页面。
 *
 * 数据版本号变了以后，主页面不会整页重建，而是把变了的块名交给当前页面，
 * 由它自己决定重建哪一截：改简介只换简介文字，发称号只补称号那一行，
 * 签到、升级只重画等级卡。这样弹窗不会被刷掉，滚动位置也不会跑。
 */
public interface LightPage {
    /**
     * @param scopes 变过的数据块，见 {@code data.Rev} 里的常量（PROFILE / TITLE / XP / MSG …）。
     */
    void lightRefresh(Set<String> scopes);
}
