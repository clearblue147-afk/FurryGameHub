package com.clearblue.furrygamehub;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

/** 链接历史归档的 JVM/Robolectric 回归：完整标记、元数据、10 轮上限和清空。 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class LinkHealthStoreTest {
    private Context app;
    private LinkStore store;

    @Before public void setUp() {
        app = RuntimeEnvironment.getApplication();
        store = LinkStore.get(app);
        store.clear();
        store.clearArchive();
    }

    private static LinkHealth.Target target(String url) {
        LinkHealth.Target t = new LinkHealth.Target();
        t.url = url;
        t.title = "测试条目";
        t.section = "测试分类";
        t.page = "测试页面";
        return t;
    }

    private static LinkHealth.Result result(String url, String status) {
        LinkHealth.Result r = new LinkHealth.Result();
        r.url = url;
        r.status = status;
        r.code = LinkHealth.OK.equals(status) ? 200 : 404;
        r.checkedAt = System.currentTimeMillis();
        r.message = LinkHealth.OK.equals(status) ? "" : "测试说明";
        return r;
    }

    private void addOne(String url, String status) {
        List<LinkHealth.Target> ts = new ArrayList<LinkHealth.Target>();
        ts.add(target(url));
        store.ensureTargets(ts);
        List<LinkHealth.Result> rs = new ArrayList<LinkHealth.Result>();
        rs.add(result(url, status));
        store.putAll(rs);
    }

    @Test public void archiveKeepsMetadataAndCompleteFlag() {
        addOne("https://example.com/a", LinkHealth.OK);
        long round = store.archiveAndReset(true);
        assertTrue(round > 0);
        List<LinkStore.Round> rounds = store.archiveRounds();
        assertEquals(1, rounds.size());
        assertEquals(round, rounds.get(0).id);
        assertTrue(rounds.get(0).complete);

        final LinkHealth.Result[] archived = new LinkHealth.Result[1];
        store.forEachArchive(round, new LinkStore.RowSink() {
            @Override public void row(LinkHealth.Result r) { archived[0] = r; }
        });
        assertEquals("测试条目", archived[0].title);
        assertEquals("测试分类", archived[0].section);
        assertEquals("测试页面", archived[0].page);
    }

    @Test public void interruptedRoundIsMarkedIncomplete() {
        addOne("https://example.com/b", LinkHealth.DEAD);
        long round = store.archiveAndReset(false);
        assertTrue(round > 0);
        List<LinkStore.Round> rounds = store.archiveRounds();
        assertEquals(1, rounds.size());
        assertFalse(rounds.get(0).complete);
    }

    @Test public void archiveKeepsOnlyTenRounds() {
        for (int i = 0; i < 12; i++) {
            addOne("https://example.com/r" + i, LinkHealth.OK);
            store.archiveAndReset(true);
        }
        List<LinkStore.Round> rounds = store.archiveRounds();
        assertEquals(LinkStore.MAX_ARCHIVE_ROUNDS, rounds.size());
        assertTrue(rounds.get(0).id > rounds.get(rounds.size() - 1).id);
    }

    @Test public void clearArchiveLeavesCurrentResults() {
        addOne("https://example.com/c", LinkHealth.OK);
        store.archiveAndReset(true);
        addOne("https://example.com/d", LinkHealth.OK);
        store.clearArchive();
        assertTrue(store.archiveRounds().isEmpty());
        assertEquals(2, store.count("all"));
    }
}
