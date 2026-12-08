package com.inkshelf.feature.extensions;

import java.util.ArrayList;
import java.util.List;

/** 扩展宿主页展示数据。 */
public class ExtensionData {
    public int installedCount;
    public int sourceCount;
    public int failedCount;
    public String adhocName = "";
    public String adhocStatus = "";
    public final List<Row> rows = new ArrayList<>();

    public static class Row {
        public String title;
        public String subtitle;
        public String detail;
        public boolean ok;
        public String error;
        public String key;
    }
}
