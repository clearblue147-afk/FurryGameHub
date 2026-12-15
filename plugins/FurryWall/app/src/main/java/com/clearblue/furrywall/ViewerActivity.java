package com.clearblue.furrywall;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.SeekBar;
import android.widget.ScrollView;
import android.widget.Toast;
import android.widget.ProgressBar;
import android.widget.VideoView;

import org.json.JSONObject;

import java.util.List;

/** 单张壁纸的完整预览页：全屏、左右贴近屏幕边缘、可播放/保存/应用/收藏。 */
public class ViewerActivity extends Activity implements ShakeParallax.Listener {
    private WallpaperItem item;
    private FrameLayout display;
    private LinearLayout topBar, bottomBar;
    private TextView loading, quality, title, threeD;
    private LinearLayout loadingPanel;
    private ProgressBar loadingBar;
    private TextView saveAction;
    private View mediaView;
    private ShakeParallax shake;
    private int playShort;
    private int playFps;
    private boolean isPlaying = true;
    private final Handler ui = new Handler(Looper.getMainLooper());

    @Override protected void attachBaseContext(Context base) {
        super.attachBaseContext(LocaleHelper.wrap(base));
    }

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        
requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setStatusBarColor(Color.BLACK);
        getWindow().setNavigationBarColor(Color.BLACK);
        try {
            item = WallpaperItem.fromJson(new JSONObject(getIntent().getStringExtra("item")));
        } catch (Throwable ignored) {}
        if (item == null) { finish(); return; }
        playShort = FwPrefs.integer(this, FwPrefs.KEY_PLAY_H, 0);
        playFps = FwPrefs.integer(this, FwPrefs.KEY_PLAY_FPS, 0);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        display = new FrameLayout(this);
        display.setBackgroundColor(Color.BLACK);
        root.addView(display, new FrameLayout.LayoutParams(-1, -1));

        loadingPanel = MintUi.col(this);
        loadingPanel.setGravity(Gravity.CENTER);
        loadingPanel.setBackgroundColor(0x66000000);
        loadingBar = new ProgressBar(this);
        loadingBar.setIndeterminate(true);
        if (Build.VERSION.SDK_INT >= 21) {
            loadingBar.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(0xFF16B98C));
        }
        LinearLayout.LayoutParams blp0 = new LinearLayout.LayoutParams(MintUi.dp(this, 34), MintUi.dp(this, 34));
        loadingPanel.addView(loadingBar, blp0);
        loading = MintUi.tv(this, "加载中…", 13, 0xFFFFFFFF);
        loading.setGravity(Gravity.CENTER);
        loading.setPadding(0, MintUi.dp(this, 8), 0, 0);
        loadingPanel.addView(loading);
        root.addView(loadingPanel, new FrameLayout.LayoutParams(-1, -1));

        topBar = buildTopBar();
        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(-1, -2, Gravity.TOP);
        tlp.leftMargin = MintUi.dp(this, 10); tlp.rightMargin = MintUi.dp(this, 10); tlp.topMargin = MintUi.dp(this, 10);
        root.addView(topBar, tlp);

        bottomBar = buildBottomBar();
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        blp.leftMargin = MintUi.dp(this, 10); blp.rightMargin = MintUi.dp(this, 10); blp.bottomMargin = MintUi.dp(this, 12);
        root.addView(bottomBar, blp);

        setContentView(root);
        updateSaveVisibility();
        updateThreeD();
        loadMedia();
    }

    private LinearLayout buildTopBar() {
        LinearLayout bar = MintUi.row(this);
        bar.setPadding(MintUi.dp(this, 6), MintUi.dp(this, 6), MintUi.dp(this, 6), MintUi.dp(this, 6));
        bar.setBackground(MintUi.stroke(this, 0xF2FFFFFF, 18, 0x33FFFFFF, 1));
        if (Build.VERSION.SDK_INT >= 21) bar.setElevation(MintUi.dp(this, 8));
        TextView back = roundIcon("‹", 20);
        back.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { finish(); } });
        bar.addView(back);
        LinearLayout titles = MintUi.col(this);
        title = MintUi.tv(this, item.title == null ? "壁纸" : item.title, 15, MintPalette.TEXT, true);
        title.setMaxLines(1);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        titles.addView(title);
        titles.addView(MintUi.tv(this, L.source(this, item) + " · " + Caps.describe(item), 10, MintPalette.TEXT_SUB));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, -2, 1f);
        tlp.leftMargin = MintUi.dp(this, 8);
        bar.addView(titles, tlp);
        TextView fav = roundIcon(Favorites.contains(this, item) ? "♥" : "♡", 18);
        fav.setTextColor(Favorites.contains(this, item) ? MintPalette.PRIMARY : MintPalette.TEXT_SUB);
        fav.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Favorites.toggle(ViewerActivity.this, item);
                boolean on = Favorites.contains(ViewerActivity.this, item);
                fav.setText(on ? "♥" : "♡");
                fav.setTextColor(on ? MintPalette.PRIMARY : MintPalette.TEXT_SUB);
                MintAnim.pop(fav);
                Toast.makeText(ViewerActivity.this, on ? "已收藏" : "已取消收藏", Toast.LENGTH_SHORT).show();
            }
        });
        bar.addView(fav);
        TextView more = roundIcon("⋯", 18);
        more.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { showMore(); } });
        bar.addView(more);
        return bar;
    }

    private TextView roundIcon(String text, float size) {
        TextView t = MintUi.tv(this, text, size, MintPalette.TEXT, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(MintUi.ripple(this, MintUi.bg(this, 0x00FFFFFF, 16), 0x2216B98C));
        t.setLayoutParams(new LinearLayout.LayoutParams(MintUi.dp(this, 38), MintUi.dp(this, 38)));
        MintUi.press(t);
        return t;
    }

    private LinearLayout buildBottomBar() {
        LinearLayout bar = MintUi.col(this);
        bar.setPadding(MintUi.dp(this, 12), MintUi.dp(this, 10), MintUi.dp(this, 12), MintUi.dp(this, 10));
        bar.setBackground(MintUi.stroke(this, 0xF2FFFFFF, 20, 0x33FFFFFF, 1));
        if (Build.VERSION.SDK_INT >= 21) bar.setElevation(MintUi.dp(this, 8));
        LinearLayout info = MintUi.row(this);
        LinearLayout col = MintUi.col(this);
        col.addView(MintUi.tv(this, L.source(this, item), 11, MintPalette.TEXT_SUB));
        quality = MintUi.tv(this, qualityText(), 11, MintPalette.TEXT, true);
        col.addView(quality);
        info.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
        threeD = MintUi.tv(this, "3D", 11, MintPalette.CHIP_TEXT, true);
        threeD.setPadding(MintUi.dp(this, 9), MintUi.dp(this, 6), MintUi.dp(this, 9), MintUi.dp(this, 6));
        threeD.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { toggleThreeD(); }
        });
        info.addView(threeD);
        TextView q = MintUi.tv(this, "画质", 11, MintPalette.PRIMARY_DEEP, true);
        q.setPadding(MintUi.dp(this, 10), MintUi.dp(this, 6), MintUi.dp(this, 10), MintUi.dp(this, 6));
        q.setBackground(MintUi.stroke(this, MintPalette.SURFACE_ALT, 12, MintPalette.DIVIDER, 1));
        q.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { showQuality(); } });
        info.addView(q);
        bar.addView(info);
        bar.addView(MintUi.spacer(this, 7));

        LinearLayout actions = MintUi.row(this);
        TextView apply = mainButton("应用", MintPalette.PRIMARY);
        apply.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { showApply(); } });
        actions.addView(apply, new LinearLayout.LayoutParams(0, MintUi.dp(this, 44), 1f));
        saveAction = mainButton("保存", MintPalette.SURFACE_ALT);
        saveAction.setTextColor(MintPalette.PRIMARY_DEEP);
        saveAction.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { showSave(); } });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, MintUi.dp(this, 44), 1f);
        slp.leftMargin = MintUi.dp(this, 7);
        actions.addView(saveAction, slp);
        bar.addView(actions);
        return bar;
    }

    private TextView mainButton(String text, int bg) {
        TextView t = MintUi.tv(this, text, 13, bg == MintPalette.PRIMARY ? MintPalette.ON_PRIMARY : MintPalette.TEXT, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(MintUi.ripple(this, MintUi.bg(this, bg, 14), 0x33FFFFFF));
        MintUi.press(t);
        return t;
    }

    private String qualityText() {
        String play = playShort <= 0 ? "原始" : Caps.labelRes(playShort);
        if (item.fps > 0) play += " · " + (playFps <= 0 ? "原帧率" : (playFps + " fps"));
        return "播放 " + play;
    }

    // ---------- 媒体 ----------
    private void loadMedia() {
        display.removeAllViews();
        loadingPanel.setVisibility(View.VISIBLE);
        loadingBar.setVisibility(View.VISIBLE);
        loading.setText("加载中…");
        if (item.isVideo()) loadVideo();
        else if (item.isGif()) loadGif();
        else loadImage();
    }

    private void loadImage() {
        final LayerCanvasView image = new LayerCanvasView(this);
        display.addView(image, new FrameLayout.LayoutParams(-1, -1));
        mediaView = image;
        image.setReady(new LayerCanvasView.Ready() {
            @Override public void onReady(boolean ok) {
                if (isFinishing() || isDestroyed()) return;
                loadingPanel.setVisibility(ok ? View.GONE : View.VISIBLE);
                loadingBar.setVisibility(ok ? View.GONE : View.VISIBLE);
                if (!ok) { loading.setText("图片加载失败\n检查网络或换一个源"); return; }
                quality.setText(qualityText());
                updateSaveVisibility();
                startShake(image);
            }
        });
        image.setItem(item);
    }

    private void loadVideo() {
        final VideoView video = new VideoView(this);
        video.setBackgroundColor(Color.BLACK);
        int[] size = Caps.targetSize(item, playShort);
        FrameLayout.LayoutParams lp = size[0] > 0 ? new FrameLayout.LayoutParams(size[0], size[1], Gravity.CENTER)
                : new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER);
        display.addView(video, lp);
        mediaView = video;
        final String direct = item.isLocal() ? item.localPath : previewVideoUrl(item.fullUrl);
        if (direct == null || direct.length() == 0) { loading.setText("没有视频地址"); return; }
        if (item.isLocal()) {
            video.setVideoURI(Uri.fromFile(new java.io.File(direct)));
            attachVideo(video);
            return;
        }
        loading.setText("正在缓存视频…");
        new Thread(new Runnable() {
            @Override public void run() {
                final java.io.File f = MediaCache.video(ViewerActivity.this, direct);
                ui.post(new Runnable() {
                    @Override public void run() {
                        if (f == null || !f.exists() || f.length() <= 1024) {
                            showVideoFallback();
                        } else {
                            video.setVideoURI(Uri.fromFile(f));
                            attachVideo(video);
                        }
                    }
                });
            }
        }, "fw-viewer-cache").start();
    }

    private void attachVideo(final VideoView video) {
        final Runnable videoTimeout = new Runnable() {
            @Override public void run() {
                if (loading.getVisibility() == View.VISIBLE) showVideoFallback();
            }
        };
        ui.postDelayed(videoTimeout, 12000);
        video.setOnPreparedListener(new android.media.MediaPlayer.OnPreparedListener() {
            @Override public void onPrepared(android.media.MediaPlayer mp) {
                ui.removeCallbacks(videoTimeout);
                mp.setLooping(true);
                mp.setVolume(0f, 0f);
                loadingPanel.setVisibility(View.GONE);
                loadingBar.setVisibility(View.GONE);
                video.start();
                new Thread(new Runnable() {
                    @Override public void run() {
                        MediaProbe.fill(item);
                        ui.post(new Runnable() {
                            @Override public void run() { quality.setText(qualityText()); updateSaveVisibility(); }
                        });
                    }
                }, "fw-video-probe").start();
                isPlaying = true;
                startShake(video);
            }
        });
        video.setOnErrorListener(new android.media.MediaPlayer.OnErrorListener() {
            @Override public boolean onError(android.media.MediaPlayer mp, int what, int extra) {
                ui.removeCallbacks(videoTimeout);
                showVideoFallback();
                return true;
            }
        });
        video.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (video.isPlaying()) { video.pause(); isPlaying = false; }
                else { video.start(); isPlaying = true; }
            }
        });
    }

    /** 预览页先用 360p，缓存快、解码轻；真正设为桌面壁纸仍用条目里的高清地址。 */
    private String previewVideoUrl(String url) {
        if (url == null) return null;
        String u = url;
        if (u.contains("-720.mp4")) u = u.replace("-720.mp4", "-360.mp4");
        else if (u.contains("-1080.mp4")) u = u.replace("-1080.mp4", "-360.mp4");
        else if (u.contains("-540.mp4")) u = u.replace("-540.mp4", "-360.mp4");
        return u;
    }

    private void showVideoFallback() {
        display.removeAllViews();
        ImageView still = new ImageView(this);
        still.setScaleType(ImageView.ScaleType.FIT_CENTER);
        still.setBackgroundColor(Color.BLACK);
        display.addView(still, new FrameLayout.LayoutParams(-1, -1));
        ImageLoader.load(this, item, still, 0);
        loadingBar.setVisibility(View.GONE);
        loadingPanel.setVisibility(View.VISIBLE);
        loading.setText("视频无法播放，已显示预览图\n换一个视频或检查网络");
        mediaView = still;
    }

    private void loadGif() {
        GifView gif = new GifView(this);
        display.addView(gif, new FrameLayout.LayoutParams(-1, -1));
        mediaView = gif;
        if (item.isLocal()) gif.setPath(item.localPath);
        else gif.loadUrl(item.fullUrl);
        loading.setText("正在加载 GIF…");
        ui.postDelayed(new Runnable() {
            @Override public void run() {
                if (isFinishing() || isDestroyed()) return;
                loadingPanel.setVisibility(View.GONE);
                loadingBar.setVisibility(View.GONE);
            }
        }, 650);
        startShake(gif);
    }

    private void startShake(View target) {
        if (shake != null) shake.stop();
        int effect = FwPrefs.bool(this, FwPrefs.KEY_3D, false)
                ? FwPrefs.integer(this, FwPrefs.KEY_EFFECT, 2) : 0;
        if (effect <= 0) { resetTransform(); return; }
        shake = new ShakeParallax(this, new ShakeParallax.Listener() {
            @Override public void onParallax(float dx, float dy, float ax, float ay) {
                if (mediaView == null) return;
                if (mediaView instanceof LayerCanvasView) ((LayerCanvasView) mediaView).setDepth(dx, dy, ax, ay);
                else if (mediaView instanceof ParallaxImageView) ((ParallaxImageView) mediaView).apply(dx, dy, ax, ay);
                else {
                    mediaView.setTranslationX(dx * MintUi.dp(ViewerActivity.this, 24));
                    mediaView.setTranslationY(dy * MintUi.dp(ViewerActivity.this, 24));
                }
            }
        });
        shake.setEffect(effect);
        shake.start();
    }

    private void resetTransform() {
        if (mediaView == null) return;
        mediaView.setTranslationX(0f);
        mediaView.setTranslationY(0f);
        if (mediaView instanceof LayerCanvasView) ((LayerCanvasView) mediaView).clearDepth();
        if (mediaView instanceof ParallaxImageView) {
            ((ParallaxImageView) mediaView).setRotationX(0f);
            ((ParallaxImageView) mediaView).setRotationY(0f);
        }
    }

    private void toggleThreeD() {
        boolean on = !FwPrefs.bool(this, FwPrefs.KEY_3D, false);
        FwPrefs.setBool(this, FwPrefs.KEY_3D, on);
        updateThreeD();
        if (on) { if (mediaView != null) startShake(mediaView); }
        else { if (shake != null) shake.stop(); resetTransform(); }
        Toast.makeText(this, L.tr(this, on ? "3D 已开启（≤5°）" : "3D 已关闭"), Toast.LENGTH_SHORT).show();
    }

    private void updateThreeD() {
        if (threeD == null) return;
        boolean on = FwPrefs.bool(this, FwPrefs.KEY_3D, false);
        threeD.setText(L.tr(this, on ? "3D 开" : "3D 关"));
        threeD.setTextColor(on ? MintPalette.ON_PRIMARY : MintPalette.TEXT_SUB);
        threeD.setBackground(MintUi.stroke(this, on ? MintPalette.PRIMARY : MintPalette.SURFACE_ALT,
                12, on ? MintPalette.PRIMARY : MintPalette.DIVIDER, 1));
    }

    @Override protected void onResume() {
        super.onResume();
        if (shake != null) shake.start();
    }

    @Override protected void onPause() {
        if (shake != null) shake.stop();
        super.onPause();
    }

    @Override public void onParallax(float dx, float dy, float angleX, float angleY) {}

    private boolean canSave() {
        if (item == null) return false;
        if (item.isGif()) return true;
        return !Caps.saveRes(item, FwPrefs.integer(this, FwPrefs.KEY_SAVE_H, 0)).isEmpty();
    }

    private void updateSaveVisibility() {
        if (saveAction != null) saveAction.setVisibility(canSave() ? View.VISIBLE : View.GONE);
    }

    // ---------- 画质 ----------
    private void showQuality() {
        LinearLayout body = MintUi.body(this);
        body.addView(MintUi.tv(this, "播放分辨率", 12, MintPalette.PRIMARY_DEEP, true));
        List<Caps.Option> res = Caps.playRes(item, FwPrefs.integer(this, FwPrefs.KEY_PLAY_H, 0));
        for (final Caps.Option o : res) {
            LinearLayout row = option(o.label, playShort == o.value);
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    playShort = o.value;
                    FwPrefs.setInt(ViewerActivity.this, FwPrefs.KEY_PLAY_H, playShort);
                    quality.setText(qualityText());
                    loadMedia();
                    MintAnim.pop(quality);
                }
            });
            body.addView(row);
        }
        if (item.fps > 0 && !item.isVideo() == false) {
            body.addView(MintUi.spacer(this, 10));
            body.addView(MintUi.tv(this, "播放帧率", 12, MintPalette.PRIMARY_DEEP, true));
            for (final Caps.Option o : Caps.playFps(item)) {
                LinearLayout row = option(o.label, playFps == o.value);
                row.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        playFps = o.value;
                        FwPrefs.setInt(ViewerActivity.this, FwPrefs.KEY_PLAY_FPS, playFps);
                        quality.setText(qualityText());
                    }
                });
                body.addView(row);
            }
        }
        body.addView(MintUi.tv(this, "没有的档位不显示；视频播放分辨率是渲染上限，帧率由解码器决定。", 10, MintPalette.TEXT_SUB));
        MintSheet.show(this, "播放画质", body, 0.58f, true);
    }

    private LinearLayout option(String label, boolean on) {
        LinearLayout row = MintUi.row(this);
        row.setPadding(MintUi.dp(this, 12), MintUi.dp(this, 11), MintUi.dp(this, 12), MintUi.dp(this, 11));
        row.setBackground(MintUi.ripple(this, MintUi.stroke(this, on ? MintPalette.SURFACE_ALT : MintPalette.SURFACE,
                14, on ? MintPalette.PRIMARY : MintPalette.DIVIDER, 1), 0x2216B98C));
        row.addView(MintUi.tv(this, label, 14, on ? MintPalette.PRIMARY_DEEP : MintPalette.TEXT, on),
                new LinearLayout.LayoutParams(0, -2, 1f));
        if (on) row.addView(MintUi.tv(this, "✓", 16, MintPalette.PRIMARY, true));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = MintUi.dp(this, 6);
        row.setLayoutParams(lp);
        MintUi.press(row);
        return row;
    }

    // ---------- 保存 ----------
    private void showSave() {
        List<Caps.Option> res = Caps.saveRes(item, FwPrefs.integer(this, FwPrefs.KEY_SAVE_H, 0));
        if (item.isGif()) {
            LinearLayout body = MintUi.body(this);
            body.addView(MintUi.tv(this, "GIF 原样保存，不重新编码；不提供伪 2K/4K。", 12, MintPalette.TEXT_SUB));
            TextView go = saveButton();
            final android.app.Dialog[] d = new android.app.Dialog[1];
            go.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    d[0].dismiss();
                    MediaSaver.save(ViewerActivity.this, item, 0, 0, saveCallback());
                }
            });
            body.addView(go, new LinearLayout.LayoutParams(-1, MintUi.dp(this, 46)));
            d[0] = MintSheet.show(this, "保存 GIF", body, 0.36f, false);
            return;
        }
        if (res.isEmpty()) {
            toast(item.isVideo() ? "这个视频没有更低的可用档位，已隐藏保存" : "这个源没有更低的可用档位，已隐藏保存");
            updateSaveVisibility();
            return;
        }
        final int[] chosenRes = {res.get(0).value};
        final int[] chosenFps = {FwPrefs.integer(this, FwPrefs.KEY_SAVE_FPS, 0)};
        LinearLayout body = MintUi.body(this);
        body.addView(MintUi.tv(this, "保存分辨率（原始 + 源真实拥有的更低档位）", 12, MintPalette.PRIMARY_DEEP, true));
        for (final Caps.Option o : res) {
            LinearLayout row = option(o.label, chosenRes[0] == o.value);
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    chosenRes[0] = o.value;
                    for (int i = 0; i < body.getChildCount(); i++) {
                        View x = body.getChildAt(i);
                        if (x instanceof LinearLayout && x.getTag() != null && "res".equals(x.getTag())) {
                            // 重建太麻烦；保留当前选择即可
                        }
                    }
                }
            });
            body.addView(row);
        }
        if (item.isVideo() && item.fps > 0) {
            body.addView(MintUi.spacer(this, 9));
            body.addView(MintUi.tv(this, "保存帧率（原始 + 更低档位）", 12, MintPalette.PRIMARY_DEEP, true));
            for (final Caps.Option o : Caps.saveFps(item)) {
                LinearLayout row = option(o.label, chosenFps[0] == o.value);
                row.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { chosenFps[0] = o.value; }
                });
                body.addView(row);
            }
        }
        TextView go = saveButton();
        final android.app.Dialog[] d = new android.app.Dialog[1];
        go.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                d[0].dismiss();
                MediaSaver.save(ViewerActivity.this, item, chosenRes[0],
                        item.isVideo() ? chosenFps[0] : 0, saveCallback());
            }
        });
        body.addView(go, new LinearLayout.LayoutParams(-1, MintUi.dp(this, 46)));
        d[0] = MintSheet.show(this, "保存画质", body, 0.72f, true);
    }

    private TextView saveButton() {
        TextView t = MintUi.tv(this, "开始保存", 14, MintPalette.ON_PRIMARY, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(MintUi.ripple(this, MintUi.bg(this, MintPalette.PRIMARY, 14), 0x33FFFFFF));
        MintUi.press(t);
        return t;
    }

    private MediaSaver.Callback saveCallback() {
        return new MediaSaver.Callback() {
            @Override public void done(boolean ok, String message) {
                Toast.makeText(ViewerActivity.this, message, Toast.LENGTH_LONG).show();
            }
        };
    }

    // ---------- 应用 ----------
    private void showApply() {
        if (item != null && !item.isVideo() && !item.isGif()) {
            CropActivity.start(this, item);
            return;
        }
        LinearLayout body = MintUi.body(this);
        body.addView(MintUi.tv(this, "当前：" + item.title + "  ·  " + Caps.describe(item), 12, MintPalette.TEXT_SUB));
        body.addView(MintUi.spacer(this, 8));
        final android.app.Dialog[] d = new android.app.Dialog[1];
        if (!item.isVideo() && !item.isGif()) {
            addApplyRow(body, "应用背景（横屏 / 竖屏）", "先看真实方向与 3D 预览，再进入系统确认", new Runnable() {
                @Override public void run() {
                    if (d[0] != null) d[0].dismiss();
                    OrientationPreviewSheet.show(ViewerActivity.this, item);
                }
            });
        } else {
            addApplyRow(body, "更新当前方向，保留另一方向", "横竖双壁纸只换当前方向这一张", new Runnable() {
                @Override public void run() { applyLive(item, false, false); if (d[0] != null) d[0].dismiss(); }
            });
        }
        addApplyRow(body, "只设这一个（清除另一方向）", "单壁纸模式", new Runnable() {
            @Override public void run() { applyLive(item, true, false); if (d[0] != null) d[0].dismiss(); }
        });
        addApplyRow(body, "竖屏 + 横屏同一张", "旋转时交叉淡入", new Runnable() {
            @Override public void run() { applyLive(item, false, true); if (d[0] != null) d[0].dismiss(); }
        });
        if (!item.isVideo() && !item.isGif()) {
            addApplyRow(body, "设为静态壁纸",
                    FwPrefs.bool(this, FwPrefs.KEY_3D, false)
                            ? "3D 已开启：改用动态服务，传感器才会生效" : "直接写系统壁纸；关闭 3D 时不受动态服务影响",
                    new Runnable() {
                @Override public void run() {
                    if (FwPrefs.bool(ViewerActivity.this, FwPrefs.KEY_3D, false)) {
                        toast("3D 需要动态壁纸服务，已改为应用动态壁纸");
                        applyLive(item, true, false);
                    } else {
                        WallpaperSetter.setStatic(ViewerActivity.this, item);
                    }
                    if (d[0] != null) d[0].dismiss();
                }
            });
        }
        body.addView(MintUi.tv(this, "动态壁纸会打开系统选择器，必须由你确认；双壁纸由同一个服务按方向切换。", 10, MintPalette.TEXT_SUB));
        d[0] = MintSheet.show(this, "应用壁纸", body, 0.62f, false);
    }

    private void addApplyRow(LinearLayout body, String title, String sub, final Runnable action) {
        LinearLayout row = MintUi.row(this);
        row.setPadding(MintUi.dp(this, 12), MintUi.dp(this, 11), MintUi.dp(this, 12), MintUi.dp(this, 11));
        row.setBackground(MintUi.ripple(this, MintUi.stroke(this, MintPalette.SURFACE, 14, MintPalette.DIVIDER, 1), 0x2216B98C));
        LinearLayout col = MintUi.col(this);
        col.addView(MintUi.tv(this, title, 14, MintPalette.TEXT, true));
        col.addView(MintUi.tv(this, sub, 10, MintPalette.TEXT_SUB));
        row.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
        row.addView(MintUi.tv(this, "›", 20, MintPalette.PRIMARY, true));
        row.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { action.run(); } });
        MintUi.press(row);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = MintUi.dp(this, 7);
        body.addView(row, lp);
    }

    private void applyLive(WallpaperItem it, boolean clearOther, boolean dualSame) {
        WallpaperConfig cfg = WallpaperConfig.read(this);
        cfg.effect = FwPrefs.bool(this, FwPrefs.KEY_3D, false)
                ? FwPrefs.integer(this, FwPrefs.KEY_EFFECT, 2) : 0;
        cfg.rotateLandscape = false;
        if (dualSame) {
            cfg.mode = WallpaperConfig.MODE_DUAL;
            cfg.portrait = it; cfg.landscape = it;
        } else if (clearOther) {
            cfg.mode = WallpaperConfig.MODE_SINGLE;
            if (it.portrait()) { cfg.portrait = it; cfg.landscape = null; }
            else { cfg.landscape = it; cfg.portrait = null; }
        } else {
            if (it.portrait()) cfg.portrait = it; else cfg.landscape = it;
            cfg.mode = (cfg.portrait != null && cfg.landscape != null) ? WallpaperConfig.MODE_DUAL : WallpaperConfig.MODE_SINGLE;
        }
        cfg.save(this);
        WallpaperSetter.launchLive(this);
    }

    private void showLayers() {
        LinearLayout body = MintUi.body(this);
        body.addView(MintUi.tv(this, "列表从上到下为由后到前；角度负值即反向。每层最大 5°。", 11, MintPalette.TEXT_SUB));
        body.addView(MintUi.spacer(this, 8));
        final List<WallpaperLayer> layers = LayerRenderer.sorted(item);
        ScrollView scroll = new ScrollView(this);
        LinearLayout list = MintUi.col(this);
        for (int i = 0; i < layers.size(); i++) {
            final WallpaperLayer layer = layers.get(i);
            LinearLayout row = MintUi.col(this);
            row.setPadding(MintUi.dp(this, 10), MintUi.dp(this, 8), MintUi.dp(this, 10), MintUi.dp(this, 8));
            row.setBackground(MintUi.stroke(this, MintPalette.SURFACE, 14, MintPalette.DIVIDER, 1));
            LinearLayout head = MintUi.row(this);
            TextView name = MintUi.tv(this, (i + 1) + " · " + layer.name, 13, MintPalette.TEXT, true);
            name.setMaxLines(1);
            head.addView(name, new LinearLayout.LayoutParams(0, -2, 1f));
            TextView up = MintUi.tv(this, "↑", 16, MintPalette.PRIMARY, true);
            TextView down = MintUi.tv(this, "↓", 16, MintPalette.PRIMARY, true);
            up.setPadding(MintUi.dp(this, 7), 0, MintUi.dp(this, 7), 0);
            down.setPadding(MintUi.dp(this, 7), 0, MintUi.dp(this, 7), 0);
            head.addView(up); head.addView(down);
            row.addView(head);
            final TextView angleText = MintUi.tv(this, "倾斜 " + fmtAngle(layer.angle), 10, MintPalette.TEXT_SUB);
            row.addView(angleText);
            SeekBar bar = new SeekBar(this);
            bar.setMax(100);
            bar.setProgress((int) Math.round((layer.angle + 5f) * 10f));
            bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    layer.angle = progress / 10f - 5f;
                    angleText.setText("倾斜 " + fmtAngle(layer.angle));
                }
                @Override public void onStartTrackingTouch(SeekBar seekBar) {}
                @Override public void onStopTrackingTouch(SeekBar seekBar) {
                    Uploads.update(ViewerActivity.this, item);
                    refreshLayers();
                }
            });
            row.addView(bar, new LinearLayout.LayoutParams(-1, MintUi.dp(this, 34)));
            up.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (layer.order <= 0) return;
                    swapOrder(item, layer.order, layer.order - 1);
                    Uploads.update(ViewerActivity.this, item);
                    refreshLayers();
                    if (body.getParent() != null) {}
                }
            });
            down.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (layer.order >= item.layers.size() - 1) return;
                    swapOrder(item, layer.order, layer.order + 1);
                    Uploads.update(ViewerActivity.this, item);
                    refreshLayers();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.bottomMargin = MintUi.dp(this, 7);
            list.addView(row, lp);
        }
        scroll.addView(list);
        body.addView(scroll, new LinearLayout.LayoutParams(-1, MintUi.dp(this, 300)));
        MintSheet.show(this, "图层 / 3D 角度", body, 0.78f, true);
    }

    private void swapOrder(WallpaperItem it, int a, int b) {
        if (it == null) return;
        int oa = -1, ob = -1;
        for (WallpaperLayer l : it.layers) {
            if (l.order == a) oa = it.layers.indexOf(l);
            if (l.order == b) ob = it.layers.indexOf(l);
        }
        if (oa >= 0) it.layers.get(oa).order = b;
        if (ob >= 0) it.layers.get(ob).order = a;
    }

    private void refreshLayers() {
        if (mediaView instanceof LayerCanvasView) ((LayerCanvasView) mediaView).setItem(item);
    }

    private String fmtAngle(float a) {
        return String.format(java.util.Locale.US, "%+.1f°", Math.max(-5f, Math.min(5f, a)));
    }

    private void showMore() {
        LinearLayout body = MintUi.body(this);
        if (item.hasLayers()) {
            addMore(body, "图层顺序 / 3D 角度", new Runnable() { @Override public void run() { showLayers(); } });
        }
        addMore(body, "保存到相册", new Runnable() { @Override public void run() { showSave(); } });
        addMore(body, "查看原图 / 来源页", new Runnable() {
            @Override public void run() {
                String u = item.pageUrl != null && item.pageUrl.length() > 0 ? item.pageUrl : item.fullUrl;
                if (u == null || u.length() == 0) { toast("这个本地文件没有来源页"); return; }
                try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(u))); }
                catch (ActivityNotFoundException e) { toast("没有浏览器"); }
            }
        });
        addMore(body, "来源与许可", new Runnable() {
            @Override public void run() {
                toast(item.sourceName + " · " + item.license + " · 作者：" + (item.author == null ? "未标注" : item.author));
            }
        });
        MintSheet.show(this, "更多", body, 0.5f, false);
    }

    private void addMore(LinearLayout body, String text, final Runnable action) {
        TextView t = MintUi.tv(this, text, 14, MintPalette.TEXT, true);
        t.setPadding(MintUi.dp(this, 12), MintUi.dp(this, 13), MintUi.dp(this, 12), MintUi.dp(this, 13));
        t.setBackground(MintUi.ripple(this, MintUi.stroke(this, MintPalette.SURFACE, 14, MintPalette.DIVIDER, 1), 0x2216B98C));
        t.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { action.run(); } });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = MintUi.dp(this, 7);
        body.addView(t, lp);
    }

    private void toast(String s) { L.toast(this, s); }

    @Override public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        recreate();
    }
}
