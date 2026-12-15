package com.clearblue.novelreader;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.speech.tts.Voice;
import android.text.Layout;
import android.text.Spannable;
import android.text.SpannableString;
import android.text.SpannableStringBuilder;
import android.text.style.BackgroundColorSpan;
import android.view.ActionMode;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** 阅读器：连续滚动 / 左右逐页 / 自动翻页 / 自动滚屏，目录、书签、查找、朗读与排版设置。 */
public final class ReaderActivity extends Activity {
    private static final String[] STYLE_NAMES = {"标准", "温和", "清亮", "低沉", "播报", "慢读"};
    private static final float[] STYLE_RATES = {1.0f, 0.9f, 1.0f, 0.92f, 1.15f, 0.72f};
    private static final float[] STYLE_PITCHES = {1.0f, 0.9f, 1.22f, 0.72f, 1.0f, 0.95f};

    private static final String MODE_SCROLL = "scroll";
    private static final String MODE_PAGE = "page";
    private static final String MODE_AUTO_PAGE = "autopage";
    private static final String MODE_AUTO_SCROLL = "autoscroll";

    private Book book;
    private int chapter;
    private String currentText = "";
    private String rawText = "";
    private Palette p;
    private LinearLayout root, topBar, bottomBar;
    private FrameLayout host;
    private TextView titleView, chapterLabel, progressLabel, body;
    private ScrollView scroll;
    private PageTextView pager;
    private float fontSize = 18f, lineSpacing = 1.7f;
    private boolean bars = true, restored = false, autoRunning = false, memoryMode = true;
    private int pendingScrollOffset = -1, pendingScrollPct = -1;
    private int autoSec = 15;
    private long readStart = 0;
    private long lastSave = 0;

    private TextToSpeech tts;
    private boolean ttsReady = false, ttsLangOk = false, pendingSpeak = false;
    private boolean autoRead = false, autoReading = false;
    private int ttsTries = 0, ttsGeneration = 0;
    private String ttsEnginePkg = "";
    private String ttsEngineName = "系统默认";
    private String ttsVoiceName = "";
    private float speechRate = 1.0f, speechPitch = 1.0f;
    private String lastSpeakId = "";
    private String ttsStyle = "";
    private int readingStart = -1, readingEnd = -1;
    private int speechStartOffset = -1;
    private int pausedOffset = -1;
    private SpannableStringBuilder bodyText;
    private BackgroundColorSpan readingSpan;
    private final Map<String, int[]> speechRanges = new HashMap<>();
    private final Handler ui = new Handler(Looper.getMainLooper());

    @Override protected void attachBaseContext(Context base) { super.attachBaseContext(LocaleHelper.wrap(base)); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        
        SpringStyle.install(this);
if (LocaleHelper.applyIntent(this, getIntent())) {
            recreate();
            return;
        }
        p = new Palette(isDarkTheme());
        String id = getIntent().getStringExtra("book");
        book = Store.find(this, id);
        if (book == null || book.count() == 0) {
            toast(t("书不存在或没有章节", "書不存在或沒有章節", "Book not found or has no chapters"));
            finish();
            return;
        }
        int wanted = getIntent().getIntExtra("chapter", book.progressChapter);
        chapter = Math.max(0, Math.min(book.count() - 1, wanted));
        int sentPercent = getIntent().getIntExtra("percent", -1);
        int startPercent = sentPercent >= 0 ? sentPercent
                : (chapter == book.progressChapter ? book.progressPercent : 0);
        int sentOffset = getIntent().getIntExtra("offset", -1);
        int startOffset = sentOffset >= 0 ? sentOffset
                : (chapter == book.progressChapter ? book.progressOffset : -1);
        SharedPreferences rp = getSharedPreferences("novel_reader", MODE_PRIVATE);
        fontSize = rp.getFloat("font", 18f);
        lineSpacing = rp.getFloat("line", 1.7f);
        autoSec = rp.getInt("auto_sec", 15);
        ttsEnginePkg = rp.getString("tts_engine", "");
        ttsVoiceName = rp.getString("tts_voice", "");
        speechRate = rp.getFloat("tts_rate", 1.0f);
        speechPitch = rp.getFloat("tts_pitch", 1.0f);
        autoRead = rp.getBoolean("auto_read", false);
        memoryMode = rp.getBoolean("memory_mode", true);
        ttsStyle = rp.getString("tts_style", "");
        readStart = System.currentTimeMillis();
        build();
        loadChapter(chapter, startPercent, startOffset);
        initTts();
    }

    private void build() {
        root = Ui.col(this);
        root.setBackgroundColor(paper());
        topBar = Ui.row(this);
        topBar.setBackgroundColor(p.surface);
        Ui.pad(topBar, this, 12, 10, 12, 8);
        TextView back = Ui.chip(this, p, "‹", false);
        back.setOnClickListener(v -> finish());
        topBar.addView(back);
        LinearLayout mid = Ui.col(this);
        titleView = Ui.medium(this, book.title, 16, p.text);
        titleView.setMaxLines(1);
        titleView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        chapterLabel = Ui.text(this, "", 11.5f, p.textSub, false);
        mid.addView(titleView);
        mid.addView(chapterLabel);
        topBar.addView(mid, Ui.lp(0, -2, 1));
        TextView menu = Ui.chip(this, p, t("目录/更多", "目錄/更多", "Contents / More"), false);
        menu.setOnClickListener(v -> menu());
        topBar.addView(menu);
        root.addView(topBar, Ui.lp(-1, Ui.dp(this, 60), 0));

        host = new FrameLayout(this);
        host.setBackgroundColor(paper());
        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(paper());
        body = new TextView(this);
        body.setTextSize(fontSize);
        body.setTextColor(ink());
        body.setLineSpacing(0, lineSpacing);
        body.setPadding(Ui.dp(this, 22), Ui.dp(this, 16), Ui.dp(this, 22), Ui.dp(this, 24));
        body.setTextIsSelectable(true);
        body.setCustomSelectionActionModeCallback(readFromSelection(body, false));
        body.setOnClickListener(v -> toggleBars());
        body.setBackgroundColor(Color.TRANSPARENT);
        body.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> applyPendingScroll());
        scroll.addView(body, new ScrollView.LayoutParams(-1, -2));
        scroll.setOnScrollChangeListener((v, sx, sy, ox, oy) -> onScroll());
        host.addView(scroll, new FrameLayout.LayoutParams(-1, -1));

        pager = new PageTextView(this);
        pager.setColors(paper(), ink());
        pager.setType(fontSize, lineSpacing);
        pager.setVisibility(View.GONE);
        pager.setTextIsSelectable(true);
        pager.setCustomSelectionActionModeCallback(readFromSelection(pager, true));
        pager.setListener(new PageTextView.Listener() {
            @Override public void onPageChanged(int page, int total) { onPageTurned(); }
            @Override public void onChapterEdge(int dir) { jump(dir); }
            @Override public void onTapCenter() { toggleBars(); }
        });
        host.addView(pager, new FrameLayout.LayoutParams(-1, -1));
        root.addView(host, Ui.lp(-1, 0, 1));

        bottomBar = Ui.col(this);
        bottomBar.setBackgroundColor(p.surface);
        Ui.pad(bottomBar, this, 10, 4, 10, 6);
        progressLabel = Ui.text(this, "", 11.5f, p.textSub, false);
        progressLabel.setGravity(Gravity.CENTER);
        bottomBar.addView(progressLabel, new LinearLayout.LayoutParams(-1, -2) {{ bottomMargin = Ui.dp(ReaderActivity.this, 4); }});
        LinearLayout actions = Ui.row(this);
        actions.setGravity(Gravity.CENTER);
        TextView prev = Ui.chip(this, p, t("‹ 上一章", "‹ 上一章", "‹ Prev"), false);
        prev.setOnClickListener(v -> jump(-1));
        TextView toc = Ui.chip(this, p, t("目录", "目錄", "Contents"), false);
        toc.setOnClickListener(v -> directory());
        TextView readQuick = Ui.chip(this, p, t("朗读", "朗讀", "Read"), false);
        readQuick.setOnClickListener(v -> {
            if (autoReading) stopSpeak();
            else speakChapter(autoRead);
        });
        TextView settingsQuick = Ui.chip(this, p, t("设置", "設定", "Settings"), false);
        settingsQuick.setOnClickListener(v -> settings());
        TextView next = Ui.chip(this, p, t("下一章 ›", "下一章 ›", "Next ›"), false);
        next.setOnClickListener(v -> jump(1));
        for (TextView b : new TextView[]{prev, toc, readQuick, settingsQuick, next}) {
            LinearLayout.LayoutParams q = Ui.wrap();
            q.leftMargin = Ui.dp(this, 3);
            q.rightMargin = Ui.dp(this, 3);
            actions.addView(b, q);
        }
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        hs.addView(actions);
        bottomBar.addView(hs, Ui.lp(-1, Ui.dp(this, 40), 0));
        root.addView(bottomBar, Ui.lp(-1, Ui.dp(this, 78), 0));
        setContentView(root);
        applyBars();
        applyMode(false);
    }

    private void loadChapter(int idx, int percent) { loadChapter(idx, percent, -1); }

    private void loadChapter(int idx, int percent, int atOffset) {
        stopAuto();
        readingStart = -1;
        readingEnd = -1;
        chapter = Math.max(0, Math.min(book.count() - 1, idx));
        rawText = book.readChapter(this, chapter);
        if (rawText == null || rawText.trim().length() == 0) {
            rawText = t("（本章没有可读取的正文）", "（本章沒有可讀取的正文）", "(This chapter has no readable text)");
        }
        currentText = rawText;
        pausedOffset = -1;
        bodyText = new SpannableStringBuilder(currentText);
        readingSpan = null;
        setBodyText(bodyText);
        pager.setBookText(currentText);
        chapterLabel.setText(t("第 ", "第 ", "Ch. ") + (chapter + 1) + " / " + book.count()
                + t(" 章 · ", " 章 · ", " · ") + book.chapterTitle(chapter));
        if (!"zh".equals(book.lang)) {
            chapterLabel.setText(chapterLabel.getText() + t(" · 原文 ", " · 原文 ", " · original ") + Book.langName(book.lang));
        }
        book.progressChapter = chapter;
        book.progressPercent = Math.max(0, Math.min(100, percent));
        book.progressOffset = Math.max(0, atOffset);
        updateProgress(book.progressPercent);
        applyMode(false);
        restored = false;
        final int pct = book.progressPercent;
        final int off = atOffset;
        host.post(() -> restoreTo(pct, off));
        if (autoRead) ui.postDelayed(this::speak, 1100);
    }

    private void restoreTo(int percent) { restoreTo(percent, -1); }

    private void restoreTo(int percent, int offset) {
        int pct = Math.max(0, Math.min(100, percent));
        if (isPageMode()) {
            if (offset >= 0) pager.gotoOffset(offset);
            else pager.gotoPercent(pct);
            pager.invalidate();
            updateProgress(memoryMode && offset >= 0 ? pager.getPercent() : pct);
            restored = true;
        } else {
            pendingScrollOffset = offset >= 0 ? offset : -1;
            pendingScrollPct = offset >= 0 ? -1 : pct;
            restored = false;
            scroll.post(this::applyPendingScroll);
        }
    }

    private int currentOffset() {
        if (isPageMode()) return pager.getOffset();
        if (body.getLayout() == null) return 0;
        int line = body.getLayout().getLineForVertical(Math.max(0, scroll.getScrollY()));
        return Math.max(0, body.getLayout().getLineStart(line));
    }

    private void applyPendingScroll() {
        if (body == null || scroll == null || body.getLayout() == null || scroll.getHeight() <= 0) return;
        if (pendingScrollOffset >= 0) {
            int off = pendingScrollOffset;
            pendingScrollOffset = -1;
            pendingScrollPct = -1;
            scrollToOffset(off);
        } else if (pendingScrollPct >= 0) {
            int pct = pendingScrollPct;
            pendingScrollPct = -1;
            int max = Math.max(1, body.getHeight() - scroll.getHeight());
            scroll.scrollTo(0, (int) (max * pct / 100f));
        } else {
            return;
        }
        updateProgress(pendingScrollOffset >= 0 ? scrollPercent() : currentPercent());
        restored = true;
    }

    private void scrollToOffset(int offset) {
        if (body.getLayout() == null) return;
        int line = body.getLayout().getLineForOffset(Math.max(0, Math.min(currentText.length(), offset)));
        int y = body.getLayout().getLineTop(line);
        scroll.scrollTo(0, Math.max(0, y));
    }

    private void onScroll() {
        if (!restored || isPageMode()) return;
        pausedOffset = -1;
        int pct = scrollPercent();
        updateProgress(pct);
        if (System.currentTimeMillis() - lastSave > 1500) {
            lastSave = System.currentTimeMillis();
            Store.touch(this, book, chapter, pct, memoryMode ? currentOffset() : -1);
        }
    }

    private void onPageTurned() {
        if (!restored) return;
        pausedOffset = -1;
        int pct = pager.getPercent();
        updateProgress(pct);
        if (System.currentTimeMillis() - lastSave > 1500) {
            lastSave = System.currentTimeMillis();
            Store.touch(this, book, chapter, pct, memoryMode ? currentOffset() : -1);
        }
    }

    private void updateProgress(int pct) {
        if (progressLabel == null) return;
        progressLabel.setText(t("第 ", "第 ", "Ch. ") + (chapter + 1) + t(" 章 · ", " 章 · ", " · ") + pct + "%");
    }

    private int scrollPercent() {
        int max = Math.max(1, body.getHeight() - scroll.getHeight());
        return Math.max(0, Math.min(100, (int) (scroll.getScrollY() * 100f / max)));
    }

    private int currentPercent() {
        return isPageMode() ? pager.getPercent() : scrollPercent();
    }

    private void jump(int dir) {
        if (dir == 0) return;
        boolean wasAuto = autoRunning;
        saveNow();
        int n = chapter + dir;
        if (n < 0) {
            toast(t("已经是第一章", "已經是第一章", "Already the first chapter"));
            return;
        }
        if (n >= book.count()) {
            toast(t("已经是最后一章", "已經是最後一章", "Already the last chapter"));
            return;
        }
        loadChapter(n, 0);
        if (wasAuto && isAutoMode()) startAuto(false);
    }

    private void saveNow() {
        if (!restored) return;
        int pct = pausedOffset >= 0 && currentText != null && currentText.length() > 0
                ? Math.round(pausedOffset * 100f / currentText.length()) : currentPercent();
        long mins = Math.max(0, (System.currentTimeMillis() - readStart) / 60000);
        book.readSeconds += mins;
        readStart = System.currentTimeMillis();
        Store.touch(this, book, chapter, pct, memoryMode ? (pausedOffset >= 0 ? pausedOffset : currentOffset()) : -1);
    }

    private void toggleBars() {
        bars = !bars;
        applyBars();
    }

    private void applyBars() {
        topBar.setVisibility(bars ? View.VISIBLE : View.GONE);
        bottomBar.setVisibility(bars ? View.VISIBLE : View.GONE);
    }

    private void menu() {
        Dialog d = bottomSheet();
        LinearLayout page = Ui.col(this);
        page.setBackground(Ui.bg(this, paper(), 22));
        Ui.pad(page, this, 16, 8, 16, 16);
        View grab = new View(this);
        grab.setBackground(Ui.bg(this, p.divider, 99));
        page.addView(grab, new LinearLayout.LayoutParams(Ui.dp(this, 42), Ui.dp(this, 4)) {{
            gravity = Gravity.CENTER_HORIZONTAL;
            topMargin = Ui.dp(ReaderActivity.this, 4);
        }});
        TextView title = Ui.medium(this, book.title, 15, ink());
        title.setGravity(Gravity.CENTER);
        page.addView(title, new LinearLayout.LayoutParams(-1, -2) {{
            topMargin = Ui.dp(ReaderActivity.this, 12);
            bottomMargin = Ui.dp(ReaderActivity.this, 6);
        }});
        String[][] items = {
                {t("目录", "目錄", "Contents"), "0"},
                {t("书签", "書籤", "Bookmarks"), "1"},
                {t("章内查找", "章內查找", "Find in chapter"), "2"},
                {t("朗读本章", "朗讀本章", "Read this chapter"), "3"},
                {autoRead ? t("停止自动朗读", "停止自動朗讀", "Stop auto reading") : t("自动朗读", "自動朗讀", "Auto reading"), "9"},
                {t("停止朗读", "停止朗讀", "Stop reading"), "4"},
                {autoRunning ? t("停止自动翻页", "停止自動翻頁", "Stop auto turn") : t("开始自动翻页", "開始自動翻頁", "Start auto turn"), "5"},
                {t("翻页方式", "翻頁方式", "Page layout"), "6"},
                {t("阅读设置", "閱讀設定", "Reading settings"), "7"},
                {bars ? t("隐藏工具栏", "隱藏工具列", "Hide toolbars") : t("显示工具栏", "顯示工具列", "Show toolbars"), "8"}
        };
        for (String[] it : items) {
            TextView row = Ui.text(this, it[0], 15, ink(), false);
            row.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
            row.setBackground(Ui.bg(this, p.surfaceAlt, 12));
            row.setOnClickListener(v -> {
                d.dismiss();
                int w = Integer.parseInt(it[1]);
                if (w == 0) directory();
                else if (w == 1) bookmarks();
                else if (w == 2) search();
                else if (w == 3) speakChapter(false);
                else if (w == 9) toggleAutoRead();
                else if (w == 4) stopSpeak();
                else if (w == 5) toggleAuto();
                else if (w == 6) layoutDialog();
                else if (w == 7) settings();
                else toggleBars();
            });
            page.addView(row, new LinearLayout.LayoutParams(-1, -2) {{ topMargin = Ui.dp(ReaderActivity.this, 5); }});
        }
        TextView cancel = Ui.chip(this, p, t("取消", "取消", "Cancel"), false);
        cancel.setGravity(Gravity.CENTER);
        cancel.setOnClickListener(v -> d.dismiss());
        page.addView(cancel, new LinearLayout.LayoutParams(-1, Ui.dp(this, 44)) {{ topMargin = Ui.dp(ReaderActivity.this, 10); }});
        d.setContentView(page);
        d.show();
        SpringStyle.animateDialog(d);
        Window w = d.getWindow();
        if (w != null) {
            w.setGravity(Gravity.BOTTOM);
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setDimAmount(0.42f);
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        }
    }

    private Dialog bottomSheet() {
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawableResource(android.R.color.transparent);
            w.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        }
        return d;
    }

    private void layoutDialog() {
        Dialog d = full();
        LinearLayout page = Ui.col(this);
        page.setBackgroundColor(paper());
        Ui.pad(page, this, 18, 16, 18, 18);
        page.addView(Ui.medium(this, t("翻页方式", "翻頁方式", "Page layout"), 18, ink()));
        page.addView(Ui.spacer(this, 6));
        page.addView(Ui.text(this, t("可选上下连续滚动、左右逐页、自动翻页或自动滚屏。选择自动时会立即开始。",
                "可選上下連續捲動、左右逐頁、自動翻頁或自動捲屏。選擇自動時會立即開始。",
                "Choose continuous vertical scrolling, page-by-page, auto page turn or auto scroll. Auto starts immediately."), 12, p.textSub, false));
        page.addView(Ui.spacer(this, 12));
        String[][] modes = {
                {t("连续滚动", "連續捲動", "Continuous scroll"), MODE_SCROLL},
                {t("左右逐页", "左右逐頁", "Page by page"), MODE_PAGE},
                {t("自动翻页", "自動翻頁", "Auto page turn"), MODE_AUTO_PAGE},
                {t("自动滚屏", "自動捲屏", "Auto scroll"), MODE_AUTO_SCROLL}
        };
        String cur = mode();
        for (String[] m : modes) {
            TextView b = Ui.button(this, p, m[0], m[1].equals(cur) ? p.primary : p.surfaceAlt,
                    m[1].equals(cur) ? Color.WHITE : ink(), 12);
            b.setGravity(Gravity.CENTER);
            b.setOnClickListener(v -> {
                d.dismiss();
                chooseMode(m[1]);
            });
            page.addView(b, new LinearLayout.LayoutParams(-1, Ui.dp(this, 46)) {{ topMargin = Ui.dp(ReaderActivity.this, 8); }});
        }
        TextView cancel = Ui.chip(this, p, t("取消", "取消", "Cancel"), false);
        cancel.setGravity(Gravity.CENTER);
        cancel.setOnClickListener(v -> d.dismiss());
        page.addView(cancel, new LinearLayout.LayoutParams(-1, Ui.dp(this, 42)) {{ topMargin = Ui.dp(ReaderActivity.this, 12); }});
        d.setContentView(page);
        d.show();
        SpringStyle.animateDialog(d);
    }

    private void chooseMode(String m) {
        int pct = currentPercent();
        final int off = memoryMode ? currentOffset() : -1;
        stopAuto();
        saveNow();
        getSharedPreferences("novel_reader", MODE_PRIVATE).edit().putString("mode", m).apply();
        applyMode(false);
        host.post(() -> {
            restoreTo(pct, off);
            if (isAutoMode()) startAuto();
        });
    }

    private String mode() {
        return getSharedPreferences("novel_reader", MODE_PRIVATE).getString("mode", MODE_SCROLL);
    }

    private boolean isPageMode() {
        String m = mode();
        return MODE_PAGE.equals(m) || MODE_AUTO_PAGE.equals(m);
    }

    private boolean isAutoMode() {
        String m = mode();
        return MODE_AUTO_PAGE.equals(m) || MODE_AUTO_SCROLL.equals(m);
    }

    private void applyMode(boolean restore) {
        boolean pages = isPageMode();
        scroll.setVisibility(pages ? View.GONE : View.VISIBLE);
        pager.setVisibility(pages ? View.VISIBLE : View.GONE);
        if (pages) pager.setBookText(currentText);
        else {
            if (bodyText == null) bodyText = new SpannableStringBuilder(currentText);
            if (body.getText() != bodyText) setBodyText(bodyText);
        }
        if (restore) restoreTo(book.progressPercent, memoryMode ? book.progressOffset : -1);
    }

    /**
     * TextView 会把传入的 Spanned 再复制一份，之后往原 builder 上加高亮不会反映到界面。
     * 这里把 bodyText 直接指向 TextView 当前真正显示的 Editable，高亮才会立刻出现。
     */
    private void setBodyText(CharSequence text) {
        body.setText(text, TextView.BufferType.EDITABLE);
        CharSequence shown = body.getText();
        bodyText = shown instanceof SpannableStringBuilder
                ? (SpannableStringBuilder) shown
                : new SpannableStringBuilder(shown == null ? "" : shown);
    }

    private void toggleAuto() {
        if (autoRunning) {
            stopAuto();
            toast(t("已停止自动翻页", "已停止自動翻頁", "Auto turn stopped"));
            return;
        }
        if (!isAutoMode()) {
            chooseMode(MODE_AUTO_PAGE);
            return;
        }
        startAuto();
    }

    private void startAuto() { startAuto(true); }

    private void startAuto(boolean announce) {
        if (!isAutoMode()) return;
        autoRunning = true;
        ui.removeCallbacks(autoTick);
        if (announce) toast(t("已开始自动翻页；再点一次可停止", "已開始自動翻頁；再點一次可停止", "Auto turn started; tap again to stop"));
        ui.postDelayed(autoTick, MODE_AUTO_PAGE.equals(mode()) ? autoSec * 1000L : 50L);
    }

    private void stopAuto() {
        autoRunning = false;
        ui.removeCallbacks(autoTick);
    }

    private final Runnable autoTick = new Runnable() {
        @Override public void run() {
            if (!autoRunning) return;
            if (MODE_AUTO_PAGE.equals(mode())) {
                pager.nextPage();
                if (chapter + 1 >= book.count() && pager.getPage() + 1 >= pager.getPageCount()) {
                    stopAuto();
                    toast(t("已经是最后一章", "已經是最後一章", "Already the last chapter"));
                    return;
                }
                ui.postDelayed(this, Math.max(5, autoSec) * 1000L);
            } else if (MODE_AUTO_SCROLL.equals(mode())) {
                int max = Math.max(1, body.getHeight() - scroll.getHeight());
                if (scroll.getScrollY() >= max - 2) {
                    if (chapter + 1 >= book.count()) {
                        stopAuto();
                        toast(t("已经是最后一章", "已經是最後一章", "Already the last chapter"));
                        return;
                    }
                    jump(1);
                } else {
                    int step = autoSec <= 8 ? Ui.dp(ReaderActivity.this, 3) : autoSec >= 30 ? Ui.dp(ReaderActivity.this, 1) : Ui.dp(ReaderActivity.this, 2);
                    scroll.scrollBy(0, step);
                }
                ui.postDelayed(this, 50L);
            } else {
                stopAuto();
            }
        }
    };

    private void directory() {
        Dialog d = full();
        LinearLayout page = Ui.col(this);
        page.setBackgroundColor(paper());
        Ui.pad(page, this, 14, 12, 14, 16);
        LinearLayout top = Ui.row(this);
        TextView back = Ui.chip(this, p, "‹ " + t("目录", "目錄", "Contents"), false);
        back.setOnClickListener(v -> d.dismiss());
        top.addView(back);
        top.addView(Ui.medium(this, t("共 ", "共 ", "") + book.count() + t(" 章", " 章", " chapters"), 16, ink()), Ui.lp(0, -2, 1));
        page.addView(top);
        ScrollView sv = new ScrollView(this);
        LinearLayout list = Ui.col(this);
        for (int i = 0; i < book.count(); i++) {
            TextView t = Ui.text(this, (i + 1) + ". " + book.chapterTitle(i), 13,
                    i == chapter ? p.primaryDeep : ink(), i == chapter);
            t.setPadding(Ui.dp(this, 8), Ui.dp(this, 9), Ui.dp(this, 8), Ui.dp(this, 9));
            t.setBackground(Ui.bg(this, i == chapter ? p.surfaceAlt : Color.TRANSPARENT, 10));
            final int idx = i;
            t.setOnClickListener(v -> { d.dismiss(); loadChapter(idx, 0); });
            list.addView(t);
        }
        sv.addView(list);
        page.addView(sv, Ui.lp(-1, 0, 1));
        d.setContentView(page);
        d.show();
        SpringStyle.animateDialog(d);
    }

    private void bookmarks() {
        Dialog d = full();
        LinearLayout page = Ui.col(this);
        page.setBackgroundColor(paper());
        Ui.pad(page, this, 14, 12, 14, 16);
        LinearLayout top = Ui.row(this);
        TextView back = Ui.chip(this, p, "‹ " + t("书签", "書籤", "Bookmarks"), false);
        back.setOnClickListener(v -> d.dismiss());
        top.addView(back);
        top.addView(Ui.medium(this, t("书签", "書籤", "Bookmarks"), 16, ink()), Ui.lp(0, -2, 1));
        page.addView(top);
        page.addView(Ui.text(this, t("书签只保存在本机；点一条可跳回对应章节和百分比。",
                "書籤只保存在本機；點一條可跳回對應章節和百分比。",
                "Bookmarks stay on this device; tap one to jump back to its chapter and percentage."), 12, p.textSub, false));
        page.addView(Ui.spacer(this, 8));
        ScrollView sv = new ScrollView(this);
        LinearLayout list = Ui.col(this);
        JSONArray a = book.bookmarks;
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            int c = o.optInt("c");
            int pct = o.optInt("p");
            TextView t = Ui.text(this, t("第 ", "第 ", "Ch. ") + (c + 1) + t(" 章 · ", " 章 · ", " · ") + pct + "% · " + o.optString("n", ""), 13, ink(), false);
            t.setPadding(Ui.dp(this, 8), Ui.dp(this, 9), Ui.dp(this, 8), Ui.dp(this, 9));
            t.setBackground(Ui.bg(this, p.surfaceAlt, 10));
            t.setOnClickListener(v -> { d.dismiss(); loadChapter(c, pct); });
            final int keep = i;
            t.setOnLongClickListener(v -> {
                new AlertDialog.Builder(ReaderActivity.this)
                        .setMessage(t("删除这条书签？只删书签，不影响阅读进度。",
                                "刪除這條書籤？只刪書籤，不影響閱讀進度。",
                                "Delete this bookmark? Reading progress is untouched."))
                        .setPositiveButton(t("删除", "刪除", "Delete"), (dd, ww) -> {
                            try {
                                book.bookmarks.remove(keep);
                                Store.save(ReaderActivity.this, book);
                                d.dismiss();
                                bookmarks();
                            } catch (Throwable ex) {
                                toast(t("删除失败", "刪除失敗", "Could not delete"));
                            }
                        })
                        .setNegativeButton(t("取消", "取消", "Cancel"), null)
                        .show();
                return true;
            });
            list.addView(t);
            list.addView(Ui.spacer(this, 6));
        }
        if (a.length() == 0) {
            list.addView(Ui.text(this, t("还没有书签。可在下面添加当前位置。", "還沒有書籤。可在下面加入目前位置。", "No bookmarks yet. Add the current position below."), 12.5f, p.textSub, false));
        }
        sv.addView(list);
        page.addView(sv, Ui.lp(-1, 0, 1));
        TextView add = Ui.button(this, p, t("＋ 添加当前位置", "＋ 加入目前位置", "＋ Add current position"), p.primary, Color.WHITE, 14);
        add.setOnClickListener(v -> {
            try {
                JSONObject o = new JSONObject();
                int pct = currentPercent();
                o.put("c", chapter);
                o.put("p", pct);
                o.put("n", book.chapterTitle(chapter));
                book.bookmarks.put(o);
                Store.save(this, book);
                d.dismiss();
                bookmarks();
            } catch (Throwable t) {
                toast(t("添加失败", "加入失敗", "Could not add bookmark"));
            }
        });
        page.addView(add, Ui.lp(-1, Ui.dp(this, 44), 0));
        if (a.length() > 0) {
            TextView clear = Ui.chip(this, p, t("清空全部书签", "清空全部書籤", "Clear all bookmarks"), false);
            clear.setOnClickListener(v -> new AlertDialog.Builder(this)
                    .setMessage(t("清空全部 " + a.length() + " 条书签？阅读进度和章节不会动。",
                            "清空全部 " + a.length() + " 條書籤？閱讀進度和章節不會動。",
                            "Clear all " + a.length() + " bookmarks? Progress and chapters stay."))
                    .setPositiveButton(t("清空", "清空", "Clear"), (dd, ww) -> {
                        book.bookmarks = new JSONArray();
                        Store.save(this, book);
                        d.dismiss();
                        bookmarks();
                    })
                    .setNegativeButton(t("取消", "取消", "Cancel"), null)
                    .show());
            clear.setGravity(android.view.Gravity.CENTER);
            page.addView(clear, Ui.lp(-1, Ui.dp(this, 34), 0));
        }
        d.setContentView(page);
        d.show();
        SpringStyle.animateDialog(d);
    }

    private void search() {
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout card = Ui.col(this);
        card.setBackground(Ui.bg(this, paper(), 18));
        Ui.pad(card, this, 20, 18, 20, 16);
        card.addView(Ui.medium(this, t("章内查找", "章內查找", "Find in chapter"), 17, ink()));
        card.addView(Ui.spacer(this, 6));
        card.addView(Ui.text(this, t("在当前这一章里查找文字，命中处会高亮。",
                "在目前這一章裡查找文字，命中處會高亮。",
                "Search the current chapter; matches are highlighted."), 12, p.textSub, false));
        card.addView(Ui.spacer(this, 12));
        EditText e = new EditText(this);
        e.setHint(t("输入本章要查找的文字", "輸入本章要查找的文字", "Text to find in this chapter"));
        e.setSingleLine(true);
        e.setTextSize(14);
        e.setTextColor(ink());
        e.setHintTextColor(p.textSub);
        e.setBackground(Ui.bg(this, p.surfaceAlt, 10));
        e.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        card.addView(e, Ui.lp(-1, Ui.dp(this, 48), 0));
        card.addView(Ui.spacer(this, 14));
        LinearLayout row = Ui.row(this);
        TextView cancel = Ui.chip(this, p, t("取消", "取消", "Cancel"), false);
        cancel.setGravity(Gravity.CENTER);
        cancel.setOnClickListener(v -> d.dismiss());
        TextView find = Ui.button(this, p, t("查找", "查找", "Find"), p.primary, Color.WHITE, 14);
        find.setGravity(Gravity.CENTER);
        find.setOnClickListener(v -> {
            String q = e.getText().toString().trim();
            if (q.length() == 0) return;
            String lower = currentText.toLowerCase(Locale.ROOT);
            String ql = q.toLowerCase(Locale.ROOT);
            List<Integer> idx = new ArrayList<>();
            int from = 0;
            while (true) {
                int at = lower.indexOf(ql, from);
                if (at < 0) break;
                idx.add(at);
                from = at + Math.max(1, ql.length());
                if (idx.size() > 200) break;
            }
            if (idx.isEmpty()) {
                toast(t("本章没有找到：", "本章沒有找到：", "Not found in this chapter: ") + q);
                return;
            }
            SpannableString ss = new SpannableString(currentText);
            for (int at : idx) {
                ss.setSpan(new BackgroundColorSpan(0x55FFD54F), at,
                        Math.min(currentText.length(), at + q.length()), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            if (isPageMode()) {
                pager.setBookText(ss);
                final int offset = idx.get(0);
                pager.post(() -> pager.gotoOffset(offset));
            } else {
                bodyText = new SpannableStringBuilder(ss);
                setBodyText(bodyText);
                scroll.post(() -> {
                    int line = body.getLayout() == null ? 0 : body.getLayout().getLineForOffset(idx.get(0));
                    scroll.scrollTo(0, Math.max(0, line * body.getLineHeight() - Ui.dp(this, 80)));
                });
            }
            d.dismiss();
            toast(t("找到 ", "找到 ", "Found ") + idx.size() + t(" 处，已高亮", " 處，已高亮", " matches, highlighted"));
        });
        row.addView(cancel, Ui.lp(0, Ui.dp(this, 44), 1));
        row.addView(Ui.hspacer(this, 10));
        row.addView(find, Ui.lp(0, Ui.dp(this, 44), 1));
        card.addView(row);
        d.setContentView(card);
        d.show();
        SpringStyle.animateDialog(d);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawableResource(android.R.color.transparent);
            w.setLayout((int) (getResources().getDisplayMetrics().widthPixels * 0.9f), ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.CENTER);
            w.setDimAmount(0.4f);
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        }
        e.requestFocus();
        if (w != null) w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
    }

    private void settings() {
        Dialog d = full();
        LinearLayout page = Ui.col(this);
        page.setBackgroundColor(paper());
        Ui.pad(page, this, 18, 14, 18, 20);
        LinearLayout top = Ui.row(this);
        TextView back = Ui.chip(this, p, "‹ " + t("阅读设置", "閱讀設定", "Reading settings"), false);
        back.setOnClickListener(v -> d.dismiss());
        top.addView(back);
        page.addView(top);
        page.addView(Ui.spacer(this, 10));
        TextView tip = Ui.text(this, t("长按正文选中一行，点「从这里开始朗读」；停止朗读会记住暂停的那一句。",
                "長按正文選取一行，點「從這裡開始朗讀」；停止朗讀會記住暫停的那一句。",
                "Long-press a line, then choose Read from here. Stopping remembers the paused sentence."),
                11.5f, p.textSub, false);
        tip.setLineSpacing(Ui.dp(this, 2), 1.2f);
        page.addView(tip);
        page.addView(Ui.spacer(this, 10));

        page.addView(Ui.medium(this, t("翻页方式", "翻頁方式", "Page layout"), 15, ink()));
        LinearLayout mrow = Ui.row(this);
        mrow.setGravity(Gravity.TOP);
        String[][] modes = {
                {t("连续滚动", "連續捲動", "Scroll"), MODE_SCROLL},
                {t("左右逐页", "左右逐頁", "Pages"), MODE_PAGE},
                {t("自动翻页", "自動翻頁", "Auto page"), MODE_AUTO_PAGE},
                {t("自动滚屏", "自動捲屏", "Auto scroll"), MODE_AUTO_SCROLL}
        };
        String cur = mode();
        for (int i = 0; i < modes.length; i++) {
            TextView b = Ui.chip(this, p, modes[i][0], modes[i][1].equals(cur));
            final String m = modes[i][1];
            b.setOnClickListener(v -> { d.dismiss(); chooseMode(m); });
            LinearLayout.LayoutParams q = Ui.wrap();
            q.rightMargin = Ui.dp(this, 5);
            q.bottomMargin = Ui.dp(this, 5);
            mrow.addView(b, q);
        }
        page.addView(mrow);
        page.addView(Ui.spacer(this, 12));

        page.addView(Ui.medium(this, t("字号", "字號", "Font size"), 15, ink()));
        LinearLayout f = Ui.row(this);
        TextView minus = Ui.chip(this, p, "A－", false);
        TextView plus = Ui.chip(this, p, "A＋", false);
        TextView val = Ui.text(this, (int) fontSize + " sp", 13, p.textSub, false);
        minus.setOnClickListener(v -> { fontSize = Math.max(13, fontSize - 1); val.setText((int) fontSize + " sp"); applyType(); });
        plus.setOnClickListener(v -> { fontSize = Math.min(32, fontSize + 1); val.setText((int) fontSize + " sp"); applyType(); });
        f.addView(minus); f.addView(Ui.hspacer(this, 8)); f.addView(val); f.addView(Ui.hspacer(this, 8)); f.addView(plus);
        page.addView(f);
        page.addView(Ui.spacer(this, 12));

        page.addView(Ui.medium(this, t("行距", "行距", "Line spacing"), 15, ink()));
        LinearLayout l = Ui.row(this);
        TextView lm = Ui.chip(this, p, t("紧", "緊", "Tight"), false);
        TextView lp = Ui.chip(this, p, t("松", "鬆", "Loose"), false);
        TextView lv = Ui.text(this, String.format(Locale.US, "%.1f", lineSpacing), 13, p.textSub, false);
        lm.setOnClickListener(v -> { lineSpacing = Math.max(1.2f, lineSpacing - 0.1f); lv.setText(String.format(Locale.US, "%.1f", lineSpacing)); applyType(); });
        lp.setOnClickListener(v -> { lineSpacing = Math.min(2.4f, lineSpacing + 0.1f); lv.setText(String.format(Locale.US, "%.1f", lineSpacing)); applyType(); });
        l.addView(lm); l.addView(Ui.hspacer(this, 8)); l.addView(lv); l.addView(Ui.hspacer(this, 8)); l.addView(lp);
        page.addView(l);
        page.addView(Ui.spacer(this, 12));

        page.addView(Ui.medium(this, t("自动速度", "自動速度", "Auto speed"), 15, ink()));
        LinearLayout sp = Ui.row(this);
        String[] speedLabels = {t("慢", "慢", "Slow"), t("标准", "標準", "Normal"), t("快", "快", "Fast")};
        int[] speedVals = {30, 15, 8};
        for (int i = 0; i < speedVals.length; i++) {
            TextView b = Ui.chip(this, p, speedLabels[i], autoSec == speedVals[i]);
            final int sec = speedVals[i];
            b.setOnClickListener(v -> {
                autoSec = sec;
                getSharedPreferences("novel_reader", MODE_PRIVATE).edit().putInt("auto_sec", sec).apply();
                if (autoRunning) { stopAuto(); startAuto(); }
                d.dismiss();
            });
            LinearLayout.LayoutParams q = Ui.wrap();
            q.rightMargin = Ui.dp(this, 6);
            sp.addView(b, q);
        }
        page.addView(sp);
        page.addView(Ui.spacer(this, 12));

        page.addView(Ui.medium(this, t("朗读与音色", "朗讀與音色", "Speech & voice"), 15, ink()));
        LinearLayout autoRow = Ui.row(this);
        TextView autoChip = Ui.chip(this, p, autoRead ? t("自动朗读：开", "自動朗讀：開", "Auto reading: on") : t("自动朗读：关", "自動朗讀：關", "Auto reading: off"), autoRead);
        autoChip.setOnClickListener(v -> {
            autoRead = !autoRead;
            getSharedPreferences("novel_reader", MODE_PRIVATE).edit().putBoolean("auto_read", autoRead).apply();
            if (autoRead) { d.dismiss(); speakChapter(true); }
            else { autoReading = false; d.dismiss(); stopSpeak(); }
        });
        autoRow.addView(autoChip);
        autoRow.addView(Ui.hspacer(this, 8));
        TextView voiceBtn = Ui.chip(this, p, t("选择音色", "選擇音色", "Choose voice"), false);
        voiceBtn.setOnClickListener(v -> { d.dismiss(); voiceDialog(); });
        autoRow.addView(voiceBtn);
        page.addView(autoRow);
        page.addView(Ui.spacer(this, 6));
        page.addView(Ui.text(this, t("当前音色：", "目前音色：", "Current voice: ") + currentVoiceLabel(), 11.5f, p.textSub, false));

        TextView rateLabel = Ui.text(this, t("语速 ", "語速 ", "Rate ") + String.format(Locale.US, "%.2fx", speechRate), 12.5f, ink(), true);
        page.addView(rateLabel);
        SeekBar rateBar = new SeekBar(this);
        rateBar.setMax(450);
        rateBar.setProgress(Math.round((speechRate - 0.5f) * 100f));
        rateBar.setProgressTintList(ColorStateList.valueOf(p.primary));
        rateBar.setThumbTintList(ColorStateList.valueOf(p.primary));
        rateBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                speechRate = 0.5f + progress / 100f;
                rateLabel.setText(t("语速 ", "語速 ", "Rate ") + String.format(Locale.US, "%.2fx", speechRate));
                if (tts != null) tts.setSpeechRate(speechRate);
                if (fromUser) {
                    ttsStyle = "";
                    getSharedPreferences("novel_reader", MODE_PRIVATE).edit()
                            .putFloat("tts_rate", speechRate).remove("tts_style").apply();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar bar) { }
            @Override public void onStopTrackingTouch(SeekBar bar) { }
        });
        page.addView(rateBar, Ui.lp(-1, Ui.dp(this, 34), 0));
        page.addView(Ui.text(this, t("范围 0.5 倍 ～ 5 倍", "範圍 0.5 倍 ～ 5 倍", "0.5x to 5x"), 10.5f, p.textSub, false));

        TextView pitchLabel = Ui.text(this, t("音高 ", "音高 ", "Pitch ") + String.format(Locale.US, "%.2fx", speechPitch), 12.5f, ink(), true);
        page.addView(pitchLabel);
        SeekBar pitchBar = new SeekBar(this);
        pitchBar.setMax(250);
        pitchBar.setProgress(Math.round((speechPitch - 0.5f) * 100f));
        pitchBar.setProgressTintList(ColorStateList.valueOf(p.primary));
        pitchBar.setThumbTintList(ColorStateList.valueOf(p.primary));
        pitchBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                speechPitch = 0.5f + progress / 100f;
                pitchLabel.setText(t("音高 ", "音高 ", "Pitch ") + String.format(Locale.US, "%.2fx", speechPitch));
                if (tts != null) tts.setPitch(speechPitch);
                if (fromUser) {
                    ttsStyle = "";
                    getSharedPreferences("novel_reader", MODE_PRIVATE).edit()
                            .putFloat("tts_pitch", speechPitch).remove("tts_style").apply();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar bar) { }
            @Override public void onStopTrackingTouch(SeekBar bar) { }
        });
        page.addView(pitchBar, Ui.lp(-1, Ui.dp(this, 34), 0));
        page.addView(Ui.text(this, t("范围 0.5 倍 ～ 3 倍", "範圍 0.5 倍 ～ 3 倍", "0.5x to 3x"), 10.5f, p.textSub, false));
        page.addView(Ui.spacer(this, 12));

        page.addView(Ui.medium(this, t("纸张 / 夜间", "紙張 / 夜間", "Paper / night"), 15, ink()));
        LinearLayout t = Ui.row(this);
        String[] labels = {t("纸白", "紙白", "Paper"), t("护眼", "護眼", "Eye care"), t("黑夜", "黑夜", "Night"), t("跟随系统", "跟隨系統", "Follow system")};
        String[] themes = {"paper", "green", "dark", "system"};
        String current = themeMode();
        if ("light".equals(current)) current = "paper";
        if ("auto".equals(current)) current = "system";
        for (int i = 0; i < labels.length; i++) {
            TextView b = Ui.chip(this, p, labels[i], themes[i].equals(current));
            final String m = themes[i];
            b.setOnClickListener(v -> {
                getSharedPreferences("novel_prefs", MODE_PRIVATE).edit().putString("theme", m).apply();
                d.dismiss();
                restartForTheme();
            });
            LinearLayout.LayoutParams q = Ui.wrap();
            q.rightMargin = Ui.dp(this, 6);
            q.bottomMargin = Ui.dp(this, 5);
            t.addView(b, q);
        }
        page.addView(t);
        page.addView(Ui.spacer(this, 8));

        TextView mem = Ui.chip(this, p, memoryMode ? t("记忆模式：开", "記憶模式：開", "Memory mode: on") : t("记忆模式：关", "記憶模式：關", "Memory mode: off"), memoryMode);
        mem.setOnClickListener(v -> {
            memoryMode = !memoryMode;
            getSharedPreferences("novel_reader", MODE_PRIVATE).edit().putBoolean("memory_mode", memoryMode).apply();
            d.dismiss();
            toast(memoryMode ? t("记忆模式已开启：下次从原句继续", "記憶模式已開啟：下次從原句繼續", "Memory on: resume at the same sentence")
                    : t("记忆模式已关闭：按百分比恢复", "記憶模式已關閉：按百分比恢復", "Memory off: resume by percentage"));
        });
        page.addView(mem);
        page.addView(Ui.spacer(this, 14));

        page.addView(Ui.medium(this, t("朗读引擎", "朗讀引擎", "Speech engine"), 15, ink()));
        LinearLayout engineBox = Ui.row(this);
        LinearLayout engineInfo = Ui.col(this);
        engineInfo.addView(Ui.text(this, ttsEngineName, 13, ink(), true));
        engineInfo.addView(Ui.text(this, ttsStateText(), 11.5f, p.textSub, false));
        engineBox.addView(engineInfo, Ui.lp(0, -2, 1));
        TextView choose = Ui.chip(this, p, t("选择引擎", "選擇引擎", "Choose"), false);
        choose.setOnClickListener(v -> engineDialog());
        engineBox.addView(choose);
        page.addView(engineBox);
        page.addView(Ui.spacer(this, 6));
        LinearLayout engineBtns = Ui.row(this);
        TextView install = Ui.chip(this, p, t("安装语音数据", "安裝語音資料", "Install voice"), false);
        install.setOnClickListener(v -> openInstallVoice());
        TextView sys = Ui.chip(this, p, t("系统TTS设置", "系統TTS設定", "System TTS"), false);
        sys.setOnClickListener(v -> openTtsSettings());
        engineBtns.addView(install);
        engineBtns.addView(Ui.hspacer(this, 8));
        engineBtns.addView(sys);
        page.addView(engineBtns);
        page.addView(Ui.spacer(this, 12));

        TextView save = Ui.button(this, p, t("保存设置", "儲存設定", "Save settings"), p.primary, Color.WHITE, 16);
        save.setOnClickListener(v -> {
            getSharedPreferences("novel_reader", MODE_PRIVATE).edit()
                    .putFloat("font", fontSize).putFloat("line", lineSpacing).apply();
            applyType();
            d.dismiss();
            toast(t("已保存", "已儲存", "Saved"));
        });
        page.addView(save, Ui.lp(-1, Ui.dp(this, 46), 0));
        ScrollView sc = new ScrollView(this);
        sc.setFillViewport(true);
        sc.addView(page);
        d.setContentView(sc);
        d.show();
        SpringStyle.animateDialog(d);
    }

    private void engineDialog() {
        Dialog d = full();
        LinearLayout page = Ui.col(this);
        page.setBackgroundColor(paper());
        Ui.pad(page, this, 16, 14, 16, 16);
        page.addView(Ui.medium(this, t("选择朗读引擎", "選擇朗讀引擎", "Choose speech engine"), 17, ink()));
        page.addView(Ui.spacer(this, 6));
        page.addView(Ui.text(this, t("墨卷调用手机里的系统 TTS 引擎，不内置离线语音模型。若列表为空，请先安装系统语音引擎。",
                "墨卷呼叫手機裡的系統 TTS 引擎，不內建離線語音模型。若清單為空，請先安裝系統語音引擎。",
                "Mojuan uses the phone's system TTS engine; it does not bundle an offline voice model. If the list is empty, install a system TTS engine first."), 11.5f, p.textSub, false));
        page.addView(Ui.spacer(this, 10));

        LinearLayout list = Ui.col(this);
        TextView auto = engineRow(t("系统默认", "系統預設", "System default"), "", ttsEnginePkg.length() == 0);
        auto.setOnClickListener(v -> selectEngine(""));
        list.addView(auto);
        if (tts != null) {
            for (TextToSpeech.EngineInfo info : tts.getEngines()) {
                TextView row = engineRow(info.label + "\n" + info.name, info.name, info.name.equals(ttsEnginePkg));
                row.setOnClickListener(v -> selectEngine(info.name));
                list.addView(row);
            }
        }
        page.addView(list);
        page.addView(Ui.spacer(this, 10));
        LinearLayout row = Ui.row(this);
        TextView install = Ui.chip(this, p, t("安装语音数据", "安裝語音資料", "Install voice"), false);
        install.setOnClickListener(v -> { d.dismiss(); openInstallVoice(); });
        TextView sys = Ui.chip(this, p, t("系统TTS设置", "系統TTS設定", "System TTS"), false);
        sys.setOnClickListener(v -> { d.dismiss(); openTtsSettings(); });
        row.addView(install); row.addView(Ui.hspacer(this, 8)); row.addView(sys);
        page.addView(row);
        TextView cancel = Ui.chip(this, p, t("取消", "取消", "Cancel"), false);
        cancel.setGravity(Gravity.CENTER);
        cancel.setOnClickListener(v -> d.dismiss());
        page.addView(cancel, new LinearLayout.LayoutParams(-1, Ui.dp(this, 42)) {{ topMargin = Ui.dp(ReaderActivity.this, 12); }});
        ScrollView sc = new ScrollView(this);
        sc.setFillViewport(true);
        sc.addView(page);
        d.setContentView(sc);
        d.show();
        SpringStyle.animateDialog(d);
    }

    private TextView engineRow(String label, String pkg, boolean selected) {
        TextView row = Ui.text(this, label, 13, selected ? p.primaryDeep : ink(), selected);
        row.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        row.setBackground(Ui.bg(this, selected ? p.surfaceAlt : Color.TRANSPARENT, 10));
        return row;
    }

    private void selectEngine(String pkg) {
        ttsEnginePkg = pkg == null ? "" : pkg;
        getSharedPreferences("novel_reader", MODE_PRIVATE).edit().putString("tts_engine", ttsEnginePkg).apply();
        ttsTries = 0;
        initTts();
        toast(t("正在切换到所选朗读引擎", "正在切換到所選朗讀引擎", "Switching speech engine"));
    }

    private String ttsStateText() {
        if (!ttsReady) return t("未就绪，请安装或选择系统朗读引擎", "未就緒，請安裝或選擇系統朗讀引擎", "Not ready; install or choose a system TTS engine");
        if (!ttsLangOk) return t("缺少本书语言的语音包，请安装语音数据", "缺少本書語言的語音包，請安裝語音資料", "No voice data for this book's language; install it");
        return t("已就绪", "已就緒", "Ready");
    }

    private void openInstallVoice() {
        try {
            Intent i = new Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Throwable e) {
            toast(t("没有找到语音数据安装入口，请在系统设置里安装 TTS 语音", "沒有找到語音資料安裝入口，請在系統設定裡安裝 TTS 語音", "No voice installer found; install TTS voice data in system settings"));
            openTtsSettings();
        }
    }

    private void openTtsSettings() {
        try {
            Intent i = new Intent("com.android.settings.TTS_SETTINGS");
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Throwable e) {
            try {
                startActivity(new Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (Throwable ignored) {
                toast(t("无法打开系统设置", "無法開啟系統設定", "Could not open system settings"));
            }
        }
    }

    private void applyType() {
        int pct = currentPercent();
        final int off = memoryMode ? currentOffset() : -1;
        body.setTextSize(fontSize);
        body.setLineSpacing(0, lineSpacing);
        pager.setType(fontSize, lineSpacing);
        restoreTo(pct, off);
    }

    private void restartForTheme() {
        int pct = currentPercent();
        int off = memoryMode ? currentOffset() : -1;
        Intent again = getIntent();
        again.putExtra("chapter", chapter);
        again.putExtra("percent", pct);
        again.putExtra("offset", off);
        recreate();
    }

    private void applyTheme() {
        p = new Palette(isDarkTheme());
        root.setBackgroundColor(paper());
        host.setBackgroundColor(paper());
        scroll.setBackgroundColor(paper());
        body.setTextColor(ink());
        pager.setColors(paper(), ink());
        topBar.setBackgroundColor(p.surface);
        bottomBar.setBackgroundColor(p.surface);
        titleView.setTextColor(p.text);
        chapterLabel.setTextColor(p.textSub);
        progressLabel.setTextColor(p.textSub);
    }

    private String themeMode() {
        return getSharedPreferences("novel_prefs", MODE_PRIVATE).getString("theme", "auto");
    }

    private boolean isDarkTheme() {
        String t = themeMode();
        if ("dark".equals(t)) return true;
        if ("auto".equals(t) || "system".equals(t)) {
            int mode = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
            return mode == Configuration.UI_MODE_NIGHT_YES;
        }
        return false;
    }

    private int paper() {
        if (isDarkTheme()) return 0xFF0F1614;
        if ("green".equals(themeMode())) return 0xFFEAF3E8;
        return 0xFFFBF7EC;
    }

    private int ink() {
        if (isDarkTheme()) return 0xFFE8F3EE;
        if ("green".equals(themeMode())) return 0xFF1B3529;
        return 0xFF2B2721;
    }

    @Override public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if ("system".equals(themeMode()) || "auto".equals(themeMode())) restartForTheme();
    }

    private void initTts() {
        ttsReady = false;
        ttsLangOk = false;
        if (tts != null) {
            try { tts.stop(); } catch (Throwable ignored) { }
            try { tts.shutdown(); } catch (Throwable ignored) { }
            tts = null;
        }
        final int generation = ++ttsGeneration;
        TextToSpeech.OnInitListener listener = status -> {
            if (generation != ttsGeneration || isFinishing()) return;
            ttsReady = status == TextToSpeech.SUCCESS;
            if (ttsReady) {
                ttsTries = 0;
                updateEngineName();
                ttsLangOk = setTtsLanguage();
                try { tts.setSpeechRate(speechRate); tts.setPitch(speechPitch); } catch (Throwable ignored) { }
                applyVoice();
                tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                    @Override public void onStart(String id) {
                        int[] r = speechRanges.get(id);
                        if (r != null) ui.post(() -> highlightReading(r[0], r[1]));
                    }
                    @Override public void onDone(String id) {
                        if (id != null && id.equals(lastSpeakId)) ui.post(ReaderActivity.this::onSpeechDone);
                    }
                    @Override public void onError(String id) {
                        if (!autoReading) ui.post(() -> toast(t("朗读中断，请换一个音色或安装语音数据", "朗讀中斷，請換一個音色或安裝語音資料", "Speech stopped; choose another voice or install voice data")));
                    }
                });
                if (pendingSpeak) { pendingSpeak = false; speak(); }
            } else if (ttsTries < 2) {
                ttsTries++;
                ui.postDelayed(this::initTts, 1200);
            } else {
                updateEngineName();
                toast(t("朗读引擎初始化失败。请在阅读设置里选择引擎或安装系统 TTS 语音。",
                        "朗讀引擎初始化失敗。請在閱讀設定裡選擇引擎或安裝系統 TTS 語音。",
                        "TTS failed to start. Choose an engine or install system TTS voice in reading settings."));
            }
        };
        try {
            if (ttsEnginePkg == null || ttsEnginePkg.length() == 0) tts = new TextToSpeech(this, listener);
            else tts = new TextToSpeech(this, listener, ttsEnginePkg);
        } catch (Throwable e) {
            tts = null;
            ttsReady = false;
            toast(t("无法创建朗读引擎：", "無法建立朗讀引擎：", "Could not create TTS engine: ") + e.getMessage());
        }
    }

    private void updateEngineName() {
        if (tts == null) {
            ttsEngineName = t("未检测到引擎", "未偵測到引擎", "No engine detected");
            return;
        }
        String pkg = ttsEnginePkg;
        if (pkg == null || pkg.length() == 0) {
            try { pkg = tts.getDefaultEngine(); } catch (Throwable ignored) { }
        }
        ttsEngineName = pkg == null || pkg.length() == 0 ? t("系统默认", "系統預設", "System default") : pkg;
        try {
            for (TextToSpeech.EngineInfo info : tts.getEngines()) {
                if (info.name.equals(pkg)) { ttsEngineName = info.label; break; }
            }
        } catch (Throwable ignored) { }
    }

    private void speak() { speakChapter(autoRead); }

    private void speakChapter(boolean continuous) {
        if (tts == null || !ttsReady) {
            pendingSpeak = true;
            toast(t("朗读引擎正在初始化，就绪后会自动开始；若一直失败请在阅读设置里选择引擎。",
                    "朗讀引擎正在初始化，就緒後會自動開始；若一直失敗請在閱讀設定裡選擇引擎。",
                    "TTS is starting; reading begins when ready. If it keeps failing, choose an engine in reading settings."));
            if (tts == null) initTts();
            return;
        }
        if (!ttsLangOk) {
            toast(t("缺少这本书语言的语音包。请在阅读设置里点“安装语音数据”。",
                    "缺少這本書語言的語音包。請在閱讀設定裡點「安裝語音資料」。",
                    "No voice data for this book's language. Tap Install voice in reading settings."));
            return;
        }
        autoReading = continuous;
        tts.stop();
        String text = currentText;
        if (text.trim().length() == 0) return;
        List<SpeechChunk> chunks = splitSpeech(text);
        int fallback = pausedOffset >= 0 ? pausedOffset : (book != null ? book.progressOffset : 0);
        int begin = speechStartOffset >= 0 ? speechStartOffset : fallback;
        begin = Math.max(0, Math.min(begin, text.length() - 1));
        speechStartOffset = -1;
        speechRanges.clear();
        int gen = ttsGeneration;
        for (int i = 0; i < chunks.size(); i++) {
            SpeechChunk chunk = chunks.get(i);
            int from = Math.max(begin, chunk.start);
            if (from >= chunk.end) continue;
            String spoken = text.substring(from, chunk.end);
            String id = "novel-" + gen + "-" + i;
            lastSpeakId = id;
            speechRanges.put(id, new int[]{from, chunk.end});
            int mode = i == 0 ? TextToSpeech.QUEUE_FLUSH : TextToSpeech.QUEUE_ADD;
            tts.speak(spoken, mode, null, id);
        }
        toast(continuous ? t("开始自动朗读；到章末会继续下一章", "開始自動朗讀；到章末會繼續下一章", "Auto reading started; it continues to the next chapter")
                : t("开始朗读本章；在菜单里可停止", "開始朗讀本章；在選單裡可停止", "Reading this chapter; stop it from the menu"));
    }

    private static final class SpeechChunk {
        final String text;
        final int start, end;
        SpeechChunk(String t, int s, int e) { text = t; start = s; end = e; }
    }

    private List<SpeechChunk> splitSpeech(String text) {
        List<SpeechChunk> out = new ArrayList<>();
        int len = text.length();
        int start = 0;
        int i = 0;
        while (i < len) {
            char c = text.charAt(i);
            boolean sentenceEnd = c == '。' || c == '！' || c == '？' || c == '!' || c == '?' || c == '；' || c == ';' || c == '\n';
            if (sentenceEnd) {
                int end = i + 1;
                while (end < len && isClosingMark(text.charAt(end))) end++;
                addSpeechChunk(out, text, start, end);
                start = end;
                i = end;
                continue;
            }
            if (i - start + 1 >= 1200) {
                addSpeechChunk(out, text, start, i + 1);
                start = i + 1;
            }
            i++;
        }
        if (start < len) addSpeechChunk(out, text, start, len);
        if (out.isEmpty()) out.add(new SpeechChunk(text, 0, text.length()));
        return out;
    }

    private void addSpeechChunk(List<SpeechChunk> out, String text, int start, int end) {
        int a = Math.max(0, start), b = Math.min(text.length(), end);
        while (a < b && Character.isWhitespace(text.charAt(a))) a++;
        while (b > a && Character.isWhitespace(text.charAt(b - 1))) b--;
        if (b > a) out.add(new SpeechChunk(text.substring(a, b), a, b));
    }

    private static boolean isClosingMark(char c) {
        return c == '”' || c == '’' || c == '」' || c == '』' || c == '）' || c == ')' || c == '》' || c == '〉';
    }

    private void highlightReading(int start, int end) {
        readingStart = start;
        readingEnd = Math.max(start, end);
        if (isPageMode()) {
            pager.gotoOffset(start);
            pager.setHighlight(start, readingEnd);
        } else {
            if (bodyText == null) bodyText = new SpannableStringBuilder(currentText);
            if (body.getText() != bodyText) setBodyText(bodyText);
            if (readingSpan != null) bodyText.removeSpan(readingSpan);
            readingSpan = new BackgroundColorSpan(0x99FFD180);
            bodyText.setSpan(readingSpan, Math.max(0, start),
                    Math.min(bodyText.length(), readingEnd), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            body.invalidate();
            if (!isReadingVisible(start, readingEnd)) scrollToOffset(start);
        }
    }

    private void clearReadingHighlight() {
        readingStart = -1;
        readingEnd = -1;
        if (pager != null) pager.clearHighlight();
        if (bodyText != null && readingSpan != null) {
            bodyText.removeSpan(readingSpan);
            readingSpan = null;
            if (body != null) body.invalidate();
        }
    }

    private boolean isReadingVisible(int start, int end) {
        if (body == null || body.getLayout() == null) return true;
        int len = bodyText == null ? 0 : bodyText.length();
        int s = Math.max(0, Math.min(start, len));
        int e = Math.max(s, Math.min(end, len));
        Layout layout = body.getLayout();
        int top = layout.getLineTop(layout.getLineForOffset(s));
        int bottom = layout.getLineBottom(layout.getLineForOffset(Math.max(s, e - 1)));
        int y = scroll.getScrollY();
        int h = scroll.getHeight();
        return bottom >= y + Ui.dp(this, 24) && top <= y + h - Ui.dp(this, 24);
    }

    private void onSpeechDone() {
        if (!autoReading) return;
        if (chapter + 1 >= book.count()) {
            autoReading = false;
            clearReadingHighlight();
            toast(t("已经是最后一章，自动朗读结束", "已經是最後一章，自動朗讀結束", "Last chapter; auto reading finished"));
            return;
        }
        jump(1);
    }

    private void toggleAutoRead() {
        autoRead = !autoRead;
        getSharedPreferences("novel_reader", MODE_PRIVATE).edit().putBoolean("auto_read", autoRead).apply();
        if (autoRead) {
            speakChapter(true);
        } else {
            stopSpeak();
            toast(t("已关闭自动朗读", "已關閉自動朗讀", "Auto reading off"));
        }
    }

    private void stopSpeak() {
        int at = readingStart >= 0 ? readingStart : (pausedOffset >= 0 ? pausedOffset : currentOffset());
        pausedOffset = Math.max(0, at);
        saveReadingPoint(pausedOffset);
        pendingSpeak = false;
        autoReading = false;
        speechRanges.clear();
        clearReadingHighlight();
        if (tts != null) tts.stop();
        toast(t("已停止朗读，已记住这一句，再点朗读会从这里继续",
                "已停止朗讀，已記住這一句，再點朗讀會從這裡繼續",
                "Reading stopped. This sentence is remembered; tap Read to resume here."));
    }

    private void saveReadingPoint(int at) {
        if (book == null) return;
        at = Math.max(0, Math.min(at, Math.max(0, currentText == null ? 0 : currentText.length() - 1)));
        book.progressOffset = at;
        int pct = currentText == null || currentText.length() == 0 ? 0
                : Math.round(at * 100f / currentText.length());
        book.progressPercent = Math.max(0, Math.min(100, pct));
        Store.touch(this, book, chapter, book.progressPercent, at);
        updateProgress(book.progressPercent);
    }

    private int absoluteSelection(TextView view, boolean paged) {
        int start = view.getSelectionStart();
        if (start < 0) start = 0;
        return Math.max(0, (paged ? pager.getOffset() : 0) + start);
    }

    private ActionMode.Callback readFromSelection(final TextView view, final boolean paged) {
        return new ActionMode.Callback() {
            @Override public boolean onCreateActionMode(ActionMode mode, Menu menu) {
                menu.add(0, 7, 0, t("从这里开始朗读", "從這裡開始朗讀", "Read from here"));
                return true;
            }
            @Override public boolean onPrepareActionMode(ActionMode mode, Menu menu) { return false; }
            @Override public boolean onActionItemClicked(ActionMode mode, MenuItem item) {
                if (item.getItemId() != 7) return false;
                startReadingAt(absoluteSelection(view, paged));
                mode.finish();
                return true;
            }
            @Override public void onDestroyActionMode(ActionMode mode) { }
        };
    }

    private void startReadingAt(int offset) {
        if (currentText == null || currentText.length() == 0) return;
        offset = Math.max(0, Math.min(offset, currentText.length() - 1));
        pausedOffset = offset;
        speechStartOffset = offset;
        if (isPageMode()) pager.gotoOffset(offset);
        else scrollToOffset(offset);
        boolean continuous = autoReading || autoRead;
        if (ttsReady) speakChapter(continuous);
        else {
            pendingSpeak = true;
            if (tts == null) initTts();
            toast(t("已选好这一行，朗读引擎就绪后会从这里开始",
                    "已選好這一行，朗讀引擎就緒後會從這裡開始",
                    "Line selected; reading starts here when TTS is ready."));
        }
    }

    private boolean voiceBanned(String name) {
        if (name == null || name.length() == 0) return false;
        String ban = getSharedPreferences("novel_reader", MODE_PRIVATE).getString("tts_voice_ban", "");
        return ("," + ban + ",").contains("," + name + ",");
    }

    private void banVoice(String name) {
        if (name == null || name.length() == 0 || t("引擎默认", "引擎預設", "engine default").equals(name)) return;
        String ban = getSharedPreferences("novel_reader", MODE_PRIVATE).getString("tts_voice_ban", "");
        if (!voiceBanned(name)) ban = ban.length() == 0 ? name : ban + "," + name;
        getSharedPreferences("novel_reader", MODE_PRIVATE).edit()
                .putString("tts_voice_ban", ban).remove("tts_voice").apply();
        ttsVoiceName = "";
    }

    private void applyVoice() {
        if (tts == null) return;
        Voice chosen = null;
        if (ttsVoiceName != null && ttsVoiceName.length() > 0) {
            try {
                for (Voice v : tts.getVoices()) {
                    if (v.getName() != null && v.getName().equals(ttsVoiceName)) { chosen = v; break; }
                }
                if (chosen != null && tts.setVoice(chosen) == TextToSpeech.SUCCESS) return;
            } catch (Throwable ignored) { }
        }
        chosen = bestVoice();
        if (chosen == null) {
            ttsVoiceName = t("引擎默认", "引擎預設", "engine default");
            return;
        }
        try {
            if (tts.setVoice(chosen) == TextToSpeech.SUCCESS) {
                ttsVoiceName = chosen.getName() == null ? "" : chosen.getName();
            }
        } catch (Throwable ignored) { }
    }

    private Voice bestVoice() {
        if (tts == null) return null;
        String want = "zh".equals(book.lang) ? "zh" : "en".equals(book.lang) ? "en" : book.lang;
        Voice best = null;
        int bestScore = -1;
        try {
            for (Voice v : tts.getVoices()) {
                if (v.getLocale() == null || !v.getLocale().getLanguage().equals(want)) continue;
                if (voiceBanned(v.getName())) continue;
                Set<String> f = v.getFeatures();
                if (f != null && f.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)) continue;
                int score = v.getQuality() * 10;
                if (!v.isNetworkConnectionRequired()) score += 4;
                if (score > bestScore) { bestScore = score; best = v; }
            }
        } catch (Throwable ignored) { }
        return best;
    }

    private String currentVoiceLabel() {
        String base = ttsVoiceName.length() == 0 ? t("引擎默认", "引擎預設", "engine default") : ttsVoiceName;
        if (ttsStyle.length() > 0) return t("内置·", "內建·", "built-in · ") + ttsStyle + t("（系统声源）", "（系統聲源）", " (system source)");
        return base;
    }

    private void selectStyle(int index) {
        if (index < 0 || index >= STYLE_NAMES.length) return;
        boolean resume = autoReading || (tts != null && tts.isSpeaking());
        boolean continuous = autoReading;
        int resumeAt = readingStart >= 0 ? readingStart : currentOffset();
        if (tts != null) {
            try { tts.stop(); } catch (Throwable ignored) { }
        }
        ttsStyle = STYLE_NAMES[index];
        speechRate = STYLE_RATES[index];
        speechPitch = STYLE_PITCHES[index];
        getSharedPreferences("novel_reader", MODE_PRIVATE).edit()
                .putString("tts_style", ttsStyle)
                .putFloat("tts_rate", speechRate)
                .putFloat("tts_pitch", speechPitch).apply();
        if (tts != null) {
            tts.setSpeechRate(speechRate);
            tts.setPitch(speechPitch);
        }
        toast(t("已切换内置音色：", "已切換內建音色：", "Built-in voice: ") + ttsStyle);
        if (resume) { speechStartOffset = resumeAt; speakChapter(continuous); }
    }

    private void voiceDialog() {
        if (tts == null) {
            toast(t("朗读引擎还没就绪，请稍后再试", "朗讀引擎還沒就緒，請稍後再試", "TTS is not ready yet"));
            return;
        }
        Dialog d = full();
        LinearLayout page = Ui.col(this);
        page.setBackgroundColor(paper());
        Ui.pad(page, this, 16, 14, 16, 16);
        page.addView(Ui.medium(this, t("选择音色", "選擇音色", "Choose voice"), 17, ink()));
        page.addView(Ui.spacer(this, 6));
        page.addView(Ui.text(this, t("下面是当前朗读引擎报告的公开音色。高质量音色可能需要联网或先下载语音数据。",
                "下面是目前朗讀引擎回報的公開音色。高品質音色可能需要聯網或先下載語音資料。",
                "These are the public voices reported by the current engine. High-quality voices may need network or downloaded voice data."), 11.5f, p.textSub, false));
        page.addView(Ui.spacer(this, 10));
        page.addView(Ui.medium(this, t("内置音色（不用下载）", "內建音色（不用下載）", "Built-in voices (no download)"), 14, ink()));
        page.addView(Ui.text(this, t("由墨卷调用系统引擎实时变声，音高和语速不同，产生多种音色；系统音色在下面单独列出。",
                "由墨卷呼叫系統引擎即時變聲，音高和語速不同，產生多種音色；系統音色在下面單獨列出。",
                "Mojuan varies the system engine in real time; different pitch and rate create several voices. System voices are listed below."), 11f, p.textSub, false));
        for (int i = 0; i < STYLE_NAMES.length; i++) {
            final int idx = i;
            String label = t("内置·", "內建·", "built-in · ") + STYLE_NAMES[i]
                    + "   ·   " + String.format(Locale.US, "%.2fx / %.2fx", STYLE_RATES[i], STYLE_PITCHES[i]);
            TextView row = Ui.text(this, label, 12.5f, STYLE_NAMES[i].equals(ttsStyle) ? p.primaryDeep : ink(), STYLE_NAMES[i].equals(ttsStyle));
            row.setPadding(Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10));
            row.setBackground(Ui.bg(this, STYLE_NAMES[i].equals(ttsStyle) ? p.surfaceAlt : Color.TRANSPARENT, 10));
            row.setOnClickListener(v -> {
                selectStyle(idx);
                d.dismiss();
            });
            page.addView(row, new LinearLayout.LayoutParams(-1, -2) {{ topMargin = Ui.dp(ReaderActivity.this, 4); }});
        }
        page.addView(Ui.spacer(this, 10));
        page.addView(Ui.medium(this, t("系统音色", "系統音色", "System voices"), 14, ink()));
        page.addView(Ui.spacer(this, 6));
        LinearLayout list = Ui.col(this);
        List<Voice> voices = new ArrayList<>();
        try { voices.addAll(tts.getVoices()); } catch (Throwable ignored) { }
        String want = "zh".equals(book.lang) ? "zh" : "en".equals(book.lang) ? "en" : book.lang;
        Collections.sort(voices, new Comparator<Voice>() {
            @Override public int compare(Voice a, Voice b) {
                if (a.getQuality() != b.getQuality()) return b.getQuality() - a.getQuality();
                if (a.isNetworkConnectionRequired() != b.isNetworkConnectionRequired())
                    return a.isNetworkConnectionRequired() ? 1 : -1;
                String an = a.getName() == null ? "" : a.getName();
                String bn = b.getName() == null ? "" : b.getName();
                return an.compareToIgnoreCase(bn);
            }
        });
        for (Voice v : voices) {
            if (v.getLocale() != null && v.getLocale().getLanguage().equals(want) && !voiceBanned(v.getName())) list.addView(voiceRow(v, d));
        }
        if (list.getChildCount() == 0) {
            list.addView(Ui.text(this, t("这个引擎没有报告可用音色。请点“安装语音数据”或换一个朗读引擎。",
                    "這個引擎沒有回報可用音色。請點「安裝語音資料」或換一個朗讀引擎。",
                    "This engine reports no voices. Tap Install voice data or choose another engine."), 12, p.textSub, false));
        }
        page.addView(list);
        page.addView(Ui.spacer(this, 10));
        LinearLayout row = Ui.row(this);
        TextView install = Ui.chip(this, p, t("安装语音数据", "安裝語音資料", "Install voice"), false);
        install.setOnClickListener(v -> { d.dismiss(); openInstallVoice(); });
        TextView sys = Ui.chip(this, p, t("系统TTS设置", "系統TTS設定", "System TTS"), false);
        sys.setOnClickListener(v -> { d.dismiss(); openTtsSettings(); });
        row.addView(install); row.addView(Ui.hspacer(this, 8)); row.addView(sys);
        page.addView(row);
        if (ttsVoiceName.length() > 0 && !t("引擎默认", "引擎預設", "engine default").equals(ttsVoiceName)) {
            TextView ban = Ui.chip(this, p, t("不用当前音色", "不用目前音色", "Ban current voice"), false);
            ban.setOnClickListener(v -> { banVoice(ttsVoiceName); applyVoice(); d.dismiss(); toast(t("已禁用该音色并自动换一个", "已禁用該音色並自動換一個", "Voice banned; switched to another")); });
            page.addView(ban, new LinearLayout.LayoutParams(-1, Ui.dp(this, 40)) {{ topMargin = Ui.dp(ReaderActivity.this, 10); }});
        }
        TextView close = Ui.chip(this, p, t("取消", "取消", "Cancel"), false);
        close.setGravity(Gravity.CENTER);
        close.setOnClickListener(v -> d.dismiss());
        page.addView(close, new LinearLayout.LayoutParams(-1, Ui.dp(this, 42)) {{ topMargin = Ui.dp(ReaderActivity.this, 12); }});
        ScrollView sc = new ScrollView(this);
        sc.setFillViewport(true);
        sc.addView(page);
        d.setContentView(sc);
        d.show();
        SpringStyle.animateDialog(d);
    }

    private TextView voiceRow(Voice v, Dialog dialog) {
        String vn = v.getName() == null ? "" : v.getName();
        StringBuilder label = new StringBuilder(vn.length() == 0 ? t("未命名音色", "未命名音色", "Unnamed voice") : vn);
        label.append("  ·  ").append(v.getLocale() == null ? "" : v.getLocale().getDisplayName());
        label.append("  ·  ").append(v.isNetworkConnectionRequired() ? t("联网", "聯網", "online") : t("本机", "本機", "on-device"));
        TextView row = Ui.text(this, label.toString(), 12.5f, vn.equals(ttsVoiceName) ? p.primaryDeep : ink(), vn.equals(ttsVoiceName));
        row.setPadding(Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10));
        row.setBackground(Ui.bg(this, vn.equals(ttsVoiceName) ? p.surfaceAlt : Color.TRANSPARENT, 10));
        row.setOnClickListener(x -> {
            selectVoice(v);
            if (dialog != null) dialog.dismiss();
        });
        return row;
    }

    private void selectVoice(Voice v) {
        if (tts == null) return;
        boolean resume = autoReading || tts.isSpeaking();
        boolean continuous = autoReading;
        int resumeAt = readingStart >= 0 ? readingStart : currentOffset();
        try { tts.stop(); } catch (Throwable ignored) { }
        try {
            if (tts.setVoice(v) == TextToSpeech.SUCCESS) {
                ttsVoiceName = v.getName() == null ? "" : v.getName();
                ttsLangOk = true;
                ttsStyle = "";
                getSharedPreferences("novel_reader", MODE_PRIVATE).edit().putString("tts_voice", ttsVoiceName).remove("tts_style").apply();
                toast(t("已切换音色：", "已切換音色：", "Voice switched: ") + ttsVoiceName);
                if (resume) { speechStartOffset = resumeAt; speakChapter(continuous); }
            } else {
                toast(t("这个音色不可用，可能还没下载语音数据", "這個音色不可用，可能還沒下載語音資料", "This voice is unavailable; its data may not be downloaded"));
                if (resume) { speechStartOffset = resumeAt; speakChapter(continuous); }
            }
        } catch (Throwable e) {
            toast(t("切换音色失败", "切換音色失敗", "Could not switch voice"));
            if (resume) { speechStartOffset = resumeAt; speakChapter(continuous); }
        }
    }

    private boolean setTtsLanguage() {
        try {
            Locale l = Locale.US;
            if ("zh".equals(book.lang)) l = Locale.SIMPLIFIED_CHINESE;
            else if ("fr".equals(book.lang)) l = Locale.FRENCH;
            else if ("de".equals(book.lang)) l = Locale.GERMAN;
            else if ("es".equals(book.lang)) l = new Locale("es");
            int r = tts.setLanguage(l);
            if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
                if ("zh".equals(book.lang)) {
                    l = Locale.CHINESE;
                    r = tts.setLanguage(l);
                }
            }
            return r != TextToSpeech.LANG_MISSING_DATA && r != TextToSpeech.LANG_NOT_SUPPORTED;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private Dialog full() {
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawableResource(android.R.color.transparent);
            w.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        }
        d.setOnShowListener(x -> {
            Window win = d.getWindow();
            if (win != null) {
                win.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
                win.setGravity(Gravity.TOP | Gravity.START);
            }
        });
        if (w != null) {
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            w.setGravity(Gravity.TOP | Gravity.START);
        }
        d.setCanceledOnTouchOutside(true);
        return d;
    }

    @Override protected void onPause() {
        super.onPause();
        stopAuto();
        int pauseAt = readingStart >= 0 ? readingStart : pausedOffset;
        if (pauseAt >= 0) {
            pausedOffset = pauseAt;
            saveReadingPoint(pauseAt);
        } else {
            saveNow();
        }
        pendingSpeak = false;
        autoReading = false;
        if (tts != null) tts.stop();
    }

    @Override protected void onDestroy() {
        stopAuto();
        if (tts != null) { tts.stop(); tts.shutdown(); tts = null; }
        super.onDestroy();
    }

    private String t(String s, String tw, String en) { return L10n.t(this, s, tw, en); }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
}
