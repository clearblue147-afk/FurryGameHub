package com.clearblue.mcskin;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Rect;
import android.view.MotionEvent;
import android.view.View;

/**
 * 右侧平面绘画区。
 * 画布格子数 = 项目档位（16 档就是 16×16），皮肤数据内部固定 64×64：
 * 低档位一格覆盖 64/档位 个皮肤像素，高档位一格落回最近的那个皮肤像素。
 */
final class EditorView extends View {

    static final int TOOL_BRUSH = 0, TOOL_ERASER = 1, TOOL_BUCKET = 2, TOOL_PICK = 3;
    private static final int SKIN = 64;

    interface Listener {
        void onStrokeStart();
        void onChanged(boolean structure);
        void onPick(int color);
        void onHint(String text);
        default void onTwoFingerUndo() {}
        default void onViewZoom(float zoom, float rot) {}
    }

    private Skin skin;
    private Listener listener;
    private int tool = TOOL_BRUSH;
    private int color = 0xFFD97742;
    private int brush = 1;
    private boolean mirror;
    private boolean slim;
    private boolean showGrid = true;
    private boolean showChecker = true;
    private int layerFilter = -1;      // -1 两层都可涂；0 只涂第1层；1 只涂第2层
    private boolean lockHinted = false;
    private int grid = Skin.BASE;      // 画布格子数 = 皮肤像素边长（等于项目档位）：16 / 32 / 60 / 64 / 128 / 256 / 512 / 1024
    private int canvasDp = 256;

    private Bitmap bmp;
    private float cell = 1f;
    private final Paint pxPaint = new Paint();
    private final Paint fill = new Paint();
    private final Rect dst = new Rect();

    private final Matrix mat = new Matrix();
    private final Matrix inv = new Matrix();
    private float zoom = 1f;
    private float rot = 0f;

    private int mode = 0;
    private int lastCx = -1, lastCy = -1;
    private boolean strokeStarted;

    private float twoStartX, twoStartY, twoStartDist, twoStartAngle;
    private long twoStartTime, lastTapTime;
    private float lastMidX = -1, lastMidY = -1, lastDist = -1, lastAngle = 0;

    EditorView(Context c) {
        super(c);
        pxPaint.setFilterBitmap(false);
        pxPaint.setAntiAlias(false);
        fill.setStyle(Paint.Style.FILL);
        fill.setAntiAlias(false);
        setLayerType(LAYER_TYPE_SOFTWARE, null);
    }

    void bind(Skin s, Listener l) {
        skin = s;
        listener = l;
        grid = s == null ? Skin.BASE : s.size;
        refresh();
    }

    void setSkin(Skin s) {
        skin = s;
        grid = s == null ? Skin.BASE : s.size;
        refresh();
    }

    /** 档位同时决定画布格子数：16 档画布就是 16×16。 */
    /** 画布格子数由皮肤像素边长决定，档位改了就重排。 */
    void setGridSize(int n) {
        int g = skin == null ? Skin.BASE : skin.size;
        if (grid == g) { invalidate(); return; }
        grid = g;
        refresh();
    }

    int gridSize() { return grid; }

    void refresh() {
        if (bmp != null) bmp.recycle();
        bmp = skin == null ? null : buildBitmap();
        invalidate();
    }

    /** 按画布格子生成预览图：每格取它覆盖的皮肤像素中心；未涂的格子画灰白格，导出不带这些格子。 */
    private Bitmap buildBitmap() {
        int n = skin.size;
        int[] outPx = skin.px;
        int[] copy = new int[n * n];
        java.util.List<Model.Region> regs = Model.regions(slim);
        for (int cy = 0; cy < n; cy++) {
            int ly = logical(cy, n);
            for (int cx = 0; cx < n; cx++) {
                int lx = logical(cx, n);
                int c = outPx[cy * n + cx];
                if ((c >>> 24) >= 8) {
                    copy[cy * n + cx] = c;
                } else if (showChecker && inRegion(regs, lx, ly)) {
                    copy[cy * n + cx] = ((cx + cy) & 1) == 0 ? 0xFF9C9C9C : 0xFFD4D4D4;
                } else {
                    copy[cy * n + cx] = 0;
                }
            }
        }
        int[] outPxCopy = copy;
        Bitmap b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
        b.setPixels(outPxCopy, 0, n, 0, 0, n, n);
        return b;
    }

    /** 画布格子 → 64 逻辑坐标（取格子中心），用于判断落在哪个部位。 */
    private int logical(int cellIndex) { return logical(cellIndex, grid); }

    private int logical(int cellIndex, int n) {
        int v = (int) Math.floor((cellIndex + 0.5f) * Skin.BASE / n);
        return Math.max(0, Math.min(Skin.BASE - 1, v));
    }

    /** 64 逻辑坐标 → 画布格子。 */
    private int cellOf(int logical, int n) {
        int v = (int) Math.floor(logical * (double) n / Skin.BASE);
        return Math.max(0, Math.min(n - 1, v));
    }

    private boolean inRegion(java.util.List<Model.Region> regs, int x, int y) {
        for (int i = 0; i < regs.size(); i++) {
            Model.Region r = regs.get(i);
            if (x >= r.rect.left && x < r.rect.right && y >= r.rect.top && y < r.rect.bottom) return true;
        }
        return false;
    }

    void setTool(int t) { tool = t; invalidate(); }

    int tool() { return tool; }

    void setColor(int c) { color = c; }

    void setBrush(int b) { brush = Math.max(1, Math.min(16, b)); invalidate(); }

    int brush() { return brush; }

    void setMirror(boolean m) { mirror = m; }

    void setSlim(boolean s) { slim = s; refresh(); }

    void setGrid(boolean g) { showGrid = g; invalidate(); }

    void setChecker(boolean on) { showChecker = on; refresh(); }

    boolean checker() { return showChecker; }

    void setLayerFilter(int l) {
        layerFilter = l;
        lockHinted = false;
        invalidate();
    }

    int layerFilter() { return layerFilter; }

    private boolean allowed(int x, int y) {
        if (layerFilter < 0) return true;
        Model.Region r = regionAt(x, y);
        return r != null && r.layer == layerFilter;
    }

    void setCanvasDp(int dp) { canvasDp = dp; invalidate(); }

    void resetView() {
        mat.reset();
        zoom = 1f;
        rot = 0f;
        invalidate();
        if (listener != null) listener.onViewZoom(zoom, rot);
    }

    void layout() {
        int want = Ui.dp(getContext(), canvasDp);
        int room = Math.min(getWidth(), getHeight()) - Ui.dp(getContext(), 14);
        int floor = Ui.dp(getContext(), 56);
        int side = Math.min(want, room);
        if (side < floor) side = Math.min(floor, room);
        if (side <= 0) return;
        // 档位比可用像素还大时不再要求整数格，直接按比例铺满
        int px = side >= grid ? side - (side % grid) : side;
        if (px <= 0) px = side;
        int left = (getWidth() - px) / 2, top = (getHeight() - px) / 2;
        dst.set(left, top, left + px, top + px);
        cell = dst.width() / (float) grid;
    }

    @Override protected void onDraw(Canvas canvas) {
        canvas.drawColor(Palette.BG);
        if (skin == null) return;
        layout();
        if (dst.width() == 0) return;

        float[] v = new float[9];
        mat.getValues(v);
        zoom = (float) Math.hypot(v[0], v[3]);
        if (zoom <= 0.01f) zoom = 0.01f;
        float hair = Math.max(0.6f, 1f / zoom);

        canvas.save();
        canvas.concat(mat);

        fill.setColor(Palette.STAGE);
        canvas.drawRect(dst, fill);
        if (bmp != null) canvas.drawBitmap(bmp, null, dst, pxPaint);

        if (cell >= 3) drawCells(canvas, hair);
        if (layerFilter >= 0) drawVeil(canvas, hair);
        if (showGrid) drawRegions(canvas, hair);
        drawFrame(canvas, hair);

        canvas.restore();
    }

    private void drawCells(Canvas canvas, float hair) {
        Paint p = new Paint();
        p.setAntiAlias(false);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x1CF2E9DC);
        for (int i = 1; i < grid; i++) {
            float x = dst.left + i * cell;
            canvas.drawRect(x, dst.top, x + hair, dst.bottom, p);
            float y = dst.top + i * cell;
            canvas.drawRect(dst.left, y, dst.right, y + hair, p);
        }
    }

    private float px(float v) { return dst.left + v * dst.width() / (float) SKIN; }

    private float py(float v) { return dst.top + v * dst.height() / (float) SKIN; }

    /** 不在当前层的区域盖一层暗色，明确哪里涂不了。 */
    private void drawVeil(Canvas canvas, float hair) {
        Paint v = new Paint();
        v.setAntiAlias(false);
        v.setColor(0x8C121010);
        for (Model.Region r : Model.regions(slim)) {
            if (r.layer == layerFilter) continue;
            canvas.drawRect(px(r.rect.left), py(r.rect.top), px(r.rect.right), py(r.rect.bottom), v);
        }
    }

    private void drawRegions(Canvas canvas, float hair) {
        java.util.List<Model.Region> regs = Model.regions(slim);
        Paint line = new Paint();
        line.setAntiAlias(false);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(hair);
        for (Model.Region r : regs) {
            line.setColor(r.layer == Model.LAYER_BASE ? 0x55E9C46A : 0x66D97742);
            canvas.drawRect(px(r.rect.left) + hair / 2, py(r.rect.top) + hair / 2,
                    px(r.rect.right) - hair / 2, py(r.rect.bottom) - hair / 2, line);
        }
        Paint div = new Paint();
        div.setAntiAlias(false);
        div.setColor(0x99F2E9DC);
        float h = Math.max(hair, Math.min(cell, 3));
        canvas.drawRect(dst.left, py(32), dst.right, py(32) + h, div);

        if (dst.width() >= Ui.dp(getContext(), 120)) drawLabels(canvas);
    }

    private void drawLabels(Canvas canvas) {
        float size = Math.min(cell * 1.25f, Ui.dp(getContext(), 8.5f));
        if (size < 4f) return;
        Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
        t.setTextSize(size);
        t.setFakeBoldText(true);
        for (Model.Region r : Model.regions(slim)) {
            float w = r.rect.width() * dst.width() / (float) SKIN;
            float h = r.rect.height() * dst.height() / (float) SKIN;
            String txt = r.part.label(getContext())
                    + "·" + Model.faceName(getContext(), r.face)
                    + (r.layer == Model.LAYER_OVERLAY ? "②" : "");
            if (t.measureText(txt) > w - 1 || size > h) {
                txt = Model.shortPart(getContext(), r.part)
                        + (r.layer == Model.LAYER_OVERLAY ? "②" : "");
                if (t.measureText(txt) > w - 1) continue;
            }
            t.setColor(r.layer == Model.LAYER_OVERLAY ? 0xEED97742 : 0xEEE9C46A);
            if (layerFilter >= 0) t.setAlpha(r.layer == layerFilter ? 0xEE : 0x66);
            canvas.drawText(txt, px(r.rect.left) + 1, py(r.rect.top) + size + 0.5f, t);
        }
    }

    private void drawFrame(Canvas canvas, float hair) {
        Paint p = new Paint();
        p.setAntiAlias(false);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(hair);
        p.setColor(0xFFE9C46A);
        canvas.drawRect(dst.left - hair / 2, dst.top - hair / 2,
                dst.right + hair / 2, dst.bottom + hair / 2, p);
    }

    // ===================== 手势 =====================

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (skin == null) return false;
        if (e.getPointerCount() >= 2) return onTwoFinger(e);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                mode = 1;
                strokeStarted = false;
                lastCx = -1;
                lastCy = -1;
                applyPoint(e.getX(), e.getY());
                return true;
            case MotionEvent.ACTION_MOVE:
                if (mode == 1) applyPoint(e.getX(), e.getY());
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                mode = 0;
                strokeStarted = false;
                lastCx = -1;
                lastCy = -1;
                return true;
        }
        return true;
    }

    private boolean onTwoFinger(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_POINTER_DOWN:
                mode = 2;
                strokeStarted = false;
                lastCx = -1;
                lastCy = -1;
                lastMidX = -1;
                twoStartX = midX(e);
                twoStartY = midY(e);
                twoStartDist = dist(e);
                twoStartAngle = angle(e);
                twoStartTime = System.currentTimeMillis();
                return true;
            case MotionEvent.ACTION_MOVE:
                if (mode != 2) return true;
                applyTransform(e);
                return true;
            case MotionEvent.ACTION_POINTER_UP: {
                if (mode != 2) return true;
                applyTransform(e);
                long dt = System.currentTimeMillis() - twoStartTime;
                float moved = (float) Math.hypot(midX(e) - twoStartX, midY(e) - twoStartY);
                float scaleChange = dist(e) / (twoStartDist <= 0 ? 1f : twoStartDist);
                boolean tap = dt < 260 && moved < Ui.dp(getContext(), 14)
                        && Math.abs(angle(e) - twoStartAngle) < 8f
                        && scaleChange > 0.9f && scaleChange < 1.1f;
                if (tap) {
                    long now = System.currentTimeMillis();
                    if (lastTapTime > 0 && now - lastTapTime < 600) {
                        lastTapTime = 0;
                        if (listener != null) listener.onTwoFingerUndo();
                    } else {
                        lastTapTime = now;
                    }
                } else {
                    lastTapTime = 0;
                }
                lastMidX = -1;
                mode = 0;
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                mode = 0;
                lastMidX = -1;
                return true;
        }
        return true;
    }

    private float midX(MotionEvent e) { return (e.getX(0) + e.getX(1)) / 2f; }

    private float midY(MotionEvent e) { return (e.getY(0) + e.getY(1)) / 2f; }

    private float dist(MotionEvent e) {
        return (float) Math.hypot(e.getX(0) - e.getX(1), e.getY(0) - e.getY(1));
    }

    private float angle(MotionEvent e) {
        return (float) Math.toDegrees(Math.atan2(e.getY(0) - e.getY(1), e.getX(0) - e.getX(1)));
    }

    private void applyTransform(MotionEvent e) {
        float mx = midX(e), my = midY(e), d = dist(e), ang = angle(e);
        if (lastMidX < 0) {
            lastMidX = mx;
            lastMidY = my;
            lastDist = d;
            lastAngle = ang;
            return;
        }
        if (lastDist > 0 && d > 0) {
            float k = d / lastDist;
            if (k > 1.02f || k < 0.98f) {
                float cur = zoom * k;
                if (cur >= 0.35f && cur <= 12f) mat.postScale(k, k, mx, my);
            }
        }
        float da = ang - lastAngle;
        if (da > 180) da -= 360;
        if (da < -180) da += 360;
        if (da > 2f || da < -2f) mat.postRotate(da, mx, my);
        mat.postTranslate(mx - lastMidX, my - lastMidY);
        lastMidX = mx;
        lastMidY = my;
        lastDist = d;
        lastAngle = ang;
        invalidate();
        if (listener != null) listener.onViewZoom(zoom, rot);
    }

    private void applyPoint(float x, float y) {
        layout();
        if (dst.width() == 0) return;
        mat.invert(inv);
        float[] pt = {x, y};
        inv.mapPoints(pt);
        apply(pt[0], pt[1]);
    }

    private void apply(float x, float y) {
        if (!dst.contains((int) x, (int) y)) return;
        int cx = (int) Math.floor((x - dst.left) * grid / dst.width());
        int cy = (int) Math.floor((y - dst.top) * grid / dst.height());
        cx = Math.max(0, Math.min(grid - 1, cx));
        cy = Math.max(0, Math.min(grid - 1, cy));
        if (cx == lastCx && cy == lastCy) return;

        int lx = logical(cx, grid), ly = logical(cy, grid);

        if (tool == TOOL_PICK) {
            int c = skin.pget(cx, cy);
            if (listener != null) listener.onPick(c);
            hintAt(lx, ly);
            lastCx = cx; lastCy = cy;
            return;
        }

        if (!allowed(lx, ly)) {
            lastCx = cx;
            lastCy = cy;
            if (!lockHinted && listener != null) {
                lockHinted = true;
                listener.onHint(layerFilter == 0
                        ? Tr.s(getContext(), "当前只涂第 1 层；这块在第 2 层或空白区，涂不进去", "目前只塗第 1 層；這塊在第 2 層或空白區，塗不進去", "Only layer 1 is unlocked; this spot belongs to layer 2 or empty space")
                        : Tr.s(getContext(), "当前只涂第 2 层；这块在第 1 层或空白区，涂不进去", "目前只塗第 2 層；這塊在第 1 層或空白區，塗不進去", "Only layer 2 is unlocked; this spot belongs to layer 1 or empty space"));
            }
            return;
        }
        lockHinted = false;

        if (!strokeStarted) {
            strokeStarted = true;
            if (listener != null) listener.onStrokeStart();
        }

        if (tool == TOOL_BUCKET) {
            fillCells(cx, cy, color);
            lastCx = cx; lastCy = cy;
            if (listener != null) listener.onChanged(true);
            refresh();
            return;
        }

        int c = tool == TOOL_ERASER ? 0 : color;
        int half = brush / 2;
        for (int j = -half; j < brush - half; j++)
            for (int i = -half; i < brush - half; i++) paintCell(cx + i, cy + j, c);

        if (lastCx >= 0) {
            int dx = cx - lastCx, dy = cy - lastCy;
            int steps = Math.max(Math.abs(dx), Math.abs(dy));
            for (int s = 1; s < steps; s++) {
                int ix = lastCx + dx * s / steps, iy = lastCy + dy * s / steps;
                for (int j = -half; j < brush - half; j++)
                    for (int i = -half; i < brush - half; i++) paintCell(ix + i, iy + j, c);
            }
        }
        lastCx = cx; lastCy = cy;
        hintAt(lx, ly);
        refresh();
        if (listener != null) listener.onChanged(false);
    }

    /** 涂一格：低档位整块皮肤像素一起改，高档位只命中覆盖的那一个像素。 */
    private void paintCell(int cx, int cy, int c) {
        if (cx < 0 || cy < 0 || cx >= grid || cy >= grid) return;
        plot(cx, cy, c);
    }

    /** 油漆桶：在画布格子空间漫水，同色且同层才扩散。 */
    private void fillCells(int sx, int sy, int color) {
        int target = cellColor(sx, sy);
        if (target == color) return;
        boolean[] seen = new boolean[grid * grid];
        int[] stack = new int[grid * grid];
        int sp = 0;
        stack[sp++] = sy * grid + sx;
        seen[sy * grid + sx] = true;
        while (sp > 0) {
            int idx = stack[--sp];
            int x = idx % grid, y = idx / grid;
            if (cellColor(x, y) != target) continue;
            if (!allowed(logical(x, grid), logical(y, grid))) continue;
            paintCell(x, y, color);
            int[] dx = {1, -1, 0, 0};
            int[] dy = {0, 0, 1, -1};
            for (int k = 0; k < 4; k++) {
                int nx = x + dx[k], ny = y + dy[k];
                if (nx < 0 || ny < 0 || nx >= grid || ny >= grid) continue;
                int ni = ny * grid + nx;
                if (seen[ni]) continue;
                seen[ni] = true;
                if (cellColor(nx, ny) == target) stack[sp++] = ni;
            }
        }
    }

    private int cellColor(int cx, int cy) {
        return skin.pget(cx, cy);
    }

    /** 涂一个画布格子；开启对称时同时涂到镜像位置。 */
    private void plot(int cx, int cy, int c) {
        int lx = logical(cx, grid), ly = logical(cy, grid);
        if (!allowed(lx, ly)) return;
        skin.pset(cx, cy, c);
        if (!mirror) return;
        Model.Region r = regionAt(lx, ly);
        if (r == null) return;
        int mcell = cellOf(mirrorX(r, lx), grid);
        skin.pset(mcell, cy, c);
    }

    private Model.Region regionAt(int x, int y) {
        for (Model.Region r : Model.regions(slim)) {
            if (r.rect.contains(x, y)) return r;
        }
        return null;
    }

    private int mirrorX(Model.Region reg, int x) {
        Model.Part part = reg.part;
        int bw = 2 * (part.width(slim) + part.d);
        int bx = part.originX(reg.layer);
        int rel = x - bx;
        if (rel < 0 || rel >= bw) return x;
        return bx + (bw - 1 - rel);
    }

    private void hintAt(int x, int y) {
        if (listener == null) return;
        for (Model.Region r : Model.regions(slim)) {
            if (r.rect.contains(x, y)) {
                String layer = r.layer == Model.LAYER_BASE
                        ? Tr.s(getContext(), "第 1 层", "第 1 層", "Layer 1")
                        : Tr.s(getContext(), "第 2 层", "第 2 層", "Layer 2");
                listener.onHint(r.part.label(getContext()) + " · " + Model.faceName(getContext(), r.face) + " · " + layer);
                return;
            }
        }
        listener.onHint("");
    }
}
