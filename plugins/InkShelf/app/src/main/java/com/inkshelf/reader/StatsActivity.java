package com.inkshelf.reader;

import androidx.activity.ComponentActivity;
import com.inkshelf.core.ui.InkTr;
import android.app.AlertDialog;
import android.os.Bundle;
import android.view.View;

import com.inkshelf.feature.stats.StatsData;
import com.inkshelf.feature.stats.StatsViewFactory;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 统计页：数据仍由 app 的 Store 计算，渲染已迁到 feature-stats 的 Compose 页面。 */
public class StatsActivity extends ComponentActivity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        InkTr.setLanguage(LocaleHelper.language(this));
        Palette p = Palette.of(this);
        getWindow().setStatusBarColor(p.bg);
        getWindow().setNavigationBarColor(p.bg);
        getWindow().getDecorView().setSystemUiVisibility(p.dark ? 0
                : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        setContentView(StatsViewFactory.create(this, buildData(), p.dark, this::confirmReset));
    }

    private StatsData buildData() {
        StatsData d = new StatsData();
        d.totalMs = Store.statMs(this);
        d.chapters = Store.statChapters(this);
        d.libraryCount = Store.library(this).size();
        d.weekMs = weekMs();
        d.monthMs = monthMs();
        d.streakDays = streakDays();

        SimpleDateFormat dayFmt = new SimpleDateFormat("yyyy-MM-dd", Locale.CHINA);
        SimpleDateFormat labelFmt = new SimpleDateFormat("MM/dd", Locale.CHINA);
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_YEAR, -6);
        for (int i = 0; i < 7; i++) {
            String label = labelFmt.format(cal.getTime());
            long ms = Store.dailyMs(this, dayFmt.format(cal.getTime()));
            d.days.add(new StatsData.Day(label, ms));
            cal.add(Calendar.DAY_OF_YEAR, 1);
        }

        List<Store.Manga> books = new ArrayList<>(Store.library(this));
        Collections.sort(books, (a, b) -> Long.compare(b.readingMs, a.readingMs));
        int shown = 0;
        for (Store.Manga m : books) {
            if (m.readingMs <= 0) continue;
            if (shown >= 5) break;
            d.books.add(new StatsData.Book(m.title, m.readingMs));
            shown++;
        }
        Map<String, Long> bySource = new HashMap<>();
        for (Store.Manga m : books) bySource.put(m.source, bySource.getOrDefault(m.source, 0L) + m.readingMs);
        for (Map.Entry<String, Long> e : bySource.entrySet()) d.sources.add(new StatsData.SourceRow(e.getKey(), e.getValue()));
        return d;
    }

    private long weekMs() {
        Calendar c = Calendar.getInstance();
        c.setFirstDayOfWeek(Calendar.MONDAY);
        c.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY);
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd", Locale.CHINA);
        long sum = 0;
        for (int i = 0; i < 7; i++) { sum += Store.dailyMs(this, fmt.format(c.getTime())); c.add(Calendar.DAY_OF_YEAR, 1); }
        return sum;
    }

    private long monthMs() {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.DAY_OF_MONTH, 1);
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd", Locale.CHINA);
        long sum = 0;
        int days = c.getActualMaximum(Calendar.DAY_OF_MONTH);
        for (int i = 0; i < days; i++) { sum += Store.dailyMs(this, fmt.format(c.getTime())); c.add(Calendar.DAY_OF_YEAR, 1); }
        return sum;
    }

    private int streakDays() {
        Calendar c = Calendar.getInstance();
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd", Locale.CHINA);
        int n = 0;
        while (n < 365 && Store.dailyMs(this, fmt.format(c.getTime())) > 0) { n++; c.add(Calendar.DAY_OF_YEAR, -1); }
        return n;
    }

    private void confirmReset() {
        new TrAlertDialogBuilder(this)
                .setMessage("只清空阅读时长、次数和最近 7 天记录，不删除书架和阅读历史。")
                .setPositiveButton("重置", (d, w) -> { Store.resetStats(this); recreate(); })
                .setNegativeButton("取消", null).show();
    }
}
