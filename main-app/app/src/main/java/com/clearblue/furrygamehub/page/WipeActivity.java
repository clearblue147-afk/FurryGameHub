package com.clearblue.furrygamehub.page;

import com.clearblue.furrygamehub.R;
import com.clearblue.furrygamehub.L10n;
import com.clearblue.furrygamehub.LocaleHelper;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.app.Activity;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * 注销账号（自己注销自己）：单独一页，先把「会删掉什么、会留下什么」摆清楚，
 * 勾选「我已知晓」才能点注销，再弹一次「是否真的要注销」，最后才真删。
 *
 * 云端：名片、索引、称号、统计、在线状态那几条保留消息清空，并在账本里记一笔；
 * 本机：这个账号的密码、指纹开关、个人资料、背景图、精选图；
 * 不动：应用库、软件设置、其他账号。
 */
public class WipeActivity extends Activity {

    public static void open(Activity from) {
        from.startActivity(new Intent(from, WipeActivity.class));
    }

    private Palette p;
    private boolean glass;
    private boolean busy = false;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        applyTheme();
        p = Palette.of(this);
        LayoutCfg cfg = LayoutCfg.compute(this);
        Ui.setScale(cfg.textScale * LocaleHelper.fontFactor(this));
        setContentView(build());
        com.clearblue.furrygamehub.ui.GlassLayer.attach(this);
    }

    @Override public void onConfigurationChanged(android.content.res.Configuration nc) {
        super.onConfigurationChanged(nc);
        try { recreate(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "WipeActivity"); }
    }

    private void applyTheme() {
        String t = LocaleHelper.theme(this);
        boolean dark;
        if ("dark".equals(t)) dark = true;
        else if ("light".equals(t)) dark = false;
        else dark = Palette.systemDark(this);
        setTheme(dark ? R.style.Theme_FGH_Dark : R.style.Theme_FGH_Light);
    }

    private String tr(String zh, String tw, String en) {
        return L10n.tr(this, zh, tw, en);
    }

    private View build() {
        glass = GlassStyle.on(this);
        final String id = ProfileStore.id(this);
        FrameLayout root = new FrameLayout(this);
        if (!SpringStyle.paintPaper(this, root)) root.setBackgroundColor(p.bg);
        if (glass) {
            FrameLayout backdrop = new FrameLayout(this);
            backdrop.addView(new GlassWallpaperView(this, WallpaperStore.resolve(this)),
                    new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT));
            backdrop.addView(new GlassSheenView(this),
                    new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT));
            root.addView(backdrop, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }

        BounceScrollView scroll = new BounceScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout col = Ui.col(this);
        int pad = Ui.dp(this, glass ? 18 : 22);
        col.setPadding(pad + SystemBars.left(), Ui.dp(this, glass ? 14 : 18) + SystemBars.top(),
                pad + SystemBars.right(), Ui.dp(this, 28) + SystemBars.bottom());

        TextView back = Ui.tv(this, "← " + tr("返回", "返回", "Back"), 13, p.textSub);
        back.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 10));
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        if (glass) GlassPages.legible(this, p, back);
        col.addView(back);

        TextView big = Ui.tv(this, tr("注销账号", "註銷帳號", "Delete account"), 24, 0xFFFF5A5A, true);
        if (glass) GlassPages.legible(this, p, big);
        col.addView(big);
        TextView sub = Ui.tv(this, tr("注销的是 " + id + " 这一个账号，不是整个软件。",
                        "註銷的是 " + id + " 這一個帳號，不是整個軟體。",
                        "This deletes the account " + id + ", not the app."),
                12, p.textSub);
        sub.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 12));
        if (glass) GlassPages.legible(this, p, sub);
        col.addView(sub);

        /* 云端 */
        LinearLayout cloud = card();
        cloud.addView(Ui.tv(this, tr("云端会清掉的", "雲端會清掉的", "Removed from the cloud"), 15, p.text, true));
        cloud.addView(item(tr("名片：名称、头像、简介、个人标签", "名片：名稱、頭像、簡介、個人標籤",
                "Card: name, avatar, bio, personal tags")));
        cloud.addView(item(tr("收藏、推荐、网页收藏、浏览记录四栏", "收藏、推薦、網頁收藏、瀏覽記錄四欄",
                "All four sections: favourites, recommendations, web saves, history")));
        cloud.addView(item(tr("称号、在线状态、下载与安装统计", "稱號、線上狀態、下載與安裝統計",
                "Title, online status, download and install counts")));
        cloud.addView(item(tr("用户目录里这个 ID 的条目（别人搜不到你）", "使用者目錄裡這個 ID 的條目（別人搜不到你）",
                "Your entry in the user directory (nobody can find you)")));
        cloud.addView(item(tr("清完之后这个 ID 只在云端留一条「已注销」标签，给管理层核对", "清完之後這個 ID 只在雲端留一條「已註銷」標籤，給管理層核對",
                "After clearing, only a single 已注销 tag remains for management to check")));
        col.addView(cloud);
        col.addView(Ui.spacer(this, 12));

        /* 本机 */
        LinearLayout local = card();
        local.addView(Ui.tv(this, tr("本机会清掉的", "本機會清掉的", "Removed from this device"), 15, p.text, true));
        local.addView(item(tr("这个账号的密码、指纹开关", "這個帳號的密碼、指紋開關", "This account's password and fingerprint switch")));
        local.addView(item(tr("名称、简介、头像、背景图、精选图片", "名稱、簡介、頭像、背景圖、精選圖片",
                "Name, bio, avatar, background, highlight photos")));
        local.addView(item(tr("年龄验证记录（本来就只在本机）", "年齡驗證記錄（本來就只在本機）",
                "Age check record (local only anyway)")));
        col.addView(local);
        col.addView(Ui.spacer(this, 12));

        /* 不会动 */
        LinearLayout keep = card();
        keep.addView(Ui.tv(this, tr("不会动的", "不會動的", "Left untouched"), 15, p.text, true));
        keep.addView(item(tr("应用库（百万条数据、图标、库包）", "應用庫（百萬條資料、圖標、庫包）",
                "The app library (millions of entries, icons, package)")));
        keep.addView(item(tr("软件设置、风格、语言、插件", "軟體設定、風格、語言、外掛", "App settings, style, language, plugins")));
        keep.addView(item(tr("这台手机上的其他账号", "這台手機上的其他帳號", "Other accounts on this phone")));
        col.addView(keep);
        col.addView(Ui.spacer(this, 14));

        TextView warn = Ui.tv(this, tr("注销后这个 ID 不能再用：手机上还有别的账号，会随机切到其中一个接着用；只剩这一个账号时，会给你一个新 ID，要先走一遍注册/登录才能继续在云端用。云端留下的「已注销」标签和账本记录，只有管理层进「已注销用户」页手动清掉才会彻底消失。",
                        "註銷後這個 ID 不能再使用：手機上還有別的帳號，會隨機切到其中一個接著用；只剩這一個帳號時，會給你一個新 ID，要先走一遍註冊/登入才能在雲端繼續用。雲端留下的「已註銷」標籤和帳本記錄，只有管理層進「已註銷使用者」頁手動清掉才會徹底消失。",
                        "This ID cannot be used again: if other accounts exist on the phone the app switches to one of them at random; if it was the only one you get a new ID that must be registered or logged in before cloud use. The 已注销 tag and ledger entry stay until management clears them."),
                11.5f, 0xFFFF5A5A);
        warn.setLineSpacing(Ui.dp(this, 3), 1f);
        if (glass) GlassPages.legible(this, p, warn);
        col.addView(warn);
        col.addView(Ui.spacer(this, 10));

        /* 勾选「我已知晓」：不勾不给点 */
        final boolean[] ack = {false};
        LinearLayout ackRow = Ui.row(this);
        ackRow.setGravity(Gravity.CENTER_VERTICAL);
        ackRow.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
        final CheckBox box = new CheckBox(this);
        try { box.setButtonTintList(android.content.res.ColorStateList.valueOf(0xFFFF5A5A)); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "WipeActivity"); }
        ackRow.addView(box);
        TextView ackText = Ui.tv(this, tr("我已知晓：注销后无法恢复，云端的这些内容会一起清掉",
                        "我已知曉：註銷後無法復原，雲端的這些內容會一起清掉",
                        "I understand: this cannot be undone and those cloud items are removed too"),
                12, p.text);
        ackText.setPadding(Ui.dp(this, 2), 0, 0, 0);
        if (glass) GlassPages.legible(this, p, ackText);
        ackRow.addView(ackText);
        col.addView(ackRow);
        box.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { ack[0] = box.isChecked(); }
        });

        /* 第一道：点按钮 */
        final TextView go = Ui.tv(this, tr("注销这个账号", "註銷這個帳號", "Delete this account"),
                14.5f, 0xFFFFFFFF, true);
        go.setGravity(Gravity.CENTER);
        go.setPadding(0, Ui.dp(this, 13), 0, Ui.dp(this, 13));
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(0xFFFF5A5A);
        gd.setCornerRadius(Ui.dp(this, 14));
        go.setBackground(gd);
        go.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (!ack[0]) {
                    Toast.makeText(WipeActivity.this, tr("先勾选上面的「我已知晓」",
                            "先勾選上面的「我已知曉」", "Tick the acknowledgement first"), Toast.LENGTH_SHORT).show();
                    return;
                }
                if (busy) return;
                confirmTwice(id);
            }
        });
        col.addView(go);

        scroll.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return root;
    }

    /** 第二道：弹窗问「是否真的要注销」，点了才真删。 */
    private void confirmTwice(final String id) {
        final android.app.Dialog[] hold = new android.app.Dialog[1];
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, tr("是否真的要注销？", "是否真的要註銷？", "Really delete this account?")));
        body.addView(Sheet.note(this, p, tr("这一步之后收不回来：云端名片、四栏、称号、统计一起清空，本机这个账号的密码和资料也删掉。",
                "這一步之後收不回來：雲端名片、四欄、稱號、統計一起清空，本機這個帳號的密碼和資料也刪掉。",
                "This cannot be undone: the card, the four sections, title and counts are cleared, and this device forgets the account.")));
        LinearLayout no = Sheet.row(this, p, tr("先不注销", "先不註銷", "Keep the account"), null, p.textSub);
        body.addView(no);
        LinearLayout yes = Sheet.row(this, p, tr("真的注销", "真的註銷", "Delete it"), null, 0xFFFF5A5A);
        body.addView(yes);
        hold[0] = Sheet.show(this, p, body);
        final android.app.Dialog d = hold[0];
        no.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { d.dismiss(); }
        });
        yes.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                d.dismiss();
                runWipe(id);
            }
        });
    }

    private void runWipe(final String id) {
        busy = true;
        /* 注销之前先看清手机上还有没有别的账号：有就随机切过去，一个都没有才换新 ID */
        final java.util.List<String> others = otherAccounts(id);
        final android.app.Dialog[] wait = new android.app.Dialog[1];
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, tr("正在注销…", "正在註銷…", "Deleting…")));
        /* 转圈：清云端要连好几台服务器，只写一行字很容易被当成卡死 */
        LinearLayout spinRow = Ui.row(this);
        spinRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        spinRow.addView(Spin.of(this, p, 18, Spin.colorOf(this, p)));
        spinRow.addView(Ui.hspacer(this, 8));
        spinRow.addView(Ui.tv(this, tr("正在清云端数据…", "正在清雲端資料…", "Clearing cloud data…"),
                12, p.textSub));
        body.addView(spinRow);
        body.addView(Sheet.note(this, p, tr("正在清云端名片、四栏、称号和统计；清完就把本机这个账号忘掉。",
                "正在清雲端名片、四欄、稱號和統計；清完就把本機這個帳號忘掉。",
                "Clearing the card, sections, title and counts in the cloud, then forgetting the account here.")));
        wait[0] = Sheet.showUntracked(this, body);
        /* 云端正在清东西时按返回：这一步不能被退掉，否则线程还在跑、页面已经没了。
           登记成一层，返回先吃掉；框关掉后这一层自己失效。 */
        final com.clearblue.furrygamehub.ui.BackStack.Layer layer =
                new com.clearblue.furrygamehub.ui.BackStack.Layer() {
                    @Override public boolean back() {
                        return wait[0] != null && wait[0].isShowing();
                    }
                };
        com.clearblue.furrygamehub.ui.BackStack.push(layer);
        try {
            wait[0].setOnDismissListener(new android.content.DialogInterface.OnDismissListener() {
                @Override public void onDismiss(android.content.DialogInterface d) {
                    com.clearblue.furrygamehub.ui.BackStack.pop(layer);
                }
            });
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "WipeActivity"); }
        new Thread(new Runnable() {
            @Override public void run() {
                final String err = Wipe.selfWipe(WipeActivity.this, id);
                /* 云端清成什么样都继续清本机：用户按的是「注销」，账号必须在本机消失 */
                try { CloudCard.wipeMine(WipeActivity.this, null); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "WipeActivity"); }
                try { Account.remove(WipeActivity.this, id); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "WipeActivity"); }
                try { ProfileStore.dropAccount(WipeActivity.this, id); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "WipeActivity"); }
                try { AgeCheck.clear(WipeActivity.this, id); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "WipeActivity"); }
                /* 还有别的账号就随机切过去；没有才发一个新的 */
                final String fresh = others.isEmpty() ? freshId() : others.get(
                        new java.util.Random().nextInt(others.size()));
                try {
                    if (others.isEmpty()) {
                        /* 新 ID 还没设密码：先把「要注册」立起来，回主页就弹注册表 */
                        ProfileStore.setId(WipeActivity.this, fresh);
                        ProfileStore.touch(WipeActivity.this);
                        Account.activate(WipeActivity.this, fresh);
                        getSharedPreferences("fgh_profile", MODE_PRIVATE)
                                .edit().putBoolean("need_register", true).apply();
                    } else {
                        /* 切到剩下的那个账号，它原本的密码/指纹一律照旧 */
                        Account.activate(WipeActivity.this, fresh);
                        ProfileStore.setId(WipeActivity.this, fresh);
                    }
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "WipeActivity"); }
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (wait[0] != null) wait[0].dismiss();
                        busy = false;
                        String tail = others.isEmpty()
                                ? tr("；新 ID：" + fresh + "，得先设个密码（重新注册）才能继续在云端用",
                                "；新 ID：" + fresh + "，得先設個密碼（重新註冊）才能繼續在雲端用",
                                " New ID: " + fresh + " — set a password (register again) before using the cloud")
                                : tr("；已随机切到这台手机上的另一个账号：" + fresh,
                                "；已隨機切到這台手機上的另一個帳號：" + fresh,
                                " Switched to another account on this phone: " + fresh);
                        Toast.makeText(WipeActivity.this, (err == null
                                        ? tr("已注销，云端内容清空了", "已註銷，雲端內容清空了",
                                        "Deleted; cloud content cleared")
                                        : tr("本机已注销；云端没清干净：" + err,
                                        "本機已註銷；雲端沒清乾淨：" + err,
                                        "Deleted here; cloud not fully cleared: " + err))
                                        + tail,
                                Toast.LENGTH_LONG).show();
                        try {
                            Intent it = new Intent(WipeActivity.this,
                                    com.clearblue.furrygamehub.core.MainActivity.class);
                            /* 清掉整个任务栈再开：否则旧的主界面还在栈里被复用，
                               新 ID 只写进了配置，界面还是旧账号的样子，看着像「没注销」 */
                            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                            startActivity(it);
                        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "WipeActivity"); }
                        finish();
                    }
                });
            }
        }).start();
    }

    /** 手机上除了这个 ID 之外的账号。 */
    private java.util.List<String> otherAccounts(String id) {
        java.util.List<String> out = new java.util.ArrayList<>();
        org.json.JSONArray all = Account.all(this);
        for (int i = 0; i < all.length(); i++) {
            org.json.JSONObject o = all.optJSONObject(i);
            if (o == null) continue;
            String other = o.optString("id", "");
            if (other.length() > 0 && !other.equals(id) && !out.contains(other)) out.add(other);
        }
        return out;
    }

    /** 换一个本机没用过的新 ID；规则跟注册页一致：四位字母 + 十位数字。 */
    private String freshId() {
        java.util.HashSet<String> used = new java.util.HashSet<String>();
        org.json.JSONArray all = Account.all(this);
        for (int i = 0; i < all.length(); i++) {
            org.json.JSONObject o = all.optJSONObject(i);
            if (o != null) used.add(o.optString("id"));
        }
        for (int k = 0; k < 60; k++) {
            String cand = ProfileStore.newId();
            if (cand.length() >= 12 && !used.contains(cand)) return cand;
        }
        return ProfileStore.newId() + "x";
    }

    private LinearLayout card() {
        LinearLayout box = Ui.col(this);
        box.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
        if (glass) box.setBackground(GlassStyle.panel(this, 20));
        else box.setBackground(Ui.bg(this, p.surface, 18));
        return box;
    }

    private TextView item(String text) {
        TextView t = Ui.tv(this, "· " + text, 12, p.textSub);
        t.setPadding(0, Ui.dp(this, 5), 0, 0);
        t.setLineSpacing(Ui.dp(this, 2), 1f);
        if (glass) GlassPages.legible(this, p, t);
        return t;
    }
}
