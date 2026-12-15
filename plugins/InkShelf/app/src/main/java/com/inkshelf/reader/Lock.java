package com.inkshelf.reader;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

/** 本地应用锁：只在本机保存 PIN，不联网、不上传。 */
public final class Lock {
    private Lock() {}

    public static boolean enabled(Context c) {
        String pin = Store.sp(c).getString("app_pin", "");
        return pin != null && pin.length() >= 4;
    }

    public static void setPin(Context c, String pin) {
        Store.sp(c).edit().putString("app_pin", pin).apply();
    }

    public static void clear(Context c) {
        Store.sp(c).edit().remove("app_pin").apply();
    }

    public static void gate(Activity a, Runnable after) {
        String pin = Store.sp(a).getString("app_pin", "");
        if (pin == null || pin.length() < 4) { after.run(); return; }
        EditText e = new TrEditText(a);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        e.setHint("输入 4 位以上 PIN");
        LinearLayout box = Ui.col(a);
        box.setPadding(Ui.dp(a, 20), Ui.dp(a, 4), Ui.dp(a, 20), 0);
        box.addView(e);
        AlertDialog d = new TrAlertDialogBuilder(a)
                .setTitle("墨阁已锁定")
                .setView(box)
                .setPositiveButton("解锁", null)
                .setNegativeButton("退出", (x, w) -> a.finish())
                .setCancelable(false)
                .create();
        d.setOnShowListener(x -> d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (pin.equals(e.getText().toString())) { d.dismiss(); after.run(); }
            else { e.setText(""); Tr.toast(a, "PIN 不正确", Toast.LENGTH_SHORT).show(); }
        }));
        d.show();
        SpringStyle.animateDialog(d);
    }
}
