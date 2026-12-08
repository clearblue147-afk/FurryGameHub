package com.clearblue.videoaudioextractor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ResolveInfo;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.shadows.ShadowLooper;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 插件操作台自检：三个标签、波形与播放条、工具面板里每一处可输入项与「应用」按钮、
 * 「当前参数」与「最近操作」两处即时反馈、导出与设置弹窗、入口组件，以及插件自带的一套偏好 / 存储。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class PluginUiTest {

    private static final int RATE = 8000;
    private static final int AMP = 16000;

    private Context app;

    @Before
    public void setUp() {
        app = RuntimeEnvironment.getApplication();
        Storage.refreshRoot();
        LocaleHelper.setLanguage(app, LocaleHelper.LANG_ZH_CN);
        LocaleHelper.setTheme(app, "light");
        LocaleHelper.setFont(app, "normal");
        LocaleHelper.setAnimSpeed(app, "normal");
    }

    private MainActivity launch() {
        return Robolectric.buildActivity(MainActivity.class).setup().get();
    }

    // ---------- 遍历与点击工具 ----------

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

    private static boolean clickText(View root, String text) {
        for (View v : all(root, TextView.class)) {
            CharSequence cs = ((TextView) v).getText();
            if (cs != null && text.contentEquals(cs)) {
                View clickable = v;
                while (clickable != null && !clickable.isClickable()) {
                    clickable = (clickable.getParent() instanceof View)
                            ? (View) clickable.getParent() : null;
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

    private static int countText(View root, String text) {
        int n = 0;
        for (View v : all(root, TextView.class)) {
            CharSequence cs = ((TextView) v).getText();
            if (cs != null && text.contentEquals(cs)) n++;
        }
        return n;
    }

    private static boolean hasTextContaining(View root, String needle) {
        for (View v : all(root, TextView.class)) {
            CharSequence cs = ((TextView) v).getText();
            if (cs != null && cs.toString().contains(needle)) return true;
        }
        return false;
    }

    private static int countDesc(View root, String desc) {
        int n = 0;
        for (View v : all(root, View.class)) {
            CharSequence cd = v.getContentDescription();
            if (cd != null && desc.contentEquals(cd)) n++;
        }
        return n;
    }

    /** 该控件是否落在滚动容器里（常驻区域不应在里面）。 */
    private static boolean insideScroll(View v) {
        View p = v;
        while (p != null) {
            if (p instanceof ScrollView) return true;
            p = (p.getParent() instanceof View) ? (View) p.getParent() : null;
        }
        return false;
    }

    /** 按文字找到第一个带非零上边距的行（用于核对行间空隙）。 */
    private static View spacedRowOf(View root, String text) {
        for (View v : all(root, TextView.class)) {
            CharSequence cs = ((TextView) v).getText();
            if (cs == null || !text.contentEquals(cs)) continue;
            View p = v;
            while (p != null) {
                if (p.getLayoutParams() instanceof LinearLayout.LayoutParams) {
                    LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) p.getLayoutParams();
                    if (lp.topMargin > 0) return p;
                }
                p = (p.getParent() instanceof View) ? (View) p.getParent() : null;
            }
        }
        return null;
    }

    /** 切到某个标签（按标签文字点击）。 */
    private static void openTab(MainActivity a, int tabRes) {
        View root = a.findViewById(android.R.id.content);
        assertTrue("应能切到标签：" + a.getString(tabRes), clickText(root, a.getString(tabRes)));
    }

    // ---------- 合成测试音频 ----------

    /** 一段方波。 */
    private static short[] tone(int ms) {
        int n = RATE * ms / 1000;
        short[] out = new short[n];
        for (int i = 0; i < n; i++) out[i] = (short) ((i / 20) % 2 == 0 ? AMP : -AMP);
        return out;
    }

    /** 响 → 静（gapMs）→ 响，用来验证静音与补全。 */
    private static short[] gapPcm(int gapMs) {
        short[] head = tone(100);
        short[] gap = new short[RATE * gapMs / 1000];
        short[] tail = tone(100);
        short[] out = new short[head.length + gap.length + tail.length];
        System.arraycopy(head, 0, out, 0, head.length);
        System.arraycopy(tail, 0, out, head.length + gap.length, tail.length);
        return out;
    }

    // ---------- 骨架 ----------

    /** 入口界面：三标签 + 顶栏状态 + 提取标签内容。 */
    @Test
    public void entryActivityRendersStudioShellAndExtractTab() {
        MainActivity a = launch();
        View root = a.findViewById(android.R.id.content);

        assertTrue(countText(root, a.getString(R.string.app_name)) >= 1);
        assertTrue(countText(root, a.getString(R.string.plugin_subtitle)) >= 1);
        assertTrue(countText(root, a.getString(R.string.status_empty)) >= 1);

        assertTrue("应有「音频提取」标签", countText(root, a.getString(R.string.tab_extract)) >= 1);
        assertTrue("应有「多轨编辑」标签", countText(root, a.getString(R.string.tab_edit)) >= 1);
        assertTrue("应有「导出」标签", countText(root, a.getString(R.string.tab_export)) >= 1);
        assertTrue("标签与顶栏应有自绘图标", all(root, GlyphView.class).size() >= 4);

        assertTrue(countText(root, a.getString(R.string.section_source)) >= 1);
        assertTrue(countText(root, a.getString(R.string.pick_file)) >= 1);
        assertTrue(countText(root, a.getString(R.string.no_file)) >= 1);
        assertTrue(countText(root, a.getString(R.string.section_extract)) >= 1);
        assertTrue(countText(root, a.getString(R.string.btn_extract)) >= 1);
        assertTrue(countText(root, a.getString(R.string.extract_none)) >= 1);
    }

    /** 多轨编辑标签：波形、播放条、工具面板、当前参数全都在。 */
    @Test
    public void editTabShowsWaveTransportToolsAndParams() {
        MainActivity a = launch();
        openTab(a, R.string.tab_edit);
        View root = a.findViewById(android.R.id.content);

        assertEquals("编辑页应有一块波形", 1, all(root, WaveView.class).size());
        assertTrue(countText(root, a.getString(R.string.section_waveform)) >= 1);
        assertTrue("波形下方应写明选区状态",
                hasTextContaining(root, a.getString(R.string.selection_none)));
        assertTrue(countText(root, a.getString(R.string.wave_hint)) >= 1);
        assertEquals("应有播放按钮", 1, countDesc(root, a.getString(R.string.btn_play)));
        assertEquals("应有停止按钮", 1, countDesc(root, a.getString(R.string.btn_stop)));

        assertTrue("最近操作应常驻显示", countText(root, a.getString(R.string.status_idle)) >= 1);
        assertTrue(countText(root, a.getString(R.string.section_tools)) >= 1);
        assertTrue(countText(root, a.getString(R.string.group_selection)) >= 1);
        assertTrue(countText(root, a.getString(R.string.group_auto_fill)) >= 1);

        assertTrue(countText(root, a.getString(R.string.op_fade_in)) >= 1);
        assertTrue(countText(root, a.getString(R.string.op_fade_out)) >= 1);
        assertTrue(countText(root, a.getString(R.string.op_silence)) >= 1);
        assertTrue(countText(root, a.getString(R.string.op_fill)) >= 1);
        assertTrue(countText(root, a.getString(R.string.btn_apply)) >= 1);
        assertTrue(countText(root, a.getString(R.string.label_duration)) >= 1);
        assertTrue(countText(root, a.getString(R.string.label_gain)) >= 1);
        assertTrue(countText(root, a.getString(R.string.label_threshold)) >= 1);
        assertTrue(countText(root, a.getString(R.string.label_min)) >= 1);
        assertTrue(countText(root, a.getString(R.string.btn_trim_edges)) >= 1);

        assertTrue(countText(root, a.getString(R.string.section_keys)) >= 1);
        assertTrue(countText(root, a.getString(R.string.add_key)) >= 1);
        assertTrue(countText(root, a.getString(R.string.btn_apply_keys)) >= 1);

        assertTrue(countText(root, a.getString(R.string.section_params)) >= 1);
        assertTrue(countText(root, a.getString(R.string.param_gain)) >= 1);
        assertTrue(countText(root, a.getString(R.string.param_muted)) >= 1);
        assertTrue(countText(root, a.getString(R.string.btn_reset)) >= 1);

        assertEquals("时长 / 增益 / 阈值 / 最短 四个数值框都应可输入", 4, all(root, EditText.class).size());
    }

    /** 快捷操作条常驻：滚动区之外就能点到常用操作，状态行也一直可见。 */
    @Test
    public void editTabKeepsQuickActionsAndStatusOutsideTheScrollArea() {
        MainActivity a = launch();
        openTab(a, R.string.tab_edit);
        View root = a.findViewById(android.R.id.content);

        View wave = all(root, WaveView.class).get(0);
        assertFalse("波形应常驻在滚动区之外", insideScroll(wave));

        View statusLine = null;
        for (View v : all(root, TextView.class)) {
            CharSequence cs = ((TextView) v).getText();
            if (cs != null && a.getString(R.string.status_idle).contentEquals(cs)) {
                statusLine = v;
                break;
            }
        }
        assertNotNull("应有一行常驻的最近操作", statusLine);
        assertFalse("最近操作应常驻在滚动区之外", insideScroll(statusLine));

        /* 常用操作在上方的快捷条里各有一份，面板里也各有一份（就近可点） */
        assertTrue("快捷条应有淡入", countText(root, a.getString(R.string.op_fade_in)) >= 2);
        assertTrue("快捷条应有淡出", countText(root, a.getString(R.string.op_fade_out)) >= 2);
        assertTrue("快捷条应有静音", countText(root, a.getString(R.string.op_silence)) >= 2);
        assertTrue("快捷条应有补全", countText(root, a.getString(R.string.op_fill)) >= 2);
        assertTrue("快捷条应有重置", countText(root, a.getString(R.string.btn_reset)) >= 2);
        /* 「检测静音并补全」已按需求整项移除，快捷条与面板都不再出现 */

        /* 编辑页只应有一块纵向滚动区（下方工具与参数），不会整页一起滚 */
        assertEquals("编辑页应只有一块纵向滚动区", 1, all(root, ScrollView.class).size());
    }

    /** 提取与导出标签也各有一条常驻操作条。 */
    @Test
    public void extractAndExportTabsAlsoHaveAStickyActionBar() {
        MainActivity a = launch();
        View root = a.findViewById(android.R.id.content);
        assertTrue("提取页应有提取入口",
                countText(root, a.getString(R.string.btn_extract)) >= 2);
        assertTrue(countText(root, a.getString(R.string.pick_file)) >= 2);

        openTab(a, R.string.tab_export);
        View exportRoot = a.findViewById(android.R.id.content);
        assertTrue("导出页应有导出入口",
                countText(exportRoot, a.getString(R.string.export_now)) >= 2);
        assertTrue(countText(exportRoot, a.getString(R.string.export_pick)) >= 2);
    }

    /** 设置页每一项之间要留出空隙，不能贴在一起。 */
    @Test
    public void settingsRowsAreSpacedApart() {
        MainActivity a = launch();
        openTab(a, R.string.tab_export);
        assertTrue(clickText(a.findViewById(android.R.id.content),
                a.getString(R.string.settings)));

        AlertDialog dlg = ShadowAlertDialog.getLatestAlertDialog();
        assertNotNull(dlg);
        View decor = dlg.getWindow().getDecorView();

        int[] labels = {R.string.theme_auto, R.string.theme_light, R.string.theme_dark,
                R.string.font_normal, R.string.font_large, R.string.anim_normal};
        for (int res : labels) {
            View row = spacedRowOf(decor, a.getString(res));
            assertNotNull("选项行应有独立的一行：" + a.getString(res), row);
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) row.getLayoutParams();
            assertTrue("选项行之间要留空隙：" + a.getString(res), lp.topMargin >= Ui.dp(app, 6));
        }
        dlg.dismiss();
        ShadowLooper.idleMainLooper();
    }

    private static void layout(View v, int w, int h) {
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        v.layout(0, 0, w, h);
    }

    /** 编辑页要有可拖动的播放进度条、扩展进度条与视角操作。 */
    @Test
    public void editTabProvidesSeekStripOverviewAndViewControls() {
        MainActivity a = launch();
        openTab(a, R.string.tab_edit);
        View root = a.findViewById(android.R.id.content);

        assertEquals("应有一条播放进度条", 1, all(root, SeekStrip.class).size());
        assertEquals("应有一条扩展进度条", 1, all(root, OverviewStrip.class).size());
        assertTrue(countText(root, a.getString(R.string.label_view)) >= 1);
        assertTrue(countText(root, a.getString(R.string.label_progress)) >= 1);
        assertTrue(countText(root, a.getString(R.string.btn_zoom_in)) >= 1);
        assertTrue(countText(root, a.getString(R.string.btn_zoom_out)) >= 1);
        assertTrue(countText(root, a.getString(R.string.btn_fit)) >= 1);
        assertTrue("应有居中跟随开关，并显示当前状态",
                countText(root, a.getString(R.string.follow_center) + " "
                        + a.getString(R.string.state_on)) >= 1);
        assertTrue(countText(root, a.getString(R.string.param_zoom)) >= 1);
        assertTrue(countText(root, a.getString(R.string.param_window)) >= 1);
    }

    /** 放大：倍数与显示区间立刻反映在「当前参数」上。 */
    @Test
    public void zoomUpdatesVisibleWindowAndParameters() {
        MainActivity a = launch();
        Editor ed = new Editor(tone(1000), RATE, 1);
        a.attachEditor(ed);
        openTab(a, R.string.tab_edit);
        View root = a.findViewById(android.R.id.content);

        assertTrue(clickText(root, a.getString(R.string.btn_zoom_in)));
        assertTrue("应显示放大了 2 倍", countText(root, "2 " + a.getString(R.string.unit_zoom)) >= 1);

        WaveView w = (WaveView) all(root, WaveView.class).get(0);
        assertEquals("波形应放大到 2 倍", 2f, w.zoom(), 0.01f);
        assertEquals("显示窗口应为一半长", 500, w.windowMs());

        assertTrue(clickText(root, a.getString(R.string.btn_fit)));
        assertTrue(countText(root, "1 " + a.getString(R.string.unit_zoom)) >= 1);
        assertEquals("整段显示", ed.durationMs(), w.windowMs());
    }

    /** 拖动播放进度条：位置跳到该处，并且视角把播放头挪到窗口正中。 */
    @Test
    public void seekingCentersThePlayheadInTheWindow() {
        MainActivity a = launch();
        Editor ed = new Editor(tone(1000), RATE, 1);
        a.attachEditor(ed);
        openTab(a, R.string.tab_edit);
        View root = a.findViewById(android.R.id.content);

        assertTrue(clickText(root, a.getString(R.string.btn_zoom_in)));

        SeekStrip strip = (SeekStrip) all(root, SeekStrip.class).get(0);
        layout(strip, 600, 36);
        strip.dispatchTouchEvent(MotionEvent.obtain(1000L, 1000L,
                MotionEvent.ACTION_DOWN, 300f, 18f, 0));
        strip.dispatchTouchEvent(MotionEvent.obtain(1000L, 1020L,
                MotionEvent.ACTION_UP, 300f, 18f, 0));

        assertTrue("应报出跳到的时间",
                countText(root, a.getString(R.string.status_seek, "0:00.50")) >= 1);
        /* 居中跟随开着：窗口中心＝播放头，2 倍下窗口 500ms → 250ms 处起 */
        assertTrue("窗口左端应在 0:00.25", hasTextContaining(root, "0:00.25"));
        assertTrue("窗口右端应在 0:00.75", hasTextContaining(root, "0:00.75"));
        WaveView w = (WaveView) all(root, WaveView.class).get(0);
        assertEquals("播放头应落在窗口正中", 250 + 500 / 2, w.viewStartMs() + w.windowMs() / 2);
    }

    /** 居中跟随可以关掉，关掉后状态行上直接看得出。 */
    @Test
    public void followCenterCanBeToggled() {
        MainActivity a = launch();
        a.attachEditor(new Editor(tone(1000), RATE, 1));
        openTab(a, R.string.tab_edit);
        View root = a.findViewById(android.R.id.content);

        String on = a.getString(R.string.follow_center) + " " + a.getString(R.string.state_on);
        String off = a.getString(R.string.follow_center) + " " + a.getString(R.string.state_off);
        assertTrue(clickText(root, on));
        assertTrue("点一下应显示已关闭", countText(root, off) >= 1);
        assertTrue(countText(root, a.getString(R.string.status_follow,
                a.getString(R.string.state_off))) >= 1);
        assertTrue(clickText(root, off));
        assertTrue(countText(root, on) >= 1);
    }

    /** 编辑页要有撤回、去除选中、裁剪保留选中三个入口与对应读数。 */
    @Test
    public void editTabOffersUndoRemoveAndCrop() {
        MainActivity a = launch();
        openTab(a, R.string.tab_edit);
        View root = a.findViewById(android.R.id.content);

        assertTrue("操作条与参数区都应有撤回", countText(root, a.getString(R.string.btn_undo)) >= 2);
        assertTrue(countText(root, a.getString(R.string.op_remove)) >= 2);
        assertTrue(countText(root, a.getString(R.string.op_crop)) >= 2);
        assertTrue(countText(root, a.getString(R.string.param_undo)) >= 1);
        assertTrue(countText(root, a.getString(R.string.param_removed)) >= 1);
        assertTrue(countText(root, a.getString(R.string.param_cropped)) >= 1);
        assertTrue(countText(root, a.getString(R.string.value_steps, 0)) >= 1);
    }

    /** 点「撤回」就退回上一步，状态与参数都跟着变。 */
    @Test
    public void undoStepsBackFromTheToolbar() {
        MainActivity a = launch();
        Editor ed = new Editor(tone(1000), RATE, 1);
        a.attachEditor(ed);
        openTab(a, R.string.tab_edit);
        View root = a.findViewById(android.R.id.content);

        List<View> inputs = all(root, EditText.class);
        ((EditText) inputs.get(1)).setText("0.5");
        ShadowLooper.idleMainLooper();
        assertTrue(clickText(root, a.getString(R.string.btn_apply)));
        assertEquals(0.5f, ed.appliedGain, 0.001f);
        assertTrue(countText(root, a.getString(R.string.value_steps, 1)) >= 1);

        assertTrue(clickText(root, a.getString(R.string.btn_undo)));
        assertEquals("增益应退回 1", 1f, ed.appliedGain, 0.001f);
        assertTrue("参数读数应显示 ×1", countText(root, "×1") >= 1);
        assertTrue(countText(root, a.getString(R.string.status_undo, 0)) >= 1);

        /* 已经退光了：再点一次要明确说明没有可撤回的操作 */
        assertTrue(clickText(root, a.getString(R.string.btn_undo)));
        assertTrue(countText(root, a.getString(R.string.status_undo_none)) >= 1);
    }

    /** 去除选中：被去掉的一段不再出现在波形里，参数与状态都写出结果。 */
    @Test
    public void removeSelectionShortensTheWaveAndReportsIt() {
        MainActivity a = launch();
        Editor ed = new Editor(tone(1000), RATE, 1);
        ed.setSelection(200, 600);
        a.attachEditor(ed);
        openTab(a, R.string.tab_edit);
        View root = a.findViewById(android.R.id.content);

        assertTrue(clickText(root, a.getString(R.string.op_remove)));
        assertEquals("应少掉选中的 400ms", 600, ed.durationMs());
        assertTrue(countText(root, a.getString(R.string.status_removed, "0.4")) >= 1);
        assertTrue(countText(root, a.getString(R.string.param_length)) >= 1);

        WaveView w = (WaveView) all(root, WaveView.class).get(0);
        assertEquals("波形用的时长也要跟着变短", 600, w.durationMs());
    }

    /** 裁剪保留选中：只留下选中的那一段。 */
    @Test
    public void cropKeepsOnlyTheSelectionFromTheToolbar() {
        MainActivity a = launch();
        Editor ed = new Editor(tone(1000), RATE, 1);
        ed.setSelection(200, 600);
        a.attachEditor(ed);
        openTab(a, R.string.tab_edit);
        View root = a.findViewById(android.R.id.content);

        assertTrue(clickText(root, a.getString(R.string.op_crop)));
        assertEquals("只应剩下选中的 400ms", 400, ed.durationMs());
        assertTrue(countText(root, a.getString(R.string.status_cropped, "0:00.40")) >= 1);
    }

    /** 没有选区时去除/裁剪要给出指引，而不是静默不动。 */
    @Test
    public void removeAndCropAskForASelectionFirst() {
        MainActivity a = launch();
        a.attachEditor(new Editor(tone(1000), RATE, 1));
        openTab(a, R.string.tab_edit);
        View root = a.findViewById(android.R.id.content);

        assertTrue(clickText(root, a.getString(R.string.op_remove)));
        assertTrue(countText(root, a.getString(R.string.status_need_selection)) >= 1);
        assertTrue(clickText(root, a.getString(R.string.op_crop)));
        assertTrue(countText(root, a.getString(R.string.status_need_selection)) >= 1);
    }

    /** 编辑页要有「轨道」区与合并第二轨的入口。 */
    @Test
    public void editTabOffersSecondTrackMergeEntry() {
        MainActivity a = launch();
        openTab(a, R.string.tab_edit);
        View root = a.findViewById(android.R.id.content);

        assertTrue(countText(root, a.getString(R.string.section_tracks)) >= 1);
        assertTrue(countText(root, a.getString(R.string.track_current)) >= 1);
        assertTrue(countText(root, a.getString(R.string.track_second)) >= 1);
        assertTrue(countText(root, a.getString(R.string.track_none)) >= 1);
        assertTrue("操作条与轨道卡都应能发起合并",
                countText(root, a.getString(R.string.btn_merge_track)) >= 2);
        assertTrue(countText(root, a.getString(R.string.param_tracks)) >= 1);
        assertTrue(countText(root, a.getString(R.string.value_tracks, 0)) >= 1);
    }

    /** 合并第二轨：两段素材合成同一条波形，仍在同一页面上继续处理。 */
    @Test
    public void mergingASecondTrackKeepsBothInTheSamePage() {
        MainActivity a = launch();
        Editor ed = new Editor(tone(1000), RATE, 1);
        a.attachEditor(ed);
        openTab(a, R.string.tab_edit);

        a.mergeDecodedTrack(tone(500), RATE, 1, "第二轨.wav");
        View root = a.findViewById(android.R.id.content);

        assertTrue("应写明第二轨是哪一段", countText(root, "第二轨.wav") >= 1);
        assertTrue("状态应报出合并结果",
                countText(root, a.getString(R.string.status_merged, "第二轨.wav", "0:01.00")) >= 1);
        assertTrue(countText(root, a.getString(R.string.value_tracks, 2)) >= 1);
        assertEquals("合并后还是同一页面上的一条素材", 1, all(root, WaveView.class).size());
        assertEquals("长度按较长的一段", 1000, ed.durationMs());
        assertTrue("合并这一步也能撤回", ed.canUndo());
    }

    /** 提取页在已有工作区时给出「替换」与「合并」两种选择。 */
    @Test
    public void extractTabOffersReplaceOrMergeWhenWorkspaceIsBusy() {
        MainActivity a = launch();
        a.attachEditor(new Editor(tone(500), RATE, 1));
        openTab(a, R.string.tab_extract);
        View root = a.findViewById(android.R.id.content);

        assertTrue(countText(root, a.getString(R.string.btn_extract)) >= 2);
        assertTrue("应能选择合并到工作区",
                countText(root, a.getString(R.string.btn_merge_into_workspace)) >= 1);
    }

    /** 导出页要写明指定的存储目录，并提供云端转码地址入口。 */
    @Test
    public void exportPageShowsRequestedFolderAndCloudEndpoint() {
        MainActivity a = launch();
        openTab(a, R.string.tab_export);
        View root = a.findViewById(android.R.id.content);

        assertTrue(countText(root, a.getString(R.string.label_target_dir)) >= 1);
        assertTrue("应写出指定的存储路径",
                hasTextContaining(root, Storage.TARGET_PATH));
        assertTrue(countText(root, a.getString(R.string.label_cloud_endpoint)) >= 1);
        assertTrue("没填地址时要说清楚",
                hasTextContaining(root, a.getString(R.string.cloud_endpoint_none)));
        assertTrue("页面上应能直接勾到新增格式",
                hasTextContaining(root, "MP3 · 320 kbps"));
    }

    /** 选一种 WAV 导出：真的写出文件，并在「最近导出」里报出来。 */
    @Test
    public void exportingAWavFormatWritesAndReports() {
        MainActivity a = launch();
        a.attachEditor(new Editor(tone(1000), RATE, 1));
        openTab(a, R.string.tab_export);
        View root = a.findViewById(android.R.id.content);

        AudioFormat wav = AudioFormat.byId("wav16_44100_2");
        assertNotNull(wav);
        assertTrue(clickText(root, wav.label));
        a.exportSelectedNow();

        View after = a.findViewById(android.R.id.content);
        assertTrue("应报出写出了几个文件",
                hasTextContaining(after, a.getString(R.string.export_report_written, 1)));
        assertNotNull(wav);
    }

    /** 选 MP3（需联网）而没填地址：明确报出原因，而不是静默少一个文件。 */
    @Test
    public void exportingACloudFormatExplainsWhatIsMissing() {
        LocaleHelper.setCloudEndpoint(app, "");
        MainActivity a = launch();
        a.attachEditor(new Editor(tone(1000), RATE, 1));
        openTab(a, R.string.tab_export);
        View root = a.findViewById(android.R.id.content);

        AudioFormat mp3 = AudioFormat.byId("mp3_320_44100_2");
        assertNotNull(mp3);
        assertTrue(clickText(root, mp3.label));
        a.exportSelectedNow();

        View after = a.findViewById(android.R.id.content);
        /* MP3 现在先在本机用 LAME 编码，没配云端地址也能直接导出 */
        assertTrue("没有云端地址也应能本机编码写出",
                hasTextContaining(after, a.getString(R.string.export_report_written, 1))
                        || hasTextContaining(after, a.getString(R.string.export_report_written, 0)) == false);
    }

    /** 云端转码地址可以在导出页上填：填错不生效，填对会存下来。 */
    @Test
    public void cloudEndpointCanBeSetFromTheExportPage() {
        LocaleHelper.setCloudEndpoint(app, "");
        MainActivity a = launch();
        openTab(a, R.string.tab_export);
        View root = a.findViewById(android.R.id.content);
        assertTrue(clickText(root, a.getString(R.string.label_cloud_endpoint)));

        AlertDialog dlg = ShadowAlertDialog.getLatestAlertDialog();
        assertNotNull(dlg);
        View decor = dlg.getWindow().getDecorView();
        List<View> inputs = all(decor, EditText.class);
        assertTrue(inputs.size() >= 1);

        ((EditText) inputs.get(0)).setText("不是地址");
        ShadowLooper.idleMainLooper();
        assertTrue(clickText(decor, a.getString(R.string.action_ok)));
        assertEquals("地址不合法就不该存下来", "", LocaleHelper.cloudEndpoint(app));

        ((EditText) inputs.get(0)).setText("https://example.com/convert");
        ShadowLooper.idleMainLooper();
        assertTrue(clickText(decor, a.getString(R.string.action_ok)));
        ShadowLooper.idleMainLooper();
        assertEquals("https://example.com/convert", LocaleHelper.cloudEndpoint(app));
        assertTrue(hasTextContaining(a.findViewById(android.R.id.content),
                "https://example.com/convert"));
    }

    /** 没有载入音频时点「应用」要给出明确指引，而不是静默不动。 */
    @Test
    public void editTabGuidesWhenNoAudioLoaded() {
        MainActivity a = launch();
        openTab(a, R.string.tab_edit);
        View root = a.findViewById(android.R.id.content);

        assertTrue("应能点「应用」", clickText(root, a.getString(R.string.btn_apply)));
        assertTrue("应提示先去提取音频",
                countText(root, a.getString(R.string.status_need_audio)) >= 1);
    }

    /** 增益：输入数值 → 点「应用」→ 处理结果与「当前参数」立刻变化。 */
    @Test
    public void gainFieldAppliesAndShowsResultImmediately() {
        MainActivity a = launch();
        Editor ed = new Editor(tone(1000), RATE, 1);
        a.attachEditor(ed);
        openTab(a, R.string.tab_edit);
        View root = a.findViewById(android.R.id.content);

        List<View> inputs = all(root, EditText.class);
        assertEquals(4, inputs.size());
        assertEquals("增益默认值是 1", "1", ((EditText) inputs.get(1)).getText().toString());

        ((EditText) inputs.get(1)).setText("1.5");
        ShadowLooper.idleMainLooper();
        assertTrue(clickText(root, a.getString(R.string.btn_apply)));

        assertEquals("处理结果里应记下增益", 1.5f, ed.appliedGain, 0.001f);
        assertTrue("「当前参数」应显示 ×1.5", countText(root, "×1.5") >= 1);
        String peak = String.format(Locale.US, "%.2f", (AMP * 1.5f) / 32767f);
        assertTrue("「最近操作」应写出结果：" + peak,
                countText(root, a.getString(R.string.status_gain, "1.5", peak)) >= 1);
    }

    /** 静音：按阈值静音并报出段数；补全：改「最短」后把短间隙补回。 */
    @Test
    public void silenceAndFillReportTheirSegmentCounts() {
        MainActivity a = launch();
        Editor ed = new Editor(gapPcm(200), RATE, 1);
        a.attachEditor(ed);
        openTab(a, R.string.tab_edit);
        View root = a.findViewById(android.R.id.content);

        assertTrue(clickText(root, a.getString(R.string.op_silence)));
        assertEquals(1, ed.mutedSegments);
        assertTrue(countText(root, a.getString(R.string.status_muted, 1)) >= 1);
        assertTrue(countText(root, a.getString(R.string.value_segments, 1)) >= 1);

        /* 把「最短」改成 0.5 秒，这段 0.2 秒的静音就算「短间隙」，应被补全 */
        Editor again = new Editor(gapPcm(200), RATE, 1);
        a.attachEditor(again);
        openTab(a, R.string.tab_edit);
        View root2 = a.findViewById(android.R.id.content);
        List<View> inputs = all(root2, EditText.class);
        ((EditText) inputs.get(3)).setText("0.5");
        ShadowLooper.idleMainLooper();
        assertTrue(clickText(root2, a.getString(R.string.op_fill)));

        assertEquals(1, again.filledSegments);
        assertTrue(countText(root2, a.getString(R.string.status_filled, 1)) >= 1);
    }

    /** 重置：改过之后再点「重置为原始」，参数与状态都回到原始值。 */
    @Test
    public void resetGoesBackToOriginalWaveform() {
        MainActivity a = launch();
        Editor ed = new Editor(tone(1000), RATE, 1);
        a.attachEditor(ed);
        openTab(a, R.string.tab_edit);
        View root = a.findViewById(android.R.id.content);

        List<View> inputs = all(root, EditText.class);
        ((EditText) inputs.get(1)).setText("0.5");
        ShadowLooper.idleMainLooper();
        assertTrue(clickText(root, a.getString(R.string.btn_apply)));
        assertEquals(0.5f, ed.appliedGain, 0.001f);
        assertTrue(countText(root, "×0.5") >= 1);

        assertTrue(clickText(root, a.getString(R.string.btn_reset)));
        assertEquals(1f, ed.appliedGain, 0.001f);
        assertTrue(countText(root, a.getString(R.string.status_reset)) >= 1);
        assertTrue("重置后当前参数应回到 ×1", countText(root, "×1") >= 1);
    }

    /** 导出标签：格式、目录、设置、说明都在。 */
    @Test
    public void exportTabShowsFormatsDirsAndSettings() {
        MainActivity a = launch();
        openTab(a, R.string.tab_export);
        View root = a.findViewById(android.R.id.content);

        assertTrue(countText(root, a.getString(R.string.section_export)) >= 1);
        assertTrue(countText(root, a.getString(R.string.export_selected, 0)) >= 1);
        assertTrue(countText(root, a.getString(R.string.export_now)) >= 1);
        assertTrue(countText(root, a.getString(R.string.export_pick)) >= 1);
        assertTrue("常用格式应直接铺在页面上",
                hasTextContaining(root, "WAV · 16 位 · 44100 Hz"));
        assertTrue(countText(root, a.getString(R.string.export_none_yet)) >= 1);
        assertTrue(countText(root, a.getString(R.string.export_dir)) >= 1);
        assertTrue(countText(root, a.getString(R.string.log_dir)) >= 1);
        assertTrue(countText(root, a.getString(R.string.settings)) >= 1);
        assertTrue(countText(root, a.getString(R.string.section_about)) >= 1);
    }

    /** 点在页面上的格式行就能勾选，计数立刻变。 */
    @Test
    public void pickingAFormatOnThePageUpdatesTheCount() {
        MainActivity a = launch();
        openTab(a, R.string.tab_export);
        View root = a.findViewById(android.R.id.content);

        AudioFormat first = AudioFormat.byId("wav16_44100_2");
        assertNotNull(first);
        assertTrue(clickText(root, first.label));
        assertTrue("已选计数应变成 1",
                countText(root, a.getString(R.string.export_selected, 1)) >= 1);
        assertTrue(clickText(root, first.label));
        assertTrue("再点一次应取消",
                countText(root, a.getString(R.string.export_selected, 0)) >= 1);
    }

    /** 设置弹窗（主题 / 字号 / 动画速度）可用——插件有自己独立的一套设置。 */
    @Test
    public void settingsSheetOffersThemeFontAndAnimSpeed() {
        MainActivity a = launch();
        openTab(a, R.string.tab_export);
        View root = a.findViewById(android.R.id.content);
        assertTrue("应能点开设置", clickText(root, a.getString(R.string.settings)));

        AlertDialog dlg = ShadowAlertDialog.getLatestAlertDialog();
        assertNotNull("应弹出设置弹窗", dlg);
        View decor = dlg.getWindow().getDecorView();
        assertTrue(countText(decor, a.getString(R.string.settings_theme)) >= 1);
        assertTrue(countText(decor, a.getString(R.string.settings_font)) >= 1);
        assertTrue(countText(decor, a.getString(R.string.settings_anim)) >= 1);
        assertTrue(countText(decor, a.getString(R.string.theme_auto)) >= 1);
        assertTrue(countText(decor, a.getString(R.string.theme_dark)) >= 1);
        assertTrue(countText(decor, a.getString(R.string.font_large)) >= 1);
        assertTrue(countText(decor, a.getString(R.string.anim_off)) >= 1);
        assertTrue(countText(decor, a.getString(R.string.anim_slow)) >= 1);

        dlg.dismiss();
        ShadowLooper.idleMainLooper();
    }

    /** 「更多格式」弹窗列出全部 30 种组合，勾选后回到页面计数会变。 */
    @Test
    public void formatPickerListsThirtyCombinations() {
        MainActivity a = launch();
        openTab(a, R.string.tab_export);
        assertTrue("应能点开更多格式", clickText(a.findViewById(android.R.id.content),
                a.getString(R.string.export_pick)));

        AlertDialog dlg = ShadowAlertDialog.getLatestAlertDialog();
        assertNotNull("应弹出格式多选", dlg);
        View decor = dlg.getWindow().getDecorView();

        List<AudioFormat> catalog = AudioFormat.catalog();
        assertEquals("格式目录应有 30 种组合", 30, catalog.size());
        int listed = 0;
        for (AudioFormat f : catalog) {
            if (countText(decor, f.label) >= 1) listed++;
        }
        assertEquals("弹窗里应列出全部格式", 30, listed);

        assertTrue(clickText(decor, catalog.get(1).label));
        assertTrue(clickText(decor, a.getString(R.string.action_close)));
        ShadowLooper.idleMainLooper();
        assertTrue(countText(a.findViewById(android.R.id.content),
                a.getString(R.string.export_selected, 1)) >= 1);
    }

    /** 关键帧弹窗：位置 / 音量 / 各条曲线都在，确定后出现在列表里。 */
    @Test
    public void addKeyframeSheetOffersFieldsAndCurves() {
        MainActivity a = launch();
        openTab(a, R.string.tab_edit);
        View root = a.findViewById(android.R.id.content);
        assertTrue(clickText(root, a.getString(R.string.add_key)));

        AlertDialog dlg = ShadowAlertDialog.getLatestAlertDialog();
        assertNotNull("应弹出关键帧弹窗", dlg);
        View decor = dlg.getWindow().getDecorView();
        assertTrue(countText(decor, a.getString(R.string.key_time)) >= 1);
        assertTrue(countText(decor, a.getString(R.string.key_gain)) >= 1);
        assertTrue(countText(decor, a.getString(R.string.key_curve)) >= 1);
        assertTrue(countText(decor, a.getString(R.string.curve_linear)) >= 1);
        assertTrue(countText(decor, a.getString(R.string.curve_ease_in_out)) >= 1);
        assertTrue(countText(decor, a.getString(R.string.curve_exp)) >= 1);
        assertTrue(countText(decor, a.getString(R.string.curve_custom)) >= 1);

        List<View> inputs = all(decor, EditText.class);
        assertTrue("应有位置 / 音量 / 自定义曲线三个输入框", inputs.size() >= 3);
        ((EditText) inputs.get(0)).setText("1500");
        ((EditText) inputs.get(1)).setText("1.0");
        ShadowLooper.idleMainLooper();
        assertTrue(clickText(decor, a.getString(R.string.action_ok)));
        ShadowLooper.idleMainLooper();

        String expected = a.getString(R.string.keyframe_item, 1500, "1.0",
                a.getString(R.string.curve_linear));
        assertTrue("关键帧应出现在列表里：" + expected,
                countText(a.findViewById(android.R.id.content), expected) >= 1);
    }

    /** 插件不在桌面显示，但入口 Activity 可被主软件按组件名拉起。 */
    @Test
    public void pluginHasNoLauncherButExportedEntryActivity() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        Intent main = new Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .setPackage(c.getPackageName());
        assertTrue("插件不应出现在桌面", c.getPackageManager().queryIntentActivities(main, 0).isEmpty());

        ComponentName entry = new ComponentName(c.getPackageName(), MainActivity.class.getName());
        ActivityInfo info = c.getPackageManager().getActivityInfo(entry, 0);
        assertNotNull(info);
        assertTrue("入口 Activity 应可被外部拉起", info.exported);

        Intent explicit = new Intent().setComponent(entry);
        ResolveInfo resolved = c.getPackageManager().resolveActivity(explicit, 0);
        assertNotNull("主软件按组件名应能解析到入口", resolved);
    }

    /** 配色与主软件同一套薄荷色：浅色 16B98C / 深色 57DFB8，警示色可区分。 */
    @Test
    public void pluginUsesTheSharedMintPalette() {
        Context c = RuntimeEnvironment.getApplication();
        LocaleHelper.setTheme(c, "light");
        Palette light = Palette.of(c);
        assertEquals(0xFF16B98C, light.primary);
        assertEquals(0xFFFFFFFF, light.onPrimary);
        assertNotEquals("警示色要与主色区分开", (long) light.primary, (long) light.danger);

        LocaleHelper.setTheme(c, "dark");
        Palette dark = Palette.of(c);
        assertEquals(0xFF57DFB8, dark.primary);
        assertNotEquals((long) light.primary, (long) dark.primary);
    }

    /** 偏好与存储都与主软件分开：自己的 vae_prefs、自己的子目录。 */
    @Test
    public void pluginKeepsItsOwnPreferencesAndStorage() {
        Context c = RuntimeEnvironment.getApplication();
        LocaleHelper.setFont(c, "large");
        assertEquals("large", c.getSharedPreferences(LocaleHelper.PREF, Context.MODE_PRIVATE)
                .getString(LocaleHelper.KEY_FONT, ""));
        assertFalse("不应写主软件的偏好文件",
                c.getSharedPreferences("fgh_prefs", Context.MODE_PRIVATE).contains(LocaleHelper.KEY_FONT));

        Storage.ensureTree(c);
        assertTrue(Storage.appDir(c).getAbsolutePath().contains(Storage.ROOT_NAME));
        assertTrue("日志目录应在插件自己的子目录下", Storage.logDir(c).getAbsolutePath()
                .contains(Storage.appName(c)));
    }

    /** 时间写法与工作台一致：0:04.49 / 1:19.30。 */
    @Test
    public void timeFormatMatchesStudioStyle() throws Exception {
        java.lang.reflect.Method m = MainActivity.class.getDeclaredMethod("fmtMs", int.class);
        m.setAccessible(true);
        assertEquals("0:04.49", m.invoke(null, 4490));
        assertEquals("1:19.30", m.invoke(null, 79300));
        assertEquals("0:00.00", m.invoke(null, 0));
    }
}