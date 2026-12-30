package com.clearblue.furrygamehub.page;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Shader;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.clearblue.furrygamehub.L10n;
import com.clearblue.furrygamehub.data.Account;
import com.clearblue.furrygamehub.data.CloudCard;
import com.clearblue.furrygamehub.data.ProfileStore;
import com.clearblue.furrygamehub.ui.BioUnlock;
import com.clearblue.furrygamehub.ui.DefaultAvatar;
import com.clearblue.furrygamehub.ui.FlowLayout;
import com.clearblue.furrygamehub.ui.HumanCheck;
import com.clearblue.furrygamehub.ui.Palette;
import com.clearblue.furrygamehub.ui.Sheet;
import com.clearblue.furrygamehub.ui.Spin;
import com.clearblue.furrygamehub.ui.Ui;

/**
 * 注册表 / 补密码 / 登录 / 账号管理。
 *
 * · 本机还没设密码（哪怕之前上传过）→「补充密码」，ID 固定，只输两遍密码。
 * · 换机重装 →「登录」，ID + 密码；ID 没有报「ID 错误」，密码不对报「密码错误」。
 * · 已注册 →「账号」：改密码、登出、加更多账号、本机账号切换。
 *
 * 注册/补密码、登录、切换账号都要先过防人机检测（拖滑块）；指纹是可选的，
 * 开了指纹就先弹指纹，指纹不行再回到输密码。
 */
public final class RegSheet {

    /** 注册表这次启动是不是已经主动弹过：只记在内存里，每次打开 App 进「个人」还会再问一次。
        以前记在磁盘上，弹过一回之后就一直不问了，等于「点个人不弹注册表」。 */
    private static boolean SESSION_ASKED;

    public static boolean asked(Context c) {
        return SESSION_ASKED;
    }

    public static void markAsked(Context c) {
        SESSION_ASKED = true;
        /* 老版本留在磁盘上的标记清掉，别让升级后的第一轮还受它影响 */
        try {
            c.getSharedPreferences("fgh_state", Context.MODE_PRIVATE).edit()
                    .remove("reg_asked").apply();
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "RegSheet"); }
    }

    private RegSheet() {
    }

    public static void open(final Activity a, final Palette p) {
        if (a == null || a.isFinishing()) return;
        if (Account.registered(a)) manage(a, p);
        else if (Account.hasPassword(a, ProfileStore.id(a))) login(a, p);
        else set(a, p);
    }

    /** 「我的」页里「切换账号」用：直接进账号管理（里面有本机账号列表）。 */
    public static void openManage(final Activity a, final Palette pj) {
        if (a == null || a.isFinishing()) return;
        manage(a, pj);
    }

    /** 「切换账号」清单末尾的加号用：登录页，底部那行是「注册新账号」。 */
    public static void openLogin(final Activity a, final Palette pj) {
        if (a == null || a.isFinishing()) return;
        login(a, pj, true);
    }

    /** 随一个没被占用过的新 ID（本机账号表里没有，也不等于当前 ID）。 */
    private static String freshId(Activity a) {
        java.util.HashSet<String> used = new java.util.HashSet<String>();
        used.add(ProfileStore.id(a));
        org.json.JSONArray all = Account.all(a);
        for (int i = 0; i < all.length(); i++) {
            org.json.JSONObject o = all.optJSONObject(i);
            if (o != null) used.add(o.optString("id"));
        }
        for (int k = 0; k < 40; k++) {
            String cand = ProfileStore.newId();
            if (cand.length() >= 12 && !used.contains(cand)) return cand;
        }
        return ProfileStore.newId() + "x";
    }

    /** 「我的」页最下面的「修改密码」用。 */
    public static void openChangePassword(final Activity a, final Palette pj) {
        if (a == null || a.isFinishing()) return;
        changePassword(a, pj);
    }

    /** 「我的」页最下面的「登出」用：一样要二次确认。 */
    public static void openLogout(final Activity a, final Palette pj) {
        if (a == null || a.isFinishing()) return;
        confirmLogout(a, pj);
    }

    // ------------------------------------------------------------ 注册 / 补密码

    private static void set(final Activity a, final Palette p) {
        set(a, p, ProfileStore.id(a));
    }

    /** id 和本机当前 ID 不同 ＝ 在这台手机上再注册一个新账号。 */
    private static void set(final Activity a, final Palette p, final String id) {
        final boolean newOne = !id.equals(ProfileStore.id(a));
        final boolean supplement = !newOne && Account.everUploaded(a);
        final Dialog[] hold = new Dialog[1];
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, newOne
                ? L10n.tr(a, "注册新账号", "註冊新帳號", "Create another account")
                : supplement
                ? L10n.tr(a, "补充密码", "補充密碼", "Set your password")
                : L10n.tr(a, "注册账号", "註冊帳號", "Create your account")));
        if (newOne) {
            body.addView(Sheet.note(a, p, L10n.tr(a,
                    "ID 已经替你随机生成好了，跟现有的账号不重。设个密码就注册完成，之后能在「切换账号」里来回切。",
                    "ID 已經替你隨機生成好了，跟現有的帳號不重。設個密碼就註冊完成，之後能在「切換帳號」裡來回切。",
                    "An unused ID was generated for you. Set a password to finish; afterwards you can switch between accounts.")));
        }
        if (!newOne) body.addView(Sheet.note(a, p, supplement
                ? L10n.tr(a, "这个 ID 之前已经往云上传过东西了，补一个密码就算注册完成。密码只存加密后的样子。",
                        "這個 ID 之前已經往雲上傳過東西了，補一個密碼就算註冊完成。密碼只存加密後的樣子。",
                        "This ID has already uploaded content. Add a password to finish registering; only the encrypted form is stored.")
                : L10n.tr(a, "设个密码就等于注册。注册后才会把资料传上云；不注册也能照常改名称、头像、背景，只是不上传。",
                        "設個密碼就等於註冊。註冊後才會把資料傳上雲；不註冊也能照常改名稱、頭像、背景，只是不上傳。",
                        "A password registers the account; only then is anything uploaded. Without it you can still edit everything locally.")));

        body.addView(muted(a, p, L10n.tr(a, "账号 ID", "帳號 ID", "Account ID") + "  " + id));
        final EditText pw1 = pass(a, p, L10n.tr(a, "密码（至少 6 位）", "密碼（至少 6 位）", "Password (6+ chars)"));
        final EditText pw2 = pass(a, p, L10n.tr(a, "再输一遍", "再輸一遍", "Repeat password"));
        body.addView(label(a, p, L10n.tr(a, "设置密码", "設定密碼", "Password")));
        body.addView(pw1);
        body.addView(label(a, p, L10n.tr(a, "确认密码", "確認密碼", "Confirm")));
        body.addView(pw2);

        /* 年龄验证：只在本机算，出生年份不上云、不进名片，注销账号也不受影响 */
        final TextView ageState = Ui.tv(a, "",
                11.5f, p.textSub);
        ageState.setPadding(0, Ui.dp(a, 8), 0, Ui.dp(a, 4));
        if (com.clearblue.furrygamehub.ui.GlassStyle.on(a)) com.clearblue.furrygamehub.ui.GlassPages.legible(a, p, ageState);
        final Runnable refreshAge = new Runnable() {
            @Override public void run() {
                long y = com.clearblue.furrygamehub.data.AgeCheck.year(a, id);
                boolean okAge = com.clearblue.furrygamehub.data.AgeCheck.ok(a, id);
                int mo = com.clearblue.furrygamehub.data.AgeCheck.month(a, id);
                int dy = com.clearblue.furrygamehub.data.AgeCheck.day(a, id);
                String shown = (mo > 0 && dy > 0)
                        ? com.clearblue.furrygamehub.data.AgeCheck.prettyDate(a, y, mo, dy)
                        : com.clearblue.furrygamehub.data.AgeCheck.pretty(a, y);
                ageState.setText(okAge
                        ? L10n.tr(a, "已验证：" + shown + " · 只存本机，不上传",
                        "已驗證：" + shown + " · 只存本機，不上傳",
                        "Verified: " + shown + " · local only, never uploaded")
                        : L10n.tr(a, "未验证 · 点这里填年份（满 18 才能注册）",
                        "未驗證 · 點這裡填年份（滿 18 才能註冊）",
                        "Not verified · tap to enter your birth year (18+ required)"));
                ageState.setTextColor(okAge ? p.primary : p.textSub);
            }
        };
        refreshAge.run();
        ageState.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                ageDialog(a, p, id, refreshAge);
            }
        });
        body.addView(label(a, p, L10n.tr(a, "年龄验证", "年齡驗證", "Age check")));
        body.addView(ageState);

        /* 新账号开号时可以挑几样从旧账号搬过来；默认都不搬，避免新号变成旧号的复制品 */
        final CheckBox inTags = new CheckBox(a);
        final CheckBox inBanner = new CheckBox(a);
        final String fromId = ProfileStore.id(a);
        if (newOne) {
            body.addView(muted(a, p, L10n.tr(a, "想沿用上一个账号的什么？（可以不选）",
                    "想沿用上一個帳號的什麼？（可以不選）",
                    "Anything to carry over from the previous account? (optional)")));
            for (final CheckBox cb : new CheckBox[]{inTags, inBanner}) {
                cb.setTextSize(12.5f);
                try { cb.setButtonTintList(android.content.res.ColorStateList.valueOf(p.primary)); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "RegSheet"); }
                cb.setTextColor(p.textSub);
                cb.setPadding(0, Ui.dp(a, 6), 0, 0);
                body.addView(cb);
            }
            inTags.setText(L10n.tr(a, "个人标签", "個人標籤", "Personal tags"));
            inBanner.setText(L10n.tr(a, "个人页背景图", "個人頁背景圖", "Profile background"));
        }

        /* 指纹是可选的：设备有硬件、也录过指纹才出现这一行 */
        final boolean bioOk = BioUnlock.available(a);
        final CheckBox bio = new CheckBox(a);
        if (bioOk) {
            bio.setText(L10n.tr(a, "同时开启指纹快速登录（不选就只用密码）",
                    "同時開啟指紋快速登入（不選就只用密碼）",
                    "Also enable fingerprint unlock (optional)"));
            bio.setTextSize(12.5f);
            try {
                bio.setButtonTintList(android.content.res.ColorStateList.valueOf(p.primary));
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "RegSheet"); }
            bio.setTextColor(p.textSub);
            bio.setPadding(0, Ui.dp(a, 10), 0, 0);
            body.addView(bio);
        } else {
            body.addView(muted(a, p, L10n.tr(a, "这台设备没有录指纹，只能用密码登录",
                    "這台裝置沒有錄指紋，只能用密碼登入",
                    "No fingerprint enrolled here — password only")));
        }

        final HumanCheck check = new HumanCheck(a, p.dark ? 0x22FFFFFF : 0x14000000,
                p.primary, p.textSub,
                L10n.tr(a, "按住滑块拖到最右 —— 防止机器注册",
                        "按住滑桿拖到最右 —— 防止機器註冊",
                        "Drag the slider to the right to prove you're human"),
                L10n.tr(a, "已通过", "已通過", "Verified"));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(a, 46));
        clp.topMargin = Ui.dp(a, 12);
        body.addView(check, clp);

        FlowLayout row = new FlowLayout(a, Ui.dp(a, 8), Ui.dp(a, 8));
        row.setPadding(0, Ui.dp(a, 12), 0, 0);
        TextView save = pill(a, p, L10n.tr(a, "保存并注册", "儲存並註冊", "Save"), true);
        save.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (tooFastSave()) return;
                String p1 = pw1.getText().toString();
                String p2 = pw2.getText().toString();
                if (p1.trim().length() < 6) {
                    toast(a, L10n.tr(a, "密码太短了，至少 6 位", "密碼太短了，至少 6 位", "Use at least 6 characters"));
                    return;
                }
                if (!com.clearblue.furrygamehub.data.AgeCheck.ok(a, id)) {
                    toast(a, L10n.tr(a, "先完成年龄验证（满 18）", "先完成年齡驗證（滿 18）",
                            "Finish the age check first (18+)"));
                    ageDialog(a, p, id, refreshAge);
                    return;
                }
                if (!p1.equals(p2)) {
                    toast(a, L10n.tr(a, "两次输入的密码不一样", "兩次輸入的密碼不一樣", "The two passwords differ"));
                    return;
                }
                if (!check.passed()) {
                    toast(a, L10n.tr(a, "先把滑块拖到最右边", "先把滑桿拖到最右邊", "Drag the slider first"));
                    return;
                }
                if (newOne) {
                    ProfileStore.setId(a, id);
                    ProfileStore.setName(a, id);
                    Account.setPassword(a, id, p1, id);
                    /* 换到新 ID 之后再搬：只按勾选搬标签和背景图 */
                    try {
                        ProfileStore.inheritFrom(a, fromId, inTags.isChecked(), inBanner.isChecked());
                    } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "RegSheet"); }
                } else {
                    Account.setPassword(a, id, p1);
                }
                if (hold[0] != null) hold[0].dismiss();
                final boolean wantBio = bioOk && bio.isChecked();
                if (wantBio) {
                    BioUnlock.enable(a, id, new BioUnlock.Done() {
                        @Override public void ok(String rid) {
                            afterRegister(a, true);
                        }

                        @Override public void fail(String why) {
                            if (!"cancel".equals(why)) {
                                toast(a, L10n.tr(a, "指纹没开成功，先用密码登录", "指紋沒開成功，先用密碼登入",
                                        "Fingerprint didn't enable; password still works"));
                            }
                            afterRegister(a, false);
                        }
                    });
                } else {
                    afterRegister(a, false);
                }
            }
        });
        TextView later = pill(a, p, L10n.tr(a, "暂不注册", "暫不註冊", "Not now"), false);
        later.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (hold[0] != null) hold[0].dismiss();
            }
        });
        row.addView(save);
        row.addView(later);
        body.addView(row);
        body.addView(foot(a, p, L10n.tr(a, "已经有账号（换了手机或者重装了）？", "已經有帳號（換了手機或者重裝了）？",
                        "Already have an account on another install?"),
                L10n.tr(a, "去登录", "去登入", "Log in"), new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        if (hold[0] != null) hold[0].dismiss();
                        login(a, p);
                    }
                }));
        hold[0] = Sheet.show(a, p, body);
    }

    private static void afterRegister(Activity a, boolean bioOn) {
        toast(a, bioOn
                ? L10n.tr(a, "注册好了，指纹也开了，这就把资料传到云上",
                        "註冊好了，指紋也開了，這就把資料傳到雲上",
                        "Registered with fingerprint — uploading your card")
                : L10n.tr(a, "注册好了，这就把资料传到云上", "註冊好了，這就把資料傳到雲上",
                        "Registered — uploading your card"));
        CloudCard.publish(a, null, new CloudCard.Done() {
            @Override public void ok(String m) { }

            @Override public void fail(String m) { }
        });
        reload(a);
    }

    // ------------------------------------------------------------ 登录

    private static void login(final Activity a, final Palette p) {
        login(a, p, false);
    }

    /** 年龄验证弹层：可以手输年份，也可以另开一个年月日选择器；全部只在本机算。 */
    private static void ageDialog(final Activity a, final Palette p, final String id,
                                  final Runnable refresh) {
        if (!Sheet.canShow(a)) return;
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, L10n.tr(a, "年龄验证", "年齡驗證", "Age check")));
        body.addView(Sheet.note(a, p, L10n.tr(a,
                "只用来确认你满 18 岁：日期只留在本机，不上传、不会出现在名片里，别人看不到。"
                        + "输入不设范围，填得再离谱也能算，只是不满 18 就过不了。",
                "只用來確認你滿 18 歲：日期只留在本機，不上傳、不會出現在名片裡，別人看不到。"
                        + "輸入不設範圍，填得再離譜也能算，只是不滿 18 就過不了。",
                "Only used to confirm you are 18+. The date stays on this device: never uploaded, never shown on your card."
                        + " Any year is accepted; it just fails the 18+ rule when too recent.")));

        final EditText year = new EditText(a);
        year.setTextSize(15);
        year.setTextColor(p.text);
        year.setHint(L10n.tr(a, "出生年份，例如 2000；也可以填 3026 或 700000000", "出生年份，例如 2000；也可以填 3026 或 700000000",
                "Birth year, e.g. 2000 — 3026 or 700000000 also accepted"));
        year.setHintTextColor(p.textSub);
        year.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_SIGNED);
        long saved = com.clearblue.furrygamehub.data.AgeCheck.year(a, id);
        if (saved != 0L) year.setText(String.valueOf(saved));
        body.addView(year);

        /* 手选那一档：另开一个自绘的年月日选择弹窗，不摆预设 */
        LinearLayout pick = Sheet.row(a, p, L10n.tr(a, "选择出生年月日", "選擇出生年月日", "Pick your date of birth"),
                L10n.tr(a, "三个滚轮：年 / 月 / 日", "三個滾輪：年 / 月 / 日", "Three wheels: year / month / day"),
                p.primary);
        body.addView(pick);

        final TextView out = Ui.tv(a, "", 12, p.textSub);
        out.setPadding(0, Ui.dp(a, 10), 0, Ui.dp(a, 6));
        out.setLineSpacing(Ui.dp(a, 3), 1f);
        body.addView(out);

        final Dialog[] hold = new Dialog[1];
        LinearLayout ok = Sheet.row(a, p, L10n.tr(a, "验证这个年份", "驗證這個年份", "Verify this year"), null, p.primary);
        ok.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String raw = year.getText().toString().trim();
                if (raw.length() == 0 || raw.equals("-")) {
                    out.setText(L10n.tr(a, "先填个年份", "先填個年份", "Enter a year first"));
                    out.setTextColor(p.textSub);
                    return;
                }
                long y;
                try { y = Long.parseLong(raw); }
                catch (Throwable t) {
                    out.setText(L10n.tr(a, "这个数字太长了，换个小一点的", "這個數字太長了，換個小一點的",
                            "That number is too long — try a smaller one"));
                    out.setTextColor(p.textSub);
                    return;
                }
                String err = com.clearblue.furrygamehub.data.AgeCheck.check(a, y);
                if (err != null) {
                    out.setText(err + "\n" + com.clearblue.furrygamehub.data.AgeCheck.pretty(a, y));
                    out.setTextColor(0xFFFF5A5A);
                    return;
                }
                com.clearblue.furrygamehub.data.AgeCheck.pass(a, id, y);
                if (refresh != null) refresh.run();
                if (hold[0] != null) hold[0].dismiss();
                Toast.makeText(a, L10n.tr(a, "年龄验证通过", "年齡驗證通過", "Age verified"),
                        Toast.LENGTH_SHORT).show();
            }
        });
        body.addView(ok);
        LinearLayout close = Sheet.row(a, p, L10n.tr(a, "关闭", "關閉", "Close"), null, p.textSub);
        body.addView(close);
        hold[0] = Sheet.show(a, p, body);
        final Dialog d = hold[0];
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { d.dismiss(); }
        });
        pick.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                datePicker(a, p, id, year, refresh);
            }
        });
    }

    /** 单独绘制的年月日选择弹窗：年 / 月 / 日 三个滚轮，确定后才算年龄。 */
    private static void datePicker(final Activity a, final Palette p, final String id,
                                   final EditText yearField, final Runnable refresh) {
        if (!Sheet.canShow(a)) return;
        final int now = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR);
        int sy = (int) Math.max(1900, Math.min(now, com.clearblue.furrygamehub.data.AgeCheck.year(a, id) != 0L
                ? com.clearblue.furrygamehub.data.AgeCheck.year(a, id) : now - 20));
        int sm = com.clearblue.furrygamehub.data.AgeCheck.month(a, id);
        int sd = com.clearblue.furrygamehub.data.AgeCheck.day(a, id);
        if (sm <= 0) sm = 1;
        if (sd <= 0) sd = 1;

        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, L10n.tr(a, "出生年月日", "出生年月日", "Date of birth")));
        body.addView(Sheet.note(a, p, L10n.tr(a,
                "选完点确定，只在本机算年龄；这份日期不会上传，也不会进名片。",
                "選完點確定，只在本機算年齡；這份日期不會上傳，也不會進名片。",
                "Pick and confirm; the date is used locally only and never uploaded or shown on your card.")));

        LinearLayout wheels = Ui.row(a);
        wheels.setGravity(android.view.Gravity.CENTER);
        final android.widget.NumberPicker yP = new android.widget.NumberPicker(a);
        final android.widget.NumberPicker mP = new android.widget.NumberPicker(a);
        final android.widget.NumberPicker dP = new android.widget.NumberPicker(a);
        yP.setMinValue(1);
        yP.setMaxValue(now);
        yP.setValue(sy);
        yP.setFormatter(new android.widget.NumberPicker.Formatter() {
            @Override public String format(int v) { return v + L10n.tr(a, " 年", " 年", ""); }
        });
        mP.setMinValue(1);
        mP.setMaxValue(12);
        mP.setValue(sm);
        mP.setFormatter(new android.widget.NumberPicker.Formatter() {
            @Override public String format(int v) { return v + L10n.tr(a, " 月", " 月", "/"); }
        });
        dP.setMinValue(1);
        dP.setMaxValue(31);
        dP.setValue(sd);
        dP.setFormatter(new android.widget.NumberPicker.Formatter() {
            @Override public String format(int v) { return v + L10n.tr(a, " 日", " 日", ""); }
        });
        for (android.widget.NumberPicker np : new android.widget.NumberPicker[]{yP, mP, dP}) {
            np.setWrapSelectorWheel(false);
            try {
                np.setDescendantFocusability(android.widget.NumberPicker.FOCUS_BLOCK_DESCENDANTS);
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "RegSheet"); }
            android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(
                    0, Ui.dp(a, 130), 1f);
            wheels.addView(np, lp);
        }
        body.addView(wheels);

        final TextView out = Ui.tv(a, "", 12, p.textSub);
        out.setPadding(0, Ui.dp(a, 8), 0, Ui.dp(a, 4));
        body.addView(out);

        final Dialog[] hold = new Dialog[1];
        LinearLayout go = Sheet.row(a, p, L10n.tr(a, "确定", "確定", "Confirm"), null, p.primary);
        go.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                int y = yP.getValue();
                int m = mP.getValue();
                int d = dP.getValue();
                String err = com.clearblue.furrygamehub.data.AgeCheck.checkDate(a, y, m, d);
                if (err != null) {
                    out.setText(err + "\n" + com.clearblue.furrygamehub.data.AgeCheck.prettyDate(a, y, m, d));
                    out.setTextColor(0xFFFF5A5A);
                    return;
                }
                com.clearblue.furrygamehub.data.AgeCheck.passDate(a, id, y, m, d);
                if (yearField != null) yearField.setText(String.valueOf(y));
                if (refresh != null) refresh.run();
                if (hold[0] != null) hold[0].dismiss();
                Toast.makeText(a, L10n.tr(a, "年龄验证通过", "年齡驗證通過", "Age verified"),
                        Toast.LENGTH_SHORT).show();
            }
        });
        body.addView(go);
        LinearLayout close = Sheet.row(a, p, L10n.tr(a, "取消", "取消", "Cancel"), null, p.textSub);
        body.addView(close);
        hold[0] = Sheet.show(a, p, body);
        final Dialog dlg = hold[0];
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dlg.dismiss(); }
        });
    }

    /** addMode：从「切换账号」里的加号进来，底部那行换成「注册新账号」。 */
    private static void login(final Activity a, final Palette p, final boolean addMode) {
        final Dialog[] hold = new Dialog[1];
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, L10n.tr(a, "登录", "登入", "Log in")));
        body.addView(Sheet.note(a, p, L10n.tr(a, "输入原来的 ID 和密码。ID 打错会提示「ID 错误」，密码不对会提示「密码错误」。",
                "輸入原來的 ID 和密碼。ID 打錯會提示「ID 錯誤」，密碼不對會提示「密碼錯誤」。",
                "Enter your ID and password. A wrong ID shows \"ID not found\"; a wrong password shows \"Wrong password\".")));

        /* 这台手机上开过指纹、指纹还能用：先给一颗「用指纹登录」，省得敲密码。
           加账号这条路不给，指纹只属于本机那个老账号。 */
        if (!addMode && BioUnlock.available(a) && BioUnlock.enabled(a, ProfileStore.id(a))) {
            final String curId = ProfileStore.id(a);
            TextView bioGo = pill(a, p, L10n.tr(a, "用指纹登录", "用指紋登入", "Log in with fingerprint"), true);
            bioGo.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    BioUnlock.unlock(a, curId, new BioUnlock.Done() {
                        @Override public void ok(String rid) {
                            Account.activate(a, rid);
                            Account.resetFail(a, rid);
                            if (hold[0] != null) hold[0].dismiss();
                            toast(a, L10n.tr(a, "指纹验证通过", "指紋驗證通過", "Fingerprint accepted"));
                            reload(a);
                        }

                        @Override public void fail(String why) {
                            if (!"cancel".equals(why)) {
                                toast(a, L10n.tr(a, "指纹没过，输密码吧", "指紋沒過，輸密碼吧",
                                        "Fingerprint failed — use the password"));
                            }
                        }
                    });
                }
            });
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            blp.topMargin = Ui.dp(a, 4);
            body.addView(bioGo, blp);
        }

        final EditText idIn = new EditText(a);
        idIn.setHint(L10n.tr(a, "用户 ID", "使用者 ID", "User ID"));
        idIn.setTextSize(15);
        idIn.setTextColor(p.text);
        idIn.setHintTextColor(p.textSub);
        idIn.setSingleLine(true);

        final EditText pw = pass(a, p, L10n.tr(a, "密码", "密碼", "Password"));
        body.addView(label(a, p, L10n.tr(a, "用户 ID", "使用者 ID", "User ID")));
        body.addView(idIn);
        body.addView(label(a, p, L10n.tr(a, "密码", "密碼", "Password")));
        body.addView(pw);

        final HumanCheck check = new HumanCheck(a, p.dark ? 0x22FFFFFF : 0x14000000,
                p.primary, p.textSub,
                L10n.tr(a, "按住滑块拖到最右 —— 防止机器试密码",
                        "按住滑桿拖到最右 —— 防止機器試密碼",
                        "Drag the slider to the right to prove you're human"),
                L10n.tr(a, "已通过", "已通過", "Verified"));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(a, 46));
        clp.topMargin = Ui.dp(a, 12);
        body.addView(check, clp);

        FlowLayout row = new FlowLayout(a, Ui.dp(a, 8), Ui.dp(a, 8));
        row.setPadding(0, Ui.dp(a, 12), 0, 0);
        final Spin goSpin = new Spin(a, Spin.colorOf(a, p), 2.2f);
        goSpin.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(a, 15), Ui.dp(a, 15)));
        goSpin.setVisibility(View.GONE);
        final TextView go = pill(a, p, L10n.tr(a, "登录", "登入", "Log in"), true);
        go.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                final String id = idIn.getText().toString().trim();
                final String pwd = pw.getText().toString();
                if (id.length() == 0) {
                    toast(a, L10n.tr(a, "先填用户 ID", "先填使用者 ID", "Enter your ID first"));
                    return;
                }
                if (!check.passed()) {
                    toast(a, L10n.tr(a, "先把滑块拖到最右边", "先把滑桿拖到最右邊", "Drag the slider first"));
                    return;
                }
                if (Account.blocked(a, id)) {
                    toast(a, L10n.tr(a, "密码错太多次了，过十分钟再试", "密碼錯太多次了，過十分鐘再試",
                            "Too many wrong tries; wait ten minutes"));
                    return;
                }
                if (Account.loginLocal(a, id, pwd)) {
                    Account.resetFail(a, id);
                    if (hold[0] != null) hold[0].dismiss();
                    toast(a, L10n.tr(a, "登录成功", "登入成功", "Logged in"));
                    reload(a);
                    return;
                }
                go.setEnabled(false);
                go.setText(L10n.tr(a, "正在核对…", "正在核對…", "Checking…"));
                if (goSpin != null) goSpin.setVisibility(View.VISIBLE);
                Account.loginRemote(a, id, pwd, new Account.Login() {
                    @Override public void ok(String rid, String name) {
                        if (a.isFinishing()) return;
                        Account.resetFail(a, id);
                        if (goSpin != null) goSpin.setVisibility(View.GONE);
                        if (hold[0] != null) hold[0].dismiss();
                        toast(a, L10n.tr(a, "登录成功，欢迎回来", "登入成功，歡迎回來", "Logged in, welcome back"));
                        reload(a);
                    }

                    @Override public void fail(String why, String detail) {
                        if (a.isFinishing()) return;
                        if ("id".equals(why)) {
                            Account.noteFail(a, id);
                            toast(a, L10n.tr(a, "ID 错误：云端没有这个 ID", "ID 錯誤：雲端沒有這個 ID",
                                    "ID not found in the cloud"));
                        } else if ("pw".equals(why)) {
                            Account.noteFail(a, id);
                            toast(a, L10n.tr(a, "密码错误", "密碼錯誤", "Wrong password"));
                        } else if ("bad".equals(why)) {
                            Account.noteFail(a, id);
                            toast(a, L10n.tr(a,
                                            "云端那份账号凭据校验没过（可能被改过或不完整），请到原来那台手机的云名片页重新发布一次，再回来登录",
                                            "雲端那份帳號憑據校驗沒過（可能被改過或不完整），請到原來那台手機的雲名片頁重新發布一次，再回來登入",
                                            "The cloud credential failed its integrity check (modified or incomplete) — republish from the original phone's cloud card page, then log in again"));
                        } else if ("nopw".equals(why)) {
                            ProfileStore.setId(a, id);
                            if (hold[0] != null) hold[0].dismiss();
                            toast(a, L10n.tr(a, "这个 ID 还没设过密码，先补一个", "這個 ID 還沒設過密碼，先補一個",
                                    "That ID has no password yet — set one"));
                            set(a, p);
                            return;
                        } else {
                            toast(a, L10n.tr(a, "连不上云端，稍后再试", "連不上雲端，稍後再試", "Can't reach the cloud")
                                    + (detail.length() > 0 ? "（" + detail + "）" : ""));
                        }
                        check.reset();
                        go.setEnabled(true);
                        go.setText(L10n.tr(a, "登录", "登入", "Log in"));
                        if (goSpin != null) goSpin.setVisibility(View.GONE);
                    }
                });
            }
        });
        TextView later = pill(a, p, L10n.tr(a, "暂不登录", "暫不登入", "Not now"), false);
        later.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (hold[0] != null) hold[0].dismiss();
            }
        });
        row.addView(go);
        row.addView(goSpin);
        row.addView(later);
        body.addView(row);
        if (addMode) {
            body.addView(foot(a, p, "",
                    L10n.tr(a, "注册新账号", "註冊新帳號", "Register a new account"),
                    new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            if (hold[0] != null) hold[0].dismiss();
                            set(a, p, freshId(a));
                        }
                    }));
        } else {
            body.addView(foot(a, p, L10n.tr(a, "这台手机是第一次用？", "這台手機是第一次用？", "First time on this phone?"),
                    L10n.tr(a, "在本机注册", "在本機註冊", "Register here"), new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            if (hold[0] != null) hold[0].dismiss();
                            set(a, p);
                        }
                    }));
        }
        hold[0] = Sheet.show(a, p, body);
    }

    // ------------------------------------------------------------ 账号管理

    private static void manage(final Activity a, final Palette p) {
        final Dialog[] hold = new Dialog[1];
        final String id = ProfileStore.id(a);
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, L10n.tr(a, "账号", "帳號", "Account")));
        body.addView(Sheet.note(a, p, L10n.tr(a, "已注册，资料的改动会自动传到云上。", "已註冊，資料的改動會自動傳到雲上。",
                "Registered — changes are uploaded automatically.")));
        body.addView(muted(a, p, L10n.tr(a, "账号 ID", "帳號 ID", "Account ID") + "  " + id));

        /* 指纹开关：设备支持就能开/关，关掉后只能密码登录 */
        if (BioUnlock.available(a)) {
            final boolean on = BioUnlock.enabled(a, id);
            LinearLayout bioRow = Sheet.row(a, p,
                    L10n.tr(a, "指纹快速登录", "指紋快速登入", "Fingerprint unlock"),
                    on ? L10n.tr(a, "已开启 · 登录与切换账号先用指纹，指纹不行再输密码",
                            "已開啟 · 登入與切換帳號先用指紋，指紋不行再輸密碼",
                            "On · fingerprint first, password as fallback")
                            : L10n.tr(a, "已关闭 · 只用密码", "已關閉 · 只用密碼", "Off · password only"),
                    on ? p.primary : p.text);
            bioRow.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (hold[0] != null) hold[0].dismiss();
                    if (on) {
                        BioUnlock.setEnabled(a, id, false);
                        toast(a, L10n.tr(a, "已关掉指纹，之后只用密码", "已關掉指紋，之後只用密碼",
                                "Fingerprint off; password only"));
                        reload(a);
                    } else {
                        BioUnlock.enable(a, id, new BioUnlock.Done() {
                            @Override public void ok(String rid) {
                                toast(a, L10n.tr(a, "指纹已开启", "指紋已開啟", "Fingerprint on"));
                                reload(a);
                            }

                            @Override public void fail(String why) {
                                if (!"cancel".equals(why)) {
                                    toast(a, L10n.tr(a, "指纹没开成功", "指紋沒開成功", "Couldn't enable fingerprint"));
                                }
                            }
                        });
                    }
                }
            });
            body.addView(bioRow);
        }

        String cur = a.getSharedPreferences("fgh_acct", Activity.MODE_PRIVATE).getString("cur", "");
        org.json.JSONArray list = Account.all(a);
        if (list.length() > 0) {
            body.addView(label(a, p, L10n.tr(a, "本机登过的账号（切换要验证）", "本機登過的帳號（切換要驗證）",
                    "Accounts on this phone (verification required)")));
            for (int i = 0; i < list.length(); i++) {
                final org.json.JSONObject o = list.optJSONObject(i);
                if (o == null) continue;
                final String oid = o.optString("id");
                if (oid.length() == 0) continue;
                final boolean isCur = oid.equals(cur);
                final boolean bioOn = BioUnlock.enabled(a, oid) && BioUnlock.available(a);
                /* 名称优先取这个账号自己存的那份（换版升级后账号表里的 n 可能还是旧名/空） */
                String name = isCur ? ProfileStore.name(a) : ProfileStore.nameOf(a, oid);
                if (name.length() == 0) name = o.optString("n", "");
                String bio = ProfileStore.bioOf(a, oid);
                if (isCur && bio.length() == 0) bio = ProfileStore.bio(a);
                LinearLayout card = accountRow(a, p, oid, name, bio, isCur, bioOn);
                card.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        if (hold[0] != null) hold[0].dismiss();
                        if (isCur) return;
                        switchTo(a, p, oid);
                    }
                });
                card.setOnLongClickListener(new View.OnLongClickListener() {
                    @Override public boolean onLongClick(View v) {
                        if (hold[0] != null) hold[0].dismiss();
                        removeAccount(a, p, oid, isCur);
                        return true;
                    }
                });
                body.addView(card);
                loadAvatar(a, oid, isCur, card);
            }
        }

        /* 清单最后一行：加账号，排版跟上面那些账号横卡一模一样（头像位置换成加号） */
        body.addView(Ui.spacer(a, 4));
        LinearLayout addRow = plusRow(a, p);
        addRow.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (hold[0] != null) hold[0].dismiss();
                openLogin(a, p);
            }
        });
        body.addView(addRow);

        hold[0] = Sheet.show(a, p, body);
    }

    /** 登出：红字之外再来一次确认，防手滑。 */
    private static void confirmLogout(final Activity a, final Palette p) {
        final Dialog[] hold = new Dialog[1];
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, L10n.tr(a, "确定登出？", "確定登出？", "Log out?")));
        body.addView(Sheet.note(a, p, L10n.tr(a, "登出后不会再往云上传，本机的名称、头像、背景、收藏都还在。",
                "登出後不會再往雲上傳，本機的名稱、頭像、背景、收藏都還在。",
                "After logging out nothing is uploaded; your name, avatar, cover and favourites stay on this phone.")));
        FlowLayout row = new FlowLayout(a, Ui.dp(a, 8), Ui.dp(a, 8));
        row.setPadding(0, Ui.dp(a, 10), 0, 0);
        final int red = 0xFFFF4D4F;
        TextView yes = pill(a, p, L10n.tr(a, "确认登出", "確認登出", "Log out"), false);
        yes.setTextColor(red);
        yes.setBackground(Ui.bg(a, p.dark ? 0x33FF4D4F : 0x1AFF4D4F, 18));
        yes.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Account.logout(a);
                if (hold[0] != null) hold[0].dismiss();
                toast(a, L10n.tr(a, "已登出：之后不会再上传，本地资料都还在", "已登出：之後不會再上傳，本機資料都還在",
                        "Logged out: nothing uploads now, local data stays"));
                reload(a);
            }
        });
        TextView no = pill(a, p, L10n.tr(a, "取消", "取消", "Cancel"), true);
        no.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (hold[0] != null) hold[0].dismiss();
            }
        });
        row.addView(yes);
        row.addView(no);
        body.addView(row);
        hold[0] = Sheet.show(a, p, body);
    }

    /**
     * 长按账号卡：从这台手机上移除这个账号。
     * 分两种——只移出登录列表（资料留在本机，重新登录能回来），或者连资料一起删。
     * 正在用的那个账号不让移除，先切走再说。
     */
    private static void removeAccount(final Activity a, final Palette p,
                                      final String id, final boolean isCur) {
        if (isCur) {
            toast(a, L10n.tr(a, "这个账号正在用，先切到别的账号再移除",
                    "這個帳號正在用，先切到別的帳號再移除",
                    "This account is in use; switch away first"));
            return;
        }
        final Dialog[] hold = new Dialog[1];
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, L10n.tr(a, "移除这个账号？", "移除這個帳號？", "Remove this account?")));
        body.addView(Sheet.note(a, p, L10n.tr(a, "账号 ID", "帳號 ID", "Account ID") + "  " + id));
        body.addView(Sheet.note(a, p, L10n.tr(a,
                "只移出登录列表的话，名称、头像、背景、收藏都还留在这台手机上，拿 ID 和密码重新登录就能回来。",
                "只移出登入清單的話，名稱、頭像、背景、收藏都還留在這台手機上，拿 ID 和密碼重新登入就能回來。",
                "Removing it from the list keeps its name, avatar, cover and favourites on this phone; log in with the ID and password to get them back.")));
        FlowLayout row = new FlowLayout(a, Ui.dp(a, 8), Ui.dp(a, 8));
        row.setPadding(0, Ui.dp(a, 12), 0, 0);
        TextView only = pill(a, p, L10n.tr(a, "只移出列表", "只移出清單", "Remove from list"), false);
        only.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Account.remove(a, id);
                if (hold[0] != null) hold[0].dismiss();
                toast(a, L10n.tr(a, "已移出列表，资料还在本机", "已移出清單，資料還在本機",
                        "Removed from the list; data stays on this phone"));
                reload(a);
            }
        });
        final int red = 0xFFFF4D4F;
        TextView all = pill(a, p, L10n.tr(a, "连本机资料一起删", "連本機資料一起刪", "Delete its local data too"), false);
        all.setTextColor(red);
        all.setBackground(Ui.bg(a, p.dark ? 0x33FF4D4F : 0x1AFF4D4F, 18));
        all.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Account.remove(a, id);
                ProfileStore.dropAccount(a, id);
                if (hold[0] != null) hold[0].dismiss();
                toast(a, L10n.tr(a, "已移除，这台手机上的资料也删了", "已移除，這台手機上的資料也刪了",
                        "Removed, and its local data was deleted"));
                reload(a);
            }
        });
        TextView cancel = pill(a, p, L10n.tr(a, "取消", "取消", "Cancel"), true);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (hold[0] != null) hold[0].dismiss();
            }
        });
        row.addView(only);
        row.addView(all);
        row.addView(cancel);
        body.addView(row);
        body.addView(muted(a, p, L10n.tr(a, "云端那张名片不会被删，别人还能打开它的链接。",
                "雲端那張名片不會被刪，別人還能打開它的連結。",
                "The cloud card itself is not deleted; its link still works.")));
        hold[0] = Sheet.show(a, p, body);
    }

    /** 切换账号：有指纹先用指纹，指纹不行/没开就让人输密码。 */
    private static void switchTo(final Activity a, final Palette p, final String id) {
        if (BioUnlock.enabled(a, id) && BioUnlock.available(a)) {
            BioUnlock.unlock(a, id, new BioUnlock.Done() {
                @Override public void ok(String rid) {
                    Account.activate(a, rid);
                    Account.resetFail(a, rid);
                    toast(a, L10n.tr(a, "已切换到 ", "已切換到 ", "Switched to ") + rid);
                    reload(a);
                }

                @Override public void fail(String why) {
                    if ("cancel".equals(why)) return;          /* 用户自己取消，就不追问了 */
                    toast(a, L10n.tr(a, "指纹没过，改用密码", "指紋沒過，改用密碼",
                            "Fingerprint failed — use the password"));
                    passwordFor(a, p, id);
                }
            });
            return;
        }
        passwordFor(a, p, id);
    }

    private static void passwordFor(final Activity a, final Palette p, final String id) {
        final Dialog[] hold = new Dialog[1];
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, L10n.tr(a, "切换账号", "切換帳號", "Switch account")));
        body.addView(Sheet.note(a, p, L10n.tr(a, "输一下这个账号的密码", "輸一下這個帳號的密碼",
                "Enter this account's password")));
        body.addView(muted(a, p, L10n.tr(a, "账号 ID", "帳號 ID", "Account ID") + "  " + id));
        final EditText pw = pass(a, p, L10n.tr(a, "密码", "密碼", "Password"));
        body.addView(pw);
        final HumanCheck check = new HumanCheck(a, p.dark ? 0x22FFFFFF : 0x14000000,
                p.primary, p.textSub,
                L10n.tr(a, "按住滑块拖到最右 —— 防止机器试密码",
                        "按住滑桿拖到最右 —— 防止機器試密碼",
                        "Drag the slider to the right to prove you're human"),
                L10n.tr(a, "已通过", "已通過", "Verified"));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(a, 46));
        clp.topMargin = Ui.dp(a, 12);
        body.addView(check, clp);

        FlowLayout row = new FlowLayout(a, Ui.dp(a, 8), Ui.dp(a, 8));
        row.setPadding(0, Ui.dp(a, 12), 0, 0);
        TextView go = pill(a, p, L10n.tr(a, "确认切换", "確認切換", "Switch"), true);
        go.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (!check.passed()) {
                    toast(a, L10n.tr(a, "先把滑块拖到最右边", "先把滑桿拖到最右邊", "Drag the slider first"));
                    return;
                }
                if (Account.blocked(a, id)) {
                    toast(a, L10n.tr(a, "密码错太多次了，过十分钟再试", "密碼錯太多次了，過十分鐘再試",
                            "Too many wrong tries; wait ten minutes"));
                    return;
                }
                if (!Account.verify(a, id, pw.getText().toString())) {
                    Account.noteFail(a, id);
                    toast(a, L10n.tr(a, "密码错误", "密碼錯誤", "Wrong password"));
                    check.reset();
                    return;
                }
                Account.activate(a, id);
                Account.resetFail(a, id);
                if (hold[0] != null) hold[0].dismiss();
                toast(a, L10n.tr(a, "已切换到 ", "已切換到 ", "Switched to ") + id);
                reload(a);
            }
        });
        TextView cancel = pill(a, p, L10n.tr(a, "取消", "取消", "Cancel"), false);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (hold[0] != null) hold[0].dismiss();
            }
        });
        row.addView(go);
        row.addView(cancel);
        body.addView(row);
        hold[0] = Sheet.show(a, p, body);
    }

    /**
     * 改密码：只能改当前登录这个账号的密码。
     * 必须先把原密码输对；忘了原密码就只能走指纹——这台机子开过指纹、还录着指纹，验过了也放行。
     */
    private static void changePassword(final Activity a, final Palette p) {
        final String id = ProfileStore.id(a);
        final Dialog[] hold = new Dialog[1];
        final boolean[] viaBio = new boolean[]{false};

        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, L10n.tr(a, "修改密码", "修改密碼", "Change password")));
        body.addView(Sheet.note(a, p, L10n.tr(a, "只改当前登录的账号（", "只改目前登入的帳號（",
                        "Only for the signed-in account (") + id + L10n.tr(a, "）", "）", ")")));

        final EditText old1 = pass(a, p, L10n.tr(a, "原密码", "原密碼", "Current password"));
        final EditText pw1 = pass(a, p, L10n.tr(a, "新密码（至少 6 位）", "新密碼（至少 6 位）", "New password (6+)"));
        final EditText pw2 = pass(a, p, L10n.tr(a, "再输一遍新密码", "再輸一遍新密碼", "Repeat new password"));

        body.addView(label(a, p, L10n.tr(a, "原密码", "原密碼", "Current password")));
        body.addView(old1);
        body.addView(label(a, p, L10n.tr(a, "新密码", "新密碼", "New password")));
        body.addView(pw1);
        body.addView(label(a, p, L10n.tr(a, "确认新密码", "確認新密碼", "Confirm new password")));
        body.addView(pw2);

        final boolean canBio = BioUnlock.available(a) && BioUnlock.enabled(a, id);
        if (canBio) {
            TextView forgot = Ui.tv(a, L10n.tr(a, "忘记原密码？用指纹验证后直接改",
                            "忘記原密碼？用指紋驗證後直接改",
                            "Forgot it? Verify with your fingerprint instead"),
                    12.5f, p.primary, true);
            forgot.setPadding(0, Ui.dp(a, 10), 0, 0);
            forgot.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    BioUnlock.unlock(a, id, new BioUnlock.Done() {
                        @Override public void ok(String rid) {
                            viaBio[0] = true;
                            old1.setEnabled(false);
                            old1.setText("");
                            old1.setHint(L10n.tr(a, "已用指纹验证，不用再输原密码", "已用指紋驗證，不用再輸原密碼",
                                    "Verified by fingerprint — no old password needed"));
                            toast(a, L10n.tr(a, "指纹通过，直接输新密码就行", "指紋通過，直接輸新密碼就行",
                                    "Fingerprint accepted — just set the new one"));
                        }

                        @Override public void fail(String why) {
                            if (!"cancel".equals(why)) {
                                toast(a, L10n.tr(a, "指纹没过，还是得输原密码", "指紋沒過，還是得輸原密碼",
                                        "Fingerprint failed — enter the current password"));
                            }
                        }
                    });
                }
            });
            body.addView(forgot);
        } else {
            body.addView(muted(a, p, L10n.tr(a, "这台设备没有可用指纹，忘了原密码就没法改（后续再补别的找回方式）",
                    "這台裝置沒有可用指紋，忘了原密碼就沒法改（後續再補別的找回方式）",
                    "No usable fingerprint here, so a forgotten password can't be changed yet")));
        }

        FlowLayout row = new FlowLayout(a, Ui.dp(a, 8), Ui.dp(a, 8));
        row.setPadding(0, Ui.dp(a, 14), 0, 0);
        TextView save = pill(a, p, L10n.tr(a, "保存", "儲存", "Save"), true);
        save.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (tooFastChange()) return;
                if (!viaBio[0] && !Account.verify(a, id, old1.getText().toString())) {
                    toast(a, L10n.tr(a, "原密码不对", "原密碼不對", "Current password is wrong"));
                    return;
                }
                String p1 = pw1.getText().toString();
                if (p1.trim().length() < 6) {
                    toast(a, L10n.tr(a, "密码太短了，至少 6 位", "密碼太短了，至少 6 位", "At least 6 characters"));
                    return;
                }
                if (!p1.equals(pw2.getText().toString())) {
                    toast(a, L10n.tr(a, "两次输入的新密码不一样", "兩次輸入的新密碼不一樣", "The new passwords differ"));
                    return;
                }
                Account.setPassword(a, id, p1);
                if (hold[0] != null) hold[0].dismiss();
                toast(a, L10n.tr(a, "密码改好了", "密碼改好了", "Password changed"));
                CloudCard.publish(a, null, new CloudCard.Done() {
                    @Override public void ok(String m) { }

                    @Override public void fail(String m) { }
                });
                reload(a);
            }
        });
        TextView cancel = pill(a, p, L10n.tr(a, "取消", "取消", "Cancel"), false);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (hold[0] != null) hold[0].dismiss();
            }
        });
        row.addView(save);
        row.addView(cancel);
        body.addView(row);
        hold[0] = Sheet.show(a, p, body);
    }

    // ------------------------------------------------------------ 账号行（头像 + 名称）

    /** 每个账号的头像缓存：同一张不用每次去云端要。 */
    private static final java.util.HashMap<String, Bitmap> AVATARS = new java.util.HashMap<String, Bitmap>();

    private static LinearLayout accountRow(Activity a, Palette p, String id, String name,
                                           String bio, boolean cur, boolean bioOn) {
        LinearLayout row = Ui.row(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(a, 10), Ui.dp(a, 9), Ui.dp(a, 10), Ui.dp(a, 9));
        row.setMinimumHeight(Ui.dp(a, 60));
        /* 一条账号就是一张独立的横卡，跟下面那条「＋ 添加更多账号」长得一样 */
        if (com.clearblue.furrygamehub.ui.GlassStyle.on(a)) {
            row.setBackground(com.clearblue.furrygamehub.ui.GlassStyle.row(a, p.primary));
        } else if (!com.clearblue.furrygamehub.ui.SpringStyle.on(a)) {
            row.setBackground(Ui.pressTint(a, 12f, Ui.tint(a, p.dark ? 0x22FFFFFF : 0x1F16B98C)));
        }
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rlp.bottomMargin = Ui.dp(a, 6);
        row.setLayoutParams(rlp);
        Ui.glassPress(a, row);

        int size = Ui.dp(a, 40);
        ImageView av = new ImageView(a);
        av.setTag(id);
        av.setImageDrawable(DefaultAvatar.drawable(a, id, size));
        av.setScaleType(ImageView.ScaleType.CENTER_CROP);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(size, size);
        alp.rightMargin = Ui.dp(a, 11);
        row.addView(av, alp);

        LinearLayout col = Ui.col(a);
        TextView t = Ui.tv(a, name == null || name.length() == 0 ? id : name, 14.5f,
                cur ? p.primary : p.text, true);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        col.addView(t);
        TextView sub = Ui.tv(a, id, 11.5f, p.textSub);
        sub.setSingleLine(true);
        sub.setPadding(0, Ui.dp(a, 2), 0, 0);
        col.addView(sub);
        if (bio != null && bio.length() > 0) {
            TextView bl = Ui.tv(a, bio, 11, cur ? p.text : p.textSub);
            bl.setSingleLine(true);
            bl.setEllipsize(android.text.TextUtils.TruncateAt.END);
            bl.setPadding(0, Ui.dp(a, 1), 0, 0);
            col.addView(bl);
        }
        String when = seenText(a, id);
        TextView state = Ui.tv(a, (cur
                        ? L10n.tr(a, "正在使用", "正在使用", "In use")
                        : (bioOn ? L10n.tr(a, "点一下切换 · 先指纹，不行再输密码", "點一下切換 · 先指紋，不行再輸密碼",
                        "Tap to switch · fingerprint, then password")
                        : L10n.tr(a, "点一下切换 · 需要输密码", "點一下切換 · 需要輸密碼",
                        "Tap to switch · password required")))
                        + (when.length() > 0 ? " · " + when : ""),
                10.5f, cur ? p.primary : p.textSub);
        state.setSingleLine(true);
        state.setEllipsize(android.text.TextUtils.TruncateAt.END);
        state.setPadding(0, Ui.dp(a, 2), 0, 0);
        col.addView(state);
        row.addView(col, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView chev = Ui.tv(a, "›", 17, p.textSub, false);
        chev.setPadding(Ui.dp(a, 6), 0, Ui.dp(a, 2), 0);
        row.addView(chev);
        return row;
    }

    /** 「3 分钟前在线」这种：本机记过这个号的心跳才有得说。 */
    private static String seenText(Activity a, String id) {
        long at = com.clearblue.furrygamehub.data.Online.lastSeen(a, id);
        if (at <= 0) return "";
        long gap = System.currentTimeMillis() - at;
        if (gap < 5 * 60 * 1000L) return L10n.tr(a, "刚刚在线", "剛剛在線", "online now");
        if (gap < 60 * 60 * 1000L) return L10n.tr(a, (gap / 60000) + " 分钟前在线",
                (gap / 60000) + " 分鐘前在線", (gap / 60000) + " min ago");
        if (gap < 24 * 60 * 60 * 1000L) return L10n.tr(a, (gap / 3600000) + " 小时前在线",
                (gap / 3600000) + " 小時前在線", (gap / 3600000) + " h ago");
        return L10n.tr(a, (gap / 86400000L) + " 天前在线（" + com.clearblue.furrygamehub.data.When.stamp(at) + "）",
                (gap / 86400000L) + " 天前在線（" + com.clearblue.furrygamehub.data.When.stamp(at) + "）",
                (gap / 86400000L) + " d ago (" + com.clearblue.furrygamehub.data.When.stamp(at) + ")");
    }

    /** 加账号那一行：排版和账号横卡一致，头像位换成「＋」圆圈。 */
    private static LinearLayout plusRow(final Activity a, final Palette p) {
        LinearLayout row = Ui.row(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(a, 10), Ui.dp(a, 9), Ui.dp(a, 10), Ui.dp(a, 9));
        row.setMinimumHeight(Ui.dp(a, 60));
        if (com.clearblue.furrygamehub.ui.GlassStyle.on(a)) {
            row.setBackground(com.clearblue.furrygamehub.ui.GlassStyle.row(a, p.primary));
        } else if (!com.clearblue.furrygamehub.ui.SpringStyle.on(a)) {
            row.setBackground(Ui.pressTint(a, 12f, Ui.tint(a, p.dark ? 0x22FFFFFF : 0x1F16B98C)));
        }
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rlp.bottomMargin = Ui.dp(a, 6);
        row.setLayoutParams(rlp);
        Ui.glassPress(a, row);

        int size = Ui.dp(a, 40);
        TextView plus = Ui.tv(a, "＋", 20, p.primary, true);
        plus.setGravity(Gravity.CENTER);
        plus.setBackground(Ui.bg(a, Ui.tint(a, p.dark ? 0x26FFFFFF : 0x1A16B98C), size / 2f));
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(size, size);
        alp.rightMargin = Ui.dp(a, 11);
        row.addView(plus, alp);

        LinearLayout col = Ui.col(a);
        TextView t = Ui.tv(a, L10n.tr(a, "添加更多账号 / 注册新账号", "新增更多帳號 / 註冊新帳號",
                "Add or register another account"), 14.5f, p.primary, true);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        col.addView(t);
        TextView sub = Ui.tv(a, L10n.tr(a, "ID 自动生成，设个密码就完事", "ID 自動產生，設個密碼就完成",
                "ID is generated for you; just set a password"), 11.5f, p.textSub);
        sub.setSingleLine(true);
        sub.setPadding(0, Ui.dp(a, 2), 0, 0);
        col.addView(sub);
        TextView state = Ui.tv(a, L10n.tr(a, "点一下注册", "點一下註冊", "Tap to register"), 10.5f, p.textSub);
        state.setSingleLine(true);
        state.setPadding(0, Ui.dp(a, 2), 0, 0);
        col.addView(state);
        row.addView(col, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView chev = Ui.tv(a, "›", 17, p.textSub, false);
        chev.setPadding(Ui.dp(a, 6), 0, Ui.dp(a, 2), 0);
        row.addView(chev);
        return row;
    }

    /** 头像：先看本机属于这个账号的那张（<ID>-avatar.png，谁的都能读），没有再问云端名片。 */
    private static void loadAvatar(Activity a, String id, boolean cur, LinearLayout row) {
        ImageView iv = null;
        for (int i = 0; i < row.getChildCount(); i++) {
            View v = row.getChildAt(i);
            if (v instanceof ImageView) {
                iv = (ImageView) v;
                break;
            }
        }
        if (iv == null) return;
        final ImageView view = iv;
        final int size = Ui.dp(a, 40);
        final java.io.File local = ProfileStore.hasAvatarOf(a, id) ? ProfileStore.avatarFileOf(a, id) : null;
        final String key = id + (local == null ? "" : "@" + local.length() + "-" + local.lastModified());
        Bitmap cached = AVATARS.get(key);
        if (cached != null) {
            view.setImageBitmap(circle(cached, size));
            return;
        }
        final Activity act = a;
        new Thread(new Runnable() {
            @Override public void run() {
                Bitmap bm = null;
                if (local != null) {
                    try {
                        BitmapFactory.Options o = new BitmapFactory.Options();
                        o.inSampleSize = 2;
                        bm = BitmapFactory.decodeFile(local.getAbsolutePath(), o);
                    } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "RegSheet"); }
                }
                if (bm == null) {
                    final Object[] box = new Object[1];
                    final java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
                    CloudCard.loadProfile(act, id, new CloudCard.Load() {
                        @Override public void ok(org.json.JSONObject card) {
                            box[0] = card;
                            latch.countDown();
                        }

                        @Override public void fail(String msg) {
                            latch.countDown();
                        }
                    });
                    try {
                        latch.await(6, java.util.concurrent.TimeUnit.SECONDS);
                    } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "RegSheet"); }
                    org.json.JSONObject card = (org.json.JSONObject) box[0];
                    if (card != null) {
                        String b64 = card.optString("av", "");
                        if (b64.length() > 0) {
                            try {
                                byte[] raw = android.util.Base64.decode(b64, android.util.Base64.DEFAULT);
                                bm = BitmapFactory.decodeByteArray(raw, 0, raw.length);
                            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "RegSheet"); }
                        }
                    }
                }
                /* 云端也没有：就留着按这个 ID 生成的默认头像，别把卡片的图清掉 */
                if (bm == null) return;
                final Bitmap out = circle(bm, size);
                if (out == null) return;
                AVATARS.put(key, bm);
                /* 缓存别无限长：换图后键里带 mtime，旧键永远命不中，攒下去就是白占内存 */
                if (AVATARS.size() > 12) {
                    java.util.Iterator<String> it = AVATARS.keySet().iterator();
                    while (AVATARS.size() > 8 && it.hasNext()) {
                        it.next();
                        it.remove();
                    }
                }
                act.runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (key.startsWith(String.valueOf(view.getTag()) + "@")
                                || id.equals(String.valueOf(view.getTag()))) {
                            view.setImageBitmap(out);
                        }
                    }
                });
            }
        }).start();
    }

    private static Bitmap circle(Bitmap src, int size) {
        if (src == null || size <= 0) return null;
        try {
            Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            Canvas cv = new Canvas(out);
            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            BitmapShader shader = new BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            float scale = size / (float) Math.min(src.getWidth(), src.getHeight());
            android.graphics.Matrix m = new android.graphics.Matrix();
            m.postScale(scale, scale);
            m.postTranslate((size - src.getWidth() * scale) / 2f,
                    (size - src.getHeight() * scale) / 2f);
            shader.setLocalMatrix(m);
            paint.setShader(shader);
            cv.drawCircle(size / 2f, size / 2f, size / 2f, paint);
            return out;
        } catch (Throwable t) {
            return null;
        }
    }

    // ------------------------------------------------------------ 小零件

    private static void reload(final Activity a) {
        try {
            /* recreate 会重建界面：先把当前底栏记下来，重建后还停在原来那一栏 */
            if (a instanceof com.clearblue.furrygamehub.core.MainActivity) {
                ((com.clearblue.furrygamehub.core.MainActivity) a).rememberTab();
            }
            a.recreate();
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "RegSheet"); }
    }

    private static void toast(Activity a, String s) {
        Toast.makeText(a, s, Toast.LENGTH_SHORT).show();
    }

    private static EditText pass(Activity a, Palette p, String hint) {
        EditText e = new EditText(a);
        e.setHint(hint);
        e.setTextSize(15);
        e.setTextColor(p.text);
        e.setHintTextColor(p.textSub);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        e.setSingleLine(true);
        return e;
    }

    private static TextView label(Activity a, Palette p, String s) {
        TextView t = Ui.tv(a, s, 12.5f, p.textSub);
        t.setPadding(0, Ui.dp(a, 8), 0, 0);
        return t;
    }

    private static TextView muted(Activity a, Palette p, String s) {
        TextView t = Ui.tv(a, s, 13, p.textSub);
        t.setPadding(0, Ui.dp(a, 4), 0, Ui.dp(a, 2));
        t.setTextIsSelectable(true);
        return t;
    }

    private static LinearLayout foot(Activity a, Palette p, String ask, String action, View.OnClickListener l) {
        LinearLayout r = Ui.row(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, Ui.dp(a, 14), 0, 0);
        TextView t = Ui.tv(a, ask, 12.5f, p.textSub);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        TextView act = Ui.tv(a, action, 12.5f, p.primary, true);
        act.setSingleLine(true);
        act.setPadding(Ui.dp(a, 8), 0, 0, 0);
        act.setOnClickListener(l);
        r.addView(t);
        r.addView(act);
        return r;
    }

    /* 保存/注册这两个按钮原来是「点一下发一次」：连点会走两遍注册流程、连发两次云端发布。
       用一个时间戳挡掉 1.2 秒内的重复点击，比禁用按钮安全——校验失败返回时按钮不会卡死。 */
    private static long lastSaveTap, lastChangeTap;

    private static boolean tooFastSave() {
        long now = android.os.SystemClock.uptimeMillis();
        if (now - lastSaveTap < 1200L) return true;
        lastSaveTap = now;
        return false;
    }

    private static boolean tooFastChange() {
        long now = android.os.SystemClock.uptimeMillis();
        if (now - lastChangeTap < 1200L) return true;
        lastChangeTap = now;
        return false;
    }

    private static TextView pill(Activity a, Palette p, String text, boolean primary) {
        TextView t = Ui.tv(a, text, 13, primary ? (p.dark ? 0xFF0B1F19 : 0xFFFFFFFF) : p.text, true);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setMinHeight(Ui.dp(a, 40));
        t.setPadding(Ui.dp(a, 18), Ui.dp(a, 10), Ui.dp(a, 18), Ui.dp(a, 10));
        t.setBackground(Ui.bg(a, primary ? p.primary : (p.dark ? 0x22FFFFFF : 0x14000000), 18));
        t.setClickable(true);
        return t;
    }
}
