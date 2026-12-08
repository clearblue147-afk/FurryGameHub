package com.inkshelf.feature.online;

import java.util.ArrayList;
import java.util.List;

/** 在线搜索页数据；查询与请求生命周期仍由 app 管理。 */
public class OnlineData {
    public String query = "";
    public String status = "";
    public String language = "";
    public int page = 1;
    public int totalPages = 1;
    public boolean loading = false;
    public String loadingText = "";
    public final List<Row> rows = new ArrayList<>();

    public static class Row {
        public String id;
        public String title;
        public String author;
        public String desc;
        public String cover;
        public String languages = "";
    }
}
