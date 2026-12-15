package com.clearblue.metaldetect;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.CheckBox;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * 金属探测：真实读取手机三轴磁力计 + 加速度计 + 陀螺仪。
 *
 * 关键点：
 * - B = |m - hardIronOffset|，硬铁偏移由 8 字校准得到；
 * - 倾斜/快速移动时暂停报警，避免手机姿态变化被误判成金属；
 * - 连续 3 个采样点超阈值才确认，回落到阈值 72% 以下才解除；
 * - 所有读数来自真实传感器；没有磁力计会直接说明，不伪造数据。
 */
public class MainActivity extends Activity implements SensorEventListener {

    private static final int CAL_NONE = 0;
    private static final int CAL_BASELINE = 1;
    private static final int CAL_FIG8 = 2;

    private int BG, CARD, TEXT, SUB, PRIMARY, PRIMARY_DARK, PRIMARY_LIGHT;
    private int LINE, DANGER, WARN, SOFT, SOFT2, CHIP_OK, CHIP_BAD;
    private boolean night;

    private SharedPreferences sp;
    private SensorManager sm;
    private Sensor magnet, accel, gyro;
    private boolean sensorOk, accelOk, gyroOk, sensorsRegistered;

    private boolean running = true;
    private boolean soundOn = true;
    private boolean vibrateOn = true;
    private boolean autoBaseline = true;
    private boolean adaptiveNoise = true;
    private boolean histPaused = false;
    private boolean handMode = false;

    private float threshold = 25f;
    private float smooth;
    private float baseline;
    private float peak;
    private float noiseFloor;
    private int hits;
    private int accuracy = -1;

    private float x, y, z;
    private float offX, offY, offZ;
    private boolean hasOffsets;
    private boolean hasMagSample;

    private int calMode = CAL_NONE;
    private int calToken, fig8Token;
    private long calStart;
    private float calSum;
    private int calCount;

    private long fig8Start;
    private int fig8Count;
    private float minX = Float.MAX_VALUE, maxX = -Float.MAX_VALUE;
    private float minY = Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
    private float minZ = Float.MAX_VALUE, maxZ = -Float.MAX_VALUE;

    private long poseUntil, motionUntil, lastMotionAt, tiltRecoverUntil, lastTiltAt;
    private boolean hasPose;
    private float refGX, refGY, refGZ;

    private int overCount, releaseCount;
    private boolean armed;
    private long lastHitAt;
    private long lastRepeatAlertAt;
    private long lastChartAt;
    private long lastUiAt;

    private long sessionStart, sessionEnd;
    private int sessionHits;
    private float sessionPeak;
    private final List<Hit> events = new ArrayList<>();

    private TextView statusChip, deltaText, unitText, stateText, bText, b0Text, xyzText, peakText, hitsText;
    private TextView thresholdValue, calibrateText, startText, fig8Text, sensorInfo, sessionText, timelineText;
    private TextView histInfo, histWindowBtn, histPauseBtn, offsetText;
    private FieldMeterView meter;
    private HistoryView history;
    private SeekBar thresholdBar;
    private TextView[] presetViews = new TextView[3];
    private CheckBox soundBox, vibrateBox, autoBox, adaptiveBox;
    private LinearLayout page, bottomBar;
    private TextView landscapeBtn, handBtn, helpBtn, themeBtn;
    private View flashOverlay;
    private final List<TextView> startViews = new ArrayList<>();
    private ToneGenerator tone;
    private Vibrator vibrator;
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        
        SpringStyle.install(this);
if (LocaleHelper.applyIntent(this, getIntent())) { recreate(); return; }
        palette();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        sp = getSharedPreferences("metal", MODE_PRIVATE);
        tone = new ToneGenerator(AudioManager.STREAM_NOTIFICATION, 78);
        vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        sm = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        magnet = sm == null ? null : sm.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD);
        accel = sm == null ? null : sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        gyro = sm == null ? null : sm.getDefaultSensor(Sensor.TYPE_GYROSCOPE);
        sensorOk = magnet != null;
        accelOk = accel != null;
        gyroOk = gyro != null;

        threshold = sp.getInt("threshold", 25);
        soundOn = sp.getBoolean("sound", true);
        vibrateOn = sp.getBoolean("vibrate", true);
        autoBaseline = sp.getBoolean("auto", true);
        adaptiveNoise = sp.getBoolean("adaptive", true);
        handMode = sp.getBoolean("hand", false);
        hasOffsets = sp.getBoolean("has_offsets", false);
        offX = sp.getFloat("off_x", 0f);
        offY = sp.getFloat("off_y", 0f);
        offZ = sp.getFloat("off_z", 0f);

        buildUi();
        if (!sensorOk) {
            toast("这台设备没有磁力计，无法探测金属");
        } else {
            startDetection(true);
        }
        maybeGuide();
    }

    private void palette() {
        String mode = getSharedPreferences("metal", MODE_PRIVATE).getString("theme", "auto");
        night = "dark".equals(mode) || (!"light".equals(mode)
                && (getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES);
        if (night) {
            BG = 0xFF0F1614;
            CARD = 0xFF16211D;
            TEXT = 0xFFFFFFFF;
            SUB = 0xFFB3C9C1;
            PRIMARY = 0xFF57DFB8;
            PRIMARY_DARK = 0xFF0E8F6D;
            PRIMARY_LIGHT = 0xFF9CF2D9;
            LINE = 0xFF253B34;
            DANGER = 0xFFFF6B6B;
            WARN = 0xFFF3B63F;
            SOFT = 0xFF1D2B26;
            SOFT2 = 0xFF233A33;
            CHIP_OK = 0xFF17332B;
            CHIP_BAD = 0xFF3A2021;
        } else {
            BG = 0xFFF2FBF8;
            CARD = 0xFFFFFFFF;
            TEXT = 0xFF0B1A16;
            SUB = 0xFF5A6B66;
            PRIMARY = 0xFF16B98C;
            PRIMARY_DARK = 0xFF0E8F6D;
            PRIMARY_LIGHT = 0xFF57DFB8;
            LINE = 0xFFD6EFE6;
            DANGER = 0xFFE5484D;
            WARN = 0xFFF3A127;
            SOFT = 0xFFEAF7F2;
            SOFT2 = 0xFFDDF3EB;
            CHIP_OK = 0xFFE2F7EF;
            CHIP_BAD = 0xFFFFECEC;
        }
    }

    @Override protected void onResume() {
                super.onResume();
        if (((android.view.ViewGroup) findViewById(android.R.id.content)).getChildCount() == 0) return;
        if (sensorOk && running) registerSensors();
    }

    @Override protected void onPause() {
        unregisterSensors();
        super.onPause();
    }

    @Override protected void onDestroy() {
        unregisterSensors();
        if (tone != null) tone.release();
        super.onDestroy();
    }

    @Override public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        boolean newNight = (newConfig.uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        String mode = getSharedPreferences("metal", MODE_PRIVATE).getString("theme", "auto");
        if ("auto".equals(mode) && newNight != night) {
            recreate();
            return;
        }
        updateOrientationLabel();
    }

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private TextView tv(String t, float size, int color, boolean bold) {
        TextView v = new TrTextView(this);
        v.setText(t);
        v.setTextSize(size);
        v.setTextColor(color);
        if (bold) v.setTypeface(Typeface.DEFAULT_BOLD);
        return v;
    }

    private GradientDrawable bg(int color, float radius, int stroke, float sw) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        if (stroke != 0) d.setStroke(dp(sw), stroke);
        return d;
    }

    private LinearLayout row() {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        return r;
    }

    private LinearLayout col() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        return c;
    }

    private LinearLayout card() {
        LinearLayout c = col();
        c.setPadding(dp(16), dp(15), dp(16), dp(15));
        c.setBackground(bg(CARD, 20, LINE, 1));
        return c;
    }

    private void section(LinearLayout parent, String title) {
        TextView t = tv(title, 12, SUB, true);
        t.setLetterSpacing(0.08f);
        t.setPadding(dp(2), dp(18), 0, dp(8));
        parent.addView(t);
    }

    private TextView chip(String text, int color, int textColor) {
        TextView t = tv(text, 11.5f, textColor, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(10), dp(5), dp(10), dp(5));
        t.setBackground(bg(color, 13, 0, 0));
        return t;
    }

    private TextView button(String text, int fill, int color) {
        TextView t = tv(text, 14, color, true);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(46));
        t.setBackground(bg(fill, 14, 0, 0));
        t.setClickable(true);
        return t;
    }

    private void buildUi() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(BG);
        setContentView(root, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        applySystemBars();

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        root.addView(scroll, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        page = col();
        page.setPadding(dp(16), dp(10), dp(16), dp(26));
        scroll.addView(page, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        // 顶部品牌栏
        LinearLayout head = row();
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.ic_metal_launcher);
        head.addView(logo, new LinearLayout.LayoutParams(dp(46), dp(46)));
        LinearLayout titleCol = col();
        titleCol.setPadding(dp(11), 0, 0, 0);
        titleCol.addView(tv("金属探测", 23, TEXT, true));
        titleCol.addView(tv("磁力计法 · 实时地磁畸变检测", 11.5f, SUB, false));
        head.addView(titleCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        statusChip = chip(sensorOk ? "磁力计在线" : "无磁力计", sensorOk ? CHIP_OK : CHIP_BAD,
                sensorOk ? PRIMARY : DANGER);
        head.addView(statusChip);
        page.addView(head);

        LinearLayout tools = row();
        tools.setPadding(0, dp(8), 0, 0);
        landscapeBtn = chip("横屏", CARD, PRIMARY);
        handBtn = chip("单手模式", CARD, PRIMARY);
        helpBtn = chip("使用说明", CARD, PRIMARY);
        themeBtn = chip("外观", CARD, PRIMARY);
        landscapeBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { toggleOrientation(); }
        });
        handBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { toggleHandMode(); }
        });
        helpBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showGuide(); }
        });
        tools.addView(landscapeBtn);
        tools.addView(hSpace(8));
        tools.addView(handBtn);
        tools.addView(hSpace(8));
        tools.addView(helpBtn);
        tools.addView(hSpace(8));
        tools.addView(themeBtn);
        themeBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showTheme(); }
        });
        page.addView(tools);
        updateOrientationLabel();
        updateHandLabel();

        // 实时读数
        section(page, "实时读数");
        LinearLayout live = card();
        LinearLayout top = row();
        LinearLayout num = col();
        deltaText = tv("--", 52, TEXT, true);
        deltaText.setIncludeFontPadding(false);
        num.addView(deltaText);
        LinearLayout unitRow = row();
        unitText = tv("Δ 磁场偏差 (μT)", 11.5f, SUB, false);
        unitText.setPadding(0, dp(2), 0, 0);
        unitRow.addView(unitText);
        num.addView(unitRow);
        top.addView(num, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        stateText = chip("等待校准", SOFT, SUB);
        top.addView(stateText);
        live.addView(top);

        meter = new FieldMeterView(this);
        meter.setPalette(SUB, LINE, PRIMARY, PRIMARY_LIGHT, WARN, DANGER);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(76));
        mlp.topMargin = dp(10);
        live.addView(meter, mlp);

        LinearLayout stats = row();
        stats.setPadding(0, dp(12), 0, 0);
        stats.addView(stat("当前磁场 B", "μT", 0), new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        stats.addView(stat("基线 B₀", "μT", 1), new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        live.addView(stats);
        LinearLayout stats2 = row();
        stats2.setPadding(0, dp(8), 0, 0);
        stats2.addView(stat("三轴 X / Y / Z", "", 2), new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        stats2.addView(stat("峰值 Δ · 命中", "", 3), new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        live.addView(stats2);
        page.addView(live);

        // 曲线
        section(page, "磁场偏差曲线");
        LinearLayout histCard = card();
        LinearLayout histTop = row();
        histInfo = tv("最近 30 秒", 12, SUB, false);
        histTop.addView(histInfo, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        histWindowBtn = chip("切 5 分钟", CARD, PRIMARY);
        histPauseBtn = chip("暂停", CARD, PRIMARY);
        histWindowBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { toggleHistoryWindow(); }
        });
        histPauseBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { toggleHistoryPause(); }
        });
        histTop.addView(histWindowBtn);
        histTop.addView(hSpace(6));
        histTop.addView(histPauseBtn);
        histCard.addView(histTop);
        history = new HistoryView(this);
        history.setPalette(SUB, LINE, PRIMARY, DANGER);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(132));
        hlp.topMargin = dp(8);
        histCard.addView(history, hlp);
        page.addView(histCard);

        // 控制
        section(page, "探测控制");
        LinearLayout control = card();
        LinearLayout btns = row();
        TextView startBtn = button("停止探测", DANGER, Color.WHITE);
        startText = startBtn;
        startViews.add(startBtn);
        startBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { toggleRunning(); }
        });
        TextView calBtn = button("校准归零", SOFT, TEXT);
        calibrateText = calBtn;
        calBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { calibrate(); }
        });
        fig8Text = button("8 字校准", SOFT2, PRIMARY_DARK);
        fig8Text.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { startFigure8(); }
        });
        btns.addView(startBtn, new LinearLayout.LayoutParams(0, dp(46), 1.05f));
        btns.addView(hSpace(8));
        btns.addView(calBtn, new LinearLayout.LayoutParams(0, dp(46), 1f));
        btns.addView(hSpace(8));
        btns.addView(fig8Text, new LinearLayout.LayoutParams(0, dp(46), 1f));
        control.addView(btns);
        TextView lastBase = button("恢复上次基线", SOFT2, PRIMARY_DARK);
        lastBase.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                float saved = sp.getFloat("last_baseline", 0f);
                if (saved <= 0f) { toast("还没有保存过基线，先做一次校准"); return; }
                calMode = CAL_NONE;
                autoBaseline = false;
                baseline = saved;
                peak = 0;
                hits = 0;
                if (b0Text != null) b0Text.setText(String.format(Locale.US, "%.1f μT", baseline));
                toast("已恢复上次基线；换位置后请重新校准");
            }
        });
        LinearLayout.LayoutParams lastLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(38));
        lastLp.topMargin = dp(8);
        control.addView(lastBase, lastLp);

        LinearLayout th = row();
        th.setPadding(0, dp(16), 0, 0);
        th.addView(tv("灵敏度阈值（Δ 超过它就报警）", 12, SUB, false),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        thresholdValue = tv((int) threshold + " μT", 12, PRIMARY, true);
        th.addView(thresholdValue);
        control.addView(th);

        thresholdBar = new SeekBar(this);
        thresholdBar.setMax(99);
        thresholdBar.setProgress(Math.max(0, Math.min(99, (int) threshold - 1)));
        thresholdBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
                threshold = progress + 1;
                history.setThreshold(effectiveThreshold());
                updateThresholdText();
            }
            @Override public void onStartTrackingTouch(SeekBar s) { }
            @Override public void onStopTrackingTouch(SeekBar s) { sp.edit().putInt("threshold", (int) threshold).apply(); }
        });
        control.addView(thresholdBar);

        LinearLayout presets = row();
        presets.setPadding(0, dp(4), 0, 0);
        presetViews[0] = preset("高灵敏 5", 5);
        presetViews[1] = preset("标准 10", 10);
        presetViews[2] = preset("抗干扰 25", 25);
        presets.addView(presetViews[0], new LinearLayout.LayoutParams(0, dp(38), 1f));
        presets.addView(presetViews[1], new LinearLayout.LayoutParams(0, dp(38), 1f));
        presets.addView(presetViews[2], new LinearLayout.LayoutParams(0, dp(38), 1f));
        control.addView(presets);

        LinearLayout toggles = row();
        toggles.setPadding(0, dp(10), 0, 0);
        soundBox = check("声音", soundOn);
        vibrateBox = check("震动", vibrateOn);
        toggles.addView(soundBox, new LinearLayout.LayoutParams(0, dp(36), 1f));
        toggles.addView(vibrateBox, new LinearLayout.LayoutParams(0, dp(36), 1f));
        control.addView(toggles);
        LinearLayout toggles2 = row();
        autoBox = check("基线自动跟踪", autoBaseline);
        adaptiveBox = check("自适应噪声阈值", adaptiveNoise);
        toggles2.addView(autoBox, new LinearLayout.LayoutParams(0, dp(36), 1f));
        toggles2.addView(adaptiveBox, new LinearLayout.LayoutParams(0, dp(36), 1.35f));
        control.addView(toggles2);
        soundBox.setOnCheckedChangeListener((b1, checked) -> { soundOn = checked; saveToggle("sound", checked); });
        vibrateBox.setOnCheckedChangeListener((b1, checked) -> { vibrateOn = checked; saveToggle("vibrate", checked); });
        autoBox.setOnCheckedChangeListener((b1, checked) -> { autoBaseline = checked; saveToggle("auto", checked); });
        adaptiveBox.setOnCheckedChangeListener((b1, checked) -> {
            adaptiveNoise = checked; saveToggle("adaptive", checked);
            updateThresholdText();
        });
        page.addView(control);

        // 探测记录
        section(page, "探测记录");
        LinearLayout record = card();
        sessionText = tv("尚未开始", 12, TEXT, true);
        timelineText = tv("命中时间线：暂无命中", 11.5f, SUB, false);
        timelineText.setPadding(0, dp(7), 0, 0);
        timelineText.setLineSpacing(dp(2), 1f);
        record.addView(sessionText);
        record.addView(timelineText);
        LinearLayout exportRow = row();
        exportRow.setPadding(0, dp(12), 0, 0);
        TextView csv = button("导出 CSV", PRIMARY, Color.WHITE);
        TextView json = button("导出 JSON", SOFT, PRIMARY_DARK);
        csv.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { export(false); }
        });
        json.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { export(true); }
        });
        exportRow.addView(csv, new LinearLayout.LayoutParams(0, dp(42), 1f));
        exportRow.addView(hSpace(9));
        exportRow.addView(json, new LinearLayout.LayoutParams(0, dp(42), 1f));
        record.addView(exportRow);
        page.addView(record);

        // 传感器信息 / 原理
        section(page, "设备与原理");
        LinearLayout info = card();
        sensorInfo = tv("", 12, SUB, false);
        sensorInfo.setLineSpacing(dp(3), 1f);
        info.addView(sensorInfo);
        offsetText = tv("", 11.5f, PRIMARY_DARK, true);
        offsetText.setPadding(0, dp(8), 0, 0);
        info.addView(offsetText);
        TextView how = tv("手机三轴磁力计测的是环境磁场（含地磁，通常 25–65 μT）。铁磁金属靠近时会扭曲地磁场，校正后的总强度 B 随之变化。\n\nB = √(x² + y² + z²)    Δ = |B − B₀|\n\nB₀ 是校准后的基线；Δ 连续超过阈值才判定“检测到金属”，同时触发声音、震动和屏幕提示。\n\n校准：进入页面先静止约 2 秒自动取基线。换位置或基线被拉偏时点“校准归零”。如果倾斜手机也会报警，点“8 字校准”转动手机采集硬铁偏移。\n\n扫查：手机贴着被查物体表面，沿表面缓慢平移（约 5 cm/s），Δ 跳升并伴随提示音就是命中点。\n\n灵敏：铁、钢、镍等铁磁金属最灵敏（硬币、螺丝、剪刀、钢筋都能测到）；金、银、铜、铝等非铁磁金属几乎不改变静态地磁，本方法对其不灵敏。\n\n干扰：磁铁、音箱、电机、无线充电板、金属桌面都会把基线拉偏；换位置重新校准即可。", 12, SUB, false);
        how.setLineSpacing(dp(3.5f), 1f);
        how.setPadding(0, dp(8), 0, 0);
        info.addView(how);
        TextView disclaimer = tv("数据受传感器精度与环境磁场影响，仅供娱乐与辅助参考，不作为专业探测依据。", 10.5f, SUB, false);
        disclaimer.setPadding(0, dp(10), 0, 0);
        info.addView(disclaimer);
        page.addView(info);

        // 底部单手操作栏
        bottomBar = row();
        bottomBar.setPadding(dp(10), dp(8), dp(10), dp(8));
        bottomBar.setBackground(bg(CARD, 18, LINE, 1));
        TextView bStart = button("停止探测", DANGER, Color.WHITE);
        bStart.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { toggleRunning(); }
        });
        startViews.add(bStart);
        TextView bCal = button("校准", SOFT, TEXT);
        bCal.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { calibrate(); }
        });
        TextView bFig = button("8 字", SOFT2, PRIMARY_DARK);
        bFig.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { startFigure8(); }
        });
        bottomBar.addView(bStart, new LinearLayout.LayoutParams(0, dp(46), 1.2f));
        bottomBar.addView(hSpace(7));
        bottomBar.addView(bCal, new LinearLayout.LayoutParams(0, dp(46), 1f));
        bottomBar.addView(hSpace(7));
        bottomBar.addView(bFig, new LinearLayout.LayoutParams(0, dp(46), 0.8f));
        FrameLayout.LayoutParams barLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM);
        barLp.leftMargin = dp(10);
        barLp.rightMargin = dp(10);
        barLp.bottomMargin = dp(10);
        root.addView(bottomBar, barLp);

        flashOverlay = new View(this);
        flashOverlay.setBackgroundColor(DANGER);
        flashOverlay.setAlpha(0f);
        flashOverlay.setVisibility(View.GONE);
        flashOverlay.setClickable(false);
        flashOverlay.setFocusable(false);
        root.addView(flashOverlay, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        thresholdBar.setProgress(Math.max(0, Math.min(99, (int) threshold - 1)));
        updateThresholdText();
        refreshPreset();
        soundBox.setChecked(soundOn);
        vibrateBox.setChecked(vibrateOn);
        autoBox.setChecked(autoBaseline);
        adaptiveBox.setChecked(adaptiveNoise);
        meter.set(effectiveThreshold(), 0);
        history.setThreshold(effectiveThreshold());
        history.setWindow(300);
        updateHistoryLabel();
        updateSessionText();
        updateOffsetText();
        updateSensorText();
        applyHandMode();
    }

    private View hSpace(int d) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(d), 1));
        return v;
    }

    private LinearLayout stat(String label, String unit, int idx) {
        LinearLayout c = col();
        c.setPadding(dp(2), dp(5), dp(4), dp(5));
        c.addView(tv(label, 10.5f, SUB, false));
        TextView v = tv("--", 12.5f, TEXT, true);
        v.setPadding(0, dp(2), 0, 0);
        if (idx == 0) bText = v;
        if (idx == 1) b0Text = v;
        if (idx == 2) xyzText = v;
        if (idx == 3) peakText = v;
        c.addView(v);
        return c;
    }

    private CheckBox check(String text, boolean checked) {
        CheckBox c = new TrCheckBox(this);
        c.setText(text);
        c.setTextSize(11.5f);
        c.setTextColor(TEXT);
        c.setChecked(checked);
        c.setButtonTintList(ColorStateList.valueOf(PRIMARY));
        c.setPadding(0, 0, 0, 0);
        return c;
    }

    private TextView preset(String text, int value) {
        final int val = value;
        TextView t = tv(text, 11.5f, TEXT, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(bg(CARD, 12, LINE, 1));
        t.setClickable(true);
        t.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                threshold = val;
                thresholdBar.setProgress(val - 1);
                history.setThreshold(effectiveThreshold());
                meter.set(effectiveThreshold(), Math.abs(smooth - baseline));
                sp.edit().putInt("threshold", val).apply();
                updateThresholdText();
                refreshPreset();
            }
        });
        return t;
    }

    private void refreshPreset() {
        int[] values = {5, 10, 25};
        for (int i = 0; i < presetViews.length; i++) {
            boolean on = Math.abs(threshold - values[i]) < 0.5f;
            presetViews[i].setTextColor(on ? PRIMARY_DARK : TEXT);
            presetViews[i].setBackground(bg(on ? SOFT : CARD, 12,
                    on ? PRIMARY_LIGHT : LINE, 1));
        }
    }

    private void updateThresholdText() {
        if (thresholdValue == null) return;
        float eff = effectiveThreshold();
        if (adaptiveNoise && Math.abs(eff - threshold) >= 0.5f) {
            thresholdValue.setText(String.format(Locale.US, "%d / 动态 %d μT", (int) threshold, (int) eff));
        } else {
            thresholdValue.setText((int) threshold + " μT");
        }
    }

    private void saveToggle(String key, boolean value) {
        sp.edit().putBoolean(key, value).apply();
    }

    private void toast(String s) {
        Tr.toast(this, s, Toast.LENGTH_SHORT).show();
    }

    private void applySystemBars() {
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        if (Build.VERSION.SDK_INT >= 23) {
            int flags = getWindow().getDecorView().getSystemUiVisibility();
            if (!night) flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            else flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            getWindow().getDecorView().setSystemUiVisibility(flags);
        }
    }

    private void registerSensors() {
        if (sm == null || sensorsRegistered) return;
        if (magnet != null) sm.registerListener(this, magnet, SensorManager.SENSOR_DELAY_GAME);
        if (accel != null) sm.registerListener(this, accel, SensorManager.SENSOR_DELAY_GAME);
        if (gyro != null) sm.registerListener(this, gyro, SensorManager.SENSOR_DELAY_GAME);
        sensorsRegistered = true;
    }

    private void unregisterSensors() {
        if (sm != null) sm.unregisterListener(this);
        sensorsRegistered = false;
    }

    private void startDetection(boolean calibrateNow) {
        running = true;
        if (startText != null) startText.setText("停止探测");
        updateStartVisual();
        beginSession();
        if (calibrateNow) calibrate();
        registerSensors();
        updateStateText();
    }

    private void toggleRunning() {
        if (!sensorOk) { toast("设备没有磁力计"); return; }
        if (running) {
            running = false;
            finishSession();
            unregisterSensors();
            updateStartVisual();
            updateStateText();
        } else {
            startDetection(true);
        }
    }

    private void updateStartVisual() {
        for (TextView v : startViews) {
            if (v == null) continue;
            v.setText(running ? "停止探测" : "开始探测");
            v.setTextColor(Color.WHITE);
            v.setBackground(bg(running ? DANGER : PRIMARY, 14, 0, 0));
        }
    }

    private void calibrate() {
        if (!sensorOk) { toast("设备没有磁力计"); return; }
        if (!running) {
            running = true;
            beginSession();
            registerSensors();
            updateStartVisual();
        }
        calMode = CAL_BASELINE;
        lastRepeatAlertAt = 0;
        calStart = System.currentTimeMillis();
        calSum = 0;
        calCount = 0;
        armed = false;
        overCount = 0;
        releaseCount = 0;
        if (b0Text != null) b0Text.setText("--");
        if (calibrateText != null) calibrateText.setText("校准中…");
        if (fig8Text != null) fig8Text.setText("8 字校准");
        updateStateText();
        final int token = ++calToken;
        handler.postDelayed(new Runnable() {
            @Override public void run() {
                if (calMode == CAL_BASELINE && token == calToken
                        && System.currentTimeMillis() - calStart > 2600) {
                    finishCalibration();
                }
            }
        }, 2700);
    }

    private void finishCalibration() {
        if (calMode != CAL_BASELINE) return;
        calMode = CAL_NONE;
        if (calCount > 0) baseline = calSum / calCount;
        if (baseline > 0f) sp.edit().putFloat("last_baseline", baseline).apply();
        peak = 0;
        hits = 0;
        noiseFloor = 0;
        armed = false;
        overCount = 0;
        releaseCount = 0;
        if (calibrateText != null) calibrateText.setText("校准归零");
        if (b0Text != null) b0Text.setText(String.format(Locale.US, "%.1f μT", baseline));
        if (history != null) history.clear();
        if (deltaText != null) deltaText.setText("0.0");
        hasPose = false;
        updateStateText();
        updateSessionText();
    }

    private void startFigure8() {
        if (!sensorOk) { toast("设备没有磁力计"); return; }
        if (!running) {
            running = true;
            beginSession();
            registerSensors();
            updateStartVisual();
        }
        calMode = CAL_FIG8;
        final int token = ++fig8Token;
        fig8Start = System.currentTimeMillis();
        fig8Count = 0;
        minX = minY = minZ = Float.MAX_VALUE;
        maxX = maxY = maxZ = -Float.MAX_VALUE;
        armed = false;
        overCount = 0;
        releaseCount = 0;
        if (fig8Text != null) fig8Text.setText("校准中…");
        if (calibrateText != null) calibrateText.setText("校准归零");
        toast("缓慢转动手机画 8 字，约 8 秒");
        updateStateText();
        handler.postDelayed(new Runnable() {
            @Override public void run() {
                if (calMode == CAL_FIG8 && token == fig8Token) finishFigure8();
            }
        }, 8500);
    }

    private void finishFigure8() {
        if (calMode != CAL_FIG8) return;
        calMode = CAL_NONE;
        if (fig8Text != null) fig8Text.setText("8 字校准");
        if (fig8Count < 20) {
            toast("采样太少，保留原硬铁校准");
            updateOffsetText();
            updateStateText();
            return;
        }
        float rx = maxX - minX, ry = maxY - minY, rz = maxZ - minZ;
        if (rx < 8f && ry < 8f && rz < 8f) {
            toast("转动幅度不足，保留原硬铁校准");
            updateOffsetText();
            updateStateText();
            return;
        }
        offX = (maxX + minX) / 2f;
        offY = (maxY + minY) / 2f;
        offZ = (maxZ + minZ) / 2f;
        hasOffsets = true;
        sp.edit().putBoolean("has_offsets", true)
                .putFloat("off_x", offX).putFloat("off_y", offY).putFloat("off_z", offZ).apply();
        updateOffsetText();
        toast("8 字校准完成，重新取基线");
        calibrate();
    }

    private void updateOffsetText() {
        if (offsetText == null) return;
        if (hasOffsets) {
            offsetText.setText(String.format(Locale.US, "硬铁校准：已保存  o = (%.1f, %.1f, %.1f) μT", offX, offY, offZ));
        } else {
            offsetText.setText("硬铁校准：未校准，倾斜可能误报，建议点“8 字校准”");
        }
    }

    private float effectiveThreshold() {
        if (!adaptiveNoise) return threshold;
        return Math.max(threshold, Math.min(100f, noiseFloor * 2.2f));
    }

    private boolean poseChanging(long now) {
        return now < poseUntil || now < motionUntil || now < tiltRecoverUntil;
    }

    private void updateSensorText() {
        if (sensorInfo == null) return;
        if (!sensorOk) {
            sensorInfo.setText("这台设备没有磁力计，无法进行金属探测。\n没有真实传感器数据时，页面不会伪造读数。");
            if (statusChip != null) {
                statusChip.setText("无磁力计");
                statusChip.setTextColor(DANGER);
                statusChip.setBackground(bg(CHIP_BAD, 13, 0, 0));
            }
            return;
        }
        String acc = accuracyName();
        StringBuilder sb = new StringBuilder();
        sb.append("传感器：").append(magnet.getName())
                .append("\n厂商：").append(safe(magnet.getVendor()))
                .append("    量程：").append(String.format(Locale.US, "%.0f μT", magnet.getMaximumRange()))
                .append("\n精度：").append(acc).append("    采样：SENSOR_DELAY_GAME")
                .append("\n姿态抑制：").append(accelOk ? "加速度计" : "无加速度计")
                .append(gyroOk ? " + 陀螺仪" : "，无陀螺仪");
        sensorInfo.setText(sb.toString());
        if (statusChip != null) {
            statusChip.setText(acc.equals("不可靠") ? "磁场干扰" : "磁力计在线");
            statusChip.setTextColor(acc.equals("不可靠") ? DANGER : PRIMARY);
            statusChip.setBackground(bg(acc.equals("不可靠") ? CHIP_BAD : CHIP_OK, 13, 0, 0));
        }
    }

    private String safe(String s) { return s == null ? "--" : s; }

    private String accuracyName() {
        switch (accuracy) {
            case SensorManager.SENSOR_STATUS_ACCURACY_HIGH: return "高";
            case SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM: return "中";
            case SensorManager.SENSOR_STATUS_ACCURACY_LOW: return "低";
            case SensorManager.SENSOR_STATUS_UNRELIABLE: return "不可靠";
            default: return "等待";
        }
    }

    private void updateStateText() {
        if (stateText == null) return;
        long now = System.currentTimeMillis();
        if (!sensorOk) {
            setState("无磁力计", DANGER, CHIP_BAD);
            return;
        }
        if (!running) {
            setState("已停止", SUB, SOFT);
            return;
        }
        if (calMode == CAL_FIG8) {
            long left = Math.max(0, 8500 - (now - fig8Start));
            setState(String.format(Locale.US, "8 字校准 %.1fs", left / 1000f), PRIMARY_DARK, SOFT);
            return;
        }
        if (calMode == CAL_BASELINE) {
            long left = Math.max(0, 2000 - (now - calStart));
            setState(String.format(Locale.US, "校准中 %.1fs", left / 1000f), PRIMARY_DARK, SOFT);
            return;
        }
        if (armed) {
            float delta = Math.abs(smooth - baseline);
            float eff = effectiveThreshold();
            if (delta >= eff * 1.8f) setState("强信号！检测到金属", DANGER, CHIP_BAD);
            else setState("检测到金属!", DANGER, CHIP_BAD);
            return;
        }
        if (poseChanging(now)) {
            setState(now < motionUntil ? "移动中，已忽略" : "姿态变化，已忽略", WARN, SOFT2);
            return;
        }
        float delta = Math.abs(smooth - baseline);
        float eff = effectiveThreshold();
        if (delta >= eff * 0.65f) setState("接近金属", WARN, SOFT2);
        else setState("未发现金属", PRIMARY_DARK, CHIP_OK);
    }

    private void setState(String text, int color, int bgColor) {
        stateText.setText(text);
        stateText.setTextColor(color);
        stateText.setBackground(bg(bgColor, 13, 0, 0));
    }

    @Override public void onSensorChanged(SensorEvent e) {
        if (e == null) return;
        int type = e.sensor.getType();
        if (type == Sensor.TYPE_ACCELEROMETER) {
            handleAccel(e.values);
        } else if (type == Sensor.TYPE_GYROSCOPE) {
            handleGyro(e.values);
        } else if (type == Sensor.TYPE_MAGNETIC_FIELD) {
            handleMag(e.values);
        }
    }

    private void handleAccel(float[] v) {
        float ax = v[0], ay = v[1], az = v[2];
        float len = (float) Math.sqrt(ax * ax + ay * ay + az * az);
        if (len < 0.001f) return;
        ax /= len; ay /= len; az /= len;
        long now = System.currentTimeMillis();
        if (!hasPose) {
            refGX = ax; refGY = ay; refGZ = az; hasPose = true;
            return;
        }
        float dot = refGX * ax + refGY * ay + refGZ * az;
        dot = Math.max(-1f, Math.min(1f, dot));
        float angle = (float) Math.toDegrees(Math.acos(dot));
        if (angle > 12f) {
            poseUntil = Math.max(poseUntil, now + 700);
            tiltRecoverUntil = Math.max(tiltRecoverUntil, now + 1200);
            lastTiltAt = now;
        }
        // 参考姿态要能跟上“停稳后的新姿势”；否则一直握在倾斜角度时会被永久抑制。
        if (now - lastMotionAt > 650) {
            refGX = refGX * 0.97f + ax * 0.03f;
            refGY = refGY * 0.97f + ay * 0.03f;
            refGZ = refGZ * 0.97f + az * 0.03f;
            float rl = (float) Math.sqrt(refGX * refGX + refGY * refGY + refGZ * refGZ);
            if (rl > 0.001f) { refGX /= rl; refGY /= rl; refGZ /= rl; }
            // 姿态已经停稳足够久：把基线重取到当前姿态，然后恢复正常探测。
            if (angle <= 12f && lastTiltAt > 0 && now - lastTiltAt > 450
                    && now - lastMotionAt > 650 && !armed && hasMagSample
                    && Math.abs(smooth - baseline) < effectiveThreshold() * 0.75f) {
                baseline = smooth;
                poseUntil = 0;
                tiltRecoverUntil = 0;
                lastTiltAt = 0;
                overCount = 0;
                releaseCount = 0;
            }
        }
    }

    private void handleGyro(float[] v) {
        float gx = v[0], gy = v[1], gz = v[2];
        float g = (float) Math.sqrt(gx * gx + gy * gy + gz * gz);
        // 慢速扫查时手机会有轻微转动，不能把所有移动都当成姿态变化。
        // 只有明显快速翻转（>约 143°/s）才暂停报警，慢速平移仍可命中。
        if (g > 2.5f) {
            long now = System.currentTimeMillis();
            motionUntil = Math.max(motionUntil, now + 400);
            lastMotionAt = now;
        }
    }

    private void handleMag(float[] v) {
        x = v[0]; y = v[1]; z = v[2];
        if (calMode == CAL_FIG8) {
            fig8Count++;
            if (x < minX) minX = x;
            if (x > maxX) maxX = x;
            if (y < minY) minY = y;
            if (y > maxY) maxY = y;
            if (z < minZ) minZ = z;
            if (z > maxZ) maxZ = z;
        }
        float cx = x - offX, cy = y - offY, cz = z - offZ;
        float corr = (float) Math.sqrt(cx * cx + cy * cy + cz * cz);
        if (!hasMagSample) {
            smooth = corr;
            hasMagSample = true;
        } else {
            smooth = smooth * 0.80f + corr * 0.20f;
        }
        long now = System.currentTimeMillis();

        if (calMode == CAL_BASELINE) {
            calSum += corr;
            calCount++;
            if (now - calStart >= 2000 && calCount >= 8) finishCalibration();
        } else if (calMode == CAL_NONE && running) {
            processDetection(now, corr);
        }

        if (!histPaused && now - lastChartAt >= 100) {
            lastChartAt = now;
            if (history != null) history.add(Math.abs(smooth - baseline));
        }
        if (now - lastUiAt >= 80) {
            lastUiAt = now;
            updateReadout();
        }
    }

    private void processDetection(long now, float corr) {
        float delta = Math.abs(smooth - baseline);
        float eff = effectiveThreshold();

        if (delta > peak) peak = delta;
        if (delta > sessionPeak) sessionPeak = delta;

        boolean moving = poseChanging(now);
        if (moving) {
            overCount = 0;
            releaseCount = 0;
            if (armed && delta < eff * 0.72f) armed = false;
            return;
        }

        // 自适应噪声：只在明显低于阈值、没有命中时更新，避免把金属信号学进底噪。
        if (!armed && delta < eff * 0.50f) {
            noiseFloor = noiseFloor * 0.92f + delta * 0.08f;
            float cap = Math.min(60f, threshold * 0.60f);
            if (noiseFloor > cap) noiseFloor = cap;
            if (noiseFloor < 0f) noiseFloor = 0f;
        }

        if (delta >= eff) overCount++;
        else overCount = Math.max(0, overCount - 1);

        if (!armed && overCount >= 3) {
            armed = true;
            releaseCount = 0;
            lastHitAt = now;
            lastRepeatAlertAt = now;
            hits++;
            sessionHits++;
            int level = delta >= eff * 1.8f ? 2 : (delta >= eff * 1.2f ? 1 : 0);
            Hit hit = new Hit(now, delta, smooth, x, y, z, level);
            events.add(hit);
            while (events.size() > 3000) events.remove(0);
            alert(level, true);
            updateSessionText();
        }

        // 金属还在附近时不能只响一次：按信号等级持续提示，移开并解除后才停。
        if (armed && delta >= eff) {
            int level = delta >= eff * 1.8f ? 2 : (delta >= eff * 1.2f ? 1 : 0);
            long gap = level >= 2 ? 350 : (level >= 1 ? 520 : 720);
            if (now - lastRepeatAlertAt >= gap) {
                lastRepeatAlertAt = now;
                alert(level, false);
            }
        }

        if (armed && delta < eff * 0.72f) {
            releaseCount++;
            if (releaseCount >= 4) {
                armed = false;
                releaseCount = 0;
            }
        } else if (armed) {
            releaseCount = 0;
        }

        if (autoBaseline && !armed && now - lastHitAt > 2500 && delta < eff * 0.45f) {
            baseline += (smooth - baseline) * 0.0025f;
        }
    }

    private void updateReadout() {
        float delta = Math.abs(smooth - baseline);
        float eff = effectiveThreshold();
        if (deltaText != null) deltaText.setText(String.format(Locale.US, "%.1f", delta));
        if (bText != null) bText.setText(String.format(Locale.US, "%.1f μT", smooth));
        if (b0Text != null) b0Text.setText(calMode == CAL_BASELINE || calMode == CAL_FIG8
                ? "--" : String.format(Locale.US, "%.1f μT", baseline));
        if (xyzText != null) xyzText.setText(String.format(Locale.US, "%.1f / %.1f / %.1f", x, y, z));
        if (peakText != null) peakText.setText(String.format(Locale.US, "%.1f μT · %d", peak, hits));
        if (meter != null) meter.set(eff, delta);
        if (history != null) history.setThreshold(eff);
        updateThresholdText();
        updateStateText();
        updateSessionText();
    }

    private void alert(int level, boolean doFlash) {
        if (soundOn && tone != null) {
            try {
                int t = level >= 2 ? ToneGenerator.TONE_SUP_ERROR
                        : level >= 1 ? ToneGenerator.TONE_PROP_BEEP2 : ToneGenerator.TONE_PROP_BEEP;
                tone.startTone(t, level >= 2 ? 200 : 130);
            } catch (Throwable ignored) {}
        }
        if (vibrateOn && vibrator != null && vibrator.hasVibrator()) {
            try {
                if (Build.VERSION.SDK_INT >= 26) {
                    long[] pattern = level >= 2 ? new long[]{0, 180, 70, 180, 70, 220}
                            : level >= 1 ? new long[]{0, 100, 70, 140} : new long[]{0, 110};
                    vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1));
                } else {
                    long[] pattern = level >= 2 ? new long[]{0, 180, 70, 180, 70, 220}
                            : new long[]{0, 100, 70, 140};
                    vibrator.vibrate(pattern, -1);
                }
            } catch (Throwable ignored) {}
        }
        if (doFlash) flash(level);
    }

    private void flash(int level) {
        if (flashOverlay == null) return;
        try {
            flashOverlay.animate().cancel();
            flashOverlay.setVisibility(View.VISIBLE);
            flashOverlay.setAlpha(level >= 2 ? 0.26f : 0.14f);
            flashOverlay.animate().alpha(0f).setDuration(level >= 2 ? 520 : 320)
                    .withEndAction(new Runnable() {
                        @Override public void run() {
                            if (flashOverlay != null) flashOverlay.setVisibility(View.GONE);
                        }
                    }).start();
        } catch (Throwable ignored) {}
    }

    private void beginSession() {
        sessionStart = System.currentTimeMillis();
        sessionEnd = 0;
        sessionHits = 0;
        sessionPeak = 0;
        peak = 0;
        hits = 0;
        noiseFloor = 0;
        events.clear();
        armed = false;
        overCount = 0;
        releaseCount = 0;
        lastRepeatAlertAt = 0;
        updateSessionText();
    }

    private void finishSession() {
        if (sessionStart > 0) sessionEnd = System.currentTimeMillis();
        writeSessionSummary();
        updateSessionText();
    }

    private void updateSessionText() {
        if (sessionText == null) return;
        long end = sessionEnd > 0 ? sessionEnd : System.currentTimeMillis();
        long dur = sessionStart > 0 ? Math.max(0, end - sessionStart) : 0;
        sessionText.setText(String.format(Locale.US, "本次探测  %s  ·  命中 %d  ·  峰值 %.1f μT",
                duration(dur), sessionHits, sessionPeak));
        if (timelineText != null) {
            if (events.isEmpty()) {
                timelineText.setText("命中时间线：暂无命中");
            } else {
                StringBuilder sb = new StringBuilder("命中时间线（最新在前）\n");
                SimpleDateFormat f = new SimpleDateFormat("HH:mm:ss", Locale.US);
                int from = Math.max(0, events.size() - 4);
                for (int i = events.size() - 1; i >= from; i--) {
                    Hit h = events.get(i);
                    sb.append(f.format(new Date(h.at)))
                            .append("  Δ ").append(String.format(Locale.US, "%.1f μT", h.delta))
                            .append("  ").append(h.level >= 2 ? "强" : h.level >= 1 ? "命中" : "接近")
                            .append("\n");
                }
                timelineText.setText(sb.toString().trim());
            }
        }
    }

    private String duration(long ms) {
        long s = ms / 1000;
        return String.format(Locale.US, "%02d:%02d", s / 60, s % 60);
    }

    private void writeSessionSummary() {
        if (sessionStart <= 0) return;
        try {
            File dir = exportDir();
            File f = new File(dir, "sessions.csv");
            boolean newFile = !f.exists();
            FileOutputStream out = new FileOutputStream(f, true);
            OutputStreamWriter w = new OutputStreamWriter(out, "UTF-8");
            if (newFile) w.write("start,end,duration_s,hits,peak_uT\n");
            w.write(String.format(Locale.US, "%d,%d,%d,%d,%.2f\n",
                    sessionStart, sessionEnd, Math.max(0, sessionEnd - sessionStart) / 1000,
                    sessionHits, sessionPeak));
            w.close();
        } catch (Throwable ignored) {}
    }

    private File exportDir() {
        File d = getExternalFilesDir("exports");
        if (d == null) d = new File(getFilesDir(), "exports");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    private void export(boolean json) {
        try {
            File dir = exportDir();
            String name = "metal_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date())
                    + (json ? ".json" : ".csv");
            File f = new File(dir, name);
            if (json) writeJson(f); else writeCsv(f);
            toast("已导出：" + f.getAbsolutePath());
        } catch (Throwable t) {
            toast("导出失败：" + t.getMessage());
        }
    }

    private void writeCsv(File f) throws Exception {
        FileOutputStream out = new FileOutputStream(f);
        OutputStreamWriter w = new OutputStreamWriter(out, "UTF-8");
        w.write("time,delta_uT,b_uT,x_uT,y_uT,z_uT,level,threshold_uT\n");
        for (Hit h : events) {
            w.write(String.format(Locale.US, "%d,%.2f,%.2f,%.2f,%.2f,%.2f,%d,%.2f\n",
                    h.at, h.delta, h.b, h.x, h.y, h.z, h.level, threshold));
        }
        w.close();
    }

    private void writeJson(File f) throws Exception {
        JSONObject root = new JSONObject();
        root.put("start", sessionStart);
        root.put("end", sessionEnd);
        root.put("hits", sessionHits);
        root.put("peak_uT", sessionPeak);
        root.put("threshold_uT", threshold);
        JSONArray offsets = new JSONArray();
        offsets.put((double) offX);
        offsets.put((double) offY);
        offsets.put((double) offZ);
        root.put("hardIronOffset", offsets);
        JSONArray arr = new JSONArray();
        for (Hit h : events) {
            JSONObject o = new JSONObject();
            o.put("time", h.at);
            o.put("delta_uT", h.delta);
            o.put("b_uT", h.b);
            o.put("x_uT", h.x);
            o.put("y_uT", h.y);
            o.put("z_uT", h.z);
            o.put("level", h.level);
            arr.put(o);
        }
        root.put("events", arr);
        OutputStreamWriter w = new OutputStreamWriter(new FileOutputStream(f), "UTF-8");
        w.write(root.toString(2));
        w.close();
    }

    private void toggleHistoryWindow() {
        int w = history.getWindow();
        int next = w >= 3000 ? 300 : 3000;
        history.setWindow(next);
        histWindowBtn.setText(next >= 3000 ? "切 30 秒" : "切 5 分钟");
        updateHistoryLabel();
    }

    private void updateHistoryLabel() {
        if (histInfo == null) return;
        int w = history.getWindow();
        histInfo.setText(w >= 3000 ? "最近 5 分钟" : "最近 30 秒");
    }

    private void toggleHistoryPause() {
        histPaused = !histPaused;
        histPauseBtn.setText(histPaused ? "继续" : "暂停");
        histPauseBtn.setTextColor(histPaused ? DANGER : PRIMARY);
    }

    private void toggleOrientation() {
        boolean landscape = getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
        setRequestedOrientation(landscape ? ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                : ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
        updateOrientationLabel();
    }

    private void updateOrientationLabel() {
        if (landscapeBtn == null) return;
        boolean landscape = getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
        landscapeBtn.setText(landscape ? "竖屏" : "横屏");
    }

    private void toggleHandMode() {
        handMode = !handMode;
        sp.edit().putBoolean("hand", handMode).apply();
        updateHandLabel();
        applyHandMode();
    }

    private void updateHandLabel() {
        if (handBtn != null) handBtn.setText(handMode ? "退出单手" : "单手模式");
    }

    private void applyHandMode() {
        if (bottomBar != null) bottomBar.setVisibility(handMode ? View.VISIBLE : View.GONE);
        if (page != null) page.setPadding(dp(handMode ? 8 : 16), dp(handMode ? 4 : 10),
                dp(handMode ? 8 : 16), dp(handMode ? 96 : 26));
    }

    private void maybeGuide() {
        if (!sp.getBoolean("guide", false)) {
            sp.edit().putBoolean("guide", true).apply();
            handler.postDelayed(new Runnable() {
                @Override public void run() { showGuide(); }
            }, 350);
        }
    }

    private LinearLayout sheetBody() {
        LinearLayout body = col();
        body.setBackground(bg(CARD, 20, 0, 0));
        body.setPadding(dp(18), dp(16), dp(18), dp(12));
        return body;
    }

    private TextView sheetTitle(String text) {
        TextView t = tv(text, 17, TEXT, true);
        t.setPadding(0, 0, 0, dp(8));
        return t;
    }

    private TextView sheetNote(String text) {
        TextView t = tv(text, 13, SUB, false);
        t.setLineSpacing(dp(4), 1f);
        t.setPadding(0, 0, 0, dp(10));
        return t;
    }

    private android.app.Dialog showSheet(View body) {
        final android.app.Dialog d = new android.app.Dialog(this);
        d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        FrameLayout scrim = new FrameLayout(this);
        scrim.setBackgroundColor(0x99000000);
        scrim.setPadding(dp(18), dp(26), dp(18), dp(26));
        scrim.addView(body, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        scrim.setClickable(true);
        scrim.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { d.dismiss(); }
        });
        body.setClickable(true);
        d.setContentView(scrim);
        d.setCanceledOnTouchOutside(true);
        d.show();
        SpringStyle.animateDialog(d);
        android.view.Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0x00000000));
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.setDimAmount(0.25f);
            int width = getResources().getDisplayMetrics().widthPixels - dp(36);
            w.setLayout(Math.min(width, dp(560)), ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        return d;
    }

    private void showGuide() {
        LinearLayout body = sheetBody();
        body.addView(sheetTitle("金属探测怎么用"));
        body.addView(sheetNote("1. 进入页面先静止约 2 秒，自动校准基线 B₀。\n\n"
                + "2. 手机倾斜时 Δ 也变化？点“8 字校准”，慢慢转动手机画 8 字，约 8 秒。\n\n"
                + "3. 扫查时贴着物体表面缓慢平移，Δ 连续超过阈值并响铃才是命中；移动或翻转手机时报警会自动忽略。\n\n"
                + "4. 铁、钢、镍最灵敏；金、银、铜、铝几乎测不到，也不能判断深度和金属种类。\n\n"
                + "5. 数据只保存在本机，可导出 CSV/JSON。"));
        final android.app.Dialog[] hold = new android.app.Dialog[1];
        TextView ok = button("知道了", PRIMARY, Color.WHITE);
        ok.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (hold[0] != null) hold[0].dismiss(); }
        });
        body.addView(ok, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46)));
        hold[0] = showSheet(body);
    }

    private void showTheme() {
        final String[] modes = {"auto", "light", "dark"};
        String[] labels = {"跟随系统", "浅色", "深色"};
        LinearLayout body = sheetBody();
        body.addView(sheetTitle("外观"));
        body.addView(sheetNote("选择浅色、深色，或跟随系统。切换后整页重绘。"));
        final android.app.Dialog[] hold = new android.app.Dialog[1];
        for (int i = 0; i < 3; i++) {
            final String mode = modes[i];
            LinearLayout row = row();
            row.setPadding(dp(14), dp(13), dp(14), dp(13));
            row.setBackground(bg(SOFT, 12, 0, 0));
            row.addView(tv(labels[i], 14.5f, mode.equals(getSharedPreferences("metal", MODE_PRIVATE)
                    .getString("theme", "auto")) ? PRIMARY : TEXT, false),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView dot = tv(mode.equals(getSharedPreferences("metal", MODE_PRIVATE)
                    .getString("theme", "auto")) ? "●" : "○", 16,
                    mode.equals(getSharedPreferences("metal", MODE_PRIVATE)
                            .getString("theme", "auto")) ? PRIMARY : SUB, false);
            row.addView(dot);
            row.setClickable(true);
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    getSharedPreferences("metal", MODE_PRIVATE).edit().putString("theme", mode).apply();
                    recreate();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(6);
            body.addView(row, lp);
        }
        TextView close = button("关闭", SOFT, TEXT);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (hold[0] != null) hold[0].dismiss(); }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        lp.topMargin = dp(10);
        body.addView(close, lp);
        hold[0] = showSheet(body);
    }

    @Override public void onAccuracyChanged(Sensor sensor, int a) {
        if (sensor != null && sensor.getType() == Sensor.TYPE_MAGNETIC_FIELD) {
            accuracy = a;
            updateSensorText();
        }
    }

    private static class Hit {
        final long at;
        final float delta, b, x, y, z;
        final int level;

        Hit(long at, float delta, float b, float x, float y, float z, int level) {
            this.at = at;
            this.delta = delta;
            this.b = b;
            this.x = x;
            this.y = y;
            this.z = z;
            this.level = level;
        }
    }

    /** 横向场强表：保持独立排版，不照搬参考图的圆环。 */
    public static class FieldMeterView extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private float threshold = 25f;
        private float delta = 0f;
        private int sub = 0xFF6B7C95, primary = 0xFF16B98C, light = 0xFF57DFB8;
        private int warn = 0xFFF3A127, danger = 0xFFE5484D;

        public FieldMeterView(Context c) {
            super(c);
            p.setStyle(Paint.Style.FILL);
            text.setColor(sub);
            text.setTextSize(9 * c.getResources().getDisplayMetrics().scaledDensity);
        }

        public void setPalette(int sub, int line, int primary, int light, int warn, int danger) {
            this.sub = sub;
            this.primary = primary;
            this.light = light;
            this.warn = warn;
            this.danger = danger;
            text.setColor(sub);
            invalidate();
        }

        public void set(float th, float d) {
            threshold = th;
            delta = d;
            invalidate();
        }

        @Override protected void onDraw(Canvas c) {
            super.onDraw(c);
            float w = getWidth(), h = getHeight();
            float top = h * 0.18f;
            float barH = h * 0.24f;
            r.set(0, top, w, top + barH);
            p.setShader(new LinearGradient(0, top, w, top,
                    new int[]{primary, light, warn, danger}, null, Shader.TileMode.CLAMP));
            c.drawRoundRect(r, barH / 2, barH / 2, p);
            p.setShader(null);

            float ratio = Math.max(0, Math.min(1, delta / 100f));
            float xx = Math.max(8, Math.min(w - 8, w * ratio));
            p.setColor(0xFFFFFFFF);
            p.setStyle(Paint.Style.FILL);
            Path tri = new Path();
            tri.moveTo(xx, top - 9);
            tri.lineTo(xx - 7, top - 1);
            tri.lineTo(xx + 7, top - 1);
            tri.close();
            c.drawPath(tri, p);

            p.setColor(0xFFFFFFFF);
            p.setStrokeWidth(2);
            float tx = Math.max(0, Math.min(w, w * (threshold / 100f)));
            c.drawLine(tx, top - 3, tx, top + barH + 3, p);
            text.setColor(sub);
            text.setTextAlign(Paint.Align.CENTER);
            c.drawText("阈值 " + (int) threshold, tx, top + barH + 18, text);

            text.setColor(sub);
            text.setTextAlign(Paint.Align.LEFT);
            c.drawText("0", 2, top + barH + 18, text);
            text.setTextAlign(Paint.Align.RIGHT);
            c.drawText("100 μT", w - 2, top + barH + 18, text);
            text.setTextAlign(Paint.Align.LEFT);
            c.drawText("Δ 当前 " + String.format(Locale.US, "%.1f μT", delta), 0, h - 2, text);
        }
    }

    /** 100 点实时偏差曲线；窗口可切 30 秒 / 5 分钟，暂停后冻结。 */
    public static class HistoryView extends View {
        private static final int CAP = 3000;
        private final float[] data = new float[CAP];
        private final int[] hit = new int[CAP];
        private int count;
        private int head;
        private int window = 300;
        private float threshold = 25f;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint grid = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int sub = 0xFF5A6B66, line = 0xFFD6EFE6, primary = 0xFF16B98C, danger = 0xFFE5484D;

        public HistoryView(Context c) {
            super(c);
            grid.setStrokeWidth(1);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2.2f);
            p.setStrokeCap(Paint.Cap.ROUND);
            fill.setStyle(Paint.Style.FILL);
        }

        public void setPalette(int sub, int line, int primary, int danger) {
            this.sub = sub;
            this.line = line;
            this.primary = primary;
            this.danger = danger;
            invalidate();
        }

        public void setThreshold(float t) { threshold = t; invalidate(); }
        public int getWindow() { return window; }

        public void setWindow(int w) {
            window = Math.max(30, Math.min(CAP, w));
            invalidate();
        }

        public void add(float v) {
            data[head] = Math.max(0, v);
            hit[head] = v >= threshold ? 1 : 0;
            head = (head + 1) % CAP;
            if (count < CAP) count++;
            invalidate();
        }

        public void clear() {
            count = 0;
            head = 0;
            invalidate();
        }

        @Override protected void onDraw(Canvas c) {
            super.onDraw(c);
            float w = getWidth(), h = getHeight();
            float top = 8, bottom = h - 8;
            grid.setColor(line);
            for (int i = 0; i <= 4; i++) {
                float y = top + (bottom - top) * i / 4f;
                c.drawLine(0, y, w, y, grid);
            }
            if (count < 2) return;

            int n = Math.min(count, window);
            float max = Math.max(100, threshold * 2);
            float ty = bottom - (bottom - top) * Math.min(1, threshold / max);
            grid.setColor(danger);
            grid.setPathEffect(new DashPathEffect(new float[]{6, 6}, 0));
            c.drawLine(0, ty, w, ty, grid);
            grid.setPathEffect(null);

            float step = n <= 1 ? w : w / (n - 1);
            Path path = new Path();
            for (int i = 0; i < n; i++) {
                int idx = (head - n + i + CAP) % CAP;
                float v = Math.min(max * 1.25f, data[idx]);
                float x = i * step;
                float y = bottom - (bottom - top) * Math.min(1, v / max);
                if (i == 0) path.moveTo(x, y);
                else path.lineTo(x, y);
            }
            p.setColor(primary);
            c.drawPath(path, p);
            for (int i = 0; i < n; i++) {
                int idx = (head - n + i + CAP) % CAP;
                if (hit[idx] == 1) {
                    float v = Math.min(max * 1.25f, data[idx]);
                    float x = i * step;
                    float y = bottom - (bottom - top) * Math.min(1, v / max);
                    fill.setColor(danger);
                    c.drawCircle(x, y, 2.2f, fill);
                }
            }
        }
    }
}
