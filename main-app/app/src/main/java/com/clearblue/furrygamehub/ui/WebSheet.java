package com.clearblue.furrygamehub.ui;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.app.Activity;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.DownloadListener;
import android.webkit.URLUtil;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 条目点击行为：应用内打开（内置网页视图）/ 用系统打开 / 复制链接。
 * 一个条目有多个链接时先让用户选择要打开的那个。
 *
 * 链接策略：http(s) 尽量在应用内打开；intent:// 迅雷网盘深链、thunder://、magnet:、
 * 应用市场等系统专属地址一律交给系统处理，不再出现应用内打不开的死页面。
 * 弹窗统一走 {@link Sheet}：选项由普通 View 自行排版，不使用 Dialog 的选项列表。
 */
public final class WebSheet {

    private WebSheet() {
    }

    public static void openLinks(final Context c, final Palette p, final String title,
                                 final LinkedHashMap<String, String> links) {
        if (links == null || links.isEmpty()) {
            toast(c, c.getString(R.string.no_link));
            return;
        }
        if (links.size() == 1) {
            Map.Entry<String, String> e = links.entrySet().iterator().next();
            actionSheet(c, p, title, e.getValue());
            return;
        }

        LinearLayout body = Sheet.body(c, p);
        body.addView(Sheet.title(c, p, title == null ? c.getString(R.string.dialog_choose_action) : title));

        final Dialog[] holder = new Dialog[1];
        for (final Map.Entry<String, String> e : links.entrySet()) {
            LinearLayout row = Sheet.row(c, p, shorten(e.getKey()), null, p.primary);
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (holder[0] != null) holder[0].dismiss();
                    actionSheet(c, p, e.getKey(), e.getValue());
                }
            });
            body.addView(row);
        }
        body.addView(dismissRow(c, p, holder));
        holder[0] = Sheet.show(c, p, body);
    }

    public static void openSingle(final Context c, final Palette p, final String title, final String url) {
        if (url == null || url.length() == 0) {
            toast(c, c.getString(R.string.no_link));
            return;
        }
        actionSheet(c, p, title, url);
    }

    /** 应用内打开 / 用系统打开 / 复制链接 / 取消。 */
    private static void actionSheet(final Context c, final Palette p, final String title, final String url) {
        LinearLayout body = Sheet.body(c, p);
        body.addView(Sheet.title(c, p, title == null ? c.getString(R.string.dialog_choose_action) : title));

        final Dialog[] holder = new Dialog[1];

        LinearLayout open = Sheet.row(c, p, c.getString(R.string.action_open_in_app), null, p.primary);
        open.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
                showWeb(c, p, url);
            }
        });
        body.addView(open);

        LinearLayout external = Sheet.row(c, p, c.getString(R.string.action_open_external), null, p.text);
        external.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
                openExternal(c, url);
            }
        });
        body.addView(external);

        LinearLayout copyRow = Sheet.row(c, p, c.getString(R.string.action_copy_link), null, p.text);
        copyRow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
                copy(c, url);
            }
        });
        body.addView(copyRow);

        body.addView(dismissRow(c, p, holder));
        holder[0] = Sheet.show(c, p, body);
    }

    private static LinearLayout dismissRow(Context c, Palette p, final Dialog[] holder) {
        LinearLayout cancel = Sheet.row(c, p, c.getString(R.string.action_cancel), null, p.textSub);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
            }
        });
        return cancel;
    }

    /**
     * 是否需要交给系统处理：http(s) 之外（intent:// 迅雷网盘深链、thunder://、magnet:、
     * market:// 等）都属于应用内网页视图打不开的地址。
     */
    public static boolean needsSystemHandoff(String url) {
        if (url == null) return true;
        String u = url.trim().toLowerCase(java.util.Locale.ROOT);
        if (u.length() == 0) return true;
        return !(u.startsWith("http://") || u.startsWith("https://") || u.startsWith("about:"));
    }

    /** 交给系统（浏览器或对应 App）打开；intent:// 深链按 Intent 规范解析。 */
    public static void openExternal(final Context c, String url) {
        if (url == null || url.length() == 0) {
            toast(c, c.getString(R.string.no_link));
            return;
        }
        /* 只放行常见的几种外链协议；intent:// 之类的深链能直接拉起别家组件，一律不认 */
        String low = url.trim().toLowerCase(java.util.Locale.ROOT);
        boolean allowed = low.startsWith("http://") || low.startsWith("https://")
                || low.startsWith("mailto:") || low.startsWith("tel:")
                || low.startsWith("market:") || low.startsWith("magnet:")
                || low.startsWith("tg:") || low.startsWith("discord:")
                || low.startsWith("furrygamehub:");
        if (!allowed) {
            toast(c, L10n.tr(c, "不支持这个链接", "不支援這個連結", "That link is not supported"));
            return;
        }
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(intent);
        } catch (Exception e) {
            try {
                Intent fallback = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                c.startActivity(fallback);
            } catch (Exception e2) {
                toast(c, c.getString(R.string.no_link));
            }
        }
    }

    /** 网页视图里的系统专属地址转交系统；返回 true 表示已拦截、不再由网页视图加载。 */
    private static boolean intercept(Context c, String url) {
        if (needsSystemHandoff(url)) {
            openExternal(c, url);
            return true;
        }
        return false;
    }

    public static void copy(Context c, String url) {
        try {
            ClipboardManager cm = (ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("link", url));
            toast(c, c.getString(R.string.copied));
        } catch (Exception e) {
            toast(c, c.getString(R.string.no_link));
        }
    }

    /** 应用内网页视图：内容高度固定，不依赖窗口尺寸调整。 */
    public static void showWeb(final Context c, final Palette p, String url) {
        showWebInternal(c, p, url, null);
    }

    /** 带访问密码的网页：密码固定显示在页面顶部，旁边可一键复制。 */
    public static void showWebWithPassword(final Context c, final Palette p,
                                           final String title, final String url,
                                           final String password) {
        showWebInternal(c, p, url, password);
    }

    private static void showWebInternal(final Context c, final Palette p,
                                        String url, final String password) {
        AppLog.init(c);
        AppLog.add("WEB", "打开 " + url);
        WebStore.history(c, url);
        LinearLayout body = Sheet.body(c, p);

        final Dialog[] holder = new Dialog[1];

        LinearLayout head = Ui.row(c);
        TextView t = Ui.tv(c, shorten(url), 13, p.textSub);
        t.setMaxLines(1);
        t.setEllipsize(TextUtils.TruncateAt.END);
        head.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView close = Ui.tv(c, c.getString(R.string.action_close), 14, p.primary, true);
        close.setPadding(Ui.dp(c, 12), Ui.dp(c, 8), Ui.dp(c, 4), Ui.dp(c, 8));
        close.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
            }
        });
        head.addView(close);
        body.addView(head);

        if (password != null && password.length() > 0) {
            LinearLayout pass = Ui.row(c);
            pass.setGravity(android.view.Gravity.CENTER_VERTICAL);
            pass.setBackground(Ui.bg(c, p.surfaceAlt, 10));
            pass.setPadding(Ui.dp(c, 10), Ui.dp(c, 7), Ui.dp(c, 10), Ui.dp(c, 7));
            TextView label = Ui.tv(c, L10n.tr(c, "访问密码：", "存取密碼：", "Password: "), 12, p.textSub, true);
            pass.addView(label);
            TextView code = Ui.tv(c, password, 14, p.primary, true);
            pass.addView(code, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView copy = Ui.tv(c, L10n.tr(c, "复制", "複製", "Copy"), 12, p.primary, true);
            copy.setPadding(Ui.dp(c, 10), Ui.dp(c, 5), Ui.dp(c, 4), Ui.dp(c, 5));
            copy.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { copy(c, password); }
            });
            pass.addView(copy);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(c, 6);
            body.addView(pass, lp);
        }

        final ProgressBar bar = new ProgressBar(c, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setIndeterminate(true);
        body.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(c, 3)));

        final WebView wv = new WebView(c);
        WebSettings s = wv.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        s.setAllowFileAccess(false);
        s.setCacheMode(WebSettings.LOAD_CACHE_ELSE_NETWORK);
        /* 混合内容一律拦：https 页面里塞进来的 http 资源可以被中间人替换 */
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        wv.setFocusable(true);
        wv.setFocusableInTouchMode(true);
        wv.requestFocus();

        final String[] lastGood = new String[]{url};
        wv.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String target) {
                return intercept(c, target);
            }

            @Override
            public void onPageFinished(WebView view, String target) {
                if (target != null && target.startsWith("http")) lastGood[0] = target;
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, android.webkit.WebResourceRequest request) {
                return intercept(c, request.getUrl().toString());
            }

            @Override
            public void onReceivedError(WebView view, int errorCode, String description, String failingUrl) {
                /* 只处理主文档错误；子资源（图片、脚本）失败不要整页替换成错误页 */
                if (lastGood[0] != null && failingUrl != null && !lastGood[0].equals(failingUrl)) return;
                /* 页面在应用内打不开（如不支持的协议）时改交系统处理，避免留下打不开的死页面 */
                if (errorCode == WebViewClient.ERROR_UNSUPPORTED_SCHEME && needsSystemHandoff(failingUrl)) {
                    openExternal(c, failingUrl);
                    return;
                }
                String snap = Snapshots.load(c, lastGood[0]);
                if (snap != null) {
                    AppLog.add("WEB", "离线快照命中 " + lastGood[0]);
                    view.loadDataWithBaseURL(lastGood[0], snap, "text/html", "UTF-8", null);
                    return;
                }
                String html = "<html><head><meta name='viewport' content='width=device-width,initial-scale=1'>"
                        + "<style>body{margin:0;padding:56px 28px;background:#FBFFF9;color:#1E4B46;"
                        + "font-family:sans-serif;text-align:center}div{margin:auto;max-width:520px}"
                        + "h2{font-size:20px;margin:0 0 10px}p{font-size:14px;line-height:1.8;color:#5B7C77}"
                        + "a{display:inline-block;margin-top:18px;padding:10px 22px;background:#DDF3E8;"
                        + "border-radius:12px;color:#1E8A68;text-decoration:none;font-size:14px}</style></head>"
                        + "<body><div><h2>" + L10n.tr(c, "页面暂时打不开", "頁面暫時打不開", "This page is unavailable") + "</h2><p>"
                        + L10n.tr(c, "可能是网络断开、地址失效，或对方不允许直接访问。", "可能是網路斷開、位址失效，或對方不允許直接存取。", "The network may be down, the address may be invalid, or the site may block direct access.")
                        + "<br>" + L10n.tr(c, "可以点下面的按钮回到上一个能打开的页面。", "可以點下面的按鈕回到上一個能開啟的頁面。", "Use the button below to return to the last page that worked.")
                        + "</p><a href='" + lastGood[0] + "'>" + L10n.tr(c, "重新加载", "重新載入", "Reload") + "</a></div></body></html>";
                view.loadDataWithBaseURL(lastGood[0], html, "text/html", "UTF-8", null);
            }
        });
        wv.setDownloadListener(new DownloadListener() {
            @Override
            public void onDownloadStart(String target, String userAgent,
                                        String contentDisposition, String mimeType,
                                        long contentLength) {
                if (target == null || !(target.startsWith("http://") || target.startsWith("https://"))) return;
                String name = URLUtil.guessFileName(target, contentDisposition, mimeType);
                Downloads.Task task = Downloads.add(c, name, L10n.tr(c, "网页下载", "網頁下載", "Web download"), target, null);
                if (task == null) return;
                Downloads.start(c, task.id);
                try {
                    Intent i = new Intent(c, DownloadActivity.class);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    c.startActivity(i);
                } catch (Throwable ignored) {
                }
            }
        });
        wv.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                bar.setVisibility(newProgress >= 100 ? View.GONE : View.VISIBLE);
            }
        });
        LinearLayout tools = Ui.row(c);
        tools.setGravity(android.view.Gravity.CENTER_VERTICAL);
        TextView back = Ui.tv(c, L10n.tr(c, "‹ 返回", "‹ 返回", "‹ Back"), 12, p.textSub, true);
        back.setPadding(Ui.dp(c, 10), Ui.dp(c, 5), Ui.dp(c, 10), Ui.dp(c, 5));
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (!wv.canGoBack()) toast(c, L10n.tr(c, "已经是最早的页面", "已經是最早的頁面", "This is the first page")); else wv.goBack(); }
        });
        tools.addView(back);
        TextView refresh = Ui.tv(c, L10n.tr(c, "刷新", "重新整理", "Refresh"), 12, p.primary, true);
        refresh.setPadding(Ui.dp(c, 10), Ui.dp(c, 5), Ui.dp(c, 10), Ui.dp(c, 5));
        refresh.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String now = wv.getUrl();
                if (now == null || now.startsWith("data:")) wv.loadUrl(lastGood[0]);
                else wv.reload();
            }
        });
        tools.addView(refresh);
        TextView external = Ui.tv(c, L10n.tr(c, "浏览器打开", "用瀏覽器開啟", "Open in browser"), 12, p.textSub, true);
        external.setPadding(Ui.dp(c, 10), Ui.dp(c, 5), Ui.dp(c, 10), Ui.dp(c, 5));
        external.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openExternal(c, wv.getUrl()); }
        });
        tools.addView(external);
        final TextView fav = Ui.tv(c, WebStore.isFav(c, url) ? L10n.tr(c, "已收藏", "已收藏", "Saved") : L10n.tr(c, "收藏", "收藏", "Save"), 12,
                WebStore.isFav(c, url) ? p.primary : p.textSub, true);
        fav.setPadding(Ui.dp(c, 10), Ui.dp(c, 5), Ui.dp(c, 10), Ui.dp(c, 5));
        fav.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String now = wv.getUrl();
                if (now == null || now.length() == 0) now = url;
                boolean on = WebStore.toggleFav(c, now);
                fav.setText(on ? L10n.tr(c, "已收藏", "已收藏", "Saved") : L10n.tr(c, "收藏", "收藏", "Save"));
                fav.setTextColor(on ? p.primary : p.textSub);
                toast(c, on ? L10n.tr(c, "已加入网页收藏", "已加入網頁收藏", "Added to web favourites") : L10n.tr(c, "已取消收藏", "已取消收藏", "Removed from favourites"));
            }
        });
        tools.addView(fav);
        TextView snapBtn = Ui.tv(c, L10n.tr(c, "快照", "快照", "Snapshot"), 12, p.textSub, true);
        snapBtn.setPadding(Ui.dp(c, 10), Ui.dp(c, 5), Ui.dp(c, 10), Ui.dp(c, 5));
        snapBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                final String now = wv.getUrl();
                if (now == null || !now.startsWith("http")) { toast(c, L10n.tr(c, "当前页面不能保存快照", "目前頁面不能儲存快照", "This page cannot be snapshotted")); return; }
                wv.evaluateJavascript("(function(){try{return document.documentElement.outerHTML}catch(e){return ''}})()",
                        new android.webkit.ValueCallback<String>() {
                            @Override public void onReceiveValue(String value) {
                                try {
                                    String html = new org.json.JSONArray("[" + value + "]").getString(0);
                                    if (html.length() == 0) { toast(c, L10n.tr(c, "页面还没有内容，稍后再试", "頁面還沒有內容，稍後再試", "The page has no content yet; try again later")); return; }
                                    Snapshots.save(c, now, html);
                                    toast(c, L10n.tr(c, "已保存离线快照", "已儲存離線快照", "Offline snapshot saved"));
                                } catch (Throwable t) {
                                    toast(c, L10n.tr(c, "保存快照失败", "儲存快照失敗", "Could not save snapshot"));
                                }
                            }
                        });
            }
        });
        tools.addView(snapBtn);
        TextView qr = Ui.tv(c, L10n.tr(c, "二维码", "QR Code", "QR Code"), 12, p.textSub, true);
        qr.setPadding(Ui.dp(c, 10), Ui.dp(c, 5), Ui.dp(c, 10), Ui.dp(c, 5));
        qr.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String now = wv.getUrl();
                if (now == null || now.length() == 0) now = url;
                if (c instanceof Activity) QrShow.show((Activity) c, p, L10n.tr(c, "网页二维码", "網頁 QR Code", "Web page QR code"), now);
            }
        });
        tools.addView(qr);
        TextView tabs = Ui.tv(c, L10n.tr(c, "多标签", "多分頁", "Tabs"), 12, p.textSub, true);
        tabs.setPadding(Ui.dp(c, 10), Ui.dp(c, 5), Ui.dp(c, 2), Ui.dp(c, 5));
        tabs.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (c instanceof Activity) {
                    if (holder[0] != null) holder[0].dismiss();
                    BrowserActivity.open((Activity) c, url);
                }
            }
        });
        tools.addView(tabs);
        body.addView(tools);
        wv.loadUrl(url);
        body.addView(wv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(c, Sheet.heightDp(c, 0.58f))));

        holder[0] = Sheet.show(c, p, body);
        Window win = holder[0].getWindow();
        if (win != null) {
            win.clearFlags(WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM);
            win.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        holder[0].setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface d) {
                /* 这个监听会覆盖 GlassSheet 自带的 pop；必须在这里把主界面模糊一起收掉。 */
                if (c instanceof Activity) GlassBlur.reset((Activity) c);
                try {
                    wv.stopLoading();
                    wv.loadUrl("about:blank");
                    wv.destroy();
                } catch (Exception ignored) {
                }
            }
        });
    }

    private static String shorten(String url) {
        if (url == null) return "";
        return url.length() > 64 ? url.substring(0, 62) + "…" : url;
    }

    public static void toast(Context c, CharSequence s) {
        Toast.makeText(c, s, Toast.LENGTH_SHORT).show();
    }
}