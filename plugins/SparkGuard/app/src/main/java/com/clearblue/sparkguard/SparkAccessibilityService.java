package com.clearblue.sparkguard;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.ActivityManager;
import android.graphics.Bitmap;
import android.graphics.ColorSpace;
import android.graphics.Path;
import android.graphics.Rect;
import android.hardware.HardwareBuffer;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Display;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 按联系人名字在消息列表里找，必要时上滑翻页；点进聊天→输入→发送。
 * 所有点击都有 5 秒级重试；系统桌面弹出时只等待并重新拉起目标 App。
 */
public class SparkAccessibilityService extends AccessibilityService {
    public static SparkAccessibilityService instance;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler h = new Handler(Looper.getMainLooper());

    private static final int STEP_OPEN_MSG = 0;
    private static final int STEP_WAIT_LIST = 1;
    private static final int STEP_FIND = 2;
    private static final int STEP_OPEN_CHAT = 3;
    private static final int STEP_CHAT = 4;
    private static final int STEP_SEARCH = 5;

    private TaskItem active;
    private int remaining = 1;
    private int step;
    private int retry;
    private long lastActionAt;
    private long stepStartedAt;
    private int lastStep = -1;
    private int lastNodeCount;
    private int stableTicks;
    private int stuckRetries;
    private int navBacks;
    private long lastHomeAt;

    private static final class Scan {
        AccessibilityNodeInfo input;
        AccessibilityNodeInfo send;
        AccessibilityNodeInfo match;
        AccessibilityNodeInfo scroll;
        String matchText;
        String spark;
        String sparkDetail;
        String state;
        boolean chat;
        boolean searchPage;
        boolean profilePage;
        boolean homePage;
        boolean back;
        boolean nearSpark;
        boolean hasSpark;
        boolean group;
        boolean emoji;
        int sparkHits;
        int nodes;
        int matchScore;
        final java.util.List<String> markers = new java.util.ArrayList<String>();
    }

    @Override public void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
        Prefs.setStatus(this, "无障碍服务已连接。正在监听任何页面的切换。");
        h.postDelayed(heartbeat, 900);
        AccessibilityServiceInfo info = getServiceInfo();
        if (info != null) {
            info.flags |= AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS
                    | AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS;
            setServiceInfo(info);
        }
    }

    @Override public void onDestroy() {
        instance = null;
        h.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    /**
     * 事件不一定每次都会送到（切后台、锁屏回来、页面被 WebView 接管时尤其明显）。
     * 这里用轻量心跳补上：只要目标 App 回到前台，不管在哪个页面都重新扫一次。
     */
    private final Runnable heartbeat = new Runnable() {
        @Override public void run() {
            if (!Prefs.enabled(SparkAccessibilityService.this)) {
                h.postDelayed(this, 2000);
                return;
            }
            try {
                AccessibilityNodeInfo r = getRootInActiveWindow();
                if (r != null) {
                    CharSequence pkg = r.getPackageName();
                    if (active != null && pkg != null
                            && active.profile().pkg.equals(pkg.toString())) {
                        tick(r);
                    } else if (active != null && pkg != null && isLauncher(pkg.toString())) {
                        Prefs.setStatus(SparkAccessibilityService.this,
                                "已回到桌面：暂停操作，等待重新进入 " + active.profile().name);
                        if (System.currentTimeMillis() - lastHomeAt > 5000) {
                            lastHomeAt = System.currentTimeMillis();
                            h.postDelayed(() -> SparkRunnerService.relaunch(), 5000);
                        }
                    } else if (active == null && pkg != null) {
                        AppProfile p = AppProfile.byPkg(pkg.toString());
                        if (p != null && p.id.equals(Prefs.target(SparkAccessibilityService.this))) {
                            inspect(r, p);
                        }
                    }
                }
            } catch (Throwable ignored) {}
            h.postDelayed(this, 1500);
        }
    };

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null) return;
        if (!Prefs.enabled(this)) return;
        CharSequence pkg = event.getPackageName();
        if (pkg == null) return;
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return;
        try {
            if (isLauncher(pkg.toString())) {
                if (active != null && System.currentTimeMillis() - lastHomeAt > 5000) {
                    lastHomeAt = System.currentTimeMillis();
                    Prefs.setStatus(this, "检测到系统桌面，等待 5 秒后重新拉起 "
                            + active.profile().name + "。");
                    h.postDelayed(() -> SparkRunnerService.relaunch(), 5000);
                }
                return;
            }
            if (active != null && active.profile().pkg.equals(pkg.toString())) {
                tick(root);
                return;
            }
            AppProfile p = AppProfile.byPkg(pkg.toString());
            if (p != null && p.id.equals(Prefs.target(this))) inspect(root, p);
        } catch (Throwable ignored) {}
    }

    public static boolean hasActive() {
        SparkAccessibilityService s = instance;
        return s != null && s.active != null;
    }

    public static void cancelActive(String reason) {
        SparkAccessibilityService s = instance;
        if (s == null) return;
        boolean had = s.active != null;
        s.active = null;
        s.retry = 0;
        s.stepStartedAt = 0;
        if (had && reason != null && reason.length() > 0) Prefs.setStatus(s, reason);
    }

    public static void begin(TaskItem t) {
        begin(t, t == null ? 1 : Math.max(1, t.runTimes));
    }

    public static void begin(TaskItem t, int times) {
        SparkAccessibilityService s = instance;
        if (s == null || t == null) return;
        if (!Prefs.enabled(s)) {
            Prefs.setStatus(s, "总开关已关闭，任务未启动");
            return;
        }
        s.active = t;
        s.remaining = Math.max(1, times);
        s.step = STEP_OPEN_MSG;
        s.retry = 0;
        s.lastActionAt = 0;
        s.stepStartedAt = System.currentTimeMillis();
        s.lastStep = -1;
        s.lastNodeCount = 0;
        s.stableTicks = 0;
        s.stuckRetries = 0;
        s.navBacks = 0;
        Prefs.setStatus(s, "开始任务：" + t.profile().name + " · " + t.contact
                + "（剩余 " + s.remaining + " 次）");
        s.h.postDelayed(() -> {
            AccessibilityNodeInfo r = s.getRootInActiveWindow();
            if (r != null) s.tick(r);
        }, s.delay());
    }

    private long delay() {
        long base;
        int custom = Prefs.interval(this);
        if (custom >= 100 && custom <= 15000) {
            base = custom;
        } else {
            int speed = Prefs.speed(this);
            base = speed == 0 ? 1400 : speed == 2 ? 450 : 850;
        }
        try {
            ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
            if (am != null && am.isLowRamDevice()) base += 450;
        } catch (Throwable ignored) {}
        return base;
    }

    private void tick(AccessibilityNodeInfo root) {
        if (!Prefs.enabled(this)) { cancelActive("总开关已关闭，已停止识别"); return; }
        if (active == null) return;
        if (dismissPopup(root)) {
            lastActionAt = System.currentTimeMillis();
            retryLater();
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastActionAt < delay()) { retryLater(); return; }

        int[] count = new int[]{0};
        Scan s = new Scan();
        walk(root, s, 0, count);
        s.nodes = count[0];
        classify(s);
        // 列表/搜索页可以全屏找名字；已经在聊天页时只认标题栏，防止把消息正文里的名字当成聊天对象。
        s.match = s.chat ? findHeaderMatch(root, active.contact)
                : findMatch(root, active.contact);
        s.matchScore = scoreOf(active.contact, s.match);
        if (step != lastStep) {
            lastStep = step;
            stepStartedAt = now;
            stableTicks = 0;
        }
        if (count[0] == lastNodeCount) stableTicks++; else stableTicks = 0;
        lastNodeCount = count[0];
        if (now - stepStartedAt > 30000 && stableTicks >= 3) {
            if (stuckRetries < 1) {
                stuckRetries++;
                Prefs.setStatus(this, "页面 30 秒没有变化，可能卡住/没显示按钮；重新拉起 "
                        + active.profile().name);
                SparkRunnerService.relaunch();
                step = STEP_OPEN_MSG;
                retry = 0;
                stepStartedAt = now;
                stableTicks = 0;
                retryLater(5000);
                return;
            } else {
                fail("页面长时间卡住，重启后仍未恢复");
                return;
            }
        }

        switch (step) {
            case STEP_OPEN_MSG:
                if (s.chat) {
                    if (nameOk(s)) { step = STEP_CHAT; navBacks = 0; tick(root); }
                    else {
                        // 已经打开了别人的聊天页：先退回到消息列表/主页，再重新搜索目标，不能直接失败。
                        if (navBacks < 2) {
                            navBacks++;
                            goBack(root);
                            retry = 0;
                            lastActionAt = now;
                            Prefs.setStatus(this, "当前在别人的聊天页，已返回上一级（" + navBacks + "/2），准备重新找“" + active.contact + "”。");
                            retryLater(1400);
                        } else {
                            Prefs.setStatus(this, "连续返回后仍停在别人的聊天页，暂不发送。");
                            if (++retry <= 4) { lastActionAt = now; retryLater(3000); }
                            else fail("无法从别人的聊天页返回到消息列表");
                        }
                    }
                    break;
                }
                if (s.profilePage && navBacks < 2) {
                    navBacks++;
                    goBack(root);
                    retry = 0;
                    lastActionAt = now;
                    Prefs.setStatus(this, "当前在资料/个人页，已返回上一级，继续找消息入口。");
                    retryLater(1300);
                    break;
                }
                if (s.searchPage) {
                    // 已经停在搜索页：不要再去点消息入口，直接接管输入框。
                    step = STEP_SEARCH;
                    retry = 0;
                    tick(root);
                    break;
                }
                if (s.nodes < 8) {
                    // 启动动画/白屏/骨架屏，等它画完再点。
                    if (++retry <= 6) {
                        Prefs.setStatus(this, "页面还在加载（" + s.nodes + " 个控件），等待…");
                        lastActionAt = now;
                        retryLater(2500);
                    } else fail("应用打开后一直白屏/控件不足");
                    break;
                }
                AppProfile p = active.profile();
                // 当前在搜索页/资料页/会话列表时，直接命中名字，不再强行跳消息页。
                if (nameOk(s)) {
                    click(s.match);
                    step = STEP_OPEN_CHAT;
                    retry = 0;
                    lastActionAt = now;
                    Prefs.setStatus(this, "在「" + s.state + "」识别到“" + active.contact + "”，已点击。");
                    retryLater(5000);
                    break;
                }
                if (!p.messageFirst && (s.match != null || s.scroll != null)) {
                    step = STEP_FIND; tick(root); break;
                }
                AccessibilityNodeInfo tab = findLabel(root, p.messageLabels);
                if (tab != null) {
                    click(tab);
                    step = STEP_WAIT_LIST;
                    retry = 0;
                    lastActionAt = now;
                    Prefs.setStatus(this, "已点消息入口（" + p.name + "），等待加载列表。");
                    retryLater(4000);
                } else {
                    AccessibilityNodeInfo search = findLabel(root, p.searchLabels);
                    if (search != null) {
                        click(search);
                        step = STEP_SEARCH;
                        retry = 0;
                        lastActionAt = now;
                        Prefs.setStatus(this, "当前不是消息页，已打开搜索，准备搜索“" + active.contact + "”。");
                        retryLater(2500);
                    } else if (++retry <= 6) {
                        Prefs.setStatus(this, "当前页面找不到消息/搜索入口，第 " + retry + " 次重试。");
                        lastActionAt = now;
                        retryLater();
                    } else fail("当前页面找不到消息/搜索入口，请手动打开 " + p.name + " 后再执行");
                }
                break;
            case STEP_SEARCH:
                if (s.chat) { step = STEP_CHAT; tick(root); break; }
                boolean queryOk = searchQueryOk(s, active.contact);
                if (nameOk(s) && queryOk) {
                    click(s.match);
                    step = STEP_OPEN_CHAT;
                    retry = 0;
                    lastActionAt = now;
                    Prefs.setStatus(this, "搜索结果里识别到“" + active.contact + "”，已点击。");
                    retryLater(5000);
                } else if (s.input != null && (retry < 4 || !queryOk)) {
                    setText(s.input, active.contact);
                    AccessibilityNodeInfo go = findLabel(root, "搜索", "搜索用户", "搜索联系人");
                    if (go != null && go != s.input) click(go);
                    ++retry;
                    lastActionAt = now;
                    Prefs.setStatus(this, "已在搜索框输入“" + active.contact + "”，等待结果。");
                    retryLater(3500);
                } else if (++retry <= 8) {
                    lastActionAt = now;
                    retryLater(3000);
                } else fail("搜索页里仍没识别到用户名“" + active.contact + "”");
                break;
            case STEP_WAIT_LIST:
                if (s.nodes < 10) { retryLater(2500); break; }
                if (nameOk(s)) {
                    click(s.match);
                    step = STEP_OPEN_CHAT;
                    retry = 0;
                    lastActionAt = now;
                    Prefs.setStatus(this, "列表里识别到“" + active.contact + "”，已点击，等待 5 秒。");
                    retryLater(5000);
                } else if (s.scroll != null || s.chat) {
                    step = STEP_FIND; tick(root);
                } else if (++retry <= 3) {
                    AccessibilityNodeInfo again = findLabel(root, active.profile().messageLabels);
                    if (again != null) click(again);
                    Prefs.setStatus(this, "聊天列表没出来，第 " + retry + " 次再点消息入口。");
                    lastActionAt = now;
                    retryLater(5000);
                } else {
                    step = STEP_FIND; tick(root);
                }
                break;
            case STEP_FIND:
                if (s.nodes < 10) { retryLater(2500); break; }
                if (nameOk(s)) {
                    click(s.match);
                    step = STEP_OPEN_CHAT;
                    retry = 0;
                    lastActionAt = now;
                    Prefs.setStatus(this, "找到“" + active.contact + "”，已点击，等待 5 秒进入聊天。");
                    retryLater(5000);
                } else if (scrollList(root)) {
                    ++retry;
                    lastActionAt = now;
                    Prefs.setStatus(this, "列表没看到“" + active.contact + "”，已上滑第 " + retry + " 次。");
                    if (retry > 15) fail("翻完消息列表仍没找到“" + active.contact + "”");
                    else retryLater();
                } else if (++retry > 15) {
                    fail("消息列表滑不动，也没找到“" + active.contact + "”");
                } else {
                    lastActionAt = now;
                    retryLater();
                }
                break;
            case STEP_OPEN_CHAT:
                if (s.chat) {
                    if (nameOk(s)) { step = STEP_CHAT; tick(root); }
                    else if (++retry <= 4) {
                        Prefs.setStatus(this, "已进入聊天，但还没识别到“" + active.contact + "”，等待标题加载。");
                        lastActionAt = now;
                        retryLater(3000);
                    } else fail("进入聊天后仍识别不到用户名“" + active.contact + "”");
                } else if (nameOk(s) && retry < 3) {
                    click(s.match);
                    retry++;
                    lastActionAt = now;
                    Prefs.setStatus(this, "还没进入聊天，第 " + retry + " 次再点联系人。");
                    retryLater(5000);
                } else if (retry < 3) {
                    retry++;
                    lastActionAt = now;
                    Prefs.setStatus(this, "等待聊天页，5 秒后重试（" + retry + "/3）。");
                    retryLater(5000);
                } else {
                    fail("点了联系人但没进入聊天，可能被弹窗/广告挡住");
                }
                break;
            case STEP_CHAT:
                if (s.chat && nameOk(s)) {
                    send(s);
                } else if (s.chat) {
                    if (++retry <= 4) {
                        Prefs.setStatus(this, "聊天页已就绪，但用户名校验未通过，暂不发送。");
                        lastActionAt = now;
                        retryLater(2500);
                    } else fail("无法确认当前聊天就是“" + active.contact + "”，已停止发送");
                } else if (retry < 3) {
                    retry++;
                    lastActionAt = now;
                    Prefs.setStatus(this, "聊天页还没稳定，等待输入框（" + retry + "/3）。");
                    retryLater(2000);
                } else {
                    fail("进入会话后没找到输入框/发送键");
                }
                break;
        }
    }

    private void retryLater() { retryLater(delay()); }

    private void retryLater(long ms) {
        h.postDelayed(() -> {
            if (active != null) {
                AccessibilityNodeInfo r = getRootInActiveWindow();
                if (r != null) tick(r);
            }
        }, ms);
    }

    private void send(Scan s) {
        if (!nameOk(s)) { fail("发送前用户名校验失败，已阻止误发"); return; }
        String text = Prefs.text(this);
        if (text == null || text.trim().length() == 0) text = "续火花";
        setText(s.input, text);
        boolean clicked = click(s.send);
        if (!clicked) { fail("找到发送键但点击失败，请手动发送"); return; }
        TaskStore.setResult(this, active.id, "成功");
        Prefs.setStatus(this, "已给“" + active.contact + "”发送“" + text + "”"
                + (remaining > 1 ? "，还剩 " + (remaining - 1) + " 次" : ""));
        if (remaining > 1) {
            int next = remaining - 1;
            TaskItem t = active;
            active = null;
            SparkRunnerService.finish();
            h.postDelayed(() -> {
                if (instance != null) SparkRunnerService.start(instance, t, next);
            }, 12000);
        } else {
            active = null;
            SparkRunnerService.finish();
        }
    }

    private void fail(String msg) {
        Prefs.setStatus(this, msg);
        if (active != null) TaskStore.setResult(this, active.id, msg);
        active = null;
        SparkRunnerService.finish();
    }

    private boolean dismissPopup(AccessibilityNodeInfo root) {
        AccessibilityNodeInfo close = findLabel(root, "关闭", "关闭广告", "我知道了", "跳过",
                "以后再说", "暂不", "稍后再说");
        if (close == null) return false;
        click(close);
        Prefs.setStatus(this, "弹窗/遮罩出现，已点关闭。");
        return true;
    }

    private boolean scrollList(AccessibilityNodeInfo root) {
        AccessibilityNodeInfo scroll = findScrollable(root);
        if (scroll != null) {
            if (scroll.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)) return true;
        }
        try {
            int w = getResources().getDisplayMetrics().widthPixels;
            int h = getResources().getDisplayMetrics().heightPixels;
            Path path = new Path();
            path.moveTo(w * 0.5f, h * 0.78f);
            path.lineTo(w * 0.5f, h * 0.18f);
            GestureDescription.Builder b = new GestureDescription.Builder();
            b.addStroke(new GestureDescription.StrokeDescription(path, 0, 650));
            return dispatchGesture(b.build(), null, null);
        } catch (Throwable t) { return false; }
    }

    private AccessibilityNodeInfo findScrollable(AccessibilityNodeInfo n) {
        if (n == null) return null;
        if (n.isScrollable()) return n;
        for (int i = 0; i < n.getChildCount(); i++) {
            AccessibilityNodeInfo c = n.getChild(i);
            AccessibilityNodeInfo f = c == null ? null : findScrollable(c);
            if (f != null) return f;
        }
        return null;
    }

    private void inspect(AccessibilityNodeInfo root, AppProfile p) {
        if (!Prefs.enabled(this)) return;
        Scan s = new Scan();
        walk(root, s, 0, new int[]{0});
        classify(s);
        String who = Prefs.contact(this);
        s.match = who.trim().length() == 0 ? null
                : (s.chat ? findHeaderMatch(root, who) : findMatch(root, who));
        s.matchScore = who.trim().length() == 0 ? 0 : scoreOf(who, s.match);
        String sparkText = s.sparkDetail == null || s.sparkDetail.length() == 0
                ? "未命中火花/状态标记"
                : "命中 " + s.sparkHits + " 个信号（" + s.sparkDetail + "）";
        String nameText = who.trim().length() == 0
                ? "未设置目标用户名"
                : nameOk(s) ? "已识别到用户名“" + who + "”" : "未识别到用户名“" + who + "”";
        Prefs.setStatus(this, p.name + "：页面「" + s.state + "」，" + sparkText
                + "；" + nameText + (Prefs.auto(this) ? "；自动续火花已开" : "；自动续火花未开"));
        if (!s.chat || !Prefs.auto(this)) return;
        if (who.trim().length() == 0) return;
        if (!nameOk(s)) return;
        String day = new SimpleDateFormat("yyyyMMdd", Locale.CHINA).format(new Date());
        if (day.equals(Prefs.lastDay(this, p.id))) return;
        if (Prefs.onlySpark(this) && s.spark == null) return;
        String text = Prefs.text(this);
        if (text == null || text.trim().length() == 0) text = "续火花";
        setText(s.input, text);
        if (click(s.send)) {
            Prefs.setLastDay(this, p.id, day);
            Prefs.setStatus(this, p.name + "：已发送「" + text + "」（今天只自动发一次）");
        } else {
            Prefs.setStatus(this, p.name + "：找到发送键但点击失败，请手动发送。");
        }
    }

    private void walk(AccessibilityNodeInfo n, Scan s, int depth, int[] count) {
        if (n == null || depth > 30 || count[0] > 3000) return;
        count[0]++;
        CharSequence text = n.getText();
        CharSequence desc = n.getContentDescription();
        String cls = n.getClassName() == null ? "" : n.getClassName().toString();
        String all = (text == null ? "" : text.toString()) + " " + (desc == null ? "" : desc.toString());
        if (s.input == null && cls.contains("EditText")) s.input = n;
        if (cls.contains("EditText")) {
            String hint = "";
            try { hint = n.getHintText() == null ? "" : n.getHintText().toString(); } catch (Throwable ignored) {}
            String val = text == null ? "" : text.toString();
            String d = desc == null ? "" : desc.toString();
            String low = (hint + " " + d + " " + val).toLowerCase(Locale.ROOT);
            if (low.contains("搜索") || low.contains("search")) s.searchPage = true;
        }
        if (s.back == false && (all.contains("返回") || all.equalsIgnoreCase("Back")
                || all.contains("Navigate up") || all.contains("转到上一级"))) s.back = true;
        if (!s.profilePage && (all.contains("编辑资料") || all.contains("个人主页")
                || all.contains("举报") && all.contains("拉黑")
                || all.contains("关注") && all.contains("粉丝"))) {
            s.profilePage = true;
        }
        if (!s.homePage && (all.equals("首页") || all.equals("消息") || all.equals("通讯录")
                || all.equals("联系人") || all.equals("发现") || all.equals("我"))) {
            s.homePage = true;
        }
        if (s.send == null && (text != null && text.toString().trim().equals("发送")
                || desc != null && desc.toString().trim().equals("发送"))) s.send = n;
        if (s.scroll == null && n.isScrollable()) s.scroll = n;
        if (s.chat == false && s.input != null && s.send != null) s.chat = true;
        if (!cls.contains("EditText")) detectMarkers(s, all, n.getViewIdResourceName(), n);
        if (active != null && desc != null && !cls.contains("EditText")) {
            String d = desc.toString().trim();
            int ds = NameMatcher.score(active.contact, d);
            if (ds > s.matchScore) {
                s.match = n; s.matchText = d; s.matchScore = ds;
            }
        }
        for (int i = 0; i < n.getChildCount(); i++) {
            AccessibilityNodeInfo child = n.getChild(i);
            if (child != null) { walk(child, s, depth + 1, count); child.recycle(); }
        }
    }

    /** 多信号识别：文字、contentDescription、viewId 一起看，不再只认一个“火花”。 */
    private void detectMarkers(Scan s, String all, String viewId, AccessibilityNodeInfo node) {
        if (all == null) all = "";
        String trimmed = all.trim();
        if (trimmed.length() == 0 || trimmed.length() > 32) return;
        // 只认聊天标题栏/顶部状态条附近的小徽标，避免把聊天正文里的“火花”两个字当成状态。
        boolean idHint = false;
        String vid = viewId == null ? "" : viewId.toLowerCase(Locale.ROOT);
        String[] idKeys = {"spark", "fire", "flame", "streak", "continuous", "hot_chat", "chat_hot"};
        for (String h : idKeys) if (vid.contains(h)) { idHint = true; break; }
        if (!idHint) {
            Rect r = new Rect();
            node.getBoundsInScreen(r);
            int screenH = getResources().getDisplayMetrics().heightPixels;
            if (r.top < 0 || r.top > screenH * 0.32f || r.height() > dp(110)) return;
        }
        String sent = Prefs.text(this);
        if (sent != null && trimmed.equals(sent.trim())) return;
        String id = viewId == null ? "" : viewId.toLowerCase(Locale.ROOT);
        String low = all.toLowerCase(Locale.ROOT);
        String[] near = {"即将熄灭", "即将断", "快要断", "将断", "还差", "断签", "只剩",
                "倒计时", "要断", "掉火花", "快断", "明天断", "连续聊天中断"};
        String[] has = {"火花", "聊得火热", "连续聊天", "友谊的火花", "聊天火花", "火苗",
                "连续聊天天数", "聊天天数", "互动火花", "续火花", "friendship spark"};
        String[] group = {"群聊", "群成员", "群公告", "多人聊天"};
        String[] emoji = {"表情", "收藏", "贴纸", "gif", "搜索表情", "表情面板"};
        if (!s.nearSpark) {
            for (String m : near) if (all.contains(m) || low.contains(m)) {
                s.nearSpark = true; s.markers.add("将断:" + m); break;
            }
        }
        if (!s.hasSpark) {
            for (String m : has) if (all.contains(m) || low.contains(m)) {
                s.hasSpark = true; s.markers.add("火花:" + m); break;
            }
        }
        if (!s.group) {
            for (String m : group) if (all.contains(m) || low.contains(m)) {
                s.group = true; s.markers.add("群聊:" + m); break;
            }
        }
        if (!s.emoji) {
            for (String m : emoji) if (all.contains(m) || low.contains(m)) {
                s.emoji = true; s.markers.add("表情:" + m); break;
            }
        }
        String[] idHints = {"spark", "fire", "flame", "streak", "continuous", "hot_chat", "chat_hot"};
        for (String h : idHints) if (id.contains(h)) {
            if (!s.hasSpark) s.hasSpark = true;
            if (!s.markers.contains("id:" + h)) s.markers.add("id:" + h);
            break;
        }
        s.sparkHits = s.markers.size();
    }

    private void classify(Scan s) {
        if (!s.chat) {
            s.state = s.match != null ? "列表/资料/搜索页" : "非聊天页";
        } else if (s.nearSpark) {
            s.state = "火花将断";
            s.spark = "火花将断";
        } else if (s.hasSpark) {
            s.state = s.group ? "群聊 · 有火花" : "有火花";
            s.spark = "有火花";
        } else if (s.group) {
            s.state = "群聊 · 未见火花";
            s.spark = null;
        } else if (s.emoji) {
            s.state = "表情面板";
            s.spark = null;
        } else {
            s.state = "普通聊天";
            s.spark = null;
        }
        StringBuilder d = new StringBuilder();
        for (int i = 0; i < s.markers.size() && i < 5; i++) {
            if (i > 0) d.append("、");
            d.append(s.markers.get(i));
        }
        s.sparkDetail = d.toString();
    }

    private AccessibilityNodeInfo findLabel(AccessibilityNodeInfo n, String... labels) {
        if (n == null) return null;
        CharSequence text = n.getText();
        CharSequence desc = n.getContentDescription();
        String all = (text == null ? "" : text.toString()) + " " + (desc == null ? "" : desc.toString());
        String id = n.getViewIdResourceName() == null ? "" : n.getViewIdResourceName();
        for (String label : labels) if (all.contains(label) || id.contains(label)) return n;
        for (int i = 0; i < n.getChildCount(); i++) {
            AccessibilityNodeInfo c = n.getChild(i);
            AccessibilityNodeInfo f = c == null ? null : findLabel(c, labels);
            if (f != null) return f;
        }
        return null;
    }

    /** 只在聊天标题栏/顶部区域找名字，不把消息正文里的同名文字当成聊天对象。 */
    private AccessibilityNodeInfo findHeaderMatch(AccessibilityNodeInfo n, String contact) {
        if (n == null || contact == null) return null;
        AccessibilityNodeInfo best = null;
        int bestScore = 0;
        java.util.List<AccessibilityNodeInfo> stack = new java.util.ArrayList<AccessibilityNodeInfo>();
        stack.add(n);
        int guard = 0;
        int screenH = getResources().getDisplayMetrics().heightPixels;
        while (!stack.isEmpty() && guard++ < 3000) {
            AccessibilityNodeInfo cur = stack.remove(stack.size() - 1);
            CharSequence text = cur.getText();
            CharSequence desc = cur.getContentDescription();
            String cls = cur.getClassName() == null ? "" : cur.getClassName().toString();
            Rect r = new Rect();
            cur.getBoundsInScreen(r);
            boolean header = r.top >= 0 && r.top < screenH * 0.30f && r.height() <= dp(110);
            if (header && !cls.contains("EditText")) {
                if (text != null) {
                    int score = NameMatcher.score(contact, text.toString().trim());
                    if (score > bestScore) { bestScore = score; best = cur; }
                }
                if (desc != null) {
                    int score = NameMatcher.score(contact, desc.toString().trim());
                    if (score > bestScore) { bestScore = score; best = cur; }
                }
            }
            for (int i = 0; i < cur.getChildCount(); i++) {
                AccessibilityNodeInfo c = cur.getChild(i);
                if (c != null) stack.add(c);
            }
        }
        return bestScore >= NameMatcher.MIN_SCORE ? best : null;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    /** 优先点界面上的返回/Back 按钮，找不到再走系统返回手势。 */
    private void goBack(AccessibilityNodeInfo root) {
        AccessibilityNodeInfo back = findLabel(root, "返回", "Back", "Navigate up", "转到上一级");
        if (back != null && click(back)) return;
        try { performGlobalAction(GLOBAL_ACTION_BACK); } catch (Throwable ignored) {}
    }

    /** 搜索框里必须真的是目标名字，避免旧关键字的结果里出现同名文字就点错。 */
    private boolean searchQueryOk(Scan s, String contact) {
        if (s == null || s.input == null || contact == null) return false;
        CharSequence q;
        try { q = s.input.getText(); } catch (Throwable t) { q = null; }
        if (q == null) return false;
        String a = contact.replaceAll("[\\s@·._\\-—]", "").toLowerCase(Locale.ROOT);
        String b = q.toString().replaceAll("[\\s@·._\\-—]", "").toLowerCase(Locale.ROOT);
        return b.length() > 0 && (b.equals(a) || b.contains(a) || a.contains(b));
    }

    private AccessibilityNodeInfo findMatch(AccessibilityNodeInfo n, String contact) {
        if (n == null || contact == null) return null;
        AccessibilityNodeInfo best = null;
        int bestScore = 0;
        java.util.List<AccessibilityNodeInfo> stack = new java.util.ArrayList<AccessibilityNodeInfo>();
        stack.add(n);
        int guard = 0;
        while (!stack.isEmpty() && guard++ < 3000) {
            AccessibilityNodeInfo cur = stack.remove(stack.size() - 1);
            CharSequence text = cur.getText();
            CharSequence desc = cur.getContentDescription();
            String cls = cur.getClassName() == null ? "" : cur.getClassName().toString();
            if (!cls.contains("EditText")) {
                if (text != null) {
                    int score = NameMatcher.score(contact, text.toString().trim());
                    if (score > bestScore) { bestScore = score; best = cur; }
                }
                if (desc != null) {
                    int score = NameMatcher.score(contact, desc.toString().trim());
                    if (score > bestScore) { bestScore = score; best = cur; }
                }
            }
            for (int i = 0; i < cur.getChildCount(); i++) {
                AccessibilityNodeInfo c = cur.getChild(i);
                if (c != null) stack.add(c);
            }
        }
        return bestScore >= NameMatcher.MIN_SCORE ? best : null;
    }

    private int scoreOf(String contact, AccessibilityNodeInfo n) {
        if (n == null || contact == null) return 0;
        CharSequence t = n.getText();
        CharSequence d = n.getContentDescription();
        int score = 0;
        if (t != null) score = Math.max(score, NameMatcher.score(contact, t.toString().trim()));
        if (d != null) score = Math.max(score, NameMatcher.score(contact, d.toString().trim()));
        return score;
    }

    /** 当前扫描结果里的名字是否达到可发送阈值。 */
    private boolean nameOk(Scan s) {
        return s != null && s.match != null && s.matchScore >= NameMatcher.MIN_SCORE;
    }

    private void setText(AccessibilityNodeInfo n, String text) {
        try {
            Bundle args = new Bundle();
            args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text);
            n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args);
        } catch (Throwable ignored) {}
    }

    private boolean click(AccessibilityNodeInfo n) {
        try {
            if (n == null) return false;
            if (n.isClickable() && n.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true;
            AccessibilityNodeInfo p = n.getParent();
            for (int i = 0; p != null && i < 5; i++) {
                if (p.isClickable() && p.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true;
                p = p.getParent();
            }
            return n.performAction(AccessibilityNodeInfo.ACTION_CLICK);
        } catch (Throwable t) { return false; }
    }

    private boolean isLauncher(String pkg) {
        return pkg.equals("com.android.launcher") || pkg.equals("com.android.launcher3")
                || pkg.contains("launcher") || pkg.contains("home") || pkg.equals("com.miui.home")
                || pkg.equals("com.oppo.launcher") || pkg.equals("com.vivo.launcher")
                || pkg.equals("com.huawei.android.launcher") || pkg.equals("com.sec.android.app.launcher")
                || pkg.equals("com.google.android.apps.nexuslauncher");
    }

    /** 采集当前聊天页截图 + 控件树，作为模板/OCR 的本地样本。 */
    public static boolean capture() {
        SparkAccessibilityService s = instance;
        if (s == null) return false;
        final AccessibilityNodeInfo root = s.getRootInActiveWindow();
        s.saveNodeSnapshot(root);
        if (Build.VERSION.SDK_INT < 30) {
            Prefs.setStatus(s, "已保存控件树样本；Android 11 以下不支持无障碍截图。");
            return true;
        }
        s.takeScreenshot(Display.DEFAULT_DISPLAY, s.io, new TakeScreenshotCallback() {
            @Override public void onSuccess(ScreenshotResult result) {
                try {
                    HardwareBuffer buffer = result.getHardwareBuffer();
                    ColorSpace cs = result.getColorSpace();
                    Bitmap bmp = Bitmap.wrapHardwareBuffer(buffer, cs);
                    if (bmp != null) s.savePng(bmp.copy(Bitmap.Config.ARGB_8888, false));
                    if (buffer != null) buffer.close();
                } catch (Throwable t) {
                    Prefs.setStatus(s, "截图保存失败：" + t.getClass().getSimpleName());
                }
            }
            @Override public void onFailure(int errorCode) {
                Prefs.setStatus(s, "截图失败，错误码 " + errorCode + "；控件树样本已保存。");
            }
        });
        Prefs.setStatus(s, "正在采集当前界面样本…");
        return true;
    }

    private void savePng(Bitmap bmp) {
        try {
            File dir = getExternalFilesDir("samples");
            if (dir == null) return;
            if (!dir.isDirectory()) dir.mkdirs();
            String app = Prefs.target(this);
            String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.CHINA).format(new Date());
            File f = new File(dir, app + "_" + stamp + ".png");
            FileOutputStream out = new FileOutputStream(f);
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
            out.close();
            bmp.recycle();
            Prefs.setStatus(this, "样本已保存：" + f.getName());
        } catch (Throwable t) {
            Prefs.setStatus(this, "截图写入失败：" + t.getClass().getSimpleName());
        }
    }

    private void saveNodeSnapshot(AccessibilityNodeInfo root) {
        try {
            if (root == null) return;
            File dir = getExternalFilesDir("samples");
            if (dir == null) return;
            if (!dir.isDirectory()) dir.mkdirs();
            String app = Prefs.target(this);
            String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.CHINA).format(new Date());
            JSONObject rootJson = new JSONObject();
            JSONArray nodes = new JSONArray();
            nodesToJson(root, nodes, 0, new int[]{0});
            rootJson.put("app", app);
            rootJson.put("package", root.getPackageName());
            rootJson.put("captured_at", stamp);
            rootJson.put("nodes", nodes);
            File f = new File(dir, app + "_" + stamp + ".json");
            FileOutputStream out = new FileOutputStream(f);
            out.write(rootJson.toString().getBytes("UTF-8"));
            out.close();
        } catch (Throwable ignored) {}
    }

    private void nodesToJson(AccessibilityNodeInfo n, JSONArray arr, int depth, int[] count) {
        if (n == null || depth > 20 || count[0] > 900) return;
        count[0]++;
        try {
            JSONObject o = new JSONObject();
            CharSequence t = n.getText(); CharSequence d = n.getContentDescription();
            o.put("class", n.getClassName());
            o.put("text", t == null ? "" : t.toString());
            o.put("desc", d == null ? "" : d.toString());
            o.put("id", n.getViewIdResourceName() == null ? "" : n.getViewIdResourceName());
            o.put("clickable", n.isClickable());
            if (Build.VERSION.SDK_INT >= 24) {
                Rect r = new Rect();
                n.getBoundsInScreen(r);
                o.put("bounds", r.left + "," + r.top + "," + r.right + "," + r.bottom);
            }
            arr.put(o);
            for (int i = 0; i < n.getChildCount(); i++) {
                AccessibilityNodeInfo c = n.getChild(i);
                if (c != null) { nodesToJson(c, arr, depth + 1, count); c.recycle(); }
            }
        } catch (Throwable ignored) {}
    }

    @Override public void onInterrupt() {}
}
