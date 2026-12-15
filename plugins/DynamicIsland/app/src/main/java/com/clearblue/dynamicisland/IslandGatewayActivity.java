package com.clearblue.dynamicisland;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 灵动岛的对外授权入口：别的应用带着页面类型来，用户确认后发 token。 */
public class IslandGatewayActivity extends Activity {
    public static final String ACTION = "com.clearblue.dynamicisland.AUTHORIZE";

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        
        SpringStyle.install(this);
String caller = getCallingPackage();
        if (caller == null) caller = getIntent().getStringExtra("pkg");
        final String pkg = caller;
        final String pages = getIntent().getStringExtra("pages");
        if (pkg == null || pkg.length() == 0) { finish(); return; }

        Palette p = Palette.of(this);
        try {
            getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0x66000000));
            getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            android.view.WindowManager.LayoutParams wp = getWindow().getAttributes();
            wp.dimAmount = 0.55f;
            getWindow().setAttributes(wp);
        } catch (Throwable ignored) {}

        android.widget.FrameLayout root = new android.widget.FrameLayout(this);
        root.setPadding(Ui.dp(this, 24), Ui.dp(this, 24), Ui.dp(this, 24), Ui.dp(this, 24));
        LinearLayout col = Ui.col(this);
        col.setBackground(Ui.bg(this, p.surface, 22));
        col.setElevation(Ui.dp(this, 10));
        Ui.pad(col, this, 22, 20, 22, 18);
        root.addView(col, new android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.WRAP_CONTENT,
                android.view.Gravity.CENTER));
        col.addView(Ui.tv(this, "灵动岛授权", 18, p.text, true));
        col.addView(Ui.spacer(this, 12));
        TextView body = Ui.tv(this, "「" + AuthStore.label(this, pkg) + "」请求使用灵动岛的以下页面：\n\n"
                + pageNames(pages) + "\n\n允许后会发一个只属于它的令牌，它只能更新自己的页面，不能改岛的其他设置。", 13, p.textSub);
        body.setLineSpacing(Ui.dp(this, 3), 1f);
        col.addView(body);
        col.addView(Ui.spacer(this, 18));

        LinearLayout row = Ui.row(this);
        TextView deny = Ui.tv(this, "拒绝", 14, p.text, true);
        deny.setGravity(android.view.Gravity.CENTER);
        deny.setBackground(Ui.bg(this, p.surface, 12));
        deny.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 12));
        deny.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { setResult(RESULT_CANCELED); finish(); }
        });
        row.addView(deny, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(Ui.hspacer(this, 8));
        final Activity self = this;
        TextView once = Ui.tv(this, "仅本次", 13, p.text, true);
        once.setGravity(android.view.Gravity.CENTER);
        once.setBackground(Ui.bg(this, p.surface, 12));
        once.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 12));
        once.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { done(self, pkg, pages, 2L * 3600 * 1000); }
        });
        row.addView(once, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(Ui.hspacer(this, 8));
        TextView allow = Ui.tv(this, "长期允许", 13, 0xFFFFFFFF, true);
        allow.setGravity(android.view.Gravity.CENTER);
        allow.setBackground(Ui.bg(this, p.primary, 12));
        allow.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 12));
        allow.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { done(self, pkg, pages, 365L * 24 * 3600 * 1000); }
        });
        row.addView(allow, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(row);
        setContentView(root);

        col.setAlpha(0f);
        col.setScaleX(0.94f);
        col.setScaleY(0.94f);
        col.setTranslationY(Ui.dp(this, 26));
        col.animate().alpha(1f).scaleX(1f).scaleY(1f).translationY(0)
                .setDuration(320).setInterpolator(new android.view.animation.DecelerateInterpolator(1.4f))
                .start();

        press(deny);
        press(once);
        press(allow);

        try {
            android.app.ActionBar ab = getActionBar();
            if (ab != null) ab.hide();
        } catch (Throwable ignored) {}
    }

    private void press(final View v) {
        v.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View view, android.view.MotionEvent e) {
                if (e.getAction() == android.view.MotionEvent.ACTION_DOWN) {
                    view.animate().scaleX(0.96f).scaleY(0.96f).setDuration(90).start();
                } else if (e.getAction() == android.view.MotionEvent.ACTION_UP
                        || e.getAction() == android.view.MotionEvent.ACTION_CANCEL) {
                    view.animate().scaleX(1f).scaleY(1f).setDuration(140).start();
                }
                return false;
            }
        });
    }

    private void done(Activity self, String pkg, String pages, long ttl) {
        String token = AuthStore.grant(self, pkg, pages, ttl);
        Intent r = new Intent();
        r.putExtra("token", token);
        r.putExtra("pkg", pkg);
        r.putExtra("pages", pages);
        setResult(RESULT_OK, r);
        finish();
    }

    private String pageNames(String pages) {
        if (pages == null || pages.length() == 0) return "任务页";
        StringBuilder sb = new StringBuilder();
        for (String s : pages.split(",")) {
            String name;
            if ("task".equals(s)) name = "任务页";
            else if ("progress".equals(s)) name = "进度页";
            else if ("media".equals(s)) name = "媒体页";
            else if ("notice".equals(s)) name = "通知页";
            else name = s;
            if (sb.length() > 0) sb.append("、");
            sb.append(name);
        }
        return sb.toString();
    }
}
