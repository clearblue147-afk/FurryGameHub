package com.clearblue.furrygamehub.page;

import com.clearblue.furrygamehub.R;
import com.clearblue.furrygamehub.L10n;
import com.clearblue.furrygamehub.LocaleHelper;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/**
 * 他人视角：别人打开你的个人页时看到的那一屏。
 *
 * 和个人页共用一个数据源（ProfileStore），但整页只读——没有名称输入、没有标签增删、
 * 没有选图入口，也不弹任何对话框。入口在个人页的「个人资料」区最后一行。
 */
public class ProfileGuestActivity extends Activity implements com.clearblue.furrygamehub.ui.Refreshable {

    private Palette p;
    private LayoutCfg cfg;
    private boolean glass;
    private BounceScrollView scroll;
    private GlassParallax parallax;

    private static final int PAGE = 50;
    private LinearLayout tabsRow;
    private LinearLayout listBox;
    private LinearLayout pagerRow;
    private int tabIndex;
    private int page;

    private int imgBottom;
    private int avatarTop;
    private int avatarPx;

    /** 下拉刷新：这一页把自己重建一遍，数据重新读。 */
    @Override public void reload() {
        try { recreate(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "ProfileGuestActivity"); }
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        try { CrashLog.install(getApplicationContext()); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "ProfileGuestActivity"); }
        try { AppLog.init(getApplicationContext()); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "ProfileGuestActivity"); }
        applyTheme();
        p = Palette.of(this);
        cfg = LayoutCfg.compute(this);
        Ui.setScale(cfg.textScale * LocaleHelper.fontFactor(this));
        setContentView(build());
        com.clearblue.furrygamehub.ui.GlassLayer.attach(this);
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
        int h = getResources().getDisplayMetrics().heightPixels;
        /* 和「个人」页同一套规则：背景图只在薄荷风格画，玻璃 / 新春 2027 不建这个组件、也不留空位 */
        boolean heroImg = !glass && !p.spring;
        imgBottom = heroImg ? (int) (h * 2.15f / 6f) : 0;
        avatarPx = Ui.dp(this, 96);
        avatarTop = heroImg ? imgBottom + Ui.dp(this, 18) - avatarPx
                : Ui.dp(this, 78) + SystemBars.top();

        FrameLayout root = new FrameLayout(this);
        if (!com.clearblue.furrygamehub.ui.SpringStyle.paintPaper(this, root)) root.setBackgroundColor(p.bg);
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
        if (glass) scroll.setTag(R.id.tag_glass_page_root, Boolean.TRUE);
        LinearLayout col = Ui.col(this);
        col.setClipChildren(false);
        col.setClipToPadding(false);
        scroll.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        col.addView(hero());

        LinearLayout body = Ui.col(this);
        body.setPadding(Ui.dp(this, 18) + SystemBars.left(), 0,
                Ui.dp(this, 18) + SystemBars.right(), Ui.dp(this, 26) + SystemBars.bottom());
        col.addView(body, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        body.addView(Ui.spacer(this, 12));

        /* 明确的身份提示：这一屏是访客看到的，不是编辑界面。 */
        LinearLayout note = Ui.col(this);
        note.setPadding(Ui.dp(this, 14), Ui.dp(this, 11), Ui.dp(this, 14), Ui.dp(this, 11));
        note.setBackground(glass ? GlassStyle.panel(this, 14) : Ui.bg(this, p.surface, 14));
        TextView noteText = Ui.tv(this,
                tr("这是其他用户打开你的个人页时看到的样子，只读、不能在这里改。",
                        "這是其他使用者開啟你的個人頁時看到的樣子，唯讀、不能在這裡改。",
                        "This is what other people see when they open your profile. Read only."),
                12.5f, p.textSub);
        if (glass) GlassPages.legible(this, p, noteText);
        note.addView(noteText);
        body.addView(note);

        body.addView(Ui.spacer(this, 10));
        body.addView(bioCard());
        /* 精选图片这一栏以前只有云名片和「个人」页有，他人视角里缺了 —— 补上，跟名片对齐 */
        View photos = highlightsCard();
        if (photos != null) {
            body.addView(Ui.spacer(this, 8));
            body.addView(photos);
        }
        body.addView(Ui.spacer(this, 8));
        Pages.sectionTitle(this, p, body, tr("公开数据", "公開資料", "Public stats"));

        /* 分页栏：像抖音的「作品」那样按栏目切，但每条占一行，不做视频宫格。 */
        tabsRow = Ui.row(this);
        tabsRow.setGravity(Gravity.CENTER_VERTICAL);
        tabsRow.setPadding(0, 0, 0, Ui.dp(this, 10));
        body.addView(tabsRow);

        listBox = Ui.col(this);
        body.addView(listBox);

        pagerRow = Ui.row(this);
        pagerRow.setGravity(Gravity.CENTER_VERTICAL);
        pagerRow.setPadding(0, Ui.dp(this, 12), 0, 0);
        body.addView(pagerRow);

        renderTabs();

        root.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (glass) GlassPageCapture.attach(scroll);
        return root;
    }

    /** 他人视角里的「精选图片」：跟着公开开关走，关掉就整块不出现。 */
    private View highlightsCard() {
        try {
            if (!ProfileStore.photoPublic(this)) return null;
            final java.util.List<Integer> slots = PhotoStore.slots(this);
            if (slots.isEmpty()) return null;
            LinearLayout box = Ui.col(this);
            box.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
            if (glass) box.setBackground(GlassStyle.panel(this, 18));
            else box.setBackground(Ui.bg(this, p.surface, 18));
            LinearLayout head = Ui.row(this);
            head.setGravity(Gravity.CENTER_VERTICAL);
            TextView t = Ui.tv(this, tr("精选图片", "精選圖片", "Highlights"), 14, p.text, true);
            if (glass) GlassPages.legible(this, p, t);
            head.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView n = Ui.tv(this, slots.size() + "/" + PhotoStore.MAX, 11.5f, p.primary, true);
            head.addView(n);
            box.addView(head);
            TextView hint = Ui.tv(this, tr("点一张看大图", "點一張看大圖", "Tap to enlarge"), 10.5f, p.textSub);
            hint.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 8));
            box.addView(hint);
            FlowLayout flow = new FlowLayout(this, Ui.dp(this, 8), Ui.dp(this, 8));
            int side = Ui.dp(this, 76);
            for (final int slot : slots) {
                ImageView iv = new ImageView(this);
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                iv.setImageBitmap(com.clearblue.furrygamehub.ui.Img.decodeSampled(
                        PhotoStore.file(this, slot), 320));
                GradientDrawable g = new GradientDrawable();
                g.setColor(0xFFEDF3F3);
                g.setCornerRadius(Ui.dp(this, 12));
                iv.setBackground(g);
                iv.setClipToOutline(true);
                iv.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { showBig(slot, slots); }
                });
                flow.addView(iv, new LinearLayout.LayoutParams(side, side));
            }
            box.addView(flow);
            return box;
        } catch (Throwable t) {
            return null;
        }
    }

    /** 大图：一张 + 描述 + 左右翻。 */
    private void showBig(int slot, java.util.List<Integer> slots) {
        LinearLayout body = Ui.col(this);
        body.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 10));
        int idx = slots.indexOf(slot);
        ImageView iv = new ImageView(this);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setImageBitmap(com.clearblue.furrygamehub.ui.Img.decodeSampled(PhotoStore.file(this, slot), 1080));
        iv.setAdjustViewBounds(true);
        body.addView(iv);
        String d = PhotoStore.desc(this, slot);
        if (d != null && d.length() > 0) {
            TextView dt = Ui.tv(this, d, 12.5f, p.textSub);
            dt.setPadding(0, Ui.dp(this, 8), 0, 0);
            body.addView(dt);
        }
        TextView counter = Ui.tv(this, (idx + 1) + " / " + slots.size(), 11.5f, p.textSub);
        counter.setPadding(0, Ui.dp(this, 6), 0, 0);
        body.addView(counter);
        Sheet.show(this, p, body);
    }

    /** 头部：背景图满幅铺满 + 由下往上的收口 + 返回 + 头像 + 只读名称卡。 */
    private View hero() {
        int overlap = avatarPx / 2;
        int textGap = Ui.dp(this, 6);
        int heroH = avatarTop + avatarPx + Ui.dp(this, 8);

        FrameLayout hero = new FrameLayout(this);
        hero.setClipChildren(false);
        hero.setClipToPadding(false);
        hero.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, heroH));

        Bitmap cover = (!glass && !p.spring && ProfileStore.hasBanner(this))
                ? ProfileEdit.bannerBitmap(this, 0) : null;
        PageMe.BannerView banner = null;
        if (cover != null && imgBottom > 0) {
            banner = new PageMe.BannerView(this);
            banner.setCover(cover);
        }
        if (banner != null) {
            hero.addView(banner, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, imgBottom));
        }

        View fade = null;
        if (imgBottom > 0) {
        fade = new View(this);
        int base = glass ? 205 : 255;
        int bottom = p.bg;
        int solid = Color.argb(base, Color.red(bottom), Color.green(bottom), Color.blue(bottom));
        int near = Color.argb((int) (base * 0.72f), Color.red(bottom), Color.green(bottom), Color.blue(bottom));
        int mid = Color.argb((int) (base * 0.34f), Color.red(bottom), Color.green(bottom), Color.blue(bottom));
        fade.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,
                new int[]{solid, near, mid, Color.TRANSPARENT}));
        FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, imgBottom - (int) (getResources().getDisplayMetrics().heightPixels * 0.92f / 6f)));
        flp.topMargin = (int) (getResources().getDisplayMetrics().heightPixels * 0.92f / 6f);
        hero.addView(fade, flp);
        }

        boolean hasImg = cover != null;
        LinearLayout topRow = Ui.row(this);
        topRow.setGravity(Gravity.CENTER_VERTICAL);
        topRow.setPadding(0, Ui.dp(this, 10), 0, 0);
        TextView back = Ui.tv(this, "‹  " + tr("返回", "返回", "Back"), 14,
                hasImg ? 0xFFFFFFFF : p.text, true);
        back.setShadowLayer(hasImg ? Ui.dp(this, 6) : 0, 0, Ui.dp(this, 1), 0x88000000);
        back.setPadding(0, Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        topRow.addView(back);
        TextView tag = Ui.tv(this, tr("他人视角", "他人視角", "Guest view"), 12,
                hasImg ? 0xCCFFFFFF : p.textSub);
        tag.setShadowLayer(hasImg ? Ui.dp(this, 5) : 0, 0, Ui.dp(this, 1), 0x88000000);
        tag.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6));
        GradientDrawable chip = new GradientDrawable();
        chip.setCornerRadius(Ui.dp(this, 20));
        chip.setColor(hasImg ? 0x33FFFFFF : (p.dark ? 0x22FFFFFF : 0x14000000));
        tag.setBackground(chip);
        topRow.addView(tag);
        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.leftMargin = Ui.dp(this, 18) + SystemBars.left();
        tlp.topMargin = Ui.dp(this, 6) + SystemBars.top();
        hero.addView(topRow, tlp);

        FrameLayout row = new FrameLayout(this);
        int rowH = avatarPx + Ui.dp(this, 6);

        LinearLayout panel = Ui.col(this);
        panel.setPadding(overlap + textGap, Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 11));
        panel.setBackground(glass ? GlassStyle.panel(this, 16f) : Ui.bg(this, p.surface, 16));
        String name = ProfileStore.name(this);
        String id = ProfileStore.id(this);
        /* 名称一行、ID 一行：名称长到放不下时只在名称行省略，ID 不会再被括号挤没。 */
        LinearLayout nameRow = Ui.row(this);
        nameRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView nameView = Ui.tv(this, name.length() == 0 ? id : name, 19, p.text, true);
        nameView.setSingleLine(true);
        nameView.setEllipsize(TextUtils.TruncateAt.END);
        if (glass) GlassPages.legible(this, p, nameView);
        nameRow.addView(nameView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        /* 自己拿到过称号、又开着显示，预览里也照着色块+头像框显示出来 */
        String myTi = com.clearblue.furrygamehub.data.TitleStore.self(this);
        if (myTi.length() > 0 && com.clearblue.furrygamehub.data.TitleStore.show(this)) {
            nameRow.addView(Ui.hspacer(this, 6));
            nameRow.addView(com.clearblue.furrygamehub.ui.TitleLook.chip(this, p, myTi,
                    com.clearblue.furrygamehub.data.TitleStore.selfStyle(this)));
        }
        panel.addView(nameRow);
        /* 等级：只显示一个数字，经验明细不上传 */
        TextView lvTv = Ui.tv(this, "Lv." + com.clearblue.furrygamehub.data.Xp.level(this, id),
                10.5f, p.primary, true);
        lvTv.setPadding(0, Ui.dp(this, 3), 0, 0);
        if (glass) GlassPages.legible(this, p, lvTv);
        panel.addView(lvTv);
        TextView idView = Ui.tv(this, id, 11.5f, p.textSub);
        idView.setSingleLine(true);
        idView.setEllipsize(TextUtils.TruncateAt.END);
        idView.setPadding(0, Ui.dp(this, 2), 0, 0);
        if (glass) GlassPages.legible(this, p, idView);
        panel.addView(idView);
        CopyHint.attach(this, p, nameView, true);
        CopyHint.attach(this, p, idView, false);
        TextView stats = Ui.tv(this, tr("收藏 ", "收藏 ", "Saved ") + favCount()
                + tr(" · 使用 ", " · 使用 ", " · Days ") + ProfileStore.days(this)
                + tr(" 天 · 下载 ", " 天 · 下載 ", " · Downloads ") + ProfileStore.downloads(this)
                + tr(" 次", " 次", ""), 11.5f, p.textSub);
        stats.setSingleLine(true);
        stats.setPadding(0, Ui.dp(this, 5), 0, Ui.dp(this, 7));
        if (glass) GlassPages.legible(this, p, stats);
        panel.addView(stats);
        View line = new View(this);
        line.setBackgroundColor(p.divider);
        panel.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                Math.max(1, Ui.dp(this, 0.8f))));

        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.leftMargin = Ui.dp(this, 18) + SystemBars.left() + overlap;
        plp.rightMargin = Ui.dp(this, 18) + SystemBars.right();
        plp.bottomMargin = Ui.dp(this, 6);
        plp.gravity = Gravity.BOTTOM;
        row.addView(panel, plp);

        android.widget.ImageView avatar = new android.widget.ImageView(this);
        avatar.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
        int px = Ui.dp(this, 110);
        Bitmap circle = null;
        if (ProfileStore.hasAvatar(this)) {
            Bitmap raw = ProfileEdit.avatarBitmap(this);
            if (raw != null) circle = circleBitmap(raw, px);
        }
        String avatarTi = com.clearblue.furrygamehub.data.TitleStore.self(this);
        boolean showTi = avatarTi.length() > 0 && com.clearblue.furrygamehub.data.TitleStore.show(this);
        int[] look = showTi ? com.clearblue.furrygamehub.data.TitleStore.selfStyle(this)
                : com.clearblue.furrygamehub.ui.TitleLook.plain();
        if (circle == null) {
            circle = DefaultAvatar.bitmap(px, DefaultAvatar.tintFor(id));
        }
        avatar.setImageBitmap(com.clearblue.furrygamehub.ui.TitleLook.avatar(circle, px, look, showTi));
        avatar.setBackground(null);
        FrameLayout.LayoutParams alp = new FrameLayout.LayoutParams(avatarPx, avatarPx);
        alp.leftMargin = Ui.dp(this, 18) + SystemBars.left();
        alp.bottomMargin = Ui.dp(this, 6);
        alp.gravity = Gravity.BOTTOM | Gravity.START;
        row.addView(avatar, alp);

        FrameLayout.LayoutParams rlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, rowH);
        rlp.topMargin = avatarTop;
        hero.addView(row, rlp);
        return hero;
    }

    private View bioCard() {
        LinearLayout card = Ui.col(this);
        card.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
        card.setBackground(glass ? GlassStyle.panel(this, 18f) : Ui.bg(this, p.surface, 18));
        TextView head = Ui.tv(this, tr("简介", "簡介", "Bio"), 11.5f, p.textSub);
        if (glass) GlassPages.legible(this, p, head);
        card.addView(head);

        String bio = ProfileStore.bio(this);
        TextView text = Ui.tv(this, bio.length() == 0 ? tr("还没有写简介", "還沒有寫簡介", "No bio yet") : bio,
                14.5f, bio.length() == 0 ? p.textSub : p.text);
        text.setPadding(0, Ui.dp(this, 7), 0, Ui.dp(this, 2));
        text.setLineSpacing(Ui.dp(this, 2), 1f);
        if (glass) GlassPages.legible(this, p, text);
        card.addView(text);

        List<String> tags = ProfileStore.tags(this);
        if (!tags.isEmpty()) {
            FlowLayout flow = new FlowLayout(this, Ui.dp(this, 7), Ui.dp(this, 7));
            LinearLayout wrap = Ui.col(this);
            wrap.setPadding(0, Ui.dp(this, 9), 0, 0);
            wrap.addView(flow);
            for (int i = 0; i < tags.size(); i++) {
                flow.addView(ProfileEdit.chipView(this, p, tags.get(i), false, ProfileStore.tagColor(this, tags.get(i))));
            }
            card.addView(wrap);
        }
        return card;
    }

    private int dim(int c) {
        return Color.argb(255, (int) (Color.red(c) * 0.70f),
                (int) (Color.green(c) * 0.70f), (int) (Color.blue(c) * 0.70f));
    }

    private static Bitmap circleBitmap(Bitmap src, int sizePx) {
        if (src == null) return null;
        Bitmap out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        android.graphics.BitmapShader shader = new android.graphics.BitmapShader(
                src, android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP);
        float scale = sizePx / (float) Math.min(src.getWidth(), src.getHeight());
        android.graphics.Matrix m = new android.graphics.Matrix();
        m.postScale(scale, scale);
        m.postTranslate((sizePx - src.getWidth() * scale) / 2f, (sizePx - src.getHeight() * scale) / 2f);
        shader.setLocalMatrix(m);
        paint.setShader(shader);
        c.drawCircle(sizePx / 2f, sizePx / 2f, sizePx / 2f, paint);
        return out;
    }


    /** 当前公开的栏目：隐藏的不出现在分栏里。 */
    private String[] visibleTabs() {
        List<String> keys = new java.util.ArrayList<String>();
        if (ProfileStore.pub(this, "fav")) keys.add("fav");
        if (ProfileStore.pub(this, "rec")) keys.add("rec");
        if (ProfileStore.pub(this, "web")) keys.add("web");
        if (ProfileStore.pub(this, "history")) keys.add("history");
        return keys.toArray(new String[0]);
    }

    private void renderTabs() {
        if (tabsRow == null) return;
        tabsRow.removeAllViews();
        final String[] keys = visibleTabs();
        if (keys.length == 0) {
            tabIndex = 0;
            listBox.removeAllViews();
            pagerRow.removeAllViews();
            TextView none = Ui.tv(this, tr("对方把公开内容都关掉了。", "對方把公開內容都關掉了。",
                    "Everything public is turned off."), 13, p.textSub);
            listBox.addView(none);
            return;
        }
        if (tabIndex >= keys.length) tabIndex = 0;
        for (int i = 0; i < keys.length; i++) {
            final int idx = i;
            boolean on = i == tabIndex;
            TextView tab = Ui.tv(this, tabLabel(keys[i]), 13, on ? (p.dark ? 0xFF0B1F19 : 0xFFFFFFFF) : p.text,
                    on);
            tab.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 8));
            tab.setBackground(Ui.bg(this, on ? p.primary : (p.dark ? 0x22FFFFFF : 0x14000000), 20f));
            tab.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    tabIndex = idx;
                    page = 0;
                    renderTabs();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = Ui.dp(this, 8);
            tabsRow.addView(tab, lp);
        }
        renderList(keys[tabIndex]);
    }

    private String tabLabel(String key) {
        if ("fav".equals(key)) return tr("内容收藏", "內容收藏", "Content");
        if ("rec".equals(key)) return tr("推荐", "推薦", "Picks");
        if ("web".equals(key)) return tr("网页收藏", "網頁收藏", "Web pages");
        return tr("浏览历史", "瀏覽歷史", "History");
    }

    /** 一行一条：标题在上、来源/描述在下，50 条一页。 */
    private void renderList(String key) {
        listBox.removeAllViews();
        pagerRow.removeAllViews();

        java.util.List<String[]> rows = new java.util.ArrayList<String[]>();
        if ("fav".equals(key)) {
            for (FavStore.Item it : FavStore.list(this)) {
                rows.add(new String[]{it.title, it.type + " · " + tr("第 ", "第 ", "#") + (it.index + 1)
                        + tr(" 项", " 項", "")});
            }
        } else if ("rec".equals(key)) {
            for (ProfileStore.Rec r : ProfileStore.recs(this)) {
                String d = r.desc == null ? "" : r.desc.trim();
                rows.add(new String[]{r.title, d.length() == 0 ? tr("推荐", "推薦", "Recommended") : d});
            }
        } else if ("web".equals(key)) {
            for (WebStore.Item it : WebStore.favorites(this)) {
                rows.add(new String[]{it.title == null || it.title.length() == 0 ? it.url : it.title, it.url});
            }
        } else {
            for (WebStore.Item it : WebStore.history(this)) {
                rows.add(new String[]{it.title == null || it.title.length() == 0 ? it.url : it.title, it.url});
            }
        }

        LinearLayout card = Ui.col(this);
        card.setPadding(Ui.dp(this, 14), Ui.dp(this, 6), Ui.dp(this, 14), Ui.dp(this, 6));
        card.setBackground(glass ? GlassStyle.panel(this, 16f) : Ui.bg(this, p.surface, 16));

        if (rows.isEmpty()) {
            TextView none = Ui.tv(this, tr("这一栏还没有内容。", "這一欄還沒有內容。", "Nothing here yet."),
                    13, p.textSub);
            none.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
            if (glass) GlassPages.legible(this, p, none);
            card.addView(none);
            listBox.addView(card);
            return;
        }

        int pages = (rows.size() + PAGE - 1) / PAGE;
        if (page >= pages) page = pages - 1;
        if (page < 0) page = 0;
        int from = page * PAGE;
        int to = Math.min(rows.size(), from + PAGE);

        for (int i = from; i < to; i++) {
            String[] row = rows.get(i);
            LinearLayout r = Ui.row(this);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(0, Ui.dp(this, 9), 0, Ui.dp(this, 9));
            LinearLayout box = Ui.col(this);
            TextView t = Ui.tv(this, row[0], 13.5f, p.text, true);
            t.setSingleLine(true);
            t.setEllipsize(TextUtils.TruncateAt.END);
            if (glass) GlassPages.legible(this, p, t);
            box.addView(t);
            TextView sub = Ui.tv(this, row[1], 11, p.textSub);
            sub.setMaxLines(3);
            sub.setEllipsize(TextUtils.TruncateAt.END);
            sub.setPadding(0, Ui.dp(this, 2), 0, 0);
            if (glass) GlassPages.legible(this, p, sub);
            box.addView(sub);
            r.addView(box, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            card.addView(r);
            if (i < to - 1) {
                View line = new View(this);
                line.setBackgroundColor(p.divider);
                card.addView(line, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(this, 0.8f))));
            }
        }
        listBox.addView(card);

        if (pages > 1) {
            TextView info = Ui.tv(this, (page + 1) + " / " + pages, 12, p.textSub);
            pagerRow.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            if (page > 0) pagerRow.addView(pageBtn(tr("上一页", "上一頁", "Prev"), -1));
            if (page < pages - 1) pagerRow.addView(pageBtn(tr("下一页", "下一頁", "Next"), 1));
        }
    }

    private TextView pageBtn(String text, final int delta) {
        TextView t = Ui.tv(this, text, 12.5f, glass ? p.text : p.primary, true);
        t.setPadding(Ui.dp(this, 14), Ui.dp(this, 7), Ui.dp(this, 14), Ui.dp(this, 7));
        if (glass) {
            t.setBackground(GlassStyle.button(this, p.primary, false));
            Ui.glassPress(this, t);
        } else {
            t.setBackground(Ui.bg(this, Ui.tint(this, p.dark ? 0x22FFFFFF : 0x1416B98C), 18f));
        }
        t.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                page += delta;
                renderTabs();
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = Ui.dp(this, 8);
        t.setLayoutParams(lp);
        return t;
    }

    private int favCount() {
        try {
            return FavStore.list(this).size() + WebStore.favorites(this).size();
        } catch (Throwable t) {
            return 0;
        }
    }

    /** 供外部（个人页入口）跳转用。 */
    static void open(Activity a) {
        a.startActivity(new android.content.Intent(a, ProfileGuestActivity.class));
    }

    @Override public void onConfigurationChanged(android.content.res.Configuration nc) {
        super.onConfigurationChanged(nc);
        /* 清单里声明了 configChanges，系统不会重建；不重建的话横屏后还是竖屏那套宽度，
           内容被拉扁、搜索框被挤。这里主动按新窗口重算一次。 */
        Ui.rebuildOnConfigChange(this);
    }
}
