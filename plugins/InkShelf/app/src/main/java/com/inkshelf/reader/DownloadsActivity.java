package com.inkshelf.reader;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Locale;

/** 下载中心：整条队列只用一个总进度条，显示当前书名/章节，可暂停、继续、取消。 */
public class DownloadsActivity extends Activity {
    private Palette p;
    private TextView state, current, count, queueInfo, cacheInfo;
    private ProgressBar bar;
    private TextView pauseBtn;
    private final Handler poll = new Handler(Looper.getMainLooper());
    private Runnable ticker;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        
        SpringStyle.install(this);
p = Palette.of(this);
        getWindow().setStatusBarColor(p.bg);
        getWindow().setNavigationBarColor(p.bg);
        getWindow().getDecorView().setSystemUiVisibility(p.dark ? 0
                : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        build();
        ticker = () -> { refresh(); poll.postDelayed(ticker, 600); };
        poll.post(ticker);
    }

    private void build() {
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(p.bg);
        int status = getResources().getIdentifier("status_bar_height", "dimen", "android");
        root.setPadding(0, status > 0 ? getResources().getDimensionPixelSize(status) : Ui.dp(this, 24), 0, 0);
        setContentView(root);

        LinearLayout head = Ui.row(this);
        head.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        TextView back = Ui.tv(this, "‹", 30, p.primary, true);
        back.setGravity(Gravity.CENTER);
        back.setOnClickListener(v -> finish());
        head.addView(back, new LinearLayout.LayoutParams(Ui.dp(this, 42), Ui.dp(this, 42)));
        head.addView(Ui.tv(this, "下载中心", 22, p.text, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(head);

        ScrollView sv = new ScrollView(this);
        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 16), Ui.dp(this, 4), Ui.dp(this, 16), Ui.dp(this, 28));
        sv.addView(col);
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout hero = card();
        state = Ui.tv(this, "", 11, p.primary, true);
        hero.addView(state);
        current = Ui.tv(this, "", 15, p.text, true);
        current.setMaxLines(2);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = Ui.dp(this, 5);
        hero.addView(current, clp);
        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setProgressTintList(ColorStateList.valueOf(p.primary));
        bar.setProgressBackgroundTintList(ColorStateList.valueOf(p.dark ? 0xFF26332E : 0xFFD8ECE5));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 8));
        blp.topMargin = Ui.dp(this, 14);
        hero.addView(bar, blp);
        count = Ui.tv(this, "", 11, p.textSub);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nlp.topMargin = Ui.dp(this, 8);
        hero.addView(count, nlp);

        LinearLayout btns = Ui.row(this);
        btns.setPadding(0, Ui.dp(this, 6), 0, 0);
        pauseBtn = Ui.button(this, p, "暂停", p.primary, p.onPrimary, 14);
        pauseBtn.setOnClickListener(v -> {
            if (DownloadQueue.paused(this)) DownloadQueue.resume(this);
            else { DownloadQueue.pause(this); stopService(new Intent(this, DownloadService.class)); }
            refresh();
        });
        btns.addView(pauseBtn, new LinearLayout.LayoutParams(0, Ui.dp(this, 46), 1f));
        btns.addView(Ui.hspacer(this, 8));
        TextView cancel = Ui.button(this, p, "取消全部", p.surfaceAlt, p.danger, 14);
        cancel.setOnClickListener(v -> cancelAll());
        btns.addView(cancel, new LinearLayout.LayoutParams(0, Ui.dp(this, 46), 1f));
        hero.addView(btns);
        col.addView(hero);

        LinearLayout info = card();
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ilp.topMargin = Ui.dp(this, 12);
        col.addView(info, ilp);
        info.addView(Ui.tv(this, "离线缓存", 14, p.text, true));
        cacheInfo = Ui.tv(this, "", 11, p.textSub);
        cacheInfo.setPadding(0, Ui.dp(this, 5), 0, Ui.dp(this, 10));
        info.addView(cacheInfo);
        TextView clear = Ui.button(this, p, "清除离线缓存", p.surfaceAlt, p.text, 13);
        clear.setOnClickListener(v -> new TrAlertDialogBuilder(this).setTitle("清除离线缓存")
                .setMessage("会删除所有已下载章节，不影响书架和书签。")
                .setPositiveButton("清除", (d, w) -> { OfflineCache.clear(this); refresh(); })
                .setNegativeButton("取消", null).show());
        info.addView(clear, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 44)));

        LinearLayout queue = card();
        LinearLayout.LayoutParams qlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        qlp.topMargin = Ui.dp(this, 12);
        col.addView(queue, qlp);
        queue.addView(Ui.tv(this, "任务队列", 14, p.text, true));
        queueInfo = Ui.tv(this, "", 11, p.textSub);
        queueInfo.setPadding(0, Ui.dp(this, 6), 0, 0);
        queue.addView(queueInfo);
    }

    private LinearLayout card() {
        LinearLayout c = Ui.col(this);
        c.setPadding(Ui.dp(this, 16), Ui.dp(this, 15), Ui.dp(this, 16), Ui.dp(this, 14));
        c.setBackground(Ui.strokeBg(this, p.surface, p.divider, 18, 0.6f));
        c.setElevation(Ui.dp(this, 2));
        return c;
    }

    private void cancelAll() {
        new TrAlertDialogBuilder(this).setTitle("取消全部下载")
                .setMessage("会立即停止后台缓存，并清空待下载队列。已下载的页会保留。")
                .setPositiveButton("取消下载", (d, w) -> {
                    DownloadService.cancel(this);
                    Tr.toast(this, "已取消下载任务", Toast.LENGTH_SHORT).show();
                    refresh();
                }).setNegativeButton("继续下载", null).show();
    }

    private void refresh() {
        String st = Store.sp(this).getString("download_state", "idle");
        int doneJobs = Store.sp(this).getInt("download_done_jobs", 0);
        int totalJobs = Store.sp(this).getInt("download_total_jobs", 0);
        int pd = Store.sp(this).getInt("download_page_done", 0);
        int pt = Store.sp(this).getInt("download_page_total", 0);
        boolean paused = DownloadQueue.paused(this);
        int queued = DownloadQueue.size(this);
        String cur = Store.sp(this).getString("download_current", "暂无任务");
        int percent;
        if (pt > 0) percent = Math.min(100, pd * 100 / pt);
        else if (totalJobs > 0) percent = Math.min(100, doneJobs * 100 / Math.max(1, totalJobs));
        else percent = st.equals("done") ? 100 : 0;
        bar.setProgress(percent);
        state.setText(paused ? "已暂停" : st.equals("running") ? "正在下载" : st.equals("done") ? "已完成" : st.equals("error") ? "已停止" : "空闲");
        state.setTextColor(paused || st.equals("error") ? p.warn : p.primary);
        current.setText(cur);
        count.setText("任务 " + doneJobs + " / " + Math.max(totalJobs, doneJobs) + " 章 · 当前页 "
                + (pt > 0 ? pd + " / " + pt : "—") + " · 总进度 " + percent + "%");
        pauseBtn.setText(paused ? "继续" : "暂停");
        pauseBtn.setEnabled(queued > 0 || st.equals("running") || paused);
        pauseBtn.setAlpha(pauseBtn.isEnabled() ? 1f : 0.45f);
        queueInfo.setText(queued == 0 ? "队列为空，没有等待中的章节。" : "待处理 " + queued + " 章。下载时会自动按顺序执行，不需要逐章点开。");
        int n = OfflineCache.count(this);
        long bytes = OfflineCache.size(this);
        String size = bytes < 1024 * 1024 ? (bytes / 1024) + " KB" : String.format(Locale.CHINA, "%.1f MB", bytes / 1048576f);
        cacheInfo.setText("已缓存 " + n + " 章 · 占用 " + size);
    }

    @Override protected void onDestroy() {
        if (ticker != null) poll.removeCallbacks(ticker);
        super.onDestroy();
    }
}
