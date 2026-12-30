package com.clearblue.furrygamehub.page;

import com.clearblue.furrygamehub.core.Bg;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

/**
 * 个人：本机账号的主页。
 *
 * 版式：背景图（跟着页面一起滚）→ 左下圆形头像（左缘对齐正文文字基准线）叠在背景下沿
 * → 右边名称与收藏、使用天数、下载次数（卡片垫在头像后，底边与头像底边齐平）
 * → 简介（直接在里面打字）→ 个人标签 → 头像/背景图（页内按钮直接选图，不弹窗）
 * → 再往下是收藏、数据、设置与关于。
 */
public class PageMe extends FrameLayout implements com.clearblue.furrygamehub.ui.LightPage {

    private final Activity a;
    private final Palette p;

    private BannerView bannerView;

    /** 精选图片那块卡片的外层，加/删图后整块重建。 */
    private LinearLayout photoHost;
    private ImageView avatarView;
    private LinearLayout nameChipBox;
    private TextView nameView;
    private TextView idView;
    private TextView statsView;
    private View fadeView;
    private TextView title;
    private TextView regTag;
    private TextView sub;
    private TextView bioView;
    private View resetAvatarRow;
    /** 「称号」那一行的副标题，换过名字后要跟着刷新。 */
    private TextView titleRowSub;
    private View resetCoverRow;
    private FlowLayout tagFlow;
    /** 等级块 / 称号行 / 我的留言行：各自可单独重建，不用整页重来。 */
    private LinearLayout xpBox;
    private LinearLayout titleRowBox;
    /** 「名字后面是否显示称号」那一行：开关状态变了要就地换文案。 */
    private View titleShowRow;
    private LinearLayout msgRowBox;
    /** 正文列：几个可重建的小块都往这里塞。 */
    private LinearLayout bodyBox;

    /** 只有薄荷风格才画头部背景图；液态玻璃、新春 2027 直接不要这个组件。 */
    private final boolean heroImage;
    private int imgBottom;
    private int gradTop;
    private int avatarTop;

    public PageMe(final Activity activity, final Palette palette, LayoutCfg cfg, final Pages.Host host) {
        super(activity);
        this.a = activity;
        this.p = palette;
        ProfileStore.touch(a);

        int h = a.getResources().getDisplayMetrics().heightPixels;
        heroImage = !GlassStyle.on(a) && !SpringStyle.on(a);
        imgBottom = heroImage ? (int) (h * 2.15f / 6f) : 0;
        gradTop = heroImage ? (int) (h * 0.92f / 6f) : 0;
        final int avatarPx = Ui.dp(a, 96);          // 放大到头像右缘能落在名称文字起点上
        /* 没有背景图的时候头部只剩「个人」标题 + 头像卡片，不留那张图的位置 */
        avatarTop = heroImage ? imgBottom + Ui.dp(a, 18) - avatarPx
                : Ui.dp(a, 78) + SystemBars.top();

        int bleedL = Ui.dp(a, 18) + SystemBars.left();
        int bleedR = Ui.dp(a, 18) + SystemBars.right();
        int bottomPad = Ui.dp(a, cfg.rail ? 20 : (GlassStyle.on(a) ? 116 : 104));

        BounceScrollView sv = new BounceScrollView(a);
        /* 外层列左右不留内边距：头部背景图直接吃满屏宽，靠的不是负边距，
           所以不会被父容器的 padding 削掉两边。正文缩进放在内层 body 上。 */
        LinearLayout col = Ui.col(a);
        col.setClipChildren(false);
        col.setClipToPadding(false);
        col.setPadding(0, 0, 0, 0);
        sv.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // 头部整块是滚动内容的第一项，背景图因此会跟着上下滑
        try {
            col.addView(hero(a, avatarPx));
        } catch (Throwable t) {
            /* 头部要量尺寸、叠卡片、解背景图，机型差异最大；失败也不能让整页白掉 */
            LinearLayout fallback = Ui.col(a);
            fallback.setPadding(Ui.dp(a, 18) + SystemBars.left(), Ui.dp(a, 80) + SystemBars.top(),
                    Ui.dp(a, 18) + SystemBars.right(), 0);
            title = Ui.tv(a, L10n.tr(a, "个人", "個人", "Me"), 24f, p.text);
            fallback.addView(title);
            sub = Ui.tv(a, "", 12f, p.textSub);
            fallback.addView(sub);
            col.addView(fallback);
        }

        LinearLayout colBody = Ui.col(a);
        colBody.setPadding(bleedL, 0, bleedR, bottomPad);
        col.addView(colBody, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        bodyBox = colBody;
        final LinearLayout body = colBody;

        body.addView(Ui.spacer(a, 12));
        /* 简介卡单独兜一层：这块读的是本地简介与标签，理论上很轻，但用户资料里可能有脏数据 */
        try {
            body.addView(bioCard(a));
        } catch (Throwable t) {
            body.addView(Ui.tv(a, L10n.tr(a, "简介这次没画出来，往下滑照常用，返回再进一次就好",
                    "簡介這次沒畫出來，往下滑照常用，返回再進一次就好",
                    "The bio block failed to draw; keep scrolling, or come back once"), 12f, p.textSub));
        }

        body.addView(Ui.spacer(a, 8));
        photoHost = Ui.col(a);
        /* 精选图片要读本地缩略图，图坏了、内存紧了都不该把整页拖下水 */
        try {
            photoHost.addView(PhotoPicks.card(a, p, new Runnable() {
                @Override public void run() { rebuildPhotos(); }
            }));
        } catch (Throwable t) {
            photoHost.addView(Ui.tv(a, L10n.tr(a, "精选图片这次没读出来", "精選圖片這次沒讀出來",
                    "Featured images could not be read this time"), 12f, p.textSub));
        }
        body.addView(photoHost);
        /* 老图第一次进这个页面时补烧水印；跑完再重建那块，缩略图就带上了。
           这件事要读一批位图、写一批文件，排到首屏画完 2.5 秒之后再开线程，
           免得和首屏构建抢 IO 与内存——弱机上「点开个人页就卡住」多半出在这类并发上。 */
        postDelayed(new Runnable() {
            @Override
            public void run() {
                new Thread(new Runnable() {
                    @Override
                    public void run() {
                        boolean changed = false;
                        try { changed = com.clearblue.furrygamehub.data.PhotoStore.ensureMarks(a); }
                        catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageMe"); }
                        if (!changed) return;
                        a.runOnUiThread(new Runnable() {
                            @Override public void run() {
                                try { rebuildPhotos(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageMe"); }
                            }
                        });
                    }
                }, "fgh-photo-marks").start();
            }
        }, 2500);

        // ---- 等级（放在个人资料上面）----
        xpBox = Ui.col(a);
        body.addView(xpBox);
        try { fillXp(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageMe"); }
        body.addView(Ui.spacer(a, 8));
        row(a, body, L10n.tr(a, "签到日历", "簽到日曆", "Check-in calendar"),
                signSub(),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        SignActivity.open(a);
                        a.getWindow().getDecorView().postDelayed(new Runnable() {
                            @Override public void run() { fillXp(); }
                        }, 600);
                    }
                });
        row(a, body, L10n.tr(a, "公开合集", "公開合集", "Public lists"),
                L10n.tr(a, "看看别人公开了哪些合集", "看看別人公開了哪些合集",
                        "Browse lists others have published"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        com.clearblue.furrygamehub.page.ColDiscoverActivity.open(a);
                    }
                });
        msgRowBox = Ui.col(a);
        body.addView(msgRowBox);
        try { fillMsgRow(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageMe"); }
        row(a, body, L10n.tr(a, "收到的留言", "收到的留言", "Replies to me"),
                L10n.tr(a, "别人在你留言下回复你的，只看得见本机已有副本的那些",
                        "別人在你留言下回覆你的，只看見本機已有副本的那些",
                        "Replies that mention you, from the boards this phone already has"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) { showInbox(a, p); }
                });
        row(a, body, L10n.tr(a, "经验明细", "經驗明細", "XP history"),
                L10n.tr(a, "最近的获得与调整，带时间", "最近的獲得與調整，帶時間",
                        "Recent gains and adjustments, with time"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) { showXpLog(a, p); }
                });
        row(a, body, L10n.tr(a, "经验规则", "經驗規則", "How XP works"),
                L10n.tr(a, "1 级 10 点，之后每级乘 1.25，个位抹成 5（0 保留），最高 100 级",
                        "1 級 10 點，之後每級乘 1.25，個位抹成 5（0 保留），最高 100 級",
                        "Level 1 costs 10, then ×1.25 with the ones digit set to 5 (0 stays); capped at 100"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) { showXpRules(a, p); }
                });

        body.addView(Ui.spacer(a, 8));
        Pages.sectionTitle(activity, palette, body, L10n.tr(a, "个人资料", "個人資料", "Profile"));
        final Runnable refresh = refreshAll();
        row(a, body, L10n.tr(a, "名称", "名稱", "Name"),
                L10n.tr(a, "默认就是你的 ID，可改成任意称呼", "預設就是你的 ID，可改成任意稱呼",
                        "Defaults to your ID; any nickname works"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) { ProfileEdit.showName(a, p, refresh); }
                });
        row(a, body, L10n.tr(a, "简介", "簡介", "Bio"),
                L10n.tr(a, "一句话介绍自己", "一句話介紹自己", "One line about you"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) { ProfileEdit.showBio(a, p, refresh); }
                });
        titleRowBox = Ui.col(a);
        body.addView(titleRowBox);
        try { fillTitleRow(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageMe"); }
        titleShowRow = row(a, body, L10n.tr(a, "名字后面是否显示称号", "名字後面是否顯示稱號", "Show title after name"),
                L10n.tr(a, "关掉以后只在资料里能看到，别人看到的名字不带称号",
                        "關掉以後只在資料裡能看到，別人看到的名字不帶稱號",
                        "Off: only you can see it; your name shows without a title"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        com.clearblue.furrygamehub.data.TitleStore.setShow(a,
                                !com.clearblue.furrygamehub.data.TitleStore.show(a));
                        try { com.clearblue.furrygamehub.data.CloudCard.autoSync(a); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageMe"); }
                        reload();
                    }
                });
        refreshTitleShowRow();
        row(a, body, L10n.tr(a, "个人标签", "個人標籤", "Tags"),
                L10n.tr(a, "想打几个打几个，最多 12 个", "想打幾個打幾個，最多 12 個", "Up to 12 tags"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) { ProfileEdit.showTags(a, p, refresh); }
                });
        row(a, body, L10n.tr(a, "头像", "頭像", "Avatar"),
                L10n.tr(a, "点一下直接从相册选图并裁剪", "點一下直接從相簿選圖並裁剪",
                        "Tap to pick and crop from the gallery"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) { ProfileEdit.pickAvatar(a, refresh); }
                });
        resetAvatarRow = row(a, body, L10n.tr(a, "恢复默认头像", "還原預設頭像", "Reset avatar"),
                L10n.tr(a, "换回默认剪影", "換回預設剪影", "Back to the default silhouette"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        ProfileStore.clearAvatar(a);
                        reload();
                    }
                });
        row(a, body, L10n.tr(a, "背景图", "背景圖", "Cover"),
                L10n.tr(a, "点一下直接从相册选图并裁剪", "點一下直接從相簿選圖並裁剪",
                        "Tap to pick and crop from the gallery"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) { ProfileEdit.pickCover(a, refresh); }
                });
        resetCoverRow = row(a, body, L10n.tr(a, "恢复默认背景图", "還原預設背景圖", "Reset cover"),
                L10n.tr(a, "换回默认主题底色", "換回預設主題底色", "Back to the theme colour"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        ProfileStore.clearBanner(a);
                        reload();
                    }
                });

        body.addView(Ui.spacer(a, 10));
        row(a, body, L10n.tr(a, "查看他人视角", "檢視他人視角", "Guest view"),
                L10n.tr(a, "别人打开你的个人页时看到的样子", "別人開啟你的個人頁時看到的樣子",
                        "What other people see on your profile"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) { ProfileGuestActivity.open(a); }
                });

        // ---- 我的推荐 ----
        body.addView(Ui.spacer(a, 6));
        Pages.sectionTitle(a, p, body, L10n.tr(a, "我的推荐", "我的推薦", "My picks"));
        row(a, body, L10n.tr(a, "推荐的应用", "推薦的應用", "Recommended apps"),
                L10n.tr(a, "共 ", "共 ", "") + ProfileStore.recs(a).size()
                        + L10n.tr(a, " 条，可写推荐语", " 條，可寫推薦語", " picks with a note"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        a.startActivity(new android.content.Intent(a, ProfileRecActivity.class));
                    }
                });

        row(a, body, L10n.tr(a, "我的二维码", "我的二維碼", "My QR"),
                L10n.tr(a, "打开就是一张大码，能保存、能分享", "打開就是一張大碼，能儲存、能分享",
                        "Open a full-size code; save it or share it"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        CardQrActivity.open(a, ProfileStore.id(a), ProfileStore.name(a));
                    }
                });
        row(a, body, L10n.tr(a, "输入码 / 链接", "輸入碼 / 連結", "Enter code or link"),
                L10n.tr(a, "码看不清、链接是文字发来的，就贴这里", "碼看不清、連結是文字發來的，就貼這裡",
                        "Paste a link or type a code when scanning is awkward"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) { CodeInputActivity.open(a); }
                });
        row(a, body, L10n.tr(a, "扫一扫", "掃一掃", "Scan"),
                L10n.tr(a, "用摄像头当场扫二维码、合集码或名片码", "用相機當場掃二維碼、合集碼或名片碼",
                        "Scan a code, collection or card with the camera"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) { QrScanActivity.open(a); }
                });

        row(a, body, L10n.tr(a, "我的名片链接与二维码", "我的名片連結與 QR Code", "My card link & QR"),
                L10n.tr(a, "复制一条链接，别人点开就能进你的个人页", "複製一條連結，別人點開就能進你的個人頁",
                        "Copy a link; anyone can open your profile with it"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) { showMyCardLink(a); }
                });
        row(a, body, L10n.tr(a, "云名片", "雲名片", "Cloud card"),
                L10n.tr(a, "发布后别人按 ID 就能打开你的个人页", "發布後別人按 ID 就能打開你的個人頁",
                        "Publish once, then anyone can open it by your ID"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        a.startActivity(new android.content.Intent(a, CloudCardActivity.class));
                    }
                });

        // ---- 公开设置 ----
        body.addView(Ui.spacer(a, 6));
        Pages.sectionTitle(a, p, body, L10n.tr(a, "公开设置", "公開設定", "Visible to others"));
        pubRow(body, "fav", L10n.tr(a, "公开内容收藏", "公開內容收藏", "Show content favourites"),
                L10n.tr(a, "他人视角里显示收藏的应用", "他人視角裡顯示收藏的應用", "Saved apps in the guest view"));
        pubRow(body, "web", L10n.tr(a, "公开网页收藏", "公開網頁收藏", "Show web favourites"),
                L10n.tr(a, "他人视角里显示收藏的网页", "他人視角裡顯示收藏的網頁", "Saved pages in the guest view"));
        pubRow(body, "history", L10n.tr(a, "公开浏览历史", "公開瀏覽歷史", "Show history"),
                L10n.tr(a, "他人视角里显示浏览过的网页", "他人視角裡顯示瀏覽過的網頁", "Visited pages in the guest view"));
        pubRow(body, "rec", L10n.tr(a, "公开我的推荐", "公開我的推薦", "Show my picks"),
                L10n.tr(a, "他人视角里显示你推荐的应用", "他人視角裡顯示你推薦的應用", "Recommended apps in the guest view"));
        photoPubRow(body);
        row(a, body, L10n.tr(a, "撤回我公开的内容", "撤回我公開的內容", "Withdraw public data"),
                L10n.tr(a, "名片、目录、统计一次清空，不可恢复", "名片、目錄、統計一次清空，不可復原",
                        "Clears card, directory and stats in one go; cannot be undone"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) { confirmWipe(); }
                });

        // ---- 我的收藏 ----
        body.addView(Ui.spacer(a, 8));
        Pages.sectionTitle(activity, palette, body, L10n.tr(a, "我的收藏", "我的收藏", "My favourites"));
        LinearLayout favCard = Pages.card(activity, palette);
        favCard.addView(Pages.kv(activity, palette, L10n.tr(a, "内容收藏", "內容收藏", "Content"), String.valueOf(favCount())));
        favCard.addView(Pages.kv(activity, palette, L10n.tr(a, "网页收藏", "網頁收藏", "Web pages"),
                String.valueOf(WebStore.favorites(a).size())));
        favCard.addView(Pages.kv(activity, palette, L10n.tr(a, "浏览历史", "瀏覽歷史", "History"),
                String.valueOf(WebStore.history(a).size())));
        body.addView(favCard);
        body.addView(Ui.spacer(a, 8));
        row(a, body, L10n.tr(a, "内容收藏", "內容收藏", "Content favourites"),
                L10n.tr(a, "应用、AI、Furry 条目", "應用、AI、Furry 條目", "Apps, AI and Furry entries"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) { Maintenance.showContentFavorites(a, p); }
                });
        row(a, body, L10n.tr(a, "网页收藏与历史", "網頁收藏與歷史", "Web favourites & history"),
                L10n.tr(a, "浏览器里点过收藏的页面", "瀏覽器裡點過收藏的頁面", "Pages saved in the browser"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) { Maintenance.showWebFavorites(a, p); }
                });
        row(a, body, L10n.tr(a, "导出收藏", "匯出收藏", "Export favourites"),
                L10n.tr(a, "写一份文本到备份目录", "寫一份文字到備份目錄", "Write a text file to the backup folder"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) { Maintenance.exportFavourites(a, p); }
                });
        row(a, body, L10n.tr(a, "我的合集", "我的合集", "My lists"),
                L10n.tr(a, "把几条应用打成一小组，可以分享出去",
                        "把幾條應用打成一小組，可以分享出去",
                        "Group a few apps into a small shareable list"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) { ColActivity.open(a); }
                });

        // ---- 我的数据 ----
        body.addView(Ui.spacer(a, 6));
        Pages.sectionTitle(activity, palette, body, L10n.tr(a, "我的数据", "我的資料", "My data"));
        row(a, body, L10n.tr(a, "应用库数据", "應用庫資料", "Library data"),
                LibraryPack.present(a)
                        ? L10n.tr(a, "取出、删除或替换", "取出、刪除或替換", "Export, delete or replace")
                        : L10n.tr(a, "尚未导入", "尚未匯入", "Not imported"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        a.startActivity(new Intent(a, LibraryDataActivity.class));
                    }
                });
        row(a, body, L10n.tr(a, "全量备份 / 恢复", "完整備份 / 還原", "Full backup / restore"),
                L10n.tr(a, "收藏、最近、下载记录一起导出", "收藏、最近、下載記錄一起匯出",
                        "Favourites, recents and downloads together"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) { Maintenance.showBackup(a, p); }
                });

        row(a, body, L10n.tr(a, "清理公开合集快照", "清理公開合集快照", "Clear public list snapshot"),
                L10n.tr(a, "只删本机那份公开合集列表，下次进发现页会重新扫",
                        "只刪本機那份公開合集列表，下次進發現頁會重新掃",
                        "Drops the cached public-list snapshot; the next visit rescans"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        com.clearblue.furrygamehub.data.ColPub.drop(a);
                        android.widget.Toast.makeText(a,
                                L10n.tr(a, "已清掉公开合集快照", "已清掉公開合集快照", "Snapshot cleared"),
                                android.widget.Toast.LENGTH_SHORT).show();
                    }
                });
        row(a, body, L10n.tr(a, "同步历史", "同步歷史", "Sync history"),
                L10n.tr(a, "最近三十次自动上传都记着", "最近三十次自動上傳都記著",
                        "The last thirty automatic uploads"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) { syncLog(a); }
                });
        if (com.clearblue.furrygamehub.data.CrashReport.canRead(a)) {
            row(a, body, L10n.tr(a, "崩溃日志", "崩潰日誌", "Crash logs"),
                    L10n.tr(a, "别人崩了会传到这儿", "別人崩了會傳到這兒",
                            "Crashes from other devices land here"),
                    new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            a.startActivity(new Intent(a, CrashLogsActivity.class));
                        }
                    });
        }

        // ---- 设置与关于 ----
        body.addView(Ui.spacer(a, 6));
        Pages.sectionTitle(activity, palette, body, L10n.tr(a, "设置与关于", "設定與關於", "Settings & about"));
        row(a, body, L10n.tr(a, "设置", "設定", "Settings"),
                L10n.tr(a, "语言、主题、排版、维护", "語言、主題、排版、維護", "Language, theme, layout, tools"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) { host.openTab(Pages.TAB_SETTINGS); }
                });
        row(a, body, L10n.tr(a, "关于 FurryGameHub", "關於 FurryGameHub", "About FurryGameHub"),
                L10n.tr(a, "版本、官方账号、其他作品、条款", "版本、官方帳號、其他作品、條款",
                        "Version, accounts, other works, terms"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        a.startActivity(new Intent(a, AboutActivity.class));
                    }
                });
        row(a, body, L10n.tr(a, "更新公告", "更新公告", "What's new"),
                L10n.tr(a, "这一版改了什么", "這一版改了什么", "What changed in this build"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) { PageSettings.showAnnouncementPublic(a); }
                });
        row(a, body, L10n.tr(a, "条款与鸣谢", "條款與鳴謝", "Terms & credits"),
                L10n.tr(a, "法务说明与开源许可", "法務說明與開源授權", "Legal notes and open source"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) { Legal.showList(a, p); }
                });

        // ---- 账号 ----
        body.addView(Ui.spacer(a, 6));
        Pages.sectionTitle(a, p, body, L10n.tr(a, "账号", "帳號", "Account"));
        row(a, body, L10n.tr(a, "切换账号", "切換帳號", "Switch account"),
                L10n.tr(a, "本机登过的账号都在这里，点了先指纹、指纹不行再输密码",
                        "本機登過的帳號都在這裡，點了先指紋、指紋不行再輸密碼",
                        "Accounts on this phone; fingerprint first, then password"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        RegSheet.openManage(a, p);
                    }
                });

        if (com.clearblue.furrygamehub.data.Account.registered(a)) {
            row(a, body, L10n.tr(a, "修改密码", "修改密碼", "Change password"),
                    L10n.tr(a, "只改当前登录的账号 · 要输原密码，忘了可以用指纹",
                            "只改目前登入的帳號 · 要輸原密碼，忘了可以用指紋",
                            "Only this signed-in account · current password required, fingerprint as fallback"),
                    new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            RegSheet.openChangePassword(a, p);
                        }
                    });
            View out = row(a, body, L10n.tr(a, "登出", "登出", "Log out"),
                    L10n.tr(a, "登出后不再上传，本地资料都保留", "登出後不再上傳，本機資料都保留",
                            "Nothing uploads after this; local data stays"),
                    new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            RegSheet.openLogout(a, p);
                        }
                    });
            tintTitle(out, 0xFFFF4D4F);
            /* 注销在这下面，单独开一页：先把会删什么、会留什么写清楚再动手 */
            View wipe = row(a, body, L10n.tr(a, "注销这个账号", "註銷這個帳號", "Delete this account"),
                    L10n.tr(a, "会清掉云端名片、四栏、称号、统计；本机这个账号也删掉",
                            "會清掉雲端名片、四欄、稱號、統計；本機這個帳號也刪掉",
                            "Clears the cloud card, sections, title and counts, and forgets this account here"),
                    new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            com.clearblue.furrygamehub.page.WipeActivity.open(a);
                        }
                    });
            tintTitle(wipe, 0xFFFF4D4F);
        }

        LinearLayout foot = Ui.col(a);
        foot.setPadding(0, Ui.dp(a, 18), 0, Ui.dp(a, 6));
        TextView ver = Ui.tv(a, "FurryGameHub " + versionName(a), 11.5f, palette.textSub);
        ver.setGravity(Gravity.CENTER);
        foot.addView(ver, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        body.addView(foot);

        addView(sv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        reload();
        /* 换主题、重建页面时 reload() 可能比布局早一步跑完，背景图这时还没读出来；
           布局完成后再补一次，任何风格下都不会出现「背景是空的」。 */
        post(new Runnable() {
            @Override public void run() {
                applyBanner();
                applyAvatar();
            }
        });
        Fx.appearOnScroll(col, LocaleHelper.animFactor(a));
    }

    // ------------------------------------------------------------- 头部

    /**
     * 头部整块：背景图（左右贴屏、上沿贴顶）+ 由下往上的收口 + 标题 + 头像 + 名称卡片。
     * 作为滚动内容的第一项，背景图跟着页面一起滑。
     */
    private View hero(Activity a, int avatarPx) {
        /* 卡片左缘对齐头像圆心那条竖线；内边距补掉半个头像，文字起点仍在头像右缘，
           也就是文字原地不动，只有卡片左边缘往左挪到中线。 */
        final int leftInset = avatarPx / 2;
        final int textGap = Ui.dp(a, 6);   // 文字与头像右缘留一点缝，保持原图里的位置

        int heroH = avatarTop + avatarPx + Ui.dp(a, 8);
        FrameLayout hero = new FrameLayout(a);
        hero.setClipChildren(false);
        hero.setClipToPadding(false);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, heroH);
        hero.setLayoutParams(hlp);

        /* 背景图自绘：缩放到铺满整幅宽度、多余高度从下方裁掉。
           不走 ImageView 的 scaleType，避免不同主题下 drawable 边界算成 0 导致整块不显示。 */
        bannerView = null;
        fadeView = null;
        if (heroImage) {
            bannerView = new BannerView(a);
            hero.addView(bannerView, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, imgBottom));

            fadeView = new View(a);
            FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, imgBottom - gradTop));
            flp.topMargin = gradTop;
            hero.addView(fadeView, flp);
        }

        LinearLayout titleRow = Ui.col(a);
        LinearLayout titleLine = Ui.row(a);
        titleLine.setGravity(Gravity.CENTER_VERTICAL);
        title = Ui.tv(a, L10n.tr(a, "个人", "個人", "Me"), 27, p.text, true);
        titleLine.addView(title);
        /* 没注册的时候直接在「个人」后面挂一个红字的（未注册），点它就出注册表 */
        regTag = Ui.tv(a, L10n.tr(a, "（未注册）", "（未註冊）", "(not registered)"), 13, 0xFFFF5A5A, true);
        regTag.setPadding(Ui.dp(a, 4), Ui.dp(a, 9), 0, 0);
        regTag.setSingleLine(true);
        regTag.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                RegSheet.open(a, p);
            }
        });
        titleLine.addView(regTag);
        regTag.setVisibility(com.clearblue.furrygamehub.data.Account.registered(a)
                ? View.GONE : View.VISIBLE);
        titleRow.addView(titleLine);
        sub = Ui.tv(a, L10n.tr(a, "本机账号 · 数据都留在这台设备上", "本機帳號 · 資料都留在這台裝置上",
                "Local account · everything stays on this device"), 12.5f, p.textSub);
        sub.setPadding(0, Ui.dp(a, 4), 0, 0);
        titleRow.addView(sub);
        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.leftMargin = Ui.dp(a, 18) + SystemBars.left();
        tlp.topMargin = Ui.dp(a, 14) + SystemBars.top();
        hero.addView(titleRow, tlp);

        FrameLayout row = new FrameLayout(a);
        int rowH = avatarPx + Ui.dp(a, 6);

        LinearLayout panel = Ui.col(a);
        panel.setPadding(leftInset + textGap, Ui.dp(a, 12), Ui.dp(a, 14), Ui.dp(a, 11));
        if (GlassStyle.on(a)) {
            panel.setBackground(GlassStyle.panel(a, 16f));
        } else {
            panel.setBackground(Ui.bg(a, p.surface, 16));
        }
        LinearLayout nameRow = Ui.row(a);
        nameRow.setGravity(Gravity.CENTER_VERTICAL);
        nameView = Ui.tv(a, "", 19, p.text, true);
        nameView.setSingleLine(true);
        nameView.setEllipsize(TextUtils.TruncateAt.END);
        /* 名字用「自身宽度 + 上限」而不是占满一行：称号色块才会紧跟在名字后面，
           而不是被推到卡片最右边 */
        nameView.setMaxWidth((int) (a.getResources().getDisplayMetrics().widthPixels * 0.56f));
        nameRow.addView(nameView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        nameChipBox = Ui.row(a);
        nameChipBox.setGravity(Gravity.CENTER_VERTICAL);
        nameChipBox.setPadding(Ui.dp(a, 6), 0, 0, 0);
        nameRow.addView(nameChipBox);
        panel.addView(nameRow);
        /* ID 固定跟在名称下一行：名称再长也只在名称行省略，ID 不会被挤掉；
           两行都支持长按原地复制（名称上方、ID 下方浮「复制」）。 */
        idView = Ui.tv(a, "", 11.5f, p.textSub);
        idView.setSingleLine(true);
        idView.setEllipsize(TextUtils.TruncateAt.END);
        idView.setPadding(0, Ui.dp(a, 2), 0, 0);
        panel.addView(idView);
        CopyHint.attach(a, p, nameView, true);
        CopyHint.attach(a, p, idView, false);
        statsView = Ui.tv(a, "", 11.5f, p.textSub);
        statsView.setSingleLine(true);
        statsView.setPadding(0, Ui.dp(a, 5), 0, Ui.dp(a, 7));
        panel.addView(statsView);
        View line = new View(a);
        line.setBackgroundColor(p.divider);
        panel.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                Math.max(1, Ui.dp(a, 0.8f))));

        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.leftMargin = Ui.dp(a, 18) + SystemBars.left() + leftInset;
        plp.rightMargin = Ui.dp(a, 18) + SystemBars.right();
        plp.bottomMargin = Ui.dp(a, 6);
        plp.gravity = Gravity.BOTTOM;
        row.addView(panel, plp);

        avatarView = new ImageView(a);
        avatarView.setScaleType(ImageView.ScaleType.CENTER_CROP);
        avatarView.setClickable(true);
        avatarView.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { ProfileEdit.pickAvatar(a, refreshAll()); }
        });
        FrameLayout.LayoutParams alp = new FrameLayout.LayoutParams(avatarPx, avatarPx);
        alp.leftMargin = Ui.dp(a, 18) + SystemBars.left();
        alp.bottomMargin = Ui.dp(a, 6);
        alp.gravity = Gravity.BOTTOM | Gravity.START;
        row.addView(avatarView, alp);

        FrameLayout.LayoutParams rlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, rowH);
        rlp.topMargin = avatarTop;
        hero.addView(row, rlp);
        return hero;
    }

    private Runnable refreshAll() {
        return new Runnable() {
            @Override public void run() { reload(); }
        };
    }

    // ------------------------------------------------------------- 简介

    private View bioCard(final Activity a) {
        boolean glass = GlassStyle.on(a);
        LinearLayout card = Ui.col(a);
        card.setPadding(Ui.dp(a, 16), Ui.dp(a, 14), Ui.dp(a, 16), Ui.dp(a, 14));
        if (glass) {
            card.setBackground(GlassStyle.panel(a, 18f));
        } else {
            card.setBackground(Ui.bg(a, p.surface, 18));
        }
        card.addView(Ui.tv(a, L10n.tr(a, "简介", "簡介", "Bio"), 11.5f, p.textSub));

        bioView = Ui.tv(a, "", 14.5f, p.text);
        bioView.setPadding(0, Ui.dp(a, 7), 0, Ui.dp(a, 2));
        bioView.setLineSpacing(Ui.dp(a, 2), 1f);
        card.addView(bioView);

        tagFlow = new FlowLayout(a, Ui.dp(a, 7), Ui.dp(a, 7));
        LinearLayout wrap = Ui.col(a);
        wrap.setPadding(0, Ui.dp(a, 9), 0, 0);
        wrap.addView(tagFlow);
        card.addView(wrap);

        card.setClickable(true);
        card.setFocusable(true);
        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { ProfileEdit.showBio(a, p, refreshAll()); }
        });
        Ui.glassPress(a, card);
        return card;
    }

    // ------------------------------------------------------- 个人资料编辑区

    // ------------------------------------------------------------- 刷新

    /** 只重建「等级」这一块：签到、升级、管理层改等级之后回到页面就刷这一截。 */
    private void fillXp() {
        xpBox.removeAllViews();
        xpBox.addView(Ui.spacer(a, 8));
        Pages.sectionTitle(a, p, xpBox, L10n.tr(a, "等级", "等級", "Level"));
        LinearLayout xpCard = Pages.card(a, p);
        final String myUid = ProfileStore.id(a);
        final int myLv = Xp.level(a, myUid);
        final long myInto = Xp.into(a, myUid);
        final long myNeed = Xp.needFor(myLv);
        LinearLayout lvRow = Ui.row(a);
        lvRow.setGravity(Gravity.CENTER_VERTICAL);
        lvRow.addView(com.clearblue.furrygamehub.ui.LevelLook.chip(a, myLv));
        LinearLayout.LayoutParams lvTxt = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lvTxt.leftMargin = Ui.dp(a, 8);
        lvRow.addView(Ui.tv(a, myLv >= Xp.MAX_LEVEL
                        ? L10n.tr(a, "已满级 · 共 " + Xp.total(a, myUid) + " 经验", "已滿級 · 共 " + Xp.total(a, myUid) + " 經驗",
                        "Max level · " + Xp.total(a, myUid) + " XP")
                        : L10n.tr(a, myInto + " / " + myNeed + " 经验 · 共 " + Xp.total(a, myUid),
                        myInto + " / " + myNeed + " 經驗 · 共 " + Xp.total(a, myUid),
                        myInto + " / " + myNeed + " XP · " + Xp.total(a, myUid) + " total"),
                11.5f, p.textSub), lvTxt);
        xpCard.addView(lvRow);
        /* 进度条：按当前等级内已攒的比例填色，颜色跟等级色块一致 */
        LinearLayout bar = Ui.row(a);
        bar.setPadding(0, Ui.dp(a, 8), 0, Ui.dp(a, 6));
        float ratio = 0f;
        if (myLv < Xp.MAX_LEVEL && myNeed > 0) {
            ratio = (float) Math.max(0d, Math.min(1d, (double) myInto / (double) myNeed));
        } else if (myLv >= Xp.MAX_LEVEL) {
            ratio = 1f;
        }
        if (ratio > 0f) {
            View fill = new View(a);
            android.graphics.drawable.GradientDrawable fillBg = new android.graphics.drawable.GradientDrawable();
            fillBg.setCornerRadius(Ui.dp(a, 4));
            fillBg.setColor(com.clearblue.furrygamehub.ui.LevelLook.color(myLv));
            fill.setBackground(fillBg);
            bar.addView(fill, new LinearLayout.LayoutParams(0, Ui.dp(a, 7), ratio));
        }
        View track = new View(a);
        android.graphics.drawable.GradientDrawable trackBg = new android.graphics.drawable.GradientDrawable();
        trackBg.setCornerRadius(Ui.dp(a, 4));
        trackBg.setColor(p.dark ? 0x22FFFFFF : 0x14000000);
        track.setBackground(trackBg);
        bar.addView(track, new LinearLayout.LayoutParams(0, Ui.dp(a, 7), Math.max(0.001f, 1f - ratio)));
        xpCard.addView(bar);
        xpCard.addView(Pages.kv(a, p, L10n.tr(a, "当前等级", "目前等級", "Level"),
                Xp.line(a, myUid)));
        xpCard.addView(Pages.kv(a, p, L10n.tr(a, "今日签到", "今日簽到", "Today's check-in"),
                com.clearblue.furrygamehub.data.Xp.signedToday(a, myUid)
                        ? L10n.tr(a, "已签到 · 连续 " + com.clearblue.furrygamehub.data.Xp.streak(a, myUid) + " 天",
                        "已簽到 · 連續 " + com.clearblue.furrygamehub.data.Xp.streak(a, myUid) + " 天",
                        "Done · " + com.clearblue.furrygamehub.data.Xp.streak(a, myUid) + "-day streak")
                        : L10n.tr(a, "还没签到，去签一下 +5", "還沒簽到，去簽一下 +5", "Not yet; +5 when you do")));
        xpCard.addView(Pages.kv(a, p, L10n.tr(a, "累计签到", "累計簽到", "Total days"),
                Xp.signedDays(a, myUid).size() + L10n.tr(a, " 天", " 天", " days")));
        xpCard.addView(Pages.kv(a, p, L10n.tr(a, "解锁", "解鎖", "Unlocks"),
                L10n.tr(a, "留言 10 级起，点赞随时可以", "留言 10 級起，點讚隨時可以", "Messages from level 10; likes always")));
        xpBox.addView(xpCard);
    }

    /** 只在确实有称号时才出现的行；新称号从云端下来后要能补上，所以做成可重建的块。 */
    private void fillTitleRow() {
        titleRowBox.removeAllViews();
        titleRowSub = null;
            if (TitleStore.selfList(a).length() > 0) {
                View tiRow = row(a, bodyBox, L10n.tr(a, "称号", "稱號", "Title"), titleRowText(a),
                        new View.OnClickListener() {
                            @Override public void onClick(View v) { pickTitle(a); }
                        });
                try {
                    LinearLayout bx = (LinearLayout) ((LinearLayout) tiRow).getChildAt(0);
                    if (bx.getChildCount() > 1) titleRowSub = (TextView) bx.getChildAt(1);
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageMe"); }
            }
    }

    /** 「我的留言」这行带未读数，别人留了新言要能就地变。 */
    private void fillMsgRow() {
        msgRowBox.removeAllViews();
            int freshMsg = com.clearblue.furrygamehub.data.MsgWatch.pending(a);
            row(a, bodyBox, L10n.tr(a, "我的留言", "我的留言", "My messages")
                            + (freshMsg > 0 ? L10n.tr(a, "  · 新 " + freshMsg + " 条", "  · 新 " + freshMsg + " 條",
                            "  · " + freshMsg + " new") : ""),
                    freshMsg > 0 ? L10n.tr(a, "别人给你留了新言，点开看", "別人給你留了新言，點開看",
                            "Someone left you new messages")
                            : L10n.tr(a, "发过哪些、在哪儿，可逐条删", "發過哪些、在哪兒，可逐條刪",
                            "Where you posted; delete one by one"),
                    new View.OnClickListener() {
                        @Override public void onClick(View v) { showMyMsgs(a, p); }
                    });
    }

    /**
     * 只重画被改过的那几块：简介、称号一行、等级卡、我的留言行、精选图。
     * 整页不重建，滚动位置和插着的弹窗都留着。
     */
    @Override
    public void lightRefresh(java.util.Set<String> scopes) {
        if (scopes == null) return;
        reload();
        try {
            if (scopes.contains(com.clearblue.furrygamehub.data.Rev.PHOTO)
                    || scopes.contains(com.clearblue.furrygamehub.data.Rev.FAV)) rebuildPhotos();
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageMe"); }
        if (scopes.contains(com.clearblue.furrygamehub.data.Rev.XP) && xpBox != null) {
            try { fillXp(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageMe"); }
        }
        if (scopes.contains(com.clearblue.furrygamehub.data.Rev.TITLE)) {
            try { fillTitleRow(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageMe"); }
            refreshTitleShowRow();
            updateName();
        }
        if (scopes.contains(com.clearblue.furrygamehub.data.Rev.MSG) && msgRowBox != null) {
            try { fillMsgRow(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageMe"); }
        }
        com.clearblue.furrygamehub.data.Rev.markRendered(a);
    }

    private void reload() {
        updateName();
        statsView.setText(L10n.tr(a, "收藏 ", "收藏 ", "Saved ") + favCount()
                + L10n.tr(a, " · 使用 ", " · 使用 ", " · Days ")
                + ProfileStore.days(a)
                + L10n.tr(a, " 天 · 下载 ", " 天 · 下載 ", " · Downloads ")
                + ProfileStore.downloads(a)
                + L10n.tr(a, " 次", " 次", ""));
        if (bioView != null) {
            String bio = ProfileStore.bio(a);
            bioView.setText(bio.length() == 0
                    ? L10n.tr(a, "你还没有写简介", "你還沒有寫簡介", "No bio yet") : bio);
            bioView.setTextColor(bio.length() == 0 ? p.textSub : p.text);
        }
        if (titleRowSub != null) titleRowSub.setText(titleRowText(a));
        if (resetAvatarRow != null) {
            resetAvatarRow.setVisibility(ProfileStore.hasAvatar(a) ? View.VISIBLE : View.GONE);
        }
        if (resetCoverRow != null) {
            resetCoverRow.setVisibility(ProfileStore.hasBanner(a) ? View.VISIBLE : View.GONE);
        }
        refreshTitleShowRow();
        reloadTags();
        applyBanner();
        applyAvatar();
        /* 云端那几件事（对一次称号、补发被清掉的名片）都排到首屏画完 1.2 秒之后，
           不让它跟页面构建抢线程——个人页内容多，这一下最容易在弱机上卡住主线。
           两步都用节流，重复进页不会重复建连接。 */
        postDelayed(new Runnable() {
            @Override public void run() {
                try {
                    CloudCard.syncMyTitleThrottled(a, new Runnable() {
                        @Override public void run() {
                            a.runOnUiThread(new Runnable() {
                                @Override public void run() { reload(); }
                            });
                        }
                    });
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageMe"); }
                try { CloudCard.ensureCloud(a); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageMe"); }
            }
        }, 1200);
    }

    private void updateName() {
        if (nameView == null) return;
        String name = ProfileStore.name(a);
        String id = ProfileStore.id(a);
        String shown = name.length() == 0 ? id : name;
        /* 称号紧跟在名字后面，做成一块带底色的色块；颜色是管理层发下来那套 */
        nameView.setText(shown);
        if (nameChipBox != null) {
            nameChipBox.removeAllViews();
            String ti = TitleStore.self(a);
            if (ti.length() > 0 && TitleStore.show(a)) {
                nameChipBox.addView(TitleLook.chip(a, p, ti, TitleStore.selfStyle(a)));
            }
            /* 等级固定跟在称号后面：形状跟称号色块一样，颜色按等级从绿到紫过渡；
               只在这里出现，头像、对号、头像框都不带 */
            TextView lvChip = com.clearblue.furrygamehub.ui.LevelLook.chip(a,
                    com.clearblue.furrygamehub.data.Xp.level(a, id));
            lvChip.setPadding(lvChip.getPaddingLeft(), lvChip.getPaddingTop(),
                    lvChip.getPaddingRight(), lvChip.getPaddingBottom());
            LinearLayout.LayoutParams lvp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lvp.leftMargin = Ui.dp(a, 5);
            nameChipBox.addView(lvChip, lvp);
        }
        if (idView != null) idView.setText(id);
    }

    /** 「称号」那行下面的说明：现在显示哪一个、一共几个。 */
    private CharSequence titleRowText(Activity a) {
        int n = TitleStore.selfList(a).length();
        String cur = TitleStore.self(a);
        if (n <= 0 || cur.length() == 0) return L10n.tr(a, "还没有称号", "還沒有稱號", "No title yet");
        String base = L10n.tr(a, "现在显示「" + cur + "」，共 " + n + " 个 · 点一下换",
                "現在顯示「" + cur + "」，共 " + n + " 個 · 點一下換",
                "Showing \"" + cur + "\" of " + n + " · tap to switch");
        long exp = com.clearblue.furrygamehub.data.TitleStore.exp(a, com.clearblue.furrygamehub.data.ProfileStore.id(a));
        if (exp > 0L) {
            String when = com.clearblue.furrygamehub.data.When.stamp(exp);
            long days = (exp - System.currentTimeMillis() + 86399999L) / 86400000L;
            base += L10n.tr(a, " · 到期 " + when + (days <= 7 ? "（剩 " + days + " 天）" : ""),
                    " · 到期 " + when + (days <= 7 ? "（剩 " + days + " 天）" : ""),
                    " · expires " + when + (days <= 7 ? " (in " + days + " days)" : ""));
            if (days <= 7 && !com.clearblue.furrygamehub.data.TitleStore.remind(a)) {
                /* 关掉提醒只是不再单独提示，到期日本身照样写清楚 */
            }
        }
        return base;
    }

    /** 挑一个称号显示：换完立刻发到云端，别人看到的名字后面就是这一条。 */
    private void pickTitle(final Activity a) {
        final org.json.JSONArray list = TitleStore.selfList(a);
        if (list.length() == 0) return;
        final String id = ProfileStore.id(a);
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, L10n.tr(a, "显示哪个称号", "顯示哪個稱號", "Which title to show")));
        body.addView(Ui.tv(a, L10n.tr(a, "挑好后，用户列表、个人页、别人点开的名片都只显示这一个；其余的在名片里点名称才看得到。",
                        "挑好後，使用者列表、個人頁、別人點開的名片都只顯示這一個；其餘的在名片裡點名稱才看得到。",
                        "After picking, lists, your profile and other people's view of your card show only this one; the rest appear on the card after tapping your name."),
                11, p.textSub));

        int cur = TitleStore.chooseIdx(a, id);
        for (int i = 0; i < list.length(); i++) {
            final int at = i;
            org.json.JSONObject it = list.optJSONObject(i);
            if (it == null) continue;
            final String t = TitleStore.clean(it.optString("t", ""));
            if (t.length() == 0) continue;
            final int[] look = TitleLook.unpack(it.optString("s", ""));
            LinearLayout r = Ui.row(a);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(0, Ui.dp(a, 9), 0, Ui.dp(a, 9));
            r.addView(TitleLook.chip(a, p, t, look));
            if (i == cur) {
                TextView on = Ui.tv(a, L10n.tr(a, "正在显示", "正在顯示", "Showing"), 11, p.primary, true);
                on.setPadding(Ui.dp(a, 10), 0, 0, 0);
                r.addView(on);
            }
            r.setClickable(true);
            r.setFocusable(true);
            r.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    TitleStore.select(a, id, at);
                    Sheet.dismissTop(a);
                    reload();
                    Toast.makeText(a, L10n.tr(a, "换好了，正在同步…", "換好了，正在同步…", "Switched, syncing…"),
                            Toast.LENGTH_SHORT).show();
                    CloudCard.publishTitle(a, id, t, look, new CloudCard.Done() {
                        @Override public void ok(String msg) {
                        }
                        @Override public void fail(String msg) {
                        }
                    });
                    CloudCard.autoSync(a);
                }
            });
            Ui.glassPress(a, r);
            body.addView(r);
        }
        body.addView(Ui.tv(a, L10n.tr(a, "不想显示称号可以去资料里关掉；管理层发的称号会一直留在这个列表里。",
                        "不想顯示稱號可以去資料裡關掉；管理層發的稱號會一直留在這個列表裡。",
                        "You can switch titles off in your profile; titles sent by management stay in this list."),
                10.5f, p.textSub));
        Sheet.show(a, p, body);
    }

    /** 撤回公开内容：先问一次，再真的发空消息。 */
    private void confirmWipe() {
        LinearLayout body = Ui.col(a);
        body.setPadding(Ui.dp(a, 18), Ui.dp(a, 16), Ui.dp(a, 18), Ui.dp(a, 14));
        body.addView(Ui.tv(a, L10n.tr(a, "撤回我公开的内容", "撤回我公開的內容", "Withdraw public data"),
                17, p.text, true));
        body.addView(Ui.tv(a, L10n.tr(a, "会把你在云端的名片、用户目录、统计三条消息写成空，"
                        + "并清掉自己发过的崩溃记录。GitHub 仓库里已经提交过的旧文件只能被空内容覆盖，历史抹不掉。",
                        "會把你在雲端的名片、使用者目錄、統計三條訊息寫成空，並清掉自己發過的崩潰記錄。"
                                + "GitHub 倉庫裡已經提交過的舊檔案只能被空內容覆蓋，歷史抹不掉。",
                        "Card, directory entry and stats are overwritten with empty payloads, and your own crash reports are cleared. "
                                + "Files already committed to the public repo can only be overwritten, not removed from history."),
                12.5f, p.textSub));
        final android.app.Dialog[] hold = new android.app.Dialog[1];
        LinearLayout go = Sheet.row(a, p, L10n.tr(a, "确认撤回", "確認撤回", "Withdraw"),
                null, 0xFFFF5A5A);
        go.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (hold[0] != null) hold[0].dismiss();
                Toast.makeText(a, L10n.tr(a, "正在撤回…", "正在撤回…", "Withdrawing…"),
                        Toast.LENGTH_SHORT).show();
                CloudCard.wipeMine(a, new CloudCard.Done() {
                    @Override public void ok(String msg) {
                        final String line = msg;
                        Bg.ui(new Runnable() { @Override public void run() {
                            Toast.makeText(a, line, Toast.LENGTH_LONG).show();
                        } });
                    }
                    @Override public void fail(String msg) {
                        final String line = L10n.tr(a, "撤回失败：", "撤回失敗：", "Failed: ") + msg;
                        Bg.ui(new Runnable() { @Override public void run() {
                            Toast.makeText(a, line, Toast.LENGTH_LONG).show();
                        } });
                    }
                });
            }
        });
        body.addView(go);
        hold[0] = Sheet.show(a, p, body);
    }

    /** 精选图片那块：加图/删图/换图之后整块重建，计数和缩略图一起更新。 */
    private void rebuildPhotos() {
        if (photoHost == null) return;
        photoHost.removeAllViews();
        photoHost.addView(PhotoPicks.card(a, p, new Runnable() {
            @Override public void run() { rebuildPhotos(); }
        }));
    }

    private void reloadTags() {
        if (tagFlow == null) return;
        tagFlow.removeAllViews();
        List<String> tags = ProfileStore.tags(a);
        if (tags.isEmpty()) {
            tagFlow.setVisibility(View.GONE);
            return;
        }
        tagFlow.setVisibility(View.VISIBLE);
        for (int i = 0; i < tags.size(); i++) {
            tagFlow.addView(ProfileEdit.chipView(a, p, tags.get(i), false, ProfileStore.tagColor(a, tags.get(i))));
        }
    }

    private void applyBanner() {
        if (bannerView == null) return;
        Bitmap cover = ProfileStore.hasBanner(a) ? ProfileEdit.bannerBitmap(a, 0) : null;
        if (title != null) {
            boolean hasImg = cover != null;
            title.setTextColor(hasImg ? 0xFFFFFFFF : p.text);
            sub.setTextColor(hasImg ? 0xCCFFFFFF : p.textSub);
            title.setShadowLayer(hasImg ? Ui.dp(a, 6) : 0, 0, Ui.dp(a, 1), 0x88000000);
            sub.setShadowLayer(hasImg ? Ui.dp(a, 4) : 0, 0, Ui.dp(a, 1), 0x88000000);
        }
        applyFade();
        bannerView.setCover(cover);
        bannerView.setVisibility(View.VISIBLE);
        if (cover != null) {
            /* 背景图在每一套风格里都按原样画，玻璃也不减透明度；
               保留了上方压暗、下方收口这两层，标题和头像仍然看得清。 */
            bannerView.setAlpha(1f);
            bannerView.setBackground(null);
            /* 下沿收口只留一层淡淡的雾，别用实心底色把整页那张底图盖死 */
            if (fadeView != null) fadeView.setAlpha(0.55f);
            if (fadeView != null) fadeView.setAlpha(1f);
        } else if (GlassStyle.on(a)) {
            bannerView.setBackground(GlassStyle.panel(a, 0f));
        } else if (p.spring) {
            bannerView.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{p.primary, dim(p.deep)}));
        } else {
            bannerView.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{p.mintPanel, p.deep}));
        }
    }

    private void applyFade() {
        if (fadeView == null) return;
        int bottom = p.bg;
        int base = GlassStyle.on(a) ? 205 : 255;
        int solid = Color.argb(base, Color.red(bottom), Color.green(bottom), Color.blue(bottom));
        int near = Color.argb((int) (base * 0.72f), Color.red(bottom), Color.green(bottom), Color.blue(bottom));
        int mid = Color.argb((int) (base * 0.34f), Color.red(bottom), Color.green(bottom), Color.blue(bottom));
        fadeView.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,
                new int[]{solid, near, mid, Color.TRANSPARENT}));
    }

    private void applyAvatar() {
        if (avatarView == null) return;
        int px = Ui.dp(a, 110);
        Bitmap circle = null;
        if (ProfileStore.hasAvatar(a)) {
            Bitmap raw = ProfileEdit.avatarBitmap(a);
            if (raw != null) circle = circleBitmap(raw, px);
        }
        if (circle != null) {
            /* 自己上传的头像也走同一套：外框那一圈 + 右下角圆标都按称号配色画 */
            avatarView.setImageBitmap(TitleLook.avatar(circle, px,
                    TitleStore.self(a).length() > 0 ? TitleStore.selfStyle(a) : TitleLook.plain(),
                    TitleStore.self(a).length() > 0 && TitleStore.show(a)));
            avatarView.setBackground(null);
            return;
        }
        avatarView.setImageBitmap(TitleLook.avatar(
                DefaultAvatar.bitmap(px, DefaultAvatar.tintFor(ProfileStore.id(a))), px,
                TitleStore.self(a).length() > 0 ? TitleStore.selfStyle(a) : TitleLook.plain(),
                TitleStore.self(a).length() > 0 && TitleStore.show(a)));
        avatarView.setBackground(null);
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
        BitmapShader shader = new BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        float scale = sizePx / (float) Math.min(src.getWidth(), src.getHeight());
        android.graphics.Matrix m = new android.graphics.Matrix();
        m.postScale(scale, scale);
        m.postTranslate((sizePx - src.getWidth() * scale) / 2f, (sizePx - src.getHeight() * scale) / 2f);
        shader.setLocalMatrix(m);
        paint.setShader(shader);
        c.drawCircle(sizePx / 2f, sizePx / 2f, sizePx / 2f, paint);
        return out;
    }

    private int favCount() {
        try {
            return FavStore.list(a).size() + WebStore.favorites(a).size();
        } catch (Throwable t) {
            return 0;
        }
    }

    // ------------------------------------------------------------- 分组行

    /** 把一行标题染成指定颜色（登出这种要标红的）。 */
    private void tintTitle(View row, int color) {
        try {
            LinearLayout box = (LinearLayout) ((LinearLayout) row).getChildAt(0);
            TextView t = (TextView) box.getChildAt(0);
            t.setTextColor(color);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageMe"); }
    }

    /** 同步历史：读 push_history 那三十条，按最新在前列出来。 */
    private static void syncLog(final Activity a) {
        final Palette p = Palette.of(a);
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, L10n.tr(a, "同步历史", "同步歷史", "Sync history")));
        body.addView(Sheet.note(a, p, L10n.tr(a, "最近三十次自动上传：时间、走哪条通道、传了多少字节。",
                "最近三十次自動上傳：時間、走哪條通道、傳了多少位元組。",
                "The last thirty automatic uploads: when, which channel, how many bytes.")));
        org.json.JSONArray arr = com.clearblue.furrygamehub.data.CloudCard.pushHistory(a);
        if (arr.length() == 0) {
            body.addView(Ui.tv(a, L10n.tr(a, "还没有记录", "還沒有記錄", "Nothing yet"), 12.5f, p.textSub));
        } else {
            for (int i = 0; i < arr.length(); i++) {
                org.json.JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                String line = com.clearblue.furrygamehub.data.When.stamp(o.optLong("at")) + " · " + o.optString("ch")
                        + " · " + (o.optInt("b") / 1024) + " KB";
                TextView t = Ui.tv(a, line, 12, i == 0 ? p.text : p.textSub);
                t.setPadding(0, Ui.dp(a, 6), 0, Ui.dp(a, 6));
                body.addView(t);
            }
        }
        LinearLayout close = Sheet.row(a, p, L10n.tr(a, "关闭", "關閉", "Close"), null, p.primary);
        body.addView(close);
        final android.app.Dialog d = Sheet.show(a, p, body);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { d.dismiss(); }
        });
    }

    private View row(Activity a, LinearLayout col, CharSequence titleText, CharSequence subText,
                     View.OnClickListener l) {
        boolean glass = GlassStyle.on(a);
        boolean spring = SpringStyle.on(a);
        LinearLayout r = Ui.row(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(Ui.dp(a, spring ? 8 : glass ? 13 : 2), Ui.dp(a, spring ? 14 : glass ? 11 : 12),
                Ui.dp(a, spring ? 8 : glass ? 13 : 2), Ui.dp(a, spring ? 14 : glass ? 11 : 12));

        LinearLayout box = Ui.col(a);
        TextView t = Ui.tv(a, titleText, spring ? 14.5f : 15,
                spring ? SpringStyle.ink(a) : p.text, true);
        if (spring) t.setTypeface(SpringStyle.typeface(a, true));
        box.addView(t);
        if (subText != null && subText.length() > 0) {
            TextView s = Ui.tv(a, subText, spring ? 10.5f : 11.5f,
                    spring ? SpringStyle.subInk(a) : p.textSub);
            if (spring) s.setTypeface(SpringStyle.typeface(a, false));
            s.setMaxLines(2);
            s.setEllipsize(TextUtils.TruncateAt.END);
            s.setPadding(0, Ui.dp(a, 3), 0, 0);
            box.addView(s);
        }
        r.addView(box, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView chev = Ui.tv(a, "›", spring ? 16 : 18,
                spring ? SpringStyle.subInk(a) : p.textSub, false);
        chev.setPadding(Ui.dp(a, 8), 0, 0, 0);
        r.addView(chev);

        if (glass) {
            r.setBackground(GlassStyle.row(a, p.primary));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = Ui.dp(a, 6);
            r.setLayoutParams(lp);
        } else if (spring) {
            r.setBackground(null);
        } else {
            r.setBackground(Ui.pressTint(a, 10f, Ui.tint(a, p.dark ? 0x22FFFFFF : 0x1F16B98C)));
        }
        r.setClickable(true);
        r.setFocusable(true);
        r.setOnClickListener(l);
        Ui.glassPress(a, r);
        col.addView(r);
        if (spring) {
            View line = new View(a);
            line.setBackgroundColor(SpringStyle.divider(a));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, SpringStyle.dp(a, 0.8f));
            lp.leftMargin = SpringStyle.dp(a, 8);
            col.addView(line, lp);
        }
        return r;
    }


    /** 头部背景图：宽度铺满、高度不够时往下溢出裁掉（顶部对齐），不依赖 scaleType。 */
    /**
     * 整页背景：用户自己的背景图铺在页面最下面，图片下沿长渐变收口进当前风格的页面底色，
     * 之后整页都是这层底色。薄荷 / 液态玻璃 / 新春都画这一层，风格只决定收口用的底色。
     */
    public static final class BackdropView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Paint veil = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.RectF dst = new android.graphics.RectF();
        private final android.graphics.Matrix matrix = new android.graphics.Matrix();
        private Bitmap cover;
        private Bitmap small;
        private int bgColor = 0xFFFFFFFF;
        private int veilAlpha = 0xB4;

        public BackdropView(Context c) { super(c); }

        public void set(Bitmap b, int bg, int alpha) {
            cover = b;
            bgColor = bg;
            veilAlpha = Math.max(0, Math.min(255, alpha));
            small = null;
            invalidate();
        }

        /** 整页铺满：先把图缩到很小再放大，得到柔和的雾化底，不用 RenderScript。 */
        private Bitmap blurred(int w, int h) {
            if (cover == null || cover.isRecycled()) return null;
            int sw = 24;
            int sh = Math.max(8, (int) (cover.getHeight() * (sw / (float) Math.max(1, cover.getWidth()))));
            try {
                Bitmap b = Bitmap.createBitmap(sw, sh, Bitmap.Config.ARGB_8888);
                Canvas c = new Canvas(b);
                Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
                c.drawBitmap(cover, null, new android.graphics.Rect(0, 0, sw, sh), p);
                return b;
            } catch (Throwable t) {
                return cover;
            }
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            if (cover == null || cover.isRecycled()) return;
            if (small == null || small.isRecycled()) small = blurred(w, h);
            if (small == null) return;
            /* 铺满整页，居中裁切，等于这张图就是整页的底 */
            float scale = Math.max(w / (float) small.getWidth(), h / (float) small.getHeight());
            float dw = small.getWidth() * scale, dh = small.getHeight() * scale;
            float left = (w - dw) / 2f, top = (h - dh) / 2f;
            dst.set(left, top, left + dw, top + dh);
            canvas.drawBitmap(small, null, dst, paint);
            /* 盖一层当前风格的页面底色，文字和卡片照样看得清，风格也不至于被完全顶掉 */
            veil.setColor((bgColor & 0x00FFFFFF) | (veilAlpha << 24));
            canvas.drawRect(0, 0, w, h, veil);
        }
    }

    static final class BannerView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private Bitmap cover;
        private final android.graphics.RectF dst = new android.graphics.RectF();

        BannerView(Context c) { super(c); }

        void setCover(Bitmap b) {
            cover = b;
            invalidate();
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (cover == null || cover.isRecycled()) return;
            int w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            float scale = Math.max(w / (float) cover.getWidth(), h / (float) cover.getHeight());
            float dw = cover.getWidth() * scale;
            float dh = cover.getHeight() * scale;
            float left = (w - dw) / 2f;
            dst.set(left, 0, left + dw, dh);
            canvas.save();
            canvas.clipRect(0, 0, w, h);
            canvas.drawBitmap(cover, null, dst, paint);
            canvas.restore();
        }
    }


    /** 精选照片的开关：默认是开着的（图是自己特意挑的），关掉后名片和他人视角都不显示。 */
    private void photoPubRow(LinearLayout col) {
        final boolean[] on = new boolean[]{ProfileStore.photoPublic(a)};
        LinearLayout r = Ui.row(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(Ui.dp(a, 2), Ui.dp(a, 12), Ui.dp(a, 2), Ui.dp(a, 12));
        LinearLayout box = Ui.col(a);
        box.addView(Ui.tv(a, L10n.tr(a, "显示精选照片", "顯示精選照片", "Show highlights"), 15, p.text, true));
        TextView subView = Ui.tv(a, L10n.tr(a, "名片上显示你挑的那几张图，关掉就不显示",
                        "名片上顯示你挑的那幾張圖，關掉就不顯示",
                        "Shows your picked images on the card; off hides them"),
                11.5f, p.textSub);
        subView.setPadding(0, Ui.dp(a, 3), 0, 0);
        box.addView(subView);
        r.addView(box, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final TextView state = Ui.tv(a, on[0]
                        ? L10n.tr(a, "已显示", "已顯示", "Shown")
                        : L10n.tr(a, "已隐藏", "已隱藏", "Hidden"),
                12, on[0] ? p.primary : p.textSub, true);
        state.setPadding(Ui.dp(a, 10), Ui.dp(a, 6), Ui.dp(a, 2), Ui.dp(a, 6));
        r.addView(state);
        r.setClickable(true);
        r.setFocusable(true);
        r.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                on[0] = !on[0];
                ProfileStore.setPhotoPublic(a, on[0]);
                state.setText(on[0]
                        ? L10n.tr(a, "已显示", "已顯示", "Shown")
                        : L10n.tr(a, "已隐藏", "已隱藏", "Hidden"));
                state.setTextColor(on[0] ? p.primary : p.textSub);
            }
        });
        Ui.glassPress(a, r);
        col.addView(r);
    }

    /** 公开开关行：标题 + 说明 + 右侧「已公开 / 已隐藏」，点一下即切换。 */
    private void pubRow(LinearLayout col, final String key, CharSequence titleText, CharSequence subText) {
        final boolean[] on = new boolean[]{ProfileStore.pub(a, key)};
        LinearLayout r = Ui.row(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(Ui.dp(a, 2), Ui.dp(a, 12), Ui.dp(a, 2), Ui.dp(a, 12));

        LinearLayout box = Ui.col(a);
        box.addView(Ui.tv(a, titleText, 15, p.text, true));
        TextView subView = Ui.tv(a, subText, 11.5f, p.textSub);
        subView.setPadding(0, Ui.dp(a, 3), 0, 0);
        box.addView(subView);
        r.addView(box, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final TextView state = Ui.tv(a, on[0]
                        ? L10n.tr(a, "已公开", "已公開", "Shown")
                        : L10n.tr(a, "已隐藏", "已隱藏", "Hidden"),
                12, on[0] ? p.primary : p.textSub, true);
        state.setPadding(Ui.dp(a, 10), Ui.dp(a, 6), Ui.dp(a, 2), Ui.dp(a, 6));
        r.addView(state);
        r.setClickable(true);
        r.setFocusable(true);
        r.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                on[0] = !on[0];
                ProfileStore.setPub(a, key, on[0]);
                state.setText(on[0]
                        ? L10n.tr(a, "已公开", "已公開", "Shown")
                        : L10n.tr(a, "已隐藏", "已隱藏", "Hidden"));
                state.setTextColor(on[0] ? p.primary : p.textSub);
            }
        });
        Ui.glassPress(a, r);
        col.addView(r);
    }

    /** 背景图绘制：左右铺满、上沿贴顶，多出来的高度从下方裁掉。 */
    static final class TopCropDrawable extends android.graphics.drawable.Drawable {
        private final Bitmap bmp;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final android.graphics.RectF dst = new android.graphics.RectF();

        TopCropDrawable(Bitmap bmp) {
            this.bmp = bmp;
        }

        @Override public void draw(Canvas c) {
            android.graphics.Rect b = getBounds();
            if (b.width() <= 0 || b.height() <= 0 || bmp == null || bmp.isRecycled()) return;
            float scale = Math.max(b.width() / (float) bmp.getWidth(),
                    b.height() / (float) bmp.getHeight());
            float dw = bmp.getWidth() * scale;
            float dh = bmp.getHeight() * scale;
            float left = b.left + (b.width() - dw) / 2f;
            dst.set(left, b.top, left + dw, b.top + dh);
            c.save();
            c.clipRect(b);
            c.drawBitmap(bmp, null, dst, paint);
            c.restore();
        }

        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }

        @Override public void setColorFilter(android.graphics.ColorFilter cf) { paint.setColorFilter(cf); }

        @Override public int getOpacity() { return android.graphics.PixelFormat.OPAQUE; }
    }

    static String versionName(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
        } catch (Throwable t) {
            return "";
        }
    }

    /** 一张表，把每级需求列清楚，省得用户自己算。 */
    private void showXpRules(Activity a, Palette p) {
        LinearLayout box = Sheet.body(a, p);
        box.addView(Sheet.title(a, p, L10n.tr(a, "经验规则", "經驗規則", "How XP works")));
        box.addView(Sheet.note(a, p, L10n.tr(a,
                "每天在签到页按一下 +5 经验，只算一次；留言要 10 级，点赞随时可点。",
                "每天在簽到頁按一下 +5 經驗，只算一次；留言要 10 級，點讚隨時可點。",
                "+5 XP per manual check-in, once a day; messages need level 10, likes are always open.")));
        StringBuilder b = new StringBuilder();
        for (int lv = 1; lv <= 10; lv++) {
            b.append("Lv.").append(lv).append(" → ").append(Xp.needFor(lv)).append("\n");
        }
        b.append("…\nLv.99 → ").append(Xp.needFor(99)).append("\n");
        LinearLayout card = Pages.card(a, p);
        TextView tv = Ui.tv(a, b.toString().trim(), 12, p.text);
        card.addView(tv);
        box.addView(card);
        LinearLayout close = Sheet.row(a, p, L10n.tr(a, "关闭", "關閉", "Close"), null, p.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Sheet.dismissTop(a); }
        });
        box.addView(close);
        Sheet.show(a, p, box);
    }

    /** 经验流水：谁给了多少、什么原因、什么时候。 */
    private void showXpLog(Activity a, Palette p) {
        String uid = ProfileStore.id(a);
        java.util.List<Object[]> list = Xp.logOf(a, uid);
        LinearLayout box = Sheet.body(a, p);
        box.addView(Sheet.title(a, p, L10n.tr(a, "经验明细", "經驗明細", "XP history")));
        box.addView(Sheet.note(a, p, L10n.tr(a,
                "只记在本机，最多留 200 条。换设备不会带过去。",
                "只記在本機，最多留 200 條。換裝置不會帶過去。",
                "Stored on this device only, up to 200 entries.")));
        if (list.isEmpty()) {
            LinearLayout card = Pages.card(a, p);
            card.addView(Ui.tv(a, L10n.tr(a, "还没有记录，去签到一次就有。",
                    "還沒有記錄，去簽到一次就有。", "Nothing yet; check in once."), 12, p.textSub));
            box.addView(card);
        } else {
            LinearLayout card = Pages.card(a, p);
            int n = 0;
            for (Object[] e : list) {
                if (n++ >= 30) break;
                int d = (Integer) e[0];
                String k = String.valueOf(e[1]);
                long t = (Long) e[2];
                String when = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US)
                        .format(new java.util.Date(t));
                LinearLayout r = new LinearLayout(a);
                r.setOrientation(LinearLayout.HORIZONTAL);
                TextView left = Ui.tv(a, (d >= 0 ? "+" : "") + d + "  " + (k.length() == 0 ? "-" : k),
                        12, p.text);
                left.setTypeface(null, android.graphics.Typeface.BOLD);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                        LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                r.addView(left, lp);
                r.addView(Ui.tv(a, when, 11, p.textSub));
                card.addView(r);
            }
            box.addView(card);
        }
        LinearLayout close = Sheet.row(a, p, L10n.tr(a, "关闭", "關閉", "Close"), null, p.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Sheet.dismissTop(a); }
        });
        box.addView(close);
        Sheet.show(a, p, box);
    }

    /** 我在哪留过言：本机账本，最近 30 条，能一条条删。 */
    /** 签到行副标题：连续多少天、本月签了几天。 */
    private String signSub() {
        String me = ProfileStore.id(a);
        int streak = com.clearblue.furrygamehub.data.Xp.streak(a, me);
        boolean today = com.clearblue.furrygamehub.data.Xp.signedToday(a, me);
        String ym = new java.text.SimpleDateFormat("yyyy-MM", java.util.Locale.US)
                .format(new java.util.Date());
        int month = 0;
        for (String d : com.clearblue.furrygamehub.data.Xp.signedDays(a, me)) {
            if (d != null && d.startsWith(ym)) month++;
        }
        return L10n.tr(a, "本月已签 " + month + " 天 · 连续 " + streak + " 天"
                        + (today ? " · 今天签过了" : " · 今天还没签"),
                "本月已簽 " + month + " 天 · 連續 " + streak + " 天"
                        + (today ? " · 今天簽過了" : " · 今天還沒簽"),
                month + " days this month · " + streak + "-day streak"
                        + (today ? " · done today" : " · not yet today"));
    }

    /** 称号显示开关那行的文案跟着当前状态走。 */
    private void refreshTitleShowRow() {
        if (titleShowRow == null) return;
        boolean on = com.clearblue.furrygamehub.data.TitleStore.show(a);
        try {
            LinearLayout box = (LinearLayout) titleShowRow;
            LinearLayout inner = (LinearLayout) box.getChildAt(0);
            if (inner != null && inner.getChildCount() > 1) {
                ((TextView) inner.getChildAt(1)).setText(on
                        ? L10n.tr(a, "开 · 名字后面带着称号", "開 · 名字後面帶著稱號", "On: shown after your name")
                        : L10n.tr(a, "关 · 只有自己看得到", "關 · 只有自己看得到", "Off: only you can see it"));
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageMe"); }
    }

    /** 我的名片链接：二维码 + 复制深链。 */
    private void showMyCardLink(final Activity a) {
        final String id = ProfileStore.id(a);
        if (id == null || id.length() == 0) {
            android.widget.Toast.makeText(a, L10n.tr(a, "还没有账号 ID", "還沒有帳號 ID", "No ID yet"),
                    android.widget.Toast.LENGTH_SHORT).show();
            return;
        }
        final String link = "furrygamehub://user/" + id;
        com.clearblue.furrygamehub.ui.QrShow.show(a, p,
                L10n.tr(a, "我的名片 · " + id, "我的名片 · " + id, "My card · " + id), link);
        try {
            android.content.ClipboardManager cm = (android.content.ClipboardManager)
                    a.getSystemService(android.content.Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(android.content.ClipData.newPlainText("card", link));
            android.widget.Toast.makeText(a, L10n.tr(a, "名片链接已复制", "名片連結已複製", "Card link copied"),
                    android.widget.Toast.LENGTH_SHORT).show();
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageMe"); }
    }

    /** 别人回复我的留言：本机已有副本的范围内列出来，点一条进那处留言板。 */
    private void showInbox(Activity a, Palette p) {
        final java.util.List<Object[]> list =
                com.clearblue.furrygamehub.data.Msg.inbox(a, ProfileStore.id(a));
        LinearLayout box = Sheet.body(a, p);
        box.addView(Sheet.title(a, p, L10n.tr(a, "收到的留言", "收到的留言", "Replies to me")));
        box.addView(Sheet.note(a, p, L10n.tr(a,
                "别人在你留言下面点「回复」并选了你，才会出现在这里；只看得见这台手机已经有副本的留言板。",
                "別人在你留言下面點「回覆」並選了你，才會出現在這裡；只看見這台手機已經有副本的留言板。",
                "Only replies that picked you, and only from boards this phone already has a copy of.")));
        if (list.isEmpty()) {
            LinearLayout card = Pages.card(a, p);
            card.addView(Ui.tv(a, L10n.tr(a, "还没有人回复你。", "還沒有人回覆你。", "No replies yet."),
                    12, p.textSub));
            box.addView(card);
        } else {
            int n = 0;
            for (final Object[] e : list) {
                if (n++ >= 30) break;
                final String root = String.valueOf(e[0]);
                final String key = String.valueOf(e[1]);
                final String who = String.valueOf(e[2]);
                final String name = String.valueOf(e[3]);
                final String text = String.valueOf(e[4]);
                long at = ((Long) e[5]);
                LinearLayout r = Sheet.row(a, p,
                        (name == null || name.length() == 0 ? who : name) + "：" + text,
                        com.clearblue.furrygamehub.data.When.stamp(at), p.text);
                r.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        Sheet.dismissTop(a);
                        com.clearblue.furrygamehub.page.MsgBoardActivity.open(a, root, key, 0, true);
                    }
                });
                box.addView(r);
            }
        }
        LinearLayout close = Sheet.row(a, p, L10n.tr(a, "关闭", "關閉", "Close"), null, p.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Sheet.dismissTop(a); }
        });
        box.addView(close);
        Sheet.show(a, p, box);
    }

    private void showMyMsgs(Activity a, Palette p) {
        java.util.List<Object[]> list = com.clearblue.furrygamehub.data.Msg.mine(a);
        LinearLayout box = Sheet.body(a, p);
        box.addView(Sheet.title(a, p, L10n.tr(a, "我的留言", "我的留言", "My messages")));
        box.addView(Sheet.note(a, p, L10n.tr(a,
                "只记在本机，发过才算；换设备不会带过去。删掉会从云端一起消失。",
                "只記在本機，發過才算；換裝置不會帶過去。刪掉會從雲端一起消失。",
                "Recorded on this device only. Deleting removes it from the cloud too.")));
        if (list.isEmpty()) {
            LinearLayout card = Pages.card(a, p);
            card.addView(Ui.tv(a, L10n.tr(a, "还没在任何地方留过言。", "還沒在任何地方留過言。",
                    "You have not posted anywhere yet."), 12, p.textSub));
            box.addView(card);
        } else {
            int n = 0;
            for (final Object[] e : list) {
                if (n++ >= 30) break;
                final String root = String.valueOf(e[0]);
                final String key = String.valueOf(e[1]);
                final String text = String.valueOf(e[2]);
                final long at = (Long) e[3];
                LinearLayout card = Pages.card(a, p);
                String where = com.clearblue.furrygamehub.data.Msg.CARD.equals(root)
                        ? L10n.tr(a, "名片", "名片", "Card") : L10n.tr(a, "合集", "合集", "Collection");
                card.addView(Ui.tv(a, where + " · " + key + " · " + When.stamp(at), 10.5f, p.textSub));
                card.addView(Ui.tv(a, text, 12.5f, p.text));
                LinearLayout acts = Ui.row(a);
                acts.setGravity(android.view.Gravity.CENTER_VERTICAL);
                TextView del = Ui.tv(a, L10n.tr(a, "删掉这条", "刪掉這條", "Delete"), 11.5f, 0xFFD93B3B, true);
                del.setPadding(0, Ui.dp(a, 6), 0, 0);
                del.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        com.clearblue.furrygamehub.data.Msg.remove(a, root, key, at,
                                new com.clearblue.furrygamehub.data.CloudCard.Done() {
                            @Override public void ok(String msg) {
                                Bg.ui(new Runnable() { @Override public void run() {
                                    Sheet.dismissTop(a);
                                    showMyMsgs(a, p);
                                } });
                            }
                            @Override public void fail(String why) {
                                final String line = L10n.tr(a, "没删掉，过会儿再试",
                                        "沒刪掉，過會兒再試", "Not deleted; try again");
                                Bg.ui(new Runnable() { @Override public void run() {
                                    android.widget.Toast.makeText(a, line,
                                            android.widget.Toast.LENGTH_SHORT).show();
                                } });
                            }
                        });
                    }
                });
                acts.addView(del);
                card.addView(acts);
                box.addView(card);
                box.addView(Ui.spacer(a, 6));
            }
        }
        LinearLayout close = Sheet.row(a, p, L10n.tr(a, "关闭", "關閉", "Close"), null, p.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Sheet.dismissTop(a); }
        });
        box.addView(close);
        Sheet.show(a, p, box);
    }
}
