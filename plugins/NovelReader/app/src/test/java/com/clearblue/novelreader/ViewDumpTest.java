package com.clearblue.novelreader;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Field;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, manifest = Config.NONE, qualifiers = "w360dp-h800dp-xhdpi")
public class ViewDumpTest {
    @Test public void dump() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        ReaderActivityTest helper = new ReaderActivityTest();
        // build sample via reflection of private method
        java.lang.reflect.Method m = ReaderActivityTest.class.getDeclaredMethod("sample", Context.class);
        m.setAccessible(true); m.invoke(helper, c);
        Intent i = new Intent(c, ReaderActivity.class).putExtra("book", "test-book").putExtra("chapter", 0);
        ReaderActivity a = Robolectric.buildActivity(ReaderActivity.class, i).setup().get();
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
        View decor = a.getWindow().getDecorView();
        decor.measure(View.MeasureSpec.makeMeasureSpec(720, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1612, View.MeasureSpec.EXACTLY));
        decor.layout(0,0,720,1612);
        dump(decor, "");
        Bitmap bmp = Bitmap.createBitmap(720,1612,Bitmap.Config.ARGB_8888);
        decor.draw(new Canvas(bmp));
        int nonBg=0, first=0;
        for(int y=0;y<1612;y+=4) for(int x=0;x<720;x+=4){int col=bmp.getPixel(x,y); if(first==0) first=col; if(col!=first) nonBg++;}
        System.out.println("nonBg="+nonBg+" first="+Integer.toHexString(first));
        File out=new File("/home/user/Doubao/chats/38452604581173762/work/plugin/NovelReader/shot-dump.png");
        try(FileOutputStream fos=new FileOutputStream(out)){bmp.compress(Bitmap.CompressFormat.PNG,100,fos);}
    }
    private void dump(View v, String pre) {
        String text="";
        if(v instanceof TextView) text=" text="+((TextView)v).getText().toString().replace("\n"," ");
        System.out.println(pre+v.getClass().getSimpleName()+" vis="+v.getVisibility()+" "+v.getLeft()+","+v.getTop()+" "+v.getWidth()+"x"+v.getHeight()+text);
        if(v instanceof ViewGroup) for(int i=0;i<((ViewGroup)v).getChildCount();i++) dump(((ViewGroup)v).getChildAt(i), pre+" ");
    }
}
