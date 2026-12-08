package com.clearblue.mcskin;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** 多项目存储：每个项目一个 64×64 PNG，加一行索引；画布尺寸只能通过 upgrade 变大。 */
final class ProjectStore {

    static final int[] SIZES = {16, 32, 60, 64, 128, 256, 512, 1024};
    private static final String IDX = "index.txt";
    private static final String CUR = "current";
    private static final String LEGACY = "work.png";

    static final class Proj {
        long id;
        String name;
        int size;
        boolean slim;
        long modified;

        String label(Context c) {
            return name;
        }

        String meta(Context c) {
            return Tr.s(c, "画布 64×64 · 导出 " + size,
                    "畫布 64×64 · 匯出 " + size,
                    "64x64 canvas · export " + size);
        }
    }

    private ProjectStore() {}

    static File dir(Context c) {
        File d = new File(c.getFilesDir(), "projects");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    static int rank(int size) {
        for (int i = 0; i < SIZES.length; i++) if (SIZES[i] == size) return i;
        return 3;
    }

    /** 只能由小变大：返回 null 表示不允许。 */
    static Integer[] biggerThan(int size) {
        int r = rank(size);
        if (r >= SIZES.length - 1) return new Integer[0];
        List<Integer> out = new ArrayList<Integer>();
        for (int i = r + 1; i < SIZES.length; i++) out.add(SIZES[i]);
        return out.toArray(new Integer[0]);
    }

    static List<Proj> list(Context c) {
        File f = new File(dir(c), IDX);
        if (!f.exists()) migrate(c);
        return read(c);
    }

    private static List<Proj> read(Context c) {
        List<Proj> out = new ArrayList<Proj>();
        File f = new File(dir(c), IDX);
        if (!f.exists()) return out;
        try {
            java.io.BufferedReader r = new java.io.BufferedReader(new java.io.InputStreamReader(
                    new java.io.FileInputStream(f), "UTF-8"));
            String line;
            while ((line = r.readLine()) != null) {
                Proj p = parse(line);
                if (p != null) out.add(p);
            }
            r.close();
        } catch (Throwable ignored) {
        }
        Collections.sort(out, new Comparator<Proj>() {
            @Override public int compare(Proj a, Proj b) {
                return a.modified == b.modified ? 0 : (a.modified > b.modified ? -1 : 1);
            }
        });
        return out;
    }

    private static Proj parse(String line) {
        String[] f = line.split("\\|", -1);
        if (f.length < 5) return null;
        try {
            Proj p = new Proj();
            p.id = Long.parseLong(f[0]);
            p.name = f[1].length() == 0 ? "项目" : f[1];
            p.size = Integer.parseInt(f[2]);
            p.slim = "1".equals(f[3]);
            p.modified = Long.parseLong(f[4]);
            if (rank(p.size) == 3 && p.size != 64) p.size = 64;
            return p;
        } catch (Throwable t) {
            return null;
        }
    }

    private static boolean write(Context c, List<Proj> list) {
        try {
            File f = new File(dir(c), IDX);
            File tmp = new File(dir(c), IDX + ".tmp");
            FileOutputStream os = new FileOutputStream(tmp, false);
            StringBuilder sb = new StringBuilder();
            for (Proj p : list) {
                sb.append(p.id).append('|').append(clean(p.name)).append('|')
                        .append(p.size).append('|').append(p.slim ? 1 : 0)
                        .append('|').append(p.modified).append('\n');
            }
            os.write(sb.toString().getBytes("UTF-8"));
            os.flush();
            os.close();
            if (f.exists()) f.delete();
            return tmp.renameTo(f);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static String clean(String s) {
        if (s == null) return "项目";
        String t = s.replace('|', '｜').replace('\n', ' ').trim();
        return t.length() == 0 ? "项目" : (t.length() > 24 ? t.substring(0, 24) : t);
    }

    /** 老版本的 work.png 迁成第一个项目，避免升级后画的东西不见了。 */
    private static void migrate(Context c) {
        File legacy = new File(c.getFilesDir(), LEGACY);
        SharedPreferences sp = c.getSharedPreferences(Tr.PREF, Context.MODE_PRIVATE);
        Proj p = new Proj();
        p.id = System.currentTimeMillis();
        p.name = Tr.s(c, "我的皮肤", "我的皮膚", "My skin");
        p.size = sp.getInt("exportSize", 64);
        p.slim = sp.getBoolean("slim", false);
        p.modified = p.id;
        if (legacy.exists()) {
            try {
                copy(legacy, file(c, p.id));
            } catch (Throwable ignored) {
            }
        } else {
            writeBlank(c, p);
        }
        List<Proj> list = new ArrayList<Proj>();
        list.add(p);
        write(c, list);
        setCurrent(c, p.id);
    }

    private static void writeBlank(Context c, Proj p) {
        try {
            Bitmap b = Skin.blank(p.size).toBitmap();
            FileOutputStream os = new FileOutputStream(file(c, p.id), false);
            b.compress(Bitmap.CompressFormat.PNG, 100, os);
            os.flush();
            os.close();
            b.recycle();
        } catch (Throwable ignored) {
        }
    }

    private static void copy(File from, File to) throws java.io.IOException {
        java.io.FileInputStream in = new java.io.FileInputStream(from);
        FileOutputStream out = new FileOutputStream(to, false);
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        in.close();
        out.flush();
        out.close();
    }

    static File file(Context c, long id) {
        return new File(dir(c), id + ".png");
    }

    static boolean exists(Context c, long id) {
        for (Proj p : read(c)) if (p.id == id) return true;
        return false;
    }

    static Proj current(Context c) {
        List<Proj> list = list(c);
        if (list.isEmpty()) return create(c, Tr.s(c, "新项目", "新專案", "New project"), 64, false);
        long id = c.getSharedPreferences(Tr.PREF, Context.MODE_PRIVATE).getLong(CUR, -1);
        for (Proj p : list) if (p.id == id) return p;
        setCurrent(c, list.get(0).id);
        return list.get(0);
    }

    static void setCurrent(Context c, long id) {
        c.getSharedPreferences(Tr.PREF, Context.MODE_PRIVATE).edit().putLong(CUR, id).apply();
    }

    static Proj create(Context c, String name, int size, boolean slim) {
        List<Proj> list = read(c);
        Proj p = new Proj();
        p.id = System.currentTimeMillis();
        p.name = clean(name);
        p.size = rank(size) == 3 && size != 64 ? 64 : size;
        p.slim = slim;
        p.modified = p.id;
        save(c, p, Skin.blank(p.size));
        list.add(p);
        write(c, list);
        setCurrent(c, p.id);
        return p;
    }

    /** 复制当前项目：像素完全一致，新 id、名字带「副本」。 */
    static Proj duplicate(Context c, Proj src, Skin skin) {
        List<Proj> list = read(c);
        Proj p = new Proj();
        p.id = System.currentTimeMillis();
        p.name = clean(src.name + Tr.s(c, " 副本", " 副本", " copy"));
        p.size = src.size;
        p.slim = src.slim;
        p.modified = p.id;
        save(c, p, skin == null ? Skin.blank(src.size) : skin.resize(src.size));
        list.add(p);
        write(c, list);
        return p;
    }

    static void rename(Context c, Proj p, String name) {
        List<Proj> list = read(c);
        for (Proj q : list) {
            if (q.id == p.id) {
                q.name = clean(name);
                q.modified = System.currentTimeMillis();
                p.name = q.name;
            }
        }
        write(c, list);
    }

    /** 删除项目；最后一个项目不许删，返回 false。 */
    static boolean delete(Context c, Proj p) {
        List<Proj> list = read(c);
        if (list.size() <= 1) return false;
        List<Proj> keep = new ArrayList<Proj>();
        for (Proj q : list) if (q.id != p.id) keep.add(q);
        if (!write(c, keep)) return false;
        for (Proj q : read(c)) if (q.id == p.id) return false;
        File f = file(c, p.id);
        if (f.exists()) f.delete();
        if (c.getSharedPreferences(Tr.PREF, Context.MODE_PRIVATE).getLong(CUR, -1) == p.id) {
            setCurrent(c, keep.get(0).id);
        }
        return true;
    }

    /** 升级画布/导出档位，只允许变大；像素按最近邻重采样到新尺寸后重写 PNG。 */
    static boolean upgrade(Context c, Proj p, int newSize) {
        if (rank(newSize) <= rank(p.size)) return false;
        Skin s = load(c, p);
        if (s == null) s = Skin.blank(p.size);
        Skin bigger = s.resize(newSize);
        try {
            Bitmap b = bigger.toBitmap();
            FileOutputStream os = new FileOutputStream(file(c, p.id), false);
            b.compress(Bitmap.CompressFormat.PNG, 100, os);
            os.flush();
            os.close();
            b.recycle();
        } catch (Throwable t) {
            return false;
        }
        List<Proj> list = read(c);
        for (Proj q : list) {
            if (q.id == p.id) {
                q.size = newSize;
                q.modified = System.currentTimeMillis();
                p.size = newSize;
                p.modified = q.modified;
            }
        }
        write(c, list);
        return true;
    }

    static void save(Context c, Proj p, Skin skin) {
        try {
            Bitmap b = skin.toBitmap();
            FileOutputStream os = new FileOutputStream(file(c, p.id), false);
            b.compress(Bitmap.CompressFormat.PNG, 100, os);
            os.flush();
            os.close();
            b.recycle();
        } catch (Throwable ignored) {
        }
        p.modified = System.currentTimeMillis();
        List<Proj> list = read(c);
        boolean found = false;
        for (Proj q : list) {
            if (q.id == p.id) {
                q.name = p.name;
                q.size = p.size;
                q.slim = p.slim;
                q.modified = p.modified;
                found = true;
            }
        }
        if (!found) list.add(p);
        write(c, list);
    }

    static Skin load(Context c, Proj p) {
        File f = file(c, p.id);
        if (!f.exists()) return Skin.blank(p.size);
        try {
            Bitmap b = BitmapFactory.decodeFile(f.getAbsolutePath());
            if (b == null) return Skin.blank(p.size);
            Skin s = Skin.fromBitmap(b);
            b.recycle();
            // 索引档位和 PNG 实际尺寸对不上时，按索引里的档位重采样，画布格子数才不会和档位脱节
            if (s.size != p.size) s = s.resize(p.size);
            return s;
        } catch (Throwable t) {
            return Skin.blank(p.size);
        }
    }
}
