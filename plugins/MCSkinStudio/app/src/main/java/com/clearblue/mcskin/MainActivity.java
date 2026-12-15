package com.clearblue.mcskin;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentValues;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.Date;
import java.util.Locale;

/** 横屏工坊：左侧 3D 舞台，右侧平面绘画 + 工具。 */
public class MainActivity extends Activity implements EditorView.Listener {

    private Skin skin = Skin.blank();
    private Preview3D preview;
    private EditorView editor;
    private TextView hint, titleView, partHint;
    private final ArrayDeque<Skin> undo = new ArrayDeque<>();
    private final ArrayDeque<Skin> redo = new ArrayDeque<>();
    private boolean slim = false;
    private ProjectStore.Proj proj;
    private TextView exportChip;
    private TextView projLine, zoomLine;
    private TextView brushLabel;
    private View colorDot;
    private int color = 0xFFD97742;
    private TextView toolBtns[] = new TextView[4];

    private static final int REQ_IMPORT = 41;
    private static final String WORK_FILE = "work.png";
    private static final String META_FILE = "work.meta";

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        
        SpringStyle.install(this);
try {
            boot(b);
        } catch (Throwable t) {
            showCrash(t);
        }
    }

    /** 真正的初始化；任何异常都不让它变成「点了没反应」。 */
    private void boot(Bundle b) {
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN);
        getWindow().setStatusBarColor(Palette.BG_DEEP);
        getWindow().setNavigationBarColor(Palette.BG_DEEP);
        restyleSystemBars();
        proj = ProjectStore.current(this);
        slim = proj.slim;
        skin = ProjectStore.load(this, proj);
        buildUi();
        editor.bind(skin, this);
        editor.setGridSize(sizeOf());
        if (preview != null) preview.setSkin(skin);
        if (preview != null) preview.setSlim(slim);
        refreshProjLine();
    }

    /** 沉浸式全屏时把状态栏/导航栏隐藏，横屏更像工具而不是 App。 */
    private boolean gles2() {
        try {
            android.app.ActivityManager am = (android.app.ActivityManager) getSystemService(ACTIVITY_SERVICE);
            return am != null && am.getDeviceConfigurationInfo().reqGlEsVersion >= 0x20000;
        } catch (Throwable t) {
            return true;
        }
    }

    /** 兜底页：初始化失败也要能看到界面和原因，方便反馈。 */
    private void showCrash(Throwable t) {
        String msg;
        try {
            java.io.StringWriter sw = new java.io.StringWriter();
            t.printStackTrace(new java.io.PrintWriter(sw));
            msg = sw.toString();
            java.io.File f = new java.io.File(getFilesDir(), "crash.txt");
            java.io.FileOutputStream fo = new java.io.FileOutputStream(f, false);
            fo.write((new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date()) + "\n" + msg).getBytes("UTF-8"));
            fo.close();
        } catch (Throwable ignored) {
            msg = t.toString();
        }
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(Palette.BG);
        box.setPadding(Ui.dp(this, 20), Ui.dp(this, 18), Ui.dp(this, 20), Ui.dp(this, 18));
        box.addView(Ui.label(this, Tr.name(this), 18, Palette.TEXT, true));
        box.addView(Ui.label(this, Tr.s(this, "启动时出错，已记到 files/crash.txt", "啟動時出錯，已記到 files/crash.txt", "Startup failed; details are in files/crash.txt"),
                12, Palette.SAND, false));
        TextView detail = Ui.label(this, msg.length() > 1200 ? msg.substring(0, 1200) : msg, 10, Palette.TEXT_SUB, false);
        android.widget.ScrollView sc = new android.widget.ScrollView(this);
        sc.addView(detail);
        box.addView(sc, new LinearLayout.LayoutParams(-1, 0, 1f));
        TextView retry = Ui.chip(this, Tr.s(this, "重新打开", "重新開啟", "Retry"), Palette.ACCENT, 0xFF1C1A17, 12);
        retry.setOnClickListener(v -> recreate());
        box.addView(retry, new LinearLayout.LayoutParams(-1, Ui.dp(this, 40)));
        try {
            setContentView(box);
        } catch (Throwable ignored) {
        }
    }

    private void restyleSystemBars() {
        if (Build.VERSION.SDK_INT >= 19) {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                            | View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        }
    }

    // ===================== 布局 =====================

    private void buildUi() {
        LinearLayout root = Ui.row(this);
        root.setBackgroundColor(Palette.BG);

        FrameLayout left = new FrameLayout(this);
        left.setBackgroundColor(Palette.STAGE);
        root.addView(left, new LinearLayout.LayoutParams(0, -1, 46f));

        View split = Ui.vline(this, Palette.LINE);
        root.addView(split, new LinearLayout.LayoutParams(Ui.dp(this, 1), -1));

        LinearLayout right = Ui.col(this);
        right.setBackgroundColor(Palette.BG);
        root.addView(right, new LinearLayout.LayoutParams(0, -1, 54f));

        buildStage(left);
        buildRight(right);
        setContentView(root);
    }

    /** 左侧：顶部一条 1px 顶栏 + 3D 舞台 + 悬浮控制条。 */
    private void buildStage(FrameLayout box) {
        if (gles2()) {
            preview = new Preview3D(this);
            box.addView(preview, new FrameLayout.LayoutParams(-1, -1));
        } else {
            TextView no = Ui.label(this, Tr.s(this, "这台设备的图形驱动不支持 3D 预览，右侧平面编辑照常可用",
                    "這台裝置的圖形驅動不支援 3D 預覽，右側平面編輯照常可用",
                    "This device has no OpenGL ES 2.0, so 3D preview is off. The 2D editor still works."),
                    12, Palette.SAND, false);
            no.setGravity(Gravity.CENTER);
            box.addView(no, new FrameLayout.LayoutParams(-1, -1));
        }

        LinearLayout top = Ui.row(this);
        top.setBackgroundColor(0xEE1C1A17);
        top.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        TextView name = Ui.label(this, Tr.name(this), 15, Palette.TEXT, true);
        top.addView(name, new LinearLayout.LayoutParams(0, -2, 1));

        TextView projBtn = Ui.chip(this, Tr.s(this, "项目", "專案", "Projects"), Palette.PANEL_ALT, Palette.SAND, 11);
        projBtn.setOnClickListener(v -> openProjects());
        LinearLayout.LayoutParams pjl = new LinearLayout.LayoutParams(-2, Ui.dp(this, 30));
        pjl.rightMargin = Ui.dp(this, 6);
        top.addView(projBtn, pjl);

        TextView lang = Ui.chip(this, langLabel(), Palette.PANEL_ALT, Palette.SAND, 11);
        lang.setOnClickListener(v -> {
            int l = Tr.lang(this);
            Tr.setLang(this, (l + 1) % 3);
            ProjectStore.save(this, proj, skin);
            recreate();
        });
        top.addView(lang, new LinearLayout.LayoutParams(-2, Ui.dp(this, 30)));
        FrameLayout.LayoutParams tp = new FrameLayout.LayoutParams(-1, -2, Gravity.TOP);
        box.addView(top, tp);
        box.addView(Ui.hline(this, Palette.LINE), paramsTopLine());

        // 部件选择（整体/单件）
        LinearLayout parts = Ui.row(this);
        parts.setBackgroundColor(0xDD1C1A17);
        parts.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6));
        String[] names = {Tr.s(this, "整体", "整體", "All"), Model.Part.HEAD.label(this), Model.Part.BODY.label(this),
                Model.Part.R_ARM.label(this), Model.Part.L_ARM.label(this), Model.Part.R_LEG.label(this), Model.Part.L_LEG.label(this)};
        TextView[] chips = new TextView[names.length];
        for (int i = 0; i < names.length; i++) {
            final int idx = i - 1;
            TextView t = Ui.chip(this, names[i], i == 0 ? Palette.ACCENT : Palette.PANEL_ALT,
                    i == 0 ? 0xFF1C1A17 : Palette.TEXT_SUB, 10);
            t.setPadding(Ui.dp(this, 8), Ui.dp(this, 5), Ui.dp(this, 8), Ui.dp(this, 5));
            t.setOnClickListener(v -> {
                if (preview != null) preview.setPart(idx);
                for (int k = 0; k < chips.length; k++) {
                    boolean on = k - 1 == idx;
                    chips[k].setBackground(new Ui.BlockBg(on ? Palette.ACCENT : Palette.PANEL_ALT, Palette.LINE, 1));
                    chips[k].setTextColor(on ? 0xFF1C1A17 : Palette.TEXT_SUB);
                }
            });
            chips[i] = t;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, 30), 1f);
            if (i > 0) lp.leftMargin = Ui.dp(this, 5);
            parts.addView(t, lp);
        }
        FrameLayout.LayoutParams pp = new FrameLayout.LayoutParams(-1, -2, Gravity.TOP);
        pp.topMargin = Ui.dp(this, 47);
        box.addView(parts, pp);

        // 角度 / 层 / 模型
        LinearLayout bottom = Ui.row(this);
        bottom.setBackgroundColor(0xEE1C1A17);
        bottom.setPadding(Ui.dp(this, 10), Ui.dp(this, 7), Ui.dp(this, 10), Ui.dp(this, 7));

        addAngle(bottom, Tr.s(this, "正", "正", "Front"), 20f, 6f);
        addAngle(bottom, Tr.s(this, "后", "後", "Back"), 200f, 6f);
        addAngle(bottom, Tr.s(this, "左", "左", "Left"), 270f, 6f);
        addAngle(bottom, Tr.s(this, "右", "右", "Right"), 90f, 6f);
        addAngle(bottom, Tr.s(this, "顶", "頂", "Top"), 20f, 78f);

        TextView lay = Ui.chip(this, layerLabel(), Palette.PANEL_ALT, Palette.SAND, 10);
        lay.setOnClickListener(v -> {
            int cur = layerIndex;
            layerIndex = (cur + 1) % 3;
            int pl = layerIndex == 1 ? 0 : layerIndex == 2 ? 1 : -1;
            if (preview != null) preview.setLayer(pl);
            if (editor != null) editor.setLayerFilter(pl);
            lay.setText(layerLabel());
            if (hint != null && editor != null) {
                hint.setText(editor.layerFilter() < 0
                        ? Tr.s(this, "两层都可涂", "兩層都可塗", "Both layers unlocked")
                        : (editor.layerFilter() == 0
                        ? Tr.s(this, "只涂第 1 层，第 2 层已锁定", "只塗第 1 層，第 2 層已鎖定", "Layer 1 only; layer 2 locked")
                        : Tr.s(this, "只涂第 2 层，第 1 层已锁定", "只塗第 2 層，第 1 層已鎖定", "Layer 2 only; layer 1 locked")));
            }
        });
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(Ui.dp(this, 78), Ui.dp(this, 30));
        lp2.leftMargin = Ui.dp(this, 8);
        bottom.addView(lay, lp2);

        TextView body = Ui.chip(this, slim ? Tr.s(this, "纤细", "纖細", "Slim") : Tr.s(this, "经典", "經典", "Classic"),
                Palette.PANEL_ALT, Palette.OLIVE, 10);
        body.setOnClickListener(v -> {
            slim = !slim;
            getSharedPreferences(Tr.PREF, MODE_PRIVATE).edit().putBoolean("slim", slim).apply();
            if (preview != null) preview.setSlim(slim);
            editor.setSlim(slim);
            body.setText(slim ? Tr.s(this, "纤细", "纖細", "Slim") : Tr.s(this, "经典", "經典", "Classic"));
        });
        LinearLayout.LayoutParams lp3 = new LinearLayout.LayoutParams(Ui.dp(this, 66), Ui.dp(this, 30));
        lp3.leftMargin = Ui.dp(this, 6);
        bottom.addView(body, lp3);

        FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        box.addView(bottom, bp);
    }

    private int layerIndex = 0;   // 0 全部 1 仅基础 2 仅外层

    private String layerLabel() {
        return layerIndex == 0 ? Tr.s(this, "两层", "兩層", "Both")
                : layerIndex == 1 ? Tr.s(this, "第1层", "第1層", "Layer 1")
                : Tr.s(this, "第2层", "第2層", "Layer 2");
    }

    private void addAngle(LinearLayout parent, String text, final float yaw, final float pitch) {
        TextView t = Ui.chip(this, text, Palette.PANEL_ALT, Palette.TEXT_SUB, 10);
        t.setOnClickListener(v -> { if (preview != null) preview.setAngle(yaw, pitch); });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, 30), 1f);
        lp.rightMargin = Ui.dp(this, 5);
        parent.addView(t, lp);
    }

    private ViewGroup.LayoutParams paramsTopLine() {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-1, Ui.dp(this, 1), Gravity.TOP);
        p.topMargin = Ui.dp(this, 46);
        return p;
    }

    /** 右侧：状态行 → 画布 + 工具竖栏 → 底部颜色与笔刷。 */
    private void buildRight(LinearLayout right) {
        LinearLayout bar = Ui.row(this);
        bar.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        bar.setBackgroundColor(Palette.BG_DEEP);
        hint = Ui.label(this, Tr.s(this, "在右侧画布上直接画，左侧 3D 同步更新",
                "在右側畫布上直接畫，左側 3D 同步更新",
                "Draw on the right canvas; the 3D preview follows"), 11, Palette.TEXT_SUB, false);
        bar.addView(hint, new LinearLayout.LayoutParams(0, -2, 1));
        right.addView(bar, new LinearLayout.LayoutParams(-1, Ui.dp(this, 32)));
        right.addView(Ui.hline(this, Palette.LINE), new LinearLayout.LayoutParams(-1, Ui.dp(this, 1)));

        LinearLayout mid = Ui.row(this);
        right.addView(mid, new LinearLayout.LayoutParams(-1, 0, 1f));
        mid.addView(Ui.vline(this, Palette.LINE_SOFT), new LinearLayout.LayoutParams(Ui.dp(this, 1), -1));

        FrameLayout canvasBox = new FrameLayout(this);
        canvasBox.setBackgroundColor(Palette.BG);
        editor = new EditorView(this);
        canvasBox.addView(editor, new FrameLayout.LayoutParams(-1, -1));
        mid.addView(canvasBox, new LinearLayout.LayoutParams(0, -1, 1f));

        mid.addView(Ui.vline(this, Palette.LINE), new LinearLayout.LayoutParams(Ui.dp(this, 1), -1));

        // 工具竖栏：贴着右边，减少“卡片感”，更像绘图软件
        LinearLayout rail = Ui.col(this);
        rail.setBackgroundColor(Palette.PANEL);
        rail.setPadding(Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8));
        mid.addView(rail, new LinearLayout.LayoutParams(Ui.dp(this, 62), -1));

        addTool(rail, 0, Tr.s(this, "笔", "筆", "Pen"));
        addTool(rail, 1, Tr.s(this, "橡皮", "橡皮", "Erase"));
        addTool(rail, 2, Tr.s(this, "油漆桶", "油漆桶", "Fill"));
        addTool(rail, 3, Tr.s(this, "吸管", "吸管", "Pick"));
        rail.addView(Ui.hline(this, Palette.LINE), new LinearLayout.LayoutParams(-1, Ui.dp(this, 1)));
        TextView mirror = Ui.chip(this, Tr.s(this, "对称", "對稱", "Mirror"), Palette.PANEL_ALT, Palette.TEXT_SUB, 10);
        mirror.setOnClickListener(v -> {
            boolean on = mirror.getTag() == null;
            mirror.setTag(on ? "on" : null);
            editor.setMirror(on);
            mirror.setBackground(new Ui.BlockBg(on ? Palette.ACCENT : Palette.PANEL_ALT, Palette.LINE, 1));
            mirror.setTextColor(on ? 0xFF1C1A17 : Palette.TEXT_SUB);
        });
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(-1, Ui.dp(this, 32));
        mp.topMargin = Ui.dp(this, 6);
        rail.addView(mirror, mp);
        addIcon(rail, Tr.s(this, "撤销", "復原", "Undo"), v -> doUndo());
        addIcon(rail, Tr.s(this, "重做", "重做", "Redo"), v -> doRedo());
        addIcon(rail, Tr.s(this, "网格", "網格", "Grid"), v -> {
            editor.setGrid(!gridOn);
            gridOn = !gridOn;
        });
        addIcon(rail, Tr.s(this, "适应", "適應", "Fit"), v -> editor.resetView());

        buildBottom(right);
    }

    private boolean gridOn = true;

    private void addTool(LinearLayout rail, int idx, String text) {
        TextView t = Ui.chip(this, text, idx == 0 ? Palette.ACCENT : Palette.PANEL_ALT,
                idx == 0 ? 0xFF1C1A17 : Palette.TEXT_SUB, 10);
        t.setOnClickListener(v -> {
            editor.setTool(idx);
            for (int i = 0; i < toolBtns.length; i++) {
                boolean on = i == idx;
                toolBtns[i].setBackground(new Ui.BlockBg(on ? Palette.ACCENT : Palette.PANEL_ALT, Palette.LINE, 1));
                toolBtns[i].setTextColor(on ? 0xFF1C1A17 : Palette.TEXT_SUB);
            }
        });
        toolBtns[idx] = t;
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Ui.dp(this, 38));
        lp.bottomMargin = Ui.dp(this, 5);
        rail.addView(t, lp);
    }

    private void addIcon(LinearLayout rail, String text, View.OnClickListener l) {
        TextView t = Ui.chip(this, text, Palette.PANEL_ALT, Palette.TEXT_SUB, 10);
        t.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Ui.dp(this, 30));
        lp.bottomMargin = Ui.dp(this, 5);
        rail.addView(t, lp);
    }

    private void buildBottom(LinearLayout right) {
        right.addView(Ui.hline(this, Palette.LINE), new LinearLayout.LayoutParams(-1, Ui.dp(this, 1)));
        LinearLayout bar = Ui.col(this);
        bar.setBackgroundColor(Palette.BG_DEEP);
        bar.setPadding(Ui.dp(this, 12), Ui.dp(this, 7), Ui.dp(this, 12), Ui.dp(this, 7));
        right.addView(bar, new LinearLayout.LayoutParams(-1, Ui.dp(this, 106)));

        LinearLayout l1 = Ui.row(this);
        colorDot = new View(this);
        colorDot.setBackground(new Ui.BlockBg(color, Palette.LINE, 1));
        l1.addView(colorDot, new LinearLayout.LayoutParams(Ui.dp(this, 26), Ui.dp(this, 26)));
        TextView self = Ui.label(this, Tr.s(this, "颜色", "顏色", "Colour"), 10, Palette.TEXT_SUB, false);
        self.setPadding(Ui.dp(this, 6), 0, Ui.dp(this, 6), 0);
        l1.addView(self);

        int[] preset = {0xFFF2E9DC, 0xFFE0AC69, 0xFFC68642, 0xFF8D5524, 0xFF1C1A17, 0xFFD97742,
                0xFFE9C46A, 0xFF7FA650, 0xFF4C7EA8, 0xFF6A5ACD, 0xFFC05A4A, 0x00000000};
        for (int i = 0; i < preset.length; i++) {
            final int col = preset[i];
            View v = new View(this);
            v.setBackground(new Ui.BlockBg(col, Palette.LINE, 1));
            v.setOnClickListener(x -> setColor(col));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(this, 20), Ui.dp(this, 20));
            lp.rightMargin = Ui.dp(this, 4);
            l1.addView(v, lp);
        }
        TextView custom = Ui.chip(this, Tr.s(this, "调色", "調色", "Mix"), Palette.PANEL_ALT, Palette.SAND, 10);
        custom.setOnClickListener(v -> openColorPicker());
        l1.addView(custom, new LinearLayout.LayoutParams(Ui.dp(this, 52), Ui.dp(this, 26)));
        bar.addView(l1);

        LinearLayout l2 = Ui.row(this);
        l2.setPadding(0, Ui.dp(this, 6), 0, 0);

        TextView minus = Ui.chip(this, "−", Palette.PANEL_ALT, Palette.TEXT, 12);
        minus.setOnClickListener(v -> {
            editor.setBrush(editor.brush() - 1);
            brushLabel.setText("×" + editor.brush());
        });
        l2.addView(minus, new LinearLayout.LayoutParams(Ui.dp(this, 34), Ui.dp(this, 26)));
        brushLabel = Ui.label(this, "×" + editor.brush(), 11, Palette.TEXT, true);
        brushLabel.setGravity(Gravity.CENTER);
        l2.addView(brushLabel, new LinearLayout.LayoutParams(Ui.dp(this, 34), Ui.dp(this, 26)));
        TextView plus = Ui.chip(this, "+", Palette.PANEL_ALT, Palette.TEXT, 12);
        plus.setOnClickListener(v -> {
            editor.setBrush(editor.brush() + 1);
            brushLabel.setText("×" + editor.brush());
        });
        l2.addView(plus, new LinearLayout.LayoutParams(Ui.dp(this, 34), Ui.dp(this, 26)));

        final TextView scaleInfo = Ui.chip(this, Tr.s(this, "导出 " + sizeOf(), "匯出 " + sizeOf(), "Export " + sizeOf()),
                Palette.PANEL_ALT, Palette.SAND, 9);
        exportChip = scaleInfo;
        scaleInfo.setOnClickListener(v -> ProjectsPanel.convert(this, projectsHost));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(Ui.dp(this, 80), Ui.dp(this, 26));
        slp.rightMargin = Ui.dp(this, 4);
        l2.addView(scaleInfo, slp);

        TextView imp = Ui.chip(this, Tr.s(this, "导入", "匯入", "Import"), Palette.PANEL_ALT, Palette.TEXT, 10);
        imp.setOnClickListener(v -> pickImage());
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(Ui.dp(this, 54), Ui.dp(this, 26));
        ip.rightMargin = Ui.dp(this, 4);
        l2.addView(imp, ip);

        TextView exp = Ui.chip(this, Tr.s(this, "导出", "匯出", "Export"), Palette.ACCENT, 0xFF1C1A17, 10);
        exp.setOnClickListener(v -> export());
        l2.addView(exp, new LinearLayout.LayoutParams(Ui.dp(this, 54), Ui.dp(this, 26)));
        bar.addView(l2);

        // 新建模板入口放在左上角的标题条里不合适，这里放一条极细的次级操作行
        LinearLayout l3 = Ui.row(this);
        l3.setPadding(0, Ui.dp(this, 5), 0, 0);
        projLine = Ui.label(this, "", 10, Palette.TEXT_SUB, false);
        projLine.setOnClickListener(v -> openProjects());
        l3.addView(projLine);
        zoomLine = Ui.label(this, "", 10, Palette.TEXT_DIM, false);
        zoomLine.setPadding(Ui.dp(this, 10), 0, 0, 0);
        l3.addView(zoomLine);
        TextView more = Ui.chip(this, Tr.s(this, "更多", "更多", "More"), Palette.PANEL_ALT, Palette.TEXT_SUB, 9);
        more.setOnClickListener(v -> openMoreTools());
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(Ui.dp(this, 46), Ui.dp(this, 24));
        mlp.leftMargin = Ui.dp(this, 8);
        l3.addView(more, mlp);
        bar.addView(l3);
    }

    /** 导入或套模板后自动认细胳膊/粗胳膊，认不出来就保留原来的设定。 */
    private void applyDetectedArms() {
        boolean slimNow = skin.detectSlim(slim);
        if (slimNow == slim) return;
        slim = slimNow;
        proj.slim = slimNow;
        editor.setSlim(slimNow);
        if (preview != null) preview.setSlim(slimNow);
        toast(Tr.s(this, slimNow ? "检测到纤细手臂，已切换" : "检测到经典手臂，已切换",
                slimNow ? "偵測到纖細手臂，已切換" : "偵測到經典手臂，已切換",
                slimNow ? "Slim arms detected" : "Classic arms detected"));
    }

    private void setColor(int c) {
        color = c;
        editor.setColor(c);
        colorDot.setBackground(new Ui.BlockBg(color, Palette.LINE, 1));
        if (editor.tool() == EditorView.TOOL_ERASER) selectTool(EditorView.TOOL_BRUSH);
    }

    private void selectTool(int idx) {
        if (toolBtns[idx] == null) return;
        toolBtns[idx].performClick();
    }

    private String langLabel() {
        int l = Tr.lang(this);
        return l == Tr.ZH ? "简" : l == Tr.TW ? "繁" : "EN";
    }

    // ===================== 编辑回调 =====================

    @Override public void onStrokeStart() {
        snapshot();
    }

    @Override public void onChanged(boolean structure) {
        if (preview != null) preview.setSkin(skin);
    }

    @Override public void onPick(int c) {
        setColor(c);
        toast(Tr.s(this, "已取色", "已取色", "Colour picked"));
    }

    @Override public void onHint(String text) {
        if (hint != null) hint.setText(text);
    }

    @Override public void onTwoFingerUndo() {
        doUndo();
    }

    @Override public void onViewZoom(float z, float r) {
        if (zoomLine != null) {
            zoomLine.setText(String.format(Locale.US, "%.1f× · %.0f°", z, r));
        }
    }

    private void snapshot() {
        undo.push(skin.copy());
        if (undo.size() > 24) undo.removeLast();
        redo.clear();
    }

    private void doUndo() {
        if (undo.isEmpty()) { toast(Tr.s(this, "没有可撤销的步骤", "沒有可復原的步驟", "Nothing to undo")); return; }
        redo.push(skin.copy());
        skin.paste(undo.pop());
        editor.refresh();
        if (preview != null) preview.setSkin(skin);
    }

    private void doRedo() {
        if (redo.isEmpty()) { toast(Tr.s(this, "没有可重做的步骤", "沒有可重做的步驟", "Nothing to redo")); return; }
        undo.push(skin.copy());
        skin.paste(redo.pop());
        editor.refresh();
        if (preview != null) preview.setSkin(skin);
    }

    /** 次级操作收进这里，清空画布不再挨着导出按钮。 */
    private void openMoreTools() {
        String[] items = {
                Tr.s(this, "起稿模板", "起稿範本", "Starting point"),
                Tr.s(this, "清空画布（需确认）", "清空畫布（需確認）", "Clear canvas (confirm)"),
                Tr.s(this, "切换灰白格显示", "切換灰白格顯示", "Toggle grey/white guide"),
                Tr.s(this, "复位视图", "復位視圖", "Reset view")};
        AlertDialog d = new AlertDialog.Builder(this)
                .setTitle(Tr.s(this, "更多操作", "更多操作", "More actions"))
                .setItems(items, (dlg, which) -> {
                    if (which == 0) {
                        useTemplate();
                    } else if (which == 1) {
                        confirmClear();
                    } else if (which == 2) {
                        editor.setChecker(!editor.checker());
                        toast(Tr.s(this, editor.checker() ? "已显示灰白格" : "已隐藏灰白格",
                                editor.checker() ? "已顯示灰白格" : "已隱藏灰白格",
                                editor.checker() ? "Guide shown" : "Guide hidden"));
                    } else {
                        editor.resetView();
                    }
                })
                .create();
        if (d.getWindow() != null) d.getWindow().setBackgroundDrawable(new ColorDrawable(Palette.PANEL));
        d.show();
        SpringStyle.animateDialog(d);
    }

    private void confirmClear() {
        AlertDialog d = new AlertDialog.Builder(this)
                .setTitle(Tr.s(this, "清空画布", "清空畫布", "Clear canvas"))
                .setMessage(Tr.s(this, "当前项目里画的所有像素都会被清掉（可以撤销一次）。确定继续？",
                        "目前專案裡畫的所有像素都會被清掉（可以復原一次）。確定繼續？",
                        "Every painted pixel in this project will be erased. You can undo once. Continue?"))
                .setPositiveButton(Tr.s(this, "清空", "清空", "Clear"), (dlg, w) -> {
                    snapshot();
                    skin.clearAll();
                    editor.refresh();
                    if (preview != null) preview.setSkin(skin);
                    toast(Tr.s(this, "已清空", "已清空", "Cleared"));
                })
                .setNegativeButton(Tr.s(this, "取消", "取消", "Cancel"), null)
                .create();
        if (d.getWindow() != null) d.getWindow().setBackgroundDrawable(new ColorDrawable(Palette.PANEL));
        d.show();
        SpringStyle.animateDialog(d);
    }

    private void useTemplate() {
        new AlertDialog.Builder(this)
                .setTitle(Tr.s(this, "起稿模板", "起稿範本", "Starting point"))
                .setItems(new String[]{
                        Tr.s(this, "空白（全透明）", "空白（全透明）", "Blank (transparent)"),
                        Tr.s(this, "肤色模板（可继续改）", "膚色範本（可繼續改）", "Skin-tone base")},
                        (d, which) -> {
                            snapshot();
                            skin.clearAll();
                            if (which == 1) skin.paste(Skin.template(skin.size));
                            editor.refresh();
                            if (preview != null) preview.setSkin(skin);
                            if (which == 1) applyDetectedArms();
                            else toast(Tr.s(this, "已清空为空白画布", "已清空為空白畫布", "Cleared to a blank canvas"));
                        })
                .show();
    }

    // ===================== 导入导出 =====================

    private void pickImage() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("image/*");
        try {
            startActivityForResult(i, REQ_IMPORT);
        } catch (Throwable t) {
            toast(Tr.s(this, "没有可用的文件选择器", "沒有可用的檔案選擇器", "No file picker available"));
        }
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_IMPORT || res != RESULT_OK || data == null || data.getData() == null) return;
        try {
            InputStream in = getContentResolver().openInputStream(data.getData());
            Bitmap b = android.graphics.BitmapFactory.decodeStream(in);
            if (in != null) in.close();
            if (b == null) { toast(Tr.s(this, "这张图读不出来", "這張圖讀不出來", "Cannot read that image")); return; }
            Skin imp = Skin.fromBitmap(b);
            int tier = nearestTier(imp.size);
            if (tier != imp.size) imp = imp.resize(tier);
            if (b.getWidth() != b.getHeight() && !(b.getWidth() == 64 && b.getHeight() <= 32)) {
                toast(Tr.s(this, "这张图不是正方形，已按最近邻拉成 " + tier + "×" + tier,
                        "這張圖不是正方形，已按最近鄰拉成 " + tier + "×" + tier,
                        "The image is not square; resampled to " + tier + "x" + tier));
            }
            snapshot();
            // 换尺寸必须换新对象（size 是 final），画布格子数跟着一起变
            skin = imp;
            proj.size = tier;
            editor.bind(skin, this);
            editor.setSlim(slim);
            editor.resetView();
            if (preview != null) preview.setSkin(skin);
            applyDetectedArms();
            refreshProjLine();
            saveWork();
            toast(Tr.s(this, "已按 " + tier + "×" + tier + " 画布导入，可直接改",
                    "已按 " + tier + "×" + tier + " 畫布匯入，可直接改",
                    "Imported as a " + tier + "x" + tier + " canvas"));
        } catch (Throwable t) {
            toast(Tr.s(this, "导入失败：" + t.getMessage(), "匯入失敗：" + t.getMessage(), "Import failed: " + t.getMessage()));
        }
    }

    /** 导入图尺寸不在档位表里时，取最接近的档位。 */
    private static int nearestTier(int n) {
        int best = ProjectStore.SIZES[ProjectStore.SIZES.length - 1];
        int diff = Integer.MAX_VALUE;
        for (int v : ProjectStore.SIZES) {
            if (v == n) return n;
            int d = Math.abs(v - n);
            if (d < diff) { diff = d; best = v; }
        }
        return best;
    }

    private void export() {
        if (Build.VERSION.SDK_INT <= 28 && checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.WRITE_EXTERNAL_STORAGE}, 42);
            toast(Tr.s(this, "先给存储权限，再点一次导出", "先給儲存許可權，再點一次匯出", "Grant storage permission, then tap Export again"));
            return;
        }
        if (skin.isEmpty()) {
            toast(Tr.s(this, "画布还是空的，先涂几格再导出", "畫布還是空的，先塗幾格再匯出",
                    "The canvas is empty; paint a few cells before exporting"));
            return;
        }
        try {
            Bitmap b = skin.toBitmap(sizeOf());
            String name = "MCSkin_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date())
                    + "_" + sizeOf() + ".png";
            Uri out;
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues cv = new ContentValues();
                cv.put(MediaStore.Images.Media.DISPLAY_NAME, name);
                cv.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
                cv.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/MC Skin Studio");
                if (Build.VERSION.SDK_INT >= 30) cv.put(MediaStore.Images.Media.IS_PENDING, 1);
                out = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
                if (out == null) throw new RuntimeException("无法创建相册条目");
                OutputStream os = getContentResolver().openOutputStream(out);
                b.compress(Bitmap.CompressFormat.PNG, 100, os);
                if (os != null) { os.flush(); os.close(); }
                if (Build.VERSION.SDK_INT >= 30) {
                    ContentValues done = new ContentValues();
                    done.put(MediaStore.Images.Media.IS_PENDING, 0);
                    getContentResolver().update(out, done, null, null);
                }
            } else {
                File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "MC Skin Studio");
                if (!dir.exists()) dir.mkdirs();
                File f = new File(dir, name);
                FileOutputStream fos = new FileOutputStream(f);
                b.compress(Bitmap.CompressFormat.PNG, 100, fos);
                fos.flush();
                fos.close();
                out = Uri.fromFile(f);
            }
            b.recycle();
            toast(Tr.s(this, "已保存到相册：MC Skin Studio（" + sizeOf() + "×" + sizeOf() + "）",
                    "已儲存到相簿：MC Skin Studio（" + sizeOf() + "×" + sizeOf() + "）",
                    "Saved to gallery: MC Skin Studio (" + sizeOf() + "x" + sizeOf() + ")"));
            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType("image/png");
            share.putExtra(Intent.EXTRA_STREAM, out);
            share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(share, Tr.s(this, "分享皮肤", "分享皮膚", "Share skin")));
        } catch (Throwable t) {
            toast(Tr.s(this, "导出失败：" + t.getMessage(), "匯出失敗：" + t.getMessage(), "Export failed: " + t.getMessage()));
        }
    }

    // ===================== 调色面板 =====================

    private void openColorPicker() {
        LinearLayout box = Ui.col(this);
        box.setBackgroundColor(Palette.PANEL);
        box.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));

        final ImageView swatch = new ImageView(this);
        swatch.setBackgroundColor(color);
        box.addView(swatch, new LinearLayout.LayoutParams(-1, Ui.dp(this, 44)));

        final int[] rgb = {Color.red(color), Color.green(color), Color.blue(color)};
        final int[] alpha = {Color.alpha(color)};
        final TextView[] vals = new TextView[4];
        String[] names = {"R", "G", "B", "A"};
        for (int i = 0; i < 4; i++) {
            LinearLayout row = Ui.row(this);
            TextView n = Ui.label(this, names[i], 11, Palette.TEXT_SUB, true);
            row.addView(n, new LinearLayout.LayoutParams(Ui.dp(this, 18), -2));
            SeekBar sb = new SeekBar(this);
            sb.setMax(255);
            sb.setProgress(i == 3 ? alpha[0] : rgb[i]);
            final int idx = i;
            vals[i] = Ui.label(this, String.valueOf(sb.getProgress()), 11, Palette.TEXT, true);
            row.addView(vals[i], new LinearLayout.LayoutParams(Ui.dp(this, 32), -2));
            sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                    if (idx == 3) alpha[0] = p; else rgb[idx] = p;
                    vals[idx].setText(String.valueOf(p));
                    int c = Color.argb(alpha[0], rgb[0], rgb[1], rgb[2]);
                    swatch.setBackgroundColor(c);
                }
                @Override public void onStartTrackingTouch(SeekBar s) {}
                @Override public void onStopTrackingTouch(SeekBar s) {}
            });
            row.addView(sb, new LinearLayout.LayoutParams(0, Ui.dp(this, 34), 1f));
            box.addView(row);
        }

        TextView apply = Ui.chip(this, Tr.s(this, "用这个颜色", "用這個顏色", "Use this colour"), Palette.ACCENT, 0xFF1C1A17, 12);
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(-1, Ui.dp(this, 40));
        ap.topMargin = Ui.dp(this, 8);
        box.addView(apply, ap);

        AlertDialog d = new AlertDialog.Builder(this).setView(box).create();
        apply.setOnClickListener(v -> {
            setColor(Color.argb(alpha[0], rgb[0], rgb[1], rgb[2]));
            d.dismiss();
        });
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(Palette.PANEL));
            d.getWindow().setDimAmount(0.6f);
        }
        d.show();
        SpringStyle.animateDialog(d);
    }

    // ===================== 工作区持久化 =====================

    private int sizeOf() {
        return proj == null ? 256 : proj.size;
    }

    private void saveWork() {
        if (proj == null) return;
        proj.slim = slim;
        ProjectStore.save(this, proj, skin);
    }

    // ===================== 项目 =====================

    private final ProjectsPanel.Host projectsHost = new ProjectsPanel.Host() {
        @Override public void switchTo(ProjectStore.Proj p) {
            // 被删掉的项目不能再存回来
            if (proj != null && ProjectStore.exists(MainActivity.this, proj.id)) {
                ProjectStore.save(MainActivity.this, proj, skin);
            }
            proj = p;
            ProjectStore.setCurrent(MainActivity.this, p.id);
            slim = p.slim;
            skin = ProjectStore.load(MainActivity.this, p);
            undo.clear();
            redo.clear();
            historyTouched();
            editor.bind(skin, MainActivity.this);
            editor.setSlim(slim);
            editor.setGridSize(p.size);
            editor.resetView();
            if (preview != null) preview.setSlim(slim);
            if (preview != null) preview.setSkin(skin);
            refreshProjLine();
        }

        @Override public void afterProjectChange() {
            proj = ProjectStore.current(MainActivity.this);
            slim = proj.slim;
            if (editor != null) editor.setGridSize(proj.size);
            refreshProjLine();
        }

        @Override public Skin currentSkin() {
            return skin;
        }
    };

    private void openProjects() {
        refreshProjLine();
        ProjectsPanel.show(this, projectsHost);
    }

    private void historyTouched() {
        // 切换项目后旧的撤销记录已经属于另一个画布，不能再拿来回退
    }

    private void refreshProjLine() {
        if (proj == null) proj = ProjectStore.current(this);
        if (projLine != null) projLine.setText("▣ " + proj.name + " · " + proj.size + "×" + proj.size);
        if (exportChip != null) exportChip.setText(Tr.s(this, "导出 " + proj.size, "匯出 " + proj.size, "Export " + proj.size));
        if (zoomLine != null) zoomLine.setText("");
    }

    @Override protected void onPause() {
        saveWork();
        if (preview != null) preview.onPause();
        super.onPause();
    }

    @Override protected void onResume() {
        super.onResume();
        if (preview != null) preview.onResume();
        restyleSystemBars();
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }
}
