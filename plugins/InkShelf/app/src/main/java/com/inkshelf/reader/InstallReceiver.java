package com.inkshelf.reader;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.widget.Toast;

public class InstallReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        int status = i.getIntExtra(PackageInstaller.EXTRA_STATUS, -1);
        String msg = i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
        if (status == PackageInstaller.STATUS_SUCCESS) {
            Store.sp(c).edit().putLong("last_install", System.currentTimeMillis()).apply();
            Tr.toast(c, "扩展已安装，回到「探索」刷新图源", Toast.LENGTH_LONG).show();
        } else if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            // 部分 ROM 会把待确认的 Intent 放进 EXTRA_INTENT，补一次启动。
            Intent confirm = i.getParcelableExtra(Intent.EXTRA_INTENT);
            if (confirm != null) {
                confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try { c.startActivity(confirm); } catch (Throwable ignored) {}
            }
        } else if (status != PackageInstaller.STATUS_FAILURE_ABORTED) {
            Tr.toast(c, "安装失败：" + (msg == null ? "未知原因" : msg), Toast.LENGTH_LONG).show();
        }
    }
}
