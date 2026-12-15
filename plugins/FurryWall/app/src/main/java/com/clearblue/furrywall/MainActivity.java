package com.clearblue.furrywall;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Space;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** 插件主界面：发现 / 收藏 / 设置。薄荷风格唯一，不提供风格切换。 */
public class MainActivity extends Activity {
    private final Handler ui = new Handler(Looper.getMainLooper());
    private FrameLayout root;
    private FrameLayout pageHost;
    private LinearLayout topBar;
    private LinearLayout bottomBar;
    private View discoverPage, favoritesPage, settingsPage;
    private GridLayout discoverGrid, favoritesGrid;
    private TextView discoverStatus, sourceButton, emptyDiscover;
    private EditText search, pageInput;
    private ScrollView discoverScroll;
    private TextView pageLabel, prevPage, nextPage, pageGo, searchClear;
    private LinearLayout categoryChips;
    private final List<LinearLayout> categoryChipViews = new ArrayList<LinearLayout>();
    private LinearLayout modeRow;
    private TextView modeStaticTab, modeDynamicTab;
    private TextView heroTitle, heroSub;
    private boolean dynamicMode = false;
    private String staticCategory = "anime";
    private String dynamicCategory = "dynamic";
    private String category = "anime";
    private String query = "";
    private int page = 1;
    private boolean loading = false;
    private int token = 0;
    private int tab = 0;
    private int startTab = 0;
    private final List<WallpaperItem> shown = new ArrayList<WallpaperItem>();
    private Runnable pendingSearch;
    private int pageDir = 0;
    private int pendingPage = 0;

    @Override protected void attachBaseContext(Context base) {
        super.attachBaseContext(LocaleHelper.wrap(base));
    }

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        
        SpringStyle.install(this);
getWindow().setStatusBarColor(MintPalette.BG);
        getWindow().setNavigationBarColor(MintPalette.BG);
        if (Build.VERSION.SDK_INT >= 26) {
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        }
        root = new FrameLayout(this);
        MintBackground bg = new MintBackground(this);
        root.addView(bg, new FrameLayout.LayoutParams(-1, -1));
        bg.start();

        LinearLayout shell = MintUi.col(this);
        shell.setLayoutParams(new FrameLayout.LayoutParams(-1, -1));
        topBar = buildTopBar();
        shell.addView(topBar, new LinearLayout.LayoutParams(-1, -2));

        pageHost = new FrameLayout(this);
        shell.addView(pageHost, new LinearLayout.LayoutParams(-1, 0, 1f));

        discoverPage = buildDiscover();
        favoritesPage = buildFavorites();
        settingsPage = buildSettings();
        pageHost.addView(discoverPage, new FrameLayout.LayoutParams(-1, -1));
        pageHost.addView(favoritesPage, new FrameLayout.LayoutParams(-1, -1));
        pageHost.addView(settingsPage, new FrameLayout.LayoutParams(-1, -1));

        bottomBar = buildBottomBar();
        shell.addView(bottomBar, new LinearLayout.LayoutParams(-1, -2));
        root.addView(shell);
        setContentView(root);
        selectTab(startTab, false);
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
    }

    @Override public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        recreate();
    }

    // ---------- 顶栏 ----------
    private LinearLayout buildTopBar() {
        LinearLayout bar = MintUi.row(this);
        bar.setPadding(MintUi.dp(this, 16), MintUi.dp(this, 10), MintUi.dp(this, 12), MintUi.dp(this, 8));
        bar.setBackgroundColor(0x00FFFFFF);

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.mipmap.ic_launcher);
        logo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        logo.setClipToOutline(true);
        logo.setBackground(MintUi.bg(this, MintPalette.PRIMARY, 12));
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(MintUi.dp(this, 38), MintUi.dp(this, 38));
        llp.rightMargin = MintUi.dp(this, 10);
        bar.addView(logo, llp);

        LinearLayout titleCol = MintUi.col(this);
        titleCol.addView(MintUi.tv(this, "澄野壁纸库", 19, MintPalette.TEXT, true));
        titleCol.addView(MintUi.tv(this, "动漫角色 · 公开源 · 无作者服务器", 10, MintPalette.TEXT_SUB));
        bar.addView(titleCol, new LinearLayout.LayoutParams(0, -2, 1f));

        TextView history = iconPill("◷", "使用记录");
        history.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, UsageActivity.class));
            }
        });
        bar.addView(history);
        TextView upload = iconPill("＋", "上传");
        upload.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, UploadActivity.class));
            }
        });
        bar.addView(upload);
        return bar;
    }

    private TextView iconPill(String icon, String label) {
        TextView t = MintUi.tv(this, icon, 18, MintPalette.PRIMARY, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(MintUi.ripple(this, MintUi.stroke(this, MintPalette.SURFACE, 15, MintPalette.DIVIDER, 1), 0x2216B98C));
        t.setContentDescription(label);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MintUi.dp(this, 40), MintUi.dp(this, 40));
        t.setLayoutParams(lp);
        MintUi.press(t);
        return t;
    }

    private LinearLayout buildBottomBar() {
        LinearLayout bar = MintUi.row(this);
        bar.setGravity(Gravity.CENTER);
        bar.setPadding(MintUi.dp(this, 6), MintUi.dp(this, 6), MintUi.dp(this, 6), MintUi.dp(this, 6));
        bar.setBackground(MintUi.stroke(this, MintPalette.SURFACE, 0, MintPalette.DIVIDER, 0));
        if (Build.VERSION.SDK_INT >= 21) bar.setElevation(MintUi.dp(this, 10));
        String[] icons = {"◉", "♥", "⚙", "◷"};
        String[] labels = {"发现", "收藏", "设置", "记录"};
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            LinearLayout item = MintUi.col(this);
            item.setGravity(Gravity.CENTER);
            item.setPadding(0, MintUi.dp(this, 3), 0, MintUi.dp(this, 3));
            TextView ic = MintUi.tv(this, icons[i], 18, i == 0 ? MintPalette.PRIMARY : MintPalette.TEXT_SUB, true);
            ic.setGravity(Gravity.CENTER);
            TextView lb = MintUi.tv(this, labels[i], 10, i == 0 ? MintPalette.PRIMARY : MintPalette.TEXT_SUB, i == 0);
            lb.setGravity(Gravity.CENTER);
            item.addView(ic);
            item.addView(lb);
            item.setTag(new TextView[]{ic, lb});
            item.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (idx == 3) startActivity(new Intent(MainActivity.this, UsageActivity.class));
                    else selectTab(idx, true);
                }
            });
            MintUi.press(item);
            bar.addView(item, new LinearLayout.LayoutParams(0, MintUi.dp(this, 48), 1f));
        }
        return bar;
    }

    private void selectTab(int index, boolean animate) {
        tab = index;
        View[] pages = {discoverPage, favoritesPage, settingsPage};
        for (int i = 0; i < pages.length; i++) pages[i].setVisibility(i == index ? View.VISIBLE : View.GONE);
        for (int i = 0; i < bottomBar.getChildCount(); i++) {
            View item = bottomBar.getChildAt(i);
            Object tag = item.getTag();
            if (tag instanceof TextView[]) {
                TextView[] t = (TextView[]) tag;
                boolean on = i == index;
                t[0].setTextColor(on ? MintPalette.PRIMARY : MintPalette.TEXT_SUB);
                t[1].setTextColor(on ? MintPalette.PRIMARY : MintPalette.TEXT_SUB);
                t[0].setTextSize(on ? 20 : 18);
            }
        }
        if (animate) MintAnim.pageIn(pages[index]);
        if (index == 1) refreshFavorites();
    }

    // ---------- 发现页 ----------
    private View buildDiscover() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setPadding(0, 0, 0, MintUi.dp(this, 10));
        discoverScroll = scroll;
        LinearLayout content = MintUi.col(this);
        content.setPadding(MintUi.dp(this, 12), MintUi.dp(this, 3), MintUi.dp(this, 12), MintUi.dp(this, 6));

        content.addView(buildHero(), new LinearLayout.LayoutParams(-1, -2));
        content.addView(MintUi.spacer(this, 2));

        LinearLayout searchRow = MintUi.row(this);
        EditText et = new EditText(this);
        search = et;
        et.setSingleLine(true);
        et.setTextSize(14);
        et.setTextColor(MintPalette.TEXT);
        et.setHintTextColor(0x885D716A);
        et.setHint(L.tr(this, "搜索标题、作者或标签"));
        et.setBackground(MintUi.stroke(this, MintPalette.SURFACE, 17, MintPalette.DIVIDER, 1));
        et.setPadding(MintUi.dp(this, 15), 0, MintUi.dp(this, 12), 0);
        et.setInputType(InputType.TYPE_CLASS_TEXT);
        et.setLayoutParams(new LinearLayout.LayoutParams(0, MintUi.dp(this, 44), 1f));
        et.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        et.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(TextView v, int actionId, android.view.KeyEvent event) {
                if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH) {
                    if (pendingSearch != null) ui.removeCallbacks(pendingSearch);
                    query = et.getText().toString().trim();
                    page = 1;
                    loadDiscover(true);
                    return true;
                }
                return false;
            }
        });
        et.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {
                if (searchClear != null) searchClear.setVisibility(s.length() == 0 ? View.GONE : View.VISIBLE);
                if (pendingSearch != null) ui.removeCallbacks(pendingSearch);
                pendingSearch = new Runnable() {
                    @Override public void run() {
                        query = s.toString().trim();
                        page = 1;
                        loadDiscover(true);
                    }
                };
                ui.postDelayed(pendingSearch, 550);
            }
        });
        searchRow.addView(et);
        searchClear = MintUi.tv(this, "×", 16, MintPalette.TEXT_SUB, true);
        searchClear.setGravity(Gravity.CENTER);
        searchClear.setVisibility(View.GONE);
        searchClear.setBackground(MintUi.ripple(this, MintUi.stroke(this, MintPalette.SURFACE_ALT, 15, MintPalette.DIVIDER, 1), 0x2216B98C));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(MintUi.dp(this, 32), MintUi.dp(this, 44));
        clp.leftMargin = MintUi.dp(this, 6);
        searchClear.setLayoutParams(clp);
        searchClear.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (pendingSearch != null) ui.removeCallbacks(pendingSearch);
                et.setText("");
                query = "";
                page = 1; pageDir = 0;
                loadDiscover(true);
            }
        });
        searchRow.addView(searchClear);
        sourceButton = MintUi.tv(this, "图源", 11, MintPalette.CHIP_TEXT, true);
        sourceButton.setGravity(Gravity.CENTER);
        sourceButton.setPadding(MintUi.dp(this, 12), 0, MintUi.dp(this, 12), 0);
        sourceButton.setBackground(MintUi.ripple(this, MintUi.stroke(this, MintPalette.SURFACE_ALT, 17, MintPalette.DIVIDER, 1), 0x2216B98C));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-2, MintUi.dp(this, 44));
        slp.leftMargin = MintUi.dp(this, 8);
        sourceButton.setLayoutParams(slp);
        sourceButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openSourceSheet(); }
        });
        MintUi.press(sourceButton);
        searchRow.addView(sourceButton);
        content.addView(searchRow, new LinearLayout.LayoutParams(-1, -2));
        content.addView(MintUi.spacer(this, 3));
        content.addView(buildFilterRow(), new LinearLayout.LayoutParams(-1, -2));
        rebuildCategoryChips();

        discoverStatus = MintUi.tv(this, "准备加载公开图源…", 8, MintPalette.TEXT_SUB);
        discoverStatus.setMaxLines(2);
        discoverStatus.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout metaRow = MintUi.row(this);
        metaRow.setGravity(Gravity.CENTER_VERTICAL);
        metaRow.addView(discoverStatus, new LinearLayout.LayoutParams(0, -2, 1f));
        metaRow.addView(buildPager(), new LinearLayout.LayoutParams(-2, -2));
        content.addView(metaRow);

        discoverGrid = newGrid();
        content.addView(discoverGrid, new LinearLayout.LayoutParams(-1, -2));
        emptyDiscover = MintUi.tv(this, "正在连接公开图源…", 13, MintPalette.TEXT_SUB);
        emptyDiscover.setGravity(Gravity.CENTER);
        emptyDiscover.setPadding(0, MintUi.dp(this, 30), 0, MintUi.dp(this, 30));
        content.addView(emptyDiscover);

        scroll.addView(content, new FrameLayout.LayoutParams(-1, -2));
        ui.post(new Runnable() {
            @Override public void run() { updateSourceButton(); loadDiscover(true); }
        });
        return scroll;
    }

    private View buildFilterRow() {
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setClipToPadding(false);
        LinearLayout row = MintUi.row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        modeRow = buildModeRow();
        row.addView(modeRow, new LinearLayout.LayoutParams(MintUi.dp(this, 88), MintUi.dp(this, 28)));
        row.addView(MintUi.hspacer(this, 5));
        categoryChips = MintUi.row(this);
        categoryChips.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(categoryChips, new LinearLayout.LayoutParams(-2, -2));
        scroll.addView(row, new LinearLayout.LayoutParams(-2, MintUi.dp(this, 30)));
        return scroll;
    }

    private View buildPager() {
        LinearLayout row = MintUi.row(this);
        row.setPadding(0, 0, 0, 0);
        row.setGravity(Gravity.CENTER_VERTICAL);
        prevPage = pagerArrow("‹", "上一页");
        prevPage.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { goToPage(page - 1, -1); }
        });
        row.addView(prevPage, new LinearLayout.LayoutParams(MintUi.dp(this, 26), MintUi.dp(this, 26)));

        pageLabel = MintUi.tv(this, "第 1 页", 9, MintPalette.TEXT, true);
        pageLabel.setGravity(Gravity.CENTER);
        row.addView(pageLabel, new LinearLayout.LayoutParams(MintUi.dp(this, 42), MintUi.dp(this, 26)));

        nextPage = pagerArrow("›", "下一页");
        nextPage.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { goToPage(page + 1, 1); }
        });
        row.addView(nextPage, new LinearLayout.LayoutParams(MintUi.dp(this, 26), MintUi.dp(this, 26)));
        row.addView(MintUi.hspacer(this, 3));
        pageInput = new EditText(this);
        pageInput.setSingleLine(true);
        pageInput.setTextSize(9);
        pageInput.setGravity(Gravity.CENTER);
        pageInput.setHint(L.tr(this, "页码"));
        pageInput.setHintTextColor(0x885D716A);
        pageInput.setPadding(0, 0, 0, 0);
        pageInput.setTextColor(MintPalette.TEXT);
        pageInput.setInputType(InputType.TYPE_CLASS_NUMBER);
        pageInput.setBackground(MintUi.stroke(this, MintPalette.SURFACE, 10, MintPalette.DIVIDER, 1));
        pageInput.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_GO);
        pageInput.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(TextView v, int actionId, android.view.KeyEvent event) {
                if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_GO) {
                    jumpPage();
                    return true;
                }
                return false;
            }
        });
        row.addView(pageInput, new LinearLayout.LayoutParams(MintUi.dp(this, 44), MintUi.dp(this, 26)));

        pageGo = pagerButton("跳转");
        pageGo.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { jumpPage(); }
        });
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(MintUi.dp(this, 30), MintUi.dp(this, 26));
        glp.leftMargin = MintUi.dp(this, 2);
        row.addView(pageGo, glp);
        return row;
    }

    private TextView pagerArrow(String text, String desc) {
        TextView t = pagerButton(text);
        t.setTextSize(18);
        t.setContentDescription(L.tr(this, desc));
        return t;
    }

    private TextView pagerButton(String text) {
        TextView t = MintUi.tv(this, text, 10, MintPalette.PRIMARY, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(MintUi.ripple(this, MintUi.stroke(this, 0x00FFFFFF, 10, 0x0016B98C, 0), 0x2216B98C));
        return t;
    }

    private void jumpPage() {
        String raw = pageInput == null ? "" : pageInput.getText().toString().trim();
        if (raw.length() == 0) { toast("输入页码"); return; }
        int target;
        try { target = Integer.parseInt(raw); } catch (Throwable t) { toast("页码格式不对"); return; }
        if (target < 1) target = 1;
        if (target > 50000) target = 50000;
        goToPage(target, target >= page ? 1 : -1);
    }

    private void goToPage(int target, int dir) {
        if (target < 1) return;
        // 旧请求还在跑也立即切页；旧回调靠 token 丢弃，不再把用户卡在“下一页”。
        page = Math.min(50000, target);
        pageDir = dir;
        pendingPage = 0;
        if (pageInput != null) pageInput.setText("");
        loadDiscover(true);
    }

    private void updatePager() {
        if (pageLabel == null) return;
        pageLabel.setText(L.page(this, page));
        prevPage.setEnabled(page > 1);
        nextPage.setEnabled(page < 50000);
        prevPage.setAlpha(page > 1 ? 1f : 0.35f);
        nextPage.setAlpha(page < 50000 ? 1f : 0.35f);
        if (pageGo != null) pageGo.setEnabled(true);
    }

    private View buildHero() {
        LinearLayout row = MintUi.row(this);
        row.setPadding(MintUi.dp(this, 2), 0, MintUi.dp(this, 2), 0);
        LinearLayout col = MintUi.col(this);
        heroTitle = MintUi.tv(this, "动漫角色图鉴", 16, MintPalette.TEXT, true);
        col.addView(heroTitle);
        heroSub = MintUi.tv(this, "Safebooru 高清动漫 · Kitsu 角色 · 实时公开源", 9, MintPalette.TEXT_SUB);
        heroSub.setPadding(0, MintUi.dp(this, 1), 0, 0);
        col.addView(heroSub);
        row.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
        updateHero();
        return row;
    }

    private TextView statPill(String text) {
        TextView t = MintUi.tv(this, text, 9, MintPalette.PRIMARY_DEEP, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(MintUi.dp(this, 8), MintUi.dp(this, 3), MintUi.dp(this, 8), MintUi.dp(this, 3));
        t.setBackground(MintUi.bg(this, MintPalette.SURFACE, 12));
        return t;
    }

    private LinearLayout buildModeRow() {
        modeRow = MintUi.row(this);
        modeRow.setPadding(0, 0, 0, 0);
        modeStaticTab = modeTab("静态");
        modeDynamicTab = modeTab("动态");
        modeRow.addView(modeStaticTab, new LinearLayout.LayoutParams(0, MintUi.dp(this, 26), 1f));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, MintUi.dp(this, 26), 1f);
        lp.leftMargin = MintUi.dp(this, 3);
        modeRow.addView(modeDynamicTab, lp);
        modeStaticTab.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { setMode(false); }
        });
        modeDynamicTab.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { setMode(true); }
        });
        styleModeTabs();
        return modeRow;
    }

    private TextView modeTab(String text) {
        TextView t = MintUi.tv(this, text, 11, MintPalette.TEXT, true);
        t.setGravity(Gravity.CENTER);
        MintUi.press(t);
        return t;
    }

    private void styleModeTabs() {
        if (modeStaticTab == null) return;
        modeStaticTab.setTextColor(dynamicMode ? MintPalette.TEXT_SUB : MintPalette.ON_PRIMARY);
        modeDynamicTab.setTextColor(dynamicMode ? MintPalette.ON_PRIMARY : MintPalette.TEXT_SUB);
        modeStaticTab.setBackground(MintUi.bg(this, dynamicMode ? MintPalette.SURFACE_ALT : MintPalette.PRIMARY, 14));
        modeDynamicTab.setBackground(MintUi.bg(this, dynamicMode ? MintPalette.PRIMARY : MintPalette.SURFACE_ALT, 14));
    }

    private void setMode(boolean dynamic) {
        if (dynamicMode == dynamic) return;
        dynamicMode = dynamic;
        category = dynamic ? dynamicCategory : staticCategory;
        MintAnim.pop(dynamic ? modeDynamicTab : modeStaticTab);
        styleModeTabs();
        updateHero();
        rebuildCategoryChips();
        page = 1; pageDir = 0;
        loadDiscover(true);
    }

    private List<String[]> availableCategories() {
        List<String[]> out = new ArrayList<String[]>();
        if (dynamicMode) {
            if (hasSelected("dynamic")) out.add(new String[]{"dynamic", "全部动态"});
            if (hasSelected("nature")) out.add(new String[]{"nature", "自然"});
            if (hasSelected("art")) out.add(new String[]{"art", "抽象"});
            if (hasSelected("water")) out.add(new String[]{"water", "水"});
            if (hasSelected("city")) out.add(new String[]{"city", "城市"});
            if (hasSelected("space")) out.add(new String[]{"space", "太空"});
            if (hasSelected("clouds")) out.add(new String[]{"clouds", "云"});
            if (hasSelected("texture")) out.add(new String[]{"texture", "纹理"});
        } else {
            if (hasSelected("anime")) out.add(new String[]{"anime", "动漫"});
            if (hasSelected("portrait")) out.add(new String[]{"portrait", "竖屏"});
            if (hasSelected("landscape")) out.add(new String[]{"landscape", "横屏"});
            if (hasSelected("pet")) out.add(new String[]{"pet", "兽人"});
            if (hasSelected("art")) out.add(new String[]{"art", "艺术"});
            if (hasSelected("nature")) out.add(new String[]{"nature", "风景"});
            if (hasSelected("space")) out.add(new String[]{"space", "宇宙"});
            if (hasSelected("game")) out.add(new String[]{"game", "游戏"});
            if (hasSelected("texture")) out.add(new String[]{"texture", "纹理"});
            if (hasSelected("city")) out.add(new String[]{"city", "城市"});
        }
        return out;
    }

    private boolean hasSelected(String cat) {
        for (SourceDef d : SourceRegistry.selectedDefs(this)) {
            if (!d.ready(this)) continue;
            if (!dynamicMode && d.kind != WallpaperItem.IMAGE) continue;
            if (dynamicMode && d.kind != WallpaperItem.GIF && d.kind != WallpaperItem.VIDEO) continue;
            if (d.hasCategory(cat)) return true;
        }
        return false;
    }

    private void rebuildCategoryChips() {
        if (categoryChips == null) return;
        List<String[]> cats = availableCategories();
        if (cats.isEmpty()) {
            if (dynamicMode) cats.add(new String[]{"dynamic", "全部动态"});
            else cats.add(new String[]{"anime", "动漫角色"});
        }
        boolean found = false;
        for (String[] c : cats) if (c[0].equals(category)) found = true;
        if (!found) category = cats.get(0)[0];
        categoryChips.removeAllViews();
        categoryChipViews.clear();
        for (String[] c : cats) {
            final String id = c[0];
            final LinearLayout pill = MintUi.pill(this, c[1], id.equals(category));
            pill.setTag(new Object[]{c[1], id});
            pill.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { setCategory(id); MintAnim.pop(v); }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.rightMargin = MintUi.dp(this, 5);
            categoryChips.addView(pill, lp);
            categoryChipViews.add(pill);
        }
    }

    private void updateHero() {
        if (heroTitle == null) return;
        heroTitle.setText(dynamicMode ? L.tr(this, "循环动态壁纸") : L.tr(this, "动漫角色图鉴"));
        heroSub.setText(dynamicMode
                ? L.tr(this, "Mixkit 循环短片 · 无动漫片段 · 每页 10 张")
                : L.tr(this, "Safebooru / Kitsu / 公开源 · 每页 10 张"));
    }

    private String count(long n) {
        int i = LocaleHelper.index(this);
        if (n >= 10000) {
            String unit = i == 2 ? "k" : i == 1 ? "萬" : "万";
            double v = i == 2 ? n / 1000.0 : n / 10000.0;
            return String.format(java.util.Locale.US, "%.1f", v) + unit;
        }
        return String.valueOf(n);
    }

    private void setCategory(String id) {
        category = id;
        for (int i = 0; i < categoryChipViews.size(); i++) {
            View x = categoryChipViews.get(i);
            Object tag = x.getTag();
            boolean on = tag instanceof Object[] && id.equals(((Object[]) tag)[1]);
            x.setBackground(MintUi.stroke(this,
                    on ? MintPalette.PRIMARY : MintPalette.SURFACE_ALT,
                    18, on ? MintPalette.PRIMARY : MintPalette.DIVIDER, 1));
            if (x instanceof ViewGroup && ((ViewGroup) x).getChildAt(0) instanceof TextView) {
                ((TextView) ((ViewGroup) x).getChildAt(0)).setTextColor(on ? MintPalette.ON_PRIMARY : MintPalette.CHIP_TEXT);
            }
        }
        page = 1; pageDir = 0;
        loadDiscover(true);
    }

    private GridLayout newGrid() {
        GridLayout g = new GridLayout(this);
        g.setColumnCount(getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE ? 3 : 2);
        g.setUseDefaultMargins(false);
        g.setAlignmentMode(GridLayout.ALIGN_BOUNDS);
        g.setPadding(0, 0, 0, 0);
        return g;
    }

    private void updateSourceButton() {
        if (sourceButton == null) return;
        sourceButton.setText(L.tr(this, "图源"));
    }

    private String categoryLabel(String id) {
        if ("anime".equals(id)) return "动漫角色";
        if ("portrait".equals(id)) return "竖屏";
        if ("landscape".equals(id)) return "横屏";
        if ("pet".equals(id)) return "兽人 / 动物";
        if ("art".equals(id)) return "艺术";
        if ("nature".equals(id)) return "风景";
        if ("space".equals(id)) return "宇宙";
        if ("game".equals(id)) return "游戏";
        if ("texture".equals(id)) return "纹理";
        if ("city".equals(id)) return "城市";
        if ("dynamic".equals(id)) return "全部循环";
        if ("gif".equals(id)) return "动图";
        if ("video".equals(id)) return "循环短片";
        return id;
    }

    private void loadDiscover(final boolean reset) {
        if (getSharedPreferences("furrywall", 0).getBoolean("debug_no_load", false)) {
            loading = false;
            updatePager();
            discoverStatus.setText(L.localSamples(this, shown.size()));
            emptyDiscover.setVisibility(shown.size() == 0 ? View.VISIBLE : View.GONE);
            return;
        }
        if (reset) { shown.clear(); discoverGrid.removeAllViews(); }
        final int myToken = ++token;
        loading = true;
        updatePager();
        discoverStatus.setText(L.tr(this, "正在加载 · ") + L.page(this, page)
                + " · " + L.tr(this, categoryLabel(category))
                + (query.length() > 0 ? " · " + query : ""));
        emptyDiscover.setVisibility(shown.size() == 0 ? View.VISIBLE : View.GONE);
        emptyDiscover.setText(L.tr(this, "正在连接公开图源…"));
        final Set<String> selected = SourceRegistry.selected(this);
        final String cat = category;
        final String q = query;
        final int p = page;
        new Thread(new Runnable() {
            @Override public void run() {
                final Catalog.Result result = Catalog.load(MainActivity.this, cat, p, q, selected);
                ui.post(new Runnable() {
                    @Override public void run() {
                        if (myToken != token || isFinishing()) return;
                        loading = false;
                        appendItems(result.items);
                        discoverStatus.setText(L.pageStatus(MainActivity.this, p, result.sources,
                                shown.size(), (int) Math.max(1, result.ms / 1000), result.failed.size(),
                                result.timeout, dynamicMode));
                        emptyDiscover.setVisibility(shown.size() == 0 ? View.VISIBLE : View.GONE);
                        if (shown.size() == 0) emptyDiscover.setText(L.tr(MainActivity.this,
                                result.sources == 0
                                ? "没有可用的图源：请在图源侧边栏启用至少一个，或为需要 Key 的源填入 Key"
                                : "这一页没有返回内容，检查网络或换一个分类；公开源不会伪造图片"));
                        updatePager();
                        if (pageDir != 0) {
                            MintAnim.pageTurn(discoverGrid, pageDir);
                            pageDir = 0;
                        }
                        if (shown.size() > 0) Catalog.prefetch(MainActivity.this, cat, p + 1, q, selected);
                    }
                });
            }
        }, "fw-main-load").start();
    }

    private void appendItems(List<WallpaperItem> items) {
        if (items == null) return;
        Set<String> keys = new LinkedHashSet<String>();
        Set<String> visual = new HashSet<String>();
        for (WallpaperItem w : shown) {
            keys.add(w.key);
            visual.add(w.identity());
        }
        int added = 0;
        for (WallpaperItem w : items) {
            if (w == null || keys.contains(w.key)) continue;
            keys.add(w.key);
            if (!visual.add(w.identity())) continue;
            shown.add(w);
            WallCard card = new WallCard(this, w, cardListener);
            discoverGrid.addView(card, cardParams());
            MintAnim.cardIn(card, added * 28);
            added++;
        }
        if (shown.size() > 0) emptyDiscover.setVisibility(View.GONE);
        updatePager();
        if (getSharedPreferences("furrywall", 0).getBoolean("debug_no_load", false)) {
            discoverStatus.setText(L.localSamples(this, shown.size()));
        }
    }

    private GridLayout.LayoutParams cardParams() {
        GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
        lp.width = 0;
        lp.height = GridLayout.LayoutParams.WRAP_CONTENT;
        lp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
        lp.setMargins(MintUi.dp(this, 4), MintUi.dp(this, 4), MintUi.dp(this, 4), MintUi.dp(this, 4));
        return lp;
    }

    private final WallCard.Listener cardListener = new WallCard.Listener() {
        @Override public void onOpen(WallpaperItem item) {
            Intent i = new Intent(MainActivity.this, ViewerActivity.class);
            i.putExtra("item", item.toJson().toString());
            startActivity(i);
        }
        @Override public void onFavorite(WallpaperItem item, boolean nowFavorite) {
            if (nowFavorite) toast("已收藏");
        }
        @Override public void onQuickApply(WallpaperItem item) { showApply(item); }
    };

    // ---------- 收藏页 ----------
    private View buildFavorites() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        LinearLayout content = MintUi.col(this);
        content.setPadding(MintUi.dp(this, 14), MintUi.dp(this, 10), MintUi.dp(this, 14), MintUi.dp(this, 18));
        LinearLayout head = MintUi.row(this);
        head.addView(MintUi.tv(this, "我的收藏", 22, MintPalette.TEXT, true), new LinearLayout.LayoutParams(0, -2, 1f));
        TextView count = MintUi.tv(this, "", 11, MintPalette.TEXT_SUB);
        head.addView(count);
        content.addView(head);
        content.addView(MintUi.tv(this, "收藏只保存在本机；换设备不会同步。", 11, MintPalette.TEXT_SUB));
        content.addView(MintUi.spacer(this, 10));
        favoritesGrid = newGrid();
        content.addView(favoritesGrid, new LinearLayout.LayoutParams(-1, -2));
        TextView empty = MintUi.tv(this, "还没有收藏。\n在任意壁纸卡右上角点 ♡，或打开壁纸后收藏。", 13, MintPalette.TEXT_SUB);
        empty.setGravity(Gravity.CENTER);
        empty.setPadding(0, MintUi.dp(this, 50), 0, MintUi.dp(this, 50));
        favoriteEmpty = empty;
        content.addView(empty);
        favoriteCount = count;
        scroll.addView(content, new FrameLayout.LayoutParams(-1, -2));
        return scroll;
    }

    private TextView favoriteEmpty;
    private TextView favoriteCount;

    private void refreshFavorites() {
        if (favoritesGrid == null) return;
        List<WallpaperItem> all = Favorites.list(this);
        favoritesGrid.removeAllViews();
        favoriteEmpty.setVisibility(all.isEmpty() ? View.VISIBLE : View.GONE);
        favoriteCount.setText(all.size() + " 张");
        for (WallpaperItem w : all) favoritesGrid.addView(new WallCard(this, w, cardListener), cardParams());
    }

    // ---------- 设置页 ----------
    private View buildSettings() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        LinearLayout content = MintUi.col(this);
        content.setPadding(MintUi.dp(this, 14), MintUi.dp(this, 10), MintUi.dp(this, 14), MintUi.dp(this, 24));
        content.addView(MintUi.tv(this, "设置", 22, MintPalette.TEXT, true));
        content.addView(MintUi.tv(this, "薄荷风格 · 无作者服务器 · 数据只在本机", 11, MintPalette.TEXT_SUB));

        content.addView(MintUi.spacer(this, 12));
        content.addView(section("外观与入口"));
        content.addView(switchRow("在桌面显示图标", "关闭后仍可从主软件进入；部分桌面刷新后才变化",
                FwPrefs.bool(this, FwPrefs.KEY_ICON, false), new Switch.OnCheckedChangeListener() {
                    @Override public void onCheckedChanged(android.widget.CompoundButton b, boolean on) {
                        setDesktopIcon(on);
                    }
                }));
        content.addView(actionRow("语言", languageName(), new View.OnClickListener() {
            @Override public void onClick(View v) { pickLanguage(); }
        }));
        content.addView(switchRow("3D 深度效果", "手动开启；旋转幅度固定限制在 5° 内",
                FwPrefs.bool(this, FwPrefs.KEY_3D, false), new Switch.OnCheckedChangeListener() {
                    @Override public void onCheckedChanged(android.widget.CompoundButton b, boolean on) {
                        FwPrefs.setBool(MainActivity.this, FwPrefs.KEY_3D, on);
                        startTab = 2;
                        recreate();
                    }
                }));
        content.addView(actionRow("3D 反馈强度", effectName(), new View.OnClickListener() {
            @Override public void onClick(View v) { pickEffect(); }
        }));

        content.addView(MintUi.spacer(this, 12));
        content.addView(section("画质与播放"));
        content.addView(actionRow("播放分辨率上限", resName(FwPrefs.integer(this, FwPrefs.KEY_PLAY_H, 0)), new View.OnClickListener() {
            @Override public void onClick(View v) { pickRes(FwPrefs.KEY_PLAY_H, "播放分辨率上限"); }
        }));
        content.addView(actionRow("播放帧率上限", fpsName(FwPrefs.integer(this, FwPrefs.KEY_PLAY_FPS, 0)), new View.OnClickListener() {
            @Override public void onClick(View v) { pickFps(FwPrefs.KEY_PLAY_FPS, "播放帧率上限"); }
        }));
        content.addView(actionRow("保存分辨率上限", resName(FwPrefs.integer(this, FwPrefs.KEY_SAVE_H, 0)), new View.OnClickListener() {
            @Override public void onClick(View v) { pickRes(FwPrefs.KEY_SAVE_H, "保存分辨率上限"); }
        }));
        content.addView(actionRow("保存帧率上限", fpsName(FwPrefs.integer(this, FwPrefs.KEY_SAVE_FPS, 0)), new View.OnClickListener() {
            @Override public void onClick(View v) { pickFps(FwPrefs.KEY_SAVE_FPS, "保存帧率上限"); }
        }));
        content.addView(MintUi.tv(this, "只显示源真实拥有的档位；保存只能降档，不能升档。", 10, MintPalette.TEXT_SUB));

        content.addView(MintUi.spacer(this, 12));
        content.addView(section("公开图源"));
        content.addView(actionRow("图源侧边栏", "选择启用的公开源",
                new View.OnClickListener() {
                    @Override public void onClick(View v) { openSourceSheet(); }
                }));
        content.addView(actionRow("我的上传", Uploads.list(this).size() + " 个本地文件", new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(MainActivity.this, UploadActivity.class)); }
        }));
        content.addView(actionRow("使用记录", UsageLog.list(this).size() + " 张已应用过", new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(MainActivity.this, UsageActivity.class)); }
        }));

        content.addView(MintUi.spacer(this, 12));
        content.addView(section("权限与存储"));
        content.addView(actionRow("权限说明", "联网 / 设置壁纸 / 存储（仅旧系统）", new View.OnClickListener() {
            @Override public void onClick(View v) { showPermissions(); }
        }));
        content.addView(actionRow("清除封面缓存", "只清缩略图，不删收藏和上传", new View.OnClickListener() {
            @Override public void onClick(View v) { ImageLoader.clear(MainActivity.this); toast("封面缓存已清除"); }
        }));
        content.addView(actionRow("清除视频缓存", "动态壁纸下载到本机的视频，删掉不影响收藏", new View.OnClickListener() {
            @Override public void onClick(View v) {
                long freed = MediaCache.clearVideo(MainActivity.this);
                toast(freed <= 0 ? "没有视频缓存" : "已释放 " + String.format(java.util.Locale.CHINA, "%.1f", freed / 1048576f) + " MB");
            }
        }));

        content.addView(MintUi.spacer(this, 12));
        content.addView(section("关于"));
        String ver = "1.5.0020";
        try { ver = getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Throwable ignored) {}
        content.addView(actionRow("版本", ver + " · 薄荷插件", null));
        content.addView(actionRow("作者与许可", "ClearBlue · 纯公益，无付费、无服务器", null));
        content.addView(MintUi.tv(this, "公开源图片版权归原作者；本插件只做索引与播放，不转售、不二次分发。", 10, MintPalette.TEXT_SUB));
        scroll.addView(content, new FrameLayout.LayoutParams(-1, -2));
        return scroll;
    }

    private LinearLayout section(String text) {
        LinearLayout l = MintUi.row(this);
        l.setPadding(MintUi.dp(this, 2), MintUi.dp(this, 6), 0, MintUi.dp(this, 6));
        l.addView(MintUi.tv(this, text, 12, MintPalette.PRIMARY_DEEP, true));
        return l;
    }

    private LinearLayout switchRow(String title, String sub, boolean checked, Switch.OnCheckedChangeListener l) {
        LinearLayout card = rowShell(title, sub);
        final TextView toggle = MintUi.tv(this, checked ? "开" : "关", 11,
                checked ? MintPalette.ON_PRIMARY : MintPalette.TEXT_SUB, true);
        toggle.setGravity(Gravity.CENTER);
        toggle.setBackground(MintUi.ripple(this, MintUi.bg(this,
                checked ? MintPalette.PRIMARY : MintPalette.SURFACE_ALT, 15), 0x2216B98C));
        card.addView(toggle, new LinearLayout.LayoutParams(MintUi.dp(this, 52), MintUi.dp(this, 30)));
        toggle.setTag(Boolean.valueOf(checked));
        toggle.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean on = !((Boolean) toggle.getTag()).booleanValue();
                toggle.setTag(Boolean.valueOf(on));
                toggle.setText(on ? "开" : "关");
                toggle.setTextColor(on ? MintPalette.ON_PRIMARY : MintPalette.TEXT_SUB);
                toggle.setBackground(MintUi.ripple(MainActivity.this, MintUi.bg(MainActivity.this,
                        on ? MintPalette.PRIMARY : MintPalette.SURFACE_ALT, 15), 0x2216B98C));
                MintAnim.pop(toggle);
                if (l != null) l.onCheckedChanged(null, on);
            }
        });
        return card;
    }

    private LinearLayout actionRow(String title, String sub, View.OnClickListener l) {
        LinearLayout card = rowShell(title, sub);
        card.addView(MintUi.tv(this, "›", 20, MintPalette.PRIMARY, true));
        if (l != null) { card.setOnClickListener(l); MintUi.press(card); }
        return card;
    }

    private LinearLayout rowShell(String title, String sub) {
        LinearLayout card = MintUi.row(this);
        card.setPadding(MintUi.dp(this, 14), MintUi.dp(this, 12), MintUi.dp(this, 12), MintUi.dp(this, 12));
        card.setBackground(MintUi.stroke(this, MintPalette.SURFACE, 18, MintPalette.DIVIDER, 1));
        if (Build.VERSION.SDK_INT >= 21) card.setElevation(MintUi.dp(this, 2));
        LinearLayout col = MintUi.col(this);
        col.addView(MintUi.tv(this, title, 14, MintPalette.TEXT, true));
        if (sub != null) col.addView(MintUi.tv(this, sub, 11, MintPalette.TEXT_SUB));
        card.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = MintUi.dp(this, 8);
        card.setLayoutParams(lp);
        return card;
    }

    private EditText input(String hint) {
        EditText e = new EditText(this);
        e.setSingleLine(true);
        e.setTextSize(14);
        e.setHintTextColor(0x885D716A);
        e.setHint(L.tr(this, hint));
        e.setTextColor(MintPalette.TEXT);
        e.setBackground(MintUi.stroke(this, MintPalette.SURFACE_SOFT, 14, MintPalette.DIVIDER, 1));
        e.setPadding(MintUi.dp(this, 12), 0, MintUi.dp(this, 12), 0);
        return e;
    }

    private LinearLayout.LayoutParams inputParams() {
        return new LinearLayout.LayoutParams(-1, MintUi.dp(this, 44));
    }

    private String languageName() {
        int i = LocaleHelper.index(this);
        return i == 1 ? "繁體中文" : i == 2 ? "English" : "简体中文";
    }

    private String effectName() {
        if (!FwPrefs.bool(this, FwPrefs.KEY_3D, false)) return "3D 未开启";
        int e = FwPrefs.integer(this, FwPrefs.KEY_EFFECT, 2);
        return e == 0 ? "关闭" : e == 1 ? "轻微" : e == 3 ? "明显" : "标准";
    }

    private String resName(int v) {
        if (v <= 0) return "自动 / 原始";
        return Caps.labelRes(v);
    }

    private String fpsName(int v) {
        return v <= 0 ? "自动 / 原始" : (v + " fps");
    }

    // ---------- 设置弹层 ----------
    private void pickLanguage() {
        String[] ids = {LocaleHelper.SYSTEM, LocaleHelper.ZH, LocaleHelper.TW, LocaleHelper.EN};
        String[] labels = {"跟随系统", "简体中文", "繁體中文", "English"};
        LinearLayout body = MintUi.body(this);
        for (int i = 0; i < ids.length; i++) {
            final String id = ids[i];
            LinearLayout row = optionRow(labels[i], LocaleHelper.lang(this).equals(id));
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    FwPrefs.set(MainActivity.this, FwPrefs.KEY_LANG, id);
                    startTab = 2;
                    recreate();
                }
            });
            body.addView(row);
        }
        MintSheet.show(this, "语言", body, 0.44f, false);
    }

    private void pickEffect() {
        String[] labels = {"关闭", "轻微", "标准（推荐）", "明显"};
        LinearLayout body = MintUi.body(this);
        for (int i = 0; i < labels.length; i++) {
            final int value = i;
            LinearLayout row = optionRow(labels[i], FwPrefs.integer(this, FwPrefs.KEY_EFFECT, 2) == i);
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    FwPrefs.setInt(MainActivity.this, FwPrefs.KEY_EFFECT, value);
                    startTab = 2; recreate();
                }
            });
            body.addView(row);
        }
        body.addView(MintUi.tv(this, "先在设置里手动开启 3D；摇晃反馈使用陀螺仪/旋转矢量，最大倾斜 5°。", 10, MintPalette.TEXT_SUB));
        MintSheet.show(this, "摇晃 / 3D 反馈", body, 0.5f, false);
    }

    private void pickRes(final String key, String title) {
        LinearLayout body = MintUi.body(this);
        int[] vals = {0, 2160, 1440, 1080, 720, 420};
        String[] labels = {"自动 / 原始", "4K", "2K", "1080p", "720p", "420p"};
        for (int i = 0; i < vals.length; i++) {
            final int v = vals[i];
            LinearLayout row = optionRow(labels[i], FwPrefs.integer(this, key, 0) == v);
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View x) {
                    FwPrefs.setInt(MainActivity.this, key, v);
                    startTab = 2; recreate();
                }
            });
            body.addView(row);
        }
        body.addView(MintUi.tv(this, "每一项壁纸仍会按它真实拥有的档位再收窄；没有的档位不会出现。", 10, MintPalette.TEXT_SUB));
        MintSheet.show(this, title, body, 0.55f, false);
    }

    private void pickFps(final String key, String title) {
        LinearLayout body = MintUi.body(this);
        int[] vals = {0, 60, 30, 24, 15};
        String[] labels = {"自动 / 原始", "60 fps", "30 fps", "24 fps", "15 fps"};
        for (int i = 0; i < vals.length; i++) {
            final int v = vals[i];
            LinearLayout row = optionRow(labels[i], FwPrefs.integer(this, key, 0) == v);
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View x) {
                    FwPrefs.setInt(MainActivity.this, key, v);
                    startTab = 2; recreate();
                }
            });
            body.addView(row);
        }
        body.addView(MintUi.tv(this, "源没有标注帧率时只显示“原始”，不猜。", 10, MintPalette.TEXT_SUB));
        MintSheet.show(this, title, body, 0.5f, false);
    }

    private LinearLayout optionRow(String text, boolean on) {
        LinearLayout row = MintUi.row(this);
        row.setPadding(MintUi.dp(this, 12), MintUi.dp(this, 12), MintUi.dp(this, 12), MintUi.dp(this, 12));
        row.setBackground(MintUi.ripple(this, MintUi.stroke(this, on ? MintPalette.SURFACE_ALT : MintPalette.SURFACE,
                14, on ? MintPalette.PRIMARY : MintPalette.DIVIDER, 1), 0x2216B98C));
        row.addView(MintUi.tv(this, text, 14, on ? MintPalette.PRIMARY_DEEP : MintPalette.TEXT, on),
                new LinearLayout.LayoutParams(0, -2, 1f));
        if (on) row.addView(MintUi.tv(this, "✓", 16, MintPalette.PRIMARY, true));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = MintUi.dp(this, 6);
        row.setLayoutParams(lp);
        MintUi.press(row);
        return row;
    }

    private void showPermissions() {
        LinearLayout body = MintUi.body(this);
        String text = "联网（INTERNET / ACCESS_NETWORK_STATE）：加载公开图源、封面、视频。\n\n"
                + "设置壁纸（SET_WALLPAPER）：把当前图片写入系统静态壁纸。动态壁纸必须由系统选择器确认，任何 App 都不能静默替换。\n\n"
                + "存储（WRITE_EXTERNAL_STORAGE，仅 Android 9 及以下）：保存到公共图片/视频目录。Android 10+ 使用 MediaStore，不申请全盘权限。上传使用系统文件选择器，不读取整个相册。\n\n"
                + "摇晃反馈：读取陀螺仪/旋转矢量，只用于壁纸轻微 3D 位移；没有传感器时保持静止，不记录、不上传。";
        body.addView(MintUi.tv(this, text, 12, MintPalette.TEXT));
        LinearLayout buttons = MintUi.row(this);
        TextView app = MintUi.tv(this, "系统设置", 13, MintPalette.ON_PRIMARY, true);
        app.setGravity(Gravity.CENTER);
        app.setBackground(MintUi.ripple(this, MintUi.bg(this, MintPalette.PRIMARY, 14), 0x33FFFFFF));
        app.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:" + getPackageName()));
                    startActivity(i);
                } catch (Throwable t) { toast("无法打开系统设置"); }
            }
        });
        TextView live = MintUi.tv(this, "动态壁纸选择器", 13, MintPalette.PRIMARY_DEEP, true);
        live.setGravity(Gravity.CENTER);
        live.setBackground(MintUi.stroke(this, MintPalette.SURFACE_ALT, 14, MintPalette.PRIMARY, 1));
        live.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                WallpaperSetter.openLiveChooser(MainActivity.this);
            }
        });
        buttons.addView(app, new LinearLayout.LayoutParams(0, MintUi.dp(this, 46), 1f));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, MintUi.dp(this, 46), 1f);
        lp.leftMargin = MintUi.dp(this, 8);
        buttons.addView(live, lp);
        body.addView(MintUi.spacer(this, 10));
        body.addView(buttons, new LinearLayout.LayoutParams(-1, -2));
        MintSheet.show(this, "权限说明", body, 0.82f, true);
    }

    private void setDesktopIcon(boolean on) {
        FwPrefs.setBool(this, FwPrefs.KEY_ICON, on);
        try {
            ComponentName alias = new ComponentName(this, "com.clearblue.furrywall.Launcher");
            getPackageManager().setComponentEnabledSetting(alias,
                    on ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED : PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP);
            toast(on ? "桌面图标已显示（部分桌面需刷新）" : "桌面图标已隐藏");
        } catch (Throwable t) {
            toast("桌面图标切换失败：" + t.getClass().getSimpleName());
        }
    }

    private void showApply(final WallpaperItem item) {
        if (item != null && !item.isVideo() && !item.isGif()) {
            CropActivity.start(this, item);
            return;
        }
        LinearLayout body = MintUi.body(this);
        body.addView(MintUi.tv(this, item.title + "  ·  " + Caps.describe(item), 12, MintPalette.TEXT_SUB));
        body.addView(MintUi.spacer(this, 8));
        if (!item.isVideo() && !item.isGif()) {
            addApply(body, "应用背景（横屏 / 竖屏）", "先看真实方向与 3D 预览，再进入系统确认", new Runnable() {
                @Override public void run() { OrientationPreviewSheet.show(MainActivity.this, item); }
            });
        } else {
            addApply(body, "更新当前方向，保留另一方向", "横竖双壁纸只换当前方向这一张", new Runnable() {
                @Override public void run() { applyLive(item, false, false); }
            });
        }
        addApply(body, "只设这一个（清除另一方向）", "单壁纸模式", new Runnable() {
            @Override public void run() { applyLive(item, true, false); }
        });
        addApply(body, "竖屏 + 横屏同一张", "旋转时交叉淡入", new Runnable() {
            @Override public void run() { applyLive(item, false, true); }
        });
        if (!item.isVideo() && !item.isGif()) {
            addApply(body, "设为静态壁纸", "直接写入系统壁纸，不需要动态服务", new Runnable() {
                @Override public void run() { WallpaperSetter.setStatic(MainActivity.this, item); }
            });
        }
        body.addView(MintUi.tv(this, "动态壁纸会打开系统选择器，必须由你确认；双壁纸由同一个 WallpaperService 按方向切换。", 10, MintPalette.TEXT_SUB));
        MintSheet.show(this, "应用壁纸", body, 0.62f, false);
    }

    private void addApply(LinearLayout body, String title, String sub, final Runnable action) {
        LinearLayout row = MintUi.row(this);
        row.setPadding(MintUi.dp(this, 12), MintUi.dp(this, 11), MintUi.dp(this, 12), MintUi.dp(this, 11));
        row.setBackground(MintUi.ripple(this, MintUi.stroke(this, MintPalette.SURFACE, 14, MintPalette.DIVIDER, 1), 0x2216B98C));
        LinearLayout col = MintUi.col(this);
        col.addView(MintUi.tv(this, title, 14, MintPalette.TEXT, true));
        col.addView(MintUi.tv(this, sub, 10, MintPalette.TEXT_SUB));
        row.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
        row.addView(MintUi.tv(this, "›", 20, MintPalette.PRIMARY, true));
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                action.run();
                // 关闭抽屉：查找父 Dialog 比较麻烦，直接让 Activity 继续；抽屉可手动关
            }
        });
        MintUi.press(row);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = MintUi.dp(this, 7);
        body.addView(row, lp);
    }

    private void applyLive(WallpaperItem item, boolean clearOther, boolean dualSame) {
        WallpaperConfig cfg = WallpaperConfig.read(this);
        cfg.effect = FwPrefs.bool(this, FwPrefs.KEY_3D, false)
                ? FwPrefs.integer(this, FwPrefs.KEY_EFFECT, 2) : 0;
        cfg.rotateLandscape = false;
        if (dualSame) {
            cfg.mode = WallpaperConfig.MODE_DUAL;
            cfg.portrait = item; cfg.landscape = item;
        } else if (clearOther) {
            cfg.mode = WallpaperConfig.MODE_SINGLE;
            if (item.portrait()) { cfg.portrait = item; cfg.landscape = null; }
            else { cfg.landscape = item; cfg.portrait = null; }
        } else {
            if (item.portrait()) cfg.portrait = item; else cfg.landscape = item;
            cfg.mode = (cfg.portrait != null && cfg.landscape != null) ? WallpaperConfig.MODE_DUAL : WallpaperConfig.MODE_SINGLE;
        }
        cfg.save(this);
        WallpaperSetter.launchLive(this);
    }

    private void openSourceSheet() {
        SourceSheet.show(this, new Runnable() {
            @Override public void run() {
                updateSourceButton();
                rebuildCategoryChips();
                token++;
                page = 1; pageDir = 0;
                loadDiscover(true);
            }
        });
    }

    private void toast(String s) { L.toast(this, s); }

    @Override public void onBackPressed() {
        if (tab != 0) { selectTab(0, true); return; }
        super.onBackPressed();
    }
}
