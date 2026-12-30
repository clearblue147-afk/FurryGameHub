package com.clearblue.furrygamehub.page;

import com.clearblue.furrygamehub.R;
import com.clearblue.furrygamehub.L10n;
import com.clearblue.furrygamehub.LocaleHelper;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.data.Xp;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.widget.ImageView;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.util.Base64;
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
import java.util.List;

/**
 * 云名片：把自己的个人页发布到一个公开 GitHub 仓库，别人按 ID 就能打开。
 *
 * 不用自建服务器：仓库是公开的，名片就是 c/&lt;ID&gt;.json 这个文件；
 * 「搜索 ID」= 拼出 raw 地址直接取。发布侧要一个自己的 token，填一次即可。
 */
public class CloudCardActivity extends Activity implements com.clearblue.furrygamehub.ui.Refreshable {

    private static final int PAGE = 50;
    /** 名片构建时只向云端问一次称号，避免 reload 自己转自己。 */
    private boolean titleTried;

    /** 别人名片的只读模式：带上 ID 直接打开。 */
    public static final String EXTRA_ID = "fgh_card_id";

    public static void open(android.app.Activity from, String id) {
        android.content.Intent it = new android.content.Intent(from, CloudCardActivity.class);
        it.putExtra(EXTRA_ID, id);
        from.startActivity(it);
    }

    private String viewId;
    /** 这张名片是从本机快照显示出来的：顶部必须写清快照时间。 */
    private boolean fromCache;
    /** 本机副本在、但三条通道都确认已经没有这号人（注销或撤回）。 */
    private boolean goneFromCloud;
    private long cacheAt;

    private Palette p;
    private boolean glass;
    private BounceScrollView scroll;
    private GlassParallax parallax;

    private LinearLayout resultBox;
    private String tab = "rec";
    private int page;
    private JSONObject card;
    /** 三条通道各自的那份，同一个 ID 只算一个人，顶部可以切换看哪份。 */
    private JSONObject mqCard;
    private TextView cloudLine;
    /* 「自动上传状态」「上次上传」「还没发出去的 N 份」三行，补发结束后要原地刷新，
       不能只改顶部那句状态，否则会出现「正在自动补发」跟「还没上传过」同时挂着。 */
    private TextView autoLine, lastLine, pendLine;

    /** 状态行：手机现在实际走的是哪条云端服务器，以及上次通的时间。 */
    /** 「上次上传：3 分钟前」/「还没上传过」。 */
    /** 补发/发布结束后重读三行状态：自动上传结果、上次上传时间、队列还剩几份。 */
    private void refreshStateRows() {
        if (autoLine != null) {
            String a = CloudCard.autoState(this);
            autoLine.setText(a);
            autoLine.setVisibility(a.length() == 0 ? View.GONE : View.VISIBLE);
        }
        if (lastLine != null) lastLine.setText(lastPushText());
        if (pendLine != null) {
            String t = CloudCard.pendingText(this);
            pendLine.setText(t.length() == 0 ? "" : t);
            pendLine.setVisibility(t.length() == 0 ? View.GONE : View.VISIBLE);
        }
        if (cloudLine != null) cloudLine.setText(cloudText());
    }

    private String lastPushText() {
        long at = CloudCard.lastPushed(this);
        if (at <= 0) return tr("还没上传过 · 改完资料点一下发布，之后就会自己传",
                "還沒上傳過 · 改完資料點一下發布，之後就會自己傳",
                "Not uploaded yet · hit publish once, then edits upload themselves");
        String when = com.clearblue.furrygamehub.data.When.ago(this, at);
        return tr("上次上传：", "上次上傳：", "Last upload: ") + when;
    }

    private String cloudText() {
        String where = CloudCard.mqWhere(this);
        if (where.length() == 0) {
            return tr("云端：还没连上过（点下面「测云端服务器」看哪条通）",
                    "雲端：還沒連上過（點下面「測雲端伺服器」看哪條通）",
                    "Cloud: not connected yet (run Test cloud servers below)");
        }
        return tr("云端走：", "雲端走：", "Cloud via: ") + where;
    }

    private void refreshCloudLine() {
        if (cloudLine != null) cloudLine.setText(cloudText());
    }
    private JSONObject ghCard;
    /** 当前显示的是哪一条：gt = Gitee，mq = 云端，gh = GitHub。 */
    private String src = "gt";
    /** Gitee 那份（只从 gitee.com 读，不掺别的通道）。 */
    private JSONObject gtCard;

    /** 顶部头图：跟个人页一样是一层背景，内容（返回、标题、卡片）都盖在它上面。 */
    private FrameLayout heroHost;
    /** 垫在整页最下面、不随内容滚动的那张头图：任何风格都画在这一层，内容压在上面。 */
    private FrameLayout heroRoot;
    private LinearLayout bodyCol;
    private int baseTopPad, padL, padR;
    private TextView backText, titleText, subText;
    /** 头图背景层之下的留白：让第一张卡落进图的下半段，图才不被卡片整片盖死。 */
    private View heroSpacer;

    /** 下拉刷新：这一页把自己重建一遍，数据重新读。 */
    @Override public void reload() {
        try { recreate(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCardActivity"); }
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        try { CrashLog.install(getApplicationContext()); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCardActivity"); }
        try { AppLog.init(getApplicationContext()); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCardActivity"); }
        try { CardCache.trim(getApplicationContext()); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCardActivity"); }
        applyTheme();
        viewId = getIntent() == null ? null : getIntent().getStringExtra(EXTRA_ID);
        p = Palette.of(this);
        LayoutCfg cfg = LayoutCfg.compute(this);
        Ui.setScale(cfg.textScale * LocaleHelper.fontFactor(this));
        setContentView(build());
        com.clearblue.furrygamehub.ui.GlassLayer.attach(this);
    }

    /** 折叠展开、转屏、换字号档：整页按新宽度重算，不然卡片和格子会卡在旧尺寸上。 */
    @Override public void onConfigurationChanged(android.content.res.Configuration nc) {
        super.onConfigurationChanged(nc);
        try { recreate(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCardActivity"); }
    }

    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        /* 弹窗里改完数据关掉以后，这一页跟着重画；版本号没变就不动 */
        if (hasFocus) {
            com.clearblue.furrygamehub.data.Rev.touch(this, new Runnable() {
                @Override public void run() { recreate(); }
            });
        }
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
        /* 新春风格整页背景走统一那套（宣纸 + 远山 + 云纹），不再只是一条渐变，跟其他页一致 */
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

        /* 名片头图只在薄荷风格用得到，液态玻璃 / 新春 2027 不建这一层 */
        heroRoot = null;

        scroll = new BounceScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);
        if (glass) scroll.setTag(R.id.tag_glass_page_root, Boolean.TRUE);
        LinearLayout col = Ui.col(this);
        int pad = Ui.dp(this, glass ? 18 : 22);
        bodyCol = col;
        padL = pad + SystemBars.left();
        padR = pad + SystemBars.right();
        baseTopPad = Ui.dp(this, glass ? 14 : 18) + SystemBars.top();
        col.setPadding(padL, baseTopPad, padR, Ui.dp(this, 28) + SystemBars.bottom());
        /* 头图是一层背景：先铺满版心宽度的一整块，内容整列压在它上面，
           返回、标题、卡片都能盖到图上去，图不是单独占一行。 */
        FrameLayout pageWrap = new FrameLayout(this);
        pageWrap.setClipChildren(false);
        pageWrap.setClipToPadding(false);
        heroHost = new FrameLayout(this);
        heroHost.setClipChildren(true);
        FrameLayout.LayoutParams hlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, heroH());
        hlp.gravity = Gravity.TOP;
        heroHost.setVisibility(View.GONE);
        pageWrap.addView(heroHost, hlp);
        pageWrap.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        scroll.addView(pageWrap, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        if (glass) {
            LinearLayout top = Ui.row(this);
            top.setGravity(Gravity.CENTER_VERTICAL);
            top.setBackground(GlassStyle.panel(this, 22));
            top.setPadding(Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 14), Ui.dp(this, 4));
            top.setMinimumHeight(Ui.dp(this, 50));
            TextView back = Ui.tv(this, "‹", 30, p.text, true);
            back.setGravity(Gravity.CENTER);
            back.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { finish(); }
            });
            top.addView(back, new LinearLayout.LayoutParams(Ui.dp(this, 38), Ui.dp(this, 44)));
            TextView title = Ui.tv(this, viewId != null ? tr("名片", "名片", "Card")
                    : tr("云名片", "雲名片", "Cloud card"), 22, p.text, true);
            GlassPages.legible(this, p, title);
            backText = back;
            titleText = title;
            top.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            col.addView(top);
            col.addView(Ui.spacer(this, 14));
        } else {
            TextView back = Ui.tv(this, "← " + tr("返回", "返回", "Back"), 13, p.textSub);
            back.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 12));
            back.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { finish(); }
            });
            col.addView(back);
            TextView titleLg = Ui.tv(this, viewId != null ? tr("名片", "名片", "Card")
                    : tr("云名片", "雲名片", "Cloud card"), 24, p.text, true);
            col.addView(titleLg);
            backText = back;
            titleText = titleLg;
        }

        TextView sub = Ui.tv(this, viewId != null ? tr("公开名片", "公開名片", "Public card") :
                tr("名片放在一个公开仓库里，不用自己开服务器：发布一次，别人在「用户」里输入你的 ID 就能打开。",
                        "名片放在一個公開倉庫裡，不用自己開伺服器：發布一次，別人在「按 ID 查看」裡輸入你的 ID 就能打開。",
                        "The card lives in a public repo, no server needed: publish once and anyone can open it by your ID."),
                13, p.textSub);
        sub.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 14));
        col.addView(sub);
        subText = sub;

        heroSpacer = Ui.spacer(this, 0);
        col.addView(heroSpacer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0));

        boolean readonly = viewId != null;
        if (!readonly) {
            // ---- 名片本体：ID 与地址 ----
            LinearLayout mine = cardBox();
            mine.addView(label(tr("我的名片 ID", "我的名片 ID", "My card ID")));
            TextView myId = Ui.tv(this, ProfileStore.id(this), 17, p.text, true);
            myId.setPadding(0, Ui.dp(this, 5), 0, Ui.dp(this, 6));
            if (glass) GlassPages.legible(this, p, myId);
            mine.addView(myId);

            final TextView urlView = Ui.tv(this, CloudCard.cardUrl(this, ProfileStore.id(this)), 11, p.textSub);
            urlView.setMaxLines(2);
            urlView.setEllipsize(TextUtils.TruncateAt.END);
            if (glass) GlassPages.legible(this, p, urlView);
            urlView.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    copy(urlView.getText().toString());
                }
            });
            mine.addView(urlView);

            mine.addView(divider());
            mine.addView(sectionLabel(tr("发布", "發布", "Publish")));

            // 上面只留这一个要填的东西：token。填一次，之后改资料会自动上传
            final EditText token = input(CloudCard.token(this),
                    tr("GitHub token（填一次即可，之后改完资料会自动上传）",
                            "GitHub token（填一次即可，之後改完資料會自動上傳）",
                            "GitHub token (fill once; edits upload themselves afterwards)"));
            token.setSingleLine(true);
            token.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tlp.topMargin = Ui.dp(this, 2);
            mine.addView(token, tlp);

            /* 上传/验证/补发/重传都是等网络：旁边挂个转圈，别让人以为是卡住了 */
            LinearLayout stWrap = Ui.row(this);
            stWrap.setGravity(android.view.Gravity.CENTER_VERTICAL);
            stWrap.setPadding(0, Ui.dp(this, 8), 0, 0);
            final Spin statusSpin = new Spin(this, Spin.colorOf(this, p), 2.4f);
            statusSpin.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 16), Ui.dp(this, 16)));
            statusSpin.setVisibility(View.GONE);
            stWrap.addView(statusSpin);
            final TextView status = Ui.tv(this, "", 11.5f, p.textSub);
            status.setPadding(Ui.dp(this, 9), 0, 0, 0);
            if (glass) GlassPages.legible(this, p, status);
            stWrap.addView(status, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            mine.addView(stWrap);
            STATUS_SPINS.put(status, statusSpin);

            final TextView autoView = Ui.tv(this, CloudCard.autoState(this), 11.5f, p.textSub);
            autoLine = autoView;
            autoView.setPadding(0, Ui.dp(this, 4), 0, 0);
            autoView.setVisibility(CloudCard.autoState(this).length() == 0 ? View.GONE : View.VISIBLE);
            if (glass) GlassPages.legible(this, p, autoView);
            mine.addView(autoView);

            TextView lastView = Ui.tv(this, lastPushText(), 11.5f, p.textSub);
            lastLine = lastView;
            lastView.setPadding(0, Ui.dp(this, 4), 0, 0);
            if (glass) GlassPages.legible(this, p, lastView);
            mine.addView(lastView);

            /* 队列里排着没发出去的内容：点一下立刻再试一遍 */
            String pend = CloudCard.pendingText(this);
            if (pend.length() > 0) {
                final TextView pendView = Ui.tv(this, pend, 11.5f, p.primary);
                pendLine = pendView;
                pendView.setPadding(0, Ui.dp(this, 4), 0, 0);
                pendView.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        pendView.setText(tr("正在补发…", "正在補發…", "Retrying…"));
                        CloudCard.retryPending(CloudCardActivity.this, new CloudCard.Done() {
                            @Override public void ok(String m) {
                                runOnUiThread(new Runnable() {
                                    @Override public void run() {
                                        pendView.setText(CloudCard.pendingText(CloudCardActivity.this));
                                    }
                                });
                            }
                            @Override public void fail(String m) {
                                runOnUiThread(new Runnable() {
                                    @Override public void run() {
                                        pendView.setText(m);
                                        refreshStateRows();
                                    }
                                });
                            }
                        }, true);   /* 用户亲手点的，无视节流立刻试 */
                    }
                });
                if (glass) GlassPages.legible(this, p, pendView);
                mine.addView(pendView);
            }

            cloudLine = Ui.tv(this, cloudText(), 11.5f, p.textSub);
            cloudLine.setPadding(0, Ui.dp(this, 4), 0, 0);
            if (glass) GlassPages.legible(this, p, cloudLine);
            cloudLine.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { copy(CloudCard.mqWhere(CloudCardActivity.this)); }
            });
            mine.addView(cloudLine);

            // ---- 按钮：发布 · 保存 · 验证 ----
            LinearLayout actions = Ui.row(this);
            actions.setGravity(Gravity.CENTER_VERTICAL);
            actions.setPadding(0, Ui.dp(this, 12), 0, 0);
            final TextView push = pill(tr("立即发布", "立即發布", "Publish now"), true);
            actions.addView(push);
            actions.addView(Ui.hspacer(this, 8));


            // ---- 分享与二维码这些挪到单独一页（点这一行进去） ----
            mine.addView(divider());
            LinearLayout toolsRow = Ui.row(this);
            toolsRow.setGravity(Gravity.CENTER_VERTICAL);
            toolsRow.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 4));
            LinearLayout toolsCol = Ui.col(this);
            TextView toolsTitle = Ui.tv(this, tr("分享与云端工具", "分享與雲端工具", "Share & cloud tools"),
                    13.5f, p.text, true);
            TextView toolsSub = Ui.tv(this, tr("二维码 · 分享名片 · 单栏重传 · 测云端服务器",
                            "二維碼 · 分享名片 · 單欄重傳 · 測雲端伺服器",
                            "QR code · share · resend one section · test servers"),
                    11, p.textSub);
            toolsSub.setPadding(0, Ui.dp(this, 3), 0, 0);
            if (glass) {
                GlassPages.legible(this, p, toolsTitle);
                GlassPages.legible(this, p, toolsSub);
            }
            toolsCol.addView(toolsTitle);
            toolsCol.addView(toolsSub);
            toolsRow.addView(toolsCol, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView toolsArrow = Ui.tv(this, "›", 18, p.textSub, false);
            toolsArrow.setPadding(Ui.dp(this, 8), 0, 0, 0);
            toolsRow.addView(toolsArrow);
            toolsRow.setClickable(true);
            Ui.glassPress(this, toolsRow);
            toolsRow.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { openTools(status); }
            });
            mine.addView(toolsRow);

            // ---- 更多设置：默认收起 ----
            final LinearLayout more = Ui.col(this);
            more.setVisibility(View.GONE);

            more.addView(divider());
            more.addView(label(tr(
                    "上传顺序：Gitee 优先 → 云端 → GitHub（报错上报、公告、管理层操作、留言、合集、等级、封禁、清号等所有上传口都走这个顺序，镜像单独放在 Gitee 的 r/ 目录，不动原来的名片/称号/统计数据）",
                    "上傳順序：Gitee 優先 → 雲端 → GitHub（報錯上報、公告、管理層操作、留言、合集、等級、封禁、清號等所有上傳口都走這個順序，鏡像單獨放在 Gitee 的 r/ 目錄，不動原本的名片/稱號/統計資料）",
                    "Upload order: Gitee first → cloud → GitHub (crash reports, announcements, management actions, messages, collections, levels, bans, wipes; mirrors live in Gitee's r/ folder and never touch the existing card/title/stats data)")));
            more.addView(label(tr("数据存哪一条通道", "資料存哪一條通道", "Which channel stores your data")));
            final LinearLayout backRow = Ui.row(this);
            backRow.setGravity(Gravity.CENTER_VERTICAL);
            backRow.setPadding(0, Ui.dp(this, 8), 0, 0);
            final TextView chipGt = pill(tr("Gitee（国内直连）", "Gitee（國內直連）", "Gitee (CN direct)"), false);
            final TextView chipGh = pill("GitHub", false);
            final boolean isGh = CloudCard.BACKEND_GITHUB.equals(CloudCard.backend(this));
            paintChip(chipGt, !isGh);
            paintChip(chipGh, isGh);
            chipGt.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    CloudCard.setBackend(CloudCardActivity.this, CloudCard.BACKEND_GITEE);
                    paintChip(chipGt, true);
                    paintChip(chipGh, false);
                }
            });
            chipGh.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    CloudCard.setBackend(CloudCardActivity.this, CloudCard.BACKEND_GITHUB);
                    paintChip(chipGt, false);
                    paintChip(chipGh, true);
                }
            });
            backRow.addView(chipGt);
            backRow.addView(Ui.hspacer(this, 8));
            backRow.addView(chipGh);
            more.addView(backRow);

            more.addView(label(tr("Gitee 数据仓库", "Gitee 資料倉庫", "Gitee data repo")));
            final EditText gtOwnerField = input(CloudCard.gtOwner(this),
                    tr("Gitee 用户名", "Gitee 使用者名", "Gitee user"));
            gtOwnerField.setSingleLine(true);
            final EditText gtRepoField = input(CloudCard.gtRepo(this),
                    tr("仓库名", "倉庫名", "Repository"));
            gtRepoField.setSingleLine(true);
            more.addView(gtOwnerField, wrapLp(this));
            more.addView(gtRepoField, wrapLp(this));
            final EditText gtTokenField = input(CloudCard.gtTokenField(this),
                    tr("Gitee 令牌（已内置，留空即可）", "Gitee 權杖（已內建，留空即可）",
                            "Gitee token (built in, leave empty)"));
            gtTokenField.setSingleLine(true);
            gtTokenField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            more.addView(gtTokenField, wrapLp(this));

            final LinearLayout gtHelp = Ui.row(this);
            gtHelp.setGravity(Gravity.CENTER_VERTICAL);
            gtHelp.setPadding(0, Ui.dp(this, 10), 0, 0);
            final TextView gtTest = pill(tr("测试连接", "測試連線", "Test"), false);
            gtTest.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    CloudCard.setGtOwner(CloudCardActivity.this, text(gtOwnerField).trim());
                    CloudCard.setGtRepo(CloudCardActivity.this, text(gtRepoField).trim());
                    CloudCard.setGtToken(CloudCardActivity.this, text(gtTokenField).trim());
                    setStatus(status, tr("正在测试 Gitee…", "正在測試 Gitee…", "Testing Gitee…"));
                    new Thread(new Runnable() {
                        @Override public void run() {
                            final String r = CloudCard.gtProbe(CloudCardActivity.this);
                            runOnUiThread(new Runnable() {
                                @Override public void run() {
                                    setStatus(status, r);
                                }
                            });
                        }
                    }).start();
                }
            });
            final TextView gtTokenLink = pill(tr("去生成令牌", "去產生權杖", "Get a token"), false);
            gtTokenLink.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    try {
                        startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,
                                android.net.Uri.parse("https://gitee.com/profile/personal_access_tokens")));
                    } catch (Throwable t) {
                        Toast.makeText(CloudCardActivity.this, "gitee.com/profile/personal_access_tokens",
                                Toast.LENGTH_LONG).show();
                    }
                }
            });
            gtHelp.addView(gtTest);
            gtHelp.addView(Ui.hspacer(this, 8));
            gtHelp.addView(gtTokenLink);
            more.addView(gtHelp);

            /* 内置令牌文件的健康状态：每次进页面都重新验一遍，被改过就直说 */
            final boolean gtBad = CloudCard.gtTampered(this);
            final boolean gtHas = CloudCard.gtToken(this).length() > 0;
            String gtState = gtBad
                    ? tr("内置令牌文件已被更改，请重新获取安装包",
                    "內建權杖檔案已被更改，請重新取得安裝包",
                    "Built-in token file has been modified — please get a fresh build")
                    : (gtHas ? tr("内置令牌已校验通过（不用自己填）", "內建權杖已校驗通過（不用自己填）",
                    "Built-in token verified (nothing to fill in)")
                    : tr("没有内置令牌，需要自己填一份", "沒有內建權杖，需要自己填一份",
                    "No built-in token — fill one in yourself"));
            final TextView gtStateView = Ui.tv(this, gtState, 11,
                    gtBad ? 0xFFFF6B6B : p.textSub);
            gtStateView.setPadding(0, Ui.dp(this, 8), 0, 0);
            if (glass) GlassPages.legible(this, p, gtStateView);
            more.addView(gtStateView);

            more.addView(divider());
            more.addView(label(tr("发布到哪个 GitHub 仓库", "發布到哪個 GitHub 倉庫", "Which GitHub repo")));
            LinearLayout which = Ui.row(this);
            which.setGravity(Gravity.CENTER_VERTICAL);
            which.setPadding(0, Ui.dp(this, 8), 0, 0);
            final String defOwner = CloudCard.OWNER_DEFAULT;
            final String defRepo = CloudCard.REPO_DEFAULT;
            final String curOwner = CloudCard.owner(this);
            final String curRepo = CloudCard.repo(this);
            final boolean isCustom = !(defOwner.equals(curOwner) && defRepo.equals(curRepo));

            final EditText ownerField = input(curOwner,
                    tr("GitHub 用户名或组织", "GitHub 使用者或組織", "GitHub user or org"));
            ownerField.setSingleLine(true);
            final EditText repoField = input(curRepo,
                    tr("仓库名", "倉庫名", "Repository"));
            repoField.setSingleLine(true);
            final LinearLayout customBox = Ui.col(this);
            customBox.addView(ownerField, wrapLp(this));
            customBox.addView(repoField, wrapLp(this));
            customBox.setVisibility(isCustom ? View.VISIBLE : View.GONE);

            final TextView defChip = pill(tr("内置仓库", "內建倉庫", "Built-in"), !isCustom);
            final TextView cusChip = pill(tr("自定义", "自訂", "Custom"), isCustom);
            which.addView(defChip);
            which.addView(Ui.hspacer(this, 8));
            which.addView(cusChip);
            more.addView(which);
            more.addView(customBox);

            defChip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    CloudCard.setTarget(CloudCardActivity.this, defOwner, defRepo);
                    ownerField.setText(defOwner);
                    repoField.setText(defRepo);
                    customBox.setVisibility(View.GONE);
                    paintChip(defChip, true);
                    paintChip(cusChip, false);
                }
            });
            cusChip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    customBox.setVisibility(View.VISIBLE);
                    paintChip(defChip, false);
                    paintChip(cusChip, true);
                }
            });

            more.addView(Ui.spacer(this, 10));
            final EditText relayField = input(CloudCard.relay(this),
                    tr("中转地址（已内置，不动即可）", "中轉位址（已內建，不動即可）",
                            "Relay URL (built in, leave it alone)"));
            relayField.setSingleLine(true);
            relayField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
            more.addView(relayField, wrapLp(this));

            final EditText relayBackup = input(CloudCard.relayExtra(this),
                    tr("备用中转地址（每行一个，可留空）", "備用中轉位址（每行一個，可留空）",
                            "Backup relays, one per line (optional)"));
            relayBackup.setSingleLine(false);
            relayBackup.setMinLines(2);
            relayBackup.setGravity(Gravity.TOP | Gravity.START);
            relayBackup.setHorizontallyScrolling(false);
            relayBackup.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
            relayBackup.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_NONE);
            more.addView(relayBackup, wrapLp(this));

            final EditText mirrorField = input(CloudCard.mirrorExtra(this),
                    tr("读取加速地址（每行一个，可留空；会自动挑能用的）",
                            "讀取加速位址（每行一個，可留空；會自動挑能用的）",
                            "Read mirrors, one per line (optional, picked automatically)"));
            mirrorField.setSingleLine(false);
            mirrorField.setMinLines(2);
            mirrorField.setGravity(Gravity.TOP | Gravity.START);
            mirrorField.setHorizontallyScrolling(false);
            mirrorField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
            mirrorField.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_NONE);
            more.addView(mirrorField, wrapLp(this));

            final EditText mqField = input(CloudCard.mqServers(this),
                    tr("云端服务器（每行一个 host:端口，可留空）",
                            "雲端伺服器（每行一個 host:埠，可留空）",
                            "Cloud servers, host:port per line (optional)"));
            mqField.setSingleLine(false);
            mqField.setMinLines(2);
            mqField.setGravity(Gravity.TOP | Gravity.START);
            mqField.setHorizontallyScrolling(false);
            mqField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
            mqField.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_NONE);
            more.addView(mqField, wrapLp(this));

            TextView makeToken = pill(tr("去生成 token", "去產生 token", "Get a token"), false);
            makeToken.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    try {
                        startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,
                                android.net.Uri.parse("https://github.com/settings/tokens/new"
                                        + "?scopes=repo&description=FurryGameHub%20card")));
                    } catch (Throwable t) {
                        Toast.makeText(CloudCardActivity.this, "github.com/settings/tokens",
                                Toast.LENGTH_LONG).show();
                    }
                }
            });
            LinearLayout tokenHelp = Ui.row(this);
            tokenHelp.setGravity(Gravity.CENTER_VERTICAL);
            tokenHelp.setPadding(0, Ui.dp(this, 10), 0, 0);
            tokenHelp.addView(makeToken);
            more.addView(tokenHelp);

            TextView help = Ui.tv(this,
                    tr("token 在 github.com/settings/tokens 生成：classic token 勾选 repo；"
                                    + "fine-grained 则选 fgh-cards 仓库并把 Contents 设为 Read and write。",
                            "token 在 github.com/settings/tokens 產生：classic token 勾選 repo；"
                                    + "fine-grained 則選 fgh-cards 倉庫並把 Contents 設為 Read and write。",
                            "Create it at github.com/settings/tokens: classic needs repo scope; fine-grained must "
                                    + "pick the fgh-cards repo with Contents: Read and write."),
                    11, p.textSub);
            help.setPadding(0, Ui.dp(this, 8), 0, 0);
            if (glass) GlassPages.legible(this, p, help);
            more.addView(help);

            final TextView moreToggle = Ui.tv(this,
                    tr("更多设置：仓库 · 中转 · 加速线路 · 云端  ▾",
                            "更多設定：倉庫 · 中轉 · 加速線路 · 雲端  ▾",
                            "More: repo · relay · mirrors · cloud  ▾"), 12, p.textSub, true);
            moreToggle.setPadding(0, Ui.dp(this, 14), 0, Ui.dp(this, 2));
            if (glass) GlassPages.legible(this, p, moreToggle);
            moreToggle.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    boolean show = more.getVisibility() != View.VISIBLE;
                    more.setVisibility(show ? View.VISIBLE : View.GONE);
                    moreToggle.setText(show
                            ? tr("收起设置  ▴", "收合設定  ▴", "Hide settings  ▴")
                            : tr("更多设置：仓库 · 中转 · 加速线路 · 云端  ▾",
                            "更多設定：倉庫 · 中轉 · 加速線路 · 雲端  ▾",
                            "More: repo · relay · mirrors · cloud  ▾"));
                }
            });
            mine.addView(moreToggle);
            mine.addView(more);

            /* 按钮排在云行下面、工具行上面（这里的字段都是后面才声明的，所以先建后插） */
            TextView save = pill(tr("保存", "儲存", "Save"), false);
            save.setOnClickListener(Ui.onceTap(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    saveAll(relayField, relayBackup, mirrorField, mqField, ownerField, repoField, token,
                            gtOwnerField, gtRepoField, gtTokenField);
                    Toast.makeText(CloudCardActivity.this, tr("已保存", "已儲存", "Saved"),
                            Toast.LENGTH_SHORT).show();
                }
            }));
            actions.addView(save);
            actions.addView(Ui.hspacer(this, 8));

            final TextView check = pill(tr("验证 token", "驗證 token", "Test token"), false);
            check.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    final String t = token.getText() == null ? "" : token.getText().toString().trim();
                    CloudCard.setToken(CloudCardActivity.this, t);
                    setStatus(status, tr("正在验证…", "正在驗證…", "Checking…"));
                    new Thread(new Runnable() {
                        @Override public void run() {
                            final String r = CloudCard.verify(t);
                            runOnUiThread(new Runnable() {
                                @Override public void run() { setStatus(status, r); }
                            });
                        }
                    }).start();
                }
            });
            actions.addView(check);
            mine.addView(actions, mine.indexOfChild(toolsRow));

            push.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    saveAll(relayField, relayBackup, mirrorField, mqField, ownerField, repoField, token,
                            gtOwnerField, gtRepoField, gtTokenField);
                    push.setEnabled(false);
                    push.setText(tr("发布中…", "發布中…", "Publishing…"));
                    setStatus(status, tr("正在上传…（最多约 40 秒）", "正在上傳…（最多約 40 秒）",
                            "Uploading… (up to ~40s)"));
                    CloudCard.publish(CloudCardActivity.this, new CloudCard.Progress() {
                        @Override public void step(final String label, final int done, final int total) {
                            runOnUiThread(new Runnable() {
                                @Override public void run() {
                                    push.setText(done + "/" + total);
                                    /* 卡在这里的时候得让人看见在等哪一段，
                                       不然「正在发布」转半分钟跟死机没区别 */
                                    String what = "relay".equals(label)
                                            ? tr("GitHub 那一路", "GitHub 那一路", "GitHub path")
                                            : ("云端".equals(label) ? tr("云端", "雲端", "Cloud") : label);
                                    setStatus(status, tr("正在发布：", "正在發布：", "Publishing: ")
                                            + what + " …");
                                }
                            });
                        }
                    }, new CloudCard.Done() {
                        @Override public void ok(final String msg) {
                            runOnUiThread(new Runnable() {
                                @Override public void run() {
                                    push.setEnabled(true);
                                    push.setText(tr("立即发布", "立即發布", "Publish now"));
                                    setStatus(status, msg);
                                    String auto = CloudCard.autoState(CloudCardActivity.this);
                                    autoView.setText(auto);
                                    autoView.setVisibility(auto.length() == 0 ? View.GONE : View.VISIBLE);
                                }
                            });
                        }
                        @Override public void fail(final String msg) {
                            runOnUiThread(new Runnable() {
                                @Override public void run() {
                                    push.setEnabled(true);
                                    push.setText(tr("立即发布", "立即發布", "Publish now"));
                                    setStatus(status, msg);
                                    String auto = CloudCard.autoState(CloudCardActivity.this);
                                    autoView.setText(auto);
                                    autoView.setVisibility(auto.length() == 0 ? View.GONE : View.VISIBLE);
                                }
                            });
                        }
                    });
                }
            });

            if (CloudCard.hasPending(this)) {
                setStatus(status, tr("上次的发布没发出去，正在自动补发…", "上次的發布沒發出去，正在自動補發…",
                        "The last publish did not go through, retrying now…"));
                CloudCard.retryPending(this, new CloudCard.Done() {
                    @Override public void ok(final String msg) {
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                setStatus(status, msg);
                                refreshStateRows();
                            }
                        });
                    }
                    @Override public void fail(final String msg) {
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                setStatus(status, msg);
                                refreshStateRows();
                            }
                        });
                    }
                });
            }
            col.addView(mine);

            col.addView(Ui.spacer(this, 10));
            col.addView(publicBlock(status));
        }
        col.addView(Ui.spacer(this, 14));
        resultBox = Ui.col(this);
        col.addView(resultBox);

        root.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (glass) GlassPageCapture.attach(scroll);
        if (viewId != null) {
            loadCard(viewId);
        } else {
            /* 自己的云名片页也铺自己那张头图，跟个人页一致 */
            fillHero(null);
        }
        return root;
    }

    // ------------------------------------------------------------------ 读名片

    /** 三条通道（Gitee / 云端 / GitHub）各读各的：同一个 ID 只显示一个人，有分歧就在顶部切。 */
    private void loadCard(final String id) {
        resultBox.removeAllViews();
        resultBox.addView(Spin.row(this, p, tr("正在下载名片…", "正在下載名片…", "Downloading card…"),
                13, Spin.colorOf(this, p)));
        CloudCard.loadThree(this, id, new CloudCard.All3() {
            @Override public void ok(final JSONObject mq, final JSONObject gt, final JSONObject gh,
                                    final String mqErr) {
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        mqCard = mq;
                        gtCard = gt;
                        ghCard = gh;
                        CloudCard.noteRepo(CloudCardActivity.this, mq);
                        if (mq == null && gt == null && gh == null) {
                            /* 三条通道都没有：先看本机有没有打开过这张名片的副本。
                               有就照常显示，但顶上写明「离线副本 · 年月日时分」，不能装作是新的。 */
                            card = CardCache.get(CloudCardActivity.this, id);
                            if (card != null) {
                                fromCache = true;
                                goneFromCloud = true;
                                cacheAt = card.optLong("__cached_at", 0);
                                tab = firstTab(card);
                                page = 0;
                                renderCard();
                                return;
                            }
                            /* 三条通道都没有、本机也没副本：这个人确实已经不在了。
                               顺手把本机目录里那条摘掉，回列表就不会再看到一个点开是空的条目。 */
                            CloudCard.hideUser(CloudCardActivity.this, id);
                            resultBox.removeAllViews();
                            resultBox.addView(Ui.tv(CloudCardActivity.this,
                                    tr("没有这个 ID 的名片，本机也没有它的离线副本；可能对方已经注销或撤回，列表里的这一条也已经移掉了",
                                            "沒有這個 ID 的名片，本機也沒有它的離線副本；可能對方已經註銷或撤回，列表裡的這一條也已經移掉了",
                                            "No card for this ID and no offline copy; the account may be gone or withdrawn, and the entry has been removed from the list"),
                                    13, p.textSub));
                            return;
                        }
                        card = pickSource();
                        fromCache = false;
                        goneFromCloud = false;
                        cacheAt = 0;
                        /* 每次成功取到就覆盖本机副本：只留最近一版，过期由 CardCache 自己清 */
                        CardCache.put(CloudCardActivity.this, id, card);
                        tab = firstTab(card);
                        page = 0;
                        renderCard();
                    }
                });
            }
        });
    }

    /** 状态文字 → 转圈的对应表：状态栏可能被别的类方法拿到，靠表找自己的圈。 */
    private static final java.util.WeakHashMap<TextView, Spin> STATUS_SPINS =
            new java.util.WeakHashMap<TextView, Spin>();

    /** 写状态文字，同时按「是不是在等」开关转圈。 */
    private void setStatus(TextView t, CharSequence text) {
        if (t == null) return;
        t.setText(text);
        Spin spin = STATUS_SPINS.get(t);
        if (spin == null) return;
        spin.setVisibility(isBusy(text) ? View.VISIBLE : View.GONE);
    }

    private static boolean isBusy(CharSequence t) {
        if (t == null) return false;
        String s = t.toString();
        return s.contains("正在") || s.contains("正在") || s.contains("Uploading") || s.contains("Checking")
                || s.contains("Retrying") || s.contains("Resending") || s.contains("Connecting")
                || s.contains("Resending");
    }

    /** 有几条用几条，时间最新的那份当默认。 */
    /**
     * 公开设置：四栏各自一个开关（默认关）、浏览记录的公开粒度、单栏重传、分享与云端体检。
     * 这块放在云名片页可见区域，取代以前藏在个人页里的开关。
     */
    private LinearLayout publicBlock(final TextView status) {
        LinearLayout box = cardBox();
        TextView title = Ui.tv(this, tr("公开哪几栏", "公開哪幾欄", "What to publish"), 13.5f, p.text, true);
        box.addView(title);
        TextView hint = Ui.tv(this, tr("默认都不公开，你自己一项项打开。浏览记录里是网址，想清楚再开。",
                        "預設都不公開，你自己一項項打開。流覽記錄裡是網址，想清楚再開。",
                        "All off by default. History carries URLs, so turn it on deliberately."),
                11, p.textSub);
        hint.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 6));
        if (glass) GlassPages.legible(this, p, hint);
        box.addView(hint);

        final TextView countsView = Ui.tv(this, countsText(), 11.5f, p.textSub);
        countsView.setPadding(0, 0, 0, Ui.dp(this, 6));
        if (glass) GlassPages.legible(this, p, countsView);
        box.addView(countsView);

        final String[] keys = new String[]{"rec", "fav", "web", "history"};
        for (int k = 0; k < keys.length; k++) {
            final String key = keys[k];
            if (k > 0) box.addView(divider());
            LinearLayout row = Ui.row(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, Ui.dp(this, 9), 0, Ui.dp(this, 9));
            LinearLayout left = Ui.col(this);
            TextView name = Ui.tv(this, CloudCard.keyName(key), 13, p.text, true);
            final TextView sub = Ui.tv(this, pubSub(key), 11, p.textSub);
            sub.setPadding(0, Ui.dp(this, 2), 0, 0);
            if (glass) {
                GlassPages.legible(this, p, name);
                GlassPages.legible(this, p, sub);
            }
            left.addView(name);
            left.addView(sub);
            row.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            final TextView sw = pill(pubOn(key) ? tr("公开中", "公開中", "On") : tr("不公开", "不公開", "Off"),
                    pubOn(key));
            sw.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    boolean next = !pubOn(key);
                    ProfileStore.setPub(CloudCardActivity.this, key, next);
                    sw.setText(next ? tr("公开中", "公開中", "On") : tr("不公开", "不公開", "Off"));
                    sw.setBackground(paintChip(next));
                    sw.setTextColor(next ? (p.dark ? 0xFF0B1F19 : 0xFFFFFFFF) : p.text);
                    sub.setText(pubSub(key));
                    countsView.setText(countsText());
                    syncSection(key, next, status);
                }
            });
            row.addView(sw);
            box.addView(row);

            if ("history".equals(key)) {
                LinearLayout modes = Ui.row(this);
                modes.setGravity(Gravity.CENTER_VERTICAL);
                modes.setPadding(0, 0, 0, Ui.dp(this, 9));
                final TextView[] chips = new TextView[4];
                for (int i = 0; i < 4; i++) {
                    final int m = i;
                    TextView c = pill(CloudCard.hisModeName(i), CloudCard.hisMode(this) == i);
                    c.setTextSize(11);
                    c.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            CloudCard.setHisMode(CloudCardActivity.this, m);
                            for (int j = 0; j < 4; j++) {
                                boolean on = j == m;
                                chips[j].setBackground(paintChip(on));
                                chips[j].setTextColor(on ? (p.dark ? 0xFF0B1F19 : 0xFFFFFFFF) : p.text);
                            }
                            sub.setText(pubSub("history"));
                            countsView.setText(countsText());
                            if (pubOn("history")) syncSection("history", true, status);
                        }
                    });
                    chips[i] = c;
                    modes.addView(c);
                    if (i < 3) modes.addView(Ui.hspacer(this, 6));
                }
                box.addView(modes);
            }
        }

        TextView foot = Ui.tv(this, tr("打开或关掉一栏会立刻同步到云端（要已注册，且填了 token 或中转）；单栏重传在「分享与云端工具」里。",
                        "打開或關掉一欄會立刻同步到雲端（要已註冊，且填了 token 或中轉）；單欄重傳在「分享與雲端工具」裡。",
                        "Toggling a section syncs to the cloud right away (needs a registered account plus a token or relay); manual resend lives in Share & cloud tools."), 10.5f, p.textSub);
        foot.setPadding(0, Ui.dp(this, 8), 0, 0);
        if (glass) GlassPages.legible(this, p, foot);
        box.addView(foot);
        return box;
    }

    /**
     * 开关一改就同步：打开就把这一栏传上去，关掉就把云端那一栏清空。
     * 没注册、没 token 也没中转时什么都不发，只在本机记着。
     */
    private void syncSection(final String key, final boolean on, final TextView status) {
        boolean can = Account.registered(this)
                && (!CloudCard.BACKEND_GITHUB.equals(CloudCard.backend(this))
                || CloudCard.relay(this).length() > 0 || CloudCard.token(this).length() > 0);
        if (!can) {
            setStatus(status, tr("已记在本机；注册并填好 token 或中转后才会同步到云端。",
                    "已記在本機；註冊並填好 token 或中轉後才會同步到雲端。",
                    "Kept locally; it syncs once you are registered with a token or relay."));
            return;
        }
        setStatus(status, on
                ? tr("正在把「", "正在把「", "Uploading ") + CloudCard.keyName(key)
                + tr("」这一栏传上去…", "」這一欄傳上去…", " now…")
                : tr("已关闭，正在清空云端这一栏…", "已關閉，正在清空雲端這一欄…",
                "Off — clearing this section in the cloud…"));
        CloudCard.publishSection(this, key, new CloudCard.Done() {
            @Override public void ok(final String msg) {
                runOnUiThread(new Runnable() {
                    @Override public void run() { setStatus(status, msg); }
                });
            }
            @Override public void fail(final String msg) {
                runOnUiThread(new Runnable() {
                    @Override public void run() { setStatus(status, msg + "\n" + CloudCard.advice(msg)); }
                });
            }
        });
    }

    private String countsText() {
        return tr("本机这四栏：", "本機這四欄：", "On this device: ") + CloudCard.counts(this);
    }

    /** 名片深链：别的设备扫一下或在浏览器里点一下就能直接打开这张名片。 */
    public static String deepLink(String id) {
        return "furrygamehub://card/" + (id == null ? "" : id);
    }

    /**
     * 名片二维码独立页：大图 + 保存 + 分享图片 + 复制深链。
     * 以前二维码挤在「分享与云端工具」里只有一小块，也没法保存，线下交换时不好用。
     */
    private void openCardQr(final String id, String name) {
        final String link = deepLink(id);
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, tr("名片二维码", "名片二維碼", "Card QR")));
        body.addView(Sheet.note(this, p, tr("对方用相机扫一下就直接跳进这张名片，不用手输 ID。",
                "對方用相機掃一下就直接跳進這張名片，不用手輸 ID。",
                "Scanning it opens this card directly, no ID typing.")));

        int px = Math.min(Ui.dp(this, 240), Math.max(Ui.dp(this, 160),
                (int) (getResources().getDisplayMetrics().widthPixels * 0.46f)));
        final Bitmap bmp = QrCode.make(link, px);
        if (bmp != null) {
            ImageView iv = new ImageView(this);
            iv.setImageBitmap(bmp);
            iv.setAdjustViewBounds(true);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            iv.setBackgroundColor(0xFFFFFFFF);
            int qp = Ui.dp(this, 8);
            iv.setPadding(qp, qp, qp, qp);
            LinearLayout wrap = new LinearLayout(this);
            wrap.setGravity(Gravity.CENTER);
            wrap.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 4));
            wrap.addView(iv, new LinearLayout.LayoutParams(px, px));
            body.addView(wrap);
        } else {
            body.addView(Sheet.note(this, p, tr("这张二维码没能生成，可以直接复制下面的深链。",
                    "這張二維碼沒能生成，可以直接複製下面的深鏈。",
                    "Could not draw the QR; copy the link below instead.")));
        }

        TextView who = Ui.tv(this, (name == null || name.length() == 0 ? id : name + " · " + id),
                13, p.text, true);
        who.setGravity(Gravity.CENTER);
        body.addView(who);
        TextView ln = Ui.tv(this, link, 11, p.textSub);
        ln.setGravity(Gravity.CENTER);
        ln.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 8));
        body.addView(ln);

        FlowLayout row = new FlowLayout(this, Ui.dp(this, 8), Ui.dp(this, 8));
        row.setPadding(0, Ui.dp(this, 6), 0, 0);
        TextView save = pill(tr("保存图片", "儲存圖片", "Save image"), true);
        TextView share = pill(tr("分享图片", "分享圖片", "Share image"), false);
        TextView copyLink = pill(tr("复制深链", "複製深鏈", "Copy link"), false);
        row.addView(save);
        row.addView(share);
        row.addView(copyLink);
        body.addView(row);

        final TextView out = Ui.tv(this, "", 11, p.textSub);
        out.setPadding(0, Ui.dp(this, 8), 0, 0);
        body.addView(out);

        save.setOnClickListener(Ui.onceTap(new View.OnClickListener() {
            @Override public void onClick(View v) {
                java.io.File f = saveQrPng(id, link);
                if (f == null) {
                    out.setText(tr("保存失败：这台手机的存储暂时不可写。", "儲存失敗：這台手機的儲存暫時不可寫。",
                            "Save failed: storage is not writable right now."));
                    return;
                }
                out.setText(tr("已保存：" + f.getAbsolutePath(), "已儲存：" + f.getAbsolutePath(),
                        "Saved to " + f.getAbsolutePath()));
            }
        }));
        share.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                java.io.File f = saveQrPng(id, link);
                if (f == null) {
                    out.setText(tr("分享失败：图片没能写入缓存。", "分享失敗：圖片沒能寫入快取。",
                            "Share failed: could not write the image."));
                    return;
                }
                try {
                    android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_SEND);
                    i.setType("image/png");
                    android.net.Uri u = ExportProvider.uriFor(CloudCardActivity.this, f);
                    i.putExtra(android.content.Intent.EXTRA_STREAM, u);
                    i.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    i.putExtra(android.content.Intent.EXTRA_TEXT, link);
                    startActivity(android.content.Intent.createChooser(i,
                            tr("分享名片二维码", "分享名片二維碼", "Share card QR")));
                } catch (Throwable t) {
                    out.setText(tr("这台手机没有能接收图片的应用。", "這台手機沒有能接收圖片的應用。",
                            "No app on this phone accepts images."));
                }
            }
        });
        copyLink.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                copy(link);
            }
        });

        LinearLayout close = Sheet.row(this, p, tr("关闭", "關閉", "Close"), null, p.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Sheet.dismissTop(CloudCardActivity.this); }
        });
        body.addView(close);
        Sheet.show(this, p, body);
    }

    /** 把二维码画成白底 PNG 放进缓存目录，交给 ExportProvider 分享；失败返回 null。 */
    private java.io.File saveQrPng(String id, String link) {
        try {
            int px = 720;
            Bitmap qr = QrCode.make(link, px);
            if (qr == null) return null;
            int margin = 48;
            Bitmap out = Bitmap.createBitmap(px + margin * 2, px + margin * 2, Bitmap.Config.ARGB_8888);
            Canvas cv = new Canvas(out);
            cv.drawColor(0xFFFFFFFF);
            cv.drawBitmap(qr, margin, margin, null);
            java.io.File dir = new java.io.File(getCacheDir(), "link-export");
            if (!dir.exists()) dir.mkdirs();
            String safe = ProfileStore.clean(id, 32).replace(" ", "");
            if (safe.length() == 0) safe = "card";
            java.io.File f = new java.io.File(dir, "fgh-card-" + safe + ".png");
            java.io.FileOutputStream fo = new java.io.FileOutputStream(f);
            out.compress(Bitmap.CompressFormat.PNG, 100, fo);
            fo.flush();
            fo.close();
            return f;
        } catch (Throwable t) {
            return null;
        }
    }

    /** 分享与云端工具：二维码、分享名片、单栏重传、测服务器，全在这一个弹层里。 */
    private void openTools(final TextView status) {
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, tr("分享与云端工具", "分享與雲端工具", "Share & cloud tools")));
        body.addView(Sheet.note(this, p, tr("二维码和这些按钮以前混在名片页上，看着乱，现在收在这里。",
                "二維碼和這些按鈕以前混在名片頁上，看著亂，現在收在這裡。",
                "The QR code and these buttons used to crowd the card page; they live here now.")));

        /* 二维码：按屏宽自适应，小屏收到 132dp、大屏最多 168dp */
        try {
            int qrPx = Math.min(Ui.dp(this, 168),
                    Math.max(Ui.dp(this, 108), (int) (getResources().getDisplayMetrics().widthPixels * 0.30f)));
            Bitmap qr = QrCode.make(deepLink(ProfileStore.id(this)), qrPx);
            if (qr != null) {
                LinearLayout qrRow = Ui.row(this);
                qrRow.setGravity(Gravity.CENTER_VERTICAL);
                qrRow.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 6));
                ImageView iv = new ImageView(this);
                iv.setImageBitmap(qr);
                iv.setBackgroundColor(0xFFFFFFFF);
                int qp = Ui.dp(this, 6);
                iv.setPadding(qp, qp, qp, qp);
                qrRow.addView(iv, new LinearLayout.LayoutParams(Ui.dp(this, 132), Ui.dp(this, 132)));
                LinearLayout tx = Ui.col(this);
                tx.setPadding(Ui.dp(this, 12), 0, 0, 0);
                TextView h1 = Ui.tv(this, tr("扫码打开这张名片", "掃碼打開這張名片", "Scan to open"), 13, p.text);
                h1.setTypeface(null, android.graphics.Typeface.BOLD);
                TextView h2 = Ui.tv(this, tr("对方用相机扫一下，就能拿到你的 ID 和地址；也可以点「分享名片」发给朋友。",
                        "對方用相機掃一下，就能拿到你的 ID 和位址；也可以點「分享名片」發給朋友。",
                        "They scan it and get your ID and address. Or use Share."), 11, p.textSub);
                h2.setPadding(0, Ui.dp(this, 4), 0, 0);
                tx.addView(h1);
                tx.addView(h2);
                qrRow.addView(tx, new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                body.addView(qrRow);
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCardActivity"); }

        body.addView(divider());

        /* 小二维码只够扫；要发给别人或印出来，用独立那一页（大图、保存、分享、复制深链） */
        LinearLayout qrMoreRow = Ui.row(this);
        qrMoreRow.setPadding(0, Ui.dp(this, 2), 0, 0);
        TextView qrMore = pill(tr("二维码大图 · 保存 · 分享图片", "二維碼大圖 · 儲存 · 分享圖片",
                "Large QR · save · share"), false);
        qrMore.setTextSize(11.5f);
        qrMore.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                openCardQr(ProfileStore.id(CloudCardActivity.this), ProfileStore.name(CloudCardActivity.this));
            }
        });
        qrMoreRow.addView(qrMore);
        body.addView(qrMoreRow);

        FlowLayout row1 = new FlowLayout(this, Ui.dp(this, 8), Ui.dp(this, 8));
        row1.setPadding(0, Ui.dp(this, 10), 0, 0);
        TextView share = pill(tr("分享名片", "分享名片", "Share card"), true);
        share.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_SEND);
                    i.setType("text/plain");
                    i.putExtra(android.content.Intent.EXTRA_TEXT, CloudCard.shareText(CloudCardActivity.this));
                    startActivity(android.content.Intent.createChooser(i,
                            tr("分享名片", "分享名片", "Share card")));
                } catch (Throwable t) {
                    Toast.makeText(CloudCardActivity.this, CloudCard.shareText(CloudCardActivity.this),
                            Toast.LENGTH_LONG).show();
                }
            }
        });
        row1.addView(share);
        body.addView(row1);

        TextView resendLabel = Ui.tv(this, tr("单栏重传", "單欄重傳", "Resend one section"), 12.5f, p.textSub, true);
        resendLabel.setPadding(0, Ui.dp(this, 14), 0, Ui.dp(this, 6));
        body.addView(resendLabel);
        FlowLayout resend = new FlowLayout(this, Ui.dp(this, 8), Ui.dp(this, 8));
        final String[] keys = new String[]{"rec", "fav", "web", "history"};
        for (String key : keys) {
            final String k = key;
            TextView b = pill(CloudCard.keyName(k), false);
            b.setTextSize(11.5f);
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    setStatus(status, tr("正在重传 ", "正在重傳 ", "Resending ") + CloudCard.keyName(k) + "…");
                    CloudCard.publishSection(CloudCardActivity.this, k, new CloudCard.Done() {
                        @Override public void ok(final String msg) {
                            runOnUiThread(new Runnable() {
                                @Override public void run() { setStatus(status, msg); }
                            });
                        }
                        @Override public void fail(final String msg) {
                            runOnUiThread(new Runnable() {
                                @Override public void run() {
                                    setStatus(status, msg + "\n" + CloudCard.advice(msg));
                                }
                            });
                        }
                    });
                }
            });
            resend.addView(b);
        }
        body.addView(resend);

        body.addView(divider());
        final TextView probe = pill(tr("测云端服务器", "測雲端伺服器", "Test cloud servers"), false);
        LinearLayout probeRow = Ui.row(this);
        probeRow.setPadding(0, Ui.dp(this, 12), 0, 0);
        probeRow.addView(probe);
        body.addView(probeRow);

        final TextView probeOut = Ui.tv(this, "", 11, p.textSub);
        probeOut.setPadding(0, Ui.dp(this, 8), 0, 0);
        if (glass) GlassPages.legible(this, p, probeOut);
        body.addView(probeOut);
        probe.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                probe.setEnabled(false);
                probeOut.setText(tr("正在逐个连接…", "正在逐個連接…", "Connecting…"));
                final StringBuilder sb = new StringBuilder();
                CloudCard.probeServers(CloudCardActivity.this, new CloudCard.Probe() {
                    @Override public void line(final String server, final boolean ok, final String note) {
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                sb.append(ok ? "✓ " : "✗ ").append(server).append("　").append(note).append("\n");
                                probeOut.setText(sb.toString());
                            }
                        });
                    }
                    @Override public void done() {
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                probe.setEnabled(true);
                                refreshCloudLine();
                            }
                        });
                    }
                });
            }
        });
        Sheet.show(this, p, body);
    }


    private boolean pubOn(String key) {
        return ProfileStore.pub(this, key);
    }

    /** 每栏下面那行小字：开关状态 + 实际会发多少条 + 截断提示。 */
    private String pubSub(String key) {
        int n = 0;
        try {
            n = CloudCard.buildSection(this, key).optInt("n", 0);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCardActivity"); }
        if (!pubOn(key)) return tr("不公开（本机 ", "不公開（本機 ", "Off · local ") + n + tr(" 条，不会上传）", " 條，不會上傳）", " items, not uploaded)");
        String s = tr("公开 ", "公開 ", "Publishing ") + n + tr(" 条", " 條", "");
        try {
            JSONArray arr = CloudCard.buildSection(this, key).optJSONArray("list");
            if (arr != null && arr.length() > 0) {
                JSONObject o = arr.optJSONObject(0);
                String first = o == null ? "" : o.optString("t", "");
                if (first.length() > 0) s += tr(" · 例：", " · 例：", " · e.g. ") + first;
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCardActivity"); }
        if ("history".equals(key)) s += " · " + CloudCard.hisModeName(CloudCard.hisMode(this));
        if (n >= 500) s += tr(" · 只公开最近 500 条", " · 只公開最近 500 條", " · newest 500 only");
        return s;
    }

    private GradientDrawable paintChip(boolean on) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(Ui.dp(this, 18));
        g.setColor(on ? p.primary : (p.dark ? 0x22FFFFFF : 0x14000000));
        return g;
    }

    private JSONObject pickSource() {
        /* 三条都在就取更新时间最新的那份；只有一条就用那一条。
           优先级只在「时间完全一样」时才起作用：Gitee → 云端 → GitHub。 */
        JSONObject best = null;
        String key = "";
        long bestAt = Long.MIN_VALUE;
        String[] order = new String[]{"gt", "mq", "gh"};
        for (int i = 0; i < order.length; i++) {
            JSONObject o = cardOf(order[i]);
            if (o == null) continue;
            long at = o.optLong("at", 0);
            if (best == null || at > bestAt) {
                best = o;
                key = order[i];
                bestAt = at;
            }
        }
        src = key.length() == 0 ? "gh" : key;
        return best;
    }

    private JSONObject cardOf(String key) {
        if ("gt".equals(key)) return gtCard;
        if ("mq".equals(key)) return mqCard;
        return ghCard;
    }

    /** 顶部来源条：两条以上通道都有才出现，点一下就换过来看。 */
    private void sourceBar() {
        int have = (gtCard == null ? 0 : 1) + (mqCard == null ? 0 : 1) + (ghCard == null ? 0 : 1);
        if (have < 2) return;
        LinearLayout bar = Ui.row(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(0, 0, Ui.dp(this, 6), Ui.dp(this, 10));
        /* 两边的更新时间都写全（年月日时分），不然跨天分不出哪份更新 */
        boolean first = true;
        if (gtCard != null) {
            bar.addView(srcChip("Gitee " + com.clearblue.furrygamehub.data.When.stamp(
                    gtCard.optLong("at", 0)), "gt"));
            first = false;
        }
        if (mqCard != null) {
            if (!first) bar.addView(Ui.hspacer(this, 8));
            bar.addView(srcChip(tr("云端 ", "雲端 ", "Cloud ")
                    + com.clearblue.furrygamehub.data.When.stamp(mqCard.optLong("at", 0)), "mq"));
            first = false;
        }
        if (ghCard != null) {
            if (!first) bar.addView(Ui.hspacer(this, 8));
            bar.addView(srcChip("GitHub "
                    + com.clearblue.furrygamehub.data.When.stamp(ghCard.optLong("at", 0)), "gh"));
            first = false;
        }
        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        hs.setOverScrollMode(View.OVER_SCROLL_NEVER);
        hs.addView(bar);
        resultBox.addView(hs);

        TextView note = Ui.tv(this, tr("这个 ID 在两条以上通道都有发布，标签上是各自最后一次发布的年月日时分，点一下切换看哪一份。",
                        "這個 ID 在兩條以上通道都有發布，標籤上是各自最後一次發布的年月日時分，點一下切換看哪一份。",
                        "This ID appears on more than one channel; each chip shows its last publish time (date included). Tap to switch."),
                11, p.textSub);
        note.setPadding(0, 0, 0, Ui.dp(this, 10));
        if (glass) GlassPages.legible(this, p, note);
        resultBox.addView(note);
    }

    /**
     * 离线副本提示条：只有「这份是从本机快照读出来的」才出现。
     * 时间必须带年月日，并且给一个立刻重连的按钮，不能让人以为新数据就是这样。
     */
    private void cacheBar() {
        if (!fromCache) return;
        LinearLayout box = Ui.col(this);
        box.setBackground(Ui.panelBg(this, p, 12));
        int pad = Ui.dp(this, 11);
        box.setPadding(pad, pad, pad, pad);

        TextView t = Ui.tv(this, tr("离线副本 · " + com.clearblue.furrygamehub.data.When.stamp(cacheAt),
                        "離線副本 · " + com.clearblue.furrygamehub.data.When.stamp(cacheAt),
                        "Offline copy · " + com.clearblue.furrygamehub.data.When.stamp(cacheAt)),
                12.5f, p.text, true);
        if (glass) GlassPages.legible(this, p, t);
        box.addView(t);

        TextView s = Ui.tv(this, goneFromCloud
                        ? tr("云端已经没有这份名片了（对方注销或撤回），下面是本机留着的最后一份；头像与称号按当时的算。",
                        "雲端已經沒有這份名片了（對方註銷或撤回），下面是本機留著的最後一份；頭像與稱號按當時的算。",
                        "The card is gone from the cloud (withdrawn or deleted); the copy below is what this phone kept. Avatar and titles are as of then.")
                        : tr("这次三条通道都没取到，先显示这台手机上上次打开时的内容；称号和简介可能已经变了。",
                        "這次三條通道都沒取到，先顯示這台手機上上次打開時的內容；稱號和簡介可能已經變了。",
                        "None of the three channels answered this time; showing what this phone saw last time. Titles or bio may have changed."),
                11, p.textSub);
        s.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 8));
        if (glass) GlassPages.legible(this, p, s);
        box.addView(s);

        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        final TextView again = pill(tr("重新连接", "重新連接", "Reconnect"), true);
        again.setTextSize(11.5f);
        row.addView(again);
        row.addView(Ui.hspacer(this, 8));
        TextView copyId = pill(tr("复制 ID", "複製 ID", "Copy ID"), false);
        copyId.setTextSize(11.5f);
        final String id = card == null ? "" : card.optString("id", "");
        copyId.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                copy(id);
            }
        });
        row.addView(copyId);
        box.addView(row);

        again.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (again.getText().toString().indexOf("…") >= 0) return;
                again.setEnabled(false);
                again.setText(tr("正在重连…", "正在重連…", "Reconnecting…"));
                loadCard(viewId == null ? ProfileStore.id(CloudCardActivity.this) : viewId);
            }
        });
        resultBox.addView(box);
    }

    private TextView srcChip(String text, final String key) {        boolean on = key.equals(src);
        TextView t = Ui.tv(this, text, 12.5f,
                on ? (p.dark ? 0xFF0B1F19 : 0xFFFFFFFF) : p.text, on);
        t.setPadding(Ui.dp(this, 14), Ui.dp(this, 7), Ui.dp(this, 14), Ui.dp(this, 7));
        t.setBackground(Ui.bg(this, on ? p.primary : (p.dark ? 0x22FFFFFF : 0x14000000), 18f));
        t.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (key.equals(src)) return;
                src = key;
                card = cardOf(key);
                fromCache = false;
                goneFromCloud = false;
                cacheAt = 0;
                if (card == null) return;
                page = 0;
                renderCard();
            }
        });
        return t;
    }

    // ------------------------------------------------------------------ 名片渲染

    private String firstTab(JSONObject o) {
        java.util.List<String> keys = tabKeys(o);
        return keys.isEmpty() ? "rec" : keys.get(0);
    }

    /**
     * 这份名片到底该显示哪几栏：对方开着哪一栏就显示哪一栏，关着的一律不出现。
     * 没开任何一栏就整块不出现，不是画四个空页签。
     * 老名片里没有 off_ 标记，只能退一步按「有没有内容」判断。
     */
    private java.util.List<String> tabKeys(JSONObject o) {
        java.util.List<String> out = new java.util.ArrayList<String>();
        String[] all = new String[]{"rec", "fav", "web", "history"};
        boolean anyFlag = false;
        for (String k : all) if (o.has("off_" + k)) anyFlag = true;
        for (String k : all) {
            JSONArray a = o.optJSONArray(k);
            int n = a == null ? 0 : a.length();
            if (anyFlag) {
                if (!o.optBoolean("off_" + k, false)) out.add(k);
            } else if (n > 0) {
                out.add(k);
            }
        }
        /* 按自己排的顺序摆：只对「自己看自己」的名片生效，别人名片不乱动别人的排法 */
        if (viewId == null) {
            final java.util.List<String> order = ProfileStore.sectionOrder(this);
            java.util.Collections.sort(out, new java.util.Comparator<String>() {
                @Override public int compare(String x, String y) {
                    int ix = order.indexOf(x), iy = order.indexOf(y);
                    if (ix < 0) ix = 99;
                    if (iy < 0) iy = 99;
                    return ix == iy ? 0 : (ix < iy ? -1 : 1);
                }
            });
        }
        return out;
    }

    /**
     * 「显示精选照片」开关卡片：默认开着（图是自己挑的），关掉后名片与别人看到的都隐藏。
     * 点一下立刻切换并马上重画这张名片。
     */
    /** 分栏顺序：上下挪，挪完立刻重画。 */
    private View orderRow() {
        LinearLayout box = cardBox();
        LinearLayout r = Ui.row(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout txt = Ui.col(this);
        txt.addView(Ui.tv(this, tr("分栏顺序", "分欄順序", "Section order"), 13.5f, p.text, true));
        TextView sub = Ui.tv(this, tr("自己名片上先看到哪一块，用上下箭头调",
                        "自己名片上先看到哪一塊，用上下箭頭調",
                        "Which block comes first on your card; use the arrows"),
                10.5f, p.textSub);
        sub.setPadding(0, Ui.dp(this, 2), 0, 0);
        txt.addView(sub);
        r.addView(txt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r.addView(Ui.tv(this, "›", 18, p.textSub, false));
        r.setClickable(true);
        Ui.glassPress(this, r);
        r.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { orderSheet(); }
        });
        box.addView(r);
        return box;
    }

    private String sectionName(String key) {
        if ("photos".equals(key)) return tr("精选照片", "精選照片", "Highlights");
        return tabLabel(key);
    }

    private void orderSheet() {
        final android.app.Dialog[] hold = new android.app.Dialog[1];
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, tr("分栏顺序", "分欄順序", "Section order")));
        body.addView(Sheet.note(this, p, tr("排在最上面的一块先出现；按住左边的 ≡ 上下拖动可以整块挪位置。",
                        "排在最上面的一塊先出現；按住左邊的 ≡ 上下拖動可以整塊挪位置。",
                        "The top item shows first. Press ≡ and drag up or down to move a section.")));
        final LinearLayout rows = Ui.col(this);
        final Runnable redraw = new Runnable() {
            @Override public void run() {
                rows.removeAllViews();
                java.util.List<String> order = ProfileStore.sectionOrder(CloudCardActivity.this);
                for (int i = 0; i < order.size(); i++) {
                    final String key = order.get(i);
                    LinearLayout row = Ui.row(CloudCardActivity.this);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setPadding(0, Ui.dp(CloudCardActivity.this, 6), 0, Ui.dp(CloudCardActivity.this, 6));
                    TextView idx = Ui.tv(CloudCardActivity.this, (i + 1) + ".", 11.5f, p.textSub);
                    row.addView(idx);
                    row.addView(Ui.hspacer(CloudCardActivity.this, 8));
                    /* 真拖拽：按住左边的 ≡ 上下拖，松手就落到那一格 */
                    final int startIdx = i;
                    final String dragKey = key;
                    TextView grip = Ui.tv(CloudCardActivity.this, "≡", 16f, p.textSub);
                    grip.setPadding(Ui.dp(CloudCardActivity.this, 8), Ui.dp(CloudCardActivity.this, 4),
                            Ui.dp(CloudCardActivity.this, 8), Ui.dp(CloudCardActivity.this, 4));
                    grip.setOnTouchListener(new View.OnTouchListener() {
                        private int target = startIdx;
                        @Override public boolean onTouch(View v, android.view.MotionEvent e) {
                            switch (e.getActionMasked()) {
                                case android.view.MotionEvent.ACTION_DOWN:
                                    target = startIdx;
                                    v.setAlpha(0.5f);
                                    Toast.makeText(CloudCardActivity.this,
                                            tr("拖到想放的位置再松手", "拖到想放的位置再鬆手", "Drag and release"),
                                            Toast.LENGTH_SHORT).show();
                                    return true;
                                case android.view.MotionEvent.ACTION_MOVE: {
                                    int y = Math.round(e.getRawY());
                                    int n = rows.getChildCount();
                                    int idx = n - 1;
                                    for (int k = 0; k < n; k++) {
                                        View ch = rows.getChildAt(k);
                                        int[] xy = new int[2];
                                        ch.getLocationOnScreen(xy);
                                        if (y < xy[1] + ch.getHeight() / 2) { idx = k; break; }
                                    }
                                    target = idx;
                                    return true;
                                }
                                case android.view.MotionEvent.ACTION_UP:
                                case android.view.MotionEvent.ACTION_CANCEL:
                                    v.setAlpha(1f);
                                    if (target != startIdx) {
                                        ProfileStore.moveSectionTo(CloudCardActivity.this, dragKey, target);
                                        run();
                                    }
                                    return true;
                            }
                            return false;
                        }
                    });
                    row.addView(grip);
                    row.addView(Ui.hspacer(CloudCardActivity.this, 4));
                    TextView name = Ui.tv(CloudCardActivity.this, sectionName(key), 13.5f, p.text, i == 0);
                    /* 长按名字：直接指定挪到第几位，不用一路点上下 */
                    name.setLongClickable(true);
                    name.setOnLongClickListener(new View.OnLongClickListener() {
                        @Override public boolean onLongClick(View v) {
                            toSheet(key);
                            return true;
                        }
                    });
                    row.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                    TextView top = pill(tr("顶", "頂", "Top"), i == 0);
                    top.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            ProfileStore.moveSectionToTop(CloudCardActivity.this, key);
                            run();
                        }
                    });
                    row.addView(top);
                    row.addView(Ui.hspacer(CloudCardActivity.this, 6));
                    TextView up = pill("↑", i == 0);
                    up.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            ProfileStore.moveSection(CloudCardActivity.this, key, -1);
                            run();
                        }
                    });
                    row.addView(up);
                    row.addView(Ui.hspacer(CloudCardActivity.this, 6));
                    TextView down = pill("↓", false);
                    down.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            ProfileStore.moveSection(CloudCardActivity.this, key, 1);
                            run();
                        }
                    });
                    row.addView(down);
                    rows.addView(row);
                }
                try { renderCard(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCardActivity"); }
            }
        };
        redraw.run();
        body.addView(rows);
        LinearLayout reset = Sheet.row(this, p, tr("恢复默认顺序", "恢復預設順序", "Reset to default order"),
                tr("精选照片、推荐、收藏、网页、浏览", "精選照片、推薦、收藏、網頁、瀏覽",
                        "Photos, recommendations, favourites, web, history"), p.textSub);
        reset.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                ProfileStore.resetSectionOrder(CloudCardActivity.this);
                redraw.run();
            }
        });
        body.addView(reset);
        LinearLayout close = Sheet.row(this, p, tr("关闭", "關閉", "Close"), null, p.primary);
        body.addView(close);
        hold[0] = Sheet.show(this, p, body);
        final android.app.Dialog d = hold[0];
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { d.dismiss(); }
        });
    }

    /** 长按某一栏：列出所有位置，点哪个就挪到第几位。 */
    private void toSheet(final String key) {
        final java.util.List<String> order = ProfileStore.sectionOrder(this);
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, tr("把「", "把「", "Move \"") + sectionName(key) + tr("」挪到", "」挪到", "\" to")));
        final android.app.Dialog[] hold = new android.app.Dialog[1];
        for (int i = 0; i < order.size(); i++) {
            final int to = i;
            String label = tr("第 ", "第 ", "Position ") + (i + 1) + tr(" 位", " 位", "");
            if (order.get(i).equals(key)) label = label + tr("（现在就在这）", "（現在就在這）", " (current)");
            LinearLayout row = Sheet.choice(this, p, label, order.get(i).equals(key));
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    ProfileStore.moveSectionTo(CloudCardActivity.this, key, to);
                    if (hold[0] != null) hold[0].dismiss();
                    orderSheet();
                }
            });
            body.addView(row);
        }
        LinearLayout cancel = Sheet.row(this, p, tr("取消", "取消", "Cancel"), null, p.textSub);
        body.addView(cancel);
        hold[0] = Sheet.show(this, p, body);
        final android.app.Dialog d = hold[0];
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { d.dismiss(); }
        });
    }

    /** 「别人看到的样子」：拿自己的 ID 走一遍读名片，看到的就是公开出去的那份。 */
    private View previewRow() {
        LinearLayout box = cardBox();
        LinearLayout r = Ui.row(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout txt = Ui.col(this);
        txt.addView(Ui.tv(this, tr("预览别人看到的样子", "預覽別人看到的樣子", "Preview as a visitor"),
                13.5f, p.text, true));
        TextView sub = Ui.tv(this, tr("按云上那份读一遍，看有没有多公开、少公开",
                        "按雲上那份讀一遍，看有沒有多公開、少公開",
                        "Reads what's published so you can spot too much or too little"),
                10.5f, p.textSub);
        sub.setPadding(0, Ui.dp(this, 2), 0, 0);
        txt.addView(sub);
        r.addView(txt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r.addView(Ui.tv(this, "›", 18, p.textSub, false));
        r.setClickable(true);
        Ui.glassPress(this, r);
        r.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String id = com.clearblue.furrygamehub.data.ProfileStore.id(CloudCardActivity.this);
                if (id.length() == 0) return;
                CloudCardActivity.open(CloudCardActivity.this, id);
            }
        });
        box.addView(r);
        return box;
    }

    private View photoPubCard() {
        LinearLayout box = cardBox();
        LinearLayout r = Ui.row(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout txt = Ui.col(this);
        txt.addView(Ui.tv(this, tr("显示精选照片", "顯示精選照片", "Show highlights"), 13.5f, p.text, true));
        TextView sub = Ui.tv(this, tr("名片上放你挑的那几张，关掉就整块不显示",
                        "名片上放你挑的那幾張，關掉就整塊不顯示",
                        "Your picked images appear on the card; turn off to hide them"),
                10.5f, p.textSub);
        sub.setPadding(0, Ui.dp(this, 2), 0, 0);
        txt.addView(sub);
        r.addView(txt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        boolean on = ProfileStore.photoPublic(this);
        final TextView state = Ui.tv(this, on ? tr("已显示", "已顯示", "Shown")
                : tr("已隐藏", "已隱藏", "Hidden"), 11.5f, on ? p.primary : p.textSub, true);
        state.setPadding(Ui.dp(this, 8), Ui.dp(this, 4), 0, Ui.dp(this, 4));
        r.addView(state);
        r.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean next = !ProfileStore.photoPublic(CloudCardActivity.this);
                ProfileStore.setPhotoPublic(CloudCardActivity.this, next);
                state.setText(next ? tr("已显示", "已顯示", "Shown")
                        : tr("已隐藏", "已隱藏", "Hidden"));
                state.setTextColor(next ? p.primary : p.textSub);
                try { renderCard(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCardActivity"); }
            }
        });
        Ui.glassPress(this, r);
        box.addView(r);

        /* 置顶：让这几张排在简介上面（列表很长的人更想先看照片） */
        box.addView(divider());
        LinearLayout r2 = Ui.row(this);
        r2.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout txt2 = Ui.col(this);
        txt2.addView(Ui.tv(this, tr("精选照片置顶", "精選照片置頂", "Highlights on top"), 13.5f, p.text, true));
        TextView sub2 = Ui.tv(this, tr("打开就排在简介前面，关着跟在简介后面",
                        "打開就排在簡介前面，關著跟在簡介後面",
                        "On puts them above the bio, off keeps them below"),
                10.5f, p.textSub);
        sub2.setPadding(0, Ui.dp(this, 2), 0, 0);
        txt2.addView(sub2);
        r2.addView(txt2, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        boolean pin = ProfileStore.pinPhotos(this);
        final TextView pinState = Ui.tv(this, pin ? tr("已置顶", "已置頂", "On top")
                : tr("在简介下面", "在簡介下面", "Below bio"), 11.5f,
                pin ? p.primary : p.textSub, true);
        pinState.setPadding(Ui.dp(this, 8), Ui.dp(this, 4), 0, Ui.dp(this, 4));
        r2.addView(pinState);
        r2.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean next = !ProfileStore.pinPhotos(CloudCardActivity.this);
                ProfileStore.setPinPhotos(CloudCardActivity.this, next);
                pinState.setText(next ? tr("已置顶", "已置頂", "On top")
                        : tr("在简介下面", "在簡介下面", "Below bio"));
                pinState.setTextColor(next ? p.primary : p.textSub);
                try { renderCard(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCardActivity"); }
            }
        });
        Ui.glassPress(this, r2);
        box.addView(r2);
        return box;
    }

    private void renderCard() {
        if (resultBox == null || card == null) return;
        resultBox.removeAllViews();
        sourceBar();
        cacheBar();
        /* 顶上整条头图：跟个人页一样的做法（贴边 + 下沿渐变收进底色） */
        fillHero(card);

        // 头部：头像 + 名称 + 统计
        LinearLayout head = cardBox();
        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);

        int px = Ui.dp(this, 64);
        String cardId = card.optString("id", "");
        /* 称号：名片上只显示一条（对方挑的那条），其余的藏在简介下面，点一下才展开 */
        final JSONArray tl = card.optJSONArray("tl");
        int tsel = card.optInt("tsel", 0);
        if (tl != null && tl.length() > 0 && (tsel < 0 || tsel >= tl.length())) tsel = 0;
        String tiText = card.optString("ti", "");
        /* 名片快照里也记了到期时间：过期了就当没有，别在名片上挂着过期称号 */
        if (card.optLong("te", 0L) > 0L && card.optLong("te", 0L) <= System.currentTimeMillis()) tiText = "";
        /* 称号那套花色：本机管理层发过的优先，其次是云端那条，最后才是名片里带出来的 */
        int[] tiLook;
        if (com.clearblue.furrygamehub.data.TitleStore.get(this, cardId).length() > 0) {
            tiText = com.clearblue.furrygamehub.data.TitleStore.get(this, cardId);
            tiLook = com.clearblue.furrygamehub.data.TitleStore.style(this, cardId);
        } else if (com.clearblue.furrygamehub.data.TitleStore.remote(this, cardId).length() > 0) {
            tiText = com.clearblue.furrygamehub.data.TitleStore.remote(this, cardId);
            tiLook = com.clearblue.furrygamehub.data.TitleStore.remoteStyle(this, cardId);
        } else if (tl != null && tl.length() > 0) {
            JSONObject it = tl.optJSONObject(tsel);
            long itExp = it == null ? 0L : it.optLong("exp", 0L);
            boolean itDead = itExp > 0L && itExp <= System.currentTimeMillis();
            tiText = it == null || itDead ? "" : it.optString("t", "");
            if (it != null && it.optString("s", "").length() > 0) {
                tiLook = TitleLook.unpack(it.optString("s", ""));
            } else if (com.clearblue.furrygamehub.data.TitleStore.remote(this, cardId).length() > 0) {
                tiLook = com.clearblue.furrygamehub.data.TitleStore.remoteStyle(this, cardId);
            } else {
                tiLook = TitleLook.unpack(card.optString("ts", ""));
            }
        } else {
            tiLook = TitleLook.unpack(card.optString("ts", ""));
        }
        if (tiText.length() == 0) tiLook = TitleLook.plain();
        /* 名片里没带称号、本机也没缓存：单独去云端称号主题问一次（多台 broker 取最新）。
           管理层刚发的称号不用等对方重发名片，这一页就能显示出来。 */
        if (tiText.length() == 0 && cardId.length() > 0 && !titleTried) {
            titleTried = true;
            final String fid = cardId;
            new Thread(new Runnable() {
                @Override public void run() {
                    try {
                        org.json.JSONObject o = com.clearblue.furrygamehub.data.CloudCard.fetchTitle(
                                CloudCardActivity.this, fid);
                        if (o == null) return;
                        org.json.JSONArray tl = o.optJSONArray("tl");
                        if (tl != null && tl.length() == 0) {
                            com.clearblue.furrygamehub.data.CloudCard.noteTitle(CloudCardActivity.this, fid, "", null);
                        } else if (tl != null) {
                            com.clearblue.furrygamehub.data.CloudCard.noteTitleList(CloudCardActivity.this, fid, tl,
                                    o.optInt("sel", 0));
                        } else if (o.optString("t", "").length() > 0) {
                            com.clearblue.furrygamehub.data.CloudCard.noteTitle(CloudCardActivity.this, fid,
                                    o.optString("t", ""),
                                    com.clearblue.furrygamehub.ui.TitleLook.unpack(o.optString("s", "")));
                        } else {
                            return;
                        }
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                try { reload(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCardActivity"); }
                            }
                        });
                    } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCardActivity"); }
                }
            }).start();
        }
        final int selIdx = tsel;
        Bitmap av = decode(card.optString("av", ""));
        Bitmap base = av != null ? av : DefaultAvatar.bitmap(px, DefaultAvatar.tintFor(cardId));
        android.widget.ImageView avView = new android.widget.ImageView(this);
        avView.setImageBitmap(TitleLook.avatar(base, px, tiLook, tiText.length() > 0));
        row.addView(avView, new LinearLayout.LayoutParams(px, px));
        row.addView(Ui.hspacer(this, 12));

        LinearLayout box = Ui.col(this);
        final String name0 = card.optString("name", "");
        final String ti = tiText;
        final String name = name0;
        final String id = cardId;
        final int[] lookForChip = tiLook;
        /* 名称单独一行；ID 固定挪到下一行、小一号、灰色。
           窄屏上名称再长也不会把 ID 挤掉，两个都能长按复制。 */
        LinearLayout nameRow = Ui.row(this);
        nameRow.setGravity(Gravity.CENTER_VERTICAL);
        final TextView nameView = Ui.tv(this, name.length() == 0 ? id : name, 18, p.text, true);
        nameView.setSingleLine(true);
        nameView.setEllipsize(TextUtils.TruncateAt.END);
        if (glass) GlassPages.legible(this, p, nameView);
        nameView.setMaxWidth((int) (getResources().getDisplayMetrics().widthPixels * 0.52f));
        nameRow.addView(nameView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        if (ti.length() > 0) {
            nameRow.addView(Ui.hspacer(this, 6));
            nameRow.addView(TitleLook.chip(this, p, ti, lookForChip));
        }
        box.addView(nameRow);
        /* 等级：名片上带一个数字；点旁边的「留言板」进去看留言、点赞 */
        final int cardLv = card.optInt("lv", 0) > 0 ? card.optInt("lv", 0)
                : Xp.level(this, cardId);
        LinearLayout lvRow = Ui.row(this);
        lvRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView lvChip = Ui.tv(this, "Lv." + cardLv, 10.5f, p.primary, true);
        lvChip.setPadding(Ui.dp(this, 7), Ui.dp(this, 2), Ui.dp(this, 7), Ui.dp(this, 2));
        lvChip.setBackground(Ui.bg(this, Ui.tint(this, p.dark ? 0x2227D1A0 : 0x1827B58C), 20));
        lvRow.addView(lvChip);
        lvRow.addView(Ui.hspacer(this, 8));
        TextView msgBtn = Ui.tv(this, tr("留言板", "留言板", "Messages"), 10.5f, p.textSub, true);
        msgBtn.setPadding(Ui.dp(this, 6), Ui.dp(this, 3), Ui.dp(this, 6), Ui.dp(this, 3));
        msgBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                MsgBoardActivity.open(CloudCardActivity.this,
                        com.clearblue.furrygamehub.data.Msg.CARD, cardId, cardLv);
            }
        });
        lvRow.addView(msgBtn);
        box.addView(lvRow);
        final TextView idView = Ui.tv(this, id, 11.5f, p.textSub);
        idView.setSingleLine(true);
        idView.setEllipsize(TextUtils.TruncateAt.END);
        idView.setPadding(0, Ui.dp(this, 2), 0, 0);
        if (glass) GlassPages.legible(this, p, idView);
        box.addView(idView);
        /* 长按不弹整屏框：名称上方浮「复制」，ID 下方浮「复制」，原地套框，点别处收回。 */
        CopyHint.attach(this, p, nameView, true);
        CopyHint.attach(this, p, idView, false);
        TextView stats = Ui.tv(this, tr("使用 ", "使用 ", "Days ") + card.optInt("days", 0)
                + tr(" 天 · 下载 ", " 天 · 下載 ", " · Downloads ") + card.optInt("downloads", 0)
                + tr(" 次", " 次", ""), 11.5f, p.textSub);
        stats.setPadding(0, Ui.dp(this, 4), 0, 0);
        if (glass) GlassPages.legible(this, p, stats);
        box.addView(stats);
        row.addView(box, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(row);
        resultBox.addView(head);

        /* 别人的名片：给一行「二维码 · 分享这张名片」，线下交换和转发都用得上 */
        if (viewId != null) {
            FlowLayout shareRow = new FlowLayout(this, Ui.dp(this, 8), Ui.dp(this, 8));
            shareRow.setPadding(0, Ui.dp(this, 10), 0, 0);
            final String shareId2 = cardId;
            final String shareName = card.optString("nm", card.optString("name", ""));
            TextView qr2 = pill(tr("二维码", "二維碼", "QR code"), false);
            qr2.setTextSize(11.5f);
            qr2.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { openCardQr(shareId2, shareName); }
            });
            TextView shareCard = pill(tr("分享这张名片", "分享這張名片", "Share this card"), false);
            shareCard.setTextSize(11.5f);
            shareCard.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    try {
                        android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_SEND);
                        i.setType("text/plain");
                        i.putExtra(android.content.Intent.EXTRA_TEXT, tr("FGH 名片：", "FGH 名片：", "FGH card: ")
                                + (shareName.length() == 0 ? shareId2 : shareName + "（" + shareId2 + "）")
                                + "\n" + deepLink(shareId2)
                                + "\n" + CloudCard.cardUrl(CloudCardActivity.this, shareId2));
                        startActivity(android.content.Intent.createChooser(i,
                                tr("分享名片", "分享名片", "Share card")));
                    } catch (Throwable t) {
                        copy(deepLink(shareId2));
                    }
                }
            });
            TextView reloadCard = pill(tr("刷新", "重新整理", "Refresh"), false);
            reloadCard.setTextSize(11.5f);
            reloadCard.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { loadCard(shareId2); }
            });
            shareRow.addView(qr2);
            shareRow.addView(shareCard);
            shareRow.addView(reloadCard);
            resultBox.addView(shareRow);
        }

        resultBox.addView(Ui.spacer(this, 10));

        // 简介 + 标签
        LinearLayout bio = cardBox();
        bio.addView(label(tr("简介", "簡介", "Bio")));
        String text = card.optString("bio", "");
        TextView bioView = Ui.tv(this, text.length() == 0 ? tr("没有写简介", "沒有寫簡介", "No bio") : text,
                14.5f, text.length() == 0 ? p.textSub : p.text);
        bioView.setPadding(0, Ui.dp(this, 6), 0, 0);
        if (glass) GlassPages.legible(this, p, bioView);
        bio.addView(bioView);

        JSONArray tags = card.optJSONArray("tags");
        if (tags != null && tags.length() > 0) {
            FlowLayout flow = new FlowLayout(this, Ui.dp(this, 7), Ui.dp(this, 7));
            LinearLayout wrap = Ui.col(this);
            wrap.setPadding(0, Ui.dp(this, 9), 0, 0);
            wrap.addView(flow);
            for (int i = 0; i < tags.length(); i++) {
                JSONObject t = tags.optJSONObject(i);
                if (t == null) continue;
                flow.addView(ProfileEdit.chipView(this, p, t.optString("t", ""), false, t.optInt("c", 0)));
            }
            bio.addView(wrap);
        }

        /* 其他的称号：默认收着，点一下这张简介卡（或下面那行提示）才展开 */
        if (tl != null && tl.length() > 1) {
            final LinearLayout others = Ui.col(this);
            FlowLayout oflow = new FlowLayout(this, Ui.dp(this, 7), Ui.dp(this, 7));
            int extra = 0;
            for (int i = 0; i < tl.length(); i++) {
                if (i == selIdx) continue;
                JSONObject it = tl.optJSONObject(i);
                if (it == null) continue;
                String t = com.clearblue.furrygamehub.data.TitleStore.clean(it.optString("t", ""));
                if (t.length() == 0) continue;
                oflow.addView(TitleLook.chip(this, p, t, TitleLook.unpack(it.optString("s", ""))));
                extra++;
            }
            if (extra > 0) {
                LinearLayout wrap2 = Ui.col(this);
                wrap2.setPadding(0, Ui.dp(this, 9), 0, 0);
                wrap2.addView(oflow);
                others.addView(wrap2);
                others.setVisibility(View.GONE);
                bio.addView(others);
                final String hintOn = tr("还有 " + extra + " 个称号 · 点简介收起", "還有 " + extra + " 個稱號 · 點簡介收起",
                        extra + " more titles · tap the bio to hide");
                final String hintOff = tr("还有 " + extra + " 个称号 · 点简介看看", "還有 " + extra + " 個稱號 · 點簡介看看",
                        extra + " more titles · tap the bio to see them");
                final TextView hint = Ui.tv(this, hintOff, 11, p.textSub);
                hint.setPadding(0, Ui.dp(this, 8), 0, 0);
                bio.addView(hint);
                final Runnable toggle = new Runnable() {
                    @Override public void run() {
                        boolean open = others.getVisibility() == View.VISIBLE;
                        others.setVisibility(open ? View.GONE : View.VISIBLE);
                        hint.setText(open ? hintOff : hintOn);
                    }
                };
                hint.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { toggle.run(); }
                });
                bio.setClickable(true);
                bio.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { toggle.run(); }
                });
            }
        }
        View photos2 = photoBlock(card);
        boolean pinFirst = ProfileStore.pinPhotos(this);
        if (pinFirst && photos2 != null) {
            resultBox.addView(photos2);
            resultBox.addView(Ui.spacer(this, 8));
            resultBox.addView(bio);
        } else {
            resultBox.addView(bio);
            if (photos2 != null) {
                resultBox.addView(Ui.spacer(this, 8));
                resultBox.addView(photos2);
            }
        }
        /* 自己的名片上直接给个开关：不用再跑回个人页翻设置 */
        if (viewId == null) {
            resultBox.addView(Ui.spacer(this, 8));
            resultBox.addView(photoPubCard());
            resultBox.addView(previewRow());
            resultBox.addView(orderRow());
        }
        resultBox.addView(Ui.spacer(this, 12));

        // 分栏：只画对方真的开着的那几栏
        final java.util.List<String> keys = tabKeys(card);
        if (keys.isEmpty() || !keys.contains(tab)) {
            if (!keys.isEmpty()) tab = keys.get(0);
        }
        if (keys.isEmpty()) {
            LinearLayout none = cardBox();
            TextView nv = Ui.tv(this, tr("这位没有公开任何一栏：推荐、收藏、网页收藏、浏览记录都没开。",
                            "這位沒有公開任何一欄：推薦、收藏、網頁收藏、瀏覽記錄都沒開。",
                            "Nothing is public here: recommendations, favourites, web saves and history are all off."),
                    13, p.textSub);
            if (glass) GlassPages.legible(this, p, nv);
            none.addView(nv);
            resultBox.addView(none);
            return;
        }
        LinearLayout tabs = Ui.row(this);
        tabs.setGravity(Gravity.CENTER_VERTICAL);
        tabs.setPadding(0, 0, 0, Ui.dp(this, 10));
        resultBox.addView(tabs);
        LinearLayout list = Ui.col(this);
        resultBox.addView(list);
        LinearLayout pager = Ui.row(this);
        pager.setGravity(Gravity.CENTER_VERTICAL);
        pager.setPadding(0, Ui.dp(this, 12), 0, 0);
        resultBox.addView(pager);

        for (final String key : keys) {
            JSONArray arr = card.optJSONArray(key);
            int cnt = arr == null ? 0 : arr.length();
            boolean on = key.equals(tab);
            TextView t = Ui.tv(this, tabLabel(key) + (cnt > 0 ? " " + cnt : ""), 13,
                    on ? (p.dark ? 0xFF0B1F19 : 0xFFFFFFFF) : p.text, on);
            t.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 8));
            t.setBackground(Ui.bg(this, on ? p.primary : (p.dark ? 0x22FFFFFF : 0x14000000), 20f));
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    tab = key;
                    page = 0;
                    renderCard();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = Ui.dp(this, 8);
            tabs.addView(t, lp);
        }
        renderList(list, pager);
    }

    private void renderList(LinearLayout list, LinearLayout pager) {
        list.removeAllViews();
        pager.removeAllViews();
        JSONArray arr = card.optJSONArray(tab);
        if (arr == null) arr = new JSONArray();

        LinearLayout box = cardBox();
        if (arr.length() == 0) {
            box.addView(Ui.tv(this, tr("这一栏没有内容。", "這一欄沒有內容。", "Nothing here."), 13, p.textSub));
            list.addView(box);
            return;
        }
        int pages = (arr.length() + PAGE - 1) / PAGE;
        if (page >= pages) page = pages - 1;
        if (page < 0) page = 0;
        int from = page * PAGE;
        int to = Math.min(arr.length(), from + PAGE);
        for (int i = from; i < to; i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            String title = o.optString("t", "");
            if (title.length() == 0) title = o.optString("u", "");
            String sub = "rec".equals(tab) ? o.optString("d", "") : o.optString("u",
                    "fav".equals(tab) ? o.optString("k", "") : "");
            final String link = o.optString("u", "");
            LinearLayout r = Ui.col(this);
            r.setPadding(0, Ui.dp(this, 9), 0, Ui.dp(this, 9));
            if (link.length() > 0) {
                r.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        try {
                            startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,
                                    android.net.Uri.parse(link)));
                        } catch (Throwable t) {
                            Toast.makeText(CloudCardActivity.this, link, Toast.LENGTH_LONG).show();
                        }
                    }
                });
            }
            TextView t = Ui.tv(this, title, 13.5f, p.text, true);
            t.setSingleLine(true);
            t.setEllipsize(TextUtils.TruncateAt.END);
            if (glass) GlassPages.legible(this, p, t);
            r.addView(t);
            if (sub.length() > 0) {
                TextView s = Ui.tv(this, sub, 11, p.textSub);
                s.setMaxLines(3);
                s.setEllipsize(TextUtils.TruncateAt.END);
                s.setPadding(0, Ui.dp(this, 2), 0, 0);
                if (glass) GlassPages.legible(this, p, s);
                r.addView(s);
            }
            box.addView(r);
            if (i < to - 1) {
                View line = new View(this);
                line.setBackgroundColor(p.divider);
                box.addView(line, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(this, 0.8f))));
            }
        }
        if (arr.length() >= 500) {
            TextView cut = Ui.tv(this, tr("只公开最近 500 条，更早的留在这台手机上。",
                            "只公開最近 500 條，更早的留在這台手機上。",
                            "Only the newest 500 are shared; older ones stay on this device."),
                    11, p.textSub);
            cut.setPadding(0, Ui.dp(this, 10), 0, 0);
            if (glass) GlassPages.legible(this, p, cut);
            box.addView(cut);
        }
        list.addView(box);

        if (pages > 1) {
            TextView info = Ui.tv(this, (page + 1) + " / " + pages, 12, p.textSub);
            pager.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            if (page > 0) pager.addView(pill(tr("上一页", "上一頁", "Prev"), false, new View.OnClickListener() {
                @Override public void onClick(View v) { page--; renderCard(); }
            }));
            if (page < pages - 1) pager.addView(pill(tr("下一页", "下一頁", "Next"), true, new View.OnClickListener() {
                @Override public void onClick(View v) { page++; renderCard(); }
            }));
        }
    }

    private String tabLabel(String key) {
        if ("rec".equals(key)) return tr("推荐", "推薦", "Picks");
        if ("fav".equals(key)) return tr("内容收藏", "內容收藏", "Content");
        if ("web".equals(key)) return tr("网页收藏", "網頁收藏", "Web pages");
        return tr("浏览历史", "瀏覽歷史", "History");
    }

    /** 保存这一页所有要填的东西（收起的也一起存，省得忘了点）。 */
    private void saveAll(EditText relayField, EditText relayBackup, EditText mirrorField,
                         EditText mqField, EditText ownerField, EditText repoField, EditText token,
                         EditText gtOwnerField, EditText gtRepoField, EditText gtTokenField) {
        CloudCard.setRelay(this, text(relayField));
        CloudCard.setRelayExtra(this, text(relayBackup));
        CloudCard.setMirrorExtra(this, text(mirrorField));
        CloudCard.setMqServers(this, text(mqField));
        String ow = text(ownerField).trim();
        String rp = text(repoField).trim();
        if (ow.length() > 0 && rp.length() > 0) CloudCard.setTarget(this, ow, rp);
        CloudCard.setToken(this, text(token));
        String go = text(gtOwnerField).trim();
        String gr = text(gtRepoField).trim();
        if (go.length() > 0) CloudCard.setGtOwner(this, go);
        if (gr.length() > 0) CloudCard.setGtRepo(this, gr);
        CloudCard.setGtToken(this, text(gtTokenField));
    }

    private static String text(EditText e) {
        return e.getText() == null ? "" : e.getText().toString();
    }

    /** 切换按钮的选中样子。 */
    private void paintChip(TextView t, boolean on) {
        t.setBackground(Ui.bg(this, on ? p.primary : (p.dark ? 0x22FFFFFF : 0x14000000), 20f));
        t.setTextColor(on ? (p.dark ? 0xFF0B1F19 : 0xFFFFFFFF) : p.textSub);
    }

    // ------------------------------------------------------------------ 小工具

    private LinearLayout cardBox() {
        LinearLayout c = Ui.col(this);
        c.setPadding(Ui.dp(this, 14), Ui.dp(this, 13), Ui.dp(this, 14), Ui.dp(this, 13));
        c.setBackground(glass ? GlassStyle.panel(this, 16f) : Ui.bg(this, p.surface, 16));
        return c;
    }

    private TextView label(String text) {
        TextView t = Ui.tv(this, text, 11.5f, p.textSub);
        if (glass) GlassPages.legible(this, p, t);
        return t;
    }

    /** 卡片内部的分隔线（玻璃风格下 Palette 给的是透明，兜底成浅白线）。 */
    private View divider() {
        View v = new View(this);
        int col = p.divider;
        if (col == 0) col = p.dark ? 0x22FFFFFF : 0x14000000;
        v.setBackgroundColor(col);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(this, 1)));
        lp.topMargin = Ui.dp(this, 12);
        lp.bottomMargin = Ui.dp(this, 2);
        v.setLayoutParams(lp);
        return v;
    }

    /** 卡片里的小节标题。 */
    private TextView sectionLabel(String text) {
        TextView t = Ui.tv(this, text, 13.5f, p.text, true);
        t.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 2));
        if (glass) GlassPages.legible(this, p, t);
        return t;
    }

    private LinearLayout.LayoutParams wrapLp(android.content.Context c) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(c, 8);
        return lp;
    }

    private EditText input(String value, String hint) {        EditText e = new EditText(this);
        e.setTextSize(14);
        e.setTextColor(p.text);
        e.setHintTextColor(p.textSub);
        e.setHint(hint);
        e.setBackground(null);
        e.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
        if (value != null && value.length() > 0) e.setText(value);
        return e;
    }

    private TextView pill(String text, boolean primary) {
        return pill(text, primary, null);
    }

    private TextView pill(String text, boolean primary, View.OnClickListener l) {
        TextView t = Ui.tv(this, text, 12.5f, primary ? (p.dark ? 0xFF0B1F19 : 0xFFFFFFFF) : p.textSub, true);
        t.setSingleLine(true);
        t.setEllipsize(null);
        t.setMinHeight(Ui.dp(this, 32));
        t.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 8));
        t.setBackground(Ui.bg(this, primary ? p.primary : (p.dark ? 0x22FFFFFF : 0x14000000), 20f));
        if (l != null) t.setOnClickListener(l);
        return t;
    }

    private void copy(String text) {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("fgh-card", text));
            Toast.makeText(this, tr("已复制地址", "已複製位址", "URL copied"), Toast.LENGTH_SHORT).show();
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCardActivity"); }
    }

    /** 背景层高度：按屏幕高度算，小屏不会被图吃掉半页。 */
    private int heroH() {
        int h = getResources().getDisplayMetrics().heightPixels;
        return Math.max(Ui.dp(this, 200), Math.min(Ui.dp(this, 320), (int) (h * 0.34d)));
    }

    /**
     * 顶部头图：跟个人页一个逻辑——图是一层背景，铺满整幅宽度、上沿贴顶，
     * 返回、标题、卡片全都盖在图上；下沿一大段渐变收进页面底色，不留一条硬边。
     */
    private void fillHero(org.json.JSONObject c) {
        if (heroHost == null) return;
        heroHost.removeAllViews();
        /* 名片背景图只在薄荷风格显示；液态玻璃、新春 2027 不要这个组件，也不留空位 */
        if (GlassStyle.on(this) || SpringStyle.on(this)) {
            heroHost.setVisibility(View.GONE);
            if (heroSpacer != null) {
                ViewGroup.LayoutParams lp0 = heroSpacer.getLayoutParams();
                lp0.height = 0;
                heroSpacer.setLayoutParams(lp0);
            }
            paintTop(false);
            return;
        }
        Bitmap bmp = null;
        String mine = com.clearblue.furrygamehub.data.ProfileStore.id(this);
        String cid = c == null ? "" : c.optString("id", "");
        /* 名片不再跟随个人页的背景图：云端那份根本不带图，这里也不再去读它 */
        /* 自己的名片退回本机那张，薄荷风格下才用得到，免得一片空白 */
        if (bmp == null && mine != null && mine.length() > 0 && mine.equals(cid)
                && ProfileStore.hasBanner(this)) {
            bmp = ProfileEdit.bannerBitmap(this, getResources().getDisplayMetrics().widthPixels);
        }
        boolean has = bmp != null;
        if (bodyCol != null) {
            bodyCol.setPadding(padL, baseTopPad, padR,
                    Ui.dp(this, 28) + SystemBars.bottom());
        }

        if (heroSpacer != null) {
            int sh = has ? Math.max(Ui.dp(this, 24), (int) (heroH() * 0.55f)) : 0;
            ViewGroup.LayoutParams lp = heroSpacer.getLayoutParams();
            lp.height = sh;
            heroSpacer.setLayoutParams(lp);
        }
        if (!has) {
            heroHost.setVisibility(View.GONE);
            paintTop(false);
            return;
        }
        PageMe.BannerView bv = new PageMe.BannerView(this);
        bv.setCover(bmp);
        /* 头图和「个人」页完全一样的画法：不压透明度，风格只影响上面的收口颜色 */
        bv.setAlpha(1f);
        heroHost.addView(bv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        /* 整页最下层也铺一张：不跟着内容滚，任何风格都不会因为内容层的关系看不到 */
        if (heroRoot != null) {
            heroRoot.removeAllViews();
            PageMe.BackdropView back = new PageMe.BackdropView(this);
            back.set(bmp, p.bg, GlassStyle.on(this) ? (GlassStyle.dark(this) ? 0xD2 : 0xB8) : 0xA8);
            heroRoot.addView(back, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            heroRoot.setVisibility(View.VISIBLE);
            /* 内容里那份不再画图，只留收口，避免同一张图叠两层 */
            bv.setAlpha(0f);
        }

        /* 收口：下沿是页面底色，往上依次变淡，最后透明；占满整块下半部，不会出现一条切线 */
        int h = heroH();
        int base = GlassStyle.on(this) ? 205 : 255;
        int bottom = p.bg;
        int solid = android.graphics.Color.argb(base, android.graphics.Color.red(bottom),
                android.graphics.Color.green(bottom), android.graphics.Color.blue(bottom));
        int near = android.graphics.Color.argb((int) (base * 0.72f), android.graphics.Color.red(bottom),
                android.graphics.Color.green(bottom), android.graphics.Color.blue(bottom));
        int mid = android.graphics.Color.argb((int) (base * 0.34f), android.graphics.Color.red(bottom),
                android.graphics.Color.green(bottom), android.graphics.Color.blue(bottom));
        int thin = android.graphics.Color.argb((int) (base * 0.10f), android.graphics.Color.red(bottom),
                android.graphics.Color.green(bottom), android.graphics.Color.blue(bottom));
        View top = new View(this);
        top.setBackground(new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x99000000, 0x66000000, 0x26000000, 0x00000000}));
        FrameLayout.LayoutParams tp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(Ui.dp(this, 160),
                (int) (heroH() * 0.62f)));
        tp.gravity = Gravity.TOP;
        heroHost.addView(top, tp);

        View fade = new View(this);
        fade.setBackground(new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.BOTTOM_TOP,
                new int[]{solid, solid, near, mid, thin, 0x00000000}));
        int fadeH = Math.max(1, Math.round(h * 0.45f));
        FrameLayout.LayoutParams fp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, fadeH);
        fp.gravity = Gravity.BOTTOM;
        heroHost.addView(fade, fp);
        if (heroRoot != null && heroRoot.getVisibility() == View.VISIBLE) {
            View rootFade = new View(this);
            rootFade.setBackground(new android.graphics.drawable.GradientDrawable(
                    android.graphics.drawable.GradientDrawable.Orientation.BOTTOM_TOP,
                    new int[]{solid, solid, near, mid, thin, 0x00000000}));
            FrameLayout.LayoutParams rfp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, fadeH);
            rfp.gravity = Gravity.BOTTOM;
            heroRoot.addView(rootFade, rfp);
        }
        heroHost.setVisibility(View.VISIBLE);
        paintTop(true);
    }

    /** 有头图时顶上的返回与标题反白加描边，压在图上还读得清。 */
    private void paintTop(boolean overImage) {
        if (backText != null) {
            backText.setTextColor(overImage ? 0xFFFFFFFF : p.textSub);
            backText.setShadowLayer(overImage ? Ui.dp(this, 6) : 0, 0, Ui.dp(this, 1), 0xCC000000);
        }
        if (titleText != null) {
            titleText.setTextColor(overImage ? 0xFFFFFFFF : p.text);
            titleText.setShadowLayer(overImage ? Ui.dp(this, 8) : 0, 0, Ui.dp(this, 1), 0xE6000000);
        }
        if (subText != null) {
            subText.setTextColor(overImage ? 0xF2FFFFFF : p.textSub);
            subText.setShadowLayer(overImage ? Ui.dp(this, 6) : 0, 0, Ui.dp(this, 1), 0xCC000000);
        }
    }

    /** 名片上的「精选图片」：对方开了公开开关才出现，点一张进大图，大图里能左右翻。 */
    private View photoBlock(org.json.JSONObject c) {
        final org.json.JSONArray ph = c.optJSONArray("ph");
        if (c.optInt("ph_on", 1) == 0 || ph == null || ph.length() == 0) return null;
        LinearLayout box = cardBox();
        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(Ui.tv(this, tr("精选图片", "精選圖片", "Highlights"), 14, p.text, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(Ui.tv(this, String.valueOf(ph.length()), 11.5f, p.primary, true));
        box.addView(head);
        TextView note = Ui.tv(this, tr("点一张看大图，左右划可以翻页", "點一張看大圖，左右滑可以翻頁",
                        "Tap one to view it larger; swipe to page"), 10.5f, p.textSub);
        note.setPadding(0, Ui.dp(this, 3), 0, Ui.dp(this, 8));
        box.addView(note);

        /* 先把能解码的都收起来，大图翻页用的就是这同一份列表 */
        final List<Bitmap> pics = new ArrayList<>();
        final List<String> caps = new ArrayList<>();
        for (int i = 0; i < ph.length(); i++) {
            /* 新格式是 {"b":图,"d":描述}，老格式只有一串图，两种都认 */
            String b64;
            String cap;
            org.json.JSONObject one = ph.optJSONObject(i);
            if (one != null) {
                b64 = one.optString("b", "");
                cap = one.optString("d", "");
            } else {
                b64 = ph.optString(i, "");
                cap = "";
            }
            Bitmap b = decode(b64);
            if (b == null) continue;
            pics.add(b);
            caps.add(cap == null ? "" : cap);
        }
        if (pics.isEmpty()) return null;

        com.clearblue.furrygamehub.ui.FlowLayout flow =
                new com.clearblue.furrygamehub.ui.FlowLayout(this, Ui.dp(this, 8), Ui.dp(this, 8));
        int side = photoSide();
        for (int i = 0; i < pics.size(); i++) {
            final int at = i;
            final Bitmap b = pics.get(i);
            android.widget.ImageView iv = new android.widget.ImageView(this);
            iv.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
            iv.setImageBitmap(b);
            android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
            g.setCornerRadius(Ui.dp(this, 12));
            g.setColor(0xFFEDF3F3);
            iv.setBackground(g);
            iv.setClipToOutline(true);
            LinearLayout cell = Ui.col(this);
            cell.addView(iv, new LinearLayout.LayoutParams(side, side));
            String capTxt = caps.get(i).trim();
            if (capTxt.length() > 0) {
                TextView capView = Ui.tv(this, capTxt, 10, p.textSub);
                capView.setMaxLines(2);
                capView.setEllipsize(TextUtils.TruncateAt.END);
                capView.setPadding(0, Ui.dp(this, 3), 0, 0);
                cell.addView(capView, new LinearLayout.LayoutParams(side,
                        ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            cell.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { showPhoto(pics, caps, at); }
            });
            Ui.glassPress(this, cell);
            flow.addView(cell);
        }
        box.addView(flow);
        return box;
    }

    private int photoSide() {
        int w = getResources().getDisplayMetrics().widthPixels;
        return Math.max(Ui.dp(this, 56), Math.min(Ui.dp(this, 72), (int) (w * 0.15f)));
    }

    /** 精选图大图：一张 + 描述 + 左右翻页（第 n/总数）。 */
    private void showPhoto(final List<Bitmap> pics, final List<String> caps, int start) {
        final int[] at = new int[]{Math.max(0, Math.min(pics.size() - 1, start))};
        LinearLayout body = Sheet.body(this, p);
        final TextView head = Sheet.title(this, p, tr("精选图片", "精選圖片", "Highlight"));
        final TextView who = Ui.tv(this, "", 11.5f, p.textSub);
        who.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 6));

        final com.clearblue.furrygamehub.ui.ZoomImageView iv =
                new com.clearblue.furrygamehub.ui.ZoomImageView(this);
        android.util.DisplayMetrics sm = getResources().getDisplayMetrics();
        int maxH = (int) (Math.min(sm.heightPixels * 0.5f, sm.widthPixels * 1.25f));

        final TextView desc = Ui.tv(this, "", 12.5f, p.text);
        desc.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));

        final Runnable paint = new Runnable() {
            @Override public void run() {
                iv.setImageBitmap(pics.get(at[0]));
                iv.post(new Runnable() { @Override public void run() { iv.reset(); } });
                head.setText(pics.size() > 1
                        ? tr("精选图片 " + (at[0] + 1) + "/" + pics.size(),
                        "精選圖片 " + (at[0] + 1) + "/" + pics.size(),
                        "Highlight " + (at[0] + 1) + "/" + pics.size())
                        : tr("精选图片", "精選圖片", "Highlight"));
                String d = caps.get(at[0]);
                desc.setVisibility(d.trim().length() > 0 ? View.VISIBLE : View.GONE);
                desc.setText(d);
                who.setVisibility(pics.size() > 1 ? View.VISIBLE : View.GONE);
                who.setText((at[0] + 1) + " / " + pics.size());
            }
        };

        iv.setPager(new com.clearblue.furrygamehub.ui.ZoomImageView.Pager() {
            @Override public void onPage(int delta) {
                if (pics.size() <= 1) return;
                at[0] = (at[0] + delta + pics.size()) % pics.size();
                paint.run();
            }
        });
        body.addView(head);
        body.addView(who);
        body.addView(iv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(Ui.dp(this, 160), maxH)));
        body.addView(desc);

        if (pics.size() > 1) {
            com.clearblue.furrygamehub.ui.FlowLayout row =
                    new com.clearblue.furrygamehub.ui.FlowLayout(this, Ui.dp(this, 8), Ui.dp(this, 8));
            TextView prev = pillBtn(tr("上一张", "上一張", "Previous"));
            TextView next = pillBtn(tr("下一张", "下一張", "Next"));
            prev.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    at[0] = (at[0] - 1 + pics.size()) % pics.size();
                    paint.run();
                }
            });
            next.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    at[0] = (at[0] + 1) % pics.size();
                    paint.run();
                }
            });
            row.addView(prev);
            row.addView(next);
            body.addView(row);
        }
        paint.run();
        Sheet.show(this, p, body);
    }

    private TextView pillBtn(String text) {
        TextView t = Ui.tv(this, text, 12.5f, p.primary, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 8));
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setCornerRadius(Ui.dp(this, 20));
        g.setColor(0x2200B894);
        t.setBackground(g);
        return t;
    }

    private Bitmap decode(String b64) {
        /* 统一走采样解码：名片里的图最高也就 720 宽，整张解出来纯浪费内存 */
        return com.clearblue.furrygamehub.ui.Img.decodeBase64(b64, 720);
    }

    private Bitmap circle(Bitmap src, int sizePx) {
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
}
