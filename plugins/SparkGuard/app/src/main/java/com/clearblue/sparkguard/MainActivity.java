package com.clearblue.sparkguard;

import android.app.Activity;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {
    private Palette p;
    private TextView status, stats, targetLabel, taskEmpty;
    private EditText message, contact, times, autoName;
    private TextView time;
    private Switch auto, onlySpark, master;
    private boolean syncingMaster;
    private LinearLayout taskList;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        
        SpringStyle.install(this);
if (LocaleHelper.applyIntent(this, getIntent())) { recreate(); return; }
        p = Palette.of(this);
        if (!Prefs.sp(this).contains("speed")) Prefs.setSpeed(this, DeviceProfile.current().suggestedSpeed);
        setContentView(build());
    }

    @Override protected void onResume() {
                super.onResume();
        if (((android.view.ViewGroup) findViewById(android.R.id.content)).getChildCount() == 0) return;
        refresh();
    }

    private View build() {
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(p.bg);
        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 18), Ui.dp(this, 20), Ui.dp(this, 18), Ui.dp(this, 28));
        sv.addView(col, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        col.addView(Ui.tv(this, "火花续期", 26, p.text, true));
        TextView sub = Ui.tv(this, "按账号名字搜索联系人 → 进聊天 → 发续火花；支持定时、多个联系人、多 App。", 13, p.textSub, false);
        sub.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 12));
        col.addView(sub);

        LinearLayout guard = card();
        LinearLayout guardTop = Ui.row(this);
        LinearLayout guardLeft = Ui.col(this);
        guardLeft.addView(Ui.tv(this, "0. 总开关", 17, p.text, true));
        TextView guardHint = Ui.tv(this, "关闭后不识别、不发送、不拉起任何 App；定时任务与自动发送一起暂停。", 11.5f, p.textSub, false);
        guardHint.setPadding(0, Ui.dp(this, 4), 0, 0);
        guardLeft.addView(guardHint);
        guardTop.addView(guardLeft, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        master = new TrSwitch(this);
        master.setChecked(Prefs.enabled(this));
        guardTop.addView(master);
        guard.addView(guardTop);
        master.setOnCheckedChangeListener((btn, on) -> {
            if (syncingMaster) return;
            Prefs.setEnabled(this, on);
            if (!on) {
                SparkRunnerService.stopAll(this);
            } else {
                SparkScheduler.scheduleAll(this);
                Prefs.setStatus(this, "总开关已开启；已有定时任务已重新排期，只有你点火的任务或自动模式才会运行。");
            }
            refresh();
        });
        guard.addView(Ui.spacer(this, 8));
        guard.addView(button("立即停止当前任务", p.surfaceAlt, p.text, v -> {
            SparkRunnerService.stopCurrent();
            toast("已停止当前任务，不会再有后台重试或自动拉起");
            refresh();
        }));
        guard.addView(Ui.spacer(this, 8));
        guard.addView(button("彻底关闭：停任务 + 关自动发送", p.surfaceAlt, p.textSub, v -> {
            SparkRunnerService.stopAll(this);
            toast("已彻底停止，所有识别和自动发送已关闭");
            refresh();
        }));
        col.addView(guard);
        col.addView(Ui.spacer(this, 12));

        LinearLayout themeRow = Ui.row(this);
        themeRow.addView(themeChip("浅色", "light"));
        主题间距(themeRow);
        themeRow.addView(themeChip("深色", "dark"));
        主题间距(themeRow);
        themeRow.addView(themeChip("跟随系统", "auto"));
        col.addView(themeRow);
        col.addView(Ui.spacer(this, 14));

        LinearLayout power = card();
        power.addView(Ui.tv(this, "1. 授权", 17, p.text, true));
        status = Ui.tv(this, "", 13, p.textSub, false);
        status.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 10));
        power.addView(status);
        power.addView(button("打开无障碍设置", p.primary, p.onPrimary, v ->
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))));
        power.addView(Ui.spacer(this, 8));
        power.addView(button(overlayGranted() ? "悬浮窗权限已开启" : "授予悬浮窗/后台弹出权限",
                p.surfaceAlt, p.text, v -> requestOverlay()));
        power.addView(Ui.spacer(this, 8));
        power.addView(button("允许通知（后台任务提示）", p.surfaceAlt, p.text, v -> requestNotify()));
        TextView tip = Ui.tv(this, "只读当前 App 的控件文字和位置，不读聊天正文；所有任务和样本只存本地。", 11.5f, p.textSub, false);
        tip.setPadding(0, Ui.dp(this, 10), 0, 0);
        power.addView(tip);
        col.addView(power);
        col.addView(Ui.spacer(this, 12));

        LinearLayout target = card();
        target.addView(Ui.tv(this, "2. 选择 App", 17, p.text, true));
        targetLabel = Ui.tv(this, "", 12.5f, p.textSub, false);
        targetLabel.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 8));
        target.addView(targetLabel);
        LinearLayout appRows = Ui.col(this);
        for (int i = 0; i < AppProfile.ALL.size(); i += 2) {
            LinearLayout row = Ui.row(this);
            for (int j = i; j < Math.min(i + 2, AppProfile.ALL.size()); j++) {
                AppProfile a = AppProfile.ALL.get(j);
                TextView chip = Ui.chip(this, p, a.name, a.id.equals(Prefs.target(this)));
                chip.setSingleLine(true);
                chip.setGravity(Gravity.CENTER);
                chip.setLayoutParams(new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                chip.setOnClickListener(v -> {
                    Prefs.setTarget(this, a.id);
                    recreate();
                });
                row.addView(chip);
                if (j + 1 < Math.min(i + 2, AppProfile.ALL.size())) row.addView(Ui.hspacer(this, 8));
            }
            appRows.addView(row);
            appRows.addView(Ui.spacer(this, 8));
        }
        target.addView(appRows);
        TextView hint = Ui.tv(this, "抖音、多闪、QQ、微信、小红书、哔哩哔哩、微博、快手；每个 App 只读取自己的聊天页。", 11.5f, p.textSub, false);
        hint.setPadding(0, Ui.dp(this, 8), 0, 0);
        target.addView(hint);
        col.addView(target);
        col.addView(Ui.spacer(this, 12));

        LinearLayout action = card();
        action.addView(Ui.tv(this, "3. 自动续火花", 17, p.text, true));
        auto = new TrSwitch(this);
        auto.setText("当前聊天页自动发送（无需定时任务）");
        auto.setTextColor(p.text);
        auto.setTextSize(13);
        auto.setChecked(Prefs.auto(this));
        auto.setOnCheckedChangeListener((btn, checked) -> {
            Prefs.setAuto(this, checked);
            refresh();
        });
        action.addView(auto);
        onlySpark = new TrSwitch(this);
        onlySpark.setText("只在识别到火花标记时发送");
        onlySpark.setTextColor(p.text);
        onlySpark.setTextSize(13);
        onlySpark.setChecked(Prefs.onlySpark(this));
        onlySpark.setOnCheckedChangeListener((btn, checked) -> Prefs.setOnlySpark(this, checked));
        action.addView(onlySpark);
        autoName = input(Prefs.contact(this), "自动模式必须填：当前聊天对方的名字");
        autoName.setSingleLine(true);
        action.addView(autoName, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 44)));
        action.addView(Ui.spacer(this, 6));
        TextView autoTip = Ui.tv(this, "自动模式只有在聊天标题/无障碍描述里识别到这个名字才会发送，防止误发到别人。", 11.5f, p.textSub, false);
        action.addView(autoTip);
        action.addView(Ui.spacer(this, 6));
        action.addView(button("保存自动模式目标用户名", p.surfaceAlt, p.primary, v -> {
            String n = autoName.getText().toString().trim();
            if (n.length() == 0) { toast("先填对方名字"); return; }
            Prefs.setContact(this, n);
            toast("已保存目标用户名：" + n);
        }));
        action.addView(Ui.spacer(this, 10));
        action.addView(Ui.tv(this, "发送内容", 13, p.textSub, true));
        message = input(Prefs.text(this), "续火花");
        action.addView(message, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 44)));
        action.addView(Ui.spacer(this, 8));
        action.addView(button("保存发送内容", p.surfaceAlt, p.primary, v -> {
            Prefs.setText(this, message.getText().toString().trim());
            toast("已保存");
        }));
        action.addView(Ui.spacer(this, 10));
        action.addView(Ui.tv(this, "操作速度", 13, p.textSub, true));
        LinearLayout speedRow = Ui.row(this);
        String[] speedNames = {"慢", "标准", "快"};
        for (int i = 0; i < 3; i++) {
            final int sp = i;
            TextView chip = Ui.chip(this, p, speedNames[i],
                    Prefs.interval(this) < 0 && Prefs.speed(this) == i);
            chip.setOnClickListener(v -> {
                Prefs.setSpeed(this, sp);
                Prefs.setInterval(this, -1);
                recreate();
            });
            speedRow.addView(chip);
            speedRow.addView(Ui.hspacer(this, 8));
        }
        action.addView(speedRow);
        TextView speedHint = Ui.tv(this, Prefs.interval(this) > 0
                ? "当前使用自定义间隔 " + Prefs.interval(this) + " ms；档位只是快捷预设，可任意填 100–15000。"
                : "低内存设备会自动再放慢；慢速适合旧机/动画慢的 App；也可在下面填任意间隔。", 11.5f, p.textSub, false);
        speedHint.setPadding(0, Ui.dp(this, 6), 0, 0);
        action.addView(speedHint);
        action.addView(Ui.spacer(this, 8));
        EditText customGap = input(Prefs.interval(this) > 0 ? String.valueOf(Prefs.interval(this)) : "850",
                "自定义点击间隔，毫秒（100–15000，任意值）");
        customGap.setInputType(InputType.TYPE_CLASS_NUMBER);
        action.addView(customGap, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 44)));
        action.addView(Ui.spacer(this, 8));
        action.addView(button("保存自定义点击间隔", p.surfaceAlt, p.primary, v -> {
            int ms;
            try { ms = Integer.parseInt(customGap.getText().toString().trim()); }
            catch (Throwable t) { toast("请输入数字，例如 850"); return; }
            if (ms < 100 || ms > 15000) { toast("间隔要在 100–15000 毫秒之间"); return; }
            Prefs.setInterval(this, ms);
            toast("已保存：" + ms + " ms");
            recreate();
        }));
        action.addView(Ui.spacer(this, 4));
        action.addView(button("恢复按档位自动计算", p.surface, p.textSub, v -> {
            Prefs.setInterval(this, -1);
            toast("已恢复档位间隔");
            recreate();
        }));
        DeviceProfile dp = DeviceProfile.current();
        TextView brand = Ui.tv(this, "检测到 " + dp.brand + "（" + dp.family + "）："
                + dp.tip, 11.5f, p.textSub, false);
        brand.setPadding(0, Ui.dp(this, 4), 0, 0);
        action.addView(brand);
        action.addView(Ui.spacer(this, 8));
        action.addView(button("采用 " + dp.brand + " 的建议速度", p.surfaceAlt, p.primary, v -> {
            Prefs.setSpeed(this, dp.suggestedSpeed);
            recreate();
        }));
        action.addView(button("打开当前 App", p.surfaceAlt, p.text, v -> openTarget()));
        col.addView(action);
        col.addView(Ui.spacer(this, 12));

        LinearLayout tasks = card();
        tasks.addView(Ui.tv(this, "4. 多联系人定时任务", 17, p.text, true));
        TextView taskHint = Ui.tv(this, "每个任务：选择 App、填账号显示名、设置每天时间。执行时需要亮屏，插件会申请唤醒锁。", 11.5f, p.textSub, false);
        taskHint.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 10));
        tasks.addView(taskHint);
        contact = input("", "对方的账号名字/昵称");
        tasks.addView(contact, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 44)));
        tasks.addView(Ui.spacer(this, 8));
        time = Ui.tv(this, "09:00", 14, p.text, false);
        time.setGravity(Gravity.CENTER_VERTICAL);
        time.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 12), 0);
        time.setBackground(Ui.bg(this, p.surfaceAlt, 12));
        time.setOnClickListener(v -> pickTime());
        tasks.addView(time, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 44)));
        tasks.addView(Ui.spacer(this, 8));
        times = input("1", "执行次数，例如 1");
        times.setInputType(InputType.TYPE_CLASS_NUMBER);
        tasks.addView(times, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 44)));
        tasks.addView(Ui.spacer(this, 8));
        tasks.addView(button("添加任务", p.primary, p.onPrimary, v -> addTask()));
        tasks.addView(Ui.spacer(this, 8));
        tasks.addView(button("同名批量：所有已安装 App（按 1 分钟错开）",
                p.surfaceAlt, p.primary, v -> addBatchTasks()));
        tasks.addView(Ui.spacer(this, 8));
        tasks.addView(button("重新排期所有任务", p.surfaceAlt, p.text, v -> {
            SparkScheduler.scheduleAll(this);
            toast("已重新排期");
            refresh();
        }));
        tasks.addView(Ui.spacer(this, 10));
        taskList = Ui.col(this);
        tasks.addView(taskList);
        col.addView(tasks);
        col.addView(Ui.spacer(this, 12));

        LinearLayout db = card();
        db.addView(Ui.tv(this, "5. 识别资料库", 17, p.text, true));
        stats = Ui.tv(this, "", 12.5f, p.textSub, false);
        stats.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 8));
        db.addView(stats);
        db.addView(button("采集当前界面样本", p.primary, p.onPrimary, v -> {
            if (!SparkAccessibilityService.capture()) toast("先开启无障碍服务，再打开目标 App 的聊天页");
        }));
        db.addView(Ui.spacer(this, 8));
        db.addView(button("清空已采集样本", p.surfaceAlt, p.textSub, v -> clearSamples()));
        TextView dbHint = Ui.tv(this, "内置规则记录“有火花/将断/普通聊天/表情面板/深色/群聊”；样本只存本地，用于后续模板/OCR 兜底。", 11.5f, p.textSub, false);
        dbHint.setPadding(0, Ui.dp(this, 10), 0, 0);
        db.addView(dbHint);
        col.addView(db);
        col.addView(Ui.spacer(this, 12));

        LinearLayout log = card();
        log.addView(Ui.tv(this, "当前状态", 17, p.text, true));
        TextView note = Ui.tv(this, "定时任务每个 App 每天每个联系人一条；执行失败会写原因。", 11.5f, p.textSub, false);
        note.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 8));
        log.addView(note);
        col.addView(log);
        return sv;
    }

    private void 主题间距(LinearLayout row) { row.addView(Ui.hspacer(this, 8)); }

    private TextView themeChip(String label, String mode) {
        boolean on = mode.equals(Palette.mode(this));
        TextView t = Ui.chip(this, p, label, on);
        t.setOnClickListener(v -> { Palette.setMode(this, mode); recreate(); });
        return t;
    }

    private EditText input(String value, String hint) {
        EditText e = new TrEditText(this);
        e.setText(value);
        e.setHint(hint);
        e.setTextColor(p.text);
        e.setHintTextColor(p.textSub);
        e.setTextSize(14);
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_TEXT);
        e.setBackground(Ui.bg(this, p.surfaceAlt, 12));
        e.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        return e;
    }

    private LinearLayout card() {
        LinearLayout c = Ui.col(this);
        c.setBackground(Ui.bg(this, p.surface, 18));
        c.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
        return c;
    }

    private TextView button(String text, int fill, int color, View.OnClickListener l) {
        TextView t = Ui.tv(this, text, 14, color, true);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(Ui.dp(this, 44));
        t.setBackground(Ui.bg(this, fill, 14));
        t.setClickable(true);
        t.setOnClickListener(l);
        return t;
    }

    private void refresh() {
        if (status == null) return;
        boolean enabled = isAccessibilityEnabled();
        status.setText((enabled ? "无障碍：已开启" : "无障碍：未开启") + "  ·  "
                + (overlayGranted() ? "悬浮窗：已开" : "悬浮窗：未开") + "\n" + Prefs.status(this));
        targetLabel.setText("当前 App：" + AppProfile.byId(Prefs.target(this)).name);
        if (auto != null) auto.setChecked(Prefs.auto(this));
        if (master != null) {
            syncingMaster = true;
            master.setChecked(Prefs.enabled(this));
            syncingMaster = false;
        }
        List<SparkDb.AppRule> apps = SparkDb.apps(this);
        int rules = 0;
        for (SparkDb.AppRule a : apps) rules += a.states.size();
        stats.setText("内置 " + apps.size() + " 个 App / " + rules + " 条状态；已采集 "
                + SparkDb.sampleCount(this) + " 张样本。");
        rebuildTasks();
    }

    private void rebuildTasks() {
        if (taskList == null) return;
        taskList.removeAllViews();
        List<TaskItem> tasks = TaskStore.all(this);
        if (tasks.isEmpty()) {
            taskList.addView(Ui.tv(this, "还没有定时任务。", 12.5f, p.textSub, false));
            return;
        }
        for (final TaskItem t : tasks) {
            LinearLayout row = Ui.col(this);
            row.setBackground(Ui.bg(this, p.surfaceAlt, 12));
            row.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
            row.addView(Ui.tv(this, t.profile().name + " · " + t.contact + " · " + t.time
                            + (t.runTimes > 1 ? " · ×" + t.runTimes : ""),
                    13.5f, p.text, true));
            if (t.lastResult != null && t.lastResult.length() > 0) {
                row.addView(Ui.tv(this, "上次：" + t.lastResult, 11.5f, p.textSub, false));
            }
            LinearLayout ops = Ui.row(this);
            ops.addView(smallButton("测试执行", v -> {
                TaskItem copy = t;
                SparkRunnerService.start(this, copy);
            }));
            ops.addView(Ui.hspacer(this, 8));
            ops.addView(smallButton("删除", v -> {
                TaskStore.delete(this, t.id);
                SparkScheduler.cancel(this, t.id);
                recreate();
            }));
            row.addView(ops);
            taskList.addView(row);
            taskList.addView(Ui.spacer(this, 8));
        }
    }

    private TextView smallButton(String text, View.OnClickListener l) {
        TextView t = Ui.tv(this, text, 12, p.primary, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6));
        t.setBackground(Ui.bg(this, p.surface, 10));
        t.setOnClickListener(l);
        return t;
    }

    private void addBatchTasks() {
        String who = contact.getText().toString().trim();
        String at = time.getText().toString().trim();
        if (who.length() == 0) { toast("先填对方账号名字"); return; }
        if (!at.matches("^\\d{1,2}:\\d{2}$")) { toast("先选时间"); return; }
        String[] hm = at.split(":");
        int h = Integer.parseInt(hm[0]), m = Integer.parseInt(hm[1]);
        int n = 1;
        try { n = Math.max(1, Math.min(20, Integer.parseInt(times.getText().toString().trim()))); }
        catch (Throwable ignored) {}
        int added = 0, offset = 0;
        for (AppProfile a : AppProfile.ALL) {
            if (!installed(a.pkg)) continue;
            Calendar cal = Calendar.getInstance();
            cal.set(Calendar.HOUR_OF_DAY, h);
            cal.set(Calendar.MINUTE, m);
            cal.add(Calendar.MINUTE, offset++);
            String slot = String.format(Locale.CHINA, "%02d:%02d",
                    cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE));
            TaskItem t = new TaskItem(a.id, who, slot);
            t.runTimes = n;
            TaskStore.add(this, t);
            SparkScheduler.schedule(this, t);
            added++;
        }
        if (added == 0) { toast("没有检测到已安装的目标 App"); return; }
        toast("已为 " + added + " 个 App 添加同名任务，时间按 1 分钟错开");
        recreate();
    }

    private boolean installed(String pkg) {
        try { getPackageManager().getPackageInfo(pkg, 0); return true; }
        catch (Throwable t) { return false; }
    }

    private void addTask() {
        String who = contact.getText().toString().trim();
        String at = time.getText().toString().trim();
        if (who.length() == 0) { toast("先填对方账号名字"); return; }
        if (!at.matches("^\\d{1,2}:\\d{2}$")) { toast("时间写成 HH:mm，例如 09:30"); return; }
        String[] hm = at.split(":");
        int h = Integer.parseInt(hm[0]), m = Integer.parseInt(hm[1]);
        if (h < 0 || h > 23 || m < 0 || m > 59) { toast("时间超出范围"); return; }
        int n = 1;
        try { n = Math.max(1, Math.min(20, Integer.parseInt(times.getText().toString().trim()))); }
        catch (Throwable ignored) {}
        TaskItem t = new TaskItem(Prefs.target(this), who, String.format(Locale.CHINA, "%02d:%02d", h, m));
        t.runTimes = n;
        TaskStore.add(this, t);
        SparkScheduler.schedule(this, t);
        toast("已添加并排期");
        recreate();
    }

    private void pickTime() {
        int h = 9, m = 0;
        try {
            String[] p = time.getText().toString().split(":");
            h = Integer.parseInt(p[0]); m = Integer.parseInt(p[1]);
        } catch (Throwable ignored) {}
        new TimePickerDialog(this, (view, hour, minute) -> {
            time.setText(String.format(Locale.CHINA, "%02d:%02d", hour, minute));
        }, h, m, true).show();
    }

    private boolean overlayGranted() {
        return Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(this);
    }

    private void requestOverlay() {
        if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(this)) {
            Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivity(i);
        } else toast("悬浮窗权限已开启");
    }

    private void requestNotify() {
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 21);
        } else toast("当前系统不需要单独申请通知权限");
    }

    private boolean isAccessibilityEnabled() {
        try {
            String s = Settings.Secure.getString(getContentResolver(),
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            return s != null && s.contains(getPackageName() + "/" + getPackageName()
                    + ".SparkAccessibilityService");
        } catch (Throwable t) { return false; }
    }

    private void openTarget() {
        AppProfile a = AppProfile.byId(Prefs.target(this));
        Intent i = getPackageManager().getLaunchIntentForPackage(a.pkg);
        if (i == null) toast("没找到 " + a.name + "，可能没安装");
        else startActivity(i);
    }

    private void clearSamples() {
        try {
            File dir = getExternalFilesDir("samples");
            if (dir != null && dir.isDirectory()) {
                File[] files = dir.listFiles();
                if (files != null) for (File f : files) f.delete();
            }
            toast("已清空本地样本");
            refresh();
        } catch (Throwable ignored) {}
    }

    private void toast(String s) { Tr.toast(this, s, Toast.LENGTH_SHORT).show(); }
}
