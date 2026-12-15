package com.clearblue.closeapp;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import rikka.shizuku.Shizuku;

/** 单个应用页：暂停全部行为 / 恢复运行。系统应用关闭前必须再点一次确认。 */
public class AppDetailActivity extends Activity {
    private static final int REQ_SHIZUKU = 5002;
    private Palette p;
    private String pkg;
    private ApplicationInfo info;
    private TextView badge, note, action, restoreLink;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private boolean confirmingSystem;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        
        SpringStyle.install(this);
p = Palette.of(this);
        pkg = getIntent().getStringExtra("pkg");
        getWindow().setStatusBarColor(p.bg);
        getWindow().setNavigationBarColor(p.bg);
        getWindow().getDecorView().setSystemUiVisibility(p.dark ? 0
                : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        try {
            info = getPackageManager().getApplicationInfo(pkg,
                    android.os.Build.VERSION.SDK_INT >= 24
                            ? PackageManager.MATCH_DISABLED_COMPONENTS : 0);
        }
        catch (Throwable t) { finish(); return; }
        setContentView(build());
        refresh();
    }

    private View build() {
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(p.bg);
        LinearLayout root = Ui.col(this);
        Ui.pad(root, this, 22, 16, 22, 28);

        LinearLayout bar = Ui.row(this);
        TextView back = Ui.tv(this, "‹ 返回", 14, p.primary, true);
        Ui.pad(back, this, 0, 8, 12, 8);
        back.setOnClickListener(v -> finish());
        bar.addView(back, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView link = Ui.tv(this, "全部应用", 12, p.textSub);
        bar.addView(link);
        root.addView(bar);

        LinearLayout hero = Ui.col(this);
        hero.setBackground(Ui.bg(this, p.surface, 22));
        Ui.pad(hero, this, 20, 22, 20, 20);
        ImageView icon = new ImageView(this);
        Drawable d = null;
        try { d = info.loadIcon(getPackageManager()); } catch (Throwable ignored) {}
        if (d != null) icon.setImageDrawable(d);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(Ui.dp(this, 72), Ui.dp(this, 72));
        ilp.gravity = Gravity.CENTER_HORIZONTAL;
        hero.addView(icon, ilp);
        TextView name = Ui.tv(this, String.valueOf(info.loadLabel(getPackageManager())), 22, p.text, true);
        name.setGravity(Gravity.CENTER);
        name.setPadding(0, Ui.dp(this, 12), 0, 0);
        hero.addView(name);
        TextView id = Ui.tv(this, pkg, 11.5f, p.textSub);
        id.setGravity(Gravity.CENTER);
        id.setPadding(0, Ui.dp(this, 4), 0, 0);
        hero.addView(id);
        badge = Ui.tv(this, "", 13, p.primary, true);
        badge.setGravity(Gravity.CENTER);
        badge.setPadding(0, Ui.dp(this, 14), 0, 0);
        hero.addView(badge);
        root.addView(hero, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView label = Ui.tv(this, "行为控制", 13, p.textSub, true);
        label.setPadding(Ui.dp(this, 4), Ui.dp(this, 22), 0, Ui.dp(this, 8));
        root.addView(label);

        LinearLayout card = Ui.col(this);
        card.setBackground(Ui.bgStroke(this, p.surface, 18, p.divider, 1));
        Ui.pad(card, this, 18, 16, 18, 16);
        TextView title = Ui.tv(this, "暂停这个应用的全部行为", 17, p.text, true);
        card.addView(title);
        note = Ui.tv(this, "", 13, p.textSub);
        note.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 16));
        card.addView(note);
        action = Ui.tv(this, "", 15, p.onPrimary, true);
        action.setGravity(Gravity.CENTER);
        action.setBackground(Ui.bg(this, p.primary, 14));
        action.setPadding(0, Ui.dp(this, 14), 0, Ui.dp(this, 14));
        action.setOnClickListener(v -> tapAction());
        card.addView(action, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        restoreLink = Ui.tv(this, "恢复这个应用（当前只是挂起）", 13, p.primary, true);
        restoreLink.setGravity(Gravity.CENTER);
        restoreLink.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 4));
        restoreLink.setOnClickListener(v -> execute(false));
        card.addView(restoreLink, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(card, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView hint = Ui.tv(this, "暂停后：桌面图标、启动入口、后台服务、依赖这个应用的权限行为都会停下。\n"
                + "在这个插件里点恢复，应用会回到正常运行。\n"
                + "如果系统拒绝真正停用，会自动进入保护模式：挂起、拒绝后台行为，并在它启动时强制停止；有 Root 时冻结进程。\n"
                + "系统应用关闭前会再提醒一次；桌面启动器、系统设置等核心组件请不要关闭。", 12.5f, p.textSub);
        hint.setPadding(Ui.dp(this, 4), Ui.dp(this, 18), Ui.dp(this, 4), 0);
        root.addView(hint);

        sv.addView(root, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return sv;
    }

    private void refresh() {
        boolean protect = Protect.has(this, pkg);
        boolean disabled = disabled();
        boolean suspended = suspended();
        boolean hidden = hidden();
        boolean halted = disabled || suspended || hidden;
        if (protect) {
            badge.setText("保护模式 · 行为拦截中");
            badge.setTextColor(p.danger);
            note.setText("系统没有接受真正停用；已自动挂起、拒绝后台/唤醒/前台服务/通知，"
                    + "并由看门狗在它启动时强制停止。有 Root 时会冻结全部进程。");
        } else if (disabled) {
            badge.setText("已真正停用");
            badge.setTextColor(p.danger);
            note.setText("系统状态：" + stateName() + "。这个应用不能再被打开，也不能在后台运行。");
        } else if (suspended || hidden) {
            badge.setText("已挂起 · 未彻底停用");
            badge.setTextColor(0xFFE09A3A);
            note.setText("系统状态：" + stateName() + "；只接受了 suspend/hide，不是 disabled。"
                    + "应用进程仍可能被系统或快应用服务拉起。");
        } else {
            badge.setText("运行中");
            badge.setTextColor(p.primary);
            note.setText("系统状态：" + stateName() + "。" + (quick()
                    ? "这是快应用 / 受保护组件：普通停用可能被 ROM 拦截，会依次尝试 disable-user、disable、hide 和 suspend。"
                    : system() ? "这是系统应用；关闭后桌面入口、后台服务和依赖它的权限行为都会停下。"
                    : "关闭后，这个应用不能再被打开，也不能在后台运行。"));
        }
        action.setText(protect ? "解除保护模式并恢复"
                : disabled ? "恢复这个应用"
                : halted ? "尝试彻底停用"
                : (system() || quick() ? "强制关闭（含受保护应用）" : "关闭这个应用的全部行为"));
        action.setBackground(Ui.bg(this, (disabled || protect) ? p.chipBg : p.primary, 14));
        action.setTextColor((disabled || protect) ? p.chipText : p.onPrimary);
        restoreLink.setVisibility((suspended || hidden || protect) ? View.VISIBLE : View.GONE);
    }

    private boolean enabled() {
        try {
            int state = getPackageManager().getApplicationEnabledSetting(pkg);
            return state != PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                    && state != PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER;
        } catch (Throwable t) { return true; }
    }

    private String stateName() {
        try {
            int state = getPackageManager().getApplicationEnabledSetting(pkg);
            switch (state) {
                case PackageManager.COMPONENT_ENABLED_STATE_DEFAULT: return "DEFAULT";
                case PackageManager.COMPONENT_ENABLED_STATE_ENABLED: return "ENABLED";
                case PackageManager.COMPONENT_ENABLED_STATE_DISABLED: return "DISABLED";
                case PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER: return "DISABLED_USER";
                case PackageManager.COMPONENT_ENABLED_STATE_DISABLED_UNTIL_USED: return "DISABLED_UNTIL_USED";
                default: return "UNKNOWN(" + state + ")";
            }
        } catch (Throwable t) { return "读取失败"; }
    }

    private boolean system() {
        return (info.flags & ApplicationInfo.FLAG_SYSTEM) != 0
                || (info.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0;
    }

    private boolean quick() {
        try { return Rules.isQuick(pkg, String.valueOf(info.loadLabel(getPackageManager()))); }
        catch (Throwable t) { return Rules.isQuick(pkg, null); }
    }

    /** 停用、挂起、隐藏都算“已经不在运行”。 */
    private boolean disabled() {
        if (!enabled()) return true;
        if (!shizukuReady()) return false;
        String disabled = sh("pm list packages -d");
        return disabled != null && disabled.contains("package:" + pkg);
    }

    private String dump() {
        return shizukuReady() ? sh("dumpsys package " + q(pkg)) : "";
    }

    /** 自己与当前桌面启动器永远不能暂停，避免把操作入口关掉。 */
    private boolean isProtectedTarget() {
        if (pkg == null) return true;
        if (pkg.equals(getPackageName())) return true;
        try {
            Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
            android.content.pm.ResolveInfo ri = getPackageManager().resolveActivity(home, 0);
            if (ri != null && ri.activityInfo != null && pkg.equals(ri.activityInfo.packageName)) return true;
        } catch (Throwable ignored) {}
        return false;
    }

    private boolean suspended() {
        String d = dump();
        return d != null && d.contains("suspended=true");
    }

    private boolean hidden() {
        String d = dump();
        return d != null && d.contains("hidden=true");
    }

    private boolean halted() {
        return disabled() || suspended() || hidden();
    }

    private void tapAction() {
        if (isProtectedTarget()) {
            toast("这个应用不能被本插件暂停：关闭自己或桌面启动器会让手机无法操作");
            return;
        }
        if (!ready()) {
            toast("先连接并授权 Shizuku");
            return;
        }
        boolean protect = Protect.has(this, pkg);
        boolean disable = !protect && !disabled();
        if (disable && (system() || quick()) && !confirmingSystem) {
            confirmingSystem = true;
            confirmSystem();
            return;
        }
        confirmingSystem = false;
        execute(disable);
    }

    private void confirmSystem() {
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, "这是系统应用"));
        body.addView(Sheet.note(this, p,
                (quick() ? "这是快应用 / 受保护组件，ROM 可能拦截普通停用；插件会先执行完整停用链，再直接调用系统设置同权限的停用接口，不打开系统页面。\n"
                        : "关闭系统应用会同时停掉它的桌面入口、后台服务和依赖它的权限行为。\n")
                        + "桌面、系统设置、电话、短信等核心组件关闭后可能影响手机正常使用。\n"
                        + "确认要继续关闭「" + info.loadLabel(getPackageManager()) + "」吗？"));
        LinearLayout buttons = Ui.row(this);
        TextView cancel = Ui.tv(this, "取消", 14, p.textSub, true);
        cancel.setGravity(Gravity.CENTER);
        Ui.pad(cancel, this, 10, 12, 10, 12);
        cancel.setOnClickListener(v -> { confirmingSystem = false; dismissSheet(); });
        buttons.addView(cancel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView ok = Ui.tv(this, "继续关闭", 14, p.onPrimary, true);
        ok.setGravity(Gravity.CENTER);
        Ui.pad(ok, this, 10, 12, 10, 12);
        ok.setBackground(Ui.bg(this, p.danger, 12));
        ok.setOnClickListener(v -> { confirmingSystem = false; dismissSheet(); execute(true); });
        buttons.addView(ok, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        body.addView(buttons);
        Sheet.show(this, p, body);
    }

    private void dismissSheet() {
        try { Sheet.dismissTop(this); } catch (Throwable ignored) {}
    }

    private String protectPackage() {
        StringBuilder out = new StringBuilder();
        out.append(run("pm suspend --user 0 " + q(pkg))).append('\n');
        String[] ops = {
                "RUN_IN_BACKGROUND", "RUN_ANY_IN_BACKGROUND", "WAKE_LOCK",
                "START_FOREGROUND", "POST_NOTIFICATION", "CAMERA", "RECORD_AUDIO",
                "FINE_LOCATION", "COARSE_LOCATION", "READ_CONTACTS", "READ_SMS",
                "READ_CALL_LOG", "READ_CALENDAR", "BODY_SENSORS",
                "READ_EXTERNAL_STORAGE", "WRITE_EXTERNAL_STORAGE", "READ_PHONE_STATE", "CALL_PHONE"
        };
        for (String op : ops) {
            out.append(run("appops set " + q(pkg) + " " + op + " ignore")).append('\n');
        }
        out.append(run("am force-stop " + q(pkg) + "; am kill " + q(pkg))).append('\n');
        if (rootReady()) out.append(freezeNow()).append('\n');
        Protect.add(this, pkg);
        Protect.start(this);
        return out.toString();
    }

    private String unprotectPackage() {
        StringBuilder out = new StringBuilder();
        if (rootReady()) out.append(unfreezeNow()).append('\n');
        Protect.remove(this, pkg);
        out.append(run("pm unsuspend --user 0 " + q(pkg) + "; pm enable --user 0 " + q(pkg)
                + "; pm enable " + q(pkg))).append('\n');
        String[] ops = {
                "RUN_IN_BACKGROUND", "RUN_ANY_IN_BACKGROUND", "WAKE_LOCK",
                "START_FOREGROUND", "POST_NOTIFICATION", "CAMERA", "RECORD_AUDIO",
                "FINE_LOCATION", "COARSE_LOCATION", "READ_CONTACTS", "READ_SMS",
                "READ_CALL_LOG", "READ_CALENDAR", "BODY_SENSORS",
                "READ_EXTERNAL_STORAGE", "WRITE_EXTERNAL_STORAGE", "READ_PHONE_STATE", "CALL_PHONE"
        };
        for (String op : ops) {
            out.append(run("appops set " + q(pkg) + " " + op + " default")).append('\n');
        }
        Protect.stopIfEmpty(this);
        return out.toString();
    }

    private String freezeNow() {
        String ps = rootSh("ps -A -o PID,NAME");
        StringBuilder out = new StringBuilder();
        if (ps == null) return out.toString();
        for (String line : ps.split("\n")) {
            line = line.trim();
            if (line.length() == 0 || !line.contains(pkg)) continue;
            String[] cols = line.split("\\s+");
            if (cols.length < 2) continue;
            try {
                Integer.parseInt(cols[0]);
                out.append(rootSh("kill -STOP " + cols[0])).append('\n');
            } catch (Throwable ignored) {}
        }
        return out.toString();
    }

    private String unfreezeNow() {
        String ps = rootSh("ps -A -o PID,NAME");
        StringBuilder out = new StringBuilder();
        if (ps == null) return out.toString();
        for (String line : ps.split("\n")) {
            line = line.trim();
            if (line.length() == 0 || !line.contains(pkg)) continue;
            String[] cols = line.split("\\s+");
            if (cols.length < 2) continue;
            try {
                Integer.parseInt(cols[0]);
                out.append(rootSh("kill -CONT " + cols[0])).append('\n');
            } catch (Throwable ignored) {}
        }
        return out.toString();
    }

    private void showProtectionSheet() {
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, "系统停用被拒绝，已进入保护模式"));
        body.addView(Sheet.note(this, p,
                "已尝试进入保护模式：\n"
                        + "· 如果当前没有 Shizuku / Root，后台看门狗无法执行，请开启下面的前台拦截\n"
                        + "· 挂起应用，拒绝后台、唤醒、前台服务和通知\n"
                        + "· 拒绝相机、麦克风、定位、通讯录、短信等敏感操作\n"
                        + "· 检测到启动就强制停止并退回桌面\n"
                        + "· 有 Root 时冻结它的全部进程\n\n"
                        + "这不等同于 disabled；系统级组件仍可能在后台被重新拉起，但每次启动都会被拦截。"));
        LinearLayout buttons = Ui.row(this);
        TextView later = Ui.tv(this, "知道了", 14, p.textSub, true);
        later.setGravity(Gravity.CENTER);
        Ui.pad(later, this, 10, 12, 10, 12);
        later.setOnClickListener(v -> dismissSheet());
        buttons.addView(later, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (!Protect.accessibilityEnabled(this)) {
            TextView acc = Ui.tv(this, "开启前台拦截", 14, p.onPrimary, true);
            acc.setGravity(Gravity.CENTER);
            Ui.pad(acc, this, 10, 12, 10, 12);
            acc.setBackground(Ui.bg(this, p.primary, 12));
            acc.setOnClickListener(v -> { dismissSheet(); openAccessibility(); });
            buttons.addView(acc, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        body.addView(buttons);
        Sheet.show(this, p, body);
    }

    private void openAccessibility() {
        try {
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        } catch (Throwable t) {
            toast("打不开系统无障碍设置，请手动进入设置开启「关闭应用 · 前台拦截」");
        }
    }

    private void execute(boolean disable) {
        toast(disable ? "正在强制暂停…" : "正在恢复…");
        action.setEnabled(false);
        new Thread(() -> {
            String out;
            if (disable) {
                out = disablePackage();
                run("am force-stop " + q(pkg) + "; am kill " + q(pkg));
                out += "\n[系统级停用]\n" + systemLevelDisable();
                if (!disabled() && rootReady()) {
                    out += "\n" + rootPackage(false);
                }
                if (!disabled()) {
                    out += "\n[保护模式]\n" + protectPackage();
                }
            } else if (Protect.has(this, pkg)) {
                out = unprotectPackage();
            } else {
                out = "pm enable --user 0 " + q(pkg) + "; pm enable " + q(pkg)
                        + "; pm unsuspend --user 0 " + q(pkg) + "; pm unhide --user 0 " + q(pkg)
                        + "; appops set " + q(pkg) + " RUN_IN_BACKGROUND default"
                        + "; appops set " + q(pkg) + " RUN_ANY_IN_BACKGROUND default"
                        + "; appops set " + q(pkg) + " WAKE_LOCK default"
                        + "; appops set " + q(pkg) + " START_FOREGROUND default";
                run(out);
                sleep(500);
                if (halted() && rootReady()) {
                    out += "\n" + rootPackage(true);
                    sleep(500);
                }
            }
            boolean nowDisabled = disabled();
            boolean nowHalted = halted();
            final String log = out == null ? "" : out;
            ui.post(() -> {
                action.setEnabled(true);
                refresh();
                if (disable && !nowDisabled) {
                    toast("系统停用被拒绝，已进入保护模式");
                    android.util.Log.i("CLOSEAPP", pkg + " 保护模式\n" + log);
                    showProtectionSheet();
                } else if (!disable && nowHalted) {
                    toast("恢复没有生效：系统拒绝了恢复命令");
                    android.util.Log.i("CLOSEAPP", pkg + " 恢复失败\n" + log);
                } else if (!disable) {
                    toast("已解除保护模式并恢复运行");
                } else {
                    toast("已强制暂停，全部活动已停止");
                }
            });
        }, "closeapp-exec").start();
    }

    /** 依次尝试 disable-user → disable → hide → suspend；只有真正 disabled/hide 才提前结束。 */
    private String disablePackage() {
        String[] cmds = {
                "pm disable-user --user 0 " + q(pkg),
                "pm disable --user 0 " + q(pkg),
                "pm hide --user 0 " + q(pkg),
                "pm suspend --user 0 " + q(pkg)
        };
        StringBuilder out = new StringBuilder();
        if (quick()) {
            out.append(run("appops set " + q(pkg) + " RUN_IN_BACKGROUND ignore"
                    + "; appops set " + q(pkg) + " RUN_ANY_IN_BACKGROUND ignore"
                    + "; appops set " + q(pkg) + " WAKE_LOCK ignore"
                    + "; appops set " + q(pkg) + " START_FOREGROUND ignore")).append('\n');
        }
        for (String cmd : cmds) {
            out.append(run(cmd)).append('\n');
            sleep(250);
            if (disabled() || hidden()) break;
        }
        return out.toString();
    }

    /** Root 兜底：只在 Shizuku 的普通命令全部失败且设备确实有 su 时执行。 */
    private String rootPackage(boolean restore) {
        String[] cmds = restore
                ? new String[]{
                "pm enable --user 0 " + q(pkg),
                "pm enable " + q(pkg),
                "pm unsuspend --user 0 " + q(pkg),
                "pm unhide --user 0 " + q(pkg)
        }
                : new String[]{
                "pm disable-user --user 0 " + q(pkg),
                "pm disable --user 0 " + q(pkg),
                "pm hide --user 0 " + q(pkg),
                "pm suspend --user 0 " + q(pkg)
        };
        StringBuilder out = new StringBuilder();
        if (quick()) {
            out.append(run("appops set " + q(pkg) + " RUN_IN_BACKGROUND ignore"
                    + "; appops set " + q(pkg) + " RUN_ANY_IN_BACKGROUND ignore"
                    + "; appops set " + q(pkg) + " WAKE_LOCK ignore"
                    + "; appops set " + q(pkg) + " START_FOREGROUND ignore")).append('\n');
        }
        for (String cmd : cmds) {
            out.append(rootSh(cmd)).append('\n');
            sleep(250);
            if (disabled() || hidden()) break;
        }
        return out.toString();
    }

    private void sleep(long ms) {
        try { Thread.sleep(ms); } catch (Throwable ignored) {}
    }

    private boolean shizukuReady() {
        try {
            return Shizuku.pingBinder()
                    && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) { return false; }
    }

    private boolean rootReady() {
        return rootSh("id").contains("uid=0");
    }

    /**
     * 系统级停用：不打开系统详情页，直接调用系统设置“停用”按钮背后的同一个
     * PackageManager 状态变更接口。若设备有 Root，再切到 system UID（1000）
     * 复刻系统设置进程的权限；普通 Shizuku 只有 shell UID，权限不足时会失败。
     */
    private String systemLevelDisable() {
        if (disabled()) return "系统级停用：已经是 disabled";
        StringBuilder log = new StringBuilder();
        if (rootReady()) {
            log.append(rootSh("su 1000 -c " + q("pm disable-user --user 0 " + pkg))).append('\n');
            if (!disabled()) {
                log.append(rootSh("pm disable-user --user 0 " + q(pkg))).append('\n');
            }
        }
        if (!disabled() && shizukuReady()) {
            log.append(sh("pm disable-user --user 0 " + q(pkg))).append('\n');
        }
        log.append(disabled() ? "系统级停用：已 disabled" : "系统级停用：系统仍拒绝");
        return log.toString();
    }

    /** 有 Shizuku 就按 Shizuku 执行；没有时交给 Root。 */
    private String run(String cmd) {
        return shizukuReady() ? sh(cmd) : rootSh(cmd);
    }

    private String rootSh(String cmd) {
        Process proc = null;
        try {
            proc = new ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start();
            InputStream in = proc.getInputStream();
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            proc.waitFor(20, TimeUnit.SECONDS);
            return bos.toString("UTF-8");
        } catch (Throwable t) {
            return "Root 不可用：" + t.getClass().getSimpleName();
        } finally {
            if (proc != null) try { proc.destroy(); } catch (Throwable ignored) {}
        }
    }


    private boolean ready() {
        /* 主流程先要求 Shizuku；Root 只在普通命令失败后由后台兜底，避免一进页面就弹 su。 */
        return shizukuReady();
    }

    private String sh(String cmd) {
        try {
            java.lang.reflect.Method m = Shizuku.class.getDeclaredMethod(
                    "newProcess", String[].class, String[].class, String.class);
            m.setAccessible(true);
            Object proc = m.invoke(null, new String[]{"sh", "-c", cmd}, null, null);
            if (proc == null) return null;
            InputStream in = (InputStream) proc.getClass().getMethod("getInputStream").invoke(proc);
            InputStream err = (InputStream) proc.getClass().getMethod("getErrorStream").invoke(proc);
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            while ((n = err.read(buf)) > 0) bos.write(buf, 0, n);
            proc.getClass().getMethod("waitFor").invoke(proc);
            return bos.toString("UTF-8");
        } catch (Throwable t) {
            return "执行失败：" + t.getClass().getSimpleName();
        }
    }

    private String q(String s) { return "'" + s.replace("'", "'\\''") + "'"; }

    private void toast(String s) {
        runOnUiThread(() -> Tr.toast(this, s, android.widget.Toast.LENGTH_SHORT).show());
    }
}
