package com.inkshelf.reader;

import android.content.Context;

import com.inkshelf.extension.ExtPage;
import com.inkshelf.extension.ExtensionRuntime;

import java.util.ArrayList;
import java.util.List;

/** 远程章节路由：内置 MangaDex 与扩展源都走这里，阅读器/详情页不感知来源。 */
public final class RemoteSource {
    public interface PagesDone { void onDone(List<String> pages, String error); }

    private RemoteSource() {}

    public static boolean isExtension(Store.Manga m) {
        return m != null && m.extPkg != null && m.extPkg.length() > 0 && m.extSourceId != 0;
    }

    public static void loadPages(Context c, Store.Manga m, Store.Chapter ch, PagesDone done) {
        if (ch == null || ch.remoteId == null || ch.remoteId.length() == 0) {
            done.onDone(null, "章节没有远程地址");
            return;
        }
        if (isExtension(m)) {
            ExtensionRuntime.loadPages(m.extPkg, m.extSourceId, ch.remoteId, ch.title, (pages, error) -> {
                if (error != null || pages == null) { done.onDone(null, error == null ? "扩展没有返回图片" : error); return; }
                List<String> urls = new ArrayList<>();
                for (ExtPage p : pages) urls.add(p.url);
                done.onDone(urls, null);
            });
            return;
        }
        MangaDexSource.loadPages(ch.remoteId, (pages, error) -> done.onDone(pages, error));
    }

    public static List<String> loadPagesBlocking(Store.Manga m, Store.Chapter ch) {
        if (ch == null || ch.remoteId == null || ch.remoteId.length() == 0) return new ArrayList<>();
        if (isExtension(m)) {
            List<String> urls = new ArrayList<>();
            for (ExtPage p : ExtensionRuntime.loadPagesBlocking(m.extPkg, m.extSourceId, ch.remoteId, ch.title)) urls.add(p.url);
            return urls;
        }
        try { return MangaDexSource.fetchPages(ch.remoteId); }
        catch (Exception e) { return new ArrayList<>(); }
    }
}
