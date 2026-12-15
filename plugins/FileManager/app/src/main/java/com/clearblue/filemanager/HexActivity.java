package com.clearblue.filemanager;

import android.app.Activity;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.io.RandomAccessFile;

/** 十六进制查看器：装不出来的二进制文件，也能看前 512KB 的字节。 */
public class HexActivity extends Activity {

    public static final String EXTRA_PATH = "path";
    private static final int WINDOW = 512 * 1024;

    private Palette p;

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LocaleHelper.wrap(base));
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        
        SpringStyle.install(this);
String t = LocaleHelper.theme(this);
        boolean dark = "dark".equals(t) || (!"light".equals(t) && Palette.systemDark(this));
        setTheme(dark ? R.style.Theme_FM_Dark : R.style.Theme_FM_Light);
        p = Palette.of(this);
        String path = getIntent() == null ? null : getIntent().getStringExtra(EXTRA_PATH);
        if (path == null) {
            finish();
            return;
        }
        File f = new File(path);
        setContentView(build(f));
    }

    private View build(File f) {
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(p.bg);

        LinearLayout bar = Ui.row(this);
        Ui.pad(bar, this, 12, 12, 14, 8);
        TextView back = Ui.tv(this, getString(R.string.action_back), 13.5f, p.textSub);
        Ui.pad(back, this, 8, 6, 8, 6);
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        bar.addView(back);
        LinearLayout titles = Ui.col(this);
        Ui.pad(titles, this, 8, 0, 0, 0);
        titles.addView(Ui.tv(this, f.getName(), 16, p.text, true));
        titles.addView(Ui.tv(this, getString(R.string.hex_sub, Files.human(f.length())),
                11.5f, p.textSub));
        bar.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(bar);

        TextView hex = Ui.tv(this, readHex(f), 11.5f, p.text);
        hex.setTypeface(Typeface.MONOSPACE);
        hex.setTextIsSelectable(true);
        Ui.pad(hex, this, 12, 8, 12, 24);
        ScrollView sv = Ui.scroll(this);
        sv.addView(hex, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return root;
    }

    private String readHex(File f) {
        StringBuilder sb = new StringBuilder();
        RandomAccessFile raf = null;
        try {
            raf = new RandomAccessFile(f, "r");
            long limit = Math.min(f.length(), WINDOW);
            byte[] buf = new byte[16];
            long pos = 0;
            while (pos < limit) {
                int n = raf.read(buf);
                if (n <= 0) break;
                sb.append(String.format("%08x  ", pos));
                StringBuilder ascii = new StringBuilder();
                for (int i = 0; i < 16; i++) {
                    if (i < n) {
                        sb.append(String.format("%02x ", buf[i]));
                        char c = (char) (buf[i] & 0xFF);
                        ascii.append(c >= 32 && c < 127 ? c : '.');
                    } else {
                        sb.append("   ");
                        ascii.append(' ');
                    }
                    if (i == 7) sb.append(' ');
                }
                sb.append(" |").append(ascii).append("|\n");
                pos += n;
            }
            if (f.length() > limit) {
                sb.append("\n… 后面还有 ")
                        .append(Files.human(f.length() - limit)).append("，只显示前面部分");
            }
        } catch (Throwable t) {
            sb.append(getString(R.string.status_failed));
        } finally {
            try {
                if (raf != null) raf.close();
            } catch (Throwable ignored) {
            }
        }
        return sb.toString();
    }
}
