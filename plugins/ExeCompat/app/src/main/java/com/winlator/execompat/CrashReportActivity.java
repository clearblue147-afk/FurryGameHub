package com.winlator.execompat;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Process;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** 独立 :crash 进程中的崩溃页，主进程崩溃后仍能显示完整堆栈。 */
public class CrashReportActivity extends Activity {
    private String crashText = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        
CrashStore.clearPending(this);
        String kind = getIntent().getStringExtra(CrashStore.EXTRA_KIND);
        boolean anr = CrashStore.KIND_ANR.equals(kind);
        long silentMs = getIntent().getLongExtra(CrashStore.EXTRA_SILENT_MS, 0);
        crashText = CrashStore.readCrash(this);
        if (TextUtils.isEmpty(crashText)) {
            String trace = CrashStore.readTrace(this);
            crashText = trace.isEmpty() ? "没有读取到崩溃日志。"
                    : "没有崩溃记录，但有最近一次初始化阶段记录：\n\n" + trace;
        }

        int bg = Color.rgb(10, 14, 20);
        int card = Color.rgb(20, 26, 35);
        int text = Color.rgb(233, 239, 247);
        int dim = Color.rgb(148, 163, 184);
        int red = Color.rgb(255, 92, 92);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(bg);
        int p = dp(18);
        root.setPadding(p, dp(22), p, dp(16));

        TextView title = new TextView(this);
        title.setText(anr ? "界面无响应（ANR）" : "程序已崩溃");
        title.setTextSize(anr ? 24 : 26);
        title.setTextColor(red);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        TextView sub = new TextView(this);
        sub.setText(anr
                ? "主线程已超过 " + Math.max(1, silentMs / 1000) + " 秒无响应，所有操作已被强制停止。下面是主线程被卡住时的真实堆栈和安装阶段记录。"
                : "所有操作已停止：安装、下载、导入、定时任务和游戏进程均已终止。下面是本次崩溃日志。");
        sub.setTextSize(12);
        sub.setTextColor(dim);
        sub.setPadding(0, dp(6), 0, dp(12));
        root.addView(sub);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(card);
        TextView log = new TextView(this);
        log.setText(crashText);
        log.setTextSize(11);
        log.setTextColor(text);
        log.setTypeface(Typeface.MONOSPACE);
        log.setTextIsSelectable(true);
        int lp = dp(12);
        log.setPadding(lp, lp, lp, lp);
        scroll.addView(log, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setPadding(0, dp(12), 0, 0);

        Button copy = button("复制日志");
        copy.setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("EXE兼容崩溃日志", crashText));
            Toast.makeText(this, "已复制，可直接粘贴反馈", Toast.LENGTH_SHORT).show();
        });
        buttons.addView(copy, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button restart = button("重新打开");
        restart.setOnClickListener(v -> {
            try {
                Intent i = getPackageManager().getLaunchIntentForPackage(getPackageName());
                if (i == null || i.getComponent() == null) {
                    // ColorOS 等机型可能不返回 launch intent，直接指定入口组件
                    i = new Intent(Intent.ACTION_MAIN)
                            .addCategory(Intent.CATEGORY_LAUNCHER)
                            .setClassName(getPackageName(), "com.winlator.execompat.ExeCompatActivity");
                }
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(i);
            }
            catch (Throwable ignored) {}
            finish();
        });
        buttons.addView(restart, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button close = button("关闭");
        close.setOnClickListener(v -> {
            finishAndRemoveTask();
            Process.killProcess(Process.myPid());
        });
        buttons.addView(close, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(buttons);

        setContentView(root);
    }

    private Button button(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(13);
        b.setTextColor(Color.WHITE);
        b.setBackgroundColor(Color.rgb(38, 46, 60));
        b.setPadding(dp(8), dp(10), dp(8), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(3), 0, dp(3), 0);
        b.setLayoutParams(lp);
        return b;
    }

    private int dp(int v) { return (int)(v * getResources().getDisplayMetrics().density + 0.5f); }

    @Override
    public void onBackPressed() {
        // 崩溃页不允许返回半死状态，只能重新打开或关闭。
    }
}
