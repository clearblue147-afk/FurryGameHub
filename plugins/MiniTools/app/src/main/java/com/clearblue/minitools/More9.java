package com.clearblue.minitools;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;

import java.io.ByteArrayOutputStream;
import java.nio.charset.Charset;
import java.util.Locale;

/** 图片导入与格式转换：互转、缩放、旋转、灰度、裁剪、Base64。 */
final class More9 {

    private More9() {}

    private static Tool.In imgIn() {
        return Tool.In.pick("图片文件", "圖片檔案", "Image file", "image/*");
    }

    static void addAll() {
        formats();
        resize();
        transform();
        extras();
    }

    private static Bitmap load(Context c, String ref) throws Exception {
        byte[] raw = Files.bytes(c, ref);
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = false;
        Bitmap b;
        try {
            b = BitmapFactory.decodeByteArray(raw, 0, raw.length, o);
        } catch (OutOfMemoryError e) {
            throw new IllegalArgumentException("图片太大，先缩小再试");
        }
        if (b == null) throw new IllegalArgumentException("不是能识别的图片");
        return b;
    }

    private static String save(Context c, String[] in, String suffix, Bitmap b,
                               Bitmap.CompressFormat fmt, int quality, String note) throws Exception {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        b.compress(fmt, quality, bo);
        String nm = Files.name(c, Tools.s(in, 0));
        String out = Files.base(nm) + suffix;
        String path = Files.save(c, out, bo.toByteArray());
        return Files.out(path, nm + " → " + out + "\n" + b.getWidth() + " × " + b.getHeight()
                + "  ·  " + bo.size() / 1024 + " KB" + (note == null ? "" : "\n" + note));
    }

    private static void formats() {
        Object[][] fmts = {
                {"png", Bitmap.CompressFormat.PNG, 100, ".png"},
                {"jpg95", Bitmap.CompressFormat.JPEG, 95, ".jpg"},
                {"jpg85", Bitmap.CompressFormat.JPEG, 85, ".jpg"},
                {"jpg70", Bitmap.CompressFormat.JPEG, 70, ".jpg"},
                {"webp90", Bitmap.CompressFormat.WEBP, 90, ".webp"},
                {"webp60", Bitmap.CompressFormat.WEBP, 60, ".webp"},
        };
        String[] names = {"转 PNG（无损）", "转 JPG（95 质量）", "转 JPG（85 质量）", "转 JPG（70 质量，更小）",
                "转 WEBP（90 质量）", "转 WEBP（60 质量，更小）"};
        String[] tw = {"轉 PNG（無損）", "轉 JPG（95 品質）", "轉 JPG（85 品質）", "轉 JPG（70 品質，更小）",
                "轉 WEBP（90 品質）", "轉 WEBP（60 品質，更小）"};
        String[] en = {"To PNG (lossless)", "To JPG (quality 95)", "To JPG (quality 85)", "To JPG (quality 70)",
                "To WEBP (quality 90)", "To WEBP (quality 60)"};
        for (int i = 0; i < fmts.length; i++) {
            final Bitmap.CompressFormat fmt = (Bitmap.CompressFormat) fmts[i][1];
            final int q = (Integer) fmts[i][2];
            final String suffix = (String) fmts[i][3];
            Tools.add(Tools.t("i.fmt." + fmts[i][0], "img", names[i], tw[i], en[i],
                    "把图片另存为 " + suffix.substring(1).toUpperCase(Locale.US) + "，导出新文件。",
                    "把圖片另存為 " + suffix.substring(1).toUpperCase(Locale.US) + "，匯出新檔案。",
                    "Re-encode the image as " + suffix.substring(1).toUpperCase(Locale.US) + ".",
                    new Tool.In[]{imgIn()}, (c, in) -> {
                        Bitmap b = load(c, Tools.s(in, 0));
                        String r = save(c, in, suffix, b, fmt, q, null);
                        b.recycle();
                        return r;
                    }));
        }
    }

    private static final int[] PCT = {25, 50, 75, 150, 200};

    private static void resize() {
        for (final int p : PCT) {
            Tools.add(Tools.t("i.scale." + p, "img", "缩放到 " + p + "%", "縮放到 " + p + "%", "Resize to " + p + "%",
                    "按比例把图片缩成原来的 " + p + "%，导出 PNG。",
                    "依比例把圖片縮成原來的 " + p + "%，匯出 PNG。",
                    "Scale the image to " + p + "% of its size and export PNG.",
                    new Tool.In[]{imgIn()}, (c, in) -> {
                        Bitmap src = load(c, Tools.s(in, 0));
                        int w = Math.max(1, src.getWidth() * p / 100);
                        int h = Math.max(1, src.getHeight() * p / 100);
                        Bitmap out = Bitmap.createScaledBitmap(src, w, h, true);
                        String r = save(c, in, "-" + p + ".png", out, Bitmap.CompressFormat.PNG, 100, null);
                        if (out != src) out.recycle();
                        src.recycle();
                        return r;
                    }));
        }
    }

    private static void transform() {
        int[] deg = {90, 180, 270};
        for (final int d : deg) {
            Tools.add(Tools.t("i.rot." + d, "img", "旋转 " + d + "°", "旋轉 " + d + "°", "Rotate " + d + "°",
                    "把图片顺时针旋转 " + d + " 度，导出 PNG。",
                    "把圖片順時針旋轉 " + d + " 度，匯出 PNG。",
                    "Rotate the image " + d + " degrees clockwise.",
                    new Tool.In[]{imgIn()}, (c, in) -> {
                        Bitmap src = load(c, Tools.s(in, 0));
                        Matrix m = new Matrix();
                        m.postRotate(d);
                        Bitmap out = Bitmap.createBitmap(src, 0, 0, src.getWidth(), src.getHeight(), m, true);
                        String r = save(c, in, "-r" + d + ".png", out, Bitmap.CompressFormat.PNG, 100, null);
                        if (out != src) out.recycle();
                        src.recycle();
                        return r;
                    }));
        }
        Tools.add(Tools.t("i.flip.h", "img", "水平翻转", "水平翻轉", "Flip horizontally",
                "把图片左右镜像，导出 PNG。", "把圖片左右鏡像，匯出 PNG。", "Mirror the image left to right.",
                new Tool.In[]{imgIn()}, (c, in) -> {
                    Bitmap src = load(c, Tools.s(in, 0));
                    Matrix m = new Matrix();
                    m.postScale(-1, 1);
                    Bitmap out = Bitmap.createBitmap(src, 0, 0, src.getWidth(), src.getHeight(), m, true);
                    String r = save(c, in, "-flip.png", out, Bitmap.CompressFormat.PNG, 100, null);
                    if (out != src) out.recycle();
                    src.recycle();
                    return r;
                }));
        Tools.add(Tools.t("i.flip.v", "img", "垂直翻转", "垂直翻轉", "Flip vertically",
                "把图片上下镜像，导出 PNG。", "把圖片上下鏡像，匯出 PNG。", "Mirror the image top to bottom.",
                new Tool.In[]{imgIn()}, (c, in) -> {
                    Bitmap src = load(c, Tools.s(in, 0));
                    Matrix m = new Matrix();
                    m.postScale(1, -1);
                    Bitmap out = Bitmap.createBitmap(src, 0, 0, src.getWidth(), src.getHeight(), m, true);
                    String r = save(c, in, "-flipv.png", out, Bitmap.CompressFormat.PNG, 100, null);
                    if (out != src) out.recycle();
                    src.recycle();
                    return r;
                }));
        Tools.add(Tools.t("i.gray", "img", "转灰度", "轉灰階", "Grayscale",
                "去掉颜色只留明暗，导出 PNG。", "去掉顏色只留明暗，匯出 PNG。", "Convert to greyscale.",
                new Tool.In[]{imgIn()}, (c, in) -> {
                    Bitmap src = load(c, Tools.s(in, 0));
                    Bitmap out = Bitmap.createBitmap(src.getWidth(), src.getHeight(), Bitmap.Config.ARGB_8888);
                    Canvas cv = new Canvas(out);
                    Paint p = new Paint();
                    ColorMatrix cm = new ColorMatrix();
                    cm.setSaturation(0);
                    p.setColorFilter(new ColorMatrixColorFilter(cm));
                    cv.drawBitmap(src, 0, 0, p);
                    String r = save(c, in, "-gray.png", out, Bitmap.CompressFormat.PNG, 100, null);
                    out.recycle();
                    src.recycle();
                    return r;
                }));
        Tools.add(Tools.t("i.square", "img", "裁成正方形", "裁成正方形", "Crop to square",
                "从中心裁出最大正方形，适合做头像。", "從中央裁出最大正方形，適合做頭像。",
                "Crop the largest centred square, handy for avatars.",
                new Tool.In[]{imgIn()}, (c, in) -> {
                    Bitmap src = load(c, Tools.s(in, 0));
                    int side = Math.min(src.getWidth(), src.getHeight());
                    Bitmap out = Bitmap.createBitmap(src, (src.getWidth() - side) / 2,
                            (src.getHeight() - side) / 2, side, side);
                    String r = save(c, in, "-square.png", out, Bitmap.CompressFormat.PNG, 100, null);
                    if (out != src) out.recycle();
                    src.recycle();
                    return r;
                }));
        Tools.add(Tools.t("i.thumb", "img", "生成缩略图", "產生縮圖", "Make thumbnail",
                "缩到最长边 256 像素，导出 JPG。", "縮到最長邊 256 像素，匯出 JPG。",
                "Shrink so the long edge is 256 px and export JPG.",
                new Tool.In[]{imgIn()}, (c, in) -> {
                    Bitmap src = load(c, Tools.s(in, 0));
                    int w = src.getWidth(), h = src.getHeight();
                    float k = 256f / Math.max(w, h);
                    int nw = Math.max(1, Math.round(w * k)), nh = Math.max(1, Math.round(h * k));
                    Bitmap out = Bitmap.createScaledBitmap(src, nw, nh, true);
                    String r = save(c, in, "-thumb.jpg", out, Bitmap.CompressFormat.JPEG, 80, null);
                    if (out != src) out.recycle();
                    src.recycle();
                    return r;
                }));
    }

    private static void extras() {
        Tools.add(Tools.t("i.info", "img", "图片信息", "圖片資訊", "Image info",
                "显示宽高、像素数和文件字节数。", "顯示寬高、像素數和檔案位元組數。",
                "Width, height, pixel count and file size.",
                new Tool.In[]{imgIn()}, (c, in) -> {
                    byte[] raw = Files.bytes(c, Tools.s(in, 0));
                    BitmapFactory.Options o = new BitmapFactory.Options();
                    o.inJustDecodeBounds = true;
                    BitmapFactory.decodeByteArray(raw, 0, raw.length, o);
                    return Files.name(c, Tools.s(in, 0))
                            + "\n" + o.outWidth + " × " + o.outHeight
                            + "\n" + L.t(c, "像素：", "像素：", "Pixels: ")
                            + String.format(Locale.US, "%,d", (long) o.outWidth * o.outHeight)
                            + "\n" + L.t(c, "文件：", "檔案：", "File: ") + raw.length / 1024 + " KB"
                            + "\n" + L.t(c, "格式：", "格式：", "Format: ") + (o.outMimeType == null ? "?" : o.outMimeType);
                }));
        Tools.add(Tools.t("i.b64", "img", "图片 → Base64", "圖片 → Base64", "Image → Base64",
                "把图片编码成 Base64 文本文件。", "把圖片編碼成 Base64 文字檔。", "Encode the image as Base64 text.",
                new Tool.In[]{imgIn()}, (c, in) -> {
                    byte[] raw = Files.bytes(c, Tools.s(in, 0));
                    String b64 = android.util.Base64.encodeToString(raw, android.util.Base64.NO_WRAP);
                    String nm = Files.base(Files.name(c, Tools.s(in, 0))) + ".base64.txt";
                    String path = Files.save(c, nm, b64.getBytes(Charset.forName("US-ASCII")));
                    return Files.out(path, L.t(c, "Base64 长度：", "Base64 長度：", "Base64 length: ") + b64.length()
                            + "\n" + L.t(c, "可直接贴进 HTML 的 data URI", "可直接貼進 HTML 的 data URI",
                            "Paste into an HTML data URI"));
                }));
        Tools.add(Tools.t("i.unb64", "img", "Base64 → 图片", "Base64 → 圖片", "Base64 → image",
                "把 Base64 文本还原成图片文件。", "把 Base64 文字還原成圖片檔。",
                "Decode Base64 text back into an image file.",
                new Tool.In[]{Tool.In.pick("Base64 文本", "Base64 文字", "Base64 text", "*/*")}, (c, in) -> {
                    String t = Files.text(c, Tools.s(in, 0)).replaceAll("\\s", "");
                    int comma = t.indexOf(',');
                    if (t.startsWith("data:") && comma > 0) t = t.substring(comma + 1);
                    byte[] raw = android.util.Base64.decode(t, android.util.Base64.DEFAULT);
                    String path = Files.save(c, "decoded.png", raw);
                    return Files.out(path, L.t(c, "还原字节数：", "還原位元組數：", "Bytes: ") + raw.length);
                }));
        Tools.add(Tools.t("i.dominant", "img", "取主色", "取主色", "Dominant colour",
                "把图片缩小后统计出现最多的颜色。", "把圖片縮小後統計出現最多的顏色。",
                "Sample the image and report the most common colour.",
                new Tool.In[]{imgIn()}, (c, in) -> {
                    Bitmap src = load(c, Tools.s(in, 0));
                    Bitmap small = Bitmap.createScaledBitmap(src, 32, 32, true);
                    java.util.HashMap<Integer, Integer> cnt = new java.util.HashMap<>();
                    for (int y = 0; y < small.getHeight(); y++) {
                        for (int x = 0; x < small.getWidth(); x++) {
                            int p = small.getPixel(x, y);
                            int q = ((p >> 19) & 0x1F) << 16 | ((p >> 11) & 0x1F) << 8 | ((p >> 3) & 0x1F);
                            Integer v = cnt.get(q);
                            cnt.put(q, v == null ? 1 : v + 1);
                        }
                    }
                    int best = 0, bestN = -1;
                    for (java.util.Map.Entry<Integer, Integer> e : cnt.entrySet()) {
                        if (e.getValue() > bestN) { bestN = e.getValue(); best = e.getKey(); }
                    }
                    int r = ((best >> 16) & 0x1F) * 255 / 31;
                    int g = ((best >> 8) & 0x1F) * 255 / 31;
                    int b = (best & 0x1F) * 255 / 31;
                    String hex = String.format(Locale.US, "#%02X%02X%02X", r, g, b);
                    if (small != src) small.recycle();
                    src.recycle();
                    return L.t(c, "主色：", "主色：", "Dominant: ") + hex
                            + "\nRGB " + r + ", " + g + ", " + b
                            + "\n" + L.t(c, "占比约 ", "占比約 ", "Share ") + (bestN * 100 / 1024) + "%";
                }));
    }
}
