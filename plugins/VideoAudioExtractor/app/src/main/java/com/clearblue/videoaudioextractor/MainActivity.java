package com.clearblue.videoaudioextractor;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 插件「视频音频提取器」的操作台。
 *
 * 版面按工作台样式排：顶栏 + 三个标签（音频提取 / 多轨编辑 / 导出），编辑标签里有波形、播放条、
 * 工具面板和「当前参数」；数值一律用可输入的输入框 + 「应用」按钮，改完立刻写进波形并显示结果，
 * 不会出现点了按钮却不知道有没有生效的情况。配色、圆角、弹窗、动效与主软件一致。
 */
public class MainActivity extends Activity {

    private static final int REQ_PICK = 4001;
    private static final int REQ_PICK_MERGE = 4002;
    private static final int REQ_BATCH = 4003;

    private static final int TAB_EXTRACT = 0;
    private static final int TAB_EDIT = 1;
    private static final int TAB_EXPORT = 2;

    private static final int PILL_FILL = 0;
    private static final int PILL_OUTLINE = 1;
    private static final int PILL_DANGER = 2;

    private static final String PK_FADE_IN = "fade_in";
    private static final String PK_FADE_OUT = "fade_out";
    private static final String PK_GAIN = "gain";
    private static final String PK_TH = "threshold";
    private static final String PK_MIN = "min";
    private static final String PK_MUTED = "muted";
    private static final String PK_FILLED = "filled";
    private static final String PK_TRIMMED = "trimmed";
    private static final String PK_KEYS = "keys";
    private static final String PK_LENGTH = "length";
    private static final String PK_PEAK = "peak";
    private static final String PK_ZOOM = "zoom";
    private static final String PK_UNDO = "undo";
    private static final String PK_TRACKS = "tracks";
    private static final String PK_REMOVED = "removed";
    private static final String PK_CROPPED = "cropped";
    private static final String PK_WINDOW = "window";

    /** 导出标签里直接铺出来的常用格式，其余 30 种在「更多格式」里选。 */
    private static final String[] COMMON_IDS = {
            "wav16_44100_2", "wav16_48000_2", "wav24_44100_2", "wav32f_44100_2",
            "wav16_44100_1", "wav16_16000_1", "wav16_8000_1", "wav24_48000_2",
            "m4a_aac_44100_2", "mp3_320_44100_2"};

    private Palette p;
    private int activeTab = TAB_EXTRACT;

    /* 输入框里的值：整页重建后仍然保留，所以「应用」前后看到的数字是同一个 */
    private final Holder durationField = new Holder("0.5");
    private final Holder gainField = new Holder("1");
    private final Holder thresholdField = new Holder("-45");
    private final Holder minField = new Holder("0.08");

    /** 已勾选的导出格式 id。 */
    private final List<String> selected = new ArrayList<String>();
    /** 关键帧列表。 */
    private final List<Keyframe> keyframes = new ArrayList<Keyframe>();

    private AudioLoader.Loaded loaded;
    /** 最近一次解码结果（合并第二轨时用它，不覆盖当前工作区素材）。 */
    private AudioLoader.Loaded decoded;
    private String sourceName = "";
    /** 当前源文件的 Uri，用于导出字幕轨；合并第二轨时不覆盖。 */
    private Uri sourceUri;
    private Editor editor;
    /** 已合并进来的素材名与数量（第二轨合并后仍在同一页面上继续处理）。 */
    private String lastMergedName = "";
    private int mergedCount;

    private String extractState = "";
    private String lastExport = "";
    private String status = "";

    private final Handler ui = new Handler(Looper.getMainLooper());
    private boolean backArmed;
    private boolean decoding;

    private MediaPlayer player;
    private boolean playPreparing;

    /* 只在当前页面有效的视图引用：用于原地刷新（改完立刻看到变化），不重建整页 */
    private WaveView wave;
    private TextView statusView;
    private TextView selectionView;
    private TextView timeView;
    private TextView formatCountView;
    private final Map<String, TextView> params = new HashMap<String, TextView>();

    /* 视角：横向放大倍数、显示窗口左端（毫秒），以及播放时是否让播放头停在中间 */
    private float zoom = 1f;
    private int viewStartMs;
    private boolean followCenter = true;
    private SeekStrip seekStrip;
    private OverviewStrip overview;

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(LocaleHelper.wrap(base));
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        
        SpringStyle.install(this);
if (LocaleHelper.applyIntent(this, getIntent())) { recreate(); return; }
        CrashLog.install(getApplicationContext());
        Storage.ensureTree(this);
        Storage.cleanupOldLogs(this);
        OperationLog.beginSession(this);
        applyTheme();
        p = Palette.of(this);
        Ui.setScale(LocaleHelper.fontFactor(this));
        status = getString(R.string.status_idle);
        setContentView(build());
    }

    /** 转屏后重算主题与字号，整页重建（与主软件一致）。 */
    @Override
    public void onConfigurationChanged(Configuration nc) {
        super.onConfigurationChanged(nc);
        applyTheme();
        p = Palette.of(this);
        Ui.setScale(LocaleHelper.fontFactor(this));
        setContentView(build());
    }

    @Override
    protected void onPause() {
        super.onPause();
        stopPlay();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopPlay();
    }

    /** 返回键：有弹窗先关弹窗；没有弹窗时按一次提示、再按一次退出。 */
    @Override
    public void onBackPressed() {
        if (Sheet.dismissTop(this)) return;
        if (!backArmed) {
            backArmed = true;
            Tr.toast(this, R.string.exit_message, Toast.LENGTH_SHORT).show();
            ui.postDelayed(new Runnable() {
                @Override
                public void run() {
                    backArmed = false;
                }
            }, 2000);
            return;
        }
        super.onBackPressed();
    }

    /** 每次点击都写进插件的日常日志。 */
    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        ClickTracer.touch(this, Storage.appName(this), ev);
        return super.dispatchTouchEvent(ev);
    }

    private void applyTheme() {
        String t = LocaleHelper.theme(this);
        boolean dark;
        if ("dark".equals(t)) dark = true;
        else if ("light".equals(t)) dark = false;
        else dark = Palette.systemDark(this);
        setTheme(dark ? R.style.Theme_VAE_Dark : R.style.Theme_VAE_Light);
    }

    private void refresh() {
        setContentView(build());
    }

    // ---------- 页面骨架 ----------

    private View build() {
        wave = null;
        statusView = null;
        selectionView = null;
        timeView = null;
        formatCountView = null;
        seekStrip = null;
        overview = null;
        params.clear();

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(p.bg);

        LinearLayout page = Ui.col(this);
        root.addView(page, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        boolean land = landscape();

        page.addView(header(land), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        page.addView(tabStrip(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout body = Ui.col(this);
        if (land && activeTab == TAB_EDIT) {
            /* 横屏：左边是音频（波形、视角条、播放与进度），右边是全部功能（轨道、工具、关键帧、参数），
               两边各自纵向滚动——横屏高度不够时不用来回翻整页 */
            LinearLayout left = Ui.col(this);
            Ui.pad(left, this, 0, 0, 0, 8);
            /* 波形占左栏上方并单独滚动，播放与进度常驻左栏底部：横屏再矮也点得到 */
            left.addView(scrollFor(buildWaveBlock()), new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
            left.addView(buildTransportBlock(), new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            LinearLayout right = Ui.col(this);
            Ui.pad(right, this, 0, 6, 12, 12);
            buildEditTools(right);

            LinearLayout cols = Ui.row(this);
            cols.addView(left, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.MATCH_PARENT, 0.56f));
            View gap = new View(this);
            gap.setBackgroundColor(p.divider);
            cols.addView(gap, new LinearLayout.LayoutParams(Math.max(1, Ui.dp(this, 1)),
                    ViewGroup.LayoutParams.MATCH_PARENT));
            cols.addView(scrollFor(right), new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.MATCH_PARENT, 0.44f));
            page.addView(cols, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

            Anim.appearOnScroll(right, LocaleHelper.animFactor(this));
            page.addView(bottomBar(), new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            return root;
        }

        if (activeTab == TAB_EDIT) {
            /* 波形与播放条固定在上方，工具与参数在下方独立滚动：改完当下就能看到，不必来回滑 */
            page.addView(buildEditFixed(), new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            Ui.pad(body, this, 14, 4, 14, 20);
            buildEditTools(body);
        } else {
            Ui.pad(body, this, 14, 12, 14, 20);
            if (activeTab == TAB_EXTRACT) buildExtractTab(body);
            else buildExportTab(body);
        }
        if (land) {
            /* 横屏内容区没有分栏时，卡片别横着拉满一整屏 */
            LinearLayout holder = Ui.col(this);
            holder.setGravity(Gravity.CENTER_HORIZONTAL);
            holder.addView(scrollFor(body), new LinearLayout.LayoutParams(
                    Ui.dp(this, 560), 0, 1f));
            page.addView(holder, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        } else {
            page.addView(scrollFor(body), new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        }

        page.addView(bottomBar(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        Anim.appearOnScroll(body, LocaleHelper.animFactor(this));
        return root;
    }

    /** 只让一块内容纵向滚动，其余部分保持常驻。 */
    private ScrollView scrollFor(View content) {
        ScrollView sv = Ui.scroll(this);
        sv.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return sv;
    }

    /** 常驻操作条：最近操作始终可见，常用操作横向排开、一键可达。 */
    private View bottomBar() {
        LinearLayout bar = Ui.col(this);
        bar.setBackground(Ui.bg(this, p.surface, 0));
        bar.addView(Ui.divider(this, p));

        statusView = Ui.tv(this, status, 12.5f, p.text, true);
        statusView.setMaxLines(1);
        statusView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        Ui.pad(statusView, this, 14, 9, 14, 5);
        bar.addView(statusView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        if (landscape()) return bar;  /* 横屏高度紧：快捷操作在右侧工具面板里都在，底部只留最近操作 */

        HorizontalScrollView strip = new HorizontalScrollView(this);
        strip.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = Ui.row(this);
        Ui.pad(chips, this, 12, 2, 12, 10);
        addBarChips(chips);
        strip.addView(chips, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        bar.addView(strip, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return bar;
    }

    /** 操作条上的快捷入口：按当前标签给不同的一组。 */
    private void addBarChips(LinearLayout chips) {
        if (activeTab == TAB_EXTRACT) {
            chips.addView(barChip(getString(R.string.pick_file), PILL_FILL, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    pickFile();
                }
            }));
            chips.addView(barChip(getString(R.string.btn_extract), PILL_OUTLINE, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    extractToWork(false);
                }
            }));
        } else if (activeTab == TAB_EXPORT) {
            chips.addView(barChip(getString(R.string.export_pick), PILL_OUTLINE, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showFormats();
                }
            }));
            chips.addView(barChip(getString(R.string.export_now), PILL_FILL, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    exportNow();
                }
            }));
        } else {
            chips.addView(barChip(getString(R.string.btn_merge_track), PILL_OUTLINE,
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            pickForMerge();
                        }
                    }));
            chips.addView(barChip(getString(R.string.btn_undo), PILL_OUTLINE, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    undoOp();
                }
            }));
            chips.addView(barChip(getString(R.string.op_remove), PILL_DANGER, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    removeOp();
                }
            }));
            chips.addView(barChip(getString(R.string.op_crop), PILL_OUTLINE, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    cropOp();
                }
            }));
            chips.addView(barChip(getString(R.string.op_fade_in), PILL_OUTLINE, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    fadeOp(true);
                }
            }));
            chips.addView(barChip(getString(R.string.op_fade_out), PILL_OUTLINE, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    fadeOp(false);
                }
            }));
            chips.addView(barChip(getString(R.string.op_silence), PILL_DANGER, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    silenceOp();
                }
            }));
            chips.addView(barChip(getString(R.string.op_fill), PILL_OUTLINE, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    fillOp();
                }
            }));
            chips.addView(barChip(getString(R.string.btn_reset), PILL_OUTLINE, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    resetOp();
                }
            }));
            chips.addView(barChip(getString(R.string.btn_zoom_in), PILL_OUTLINE, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    zoomBy(2f);
                }
            }));
            chips.addView(barChip(getString(R.string.btn_zoom_out), PILL_OUTLINE, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    zoomBy(0.5f);
                }
            }));
            chips.addView(barChip(getString(R.string.btn_fit), PILL_OUTLINE, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    fitAll();
                }
            }));
            chips.addView(barChip(followLabel(), followCenter ? PILL_FILL : PILL_OUTLINE,
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            toggleFollow();
                        }
                    }));
        }
    }

    /** 居中跟随按钮上的文字带开关状态，点一下就能看出开没开。 */
    private String followLabel() {
        return getString(R.string.follow_center) + " "
                + getString(followCenter ? R.string.state_on : R.string.state_off);
    }

    /** 操作条上的小药丸：比面板里的按钮矮一点、左右留 4dp 间距。 */
    private TextView barChip(CharSequence text, int style, View.OnClickListener l) {
        TextView t = pill(text, style, l);
        t.setMinHeight(Ui.dp(this, 40));
        Ui.pad(t, this, 14, 8, 14, 8);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = Ui.dp(this, 4);
        lp.rightMargin = Ui.dp(this, 4);
        t.setLayoutParams(lp);
        return t;
    }

    /** 顶栏：图标 + 名称 + 右侧状态胶囊。 */
    private View header() {
        return header(false);
    }

    /** 横屏顶部空间宝贵：只留一行标题，副标题与图标都收小。 */
    private View header(boolean compact) {
        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        Ui.pad(row, this, 14, compact ? 6 : 10, 14, compact ? 6 : 12);

        FrameLayout icon = new FrameLayout(this);
        icon.setBackground(Ui.bg(this, p.primary, 11));
        GlyphView g = new GlyphView(this);
        g.setGlyph(GlyphView.EDIT);
        g.setTint(p.onPrimary);
        int iconSize = compact ? 28 : 36;
        icon.addView(g, new FrameLayout.LayoutParams(
                Ui.dp(this, compact ? 16 : 22), Ui.dp(this, compact ? 16 : 22), Gravity.CENTER));
        row.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, iconSize), Ui.dp(this, iconSize)));

        row.addView(Ui.hspacer(this, compact ? 9 : 11));

        LinearLayout titles = Ui.col(this);
        titles.addView(Ui.tv(this, getString(R.string.app_name), compact ? 16 : 19, p.text, true));
        if (!compact) titles.addView(Ui.tv(this, getString(R.string.plugin_subtitle), 11.5f, p.textSub));
        row.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView chip = Ui.tv(this, headerStatus(), 12, p.chipText, true);
        Ui.pad(chip, this, 12, 6, 12, 6);
        chip.setBackground(Ui.bg(this, p.chipBg, 20));
        row.addView(chip);
        return row;
    }

    private String headerStatus() {
        if (decoding) return getString(R.string.status_decoding);
        if (editor != null) return getString(R.string.status_loaded);
        if (sourceName.length() > 0) return getString(R.string.status_ready);
        return getString(R.string.status_empty);
    }

    /** 标签栏：图标 + 文字 + 下划线指示（当前页主色）。 */
    private View tabStrip() {
        LinearLayout wrap = Ui.col(this);
        Ui.pad(wrap, this, 6, 0, 6, 0);
        LinearLayout row = Ui.row(this);
        final boolean compactTabs = landscape();
        final int[] glyphs = {GlyphView.EXTRACT, GlyphView.EDIT, GlyphView.EXPORT};
        final String[] labels = {getString(R.string.tab_extract), getString(R.string.tab_edit),
                getString(R.string.tab_export)};

        for (int i = 0; i < 3; i++) {
            final int index = i;
            boolean on = i == activeTab;

            LinearLayout cell = Ui.col(this);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            Ui.pad(cell, this, 0, compactTabs ? 7 : 12, 0, compactTabs ? 4 : 8);

            LinearLayout line = Ui.row(this);
            line.setGravity(Gravity.CENTER);
            GlyphView glyph = new GlyphView(this);
            glyph.setGlyph(glyphs[i]);
            glyph.setTint(on ? p.primary : p.textSub);
            line.addView(glyph, new LinearLayout.LayoutParams(Ui.dp(this, 17), Ui.dp(this, 17)));
            line.addView(Ui.hspacer(this, 7));
            line.addView(Ui.tv(this, labels[i], 15, on ? p.primary : p.textSub, on));
            cell.addView(line);

            View bar = new View(this);
            bar.setBackground(Ui.bg(this, on ? p.primary : 0x00000000, 2));
            LinearLayout.LayoutParams blp =
                    new LinearLayout.LayoutParams(Ui.dp(this, 46), Ui.dp(this, 3));
            blp.topMargin = Ui.dp(this, 9);
            cell.addView(bar, blp);

            Ui.clickable(this, cell, p, 10);
            cell.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (activeTab == index) return;
                    activeTab = index;
                    stopPlay();
                    refresh();
                }
            });
            row.addView(cell, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        wrap.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        wrap.addView(Ui.divider(this, p));
        return wrap;
    }

    // ---------- 标签一：音频提取 ----------

    private void buildExtractTab(LinearLayout col) {
        col.addView(section(getString(R.string.section_source)));
        LinearLayout card = card();
        card.addView(infoRow(getString(R.string.cur_file),
                sourceName.length() > 0 ? sourceName : getString(R.string.no_file)));
        if (loaded != null) {
            card.addView(infoRow(getString(R.string.section_waveform), srcInfo()));
        }
        card.addView(Ui.spacer(this, 8));
        card.addView(full(pill(getString(R.string.pick_file), PILL_FILL, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickFile();
            }
        })));
        col.addView(card);

        col.addView(Ui.spacer(this, 14));
        col.addView(section(getString(R.string.section_extract)));
        LinearLayout extract = card();
        extract.addView(infoRow(getString(R.string.extract_state),
                extractState.length() > 0 ? extractState : getString(R.string.extract_none)));
        extract.addView(Ui.spacer(this, 6));
        extract.addView(full(pill(getString(R.string.btn_extract), PILL_FILL, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                extractToWork(false);
            }
        })));
        if (editor != null) {
            extract.addView(Ui.spacer(this, 8));
            extract.addView(full(pill(getString(R.string.btn_merge_into_workspace), PILL_OUTLINE,
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            extractToWork(true);
                        }
                    })));
        }
        if (sourceUri != null) {
            extract.addView(Ui.spacer(this, 8));
            extract.addView(full(pill(getString(R.string.btn_subtitle), PILL_OUTLINE,
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            exportSubtitles();
                        }
                    })));
        }
        extract.addView(Ui.spacer(this, 10));
        TextView hint = Ui.tv(this, getString(R.string.extract_hint), 12, p.textSub);
        hint.setLineSpacing(Ui.dp(this, 3), 1f);
        Ui.pad(hint, this, 4, 0, 4, 2);
        extract.addView(hint);
        col.addView(extract);
    }

    /** 把源文件里的文字字幕轨导出为可读文件；图像字幕（PGS/VobSub）不伪装成文字。 */
    private void exportSubtitles() {
        final Uri uri = sourceUri;
        if (uri == null) {
            Tr.toast(this, "先选择一个视频文件", Toast.LENGTH_SHORT).show();
            return;
        }
        Tr.toast(this, "正在读取字幕轨…", Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() {
            @Override public void run() {
                final String result;
                try {
                    result = SubtitleExport.run(MainActivity.this, uri, sourceName);
                } catch (final Throwable t) {
                    ui.post(new Runnable() { @Override public void run() {
                        String why = t.getMessage();
                        Tr.toast(MainActivity.this, why != null && why.length() > 0 ? why : "字幕轨读取失败", Toast.LENGTH_LONG).show();
                    }});
                    return;
                }
                ui.post(new Runnable() { @Override public void run() {
                    Tr.toast(MainActivity.this, result, Toast.LENGTH_LONG).show();
                }});
            }
        }, "subtitle-export").start();
    }

    private String srcInfo() {
        if (loaded == null) return "";
        int ms = (int) ((loaded.pcm.length / Math.max(1, loaded.channels)) * 1000L
                / Math.max(1, loaded.sampleRate));
        String ch = getString(loaded.channels > 1 ? R.string.ch_stereo : R.string.ch_mono);
        return getString(R.string.src_info, loaded.sampleRate, ch, fmtMs(ms));
    }

    // ---------- 标签二：多轨编辑 ----------

    /** 编辑页常驻区：竖屏把波形与播放条一上一下固定住。 */
    private View buildEditFixed() {
        LinearLayout col = Ui.col(this);
        col.addView(buildWaveBlock(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        col.addView(buildTransportBlock(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return col;
    }

    /** 音频区上半：波形卡与「视角」条。 */
    private View buildWaveBlock() {
        LinearLayout col = Ui.col(this);
        Ui.pad(col, this, 14, 10, 14, 0);
        col.addView(section(getString(R.string.section_waveform)));
        LinearLayout waveCard = card();
        wave = new WaveView(this);
        wave.setPalette(p);
        wave.setEditor(editor);
        wave.setZoom(zoom);
        wave.setViewStartMs(viewStartMs);
        wave.setSelectionListener(new WaveView.SelectionListener() {
            @Override
            public void onSelectionChanged(int startMs, int endMs) {
                if (startMs < 0) {
                    status = getString(R.string.status_cleared);
                } else {
                    status = getString(R.string.status_selected, fmtMs(startMs), fmtMs(endMs));
                }
                updateLive();
            }
        });
        LinearLayout waveBox = Ui.col(this);
        waveBox.setBackground(Ui.bgStroke(this, p.surfaceAlt, 12, p.divider, 1));
        waveBox.addView(wave, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, waveHeightDp()));
        waveCard.addView(waveBox, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView hint = Ui.tv(this, getString(R.string.wave_hint), 11.5f, p.textSub);
        hint.setLineSpacing(Ui.dp(this, 2), 1f);
        hint.setMaxLines(2);
        if (landscape()) hint.setVisibility(View.GONE);
        hint.setEllipsize(android.text.TextUtils.TruncateAt.END);
        Ui.pad(hint, this, 4, 8, 4, 4);
        waveCard.addView(hint);
        selectionView = Ui.tv(this, "", 12.5f, p.primary, true);
        Ui.pad(selectionView, this, 4, 2, 4, 6);
        waveCard.addView(selectionView);

        /* 扩展进度条：拖方块平移视角、拖两端把横向拉长（纵向幅度不变） */
        LinearLayout viewRow = Ui.row(this);
        Ui.pad(viewRow, this, 4, 6, 4, 4);
        viewRow.addView(Ui.tv(this, getString(R.string.label_view), 11.5f, p.textSub));
        viewRow.addView(Ui.hspacer(this, 8));
        overview = new OverviewStrip(this);
        overview.setPalette(p);
        overview.setEditor(editor);
        overview.setListener(new OverviewStrip.Listener() {
            @Override
            public void onWindowChanged(int startMs, int winMs) {
                int dur = editor == null ? 0 : editor.durationMs();
                zoom = clampZoom(dur / (float) Math.max(1, winMs));
                viewStartMs = startMs;
                status = getString(R.string.status_zoom, num(zoom), fmtMs(windowMs()));
                applyView();
            }
        });
        viewRow.addView(overview, new LinearLayout.LayoutParams(0, Ui.dp(this, 36), 1f));
        waveCard.addView(viewRow);
        col.addView(waveCard);

        return col;
    }

    /** 音频区下半：播放、停止与进度。横屏时它常驻在左栏底部，不用滚动就能用。 */
    private View buildTransportBlock() {
        LinearLayout col = Ui.col(this);
        boolean compact = landscape();
        Ui.pad(col, this, 14, 0, 14, 6);
        col.addView(Ui.spacer(this, compact ? 6 : 12));
        LinearLayout bar = card();
        LinearLayout barRow = Ui.row(this);
        Ui.pad(barRow, this, 6, 6, 6, 6);

        FrameLayout play = roundButton(GlyphView.PLAY, true);
        play.setContentDescription(getString(R.string.btn_play));
        play.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                togglePlay();
            }
        });
        int btn = Ui.dp(this, compact ? 40 : 46);
        barRow.addView(play, new LinearLayout.LayoutParams(btn, btn));

        FrameLayout stop = roundButton(GlyphView.STOP, false);
        stop.setContentDescription(getString(R.string.btn_stop));
        stop.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                stopPlay();
                status = getString(R.string.status_stopped);
                updateLive();
            }
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(btn, btn);
        slp.leftMargin = Ui.dp(this, 10);
        barRow.addView(stop, slp);

        View filler = new View(this);
        barRow.addView(filler, new LinearLayout.LayoutParams(0, 1, 1f));
        timeView = Ui.tv(this, "", 13, p.textSub, true);
        barRow.addView(timeView);
        bar.addView(barRow);

        /* 播放进度：拖动即可精确跳到任意位置，配合放大在小段上反复操作 */
        LinearLayout seekRow = Ui.row(this);
        Ui.pad(seekRow, this, 8, 2, 8, 6);
        seekRow.addView(Ui.tv(this, getString(R.string.label_progress), 11.5f, p.textSub));
        seekRow.addView(Ui.hspacer(this, 8));
        seekStrip = new SeekStrip(this);
        seekStrip.setPalette(p);
        seekStrip.setDuration(editor == null ? 1 : editor.durationMs());
        seekStrip.setPosition(wave == null ? 0 : wave.playheadMs());
        seekStrip.setListener(new SeekStrip.OnSeek() {
            @Override
            public void onSeek(int ms) {
                seekTo(ms);
            }
        });
        seekRow.addView(seekStrip, new LinearLayout.LayoutParams(0, Ui.dp(this, compact ? 28 : 36), 1f));
        bar.addView(seekRow);
        col.addView(bar);

        return col;
    }

    /** 波形高度按屏幕高度自适应：留给上方常驻区与下方滚动区都够用。 */
    private int waveHeightDp() {
        float screen = getResources().getDisplayMetrics().heightPixels
                / getResources().getDisplayMetrics().density;
        float ratio = landscape() ? 0.22f : 0.17f;
        int dp = Math.round(screen * ratio);
        int min = landscape() ? 64 : 92;
        int max = landscape() ? 100 : 160;
        return Math.max(Ui.dp(this, min), Math.min(Ui.dp(this, max), dp));
    }

    /** 当前是不是横屏（插件在大屏或旋转后都用得上）。 */
    private boolean landscape() {
        return getResources().getConfiguration().orientation
                == android.content.res.Configuration.ORIENTATION_LANDSCAPE;
    }

    /** 滚动下区：轨道、工具面板、关键帧与当前参数。 */
    private void buildEditTools(LinearLayout col) {
        /* 轨道：同一页面上把合并进来的素材合到一条波形里 */
        col.addView(section(getString(R.string.section_tracks)));
        LinearLayout tracks = card();
        tracks.addView(infoRow(getString(R.string.track_current),
                sourceName.length() > 0 ? sourceName : getString(R.string.no_file)));
        tracks.addView(infoRow(getString(R.string.track_second),
                lastMergedName.length() > 0 ? lastMergedName : getString(R.string.track_none)));
        tracks.addView(Ui.spacer(this, 6));
        tracks.addView(full(pill(getString(R.string.btn_merge_track), PILL_FILL,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        pickForMerge();
                    }
                })));
        tracks.addView(toolsHint(getString(R.string.track_hint)));
        col.addView(tracks);
        col.addView(Ui.spacer(this, 14));

        /* 工具面板 */
        col.addView(section(getString(R.string.section_tools)));
        LinearLayout tools = card();

        tools.addView(groupHeader(getString(R.string.group_selection)));
        tools.addView(twoPills(
                pill(getString(R.string.op_fade_in), PILL_OUTLINE, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        fadeOp(true);
                    }
                }),
                pill(getString(R.string.op_fade_out), PILL_OUTLINE, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        fadeOp(false);
                    }
                })));
        tools.addView(fieldRow(getString(R.string.label_duration), numberInput(durationField),
                getString(R.string.unit_sec), null));
        tools.addView(fieldRow(getString(R.string.label_gain), numberInput(gainField), null,
                pill(getString(R.string.btn_apply), PILL_OUTLINE, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        gainOp();
                    }
                })));
        tools.addView(twoPills(
                pill(getString(R.string.op_silence), PILL_DANGER, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        silenceOp();
                    }
                }),
                pill(getString(R.string.op_fill), PILL_OUTLINE, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        fillOp();
                    }
                })));

        tools.addView(twoPills(
                pill(getString(R.string.op_remove), PILL_DANGER, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        removeOp();
                    }
                }),
                pill(getString(R.string.op_crop), PILL_OUTLINE, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        cropOp();
                    }
                })));

        tools.addView(Ui.spacer(this, 8));
        tools.addView(groupHeader(getString(R.string.group_auto_fill)));
        tools.addView(fieldRow(getString(R.string.label_threshold), numberInput(thresholdField),
                "dB", null));
        tools.addView(fieldRow(getString(R.string.label_min), numberInput(minField),
                getString(R.string.unit_sec), null));
        tools.addView(Ui.spacer(this, 8));
        tools.addView(full(pill(getString(R.string.btn_trim_edges), PILL_OUTLINE, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                trimOp();
            }
        })));
        tools.addView(toolsHint(getString(R.string.tools_hint)));
        col.addView(tools);

        /* 关键帧 */
        col.addView(Ui.spacer(this, 14));
        col.addView(section(getString(R.string.section_keys)));
        LinearLayout keys = card();
        if (keyframes.isEmpty()) {
            keys.addView(toolsHint(getString(R.string.keyframe_none)));
        } else {
            for (int i = 0; i < keyframes.size(); i++) keys.addView(keyframeRow(i));
        }
        keys.addView(Ui.spacer(this, 6));
        keys.addView(full(pill(getString(R.string.add_key), PILL_OUTLINE, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showAddKeyframe();
            }
        })));
        keys.addView(Ui.spacer(this, 8));
        keys.addView(full(pill(getString(R.string.btn_apply_keys), PILL_OUTLINE, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                applyKeysOp();
            }
        })));
        keys.addView(toolsHint(getString(R.string.keys_hint)));
        col.addView(keys);

        /* 当前参数：每个可改参数都在这里显示已生效的值 */
        col.addView(Ui.spacer(this, 14));
        col.addView(section(getString(R.string.section_params)));
        LinearLayout paramCard = card();
        paramCard.addView(paramRow(getString(R.string.param_gain), PK_GAIN));
        paramCard.addView(paramRow(getString(R.string.param_fade_in), PK_FADE_IN));
        paramCard.addView(paramRow(getString(R.string.param_fade_out), PK_FADE_OUT));
        paramCard.addView(paramRow(getString(R.string.param_threshold), PK_TH));
        paramCard.addView(paramRow(getString(R.string.param_min), PK_MIN));
        paramCard.addView(paramRow(getString(R.string.param_muted), PK_MUTED));
        paramCard.addView(paramRow(getString(R.string.param_filled), PK_FILLED));
        paramCard.addView(paramRow(getString(R.string.param_trimmed), PK_TRIMMED));
        paramCard.addView(paramRow(getString(R.string.param_removed), PK_REMOVED));
        paramCard.addView(paramRow(getString(R.string.param_cropped), PK_CROPPED));
        paramCard.addView(paramRow(getString(R.string.param_undo), PK_UNDO));
        paramCard.addView(paramRow(getString(R.string.param_tracks), PK_TRACKS));
        paramCard.addView(paramRow(getString(R.string.param_keys), PK_KEYS));
        paramCard.addView(paramRow(getString(R.string.param_length), PK_LENGTH));
        paramCard.addView(paramRow(getString(R.string.param_zoom), PK_ZOOM));
        paramCard.addView(paramRow(getString(R.string.param_window), PK_WINDOW));
        paramCard.addView(paramRow(getString(R.string.param_peak), PK_PEAK));
        paramCard.addView(Ui.spacer(this, 8));
        paramCard.addView(twoPills(
                pill(getString(R.string.btn_undo), PILL_OUTLINE, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        undoOp();
                    }
                }),
                pill(getString(R.string.btn_reset), PILL_OUTLINE, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        resetOp();
                    }
                })));
        col.addView(paramCard);

        updateLive();
    }

    // ---------- 标签三：导出 ----------

    private void buildExportTab(LinearLayout col) {
        col.addView(section(getString(R.string.section_export)));
        LinearLayout card = card();
        formatCountView = Ui.tv(this, formatCountText(), 13.5f, p.primary, true);
        Ui.pad(formatCountView, this, 12, 10, 12, 6);
        card.addView(formatCountView);

        for (AudioFormat f : commonFormats()) {
            card.addView(formatRow(f));
        }
        card.addView(Ui.spacer(this, 6));
        card.addView(full(pill(getString(R.string.export_pick), PILL_OUTLINE, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showFormats();
            }
        })));
        card.addView(toolsHint(getString(R.string.export_multi_hint)));
        col.addView(card);

        col.addView(Ui.spacer(this, 14));
        col.addView(section(getString(R.string.section_actions)));
        LinearLayout runner = card();
        runner.addView(infoRow(getString(R.string.last_export),
                lastExport.length() > 0 ? lastExport : getString(R.string.export_none_yet)));
        runner.addView(Ui.spacer(this, 6));
        runner.addView(full(pill(getString(R.string.export_now), PILL_FILL, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                exportNow();
            }
        })));
        runner.addView(full(pill("批量导出多个文件", PILL_OUTLINE, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (selected == null || selected.isEmpty()) {
                    Tr.toast(MainActivity.this, "先在下面选好要导出的格式",
                            Toast.LENGTH_SHORT).show();
                    return;
                }
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("*/*");
                i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"audio/*", "video/*"});
                try {
                    startActivityForResult(i, REQ_BATCH);
                } catch (Throwable t) {
                    Tr.toast(MainActivity.this, "打不开文件选择器",
                            Toast.LENGTH_SHORT).show();
                }
            }
        })));
        runner.addView(full(pill("取消导出", PILL_OUTLINE, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                AudioExporter.CANCEL = true;
                Tr.toast(MainActivity.this, "已取消，正在写的那一种会写完",
                        Toast.LENGTH_SHORT).show();
            }
        })));
        runner.addView(toolsHint(getString(R.string.export_files_hint)));
        runner.addView(Ui.spacer(this, 6));
        runner.addView(infoRow(getString(R.string.label_target_dir), Storage.TARGET_PATH));
        if (!Storage.usesRequestedFolder(this)) {
            runner.addView(infoRow(getString(R.string.label_active_dir), Storage.activeRootPath(this)));
            runner.addView(toolsHint(getString(R.string.dir_fallback_hint)));
        }
        runner.addView(infoRowClickable(getString(R.string.label_cloud_endpoint),
                cloudEndpointValue(), new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showCloudEndpoint();
                    }
                }));
        runner.addView(infoRowClickable(getString(R.string.export_dir),
                AudioExporter.outputDir(this).getAbsolutePath(), new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        copy(AudioExporter.outputDir(MainActivity.this).getAbsolutePath());
                    }
                }));
        runner.addView(infoRowClickable(getString(R.string.log_dir),
                Storage.logDir(this).getAbsolutePath(), new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        copy(Storage.logDir(MainActivity.this).getAbsolutePath());
                    }
                }));
        runner.addView(infoRowClickable(getString(R.string.settings), null, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showSettings();
            }
        }));
        col.addView(runner);

        col.addView(Ui.spacer(this, 14));
        col.addView(section(getString(R.string.section_about)));
        LinearLayout note = Ui.col(this);
        note.setBackground(Ui.bg(this, p.surfaceAlt, 14));
        Ui.pad(note, this, 14, 12, 14, 12);
        TextView body = Ui.tv(this, getString(R.string.about_body), 12.5f, p.textSub);
        body.setLineSpacing(Ui.dp(this, 3), 1f);
        note.addView(body);
        col.addView(note);
    }

    private List<AudioFormat> commonFormats() {
        List<AudioFormat> out = new ArrayList<AudioFormat>();
        for (String id : COMMON_IDS) {
            AudioFormat f = AudioFormat.byId(id);
            if (f != null) out.add(f);
        }
        return out;
    }

    /** 导出标签里直接可勾的格式行（勾上立刻能看到圆点与文字变主色）。 */
    private LinearLayout formatRow(final AudioFormat f) {
        final Chip chip = buildChip(f.label, selected.contains(f.id));
        chip.row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                chip.on = !chip.on;
                if (chip.on) {
                    if (!selected.contains(f.id)) selected.add(f.id);
                } else {
                    selected.remove(f.id);
                }
                chip.paint();
                if (formatCountView != null) formatCountView.setText(formatCountText());
            }
        });
        return chip.row;
    }

    private String formatCountText() {
        return getString(R.string.export_selected, selected.size());
    }

    // ---------- 组件 ----------

    private View section(CharSequence title) {
        LinearLayout r = Ui.row(this);
        Ui.pad(r, this, 0, 6, 0, 8);
        View bar = new View(this);
        bar.setBackground(Ui.bg(this, p.primary, 2));
        r.addView(bar, new LinearLayout.LayoutParams(Ui.dp(this, 4), Ui.dp(this, 18)));
        r.addView(Ui.hspacer(this, 10));
        r.addView(Ui.tv(this, title, 16, p.text, true));
        return r;
    }

    private LinearLayout card() {
        LinearLayout l = Ui.col(this);
        l.setBackground(Ui.bg(this, p.surface, 16));
        Ui.pad(l, this, 6, 6, 6, 6);
        return l;
    }

    private TextView groupHeader(CharSequence text) {
        TextView t = Ui.tv(this, text, 13, p.textSub);
        Ui.pad(t, this, 8, 8, 8, 6);
        return t;
    }

    private TextView toolsHint(CharSequence text) {
        TextView t = Ui.tv(this, text, 12, p.textSub);
        t.setLineSpacing(Ui.dp(this, 3), 1f);
        Ui.pad(t, this, 8, 8, 8, 4);
        return t;
    }

    /** 左标签 + 右侧值的一行，用于展示状态，不可点。 */
    private LinearLayout infoRow(CharSequence label, CharSequence value) {
        LinearLayout r = Ui.row(this);
        Ui.pad(r, this, 12, 10, 12, 10);
        r.addView(Ui.tv(this, label, 13.5f, p.textSub),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView v = Ui.tv(this, value == null ? "" : value, 13.5f, p.text, true);
        v.setMaxLines(2);
        v.setGravity(Gravity.RIGHT);
        r.addView(v);
        return r;
    }

    /** 同上，但整行可点（复制路径、打开设置）。 */
    private LinearLayout infoRowClickable(CharSequence label, CharSequence value, View.OnClickListener l) {
        LinearLayout r = infoRow(label, value);
        Ui.clickable(this, r, p, 12);
        r.setOnClickListener(l);
        return r;
    }

    /** 当前参数行：右侧值由 updateLive() 刷新。 */
    private LinearLayout paramRow(CharSequence label, String key) {
        LinearLayout r = Ui.row(this);
        Ui.pad(r, this, 12, 8, 12, 8);
        r.addView(Ui.tv(this, label, 13, p.textSub),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView v = Ui.tv(this, "—", 13, p.primary, true);
        v.setGravity(Gravity.RIGHT);
        r.addView(v);
        params.put(key, v);
        return r;
    }

    /** 药丸按钮：填充 / 描边 / 警示描边三种样式。 */
    private TextView pill(CharSequence text, int style, View.OnClickListener l) {
        int color = style == PILL_FILL ? p.onPrimary : style == PILL_DANGER ? p.danger : p.primary;
        TextView t = Ui.tv(this, text, 14.5f, color, true);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(Ui.dp(this, 44));
        Ui.pad(t, this, 12, 10, 12, 10);
        Drawable base = style == PILL_FILL
                ? Ui.bg(this, p.primary, 10)
                : Ui.bgStroke(this, 0x00000000, 10,
                style == PILL_DANGER ? p.danger : p.primary, 1.2f);
        t.setBackground(Ui.ripple(this, base, p.dark ? 0x33FFFFFF : 0x3316B98C));
        t.setClickable(true);
        t.setFocusable(true);
        if (l != null) t.setOnClickListener(l);
        return t;
    }

    /** 让控件独占一行。 */
    private View full(View v) {
        v.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return v;
    }

    /** 并排两个等宽控件。 */
    private View twoPills(View left, View right) {
        LinearLayout row = Ui.row(this);
        Ui.pad(row, this, 0, 4, 0, 4);
        LinearLayout.LayoutParams a = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        LinearLayout.LayoutParams b = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        b.leftMargin = Ui.dp(this, 10);
        row.addView(left, a);
        row.addView(right, b);
        return row;
    }

    /** 标签 + 输入框（+ 单位 / 按钮）的一行，可输入、可应用。 */
    private LinearLayout fieldRow(CharSequence label, EditText input, String suffix, View trailing) {
        LinearLayout r = Ui.row(this);
        Ui.pad(r, this, 8, 6, 8, 6);
        TextView lab = Ui.tv(this, label, 13, p.textSub);
        lab.setMinWidth(Ui.dp(this, 52));
        r.addView(lab);
        r.addView(Ui.hspacer(this, 10));
        r.addView(input, new LinearLayout.LayoutParams(0, Ui.dp(this, 42), 1f));
        if (suffix != null) {
            r.addView(Ui.hspacer(this, 8));
            r.addView(Ui.tv(this, suffix, 13, p.textSub));
        }
        if (trailing != null) {
            r.addView(Ui.hspacer(this, 8));
            r.addView(trailing, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        return r;
    }

    private EditText numberInput(Holder h) {
        EditText e = new TrEditText(this);
        e.setText(h.value);
        e.setTextColor(p.text);
        e.setHintTextColor(p.textSub);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL
                | InputType.TYPE_NUMBER_FLAG_SIGNED);
        e.setSingleLine(true);
        e.setImeOptions(EditorInfo.IME_ACTION_DONE);
        e.setTextSize(14);
        Ui.pad(e, this, 10, 6, 10, 6);
        e.setBackground(Ui.bgStroke(this, p.surfaceAlt, 10, p.divider, 1));
        bind(e, h);
        return e;
    }

    /** 输入框的内容实时写回 Holder，整页重建后数字不会丢。 */
    private void bind(final EditText e, final Holder h) {
        e.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                h.value = s == null ? "" : s.toString();
            }
        });
    }

    private FrameLayout roundButton(int glyph, boolean filled) {
        FrameLayout f = new FrameLayout(this);
        GradientDrawable bg = Ui.bg(this, filled ? p.primary : p.surfaceAlt, 40);
        bg.setShape(GradientDrawable.OVAL);
        if (!filled) bg.setStroke(Math.max(1, Ui.dp(this, 1.2f)), p.divider);
        f.setBackground(Ui.ripple(this, bg, p.dark ? 0x33FFFFFF : 0x3316B98C));
        GlyphView g = new GlyphView(this);
        g.setGlyph(glyph);
        g.setTint(filled ? p.onPrimary : p.textSub);
        f.addView(g, new FrameLayout.LayoutParams(Ui.dp(this, 17), Ui.dp(this, 17), Gravity.CENTER));
        f.setClickable(true);
        f.setFocusable(true);
        return f;
    }

    private LinearLayout keyframeRow(final int index) {
        final Keyframe k = keyframes.get(index);
        LinearLayout r = Ui.row(this);
        Ui.pad(r, this, 12, 10, 8, 10);
        r.setBackground(Ui.bg(this, p.surfaceAlt, 12));
        TextView info = Ui.tv(this, getString(R.string.keyframe_item, k.timeMs,
                String.valueOf(k.gain), getString(curveLabelRes(k.curve.type))), 13.5f, p.text);
        info.setMaxLines(2);
        r.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView del = Ui.tv(this, getString(R.string.remove), 13, p.danger, true);
        Ui.pad(del, this, 10, 6, 6, 6);
        Ui.clickable(this, del, p, 10);
        del.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (index >= 0 && index < keyframes.size()) keyframes.remove(index);
                if (editor != null) editor.keysPending = !keyframes.isEmpty();
                refresh();
            }
        });
        r.addView(del);
        return r;
    }

    /** 导出格式行：圆点 + 文字，勾选态用主色。 */
    private final class Chip {
        boolean on;
        LinearLayout row;
        View dot;
        TextView text;

        void paint() {
            GradientDrawable g = Ui.bg(MainActivity.this, on ? p.primary : p.divider, 20);
            g.setShape(GradientDrawable.OVAL);
            dot.setBackground(g);
            text.setTextColor(on ? p.primary : p.text);
            text.setTypeface(Typeface.create(text.getTypeface(), on ? Typeface.BOLD : Typeface.NORMAL));
        }
    }

    private Chip buildChip(CharSequence label, boolean on) {
        Chip chip = new Chip();
        chip.on = on;
        LinearLayout r = Ui.row(this);
        Ui.pad(r, this, 12, 10, 12, 10);
        r.setMinimumHeight(Ui.dp(this, 48));
        View dot = new View(this);
        r.addView(dot, new LinearLayout.LayoutParams(Ui.dp(this, 12), Ui.dp(this, 12)));
        r.addView(Ui.hspacer(this, 12));
        TextView t = Ui.tv(this, label, 13.5f, p.text);
        t.setMaxLines(2);
        r.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Ui.clickable(this, r, p, 12);
        chip.row = r;
        chip.dot = dot;
        chip.text = t;
        chip.paint();
        return chip;
    }

    // ---------- 原地刷新：改完立刻看到变化 ----------

    private void updateLive() {
        if (statusView != null) statusView.setText(status);
        if (selectionView != null) selectionView.setText(selectionLabel());

        boolean has = editor != null;
        setParam(PK_GAIN, has ? "×" + num(editor.appliedGain) : getString(R.string.value_none));
        setParam(PK_FADE_IN, has && editor.appliedFadeInMs > 0
                ? fmtSec(editor.appliedFadeInMs) + " " + getString(R.string.unit_sec)
                : getString(R.string.value_none));
        setParam(PK_FADE_OUT, has && editor.appliedFadeOutMs > 0
                ? fmtSec(editor.appliedFadeOutMs) + " " + getString(R.string.unit_sec)
                : getString(R.string.value_none));
        setParam(PK_TH, num(editor == null ? -45f : editor.appliedThresholdDb) + " dB");
        setParam(PK_MIN, fmtSec(editor == null ? 80 : editor.appliedMinMs) + " "
                + getString(R.string.unit_sec));
        setParam(PK_MUTED, getString(R.string.value_segments, editor == null ? 0 : editor.mutedSegments));
        setParam(PK_FILLED, getString(R.string.value_segments, editor == null ? 0 : editor.filledSegments));
        setParam(PK_TRIMMED, editor != null && editor.trimmedMs > 0
                ? fmtSec(editor.trimmedMs) + " " + getString(R.string.unit_sec)
                : getString(R.string.value_none));
        if (keyframes.isEmpty()) {
            setParam(PK_KEYS, getString(R.string.value_none));
        } else {
            boolean applied = editor != null && !editor.keysPending;
            setParam(PK_KEYS, getString(R.string.keys_count, keyframes.size()) + " · "
                    + getString(applied ? R.string.keys_applied : R.string.keys_pending));
        }
        setParam(PK_LENGTH, editor == null ? "—" : fmtMs(editor.durationMs()));
        setParam(PK_PEAK, editor == null ? "—" : num(editor.peak()));
        setParam(PK_REMOVED, editor != null && editor.removedMs > 0
                ? fmtSec(editor.removedMs) + " " + getString(R.string.unit_sec)
                : getString(R.string.value_none));
        setParam(PK_CROPPED, editor != null && editor.croppedMs > 0
                ? fmtSec(editor.croppedMs) + " " + getString(R.string.unit_sec)
                : getString(R.string.value_none));
        setParam(PK_UNDO, getString(R.string.value_steps, editor == null ? 0 : editor.undoCount()));
        setParam(PK_TRACKS, getString(R.string.value_tracks, mergedCount));
        setParam(PK_ZOOM, num(zoom) + " " + getString(R.string.unit_zoom));
        setParam(PK_WINDOW, editor == null ? "—"
                : fmtMs(viewStartMs) + " – " + fmtMs(viewStartMs + windowMs()));

        if (wave != null) wave.invalidate();
        updateTimeLabel();
    }

    private void setParam(String key, String value) {
        TextView v = params.get(key);
        if (v != null && value != null) v.setText(value);
    }

    private String selectionLabel() {
        if (editor == null || !editor.hasSelection()) return getString(R.string.selection_label)
                + "：" + getString(R.string.selection_none);
        return getString(R.string.selection_label) + "："
                + getString(R.string.selection_range, fmtMs(editor.selStartMs()), fmtMs(editor.selEndMs()));
    }

    private void updateTimeLabel() {
        if (timeView == null) return;
        int dur = editor == null ? 0 : editor.durationMs();
        /* 没在播放时沿用当前播放头，避免把用户刚拖到的位置又推回 0 */
        int pos = wave == null ? 0 : wave.playheadMs();
        if (player != null) {
            try {
                pos = player.getCurrentPosition();
            } catch (Throwable ignored) {
            }
        }
        timeView.setText(fmtMs(pos) + " / " + fmtMs(dur)
                + (zoom > 1f ? "  ·  " + num(zoom) + " " + getString(R.string.unit_zoom) : ""));
        if (player != null && wave != null) wave.setPlayhead(pos);
        if (player != null && seekStrip != null) seekStrip.setPosition(pos);

        /* 居中跟随：只在真的播放时把视角一直锁在播放头中间 */
        if (player != null && followCenter && dur > 0) {
            setViewAround(pos);
            int win = windowMs();
            if (win >= dur) viewStartMs = 0;
            else viewStartMs = Math.max(0, Math.min(dur - win, viewStartMs));
            if (wave != null) {
                wave.setZoom(zoom);
                wave.setViewStartMs(viewStartMs);
            }
            if (overview != null) {
                overview.setWindow(viewStartMs, windowMs());
                overview.setPlayhead(pos);
            }
        }
    }

    // ---------- 视角：横向放大、平移与播放跟随 ----------

    private float clampZoom(float z) {
        return Math.max(1f, Math.min(WaveView.MAX_ZOOM, z));
    }

    /** 当前显示窗口的毫秒长度。 */
    private int windowMs() {
        int dur = editor == null ? 0 : editor.durationMs();
        if (dur <= 0) return 1;
        return Math.max(1, Math.round(dur / zoom));
    }

    /** 把视角同步到波形与扩展进度条，并刷新读数。 */
    private void applyView() {
        int dur = editor == null ? 0 : editor.durationMs();
        int win = windowMs();
        if (dur <= 0 || win >= dur) viewStartMs = 0;
        else viewStartMs = Math.max(0, Math.min(dur - win, viewStartMs));
        if (wave != null) {
            wave.setZoom(zoom);
            wave.setViewStartMs(viewStartMs);
        }
        if (overview != null) {
            overview.setWindow(viewStartMs, windowMs());
            overview.setPlayhead(wave == null ? 0 : wave.playheadMs());
        }
        if (seekStrip != null) {
            seekStrip.setDuration(dur);
            seekStrip.setPosition(wave == null ? 0 : wave.playheadMs());
        }
        updateLive();
    }

    /** 让显示窗口的中心落在给定位置。 */
    private void setViewAround(int centerMs) {
        viewStartMs = centerMs - windowMs() / 2;
    }

    /** 播放进度拖动到位：定位播放头、跳转播放位置；居中跟随时把视角一起挪过去。 */
    private void seekTo(int ms) {
        if (editor == null) return;
        int dur = editor.durationMs();
        int pos = Math.max(0, Math.min(dur, ms));
        if (player != null) {
            try {
                player.seekTo(pos);
            } catch (Throwable ignored) {
            }
        }
        if (wave != null) wave.setPlayhead(pos);
        if (followCenter) setViewAround(pos);
        status = getString(R.string.status_seek, fmtMs(pos));
        applyView();
    }

    private void zoomBy(float factor) {
        int center = 0;
        if (wave != null) center = wave.playheadMs();
        if (center <= 0) center = viewStartMs + windowMs() / 2;
        zoom = clampZoom(zoom * factor);
        setViewAround(center);
        status = zoom <= 1f ? getString(R.string.status_fit)
                : getString(R.string.status_zoom, num(zoom), fmtMs(windowMs()));
        applyView();
    }

    private void fitAll() {
        zoom = 1f;
        viewStartMs = 0;
        status = getString(R.string.status_fit);
        applyView();
    }

    private void toggleFollow() {
        followCenter = !followCenter;
        status = getString(R.string.status_follow,
                getString(followCenter ? R.string.state_on : R.string.state_off));
        if (followCenter && wave != null) setViewAround(wave.playheadMs());
        refresh();
    }

    // ---------- 处理操作 ----------

    private boolean requireEditor() {
        if (editor == null) {
            status = getString(R.string.status_need_audio);
            updateLive();
            return false;
        }
        return true;
    }

    private void gainOp() {
        if (!requireEditor()) return;
        float g = parseFloat(gainField.value, 1f);
        if (g < 0f) g = 0f;
        gainField.value = num(g);
        editor.applyGain(g);
        status = getString(R.string.status_gain, num(g), num(editor.peak()));
        updateLive();
    }

    private void fadeOp(boolean in) {
        if (!requireEditor()) return;
        int ms = Math.max(0, Math.round(parseFloat(durationField.value, 0.5f) * 1000));
        if (in) {
            editor.applyFadeIn(ms);
            status = getString(R.string.status_fade_in, fmtSec(ms));
        } else {
            editor.applyFadeOut(ms);
            status = getString(R.string.status_fade_out, fmtSec(ms));
        }
        updateLive();
    }

    private void silenceOp() {
        if (!requireEditor()) return;
        float db = parseFloat(thresholdField.value, -45f);
        int n = editor.muteBelowDb(db);
        status = getString(R.string.status_muted, n);
        updateLive();
    }

    private void fillOp() {
        if (!requireEditor()) return;
        float db = parseFloat(thresholdField.value, -45f);
        int ms = Math.max(1, Math.round(parseFloat(minField.value, 0.08f) * 1000));
        int n = editor.fillBelowDb(db, ms);
        status = getString(R.string.status_filled, n);
        updateLive();
    }

    private void detectOp() {
        if (!requireEditor()) return;
        float db = parseFloat(thresholdField.value, -45f);
        int ms = Math.max(1, Math.round(parseFloat(minField.value, 0.08f) * 1000));
        editor.clearSelection();
        int n = editor.fillBelowDb(db, ms);
        status = n > 0 ? getString(R.string.status_detected, n)
                : getString(R.string.status_detected_none);
        updateLive();
    }

    private void trimOp() {
        if (!requireEditor()) return;
        float db = parseFloat(thresholdField.value, -45f);
        int ms = Math.max(1, Math.round(parseFloat(minField.value, 0.08f) * 1000));
        int removed = editor.trimEdges(db, ms);
        status = removed > 0 ? getString(R.string.status_trimmed, fmtSec(removed))
                : getString(R.string.status_trim_none);
        updateLive();
    }

    private void applyKeysOp() {
        if (!requireEditor()) return;
        if (keyframes.isEmpty()) {
            status = getString(R.string.keyframe_none);
            updateLive();
            return;
        }
        editor.applyKeyframes(keyframes);
        status = getString(R.string.status_keys, keyframes.size());
        updateLive();
    }

    private void resetOp() {
        if (!requireEditor()) return;
        editor.reset();
        status = getString(R.string.status_reset);
        updateLive();
    }

    /** 撤回一步：改错了直接退回去，连续点就连续退。 */
    private void undoOp() {
        if (!requireEditor()) return;
        if (!editor.undo()) {
            status = getString(R.string.status_undo_none);
            updateLive();
            return;
        }
        status = getString(R.string.status_undo, editor.undoCount());
        applyView();
    }

    /** 去除选中：这一段真正删掉，波形上不再显示，导出也不再包含。 */
    private void removeOp() {
        if (!requireEditor()) return;
        if (!editor.hasSelection()) {
            status = getString(R.string.status_need_selection);
            updateLive();
            return;
        }
        int removed = editor.removeSelection();
        status = removed > 0
                ? getString(R.string.status_removed, fmtSec(removed))
                : getString(R.string.status_need_selection);
        applyView();
    }

    /** 裁剪成选中：只保留这一段，其余不再显示。 */
    private void cropOp() {
        if (!requireEditor()) return;
        if (!editor.hasSelection()) {
            status = getString(R.string.status_need_selection);
            updateLive();
            return;
        }
        int cropped = editor.cropToSelection();
        status = cropped > 0
                ? getString(R.string.status_cropped, fmtMs(editor.durationMs()))
                : getString(R.string.status_need_selection);
        applyView();
    }

    private float parseFloat(String text, float fallback) {
        try {
            return Float.parseFloat(text.trim());
        } catch (Throwable t) {
            return fallback;
        }
    }

    // ---------- 播放 ----------

    private void togglePlay() {
        if (!requireEditor()) return;
        if (player != null && player.isPlaying()) {
            stopPlay();
            status = getString(R.string.status_stopped);
            updateLive();
            return;
        }
        if (playPreparing) return;
        playPreparing = true;
        status = getString(R.string.status_prepare);
        updateLive();

        final Editor ed = editor;
        new Thread(new Runnable() {
            @Override
            public void run() {
                File target = null;
                try {
                    short[] data = ed.workingRef();
                    File f = new File(getCacheDir(), "vae_preview.wav");
                    if (AudioExporter.writeWav(f, data, ed.sampleRate, ed.channels, AudioFormat.PCM16)) {
                        target = f;
                    }
                } catch (Throwable ignored) {
                }
                final File ready = target;
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        playPreparing = false;
                        startPlayer(ready);
                    }
                });
            }
        }).start();
    }

    private void startPlayer(File f) {
        stopPlay();
        if (f == null) {
            status = getString(R.string.status_play_failed);
            updateLive();
            return;
        }
        try {
            MediaPlayer mp = new MediaPlayer();
            mp.setDataSource(f.getAbsolutePath());
            mp.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override
                public void onCompletion(MediaPlayer m) {
                    stopPlay();
                    status = getString(R.string.status_stopped);
                    updateLive();
                }
            });
            mp.prepare();
            mp.start();
            player = mp;
            status = getString(R.string.status_playing);
            ui.post(tick);
        } catch (Throwable t) {
            status = getString(R.string.status_play_failed);
        }
        updateLive();
    }

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (player == null) return;
            updateTimeLabel();
            ui.postDelayed(this, 120);
        }
    };

    private void stopPlay() {
        ui.removeCallbacks(tick);
        if (player != null) {
            try {
                player.stop();
            } catch (Throwable ignored) {
            }
            try {
                player.release();
            } catch (Throwable ignored) {
            }
            player = null;
        }
        if (timeView != null) {
            timeView.setText(fmtMs(0) + " / " + fmtMs(editor == null ? 0 : editor.durationMs()));
        }
        if (wave != null) wave.setPlayhead(0);
        if (seekStrip != null) seekStrip.setPosition(0);
    }

    // ---------- 关键帧弹窗 ----------

    private void showAddKeyframe() {
        LinearLayout content = Ui.col(this);
        content.addView(labelText(R.string.key_time));
        final EditText time = sheetNumberInput("0", false);
        content.addView(time);
        content.addView(Ui.spacer(this, 10));
        content.addView(labelText(R.string.key_gain));
        final EditText gain = sheetNumberInput("1.0", true);
        content.addView(gain);
        content.addView(Ui.spacer(this, 12));
        content.addView(labelText(R.string.key_curve));

        final int[] curveType = {Curve.LINEAR};
        final List<LinearLayout> rows = new ArrayList<LinearLayout>();
        final List<TextView> texts = new ArrayList<TextView>();
        final List<View> dots = new ArrayList<View>();
        int[] types = {Curve.LINEAR, Curve.EASE_IN, Curve.EASE_OUT, Curve.EASE_IN_OUT,
                Curve.EXP, Curve.SMOOTH, Curve.CUSTOM};
        for (final int type : types) {
            final LinearLayout row = Sheet.choice(this, p, getString(curveLabelRes(type)), false);
            final View dot = row.getChildAt(0);
            final TextView label = (TextView) row.getChildAt(2);
            final EditText customInput = textInput("0.2,0.0,0.8,1.0");
            final LinearLayout customCell = Ui.col(this);
            customCell.addView(customInput);
            customCell.setVisibility(type == Curve.CUSTOM ? View.VISIBLE : View.GONE);
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    curveType[0] = type;
                    paintChips(rows, texts, dots, type);
                    customCell.setVisibility(type == Curve.CUSTOM ? View.VISIBLE : View.GONE);
                }
            });
            rows.add(row);
            texts.add(label);
            dots.add(dot);
            content.addView(row);
            content.addView(customCell);
            /* 记住自定义输入框，确认时读取 */
            if (type == Curve.CUSTOM) {
                KEY_CUSTOM[0] = customInput;
            }
        }
        paintChips(rows, texts, dots, Curve.LINEAR);

        final AlertDialog[] holder = new AlertDialog[1];
        LinearLayout ok = Sheet.row(this, p, getString(R.string.action_ok), null, p.primary);
        ok.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int timeMs = Math.max(0, Math.round(parseFloat(time.getText().toString(), 0f)));
                float g = Math.max(0f, parseFloat(gain.getText().toString(), 1f));
                Curve curve = curveFrom(curveType[0], KEY_CUSTOM[0]);
                keyframes.add(new Keyframe(timeMs, g, curve));
                if (editor != null) editor.keysPending = true;
                if (holder[0] != null) holder[0].dismiss();
                refresh();
            }
        });
        content.addView(Ui.spacer(this, 8));
        content.addView(ok);
        LinearLayout cancel = Sheet.row(this, p, getString(R.string.action_cancel), null, p.textSub);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
            }
        });
        content.addView(cancel);

        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, getString(R.string.add_key)));
        body.addView(Sheet.scroll(this, content, Sheet.heightDp(this, 0.48f)));
        holder[0] = Sheet.show(this, p, body);
    }

    /** 自定义曲线输入框的临时存放（弹窗内只有一个）。 */
    private final EditText[] KEY_CUSTOM = new EditText[1];

    private Curve curveFrom(int type, EditText custom) {
        if (type != Curve.CUSTOM || custom == null) return Curve.of(type);
        try {
            String[] parts = custom.getText().toString().trim().split(",");
            if (parts.length >= 4) {
                return Curve.custom(Float.parseFloat(parts[0].trim()), Float.parseFloat(parts[1].trim()),
                        Float.parseFloat(parts[2].trim()), Float.parseFloat(parts[3].trim()));
            }
        } catch (Throwable ignored) {
        }
        return Curve.of(Curve.LINEAR);
    }

    private void paintChips(List<LinearLayout> rows, List<TextView> texts, List<View> dots, int active) {
        int[] types = {Curve.LINEAR, Curve.EASE_IN, Curve.EASE_OUT, Curve.EASE_IN_OUT,
                Curve.EXP, Curve.SMOOTH, Curve.CUSTOM};
        for (int i = 0; i < rows.size(); i++) {
            boolean on = types[i] == active;
            GradientDrawable g = Ui.bg(this, on ? p.primary : p.divider, 20);
            g.setShape(GradientDrawable.OVAL);
            dots.get(i).setBackground(g);
            texts.get(i).setTextColor(on ? p.primary : p.text);
            texts.get(i).setTypeface(Typeface.create(texts.get(i).getTypeface(),
                    on ? Typeface.BOLD : Typeface.NORMAL));
        }
    }

    private int curveLabelRes(int type) {
        switch (type) {
            case Curve.EASE_IN:
                return R.string.curve_ease_in;
            case Curve.EASE_OUT:
                return R.string.curve_ease_out;
            case Curve.EASE_IN_OUT:
                return R.string.curve_ease_in_out;
            case Curve.EXP:
                return R.string.curve_exp;
            case Curve.SMOOTH:
                return R.string.curve_smooth;
            case Curve.CUSTOM:
                return R.string.curve_custom;
            default:
                return R.string.curve_linear;
        }
    }

    private EditText textInput(String initial) {
        EditText e = new TrEditText(this);
        e.setText(initial);
        e.setTextColor(p.text);
        e.setHintTextColor(p.textSub);
        e.setInputType(InputType.TYPE_CLASS_TEXT);
        e.setSingleLine(true);
        e.setImeOptions(EditorInfo.IME_ACTION_DONE);
        Ui.pad(e, this, 12, 10, 12, 10);
        e.setBackground(Ui.bgStroke(this, p.surfaceAlt, 10, p.divider, 1));
        return e;
    }

    private EditText sheetNumberInput(String initial, boolean decimal) {
        EditText e = new TrEditText(this);
        e.setText(initial);
        e.setTextColor(p.text);
        e.setHintTextColor(p.textSub);
        int type = InputType.TYPE_CLASS_NUMBER;
        if (decimal) type |= InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED;
        e.setInputType(type);
        e.setImeOptions(EditorInfo.IME_ACTION_DONE);
        Ui.pad(e, this, 12, 10, 12, 10);
        e.setBackground(Ui.bgStroke(this, p.surfaceAlt, 10, p.divider, 1));
        return e;
    }

    // ---------- 导出格式多选 ----------

    private void showFormats() {
        final LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, getString(R.string.export_pick)));
        body.addView(Sheet.note(this, p, getString(R.string.export_multi_hint)));

        LinearLayout list = Ui.col(this);
        final List<AudioFormat> all = AudioFormat.all();
        final List<Chip> chips = new ArrayList<Chip>();
        for (final AudioFormat f : all) {
            final Chip chip = buildChip(f.label, selected.contains(f.id));
            chip.row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    chip.on = !chip.on;
                    if (chip.on) {
                        if (!selected.contains(f.id)) selected.add(f.id);
                    } else {
                        selected.remove(f.id);
                    }
                    chip.paint();
                    if (formatCountView != null) formatCountView.setText(formatCountText());
                }
            });
            chips.add(chip);
            list.addView(chip.row);
        }
        body.addView(Sheet.scroll(this, list, Sheet.heightDp(this, 0.55f)));

        LinearLayout close = Sheet.row(this, p, getString(R.string.action_close), null, p.primary);
        close.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Sheet.dismissTop(MainActivity.this);
                refresh();
            }
        });
        body.addView(close);
        Sheet.show(this, p, body);
    }

    private void exportNow() {
        if (editor == null) {
            status = getString(R.string.export_no_audio);
            updateLive();
            Tr.toast(this, R.string.export_no_audio, Toast.LENGTH_LONG).show();
            return;
        }
        if (selected.isEmpty()) {
            Tr.toast(this, R.string.export_none, Toast.LENGTH_LONG).show();
            return;
        }
        final List<AudioFormat> formats = new ArrayList<AudioFormat>();
        for (String id : selected) {
            AudioFormat f = AudioFormat.byId(id);
            if (f != null) formats.add(f);
        }
        if (formats.isEmpty()) {
            Tr.toast(this, R.string.export_none, Toast.LENGTH_LONG).show();
            return;
        }

        final Editor ed = editor;
        final String name = sourceName;
        AudioExporter.CANCEL = false;
        Tr.toast(this, R.string.exporting, Toast.LENGTH_SHORT).show();
        IslandProgress.send(this, "导出 " + (name == null ? "音频" : name), 0);

        new Thread(new Runnable() {
            @Override
            public void run() {
                runExport(ed, name, formats);
                IslandProgress.send(MainActivity.this, "导出", -1);
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        refresh();
                    }
                });
            }
        }).start();
    }

    /** 自检入口：同一段导出逻辑，直接在当前线程跑完。 */
    void exportSelectedNow() {
        if (editor == null || selected.isEmpty()) return;
        runExport(editor, sourceName, selectedFormats());
        refresh();
    }

    /** 一次选多个文件，逐个解码再按当前选中的格式导出，结果合成一句话。 */
    private void batchExport(Intent data) {
        final List<Uri> uris = new ArrayList<Uri>();
        ClipData clip = data.getClipData();
        if (clip != null) {
            for (int i = 0; i < clip.getItemCount(); i++) uris.add(clip.getItemAt(i).getUri());
        } else if (data.getData() != null) {
            uris.add(data.getData());
        }
        if (uris.isEmpty()) return;
        final List<AudioFormat> formats = selectedFormats();
        AudioExporter.CANCEL = false;
        decoding = true;
        refresh();
        new Thread(new Runnable() {
            @Override
            public void run() {
                int done = 0, failed = 0;
                StringBuilder names = new StringBuilder();
                for (Uri u : uris) {
                    if (AudioExporter.CANCEL) break;
                    try {
                        AudioLoader.Loaded l = AudioLoader.load(MainActivity.this, u);
                        AudioExporter.Report r = AudioExporter.exportDetailed(
                                MainActivity.this, displayName(u), l.pcm, l.sampleRate,
                                l.channels, formats, LocaleHelper.cloudEndpoint(MainActivity.this));
                        int ok = r.written().size();
                        done += ok;
                        if (ok == 0) failed++;
                        if (names.length() < 80) names.append(displayName(u)).append("；");
                    } catch (Throwable t) {
                        failed++;
                    }
                }
                final int fdone = done, ffailed = failed;
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        decoding = false;
                        String text = "批量导出完成：写出 " + fdone + " 个文件"
                                + (ffailed > 0 ? "，" + ffailed + " 个文件失败" : "");
                        lastExport = text;
                        status = text;
                        refresh();
                        Tr.toast(MainActivity.this, text, Toast.LENGTH_LONG).show();
                    }
                });
            }
        }, "batch-export").start();
    }

    private List<AudioFormat> selectedFormats() {
        List<AudioFormat> formats = new ArrayList<AudioFormat>();
        for (String id : selected) {
            AudioFormat f = AudioFormat.byId(id);
            if (f != null) formats.add(f);
        }
        return formats;
    }

    /** 真正执行导出：把写出的文件与写不出的原因一起报出来。 */
    private void runExport(Editor ed, String name, List<AudioFormat> formats) {
        AudioExporter.Report report;
        try {
            report = AudioExporter.exportDetailed(this, name, ed.workingRef(), ed.sampleRate,
                    ed.channels, formats, LocaleHelper.cloudEndpoint(this));
        } catch (Throwable t) {
            report = new AudioExporter.Report();
        }
        String text = buildReportText(report);
        lastExport = text;
        status = text;
    }

    private String buildReportText(AudioExporter.Report report) {
        List<File> written = report.written();
        String head;
        if (written.isEmpty()) {
            head = getString(R.string.export_report_none);
        } else {
            head = getString(R.string.export_report_written, written.size())
                    + " · " + written.get(0).getName()
                    + (written.size() > 1 ? " 等" : "");
        }
        String reasons = reasonSummary(report);
        return reasons.length() == 0 ? head : head + "；" + reasons;
    }

    /** 把各类失败原因归并成一句话，点完导出就能看出为什么少了文件。 */
    private String reasonSummary(AudioExporter.Report report) {
        int noEncoder = 0;
        int needEndpoint = 0;
        int offline = 0;
        int network = 0;
        int io = 0;
        for (AudioExporter.Outcome o : report.outcomes) {
            if (o.ok()) continue;
            if (o.status == AudioExporter.FAIL_NO_ENCODER) noEncoder++;
            else if (o.status == AudioExporter.FAIL_NEED_ENDPOINT) needEndpoint++;
            else if (o.status == AudioExporter.FAIL_OFFLINE) offline++;
            else if (o.status == AudioExporter.FAIL_NETWORK) network++;
            else io++;
        }
        StringBuilder sb = new StringBuilder();
        appendReason(sb, noEncoder, getString(R.string.reason_no_encoder));
        appendReason(sb, needEndpoint, getString(R.string.reason_need_endpoint));
        appendReason(sb, offline, getString(R.string.reason_offline));
        appendReason(sb, network, getString(R.string.reason_network));
        appendReason(sb, io, getString(R.string.reason_io));
        return sb.toString();
    }

    private void appendReason(StringBuilder sb, int count, String pattern) {
        if (count <= 0) return;
        if (sb.length() > 0) sb.append("；");
        sb.append(String.format(Locale.CHINA, pattern, count));
    }

    // ---------- 云端转码地址 ----------

    private String cloudEndpointValue() {
        String v = LocaleHelper.cloudEndpoint(this);
        return v.length() == 0 ? getString(R.string.cloud_endpoint_none) : v;
    }

    private void showCloudEndpoint() {
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, getString(R.string.cloud_endpoint_title)));
        body.addView(Sheet.note(this, p, getString(R.string.cloud_endpoint_hint)));
        final EditText input = textInput(LocaleHelper.cloudEndpoint(this));
        body.addView(input);

        final AlertDialog[] holder = new AlertDialog[1];
        LinearLayout ok = Sheet.row(this, p, getString(R.string.action_ok), null, p.primary);
        ok.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String v2 = input.getText().toString().trim();
                if (v2.length() > 0 && !v2.startsWith("http://") && !v2.startsWith("https://")) {
                    Tr.toast(MainActivity.this, R.string.cloud_endpoint_bad,
                            Toast.LENGTH_LONG).show();
                    return;
                }
                LocaleHelper.setCloudEndpoint(MainActivity.this, v2);
                if (holder[0] != null) holder[0].dismiss();
                refresh();
            }
        });
        body.addView(Ui.spacer(this, 8));
        body.addView(ok);
        LinearLayout cancel = Sheet.row(this, p, getString(R.string.action_cancel), null, p.textSub);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
            }
        });
        body.addView(cancel);
        holder[0] = Sheet.show(this, p, body);
    }

    // ---------- 设置 ----------

    private void showSettings() {
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, getString(R.string.settings)));

        LinearLayout list = Ui.col(this);
        list.addView(settingHeader(getString(R.string.settings_theme)));
        String theme = LocaleHelper.theme(this);
        list.addView(choice(getString(R.string.theme_auto), "auto".equals(theme), new Runnable() {
            @Override
            public void run() {
                LocaleHelper.setTheme(MainActivity.this, "auto");
                refresh();
            }
        }));
        list.addView(choice(getString(R.string.theme_light), "light".equals(theme), new Runnable() {
            @Override
            public void run() {
                LocaleHelper.setTheme(MainActivity.this, "light");
                refresh();
            }
        }));
        list.addView(choice(getString(R.string.theme_dark), "dark".equals(theme), new Runnable() {
            @Override
            public void run() {
                LocaleHelper.setTheme(MainActivity.this, "dark");
                refresh();
            }
        }));

        list.addView(Ui.spacer(this, 10));
        list.addView(settingHeader(getString(R.string.settings_font)));
        String font = LocaleHelper.font(this);
        list.addView(choice(getString(R.string.font_small), "small".equals(font), fontSink("small")));
        list.addView(choice(getString(R.string.font_normal), "normal".equals(font), fontSink("normal")));
        list.addView(choice(getString(R.string.font_large), "large".equals(font), fontSink("large")));
        list.addView(choice(getString(R.string.font_xlarge), "xlarge".equals(font), fontSink("xlarge")));

        list.addView(Ui.spacer(this, 10));
        list.addView(settingHeader(getString(R.string.settings_anim)));
        String anim = LocaleHelper.animSpeed(this);
        list.addView(choice(getString(R.string.anim_off), "off".equals(anim), animSink("off")));
        list.addView(choice(getString(R.string.anim_slow), "slow".equals(anim), animSink("slow")));
        list.addView(choice(getString(R.string.anim_normal), "normal".equals(anim), animSink("normal")));
        list.addView(choice(getString(R.string.anim_fast), "fast".equals(anim), animSink("fast")));

        body.addView(Sheet.scroll(this, list, Sheet.heightDp(this, 0.6f)));
        LinearLayout close = Sheet.row(this, p, getString(R.string.action_close), null, p.primary);
        close.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Sheet.dismissTop(MainActivity.this);
                refresh();
            }
        });
        body.addView(close);
        Sheet.show(this, p, body);
    }

    private Runnable fontSink(final String value) {
        return new Runnable() {
            @Override
            public void run() {
                LocaleHelper.setFont(MainActivity.this, value);
                Ui.setScale(LocaleHelper.fontFactor(MainActivity.this));
                refresh();
            }
        };
    }

    private Runnable animSink(final String value) {
        return new Runnable() {
            @Override
            public void run() {
                LocaleHelper.setAnimSpeed(MainActivity.this, value);
                refresh();
            }
        };
    }

    private TextView settingHeader(CharSequence title) {
        TextView t = Ui.tv(this, title, 13.5f, p.text, true);
        Ui.pad(t, this, 12, 16, 12, 6);
        return t;
    }

    private LinearLayout choice(CharSequence label, boolean checked, final Runnable action) {
        LinearLayout r = Sheet.choice(this, p, label, checked);
        /* 卡片式底色 + 行间空隙：每一项都分开，不贴在一起 */
        r.setBackground(Ui.ripple(this, Ui.bg(this, p.surfaceAlt, 12),
                p.dark ? 0x33FFFFFF : 0x3316B98C));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 8);
        r.setLayoutParams(lp);
        r.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                action.run();
            }
        });
        return r;
    }

    // ---------- 文件选择与提取 ----------

    private void pickFile() {
        pick(REQ_PICK);
    }

    private void pick(int requestCode) {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"audio/*", "video/*"});
        try {
            startActivityForResult(i, requestCode);
        } catch (Throwable t) {
            Tr.toast(this, R.string.load_failed, Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_BATCH) {
            if (resultCode != RESULT_OK || data == null) return;
            batchExport(data);
            return;
        }
        if ((requestCode != REQ_PICK && requestCode != REQ_PICK_MERGE)
                || resultCode != RESULT_OK || data == null) return;
        final boolean merge = requestCode == REQ_PICK_MERGE;
        final Uri uri = data.getData();
        if (uri == null) return;
        try {
            getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Throwable ignored) {
            /* 有的来源不提供持久化授权，不影响本次使用 */
        }
        final String picked = displayName(uri);
        if (!merge) {
            sourceName = picked;
            sourceUri = uri;
            loaded = null;
            editor = null;
            extractState = "";
            lastMergedName = "";
            mergedCount = 0;
        }
        decoding = true;
        refresh();
        Tr.toast(this, R.string.loading_audio, Toast.LENGTH_SHORT).show();

        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final AudioLoader.Loaded result = AudioLoader.load(MainActivity.this, uri);
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            decoded = result;
                            if (merge) {
                                decoding = false;
                                mergeDecodedTrack(result.pcm, result.sampleRate, result.channels, picked);
                                return;
                            }
                            loaded = result;
                            decoding = false;
                            refresh();
                        }
                    });
                } catch (final Throwable t) {
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            decoding = false;
                            String why = t.getMessage();
                            Tr.toast(MainActivity.this,
                                    why != null && why.length() > 0 ? why
                                            : getString(merge ? R.string.status_merge_failed
                                            : R.string.load_failed),
                                    Toast.LENGTH_LONG).show();
                            if (!merge) loaded = null;
                            refresh();
                        }
                    });
                }
            }
        }).start();
    }

    /** 把解码好的音频送进工作区（merge=true 时与当前工作区合并，在同一页面上两者合一）。 */
    private void extractToWork(boolean merge) {
        if (loaded == null) {
            status = getString(R.string.status_need_audio);
            updateLive();
            Tr.toast(this, R.string.export_no_audio, Toast.LENGTH_LONG).show();
            return;
        }
        if (merge && editor != null) {
            mergeDecodedTrack(loaded.pcm, loaded.sampleRate, loaded.channels, sourceName);
            return;
        }
        editor = new Editor(loaded.pcm, loaded.sampleRate, loaded.channels);
        lastMergedName = "";
        mergedCount = 1;
        extractState = getString(R.string.extract_state_value, sourceName, fmtMs(editor.durationMs()));
        status = extractState;
        activeTab = TAB_EDIT;
        refresh();
    }

    /**
     * 合并一段解码后的音频（第二轨）：与当前素材叠在同一条波形上，采样率与声道自动对齐。
     * 自检走的也是这一条路径。
     */
    void mergeDecodedTrack(short[] pcm, int rate, int channels, String name) {
        if (editor == null) {
            editor = new Editor(pcm, rate, channels);
        } else {
            editor.mergeWith(pcm, rate, channels);
        }
        lastMergedName = name == null ? "" : name;
        mergedCount++;
        status = getString(R.string.status_merged, lastMergedName, fmtMs(editor.durationMs()));
        activeTab = TAB_EDIT;
        refresh();
    }

    /** 选一段音频或视频，取出音轨后合并到当前工作区。 */
    private void pickForMerge() {
        if (editor == null) {
            status = getString(R.string.status_need_audio);
            updateLive();
            return;
        }
        pick(REQ_PICK_MERGE);
    }

    /**
     * 把一份工作区数据直接挂上（自检用；真机路径仍然是「选择文件 → 解码 → 提取到工作区」）。
     * 挂上后立刻重建页面，等同于点过「提取音频到工作区」。
     */
    void attachEditor(Editor e) {
        this.editor = e;
        if (mergedCount == 0) mergedCount = 1;
        this.extractState = getString(R.string.extract_state_value, sourceName, fmtMs(e.durationMs()));
        this.status = extractState;
        setContentView(build());
    }

    private String displayName(Uri uri) {
        String name = null;
        android.database.Cursor c = null;
        try {
            c = getContentResolver().query(uri,
                    new String[]{android.provider.OpenableColumns.DISPLAY_NAME}, null, null, null);
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) name = c.getString(idx);
            }
        } catch (Throwable ignored) {
            /* 取不到名字时退回路径末段 */
        } finally {
            if (c != null) {
                try {
                    c.close();
                } catch (Throwable ignored) {
                }
            }
        }
        if (name == null || name.trim().length() == 0) {
            String seg = uri.getLastPathSegment();
            name = seg == null ? "audio" : seg;
        }
        return name;
    }

    private void copy(String text) {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("vae", text));
            Tr.toast(this, R.string.copied, Toast.LENGTH_SHORT).show();
        } catch (Throwable ignored) {
        }
    }

    private TextView labelText(int res) {
        TextView t = Ui.tv(this, getString(res), 12.5f, p.textSub);
        t.setPadding(0, 0, 0, Ui.dp(this, 6));
        return t;
    }

    // ---------- 数值格式化 ----------

    /** 毫秒 → m:ss.cc（与工作台一致的时间写法）。 */
    private static String fmtMs(int ms) {
        int v = Math.max(0, ms);
        int minutes = v / 60000;
        int seconds = (v % 60000) / 1000;
        int cents = (v % 1000) / 10;
        return String.format(Locale.US, "%d:%02d.%02d", minutes, seconds, cents);
    }

    /** 毫秒 → 秒（保留两位，去掉多余的 0）。 */
    private static String fmtSec(int ms) {
        return num(ms / 1000f);
    }

    /** 数值 → 最多两位小数的紧凑写法。 */
    private static String num(float v) {
        String s = String.format(Locale.US, "%.2f", v);
        while (s.contains(".") && (s.endsWith("0"))) s = s.substring(0, s.length() - 1);
        if (s.endsWith(".")) s = s.substring(0, s.length() - 1);
        return s;
    }

    /** 输入框里的文本用可变对象保存，整页重建后不丢。 */
    private static final class Holder {
        String value;

        Holder(String v) {
            this.value = v;
        }
    }
}