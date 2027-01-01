package com.clearblue.furrygamehub.page;

import com.clearblue.furrygamehub.R;
import com.clearblue.furrygamehub.L10n;
import com.clearblue.furrygamehub.LocaleHelper;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.ui.*;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/**
 * 第一次装上软件后的引导：注册 → 头像与背景 → 名称简介标签 → 自动上传，共四步。
 *
 * 原来新装一打开先弹一大张条款，注册得自己进「我的」里找，年龄验证藏在那张注册弹层的中间，
 * 很多人压根没发现，填完密码点保存才被告知「先完成年龄验证」。
 * 现在把这条线拉成四页，页头写清「第几页 / 共四页」：
 *
 *   1. 注册（含年龄验证、条款勾选、人机滑块；也可稍后再说）
 *   2. 头像与背景
 *   3. 名称 / 简介 / 标签
 *   4. 开启自动上传 —— 已经注册过的人，这一页是「登录」，登录完直接收尾
 *
 * 每一页都能跳过，跳过的项在最后一页的「清单」里如实标成「没设」。
 */
public class OnboardActivity extends Activity {

    /** MainActivity 用它认领返回结果。 */
    public static final int REQ = 2041;

    private static final String STATE = "fgh_state";
    private static final String K_DONE = "onboard_done";

    private Palette p;
    private FrameLayout holder;
    private LinearLayout dots;
    private TextView stepText;
    private TextView headSub;

    private final View[] pages = new View[4];

    /* 第 1 页 */
    private EditText pw1, pw2;
    private CheckBox terms;
    private HumanCheck human;
    private TextView ageCard;

    /* 第 2 页 */
    private ImageView avatarPrev, bannerPrev;
    private TextView avatarHint, bannerHint;

    /* 第 3 页 */
    private EditText nameIn, bioIn, tagsIn;

    /* 第 4 页（注册路径） */
    private CheckBox autoUp;

    /* 第 4 页（登录路径） */
    private EditText loginId, loginPw;

    private int step = 0;
    private boolean loginMode = false;
    private boolean busy = false;

    public static boolean doneBefore(android.content.Context c) {
        return c.getSharedPreferences(STATE, Activity.MODE_PRIVATE).getBoolean(K_DONE, false);
    }

    /** 新装第一次打开：只有「还没注册过」的人才看到这条引导。 */
    public static boolean shouldShow(android.content.Context c) {
        if (doneBefore(c)) return false;
        try {
            return !Account.registered(c);
        } catch (Throwable t) {
            return false;
        }
    }

    public static void markDone(android.content.Context c) {
        c.getSharedPreferences(STATE, Activity.MODE_PRIVATE).edit().putBoolean(K_DONE, true).apply();
    }

    @Override protected void onCreate(Bundle s0) {
        super.onCreate(s0);
        try { AppLog.init(getApplicationContext()); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Onboard"); }
        applyTheme();
        p = Palette.of(this);
        LayoutCfg cfg = LayoutCfg.compute(this);
        Ui.setScale(cfg.textScale * LocaleHelper.fontFactor(this));
        setContentView(build());
        try { com.clearblue.furrygamehub.ui.GlassLayer.attach(this); }
        catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Onboard"); }
        show(0, false, 0);
    }

    @Override public void onConfigurationChanged(android.content.res.Configuration nc) {
        super.onConfigurationChanged(nc);
        try { recreate(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Onboard"); }
    }

    @Override public void onBackPressed() {
        /* 登录页按返回：回到第一页，别直接把人踢出引导 */
        if (loginMode && step == 3) { loginMode = false; pages[3] = autoPage(); go(0, false); return; }
        if (step == 0 || step == 3) { leave(); return; }
        go(step - 1, false);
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

    private void toast(String m) {
        Toast.makeText(this, m, Toast.LENGTH_SHORT).show();
    }

    // ------------------------------------------------------------------ 骨架

    private View build() {
        FrameLayout root = new FrameLayout(this);
        /* 液态玻璃风格：壁纸由 GlassLayer 铺在内容后面，这里别刷一层不透明底 */
        boolean glass = GlassStyle.on(this);
        if (!glass && !SpringStyle.paintPaper(this, root)) root.setBackgroundColor(p.bg);

        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 10));
        root.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        /* 页头：标题 + 「第 N / 共 4 页」 + 四个圆点 */
        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = Ui.tv(this, tr("第一次用 Furry Game Hub", "第一次用 Furry Game Hub",
                "First time on Furry Game Hub"), 17, p.text, true);
        head.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        legible(title);
        TextView skipAll = Ui.tv(this, tr("跳过全部", "跳過全部", "Skip all"), 12.5f, p.textSub, true);
        skipAll.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 2), Ui.dp(this, 6));
        skipAll.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (!agreeTerms()) return;
                leave();
            }
        });
        head.addView(skipAll);
        legible(skipAll);
        col.addView(head);

        LinearLayout meta = Ui.row(this);
        meta.setGravity(Gravity.CENTER_VERTICAL);
        meta.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 2));
        stepText = Ui.tv(this, "", 12, p.primary, true);
        meta.addView(stepText);
        legible(stepText);
        headSub = Ui.tv(this, "", 11.5f, p.textSub);
        headSub.setPadding(Ui.dp(this, 8), 0, 0, 0);
        meta.addView(headSub, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        legible(headSub);
        dots = Ui.row(this);
        dots.setGravity(Gravity.CENTER_VERTICAL);
        for (int i = 0; i < 4; i++) {
            View d = new View(this);
            LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(Ui.dp(this, 6), Ui.dp(this, 6));
            dl.rightMargin = Ui.dp(this, 4);
            d.setBackground(Ui.bg(this, p.divider, 3f));
            dots.addView(d, dl);
        }
        meta.addView(dots);
        col.addView(meta);

        holder = new FrameLayout(this);
        col.addView(holder, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        pages[0] = regPage();
        pages[1] = picPage();
        pages[2] = textPage();
        pages[3] = autoPage();
        return root;
    }

    /**
     * 换页：上一页往反方向淡出、当前页从对应方向淡入并轻微回弹，
     * 两段同时跑（140ms / 220ms），看起来像横向翻了一格而不是硬切。
     */
    private void show(int idx, boolean forward, int unusedDirection) {
        step = idx;
        View in = pages[idx];
        if (in == null) return;
        final View out = holder.getChildCount() > 0 ? holder.getChildAt(0) : null;
        if (out != null) {
            out.animate().cancel();
            out.animate().alpha(0f)
                    .translationX(Ui.dp(this, forward ? -30 : 30))
                    .setDuration(140).start();
        }
        in.animate().cancel();
        in.setAlpha(0f);
        in.setTranslationX(Ui.dp(this, forward ? 30 : -30));
        holder.addView(in, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        in.animate().alpha(1f).translationX(0f)
                .setDuration(220).setInterpolator(new DecelerateInterpolator()).start();
        if (out != null) {
            holder.postDelayed(new Runnable() {
                @Override public void run() {
                    try { holder.removeView(out); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Onboard"); }
                }
            }, 160);
        }
        paintStep();
        refreshPic();
    }

    /** 液态玻璃下给页头文字加一层描边，壁纸亮时也读得清。 */
    private void legible(View v) {
        try {
            if (v instanceof TextView && GlassStyle.on(this)) {
                com.clearblue.furrygamehub.ui.GlassPages.legible(this, p, (TextView) v);
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Onboard"); }
    }

    private void go(int idx, boolean forward) {
        if (idx < 0 || idx > 3) return;
        show(idx, forward, 0);
    }

    private void paintStep() {
        String label = loginMode && step == 3
                ? tr("第 4 / 4 页 · 登录", "第 4 / 4 頁 · 登入", "Step 4 of 4 · Sign in")
                : tr("第 " + (step + 1) + " / 4 页", "第 " + (step + 1) + " / 4 頁", "Step " + (step + 1) + " of 4");
        stepText.setText(label);
        String sub;
        if (step == 0) sub = tr("可以跳过，之后再在「我的」里注册", "可以跳過，之後再在「我的」裡註冊", "Skippable — register later in Me");
        else if (step == 1) sub = tr("挑一张头像和背景", "挑一張頭像和背景", "Pick an avatar and a cover");
        else if (step == 2) sub = tr("别人在用户页看到的就是这些", "別人在使用者頁看到的就是這些", "This is what others see");
        else if (loginMode) sub = tr("用已有账号登进来", "用已有帳號登進來", "Sign in with an existing account");
        else sub = tr("决定资料改完要不要自动传上去", "決定資料改完要不要自動傳上去", "Choose whether edits upload themselves");
        headSub.setText(sub);
        for (int i = 0; i < dots.getChildCount(); i++) {
            View d = dots.getChildAt(i);
            boolean on = i == step;
            LinearLayout.LayoutParams dl = (LinearLayout.LayoutParams) d.getLayoutParams();
            dl.width = Ui.dp(this, on ? 14 : 6);
            dl.height = Ui.dp(this, 6);
            d.setLayoutParams(dl);
            d.setBackground(Ui.bg(this, on ? p.primary : p.divider, 3f));
            d.animate().alpha(on ? 1f : 0.55f).setDuration(160).start();
        }
    }

    // ------------------------------------------------------------ 通用小件

    private LinearLayout card() {
        LinearLayout c = Ui.col(this);
        c.setBackground(Ui.bg(this, p.surface, 16f));
        c.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        return c;
    }

    private LinearLayout pageBox() {
        LinearLayout box = Ui.col(this);
        box.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
        return box;
    }

    private ScrollView scrollWrap(LinearLayout content) {
        ScrollView sv = new ScrollView(this);
        sv.setClipToPadding(false);
        sv.setVerticalScrollBarEnabled(false);
        sv.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return sv;
    }

    private TextView label(String s) {
        TextView t = Ui.tv(this, s, 12, p.textSub, true);
        t.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 4));
        return t;
    }

    private TextView note(String s) {
        TextView t = Ui.tv(this, s, 11.5f, p.textSub);
        t.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 2));
        t.setLineSpacing(Ui.dp(this, 2), 1f);
        return t;
    }

    private EditText field(String hint, int inputType) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setTextSize(13.5f);
        e.setTextColor(p.text);
        e.setHintTextColor(p.textSub);
        e.setBackground(Ui.bg(this, p.surfaceAlt, 12f));
        e.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        e.setInputType(inputType);
        e.setSingleLine(inputType != (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE));
        if (inputType == (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE)) {
            e.setSingleLine(false);
            e.setMinLines(3);
            e.setGravity(Gravity.TOP | Gravity.START);
            e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        }
        return e;
    }

    private TextView pill(String text, boolean primary) {
        TextView t = Ui.tv(this, text, 14.5f, primary ? p.onPrimary : p.text, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(Ui.dp(this, 14), Ui.dp(this, 11), Ui.dp(this, 14), Ui.dp(this, 11));
        t.setBackground(Ui.bg(this, primary ? p.primary : p.surfaceAlt, 14f));
        return t;
    }

    private LinearLayout buttonRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, Ui.dp(this, 14), 0, 0);
        return row;
    }

    private LinearLayout.LayoutParams wide() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        return lp;
    }

    private LinearLayout.LayoutParams grow() {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    }

    private void pad(View v) {
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) v.getLayoutParams();
        if (lp == null) lp = wide();
        lp.rightMargin = Ui.dp(this, 8);
        v.setLayoutParams(lp);
    }

    // ------------------------------------------------------------------ 第 1 页：注册

    private View regPage() {
        LinearLayout box = pageBox();
        String id = ProfileStore.id(this);

        LinearLayout c = card();
        c.addView(Ui.tv(this, tr("注册账号", "註冊帳號", "Create an account"), 16, p.text, true));
        c.addView(note(tr("不注册也能用：改名字、换头像、收藏都能照常，只是资料不会传到云上。",
                "不註冊也能用：改名字、換頭像、收藏都能照常，只是資料不會傳到雲上。",
                "You can use the app unregistered — only nothing gets uploaded.")));

        LinearLayout idRow = Ui.row(this);
        idRow.setGravity(Gravity.CENTER_VERTICAL);
        idRow.setPadding(0, Ui.dp(this, 10), 0, 0);
        TextView idt = Ui.tv(this, tr("账号 ID  ", "帳號 ID  ", "Account ID  "), 12, p.textSub);
        idRow.addView(idt);
        TextView idv = Ui.tv(this, id, 12.5f, p.primary, true);
        idv.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) {
                copy(ProfileStore.id(OnboardActivity.this));
                return true;
            }
        });
        idRow.addView(idv, grow());
        TextView copyBtn = Ui.tv(this, tr("复制", "複製", "Copy"), 11.5f, p.textSub, true);
        copyBtn.setPadding(Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4));
        copyBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { copy(ProfileStore.id(OnboardActivity.this)); }
        });
        idRow.addView(copyBtn);
        c.addView(idRow);
        c.addView(note(tr("随机生成，不会和别人的重；长按 ID 也能复制。",
                "隨機產生，不會和別人的重；長按 ID 也能複製。",
                "Random and collision-free; long-press the ID to copy it.")));

        c.addView(label(tr("设置密码（至少 6 位）", "設定密碼（至少 6 位）", "Password (6+ characters)")));
        pw1 = field(tr("密码", "密碼", "Password"),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        c.addView(pw1, wide());
        c.addView(label(tr("再输一遍", "再輸一遍", "Repeat password")));
        pw2 = field(tr("确认密码", "確認密碼", "Confirm password"),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        c.addView(pw2, wide());
        box.addView(c, wide());

        /* 年龄验证：做成一张自己发光的卡，别再让人找不到 */
        LinearLayout ageCardBox = card();
        ageCardBox.setBackground(Ui.bg(this, p.surfaceAlt, 16f));
        LinearLayout ageHead = Ui.row(this);
        ageHead.setGravity(Gravity.CENTER_VERTICAL);
        TextView ageTitle = Ui.tv(this, tr("① 年龄验证（满 18 才能注册）", "① 年齡驗證（滿 18 才能註冊）",
                "1. Age check (18+ required)"), 13.5f, p.text, true);
        ageHead.addView(ageTitle, grow());
        ageCard = Ui.tv(this, "", 11.5f, p.textSub, true);
        ageHead.addView(ageCard);
        ageCardBox.addView(ageHead);
        TextView ageHint = Ui.tv(this, "", 11.5f, p.textSub);
        ageHint.setPadding(0, Ui.dp(this, 6), 0, 0);
        ageCardBox.addView(ageHint);
        final TextView ageHintRef = ageHint;
        final Runnable paintAge = new Runnable() {
            @Override public void run() {
                String id2 = ProfileStore.id(OnboardActivity.this);
                boolean okAge = AgeCheck.ok(OnboardActivity.this, id2);
                long y = AgeCheck.year(OnboardActivity.this, id2);
                ageCard.setText(okAge ? tr("已验证", "已驗證", "Verified") : tr("点这里填写", "點這裡填寫", "Tap to fill"));
                ageCard.setTextColor(okAge ? p.primary : p.onPrimary);
                ageCard.setBackground(Ui.bg(OnboardActivity.this, okAge ? p.surface : p.primary, 10f));
                ageCard.setPadding(Ui.dp(OnboardActivity.this, 10), Ui.dp(OnboardActivity.this, 5),
                        Ui.dp(OnboardActivity.this, 10), Ui.dp(OnboardActivity.this, 5));
                ageHintRef.setText(okAge
                        ? tr("已验证：" + AgeCheck.pretty(OnboardActivity.this, y) + " · 只存在这台手机上，不上传",
                        "已驗證：" + AgeCheck.pretty(OnboardActivity.this, y) + " · 只存在這台手機上，不上傳",
                        "Verified: " + AgeCheck.pretty(OnboardActivity.this, y) + " · local only")
                        : tr("不填的话，等下点「注册并继续」会直接跳到这里。只在本机算，出生年份不上传。",
                        "不填的話，等下點「註冊並繼續」會直接跳到這裡。只在本機算，出生年份不上傳。",
                        "If empty, tapping Register jumps here. Computed locally; the year is never uploaded."));
            }
        };
        paintAge.run();
        View.OnClickListener ageOpen = new View.OnClickListener() {
            @Override public void onClick(View v) { askAge(paintAge); }
        };
        ageCardBox.setOnClickListener(ageOpen);
        ageHead.setOnClickListener(ageOpen);
        ageHint.setOnClickListener(ageOpen);
        box.addView(ageCardBox, wide());

        /* 条款：勾选放在这里，不再单独弹一整页 */
        LinearLayout termsCard = card();
        terms = new CheckBox(this);
        terms.setTextSize(12);
        terms.setTextColor(p.textSub);
        terms.setText(tr("我已阅读并同意《用户协议》《隐私政策》《社区规则》等条款",
                "我已閱讀並同意《使用者條款》《隱私政策》《社群規則》等條款",
                "I have read and agree to the Terms, Privacy Policy and Community Rules"));
        try { terms.setButtonTintList(android.content.res.ColorStateList.valueOf(p.primary)); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Onboard"); }
        terms.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 2));
        termsCard.addView(terms);
        LinearLayout tRow = Ui.row(this);
        TextView tOpen = Ui.tv(this, tr("查看全部条款 →", "查看全部條款 →", "Read all terms →"), 12, p.primary, true);
        tOpen.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 2));
        tOpen.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { com.clearblue.furrygamehub.legal.Legal.showList(OnboardActivity.this, p); }
                catch (Throwable t) { toast(tr("条款打不开", "條款打不開", "Cannot open terms")); }
            }
        });
        tRow.addView(tOpen);
        termsCard.addView(tRow);
        box.addView(termsCard, wide());

        human = new HumanCheck(this, p.dark ? 0x22FFFFFF : 0x14000000, p.primary, p.textSub,
                tr("按住滑块拖到最右 —— 防止机器注册", "按住滑桿拖到最右 —— 防止機器註冊",
                        "Drag the slider right to prove you're human"),
                tr("已通过", "已通過", "Verified"));
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 46));
        hlp.topMargin = Ui.dp(this, 10);
        box.addView(human, hlp);

        LinearLayout row = buttonRow();
        TextView goReg = pill(tr("注册并继续", "註冊並繼續", "Register and continue"), true);
        goReg.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { doRegister(); }
        });
        row.addView(goReg, grow());
        final TextView later = pill(tr("稍后再说", "稍後再說", "Later"), false);
        later.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { skipRegister(); }
        });
        pad(goReg);
        row.addView(later, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        box.addView(row, wide());

        TextView toLogin = Ui.tv(this, tr("已有账号？用现有账号登录 →", "已有帳號？用現有帳號登入 →",
                "Already have an account? Sign in →"), 12.5f, p.primary, true);
        toLogin.setGravity(Gravity.CENTER);
        toLogin.setPadding(0, Ui.dp(this, 14), 0, Ui.dp(this, 10));
        toLogin.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (!agreeTerms()) return;
                enterLogin();
            }
        });
        box.addView(toLogin);
        return scrollWrap(box);
    }

    private boolean agreeTerms() {
        if (terms == null || !terms.isChecked()) {
            toast(tr("先把下面的条款勾一下", "先把下面的條款勾一下", "Please tick the terms first"));
            return false;
        }
        getSharedPreferences(STATE, MODE_PRIVATE).edit()
                .putBoolean("terms_ok", true)
                .putString("terms_version", com.clearblue.furrygamehub.legal.TermsGate.TERMS_VERSION)
                .putLong("terms_agreed_at", System.currentTimeMillis()).apply();
        return true;
    }

    private void copy(String s) {
        try {
            android.content.ClipboardManager cm =
                    (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            cm.setPrimaryClip(android.content.ClipData.newPlainText("fgh", s));
            toast(tr("已复制", "已複製", "Copied"));
        } catch (Throwable t) {
            toast(tr("复制不了", "複製不了", "Cannot copy"));
        }
    }

    private void askAge(final Runnable after) {
        final LinearLayout body = Ui.col(this);
        body.setPadding(Ui.dp(this, 18), Ui.dp(this, 14), Ui.dp(this, 18), Ui.dp(this, 6));
        body.addView(Ui.tv(this, tr("填出生年份", "填出生年份", "Your birth year"), 15, p.text, true));
        body.addView(note(tr("只为判断是否满 18，只存「已满」和年份在本机，不上传、不进名片。",
                "只為判斷是否滿 18，只存「已滿」和年份在本機，不上傳、不進名片。",
                "Used only to confirm 18+. Stored locally as a yes/no plus the year.")));
        final EditText y = field(tr("例如 2003", "例如 2003", "e.g. 2003"), InputType.TYPE_CLASS_NUMBER);
        long saved = AgeCheck.year(this, ProfileStore.id(this));
        if (saved > 0) y.setText(String.valueOf(saved));
        LinearLayout.LayoutParams ylp = wide();
        ylp.topMargin = Ui.dp(this, 10);
        body.addView(y, ylp);

        FrameLayout wrap = new FrameLayout(this);
        wrap.setBackground(Ui.bg(this, p.surface, 18f));
        wrap.addView(body);

        new AlertDialog.Builder(this)
                .setView(wrap)
                .setPositiveButton(tr("确认", "確認", "OK"), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        String t = y.getText() == null ? "" : y.getText().toString().trim();
                        long yr;
                        try { yr = Long.parseLong(t); } catch (Throwable x) { yr = 0; }
                        if (yr <= 0) {
                            toast(tr("填个年份，比如 2003", "填個年份，比如 2003", "Enter a year, e.g. 2003"));
                            return;
                        }
                        String err = AgeCheck.check(OnboardActivity.this, yr);
                        if (err != null) {
                            toast(err);
                            askAge(after);
                            return;
                        }
                        AgeCheck.pass(OnboardActivity.this, ProfileStore.id(OnboardActivity.this), yr);
                        if (after != null) after.run();
                        toast(tr("年龄验证通过", "年齡驗證通過", "Age verified"));
                    }
                })
                .setNegativeButton(tr("取消", "取消", "Cancel"), null)
                .show();
    }

    private void doRegister() {
        if (busy) return;
        final String id = ProfileStore.id(this);
        String a = pw1.getText() == null ? "" : pw1.getText().toString();
        String b = pw2.getText() == null ? "" : pw2.getText().toString();
        if (!agreeTerms()) return;
        if (!AgeCheck.ok(this, id)) {
            toast(tr("先完成年龄验证（上方那张卡）", "先完成年齡驗證（上方那張卡）", "Finish the age check above first"));
            askAge(new Runnable() {
                @Override public void run() {
                    /* 验证完直接把注册流程接着跑一遍，不用再去找按钮 */
                    doRegister();
                }
            });
            return;
        }
        if (a.trim().length() < 6) {
            toast(tr("密码太短了，至少 6 位", "密碼太短了，至少 6 位", "Use at least 6 characters"));
            return;
        }
        if (!a.equals(b)) {
            toast(tr("两次输入的密码不一样", "兩次輸入的密碼不一樣", "The two passwords differ"));
            return;
        }
        if (human == null || !human.passed()) {
            toast(tr("先把滑块拖到最右边", "先把滑桿拖到最右邊", "Drag the slider first"));
            return;
        }
        busy = true;
        try {
            Account.setPassword(this, id, a, ProfileStore.name(this));
            Account.activate(this, id);
            toast(tr("注册好了", "註冊好了", "Registered"));
            go(1, true);
        } catch (Throwable t) {
            toast(tr("注册没成功：" + t.getMessage(), "註冊沒成功：" + t.getMessage(), "Register failed: " + t.getMessage()));
        } finally {
            busy = false;
        }
    }

    private void skipRegister() {
        if (!agreeTerms()) return;
        toast(tr("没注册也能用，随时在「我的」里补", "沒註冊也能用，隨時在「我的」裡補",
                "You can register later in Me"));
        go(1, true);
    }

    // ------------------------------------------------------------------ 第 2 页：头像与背景

    private View picPage() {
        LinearLayout box = pageBox();
        LinearLayout c = card();
        c.addView(Ui.tv(this, tr("头像与背景", "頭像與背景", "Avatar and cover"), 16, p.text, true));
        c.addView(note(tr("点一下就从相册选，选完可以裁；不设也行，之后在「我的 → 编辑资料」里还能改。",
                "點一下就從相簿選，選完可以裁；不設也行，之後在「我的 → 編輯資料」裡還能改。",
                "Tap to pick from the gallery, then crop. Optional — editable later in Me.")));

        /* 头像 */
        LinearLayout avRow = Ui.row(this);
        avRow.setGravity(Gravity.CENTER_VERTICAL);
        avRow.setPadding(0, Ui.dp(this, 12), 0, 0);
        avatarPrev = new ImageView(this);
        avatarPrev.setBackground(Ui.bg(this, p.surfaceAlt, 40f));
        avatarPrev.setScaleType(ImageView.ScaleType.CENTER_CROP);
        avRow.addView(avatarPrev, new LinearLayout.LayoutParams(Ui.dp(this, 64), Ui.dp(this, 64)));
        LinearLayout avTxt = Ui.col(this);
        avTxt.setPadding(Ui.dp(this, 12), 0, 0, 0);
        avTxt.addView(Ui.tv(this, tr("头像", "頭像", "Avatar"), 13.5f, p.text, true));
        avatarHint = Ui.tv(this, "", 11.5f, p.textSub);
        avTxt.addView(avatarHint);
        avRow.addView(avTxt, grow());
        TextView avBtn = pill(tr("选图", "選圖", "Pick"), false);
        avBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                ProfileEdit.pickAvatar(OnboardActivity.this, new Runnable() {
                    @Override public void run() { refreshPic(); }
                });
            }
        });
        avRow.addView(avBtn);
        c.addView(avRow, wide());

        /* 背景 */
        bannerPrev = new ImageView(this);
        bannerPrev.setBackground(Ui.bg(this, p.surfaceAlt, 14f));
        bannerPrev.setScaleType(ImageView.ScaleType.CENTER_CROP);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 96));
        blp.topMargin = Ui.dp(this, 14);
        c.addView(bannerPrev, blp);
        LinearLayout bnRow = Ui.row(this);
        bnRow.setGravity(Gravity.CENTER_VERTICAL);
        bnRow.setPadding(0, Ui.dp(this, 8), 0, 0);
        LinearLayout bnTxt = Ui.col(this);
        bnTxt.addView(Ui.tv(this, tr("个人页背景图", "個人頁背景圖", "Profile cover"), 13.5f, p.text, true));
        bannerHint = Ui.tv(this, "", 11.5f, p.textSub);
        bnTxt.addView(bannerHint);
        bnRow.addView(bnTxt, grow());
        TextView bnBtn = pill(tr("选图", "選圖", "Pick"), false);
        bnBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                ProfileEdit.pickBanner(OnboardActivity.this, new Runnable() {
                    @Override public void run() { refreshPic(); }
                });
            }
        });
        bnRow.addView(bnBtn);
        c.addView(bnRow, wide());
        box.addView(c, wide());

        LinearLayout row = buttonRow();
        TextView back = pill(tr("上一步", "上一步", "Back"), false);
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { go(0, false); }
        });
        row.addView(back, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView next = pill(tr("下一步", "下一步", "Next"), true);
        next.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { go(2, true); }
        });
        pad(back);
        row.addView(next, grow());
        box.addView(row, wide());

        TextView skip = Ui.tv(this, tr("这步先跳过", "這步先跳過", "Skip this step"), 12.5f, p.textSub, true);
        skip.setGravity(Gravity.CENTER);
        skip.setPadding(0, Ui.dp(this, 14), 0, Ui.dp(this, 10));
        skip.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { go(2, true); }
        });
        box.addView(skip);
        return scrollWrap(box);
    }

    private void refreshPic() {
        if (avatarPrev == null || bannerPrev == null) return;
        try {
            if (ProfileStore.hasAvatar(this)) {
                Bitmap a = Img.avatar(this, ProfileStore.avatarFile(this));
                if (a != null) {
                    avatarPrev.setImageBitmap(a);
                    avatarHint.setText(tr("已设置 · 点右边可换", "已設定 · 點右邊可換", "Set · tap to change"));
                }
            } else {
                avatarPrev.setImageDrawable(null);
                avatarHint.setText(tr("还没设，用默认头像", "還沒設，用預設頭像", "Not set — default icon"));
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Onboard"); }
        try {
            if (ProfileStore.hasBanner(this)) {
                Bitmap b = ProfileEdit.bannerBitmap(this, 900);
                if (b != null) {
                    bannerPrev.setImageBitmap(b);
                    bannerHint.setText(tr("已设置 · 点右边可换", "已設定 · 點右邊可換", "Set · tap to change"));
                }
            } else {
                bannerPrev.setImageDrawable(null);
                bannerHint.setText(tr("还没设，用纯色底", "還沒設，用純色底", "Not set — solid colour"));
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Onboard"); }
    }

    // ------------------------------------------------------------------ 第 3 页：名称 / 简介 / 标签

    private View textPage() {
        LinearLayout box = pageBox();
        LinearLayout c = card();
        c.addView(Ui.tv(this, tr("名称、简介、标签", "名稱、簡介、標籤", "Name, bio, tags"), 16, p.text, true));
        c.addView(note(tr("名称默认就是 ID；简介和标签都会显示在你的名片上。",
                "名稱預設就是 ID；簡介和標籤都會顯示在你的名片上。",
                "The name defaults to your ID; bio and tags show on your card.")));

        c.addView(label(tr("名称", "名稱", "Name")));
        nameIn = field(tr("比如：清蓝", "比如：清藍", "e.g. ClearBlue"), InputType.TYPE_CLASS_TEXT);
        nameIn.setText(ProfileStore.name(this));
        c.addView(nameIn, wide());

        c.addView(label(tr("简介", "簡介", "Bio")));
        bioIn = field(tr("一句介绍自己（可留空）", "一句介紹自己（可留空）", "One line about you (optional)"),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        bioIn.setText(ProfileStore.bio(this));
        c.addView(bioIn, wide());

        c.addView(label(tr("标签", "標籤", "Tags")));
        tagsIn = field(tr("用逗号或空格分开，比如：兽设 画画 音乐", "用逗號或空格分開，比如：獸設 畫畫 音樂",
                "Separate with commas or spaces"), InputType.TYPE_CLASS_TEXT);
        List<String> tg = ProfileStore.tags(this);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < tg.size(); i++) {
            if (i > 0) sb.append(' ');
            sb.append(tg.get(i));
        }
        tagsIn.setText(sb.toString());
        c.addView(tagsIn, wide());
        box.addView(c, wide());

        LinearLayout row = buttonRow();
        TextView back = pill(tr("上一步", "上一步", "Back"), false);
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { go(1, false); }
        });
        row.addView(back, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView next = pill(tr("保存并继续", "儲存並繼續", "Save and continue"), true);
        next.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { saveText(); go(3, true); }
        });
        pad(back);
        row.addView(next, grow());
        box.addView(row, wide());

        TextView skip = Ui.tv(this, tr("这步先跳过", "這步先跳過", "Skip this step"), 12.5f, p.textSub, true);
        skip.setGravity(Gravity.CENTER);
        skip.setPadding(0, Ui.dp(this, 14), 0, Ui.dp(this, 10));
        skip.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { go(3, true); }
        });
        box.addView(skip);
        return scrollWrap(box);
    }

    private void saveText() {
        try {
            String nm = nameIn.getText() == null ? "" : nameIn.getText().toString().trim();
            if (nm.length() > 0 && !nm.equals(ProfileStore.name(this))) ProfileStore.setName(this, nm);
            String bio = bioIn.getText() == null ? "" : bioIn.getText().toString().trim();
            if (!bio.equals(ProfileStore.bio(this))) ProfileStore.setBio(this, bio);
            String raw = tagsIn.getText() == null ? "" : tagsIn.getText().toString().trim();
            List<String> now = new ArrayList<String>();
            if (raw.length() > 0) {
                String[] parts = raw.split("[,，、\\s]+");
                for (String s : parts) {
                    String v = s.trim();
                    if (v.length() == 0) continue;
                    if (now.size() >= 6) break;
                    if (!now.contains(v)) now.add(v);
                }
            }
            ProfileStore.setTags(this, now);
        } catch (Throwable t) {
            toast(tr("保存没成功：" + t.getMessage(), "儲存沒成功：" + t.getMessage(), "Save failed: " + t.getMessage()));
        }
    }

    // ------------------------------------------------------------------ 第 4 页：自动上传

    private View autoPage() {
        LinearLayout box = pageBox();
        LinearLayout c = card();
        c.addView(Ui.tv(this, tr("自动上传", "自動上傳", "Auto upload"), 16, p.text, true));
        c.addView(note(tr("开启后：改完资料歇 5 秒就自己传到 Gitee / 云端，换手机也能看到；"
                        + "关掉的话只有你手动点「上传」才发。两种都不影响本机使用。",
                "開啟後：改完資料歇 5 秒就自己傳到 Gitee / 雲端，換手機也能看到；"
                        + "關掉的話只有你手動點「上傳」才發。兩種都不影響本機使用。",
                "On: edits upload themselves 5 seconds after you stop. Off: only when you tap Upload. "
                        + "Either way the app works locally.")));

        LinearLayout sw = Ui.row(this);
        sw.setGravity(Gravity.CENTER_VERTICAL);
        sw.setPadding(0, Ui.dp(this, 14), 0, Ui.dp(this, 6));
        autoUp = new CheckBox(this);
        autoUp.setTextSize(13.5f);
        autoUp.setTextColor(p.text);
        autoUp.setText(tr("开启自动上传", "開啟自動上傳", "Turn on auto upload"));
        autoUp.setChecked(!CloudCard.autoOff(this));
        try { autoUp.setButtonTintList(android.content.res.ColorStateList.valueOf(p.primary)); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Onboard"); }
        autoUp.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                CloudCard.setAutoOff(OnboardActivity.this, !autoUp.isChecked());
            }
        });
        sw.addView(autoUp, grow());
        c.addView(sw, wide());
        box.addView(c, wide());

        LinearLayout row = buttonRow();
        TextView back = pill(tr("上一步", "上一步", "Back"), false);
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { go(2, false); }
        });
        row.addView(back, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView fin = pill(tr("完成", "完成", "Done"), true);
        fin.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finishUp(); }
        });
        pad(back);
        row.addView(fin, grow());
        box.addView(row, wide());
        return scrollWrap(box);
    }

    // ------------------------------------------------------------------ 登录（第 4 页的另一种形态）

    private void enterLogin() {
        loginMode = true;
        pages[3] = loginPage();
        /* 登录路径：注册页之后直接到最后一页，中间两页自动跳过 */
        go(3, true);
    }

    private View loginPage() {
        LinearLayout box = pageBox();
        LinearLayout c = card();
        c.addView(Ui.tv(this, tr("登录已有账号", "登入已有帳號", "Sign in"), 16, p.text, true));
        c.addView(note(tr("已经在这台手机上注册过的话，直接登进来；登录后资料按那个账号显示。",
                "已經在這台手機上註冊過的話，直接登進來；登入後資料按那個帳號顯示。",
                "If this account already exists on this phone, sign in directly.")));

        c.addView(label(tr("账号 ID", "帳號 ID", "Account ID")));
        loginId = field(tr("你的 ID", "你的 ID", "Your ID"), InputType.TYPE_CLASS_TEXT);
        c.addView(loginId, wide());
        c.addView(label(tr("密码", "密碼", "Password")));
        loginPw = field(tr("密码", "密碼", "Password"),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        c.addView(loginPw, wide());
        box.addView(c, wide());

        LinearLayout row = buttonRow();
        TextView back = pill(tr("返回注册", "返回註冊", "Back to sign-up"), false);
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                loginMode = false;
                pages[3] = autoPage();
                step = -1;
                go(0, false);
            }
        });
        row.addView(back, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView ok = pill(tr("登录", "登入", "Sign in"), true);
        ok.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { doLogin(); }
        });
        pad(back);
        row.addView(ok, grow());
        box.addView(row, wide());
        return scrollWrap(box);
    }

    private void doLogin() {
        String id = loginId.getText() == null ? "" : loginId.getText().toString().trim();
        String pw = loginPw.getText() == null ? "" : loginPw.getText().toString();
        if (id.length() == 0 || pw.length() == 0) {
            toast(tr("ID 和密码都填一下", "ID 和密碼都填一下", "Fill in both ID and password"));
            return;
        }
        boolean ok;
        try { ok = Account.loginLocal(this, id, pw); } catch (Throwable t) { ok = false; }
        if (!ok) {
            toast(tr("ID 或密码不对", "ID 或密碼不對", "Wrong ID or password"));
            return;
        }
        summary(true);
    }

    // ------------------------------------------------------------------ 收尾 / 清单

    private void finishUp() {
        try { CloudCard.setSyncReady(this); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Onboard"); }
        try { CloudCard.autoSync(this); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Onboard"); }
        summary(Account.registered(this));
    }

    private void summary(boolean registered) {
        markDone(this);
        LinearLayout box = pageBox();
        LinearLayout c = card();
        String head = registered
                ? (loginMode ? tr("登录成功", "登入成功", "Signed in") : tr("注册成功", "註冊成功", "Registered"))
                : tr("先这样用也行", "先這樣用也行", "Ready to go");
        c.addView(Ui.tv(this, head, 17, p.text, true));
        c.addView(note(registered
                ? tr("下面是这次设好的东西，之后都能在「我的 → 编辑资料」里改。",
                "下面是這次設好的東西，之後都能在「我的 → 編輯資料」裡改。",
                "Here is what you just set up — all editable later in Me.")
                : tr("没注册：资料只留在这台手机上，不会上传。随时能在「我的」里补注册。",
                "沒註冊：資料只留在這台手機上，不會上傳。隨時能在「我的」裡補註冊。",
                "Unregistered: everything stays on this phone. You can register later in Me.")));

        String id = ProfileStore.id(this);
        List<String> tags = ProfileStore.tags(this);
        String tagText = tags.isEmpty() ? tr("没设", "沒設", "not set") : join(tags);
        String bio = ProfileStore.bio(this);
        boolean ageOk = AgeCheck.ok(this, id);
        addRow(c, tr("账号 ID", "帳號 ID", "Account ID"), id, true);
        addRow(c, tr("注册", "註冊", "Registered"), registered ? tr("已注册", "已註冊", "yes") : tr("没注册", "沒註冊", "no"), registered);
        addRow(c, tr("名称", "名稱", "Name"), ProfileStore.name(this), true);
        addRow(c, tr("简介", "簡介", "Bio"), bio.length() == 0 ? tr("没设", "沒設", "not set") : bio, bio.length() > 0);
        addRow(c, tr("标签", "標籤", "Tags"), tagText, !tags.isEmpty());
        addRow(c, tr("头像", "頭像", "Avatar"), ProfileStore.hasAvatar(this) ? tr("已设置", "已設定", "set") : tr("没设", "沒設", "not set"), ProfileStore.hasAvatar(this));
        addRow(c, tr("背景图", "背景圖", "Cover"), ProfileStore.hasBanner(this) ? tr("已设置", "已設定", "set") : tr("没设", "沒設", "not set"), ProfileStore.hasBanner(this));
        addRow(c, tr("自动上传", "自動上傳", "Auto upload"), CloudCard.autoOff(this) ? tr("已关掉（手动上传）", "已關掉（手動上傳）", "off (manual)") : tr("已开启", "已開啟", "on"), !CloudCard.autoOff(this));
        addRow(c, tr("年龄验证", "年齡驗證", "Age check"), ageOk ? tr("已验证", "已驗證", "verified") : tr("未验证", "未驗證", "not verified"), ageOk);
        box.addView(c, wide());

        TextView done = pill(tr("进入软件", "進入軟體", "Open the app"), true);
        LinearLayout.LayoutParams dlp = wide();
        dlp.topMargin = Ui.dp(this, 16);
        done.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { leave(); }
        });
        box.addView(done, dlp);

        TextView again = Ui.tv(this, tr("还想再改一遍资料", "還想再改一遍資料", "Edit again"), 12.5f, p.textSub, true);
        again.setGravity(Gravity.CENTER);
        again.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 10));
        again.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                loginMode = false;
                pages[3] = autoPage();
                go(1, false);
            }
        });
        box.addView(again);

        holder.removeAllViews();
        View v = scrollWrap(box);
        v.setAlpha(0f);
        holder.addView(v, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        v.animate().alpha(1f).setDuration(240).start();
        step = 3;
        stepText.setText(tr("完成", "完成", "Done"));
        headSub.setText("");
    }

    private void addRow(LinearLayout parent, String key, String value, boolean ok) {
        LinearLayout r = Ui.row(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, Ui.dp(this, 7), 0, Ui.dp(this, 7));
        TextView k = Ui.tv(this, key, 12.5f, p.textSub);
        r.addView(k, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.9f));
        TextView v = Ui.tv(this, value, 12.5f, ok ? p.text : p.textSub, ok);
        v.setGravity(Gravity.END);
        r.addView(v, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.6f));
        parent.addView(r, wide());
        View line = new View(this);
        line.setBackgroundColor(p.divider);
        parent.addView(line, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(this, 0.5f))));
    }

    private String join(List<String> tags) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < tags.size(); i++) {
            if (i > 0) sb.append(" · ");
            sb.append(tags.get(i));
        }
        return sb.toString();
    }

    private void leave() {
        try {
            markDone(this);
            setResult(RESULT_OK);
            finish();
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Onboard"); }
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (ProfileEdit.onResult(this, req, res, data)) return;
    }
}
