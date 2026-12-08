package com.winlator;

import android.app.Activity;
import android.app.PictureInPictureParams;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Build;
import android.view.KeyEvent;
import android.view.Menu;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.FrameLayout;
import android.widget.Spinner;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.preference.PreferenceManager;

import com.google.android.material.navigation.NavigationView;
import com.winlator.alsaserver.ALSAClient;
import com.winlator.container.AudioDrivers;
import com.winlator.container.Container;
import com.winlator.container.ContainerManager;
import com.winlator.container.DXWrappers;
import com.winlator.container.GraphicsDrivers;
import com.winlator.container.Shortcut;
import com.winlator.contentdialog.ActiveWindowsDialog;
import com.winlator.contentdialog.AudioDriverConfigDialog;
import com.winlator.contentdialog.ContentDialog;
import com.winlator.execompat.ExeText;
import com.winlator.contentdialog.DXVKConfigDialog;
import com.winlator.contentdialog.DebugDialog;
import com.winlator.contentdialog.ScreenEffectDialog;
import com.winlator.contentdialog.TurnipConfigDialog;
import com.winlator.contentdialog.VKD3DConfigDialog;
import com.winlator.contentdialog.VirGLConfigDialog;
import com.winlator.contentdialog.WineD3DConfigDialog;
import com.winlator.core.AppUtils;
import com.winlator.core.DefaultVersion;
import com.winlator.core.EnvVars;
import com.winlator.core.FileUtils;
import com.winlator.core.GeneralComponents;
import com.winlator.core.KeyValueSet;
import com.winlator.core.LocaleHelper;
import com.winlator.core.PreloaderDialog;
import com.winlator.core.ProcessHelper;
import com.winlator.core.StringUtils;
import com.winlator.core.TarCompressorUtils;
import com.winlator.core.Win32AppWorkarounds;
import com.winlator.core.WineInfo;
import com.winlator.core.WineInstaller;
import com.winlator.core.WineRegistryEditor;
import com.winlator.core.WineStartMenuCreator;
import com.winlator.core.WineThemeManager;
import com.winlator.core.WineUtils;
import com.winlator.inputcontrols.ControlsProfile;
import com.winlator.inputcontrols.ExternalController;
import com.winlator.inputcontrols.InputControlsManager;
import com.winlator.math.Mathf;
import com.winlator.renderer.GLRenderer;
import com.winlator.services.ForegroundService;
import com.winlator.widget.FrameRating;
import com.winlator.widget.InputControlsView;
import com.winlator.widget.MagnifierView;
import com.winlator.widget.TouchpadView;
import com.winlator.widget.XServerView;
import com.winlator.winhandler.TaskManagerDialog;
import com.winlator.winhandler.WinHandler;
import com.winlator.xconnector.UnixSocketConfig;
import com.winlator.xenvironment.RootFS;
import com.winlator.xenvironment.RootFSInstaller;
import com.winlator.xenvironment.XEnvironment;
import com.winlator.xenvironment.components.ALSAServerComponent;
import com.winlator.xenvironment.components.GuestProgramLauncherComponent;
import com.winlator.xenvironment.components.NetworkInfoUpdateComponent;
import com.winlator.xenvironment.components.PulseAudioComponent;
import com.winlator.xenvironment.components.SysVSharedMemoryComponent;
import com.winlator.xenvironment.components.VirGLRendererComponent;
import com.winlator.xenvironment.components.VortekRendererComponent;
import com.winlator.xenvironment.components.XServerComponent;
import com.winlator.xserver.Atom;
import com.winlator.xserver.Property;
import com.winlator.xserver.ScreenInfo;
import com.winlator.xserver.Window;
import com.winlator.xserver.WindowManager;
import com.winlator.xserver.XServer;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.io.File;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.concurrent.Executors;

public class XServerDisplayActivity extends AppCompatActivity implements NavigationView.OnNavigationItemSelectedListener {
    private long startupTimeoutMs = 90000;
    private XServerView xServerView;
    private InputControlsView inputControlsView;
    private TouchpadView touchpadView;
    private XEnvironment environment;
    private DrawerLayout drawerLayout;
    private Container container;
    private XServer xServer;
    private InputControlsManager inputControlsManager;
    private RootFS rootFS;
    private FrameRating frameRating;
    private Runnable editInputControlsCallback;
    private Shortcut shortcut;
    private String[] graphicsDriver = {GraphicsDrivers.DEFAULT_VULKAN_DRIVER, GraphicsDrivers.DEFAULT_OPENGL_DRIVER};
    private String audioDriver = Container.DEFAULT_AUDIO_DRIVER;
    private String dxwrapper = Container.DEFAULT_DXWRAPPER;
    private ScreenInfo screenInfo = new ScreenInfo(Container.DEFAULT_SCREEN_SIZE);
    private KeyValueSet[] dxwrapperConfig;
    private KeyValueSet[] graphicsDriverConfig = {new KeyValueSet(), new KeyValueSet()};
    private KeyValueSet audioDriverConfig;
    private String wincomponents;
    private WineInfo wineInfo;
    private final EnvVars envVars = new EnvVars();
    private EnvVars overrideEnvVars;
    private ClipboardManager clipboardManager;
    private SharedPreferences preferences;
    private final WinHandler winHandler = new WinHandler(this);
    private float globalCursorSpeed = 1.0f;
    private boolean capturePointerOnExternalMouse = true;
    private MagnifierView magnifierView;
    private DebugDialog debugDialog;
    private PreloaderDialog preloaderDialog;
    /** 第一个可渲染窗口出现的时刻，用于区分“正常关窗退出”和“没出窗口就退出”。 */
    private long firstWindowAt = 0L;
    private boolean prefixHasWinHandler = true;
    public int frameRatingWindowId = -1;
    private Win32AppWorkarounds win32AppWorkarounds;
    private String screenEffectProfile;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        AppUtils.setActivityTheme(this);
        super.onCreate(savedInstanceState);
        AppUtils.hideSystemUI(this);
        AppUtils.keepScreenOn(this);
        setContentView(R.layout.xserver_display_activity);
        ForegroundService.startSession(this);

        preloaderDialog = new PreloaderDialog(this);
        preloaderDialog.setFailureActions(this::recreate, this::finish);
        preferences = PreferenceManager.getDefaultSharedPreferences(this);
        boolean useAndroidClipboardOnWine = preferences.getBoolean("use_android_clipboard_on_wine", false);
        clipboardManager = useAndroidClipboardOnWine ? (ClipboardManager)getSystemService(CLIPBOARD_SERVICE) : null;

        drawerLayout = findViewById(R.id.DrawerLayout);
        drawerLayout.setOnApplyWindowInsetsListener((view, windowInsets) -> windowInsets.replaceSystemWindowInsets(0, 0, 0, 0));
        drawerLayout.setDrawerLockMode(DrawerLayout.LOCK_MODE_LOCKED_CLOSED);

        NavigationView navigationView = findViewById(R.id.NavigationView);
        ProcessHelper.removeAllDebugCallbacks();
        boolean enableLogs = preferences.getBoolean("enable_wine_debug", false) || preferences.getInt("box64_logs", 0) >= 1;
        if (enableLogs) ProcessHelper.addDebugCallback(debugDialog = new DebugDialog(this));
        Menu menu = navigationView.getMenu();
        menu.findItem(R.id.menu_item_logs).setVisible(enableLogs);
        navigationView.setNavigationItemSelectedListener(this);

        rootFS = RootFS.find(this);

        if (!isGenerateWineprefix()) {
            ContainerManager containerManager = new ContainerManager(this);
            container = containerManager.getContainerById(getIntent().getIntExtra("container_id", 0));
            containerManager.activateContainer(container);

            boolean wineprefixNeedsUpdate = container.getExtra("wineprefixNeedsUpdate").equals("t");
            if (wineprefixNeedsUpdate) {
                preloaderDialog.show(R.string.updating_system_files);
                WineUtils.updateWineprefix(this, (status) -> {
                    if (status == 0) {
                        container.putExtra("wineprefixNeedsUpdate", null);
                        container.putExtra("wincomponents", null);
                        container.saveData();
                        AppUtils.restartActivity(this);
                    }
                    else finish();
                });
                return;
            }

            win32AppWorkarounds = new Win32AppWorkarounds(this);

            String wineVersion = container.getWineVersion();
            wineInfo = WineInfo.fromIdentifier(this, wineVersion);

            if (wineInfo != WineInfo.MAIN_WINE_INFO) rootFS.setWinePath(wineInfo.path);

            String shortcutPath = getIntent().getStringExtra("shortcut_path");
            if (shortcutPath != null && !shortcutPath.isEmpty()) shortcut = new Shortcut(container, new File(shortcutPath));

            String graphicsDriver = container.getGraphicsDriver();
            audioDriver = container.getAudioDriver();
            String dxwrapper = container.getDXWrapper();
            wincomponents = container.getWinComponents();
            String dxwrapperConfig = container.getDXWrapperConfig();
            String graphicsDriverConfig = container.getGraphicsDriverConfig();
            audioDriverConfig = new KeyValueSet(container.getAudioDriverConfig());
            screenInfo = resolveScreenInfo(container.getScreenSize());

            if (shortcut != null) {
                graphicsDriver = shortcut.getExtra("graphicsDriver", container.getGraphicsDriver());
                audioDriver = shortcut.getExtra("audioDriver", container.getAudioDriver());
                dxwrapper = shortcut.getExtra("dxwrapper", container.getDXWrapper());
                wincomponents = shortcut.getExtra("wincomponents", container.getWinComponents());
                dxwrapperConfig = shortcut.getExtra("dxwrapperConfig", container.getDXWrapperConfig());
                graphicsDriverConfig = shortcut.getExtra("graphicsDriverConfig", container.getGraphicsDriverConfig());
                audioDriverConfig = new KeyValueSet(shortcut.getExtra("audioDriverConfig", container.getAudioDriverConfig()));
                screenInfo = resolveScreenInfo(shortcut.getExtra("screenSize", container.getScreenSize()));

                String dinputMapperType = shortcut.getExtra("dinputMapperType");
                if (!dinputMapperType.isEmpty()) winHandler.gamepadHandler.setDInputMapperType(Byte.parseByte(dinputMapperType));

                win32AppWorkarounds.applyStartupWorkarounds(!shortcut.wmClass.isEmpty() ? shortcut.wmClass : shortcut.path);
            }
            else {
                Intent intent = getIntent();
                if (intent.hasExtra("exec_path")) win32AppWorkarounds.applyStartupWorkarounds(FileUtils.getName(intent.getStringExtra("exec_path")));
            }

            this.graphicsDriver = GraphicsDrivers.parseIdentifiers(graphicsDriver);
            this.graphicsDriverConfig = GraphicsDrivers.parseConfigs(graphicsDriver, graphicsDriverConfig);
            this.dxwrapper = DXWrappers.parseIdentifier(dxwrapper);
            this.dxwrapperConfig = DXWrappers.parseConfigs(dxwrapper, dxwrapperConfig);

            if (RootFSInstaller.isX86_64()) {
                this.graphicsDriver = new String[]{"none", "none"};
                this.graphicsDriverConfig = new KeyValueSet[]{new KeyValueSet(), new KeyValueSet()};
                this.dxwrapper = DXWrappers.WINED3D;
                if (audioDriver == null || !audioDriver.equals(AudioDrivers.ALSA)) audioDriver = AudioDrivers.ALSA;
            }
        }

        preloaderDialog.show(R.string.starting_up);
        preloaderDialog.setProgress(8);
        inputControlsManager = new InputControlsManager(this);
        xServer = new XServer(this, screenInfo);
        xServer.setWinHandler(winHandler);
        final boolean[] flags = {false, shortcut != null || getIntent().hasExtra("exec_path")};
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            if (!flags[0] && preloaderDialog.isShowing()) {
                String timeout = ExeText.timeoutMsg(preloaderDialog.getStage());
                String output = com.winlator.core.ProcessHelper.getLastOutput().trim();
                if (!output.isEmpty()) {
                    if (output.length() > 1400) output = "…\n" + output.substring(output.length() - 1400);
                    timeout += "\n\n" + ExeText.startupOutput() + "\n" + output;
                }
                else timeout += "\n\n" + ExeText.noProcessOutput();
                preloaderDialog.showFailure(timeout);
            }
        }, startupTimeoutMs);
        xServer.windowManager.addOnWindowModificationListener(new WindowManager.OnWindowModificationListener() {
            @Override
            public void onUpdateWindowContent(Window window) {
                if (window.id == frameRatingWindowId) frameRating.update();
            }

            @Override
            public void onMapWindow(Window window) {
                if (!flags[0] && window.isRenderable() && !window.getClassName().isEmpty()) {
                    updateCursorVisibility();
                    preloaderDialog.setProgressOnUiThread(100, ExeText.stageDone());
                    preloaderDialog.closeOnUiThread();
                    flags[0] = true;
                    firstWindowAt = System.currentTimeMillis();
                }

                if (flags[1] && window.attributes.isViewable() && window.isDesktopWindow()) {
                    window.attributes.setViewable(false);
                    if (window.attributes.isEnabled()) window.disableAllDescendants();
                }

                if (win32AppWorkarounds != null) win32AppWorkarounds.applyWindowWorkarounds(window);
                changeFrameRatingVisibility(window, true);
            }

            @Override
            public void onUnmapWindow(Window window) {
                changeFrameRatingVisibility(window, false);
            }
        });

        setupUI();

        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                preloaderDialog.setProgressOnUiThread(15, ExeText.stagePatches());
                if (!isGenerateWineprefix()) {
                    setupWineSystemFiles();
                    preloaderDialog.setProgressOnUiThread(30, ExeText.stageComponents());
                    extractGraphicsDriverFiles();
                    changeWineAudioDriver();
                }
                preloaderDialog.setProgressOnUiThread(40, ExeText.stageXServer());
                setupXEnvironment();
                preloaderDialog.setProgressOnUiThread(75, ExeText.stageWindow());
            }
            catch (Throwable t) {
                com.winlator.execompat.CrashStore.trace(this, "启动失败: " + t.getClass().getSimpleName() + ": " + t.getMessage());
                preloaderDialog.showFailureOnUiThread("启动失败：" + t.getClass().getSimpleName() + "\n" + t.getMessage()
                        + (com.winlator.core.ProcessHelper.getLastError().isEmpty() ? "" : "\n进程：" + com.winlator.core.ProcessHelper.getLastError()));
            }
        });
    }

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocaleHelper.setSystemLocale(newBase));
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == MainActivity.EDIT_INPUT_CONTROLS_REQUEST_CODE && resultCode == Activity.RESULT_OK) {
            if (editInputControlsCallback != null) {
                editInputControlsCallback.run();
                editInputControlsCallback = null;
            }
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);

        if (hasFocus) {
            if (capturePointerOnExternalMouse) {
                // Captured events are delivered to the focused view.
                View captureView = inputControlsView.getVisibility() == View.VISIBLE ? inputControlsView : touchpadView;
                if (captureView.requestFocus()) captureView.requestPointerCapture();
            }

            if (winHandler != null && clipboardManager != null && clipboardManager.hasPrimaryClip()) {
                ClipData primaryClip = clipboardManager.getPrimaryClip();
                if (primaryClip != null && primaryClip.getItemCount() > 0) {
                    winHandler.setClipboardData(primaryClip.getItemAt(0).getText().toString());
                }
            }
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (environment != null) {
            xServerView.onResume();
            environment.onResume();
        }
        ForegroundService.onResumeSession(this);
    }

    @Override
    public void onPause() {
        ForegroundService.onPauseSession(this);
        super.onPause();
        if (environment != null && !isInPictureInPictureMode()) {
            environment.onPause();
            xServerView.onPause();
        }
    }

    @Override
    public void onPictureInPictureModeChanged(boolean isInPictureInPictureMode, Configuration newConfig) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig);
        ForegroundService.setPipMode(isInPictureInPictureMode);
    }

    @Override
    protected void onDestroy() {
        com.winlator.execompat.FloatState.endGame();
        winHandler.stop();
        if (environment != null) environment.stopEnvironmentComponents();
        ForegroundService.stopSession(this);
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (preloaderDialog != null && preloaderDialog.isShowing()) {
            if (preloaderDialog.isFailed()) finish();
            return;
        }
        if (environment != null) {
            if (!drawerLayout.isDrawerOpen(GravityCompat.START)) {
                drawerLayout.openDrawer(GravityCompat.START);
            }
            else drawerLayout.closeDrawers();
        }
    }

    @Override
    public boolean onNavigationItemSelected(@NonNull MenuItem item) {
        final GLRenderer renderer = xServerView.getRenderer();
        switch (item.getItemId()) {
            case R.id.menu_item_keyboard:
                AppUtils.showKeyboard(this);
                drawerLayout.closeDrawers();
                break;
            case R.id.menu_item_input_controls:
                showInputControlsDialog();
                drawerLayout.closeDrawers();
                break;
            case R.id.menu_item_toggle_fullscreen:
                renderer.toggleFullscreen();
                drawerLayout.closeDrawers();
                break;
            case R.id.menu_item_task_manager:
                (new TaskManagerDialog(this)).show();
                drawerLayout.closeDrawers();
                break;
            case R.id.menu_item_active_windows:
                (new ActiveWindowsDialog(this)).show();
                drawerLayout.closeDrawers();
                break;
            case R.id.menu_item_magnifier:
                if (magnifierView == null) {
                    final FrameLayout container = findViewById(R.id.FLXServerDisplay);
                    magnifierView = new MagnifierView(this);
                    magnifierView.setZoomButtonCallback((value) -> {
                        renderer.setMagnifierZoom(Mathf.clamp(renderer.getMagnifierZoom() + value, 1.0f, 3.0f));
                        magnifierView.setZoomValue(renderer.getMagnifierZoom());
                    });
                    magnifierView.setZoomValue(renderer.getMagnifierZoom());
                    magnifierView.setHideButtonCallback(() -> {
                        container.removeView(magnifierView);
                        magnifierView = null;
                    });
                    container.addView(magnifierView);
                }
                drawerLayout.closeDrawers();
                break;
            case R.id.menu_item_screen_effect:
                (new ScreenEffectDialog(this)).show();
                drawerLayout.closeDrawers();
                break;
            case R.id.menu_item_pip_mode:
                PictureInPictureParams pipParams = (new PictureInPictureParams.Builder())
                    .setAspectRatio(screenInfo.aspectRatio())
                    .build();
                enterPictureInPictureMode(pipParams);
                drawerLayout.closeDrawers();
                break;
            case R.id.menu_item_logs:
                debugDialog.show();
                drawerLayout.closeDrawers();
                break;
            case R.id.menu_item_touchpad_help:
                showTouchpadHelpDialog();
                break;
            case R.id.menu_item_exit:
                exit();
                break;
        }
        return true;
    }

    public SharedPreferences getPreferences() {
        return preferences;
    }

    private void exit() {
        // 0033 之前这里会重启整个插件回到首页，进程一退出就像“闪一下就回主页”，
        // 而且把刚刚的启动日志一起清掉了。现在只关当前会话，退出原因交给调用方提示。
        winHandler.stop();
        if (environment != null) environment.stopEnvironmentComponents();
        ForegroundService.stopSession(this);
        com.winlator.execompat.FloatState.endGame();
        finish();
    }

    private void setupWineSystemFiles() {
        String appVersion = String.valueOf(AppUtils.getVersionCode(this));
        String rfsVersion = String.valueOf(rootFS.getVersion());
        boolean containerDataChanged = false;

        boolean wineprefixWasUpdated = WineUtils.isWineprefixWasUpdated(container);
        if (!container.getExtra("appVersion").equals(appVersion) || !container.getExtra("rfsVersion").equals(rfsVersion) || wineprefixWasUpdated) {
            applyGeneralPatches(container);
            container.putExtra("appVersion", appVersion);
            container.putExtra("rfsVersion", rfsVersion);
            containerDataChanged = true;
        }

        if (verifyUserRegistry()) containerDataChanged = true;
        if (extractDXWrapperFiles()) containerDataChanged = true;

        if (!wincomponents.equals(container.getExtra("wincomponents"))) {
            extractWinComponentFiles();
            container.putExtra("wincomponents", wincomponents);
            containerDataChanged = true;
        }

        String desktopTheme = container.getDesktopTheme();
        if (!(desktopTheme+","+xServer.screenInfo).equals(container.getExtra("desktopTheme"))) {
            WineThemeManager.apply(this, new WineThemeManager.ThemeInfo(desktopTheme), xServer.screenInfo);
            container.putExtra("desktopTheme", desktopTheme+","+xServer.screenInfo);
            containerDataChanged = true;
        }

        // 0036：容器模板里没有 winhandler.exe 和字体，导致启动用的 C:\windows\winhandler.exe 根本不存在，
        // Wine 跑完 explorer 就 0 退出、一个窗口都不出。这里每次启动前补齐（已存在则跳过）。
        ensurePrefixAssets();

        WineStartMenuCreator.create(this, container);
        WineUtils.createDosdevicesSymlinks(container, true);

        String startupSelection = String.valueOf(container.getStartupSelection());
        if (!startupSelection.equals(container.getExtra("startupSelection")) || wineprefixWasUpdated) {
            WineUtils.changeServicesStatus(container, container.getStartupSelection());
            container.putExtra("startupSelection", startupSelection);
            containerDataChanged = true;
        }

        boolean openAndroidBrowserFromWine = preferences.getBoolean("open_android_browser_from_wine", true);
        String openAndroidBrowserFromWineStr = openAndroidBrowserFromWine ? "t" : "f";
        if (!openAndroidBrowserFromWineStr.equals(container.getExtra("openAndroidBrowserFromWine")) || wineprefixWasUpdated) {
            WineUtils.changeBrowsersRegistryKey(container, openAndroidBrowserFromWine);
            container.putExtra("openAndroidBrowserFromWine", openAndroidBrowserFromWineStr);
            containerDataChanged = true;
        }

        if (containerDataChanged) container.saveData();
    }


    /** 把 winhandler.exe 与 Fonts 补进容器 prefix；老容器也会在这次升级后被修好。 */
    private void ensurePrefixAssets() {
        if (container == null) {
            com.winlator.core.ProcessHelper.noteHeader("prefix 补全: container=null，跳过");
            return;
        }
        try {
            File containerDir = container.getRootDir();
            File winHandler = new File(containerDir, ".wine/drive_c/windows/winhandler.exe");
            File fontsDir = new File(containerDir, ".wine/drive_c/windows/Fonts");
            boolean fontsOk = fontsDir.isDirectory() && fontsDir.listFiles() != null && fontsDir.listFiles().length > 0;
            if (!winHandler.isFile() || !fontsOk) {
                com.winlator.core.TarCompressorUtils.extract(com.winlator.core.TarCompressorUtils.Type.XZ, this, "wine_prefix_extra.txz", containerDir);
                com.winlator.core.ProcessHelper.noteHeader("prefix 补全: 已写入 " + containerDir);
            }
            com.winlator.core.ProcessHelper.noteHeader("prefix 检查: winhandler.exe=" + winHandler.isFile() + "(" + winHandler.length() + "B)"
                    + " fonts=" + (fontsDir.listFiles() == null ? 0 : fontsDir.listFiles().length)
                    + " dir=" + containerDir);
            prefixHasWinHandler = winHandler.isFile();
        }
        catch (Throwable t) {
            com.winlator.core.ProcessHelper.noteHeader("prefix 补全失败: " + t);
        }
    }

    /** 把入口的 .execompat_run.bat 解析成真实 exe 与参数；bat 入口则重写成 call 版本。 */
    private void resolveRunnerBat() {
        try {
            Intent intent = getIntent();
            String exec = intent == null ? null : intent.getStringExtra("exec_path");
            if (exec == null || exec.isEmpty()) return;
            if (!exec.toLowerCase(java.util.Locale.ENGLISH).endsWith(".execompat_run.bat")) return;
            File bat = new File(exec);
            if (!bat.isFile()) return;

            File dir = bat.getParentFile();
            com.winlator.core.ProcessHelper.noteHeader("import dir: " + (dir == null ? "?" : dir.getAbsolutePath()));
            com.winlator.core.ProcessHelper.noteHeader("import listing:\n" + listDir(dir, 0, 40));

            String[] parsed = com.winlator.execompat.PackageImporter.parseRunnerTarget(bat);
            String target = parsed == null || parsed[0] == null ? "" : parsed[0];
            String args = parsed == null || parsed[1] == null ? "" : parsed[1].trim();
            String rel = target.replace('\\', '/').replace("%CD%/", "").replace("%~dp0", "").replace("./", "");
            File entry = rel.isEmpty() ? null : (rel.startsWith("/") ? new File(rel) : new File(dir, rel));
            if (entry != null && !entry.isFile()) {
                File hit = com.winlator.execompat.PackageImporter.findByName(dir, new File(rel).getName(), 0);
                com.winlator.core.ProcessHelper.noteHeader("runner 相对路径未命中: " + rel
                        + " -> " + entry.getAbsolutePath()
                        + (hit != null ? " / 递归找到: " + hit.getAbsolutePath() : " / 递归也没找到"));
                entry = hit;
                if (hit != null) target = hit.getName();
            }
            // 0045：批处理解析不出入口（例如上一版自己写的 call 行），直接按目录猜一个入口。
            if (entry == null || !entry.isFile()) {
                File guess = com.winlator.execompat.PackageImporter.guessEntry(dir);
                com.winlator.core.ProcessHelper.noteHeader("runner 解析失败: bat 里没读到入口"
                        + "，目录里猜到的入口=" + (guess == null ? "无" : guess.getName()));
                if (guess == null) return;
                entry = guess;
                target = guess.getAbsolutePath();
            }
            // 把入口本体（如果本身是脚本）的开头也写进日志，能看出它到底想跑什么。
            if (com.winlator.execompat.PackageImporter.isBatchTarget(entry.getName())) {
                String body = com.winlator.core.FileUtils.readString(entry);
                if (body != null) {
                    if (body.length() > 1200) body = body.substring(0, 1200) + "\n…";
                    com.winlator.core.ProcessHelper.noteHeader("entry bat: " + entry.getAbsolutePath() + "\n" + body.trim());
                }
            }

            // 0046：.bat/.cmd 入口，三套方案依次尝试，任何一套成功就 return
            if (com.winlator.execompat.PackageImporter.isBatchTarget(target) || com.winlator.execompat.PackageImporter.isBatchTarget(entry.getName())) {
                File driveC = com.winlator.execompat.PackageImporter.driveCRoot(entry);
                // 方案 A：脚本里就是 javaw/java -jar —— 抽出 jar，直接调内置 JRE，不经过 cmd/call/中文路径
                String[] jarEntry = com.winlator.execompat.PackageImporter.detectJarEntry(entry);
                if (jarEntry != null && driveC != null) {
                    com.winlator.core.ProcessHelper.noteHeader("java 入口: jar=" + jarEntry[0]
                            + (jarEntry[1].isEmpty() ? "" : " args=" + jarEntry[1]));
                    boolean jre = com.winlator.execompat.JreRuntime.ensure(this, driveC);
                    com.winlator.core.ProcessHelper.noteHeader("jre: " + (jre ? "就绪 " + com.winlator.execompat.JreRuntime.JRE_DOS : "不可用（解压失败或无资产）"));
                    if (jre && com.winlator.execompat.PackageImporter.writeJavaRunner(bat, driveC, new File(jarEntry[0]), jarEntry[1])) {
                        // 0050：Java 走解释器档位时极慢，给足 240 秒再判定"没出窗口"
                        startupTimeoutMs = 240000;
                        com.winlator.core.ProcessHelper.noteHeader("runner 改写(java 直启): java.exe -jar " + jarEntry[0]);
                        return;
                    }
                }
                // 方案 B：把脚本镜像到纯 ASCII 路径 C:\ecx\<name>，用 start /wait 起（call 在 wine 里对引号有 bug）
                String dos = entry.isFile() ? com.winlator.execompat.PackageImporter.toDosPath(entry) : null;
                File mirror = entry.isFile() ? com.winlator.execompat.PackageImporter.mirrorToAscii(entry, driveC) : null;
                String mirrorDos = mirror == null ? null : com.winlator.execompat.PackageImporter.dosOf(driveC, mirror);
                if (mirrorDos != null) {
                    com.winlator.execompat.PackageImporter.upgradeRunner(bat, mirrorDos);
                    com.winlator.core.ProcessHelper.noteHeader("runner 改写(start/ascii 镜像): " + mirrorDos
                            + "（原入口 " + (dos == null ? target : dos) + "）");
                    return;
                }
                // 方案 C：镜像失败，退回原始路径 + start /wait
                com.winlator.execompat.PackageImporter.upgradeRunner(bat, dos);
                com.winlator.core.ProcessHelper.noteHeader("runner 改写(start/wait 原路径): " + (dos == null ? target : dos)
                        + (args.isEmpty() ? "" : " args=" + args));
                return;
            }

            if (entry.isFile()) {
                intent.putExtra("exec_path", entry.getAbsolutePath());
                if (!args.isEmpty()) getOverrideEnvVars().put("EXTRA_EXEC_ARGS", args);
                com.winlator.core.ProcessHelper.noteHeader("runner 直启: " + entry.getAbsolutePath()
                        + (args.isEmpty() ? "" : " args=" + args));
            }
            else {
                com.winlator.execompat.PackageImporter.upgradeRunner(bat);
                com.winlator.core.ProcessHelper.noteHeader("runner 改写: 入口确实不存在，保持批处理 " + target);
            }
        }
        catch (Throwable t) {
            com.winlator.core.ProcessHelper.noteHeader("runner 解析异常: " + t);
        }
    }

    /** 把导入目录列出来写进日志，下次不用猜里面到底有什么。 */
    private String listDir(File dir, int depth, int budget) {
        StringBuilder sb = new StringBuilder();
        collectDir(dir, depth, 0, budget, sb);
        return sb.length() == 0 ? "(空)" : sb.toString().trim();
    }

    private int collectDir(File dir, int depth, int count, int budget, StringBuilder sb) {
        if (dir == null || !dir.isDirectory() || depth > 3 || count >= budget) return count;
        File[] list = dir.listFiles();
        if (list == null) return count;
        java.util.Arrays.sort(list, new java.util.Comparator<File>() {
            public int compare(File a, File b) { return a.getName().compareToIgnoreCase(b.getName()); }
        });
        for (File f : list) {
            if (count >= budget) break;
            String pad = depth == 0 ? "" : "  ";
            for (int i = 0; i < depth; i++) pad += "  ";
            if (f.isDirectory()) {
                sb.append(pad).append("[D] ").append(f.getName()).append("/\n");
                count = collectDir(f, depth + 1, count + 1, budget, sb);
            }
            else {
                sb.append(pad).append(f.getName()).append(" (").append(f.length()).append("B)\n");
                count++;
            }
        }
        return count;
    }

    /** 失败时把程序自己写的 .execompat_run.log 一起带上，能看出 bat 到底跑到哪一步。 */
    private String readRunnerLog() {
        try {
            String exec = preferences.getString("last_game_exec", "");
            if ((exec == null || exec.isEmpty()) && getIntent() != null) {
                String fromIntent = getIntent().getStringExtra("exec_path");
                if (fromIntent != null) exec = new File(fromIntent).getName().endsWith(".execompat_run.bat")
                        ? fromIntent : new File(fromIntent).getParent() + "/.execompat_run.bat";
            }
            if (exec == null || exec.isEmpty()) return "";
            File dir = new File(exec).getParentFile();
            File log = dir == null ? null : new File(dir, ".execompat_run.log");
            if (log == null || !log.isFile()) return "";
            String text = com.winlator.core.FileUtils.readString(log);
            if (text == null) return "";
            text = text.trim();
            if (text.length() > 2000) text = "…\n" + text.substring(text.length() - 2000);
            return text;
        }
        catch (Throwable t) { return ""; }
    }

    /** X socket 目录必须早于 XServerComponent 绑定就存在，否则 bind 会失败。 */
    private void prepareX11SocketDir() {
        try {
            File rootTmp = new File(rootFS.getRootDir(), "tmp");
            File rootX11 = new File(rootTmp, ".X11-unix");
            if (!rootX11.isDirectory()) rootX11.mkdirs();
            File appTmp = new File(getApplicationInfo().dataDir, "tmp");
            if (!appTmp.isDirectory()) appTmp.mkdirs();
            File linkX11 = new File(appTmp, ".X11-unix");
            if (!linkX11.exists()) android.system.Os.symlink(rootX11.getAbsolutePath(), linkX11.getAbsolutePath());
        }
        catch (Throwable t) {
            com.winlator.core.ProcessHelper.noteHeader("x11 目录准备失败: " + t);
        }
    }

    private void setupXEnvironment() {
        prepareX11SocketDir();
        String rootPath = rootFS.getRootDir().getPath();
        envVars.put("MESA_DEBUG", "silent");
        envVars.put("MESA_NO_ERROR", "1");
        boolean x86_64 = RootFSInstaller.isX86_64();
        envVars.put("WINEPREFIX", x86_64 ? RootFS.WINEPREFIX : rootPath+RootFS.WINEPREFIX);
        envVars.put("WINE_DO_NOT_CREATE_DXGI_DEVICE_MANAGER", "1");

        boolean enableWineDebug = preferences.getBoolean("enable_wine_debug", false);
        String wineDebugChannels = preferences.getString("wine_debug_channels", SettingsFragment.DEFAULT_WINE_DEBUG_CHANNELS);
        envVars.put("WINEDEBUG", enableWineDebug && !wineDebugChannels.isEmpty() ? "+"+wineDebugChannels.replace(",", ",+") : "-all");

        FileUtils.clear(rootFS.getTmpDir());

        GuestProgramLauncherComponent guestProgramLauncherComponent = new GuestProgramLauncherComponent();

        if (container != null) {
            if (container.getHUDMode() == FrameRating.Mode.FULL.ordinal()) envVars.put("X11_WND_GPU_INFO", "1");

            // 0042：不管从插件列表、快捷方式还是 startRunner 进来，只要入口是旧批处理，
            // 就在这里解析成真实 exe 直接交给 winhandler，彻底不经过 cmd。
            resolveRunnerBat();
            String desktopName = shortcut != null || getIntent().hasExtra("exec_path") ? "nogui" : "shell";
            Intent launchIntent = getIntent();
            String extraExecArgs = launchIntent == null ? null : launchIntent.getStringExtra("exec_args");
            if (extraExecArgs != null && !extraExecArgs.isEmpty()) getOverrideEnvVars().put("EXTRA_EXEC_ARGS", extraExecArgs);
            String direct = "wine explorer /desktop="+desktopName+","+xServer.screenInfo+" "+getWineStartCommand();
            // 0037：容器里要是没有 winhandler.exe（老容器/模板异常），不再把启动押在它身上，直接跑入口。
            String guestExecutable = prefixHasWinHandler ? direct : "wine explorer /desktop="+desktopName+","+xServer.screenInfo+" "+getDirectStartCommand();
            guestProgramLauncherComponent.setGuestExecutable(guestExecutable);

            envVars.putAll(container.getEnvVars());
            if (shortcut != null) envVars.putAll(shortcut.getExtra("envVars"));
            if (!envVars.has("WINEESYNC")) envVars.put("WINEESYNC", new java.io.File("/dev/shm").isDirectory() ? "1" : "0");
            // 0035：默认打开 Wine 错误通道，日志开头就能看到真正的失败原因（fixme 仍然关掉，避免刷屏）。
            if (!envVars.has("WINEDEBUG")) envVars.put("WINEDEBUG", "err+all,fixme-all");
            // 把这次实际执行的命令写进日志开头，便于对照根因。
            android.util.Log.i("ExeCompat", "launch: " + guestExecutable);
            com.winlator.core.ProcessHelper.noteHeader("launch: " + guestExecutable);

            guestProgramLauncherComponent.setBox64Preset(shortcut != null ? shortcut.getExtra("box64Preset", container.getBox64Preset()) : container.getBox64Preset());
        }

        if (x86_64) {
            envVars.put("LIBGL_ALWAYS_SOFTWARE", "1");
            envVars.put("MESA_LOADER_DRIVER_OVERRIDE", "swrast");
            envVars.put("GALLIUM_DRIVER", "llvmpipe");
        }

        environment = new XEnvironment(this, rootFS);
        environment.addComponent(new SysVSharedMemoryComponent(xServer, UnixSocketConfig.create(rootPath, UnixSocketConfig.SYSVSHM_SERVER_PATH)));
        environment.addComponent(new XServerComponent(xServer, UnixSocketConfig.create(rootPath, UnixSocketConfig.XSERVER_PATH)));
        environment.addComponent(new NetworkInfoUpdateComponent());

        if (audioDriver.equals(AudioDrivers.ALSA)) {
            envVars.put("ANDROID_ALSA_SERVER", x86_64 ? UnixSocketConfig.ALSA_SERVER_PATH : rootPath+UnixSocketConfig.ALSA_SERVER_PATH);
            envVars.put("ANDROID_ASERVER_USE_SHM", ALSAClient.USE_SHARED_MEMORY ? "true" : "false");

            ALSAClient.Options options = ALSAClient.Options.fromKeyValueSet(audioDriverConfig);
            environment.addComponent(new ALSAServerComponent(UnixSocketConfig.create(rootPath, UnixSocketConfig.ALSA_SERVER_PATH), options));
        }
        else if (audioDriver.equals(AudioDrivers.PULSEAUDIO)) {
            PulseAudioComponent pulseAudioComponent = new PulseAudioComponent(UnixSocketConfig.create(rootPath, UnixSocketConfig.PULSE_SERVER_PATH));
            envVars.put("PULSE_SERVER", rootPath+UnixSocketConfig.PULSE_SERVER_PATH);

            if (!audioDriverConfig.isEmpty()) {
                envVars.put("PULSE_LATENCY_MSEC", audioDriverConfig.getInt("latencyMillis", AudioDriverConfigDialog.DEFAULT_LATENCY_MILLIS));
                pulseAudioComponent.setVolume(audioDriverConfig.getFloat("volume", AudioDriverConfigDialog.DEFAULT_VOLUME));
                pulseAudioComponent.setPerformanceMode(audioDriverConfig.getInt("performanceMode", AudioDriverConfigDialog.DEFAULT_PERFORMANCE_MODE));
            }
            else envVars.put("PULSE_LATENCY_MSEC", AudioDriverConfigDialog.DEFAULT_LATENCY_MILLIS);
            environment.addComponent(pulseAudioComponent);
        }

        if (graphicsDriver[0].equals(GraphicsDrivers.VORTEK)) {
            VortekRendererComponent.Options options = VortekRendererComponent.Options.fromKeyValueSet(this, graphicsDriverConfig[0]);
            VortekRendererComponent vortekRendererComponent = new VortekRendererComponent(xServer, UnixSocketConfig.create(rootPath, UnixSocketConfig.VORTEK_SERVER_PATH), options);
            environment.addComponent(vortekRendererComponent);
        }
        if (graphicsDriver[1].equals(GraphicsDrivers.VIRGL)) {
            environment.addComponent(new VirGLRendererComponent(xServer, UnixSocketConfig.create(rootPath, UnixSocketConfig.VIRGL_SERVER_PATH)));
        }

        guestProgramLauncherComponent.setEnvVars(envVars);
        guestProgramLauncherComponent.setTerminationCallback((status) -> {
            long sinceWindow = firstWindowAt > 0 ? System.currentTimeMillis() - firstWindowAt : -1;
            boolean showedWindow = firstWindowAt > 0;
            // 0041：只有稳定跑满 30 秒才算“正常关窗”，否则一律留在失败页给出证据，
            // 避免“窗口闪一下就被带回主页、什么都看不到”。
            if (status == 0 && showedWindow && sinceWindow > 30000) {
                exit();
                return;
            }
            String error = com.winlator.core.ProcessHelper.getLastError();
            // 0035：Wine 的报错在输出最前面，box64 的 Signal 刷屏在最后，所以这里取“开头”。
            String output = com.winlator.core.ProcessHelper.getLastOutputHead(1600).trim();
            StringBuilder message = new StringBuilder();
            if (status == 0) {
                message.append(showedWindow
                        ? ExeText.windowThenExit((int)Math.max(1, sinceWindow / 1000), 0)
                        : ExeText.t("Wine 已启动，但没有任何窗口出现就退出了（状态 0）",
                                "Wine 已啟動，但沒有任何視窗出現就結束了（狀態 0）",
                                "Wine started but exited 0 without ever showing a window"));
            }
            else message.append(ExeText.wineExitMsg(status));
            if (!error.isEmpty()) message.append("\n").append(error);
            if (!output.isEmpty()) message.append("\n\n").append(ExeText.startupOutput()).append("\n").append(output);
            else message.append("\n\n").append(ExeText.noProcessOutput());
            // 0041：从完整输出里摘出真正的错误行，避免用户只看到一屏 box64 噪音。
            String suspects = extractSuspects();
            message.append("\n\n").append(ExeText.suspectTitle()).append("\n").append(suspects);
            String runner = readRunnerLog();
            if (!runner.isEmpty()) message.append("\n\n--- ").append(ExeText.runnerLogTitle()).append(" ---\n").append(runner);
            final String finalMessage = message.toString();
            try {
                com.winlator.core.ProcessHelper.noteHeader("exit: status=" + status + " window=" + showedWindow + " ms=" + sinceWindow);
            }
            catch (Throwable ignored) {}
            preloaderDialog.showFailureOnUiThread(finalMessage);
        });
        environment.addComponent(guestProgramLauncherComponent);

        if (isGenerateWineprefix()) {
            wineInfo = getIntent().getParcelableExtra("wine_info");
            if (wineInfo != null) WineInstaller.generateWineprefix(wineInfo, environment);
        }
        if (overrideEnvVars != null) {
            envVars.putAll(overrideEnvVars);
            overrideEnvVars = null;
        }
        preloaderDialog.setProgressOnUiThread(65, ExeText.stageXServer());
        environment.startEnvironmentComponents();
        preloaderDialog.setProgressOnUiThread(82, ExeText.stageWindow());

        winHandler.start();
        envVars.clear();
        graphicsDriver = null;
        dxwrapperConfig = null;
        graphicsDriverConfig = null;
        audioDriver = null;
        audioDriverConfig = null;
        wincomponents = null;
    }

    /** 从进程输出里挑出最可能是原因的报错行（去重、限量）。 */
    private String extractSuspects() {
        String raw = "";
        try {
            raw = com.winlator.core.ProcessHelper.getLastOutputHead(200000);
        }
        catch (Throwable ignored) {}
        if (raw == null || raw.isEmpty()) return ExeText.noSuspect();
        java.util.LinkedHashSet<String> picked = new java.util.LinkedHashSet<>();
        for (String line : raw.split("\n")) {
            String s = line.trim();
            if (s.isEmpty()) continue;
            String l = s.toLowerCase();
            boolean hit = l.contains(":err:") || l.contains("err:module") || l.contains("not found")
                    || l.contains("cannot find") || l.contains("no such file")
                    || l.contains("unhandled exception") || l.contains("failed to")
                    || l.contains("could not load") || l.contains("is not a valid win32")
                    || l.contains("bad exe format") || l.contains("missing")
                   ;
            if (!hit) continue;
            if (s.length() > 220) s = s.substring(0, 220) + "…";
            picked.add(s);
            if (picked.size() >= 14) break;
        }
        if (picked.isEmpty()) {
            String runner = readRunnerLog();
            if (runner != null && !runner.isEmpty()) {
                StringBuilder sb = new StringBuilder();
                for (String line : runner.split("\n")) {
                    String s2 = line.trim();
                    if (s2.isEmpty()) continue;
                    if (s2.contains("Can't recognize") || s2.contains("[error]") || s2.contains("[exit]")
                            || s2.toLowerCase(java.util.Locale.ENGLISH).contains("not found")) {
                        sb.append("· ").append(s2.length() > 200 ? s2.substring(0, 200) + "…" : s2).append("\n");
                    }
                }
                if (sb.length() > 0) return sb.toString().trim();
            }
            return ExeText.noSuspect();
        }
        StringBuilder sb = new StringBuilder();
        for (String s : picked) sb.append("· ").append(s).append("\n");
        return sb.toString().trim();
    }

    private void setupUI() {
        FrameLayout rootView = findViewById(R.id.FLXServerDisplay);
        xServerView = new XServerView(this, xServer);
        final GLRenderer renderer = xServerView.getRenderer();
        renderer.setCursorVisible(false);
        renderer.setCursorColor(preferences.getInt("cursor_color", 0xffffff));
        renderer.setCursorScale(preferences.getFloat("cursor_scale", 1.0f));
        renderer.setForceWindowsFullscreen(shortcut != null && shortcut.getExtra("forceFullscreen", "0").equals("1"));

        xServer.setRenderer(renderer);
        rootView.addView(xServerView);

        globalCursorSpeed = preferences.getFloat("cursor_speed", 1.0f);
        capturePointerOnExternalMouse = preferences.getBoolean("capture_pointer_on_external_mouse", true);
        touchpadView = new TouchpadView(this, xServer, capturePointerOnExternalMouse);
        touchpadView.setSensitivity(globalCursorSpeed);
        touchpadView.setMoveCursorToTouchpoint(preferences.getBoolean("move_cursor_to_touchpoint", false));
        touchpadView.setFourFingersTapCallback(() -> {
            if (!drawerLayout.isDrawerOpen(GravityCompat.START)) drawerLayout.openDrawer(GravityCompat.START);
        });
        rootView.addView(touchpadView);

        inputControlsView = new InputControlsView(this);
        inputControlsView.setOverlayOpacity(preferences.getFloat("overlay_opacity", InputControlsView.DEFAULT_OVERLAY_OPACITY));
        inputControlsView.setTouchpadView(touchpadView);
        if (capturePointerOnExternalMouse) {
            inputControlsView.setOnCapturedPointerListener((view, event) ->
                touchpadView.isEnabled() && touchpadView.onCapturedPointer(view, event));
        }
        inputControlsView.setXServer(xServer);
        inputControlsView.setVisibility(View.GONE);
        rootView.addView(inputControlsView);
        try {
            if (getSharedPreferences("execompat_run", 0).getBoolean("run_relative_mouse", false))
                xServer.setRelativeMouseMovement(true);
        }
        catch (Throwable ignored) {}

        if (container != null && container.getHUDMode() != FrameRating.Mode.DISABLED.ordinal()) {
            frameRating = new FrameRating(this);
            frameRating.setMode(FrameRating.Mode.values()[container.getHUDMode()]);
            frameRating.setVisibility(View.GONE);
            rootView.addView(frameRating);
        }

        if (shortcut != null) {
            String controlsProfile = shortcut.getExtra("controlsProfile");
            if (!controlsProfile.isEmpty()) {
                ControlsProfile profile = inputControlsManager.getProfile(Integer.parseInt(controlsProfile));
                if (profile != null) showInputControls(profile);
            }
        }

        // 0054：旧按键层默认打开（启动成功即显示），用标准虚拟按键排版；新手势面板收起时不会遮它。
        if (inputControlsView != null) {
            final View icv = inputControlsView;
            rootView.post(() -> {
                try {
                    int w = rootView.getWidth() > 0 ? rootView.getWidth() : getResources().getDisplayMetrics().widthPixels;
                    int h = rootView.getHeight() > 0 ? rootView.getHeight() : getResources().getDisplayMetrics().heightPixels;
                    com.winlator.inputcontrols.ControlsProfile pad =
                            com.winlator.execompat.LegacyPad.ensure(this, inputControlsManager, w, h);
                    if (pad != null) {
                        icv.setVisibility(View.VISIBLE);
                        ((InputControlsView) icv).setProfile(pad);
                        com.winlator.core.ProcessHelper.noteHeader("旧按键层: 已载入 " + pad.getName()
                                + "（" + pad.getElements().size() + " 个按键）");
                    }
                    else com.winlator.core.ProcessHelper.noteHeader("旧按键层: 生成配置失败");
                }
                catch (Throwable t) {
                    com.winlator.core.ProcessHelper.noteHeader("旧按键层初始化失败：" + t);
                }
            });
        }

        // 0049：运行中浮层控制条 + 软键盘文字桥（实体键盘也能退格/删除）
        try {
            final android.widget.EditText imeBridge = com.winlator.execompat.TextInputBridge.install(this, rootView, xServer);
            final float runSens = getSharedPreferences("execompat_run", 0)
                    .getFloat("run_cursor_speed", preferences.getFloat("cursor_speed", 1.0f));
            touchpadView.setSensitivity(runSens);
            final com.winlator.execompat.RunCtrlPanel ctrlPanel = new com.winlator.execompat.RunCtrlPanel(
                    this, xServer, inputControlsView, touchpadView, inputControlsManager,
                    () -> { try { showInputControlsDialog(); } catch (Throwable ignored) {} },
                    () -> { try { com.winlator.execompat.TextInputBridge.show(this, imeBridge); } catch (Throwable ignored) {} },
                    runSens);
            rootView.addView(ctrlPanel.build(), new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        catch (Throwable t) {
            com.winlator.core.ProcessHelper.noteHeader("控制条初始化失败：" + t);
        }

        if (MainActivity.DEBUG_MODE) rootView.addView(AppUtils.createDebugMsgTextView(this));
        AppUtils.observeSoftKeyboardVisibility(drawerLayout, renderer::setScreenOffsetYRelativeToCursor);
    }

    private void showInputControlsDialog() {
        final ContentDialog dialog = new ContentDialog(this, R.layout.input_controls_dialog);
        dialog.setTitle(R.string.input_controls);
        dialog.setIcon(R.drawable.icon_input_controls);

        final Spinner sProfile = dialog.findViewById(R.id.SProfile);
        Runnable loadProfileSpinner = () -> {
            ArrayList<ControlsProfile> profiles = inputControlsManager.getProfiles(true);
            ArrayList<String> profileItems = new ArrayList<>();
            int selectedPosition = 0;
            profileItems.add("-- "+getString(R.string.disabled)+" --");
            for (int i = 0; i < profiles.size(); i++) {
                ControlsProfile profile = profiles.get(i);
                if (profile == inputControlsView.getProfile()) selectedPosition = i + 1;
                profileItems.add(profile.getName());
            }

            sProfile.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, profileItems));
            sProfile.setSelection(selectedPosition);
        };
        loadProfileSpinner.run();

        final CheckBox cbRelativeMouseMovement = dialog.findViewById(R.id.CBRelativeMouseMovement);
        cbRelativeMouseMovement.setChecked(xServer.isRelativeMouseMovement());

        final CheckBox cbShowTouchscreenControls = dialog.findViewById(R.id.CBShowTouchscreenControls);
        cbShowTouchscreenControls.setChecked(inputControlsView.isShowTouchscreenControls());

        dialog.findViewById(R.id.BTSettings).setOnClickListener((v) -> {
            int position = sProfile.getSelectedItemPosition();
            Intent intent = new Intent(this, MainActivity.class);
            intent.putExtra("edit_input_controls", true);
            intent.putExtra("selected_profile_id", position > 0 ? inputControlsManager.getProfiles().get(position - 1).id : 0);
            editInputControlsCallback = () -> {
                hideInputControls();
                inputControlsManager.loadProfiles(true);
                loadProfileSpinner.run();
            };
            startActivityForResult(intent, MainActivity.EDIT_INPUT_CONTROLS_REQUEST_CODE);
        });

        dialog.setOnConfirmCallback(() -> {
            xServer.setRelativeMouseMovement(cbRelativeMouseMovement.isChecked());
            inputControlsView.setShowTouchscreenControls(cbShowTouchscreenControls.isChecked());
            int position = sProfile.getSelectedItemPosition();
            if (position > 0) {
                showInputControls(inputControlsManager.getProfiles().get(position - 1));
            }
            else hideInputControls();
        });

        dialog.show();
    }

    private void showInputControls(ControlsProfile profile) {
        inputControlsView.setVisibility(View.VISIBLE);
        inputControlsView.requestFocus();
        inputControlsView.setProfile(profile);

        touchpadView.setSensitivity(profile.getCursorSpeed() * globalCursorSpeed);
        touchpadView.setPointerButtonRightEnabled(false);

        touchpadView.setEnabled(!profile.isDisableMouseInput());
        updateCursorVisibility();

        inputControlsView.invalidate();
    }

    private void hideInputControls() {
        inputControlsView.setShowTouchscreenControls(true);
        inputControlsView.setVisibility(View.GONE);
        inputControlsView.setProfile(null);

        touchpadView.setSensitivity(globalCursorSpeed);
        touchpadView.setPointerButtonLeftEnabled(true);
        touchpadView.setPointerButtonRightEnabled(true);

        touchpadView.setEnabled(true);
        updateCursorVisibility();

        inputControlsView.invalidate();
    }

    private void updateCursorVisibility() {
        ControlsProfile profile = inputControlsView.getProfile();
        xServerView.getRenderer().setCursorVisible(profile == null || profile.isCursorVisible());
    }

    private void extractGraphicsDriverFiles() {
        envVars.put("vblank_mode", "0");

        String cacheId = "";
        if (graphicsDriver[0].equals(GraphicsDrivers.TURNIP)) {
            cacheId += graphicsDriver[0]+"-"+graphicsDriverConfig[0].get("version", DefaultVersion.TURNIP);
        }
        else cacheId += graphicsDriver[0]+"-"+DefaultVersion.valueOf(graphicsDriver[0]);
        cacheId += "-"+graphicsDriver[1]+"-"+DefaultVersion.valueOf(graphicsDriver[1]);

        String currentGraphicsDriver = preferences.getString("current_graphics_driver", "");
        boolean changed = !cacheId.equals(currentGraphicsDriver);
        File rootDir = rootFS.getRootDir();
        File libDir = rootFS.getLibDir();

        if (changed) {
            FileUtils.delete(new File(libDir, "libvulkan_freedreno.so"));
            FileUtils.delete(new File(libDir, "libvulkan_vortek.so"));
            FileUtils.delete(new File(libDir, "libGL.so.1.7.0"));

            File vulkanICDDir = new File(rootDir, "/usr/share/vulkan/icd.d");
            FileUtils.delete(vulkanICDDir);
            vulkanICDDir.mkdirs();

            preferences.edit().putString("current_graphics_driver", cacheId).apply();
        }

        if (graphicsDriver[0].equals(GraphicsDrivers.TURNIP)) {
            TurnipConfigDialog.setEnvVars(this, graphicsDriverConfig[0], envVars);

            if (changed) {
                String version = graphicsDriverConfig[0].get("version", DefaultVersion.TURNIP);
                GeneralComponents.extractFile(GeneralComponents.Type.TURNIP, this, version, DefaultVersion.TURNIP);
            }
        }
        else if (graphicsDriver[0].equals(GraphicsDrivers.VORTEK) && (changed || MainActivity.DEBUG_MODE)) {
            TarCompressorUtils.extract(TarCompressorUtils.Type.XZ, this, "graphics_driver/vortek-" + DefaultVersion.VORTEK + ".txz", rootDir);
        }

        switch (graphicsDriver[1]) {
            case GraphicsDrivers.ZINK:
                envVars.put("GALLIUM_DRIVER", "zink");
                envVars.put("ZINK_CONTEXT_THREADED", "1");
                if (graphicsDriver[0].equals(GraphicsDrivers.VORTEK)) envVars.put("MESA_GL_VERSION_OVERRIDE", "3.3");

                if (changed) TarCompressorUtils.extract(TarCompressorUtils.Type.XZ, this, "graphics_driver/zink-"+DefaultVersion.ZINK+".txz", rootDir);
                break;
            case GraphicsDrivers.VIRGL:
                envVars.put("GALLIUM_DRIVER", "virpipe");
                envVars.put("VIRGL_NO_READBACK", "true");
                envVars.put("VIRGL_SERVER_PATH", rootDir+UnixSocketConfig.VIRGL_SERVER_PATH);
                VirGLConfigDialog.setEnvVars(graphicsDriverConfig[1], envVars);

                if (changed) TarCompressorUtils.extract(TarCompressorUtils.Type.XZ, this, "graphics_driver/virgl-"+DefaultVersion.VIRGL+".txz", rootDir);
                break;
            case GraphicsDrivers.GLADIO:
                envVars.put("GLADIO_NO_ERROR", "1");

                if (changed || MainActivity.DEBUG_MODE) TarCompressorUtils.extract(TarCompressorUtils.Type.XZ, this, "graphics_driver/gladio-"+DefaultVersion.GLADIO+".txz", rootDir);
                break;
        }
    }

    private void showTouchpadHelpDialog() {
        ContentDialog dialog = new ContentDialog(this, R.layout.touchpad_help_dialog);
        dialog.setTitle(R.string.touchpad_help);
        dialog.setIcon(R.drawable.icon_help);
        dialog.findViewById(R.id.BTCancel).setVisibility(View.GONE);
        dialog.show();
    }

    @Override
    public boolean dispatchGenericMotionEvent(MotionEvent event) {
        return !winHandler.onGenericMotionEvent(event) && !touchpadView.onExternalMouseEvent(event) && super.dispatchGenericMotionEvent(event);
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        return (!inputControlsView.onKeyEvent(event) && !winHandler.onKeyEvent(event) && xServer.keyboard.onKeyEvent(event)) ||
               (!ExternalController.isGameController(event.getDevice()) && super.dispatchKeyEvent(event));
    }

    public InputControlsView getInputControlsView() {
        return inputControlsView;
    }

    private boolean extractDXWrapperFiles() {
        String cacheId = "";
        if (dxwrapper.equals(DXWrappers.DXVK)) {
            DXVKConfigDialog.setEnvVars(this, dxwrapperConfig[0], envVars);
            cacheId += dxwrapper+"-"+dxwrapperConfig[0].get("version", DefaultVersion.DXVK(graphicsDriver[0]));
        }
        else if (dxwrapper.equals(DXWrappers.WINED3D)) {
            WineD3DConfigDialog.setEnvVars(dxwrapperConfig[0], envVars);
            cacheId += dxwrapper+"-"+dxwrapperConfig[0].get("version", DefaultVersion.WINED3D);
        }

        String ddrawWrapper = dxwrapperConfig[0].get("ddrawWrapper", DXWrappers.WINED3D);
        cacheId += "-"+DXWrappers.VKD3D+"-"+dxwrapperConfig[1].get("version", DefaultVersion.VKD3D)+"-"+ddrawWrapper;
        boolean changed = !cacheId.equals(container.getExtra("dxwrapper"));
        VKD3DConfigDialog.setEnvVars(dxwrapperConfig[1], envVars);

        if (ddrawWrapper.equals(DXWrappers.CNC_DDRAW)) envVars.put("CNC_DDRAW_CONFIG_FILE", "C:\\ProgramData\\cnc-ddraw\\ddraw.ini");

        if (!changed) return false;
        container.putExtra("dxwrapper", cacheId);

        File rootDir = rootFS.getRootDir();
        File windowsDir = new File(rootDir, RootFS.WINEPREFIX+"/drive_c/windows");

        if (dxwrapper.equals(DXWrappers.WINED3D)) {
            String version = dxwrapperConfig[0].get("version", DefaultVersion.WINED3D);
            if (version.equals(WineInfo.MAIN_WINE_VERSION)) {
                final String[] dlls = {"d3d8.dll", "d3d9.dll", "d3d10.dll", "d3d10_1.dll", "d3d10core.dll", "d3d11.dll", "d3d12.dll", "d3d12core.dll", "dxgi.dll", "ddraw.dll", "wined3d.dll"};
                restoreBuiltinDllFiles(dlls);
            }
            else GeneralComponents.extractFile(GeneralComponents.Type.WINED3D, this, version, DefaultVersion.WINED3D);
        }
        else if (dxwrapper.equals(DXWrappers.DXVK)) {
            final boolean[] hasD3D8DllFile = {false};
            final boolean[] hasD3D10DllFile = {false};

            GeneralComponents.extractFile(GeneralComponents.Type.DXVK, this, dxwrapperConfig[0].get("version"), DefaultVersion.DXVK(graphicsDriver[0]), (destination, size) -> {
                String name = destination.getName();
                if (name.equals("d3d10.dll")) {
                    hasD3D10DllFile[0] = true;
                }
                else if (name.equals("d3d8.dll")) {
                    hasD3D8DllFile[0] = true;
                }
                return destination;
            });

            if (!hasD3D8DllFile[0]) {
                TarCompressorUtils.extract(TarCompressorUtils.Type.XZ, this, "dxwrapper/d8vk-"+DefaultVersion.D8VK+".txz", windowsDir);
            }
            if (!hasD3D10DllFile[0]) restoreBuiltinDllFiles("d3d10.dll", "d3d10_1.dll");
        }

        GeneralComponents.extractFile(GeneralComponents.Type.VKD3D, this, dxwrapperConfig[1].get("version"), DefaultVersion.VKD3D);

        File containerSysWoW64Dir = new File(rootDir, RootFS.WINEPREFIX+"/drive_c/windows/syswow64");
        FileUtils.delete(new File(containerSysWoW64Dir, "ddraw_.dll"));

        switch (ddrawWrapper) {
            case DXWrappers.CNC_DDRAW:
                final String assetDir = "dxwrapper/cnc-ddraw-"+DefaultVersion.CNC_DDRAW;
                File configFile = new File(rootDir, RootFS.WINEPREFIX+"/drive_c/ProgramData/cnc-ddraw/ddraw.ini");
                if (!configFile.isFile()) FileUtils.copy(this, assetDir+"/ddraw.ini", configFile);
                File shadersDir = new File(rootDir, RootFS.WINEPREFIX+"/drive_c/ProgramData/cnc-ddraw/Shaders");
                FileUtils.delete(shadersDir);
                FileUtils.copy(this, assetDir+"/Shaders", shadersDir);
                TarCompressorUtils.extract(TarCompressorUtils.Type.XZ, this, assetDir+"/ddraw.txz", windowsDir);
                break;
            case DXWrappers.D7VK:
                restoreBuiltinDllFiles("ddraw.dll");
                (new File(containerSysWoW64Dir, "ddraw.dll")).renameTo(new File(containerSysWoW64Dir, "ddraw_.dll"));
                TarCompressorUtils.extract(TarCompressorUtils.Type.XZ, this, "dxwrapper/d7vk-"+DefaultVersion.D7VK+".txz", windowsDir);
                break;
            default:
                restoreBuiltinDllFiles("ddraw.dll");
                break;
        }
        return true;
    }

    private void extractWinComponentFiles() {
        File rootDir = rootFS.getRootDir();
        File windowsDir = new File(rootDir, RootFS.WINEPREFIX+"/drive_c/windows");
        File systemRegFile = new File(rootDir, RootFS.WINEPREFIX+"/system.reg");

        try {
            JSONObject wincomponentsJSONObject = new JSONObject(FileUtils.readString(this, "wincomponents/wincomponents.json"));
            Iterator<String[]> oldWinComponentsIter = new KeyValueSet(container.getExtra("wincomponents", Container.FALLBACK_WINCOMPONENTS)).iterator();
            ArrayList<String> builtinDlls = new ArrayList<>();

            for (String[] wincomponent : new KeyValueSet(wincomponents)) {
                if (wincomponent[1].equals(oldWinComponentsIter.next()[1])) continue;
                String identifier = wincomponent[0];
                boolean useNative = wincomponent[1].equals("1");

                if (useNative) {
                    TarCompressorUtils.extract(TarCompressorUtils.Type.XZ, this, "wincomponents/"+identifier+".txz", windowsDir);
                }
                else {
                    JSONObject wincomponentJSONObject = wincomponentsJSONObject.getJSONObject(identifier);
                    if (wincomponentJSONObject.getBoolean("restoreBuiltinDlls")) {
                        JSONArray dlnames = wincomponentJSONObject.getJSONArray("dlnames");
                        for (int i = 0; i < dlnames.length(); i++) {
                            String dlname = dlnames.getString(i);
                            builtinDlls.add(!dlname.endsWith(".exe") ? dlname+".dll" : dlname);
                        }
                    }
                    else {
                        TarCompressorUtils.extract(TarCompressorUtils.Type.XZ, this, "wincomponents/"+identifier+".txz", windowsDir, (destination, size) -> {
                            String name = destination.getName();
                            if (name.endsWith(".dll") || name.endsWith(".manifest") || name.endsWith("_deadbeef")) FileUtils.delete(destination);
                            return null;
                        });
                    }
                }

                WineUtils.setWinComponentRegistryKeys(systemRegFile, identifier, useNative);
            }

            if (!builtinDlls.isEmpty()) restoreBuiltinDllFiles(builtinDlls.toArray(new String[0]));
            WineUtils.overrideWinComponentDlls(this, container, wincomponents);
        }
        catch (JSONException e) {}
    }

    private void restoreBuiltinDllFiles(final String... dlls) {
        File rootDir = rootFS.getRootDir();
        File wineDir = new File(rootDir, rootFS.getWinePath());
        File wineSystem32Dir = new File(wineDir, "/lib/wine/x86_64-windows");
        File wineSysWoW64Dir = new File(wineDir, "/lib/wine/i386-windows");
        File containerSystem32Dir = new File(rootDir, RootFS.WINEPREFIX+"/drive_c/windows/system32");
        File containerSysWoW64Dir = new File(rootDir, RootFS.WINEPREFIX+"/drive_c/windows/syswow64");;

        for (String dll : dlls) {
            FileUtils.copy(new File(wineSysWoW64Dir, dll), new File(containerSysWoW64Dir, dll));
            FileUtils.copy(new File(wineSystem32Dir, dll), new File(containerSystem32Dir, dll));
        }
    }

    private boolean isGenerateWineprefix() {
        return getIntent().getBooleanExtra("generate_wineprefix", false);
    }


    /** 不经 winhandler.exe 的直启命令：直接把 exe 或 .bat 交给 wine。 */
    private String getDirectStartCommand() {
        Intent intent = getIntent();
        String execPath = null;
        if (shortcut != null && !shortcut.isLinkPath()) execPath = shortcut.path;
        if (execPath == null && intent.hasExtra("exec_path")) {
            execPath = WineUtils.unixToDOSPath(intent.getStringExtra("exec_path"), container);
        }
        if (execPath == null || execPath.isEmpty()) return "C:" + "\\windows\\wfm.exe";
        return "\"" + execPath.replace('/', '\\') + "\"";
    }

    private String getWineStartCommand() {
        String cmdArgs = "";
        String execPath = null;
        String execArgs = "";

        if (shortcut != null) {
            execArgs = shortcut.getExtra("execArgs");
            execArgs = !execArgs.isEmpty() ? " "+execArgs : "";

            if (shortcut.isLinkPath()) {
                cmdArgs = "\""+shortcut.path+"\""+execArgs;
            }
            else execPath = shortcut.path;
        }
        else {
            Intent intent = getIntent();
            if (intent.hasExtra("exec_path")) {
                execPath = WineUtils.unixToDOSPath(intent.getStringExtra("exec_path"), container);

                if (execPath.endsWith(".lnk")) {
                    cmdArgs = "\""+execPath+"\"";
                    execPath = null;
                }
            }
        }

        if (execPath != null) {
            String execDir = FileUtils.getDirname(execPath);
            String filename = FileUtils.getName(execPath);
            int dotIndex, spaceIndex;
            if ((dotIndex = filename.lastIndexOf(".")) != -1 && (spaceIndex = filename.indexOf(" ", dotIndex)) != -1) {
                execArgs = filename.substring(spaceIndex+1)+execArgs;
                filename = filename.substring(0, spaceIndex);
            }
            cmdArgs = "/dir "+StringUtils.escapeDOSPath(execDir)+" \""+filename+"\""+execArgs;
        }

        if (cmdArgs.isEmpty()) cmdArgs = "/dir C:\\windows \"wfm.exe\"";

        if (overrideEnvVars != null && overrideEnvVars.has("EXTRA_EXEC_ARGS")) {
            cmdArgs += " "+overrideEnvVars.get("EXTRA_EXEC_ARGS");
            overrideEnvVars.remove("EXTRA_EXEC_ARGS");
        }
        return "C:\\windows\\winhandler.exe "+cmdArgs;
    }

    public XServer getXServer() {
        return xServer;
    }

    public WinHandler getWinHandler() {
        return winHandler;
    }

    public XServerView getXServerView() {
        return xServerView;
    }

    public Container getContainer() {
        return container;
    }

    public RootFS getRootFs() {
        return rootFS;
    }

    public EnvVars getOverrideEnvVars() {
        if (overrideEnvVars == null) overrideEnvVars = new EnvVars();
        return overrideEnvVars;
    }

    public String getDXWrapper() {
        return dxwrapper;
    }

    public void setDXWrapper(String dxwrapper) {
        this.dxwrapper = dxwrapper;
    }

    public ScreenInfo getScreenInfo() {
        return screenInfo;
    }

    public void setScreenInfo(ScreenInfo screenInfo) {
        this.screenInfo = screenInfo;
    }

    private ScreenInfo resolveScreenInfo(String value) {
        if (!value.equals("native")) return new ScreenInfo(value);

        int width = AppUtils.getScreenWidth();
        int height = AppUtils.getScreenHeight();
        return new ScreenInfo(width - (width % 2), height - (height % 2));
    }

    public String getWinComponents() {
        return wincomponents;
    }

    public void setWinComponents(String wincomponents) {
        this.wincomponents = wincomponents;
    }

    public DebugDialog getDebugDialog() {
        return debugDialog;
    }

    public String getScreenEffectProfile() {
        return screenEffectProfile;
    }

    public void setScreenEffectProfile(String screenEffectProfile) {
        this.screenEffectProfile = screenEffectProfile;
    }

    private void changeWineAudioDriver() {
        if (!audioDriver.equals(container.getExtra("audioDriver"))) {
            File rootDir = rootFS.getRootDir();
            File userRegFile = new File(rootDir, RootFS.WINEPREFIX+"/user.reg");
            try (WineRegistryEditor registryEditor = new WineRegistryEditor(userRegFile)) {
                if (audioDriver.equals(AudioDrivers.ALSA)) {
                    registryEditor.setStringValue("Software\\Wine\\Drivers", "Audio", "alsa");
                }
                else if (audioDriver.equals(AudioDrivers.PULSEAUDIO)) {
                    registryEditor.setStringValue("Software\\Wine\\Drivers", "Audio", "pulse");
                }
            }
            container.putExtra("audioDriver", audioDriver);
            container.saveData();
        }
    }

    private void applyGeneralPatches(Container container) {
        File rootDir = rootFS.getRootDir();
        FileUtils.delete(new File(rootDir, "/opt/apps"));
        TarCompressorUtils.extract(TarCompressorUtils.Type.XZ, this, "rootfs_patches.txz", rootDir);
        if (!RootFSInstaller.isX86_64()) {
            // 0028 的路径替换曾直接改长字符串，导致 ntdll.so / wineserver / nsiproxy.so
            // 的 ELF 动态段偏移错位，box64 加载时直接 SIGSEGV(139)。
            // 用原始 Wine 10.10 二进制覆盖修复，不再改写 ELF 内路径。
            String marker = "x86libs/" + com.winlator.core.AppUtils.getVersionCode(this);
            if (!marker.equals(preferences.getString("x86_runtime_libs_marker", ""))) {
                boolean ok = TarCompressorUtils.extract(TarCompressorUtils.Type.XZ, this, "x86_runtime_libs.txz", rootDir);
                File libc = new File(rootDir, "usr/lib/x86_64-linux-gnu/libc.so.6");
                if (!ok || !libc.isFile() || libc.length() < 1000000) {
                    throw new IllegalStateException("x86_64 运行库释放失败，Wine 无法启动");
                }
                preferences.edit().putString("x86_runtime_libs_marker", marker).apply();
            }
        }
        String integrityMarker = "integrity/" + com.winlator.core.AppUtils.getVersionCode(this);
        if (!integrityMarker.equals(preferences.getString("integrity_marker", ""))) {
            String problem = com.winlator.xenvironment.IntegrityVerifier.verify(this, rootDir);
            if (problem != null) throw new IllegalStateException(problem + "。请在插件首页重新初始化引擎。");
            preferences.edit().putString("integrity_marker", integrityMarker).apply();
        }
        TarCompressorUtils.extract(TarCompressorUtils.Type.XZ, this, "pulseaudio.txz", new File(getFilesDir(), "pulseaudio"));
        WineUtils.applySystemTweaks(this, wineInfo);
        container.putExtra("dxwrapper", null);
        container.putExtra("desktopTheme", null);
        SettingsFragment.resetPreferenceVersions(this);
    }

    public void changeFrameRatingVisibility(Window window, boolean visible) {
        if (frameRating == null) return;
        if (visible) {
            if (window.id == frameRatingWindowId) return;
            Window child = window.getChildAt(0);
            boolean viewable = window.attributes.isMapped() && window.getWidth() >= ScreenInfo.MIN_WIDTH && window.getHeight() >= ScreenInfo.MIN_HEIGHT;
            Window frameRatingWindow = null;
            if (viewable && (window.isSurface() || (child != null && child.isSurface()))) {
                frameRatingWindow = window.isSurface() ? window : child;
            }
            else if (window.isSurface() && !window.isApplicationWindow()) {
                Window parent = window.getParent();
                if (parent != null && parent.isApplicationWindow() && !parent.isSurface()) frameRatingWindow = window;
            }

            if (frameRatingWindow != null) {
                if (frameRating.getMode() == FrameRating.Mode.FULL) {
                    Property gpuInfo = frameRatingWindow.getProperty(Atom._NET_WM_GPU_INFO);
                    frameRating.setGPUInfo(gpuInfo != null ? new String(gpuInfo.data.array()) : "N/A");
                }
                frameRatingWindowId = frameRatingWindow.id;
                frameRating.reset();
            }
        }
        else if (window.id == frameRatingWindowId) {
            frameRatingWindowId = -1;
            runOnUiThread(() -> frameRating.setVisibility(View.GONE));
        }
    }

    public boolean verifyUserRegistry() {
        File userRegFile = new File(rootFS.getRootDir(), RootFS.WINEPREFIX+"/user.reg");
        String lastModified = String.valueOf(userRegFile.lastModified());

        if (!lastModified.equals(container.getExtra("userRegLastModified"))) {
            try (WineRegistryEditor registryEditor = new WineRegistryEditor(userRegFile)) {
                registryEditor.removeKey("Software\\Wow6432Node\\Wine", true);
            }

            container.putExtra("userRegLastModified", lastModified);
            return true;
        }
        else return false;
    }
}
