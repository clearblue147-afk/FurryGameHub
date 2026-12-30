package com.clearblue.furrygamehub.page;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageInfo;
import android.content.res.Configuration;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 条目详情页：应用 / AI 站点 / furry 站点 / 作品四类各自成页，每个条目进入自己的页面实例。
 * 简介以页面呈现、不再使用弹窗；页面顶部有返回，底部按类型给出「访问入口」与「复制链接」等操作。
 */
public class DetailActivity extends Activity implements com.clearblue.furrygamehub.ui.Refreshable {
    private TextView introView;
    private String introFull = "";
    /** 详情页只让内容层入场/退场，背景照片保持不动。 */
    private View detailBody;
    private boolean closing;
    private final android.os.Handler typeHandler = new android.os.Handler(android.os.Looper.getMainLooper());

    public static final String EXTRA_TYPE = "detail_type";
    public static final String EXTRA_INDEX = "detail_index";
    /** 应用库条目的数据库主键；有值时优先按 id 取数据，不再依赖列表下标。 */
    public static final String EXTRA_ID = "detail_app_id";
    public static final String EXTRA_TITLE = "detail_title";

    public static final String TYPE_APP = "app";
    public static final String TYPE_AI = "ai";
    public static final String TYPE_FURRY = "furry";
    public static final String TYPE_WORK = "work";
    public static final String TYPE_ACCOUNT = "account";
    /** 附属插件也有自己的一页：与其它条目同一套页面机制，但内容是插件用途与操作入口。 */
    public static final String TYPE_PLUGIN = "plugin";
    /** CE 版（社区版）不是本地条目，但它同样有自己的简介页。 */
    public static final String TYPE_CE = "ce";
    /** 兽聊版：与 CE 版同级，独立一页，说明 WNBA 的改编与软件内聊天。 */
    public static final String TYPE_SL = "shouliao";
    /** 官方精简版：主软件自己的轻量包，也有独立一页。 */
    public static final String TYPE_LITE = "lite";
    /** WIFI 共享屏幕在详情页额外展示的两个链接，链接体检也按同一来源统计。 */
    public static final String WIFISCREEN_WEB_URL = "https://4makxfhc47pv4.doubao.link/app/app_17j6zctvdcf";
    public static final String WIFISCREEN_DESKTOP_URL = "https://aka.doubaocdn.com/s/cd0BxBnVc4";

    private Palette p;
    private boolean firstResumeDone;
    private View glassRoot;
    /** 同一页里同一个 URL 可能出现在简介和访问入口两处，统一登记后只探一次。 */
    private final Map<String, List<TextView>> linkViews = new HashMap<String, List<TextView>>();
    private final Set<String> linkStarted = new HashSet<String>();
    private boolean deadNotified;

    /** 下拉刷新：这一页把自己重建一遍，数据重新读。 */
    @Override public void reload() {
        try { recreate(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "DetailActivity"); }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && !Sheet.hasVisible(this)) GlassBlur.reset(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (GlassStyle.on(this)) GlassPageCapture.resumePage(this, glassRoot);
        /* 从系统安装器回来时，插件详情页的状态必须重新查一遍，否则会一直显示“未安装”。 */
        if (!firstResumeDone) {
            firstResumeDone = true;
            return;
        }
        Intent current = getIntent();
        if (current != null && TYPE_PLUGIN.equals(current.getStringExtra(EXTRA_TYPE))) {
            applyTheme();
            p = Palette.of(this);
            LayoutCfg cfg = LayoutCfg.compute(this);
            Ui.setScale(cfg.textScale * LocaleHelper.fontFactor(this));
            android.view.View content = build(cfg, false);
            GlassPages.legibleTree(this, p, content);
            setContentView(content);
        com.clearblue.furrygamehub.ui.GlassLayer.attach(this);
        }
    }

    @Override
    protected void onDestroy() {
        try { typeHandler.removeCallbacksAndMessages(null); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "DetailActivity"); }
        super.onDestroy();
    }

    protected void onPause() {
        GlassPageCapture.setActive(false);
        super.onPause();
    }

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(LocaleHelper.wrap(base));
    }

    /**
     * 简介页的入场方向：普通竖屏手机从右往左滑入；横屏与其他设备状态从下往上滑入。
     */
    static boolean slidesFromBottom(Context c) {
        return slidesFromBottom(LayoutCfg.compute(c));
    }

    static boolean slidesFromBottom(LayoutCfg cfg) {
        return cfg.landscape || cfg.rail || !LayoutCfg.PHONE.equals(cfg.mode);
    }

    /** 对应的入场动画资源。 */
    static int enterAnimFor(Context c) {
        if (GlassStyle.on(c)) return R.anim.detail_enter_glass;
        return enterAnimFor(LayoutCfg.compute(c));
    }

    static int enterAnimFor(LayoutCfg cfg) {
        return slidesFromBottom(cfg) ? R.anim.detail_enter_up : R.anim.detail_enter_right;
    }

    /** 对应的退场动画资源。 */
    static int exitAnimFor(Context c) {
        if (GlassStyle.on(c)) return R.anim.detail_exit_glass;
        return exitAnimFor(LayoutCfg.compute(c));
    }

    static int exitAnimFor(LayoutCfg cfg) {
        return slidesFromBottom(cfg) ? R.anim.detail_exit_down : R.anim.detail_exit_right;
    }

    /** 打开某个条目的简介页：内容按方向滑入，下层列表页的底色与功能同时隐退。 */
    public static void open(Activity from, String type, int index, String title) {
        open(from, type, index, 0L, title);
    }

    /** 带数据库主键的打开方式：应用条目用它，翻页/搜索后也不会打开错条目。 */
    public static void open(Activity from, String type, int index, long id, String title) {
        Intent i = new Intent(from, DetailActivity.class);
        i.putExtra(EXTRA_TYPE, type);
        i.putExtra(EXTRA_INDEX, index);
        i.putExtra(EXTRA_ID, id);
        i.putExtra(EXTRA_TITLE, title);
        from.startActivity(i);
        try {
            if (TYPE_APP.equals(type) || TYPE_AI.equals(type) || TYPE_FURRY.equals(type)
                    || TYPE_PLUGIN.equals(type)) {
                Recent.add(from, title == null ? "" : title, type, index);
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "DetailActivity"); }
        try {
            if (GlassStyle.on(from)) from.overridePendingTransition(0, 0);
            else from.overridePendingTransition(enterAnimFor(from), R.anim.detail_under_out);
        } catch (Throwable ignored) {
            /* 个别 ROM 不支持自定义转场时退回系统默认，不影响跳转 */
        }
    }

    /** 半透明窗口要自己让出系统栏：否则页头会被状态栏压住、底部被导航栏盖住。 */
    private void applySystemBarInsets(final View root) {
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                int top;
                int bottom;
                int left;
                int right;
                if (Build.VERSION.SDK_INT >= 30) {
                    android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
                    top = bars.top;
                    bottom = bars.bottom;
                    left = bars.left;
                    right = bars.right;
                } else {
                    top = insets.getSystemWindowInsetTop();
                    bottom = insets.getSystemWindowInsetBottom();
                    left = insets.getSystemWindowInsetLeft();
                    right = insets.getSystemWindowInsetRight();
                }
                v.setPadding(Math.max(0, left), Math.max(0, top), Math.max(0, right), Math.max(0, bottom));
                return insets;
            }
        });
        root.requestApplyInsets();
    }

    /** 从简介页退回列表：内容按方向退场，下层列表页的底色与功能回归。 */
    private void closeWithBackTransition() {
        if (closing) return;
        if (GlassStyle.on(this) && detailBody != null) {
            closing = true;
            detailBody.animate().alpha(0f).translationY(Ui.dp(this, 10))
                    .scaleX(0.985f).scaleY(0.985f)
                    .setDuration(220).setInterpolator(GlassAnim.ease())
                    .withEndAction(new Runnable() {
                        @Override public void run() {
                            finish();
                            try { overridePendingTransition(0, 0); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "DetailActivity"); }
                        }
                    }).start();
            return;
        }
        finish();
        try {
            overridePendingTransition(R.anim.detail_under_in, exitAnimFor(this));
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "DetailActivity"); }
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        CrashLog.install(getApplicationContext());
        AppLog.init(getApplicationContext());
        Storage.ensureTree(this);

        applyTheme();
        p = Palette.of(this);
        LayoutCfg cfg = LayoutCfg.compute(this);
        Ui.setScale(cfg.textScale * LocaleHelper.fontFactor(this));
        android.view.View content = build(cfg, true);
        GlassPages.legibleTree(this, p, content);
        setContentView(content);
    }

    /** 详情页也要跟着横竖屏走：转屏后重算排版比例与字号，整页重建。 */
    @Override
    public void onConfigurationChanged(Configuration nc) {
        super.onConfigurationChanged(nc);
        applyTheme();
        p = Palette.of(this);
        LayoutCfg cfg = LayoutCfg.compute(this, nc);
        Ui.setScale(cfg.textScale * LocaleHelper.fontFactor(this));
        android.view.View content = build(cfg, false);
        GlassPages.legibleTree(this, p, content);
        setContentView(content);
    }

    private void applyTheme() {
        if (Build.VERSION.SDK_INT >= 26) {
            try { getWindow().setColorMode(ActivityInfo.COLOR_MODE_WIDE_COLOR_GAMUT); }
            catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "DetailActivity"); }
        }
        String t = LocaleHelper.theme(this);
        boolean dark;
        if ("dark".equals(t)) dark = true;
        else if ("light".equals(t)) dark = false;
        else dark = Palette.systemDark(this);
        /* 简介页用半透明窗口：进入时下层列表页能透出来并隐退，不是硬切一整块底色 */
        setTheme(dark ? R.style.Theme_FGH_DetailDark : R.style.Theme_FGH_DetailLight);
    }

    /** 详情页里的每次点击也写进日常日志，页面名用条目名。 */
    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        return super.dispatchTouchEvent(ev);
    }

    private String pageName() {
        String title = getIntent() == null ? null : getIntent().getStringExtra(EXTRA_TITLE);
        return title == null || title.length() == 0 ? getString(R.string.detail_title) : title;
    }

    /** 返回键：有弹窗先关弹窗（链接操作、网页视图等），否则回到列表页。 */
    @Override
    public void onBackPressed() {
        if (com.clearblue.furrygamehub.ui.BackStack.handle(this)) return;
        closeWithBackTransition();
    }

    private View build(LayoutCfg cfg, boolean animateBackdrop) {
        linkViews.clear();
        linkStarted.clear();
        deadNotified = false;
        String type = getIntent().getStringExtra(EXTRA_TYPE);
        int index = getIntent().getIntExtra(EXTRA_INDEX, -1);
        long appId = getIntent().getLongExtra(EXTRA_ID, 0L);
        String title = getIntent().getStringExtra(EXTRA_TITLE);
        /* 应用条目按数据库主键取；老收藏只有名称时按名称回退，两条路都不依赖列表下标。 */
        DataStore.Software resolved = null;
        if (TYPE_APP.equals(type)) {
            AppDb db = DataStore.get(this).db();
            if (appId > 0) resolved = db.byId(appId);
            if (resolved == null && title != null && title.length() > 0) resolved = db.byName(title);
            if (resolved != null) {
                appId = resolved.id;
                index = (int) resolved.id;
            }
        }
        if (TYPE_APP.equals(type)) {
            if (appId > 0) SeenStore.mark(this, type, appId);
        } else if (index >= 0) {
            SeenStore.mark(this, type, index);
        }

        FrameLayout root = new FrameLayout(this);
        if (!com.clearblue.furrygamehub.ui.SpringStyle.paintPaper(this, root)) root.setBackgroundColor(p.bg);
        if (GlassStyle.on(this)) {
            root.addView(new GlassWallpaperView(this, WallpaperStore.resolve(this)), new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            root.addView(new GlassSheenView(this), new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        applySystemBarInsets(root);

        boolean glass = GlassStyle.on(this);
        LinearLayout col = Ui.col(this);
        if (glass) detailBody = col;
        col.setPadding(Ui.dp(this, glass ? 18 : cfg.pad), Ui.dp(this, glass ? 14 : cfg.pad * 0.8f),
                Ui.dp(this, glass ? 18 : cfg.pad), Ui.dp(this, glass ? 18 : cfg.pad));

        LinearLayout head = Ui.row(this);
        if (glass) {
            head.setBackground(GlassStyle.panel(this, 22));
            head.setPadding(Ui.dp(this, 10), Ui.dp(this, 4), Ui.dp(this, 10), Ui.dp(this, 4));
            head.setMinimumHeight(Ui.dp(this, 48));
        } else {
            head.setPadding(0, 0, 0, Ui.dp(this, 2));
        }
        TextView back = Ui.tv(this, "◀", 16, p.primary, true);
        back.setPadding(Ui.dp(this, 2), Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 6));
        Ui.clickable(this, back, p, 10);
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeWithBackTransition();
            }
        });
        head.addView(back);
        TextView crumb = Ui.tv(this, title == null ? getString(R.string.detail_title) : title, 14, p.textSub);
        crumb.setMaxLines(1);
        crumb.setEllipsize(TextUtils.TruncateAt.END);
        head.addView(crumb, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final int detailIndex = index;
        if (detailIndex >= 0 && (TYPE_APP.equals(type) || TYPE_AI.equals(type) || TYPE_FURRY.equals(type))) {
            final String ft = type;
            final String noteTitle = title;
            TextView noteBtn = Ui.tv(this, L10n.tr(DetailActivity.this, "✎ 备注", "✎ 備註", "✎ Note"), 12, p.textSub, true);
            noteBtn.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 2), Ui.dp(this, 6));
            noteBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    NoteStore.Item old = NoteStore.get(DetailActivity.this, ft, detailIndex);
                    LinearLayout b = Sheet.body(DetailActivity.this, p);
                    b.addView(Sheet.title(DetailActivity.this, p, L10n.tr(DetailActivity.this, "个人备注", "個人備註", "Personal note")));
                    b.addView(Sheet.note(DetailActivity.this, p, noteTitle == null ? "" : noteTitle));
                    android.widget.EditText note = new android.widget.EditText(DetailActivity.this);
                    note.setHint(L10n.tr(DetailActivity.this, "备注，可留空", "備註，可留空", "Note (optional)"));
                    note.setMinLines(2);
                    note.setText(old == null ? "" : old.note);
                    for (android.widget.EditText e : new android.widget.EditText[]{note}) {
                        e.setTextSize(13);
                        e.setTextColor(p.text);
                        e.setHintTextColor(p.textSub);
                        e.setBackground(Ui.bg(DetailActivity.this, p.surfaceAlt, 10));
                        e.setPadding(Ui.dp(DetailActivity.this, 12), Ui.dp(DetailActivity.this, 8),
                                Ui.dp(DetailActivity.this, 12), Ui.dp(DetailActivity.this, 8));
                        b.addView(e);
                    }
                    final android.app.Dialog[] holder = new android.app.Dialog[1];
                    LinearLayout save = Sheet.row(DetailActivity.this, p, L10n.tr(DetailActivity.this, "保存", "儲存", "Save"), null, p.primary);
                    save.setOnClickListener(Ui.onceTap(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            NoteStore.save(DetailActivity.this, ft, detailIndex, "", note.getText().toString());
                            android.widget.Toast.makeText(DetailActivity.this, L10n.tr(DetailActivity.this, "已保存备注", "已儲存備註", "Note saved"), android.widget.Toast.LENGTH_SHORT).show();
                            if (holder[0] != null) holder[0].dismiss();
                        }
                    }));
                    b.addView(save);
                    LinearLayout cancel = Sheet.row(DetailActivity.this, p, L10n.tr(DetailActivity.this, "取消", "取消", "Cancel"), null, p.textSub);
                    cancel.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) { if (holder[0] != null) holder[0].dismiss(); }
                    });
                    b.addView(cancel);
                    holder[0] = Sheet.show(DetailActivity.this, p, b);
                }
            });
            head.addView(noteBtn);
            final int fi = index;
            final String fTitle = title;
            final TextView fav = Ui.tv(this, FavStore.isFav(this, ft, fi) ? L10n.tr(DetailActivity.this, "★ 已收藏", "★ 已收藏", "★ Saved") : L10n.tr(DetailActivity.this, "☆ 收藏", "☆ 收藏", "☆ Save"),
                    12, FavStore.isFav(this, ft, fi) ? p.primary : p.textSub, true);
            fav.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 2), Ui.dp(this, 6));
            fav.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    boolean on = FavStore.toggle(DetailActivity.this, ft, fi, fTitle);
                    fav.setText(on ? L10n.tr(DetailActivity.this, "★ 已收藏", "★ 已收藏", "★ Saved") : L10n.tr(DetailActivity.this, "☆ 收藏", "☆ 收藏", "☆ Save"));
                    fav.setTextColor(on ? p.primary : p.textSub);
                }
            });
            head.addView(fav);
            final TextView rec = Ui.tv(this, ProfileStore.hasRec(this, ft, fi)
                            ? L10n.tr(DetailActivity.this, "★ 已推荐", "★ 已推薦", "★ Picked")
                            : L10n.tr(DetailActivity.this, "推荐", "推薦", "Recommend"),
                    12, ProfileStore.hasRec(this, ft, fi) ? p.primary : p.textSub, true);
            rec.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 2), Ui.dp(this, 6));
            rec.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    ProfileEdit.showRecNote(DetailActivity.this, p, ft, fi, fTitle, new Runnable() {
                        @Override public void run() {
                            boolean on = ProfileStore.hasRec(DetailActivity.this, ft, fi);
                            rec.setText(on
                                    ? L10n.tr(DetailActivity.this, "★ 已推荐", "★ 已推薦", "★ Picked")
                                    : L10n.tr(DetailActivity.this, "推荐", "推薦", "Recommend"));
                            rec.setTextColor(on ? p.primary : p.textSub);
                        }
                    });
                }
            });
            head.addView(rec);
            final long cid = appId;
            boolean inAnyList = false;
            try {
                java.util.List<Col.One> cl = Col.visible(this);
                for (int ci = 0; ci < cl.size(); ci++) {
                    if (cl.get(ci).items.contains(String.valueOf(cid))) inAnyList = true;
                }
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "DetailActivity"); }
            TextView colBtn = Ui.tv(this, L10n.tr(DetailActivity.this, "合集", "合集", "Lists"),
                    12, inAnyList ? p.primary : p.textSub, true);
            colBtn.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 2), Ui.dp(this, 6));
            colBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { addToCollection(cid); }
            });
            head.addView(colBtn);
        }

        /* 被多少条公开合集收录：缓存里的先显示，过期了顺手扫一次。 */
        final TextView pubCnt = Ui.tv(this, "", 10.5f, p.textSub);
        pubCnt.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), 0, Ui.dp(this, 6));
        head.addView(pubCnt);
        try {
            com.clearblue.furrygamehub.data.ColPub.countFor(this, String.valueOf(appId),
                    new com.clearblue.furrygamehub.data.ColPub.OnCount() {
                @Override public void done(int n) {
                    if (n <= 0) { pubCnt.setText(""); return; }
                    pubCnt.setText(L10n.tr(DetailActivity.this,
                            "被 " + n + " 个合集收录", "被 " + n + " 個合集收錄", "In " + n + " lists"));
                }
            });
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "DetailActivity"); }
        col.addView(head);
        if (glass) col.addView(Ui.spacer(this, 10));

        BounceScrollView sv = new BounceScrollView(this);
        LinearLayout body = Ui.col(this);
        sv.addView(body, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinePullRefresh refresh = new LinePullRefresh(this, p, sv);
        col.addView(refresh, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        DataStore d = DataStore.get(this);

        root.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        if (TYPE_AI.equals(type)) {
            buildAi(body, d, index);
        } else if (TYPE_FURRY.equals(type)) {
            buildFurry(body, d, index);
        } else if (TYPE_WORK.equals(type)) {
            buildWork(body, d.works, index);
        } else if (TYPE_ACCOUNT.equals(type)) {
            buildWork(body, d.accounts, index);
        } else if (TYPE_PLUGIN.equals(type)) {
            buildPlugin(body, index);
        } else if (TYPE_CE.equals(type)) {
            buildCe(body);
        } else if (TYPE_SL.equals(type)) {
            buildSl(body);
        } else if (TYPE_LITE.equals(type)) {
            buildLite(body);
        } else {
            buildApp(body, resolved);
        }

        if (TYPE_APP.equals(type)) startDetailEnter(body);
        else Fx.appearOnScroll(body, LocaleHelper.animFactor(this));
        if (GlassStyle.on(this)) {
            GlassTouch.installClickableTree(root);
            GlassTouch.installSurfaces(root);
            /* 详情页也要有真实页面层，简介里的玻璃卡才能折射下面的文字和图片。 */
            root.setTag(R.id.tag_glass_page_root, Boolean.TRUE);
            glassRoot = root;
            GlassPageCapture.attach(root);
            GlassPageCapture.resumePage(this, root);
        }
        return root;
    }

    // ---------- 共用组件 ----------

    /** 区块标题：薄荷色竖条 + 文字。 */
    private View section(CharSequence title) {
        LinearLayout r = Ui.row(this);
        r.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 6));
        if (GlassStyle.on(this)) {
            TextView t = Ui.tv(this, title, 11.5f, p.textSub, true);
            t.setLetterSpacing(0.09f);
            r.addView(t);
            return r;
        }
        android.view.View bar = new android.view.View(this);
        bar.setBackground(Ui.bg(this, p.primary, 2));
        r.addView(bar, new LinearLayout.LayoutParams(Ui.dp(this, 3), Ui.dp(this, 16)));
        r.addView(Ui.hspacer(this, 10));
        r.addView(Ui.tv(this, title, 14, p.text, true));
        return r;
    }

    private View linkLine(final String url) {
        return linkLine(url, null, null);
    }

    private View linkLine(final String url, String label) {
        return linkLine(url, label, null);
    }

    /**
     * 详情页里的链接：先按上次结果立刻标红，再在后台补查。
     * 没失效就保持普通颜色；失效就显示成 #网址# 并整条标红。
     */
    private View linkLine(final String url, String label, final View.OnClickListener action) {
        LinearLayout box = Ui.col(this);
        if (label != null && label.length() > 0) {
            TextView l = Ui.tv(this, label, 11.5f, p.textSub);
            l.setPadding(0, 0, 0, Ui.dp(this, 2));
            box.addView(l);
        }
        final TextView t = Ui.tv(this, url, 13, p.primary);
        t.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 8));
        final View.OnClickListener click = action != null ? action : new View.OnClickListener() {
            @Override public void onClick(View v) {
                WebSheet.openExternal(DetailActivity.this, url);
            }
        };
        t.setClickable(true);
        t.setOnClickListener(click);
        box.setClickable(true);
        box.setOnClickListener(click);
        box.addView(t);
        List<TextView> views = linkViews.get(url);
        if (views == null) {
            views = new ArrayList<TextView>();
            linkViews.put(url, views);
        }
        views.add(t);

        if (linkStarted.add(url)) {
            LinkHealth.Target target = new LinkHealth.Target();
            target.title = pageName();
            target.section = L10n.tr(this, "详情页链接", "詳情頁連結", "Detail link");
            target.url = url;
            List<LinkHealth.Target> one = new ArrayList<LinkHealth.Target>();
            one.add(target);
            LinkHealth.quickCheck(this, one, new LinkHealth.PageListener() {
                @Override public void onResult(LinkHealth.Target target, LinkHealth.Result result) {
                    if (isFinishing()) return;
                    if (result != null) {
                        List<TextView> list = linkViews.get(url);
                        if (list != null) for (TextView v : list) {
                            v.setText(LinkHealth.displayUrl(url, result.status));
                            v.setTextColor(linkHealthColor(result.status));
                        }
                        if (LinkHealth.isBad(result.status) && !deadNotified) {
                            deadNotified = true;
                            Toast.makeText(DetailActivity.this, L10n.tr(DetailActivity.this,
                                    "检测到失效链接，已标红", "檢測到失效連結，已標紅",
                                    "A dead link was found and marked red"), Toast.LENGTH_SHORT).show();
                        }
                    }
                }
            });
        }
        return box;
    }

    private int linkHealthColor(String status) {
        if (LinkHealth.DEAD.equals(status)) return 0xFFC62828;
        if (LinkHealth.SUSPECT.equals(status)) return 0xFF2E7D32;
        if (LinkHealth.BLOCKED.equals(status)) return 0xFF558B2F;
        if (LinkHealth.CAPTCHA.equals(status)) return 0xFF7B4FA0;
        if (LinkHealth.RATE.equals(status)) return 0xFFD98200;
        if (LinkHealth.TIMEOUT.equals(status)) return 0xFF3F6FB5;
        if (LinkHealth.CONNECT.equals(status)) return 0xFF5C6B73;
        if (LinkHealth.DNS.equals(status)) return 0xFF6A5ACD;
        if (LinkHealth.TLS.equals(status)) return 0xFF8A4B8A;
        if (LinkHealth.SERVER.equals(status)) return 0xFF5C6B73;
        if (LinkHealth.INVALID.equals(status)) return 0xFF9A4A4A;
        return p.primary;
    }

    private LinearLayout actionRow(CharSequence label, int color, View.OnClickListener listener) {
        LinearLayout r = Sheet.row(this, p, label, null, color);
        r.setOnClickListener(listener);
        return r;
    }

    /** 一个条目有多条链接时先选一条：每条按「平台：地址」列出，用户点哪条就动哪条。 */
    private void addMultiActions(LinearLayout body, final String title,
                                 final java.util.List<DataStore.Link> links) {
        java.util.List<DataStore.Link> valid = new java.util.ArrayList<DataStore.Link>();
        for (DataStore.Link l : links) {
            if (l != null && Pages.isUrl(l.url)) valid.add(l);
        }
        if (valid.isEmpty()) return;
        if (valid.size() == 1) {
            addActions(body, title, valid.get(0).url);
            return;
        }

        body.addView(actionRow(getString(R.string.action_open_in_app), p.primary,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        pickLink(valid, LINK_OPEN_IN_APP);
                    }
                }));
        body.addView(actionRow(getString(R.string.action_open_external), p.text,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        pickLink(valid, LINK_EXTERNAL);
                    }
                }));
        body.addView(actionRow(getString(R.string.action_copy_link), p.text,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        pickLink(valid, LINK_COPY);
                    }
                }));
        body.addView(actionRow(L10n.tr(DetailActivity.this, "复制全部链接", "複製全部連結", "Copy all links"), p.text, new View.OnClickListener() {
            @Override public void onClick(View v) {
                StringBuilder b = new StringBuilder();
                for (DataStore.Link l : valid) {
                    if (b.length() > 0) b.append('\n');
                    b.append(l.label == null || l.label.length() == 0 ? "" : l.label + " ");
                    b.append(l.url);
                }
                Plugins.copyToClipboard(DetailActivity.this, b.toString(), R.string.link_copied);
            }
        }));
        body.addView(actionRow(L10n.tr(DetailActivity.this, "分享这个条目", "分享這個條目", "Share this entry"), p.text, new View.OnClickListener() {
            @Override public void onClick(View v) {
                StringBuilder b = new StringBuilder(title).append('\n');
                for (DataStore.Link l : valid) b.append(l.url).append('\n');
                Intent send = new Intent(Intent.ACTION_SEND);
                send.setType("text/plain");
                send.putExtra(Intent.EXTRA_TEXT, b.toString());
                startActivity(Intent.createChooser(send, L10n.tr(DetailActivity.this, "分享", "分享", "Share")));
            }
        }));
        for (DataStore.Link l : valid) {
            if (isDirectFile(l.url)) {
                body.addView(actionRow(L10n.tr(DetailActivity.this, "下载到下载中心", "下載到下載中心", "Download to Downloads"), p.text, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        pickLink(valid, LINK_DOWNLOAD);
                    }
                }));
                break;
            }
        }
    }

    private static final int LINK_OPEN_IN_APP = 1;
    private static final int LINK_EXTERNAL = 2;
    private static final int LINK_COPY = 3;
    private static final int LINK_DOWNLOAD = 4;

    /** 多条链接时的选择框：自绘列表，不使用系统默认选项弹窗。 */
    private void pickLink(final java.util.List<DataStore.Link> links, final int action) {
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, getString(R.string.pick_link)));
        final Dialog[] holder = new Dialog[1];
        for (int i = 0; i < links.size(); i++) {
            final int index = i;
            DataStore.Link l = links.get(i);
            String text = (l.label == null || l.label.length() == 0)
                    ? shorten(l.url) : (l.label + " · " + shorten(l.url));
            LinearLayout row = Sheet.row(this, p, text, null, p.text);
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (holder[0] != null) holder[0].dismiss();
                    actOnLink(links.get(index).url, action);
                }
            });
            body.addView(row);
        }
        LinearLayout cancel = Sheet.row(this, p, getString(R.string.action_cancel), null, p.textSub);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
            }
        });
        body.addView(cancel);
        holder[0] = Sheet.show(this, p, body);
    }

    private void actOnLink(String url, int action) {
        if (action == LINK_OPEN_IN_APP) WebSheet.showWeb(this, p, url);
        else if (action == LINK_EXTERNAL) WebSheet.openExternal(this, url);
        else if (action == LINK_DOWNLOAD) {
            Downloads.Task t = Downloads.add(this, L10n.tr(DetailActivity.this, "应用下载", "應用下載", "App download"), L10n.tr(DetailActivity.this, "应用直链", "應用直鏈", "direct APK"), url, null);
            if (t != null) Downloads.start(this, t.id);
            Downloads.open(this);
        }
        else WebSheet.copy(this, url);
    }

    /** 访问入口：应用内打开 / 用系统打开 / 复制链接。 */
    private void addActions(LinearLayout body, final String title, final String url) {
        if (!Pages.isUrl(url)) return;
        body.addView(actionRow(getString(R.string.action_open_in_app), p.primary, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                WebSheet.showWeb(DetailActivity.this, p, url);
            }
        }));
        body.addView(actionRow(getString(R.string.action_open_external), p.text, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                WebSheet.openExternal(DetailActivity.this, url);
            }
        }));
        body.addView(actionRow(getString(R.string.action_copy_link), p.text, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                WebSheet.copy(DetailActivity.this, url);
            }
        }));
        if (isDirectFile(url)) {
            body.addView(actionRow(L10n.tr(DetailActivity.this, "下载到下载中心", "下載到下載中心", "Download to Downloads"), p.text, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Downloads.Task t = Downloads.add(DetailActivity.this, title, L10n.tr(DetailActivity.this, "应用下载", "應用下載", "App download"), url, null);
                    if (t != null) Downloads.start(DetailActivity.this, t.id);
                    Downloads.open(DetailActivity.this);
                }
            }));
        }
    }

    private boolean isDirectFile(String url) {
        if (url == null) return false;
        String u = url.toLowerCase(java.util.Locale.ROOT);
        int q = u.indexOf('?');
        if (q >= 0) u = u.substring(0, q);
        return u.endsWith(".apk") || u.endsWith(".apks") || u.endsWith(".xapk");
    }

    private static String shorten(String url) {
        if (url == null) return "";
        return url.length() > 52 ? url.substring(0, 50) + "…" : url;
    }

    // ---------- 应用 ----------

    /** 详情页缓入：整块内容从右侧轻移到位，随后各区块依次出现，简介最后逐字打出。 */
    private void startDetailEnter(final LinearLayout body) {
        final boolean glass = GlassStyle.on(this);
        body.setAlpha(glass ? 0.94f : 0.55f);
        body.setTranslationX(glass ? 0 : Ui.dp(this, 22));
        body.setTranslationY(glass ? Ui.dp(this, 14) : 0);
        body.setScaleX(glass ? 0.985f : 1f);
        body.setScaleY(glass ? 0.985f : 1f);
        body.animate().alpha(1f).translationX(0f).translationY(0f).scaleX(1f).scaleY(1f)
                .setDuration(glass ? 460 : 320)
                .setInterpolator(Fx.ease(this)).start();
        for (int i = 0; i < body.getChildCount(); i++) {
            View v = body.getChildAt(i);
            v.setAlpha(glass ? 0.94f : 0f);
            v.setTranslationY(Ui.dp(this, glass ? 16 : 6));
            v.setScaleX(glass ? 0.99f : 1f);
            v.setScaleY(glass ? 0.99f : 1f);
            v.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
                    .setStartDelay(glass ? 30L + i * 22L : 60L + i * 42L)
                    .setDuration(glass ? 460 : 230)
                    .setInterpolator(glass ? GlassAnim.spring() : Fx.ease(this)).start();
        }
        typeHandler.postDelayed(new Runnable() {
            @Override public void run() { typeIntro(); }
        }, glass ? 520L : 460L);
    }

    /** 打字机只作用于简介，不阻塞其它区块显示。 */
    private void typeIntro() {
        if (introView == null) return;
        final String full = introFull == null ? "" : introFull;
        introView.setText("");
        for (int i = 0; i < full.length(); i++) {
            final int end = i + 1;
            typeHandler.postDelayed(new Runnable() {
                @Override public void run() {
                    if (introView != null && end <= full.length()) introView.setText(full.substring(0, end));
                }
            }, i * 11L);
        }
    }

    private void buildApp(LinearLayout body, DataStore.Software s) {
        if (s == null) {
            /* 编号在本机库里对不上：说清楚原因，别只丢一句「没有链接」让人以为跳错了 */
            LinearLayout miss = Pages.card(this, p);
            miss.addView(Ui.tv(this, L10n.tr(this, "这条不在本机的应用库里",
                    "這條不在本機的應用庫裡", "Not in this phone's library"), 15, p.text, true));
            boolean hasLib = com.clearblue.furrygamehub.data.LibraryPack.present(this);
            TextView why = Ui.tv(this, hasLib
                    ? L10n.tr(this,
                    "编号在这台手机的库里没有对上，可能是库包版本不同，或者库里本来就没有这个应用。可以回应用页按名字搜一下。",
                    "編號在這台手機的庫裡沒有對上，可能是庫包版本不同，或者庫裡本來就沒有這個應用。可以回應用頁按名字搜一下。",
                    "The id does not match this phone's library. The pack may differ, or the app is not in it. "
                            + "Try searching by name on the Apps page.")
                    : L10n.tr(this,
                    "这台手机还没导入应用库，所以条目打不开。导入库包后就能看到完整内容。",
                    "這台手機還沒匯入應用庫，所以條目打不開。匯入庫包後就能看到完整內容。",
                    "The app library is not imported on this phone, so entries cannot open. "
                            + "Import it to see the full page."), 12.5f, p.textSub);
            why.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 6));
            miss.addView(why);
            TextView go = Ui.tv(this, L10n.tr(this, "去导入应用库 ›", "去匯入應用庫 ›", "Import the library ›"),
                    13, p.primary, true);
            go.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 4));
            go.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    try {
                        startActivity(new android.content.Intent(DetailActivity.this,
                                com.clearblue.furrygamehub.page.LibraryImportActivity.class));
                    } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "DetailActivity"); }
                }
            });
            miss.addView(go);
            body.addView(miss);
            body.addView(Ui.spacer(this, 10));
            return;
        }

        // 1. 身份区：大图标 + 名称 + 分类 + 审核/分级两枚图形徽章。
        LinearLayout hero = Pages.card(this, p);
        LinearLayout heroRow = Ui.row(this);
        heroRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        ImageView cover = new ImageView(this);
        Ui.icon(cover, s.iconRes);
        cover.setBackground(Ui.bg(this, p.surfaceAlt, 16));
        View coverSpace = Ui.hspacer(this, 14);
        /* 图标是 20×20 的实拍缩略图；条目本身没有图标时按原样留空，不拿底图冒充。 */
        boolean hasIcon = s.iconRes != null && s.iconRes.length() > 0;
        if (hasIcon) {
            heroRow.addView(cover, new LinearLayout.LayoutParams(Ui.dp(this, 64), Ui.dp(this, 64)));
            heroRow.addView(coverSpace);
        } else {
            // 没有图标就不显示，也不拿默认图占位
            cover.setVisibility(View.GONE);
            coverSpace.setVisibility(View.GONE);
        }
        LinearLayout ht = Ui.col(this);
        ht.addView(Ui.tv(this, s.name, 20, p.text, true));
        ht.addView(Ui.tv(this, Pages.catLabel(this, s.category), 12.5f, p.primary));
        LinearLayout badges = Ui.row(this);
        badges.setPadding(0, Ui.dp(this, 7), 0, 0);
        badges.addView(Pages.tagChip(this, p, s.reviewed ? "audit-reviewed" : "audit-pending",
                s.reviewed ? L10n.tr(this, "已审", "已審", "Reviewed") : L10n.tr(this, "未审", "未審", "Unreviewed"), -1, false, false));
        badges.addView(Ui.hspacer(this, 6));
        String rt = ratingTag(s);
        if (rt.length() > 0) {
            badges.addView(Pages.tagChip(this, p, rt, Pages.tagLabel(this, rt), -1, false, false));
        }
        ht.addView(badges);
        heroRow.addView(ht, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        hero.addView(heroRow);
        body.addView(hero);

        // 2. 分级横幅：用颜色 + 图形把结论说清楚，并把依据摊开，不再只留一个词。
        if (rt.length() > 0) {
            body.addView(Ui.spacer(this, 12));
            body.addView(ratingBanner(s, rt));
            TextView caveat = Ui.tv(this, L10n.tr(this,
                    "分类与分级可能有误，仅供参考；如发现错误，可在「反馈」中提交。",
                    "分類與分級可能有誤，僅供參考；如發現錯誤，可在「回饋」中提交。",
                    "Categories and ratings may be inaccurate and are for reference only. If you find an error, please report it."),
                    11.5f, p.textSub);
            caveat.setPadding(Ui.dp(this, 3), Ui.dp(this, 6), Ui.dp(this, 3), 0);
            body.addView(caveat);
        }

        // 3. 简介优先：每个条目都有自己的简介，详情页第一屏就能看到，不藏在最底部。
        body.addView(Ui.spacer(this, 14));
        body.addView(section(getString(R.string.detail_intro)));
        TextView introTv = Ui.tv(this, nz(s.desc).length() > 0 ? s.desc : getString(R.string.detail_no_intro), 13.5f, p.text);
        introTv.setLineSpacing(Ui.dp(this, 3), 1f);
        introView = introTv;
        introFull = introTv.getText().toString();
        introTv.setText("");
        body.addView(introTv);

        // 4. 标签：按语义分组，全部带图形；不是一串 #文字。
        if (!s.tags.isEmpty()) {
            body.addView(Ui.spacer(this, 14));
            body.addView(section(L10n.tr(this, "标签", "標籤", "Tags")));
            body.addView(tagGroups(s));
        }

        // 4. 基础信息：版本、大小、分类、包名、平台。
        body.addView(Ui.spacer(this, 14));
        LinearLayout info = Pages.card(this, p);
        if (s.version != null && s.version.length() > 0) info.addView(Pages.kv(this, p, getString(R.string.label_version), s.version));
        if (s.size != null && s.size.length() > 0) info.addView(Pages.kv(this, p, getString(R.string.label_size), s.size));
        info.addView(Pages.kv(this, p, getString(R.string.label_category), Pages.catLabel(this, s.category)));
        if (s.pkg.length() > 0) info.addView(Pages.kv(this, p, getString(R.string.label_package), s.pkg));
        /* 本机装了没有、装的是哪版、和库里的版本比谁新：只读系统包管理，不联网。 */
        if (s.pkg.length() > 0) {
            String local = installedVersion(s.pkg);
            if (local != null) {
                String line = L10n.tr(this, "已装 ", "已安裝 ", "Installed ") + local;
                String lib = s.version != null ? s.version.trim() : "";
                if (lib.length() > 0) {
                    int cmp = compareVersion(local, lib);
                    line += cmp < 0
                            ? L10n.tr(this, " · 库内 " + lib + " 更新", " · 庫內 " + lib + " 較新", " · library has " + lib)
                            : (cmp > 0
                            ? L10n.tr(this, " · 本机较新", " · 本機較新", " · local is newer")
                            : L10n.tr(this, " · 与库内一致", " · 與庫內一致", " · same as library"));
                }
                info.addView(Pages.kv(this, p, L10n.tr(this, "本机版本", "本機版本", "Local"), line));
            } else {
                info.addView(Pages.kv(this, p, L10n.tr(this, "本机版本", "本機版本", "Local"),
                        L10n.tr(this, "未安装", "未安裝", "Not installed")));
            }
        }
        if (s.platforms != null && !s.platforms.isEmpty()) {
            StringBuilder pb = new StringBuilder();
            for (String pf : s.platforms) {
                if (pb.length() > 0) pb.append(" / ");
                pb.append(pf);
            }
            info.addView(Pages.kv(this, p, L10n.tr(this, "平台", "平台", "Platforms"), pb.toString()));
        }
        body.addView(info);

        // 6. 分级依据与核查来源（有才显示）。
        if ((s.ratingNote != null && s.ratingNote.length() > 0) || !s.evidence.isEmpty()) {
            body.addView(Ui.spacer(this, 16));
            body.addView(section(L10n.tr(this, "分级依据与来源", "分級依據與來源", "Rating evidence")));
            if (s.ratingNote != null && s.ratingNote.length() > 0) {
                TextView note = Ui.tv(this, s.ratingNote, 13, p.textSub);
                note.setLineSpacing(Ui.dp(this, 3), 1f);
                body.addView(note);
            }
            for (String e : s.evidence) {
                body.addView(linkLine(e));
            }
        }

        // 7. 访问入口。
        body.addView(Ui.spacer(this, 16));
        body.addView(section(getString(R.string.detail_access)));
        java.util.List<DataStore.Link> links = new java.util.ArrayList<DataStore.Link>();
        boolean hasBackup = Pages.isUrl(s.backupLink);
        if (hasBackup && !s.backupLink.equals(s.link)) {
            DataStore.Link backup = new DataStore.Link();
            backup.url = s.backupLink;
            backup.label = s.backupLabel != null && s.backupLabel.length() > 0
                    ? s.backupLabel : L10n.tr(this, "备用链接（可用）", "備用連結（可用）", "Backup link (working)");
            links.add(backup);
        }
        if (s.links != null && !s.links.isEmpty()) {
            for (DataStore.Link l : s.links) {
                if (l != null && Pages.isUrl(l.url) && (!hasBackup || !l.url.equals(s.backupLink))) links.add(l);
            }
        }
        if (Pages.isUrl(s.link) && (!hasBackup || !s.link.equals(s.backupLink))) {
            DataStore.Link one = new DataStore.Link();
            one.url = s.link;
            one.label = hasBackup
                    ? L10n.tr(this, "原链接（迅雷，可能已失效）", "原連結（迅雷，可能已失效）", "Original link (Xunlei, may be dead)")
                    : "";
            links.add(one);
        }
        boolean any = false;
        for (DataStore.Link l : links) {
            if (!Pages.isUrl(l.url)) continue;
            any = true;
            if (l.label != null && l.label.length() > 0) body.addView(Ui.tv(this, l.label, 12, p.textSub));
            body.addView(linkLine(l.url));
        }
        if (!any) body.addView(Ui.tv(this, getString(R.string.no_link), 13, p.textSub));
        else {
            body.addView(Ui.spacer(this, 4));
            if (hasBackup) {
                // 原链接保留在数据与页面上，但操作按钮默认走可用备用链接。
                addActions(body, s.name, s.backupLink);
            } else {
                addMultiActions(body, s.name, links);
            }
        }
    }

    /** 分级横幅：不同等级用不同颜色和图形，避免把「含成人内容」看成「18+」。 */
    private View ratingBanner(DataStore.Software s, String rating) {
        int accent;
        if ("adult".equals(rating)) accent = 0xFFE2556B;
        else if ("adult-contains".equals(rating)) accent = 0xFFE08A3C;
        else if ("adult-optional".equals(rating)) accent = 0xFFC79BFF;
        else if ("adult-low".equals(rating)) accent = 0xFFE0B84C;
        else if ("adult-unknown".equals(rating)) accent = 0xFF8A94A6;
        else accent = 0xFF27C08D;

        LinearLayout banner = Ui.row(this);
        banner.setGravity(android.view.Gravity.CENTER_VERTICAL);
        banner.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        banner.setBackground(GlassStyle.on(this) ? GlassStyle.row(this, p.primary)
                : Ui.bgStroke(this, p.surface, 8, accent, 1));
        TagIconView icon = new TagIconView(this);
        icon.setTag(rating);
        banner.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 30), Ui.dp(this, 30)));
        banner.addView(Ui.hspacer(this, 12));
        LinearLayout text = Ui.col(this);
        text.addView(Ui.tv(this, Pages.tagLabel(this, rating), 15, accent, true));
        String meaning;
        if ("adult".equals(rating)) meaning = L10n.tr(this, "以成人性内容为核心，需要 18+ 年龄确认。", "以成人性內容為核心，需要 18+ 年齡確認。", "Explicit adult content is central; 18+ confirmation required.");
        else if ("adult-contains".equals(rating)) meaning = L10n.tr(this, "存在裸露或性描写，但不是作品核心玩法。", "存在裸露或性描寫，但不是作品核心玩法。", "Contains nudity or sex scenes, but not the core gameplay.");
        else if ("adult-optional".equals(rating)) meaning = L10n.tr(this, "成人内容可以在设置中关闭。", "成人內容可以在設定中關閉。", "Adult content can be disabled in settings.");
        else if ("adult-low".equals(rating)) meaning = L10n.tr(this, "只有个别场景可能触发成人内容。", "只有個別場景可能觸發成人內容。", "Only isolated scenes may contain adult content.");
        else if ("adult-unknown".equals(rating)) meaning = L10n.tr(this, "资料不足，暂不把它当作 18+ 作品。", "資料不足，暫不把它當作 18+ 作品。", "Insufficient evidence; not treated as 18+.");
        else meaning = L10n.tr(this, "未发现成人内容，适合全年龄。", "未發現成人內容，適合全年齡。", "No adult content found; suitable for all ages.");
        text.addView(Ui.tv(this, meaning, 12, p.textSub));
        banner.addView(text, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return banner;
    }

    /** 把标签按「审核/分级/题材/类型/物种/语气/功能/平台/来源」分组，每组一行图形标签。 */
    private View tagGroups(DataStore.Software s) {
        LinearLayout box = Ui.col(this);
        LinkedHashMap<String, java.util.List<String>> groups = new LinkedHashMap<String, java.util.List<String>>();
        for (String t : s.tags) {
            String g = tagGroup(t);
            java.util.List<String> l = groups.get(g);
            if (l == null) { l = new java.util.ArrayList<String>(); groups.put(g, l); }
            l.add(t);
        }
        for (String g : groups.keySet()) {
            TextView title = Ui.tv(this, g, 11.5f, p.textSub, true);
            title.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 3));
            box.addView(title);
            HorizontalScrollView hs = new HorizontalScrollView(this);
            hs.setHorizontalScrollBarEnabled(false);
            LinearLayout row = Ui.row(this);
            for (String t : groups.get(g)) {
                row.addView(Pages.tagChip(this, p, t, Pages.tagLabel(this, t), -1, false, false));
                row.addView(Ui.hspacer(this, 6));
            }
            hs.addView(row);
            box.addView(hs);
        }
        return box;
    }

    /** 详情页标签也按六个总分类归组，和筛选面板一一对应。 */
    private String tagGroup(String t) {
        if (t.startsWith("source-")) return L10n.tr(this, "平台", "平台", "Platform");
        if (t.startsWith("platform-")) return L10n.tr(this, "系统", "系統", "System");
        if (t.startsWith("kind-")) return L10n.tr(this, "内容", "內容", "Content");
        if (t.startsWith("fmt-")) return L10n.tr(this, "形式", "形式", "Form");
        if (t.startsWith("adult") || t.equals("all-ages")) return L10n.tr(this, "成年性内容", "成年性內容", "Adult content");
        if (t.startsWith("ai-")) return L10n.tr(this, "AI 作品", "AI 作品", "AI-made");
        if (t.startsWith("audit-")) return L10n.tr(this, "审核", "審核", "Audit");
        if (t.equals("game") || t.equals("tool") || t.equals("social") || t.equals("resource")
                || t.equals("special") || t.equals("trade") || t.equals("other")) return L10n.tr(this, "应用类型", "應用類型", "App type");
        return L10n.tr(this, "类型", "類型", "Type");
    }

    private String ratingTag(DataStore.Software s) {
        for (String t : s.tags) {
            if ("all-ages".equals(t) || "adult".equals(t) || "adult-contains".equals(t)
                    || "adult-optional".equals(t) || "adult-low".equals(t) || "adult-unknown".equals(t)) return t;
        }
        return "";
    }

    // ---------- AI 站点 ----------

    private void buildAi(LinearLayout body, DataStore d, int index) {
        if (index < 0 || index >= d.aiSites.size()) {
            body.addView(Ui.tv(this, getString(R.string.no_link), 14, p.textSub));
            return;
        }
        DataStore.AiSite s = d.aiSites.get(index);

        LinearLayout hero = Ui.row(this);
        int ic = Ui.drawable(this, s.iconRes);
        if (ic != 0) {
            ImageView iv = new ImageView(this);
            iv.setImageResource(ic);
            hero.addView(iv, new LinearLayout.LayoutParams(Ui.dp(this, 56), Ui.dp(this, 56)));
            hero.addView(Ui.hspacer(this, 14));
        }
        hero.addView(Ui.tv(this, s.name, 21, p.text, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        body.addView(hero);
        body.addView(Ui.spacer(this, 12));

        body.addView(section(getString(R.string.detail_intro)));
        body.addView(Ui.tv(this,
                nz(s.desc).length() > 0 ? s.desc : getString(R.string.detail_no_intro), 14, p.text));
        body.addView(Ui.spacer(this, 12));

        body.addView(section(getString(R.string.detail_access)));
        for (Map.Entry<String, String> e : s.fields.entrySet()) {
            final String label = L10n.fieldLabel(this, e.getKey());
            final String value = e.getValue();
            if (Pages.isUrl(value)) {
                // AI 页的入口链接同样参与检测：失效就红字加 #，# 夹在网址两端。
                body.addView(linkLine(value, label, new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        WebSheet.openSingle(DetailActivity.this, p, label, value);
                    }
                }));
            } else {
                LinearLayout row = Sheet.row(this, p, label, value, p.text);
                row.setClickable(false);
                body.addView(row);
            }
        }
    }

    // ---------- furry 站点 ----------

    private void buildFurry(LinearLayout body, DataStore d, int index) {
        DataStore.FurrySite s;
        if (index >= 0 && index < d.domestic.size()) {
            s = d.domestic.get(index);
        } else {
            int j = index - d.domestic.size();
            if (j < 0 || j >= d.foreign.size()) {
                body.addView(Ui.tv(this, getString(R.string.furry_empty), 14, p.textSub));
                return;
            }
            s = d.foreign.get(j);
        }

        body.addView(Ui.tv(this, s.name, 22, p.text, true));
        body.addView(Ui.spacer(this, 12));

        body.addView(section(getString(R.string.detail_intro)));
        body.addView(Ui.tv(this,
                nz(s.desc).length() > 0 ? s.desc : getString(R.string.detail_no_intro), 14, p.text));
        body.addView(Ui.spacer(this, 12));

        if (s.en.length() > 0) {
            body.addView(section(getString(R.string.detail_desc_en)));
            body.addView(Ui.tv(this, s.en, 13.5f, p.textSub));
            body.addView(Ui.spacer(this, 12));
        }

        body.addView(section(getString(R.string.detail_access)));
        if (Pages.isUrl(s.link)) {
            body.addView(linkLine(s.link));
            addActions(body, s.name, s.link);
        } else {
            body.addView(Ui.tv(this, getString(R.string.no_link), 13, p.textSub));
        }
    }

    // ---------- CE 版（社区版） ----------

    /** CE 版单独一页：只说明它是什么、数据放在哪，以及访问入口，不混进本地条目索引。 */
    private void buildCe(LinearLayout body) {
        LinearLayout hero = Ui.row(this);
        hero.setGravity(android.view.Gravity.CENTER_VERTICAL);

        TextView badge = Ui.tv(this, "CE", 20, p.onPrimary, true);
        badge.setGravity(android.view.Gravity.CENTER);
        badge.setBackground(Ui.bg(this, p.primary, 14));
        hero.addView(badge, new LinearLayout.LayoutParams(Ui.dp(this, 58), Ui.dp(this, 58)));
        hero.addView(Ui.hspacer(this, 14));

        LinearLayout titles = Ui.col(this);
        titles.addView(Ui.tv(this, CeInfo.title(this), 22, p.text, true));
        TextView tag = Ui.tv(this, L10n.tr(this, "社区版 · 由 Furrime（QQ：3369205186）制作", "社群版 · 由 Furrime（QQ：3369205186）製作", "Community edition · by Furrime (QQ: 3369205186)"),
                13, p.primary, true);
        tag.setPadding(0, Ui.dp(this, 4), 0, 0);
        titles.addView(tag);
        hero.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        body.addView(hero);
        body.addView(Ui.spacer(this, 14));

        body.addView(section(L10n.tr(this, "简介", "簡介", "Introduction")));
        TextView intro = Ui.tv(this, CeInfo.intro(this), 14, p.text);
        intro.setLineSpacing(Ui.dp(this, 4), 1f);
        body.addView(intro);
        body.addView(Ui.spacer(this, 12));

        body.addView(section(L10n.tr(this, "数据库与插件", "資料庫與外掛", "Database and plugins")));
        TextView data = Ui.tv(this, CeInfo.dataNote(this), 14, p.text);
        data.setLineSpacing(Ui.dp(this, 4), 1f);
        body.addView(data);
        body.addView(Ui.spacer(this, 12));

        body.addView(section(L10n.tr(this, "访问入口", "存取入口", "Access")));
        body.addView(linkLine(CeInfo.URL));
        addActions(body, CeInfo.title(this), CeInfo.URL);

        body.addView(Ui.spacer(this, 14));
        body.addView(section(L10n.tr(this, "CE 精简版", "CE 精簡版", "CE Lite")));
        TextView liteNote = Ui.tv(this, L10n.tr(this,
                "CE 服务器的轻量安装包，直接下载 APK，不经过本地索引。",
                "CE 伺服器的輕量安裝包，直接下載 APK，不經過本機索引。",
                "A light APK from the CE server, downloaded directly without the local index."),
                13.5f, p.textSub);
        liteNote.setLineSpacing(Ui.dp(this, 4), 1f);
        body.addView(liteNote);
        body.addView(Ui.spacer(this, 6));
        body.addView(linkLine(CeInfo.LITE_APK_URL));
        body.addView(actionRow(L10n.tr(this, "下载到下载中心", "下載到下載中心", "Download to Downloads"), p.primary,
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        Downloads.Task t = Downloads.add(DetailActivity.this,
                                L10n.tr(DetailActivity.this, "CE 精简版", "CE 精簡版", "CE Lite"),
                                L10n.tr(DetailActivity.this, "应用下载", "應用下載", "App download"),
                                CeInfo.LITE_APK_URL, null);
                        if (t != null) Downloads.start(DetailActivity.this, t.id);
                        Downloads.open(DetailActivity.this);
                    }
                }));
        body.addView(actionRow(L10n.tr(this, "用系统浏览器打开", "用系統瀏覽器開啟", "Open in system browser"), p.text,
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        WebSheet.openExternal(DetailActivity.this, CeInfo.LITE_APK_URL);
                    }
                }));
    }



    /**
     * 兽聊版详情页：与 CE 版同一套页面机制、同样的入场与玻璃层，
     * 内容换成 WNBA 的改编说明、软件内聊天与自己的下载页入口。
     */
    private void buildSl(LinearLayout body) {
        Editions.Item it = Editions.shouliao(this);

        LinearLayout hero = Ui.row(this);
        hero.setGravity(android.view.Gravity.CENTER_VERTICAL);
        TextView badge = Ui.tv(this, it.badge, 20, p.onPrimary, true);
        badge.setGravity(android.view.Gravity.CENTER);
        badge.setBackground(Ui.bg(this, p.primary, 14));
        hero.addView(badge, new LinearLayout.LayoutParams(Ui.dp(this, 58), Ui.dp(this, 58)));
        hero.addView(Ui.hspacer(this, 14));

        LinearLayout titles = Ui.col(this);
        titles.addView(Ui.tv(this, it.name, 22, p.text, true));
        TextView tag = Ui.tv(this, L10n.tr(this, "兽聊改版 · 由 WNBA（QQ：2517247016）改编制作",
                "獸聊改版 · 由 WNBA（QQ：2517247016）改編製作",
                "Shouliao edition · adapted by WNBA (QQ: 2517247016)"), 13, p.primary, true);
        tag.setPadding(0, Ui.dp(this, 4), 0, 0);
        titles.addView(tag);
        hero.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        body.addView(hero);
        body.addView(Ui.spacer(this, 14));

        body.addView(section(L10n.tr(this, "简介", "簡介", "Introduction")));
        TextView intro = Ui.tv(this, L10n.tr(this,
                "兽聊版以官方主软件为基础改编，由 WNBA 独立制作与维护；它和 CE 版是两个并列的改版，不是改版的改版。开发过程中它与主软件作者共享了部分技术，但日常改动仍随兽聊自己的节奏发，和主软件不是同一个发布者。",
                "獸聊版以官方主軟體為基礎改編，由 WNBA 獨立製作與維護；它和 CE 版是兩個並列的改版，不是改版的改版。開發過程中它與主軟體作者共享了部分技術，但日常改動仍隨獸聊自己的節奏發，和主軟體不是同一個發布者。",
                "The Shouliao edition is adapted from the official main app and maintained independently by WNBA. It sits alongside the CE edition as a separate remix, not a remix of a remix. Part of its technology is shared with the main app's author during development, yet it still ships on its own schedule and is not published by the main app's author."),
                14, p.text);
        intro.setLineSpacing(Ui.dp(this, 4), 1f);
        body.addView(intro);
        body.addView(Ui.spacer(this, 12));

        body.addView(section(L10n.tr(this, "独立功能：软件内聊天", "獨立功能：軟體內聊天", "Its own feature: in-app chat")));
        TextView chat = Ui.tv(this, L10n.tr(this,
                "兽聊版在主软件的基础上单独增加了一项功能：可以在软件内直接进入聊天，不必再跳去外部群或网页。聊天入口、账号、消息和内容都由兽聊版自己提供与维护，主软件不接入、不保存任何聊天数据。",
                "獸聊版在主軟體的基礎上單獨增加了一項功能：可以在軟體內直接進入聊天，不必再跳去外部群或網頁。聊天入口、帳號、訊息和內容都由獸聊版自己提供與維護，主軟體不接入、不儲存任何聊天資料。",
                "On top of the main app, the Shouliao edition adds one feature of its own: chat inside the app, without jumping to an external group or web page. The chat entry, accounts, messages and content are provided and maintained by the Shouliao edition; the main app neither connects to it nor stores any chat data."),
                14, p.text);
        chat.setLineSpacing(Ui.dp(this, 4), 1f);
        body.addView(chat);
        body.addView(Ui.spacer(this, 12));

        body.addView(section(L10n.tr(this, "与主软件的关系", "與主軟體的關係", "Relation to the main app")));
        TextView rel = Ui.tv(this, L10n.tr(this,
                "兽聊版不是 ClearBlue 发布的官方版本。主软件只在主页和关于页提供入口与本页说明，不托管它的安装包、不代收费用，也不对它的稳定性、聊天内容或合法性作担保；遇到问题请找兽聊版作者 WNBA。",
                "獸聊版不是 ClearBlue 釋出的官方版本。主軟體只在主頁和關於頁提供入口與本頁說明，不託管它的安裝包、不代收費用，也不對它的穩定性、聊天內容或合法性作擔保；遇到問題請找獸聊版作者 WNBA。",
                "The Shouliao edition is not an official build from ClearBlue. The main app only provides the entry and this description on the home and About pages; it does not host the package, collect fees, or vouch for its stability, chat content or legality. For issues, contact the Shouliao author WNBA."),
                14, p.text);
        rel.setLineSpacing(Ui.dp(this, 4), 1f);
        body.addView(rel);
        body.addView(Ui.spacer(this, 12));

        body.addView(section(L10n.tr(this, "访问入口", "存取入口", "Access")));
        body.addView(linkLine(it.url));
        addActions(body, it.name, it.url);
        body.addView(Ui.spacer(this, 14));
        body.addView(section(L10n.tr(this, "作者", "作者", "Author")));
        body.addView(Ui.tv(this, "WNBA · QQ：" + Editions.WNBA_QQ, 14, p.textSub));
    }

    /** 官方精简版详情页：主软件自己的轻量包，同样有独立一页。 */
    private void buildLite(LinearLayout body) {
        LinearLayout hero = Ui.row(this);
        hero.setGravity(android.view.Gravity.CENTER_VERTICAL);
        TextView badge = Ui.tv(this, L10n.tr(this, "精简", "精簡", "Lite"), 15, p.onPrimary, true);
        badge.setGravity(android.view.Gravity.CENTER);
        badge.setBackground(Ui.bg(this, p.primary, 14));
        hero.addView(badge, new LinearLayout.LayoutParams(Ui.dp(this, 58), Ui.dp(this, 58)));
        hero.addView(Ui.hspacer(this, 14));

        LinearLayout titles = Ui.col(this);
        titles.addView(Ui.tv(this, CeInfo.liteTitle(this), 22, p.text, true));
        TextView tag = Ui.tv(this, CeInfo.liteTag(this), 13, p.primary, true);
        tag.setPadding(0, Ui.dp(this, 4), 0, 0);
        titles.addView(tag);
        hero.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        body.addView(hero);
        body.addView(Ui.spacer(this, 14));

        body.addView(section(L10n.tr(this, "简介", "簡介", "Introduction")));
        TextView intro = Ui.tv(this, CeInfo.liteIntro(this), 14, p.text);
        intro.setLineSpacing(Ui.dp(this, 4), 1f);
        body.addView(intro);
        body.addView(Ui.spacer(this, 12));

        body.addView(section(L10n.tr(this, "下载说明", "下載說明", "Download notes")));
        TextView note = Ui.tv(this, CeInfo.liteNote(this), 14, p.text);
        note.setLineSpacing(Ui.dp(this, 4), 1f);
        body.addView(note);
        body.addView(Ui.spacer(this, 12));

        body.addView(section(L10n.tr(this, "下载入口", "下載入口", "Download")));
        body.addView(linkLine(CeInfo.MAIN_LITE_URL));
        body.addView(actionRow(L10n.tr(this, "打开下载页", "開啟下載頁", "Open download page"), p.primary,
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        WebSheet.showWebWithPassword(DetailActivity.this, p, CeInfo.liteTitle(DetailActivity.this),
                                CeInfo.MAIN_LITE_URL, CeInfo.MAIN_LITE_PASSWORD);
                    }
                }));
        body.addView(actionRow(getString(R.string.action_open_external), p.text, new View.OnClickListener() {
            @Override public void onClick(View v) {
                WebSheet.openExternal(DetailActivity.this, CeInfo.MAIN_LITE_URL);
            }
        }));
        if (CeInfo.MAIN_LITE_PASSWORD.length() > 0) {
            body.addView(actionRow(getString(R.string.action_copy_link), p.text, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    WebSheet.copy(DetailActivity.this, CeInfo.MAIN_LITE_PASSWORD);
                }
            }));
        }
    }

    // ---------- 作品 / 官方账号 ----------

    private void buildWork(LinearLayout body, List<DataStore.Work> list, int index) {
        if (index < 0 || index >= list.size()) {
            body.addView(Ui.tv(this, getString(R.string.no_link), 14, p.textSub));
            return;
        }
        final DataStore.Work w = list.get(index);

        body.addView(Ui.tv(this, w.name, 21, p.text, true));
        body.addView(Ui.spacer(this, 12));

        if (w.desc.length() > 0) {
            body.addView(section(getString(R.string.detail_intro)));
            body.addView(Ui.tv(this, w.desc, 14, p.text));
            body.addView(Ui.spacer(this, 12));
        }

        body.addView(section(getString(R.string.detail_access)));
        LinkedHashMap<String, String> links = linkMap(w);
        if (links.isEmpty()) {
            body.addView(Ui.tv(this, getString(R.string.no_link), 13, p.textSub));
            return;
        }
        for (final Map.Entry<String, String> e : links.entrySet()) {
            body.addView(linkLine(e.getValue(), shorten(e.getKey()), new View.OnClickListener() {
                @Override public void onClick(View v) {
                    WebSheet.openSingle(DetailActivity.this, p, w.name, e.getValue());
                }
            }));
        }
        addActions(body, w.name, links.values().iterator().next());
    }

    // ---------- 附属插件 ----------

    /**
     * 插件详情页：用与其它条目完全相同的页面机制呈现（独立页面实例、滑入式转场、系统栏让位），
     * 内容是插件的用途说明与全部操作入口（打开 / 获取安装 / 卸载 / 安装包目录）。
     */
    private void buildPlugin(LinearLayout body, int index) {
        final PluginWare.Item ware = PluginWare.at(index);

        LinearLayout hero = Ui.row(this);
        ImageView iv = new ImageView(this);
        iv.setImageResource(ware.iconRes);
        hero.addView(iv, new LinearLayout.LayoutParams(Ui.dp(this, 64), Ui.dp(this, 64)));
        hero.addView(Ui.hspacer(this, 14));
        LinearLayout ht = Ui.col(this);
        ht.addView(Ui.tv(this, ware.name(this), 22, p.text, true));
        ht.addView(Ui.tv(this, getString(R.string.plugin_kind), 13, p.primary));
        hero.addView(ht, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        body.addView(hero);
        body.addView(Ui.spacer(this, 14));

        LinearLayout info = Pages.card(this, p);
        info.addView(Pages.kv(this, p, getString(R.string.label_category), getString(R.string.plugin_kind)));
        PackageInfo pi = ware.info(this);
        String version = (pi != null && pi.versionName != null)
                ? pi.versionName
                : L10n.tr(DetailActivity.this, "最新 " + ware.latestName,
                        "最新 " + ware.latestName, "Latest " + ware.latestName);
        info.addView(Pages.kv(this, p, getString(R.string.label_version), version));
        info.addView(Pages.kv(this, p, getString(R.string.label_package), ware.pkgForDevice()));
        info.addView(Pages.kv(this, p, getString(R.string.plugin_state_label),
                ware.isInstalled(this)
                        ? getString(R.string.plugin_installed)
                        : (ware.hasDownloaded(this) ? L10n.tr(DetailActivity.this, "已下载 · 待安装", "已下載 · 待安裝", "Downloaded · ready")
                        : getString(R.string.plugin_not_installed))));
        body.addView(info);
        body.addView(Ui.spacer(this, 14));

        body.addView(section(getString(R.string.detail_intro)));
        body.addView(Ui.tv(this, getString(ware.descLongRes), 14, p.text));
        body.addView(Ui.spacer(this, 12));

        body.addView(section(getString(R.string.plugin_features)));
        String[] features = getString(ware.featuresRes).split("\n");
        for (int i = 0; i < features.length; i++) {
            String f = features[i].trim();
            if (f.length() == 0) continue;
            TextView t = Ui.tv(this, "· " + f, 13.5f, p.text);
            t.setPadding(0, Ui.dp(this, 4), 0, 0);
            body.addView(t);
        }
        body.addView(Ui.spacer(this, 12));

        body.addView(section(getString(R.string.detail_access)));
        if ("wifiscreen".equals(ware.key)) {
            /* WIFI 共享屏幕专属入口：网页端、电脑端和备用安装包。 */
            body.addView(actionRow(L10n.tr(DetailActivity.this, "打开网页端", "開啟網頁端", "Open web viewer"), p.primary, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    WebSheet.showWeb(DetailActivity.this, p, WIFISCREEN_WEB_URL);
                }
            }));
            body.addView(actionRow(L10n.tr(DetailActivity.this, "网络诊断 / 同网段预检", "網路診斷 / 同網段預檢", "Network check / same-LAN test"), p.text, new View.OnClickListener() {
                @Override public void onClick(View v) { Maintenance.network(DetailActivity.this, p); }
            }));
            body.addView(actionRow(L10n.tr(DetailActivity.this, "下载电脑端 1.5.0004（Windows，免密码）", "下載電腦端 1.5.0004（Windows，免密碼）", "Download desktop 1.5.0004 (Windows, no password)"), p.text, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    WebSheet.showWeb(DetailActivity.this, p, WIFISCREEN_DESKTOP_URL);
                }
            }));
        }
        body.addView(actionRow(L10n.tr(DetailActivity.this, "安装向导（安装 → 权限 → 自检 → 打开）", "安裝精靈（安裝 → 權限 → 自檢 → 開啟）", "Setup guide (install → permissions → check → open)"), p.primary, new View.OnClickListener() {
            @Override public void onClick(View v) { Maintenance.wizard(DetailActivity.this, p, ware); }
        }));
        body.addView(actionRow(L10n.tr(DetailActivity.this, "自检与修复", "自檢與修復", "Self-check and repair"), p.primary, new View.OnClickListener() {
            @Override public void onClick(View v) {
                PluginDoctor.show(DetailActivity.this, p, ware);
            }
        }));
        /* 始终显示的「点击打开应用」入口：装了就打开，没下载/没装就提示下载。 */
        body.addView(actionRow(getString(R.string.action_open_plugin), p.primary, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (ware.isInstalled(DetailActivity.this)) {
                    AppLog.add("PLUGIN", "打开 " + ware.pkgForDevice());
                    if (!ware.open(DetailActivity.this)) {
                        Toast.makeText(DetailActivity.this, R.string.plugin_open_failed,
                                Toast.LENGTH_LONG).show();
                    }
                    return;
                }
                showPluginDownloadPrompt(ware);
            }
        }));
        if (ware.isInstalled(this)) {
            body.addView(actionRow(getString(R.string.action_uninstall_plugin), p.text, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (!ware.uninstall(DetailActivity.this)) {
                        Toast.makeText(DetailActivity.this, R.string.plugin_uninstall_failed,
                                Toast.LENGTH_LONG).show();
                    }
                }
            }));
        } else {
            body.addView(actionRow(getString(R.string.action_get_plugin), p.text, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showPluginDownloadPrompt(ware);
                }
            }));
        }
        body.addView(actionRow(getString(R.string.action_plugin_apk_dir), p.text, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Plugins.copyToClipboard(DetailActivity.this,
                        Storage.appDir(DetailActivity.this).getAbsolutePath()
                                + "/" + PluginInstaller.APK_DIR,
                        R.string.plugin_apk_dir_copied);
            }
        }));
        body.addView(actionRow(getString(R.string.plugin_terms_entry), p.text, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Legal.showPluginTerms(DetailActivity.this, p, ware.key);
            }
        }));
        body.addView(actionRow(getString(R.string.plugins_perms_one), p.text, new View.OnClickListener() {
            @Override
            public void onClick(View v) { showPluginPermissions(ware); }
        }));
        body.addView(actionRow(getString(R.string.plugin_check_update), p.text, new View.OnClickListener() {
            @Override
            public void onClick(View v) { checkPluginUpdate(ware); }
        }));
    }

    /** 插件详情页里的权限清单；不再把“权限 / 检测更新”按钮摊在插件列表外面。 */
    private void showPluginPermissions(PluginWare.Item ware) {
        PackageInfo pi = ware.info(this);
        StringBuilder sb = new StringBuilder();
        if (pi == null || pi.requestedPermissions == null || pi.requestedPermissions.length == 0) {
            sb.append(L10n.tr(DetailActivity.this, "当前没有读到这个插件的权限清单；可能还没安装。", "目前沒有讀到這個外掛的權限清單；可能還沒安裝。", "No permission list was read; the plugin may not be installed."));
        } else {
            for (String perm : pi.requestedPermissions) {
                sb.append("· ").append(perm.replace("android.permission.", "")).append("\n");
            }
        }
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, ware.name(this) + L10n.tr(DetailActivity.this, " · 权限", " · 權限", " · permissions")));
        body.addView(Sheet.note(this, p, sb.toString()));
        LinearLayout close = Sheet.row(this, p, getString(R.string.action_close), null, p.textSub);
        final Dialog[] holder = new Dialog[1];
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (holder[0] != null) holder[0].dismiss(); }
        });
        body.addView(close);
        holder[0] = Sheet.show(this, p, body);
    }

    private void checkPluginUpdate(final PluginWare.Item ware) {
        PackageInfo pi = ware.info(this);
        String installed = (pi != null && pi.versionName != null)
                ? pi.versionName : getString(R.string.label_unknown);
        LinearLayout body = Sheet.body(this, p);
        if (pi == null || pi.versionCode < ware.latestCode) {
            body.addView(Sheet.title(this, p, getString(R.string.plugin_update_new_title)));
            body.addView(Sheet.note(this, p, getString(R.string.plugin_update_new_body,
                    installed, ware.latestName)));
            final Dialog[] holder = new Dialog[1];
            LinearLayout yes = Sheet.row(this, p, getString(R.string.plugin_download_yes), null, p.primary);
            yes.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (holder[0] != null) holder[0].dismiss();
                    ware.downloadThenInstall(DetailActivity.this);
                }
            });
            body.addView(yes);
            LinearLayout no = Sheet.row(this, p, getString(R.string.action_cancel), null, p.textSub);
            no.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { if (holder[0] != null) holder[0].dismiss(); }
            });
            body.addView(no);
            holder[0] = Sheet.show(this, p, body);
        } else {
            boolean newer = pi != null && pi.versionCode > ware.latestCode;
            body.addView(Sheet.title(this, p, newer ? L10n.tr(DetailActivity.this, "已安装更新版本", "已安裝更新版本", "A newer version is installed") : L10n.tr(DetailActivity.this, "当前已是最新版", "目前已是最新版", "Already up to date")));
            body.addView(Sheet.note(this, p, newer
                    ? L10n.tr(DetailActivity.this, "已安装 ", "已安裝 ", "Installed ") + installed + L10n.tr(DetailActivity.this, "，比主软件记录的 ", "，比主軟體記錄的 ", ", newer than the main app's ") + ware.latestName
                    + L10n.tr(DetailActivity.this, " 还新；不用再更新。", " 還新；不用再更新。", "; no update needed.")
                    : L10n.tr(DetailActivity.this, "已安装 ", "已安裝 ", "Installed ") + installed + L10n.tr(DetailActivity.this, "，主软件记录的最新版也是 ", "，主軟體記錄的最新版也是 ", "; the version known to the main app is ")
                    + ware.latestName + L10n.tr(DetailActivity.this, "。没有服务器，只能检测主软件打包时认识的版本。", "。沒有伺服器，只能偵測主軟體打包時認識的版本。", ". There is no server; only the version recorded at build time can be checked.")));
            LinearLayout close = Sheet.row(this, p, getString(R.string.action_close), null, p.textSub);
            final Dialog[] holder = new Dialog[1];
            close.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { if (holder[0] != null) holder[0].dismiss(); }
            });
            body.addView(close);
            holder[0] = Sheet.show(this, p, body);
        }
    }

    /** 还没下载/安装时点了打开：提示先下载，确认后立即下载并直接唤起系统安装界面。 */
    private void showPluginDownloadPrompt(final PluginWare.Item ware) {
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, getString(R.string.plugin_download_title)));
        body.addView(Sheet.note(this, p, getString(R.string.plugin_download_message)));

        final Dialog[] holder = new Dialog[1];
        LinearLayout yes = Sheet.row(this, p, getString(R.string.plugin_download_yes), null, p.primary);
        yes.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
                ware.downloadThenInstall(DetailActivity.this);
            }
        });
        body.addView(yes);
        LinearLayout no = Sheet.row(this, p, getString(R.string.action_cancel), null, p.textSub);
        no.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
            }
        });
        body.addView(no);
        holder[0] = Sheet.show(this, p, body);
    }

    private LinkedHashMap<String, String> linkMap(DataStore.Work w) {
        LinkedHashMap<String, String> map = new LinkedHashMap<String, String>();
        if (Pages.isUrl(w.link)) map.put(w.link, w.link);
        for (String u : w.links) if (Pages.isUrl(u)) map.put(u, u);
        return map;
    }

    /** 读本机已装版本；没装或没有包名返回 null。 */
    private String installedVersion(String pkg) {
        try {
            android.content.pm.PackageInfo pi = getPackageManager().getPackageInfo(pkg, 0);
            return pi.versionName;
        } catch (Throwable t) {
            return null;
        }
    }

    /** 逐段比版本号，纯数字段按数字比，其它按字符串比；返回 -1/0/1。 */
    private static int compareVersion(String a, String b) {
        if (a == null) return -1;
        if (b == null) return 1;
        String[] x = a.split("[^0-9A-Za-z]+");
        String[] y = b.split("[^0-9A-Za-z]+");
        int n = Math.max(x.length, y.length);
        for (int i = 0; i < n; i++) {
            String p = i < x.length ? x[i] : "0";
            String q = i < y.length ? y[i] : "0";
            if (p.equals(q)) continue;
            try {
                long pv = Long.parseLong(p), qv = Long.parseLong(q);
                return pv < qv ? -1 : 1;
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "DetailActivity"); }
            return p.compareTo(q) < 0 ? -1 : 1;
        }
        return 0;
    }

    /** 库里的空字段是 NULL，任何字符串判断先过这里，避免 .length() 撞 null。 */
    private static String nz(String v) { return v == null ? "" : v; }

    /** 把当前条目加进某条合集，或者顺手新建一条。 */
    private void addToCollection(final long id) {
        final String key = String.valueOf(id);
        final int[] holder = new int[]{0};
        final LinearLayout box = Sheet.body(this, p);
        box.addView(Sheet.title(this, p, L10n.tr(this, "加入合集", "加入合集", "Add to a list")));
        box.addView(Sheet.note(this, p, L10n.tr(this,
                "点一下加进去，再点一下拿出来；这里不联网。收起来的合集不会出现在这个列表里，到「我的合集」里点开就能重新显示。",
                "點一下加進去，再點一下拿出來；這裡不連網。收起來的合集不會出現在這個列表裡，到「我的合集」裡點開就能重新顯示。",
                "Tap to add, tap again to remove. Nothing is uploaded here. Hidden lists do not appear; unhide them in My collections.")));
        java.util.List<Col.One> all = Col.visible(this);
        if (all.isEmpty()) {
            box.addView(Sheet.row(this, p, L10n.tr(this, "还没有合集，先建一条",
                    "還沒有合集，先建一條", "No lists yet"), null, p.textSub));
        }
        for (int i = 0; i < all.size(); i++) {
            final Col.One o = all.get(i);
            final boolean has = o.items.contains(key);
            LinearLayout r = Sheet.row(this, p, o.name + (has ? "  ✓" : ""),
                    o.items.size() + L10n.tr(this, " 条", " 條", " items"), has ? p.primary : p.text);
            r.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Col.toggleItem(DetailActivity.this, o.uid, key);
                    holder[0] = 1;
                    Sheet.dismissTop(DetailActivity.this);
                    Toast.makeText(DetailActivity.this, has
                            ? L10n.tr(DetailActivity.this, "已从合集移出", "已從合集移出", "Removed")
                            : L10n.tr(DetailActivity.this, "已加入合集", "已加入合集", "Added"),
                            Toast.LENGTH_SHORT).show();
                }
            });
            box.addView(r);
        }
        final android.widget.EditText nm = new android.widget.EditText(this);
        nm.setHint(L10n.tr(this, "新合集名字", "新合集名字", "New list name"));
        nm.setTextSize(13);
        nm.setTextColor(p.text);
        nm.setHintTextColor(p.textSub);
        box.addView(nm);
        LinearLayout mk = Sheet.row(this, p, L10n.tr(this, "新建并加入", "新建並加入", "Create and add"),
                null, p.primary);
        mk.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String n = nm.getText() == null ? "" : nm.getText().toString().trim();
                if (n.length() == 0) n = L10n.tr(DetailActivity.this, "未命名", "未命名", "Untitled");
                Col.One o = Col.create(DetailActivity.this, n, "", false);
                Col.toggleItem(DetailActivity.this, o.uid, key);
                Sheet.dismissTop(DetailActivity.this);
                Toast.makeText(DetailActivity.this,
                        L10n.tr(DetailActivity.this, "已加入新合集", "已加入新合集", "Added to the new list"),
                        Toast.LENGTH_SHORT).show();
            }
        });
        box.addView(mk);
        LinearLayout more = Sheet.row(this, p, L10n.tr(this, "管理我的合集", "管理我的合集", "Manage my lists"),
                null, p.text);
        more.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Sheet.dismissTop(DetailActivity.this);
                ColActivity.open(DetailActivity.this);
            }
        });
        box.addView(more);
        LinearLayout close = Sheet.row(this, p, L10n.tr(this, "关闭", "關閉", "Close"), null, p.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Sheet.dismissTop(DetailActivity.this); }
        });
        box.addView(close);
        Sheet.show(this, p, box);
    }
}