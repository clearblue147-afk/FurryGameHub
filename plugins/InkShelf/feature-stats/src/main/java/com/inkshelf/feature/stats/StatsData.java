package com.inkshelf.feature.stats;

import java.util.ArrayList;
import java.util.List;

/** 由 app 计算好再交给 Compose，Kotlin 侧不碰 SharedPreferences。 */
public class StatsData {
    public long totalMs, weekMs, monthMs;
    public int chapters, libraryCount, streakDays;
    public final List<Day> days = new ArrayList<>();
    public final List<Book> books = new ArrayList<>();
    public final List<SourceRow> sources = new ArrayList<>();

    public static class Day {
        public String label;
        public long ms;
        public Day(String label, long ms) { this.label = label; this.ms = ms; }
    }

    public static class Book {
        public String title;
        public long ms;
        public Book(String title, long ms) { this.title = title; this.ms = ms; }
    }

    public static class SourceRow {
        public String name;
        public long ms;
        public SourceRow(String name, long ms) { this.name = name; this.ms = ms; }
    }
}
