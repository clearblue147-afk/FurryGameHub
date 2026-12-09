package com.clearblue.homedeck;

import android.app.Activity;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * 独立的“桌面功能”小窗：不是系统设置，也不是对话框。
 * 从左侧全部应用打开时贴左边，从右侧栏打开时贴右边；点选项后执行对应桌面动作。
 */
public class DeskToolsActivity extends Activity {

    static final String EXTRA_SIDE = "side";
    private static final String ACTION = "com.clearblue.homedeck.TOOL_ACTION";
    private DeskConfig cfg;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        cfg = DeskConfig.load(this);
        String side = getIntent().getStringExtra(EXTRA_SIDE);
        boolean left = "left".equals(side);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0x66000000);
        root.setOnClickListener(v -> finish());
        setContentView(root);

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(16), dp(14), dp(16), dp(14));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xF21A2029);
        bg.setStroke(dp(1), 0x55FFFFFF);
        bg.setCornerRadius(dp(22));
        panel.setBackground(bg);

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dp(300), ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = (left ? Gravity.LEFT : Gravity.RIGHT) | Gravity.CENTER_VERTICAL;
        lp.leftMargin = dp(12);
        lp.rightMargin = dp(12);
        root.addView(panel, lp);
        panel.setAlpha(0f);
        panel.setScaleX(0.92f);
        panel.setScaleY(0.92f);
        panel.post(new Runnable() {
            @Override public void run() {
                panel.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(220).start();
            }
        });

        TextView title = new TextView(this);
        title.setText("桌面功能");
        title.setTextSize(16);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(0xFFF2F6FA);
        panel.addView(title, new LinearLayout.LayoutParams(-1, -2));
        TextView sub = new TextView(this);
        sub.setText("独立小窗 · 只在这个入口里操作桌面");
        sub.setTextSize(10);
        sub.setTextColor(0x99FFFFFF);
        sub.setPadding(0, dp(3), 0, dp(10));
        panel.addView(sub, new LinearLayout.LayoutParams(-1, -2));

        addRow(panel, "桌面设置", "版式、配色、图标与壁纸", "panel");
        addRow(panel, "全部应用", "按名称分组查看所有应用", "drawer");
        addRow(panel, "选择显示应用", "正常应用默认；系统应用需手动切换，只能二选一", "scope");
        addRow(panel, "搜索", "按名称快速找应用", "search");
        addRow(panel, "壁纸", "导入图片、暗化、模糊或恢复系统壁纸", "wallpaper");
        addRow(panel, "回到原桌面", "退出独立桌面，返回系统桌面", "back");
    }

    private void addRow(LinearLayout panel, String title, String desc, final String action) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(dp(10), dp(8), dp(10), dp(8));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0x3310161D);
        bg.setCornerRadius(dp(14));
        row.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(7);
        panel.addView(row, lp);

        TextView t = new TextView(this);
        t.setText(title);
        t.setTextSize(13);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(0xFFEAF0F6);
        row.addView(t);
        TextView d = new TextView(this);
        d.setText(desc);
        d.setTextSize(10);
        d.setTextColor(0x88FFFFFF);
        d.setPadding(0, dp(2), 0, 0);
        row.addView(d);

        row.setOnClickListener(v -> {
            if ("drawer".equals(action)) {
                startActivity(new Intent(DeskToolsActivity.this, DrawerActivity.class));
                finish();
                return;
            }
            if ("scope".equals(action)) {
                new HdDialog.Builder(DeskToolsActivity.this)
                        .setTitle("选择显示应用")
                        .setItems(new String[]{"正常应用（默认）", "系统应用"},
                                new DialogInterface.OnClickListener() {
                                    @Override public void onClick(DialogInterface d, int which) {
                                        cfg.appScope = which;
                                        cfg.save(DeskToolsActivity.this);
                                        HdToast.show(DeskToolsActivity.this,
                                                which == 1 ? "已切换为系统应用" : "已切换为正常应用");
                                        finish();
                                    }
                                })
                        .setNegativeButton(android.R.string.cancel, null)
                        .show();
                return;
            }
            if ("wallpaper".equals(action)) {
                Intent w = new Intent(DeskToolsActivity.this, DesktopActivity.class);
                w.putExtra("com.clearblue.homedeck.TOOL_ACTION", "wallpaper");
                w.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(w);
                finish();
                return;
            }
            Intent i = new Intent(DeskToolsActivity.this, DesktopActivity.class);
            i.putExtra(ACTION, action);
            i.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
            finish();
        });
    }

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }
}
