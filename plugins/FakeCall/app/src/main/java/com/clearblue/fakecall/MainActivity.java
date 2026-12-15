package com.clearblue.fakecall;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/**
 * 假来电：输入任意号码后，在本机模拟一通来电。
 * 不拨真电话；铃声、震动、语音都由本机播放。可按需写入系统通话记录和通讯录。
 */
public class MainActivity extends Activity {

    private Palette p;
    private boolean night;
    private final Handler ui = new Handler(Looper.getMainLooper());

    private EditText numberInput, nameInput, scriptInput;
    private TextView avatar, previewName, previewNumber, delayLabel, action, logView, themeLabel;
    private TextView ringChip, vibrateChip, voiceChip, autoChip, systemChip, pluginChip, logChip, contactChip;
    private LinearLayout presetRow, delayRow;
    private boolean ring = true, vibrate = true, voice = true, autoAnswer = false;
    private boolean systemMode = true;
    private boolean logToSystem = true;
    private boolean writeContacts = true;
    private int delay = 0;
    private boolean scheduled = false;
    private long scheduledAt = 0;
    private final List<TextView> delayChips = new ArrayList<TextView>();
    private final List<TextView> presetChips = new ArrayList<TextView>();

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        
        SpringStyle.install(this);
if (LocaleHelper.applyIntent(this, getIntent())) { recreate(); return; }
        p = Palette.of(this);
        night = p.dark;
        getWindow().setStatusBarColor(p.bg);
        getWindow().setNavigationBarColor(p.bg);
        getWindow().getDecorView().setSystemUiVisibility(
                p.dark ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        build();
    }

    @Override protected void onResume() {
        super.onResume();
        refreshLog();
    }

    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        if ("auto".equals(Palette.mode(this)
        ) && ((c.uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES) != night) {
            recreate();
        }
    }

    private void build() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(p.bg);
        setContentView(root);
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.setVerticalScrollBarEnabled(false);
        root.addView(sv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        LinearLayout page = Ui.col(this);
        page.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 28));
        sv.addView(page, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // 顶部
        LinearLayout head = Ui.row(this);
        TextView icon = Ui.tv(this, "☎", 24, p.primary, true);
        icon.setGravity(Gravity.CENTER);
        icon.setBackground(Ui.circle(this, p.surfaceAlt));
        head.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 50), Ui.dp(this, 50)));
        head.addView(Ui.hspacer(this, 12));
        LinearLayout titles = Ui.col(this);
        titles.addView(Ui.tv(this, "假来电", 23, p.text, true));
        titles.addView(Ui.tv(this, "本机模拟 · 不拨真电话 · 可留通讯录记录", 11.5f, p.textSub, false));
        head.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView theme = Ui.tv(this, "外观 · " + Palette.label(Palette.mode(this)), 11.5f, p.primary, true);
        theme.setPadding(Ui.dp(this, 10), Ui.dp(this, 7), Ui.dp(this, 10), Ui.dp(this, 7));
        theme.setBackground(Ui.strokeBg(this, p.surface, 12, p.divider, 1));
        theme.setClickable(true);
        theme.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showTheme(); }
        });
        head.addView(theme);
        page.addView(head);

        // 预览
        page.addView(Ui.spacer(this, 14));
        LinearLayout preview = Ui.col(this);
        preview.setBackground(Ui.strokeBg(this, p.surface, 20, p.divider, 1));
        preview.setPadding(Ui.dp(this, 18), Ui.dp(this, 22), Ui.dp(this, 18), Ui.dp(this, 22));
        preview.setGravity(Gravity.CENTER_HORIZONTAL);
        avatar = Ui.tv(this, "未", 26, p.onPrimary, true);
        avatar.setGravity(Gravity.CENTER);
        avatar.setBackground(Ui.circle(this, p.primary));
        preview.addView(avatar, new LinearLayout.LayoutParams(Ui.dp(this, 74), Ui.dp(this, 74)));
        previewName = Ui.tv(this, "系统识别（留空）", 20, p.text, true);
        previewName.setPadding(0, Ui.dp(this, 10), 0, 0);
        preview.addView(previewName);
        previewNumber = Ui.tv(this, "输入号码后预览", 13, p.textSub, false);
        previewNumber.setPadding(0, Ui.dp(this, 4), 0, 0);
        preview.addView(previewNumber);
        page.addView(preview);

        // 号码与名称
        page.addView(section("来电信息"));
        LinearLayout form = card();
        form.addView(label("来电号码"));
        numberInput = input("例如 13800000000 或 95555", InputType.TYPE_CLASS_PHONE, false);
        numberInput.setText("13800000000");
        form.addView(numberInput, lp());
        form.addView(label("来电名称"));
        nameInput = input("留空：官方号码自动用机构表名称，普通号码只显示号码；填写则覆盖", InputType.TYPE_CLASS_TEXT, false);
        form.addView(nameInput, lp());
        page.addView(form);

        // 常用号码
        page.addView(Ui.spacer(this, 10));
        presetRow = Ui.row(this);
        presetRow.setPadding(0, 0, 0, 0);
        addPreset("10086");
        addPreset("95555");
        addPreset("400-100-0000");
        addPreset("110");
        page.addView(presetRow);

        // 开关
        page.addView(section("模拟选项"));
        LinearLayout opts = card();
        ringChip = toggle("铃声", ring);
        vibrateChip = toggle("震动", vibrate);
        voiceChip = toggle("模拟语音", voice);
        autoChip = toggle("5 秒自动接听", autoAnswer);
        opts.addView(ringChip, lp());
        opts.addView(vibrateChip, lp());
        opts.addView(voiceChip, lp());
        opts.addView(autoChip, lp());
        ringChip.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { ring = !ring; paintToggle(ringChip, "铃声", ring); }
        });
        vibrateChip.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { vibrate = !vibrate; paintToggle(vibrateChip, "震动", vibrate); }
        });
        voiceChip.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { voice = !voice; paintToggle(voiceChip, "模拟语音", voice); }
        });
        autoChip.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { autoAnswer = !autoAnswer; paintToggle(autoChip, "5 秒自动接听", autoAnswer); }
        });
        page.addView(opts);
        LinearLayout logRow = Ui.row(this);
        logChip = toggle("写入系统通话记录", logToSystem);
        logChip.setLayoutParams(new LinearLayout.LayoutParams(0, Ui.dp(this, 36), 1f));
        logChip.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                logToSystem = !logToSystem;
                getSharedPreferences("fakecall", MODE_PRIVATE).edit()
                        .putBoolean("log_system", logToSystem).apply();
                paintToggle(logChip, "写入系统通话记录", logToSystem);
            }
        });
        logRow.addView(logChip);
        page.addView(logRow);
        LinearLayout contactRow = Ui.row(this);
        contactChip = toggle("写入系统通讯录（留记录）", writeContacts);
        contactChip.setLayoutParams(new LinearLayout.LayoutParams(0, Ui.dp(this, 36), 1f));
        contactChip.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                writeContacts = !writeContacts;
                getSharedPreferences("fakecall", MODE_PRIVATE).edit()
                        .putBoolean("write_contacts", writeContacts).apply();
                paintToggle(contactChip, "写入系统通讯录（留记录）", writeContacts);
            }
        });
        contactRow.addView(contactChip);
        page.addView(contactRow);
        TextView logNote = Ui.tv(this, "开启通话记录会把这次模拟写进系统电话记录；开启通讯录会把名称和号码写成一条联系人，系统电话按联系人显示。官方图标仍由系统号码识别库决定，插件不存也不伪造图标。", 11.5f, p.textSub, false);
        logNote.setLineSpacing(Ui.dp(this, 3), 1f);
        logNote.setPadding(0, Ui.dp(this, 6), 0, 0);
        page.addView(logNote);

        // 来电方式
        page.addView(section("来电方式"));
        LinearLayout modeRow = Ui.row(this);
        systemChip = Ui.chip(this, p, "Telecom 自管来电", true);
        pluginChip = Ui.chip(this, p, "插件界面（备用）", false);
        systemChip.setLayoutParams(new LinearLayout.LayoutParams(0, Ui.dp(this, 40), 1f));
        pluginChip.setLayoutParams(new LinearLayout.LayoutParams(0, Ui.dp(this, 40), 1f));
        systemChip.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { setSystemMode(true); }
        });
        pluginChip.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { setSystemMode(false); }
        });
        modeRow.addView(systemChip);
        modeRow.addView(Ui.hspacer(this, 8));
        modeRow.addView(pluginChip);
        page.addView(modeRow);
        TextView modeNote = Ui.tv(this, "官方号码名称来自你提供的《全国机构电话号码总表》，普通手机号不在表内、名称留空只显示号码。插件不存放也不伪造官方图标，图标是否出现由系统电话的号码识别库决定；填写名称会覆盖官方名称。", 11.5f, p.textSub, false);
        modeNote.setLineSpacing(Ui.dp(this, 3), 1f);
        modeNote.setPadding(0, Ui.dp(this, 7), 0, 0);
        page.addView(modeNote);
        systemMode = getSharedPreferences("fakecall", MODE_PRIVATE).getBoolean("system_mode", true);
        logToSystem = getSharedPreferences("fakecall", MODE_PRIVATE).getBoolean("log_system", true);
        writeContacts = getSharedPreferences("fakecall", MODE_PRIVATE).getBoolean("write_contacts", true);
        paintToggle(logChip, "写入系统通话记录", logToSystem);
        paintToggle(contactChip, "写入系统通讯录（留记录）", writeContacts);
        refreshMode();

        // 台词
        page.addView(section("模拟语音台词"));
        LinearLayout scriptCard = card();
        scriptCard.addView(Ui.tv(this, "接听后由系统 TTS 朗读，一行一句；没有中文语音包时会用系统默认音色。", 12, p.textSub, false));
        scriptInput = input("喂，你好，我这边信号不太好。\n你现在方便说话吗？\n好，那就这样，我先挂了。", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE, true);
        scriptInput.setMinLines(4);
        scriptInput.setGravity(Gravity.TOP);
        scriptCard.addView(scriptInput, lp());
        page.addView(scriptCard);

        // 延迟
        page.addView(section("来电时间"));
        delayRow = Ui.row(this);
        addDelay("立即", 0);
        addDelay("10 秒", 10);
        addDelay("30 秒", 30);
        addDelay("1 分钟", 60);
        page.addView(delayRow);
        delayLabel = Ui.tv(this, "预约期间请保持本页面在前台，避免系统拦截后台启动。", 11.5f, p.textSub, false);
        delayLabel.setPadding(0, Ui.dp(this, 7), 0, 0);
        page.addView(delayLabel);

        // 主按钮
        page.addView(Ui.spacer(this, 14));
        action = Ui.tv(this, "开始模拟来电", 16, p.onPrimary, true);
        action.setGravity(Gravity.CENTER);
        action.setMinHeight(Ui.dp(this, 56));
        action.setBackground(Ui.bg(this, p.primary, 16));
        action.setClickable(true);
        action.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { startOrCancel(); }
        });
        page.addView(action, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 56)));

        // 记录
        page.addView(section("最近记录"));
        LinearLayout logs = card();
        logView = Ui.tv(this, "", 12.5f, p.textSub, false);
        logView.setLineSpacing(Ui.dp(this, 3), 1f);
        logs.addView(logView);
        LinearLayout logActions = Ui.row(this);
        TextView clear = Ui.tv(this, "清空记录", 12.5f, p.primary, true);
        clear.setPadding(0, Ui.dp(this, 12), 0, 0);
        clear.setClickable(true);
        clear.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { CallLog.clear(MainActivity.this); refreshLog(); }
        });
        logActions.addView(clear);
        logs.addView(logActions);
        page.addView(logs);

        // 说明
        page.addView(Ui.spacer(this, 12));
        TextView note = Ui.tv(this, "说明：本插件只做“来电界面 + 声音”的模拟，不会建立真实通话、不会产生话费，也不会写入系统通话记录。所有记录只在本机，卸载即删除。", 11.5f, p.textSub, false);
        note.setLineSpacing(Ui.dp(this, 3), 1f);
        page.addView(note);

        numberInput.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { preview(); }
            @Override public void afterTextChanged(android.text.Editable s) {}
        });
        nameInput.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { preview(); }
            @Override public void afterTextChanged(android.text.Editable s) {}
        });
        preview();
        refreshDelay();
        refreshLog();
    }

    private LinearLayout card() {
        LinearLayout l = Ui.col(this);
        l.setBackground(Ui.strokeBg(this, p.surface, 18, p.divider, 1));
        l.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 8);
        l.setLayoutParams(lp);
        return l;
    }

    private LinearLayout.LayoutParams lp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 8);
        return lp;
    }

    private TextView section(String s) {
        TextView t = Ui.tv(this, s, 13, p.textSub, true);
        t.setPadding(0, Ui.dp(this, 16), 0, Ui.dp(this, 2));
        return t;
    }

    private TextView label(String s) {
        TextView t = Ui.tv(this, s, 12, p.textSub, false);
        t.setPadding(0, Ui.dp(this, 4), 0, 0);
        return t;
    }

    private EditText input(String hint, int type, boolean multi) {
        EditText e = new TrEditText(this);
        e.setHint(hint);
        e.setTextSize(14);
        e.setTextColor(p.text);
        e.setHintTextColor(p.textSub);
        e.setInputType(type);
        e.setBackground(Ui.strokeBg(this, p.surfaceAlt, 12, p.divider, 1));
        e.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        if (multi) e.setMinLines(3);
        return e;
    }

    private TextView toggle(String name, boolean on) {
        TextView t = Ui.tv(this, "", 13.5f, p.text, false);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12));
        t.setBackground(Ui.bg(this, p.surfaceAlt, 12));
        t.setClickable(true);
        paintToggle(t, name, on);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 6);
        t.setLayoutParams(lp);
        return t;
    }

    private void paintToggle(TextView t, String name, boolean on) {
        t.setText(name + "    " + (on ? "已开启" : "已关闭"));
        t.setTextColor(on ? p.primary : p.textSub);
    }

    private void addPreset(String s) {
        TextView t = Ui.chip(this, p, s, false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, 38), 1f);
        lp.rightMargin = Ui.dp(this, 6);
        t.setLayoutParams(lp);
        t.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { numberInput.setText(s.replace("-", "")); }
        });
        presetRow.addView(t);
        presetChips.add(t);
    }

    private void addDelay(String s, int sec) {
        TextView t = Ui.chip(this, p, s, sec == delay);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, 38), 1f);
        lp.rightMargin = Ui.dp(this, 6);
        t.setLayoutParams(lp);
        final int v = sec;
        t.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v2) { delay = v; refreshDelay(); }
        });
        delayRow.addView(t);
        delayChips.add(t);
    }

    private void refreshDelay() {
        for (int i = 0; i < delayChips.size(); i++) {
            int sec = i == 0 ? 0 : i == 1 ? 10 : i == 2 ? 30 : 60;
            delayChips.get(i).setTextColor(sec == delay ? p.onPrimary : p.text);
            delayChips.get(i).setBackground(Ui.bg(this, sec == delay ? p.primary : p.surfaceAlt, 12));
        }
        if (!scheduled) action.setText(delay == 0 ? "开始模拟来电" : "预约 " + delay + " 秒后打进来");
    }

    private void preview() {
        String n = numberInput.getText().toString().trim();
        String entered = nameInput.getText().toString().trim();
        String official = entered.length() == 0 ? OfficialCaller.name(this, n) : "";
        String shown = entered.length() > 0 ? entered : (official.length() > 0 ? official : "系统识别（留空）");
        previewName.setText(shown);
        previewNumber.setText(n.length() == 0 ? "输入号码后预览" : n);
        String av = shown.length() > 0 ? shown.substring(0, 1) : "系";
        avatar.setText(av);
    }

    private void refreshLog() {
        if (logView == null) return;
        String[] rows = CallLog.recent(this, 6);
        if (rows.length == 0) {
            logView.setText("还没有记录。模拟一次来电后会显示在这里。");
            return;
        }
        StringBuilder b = new StringBuilder();
        for (String row : rows) {
            String[] f = row.split("\\|");
            if (f.length >= 5) {
                b.append(f[0]).append("  ").append(f[2]).append("  ").append(f[1])
                        .append("  ").append(f[4]);
                if (!"未接".equals(f[4])) b.append("  ").append(f[3]).append(" 秒");
                b.append('\n');
            }
        }
        logView.setText(b.toString().trim());
    }

    private void startOrCancel() {
        if (scheduled) {
            scheduled = false;
            ui.removeCallbacksAndMessages(null);
            action.setText(delay == 0 ? "开始模拟来电" : "预约 " + delay + " 秒后打进来");
            delayLabel.setText("预约期间请保持本页面在前台，避免系统拦截后台启动。");
            return;
        }
        String number = numberInput.getText().toString().trim();
        if (number.length() == 0) {
            Tr.toast(this, "先输入一个来电号码", Toast.LENGTH_SHORT).show();
            return;
        }
        if (isEmergency(number)) {
            Tr.toast(this, "紧急号码不能被模拟，避免误把假来电当成真报警", Toast.LENGTH_LONG).show();
            return;
        }
        ((InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE))
                .hideSoftInputFromWindow(numberInput.getWindowToken(), 0);
        String name = nameInput.getText().toString().trim();
        String script = scriptInput.getText().toString().trim();
        final String fNumber = number, fName = name, fScript = script;
        if (delay <= 0) {
            launch(fNumber, fName, fScript);
            return;
        }
        scheduled = true;
        scheduledAt = System.currentTimeMillis() + delay * 1000L;
        tick();
    }

    private void tick() {
        long left = scheduledAt - System.currentTimeMillis();
        if (left <= 0) {
            scheduled = false;
            String number = numberInput.getText().toString().trim();
            String name = nameInput.getText().toString().trim();
            launch(number, name, scriptInput.getText().toString().trim());
            return;
        }
        action.setText("取消预约（" + (left / 1000 + 1) + " 秒）");
        delayLabel.setText("来电将在 " + (left / 1000 + 1) + " 秒后出现；请保持本页面在前台。");
        ui.postDelayed(new Runnable() {
            @Override public void run() { tick(); }
        }, 500);
    }

    /** 110/119/120 这类号码永远不模拟，避免在真正需要时混淆。 */
    private boolean isEmergency(String raw) {
        String digits = raw == null ? "" : raw.replaceAll("[^0-9]", "");
        if (digits.startsWith("0086")) digits = digits.substring(4);
        if (digits.startsWith("86") && digits.length() > 11) digits = digits.substring(2);
        String[] blocked = {"110", "119", "120", "122", "999", "112"};
        for (String b : blocked) if (digits.equals(b)) return true;
        return false;
    }

    private void launch(String number, String name, String script) {
        if (isEmergency(number)) {
            Tr.toast(this, "紧急号码不能被模拟", Toast.LENGTH_LONG).show();
            return;
        }
        if (systemMode) {
            if (!SystemCall.start(this, number, name, script, ring, vibrate, voice,
                    logToSystem, writeContacts)) {
                action.setText(delay == 0 ? "开始模拟来电" : "预约 " + delay + " 秒后打进来");
                delayLabel.setText("系统来电没有起来；检查电话状态权限和系统电话账号后再试。");
                return;
            }
        } else {
            String shown = name.length() > 0 ? name : OfficialCaller.name(this, number);
            if (shown.length() == 0) shown = "未知来电";
            if (writeContacts && shown.length() > 0) {
                if (!ContactWriter.canWrite(this)) {
                    requestPermissions(new String[]{android.Manifest.permission.READ_CONTACTS,
                            android.Manifest.permission.WRITE_CONTACTS}, 9102);
                    Tr.toast(this, "允许通讯录权限后，再点一次开始模拟", Toast.LENGTH_LONG).show();
                    return;
                }
                ContactWriter.ensure(this, number, shown);
            }
            FakeCallActivity.start(this, number, shown, ring, vibrate, voice, autoAnswer, script);
        }
        action.setText(delay == 0 ? "开始模拟来电" : "预约 " + delay + " 秒后打进来");
        delayLabel.setText("预约期间请保持本页面在前台，避免系统拦截后台启动。");
    }

    private void setSystemMode(boolean on) {
        systemMode = on;
        getSharedPreferences("fakecall", MODE_PRIVATE).edit().putBoolean("system_mode", on).apply();
        refreshMode();
    }

    private void refreshMode() {
        if (systemChip == null || pluginChip == null) return;
        systemChip.setTextColor(systemMode ? p.onPrimary : p.text);
        pluginChip.setTextColor(!systemMode ? p.onPrimary : p.text);
        systemChip.setBackground(Ui.bg(this, systemMode ? p.primary : p.surfaceAlt, 12));
        pluginChip.setBackground(Ui.bg(this, !systemMode ? p.primary : p.surfaceAlt, 12));
    }

    private void showTheme() {
        final Dialog[] hold = new Dialog[1];
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, "外观"));
        body.addView(Sheet.note(this, p, "选择浅色、深色，或跟随系统。改完立即生效。"));
        String[] modes = {"auto", "light", "dark"};
        String[] labels = {"跟随系统", "浅色", "深色"};
        for (int i = 0; i < 3; i++) {
            final String mode = modes[i];
            LinearLayout row = Sheet.choice(this, p, labels[i], mode.equals(Palette.mode(this)));
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Palette.setMode(MainActivity.this, mode);
                    if (hold[0] != null) hold[0].dismiss();
                    recreate();
                }
            });
            body.addView(row, lp());
        }
        LinearLayout close = Sheet.action(this, p, "关闭", p.textSub, false);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (hold[0] != null) hold[0].dismiss(); }
        });
        body.addView(close, lp());
        hold[0] = Sheet.show(this, p, body);
    }

    private void showGuide() { /* 预留：本插件说明已写在页面底部 */ }
}
