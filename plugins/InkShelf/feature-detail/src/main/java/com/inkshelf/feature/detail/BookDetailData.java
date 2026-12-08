package com.inkshelf.feature.detail;

import java.util.ArrayList;
import java.util.List;

/** 详情页快照；章节点击用 onAction("chapter:i") 回给 Activity。 */
public class BookDetailData {
    public String title, source, author, cover, path, meta, trackLine, progressText, cacheLabel, desc;
    public int chapterCount, totalPages, progressPercent;
    public boolean mangaDex;
    public final List<ChapterRow> chapters = new ArrayList<>();

    public static class ChapterRow {
        public String title, pageText;
        public boolean read, current;
        public ChapterRow(String title, String pageText, boolean read, boolean current) {
            this.title = title; this.pageText = pageText; this.read = read; this.current = current;
        }
    }
}
