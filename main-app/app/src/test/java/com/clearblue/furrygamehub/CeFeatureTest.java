package com.clearblue.furrygamehub;

import static org.junit.Assert.assertTrue;

import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

 /** 1.1.0224 新入口的页面级自检：主页 CE 卡、关于页共创者与三个宣群、CE 简介页。 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class CeFeatureTest {

    private static int countText(View v, String text) {
        int n = 0;
        if (v instanceof TextView) {
            CharSequence s = ((TextView) v).getText();
            if (s != null && s.toString().contains(text)) n++;
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) n += countText(g.getChildAt(i), text);
        }
        return n;
    }

    @Test
    public void homeShowsCeCardAndAboutShowsCreatorsAndGroups() {
        ActivityController<MainActivity> ctl = Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity a = ctl.get();
        Palette p = Palette.of(a);
        LayoutCfg cfg = LayoutCfg.compute(a);

        View home = Pages.build(a, p, cfg, Pages.TAB_HOME, a);
        assertTrue("主页应有 CE 版入口", countText(home, "CE版") >= 1);
        assertTrue("主页应显示 CE 名称", countText(home, CeInfo.title(a)) >= 1);

        View about = Pages.build(a, p, cfg, Pages.TAB_ABOUT, a);
        assertTrue("关于页应有 CE 卡", countText(about, CeInfo.title(a)) >= 1);
        assertTrue("关于页应有共创者", countText(about, "共创者") >= 1);
        assertTrue("关于页应有 ClearBlue", countText(about, "ClearBlue") >= 1);
        assertTrue("关于页应有 Furrime", countText(about, "Furrime") >= 1);
        assertTrue("关于页应列出第一个宣群", countText(about, "死了活了活了死了") >= 1);
        assertTrue("关于页应列出第二个宣群", countText(about, "灰碳狼堡") >= 1);
        assertTrue("关于页应列出第三个宣群", countText(about, "兽屿少年") >= 1);
        assertTrue("宣群标题应保持原来的资源文案", countText(about, a.getString(R.string.about_group_title)) >= 1);
        assertTrue("三个群下方应有作者联系方式说明", countText(about, "想宣群，找作者") >= 1);

        boolean foundShou = false;
        for (DataStore.Software s : DataStore.get(a).software) {
            if ("兽频道".equals(s.name)) {
                foundShou = true;
                assertTrue("兽频道应带 fursuit.tv 链接", "https://fursuit.tv/".equals(s.link));
            }
        }
        assertTrue("软件清单应包含兽频道", foundShou);
    }

    @Test
    public void ceDetailPageShowsIntroAndLink() {
        Intent i = new Intent(RuntimeEnvironment.getApplication(), DetailActivity.class);
        i.putExtra(DetailActivity.EXTRA_TYPE, DetailActivity.TYPE_CE);
        i.putExtra(DetailActivity.EXTRA_INDEX, -1);
        i.putExtra(DetailActivity.EXTRA_TITLE, "CE版");
        ActivityController<DetailActivity> ctl = Robolectric.buildActivity(DetailActivity.class, i).setup();
        DetailActivity a = ctl.get();
        View root = a.findViewById(android.R.id.content);
        assertTrue("CE 简介页应有原文", countText(root, "CE版由Furrime反编译后制作而成") >= 1);
        assertTrue("CE 简介页应有地址", countText(root, CeInfo.DOMAIN) >= 1);
    }
}
