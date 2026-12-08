package com.inkshelf.feature.settings;

import java.util.ArrayList;
import java.util.List;

/** 设置页的状态快照；Java 负责读 Store 和弹窗，Compose 只负责列表渲染。 */
public class SettingsData {
    public int themeIndex;
    public final List<Item> items = new ArrayList<>();

    public static class Item {
        public String section = "";
        public String id = "";
        public String title;
        public String sub;
        public boolean danger;
        public Item(String section, String id, String title, String sub) {
            this.section = section; this.id = id; this.title = title; this.sub = sub;
        }
    }

    public SettingsData add(String section, String id, String title, String sub) {
        items.add(new Item(section, id, title, sub));
        return this;
    }
}
