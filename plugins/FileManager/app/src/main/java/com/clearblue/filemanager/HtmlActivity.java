package com.clearblue.filemanager;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;

/** 网页预览：直接用系统 WebView 渲染本地 html（含相对路径的 css/js），也能跳去改代码。 */
public class HtmlActivity extends Activity {

    public static final String EXTRA_PATH = "path";

    private Palette p;
    private File file;
    private WebView web;

    public static void start(Activity a, File f) {
        Intent i = new Intent(a, HtmlActivity.class);
        i.putExtra(EXTRA_PATH, f.getAbsolutePath());
        a.startActivity(i);
    }

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LocaleHelper.wrap(base));
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        
        SpringStyle.install(this);
String t = LocaleHelper.theme(this);
        boolean dark = "dark".equals(t) || (!"light".equals(t) && Palette.systemDark(this));
        setTheme(dark ? R.style.Theme_FM_Dark : R.style.Theme_FM_Light);
        p = Palette.of(this);
        String path = getIntent() == null ? null : getIntent().getStringExtra(EXTRA_PATH);
        if (path == null) {
            finish();
            return;
        }
        file = new File(path);
        setContentView(build());
    }

    private View build() {
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(p.bg);

        LinearLayout bar = Ui.row(this);
        Ui.pad(bar, this, 10, 10, 10, 8);
        bar.setBackgroundColor(p.surface);
        bar.addView(icon(GlyphView.UP, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        }));
        LinearLayout titles = Ui.col(this);
        Ui.pad(titles, this, 6, 0, 0, 0);
        TextView name = Ui.tv(this, file.getName(), 14.5f, p.text, true);
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        titles.addView(name);
        titles.addView(Ui.tv(this, getString(R.string.html_preview_tag), 10.5f, p.textSub));
        bar.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        bar.addView(icon(GlyphView.REFRESH, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (web != null) web.reload();
            }
        }));
        bar.addView(icon(GlyphView.INFO, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openInBrowser();
            }
        }));
        TextView edit = Ui.tv(this, getString(R.string.html_edit_code), 12, p.onPrimary, true);
        Ui.pad(edit, this, 11, 7, 11, 7);
        edit.setBackground(Ui.bg(this, p.primary, 10));
        edit.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                editCode();
            }
        });
        bar.addView(edit);
        root.addView(bar);
        root.addView(Ui.divider(this, p));

        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(true);
        s.setAllowFileAccessFromFileURLs(true);
        s.setAllowUniversalAccessFromFileURLs(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        WebView.setWebContentsDebuggingEnabled(false);
        web.setBackgroundColor(0xFFFFFFFF);
        web.setWebViewClient(new WebViewClient());
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onReceivedTitle(WebView view, String title) {
                if (title != null && title.length() > 0) {
                    // 标题栏已经显示文件名，这里不覆盖，避免闪
                }
            }
        });
        web.loadUrl("file://" + file.getAbsolutePath());
        root.addView(web, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return root;
    }

    private View icon(int glyph, View.OnClickListener l) {
        FrameLayout box = new FrameLayout(this);
        GlyphView g = new GlyphView(this);
        g.setGlyph(glyph);
        g.setTint(p.primary);
        box.addView(g, new FrameLayout.LayoutParams(Ui.dp(this, 19), Ui.dp(this, 19),
                android.view.Gravity.CENTER));
        box.setOnClickListener(l);
        Ui.clickable(this, box, p, 10);
        box.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 36), Ui.dp(this, 36)));
        return box;
    }

    private void editCode() {
        try {
            Intent i = new Intent(this, EditorActivity.class);
            i.putExtra(EditorActivity.EXTRA_PATH, file.getAbsolutePath());
            startActivity(i);
        } catch (Throwable t) {
            Tr.toast(this, R.string.status_failed, Toast.LENGTH_SHORT).show();
        }
    }

    private void openInBrowser() {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse("file://" + file.getAbsolutePath()));
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(i);
        } catch (Throwable t) {
            Tr.toast(this, R.string.html_no_browser, Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        // 从编辑器回来时把改过的文件重新加载一次
        if (web != null && file != null && file.exists()) web.reload();
    }

    @Override
    protected void onDestroy() {
        if (web != null) {
            web.stopLoading();
            web.destroy();
            web = null;
        }
        super.onDestroy();
    }
}
