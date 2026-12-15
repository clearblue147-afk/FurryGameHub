package com.clearblue.multiwindow;

import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import rikka.shizuku.Shizuku;

/** 多窗工坊：把选中的应用铺成自由窗口网格，并让系统原生标题栏接管悬浮与缩放。 */
public final class MainActivity extends android.app.Activity {
    private static final String PREFS = "mw_prefs";
    private static final String KEY_LAYOUT = "saved_layout";
    private static final int MAX = 4;

    private Context ctx;
    private Palette p;
    private SharedPreferences prefs;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();

    private FrameLayout root;
    private ScrollView scroll;
    private LinearLayout page;
    private LinearLayout dock;
    private GridPreview preview;
    private TextView meta, fit, dockStatus, startBtn, closeBtn, shSub, shBtn, countText;
    private LinearLayout assignmentList;

    private final List<GridCell> cells = new ArrayList<>();
    private final List<AppInfo> apps = new ArrayList<>();
    private final List<String> opened = new ArrayList<>();
    private int rows = 2, cols = 1;
    private float[] colCuts = new float[0];
    private float[] rowCuts = new float[0];
    private boolean cutMode;
    private TextView cutBtn;
    private LinearLayout ratioRow;
    private boolean busy;
    private boolean appsLoading = true;
    private int builtOrientation;
    private final List<WindowChrome> chromes = new ArrayList<>();
    private final Map<String, Rect> tiled = new ConcurrentHashMap<>();
    private final Map<String, Boolean> floating = new ConcurrentHashMap<>();
    private boolean chromeHintShown;
    private int relayoutTries;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        
        SpringStyle.install(this);
LocaleHelper.applyIntent(this, getIntent());
        ctx = LocaleHelper.wrap(this);
        p = Palette.of(ctx);
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        applySystemBars();
        builtOrientation = getResources().getConfiguration().orientation;
        restoreLayout();
        adaptGridForOrientation(builtOrientation == Configuration.ORIENTATION_LANDSCAPE);
        buildUi();
        loadApps();
        refreshShizuku();
        Shizuku.addBinderReceivedListener(binderListener, new Handler(Looper.getMainLooper()));
        Shizuku.addBinderDeadListener(deadListener, new Handler(Looper.getMainLooper()));
        root.postDelayed(this::refreshShizuku, 1200);
        root.postDelayed(orientationTick, 800);
    }

    private final Runnable orientationTick = new Runnable() {
        @Override
        public void run() {
            if (root == null || isFinishing()) return;
            int now = getResources().getConfiguration().orientation;
            if (now != builtOrientation) {
                handleOrientation(now == Configuration.ORIENTATION_LANDSCAPE);
            }
            root.postDelayed(this, 700);
        }
    };

    private final Shizuku.OnBinderReceivedListener binderListener = this::refreshShizuku;
    private final Shizuku.OnBinderDeadListener deadListener = this::refreshShizuku;

    private void applySystemBars() {
        Window w = getWindow();
        w.setStatusBarColor(p.bg);
        w.setNavigationBarColor(p.bg);
        int flags = 0;
        if (!p.dark) {
            flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= 26) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        w.getDecorView().setSystemUiVisibility(flags);
    }

    private String s(int id) {
        return ctx.getString(id);
    }

    private void buildUi() {
        root = new FrameLayout(this);
        root.setBackgroundColor(p.bg);
        setContentView(root);

        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);
        root.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        boolean land = getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
        page = Ui.col(ctx);
        page.setPadding(dp(18), dp(land ? 8 : 12), dp(18), dp(116));
        scroll.addView(page, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        if (land) {
            page.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout left = Ui.col(ctx);
            LinearLayout right = Ui.col(ctx);
            page.addView(left, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.08f));
            page.addView(Ui.hspacer(ctx, 12));
            page.addView(right, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            left.addView(hero(true), lpMatchWrap());
            left.addView(Ui.spacer(ctx, 10));
            left.addView(sectionHeader("01", s(R.string.canvas_title), s(R.string.canvas_hint)));
            left.addView(Ui.spacer(ctx, 8));
            left.addView(canvasCard(), lpMatchWrap());

            right.addView(bridgeCard(), lpMatchWrap());
            right.addView(Ui.spacer(ctx, 16));
            right.addView(sectionHeader("02", s(R.string.apps_title), s(R.string.apps_sub)));
            right.addView(Ui.spacer(ctx, 8));
            right.addView(contentsCard(), lpMatchWrap());
            right.addView(Ui.spacer(ctx, 14));
            right.addView(floatCard(), lpMatchWrap());
            right.addView(Ui.spacer(ctx, 10));
            right.addView(permCard(), lpMatchWrap());
            right.addView(Ui.spacer(ctx, 12));
            TextView foot = Ui.text(ctx, s(R.string.foot), 9.5f, p.textSub, false);
            foot.setLineSpacing(dp(2), 1f);
            right.addView(foot, lpMatchWrap());
        } else {
            page.addView(hero(false), lpMatchWrap());
            page.addView(Ui.spacer(ctx, 12));
            page.addView(bridgeCard(), lpMatchWrap());
            page.addView(Ui.spacer(ctx, 24));
            page.addView(sectionHeader("01", s(R.string.canvas_title), s(R.string.canvas_hint)));
            page.addView(Ui.spacer(ctx, 8));
            page.addView(canvasCard(), lpMatchWrap());
            page.addView(Ui.spacer(ctx, 24));
            page.addView(sectionHeader("02", s(R.string.apps_title), s(R.string.apps_sub)));
            page.addView(Ui.spacer(ctx, 8));
            page.addView(contentsCard(), lpMatchWrap());
            page.addView(Ui.spacer(ctx, 22));
            page.addView(floatCard(), lpMatchWrap());
            page.addView(Ui.spacer(ctx, 10));
            page.addView(permCard(), lpMatchWrap());
            page.addView(Ui.spacer(ctx, 14));
            TextView foot = Ui.text(ctx, s(R.string.foot), 9.5f, p.textSub, false);
            foot.setLineSpacing(dp(2), 1f);
            page.addView(foot, lpMatchWrap());
        }

        buildDock();
        applyInsets();
        refreshGrid();

        heroView.animate().alpha(1f).translationY(0).setDuration(420).start();
    }

    private LinearLayout heroView;
    private LinearLayout hero(boolean compact) {
        heroView = Ui.col(ctx);
        heroView.setAlpha(0f);
        heroView.setTranslationY(dp(12));
        heroView.setBackground(Ui.gradient(ctx, new int[]{0xFF08392E, p.primaryDeep, 0xFF16B98C}, 26));
        heroView.setPadding(dp(compact ? 16 : 20), dp(compact ? 14 : 18), dp(compact ? 16 : 20), dp(compact ? 14 : 18));
        heroView.setElevation(dp(3));

        FrameLayout frame = new FrameLayout(ctx);
        frame.setLayoutParams(lpMatchWrap());
        heroView.addView(frame);

        LinearLayout copy = Ui.col(ctx);
        copy.setPadding(0, 0, dp(compact ? 56 : 84), 0);
        frame.addView(copy, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout top = Ui.row(ctx);
        TextView eye = Ui.text(ctx, s(R.string.eyebrow), 9.5f, 0xCCE9FFF8, true);
        eye.setLetterSpacing(0.16f);
        top.addView(eye);
        top.addView(Ui.hspacer(ctx, 8));
        TextView dot = Ui.text(ctx, "●", 8f, 0xFFFFD37A, false);
        top.addView(dot);
        copy.addView(top, lpMatchWrap());
        copy.addView(Ui.spacer(ctx, compact ? 7 : 10));

        TextView title = Ui.text(ctx, s(R.string.hero_title), compact ? 25f : 34f, Color.WHITE, false);
        title.setTypeface(android.graphics.Typeface.create("sans-serif-black", android.graphics.Typeface.NORMAL));
        title.setLetterSpacing(-0.02f);
        copy.addView(title, lpMatchWrap());

        TextView sub = Ui.text(ctx, s(R.string.hero_sub), compact ? 10.8f : 12.5f, 0xDDEAFFF9, false);
        sub.setLineSpacing(dp(4), 1.05f);
        copy.addView(sub, lpMatchWrap());
        copy.addView(Ui.spacer(ctx, compact ? 8 : 14));

        TextView tag = Ui.text(ctx, s(R.string.hero_tag), 9.5f, 0xFFEAFFF9, true);
        tag.setLetterSpacing(0.04f);
        tag.setPadding(dp(10), dp(6), dp(10), dp(6));
        tag.setBackground(Ui.bg(ctx, 0x22FFFFFF, 10));
        copy.addView(tag, Ui.wrap());

        HeroGlyph glyph = new HeroGlyph(ctx);
        FrameLayout.LayoutParams glp = new FrameLayout.LayoutParams(dp(compact ? 52 : 76), dp(compact ? 52 : 76));
        glp.gravity = Gravity.END | Gravity.BOTTOM;
        glp.bottomMargin = dp(2);
        frame.addView(glyph, glp);

        TextView eighteen = Ui.text(ctx, "18", compact ? 30f : 42f, 0x22FFFFFF, false);
        eighteen.setTypeface(android.graphics.Typeface.create("sans-serif-black", android.graphics.Typeface.NORMAL));
        FrameLayout.LayoutParams nlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nlp.gravity = Gravity.END | Gravity.TOP;
        frame.addView(eighteen, nlp);

        if (compact) {
            sub.setVisibility(View.GONE);
            tag.setVisibility(View.GONE);
            glyph.setVisibility(View.GONE);
            eighteen.setVisibility(View.GONE);
        }
        return heroView;
    }

    private LinearLayout bridgeCard() {
        LinearLayout card = Ui.row(ctx);
        card.setBackground(Ui.strokeBg(ctx, p.surface, 18, p.divider, 0.8f));
        card.setPadding(dp(12), dp(12), dp(12), dp(12));
        card.setElevation(dp(1));

        View lamp = new View(ctx);
        lamp.setBackground(Ui.circle(ctx, p.warn));
        card.addView(lamp, new LinearLayout.LayoutParams(dp(8), dp(8)));

        LinearLayout texts = Ui.col(ctx);
        texts.setPadding(dp(10), 0, dp(8), 0);
        shSub = Ui.text(ctx, s(R.string.shizuku_checking), 10.5f, p.textSub, false);
        shSub.setLineSpacing(dp(1), 1f);
        texts.addView(Ui.text(ctx, s(R.string.shizuku_title), 13f, p.text, true), lpMatchWrap());
        texts.addView(Ui.spacer(ctx, 2));
        texts.addView(shSub, lpMatchWrap());
        card.addView(texts, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        shBtn = Ui.button(ctx, p, s(R.string.shizuku_retry), p.surfaceAlt, p.chipText, 12);
        shBtn.setTextSize(10.5f);
        shBtn.setMinHeight(dp(36));
        shBtn.setPadding(dp(10), dp(8), dp(10), dp(8));
        shBtn.setOnClickListener(v -> onBridgeClick());
        card.addView(shBtn, Ui.wrap());
        bridgeLamp = lamp;
        return card;
    }

    private View bridgeLamp;

    private LinearLayout sectionHeader(String num, String title, String hint) {
        LinearLayout box = Ui.col(ctx);
        LinearLayout row = Ui.row(ctx);
        TextView n = Ui.text(ctx, num, 10f, p.onPrimary, true);
        n.setGravity(Gravity.CENTER);
        n.setBackground(Ui.circle(ctx, p.primary));
        row.addView(n, new LinearLayout.LayoutParams(dp(24), dp(24)));
        row.addView(Ui.hspacer(ctx, 9));
        row.addView(Ui.text(ctx, title, 17f, p.text, true));
        box.addView(row, lpMatchWrap());
        TextView h = Ui.text(ctx, hint, 10f, p.textSub, false);
        h.setPadding(dp(33), dp(3), 0, 0);
        box.addView(h, lpMatchWrap());
        return box;
    }

    private LinearLayout canvasCard() {
        LinearLayout card = Ui.col(ctx);
        card.setBackground(Ui.strokeBg(ctx, p.surface, 24, p.divider, 0.8f));
        card.setPadding(dp(13), dp(13), dp(13), dp(13));
        card.setElevation(dp(1));

        LinearLayout head = Ui.row(ctx);
        meta = Ui.text(ctx, "", 10f, p.textSub, false);
        head.addView(meta, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView live = Ui.text(ctx, "LIVE GRID", 8.5f, p.chipText, true);
        live.setLetterSpacing(0.12f);
        live.setPadding(dp(8), dp(4), dp(8), dp(4));
        live.setBackground(Ui.bg(ctx, p.chipBg, 8));
        head.addView(live, Ui.wrap());
        card.addView(head, lpMatchWrap());
        card.addView(Ui.spacer(ctx, 8));

        preview = new GridPreview(ctx, p);
        preview.setListener(new GridPreview.Listener() {
            @Override
            public void onPick(int index) {
                openPicker(index);
            }

            @Override
            public void onClear(int index) {
                if (index >= 0 && index < cells.size() && cells.get(index).filled()) {
                    cells.get(index).app = null;
                    afterGridChange();
                }
            }

            @Override
            public void onCutsChanged(float[] newCols, float[] newRows) {
                colCuts = newCols == null ? new float[0] : newCols.clone();
                rowCuts = newRows == null ? new float[0] : newRows.clone();
                saveLayout();
                updateFit();
            }
        });
        card.addView(preview, lpMatchWrap());
        card.addView(Ui.spacer(ctx, 10));

        fit = Ui.text(ctx, "", 9.5f, p.textSub, false);
        fit.setLineSpacing(dp(2), 1f);
        card.addView(fit, lpMatchWrap());
        card.addView(Ui.spacer(ctx, 8));

        ratioRow = Ui.row(ctx);
        android.widget.HorizontalScrollView ratios = new android.widget.HorizontalScrollView(ctx);
        ratios.setHorizontalScrollBarEnabled(false);
        ratios.setClipToPadding(false);
        addRatioTools(ratioRow);
        ratios.addView(ratioRow);
        card.addView(ratios, lpMatchWrap());
        card.addView(Ui.spacer(ctx, 8));

        LinearLayout presets = Ui.row(ctx);
        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(ctx);
        hs.setHorizontalScrollBarEnabled(false);
        hs.setClipToPadding(false);
        presets.setPadding(0, 0, dp(8), 0);
        addPreset(presets, s(R.string.preset_left_right), 1, 2);
        addPreset(presets, s(R.string.preset_top_bottom), 2, 1);
        addPreset(presets, s(R.string.preset_three_col), 1, 3);
        addPreset(presets, s(R.string.preset_four), 2, 2);
        addPreset(presets, s(R.string.preset_six), 2, 3);
        addPreset(presets, s(R.string.preset_nine), 3, 3);
        addPreset(presets, s(R.string.preset_twelve), 4, 3);
        hs.addView(presets);
        card.addView(hs, lpMatchWrap());
        card.addView(Ui.spacer(ctx, 10));

        LinearLayout steppers = Ui.row(ctx);
        steppers.addView(stepper(true), Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        steppers.addView(Ui.hspacer(ctx, 8));
        steppers.addView(stepper(false), Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(steppers, lpMatchWrap());
        return card;
    }

    private void rebuildRatioTools() {
        if (ratioRow == null) return;
        ratioRow.removeAllViews();
        addRatioTools(ratioRow);
    }

    private void addRatioTools(LinearLayout parent) {
        cutBtn = Ui.chip(ctx, p, s(cutMode ? R.string.ratio_done : R.string.ratio_drag), cutMode);
        cutBtn.setOnClickListener(v -> {
            cutMode = !cutMode;
            preview.setCutMode(cutMode);
            cutBtn.setText(s(cutMode ? R.string.ratio_done : R.string.ratio_drag));
            cutBtn.setBackground(Ui.bg(ctx, cutMode ? p.primary : p.chipBg, 12));
            cutBtn.setTextColor(cutMode ? p.onPrimary : p.chipText);
            Toast.makeText(this, s(R.string.ratio_hint), Toast.LENGTH_LONG).show();
        });
        LinearLayout.LayoutParams clp = Ui.wrap();
        clp.rightMargin = dp(6);
        parent.addView(cutBtn, clp);

        TextView equal = Ui.chip(ctx, p, s(R.string.ratio_reset), false);
        equal.setOnClickListener(v -> {
            resetCuts();
            afterGridChange();
        });
        LinearLayout.LayoutParams elp = Ui.wrap();
        elp.rightMargin = dp(6);
        parent.addView(equal, elp);

        if (cols == 2) {
            addRatio(parent, String.format(Locale.ROOT, s(R.string.ratio_col), "1:1"), true, .5f);
            addRatio(parent, String.format(Locale.ROOT, s(R.string.ratio_col), "2:3"), true, 2f / 5f);
            addRatio(parent, String.format(Locale.ROOT, s(R.string.ratio_col), "3:4"), true, 3f / 7f);
            addRatio(parent, String.format(Locale.ROOT, s(R.string.ratio_col), "1:2"), true, 1f / 3f);
        }
        if (rows == 2) {
            addRatio(parent, String.format(Locale.ROOT, s(R.string.ratio_row), "1:1"), false, .5f);
            addRatio(parent, String.format(Locale.ROOT, s(R.string.ratio_row), "2:3"), false, 2f / 5f);
            addRatio(parent, String.format(Locale.ROOT, s(R.string.ratio_row), "3:4"), false, 3f / 7f);
            addRatio(parent, String.format(Locale.ROOT, s(R.string.ratio_row), "1:2"), false, 1f / 3f);
        }
    }

    private void addRatio(LinearLayout parent, String label, boolean col, float cut) {
        TextView chip = Ui.chip(ctx, p, label, false);
        chip.setOnClickListener(v -> {
            if (col) {
                colCuts = new float[]{cut};
            } else {
                rowCuts = new float[]{cut};
            }
            saveLayout();
            refreshGrid();
        });
        LinearLayout.LayoutParams lp = Ui.wrap();
        lp.rightMargin = dp(6);
        parent.addView(chip, lp);
    }

    private void addPreset(LinearLayout parent, String label, int r, int c) {
        TextView chip = Ui.chip(ctx, p, label, false);
        chip.setTag(new int[]{r, c});
        chip.setOnClickListener(v -> {
            int[] pair = (int[]) v.getTag();
            rows = pair[0];
            cols = pair[1];
            rebuildCells();
            resetCuts();
            afterGridChange();
        });
        LinearLayout.LayoutParams lp = Ui.wrap();
        lp.rightMargin = dp(6);
        parent.addView(chip, lp);
    }

    private LinearLayout stepper(boolean rowStepper) {
        LinearLayout box = Ui.col(ctx);
        box.setBackground(Ui.bg(ctx, p.surfaceAlt, 16));
        box.setPadding(dp(10), dp(8), dp(10), dp(8));

        TextView label = Ui.text(ctx, s(rowStepper ? R.string.rows_label : R.string.cols_label),
                8.5f, p.chipText, true);
        label.setLetterSpacing(0.08f);
        box.addView(label, lpMatchWrap());
        box.addView(Ui.spacer(ctx, 3));

        LinearLayout line = Ui.row(ctx);
        TextView minus = roundBtn("−");
        TextView value = Ui.text(ctx, String.valueOf(rowStepper ? rows : cols), 21f, p.text, true);
        value.setGravity(Gravity.CENTER);
        TextView plus = roundBtn("+");
        line.addView(minus, new LinearLayout.LayoutParams(dp(34), dp(34)));
        line.addView(value, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        line.addView(plus, new LinearLayout.LayoutParams(dp(34), dp(34)));
        box.addView(line, lpMatchWrap());

        minus.setOnClickListener(v -> nudge(rowStepper, -1));
        plus.setOnClickListener(v -> nudge(rowStepper, 1));
        if (rowStepper) rowValue = value; else colValue = value;
        return box;
    }

    private TextView rowValue, colValue;

    private TextView roundBtn(String label) {
        TextView t = Ui.text(ctx, label, 15f, p.chipText, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.circle(ctx, p.surface));
        t.setClickable(true);
        return t;
    }

    private void nudge(boolean rowStepper, int delta) {
        if (rowStepper) rows = Math.max(1, Math.min(MAX, rows + delta));
        else cols = Math.max(1, Math.min(MAX, cols + delta));
        rebuildCells();
        resetCuts();
        afterGridChange();
    }

    private LinearLayout contentsCard() {
        LinearLayout card = Ui.col(ctx);
        card.setBackground(Ui.strokeBg(ctx, p.surface, 24, p.divider, 0.8f));
        card.setPadding(dp(14), dp(13), dp(14), dp(12));
        card.setElevation(dp(1));

        LinearLayout head = Ui.row(ctx);
        countText = Ui.text(ctx, s(R.string.apps_loading), 9.5f, p.textSub, false);
        head.addView(countText, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(head, lpMatchWrap());
        card.addView(Ui.spacer(ctx, 7));

        assignmentList = Ui.col(ctx);
        card.addView(assignmentList, lpMatchWrap());

        TextView note = Ui.text(ctx, s(R.string.restart_note), 9f, p.textSub, false);
        note.setLineSpacing(dp(2), 1f);
        note.setPadding(0, dp(8), 0, 0);
        card.addView(note, lpMatchWrap());
        return card;
    }

    private LinearLayout floatCard() {
        LinearLayout card = Ui.row(ctx);
        card.setBackground(Ui.bg(ctx, p.surfaceAlt, 20));
        card.setPadding(dp(14), dp(13), dp(14), dp(13));

        TextView glyph = Ui.text(ctx, "↗", 22f, p.chipText, true);
        glyph.setGravity(Gravity.CENTER);
        glyph.setBackground(Ui.circle(ctx, p.surface));
        card.addView(glyph, new LinearLayout.LayoutParams(dp(40), dp(40)));

        LinearLayout copy = Ui.col(ctx);
        copy.setPadding(dp(11), 0, 0, 0);
        copy.addView(Ui.text(ctx, s(R.string.float_title), 13f, p.text, true), lpMatchWrap());
        TextView body = Ui.text(ctx, s(R.string.float_body), 10f, p.textSub, false);
        body.setLineSpacing(dp(2), 1f);
        copy.addView(body, lpMatchWrap());
        card.addView(copy, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return card;
    }

    private LinearLayout permCard() {
        LinearLayout card = Ui.col(ctx);
        card.setBackground(Ui.strokeBg(ctx, p.surface, 18, p.divider, 0.7f));
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        card.addView(Ui.text(ctx, s(R.string.perm_title), 11.5f, p.text, true), lpMatchWrap());
        card.addView(Ui.spacer(ctx, 4));
        TextView b = Ui.text(ctx, s(R.string.perm_body), 9.5f, p.textSub, false);
        b.setLineSpacing(dp(2), 1f);
        card.addView(b, lpMatchWrap());
        return card;
    }

    private void buildDock() {
        dock = Ui.col(ctx);
        dock.setBackground(Ui.strokeBg(ctx, p.surface, 22, p.divider, 0.8f));
        dock.setPadding(dp(12), dp(9), dp(12), dp(9));
        dock.setElevation(dp(10));
        boolean land = getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                land ? dp(420) : ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = land ? (Gravity.BOTTOM | Gravity.END) : Gravity.BOTTOM;
        lp.leftMargin = dp(10);
        lp.rightMargin = dp(14);
        lp.bottomMargin = dp(10);
        root.addView(dock, lp);

        dockStatus = Ui.text(ctx, s(R.string.dock_hint), 9f, p.textSub, false);
        dockStatus.setPadding(dp(3), 0, 0, dp(5));
        if (getResources().getConfiguration().orientation
                != Configuration.ORIENTATION_LANDSCAPE) {
            dock.addView(dockStatus, lpMatchWrap());
        }

        LinearLayout row = Ui.row(ctx);
        startBtn = Ui.button(ctx, p, s(R.string.start), p.primary, p.onPrimary, 16);
        startBtn.setMinHeight(dp(48));
        startBtn.setOnClickListener(v -> launchWindows());
        row.addView(startBtn, Ui.lp(0, dp(48), 1f));

        closeBtn = Ui.button(ctx, p, "×", p.surfaceAlt, p.textSub, 14);
        closeBtn.setTextSize(20f);
        closeBtn.setMinHeight(dp(48));
        closeBtn.setMinWidth(dp(48));
        closeBtn.setOnClickListener(v -> onCloseAll());
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(dp(48), dp(48));
        clp.leftMargin = dp(8);
        row.addView(closeBtn, clp);
        TextView resetBtn = Ui.button(ctx, p, "↺", p.surfaceAlt, p.textSub, 14);
        resetBtn.setTextSize(20f);
        resetBtn.setMinHeight(dp(48));
        resetBtn.setOnClickListener(v -> confirmReset());
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(dp(48), dp(48));
        rlp.leftMargin = dp(8);
        row.addView(resetBtn, rlp);
        dock.addView(row, lpMatchWrap());
        updateDock();
    }

    /** 清掉保存的格子与分割比例，回到 2×2 空布局；不会杀正在运行的应用。 */
    private void confirmReset() {
        new android.app.AlertDialog.Builder(ctx)
                .setTitle("重置分屏布局")
                .setMessage("会清空格子里的应用、恢复 2×2 和均分比例。已打开的应用不会被关闭，只是从布局里移除。")
                .setNegativeButton("取消", null)
                .setPositiveButton("重置", (d, w) -> {
                    prefs.edit().remove(KEY_LAYOUT).apply();
                    rows = 2; cols = 2;
                    cells.clear();
                    for (int i = 0; i < 4; i++) cells.add(new GridCell(null));
                    resetCuts();
                    rebuildCells();
                    preview.setGrid(rows, cols, cells, colCuts, rowCuts);
                    saveLayout();
                    updateDock();
                    android.widget.Toast.makeText(ctx, "已重置为 2×2", android.widget.Toast.LENGTH_SHORT).show();
                }).show();
    }

    private void applyInsets() {
        root.setOnApplyWindowInsetsListener((v, ins) -> {
            int top = ins.getSystemWindowInsetTop();
            int bottom = ins.getSystemWindowInsetBottom();
            scroll.setPadding(0, top, 0, 0);
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) dock.getLayoutParams();
            lp.bottomMargin = dp(10) + Math.max(0, bottom);
            dock.setLayoutParams(lp);
            return ins;
        });
        root.requestApplyInsets();
    }

    private void restoreLayout() {
        String raw = prefs.getString(KEY_LAYOUT, "");
        if (raw == null || raw.length() == 0) {
            rebuildCells();
            resetCuts();
            return;
        }
        String[] lines = raw.split("\n");
        try {
            String[] rc = lines[0].split(",");
            rows = Math.max(1, Math.min(MAX, Integer.parseInt(rc[0].trim())));
            cols = Math.max(1, Math.min(MAX, Integer.parseInt(rc[1].trim())));
        } catch (Throwable ignored) {
            rows = 2;
            cols = 2;
        }
        resetCuts();
        int from = 1;
        for (int i = 1; i < lines.length; i++) {
            String v = lines[i].trim();
            if (v.startsWith("C:")) {
                colCuts = parseCuts(v.substring(2), cols);
                from = i + 1;
            } else if (v.startsWith("R:")) {
                rowCuts = parseCuts(v.substring(2), rows);
                from = i + 1;
            }
        }
        cells.clear();
        for (int i = from; i < lines.length; i++) {
            String v = lines[i].trim();
            AppInfo app = null;
            if (!v.isEmpty() && !"-".equals(v)) {
                try {
                    app = AppInfo.one(this, v);
                } catch (Throwable ignored) {
                }
            }
            cells.add(new GridCell(app));
        }
        while (cells.size() < rows * cols) cells.add(new GridCell(null));
        while (cells.size() > rows * cols) cells.remove(cells.size() - 1);
    }

    private float[] parseCuts(String raw, int count) {
        int n = Math.max(0, count - 1);
        float[] out = new float[n];
        if (n == 0) return out;
        String[] bits = raw.split(",");
        for (int i = 0; i < n; i++) {
            float def = (i + 1f) / count;
            try {
                out[i] = i < bits.length ? Float.parseFloat(bits[i].trim()) : def;
            } catch (Throwable t) {
                out[i] = def;
            }
        }
        return out;
    }

    private void rebuildCells() {
        while (cells.size() < rows * cols) cells.add(new GridCell(null));
        while (cells.size() > rows * cols) cells.remove(cells.size() - 1);
    }

    private void saveLayout() {
        StringBuilder b = new StringBuilder();
        b.append(rows).append(',').append(cols);
        b.append("\nC:");
        for (int i = 0; i < colCuts.length; i++) {
            if (i > 0) b.append(',');
            b.append(colCuts[i]);
        }
        b.append("\nR:");
        for (int i = 0; i < rowCuts.length; i++) {
            if (i > 0) b.append(',');
            b.append(rowCuts[i]);
        }
        for (GridCell c : cells) {
            b.append('\n').append(c.app == null ? "-" : c.app.pkg);
        }
        prefs.edit().putString(KEY_LAYOUT, b.toString()).apply();
    }

    private void afterGridChange() {
        rebuildCells();
        saveLayout();
        refreshGrid();
    }

    private void refreshGrid() {
        if (preview == null) return;
        preview.setGrid(rows, cols, cells, colCuts, rowCuts);
        if (rowValue != null) rowValue.setText(String.valueOf(rows));
        if (colValue != null) colValue.setText(String.valueOf(cols));
        int filled = filledCount();
        meta.setText(s(R.string.layout_meta).replace("%1$d", String.valueOf(rows))
                .replace("%2$d", String.valueOf(cols)).replace("%3$d", String.valueOf(filled)));

        rebuildRatioTools();
        updateFit();
        rebuildAssignments();
        updateDock();
    }

    private int filledCount() {
        int n = 0;
        for (GridCell c : cells) if (c.filled()) n++;
        return n;
    }

    private void updateFit() {
        if (fit == null) return;
        Rect area = usableArea();
        float density = getResources().getDisplayMetrics().density;
        float[] xs = axis(area.width(), cols, colCuts);
        float minW = area.width();
        for (int i = 0; i < cols; i++) minW = Math.min(minW, (xs[i + 1] - xs[i]) * area.width());
        int cellDp = Math.round(minW / density);
        int minDp = 220;
        if (cellDp < minDp) {
            fit.setText(s(R.string.layout_narrow).replace("%1$d", String.valueOf(cellDp)));
            fit.setTextColor(p.warn);
        } else {
            fit.setText(s(R.string.layout_ok).replace("%1$d", String.valueOf(cellDp)));
            fit.setTextColor(p.textSub);
        }
    }

    private void resetCuts() {
        float[] c = new float[Math.max(0, cols - 1)];
        float[] r = new float[Math.max(0, rows - 1)];
        for (int i = 0; i < c.length; i++) c[i] = (i + 1f) / cols;
        for (int i = 0; i < r.length; i++) r[i] = (i + 1f) / rows;
        colCuts = c;
        rowCuts = r;
    }

    private static float[] axis(int size, int count, float[] cuts) {
        float[] out = new float[count + 1];
        out[0] = 0f;
        out[count] = 1f;
        float prev = 0f;
        for (int i = 0; i < count - 1; i++) {
            float def = (i + 1f) / count;
            float v = i < cuts.length ? cuts[i] : def;
            v = Math.max(prev + 0.08f, Math.min(0.92f, Math.max(0.12f, v)));
            out[i + 1] = v;
            prev = v;
        }
        return out;
    }

    private void rebuildAssignments() {
        if (assignmentList == null) return;
        assignmentList.removeAllViews();
        boolean any = false;
        for (int i = 0; i < cells.size(); i++) {
            GridCell cell = cells.get(i);
            if (!cell.filled()) continue;
            any = true;
            LinearLayout row = Ui.row(ctx);
            row.setPadding(0, dp(7), 0, dp(7));

            TextView num = Ui.text(ctx, String.format(Locale.ROOT, "%02d", i + 1), 9f, p.chipText, true);
            num.setGravity(Gravity.CENTER);
            num.setBackground(Ui.bg(ctx, p.chipBg, 7));
            row.addView(num, new LinearLayout.LayoutParams(dp(26), dp(22)));

            ImageView icon = new ImageView(ctx);
            icon.setImageDrawable(cell.icon());
            row.addView(icon, new LinearLayout.LayoutParams(dp(26), dp(26)));

            LinearLayout names = Ui.col(ctx);
            names.setPadding(dp(8), 0, dp(6), 0);
            names.addView(Ui.text(ctx, cell.label(), 11.5f, p.text, true), lpMatchWrap());
            names.addView(Ui.text(ctx, cell.app.pkg, 8.5f, p.textSub, false), lpMatchWrap());
            row.addView(names, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView edit = Ui.text(ctx, "改", 9f, p.chipText, true);
            edit.setPadding(dp(8), dp(4), dp(8), dp(4));
            edit.setBackground(Ui.bg(ctx, p.chipBg, 7));
            row.addView(edit, Ui.wrap());

            final int index = i;
            row.setOnClickListener(v -> openPicker(index));
            names.setOnClickListener(v -> openPicker(index));
            edit.setOnClickListener(v -> openPicker(index));
            assignmentList.addView(row, lpMatchWrap());
            if (any) {
                View line = new View(ctx);
                line.setBackgroundColor(p.divider);
                assignmentList.addView(line, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(0.7f)));
            }
        }
        if (!any) {
            TextView empty = Ui.text(ctx, s(R.string.canvas_empty), 10.5f, p.textSub, false);
            empty.setPadding(0, dp(10), 0, dp(4));
            assignmentList.addView(empty, lpMatchWrap());
        }
    }

    private void updateDock() {
        if (startBtn == null) return;
        if (busy) {
            startBtn.setText(s(R.string.starting).replace("%1$d", String.valueOf(filledCount())));
            startBtn.setAlpha(0.7f);
            closeBtn.setEnabled(false);
            closeBtn.setAlpha(0.4f);
        } else {
            startBtn.setText(s(R.string.start));
            startBtn.setAlpha(1f);
            closeBtn.setEnabled(!opened.isEmpty());
            closeBtn.setAlpha(opened.isEmpty() ? 0.35f : 1f);
            if (opened.isEmpty()) dockStatus.setText(s(R.string.dock_hint));
            else dockStatus.setText(s(R.string.running).replace("%1$d", String.valueOf(opened.size())));
        }
    }

    private void loadApps() {
        worker.execute(() -> {
            List<AppInfo> loaded;
            try {
                loaded = AppInfo.load(MainActivity.this);
            } catch (Throwable t) {
                loaded = new ArrayList<>();
            }
            List<AppInfo> finalLoaded = loaded;
            runOnUiThread(() -> {
                apps.clear();
                apps.addAll(finalLoaded);
                appsLoading = false;
                countText.setText(s(R.string.apps_count).replace("%1$d", String.valueOf(apps.size())));
                rebuildAssignments();
            });
        });
    }

    private boolean installed(String pkg) {
        try {
            return getPackageManager().getPackageInfo(pkg, 0) != null;
        } catch (Throwable t) {
            return false;
        }
    }

    private void refreshShizuku() {
        if (shSub == null) return;
        boolean ready = Shell.ready();
        if (ready) {
            shSub.setText(s(R.string.shizuku_on));
            shSub.setTextColor(p.primary);
            if (bridgeLamp != null) bridgeLamp.setBackground(Ui.circle(ctx, p.primary));
            shBtn.setText(s(R.string.shizuku_retry));
        } else {
            shSub.setText(s(R.string.shizuku_off));
            shSub.setTextColor(p.textSub);
            if (bridgeLamp != null) bridgeLamp.setBackground(Ui.circle(ctx, p.warn));
            shBtn.setText(Shell.binderAlive() ? s(R.string.shizuku_btn) : s(R.string.shizuku_open));
        }
    }

    private void onBridgeClick() {
        if (Shell.ready()) {
            refreshShizuku();
            Toast.makeText(this, s(R.string.shizuku_on), Toast.LENGTH_SHORT).show();
            return;
        }
        if (Shell.binderAlive()) {
            Shell.request(this);
            return;
        }
        if (installed("moe.shizuku.privileged.api")) {
            Shell.openManager(this);
        } else {
            Toast.makeText(this, s(R.string.shizuku_missing), Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (shSub == null || shBtn == null) return;
        refreshShizuku();
    }

    private void launchWindows() {
        if (busy) {
            Toast.makeText(this, s(R.string.start_busy), Toast.LENGTH_SHORT).show();
            return;
        }
        if (!Shell.ready()) {
            Toast.makeText(this, s(R.string.start_no_shell), Toast.LENGTH_LONG).show();
            onBridgeClick();
            return;
        }
        int n = filledCount();
        if (n == 0) {
            Toast.makeText(this, s(R.string.start_none), Toast.LENGTH_SHORT).show();
            return;
        }
        final Rect area = usableArea();
        final int rr = rows, cc = cols;
        final List<GridCell> snapshot = new ArrayList<>(cells);
        busy = true;
        opened.clear();
        floating.clear();
        detachChrome();
        updateDock();
        dockStatus.setText(s(R.string.starting).replace("%1$d", String.valueOf(n)));

        worker.execute(() -> {
            StringBuilder errors = new StringBuilder();
            List<String> done = new ArrayList<>();
            int ok = 0, clamped = 0, skipped = 0;

            boolean ff = freeform();
            if (!ff) {
                Shell.run("settings put global enable_freeform_support 1");
                Shell.run("settings put global development_settings_enabled 1");
                Shell.run("settings put global force_resizable_activities 1");
                sleep(700);
                ff = freeform();
            }
            if (!ff) {
                String msg = s(R.string.freeform_off);
                runOnUiThread(() -> finishLayout(0, n, 0, 0, msg, done));
                return;
            }
            Shell.run("settings put global force_resizable_activities 1");

            int gap = dp(2);
            float[] cx = axis(area.width(), cc, colCuts);
            float[] cy = axis(area.height(), rr, rowCuts);
            for (int i = 0; i < snapshot.size(); i++) {
                GridCell cell = snapshot.get(i);
                if (cell == null || cell.app == null) continue;
                AppInfo app = cell.app;
                if (done.contains(app.pkg)) {
                    skipped++;
                    errors.append("\n重复：").append(app.label);
                    continue;
                }
                int r = i / cc, c = i % cc;
                int left = area.left + Math.round(cx[c] * area.width());
                int top = area.top + Math.round(cy[r] * area.height());
                int right = area.left + Math.round(cx[c + 1] * area.width())
                        - (c == cc - 1 ? 0 : gap);
                int bottom = area.top + Math.round(cy[r + 1] * area.height())
                        - (r == rr - 1 ? 0 : gap);

                Shell.run("am force-stop " + app.pkg);
                sleep(250);
                Shell.Out start = Shell.run("am start --user 0 --windowingMode 5 -n "
                        + app.component());
                if (!start.ok() && !start.text.contains("Starting:")) {
                    errors.append("\n").append(app.label).append("：")
                            .append(shortText(start.text));
                    continue;
                }
                int id = -1;
                for (int wait = 0; wait < 14; wait++) {
                    String stack = Shell.run("am stack list").text;
                    id = taskId(stack, app.pkg);
                    if (id >= 0) break;
                    sleep(400);
                }
                if (id < 0) {
                    errors.append("\n").append(app.label).append("：").append(s(R.string.task_not_found));
                    continue;
                }
                Shell.run("am task resizeable " + id + " 2");
                Rect target = new Rect(left, top, right, bottom);
                int[] actual = placeTask(id, target, area);
                if (actual == null) {
                    errors.append("\n").append(app.label).append("：")
                            .append(s(R.string.cmd_empty));
                    continue;
                }
                if (actual[2] - actual[0] > right - left + dp(8)
                        || actual[3] - actual[1] > bottom - top + dp(8)) {
                    clamped++;
                }
                tiled.put(app.pkg, new Rect(actual[0], actual[1], actual[2], actual[3]));
                floating.remove(app.pkg);
                ok++;
                done.add(app.pkg);
            }

            int finalOk = ok, finalClamped = clamped, finalSkipped = skipped;
            String err = errors.toString().trim();
            runOnUiThread(() -> finishLayout(finalOk, n, finalClamped, finalSkipped, err, done));
        });
    }

    /** 调整 task 到目标位置；系统若因最小尺寸撑开，就把它整体挪回屏幕内。 */
    private int[] placeTask(int id, Rect target, Rect area) {
        int[] actual = null;
        for (int attempt = 0; attempt < 3; attempt++) {
            Shell.run("am task resize " + id + " "
                    + target.left + " " + target.top + " " + target.right + " " + target.bottom);
            sleep(320);
            actual = taskBounds(Shell.run("am stack list").text, id);
            if (actual != null && Math.abs(actual[0] - target.left) <= dp(3)
                    && Math.abs(actual[1] - target.top) <= dp(3)) {
                break;
            }
        }
        if (actual == null) return null;

        int w = actual[2] - actual[0];
        int h = actual[3] - actual[1];
        if (actual[0] < area.left || actual[1] < area.top
                || actual[2] > area.right || actual[3] > area.bottom
                || w > area.width() || h > area.height()) {
            int left = Math.max(area.left, Math.min(target.left, area.right - w));
            int top = Math.max(area.top, Math.min(target.top, area.bottom - h));
            Rect fixed = new Rect(left, top, left + Math.min(w, area.width()),
                    top + Math.min(h, area.height()));
            Shell.run("am task resize " + id + " "
                    + fixed.left + " " + fixed.top + " " + fixed.right + " " + fixed.bottom);
            sleep(380);
            actual = taskBounds(Shell.run("am stack list").text, id);
        }
        return actual;
    }

    private void attachChrome() {
        detachChrome();
        if (opened.isEmpty()) return;
        if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(this)) {
            worker.execute(() -> {
                Shell.run("appops set " + getPackageName() + " SYSTEM_ALERT_WINDOW allow");
                sleep(500);
                runOnUiThread(() -> {
                    if (Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(this)) {
                        attachChromeNow();
                    } else if (!chromeHintShown) {
                        chromeHintShown = true;
                        Toast.makeText(this, s(R.string.overlay_need), Toast.LENGTH_LONG).show();
                        try {
                            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:" + getPackageName())));
                        } catch (Throwable ignored) {
                        }
                    }
                });
            });
            return;
        }
        attachChromeNow();
    }

    private void attachChromeNow() {
        final List<String> list = new ArrayList<>(opened);
        worker.execute(() -> {
            String stack = Shell.run("am stack list").text;
            final List<Object[]> found = new ArrayList<>();
            for (String pkg : list) {
                int id = taskId(stack, pkg);
                int[] b = id < 0 ? null : taskBounds(stack, id);
                if (b != null) found.add(new Object[]{pkg, id,
                        new Rect(b[0], b[1], b[2], b[3])});
            }
            runOnUiThread(() -> {
                detachChrome();
                if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(this)) return;
                for (Object[] item : found) {
                    try {
                        final String pkg = (String) item[0];
                        WindowChrome c = new WindowChrome(this, pkg,
                                (Integer) item[1], (Rect) item[2], worker, null,
                                () -> floating.put(pkg, true));
                        chromes.add(c);
                    } catch (Throwable ignored) {
                    }
                }
            });
        });
    }

    private void detachChrome() {
        for (WindowChrome c : chromes) c.detach();
        chromes.clear();
    }

    /** 横竖屏切换后不重新启动应用，只把已经开着的窗口重新摆进新屏幕。 */
    private void relayoutOpened() {
        if (opened.isEmpty()) return;
        if (busy) {
            if (relayoutTries < 8) {
                relayoutTries++;
                if (root != null) root.postDelayed(this::relayoutOpened, 1200);
            }
            return;
        }
        relayoutTries = 0;
        final Rect area = usableArea();
        final int rr = rows, cc = cols;
        final float[] cxs = colCuts == null ? new float[0] : colCuts.clone();
        final float[] rys = rowCuts == null ? new float[0] : rowCuts.clone();
        final List<String> list = new ArrayList<>(opened);
        final List<int[]> positions = new ArrayList<>();
        for (String pkg : list) {
            int cell = -1;
            for (int i = 0; i < cells.size(); i++) {
                GridCell g = cells.get(i);
                if (g != null && g.app != null && pkg.equals(g.app.pkg)) {
                    cell = i;
                    break;
                }
            }
            if (cell < 0) cell = positions.size();
            positions.add(new int[]{cell});
        }
        busy = true;
        updateDock();
        detachChrome();
        worker.execute(() -> {
            String stack = Shell.run("am stack list").text;
            float[] cx = axis(area.width(), cc, cxs);
            float[] cy = axis(area.height(), rr, rys);
            int gap = dp(2);
            for (int k = 0; k < list.size(); k++) {
                String pkg = list.get(k);
                int id = taskId(stack, pkg);
                if (id < 0) continue;
                int[] cur = taskBounds(stack, id);
                boolean isFloating = Boolean.TRUE.equals(floating.get(pkg));
                if (isFloating && cur != null) {
                    int w = Math.min(area.width(), cur[2] - cur[0]);
                    int h = Math.min(area.height(), cur[3] - cur[1]);
                    int left = Math.max(area.left,
                            Math.min(cur[0], area.right - w));
                    int top = Math.max(area.top,
                            Math.min(cur[1], area.bottom - h));
                    placeTask(id, new Rect(left, top, left + w, top + h), area);
                    continue;
                }
                int cell = positions.get(k)[0];
                int r = Math.min(rr - 1, Math.max(0, cell / cc));
                int c = Math.min(cc - 1, Math.max(0, cell % cc));
                int left = area.left + Math.round(cx[c] * area.width());
                int top = area.top + Math.round(cy[r] * area.height());
                int right = area.left + Math.round(cx[c + 1] * area.width())
                        - (c == cc - 1 ? 0 : gap);
                int bottom = area.top + Math.round(cy[r + 1] * area.height())
                        - (r == rr - 1 ? 0 : gap);
                Rect target = new Rect(left, top, right, bottom);
                int[] placed = placeTask(id, target, area);
                if (placed != null) {
                    tiled.put(pkg, new Rect(placed[0], placed[1], placed[2], placed[3]));
                }
            }
            runOnUiThread(() -> {
                busy = false;
                updateDock();
                attachChrome();
            });
        });
    }

    private void finishLayout(int ok, int total, int clamped, int skipped, String errors, List<String> done) {
        busy = false;
        opened.clear();
        opened.addAll(done);
        updateDock();
        if (ok == 0) {
            dockStatus.setText(s(R.string.err_prefix) + shortText(errors));
            Toast.makeText(this, s(R.string.start_partial)
                    .replace("%1$d", String.valueOf(ok))
                    .replace("%2$d", String.valueOf(total)), Toast.LENGTH_LONG).show();
            return;
        }
        attachChrome();
        String msg;
        if (ok < total) msg = s(R.string.start_partial)
                .replace("%1$d", String.valueOf(ok))
                .replace("%2$d", String.valueOf(total));
        else msg = s(R.string.started).replace("%1$d", String.valueOf(ok));
        if (clamped > 0) msg = msg + " · " + s(R.string.start_clamped)
                .replace("%1$d", String.valueOf(clamped));
        if (skipped > 0) msg = msg + " · 跳过重复 " + skipped;
        dockStatus.setText(msg);
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
    }

    private void onCloseAll() {
        if (busy) return;
        if (opened.isEmpty()) {
            Toast.makeText(this, s(R.string.closed), Toast.LENGTH_SHORT).show();
            return;
        }
        busy = true;
        detachChrome();
        floating.clear();
        updateDock();
        dockStatus.setText(s(R.string.closing));
        final List<String> list = new ArrayList<>(opened);
        worker.execute(() -> {
            for (String pkg : list) {
                Shell.run("am force-stop " + pkg);
                sleep(120);
            }
            runOnUiThread(() -> {
                opened.clear();
                busy = false;
                updateDock();
                dockStatus.setText(s(R.string.closed));
                Toast.makeText(this, s(R.string.closed), Toast.LENGTH_SHORT).show();
            });
        });
    }

    private boolean freeform() {
        String v = Shell.run("settings get global enable_freeform_support").text.trim();
        return "1".equals(v);
    }

    private int taskId(String stack, String pkg) {
        try {
            Pattern pat = Pattern.compile("taskId=(\\d+):\\s+" + Pattern.quote(pkg) + "/");
            Matcher m = pat.matcher(stack);
            int id = -1;
            while (m.find()) id = Math.max(id, Integer.parseInt(m.group(1)));
            return id;
        } catch (Throwable t) {
            return -1;
        }
    }

    private int[] taskBounds(String stack, int id) {
        try {
            Pattern pat = Pattern.compile("taskId=" + id
                    + ":.*?bounds=\\[(-?\\d+),(-?\\d+)\\]\\[(-?\\d+),(-?\\d+)\\]");
            Matcher m = pat.matcher(stack);
            if (m.find()) {
                return new int[]{Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)),
                        Integer.parseInt(m.group(3)), Integer.parseInt(m.group(4))};
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private Rect usableArea() {
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                WindowManager wm = getWindowManager();
                android.view.WindowMetrics metrics = wm.getCurrentWindowMetrics();
                Rect b = new Rect(metrics.getBounds());
                WindowInsets ins = metrics.getWindowInsets();
                android.graphics.Insets bars = ins.getInsets(
                        WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                return new Rect(b.left + bars.left, b.top + bars.top,
                        b.right - bars.right, b.bottom - bars.bottom);
            } catch (Throwable ignored) {
            }
        }
        Rect b = new Rect();
        getWindowManager().getDefaultDisplay().getRectSize(b);
        int top = dp(24), bottom = dp(48);
        if (getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE) {
            top = dp(24);
            bottom = dp(24);
        }
        return new Rect(0, top, b.width(), b.height() - bottom);
    }

    private void openPicker(int index) {
        if (index < 0 || index >= cells.size()) return;
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout sheet = Ui.col(ctx);
        sheet.setBackground(Ui.bg(ctx, p.surface, 24));
        sheet.setPadding(dp(16), dp(10), dp(16), dp(12));

        View handle = new View(ctx);
        handle.setBackground(Ui.bg(ctx, p.divider, 3));
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(dp(36), dp(4));
        hlp.gravity = Gravity.CENTER_HORIZONTAL;
        sheet.addView(handle, hlp);
        sheet.addView(Ui.spacer(ctx, 12));

        TextView title = Ui.text(ctx, s(R.string.apps_pick), 18f, p.text, true);
        sheet.addView(title, lpMatchWrap());
        TextView sub = Ui.text(ctx, s(R.string.picker_cell).replace("%1$d", String.valueOf(index + 1))
                + " · " + s(R.string.canvas_hint), 9.5f, p.textSub, false);
        sheet.addView(sub, lpMatchWrap());
        sheet.addView(Ui.spacer(ctx, 10));

        EditText search = new EditText(ctx);
        search.setHint(s(R.string.apps_search));
        search.setSingleLine(true);
        search.setTextSize(12f);
        search.setTextColor(p.text);
        search.setHintTextColor(p.textSub);
        search.setPadding(dp(12), dp(9), dp(12), dp(9));
        search.setBackground(Ui.bg(ctx, p.surfaceAlt, 12));
        sheet.addView(search, lpMatchWrap());
        sheet.addView(Ui.spacer(ctx, 8));

        if (cells.get(index).filled()) {
            TextView clear = Ui.text(ctx, s(R.string.apps_clear), 10.5f, p.danger, true);
            clear.setPadding(dp(2), dp(6), dp(2), dp(6));
            clear.setOnClickListener(v -> {
                cells.get(index).app = null;
                afterGridChange();
                d.dismiss();
            });
            sheet.addView(clear, Ui.wrap());
        }

        ListView list = new ListView(ctx);
        list.setDivider(null);
        list.setDividerHeight(0);
        list.setSelector(new ColorDrawable(Color.TRANSPARENT));
        sheet.addView(list, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(360)));

        AppAdapter adapter = new AppAdapter(new ArrayList<>(apps));
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, view, position, id) -> {
            AppInfo app = adapter.visible.get(position);
            cells.get(index).app = app;
            afterGridChange();
            d.dismiss();
        });
        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable e) {
                adapter.filter(e == null ? "" : e.toString());
            }
        });

        d.setContentView(sheet);
        Window win = d.getWindow();
        if (win != null) {
            win.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            win.setDimAmount(0.35f);
            win.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            win.setGravity(Gravity.BOTTOM);
            win.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        d.show();
        SpringStyle.animateDialog(d);
        if (win != null) {
            win.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
    }

    private final class AppAdapter extends BaseAdapter {
        final List<AppInfo> all;
        final List<AppInfo> visible = new ArrayList<>();

        AppAdapter(List<AppInfo> list) {
            all = list;
            visible.addAll(list);
        }

        void filter(String q) {
            visible.clear();
            String needle = q.trim().toLowerCase(Locale.ROOT);
            for (AppInfo a : all) {
                if (needle.length() == 0 || a.label.toLowerCase(Locale.ROOT).contains(needle)) {
                    visible.add(a);
                }
            }
            notifyDataSetChanged();
        }

        @Override
        public int getCount() {
            return visible.size();
        }

        @Override
        public AppInfo getItem(int position) {
            return visible.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convert, ViewGroup parent) {
            LinearLayout row;
            if (convert instanceof LinearLayout) {
                row = (LinearLayout) convert;
            } else {
                row = Ui.row(ctx);
                row.setPadding(dp(4), dp(7), dp(4), dp(7));
            }
            row.removeAllViews();
            AppInfo a = visible.get(position);

            ImageView icon = new ImageView(ctx);
            icon.setImageDrawable(a.icon);
            row.addView(icon, new LinearLayout.LayoutParams(dp(36), dp(36)));

            LinearLayout copy = Ui.col(ctx);
            copy.setPadding(dp(10), 0, dp(8), 0);
            copy.addView(Ui.text(ctx, a.label, 12f, p.text, true), lpMatchWrap());
            String pkg = a.pkg + (a.system ? " · " + s(R.string.apps_system) : "");
            copy.addView(Ui.text(ctx, pkg, 8.5f, p.textSub, false), lpMatchWrap());
            row.addView(copy, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView plus = Ui.text(ctx, "+", 16f, p.chipText, true);
            plus.setGravity(Gravity.CENTER);
            plus.setBackground(Ui.circle(ctx, p.chipBg));
            row.addView(plus, new LinearLayout.LayoutParams(dp(26), dp(26)));
            return row;
        }
    }

    private int dp(float v) {
        return Ui.dp(ctx, v);
    }

    private LinearLayout.LayoutParams lpMatchWrap() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private String shortText(String text) {
        if (text == null) return s(R.string.cmd_empty);
        String one = text.replace('\n', ' ').trim();
        if (one.length() > 90) one = one.substring(0, 90) + "…";
        return one;
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ignored) {
        }
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        handleOrientation(newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE);
    }

    /** 即使插件被自由窗口盖住、Activity 不在前台，也把 UI 和已开窗口切到新方向。 */
    private void handleOrientation(boolean land) {
        int target = land ? Configuration.ORIENTATION_LANDSCAPE
                : Configuration.ORIENTATION_PORTRAIT;
        if (target == builtOrientation || root == null) return;
        builtOrientation = target;
        detachChrome();
        adaptGridForOrientation(land);
        buildUi();
        refreshShizuku();
        if (countText != null) {
            countText.setText(s(R.string.apps_count).replace("%1$d",
                    String.valueOf(apps.size())));
        }
        root.postDelayed(this::relayoutOpened, 650);
    }

    /** 竖排两格进横屏自动变左右两格，反向同理；其它自定义网格保持原样。 */
    private void adaptGridForOrientation(boolean land) {
        if (land && cols == 1 && rows > 1) {
            int oldRows = rows;
            float[] oldCuts = rowCuts == null ? new float[0] : rowCuts.clone();
            rows = 1;
            cols = oldRows;
            colCuts = oldCuts;
            rowCuts = new float[0];
            saveLayout();
        } else if (!land && rows == 1 && cols > 1) {
            int oldCols = cols;
            float[] oldCuts = colCuts == null ? new float[0] : colCuts.clone();
            cols = 1;
            rows = oldCols;
            rowCuts = oldCuts;
            colCuts = new float[0];
            saveLayout();
        }
    }

    @Override
    protected void onDestroy() {
        if (root != null) root.removeCallbacks(orientationTick);
        detachChrome();
        super.onDestroy();
        try {
            Shizuku.removeBinderReceivedListener(binderListener);
            Shizuku.removeBinderDeadListener(deadListener);
        } catch (Throwable ignored) {
        }
        worker.shutdownNow();
    }
}
