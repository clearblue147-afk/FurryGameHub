package com.clearblue.furrygamehub.core;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.app.Activity;
import android.app.Dialog;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * 唯一的“更新公告”组件。
 *
 * 首次启动的自动公告和设置里的“更新公告”入口都走这里，布局、滚动、玻璃弹窗和背景模糊完全同一份，
 * 不再各写一个 Dialog。
 */
public final class UpdateNotice {
    private UpdateNotice() {}

    public static void show(final Activity a, Palette p, final Runnable onAcknowledged) {
        LinearLayout card = Sheet.body(a, p);

        LinearLayout head = Ui.row(a);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView tag = Ui.tv(a, LegalNotice.tag(a), 11, 0xFFFFFFFF, true);
        tag.setBackground(Ui.bg(a, p.primary, 9));
        tag.setPadding(Ui.dp(a, 9), Ui.dp(a, 3), Ui.dp(a, 9), Ui.dp(a, 3));
        head.addView(tag);
        head.addView(Ui.tv(a, "  " + versionName(a), 12, p.textSub),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(head);

        TextView title = Ui.tv(a, LegalNotice.title(a), 18, p.text, true);
        title.setPadding(0, Ui.dp(a, 12), 0, 0);
        card.addView(title);

        TextView body = Ui.tv(a, LegalNotice.text(a), 13.2f, p.text);
        body.setLineSpacing(Ui.dp(a, 4), 1f);
        body.setPadding(0, Ui.dp(a, 12), 0, Ui.dp(a, 6));
        ScrollView sv = new ScrollView(a);
        sv.setVerticalScrollBarEnabled(false);
        sv.setClipToPadding(false);
        sv.addView(body, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        card.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        final Dialog[] hold = new Dialog[1];
        TextView ok = Ui.tv(a, LegalNotice.ok(a), 14, 0xFFFFFFFF, true);
        ok.setGravity(Gravity.CENTER);
        ok.setBackground(Ui.bg(a, p.primary, 14));
        ok.setPadding(0, Ui.dp(a, 12), 0, Ui.dp(a, 12));
        ok.setClickable(true);
        ok.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (onAcknowledged != null) onAcknowledged.run();
                if (hold[0] != null) hold[0].dismiss();
            }
        });
        LinearLayout.LayoutParams okLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        okLp.topMargin = Ui.dp(a, 10);
        card.addView(ok, okLp);

        int noticeHeight = Math.min(Sheet.heightDp(a, 0.78f), 620);
        hold[0] = Sheet.show(a, p, card, noticeHeight);
    }

    private static String versionName(Activity a) {
        try {
            return a.getPackageManager().getPackageInfo(a.getPackageName(), 0).versionName;
        } catch (Throwable e) {
            return "1.7";
        }
    }
}
