package com.clearblue.furrygamehub.legal;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 首次使用的完整说明页：不是系统 Dialog，勾选和按钮状态都自己画。 */
public final class TermsGate {

    /** 条款版本：内容有实质修改时递增，用户需要重新确认。 */
    public static final String TERMS_VERSION = "2026-12-11.2";

    private TermsGate() {
    }

    public static void show(final Activity a, final Palette p, final Runnable onAgree) {
        /* 启动页可能在用户快速返回、系统回收时已经 finish；此时再 show 会 BadToken 闪退。 */
        if (!Sheet.canShow(a)) return;
        final Dialog dlg = new Dialog(a);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dlg.setCancelable(false);

        FrameLayout shell = new FrameLayout(a);
        if (!com.clearblue.furrygamehub.ui.SpringStyle.paintPaper(a, shell)) shell.setBackgroundColor(p.bg);
        dlg.setContentView(shell);

        LinearLayout page = Ui.col(a);
        page.setPadding(Ui.dp(a, 22), Ui.dp(a, 18), Ui.dp(a, 22), Ui.dp(a, 14));
        shell.addView(page, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout top = Ui.row(a);
        TextView tag = Ui.tv(a, TermsGateText.tag(a), 11, p.onPrimary, true);
        tag.setBackground(Ui.bg(a, p.primary, 8));
        tag.setPadding(Ui.dp(a, 9), Ui.dp(a, 4), Ui.dp(a, 9), Ui.dp(a, 4));
        top.addView(tag);
        top.addView(Ui.tv(a, "  FURRY GAME HUB", 10.5f, p.textSub),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        top.addView(Ui.tv(a, "1 / 1", 10.5f, p.textSub));
        page.addView(top);

        ScrollView sv = new ScrollView(a);
        sv.setFillViewport(true);
        LinearLayout.LayoutParams svlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        svlp.topMargin = Ui.dp(a, 18);
        page.addView(sv, svlp);

        LinearLayout body = Ui.col(a);
        body.setPadding(0, 0, 0, Ui.dp(a, 12));
        sv.addView(body, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView kicker = Ui.tv(a, TermsGateText.kicker(a), 12, p.primary, true);
        kicker.setLetterSpacing(0.12f);
        body.addView(kicker);

        TextView title = Ui.tv(a, TermsGateText.title(a), 31, p.text, true);
        title.setLineSpacing(Ui.dp(a, 2), 1f);
        title.setPadding(0, Ui.dp(a, 8), 0, Ui.dp(a, 12));
        body.addView(title);

        TextView lead = Ui.tv(a, TermsGateText.lead(a), 14.5f, p.textSub);
        lead.setLineSpacing(Ui.dp(a, 5), 1f);
        body.addView(lead);

        String[][] points = TermsGateText.points(a);
        for (String[] pt : points) {
            addPoint(a, p, body, pt[0], pt[1], pt[2]);
        }

        TextView legal = Ui.tv(a, TermsGateText.legal(a), 13.5f, p.primary, true);
        legal.setGravity(Gravity.CENTER_VERTICAL);
        legal.setMinHeight(Ui.dp(a, 48));
        legal.setPadding(0, Ui.dp(a, 14), 0, Ui.dp(a, 14));
        legal.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Legal.showList(a, p);
            }
        });
        body.addView(legal);

        View line = new View(a);
        line.setBackgroundColor(p.divider);
        page.addView(line, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(a, 1))));

        final boolean[] agreed = {false};
        final FrameLayout box = new FrameLayout(a);
        final TextView check = Ui.tv(a, "✓", 17, p.onPrimary, true);
        check.setGravity(Gravity.CENTER);
        check.setVisibility(View.INVISIBLE);
        box.addView(check, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        final LinearLayout agreeRow = Ui.row(a);
        agreeRow.setGravity(Gravity.CENTER_VERTICAL);
        agreeRow.setPadding(Ui.dp(a, 12), Ui.dp(a, 10), Ui.dp(a, 12), Ui.dp(a, 10));
        LinearLayout.LayoutParams boxLp = new LinearLayout.LayoutParams(
                Ui.dp(a, 26), Ui.dp(a, 26));
        boxLp.rightMargin = Ui.dp(a, 12);
        agreeRow.addView(box, boxLp);
        agreeRow.addView(Ui.tv(a, TermsGateText.agree(a), 13.5f, p.text),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final TextView hint = Ui.tv(a, TermsGateText.hint(a), 11.5f, 0xFFD99A4E, true);
        hint.setPadding(Ui.dp(a, 2), 0, 0, Ui.dp(a, 6));

        LinearLayout links = Ui.row(a);
        links.setPadding(Ui.dp(a, 2), 0, 0, Ui.dp(a, 10));
        TextView user = link(a, p, TermsGateText.user(a), TermsGateText.userDoc(a));
        TextView priv = link(a, p, TermsGateText.priv(a), TermsGateText.privDoc(a));
        links.addView(user);
        links.addView(Ui.tv(a, "   ", 12, p.textSub));
        links.addView(priv);

        final TextView go = Ui.tv(a, TermsGateText.go(a), 15.5f, p.onPrimary, true);
        go.setGravity(Gravity.CENTER);
        go.setMinHeight(Ui.dp(a, 52));
        final TextView quit = Ui.tv(a, TermsGateText.quit(a), 12.5f, p.textSub);
        quit.setGravity(Gravity.CENTER);
        quit.setMinHeight(Ui.dp(a, 44));
        quit.setPadding(0, Ui.dp(a, 4), 0, 0);

        page.addView(agreeRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        page.addView(hint, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        page.addView(links, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        page.addView(go, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(a, 52)));
        page.addView(quit, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(a, 44)));

        final Runnable paint = new Runnable() {
            @Override
            public void run() {
                boolean on = agreed[0];
                check.setVisibility(on ? View.VISIBLE : View.INVISIBLE);
                box.setBackground(Ui.bgStroke(a, on ? p.primary : p.surfaceAlt, 8,
                        on ? p.primary : p.divider, 1));
                agreeRow.setBackground(Ui.bgStroke(a, on ? p.chipBg : p.surfaceAlt, 14,
                        on ? p.primary : p.divider, 1));
                go.setEnabled(on);
                go.setAlpha(on ? 1f : 0.45f);
                go.setBackground(Ui.bg(a, on ? p.primary : p.surfaceAlt, 16));
                go.setTextColor(on ? p.onPrimary : p.textSub);
                hint.setVisibility(on ? View.GONE : View.VISIBLE);
            }
        };
        agreeRow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                agreed[0] = !agreed[0];
                paint.run();
            }
        });
        go.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!agreed[0]) return;
                a.getSharedPreferences("fgh_state", Activity.MODE_PRIVATE).edit()
                        .putBoolean("terms_ok", true)
                        .putString("terms_version", TERMS_VERSION)
                        .putLong("terms_agreed_at", System.currentTimeMillis()).apply();
                dlg.dismiss();
                if (onAgree != null) onAgree.run();
            }
        });
        quit.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    a.startActivity(new Intent(Intent.ACTION_DELETE,
                            Uri.parse("package:" + a.getPackageName())));
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "TermsGate"); }
                dlg.dismiss();
                a.finish();
            }
        });
        paint.run();

        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.setDimAmount(0.0f);
            w.setLayout(WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT);
        }
        dlg.setOnKeyListener(new android.content.DialogInterface.OnKeyListener() {
            @Override
            public boolean onKey(android.content.DialogInterface dialog, int keyCode, KeyEvent event) {
                if (keyCode == KeyEvent.KEYCODE_BACK && event.getAction() == KeyEvent.ACTION_UP) {
                    quit.performClick();
                    return true;
                }
                return false;
            }
        });
        try {
            dlg.show();
        } catch (Throwable t) {
            try { dlg.dismiss(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "TermsGate"); }
            return;
        }
        Window shown = dlg.getWindow();
        if (shown != null) {
            shown.setLayout(WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT);
        }
    }

    private static void addPoint(Activity a, Palette p, LinearLayout body,
                                 String no, String title, String desc) {
        LinearLayout row = Ui.row(a);
        row.setGravity(Gravity.TOP);
        row.setPadding(0, Ui.dp(a, 16), 0, Ui.dp(a, 16));
        TextView num = Ui.tv(a, no, 10, p.primary);
        num.setPadding(0, Ui.dp(a, 3), Ui.dp(a, 12), 0);
        row.addView(num);
        LinearLayout col = Ui.col(a);
        TextView t = Ui.tv(a, title, 15.5f, p.text, true);
        col.addView(t);
        TextView d = Ui.tv(a, desc, 13, p.textSub);
        d.setLineSpacing(Ui.dp(a, 3), 1f);
        d.setPadding(0, Ui.dp(a, 4), 0, 0);
        col.addView(d);
        row.addView(col, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        body.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        View line = new View(a);
        line.setBackgroundColor(p.divider);
        body.addView(line, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(a, 1))));
    }

    private static TextView link(Activity a, Palette p, String text, final String doc) {
        TextView t = Ui.tv(a, text, 12.5f, p.primary, true);
        t.setPadding(0, Ui.dp(a, 2), 0, Ui.dp(a, 2));
        t.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Legal.showDocByTitle(a, p, doc);
            }
        });
        return t;
    }
}
