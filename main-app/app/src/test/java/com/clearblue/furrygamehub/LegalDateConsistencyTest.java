package com.clearblue.furrygamehub;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Dialog;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;

/** 条款详情日期自检：三语都用统一更新日期，不能出现创建 23 日却写 21 日更新的倒挂。 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class LegalDateConsistencyTest {

    private static String allText(View v) {
        StringBuilder sb = new StringBuilder();
        if (v instanceof TextView) {
            CharSequence s = ((TextView) v).getText();
            if (s != null) sb.append(s).append('\n');
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) sb.append(allText(g.getChildAt(i)));
        }
        return sb.toString();
    }

    @Test
    public void allTermsUseConsistentDates() {
        ActivityController<MainActivity> ctl = Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity a = ctl.get();

        for (String lang : new String[]{LocaleHelper.LANG_ZH_CN, LocaleHelper.LANG_ZH_TW, LocaleHelper.LANG_EN}) {
            LocaleHelper.setLanguage(a, lang);
            for (Legal.Group g : Legal.groups(a)) {
                for (Legal.Doc d : g.docs) {
                    assertTrue("条款创建日期不能晚于更新日期：" + d.title,
                            d.created.compareTo(Legal.UPDATED_ISO) <= 0);
                    assertFalse("条款正文不应残留旧更新日期：" + d.title,
                            d.body.contains("2026-11-20"));
                    assertFalse("条款正文不应残留 21 日更新字样：" + d.title,
                            d.body.contains("2026-11-21 更新") || d.body.contains("2026-11-21 updated"));
                }
            }
        }
    }

    @Test
    public void createdAtEqualsUpdatedAtIsMerged() {
        ActivityController<MainActivity> ctl = Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity a = ctl.get();
        LocaleHelper.setLanguage(a, LocaleHelper.LANG_ZH_CN);
        Legal.showDocByTitle(a, Palette.of(a), "社区版（CE 版）与共创者说明");

        Dialog dlg = ShadowDialog.getLatestDialog();
        String text = allText(dlg.getWindow().getDecorView());
        assertTrue("页首应有创立日期", text.contains("创立日期：2026 年 11 月 25 日"));
        assertTrue("页首应有最近更新", text.contains("最近更新：2026 年 12 月 3 日"));
        assertTrue("更新日期应晚于创立日期", text.contains("本次于 2026 年 12 月 3 日"));
        assertFalse("不能再说 21 日更新", text.contains("本次于 2026 年 11 月 21 日更新"));
    }

    @Test
    public void englishPageUsesUpdatedIso() {
        ActivityController<MainActivity> ctl = Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity a = ctl.get();
        LocaleHelper.setLanguage(a, LocaleHelper.LANG_EN);
        Legal.showDocByTitle(a, Palette.of(a), "社区版（CE 版）与共创者说明");

        Dialog dlg = ShadowDialog.getLatestDialog();
        String text = allText(dlg.getWindow().getDecorView());
        assertTrue("英文页最近更新应为 2026-12-03", text.contains("Last updated: 2026-12-03"));
        assertFalse("英文页不能残留 2026-11-20", text.contains("2026-11-20"));
        assertFalse("英文页不能残留 2026-11-21 更新", text.contains("updated on 2026-11-21"));
    }
}
