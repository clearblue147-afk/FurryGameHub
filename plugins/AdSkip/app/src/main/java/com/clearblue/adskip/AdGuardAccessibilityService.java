package com.clearblue.adskip;

import android.accessibilityservice.AccessibilityService;
import android.os.Handler;
import android.os.Looper;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.Locale;

/**
 * 只监听窗口类型/文字，用来识别广告页并临时冻结传感器与定位；
 * 不执行点击、不读取输入框、不读取聊天内容。
 */
public class AdGuardAccessibilityService extends AccessibilityService {
    private static volatile String lastWindowPkg;
    private static long lastAdAt;
    private static String lastAdPkg;
    private long lastEventAt;
    private long lastAdLogAt;
    private long lastAutoAt;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable pendingBack;

    public static String currentWindowPackage() { return lastWindowPkg; }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null) return;
        if (event.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            String p = event.getPackageName() == null ? null : event.getPackageName().toString();
            if (p != null && !p.equals(getPackageName())) lastWindowPkg = p;
        }
        if (!Prefs.adWindow(this)) return;
        if (event.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                && event.getEventType() != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) return;
        String pkg = event.getPackageName() == null ? null : event.getPackageName().toString();
        if (pkg == null || pkg.equals(getPackageName())) return;
        long now = System.currentTimeMillis();
        if (now - lastEventAt < 350) return;
        lastEventAt = now;
        String cls = event.getClassName() == null ? "" : event.getClassName().toString();
        boolean ad = adLike(cls) || eventText(event);
        if (!ad && event.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) ad = adText();
        if (ad) {
            lastAdAt = now; lastAdPkg = pkg;
            SensorGuard.freeze(this, pkg);
            if (Prefs.sensorGuard(this) && SensorGuard.ready() && now - lastAdLogAt > 5000) {
                lastAdLogAt = now;
                AdLogDB.event(this, "广告窗口", "识别到广告页，传感器/定位已临时冻结", pkg);
            }
            if (Prefs.fastSkip(this)) fastSkip(pkg);
        } else if (isBrowser(pkg) && now - lastAdAt < 8000 && lastAdPkg != null) {
            // 摇一摇广告跳出到浏览器/落地页时，立即退回落地的来源应用。
            performGlobalAction(GLOBAL_ACTION_BACK);
            AdLogDB.event(this, "摇一摇防护", "广告跳转落地页，已自动返回", pkg);
        } else if (!ad) {
            SensorGuard.thaw(this, pkg);
        }
    }

    /** 只点“跳过/关闭广告”，找不到就短暂等待后返回，避免停在上一个广告页等到超时。 */
    private void fastSkip(String pkg) {
        if (isBrowser(pkg)) return;
        long now = System.currentTimeMillis();
        if (now - lastAutoAt < 2600) return;
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return;
        AccessibilityNodeInfo skip = findClickable(root, new String[]{"跳过", "skip", "Skip", "关闭广告"}, 0);
        if (skip != null && skip.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
            lastAutoAt = now;
            AdLogDB.event(this, "极速跳过", "已自动跳过开屏广告，直接进入应用主页", pkg);
            return;
        }
        if (pendingBack != null) handler.removeCallbacks(pendingBack);
        pendingBack = () -> {
            try {
                if (System.currentTimeMillis() - lastAdAt < 4000 && Prefs.fastSkip(this)) {
                    AccessibilityNodeInfo r = getRootInActiveWindow();
                    if (r != null && pkg.contentEquals(r.getPackageName())) {
                        performGlobalAction(GLOBAL_ACTION_BACK);
                        lastAutoAt = System.currentTimeMillis();
                        AdLogDB.event(this, "极速跳过", "广告没有跳过按钮，已返回应用主页", pkg);
                    }
                }
            } catch (Throwable ignored) {}
        };
        handler.postDelayed(pendingBack, 900);
    }

    private AccessibilityNodeInfo findClickable(AccessibilityNodeInfo n, String[] keys, int depth) {
        if (n == null || depth > 20) return null;
        CharSequence text = n.getText();
        CharSequence desc = n.getContentDescription();
        String label = (text == null ? "" : text.toString()) + " "
                + (desc == null ? "" : desc.toString());
        for (String key : keys) {
            if (label.contains(key)) {
                AccessibilityNodeInfo cur = n;
                for (int i = 0; i < 6 && cur != null; i++) {
                    if (cur.isClickable()) return cur;
                    cur = cur.getParent();
                }
                return n;
            }
        }
        for (int i = 0; i < n.getChildCount(); i++) {
            AccessibilityNodeInfo hit = findClickable(n.getChild(i), keys, depth + 1);
            if (hit != null) return hit;
        }
        return null;
    }

    private boolean eventText(AccessibilityEvent e) {
        try {
            for (CharSequence s : e.getText()) {
                if (s == null) continue;
                String t = s.toString();
                if (t.contains("摇一摇") || t.contains("跳过广告") || t.contains("跳过此广告")) return true;
            }
        } catch (Throwable ignored) {}
        return false;
    }

    private boolean adLike(String cls) {
        String c = cls.toLowerCase(Locale.ROOT);
        return c.contains("adactivity") || c.contains("splash") || c.contains("interstitial")
                || c.contains("reward") || c.contains("fullscreenad") || c.contains("adsdk")
                || c.contains("advert") || c.contains("adloader");
    }

    private boolean adText() {
        try {
            AccessibilityNodeInfo root = getRootInActiveWindow();
            if (root == null) return false;
            return find(root, "摇一摇", 0) || find(root, "跳过广告", 0)
                    || find(root, "跳过此广告", 0) || find(root, "关闭广告", 0);
        } catch (Throwable t) { return false; }
    }

    private boolean find(AccessibilityNodeInfo n, String key, int depth) {
        if (n == null || depth > 18) return false;
        CharSequence t = n.getText();
        CharSequence d = n.getContentDescription();
        if ((t != null && t.toString().contains(key)) || (d != null && d.toString().contains(key))) return true;
        for (int i = 0; i < n.getChildCount(); i++) {
            if (find(n.getChild(i), key, depth + 1)) return true;
        }
        return false;
    }

    private boolean isBrowser(String pkg) {
        return pkg.contains("chrome") || pkg.contains("browser") || pkg.contains("mtt")
                || pkg.contains("ucmobile") || pkg.contains("quark") || pkg.contains("baidu.searchbox");
    }

    @Override public void onInterrupt() {}

    @Override public void onDestroy() {
        lastWindowPkg = null;
        if (pendingBack != null) handler.removeCallbacks(pendingBack);
        SensorGuard.restoreAll(this);
        super.onDestroy();
    }
}
