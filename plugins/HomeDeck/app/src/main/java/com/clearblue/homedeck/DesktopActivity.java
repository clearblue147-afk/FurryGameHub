package com.clearblue.homedeck;

import android.app.Activity;
import android.app.WallpaperManager;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.graphics.PorterDuff;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.DragEvent;
import android.view.View;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.view.WindowInsets;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListAdapter;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.ProgressBar;
import android.widget.TextView;
import com.clearblue.homedeck.CellLayout;
import com.clearblue.homedeck.DeskConfig;
import com.clearblue.homedeck.FolderSheetView;
import com.clearblue.homedeck.HdDialog;
import com.clearblue.homedeck.HotseatView;
import com.clearblue.homedeck.SidebarView;
import com.clearblue.homedeck.Workspace;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/* loaded from: classes.dex */
public class DesktopActivity extends Activity {
    private static final int REQ_EXPORT = 21;
    private static final int REQ_IMPORT = 22;
    private static final int REQ_WALLPAPER = 23;
    private static final int REQ_WIDGET_BIND = 24;
    private static final int REQ_WIDGET_CONFIGURE = 25;
    private boolean allScope;
    private LinearLayout bottomBar;
    private DeskConfig cfg;
    private FrameLayout contentHost;
    private PageDots dots;
    private String focusPkg;
    private TextView homeHint;
    private HotseatView hotseat;
    private boolean landscape;
    private LauncherModel launcher;
    private String loadedWallpaper;
    private FrameLayout overlay;
    private Workspace pager;
    private ImageView paletteFade;
    private LinearLayout panel;
    private boolean panelOpen;
    private int panelMode;
    private ImageView wallpaperPanelPreview;
    private ScrollView panelScroll;
    private AppWidgetProviderInfo pendingProvider;
    private BroadcastReceiver pkgReceiver;
    private SidebarView rail;
    private boolean railDriving;
    private RecentsView recentsView;
    private FrameLayout root;
    private boolean safeMode;
    private View scrim;
    private FolderSheetView sheet;
    private String sheetFolderId;
    private int topInset;
    private FrameLayout transitionLayer;
    private View undoBar;
    private View wallpaperScrim;
    private ImageView wallpaperView;
    private AppWidgetHost widgetHost;
    private LinearLayout workspace;
    private final CellLayout.Host deskHost = new CellLayout.Host() { // from class: com.clearblue.homedeck.DesktopActivity.1
        @Override // com.clearblue.homedeck.CellLayout.Host
        public DeskConfig cfg() {
            return DesktopActivity.this.cfg;
        }

        @Override // com.clearblue.homedeck.CellLayout.Host
        public int dp(float f) {
            return Math.round(f * DesktopActivity.this.getResources().getDisplayMetrics().density);
        }

        @Override // com.clearblue.homedeck.CellLayout.Host
        public boolean locked() {
            return DesktopActivity.this.cfg.lockDesk;
        }

        @Override // com.clearblue.homedeck.CellLayout.Host
        public void openSearch() {
            DesktopActivity.this.openSearch();
        }

        @Override // com.clearblue.homedeck.CellLayout.Host
        public void openDrawer() {
            DesktopActivity.this.openDrawer();
        }

        @Override // com.clearblue.homedeck.CellLayout.Host
        public void openPanel() {
            DesktopActivity.this.openPanel();
        }

        @Override // com.clearblue.homedeck.CellLayout.Host
        public void showFolder(DeskConfig.DeskItem deskItem, String str) {
            DesktopActivity.this.showFolder(deskItem, str);
        }

        @Override // com.clearblue.homedeck.CellLayout.Host
        public void launchApp(String str) {
            DesktopActivity.this.launchApp(str);
        }

        @Override // com.clearblue.homedeck.CellLayout.Host
        public void folderMenu(DeskConfig.DeskItem deskItem) {
            DesktopActivity.this.folderMenu(deskItem);
        }

        @Override // com.clearblue.homedeck.CellLayout.Host
        public void beginDrag(String str, int i, View view) {
            DesktopActivity.this.beginDrag(str, i, view);
        }

        @Override
        public void appMenu(String str) {
            DesktopActivity.this.showAppMenu(str);
        }

        @Override // com.clearblue.homedeck.CellLayout.Host
        public void toast(String str) {
            DesktopActivity.this.toast(str);
        }

        @Override // com.clearblue.homedeck.CellLayout.Host
        public void attachWidget(FrameLayout frameLayout, int i) {
            DesktopActivity.this.attachWidget(frameLayout, i);
        }

        @Override // com.clearblue.homedeck.CellLayout.Host
        public void scrollToPage(int i, boolean z) {
            DesktopActivity.this.pager.scrollToPage(i, z);
        }

        @Override // com.clearblue.homedeck.CellLayout.Host
        public int pageCount() {
            return DesktopActivity.this.pager.pageCount();
        }

        @Override // com.clearblue.homedeck.CellLayout.Host
        public void rebuildAllPages(int i) {
            DesktopActivity.this.rebuildAllPages(i);
        }

        @Override // com.clearblue.homedeck.CellLayout.Host
        public void onPageDrop(CellLayout cellLayout, float f, float f2) {
            DesktopActivity.this.handlePageDrop(cellLayout, f, f2);
        }

        @Override // com.clearblue.homedeck.CellLayout.Host
        public int dur(int i) {
            return DesktopActivity.this.dur(i);
        }
    };
    private final Map<Integer, AppWidgetHostView> widgetViews = new HashMap();
    private int pendingWidgetId = -1;
    private final List<CellLayout> pageViews = new ArrayList();
    private final DragController drag = new DragController();
    private final Handler ticker = new Handler(Looper.getMainLooper());
    private final Runnable clockTick = new Runnable() { // from class: com.clearblue.homedeck.DesktopActivity.2
        @Override // java.lang.Runnable
        public void run() {
            Iterator it = DesktopActivity.this.pageViews.iterator();
            while (it.hasNext()) {
                ((CellLayout) it.next()).paintClock();
            }
            DesktopActivity.this.ticker.postDelayed(this, 15000L);
        }
    };
    private final Runnable healthyTask = new Runnable() { // from class: com.clearblue.homedeck.DesktopActivity.3
        @Override // java.lang.Runnable
        public void run() {
            CrashGuard.markHealthy(DesktopActivity.this);
        }
    };
    private boolean firstResume = true;
    private final List<DeskConfig.DeskItem> systemItems = new ArrayList<>();
    private boolean systemAppsLoaded;
    private boolean systemAppsLoading;
    private Set<String> systemDefaultIcons = new HashSet<>();
    private int lastAppScope = -1;
    private HdDialog appSwitchDialog;

    private int withAlpha(int i, int i2) {
        return (i & 16777215) | (i2 << REQ_WIDGET_BIND);
    }

    @Override // android.app.Activity
    protected void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        // 不再使用 FLAG_LAYOUT_NO_LIMITS：让系统状态栏与导航栏占位，避免内容跑到系统栏下面。
        LauncherModel load = LauncherModel.load(this);
        this.launcher = load;
        DeskConfig config = load.config();
        this.cfg = config;
        this.lastAppScope = config.appScope;
        IconPack.apply(this, config.iconPack);
        try {
            this.widgetHost = new AppWidgetHost(this, 1027);
        } catch (Throwable unused) {
        }
        applyRequestedOrientation();
        boolean safeMode = CrashGuard.safeMode(this);
        this.safeMode = safeMode;
        if (safeMode) {
            buildSafe();
        } else {
            buildDesk();
        }
        ensureSystemApps();
        if (this.cfg.appScope == 1 && !this.systemAppsLoaded) {
            showAppScopeLoading();
        }
        requestNotifyPermission();
    }

    private void requestNotifyPermission() {
        if (Build.VERSION.SDK_INT >= 33) {
            try {
                if (checkSelfPermission("android.permission.POST_NOTIFICATIONS") != 0) {
                    requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 30);
                }
            } catch (Throwable unused) {
            }
        }
    }

    @Override // android.app.Activity
    protected void onResume() {
        String rawJson;
        DeskConfig deskConfig;
        super.onResume();
        if (!this.firstResume && (rawJson = DeskConfig.rawJson(this)) != null && (deskConfig = this.cfg) != null && !rawJson.equals(deskConfig.exportJson())) {
            refreshFromDisk();
        }
        boolean scopeChanged = this.cfg.appScope != this.lastAppScope;
        this.lastAppScope = this.cfg.appScope;
        if (scopeChanged) {
            showAppScopeLoading();
        }
        this.firstResume = false;
        if (this.wallpaperView != null) {
            this.loadedWallpaper = null;
            applyWallpaper();
        }
        maybeAskHomeRole();
        updateHomeHint();
        BadgeService.prune(this);
        AppWidgetHost appWidgetHost = this.widgetHost;
        if (appWidgetHost != null) {
            try {
                appWidgetHost.startListening();
            } catch (Throwable unused) {
            }
        }
        if (this.pkgReceiver == null) {
            this.pkgReceiver = new BroadcastReceiver() { // from class: com.clearblue.homedeck.DesktopActivity.4
                @Override // android.content.BroadcastReceiver
                public void onReceive(Context context, Intent intent) {
                    if (intent == null || intent.getData() == null) {
                        return;
                    }
                    String schemeSpecificPart = intent.getData().getSchemeSpecificPart();
                    if ("android.intent.action.PACKAGE_REMOVED".equals(intent.getAction())) {
                        DesktopActivity.this.onPackageRemoved(schemeSpecificPart);
                        DesktopActivity.this.systemAppsLoaded = false;
                    } else if ("android.intent.action.PACKAGE_ADDED".equals(intent.getAction())) {
                        DesktopActivity.this.systemAppsLoaded = false;
                        DesktopActivity.this.ensureSystemApps();
                        DesktopActivity.this.refreshGrids();
                        DesktopActivity.this.rebuildRail();
                    }
                }
            };
            IntentFilter intentFilter = new IntentFilter();
            intentFilter.addAction("android.intent.action.PACKAGE_ADDED");
            intentFilter.addAction("android.intent.action.PACKAGE_REMOVED");
            intentFilter.addDataScheme("package");
            registerReceiver(this.pkgReceiver, intentFilter);
        }
        if (this.safeMode) {
            return;
        }
        BadgeService.listener = new Runnable() { // from class: com.clearblue.homedeck.DesktopActivity.5
            @Override // java.lang.Runnable
            public void run() {
                if (DesktopActivity.this.safeMode) {
                    return;
                }
                DesktopActivity.this.refreshGrids();
            }
        };
        ensureSystemApps();
        refreshGrids();
        rebuildRail();
        if (this.cfg.appScope == 0) {
            dismissAppScopeLoading(380);
        } else if (this.cfg.appScope == 1 && this.systemAppsLoaded) {
            dismissAppScopeLoading(380);
        }
        this.ticker.removeCallbacks(this.clockTick);
        this.ticker.post(this.clockTick);
        this.ticker.removeCallbacks(this.healthyTask);
        this.ticker.postDelayed(this.healthyTask, 15000L);
    }

    private void updateHomeHint() {
        TextView textView = this.homeHint;
        if (textView == null) {
            return;
        }
        textView.setVisibility(HomeRole.isDefault(this) ? 8 : 0);
    }

    private void maybeAskHomeRole() {
        if (this.safeMode || HomeRole.isDefault(this) || HomeRole.offered(this)) {
            return;
        }
        HomeRole.markOffered(this);
        FrameLayout frameLayout = this.root;
        if (frameLayout == null) {
            return;
        }
        frameLayout.postDelayed(new Runnable() { // from class: com.clearblue.homedeck.DesktopActivity.6
            @Override // java.lang.Runnable
            public void run() {
                if (DesktopActivity.this.isFinishing() || DesktopActivity.this.safeMode) {
                    return;
                }
                new HdDialog.Builder(DesktopActivity.this).setTitle(R.string.role_title).setMessage(R.string.role_desc).setPositiveButton(R.string.role_yes, new DialogInterface.OnClickListener() { // from class: com.clearblue.homedeck.DesktopActivity.6.1
                    @Override // android.content.DialogInterface.OnClickListener
                    public void onClick(DialogInterface dialogInterface, int i) {
                        DesktopActivity.this.requestRole();
                    }
                }).setNegativeButton(R.string.role_no, null).setCancelable(false).show();
            }
        }, 900L);
    }

    private void refreshFromDisk() {
        DeskConfig.DeskItem folderById;
        String str = this.sheetFolderId;
        String str2 = this.focusPkg;
        if (this.panelOpen) {
            closePanel();
        }
        if (this.sheet != null) {
            closeFolder();
        }
        this.launcher.reload();
        DeskConfig config = this.launcher.config();
        this.cfg = config;
        IconPack.apply(this, config.iconPack);
        IconCache.clear();
        this.loadedWallpaper = null;
        applyRequestedOrientation();
        applyWallpaper();
        buildDock();
        rebuildAllPages(DeskConfig.clamp(this.cfg.current, 0, this.cfg.pageCount() - 1));
        rebuildRail();
        if (str == null || (folderById = this.cfg.folderById(str)) == null) {
            return;
        }
        showFolder(folderById, str2);
    }

    @Override // android.app.Activity
    protected void onPause() {
        DeskConfig deskConfig;
        super.onPause();
        if (!this.safeMode && (deskConfig = this.cfg) != null) {
            deskConfig.save(this);
        }
        this.ticker.removeCallbacks(this.clockTick);
        this.ticker.removeCallbacks(this.healthyTask);
        BadgeService.listener = null;
        AppWidgetHost appWidgetHost = this.widgetHost;
        if (appWidgetHost != null) {
            try {
                appWidgetHost.stopListening();
            } catch (Throwable unused) {
            }
        }
        BroadcastReceiver broadcastReceiver = this.pkgReceiver;
        if (broadcastReceiver != null) {
            try {
                unregisterReceiver(broadcastReceiver);
            } catch (Throwable unused2) {
            }
            this.pkgReceiver = null;
        }
    }

    @Override // android.app.Activity
    protected void onDestroy() {
        super.onDestroy();
        this.ticker.removeCallbacksAndMessages(null);
        try {
            AppWidgetHost appWidgetHost = this.widgetHost;
            if (appWidgetHost != null) {
                appWidgetHost.stopListening();
            }
        } catch (Throwable unused) {
        }
        this.widgetViews.clear();
        BadgeService.listener = null;
        BroadcastReceiver broadcastReceiver = this.pkgReceiver;
        if (broadcastReceiver != null) {
            try {
                unregisterReceiver(broadcastReceiver);
            } catch (Throwable unused2) {
            }
            this.pkgReceiver = null;
        }
    }

    @Override // android.app.Activity, android.content.ComponentCallbacks
    public void onConfigurationChanged(Configuration configuration) {
        super.onConfigurationChanged(configuration);
        boolean nowLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE;
        // 方向真的变了才重建；旋转动画、字号变化等不重复建桌面。
        if (nowLandscape != this.landscape) {
            this.landscape = nowLandscape;
            this.cfg.save(this);
            recreate();
        } else {
            FrameLayout frame = this.root;
            if (frame != null) frame.requestApplyInsets();
        }
    }

    private void swapOrientation(boolean z) {
        if ((getResources().getConfiguration().orientation == 2) == this.landscape) {
            FrameLayout frameLayout = this.root;
            if (frameLayout != null) {
                frameLayout.requestApplyInsets();
                return;
            }
            return;
        }
        Workspace workspace = this.pager;
        final int currentPage = workspace == null ? 0 : workspace.currentPage();
        if (!z || !this.cfg.animRotate) {
            this.cfg.current = currentPage;
            buildDesk();
            if (this.root != null) this.root.requestApplyInsets();
            return;
        }
        final ArrayList arrayList = new ArrayList();
        if (currentPage >= 0 && currentPage < this.pageViews.size()) {
            CellLayout cellLayout = this.pageViews.get(currentPage);
            for (CellLayout.Cell cell : cellLayout.cells) {
                View childAt = cell.getChildAt(0);
                if (childAt != null && childAt.getWidth() > 0) {
                    Bitmap createBitmap = Bitmap.createBitmap(childAt.getWidth(), childAt.getHeight(), Bitmap.Config.ARGB_8888);
                    childAt.draw(new Canvas(createBitmap));
                    arrayList.add(new TransitionShot(createBitmap, rectOf(childAt), cell.item));
                }
            }
            Iterator<CellLayout.Cell> it = cellLayout.cells.iterator();
            while (it.hasNext()) {
                it.next().label.animate().alpha(0.0f).setDuration(130L).start();
            }
        }
        this.root.postDelayed(new Runnable() { // from class: com.clearblue.homedeck.DesktopActivity.7
            @Override // java.lang.Runnable
            public void run() {
                if (DesktopActivity.this.panelOpen) {
                    DesktopActivity.this.closePanel();
                }
                DesktopActivity.this.closeFolder();
                DesktopActivity.this.cfg.current = currentPage;
                DesktopActivity.this.buildDesk();
                DesktopActivity.this.root.postDelayed(new Runnable() { // from class: com.clearblue.homedeck.DesktopActivity.7.1
                    @Override // java.lang.Runnable
                    public void run() {
                        DesktopActivity.this.playTransition(arrayList, currentPage);
                    }
                }, 100L);
            }
        }, 140L);
    }

    private RectF rectOf(View view) {
        int[] iArr = new int[2];
        this.root.getLocationInWindow(iArr);
        int[] iArr2 = new int[2];
        view.getLocationInWindow(iArr2);
        int i = iArr2[0];
        int i2 = iArr[0];
        return new RectF(i - i2, iArr2[1] - iArr[1], (i - i2) + view.getWidth(), (iArr2[1] - iArr[1]) + view.getHeight());
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void playTransition(List<TransitionShot> list, int i) {
        float f;
        List<TransitionShot> list2 = list;
        if (this.root == null || this.pageViews.isEmpty()) {
            return;
        }
        List<CellLayout> list3 = this.pageViews;
        final CellLayout cellLayout = list3.get(Math.max(0, Math.min(i, list3.size() - 1)));
        LinearLayout linearLayout = this.bottomBar;
        if (linearLayout != null) {
            linearLayout.setAlpha(0.0f);
        }
        if (this.rail != null && this.cfg.railEnabled) {
            this.rail.setAlpha(0.0f);
            this.rail.setTranslationX(this.landscape ? -Math.max(dp(1), this.root.getWidth()) : Math.max(dp(1), this.root.getWidth()));
        }
        cellLayout.hideCells();
        if (list.isEmpty()) {
            LinearLayout linearLayout2 = this.bottomBar;
            if (linearLayout2 != null) {
                linearLayout2.animate().alpha(1.0f).setDuration(220L).start();
            }
            if (this.rail == null || !this.cfg.railEnabled) {
                return;
            }
            this.rail.animate().alpha(1.0f).translationX(0.0f).setDuration(260L).start();
            return;
        }
        final FrameLayout frameLayout = new FrameLayout(this);
        this.transitionLayer = frameLayout;
        frameLayout.setClickable(false);
        this.root.addView(frameLayout, new FrameLayout.LayoutParams(-1, -1));
        float width = this.root.getWidth() - dp(56);
        float dp = dp(52);
        ArrayList arrayList = new ArrayList();
        int size = list.size();
        int i2 = 0;
        while (true) {
            f = 2.0f;
            if (i2 >= size) {
                break;
            }
            TransitionShot transitionShot = list2.get(i2);
            ImageView imageView = new ImageView(this);
            imageView.setImageBitmap(transitionShot.bmp);
            frameLayout.addView(imageView, new FrameLayout.LayoutParams(Math.max(1, (int) transitionShot.rect.width()), Math.max(1, (int) transitionShot.rect.height())));
            imageView.setX(transitionShot.rect.left);
            imageView.setY(transitionShot.rect.top);
            imageView.setPivotX(transitionShot.rect.width() / 2.0f);
            imageView.setPivotY(transitionShot.rect.height() / 2.0f);
            arrayList.add(imageView);
            i2++;
        }
        int i3 = 0;
        long j = 300;
        while (i3 < size) {
            TransitionShot transitionShot2 = list2.get(i3);
            ImageView imageView2 = (ImageView) arrayList.get(i3);
            float width2 = (width - (transitionShot2.rect.left + (transitionShot2.rect.width() / f))) + ((i3 % 4) * dp(3));
            float height = (dp - (transitionShot2.rect.top + (transitionShot2.rect.height() / f))) + ((i3 % 3) * dp(3));
            long j2 = i3 * 16;
            imageView2.animate().rotation(90.0f).scaleX(0.72f).scaleY(0.72f).translationX(width2).translationY(height).setDuration(300L).setStartDelay(j2).start();
            j = Math.max(j, j2 + 300);
            i3++;
            f = 2.0f;
        }
        long j3 = j + 140;
        int i4 = 0;
        while (i4 < size) {
            TransitionShot transitionShot3 = list2.get(i4);
            ImageView imageView3 = (ImageView) arrayList.get(i4);
            long j4 = (i4 * 52) + j3;
            final CellLayout.Cell cellFor = cellLayout.cellFor(transitionShot3.item);
            if (cellFor == null || cellFor.getWidth() <= 0) {
                imageView3.animate().alpha(0.0f).setStartDelay(j4).setDuration(180L).start();
            } else {
                RectF rectOf = rectOf(cellFor);
                imageView3.animate().rotation(0.0f).scaleX(1.0f).scaleY(1.0f).translationX(rectOf.left - transitionShot3.rect.left).translationY(rectOf.top - transitionShot3.rect.top).setStartDelay(j4).setDuration(210L).start();
                this.root.postDelayed(new Runnable() { // from class: com.clearblue.homedeck.DesktopActivity.8
                    @Override // java.lang.Runnable
                    public void run() {
                        CellLayout.Cell cell = cellFor;
                        if (cell != null) {
                            cell.setAlpha(1.0f);
                        }
                    }
                }, j4);
            }
            i4++;
            list2 = list;
        }
        this.root.postDelayed(new Runnable() { // from class: com.clearblue.homedeck.DesktopActivity.9
            @Override // java.lang.Runnable
            public void run() {
                if (DesktopActivity.this.transitionLayer == frameLayout) {
                    DesktopActivity.this.root.removeView(frameLayout);
                    DesktopActivity.this.transitionLayer = null;
                }
                Iterator<CellLayout.Cell> it = cellLayout.cells.iterator();
                while (it.hasNext()) {
                    it.next().setAlpha(1.0f);
                }
                if (DesktopActivity.this.bottomBar != null) {
                    DesktopActivity.this.bottomBar.animate().alpha(1.0f).setDuration(200L).start();
                }
                if (DesktopActivity.this.rail == null || !DesktopActivity.this.cfg.railEnabled) {
                    return;
                }
                DesktopActivity.this.rail.animate().alpha(1.0f).translationX(0.0f).setDuration(260L).start();
            }
        }, j3 + ((size - 1) * 52) + 300);
    }

    /* JADX INFO: Access modifiers changed from: private */
    /* loaded from: classes.dex */
    public static final class TransitionShot {
        final Bitmap bmp;
        final DeskConfig.DeskItem item;
        final RectF rect;

        TransitionShot(Bitmap bitmap, RectF rectF, DeskConfig.DeskItem deskItem) {
            this.bmp = bitmap;
            this.rect = rectF;
            this.item = deskItem;
        }
    }

    @Override // android.app.Activity
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (intent == null) return;
        String action = intent.getStringExtra("com.clearblue.homedeck.TOOL_ACTION");
        if (action == null) return;
        if ("panel".equals(action)) openPanel();
        else if ("drawer".equals(action)) openDrawer();
        else if ("search".equals(action)) openSearch();
        else if ("wallpaper".equals(action)) openPanel(1);
        else if ("recents".equals(action)) openRecents();
        else if ("back".equals(action)) backToSystem();
    }

    @Override // android.app.Activity
    public void onBackPressed() {
        if (this.recentsView != null && this.recentsView.getVisibility() == 0) {
            closeRecents();
            return;
        }
        if (this.sheet != null) {
            closeFolder();
            return;
        }
        if (this.panelOpen) {
            closePanel();
            return;
        }
        Workspace workspace = this.pager;
        if (workspace != null && workspace.currentPage() > 0) {
            this.pager.scrollToPage(0, true);
        } else {
            backToSystem();
        }
    }

    @Override // android.app.Activity
    protected void onActivityResult(int i, int i2, Intent intent) {
        int i3;
        int i4;
        int intExtra;
        super.onActivityResult(i, i2, intent);
        AppWidgetProviderInfo appWidgetProviderInfo = null;
        if (i == REQ_WIDGET_BIND) {
            if (intent == null) {
                intExtra = this.pendingWidgetId;
            } else {
                intExtra = intent.getIntExtra("appWidgetId", this.pendingWidgetId);
            }
            if (i2 == -1 && intExtra >= 0) {
                try {
                    appWidgetProviderInfo = AppWidgetManager.getInstance(this).getAppWidgetInfo(intExtra);
                } catch (Throwable unused) {
                }
                configureOrPlace(intExtra, appWidgetProviderInfo);
                return;
            }
            try {
                AppWidgetHost appWidgetHost = this.widgetHost;
                if (appWidgetHost != null && intExtra >= 0) {
                    appWidgetHost.deleteAppWidgetId(intExtra);
                }
            } catch (Throwable unused2) {
            }
            toast(getString(R.string.widget_cancel));
            return;
        }
        if (i == REQ_WIDGET_CONFIGURE) {
            if (i2 == -1 && (i4 = this.pendingWidgetId) >= 0) {
                placeWidget(i4);
                return;
            }
            try {
                AppWidgetHost appWidgetHost2 = this.widgetHost;
                if (appWidgetHost2 != null && (i3 = this.pendingWidgetId) >= 0) {
                    appWidgetHost2.deleteAppWidgetId(i3);
                }
            } catch (Throwable unused3) {
            }
            toast(getString(R.string.widget_cancel));
            return;
        }
        if (i2 != -1 || intent == null || intent.getData() == null) {
            return;
        }
        if (i == REQ_EXPORT) {
            try {
                OutputStream openOutputStream = getContentResolver().openOutputStream(intent.getData());
                if (openOutputStream != null) {
                    openOutputStream.write(this.cfg.exportJson().getBytes("UTF-8"));
                    openOutputStream.close();
                    toast(getString(R.string.backup_done));
                    return;
                }
                return;
            } catch (Throwable unused4) {
                toast(getString(R.string.backup_failed));
                return;
            }
        }
        if (i == REQ_WALLPAPER) {
            try {
                getContentResolver().takePersistableUriPermission(intent.getData(), 1);
            } catch (Throwable unused5) {
            }
            this.cfg.wallpaperUri = intent.getData().toString();
            this.cfg.save(this);
            this.loadedWallpaper = null;
            applyWallpaper();
            if (this.wallpaperPanelPreview != null) {
                try { this.wallpaperPanelPreview.setImageURI(intent.getData()); } catch (Throwable ignored) { }
            }
            return;
        }
        if (i == REQ_IMPORT) {
            try {
                InputStream openInputStream = getContentResolver().openInputStream(intent.getData());
                if (openInputStream == null) {
                    return;
                }
                BufferedReader bufferedReader = new BufferedReader(new InputStreamReader(openInputStream, "UTF-8"));
                StringBuilder sb = new StringBuilder();
                while (true) {
                    String readLine = bufferedReader.readLine();
                    if (readLine == null) {
                        break;
                    } else {
                        sb.append(readLine).append("\n");
                    }
                }
                bufferedReader.close();
                if (this.cfg.importJson(sb.toString())) {
                    this.cfg.save(this);
                    toast(getString(R.string.backup_imported));
                    applyImported();
                    return;
                }
                toast(getString(R.string.backup_bad));
            } catch (Throwable unused6) {
                toast(getString(R.string.backup_bad));
            }
        }
    }

    private void buildSafe() {
        FrameLayout frameLayout = new FrameLayout(this);
        this.root = frameLayout;
        frameLayout.setBackgroundColor(-15724010);
        setContentView(this.root);
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        linearLayout.setPadding(dp(REQ_IMPORT), dp(REQ_IMPORT), dp(REQ_IMPORT), dp(REQ_IMPORT));
        linearLayout.setBackground(round(-15065306, 20, 872415231, 1));
        TextView textView = new TextView(this);
        textView.setText(R.string.safe_title);
        textView.setTextSize(17.0f);
        textView.setTypeface(Typeface.DEFAULT_BOLD);
        textView.setTextColor(-854537);
        linearLayout.addView(textView);
        TextView textView2 = new TextView(this);
        textView2.setText(getString(R.string.safe_desc, new Object[]{Integer.valueOf(CrashGuard.lastAttempts(this))}));
        textView2.setTextSize(12.0f);
        textView2.setTextColor(-5655361);
        textView2.setLineSpacing(dp(4), 1.0f);
        textView2.setPadding(0, dp(8), 0, dp(16));
        linearLayout.addView(textView2);
        linearLayout.addView(button(getString(R.string.safe_reable), true, new View.OnClickListener() { // from class: com.clearblue.homedeck.DesktopActivity.10
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                CrashGuard.clearSafe(DesktopActivity.this);
                DesktopActivity.this.safeMode = false;
                DesktopActivity.this.buildDesk();
            }
        }));
        linearLayout.addView(button(getString(R.string.safe_open_system), false, new View.OnClickListener() { // from class: com.clearblue.homedeck.DesktopActivity.11
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                if (CrashGuard.startSystemLauncher(DesktopActivity.this)) {
                    return;
                }
                DesktopActivity desktopActivity = DesktopActivity.this;
                desktopActivity.toast(desktopActivity.getString(R.string.back_none));
            }
        }));
        FrameLayout.LayoutParams layoutParams = new FrameLayout.LayoutParams(Math.min(getResources().getDisplayMetrics().widthPixels - dp(48), dp(420)), -2);
        layoutParams.gravity = 17;
        this.root.addView(linearLayout, layoutParams);
    }

    private View button(String str, boolean z, View.OnClickListener onClickListener) {
        GradientDrawable round;
        TextView textView = new TextView(this);
        textView.setText(str);
        textView.setTextSize(12.5f);
        textView.setGravity(17);
        textView.setPadding(dp(16), dp(12), dp(16), dp(12));
        textView.setTypeface(Typeface.DEFAULT_BOLD);
        textView.setTextColor(z ? -15460321 : -1577230);
        if (z) {
            round = round(-1854852, 14, 0, 0);
        } else {
            round = round(352321535, 14, 872415231, 1);
        }
        textView.setBackground(round);
        textView.setOnClickListener(onClickListener);
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, -2);
        layoutParams.topMargin = dp(8);
        textView.setLayoutParams(layoutParams);
        return textView;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void buildDesk() {
        LinearLayout.LayoutParams layoutParams;
        this.safeMode = false;
        this.panelOpen = false;
        this.panel = null;
        this.panelScroll = null;
        this.scrim = null;
        this.paletteFade = null;
        this.recentsView = null;
        FrameLayout frameLayout = this.root;
        if (frameLayout != null) {
            frameLayout.removeAllViews();
        }
        this.pageViews.clear();
        this.sheet = null;
        this.sheetFolderId = null;
        this.focusPkg = null;
        FrameLayout frameLayout2 = new FrameLayout(this);
        this.root = frameLayout2;
        setContentView(frameLayout2);
        ImageView imageView = new ImageView(this);
        this.wallpaperView = imageView;
        imageView.setScaleType(ImageView.ScaleType.CENTER_CROP);
        this.wallpaperView.setVisibility(8);
        this.root.addView(this.wallpaperView, new FrameLayout.LayoutParams(-1, -1));
        View view = new View(this);
        this.wallpaperScrim = view;
        view.setBackgroundColor(-16777216);
        this.wallpaperScrim.setAlpha(0.0f);
        this.wallpaperScrim.setClickable(false);
        this.root.addView(this.wallpaperScrim, new FrameLayout.LayoutParams(-1, -1));
        this.landscape = getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
        LinearLayout linearLayout = new LinearLayout(this);
        this.workspace = linearLayout;
        linearLayout.setOrientation(this.landscape ? 1 : 0);
        this.root.addView(this.workspace, new FrameLayout.LayoutParams(-1, -1));
        FrameLayout frameLayout3 = new FrameLayout(this);
        this.contentHost = frameLayout3;
        // 横屏时 workspace 是纵向的，weight 作用于高度；宽度必须是 MATCH_PARENT，不能再用 0+weight。
        this.workspace.addView(frameLayout3, this.landscape
                ? new LinearLayout.LayoutParams(-1, 0, 1.0f)
                : new LinearLayout.LayoutParams(0, -1, 1.0f));
        Workspace workspace = new Workspace(this);
        this.pager = workspace;
        workspace.setLayoutSwipeEnabled(true);
        this.contentHost.addView(this.pager, new FrameLayout.LayoutParams(-1, -1));
        this.pager.setListener(new Workspace.Listener() { // from class: com.clearblue.homedeck.DesktopActivity.12
            @Override // com.clearblue.homedeck.Workspace.Listener
            public void onPageScrolled(int i, float f) {
                DesktopActivity.this.applyBackdrop(i, Math.min(i + 1, DesktopActivity.this.cfg.pageCount() - 1), f);
                DesktopActivity.this.dots.setData(DesktopActivity.this.cfg.pageCount(), i, f);
                if (DesktopActivity.this.sheet == null || DesktopActivity.this.railDriving) {
                    return;
                }
                DesktopActivity.this.closeFolder();
            }

            @Override // com.clearblue.homedeck.Workspace.Listener
            public void onPageSelected(int i) {
                DesktopActivity.this.cfg.current = i;
                DesktopActivity.this.cfg.save(DesktopActivity.this);
                DesktopActivity.this.recolorDock();
                DesktopActivity.this.applyBackdrop(i, i, 0.0f);
                DesktopActivity.this.dots.setData(DesktopActivity.this.cfg.pageCount(), i, 0.0f);
                if (DesktopActivity.this.railDriving) {
                    DesktopActivity.this.railDriving = false;
                } else {
                    DesktopActivity.this.clearFocus();
                    DesktopActivity.this.closeFolder();
                }
            }

            @Override
            public void onLayoutSwipe(int direction) {
                DesktopActivity.this.cycleDeskLayout(direction);
            }
        });
        LinearLayout linearLayout2 = new LinearLayout(this);
        this.bottomBar = linearLayout2;
        linearLayout2.setOrientation(1);
        this.bottomBar.setPadding(dp(14), 0, dp(14), dp(8));
        FrameLayout.LayoutParams layoutParams2 = new FrameLayout.LayoutParams(-1, -2);
        layoutParams2.gravity = 80;
        this.root.addView(this.bottomBar, layoutParams2);
        // 单页 + 左右滑切布局后，页码圆点已经没有意义，直接不再显示。
        this.dots = new PageDots(this);
        this.dots.setVisibility(View.GONE);
        HotseatView hotseatView = new HotseatView(this, new HotseatView.Host() { // from class: com.clearblue.homedeck.DesktopActivity.13
            @Override // com.clearblue.homedeck.HotseatView.Host
            public DeskConfig cfg() {
                return DesktopActivity.this.cfg;
            }

            @Override // com.clearblue.homedeck.HotseatView.Host
            public void openPanel() {
                DesktopActivity.this.openPanel();
            }

            @Override // com.clearblue.homedeck.HotseatView.Host
            public void openDrawer() {
                DesktopActivity.this.openDrawer();
            }

            @Override // com.clearblue.homedeck.HotseatView.Host
            public void openRecents() {
                DesktopActivity.this.openRecents();
            }

            @Override // com.clearblue.homedeck.HotseatView.Host
            public void openSearch() {
                DesktopActivity.this.openSearch();
            }

            @Override // com.clearblue.homedeck.HotseatView.Host
            public void backToSystem() {
                DesktopActivity.this.backToSystem();
            }

            @Override // com.clearblue.homedeck.HotseatView.Host
            public void launchApp(String str) {
                DesktopActivity.this.launchApp(str);
            }

            @Override // com.clearblue.homedeck.HotseatView.Host
            public void appMenu(String str) {
                DesktopActivity.this.showAppMenu(str);
            }
        });
        this.hotseat = hotseatView;
        this.bottomBar.addView(hotseatView, new LinearLayout.LayoutParams(-1, -2));
        buildDock();
        SidebarView sidebarView = new SidebarView(this);
        this.rail = sidebarView;
        sidebarView.setHorizontal(this.landscape);
        this.rail.setListener(new SidebarView.Listener() { // from class: com.clearblue.homedeck.DesktopActivity.14
            @Override // com.clearblue.homedeck.SidebarView.Listener
            public void onRailFocus(String str) {
                if ("__desk_tools".equals(str)) {
                    DesktopActivity.this.clearFocus();
                    DesktopActivity.this.closeFolder();
                    return;
                }
                DesktopActivity.this.focusOnApp(str);
            }

            @Override // com.clearblue.homedeck.SidebarView.Listener
            public void onRailLongPress(String str) {
                if ("__desk_tools".equals(str)) return;
                DesktopActivity.this.showAppMenu(str);
            }

            @Override // com.clearblue.homedeck.SidebarView.Listener
            public void onRailTap(String str) {
                if ("__desk_tools".equals(str)) {
                    DesktopActivity.this.openDeskTools("right");
                    return;
                }
                DesktopActivity.this.launchApp(str);
            }

            @Override // com.clearblue.homedeck.SidebarView.Listener
            public void onRailReorder(String str, String str2) {
                if (DesktopActivity.this.cfg.moveInRail(str, str2)) {
                    DesktopActivity.this.cfg.save(DesktopActivity.this);
                    DesktopActivity.this.rebuildRail();
                    DesktopActivity desktopActivity = DesktopActivity.this;
                    desktopActivity.toast(desktopActivity.getString(R.string.moved));
                }
            }
        });
        if (this.landscape) {
            layoutParams = new LinearLayout.LayoutParams(-1, railWidthPx());
        } else {
            layoutParams = new LinearLayout.LayoutParams(railWidthPx(), -1);
        }
        this.workspace.addView(this.rail, layoutParams);
        this.rail.setVisibility(this.cfg.railEnabled ? 0 : 8);
        if (!this.cfg.railEnabled) {
            layoutParams.width = 0;
        }
        TextView textView = new TextView(this);
        this.homeHint = textView;
        textView.setText(R.string.home_hint);
        this.homeHint.setTextSize(10.5f);
        this.homeHint.setTypeface(Typeface.DEFAULT_BOLD);
        this.homeHint.setTextColor(-854537);
        this.homeHint.setPadding(dp(12), dp(7), dp(12), dp(7));
        this.homeHint.setBackground(round(-870703064, 15, 872415231, 1));
        this.homeHint.setElevation(dp(2));
        this.homeHint.setOnClickListener(new View.OnClickListener() { // from class: com.clearblue.homedeck.DesktopActivity.15
            @Override // android.view.View.OnClickListener
            public void onClick(View view2) {
                DesktopActivity.this.requestRole();
            }
        });
        FrameLayout.LayoutParams layoutParams4 = new FrameLayout.LayoutParams(-2, -2);
        layoutParams4.gravity = 8388661;
        layoutParams4.topMargin = this.topInset + dp(8);
        layoutParams4.rightMargin = dp(12);
        this.root.addView(this.homeHint, layoutParams4);
        FrameLayout frameLayout4 = new FrameLayout(this);
        this.overlay = frameLayout4;
        this.root.addView(frameLayout4, new FrameLayout.LayoutParams(-1, -1));
        this.root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() { // from class: com.clearblue.homedeck.DesktopActivity.16
            @Override // android.view.View.OnApplyWindowInsetsListener
            public WindowInsets onApplyWindowInsets(View view2, WindowInsets windowInsets) {
                int top = windowInsets.getSystemWindowInsetTop();
                int bottom = windowInsets.getSystemWindowInsetBottom();
                DesktopActivity.this.topInset = top;
                if (DesktopActivity.this.workspace != null) {
                    DesktopActivity.this.workspace.setPadding(0, top, 0, bottom);
                }
                DesktopActivity.this.bottomBar.setPadding(DesktopActivity.this.dp(14), 0, DesktopActivity.this.dp(14), DesktopActivity.this.dp(6));
                Iterator<CellLayout> it = DesktopActivity.this.pageViews.iterator();
                while (it.hasNext()) {
                    it.next().setTopInset(0);
                }
                if (DesktopActivity.this.homeHint != null) {
                    FrameLayout.LayoutParams layoutParams5 = (FrameLayout.LayoutParams) DesktopActivity.this.homeHint.getLayoutParams();
                    layoutParams5.topMargin = top + DesktopActivity.this.dp(8);
                    DesktopActivity.this.homeHint.setLayoutParams(layoutParams5);
                }
                DesktopActivity.this.rail.setPadding(0, 0, 0, 0);
                if (DesktopActivity.this.panel != null) {
                    DesktopActivity.this.panel.setPadding(DesktopActivity.this.dp(20), DesktopActivity.this.dp(14), DesktopActivity.this.dp(20), bottom + DesktopActivity.this.dp(14));
                }
                DesktopActivity.this.applySafeArea();
                return windowInsets;
            }
        });
        if (this.cfg.pageCount() > 1 && this.cfg.page(this.cfg.current).items.isEmpty()) {
            for (int pi = 0; pi < this.cfg.pageCount(); pi++) {
                if (!this.cfg.page(pi).items.isEmpty()) {
                    this.cfg.current = pi;
                    break;
                }
            }
        }
        rebuildAllPages(this.cfg.current);
        // 横竖屏重建后，等 Workspace 真正拿到新宽度再对齐一次当前页，避免页被滚到屏外看起来“没有窗口”。
        this.pager.post(new Runnable() {
            @Override public void run() {
                if (DesktopActivity.this.pager != null) {
                    DesktopActivity.this.pager.requestLayout();
                    DesktopActivity.this.pager.scrollToPage(DesktopActivity.this.cfg.current, false);
                }
            }
        });
        // 部分机型在 onConfigurationChanged 后第一帧仍用旧宽度测量，延迟再重建一次，横屏不再出现空白工作区。
        this.root.postDelayed(new Runnable() {
            @Override public void run() {
                if (DesktopActivity.this.root != null && DesktopActivity.this.pager != null) {
                    DesktopActivity.this.rebuildAllPages(DesktopActivity.this.cfg.current);
                    DesktopActivity.this.pager.scrollToPage(DesktopActivity.this.cfg.current, false);
                    DesktopActivity.this.applySafeArea();
                }
            }
        }, 420);
        updateHomeHint();
        applyWallpaper();
        this.ticker.removeCallbacks(this.clockTick);
        this.ticker.post(this.clockTick);
        this.ticker.removeCallbacks(this.healthyTask);
        this.ticker.postDelayed(this.healthyTask, 15000L);
        if (this.cfg.introSeen) {
            return;
        }
        this.root.post(new Runnable() { // from class: com.clearblue.homedeck.DesktopActivity.17
            @Override // java.lang.Runnable
            public void run() {
                DesktopActivity.this.showIntro();
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void showIntro() {
        DeskConfig deskConfig = this.cfg;
        if (deskConfig == null || deskConfig.introSeen || this.root == null || isFinishing()) {
            return;
        }
        final FrameLayout frameLayout = new FrameLayout(this);
        frameLayout.setBackgroundColor(-1207959552);
        frameLayout.setClickable(true);
        frameLayout.setOnClickListener(new View.OnClickListener() { // from class: com.clearblue.homedeck.DesktopActivity.18
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
            }
        });
        int paletteIndex = paletteIndex();
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        linearLayout.setPadding(dp(REQ_IMPORT), dp(20), dp(REQ_IMPORT), dp(16));
        linearLayout.setBackground(round(Palette.c(paletteIndex, 2), 20, Palette.c(paletteIndex, 7), 1));
        linearLayout.setClickable(true);
        TextView textView = new TextView(this);
        textView.setText(R.string.intro_title);
        textView.setTextSize(18.0f);
        textView.setTypeface(Typeface.DEFAULT_BOLD);
        textView.setTextColor(Palette.readable(Palette.c(paletteIndex, 3), Palette.c(paletteIndex, 2)));
        linearLayout.addView(textView);
        TextView textView2 = new TextView(this);
        textView2.setText(R.string.intro_body);
        textView2.setTextSize(12.0f);
        textView2.setLineSpacing(dp(5), 1.0f);
        textView2.setTextColor(Palette.c(paletteIndex, 4));
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, -2);
        layoutParams.topMargin = dp(12);
        linearLayout.addView(textView2, layoutParams);
        TextView textView3 = new TextView(this);
        textView3.setText(R.string.intro_ok);
        textView3.setTextSize(13.0f);
        textView3.setTypeface(Typeface.DEFAULT_BOLD);
        textView3.setGravity(17);
        textView3.setTextColor(Palette.onAccent(Palette.c(paletteIndex, 5)));
        textView3.setPadding(dp(16), dp(11), dp(16), dp(11));
        textView3.setBackground(round(Palette.c(paletteIndex, 5), 14, 0, 0));
        LinearLayout.LayoutParams layoutParams2 = new LinearLayout.LayoutParams(-1, -2);
        layoutParams2.topMargin = dp(18);
        linearLayout.addView(textView3, layoutParams2);
        textView3.setOnClickListener(new View.OnClickListener() { // from class: com.clearblue.homedeck.DesktopActivity.19
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                DesktopActivity.this.cfg.introSeen = true;
                DesktopActivity.this.cfg.save(DesktopActivity.this);
                DesktopActivity.this.root.removeView(frameLayout);
            }
        });
        FrameLayout.LayoutParams layoutParams3 = new FrameLayout.LayoutParams(-1, -2);
        layoutParams3.gravity = 17;
        layoutParams3.leftMargin = dp(REQ_IMPORT);
        layoutParams3.rightMargin = dp(REQ_IMPORT);
        frameLayout.addView(linearLayout, layoutParams3);
        this.root.addView(frameLayout, new FrameLayout.LayoutParams(-1, -1));
    }

    private int railWidthPx() {
        if (this.cfg.railEnabled) {
            return dp(this.cfg.railWidthDp);
        }
        return 0;
    }

    void attachWidget(FrameLayout frameLayout, int i) {
        if (frameLayout == null) {
            return;
        }
        frameLayout.removeAllViews();
        for (Integer num : this.cfg.page(i).widgetIds) {
            if (num != null && num.intValue() >= 0) {
                attachOneWidget(frameLayout, num.intValue());
            }
        }
    }

    private void attachOneWidget(FrameLayout frameLayout, int i) {
        AppWidgetHost appWidgetHost;
        try {
            AppWidgetHostView appWidgetHostView = this.widgetViews.get(Integer.valueOf(i));
            if (appWidgetHostView == null) {
                AppWidgetProviderInfo appWidgetInfo = AppWidgetManager.getInstance(this).getAppWidgetInfo(i);
                if (appWidgetInfo != null && (appWidgetHost = this.widgetHost) != null) {
                    AppWidgetHostView createView = appWidgetHost.createView(this, i, appWidgetInfo);
                    createView.setAppWidget(i, appWidgetInfo);
                    this.widgetViews.put(Integer.valueOf(i), createView);
                    appWidgetHostView = createView;
                }
                return;
            }
            if (appWidgetHostView.getParent() instanceof ViewGroup) {
                ((ViewGroup) appWidgetHostView.getParent()).removeView(appWidgetHostView);
            }
            frameLayout.addView(appWidgetHostView, new FrameLayout.LayoutParams(-1, -2));
        } catch (Throwable unused) {
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void addWidget() {
        try {
            final List<AppWidgetProviderInfo> installedProviders = AppWidgetManager.getInstance(this).getInstalledProviders();
            if (installedProviders.isEmpty()) {
                toast(getString(R.string.widget_none));
                return;
            }
            String[] strArr = new String[installedProviders.size()];
            PackageManager packageManager = getPackageManager();
            for (int i = 0; i < installedProviders.size(); i++) {
                String loadLabel = installedProviders.get(i).loadLabel(packageManager);
                strArr[i] = loadLabel == null ? installedProviders.get(i).provider.flattenToShortString() : loadLabel.toString();
            }
            new HdDialog.Builder(this).setTitle(R.string.widget_pick).setItems(strArr, new DialogInterface.OnClickListener() { // from class: com.clearblue.homedeck.DesktopActivity.20
                @Override // android.content.DialogInterface.OnClickListener
                public void onClick(DialogInterface dialogInterface, int i2) {
                    boolean z;
                    AppWidgetProviderInfo appWidgetProviderInfo = (AppWidgetProviderInfo) installedProviders.get(i2);
                    DesktopActivity.this.pendingProvider = appWidgetProviderInfo;
                    int allocateAppWidgetId = DesktopActivity.this.widgetHost == null ? -1 : DesktopActivity.this.widgetHost.allocateAppWidgetId();
                    if (allocateAppWidgetId >= 0) {
                        DesktopActivity.this.pendingWidgetId = allocateAppWidgetId;
                        try {
                            z = AppWidgetManager.getInstance(DesktopActivity.this).bindAppWidgetIdIfAllowed(allocateAppWidgetId, appWidgetProviderInfo.provider);
                        } catch (Throwable unused) {
                            z = false;
                        }
                        if (z) {
                            DesktopActivity.this.configureOrPlace(allocateAppWidgetId, appWidgetProviderInfo);
                            return;
                        }
                        Intent intent = new Intent("android.appwidget.action.APPWIDGET_BIND");
                        intent.putExtra("appWidgetId", allocateAppWidgetId);
                        intent.putExtra("appWidgetProvider", appWidgetProviderInfo.provider);
                        try {
                            DesktopActivity.this.startActivityForResult(intent, DesktopActivity.REQ_WIDGET_BIND);
                            return;
                        } catch (Throwable unused2) {
                            DesktopActivity desktopActivity = DesktopActivity.this;
                            desktopActivity.toast(desktopActivity.getString(R.string.widget_failed));
                            return;
                        }
                    }
                    DesktopActivity desktopActivity2 = DesktopActivity.this;
                    desktopActivity2.toast(desktopActivity2.getString(R.string.widget_failed));
                }
            }).setNegativeButton(android.R.string.cancel, null).show();
        } catch (Throwable unused) {
            toast(getString(R.string.widget_failed));
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void configureOrPlace(int i, AppWidgetProviderInfo appWidgetProviderInfo) {
        if (appWidgetProviderInfo != null && appWidgetProviderInfo.configure != null) {
            Intent intent = new Intent("android.appwidget.action.APPWIDGET_CONFIGURE");
            intent.setComponent(appWidgetProviderInfo.configure);
            intent.putExtra("appWidgetId", i);
            try {
                startActivityForResult(intent, REQ_WIDGET_CONFIGURE);
                return;
            } catch (Throwable unused) {
            }
        }
        placeWidget(i);
    }

    private void placeWidget(int i) {
        DeskConfig.Page page = this.cfg.page(this.pager.currentPage());
        if (!page.widgetIds.contains(Integer.valueOf(i))) {
            page.widgetIds.add(Integer.valueOf(i));
        }
        this.cfg.save(this);
        rebuildAllPages(this.pager.currentPage());
        toast(getString(R.string.widget_added));
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void applyWallpaper() {
        if (this.wallpaperView == null) {
            return;
        }
        if (this.cfg.wallpaperUri == null) {
            this.wallpaperView.setVisibility(8);
            this.wallpaperView.setImageDrawable(null);
            View view = this.wallpaperScrim;
            if (view != null) {
                view.setAlpha(0.0f);
            }
            this.loadedWallpaper = null;
            if (this.cfg.liveWallpaper) {
                // 把系统/动态壁纸插件当前画面取出来，用自己的 CENTER_CROP 铺满，横屏不再是竖图夹黑边。
                try {
                    android.graphics.drawable.Drawable d = WallpaperManager.getInstance(this).getDrawable();
                    if (d != null) {
                        this.wallpaperView.setImageDrawable(d);
                        this.wallpaperView.setVisibility(0);
                    }
                } catch (Throwable ignored) {
                }
            }
            return;
        }
        this.wallpaperView.setVisibility(0);
        View view2 = this.wallpaperScrim;
        if (view2 != null) {
            view2.setAlpha(Math.min(0.8f, this.cfg.wallpaperDim / 100.0f));
        }
        applyWallpaperBlur();
        final String str = this.cfg.wallpaperUri;
        if (str.equals(this.loadedWallpaper)) {
            return;
        }
        new Thread(new Runnable() { // from class: com.clearblue.homedeck.DesktopActivity.21
            @Override // java.lang.Runnable
            public void run() {
                final Bitmap decodeWallpaper = DesktopActivity.this.decodeWallpaper(str);
                DesktopActivity.this.runOnUiThread(new Runnable() { // from class: com.clearblue.homedeck.DesktopActivity.21.1
                    @Override // java.lang.Runnable
                    public void run() {
                        if (DesktopActivity.this.cfg.wallpaperUri == null || !DesktopActivity.this.cfg.wallpaperUri.equals(str) || decodeWallpaper == null) {
                            return;
                        }
                        DesktopActivity.this.wallpaperView.setImageBitmap(decodeWallpaper);
                        DesktopActivity.this.loadedWallpaper = str;
                        DesktopActivity.this.applyWallpaperBlur();
                    }
                });
            }
        }).start();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void applyWallpaperBlur() {
        if (this.wallpaperView != null && Build.VERSION.SDK_INT >= 31) {
            try {
                if (this.cfg.wallpaperBlur) {
                    this.wallpaperView.setRenderEffect(RenderEffect.createBlurEffect(dp(18), dp(18), Shader.TileMode.CLAMP));
                } else {
                    this.wallpaperView.setRenderEffect(null);
                }
            } catch (Throwable unused) {
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public Bitmap decodeWallpaper(String str) {
        try {
            InputStream openInputStream = getContentResolver().openInputStream(Uri.parse(str));
            if (openInputStream == null) {
                return null;
            }
            BitmapFactory.Options options = new BitmapFactory.Options();
            int i = 1;
            options.inJustDecodeBounds = true;
            BitmapFactory.decodeStream(openInputStream, null, options);
            openInputStream.close();
            while (options.outWidth / i > 1440) {
                i *= 2;
            }
            InputStream openInputStream2 = getContentResolver().openInputStream(Uri.parse(str));
            BitmapFactory.Options options2 = new BitmapFactory.Options();
            options2.inSampleSize = i;
            Bitmap decodeStream = BitmapFactory.decodeStream(openInputStream2, null, options2);
            if (openInputStream2 != null) {
                openInputStream2.close();
            }
            return decodeStream;
        } catch (Throwable unused) {
            return null;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void applyRailSize() {
        SidebarView sidebarView = this.rail;
        if (sidebarView == null) {
            return;
        }
        boolean z = sidebarView.getVisibility() == 0;
        LinearLayout.LayoutParams layoutParams = (LinearLayout.LayoutParams) this.rail.getLayoutParams();
        if (this.landscape) {
            layoutParams.width = -1;
            layoutParams.height = railWidthPx();
        } else {
            layoutParams.width = railWidthPx();
            layoutParams.height = -1;
        }
        this.rail.setLayoutParams(layoutParams);
        this.rail.setVisibility(this.cfg.railEnabled ? 0 : 8);
        this.workspace.requestLayout();
        if (!this.cfg.railEnabled || z) {
            return;
        }
        rebuildRail();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void rebuildAllPages(int i) {
        this.pageViews.clear();
        ArrayList arrayList = new ArrayList();
        int baseIndex = Math.max(0, Math.min(i, this.cfg.pageCount() - 1));
        DeskConfig.Page merged = buildMergedPage(baseIndex);
        CellLayout cellLayout = new CellLayout(this, baseIndex, this.deskHost);
        cellLayout.setDataPage(merged);
        cellLayout.setLayoutStyle(this.cfg.deskLayout);
        cellLayout.bind();
        this.pageViews.add(cellLayout);
        arrayList.add(cellLayout);
        // 其它页仍保留占位视图，供按配置页索引遍历的旧逻辑使用；它们不挂到 Workspace。
        for (int pi = 1; pi < this.cfg.pageCount(); pi++) {
            CellLayout dummy = new CellLayout(this, pi, this.deskHost);
            dummy.setLayoutStyle(this.cfg.deskLayout);
            dummy.bind();
            this.pageViews.add(dummy);
        }
        this.dots.setData(1, 0, 0.0f);
        this.pager.bind(arrayList, 0);
        // 合并成单页后 current 固定 0，避免其它按 pageViews.get(current) 取视图的地方越界。
        this.cfg.current = 0;
        applyBackdrop(this.cfg.current, this.cfg.current, 0.0f);
        recolorDock();
        FrameLayout frameLayout = this.root;
        if (frameLayout != null) {
            frameLayout.requestApplyInsets();
        }
        rebuildRail();
        if (this.focusPkg != null) {
            this.pageViews.get(this.cfg.current).setFocus(this.focusPkg);
        }
    }

    private void showAppScopeLoading() {
        if (this.appSwitchDialog != null && this.appSwitchDialog.isShowing()) return;
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.HORIZONTAL);
        body.setGravity(Gravity.CENTER_VERTICAL);
        body.setPadding(0, dp(10), 0, dp(6));
        ProgressBar bar = new ProgressBar(this);
        bar.setIndeterminate(true);
        try {
            bar.getIndeterminateDrawable().setColorFilter(
                    Palette.c(paletteIndex(), 5), PorterDuff.Mode.SRC_IN);
        } catch (Throwable ignored) {
        }
        body.addView(bar, new LinearLayout.LayoutParams(dp(28), dp(28)));
        TextView msg = new TextView(this);
        msg.setText("正在切换应用，请稍候…");
        msg.setTextSize(13);
        msg.setTextColor(Palette.c(paletteIndex(), 3));
        msg.setPadding(dp(12), 0, 0, 0);
        body.addView(msg, new LinearLayout.LayoutParams(-1, -2));
        this.appSwitchDialog = new HdDialog.Builder(this)
                .setTitle("正在切换")
                .setView(body)
                .setCancelable(false)
                .show();
    }

    private void dismissAppScopeLoading(long delay) {
        if (this.appSwitchDialog == null) return;
        final HdDialog d = this.appSwitchDialog;
        this.appSwitchDialog = null;
        this.root.postDelayed(new Runnable() {
            @Override public void run() {
                try { if (d.isShowing()) d.dismiss(); } catch (Throwable ignored) {}
            }
        }, delay);
    }

    private void ensureSystemApps() {
        if (this.cfg == null) return;
        if (this.cfg.appScope != 1) {
            if (!this.systemDefaultIcons.isEmpty()) {
                this.systemDefaultIcons = new HashSet<>();
                IconCache.setDefaultPkgs(this.systemDefaultIcons);
            }
            return;
        }
        if (this.systemAppsLoaded || this.systemAppsLoading) return;
        this.systemAppsLoading = true;
        LoaderTask.loadSystem(this, new LoaderTask.Callback() {
            @Override public void onLoaded(List<AppInfo> apps) {
                systemAppsLoading = false;
                systemAppsLoaded = true;
                systemItems.clear();
                Set<String> defaults = new HashSet<>();
                for (AppInfo a : apps) {
                    systemItems.add(DeskConfig.DeskItem.app(a.pkg));
                    if (a.noIcon) defaults.add(a.pkg);
                }
                systemDefaultIcons = defaults;
                IconCache.setDefaultPkgs(systemDefaultIcons);
                refreshGrids();
                rebuildRail();
                dismissAppScopeLoading(0);
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void refreshGrids() {
        if (!this.pageViews.isEmpty()) {
            this.pageViews.get(0).setDataPage(buildMergedPage(this.cfg.current));
        }
        for (int i = 1; i < this.pageViews.size(); i++) {
            this.pageViews.get(i).rebuildGrid();
        }
    }

    private DeskConfig.Page buildMergedPage(int baseIndex) {
        DeskConfig.Page base = this.cfg.page(baseIndex);
        DeskConfig.Page merged = new DeskConfig.Page();
        merged.cols = base.cols;
        merged.iconDp = layoutIconDp(this.cfg.deskLayout);
        merged.radiusDp = base.radiusDp;
        merged.labelSp = base.labelSp;
        merged.palette = base.palette;
        merged.clock = base.clock;
        merged.hideLabels = base.hideLabels;
        merged.name = base.name;
        Set<String> seen = new HashSet<>();
        if (this.cfg.appScope == 1) {
            if (this.systemAppsLoaded) {
                for (DeskConfig.DeskItem item : this.systemItems) {
                    if (seen.add("A:" + item.pkg)) merged.items.add(item);
                }
            }
            return merged;
        }
        for (int pi = 0; pi < this.cfg.pageCount(); pi++) {
            for (DeskConfig.DeskItem item : this.cfg.page(pi).items) {
                if (item.isFolder()) {
                    // 文件夹功能已移除，旧文件夹直接展开成普通应用。
                    for (String pkg : item.apps()) {
                        DeskConfig.DeskItem app = DeskConfig.DeskItem.app(pkg);
                        if (seen.add("A:" + pkg)) merged.items.add(app);
                    }
                } else if (seen.add("A:" + item.pkg)) {
                    merged.items.add(item);
                }
            }
        }
        return merged;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void rebuildRail() {
        if (this.rail == null || !this.cfg.railEnabled) {
            return;
        }
        String str = this.focusPkg;
        if (str != null && this.cfg.locate(str) == null && this.cfg.appScope != 1) {
            str = null;
        }
        this.rail.setColors(Palette.c(paletteIndex(), 5), withAlpha(Palette.c(paletteIndex(), 2), 242), Palette.c(paletteIndex(), 7), withAlpha(Palette.c(paletteIndex(), 4), 136));
        // 侧栏保留当前显示模式下的应用；最上面单独放一个“桌面功能”入口。
        List<DeskConfig.Flat> flats = new ArrayList<>();
        if (this.cfg.appScope == 1) {
            if (this.systemAppsLoaded) {
                for (DeskConfig.DeskItem item : this.systemItems) {
                    flats.add(new DeskConfig.Flat(item.pkg, -1, null));
                }
            }
        } else {
            flats.addAll(this.cfg.flatten());
        }
        flats.add(0, new DeskConfig.Flat("__desk_tools", -1, null));
        this.rail.bind(flats, str);
        if (str != null) {
            this.rail.refreshFocus(str);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void onPackageRemoved(String str) {
        if (this.cfg.removeAppEverywhere(str)) {
            IconCache.forget(str);
            this.cfg.save(this);
            refreshGrids();
            rebuildRail();
            clearFocus();
            closeFolder();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void focusOnApp(String str) {
        this.focusPkg = str;
        if (str == null) {
            clearFocus();
            closeFolder();
            return;
        }
        int[] locate = this.cfg.locate(str);
        if (locate == null && this.cfg.appScope != 1) {
            clearFocus();
            closeFolder();
            return;
        }
        Iterator<CellLayout> it = this.pageViews.iterator();
        while (it.hasNext()) {
            it.next().setFocus(str);
        }
        if (!this.pageViews.isEmpty()) {
            this.pageViews.get(0).revealApp(str);
        }
        closeFolder();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void clearFocus() {
        this.focusPkg = null;
        Iterator<CellLayout> it = this.pageViews.iterator();
        while (it.hasNext()) {
            it.next().setFocus(null);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void showFolder(final DeskConfig.DeskItem deskItem, String str) {
        final int pageOfFolder = this.cfg.pageOfFolder(deskItem.id);
        int paletteIndex = pageOfFolder >= 0 ? this.cfg.page(pageOfFolder).palette : paletteIndex();
        if (this.sheet != null && deskItem.id.equals(this.sheetFolderId)) {
            this.sheet.setFocus(str);
            return;
        }
        closeFolder();
        this.sheetFolderId = deskItem.id;
        String folderPath = this.cfg.folderPath(deskItem.id);
        if (folderPath == null || folderPath.isEmpty()) {
            folderPath = (deskItem.name == null || deskItem.name.isEmpty()) ? getString(R.string.folder_default) : deskItem.name;
        }
        FolderSheetView folderSheetView = new FolderSheetView(this, folderPath, deskItem.children, deskItem.subs, paletteIndex, 4, 52, 11, 16, new FolderSheetView.Callback() { // from class: com.clearblue.homedeck.DesktopActivity.22
            @Override // com.clearblue.homedeck.FolderSheetView.Callback
            public void onLaunch(String str2) {
                DesktopActivity.this.closeFolder();
                DesktopActivity.this.launchApp(str2);
            }

            @Override // com.clearblue.homedeck.FolderSheetView.Callback
            public void onDismiss() {
                DesktopActivity.this.closeFolder();
            }

            @Override // com.clearblue.homedeck.FolderSheetView.Callback
            public void onItemLongPress(String str2) {
                DesktopActivity.this.folderItemMenu(str2);
            }

            @Override // com.clearblue.homedeck.FolderSheetView.Callback
            public void onRename() {
                DesktopActivity.this.closeFolder();
                DesktopActivity.this.renameFolderDialog(deskItem);
            }

            @Override // com.clearblue.homedeck.FolderSheetView.Callback
            public void onAddApps() {
                Intent intent = new Intent(DesktopActivity.this, (Class<?>) AppPickerActivity.class);
                int i = pageOfFolder;
                if (i < 0) {
                    i = DesktopActivity.this.pager.currentPage();
                }
                intent.putExtra("page", i);
                intent.putExtra("folder", deskItem.id);
                DesktopActivity.this.startActivity(intent);
            }

            @Override // com.clearblue.homedeck.FolderSheetView.Callback
            public void onOpenFolder(DeskConfig.DeskItem deskItem2) {
                DesktopActivity.this.showFolder(deskItem2, null);
            }

            @Override // com.clearblue.homedeck.FolderSheetView.Callback
            public void onFolderLongPress(DeskConfig.DeskItem deskItem2) {
                DesktopActivity.this.folderMenu(deskItem2);
            }

            @Override // com.clearblue.homedeck.FolderSheetView.Callback
            public void onDissolve() {
                int pageOfFolder2 = DesktopActivity.this.cfg.pageOfFolder(deskItem.id);
                DesktopActivity.this.closeFolder();
                if (pageOfFolder2 >= 0) {
                    DesktopActivity.this.cfg.dissolveFolder(deskItem.id, pageOfFolder2);
                    DesktopActivity.this.cfg.save(DesktopActivity.this);
                    DesktopActivity.this.rebuildAllPages(pageOfFolder2);
                }
            }
        });
        this.sheet = folderSheetView;
        this.contentHost.addView(folderSheetView, new FrameLayout.LayoutParams(-1, -1));
        this.sheet.setFocus(str);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void closeFolder() {
        final FolderSheetView folderSheetView = this.sheet;
        if (folderSheetView == null) {
            return;
        }
        this.sheet = null;
        this.sheetFolderId = null;
        folderSheetView.animate().alpha(0.0f).setDuration(140L).withEndAction(new Runnable() { // from class: com.clearblue.homedeck.DesktopActivity.23
            @Override // java.lang.Runnable
            public void run() {
                if (DesktopActivity.this.contentHost != null) {
                    DesktopActivity.this.contentHost.removeView(folderSheetView);
                }
            }
        }).start();
    }

    /** 用屏幕坐标再兜底一次安全区：部分 ROM 在去掉 NO_LIMITS 后仍把内容画到状态栏下面。 */
    private void applySafeArea() {
        if (this.root == null || this.workspace == null) return;
        int[] loc = new int[2];
        this.root.getLocationOnScreen(loc);
        int status = dimen("status_bar_height");
        int nav = dimen("navigation_bar_height");
        int screenH = getResources().getDisplayMetrics().heightPixels;
        int top = Math.max(0, status - loc[1]);
        int bottom = Math.max(0, loc[1] + this.root.getHeight() - (screenH - nav));
        this.workspace.setPadding(0, top, 0, bottom);
        this.bottomBar.setPadding(dp(14), 0, dp(14), dp(6));
        FrameLayout.LayoutParams blp = (FrameLayout.LayoutParams) this.bottomBar.getLayoutParams();
        if (blp != null) {
            blp.bottomMargin = bottom + (this.landscape ? railWidthPx() : 0);
            this.bottomBar.setLayoutParams(blp);
        }
    }

    private int dimen(String name) {
        try {
            int id = getResources().getIdentifier(name, "dimen", "android");
            return id == 0 ? 0 : getResources().getDimensionPixelSize(id);
        } catch (Throwable t) {
            return 0;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void applyBackdrop(int i, int i2, float f) {
        if (this.root == null) {
            return;
        }
        if (this.cfg.liveWallpaper && this.cfg.wallpaperUri == null
                && this.wallpaperView != null && this.wallpaperView.getDrawable() != null) {
            // 已经把系统/动态壁纸的当前画面铺进 wallpaperView，根布局保持透明。
            this.root.setBackgroundColor(0);
        } else {
            this.root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{Palette.blend(Palette.c(i, 0), Palette.c(i2, 0), f), Palette.blend(Palette.c(i, 1), Palette.c(i2, 1), f)}));
        }
        boolean z = Palette.isLight(i) || Palette.isLight(i2);
        int systemUiVisibility = this.root.getSystemUiVisibility();
        this.root.setSystemUiVisibility(z ? systemUiVisibility | 8208 : systemUiVisibility & (-8209));
    }

    private int paletteIndex() {
        return this.cfg.page().palette;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void buildDock() {
        HotseatView hotseatView = this.hotseat;
        if (hotseatView != null) {
            hotseatView.rebuild();
            recolorDock();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void openDrawer() {
        Intent intent = new Intent(this, (Class<?>) DrawerActivity.class);
        intent.putExtra("page", this.pager.currentPage());
        try {
            startActivity(intent);
        } catch (Throwable unused) {
            toast(getString(R.string.widget_failed));
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void recolorDock() {
        if (this.hotseat == null) {
            return;
        }
        int paletteIndex = paletteIndex();
        this.hotseat.recolor(Palette.c(paletteIndex, 5), Palette.readable(Palette.c(paletteIndex, 3), Palette.c(paletteIndex, 0)), withAlpha(Palette.c(paletteIndex, 2), 230), Palette.c(paletteIndex, 7));
    }

    private static String itemKey(DeskConfig.DeskItem deskItem) {
        StringBuilder sb;
        String str;
        if (deskItem == null) {
            return "";
        }
        if (deskItem.isFolder()) {
            sb = new StringBuilder("F:");
            str = deskItem.id;
        } else {
            sb = new StringBuilder("A:");
            str = deskItem.pkg;
        }
        return sb.append(str).toString();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handlePageDrop(CellLayout cellLayout, float f, float f2) {
        int itemIndex;
        this.drag.handled = true;
        cellLayout.clearHighlight();
        if (this.drag.active()) {
            final Map<String, RectF> captureRects = cellLayout.captureRects();
            int indexAt = cellLayout.configIndexAt(f, f2);
            if (this.drag.from == cellLayout.index && (itemIndex = this.cfg.itemIndex(cellLayout.index, this.drag.pkg)) >= 0 && itemIndex < indexAt) {
                indexAt--;
            }
            this.cfg.insertApp(cellLayout.index, indexAt, this.drag.pkg);
            this.cfg.save(this);
            this.drag.clear();
            final int i = cellLayout.index;
            this.pager.post(new Runnable() { // from class: com.clearblue.homedeck.DesktopActivity.24
                @Override // java.lang.Runnable
                public void run() {
                    DesktopActivity.this.rebuildAllPages(i);
                    DesktopActivity.this.pager.post(new Runnable() { // from class: com.clearblue.homedeck.DesktopActivity.24.1
                        @Override // java.lang.Runnable
                        public void run() {
                            if (i < 0 || i >= DesktopActivity.this.pageViews.size()) {
                                return;
                            }
                            ((CellLayout) DesktopActivity.this.pageViews.get(i)).animateFrom(captureRects);
                        }
                    });
                    DesktopActivity desktopActivity = DesktopActivity.this;
                    desktopActivity.toast(desktopActivity.getString(R.string.moved));
                }
            });
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void beginDrag(String str, int i, View view) {
        this.drag.begin(str, i);
        try {
            view.startDragAndDrop(ClipData.newPlainText("pkg", str), new View.DragShadowBuilder(view), null, 0);
        } catch (Throwable unused) {
            this.drag.clear();
        }
        FrameLayout frameLayout = this.root;
        if (frameLayout != null) {
            frameLayout.setOnDragListener(new View.OnDragListener() { // from class: com.clearblue.homedeck.DesktopActivity.25
                @Override // android.view.View.OnDragListener
                public boolean onDrag(View view2, DragEvent dragEvent) {
                    if (dragEvent.getAction() != 4 || DesktopActivity.this.drag.handled || DesktopActivity.this.drag.pkg == null) {
                        return true;
                    }
                    String str2 = DesktopActivity.this.drag.pkg;
                    DesktopActivity.this.drag.clear();
                    DesktopActivity.this.showAppMenu(str2);
                    return true;
                }
            });
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void showAppMenu(final String str) {
        String label = IconCache.label(getPackageManager(), str);
        Iterator<DeskConfig.Page> it = this.cfg.pages.iterator();
        while (it.hasNext()) {
            for (DeskConfig.DeskItem deskItem : it.next().items) {
                if (deskItem.type == 0 && str.equals(deskItem.pkg) && deskItem.label != null && !deskItem.label.isEmpty()) {
                    label = deskItem.label;
                }
            }
        }
        new HdDialog.Builder(this).setTitle(label).setItems(new String[]{getString(R.string.menu_open), getString(R.string.menu_rename), getString(R.string.menu_remove), getString(R.string.menu_info), getString(R.string.menu_uninstall), getString(R.string.menu_up), getString(R.string.menu_down), getString(R.string.menu_top), getString(R.string.menu_bottom)}, new DialogInterface.OnClickListener() { // from class: com.clearblue.homedeck.DesktopActivity.26
            @Override // android.content.DialogInterface.OnClickListener
            public void onClick(DialogInterface dialogInterface, int i) {
                boolean moveInContainerToEdge;
                if (i >= 5) {
                    if (i == 5) {
                        moveInContainerToEdge = DesktopActivity.this.cfg.moveInContainer(str, -1);
                    } else if (i == 6) {
                        moveInContainerToEdge = DesktopActivity.this.cfg.moveInContainer(str, 1);
                    } else {
                        moveInContainerToEdge = DesktopActivity.this.cfg.moveInContainerToEdge(str, i == 7);
                    }
                    if (moveInContainerToEdge) {
                        DesktopActivity.this.cfg.save(DesktopActivity.this);
                        DesktopActivity desktopActivity = DesktopActivity.this;
                        desktopActivity.rebuildAllPages(desktopActivity.pager.currentPage());
                        DesktopActivity.this.rebuildRail();
                        DesktopActivity desktopActivity2 = DesktopActivity.this;
                        desktopActivity2.toast(desktopActivity2.getString(R.string.moved));
                        return;
                    }
                    return;
                }
                if (i == 0) {
                    DesktopActivity.this.launchApp(str);
                    return;
                }
                if (i == 1) {
                    DesktopActivity.this.renameAppDialog(str);
                    return;
                }
                if (i == 2) {
                    DesktopActivity.this.removeWithUndo(str);
                } else if (i == 3) {
                    DesktopActivity.this.openAppInfo(str);
                } else {
                    DesktopActivity.this.uninstallApp(str);
                }
            }
        }).show();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void openAppInfo(String str) {
        try {
            startActivity(new Intent("android.settings.APPLICATION_DETAILS_SETTINGS", Uri.parse("package:" + str)));
        } catch (Throwable unused) {
            toast(str);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void uninstallApp(String str) {
        try {
            startActivity(new Intent("android.intent.action.DELETE", Uri.parse("package:" + str)));
        } catch (Throwable unused) {
            toast(str);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void renameAppDialog(final String str) {
        final EditText editText = new EditText(this);
        editText.setSingleLine(true);
        editText.setHint(IconCache.label(getPackageManager(), str));
        String customLabel = DeskConfig.customLabel(str);
        if (customLabel != null && !customLabel.isEmpty()) {
            editText.setText(customLabel);
        }
        new HdDialog.Builder(this).setTitle(R.string.menu_rename).setView(editText).setPositiveButton(android.R.string.ok, new DialogInterface.OnClickListener() { // from class: com.clearblue.homedeck.DesktopActivity.28
            @Override // android.content.DialogInterface.OnClickListener
            public void onClick(DialogInterface dialogInterface, int i) {
                String trim = editText.getText().toString().trim();
                DeskConfig deskConfig = DesktopActivity.this.cfg;
                String str2 = str;
                if (trim.isEmpty()) {
                    trim = null;
                }
                deskConfig.renameApp(str2, trim);
                DesktopActivity.this.cfg.save(DesktopActivity.this);
                DesktopActivity desktopActivity = DesktopActivity.this;
                desktopActivity.rebuildAllPages(desktopActivity.pager.currentPage());
                DesktopActivity.this.rebuildRail();
            }
        }).setNeutralButton(R.string.menu_rename_reset, new DialogInterface.OnClickListener() { // from class: com.clearblue.homedeck.DesktopActivity.27
            @Override // android.content.DialogInterface.OnClickListener
            public void onClick(DialogInterface dialogInterface, int i) {
                DesktopActivity.this.cfg.renameApp(str, null);
                DesktopActivity.this.cfg.save(DesktopActivity.this);
                DesktopActivity desktopActivity = DesktopActivity.this;
                desktopActivity.rebuildAllPages(desktopActivity.pager.currentPage());
                DesktopActivity.this.rebuildRail();
            }
        }).setNegativeButton(android.R.string.cancel, null).show();
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    /* renamed from: com.clearblue.homedeck.DesktopActivity$29, reason: invalid class name */
    /* loaded from: classes.dex */
    public class AnonymousClass29 implements Runnable {
        AnonymousClass29() {
        }

        @Override // java.lang.Runnable
        public void run() {
            final List<String[]> list = IconPack.list(DesktopActivity.this);
            DesktopActivity.this.runOnUiThread(new Runnable() { // from class: com.clearblue.homedeck.DesktopActivity.29.1
                @Override // java.lang.Runnable
                public void run() {
                    if (DesktopActivity.this.isFinishing()) {
                        return;
                    }
                    ArrayList arrayList = new ArrayList();
                    arrayList.add(DesktopActivity.this.getString(R.string.icon_pack_default));
                    Iterator it = list.iterator();
                    while (it.hasNext()) {
                        arrayList.add(((String[]) it.next())[1]);
                    }
                    new HdDialog.Builder(DesktopActivity.this).setTitle(R.string.icon_pack).setItems((String[]) arrayList.toArray(new String[0]), new DialogInterface.OnClickListener() { // from class: com.clearblue.homedeck.DesktopActivity.29.1.1
                        @Override // android.content.DialogInterface.OnClickListener
                        public void onClick(DialogInterface dialogInterface, int i) {
                            int i2;
                            String str = i == 0 ? null : ((String[]) list.get(i - 1))[0];
                            DesktopActivity.this.cfg.iconPack = str;
                            DesktopActivity.this.cfg.save(DesktopActivity.this);
                            IconPack.apply(DesktopActivity.this, str);
                            IconCache.clear();
                            DesktopActivity.this.rebuildAllPages(DesktopActivity.this.pager.currentPage());
                            DesktopActivity.this.rebuildRail();
                            DesktopActivity desktopActivity = DesktopActivity.this;
                            DesktopActivity desktopActivity2 = DesktopActivity.this;
                            if (str == null) {
                                i2 = R.string.icon_pack_default_done;
                            } else {
                                i2 = R.string.icon_pack_done;
                            }
                            desktopActivity.toast(desktopActivity2.getString(i2));
                        }
                    }).setNegativeButton(android.R.string.cancel, null).show();
                }
            });
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void pickIconPack() {
        toast(getString(R.string.icon_pack_scanning));
        new Thread(new AnonymousClass29()).start();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void removeWithUndo(String str) {
        int[] locate = this.cfg.locate(str);
        int currentPage = locate == null ? this.pager.currentPage() : locate[0];
        if (this.cfg.removeAppEverywhere(str)) {
            this.cfg.save(this);
            refreshGrids();
            rebuildRail();
            clearFocus();
            closeFolder();
            showUndo(str, currentPage);
        }
    }

    private void showUndo(final String str, final int i) {
        View view = this.undoBar;
        if (view != null) {
            FrameLayout frameLayout = this.contentHost;
            if (frameLayout != null) {
                frameLayout.removeView(view);
            }
            this.undoBar = null;
        }
        final LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(0);
        linearLayout.setGravity(16);
        linearLayout.setPadding(dp(14), dp(10), dp(10), dp(10));
        linearLayout.setBackground(round(-233169114, 16, 872415231, 1));
        TextView textView = new TextView(this);
        textView.setText(getString(R.string.undo_removed, new Object[]{IconCache.label(getPackageManager(), str)}));
        textView.setTextSize(11.0f);
        textView.setTextColor(-1577230);
        textView.setMaxLines(2);
        linearLayout.addView(textView, new LinearLayout.LayoutParams(0, -2, 1.0f));
        TextView textView2 = new TextView(this);
        textView2.setText(R.string.undo);
        textView2.setTextSize(11.5f);
        textView2.setTypeface(Typeface.DEFAULT_BOLD);
        textView2.setTextColor(Palette.c(paletteIndex(), 5));
        textView2.setPadding(dp(12), dp(4), dp(12), dp(4));
        textView2.setOnClickListener(new View.OnClickListener() { // from class: com.clearblue.homedeck.DesktopActivity.30
            @Override // android.view.View.OnClickListener
            public void onClick(View view2) {
                DesktopActivity.this.cfg.addApp(i, str);
                DesktopActivity.this.cfg.save(DesktopActivity.this);
                DesktopActivity.this.rebuildAllPages(i);
                if (DesktopActivity.this.undoBar != null) {
                    DesktopActivity.this.contentHost.removeView(DesktopActivity.this.undoBar);
                }
                DesktopActivity.this.undoBar = null;
            }
        });
        linearLayout.addView(textView2);
        FrameLayout.LayoutParams layoutParams = new FrameLayout.LayoutParams(-1, -2);
        layoutParams.gravity = 80;
        layoutParams.leftMargin = dp(14);
        layoutParams.rightMargin = dp(14);
        layoutParams.bottomMargin = dp(76);
        this.contentHost.addView(linearLayout, layoutParams);
        this.undoBar = linearLayout;
        linearLayout.setAlpha(0.0f);
        linearLayout.animate().alpha(1.0f).setDuration(180L).start();
        linearLayout.postDelayed(new Runnable() { // from class: com.clearblue.homedeck.DesktopActivity.31
            @Override // java.lang.Runnable
            public void run() {
                View view2 = DesktopActivity.this.undoBar;
                LinearLayout linearLayout2 = linearLayout;
                if (view2 == linearLayout2) {
                    linearLayout2.animate().alpha(0.0f).setDuration(160L).withEndAction(new Runnable() { // from class: com.clearblue.homedeck.DesktopActivity.31.1
                        @Override // java.lang.Runnable
                        public void run() {
                            if (DesktopActivity.this.undoBar == linearLayout) {
                                DesktopActivity.this.contentHost.removeView(linearLayout);
                                DesktopActivity.this.undoBar = null;
                            }
                        }
                    }).start();
                }
            }
        }, 4200L);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void folderItemMenu(final String str) {
        final String str2 = this.sheetFolderId;
        if (str2 == null) {
            return;
        }
        int[] locate = this.cfg.locate(str);
        final int currentPage = locate == null ? this.pager.currentPage() : locate[0];
        new HdDialog.Builder(this).setTitle(IconCache.label(getPackageManager(), str)).setItems(new String[]{getString(R.string.menu_open), getString(R.string.menu_rename), getString(R.string.menu_up), getString(R.string.menu_down), getString(R.string.menu_top), getString(R.string.menu_bottom), getString(R.string.folder_remove_item), getString(R.string.menu_info)}, new DialogInterface.OnClickListener() { // from class: com.clearblue.homedeck.DesktopActivity.32
            @Override // android.content.DialogInterface.OnClickListener
            public void onClick(DialogInterface dialogInterface, int i) {
                boolean moveInContainerToEdge;
                if (i == 0) {
                    DesktopActivity.this.launchApp(str);
                    return;
                }
                if (i == 1) {
                    DesktopActivity.this.closeFolder();
                    DesktopActivity.this.renameAppDialog(str);
                    return;
                }
                if (i < 2 || i > 5) {
                    if (i == 6) {
                        DesktopActivity.this.closeFolder();
                        if (DesktopActivity.this.cfg.removeFromFolder(str2, str)) {
                            DesktopActivity.this.cfg.save(DesktopActivity.this);
                            DesktopActivity.this.rebuildAllPages(currentPage);
                            return;
                        }
                        return;
                    }
                    DesktopActivity.this.openAppInfo(str);
                    return;
                }
                if (i == 2) {
                    moveInContainerToEdge = DesktopActivity.this.cfg.moveInContainer(str, -1);
                } else if (i == 3) {
                    moveInContainerToEdge = DesktopActivity.this.cfg.moveInContainer(str, 1);
                } else {
                    moveInContainerToEdge = DesktopActivity.this.cfg.moveInContainerToEdge(str, i == 4);
                }
                if (moveInContainerToEdge) {
                    DesktopActivity.this.cfg.save(DesktopActivity.this);
                    DesktopActivity.this.rebuildAllPages(currentPage);
                    DesktopActivity.this.closeFolder();
                    DesktopActivity.this.showFolderById(str2, str);
                }
            }
        }).show();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void showFolderById(String str, String str2) {
        DeskConfig.DeskItem folderById = this.cfg.folderById(str);
        if (folderById != null) {
            showFolder(folderById, str2);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void folderMenu(final DeskConfig.DeskItem deskItem) {
        new HdDialog.Builder(this).setTitle((deskItem.name == null || deskItem.name.isEmpty()) ? getString(R.string.folder_default) : deskItem.name).setItems(new String[]{getString(R.string.folder_open), getString(R.string.folder_rename), getString(R.string.folder_new_sub), getString(R.string.folder_dissolve)}, new DialogInterface.OnClickListener() { // from class: com.clearblue.homedeck.DesktopActivity.33
            @Override // android.content.DialogInterface.OnClickListener
            public void onClick(DialogInterface dialogInterface, int i) {
                if (i == 0) {
                    DesktopActivity.this.showFolder(deskItem, null);
                    return;
                }
                if (i == 1) {
                    DesktopActivity.this.renameFolderDialog(deskItem);
                    return;
                }
                if (i == 2) {
                    DesktopActivity.this.newSubFolderDialog(deskItem);
                    return;
                }
                int pageOfFolder = DesktopActivity.this.cfg.pageOfFolder(deskItem.id);
                if (pageOfFolder < 0 || !DesktopActivity.this.cfg.dissolveFolder(deskItem.id, pageOfFolder)) {
                    return;
                }
                DesktopActivity.this.cfg.save(DesktopActivity.this);
                DesktopActivity.this.rebuildAllPages(pageOfFolder);
                DesktopActivity.this.closeFolder();
            }
        }).show();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void renameFolderDialog(final DeskConfig.DeskItem deskItem) {
        final EditText editText = new EditText(this);
        editText.setText(deskItem.name);
        editText.setSingleLine(true);
        new HdDialog.Builder(this).setTitle(R.string.folder_rename).setView(editText).setPositiveButton(android.R.string.ok, new DialogInterface.OnClickListener() { // from class: com.clearblue.homedeck.DesktopActivity.34
            @Override // android.content.DialogInterface.OnClickListener
            public void onClick(DialogInterface dialogInterface, int i) {
                DesktopActivity.this.cfg.renameFolder(deskItem.id, editText.getText().toString().trim());
                DesktopActivity.this.cfg.save(DesktopActivity.this);
                DesktopActivity desktopActivity = DesktopActivity.this;
                desktopActivity.rebuildAllPages(desktopActivity.cfg.pageOfFolder(deskItem.id));
            }
        }).setNegativeButton(android.R.string.cancel, null).show();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void newSubFolderDialog(final DeskConfig.DeskItem deskItem) {
        final EditText editText = new EditText(this);
        editText.setSingleLine(true);
        editText.setHint(R.string.folder_name_hint);
        new HdDialog.Builder(this).setTitle(R.string.folder_new_sub).setView(editText).setPositiveButton(android.R.string.ok, new DialogInterface.OnClickListener() { // from class: com.clearblue.homedeck.DesktopActivity.35
            @Override // android.content.DialogInterface.OnClickListener
            public void onClick(DialogInterface dialogInterface, int i) {
                String trim = editText.getText().toString().trim();
                if (trim.isEmpty()) {
                    trim = DesktopActivity.this.getString(R.string.folder_default);
                }
                DesktopActivity.this.cfg.createSubFolder(deskItem.id, trim);
                DesktopActivity.this.cfg.save(DesktopActivity.this);
                DesktopActivity desktopActivity = DesktopActivity.this;
                desktopActivity.rebuildAllPages(desktopActivity.cfg.pageOfFolder(deskItem.id));
                DesktopActivity.this.closeFolder();
                DesktopActivity.this.showFolder(deskItem, null);
            }
        }).setNegativeButton(android.R.string.cancel, null).show();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void openPanel() {
        openPanel(0);
    }

    private void openPanel(int mode) {
        if (this.panelOpen) {
            return;
        }
        this.panelMode = mode;
        this.panelOpen = true;
        buildPanel();
        this.overlay.removeAllViews();
        ImageView imageView = this.paletteFade;
        if (imageView != null && (imageView.getParent() instanceof ViewGroup)) {
            ((ViewGroup) this.paletteFade.getParent()).removeView(this.paletteFade);
            this.paletteFade = null;
        }
        View view = new View(this);
        this.scrim = view;
        view.setBackgroundColor(-16777216);
        this.scrim.setAlpha(0.0f);
        this.scrim.setOnClickListener(new View.OnClickListener() { // from class: com.clearblue.homedeck.DesktopActivity.36
            @Override // android.view.View.OnClickListener
            public void onClick(View view2) {
                DesktopActivity.this.closePanel();
            }
        });
        this.overlay.addView(this.scrim, new FrameLayout.LayoutParams(-1, -1));
        FrameLayout frameLayout = this.root;
        int height = frameLayout == null ? getResources().getDisplayMetrics().heightPixels : frameLayout.getHeight();
        if (height <= 0) {
            height = getResources().getDisplayMetrics().heightPixels;
        }
        float f = height;
        int round = Math.round(0.4f * f);
        int round2 = Math.round(0.1f * f);
        int max = Math.max(dp(120), ((height - round) - round2) - Math.round(f / 12.0f));
        FrameLayout.LayoutParams layoutParams = new FrameLayout.LayoutParams(-1, round);
        layoutParams.gravity = 80;
        this.overlay.addView(this.panel, layoutParams);
        int i = 0;
        try {
            if (getWindow().getDecorView().getRootWindowInsets() != null) {
                i = getWindow().getDecorView().getRootWindowInsets().getSystemWindowInsetBottom();
            }
        } catch (Throwable unused) {
        }
        this.panel.setPadding(dp(20), dp(14), dp(20), i + dp(14));
        LinearLayout linearLayout = this.workspace;
        if (linearLayout != null) {
            // 用屏幕高度计算缩放，避免 workspace 被内容撑高后算出 0.18 倍、桌面缩成小窗口。
            float max2 = Math.max(0.42f, Math.min(1.0f, max / f));
            this.workspace.setPivotX(this.workspace.getWidth() / 2.0f);
            this.workspace.setPivotY(0.0f);
            this.workspace.animate().scaleX(max2).scaleY(max2).translationY(round2).setDuration(dur(360)).start();
        }
        this.bottomBar.animate().alpha(1.0f).setDuration(dur(240)).start();
        SidebarView sidebarView = this.rail;
        if (sidebarView != null) {
            sidebarView.animate().alpha(1.0f).setDuration(dur(240)).start();
        }
        this.scrim.animate().alpha(0.22f).setDuration(dur(280)).start();
        this.panel.setTranslationY(round);
        this.panel.animate().translationY(0.0f).setDuration(dur(380)).start();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void closePanel() {
        if (this.panelOpen) {
            this.panelOpen = false;
            this.cfg.save(this);
            LinearLayout linearLayout = this.workspace;
            if (linearLayout != null) {
                linearLayout.animate().scaleX(1.0f).scaleY(1.0f).translationY(0.0f).setDuration(dur(330)).start();
            }
            this.bottomBar.animate().alpha(1.0f).setDuration(dur(240)).start();
            SidebarView sidebarView = this.rail;
            if (sidebarView != null) {
                sidebarView.animate().alpha(1.0f).setDuration(dur(240)).start();
            }
            View view = this.scrim;
            if (view != null) {
                view.animate().alpha(0.0f).setDuration(dur(240)).start();
            }
            ImageView imageView = this.paletteFade;
            if (imageView != null) {
                imageView.animate().alpha(0.0f).setDuration(160L).start();
            }
            LinearLayout linearLayout2 = this.panel;
            if (linearLayout2 != null) {
                linearLayout2.animate().translationY(this.panel.getHeight()).setDuration(dur(300)).withEndAction(new Runnable() { // from class: com.clearblue.homedeck.DesktopActivity.37
                    @Override // java.lang.Runnable
                    public void run() {
                        if (DesktopActivity.this.panelOpen) {
                            return;
                        }
                        DesktopActivity.this.overlay.removeAllViews();
                        DesktopActivity.this.panel = null;
                        DesktopActivity.this.panelScroll = null;
                        DesktopActivity.this.scrim = null;
                        DesktopActivity.this.panelMode = 0;
                    }
                }).start();
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public int dur(int i) {
        return this.cfg.reduceMotion ? Math.max(80, i / 3) : i;
    }

    private void buildWallpaperPanel() {
        int pal = paletteIndex();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(14), dp(20), dp(14));
        box.setBackground(round(withAlpha(Palette.c(pal, 2), 250), REQ_WIDGET_BIND, Palette.c(pal, 7), 1));
        this.panel = box;

        TextView title = new TextView(this);
        title.setText("壁纸");
        title.setTextSize(15);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        title.setTextColor(Palette.c(pal, 3));
        box.addView(title);

        TextView sub = new TextView(this);
        sub.setText("调整即保存；点桌面空白处返回");
        sub.setTextSize(10);
        sub.setTextColor(Palette.c(pal, 4));
        sub.setPadding(0, dp(3), 0, dp(10));
        box.addView(sub);

        ScrollView scroll = new ScrollView(this);
        this.panelScroll = scroll;
        box.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(content, new LinearLayout.LayoutParams(-1, -2));

        ImageView preview = new ImageView(this);
        preview.setScaleType(ImageView.ScaleType.CENTER_CROP);
        GradientDrawable pbg = new GradientDrawable();
        pbg.setColor(Palette.c(pal, 2));
        pbg.setCornerRadius(dp(16));
        preview.setBackground(pbg);
        preview.setClipToOutline(true);
        this.wallpaperPanelPreview = preview;
        content.addView(preview, new LinearLayout.LayoutParams(-1, dp(150)));
        try {
            if (cfg.wallpaperUri != null) {
                preview.setImageURI(android.net.Uri.parse(cfg.wallpaperUri));
            } else {
                preview.setImageDrawable(android.app.WallpaperManager.getInstance(this).getDrawable());
            }
        } catch (Throwable ignored) { }

        content.addView(actionRow("从相册导入壁纸", new View.OnClickListener() {
            @Override public void onClick(View v) { pickWallpaper(); }
        }));
        content.addView(actionRow("使用系统当前壁纸", new View.OnClickListener() {
            @Override public void onClick(View v) {
                cfg.wallpaperUri = null;
                cfg.liveWallpaper = true;
                cfg.save(DesktopActivity.this);
                loadedWallpaper = null;
                applyWallpaper();
                if (wallpaperPanelPreview != null) {
                    try {
                        wallpaperPanelPreview.setImageDrawable(android.app.WallpaperManager.getInstance(DesktopActivity.this).getDrawable());
                    } catch (Throwable ignored) { }
                }
            }
        }));
        content.addView(slider(getString(R.string.wallpaper_dim), 0, 80, cfg.wallpaperDim, 4));
        content.addView(switchRow(getString(R.string.wallpaper_blur), cfg.wallpaperBlur, 5));
        content.addView(actionRow(getString(R.string.wallpaper_remove), new View.OnClickListener() {
            @Override public void onClick(View v) {
                cfg.wallpaperUri = null;
                cfg.liveWallpaper = true;
                cfg.save(DesktopActivity.this);
                loadedWallpaper = null;
                applyWallpaper();
            }
        }));
        content.addView(actionRow(getString(android.R.string.ok), new View.OnClickListener() {
            @Override public void onClick(View v) { closePanel(); }
        }));
    }

    private void buildPanel() {
        if (this.panelMode == 1) {
            buildWallpaperPanel();
            return;
        }
        int paletteIndex = paletteIndex();
        LinearLayout linearLayout = new LinearLayout(this);
        this.panel = linearLayout;
        linearLayout.setOrientation(1);
        this.panel.setBackground(round(withAlpha(Palette.c(paletteIndex, 2), 250), REQ_WIDGET_BIND, Palette.c(paletteIndex, 7), 1));
        View view = new View(this);
        view.setBackground(round(withAlpha(Palette.c(paletteIndex, 3), 89), 2, 0, 0));
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(dp(36), dp(4));
        layoutParams.gravity = 1;
        layoutParams.bottomMargin = dp(10);
        this.panel.addView(view, layoutParams);
        LinearLayout linearLayout2 = new LinearLayout(this);
        linearLayout2.setOrientation(0);
        linearLayout2.setGravity(16);
        TextView textView = new TextView(this);
        textView.setText(R.string.panel_title);
        textView.setTextSize(16.0f);
        textView.setTypeface(Typeface.DEFAULT_BOLD);
        textView.setTextColor(Palette.readable(Palette.c(paletteIndex, 3), Palette.c(paletteIndex, 2)));
        linearLayout2.addView(textView, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout linearLayout3 = new LinearLayout(this);
        this.panel.addView(linearLayout2);
        TextView textView2 = new TextView(this);
        textView2.setText(R.string.panel_sub);
        textView2.setTextSize(10.0f);
        textView2.setTextColor(Palette.c(paletteIndex, 4));
        textView2.setPadding(0, dp(3), 0, dp(8));
        this.panel.addView(textView2);
        ScrollView scrollView = new ScrollView(this);
        scrollView.setFillViewport(false);
        this.panelScroll = scrollView;
        this.panel.addView(scrollView, new LinearLayout.LayoutParams(-1, 0, 1.0f));
        LinearLayout linearLayout4 = new LinearLayout(this);
        linearLayout4.setOrientation(1);
        scrollView.addView(linearLayout4, new LinearLayout.LayoutParams(-1, -2));
        EditText editText = new EditText(this);
        editText.setHint(R.string.filter_hint);
        editText.setTextSize(11.0f);
        editText.setSingleLine(true);
        editText.setTextColor(Palette.c(paletteIndex, 3));
        editText.setHintTextColor(Palette.c(paletteIndex, 4));
        editText.setPadding(dp(2), dp(4), dp(2), dp(4));
        linearLayout4.addView(editText, new LinearLayout.LayoutParams(-1, -2));
        linearLayout4.addView(paletteRow());
        linearLayout4.addView(actionRow("桌面布局样式", new View.OnClickListener() {
            @Override public void onClick(View v) { showPageEffects(); }
        }));
        linearLayout4.addView(slider(getString(R.string.set_radius), 0, 26, this.cfg.page().radiusDp, 2));
        linearLayout4.addView(slider(getString(R.string.set_label), 8, 15, this.cfg.page().labelSp, 3));
        linearLayout4.addView(switchRow(getString(R.string.set_clock), this.cfg.page().clock, 0));
        linearLayout4.addView(switchRow(getString(R.string.set_motion), this.cfg.reduceMotion, 1));
        // 横屏入口已移除，只保留竖屏。
        linearLayout4.addView(switchRow(getString(R.string.set_lock), this.cfg.lockDesk, 3));
        linearLayout4.addView(switchRow(getString(R.string.hide_labels), this.cfg.page().hideLabels, 9));
        linearLayout4.addView(railSection());
        linearLayout4.addView(actionRow(getString(R.string.add_to_desk), new View.OnClickListener() { // from class: com.clearblue.homedeck.DesktopActivity.41
            @Override // android.view.View.OnClickListener
            public void onClick(View view2) {
                Intent intent = new Intent(DesktopActivity.this, (Class<?>) AppPickerActivity.class);
                intent.putExtra("page", DesktopActivity.this.pager.currentPage());
                DesktopActivity.this.startActivity(intent);
            }
        }));
        linearLayout4.addView(actionRow(getString(R.string.import_all_apps), new View.OnClickListener() {
            @Override
            public void onClick(View view2) {
                int added = DesktopActivity.this.importAllApps();
                DesktopActivity.this.toast(added > 0
                        ? DesktopActivity.this.getString(R.string.import_all_done, new Object[]{Integer.valueOf(added)})
                        : DesktopActivity.this.getString(R.string.import_all_none));
            }
        }));
        linearLayout4.addView(actionRow(getString(R.string.icon_pack), new View.OnClickListener() { // from class: com.clearblue.homedeck.DesktopActivity.46
            @Override // android.view.View.OnClickListener
            public void onClick(View view2) {
                DesktopActivity.this.pickIconPack();
            }
        }));
        linearLayout4.addView(actionRow(getString(R.string.profiles), new View.OnClickListener() { // from class: com.clearblue.homedeck.DesktopActivity.47
            @Override // android.view.View.OnClickListener
            public void onClick(View view2) {
                DesktopActivity.this.profilesDialog();
            }
        }));
        linearLayout4.addView(actionRow(getString(R.string.widget_pick), new View.OnClickListener() { // from class: com.clearblue.homedeck.DesktopActivity.48
            @Override // android.view.View.OnClickListener
            public void onClick(View view2) {
                DesktopActivity.this.addWidget();
            }
        }));
        if (!this.cfg.page().widgetIds.isEmpty()) {
            linearLayout4.addView(actionRow(getString(R.string.widget_remove), new View.OnClickListener() { // from class: com.clearblue.homedeck.DesktopActivity.49
                @Override // android.view.View.OnClickListener
                public void onClick(View view2) {
                    for (Integer num : DesktopActivity.this.cfg.page().widgetIds) {
                        if (num != null && num.intValue() >= 0) {
                            try {
                                if (DesktopActivity.this.widgetHost != null) {
                                    DesktopActivity.this.widgetHost.deleteAppWidgetId(num.intValue());
                                }
                            } catch (Throwable unused) {
                            }
                            DesktopActivity.this.widgetViews.remove(num);
                        }
                    }
                    DesktopActivity.this.cfg.page().widgetIds.clear();
                    DesktopActivity.this.cfg.save(DesktopActivity.this);
                    DesktopActivity desktopActivity = DesktopActivity.this;
                    desktopActivity.rebuildAllPages(desktopActivity.pager.currentPage());
                }
            }));
        }
        // 底栏功能和壁纸设置已移出页面设置；壁纸在独立“壁纸”入口。
        linearLayout4.addView(switchRow(getString(R.string.badge_toggle), this.cfg.badgeEnabled, 6));
        linearLayout4.addView(actionRow(getString(R.string.set_default_home), new View.OnClickListener() { // from class: com.clearblue.homedeck.DesktopActivity.52
            @Override // android.view.View.OnClickListener
            public void onClick(View view2) {
                DesktopActivity.this.requestRole();
            }
        }));
        linearLayout4.addView(actionRow(getString(R.string.switch_home), new View.OnClickListener() { // from class: com.clearblue.homedeck.DesktopActivity.53
            @Override // android.view.View.OnClickListener
            public void onClick(View view2) {
                HomeRole.openSettings(DesktopActivity.this);
            }
        }));
        LinearLayout linearLayout5 = new LinearLayout(this);
        linearLayout5.setOrientation(0);
        linearLayout5.setPadding(0, dp(6), 0, dp(2));
        linearLayout5.addView(smallButton(getString(R.string.backup_export), new View.OnClickListener() { // from class: com.clearblue.homedeck.DesktopActivity.54
            @Override // android.view.View.OnClickListener
            public void onClick(View view2) {
                DesktopActivity.this.exportConfig();
            }
        }));
        View view2 = new View(this);
        view2.setLayoutParams(new LinearLayout.LayoutParams(dp(8), 1));
        linearLayout5.addView(view2);
        linearLayout5.addView(smallButton(getString(R.string.backup_import), new View.OnClickListener() { // from class: com.clearblue.homedeck.DesktopActivity.55
            @Override // android.view.View.OnClickListener
            public void onClick(View view3) {
                DesktopActivity.this.importConfig();
            }
        }));
        linearLayout4.addView(linearLayout5);
        linearLayout4.addView(smallButton(getString(R.string.set_reset), new View.OnClickListener() { // from class: com.clearblue.homedeck.DesktopActivity.56
            @Override // android.view.View.OnClickListener
            public void onClick(View view3) {
                DesktopActivity.this.resetStyle();
            }
        }));
        LinearLayout linearLayout6 = new LinearLayout(this);
        linearLayout6.setOrientation(0);
        linearLayout6.setPadding(0, dp(10), 0, 0);
        this.panel.addView(linearLayout6, new LinearLayout.LayoutParams(-1, -2));
        TextView textView3 = new TextView(this);
        textView3.setText(R.string.set_done);
        textView3.setTextSize(13.0f);
        textView3.setTypeface(Typeface.DEFAULT_BOLD);
        textView3.setGravity(17);
        textView3.setPadding(0, dp(12), 0, dp(12));
        textView3.setTextColor(Palette.onAccent(Palette.c(paletteIndex, 5)));
        textView3.setBackground(round(Palette.c(paletteIndex, 5), 16, 0, 0));
        textView3.setOnClickListener(new View.OnClickListener() { // from class: com.clearblue.homedeck.DesktopActivity.57
            @Override // android.view.View.OnClickListener
            public void onClick(View view3) {
                DesktopActivity.this.closePanel();
            }
        });
        linearLayout6.addView(textView3, new LinearLayout.LayoutParams(-1, -2));
        this.panel.setPadding(dp(20), dp(14), dp(20), dp(14));
        final ArrayList arrayList = new ArrayList();
        final ArrayList arrayList2 = new ArrayList();
        for (int i = 1; i < linearLayout4.getChildCount(); i++) {
            View childAt = linearLayout4.getChildAt(i);
            arrayList.add(childAt);
            arrayList2.add(collectText(childAt));
        }
        editText.addTextChangedListener(new TextWatcher() { // from class: com.clearblue.homedeck.DesktopActivity.58
            @Override // android.text.TextWatcher
            public void beforeTextChanged(CharSequence charSequence, int i2, int i3, int i4) {
            }

            @Override // android.text.TextWatcher
            public void onTextChanged(CharSequence charSequence, int i2, int i3, int i4) {
            }

            @Override // android.text.TextWatcher
            public void afterTextChanged(Editable editable) {
                String lowerCase = editable.toString().trim().toLowerCase(Locale.getDefault());
                for (int i2 = 0; i2 < arrayList.size(); i2++) {
                    ((View) arrayList.get(i2)).setVisibility((lowerCase.isEmpty() || ((String) arrayList2.get(i2)).toLowerCase(Locale.getDefault()).contains(lowerCase)) ? 0 : 8);
                }
            }
        });
    }

    private String collectText(View view) {
        if (view instanceof TextView) {
            CharSequence text = ((TextView) view).getText();
            return text == null ? "" : text.toString();
        }
        if (!(view instanceof ViewGroup)) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        ViewGroup viewGroup = (ViewGroup) view;
        for (int i = 0; i < viewGroup.getChildCount(); i++) {
            sb.append(collectText(viewGroup.getChildAt(i))).append(' ');
        }
        return sb.toString();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void pickWallpaper() {
        Intent intent = new Intent("android.intent.action.OPEN_DOCUMENT");
        intent.addCategory("android.intent.category.OPENABLE");
        intent.setType("image/*");
        try {
            startActivityForResult(intent, REQ_WALLPAPER);
        } catch (Throwable unused) {
            toast(getString(R.string.backup_failed));
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void newFolderDialog() {
        final EditText editText = new EditText(this);
        editText.setSingleLine(true);
        editText.setHint(R.string.folder_name_hint);
        new HdDialog.Builder(this).setTitle(R.string.new_folder).setView(editText).setPositiveButton(android.R.string.ok, new DialogInterface.OnClickListener() { // from class: com.clearblue.homedeck.DesktopActivity.59
            @Override // android.content.DialogInterface.OnClickListener
            public void onClick(DialogInterface dialogInterface, int i) {
                String trim = editText.getText().toString().trim();
                if (trim.isEmpty()) {
                    trim = DesktopActivity.this.getString(R.string.folder_default);
                }
                DesktopActivity.this.cfg.createFolder(DesktopActivity.this.pager.currentPage(), trim);
                DesktopActivity.this.cfg.save(DesktopActivity.this);
                DesktopActivity desktopActivity = DesktopActivity.this;
                desktopActivity.rebuildAllPages(desktopActivity.pager.currentPage());
            }
        }).setNegativeButton(android.R.string.cancel, null).show();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void profilesDialog() {
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        linearLayout.setPadding(dp(16), dp(8), dp(16), dp(8));
        for (int i = 1; i <= 3; i++) {
            final int slot = i;
            LinearLayout linearLayout2 = new LinearLayout(this);
            linearLayout2.setOrientation(0);
            linearLayout2.setGravity(16);
            linearLayout2.setPadding(dp(2), dp(8), dp(2), dp(8));
            TextView textView = new TextView(this);
            String slotSummary = this.cfg.slotSummary(this, i);
            textView.setText(getString(R.string.profile_slot, new Object[]{Integer.valueOf(i)}) + (slotSummary.isEmpty() ? "" : " · " + slotSummary));
            textView.setTextSize(11.5f);
            textView.setTextColor(-1577230);
            linearLayout2.addView(textView, new LinearLayout.LayoutParams(0, -2, 1.0f));
            linearLayout2.addView(profileBtn(getString(R.string.profile_save), new View.OnClickListener() { // from class: com.clearblue.homedeck.DesktopActivity.60
                @Override // android.view.View.OnClickListener
                public void onClick(View view) {
                    DesktopActivity.this.cfg.saveSlot(DesktopActivity.this, slot);
                    DesktopActivity desktopActivity = DesktopActivity.this;
                    desktopActivity.toast(desktopActivity.getString(R.string.profile_saved));
                }
            }));
            linearLayout2.addView(profileBtn(getString(R.string.profile_load), new View.OnClickListener() { // from class: com.clearblue.homedeck.DesktopActivity.61
                @Override // android.view.View.OnClickListener
                public void onClick(View view) {
                    if (DesktopActivity.this.cfg.loadSlot(DesktopActivity.this, slot)) {
                        DesktopActivity.this.cfg.save(DesktopActivity.this);
                        DesktopActivity.this.applyImported();
                        DesktopActivity desktopActivity = DesktopActivity.this;
                        desktopActivity.toast(desktopActivity.getString(R.string.profile_loaded));
                        return;
                    }
                    DesktopActivity desktopActivity2 = DesktopActivity.this;
                    desktopActivity2.toast(desktopActivity2.getString(R.string.profile_empty));
                }
            }));
            linearLayout2.addView(profileBtn(getString(R.string.profile_clear), new View.OnClickListener() { // from class: com.clearblue.homedeck.DesktopActivity.62
                @Override // android.view.View.OnClickListener
                public void onClick(View view) {
                    DesktopActivity.this.cfg.clearSlot(DesktopActivity.this, slot);
                    DesktopActivity desktopActivity = DesktopActivity.this;
                    desktopActivity.toast(desktopActivity.getString(R.string.profile_cleared));
                }
            }));
            linearLayout.addView(linearLayout2);
        }
        new HdDialog.Builder(this).setTitle(R.string.profiles).setView(linearLayout).setNegativeButton(android.R.string.cancel, null).show();
    }

    private View profileBtn(String str, View.OnClickListener onClickListener) {
        TextView textView = new TextView(this);
        textView.setText(str);
        textView.setTextSize(10.0f);
        textView.setGravity(17);
        textView.setPadding(dp(8), dp(5), dp(8), dp(5));
        textView.setTextColor(-1577230);
        textView.setBackground(round(536870911, 10, 872415231, 1));
        textView.setOnClickListener(onClickListener);
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-2, -2);
        layoutParams.leftMargin = dp(4);
        textView.setLayoutParams(layoutParams);
        return textView;
    }

    private View railSection() {
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        linearLayout.setPadding(0, dp(10), 0, dp(2));
        LinearLayout linearLayout2 = new LinearLayout(this);
        linearLayout2.setOrientation(0);
        linearLayout2.setGravity(16);
        TextView textView = new TextView(this);
        textView.setText(R.string.rail_show);
        textView.setTextSize(12.0f);
        textView.setTextColor(Palette.c(paletteIndex(), 3));
        linearLayout2.addView(textView, new LinearLayout.LayoutParams(0, -2, 1.0f));
        Switch r3 = new Switch(this);
        r3.setChecked(this.cfg.railEnabled);
        int c = Palette.c(paletteIndex(), 5);
        r3.setThumbTintList(ColorStateList.valueOf(c));
        r3.setTrackTintList(ColorStateList.valueOf(withAlpha(c, 89)));
        r3.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() { // from class: com.clearblue.homedeck.DesktopActivity.63
            @Override // android.widget.CompoundButton.OnCheckedChangeListener
            public void onCheckedChanged(CompoundButton compoundButton, boolean z) {
                DesktopActivity.this.cfg.railEnabled = z;
                DesktopActivity.this.cfg.save(DesktopActivity.this);
                DesktopActivity.this.applyRailSize();
            }
        });
        linearLayout2.addView(r3);
        linearLayout.addView(linearLayout2);
        LinearLayout linearLayout3 = new LinearLayout(this);
        linearLayout3.setOrientation(0);
        TextView textView2 = new TextView(this);
        textView2.setText(R.string.rail_width);
        textView2.setTextSize(12.0f);
        textView2.setTextColor(Palette.c(paletteIndex(), 3));
        linearLayout3.addView(textView2, new LinearLayout.LayoutParams(0, -2, 1.0f));
        final TextView textView3 = new TextView(this);
        textView3.setText(String.valueOf(this.cfg.railWidthDp));
        textView3.setTextSize(12.0f);
        textView3.setTextColor(c);
        linearLayout3.addView(textView3);
        linearLayout.addView(linearLayout3);
        SeekBar seekBar = new SeekBar(this);
        seekBar.setMax(62);
        seekBar.setProgress(this.cfg.railWidthDp - 48);
        seekBar.setProgressTintList(ColorStateList.valueOf(c));
        seekBar.setProgressBackgroundTintList(ColorStateList.valueOf(withAlpha(c, 51)));
        seekBar.setThumbTintList(ColorStateList.valueOf(c));
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() { // from class: com.clearblue.homedeck.DesktopActivity.64
            @Override // android.widget.SeekBar.OnSeekBarChangeListener
            public void onStartTrackingTouch(SeekBar seekBar2) {
            }

            @Override // android.widget.SeekBar.OnSeekBarChangeListener
            public void onProgressChanged(SeekBar seekBar2, int i, boolean z) {
                DesktopActivity.this.cfg.railWidthDp = i + 48;
                textView3.setText(String.valueOf(DesktopActivity.this.cfg.railWidthDp));
                DesktopActivity.this.applyRailSize();
            }

            @Override // android.widget.SeekBar.OnSeekBarChangeListener
            public void onStopTrackingTouch(SeekBar seekBar2) {
                DesktopActivity.this.cfg.save(DesktopActivity.this);
            }
        });
        linearLayout.addView(seekBar, new LinearLayout.LayoutParams(-1, -2));
        TextView textView4 = new TextView(this);
        textView4.setText(R.string.rail_hint);
        textView4.setTextSize(10.0f);
        textView4.setTextColor(Palette.c(paletteIndex(), 4));
        textView4.setPadding(0, dp(4), 0, dp(2));
        linearLayout.addView(textView4);
        return linearLayout;
    }

    private TextView pill(String str, boolean z) {
        TextView textView = new TextView(this);
        textView.setText(str);
        textView.setTextSize(10.5f);
        textView.setGravity(17);
        textView.setPadding(dp(10), dp(6), dp(10), dp(6));
        paintPill(textView, z);
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-2, -2);
        layoutParams.rightMargin = dp(6);
        textView.setLayoutParams(layoutParams);
        return textView;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void paintPill(TextView textView, boolean z) {
        GradientDrawable round;
        int paletteIndex = paletteIndex();
        textView.setTextColor(z ? Palette.onAccent(Palette.c(paletteIndex, 5)) : Palette.c(paletteIndex, 4));
        if (z) {
            round = round(Palette.c(paletteIndex, 5), 12, 0, 0);
        } else {
            round = round(352321535, 12, Palette.c(paletteIndex, 7), 1);
        }
        textView.setBackground(round);
    }

    private void showPageEffects() {
        String[] names = {"标准 5 列", "紧凑 6 列", "舒适 4 列", "大图标 3 列"};
        new HdDialog.Builder(this).setTitle("桌面布局样式")
                .setItems(names, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        cfg.deskLayout = which;
                        cfg.save(DesktopActivity.this);
                        rebuildAllPages(cfg.current);
                        pager.scrollToPage(cfg.current, false);
                        toast("已切换为 " + names[which]);
                    }
                }).show();
    }

    private int layoutIconDp(int style) {
        switch (style) {
            case 1: return 44;
            case 2: return 56;
            case 3: return 66;
            default: return 52;
        }
    }

    void cycleDeskLayout(int direction) {
        String[] names = {"标准 5 列", "紧凑 6 列", "舒适 4 列", "大图标 3 列"};
        int next = cfg.deskLayout + (direction >= 0 ? 1 : -1);
        if (next < 0) next = names.length - 1;
        if (next >= names.length) next = 0;

        // 先截一张旧桌面，切换后用它做滑动淡出，避免直接闪一下重建。
        Bitmap before = null;
        if (root != null && root.getWidth() > 0 && root.getHeight() > 0) {
            try {
                before = Bitmap.createBitmap(root.getWidth(), root.getHeight(), Bitmap.Config.ARGB_8888);
                root.draw(new Canvas(before));
            } catch (Throwable ignored) {
                before = null;
            }
        }

        cfg.deskLayout = next;
        cfg.save(this);
        for (CellLayout cl : pageViews) cl.setLayoutStyle(next);

        if (before != null && root != null) {
            final ImageView ghost = new ImageView(this);
            ghost.setImageBitmap(before);
            ghost.setScaleType(ImageView.ScaleType.FIT_XY);
            ghost.setClickable(false);
            root.addView(ghost, new FrameLayout.LayoutParams(-1, -1));
            float shift = direction >= 0 ? -1f : 1f;
            ghost.animate().translationX(shift * Math.min(dp(90), root.getWidth() * 0.22f))
                    .alpha(0f).setDuration(240).withEndAction(new Runnable() {
                        @Override public void run() {
                            if (ghost.getParent() instanceof ViewGroup) {
                                ((ViewGroup) ghost.getParent()).removeView(ghost);
                            }
                        }
                    }).start();
            if (pager != null) {
                pager.setTranslationX(-shift * Math.min(dp(90), root.getWidth() * 0.22f));
                pager.animate().translationX(0f).setDuration(240).start();
            }
        }
        toast("布局：" + names[next]);
    }

    private LinearLayout paletteTiles;
    private boolean paletteExpanded;

    private View paletteRow() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(1);
        box.setPadding(0, dp(8), 0, dp(4));
        TextView label = new TextView(this);
        label.setText(R.string.set_color);
        label.setTextSize(12.0f);
        label.setTextColor(Palette.c(paletteIndex(), 3));
        box.addView(label);

        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        hsv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        paletteTiles = new LinearLayout(this);
        paletteTiles.setOrientation(0);
        paletteTiles.setPadding(0, dp(8), 0, dp(2));
        hsv.addView(paletteTiles, new ViewGroup.LayoutParams(-2, -2));
        box.addView(hsv, new LinearLayout.LayoutParams(-1, -2));
        rebuildPaletteTiles();
        return box;
    }

    private void rebuildPaletteTiles() {
        if (paletteTiles == null) return;
        paletteTiles.removeAllViews();
        int total = Palette.count();
        int shown = paletteExpanded ? total : Math.min(8, total);
        for (int i = 0; i < shown; i++) {
            final int idx = i;
            View tile = new View(this);
            GradientDrawable gd = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                    new int[]{Palette.c(idx, 0), Palette.c(idx, 5)});
            gd.setShape(GradientDrawable.OVAL);
            gd.setStroke(dp(2), idx == paletteIndex() ? 0xFFFFFFFF : 0x33FFFFFF);
            tile.setBackground(gd);
            tile.setContentDescription(idx < 8 ? getString(paletteName(idx)) : "自定义配色 " + (idx - 7));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(32), dp(32));
            lp.rightMargin = dp(9);
            tile.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    paletteExpanded = false;
                    setPalette(idx);
                }
            });
            paletteTiles.addView(tile, lp);
        }

        TextView plus = new TextView(this);
        plus.setText("＋");
        plus.setTextSize(18);
        plus.setGravity(Gravity.CENTER);
        plus.setTextColor(Palette.c(paletteIndex(), 3));
        plus.setBackground(round(0x22FFFFFF, 16, 0x33FFFFFF, 1));
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(dp(32), dp(32));
        plp.rightMargin = dp(9);
        plus.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (!paletteExpanded) {
                    paletteExpanded = true;
                    rebuildPaletteTiles();
                } else {
                    showCustomPaletteDialog();
                }
            }
        });
        paletteTiles.addView(plus, plp);

        if (paletteExpanded && total > 8) {
            TextView fold = new TextView(this);
            fold.setText("收起");
            fold.setTextSize(10);
            fold.setGravity(Gravity.CENTER);
            fold.setTextColor(Palette.c(paletteIndex(), 4));
            fold.setPadding(dp(6), 0, dp(6), 0);
            fold.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    paletteExpanded = false;
                    rebuildPaletteTiles();
                }
            });
            paletteTiles.addView(fold, new LinearLayout.LayoutParams(-2, dp(32)));
        }
    }

    private void showCustomPaletteDialog() {
        final int[] chosen = {Palette.c(paletteIndex(), 0), Palette.c(paletteIndex(), 5)};
        final int[] swatches = {
                0xFF0E1218, 0xFFF6F7F9, 0xFF17181A, 0xFF0F1930,
                0xFF2A1B13, 0xFF101A13, 0xFF281A21, 0xFF0C1B20,
                0xFF6E9BFF, 0xFFE3B27C, 0xFF9CC06E, 0xFFF0A7C0,
                0xFFFF6B6B, 0xFF5FC8DA, 0xFFFFC857, 0xFFB388FF,
                0xFF64D2A6, 0xFFFF8A65
        };
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(1);
        body.setPadding(dp(4), dp(4), dp(4), dp(4));

        final View preview = new View(this);
        GradientDrawable pv = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{chosen[0], chosen[1]});
        pv.setCornerRadius(dp(14));
        preview.setBackground(pv);
        body.addView(preview, new LinearLayout.LayoutParams(-1, dp(56)));

        addSwatchRow(body, "背景色", swatches, 0, chosen, preview);
        addSwatchRow(body, "强调色", swatches, 1, chosen, preview);

        new HdDialog.Builder(this)
                .setTitle("自定义配色")
                .setView(body)
                .setPositiveButton(android.R.string.ok, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        int[] set = Palette.build(chosen[0], chosen[1]);
                        int idx = Palette.addCustom(set);
                        cfg.customPalettes.add(set);
                        cfg.page().palette = idx;
                        cfg.save(DesktopActivity.this);
                        paletteExpanded = false;
                        setPalette(idx);
                        toast("已保存配色");
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void addSwatchRow(LinearLayout body, String name, final int[] swatches,
                              final int slot, final int[] chosen, final View preview) {
        TextView label = new TextView(this);
        label.setText(name);
        label.setTextSize(11);
        label.setTextColor(Palette.c(paletteIndex(), 4));
        label.setPadding(0, dp(10), 0, dp(5));
        body.addView(label);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(0);
        for (int i = 0; i < swatches.length; i++) {
            final int color = swatches[i];
            View dot = new View(this);
            GradientDrawable gd = new GradientDrawable();
            gd.setShape(GradientDrawable.OVAL);
            gd.setColor(color);
            gd.setStroke(dp(1), 0x55FFFFFF);
            dot.setBackground(gd);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(28), dp(28));
            lp.rightMargin = dp(6);
            dot.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    chosen[slot] = color;
                    GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                            new int[]{chosen[0], chosen[1]});
                    g.setCornerRadius(dp(14));
                    preview.setBackground(g);
                }
            });
            row.addView(dot, lp);
        }
        body.addView(row, new LinearLayout.LayoutParams(-1, -2));
    }

    private View slider(String str, final int i, int i2, int i3, final int i4) {
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        linearLayout.setPadding(0, dp(8), 0, dp(2));
        LinearLayout linearLayout2 = new LinearLayout(this);
        linearLayout2.setOrientation(0);
        TextView textView = new TextView(this);
        textView.setText(str);
        textView.setTextSize(12.0f);
        textView.setTextColor(Palette.c(paletteIndex(), 3));
        linearLayout2.addView(textView, new LinearLayout.LayoutParams(0, -2, 1.0f));
        final TextView textView2 = new TextView(this);
        textView2.setText(String.valueOf(i3));
        textView2.setTextSize(12.0f);
        textView2.setTextColor(Palette.c(paletteIndex(), 5));
        linearLayout2.addView(textView2);
        linearLayout.addView(linearLayout2);
        SeekBar seekBar = new SeekBar(this);
        seekBar.setMax(i2 - i);
        seekBar.setProgress(i3 - i);
        seekBar.setPadding(dp(2), dp(6), dp(2), dp(2));
        int c = Palette.c(paletteIndex(), 5);
        seekBar.setProgressTintList(ColorStateList.valueOf(c));
        seekBar.setProgressBackgroundTintList(ColorStateList.valueOf(withAlpha(c, 51)));
        seekBar.setThumbTintList(ColorStateList.valueOf(c));
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() { // from class: com.clearblue.homedeck.DesktopActivity.66
            @Override // android.widget.SeekBar.OnSeekBarChangeListener
            public void onStartTrackingTouch(SeekBar seekBar2) {
            }

            @Override // android.widget.SeekBar.OnSeekBarChangeListener
            public void onProgressChanged(SeekBar seekBar2, int i5, boolean z) {
                int i6 = i + i5;
                textView2.setText(String.valueOf(i6));
                DesktopActivity.this.applyField(i4, i6);
            }

            @Override // android.widget.SeekBar.OnSeekBarChangeListener
            public void onStopTrackingTouch(SeekBar seekBar2) {
                DesktopActivity.this.cfg.save(DesktopActivity.this);
            }
        });
        linearLayout.addView(seekBar, new LinearLayout.LayoutParams(-1, -2));
        return linearLayout;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void applyField(int i, int i2) {
        ArrayList arrayList = new ArrayList();
        if (this.allScope) {
            for (int i3 = 0; i3 < this.cfg.pageCount(); i3++) {
                arrayList.add(Integer.valueOf(i3));
            }
        } else {
            arrayList.add(Integer.valueOf(this.pager.currentPage()));
        }
        Iterator it = arrayList.iterator();
        while (it.hasNext()) {
            DeskConfig.Page page = this.cfg.page(((Integer) it.next()).intValue());
            if (i == 0) {
                page.cols = i2;
            } else if (i == 1) {
                page.iconDp = i2;
            } else if (i == 2) {
                page.radiusDp = i2;
            } else if (i == 3) {
                page.labelSp = i2;
            }
        }
        if (i == 4) {
            this.cfg.wallpaperDim = i2;
            this.cfg.save(this);
            if (this.wallpaperScrim == null || this.cfg.wallpaperUri == null) {
                return;
            }
            this.wallpaperScrim.setAlpha(Math.min(0.8f, i2 / 100.0f));
            return;
        }
        Iterator it2 = arrayList.iterator();
        while (it2.hasNext()) {
            CellLayout cellLayout = this.pageViews.get(((Integer) it2.next()).intValue());
            if (i == 0) {
                cellLayout.rebuildGrid();
            } else {
                cellLayout.applyStyle();
            }
        }
    }

    private View switchRow(String str, boolean z, final int i) {
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(0);
        linearLayout.setGravity(16);
        linearLayout.setPadding(0, dp(10), 0, dp(10));
        TextView textView = new TextView(this);
        textView.setText(str);
        textView.setTextSize(12.0f);
        textView.setTextColor(Palette.c(paletteIndex(), 3));
        linearLayout.addView(textView, new LinearLayout.LayoutParams(0, -2, 1.0f));
        Switch r6 = new Switch(this);
        r6.setChecked(z);
        int c = Palette.c(paletteIndex(), 5);
        r6.setThumbTintList(ColorStateList.valueOf(c));
        r6.setTrackTintList(ColorStateList.valueOf(withAlpha(c, 89)));
        r6.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() { // from class: com.clearblue.homedeck.DesktopActivity.67
            @Override // android.widget.CompoundButton.OnCheckedChangeListener
            public void onCheckedChanged(CompoundButton compoundButton, boolean z2) {
                int i2 = i;
                int i3 = 0;
                if (i2 == 0) {
                    ArrayList arrayList = new ArrayList();
                    if (DesktopActivity.this.allScope) {
                        while (i3 < DesktopActivity.this.cfg.pageCount()) {
                            arrayList.add(Integer.valueOf(i3));
                            i3++;
                        }
                    } else {
                        arrayList.add(Integer.valueOf(DesktopActivity.this.pager.currentPage()));
                    }
                    Iterator it = arrayList.iterator();
                    while (it.hasNext()) {
                        DesktopActivity.this.cfg.page(((Integer) it.next()).intValue()).clock = z2;
                    }
                    Iterator it2 = DesktopActivity.this.pageViews.iterator();
                    while (it2.hasNext()) {
                        ((CellLayout) it2.next()).paintClock();
                    }
                } else if (i2 == 1) {
                    DesktopActivity.this.cfg.reduceMotion = z2;
                    DesktopActivity.this.pager.setDepth(!z2);
                } else if (i2 == 2) {
                    DesktopActivity.this.cfg.animRotate = z2;
                } else if (i2 == 3) {
                    DesktopActivity.this.cfg.lockDesk = z2;
                } else if (i2 == 5) {
                    DesktopActivity.this.cfg.wallpaperBlur = z2;
                    DesktopActivity.this.applyWallpaperBlur();
                    DesktopActivity.this.cfg.save(DesktopActivity.this);
                } else if (i2 == 7) {
                    DesktopActivity.this.cfg.dockDrawer = z2;
                    DesktopActivity.this.buildDock();
                } else if (i2 == 8) {
                    DesktopActivity.this.cfg.dockSearch = z2;
                    DesktopActivity.this.buildDock();
                } else if (i2 != 9) {
                    DesktopActivity.this.cfg.badgeEnabled = z2;
                    if (z2 && !BadgeService.enabled(DesktopActivity.this)) {
                        new HdDialog.Builder(DesktopActivity.this).setTitle(R.string.badge_permission_title).setMessage(R.string.badge_permission_desc).setPositiveButton(R.string.badge_open, new DialogInterface.OnClickListener() { // from class: com.clearblue.homedeck.DesktopActivity.67.1
                            @Override // android.content.DialogInterface.OnClickListener
                            public void onClick(DialogInterface dialogInterface, int i4) {
                                BadgeService.openSettings(DesktopActivity.this);
                            }
                        }).setNegativeButton(android.R.string.cancel, null).show();
                    }
                    DesktopActivity.this.refreshGrids();
                } else {
                    ArrayList arrayList2 = new ArrayList();
                    if (DesktopActivity.this.allScope) {
                        while (i3 < DesktopActivity.this.cfg.pageCount()) {
                            arrayList2.add(Integer.valueOf(i3));
                            i3++;
                        }
                    } else {
                        arrayList2.add(Integer.valueOf(DesktopActivity.this.pager.currentPage()));
                    }
                    Iterator it3 = arrayList2.iterator();
                    while (it3.hasNext()) {
                        DesktopActivity.this.cfg.page(((Integer) it3.next()).intValue()).hideLabels = z2;
                    }
                    Iterator it4 = DesktopActivity.this.pageViews.iterator();
                    while (it4.hasNext()) {
                        ((CellLayout) it4.next()).applyStyle();
                    }
                }
                DesktopActivity.this.cfg.save(DesktopActivity.this);
            }
        });
        linearLayout.addView(r6);
        return linearLayout;
    }

    private View orientationRow() {
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        linearLayout.setPadding(0, dp(10), 0, dp(2));
        TextView textView = new TextView(this);
        textView.setText(R.string.set_orientation);
        textView.setTextSize(12.0f);
        textView.setTextColor(Palette.c(paletteIndex(), 3));
        linearLayout.addView(textView);
        LinearLayout linearLayout2 = new LinearLayout(this);
        linearLayout2.setOrientation(0);
        linearLayout2.setPadding(0, dp(8), 0, 0);
        final TextView pill = pill(getString(R.string.orient_auto), this.cfg.orientation == 0);
        final TextView pill2 = pill(getString(R.string.orient_portrait), this.cfg.orientation == 1);
        final TextView pill3 = pill(getString(R.string.orient_landscape), this.cfg.orientation == 2);
        pill.setOnClickListener(new View.OnClickListener() { // from class: com.clearblue.homedeck.DesktopActivity.68
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                DesktopActivity.this.setOrientationMode(0, pill, pill2, pill3);
            }
        });
        pill2.setOnClickListener(new View.OnClickListener() { // from class: com.clearblue.homedeck.DesktopActivity.69
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                DesktopActivity.this.setOrientationMode(1, pill, pill2, pill3);
            }
        });
        pill3.setOnClickListener(new View.OnClickListener() { // from class: com.clearblue.homedeck.DesktopActivity.70
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                DesktopActivity.this.setOrientationMode(2, pill, pill2, pill3);
            }
        });
        linearLayout2.addView(pill);
        linearLayout2.addView(pill2);
        linearLayout2.addView(pill3);
        linearLayout.addView(linearLayout2);
        return linearLayout;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void setOrientationMode(int i, TextView textView, TextView textView2, TextView textView3) {
        this.cfg.orientation = i;
        this.cfg.save(this);
        paintPill(textView, i == 0);
        paintPill(textView2, i == 1);
        paintPill(textView3, i == 2);
        applyRequestedOrientation();
    }

    private void applyRequestedOrientation() {
        try {
            int i = 1;
            if (this.cfg.orientation != 1) {
                i = this.cfg.orientation == 2 ? 0 : -1;
            }
            setRequestedOrientation(i);
        } catch (Throwable unused) {
        }
    }

    private View actionRow(String str, View.OnClickListener onClickListener) {
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(0);
        linearLayout.setGravity(16);
        linearLayout.setPadding(0, dp(9), 0, dp(9));
        linearLayout.setOnClickListener(onClickListener);
        TextView textView = new TextView(this);
        textView.setText(str);
        textView.setTextSize(12.0f);
        textView.setTextColor(Palette.c(paletteIndex(), 3));
        linearLayout.addView(textView, new LinearLayout.LayoutParams(0, -2, 1.0f));
        TextView textView2 = new TextView(this);
        textView2.setText("›");
        textView2.setTextSize(14.0f);
        textView2.setTextColor(Palette.c(paletteIndex(), 4));
        linearLayout.addView(textView2);
        return linearLayout;
    }

    private View smallButton(String str, View.OnClickListener onClickListener) {
        TextView textView = new TextView(this);
        textView.setText(str);
        textView.setTextSize(11.0f);
        textView.setGravity(17);
        textView.setPadding(dp(10), dp(9), dp(10), dp(9));
        textView.setTextColor(Palette.c(paletteIndex(), 3));
        textView.setBackground(round(452984831, 12, Palette.c(paletteIndex(), 7), 1));
        textView.setOnClickListener(onClickListener);
        textView.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1.0f));
        return textView;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void setPalette(int i) {
        ImageView imageView = this.paletteFade;
        if (imageView != null && (imageView.getParent() instanceof ViewGroup)) {
            ((ViewGroup) this.paletteFade.getParent()).removeView(this.paletteFade);
            this.paletteFade = null;
        }
        Bitmap captureScreen = this.panelOpen ? captureScreen() : null;
        ScrollView scrollView = this.panelScroll;
        int scrollY = scrollView == null ? 0 : scrollView.getScrollY();
        ArrayList arrayList = new ArrayList();
        if (this.allScope) {
            for (int i2 = 0; i2 < this.cfg.pageCount(); i2++) {
                arrayList.add(Integer.valueOf(i2));
            }
        } else {
            arrayList.add(Integer.valueOf(this.pager.currentPage()));
        }
        Iterator it = arrayList.iterator();
        while (it.hasNext()) {
            this.cfg.page(((Integer) it.next()).intValue()).palette = i;
        }
        this.cfg.save(this);
        Iterator it2 = arrayList.iterator();
        while (it2.hasNext()) {
            this.pageViews.get(((Integer) it2.next()).intValue()).applyStyle();
        }
        recolorDock();
        applyBackdrop(this.cfg.current, this.cfg.current, 0.0f);
        if (this.panelOpen) {
            refreshPanelInPlace(scrollY);
            showPaletteFade(captureScreen);
        }
    }

    private void refreshPanelInPlace(final int i) {
        LinearLayout linearLayout;
        FrameLayout.LayoutParams layoutParams;
        if (!this.panelOpen || (linearLayout = this.panel) == null || this.overlay == null) {
            return;
        }
        if (linearLayout.getLayoutParams() instanceof FrameLayout.LayoutParams) {
            layoutParams = (FrameLayout.LayoutParams) linearLayout.getLayoutParams();
        } else {
            layoutParams = new FrameLayout.LayoutParams(-1, Math.round(this.root.getHeight() * 0.4f));
        }
        int indexOfChild = this.overlay.indexOfChild(linearLayout);
        buildPanel();
        int i2 = 0;
        try {
            if (getWindow().getDecorView().getRootWindowInsets() != null) {
                i2 = getWindow().getDecorView().getRootWindowInsets().getSystemWindowInsetBottom();
            }
        } catch (Throwable unused) {
        }
        this.panel.setPadding(dp(20), dp(14), dp(20), i2 + dp(14));
        this.panel.setTranslationY(0.0f);
        this.overlay.removeView(linearLayout);
        FrameLayout frameLayout = this.overlay;
        LinearLayout linearLayout2 = this.panel;
        if (indexOfChild < 0) {
            indexOfChild = frameLayout.getChildCount();
        }
        frameLayout.addView(linearLayout2, indexOfChild, layoutParams);
        ScrollView scrollView = this.panelScroll;
        if (scrollView != null) {
            scrollView.post(new Runnable() { // from class: com.clearblue.homedeck.DesktopActivity.71
                @Override // java.lang.Runnable
                public void run() {
                    DesktopActivity.this.panelScroll.scrollTo(0, i);
                }
            });
        }
    }

    private Bitmap captureScreen() {
        FrameLayout frameLayout = this.root;
        if (frameLayout != null && frameLayout.getWidth() > 0 && this.root.getHeight() > 0) {
            try {
                Bitmap createBitmap = Bitmap.createBitmap(this.root.getWidth(), this.root.getHeight(), Bitmap.Config.ARGB_8888);
                this.root.draw(new Canvas(createBitmap));
                return createBitmap;
            } catch (Throwable unused) {
            }
        }
        return null;
    }

    private void showPaletteFade(final Bitmap bitmap) {
        if (bitmap == null || this.root == null) {
            return;
        }
        ImageView imageView = this.paletteFade;
        if (imageView != null && (imageView.getParent() instanceof ViewGroup)) {
            ((ViewGroup) this.paletteFade.getParent()).removeView(this.paletteFade);
        }
        final ImageView imageView2 = new ImageView(this);
        imageView2.setImageBitmap(bitmap);
        imageView2.setScaleType(ImageView.ScaleType.CENTER_CROP);
        imageView2.setClickable(false);
        imageView2.setFocusable(false);
        imageView2.setAlpha(1.0f);
        this.root.addView(imageView2, new FrameLayout.LayoutParams(-1, -1));
        this.paletteFade = imageView2;
        imageView2.animate().alpha(0.0f).setDuration(dur(520)).withEndAction(new Runnable() { // from class: com.clearblue.homedeck.DesktopActivity.72
            @Override // java.lang.Runnable
            public void run() {
                if (imageView2.getParent() instanceof ViewGroup) {
                    ((ViewGroup) imageView2.getParent()).removeView(imageView2);
                }
                if (DesktopActivity.this.paletteFade == imageView2) {
                    DesktopActivity.this.paletteFade = null;
                }
                try {
                    bitmap.recycle();
                } catch (Throwable unused) {
                }
            }
        }).start();
    }

    /* JADX INFO: Access modifiers changed from: private */
    /* JADX INFO: Access modifiers changed from: private */
    public int importAllApps() {
        List<String> installed = installedApps();
        int page = this.cfg.current;
        int added = 0;
        for (String pkg : installed) {
            if (this.cfg.containsAnywhere(pkg)) continue;
            int cap = Math.max(12, this.cfg.page(page).cols * 6);
            while (this.cfg.page(page).items.size() >= cap) {
                if (page < this.cfg.pageCount() - 1) page++;
                else this.cfg.addPage();
                cap = Math.max(12, this.cfg.page(page).cols * 6);
            }
            if (this.cfg.addApp(page, pkg)) added++;
        }
        if (added > 0) {
            this.cfg.save(this);
            rebuildAllPages(this.cfg.current);
        }
        return added;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void importSystemLayout() {
        toast("正在读取系统桌面布局…");
        new Thread(new Runnable() {
            @Override public void run() {
                final int added = SystemLayoutImporter.importLayout(DesktopActivity.this, DesktopActivity.this.cfg);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (added > 0) {
                            DesktopActivity.this.cfg.save(DesktopActivity.this);
                            DesktopActivity.this.rebuildAllPages(DesktopActivity.this.cfg.current);
                            DesktopActivity.this.toast(DesktopActivity.this.getString(R.string.import_system_done,
                                    new Object[]{Integer.valueOf(added)}));
                        } else {
                            int fallback = DesktopActivity.this.importAllApps();
                            DesktopActivity.this.toast(fallback > 0
                                    ? DesktopActivity.this.getString(R.string.import_system_fail)
                                    : DesktopActivity.this.getString(R.string.import_all_none));
                        }
                    }
                });
            }
        }).start();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void afterPageChange() {
        this.cfg.save(this);
        rebuildAllPages(Math.min(this.cfg.current, this.cfg.pageCount() - 1));
    }

    private void openDeskTools(String side) {
        Intent i = new Intent(this, DeskToolsActivity.class);
        i.putExtra(DeskToolsActivity.EXTRA_SIDE, side);
        startActivity(i);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void openRecents() {
        if (this.overlay == null || isFinishing()) return;
        if (this.panelOpen) closePanel();
        if (this.recentsView == null) {
            this.recentsView = new RecentsView(this, new RecentsView.Host() {
                @Override public void launch(String pkg) { launchApp(pkg); }
                @Override public void closeRecents() { closeRecents(); }
            });
            this.overlay.addView(this.recentsView, new FrameLayout.LayoutParams(-1, -1));
        }
        this.recentsView.setVisibility(0);
        this.recentsView.show(recentApps());
    }

    private void closeRecents() {
        if (this.recentsView == null) return;
        this.recentsView.animate().alpha(0f).setDuration(160).withEndAction(new Runnable() {
            @Override public void run() {
                if (DesktopActivity.this.recentsView != null) {
                    DesktopActivity.this.recentsView.setVisibility(8);
                    DesktopActivity.this.recentsView.setAlpha(1f);
                }
            }
        }).start();
    }

    private List<AppInfo> recentApps() {
        ArrayList<AppInfo> list = new ArrayList<>();
        try {
            android.app.ActivityManager am = (android.app.ActivityManager) getSystemService("activity");
            List<android.app.ActivityManager.RecentTaskInfo> tasks = am == null ? null
                    : am.getRecentTasks(20, android.app.ActivityManager.RECENT_IGNORE_UNAVAILABLE);
            if (tasks != null) {
                for (android.app.ActivityManager.RecentTaskInfo task : tasks) {
                    android.content.Intent base = task == null ? null : task.baseIntent;
                    android.content.ComponentName cn = base == null ? null : base.getComponent();
                    String pkg = cn == null ? null : cn.getPackageName();
                    if (pkg == null || pkg.equals(getPackageName()) || pkg.equals("android")) continue;
                    boolean dup = false;
                    for (AppInfo a : list) if (a.pkg.equals(pkg)) { dup = true; break; }
                    if (dup) continue;
                    String label = IconCache.label(getPackageManager(), pkg);
                    list.add(new AppInfo(pkg, label == null ? pkg : label));
                    if (list.size() >= 16) break;
                }
            }
        } catch (Throwable ignored) {
        }
        if (list.isEmpty()) {
            List<String> installed = installedApps();
            for (String pkg : installed) {
                list.add(new AppInfo(pkg, IconCache.label(getPackageManager(), pkg)));
                if (list.size() >= 16) break;
            }
        }
        return list;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void openSearch() {
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        linearLayout.setPadding(dp(16), dp(8), dp(16), dp(8));
        EditText editText = new EditText(this);
        editText.setHint(R.string.search_hint);
        editText.setTextSize(13.0f);
        editText.setSingleLine(true);
        linearLayout.addView(editText, new LinearLayout.LayoutParams(-1, -2));
        final List<String> installedApps = new ArrayList<>();
        for (DeskConfig.Flat flat : cfg.flatten()) {
            if (flat != null && flat.pkg != null && !installedApps.contains(flat.pkg)) {
                installedApps.add(flat.pkg);
            }
        }
        final ArrayList arrayList = new ArrayList(installedApps);
        ListView listView = new ListView(this);
        final BaseAdapter baseAdapter = new BaseAdapter() { // from class: com.clearblue.homedeck.DesktopActivity.79
            @Override // android.widget.Adapter
            public long getItemId(int i) {
                return i;
            }

            @Override // android.widget.Adapter
            public int getCount() {
                return arrayList.size();
            }

            @Override // android.widget.Adapter
            public Object getItem(int i) {
                return arrayList.get(i);
            }

            @Override // android.widget.Adapter
            public View getView(int i, View view, ViewGroup viewGroup) {
                LinearLayout linearLayout2 = new LinearLayout(DesktopActivity.this);
                linearLayout2.setOrientation(1);
                linearLayout2.setGravity(1);
                linearLayout2.setPadding(DesktopActivity.this.dp(8), DesktopActivity.this.dp(7), DesktopActivity.this.dp(8), DesktopActivity.this.dp(7));
                String str = (String) arrayList.get(i);
                ImageView imageView = new ImageView(DesktopActivity.this);
                linearLayout2.addView(imageView, new LinearLayout.LayoutParams(DesktopActivity.this.dp(36), DesktopActivity.this.dp(36)));
                IconCache.load(DesktopActivity.this, imageView, str);
                TextView textView = new TextView(DesktopActivity.this);
                textView.setText(IconCache.label(DesktopActivity.this.getPackageManager(), str));
                textView.setTextSize(12.0f);
                textView.setTextColor(-1577230);
                textView.setGravity(17);
                textView.setSingleLine(true);
                textView.setHorizontallyScrolling(true);
                textView.setEllipsize(TextUtils.TruncateAt.MARQUEE);
                textView.setMarqueeRepeatLimit(-1);
                textView.setSelected(true);
                LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, -2);
                layoutParams.topMargin = DesktopActivity.this.dp(5);
                linearLayout2.addView(textView, layoutParams);
                return linearLayout2;
            }
        };
        listView.setAdapter((ListAdapter) baseAdapter);
        linearLayout.addView(listView, new LinearLayout.LayoutParams(-1, dp(300)));
        final HdDialog create = new HdDialog.Builder(this).setTitle(R.string.search_title).setView(linearLayout).setNegativeButton(android.R.string.cancel, null).create();
        listView.setOnItemClickListener(new AdapterView.OnItemClickListener() { // from class: com.clearblue.homedeck.DesktopActivity.80
            @Override // android.widget.AdapterView.OnItemClickListener
            public void onItemClick(AdapterView<?> adapterView, View view, int i, long j) {
                DesktopActivity.this.launchApp((String) arrayList.get(i));
                create.dismiss();
            }
        });
        editText.addTextChangedListener(new TextWatcher() { // from class: com.clearblue.homedeck.DesktopActivity.81
            @Override // android.text.TextWatcher
            public void beforeTextChanged(CharSequence charSequence, int i, int i2, int i3) {
            }

            @Override // android.text.TextWatcher
            public void onTextChanged(CharSequence charSequence, int i, int i2, int i3) {
            }

            @Override // android.text.TextWatcher
            public void afterTextChanged(Editable editable) {
                String lowerCase = editable.toString().trim().toLowerCase(Locale.getDefault());
                arrayList.clear();
                PackageManager packageManager = DesktopActivity.this.getPackageManager();
                for (String str : installedApps) {
                    if (lowerCase.isEmpty() || str.toLowerCase(Locale.getDefault()).contains(lowerCase) || IconCache.label(packageManager, str).toLowerCase(Locale.getDefault()).contains(lowerCase)) {
                        arrayList.add(str);
                    }
                }
                baseAdapter.notifyDataSetChanged();
            }
        });
        create.show();
    }

    private List<String> installedApps() {
        PackageManager packageManager = getPackageManager();
        Intent intent = new Intent("android.intent.action.MAIN");
        intent.addCategory("android.intent.category.LAUNCHER");
        List<ResolveInfo> queryIntentActivities = packageManager.queryIntentActivities(intent, 0);
        ArrayList arrayList = new ArrayList();
        for (ResolveInfo resolveInfo : queryIntentActivities) {
            if (resolveInfo.activityInfo != null) {
                String str = resolveInfo.activityInfo.packageName;
                if (!getPackageName().equals(str) && !arrayList.contains(str)) {
                    arrayList.add(str);
                }
            }
        }
        Collections.sort(arrayList, new Comparator<String>() { // from class: com.clearblue.homedeck.DesktopActivity.82
            @Override // java.util.Comparator
            public int compare(String str2, String str3) {
                return IconCache.label(DesktopActivity.this.getPackageManager(), str2).compareToIgnoreCase(IconCache.label(DesktopActivity.this.getPackageManager(), str3));
            }
        });
        return arrayList;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void exportConfig() {
        Intent intent = new Intent("android.intent.action.CREATE_DOCUMENT");
        intent.addCategory("android.intent.category.OPENABLE");
        intent.setType("application/json");
        intent.putExtra("android.intent.extra.TITLE", "home-deck-backup.json");
        try {
            startActivityForResult(intent, REQ_EXPORT);
        } catch (Throwable unused) {
            toast(getString(R.string.backup_failed));
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void importConfig() {
        Intent intent = new Intent("android.intent.action.OPEN_DOCUMENT");
        intent.addCategory("android.intent.category.OPENABLE");
        intent.setType("*/*");
        try {
            startActivityForResult(intent, REQ_IMPORT);
        } catch (Throwable unused) {
            toast(getString(R.string.backup_bad));
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void applyImported() {
        closeFolder();
        IconPack.apply(this, this.cfg.iconPack);
        IconCache.clear();
        if (this.cfg.wallpaperUri != null) {
            try {
                getContentResolver().takePersistableUriPermission(Uri.parse(this.cfg.wallpaperUri), 1);
            } catch (Throwable unused) {
                this.cfg.wallpaperUri = null;
                this.cfg.save(this);
            }
        }
        this.loadedWallpaper = null;
        applyWallpaper();
        buildDock();
        int clamp = DeskConfig.clamp(this.cfg.current, 0, this.cfg.pageCount() - 1);
        this.cfg.current = clamp;
        rebuildAllPages(clamp);
        rebuildRail();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void resetStyle() {
        ArrayList arrayList = new ArrayList();
        if (this.allScope) {
            for (int i = 0; i < this.cfg.pageCount(); i++) {
                arrayList.add(Integer.valueOf(i));
            }
        } else {
            arrayList.add(Integer.valueOf(this.pager.currentPage()));
        }
        Iterator it = arrayList.iterator();
        while (it.hasNext()) {
            DeskConfig.Page page = this.cfg.page(((Integer) it.next()).intValue());
            page.cols = 4;
            page.iconDp = 56;
            page.radiusDp = 18;
            page.labelSp = 11;
            page.palette = 0;
            page.clock = true;
            page.hideLabels = false;
        }
        this.cfg.reduceMotion = false;
        this.cfg.save(this);
        Iterator it2 = arrayList.iterator();
        while (it2.hasNext()) {
            this.pageViews.get(((Integer) it2.next()).intValue()).bind();
        }
        recolorDock();
        applyBackdrop(this.cfg.current, this.cfg.current, 0.0f);
        toast(getString(R.string.reset_done));
    }

    void launchApp(final String str) {
        final Intent launchIntentForPackage = getPackageManager().getLaunchIntentForPackage(str);
        if (launchIntentForPackage == null) {
            toast(IconCache.label(getPackageManager(), str) + " " + getString(R.string.no_launch));
            return;
        }
        String label = IconCache.label(getPackageManager(), str);
        new HdDialog.Builder(this)
                .setTitle("打开应用")
                .setMessage("确定打开「" + label + "」？")
                .setPositiveButton(android.R.string.ok, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        launchIntentForPackage.addFlags(268435456);
                        try { startActivity(launchIntentForPackage); }
                        catch (Throwable unused) { toast(str); }
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void backToSystem() {
        PackageManager packageManager = getPackageManager();
        Intent intent = new Intent("android.intent.action.MAIN");
        intent.addCategory("android.intent.category.HOME");
        List<ResolveInfo> queryIntentActivities = packageManager.queryIntentActivities(intent, 0);
        final ArrayList arrayList = new ArrayList();
        for (ResolveInfo resolveInfo : queryIntentActivities) {
            if (resolveInfo.activityInfo != null && !getPackageName().equals(resolveInfo.activityInfo.packageName)) {
                arrayList.add(resolveInfo);
            }
        }
        if (arrayList.isEmpty()) {
            toast(getString(R.string.back_none));
            return;
        }
        if (arrayList.size() == 1) {
            openHome((ResolveInfo) arrayList.get(0));
            return;
        }
        String[] strArr = new String[arrayList.size()];
        for (int i = 0; i < arrayList.size(); i++) {
            strArr[i] = String.valueOf(((ResolveInfo) arrayList.get(i)).loadLabel(packageManager));
        }
        new HdDialog.Builder(this).setTitle(R.string.back_title).setItems(strArr, new DialogInterface.OnClickListener() { // from class: com.clearblue.homedeck.DesktopActivity.83
            @Override // android.content.DialogInterface.OnClickListener
            public void onClick(DialogInterface dialogInterface, int i2) {
                DesktopActivity.this.openHome((ResolveInfo) arrayList.get(i2));
            }
        }).setNegativeButton(android.R.string.cancel, null).show();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void openHome(ResolveInfo resolveInfo) {
        Intent intent = new Intent("android.intent.action.MAIN");
        intent.addCategory("android.intent.category.HOME");
        intent.setComponent(new ComponentName(resolveInfo.activityInfo.packageName, resolveInfo.activityInfo.name));
        intent.addFlags(270532608);
        try {
            startActivity(intent);
        } catch (Throwable unused) {
            toast(getString(R.string.back_none));
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void requestRole() {
        CrashGuard.enableHome(this);
        if (HomeRole.isDefault(this)) {
            updateHomeHint();
            toast(getString(R.string.already_default));
        } else {
            if (HomeRole.request(this, 31)) {
                return;
            }
            HomeRole.openSettings(this);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public int dp(int i) {
        return Math.round(i * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable round(int i, int i2, int i3, int i4) {
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setCornerRadius(dp(i2));
        gradientDrawable.setColor(i);
        if (i4 > 0) {
            gradientDrawable.setStroke(dp(i4), i3);
        }
        return gradientDrawable;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void toast(String str) {
        HdToast.show(this, str);
    }

    private int paletteName(int i) {
        switch (i) {
            case 0:
                return R.string.palette_0;
            case 1:
                return R.string.palette_1;
            case 2:
                return R.string.palette_2;
            case 3:
                return R.string.palette_3;
            case 4:
                return R.string.palette_4;
            case 5:
                return R.string.palette_5;
            case 6:
                return R.string.palette_6;
            default:
                return R.string.palette_7;
        }
    }
}
