package com.clearblue.furrygamehub.ui;

import android.app.Activity;
import android.app.Dialog;
import com.clearblue.furrygamehub.L10n;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * 长按要复制名称、ID 这类短文本时，先弹一层确认：上面一行是原文，下面一颗「复制」。
 * 长按本身不会直接把东西塞进剪贴板，避免手滑复制到别的字段。
 */
public final class CopyAsk {
    private CopyAsk() {}

    public static void show(final Activity a, final Palette p, String label, final String text) {
        if (a == null || a.isFinishing()) return;
        if (text == null || text.length() == 0) return;
        final Dialog[] holder = new Dialog[1];
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, label));
        TextView note = Sheet.note(a, p, text);
        note.setTextIsSelectable(true);
        body.addView(note);

        LinearLayout row = Ui.row(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, Ui.dp(a, 12), 0, 0);
        TextView cancel = pill(a, p, L10n.tr(a, "取消", "取消", "Cancel"), false);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (holder[0] != null) holder[0].dismiss(); }
        });
        TextView copy = pill(a, p, L10n.tr(a, "复制", "複製", "Copy"), true);
        copy.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    ClipboardManager cm = (ClipboardManager) a.getSystemService(Context.CLIPBOARD_SERVICE);
                    cm.setPrimaryClip(ClipData.newPlainText("fgh", text));
                    Toast.makeText(a, L10n.tr(a, "已复制", "已複製", "Copied"), Toast.LENGTH_SHORT).show();
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CopyAsk"); }
                if (holder[0] != null) holder[0].dismiss();
            }
        });
        row.addView(cancel);
        row.addView(Ui.hspacer(a, 10));
        row.addView(copy);
        body.addView(row);
        holder[0] = Sheet.show(a, p, body);
    }

    private static TextView pill(Activity a, Palette p, String text, boolean primary) {
        TextView t = Ui.tv(a, text, 13, primary ? (p.dark ? 0xFF0B1F19 : 0xFFFFFFFF) : p.text, true);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setPadding(Ui.dp(a, 18), Ui.dp(a, 10), Ui.dp(a, 18), Ui.dp(a, 10));
        t.setBackground(Ui.bg(a, primary ? p.primary : (p.dark ? 0x22FFFFFF : 0x14000000), 18));
        t.setClickable(true);
        return t;
    }
}
