package com.inkshelf.reader;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/** Immersive manga reader: full-width pages, vertical pan, smooth paging, whole-chapter pre-cache. */
public class ReaderActivity extends Activity {
    private static final int BG = 0xFF07090C;
    private static final int INK = 0xFF57DFB8;
    private static final int TEXT = 0xFFF4FFFB;
    private static final int SUB = 0xFF9FB6AE;
    private static final int CARD = 0xD90D1114;

    private Store.Manga manga;
    private Store.Chapter chapter;
    private int chapterIndex;
    private int index;
    private ImageView image;
    private ImageView image2;
    private final List<ImageView> pageImages = new ArrayList<>();
    private final List<Integer> pageImageChapter = new ArrayList<>();
    private final List<Integer> pageImageIndex = new ArrayList<>();
    private final java.util.Set<Integer> webtoonLoaded = new java.util.HashSet<>();
    private final java.util.Set<Integer> webtoonLoadedPages = new java.util.HashSet<>();
    private LinearLayout webtoonCol;
    private boolean webtoonLoading;
    private FrameLayout pageBox;
    private FrameLayout readerRoot;
    private FrameLayout overlay;
    private LinearLayout header;
    private LinearLayout bottomCard;
    private TextView pageText;
    private TextView bottomPage;
    private TextView chapterText;
    private TextView modeBtn;
    private SeekBar seek;
    private ScrollView pageScroll;
    private ScrollView webtoonScroll;
    private GestureDetector gesture;
    private ScaleGestureDetector scale;
    private ProgressBar loadingBar;
    private TextView loadingTitle;
    private TextView loadingDetail;
    private LinearLayout cacheBanner;
    private TextView cacheBannerLabel;
    private TextView cacheBannerHint;
    private boolean cacheBannerSticky;
    private boolean prefetching;
    private boolean prefetchDone;
    private boolean destroyed;
    private final java.util.Set<Integer> prefetched = new java.util.HashSet<>();
    private int prefetchDonePages;
    private int prefetchTotalPages;
    private int prefetchDoneChapters;
    private String mode;
    private boolean tapPage;
    private int tapRatio;
    private String filterMode;
    private boolean cropMode;
    private long started;
    private final Handler H = new Handler(Looper.getMainLooper());
    private Runnable autoHide;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        
        SpringStyle.install(this);
getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        if (Build.VERSION.SDK_INT >= 28) {
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(lp);
        }
        immersive();
        manga = Store.manga(getIntent().getStringExtra("id"), this);
        if (manga == null) { finish(); return; }
        if (manga.chapters.isEmpty()) {
            Store.Chapter ch = new Store.Chapter();
            ch.id = manga.id + "-c1"; ch.title = "全本"; ch.pages.addAll(manga.pages);
            manga.chapters.add(ch);
        }
        chapterIndex = Math.max(0, Math.min(manga.chapters.size() - 1,
                getIntent().getIntExtra("chapter", manga.chapterIndex)));
        chapter = manga.chapters.get(chapterIndex);
        android.content.SharedPreferences sp = Store.sp(this);
        mode = sp.getString("reader_mode", "webtoon");
        if (!sp.getBoolean("reader_webtoon_v3", false)) {
            mode = "webtoon";
            sp.edit().putString("reader_mode", "webtoon").putBoolean("reader_webtoon_v3", true).apply();
        }
        tapPage = Store.sp(this).getBoolean("reader_tap_page", false);
        tapRatio = Store.sp(this).getInt("reader_tap_ratio", 30);
        filterMode = Store.sp(this).getString("reader_filter", "none");
        cropMode = Store.sp(this).getBoolean("reader_crop", false);
        Lock.gate(this, () -> prepare(getIntent().getIntExtra("page", manga.pageIndex)));
    }

    private void immersive() {
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
    }

    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) immersive();
    }

    /** Fetch page URLs, then cache every page before the reader is shown. */
    private void prepare(int targetPage) {
        if (chapter.pages.isEmpty() && chapter.remoteId != null && chapter.remoteId.length() > 0) {
            showCacheScreen("正在读取章节", "获取页列表…", 0, 0);
            RemoteSource.loadPages(this, manga, chapter, (pages, error) -> runOnUiThread(() -> {
                if (error != null || pages == null || pages.isEmpty()) {
                    showCacheError("章节加载失败：" + error, () -> prepare(targetPage));
                    return;
                }
                chapter.pages.clear();
                chapter.pages.addAll(pages);
                chapter.pageCount = pages.size();
                manga.total = Math.max(manga.total, pages.size());
                Store.save(this, manga);
                beginCache(targetPage);
            }));
        } else if (chapter.pages.isEmpty()) {
            Tr.toast(this, "这一章没有可读页面", Toast.LENGTH_SHORT).show();
            finish();
        } else {
            beginCache(targetPage);
        }
    }

    private void beginCache(int targetPage) {
        int total = chapter.pages.size();
        if (OfflineCache.chapterCached(this, manga, chapterIndex)) {
            enterReader(targetPage, true, total);
            return;
        }
        showCacheScreen("正在缓存本章", "0 / " + total + " 页", 0, total);
        OfflineCache.cache(this, manga, chapterIndex, new OfflineCache.Callback() {
            @Override public void onProgress(int done, int totalPages, String message) {
                runOnUiThread(() -> updateCacheScreen(done, totalPages, message));
            }
            @Override public void onDone(boolean ok, String message) {
                runOnUiThread(() -> {
                    if (ok) enterReader(targetPage, false, total);
                    else showCacheError(message, () -> beginCache(targetPage));
                });
            }
        });
    }

    private void showCacheScreen(String heading, String detail, int done, int total) {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(BG);
        GradientDrawable glow = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF14231E, BG});
        root.setBackground(glow);
        LinearLayout box = Ui.col(this);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(dp(28), 0, dp(28), 0);

        ImageView cover = new ImageView(this);
        cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
        GradientDrawable cbg = Ui.bg(this, 0xFF1A2421, 18);
        cover.setBackground(cbg);
        cover.setClipToOutline(true);
        ImageLoader.load(this, cover, manga.cover, 0xFF1A2421);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(dp(118), dp(166));
        clp.bottomMargin = dp(24);
        box.addView(cover, clp);
        cover.setAlpha(0.92f);
        cover.animate().scaleX(1.03f).scaleY(1.03f).setDuration(1400)
                .setInterpolator(new DecelerateInterpolator()).withEndAction(() ->
                cover.animate().scaleX(1f).scaleY(1f).setDuration(1400).start()).start();

        loadingTitle = Ui.tv(this, heading, 20, TEXT, true);
        loadingTitle.setGravity(Gravity.CENTER);
        box.addView(loadingTitle);
        TextView chapterName = Ui.tv(this, manga.title + " · " + chapter.title, 12, SUB);
        chapterName.setGravity(Gravity.CENTER);
        chapterName.setMaxLines(2);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nlp.topMargin = dp(8);
        box.addView(chapterName, nlp);
        loadingDetail = Ui.tv(this, detail, 12, INK, true);
        loadingDetail.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.topMargin = dp(18);
        box.addView(loadingDetail, dlp);

        loadingBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        loadingBar.setMax(Math.max(1, total));
        loadingBar.setProgress(done);
        loadingBar.setProgressTintList(ColorStateList.valueOf(INK));
        loadingBar.setProgressBackgroundTintList(ColorStateList.valueOf(0xFF26332E));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(6));
        blp.topMargin = dp(14);
        box.addView(loadingBar, blp);

        TextView note = Ui.tv(this, "整章缓存完成后自动进入阅读 · 页面已满宽显示", 10.5f, 0xFF7D918A);
        note.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams n2 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        n2.topMargin = dp(12);
        box.addView(note, n2);

        TextView back = Ui.tv(this, "返回书架", 12, SUB, true);
        back.setGravity(Gravity.CENTER);
        back.setBackground(Ui.strokeBg(this, 0x00000000, 0xFF3A4A44, 12, 1));
        back.setOnClickListener(v -> finish());
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(dp(130), dp(42));
        bl.topMargin = dp(22);
        box.addView(back, bl);

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.CENTER;
        root.addView(box, lp);
        setContentView(root);
    }

    private void updateCacheScreen(int done, int total, String message) {
        if (loadingBar == null) return;
        loadingBar.setMax(Math.max(1, total));
        loadingBar.setProgress(done);
        if (loadingDetail != null) loadingDetail.setText(done + " / " + total + " 页");
        if (loadingTitle != null) loadingTitle.setText(done >= total ? "缓存完成" : "正在缓存本章");
    }

    private void showCacheError(String msg, Runnable retryAction) {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(BG);
        LinearLayout box = Ui.col(this);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(dp(28), 0, dp(28), 0);
        box.addView(Ui.tv(this, "缓存未完成", 22, TEXT, true));
        TextView d = Ui.tv(this, msg + "\n已下载的页会保留，重试会从断点继续。", 12, SUB);
        d.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(16);
        box.addView(d, lp);
        TextView retry = Ui.button(this, null, "重试", INK, 0xFF06201A, 14);
        retry.setOnClickListener(v -> retryAction.run());
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
        rlp.topMargin = dp(24);
        box.addView(retry, rlp);
        TextView back = Ui.tv(this, "返回", 13, SUB, true);
        back.setGravity(Gravity.CENTER);
        back.setOnClickListener(v -> finish());
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        blp.topMargin = dp(10);
        box.addView(back, blp);
        FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        flp.gravity = Gravity.CENTER;
        root.addView(box, flp);
        setContentView(root);
    }

    private void enterReader(int targetPage, boolean cached, int total) {
        build();
        load(targetPage);
        started = System.currentTimeMillis();
        boolean more = hasUncachedChapters();
        showCacheBanner(total, cached, more);
        if (more) {
            readerRoot.postDelayed(this::prefetchNext, 700);
        }
        readerRoot.setAlpha(0f);
        readerRoot.animate().alpha(1f).setDuration(320).start();
    }

    private void build() {
        readerRoot = new FrameLayout(this);
        readerRoot.setBackgroundColor(readerBg());
        setContentView(readerRoot);

        pageBox = new FrameLayout(this);
        readerRoot.addView(pageBox, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        overlay = new FrameLayout(this);
        overlay.setVisibility(View.GONE);
        overlay.setClickable(false);
        FrameLayout.LayoutParams olp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        readerRoot.addView(overlay, olp);

        header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(12), statusHeight() + dp(6), dp(12), dp(18));
        GradientDrawable hg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xCC000000, 0x55000000, 0x00000000});
        header.setBackground(hg);
        FrameLayout.LayoutParams hlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.gravity = Gravity.TOP;
        overlay.addView(header, hlp);

        TextView back = Ui.tv(this, "‹", 30, TEXT, false);
        back.setGravity(Gravity.CENTER);
        back.setBackground(Ui.bg(this, 0x1FFFFFFF, 24));
        back.setOnClickListener(v -> finish());
        header.addView(back, new LinearLayout.LayoutParams(dp(44), dp(44)));
        header.addView(Ui.hspacer(this, 10));

        LinearLayout titles = Ui.col(this);
        TextView title = Ui.tv(this, manga.title, 15, TEXT, true);
        title.setMaxLines(1);
        titles.addView(title);
        chapterText = Ui.tv(this, chapter.title, 10.5f, SUB);
        chapterText.setMaxLines(1);
        titles.addView(chapterText);
        header.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        pageText = Ui.tv(this, "", 11, TEXT, true);
        pageText.setGravity(Gravity.CENTER);
        pageText.setBackground(Ui.bg(this, 0x26FFFFFF, 20));
        pageText.setPadding(dp(10), dp(6), dp(10), dp(6));
        header.addView(pageText);

        bottomCard = Ui.col(this);
        bottomCard.setBackground(Ui.bg(this, CARD, 22));
        bottomCard.setPadding(dp(16), dp(10), dp(16), dp(10));
        bottomCard.setElevation(dp(10));
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.gravity = Gravity.BOTTOM;
        blp.setMargins(dp(12), 0, dp(12), dp(18));
        overlay.addView(bottomCard, blp);

        LinearLayout progressRow = Ui.row(this);
        seek = new SeekBar(this);
        seek.setMax(1);
        seek.setProgressTintList(ColorStateList.valueOf(INK));
        seek.setThumbTintList(ColorStateList.valueOf(INK));
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
                if (fromUser && !"webtoon".equals(mode)) { load(progress); slideIn(true); }
            }
            @Override public void onStartTrackingTouch(SeekBar s) { pauseAutoHide(); }
            @Override public void onStopTrackingTouch(SeekBar s) { scheduleAutoHide(); }
        });
        progressRow.addView(seek, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        bottomPage = Ui.tv(this, "", 11, SUB, true);
        bottomPage.setMinWidth(dp(60));
        bottomPage.setGravity(Gravity.CENTER);
        progressRow.addView(bottomPage);
        bottomCard.addView(progressRow);

        LinearLayout actions = Ui.row(this);
        actions.setPadding(0, dp(2), 0, 0);
        actions.addView(control("目录", v -> safeDialog(this::chapterDialog)), new LinearLayout.LayoutParams(0, dp(40), 1f));
        modeBtn = control("左右", v -> safeDialog(this::modeDialog));
        actions.addView(modeBtn, new LinearLayout.LayoutParams(0, dp(40), 1f));
        actions.addView(control("书签", v -> safeAction(this::bookmark)), new LinearLayout.LayoutParams(0, dp(40), 1f));
        actions.addView(control("显示", v -> safeDialog(this::displayDialog)), new LinearLayout.LayoutParams(0, dp(40), 1f));
        bottomCard.addView(actions);

        gesture = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }
            @Override public boolean onSingleTapConfirmed(MotionEvent e) {
                if (tapPage && overlay.getVisibility() != View.VISIBLE && !"webtoon".equals(mode)) {
                    float x = e.getX() / Math.max(1f, pageBox.getWidth());
                    float r = tapRatio / 100f;
                    if (x < r) { prev(); return true; }
                    if (x > 1f - r) { next(); return true; }
                }
                toggleControls();
                return true;
            }
            @Override public boolean onDoubleTap(MotionEvent e) {
                if (image == null) return false;
                float s = image.getScaleX() > 1.1f ? 1f : 2f;
                image.animate().scaleX(s).scaleY(s).setDuration(180)
                        .setInterpolator(new DecelerateInterpolator()).start();
                return true;
            }
            @Override public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                if (e1 == null || e2 == null) return false;
                float dx = e2.getX() - e1.getX(), dy = e2.getY() - e1.getY();
                if ("webtoon".equals(mode)) return false;
                if ("vertical".equals(mode)) {
                    if (Math.abs(dy) > Math.abs(dx) && Math.abs(dy) > 60) {
                        boolean bottom = pageScroll == null || !pageScroll.canScrollVertically(1);
                        boolean top = pageScroll == null || !pageScroll.canScrollVertically(-1);
                        if (dy < 0 && bottom) { next(); return true; }
                        if (dy > 0 && top) { prev(); return true; }
                    }
                    return false;
                }
                if (Math.abs(dx) > Math.abs(dy) && Math.abs(dx) > 50) {
                    boolean right = dx > 0;
                    if ("rtl".equals(mode)) right = !right;
                    if (right) prev(); else next();
                    return true;
                }
                return false;
            }
        });
        scale = new ScaleGestureDetector(this, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override public boolean onScale(ScaleGestureDetector d) {
                if (image == null) return false;
                float s = Math.max(1f, Math.min(4f, image.getScaleX() * d.getScaleFactor()));
                image.setScaleX(s); image.setScaleY(s);
                return true;
            }
        });
    }

    private TextView control(String label, View.OnClickListener l) {
        TextView t = Ui.tv(this, label, 12, INK, true);
        t.setGravity(Gravity.CENTER);
        t.setOnClickListener(l);
        return t;
    }

    private int statusHeight() {
        int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
        return id > 0 ? getResources().getDimensionPixelSize(id) : dp(24);
    }

    private int dp(float v) { return Ui.dp(this, v); }

    private void toggleControls() {
        if (overlay == null) return;
        if (overlay.getVisibility() == View.VISIBLE) { hideControls(); return; }
        H.removeCallbacksAndMessages(null);
        overlay.setVisibility(View.VISIBLE);
        overlay.setAlpha(0f);
        header.setTranslationY(-dp(14));
        bottomCard.setTranslationY(dp(18));
        overlay.animate().alpha(1f).setDuration(220).start();
        header.animate().translationY(0).setDuration(260).setInterpolator(new DecelerateInterpolator()).start();
        bottomCard.animate().translationY(0).setDuration(280).setInterpolator(new DecelerateInterpolator()).start();
        scheduleAutoHide();
    }

    private void scheduleAutoHide() {
        if (autoHide != null) H.removeCallbacks(autoHide);
        autoHide = () -> hideControls();
        H.postDelayed(autoHide, 4200);
    }

    private void pauseAutoHide() {
        if (autoHide != null) H.removeCallbacks(autoHide);
    }

    private void hideControls() {
        if (overlay == null || overlay.getVisibility() != View.VISIBLE) return;
        pauseAutoHide();
        header.animate().translationY(-dp(14)).setDuration(200).start();
        bottomCard.animate().translationY(dp(18)).setDuration(220).start();
        overlay.animate().alpha(0f).setDuration(220).withEndAction(() -> {
            if (overlay != null) overlay.setVisibility(View.GONE);
        }).start();
    }

    private int readerBg() {
        String bg = Store.sp(this).getString("reader_bg", "black");
        if ("paper".equals(bg)) return 0xFFF3ECE1;
        if ("dark".equals(bg)) return 0xFF12151C;
        return BG;
    }

    private void applyFilter(ImageView iv) {
        if (iv == null) return;
        if ("none".equals(filterMode)) { iv.clearColorFilter(); return; }
        android.graphics.ColorMatrix cm = new android.graphics.ColorMatrix();
        if ("gray".equals(filterMode)) cm.setSaturation(0f);
        else if ("invert".equals(filterMode)) {
            cm.set(new float[]{-1,0,0,0,255, 0,-1,0,0,255, 0,0,-1,0,255, 0,0,0,1,0});
        }
        iv.setColorFilter(new android.graphics.ColorMatrixColorFilter(cm));
    }

    private boolean hasUncachedChapters() {
        for (int i = 0; i < manga.chapters.size(); i++) {
            Store.Chapter ch = manga.chapters.get(i);
            if (i == chapterIndex) continue;
            if (ch.pages.isEmpty() && (ch.remoteId == null || ch.remoteId.length() == 0)) continue;
            if (!OfflineCache.chapterCached(this, manga, i)) return true;
        }
        return false;
    }

    private void prefetchNext() {
        if (destroyed || prefetching || prefetchDone) return;
        if (!hasUncachedChapters()) { finishPrefetch(); return; }
        int picked = -1;
        for (int step = 1; step <= manga.chapters.size(); step++) {
            int ci = (chapterIndex + step) % manga.chapters.size();
            if (ci == chapterIndex || prefetched.contains(ci)) continue;
            Store.Chapter ch = manga.chapters.get(ci);
            if (ch.pages.isEmpty() && (ch.remoteId == null || ch.remoteId.length() == 0)) continue;
            if (!OfflineCache.chapterCached(this, manga, ci)) { picked = ci; break; }
            markPrefetched(ci);
        }
        if (picked < 0) { finishPrefetch(); return; }
        final int ci = picked;
        prefetching = true;
        Store.Chapter ch = manga.chapters.get(ci);
        if (ch.pages.isEmpty()) {
            updatePrefetchBanner("读取第 " + (ci + 1) + " / " + manga.chapters.size() + " 话");
            RemoteSource.loadPages(this, manga, ch, (pages, error) -> runOnUiThread(() -> {
                prefetching = false;
                if (destroyed) return;
                if (error != null || pages == null || pages.isEmpty()) {
                    prefetched.add(ci);
                    prefetchNext();
                    return;
                }
                ch.pages.clear(); ch.pages.addAll(pages); ch.pageCount = pages.size();
                Store.save(this, manga);
                prefetchTotalPages = totalPagesAll();
                cachePrefetchChapter(ci);
            }));
            return;
        }
        prefetchTotalPages = totalPagesAll();
        cachePrefetchChapter(ci);
    }

    private void cachePrefetchChapter(int ci) {
        Store.Chapter ch = manga.chapters.get(ci);
        final int base = prefetchDonePages;
        final String chapterName = ch.title;
        updatePrefetchBanner("正在缓存第 " + (ci + 1) + " / " + manga.chapters.size() + " 话");
        OfflineCache.cache(this, manga, ci, new OfflineCache.Callback() {
            @Override public void onProgress(int done, int totalPages, String message) {
                runOnUiThread(() -> {
                    prefetchDonePages = Math.max(prefetchDonePages, base + done);
                    updatePrefetchBanner("正在缓存：" + chapterName);
                });
            }
            @Override public void onDone(boolean ok, String message) {
                runOnUiThread(() -> {
                    prefetching = false;
                    if (ok) {
                        prefetched.add(ci);
                        prefetchDoneChapters++;
                        prefetchDonePages = Math.max(prefetchDonePages, base + ch.pages.size());
                    } else {
                        prefetched.add(ci);
                    }
                    updatePrefetchBanner("已缓存");
                    readerRoot.postDelayed(ReaderActivity.this::prefetchNext, 160);
                });
            }
        });
    }

    private void markPrefetched(int ci) {
        if (!prefetched.add(ci)) return;
        prefetchDoneChapters++;
        prefetchDonePages += manga.chapters.get(ci).pages.size();
    }

    private int totalPagesAll() {
        int n = 0;
        for (Store.Chapter c : manga.chapters) n += c.pages.size();
        return Math.max(n, 1);
    }

    private void updatePrefetchBanner(String hint) {
        if (cacheBanner == null || !cacheBannerSticky) return;
        if (cacheBannerLabel != null) {
            cacheBannerLabel.setText("整部缓存 " + prefetchDonePages + " / " + prefetchTotalPages + " 页");
        }
        if (cacheBannerHint != null) cacheBannerHint.setText(hint);
    }

    private void finishPrefetch() {
        if (prefetchDone) return;
        prefetchDone = true;
        prefetching = false;
        if (cacheBanner != null) {
            updatePrefetchBanner("全部完成");
            if (cacheBannerLabel != null) cacheBannerLabel.setText("整部漫画已缓存完成");
            cacheBanner.postDelayed(this::hideCacheBanner, 1300);
        }
    }

    private void hideCacheBanner() {
        if (cacheBanner == null || cacheBanner.getParent() == null) return;
        cacheBanner.animate().translationY(-dp(30)).alpha(0f).setDuration(560)
                .setInterpolator(new DecelerateInterpolator())
                .withEndAction(() -> {
                    if (cacheBanner != null && cacheBanner.getParent() != null)
                        ((ViewGroup) cacheBanner.getParent()).removeView(cacheBanner);
                    cacheBanner = null; cacheBannerLabel = null; cacheBannerHint = null;
                }).start();
    }

    private void showCacheBanner(int total, boolean cached, boolean sticky) {
        if (cacheBanner != null && cacheBanner.getParent() != null)
            ((ViewGroup) cacheBanner.getParent()).removeView(cacheBanner);
        cacheBanner = Ui.row(this);
        cacheBanner.setGravity(Gravity.CENTER);
        cacheBanner.setBackground(Ui.strokeBg(this, 0xE610161A, 0x3357DFB8, 30, 1));
        cacheBanner.setPadding(dp(14), dp(9), dp(16), dp(9));
        cacheBanner.setElevation(dp(8));
        TextView tick = Ui.tv(this, "✓", 13, INK, true);
        tick.setGravity(Gravity.CENTER);
        tick.setBackground(Ui.bg(this, 0x1A57DFB8, 20));
        cacheBanner.addView(tick, new LinearLayout.LayoutParams(dp(22), dp(22)));
        cacheBanner.addView(Ui.hspacer(this, 8));
        cacheBannerLabel = Ui.tv(this, sticky ? "已缓存 0 / " + Math.max(1, totalPagesAll()) + " 页"
                : "已缓存 " + total + " / " + total + " 页", 11.5f, TEXT, true);
        cacheBanner.addView(cacheBannerLabel);
        if (cached) {
            cacheBanner.addView(Ui.hspacer(this, 8));
            cacheBanner.addView(Ui.tv(this, "本地", 10, INK, true));
        }
        if (sticky) {
            cacheBannerHint = Ui.tv(this, "正在准备整部漫画", 10.5f, SUB);
            cacheBannerHint.setPadding(dp(8), 0, 0, 0);
            cacheBanner.addView(cacheBannerHint);
        }
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        lp.topMargin = statusHeight() + dp(58);
        readerRoot.addView(cacheBanner, lp);
        cacheBanner.setTranslationY(-dp(20));
        cacheBanner.setAlpha(0f);
        cacheBanner.animate().translationY(0f).alpha(1f).setDuration(320)
                .setInterpolator(new DecelerateInterpolator()).start();
        cacheBannerSticky = sticky;
        if (!sticky) {
            cacheBanner.postDelayed(this::hideCacheBanner, 1800);
        } else {
            prefetchTotalPages = totalPagesAll();
            prefetchDonePages = chapter.pages.size();
            prefetchDoneChapters = 1;
            prefetched.clear();
            prefetching = false; prefetchDone = false;
        }
    }

    private void loadImage(ImageView iv, String u) {
        if (u == null || u.length() == 0) return;
        ImageLoader.loadPage(this, iv, u, readerBg(), cropMode);
    }

    /** 满宽排版：解码完成后按图片原始宽高比设置高度，超长条漫页不会被压窄。 */
    private void loadImageFit(ImageView iv, String u) {
        if (u == null || u.length() == 0) return;
        final int oldTop = iv.getTop();
        final int oldScroll = webtoonScroll == null ? 0 : webtoonScroll.getScrollY();
        ImageLoader.loadPageFit(this, iv, u, readerBg(), cropMode, (w, h) -> {
            if (w <= 0 || h <= 0) return;
            ViewGroup.LayoutParams lp = iv.getLayoutParams();
            if (lp != null) {
                int width = pageBox != null && pageBox.getWidth() > 0
                        ? pageBox.getWidth() : getResources().getDisplayMetrics().widthPixels;
                lp.height = Math.max(1, (int) ((long) width * h / w));
                iv.setLayoutParams(lp);
            }
            iv.animate().alpha(1f).setDuration(320).start();
            if (webtoonScroll != null && webtoonCol != null && iv.getParent() == webtoonCol) {
                iv.post(() -> {
                    int delta = iv.getTop() - oldTop;
                    if (delta > 0 && oldTop <= oldScroll + dp(80)) webtoonScroll.scrollBy(0, delta);
                });
            }
        });
    }

    private void preloadAround() {
        if (chapter == null || chapter.pages.isEmpty() || "webtoon".equals(mode)) return;
        for (int d : new int[]{1, 2, -1}) {
            int at = index + d;
            if (at < 0 || at >= chapter.pages.size()) continue;
            ImageLoader.preloadPage(this, OfflineCache.page(this, manga, chapterIndex, at), cropMode);
        }
    }

    private void load(int at) {
        if (chapter == null || chapter.pages.isEmpty()) return;
        index = Math.max(0, Math.min(chapter.pages.size() - 1, at));
        if (pageBox == null) return;
        pageBox.removeAllViews();
        image = null; image2 = null; pageScroll = null; webtoonScroll = null;
        pageImages.clear(); pageImageChapter.clear(); pageImageIndex.clear();
        webtoonLoaded.clear(); webtoonLoading = false; webtoonLoadedPages.clear();
        if ("webtoon".equals(mode)) buildWebtoon();
        else buildSinglePage();
        preloadAround();
        updateHud();
        manga.chapterIndex = chapterIndex;
        manga.pageIndex = index;
        int readBefore = 0;
        for (int i = 0; i < chapterIndex; i++) readBefore += manga.chapters.get(i).pages.size();
        manga.unread = Math.max(0, manga.total - readBefore - index - 1);
        Store.save(this, manga);
    }

    private void buildSinglePage() {
        boolean dual = !"vertical".equals(mode) && Store.sp(this).getBoolean("reader_dual", false)
                && index + 1 < chapter.pages.size();
        image = new ImageView(this);
        image.setAdjustViewBounds(false);
        image.setScaleType(ImageView.ScaleType.FIT_XY);
        applyFilter(image);

        if (dual) {
            LinearLayout row = Ui.row(this);
            row.setGravity(Gravity.CENTER);
            row.addView(image, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
            image2 = new ImageView(this);
            image2.setAdjustViewBounds(true);
            image2.setScaleType(ImageView.ScaleType.FIT_CENTER);
            loadImage(image2, OfflineCache.page(this, manga, chapterIndex, index + 1));
            applyFilter(image2);
            row.addView(image2, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
            pageBox.addView(row, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            return;
        }

        pageScroll = new ScrollView(this);
        pageScroll.setFillViewport(false);
        pageScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        pageScroll.setBackgroundColor(readerBg());
        pageScroll.setOnTouchListener((v, e) -> {
            if (scale != null) scale.onTouchEvent(e);
            if (gesture != null) gesture.onTouchEvent(e);
            return false;
        });
        LinearLayout col = Ui.col(this);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(240));
        col.addView(image, ilp);
        loadImageFit(image, OfflineCache.page(this, manga, chapterIndex, index));
        pageScroll.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        pageBox.addView(pageScroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void buildWebtoon() {
        webtoonScroll = new ScrollView(this);
        webtoonScroll.setBackgroundColor(readerBg());
        webtoonScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        webtoonScroll.setOnTouchListener((v, e) -> {
            if (scale != null) scale.onTouchEvent(e);
            if (gesture != null) gesture.onTouchEvent(e);
            return false;
        });
        webtoonCol = Ui.col(this);
        webtoonCol.setGravity(Gravity.CENTER_HORIZONTAL);
        webtoonScroll.addView(webtoonCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        webtoonScroll.setSmoothScrollingEnabled(true);
        webtoonScroll.setOverScrollMode(View.OVER_SCROLL_ALWAYS);
        webtoonScroll.setOnScrollChangeListener((v, sx, sy, ox, oy) -> {
            updateWebtoonPosition();
            loadVisibleWebtoonPages();
            if (!webtoonLoading && !webtoonScroll.canScrollVertically(1)) {
                int next = chapterIndex + 1;
                if (next < manga.chapters.size() && !webtoonLoaded.contains(next))
                    appendWebtoonChapter(next);
            }
        });
        pageBox.addView(webtoonScroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        appendWebtoonChapter(chapterIndex);
    }

    private void appendWebtoonChapter(int ci) {
        if (ci < 0 || ci >= manga.chapters.size() || webtoonLoaded.contains(ci)) return;
        webtoonLoaded.add(ci);
        Store.Chapter ch = manga.chapters.get(ci);

        LinearLayout head = Ui.col(this);
        head.setGravity(Gravity.CENTER);
        head.setPadding(dp(18), dp(26), dp(18), dp(18));
        TextView no = Ui.tv(this, "第 " + (ci + 1) + " / " + manga.chapters.size() + " 话", 10.5f, INK, true);
        no.setGravity(Gravity.CENTER);
        head.addView(no);
        TextView name = Ui.tv(this, ch.title, 16, TEXT, true);
        name.setGravity(Gravity.CENTER);
        name.setPadding(0, dp(5), 0, dp(5));
        head.addView(name);
        View line = new View(this);
        line.setBackgroundColor(0x33FFFFFF);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(dp(44), dp(1));
        llp.topMargin = dp(4);
        head.addView(line, llp);
        webtoonCol.addView(head);

        if (ch.pages.isEmpty() && ch.remoteId != null && ch.remoteId.length() > 0) {
            webtoonLoading = true;
            TextView wait = Ui.tv(this, "正在加载本章图片…", 11, SUB);
            wait.setGravity(Gravity.CENTER);
            wait.setPadding(dp(18), dp(16), dp(18), dp(28));
            webtoonCol.addView(wait);
            final int chapterNo = ci;
            RemoteSource.loadPages(this, manga, ch, (pages, error) -> runOnUiThread(() -> {
                if (webtoonCol == null) return;
                webtoonCol.removeView(wait);
                if (error != null || pages == null || pages.isEmpty()) {
                    TextView fail = Ui.tv(this, "本章加载失败：" + error + "\n点按此处重试", 12, 0xFFFF8A80);
                    fail.setGravity(Gravity.CENTER);
                    fail.setPadding(dp(18), dp(18), dp(18), dp(30));
                    fail.setOnClickListener(x -> {
                        webtoonCol.removeView(fail);
                        webtoonLoaded.remove(chapterNo);
                        appendWebtoonChapter(chapterNo);
                    });
                    webtoonCol.addView(fail);
                } else {
                    ch.pages.clear(); ch.pages.addAll(pages);
                    ch.pageCount = pages.size();
                    Store.save(this, manga);
                    addWebtoonImages(chapterNo);
                }
                webtoonLoading = false;
            }));
        } else {
            addWebtoonImages(ci);
        }
    }

    private void addWebtoonImages(int ci) {
        Store.Chapter ch = manga.chapters.get(ci);
        for (int i = 0; i < ch.pages.size(); i++) {
            ImageView iv = new ImageView(this);
            iv.setAdjustViewBounds(false);
            iv.setScaleType(ImageView.ScaleType.FIT_XY);
            iv.setBackgroundColor(readerBg());
            iv.setAlpha(0.72f);
            applyFilter(iv);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(300));
            lp.setMargins(0, 0, 0, 0);
            webtoonCol.addView(iv, lp);
            pageImages.add(iv);
            pageImageChapter.add(ci);
            pageImageIndex.add(i);
        }
        if (webtoonScroll != null) webtoonScroll.post(this::loadVisibleWebtoonPages);
    }

    /** 只加载视口附近的页；滚动到哪加载到哪，避免进入长条时一次性拉起整章图片。 */
    private void loadVisibleWebtoonPages() {
        if (webtoonScroll == null || pageImages.isEmpty()) return;
        int scroll = webtoonScroll.getScrollY();
        int h = Math.max(1, webtoonScroll.getHeight());
        int top = scroll - h / 2;
        int bottom = scroll + h * 2;
        int loads = 0;
        for (int i = 0; i < pageImages.size(); i++) {
            ImageView iv = pageImages.get(i);
            int y = iv.getTop();
            int vh = Math.max(iv.getHeight(), dp(240));
            if (y + vh < top - h || y > bottom + h) {
                if (webtoonLoadedPages.remove(i)) {
                    iv.setImageDrawable(null);
                    iv.setAlpha(0.72f);
                }
                continue;
            }
            if (webtoonLoadedPages.contains(i)) continue;
            if (y + vh < top || y > bottom) continue;
            webtoonLoadedPages.add(i);
            loadImageFit(iv, OfflineCache.page(this, manga, pageImageChapter.get(i), pageImageIndex.get(i)));
            if (++loads >= 4) break;
        }
    }

    private void updateWebtoonPosition() {
        if (pageImages.isEmpty() || webtoonScroll == null) return;
        int center = webtoonScroll.getScrollY() + webtoonScroll.getHeight() / 2;
        int best = 0, bestDist = Integer.MAX_VALUE;
        for (int i = 0; i < pageImages.size(); i++) {
            ImageView iv = pageImages.get(i);
            int mid = iv.getTop() + iv.getHeight() / 2;
            int d = Math.abs(mid - center);
            if (d < bestDist) { bestDist = d; best = i; }
        }
        int ci = best < pageImageChapter.size() ? pageImageChapter.get(best) : chapterIndex;
        if (ci < 0 || ci >= manga.chapters.size()) return;
        chapterIndex = ci;
        chapter = manga.chapters.get(ci);
        if (chapter == null) return;
        index = best < pageImageIndex.size() ? pageImageIndex.get(best) : index;
        manga.chapterIndex = chapterIndex;
        manga.pageIndex = index;
        updateHud();
    }

    private void updateHud() {
        if (chapter == null) return;
        int total = chapter.pages.size();
        int shown = image2 != null ? index + 2 : index + 1;
        if (pageText != null) pageText.setText(shown + " / " + total);
        if (bottomPage != null) bottomPage.setText(shown + " / " + total);
        if (modeBtn != null) modeBtn.setText(modeLabel());
        if (seek != null) {
            seek.setMax(Math.max(1, total - 1));
            seek.setProgress(index);
            seek.setVisibility("webtoon".equals(mode) ? View.GONE : View.VISIBLE);
        }
        if (chapterText != null) chapterText.setText(chapter.title);
    }

    private String modeLabel() {
        if ("rtl".equals(mode)) return "RTL";
        if ("vertical".equals(mode)) return "上下";
        if ("webtoon".equals(mode)) return "长条";
        return "左右";
    }

    private void next() {
        int step = image2 != null ? 2 : 1;
        if (index + step < chapter.pages.size()) { load(index + step); slideIn(true); }
        else if (chapterIndex + 1 < manga.chapters.size()) {
            switchChapter(chapterIndex + 1, 0);
        } else {
            Store.markRead(this, manga);
            Tr.toast(this, "已经是最后一页", Toast.LENGTH_SHORT).show();
        }
    }

    private void prev() {
        if (index > 0) { load(Math.max(0, index - (image2 != null ? 2 : 1))); slideIn(false); }
        else if (chapterIndex > 0) {
            Store.Chapter pc = manga.chapters.get(chapterIndex - 1);
            switchChapter(chapterIndex - 1, Math.max(0, pc.pages.size() - 1));
        }
    }

    private void slideIn(final boolean forward) {
        final View v = pageBox == null ? null : pageBox.getChildAt(0);
        if (v == null) return;
        Runnable anim = () -> {
            float dx = 0f, dy = 0f;
            if ("vertical".equals(mode)) dy = forward ? v.getHeight() : -v.getHeight();
            else if ("rtl".equals(mode)) dx = forward ? -v.getWidth() : v.getWidth();
            else dx = forward ? v.getWidth() : -v.getWidth();
            v.setTranslationX(dx); v.setTranslationY(dy); v.setAlpha(0.94f);
            v.animate().translationX(0f).translationY(0f).alpha(1f)
                    .setDuration(300).setInterpolator(new DecelerateInterpolator(1.5f)).start();
        };
        if (v.getWidth() == 0) v.post(anim); else anim.run();
    }

    private void switchChapter(int ci, int page) {
        ci = Math.max(0, Math.min(manga.chapters.size() - 1, ci));
        chapterIndex = ci;
        chapter = manga.chapters.get(ci);
        manga.chapterIndex = ci;
        manga.pageIndex = 0;
        Store.save(this, manga);
        if (chapter.pages.isEmpty() && chapter.remoteId != null && chapter.remoteId.length() > 0) {
            showCacheScreen("正在读取章节", "获取页列表…", 0, 0);
            RemoteSource.loadPages(this, manga, chapter, (pages, error) -> runOnUiThread(() -> {
                if (error != null || pages == null || pages.isEmpty()) {
                    showCacheError("章节加载失败：" + error, () -> prepare(page)); return;
                }
                chapter.pages.clear(); chapter.pages.addAll(pages);
                chapter.pageCount = pages.size();
                Store.save(this, manga);
                beginCache(page);
            }));
            return;
        }
        beginCache(page);
    }

    private void bookmark() {
        try {
            if (manga == null) return;
            Store.Chapter ch = chapter;
            if (ch == null && chapterIndex >= 0 && chapterIndex < manga.chapters.size())
                ch = manga.chapters.get(chapterIndex);
            if (ch == null) {
                Tr.toast(this, "当前章节还未准备好，稍后再试", Toast.LENGTH_SHORT).show();
                return;
            }
            if (manga.chapters.isEmpty()) return;
            int ci = Math.max(0, Math.min(chapterIndex, manga.chapters.size() - 1));
            Store.Chapter current = manga.chapters.get(ci);
            int pg = Math.max(0, Math.min(index, Math.max(0, current.pages.size() - 1)));
            Store.addBookmark(this, manga, ci, pg);
            String title = current.title == null || current.title.length() == 0 ? "当前章节" : current.title;
            String text = "已记录书签：" + title + " 第 " + (pg + 1) + " 页";
            try { Tr.toast(this, text, Toast.LENGTH_SHORT).show(); } catch (Throwable ignored) {}
        } catch (Throwable t) {
            android.util.Log.e("InkShelf", "bookmark failed", t);
            Tr.toast(this, "书签保存失败，请重试", Toast.LENGTH_SHORT).show();
        }
    }

    private void share() {
        String text = manga.title + " · " + chapter.title + " · 第 " + (index + 1) + " 页\n"
                + (manga.path == null || manga.path.length() == 0 ? "来自墨阁 InkShelf" : manga.path);
        Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text);
        startActivity(Intent.createChooser(send, "分享章节"));
    }

    /** Custom bottom sheet, not the stock white AlertDialog. */
    private void safeDialog(Runnable action) { safeAction(action); }

    /** 阅读器底栏按钮统一兜底，避免任何一个面板异常直接把整个阅读页带走。 */
    private void safeAction(Runnable action) {
        try { action.run(); }
        catch (Throwable t) {
            android.util.Log.e("InkShelf", "reader action failed", t);
            try { CrashLog.install(this); } catch (Throwable ignored) {}
            try { Tr.toast(this, "操作失败：" + t.getClass().getSimpleName() + "，请重试", Toast.LENGTH_LONG).show(); } catch (Throwable ignored) {}
        }
    }

    /** Dialog 的 android.R.id.content 是 FrameLayout，不能直接强转 LinearLayout。 */
    private LinearLayout sheetRoot(Dialog d) {
        View content = d.findViewById(android.R.id.content);
        if (content instanceof LinearLayout) return (LinearLayout) content;
        if (content instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) content;
            if (g.getChildCount() > 0 && g.getChildAt(0) instanceof LinearLayout)
                return (LinearLayout) g.getChildAt(0);
        }
        return null;
    }

    private Dialog sheet(String title) {
        Dialog d = new Dialog(this, R.style.Theme_InkShelf_ReaderDialog);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = Ui.col(this);
        root.setBackgroundResource(R.drawable.bg_sheet);
        root.setPadding(dp(18), dp(10), dp(18), dp(22));
        View handle = new View(this);
        handle.setBackground(Ui.bg(this, 0x33FFFFFF, 2));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(dp(38), dp(4));
        hp.gravity = Gravity.CENTER_HORIZONTAL;
        hp.bottomMargin = dp(14);
        root.addView(handle, hp);
        TextView t = Ui.tv(this, title, 18, TEXT, true);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.bottomMargin = dp(10);
        root.addView(t, tp);
        d.setContentView(root);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.BOTTOM);
            w.setWindowAnimations(R.style.InkDialogAnimation);
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.setDimAmount(0.56f);
        }
        d.show();
        SpringStyle.animateDialog(d);
        return d;
    }

    private View sheetRow(String glyph, String title, String sub, boolean selected, View.OnClickListener l) {
        LinearLayout row = Ui.row(this);
        row.setPadding(dp(12), dp(12), dp(12), dp(12));
        row.setBackground(selected ? Ui.strokeBg(this, 0x1A57DFB8, 0x5557DFB8, 16, 1)
                : Ui.bg(this, 0x0DFFFFFF, 16));
        TextView icon = Ui.tv(this, glyph, 18, selected ? INK : SUB, true);
        icon.setGravity(Gravity.CENTER);
        row.addView(icon, new LinearLayout.LayoutParams(dp(34), dp(34)));
        row.addView(Ui.hspacer(this, 10));
        LinearLayout col = Ui.col(this);
        col.addView(Ui.tv(this, title, 14, TEXT, true));
        col.addView(Ui.tv(this, sub, 10.5f, SUB));
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (selected) row.addView(Ui.tv(this, "✓", 16, INK, true));
        row.setOnClickListener(l);
        return row;
    }

    private void modeDialog() {
        Dialog d = sheet("阅读方式");
        LinearLayout root = sheetRoot(d);
        if (root == null) { d.dismiss(); return; }
        String[] titles = {"左右分页", "RTL 分页", "上下分页", "长条 Webtoon"};
        String[] subs = {"从左到右翻页，长页可上下拖", "从右到左翻页，适合日漫", "上下滑动翻页，贴边满宽", "全章连续滚动，适合条漫"};
        String[] glyphs = {"↔", "⟷", "↕", "▤"};
        String[] keys = {"ltr", "rtl", "vertical", "webtoon"};
        for (int i = 0; i < keys.length; i++) {
            final int w = i;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(8);
            root.addView(sheetRow(glyphs[i], titles[i], subs[i], keys[i].equals(mode), v -> {
                d.dismiss();
                mode = keys[w];
                Store.sp(this).edit().putString("reader_mode", mode).apply();
                build();
                load(index);
                if (overlay != null) overlay.setVisibility(View.GONE);
            }), lp);
        }
    }

    private void chapterDialog() {
        Dialog d = sheet("章节目录");
        LinearLayout root = sheetRoot(d);
        if (root == null) { d.dismiss(); return; }
        ScrollView sv = new ScrollView(this);
        LinearLayout list = Ui.col(this);
        for (int i = 0; i < manga.chapters.size(); i++) {
            int ci = i;
            Store.Chapter c = manga.chapters.get(i);
            String label = (c.read ? "✓ " : "") + c.title;
            String sub = "第 " + (i + 1) + " 话 · " + c.pages.size() + " 页";
            LinearLayout row = Ui.row(this);
            row.setPadding(dp(12), dp(11), dp(12), dp(11));
            row.setBackground(i == chapterIndex ? Ui.strokeBg(this, 0x1A57DFB8, 0x5557DFB8, 14, 1)
                    : Ui.bg(this, 0x0DFFFFFF, 14));
            LinearLayout col = Ui.col(this);
            col.addView(Ui.tv(this, label, 13, TEXT, true));
            col.addView(Ui.tv(this, sub, 10, SUB));
            row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            if (i == chapterIndex) row.addView(Ui.tv(this, "正在读", 10, INK, true));
            row.setOnClickListener(v -> {
                d.dismiss();
                if (ci != chapterIndex) switchChapter(ci, 0);
            });
            list.addView(row);
            if (i < manga.chapters.size() - 1) {
                View div = new View(this); div.setBackgroundColor(0x14FFFFFF);
                LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, 1);
                dp.setMargins(dp(12), 0, dp(12), 0);
                list.addView(div, dp);
            }
        }
        sv.addView(list);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.min(dp(480), dp(56) * Math.min(8, manga.chapters.size())));
        root.addView(sv, slp);
    }

    private void displayDialog() {
        Dialog d = sheet("显示与操作");
        LinearLayout root = sheetRoot(d);
        if (root == null) { d.dismiss(); return; }
        String[] labels = {"深黑背景", "暗灰背景", "纸白背景", "原色滤镜", "灰度滤镜", "反色滤镜",
                "点击翻页：" + (tapPage ? "开" : "关"), "裁掉白边：" + (cropMode ? "开" : "关"), "分享当前章节"};
        for (int i = 0; i < labels.length; i++) {
            final int w = i;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(6);
            root.addView(sheetRow(i < 6 ? "◐" : "·", labels[i], "", false, v -> {
                d.dismiss();
                applyDisplayChoice(w);
            }), lp);
        }
    }

    private void applyDisplayChoice(int w) {
        android.content.SharedPreferences.Editor ed = Store.sp(this).edit();
        if (w <= 2) {
            ed.putString("reader_bg", w == 0 ? "black" : w == 1 ? "dark" : "paper").apply();
            build(); load(index); return;
        }
        if (w <= 5) { filterMode = w == 3 ? "none" : w == 4 ? "gray" : "invert"; ed.putString("reader_filter", filterMode); }
        else if (w == 6) { tapPage = !tapPage; ed.putBoolean("reader_tap_page", tapPage); }
        else if (w == 7) { cropMode = !cropMode; ed.putBoolean("reader_crop", cropMode); }
        else if (w == 8) { share(); return; }
        ed.apply();
        build(); load(index);
    }

    @Override protected void onResume() {
        super.onResume();
        if (manga != null && started == 0) started = System.currentTimeMillis();
    }

    @Override public void onLowMemory() {
        super.onLowMemory();
        ImageLoader.trimMemory();
    }

    @Override public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        if (level >= TRIM_MEMORY_RUNNING_LOW) ImageLoader.trimMemory();
    }

    @Override protected void onPause() {
        super.onPause();
        pauseAutoHide();
        if (manga != null && started > 0) {
            Store.save(this, manga);
            if (!Store.sp(this).getBoolean("incognito", false))
                Store.recordRead(this, manga, Math.max(0, System.currentTimeMillis() - started));
            started = 0;
        }
    }

    @Override protected void onDestroy() {
        destroyed = true;
        H.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
