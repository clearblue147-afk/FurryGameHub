package com.clearblue.videowatermark;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.Locale;

/** 视频/图片水印摩尔纹保护：分层开关、文字排版、透明 PNG 水印、双频摩尔纹。 */
public class MainActivity extends Activity {

    private static final int REQ_PICK = 9001;
    private static final int REQ_WRITE = 9002;
    private static final int REQ_PICK_WATERMARK = 9003;
    private static final int REQ_MEDIA = 9004;

    private Palette p;
    private ProtectSettings st = new ProtectSettings();
    private SharedPreferences sp;
    private String themeMode;

    private FrameLayout previewBox;
    private ProtectionView overlay;
    private VideoView videoView;
    private ImageView imageView;
    private TextView previewEmpty, metaText, statusText, exportText, importText, watermarkStatus;
    private TextView videoToggle;
    private ProgressBar progress;
    private ScrollView pageScroll, rightScroll;
    private EditText textInput;
    private LinearLayout page;
    private int previewHeight = 252;
    private int previewWidthPct = 100;
    private boolean landscape;

    private Uri sourceUri;
    private boolean video;
    private int srcW, srcH;
    private long durationMs;
    private String srcName = "";

    private final Handler ui = new Handler(Looper.getMainLooper());

    private interface IntListener { void onChange(int value); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        
        SpringStyle.install(this);
if (LocaleHelper.applyIntent(this, getIntent())) { recreate(); return; }
        sp = getSharedPreferences("videowatermark", MODE_PRIVATE);
        themeMode = sp.getString("theme", "auto");
        p = Palette.of(this, themeMode);
        getWindow().setStatusBarColor(p.bg);
        getWindow().setNavigationBarColor(p.bg);
        getWindow().getDecorView().setSystemUiVisibility(p.dark ? 0
                : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        loadSettings();
        build();
        requestMediaPermissions();
    }

    private void loadSettings() {
        st.text = sp.getString("text", st.text);
        st.textAlpha = sp.getInt("text_alpha", st.textAlpha);
        st.textSize = sp.getInt("text_size", st.textSize);
        st.textCount = sp.getInt("text_count", st.textCount);
        st.textPos = sp.getInt("text_pos", st.textPos);
        st.textBlend = sp.getInt("text_blend", st.textBlend);
        st.textRotation = sp.getFloat("text_rotation", st.textRotation);
        st.bold = sp.getBoolean("bold", st.bold);
        st.italic = sp.getBoolean("italic", st.italic);
        st.textColor = sp.getInt("text_color", st.textColor);
        st.moireAlpha = sp.getInt("moire_alpha", st.moireAlpha);
        st.moireThickness = sp.getInt("moire_thickness", st.moireThickness);
        st.moireScale = sp.getFloat("moire_scale", st.moireScale);
        st.moireCover = sp.getInt("moire_cover", st.moireCover);
        st.moireBlend = sp.getInt("moire_blend", st.moireBlend);
        st.moireStyle = sp.getInt("moire_style", st.moireStyle);
        st.moireSeed = sp.getInt("moire_seed", st.moireSeed);
        st.moireColor = sp.getInt("moire_color", st.moireColor);
        st.algorithm = sp.getInt("algorithm", st.algorithm);
        st.fingerprint = sp.getString("fingerprint", "");
        st.textLayout = sp.getInt("text_layout", st.textLayout);
        st.watermarkUri = sp.getString("watermark_uri", "");
        st.watermarkAlpha = sp.getInt("watermark_alpha", st.watermarkAlpha);
        st.watermarkSize = sp.getInt("watermark_size", st.watermarkSize);
        st.watermarkRotation = sp.getFloat("watermark_rotation", st.watermarkRotation);
        st.watermarkPos = sp.getInt("watermark_pos", st.watermarkPos);
        st.textEnabled = sp.getBoolean("text_enabled", st.textEnabled);
        st.selfEnabled = sp.getBoolean("self_enabled", st.selfEnabled);
        st.imageEnabled = sp.getBoolean("image_enabled", st.imageEnabled);
        st.moireEnabled = sp.getBoolean("moire_enabled", st.moireEnabled);
        st.exportResolution = sp.getInt("export_resolution", st.exportResolution);
        st.exportFps = sp.getInt("export_fps", st.exportFps);

        previewHeight = sp.getInt("preview_height", previewHeight);
        previewWidthPct = sp.getInt("preview_width_pct", previewWidthPct);
        loadWatermarkBitmap();
    }

    private void saveSettings() {
        sp.edit()
                .putString("text", st.text)
                .putInt("text_alpha", st.textAlpha)
                .putInt("text_size", st.textSize)
                .putInt("text_count", st.textCount)
                .putInt("text_pos", st.textPos)
                .putInt("text_blend", st.textBlend)
                .putFloat("text_rotation", st.textRotation)
                .putBoolean("bold", st.bold)
                .putBoolean("italic", st.italic)
                .putInt("text_color", st.textColor)
                .putInt("moire_alpha", st.moireAlpha)
                .putInt("moire_thickness", st.moireThickness)
                .putFloat("moire_scale", st.moireScale)
                .putInt("moire_cover", st.moireCover)
                .putInt("moire_blend", st.moireBlend)
                .putInt("moire_style", st.moireStyle)
                .putInt("moire_seed", st.moireSeed)
                .putInt("moire_color", st.moireColor)
                .putInt("algorithm", st.algorithm)
                .putString("fingerprint", st.fingerprint)
                .putInt("text_layout", st.textLayout)
                .putString("watermark_uri", st.watermarkUri)
                .putInt("watermark_alpha", st.watermarkAlpha)
                .putInt("watermark_size", st.watermarkSize)
                .putFloat("watermark_rotation", st.watermarkRotation)
                .putInt("watermark_pos", st.watermarkPos)
                .putBoolean("text_enabled", st.textEnabled)
                .putBoolean("self_enabled", st.selfEnabled)
                .putBoolean("image_enabled", st.imageEnabled)
                .putBoolean("moire_enabled", st.moireEnabled)
                .putInt("export_resolution", st.exportResolution)
                .putInt("export_fps", st.exportFps)

                .putInt("preview_height", previewHeight)
                .putInt("preview_width_pct", previewWidthPct)
                .apply();
    }

    private void loadWatermarkBitmap() {
        st.watermarkBitmap = null;
        if (st.watermarkUri == null || st.watermarkUri.length() == 0) return;
        InputStream in = null;
        try {
            in = getContentResolver().openInputStream(Uri.parse(st.watermarkUri));
            Bitmap bm = BitmapFactory.decodeStream(in);
            if (bm != null) {
                int max = 1400;
                if (Math.max(bm.getWidth(), bm.getHeight()) > max) {
                    float s = max / (float) Math.max(bm.getWidth(), bm.getHeight());
                    bm = Bitmap.createScaledBitmap(bm, Math.round(bm.getWidth() * s),
                            Math.round(bm.getHeight() * s), true);
                }
                st.watermarkBitmap = bm;
            }
        } catch (Throwable ignored) {
        } finally {
            try { if (in != null) in.close(); } catch (Throwable ignored) {}
        }
    }

    private void build() {
        landscape = getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.setBackgroundColor(p.bg);
        page = Ui.col(this);
        page.setPadding(Ui.dp(this, landscape ? 12 : 18), Ui.dp(this, landscape ? 12 : 20),
                Ui.dp(this, landscape ? 12 : 18), Ui.dp(this, 28));
        sv.addView(page, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        pageScroll = sv;
        rightScroll = null;
        setContentView(sv);

        LinearLayout header = Ui.col(this);
        header.addView(Ui.tv(this, "视频水印摩尔纹保护", landscape ? 19 : 22, p.text, true));
        TextView sub = Ui.tv(this, "文字 / 图片 / 自研防伪 / 摩尔纹，四层独立开关，可任意叠加", 12.5f, p.sub);
        Ui.pad(sub, this, 0, 4, 0, 0);
        header.addView(sub);

        LinearLayout themeRow = Ui.row(this);
        Ui.pad(themeRow, this, 0, 10, 0, 0);
        themeRow.addView(chip("浅色", "light".equals(themeMode), new View.OnClickListener() {
            @Override public void onClick(View v) { setTheme("light"); }
        }));
        themeRow.addView(Ui.hspacer(this, 6));
        themeRow.addView(chip("深色", "dark".equals(themeMode), new View.OnClickListener() {
            @Override public void onClick(View v) { setTheme("dark"); }
        }));
        themeRow.addView(Ui.hspacer(this, 6));
        themeRow.addView(chip("跟随系统", "auto".equals(themeMode), new View.OnClickListener() {
            @Override public void onClick(View v) { setTheme("auto"); }
        }));
        header.addView(themeRow);

        // 横屏：左预览、右功能区；竖屏：单栏。
        LinearLayout previewCol = Ui.col(this);
        LinearLayout controlsCol = Ui.col(this);
        if (landscape) {
            page.setOrientation(LinearLayout.HORIZONTAL);
            page.setBaselineAligned(false);
            int screen = getResources().getDisplayMetrics().widthPixels;
            int leftW = Math.round((screen - Ui.dp(this, 24)) * 0.46f);
            LinearLayout.LayoutParams lpPreview = new LinearLayout.LayoutParams(
                    leftW, ViewGroup.LayoutParams.WRAP_CONTENT);
            lpPreview.rightMargin = Ui.dp(this, 10);
            page.addView(previewCol, lpPreview);
            page.addView(controlsCol, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView topImport = bigButton("导入视频 / 图片", p.primaryDark, Color.WHITE);
            topImport.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { pickMedia(); }
            });
            Ui.pad(topImport, this, 0, 10, 0, 0);
            header.addView(topImport, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 44)));
            controlsCol.addView(header);
        } else {
            page.addView(header, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            page.addView(previewCol, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            page.addView(controlsCol, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        // 预览
        LinearLayout previewCard = card();
        previewCard.addView(section("预览", "画面按原始长宽比显示；高度可调，点滑杆就固定高度"));
        if (landscape && previewHeight > 360) previewHeight = 300;
        previewBox = new FrameLayout(this);
        previewBox.setBackgroundColor(p.dark ? 0xFF0A100E : 0xFF0D1714);
        previewCard.addView(previewBox, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, previewHeight)));
        previewEmpty = Ui.tv(this, "还没有素材\n点下方“导入视频 / 图片”开始", 13, 0xFFB9D8CD);
        previewEmpty.setGravity(Gravity.CENTER);
        previewBox.addView(previewEmpty, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        overlay = new ProtectionView(this, st);
        previewBox.addView(overlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        metaText = Ui.tv(this, "尺寸：—    时长：—", 12.5f, p.sub);
        Ui.pad(metaText, this, 0, 10, 0, 0);
        previewCard.addView(metaText);
        TextView autoNote = Ui.tv(this, "预览区按素材原始长宽比自动适配，水印位置跟随画面内容，不需要手动调宽高。",
                11.5f, p.sub);
        Ui.pad(autoNote, this, 0, 8, 0, 4);
        previewCard.addView(autoNote);

        videoToggle = bigButton("暂停", p.soft, p.primaryDark);
        videoToggle.setVisibility(View.GONE);
        videoToggle.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (videoView == null) return;
                if (videoView.isPlaying()) {
                    videoView.pause();
                    videoToggle.setText("播放");
                } else {
                    videoView.start();
                    videoToggle.setText("暂停");
                }
            }
        });
        Ui.pad(videoToggle, this, 0, 8, 0, 0);
        previewCard.addView(videoToggle, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 42)));

        LinearLayout importRow = Ui.row(this);
        Ui.pad(importRow, this, 0, 10, 0, 0);
        importText = bigButton("导入视频 / 图片", p.primary, p.dark ? 0xFF06251D : Color.WHITE);
        importText.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { pickMedia(); }
        });
        importRow.addView(importText, new LinearLayout.LayoutParams(0, Ui.dp(this, 46), 1f));
        previewCard.addView(importRow);
        previewCol.addView(previewCard);

        // 分层开关
        LinearLayout layerCard = card();
        layerCard.addView(section("显示哪几层", "每一层都是独立开关，可以只开一层，也可以四层全开"));
        layerCard.addView(toggleRow("文字水印", "文字内容、排版、数量、透明度和颜色", st.textEnabled,
                new CompoundButton.OnCheckedChangeListener() {
                    @Override public void onCheckedChanged(CompoundButton b, boolean on) {
                        st.textEnabled = on; saveSettings(); invalidate();
                    }
                }));
        layerCard.addView(toggleRow("自研防伪层", "边缘微文 + 指纹点阵，关掉后不启用自研算法", st.selfEnabled,
                new CompoundButton.OnCheckedChangeListener() {
                    @Override public void onCheckedChanged(CompoundButton b, boolean on) {
                        st.selfEnabled = on; saveSettings(); invalidate();
                    }
                }));
        layerCard.addView(toggleRow("图片水印", "透明底 PNG，可调大小、透明度、旋转和位置", st.imageEnabled,
                new CompoundButton.OnCheckedChangeListener() {
                    @Override public void onCheckedChanged(CompoundButton b, boolean on) {
                        st.imageEnabled = on; saveSettings(); invalidate();
                    }
                }));
        layerCard.addView(toggleRow("摩尔纹", "双频波状细线，可调粗细、密度、范围和叠加方式", st.moireEnabled,
                new CompoundButton.OnCheckedChangeListener() {
                    @Override public void onCheckedChanged(CompoundButton b, boolean on) {
                        st.moireEnabled = on; saveSettings(); invalidate();
                    }
                }));
        controlsCol.addView(layerCard);

        // 文字
        LinearLayout wmCard = card();
        wmCard.addView(section("文字水印", "可只显示单个，也可以平铺、竖排或斜向条带"));
        textInput = new TrEditText(this);
        textInput.setText(st.text);
        textInput.setTextSize(14);
        textInput.setTextColor(p.text);
        textInput.setHint("水印文字，例如：仅供验证 · 禁止传播");
        textInput.setHintTextColor(p.sub);
        textInput.setSingleLine(false);
        textInput.setMaxLines(3);
        textInput.setBackground(round(p.soft, 12));
        Ui.pad(textInput, this, 12, 8, 12, 8);
        textInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {
                st.text = s.toString(); saveSettings(); invalidate();
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        wmCard.addView(textInput);

        wmCard.addView(slider("文字透明度", 0, 100, st.textAlpha, "%", new IntListener() {
            @Override public void onChange(int v) { st.textAlpha = v; saveSettings(); invalidate(); }
        }));
        wmCard.addView(slider("文字大小", 16, 120, st.textSize, "px", new IntListener() {
            @Override public void onChange(int v) { st.textSize = v; saveSettings(); invalidate(); }
        }));
        wmCard.addView(slider("平铺数量", 1, 8, st.textCount, " 组", new IntListener() {
            @Override public void onChange(int v) { st.textCount = v; saveSettings(); invalidate(); }
        }));
        wmCard.addView(slider("整体旋转", -90, 90, (int) st.textRotation, "°", new IntListener() {
            @Override public void onChange(int v) { st.textRotation = v; saveSettings(); invalidate(); }
        }));

        wmCard.addView(label("文字排版"));
        LinearLayout row1 = Ui.row(this);
        row1.addView(layoutChoice("平铺", 0));
        row1.addView(layoutChoice("单个居中", 1));
        row1.addView(layoutChoice("左上", 2));
        row1.addView(layoutChoice("右下", 3));
        wmCard.addView(row1);
        LinearLayout row2 = Ui.row(this);
        row2.addView(layoutChoice("竖排", 4));
        row2.addView(layoutChoice("斜向条带", 5));
        wmCard.addView(row2);
        LinearLayout row3 = Ui.row(this);
        row3.addView(layoutChoice("底部横条", 6));
        row3.addView(layoutChoice("对角两处", 7));
        wmCard.addView(row3);

        wmCard.addView(label("文字覆盖方式"));
        LinearLayout blendRow = Ui.row(this);
        blendRow.addView(blendChoice("正常", 0));
        blendRow.addView(blendChoice("正片叠底", 1));
        blendRow.addView(blendChoice("滤色", 2));
        blendRow.addView(blendChoice("叠加", 3));
        wmCard.addView(blendRow);

        LinearLayout styleRow = Ui.row(this);
        styleRow.addView(choice("加粗", st.bold, new View.OnClickListener() {
            @Override public void onClick(View v) { st.bold = !st.bold; refreshCards(); }
        }));
        styleRow.addView(choice("斜体", st.italic, new View.OnClickListener() {
            @Override public void onClick(View v) { st.italic = !st.italic; refreshCards(); }
        }));
        wmCard.addView(styleRow);

        wmCard.addView(label("文字颜色"));
        LinearLayout colorRow = Ui.row(this);
        colorRow.addView(colorChip("白", 0xFFFFFFFF, new View.OnClickListener() {
            @Override public void onClick(View v) { st.textColor = 0xFFFFFFFF; refreshCards(); }
        }));
        colorRow.addView(colorChip("青", 0xFF55F0D0, new View.OnClickListener() {
            @Override public void onClick(View v) { st.textColor = 0xFF55F0D0; refreshCards(); }
        }));
        colorRow.addView(colorChip("品红", 0xFFFF6FAE, new View.OnClickListener() {
            @Override public void onClick(View v) { st.textColor = 0xFFFF6FAE; refreshCards(); }
        }));
        colorRow.addView(colorChip("黄", 0xFFFFD76A, new View.OnClickListener() {
            @Override public void onClick(View v) { st.textColor = 0xFFFFD76A; refreshCards(); }
        }));
        wmCard.addView(colorRow);
        controlsCol.addView(wmCard);

        // 图片水印
        LinearLayout imgCard = card();
        imgCard.addView(section("图片水印（透明底 PNG）", "独立一层：只受“图片水印”开关和图片透明度控制，不跟文字/摩尔纹联动"));
        LinearLayout imgBtnRow = Ui.row(this);
        TextView pickImg = bigButton(st.watermarkBitmap == null ? "导入透明水印" : "更换透明水印",
                p.soft, p.primaryDark);
        pickImg.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { pickWatermark(); }
        });
        imgBtnRow.addView(pickImg, new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1f));
        if (st.watermarkBitmap != null) {
            TextView clear = bigButton("清除", p.soft, p.danger);
            clear.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { clearWatermark(); }
            });
            imgBtnRow.addView(Ui.hspacer(this, 8));
            imgBtnRow.addView(clear, new LinearLayout.LayoutParams(Ui.dp(this, 76), Ui.dp(this, 44)));
        }
        imgCard.addView(imgBtnRow);
        watermarkStatus = Ui.tv(this, st.watermarkBitmap == null ? "还没有导入透明水印"
                : "已导入：" + st.watermarkUri, 11.5f, p.sub);
        Ui.pad(watermarkStatus, this, 0, 6, 0, 0);
        imgCard.addView(watermarkStatus);
        imgCard.addView(slider("图片透明度", 0, 100, st.watermarkAlpha, "%", new IntListener() {
            @Override public void onChange(int v) { st.watermarkAlpha = v; saveSettings(); invalidate(); }
        }));
        imgCard.addView(slider("图片宽度", 5, 80, st.watermarkSize, "%", new IntListener() {
            @Override public void onChange(int v) { st.watermarkSize = v; saveSettings(); invalidate(); }
        }));
        imgCard.addView(slider("图片旋转", -90, 90, (int) st.watermarkRotation, "°", new IntListener() {
            @Override public void onChange(int v) { st.watermarkRotation = v; saveSettings(); invalidate(); }
        }));
        imgCard.addView(label("图片位置"));
        LinearLayout imgPos = Ui.row(this);
        imgPos.addView(imgPosChoice("左上", 0));
        imgPos.addView(imgPosChoice("居中", 1));
        imgPos.addView(imgPosChoice("右下", 2));
        imgPos.addView(imgPosChoice("平铺", 3));
        imgCard.addView(imgPos);
        controlsCol.addView(imgCard);

        // 自研防伪
        LinearLayout selfCard = card();
        selfCard.addView(section("自研防伪层", "主水印偏移/角度由指纹推导；边缘微文和指纹点阵可单独关掉"));
        LinearLayout algoRow = Ui.row(this);
        algoRow.addView(algoChoice("三重锁", 0));
        algoRow.addView(algoChoice("指纹点阵", 1));
        algoRow.addView(algoChoice("斜纹阵列", 2));
        selfCard.addView(algoRow);
        TextView fp = Ui.tv(this, "唯一指纹：" + (st.fingerprint.length() == 0
                ? "导入素材后生成" : st.fingerprint), 11, p.sub);
        Ui.pad(fp, this, 0, 5, 0, 2);
        selfCard.addView(fp);
        controlsCol.addView(selfCard);

        // 摩尔纹
        LinearLayout moCard = card();
        moCard.addView(section("摩尔纹（上层）", "真正的双频干涉：同心环或交叉光栅，透明度、粗细、密度、范围和叠加都可调"));
        moCard.addView(label("摩尔纹形态"));
        LinearLayout moStyleRow = Ui.row(this);
        moStyleRow.addView(moireStyleChoice("织物斜纹", 0));
        moStyleRow.addView(moireStyleChoice("交叉网纹", 1));
        moCard.addView(moStyleRow);
        LinearLayout moStyleRow2 = Ui.row(this);
        moStyleRow2.addView(moireStyleChoice("径向干涉", 2));
        moStyleRow2.addView(moireStyleChoice("波纹干涉", 3));
        moCard.addView(moStyleRow2);
        TextView randomize = bigButton("随机刷新纹理", p.soft, p.primaryDark);
        randomize.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                st.moireSeed = new java.util.Random().nextInt(0x7fffffff);
                saveSettings();
                invalidate();
            }
        });
        Ui.pad(randomize, this, 0, 8, 0, 2);
        moCard.addView(randomize);
        moCard.addView(slider("摩尔纹透明度", 0, 100, st.moireAlpha, "%", new IntListener() {
            @Override public void onChange(int v) { st.moireAlpha = v; saveSettings(); invalidate(); }
        }));
        moCard.addView(slider("线条粗细", 1, 12, st.moireThickness, "px", new IntListener() {
            @Override public void onChange(int v) { st.moireThickness = v; saveSettings(); invalidate(); }
        }));
        moCard.addView(slider("缩放密度", 50, 200, (int) (st.moireScale * 100), "%", new IntListener() {
            @Override public void onChange(int v) { st.moireScale = v / 100f; saveSettings(); invalidate(); }
        }));
        moCard.addView(label("覆盖范围"));
        LinearLayout coverRow = Ui.row(this);
        coverRow.addView(moireCoverChoice("全屏", 0));
        coverRow.addView(moireCoverChoice("上半", 1));
        coverRow.addView(moireCoverChoice("右下", 2));
        coverRow.addView(moireCoverChoice("中间", 3));
        moCard.addView(coverRow);
        moCard.addView(label("摩尔纹覆盖方式"));
        LinearLayout moBlendRow = Ui.row(this);
        moBlendRow.addView(moireBlendChoice("正常", 0));
        moBlendRow.addView(moireBlendChoice("正片叠底", 1));
        moBlendRow.addView(moireBlendChoice("滤色", 2));
        moBlendRow.addView(moireBlendChoice("叠加", 3));
        moCard.addView(moBlendRow);
        moCard.addView(label("摩尔纹颜色"));
        LinearLayout moColorRow = Ui.row(this);
        moColorRow.addView(colorChip("青", 0xFF37E8C4, new View.OnClickListener() {
            @Override public void onClick(View v) { st.moireColor = 0xFF37E8C4; refreshCards(); }
        }));
        moColorRow.addView(colorChip("白", 0xFFFFFFFF, new View.OnClickListener() {
            @Override public void onClick(View v) { st.moireColor = 0xFFFFFFFF; refreshCards(); }
        }));
        moColorRow.addView(colorChip("紫", 0xFFB27CFF, new View.OnClickListener() {
            @Override public void onClick(View v) { st.moireColor = 0xFFB27CFF; refreshCards(); }
        }));
        moColorRow.addView(colorChip("黑", 0xFF151515, new View.OnClickListener() {
            @Override public void onClick(View v) { st.moireColor = 0xFF151515; refreshCards(); }
        }));
        moCard.addView(moColorRow);
        controlsCol.addView(moCard);

        // 导出
        LinearLayout exportCard = card();
        exportCard.addView(section("导出", "水印先合成静态图层，整段只生成一次；可单独选分辨率和帧率"));
        exportCard.addView(label("导出分辨率"));
        LinearLayout resRow = Ui.row(this);
        resRow.addView(resChoice("原画质", 0));
        resRow.addView(resChoice("1080p", 1));
        resRow.addView(resChoice("720p", 2));
        resRow.addView(resChoice("180p", 3));
        exportCard.addView(resRow);

        exportCard.addView(label("导出帧率"));
        LinearLayout fpsRow1 = Ui.row(this);
        fpsRow1.addView(fpsChoice("原帧率", 0));
        fpsRow1.addView(fpsChoice("10", 10));
        fpsRow1.addView(fpsChoice("15", 15));
        exportCard.addView(fpsRow1);
        LinearLayout fpsRow2 = Ui.row(this);
        fpsRow2.addView(fpsChoice("20", 20));
        fpsRow2.addView(fpsChoice("30", 30));
        fpsRow2.addView(fpsChoice("45", 45));
        exportCard.addView(fpsRow2);

        statusText = Ui.tv(this, "先导入素材，再按上面的参数实时预览。", 12.5f, p.sub);
        exportCard.addView(statusText);
        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setVisibility(View.GONE);
        Ui.pad(progress, this, 0, 8, 0, 0);
        exportCard.addView(progress);
        exportText = bigButton("保存到相册", p.primaryDark, Color.WHITE);
        exportText.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { export(); }
        });
        Ui.pad(exportText, this, 0, 10, 0, 0);
        exportCard.addView(exportText, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 46)));
        TextView note = Ui.tv(this, "按上面选择的分辨率和帧率重编码；文字/图片/防伪/摩尔纹按开关合成后写进导出文件。",
                11.5f, p.sub);
        Ui.pad(note, this, 0, 10, 0, 0);
        exportCard.addView(note);
        TextView exportLayer = bigButton("导出透明水印 PNG", p.soft, p.primaryDark);
        exportLayer.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { exportWatermarkPng(); }
        });
        Ui.pad(exportLayer, this, 0, 8, 0, 0);
        exportCard.addView(exportLayer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 44)));
        TextView layerHint = Ui.tv(this, "透明底图层，可直接拿到剪映等其他软件里叠加，不用等整段视频重编码。",
                11.5f, p.sub);
        Ui.pad(layerHint, this, 0, 4, 0, 0);
        exportCard.addView(layerHint);
        if (Build.VERSION.SDK_INT >= 30 && !android.os.Environment.isExternalStorageManager()) {
            TextView allFiles = bigButton("授予所有文件访问权限", p.soft, p.primaryDark);
            allFiles.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { requestAllFilesAccess(); }
            });
            Ui.pad(allFiles, this, 0, 8, 0, 0);
            exportCard.addView(allFiles, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 44)));
        }
        controlsCol.addView(exportCard);

        if (landscape) {
            // 横屏：预览固定在左侧，右侧功能区独立滚动，鼠标/手指只滚右边。
            page.removeView(previewCol);
            page.removeView(controlsCol);
            LinearLayout root = new LinearLayout(this);
            root.setOrientation(LinearLayout.HORIZONTAL);
            root.setBackgroundColor(p.bg);
            root.setPadding(Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12));
            int screen = getResources().getDisplayMetrics().widthPixels;
            int leftW = Math.round((screen - Ui.dp(this, 36)) * 0.46f);
            root.addView(previewCol, new LinearLayout.LayoutParams(
                    leftW, ViewGroup.LayoutParams.WRAP_CONTENT));
            ScrollView right = new ScrollView(this);
            right.setFillViewport(true);
            right.setVerticalScrollBarEnabled(true);
            right.addView(controlsCol, new ScrollView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
            rlp.leftMargin = Ui.dp(this, 8);
            root.addView(right, rlp);
            rightScroll = right;
            setContentView(root);
        }

        if (sourceUri != null) {
            if (video) loadVideo(sourceUri); else loadImage(sourceUri);
        }
    }

    // ---------- UI 小件 ----------

    private LinearLayout card() {
        LinearLayout c = Ui.col(this);
        c.setBackground(round(p.card, 18));
        Ui.pad(c, this, 15, 15, 15, 15);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, 12);
        c.setLayoutParams(lp);
        return c;
    }

    private LinearLayout section(String title, String sub) {
        LinearLayout l = Ui.col(this);
        l.addView(Ui.tv(this, title, 16, p.text, true));
        TextView s = Ui.tv(this, sub, 11.5f, p.sub);
        Ui.pad(s, this, 0, 3, 0, 8);
        l.addView(s);
        return l;
    }

    private TextView label(String s) {
        TextView t = Ui.tv(this, s, 12.5f, p.text, true);
        Ui.pad(t, this, 0, 10, 0, 2);
        return t;
    }

    private LinearLayout toggleRow(String title, String sub, boolean on,
                                   CompoundButton.OnCheckedChangeListener l) {
        LinearLayout row = Ui.row(this);
        LinearLayout col = Ui.col(this);
        col.addView(Ui.tv(this, title, 13, p.text, true));
        TextView s = Ui.tv(this, sub, 11, p.sub);
        Ui.pad(s, this, 0, 2, 0, 0);
        col.addView(s);
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Switch sw = new TrSwitch(this);
        sw.setChecked(on);
        sw.setOnCheckedChangeListener(l);
        row.addView(sw);
        Ui.pad(row, this, 0, 8, 0, 6);
        return row;
    }

    private TextView chip(String text, boolean on, View.OnClickListener l) {
        TextView t = Ui.tv(this, text, 12.5f, on ? p.primaryDark : p.text, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(round(on ? p.soft : 0x00000000, 14));
        Ui.pad(t, this, 10, 6, 10, 6);
        t.setOnClickListener(l);
        return t;
    }

    private TextView choice(String text, boolean on, View.OnClickListener l) {
        TextView t = Ui.tv(this, text, 12, on ? p.primaryDark : p.sub, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(round(on ? p.soft : 0x00000000, 12));
        Ui.pad(t, this, 10, 6, 10, 6);
        t.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.rightMargin = Ui.dp(this, 4);
        t.setLayoutParams(lp);
        return t;
    }

    private TextView layoutChoice(String s, final int mode) {
        return choice(s, st.textLayout == mode, new View.OnClickListener() {
            @Override public void onClick(View v) {
                st.textLayout = mode; refreshCards();
            }
        });
    }

    private TextView blendChoice(String s, final int mode) {
        return choice(s, st.textBlend == mode, new View.OnClickListener() {
            @Override public void onClick(View v) { st.textBlend = mode; refreshCards(); }
        });
    }

    private TextView resChoice(String s, final int mode) {
        return choice(s, st.exportResolution == mode, new View.OnClickListener() {
            @Override public void onClick(View v) { st.exportResolution = mode; refreshCards(); }
        });
    }

    private TextView fpsChoice(String s, final int fps) {
        return choice(s, st.exportFps == fps, new View.OnClickListener() {
            @Override public void onClick(View v) { st.exportFps = fps; refreshCards(); }
        });
    }

    private TextView imgPosChoice(String s, final int pos) {
        return choice(s, st.watermarkPos == pos, new View.OnClickListener() {
            @Override public void onClick(View v) { st.watermarkPos = pos; refreshCards(); }
        });
    }

    private TextView algoChoice(String s, final int mode) {
        return choice(s, st.algorithm == mode, new View.OnClickListener() {
            @Override public void onClick(View v) { st.algorithm = mode; refreshCards(); }
        });
    }

    private TextView moireStyleChoice(String s, final int mode) {
        return choice(s, st.moireStyle == mode, new View.OnClickListener() {
            @Override public void onClick(View v) { st.moireStyle = mode; refreshCards(); }
        });
    }

    private TextView moireCoverChoice(String s, final int mode) {
        return choice(s, st.moireCover == mode, new View.OnClickListener() {
            @Override public void onClick(View v) { st.moireCover = mode; refreshCards(); }
        });
    }

    private TextView moireBlendChoice(String s, final int mode) {
        return choice(s, st.moireBlend == mode, new View.OnClickListener() {
            @Override public void onClick(View v) { st.moireBlend = mode; refreshCards(); }
        });
    }

    private TextView colorChip(String s, int color, View.OnClickListener l) {
        TextView t = Ui.tv(this, s, 11, color, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(round(0x33000000, 10));
        Ui.pad(t, this, 8, 5, 8, 5);
        t.setOnClickListener(l);
        return t;
    }

    private TextView bigButton(String s, int fill, int color) {
        TextView t = Ui.tv(this, s, 13, color, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(round(fill, 14));
        t.setOnClickListener(null);
        return t;
    }

    private GradientDrawable round(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(Ui.dp(this, radius));
        return g;
    }

    private void invalidate() {
        if (overlay != null) overlay.invalidate();
    }

    private void refreshCards() {
        final int keepY = currentScrollY();
        final int vpos = videoView != null ? videoView.getCurrentPosition() : 0;
        final boolean vplay = videoView != null && videoView.isPlaying();
        saveSettings();
        final Uri keep = sourceUri;
        final boolean wasVideo = video;
        build();
        if (keep != null) {
            sourceUri = keep;
            if (wasVideo) {
                loadVideo(keep);
                if (videoView != null) {
                    videoView.seekTo(vpos);
                    if (vplay) {
                        videoView.start();
                        if (videoToggle != null) videoToggle.setText("暂停");
                    } else {
                        videoView.pause();
                        if (videoToggle != null) videoToggle.setText("播放");
                    }
                }
            } else loadImage(keep);
        }
        ui.post(new Runnable() {
            @Override public void run() {
                ScrollView target = rightScroll != null ? rightScroll : pageScroll;
                if (target != null) target.scrollTo(0, keepY);
            }
        });
    }

    private int currentScrollY() {
        if (rightScroll != null) return rightScroll.getScrollY();
        if (pageScroll != null) return pageScroll.getScrollY();
        return 0;
    }

    private LinearLayout slider(String title, int min, int max, int value, String suffix,
                                final IntListener l) {
        LinearLayout box = Ui.col(this);
        Ui.pad(box, this, 0, 9, 0, 0);
        LinearLayout head = Ui.row(this);
        TextView t = Ui.tv(this, title, 12.5f, p.text, true);
        final TextView v = Ui.tv(this, value + suffix, 12.5f, p.primaryDark, true);
        head.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(v);
        box.addView(head);
        SeekBar bar = new SeekBar(this);
        bar.setMax(max - min);
        bar.setProgress(value - min);
        bar.setProgressTintList(android.content.res.ColorStateList.valueOf(p.primary));
        bar.setThumbTintList(android.content.res.ColorStateList.valueOf(p.primary));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                int val = min + progress;
                v.setText(val + suffix);
                if (fromUser) l.onChange(val);
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        box.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 34)));
        return box;
    }

    private void setTheme(String mode) {
        sp.edit().putString("theme", mode).apply();
        recreate();
    }

    private void applyPreviewHeight() {
        if (previewBox == null) return;
        ViewGroup.LayoutParams lp = previewBox.getLayoutParams();
        if (lp == null) return;
        lp.height = Ui.dp(this, previewHeight);
        previewBox.setLayoutParams(lp);
    }

    private void applyPreviewWidth() {
        if (previewBox == null) return;
        View parent = (View) previewBox.getParent();
        if (parent == null || parent.getWidth() <= 0) return;
        ViewGroup.LayoutParams lp = previewBox.getLayoutParams();
        if (lp == null) return;
        int content = Math.max(Ui.dp(this, 120), parent.getWidth() - Ui.dp(this, 30));
        lp.width = Math.max(Ui.dp(this, 120), Math.round(content * previewWidthPct / 100f));
        if (lp instanceof LinearLayout.LayoutParams) {
            ((LinearLayout.LayoutParams) lp).gravity = Gravity.CENTER_HORIZONTAL;
        }
        previewBox.setLayoutParams(lp);
    }

    /** 按素材原始长宽比自动适配预览框：只决定显示大小，不改变素材比例。 */
    private void applyPreviewAspect() {
        if (previewBox == null || srcW <= 0 || srcH <= 0) return;
        previewBox.post(new Runnable() {
            @Override
            public void run() {
                if (previewBox == null) return;
                View parent = (View) previewBox.getParent();
                if (parent == null || parent.getWidth() <= 0) return;
                int availW = Math.max(Ui.dp(MainActivity.this, 120),
                        parent.getWidth() - Ui.dp(MainActivity.this, 30));
                int maxH = Ui.dp(MainActivity.this, landscape ? 360 : 560);
                float scale = Math.min(availW / (float) srcW, maxH / (float) srcH);
                int w = Math.max(1, Math.round(srcW * scale));
                int h = Math.max(1, Math.round(srcH * scale));
                ViewGroup.LayoutParams lp = previewBox.getLayoutParams();
                lp.width = w;
                lp.height = h;
                if (lp instanceof LinearLayout.LayoutParams) {
                    ((LinearLayout.LayoutParams) lp).gravity = Gravity.CENTER_HORIZONTAL;
                }
                previewBox.setLayoutParams(lp);
                previewHeight = Math.round(h / getResources().getDisplayMetrics().density);
            }
        });
    }

    // ---------- 导入 ----------

    private void pickMedia() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"video/*", "image/*"});
        startActivityForResult(i, REQ_PICK);
    }

    private void pickWatermark() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("image/*");
        startActivityForResult(i, REQ_PICK_WATERMARK);
    }

    private void clearWatermark() {
        st.watermarkUri = "";
        st.watermarkBitmap = null;
        st.imageEnabled = false;
        saveSettings();
        refreshCards();
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null || data.getData() == null) return;
        if (req == REQ_PICK_WATERMARK) {
            Uri u = data.getData();
            try { getContentResolver().takePersistableUriPermission(u,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION); } catch (Throwable ignored) {}
            st.watermarkUri = u.toString();
            st.imageEnabled = true;
            loadWatermarkBitmap();
            saveSettings();
            refreshCards();
            return;
        }
        if (req != REQ_PICK) return;
        sourceUri = data.getData();
        try { getContentResolver().takePersistableUriPermission(sourceUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION); } catch (Throwable ignored) {}
        String mime = getContentResolver().getType(sourceUri);
        video = mime != null && mime.startsWith("video");
        if (mime == null || !(mime.startsWith("video") || mime.startsWith("image"))) {
            // 部分文件提供方返回 application/octet-stream，按媒体元数据判断，避免把视频当图片导出。
            android.media.MediaMetadataRetriever probe = new android.media.MediaMetadataRetriever();
            try {
                probe.setDataSource(this, sourceUri);
                String w = probe.extractMetadata(
                        android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH);
                String d = probe.extractMetadata(
                        android.media.MediaMetadataRetriever.METADATA_KEY_DURATION);
                video = w != null && d != null;
            } catch (Throwable ignored) {
            } finally {
                try { probe.release(); } catch (Throwable ignored) {}
            }
        }
        srcName = queryName(sourceUri);
        st.fingerprint = Integer.toHexString((sourceUri.toString() + srcName
                + System.currentTimeMillis()).hashCode());
        saveSettings();
        if (video) loadVideo(sourceUri); else loadImage(sourceUri);
    }

    private String queryName(Uri uri) {
        Cursor c = null;
        try {
            c = getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME},
                    null, null, null);
            if (c != null && c.moveToFirst()) return c.getString(0);
        } catch (Throwable ignored) {}
        finally { if (c != null) c.close(); }
        return "素材";
    }

    private void loadVideo(Uri uri) {
        try {
            android.media.MediaMetadataRetriever mmr = new android.media.MediaMetadataRetriever();
            mmr.setDataSource(this, uri);
            String dur = mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION);
            durationMs = dur == null ? 0 : Long.parseLong(dur);
            int w = parseInt(mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH), 0);
            int h = parseInt(mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT), 0);
            int rotation = parseInt(mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION), 0);
            if (rotation == 90 || rotation == 270) { int t = w; w = h; h = t; }
            srcW = w; srcH = h;
            mmr.release();
        } catch (Throwable ignored) {
            srcW = 0; srcH = 0;
        }
        previewBox.removeAllViews();
        videoView = new VideoView(this);
        previewBox.addView(videoView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        overlay = new ProtectionView(this, st);
        overlay.setSource(srcW, srcH);
        previewBox.addView(overlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        videoView.setVideoURI(uri);
        videoView.setOnPreparedListener(new android.media.MediaPlayer.OnPreparedListener() {
            @Override public void onPrepared(android.media.MediaPlayer mp) {
                mp.setLooping(true);
                videoView.start();
                if (videoToggle != null) {
                    videoToggle.setVisibility(View.VISIBLE);
                    videoToggle.setText("暂停");
                }
            }
        });
        videoView.setOnErrorListener(new android.media.MediaPlayer.OnErrorListener() {
            @Override public boolean onError(android.media.MediaPlayer mp, int what, int extra) {
                toast("视频预览失败：" + what);
                return true;
            }
        });
        metaText.setText(String.format(Locale.CHINA, "尺寸：%d × %d    时长：%s    类型：视频\n%s",
                srcW, srcH, time(durationMs), srcName));
        statusText.setText("已导入视频；导出按选择的分辨率/帧率重编码。");
        applyPreviewAspect();
    }

    private void loadImage(Uri uri) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        InputStream in = null;
        try {
            in = getContentResolver().openInputStream(uri);
            BitmapFactory.decodeStream(in, null, o);
        } catch (Throwable ignored) {
        } finally {
            try { if (in != null) in.close(); } catch (Throwable ignored) {}
        }
        srcW = o.outWidth; srcH = o.outHeight;
        previewBox.removeAllViews();
        imageView = new ImageView(this);
        imageView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        previewBox.addView(imageView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        overlay = new ProtectionView(this, st);
        overlay.setSource(srcW, srcH);
        previewBox.addView(overlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (videoToggle != null) videoToggle.setVisibility(View.GONE);
        try { imageView.setImageURI(uri); } catch (Throwable ignored) {}
        metaText.setText(String.format(Locale.CHINA, "尺寸：%d × %d    类型：图片\n%s",
                srcW, srcH, srcName));
        statusText.setText("已导入图片，可以直接保存 PNG；各层按开关叠加。");
        applyPreviewAspect();
    }

    private int parseInt(String s, int d) {
        try { return s == null ? d : Integer.parseInt(s); } catch (Throwable ignored) { return d; }
    }

    private String time(long ms) {
        long s = Math.max(0, ms / 1000);
        return String.format(Locale.CHINA, "%02d:%02d", s / 60, s % 60);
    }

    // ---------- 导出 ----------

    private long sourceBytes(Uri uri) {
        if (uri == null) return 0;
        try {
            android.database.Cursor c = getContentResolver().query(uri,
                    new String[]{android.provider.OpenableColumns.SIZE}, null, null, null);
            if (c != null) {
                try {
                    if (c.moveToFirst()) return c.getLong(0);
                } finally { c.close(); }
            }
        } catch (Throwable ignored) {}
        return 0;
    }

    private void export() {
        if (sourceUri == null) { toast("先导入视频或图片"); return; }
        long bytes = sourceBytes(sourceUri);
        long free = 0;
        try {
            java.io.File dir = getExternalFilesDir(null);
            free = dir == null ? 0 : dir.getUsableSpace();
        } catch (Throwable ignored) {}
        if (bytes > 0 && free > 0 && free < bytes * 2L) {
            toast("可用空间不足：源文件 " + bytes / 1024 / 1024 + " MB，导出需要约 "
                    + bytes * 2L / 1024 / 1024 + " MB，当前只剩 " + free / 1024 / 1024 + " MB");
            return;
        }
        if (Build.VERSION.SDK_INT <= 28 && checkSelfPermission(
                android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.WRITE_EXTERNAL_STORAGE}, REQ_WRITE);
            return;
        }
        saveSettings();
        progress.setIndeterminate(false);
        progress.setVisibility(View.VISIBLE);
        progress.setProgress(0);
        exportText.setEnabled(false);
        exportText.setText("正在处理…");
        if (!video) exportImage(); else exportVideo();
    }

    private void exportWatermarkPng() {
        final int w = srcW > 0 ? srcW : 1080;
        final int h = srcH > 0 ? srcH : 1920;
        progress.setIndeterminate(false);
        progress.setVisibility(View.VISIBLE);
        progress.setProgress(3);
        statusText.setText("正在按素材比例 " + w + " × " + h + " 生成透明水印…");
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    ui.post(new Runnable() { @Override public void run() {
                        progress.setProgress(15);
                        statusText.setText("正在合成水印图层…");
                    }});
                    Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                    Canvas c = new Canvas(bmp);
                    st.previewMode = true;
                    OverlayRenderer.draw(c, w, h, st);
                    st.previewMode = false;
                    ui.post(new Runnable() { @Override public void run() {
                        progress.setProgress(55);
                        statusText.setText("正在写入 PNG…");
                    }});
                    File tmp = new File(getCacheDir(), "vw_layer.png");
                    FileOutputStream fos = new FileOutputStream(tmp);
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, fos);
                    fos.close();
                    bmp.recycle();
                    ui.post(new Runnable() { @Override public void run() {
                        progress.setProgress(85);
                        statusText.setText("正在保存到相册…");
                    }});
                    MediaProcessor.saveToGallery(MainActivity.this, tmp, false);
                    tmp.delete();
                    ui.post(new Runnable() { @Override public void run() {
                        progress.setProgress(100);
                        progress.setVisibility(View.GONE);
                        toast("透明水印已保存到相册：Pictures/视频水印摩尔纹保护");
                        statusText.setText("透明水印 PNG 已保存，可直接拿去其他软件叠加。");
                    }});
                } catch (Throwable t) {
                    st.previewMode = false;
                    fail(t);
                }
            }
        }, "vw-layer-export").start();
    }

    private void exportImage() {
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    ui.post(new Runnable() { @Override public void run() {
                        progress.setProgress(10);
                        statusText.setText("正在读取图片…");
                    }});
                    Bitmap src = MediaStore.Images.Media.getBitmap(getContentResolver(), sourceUri);
                    Bitmap out = Bitmap.createBitmap(src.getWidth(), src.getHeight(), Bitmap.Config.ARGB_8888);
                    Canvas c = new Canvas(out);
                    c.drawBitmap(src, 0, 0, null);
                    OverlayRenderer.draw(c, out.getWidth(), out.getHeight(), st);
                    ui.post(new Runnable() { @Override public void run() {
                        progress.setProgress(55);
                        statusText.setText("正在写入 PNG…");
                    }});
                    File tmp = new File(getCacheDir(), "vw_image.png");
                    FileOutputStream fos = new FileOutputStream(tmp);
                    out.compress(Bitmap.CompressFormat.PNG, 100, fos);
                    fos.close();
                    ui.post(new Runnable() { @Override public void run() {
                        progress.setProgress(85);
                        statusText.setText("正在保存到相册…");
                    }});
                    String saved = MediaProcessor.saveToGallery(MainActivity.this, tmp, false);
                    tmp.delete();
                    ui.post(new Runnable() { @Override public void run() {
                        done("图片已导出：" + saved + "\n相册：Pictures/视频水印摩尔纹保护");
                    }});
                } catch (Throwable t) {
                    fail(t);
                }
            }
        }, "vw-image-export").start();
    }

    private void exportVideo() {
        final File tmp = new File(getCacheDir(), "vw_video.mp4");
        if (tmp.exists()) tmp.delete();
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    MediaProcessor.process(MainActivity.this, sourceUri, st, tmp,
                            new MediaProcessor.Listener() {
                        @Override public void progress(int percent, String message) {
                            ui.post(new Runnable() { @Override public void run() {
                                progress.setProgress(Math.max(0, Math.min(100, percent)));
                                statusText.setText(message);
                            }});
                        }
                    });
                    MediaProcessor.verifyVideo(tmp);
                    String saved = MediaProcessor.saveToGallery(MainActivity.this, tmp, true);
                    long size = tmp.length();
                    tmp.delete();
                    final String msg = "视频已导出：" + saved + "（"
                            + String.format(Locale.CHINA, "%.1f", size / 1048576f)
                            + " MB，水印已烧进画面）\n相册：Movies/视频水印摩尔纹保护";
                    ui.post(new Runnable() { @Override public void run() {
                        done(msg);
                    }});
                } catch (Throwable t) {
                    fail(t);
                }
            }
        }, "vw-video-export").start();
    }

    private void done(String msg) {
        progress.setProgress(100);
        progress.setVisibility(View.GONE);
        exportText.setEnabled(true);
        exportText.setText("保存到相册");
        statusText.setText(msg);
        toast(msg);
    }

    private void fail(final Throwable t) {
        ui.post(new Runnable() { @Override public void run() {
            progress.setIndeterminate(false);
            progress.setVisibility(View.GONE);
            exportText.setEnabled(true);
            exportText.setText("保存到相册");
            String m = t == null ? "未知错误" : (t.getMessage() == null
                    ? t.getClass().getSimpleName() : t.getMessage());
            statusText.setText("导出失败：" + m);
            toast("导出失败：" + m);
        }});
    }

    private void toast(String s) { Tr.toast(this, s, Toast.LENGTH_LONG).show(); }

    private void requestMediaPermissions() {
        String[] perms;
        if (Build.VERSION.SDK_INT >= 33) {
            perms = new String[]{
                    android.Manifest.permission.READ_MEDIA_IMAGES,
                    android.Manifest.permission.READ_MEDIA_VIDEO,
                    android.Manifest.permission.READ_MEDIA_AUDIO
            };
        } else if (Build.VERSION.SDK_INT <= 28) {
            perms = new String[]{
                    android.Manifest.permission.READ_EXTERNAL_STORAGE,
                    android.Manifest.permission.WRITE_EXTERNAL_STORAGE
            };
        } else {
            perms = new String[]{android.Manifest.permission.READ_EXTERNAL_STORAGE};
        }
        boolean need = false;
        for (String perm : perms) {
            if (checkSelfPermission(perm) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                need = true;
                break;
            }
        }
        if (need) requestPermissions(perms, REQ_MEDIA);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_MEDIA) {
            boolean all = true;
            for (int r : grantResults) if (r != android.content.pm.PackageManager.PERMISSION_GRANTED) all = false;
            toast(all ? "媒体权限已授予" : "有权限被拒绝，导入仍可用系统选择器");
        }
    }

    private void requestAllFilesAccess() {
        if (Build.VERSION.SDK_INT < 30) {
            toast("当前系统不需要单独授予所有文件访问权限");
            return;
        }
        try {
            Intent i = new Intent(android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivity(i);
        } catch (Throwable t) {
            try {
                startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
            } catch (Throwable ignored) { toast("无法打开所有文件访问设置"); }
        }
    }

    @Override protected void onPause() {
        super.onPause();
        if (videoView != null && videoView.isPlaying()) {
            videoView.pause();
            if (videoToggle != null) videoToggle.setText("播放");
        }
    }

    @Override public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        // Manifest 接管了旋转；这里主动重建，保证横屏/竖屏都能重新排版。
        build();
    }
}
