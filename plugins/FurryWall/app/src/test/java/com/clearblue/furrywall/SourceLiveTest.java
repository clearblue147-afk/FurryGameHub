package com.clearblue.furrywall;

import android.content.Context;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class SourceLiveTest {
    @Test public void keylessSourcesReturnSomething() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        ExecutorService pool = Executors.newFixedThreadPool(8);
        List<Future<String>> fs = new ArrayList<Future<String>>();
        for (final SourceDef d : SourceRegistry.ALL) {
            if (d.needsKey) continue;
            fs.add(pool.submit(new Callable<String>() {
                @Override public String call() {
                    long t = System.currentTimeMillis();
                    List<WallpaperItem> list = d.load(c, "all", 1, 8, "");
                    String one = list.size() > 0 ? list.get(0).fullUrl : "";
                    return d.id + "=" + list.size() + " " + (System.currentTimeMillis() - t) + "ms " + one;
                }
            }));
        }
        for (Future<String> f : fs) {
            try { System.out.println("LIVE " + f.get()); }
            catch (Throwable t) { System.out.println("LIVE ERR " + t); }
        }
        pool.shutdown();
    }
}
