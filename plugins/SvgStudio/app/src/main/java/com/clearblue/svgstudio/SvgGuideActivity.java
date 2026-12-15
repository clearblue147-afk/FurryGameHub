package com.clearblue.svgstudio;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsetsController;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;
import java.util.Locale;

/** 独立页：SVG 语法手册，解释标签、属性、路径命令、样式与进阶写法。 */
public class SvgGuideActivity extends Activity {
    private Palette p;
    private LinearLayout listHost;
    private String query = "";

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(LocaleHelper.wrap(base));
    }

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        
        SpringStyle.install(this);
if (saved == null) LocaleHelper.applyIntent(this, getIntent());
        p = Palette.of(this);
        applyWindow();
        buildUi();
    }

    private void applyWindow() {
        Window w = getWindow();
        w.setStatusBarColor(p.bg);
        w.setNavigationBarColor(p.bg);
        try {
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                WindowInsetsController c = w.getInsetsController();
                if (c != null) {
                    int mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                            | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                    c.setSystemBarsAppearance(p.dark ? 0 : mask, mask);
                }
            } else {
                int flags = p.dark ? 0 : (View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                        | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
                w.getDecorView().setSystemUiVisibility(flags);
            }
        } catch (Throwable ignored) {}
    }

    private void buildUi() {
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(p.bg);
        root.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 4));

        LinearLayout top = Ui.row(this);
        TextView back = Ui.text(this, "‹", 28, p.primaryDeep, true);
        back.setGravity(Gravity.CENTER);
        back.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 10), 0);
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        top.addView(back);
        LinearLayout titleCol = Ui.col(this);
        titleCol.addView(Ui.text(this, "MINT SVG · HANDBOOK", 9, p.primaryDeep, true));
        titleCol.addView(Ui.text(this, L10n.t(this, "SVG 语法手册", "SVG 語法手冊", "SVG syntax handbook"),
                20, p.text, true));
        top.addView(titleCol, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView close = Ui.chip(this, p, L10n.t(this, "返回", "返回", "Back"), false);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        top.addView(close);
        root.addView(top);
        root.addView(Ui.spacer(this, 6));

        EditText search = new EditText(this);
        search.setSingleLine(true);
        search.setTextSize(12);
        search.setTextColor(p.text);
        search.setHintTextColor(p.textSub);
        search.setHint(L10n.t(this,
                "搜索标签、属性、路径命令，如 A、mask、%",
                "搜尋標籤、屬性、路徑指令，如 A、mask、%",
                "Search tags, attributes or commands, e.g. A, mask, %"));
        GradientDrawable searchBg = Ui.bg(this, p.surface, 14);
        searchBg.setStroke(Ui.dp(this, 1), p.divider);
        search.setBackground(searchBg);
        search.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 8));
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {
                query = s == null ? "" : s.toString();
                renderGuide();
            }
        });
        root.addView(search, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(Ui.spacer(this, 8));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        LinearLayout content = Ui.col(this);
        content.setPadding(Ui.dp(this, 2), Ui.dp(this, 0), Ui.dp(this, 2), Ui.dp(this, 18));

        GradientDrawable introBg = Ui.bg(this, p.surfaceAlt, 16);
        introBg.setStroke(Ui.dp(this, 1), p.divider);
        LinearLayout intro = Ui.col(this);
        intro.setBackground(introBg);
        intro.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        intro.addView(Ui.medium(this, L10n.t(this,
                "先认标签，再认属性，最后看路径命令；查不到就直接搜。",
                "先認標籤，再認屬性，最後看路徑指令；查不到就直接搜。",
                "Learn tags, then attributes, then path commands; when unsure, search."), 13, p.text));
        intro.addView(Ui.spacer(this, 4));
        intro.addView(Ui.text(this, L10n.t(this,
                "手册按 800×600 写例，坐标以左上角为 0,0，换成你的项目宽高即可。每张卡都有名称、细致说明、用法和可复制代码。",
                "手冊按 800×600 寫例，座標以左上角為 0,0，換成你的專案寬高即可。每張卡都有名稱、細緻說明、用法和可複製程式碼。",
                "Samples assume 800×600 with 0,0 at the top-left; swap in your project size. Every card has a name, detailed notes, usage and copyable code."),
                10, p.textSub, false));
        content.addView(intro);
        content.addView(Ui.spacer(this, 10));

        listHost = Ui.col(this);
        content.addView(listHost);
        renderGuide();

        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        root.setFocusableInTouchMode(true);
        root.requestFocus();
        setContentView(root);
    }

    private void renderGuide() {
        if (listHost == null) return;
        listHost.removeAllViews();
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        List<SvgGuideData.Group> groups = SvgGuideData.groups();

        int total = 0;
        for (int i = 0; i < groups.size(); i++) total += groups.get(i).items.length;

        int found = 0;
        for (int gi = 0; gi < groups.size(); gi++) {
            SvgGuideData.Group group = groups.get(gi);
            boolean groupHit = q.isEmpty() || hit(group.title(this), q);
            int groupCount = 0;
            for (int ii = 0; ii < group.items.length; ii++) {
                if (groupHit || itemHit(group.items[ii], q)) groupCount++;
            }
            if (groupCount == 0) continue;

            LinearLayout heading = Ui.row(this);
            View bar = new View(this);
            bar.setBackground(Ui.bg(this, p.primary, 2));
            heading.addView(bar, new LinearLayout.LayoutParams(Ui.dp(this, 4), Ui.dp(this, 18)));
            heading.addView(Ui.hspacer(this, 7));
            heading.addView(Ui.medium(this, group.title(this), 13, p.primaryDeep));
            heading.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
            heading.addView(Ui.text(this, "(" + groupCount + ")", 10, p.textSub, false));
            listHost.addView(heading);
            listHost.addView(Ui.spacer(this, 6));
            for (int ii = 0; ii < group.items.length; ii++) {
                SvgGuideData.Item item = group.items[ii];
                if (!(groupHit || itemHit(item, q))) continue;
                listHost.addView(buildItem(item));
                listHost.addView(Ui.spacer(this, 8));
                found++;
            }
            if (gi < groups.size() - 1) listHost.addView(Ui.spacer(this, 2));
        }

        if (q.isEmpty()) {
            listHost.addView(Ui.text(this, L10n.t(this,
                    "共 " + total + " 条 · " + groups.size() + " 组。基础图形与路径可直接进入矢量编辑；滤镜、遮罩、图案、渐变和文字等进阶项导出后用浏览器查看。",
                    "共 " + total + " 條 · " + groups.size() + " 組。基礎圖形與路徑可直接進入向量編輯；濾鏡、遮罩、圖案、漸變和文字等進階項匯出後用瀏覽器查看。",
                    total + " entries in " + groups.size() + " groups. Basic shapes and paths open in vector mode; filters, masks, patterns, gradients and text are best checked in a browser after export."),
                    9, p.textSub, false));
        } else if (found == 0) {
            listHost.addView(Ui.text(this, L10n.t(this,
                    "没有匹配条目。试试更短的词，例如 path、mask、fill 或 A。",
                    "沒有匹配條目。試試更短的詞，例如 path、mask、fill 或 A。",
                    "No matches. Try a shorter word such as path, mask, fill or A."),
                    11, p.textSub, false));
        } else {
            listHost.addView(Ui.text(this, L10n.t(this,
                    "找到 " + found + " 条",
                    "找到 " + found + " 條",
                    found + " matches"), 9, p.textSub, false));
        }
    }

    private boolean itemHit(SvgGuideData.Item item, String q) {
        if (q.isEmpty()) return true;
        return hit(item.tag, q) || hit(item.name(this), q) || hit(item.desc(this), q)
                || hit(item.code, q);
    }

    private boolean hit(String value, String q) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(q);
    }

    private LinearLayout buildItem(final SvgGuideData.Item item) {
        LinearLayout card = Ui.col(this);
        GradientDrawable bg = Ui.bg(this, p.surface, 15);
        bg.setStroke(Ui.dp(this, 1), p.divider);
        card.setBackground(bg);
        card.setPadding(Ui.dp(this, 13), Ui.dp(this, 11), Ui.dp(this, 13), Ui.dp(this, 11));

        LinearLayout head = Ui.row(this);
        TextView tag = Ui.text(this, item.tag, 14, p.primaryDeep, true);
        tag.setTypeface(Typeface.MONOSPACE);
        head.addView(tag);
        head.addView(Ui.hspacer(this, 8));
        head.addView(Ui.medium(this, item.name(this), 11, p.chipText));
        head.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        TextView copy = Ui.chip(this, p, L10n.t(this, "复制示例", "複製範例", "Copy"), false);
        copy.setTextSize(10);
        copy.setMinHeight(Ui.dp(this, 30));
        copy.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { copyExample(item.code); }
        });
        head.addView(copy);
        card.addView(head);
        card.addView(Ui.spacer(this, 6));

        TextView desc = Ui.text(this, item.desc(this), 11, p.textSub, false);
        desc.setLineSpacing(Ui.dp(this, 2), 1.15f);
        card.addView(desc);
        card.addView(Ui.spacer(this, 8));

        TextView code = Ui.text(this, item.code, 10, p.text, false);
        code.setTypeface(Typeface.MONOSPACE);
        code.setTextIsSelectable(true);
        code.setLineSpacing(0, 1.18f);
        GradientDrawable codeBg = Ui.bg(this, p.dark ? 0xFF16211E : 0xFFF0F9F6, 11);
        codeBg.setStroke(Ui.dp(this, 1), p.dark ? 0x3357DFB8 : 0xFFD8EDE7);
        code.setBackground(codeBg);
        code.setPadding(Ui.dp(this, 10), Ui.dp(this, 9), Ui.dp(this, 10), Ui.dp(this, 9));
        code.setTextColor(p.text);
        card.addView(code);
        return card;
    }

    private void copyExample(String code) {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("svg", code));
            toast(L10n.t(this, "已复制，回编辑区粘贴", "已複製，回編輯區貼上", "Copied. Paste it in the editor."));
        } catch (Throwable t) {
            toast(L10n.t(this, "复制失败", "複製失敗", "Copy failed"));
        }
    }

    private void toast(String text) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show();
    }
}
