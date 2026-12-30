package com.clearblue.furrygamehub.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;

import org.json.JSONArray;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.RandomAccessFile;
import java.util.ArrayList;
import java.util.List;

/**
 * 个人页的「精选图片」：最多 5 张，每张压到 1 MB 以内。
 *
 * 文件按账号分：files/profile/photos/&lt;ID&gt;-&lt;槽位&gt;.jpg，
 * 顺序记在 pref 的一个 JSON 数组里（槽位号，按显示顺序）。
 *
 * 水印是幂等的：先查这张图有没有水印（JPEG 注释标记 + 像素启发式），
 * 有就一个像素都不动，没有才烧上去，反复跑不会叠成两层。
 */
public final class PhotoStore {

    public static final int MAX = 5;
    /** 单张上限 1 MB。 */
    public static final int LIMIT = 1024 * 1024;

    private static final String KEY = "photos|";
    private static final String WM = "wm3|";
    private static final String DESC = "pdesc|";
    /** 这一张只在个人页看，不随名片公开。 */
    private static final String HIDE = "phide|";
    public static final int DESC_MAX = 100;
    private static final int WM_VER = 3;

    /** 水印样式：0 关，1 只在右下，2 双角（默认）。 */
    private static final String STYLE = "wstyle|";
    /** 管理层下发的强制开关（fgh_cloud 里）。 */
    private static final String FORCE = "wm_force";
    private static final String MARK = "FGHWM:";
    private static final String COMP = "1.7-clearblue-01-img3";

    private PhotoStore() {
    }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("fgh_profile", Context.MODE_PRIVATE);
    }

    private static String uid(Context c) {
        String i = ProfileStore.id(c);
        return i == null ? "" : i;
    }

    public static File dir(Context c) {
        File d = new File(c.getFilesDir(), "profile/photos");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    private static String key(Context c, int slot) {
        return uid(c) + "|" + slot;
    }

    public static File file(Context c, int slot) {
        return new File(dir(c), uid(c) + "-" + slot + ".jpg");
    }


    // ------------------------------------------------------------ 列表维护

    public static List<Integer> slots(Context c) {
        List<Integer> out = new ArrayList<>();
        try {
            String raw = sp(c).getString(KEY + uid(c), "[]");
            JSONArray a = new JSONArray(raw == null ? "[]" : raw);
            for (int i = 0; i < a.length(); i++) {
                int s = a.optInt(i, 0);
                if (s <= 0 || out.contains(s)) continue;
                File f = file(c, s);
                if (f.isFile() && f.length() > 512) out.add(s);
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PhotoStore"); }
        return out;
    }

    public static int count(Context c) {
        return slots(c).size();
    }

    public static boolean full(Context c) {
        return count(c) >= MAX;
    }

    private static void save(Context c, List<Integer> list) {
        JSONArray a = new JSONArray();
        for (int s : list) a.put(s);
        sp(c).edit().putString(KEY + uid(c), a.toString()).apply();
    }

    /** 挪动某一张的位置：delta 负数是往前，正数是往后。 */
    public static void move(Context c, int slot, int delta) {
        List<Integer> list = slots(c);
        int at = list.indexOf(slot);
        if (at < 0) return;
        int to = Math.max(0, Math.min(list.size() - 1, at + delta));
        if (to == at) return;
        list.remove(at);
        list.add(to, slot);
        save(c, list);
        CloudCard.autoSync(c);
    }

    public static void moveFirst(Context c, int slot) {
        moveToInner(c, slot, 0);
    }

    public static void moveLast(Context c, int slot) {
        moveToInner(c, slot, MAX);
    }

    /** 把某张挪到指定序号（0 开始），拖拽落点用它。 */
    public static void moveTo(Context c, int slot, int index) {
        moveToInner(c, slot, index);
    }

    private static void moveToInner(Context c, int slot, int index) {
        List<Integer> list = slots(c);
        int at = list.indexOf(slot);
        if (at < 0) return;
        int to = Math.max(0, Math.min(list.size() - 1, index));
        if (to == at) return;
        list.remove(at);
        list.add(to, slot);
        save(c, list);
        CloudCard.autoSync(c);
    }

    // ------------------------------------------------------------ 增删改

    public static boolean add(Context c, Bitmap src) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.PHOTO);
        if (src == null) return false;
        List<Integer> list = slots(c);
        if (list.size() >= MAX) return false;
        int slot = 1;
        while (list.contains(slot)) slot++;
        byte[] body = encode(c, src);
        if (body == null || body.length > LIMIT + 4096) return false;
        File f = file(c, slot);
        FileOutputStream out = null;
        try {
            out = new FileOutputStream(f);
            out.write(body);
            out.flush();
            return true;
        } catch (Throwable t) {
            return false;
        } finally {
            if (out != null) try { out.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PhotoStore"); }
            if (!(f.isFile() && f.length() > 512)) f.delete();
            else {
                list.add(slot);
                save(c, list);
                sp(c).edit().putInt(WM + key(c, slot), WM_VER).apply();
                CloudCard.autoSync(c);
            }
        }
    }

    /** 换掉某一槽位的图：位置留下，描述也留下。 */
    public static boolean replace(Context c, int slot, Bitmap src) {
        if (src == null || slot <= 0) return false;
        byte[] body = encode(c, src);
        if (body == null) return false;
        File f = file(c, slot);
        FileOutputStream out = null;
        try {
            out = new FileOutputStream(f);
            out.write(body);
            out.flush();
            return true;
        } catch (Throwable t) {
            return false;
        } finally {
            if (out != null) try { out.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PhotoStore"); }
            sp(c).edit().putInt(WM + key(c, slot), WM_VER).apply();
            CloudCard.autoSync(c);
        }
    }

    public static void remove(Context c, int slot) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.PHOTO);
        List<Integer> list = slots(c);
        list.remove(Integer.valueOf(slot));
        File f = file(c, slot);
        if (f.isFile()) f.delete();
        sp(c).edit().remove(WM + key(c, slot)).remove(DESC + key(c, slot))
                .remove(HIDE + key(c, slot)).apply();
        save(c, list);
        CloudCard.autoSync(c);
    }

    public static void clear(Context c) {
        for (int s : slots(c)) {
            File f = file(c, s);
            if (f.isFile()) f.delete();
            sp(c).edit().remove(WM + key(c, s)).remove(DESC + key(c, s)).apply();
        }
        sp(c).edit().remove(KEY + uid(c)).apply();
        CloudCard.autoSync(c);
    }

    public static void clearOf(Context c, String id) {
        if (id == null || id.length() == 0) return;
        File d = dir(c);
        String[] names = d.list();
        if (names != null) {
            for (String n : names) {
                if (n.startsWith(id + "-")) new File(d, n).delete();
            }
        }
        sp(c).edit().remove(KEY + id).apply();
    }

    // ------------------------------------------------------------ 描述

    public static String desc(Context c, int slot) {
        String v = sp(c).getString(DESC + key(c, slot), "");
        return v == null ? "" : v;
    }

    public static void setDesc(Context c, int slot, String text) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.PHOTO);
        String v = text == null ? "" : text.trim();
        if (com.clearblue.furrygamehub.ktext.Grapheme.count(v) > DESC_MAX) {
            v = com.clearblue.furrygamehub.ktext.Grapheme.safeCut(v, DESC_MAX).toString().trim();
        }
        if (v.length() == 0) sp(c).edit().remove(DESC + key(c, slot)).apply();
        else sp(c).edit().putString(DESC + key(c, slot), v).apply();
        CloudCard.autoSync(c);
    }

    public static boolean hidden(Context c, int slot) {
        return sp(c).getBoolean(HIDE + key(c, slot), false);
    }

    public static void setHidden(Context c, int slot, boolean on) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.PHOTO);
        sp(c).edit().putBoolean(HIDE + key(c, slot), on).apply();
        CloudCard.autoSync(c);
    }

    /**
     * 这张图要不要出现在名片上（默认要）。
     * 跟「仅自己可见」是两档：仅自己可见＝哪都不传；这个关掉只是不上名片，个人页还看得见。
     */
    public static boolean onCard(Context c, int slot) {
        return sp(c).getBoolean("pcard|" + key(c, slot), true);
    }

    public static void setOnCard(Context c, int slot, boolean on) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.PHOTO);
        sp(c).edit().putBoolean("pcard|" + key(c, slot), on).apply();
        CloudCard.autoSync(c);
    }

    /** 每张图实际占多少字节（压完的大小）。 */
    public static long bytes(Context c, int slot) {
        File f = file(c, slot);
        return f.isFile() ? f.length() : 0L;
    }

    // ------------------------------------------------------------ 水印策略

    public static int style(Context c) {
        return sp(c).getInt(STYLE + uid(c), 2);
    }

    public static void setStyle(Context c, int style) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.PHOTO);
        sp(c).edit().putInt(STYLE + uid(c), Math.max(0, Math.min(2, style))).apply();
        CloudCard.autoSync(c);
    }

    /** 管理层强制开：强制时忽略个人设置，一律双角。 */
    public static boolean forced(Context c) {
        return c.getSharedPreferences("fgh_cloud", Context.MODE_PRIVATE)
                .getBoolean(FORCE, false);
    }

    public static void setForced(Context c, boolean on) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.PHOTO);
        c.getSharedPreferences("fgh_cloud", Context.MODE_PRIVATE).edit()
                .putBoolean(FORCE, on).apply();
    }

    /** 实际要用的画法：0 不画，1 只右下，2 双角。 */
    public static int effectiveStyle(Context c) {
        if (forced(c)) return 2;
        return style(c);
    }

    // ------------------------------------------------------------ 水印绘制

    private static String who(Context c) {
        String id = uid(c);
        String name = ProfileStore.name(c);
        if (name == null || name.trim().length() == 0) name = id;
        return name.trim();
    }

    /**
     * 在图上烧水印。样式 0 直接原样返回（不复制、不画）。
     * 长名字按可用宽度自动缩字号，缩到最小还超就截断，绝不顶出画布。
     */
    public static Bitmap mark(Context c, Bitmap src) {
        if (src == null) return null;
        int style = effectiveStyle(c);
        if (style == 0) return src;
        try {
            Bitmap out = src.copy(Bitmap.Config.ARGB_8888, true);
            if (out == null) return src;
            Canvas cv = new Canvas(out);
            float w = out.getWidth(), h = out.getHeight();
            float unit = Math.min(w, h);
            float margin = Math.max(6f, unit * 0.035f);
            float avail = w - margin * 2f;

            String id = uid(c);
            String name = who(c);
            String brand = "FurryGameHub";

            float t1 = Math.max(9f, unit * 0.036f);
            float t2 = Math.max(8f, unit * 0.028f);
            float t3 = Math.max(7f, unit * 0.024f);

            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setTypeface(Typeface.DEFAULT_BOLD);
            p.setColor(0xFFFFFFFF);
            p.setShadowLayer(Math.max(2f, unit * 0.006f), 0,
                    Math.max(1f, unit * 0.003f), 0xCC000000);

            p.setTextSize(t1);
            float nameW = p.measureText(name);
            if (nameW > avail && nameW > 0) {
                float k = avail / nameW;
                t1 = Math.max(7f, t1 * k);
                p.setTextSize(t1);
                if (p.measureText(name) > avail) {
                    String cut = name;
                    while (cut.length() > 1 && p.measureText(cut + "…") > avail) {
                        cut = cut.substring(0, cut.length() - 1);
                    }
                    name = cut + "…";
                }
            }
            p.setTextSize(t2);
            if (p.measureText(id) > avail && p.measureText(id) > 0) {
                float k = avail / p.measureText(id);
                t2 = Math.max(6.5f, t2 * k);
            }
            p.setTextSize(t3);
            if (p.measureText(brand) > avail && p.measureText(brand) > 0) {
                float k = avail / p.measureText(brand);
                t3 = Math.max(6f, t3 * k);
            }

            float gap = Math.max(2f, unit * 0.008f);
            boolean both = style == 2;

            if (both) {
                float y = margin + t1;
                p.setTextSize(t1);
                p.setTextAlign(Paint.Align.LEFT);
                cv.drawText(name, margin, y, p);
                y += gap + t2;
                p.setTextSize(t2);
                cv.drawText(id, margin, y, p);
                y += gap + t3;
                p.setTextSize(t3);
                cv.drawText(brand, margin, y, p);
            }

            p.setTextAlign(Paint.Align.RIGHT);
            float bx = w - margin;
            float by = h - margin;
            p.setTextSize(t3);
            cv.drawText(brand, bx, by, p);
            by -= gap + t2;
            p.setTextSize(t2);
            cv.drawText(id, bx, by, p);
            by -= gap + t1;
            p.setTextSize(t1);
            cv.drawText(name, bx, by, p);

            if (out != src) src.recycle();
            return out;
        } catch (Throwable t) {
            return src;
        }
    }

    // ------------------------------------------------------------ 查有没有打过

    /** JPEG 注释段里有没有我们那行：同一张图第二次进来一定查得到。 */
    public static boolean hasMark(File f) {
        if (f == null || !f.isFile()) return false;
        RandomAccessFile raf = null;
        try {
            raf = new RandomAccessFile(f, "r");
            int n = (int) Math.min(f.length(), 4096L);
            byte[] head = new byte[n];
            raf.readFully(head);
            return new String(head, "ISO-8859-1").contains(MARK);
        } catch (Throwable t) {
            return false;
        } finally {
            if (raf != null) try { raf.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PhotoStore"); }
        }
    }

    /**
     * 像素兜底：只在两个角那几条字带里找「亮字 + 暗描边」的笔画。
     * 没有标记的老图靠它判断，命中就当已经有水印，不再叠一层。
     */
    public static boolean looksWatermarked(Bitmap b) {
        if (b == null) return false;
        try {
            int w = Math.min(360, b.getWidth());
            if (w <= 0) return false;
            int h = Math.max(1, Math.round(b.getHeight() * (w / (float) b.getWidth())));
            Bitmap small = Bitmap.createScaledBitmap(b, w, h, false);
            int[] px = new int[w * h];
            small.getPixels(px, 0, w, 0, 0, w, h);
            if (small != b) small.recycle();
            boolean tl = band(px, w, h, 0.0f, 0.0f, 0.55f, 0.16f);
            boolean br = band(px, w, h, 0.45f, 0.84f, 1.0f, 1.0f);
            return tl && br;
        } catch (Throwable t) {
            return false;
        }
    }

    private static boolean band(int[] px, int w, int h, float x0, float y0, float x1, float y1) {
        int left = (int) (x0 * w), right = (int) (x1 * w);
        int top = (int) (y0 * h), bottom = (int) (y1 * h);
        int total = 0, edge = 0;
        for (int y = Math.max(1, top); y < Math.min(h - 1, bottom); y++) {
            for (int x = Math.max(1, left); x < Math.min(w - 1, right); x++) {
                int c = px[y * w + x];
                int lum = lum(c);
                total++;
                if (lum < 205) continue;
                boolean dark = false;
                for (int dy = -2; dy <= 2 && !dark; dy += 2) {
                    for (int dx = -2; dx <= 2; dx += 2) {
                        int nx = x + dx, ny = y + dy;
                        if (nx < 0 || ny < 0 || nx >= w || ny >= h) continue;
                        if (lum(px[ny * w + nx]) < 95) { dark = true; break; }
                    }
                }
                if (dark) edge++;
            }
        }
        if (total <= 0) return false;
        return edge >= Math.max(30, (int) (total * 0.012f));
    }

    private static int lum(int c) {
        int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, b = c & 0xFF;
        return (r * 299 + g * 587 + b * 114) / 1000;
    }

    // ------------------------------------------------------------ 补烧

    /**
     * 给还没有水印的老图补一遍；已经有的（标记或像素判定）一律跳过。
     * 降采样解码、一次只处理一张、跑完立刻释放。
     */
    public static boolean ensureMarks(Context c) {
        if (effectiveStyle(c) == 0) return false;
        boolean changed = false;
        for (int slot : slots(c)) {
            File f = file(c, slot);
            if (hasMark(f)) {
                if (sp(c).getInt(WM + key(c, slot), 0) < WM_VER) {
                    sp(c).edit().putInt(WM + key(c, slot), WM_VER).apply();
                }
                continue;
            }
            Bitmap b = null;
            try {
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inJustDecodeBounds = true;
                BitmapFactory.decodeFile(f.getAbsolutePath(), o);
                int sample = 1;
                int big = Math.max(o.outWidth, o.outHeight);
                while (big / (sample * 2) > 1600) sample *= 2;
                BitmapFactory.Options o2 = new BitmapFactory.Options();
                o2.inSampleSize = sample;
                o2.inPreferredConfig = Bitmap.Config.ARGB_8888;
                b = BitmapFactory.decodeFile(f.getAbsolutePath(), o2);
                if (b == null) continue;
                if (looksWatermarked(b)) {
                    sp(c).edit().putInt(WM + key(c, slot), WM_VER).apply();
                    continue;
                }
                byte[] body = encode(c, b);
                if (body == null) continue;
                FileOutputStream out = new FileOutputStream(f);
                out.write(body);
                out.flush();
                out.close();
                sp(c).edit().putInt(WM + key(c, slot), WM_VER).apply();
                changed = true;
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PhotoStore"); } finally {
                if (b != null && !b.isRecycled()) b.recycle();
            }
        }
        if (changed) CloudCard.autoSync(c);
        return changed;
    }

    // ------------------------------------------------------------ 编码

    /** 画水印 → 压到 1 MB → 写注释标记，一步到位。 */
    private static byte[] encode(Context c, Bitmap src) {
        byte[] body = shrink(mark(c, src));
        if (body == null) return null;
        if (effectiveStyle(c) > 0) body = stamp(body);
        return body;
    }

    /** 在 JPEG 的 SOI 后面插一个注释段：下次进来一眼就知道打过了。 */
    static byte[] stamp(byte[] jpg) {
        try {
            if (jpg == null || jpg.length < 4) return jpg;
            if (jpg[0] != (byte) 0xFF || jpg[1] != (byte) 0xD8) return jpg;
            byte[] t = (MARK + COMP).getBytes("ISO-8859-1");
            int len = t.length + 2;
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            bo.write(jpg, 0, 2);
            bo.write(0xFF);
            bo.write(0xFE);
            bo.write((len >> 8) & 0xFF);
            bo.write(len & 0xFF);
            bo.write(t);
            bo.write(jpg, 2, jpg.length - 2);
            return bo.toByteArray();
        } catch (Throwable t) {
            return jpg;
        }
    }

    /** 压到 1 MB 以内：先降质量，再降尺寸。 */
    public static byte[] shrink(Bitmap src) {
        if (src == null) return null;
        try {
            int maxSide = 1600;
            Bitmap work = src;
            int big = Math.max(work.getWidth(), work.getHeight());
            if (big > maxSide) {
                float k = maxSide / (float) big;
                work = Bitmap.createScaledBitmap(work,
                        Math.max(1, (int) (work.getWidth() * k)),
                        Math.max(1, (int) (work.getHeight() * k)), true);
            }
            int[] qualities = new int[]{92, 85, 78, 70, 60, 50, 42, 34};
            for (int round = 0; round < 4; round++) {
                for (int q : qualities) {
                    ByteArrayOutputStream bo = new ByteArrayOutputStream();
                    work.compress(Bitmap.CompressFormat.JPEG, q, bo);
                    byte[] b = bo.toByteArray();
                    if (b.length <= LIMIT) return b;
                }
                int w = work.getWidth(), h = work.getHeight();
                if (w <= 320 && h <= 320) {
                    ByteArrayOutputStream bo = new ByteArrayOutputStream();
                    work.compress(Bitmap.CompressFormat.JPEG, 30, bo);
                    return bo.toByteArray();
                }
                work = Bitmap.createScaledBitmap(work, Math.max(1, (int) (w * 0.7f)),
                        Math.max(1, (int) (h * 0.7f)), true);
            }
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            work.compress(Bitmap.CompressFormat.JPEG, 30, bo);
            return bo.toByteArray();
        } catch (Throwable t) {
            return null;
        }
    }
}
