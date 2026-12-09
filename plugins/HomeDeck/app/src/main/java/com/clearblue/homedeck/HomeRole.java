package com.clearblue.homedeck;

import android.app.Activity;
import android.app.role.RoleManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Build;
import android.provider.Settings;

/** 默认主屏幕角色的统一入口：查询、申请、跳到系统主屏设置。 */
final class HomeRole {

    private HomeRole() {
    }

    static boolean isDefault(Context c) {
        if (Build.VERSION.SDK_INT >= 29) {
            try {
                RoleManager rm = (RoleManager) c.getSystemService(Context.ROLE_SERVICE);
                if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME)) {
                    return rm.isRoleHeld(RoleManager.ROLE_HOME);
                }
            } catch (Throwable ignored) {
            }
        }
        try {
            Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
            ResolveInfo ri = c.getPackageManager().resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY);
            return ri != null && ri.activityInfo != null
                    && c.getPackageName().equals(ri.activityInfo.packageName);
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** 返回 true 表示已经拉起系统角色确认页，结果会回到调用 Activity。 */
    static boolean request(Activity a, int req) {
        // 角色选择器只会列出当前启用且带 HOME 的组件，先把组件确保为启用。
        CrashGuard.enableHome(a);
        if (Build.VERSION.SDK_INT >= 29) {
            try {
                RoleManager rm = (RoleManager) a.getSystemService(Context.ROLE_SERVICE);
                if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME)
                        && !rm.isRoleHeld(RoleManager.ROLE_HOME)) {
                    a.startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_HOME), req);
                    return true;
                }
            } catch (Throwable ignored) {
            }
        }
        return false;
    }

    static void openSettings(Activity a) {
        try {
            a.startActivity(new Intent(Settings.ACTION_HOME_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return;
        } catch (Throwable ignored) {
        }
        try {
            a.startActivity(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_HOME)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Throwable ignored) {
        }
    }

    static boolean offered(Context c) {
        return c.getSharedPreferences("hd_role", Context.MODE_PRIVATE)
                .getBoolean("offered", false);
    }

    static void markOffered(Context c) {
        c.getSharedPreferences("hd_role", Context.MODE_PRIVATE)
                .edit().putBoolean("offered", true).apply();
    }
}
