package com.clearblue.svgstudio;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** 项目落盘：每个项目一个 JSON + 一张 PNG 底图，原子写入，崩溃后仍可恢复。 */
public final class ProjectStore {
    private static final String PREFS = "svg_prefs";

    /** 示例项目的矢量代码：三层路径，1800×1800 画布，导入后可直接在矢量模式里改点。 */
    private static final String DEMO_CODE =
            "<!-- vector-shape:start -->\n"
            + "<g id=\"vector-layer-1\" data-vector-layer=\"1\">\n"
            + "<path d=\"M 1042.0 218.4 L 1138.0 355.6 L 1133.5 629.3 L 1133.5 629.3 L 1753.2 629.3 L 1798.2 690.0 Q 1794.8 1148.3 1797.1 1301.6 Q 1780.0 1369.3 1742.0 1379.8 L 279.1 432.3 L 405.2 216.3 L 405.2 216.3 L 1042.0 218.4 Z\" fill=\"#000000\"/>\n"
            + "</g>\n"
            + "<g id=\"vector-layer-2\" data-vector-layer=\"2\">\n"
            + "<path d=\"M 1753.2 356.3 L 1750.9 1267.8 L 642.5 1265.5 L 608.8 358.6 L 608.8 358.6 L 1753.2 356.3 Z\" fill=\"#FFFFFF\"/>\n"
            + "</g>\n"
            + "<g id=\"vector-layer-3\" data-vector-layer=\"3\">\n"
            + "<path d=\"M 394.3 236.4 L 277.7 426.2 Q 265.2 580.0 275.6 1282.6 Q 327.6 1387.1 395.8 1402.7 Q 1305.1 1507.6 1665.4 1547.7 Q 1721.0 1539.0 1726.7 1473.5 L 1713.0 864.3 L 1624.5 734.2 L 1143.7 664.7 L 1142.8 525.9 L 1004.0 326.3 L 406.9 236.0 L 394.3 236.4 Z\" fill=\"#101816\"/>\n"
            + "</g>\n"
            + "<!-- vector-shape:end -->";
    private static final String KEY_LAST = "last_project";
    private static final String KEY_TUTORIAL = "tutorial_seen";
    private static final String DRAFT_PREFIX = "draft_";
    private static final String DRAFT_VECTOR_PREFIX = "draft_vector_";

    private final Context c;
    private final File dir;

    public ProjectStore(Context c) {
        this.c = c.getApplicationContext();
        this.dir = new File(this.c.getFilesDir(), "projects");
        if (!dir.exists()) dir.mkdirs();
    }

    private SharedPreferences prefs() {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public File projectDir() {
        return dir;
    }

    public String lastId() {
        return prefs().getString(KEY_LAST, "");
    }

    public void setLast(String id) {
        prefs().edit().putString(KEY_LAST, id).apply();
    }

    public boolean tutorialSeen() {
        return prefs().getBoolean(KEY_TUTORIAL, false);
    }

    public void setTutorialSeen(boolean seen) {
        prefs().edit().putBoolean(KEY_TUTORIAL, seen).apply();
    }

    public List<Project> all() {
        List<Project> list = new ArrayList<>();
        File[] files = dir.listFiles();
        if (files != null) {
            for (File f : files) {
                if (!f.getName().endsWith(".json")) continue;
                Project p = read(f);
                if (p != null) list.add(p);
            }
        }
        Collections.sort(list, new Comparator<Project>() {
            @Override public int compare(Project a, Project b) {
                if (a.sample && !b.sample) return -1;
                if (!a.sample && b.sample) return 1;
                return Long.compare(b.updated, a.updated);
            }
        });
        return list;
    }

    public Project load(String id) {
        if (id == null || id.length() == 0) return null;
        File f = json(id);
        Project p = read(f);
        if (p == null) return null;
        String draft = prefs().getString(DRAFT_PREFIX + p.id, null);
        if (draft != null) p.code = draft;
        String vectorDraft = prefs().getString(DRAFT_VECTOR_PREFIX + p.id, null);
        if (vectorDraft != null) p.vector = vectorDraft;
        return p;
    }

    public Project loadLastOrCreate() {
        Project p = load(lastId());
        if (p != null) return p;
        List<Project> all = all();
        if (!all.isEmpty()) {
            p = all.get(0);
            setLast(p.id);
            return p;
        }
        return createSample();
    }

    public Project createSample() {
        Project p = new Project(newId(), L10n.t(c, "示例项目", "範例專案", "Sample project"), 1800, 1800);
        p.sample = true;
        File img = new File(dir, p.id + ".png");
        Bitmap art = SampleArt.make();
        Bitmap bmp = Bitmap.createScaledBitmap(art, 1800, 1800, true);
        if (bmp != art) art.recycle();
        ImageUtil.savePng(c, bmp, img);
        bmp.recycle();
        p.imagePath = img.getAbsolutePath();
        p.code = sampleCode(p.width, p.height, "");
        save(p);
        setLast(p.id);
        return p;
    }

    /**
     * 老版本示例项目升级：仍是示例、且代码里没有新三层矢量块时，
     * 换成新的 1800 画布示例；用户自己的项目不受影响。
     */
    public void upgradeSampleIfNeeded() {
        List<Project> all = all();
        for (Project p : all) {
            if (!p.sample || p.code == null || p.code.contains("vector-layer-3")) continue;
            File img = new File(dir, p.id + ".png");
            Bitmap art = SampleArt.make();
            Bitmap bmp = Bitmap.createScaledBitmap(art, 1800, 1800, true);
            if (bmp != art) art.recycle();
            ImageUtil.savePng(c, bmp, img);
            bmp.recycle();
            p.width = 1800;
            p.height = 1800;
            p.imagePath = img.getAbsolutePath();
            p.code = sampleCode(p.width, p.height, "");
            p.vector = "";
            save(p);
        }
    }

    /** 新导入的项目给一份能直接看懂的起步代码，不要求用户从空白开始。 */
    public Project createImported(String name, Bitmap bmp, String sourceName) {
        Project p = new Project(newId(), name, bmp.getWidth(), bmp.getHeight());
        File img = new File(dir, p.id + ".png");
        if (!ImageUtil.savePng(c, bmp, img)) return null;
        p.imagePath = img.getAbsolutePath();
        p.code = starterCode(p.width, p.height, L10n.t(c,
                "底层是你的图片，下面这段是盖在上面的 SVG",
                "底層是你的圖片，下面這段是蓋在上面的 SVG",
                "Your image is the base; this SVG sits on top"));
        save(p);
        setLast(p.id);
        return p;
    }

    /** 导入 SVG 或纯矢量绘制时使用：创建透明底图，画布尺寸按 SVG 的 viewBox 推导。 */
    public Project createBlank(String name, int width, int height) {
        int max = 2200;
        int w = Math.max(1, width);
        int h = Math.max(1, height);
        if (Math.max(w, h) > max) {
            float s = max / (float) Math.max(w, h);
            w = Math.max(1, Math.round(w * s));
            h = Math.max(1, Math.round(h * s));
        }
        Project p = new Project(newId(), name, w, h);
        File img = new File(dir, p.id + ".png");
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        bmp.eraseColor(android.graphics.Color.TRANSPARENT);
        if (!ImageUtil.savePng(c, bmp, img)) {
            bmp.recycle();
            return null;
        }
        bmp.recycle();
        p.imagePath = img.getAbsolutePath();
        p.code = "";
        save(p);
        setLast(p.id);
        return p;
    }

    public void save(Project p) {
        if (p == null) return;
        p.updated = System.currentTimeMillis();
        JSONObject o = new JSONObject();
        try {
            o.put("id", p.id);
            o.put("name", p.name);
            o.put("imagePath", p.imagePath == null ? "" : p.imagePath);
            o.put("code", p.code == null ? "" : p.code);
            o.put("vector", p.vector == null ? "" : p.vector);
            o.put("width", p.width);
            o.put("height", p.height);
            o.put("created", p.created);
            o.put("updated", p.updated);
            o.put("sample", p.sample);
            writeAtomic(json(p.id), o.toString());
            prefs().edit().remove(DRAFT_PREFIX + p.id)
                    .remove(DRAFT_VECTOR_PREFIX + p.id).apply();
        } catch (Throwable ignored) {}
    }

    /** 每次输入都留一份极轻的草稿，文件写入失败或进程被杀也不会丢整段代码。 */
    public void saveDraft(Project p, String code) {
        if (p == null) return;
        prefs().edit().putString(DRAFT_PREFIX + p.id, code == null ? "" : code).apply();
    }

    public void saveDraftVector(Project p, String vector) {
        if (p == null) return;
        prefs().edit().putString(DRAFT_VECTOR_PREFIX + p.id, vector == null ? "" : vector).apply();
    }

    public void delete(Project p) {
        if (p == null) return;
        json(p.id).delete();
        if (p.imagePath != null) new File(p.imagePath).delete();
        prefs().edit().remove(DRAFT_PREFIX + p.id)
                .remove(DRAFT_VECTOR_PREFIX + p.id).apply();
    }

    public void rename(Project p, String name) {
        if (p == null) return;
        p.name = name;
        save(p);
    }

    private String newId() {
        return System.currentTimeMillis() + "_" + UUID.randomUUID().toString().substring(0, 6);
    }

    private File json(String id) {
        return new File(dir, id + ".json");
    }

    private Project read(File f) {
        if (!f.isFile()) return null;
        try (BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(f), "UTF-8"))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) sb.append(line).append('\n');
            JSONObject o = new JSONObject(sb.toString());
            Project p = new Project();
            p.id = o.optString("id", f.getName().replace(".json", ""));
            p.name = o.optString("name", L10n.t(c, "未命名", "未命名", "Untitled"));
            p.imagePath = o.optString("imagePath", "");
            p.code = o.optString("code", "");
            p.vector = o.optString("vector", "");
            p.width = Math.max(1, o.optInt("width", 1000));
            p.height = Math.max(1, o.optInt("height", 1000));
            p.created = o.optLong("created", f.lastModified());
            p.updated = o.optLong("updated", f.lastModified());
            p.sample = o.optBoolean("sample", false);
            return p;
        } catch (Throwable t) {
            return null;
        }
    }

    private void writeAtomic(File out, String text) {
        try {
            File tmp = new File(out.getAbsolutePath() + ".tmp");
            try (OutputStreamWriter w = new OutputStreamWriter(new FileOutputStream(tmp), "UTF-8")) {
                w.write(text);
                w.flush();
            }
            if (out.exists() && !out.delete()) return;
            tmp.renameTo(out);
        } catch (Throwable ignored) {}
    }

    public String sampleCode(int w, int h, String comment) {
        return DEMO_CODE;
    }

    public String starterCode(int w, int h, String comment) {
        // 导入图片后先保持原图原色，不叠任何半透明示例图形；代码区只留说明注释。
        return "<!-- " + comment + " -->\n"
                + "<!-- " + L10n.t(c, "在这里写要叠在图片上的 SVG；预览始终显示原图颜色",
                "在這裡寫要疊在圖片上的 SVG；預覽始終顯示原圖顏色",
                "Write SVG here to overlay the image; the preview keeps the original colors") + " -->";
    }
}
