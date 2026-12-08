package com.winlator.execompat;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.winlator.MainActivity;
import com.winlator.XServerDisplayActivity;
import com.winlator.container.Container;
import com.winlator.container.ContainerManager;

import java.io.File;
import java.util.ArrayList;

/**
 * 系统选择页（相当于双系统引导菜单，不是桌面）。
 *
 * 这里不画任何“仿 Windows 桌面”：
 * - Windows 按钮直接把界面交给 Wine 的 explorer 桌面（壁纸、窗口、右键菜单都由 Wine 自己出）；
 * - Linux 按钮进 Ubuntu 终端；
 * - 需要 EXE 兼容的导入/容器管理/文件管理时，才进原来的工具页。
 */
public class SystemChooserActivity extends AppCompatActivity {

    private static final int PAPER = 0xFFF2FBF8;
    private static final int CARD = 0xFFFFFFFF;
    private static final int SOFT = 0xFFE4F6F0;
    private static final int LINE = 0xFFD3EAE3;
    private static final int INK = 0xFF0B1A16;
    private static final int SUB = 0xFF5A6B66;
    private static final int MINT = 0xFF16B98C;
    private static final int MINT_DARK = 0xFF0F5F4A;

    private Container container;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Window w = getWindow();
        w.setStatusBarColor(PAPER);
        w.setNavigationBarColor(PAPER);
        w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);

        container = pickContainer();

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(PAPER);
        setContentView(root);

        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), dp(22), dp(16), dp(20));
        sv.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(sv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        col.addView(text("ExeCompat", 26, INK, true));
        TextView sub = text("手机里的双系统 · Windows（Wine）+ Linux（Ubuntu）", 12, SUB, false);
        sub.setPadding(0, dp(4), 0, dp(14));
        col.addView(sub);

        TextView ver = text(appVersion() + " · 容器 " + (container == null ? "未创建" : container.getName()), 10, SUB, false);
        ver.setPadding(0, 0, 0, dp(16));
        col.addView(ver);

        // Windows 卡
        col.addView(card(
                "Windows",
                "Wine 原生桌面：壁纸、窗口、右键菜单、任务栏由 Wine 自己绘制，本页不再自绘一个假桌面。",
                "进入 Windows 桌面",
                () -> bootWindows(),
                "程序与工具",
                () -> startActivity(new Intent(this, WinDesktopActivity.class)),
                true
        ), lp(dp(10)));

        // Linux 卡
        boolean linuxOk = LinuxSystem.installed(this);
        col.addView(card(
                "Linux",
                linuxOk ? "Ubuntu 22.04（arm64）已就绪，proot 里跑真 bash。/mnt/c 是 C: 盘。"
                        : "Ubuntu 22.04（arm64）未安装，首次进入会解压约 76 MB。",
                "进入 Linux 终端",
                () -> startActivity(new Intent(this, LinuxTerminalActivity.class)),
                "系统信息",
                () -> startActivity(new Intent(this, WinDesktopActivity.class)),
                false
        ), lp(dp(10)));

        // 维护区
        col.addView(section("维护"));
        col.addView(row("🗂", "共享文件夹", "C:\\Share 与 Linux /mnt/share 同一目录", this::openShare), lp(dp(6)));
        col.addView(row("🧹", "清理 Windows 捆绑应用", "扫雷、winefile、IE 空壳与桌面快捷方式", () -> {
            startActivity(new Intent(this, WinDesktopActivity.class).putExtra("open_page", "cleanup"));
        }), lp(dp(6)));
        col.addView(row("🧩", "EXE 兼容（导入 exe / 容器管理）", "导入、兼容报告、容器设置", () ->
                startActivity(new Intent(this, ExeCompatActivity.class))), lp(dp(6)));

        TextView note = text("说明：Windows 侧是 Wine 实现的 Windows 兼容层，界面由 Wine 的 explorer 提供，"
                + "不是微软原版系统；原版 Windows 不能在应用内合法分发。", 10.5f, SUB, false);
        note.setLineSpacing(dp(3), 1f);
        note.setPadding(dp(4), dp(16), dp(4), 0);
        col.addView(note);
    }

    @Override protected void onResume() {
        super.onResume();
        container = pickContainer();
    }

    private Container pickContainer() {
        try {
            ArrayList<Container> list = new ContainerManager(this).getContainers();
            if (list == null || list.isEmpty()) return null;
            int last = getSharedPreferences("win_desktop", Context.MODE_PRIVATE).getInt("last_container", -1);
            for (Container c : list) if (c.id == last) return c;
            return list.get(0);
        } catch (Throwable t) {
            return null;
        }
    }

    /** 交给 Wine 自己的 explorer 桌面：只传容器 id，不传 exec_path。 */
    private void bootWindows() {
        if (container == null) {
            Toast.makeText(this, "还没有容器，先打开「EXE 兼容」创建一个。", Toast.LENGTH_LONG).show();
            startActivity(new Intent(this, ExeCompatActivity.class));
            return;
        }
        try {
            getSharedPreferences("win_desktop", Context.MODE_PRIVATE).edit()
                    .putInt("last_container", container.id).apply();
            Intent i = new Intent(this, XServerDisplayActivity.class);
            i.putExtra("container_id", container.id);
            startActivity(i);
        } catch (Throwable t) {
            Toast.makeText(this, "启动失败：" + t.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void openShare() {
        File share = LinuxSystem.shareDir(this);
        try {
            Intent i = new Intent(this, MainActivity.class);
            if (container != null) i.putExtra("container_id", container.id);
            i.putExtra("start_path", share.getAbsolutePath());
            startActivity(i);
        } catch (Throwable t) {
            Toast.makeText(this, "打不开：" + t.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    // ───────────────────────── 小部件 ─────────────────────────

    private View card(String title, String desc, String mainLabel, Runnable mainAction,
                      String subLabel, Runnable subAction, boolean primary) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(14), dp(13), dp(14), dp(12));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(CARD);
        bg.setCornerRadius(dp(18));
        bg.setStroke(dp(1), LINE);
        box.setBackground(bg);

        TextView t = text(title, 19, INK, true);
        box.addView(t);

        TextView d = text(desc, 11.5f, SUB, false);
        d.setLineSpacing(dp(3), 1f);
        d.setPadding(0, dp(5), 0, dp(11));
        box.addView(d);

        TextView main = text(mainLabel, 13.5f, primary ? Color.WHITE : MINT_DARK, true);
        main.setGravity(Gravity.CENTER);
        main.setBackground(roundBg(primary ? MINT : SOFT, 13, primary ? 0 : LINE));
        main.setPadding(0, dp(11), 0, dp(11));
        main.setOnClickListener(v -> mainAction.run());
        box.addView(main);

        TextView sub = text(subLabel, 11.5f, MINT_DARK, false);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, dp(9), 0, dp(2));
        sub.setOnClickListener(v -> subAction.run());
        box.addView(sub);
        return box;
    }

    private LinearLayout.LayoutParams lp(int bottom) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.bottomMargin = bottom;
        return p;
    }

    private View row(String glyph, String title, String subtitle, Runnable action) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(10), dp(12), dp(10));
        row.setBackground(roundBg(CARD, 13, LINE));
        row.setClickable(true);

        TextView g = text(glyph, 15, MINT_DARK, false);
        g.setGravity(Gravity.CENTER);
        g.setBackground(roundBg(SOFT, 9, 0));
        row.addView(g, new LinearLayout.LayoutParams(dp(32), dp(32)));

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(dp(10), 0, 0, 0);
        texts.addView(text(title, 13, INK, false));
        texts.addView(text(subtitle, 10, SUB, false));
        row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView arrow = text("›", 16, 0xFF98A2B3, false);
        row.addView(arrow);
        row.setOnClickListener(v -> action.run());
        return row;
    }

    private TextView section(String s) {
        TextView t = text(s, 10.5f, SUB, true);
        t.setLetterSpacing(0.12f);
        t.setPadding(dp(4), dp(6), dp(4), dp(8));
        return t;
    }

    private TextView text(String s, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s == null ? "" : s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
        t.setTextColor(color);
        if (bold) t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        return t;
    }

    private GradientDrawable roundBg(int color, int radiusDp, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radiusDp));
        if (stroke != 0) d.setStroke(dp(1), stroke);
        return d;
    }

    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                getResources().getDisplayMetrics()));
    }

    private String appVersion() {
        try {
            return "v" + getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Throwable t) {
            return "";
        }
    }
}
