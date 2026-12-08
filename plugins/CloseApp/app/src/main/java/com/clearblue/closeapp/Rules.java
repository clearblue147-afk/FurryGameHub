package com.clearblue.closeapp;

/** 关闭应用的识别规则：快应用、系统组件等容易被 ROM 保护的包。 */
final class Rules {
    private Rules() {
    }

    /** 快应用框架的包名/显示名特征；不同厂商命名不同，统一按特征识别。 */
    static boolean isQuick(String pkg, String label) {
        String p = pkg == null ? "" : pkg.toLowerCase(java.util.Locale.ROOT);
        String n = label == null ? "" : label.toLowerCase(java.util.Locale.ROOT);
        return p.contains("fastapp") || p.contains("quickapp") || p.contains("quick_app") || p.contains("instant")
                || p.contains("hybrid")
                || n.contains("快应用") || n.contains("quick app");
    }

    /** 是否为 ROM 常见的受保护系统组件。 */
    static boolean isProtectedSystem(String pkg, boolean system) {
        return system || isQuick(pkg, null);
    }
}
