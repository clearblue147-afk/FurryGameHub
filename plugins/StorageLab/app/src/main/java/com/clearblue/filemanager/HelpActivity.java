package com.clearblue.storagelab;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 完整说明书：按功能逐条写用途、步骤、限制和风险。 */
public class HelpActivity extends Activity {
    private Palette p;

    @Override protected void attachBaseContext(Context base) {
        super.attachBaseContext(LocaleHelper.wrap(base));
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        SpringStyle.install(this);
        String t = LocaleHelper.theme(this);
        boolean dark = "dark".equals(t) || (!"light".equals(t) && Palette.systemDark(this));
        setTheme(dark ? R.style.Theme_FM_Dark : R.style.Theme_FM_Light);
        p = Palette.of(this);
        getWindow().setStatusBarColor(p.bg);
        getWindow().setNavigationBarColor(p.bg);
        setContentView(build());
    }

    private View build() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(p.bg);
        root.setFitsSystemWindows(true);
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(12), dp(10), dp(12), dp(8));
        TextView back = Ui.tv(this, "返回", 11.5f, p.textSub, false);
        back.setPadding(dp(6), dp(6), dp(10), dp(6));
        back.setOnClickListener(v -> finish());
        bar.addView(back);
        bar.addView(Ui.tv(this, "存储管理 · 完整使用说明", 17, p.text, true));
        root.addView(bar);

        ScrollView sv = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(18), 0, dp(18), dp(32));
        sv.addView(col);
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        for (Object[] sec : HelpText.SECTIONS) {
            String h = (String) sec[0];
            String t = (String) sec[1];
            TextView title = Ui.tv(this, h, 15, p.text, true);
            title.setPadding(0, dp(18), 0, dp(5));
            col.addView(title);
            TextView body = Ui.tv(this, t, 11.5f, p.textSub, false);
            body.setLineSpacing(dp(4), 1f);
            body.setTextIsSelectable(true);
            col.addView(body);
            if (h.contains("命令")) {
                TextView copy = Ui.tv(this, "复制本段命令", 10.5f, p.primary, true);
                copy.setPadding(0, dp(6), 0, dp(2));
                copy.setOnClickListener(v -> {
                    android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) cm.setPrimaryClip(android.content.ClipData.newPlainText("命令", t));
                });
                col.addView(copy);
            }
        }
        return root;
    }

    private int dp(float v) { return Ui.dp(this, v); }
}
