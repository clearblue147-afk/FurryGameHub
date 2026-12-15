package com.clearblue.dynamicisland;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;

import java.util.ArrayList;

/** 一个透明的授权页：要定位、蓝牙、通知权限的时候直接弹系统对话框，授完自己退。 */
public class PermissionActivity extends Activity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        
        SpringStyle.install(this);
ArrayList<String> need = new ArrayList<>();
        add(need, Manifest.permission.ACCESS_FINE_LOCATION);
        add(need, Manifest.permission.ACCESS_COARSE_LOCATION);
        if (getIntent() != null && getIntent().getBooleanExtra("bt", false)
                && Build.VERSION.SDK_INT >= 31) {
            add(need, Manifest.permission.BLUETOOTH_CONNECT);
            add(need, Manifest.permission.BLUETOOTH_SCAN);
        }
        if (need.isEmpty()) {
            finish();
            return;
        }
        requestPermissions(need.toArray(new String[0]), 41);
    }

    private void add(ArrayList<String> list, String p) {
        if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) list.add(p);
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] ps, int[] res) {
        super.onRequestPermissionsResult(code, ps, res);
        boolean denied = false;
        for (int r : res) if (r != PackageManager.PERMISSION_GRANTED) denied = true;
        if (denied) {
            Tr.toast(this,
                    "没给权限，WiFi 名字和蓝牙列表会读不到；可以去设置里再开",
                    android.widget.Toast.LENGTH_LONG).show();
        }
        finish();
    }
}
