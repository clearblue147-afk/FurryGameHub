package com.clearblue.furrygamehub;

import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/** 简易多标签浏览器页：标签只保存在本次打开期间，关闭即清空。 */
public class BrowserActivity extends Activity {
    private Palette p;
    private LinearLayout tabs;
    private HorizontalScrollView tabBar;
    private WebView web;
    private final List<String> urls = new ArrayList<>();
    private int current = 0;

    public static void open(Activity a, String url) {
        android.content.Intent i = new android.content.Intent(a, BrowserActivity.class);
        i.putExtra("url", url);
        a.startActivity(i);
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        p = Palette.of(this);
        /* 浏览器页原来只有宣纸一层，玻璃风格下是纯色底 —— 补上玻璃壁纸 + 光泽，跟其他页对齐 */
        FrameLayout shell = new FrameLayout(this);
        if (com.clearblue.furrygamehub.ui.GlassStyle.on(this)) {
            FrameLayout backdrop = new FrameLayout(this);
            backdrop.setClipChildren(false);
            backdrop.addView(new com.clearblue.furrygamehub.ui.GlassWallpaperView(this,
                            com.clearblue.furrygamehub.wallpaper.WallpaperStore.resolve(this)),
                    new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT));
            backdrop.addView(new com.clearblue.furrygamehub.ui.GlassSheenView(this),
                    new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT));
            shell.addView(backdrop, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        } else if (!com.clearblue.furrygamehub.ui.SpringStyle.paintPaper(this, shell)) {
            shell.setBackgroundColor(p.bg);
        }
        LinearLayout root = Ui.col(this);
        root.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 6));
        shell.addView(root, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = Ui.tv(this, L10n.tr(BrowserActivity.this,"‹ 返回","‹ 返回","‹ Back"), 13, p.primary, true);
        back.setPadding(Ui.dp(this, 4), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        head.addView(back);
        TextView title = Ui.tv(this, L10n.tr(BrowserActivity.this,"多标签浏览","多分頁瀏覽","Tabbed browser"), 15, p.text, true);
        head.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView add = Ui.tv(this, L10n.tr(BrowserActivity.this,"＋ 新标签","＋ 新分頁","＋ New tab"), 12.5f, p.primary, true);
        add.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8));
        add.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { newTabDialog(); }
        });
        head.addView(add);
        root.addView(head);

        tabBar = new HorizontalScrollView(this);
        tabBar.setHorizontalScrollBarEnabled(false);
        tabs = Ui.row(this);
        tabBar.addView(tabs);
        root.addView(tabBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 40)));

        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setCacheMode(WebSettings.LOAD_CACHE_ELSE_NETWORK);
        web.setFocusable(true);
        web.setFocusableInTouchMode(true);
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, String u) {
                if (u == null) return true;
                if (u.startsWith("http://") || u.startsWith("https://") || u.startsWith("about:")) return false;
                /* 只把常见外链交给系统，intent:// 这类能拉起任意组件的深链不放行 */
                String low = u.toLowerCase(java.util.Locale.ROOT);
                if (low.startsWith("mailto:") || low.startsWith("tel:") || low.startsWith("market:")
                        || low.startsWith("magnet:") || low.startsWith("furrygamehub:")) {
                    try {
                        startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,
                                android.net.Uri.parse(u)));
                    } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "BrowserActivity"); }
                }
                return true;
            }
        });
        web.setDownloadListener(new android.webkit.DownloadListener() {
            @Override public void onDownloadStart(String u, String ua, String cd, String mime, long len) {
                if (u == null || !(u.startsWith("http://") || u.startsWith("https://"))) return;
                Downloads.Task t = Downloads.add(BrowserActivity.this,
                        android.webkit.URLUtil.guessFileName(u, cd, mime), L10n.tr(BrowserActivity.this,"浏览器下载","瀏覽器下載","Browser downloads"), u, null);
                if (t != null) {
                    Downloads.start(BrowserActivity.this, t.id);
                    Downloads.open(BrowserActivity.this);
                }
            }
        });
        root.addView(web, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout tools = Ui.row(this);
        tools.setGravity(Gravity.CENTER_VERTICAL);
        tools.addView(tool(L10n.tr(BrowserActivity.this,"后退","上一頁","Back"), new View.OnClickListener() {
            @Override public void onClick(View v) { if (web.canGoBack()) web.goBack(); }
        }));
        tools.addView(tool(L10n.tr(BrowserActivity.this,"刷新","重新整理","Reload"), new View.OnClickListener() {
            @Override public void onClick(View v) { web.reload(); }
        }));
        tools.addView(tool(L10n.tr(BrowserActivity.this,"收藏","收藏","Favourite"), new View.OnClickListener() {
            @Override public void onClick(View v) { Toast.makeText(BrowserActivity.this, WebStore.toggleFav(BrowserActivity.this, web.getUrl()) ? L10n.tr(BrowserActivity.this,"已收藏","已收藏","Saved") : L10n.tr(BrowserActivity.this,"已取消收藏","已取消收藏","Removed"), Toast.LENGTH_SHORT).show(); }
        }));
        tools.addView(tool(L10n.tr(BrowserActivity.this,"快照","快照","Snapshot"), new View.OnClickListener() {
            @Override public void onClick(View v) { saveSnapshot(); }
        }));
        tools.addView(tool(L10n.tr(BrowserActivity.this,"二维码","QR Code","QR code"), new View.OnClickListener() {
            @Override public void onClick(View v) { QrShow.show(BrowserActivity.this, p, L10n.tr(BrowserActivity.this,"网页二维码","網頁 QR Code","Page QR code"), web.getUrl()); }
        }));
        tools.addView(tool(L10n.tr(BrowserActivity.this,"外部","外部瀏覽器","External"), new View.OnClickListener() {
            @Override public void onClick(View v) { WebSheet.openExternal(BrowserActivity.this, web.getUrl()); }
        }));
        root.addView(tools);
        setContentView(shell);

        String u = getIntent() == null ? null : getIntent().getStringExtra("url");
        if (u == null || !u.startsWith("http")) u = "https://www.bing.com";
        addTab(u);
    }

    private TextView tool(String label, View.OnClickListener l) {
        TextView t = Ui.tv(this, label, 11.5f, p.textSub, true);
        t.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));
        t.setOnClickListener(l);
        return t;
    }

    private void addTab(String url) {
        urls.add(url);
        current = urls.size() - 1;
        rebuildTabs();
        web.loadUrl(url);
        WebStore.history(this, url);
        try {
            android.net.Uri u = android.net.Uri.parse(url);
            String host = u.getHost();
            if (host != null && host.length() > 0) {
                if (host.startsWith("www.")) host = host.substring(4);
                Recent.add(this, host, "web", 0, url);
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "BrowserActivity"); }
    }

    private void rebuildTabs() {
        tabs.removeAllViews();
        for (int i = 0; i < urls.size(); i++) {
            final int idx = i;
            TextView t = Ui.tv(this, (i + 1) + (i == current ? " ●" : ""),
                    11.5f, i == current ? p.primary : p.textSub, true);
            t.setPadding(Ui.dp(this, 10), Ui.dp(this, 7), Ui.dp(this, 10), Ui.dp(this, 7));
            t.setBackground(Ui.bg(this, i == current ? p.surfaceAlt : 0x00000000, 10));
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    current = idx;
                    rebuildTabs();
                    web.loadUrl(urls.get(idx));
                }
            });
            t.setOnLongClickListener(new View.OnLongClickListener() {
                @Override public boolean onLongClick(View v) {
                    if (urls.size() <= 1) return true;
                    urls.remove(idx);
                    current = Math.min(current, urls.size() - 1);
                    rebuildTabs();
                    web.loadUrl(urls.get(current));
                    return true;
                }
            });
            tabs.addView(t);
            tabs.addView(Ui.hspacer(this, 6));
        }
    }

    private void newTabDialog() {
        LinearLayout b = Sheet.body(this, p);
        b.addView(Sheet.title(this, p, L10n.tr(BrowserActivity.this,"新标签","新分頁","New tab")));
        final SearchEditText input = new SearchEditText(this);
        input.setHint("https://");
        input.setSingleLine(true);
        input.setTextSize(13);
        input.setTextColor(p.text);
        input.setHintTextColor(p.textSub);
        input.setBackground(Ui.bg(this, p.surfaceAlt, 10));
        input.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        b.addView(input);
        SearchBox.fix(this, input);
        final Dialog[] holder = new Dialog[1];
        LinearLayout open = Sheet.row(this, p, L10n.tr(BrowserActivity.this,"打开","開啟","Open"), null, p.primary);
        open.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String u = input.getText().toString().trim();
                if (!Pages.isUrl(u)) { Toast.makeText(BrowserActivity.this, L10n.tr(BrowserActivity.this,"请输入 http(s) 地址","請輸入 http(s) 位址","Enter an http(s) address"), Toast.LENGTH_SHORT).show(); return; }
                if (holder[0] != null) holder[0].dismiss();
                addTab(u);
            }
        });
        b.addView(open);
        LinearLayout cancel = Sheet.row(this, p, L10n.tr(BrowserActivity.this,"取消","取消","Cancel"), null, p.textSub);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (holder[0] != null) holder[0].dismiss(); }
        });
        b.addView(cancel);
        holder[0] = Sheet.show(this, p, b);
    }

    @Override protected void onResume() {
        super.onResume();
        /* 从网页里的系统弹窗/下载确认回来时，若当前没有我们自己的弹窗，兜底清一次模糊。 */
        if (!Sheet.hasVisible(this)) GlassBlur.reset(this);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && !Sheet.hasVisible(this)) GlassBlur.reset(this);
    }

    @Override protected void onDestroy() {
        GlassBlur.reset(this);
        super.onDestroy();
    }

    private void saveSnapshot() {
        final String u = web.getUrl();
        if (u == null || !u.startsWith("http")) return;
        web.evaluateJavascript("(function(){try{return document.documentElement.outerHTML}catch(e){return ''}})()",
                new android.webkit.ValueCallback<String>() {
                    @Override public void onReceiveValue(String value) {
                        try {
                            String html = new org.json.JSONArray("[" + value + "]").getString(0);
                            Snapshots.save(BrowserActivity.this, u, html);
                            Toast.makeText(BrowserActivity.this, L10n.tr(BrowserActivity.this,"已保存快照","已儲存快照","Snapshot saved"), Toast.LENGTH_SHORT).show();
                        } catch (Throwable t) { Toast.makeText(BrowserActivity.this, L10n.tr(BrowserActivity.this,"保存失败","儲存失敗","Save failed"), Toast.LENGTH_SHORT).show(); }
                    }
                });
    }

    @Override public void onBackPressed() {
        if (Sheet.dismissTop(this)) return;
        if (web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }
}
