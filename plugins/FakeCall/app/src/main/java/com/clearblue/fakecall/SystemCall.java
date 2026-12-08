package com.clearblue.fakecall;

import android.Manifest;
import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.net.Uri;
import android.telecom.PhoneAccount;
import android.telecom.PhoneAccountHandle;
import android.telecom.TelecomManager;
import android.widget.Toast;

/**
 * 走系统 Telecom 的自管来电：注册一个“假来电”电话账号，再把这个号码作为呼入连接交给系统。
 * 系统电话界面负责显示与接听/挂断；插件不再另画一个来电页。
 *
 * 限制：这是自管 VoIP 来电，不是运营商真实来电；系统只会按号码显示，
 * 没存进通讯录的号码（例如 12306）不会自动出现官方名称和图标。
 */
public final class SystemCall {
    public static final int REQ_PHONE_STATE = 9101;

    private SystemCall() {}

    public static boolean supported() {
        return Build.VERSION.SDK_INT >= 26;
    }

    public static boolean start(Activity a, String number, String name, String script,
                                boolean ring, boolean vibrate, boolean voice, boolean logToSystem,
                                boolean writeContacts) {
        if (!supported()) {
            Tr.toast(a, "系统自管来电需要 Android 8.0 及以上", Toast.LENGTH_LONG).show();
            return false;
        }
        java.util.ArrayList<String> need = new java.util.ArrayList<String>();
        if (a.checkSelfPermission(Manifest.permission.READ_PHONE_STATE)
                != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.READ_PHONE_STATE);
        if (Build.VERSION.SDK_INT >= 33 && a.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.POST_NOTIFICATIONS);
        if (logToSystem && a.checkSelfPermission(Manifest.permission.WRITE_CALL_LOG)
                != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.WRITE_CALL_LOG);
        if (writeContacts && a.checkSelfPermission(Manifest.permission.READ_CONTACTS)
                != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.READ_CONTACTS);
        if (writeContacts && a.checkSelfPermission(Manifest.permission.WRITE_CONTACTS)
                != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.WRITE_CONTACTS);
        if (!need.isEmpty()) {
            a.requestPermissions(need.toArray(new String[0]), REQ_PHONE_STATE);
            Tr.toast(a, "允许电话状态、通知、通话记录和通讯录权限后，再点一次开始模拟", Toast.LENGTH_LONG).show();
            return false;
        }
        TelecomManager tm = (TelecomManager) a.getSystemService(Context.TELECOM_SERVICE);
        if (tm == null) {
            Tr.toast(a, "这台设备没有 Telecom 服务", Toast.LENGTH_LONG).show();
            return false;
        }
        PhoneAccountHandle handle = new PhoneAccountHandle(
                new ComponentName(a, FakeCallConnectionService.class), "fakecall");
        try {
            PhoneAccount account = PhoneAccount.builder(handle, "假来电")
                    .setCapabilities(PhoneAccount.CAPABILITY_SELF_MANAGED)
                    .setShortDescription("本机模拟来电")
                    .setSupportedUriSchemes(java.util.Collections.singletonList("tel"))
                    .build();
            tm.registerPhoneAccount(account);
        } catch (Throwable t) {
            Tr.toast(a, "电话账号注册失败：" + t.getClass().getSimpleName(), Toast.LENGTH_LONG).show();
            return false;
        }

        CallSession.set(number, name, script, ring, vibrate, voice, logToSystem, writeContacts);
        // 先写联系人，再交给 Telecom：系统电话界面会按联系人名称显示。
        if (writeContacts) {
            String display = CallSession.displayName(a);
            if (display.length() > 0) ContactWriter.ensure(a, number, display);
        }
        Bundle extras = new Bundle();
        try {
            extras.putParcelable(TelecomManager.EXTRA_INCOMING_CALL_ADDRESS,
                    Uri.fromParts("tel", number, null));
            // 名称只通过 Connection.setCallerDisplayName 传递；不写 CALL_SUBJECT，
            // 避免系统把主题文字当成来电名称而跳过官方号码识别。
        } catch (Throwable ignored) {
        }
        try {
            tm.addNewIncomingCall(handle, extras);
            return true;
        } catch (SecurityException se) {
            Tr.toast(a, "系统没允许这个电话账号，请在系统设置里启用“假来电”电话账号", Toast.LENGTH_LONG).show();
            openAccountSettings(a);
        } catch (Throwable t) {
            Tr.toast(a, "系统来电启动失败：" + t.getClass().getSimpleName(), Toast.LENGTH_LONG).show();
        }
        return false;
    }

    public static void openAccountSettings(Activity a) {
        try {
            a.startActivity(new Intent(TelecomManager.ACTION_CHANGE_PHONE_ACCOUNTS));
        } catch (Throwable ignored) {
        }
    }
}
