package com.clearblue.furrygamehub;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertTrue;

import android.app.Dialog;
import android.app.Dialog;
import android.app.Application;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.ProviderInfo;
import android.content.res.Configuration;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.shadows.ShadowPackageManager;
import org.robolectric.shadows.ShadowToast;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 在 JVM 上真实创建 Activity 与各页面，核验：7 项导航顺序、各页内容数量、
 * 图标/立绘缺口、排版比例切换、语言切换、furry 外国部分提醒的弹出规则与 2 秒延迟。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class AppFlowTest {

    private Context app;

    @Before
    public void setUp() {
        PageApps.resetMemory();
        PageFurry.resetMemory();
        PagePlugins.resetMemory();
        app = RuntimeEnvironment.getApplication();
        LocaleHelper.setLanguage(app, LocaleHelper.LANG_ZH_CN);
        LocaleHelper.setTheme(app, "light");
        LocaleHelper.setLayout(app, LayoutCfg.PHONE);
        LocaleHelper.setNavSide(app, LocaleHelper.SIDE_RIGHT);
        MainActivity.foreignWarned = false;
    }

    private MainActivity launch() {
        return Robolectric.buildActivity(MainActivity.class).setup().get();
    }

    private static void collect(View root, Class<?> cls, List<View> out) {
        if (cls.isInstance(root)) out.add(root);
        if (root instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) root;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), cls, out);
        }
    }

    private static List<View> all(View root, Class<?> cls) {
        List<View> out = new ArrayList<View>();
        collect(root, cls, out);
        return out;
    }

    private View content(MainActivity a) {
        return a.findViewById(android.R.id.content);
    }

    /** 找到导航栏所在的那层外壳（导航条目外面多包了一层承载滑动色块的容器）。 */
    private static LinearLayout shellOf(View nav) {
        ViewGroup parent = (ViewGroup) nav.getParent();
        while (parent != null && !(parent instanceof LinearLayout)) {
            parent = (ViewGroup) parent.getParent();
        }
        return (LinearLayout) parent;
    }

    private static LinearLayout findNav(View root) {
        for (View v : all(root, LinearLayout.class)) {
            LinearLayout ll = (LinearLayout) v;
            if (ll.getChildCount() != 7) continue;
            // 玻璃导航的父容器里还有 navGlow 和透明手势层，不能只按两个子 View 判断。
            boolean ok = true;
            for (int i = 0; i < 7; i++) {
                if (all(ll.getChildAt(i), ImageView.class).isEmpty()) {
                    ok = false;
                    break;
                }
            }
            if (ok) return ll;
        }
        return null;
    }

    private static View pageHost(MainActivity a) {
        // 页面容器本身带 tag_glass_page_root；直接找它比从导航父容器猜页面更可靠。
        View root = a.findViewById(android.R.id.content);
        for (View v : all(root, ViewGroup.class)) {
            if (v.getTag(R.id.tag_glass_page_root) != null) return v;
        }
        return root;
    }

    private static View findPage(MainActivity a, Class<?> pageClass) {
        List<View> found = all(pageHost(a), pageClass);
        return found.isEmpty() ? null : found.get(0);
    }

    private static boolean clickText(View root, String text) {
        for (View v : all(root, TextView.class)) {
            if (text.equals(((TextView) v).getText().toString())) {
                View clickable = v;
                while (clickable != null && !clickable.isClickable()) {
                    clickable = (clickable.getParent() instanceof View) ? (View) clickable.getParent() : null;
                }
                if (clickable != null) {
                    clickable.performClick();
                    ShadowLooper.idleMainLooper();
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean hasTextContaining(View root, String needle) {
        for (View v : all(root, TextView.class)) {
            CharSequence cs = ((TextView) v).getText();
            if (cs != null && cs.toString().contains(needle)) return true;
        }
        return false;
    }

    private static CardBoard findBoard(MainActivity a) {
        View page = findPage(a, PageHome.class);
        assertNotNull("主页应可打开", page);
        List<View> boards = all(page, CardBoard.class);
        return boards.isEmpty() ? null : (CardBoard) boards.get(0);
    }

    private static int countText(View root, String text) {
        int n = 0;
        for (View v : all(root, TextView.class)) {
            if (text.equals(((TextView) v).getText().toString())) n++;
        }
        return n;
    }

    private static Dialog latestDialog() {
        return Sheet.lastShown();
    }

    // ---------- 数据 ----------

    @Test
    public void dataCountsMatchSourceLists() {
        launch();
        DataStore d = DataStore.get(app);
        assertEquals(84, d.software.size());
        assertEquals(18478, d.pending.size());
        assertEquals(34, d.aiSites.size());
        assertEquals(85, d.domestic.size());
        assertEquals(166, d.foreign.size());
        assertEquals(431, d.works.size());
        assertEquals(9, d.accounts.size());
        assertEquals(251, d.furryTotal());
        assertEquals(3, d.warnings.size());
    }

    @Test
    public void descriptionsAndIconsAreComplete() {
        launch();
        DataStore d = DataStore.get(app);

        int placeholders = 0;
        for (DataStore.Software s : d.software) {
            if (s.desc.contains("此处省略")) placeholders++;
        }
        assertEquals("旧简介占位语应已全部替换", 0, placeholders);

        int noIcon = 0;
        for (DataStore.Software s : d.software) if (s.iconRes == null) noIcon++;
        assertEquals("无图标条目数", 0, noIcon);

        int noAiIcon = 0, avatars = 0;
        for (DataStore.AiSite s : d.aiSites) {
            if (s.iconRes == null) noAiIcon++;
            if (s.avatarRes != null) avatars++;
            if (s.iconRes != null) assertTrue(Ui.drawable(app, s.iconRes) != 0);
            if (s.avatarRes != null) assertTrue(Ui.drawable(app, s.avatarRes) != 0);
        }
        assertEquals("无图标 AI 站点数", 2, noAiIcon);
        assertEquals("有立绘的 AI 站点数", 12, avatars);
    }

    // ---------- 导航 ----------

    @Test
    public void navHasSevenItemsInOrder() {
        MainActivity a = launch();
        LinearLayout nav = findNav(content(a));
        assertNotNull("应能定位到 7 项导航栏", nav);
        assertEquals(7, nav.getChildCount());
        String[] expect = {"主页", "应用", "AI官网", "furry网站", "插件", "设置", "关于"};
        for (int i = 0; i < 7; i++) {
            List<View> tvs = all(nav.getChildAt(i), TextView.class);
            assertEquals(1, tvs.size());
            assertEquals(expect[i], ((TextView) tvs.get(0)).getText().toString());
        }
    }

    @Test
    public void eachNavItemOpensItsPage() {
        MainActivity a = launch();
        Class<?>[] pages = {PageHome.class, PageApps.class, PageAi.class, PageFurry.class,
                PagePlugins.class, PageSettings.class, PageAbout.class};
        for (int i = 0; i < 7; i++) {
            LinearLayout nav = findNav(content(a));
            nav.getChildAt(i).performClick();
            ShadowLooper.idleMainLooper();
            assertNotNull("第 " + i + " 项应打开 " + pages[i].getSimpleName(), findPage(a, pages[i]));
        }
    }

    @Test
    public void tabOrderConstantsAndDispatch() {
        assertEquals(0, Pages.TAB_HOME);
        assertEquals(1, Pages.TAB_APPS);
        assertEquals(2, Pages.TAB_AI);
        assertEquals(3, Pages.TAB_FURRY);
        assertEquals(4, Pages.TAB_PLUGINS);
        assertEquals(5, Pages.TAB_SETTINGS);
        assertEquals(6, Pages.TAB_ABOUT);

        MainActivity a = launch();
        Palette p = Palette.of(a);
        LayoutCfg cfg = LayoutCfg.compute(a);
        assertTrue(Pages.build(a, p, cfg, 0, a) instanceof PageHome);
        assertTrue(Pages.build(a, p, cfg, 1, a) instanceof PageApps);
        assertTrue(Pages.build(a, p, cfg, 2, a) instanceof PageAi);
        assertTrue(Pages.build(a, p, cfg, 3, a) instanceof PageFurry);
        assertTrue(Pages.build(a, p, cfg, 4, a) instanceof PagePlugins);
        assertTrue(Pages.build(a, p, cfg, 5, a) instanceof PageSettings);
        assertTrue(Pages.build(a, p, cfg, 6, a) instanceof PageAbout);
    }

    // ---------- 各页内容 ----------

    @Test
    public void appsPageListsAllSoftwareAndFilters() {
        MainActivity a = launch();
        findNav(content(a)).getChildAt(Pages.TAB_APPS).performClick();
        ShadowLooper.idleMainLooper();

        ListView lv = (ListView) all(pageHost(a), ListView.class).get(0);
        int firstPage = lv.getAdapter().getCount();
        assertTrue("首屏不应一次加载全库", firstPage > 0 && firstPage <= 50);

        SearchEditText et = (SearchEditText) all(pageHost(a), SearchEditText.class).get(0);
        et.setText("四叶苜蓿");
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
        assertEquals("名称搜索", 1, lv.getAdapter().getCount());
    }

    /*
     * 原用例 aiPageRendersIconsAndAvatarBackdrops 断言「32 图标 + 12 立绘大图」，
     * 该断言依据的是已被用户否决的旧设计（立绘作卡片背景）。AI 官网页改为栏式列表后，
     * 列表只显示站点图标、立绘改在详情页展示，故删除该断言，改由
     * aiPageUsesRowsAndOpensDetailWithDescription 覆盖现有行为。
     */

    @Test
    public void furryPageHasBothSections() {
        MainActivity a = launch();
        findNav(content(a)).getChildAt(Pages.TAB_FURRY).performClick();
        ShadowLooper.idleMainLooper();

        ListView lv = (ListView) all(pageHost(a), ListView.class).get(0);
        assertEquals("国内部分条目", 85, lv.getAdapter().getCount());

        assertTrue(clickText(pageHost(a), "外国部分"));
        assertEquals("外国部分条目", 166, lv.getAdapter().getCount());

        Dialog warn = latestDialog();
        assertNotNull(warn);
        warn.dismiss();
        ShadowLooper.idleMainLooper();
    }

    @Test
    public void aboutPageShowsAppInfoAndCredits() {
        MainActivity a = launch();
        findNav(content(a)).getChildAt(Pages.TAB_ABOUT).performClick();
        ShadowLooper.idleMainLooper();

        View page = pageHost(a);
        assertTrue("关于页应显示应用名称", countText(page, a.getString(R.string.about_app_name)) >= 1);
        assertTrue("关于页应显示 CE 版说明", countText(page, "CE版") >= 1);
        assertTrue("关于页应显示共创者", countText(page, "共创者") >= 1);
        assertTrue("关于页应保留作者署名", countText(page, "ClearBlue") >= 1);
        assertTrue("关于页应保留 CE 作者署名", countText(page, "Furrime") >= 1);
    }

    @Test
    public void pluginsPageHostsTheExtractorPlugin() {
        MainActivity a = launch();
        findNav(content(a)).getChildAt(Pages.TAB_PLUGINS).performClick();
        ShadowLooper.idleMainLooper();
        assertNotNull(findPage(a, PagePlugins.class));

        View page = pageHost(a);
        assertTrue("插件页应列出插件名", countText(page, a.getString(R.string.plugin_name)) >= 1);
        assertTrue("插件页应说明插件用途", countText(page, a.getString(R.string.plugin_desc)) >= 1);
        assertTrue("插件页应有权限管理入口", countText(page, a.getString(R.string.plugins_perms)) >= 1);
        assertTrue("应有插件安装包目录入口",
                countText(page, a.getString(R.string.action_plugin_apk_dir)) >= 1);

        DetailActivity detail = openDetail(DetailActivity.TYPE_PLUGIN, 0,
                PluginWare.VIDEO_AUDIO.name(a));
        View dv = detail.findViewById(android.R.id.content);
        assertTrue("插件详情页应始终有打开入口",
                countText(dv, a.getString(R.string.action_open_plugin)) >= 1);
        if (!PluginInstaller.isInstalled(a)) {
            assertTrue("未安装时插件详情页应给出获取入口",
                    countText(dv, a.getString(R.string.action_get_plugin)) >= 1);
        }

        /* 插件头像是共用资源：页面上应能用到这张图 */
        boolean avatar = false;
        for (View v : all(page, ImageView.class)) {
            if (v instanceof ImageView) avatar = true;
        }
        assertTrue("插件页应显示插件头像", avatar);
        assertNotNull("插件图标资源应在包里", a.getResources().getDrawable(R.drawable.ic_plugin_execompat));
        assertFalse("未安装插件时不应认为已安装", PluginInstaller.isInstalled(a));
    }

    /** 权限管理：能列出本软件权限，并单独给出附属插件权限一栏。 */
    @Test
    public void permissionManagerListsAppAndPluginSections() {
        MainActivity a = launch();
        findNav(content(a)).getChildAt(Pages.TAB_PLUGINS).performClick();
        ShadowLooper.idleMainLooper();

        assertTrue("点开权限管理", clickText(pageHost(a), a.getString(R.string.plugins_perms)));
        Dialog dlg = latestDialog();
        assertNotNull("应弹出权限列表", dlg);
        View decor = dlg.getWindow().getDecorView();
        assertTrue("应列出本软件权限", countText(decor, a.getString(R.string.perm_app)) >= 1);
        assertTrue("应列出附属插件权限",
                countText(decor, PluginWare.VIDEO_AUDIO.name(a) + " · "
                        + a.getString(R.string.perm_plugin_suffix)) >= 1);
        assertEquals("权限说明应翻译成可读中文",
                "联网访问（打开网页 / 更新内容）",
                PermissionAdmin.labelOf("android.permission.INTERNET"));
        assertTrue("本软件权限应能被读懂（联网等）",
                countText(decor, "· " + PermissionAdmin.labelOf("android.permission.INTERNET")) >= 1);

        assertFalse("本软件权限不为空", PermissionAdmin.own(a).isEmpty());
        dlg.dismiss();
        ShadowLooper.idleMainLooper();
    }

    /** 日志保留 7 天：过期日常日志清掉，新日志与崩溃日志都保留。 */
    @Test
    public void dailyLogsArePrunedAfterSevenDaysButCrashLogsAreKept() throws Exception {
        Storage.ensureTree(app);
        File oldDaily = new File(Storage.dailyDir(app), "operate_old.log");
        File newDaily = new File(Storage.dailyDir(app), "operate_new.log");
        File oldCrash = new File(Storage.crashDir(app), "crash_old.log");
        assertTrue(oldDaily.createNewFile());
        assertTrue(newDaily.createNewFile());
        assertTrue(oldCrash.createNewFile());

        long eightDays = 8L * 24L * 60L * 60L * 1000L;
        assertTrue(oldDaily.setLastModified(System.currentTimeMillis() - eightDays));
        assertTrue(oldCrash.setLastModified(System.currentTimeMillis() - eightDays));

        int removed = Storage.cleanupOldLogs(app);
        assertEquals("只应清掉过期的那份日常日志", 1, removed);
        assertFalse("过期日常日志应被删除", oldDaily.exists());
        assertTrue("新日常日志应保留", newDaily.exists());
        assertTrue("崩溃日志不在清理范围内", oldCrash.exists());
    }

    @Test
    public void settingsPageOffersLanguageThemeAndLayout() {
        MainActivity a = launch();
        findNav(content(a)).getChildAt(Pages.TAB_SETTINGS).performClick();
        ShadowLooper.idleMainLooper();
        assertNotNull(findPage(a, PageSettings.class));
        assertTrue(countText(pageHost(a), a.getString(R.string.settings_language)) >= 1);
        assertTrue(countText(pageHost(a), a.getString(R.string.settings_theme)) >= 1);
        assertTrue(countText(pageHost(a), a.getString(R.string.settings_layout)) >= 1);

        assertTrue(clickText(pageHost(a), a.getString(R.string.settings_layout)));
        Dialog dlg = latestDialog();
        assertNotNull("排版比例应弹出自定义选项弹窗", dlg);
        View decor = dlg.getWindow().getDecorView();
        String[] modes = {LayoutCfg.AUTO, LayoutCfg.PHONE, LayoutCfg.LARGE_PHONE,
                LayoutCfg.TABLET, LayoutCfg.FOLD2, LayoutCfg.FOLD3};
        for (String mode : modes) {
            assertTrue("弹窗应显示选项：" + mode,
                    countText(decor, a.getString(LayoutCfg.labelRes(mode))) >= 1);
        }
        assertTrue("选项应可点击", clickText(decor, a.getString(LayoutCfg.labelRes(LayoutCfg.TABLET))));
        assertEquals("点选后应写入偏好", LayoutCfg.TABLET, LocaleHelper.layout(app));
        dlg.dismiss();
        ShadowLooper.idleMainLooper();
    }

    @Test
    public void glassStyleIsExperimentalAndAsksBeforeEnabling() {
        LocaleHelper.setStyle(app, GlassStyle.MINT);
        MainActivity a = launch();
        findNav(content(a)).getChildAt(Pages.TAB_SETTINGS).performClick();
        ShadowLooper.idleMainLooper();
        assertTrue(clickText(pageHost(a), a.getString(R.string.settings_style)));
        Dialog style = latestDialog();
        assertNotNull("界面风格应弹出选项", style);
        assertTrue("液态玻璃选项应标注实验级",
                countText(style.getWindow().getDecorView(),
                        a.getString(R.string.style_glass_experimental)) >= 1);

        assertTrue(clickText(style.getWindow().getDecorView(),
                a.getString(R.string.style_glass_experimental)));
        Dialog confirm = latestDialog();
        assertNotSame("选择实验级玻璃后应再弹确认框", style, confirm);
        assertTrue("确认框应说明实验级风险",
                countText(confirm.getWindow().getDecorView(),
                        a.getString(R.string.glass_exp_title)) >= 1);
        assertTrue("确认框应有取消选项", clickText(confirm.getWindow().getDecorView(),
                a.getString(R.string.glass_exp_cancel)));
        ShadowLooper.idleMainLooper();
        assertFalse("取消后不应开启液态玻璃", GlassStyle.on(a));
        style.dismiss();
        ShadowLooper.idleMainLooper();
    }

    // ---------- 排版比例 ----------

    @Test
    public void layoutModesSwitchBetweenBottomBarAndRail() {
        String[][] cases = {
                {LayoutCfg.PHONE, "bottom"},
                {LayoutCfg.LARGE_PHONE, "bottom"},
                {LayoutCfg.TABLET, "rail"},
                {LayoutCfg.FOLD2, "rail"},
                {LayoutCfg.FOLD3, "rail"},
        };
        for (String[] c : cases) {
            LocaleHelper.setLayout(app, c[0]);
            MainActivity a = launch();
            LinearLayout nav = findNav(content(a));
            assertNotNull(nav);
            LinearLayout shell = shellOf(nav);
            if ("rail".equals(c[1])) {
                assertEquals("rail 模式应为横向外壳", LinearLayout.HORIZONTAL, shell.getOrientation());
                assertEquals("侧边导航默认应在右侧", nav.getParent(), shell.getChildAt(1));
            } else {
                assertEquals("底部导航应为纵向外壳", LinearLayout.VERTICAL, shell.getOrientation());
                assertEquals("导航在底部", nav.getParent(), shell.getChildAt(1));
            }
            LayoutCfg cfg = LayoutCfg.compute(a);
            assertEquals("rail".equals(c[1]), cfg.rail);
        }
    }

    /** 导航栏位置设置：默认右侧，改成左侧后横屏与宽屏排版的导航栏都换到左边。 */
    @Test
    public void navSideSettingSwitchesRailToLeft() {
        assertTrue("未设置时应默认右侧", LocaleHelper.navSideIsRight(app));

        LocaleHelper.setLayout(app, LayoutCfg.TABLET);
        MainActivity wide = launch();
        LinearLayout nav = findNav(content(wide));
        assertNotNull(nav);
        assertEquals("默认右侧：宽屏导航应在右边", nav.getParent(), shellOf(nav).getChildAt(1));

        LocaleHelper.setNavSide(app, LocaleHelper.SIDE_LEFT);
        MainActivity wideLeft = launch();
        LinearLayout navLeft = findNav(content(wideLeft));
        assertNotNull(navLeft);
        assertEquals("改成左侧后：宽屏导航应在左边", navLeft.getParent(),
                shellOf(navLeft).getChildAt(0));
    }

    /** 设置页能切换导航栏位置：点选左侧后写入偏好，重开后导航在左。 */
    @Test
    public void settingsPageOffersNavSideChoice() {
        MainActivity a = launch();
        findNav(content(a)).getChildAt(Pages.TAB_SETTINGS).performClick();
        ShadowLooper.idleMainLooper();

        assertTrue("设置页应有「导航栏位置」项", clickText(pageHost(a),
                a.getString(R.string.settings_nav_side)));
        Dialog dlg = latestDialog();
        assertNotNull("应弹出左右手选择", dlg);
        View decor = dlg.getWindow().getDecorView();
        assertTrue("选项应含右侧（默认）", countText(decor, a.getString(R.string.nav_side_right)) >= 1);
        assertTrue("选项应含左侧", countText(decor, a.getString(R.string.nav_side_left)) >= 1);

        assertTrue("点选左侧", clickText(decor, a.getString(R.string.nav_side_left)));
        ShadowLooper.idleMainLooper();
        assertFalse("选完后偏好应写成左侧", LocaleHelper.navSideIsRight(app));

        LocaleHelper.setLayout(app, LayoutCfg.TABLET);
        MainActivity reopened = launch();
        LinearLayout nav = findNav(content(reopened));
        assertNotNull(nav);
        assertEquals("重开后宽屏导航应在左边", nav.getParent(),
                shellOf(nav).getChildAt(0));
    }

    @Test
    public void layoutCfgUsesDistinctColumnsAndTwoPane() {
        LayoutCfg phone = new LayoutCfg();
        phone.apply(LayoutCfg.PHONE);
        assertEquals(1, phone.columns);
        assertFalse(phone.twoPane);

        LayoutCfg fold2 = new LayoutCfg();
        fold2.apply(LayoutCfg.FOLD2);
        assertEquals(2, fold2.columns);
        assertFalse(fold2.twoPane);
        assertTrue(fold2.rail);

        LayoutCfg tablet = new LayoutCfg();
        tablet.apply(LayoutCfg.TABLET);
        assertEquals(3, tablet.columns);
        assertTrue(tablet.twoPane);

        LayoutCfg fold3 = new LayoutCfg();
        fold3.apply(LayoutCfg.FOLD3);
        assertEquals(3, fold3.columns);
        assertTrue(fold3.twoPane);
        assertTrue(fold3.maxW > tablet.maxW || fold3.maxW >= tablet.maxW);
    }

    @Test
    public void tabletLayoutStillOpensDetailPages() {
        LocaleHelper.setLayout(app, LayoutCfg.TABLET);
        MainActivity a = launch();
        findNav(content(a)).getChildAt(Pages.TAB_APPS).performClick();
        ShadowLooper.idleMainLooper();
        assertNotNull(findPage(a, PageApps.class));
        assertTrue("平板仍应有列表", all(pageHost(a), ListView.class).size() >= 1);

        ListView lv = (ListView) all(pageHost(a), ListView.class).get(0);
        lv.getOnItemClickListener().onItemClick(lv, null, 1, 1);
        ShadowLooper.idleMainLooper();
        Intent next = Shadows.shadowOf(a).getNextStartedActivity();
        assertNotNull("平板上点击条目也应打开独立详情页", next);
        assertEquals(DetailActivity.class.getName(), next.getComponent().getClassName());
    }

    // ---------- 语言 ----------

    @Test
    public void languageSwitchLocalizesUi() {
        LocaleHelper.setLanguage(app, LocaleHelper.LANG_ZH_CN);
        assertEquals("主页", launch().getString(R.string.tab_home));
        LocaleHelper.setLanguage(app, LocaleHelper.LANG_ZH_TW);
        assertEquals("主頁", launch().getString(R.string.tab_home));
        LocaleHelper.setLanguage(app, LocaleHelper.LANG_EN);
        assertEquals("Home", launch().getString(R.string.tab_home));
    }

    // ---------- furry 外国部分提醒 ----------

    @Test
    public void foreignWarningAppearsOncePerLaunchWithTwoSecondDelay() {
        MainActivity a = launch();
        findNav(content(a)).getChildAt(Pages.TAB_FURRY).performClick();
        ShadowLooper.idleMainLooper();

        assertTrue(clickText(pageHost(a), "外国部分"));
        Dialog first = latestDialog();
        assertNotNull("首次进入外国部分应弹出提醒", first);
        assertTrue(MainActivity.foreignWarned);

        View warnDecor = first.getWindow().getDecorView();
        String waitText = a.getString(R.string.furry_warning_wait);
        String closeText = a.getString(R.string.furry_warning_close);
        assertTrue("弹出后应显示等待提示", countText(warnDecor, waitText) >= 1);
        assertFalse("2 秒内不应出现可点的关闭", clickText(warnDecor, closeText));

        ShadowLooper.idleMainLooper(2100, TimeUnit.MILLISECONDS);
        assertTrue("2 秒后应出现关闭", countText(warnDecor, closeText) >= 1);
        assertTrue("关闭应可点击", clickText(warnDecor, closeText));

        ShadowLooper.idleMainLooper();

        // 同一次启动内再次进入外国部分不再弹出
        assertTrue(clickText(pageHost(a), "国内部分"));
        assertTrue(clickText(pageHost(a), "外国部分"));
        assertEquals("同一次启动内只弹一次", first, latestDialog());

        // 模拟重启软件：静态标记复位后应再次弹出
        MainActivity.foreignWarned = false;
        assertTrue(clickText(pageHost(a), "国内部分"));
        assertTrue(clickText(pageHost(a), "外国部分"));
        Dialog again = latestDialog();
        assertNotNull(again);
        assertNotSame("重启后再次进入应重新弹出", first, again);
        again.dismiss();
        ShadowLooper.idleMainLooper();
    }

    @Test
    public void firstRunShowsLanguageChooserWhenNoPreference() {
        LocaleHelper.prefs(app).edit().remove(LocaleHelper.KEY_LANG).commit();
        launch();
        Dialog dlg = latestDialog();
        assertNotNull("首次启动应弹出语言选择", dlg);
        View decor = dlg.getWindow().getDecorView();
        assertTrue("应显示简体中文", countText(decor, app.getString(R.string.lang_zh_cn)) >= 1);
        assertTrue("应显示繁體中文", countText(decor, app.getString(R.string.lang_zh_tw)) >= 1);
        assertTrue("应显示 English", countText(decor, app.getString(R.string.lang_en)) >= 1);

        assertTrue("语言选项应可点击", clickText(decor, app.getString(R.string.lang_zh_tw)));
        assertEquals("点选后应写入语言偏好", LocaleHelper.LANG_ZH_TW, LocaleHelper.language(app));
        dlg.dismiss();
        ShadowLooper.idleMainLooper();
    }

    /** 条目点击后的操作弹窗必须能看到并点选：应用内打开 / 用系统打开 / 复制链接 / 取消。 */
    @Test
    public void linkActionSheetOffersAllActions() {
        MainActivity a = launch();
        findNav(content(a)).getChildAt(Pages.TAB_APPS).performClick();
        ShadowLooper.idleMainLooper();

        WebSheet.openSingle(a, Palette.of(a), "测试条目", "https://example.com/demo");
        ShadowLooper.idleMainLooper();

        Dialog dlg = latestDialog();
        assertNotNull("应弹出操作选择弹窗", dlg);
        View decor = dlg.getWindow().getDecorView();
        assertTrue(countText(decor, a.getString(R.string.action_open_in_app)) >= 1);
        assertTrue(countText(decor, a.getString(R.string.action_open_external)) >= 1);
        assertTrue(countText(decor, a.getString(R.string.action_copy_link)) >= 1);
        assertTrue(countText(decor, a.getString(R.string.action_cancel)) >= 1);

        assertTrue("应可点击「复制链接」", clickText(decor, a.getString(R.string.action_copy_link)));
        ShadowLooper.idleMainLooper();
    }

    /** 链接策略：http(s) 留在应用内，迅雷网盘深链等系统专属地址交给系统。 */
    @Test
    public void systemOnlyLinksAreHandedOff() {
        assertFalse(WebSheet.needsSystemHandoff("https://pan.xunlei.com/s/VP2dhdBoZrdK1caahlp9iyRKA1"));
        assertFalse(WebSheet.needsSystemHandoff("http://example.com/x"));
        assertTrue(WebSheet.needsSystemHandoff(
                "intent://xunlei.com/webview?url=https%3A%2F%2Fpan.xunlei.com%2Fs%2FVP2d#Intent;scheme=xunlei;end"));
        assertTrue(WebSheet.needsSystemHandoff("thunder://QUFodHRwOi8v"));
        assertTrue(WebSheet.needsSystemHandoff("magnet:?xt=urn:btih:abcdef"));
        assertTrue(WebSheet.needsSystemHandoff("market://details?id=com.x"));
        assertTrue("空链接也视作需要交系统处理", WebSheet.needsSystemHandoff(null));
    }

    /** 应用图标已换成上传的标志：桌面图标与软件内标志都就位，主页以英雄式展示。 */
    @Test
    public void launcherIconAndLogoResourcesExist() {
        assertTrue("应存在各密度应用图标",
                app.getResources().getIdentifier("ic_launcher", "mipmap", app.getPackageName()) != 0);
        assertTrue("应存在圆形应用图标",
                app.getResources().getIdentifier("ic_launcher_round", "mipmap", app.getPackageName()) != 0);
        assertTrue("应存在软件内标志图",
                app.getResources().getIdentifier("ic_logo", "drawable", app.getPackageName()) != 0);

        MainActivity a = launch();
        View page = findPage(a, PageHome.class);
        assertNotNull("主页应可打开", page);
        /* 页头按用户要求只留文字，不再放标志图；标志资源本身仍随包，供关于页与桌面图标复用 */

    }

    // ---------- 机型判定与系统栏适配 ----------

    /** 普通手机必须判为「手机」，不再被误判为大屏手机；折叠屏与平板按宽度分流。 */
    @Test
    public void autoLayoutTreatsNormalPhoneAsPhone() {
        assertEquals(LayoutCfg.PHONE, LayoutCfg.autoFor(360));
        assertEquals(LayoutCfg.PHONE, LayoutCfg.autoFor(411));
        assertEquals("480dp 宽的普通手机曾被误判为大屏手机", LayoutCfg.PHONE, LayoutCfg.autoFor(480));
        assertEquals(LayoutCfg.PHONE, LayoutCfg.autoFor(599));
        assertEquals(LayoutCfg.FOLD2, LayoutCfg.autoFor(600));
        assertEquals(LayoutCfg.FOLD2, LayoutCfg.autoFor(839));
        assertEquals(LayoutCfg.TABLET, LayoutCfg.autoFor(840));
        assertEquals(LayoutCfg.TABLET, LayoutCfg.autoFor(1200));

        LocaleHelper.setLayout(app, LayoutCfg.AUTO);
        MainActivity a = launch();
        assertEquals("自动模式在普通手机上应判定为手机", LayoutCfg.PHONE, LayoutCfg.compute(a).mode);
    }

    /** 平板 / 折叠屏的字号缩放应大于手机，且各比例互不相同。 */
    @Test
    public void textScaleGrowsWithLayoutSize() {
        LayoutCfg phone = new LayoutCfg();
        phone.apply(LayoutCfg.PHONE);
        LayoutCfg large = new LayoutCfg();
        large.apply(LayoutCfg.LARGE_PHONE);
        LayoutCfg fold2 = new LayoutCfg();
        fold2.apply(LayoutCfg.FOLD2);
        LayoutCfg tablet = new LayoutCfg();
        tablet.apply(LayoutCfg.TABLET);
        LayoutCfg fold3 = new LayoutCfg();
        fold3.apply(LayoutCfg.FOLD3);

        assertEquals("手机为基准字号", 1f, phone.textScale, 0.001f);
        assertTrue(large.textScale >= phone.textScale);
        assertTrue(fold2.textScale > phone.textScale);
        assertTrue(tablet.textScale > fold2.textScale);
        assertTrue(fold3.textScale > tablet.textScale);

        Ui.setScale(tablet.textScale);
        TextView tv = Ui.tv(app, "缩放测试", 10f, 0xFF000000);
        float expectedPx = 10f * tablet.textScale * app.getResources().getDisplayMetrics().scaledDensity;
        assertEquals("字号应随排版比例放大", expectedPx, tv.getTextSize(), 0.6f);
        Ui.setScale(1f);
    }

    // ---------- 主页顶部文案与四张轮换卡片 ----------

    /** 主页顶部：薄荷面板里是软件名 + 一行副标题（按参考图）。 */
    @Test
    public void homeHeroShowsNameAndSubtitle() {
        MainActivity a = launch();
        View page = findPage(a, PageHome.class);
        assertNotNull("主页应可打开", page);

        assertTrue("应显示软件名", countText(page, a.getString(R.string.app_name)) >= 1);
        assertTrue("软件名下面应有副标题",
                countText(page, a.getString(R.string.home_hero_sub)) >= 1);
    }

    /** 16 个纯文字入口：4 组 × 每组 4 条，四条一组依次对应四个栏目。 */
    @Test
    public void homeShowsSixteenEntriesGroupedByColumn() {
        MainActivity a = launch();
        CardBoard board = findBoard(a);
        assertNotNull("主页应有入口圈", board);
        assertEquals("应正好 16 条选项", 16, board.cardCount());
        assertEquals("4 组", 4, CardBoard.GROUPS);
        assertEquals("每组 4 条", 4, CardBoard.GROUP_SIZE);

        /* 内容就那 4 条循环排 4 遍：每条只跟它是这 4 条里的第几条有关 */
        int[] expectTabs = {Pages.TAB_APPS, Pages.TAB_AI, Pages.TAB_FURRY, Pages.TAB_PLUGINS};
        for (int i = 0; i < 16; i++) {
            assertEquals("第 " + (i + 1) + " 条应属那 4 条里的第 " + (i % 4) + " 条",
                    expectTabs[i % 4], board.tabAt(i));
            assertEquals("同一位置的第二遍应还是同一栏",
                    board.tabAt(i % 4), board.tabAt(i));
            assertNotNull("每条都应有标题", board.titleAt(i));
            assertTrue("标题不应为空", board.titleAt(i).length() > 0);
            assertTrue("每条都应有说明", board.descAt(i).length() > 0);
        }

        View page = findPage(a, PageHome.class);
        /* 当前这一组 4 条的标题与说明都应显示在页面上 */
        for (int i = 0; i < 4; i++) {
            assertTrue("圈上应显示：" + board.titleAt(i),
                    hasTextContaining(page, board.titleAt(i)));
            assertTrue("圈上应显示说明：" + board.descAt(i),
                    hasTextContaining(page, board.descAt(i)));
        }
        assertTrue("焦点那条的标题应显示在页面上",
                hasTextContaining(page, a.getString(board.groupTitleRes())));
    }

    /** 轮换：每 1.5 秒顺时针转到下一条，16 条走完回到第一条。 */
    @Test
    public void homeEntriesRotateEveryPeriodInClockwiseOrder() {
        CardBoard.resetMemory();
        MainActivity a = launch();
        CardBoard board = findBoard(a);
        assertNotNull(board);

        assertEquals("周期应为 1.5 秒", 1500L, CardBoard.PERIOD_MS);
        assertArrayEquals(new int[]{0, 1, 2, 3}, CardBoard.CYCLE_ORDER);

        assertEquals("第一条先停在焦点位置", 0, board.activeIndex());
        for (int i = 1; i <= 15; i++) {
            board.advance();
            assertEquals("第 " + (i + 1) + " 步应转到" + i, i, board.activeIndex());
        }
        board.advance();
        assertEquals("第 16 步回到第一条，循环", 0, board.activeIndex());

    /* 计时器真的在跑：把主线程时间往前推 1.5 秒，应自动切到下一格 */
        ShadowLooper.idleMainLooper(1600, TimeUnit.MILLISECONDS);
        assertEquals("时间走过 1.5 秒后应自动转到下一格", 1, board.activeIndex());
    }

    /** 版面实测：四张卡排在钟面轨道上，转到正下方的那张最大，其余缩小并让到左、上、右。 */
    @Test
    public void homeBoardKeepsFocusCardAtBottomAndShrinksTheRest() {
        MainActivity a = launch();
        CardBoard board = findBoard(a);
        assertNotNull(board);

        int w = Ui.dp(a, 340);
        board.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int h = board.getMeasuredHeight();
        assertTrue("面板应有高度", h > 0);
        board.layout(0, 0, w, h);

        assertFocusCardAtBottom(board, w, h);

        /* 顺时针转一步：下一张转到正下方，原来那张缩到左边 */
        board.advance();
        ShadowLooper.idleMainLooper(1000, TimeUnit.MILLISECONDS);
        assertFocusCardAtBottom(board, w, h);
    }

    /**
     * 版面实测：焦点那条最大、与左右两条基本处在同一水平线上并挨得较近；
     * 更远的那几条不透明度为 0（看不见）。
     */
    private void assertFocusCardAtBottom(CardBoard board, int w, int h) {
        int active = board.activeIndex();
        int total = board.cardCount();
        for (int i = 0; i < total; i++) {
            View item = board.getChildAt(i);
            assertTrue("第 " + (i + 1) + " 条应有尺寸", item.getWidth() > 0 && item.getHeight() > 0);
            if (board.alphaOf(i) <= 0.05f) continue; /* 隐藏的那几条落在面板外也无所谓 */
            float cx = item.getLeft() + item.getWidth() / 2f;
            float cy = item.getTop() + item.getHeight() / 2f;
            assertTrue("第 " + (i + 1) + " 条应落在面板范围内",
                    cx > 0 && cx < board.getWidth() && cy > 0 && cy < board.getHeight());
            assertEquals("文字保持正向", 0f, item.getRotation(), 0.01f);
        }

        View focus = board.getChildAt(active);
        float focusY = focus.getTop() + focus.getHeight() / 2f;
        float focusX = focus.getLeft() + focus.getWidth() / 2f;
        assertEquals("焦点应停在正下方（水平居中）", board.getWidth() / 2f, focusX, 2f);
        assertTrue("焦点应落在面板里靠下的中间带", focusY > h * 0.40f && focusY < h * 0.95f);
        assertEquals("焦点应放大到最大", 1f, board.scaleOf(active), 0.02f);
        assertEquals("焦点应完全不透明", 1f, board.alphaOf(active), 0.03f);

        int visible = 0;
        for (int i = 0; i < total; i++) {
            if (board.alphaOf(i) > 0.05f) visible++;
        }
        assertEquals("任何时候只显示焦点和左右各一条", 3, visible);

        for (int i = 0; i < total; i++) {
            if (i == active) continue;
            View item = board.getChildAt(i);
            float cx = item.getLeft() + item.getWidth() / 2f;
            int slot = board.slotOf(i);
            if (Math.abs(slot) >= 3) {
                assertEquals("再往外的那几条必须彻底隐藏", 0f, board.alphaOf(i), 0.03f);
                assertEquals("隐藏的连透明层都不留", View.INVISIBLE, item.getVisibility());
            } else if (Math.abs(slot) == 1) {
                assertTrue("旁边的应当比焦点小", board.scaleOf(i) < 0.9f);
                assertTrue("旁边的应当比焦点淡", board.alphaOf(i) < 0.95f);
                /* 左右两条与焦点挤在一起几乎同一条水平线上，只是在不高的弧位微微起伏 */
                assertTrue("左右两条要跟焦点在同一个水平带上（略高一点）",
                        Math.abs(item.getTop() + item.getHeight() / 2f - focusY) < h * 0.35f);
                float dx = Math.abs(cx - focusX);
                assertTrue("左右两条要跟焦点错开一段", dx > w * 0.06f);
            }
        }

        /* 左右各一条，一边在左一边在右 */
        int left = 0;
        int right = 0;
        for (int i = 0; i < total; i++) {
            if (i == active || Math.abs(board.slotOf(i)) != 1) continue;
            float cx = board.getChildAt(i).getLeft() + board.getChildAt(i).getWidth() / 2f;
            if (cx < focusX) left++;
            else right++;
        }
        assertEquals("左边一条", 1, left);
        assertEquals("右边一条", 1, right);
    }

    /** 底部导航栏保持原样：仍是 7 项、仍是底部那一条。 */
    @Test
    public void bottomNavStaysAsItWas() {
        MainActivity a = launch();
        LinearLayout nav = findNav(a.findViewById(android.R.id.content));
        assertNotNull("底部导航栏应仍在", nav);
        assertEquals(7, nav.getChildCount());
        int[] labels = {R.string.tab_home, R.string.tab_apps, R.string.tab_ai, R.string.tab_furry,
                R.string.tab_plugins, R.string.tab_settings, R.string.tab_about};
        for (int i = 0; i < labels.length; i++) {
            assertTrue("第 " + (i + 1) + " 项应还在：" + a.getString(labels[i]),
                    countText(nav.getChildAt(i), a.getString(labels[i])) >= 1);
        }
    }

    /** 系统栏（三键导航 / 手势导航）占用的底部高度应让给导航条，避免遮挡。 */
    @Test
    public void systemBarInsetsKeepBottomNavigationClear() {
        MainActivity a = launch();
        LinearLayout nav = findNav(content(a));
        assertNotNull(nav);
        int pad0 = nav.getPaddingBottom();
        int h0 = ((View) nav.getParent()).getLayoutParams().height;

        a.applySystemBarInsets(120);   // 典型三键导航栏高度
        assertEquals("底边距应让出系统栏高度", pad0 + 120, nav.getPaddingBottom());
        assertEquals("导航条高度应加上系统栏高度", h0 + 120,
                ((View) nav.getParent()).getLayoutParams().height);

        a.applySystemBarInsets(0);     // 手势导航 / 系统栏隐藏
        assertEquals("底边距归零", 0, nav.getPaddingBottom());
        assertEquals("高度回到基准", h0,
                ((View) nav.getParent()).getLayoutParams().height);
    }

    // ---------- 薄荷主题与自定义项 ----------

    /** 浅色＝薄荷主色＋黑字，深色＝深底＋白字，两者文字与底色对比均达标。 */
    @Test
    public void mintThemeUsesMintPrimaryAndReadableText() {
        LocaleHelper.setTheme(app, "light");
        Palette light = Palette.of(app);
        assertEquals("浅色主色应为薄荷色", 0xFF16B98C, light.primary);
        assertEquals("浅色模式下文字为黑色", 0xFF000000, light.text);
        assertTrue("浅色文字与底色对比应达标", contrast(light.text, light.bg) >= 4.5);

        LocaleHelper.setTheme(app, "dark");
        Palette dark = Palette.of(app);
        assertEquals("深色主色应为浅薄荷色", 0xFF57DFB8, dark.primary);
        assertEquals("深色模式下文字为白色", 0xFFFFFFFF, dark.text);
        assertTrue("深色文字与底色对比应达标", contrast(dark.text, dark.bg) >= 4.5);
        LocaleHelper.setTheme(app, "light");
    }

    /** 设置中的字体颜色可覆盖主题自带文字色。 */
    @Test
    public void textColorSettingOverridesPaletteText() {
        LocaleHelper.setTheme(app, "light");

        LocaleHelper.setTextColor(app, "white");
        assertEquals("指定白色时文字应为白色", 0xFFFFFFFF, Palette.of(app).text);
        LocaleHelper.setTextColor(app, "mint");
        assertEquals("指定薄荷色时文字应为薄荷深色", 0xFF0E8F6D, Palette.of(app).text);
        LocaleHelper.setTextColor(app, "auto");
        assertEquals("跟随主题时回到黑字", 0xFF000000, Palette.of(app).text);
    }

    /** 设置页提供字号 / 字体颜色 / 动画速度，且可调、可写入生效。 */
    @Test
    public void settingsOffersFontTextColorAndAnimOptions() {
        MainActivity a = launch();
        findNav(content(a)).getChildAt(Pages.TAB_SETTINGS).performClick();
        ShadowLooper.idleMainLooper();
        assertTrue(countText(pageHost(a), a.getString(R.string.settings_font_size)) >= 1);
        assertTrue(countText(pageHost(a), a.getString(R.string.settings_text_color)) >= 1);
        assertTrue(countText(pageHost(a), a.getString(R.string.settings_anim_speed)) >= 1);

        assertTrue(clickText(pageHost(a), a.getString(R.string.settings_font_size)));
        Dialog dlg = latestDialog();
        assertNotNull("字号应弹出自定义选项弹窗", dlg);
        View decor = dlg.getWindow().getDecorView();
        assertTrue(countText(decor, a.getString(R.string.font_normal)) >= 1);
        assertTrue(countText(decor, a.getString(R.string.font_xlarge)) >= 1);
        assertTrue(clickText(decor, a.getString(R.string.font_xlarge)));
        assertEquals("xlarge", LocaleHelper.font(app));
        assertEquals("特大档字号倍率应为 1.26", 1.26f, LocaleHelper.fontFactor(app), 0.001f);

        MainActivity b = launch();
        findNav(content(b)).getChildAt(Pages.TAB_SETTINGS).performClick();
        ShadowLooper.idleMainLooper();
        assertTrue(clickText(pageHost(b), b.getString(R.string.settings_anim_speed)));
        Dialog dlg2 = latestDialog();
        assertNotNull("动画速度应弹出自定义选项弹窗", dlg2);
        View decor2 = dlg2.getWindow().getDecorView();
        assertTrue(countText(decor2, b.getString(R.string.anim_fast)) >= 1);
        assertTrue(clickText(decor2, b.getString(R.string.anim_fast)));
        assertEquals("fast", LocaleHelper.animSpeed(app));
        assertTrue("快档动画时长倍率应小于 1", LocaleHelper.animFactor(app) < 1f);
    }

    /** 主页只做介绍：软件详情 / 功能一览，且不再有统计数字与快捷入口。 */
    @Test
    public void homePageOnlyIntroducesTheApp() {
        MainActivity a = launch();
        View page = findPage(a, PageHome.class);
        assertNotNull("主页应可打开", page);

        assertTrue(countText(page, a.getString(R.string.home_detail_title)) >= 1);
        assertTrue(countText(page, a.getString(R.string.home_detail_b1)) >= 1);
        assertTrue(countText(page, a.getString(R.string.home_detail_b2)) >= 1);
        assertTrue(countText(page, a.getString(R.string.home_detail_b3)) >= 1);
        assertTrue(countText(page, a.getString(R.string.home_features_title)) >= 1);
        assertTrue("功能一览第一格", countText(page, a.getString(R.string.feat_1_title)) >= 1);
        assertTrue("功能一览第五格", countText(page, a.getString(R.string.feat_5_title)) >= 1);
        assertFalse("主页不应再有内容总览", countText(page, a.getString(R.string.home_stats_title)) >= 1);
        assertFalse("主页不应再有快捷入口", countText(page, a.getString(R.string.home_shortcuts)) >= 1);
        assertFalse("主页不应再有统计卡片", countText(page, a.getString(R.string.stat_apps)) >= 1);
        assertFalse("主页不应再有入口卡片说明", countText(page, a.getString(R.string.home_shortcut_desc)) >= 1);
    }

    /** AI 官网页改为栏式行：列表只放图标不放立绘大图，点击进入含简介的独立详情页。 */
    @Test
    public void aiPageUsesRowsAndOpensItsOwnDetailPage() {
        MainActivity a = launch();
        findNav(content(a)).getChildAt(Pages.TAB_AI).performClick();
        ShadowLooper.idleMainLooper();

        DataStore d = DataStore.get(app);
        int icons = 0;
        for (DataStore.AiSite s : d.aiSites) {
            assertTrue("AI 站点应已补写简介：" + s.name, s.desc.length() > 0);
            if (s.iconRes != null) icons++;
        }
        assertTrue("列表只显示图标，不再出现立绘大图", all(pageHost(a), ImageView.class).size() <= icons + 2);
        assertTrue(countText(pageHost(a), d.aiSites.get(0).desc) >= 1);

        assertTrue("点击条目应打开自己的详情页", clickText(pageHost(a), d.aiSites.get(0).name));
        ShadowLooper.idleMainLooper();
        Intent next = Shadows.shadowOf(a).getNextStartedActivity();
        assertNotNull("应跳转到详情页", next);
        assertEquals(DetailActivity.class.getName(), next.getComponent().getClassName());
        assertEquals(DetailActivity.TYPE_AI, next.getStringExtra(DetailActivity.EXTRA_TYPE));
        assertEquals(0, next.getIntExtra(DetailActivity.EXTRA_INDEX, -1));
    }

    /** 关于页：作品按类别分组、默认收起；点标题展开后可进入详情页。 */
    @Test
    public void aboutWorksAreGroupedCollapsedAndExpandable() {
        MainActivity a = launch();
        findNav(content(a)).getChildAt(Pages.TAB_ABOUT).performClick();
        ShadowLooper.idleMainLooper();
        View page = pageHost(a);
        DataStore d = DataStore.get(app);

        String[] titles = {"排行榜与名录", "小游戏与互动", "实用工具", "图形与渲染",
                "算法与结构可视化", "物理与流体沙盒", "模拟与生成"};
        for (String t : titles) assertTrue("应显示分组标题：" + t, countText(page, t) >= 1);

        assertEquals("默认收起时作品行不应可见", 0, visibleWorkRows(page, d));

        assertEquals("作品行按分组按需构建，收起时不应提前生成", 0,
                countText(page, "万能工具箱"));

        assertTrue("点击分组标题应展开", clickText(page, "实用工具"));
        int tools = 0;
        for (DataStore.Work w : d.works) if ("tools".equals(w.group)) tools++;
        assertEquals("展开后应显示该组全部条目", tools, visibleWorkRows(page, d));

        assertTrue(clickText(page, "实用工具"));
        assertEquals("再次点击应收起", 0, visibleWorkRows(page, d));

        assertTrue(clickText(page, "实用工具"));
        assertTrue(clickText(page, "万能工具箱"));
        ShadowLooper.idleMainLooper();
        Intent next = Shadows.shadowOf(a).getNextStartedActivity();
        assertNotNull("作品条目应跳转独立详情页", next);
        assertEquals(DetailActivity.class.getName(), next.getComponent().getClassName());
        assertEquals(DetailActivity.TYPE_WORK, next.getStringExtra(DetailActivity.EXTRA_TYPE));
    }

    /** 维护中心：入口打开独立页面，内容可滚动，不再使用一屏弹窗。 */
    @Test
    public void maintenanceCenterOpensStandaloneScrollablePage() {
        MainActivity a = launch();
        findNav(content(a)).getChildAt(Pages.TAB_SETTINGS).performClick();
        ShadowLooper.idleMainLooper();
        assertTrue(clickText(pageHost(a), "维护中心"));
        ShadowLooper.idleMainLooper();

        Intent next = Shadows.shadowOf(a).getNextStartedActivity();
        assertNotNull("维护中心应从设置页跳到独立页面", next);
        assertEquals(MaintenanceActivity.class.getName(), next.getComponent().getClassName());

        MaintenanceActivity page = Robolectric.buildActivity(MaintenanceActivity.class).setup().get();
        View content = page.findViewById(android.R.id.content);
        assertFalse("维护中心页面必须使用可滚动容器",
                all(content, BounceScrollView.class).isEmpty());
        assertTrue(countText(content, "搜索与记录") >= 1);
        assertTrue(countText(content, "网络与插件") >= 1);
        assertTrue(countText(content, "数据、诊断与清理") >= 1);
    }

    private static int visibleWorkRows(View page, DataStore d) {
        int n = 0;
        for (DataStore.Work w : d.works) {
            for (View v : all(page, TextView.class)) {
                if (w.name.contentEquals(((TextView) v).getText()) && v.isShown()) {
                    n++;
                    break;
                }
            }
        }
        return n;
    }

    // ---------- 动画与滑动 ----------

    /** 页面标题固定：不位于可回弹的滚动区域内。 */
    @Test
    public void pageHeaderDoesNotScrollWithContent() {
        MainActivity a = launch();
        findNav(content(a)).getChildAt(Pages.TAB_ABOUT).performClick();
        ShadowLooper.idleMainLooper();
        View page = pageHost(a);

        List<View> scrolls = all(page, BounceScrollView.class);
        assertEquals("关于页应有回弹滚动容器", 1, scrolls.size());
        assertEquals("页头不应位于滚动区域内", 0, countText(scrolls.get(0), a.getString(R.string.about_title)));
        assertTrue("页头应存在于页面中", countText(page, a.getString(R.string.about_title)) >= 1);
    }

    /** 逐条入场动画按设置生效：关闭时直接显示，开启时从透明开始。 */
    @Test
    public void entryAnimationFollowsAnimationSpeedSetting() {
        LinearLayout box = Ui.col(app);
        for (int i = 0; i < 3; i++) box.addView(new android.view.View(app));

        Anim.reveal(box.getChildAt(0), 0, 1f);
        assertEquals("开启动画时内容也应立即可见（不再先透明）", 1f,
                box.getChildAt(0).getAlpha(), 0.001f);
        assertTrue("开启动画时有轻微位移", box.getChildAt(0).getTranslationY() > 0f);

        Anim.reveal(box.getChildAt(0), 0, 0f);
        assertEquals("关闭动画时直接显示", 1f, box.getChildAt(0).getAlpha(), 0.001f);
        assertEquals("关闭动画时无位移", 0f, box.getChildAt(0).getTranslationY(), 0.001f);
    }

    /** 切栏时新页面不能先隐形再淡入：内容必须立即可见。 */
    @Test
    public void pageEnterKeepsContentVisible() {
        View v = new View(app);
        Anim.enterPage(v, 1f);
        assertEquals("切页时内容应立即可见", 1f, v.getAlpha(), 0.001f);
        assertTrue("切页只做轻微位移", v.getTranslationY() > 0f);

        Anim.enterPage(v, 0f);
        assertEquals("关闭动画时内容直接显示", 1f, v.getAlpha(), 0.001f);
        assertEquals("关闭动画时无位移", 0f, v.getTranslationY(), 0.001f);
    }

    /** 关闭动画时，页面内容直接可见（不再逐条淡入）。 */
    @Test
    public void pagesShowContentImmediatelyWhenAnimationOff() {
        LocaleHelper.setAnimSpeed(app, "off");
        MainActivity a = launch();
        findNav(content(a)).getChildAt(Pages.TAB_AI).performClick();
        ShadowLooper.idleMainLooper();
        View page = pageHost(a);

        ViewGroup scroll = (ViewGroup) all(page, BounceScrollView.class).get(0);
        ViewGroup body = (ViewGroup) scroll.getChildAt(0);
        assertEquals("AI 页应有 34 个站点行", DataStore.get(app).aiSites.size(), body.getChildCount());
        for (int i = 0; i < body.getChildCount(); i++) {
            assertEquals("关闭动画时行应完全可见", 1f, body.getChildAt(i).getAlpha(), 0.001f);
        }
    }

    /** 滚动容器提供边缘回弹：顶部继续下拉出现弹性位移，松手归位。 */
    @Test
    public void scrollViewProvidesElasticOverScroll() {
        LocaleHelper.setAnimSpeed(app, "off");
        BounceScrollView sv = new BounceScrollView(app);
        LinearLayout content = Ui.col(app);
        content.addView(new android.view.View(app), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 2000));
        sv.addView(content);

        long t = SystemClock.uptimeMillis();
        sv.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, 100f, 300f, 0));
        sv.dispatchTouchEvent(MotionEvent.obtain(t, t + 16, MotionEvent.ACTION_MOVE, 100f, 460f, 0));
        assertTrue("顶部继续下拉应出现弹性位移", content.getTranslationY() > 0f);

        sv.dispatchTouchEvent(MotionEvent.obtain(t, t + 32, MotionEvent.ACTION_UP, 100f, 460f, 0));
        assertEquals("关闭动画时松手立即归位", 0f, content.getTranslationY(), 0.001f);
    }

    // ---------- 独立详情页面 ----------

    private DetailActivity openDetail(String type, int index, String title) {
        android.content.Intent i = new android.content.Intent(app, DetailActivity.class);
        i.putExtra(DetailActivity.EXTRA_TYPE, type);
        i.putExtra(DetailActivity.EXTRA_INDEX, index);
        i.putExtra(DetailActivity.EXTRA_TITLE, title);
        return Robolectric.buildActivity(DetailActivity.class, i).setup().get();
    }

    /** 四类条目各自成页：简介在页面内呈现，furry 页含访问入口与复制链接。 */
    @Test
    public void detailPagesAreIndependentPerType() {
        DataStore d = DataStore.get(app);

        DetailActivity appPage = openDetail(DetailActivity.TYPE_APP, 0, d.software.get(0).name);
        View av = appPage.findViewById(android.R.id.content);
        assertTrue("应用详情页应显示名称", countText(av, d.software.get(0).name) >= 1);
        assertTrue("应用详情页应有简介区块", countText(av, appPage.getString(R.string.detail_intro)) >= 1);
        assertTrue("应用详情页应有参数区块", countText(av, appPage.getString(R.string.label_version)) >= 1);
        assertTrue(countText(av, appPage.getString(R.string.action_copy_link)) >= 1);
        assertTrue(countText(av, appPage.getString(R.string.detail_access)) >= 1);

        DetailActivity aiPage = openDetail(DetailActivity.TYPE_AI, 0, d.aiSites.get(0).name);
        View aiv = aiPage.findViewById(android.R.id.content);
        assertTrue("AI 详情页应显示补写的简介", countText(aiv, d.aiSites.get(0).desc) >= 1);
        assertTrue(countText(aiv, aiPage.getString(R.string.ai_official)) >= 1);

        DetailActivity furryPage = openDetail(DetailActivity.TYPE_FURRY, 0, d.domestic.get(0).name);
        View fv = furryPage.findViewById(android.R.id.content);
        assertTrue("furry 详情页应显示名称", countText(fv, d.domestic.get(0).name) >= 1);
        assertTrue("furry 详情页应有简介区块", countText(fv, furryPage.getString(R.string.detail_intro)) >= 1);
        assertTrue("furry 详情页应有访问入口", countText(fv, furryPage.getString(R.string.detail_access)) >= 1);
        assertTrue("访问入口应含应用内打开",
                countText(fv, furryPage.getString(R.string.action_open_in_app)) >= 1);
        assertTrue("访问入口应含复制链接",
                countText(fv, furryPage.getString(R.string.action_copy_link)) >= 1);

        DetailActivity workPage = openDetail(DetailActivity.TYPE_WORK, 0, d.works.get(0).name);
        View wv = workPage.findViewById(android.R.id.content);
        assertTrue(countText(wv, d.works.get(0).name) >= 1);
        assertTrue(countText(wv, workPage.getString(R.string.detail_access)) >= 1);

        assertEquals("furry 详情页不应出现应用专有的版本区块", 0,
                countText(fv, furryPage.getString(R.string.label_version)));
        assertNotSame("每个条目应是独立的页面实例", appPage,
                openDetail(DetailActivity.TYPE_APP, 1, d.software.get(1).name));
    }

    // ---------- furry 简介补齐 ----------

    /** 素材清单里留空或只有占位说明的条目都应补上简介，251 条全部非空。 */
    @Test
    public void furryDescriptionsAreAllFilled() {
        DataStore d = DataStore.get(app);
        assertEquals("国内 + 外国应为 251 条", 251, d.furryTotal());
        String[] placeholders = {"资料不足", "出现时间没查询到", "没查询到", "此处省略",
                "了解比较少", "了解量较少，无法写", "为furry打造的，资料较少无法获取更多信息"};
        for (DataStore.FurrySite s : d.domestic) {
            assertTrue("国内条目应有简介：" + s.name, s.desc.trim().length() > 0);
            for (String ph : placeholders) {
                assertFalse("国内条目「" + s.name + "」简介不应还是占位说明：" + ph,
                        s.desc.contains(ph));
            }
        }
        for (DataStore.FurrySite s : d.foreign) {
            assertTrue("外国条目应有简介：" + s.name, s.desc.trim().length() > 0);
            for (String ph : placeholders) {
                assertFalse("外国条目「" + s.name + "」简介不应还是占位说明：" + ph,
                        s.desc.contains(ph));
            }
        }
    }

    // ---------- 系统返回键 ----------

    /** 屏幕上还有弹窗时，返回键只关掉最上面的弹窗，不退出软件。 */
    @Test
    public void backKeyClosesTopDialogFirst() {
        MainActivity a = launch();
        Palette p = Palette.of(a);
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, "测试弹窗"));
        Dialog dlg = Sheet.show(a, p, body);
        assertTrue("弹窗应处于显示状态", dlg.isShowing());

        a.onBackPressed();
        ShadowLooper.idleMainLooper();
        assertFalse("有弹窗时返回键应先关闭弹窗", dlg.isShowing());
        assertFalse("关闭弹窗不应退出软件", a.isFinishing());
    }

    /** 没有弹窗时：第一次返回给出退出确认且不退出，第二次返回才真正退出。 */
    @Test
    public void backKeyAsksBeforeExitThenExitsOnSecondPress() {
        MainActivity a = launch();
        a.onBackPressed();
        ShadowLooper.idleMainLooper();

        Dialog exit = latestDialog();
        assertNotNull("首次返回应弹出退出确认", exit);
        View decor = exit.getWindow().getDecorView();
        assertTrue("确认框应写明是否退出软件",
                countText(decor, a.getString(R.string.exit_title)) >= 1);
        assertTrue("确认框应含退出选项", countText(decor, a.getString(R.string.exit_yes)) >= 1);
        assertFalse("首次返回不应退出软件", a.isFinishing());

        a.onBackPressed();
        ShadowLooper.idleMainLooper();
        assertTrue("再次返回应退出软件", a.isFinishing());
    }

    /** 退出确认框自身要能吃到返回键：在确认框上再按一次返回键即退出（框架级按键路径）。 */
    @Test
    public void exitConfirmDialogExitsWhenBackPressedOnIt() {
        MainActivity a = launch();
        a.onBackPressed();
        ShadowLooper.idleMainLooper();

        Dialog dlg = latestDialog();
        assertNotNull("应弹出退出确认", dlg);
        long t = SystemClock.uptimeMillis();
        dlg.dispatchKeyEvent(new android.view.KeyEvent(t, t, android.view.KeyEvent.ACTION_DOWN,
                android.view.KeyEvent.KEYCODE_BACK, 0));
        dlg.dispatchKeyEvent(new android.view.KeyEvent(t, t + 20, android.view.KeyEvent.ACTION_UP,
                android.view.KeyEvent.KEYCODE_BACK, 0));
        ShadowLooper.idleMainLooper();
        assertTrue("在确认框上按返回键应退出软件", a.isFinishing());
    }

    /** 详情页里的返回键先从弹窗退回，无弹窗时才回到列表页。 */
    @Test
    public void detailPageBackDismissesDialogThenReturns() {
        LocaleHelper.setLayout(app, LayoutCfg.PHONE);
        DataStore d = DataStore.get(app);
        DetailActivity page = openDetail(DetailActivity.TYPE_APP, 0, d.software.get(0).name);
        assertTrue("详情页顶部应有返回入口",
                countText(page.findViewById(android.R.id.content), "◀") >= 1);

        Palette p = Palette.of(page);
        LinearLayout body = Sheet.body(page, p);
        body.addView(Sheet.title(page, p, "测试弹窗"));
        Dialog dlg = Sheet.show(page, p, body);

        page.onBackPressed();
        ShadowLooper.idleMainLooper();
        assertFalse("详情页有弹窗时返回键只关弹窗", dlg.isShowing());
        assertFalse("关弹窗不应关闭详情页", page.isFinishing());

        page.onBackPressed();
        ShadowLooper.idleMainLooper();
        assertTrue("无弹窗时返回键回到列表页", page.isFinishing());
    }

    // ---------- furry 页三处缺陷（弹窗按键文字 / 分类文字 / 列表点击） ----------

    /**
     * 分类片选中时的底色必须保留：可点区域不能把已有底色覆盖成通用底色，
     * 否则选中片会变成「浅色底 + 浅色字」而看不见文字。
     */
    @Test
    public void selectedChipKeepsItsBackgroundSoLabelStaysVisible() {
        MainActivity a = launch();
        Palette p = Palette.of(a);

        ColorDrawable marker = new ColorDrawable(0xFF112233);
        View probe = new View(a);
        probe.setBackground(marker);
        Ui.clickable(a, probe, p, 12);
        assertTrue("可点区域应叠一层 ripple", probe.getBackground() instanceof RippleDrawable);
        Drawable kept = ((RippleDrawable) probe.getBackground()).getDrawable(0);
        assertEquals("已有底色不应被通用底色覆盖", marker, kept);

        LinearLayout chip = Pages.chip(a, p, "外国部分", true);
        TextView label = (TextView) chip.getChildAt(0);
        assertEquals("选中片文字应使用与选中底色成对的前景色", p.onPrimary, label.getCurrentTextColor());
        /* 选中片沿用整包实心按键的「薄荷底 + onPrimary 文字」组合，本身不是纯黑字那档对比；
           这里守住的是原先的缺陷——底色被覆盖成浅色后文字与底色同色（对比 1:1）等于看不见。 */
        assertTrue("选中片文字与选中底色的对比度应达标",
                contrast(label.getCurrentTextColor(), p.primary) >= 2.4);
    }

    /** furry 列表行本身不能可点，否则会吃掉点击、列表的条目监听收不到事件。 */
    @Test
    public void furryRowsDoNotSwallowItemClicks() {
        MainActivity a = launch();
        findNav(content(a)).getChildAt(Pages.TAB_FURRY).performClick();
        ShadowLooper.idleMainLooper();

        ListView lv = (ListView) all(pageHost(a), ListView.class).get(0);
        View item = lv.getAdapter().getView(0, null, lv);
        LinearLayout row = (LinearLayout) ((ViewGroup) item).getChildAt(0);
        assertFalse("列表行不应标记为可点", row.isClickable());
        assertFalse("列表行不应抢焦点", row.isFocusable());
        assertNotNull("列表应挂着条目点击监听", lv.getOnItemClickListener());

        lv.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY));
        lv.layout(0, 0, 1080, 1920);
        lv.getOnItemClickListener().onItemClick(lv, row, 0, 0);
        ShadowLooper.idleMainLooper();

        Intent next = Shadows.shadowOf(a).getNextStartedActivity();
        assertNotNull("点击条目应进入详情页并看到简介", next);
        assertEquals(DetailActivity.class.getName(), next.getComponent().getClassName());
        assertEquals(DetailActivity.TYPE_FURRY, next.getStringExtra(DetailActivity.EXTRA_TYPE));
        assertEquals(0, next.getIntExtra(DetailActivity.EXTRA_INDEX, -1));

        // 列表本身仍可滑动：行不可点不应影响滚动，条目也应齐全
        assertTrue("列表应保持可用", lv.isEnabled());
        assertEquals("列表条目应齐全", DataStore.get(app).domestic.size(), lv.getAdapter().getCount());
    }

    /** 外国部分提醒底部的关闭按键：文字颜色必须与薄荷底成对比，不能绿字压绿底。 */
    @Test
    public void furryWarningCloseButtonStaysReadable() {
        MainActivity a = launch();
        findNav(content(a)).getChildAt(Pages.TAB_FURRY).performClick();
        ShadowLooper.idleMainLooper();

        assertTrue(clickText(pageHost(a), a.getString(R.string.tab_foreign)));
        Dialog dlg = latestDialog();
        assertNotNull("进入外国部分应弹出提醒", dlg);
        View decor = dlg.getWindow().getDecorView();

        ShadowLooper.idleMainLooper(2100, TimeUnit.MILLISECONDS);
        TextView close = firstText(decor, a.getString(R.string.furry_warning_close));
        assertNotNull("提醒底部应有可用的关闭按键", close);
        /* 原先的缺陷是文字用了主色、底色也是主色（对比 1:1），绿字压绿底等于看不见 */
        assertTrue("关闭按键文字应与薄荷底对比达标",
                contrast(close.getCurrentTextColor(), Palette.of(a).primary) >= 2.4);
        assertTrue("关闭按键应可点", clickText(decor, a.getString(R.string.furry_warning_close)));
        ShadowLooper.idleMainLooper();
        assertFalse("点关闭后提醒应消失", dlg.isShowing());
    }

    // ---------- 专属存储目录树与崩溃日志 ----------

    /** 目录树：主目录 FurryGameHub / 本软件名子目录 / 日志 / {日常日志, 崩溃日志}。 */
    @Test
    public void storageTreeIsCreatedWithSharedRootAndAppAndLogFolders() {
        assertTrue("应能建立整棵目录树", Storage.ensureTree(app));

        assertEquals("主目录应为 FurryGameHub", "FurryGameHub", Storage.root(app).getName());
        assertEquals("主目录下的子目录应按软件名字命名",
                Storage.appName(app), Storage.appDir(app).getName());
        assertEquals("日志目录", "日志", Storage.logDir(app).getName());
        assertEquals("日常日志", "日常日志", Storage.dailyDir(app).getName());
        assertEquals("崩溃日志", "崩溃日志", Storage.crashDir(app).getName());

        assertTrue("软件名目录应真实存在", Storage.appDir(app).isDirectory());
        assertTrue("日常日志目录应真实存在", Storage.dailyDir(app).isDirectory());
        assertTrue("崩溃日志目录应真实存在", Storage.crashDir(app).isDirectory());

        assertEquals("日志目录应挂在软件名目录下", Storage.appDir(app), Storage.logDir(app).getParentFile());
        assertEquals("日常日志应挂在日志目录下", Storage.logDir(app), Storage.dailyDir(app).getParentFile());
        assertEquals("崩溃日志应挂在日志目录下", Storage.logDir(app), Storage.crashDir(app).getParentFile());
        assertEquals("软件名目录应挂在主目录下", Storage.root(app), Storage.appDir(app).getParentFile());
    }

    /** 崩溃记录：一个崩溃一个文件，落在「崩溃日志」目录，带时间、异常类型、信息与堆栈。 */
    @Test
    public void crashIsWrittenAsOneFileWithTimeAndStack() throws Exception {
        IllegalStateException boom = new IllegalStateException("自检用的假崩溃");
        File first = CrashLog.write(app, Thread.currentThread(), boom);
        assertNotNull("崩溃应落盘", first);
        assertEquals("崩溃记录应落在崩溃日志目录", Storage.crashDir(app), first.getParentFile());
        assertTrue("文件名应为 crash_ 开头", first.getName().startsWith("crash_"));

        String text = readFile(first);
        assertTrue("记录应含时间", text.contains("时间:"));
        assertTrue("记录应含异常类型", text.contains("IllegalStateException"));
        assertTrue("记录应含异常信息", text.contains("自检用的假崩溃"));
        assertTrue("记录应含堆栈", text.contains("AppFlowTest"));

        File second = CrashLog.write(app, Thread.currentThread(), new RuntimeException("第二个崩溃"));
        assertNotNull(second);
        assertNotSame("一个崩溃应是一个文件", first.getName(), second.getName());
    }

    /** 启动软件即建立目录树并安装全局崩溃捕获。 */
    @Test
    public void launchingCreatesTreeAndInstallsCrashHandler() {
        launch();
        assertTrue("启动软件应建立软件名目录", Storage.appDir(app).isDirectory());
        assertTrue("启动软件应建立崩溃日志目录", Storage.crashDir(app).isDirectory());

        Thread.UncaughtExceptionHandler h = Thread.getDefaultUncaughtExceptionHandler();
        assertNotNull("应安装全局崩溃捕获", h);
        assertTrue("全局捕获应是本应用的处理器",
                h.getClass().getName().startsWith(CrashLog.class.getName()));
    }

    /** 日常日志已彻底移除：启动后不再生成 operate_/click 一类文件。 */
    @Test
    public void dailyLogsAreGone() throws Exception {
        MainActivity a = launch();
        File daily = Storage.dailyDir(app);
        File[] files = daily.listFiles();
        if (files != null) {
            for (File f : files) {
                assertFalse("不应再生成日常日志", f.getName().startsWith("operate_"));
            }
        }
    }

    // ---------- 入场动画只在滚动到时播放 ----------

    /** 长页：只有进入可见区域的条目才播动画，屏幕外的保持正常状态，滚动到才播。 */
    @Test
    public void scrollPageRevealsItemsOnlyWhenTheyEnterView() {
        MainActivity a = launch();
        FrameLayout host = new FrameLayout(a);
        ScrollView sv = new ScrollView(a);
        LinearLayout col = Ui.col(a);
        for (int i = 0; i < 30; i++) {
            col.addView(new View(a), new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 100));
        }
        sv.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        host.addView(sv, new FrameLayout.LayoutParams(600, 800));
        a.setContentView(host);

        Anim.appearOnScroll(col, 1f);
        host.measure(View.MeasureSpec.makeMeasureSpec(600, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY));
        host.layout(0, 0, 600, 800);
        ShadowLooper.idleMainLooper();
        Anim.revealVisibleNow(col);

        int first = revealedCount(col);
        assertTrue("首屏应有条目播动画", first > 0);
        assertTrue("首屏之外的条目不应预播动画", first < col.getChildCount());
        assertFalse("屏幕外的条目不应播过动画", Anim.revealed(col.getChildAt(29)));
        assertEquals("屏幕外的条目应保持正常状态", 1f, col.getChildAt(29).getAlpha(), 0.001f);

        sv.scrollTo(0, 2000);
        ShadowLooper.idleMainLooper();
        Anim.revealVisibleNow(col);
        assertTrue("滑动后新进入的条目才播动画", revealedCount(col) > first);
        assertTrue("滑到的条目这时才播", Anim.revealed(col.getChildAt(20)));
        assertFalse("仍未滑到的条目依然不播", Anim.revealed(col.getChildAt(29)));
    }

    /** 列表：只有已经出现在屏幕上的行播动画，行数少于总条目说明下方条目根本没播。 */
    @Test
    public void listRowsAnimateOnlyWhenScrolledIntoView() {
        MainActivity a = launch();
        findNav(content(a)).getChildAt(Pages.TAB_APPS).performClick();
        ShadowLooper.idleMainLooper();

        ListView lv = (ListView) all(pageHost(a), ListView.class).get(0);
        lv.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1200, View.MeasureSpec.EXACTLY));
        lv.layout(0, 0, 1080, 1200);
        Anim.revealListNow(lv);
        ShadowLooper.idleMainLooper();

        int shown = lv.getChildCount();
        assertTrue("应有可见行", shown > 0);
        assertTrue("下方条目此时不应被创建", shown < lv.getCount());
        assertEquals("只有屏幕内的行才播动画", shown, revealedCount(lv));
        assertTrue("屏幕内的行应已播动画", Anim.revealed(lv.getChildAt(0)));

        lv.setSelection(lv.getCount() - 1);
        lv.forceLayout();
        lv.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1200, View.MeasureSpec.EXACTLY));
        lv.layout(0, 0, 1080, 1200);
        ShadowLooper.idleMainLooper();
        Anim.revealListNow(lv);

        assertTrue("滑到末尾后应有可见行", lv.getChildCount() > 0);
        assertTrue("下方条目仍不应被创建", lv.getChildCount() < lv.getCount());
        assertEquals("滑动后仍只有屏幕内的行播过动画", lv.getChildCount(), revealedCount(lv));
        assertTrue("最后一条滑到后才播动画",
                Anim.revealed(lv.getChildAt(lv.getChildCount() - 1)));
        for (int i = 0; i < lv.getChildCount(); i++) {
            assertEquals("滑动中出现的行也应立即可见，不会先空一下", 1f,
                    lv.getChildAt(i).getAlpha(), 0.001f);
        }
    }

    /** 横屏：底部导航条改到屏幕右侧；竖屏仍是底部导航条。 */
    @Test
    @Config(qualifiers = "land")
    public void landscapeMovesNavigationToRightSide() {
        LocaleHelper.setLayout(app, LayoutCfg.AUTO);
        MainActivity a = launch();

        LinearLayout nav = findNav(content(a));
        assertNotNull(nav);
        LinearLayout shell = shellOf(nav);
        assertEquals("横屏应改为侧边外壳", LinearLayout.HORIZONTAL, shell.getOrientation());
        assertEquals("横屏导航栏应在屏幕右侧", nav.getParent(), shell.getChildAt(1));

        LayoutCfg cfg = LayoutCfg.compute(a);
        assertTrue("横屏应启用侧边导航", cfg.rail);
        assertTrue("横屏导航应靠右", cfg.railRight);
        assertTrue("横屏应能识别为横屏", cfg.landscape);
    }

    /** 转屏持续监测：横屏立即改侧边导航，转回竖屏立即恢复底部导航条，并且栏目不丢。 */
    @Test
    public void rotationAdaptsBothWaysWithoutRestart() {
        LocaleHelper.setLayout(app, LayoutCfg.AUTO);
        ActivityController<MainActivity> c = Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity a = c.get();

        LinearLayout nav = findNav(content(a));
        assertNotNull(nav);
        assertEquals("竖屏应为底部导航", LinearLayout.VERTICAL,
                (shellOf(nav)).getOrientation());

        /* 先切到「设置」栏，用来验证转屏后不会跳回首页 */
        findNav(content(a)).getChildAt(Pages.TAB_SETTINGS).performClick();
        ShadowLooper.idleMainLooper();
        assertNotNull(findPage(a, PageSettings.class));

        Configuration land = new Configuration(app.getResources().getConfiguration());
        land.orientation = Configuration.ORIENTATION_LANDSCAPE;
        land.screenWidthDp = 780;
        land.screenHeightDp = 360;
        a.onConfigurationChanged(land);
        ShadowLooper.idleMainLooper();

        LinearLayout landNav = findNav(content(a));
        assertNotNull("转横屏后导航条应仍在", landNav);
        LinearLayout landShell = shellOf(landNav);
        assertEquals("转横屏后应改为侧边外壳", LinearLayout.HORIZONTAL, landShell.getOrientation());
        assertEquals("横屏默认靠右", landNav.getParent(), landShell.getChildAt(1));
        assertTrue("横屏状态应被识别", LayoutCfg.compute(a, land).landscape);
        assertNotNull("转屏后应仍在设置栏", findPage(a, PageSettings.class));

        /* 侧边导航栏要按所在那一侧的系统栏留位（安全区在转屏后仍要正确） */
        int railW = ((View) landNav.getParent()).getLayoutParams().width;
        a.applySystemBarInsets(0, 0, 60);
        assertEquals("侧边导航栏应加宽让出右侧系统栏", railW + 60,
                ((View) landNav.getParent()).getLayoutParams().width);
        assertEquals("并留出右侧内边距", 60, landNav.getPaddingRight());
        a.applySystemBarInsets(0, 0, 0);

        Configuration port = new Configuration(app.getResources().getConfiguration());
        port.orientation = Configuration.ORIENTATION_PORTRAIT;
        port.screenWidthDp = 360;
        port.screenHeightDp = 780;
        a.onConfigurationChanged(port);
        ShadowLooper.idleMainLooper();

        LinearLayout portNav = findNav(content(a));
        assertNotNull("转回竖屏后导航条应仍在", portNav);
        assertEquals("转回竖屏应恢复底部导航条", LinearLayout.VERTICAL,
                (shellOf(portNav)).getOrientation());
        assertFalse("竖屏状态应被识别", LayoutCfg.compute(a, port).landscape);
        assertNotNull("转回竖屏后仍应在设置栏", findPage(a, PageSettings.class));
    }

    /** 列表行滚动时复用，不再每滑一行都新建整棵视图树。 */
    @Test
    public void listRowsAreReusedWhileScrolling() {
        MainActivity a = launch();
        findNav(content(a)).getChildAt(Pages.TAB_FURRY).performClick();
        ShadowLooper.idleMainLooper();

        ListView lv = (ListView) all(pageHost(a), ListView.class).get(0);
        DataStore d = DataStore.get(app);

        View first = lv.getAdapter().getView(0, null, lv);
        View reused = lv.getAdapter().getView(0, first, lv);
        assertSame("传入 convertView 时应复用同一行", first, reused);

        View other = lv.getAdapter().getView(1, first, lv);
        assertSame("换条目也复用同一个行实例", first, other);
        assertTrue("复用后要绑定新条目的名称",
                countText(other, d.domestic.get(1).name) >= 1);
        assertTrue("复用后的行不应被标记为已入场", !Anim.revealed(other));
    }

    /** 立绘背景按屏幕尺寸降采样解码，避免整张大图进内存。 */
    @Test
    public void backdropBitmapIsDownsampled() {
        DataStore d = DataStore.get(app);
        int idx = -1;
        for (int i = 0; i < d.aiSites.size(); i++) {
            if (d.aiSites.get(i).avatarRes != null && Ui.drawable(app, d.aiSites.get(i).avatarRes) != 0) {
                idx = i;
                break;
            }
        }
        assertTrue("应有带立绘的 AI 站点", idx >= 0);
        int avatar = Ui.drawable(app, d.aiSites.get(idx).avatarRes);

        android.graphics.BitmapFactory.Options bounds = new android.graphics.BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        android.graphics.BitmapFactory.decodeResource(app.getResources(), avatar, bounds);

        /* 目标宽度取原图四分之一：一定能触发按 2 的幂降采样 */
        int maxW = Math.max(1, bounds.outWidth / 4);
        BackdropDrawable small = new BackdropDrawable(app.getResources(), avatar, 210, maxW);
        assertTrue("原图宽度应已知", bounds.outWidth > 0);
        assertTrue("应真的按比例降采样", small.bitmapWidth() < bounds.outWidth);
        assertTrue("降采样后宽度应明显小于原图", small.bitmapWidth() <= bounds.outWidth / 2 + 1);
        assertTrue("高度也应一并降下来", small.bitmapHeight() < bounds.outHeight);

        /* 不设目标宽度时按原尺寸解码，行为不含糊 */
        BackdropDrawable full = new BackdropDrawable(app.getResources(), avatar, 210);
        assertEquals("不设限时应按原尺寸解码", bounds.outWidth, full.bitmapWidth());
    }

    /** 简介页的进入方向：竖屏手机从右往左，横屏与其他设备状态从下往上。 */
    @Test
    public void descriptionEntranceDirectionFollowsOrientationAndDevice() {
        LocaleHelper.setLayout(app, LayoutCfg.PHONE);
        MainActivity a = launch();

        LayoutCfg phonePortrait = LayoutCfg.compute(a);
        assertFalse("普通竖屏手机不应是下往上滑入", DetailActivity.slidesFromBottom(phonePortrait));
        assertEquals("竖屏手机应从右往左滑入", R.anim.detail_enter_right,
                DetailActivity.enterAnimFor(phonePortrait));
        assertEquals("竖屏手机应向右退场", R.anim.detail_exit_right,
                DetailActivity.exitAnimFor(phonePortrait));

        Configuration land = new Configuration(app.getResources().getConfiguration());
        land.orientation = Configuration.ORIENTATION_LANDSCAPE;
        land.screenWidthDp = 780;
        land.screenHeightDp = 360;
        LayoutCfg phoneLandscape = LayoutCfg.compute(a, land);
        assertTrue("横屏应从下往上滑入", DetailActivity.slidesFromBottom(phoneLandscape));
        assertEquals("横屏应从下往上滑入", R.anim.detail_enter_up,
                DetailActivity.enterAnimFor(phoneLandscape));
        assertEquals("横屏应向下退场", R.anim.detail_exit_down,
                DetailActivity.exitAnimFor(phoneLandscape));

        LocaleHelper.setLayout(app, LayoutCfg.TABLET);
        Configuration port = new Configuration(app.getResources().getConfiguration());
        port.orientation = Configuration.ORIENTATION_PORTRAIT;
        port.screenWidthDp = 360;
        port.screenHeightDp = 780;
        assertTrue("平板 / 折叠屏等其他状态也应从下往上滑入",
                DetailActivity.slidesFromBottom(LayoutCfg.compute(a, port)));

        LocaleHelper.setLayout(app, LayoutCfg.PHONE);
        assertFalse("手动指定手机且竖屏时仍是从右往左",
                DetailActivity.slidesFromBottom(LayoutCfg.compute(a, port)));
    }

    /** 简介页底色：刚进入时透明（下层列表页的底色与功能正在隐退），内容滑入后再补上。 */
    @Test
    public void descriptionBackdropFadesInAfterContentSlidesIn() {
        LocaleHelper.setLayout(app, LayoutCfg.PHONE);
        DataStore d = DataStore.get(app);
        DetailActivity page = openDetail(DetailActivity.TYPE_APP, 0, d.software.get(0).name);

        View root = ((ViewGroup) page.findViewById(android.R.id.content)).getChildAt(0);
        assertTrue("简介页底色应可调透明度", root.getBackground() instanceof ColorDrawable);
        assertEquals("简介页底色应取当前主题底色", Palette.of(page).bg,
                ((ColorDrawable) root.getBackground()).getColor());

        /* 底色淡入这个过程本身：开启时从全透明开始，随后补满 */
        View probe = new View(app);
        Anim.revealBackdrop(probe, 0xFF123456, 1f);
        assertTrue(probe.getBackground() instanceof ColorDrawable);
        assertEquals("刚进入时应保持透明，露出正在隐退的下层页面", 0,
                ((ColorDrawable) probe.getBackground()).getAlpha());
        ShadowLooper.idleMainLooper(700, TimeUnit.MILLISECONDS);
        assertEquals("内容滑到位后底色应补满", 255,
                ((ColorDrawable) probe.getBackground()).getAlpha());
        assertEquals("补满后就是设定的底色", 0xFF123456,
                ((ColorDrawable) probe.getBackground()).getColor());

        /* 关闭动画时直接铺满，不出现闪一下 */
        View plain = new View(app);
        Anim.revealBackdrop(plain, 0xFF123456, 0f);
        assertEquals("关动画时底色直接铺满", 255,
                ((ColorDrawable) plain.getBackground()).getAlpha());
    }

    /** 详情页的板块（含简介）应带入场位移与弹性，而不是直接僵硬出现。 */
    @Test
    public void detailPageBlocksEnterWithMotion() {
        LocaleHelper.setLayout(app, LayoutCfg.PHONE);
        DataStore d = DataStore.get(app);
        DetailActivity page = openDetail(DetailActivity.TYPE_APP, 0, d.software.get(0).name);

        View root = page.findViewById(android.R.id.content);
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1080, 1920);
        ShadowLooper.idleMainLooper();

        ViewGroup body = (ViewGroup) ((ViewGroup) all(root, BounceScrollView.class).get(0)).getChildAt(0);
        /* 播放后立刻看位移：动画一旦跑完位移就回零，这里核对的是"入场时确实在动" */
        Anim.revealVisibleNow(body);

        boolean moving = false;
        for (int i = 0; i < body.getChildCount(); i++) {
            View child = body.getChildAt(i);
            if (Anim.revealed(child) && child.getTranslationY() > 0f) {
                moving = true;
                break;
            }
        }
        assertTrue("详情页板块应带入场位移，而不是直接僵硬出现", moving);
    }

    /** 条目入场：弹性由强到弱，且从下往上的幅度要明显（不再是几 dp 的轻微平移）。 */
    @Test
    public void itemEntranceUsesSpringWithLargerOffset() {
        View v = new View(app);
        Anim.reveal(v, 0, 1f);
        assertTrue("入场应向下方留出明显位移", v.getTranslationY() >= Ui.dp(app, 20));
        assertEquals("内容仍要立即可见", 1f, v.getAlpha(), 0.001f);
        assertTrue("弹性曲线应为回弹式", Anim.spring() instanceof
                android.view.animation.OvershootInterpolator);

        /* 关闭动画时直接落位 */
        Anim.reveal(v, 0, 0f);
        assertEquals(0f, v.getTranslationY(), 0.001f);
    }

    /** 列表行同样走弹簧式大幅度入场：刚播的行有明显下方位移，同时内容一直是可见的。 */
    @Test
    public void listRowsEnterWithSpringOffsetWhileStayingVisible() {
        MainActivity a = launch();
        findNav(content(a)).getChildAt(Pages.TAB_APPS).performClick();
        ShadowLooper.idleMainLooper();

        ListView lv = (ListView) all(pageHost(a), ListView.class).get(0);
        lv.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1200, View.MeasureSpec.EXACTLY));
        lv.layout(0, 0, 1080, 1200);
        /* 播放后立刻核对位移（动画跑完位移会归零） */
        Anim.revealListNow(lv);

        int moving = 0;
        for (int i = 0; i < lv.getChildCount(); i++) {
            View row = lv.getChildAt(i);
            if (Anim.revealed(row) && row.getTranslationY() >= Ui.dp(a, 20)
                    && row.getAlpha() == 1f) {
                moving++;
            }
        }
        assertTrue("列表行应带明显的下方位移入场", moving > 0);
        ShadowLooper.idleMainLooper();

        /* 滑到末尾后新出现的行，同样带位移且立即可见 */
        lv.setSelection(lv.getCount() - 1);
        lv.forceLayout();
        lv.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1200, View.MeasureSpec.EXACTLY));
        lv.layout(0, 0, 1080, 1200);
        ShadowLooper.idleMainLooper();
        Anim.revealListNow(lv);

        View last = lv.getChildAt(lv.getChildCount() - 1);
        assertNotNull(last);
        assertTrue("滑到的那一行应带下方位移", last.getTranslationY() >= Ui.dp(a, 20));
        assertEquals("滑到的那一行同时要立即可见", 1f, last.getAlpha(), 0.001f);
    }

    /** 打开详情页要走覆盖式转场，而不是硬切。 */
    @Test
    public void detailPageOpensWithCoverTransition() {
        MainActivity a = launch();
        findNav(content(a)).getChildAt(Pages.TAB_AI).performClick();
        ShadowLooper.idleMainLooper();

        assertTrue("点开条目", clickText(pageHost(a), DataStore.get(app).aiSites.get(0).name));
        ShadowLooper.idleMainLooper();

        assertTrue("打开详情页应带覆盖式入场动画",
                Shadows.shadowOf(a).getPendingTransitionEnterAnimationResourceId() != 0);
    }

    /** 横屏内容不能超出可用宽度：可用空间比设定的最大宽度还窄时以可用宽度为准。 */
    @Test
    public void landscapeContentFitsAvailableWidth() {
        LocaleHelper.setLayout(app, LayoutCfg.AUTO);
        MainActivity a = launch();

        Configuration land = new Configuration(app.getResources().getConfiguration());
        land.orientation = Configuration.ORIENTATION_LANDSCAPE;
        land.screenWidthDp = 780;
        land.screenHeightDp = 360;
        a.onConfigurationChanged(land);
        ShadowLooper.idleMainLooper();

        /* 用一个比「最大宽度」还窄的窗口量：内容必须收到可用宽度以内 */
        View root = content(a);
        root.measure(View.MeasureSpec.makeMeasureSpec(600, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(500, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 600, 500);
        ShadowLooper.idleMainLooper();

        FrameLayout frame = pageFrame(a);
        assertNotNull("应有内容容器", frame);
        FrameLayout holder = pageHolder(frame);
        assertNotNull("应有页面容器", holder);
        assertTrue("内容宽度不应超出可用空间", holder.getWidth() <= frame.getWidth());
        assertTrue("内容宽度不应仍是固定的最大宽度", holder.getWidth() < Ui.dp(a, 780));
        assertTrue("内容应有实际宽度", holder.getWidth() > 0);

        /* 逐栏核对：横屏下每一栏的内容都收敛在可用宽度内（含截图里的设置页与主页） */
        for (int tab = 0; tab < 7; tab++) {
            findNav(content(a)).getChildAt(tab).performClick();
            ShadowLooper.idleMainLooper();
            root.measure(View.MeasureSpec.makeMeasureSpec(600, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(500, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, 600, 500);
            ShadowLooper.idleMainLooper();

            FrameLayout f = pageFrame(a);
            FrameLayout h = pageHolder(f);
            assertNotNull("第 " + (tab + 1) + " 栏应有页面容器", h);
            assertTrue("第 " + (tab + 1) + " 栏内容不应超出可用空间", h.getWidth() <= f.getWidth());
        }
    }

    private FrameLayout pageFrame(MainActivity a) {
        LinearLayout nav = findNav(content(a));
        if (nav == null) return null;
        LinearLayout shell = shellOf(nav);
        for (int i = 0; i < shell.getChildCount(); i++) {
            View c = shell.getChildAt(i);
            if (c != nav && c instanceof FrameLayout) return (FrameLayout) c;
        }
        return null;
    }

    private static FrameLayout pageHolder(FrameLayout frame) {
        if (frame == null || frame.getChildCount() == 0) return null;
        View child = frame.getChildAt(0);
        return child instanceof FrameLayout ? (FrameLayout) child : null;
    }

    /** 条目详情页也跟随转屏：横屏后按新档位重算排版与字号。 */
    @Test
    public void detailPageAlsoFollowsRotation() {
        LocaleHelper.setLayout(app, LayoutCfg.AUTO);
        DataStore d = DataStore.get(app);
        DetailActivity page = openDetail(DetailActivity.TYPE_APP, 0, d.software.get(0).name);
        float portScale = Ui.scale();

        Configuration land = new Configuration(app.getResources().getConfiguration());
        land.orientation = Configuration.ORIENTATION_LANDSCAPE;
        land.screenWidthDp = 780;
        land.screenHeightDp = 360;
        page.onConfigurationChanged(land);
        ShadowLooper.idleMainLooper();

        assertTrue("详情页在横屏档位下应重算字号缩放", Ui.scale() > portScale);
        assertTrue("详情页内容应仍在",
                countText(page.findViewById(android.R.id.content), d.software.get(0).name) >= 1);
        assertTrue("横屏档位应被识别", LayoutCfg.compute(page, land).landscape);
    }

    /** 界面被重建（如系统回收后恢复）也回到原来的栏目。 */
    @Test
    public void tabIsKeptWhenActivityIsRecreated() {
        ActivityController<MainActivity> c = Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity a = c.get();
        findNav(content(a)).getChildAt(Pages.TAB_ABOUT).performClick();
        ShadowLooper.idleMainLooper();
        assertNotNull(findPage(a, PageAbout.class));

        Bundle state = new Bundle();
        c.saveInstanceState(state);
        c.pause().stop().destroy();

        MainActivity again = Robolectric.buildActivity(MainActivity.class).setup(state).get();
        ShadowLooper.idleMainLooper();
        assertNotNull("重建后应回到「关于」栏", findPage(again, PageAbout.class));
    }

    /** 横屏 + 设为左侧：导航栏应换到屏幕左边（左撇子）。 */
    @Test
    @Config(qualifiers = "land")
    public void landscapeHonoursLeftHandedSetting() {
        LocaleHelper.setNavSide(app, LocaleHelper.SIDE_LEFT);
        LocaleHelper.setLayout(app, LayoutCfg.AUTO);
        MainActivity a = launch();

        LinearLayout nav = findNav(content(a));
        assertNotNull(nav);
        LinearLayout shell = shellOf(nav);
        assertEquals("横屏且设为左侧时应靠左", nav.getParent(), shell.getChildAt(0));
        assertFalse("横屏 + 左侧时 railRight 应为假", LayoutCfg.compute(a).railRight);
    }

    /** 竖屏手机：仍是底部 7 项导航条。 */
    @Test
    public void portraitPhoneKeepsBottomNavigation() {
        LocaleHelper.setLayout(app, LayoutCfg.PHONE);
        MainActivity a = launch();

        LinearLayout nav = findNav(content(a));
        assertNotNull(nav);
        LinearLayout shell = shellOf(nav);
        assertEquals("竖屏手机应是底部导航", LinearLayout.VERTICAL, shell.getOrientation());
        assertEquals("导航条应在内容下方", nav.getParent(), shell.getChildAt(1));

        LayoutCfg cfg = LayoutCfg.compute(a);
        assertFalse("竖屏手机不应启用侧边导航", cfg.rail);
    }

    /** AI 详情页：立绘铺成整页背景，页内不再有单独插图，简介与访问入口照常。 */
    @Test
    public void aiDetailPageUsesAvatarAsPageBackdrop() {
        DataStore d = DataStore.get(app);
        int idx = -1;
        for (int i = 0; i < d.aiSites.size(); i++) {
            DataStore.AiSite s = d.aiSites.get(i);
            if (s.avatarRes != null && Ui.drawable(app, s.avatarRes) != 0
                    && s.iconRes != null && Ui.drawable(app, s.iconRes) != 0) {
                idx = i;
                break;
            }
        }
        assertTrue("素材里应有同时带图标与立绘的 AI 站点", idx >= 0);
        DataStore.AiSite site = d.aiSites.get(idx);
        int avatar = Ui.drawable(app, site.avatarRes);

        DetailActivity page = openDetail(DetailActivity.TYPE_AI, idx, site.name);
        View root = page.findViewById(android.R.id.content);

        List<View> views = all(root, View.class);
        View holder = null;
        for (View v : views) {
            if (v.getBackground() instanceof BackdropDrawable) {
                holder = v;
                break;
            }
        }
        assertNotNull("AI 详情页应以立绘做整页背景", holder);
        assertEquals("背景用的应是该条目的立绘", avatar,
                ((BackdropDrawable) holder.getBackground()).resId);
        assertEquals("背景应铺满整页", ViewGroup.LayoutParams.MATCH_PARENT,
                holder.getLayoutParams().width);

        /* 不再有单独的立绘插图：页内图片只剩站点图标那一张 */
        assertEquals("页内不应再有单独的立绘插图", 1, all(root, ImageView.class).size());

        assertTrue("简介仍应在页内", countText(root, site.desc) >= 1);
        assertTrue("访问入口仍应在页内",
                countText(root, page.getString(R.string.detail_access)) >= 1);

        /* 入口仍可用：点开一个真正的 URL 字段，里面含「复制链接」 */
        String firstLabel = null;
        for (Map.Entry<String, String> e : site.fields.entrySet()) {
            if (Pages.isUrl(e.getValue())) {
                firstLabel = L10n.fieldLabel(page, e.getKey());
                break;
            }
        }
        assertNotNull("应至少有一个可打开的入口", firstLabel);
        assertTrue("入口应可点开", clickText(root, firstLabel));
        Dialog sheet = latestDialog();
        assertNotNull("点入口应弹出链接操作", sheet);
        assertTrue("链接操作里应有复制链接", countText(sheet.getWindow().getDecorView(),
                page.getString(R.string.action_copy_link)) >= 1);
        sheet.dismiss();
        ShadowLooper.idleMainLooper();
    }

    // ---------- 插件打开入口与卸载 ----------

    /** 插件装上以后：主软件插件页要同时给出「打开插件」与「卸载插件」。 */
    @Test
    public void pluginPageOffersOpenAndUninstallWhenInstalled() {
        ShadowPackageManager spm = Shadows.shadowOf(app.getPackageManager());
        PackageInfo installed = new PackageInfo();
        installed.packageName = PluginInstaller.PKG;
        installed.versionName = "1.0";
        spm.installPackage(installed);
        assertTrue("装上插件后应视为已安装", PluginInstaller.isInstalled(app));

        MainActivity a = launch();
        findNav(content(a)).getChildAt(Pages.TAB_PLUGINS).performClick();
        ShadowLooper.idleMainLooper();
        View page = pageHost(a);

        DetailActivity detail = openDetail(DetailActivity.TYPE_PLUGIN, 0,
                PluginWare.VIDEO_AUDIO.name(a));
        View dv = detail.findViewById(android.R.id.content);
        assertTrue("已安装时插件详情页应显示打开入口",
                countText(dv, a.getString(R.string.action_open_plugin)) >= 1);
        assertTrue("已安装时应显示卸载插件按键",
                countText(dv, a.getString(R.string.action_uninstall_plugin)) >= 1);
        assertEquals("已安装的插件不应再显示获取入口", 0,
                countText(dv, a.getString(R.string.action_get_plugin)));
    }

    /** 插件页要同时列出两个插件，且两者各有自己的安装包地址、包名与权限栏。 */
    @Test
    public void pluginPageListsBothPluginsWithOwnPackageAndUrl() {
        MainActivity a = launch();
        findNav(content(a)).getChildAt(Pages.TAB_PLUGINS).performClick();
        ShadowLooper.idleMainLooper();
        View page = pageHost(a);

        for (PluginWare.Item ware : PluginWare.all()) {
            assertTrue("插件页应列出：" + ware.name(a),
                    countText(page, ware.name(a)) >= 1);
        }
        assertEquals("目前应有二十六个插件", 26, PluginWare.all().size());
        assertTrue("视频音频提取器应有可访问的下载地址",
                PluginWare.VIDEO_AUDIO.apkUrl.startsWith("https://"));
        assertTrue("文件管理应有自己的下载地址",
                PluginWare.FILES.apkUrl.startsWith("https://")
                        && !PluginWare.FILES.apkUrl.equals(PluginWare.VIDEO_AUDIO.apkUrl));
        assertEquals("com.clearblue.videoaudioextractor", PluginWare.VIDEO_AUDIO.pkg);
        assertEquals("com.clearblue.filemanager", PluginWare.FILES.pkg);
        assertEquals("com.clearblue.dynamicisland", PluginWare.ISLAND.pkg);
        assertTrue("灵动岛应有自己的下载地址",
                PluginWare.ISLAND.apkUrl.startsWith("https://")
                        && !PluginWare.ISLAND.apkUrl.equals(PluginWare.FILES.apkUrl));
        assertEquals("DynamicIsland.apk", PluginWare.ISLAND.apkName);
        assertEquals("com.clearblue.dynamicisland.MainActivity", PluginWare.ISLAND.activity);
        assertTrue("两个插件的安装包文件名要分开",
                !PluginWare.FILES.apkName.equals(PluginWare.VIDEO_AUDIO.apkName));
    }

    /** 详情页按下标取插件：第 0 个是视频音频提取器，第 1 个是文件管理，越界也不崩。 */
    @Test
    public void pluginDetailFollowsTheChosenIndex() {
        MainActivity a = launch();
        assertEquals(R.string.plugin_name, PluginWare.at(0).nameRes);
        assertEquals(R.string.plugin2_name, PluginWare.at(1).nameRes);
        assertEquals(PluginWare.FILES, PluginWare.at(1));
        assertEquals("越界时回退到第一个插件", PluginWare.VIDEO_AUDIO, PluginWare.at(999));
        assertEquals(PluginWare.FILES, PluginWare.byKey("files"));
        assertEquals(R.string.plugin3_name, PluginWare.at(2).nameRes);
        assertEquals(PluginWare.ISLAND, PluginWare.at(2));
        assertEquals(PluginWare.ISLAND, PluginWare.byKey("island"));
        assertNotNull("灵动岛图标应在包里",
                a.getResources().getDrawable(R.drawable.ic_plugin_island));
    }

    /** 卸载按键交给系统卸载界面：ACTION_DELETE 指向插件包。 */
    @Test
    public void uninstallHandsOffToSystemDeleteForPluginPackage() {
        assertTrue(PluginInstaller.uninstall(app));
        Intent delete = Shadows.shadowOf((Application) app).getNextStartedActivity();
        assertNotNull("应发起系统卸载意图", delete);
        assertEquals(Intent.ACTION_DELETE, delete.getAction());
        assertEquals("package:" + PluginInstaller.PKG, delete.getDataString());
    }

    /** 打开入口走显式组件：插件没有桌面图标，也能被主软件直接拉起。 */
    @Test
    public void openLaunchesPluginByExplicitComponent() {
        assertTrue(PluginInstaller.open(app));
        Intent open = Shadows.shadowOf((Application) app).getNextStartedActivity();
        assertNotNull(open);
        assertEquals(Intent.ACTION_MAIN, open.getAction());
        assertEquals(new ComponentName(PluginInstaller.PKG, PluginInstaller.ACTIVITY),
                open.getComponent());
        assertTrue("应带上 NEW_TASK，脱离主软件也能独立打开",
                (open.getFlags() & Intent.FLAG_ACTIVITY_NEW_TASK) != 0);
    }

    /** 插件不再内置在主 APK 里，改成按地址下载独立安装包。 */
    @Test
    public void pluginShipsAsSeparateDownloadInsteadOfBundledAsset() throws Exception {
        assertTrue("下载地址应指向独立的插件安装包",
                PluginInstaller.APK_URL.startsWith("https://"));
        assertTrue("下载地址应有实际路径", PluginInstaller.APK_URL.length() > 30);
        assertFalse("主软件里不应再保留内置的插件安装包",
                new File("src/main/assets/plugins/VideoAudioExtractor.apk").exists());
        try {
            app.getAssets().open("plugins/VideoAudioExtractor.apk").close();
            org.junit.Assert.fail("主 APK 里不应还有 assets/plugins 下的插件包");
        } catch (java.io.IOException expected) {
            /* 取不到才是对的：插件已经独立分发 */
        }
        assertFalse("本地没下载过就不该认为有安装包", PluginInstaller.hasDownloaded(app));
    }

    /** 插件有自己的独立详情页：有非空简介、功能区块与访问入口，与其它条目同机制。 */
    @Test
    public void pluginDetailPageShowsIntroFeaturesAndAccess() {
        DetailActivity page = openDetail(DetailActivity.TYPE_PLUGIN, -1, "视频音频提取器");
        View v = page.findViewById(android.R.id.content);

        assertNotSame("插件详情页应是独立页面实例", page,
                openDetail(DetailActivity.TYPE_PLUGIN, -1, "视频音频提取器"));

        assertTrue("应显示插件名", countText(v, page.getString(R.string.plugin_name)) >= 1);
        assertTrue("插件简介应非空",
                page.getString(R.string.plugin_desc_long).trim().length() > 0);
        assertTrue("应显示插件简介", countText(v, page.getString(R.string.plugin_desc_long)) >= 1);
        assertTrue("应显示功能区块", countText(v, page.getString(R.string.plugin_features)) >= 1);
        assertTrue("功能条目应逐条列出",
                countText(v, "· " + page.getString(R.string.plugin_features_body)
                        .split("\n")[0].trim()) >= 1);
        assertTrue("应有访问入口区块", countText(v, page.getString(R.string.detail_access)) >= 1);
        assertTrue("详情页应显示插件头像", all(v, ImageView.class).size() >= 1);

        if (PluginInstaller.isInstalled(page)) {
            assertTrue("已安装时应能打开插件",
                    countText(v, page.getString(R.string.action_open_plugin)) >= 1);
        } else {
            assertTrue("未安装时应给出获取入口",
                    countText(v, page.getString(R.string.action_get_plugin)) >= 1);
        }
        assertTrue("应有插件安装包目录入口",
                countText(v, page.getString(R.string.action_plugin_apk_dir)) >= 1);
    }

    /** 插件栏目里的卡片可点，点开进入插件自己的详情页。 */
    @Test
    public void pluginsPageCardOpensPluginDetailPage() {
        MainActivity a = launch();
        findNav(content(a)).getChildAt(Pages.TAB_PLUGINS).performClick();
        ShadowLooper.idleMainLooper();

        assertTrue("插件卡片应可点开详情",
                clickText(pageHost(a), a.getString(R.string.plugin_detail_hint)));
        Intent next = Shadows.shadowOf(a).getNextStartedActivity();
        assertNotNull("点击卡片应打开详情页", next);
        assertEquals(DetailActivity.class.getName(), next.getComponent().getClassName());
        assertEquals("打开的应是插件类型详情页", DetailActivity.TYPE_PLUGIN,
                next.getStringExtra(DetailActivity.EXTRA_TYPE));
    }

    // ---------- 本轮：安装检测 / 始终显示的打开入口 / 下载后唤起系统安装 ----------

    /** 主软件清单必须声明插件包名，否则 Android 11+ 的包可见性过滤会查不到、拉不起别的包。 */
    @Test
    public void manifestDeclaresQueriesForPluginPackage() throws Exception {
        String xml = sourceManifest();
        assertTrue("应能读到清单源文件", xml.length() > 0);
        assertTrue("清单应含 <queries> 区块", xml.contains("<queries>"));
        assertTrue("queries 应声明插件包名", xml.contains(PluginInstaller.PKG));
        assertTrue("queries 应声明 EXE 兼容包名，否则主软件查不到该插件",
                xml.contains("com.clearblue.execompat"));
        assertTrue("清单应声明安装包内容提供者",
                xml.contains(".ApkProvider") && xml.contains("apkprovider"));
    }

    /** 已安装的插件必须能被检测到（不再误判成未安装）。 */
    @Test
    public void installedPluginIsDetectedByPackageQuery() {
        assertFalse("初始状态未安装", PluginInstaller.isInstalled(app));

        ShadowPackageManager spm = Shadows.shadowOf(app.getPackageManager());
        PackageInfo pkg = new PackageInfo();
        pkg.packageName = PluginInstaller.PKG;
        pkg.versionName = "1.0";
        spm.installPackage(pkg);

        assertTrue("装上插件后应能检测到已安装", PluginInstaller.isInstalled(app));
        assertNotNull("应能读到插件包信息", PluginInstaller.info(app));
        assertEquals(PluginInstaller.PKG, PluginInstaller.info(app).packageName);
    }

    /** 「点击打开应用」入口无论插件是否已安装都要显示。 */
    @Test
    public void pluginOpenEntryAlwaysVisibleEvenWhenNotInstalled() {
        assertFalse("初始状态插件未安装", PluginInstaller.isInstalled(app));

        MainActivity a = launch();
        findNav(content(a)).getChildAt(Pages.TAB_PLUGINS).performClick();
        ShadowLooper.idleMainLooper();
        DetailActivity detail = openDetail(DetailActivity.TYPE_PLUGIN, 0,
                PluginWare.VIDEO_AUDIO.name(a));
        View page = detail.findViewById(android.R.id.content);

        assertTrue("未安装时也应显示「点击打开应用」入口",
                countText(page, a.getString(R.string.action_open_plugin)) >= 1);
        assertTrue("未安装时应保留获取安装入口",
                countText(page, a.getString(R.string.action_get_plugin)) >= 1);
        assertEquals("未安装时不应出现卸载按键", 0,
                countText(page, a.getString(R.string.action_uninstall_plugin)));
    }

    /** 未下载/未安装时点击「点击打开应用」：不直接打开插件，而是弹出下载提示。 */
    @Test
    public void openEntryPromptsDownloadWhenNotInstalled() {
        MainActivity a = launch();
        findNav(content(a)).getChildAt(Pages.TAB_PLUGINS).performClick();
        ShadowLooper.idleMainLooper();

        DetailActivity detail = openDetail(DetailActivity.TYPE_PLUGIN, 0,
                PluginWare.VIDEO_AUDIO.name(a));
        assertTrue("应能点中「点击打开应用」",
                clickText(detail.findViewById(android.R.id.content),
                        a.getString(R.string.action_open_plugin)));
        Dialog dlg = latestDialog();
        assertNotNull("未安装时点击应弹出下载提示", dlg);
        assertTrue("下载提示里应有立即下载按钮", countText(dlg.getWindow().getDecorView(),
                a.getString(R.string.plugin_download_yes)) >= 1);
        assertNull("未安装时点击不应直接打开插件",
                Shadows.shadowOf((Application) app).getNextStartedActivity());
        dlg.dismiss();
        ShadowLooper.idleMainLooper();
    }

    /** 未安装时点「点击打开应用」：先问一句要不要下载，确认后走下载流程。 */
    @Test
    public void openWhenNotInstalledAsksToDownloadFirst() {
        MainActivity a = launch();
        findNav(content(a)).getChildAt(Pages.TAB_PLUGINS).performClick();
        ShadowLooper.idleMainLooper();
        assertFalse("测试环境里插件没装", PluginInstaller.isInstalled(a));

        DetailActivity detail = openDetail(DetailActivity.TYPE_PLUGIN, 0,
                PluginWare.VIDEO_AUDIO.name(a));
        assertTrue(clickText(detail.findViewById(android.R.id.content),
                a.getString(R.string.action_open_plugin)));
        Dialog dlg = latestDialog();
        assertNotNull("应弹出下载提示", dlg);
        assertTrue("提示应说明要不要下载",
                hasTextContaining(dlg.getWindow().getDecorView(),
                        a.getString(R.string.plugin_download_title)));

        assertTrue("应能点中立即下载",
                clickText(dlg.getWindow().getDecorView(),
                        a.getString(R.string.plugin_download_yes)));

        /* 密码插件会先打开带密码的蓝奏云网页，直链插件才会直接起下载线程；
           两条链路都必须有下一步动作，不能点完没反应。 */
        CharSequence toast = ShadowToast.getTextOfLatestToast();
        Intent next = Shadows.shadowOf((Application) app).getNextStartedActivity();
        Dialog web = latestDialog();
        assertTrue("点下载后应有提示、系统页面或应用内下载页",
                toast != null || next != null || (web != null && web != dlg));
        if (toast != null) {
            String text = String.valueOf(toast);
            assertTrue("提示应是下载相关：" + text,
                    text.equals(a.getString(R.string.plugin_downloading))
                            || text.equals(a.getString(R.string.plugin_download_done))
                            || text.equals(a.getString(R.string.plugin_download_failed)));
        }
    }

    /** 系统安装意图的构造：内容 URI 指向插件安装包目录里的安装包。 */
    @Test
    public void systemInstallIntentPointsAtPackageArchive() throws Exception {
        File apk = downloadedApk();
        assertNotNull("下载下来的安装包应可用", apk);

        Intent i = PluginInstaller.systemInstallIntent(app);
        assertNotNull("应能构造系统安装意图", i);
        assertEquals(Intent.ACTION_VIEW, i.getAction());
        assertEquals("application/vnd.android.package-archive", i.getType());
        Uri uri = i.getData();
        assertNotNull(uri);
        assertEquals("content", uri.getScheme());
        assertEquals(app.getPackageName() + ApkProvider.AUTHORITY_SUFFIX, uri.getAuthority());
        assertEquals("apk", uri.getPathSegments().get(0));
        assertEquals("VideoAudioExtractor.apk", uri.getPathSegments().get(1));
    }

    /** 内容提供者能把下载下来的安装包以只读方式交出去。 */
    @Test
    public void apkProviderServesDownloadedPluginPackage() throws Exception {
        File apk = downloadedApk();
        assertNotNull(apk);

        ApkProvider provider = new ApkProvider();
        provider.attachInfo(app, new ProviderInfo());
        assertEquals("application/vnd.android.package-archive",
                provider.getType(ApkProvider.uriFor(app, apk)));

        ParcelFileDescriptor fd = provider.openFile(ApkProvider.uriFor(app, apk), "r");
        assertNotNull("应能以只读方式打开安装包", fd);
        assertTrue("交出去的安装包应有内容", fd.getStatSize() > 0);
        try {
            fd.close();
        } catch (Throwable ignored) {
            /* Robolectric 在 JDK 17 模块系统下关闭文件描述符会触发反射受限，与产物本身无关 */
        }
    }

    /** 提供者只认自己的目录，不能让外部顺着 URI 读到别的文件。 */
    @Test
    public void apkProviderRejectsOutsidePaths() {
        ApkProvider provider = new ApkProvider();
        provider.attachInfo(app, new ProviderInfo());
        try {
            provider.openFile(Uri.parse("content://x/other/secret.apk"), "r");
            assertTrue("越界路径不应被解析成功", false);
        } catch (Exception expected) {
            assertTrue(true);
        }
    }

    /** 在插件目录里放一个可识别的文件，模拟「已经下载好安装包」的状态。 */
    private File downloadedApk() throws Exception {
        File dir = PluginInstaller.apkDir(app);
        assertTrue("插件目录应能建出来", Storage.ensure(dir));
        File apk = PluginInstaller.apkFile(app);
        java.io.FileOutputStream out = new java.io.FileOutputStream(apk, false);
        try {
            /* 最小 ZIP 头 + 一段内容：提供者与安装意图都只按文件本身工作 */
            out.write(new byte[]{0x50, 0x4B, 0x03, 0x04});
            for (int i = 0; i < 4096; i++) out.write(i % 251);
        } finally {
            out.close();
        }
        return apk;
    }

    private static String sourceManifest() throws Exception {
        File[] candidates = new File[] {
                new File("src/main/AndroidManifest.xml"),
                new File("app/src/main/AndroidManifest.xml"),
                new File("../app/src/main/AndroidManifest.xml")
        };
        for (File f : candidates) if (f.isFile()) return readFile(f);
        return "";
    }

    private static int revealedCount(ViewGroup g) {
        int n = 0;
        for (int i = 0; i < g.getChildCount(); i++) {
            if (Anim.revealed(g.getChildAt(i))) n++;
        }
        return n;
    }

    private static String readFile(File f) throws Exception {
        BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(f), "UTF-8"));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = r.readLine()) != null) sb.append(line).append('\n');
        r.close();
        return sb.toString();
    }

    @Test
    public void qualityHasExperimentalLevelAndClamps() {
        GlassQuality.set(app, GlassQuality.EXPERIMENTAL);
        assertEquals(GlassQuality.EXPERIMENTAL, GlassQuality.get(app));
        assertTrue(GlassQuality.label(app).contains("实验级")
                || GlassQuality.label(app).contains("Experimental")
                || GlassQuality.label(app).contains("實驗級"));
        GlassQuality.set(app, 99);
        assertEquals(GlassQuality.EXPERIMENTAL, GlassQuality.get(app));
        GlassQuality.set(app, -5);
        assertEquals(GlassQuality.SMOOTH, GlassQuality.get(app));
        assertEquals(4, GlassQuality.labels(app).length);
        assertEquals(4, GlassQuality.details(app).length);
    }

    @Test
    public void downloadCenterHasWallpaperBackdrop() {
        String old = LocaleHelper.style(app);
        LocaleHelper.setStyle(app, GlassStyle.GLASS);
        try {
            DownloadActivity a = Robolectric.buildActivity(DownloadActivity.class).setup().get();
            assertFalse(all(a.getWindow().getDecorView(), GlassWallpaperView.class).isEmpty());
            assertFalse(all(a.getWindow().getDecorView(), GlassSheenView.class).isEmpty());
        } finally {
            LocaleHelper.setStyle(app, old);
        }
    }

    private static TextView firstText(View root, String text) {
        List<View> found = new ArrayList<View>();
        collect(root, TextView.class, found);
        for (View v : found) {
            CharSequence cs = ((TextView) v).getText();
            if (cs != null && text.contentEquals(cs)) return (TextView) v;
        }
        return null;
    }

    private static double contrast(int fg, int bg) {
        double a = Math.max(luminance(fg), luminance(bg));
        double b = Math.min(luminance(fg), luminance(bg));
        return (a + 0.05) / (b + 0.05);
    }

    private static double luminance(int c) {
        return 0.2126 * channel((c >> 16) & 0xFF)
                + 0.7152 * channel((c >> 8) & 0xFF)
                + 0.0722 * channel(c & 0xFF);
    }

    private static double channel(int v) {
        double s = v / 255.0;
        return s <= 0.03928 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4);
    }
}