package com.clearblue.furrygamehub.ui;

import android.app.Activity;
import android.app.Dialog;

import java.util.ArrayList;

/**
 * 返回键的统一收口。
 *
 * 以前每个页面自己写 onBackPressed，谁先判断、判断几次全靠记性：主界面先看侧栏、
 * 再看弹窗、再看退出确认；详情页只看弹窗。新页面只要漏写一段，返回就会把整页退掉，
 * 或者弹层关不掉。这里把"屏幕上还有哪些层"集中成一条链，返回只问最上面的一层要不要吃掉。
 *
 * 弹窗不在这里重复登记：Sheet 自己已经有 dismissTop，所以 handle() 最后会落到它。
 * 侧栏、展开的筛选抽屉、页内开关这类不是 Dialog 的层，用 push/pop 登记。
 *
 * Android 16（API 36）起系统不再调用 onBackPressed、也不再派发返回键事件，
 * 届时只需把这里换成 OnBackInvokedCallback，页面逻辑一行都不用动。
 */
public final class BackStack {

    /** 一层可以吃掉的返回：返回 true 表示已处理，false 表示这一层没东西可关，交给下一层。 */
    public interface Layer {
        boolean back();
    }

    private static final ArrayList<Layer> LAYERS = new ArrayList<Layer>();

    private BackStack() {}

    public static void push(Layer l) {
        if (l == null) return;
        if (!LAYERS.contains(l)) LAYERS.add(l);
    }

    public static void pop(Layer l) {
        if (l == null) return;
        LAYERS.remove(l);
    }

    /** 页面销毁时清干净，避免换页面之后旧层的引用把新页面的返回吃掉。 */
    public static void clear() {
        LAYERS.clear();
    }

    public static boolean empty() {
        return LAYERS.isEmpty();
    }

    /**
     * 从最上层往下问：先问登记过的层，都没吃掉再问弹窗。
     * 页面自己还有别的返回逻辑（比如退出确认）时，应在 handle() 返回 false 之后再走。
     */
    public static boolean handle(Activity a) {
        for (int i = LAYERS.size() - 1; i >= 0; i--) {
            Layer l = LAYERS.get(i);
            boolean ate;
            try {
                ate = l.back();
            } catch (Throwable t) {
                ate = false;
            }
            if (ate) return true;
            LAYERS.remove(i);
        }
        return Sheet.dismissTop(a);
    }

    /** 只问登记层，不碰弹窗；给已经自己处理弹窗的页面用。 */
    public static boolean handleLayersOnly() {
        for (int i = LAYERS.size() - 1; i >= 0; i--) {
            Layer l = LAYERS.get(i);
            boolean ate;
            try {
                ate = l.back();
            } catch (Throwable t) {
                ate = false;
            }
            if (ate) return true;
            LAYERS.remove(i);
        }
        return false;
    }

    /** 把一个弹窗包成层：用于 showUntracked 的弹窗（退出确认这类自己管返回的）。 */
    public static Layer ofDialog(final Dialog d) {
        return new Layer() {
            @Override public boolean back() {
                if (d == null || !d.isShowing()) return false;
                try { d.dismiss(); } catch (Throwable ignored) {}
                return true;
            }
        };
    }
}
