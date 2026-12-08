package com.clearblue.furrywall;
import android.content.Context;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
@RunWith(RobolectricTestRunner.class) @Config(sdk=33)
public class SafeLiveTest {
 @Test public void live() {
  Context c=RuntimeEnvironment.getApplication();
  for (String id: new String[]{"safebooru","mixkit"}) {
   long t=System.currentTimeMillis();
   String cat = "mixkit".equals(id) ? "video" : "anime";
   List<WallpaperItem> l=SourceRegistry.find(id).load(c,cat,1,8,"");
   System.out.println("SAFE "+id+" n="+l.size()+" ms="+(System.currentTimeMillis()-t));
   for (int i=0;i<Math.min(3,l.size());i++) System.out.println("  "+l.get(i).title+" "+l.get(i).width+"x"+l.get(i).height+" "+l.get(i).fullUrl);
   if ("mixkit".equals(id)) {
    for (WallpaperItem w:l) {
     org.junit.Assert.assertTrue(w.fullUrl.contains("-720.mp4"));
     org.junit.Assert.assertFalse(w.title.toLowerCase().contains("anime"));
    }
   }
  }
 }

 @Test public void searchAndLiveTypes() {
  Context c=RuntimeEnvironment.getApplication();
  Set<String> sel=new HashSet<String>(); sel.add("safebooru");
  Catalog.Result s1=Catalog.load(c,"anime",1,"all might",sel);
  System.out.println("SEARCH n="+s1.items.size()+(s1.items.size()>0?(" first="+s1.items.get(0).title):""));
  org.junit.Assert.assertTrue(s1.items.size()>0);
  Set<String> live=new HashSet<String>(); live.add("mixkit");
  Catalog.Result d1=Catalog.load(c,"dynamic",1,"",live);
  org.junit.Assert.assertTrue(d1.items.size()>0);
  org.junit.Assert.assertTrue(d1.items.get(0).isVideo());
  for (WallpaperItem w:d1.items) {
   org.junit.Assert.assertTrue(w.isVideo());
   org.junit.Assert.assertNotNull(w.thumbUrl);
   org.junit.Assert.assertTrue(w.thumbUrl.startsWith("http"));
  }
 }

 @Test public void dynamicTenPerPage() {
  Context c=RuntimeEnvironment.getApplication();
  Set<String> sel=new HashSet<String>(); sel.add("mixkit");
  for (int p=1;p<=4;p++) {
   Catalog.Result r=Catalog.load(c,"dynamic",p,"",sel);
   System.out.println("DYNPAGE"+p+" n="+r.items.size());
   org.junit.Assert.assertEquals(10, r.items.size());
   for (WallpaperItem w:r.items) {
    org.junit.Assert.assertTrue(w.isVideo());
    org.junit.Assert.assertTrue(w.fullUrl.contains("-720.mp4"));
    org.junit.Assert.assertFalse(w.title.toLowerCase().contains("anime"));
   }
  }
 }

 @Test public void tenPerPage() {
  Context c=RuntimeEnvironment.getApplication();
  Set<String> sel=new HashSet<String>(); sel.add("safebooru");
  Catalog.Result r1=Catalog.load(c,"anime",1,"",sel);
  Catalog.Result r2=Catalog.load(c,"anime",2,"",sel);
  Catalog.Result r3=Catalog.load(c,"anime",3,"",sel);
  Catalog.Result r4=Catalog.load(c,"anime",4,"",sel);
  System.out.println("PAGE1 n="+r1.items.size()+" PAGE2 n="+r2.items.size()+" PAGE3 n="+r3.items.size()+" PAGE4 n="+r4.items.size());
  org.junit.Assert.assertEquals(10, r1.items.size());
  org.junit.Assert.assertEquals(10, r2.items.size());
  org.junit.Assert.assertEquals(10, r3.items.size());
  org.junit.Assert.assertEquals(10, r4.items.size());
  Set<String> keys=new HashSet<String>();
  for (WallpaperItem w:r1.items) keys.add(w.key);
  for (WallpaperItem w:r2.items) org.junit.Assert.assertFalse(keys.contains(w.key));
  for (WallpaperItem w:r3.items) org.junit.Assert.assertFalse(keys.contains(w.key));
  for (WallpaperItem w:r4.items) org.junit.Assert.assertFalse(keys.contains(w.key));
 }
}
