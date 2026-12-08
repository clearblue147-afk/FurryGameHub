package com.clearblue.videoaudioextractor;

import android.content.Context;

import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 日常操作日志：
 * 每个「冷启动」一个文件（大退清后台后再次打开会新建一个），文件落在
 * &lt;存储根&gt;/FurryGameHub/&lt;软件名&gt;/日志/日常日志/ 下；用户的每次点击追加一行。
 *
 * 写文件放在后台单线程里排队：点击不再让主线程做磁盘 I/O，界面不会被日志拖卡。
 */
public final class OperationLog {

    /** 后台写线程：单线程保证落盘顺序与点击顺序一致。 */
    private static final ExecutorService WRITER = Executors.newSingleThreadExecutor();

    private static final AtomicReference<File> SESSION = new AtomicReference<File>();
    private static boolean started;
    private static int sessionSeq;

    private OperationLog() {
    }

    /** 开始本次会话：每个进程只建一次文件，重复调用不会换文件。 */
    public static synchronized void beginSession(Context c) {
        if (started && SESSION.get() != null) return;
        started = true;

        final File dir = Storage.dailyDir(c);
        if (!Storage.ensure(dir)) return;

        String suffix = sessionSeq == 0 ? "" : "_" + sessionSeq;
        sessionSeq++;
        final File file = new File(dir, "operate_" + Storage.stamp() + suffix + ".log");
        SESSION.set(file);

        submit(file, "# 本次使用开始 " + Storage.readableTime()
                + " · 软件: " + Storage.appName(c));
    }

    /** 当前会话的日志文件（尚未开始会话时为 null）。 */
    public static File sessionFile() {
        return SESSION.get();
    }

    /** 记录一次点击操作（后台落盘，不让主线程等磁盘）。 */
    public static boolean record(Context c, String page, String action, String view) {
        beginSession(c);
        File file = SESSION.get();
        if (file == null) return false;

        StringBuilder sb = new StringBuilder();
        sb.append(Storage.readableTime());
        sb.append(" | 页面: ").append(page == null || page.length() == 0 ? "-" : page);
        sb.append(" | 操作: ").append(action == null || action.length() == 0 ? "点击" : action);
        if (view != null && view.length() > 0) sb.append(" | 控件: ").append(view);
        submit(file, sb.toString());
        return true;
    }

    /** 把排队的日志写完（退出前，或自检里需要马上读文件时调用）。 */
    public static void flush() {
        try {
            WRITER.submit(new Runnable() {
                @Override
                public void run() {
                }
            }).get(3, TimeUnit.SECONDS);
        } catch (Throwable ignored) {
            /* 超时或线程被中断都不影响已经写下的内容 */
        }
    }

    private static void submit(final File file, final String line) {
        try {
            WRITER.execute(new Runnable() {
                @Override
                public void run() {
                    Storage.appendLine(file, line);
                }
            });
        } catch (Throwable ignored) {
            /* 线程池被关闭等极端情况下丢弃这一行，不影响界面 */
        }
    }

    /** 仅供自检：模拟用户清后台后重新打开软件。 */
    static synchronized void resetSessionForTest() {
        flush();
        SESSION.set(null);
        started = false;
    }
}