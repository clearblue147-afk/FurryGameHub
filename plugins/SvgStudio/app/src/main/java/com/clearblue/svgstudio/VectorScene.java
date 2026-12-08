package com.clearblue.svgstudio;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 矢量图层集合：每个图层一个 VectorShape，可随时切回上一图层继续编辑。 */
public final class VectorScene {
    public final List<VectorShape> layers = new ArrayList<VectorShape>();
    public int active = 0;

    public VectorScene() {}

    public void ensure() {
        if (layers.isEmpty()) layers.add(new VectorShape());
        if (active < 0) active = 0;
        if (active >= layers.size()) active = layers.size() - 1;
    }

    public VectorShape current() {
        ensure();
        return layers.get(active);
    }

    public VectorShape addLayer() {
        VectorShape s = new VectorShape();
        layers.add(s);
        active = layers.size() - 1;
        return s;
    }

    /** 删除当前图层；只剩一层时改为清空该层，返回 true 表示真的删掉了一层。 */
    public boolean removeActive() {
        ensure();
        if (layers.size() > 1) {
            layers.remove(active);
            if (active >= layers.size()) active = layers.size() - 1;
            return true;
        }
        layers.get(0).clear();
        active = 0;
        return false;
    }

    public VectorShape previous() {
        if (layers.isEmpty()) return current();
        active = (active - 1 + layers.size()) % layers.size();
        return current();
    }

    public VectorShape next() {
        if (layers.isEmpty()) return current();
        active = (active + 1) % layers.size();
        return current();
    }

    /** 把某一层移动到目标索引，并让它成为当前层。 */
    public boolean moveLayer(int from, int to) {
        ensure();
        if (from < 0 || from >= layers.size() || to < 0 || to >= layers.size() || from == to) return false;
        VectorShape s = layers.remove(from);
        layers.add(to, s);
        active = to;
        return true;
    }

    public String toJson() {
        try {
            JSONObject root = new JSONObject();
            JSONArray arr = new JSONArray();
            for (VectorShape s : layers) {
                arr.put(new JSONObject(s.toJson()));
            }
            root.put("layers", arr);
            root.put("active", active);
            return root.toString();
        } catch (Throwable t) {
            return "";
        }
    }

    public static VectorScene fromJson(String json) {
        VectorScene scene = new VectorScene();
        if (json == null || json.length() == 0) {
            scene.ensure();
            return scene;
        }
        try {
            JSONObject root = new JSONObject(json);
            JSONArray arr = root.optJSONArray("layers");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o != null) scene.layers.add(VectorShape.fromJson(o.toString()));
                }
                scene.active = root.optInt("active", 0);
            } else {
                // 兼容 1.3.0004 之前只保存单个 VectorShape 的项目。
                VectorShape old = VectorShape.fromJson(json);
                if (!old.isEmpty()) scene.layers.add(old);
            }
        } catch (Throwable ignored) {}
        scene.ensure();
        return scene;
    }
}
