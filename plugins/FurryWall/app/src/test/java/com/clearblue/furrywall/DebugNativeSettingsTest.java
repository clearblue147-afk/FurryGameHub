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
import org.robolectric.annotation.GraphicsMode;
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=33, qualifiers="zh-rCN-w360dp-h760dp-xxhdpi")
public class DebugNativeSettingsTest {
 @Test public void dump() throws Exception {
  Activity a=Robolectric.buildActivity(MainActivity.class).setup().get();
  java.lang.reflect.Method m=MainActivity.class.getDeclaredMethod("selectTab",int.class,boolean.class);m.setAccessible(true);m.invoke(a,2,false);
  View root=a.findViewById(android.R.id.content);
  root.measure(View.MeasureSpec.makeMeasureSpec(1080,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(2280,View.MeasureSpec.EXACTLY));
  root.layout(0,0,1080,2280);
  ViewGroup shell=(ViewGroup)((ViewGroup)root).getChildAt(0);
  ViewGroup pageHost=(ViewGroup)shell.getChildAt(1);
  for(int i=0;i<pageHost.getChildCount();i++){View p=pageHost.getChildAt(i);System.out.println("PAGE "+i+" vis="+p.getVisibility()+" h="+p.getHeight()+" top="+p.getTop()+" class="+p.getClass().getSimpleName());}
  java.lang.reflect.Field pf=MainActivity.class.getDeclaredField("settingsPage");pf.setAccessible(true);
  dump((View)pf.get(a),0);
 }
 void dump(View v,int d){
  if(d>6)return;
  StringBuilder b=new StringBuilder(); for(int i=0;i<d;i++)b.append(' ');
  b.append(v.getClass().getSimpleName()).append(" h=").append(v.getHeight()).append(" top=").append(v.getTop());
  if(v.getLayoutParams()!=null)b.append(" lp=").append(v.getLayoutParams().width).append(',').append(v.getLayoutParams().height);
  if(v instanceof TextView)b.append(" text=").append(((TextView)v).getText());
  System.out.println(b.toString());
  if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v; for(int i=0;i<g.getChildCount();i++)dump(g.getChildAt(i),d+1);}
 }
}
