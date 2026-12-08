package com.clearblue.dynamicisland;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.os.Build;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * 真正的悬浮窗弹层（不是 Activity，不会跳软件页面）：
 * 从岛当前的位置/尺寸出发，变形放大成一块圆角面板。
 * 两种用途：音乐/消息详情，以及快捷开关（WiFi、蓝牙、勿扰、手电、音量、亮度）。
 */
public class FloatingSheet {

    public interface Host {
        void onAction(String cmd);
        void onClosed();
    }

    private final Context ctx;
    private final Palette p;
    private final Host host;
    private Rect from;

    private WindowManager wm;
    private FrameLayout root;
    private LinearLayout panel;
    private View scrim;
    private LinearLayout[] knobHolder;
    private View adjustOverlay;
    private String adjustMode;
    private int adjustBaseVol;
    private int adjustBaseBright;
    private GradientDrawable panelBg;
    private WindowManager.LayoutParams lp;

    private int targetW, targetH, targetTop;
    private int radiusFrom, radiusTo;
    private int screenW, screenH;
    private final List<Tile> tiles = new ArrayList<>();
    private String lastTitle, lastSub, lastSource;
    /** 由服务在打开面板前写入：封面、播放进度。 */
    public static android.graphics.Bitmap art;
    public static long pos, dur;
    public static long seekToMs;
    /** 快捷面板也能看到正在播放什么。 */
    public static String mTitle, mArtist, mSource, mExtra, mLyrics;
    public static boolean mPlaying;
    private boolean hapticPage;
    private boolean playerPageOpen;
    private android.net.Network wifiRequestNetwork;
    private boolean devicePageOpen;
    private LinearLayout btListHost;
    private android.content.BroadcastReceiver btReceiver;
    private String devicePageKind;
    private String currentPage = "quick";
    private static boolean permAsked;
    private MarqueeText playerTitle, playerArtist;
    private TextView playerLyric, playerNowText, playerEndText;
    private SeekBar playerBar;
    private PlayerIcon playerPlayIcon;
    private android.widget.ImageView playerCover;
    private FrameLayout playerCoverHost;
    private TextView playerSrcText;
    private android.os.Handler playerHandler;
    private Runnable playerRefresh;

    private static Boolean torchState;
    private static boolean torchWatched;

    static void watchTorch(Context c) {
        if (torchWatched) return;
        torchWatched = true;
        try {
            android.hardware.camera2.CameraManager cm =
                    (android.hardware.camera2.CameraManager) c.getApplicationContext()
                            .getSystemService(Context.CAMERA_SERVICE);
            cm.registerTorchCallback(new android.hardware.camera2.CameraManager.TorchCallback() {
                @Override
                public void onTorchModeChanged(String id, boolean enabled) {
                    torchState = enabled;
                }
                @Override
                public void onTorchModeUnavailable(String id) {
                    torchState = false;
                }
            }, new android.os.Handler(android.os.Looper.getMainLooper()));
        } catch (Throwable ignored) {
        }
    }

    private static class Tile {
        FrameLayout box;
        TileGlow glow;
        GlyphView glyph;
        TextView label;
        boolean on;
        String key;
    }

    private FloatingSheet(Context c, Palette p, Host h, Rect from) {
        watchTorch(c);
        // buildPanel 在 attach 之前就跑，这里先把屏幕尺寸填上，横屏紧凑排版才判断得出来
        screenW = c.getResources().getDisplayMetrics().widthPixels;
        screenH = c.getResources().getDisplayMetrics().heightPixels;
        this.ctx = c;
        this.p = p;
        this.host = h;
        this.from = from;
    }

    /** 音乐 / 消息详情。 */
    public static FloatingSheet showDetail(Context c, Palette p, Host h, Rect from,
                                           String kind, String title, String sub, String source) {
        FloatingSheet s = new FloatingSheet(c, p, h, from);
        s.buildDetail(kind, title, sub, source);
        s.attach();
        return s;
    }

    /** 快捷开关面板。 */
    public static FloatingSheet showPanel(Context c, Palette p, Host h, Rect from) {
        FloatingSheet s = new FloatingSheet(c, p, h, from);
        s.buildPanel();
        s.attach();
        s.postSyncTiles();
        s.maybeOpenCallPage();
        return s;
    }

    private void attach() {
        wm = (WindowManager) ctx.getSystemService(Context.WINDOW_SERVICE);
        screenW = ctx.getResources().getDisplayMetrics().widthPixels;
        screenH = ctx.getResources().getDisplayMetrics().heightPixels;

        root = new SwipeRoot(ctx);
        root.setClipChildren(false);
        scrim = new View(ctx);
        root.addView(scrim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        registerConfig();
        scrim.setAlpha(0f);
        scrim.setOnTouchListener(new View.OnTouchListener() {
            private float sx, sy;
            private long st;
            @Override
            public boolean onTouch(View v, android.view.MotionEvent e) {
                if (e.getAction() == android.view.MotionEvent.ACTION_DOWN) {
                    sx = e.getRawX();
                    sy = e.getRawY();
                    st = System.currentTimeMillis();
                } else if (e.getAction() == android.view.MotionEvent.ACTION_UP) {
                    float dx = e.getRawX() - sx;
                    float dy = e.getRawY() - sy;
                    // 手指几乎没动、时间也短，才算"点空白处"；滑动一律不关
                    if (Math.abs(dx) < Ui.dp(ctx, 12) && Math.abs(dy) < Ui.dp(ctx, 12)
                            && System.currentTimeMillis() - st < 320) {
                        close();
                    }
                }
                return true;
            }
        });

        boolean land = screenW > screenH;
        panel.measure(View.MeasureSpec.makeMeasureSpec(
                        (int) (screenW * (land ? 0.88f : 0.92f)),
                        View.MeasureSpec.AT_MOST),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        boolean big = screenW >= Ui.dp(ctx, 600);
        targetW = land
                ? Math.min((int) (screenW * 0.9f), Ui.dp(ctx, 620))
                : Math.min((int) (screenW * (big ? 0.6f : 0.92f)),
                        Ui.dp(ctx, big ? 520 : 460));
        // 竖屏把面板放到岛的下沿以下，签名就不会被面板盖住；横屏顶到最上面，省高度
        targetTop = land ? Ui.dp(ctx, 4)
                : Math.max((int) (screenH * 0.15f), from.bottom + Ui.dp(ctx, 6));
        targetH = Math.min(panel.getMeasuredHeight(), screenH - targetTop - Ui.dp(ctx, 8));
        radiusFrom = from.height() / 2;
        radiusTo = Ui.dp(ctx, 30);

        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(
                from.width(), from.height());
        plp.leftMargin = from.left;
        plp.topMargin = from.top;
        root.addView(panel, plp);

        lp = new WindowManager.LayoutParams();
        lp.width = screenW;
        lp.height = screenH;
        lp.type = Build.VERSION.SDK_INT >= 26
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;
        lp.format = android.graphics.PixelFormat.TRANSLUCENT;
        lp.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL;
        lp.gravity = Gravity.TOP | Gravity.LEFT;
        try {
            wm.addView(root, lp);
        } catch (Throwable ignored) {
        }
        open();
    }

    // ---------- 内容 ----------

    /** 主题色改了之后，已经开着的面板也要跟着换底。 */
    public void refreshTheme() {
        if (panel != null) {
            panelBg = islandBg();
            panel.setBackground(panelBg);
        }
    }

    private LinearLayout basePanel() {
        LinearLayout v = new LinearLayout(ctx);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(Ui.dp(ctx, 20), Ui.dp(ctx, 18), Ui.dp(ctx, 20), Ui.dp(ctx, 20));
        panelBg = islandBg();
        v.setBackground(panelBg);
        v.setElevation(Ui.dp(ctx, 16));
        return v;
    }

    private int mixColor(int a, int b, float k) {
        int ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        return 0xFF000000 | ((int) (ar + (br - ar) * k) << 16)
                | ((int) (ag + (bg - ag) * k) << 8) | (int) (ab + (bb - ab) * k);
    }

    /** 面板底色直接取岛上的自定义主色、第二色、渐变和透明度，两边是一套皮。 */
    private GradientDrawable islandBg() {
        int accent = Prefs.color(ctx);
        String custom = Prefs.customColor(ctx);
        if (custom != null && custom.length() > 0) {
            try {
                accent = android.graphics.Color.parseColor(
                        custom.startsWith("#") ? custom : "#" + custom);
            } catch (Throwable ignored) {
            }
        }
        int c1 = mixColor(accent, 0xFF08090A, 0.55f);
        int c2 = mixColor(accent, 0xFF000000, 0.35f);
        String custom2 = Prefs.customColor2(ctx);
        if (custom2 != null && custom2.length() > 0) {
            try {
                c2 = android.graphics.Color.parseColor(
                        custom2.startsWith("#") ? custom2 : "#" + custom2);
                c2 = mixColor(c2, 0xFF000000, 0.35f);
            } catch (Throwable ignored) {
            }
        }
        float a = Math.max(0.3f, Math.min(1f, Prefs.bgAlpha(ctx) / 100f));
        int alpha = (int) (255 * a);
        GradientDrawable d;
        if (Prefs.gradient(ctx)) {
            d = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{(c1 & 0x00FFFFFF) | (alpha << 24),
                            (c2 & 0x00FFFFFF) | (alpha << 24)});
        } else {
            d = new GradientDrawable();
            d.setColor((c1 & 0x00FFFFFF) | (alpha << 24));
        }
        d.setCornerRadius(Ui.dp(ctx, 28));
        return d;
    }

    private String lastKind;

    private void buildDetail(String kind, String title, String sub, String source) {
        lastKind = kind;
        lastTitle = title;
        lastSub = sub;
        lastSource = source;
        panel = basePanel();

        LinearLayout head = new LinearLayout(ctx);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout icon = new FrameLayout(ctx);
        GradientDrawable ib = new GradientDrawable();
        ib.setShape(GradientDrawable.OVAL);
        ib.setColor(0xFF1E2A27);
        icon.setBackground(ib);
        GlyphView g = new GlyphView(ctx);
        g.setGlyph("notif".equals(kind) ? GlyphView.BELL : GlyphView.MUSIC);
        g.setTint(0xFF9FE9CF);
        icon.addView(g, new FrameLayout.LayoutParams(
                Ui.dp(ctx, 24), Ui.dp(ctx, 24), Gravity.CENTER));
        head.addView(icon, new LinearLayout.LayoutParams(
                Ui.dp(ctx, 46), Ui.dp(ctx, 46)));

        LinearLayout texts = new LinearLayout(ctx);
        texts.setOrientation(LinearLayout.VERTICAL);
        Ui.pad(texts, ctx, 12, 0, 0, 0);
        TextView src = Ui.tv(ctx, source == null ? "" : source, 11.5f, 0xFF8FB6A8);
        TextView t1 = Ui.tv(ctx, title == null ? "" : title, 16, 0xFFF2FBF8, true);
        TextView t2 = Ui.tv(ctx, sub == null ? "" : sub, 12, 0xFFB9D8CD);
        texts.addView(src);
        texts.addView(t1);
        texts.addView(t2);
        head.addView(texts, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        panel.addView(head);

        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        Ui.pad(row, ctx, 0, 14, 0, 0);
        if ("music".equals(kind)) {
            row.addView(button("播放/暂停", "music_toggle"),
                    new LinearLayout.LayoutParams(0, Ui.dp(ctx, 40), 1f));
            LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(
                    0, Ui.dp(ctx, 40), 1f);
            lp2.leftMargin = Ui.dp(ctx, 10);
            row.addView(button("下一首", "music_next"), lp2);
        } else {
            row.addView(button("打开应用", "notif_open"),
                    new LinearLayout.LayoutParams(0, Ui.dp(ctx, 40), 1f));
            LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(
                    0, Ui.dp(ctx, 40), 1f);
            lp2.leftMargin = Ui.dp(ctx, 10);
            row.addView(button("收起", "close_sheet"), lp2);
        }
        panel.addView(row);
        if ("music".equals(kind)) {
            LinearLayout nav = new LinearLayout(ctx);
            nav.setOrientation(LinearLayout.HORIZONTAL);
            nav.setGravity(Gravity.CENTER_VERTICAL);
            Ui.pad(nav, ctx, 0, 8, 0, 0);
            TextView hint = Ui.tv(ctx, "向左滑，或点右边按钮", 11, 0xFF6E8C82);
            nav.addView(hint, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView next = arrow("›");
            next.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showPlayerPage(1);
                }
            });
            nav.addView(next);
            panel.addView(nav);
            hapticPage = true;
        }
    }

    /** 音乐详情向右滑：换成一块完整的播放页，右上角写着是哪个软件在放。 */
    private void showPlayerPage(int dir) {
        if (root == null || panel == null) return;
        final FrameLayout page = new FrameLayout(ctx);
        page.setTag("playerPage");
        playerPageOpen = true;
        currentPage = "music";
        // 底图沿用面板那一块，切页时只有里面的字换，底不换
        try {
            page.setBackground(panel.getBackground() == null ? null
                    : panel.getBackground().getConstantState().newDrawable().mutate());
        } catch (Throwable ignored) {
        }
        page.setScaleX(0.96f);
        page.setScaleY(0.97f);

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                pageW(), pageH());
        lp.leftMargin = pageLeft();
        lp.topMargin = pageTop();
        root.addView(page, lp);
        page.bringToFront();

        // 先把旧页拍成一张图，往右滑出去；新页的字从左边进来
        android.graphics.Bitmap shot = null;
        try {
            int pw = panel.getWidth(), ph = panel.getHeight();
            if (pw > 0 && ph > 0) {
                shot = android.graphics.Bitmap.createBitmap(pw, ph,
                        android.graphics.Bitmap.Config.ARGB_8888);
                panel.draw(new Canvas(shot));
            }
        } catch (Throwable ignored) {
        }
        if (shot != null) {
            android.widget.ImageView old = new android.widget.ImageView(ctx);
            old.setScaleType(android.widget.ImageView.ScaleType.FIT_XY);
            old.setImageBitmap(shot);
            page.addView(old, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            old.animate().translationX(-dir * (page.getWidth() > 0 ? page.getWidth() * 0.3f
                            : Ui.dp(ctx, 120)))
                    .scaleX(1.03f).scaleY(1.02f)
                    .alpha(0f).setDuration(420)
                    .setInterpolator(new DecelerateInterpolator(1.2f))
                    .withEndAction(new Runnable() {
                        @Override
                        public void run() {
                            page.removeView(old);
                        }
                    }).start();
        }
        panel.setVisibility(View.INVISIBLE);

        LinearLayout col = new LinearLayout(ctx);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(Ui.dp(ctx, 18), Ui.dp(ctx, 16), Ui.dp(ctx, 18), Ui.dp(ctx, 16));
        page.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        col.setAlpha(0f);
        col.setTranslationX(dir > 0 ? Ui.dp(ctx, 90) : -Ui.dp(ctx, 90));
        col.animate().alpha(1f).translationX(0).setStartDelay(140).setDuration(460)
                .setInterpolator(new DecelerateInterpolator(1.3f)).start();

        LinearLayout bar = new LinearLayout(ctx);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = arrow("‹");
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closePlayerPage(-1);
            }
        });
        bar.addView(back);
        TextView backLabel = Ui.tv(ctx, "播放页", 11, 0xFF8FB6A8);
        Ui.pad(backLabel, ctx, 6, 0, 0, 0);
        bar.addView(backLabel, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView src = Ui.tv(ctx, lastSource == null ? "" : lastSource, 11.5f, 0xFF8FB6A8);
        src.setGravity(Gravity.END);
        playerSrcText = src;
        bar.addView(src);
        col.addView(bar);

        playerCoverHost = new FrameLayout(ctx);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                Ui.dp(ctx, landscape() ? 84 : 148),
                Ui.dp(ctx, landscape() ? 84 : 148));
        dlp.topMargin = Ui.dp(ctx, 16);
        dlp.gravity = Gravity.CENTER_HORIZONTAL;
        fillCover();
        col.addView(playerCoverHost, dlp);

        // 播放进度：可拖动，1 秒刷新一次
        LinearLayout prog = new LinearLayout(ctx);
        prog.setOrientation(LinearLayout.HORIZONTAL);
        prog.setGravity(Gravity.CENTER_VERTICAL);
        Ui.pad(prog, ctx, 0, 14, 0, 0);
        final TextView now = Ui.tv(ctx, fmt(pos), 11, 0xFF8FB6A8);
        playerNowText = now;
        prog.addView(now);
        final SeekBar progressBar = new SeekBar(ctx);
        playerBar = progressBar;
        progressBar.setMax(1000);
        int startP = dur > 0 ? (int) (pos * 1000 / dur) : 0;
        progressBar.setProgress(Math.max(0, Math.min(1000, startP)));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                0, Ui.dp(ctx, 30), 1f);
        blp.leftMargin = Ui.dp(ctx, 8);
        blp.rightMargin = Ui.dp(ctx, 8);
        prog.addView(progressBar, blp);
        final TextView end = Ui.tv(ctx, dur > 0 ? fmt(dur) : "--:--", 11, 0xFF8FB6A8);
        playerEndText = end;
        prog.addView(end);
        playerHandler = new android.os.Handler(android.os.Looper.getMainLooper());
        final Runnable refresh = new Runnable() {
            @Override
            public void run() {
                if (!playerPageOpen) return;
                if (dur > 0) {
                    if (!progressBar.isPressed()) {
                        progressBar.setProgress((int) Math.min(1000, pos * 1000 / dur));
                    }
                    now.setText(fmt(pos));
                    end.setText(fmt(dur));
                }
                playerHandler.postDelayed(this, 1000);
            }
        };
        playerRefresh = refresh;
        playerHandler.post(refresh);
        progressBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar sb, int v, boolean user) {
                if (dur > 0) now.setText(fmt((long) (v * dur / 1000)));
            }
            public void onStartTrackingTouch(SeekBar sb) {}
            public void onStopTrackingTouch(SeekBar sb) {
                if (dur > 0) {
                    seekToMs = (long) (sb.getProgress() * dur / 1000);
                    pos = seekToMs;
                    now.setText(fmt(pos));
                    host.onAction("music_seek");
                }
            }
        });
        col.addView(prog);
        playerHandler.postDelayed(refresh, 1000);

        if (lastTitle == null || lastTitle.length() == 0) lastTitle = mTitle;
        if (lastSub == null || lastSub.length() == 0) lastSub = mArtist;
        if (lastSource == null || lastSource.length() == 0) lastSource = mSource;
        playerTitle = new MarqueeText(ctx, 17, 0xFFF2FBF8, true);
        playerTitle.setText(lastTitle == null ? "" : lastTitle);
        playerTitle.setPadding(0, Ui.dp(ctx, 16), 0, Ui.dp(ctx, 2));
        col.addView(playerTitle, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(ctx, 30)));
        playerArtist = new MarqueeText(ctx, 12.5f, 0xFFB9D8CD, false);
        playerArtist.setText(lastSub == null ? "" : lastSub);
        col.addView(playerArtist, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(ctx, 22)));

        LinearLayout acts = new LinearLayout(ctx);
        acts.setOrientation(LinearLayout.HORIZONTAL);
        Ui.pad(acts, ctx, 0, 18, 0, 0);
        acts.addView(iconButton(PlayerIcon.PREV, "上一首", "music_prev"),
                new LinearLayout.LayoutParams(0, Ui.dp(ctx, 48), 1f));
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, Ui.dp(ctx, 48), 1f);
        final PlayerIcon playBtn = new PlayerIcon(ctx, mPlaying ? PlayerIcon.PAUSE : PlayerIcon.PLAY);
        playerPlayIcon = playBtn;
        playBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.animate().scaleX(1.08f).scaleY(1.08f).setDuration(100)
                        .withEndAction(new Runnable() {
                            @Override
                            public void run() {
                                v.animate().scaleX(1f).scaleY(1f).setDuration(160).start();
                            }
                        }).start();
                playBtn.type = playBtn.type == PlayerIcon.PLAY ? PlayerIcon.PAUSE : PlayerIcon.PLAY;
                playBtn.invalidate();
                host.onAction("music_toggle");
            }
        });
        acts.addView(playBtn, lp2);
        LinearLayout.LayoutParams lp3 = new LinearLayout.LayoutParams(0, Ui.dp(ctx, 48), 1f);
        acts.addView(iconButton(PlayerIcon.NEXT, "下一首", "music_next"), lp3);
        col.addView(acts);

        // 歌词/字幕：播放器愿意给就有，不给就明说，不编假歌词
        playerLyric = Ui.tv(ctx, "", 12.5f, 0xFFCFE9E0);
        playerLyric.setGravity(Gravity.CENTER);
        playerLyric.setLineSpacing(Ui.dp(ctx, 3), 1f);
        Ui.pad(playerLyric, ctx, 6, 14, 6, 0);
        applyLyric(mLyrics);
        col.addView(playerLyric, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout extra = new LinearLayout(ctx);
        extra.setOrientation(LinearLayout.HORIZONTAL);
        extra.setGravity(Gravity.CENTER);
        Ui.pad(extra, ctx, 0, 10, 0, 0);
        final PlayerIcon like = new PlayerIcon(ctx, PlayerIcon.HEART);
        LinearLayout.LayoutParams likeLp = new LinearLayout.LayoutParams(
                Ui.dp(ctx, 40), Ui.dp(ctx, 34));
        likeLp.leftMargin = Ui.dp(ctx, 6);
        likeLp.rightMargin = Ui.dp(ctx, 6);
        like.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                like.filled = !like.filled;
                like.invalidate();
                host.onAction("music_like");
                v.animate().scaleX(1.06f).scaleY(1.06f).setDuration(120)
                        .withEndAction(new Runnable() {
                            @Override
                            public void run() {
                                v.animate().scaleX(1f).scaleY(1f).setDuration(220).start();
                            }
                        }).start();
            }
        });
        extra.addView(like, likeLp);
        col.addView(extra);

        // 右下角：左右各一颗，点按同样能翻页
        LinearLayout pager = new LinearLayout(ctx);
        pager.setOrientation(LinearLayout.HORIZONTAL);
        pager.setGravity(Gravity.CENTER);
        Ui.pad(pager, ctx, 0, 12, 0, 0);
        TextView prev = Ui.tv(ctx, "‹ 详情页", 11.5f, 0xFF8FB6A8);
        prev.setPadding(Ui.dp(ctx, 10), Ui.dp(ctx, 4), Ui.dp(ctx, 10), Ui.dp(ctx, 4));
        prev.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closePlayerPage(-1);
            }
        });
        pager.addView(prev);
        View dot1 = new View(ctx);
        GradientDrawable d1 = new GradientDrawable();
        d1.setShape(GradientDrawable.OVAL);
        d1.setColor(0xFF3A4A45);
        dot1.setBackground(d1);
        LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(
                Ui.dp(ctx, 5), Ui.dp(ctx, 5));
        dl.leftMargin = Ui.dp(ctx, 10);
        pager.addView(dot1, dl);
        View dot2 = new View(ctx);
        GradientDrawable d2 = new GradientDrawable();
        d2.setShape(GradientDrawable.OVAL);
        d2.setColor(0xFF16E0A6);
        dot2.setBackground(d2);
        LinearLayout.LayoutParams dl2 = new LinearLayout.LayoutParams(
                Ui.dp(ctx, 5), Ui.dp(ctx, 5));
        dl2.leftMargin = Ui.dp(ctx, 4);
        pager.addView(dot2, dl2);
        col.addView(pager);

        if (landscape()) reflowPlayerWide(page, col, dir);
        page.animate().scaleX(1f).scaleY(1f).setDuration(560)
                .setInterpolator(new OvershootInterpolator(1.25f)).start();
    }

    /** 横屏播放页：左边封面，右边标题/进度/按钮/歌词，不再上下堆。 */
    private void reflowPlayerWide(FrameLayout page, LinearLayout col, int dir) {
        try {
            col.animate().cancel();
            page.removeView(col);
            LinearLayout outer = new LinearLayout(ctx);
            outer.setOrientation(LinearLayout.HORIZONTAL);
            outer.setGravity(Gravity.CENTER_VERTICAL);
            Ui.pad(outer, ctx, 14, 10, 14, 10);
            page.addView(outer, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            LinearLayout left = new LinearLayout(ctx);
            left.setOrientation(LinearLayout.VERTICAL);
            left.setGravity(Gravity.CENTER);
            LinearLayout right = new LinearLayout(ctx);
            right.setOrientation(LinearLayout.VERTICAL);
            Ui.pad(right, ctx, 10, 0, 0, 0);

            android.view.View cover = playerCoverHost;
            for (int i = col.getChildCount() - 1; i >= 0; i--) {
                View ch = col.getChildAt(i);
                if (ch == cover) continue;
                col.removeView(ch);
                right.addView(ch, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            if (cover != null) {
                col.removeView(cover);
                int side = Math.min(Ui.dp(ctx, 132),
                        Math.max(Ui.dp(ctx, 84), (screenH - Ui.dp(ctx, 90))));
                left.addView(cover, new LinearLayout.LayoutParams(side, side));
            }
            outer.addView(left, new LinearLayout.LayoutParams(
                    Ui.dp(ctx, 150), ViewGroup.LayoutParams.WRAP_CONTENT));
            outer.addView(right, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            // 歌词在右手栏里占剩余的竖高，避免被挤没
            outer.getLayoutParams().height = ViewGroup.LayoutParams.MATCH_PARENT;

            outer.setAlpha(0f);
            outer.setTranslationX(dir > 0 ? Ui.dp(ctx, 60) : -Ui.dp(ctx, 60));
            outer.animate().alpha(1f).translationX(0).setDuration(380)
                    .setInterpolator(new DecelerateInterpolator(1.3f)).start();
        } catch (Throwable ignored) {
            // 失败就保持原来的竖排，不至于整页空白
        }
    }

    /** 根容器接住横向滑动：滑过一半就翻到播放页，横滑不会被里面的控件吃掉。 */
    private class SwipeRoot extends FrameLayout {
        private float downX, downY;
        private boolean dragging;

        SwipeRoot(Context c) {
            super(c);
        }

        @Override
        public boolean onInterceptTouchEvent(android.view.MotionEvent e) {
            if (!playerPageOpen && !devicePageOpen && !timerPageOpen
                    && pageOrder().size() <= 1) {
                return super.onInterceptTouchEvent(e);
            }
            if (e.getAction() == android.view.MotionEvent.ACTION_DOWN) {
                downX = e.getRawX();
                downY = e.getRawY();
                dragging = false;
            } else if (e.getAction() == android.view.MotionEvent.ACTION_MOVE) {
                float dx = e.getRawX() - downX;
                float dy = e.getRawY() - downY;
                if (Math.abs(dx) > Ui.dp(ctx, 18) && Math.abs(dx) > Math.abs(dy) * 1.15f) {
                    dragging = true;
                    return true;
                }
            }
            return super.onInterceptTouchEvent(e);
        }

        @Override
        public boolean onTouchEvent(android.view.MotionEvent e) {
            if (e.getAction() == android.view.MotionEvent.ACTION_UP) {
                float dx = e.getRawX() - downX;
                float dy = e.getRawY() - downY;
                if (Math.abs(dx) > Ui.dp(ctx, 40) && Math.abs(dx) > Math.abs(dy) * 1.05f) {
                    if (devicePageOpen) {
                        closeDevicePage();
                    } else {
                        swipeToNeighbor(dx < 0 ? -1 : 1);
                    }
                    return true;
                }
            }
            return dragging || super.onTouchEvent(e);
        }
    }

    /** 长按 WiFi / 蓝牙：从下方推上来一页，内容和系统里那一页对得上。 */
    private void showDevicePage(String kind) {
        if (root == null || panel == null) return;
        closeDevicePage();
        devicePageKind = kind;
        devicePageOpen = true;
        final FrameLayout page = new FrameLayout(ctx);
        page.setTag("devicePage");
        try {
            page.setBackground(panel.getBackground() == null ? null
                    : panel.getBackground().getConstantState().newDrawable().mutate());
        } catch (Throwable ignored) {
        }
        page.setAlpha(0f);
        page.setTranslationY(Ui.dp(ctx, 160));

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                pageW(), pageH());
        lp.leftMargin = pageLeft();
        lp.topMargin = pageTop();
        root.addView(page, lp);
        page.bringToFront();

        LinearLayout col = new LinearLayout(ctx);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(Ui.dp(ctx, 20), Ui.dp(ctx, 16), Ui.dp(ctx, 20), Ui.dp(ctx, 16));
        page.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout bar = Ui.row(ctx);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = arrow("‹");
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeDevicePage();
            }
        });
        bar.addView(back);
        bar.addView(Ui.tv(ctx, "wifi".equals(kind) ? "WiFi" : "蓝牙", 14, 0xFFF2FBF8, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(bar);

        ScrollView sv = new ScrollView(ctx);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout list = Ui.col(ctx);
        Ui.pad(list, ctx, 0, 12, 0, 0);
        if ("wifi".equals(kind)) buildWifiList(list);
        else buildBtList(list);
        sv.addView(list, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        col.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        panel.setVisibility(View.INVISIBLE);
        if (!"wifi".equals(kind)) registerBtDiscovery();
        requestPermsIfNeeded(kind);
        page.setScaleX(0.955f);
        page.setScaleY(0.965f);
        page.animate().alpha(1f).translationY(0).scaleX(1f).scaleY(1f)
                .setDuration(460).setInterpolator(new OvershootInterpolator(1.15f)).start();
    }

    private void closeDevicePage() {
        View page = root != null ? root.findViewWithTag("devicePage") : null;
        if (page == null) {
            devicePageOpen = false;
            return;
        }
        unregisterBtDiscovery();
        final View p = page;
        p.animate().translationY(Ui.dp(ctx, 160)).alpha(0f).scaleX(0.94f).scaleY(0.95f)
                .setDuration(360).setInterpolator(new OvershootInterpolator(0.9f))
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        root.removeView(p);
                        devicePageOpen = false;
                        devicePageKind = null;
                        if (!playerPageOpen) panel.setVisibility(View.VISIBLE);
                        for (int i = 0; i < panel.getChildCount(); i++) {
                            View ch = panel.getChildAt(i);
                            ch.setAlpha(0f);
                            ch.setTranslationY(Ui.dp(ctx, 24));
                            ch.animate().alpha(1f).translationY(0)
                                    .setStartDelay(80 + i * 16L).setDuration(360)
                                    .setInterpolator(new DecelerateInterpolator(1.3f)).start();
                        }
                    }
                }).start();
    }

    /** WiFi 页：当前连接 + 扫描到的网络，点一下就是系统那一套连接流程。 */
    private void buildWifiList(LinearLayout list) {
        android.net.wifi.WifiManager wm = (android.net.wifi.WifiManager)
                ctx.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
        String ssid = null;
        try {
            ssid = wm.getConnectionInfo().getSSID();
            if (ssid != null) ssid = ssid.replace("\"", "").trim();
        } catch (Throwable ignored) {
        }
        LinearLayout top = Ui.row(ctx);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(Ui.tv(ctx, ssid != null && ssid.length() > 0
                ? "已连接：" + ssid : "当前没有连接 WiFi", 13, 0xFF9FE9CF, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView refresh = Ui.tv(ctx, "刷新", 11.5f, 0xFF9FE9CF);
        refresh.setPadding(Ui.dp(ctx, 10), Ui.dp(ctx, 4), Ui.dp(ctx, 4), Ui.dp(ctx, 4));
        refresh.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                list.removeAllViews();
                buildWifiList(list);
            }
        });
        top.addView(refresh);
        list.addView(top);

        java.util.List<android.net.wifi.ScanResult> results = null;
        try {
            results = wm.getScanResults();
        } catch (Throwable ignored) {
        }
        if (results == null || results.isEmpty()) {
            list.addView(Ui.tv(ctx, "系统没有把扫描结果交给这个应用（需要定位权限），"
                    + "可以点下面的按钮进系统 WiFi 页去连。", 12.5f, 0xFF8FB6A8));
            TextView sys = deviceRow("打开系统 WiFi 设置");
            sys.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    openPanelOr("android.settings.panel.action.WIFI");
                }
            });
            list.addView(sys);
            return;
        }
        java.util.TreeMap<String, android.net.wifi.ScanResult> uniq =
                new java.util.TreeMap<>();
        for (android.net.wifi.ScanResult r : results) {
            String s = r.SSID == null ? "" : r.SSID.trim();
            if (s.length() == 0) continue;
            if (!uniq.containsKey(s) || uniq.get(s).level < r.level) uniq.put(s, r);
        }
        for (android.net.wifi.ScanResult r : uniq.values()) {
            final String name = r.SSID;
            boolean open = r.capabilities != null
                    && !r.capabilities.contains("WPA") && !r.capabilities.contains("WEP");
            String cap = (open ? "开放网络" : "加密网络") + "   信号 " + r.level + " dBm";
            TextView row = deviceRow(name + "   " + cap);
            final boolean isOpen = open;
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (!isOpen) {
                        askWifiPassword(name);
                        return;
                    }
                    if (connectWifi(name, "")) {
                        Tr.toast(ctx, "正在连接 " + name,
                                android.widget.Toast.LENGTH_SHORT).show();
                    } else {
                        openPanelOr("android.settings.panel.action.WIFI");
                    }
                }
            });
            list.addView(row);
        }
    }

    private TextView deviceRow(String text) {
        TextView t = Ui.tv(ctx, text, 13, 0xFFF2FBF8);
        t.setPadding(Ui.dp(ctx, 14), Ui.dp(ctx, 14), Ui.dp(ctx, 14), Ui.dp(ctx, 14));
        GradientDrawable rowBg = new GradientDrawable();
        rowBg.setColor(0x2216E0A6);
        rowBg.setCornerRadius(Ui.dp(ctx, 12));
        t.setBackground(rowBg);
        return t;
    }

    /** 开放网络直接用 specifier 请求；系统会弹一次确认，不会偷偷连。 */
    /** 加密网络：先在面板里输密码，再走系统的一次连接确认。 */
    private void askWifiPassword(final String ssid) {
        final android.widget.EditText input = new TrEditText(ctx);
        input.setHint("WiFi 密码");
        input.setSingleLine(true);
        input.setTextSize(14);
        input.setPadding(Ui.dp(ctx, 12), Ui.dp(ctx, 10), Ui.dp(ctx, 12), Ui.dp(ctx, 10));
        android.app.AlertDialog.Builder b = new android.app.AlertDialog.Builder(ctx);
        b.setTitle("连接 " + ssid);
        b.setView(input);
        b.setPositiveButton("连接", new android.content.DialogInterface.OnClickListener() {
            @Override
            public void onClick(android.content.DialogInterface d, int which) {
                String pwd = input.getText() == null ? "" : input.getText().toString();
                if (pwd.length() < 8) {
                    Tr.toast(ctx, "密码至少 8 位",
                            android.widget.Toast.LENGTH_SHORT).show();
                    return;
                }
                if (connectWifi(ssid, pwd)) {
                    Tr.toast(ctx, "正在连接 " + ssid,
                            android.widget.Toast.LENGTH_SHORT).show();
                } else {
                    Tr.toast(ctx, "这个系统不支持直接连，已打开 WiFi 设置",
                            android.widget.Toast.LENGTH_SHORT).show();
                    openPanelOr("android.settings.panel.action.WIFI");
                }
            }
        });
        b.setNegativeButton("取消", null);
        android.app.AlertDialog dlg = b.create();
        if (dlg.getWindow() != null) {
            dlg.getWindow().setType(android.view.WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY);
        }
        dlg.show();
    }

    private boolean connectWifi(String ssid, String pwd) {
        if (Build.VERSION.SDK_INT < 29) return false;
        try {
            android.net.wifi.WifiNetworkSpecifier.Builder sb =
                    new android.net.wifi.WifiNetworkSpecifier.Builder().setSsid(ssid);
            if (pwd != null && pwd.length() > 0) {
                sb.setWpa2Passphrase(pwd);
            }
            android.net.NetworkRequest req = new android.net.NetworkRequest.Builder()
                    .addTransportType(android.net.NetworkCapabilities.TRANSPORT_WIFI)
                    .setNetworkSpecifier(sb.build()).build();
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager)
                    ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
            cm.requestNetwork(req, new android.net.ConnectivityManager.NetworkCallback() {
                @Override
                public void onAvailable(android.net.Network network) {
                    wifiRequestNetwork = network;
                }
            });
            return true;
        } catch (Throwable e) {
            return false;
        }
    }

    private boolean connectOpenWifi(String ssid) {
        if (Build.VERSION.SDK_INT < 29) return false;
        try {
            android.net.wifi.WifiNetworkSpecifier spec =
                    new android.net.wifi.WifiNetworkSpecifier.Builder()
                            .setSsid(ssid).build();
            android.net.NetworkRequest req = new android.net.NetworkRequest.Builder()
                    .addTransportType(android.net.NetworkCapabilities.TRANSPORT_WIFI)
                    .setNetworkSpecifier(spec).build();
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager)
                    ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
            cm.requestNetwork(req, new android.net.ConnectivityManager.NetworkCallback() {
                @Override
                public void onAvailable(android.net.Network network) {
                    wifiRequestNetwork = network;
                }
            });
            return true;
        } catch (Throwable e) {
            return false;
        }
    }

    /** 蓝牙页：已配对设备列表，点一下进系统蓝牙页去做连接/配对。 */
    private void buildBtList(LinearLayout list) {
        android.bluetooth.BluetoothAdapter ba = android.bluetooth.BluetoothAdapter.getDefaultAdapter();
        boolean on = ba != null && ba.isEnabled();
        list.addView(Ui.tv(ctx, on ? "蓝牙已开启" : "蓝牙未开启", 13,
                on ? 0xFF9FE9CF : 0xFF8FB6A8, true));
        btListHost = list;
        TextView scan = deviceRow("搜索附近的设备");
        scan.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                requestPermsIfNeeded("bt");
                try {
                    android.bluetooth.BluetoothAdapter a =
                            android.bluetooth.BluetoothAdapter.getDefaultAdapter();
                    if (a == null || !a.isEnabled()) {
                        Tr.toast(ctx, "先把蓝牙打开",
                                android.widget.Toast.LENGTH_SHORT).show();
                        return;
                    }
                    a.startDiscovery();
                    Tr.toast(ctx, "正在搜索，附近设备会出现在下面",
                            android.widget.Toast.LENGTH_SHORT).show();
                } catch (Throwable t) {
                    Tr.toast(ctx, "没有蓝牙权限",
                            android.widget.Toast.LENGTH_SHORT).show();
                }
            }
        });
        list.addView(scan);
        java.util.Set<android.bluetooth.BluetoothDevice> bonded = null;
        try {
            bonded = ba == null ? null : ba.getBondedDevices();
        } catch (Throwable ignored) {
        }
        if (bonded == null || bonded.isEmpty()) {
            list.addView(Ui.tv(ctx, "还没有已配对的设备，进系统蓝牙页搜索并配对。",
                    12.5f, 0xFF8FB6A8));
        } else {
            for (android.bluetooth.BluetoothDevice d : bonded) {
                String n;
                try { n = d.getName(); } catch (Throwable e) { n = d.getAddress(); }
                TextView row = deviceRow(n == null ? d.getAddress() : n);
                row.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        openPanelOr(Settings.ACTION_BLUETOOTH_SETTINGS);
                    }
                });
                list.addView(row);
            }
        }
        TextView sys = deviceRow("打开系统蓝牙设置");
        sys.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openPanelOr(Settings.ACTION_BLUETOOTH_SETTINGS);
            }
        });
        list.addView(sys);
    }

    private void registerBtDiscovery() {
        unregisterBtDiscovery();
        btReceiver = new android.content.BroadcastReceiver() {
            @Override
            public void onReceive(android.content.Context c, android.content.Intent i) {
                if (!android.bluetooth.BluetoothDevice.ACTION_FOUND.equals(i.getAction())) return;
                final android.bluetooth.BluetoothDevice d = i.getParcelableExtra(
                        android.bluetooth.BluetoothDevice.EXTRA_DEVICE);
                if (d == null || btListHost == null) return;
                String n;
                try { n = d.getName(); } catch (Throwable e) { n = null; }
                final String show = n == null || n.length() == 0 ? d.getAddress() : n;
                TextView row = deviceRow(show);
                row.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        try {
                            if (d.getBondState() != android.bluetooth.BluetoothDevice.BOND_BONDED) {
                                d.createBond();
                                Tr.toast(ctx, "正在配对 " + show,
                                        android.widget.Toast.LENGTH_SHORT).show();
                            } else {
                                openPanelOr(Settings.ACTION_BLUETOOTH_SETTINGS);
                            }
                        } catch (Throwable t) {
                            Tr.toast(ctx, "配对失败，去系统蓝牙页试试",
                                    android.widget.Toast.LENGTH_SHORT).show();
                        }
                    }
                });
                btListHost.addView(row);
            }
        };
        try {
            android.content.IntentFilter filter = new android.content.IntentFilter(
                    android.bluetooth.BluetoothDevice.ACTION_FOUND);
            if (Build.VERSION.SDK_INT >= 33) {
                // Android 13+ 动态注册非系统广播必须显式声明可见性；系统蓝牙广播仍会送达。
                ctx.registerReceiver(btReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
            } else {
                ctx.registerReceiver(btReceiver, filter);
            }
        } catch (Throwable ignored) {
        }
    }

    private void unregisterBtDiscovery() {
        if (btReceiver != null) {
            try { ctx.unregisterReceiver(btReceiver); } catch (Throwable ignored) { }
            btReceiver = null;
        }
    }

    /** 页面统一用面板最终几何；面板还没测量完时也居中，避免刚打开时错位。 */
    private int pageW() {
        return panel != null && panel.getWidth() > 0 ? panel.getWidth() : targetW;
    }
    private int pageH() {
        return panel != null && panel.getHeight() > 0 ? panel.getHeight() : targetH;
    }
    private int pageLeft() {
        return panel != null && panel.getWidth() > 0 ? panel.getLeft()
                : Math.max(0, (screenW - targetW) / 2);
    }
    private int pageTop() {
        return panel != null && panel.getHeight() > 0 ? panel.getTop() : targetTop;
    }

    /** 现在有哪几页：快捷页永远有；有计时就插到中间；有歌才有播放页。 */
    private java.util.List<String> pageOrder() {
        java.util.ArrayList<String> order = new java.util.ArrayList<>();
        order.add("quick");
        if (hasRunningTimers()) order.add("timer");
        if (callRinging()) order.add("call");   // 来电页排在计时后面
        if (hapticPage && "music".equals(lastKind)) order.add("music");
        if (hasTasks()) order.add("task");
        return order;
    }

    /** 来电时点开岛，第一眼就是来电页，不用先看到快捷页再滑过去。 */
    private void maybeOpenCallPage() {
        if (panel == null || root == null) return;
        if (!callRinging()) return;
        showCallPage(1);
    }

    private boolean callRinging() {
        try {
            android.telephony.TelephonyManager tm = (android.telephony.TelephonyManager)
                    ctx.getSystemService(Context.TELEPHONY_SERVICE);
            return tm != null
                    && tm.getCallState() == android.telephony.TelephonyManager.CALL_STATE_RINGING;
        } catch (Throwable t) {
            return false;
        }
    }

    /** 方向按用户要求反过来：手指往右滑，下一张从右边进来；往左滑，上一张从左边进来。 */
    private void swipeToNeighbor(int delta) {
        java.util.List<String> order = pageOrder();
        if (order.size() <= 1) return;
        int idx = order.indexOf(currentPage);
        if (idx < 0) idx = 0;
        String target = order.get((idx + delta + order.size()) % order.size());
        if (target.equals(currentPage)) return;
        goPage(target, delta);
    }

    private void goPage(String target, int dir) {
        if ("quick".equals(target)) {
            if (playerPageOpen) closePlayerPage(dir);
            else if (timerPageOpen) closeTimerPage(dir);
            else if (callPageOpen) closeCallPage(dir);
            else if (taskPageOpen) closeTaskPage(dir);
            return;
        }
        if (playerPageOpen) closePlayerPage(dir);
        if (timerPageOpen) closeTimerPage(dir);
        if (callPageOpen) closeCallPage(dir);
        if (taskPageOpen) closeTaskPage(dir);
        if ("music".equals(target)) showPlayerPage(dir);
        else if ("timer".equals(target)) showTimerPage(dir);
        else if ("call".equals(target)) showCallPage(dir);
        else if ("task".equals(target)) showTaskPage(dir);
    }

    private boolean timerPageOpen;
    private boolean taskPageOpen;

    private boolean hasTasks() {
        return IslandPageStore.get(ctx) != null;
    }

    private boolean hasRunningTimers() {
        try {
            String raw = ctx.getSharedPreferences("timers", Context.MODE_PRIVATE)
                    .getString("list", "");
            if (raw == null || raw.trim().length() == 0) return false;
            for (String part : raw.split(";")) {
                if (part.trim().length() == 0) continue;
                String[] f = part.split(",", -1);
                if (f.length < 6) continue;
                if ("1".equals(f[4])) {
                    long end = Long.parseLong(f[2]);
                    if (end > System.currentTimeMillis()) return true;
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private boolean callPageOpen;

    private void showCallPage(int dir) {
        if (root == null || panel == null || callPageOpen) return;
        final FrameLayout page = new FrameLayout(ctx);
        page.setTag("callPage");
        callPageOpen = true;
        try {
            page.setBackground(panel.getBackground() == null ? null
                    : panel.getBackground().getConstantState().newDrawable().mutate());
        } catch (Throwable ignored) {
        }
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                pageW(), pageH());
        lp.leftMargin = pageLeft();
        lp.topMargin = pageTop();
        root.addView(page, lp);
        page.bringToFront();
        panel.setVisibility(View.INVISIBLE);
        currentPage = "call";
        page.setScaleX(0.96f);
        page.setScaleY(0.97f);
        page.setAlpha(0f);
        page.setTranslationX(dir > 0 ? Ui.dp(ctx, 72) : -Ui.dp(ctx, 72));
        page.animate().alpha(1f).translationX(0).scaleX(1f).scaleY(1f)
                .setDuration(420).setInterpolator(new DecelerateInterpolator(1.3f)).start();

        LinearLayout col = Ui.col(ctx);
        col.setPadding(Ui.dp(ctx, 20), Ui.dp(ctx, 14), Ui.dp(ctx, 20), Ui.dp(ctx, 14));
        page.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        col.setAlpha(0f);
        col.setTranslationX(dir > 0 ? Ui.dp(ctx, 36) : -Ui.dp(ctx, 36));
        col.animate().alpha(1f).translationX(0).setStartDelay(90).setDuration(360)
                .setInterpolator(new DecelerateInterpolator(1.3f)).start();

        LinearLayout bar = Ui.row(ctx);
        TextView back = arrow("‹");
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { closeCallPage(-1); }
        });
        bar.addView(back);
        bar.addView(Ui.tv(ctx, "来电", 14, 0xFFF2FBF8, true));
        col.addView(bar);

        col.addView(Ui.tv(ctx, "正在来电", 24, 0xFFF2FBF8, true));
        TextView sub = Ui.tv(ctx, "有电话打进来，接听或挂断", 12.5f, 0xFF8FB6A8);
        Ui.pad(sub, ctx, 0, 6, 0, 0);
        col.addView(sub);

        LinearLayout acts = Ui.row(ctx);
        Ui.pad(acts, ctx, 0, 18, 0, 0);
        TextView answer = Ui.tv(ctx, "接听", 15, 0xFF06251D, true);
        answer.setGravity(Gravity.CENTER);
        answer.setBackground(Ui.bg(ctx, 0xFF16E0A6, 24));
        answer.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                host.onAction("call_answer");
                closeCallPage(-1);
            }
        });
        acts.addView(answer, new LinearLayout.LayoutParams(0, Ui.dp(ctx, 46), 1f));
        TextView end = Ui.tv(ctx, "挂断", 15, 0xFFFFE8E8, true);
        end.setGravity(Gravity.CENTER);
        end.setBackground(Ui.bg(ctx, 0xFF3A2226, 24));
        end.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                host.onAction("call_end");
                closeCallPage(-1);
            }
        });
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(0, Ui.dp(ctx, 46), 1f);
        elp.leftMargin = Ui.dp(ctx, 10);
        acts.addView(end, elp);
        col.addView(acts);
    }

    private void closeCallPage(int dir) {
        View v = root != null ? root.findViewWithTag("callPage") : null;
        if (v == null) { callPageOpen = false; currentPage = "quick"; return; }
        final View p = v;
        callPageOpen = false;
        currentPage = "quick";
        panel.setVisibility(View.VISIBLE);
        for (int i = 0; i < panel.getChildCount(); i++) {
            View ch = panel.getChildAt(i);
            ch.setAlpha(0f);
            ch.setTranslationX(dir * Ui.dp(ctx, 90));
            ch.animate().alpha(1f).translationX(0)
                    .setStartDelay(100 + i * 16L).setDuration(400)
                    .setInterpolator(new DecelerateInterpolator(1.3f)).start();
        }
        p.animate().translationX(dir * Ui.dp(ctx, 140)).alpha(0f).scaleX(0.97f).scaleY(0.97f)
                .setDuration(320).setInterpolator(new OvershootInterpolator(0.9f))
                .withEndAction(new Runnable() {
                    @Override
                    public void run() { root.removeView(p); }
                }).start();
    }

    private void showTaskPage(int dir) {
        if (root == null || panel == null) return;
        final FrameLayout page = new FrameLayout(ctx);
        page.setTag("taskPage");
        taskPageOpen = true;
        try {
            page.setBackground(panel.getBackground() == null ? null
                    : panel.getBackground().getConstantState().newDrawable().mutate());
        } catch (Throwable ignored) {}
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                pageW(), pageH());
        lp.leftMargin = pageLeft();
        lp.topMargin = pageTop();
        root.addView(page, lp);
        page.bringToFront();
        panel.setVisibility(View.INVISIBLE);
        currentPage = "task";
        page.setScaleX(0.955f);
        page.setScaleY(0.965f);
        page.animate().scaleX(1f).scaleY(1f).setDuration(460)
                .setInterpolator(new OvershootInterpolator(1.15f)).start();

        LinearLayout col = Ui.col(ctx);
        col.setPadding(Ui.dp(ctx, 20), Ui.dp(ctx, 16), Ui.dp(ctx, 20), Ui.dp(ctx, 16));
        page.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        LinearLayout bar = Ui.row(ctx);
        TextView back = arrow("‹");
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { closeTaskPage(-1); }
        });
        bar.addView(back);
        String pageTitle = "任务";
        try {
            org.json.JSONObject cur = IslandPageStore.get(ctx);
            if (cur != null && cur.optString("title").length() > 0) pageTitle = cur.optString("title");
        } catch (Throwable ignored) {}
        bar.addView(Ui.tv(ctx, pageTitle, 14, 0xFFF2FBF8, true));
        col.addView(bar);

        LinearLayout list = Ui.col(ctx);
        Ui.pad(list, ctx, 0, 16, 0, 0);
        final TextView[] rows = new TextView[4];
        for (int i = 0; i < 4; i++) {
            rows[i] = Ui.tv(ctx, "", 13.5f, 0xFFF2FBF8);
            rows[i].setPadding(Ui.dp(ctx, 14), Ui.dp(ctx, 12), Ui.dp(ctx, 14), Ui.dp(ctx, 12));
            GradientDrawable g = new GradientDrawable();
            g.setColor(0x2216E0A6);
            g.setCornerRadius(Ui.dp(ctx, 12));
            rows[i].setBackground(g);
            rows[i].setVisibility(View.GONE);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.bottomMargin = Ui.dp(ctx, 8);
            list.addView(rows[i], rlp);
        }
        col.addView(list);

        final Runnable tick = new Runnable() {
            @Override public void run() {
                if (!taskPageOpen) return;
                fillTaskRows(rows);
                page.postDelayed(this, 1500);
            }
        };
        fillTaskRows(rows);
        page.postDelayed(tick, 1500);

        col.setAlpha(0f);
        col.setTranslationX(dir > 0 ? Ui.dp(ctx, 90) : -Ui.dp(ctx, 90));
        col.animate().alpha(1f).translationX(0).setDuration(420)
                .setInterpolator(new DecelerateInterpolator(1.3f)).start();
    }

    private void fillTaskRows(TextView[] rows) {
        int n = 0;
        try {
            org.json.JSONObject page = IslandPageStore.get(ctx);
            if (page == null) {
                for (TextView r : rows) r.setVisibility(View.GONE);
                return;
            }
            org.json.JSONArray items = page.optJSONArray("items");
            if (items != null) {
                for (int i = 0; i < items.length() && n < rows.length; i++) {
                    org.json.JSONObject o = items.optJSONObject(i);
                    if (o == null) continue;
                    int pct = o.optInt("pct", 0);
                    long eta = o.optLong("eta", -1);
                    String status = o.optString("status", "");
                    String line = o.optString("name") + "  " + pct + "%";
                    if (eta >= 0) line += " · 约 " + etaText(eta);
                    if (status.length() > 0) line += " · " + status;
                    rows[n].setText(line);
                    rows[n].setVisibility(View.VISIBLE);
                    n++;
                }
            }
            if (n == 0) {
                int pct = page.optInt("pct", -1);
                long eta = page.optLong("eta", -1);
                String line = page.optString("body", page.optString("title", ""));
                if (pct >= 0) line = pct + "%" + (line.length() > 0 ? " · " + line : "");
                if (eta >= 0) line += " · 约 " + etaText(eta);
                rows[0].setText(line);
                rows[0].setVisibility(View.VISIBLE);
                n = 1;
            }
        } catch (Throwable ignored) {}
        for (int i = n; i < rows.length; i++) rows[i].setVisibility(View.GONE);
    }

    private String etaText(long sec) {
        if (sec < 60) return sec + "秒";
        if (sec < 3600) return (sec / 60) + "分" + (sec % 60) + "秒";
        return (sec / 3600) + "小时" + ((sec % 3600) / 60) + "分";
    }

    private void closeTaskPage(int dir) {
        View v = root != null ? root.findViewWithTag("taskPage") : null;
        if (v == null) { taskPageOpen = false; currentPage = "quick"; return; }
        final View p = v;
        taskPageOpen = false;
        currentPage = "quick";
        panel.setVisibility(View.VISIBLE);
        for (int i = 0; i < panel.getChildCount(); i++) {
            View ch = panel.getChildAt(i);
            ch.setAlpha(0f);
            ch.setTranslationX(dir * Ui.dp(ctx, 90));
            ch.animate().alpha(1f).translationX(0)
                    .setStartDelay(100 + i * 16L).setDuration(400)
                    .setInterpolator(new DecelerateInterpolator(1.3f)).start();
        }
        p.animate().translationX(-dir * (p.getWidth() > 0 ? p.getWidth() * 0.3f : Ui.dp(ctx, 120)))
                .alpha(0f).scaleX(0.93f).scaleY(0.94f).setDuration(380)
                .setInterpolator(new OvershootInterpolator(0.9f))
                .withEndAction(new Runnable() {
                    @Override public void run() { root.removeView(p); }
                }).start();
    }

    private void showTimerPage(int dir) {
        if (root == null || panel == null) return;
        final FrameLayout page = new FrameLayout(ctx);
        page.setTag("timerPage");
        timerPageOpen = true;
        try {
            page.setBackground(panel.getBackground() == null ? null
                    : panel.getBackground().getConstantState().newDrawable().mutate());
        } catch (Throwable ignored) {
        }
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                pageW(), pageH());
        lp.leftMargin = pageLeft();
        lp.topMargin = pageTop();
        root.addView(page, lp);
        page.bringToFront();
        panel.setVisibility(View.INVISIBLE);
        currentPage = "timer";
        page.setScaleX(0.955f);
        page.setScaleY(0.965f);
        page.animate().scaleX(1f).scaleY(1f).setDuration(460)
                .setInterpolator(new OvershootInterpolator(1.15f)).start();

        LinearLayout col = Ui.col(ctx);
        col.setPadding(Ui.dp(ctx, 20), Ui.dp(ctx, 16), Ui.dp(ctx, 20), Ui.dp(ctx, 16));
        page.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout bar = Ui.row(ctx);
        TextView back = arrow("‹");
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeTimerPage(-1);
            }
        });
        bar.addView(back);
        bar.addView(Ui.tv(ctx, "计时", 14, 0xFFF2FBF8, true));
        col.addView(bar);

        LinearLayout list = Ui.col(ctx);
        Ui.pad(list, ctx, 0, 16, 0, 0);
        final TextView[] rows = new TextView[4];
        for (int i = 0; i < 4; i++) {
            rows[i] = Ui.tv(ctx, "", 14, 0xFFF2FBF8);
            rows[i].setPadding(Ui.dp(ctx, 14), Ui.dp(ctx, 12), Ui.dp(ctx, 14), Ui.dp(ctx, 12));
            GradientDrawable g = new GradientDrawable();
            g.setColor(0x2216E0A6);
            g.setCornerRadius(Ui.dp(ctx, 12));
            rows[i].setBackground(g);
            rows[i].setVisibility(View.GONE);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.bottomMargin = Ui.dp(ctx, 8);
            list.addView(rows[i], rlp);
        }
        col.addView(list);

        final Runnable tick = new Runnable() {
            @Override
            public void run() {
                if (!timerPageOpen) return;
                fillTimerRows(rows);
                page.postDelayed(this, 1000);
            }
        };
        fillTimerRows(rows);
        page.postDelayed(tick, 1000);

        col.setAlpha(0f);
        col.setTranslationX(dir > 0 ? Ui.dp(ctx, 90) : -Ui.dp(ctx, 90));
        col.animate().alpha(1f).translationX(0).setDuration(420)
                .setInterpolator(new DecelerateInterpolator(1.3f)).start();
    }

    private void fillTimerRows(TextView[] rows) {
        int n = 0;
        try {
            String raw = ctx.getSharedPreferences("timers", Context.MODE_PRIVATE)
                    .getString("list", "");
            for (String part : raw == null ? new String[0] : raw.split(";")) {
                if (part.trim().length() == 0 || n >= rows.length) continue;
                String[] f = part.split(",", -1);
                if (f.length < 6) continue;
                boolean stopwatch = "0".equals(f[1]);
                boolean running = "1".equals(f[4]);
                long sec;
                if (stopwatch) {
                    sec = running ? (System.currentTimeMillis() - Long.parseLong(f[2])) / 1000
                            : Long.parseLong(f[3]);
                } else {
                    if (!running) continue;
                    long left = Long.parseLong(f[2]) - System.currentTimeMillis();
                    if (left <= 0) continue;
                    sec = (left + 999) / 1000;
                }
                String label = f[5].length() > 0 ? f[5] : (stopwatch ? "秒表" : "倒计时");
                rows[n].setText(label + "    " + String.format("%02d:%02d",
                        sec / 60, sec % 60)
                        + (stopwatch ? "    点一下暂停/继续，长按取消"
                        : "    点一下 +1 分钟，长按取消"));
                final int id = Integer.parseInt(f[0]);
                final boolean sw = stopwatch;
                rows[n].setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (sw) {
                            IslandService.cmd(ctx, "timer_toggle:" + id);
                            Tr.toast(ctx, "秒表已暂停/继续",
                                    android.widget.Toast.LENGTH_SHORT).show();
                        } else {
                            bumpTimer(id, 60000L);
                            Tr.toast(ctx, "已加 1 分钟",
                                    android.widget.Toast.LENGTH_SHORT).show();
                        }
                    }
                });
                rows[n].setOnLongClickListener(new View.OnLongClickListener() {
                    @Override
                    public boolean onLongClick(View v) {
                        cancelTimer(id);
                        return true;
                    }
                });
                rows[n].setVisibility(View.VISIBLE);
                n++;
            }
        } catch (Throwable ignored) {
        }
        for (int i = n; i < rows.length; i++) rows[i].setVisibility(View.GONE);
        if (n == 0 && rows[0] != null) {
            rows[0].setText("现在没有正在走的计时");
            rows[0].setVisibility(View.VISIBLE);
        }
    }

    /** 改一个计时：加时间；给 0 或负值就是删掉。 */
    private void bumpTimer(int id, long addMs) {
        try {
            android.content.SharedPreferences sp =
                    ctx.getSharedPreferences("timers", Context.MODE_PRIVATE);
            String raw = sp.getString("list", "");
            StringBuilder out = new StringBuilder();
            for (String part : raw == null ? new String[0] : raw.split(";")) {
                if (part.trim().length() == 0) continue;
                String[] f = part.split(",", -1);
                if (f.length < 6) continue;
                if (Integer.parseInt(f[0]) == id) {
                    if (addMs <= 0) continue;
                    long end = Long.parseLong(f[2]) + addMs;
                    f[2] = String.valueOf(end);
                    f[3] = String.valueOf(Math.max(0,
                            Long.parseLong(f[3]) + addMs / 1000));
                }
                out.append(String.join(",", f)).append(';');
            }
            sp.edit().putString("list", out.toString()).apply();
            // 让岛把内存里的计时列表重新读一遍，否则下一次保存会把这里的改动盖回去
            Intent i = new Intent(IslandService.ACTION_TIMER_EDIT);
            i.setClass(ctx, IslandService.class);
            try { ctx.startService(i); } catch (Throwable ignored) { }
        } catch (Throwable ignored) {
        }
    }

    private void cancelTimer(int id) {
        bumpTimer(id, 0);
        Tr.toast(ctx, "已取消这个计时",
                android.widget.Toast.LENGTH_SHORT).show();
    }

    private void closeTimerPage(int dir) {
        View v = root != null ? root.findViewWithTag("timerPage") : null;
        if (v == null) { timerPageOpen = false; currentPage = "quick"; return; }
        final View p = v;
        timerPageOpen = false;
        currentPage = "quick";
        panel.setVisibility(View.VISIBLE);
        for (int i = 0; i < panel.getChildCount(); i++) {
            View ch = panel.getChildAt(i);
            ch.setAlpha(0f);
            ch.setTranslationX(dir * Ui.dp(ctx, 90));
            ch.animate().alpha(1f).translationX(0)
                    .setStartDelay(100 + i * 16L).setDuration(400)
                    .setInterpolator(new DecelerateInterpolator(1.3f)).start();
        }
        p.animate().translationX(-dir * (p.getWidth() > 0 ? p.getWidth() * 0.3f : Ui.dp(ctx, 120)))
                .alpha(0f).scaleX(0.93f).scaleY(0.94f).setDuration(380)
                .setInterpolator(new OvershootInterpolator(0.9f))
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        root.removeView(p);
                    }
                }).start();
    }

    private void closePlayerPage(int dir) {
        View page = root != null ? root.findViewWithTag("playerPage") : null;
        if (page == null) { playerPageOpen = false; currentPage = "quick"; return; }
        final View p = page;
        playerPageOpen = false;
        currentPage = "quick";
        // 先把面板放回来但内容透明，只露底；旧页往右滑出去之后再让内容从左边进来
        panel.setVisibility(View.VISIBLE);
        panel.setAlpha(1f);
        for (int i = 0; i < panel.getChildCount(); i++) {
            View ch = panel.getChildAt(i);
            ch.setAlpha(0f);
            ch.setTranslationX(dir * Ui.dp(ctx, 90));
        }
        for (int i = 0; i < panel.getChildCount(); i++) {
            View ch = panel.getChildAt(i);
            ch.setAlpha(0f);
            ch.setTranslationX(dir * Ui.dp(ctx, 90));
            ch.animate().alpha(1f).translationX(0)
                    .setStartDelay(120 + i * 20L).setDuration(420)
                    .setInterpolator(new DecelerateInterpolator(1.3f)).start();
        }
        float out = -dir * (p.getWidth() > 0 ? p.getWidth() * 0.3f : Ui.dp(ctx, 120));
        p.animate().translationX(out).alpha(0f).scaleX(0.93f).scaleY(0.94f).setDuration(420)
                .setInterpolator(new OvershootInterpolator(0.9f))
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        root.removeView(p);
                        playerPageOpen = false;
                        if (playerHandler != null && playerRefresh != null) {
                            playerHandler.removeCallbacks(playerRefresh);
                        }
                    }
                }).start();
    }

    private TextView arrow(String glyph) {
        TextView t = Ui.tv(ctx, glyph, 16, 0xFF0E2C24, true);
        t.setGravity(Gravity.CENTER);
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(0xFFEAFBF5);
        t.setBackground(d);
        t.setLayoutParams(new LinearLayout.LayoutParams(
                Ui.dp(ctx, 34), Ui.dp(ctx, 34)));
        return t;
    }

    /** 纯图案按钮：自己用 Canvas 画的图形，没有底色、没有文字标签。 */
    private PlayerIcon iconButton(int type, String hint, final String cmd) {
        PlayerIcon t = new PlayerIcon(ctx, type);
        t.setContentDescription(hint);
        t.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.animate().scaleX(1.08f).scaleY(1.08f).setDuration(100)
                        .withEndAction(new Runnable() {
                            @Override
                            public void run() {
                                v.animate().scaleX(1f).scaleY(1f).setDuration(160).start();
                            }
                        }).start();
                host.onAction(cmd);
            }
        });
        return t;
    }

    /** 换封面：没有图就用自绘唱片，换歌时整块替换。 */
    private void fillCover() {
        if (playerCoverHost == null) return;
        playerCoverHost.removeAllViews();
        if (art != null) {
            android.widget.ImageView iv = new android.widget.ImageView(ctx);
            iv.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
            iv.setImageBitmap(art);
            iv.setClipToOutline(true);
            GradientDrawable round = new GradientDrawable();
            round.setCornerRadius(Ui.dp(ctx, 18));
            iv.setBackground(round);
            iv.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            playerCoverHost.addView(iv);
            playerCover = iv;
        } else {
            View disc = new ColoredDisc(ctx);
            disc.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            playerCoverHost.addView(disc);
            playerCover = null;
        }
    }

    private void applyLyric(String text) {
        if (playerLyric == null) return;
        String lyr = text == null ? "" : text.trim();
        if (lyr.length() > 0) {
            playerLyric.setTextColor(0xFFCFE9E0);
            playerLyric.setText(lyr);
        } else {
            playerLyric.setTextColor(0xFF7E9C93);
            playerLyric.setText("这个播放器没有把歌词交给系统，所以这里显示不了歌词");
        }
    }

    /** 通话/歌曲结束时把已经打开的播放页收回快捷页，避免留着一块空播放页。 */
    public void onMusicEnded() {
        if (playerPageOpen) closePlayerPage(-1);
    }

    /** 切歌时把已经打开的播放页原地换内容，不重新盖一层。 */
    public void refreshMusic() {
        if (!playerPageOpen) return;
        if (playerTitle != null) playerTitle.setText(mTitle == null ? "" : mTitle);
        if (playerArtist != null) playerArtist.setText(mArtist == null ? "" : mArtist);
        applyLyric(mLyrics);
        if (playerPlayIcon != null) {
            playerPlayIcon.type = mPlaying ? PlayerIcon.PAUSE : PlayerIcon.PLAY;
            playerPlayIcon.invalidate();
        }
        if (playerBar != null) {
            if (dur > 0) {
                playerBar.setProgress((int) Math.min(1000, Math.max(0, pos * 1000 / dur)));
            } else {
                playerBar.setProgress(0);
            }
        }
        if (playerNowText != null) playerNowText.setText(fmt(pos));
        if (playerEndText != null) playerEndText.setText(dur > 0 ? fmt(dur) : "--:--");
        if (playerSrcText != null) playerSrcText.setText(mSource == null ? "" : mSource);
        fillCover();
    }

    /** 长标题滚动：整段停一秒，再往左走到尾，停一秒，再往回走，不瞬间跳回开头。 */
    static class MarqueeText extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private String text = "";
        private long base = android.os.SystemClock.uptimeMillis();
        private final float speedDp = 42f;

        MarqueeText(Context c, float sizeSp, int color, boolean bold) {
            super(c);
            paint.setTextSize(android.util.TypedValue.applyDimension(
                    android.util.TypedValue.COMPLEX_UNIT_SP, sizeSp,
                    c.getResources().getDisplayMetrics()));
            paint.setColor(color);
            paint.setTypeface(Typeface.create(Typeface.DEFAULT, bold ? Typeface.BOLD : Typeface.NORMAL));
            setWillNotDraw(false);
        }

        void setText(String t) {
            text = t == null ? "" : t;
            base = android.os.SystemClock.uptimeMillis();
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth();
            if (w <= 0 || text.length() == 0) return;
            float tw = paint.measureText(text);
            float baseline = getHeight() / 2f - (paint.descent() + paint.ascent()) / 2f;
            if (tw <= w) {
                canvas.drawText(text, (w - tw) / 2f, baseline, paint);
                return;
            }
            float dist = tw - w + Ui.dp(getContext(), 12);
            float speed = Ui.dp(getContext(), speedDp) * 1f;
            long fwd = (long) (dist / speed * 1000f);
            long hold = 1000L;
            long cycle = hold + fwd + hold + fwd;
            long t = (android.os.SystemClock.uptimeMillis() - base) % cycle;
            float offset;
            if (t < hold) offset = 0f;
            else if (t < hold + fwd) offset = dist * (t - hold) / fwd;
            else if (t < hold + fwd + hold) offset = dist;
            else offset = dist - dist * (t - hold - fwd - hold) / fwd;
            canvas.drawText(text, -offset, baseline, paint);
            postInvalidateOnAnimation();
        }
    }

    /** 播放控制图标：上一首/播放/暂停/下一首/心形，全部用路径手绘，不依赖字体或表情符号。 */
    static class PlayerIcon extends View {
        static final int PREV = 0, PLAY = 1, PAUSE = 2, NEXT = 3, HEART = 4;
        int type;
        boolean filled = false;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();

        PlayerIcon(Context c, int t) {
            super(c);
            type = t;
            paint.setColor(type == HEART ? 0xFF9FE9CF : 0xFFEAFBF5);
            paint.setStyle(Paint.Style.FILL);
            setBackground(null);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight();
            float cx = w / 2f, cy = h / 2f;
            float s = Math.min(w, h) * 0.34f;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(type == HEART ? 0xFF9FE9CF : 0xFFEAFBF5);
            path.reset();
            switch (type) {
                case PREV:
                    canvas.drawRect(cx - s * 1.15f, cy - s, cx - s * 0.95f, cy + s, paint);
                    path.moveTo(cx + s * 0.55f, cy - s);
                    path.lineTo(cx + s * 0.55f, cy + s);
                    path.lineTo(cx - s * 0.75f, cy);
                    path.close();
                    canvas.drawPath(path, paint);
                    break;
                case PLAY:
                    path.moveTo(cx - s * 0.5f, cy - s);
                    path.lineTo(cx - s * 0.5f, cy + s);
                    path.lineTo(cx + s * 1.0f, cy);
                    path.close();
                    canvas.drawPath(path, paint);
                    break;
                case PAUSE:
                    canvas.drawRect(cx - s * 0.55f, cy - s, cx - s * 0.15f, cy + s, paint);
                    canvas.drawRect(cx + s * 0.15f, cy - s, cx + s * 0.55f, cy + s, paint);
                    break;
                case NEXT:
                    path.moveTo(cx - s * 0.55f, cy - s);
                    path.lineTo(cx - s * 0.55f, cy + s);
                    path.lineTo(cx + s * 0.75f, cy);
                    path.close();
                    canvas.drawPath(path, paint);
                    canvas.drawRect(cx + s * 0.95f, cy - s, cx + s * 1.15f, cy + s, paint);
                    break;
                case HEART: {
                    float k = s * 0.9f;
                    path.moveTo(cx, cy + k * 0.75f);
                    path.cubicTo(cx - k * 1.4f, cy - k * 0.15f, cx - k * 0.75f, cy - k * 0.95f,
                            cx, cy - k * 0.35f);
                    path.cubicTo(cx + k * 0.75f, cy - k * 0.95f, cx + k * 1.4f, cy - k * 0.15f,
                            cx, cy + k * 0.75f);
                    path.close();
                    if (filled) {
                        canvas.drawPath(path, paint);
                    } else {
                        paint.setStyle(Paint.Style.STROKE);
                        paint.setStrokeWidth(Ui.dp(getContext(), 1.6f));
                        canvas.drawPath(path, paint);
                    }
                    break;
                }
            }
        }
    }

    private TextView roundButton(String label, final String cmd) {
        TextView t = Ui.tv(ctx, label, 12.5f, 0xFF0E2C24, true);
        t.setGravity(Gravity.CENTER);
        GradientDrawable d = new GradientDrawable();
        d.setColor(0xFFEAFBF5);
        d.setCornerRadius(Ui.dp(ctx, 21));
        t.setBackground(d);
        t.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                host.onAction(cmd);
            }
        });
        return t;
    }

    /** 播放页中间那张唱片：自绘，不依赖图片。 */
    static class ColoredDisc extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        ColoredDisc(Context c) {
            super(c);
        }
        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth();
            float h = getHeight();
            float r = Math.min(w, h) / 2f;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Ui.dp(getContext(), 1.2f));
            for (int i = 0; i < 4; i++) {
                paint.setColor(0x33FFFFFF);
                canvas.drawCircle(w / 2f, h / 2f, r * (0.94f - i * 0.08f), paint);
            }
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xFF1E3B33);
            canvas.drawCircle(w / 2f, h / 2f, r * 0.42f, paint);
            paint.setColor(0xFF16E0A6);
            canvas.drawCircle(w / 2f, h / 2f, r * 0.12f, paint);
        }
    }

    private TextView button(String label, final String cmd) {
        TextView t = Ui.tv(ctx, label, 13, 0xFF0E2C24, true);
        t.setGravity(Gravity.CENTER);
        GradientDrawable d = new GradientDrawable();
        d.setColor(0xFFEAFBF5);
        d.setCornerRadius(Ui.dp(ctx, 20));
        t.setBackground(d);
        t.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if ("close_sheet".equals(cmd)) close();
                else host.onAction(cmd);
            }
        });
        return t;
    }

    private void buildPanel() {
        panel = basePanel();
        panel.addView(Ui.tv(ctx, "快捷开关", 12, 0xFF8FB6A8));
        if (mTitle != null && mTitle.length() > 0) {
            panel.addView(mediaBar());
            hapticPage = true;
            lastKind = "music";
            lastTitle = mTitle;
            lastSub = mArtist;
            lastSource = mSource;
        }

        List<String[]> defs = availableTiles();
        final int perRow = landscape() ? 6 : 3;
        LinearLayout grid = new LinearLayout(ctx);
        grid.setOrientation(LinearLayout.VERTICAL);
        LinearLayout row = null;
        for (int i = 0; i < defs.size(); i++) {
            if (i % perRow == 0) {
                row = new LinearLayout(ctx);
                row.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rlp.topMargin = Ui.dp(ctx, landscape() ? 4 : 10);
                grid.addView(row, rlp);
            }
            addTile(row, defs.get(i)[0], defs.get(i)[1], Integer.parseInt(defs.get(i)[2]));
        }
        // 开关多的时候要能滑，不然面板会顶出屏幕
        ScrollView gridScroll = new ScrollView(ctx);
        gridScroll.setVerticalScrollBarEnabled(false);
        gridScroll.setClipToPadding(false);
        gridScroll.addView(grid);
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                landscape() ? Math.max(Ui.dp(ctx, 120),
                        screenH - Ui.dp(ctx, 210)) : Ui.dp(ctx, 300));
        glp.topMargin = Ui.dp(ctx, 2);
        panel.addView(gridScroll, glp);

        // 音量和亮度改成圆形色块：点一下不调，按住才进“沉浸调整”，
        // 面板和遮罩一起淡掉，露出后面的桌面，滑动调完松手再弹回来。
        AudioManager am0 = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
        int vmax = Math.max(1, am0.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
        int vnow = am0.getStreamVolume(AudioManager.STREAM_MUSIC);
        float volStart = (float) vnow / vmax;
        float brightStart = currentBrightnessPct() / 100f;
        android.content.SharedPreferences ui = ctx.getSharedPreferences("di_ui", Context.MODE_PRIVATE);
        if (volStart <= 0.01f && ui.getFloat("vol_pct", 0f) > 0.01f) {
            volStart = ui.getFloat("vol_pct", volStart);
        }
        if (brightStart <= 0.02f && ui.getFloat("bright_pct", 0f) > 0.02f) {
            brightStart = ui.getFloat("bright_pct", brightStart);
        }

        LinearLayout knobs = new LinearLayout(ctx);
        knobs.setOrientation(LinearLayout.HORIZONTAL);
        Ui.pad(knobs, ctx, 0, 14, 0, 4);
        knobHolder = new LinearLayout[2];
        knobHolder[0] = knobBox("音量", GlyphView.VOLUME, volStart, "volume");
        knobHolder[1] = knobBox("亮度", GlyphView.SUN, brightStart, "bright");
        LinearLayout.LayoutParams k1 = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        LinearLayout.LayoutParams k2 = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        k2.leftMargin = Ui.dp(ctx, 12);
        knobs.addView(knobHolder[0], k1);
        knobs.addView(knobHolder[1], k2);
        panel.addView(knobs);
        panel.addView(Ui.tv(ctx, "按住色块上下滑：音量块调音量，亮度块调亮度", 10.5f, 0xFF6E8F83));

    }

    /** 快捷面板顶部的播放条：点一下或向左滑都进播放页。 */
    private View mediaBar() {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF16211E);
        bg.setCornerRadius(Ui.dp(ctx, 16));
        row.setBackground(bg);
        Ui.pad(row, ctx, 10, 9, 12, 9);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(ctx, 10);
        row.setLayoutParams(lp);

        FrameLayout cover = new FrameLayout(ctx);
        if (art != null) {
            android.widget.ImageView iv = new android.widget.ImageView(ctx);
            iv.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
            iv.setImageBitmap(art);
            playerCover = iv;
            iv.setClipToOutline(true);
            GradientDrawable round = new GradientDrawable();
            round.setCornerRadius(Ui.dp(ctx, 10));
            iv.setBackground(round);
            cover.addView(iv, new FrameLayout.LayoutParams(
                    Ui.dp(ctx, 44), Ui.dp(ctx, 44)));
        }
        row.addView(cover, new LinearLayout.LayoutParams(Ui.dp(ctx, 44), Ui.dp(ctx, 44)));

        LinearLayout texts = new LinearLayout(ctx);
        texts.setOrientation(LinearLayout.VERTICAL);
        Ui.pad(texts, ctx, 10, 0, 0, 0);
        texts.addView(Ui.tv(ctx, mTitle, 13.5f, 0xFFF2FBF8, true));
        texts.addView(Ui.tv(ctx, (mArtist == null ? "" : mArtist)
                + (mSource == null || mSource.length() == 0 ? "" : " · " + mSource), 11, 0xFF8FB6A8));
        row.addView(texts, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView go = Ui.tv(ctx, "›", 16, 0xFF9FE9CF, true);
        row.addView(go);
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showPlayerPage(1);
            }
        });
        return row;
    }

    private SeekBar styledSeek() {
        SeekBar s = new SeekBar(ctx);
        s.setSplitTrack(false);
        s.setPadding(0, 0, 0, 0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(ctx, 34));
        lp.topMargin = Ui.dp(ctx, 2);
        s.setLayoutParams(lp);
        return s;
    }

    private LinearLayout sliderHeader(String label, int glyph) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        Ui.pad(row, ctx, 0, 14, 0, 0);
        GlyphView g = new GlyphView(ctx);
        g.setGlyph(glyph);
        g.setTint(0xFF9FE9CF);
        row.addView(g, new LinearLayout.LayoutParams(
                Ui.dp(ctx, 18), Ui.dp(ctx, 18)));
        TextView t = Ui.tv(ctx, label, 12, 0xFFB9D8CD);
        Ui.pad(t, ctx, 8, 0, 0, 0);
        row.addView(t, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView pct = Ui.tv(ctx, "", 12, 0xFF8FB6A8);
        pct.setTag(label);
        row.addView(pct);
        return row;
    }

    private String fmt(long ms) {
        if (ms <= 0) return "00:00";
        long s = ms / 1000;
        return (s / 60 < 10 ? "0" : "") + (s / 60) + ":" + (s % 60 < 10 ? "0" : "") + (s % 60);
    }

    private String pct(int v, int max) {
        return Math.round(v * 100f / max) + "%";
    }

    /** 按这台机器实际有的能力决定显示哪些开关。 */
    private List<String[]> availableTiles() {
        List<String[]> list = new ArrayList<>();
        list.add(new String[]{"wifi", "WIFI", String.valueOf(GlyphView.WIFI)});
        try {
            if (android.bluetooth.BluetoothAdapter.getDefaultAdapter() != null) {
                list.add(new String[]{"bluetooth", "蓝牙", String.valueOf(GlyphView.BLUETOOTH)});
            }
        } catch (Throwable ignored) {
        }
        try {
            android.telephony.TelephonyManager tm = (android.telephony.TelephonyManager)
                    ctx.getSystemService(Context.TELEPHONY_SERVICE);
            if (tm != null && tm.getPhoneType() != android.telephony.TelephonyManager.PHONE_TYPE_NONE) {
                list.add(new String[]{"mobile", "移动数据", String.valueOf(GlyphView.MOBILE)});
            }
        } catch (Throwable ignored) {
        }
        list.add(new String[]{"airplane", "飞行模式", String.valueOf(GlyphView.AIRPLANE)});
        list.add(new String[]{"dnd", "勿扰", String.valueOf(GlyphView.BELL)});
        try {
            android.hardware.camera2.CameraManager cm = (android.hardware.camera2.CameraManager)
                    ctx.getSystemService(Context.CAMERA_SERVICE);
            for (String id : cm.getCameraIdList()) {
                Boolean flash = cm.getCameraCharacteristics(id)
                        .get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE);
                if (flash != null && flash) {
                    list.add(new String[]{"torch", "手电", String.valueOf(GlyphView.BOLT)});
                    break;
                }
            }
        } catch (Throwable ignored) {
        }
        list.add(new String[]{"location", "定位", String.valueOf(GlyphView.LOCATION)});
        list.add(new String[]{"rotate", "自动旋转", String.valueOf(GlyphView.ROTATE)});
        try {
            if (android.nfc.NfcAdapter.getDefaultAdapter(ctx) != null) {
                list.add(new String[]{"nfc", "NFC", String.valueOf(GlyphView.MOBILE)});
            }
        } catch (Throwable ignored) {
        }
        list.add(new String[]{"hotspot", "热点", String.valueOf(GlyphView.WIFI)});
        list.add(new String[]{"dark", "深色模式", String.valueOf(GlyphView.MOON)});
        list.add(new String[]{"autobright", "自动亮度", String.valueOf(GlyphView.SUN)});
        list.add(new String[]{"powersave", "省电模式", String.valueOf(GlyphView.BATTERY)});
        list.add(new String[]{"sync", "自动同步", String.valueOf(GlyphView.REFRESH)});
        list.add(new String[]{"datasaver", "流量节省", String.valueOf(GlyphView.MOBILE)});
        list.add(new String[]{"silent", "静音", String.valueOf(GlyphView.BELL)});
        list.add(new String[]{"cast", "投屏", String.valueOf(GlyphView.CAST)});
        list.add(new String[]{"vpn", "VPN", String.valueOf(GlyphView.SHARE)});
        return list;
    }

    private void postSyncTiles() {
        if (panel == null) return;
        panel.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (tiles == null) return;
                syncTileStates();
                panel.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        if (panel == null || panel.getParent() == null) return;
                        syncTileStates();
                        panel.postDelayed(this, 2500);
                    }
                }, 2500);
            }
        }, 700);
    }

    private void syncTileStates() {
        if (tiles == null) return;
        for (Tile t : tiles) {
            boolean real = readState(t.key);
            if (real != t.on) {
                t.on = real;
                applyTile(t, false);
            }
        }
        updateWifiLabel();
    }

    /** 连上 WiFi 后，磁贴下面那行名字换成当前 SSID。 */
    private void updateWifiLabel() {
        if (tiles == null) return;
        String ssid = currentSsid();
        for (Tile t : tiles) {
            if ("wifi".equals(t.key) && t.label != null) {
                t.label.setText(ssid.length() > 0 ? ssid : "WIFI");
            }
        }
    }

    private String currentSsid() {
        // Android 10 起 WifiManager.getConnectionInfo().getSSID() 会被打码成 <unknown ssid>，
        // 走 ConnectivityManager 的 TransportInfo 才拿得到真名，前提是给了定位权限
        try {
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager)
                    ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
            android.net.Network n = cm.getActiveNetwork();
            android.net.NetworkCapabilities nc = cm.getNetworkCapabilities(n);
            if (nc != null && nc.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI)) {
                Object info = nc.getTransportInfo();
                if (info instanceof android.net.wifi.WifiInfo) {
                    String s = ((android.net.wifi.WifiInfo) info).getSSID();
                    if (s != null) {
                        s = s.replace("\"", "").trim();
                        if (s.length() > 0 && !"<unknown ssid>".equals(s)) return s;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        try {
            android.net.wifi.WifiManager wm = (android.net.wifi.WifiManager)
                    ctx.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            String s = wm.getConnectionInfo().getSSID();
            if (s == null) return "";
            s = s.replace("\"", "").trim();
            return "<unknown ssid>".equals(s) ? "" : s;
        } catch (Throwable e) {
            return "";
        }
    }

    /** 缺什么要什么：WiFi 页只要定位，蓝牙页还要蓝牙权限，不再一开面板全问一遍。 */
    private void requestPermsIfNeeded(String kind) {
        try {
            boolean need = ctx.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)
                    != android.content.pm.PackageManager.PERMISSION_GRANTED;
            if ("bt".equals(kind) && android.os.Build.VERSION.SDK_INT >= 31) {
                need = need || ctx.checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT)
                        != android.content.pm.PackageManager.PERMISSION_GRANTED
                        || ctx.checkSelfPermission(android.Manifest.permission.BLUETOOTH_SCAN)
                        != android.content.pm.PackageManager.PERMISSION_GRANTED;
            }
            if (need) {
                Intent i = new Intent(ctx, PermissionActivity.class);
                i.putExtra("bt", "bt".equals(kind));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                ctx.startActivity(i);
            }
        } catch (Throwable ignored) {
        }
    }

    /** 权限被拒：给一句话说明，并给去设置页的入口，不再静默失败。 */
    private boolean denied(String perm) {
        return ctx.checkSelfPermission(perm)
                != android.content.pm.PackageManager.PERMISSION_GRANTED;
    }

    private void addTile(LinearLayout row, String key, String label, int glyph) {
        final Tile t = new Tile();
        t.key = key;
        LinearLayout col = new LinearLayout(ctx);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);

        t.box = new FrameLayout(ctx);
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(0xFF1A211F);
        t.box.setBackground(bg);
        t.glow = new TileGlow(ctx);
        t.box.addView(t.glow, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        t.glyph = new GlyphView(ctx);
        t.glyph.setGlyph(glyph);
        t.glyph.setTint(0xFF9FE9CF);
        t.box.addView(t.glyph, new FrameLayout.LayoutParams(
                Ui.dp(ctx, landscape() ? 17 : 24),
                Ui.dp(ctx, landscape() ? 17 : 24), Gravity.CENTER));

        int boxDp = landscape() ? 44 : 62;
        col.addView(t.box, new LinearLayout.LayoutParams(
                Ui.dp(ctx, boxDp), Ui.dp(ctx, boxDp)));
        t.label = Ui.tv(ctx, label, landscape() ? 9.5f : 11.5f, 0xFF9DB6AD);
        t.label.setGravity(Gravity.CENTER);
        Ui.pad(t.label, ctx, 0, landscape() ? 3 : 7, 0, 0);
        col.addView(t.label);

        col.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                bounce(t.box);
                toggle(t);
            }
        });
        if ("wifi".equals(key) || "bluetooth".equals(key)) {
            col.setOnLongClickListener(new View.OnLongClickListener() {
                @Override
                public boolean onLongClick(View v) {
                    showDevicePage("wifi".equals(key) ? "wifi" : "bt");
                    return true;
                }
            });
        }

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        row.addView(col, lp);
        tiles.add(t);
        t.on = readState(key);
        applyTile(t, false);
        // 逐个出现：每 0.1 秒一个
        col.setAlpha(0f);
        col.setScaleX(0.7f);
        col.setScaleY(0.7f);
        col.animate().alpha(1f).scaleX(1f).scaleY(1f)
                .setStartDelay(tiles.size() * 100L)
                .setDuration(260)
                .setInterpolator(new OvershootInterpolator(1.6f))
                .start();
    }

    private void bounce(View v) {
        v.animate().cancel();
        v.animate().scaleX(0.88f).scaleY(0.88f).setDuration(70)
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        v.animate().scaleX(1f).scaleY(1f).setDuration(300)
                                .setInterpolator(new OvershootInterpolator(2.4f)).start();
                    }
                }).start();
    }

    // ---------- 圆形色块 + 沉浸调整 ----------

    private int currentBrightnessPct() {
        try {
            int v = Settings.System.getInt(ctx.getContentResolver(),
                    Settings.System.SCREEN_BRIGHTNESS);
            return Math.max(1, Math.min(100, (int) (v * 100f / 255f)));
        } catch (Throwable e) {
            return 50;
        }
    }

    private LinearLayout knobBox(String label, int glyph, float pct, final String mode) {
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF16211E);
        bg.setCornerRadius(Ui.dp(ctx, 18));
        box.setBackground(bg);
        Ui.pad(box, ctx, 10, 12, 10, 12);

        final Knob k = new Knob(ctx);
        k.glyph = glyph;
        k.pct = pct;
        k.setTag(mode);
        LinearLayout.LayoutParams klp = new LinearLayout.LayoutParams(
                Ui.dp(ctx, landscape() ? 54 : 76),
                Ui.dp(ctx, landscape() ? 54 : 76));
        box.addView(k, klp);
        box.addView(Ui.tv(ctx, label, 12, 0xFFF2FBF8, true));
        final TextView pctTv = Ui.tv(ctx, Math.round(pct * 100) + "%", 11, 0xFF8FB6A8);
        pctTv.setTag("pct");
        box.addView(pctTv);

        View.OnLongClickListener enter = new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                enterAdjust(mode);
                return true;
            }
        };
        k.setOnLongClickListener(enter);
        box.setOnLongClickListener(enter);
        return box;
    }

    /** 亮度走系统设置需要 WRITE_SETTINGS，没有就先把授权页拉出来。 */
    private android.content.ComponentCallbacks2 configCb;

    private void registerConfig() {
        if (configCb != null) return;
        configCb = new android.content.ComponentCallbacks2() {
            @Override
            public void onConfigurationChanged(android.content.res.Configuration c) {
                rebuildForOrientation();
            }
            @Override public void onLowMemory() {}
            @Override public void onTrimMemory(int level) {}
        };
        try {
            ctx.getApplicationContext().registerComponentCallbacks(configCb);
        } catch (Throwable ignored) {
        }
    }

    private void unregisterConfig() {
        if (configCb == null) return;
        try {
            ctx.getApplicationContext().unregisterComponentCallbacks(configCb);
        } catch (Throwable ignored) {
        }
        configCb = null;
    }

    /**
     * 转屏时整块面板按新方向重排：先把浮层和按键淡掉，换背景尺寸，再把按键按新比例淡回来。
     */
    private void rebuildForOrientation() {
        if (root == null || panel == null) return;
        View pp = root.findViewWithTag("playerPage");
        View tp = root.findViewWithTag("timerPage");
        View dp = root.findViewWithTag("devicePage");
        if (pp != null) root.removeView(pp);
        if (tp != null) root.removeView(tp);
        if (dp != null) root.removeView(dp);
        playerPageOpen = false;
        timerPageOpen = false;
        devicePageOpen = false;
        currentPage = "quick";
        final View old = panel;
        old.animate().alpha(0f).setDuration(160).withEndAction(new Runnable() {
            @Override
            public void run() {
                if (root == null) return;
                root.removeView(old);
                screenW = ctx.getResources().getDisplayMetrics().widthPixels;
                screenH = ctx.getResources().getDisplayMetrics().heightPixels;
                from = new Rect((screenW - from.width()) / 2, Ui.dp(ctx, 8),
                        (screenW + from.width()) / 2, Ui.dp(ctx, 8) + from.height());
                buildPanel();
                boolean land = screenW > screenH;
                panel.measure(View.MeasureSpec.makeMeasureSpec(
                                (int) (screenW * (land ? 0.88f : 0.92f)),
                                View.MeasureSpec.AT_MOST),
                        View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
                boolean big = screenW >= Ui.dp(ctx, 600);
                targetW = land ? Math.min((int) (screenW * 0.9f), Ui.dp(ctx, 620))
                        : Math.min((int) (screenW * (big ? 0.6f : 0.92f)),
                                Ui.dp(ctx, big ? 520 : 460));
                targetTop = land ? Ui.dp(ctx, 4)
                        : Math.max((int) (screenH * 0.15f), from.bottom + Ui.dp(ctx, 6));
                targetH = Math.min(panel.getMeasuredHeight(), screenH - targetTop - Ui.dp(ctx, 8));
                radiusFrom = from.height() / 2;
                radiusTo = Ui.dp(ctx, 30);
                FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(
                        from.width(), from.height());
                plp.leftMargin = from.left;
                plp.topMargin = from.top;
                root.addView(panel, plp);
                if (lp != null && wm != null) {
                    lp.width = screenW;
                    lp.height = screenH;
                    try {
                        wm.updateViewLayout(root, lp);
                    } catch (Throwable ignored) {
                    }
                }
                open();
                postSyncTiles();
            }
        });
    }

    private boolean landscape() {
        return screenW > 0 && screenH > 0 && screenW > screenH;
    }

    private boolean canWriteSystem() {
        try {
            return Settings.System.canWrite(ctx);
        } catch (Throwable e) {
            return false;
        }
    }

    private void askWriteSystem() {
        try {
            Intent i = new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS);
            i.setData(android.net.Uri.parse("package:" + ctx.getPackageName()));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
            Tr.toast(ctx, "授予“修改系统设置”后就能真正调亮度了",
                    android.widget.Toast.LENGTH_LONG).show();
        } catch (Throwable ignored) {
        }
    }

    private void enterAdjust(String mode) {
        if ("bright".equals(mode) && !canWriteSystem()) {
            askWriteSystem();
            return;
        }
        if (adjustOverlay != null) return;
        adjustMode = mode;
        AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
        adjustBaseVol = am.getStreamVolume(AudioManager.STREAM_MUSIC);
        adjustBaseBright = currentBrightnessPct();

        AdjustPad pad = new AdjustPad(ctx);
        pad.mode = mode;
        pad.pct = "volume".equals(mode)
                ? adjustBaseVol * 1f / Math.max(1, am.getStreamMaxVolume(AudioManager.STREAM_MUSIC))
                : adjustBaseBright / 100f;
        adjustOverlay = pad;
        root.addView(pad, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        pad.setAlpha(0f);
        pad.animate().alpha(1f).setDuration(160).start();
        // 面板和压暗层一起淡掉，露出后面的桌面
        panel.animate().alpha(0f).scaleX(0.94f).scaleY(0.94f).setDuration(200).start();
        if (scrim != null) scrim.animate().alpha(0f).setDuration(200).start();
        try {
            android.os.Vibrator vb = (android.os.Vibrator)
                    ctx.getSystemService(Context.VIBRATOR_SERVICE);
            if (vb != null) vb.vibrate(30);
        } catch (Throwable ignored) {
        }
    }

    private void applyVolumePct(float f) {
        f = Math.max(0f, Math.min(1f, f));
        AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
        int max = Math.max(1, am.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
        int target = Math.round(f * max);
        // 写完回读核对；没到位就按方向补几下，避免“有时候调了没反应”
        for (int attempt = 0; attempt < 3; attempt++) {
            try {
                am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0);
            } catch (Throwable ignored) {
            }
            int now = am.getStreamVolume(AudioManager.STREAM_MUSIC);
            if (now == target) break;
            try {
                am.adjustStreamVolume(AudioManager.STREAM_MUSIC,
                        now < target ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER, 0);
            } catch (Throwable t) {
                if (attempt == 2) {
                    Tr.toast(ctx,
                            "系统不允许改音量，检查是否被静音策略拦截",
                            android.widget.Toast.LENGTH_SHORT).show();
                }
            }
        }
        ctx.getSharedPreferences("di_ui", Context.MODE_PRIVATE).edit()
                .putFloat("vol_pct", f).apply();
        if (knobHolder != null && knobHolder[0] != null) {
            Knob k = findKnob(knobHolder[0]);
            if (k != null) { k.pct = f; k.invalidate(); }
            TextView tv = findPct(knobHolder[0]);
            if (tv != null) tv.setText(Math.round(f * 100) + "%");
        }
    }

    private void applyBrightPct(float f) {
        f = Math.max(0.01f, Math.min(1f, f));
        try {
            Settings.System.putInt(ctx.getContentResolver(),
                    Settings.System.SCREEN_BRIGHTNESS, Math.round(f * 255));
            ctx.getSharedPreferences("di_ui", Context.MODE_PRIVATE).edit()
                    .putFloat("bright_pct", f).apply();
        } catch (Throwable ignored) {
        }
        if (knobHolder != null && knobHolder[1] != null) {
            Knob k = findKnob(knobHolder[1]);
            if (k != null) { k.pct = f; k.invalidate(); }
            TextView tv = findPct(knobHolder[1]);
            if (tv != null) tv.setText(Math.round(f * 100) + "%");
        }
    }

    private Knob findKnob(LinearLayout box) {
        for (int i = 0; i < box.getChildCount(); i++) {
            View v = box.getChildAt(i);
            if (v instanceof Knob) return (Knob) v;
        }
        return null;
    }

    private TextView findPct(LinearLayout box) {
        for (int i = 0; i < box.getChildCount(); i++) {
            View v = box.getChildAt(i);
            if (v instanceof TextView && v != findKnob(box)) {
                String t = ((TextView) v).getText().toString();
                if (t.endsWith("%")) return (TextView) v;
            }
        }
        return null;
    }

    private void exitAdjust() {
        final View pad = adjustOverlay;
        adjustOverlay = null;
        if (pad != null) {
            pad.animate().alpha(0f).setDuration(180)
                    .withEndAction(new Runnable() {
                        @Override
                        public void run() {
                            root.removeView(pad);
                        }
                    }).start();
        }
        panel.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(240)
                .setInterpolator(new OvershootInterpolator(1.6f)).start();
        if (scrim != null) scrim.animate().alpha(0.62f).setDuration(220).start();
    }

    /** 一个圆：外圈进度弧 + 中间图标，长按进入沉浸调整。 */
    private boolean adjusting;
    private float adjustStartPct;
    private float downX, downY;
    private float lastY;

    class Knob extends View {
        int glyph = GlyphView.VOLUME;
        float pct = 0.5f;
        private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);

        Knob(Context c) { super(c); }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            String mode = (String) getTag();
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = e.getX();
                    downY = e.getY();
                    lastY = e.getY();
                    adjustStartPct = pct;
                    // 抢在 SwipeRoot 之前拿到这次手势，左右滑只调音量/亮度，不翻页
                    if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                    return true;
                case MotionEvent.ACTION_MOVE: {
                    float ddx = Math.abs(e.getX() - downX);
                    float ddy = Math.abs(e.getY() - downY);
                    if (!adjusting) {
                        if (ddx < Ui.dp(getContext(), 6) && ddy < Ui.dp(getContext(), 6)) {
                            return true;
                        }
                        if ("bright".equals(mode) && !canWriteSystem()) {
                            askWriteSystem();
                            return true;
                        }
                        adjusting = true;
                        enterAdjust(mode);
                    }
                    // 方向增量：这一次往上移多少就加多少，往下移多少就减多少。
                    // 不跟起始值绑死，所以从任何位置往上都能涨、往下都能降。
                    float dy = lastY - e.getY();
                    lastY = e.getY();
                    float step = dy / Ui.dp(getContext(), 180);
                    if ("volume".equals(mode)) {
                        pct = Math.max(0f, Math.min(1f, pct + step));
                        applyVolumePct(pct);
                    } else {
                        pct = Math.max(0.01f, Math.min(1f, pct + step));
                        applyBrightPct(pct);
                    }
                    if (adjustOverlay instanceof AdjustPad) {
                        ((AdjustPad) adjustOverlay).pct = pct;
                        adjustOverlay.invalidate();
                    }
                    invalidate();
                    return true;
                }
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (adjusting) {
                        adjusting = false;
                        exitAdjust();
                    }
                    return true;
            }
            return true;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight();
            float cx = w / 2f, cy = h / 2f;
            float r = Math.min(w, h) / 2f - Ui.dp(getContext(), 2);
            ring.setStyle(Paint.Style.FILL);
            ring.setColor(0xFF1D2C28);
            canvas.drawCircle(cx, cy, r, ring);
            ring.setStyle(Paint.Style.STROKE);
            ring.setStrokeWidth(Ui.dp(getContext(), 4));
            ring.setColor(0xFF2A3C36);
            canvas.drawCircle(cx, cy, r - Ui.dp(getContext(), 4), ring);
            ring.setColor(0xFF16E0A6);
            android.graphics.RectF box = new android.graphics.RectF(
                    cx - r + Ui.dp(getContext(), 4), cy - r + Ui.dp(getContext(), 4),
                    cx + r - Ui.dp(getContext(), 4), cy + r - Ui.dp(getContext(), 4));
            canvas.drawArc(box, -90f, 360f * Math.max(0.02f, pct), false, ring);
            GlyphView g = new GlyphView(getContext());
            g.setGlyph(glyph);
            g.setTint(0xFFEAFBF5);
            int s = (int) (r * 1.1f);
            g.measure(MeasureSpec.makeMeasureSpec(s, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(s, MeasureSpec.EXACTLY));
            canvas.save();
            canvas.translate(cx - s / 2f, cy - s / 2f);
            g.draw(canvas);
            canvas.restore();
        }
    }

    /** 全屏手势层：上下调亮度、左右调音量，松手回弹面板。 */
    class AdjustPad extends View {
        String mode;
        float pct;
        float downX, downY;
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);

        AdjustPad(Context c) {
            super(c);
            setClickable(true);
            setFocusable(true);
            text.setColor(0xFFFFFFFF);
            text.setTextAlign(Paint.Align.CENTER);
            text.setTextSize(Ui.dp(c, 18));
            text.setFakeBoldText(true);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight();
            float cx = w / 2f, cy = h / 2f;
            float r = Ui.dp(getContext(), 74);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0x99101815);
            canvas.drawCircle(cx, cy, r + Ui.dp(getContext(), 10), paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Ui.dp(getContext(), 7));
            paint.setColor(0x3322FFC8);
            canvas.drawCircle(cx, cy, r, paint);
            paint.setColor(0xFF16E0A6);
            android.graphics.RectF box = new android.graphics.RectF(cx - r, cy - r, cx + r, cy + r);
            canvas.drawArc(box, -90f, 360f * Math.max(0.02f, pct), false, paint);
            canvas.drawText(Math.round(pct * 100) + "%", cx,
                    cy + Ui.dp(getContext(), 6), text);
            text.setTextSize(Ui.dp(getContext(), 11));
            canvas.drawText("上下滑动 · " + ("volume".equals(mode) ? "音量" : "亮度"),
                    cx, cy + r + Ui.dp(getContext(), 30), text);
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            return handleTouch(e);
        }

        private boolean handleTouch(MotionEvent e) {
            float w = Math.max(1, getWidth());
            float h = Math.max(1, getHeight());
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = e.getX();
                    downY = e.getY();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    float dy = downY - e.getY();
                    downY = e.getY();
                    float step = dy / (h * 0.55f);
                    if ("volume".equals(mode)) {
                        pct = Math.max(0f, Math.min(1f, pct + step));
                        applyVolumePct(pct);
                    } else {
                        pct = Math.max(0.01f, Math.min(1f, pct + step));
                        applyBrightPct(pct);
                    }
                    invalidate();
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    exitAdjust();
                    return true;
            }
            return true;
        }
    }

    private void toggle(Tile t) {
        boolean target = !t.on;
        boolean needWrite = "autobright".equals(t.key) || "rotate".equals(t.key)
                || "bright".equals(t.key);
        if (needWrite && !canWriteSystem()) {
            askWriteSystem();
            return;
        }
        boolean openedSystem = false;
        try {
            if ("wifi".equals(t.key)) {
                android.net.wifi.WifiManager w =
                        (android.net.wifi.WifiManager) ctx.getApplicationContext()
                                .getSystemService(Context.WIFI_SERVICE);
                @SuppressWarnings("deprecation")
                boolean ok = w.setWifiEnabled(target);
                if (!ok) {
                    openPanelOr("android.settings.panel.action.WIFI");
                    openedSystem = true;
                }
            } else if ("bluetooth".equals(t.key)) {
                android.bluetooth.BluetoothAdapter ba =
                        android.bluetooth.BluetoothAdapter.getDefaultAdapter();
                if (ba == null) {
                    toastPanel();
                    return;
                }
                if (target) {
                    boolean ok = false;
                    try { ok = ba.enable(); } catch (Throwable ignored) {}
                    if (!ok) {
                        Intent i = new Intent(android.bluetooth.BluetoothAdapter.ACTION_REQUEST_ENABLE);
                        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        ctx.startActivity(i);
                        openedSystem = true;
                    }
                } else {
                    // Android 12 起关蓝牙要 BLUETOOTH_CONNECT 运行时授权，没授权只能进系统页
                    if (ctx.checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT)
                            != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                        openPanelOr("android.settings.BLUETOOTH_SETTINGS");
                        openedSystem = true;
                    } else {
                        try { ba.disable(); } catch (Throwable ignored) {
                            openPanelOr("android.settings.BLUETOOTH_SETTINGS");
                            openedSystem = true;
                        }
                    }
                }
            } else if ("dnd".equals(t.key)) {
                android.app.NotificationManager nm = (android.app.NotificationManager)
                        ctx.getSystemService(Context.NOTIFICATION_SERVICE);
                if (nm.isNotificationPolicyAccessGranted()) {
                    nm.setInterruptionFilter(target
                            ? android.app.NotificationManager.INTERRUPTION_FILTER_PRIORITY
                            : android.app.NotificationManager.INTERRUPTION_FILTER_ALL);
                } else {
                    Intent i = new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    ctx.startActivity(i);
                    openedSystem = true;
                }
            } else if ("torch".equals(t.key)) {
                android.hardware.camera2.CameraManager cm = (android.hardware.camera2.CameraManager)
                        ctx.getSystemService(Context.CAMERA_SERVICE);
                cm.setTorchMode(cm.getCameraIdList()[0], target);
            } else if ("dark".equals(t.key)) {
                android.app.UiModeManager um = (android.app.UiModeManager)
                        ctx.getSystemService(Context.UI_MODE_SERVICE);
                um.setNightMode(target ? android.app.UiModeManager.MODE_NIGHT_YES
                        : android.app.UiModeManager.MODE_NIGHT_NO);
            } else if ("autobright".equals(t.key)) {
                Settings.System.putInt(ctx.getContentResolver(),
                        Settings.System.SCREEN_BRIGHTNESS_MODE,
                        target ? Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
                                : Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL);
            } else if ("sync".equals(t.key)) {
                try {
                    android.content.ContentResolver.setMasterSyncAutomatically(target);
                } catch (Throwable ignored) {
                    openPanelOr("android.settings.SYNC_SETTINGS");
                    openedSystem = true;
                }
            } else if ("silent".equals(t.key)) {
                android.media.AudioManager am = (android.media.AudioManager)
                        ctx.getSystemService(Context.AUDIO_SERVICE);
                try {
                    am.setRingerMode(target ? android.media.AudioManager.RINGER_MODE_SILENT
                            : android.media.AudioManager.RINGER_MODE_NORMAL);
                } catch (Throwable ignored) {
                    Intent i = new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    ctx.startActivity(i);
                    openedSystem = true;
                }
            } else {
                // 飞机、热点、定位、省电、NFC、投屏、VPN、流量节省这些普通应用无权直接改，
                // 直接打开对应的系统开关页，不在界面上假装已经改成功。
                String action = "powersave".equals(t.key)
                        ? "android.settings.BATTERY_SAVER_SETTINGS"
                        : "datasaver".equals(t.key) ? "android.settings.DATA_SAVER_SETTINGS"
                        : "hotspot".equals(t.key) ? "android.settings.TETHER_SETTINGS"
                        : "nfc".equals(t.key) ? "android.settings.NFC_SETTINGS"
                        : "cast".equals(t.key) ? "android.settings.CAST_SETTINGS"
                        : "vpn".equals(t.key) ? Settings.ACTION_VPN_SETTINGS
                        : "airplane".equals(t.key) ? Settings.ACTION_AIRPLANE_MODE_SETTINGS
                        : "mobile".equals(t.key) ? "android.settings.panel.action.INTERNET_CONNECTIVITY"
                        : "location".equals(t.key) ? Settings.ACTION_LOCATION_SOURCE_SETTINGS
                        : Settings.ACTION_SETTINGS;
                openPanelOr(action);
                openedSystem = true;
            }
        } catch (Throwable ignored) {
            openedSystem = true;
            try {
                openPanelOr(Settings.ACTION_SETTINGS);
            } catch (Throwable ignored2) {
            }
        }
        if (openedSystem) {
            Tr.toast(ctx,
                    "这个开关系统不开放给第三方，已经打开对应的系统开关页",
                    android.widget.Toast.LENGTH_SHORT).show();
            syncTileSoon(t);
            return;
        }
        t.on = readState(t.key);
        applyTile(t, true);
        syncTileSoon(t);
    }

    /** 面板里点开关后 500ms 再对一次系统真实状态，防止动画先跑、状态没跟上。 */
    private void syncTileSoon(final Tile t) {
        if (panel == null) return;
        panel.postDelayed(new Runnable() {
            @Override
            public void run() {
                boolean real = readState(t.key);
                if (real != t.on) {
                    t.on = real;
                    applyTile(t, true);
                }
            }
        }, 500);
    }

    private void openPanelOr(String action) {
        Intent i = new Intent(action);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            ctx.startActivity(i);
        } catch (Throwable e) {
            Intent fallback = new Intent(Settings.ACTION_SETTINGS);
            fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(fallback);
        }
    }

    private void toastPanel() {
        Tr.toast(ctx, "系统限制：去下拉面板里开 WiFi",
                android.widget.Toast.LENGTH_SHORT).show();
    }

    private boolean readState(String key) {
        try {
            if ("wifi".equals(key)) {
                android.net.wifi.WifiManager w = (android.net.wifi.WifiManager)
                        ctx.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
                return w != null && w.isWifiEnabled();
            }
            if ("bluetooth".equals(key)) {
                android.bluetooth.BluetoothAdapter ba =
                        android.bluetooth.BluetoothAdapter.getDefaultAdapter();
                return ba != null && ba.isEnabled();
            }
            if ("dnd".equals(key)) {
                android.app.NotificationManager nm = (android.app.NotificationManager)
                        ctx.getSystemService(Context.NOTIFICATION_SERVICE);
                return nm.getCurrentInterruptionFilter()
                        != android.app.NotificationManager.INTERRUPTION_FILTER_ALL;
            }
            if ("rotate".equals(key)) {
                return Settings.System.getInt(ctx.getContentResolver(),
                        Settings.System.ACCELEROMETER_ROTATION, 0) == 1;
            }
            if ("dark".equals(key)) {
                android.app.UiModeManager um = (android.app.UiModeManager)
                        ctx.getSystemService(Context.UI_MODE_SERVICE);
                return um != null && um.getNightMode()
                        == android.app.UiModeManager.MODE_NIGHT_YES;
            }
            if ("autobright".equals(key)) {
                return Settings.System.getInt(ctx.getContentResolver(),
                        Settings.System.SCREEN_BRIGHTNESS_MODE) == 1;
            }
            if ("torch".equals(key)) {
                return torchState != null && torchState;
            }
            if ("powersave".equals(key)) {
                android.os.PowerManager pm = (android.os.PowerManager)
                        ctx.getSystemService(Context.POWER_SERVICE);
                return pm != null && pm.isPowerSaveMode();
            }
            if ("sync".equals(key)) {
                return android.content.ContentResolver.getMasterSyncAutomatically();
            }
            if ("silent".equals(key)) {
                android.media.AudioManager am = (android.media.AudioManager)
                        ctx.getSystemService(Context.AUDIO_SERVICE);
                return am.getRingerMode() != android.media.AudioManager.RINGER_MODE_NORMAL;
            }
            if ("datasaver".equals(key)) {
                android.net.ConnectivityManager cm = (android.net.ConnectivityManager)
                        ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
                return cm.getRestrictBackgroundStatus()
                        == android.net.ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private void applyTile(Tile t, boolean animated) {
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(t.on ? 0xFF1E3B33 : 0xFF1A211F);
        t.box.setBackground(bg);
        t.glow.setActive(t.on);
        t.glyph.setTint(t.on ? 0xFF16E0A6 : 0xFF7FA79A);
        t.label.setTextColor(t.on ? 0xFFEFFFF9 : 0xFF9DB6AD);
        if (animated) t.glow.burst();
    }

    // ---------- 进出场 ----------

    private void open() {
        final int toLeft = (screenW - targetW) / 2;
        ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(460);
        a.setInterpolator(new DecelerateInterpolator(1.2f));
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator an) {
                float f = (Float) an.getAnimatedValue();
                FrameLayout.LayoutParams pl =
                        (FrameLayout.LayoutParams) panel.getLayoutParams();
                pl.width = (int) (from.width() + (targetW - from.width()) * f);
                pl.height = (int) (from.height() + (targetH - from.height()) * f);
                pl.leftMargin = (int) (from.left + (toLeft - from.left) * f);
                pl.topMargin = (int) (from.top + (targetTop - from.top) * f);
                panel.setLayoutParams(pl);
                panel.requestLayout();
                panelBg.setCornerRadius((int) (radiusFrom + (radiusTo - radiusFrom) * f));
                panel.setAlpha(Math.min(1f, f * 1.6f));
                scrim.setAlpha(0.62f * Math.min(1f, f));
                // 文字先消失，面板撑开后再让内容回来
                float content = Math.max(0f, (f - 0.55f) / 0.45f);
                for (int i = 0; i < panel.getChildCount(); i++) {
                    View child = panel.getChildAt(i);
                    child.setAlpha(content);
                }
            }
        });
        a.start();
    }

    private void close() {
        final int toLeft = (screenW - targetW) / 2;
        FrameLayout.LayoutParams start =
                (FrameLayout.LayoutParams) panel.getLayoutParams();
        final int w0 = start.width;
        final int h0 = start.height;
        final int l0 = start.leftMargin;
        final int t0 = start.topMargin;
        ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(300);
        a.setInterpolator(new DecelerateInterpolator(1.5f));
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator an) {
                float f = (Float) an.getAnimatedValue();
                FrameLayout.LayoutParams pl =
                        (FrameLayout.LayoutParams) panel.getLayoutParams();
                pl.width = (int) (w0 + (from.width() - w0) * f);
                pl.height = (int) (h0 + (from.height() - h0) * f);
                pl.leftMargin = (int) (l0 + (from.left - l0) * f);
                pl.topMargin = (int) (t0 + (from.top - t0) * f);
                panelBg.setCornerRadius((int) (radiusTo + (radiusFrom - radiusTo) * f));
                panel.setAlpha(1f - f);
                scrim.setAlpha(0.62f * (1f - f));
                for (int i = 0; i < panel.getChildCount(); i++) {
                    panel.getChildAt(i).setAlpha(1f - f);
                }
            }
        });
        a.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator an) {
                detach();
                host.onClosed();
            }
        });
        a.start();
    }

    private void detach() {
        unregisterConfig();
        try {
            if (root != null && wm != null) wm.removeView(root);
        } catch (Throwable ignored) {
        }
        root = null;
    }

    /** 磁贴外圈柔光：开时呼吸，点击炸一下；裁在同一枚圆里。 */
    static class TileGlow extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private boolean active;
        private float burst;
        private float phase;
        private ValueAnimator anim;

        TileGlow(Context c) {
            super(c);
        }

        void setActive(boolean on) {
            active = on;
            if (anim != null) anim.cancel();
            if (on) {
                anim = ValueAnimator.ofFloat(0f, 1f);
                anim.setDuration(2000);
                anim.setRepeatCount(ValueAnimator.INFINITE);
                anim.setRepeatMode(ValueAnimator.REVERSE);
                anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                    @Override
                    public void onAnimationUpdate(ValueAnimator a) {
                        phase = (Float) a.getAnimatedValue();
                        invalidate();
                    }
                });
                anim.start();
            }
            invalidate();
        }

        void burst() {
            ValueAnimator b = ValueAnimator.ofFloat(1f, 0f);
            b.setDuration(520);
            b.setInterpolator(new DecelerateInterpolator(1.5f));
            b.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator a) {
                    burst = (Float) a.getAnimatedValue();
                    invalidate();
                }
            });
            b.start();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (!active && burst <= 0f) return;
            float w = getWidth();
            float h = getHeight();
            if (w <= 0 || h <= 0) return;
            int alpha = (int) ((active ? 55 + 30 * phase : 0) + 95 * burst);
            if (alpha <= 0) return;
            paint.setShader(new RadialGradient(w / 2f, h / 2f, Math.min(w, h) * 0.62f,
                    new int[]{(alpha << 24) | 0x16E0A6, 0x0016E0A6}, null, Shader.TileMode.CLAMP));
            Path clip = new Path();
            clip.addCircle(w / 2f, h / 2f, Math.min(w, h) / 2f, Path.Direction.CW);
            canvas.save();
            canvas.clipPath(clip);
            canvas.drawCircle(w / 2f, h / 2f, Math.min(w, h) / 2f, paint);
            canvas.restore();
        }
    }
}
