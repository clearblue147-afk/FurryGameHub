package com.clearblue.furrywall;
import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=33)
public class DebugSettingsTest {
 @Test public void dump() throws Exception {
  Activity a=Robolectric.buildActivity(MainActivity.class).setup().get();
  java.lang.reflect.Method m=MainActivity.class.getDeclaredMethod("selectTab",int.class,boolean.class);m.setAccessible(true);m.invoke(a,2,false);
  View root=a.findViewById(android.R.id.content);
  root.measure(View.MeasureSpec.makeMeasureSpec(1080,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(2280,View.MeasureSpec.EXACTLY));
  root.layout(0,0,1080,2280);
  dump(root,0);
 }
 void dump(View v,int d){
  if(d>12)return;
  StringBuilder b=new StringBuilder(); for(int i=0;i<d;i++)b.append(' ');
  b.append(v.getClass().getSimpleName()).append(" h=").append(v.getHeight()).append(" mh=").append(v.getMeasuredHeight());
  if(v.getLayoutParams()!=null)b.append(" lp=").append(v.getLayoutParams().width).append(',').append(v.getLayoutParams().height);
  if(v instanceof TextView)b.append(" text=").append(((TextView)v).getText());
  System.out.println(b.toString());
  if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v; for(int i=0;i<g.getChildCount();i++)dump(g.getChildAt(i),d+1);}
 }
}
