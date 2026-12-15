package com.clearblue.dynamicisland;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

/**
 * 灵动岛的设置页。左边是开关与各项参数，右边（横屏）是实时预览；
 * 「上下位置」就是给刘海 / 挖孔让路的那一项，拖动时会立刻把悬浮岛挪过去。
 */
public class MainActivity extends Activity {

    private Palette p;
    private IslandPill preview;
    private TextView previewTip;
    private TextView offsetValue;
    private TextView speedValue;
    private TextView idleValue;

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LocaleHelper.wrap(base));
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        
        SpringStyle.install(this);
if (LocaleHelper.applyIntent(this, getIntent())) { recreate(); return; }
        applyTheme();
        p = Palette.of(this);
        try {
            setContentView(build());
        } catch (Throwable t) {
            LinearLayout col = Ui.col(this);
            Ui.pad(col, this, 20, 40, 20, 20);
            col.addView(Ui.tv(this, getString(R.string.app_name), 20, p.text, true));
            col.addView(Ui.spacer(this, 10));
            col.addView(Ui.tv(this, t.getClass().getSimpleName() + ": " + t.getMessage(),
                    13, p.textSub));
            setContentView(col);
        }
    }

    private void applyTheme() {
        String t = LocaleHelper.theme(this);
        boolean dark;
        if ("dark".equals(t)) dark = true;
        else if ("light".equals(t)) dark = false;
        else dark = Palette.systemDark(this);
        setTheme(dark ? R.style.Theme_DI_Dark : R.style.Theme_DI_Light);
    }

    private View build() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(p.bg);

        ScrollView sv = Ui.scroll(this);
        LinearLayout col = Ui.col(this);
        int extraSide = 0;
        try {
            int sw = getResources().getDisplayMetrics().widthPixels;
            int cap = Ui.dp(this, 720);
            if (sw > cap) extraSide = (sw - cap) / 2;
        } catch (Throwable ignored) {
        }
        Ui.pad(col, this, 16 + extraSide, 16, 16 + extraSide, 22);
        sv.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(sv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        header(col);
        col.addView(Ui.spacer(this, 12));
        previewCard(col);
        col.addView(Ui.spacer(this, 12));
        switchCard(col);
        col.addView(Ui.spacer(this, 12));
        positionCard(col);
        col.addView(Ui.spacer(this, 12));
        lookCard(col);
        col.addView(Ui.spacer(this, 12));
        activityCard(col);
        col.addView(Ui.spacer(this, 12));
        permissionCard(col);
        col.addView(Ui.spacer(this, 12));
        filterCard(col);
        col.addView(Ui.spacer(this, 12));
        authCard(col);
        col.addView(Ui.spacer(this, 12));
        cleanCard(col);
        col.addView(Ui.spacer(this, 12));
        noteCard(col);
        return root;
    }

    // ---------- 页头 ----------

    private void header(LinearLayout col) {
        LinearLayout row = Ui.row(this);
        FrameLayout icon = new FrameLayout(this);
        icon.setBackground(Ui.bg(this, p.primary, 12));
        GlyphView g = new GlyphView(this);
        g.setGlyph(GlyphView.CLOCK);
        g.setTint(p.onPrimary);
        icon.addView(g, new FrameLayout.LayoutParams(Ui.dp(this, 22), Ui.dp(this, 22), Gravity.CENTER));
        row.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 38), Ui.dp(this, 38)));
        row.addView(Ui.hspacer(this, 12));
        LinearLayout t = Ui.col(this);
        t.addView(Ui.tv(this, getString(R.string.app_name), 20, p.text, true));
        t.addView(Ui.tv(this, getString(R.string.plugin_subtitle), 11.5f, p.textSub));
        row.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView chip = Ui.tv(this, getString(Prefs.enabled(this)
                ? R.string.state_on : R.string.state_off), 12, p.chipText, true);
        Ui.pad(chip, this, 12, 6, 12, 6);
        chip.setBackground(Ui.bg(this, p.chipBg, 20));
        row.addView(chip);
        col.addView(row);

        // 语言：简体 / 繁體 / English
        LinearLayout lang = Ui.row(this);
        Ui.pad(lang, this, 0, 10, 0, 0);
        String cur = LocaleHelper.language(this);
        String[][] options = {{"zh-CN", "简体"}, {"zh-TW", "繁體"}, {"en", "English"}};
        for (final String[] o : options) {
            TextView c = chip(o[1], cur.equals(o[0]));
            c.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    LocaleHelper.setLanguage(MainActivity.this, o[0]);
                    recreate();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = Ui.dp(this, 8);
            lang.addView(c, lp);
        }
        col.addView(lang);
    }

    // ---------- 预览 ----------

    private void previewCard(LinearLayout col) {
        LinearLayout card = card();
        card.addView(Ui.tv(this, getString(R.string.sec_preview), 15, p.text, true));
        card.addView(Ui.spacer(this, 10));

        LinearLayout stage = Ui.col(this);
        stage.setGravity(Gravity.CENTER_HORIZONTAL);
        stage.setBackground(Ui.bg(this, p.surfaceAlt, 14));
        Ui.pad(stage, this, 10, 22, 10, 22);
        preview = new IslandPill(this, p, new IslandPill.Host() {
            @Override
            public void onCollapseRequested() {
            }

            @Override
            public void onAction(String action) {
            }

            @Override
            public void onSwipe(int direction) {
            }
        }, new IslandPill.LayoutApplier() {
            @Override
            public void apply(int widthPx, int heightPx, int radiusPx, int offsetYPx) {
                if (preview == null) return;
                ViewGroup.LayoutParams lp = preview.getLayoutParams();
                if (lp != null) {
                    lp.width = widthPx;
                    lp.height = heightPx;
                    preview.setLayoutParams(lp);
                }
            }
        });
        preview.setFrameLoopEnabled(false);
        FrameLayout holder = new FrameLayout(this);
        holder.addView(preview, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        stage.addView(holder, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        card.addView(stage);

        previewTip = Ui.tv(this, getString(R.string.preview_tip), 12, p.textSub);
        Ui.pad(previewTip, this, 0, 10, 0, 0);
        card.addView(previewTip);

        applyPreviewData();
        col.addView(card);
    }

    private void applyPreviewData() {
        if (preview == null) return;
        int radius = Prefs.radius(this);
        int theme = Prefs.shapeTheme(this);
        if (theme == 1) radius = 15;
        else if (theme == 2) radius = 8;
        int previewColor = Prefs.color(this);
        String custom = Prefs.customColor(this);
        if (custom.length() > 0) {
            try {
                previewColor = android.graphics.Color.parseColor(
                        custom.startsWith("#") ? custom : "#" + custom);
            } catch (Throwable ignored) {
            }
        }
        preview.configure(Prefs.pillWidth(this), Prefs.pillHeight(this), radius,
                previewColor, 0);
        IslandPill.Item it = new IslandPill.Item();
        it.kind = IslandPill.Item.KIND_BATTERY;
        it.glyph = GlyphView.BOLT;
        it.compact = "78%";
        it.title = getString(R.string.title_charging);
        it.subtitle = getString(R.string.sub_charging, 78);
        it.progress = 0.78f;
        it.leftAction = getString(R.string.act_pause);
        it.leftGlyphAction = "preview";
        it.rightAction = getString(R.string.act_add_min);
        it.rightGlyphAction = "preview";
        it.quiet = true;
        preview.setItem(it);
        // 初始态就是收起的电量小胶囊，点了才会展开，不再一进来就是撑开的样子
        preview.setExpanded(false, false);
    }

    // ---------- 开关 ----------

    private void switchCard(LinearLayout col) {
        LinearLayout card = card();
        final Switch sw = new TrSwitch(this);
        sw.setChecked(Prefs.enabled(this));
        sw.setTextColor(p.text);
        sw.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(android.widget.CompoundButton button, boolean checked) {
                Prefs.setEnabled(MainActivity.this, checked);
                if (checked) {
                    if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(MainActivity.this)) {
                        askOverlay();
                        sw.setChecked(false);
                        Prefs.setEnabled(MainActivity.this, false);
                        return;
                    }
                    IslandService.start(MainActivity.this);
                } else {
                    IslandService.stop(MainActivity.this);
                }
                recreate();
            }
        });
        card.addView(rowWith(getString(R.string.opt_enable), getString(R.string.opt_enable_sub), sw));
        col.addView(card);
    }

    // ---------- 上下位置 ----------

    private TextView widthLabel;
    private TextView heightLabel;
    private TextView radiusLabel;

    private String radiusText() {
        int r = Prefs.radius(this);
        return r <= 0 ? getString(R.string.look_radius, getString(R.string.radius_auto))
                : getString(R.string.look_radius, String.valueOf(r));
    }

    /** 外观一键回到出厂（宽度/高度/圆角/颜色/速度），不用整个设置重置。 */
    private void resetLook() {
        Prefs.setPillWidth(this, 104);
        Prefs.setPillHeight(this, 34);
        Prefs.setRadius(this, 0);
        Prefs.setColorIndex(this, 0);
        Prefs.setSpeed(this, 100);
        Prefs.setBgAlpha(this, 100);
        Prefs.setGradient(this, false);
        Prefs.setCustomColor(this, "");
        Prefs.setCustomColor2(this, "");
        Prefs.setShapeTheme(this, 0);
        Prefs.setFontStroke(this, false);
        Prefs.setSound(this, false);
        Prefs.setArtColor(this, false);
        Prefs.setSignature(this, "");
        Prefs.setOffsetY(this, 6);
        IslandService.cmd(this, "restyle");
        recreate();
    }

    private void positionCard(LinearLayout col) {
        LinearLayout card = card();
        card.addView(Ui.tv(this, getString(R.string.sec_position), 15, p.text, true));
        card.addView(Ui.spacer(this, 4));
        card.addView(Ui.tv(this, getString(R.string.sec_position_sub), 12, p.textSub));

        offsetValue = Ui.tv(this, getString(R.string.value_dp, Prefs.offsetY(this)), 13, p.primary, true);
        Ui.pad(offsetValue, this, 0, 10, 0, 0);
        card.addView(offsetValue);

        SeekBar bar = seek(0, 240, Prefs.offsetY(this));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                offsetValue.setText(getString(R.string.value_dp, progress));
            }

            @Override
            public void onStartTrackingTouch(SeekBar sb) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar sb) {
                Prefs.setOffsetY(MainActivity.this, sb.getProgress());
                IslandService.reload(MainActivity.this);
            }
        });
        card.addView(bar);
        col.addView(card);
    }

    // ---------- 外观 ----------

    private void lookCard(LinearLayout col) {
        LinearLayout card = card();
        card.addView(Ui.tv(this, getString(R.string.sec_look), 15, p.text, true));
        card.addView(Ui.spacer(this, 8));

        widthLabel = label(getString(R.string.look_width, Prefs.pillWidth(this)));
        card.addView(widthLabel);
        SeekBar w = seek(60, 200, Prefs.pillWidth(this));
        w.setOnSeekBarChangeListener(simple(new BarListener() {
            @Override
            public void onDone(int v) {
                Prefs.setPillWidth(MainActivity.this, v);
                widthLabel.setText(getString(R.string.look_width, v));
                applyPreviewData();
                IslandService.reload(MainActivity.this);
            }
        }));
        card.addView(w);

        heightLabel = label(getString(R.string.look_height, Prefs.pillHeight(this)));
        card.addView(heightLabel);
        SeekBar h = seek(24, 56, Prefs.pillHeight(this));
        h.setOnSeekBarChangeListener(simple(new BarListener() {
            @Override
            public void onDone(int v) {
                Prefs.setPillHeight(MainActivity.this, v);
                heightLabel.setText(getString(R.string.look_height, v));
                applyPreviewData();
                IslandService.reload(MainActivity.this);
            }
        }));
        card.addView(h);

        radiusLabel = label(radiusText());
        card.addView(radiusLabel);
        SeekBar r = seek(0, 28, Prefs.radius(this));
        r.setOnSeekBarChangeListener(simple(new BarListener() {
            @Override
            public void onDone(int v) {
                Prefs.setRadius(MainActivity.this, v);
                radiusLabel.setText(radiusText());
                applyPreviewData();
                IslandService.cmd(MainActivity.this, "restyle");
            }
        }));
        card.addView(r);

        card.addView(label(getString(R.string.look_color)));
        LinearLayout colors = Ui.row(this);
        for (int i = 0; i < Prefs.COLORS.length; i++) {
            final int index = i;
            View dot = new View(this);
            dot.setBackground(Ui.bg(this, Prefs.COLORS[i], 12));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    Ui.dp(this, 30), Ui.dp(this, 30));
            lp.rightMargin = Ui.dp(this, 8);
            dot.setAlpha(Prefs.colorIndex(this) == i ? 1f : 0.45f);
            dot.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Prefs.setColorIndex(MainActivity.this, index);
                    // 预设和自定义是同一个出口：选预设就把自定义色清掉，否则永远被覆盖
                    Prefs.setCustomColor(MainActivity.this, "");
                    for (int k = 0; k < colors.getChildCount(); k++) {
                        colors.getChildAt(k).setAlpha(k == index ? 1f : 0.45f);
                    }
                    applyPreviewData();
                    IslandService.cmd(MainActivity.this, "restyle");
                }
            });
            colors.addView(dot, lp);
        }
        View customDot = new View(this);
        String curCustom = Prefs.customColor(this);
        int customColor = 0xFF16B98C;
        if (curCustom.length() > 0) {
            try {
                customColor = android.graphics.Color.parseColor(
                        curCustom.startsWith("#") ? curCustom : "#" + curCustom);
            } catch (Throwable ignored) {
            }
        }
        customDot.setBackground(Ui.bg(this, customColor, 12));
        LinearLayout.LayoutParams customLp = new LinearLayout.LayoutParams(
                Ui.dp(this, 30), Ui.dp(this, 30));
        customDot.setAlpha(curCustom.length() > 0 ? 1f : 0.45f);
        customDot.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                // 保留当前自定义色（没有的话就用当前预设作为起点）
                String now = Prefs.customColor(MainActivity.this);
                if (now.length() == 0) {
                    int c = Prefs.color(MainActivity.this);
                    Prefs.setCustomColor(MainActivity.this,
                            String.format("#%06X", c & 0xFFFFFF));
                }
                applyPreviewData();
                IslandService.cmd(MainActivity.this, "restyle");
            }
        });
        colors.addView(customDot, customLp);
        card.addView(colors);

        card.addView(label("自定义主色 / 渐变第二色（#RRGGBB，留空用预设）"));
        LinearLayout hexRow = Ui.row(this);
        EditText hex1 = hexField("主色", Prefs.customColor(this));
        hex1.addTextChangedListener(sigWatcher(true));
        EditText hex2 = hexField("第二色", Prefs.customColor2(this));
        hex2.addTextChangedListener(sigWatcher(false));
        LinearLayout.LayoutParams h1 = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        LinearLayout.LayoutParams h2 = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        h2.leftMargin = Ui.dp(this, 8);
        hexRow.addView(hex1, h1);
        hexRow.addView(hex2, h2);
        card.addView(hexRow);

        card.addView(label("背景不透明度"));
        SeekBar alphaBar = seek(30, 100, Prefs.bgAlpha(this));
        final TextView alphaValue = label("不透明度 " + Prefs.bgAlpha(this) + "%");
        card.addView(alphaValue);
        alphaBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar sb, int v, boolean user) {
                int shown = v + 30;
                alphaValue.setText("不透明度 " + shown + "%");
                if (!user) return;
                Prefs.setBgAlpha(MainActivity.this, v + 30);
                IslandService.cmd(MainActivity.this, "restyle");
            }
            public void onStartTrackingTouch(SeekBar sb) {}
            public void onStopTrackingTouch(SeekBar sb) {
                Prefs.setBgAlpha(MainActivity.this, sb.getProgress() + 30);
                IslandService.cmd(MainActivity.this, "restyle");
            }
        });
        card.addView(alphaBar);

        // 三线调色：色相 / 饱和度 / 明度，比手输十六进制直观
        card.addView(label("手动调色（色相 / 饱和度 / 明度）"));
        final TextView swatch = new TrTextView(this);
        swatch.setHeight(Ui.dp(this, 34));
        swatch.setText("当前色");
        swatch.setGravity(Gravity.CENTER);
        swatch.setTextColor(0xFF0E2C24);
        GradientDrawable sw = new GradientDrawable();
        sw.setColor(Prefs.color(this));
        sw.setCornerRadius(Ui.dp(this, 10));
        swatch.setBackground(sw);
        card.addView(swatch);

        float[] hsv = new float[3];
        android.graphics.Color.colorToHSV(Prefs.color(this), hsv);
        final float[] cur = {hsv[0], hsv[1], hsv[2]};
        final SeekBar hue = seek(0, 360, (int) cur[0]);
        final SeekBar sat = seek(0, 100, (int) (cur[1] * 100));
        final SeekBar val = seek(0, 100, (int) (cur[2] * 100));
        final Runnable applyHsv = new Runnable() {
            @Override
            public void run() {
                int c = android.graphics.Color.HSVToColor(new float[]{
                        cur[0], cur[1], cur[2]});
                Prefs.setCustomColor(MainActivity.this, String.format("#%06X", c & 0xFFFFFF));
                GradientDrawable g = new GradientDrawable();
                g.setColor(c);
                g.setCornerRadius(Ui.dp(MainActivity.this, 10));
                swatch.setBackground(g);
                applyPreviewData();
                IslandService.cmd(MainActivity.this, "restyle");
            }
        };
        SeekBar.OnSeekBarChangeListener l = new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar sb, int v, boolean user) {
                if (sb == hue) cur[0] = v;
                else if (sb == sat) cur[1] = v / 100f;
                else cur[2] = Math.max(0.05f, v / 100f);
                if (user) applyHsv.run();
            }
            public void onStartTrackingTouch(SeekBar sb) {}
            public void onStopTrackingTouch(SeekBar sb) { applyHsv.run(); }
        };
        hue.setOnSeekBarChangeListener(l);
        sat.setOnSeekBarChangeListener(l);
        val.setOnSeekBarChangeListener(l);
        card.addView(label("色相"));
        card.addView(hue);
        card.addView(label("饱和度"));
        card.addView(sat);
        card.addView(label("明度"));
        card.addView(val);

        // 颜色盘：点一下就能选，三根滑杆和色块会跟着跳过去
        LinearLayout palette = Ui.row(this);
        int[] paletteColors = {0xFF16B98C, 0xFF6FA8FF, 0xFFA98BFF, 0xFFE0526A,
                0xFFF0A85A, 0xFF8A8F98, 0xFF4FD1C5, 0xFF37C871, 0xFF5B6CFF,
                0xFFF5C542, 0xFFE86FA8, 0xFF3A3F47};
        for (final int pc : paletteColors) {
            View dot = new View(this);
            GradientDrawable g = new GradientDrawable();
            g.setColor(pc);
            g.setCornerRadius(Ui.dp(this, 18));
            dot.setBackground(g);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(0, Ui.dp(this, 28), 1f);
            dlp.rightMargin = Ui.dp(this, 4);
            palette.addView(dot, dlp);
            dot.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    float[] h = new float[3];
                    android.graphics.Color.colorToHSV(pc, h);
                    cur[0] = h[0];
                    cur[1] = h[1];
                    cur[2] = h[2];
                    hue.setProgress((int) h[0]);
                    sat.setProgress((int) (h[1] * 100));
                    val.setProgress(Math.max(5, (int) (h[2] * 100)));
                    // 用色盘/滑杆就是在用自定义色，预设高亮要退下去
                    for (int k = 0; k < colors.getChildCount() - 1; k++) {
                        colors.getChildAt(k).setAlpha(0.45f);
                    }
                    colors.getChildAt(colors.getChildCount() - 1).setAlpha(1f);
                    applyHsv.run();
                }
            });
        }
        card.addView(label("颜色盘"));
        card.addView(palette);

        card.addView(toggle("渐变底色", "主色到第二色的斜向渐变",
                "__gradient", Prefs.gradient(this)));

        // 第二色也有自己的色盘，渐变打开后两边都能单独换
        card.addView(label("渐变第二色色盘"));
        LinearLayout gradPalette = Ui.row(this);
        for (final int pc : paletteColors) {
            View dot = new View(this);
            GradientDrawable g = new GradientDrawable();
            g.setColor(pc);
            g.setCornerRadius(Ui.dp(this, 18));
            dot.setBackground(g);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(0, Ui.dp(this, 26), 1f);
            dlp.rightMargin = Ui.dp(this, 4);
            gradPalette.addView(dot, dlp);
            dot.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Prefs.setCustomColor2(MainActivity.this,
                            String.format("#%06X", pc & 0xFFFFFF));
                    hex2.setText(String.format("#%06X", pc & 0xFFFFFF));
                    Prefs.setGradient(MainActivity.this, true);
                    applyPreviewData();
                    IslandService.cmd(MainActivity.this, "restyle");
                }
            });
        }
        card.addView(gradPalette);

        speedValue = label(getString(R.string.look_speed,
                Math.round(Prefs.speed(this) * 100)));
        card.addView(speedValue);
        SeekBar s = seek(40, 200, Math.round(Prefs.speed(this) * 100));
        s.setOnSeekBarChangeListener(simple(new BarListener() {
            @Override
            public void onDone(int v) {
                Prefs.setSpeed(MainActivity.this, v);
                speedValue.setText(getString(R.string.look_speed, v));
                IslandService.reload(MainActivity.this);
            }
        }));
        card.addView(s);

        idleValue = label(getString(R.string.look_idle, Prefs.idleSeconds(this)));
        card.addView(idleValue);
        SeekBar idleBar = seek(0, 30, Prefs.idleSeconds(this));
        card.addView(label("岛上签名（展开时显示在角落）"));
        EditText sig = new TrEditText(this);
        sig.setText(Prefs.signature(this));
        sig.setHint("比如 ClearBlue");
        sig.setTextSize(13);
        sig.setTextColor(p.text);
        sig.setSingleLine(true);
        GradientDrawable sigBg = new GradientDrawable();
        sigBg.setColor(p.surfaceAlt);
        sigBg.setCornerRadius(Ui.dp(this, 12));
        sig.setBackground(sigBg);
        Ui.pad(sig, this, 12, 8, 12, 8);
        sig.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(android.text.Editable e) {
                Prefs.setSignature(MainActivity.this, e.toString());
                IslandService.reload(MainActivity.this);
            }
        });
        card.addView(sig);

        card.addView(label("形状主题"));
        LinearLayout shapes = Ui.row(this);
        String[] shapeNames = {"胶囊", "圆角", "方角"};
        for (int i = 0; i < shapeNames.length; i++) {
            final int idx = i;
            TextView c = chip(shapeNames[i], Prefs.shapeTheme(this) == i);
            c.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Prefs.setShapeTheme(MainActivity.this, idx);
                    applyPreviewData();
                    IslandService.cmd(MainActivity.this, "restyle");
                    recreate();
                }
            });
            shapeRowAdd(shapes, c);
        }
        card.addView(shapes);

        card.addView(toggle("左右图标对调", "把岛上的左右两个按钮位置互换",
                "__swap", Prefs.swapActions(this)));
        card.addView(toggle("字体描边", "深色壁纸上文字加一圈淡描边",
                "__stroke", Prefs.fontStroke(this)));
        card.addView(toggle("提示音", "展开和收起时轻轻一声",
                "__sound", Prefs.sound(this)));
        card.addView(toggle("封面配色", "有音乐时用封面主色给岛上色",
                "__artcolor", Prefs.artColor(this)));

        card.addView(Ui.spacer(this, 6));
        card.addView(Ui.action(this, "恢复默认外观", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                resetLook();
            }
        }));
        idleBar.setOnSeekBarChangeListener(simple(new BarListener() {
            @Override
            public void onDone(int v) {
                Prefs.setIdleSeconds(MainActivity.this, v);
                idleValue.setText(getString(R.string.look_idle, v));
                IslandService.reload(MainActivity.this);
            }
        }));
        card.addView(idleBar);
        card.addView(Ui.tv(this, getString(R.string.look_idle_note), 11.5f, p.textSub));
        card.addView(Ui.spacer(this, 6));
        col.addView(card);
    }

    // ---------- 实时活动 ----------

    private void activityCard(LinearLayout col) {
        LinearLayout card = card();
        card.addView(Ui.tv(this, getString(R.string.sec_activity), 15, p.text, true));
        card.addView(Ui.spacer(this, 6));
        card.addView(toggle(getString(R.string.act_battery),
                getString(R.string.act_battery_sub), "act_battery", Prefs.showBattery(this)));
        card.addView(toggle(getString(R.string.act_timer),
                getString(R.string.act_timer_sub), "act_timer", Prefs.showTimer(this)));
        card.addView(toggle(getString(R.string.act_music),
                getString(R.string.act_music_sub), "act_music", Prefs.showMusic(this)));
        card.addView(toggle(getString(R.string.act_notif),
                getString(R.string.act_notif_sub), "act_notif", Prefs.showNotif(this)));
        card.addView(toggle(getString(R.string.act_call),
                getString(R.string.act_call_sub), "act_call", Prefs.showCall(this)));
        card.addView(toggle(getString(R.string.act_intercept),
                getString(R.string.act_intercept_sub), "__intercept", Prefs.interceptNotif(this)));

        card.addView(Ui.spacer(this, 8));
        LinearLayout quick = Ui.row(this);
        // 多枚计时可以同时跑：1 / 5 / 25 分钟各一条，互不顶替
        int[] mins = {1, 5, 25};
        for (int k = 0; k < mins.length; k++) {
            final int m = mins[k];
            TextView start = chip(m + " 分钟计时", k == 1);
            start.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(MainActivity.this)) {
                        askOverlay();
                        return;
                    }
                    Prefs.setEnabled(MainActivity.this, true);
                    IslandService.timer(MainActivity.this, m);
                }
            });
            quick.addView(start);
            quick.addView(Ui.hspacer(this, 8));
        }
        TextView watch = chip("秒表", false);
        watch.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Prefs.setEnabled(MainActivity.this, true);
                IslandService.cmd(MainActivity.this, "stopwatch_start");
            }
        });
        quick.addView(watch);
        quick.addView(Ui.hspacer(this, 8));
        TextView stop = chip("全部停止", false);
        stop.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                IslandService.cmd(MainActivity.this, "timer_clear_all");
            }
        });
        quick.addView(stop);
        card.addView(quick);
        col.addView(card);
    }

    private EditText hexField(String hint, String value) {
        EditText e = new TrEditText(this);
        e.setHint(hint);
        e.setSingleLine(true);
        e.setText(value);
        e.setTextSize(12.5f);
        e.setTextColor(p.text);
        e.setHintTextColor(p.textSub);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(p.surfaceAlt);
        bg.setCornerRadius(Ui.dp(this, 12));
        e.setBackground(bg);
        Ui.pad(e, this, 10, 8, 10, 8);
        return e;
    }

    private android.text.TextWatcher sigWatcher(final boolean first) {
        return new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(android.text.Editable e) {
                String v = e.toString().trim();
                if (first) Prefs.setCustomColor(MainActivity.this, v);
                else Prefs.setCustomColor2(MainActivity.this, v);
                applyPreviewData();
                IslandService.cmd(MainActivity.this, "restyle");
            }
        };
    }

    private void shapeRowAdd(LinearLayout row, View v) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = Ui.dp(this, 8);
        row.addView(v, lp);
    }

    private View toggle(String title, String sub, final String key, boolean checked) {
        final Switch sw = new TrSwitch(this);
        sw.setChecked(checked);
        sw.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(android.widget.CompoundButton button, boolean v) {
                if ("__swap".equals(key)) {
                    Prefs.setSwapActions(MainActivity.this, v);
                    IslandService.reload(MainActivity.this);
                    return;
                }
                if ("__stroke".equals(key)) {
                    Prefs.setFontStroke(MainActivity.this, v);
                    IslandService.reload(MainActivity.this);
                    return;
                }
                if ("__sound".equals(key)) {
                    Prefs.setSound(MainActivity.this, v);
                    return;
                }
                if ("__gradient".equals(key)) {
                    Prefs.setGradient(MainActivity.this, v);
                    if (v && Prefs.customColor2(MainActivity.this).length() == 0) {
                        // 开渐变时第二色空着会退成“几乎同色”，先给一个错开色相的第二色
                        int base = Prefs.color(MainActivity.this);
                        String custom = Prefs.customColor(MainActivity.this);
                        if (custom.length() > 0) {
                            try {
                                base = android.graphics.Color.parseColor(
                                        custom.startsWith("#") ? custom : "#" + custom);
                            } catch (Throwable ignored) {
                            }
                        }
                        float[] hsv = new float[3];
                        android.graphics.Color.colorToHSV(base, hsv);
                        hsv[0] = (hsv[0] + 48f) % 360f;
                        hsv[1] = Math.min(1f, hsv[1] * 0.9f + 0.1f);
                        int c2 = android.graphics.Color.HSVToColor(hsv);
                        Prefs.setCustomColor2(MainActivity.this,
                                String.format("#%06X", c2 & 0xFFFFFF));
                    }
                    applyPreviewData();
                    IslandService.cmd(MainActivity.this, "restyle");
                    return;
                }
                if ("__artcolor".equals(key)) {
                    Prefs.setArtColor(MainActivity.this, v);
                    IslandService.reload(MainActivity.this);
                    return;
                }
                if ("__intercept".equals(key)) {
                    Prefs.setInterceptNotif(MainActivity.this, v);
                } else {
                    Prefs.setActivity(MainActivity.this, key, v);
                }
                IslandService.reload(MainActivity.this);
            }
        });
        return rowWith(title, sub, sw);
    }

    // ---------- 权限 ----------

    private void permissionCard(LinearLayout col) {
        LinearLayout card = card();
        card.addView(Ui.tv(this, getString(R.string.sec_permission), 15, p.text, true));
        card.addView(Ui.spacer(this, 6));
        card.addView(Ui.tv(this, getString(R.string.sec_permission_sub), 12, p.textSub));

        card.addView(permRow(getString(R.string.perm_overlay),
                getString(R.string.perm_overlay_sub),
                Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(this), new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        askOverlay();
                    }
                }));
        card.addView(permRow(getString(R.string.perm_notif_listener),
                getString(R.string.perm_notif_listener_sub),
                NotifListener.granted(this), new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        NotifListener.openSettings(MainActivity.this);
                    }
                }));
        card.addView(permRow(getString(R.string.perm_phone),
                getString(R.string.perm_phone_sub),
                Build.VERSION.SDK_INT < 23
                        || (checkSelfPermission(android.Manifest.permission.READ_PHONE_STATE)
                        == PackageManager.PERMISSION_GRANTED
                        && checkSelfPermission(android.Manifest.permission.ANSWER_PHONE_CALLS)
                        == PackageManager.PERMISSION_GRANTED), new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (Build.VERSION.SDK_INT >= 23) {
                            requestPermissions(new String[]{
                                    android.Manifest.permission.READ_PHONE_STATE,
                                    android.Manifest.permission.ANSWER_PHONE_CALLS}, 201);
                        }
                    }
                }));
        card.addView(permRow(getString(R.string.perm_notify),
                getString(R.string.perm_notify_sub),
                Build.VERSION.SDK_INT < 33
                        || checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                        == PackageManager.PERMISSION_GRANTED, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (Build.VERSION.SDK_INT >= 33) {
                            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 202);
                        }
                    }
                }));
        col.addView(card);
    }

    private View permRow(String title, String sub, boolean granted, View.OnClickListener l) {
        LinearLayout row = Ui.row(this);
        Ui.pad(row, this, 0, 8, 0, 8);
        LinearLayout texts = Ui.col(this);
        texts.addView(Ui.tv(this, title, 13.5f, p.text, true));
        texts.addView(Ui.tv(this, sub, 11.5f, p.textSub));
        row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView state = Ui.tv(this, getString(granted ? R.string.state_granted : R.string.state_need),
                12, granted ? p.primary : p.danger, true);
        Ui.pad(state, this, 10, 5, 10, 5);
        state.setBackground(Ui.bg(this, p.surfaceAlt, 12));
        row.addView(state);
        row.setOnClickListener(l);
        Ui.clickable(this, row, p, 10);
        return row;
    }

    private void askOverlay() {
        try {
            Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Throwable t) {
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION));
            } catch (Throwable ignored) {
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        recreate();
    }

    @Override
    protected void onResume() {
                super.onResume();
        if (((android.view.ViewGroup) findViewById(android.R.id.content)).getChildCount() == 0) return;
        if (preview != null) applyPreviewData();
    }

    // ---------- 小工具 ----------

    /** 维护：日志入口已去掉，只留一个一键清理，清完顺手把目录也删掉。 */
    private void cleanCard(LinearLayout col) {
        LinearLayout card = card();
        card.addView(Ui.tv(this, "维护", 15, p.text, true));
        card.addView(Ui.spacer(this, 6));
        card.addView(Ui.tv(this, "日常日志对这个软件基本用不上，入口已经去掉。下面这个按钮会删掉残留的日志文件，并把日志目录一起清掉。",
                12.5f, p.textSub));
        TextView btn = Ui.action(this, "一键清理日志", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int n = 0;
                try {
                    getSharedPreferences("diag", MODE_PRIVATE).edit().clear().commit();
                    java.io.File f = new java.io.File(getFilesDir(), "diag_log.txt");
                    if (f.exists() && f.delete()) n++;
                    java.io.File dir = new java.io.File(getFilesDir(), "logs");
                    if (dir.exists()) {
                        java.io.File[] kids = dir.listFiles();
                        if (kids != null) {
                            for (java.io.File k : kids) if (k.delete()) n++;
                        }
                        dir.delete();
                    }
                } catch (Throwable ignored) {
                }
                Tr.toast(MainActivity.this,
                        n > 0 ? "已清理 " + n + " 个日志文件，日志目录已删除" : "没有残留日志，目录已清理",
                        android.widget.Toast.LENGTH_SHORT).show();
            }
        });
        card.addView(btn);
        col.addView(card);
    }

    /** 诊断卡保留方法体但不再挂到页面上，避免旧代码引用报错。 */
    private void diagCard(LinearLayout col) {
        LinearLayout c = card();
        c.addView(Ui.tv(this, "诊断与日志", 15, p.text, true));
        android.content.SharedPreferences d =
                getSharedPreferences("diag", MODE_PRIVATE);
        int sessions = d.getInt("sessions", -1);
        long at = d.getLong("at", 0);
        String state = d.getString("state", "还没有数据");
        c.addView(Ui.tv(this, "活动媒体会话：" + (sessions < 0 ? "未知" : sessions + " 个"),
                12.5f, p.textSub));
        c.addView(Ui.tv(this, "当前状态：" + state, 12.5f, p.textSub));
        c.addView(Ui.tv(this, "最近更新："
                + (at == 0 ? "—" : new java.text.SimpleDateFormat("HH:mm:ss",
                java.util.Locale.getDefault()).format(new java.util.Date(at))),
                12.5f, p.textSub));
        c.addView(Ui.tv(this, "音量键监听：" + (volServiceOn() ? "已开启" : "未开启")
                + "（开了才会在按音量键时弹音量条）", 11.5f, p.textSub));
        c.addView(Ui.action(this, volServiceOn() ? "音量键监听已开启" : "开启音量键监听",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (volServiceOn()) return;
                        try {
                            startActivity(new Intent(
                                    Settings.ACTION_ACCESSIBILITY_SETTINGS));
                            Tr.toast(MainActivity.this,
                                    "在无障碍里找到「灵动岛音量键」并打开",
                                    android.widget.Toast.LENGTH_LONG).show();
                        } catch (Throwable ignored) {
                        }
                    }
                }));
        c.addView(Ui.tv(this, "通知使用权：" + (NotifListener.granted(this) ? "已授权" : "未授权")
                + " · 悬浮窗：" + (Settings.canDrawOverlays(this) ? "已授权" : "未授权"),
                12.5f, p.textSub));

        LinearLayout btns = Ui.row(this);
        Ui.pad(btns, this, 0, 10, 0, 0);
        btns.addView(Ui.action(this, "导出日志", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                exportLog();
            }
        }));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = Ui.dp(MainActivity.this, 10);
        btns.addView(Ui.action(this, "刷新", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                recreate();
            }
        }), lp);
        c.addView(btns);
        col.addView(c);
    }

    /** 把 diag_log.txt 拷到外部目录，用户能直接找到并发出来。 */
    private boolean volServiceOn() {
        try {
            String flat = Settings.Secure.getString(getContentResolver(),
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            return flat != null && flat.contains(getPackageName() + "/"
                    + VolumeKeyService.class.getName());
        } catch (Throwable e) {
            return false;
        }
    }

    private void exportLog() {
        try {
            java.io.File src = new java.io.File(getFilesDir(), "diag_log.txt");
            java.io.File dir = getExternalFilesDir(null);
            if (dir == null) dir = getFilesDir();
            java.io.File out = new java.io.File(dir, "island-log.txt");
            java.io.InputStream in = new java.io.FileInputStream(src);
            java.io.OutputStream os = new java.io.FileOutputStream(out);
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
            in.close();
            os.close();
            Tr.toast(this, "已导出到 " + out.getAbsolutePath(),
                    android.widget.Toast.LENGTH_LONG).show();
        } catch (Throwable t) {
            Tr.toast(this, "还没有日志，先用一会儿再导",
                    android.widget.Toast.LENGTH_SHORT).show();
        }
    }

    /** 通知过滤：按包名或正文关键词挡住，不进岛；媒体通知不受影响。 */
    private void filterCard(LinearLayout col) {
        LinearLayout c = card();
        c.addView(Ui.tv(this, "通知过滤", 14, p.text, true));
        c.addView(Ui.tv(this, "按应用包名或正文关键词挡住通知，挡住的不会进岛，也不会被撤回。音乐、通话类通知永远放行。",
                11.5f, p.textSub));
        String pkgs = Prefs.notifMutedPackages(this);
        String words = Prefs.notifMutedWords(this);
        int n = countLines(pkgs) + countLines(words);
        c.addView(Ui.tv(this, n == 0 ? "当前没有过滤规则" : "当前有 " + n + " 条过滤规则",
                12, n == 0 ? p.textSub : p.primary, true));
        LinearLayout btns = Ui.row(this);
        Ui.pad(btns, this, 0, 10, 0, 0);
        btns.addView(Ui.action(this, "屏蔽应用", new View.OnClickListener() {
            @Override public void onClick(View v) { editFilter(true); }
        }));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = Ui.dp(MainActivity.this, 10);
        btns.addView(Ui.action(this, "屏蔽关键词", new View.OnClickListener() {
            @Override public void onClick(View v) { editFilter(false); }
        }), lp);
        c.addView(btns);
        if (n > 0) {
            c.addView(Ui.action(this, "清空全部规则", new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Prefs.setNotifMuted(MainActivity.this, "", "");
                    recreate();
                }
            }));
        }
        col.addView(c);
    }

    private int countLines(String raw) {
        if (raw == null || raw.length() == 0) return 0;
        int n = 0;
        for (String one : raw.split("[\\n,，;；]")) if (one.trim().length() > 0) n++;
        return n;
    }

    private void editFilter(final boolean byPackage) {
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, byPackage ? "屏蔽这些应用" : "屏蔽含这些词的通知"));
        body.addView(Sheet.note(this, p, byPackage
                ? "一行一个包名，或用逗号分隔。例：com.tencent.mm"
                : "一行一个词，或用逗号分隔；正文里出现任一词就挡掉。"));
        EditText input = new TrEditText(this);
        input.setText(byPackage ? Prefs.notifMutedPackages(this) : Prefs.notifMutedWords(this));
        input.setHint(byPackage ? "com.example.app" : "广告，促销，砍一刀");
        input.setTextSize(13);
        input.setMinLines(3);
        input.setGravity(android.view.Gravity.TOP | android.view.Gravity.START);
        Ui.pad(input, this, 12, 10, 12, 10);
        body.addView(input);
        final android.app.AlertDialog dlg = Sheet.show(this, p, body);
        LinearLayout okRow = Sheet.tap(Sheet.row(this, p, "保存", null, p.primary),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        String val = input.getText().toString().trim();
                        if (byPackage) Prefs.setNotifMuted(MainActivity.this, val, Prefs.notifMutedWords(MainActivity.this));
                        else Prefs.setNotifMuted(MainActivity.this, Prefs.notifMutedPackages(MainActivity.this), val);
                        dlg.dismiss();
                        recreate();
                    }
                });
        body.addView(okRow);
    }

    private void authCard(LinearLayout col) {
        LinearLayout c = card();
        c.addView(Ui.tv(this, "灵动岛授权", 14, p.text, true));
        c.addView(Ui.tv(this, "别的应用要用任务页时，会先弹授权页；这里能看到谁被授权，也能撤销。",
                11.5f, p.textSub));
        LinearLayout countRow = Ui.row(this);
        countRow.addView(Ui.tv(this, "已授权 " + arrCount() + " 个应用", 12, p.text, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView refresh = Ui.tv(this, "刷新", 12, p.primary, true);
        refresh.setPadding(Ui.dp(this, 10), Ui.dp(this, 4), 0, Ui.dp(this, 4));
        refresh.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { recreate(); }
        });
        countRow.addView(refresh);
        c.addView(countRow);
        c.addView(Ui.spacer(this, 8));
        org.json.JSONArray arr = AuthStore.list(this);
        if (arr.length() == 0) {
            c.addView(Ui.tv(this, "还没有应用获得授权", 12, p.textSub));
        }
        for (int i = 0; i < arr.length(); i++) {
            org.json.JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            final String pkg = o.optString("pkg");
            String pages = o.optString("pages");
            LinearLayout row = Ui.row(this);
            row.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
            LinearLayout texts = Ui.col(this);
            texts.addView(Ui.tv(this, AuthStore.label(this, pkg), 13, p.text, true));
            long exp = o.optLong("expire", 0);
            long at = o.optLong("at", 0);
            String when = exp <= 0 ? "长期" : "至 " + new java.text.SimpleDateFormat("yyyy-MM-dd",
                    java.util.Locale.getDefault()).format(new java.util.Date(exp));
            String time = at <= 0 ? "" : new java.text.SimpleDateFormat("MM-dd HH:mm",
                    java.util.Locale.getDefault()).format(new java.util.Date(at));
            texts.addView(Ui.tv(this, pkg + " · " + pages + " · " + when
                    + (time.length() > 0 ? " · " + time : ""), 10.5f, p.textSub));
            row.addView(texts, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView revoke = Ui.tv(this, "撤销", 12, 0xFFE26666, true);
            revoke.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 4), Ui.dp(this, 6));
            revoke.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    AuthStore.revoke(MainActivity.this, pkg);
                    recreate();
                }
            });
            row.addView(revoke);
            c.addView(row);
        }
        org.json.JSONArray logs = AuthStore.audits(this);
        if (logs.length() > 0) {
            c.addView(Ui.spacer(this, 8));
            c.addView(Ui.tv(this, "最近调用", 12, p.text, true));
            for (int i = logs.length() - 1; i >= 0 && i >= logs.length() - 3; i--) {
                org.json.JSONObject o = logs.optJSONObject(i);
                if (o == null) continue;
                c.addView(Ui.tv(this, o.optString("page") + " · " + o.optString("text"), 10.5f, p.textSub));
            }
        }
        col.addView(c);
    }

    private int arrCount() {
        return AuthStore.list(this).length();
    }

    private LinearLayout card() {
        LinearLayout c = Ui.col(this);
        c.setBackground(Ui.bg(this, p.surface, 16));
        Ui.pad(c, this, 14, 12, 14, 12);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, 2);
        c.setLayoutParams(lp);
        return c;
    }

    private LinearLayout rowWith(CharSequence title, CharSequence sub, View action) {
        LinearLayout row = Ui.row(this);
        Ui.pad(row, this, 0, 8, 0, 8);
        LinearLayout texts = Ui.col(this);
        texts.addView(Ui.tv(this, title, 14, p.text, true));
        if (!TextUtils.isEmpty(sub)) texts.addView(Ui.tv(this, sub, 11.5f, p.textSub));
        row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(action, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return row;
    }

    private TextView label(CharSequence s) {
        TextView t = Ui.tv(this, s, 12.5f, p.textSub);
        Ui.pad(t, this, 0, 10, 0, 4);
        return t;
    }

    private TextView chip(CharSequence s, boolean primary) {
        // 预设按钮也跟随用户自定义的岛主色，不再固定写死一种绿
        int accent = p.primary;
        try {
            String hex = Prefs.customColor(this);
            if (hex != null && hex.trim().length() > 0) {
                accent = android.graphics.Color.parseColor(
                        hex.startsWith("#") ? hex.trim() : "#" + hex.trim());
            }
        } catch (Throwable ignored) {
        }
        int on = (((accent >> 16 & 0xFF) * 0.299f + (accent >> 8 & 0xFF) * 0.587f
                + (accent & 0xFF) * 0.114f) > 160) ? 0xFF10201C : 0xFFF4FFFA;
        TextView t = Ui.tv(this, s, 13, primary ? on : p.text, true);
        t.setGravity(Gravity.CENTER);
        Ui.pad(t, this, 14, 9, 14, 9);
        t.setBackground(Ui.bg(this, primary ? accent : p.surfaceAlt, 12));
        return t;
    }

    private SeekBar seek(int min, int max, int value) {
        SeekBar bar = new SeekBar(this);
        bar.setMax(max - min);
        bar.setProgress(Math.max(0, Math.min(max - min, value - min)));
        Ui.pad(bar, this, 0, 4, 0, 4);
        return bar;
    }

    private interface BarListener {
        void onDone(int value);
    }

    private SeekBar.OnSeekBarChangeListener simple(final BarListener l) {
        return new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
            }

            @Override
            public void onStartTrackingTouch(SeekBar sb) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar sb) {
                l.onDone(sb.getProgress());
            }
        };
    }

    private void noteCard(LinearLayout col) {
        LinearLayout note = card();
        note.setBackground(Ui.bg(this, p.surfaceAlt, 14));
        note.addView(Ui.tv(this, getString(R.string.note_body), 12, p.textSub));
        col.addView(note);
    }
}
