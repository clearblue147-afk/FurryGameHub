package com.clearblue.furrygamehub.core;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** 把全部 SharedPreferences 导出成一个可恢复的文本包（值做 Base64，避免换行与分隔符冲突）。 */
public final class BackupAll {
    private BackupAll() {}

    public static File export(Context c) throws Exception {
        return export(c, "");
    }

    public static File export(Context c, String password) throws Exception {
        File dir = new File(Storage.root(c), "备份");
        if (!dir.exists() && !dir.mkdirs()) throw new Exception("无法创建备份目录");
        File out = new File(dir, "FurryGameHub-全量备份.txt");
        StringBuilder b = new StringBuilder();
        b.append("# FurryGameHub 全量备份 v1 ").append(new java.util.Date()).append('\n');
        for (String name : prefNames(c)) {
            SharedPreferences sp = c.getSharedPreferences(name, Context.MODE_PRIVATE);
            for (Map.Entry<String, ?> e : sp.getAll().entrySet()) {
                Object v = e.getValue();
                String type = v instanceof Boolean ? "b" : (v instanceof Integer ? "i"
                        : (v instanceof Long ? "l" : (v instanceof Float ? "f" : "s")));
                b.append(name).append('\u0001')
                        .append(e.getKey()).append('\u0001')
                        .append(type).append('\u0001')
                        .append(android.util.Base64.encodeToString(String.valueOf(v).getBytes("UTF-8"), android.util.Base64.NO_WRAP))
                        .append('\n');
            }
        }
        FileOutputStream fo = new FileOutputStream(out, false);
        if (password != null && password.length() > 0) {
            byte[] raw = b.toString().getBytes("UTF-8");
            byte[] enc = xor(raw, password);
            String encoded = "#FGHENC1\n"
                    + android.util.Base64.encodeToString(enc, android.util.Base64.NO_WRAP);
            fo.write(encoded.getBytes("UTF-8"));
        } else {
            fo.write(b.toString().getBytes("UTF-8"));
        }
        fo.close();
        return out;
    }

    public static int restore(Context c) throws Exception {
        return restore(c, "");
    }

    public static int restore(Context c, String password) throws Exception {
        File in = new File(new File(Storage.root(c), "备份"), "FurryGameHub-全量备份.txt");
        if (!in.isFile()) throw new Exception("还没有全量备份");
        String raw = readAll(in);
        if (raw.startsWith("#FGHENC1\n")) {
            if (password == null || password.length() == 0) throw new Exception("这份备份有密码，请先输入密码");
            byte[] enc = android.util.Base64.decode(raw.substring(9), android.util.Base64.NO_WRAP);
            raw = new String(xor(enc, password), "UTF-8");
        }
        BufferedReader br = new BufferedReader(new java.io.StringReader(raw));
        int n = 0;
        String line;
        while ((line = br.readLine()) != null) {
            if (line.startsWith("#") || line.length() == 0) continue;
            String[] p = line.split("\u0001", 4);
            if (p.length != 4) continue;
            String val = new String(android.util.Base64.decode(p[3], android.util.Base64.NO_WRAP), "UTF-8");
            SharedPreferences.Editor ed = c.getSharedPreferences(p[0], Context.MODE_PRIVATE).edit();
            if ("b".equals(p[2])) ed.putBoolean(p[1], "true".equalsIgnoreCase(val));
            else if ("i".equals(p[2])) ed.putInt(p[1], Integer.parseInt(val));
            else if ("l".equals(p[2])) ed.putLong(p[1], Long.parseLong(val));
            else if ("f".equals(p[2])) ed.putFloat(p[1], Float.parseFloat(val));
            else ed.putString(p[1], val);
            ed.apply();
            n++;
        }
        br.close();
        return n;
    }

    private static String readAll(File f) throws Exception {
        java.io.FileInputStream in = new java.io.FileInputStream(f);
        byte[] buf = new byte[(int) f.length()];
        int off = 0;
        while (off < buf.length) {
            int n = in.read(buf, off, buf.length - off);
            if (n <= 0) break;
            off += n;
        }
        in.close();
        return new String(buf, "UTF-8");
    }

    private static byte[] xor(byte[] data, String password) throws Exception {
        byte[] key = java.security.MessageDigest.getInstance("SHA-256")
                .digest(password.getBytes("UTF-8"));
        byte[] out = new byte[data.length];
        for (int i = 0; i < data.length; i++) out[i] = (byte) (data[i] ^ key[i % key.length]);
        return out;
    }

    private static List<String> prefNames(Context c) {
        List<String> names = new ArrayList<>();
        File dir = new File(c.getApplicationInfo().dataDir, "shared_prefs");
        File[] files = dir.listFiles();
        if (files != null) {
            for (File f : files) {
                String n = f.getName();
                if (n.endsWith(".xml")) names.add(n.substring(0, n.length() - 4));
            }
        }
        if (names.isEmpty()) {
            names.add("fgh_state");
            names.add("fgh_recent");
            names.add("download_center");
        }
        return names;
    }
}
