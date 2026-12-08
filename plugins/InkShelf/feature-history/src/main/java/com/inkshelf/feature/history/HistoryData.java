package com.inkshelf.feature.history;

import java.util.ArrayList;
import java.util.List;

/** 历史页展示数据；时间分组与格式化在 app 侧完成。 */
public class HistoryData {
    public final List<Row> rows = new ArrayList<>();

    public static class Row {
        public String id;
        public String title;
        public String cover;
        public String day;      // 只在当天第一条显示，其余留空
        public String time;
        public String subtitle;
    }
}
