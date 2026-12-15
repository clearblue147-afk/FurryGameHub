package com.clearblue.loudalarm;

import android.app.Activity;
import android.app.AlarmManager;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Calendar;
import java.util.List;

public class MainActivity extends Activity {
    private Palette p;
    private LinearLayout listBox;
    private TextView status;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        
        SpringStyle.install(this);
if (LocaleHelper.applyIntent(this, getIntent())) { recreate(); return; }
        p = Palette.of(this);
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
        col.setPadding(Ui.dp(this, 18), Ui.dp(this, 18), Ui.dp(this, 18), Ui.dp(this, 28));
        sv.addView(col, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        col.addView(Ui.tv(this, "真“闹”钟", 27, p.text, true));
        TextView sub = Ui.tv(this, "不是普通闹钟：到点全屏、闹钟音量拉满、脉冲响铃、强震，长按 3 秒才停。", 12.5f, p.textSub, false);
        sub.setPadding(0, Ui.dp(this, 5), 0, Ui.dp(this, 12));
        col.addView(sub);

        LinearLayout quick = card();
        quick.addView(Ui.tv(this, "一键响", 16, p.text, true));
        LinearLayout row1 = Ui.row(this);
        row1.setPadding(0, Ui.dp(this, 8), 0, 0);
        row1.addView(quickButton("1 分钟后", 1), weight());
        row1.addView(Ui.hspacer(this, 8));
        row1.addView(quickButton("5 分钟后", 5), weight());
        row1.addView(Ui.hspacer(this, 8));
        row1.addView(quickButton("10 分钟后", 10), weight());
        quick.addView(row1);
        quick.addView(Ui.spacer(this, 8));
        TextView test = Ui.button(this, p, "试响 10 秒（先听够不够吵）", p.surfaceAlt, p.primary, 14);
        test.setOnClickListener(v -> {
            Intent i = new Intent(this, AlarmService.class);
            i.setAction(AlarmService.ACTION_START);
            i.putExtra("id", -1);
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(i); else startService(i);
        });
        quick.addView(test, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 46)));
        col.addView(quick);
        col.addView(Ui.spacer(this, 10));

        LinearLayout perm = card();
        perm.addView(Ui.tv(this, "响铃权限检查", 16, p.text, true));
        status = Ui.tv(this, "", 12.5f, p.textSub, false);
        status.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 8));
        perm.addView(status);
        LinearLayout pr = Ui.row(this);
        pr.addView(small("精确闹钟", () -> exactSettings()), weight());
        pr.addView(Ui.hspacer(this, 6));
        pr.addView(small("全屏通知", () -> fullScreenSettings()), weight());
        pr.addView(Ui.hspacer(this, 6));
        pr.addView(small("电池优化", () -> batterySettings()), weight());
        perm.addView(pr);
        perm.addView(Ui.spacer(this, 6));
        LinearLayout pr2 = Ui.row(this);
        pr2.addView(small("通知权限", () -> notifyPermission()), weight());
        pr2.addView(Ui.hspacer(this, 6));
        pr2.addView(small("系统闹钟设置", () -> startActivity(new Intent(Settings.ACTION_SETTINGS))), weight());
        perm.addView(pr2);
        col.addView(perm);
        col.addView(Ui.spacer(this, 10));

        LinearLayout box = card();
        LinearLayout head = Ui.row(this);
        head.addView(Ui.tv(this, "我的闹钟", 16, p.text, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView add = Ui.tv(this, "＋ 新建", 13, p.primary, true);
        add.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 6));
        add.setOnClickListener(v -> startActivityForResult(new Intent(this, AlarmEditActivity.class), 10));
        head.addView(add);
        box.addView(head);
        listBox = Ui.col(this);
        listBox.setPadding(0, Ui.dp(this, 8), 0, 0);
        box.addView(listBox);
        col.addView(box);

        LinearLayout backup = card();
        backup.addView(Ui.tv(this, "备份与恢复", 16, p.text, true));
        backup.addView(Ui.tv(this, "备份写到本插件外部目录，卸载前先复制出去；恢复会用备份内容替换当前全部闹钟。",
                11.5f, p.textSub, false));
        LinearLayout br = Ui.row(this);
        br.setPadding(0, Ui.dp(this, 8), 0, 0);
        TextView exp = small("导出闹钟", () -> {
            try {
                java.io.File dir = getExternalFilesDir(null);
                if (dir == null) dir = getFilesDir();
                java.io.File f = new java.io.File(dir, "loudalarm-backup.json");
                java.io.FileOutputStream os = new java.io.FileOutputStream(f);
                os.write(AlarmStore.dump(this).getBytes("UTF-8"));
                os.close();
                toast("已导出到 " + f.getAbsolutePath());
            } catch (Throwable t) {
                toast("导出失败：" + t.getClass().getSimpleName());
            }
        });
        TextView imp = small("从备份恢复", () -> {
            try {
                java.io.File dir = getExternalFilesDir(null);
                if (dir == null) dir = getFilesDir();
                java.io.File f = new java.io.File(dir, "loudalarm-backup.json");
                if (!f.isFile()) { toast("还没有备份文件，先点导出"); return; }
                java.io.FileInputStream in = new java.io.FileInputStream(f);
                byte[] buf = new byte[(int) f.length()];
                int n = in.read(buf);
                in.close();
                int count = AlarmStore.restore(this, new String(buf, 0, Math.max(0, n), "UTF-8"));
                if (count < 0) { toast("备份文件不是有效的闹钟 JSON"); return; }
                AlarmScheduler.rescheduleAll(this);
                refresh();
                toast("已恢复 " + count + " 个闹钟");
            } catch (Throwable t) {
                toast("恢复失败：" + t.getClass().getSimpleName());
            }
        });
        br.addView(exp, weight());
        br.addView(Ui.hspacer(this, 8));
        br.addView(imp, weight());
        backup.addView(br);
        col.addView(backup);
        col.addView(Ui.spacer(this, 10));

        TextView note = Ui.tv(this, "提示：国产系统还需要在“自启动/后台运行”里允许本插件；手机没电或被强制停止时，任何闹钟都无法保证响。", 11, p.textSub, false);
        note.setPadding(0, Ui.dp(this, 14), 0, 0);
        col.addView(note);
        return sv;
    }

    private LinearLayout.LayoutParams weight() {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    }

    private TextView quickButton(String text, int minutes) {
        TextView t = Ui.button(this, p, text, p.surfaceAlt, p.text, 12);
        t.setOnClickListener(v -> quickAdd(minutes));
        return t;
    }

    private TextView small(String text, Runnable r) {
        TextView t = Ui.tv(this, text, 11.5f, p.primary, true);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(Ui.dp(this, 38));
        t.setBackground(Ui.bg(this, p.surfaceAlt, 10));
        t.setClickable(true);
        t.setOnClickListener(v -> r.run());
        return t;
    }

    private LinearLayout card() {
        LinearLayout c = Ui.col(this);
        c.setBackground(Ui.bg(this, p.surface, 18));
        c.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        return c;
    }

    private void refresh() {
        if (status != null) status.setText(permissionText());
        if (listBox == null) return;
        listBox.removeAllViews();
        List<Alarm> alarms = AlarmStore.all(this);
        if (alarms.isEmpty()) {
            listBox.addView(Ui.tv(this, "还没有闹钟。点右上角“新建”，或先用上面的“一键响”。", 12.5f, p.textSub, false));
            return;
        }
        for (Alarm a : alarms) {
            LinearLayout row = Ui.row(this);
            row.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
            LinearLayout info = Ui.col(this);
            info.addView(Ui.tv(this, a.timeText(), 25, p.text, true));
            info.addView(Ui.tv(this, a.label + " · " + a.repeatText() + " · " + AlarmSounds.label(a.sound),
                    11.5f, p.textSub, false));
            row.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            Switch sw = new TrSwitch(this);
            sw.setChecked(a.enabled);
            sw.setOnCheckedChangeListener((btn, checked) -> {
                a.enabled = checked;
                AlarmStore.put(this, a);
                if (checked) AlarmScheduler.schedule(this, a);
                else AlarmScheduler.cancel(this, a.id);
                refresh();
            });
            row.addView(sw);
            row.setOnClickListener(v -> {
                Intent i = new Intent(this, AlarmEditActivity.class);
                i.putExtra("id", a.id);
                startActivityForResult(i, 11);
            });
            listBox.addView(row);
            View line = new View(this);
            line.setBackgroundColor(p.divider);
            listBox.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(this, 1))));
        }
    }

    private String permissionText() {
        StringBuilder sb = new StringBuilder();
        sb.append(exactOk() ? "精确闹钟：已允许" : "精确闹钟：未允许（到点可能延迟）").append("\n");
        sb.append(notifyOk() ? "通知：已允许" : "通知：未允许（全屏提醒可能不弹）").append("\n");
        sb.append(batteryOk() ? "电池优化：已忽略" : "电池优化：仍受限（后台可能被杀）");
        if (Build.VERSION.SDK_INT >= 34) {
            sb.append("\n").append(fullScreenOk() ? "全屏通知：已允许" : "全屏通知：未允许（锁屏可能只显示通知）");
        }
        return sb.toString();
    }

    private boolean exactOk() {
        if (Build.VERSION.SDK_INT < 31) return true;
        AlarmManager am = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
        return am != null && am.canScheduleExactAlarms();
    }

    private boolean notifyOk() {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        return nm != null && nm.areNotificationsEnabled();
    }

    private boolean batteryOk() {
        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        return pm != null && pm.isIgnoringBatteryOptimizations(getPackageName());
    }

    private boolean fullScreenOk() {
        if (Build.VERSION.SDK_INT < 34) return true;
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        return nm != null && nm.canUseFullScreenIntent();
    }

    private void exactSettings() {
        if (Build.VERSION.SDK_INT >= 31) {
            try {
                startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                        Uri.parse("package:" + getPackageName())));
                return;
            } catch (Throwable ignored) {
            }
        }
        toast("当前系统不需要单独授权精确闹钟");
    }

    private void fullScreenSettings() {
        if (Build.VERSION.SDK_INT >= 34) {
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                        Uri.parse("package:" + getPackageName())));
                return;
            } catch (Throwable ignored) {
            }
        }
        toast("当前系统不需要单独授权全屏通知");
    }

    private void batterySettings() {
        try {
            startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:" + getPackageName())));
        } catch (Throwable t) {
            try {
                startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
            } catch (Throwable ignored) {
            }
        }
    }

    private void notifyPermission() {
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 12);
        } else {
            toast("当前系统不需要单独授权通知");
        }
    }

    private void quickAdd(int minutes) {
        Calendar c = Calendar.getInstance();
        c.add(Calendar.MINUTE, minutes);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        if (c.before(Calendar.getInstance())) c.add(Calendar.MINUTE, 1);
        Alarm a = new Alarm(AlarmStore.nextId(this));
        a.hour = c.get(Calendar.HOUR_OF_DAY);
        a.minute = c.get(Calendar.MINUTE);
        a.repeatMask = 0;
        a.label = minutes + " 分钟快速闹钟";
        a.durationSec = 600;
        a.enabled = true;
        AlarmStore.put(this, a);
        AlarmScheduler.schedule(this, a);
        toast("已设置：" + a.timeText() + " 响");
        refresh();
    }

    private void toast(String s) {
        Tr.toast(this, s, Toast.LENGTH_SHORT).show();
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        refresh();
    }
}
