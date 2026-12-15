package com.clearblue.svgstudio;

import android.app.Activity;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** SVG 工坊：图片打底、上层写 SVG、吸管取色、缩放预览、导出完整 SVG。 */
public class MainActivity extends Activity {
    private static final int REQ_IMAGE = 1001;
    private static final int REQ_SAVE_DOC = 2001;
    private static final int REQ_SVG = 3001;
    private static final String VECTOR_START = "<!-- vector-shape:start -->";
    private static final String VECTOR_END = "<!-- vector-shape:end -->";

    private Palette p;
    private ProjectStore store;
    private Project project;
    private Bitmap base;

    private LinearLayout root;
    private SvgCanvasView canvas;
    private EditText editor;
    private View editorCard;
    private View colorSwatch;
    private TextView projectNameView, infoView, zoomView, codeState, saveView, colorText, pickButton, pickBanner;
    private TextView undoBtn, redoBtn;
    private TextView editorTitle;
    private TextView vectorStatus, vectorFillBtn, vectorCurveBtn, vectorDeleteBtn;
    private LinearLayout vectorPanel;
    private LinearLayout vectorLayerStrip;
    private VectorPadView vectorPad;
    private VectorTrackView vectorTrack;
    private boolean binding;
    private boolean highlighting;
    private boolean pickMode;
    private boolean importing;
    private int color = 0xFF16B98C;

    private boolean vectorMode;
    private VectorScene vectorScene;
    private VectorShape vectorShape;
    private float vectorCrossX = 0, vectorCrossY = 0;
    private int vectorSelected = -1;
    private int vectorHandle = 0;
    private TextView vectorToggle;
    private TextView vectorLayerLabel;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private Runnable previewRun;
    private Runnable saveRun;
    private Runnable highlightRun;
    private String highlightedText;
    private final ArrayDeque<String> undo = new ArrayDeque<>();
    private final ArrayDeque<String> redo = new ArrayDeque<>();
    private final ArrayDeque<String> vectorUndo = new ArrayDeque<>();
    private final ArrayDeque<String> vectorRedo = new ArrayDeque<>();
    private String lastEditorText = "";
    private long lastUndoAt = 0;
    private File pendingExportFile;
    private Dialog projectDialog;

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(LocaleHelper.wrap(base));
    }

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        
        SpringStyle.install(this);
if (saved == null) LocaleHelper.applyIntent(this, getIntent());
        p = Palette.of(this);
        store = new ProjectStore(this);
        store.upgradeSampleIfNeeded();
        project = store.loadLastOrCreate();
        if (project != null) base = ImageUtil.loadFile(project.imagePath);
        applyWindow();
        buildUi();
        bindProject();
        if (!store.tutorialSeen()) {
            ui.postDelayed(new Runnable() {
                @Override public void run() { if (!isFinishing()) showTutorial(true); }
            }, 550);
        }
    }

    private void applyWindow() {
        Window w = getWindow();
        w.setStatusBarColor(p.bg);
        w.setNavigationBarColor(p.bg);
        try {
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                WindowInsetsController c = w.getInsetsController();
                if (c != null) {
                    int mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                            | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                    c.setSystemBarsAppearance(p.dark ? 0 : mask, mask);
                }
            } else {
                int flags = p.dark ? 0 : (View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                        | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
                w.getDecorView().setSystemUiVisibility(flags);
            }
        } catch (Throwable ignored) {}
    }

    private boolean landscape() {
        return getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
    }

    private void buildUi() {
        if (editor != null) captureEditor();
        root = Ui.col(this);
        root.setBackgroundColor(p.bg);
        int pad = Ui.dp(this, landscape() ? 8 : 10);
        root.setPadding(pad, pad, pad, pad);

        if (landscape()) buildLandscape();
        else buildPortrait();
        setContentView(root);
    }

    private void buildPortrait() {
        root.addView(buildHeader(false), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(Ui.spacer(this, 8));
        root.addView(buildPreviewCard(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.06f));
        root.addView(Ui.spacer(this, 8));
        root.addView(buildShapeControls(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(Ui.spacer(this, 6));
        root.addView(buildColorControls(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(Ui.spacer(this, 8));
        root.addView(buildEditorCard(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        root.addView(Ui.spacer(this, 5));
        root.addView(buildFooter(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void buildLandscape() {
        root.addView(buildHeader(true), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(Ui.spacer(this, 8));
        LinearLayout body = Ui.row(this);
        body.setGravity(Gravity.TOP);
        body.addView(buildPreviewCard(), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        body.addView(Ui.hspacer(this, 8));
        LinearLayout side = Ui.col(this);
        side.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 0.44f));
        side.addView(buildShapeControls(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        side.addView(Ui.spacer(this, 6));
        side.addView(buildColorControls(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        side.addView(Ui.spacer(this, 8));
        side.addView(buildEditorCard(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        side.addView(Ui.spacer(this, 5));
        side.addView(buildFooter(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        body.addView(side);
        root.addView(body, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
    }

    private LinearLayout buildHeader(boolean compact) {
        LinearLayout head = Ui.col(this);
        LinearLayout top = Ui.row(this);
        LinearLayout titleCol = Ui.col(this);
        if (!compact) {
            titleCol.addView(Ui.text(this, "SVG STUDIO · MINT", 9, p.primaryDeep, true));
        }
        titleCol.addView(Ui.text(this, L10n.t(this, "SVG 工坊", "SVG 工坊", "SVG Studio"),
                compact ? 20 : 24, p.text, true));
        if (!compact) {
            titleCol.addView(Ui.text(this, L10n.t(this, "图片打底 · 代码叠加 · 导出 SVG",
                    "圖片打底 · 程式疊加 · 匯出 SVG", "Image base · SVG layer · clean export"),
                    10, p.textSub, false));
        }
        top.addView(titleCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView lang = chip(langLabel());
        lang.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showLanguage(); }
        });
        top.addView(lang);
        top.addView(Ui.hspacer(this, 6));
        if (compact) {
            TextView compactSyntax = chip(L10n.t(this, "语法", "語法", "Syntax"));
            compactSyntax.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { openSyntaxGuide(); }
            });
            top.addView(compactSyntax);
            top.addView(Ui.hspacer(this, 6));
        }
        TextView tutorial = chip(L10n.t(this, "教程", "教學", "Guide"));
        tutorial.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showTutorial(false); }
        });
        top.addView(tutorial);
        top.addView(Ui.hspacer(this, 6));
        TextView export = Ui.button(this, p, L10n.t(this, "导出 SVG", "匯出 SVG", "Export"),
                p.primary, p.onPrimary, 12);
        export.setMinHeight(Ui.dp(this, compact ? 34 : 38));
        export.setPadding(Ui.dp(this, 12), Ui.dp(this, 7), Ui.dp(this, 12), Ui.dp(this, 7));
        export.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { askExportOptions(); }
        });
        top.addView(export);
        head.addView(top);

        LinearLayout second = Ui.row(this);
        if (!compact) {
            projectNameView = Ui.medium(this, "", 12, p.chipText);
            projectNameView.setMaxLines(1);
            projectNameView.setEllipsize(TextUtils.TruncateAt.END);
            projectNameView.setGravity(Gravity.CENTER_VERTICAL);
            projectNameView.setPadding(Ui.dp(this, 11), Ui.dp(this, 8), Ui.dp(this, 11), Ui.dp(this, 8));
            projectNameView.setBackground(Ui.strokeBg(this, p.surfaceAlt, 11, p.divider, 1));
            projectNameView.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { showProjects(); }
            });
            second.addView(projectNameView, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            second.addView(Ui.hspacer(this, 6));
            TextView projects = chip(L10n.t(this, "项目", "專案", "Projects"));
            projects.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { showProjects(); }
            });
            second.addView(projects);
            second.addView(Ui.hspacer(this, 6));
            TextView syntax = chip(L10n.t(this, "语法", "語法", "Syntax"));
            syntax.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { openSyntaxGuide(); }
            });
            second.addView(syntax);
            head.addView(Ui.spacer(this, 7));
            head.addView(second);
        } else {
            projectNameView = Ui.medium(this, "", 12, p.chipText);
            projectNameView.setSingleLine(true);
            projectNameView.setEllipsize(TextUtils.TruncateAt.END);
            projectNameView.setGravity(Gravity.CENTER_VERTICAL);
            projectNameView.setPadding(Ui.dp(this, 10), Ui.dp(this, 7), Ui.dp(this, 10), Ui.dp(this, 7));
            projectNameView.setBackground(Ui.strokeBg(this, p.surfaceAlt, 11, p.divider, 1));
            projectNameView.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { showProjects(); }
            });
            head.addView(Ui.spacer(this, 6));
            head.addView(projectNameView, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        return head;
    }

    private TextView chip(CharSequence s) {
        TextView t = Ui.chip(this, p, s, false);
        t.setMinHeight(Ui.dp(this, 32));
        t.setTextSize(11);
        return t;
    }

    private String langLabel() {
        String lang = LocaleHelper.language(this);
        if (LocaleHelper.EN.equals(lang)) return "EN";
        if (LocaleHelper.ZH_TW.equals(lang)) return "繁";
        return "简";
    }

    private FrameLayout buildPreviewCard() {
        FrameLayout frame = new FrameLayout(this);
        GradientDrawable bg = Ui.bg(this, p.canvas, 16);
        bg.setStroke(Ui.dp(this, 1), p.dark ? 0x3357DFB8 : 0xFFD3EAE3);
        frame.setBackground(bg);
        frame.setClipToOutline(true);

        canvas = new SvgCanvasView(this);
        canvas.setEmptyText(L10n.t(this, "先导入一张图片", "先匯入一張圖片", "Import an image first"));
        canvas.setContent(base, project == null ? "" : project.code);
        canvas.setOnColorPick(new SvgCanvasView.OnColorPick() {
            @Override public void onPick(int picked, float x, float y) {
                onPicked(picked, x, y);
            }
        });
        canvas.setVectorListener(new SvgCanvasView.OnVector() {
            @Override public void onAddPoint(float x, float y) {
                if (!vectorMode || vectorShape == null) return;
                pushVectorUndo();
                vectorShape.add(x, y);
                vectorSelected = vectorShape.size() - 1;
                vectorHandle = 0;
                vectorCrossX = x;
                vectorCrossY = y;
                refreshVector();
                scheduleSave();
            }
            @Override public void onSelectPoint(int index) {
                selectVectorPoint(index, 0);
            }
            @Override public void onMovePoint(int index, float x, float y) {
                if (!vectorMode || vectorShape == null) return;
                vectorShape.movePoint(index, x, y);
                vectorCrossX = x;
                vectorCrossY = y;
                refreshVector();
                scheduleSave();
            }
            @Override public void onSelectHandle(int index, int which) {
                selectVectorPoint(index, which);
            }
            @Override public void onMoveHandle(int index, int which, float x, float y) {
                if (!vectorMode || vectorShape == null) return;
                vectorShape.moveHandle(index, which, x, y);
                vectorCrossX = x;
                vectorCrossY = y;
                vectorHandle = which;
                refreshVector();
                scheduleSave();
            }
        });
        frame.addView(canvas, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        infoView = Ui.medium(this, "", 10, p.primaryDeep);
        infoView.setPadding(Ui.dp(this, 9), Ui.dp(this, 5), Ui.dp(this, 9), Ui.dp(this, 5));
        infoView.setBackground(Ui.bg(this, 0xE6F2FBF8, 11));
        FrameLayout.LayoutParams infoLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        infoLp.gravity = Gravity.TOP | Gravity.START;
        infoLp.setMargins(Ui.dp(this, 10), Ui.dp(this, 10), 0, 0);
        frame.addView(infoView, infoLp);

        pickBanner = Ui.medium(this, L10n.t(this, "取色模式 · 点底图任意位置（点此取消）",
                "取色模式 · 點底圖任意位置（點此取消）", "Eyedropper · tap the image (tap to cancel)"),
                10, p.onPrimary);
        pickBanner.setGravity(Gravity.CENTER);
        pickBanner.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6));
        pickBanner.setBackground(Ui.bg(this, p.primaryDeep, 12));
        pickBanner.setVisibility(View.GONE);
        pickBanner.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { setPickMode(false); }
        });
        FrameLayout.LayoutParams bannerLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bannerLp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        bannerLp.topMargin = Ui.dp(this, 10);
        frame.addView(pickBanner, bannerLp);

        LinearLayout zoomBar = Ui.row(this);
        zoomBar.setBackground(Ui.bg(this, p.surface, 12));
        zoomBar.setPadding(Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3));
        TextView minus = zoomButton("−");
        minus.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { canvas.zoomBy(1 / 1.25f); updateZoom(); }
        });
        zoomBar.addView(minus);
        zoomView = Ui.medium(this, "100%", 10, p.text);
        zoomView.setGravity(Gravity.CENTER);
        zoomView.setMinWidth(Ui.dp(this, 46));
        zoomBar.addView(zoomView);
        TextView plus = zoomButton("+");
        plus.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { canvas.zoomBy(1.25f); updateZoom(); }
        });
        zoomBar.addView(plus);
        TextView fit = zoomButton(L10n.t(this, "适配", "適合", "Fit"));
        fit.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { canvas.resetView(); updateZoom(); }
        });
        zoomBar.addView(fit);
        FrameLayout.LayoutParams zoomLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        zoomLp.gravity = Gravity.BOTTOM | Gravity.END;
        zoomLp.setMargins(0, 0, Ui.dp(this, 10), Ui.dp(this, 10));
        frame.addView(zoomBar, zoomLp);
        return frame;
    }

    private TextView zoomButton(String s) {
        TextView t = Ui.text(this, s, 12, p.text, true);
        t.setGravity(Gravity.CENTER);
        t.setMinWidth(Ui.dp(this, 30));
        t.setMinHeight(Ui.dp(this, 30));
        t.setPadding(Ui.dp(this, 4), Ui.dp(this, 2), Ui.dp(this, 4), Ui.dp(this, 2));
        return t;
    }

    private HorizontalScrollView buildShapeControls() {
        HorizontalScrollView h = new HorizontalScrollView(this);
        h.setHorizontalScrollBarEnabled(false);
        LinearLayout row = Ui.row(this);
        row.setPadding(0, 0, Ui.dp(this, 8), 0);
        vectorToggle = chip("◇ " + L10n.t(this, "矢量绘制", "向量繪製", "Vector draw"));
        vectorToggle.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { setVectorMode(!vectorMode); }
        });
        row.addView(vectorToggle);
        row.addView(Ui.hspacer(this, 8));
        row.addView(shapeChip(L10n.t(this, "＋ 圆形", "＋ 圓形", "＋ Circle"), "circle", "圆形"));
        row.addView(Ui.hspacer(this, 6));
        row.addView(shapeChip(L10n.t(this, "＋ 矩形", "＋ 矩形", "＋ Rect"), "rect", "矩形"));
        row.addView(Ui.hspacer(this, 6));
        row.addView(shapeChip(L10n.t(this, "＋ 线条", "＋ 線條", "＋ Line"), "line", "线条"));
        row.addView(Ui.hspacer(this, 6));
        row.addView(shapeChip(L10n.t(this, "＋ 文字", "＋ 文字", "＋ Text"), "text", "文字"));
        row.addView(Ui.hspacer(this, 6));
        row.addView(shapeChip(L10n.t(this, "＋ 曲线", "＋ 曲線", "＋ Curve"), "curve", "曲线"));
        row.addView(Ui.hspacer(this, 6));
        row.addView(shapeChip(L10n.t(this, "＋ 实心圆", "＋ 實心圓", "＋ Solid"), "solid", "实心圆"));
        row.addView(Ui.hspacer(this, 6));
        row.addView(shapeChip(L10n.t(this, "＋ 星形", "＋ 星形", "＋ Star"), "star", "星形"));
        row.addView(Ui.hspacer(this, 6));
        row.addView(shapeChip(L10n.t(this, "＋ 不规则", "＋ 不規則", "＋ Blob"), "blob", "不规则形状"));
        row.addView(Ui.hspacer(this, 6));
        row.addView(shapeChip(L10n.t(this, "＋ 半弯", "＋ 半彎", "＋ Arc side"), "half", "半弯形"));
        row.addView(Ui.hspacer(this, 10));
        undoBtn = chip("↶ " + L10n.t(this, "撤销", "復原", "Undo"));
        undoBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { doUndo(); }
        });
        row.addView(undoBtn);
        row.addView(Ui.hspacer(this, 6));
        redoBtn = chip("↷ " + L10n.t(this, "重做", "重做", "Redo"));
        redoBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { doRedo(); }
        });
        row.addView(redoBtn);
        h.addView(row);
        return h;
    }

    private TextView shapeChip(String label, final String kind, final String cnName) {
        TextView t = chip(label);
        t.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { insertShape(kind); }
        });
        return t;
    }

    private HorizontalScrollView buildColorControls() {
        HorizontalScrollView h = new HorizontalScrollView(this);
        h.setHorizontalScrollBarEnabled(false);
        LinearLayout row = Ui.row(this);
        colorSwatch = new View(this);
        colorSwatch.setBackground(Ui.circle(this, color));
        row.addView(colorSwatch, new LinearLayout.LayoutParams(Ui.dp(this, 26), Ui.dp(this, 26)));
        colorText = Ui.medium(this, colorHex(), 11, p.text);
        colorText.setPadding(Ui.dp(this, 7), 0, Ui.dp(this, 8), 0);
        row.addView(colorText);
        TextView manual = chip(L10n.t(this, "手动选色", "手動選色", "Palette"));
        manual.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showColorPicker(); }
        });
        row.addView(manual);
        row.addView(Ui.hspacer(this, 6));
        pickButton = chip(L10n.t(this, "吸管取色", "吸管取色", "Eyedropper"));
        pickButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { setPickMode(!pickMode); }
        });
        row.addView(pickButton);
        row.addView(Ui.hspacer(this, 8));
        TextView note = Ui.text(this, L10n.t(this, "先选色，再插入形状", "先選色，再插入形狀",
                "Pick color, then insert"), 9, p.textSub, false);
        row.addView(note);
        h.addView(row);
        return h;
    }

    private LinearLayout buildEditorCard() {
        LinearLayout card = Ui.col(this);
        editorCard = card;
        GradientDrawable bg = Ui.bg(this, p.surfaceAlt, 15);
        bg.setStroke(Ui.dp(this, 1), p.divider);
        card.setBackground(bg);
        card.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 7));

        LinearLayout top = Ui.row(this);
        editorTitle = Ui.medium(this, L10n.t(this, "SVG 代码", "SVG 程式碼", "SVG code"), 12, p.text);
        top.addView(editorTitle);
        top.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        codeState = Ui.medium(this, "", 10, p.primaryDeep);
        top.addView(codeState);
        card.addView(top);
        card.addView(Ui.spacer(this, 6));

        editor = new EditText(this);
        editor.setTextColor(p.text);
        editor.setHintTextColor(p.textSub);
        editor.setHint(L10n.t(this, "在这里写 SVG，例如 <circle cx=\"100\" cy=\"100\" r=\"60\"/>",
                "在這裡寫 SVG，例如 <circle cx=\"100\" cy=\"100\" r=\"60\"/>",
                "Write SVG here, e.g. <circle cx=\"100\" cy=\"100\" r=\"60\"/>"));
        editor.setTextSize(12);
        editor.setTypeface(Typeface.MONOSPACE);
        editor.setGravity(Gravity.TOP | Gravity.START);
        editor.setBackgroundColor(Color.TRANSPARENT);
        editor.setPadding(Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4));
        editor.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        editor.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        editor.setHorizontallyScrolling(false);
        editor.setLineSpacing(0, 1.18f);
        editor.setMinHeight(Ui.dp(this, 104));
        editor.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {
                if (binding || highlighting) return;
                String now = s.toString();
                long t = System.currentTimeMillis();
                if (now.length() > 0 && (t - lastUndoAt > 950)) {
                    undo.push(lastEditorText);
                    while (undo.size() > 60) undo.removeLast();
                    redo.clear();
                    lastUndoAt = t;
                }
                lastEditorText = now;
                if (project != null) {
                    project.code = now;
                    store.saveDraft(project, now);
                }
                scheduleHighlight();
                schedulePreview();
                scheduleSave();
            }
        });
        card.addView(editor, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        vectorPanel = buildVectorPanel();
        vectorPanel.setVisibility(View.GONE);
        card.addView(vectorPanel, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return card;
    }

    private LinearLayout buildVectorPanel() {
        LinearLayout panel = Ui.col(this);
        panel.setPadding(0, Ui.dp(this, 2), 0, 0);

        LinearLayout header = Ui.row(this);
        vectorStatus = Ui.text(this, "", 9, p.textSub, false);
        vectorStatus.setPadding(Ui.dp(this, 1), 0, Ui.dp(this, 4), Ui.dp(this, 4));
        header.addView(vectorStatus, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        vectorLayerLabel = Ui.medium(this, "", 9, p.primaryDeep);
        vectorLayerLabel.setPadding(Ui.dp(this, 5), 0, Ui.dp(this, 5), 0);
        header.addView(vectorLayerLabel);
        TextView close = chip(L10n.t(this, "退出", "退出", "Exit"));
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { setVectorMode(false); }
        });
        header.addView(close);
        panel.addView(header);

        vectorLayerStrip = Ui.row(this);
        HorizontalScrollView layerStripScroll = new HorizontalScrollView(this);
        layerStripScroll.setHorizontalScrollBarEnabled(false);
        layerStripScroll.addView(vectorLayerStrip);
        panel.addView(layerStripScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        panel.addView(Ui.spacer(this, 4));

        LinearLayout layerRow = Ui.row(this);
        TextView prevLayer = chip("◀ " + L10n.t(this, "上一图层", "上一圖層", "Prev layer"));
        prevLayer.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { previousVectorLayer(); }
        });
        layerRow.addView(prevLayer);
        layerRow.addView(Ui.hspacer(this, 5));
        TextView nextLayer = chip(L10n.t(this, "下一图层", "下一圖層", "Next layer") + " ▶");
        nextLayer.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { nextVectorLayer(); }
        });
        layerRow.addView(nextLayer);
        layerRow.addView(Ui.hspacer(this, 5));
        TextView upLayer = chip("↑ " + L10n.t(this, "上移", "上移", "Up"));
        upLayer.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { moveVectorLayer(-1); }
        });
        layerRow.addView(upLayer);
        layerRow.addView(Ui.hspacer(this, 5));
        TextView downLayer = chip("↓ " + L10n.t(this, "下移", "下移", "Down"));
        downLayer.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { moveVectorLayer(1); }
        });
        layerRow.addView(downLayer);
        layerRow.addView(Ui.hspacer(this, 5));
        TextView layerColor = chip("◐ " + L10n.t(this, "图层颜色", "圖層顏色", "Layer color"));
        layerColor.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showColorPicker(); }
        });
        layerRow.addView(layerColor);
        layerRow.addView(Ui.hspacer(this, 5));
        TextView newLayer = chip("＋ " + L10n.t(this, "新图层", "新圖層", "New layer"));
        newLayer.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { newVectorLayer(); }
        });
        layerRow.addView(newLayer);
        layerRow.addView(Ui.hspacer(this, 5));
        TextView done = chip(L10n.t(this, "完成本图层", "完成本圖層", "Finish layer"));
        done.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finishVectorLayer(); }
        });
        layerRow.addView(done);
        layerRow.addView(Ui.hspacer(this, 5));
        TextView delLayer = chip("－ " + L10n.t(this, "删图层", "刪圖層", "Delete layer"));
        delLayer.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { deleteVectorLayer(); }
        });
        layerRow.addView(delLayer);
        HorizontalScrollView layerScroll = new HorizontalScrollView(this);
        layerScroll.setHorizontalScrollBarEnabled(false);
        layerScroll.addView(layerRow);
        panel.addView(layerScroll);

        LinearLayout tools = Ui.row(this);
        vectorFillBtn = chip(L10n.t(this, "填充", "填充", "Fill"));
        vectorFillBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { toggleVectorFill(); }
        });
        tools.addView(vectorFillBtn);
        tools.addView(Ui.hspacer(this, 5));
        vectorCurveBtn = chip(L10n.t(this, "曲线", "曲線", "Curve"));
        vectorCurveBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { toggleVectorCurve(); }
        });
        tools.addView(vectorCurveBtn);
        tools.addView(Ui.hspacer(this, 5));
        TextView add = chip("＋ " + L10n.t(this, "落点", "落點", "Add point"));
        add.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { addVectorPointAtCross(); }
        });
        tools.addView(add);
        tools.addView(Ui.hspacer(this, 5));
        vectorDeleteBtn = chip(L10n.t(this, "删点", "刪點", "Delete"));
        vectorDeleteBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { deleteSelectedVectorPoint(); }
        });
        tools.addView(vectorDeleteBtn);
        HorizontalScrollView toolScroll = new HorizontalScrollView(this);
        toolScroll.setHorizontalScrollBarEnabled(false);
        toolScroll.addView(tools);
        panel.addView(toolScroll);

        vectorTrack = new VectorTrackView(this, color);
        vectorTrack.setListener(new VectorTrackView.Listener() {
            @Override public void onTrackScrub(float x, float y) {
                if (!vectorMode) return;
                vectorSelected = -1;
                vectorHandle = 0;
                vectorCrossX = x;
                vectorCrossY = y;
                refreshVector();
            }
            @Override public void onTrackInsert(int index, float x, float y) {
                if (!vectorMode || vectorShape == null) return;
                pushVectorUndo();
                vectorShape.addAt(index, x, y);
                vectorSelected = index;
                vectorHandle = 0;
                vectorCrossX = x;
                vectorCrossY = y;
                refreshVector();
                scheduleSave();
            }
            @Override public void onTrackAddStart() {
                addVectorPointAtEnd(true);
            }
            @Override public void onTrackAddEnd() {
                addVectorPointAtEnd(false);
            }
        });
        panel.addView(vectorTrack, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 56)));

        vectorPad = new VectorPadView(this, color);
        vectorPad.setListener(new VectorPadView.Listener() {
            @Override public void onPadSelect(int index) {
                selectVectorPoint(index, 0);
            }
            @Override public void onPadHandle(int index, int which) {
                selectVectorPoint(index, which);
            }
            @Override public void onPadMove(float x, float y) {
                if (vectorShape == null) return;
                if (vectorSelected >= 0 && vectorSelected < vectorShape.size()) {
                    if (vectorHandle == 1 || vectorHandle == 2) {
                        vectorShape.moveHandle(vectorSelected, vectorHandle, x, y);
                    } else {
                        vectorShape.movePoint(vectorSelected, x, y);
                    }
                    vectorCrossX = x;
                    vectorCrossY = y;
                } else {
                    vectorCrossX = x;
                    vectorCrossY = y;
                }
                refreshVector();
                vectorPad.setCrosshair(vectorCrossX, vectorCrossY);
            }
        });
        panel.addView(vectorPad, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return panel;
    }

    private void refreshVector() {
        int activeColor = activeVectorColor();
        if (canvas != null) {
            canvas.setVectorShape(vectorShape);
            canvas.setVectorScene(vectorScene);
            canvas.setVectorSelection(vectorSelected, vectorHandle);
            canvas.setCrosshair(vectorCrossX, vectorCrossY);
            canvas.setVectorColor(activeColor);
        }
        if (vectorPad != null) {
            vectorPad.setShape(vectorShape);
            vectorPad.setCrosshair(vectorCrossX, vectorCrossY);
            vectorPad.setSelected(vectorSelected);
            vectorPad.setVectorColor(activeColor);
        }
        if (vectorTrack != null) {
            if (project != null) vectorTrack.setDocSize(project.width, project.height);
            vectorTrack.setShape(vectorShape);
            vectorTrack.setSelected(vectorSelected);
            vectorTrack.setCrosshair(vectorCrossX, vectorCrossY);
            vectorTrack.setVectorColor(activeColor);
        }
        updateVectorControls();
    }

    private void setVectorMode(boolean on) {
        if (on) {
            if (base == null || project == null) {
                toast(L10n.t(this, "请先导入一张图片或导入 SVG", "請先匯入一張圖片或匯入 SVG",
                        "Import an image or SVG first"));
                return;
            }
            captureEditor();
            reloadVectorFromCode();
            if (vectorScene == null) vectorScene = VectorScene.fromJson(project.vector);
            vectorScene.ensure();
            vectorShape = vectorScene.current();
            vectorMode = true;
            vectorSelected = -1;
            vectorHandle = 0;
            vectorCrossX = project.width / 2f;
            vectorCrossY = project.height / 2f;
            if (canvas != null) canvas.setPickMode(false);
            pickMode = false;
            if (pickBanner != null) pickBanner.setVisibility(View.GONE);
            applyVectorModeUi();
            scheduleSave();
        } else {
            if (!vectorMode) return;
            // 先切状态并收起面板，再同步代码；即使代码生成/高亮抛异常，也不会卡在“关不掉”的状态。
            vectorMode = false;
            try {
                syncVectorCode();
            } catch (Throwable ignored) {
                toast(L10n.t(this, "矢量代码同步失败，已退出绘制", "向量程式碼同步失敗，已退出繪製",
                        "Code sync failed, vector mode closed"));
            }
            if (canvas != null) {
                canvas.setVectorMode(false);
                canvas.setVectorSelection(-1, 0);
            }
            if (editor != null) editor.setVisibility(View.VISIBLE);
            if (vectorPanel != null) vectorPanel.setVisibility(View.GONE);
            if (editorTitle != null) {
                editorTitle.setText(L10n.t(this, "SVG 代码", "SVG 程式碼", "SVG code"));
            }
            renderNow();
            scheduleSave();
        }
    }

    /** 从代码区重新读回矢量形状：用户在代码模式手动改过 path 后，切回绘制按新代码显示。 */
    private void reloadVectorFromCode() {
        if (project == null) return;
        // 直接取编辑器当前文本，避免自动保存或草稿时序导致读到旧的 project.code。
        String code = editor == null ? (project.code == null ? "" : project.code)
                : editor.getText().toString();
        project.code = code;
        VectorScene parsed = VectorCodeParser.parse(code);
        if (parsed == null) {
            // 没有可识别的矢量块时保留原草稿，但不要把用户代码覆盖掉。
            if (code.indexOf("vector-shape:start") >= 0 || code.indexOf("data-vector-layer") >= 0) {
                toast(L10n.t(this, "矢量块为空或格式不完整，已保留上次绘制",
                        "向量區塊為空或格式不完整，已保留上次繪製",
                        "Vector block is empty or incomplete; kept the last drawing"));
            }
            return;
        }
        parsed.ensure();
        int oldActive = vectorScene == null ? 0 : vectorScene.active;
        if (parsed.layers.size() == (vectorScene == null ? 0 : vectorScene.layers.size())) {
            parsed.active = Math.max(0, Math.min(parsed.layers.size() - 1, oldActive));
        }
        String next = parsed.toJson();
        boolean changed = vectorScene == null || !vectorScene.toJson().equals(next);
        if (changed && vectorScene != null) pushVectorUndo();
        // 无论 JSON 是否相等都用代码解析出的实例，确保显示一定来自当前代码。
        vectorScene = parsed;
        vectorShape = parsed.current();
        vectorSelected = -1;
        vectorHandle = 0;
        vectorCrossX = project.width / 2f;
        vectorCrossY = project.height / 2f;
        project.vector = next;
        try {
            store.saveDraftVector(project, next);
        } catch (Throwable ignored) {}
        if (changed) {
            toast(L10n.t(this, "已按当前代码刷新矢量", "已按目前程式碼重新整理向量",
                    "Vector refreshed from current code"));
        }
    }

    /** 进入矢量模式后的布局切换；横竖屏重建时也会调用。 */
    private void applyVectorModeUi() {
        if (vectorScene == null) vectorScene = VectorScene.fromJson(project == null ? "" : project.vector);
        if (vectorScene != null) {
            vectorScene.ensure();
            vectorShape = vectorScene.current();
        }
        if (editor != null) editor.setVisibility(View.GONE);
        if (vectorPanel != null) vectorPanel.setVisibility(View.VISIBLE);
        if (editorTitle != null) {
            editorTitle.setText(L10n.t(this, "矢量绘制", "向量繪製", "Vector draw"));
        }
        if (canvas != null) {
            canvas.setVectorMode(true);
            canvas.setVectorShape(vectorShape);
            canvas.setVectorScene(vectorScene);
            canvas.setVectorSelection(vectorSelected, vectorHandle);
            canvas.setCrosshair(vectorCrossX, vectorCrossY);
            canvas.setVectorColor(color);
        }
        if (vectorPad != null) {
            vectorPad.setDocSize(project.width, project.height);
            vectorPad.setShape(vectorShape);
            vectorPad.setSelected(vectorSelected);
            vectorPad.setCrosshair(vectorCrossX, vectorCrossY);
            vectorPad.setVectorColor(color);
        }
        if (vectorTrack != null) {
            vectorTrack.setDocSize(project.width, project.height);
            vectorTrack.setShape(vectorShape);
            vectorTrack.setSelected(vectorSelected);
            vectorTrack.setCrosshair(vectorCrossX, vectorCrossY);
            vectorTrack.setVectorColor(color);
        }
        updateVectorControls();
    }

    private void updateVectorControls() {
        if (vectorStatus == null) return;
        String status;
        if (vectorShape == null || vectorShape.isEmpty()) {
            status = L10n.t(this, "拖轨道选位，点预览或『落点』建第一个点",
                    "拖軌道選位，點預覽或『落點』建第一個點",
                    "Drag the track, then tap preview or Add point");
        } else if (vectorSelected >= 0 && vectorSelected < vectorShape.size()) {
            status = L10n.t(this, "已选点 ", "已選點 ", "Point ")
                    + (vectorSelected + 1) + " · "
                    + (vectorHandle == 0 ? L10n.t(this, "拖十字移动该点", "拖十字移動該點", "drag the cross to move")
                    : (vectorHandle == 1 ? L10n.t(this, "左侧控制点", "左側控制點", "left handle")
                    : L10n.t(this, "右侧控制点", "右側控制點", "right handle")));
        } else {
            status = L10n.t(this, "已有点 ", "已有點 ", "Points ") + vectorShape.size()
                    + " · " + L10n.t(this, "点选编辑 · 拖轨道空白插点", "點選編輯 · 拖軌道空白插點",
                    "tap to edit · drag empty rail to insert");
        }
        vectorStatus.setText(status);
        if (vectorLayerLabel != null && vectorScene != null) {
            vectorLayerLabel.setText(L10n.t(this, "图层 ", "圖層 ", "Layer ")
                    + (vectorScene.active + 1) + "/" + vectorScene.layers.size());
        }
        if (vectorFillBtn != null) {
            boolean canFill = vectorShape != null && vectorShape.size() >= 3;
            vectorFillBtn.setEnabled(canFill);
            vectorFillBtn.setAlpha(canFill ? 1f : 0.45f);
            vectorFillBtn.setText(vectorShape != null && vectorShape.filled
                    ? L10n.t(this, "填充：开", "填充：開", "Fill: on")
                    : L10n.t(this, "填充：关", "填充：關", "Fill: off"));
        }
        if (vectorCurveBtn != null) {
            boolean canCurve = vectorSelected >= 0 && vectorShape != null
                    && vectorSelected < vectorShape.size();
            vectorCurveBtn.setEnabled(canCurve);
            vectorCurveBtn.setAlpha(canCurve ? 1f : 0.45f);
            boolean on = canCurve && vectorShape.get(vectorSelected).curve;
            vectorCurveBtn.setText(on ? L10n.t(this, "曲线：开", "曲線：開", "Curve: on")
                    : L10n.t(this, "曲线：关", "曲線：關", "Curve: off"));
        }
        if (vectorDeleteBtn != null) {
            boolean canDelete = vectorSelected >= 0;
            vectorDeleteBtn.setEnabled(canDelete);
            vectorDeleteBtn.setAlpha(canDelete ? 1f : 0.45f);
        }
        if (vectorToggle != null) {
            vectorToggle.setText(vectorMode ? "◆ " + L10n.t(this, "矢量绘制中", "向量繪製中", "Vector on")
                    : "◇ " + L10n.t(this, "矢量绘制", "向量繪製", "Vector draw"));
        }
        refreshVectorLayerList();
    }

    private int activeVectorColor() {
        if (vectorShape != null && vectorShape.color != null
                && vectorShape.color.matches("#[0-9a-fA-F]{6}")) {
            try { return android.graphics.Color.parseColor(vectorShape.color); } catch (Throwable ignored) {}
        }
        return color;
    }

    /** 顶部图层条：所有图层同时显示，当前编辑层高亮，点一下即可切换。 */
    private void refreshVectorLayerList() {
        if (vectorLayerStrip == null) return;
        vectorLayerStrip.removeAllViews();
        if (vectorScene == null) return;
        vectorScene.ensure();
        for (int i = 0; i < vectorScene.layers.size(); i++) {
            final int index = i;
            VectorShape layer = vectorScene.layers.get(i);
            boolean active = i == vectorScene.active;
            LinearLayout item = Ui.row(this);
            item.setGravity(Gravity.CENTER_VERTICAL);
            item.setPadding(Ui.dp(this, 7), Ui.dp(this, 4), Ui.dp(this, 7), Ui.dp(this, 4));
            GradientDrawable bg = Ui.bg(this, active ? p.primary : p.chipBg, 10);
            if (!active) bg.setStroke(Ui.dp(this, 1), p.divider);
            item.setBackground(bg);
            View dot = new View(this);
            String hsl = layer == null ? "" : layer.colorOr(colorHex());
            int dotColor = color;
            try { dotColor = android.graphics.Color.parseColor(hsl); } catch (Throwable ignored) {}
            dot.setBackground(Ui.circle(this, dotColor));
            item.addView(dot, new LinearLayout.LayoutParams(Ui.dp(this, 10), Ui.dp(this, 10)));
            TextView label = Ui.medium(this, (i + 1) + " · "
                    + (layer == null ? 0 : layer.size()) + L10n.t(this, " 点", " 點", " pts")
                    + (active ? " · " + L10n.t(this, "编辑中", "編輯中", "editing") : ""),
                    10, active ? p.onPrimary : p.text);
            label.setPadding(Ui.dp(this, 5), 0, 0, 0);
            item.addView(label);
            item.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { selectVectorLayer(index); }
            });
            vectorLayerStrip.addView(item);
            vectorLayerStrip.addView(Ui.hspacer(this, 5));
        }
    }

    private void selectVectorLayer(int index) {
        if (!vectorMode || vectorScene == null) return;
        if (index < 0 || index >= vectorScene.layers.size() || index == vectorScene.active) return;
        vectorScene.active = index;
        switchVectorLayer();
    }

    private void moveVectorLayer(int delta) {
        if (!vectorMode || vectorScene == null) return;
        int to = vectorScene.active + delta;
        if (to < 0 || to >= vectorScene.layers.size()) {
            toast(L10n.t(this, "已经到最上/最下层", "已經到最上/最下層", "Already at the edge"));
            return;
        }
        pushVectorUndo();
        vectorScene.moveLayer(vectorScene.active, to);
        vectorShape = vectorScene.current();
        vectorSelected = -1;
        vectorHandle = 0;
        refreshVector();
        syncVectorCode();
        scheduleSave();
        toast(L10n.t(this, "图层顺序已更新", "圖層順序已更新", "Layer order updated"));
    }

    private void selectVectorPoint(int index, int handle) {
        if (!vectorMode || vectorShape == null || index < 0 || index >= vectorShape.size()) return;
        vectorSelected = index;
        vectorHandle = handle;
        VectorShape.Pt p = vectorShape.get(index);
        if (handle == 1) {
            vectorCrossX = p.inX();
            vectorCrossY = p.inY();
        } else if (handle == 2) {
            vectorCrossX = p.outX();
            vectorCrossY = p.outY();
        } else {
            vectorCrossX = p.x;
            vectorCrossY = p.y;
        }
        refreshVector();
    }

    private void newVectorLayer() {
        if (!vectorMode || vectorScene == null) return;
        if (vectorScene.current().isEmpty()) {
            toast(L10n.t(this, "当前图层还没有点", "目前圖層還沒有點", "This layer has no points yet"));
            return;
        }
        pushVectorUndo();
        vectorScene.addLayer();
        vectorShape = vectorScene.current();
        vectorSelected = -1;
        vectorHandle = 0;
        vectorCrossX = project.width / 2f;
        vectorCrossY = project.height / 2f;
        refreshVector();
        syncVectorCode();
        scheduleSave();
        toast(L10n.t(this, "已新建图层 ", "已新增圖層 ", "New layer ") + vectorScene.layers.size());
    }

    private void finishVectorLayer() {
        newVectorLayer();
    }

    private void previousVectorLayer() {
        if (!vectorMode || vectorScene == null || vectorScene.layers.size() <= 1) {
            toast(L10n.t(this, "还没有上一图层", "還沒有上一圖層", "No previous layer"));
            return;
        }
        vectorScene.previous();
        switchVectorLayer();
    }

    private void nextVectorLayer() {
        if (!vectorMode || vectorScene == null || vectorScene.layers.size() <= 1) {
            toast(L10n.t(this, "还没有下一图层", "還沒有下一圖層", "No next layer"));
            return;
        }
        vectorScene.next();
        switchVectorLayer();
    }

    private void switchVectorLayer() {
        vectorShape = vectorScene.current();
        vectorSelected = -1;
        vectorHandle = 0;
        vectorCrossX = project.width / 2f;
        vectorCrossY = project.height / 2f;
        refreshVector();
        scheduleSave();
    }

    private void toggleVectorFill() {
        if (vectorShape == null || vectorShape.size() < 3) {
            toast(L10n.t(this, "至少三个点才能填充", "至少三個點才能填充", "Need at least 3 points to fill"));
            return;
        }
        pushVectorUndo();
        vectorShape.filled = !vectorShape.filled;
        refreshVector();
        scheduleSave();
    }

    private void toggleVectorCurve() {
        if (vectorShape == null || vectorSelected < 0 || vectorSelected >= vectorShape.size()) {
            toast(L10n.t(this, "先点选一个点", "先點選一個點", "Select a point first"));
            return;
        }
        VectorShape.Pt p = vectorShape.get(vectorSelected);
        pushVectorUndo();
        vectorShape.setCurve(vectorSelected, !p.curve, project.width, project.height);
        vectorHandle = 0;
        refreshVector();
        scheduleSave();
    }

    private void pushVectorUndo() {
        if (vectorScene == null) return;
        vectorUndo.push(vectorScene.toJson());
        while (vectorUndo.size() > 40) vectorUndo.removeLast();
        vectorRedo.clear();
    }

    private void addVectorPointAtEnd(boolean atStart) {
        if (!vectorMode || vectorShape == null) return;
        float x, y;
        int index;
        if (vectorShape.size() == 0) {
            x = project.width / 2f + (atStart ? -extensionStep() : extensionStep());
            y = project.height / 2f;
            index = 0;
        } else if (atStart) {
            VectorShape.Pt first = vectorShape.get(0);
            VectorShape.Pt second = vectorShape.size() > 1 ? vectorShape.get(1) : null;
            float dx = second == null ? -1f : first.x - second.x;
            float dy = second == null ? 0f : first.y - second.y;
            if (Math.hypot(dx, dy) < 0.01f) { dx = -1f; dy = 0f; }
            x = first.x + normStepX(dx, dy);
            y = first.y + normStepY(dx, dy);
            index = 0;
        } else {
            VectorShape.Pt last = vectorShape.get(vectorShape.size() - 1);
            VectorShape.Pt prev = vectorShape.size() > 1 ? vectorShape.get(vectorShape.size() - 2) : null;
            float dx = prev == null ? 1f : last.x - prev.x;
            float dy = prev == null ? 0f : last.y - prev.y;
            if (Math.hypot(dx, dy) < 0.01f) { dx = 1f; dy = 0f; }
            x = last.x + normStepX(dx, dy);
            y = last.y + normStepY(dx, dy);
            index = vectorShape.size();
        }
        x = Math.max(0f, Math.min(project.width, x));
        y = Math.max(0f, Math.min(project.height, y));
        pushVectorUndo();
        vectorShape.addAt(index, x, y);
        vectorSelected = index;
        vectorHandle = 0;
        vectorCrossX = x;
        vectorCrossY = y;
        refreshVector();
        scheduleSave();
    }

    private float normStepX(float dx, float dy) {
        float len = (float) Math.hypot(dx, dy);
        if (len < 0.01f) return 0f;
        return dx / len * extensionStep();
    }

    private float normStepY(float dx, float dy) {
        float len = (float) Math.hypot(dx, dy);
        if (len < 0.01f) return 0f;
        return dy / len * extensionStep();
    }

    private float extensionStep() {
        if (project == null) return 60f;
        return Math.max(36f, Math.min(project.width, project.height) * 0.09f);
    }

    private void deleteVectorLayer() {
        if (!vectorMode || vectorScene == null) return;
        pushVectorUndo();
        boolean removed = vectorScene.removeActive();
        vectorShape = vectorScene.current();
        vectorSelected = -1;
        vectorHandle = 0;
        vectorCrossX = project.width / 2f;
        vectorCrossY = project.height / 2f;
        refreshVector();
        syncVectorCode();
        scheduleSave();
        toast(removed
                ? L10n.t(this, "已删除当前图层", "已刪除目前圖層", "Layer deleted")
                : L10n.t(this, "只剩一层，已清空当前图层", "只剩一層，已清空目前圖層", "Last layer cleared"));
    }

    private void addVectorPointAtCross() {
        if (!vectorMode || vectorShape == null) return;
        pushVectorUndo();
        vectorShape.add(vectorCrossX, vectorCrossY);
        vectorSelected = vectorShape.size() - 1;
        vectorHandle = 0;
        refreshVector();
        scheduleSave();
    }

    private void deleteSelectedVectorPoint() {
        if (vectorShape == null || vectorSelected < 0) return;
        pushVectorUndo();
        vectorShape.remove(vectorSelected);
        vectorSelected = -1;
        vectorHandle = 0;
        refreshVector();
        scheduleSave();
    }

    private void syncVectorCode() {
        if (editor == null || project == null) return;
        String base = stripVectorBlock(editor.getText().toString());
        StringBuilder shapes = new StringBuilder();
        if (vectorScene != null) {
            vectorScene.ensure();
            for (int i = 0; i < vectorScene.layers.size(); i++) {
                VectorShape layer = vectorScene.layers.get(i);
                if (shapes.length() > 0) shapes.append("\n\n");
                shapes.append("<g id=\"vector-layer-").append(i + 1)
                        .append("\" data-vector-layer=\"").append(i + 1)
                        .append("\" fill=\"").append(layer.colorOr(colorHex())).append("\">\n")
                        .append(layer.toSvg(project.width, project.height,
                                layer.colorOr(colorHex())))
                        .append("\n</g>");
            }
        }
        String combined = base.trim();
        if (shapes.length() > 0) {
            String block = VECTOR_START + "\n" + shapes + "\n" + VECTOR_END;
            combined = combined.length() == 0 ? block : combined + "\n" + block;
        }
        binding = true;
        editor.setText(combined);
        binding = false;
        project.code = combined;
        project.vector = vectorScene == null ? "" : vectorScene.toJson();
        store.saveDraft(project, combined);
        store.saveDraftVector(project, project.vector);
        highlightedText = null;
        highlightCode();
    }

    private String stripVectorBlock(String code) {
        if (code == null) return "";
        String result = code;
        while (true) {
            int a = result.indexOf(VECTOR_START);
            if (a < 0) break;
            int b = result.indexOf(VECTOR_END, a);
            if (b < 0) break;
            result = result.substring(0, a) + result.substring(b + VECTOR_END.length());
        }
        return result;
    }

    private LinearLayout buildFooter() {
        LinearLayout row = Ui.row(this);
        saveView = Ui.text(this, "", 9, p.textSub, false);
        row.addView(saveView, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView hint = Ui.text(this, L10n.t(this, "每次输入自动保存 · 可多项目切换",
                "每次輸入自動儲存 · 可多專案切換", "Autosaves as you type · multiple projects"),
                9, p.textSub, false);
        hint.setGravity(Gravity.END);
        row.addView(hint);
        return row;
    }

    private void bindProject() {
        if (project == null) return;
        if (project.code == null) project.code = "";
        vectorScene = VectorScene.fromJson(project.vector);
        vectorShape = vectorScene.current();
        vectorUndo.clear();
        vectorRedo.clear();
        vectorSelected = -1;
        vectorHandle = 0;
        if (projectNameView != null) projectNameView.setText((project.sample
                ? L10n.t(this, "示例 · ", "範例 · ", "Sample · ") : "")
                + project.name + "  ▾");
        if (infoView != null) infoView.setText(L10n.t(this, "底图 ", "底圖 ", "Base ")
                + project.width + " × " + project.height);
        if (editor != null) {
            binding = true;
            editor.setText(project.code);
            try { editor.setSelection(Math.min(editor.length(), 0)); } catch (Throwable ignored) {}
            binding = false;
        }
        lastEditorText = project.code;
        highlightedText = null;
        highlightCode();
        undo.clear();
        redo.clear();
        if (canvas != null) {
            canvas.setContent(base, project.code);
            canvas.setPickMode(false);
            canvas.setEmptyText(L10n.t(this, "先导入一张图片", "先匯入一張圖片", "Import an image first"));
            // 等这一轮布局结束再适配一次，保证导入后图片中心就在预览框中心。
            canvas.post(new Runnable() {
                @Override public void run() { if (canvas != null) { canvas.resetView(); updateZoom(); } }
            });
        }
        pickMode = false;
        if (pickBanner != null) pickBanner.setVisibility(View.GONE);
        if (pickButton != null) stylePickButton();
        updateZoom();
        renderNow();
        if (vectorMode) applyVectorModeUi();
        saveView.setText(L10n.t(this, "已自动保存", "已自動儲存", "Saved automatically"));
    }

    private void updateProjectLabels() {
        if (projectNameView != null && project != null) {
            projectNameView.setText((project.sample ? L10n.t(this, "示例 · ", "範例 · ", "Sample · ") : "")
                    + project.name + "  ▾");
        }
        if (infoView != null && project != null) {
            infoView.setText(L10n.t(this, "底图 ", "底圖 ", "Base ")
                    + project.width + " × " + project.height);
        }
    }

    private void updateZoom() {
        if (zoomView != null && canvas != null) zoomView.setText(canvas.zoomPercent() + "%");
    }

    private void schedulePreview() {
        if (previewRun != null) ui.removeCallbacks(previewRun);
        previewRun = new Runnable() {
            @Override public void run() { renderNow(); }
        };
        ui.postDelayed(previewRun, 320);
    }

    private void renderNow() {
        if (canvas == null || editor == null) return;
        String code = editor.getText().toString();
        boolean ok;
        if (code.trim().length() == 0) {
            ok = canvas.setSvg("");
            codeState.setText(L10n.t(this, "空白画布", "空白畫布", "Empty canvas"));
            codeState.setTextColor(p.textSub);
        } else {
            ok = canvas.setSvg(code);
            if (ok) {
                codeState.setText(L10n.t(this, "语法正常", "語法正常", "Valid"));
                codeState.setTextColor(p.primaryDeep);
            } else {
                codeState.setText(L10n.t(this, "语法错误 · 预览停在上一版", "語法錯誤 · 預覽停在上一版",
                        "Syntax error · preview kept"));
                codeState.setTextColor(p.danger);
            }
        }
        styleEditor(ok);
        updateZoom();
    }

    private void styleEditor(boolean ok) {
        if (editorCard == null) return;
        GradientDrawable bg = Ui.bg(this, p.surfaceAlt, 15);
        bg.setStroke(Ui.dp(this, 1), ok ? p.divider : p.danger);
        editorCard.setBackground(bg);
    }

    private static class CodeColorSpan extends ForegroundColorSpan {
        CodeColorSpan(int color) { super(color); }
    }

    private static class CodeStyleSpan extends StyleSpan {
        CodeStyleSpan(int style) { super(style); }
    }

    private void scheduleHighlight() {
        if (editor == null) return;
        if (highlightRun != null) ui.removeCallbacks(highlightRun);
        highlightRun = new Runnable() {
            @Override public void run() {
                if (editor == null) return;
                if (editor.getText().toString().equals(highlightedText)) return;
                highlightCode();
            }
        };
        ui.postDelayed(highlightRun, 90);
    }

    /**
     * 给 SVG 代码分词上色：标签、属性名、属性值、注释、实体各有颜色。
     * 只添加颜色 Span，不改字符、不移动光标，输入法仍可正常联想与退格。
     */
    private void highlightCode() {
        if (editor == null || binding) return;
        Editable e = editor.getText();
        if (e == null) return;
        String src = e.toString();
        highlightedText = src;

        int tag = p.primaryDeep;
        int attr = p.dark ? 0xFFF3C36B : 0xFFB46612;
        int value = p.dark ? 0xFF86DDF5 : 0xFF14758F;
        int comment = p.textSub;
        int punct = p.textSub;
        int entity = p.dark ? 0xFFE0B0FF : 0xFF7A3FA0;

        highlighting = true;
        try {
            for (Object o : e.getSpans(0, e.length(), CodeColorSpan.class)) e.removeSpan(o);
            for (Object o : e.getSpans(0, e.length(), CodeStyleSpan.class)) e.removeSpan(o);

            int n = src.length();
            int i = 0;
            while (i < n) {
                char c = src.charAt(i);
                if (c == '<' && src.startsWith("<!--", i)) {
                    int end = src.indexOf("-->", i + 4);
                    end = end < 0 ? n : end + 3;
                    addColor(e, i, end, comment);
                    addStyle(e, i, end, Typeface.ITALIC);
                    i = end;
                    continue;
                }
                if (c == '<') {
                    int tagStart = i;
                    int j = i + 1;
                    addColor(e, tagStart, Math.min(n, tagStart + 1), punct);
                    if (j < n && (src.charAt(j) == '/' || src.charAt(j) == '?'
                            || src.charAt(j) == '!')) {
                        addColor(e, j, j + 1, punct);
                        j++;
                    }
                    int nameStart = j;
                    while (j < n && isXmlNameChar(src.charAt(j))) j++;
                    if (j > nameStart) {
                        addColor(e, nameStart, j, tag);
                        addStyle(e, nameStart, j, Typeface.BOLD);
                    }

                    while (j < n) {
                        char d = src.charAt(j);
                        if (d == '>') {
                            addColor(e, j, j + 1, punct);
                            j++;
                            break;
                        }
                        if (d == '/' || d == '=') {
                            addColor(e, j, j + 1, punct);
                            j++;
                            continue;
                        }
                        if (Character.isWhitespace(d)) {
                            j++;
                            continue;
                        }
                        if (d == '"' || d == '\'') {
                            int end = src.indexOf(d, j + 1);
                            end = end < 0 ? n : end + 1;
                            addColor(e, j, end, value);
                            j = end;
                            continue;
                        }
                        int attrStart = j;
                        while (j < n && !isAttrDelimiter(src.charAt(j))) j++;
                        if (j == attrStart) {
                            j++;
                            continue;
                        }
                        addColor(e, attrStart, j, attr);
                        while (j < n && Character.isWhitespace(src.charAt(j))) j++;
                        if (j < n && src.charAt(j) == '=') {
                            addColor(e, j, j + 1, punct);
                            j++;
                            while (j < n && Character.isWhitespace(src.charAt(j))) j++;
                            if (j < n && (src.charAt(j) == '"' || src.charAt(j) == '\'')) {
                                int quote = src.charAt(j);
                                int end = src.indexOf(quote, j + 1);
                                end = end < 0 ? n : end + 1;
                                addColor(e, j, end, value);
                                j = end;
                            } else {
                                int vs = j;
                                while (j < n && !Character.isWhitespace(src.charAt(j))
                                        && src.charAt(j) != '>' && src.charAt(j) != '/') j++;
                                if (j > vs) addColor(e, vs, j, value);
                            }
                        }
                    }
                    i = j;
                    continue;
                }
                if (c == '&') {
                    int semi = src.indexOf(';', i + 1);
                    if (semi > i && semi - i <= 12) {
                        addColor(e, i, semi + 1, entity);
                        i = semi + 1;
                        continue;
                    }
                }
                i++;
            }
        } catch (Throwable ignored) {
            // 极端畸形代码不应该影响编辑；下一次输入会重新上色。
        } finally {
            highlighting = false;
        }
    }

    private void addColor(Editable e, int start, int end, int color) {
        if (start < 0 || end > e.length() || start >= end) return;
        e.setSpan(new CodeColorSpan(color), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    private void addStyle(Editable e, int start, int end, int style) {
        if (start < 0 || end > e.length() || start >= end) return;
        e.setSpan(new CodeStyleSpan(style), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    private static boolean isXmlNameChar(char c) {
        return Character.isLetterOrDigit(c) || c == ':' || c == '_' || c == '-'
                || c == '.' || c == '\u00B7';
    }

    private static boolean isAttrDelimiter(char c) {
        return Character.isWhitespace(c) || c == '=' || c == '>' || c == '/'
                || c == '"' || c == '\'' || c == '<';
    }

    private void scheduleSave() {
        if (saveRun != null) ui.removeCallbacks(saveRun);
        saveRun = new Runnable() {
            @Override public void run() { saveNow(); }
        };
        ui.postDelayed(saveRun, 650);
    }

    private void captureEditor() {
        if (editor != null && project != null) project.code = editor.getText().toString();
    }

    private void saveNow() {
        if (project == null) return;
        if (vectorMode) {
            try {
                syncVectorCode();
            } catch (Throwable ignored) {
            }
        }
        captureEditor();
        project.vector = vectorScene == null ? "" : vectorScene.toJson();
        store.save(project);
        store.setLast(project.id);
        if (saveView != null) {
            String time = new SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(new Date());
            saveView.setText(L10n.t(this, "已自动保存 ", "已自動儲存 ", "Saved ") + time);
        }
    }

    private void openProject(Project next) {
        if (next == null) return;
        saveNow();
        Project loaded = store.load(next.id);
        project = loaded != null ? loaded : next;
        store.setLast(project.id);
        base = ImageUtil.loadFile(project.imagePath);
        bindProject();
    }

    private void newProjectFlow() {
        saveNow();
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("image/*");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivityForResult(i, REQ_IMAGE);
        } catch (Throwable t) {
            toast(L10n.t(this, "没有找到图片选择器", "找不到圖片選擇器", "No image picker found"));
        }
    }

    private void importSvgFlow() {
        saveNow();
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"image/svg+xml", "text/xml", "text/plain", "application/xml"});
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivityForResult(i, REQ_SVG);
        } catch (Throwable t) {
            toast(L10n.t(this, "没有找到文件选择器", "找不到檔案選擇器", "No file picker found"));
        }
    }

    private String readText(Uri uri) {
        try {
            java.io.InputStream in = getContentResolver().openInputStream(uri);
            if (in == null) return null;
            BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) {
                sb.append(line).append('\n');
                if (sb.length() > 12000000) break;
            }
            r.close();
            return sb.toString();
        } catch (Throwable t) {
            return null;
        }
    }

    private String svgName(Uri uri) {
        String name = uri == null ? null : uri.getLastPathSegment();
        if (name == null || name.trim().length() == 0) {
            name = L10n.t(this, "导入的 SVG", "匯入的 SVG", "Imported SVG");
        }
        int slash = name.lastIndexOf('/');
        if (slash >= 0) name = name.substring(slash + 1);
        if (name.length() > 44) name = name.substring(0, 44);
        return name;
    }

    private int[] svgSize(String text) {
        int w = 0, h = 0;
        try {
            Matcher vb = Pattern.compile("viewBox\\s*=\\s*[\"']([^\"']+)[\"']",
                    Pattern.CASE_INSENSITIVE).matcher(text);
            if (vb.find()) {
                String[] parts = vb.group(1).trim().split("\\s*,\\s*|\\s+");
                if (parts.length >= 4) {
                    w = Math.round(Float.parseFloat(parts[2]));
                    h = Math.round(Float.parseFloat(parts[3]));
                }
            }
            if (w <= 0 || h <= 0) {
                Matcher mw = Pattern.compile("<svg[^>]*\\swidth\\s*=\\s*[\"']([0-9.]+)",
                        Pattern.CASE_INSENSITIVE).matcher(text);
                Matcher mh = Pattern.compile("<svg[^>]*\\sheight\\s*=\\s*[\"']([0-9.]+)",
                        Pattern.CASE_INSENSITIVE).matcher(text);
                if (mw.find()) w = Math.round(Float.parseFloat(mw.group(1)));
                if (mh.find()) h = Math.round(Float.parseFloat(mh.group(1)));
            }
        } catch (Throwable ignored) {}
        if (w <= 0 || h <= 0) { w = 1200; h = 1200; }
        w = Math.max(120, Math.min(4400, w));
        h = Math.max(120, Math.min(4400, h));
        return new int[]{w, h};
    }

    @Override
    protected void onActivityResult(int req, int result, Intent data) {
        super.onActivityResult(req, result, data);
        if (req == REQ_IMAGE) {
            if (result != RESULT_OK || data == null || data.getData() == null) return;
            final Uri uri = data.getData();
            if (importing) return;
            importing = true;
            if (saveView != null) saveView.setText(L10n.t(this, "正在导入图片…", "正在匯入圖片…", "Importing image…"));
            new Thread(new Runnable() {
                @Override public void run() {
                    final ImageUtil.Loaded loaded = ImageUtil.load(MainActivity.this, uri);
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            importing = false;
                            if (loaded == null || loaded.bitmap == null) {
                                toast(L10n.t(MainActivity.this, "图片读取失败，换一张试试",
                                        "圖片讀取失敗，換一張試試", "Could not read this image"));
                                if (saveView != null) saveView.setText("");
                                return;
                            }
                            String fallback = L10n.t(MainActivity.this, "项目 ", "專案 ", "Project ")
                                    + (store.all().size() + 1);
                            String name = loaded.name;
                            if (name == null || name.trim().length() == 0) name = fallback;
                            if (name.length() > 44) name = name.substring(0, 44);
                            Project made = store.createImported(name, loaded.bitmap, name);
                            loaded.bitmap.recycle();
                            if (made == null) {
                                toast(L10n.t(MainActivity.this, "保存底图失败，可能是存储空间不足",
                                        "儲存底圖失敗，可能是儲存空間不足", "Could not save the image"));
                                return;
                            }
                            project = made;
                            store.setLast(made.id);
                            base = ImageUtil.loadFile(project.imagePath);
                            bindProject();
                            toast(L10n.t(MainActivity.this, "已导入，开始写下第一条 SVG",
                                    "已匯入，開始寫下第一條 SVG", "Imported. Write your first SVG."));
                        }
                    });
                }
            }, "svg-import").start();
        } else if (req == REQ_SVG) {
            if (result != RESULT_OK || data == null || data.getData() == null) return;
            final Uri uri = data.getData();
            if (saveView != null) saveView.setText(L10n.t(this, "正在导入 SVG…", "正在匯入 SVG…", "Importing SVG…"));
            new Thread(new Runnable() {
                @Override public void run() {
                    final String text = readText(uri);
                    final int[] size = svgSize(text == null ? "" : text);
                    final String name0 = svgName(uri);
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            if (text == null || text.trim().length() == 0) {
                                toast(L10n.t(MainActivity.this, "这个 SVG 文件读不出来",
                                        "這個 SVG 檔案讀不出來", "Could not read this SVG"));
                                if (saveView != null) saveView.setText("");
                                return;
                            }
                            String body = SvgUtil.body(text).trim();
                            if (body.length() == 0) {
                                toast(L10n.t(MainActivity.this, "文件里没有可用的 SVG 内容",
                                        "檔案裡沒有可用的 SVG 內容", "No SVG content in this file"));
                                return;
                            }
                            Project made = store.createBlank(name0, size[0], size[1]);
                            if (made == null) {
                                toast(L10n.t(MainActivity.this, "创建透明画布失败",
                                        "建立透明畫布失敗", "Could not create canvas"));
                                return;
                            }
                            made.code = body;
                            made.vector = "";
                            store.save(made);
                            project = made;
                            store.setLast(made.id);
                            base = ImageUtil.loadFile(made.imagePath);
                            vectorScene = new VectorScene();
                            vectorShape = vectorScene.current();
                            vectorMode = false;
                            bindProject();
                            toast(L10n.t(MainActivity.this, "已导入 SVG，可继续编辑",
                                    "已匯入 SVG，可繼續編輯", "SVG imported; ready to edit"));
                        }
                    });
                }
            }, "svg-file-import").start();
        } else if (req == REQ_SAVE_DOC) {
            if (result == RESULT_OK && data != null && data.getData() != null && pendingExportFile != null) {
                try {
                    java.io.InputStream in = getContentResolver().openInputStream(data.getData());
                    java.io.OutputStream out = getContentResolver().openOutputStream(data.getData());
                    byte[] buf = new byte[8192];
                    int n;
                    while (in != null && (n = in.read(buf)) > 0) out.write(buf, 0, n);
                    if (in != null) in.close();
                    if (out != null) { out.flush(); out.close(); }
                    toast(L10n.t(this, "已保存到所选位置", "已儲存到所選位置", "Saved to the chosen folder"));
                } catch (Throwable t) {
                    toast(L10n.t(this, "保存失败", "儲存失敗", "Save failed"));
                }
            }
        }
    }

    private void showColorPicker() {
        ColorPickerDialog d = new ColorPickerDialog(this, p, color, new ColorPickerDialog.OnColor() {
            @Override public void onColor(int c) {
                setCurrentColor(c);
            }
            @Override public void onPickFromBase() {
                setPickMode(true);
            }
        });
        d.show();
        SpringStyle.animateDialog(d);
        Window w = d.getWindow();
        if (w != null) {
            int sh = getResources().getDisplayMetrics().heightPixels;
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    Math.min(Ui.dp(this, 640), (int) (sh * 0.9f)));
            w.getDecorView().setPadding(Ui.dp(this, 12), Ui.dp(this, 12),
                    Ui.dp(this, 12), Ui.dp(this, 12));
        }
    }

    private void setDialogWidth(Dialog d, int maxDp) {
        Window w = d.getWindow();
        if (w == null) return;
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        w.getDecorView().setPadding(Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12));
    }

    private void setCurrentColor(int c) {
        color = c;
        if (colorSwatch != null) colorSwatch.setBackground(Ui.circle(this, color));
        if (colorText != null) colorText.setText(colorHex());
        if (vectorMode) {
            if (vectorScene != null) {
                pushVectorUndo();
                vectorScene.ensure();
                vectorScene.current().color = colorHex();
                refreshVector();
                syncVectorCode();
                scheduleSave();
            } else {
                refreshVector();
            }
        }
    }

    private String colorHex() {
        return String.format(Locale.US, "#%06X", 0xFFFFFF & color);
    }

    private void setPickMode(boolean on) {
        if (on && vectorMode) setVectorMode(false);
        pickMode = on;
        if (canvas != null) canvas.setPickMode(on);
        if (pickBanner != null) pickBanner.setVisibility(on ? View.VISIBLE : View.GONE);
        stylePickButton();
        if (on) toast(L10n.t(this, "点底图上要取色的位置", "點底圖上要取色的位置", "Tap the image to pick a color"));
    }

    private void stylePickButton() {
        if (pickButton == null) return;
        pickButton.setText(pickMode ? L10n.t(this, "取消吸管", "取消吸管", "Cancel picker")
                : L10n.t(this, "吸管取色", "吸管取色", "Eyedropper"));
        pickButton.setTextColor(pickMode ? p.onPrimary : p.chipText);
        pickButton.setBackground(Ui.bg(this, pickMode ? p.primary : p.chipBg, 12));
    }

    private void onPicked(int picked, float x, float y) {
        setCurrentColor(picked);
        setPickMode(false);
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("color", colorHex()));
        } catch (Throwable ignored) {}
        toast(L10n.t(this, "已吸取 ", "已吸取 ", "Picked ") + colorHex()
                + " · " + L10n.t(this, "已复制", "已複製", "copied"));
    }

    private void insertShape(String kind) {
        if (editor == null || project == null) return;
        if (vectorMode) setVectorMode(false);
        String hex = colorHex();
        int w = project.width, h = project.height;
        String snippet;
        if ("circle".equals(kind)) {
            int r = Math.max(12, Math.min(w, h) / 6);
            snippet = "\n<circle cx=\"" + (w / 2) + "\" cy=\"" + (h / 2) + "\" r=\"" + r
                    + "\" fill=\"" + hex + "\"/>\n";
        } else if ("rect".equals(kind)) {
            int rw = Math.round(w * 0.58f), rh = Math.round(h * 0.24f);
            snippet = "\n<rect x=\"" + ((w - rw) / 2) + "\" y=\"" + Math.round(h * 0.62f)
                    + "\" width=\"" + rw + "\" height=\"" + rh + "\" rx=\"" + Math.round(rh * 0.28f)
                    + "\" fill=\"" + hex + "\" opacity=\"0.82\"/>\n";
        } else if ("line".equals(kind)) {
            snippet = "\n<line x1=\"" + Math.round(w * 0.18f) + "\" y1=\"" + Math.round(h * 0.7f)
                    + "\" x2=\"" + Math.round(w * 0.82f) + "\" y2=\"" + Math.round(h * 0.7f)
                    + "\" stroke=\"" + hex + "\" stroke-width=\"" + Math.max(2, Math.min(w, h) / 90)
                    + "\" stroke-linecap=\"round\"/>\n";
        } else if ("curve".equals(kind)) {
            int sw = Math.max(3, Math.min(w, h) / 70);
            snippet = "\n<path d=\"M " + Math.round(w * 0.14f) + " " + Math.round(h * 0.68f)
                    + " Q " + Math.round(w * 0.50f) + " " + Math.round(h * 0.22f)
                    + " " + Math.round(w * 0.86f) + " " + Math.round(h * 0.62f)
                    + "\" fill=\"none\" stroke=\"" + hex + "\" stroke-width=\"" + sw
                    + "\" stroke-linecap=\"round\"/>\n";
        } else if ("solid".equals(kind)) {
            int r = Math.max(18, Math.min(w, h) / 7);
            int sw = Math.max(2, Math.min(w, h) / 110);
            snippet = "\n<circle cx=\"" + (w / 2) + "\" cy=\"" + (h / 2) + "\" r=\"" + r
                    + "\" fill=\"none\" stroke=\"" + hex + "\" stroke-width=\"" + sw + "\"/>\n"
                    + "<circle cx=\"" + (w / 2) + "\" cy=\"" + (h / 2) + "\" r=\"" + Math.round(r * 0.60f)
                    + "\" fill=\"" + hex + "\"/>\n";
        } else if ("star".equals(kind)) {
            int cx = w / 2, cy = Math.round(h * 0.52f);
            int outer = Math.max(24, Math.min(w, h) / 3);
            int inner = Math.round(outer * 0.43f);
            StringBuilder pts = new StringBuilder();
            for (int i = 0; i < 10; i++) {
                double a = Math.toRadians(-90 + i * 36);
                int rr = i % 2 == 0 ? outer : inner;
                int px = cx + (int) Math.round(Math.cos(a) * rr);
                int py = cy + (int) Math.round(Math.sin(a) * rr);
                if (i > 0) pts.append(' ');
                pts.append(px).append(',').append(py);
            }
            snippet = "\n<polygon points=\"" + pts + "\" fill=\"" + hex + "\"/>\n";
        } else if ("blob".equals(kind)) {
            int ax = Math.round(w * 0.30f), ay = Math.round(h * 0.34f);
            int bx = Math.round(w * 0.62f), by = Math.round(h * 0.28f);
            int cx = Math.round(w * 0.82f), cy = Math.round(h * 0.56f);
            int dx = Math.round(w * 0.66f), dy = Math.round(h * 0.74f);
            int ex = Math.round(w * 0.30f), ey = Math.round(h * 0.80f);
            int fx = Math.round(w * 0.18f), fy = Math.round(h * 0.58f);
            snippet = "\n<path d=\"M " + ax + " " + ay
                    + " C " + Math.round(w * 0.14f) + " " + Math.round(h * 0.12f)
                    + " " + Math.round(w * 0.49f) + " " + Math.round(h * 0.10f)
                    + " " + bx + " " + by
                    + " C " + Math.round(w * 0.86f) + " " + Math.round(h * 0.20f)
                    + " " + Math.round(w * 0.93f) + " " + Math.round(h * 0.48f)
                    + " " + cx + " " + cy
                    + " C " + Math.round(w * 0.78f) + " " + Math.round(h * 0.88f)
                    + " " + Math.round(w * 0.40f) + " " + Math.round(h * 0.90f)
                    + " " + dx + " " + dy
                    + " C " + Math.round(w * 0.18f) + " " + Math.round(h * 0.84f)
                    + " " + Math.round(w * 0.13f) + " " + Math.round(h * 0.70f)
                    + " " + fx + " " + fy
                    + " C " + Math.round(w * 0.16f) + " " + Math.round(h * 0.48f)
                    + " " + Math.round(w * 0.22f) + " " + Math.round(h * 0.39f)
                    + " " + ax + " " + ay + " Z\" fill=\"" + hex + "\" opacity=\"0.92\"/>\n";
        } else if ("half".equals(kind)) {
            int left = Math.round(w * 0.22f), right = Math.round(w * 0.78f);
            int top = Math.round(h * 0.26f), bottom = Math.round(h * 0.76f);
            snippet = "\n<path d=\"M " + left + " " + bottom
                    + " L " + left + " " + Math.round(h * 0.46f)
                    + " Q " + (w / 2) + " " + top + " " + right + " " + Math.round(h * 0.46f)
                    + " L " + right + " " + bottom + " Z\" fill=\"" + hex + "\"/>\n";
        } else {
            String text = L10n.t(this, "文字", "文字", "Text");
            snippet = "\n<text x=\"" + (w / 2) + "\" y=\"" + Math.round(h * 0.86f)
                    + "\" font-size=\"" + Math.max(20, Math.min(w, h) / 13)
                    + "\" text-anchor=\"middle\" fill=\"" + hex + "\">" + text + "</text>\n";
        }
        int start = Math.max(0, editor.getSelectionStart());
        int end = Math.max(start, editor.getSelectionEnd());
        editor.getText().replace(Math.min(start, end), Math.max(start, end), snippet);
        editor.setSelection(Math.min(editor.length(), start + snippet.length()));
        renderNow();
        scheduleSave();
        String name = L10n.t(this, "圆形", "圓形", "circle");
        if ("rect".equals(kind)) name = L10n.t(this, "矩形", "矩形", "rectangle");
        if ("line".equals(kind)) name = L10n.t(this, "线条", "線條", "line");
        if ("text".equals(kind)) name = L10n.t(this, "文字", "文字", "text");
        if ("curve".equals(kind)) name = L10n.t(this, "曲线", "曲線", "curve");
        if ("solid".equals(kind)) name = L10n.t(this, "实心圆", "實心圓", "solid circle");
        if ("star".equals(kind)) name = L10n.t(this, "星形", "星形", "star");
        if ("blob".equals(kind)) name = L10n.t(this, "不规则形状", "不規則形狀", "blob");
        if ("half".equals(kind)) name = L10n.t(this, "半弯形", "半彎形", "arc-side shape");
        toast(L10n.t(this, "已插入", "已插入", "Inserted ") + name
                + L10n.t(this, "，改数字就能移动", "，改數字就能移動", ". Change numbers to move it."));
    }

    private void restoreVectorSnapshot(String snap) {
        vectorScene = VectorScene.fromJson(snap);
        vectorScene.ensure();
        vectorShape = vectorScene.current();
        vectorSelected = -1;
        vectorHandle = 0;
        if (project != null) {
            vectorCrossX = project.width / 2f;
            vectorCrossY = project.height / 2f;
        }
        refreshVector();
        scheduleSave();
    }

    private void doUndo() {
        if (vectorMode) {
            if (vectorUndo.isEmpty()) {
                toast(L10n.t(this, "没有可撤销的矢量步骤", "沒有可復原的向量步驟", "No vector step to undo"));
                return;
            }
            vectorRedo.push(vectorScene.toJson());
            restoreVectorSnapshot(vectorUndo.pop());
            toast(L10n.t(this, "已撤销矢量步骤", "已復原向量步驟", "Vector step undone"));
            return;
        }
        if (undo.isEmpty()) {
            toast(L10n.t(this, "没有可撤销的步骤", "沒有可復原的步驟", "Nothing to undo"));
            return;
        }
        String current = editor.getText().toString();
        redo.push(current);
        String prev = undo.pop();
        binding = true;
        editor.setText(prev);
        binding = false;
        editor.setSelection(editor.length());
        project.code = prev;
        lastEditorText = prev;
        highlightedText = null;
        highlightCode();
        lastUndoAt = System.currentTimeMillis();
        renderNow();
        scheduleSave();
    }

    private void doRedo() {
        if (vectorMode) {
            if (vectorRedo.isEmpty()) {
                toast(L10n.t(this, "没有可重做的矢量步骤", "沒有可重做的向量步驟", "No vector step to redo"));
                return;
            }
            vectorUndo.push(vectorScene.toJson());
            restoreVectorSnapshot(vectorRedo.pop());
            toast(L10n.t(this, "已重做矢量步骤", "已重做向量步驟", "Vector step redone"));
            return;
        }
        if (redo.isEmpty()) {
            toast(L10n.t(this, "没有可重做的步骤", "沒有可重做的步驟", "Nothing to redo"));
            return;
        }
        String current = editor.getText().toString();
        undo.push(current);
        String next = redo.pop();
        binding = true;
        editor.setText(next);
        binding = false;
        editor.setSelection(editor.length());
        project.code = next;
        lastEditorText = next;
        highlightedText = null;
        highlightCode();
        lastUndoAt = System.currentTimeMillis();
        renderNow();
        scheduleSave();
    }

    private String exportCodeChecked() {
        if (project == null) return null;
        captureEditor();
        String code = project.code == null ? "" : project.code;
        if (!SvgUtil.valid(code, project.width, project.height)) {
            codeState.setText(L10n.t(this, "先修好语法错误再导出", "先修好語法錯誤再匯出",
                    "Fix the syntax error first"));
            codeState.setTextColor(p.danger);
            toast(L10n.t(this, "SVG 代码有错误，导出已取消", "SVG 程式碼有錯誤，匯出已取消",
                    "SVG has a syntax error; export cancelled"));
            return null;
        }
        return code;
    }

    /** 导出前让用户选择是否把原图一起嵌进 SVG。 */
    private void askExportOptions() {
        if (project == null || base == null) return;
        if (exportCodeChecked() == null) return;
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        d.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        d.getWindow().setDimAmount(0.45f);
        LinearLayout card = Ui.col(this);
        card.setPadding(Ui.dp(this, 18), Ui.dp(this, 16), Ui.dp(this, 18), Ui.dp(this, 16));
        GradientDrawable bg = Ui.bg(this, p.surface, 20);
        bg.setStroke(Ui.dp(this, 1), p.divider);
        card.setBackground(bg);
        card.addView(Ui.text(this, L10n.t(this, "导出 SVG", "匯出 SVG", "Export SVG"),
                18, p.text, true));
        card.addView(Ui.spacer(this, 6));
        card.addView(Ui.text(this, L10n.t(this,
                "带原图：底图会嵌进文件，换设备打开也完整；不带原图：只导出矢量，背景透明。",
                "帶原圖：底圖會嵌進檔案，換裝置開啟也完整；不帶原圖：只匯出向量，背景透明。",
                "With image: the base is embedded, so it opens complete anywhere. Without: vector only, transparent."),
                12, p.textSub, false));
        card.addView(Ui.spacer(this, 14));
        TextView withBase = Ui.button(this, p, L10n.t(this, "带原图导出", "帶原圖匯出", "Export with image"),
                p.primary, p.onPrimary, 13);
        withBase.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { d.dismiss(); exportSvg(true); }
        });
        card.addView(withBase);
        card.addView(Ui.spacer(this, 8));
        TextView noBase = Ui.button(this, p, L10n.t(this, "不带原图导出（透明底）",
                "不帶原圖匯出（透明底）", "Export without image (transparent)"),
                p.chipBg, p.chipText, 13);
        noBase.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { d.dismiss(); exportSvg(false); }
        });
        card.addView(noBase);
        card.addView(Ui.spacer(this, 8));
        TextView cancel = Ui.text(this, L10n.t(this, "取消", "取消", "Cancel"), 12, p.textSub, false);
        cancel.setGravity(Gravity.CENTER);
        cancel.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 4));
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { d.dismiss(); }
        });
        card.addView(cancel);
        d.setContentView(card);
        d.show();
        SpringStyle.animateDialog(d);
        setDialogWidth(d, 420);
    }

    private void exportSvg(final boolean includeBase) {
        if (project == null || base == null) return;
        final String code = exportCodeChecked();
        if (code == null) return;
        if (saveView != null) saveView.setText(includeBase
                ? L10n.t(this, "正在打包底图与 SVG…", "正在打包底圖與 SVG…", "Packaging image + SVG…")
                : L10n.t(this, "正在导出纯矢量 SVG…", "正在匯出純向量 SVG…", "Exporting vector-only SVG…"));
        final Bitmap b = base;
        new Thread(new Runnable() {
            @Override public void run() {
                File dir = new File(getFilesDir(), "exports");
                if (!dir.exists() && !dir.mkdirs()) {
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            if (saveView != null) saveView.setText("");
                            toast(L10n.t(MainActivity.this, "无法创建导出目录，内部存储可能已满",
                                    "無法建立匯出目錄，內部儲存可能已滿", "Cannot create export folder; internal storage may be full"));
                        }
                    });
                    return;
                }
                String n = SvgUtil.safeName(project.name) + "-" + System.currentTimeMillis() + ".svg";
                final File out = new File(dir, n);
                String text = includeBase
                        ? SvgUtil.export(code, b, project.width, project.height)
                        : SvgUtil.wrap(code, project.width, project.height);
                try {
                    byte[] bytes = text.getBytes("UTF-8");
                    // 先算清要写多少、还剩多少，避免写到一半才发现空间不够。
                    android.os.StatFs st = new android.os.StatFs(dir.getAbsolutePath());
                    long free = st.getAvailableBytes();
                    if (free < bytes.length + 1024 * 1024L) {
                        final long needMb = (bytes.length + 1024 * 1024L) / (1024 * 1024L);
                        final long freeMb = free / (1024 * 1024L);
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                if (saveView != null) saveView.setText("");
                                toast(L10n.t(MainActivity.this,
                                        "空间不足：这次要写约 " + needMb + " MB，现在只剩 " + freeMb + " MB",
                                        "空間不足：這次要寫約 " + needMb + " MB，現在只剩 " + freeMb + " MB",
                                        "Not enough space: needs about " + needMb + " MB, only " + freeMb + " MB free"));
                            }
                        });
                        return;
                    }
                    FileOutputStream fos = new FileOutputStream(out);
                    fos.write(bytes);
                    fos.flush();
                    fos.close();
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            pendingExportFile = out;
                            if (saveView != null) saveView.setText(L10n.t(MainActivity.this, "已导出 ",
                                    "已匯出 ", "Exported ") + out.length() / 1024 + " KB");
                            showExportDialog(out, includeBase);
                        }
                    });
                } catch (Throwable t) {
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            if (saveView != null) saveView.setText("");
                            toast(L10n.t(MainActivity.this, "导出失败，存储空间可能不足",
                                    "匯出失敗，儲存空間可能不足", "Export failed; storage may be full"));
                        }
                    });
                }
            }
        }, "svg-export").start();
    }

    private void showExportDialog(File f, boolean includeBase) {
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        d.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        d.getWindow().setDimAmount(0.45f);
        LinearLayout card = Ui.col(this);
        card.setPadding(Ui.dp(this, 18), Ui.dp(this, 16), Ui.dp(this, 18), Ui.dp(this, 16));
        GradientDrawable bg = Ui.bg(this, p.surface, 20);
        bg.setStroke(Ui.dp(this, 1), p.divider);
        card.setBackground(bg);
        card.addView(Ui.text(this, L10n.t(this, "导出完成", "匯出完成", "Export ready"), 18, p.text, true));
        card.addView(Ui.spacer(this, 6));
        card.addView(Ui.text(this, L10n.t(this,
                includeBase
                        ? "底图已经嵌进 SVG 里，换一台设备打开也不会缺图。"
                        : "这次导出不含原图，背景是透明的，适合继续叠加或做图标。",
                includeBase
                        ? "底圖已經嵌進 SVG 裡，換一台裝置開啟也不會缺圖。"
                        : "這次匯出不含原圖，背景是透明的，適合繼續疊加或做圖示。",
                includeBase
                        ? "The image is embedded inside the SVG, so it opens complete anywhere."
                        : "This export has no image; the background is transparent, ready for further use."),
                12, p.textSub, false));
        card.addView(Ui.spacer(this, 6));
        card.addView(Ui.medium(this, f.getName() + "\n" + (f.length() / 1024) + " KB", 11, p.primaryDeep));
        card.addView(Ui.spacer(this, 14));
        TextView share = Ui.button(this, p, L10n.t(this, "分享 SVG", "分享 SVG", "Share SVG"),
                p.primary, p.onPrimary, 13);
        share.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { shareExport(false); d.dismiss(); }
        });
        card.addView(share);
        card.addView(Ui.spacer(this, 8));
        TextView open = Ui.button(this, p, L10n.t(this, "用其他应用打开", "用其他應用開啟", "Open with another app"),
                p.chipBg, p.chipText, 13);
        open.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { shareExport(true); d.dismiss(); }
        });
        card.addView(open);
        card.addView(Ui.spacer(this, 8));
        TextView save = Ui.button(this, p, L10n.t(this, "保存到文件", "儲存到檔案", "Save to a file"),
                p.surfaceAlt, p.text, 13);
        save.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { saveExportToDocument(); d.dismiss(); }
        });
        card.addView(save);
        card.addView(Ui.spacer(this, 8));
        TextView cancel = Ui.text(this, L10n.t(this, "取消", "取消", "Cancel"), 12, p.textSub, false);
        cancel.setGravity(Gravity.CENTER);
        cancel.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 4));
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { d.dismiss(); }
        });
        card.addView(cancel);
        d.setContentView(card);
        d.show();
        SpringStyle.animateDialog(d);
        setDialogWidth(d, 420);
    }

    private void shareExport(boolean view) {
        if (pendingExportFile == null || !pendingExportFile.isFile()) return;
        Uri uri = SvgFileProvider.uriFor(pendingExportFile);
        Intent intent = new Intent(view ? Intent.ACTION_VIEW : Intent.ACTION_SEND);
        intent.setType("image/svg+xml");
        if (view) intent.setDataAndType(uri, "image/svg+xml");
        else intent.putExtra(Intent.EXTRA_STREAM, uri);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        intent.setClipData(ClipData.newRawUri("SVG", uri));
        String title = L10n.t(this, "打开 SVG", "開啟 SVG", "Open SVG");
        try {
            startActivity(Intent.createChooser(intent, title));
        } catch (Throwable t) {
            try {
                Intent send = new Intent(Intent.ACTION_SEND);
                send.setType("image/svg+xml");
                send.putExtra(Intent.EXTRA_STREAM, uri);
                send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                send.setClipData(ClipData.newRawUri("SVG", uri));
                startActivity(Intent.createChooser(send, title));
            } catch (Throwable t2) {
                toast(L10n.t(this, "没有可用的分享应用", "沒有可用的分享應用", "No app can open this file"));
            }
        }
    }

    private void saveExportToDocument() {
        if (pendingExportFile == null) return;
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("image/svg+xml");
        i.putExtra(Intent.EXTRA_TITLE, pendingExportFile.getName());
        try { startActivityForResult(i, REQ_SAVE_DOC); }
        catch (Throwable t) { toast(L10n.t(this, "没有可用的文件保存器", "沒有可用的檔案儲存器", "No file picker")); }
    }

    private void openSyntaxGuide() {
        captureEditor();
        if (project != null && project.code != null) store.saveDraft(project, project.code);
        try {
            startActivity(new Intent(this, SvgGuideActivity.class));
        } catch (Throwable t) {
            toast(L10n.t(this, "语法手册打不开", "語法手冊打不開", "Could not open the syntax guide"));
        }
    }

    private void showProjects() {
        if (projectDialog != null && projectDialog.isShowing()) return;
        saveNow();
        final Dialog d = new Dialog(this);
        projectDialog = d;
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        d.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        d.getWindow().setDimAmount(0.5f);
        LinearLayout card = Ui.col(this);
        card.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
        GradientDrawable bg = Ui.bg(this, p.surface, 20);
        bg.setStroke(Ui.dp(this, 1), p.divider);
        card.setBackground(bg);

        LinearLayout head = Ui.row(this);
        LinearLayout title = Ui.col(this);
        title.addView(Ui.text(this, L10n.t(this, "我的项目", "我的專案", "My projects"), 18, p.text, true));
        title.addView(Ui.text(this, L10n.t(this, "每个项目独立保存，长按可删除",
                "每個專案獨立儲存，長按可刪除", "Each project saves separately; long-press to delete"),
                10, p.textSub, false));
        head.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView close = Ui.text(this, "✕", 17, p.textSub, false);
        close.setGravity(Gravity.CENTER);
        close.setPadding(Ui.dp(this, 8), Ui.dp(this, 2), Ui.dp(this, 2), Ui.dp(this, 2));
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { d.dismiss(); }
        });
        head.addView(close);
        card.addView(head);
        card.addView(Ui.spacer(this, 10));

        ScrollView scroll = new ScrollView(this);
        LinearLayout list = Ui.col(this);
        List<Project> all = store.all();
        SimpleDateFormat fmt = new SimpleDateFormat("MM-dd HH:mm", Locale.getDefault());
        for (final Project item : all) {
            LinearLayout row = Ui.col(this);
            row.setPadding(Ui.dp(this, 12), Ui.dp(this, 9), Ui.dp(this, 12), Ui.dp(this, 9));
            GradientDrawable rb = Ui.bg(this, item.id.equals(project.id) ? p.surfaceAlt : p.bg, 13);
            rb.setStroke(Ui.dp(this, 1), item.id.equals(project.id) ? p.primary : p.divider);
            row.setBackground(rb);
            LinearLayout top = Ui.row(this);
            top.addView(Ui.medium(this, item.name, 14, p.text),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            if (item.sample) {
                TextView badge = Ui.text(this, L10n.t(this, "示例", "範例", "sample"), 9, p.primaryDeep, true);
                badge.setPadding(Ui.dp(this, 7), Ui.dp(this, 3), Ui.dp(this, 7), Ui.dp(this, 3));
                badge.setBackground(Ui.bg(this, p.surfaceAlt, 8));
                top.addView(badge);
            }
            row.addView(top);
            row.addView(Ui.text(this, item.width + " × " + item.height + " · "
                    + (item.sample ? L10n.t(this, "新手示例", "新手範例", "starter") : fmt.format(new Date(item.updated))),
                    9, p.textSub, false));
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    openProject(item);
                    d.dismiss();
                }
            });
            row.setOnLongClickListener(new View.OnLongClickListener() {
                @Override public boolean onLongClick(View v) {
                    confirmDelete(item, d);
                    return true;
                }
            });
            list.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            list.addView(Ui.spacer(this, 8));
        }
        scroll.addView(list);
        card.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        card.addView(Ui.spacer(this, 10));
        TextView add = Ui.button(this, p, "＋ " + L10n.t(this, "新建项目（导入图片）",
                "新增專案（匯入圖片）", "New project (import image)"), p.primary, p.onPrimary, 13);
        add.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                d.dismiss();
                newProjectFlow();
            }
        });
        card.addView(add);
        card.addView(Ui.spacer(this, 6));
        TextView importSvg = Ui.button(this, p, "＋ " + L10n.t(this, "导入 SVG 文件",
                "匯入 SVG 檔案", "Import SVG file"), p.surfaceAlt, p.text, 13);
        importSvg.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                d.dismiss();
                importSvgFlow();
            }
        });
        card.addView(importSvg);

        d.setContentView(card);
        d.setOnDismissListener(new android.content.DialogInterface.OnDismissListener() {
            @Override public void onDismiss(android.content.DialogInterface dialog) { projectDialog = null; }
        });
        d.show();
        SpringStyle.animateDialog(d);
        Window w = d.getWindow();
        if (w != null) {
            int sh = getResources().getDisplayMetrics().heightPixels;
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    Math.min(Ui.dp(this, 520), (int) (sh * 0.86f)));
            w.setGravity(Gravity.CENTER);
            w.getDecorView().setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14));
        }
    }

    private void confirmDelete(final Project item, final Dialog owner) {
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        d.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        d.getWindow().setDimAmount(0.55f);
        LinearLayout card = Ui.col(this);
        card.setPadding(Ui.dp(this, 18), Ui.dp(this, 16), Ui.dp(this, 18), Ui.dp(this, 14));
        GradientDrawable bg = Ui.bg(this, p.surface, 18);
        bg.setStroke(Ui.dp(this, 1), p.divider);
        card.setBackground(bg);
        card.addView(Ui.text(this, L10n.t(this, "删除这个项目？", "刪除這個專案？", "Delete this project?"),
                17, p.text, true));
        card.addView(Ui.spacer(this, 6));
        card.addView(Ui.text(this, L10n.t(this,
                "底图和代码会一起删除，无法恢复。",
                "底圖和程式碼會一起刪除，無法復原。",
                "The image and code will both be deleted."), 12, p.textSub, false));
        card.addView(Ui.spacer(this, 14));
        LinearLayout row = Ui.row(this);
        TextView cancel = Ui.button(this, p, L10n.t(this, "取消", "取消", "Cancel"), p.chipBg, p.chipText, 13);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { d.dismiss(); }
        });
        row.addView(cancel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView del = Ui.button(this, p, L10n.t(this, "删除", "刪除", "Delete"), p.danger, Color.WHITE, 13);
        del.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                d.dismiss();
                boolean wasCurrent = project != null && project.id.equals(item.id);
                store.delete(item);
                if (owner != null) owner.dismiss();
                if (wasCurrent) {
                    List<Project> left = store.all();
                    if (left.isEmpty()) {
                        project = store.createSample();
                    } else {
                        project = left.get(0);
                        store.setLast(project.id);
                    }
                    base = ImageUtil.loadFile(project.imagePath);
                    bindProject();
                }
                ui.postDelayed(new Runnable() {
                    @Override public void run() { showProjects(); }
                }, 260);
            }
        });
        LinearLayout.LayoutParams delLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        delLp.leftMargin = Ui.dp(this, 8);
        row.addView(del, delLp);
        card.addView(row);
        d.setContentView(card);
        d.show();
        SpringStyle.animateDialog(d);
        setDialogWidth(d, 380);
    }

    private void showTutorial(boolean first) {
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        d.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        d.getWindow().setDimAmount(0.55f);
        LinearLayout card = Ui.col(this);
        card.setPadding(Ui.dp(this, 18), Ui.dp(this, 16), Ui.dp(this, 18), Ui.dp(this, 14));
        GradientDrawable bg = Ui.gradient(this, new int[]{p.surface, p.surfaceAlt}, 20);
        bg.setStroke(Ui.dp(this, 1), p.divider);
        card.setBackground(bg);
        card.addView(Ui.text(this, "MINT SVG · GUIDE", 9, p.primaryDeep, true));
        card.addView(Ui.text(this, first ? L10n.t(this, "第一次用？三分钟上手",
                        "第一次用？三分鐘上手", "First time? A 3-minute start")
                        : L10n.t(this, "新手教程", "新手教學", "Beginner guide"),
                18, p.text, true));
        card.addView(Ui.spacer(this, 4));
        card.addView(Ui.text(this, L10n.t(this,
                "示例项目已经帮你准备好底图和代码，边看边改就行。",
                "範例專案已經幫你準備好底圖和程式碼，邊看邊改就行。",
                "The sample project already has an image and code. Edit as you read."),
                11, p.textSub, false));
        card.addView(Ui.spacer(this, 10));

        addTutorialStep(card, "1", L10n.t(this, "导入图片当底图", "匯入圖片當底圖", "Import an image"),
                L10n.t(this, "点“项目 → 新建项目”，选一张图。画布宽高自动跟图片一致。",
                        "點「專案 → 新增專案」，選一張圖。畫布寬高自動跟圖片一致。",
                        "Tap Projects → New project and choose a photo. Canvas size follows the image."));
        addTutorialStep(card, "2", L10n.t(this, "在代码里改数字", "在程式碼裡改數字", "Change numbers in the code"),
                L10n.t(this, "示例里的 cx、cy 是位置，r 是大小。改一下，预览马上变。",
                        "範例裡的 cx、cy 是位置，r 是大小。改一下，預覽馬上變。",
                        "In the sample, cx/cy are position and r is size. Change them and watch the preview."));
        addTutorialStep(card, "3", L10n.t(this, "吸管直接取底图颜色", "吸管直接取底圖顏色", "Pick color from the image"),
                L10n.t(this, "点“吸管取色”，再点底图任意位置，就能拿到那一像素的颜色，不用输色号。",
                        "點「吸管取色」，再點底圖任意位置，就能拿到那一像素的顏色，不用輸色號。",
                        "Tap Eyedropper, then tap the image. The exact pixel color is captured; no hex typing."));
        addTutorialStep(card, "4", L10n.t(this, "矢量绘制 / 导入 SVG", "向量繪製 / 匯入 SVG", "Vector drawing / import SVG"),
                L10n.t(this, "点“矢量绘制”，拖动底部十字移动板选位，再点预览或“落点”逐点创建；三个点后可填色，点选点后拖板可改位置，开启“曲线”可调两侧弯曲。完成后关闭矢量模式，图形自动写成 SVG 代码。也可以在项目页直接导入 SVG 文件。",
                        "點「向量繪製」，拖動底部十字移動板選位，再點預覽或「落點」逐點建立；三個點後可填色，點選點後拖板可改位置，開啟「曲線」可調兩側彎曲。完成後關閉向量模式，圖形自動寫成 SVG 程式碼。也可以在專案頁直接匯入 SVG 檔案。",
                        "Tap Vector draw, drag the bottom crosshair pad, then tap the preview or Add point to place points. From 3 points you can fill; select a point and drag the pad to move it; turn on Curve to adjust both sides. Turn the mode off and the shape becomes SVG code. You can also import an SVG file from Projects."));
        addTutorialStep(card, "5", L10n.t(this, "导出完整 SVG", "匯出完整 SVG", "Export a complete SVG"),
                L10n.t(this, "点右上角“导出 SVG”。底图会嵌进文件，分享或换应用打开都完整。",
                        "點右上角「匯出 SVG」。底圖會嵌進檔案，分享或換應用開啟都完整。",
                        "Tap Export in the top right. The image is embedded, so sharing or opening elsewhere is complete."));

        card.addView(Ui.spacer(this, 8));
        TextView go = Ui.button(this, p, first ? L10n.t(this, "开始编辑示例", "開始編輯範例", "Start with the sample")
                        : L10n.t(this, "知道了", "知道了", "Got it"),
                p.primary, p.onPrimary, 13);
        go.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { d.dismiss(); }
        });
        card.addView(go);
        TextView syntaxLink = Ui.text(this, "⌘  " + L10n.t(this, "打开 SVG 语法手册",
                "開啟 SVG 語法手冊", "Open the SVG syntax handbook"), 11, p.primaryDeep, false);
        syntaxLink.setGravity(Gravity.CENTER);
        syntaxLink.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 2));
        syntaxLink.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                d.dismiss();
                openSyntaxGuide();
            }
        });
        card.addView(syntaxLink);
        if (first) {
            TextView skip = Ui.text(this, L10n.t(this, "跳过教程", "跳過教學", "Skip guide"), 11, p.textSub, false);
            skip.setGravity(Gravity.CENTER);
            skip.setPadding(0, Ui.dp(this, 9), 0, Ui.dp(this, 3));
            skip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { d.dismiss(); }
            });
            card.addView(skip);
        }
        d.setOnDismissListener(new android.content.DialogInterface.OnDismissListener() {
            @Override public void onDismiss(android.content.DialogInterface dialog) { store.setTutorialSeen(true); }
        });
        ScrollView wrap = new ScrollView(this);
        wrap.setFillViewport(true);
        wrap.addView(card, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        d.setContentView(wrap);
        d.show();
        SpringStyle.animateDialog(d);
        Window w = d.getWindow();
        if (w != null) {
            int sh = getResources().getDisplayMetrics().heightPixels;
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, Math.min(Ui.dp(this, 660), (int) (sh * 0.88f)));
            w.setGravity(Gravity.CENTER);
            w.getDecorView().setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16));
        }
    }

    private void addTutorialStep(LinearLayout root, String num, String title, String desc) {
        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.TOP);
        TextView badge = Ui.text(this, num, 12, p.onPrimary, true);
        badge.setGravity(Gravity.CENTER);
        badge.setBackground(Ui.circle(this, p.primary));
        row.addView(badge, new LinearLayout.LayoutParams(Ui.dp(this, 26), Ui.dp(this, 26)));
        LinearLayout text = Ui.col(this);
        text.setPadding(Ui.dp(this, 9), 0, 0, 0);
        text.addView(Ui.medium(this, title, 12, p.text));
        text.addView(Ui.text(this, desc, 10, p.textSub, false));
        row.addView(text, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(Ui.spacer(this, 9));
    }

    private void showLanguage() {
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        d.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        d.getWindow().setDimAmount(0.4f);
        LinearLayout card = Ui.col(this);
        card.setPadding(Ui.dp(this, 18), Ui.dp(this, 14), Ui.dp(this, 18), Ui.dp(this, 14));
        GradientDrawable bg = Ui.bg(this, p.surface, 18);
        bg.setStroke(Ui.dp(this, 1), p.divider);
        card.setBackground(bg);
        card.addView(Ui.text(this, L10n.t(this, "切换语言", "切換語言", "Language"), 17, p.text, true));
        card.addView(Ui.spacer(this, 8));
        String[] labels = {"简体中文", "繁體中文", "English"};
        String[] codes = {LocaleHelper.ZH_CN, LocaleHelper.ZH_TW, LocaleHelper.EN};
        for (int i = 0; i < labels.length; i++) {
            final String code = codes[i];
            TextView row = Ui.medium(this, labels[i], 14,
                    code.equals(LocaleHelper.language(this)) ? p.primaryDeep : p.text);
            row.setPadding(Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10));
            row.setBackground(Ui.bg(this, code.equals(LocaleHelper.language(this)) ? p.surfaceAlt : p.bg, 10));
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    saveNow();
                    LocaleHelper.setLanguage(MainActivity.this, code);
                    d.dismiss();
                    recreate();
                }
            });
            card.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            card.addView(Ui.spacer(this, 6));
        }
        d.setContentView(card);
        d.show();
        SpringStyle.animateDialog(d);
        setDialogWidth(d, 360);
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onBackPressed() {
        if (vectorMode) {
            setVectorMode(false);
            return;
        }
        if (pickMode) {
            setPickMode(false);
            return;
        }
        saveNow();
        super.onBackPressed();
    }

    @Override
    protected void onPause() {
        super.onPause();
        saveNow();
    }

    @Override
    protected void onStop() {
        super.onStop();
        saveNow();
    }

    @Override
    protected void onDestroy() {
        if (ui != null) {
            ui.removeCallbacksAndMessages(null);
        }
        saveNow();
        super.onDestroy();
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        saveNow();
        p = Palette.of(this);
        applyWindow();
        buildUi();
        bindProject();
    }
}
