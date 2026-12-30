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
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;

/**
 * 更新锁（管理层）：默认锁着——谁点检测更新都只会看到「已经是最新版本」。
 *
 * 打开「全员更新」→ 所有人才查得到新版；
 * 或者只把某个账号加进邀请名单 → 只有那台手机能更新。
 * 名单和开关存在 MQTT 保留消息 fgh/ulock/v1，每台 broker 各一份。
 */
public class UpdateLockActivity extends Activity {

    public static void open(Activity from) {
        from.startActivity(new Intent(from, UpdateLockActivity.class));
    }

    private Palette p;
    private boolean glass;
    private BounceScrollView scroll;
    private GlassParallax parallax;
    private LinearLayout col;
    private LinearLayout box;
    private Spin spin;
    private TextView state;

    private boolean on;
    /* 版本上限：0 = 跟随最新；>0 时所有人检测更新都停在这一版 */
    private int capCode;
    private String capName = "";
    private String capUrl = "";
    /* 备用下载地址（云盘链接）：CDN 直连不通时，更新弹窗里给出这条让人用浏览器自己下 */
    private String fbUrl = "";
    private String fbPwd = "";
    private ArrayList<String> ids = new ArrayList<String>();
    private boolean loaded;

    @Override protected void onCreate(Bundle s0) {
        super.onCreate(s0);
        try { AppLog.init(getApplicationContext()); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "UpdateLockActivity"); }
        applyTheme();
        p = Palette.of(this);
        LayoutCfg cfg = LayoutCfg.compute(this);
        Ui.setScale(cfg.textScale * LocaleHelper.fontFactor(this));
        setContentView(build());
        com.clearblue.furrygamehub.ui.GlassLayer.attach(this);
        load();
    }

    @Override public void onConfigurationChanged(android.content.res.Configuration nc) {
        super.onConfigurationChanged(nc);
        try { recreate(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "UpdateLockActivity"); }
    }

    @Override protected void onResume() {
        super.onResume();
        if (parallax != null) parallax.start();
        if (glass && scroll != null) {
            GlassWallpaperView.resync(this);
            GlassPageCapture.resumePage(this, scroll);
        }
    }

    @Override protected void onPause() {
        if (parallax != null) parallax.stop();
        if (glass) GlassPageCapture.setActive(false);
        super.onPause();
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
        FrameLayout root = new FrameLayout(this);
        if (!SpringStyle.paintPaper(this, root)) root.setBackgroundColor(p.bg);
        if (glass) {
            FrameLayout backdrop = new FrameLayout(this);
            backdrop.setClipChildren(false);
            backdrop.addView(new GlassWallpaperView(this, WallpaperStore.resolve(this)),
                    new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT));
            backdrop.addView(new GlassSheenView(this),
                    new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT));
            root.addView(backdrop, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            parallax = new GlassParallax(this, backdrop);
        } else {
            parallax = null;
        }

        scroll = new BounceScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);
        col = Ui.col(this);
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

        TextView bigTitle = Ui.tv(this, tr("更新锁", "更新鎖", "Update lock"), 24, p.text, true);
        if (glass) GlassPages.legible(this, p, bigTitle);
        col.addView(bigTitle);

        TextView note = Ui.tv(this, tr("默认锁着：没解锁的账号点检测更新，只会看到「已经是最新版本」。可以给所有人开，也可以只放行名单里的账号。",
                        "預設鎖著：沒解鎖的帳號點檢測更新，只會看到「已經是最新版本」。可以給所有人開，也可以只放行名單裡的帳號。",
                        "Locked by default: unlocked accounts only ever see \"already the latest\". Open it for everyone, or allow just the listed accounts."),
                12, p.textSub);
        note.setLineSpacing(Ui.dp(this, 3), 1f);
        note.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 10));
        if (glass) GlassPages.legible(this, p, note);
        col.addView(note);

        LinearLayout stat = Ui.row(this);
        stat.setGravity(Gravity.CENTER_VERTICAL);
        spin = new Spin(this, Spin.colorOf(this, p), 2.2f);
        spin.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 14), Ui.dp(this, 14)));
        spin.setVisibility(View.GONE);
        stat.addView(spin);
        state = Ui.tv(this, "", 11.5f, p.textSub);
        state.setPadding(Ui.dp(this, 8), 0, 0, 0);
        stat.addView(state, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(stat);

        box = Ui.col(this);
        col.addView(box);

        scroll.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return root;
    }

    private void load() {
        if (spin != null) spin.setVisibility(View.VISIBLE);
        state.setText(tr("正在读更新锁（Gitee 优先）…", "正在讀更新鎖（Gitee 優先）…", "Reading the lock (Gitee first)…"));
        new Thread(new Runnable() {
            @Override public void run() {
                JSONObject o = null;
                try { o = UpdateLock.refresh(UpdateLockActivity.this); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "UpdateLockActivity"); }
                final JSONObject got = o;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        on = got != null ? got.optInt("on", 0) == 1 : UpdateLock.cachedOpen(UpdateLockActivity.this);
                        ids = new ArrayList<String>();
                        JSONArray arr = got != null ? got.optJSONArray("ids") : null;
                        if (arr != null) {
                            for (int i = 0; i < arr.length(); i++) {
                                String s = arr.optString(i, "");
                                if (s.length() > 0 && !ids.contains(s)) ids.add(s);
                            }
                        } else {
                            ids.addAll(UpdateLock.cachedInvited(UpdateLockActivity.this));
                        }
                        capCode = got != null ? Math.max(0, got.optInt("cap", 0)) : UpdateLock.capCode(UpdateLockActivity.this);
                        capName = got != null ? got.optString("cname", "") : UpdateLock.capName(UpdateLockActivity.this);
                        capUrl = got != null ? got.optString("curl", "") : UpdateLock.capUrl(UpdateLockActivity.this);
                        if (capCode <= 0 || capUrl.length() == 0) { capCode = 0; capName = ""; capUrl = ""; }
                        fbUrl = UpdateLock.fallbackUrl(UpdateLockActivity.this);
                        fbPwd = UpdateLock.fallbackPwd(UpdateLockActivity.this);
                        loaded = true;
                        if (spin != null) spin.setVisibility(View.GONE);
                        state.setText(got == null
                                ? tr("Gitee 和云端都没读到，显示的是本机上次保存的状态", "沒連上雲端，顯示的是本機上次儲存的狀態",
                                "Cloud unreachable; showing the last saved state")
                                : tr("已读到最新状态 · " + When.stamp(UpdateLock.cachedAt(UpdateLockActivity.this)),
                                "已讀到雲端狀態 · " + When.stamp(UpdateLock.cachedAt(UpdateLockActivity.this)),
                                "Loaded · " + When.stamp(UpdateLock.cachedAt(UpdateLockActivity.this))));
                        render();
                    }
                });
            }
        }).start();
    }

    private void render() {
        box.removeAllViews();

        LinearLayout card1 = card();
        LinearLayout top = Ui.row(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView t1 = Ui.tv(this, tr("全员更新", "全員更新", "Update for everyone"), 15, p.text, true);
        top.addView(t1, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final TextView sw = Ui.tv(this, on ? tr("已开启", "已開啟", "On") : tr("已锁定", "已鎖定", "Locked"),
                12.5f, on ? p.primary : p.textSub, true);
        sw.setPadding(Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 6));
        sw.setBackground(Ui.bg(this, on ? p.chipBg : p.surfaceAlt, 12));
        top.addView(sw);
        card1.addView(top);
        TextView sub1 = Ui.tv(this, tr("开着：所有人都能查到新版本；关着：只有下面名单里的账号能更新。",
                        "開著：所有人都能查到新版本；關著：只有下面名單裡的帳號能更新。",
                        "On: everyone can update. Off: only the listed accounts can."),
                11.5f, p.textSub);
        sub1.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 8));
        card1.addView(sub1);
        TextView toggle = pill(on ? tr("关掉全员更新", "關掉全員更新", "Turn off")
                : tr("开启全员更新", "開啟全員更新", "Turn on"), true);
        toggle.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                on = !on;
                render();
            }
        });
        card1.addView(toggle);
        box.addView(card1);

        LinearLayout card2 = card();
        card2.addView(Ui.tv(this, tr("邀请更新名单（" + ids.size() + " 人）", "邀請更新名單（" + ids.size() + " 人）",
                "Invited accounts (" + ids.size() + ")"), 15, p.text, true));
        TextView sub2 = Ui.tv(this, tr("加进来的账号就算全員锁着也能查更新、装新版。",
                        "加進來的帳號就算全員鎖著也能查更新、裝新版。",
                        "Listed accounts can check and install updates even while everyone else is locked."),
                11.5f, p.textSub);
        sub2.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 8));
        card2.addView(sub2);

        if (ids.isEmpty()) {
            card2.addView(Ui.tv(this, tr("还没有邀请任何人。", "還沒有邀請任何人。", "Nobody invited yet."),
                    12, p.textSub));
        } else {
            for (int i = 0; i < ids.size(); i++) {
                final String id = ids.get(i);
                LinearLayout row = Ui.row(this);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
                TextView who = Ui.tv(this, id, 12.5f, p.text);
                row.addView(who, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                TextView del = Ui.tv(this, tr("移除", "移除", "Remove"), 11.5f, p.primary, true);
                del.setPadding(Ui.dp(this, 10), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4));
                del.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        ids.remove(id);
                        render();
                    }
                });
                row.addView(del);
                card2.addView(row);
            }
        }

        final EditText input = new EditText(this);
        input.setHint(tr("输入账号 ID，例如 bCba4644406025", "輸入帳號 ID，例如 bCba4644406025",
                "Account ID, e.g. bCba4644406025"));
        input.setTextSize(12.5f);
        input.setSingleLine(true);
        input.setTextColor(p.text);
        input.setHintTextColor(p.textSub);
        input.setBackground(Ui.bg(this, p.surfaceAlt, 10));
        input.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ilp.topMargin = Ui.dp(this, 10);
        card2.addView(input, ilp);

        LinearLayout addRow = Ui.row(this);
        addRow.setGravity(Gravity.CENTER_VERTICAL);
        addRow.setPadding(0, Ui.dp(this, 8), 0, 0);
        TextView add = pill(tr("按 ID 邀请", "按 ID 邀請", "Invite by ID"), false);
        add.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String s = input.getText() == null ? "" : input.getText().toString().trim();
                if (s.length() == 0) {
                    Toast.makeText(UpdateLockActivity.this,
                            tr("先填一个账号 ID", "先填一個帳號 ID", "Enter an account ID first"),
                            Toast.LENGTH_SHORT).show();
                    return;
                }
                if (!ids.contains(s)) ids.add(s);
                input.setText("");
                render();
            }
        });
        addRow.addView(add);
        addRow.addView(Ui.hspacer(this, 8));
        TextView pick = pill(tr("从用户列表挑", "從使用者列表挑", "Pick from users"), false);
        pick.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { pickSheet(); }
        });
        addRow.addView(pick);
        card2.addView(addRow);
        box.addView(card2);

        LinearLayout card3 = card();
        TextView save = pill(tr("保存（Gitee 优先）", "儲存（Gitee 優先）", "Save (Gitee first)"), true);
        save.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { save(v); }
        });
        card3.addView(save);
        TextView hint = Ui.tv(this, tr("保存后，被锁住的账号最多一分钟内就不会再收到更新提示；已打开更新页的，装完才会没有。",
                        "儲存後，被鎖住的帳號最多一分鐘內就不會再收到更新提示；已開啟更新頁的，裝完才會沒有。",
                        "After saving, locked accounts stop seeing update prompts within a minute."),
                11, p.textSub);
        hint.setPadding(0, Ui.dp(this, 8), 0, 0);
        card3.addView(hint);
        box.addView(card3);

        /* ── 版本上限：全部更新到哪一版 ── */
        LinearLayout cardCap = card();
        cardCap.addView(Ui.tv(this, tr("全部更新到哪一版", "全部更新到哪一版", "Everyone updates to"), 15, p.text, true));
        TextView capNow = Ui.tv(this, capCode > 0
                        ? tr("当前锁定：" + capName + "（" + capCode + "）",
                        "目前鎖定：" + capName + "（" + capCode + "）",
                        "Locked to " + capName + " (" + capCode + ")")
                        : tr("当前：跟随最新", "目前：跟隨最新", "Now: follow latest"),
                12.5f, p.primary, true);
        capNow.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 4));
        cardCap.addView(capNow);
        TextView capSub = Ui.tv(this, tr("定下来之后，所有人点检测更新只会看到这一版，也只能更新到这一版；之后再发新版都不会越过它。"
                                + "要放开就把下面选成「跟随最新」，或者换到下一版。",
                        "定下來之後，所有人點檢測更新只會看到這一版，也只能更新到這一版；之後再發新版都不會越過它。"
                                + "要放開就把下面選成「跟隨最新」，或者換到下一版。",
                        "Once set, everyone's update check stops at this version and can only install this one; "
                                + "later releases stay hidden until you switch back to follow-latest or pick the next version."),
                11.5f, p.textSub);
        capSub.setPadding(0, 0, 0, Ui.dp(this, 8));
        cardCap.addView(capSub);

        LinearLayout capRow = Ui.row(this);
        capRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView capPick = pill(tr("选一个版本…", "選一個版本…", "Pick a version"), true);
        capPick.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { versionSheet(); }
        });
        capRow.addView(capPick);
        capRow.addView(Ui.hspacer(this, 8));
        TextView capFree = pill(tr("跟随最新", "跟隨最新", "Follow latest"), false);
        capFree.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                capCode = 0;
                capName = "";
                capUrl = "";
                render();
                Toast.makeText(UpdateLockActivity.this,
                        tr("已改成跟随最新，记得点最下面的保存", "已改成跟隨最新，記得點最下面的儲存",
                                "Set to follow latest — remember to tap Save"), Toast.LENGTH_SHORT).show();
            }
        });
        capRow.addView(capFree);
        cardCap.addView(capRow);
        box.addView(cardCap);

        /* ── 备用下载地址（CDN 挂了时的兜底）── */
        LinearLayout cardFb = card();
        cardFb.addView(Ui.tv(this, tr("备用下载地址", "備用下載位址", "Backup download link"), 15, p.text, true));
        TextView fbSub = Ui.tv(this, tr("填一条云盘直链。它不参与自动下载，只在「发现新版本」的弹窗里多出一行可点的链接——"
                                + "CDN 短链下不动的时候，点它用浏览器自己去下。留空等于不设。",
                        "填一條雲盤直鏈。它不參與自動下載，只在「發現新版本」的彈窗裡多出一行可點的連結——"
                                + "CDN 短鏈下不動的時候，點它用瀏覽器自己去下。留空等於不設。",
                        "A cloud-drive link. It is not auto-downloaded; the update sheet just shows a tappable line, "
                                + "so people can grab the APK in a browser when the CDN stalls. Leave empty to unset."),
                11.5f, p.textSub);
        fbSub.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 8));
        cardFb.addView(fbSub);

        /* 不用重新打包的那条路：改仓库里的 v/backup.json 就行，这里只做状态显示 */
        final TextView fbFile = Ui.tv(this, tr("仓库文件 v/backup.json：读取中…",
                "倉庫檔案 v/backup.json：讀取中…", "Repo file v/backup.json: reading…"),
                11.5f, p.textSub);
        fbFile.setPadding(0, 0, 0, Ui.dp(this, 6));
        cardFb.addView(fbFile);
        final Runnable showFile = new Runnable() {
            @Override public void run() {
                String u = Updater.fileBackupUrl(UpdateLockActivity.this);
                String fpw = Updater.fileBackupPwd(UpdateLockActivity.this);
                String uShown = u + (fpw.length() == 0 ? "" : " · 提取码 " + fpw);
                fbFile.setText(u.length() == 0
                        ? tr("仓库文件 v/backup.json：没设（客户端就不会显示备用链接）",
                             "倉庫檔案 v/backup.json：沒設（客戶端就不會顯示備用連結）",
                             "Repo file v/backup.json: not set (clients show no backup link)")
                        : tr("仓库文件 v/backup.json：" + uShown + "（改这个文件不用重新打包，填的这条比上面那条优先级低）",
                             "倉庫檔案 v/backup.json：" + uShown + "（改這個檔案不用重新打包，填的這條比上面那條優先級低）",
                             "Repo file v/backup.json: " + uShown + " (editing it needs no rebuild; it is used only when the field above is empty)"));
            }
        };
        showFile.run();
        Updater.fetchBackup(this, showFile);

        final EditText fbi = new EditText(this);
        fbi.setHint(tr("https://…（云盘分享链接）", "https://…（雲盤分享連結）", "https://… (cloud drive link)"));
        fbi.setText(fbUrl);
        fbi.setTextSize(12.5f);
        fbi.setSingleLine(true);
        fbi.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
        fbi.setTextColor(p.text);
        fbi.setHintTextColor(p.textSub);
        fbi.setBackground(Ui.bg(this, p.surfaceAlt, 10));
        fbi.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
        cardFb.addView(fbi);
        fbi.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(android.text.Editable e) {
                fbUrl = e == null ? "" : e.toString().trim();
            }
        });

        TextView pwdLabel = Ui.tv(this, tr("云盘提取码 / 密码（留空＝没有密码）",
                "雲盤提取碼 / 密碼（留空＝沒有密碼）", "Cloud passcode (empty = none)"),
                11.5f, p.textSub);
        pwdLabel.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 4));
        cardFb.addView(pwdLabel);
        final EditText pwi = new EditText(this);
        pwi.setHint(tr("留空就是不用密码", "留空就是不用密碼", "Leave empty if none"));
        pwi.setText(fbPwd);
        pwi.setTextSize(12.5f);
        pwi.setSingleLine(true);
        pwi.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
        pwi.setTextColor(p.text);
        pwi.setHintTextColor(p.textSub);
        pwi.setBackground(Ui.bg(this, p.surfaceAlt, 10));
        pwi.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
        cardFb.addView(pwi);
        pwi.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(android.text.Editable e) {
                fbPwd = e == null ? "" : e.toString().trim();
            }
        });

        LinearLayout fbRow = Ui.row(this);
        fbRow.setPadding(0, Ui.dp(this, 8), 0, 0);
        TextView fbClear = pill(tr("清空（不设）", "清空（不設）", "Clear"), false);
        fbClear.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                fbUrl = "";
                fbPwd = "";
                fbi.setText("");
                pwi.setText("");
            }
        });
        fbRow.addView(fbClear);
        cardFb.addView(fbRow);
        box.addView(cardFb);

        /* ── 最低版本（强制更新）── */
        LinearLayout card4 = card();
        card4.addView(Ui.tv(this, tr("最低版本（强制）", "最低版本（強制）", "Minimum version (enforced)"),
                15, p.text, true));
        TextView mv = Ui.tv(this, tr("当前要求：" + MinVersion.label(this), "目前要求：" + MinVersion.label(this),
                "Required now: " + MinVersion.label(this)), 12.5f, p.primary, true);
        mv.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 4));
        card4.addView(mv);
        TextView msub = Ui.tv(this, tr("低于这个版本的手机进软件会被挡住，只能更新或退出；管理层自己不受限。填 0 等于取消要求。",
                        "低於這個版本的手機會被擋住，只能更新或退出；管理層自己不受限。填 0 等於取消要求。",
                        "Phones below it are blocked until they update. Management is exempt. 0 means no requirement."),
                11.5f, p.textSub);
        msub.setPadding(0, 0, 0, Ui.dp(this, 8));
        card4.addView(msub);

        final EditText mi = new EditText(this);
        mi.setHint(tr("versionCode，例如 813", "versionCode，例如 813", "versionCode, e.g. 813"));
        mi.setText(MinVersion.cached(this) > 0 ? String.valueOf(MinVersion.cached(this)) : "");
        mi.setTextSize(12.5f);
        mi.setSingleLine(true);
        mi.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        mi.setTextColor(p.text);
        mi.setHintTextColor(p.textSub);
        mi.setBackground(Ui.bg(this, p.surfaceAlt, 10));
        mi.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
        card4.addView(mi);

        LinearLayout mvRow = Ui.row(this);
        mvRow.setGravity(Gravity.CENTER_VERTICAL);
        mvRow.setPadding(0, Ui.dp(this, 8), 0, 0);
        TextView push = pill(tr("下发", "下發", "Publish"), true);
        push.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String t = mi.getText() == null ? "" : mi.getText().toString().trim();
                int code;
                try { code = t.isEmpty() ? 0 : Integer.parseInt(t); } catch (Throwable x) { code = -1; }
                if (code < 0) {
                    Toast.makeText(UpdateLockActivity.this, tr("填个数字版本号", "填個數字版本號", "Enter a numeric code"),
                            Toast.LENGTH_SHORT).show();
                    return;
                }
                final int fCode = code;
                state.setText(tr("正在下发最低版本…", "正在下發最低版本…", "Publishing the minimum version…"));
                if (spin != null) spin.setVisibility(View.VISIBLE);
                MinVersion.publish(UpdateLockActivity.this, fCode, new CloudCard.Done() {
                    @Override public void ok(final String msg) {
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                if (spin != null) spin.setVisibility(View.GONE);
                                state.setText("");
                                Toast.makeText(UpdateLockActivity.this, msg, Toast.LENGTH_LONG).show();
                                render();
                            }
                        });
                    }
                    @Override public void fail(final String msg) {
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                if (spin != null) spin.setVisibility(View.GONE);
                                state.setText("");
                                Toast.makeText(UpdateLockActivity.this, msg, Toast.LENGTH_LONG).show();
                            }
                        });
                    }
                });
            }
        });
        mvRow.addView(push);
        mvRow.addView(Ui.hspacer(this, 8));
        TextView useLatest = pill(tr("用云端最新版", "用雲端最新版", "Use cloud latest"), false);
        useLatest.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                state.setText(tr("正在问云端最新版本…", "正在問雲端最新版本…", "Asking the cloud for the latest…"));
                if (spin != null) spin.setVisibility(View.VISIBLE);
                Updater.check(UpdateLockActivity.this, new Updater.Check() {
                    @Override public void done(final JSONObject latest, final String err) {
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                if (spin != null) spin.setVisibility(View.GONE);
                                state.setText("");
                                if (latest == null) {
                                    Toast.makeText(UpdateLockActivity.this, tr("查不到：" + err, "查不到：" + err,
                                            "Cannot reach: " + err), Toast.LENGTH_LONG).show();
                                    return;
                                }
                                int code = latest.optInt("code", latest.optInt("versionCode", 0));
                                if (code <= 0) {
                                    Toast.makeText(UpdateLockActivity.this, tr("云端没给版本号", "雲端沒給版本號",
                                            "The cloud gave no code"), Toast.LENGTH_LONG).show();
                                    return;
                                }
                                mi.setText(String.valueOf(code));
                                Toast.makeText(UpdateLockActivity.this,
                                        tr("已填好 " + code + "，点「下发」生效", "已填好 " + code + "，點「下發」生效",
                                                "Filled " + code + "; tap Publish to apply"), Toast.LENGTH_LONG).show();
                            }
                        });
                    }
                });
            }
        });
        mvRow.addView(useLatest);
        mvRow.addView(Ui.hspacer(this, 8));
        TextView cancelMin = pill(tr("取消要求", "取消要求", "Clear"), false);
        cancelMin.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (spin != null) spin.setVisibility(View.VISIBLE);
                state.setText(tr("正在取消…", "正在取消…", "Clearing…"));
                MinVersion.publish(UpdateLockActivity.this, 0, new CloudCard.Done() {
                    @Override public void ok(final String msg) {
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                if (spin != null) spin.setVisibility(View.GONE);
                                state.setText("");
                                Toast.makeText(UpdateLockActivity.this, msg, Toast.LENGTH_LONG).show();
                                render();
                            }
                        });
                    }
                    @Override public void fail(final String msg) {
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                if (spin != null) spin.setVisibility(View.GONE);
                                state.setText("");
                                Toast.makeText(UpdateLockActivity.this, msg, Toast.LENGTH_LONG).show();
                            }
                        });
                    }
                });
            }
        });
        mvRow.addView(cancelMin);
        card4.addView(mvRow);
        box.addView(card4);
    }

    /** 从云端用户列表里挑人加进邀请名单。 */
    /** 列历史版本让人挑一个当「全部更新到」的目标。 */
    private void versionSheet() {
        final LinearLayout sheet = Sheet.body(this, p);
        sheet.addView(Sheet.title(this, p, tr("更新到哪一版", "更新到哪一版", "Update to")));
        sheet.addView(Sheet.note(this, p, tr("清单来自发布记录（Gitee 优先）。挑一个之后要点最下面的保存才会下发。",
                "清單來自發布記錄（Gitee 優先）。挑一個之後要點最下面的儲存才會下發。",
                "The list comes from release records (Gitee first). Tap Save at the bottom to publish.")));
        final android.app.Dialog d = Sheet.show(this, p, sheet);
        final LinearLayout listBox = Ui.col(this);
        listBox.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
        sheet.addView(listBox);
        TextView loading = Ui.tv(this, tr("正在读版本清单…", "正在讀版本清單…", "Loading versions…"), 12, p.textSub);
        listBox.addView(loading);
        Updater.history(this, new Updater.Hist() {
            @Override public void done(JSONArray list) {
                listBox.removeAllViews();
                if (list == null || list.length() == 0) {
                    listBox.addView(Ui.tv(UpdateLockActivity.this,
                            tr("没读到版本清单。可以先用「最低版本」那一栏手填 versionCode。",
                                    "沒讀到版本清單。可以先用「最低版本」那一欄手填 versionCode。",
                                    "No release list. You can still type a versionCode under Minimum version."),
                            11.5f, p.textSub));
                    return;
                }
                for (int i = 0; i < list.length() && i < 60; i++) {
                    final JSONObject r = list.optJSONObject(i);
                    if (r == null) continue;
                    final int code = r.optInt("code", 0);
                    final String name = r.optString("name", "");
                    final String url = r.optString("url", "");
                    if (code <= 0 || url.length() == 0) continue;
                    boolean cur = code == capCode;
                    final LinearLayout row = Sheet.row(UpdateLockActivity.this, p,
                            (name.length() == 0 ? String.valueOf(code) : name) + "（" + code + "）"
                                    + (cur ? tr(" · 当前锁定", " · 目前鎖定", " · locked now") : ""),
                            r.optString("at", "").length() > 0 ? "" : "", p.text);
                    row.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            capCode = code;
                            capName = name;
                            capUrl = url;
                            Sheet.dismissTop(UpdateLockActivity.this);
                            render();
                            Toast.makeText(UpdateLockActivity.this,
                                    tr("已选 " + (name.length() == 0 ? code : name) + "，记得点最下面的保存",
                                            "已選 " + (name.length() == 0 ? code : name) + "，記得點最下面的儲存",
                                            "Picked " + (name.length() == 0 ? String.valueOf(code) : name) + " — tap Save"),
                                    Toast.LENGTH_SHORT).show();
                        }
                    });
                    listBox.addView(row);
                    listBox.addView(Ui.spacer(UpdateLockActivity.this, 4));
                }
            }
        });
        TextView close = pill(tr("关闭", "關閉", "Close"), false);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (d != null) d.dismiss(); }
        });
        LinearLayout wrap = Ui.row(this);
        wrap.setPadding(0, Ui.dp(this, 8), 0, 0);
        wrap.addView(close);
        sheet.addView(wrap);
    }

    private void pickSheet() {
        if (spin != null) spin.setVisibility(View.VISIBLE);
        state.setText(tr("正在拉用户列表…", "正在拉使用者列表…", "Loading users…"));
        CloudCard.mqListUsers(this, 60, new CloudCard.ListDone() {
            @Override public void ok(final JSONArray users) {
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (spin != null) spin.setVisibility(View.GONE);
                        state.setText("");
                        showPickSheet(users);
                    }
                });
            }
            @Override public void fail(final String msg) {
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (spin != null) spin.setVisibility(View.GONE);
                        state.setText(msg == null ? "" : msg);
                        Toast.makeText(UpdateLockActivity.this, msg == null ? "" : msg, Toast.LENGTH_SHORT).show();
                    }
                });
            }
            @Override public void note(String text) { }
            @Override public void status(String text, int kind) { }
        });
    }

    private void showPickSheet(JSONArray users) {
        LinearLayout sheet = Sheet.body(this, p);
        sheet.addView(Sheet.title(this, p, tr("从用户列表挑", "從使用者列表挑", "Pick users")));
        sheet.addView(Sheet.note(this, p, tr("可以一次勾多个；已注销的账号不列在这里。",
                "可以一次勾多個；已註銷的帳號不列在這裡。",
                "Select several at once. Cancelled accounts are not listed.")));
        /* 已注销 / 已彻底删除的一律不列出来 */
        java.util.Set<String> gone = Wipe.cachedGone(this);
        java.util.LinkedHashMap<String, String> pool = new java.util.LinkedHashMap<String, String>();
        if (users != null) {
            for (int i = 0; i < users.length(); i++) {
                JSONObject o = users.optJSONObject(i);
                if (o == null) continue;
                String id = o.optString("id", "");
                if (id.length() == 0) continue;
                if (o.optInt("kl", 0) == 1 || o.optInt("tomb", 0) == 1) continue;
                if (gone.contains(id)) continue;
                String n = o.optString("n", "");
                if (n.trim().length() == 0 || Wipe.TAG.equals(n)) n = id;
                pool.put(id, n);
            }
        }
        if (pool.isEmpty()) {
            sheet.addView(Sheet.note(this, p, tr("没有可选的账号：云端目录空着，或者剩下的人都已注销。",
                    "沒有可選的帳號：雲端目錄空著，或者剩下的人都已註銷。",
                    "No selectable accounts: the directory is empty, or everyone left has been cancelled.")));
        } else {
            android.widget.ScrollView sc = new android.widget.ScrollView(this);
            LinearLayout list = Ui.col(this);
            final java.util.LinkedHashSet<String> picked = new java.util.LinkedHashSet<String>();
            final TextView[] btnRef = new TextView[1];
            int n = 0;
            for (java.util.Map.Entry<String, String> e : pool.entrySet()) {
                if (n++ >= 200) break;
                final String id = e.getKey();
                final String name = e.getValue();
                final LinearLayout row = Sheet.row(this, p, name, id, p.text);
                if (ids.contains(id)) {
                    /* 已经在名单里的，点一下就是移出 */
                    row.setAlpha(0.55f);
                }
                row.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        if (ids.contains(id)) {
                            ids.remove(id);
                            picked.remove(id);
                            row.setAlpha(0.55f);
                            return;
                        }
                        if (picked.contains(id)) {
                            picked.remove(id);
                            row.setAlpha(1f);
                        } else {
                            picked.add(id);
                            row.setAlpha(1f);
                            row.setBackground(Ui.bg(UpdateLockActivity.this,
                                    p.chipBg, 12));
                        }
                        if (btnRef[0] != null) {
                            btnRef[0].setText(tr("加入所选（" + picked.size() + "）",
                                    "加入所選（" + picked.size() + "）",
                                    "Add selected (" + picked.size() + ")"));
                        }
                    }
                });
                list.addView(row);
            }
            sc.addView(list);
            sheet.addView(sc, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 360)));

            TextView addPicked = Ui.tv(this, tr("加入所选（0）", "加入所選（0）", "Add selected (0)"),
                    13, p.dark ? 0xFF07130F : 0xFFFFFFFF, true);
            addPicked.setGravity(Gravity.CENTER);
            addPicked.setPadding(0, Ui.dp(this, 11), 0, Ui.dp(this, 11));
            addPicked.setBackground(Ui.bg(this, p.primary, 12));
            LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            alp.topMargin = Ui.dp(this, 8);
            btnRef[0] = addPicked;
            sheet.addView(addPicked, alp);
            addPicked.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    for (String x : picked) if (!ids.contains(x)) ids.add(x);
                    Sheet.dismissTop(UpdateLockActivity.this);
                    render();
                }
            });
        }
        TextView cancel = Ui.tv(this, tr("关闭", "關閉", "Close"), 13, p.textSub, true);
        cancel.setGravity(Gravity.CENTER);
        cancel.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 12));
        sheet.addView(cancel);
        final android.app.Dialog d = Sheet.show(this, p, sheet);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (d != null) d.dismiss(); }
        });
    }

    private void save(View btn) {
        if (!loaded) return;
        if (spin != null) spin.setVisibility(View.VISIBLE);
        state.setText(tr("正在保存…", "正在儲存…", "Saving…"));
        /* 这次保存要动 Gitee 和云端，前后可能好几秒：期间这个按钮不再响应，免得越点越堵 */
        Clicks.hold(btn, 6000);
        UpdateLock.save(this, on, ids, capCode, capName, capUrl, fbUrl, fbPwd, new CloudCard.Done() {
            @Override public void ok(final String m) {
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (spin != null) spin.setVisibility(View.GONE);
                        state.setText(m);
                        Toast.makeText(UpdateLockActivity.this, m, Toast.LENGTH_SHORT).show();
                        render();
                    }
                });
            }
            @Override public void fail(final String m) {
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (spin != null) spin.setVisibility(View.GONE);
                        state.setText(m);
                        Toast.makeText(UpdateLockActivity.this, m, Toast.LENGTH_SHORT).show();
                    }
                });
            }
        });
    }

    private LinearLayout card() {
        LinearLayout c = Ui.col(this);
        c.setPadding(Ui.dp(this, 14), Ui.dp(this, 13), Ui.dp(this, 14), Ui.dp(this, 13));
        if (glass) c.setBackground(GlassStyle.panel(this, 16f));
        else if (SpringStyle.on(this)) c.setBackground(SpringStyle.panel(this, 16f));
        else c.setBackground(Ui.bg(this, p.surface, 16));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, 10);
        c.setLayoutParams(lp);
        return c;
    }

    private TextView pill(String text, boolean primary) {
        TextView t = Ui.tv(this, text, 12.5f,
                primary ? (p.dark ? 0xFF07130F : 0xFFFFFFFF) : p.text, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(Ui.dp(this, 13), Ui.dp(this, 7), Ui.dp(this, 13), Ui.dp(this, 7));
        t.setBackground(Ui.bg(this, primary ? p.primary : p.surfaceAlt, 12));
        return t;
    }
}
