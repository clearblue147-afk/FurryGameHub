package com.inkshelf.feature.bookmarks;

import java.util.ArrayList;
import java.util.List;

/** 书签页展示数据。 */
public class BookmarkData {
    public final List<Row> rows = new ArrayList<>();

    public static class Row {
        public long at;
        public String id;
        public String title;
        public String chapterTitle;
        public int page;
        public int chapter;
        public String time;
    }
}
