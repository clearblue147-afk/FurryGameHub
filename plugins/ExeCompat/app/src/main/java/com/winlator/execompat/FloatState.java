package com.winlator.execompat;

import java.lang.ref.WeakReference;

/** 悬浮球与前台导入/游戏之间的轻量状态；不持有 Activity。 */
public final class FloatState {
    public static volatile boolean importing;
    public static volatile boolean game;
    public static volatile String status = "";
    public static volatile int progress = -1;
    public static volatile String gameName = "";
    public static volatile long gameContainer = -1;
    public static volatile String gameExec = "";
    public static volatile boolean importCancel;
    /** 服务被系统重启后，从持久化状态恢复的“上次导入中断”提示。 */
    public static volatile boolean interrupted;

    private static WeakReference<FloatingService> service = new WeakReference<>(null);

    private FloatState() {}

    public static synchronized void bind(FloatingService s) {
        service = new WeakReference<>(s);
    }

    public static void refresh() {
        FloatingService s = service.get();
        if (s != null) {
            s.persistState();
            s.refresh();
        }
    }

    public static void beginImport(String name) {
        importing = true;
        importCancel = false;
        interrupted = false;
        progress = -1;
        status = name == null ? "" : name;
        refresh();
    }

    public static void setProgress(int p, String msg) {
        if (!importing) return;
        progress = p;
        if (msg != null && !msg.isEmpty()) status = msg;
        refresh();
    }

    public static void finishImport() {
        importing = false;
        importCancel = false;
        interrupted = false;
        progress = -1;
        status = "";
        refresh();
    }

    public static void beginGame(String name, long containerId, String exec) {
        game = true;
        gameName = name == null ? "" : name;
        gameContainer = containerId;
        gameExec = exec == null ? "" : exec;
        refresh();
    }

    public static void endGame() {
        game = false;
        gameName = "";
        gameContainer = -1;
        gameExec = "";
        refresh();
    }

    public static boolean hasWork() {
        return importing || game;
    }
}
