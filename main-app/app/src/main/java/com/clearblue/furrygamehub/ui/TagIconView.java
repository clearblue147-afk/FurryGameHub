package com.clearblue.furrygamehub.ui;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

/**
 * 标签图标：不是简单 emoji，也不是随便拿一个符号凑数。
 * 每个一级/二级/三级标签按语义落到一套自绘图形：审核勾、提醒三角、盾牌、爪印、手柄、
 * 书本、拼图、聊天气泡、屏幕、手机、地球、心形、星形、链接、吊牌。图形用统一圆角底和双色渐变托住，
 * 保证在深色/浅色主题下都能看清轮廓。
 */
public class TagIconView extends View {
    private String key = "";
    private int colorA = 0xFF16B98C;
    private int colorB = 0xFF0D8A68;
    private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shadow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();

    public TagIconView(Context c) {
        super(c);
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        shadow.setColor(0x33000000);
        ink.setColor(Color.WHITE);
        ink.setStyle(Paint.Style.FILL);
        bg.setStyle(Paint.Style.FILL);
    }

    public void setTag(String key) {
        this.key = key == null ? "" : key;
        pickColors();
        invalidate();
    }

    private void pickColors() {
        if (key.startsWith("audit-reviewed")) { colorA = 0xFF27C08D; colorB = 0xFF087A5B; }
        else if (key.startsWith("audit-pending")) { colorA = 0xFFF4B860; colorB = 0xFFC56A16; }
        else if (key.startsWith("adult")) { colorA = 0xFFFF7A7A; colorB = 0xFFB62D45; }
        else if (key.equals("all-ages")) { colorA = 0xFF54D6B4; colorB = 0xFF12816A; }
        else if (key.equals("furry")) { colorA = 0xFFFF9BC4; colorB = 0xFFB33C78; }
        else if (key.equals("nonfurry")) { colorA = 0xFF8FB8FF; colorB = 0xFF3B5FA8; }
        else if (key.startsWith("platform-")) { colorA = 0xFF7BC8FF; colorB = 0xFF2B5EA8; }
        else if (key.startsWith("species-")) { colorA = 0xFFFFBE7A; colorB = 0xFFB45A24; }
        else if (key.startsWith("tone-")) { colorA = 0xFFC79BFF; colorB = 0xFF6940A8; }
        else if (key.startsWith("feature-")) { colorA = 0xFF7FE3D4; colorB = 0xFF167F73; }
        else if (key.startsWith("source-")) { colorA = 0xFFA6B4FF; colorB = 0xFF4451A8; }
        else { colorA = 0xFF72D7B7; colorB = 0xFF146B58; }
    }

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        float w = getWidth(), h = getHeight();
        float pad = w * 0.10f;
        rect.set(pad, pad + h * 0.035f, w - pad, h - pad + h * 0.035f);
        rect.set(pad, pad, w - pad, h - pad);
        bg.setColor(colorA);
        c.drawRoundRect(rect, w * 0.10f, w * 0.10f, bg);
        ink.setStrokeWidth(w * 0.055f);
        drawGlyph(c, w, h, pad);
    }

    private void drawGlyph(Canvas c, float w, float h, float pad) {
        float cx = w / 2f, cy = h / 2f, r = (w - pad * 2) * 0.34f;
        String k = key;
        if (k.startsWith("audit-reviewed")) {
            drawCheck(c, cx, cy, r);
        } else if (k.startsWith("audit-pending")) {
            drawClock(c, cx, cy, r);
        } else if (k.startsWith("adult")) {
            drawWarn(c, cx, cy, r);
        } else if (k.equals("all-ages")) {
            drawShield(c, cx, cy, r);
        } else if (k.equals("furry") || k.startsWith("species-")) {
            drawPaw(c, cx, cy, r);
        } else if (k.equals("nonfurry")) {
            drawGlobe(c, cx, cy, r);
        } else if (k.startsWith("platform-")) {
            if (k.contains("android") || k.contains("ios") || k.contains("harmony")) drawPhone(c, cx, cy, r);
            else drawMonitor(c, cx, cy, r);
        } else if (k.startsWith("tone-")) {
            drawHeart(c, cx, cy, r);
        } else if (k.startsWith("feature-")) {
            drawStar(c, cx, cy, r);
        } else if (k.startsWith("source-")) {
            drawLink(c, cx, cy, r);
        } else if (k.equals("game") || k.equals("action") || k.equals("rpg") || k.equals("sim") || k.equals("strategy")) {
            drawPad(c, cx, cy, r);
        } else if (k.equals("vn") || k.equals("romance") || k.equals("community")) {
            drawChat(c, cx, cy, r);
        } else if (k.equals("puzzle")) {
            drawPuzzle(c, cx, cy, r);
        } else if (k.equals("tool") || k.equals("special") || k.equals("resource") || k.equals("trade") || k.equals("other")) {
            drawBook(c, cx, cy, r);
        } else {
            drawTag(c, cx, cy, r);
        }
    }

    private void roundRect(Canvas c, float l, float t, float rr, float b, float rad, Paint paint) {
        rect.set(l, t, rr, b);
        c.drawRoundRect(rect, rad, rad, paint);
    }

    private void drawCheck(Canvas c, float cx, float cy, float r) {
        c.drawCircle(cx, cy, r, ring());
        path.reset();
        path.moveTo(cx - r * 0.55f, cy);
        path.lineTo(cx - r * 0.12f, cy + r * 0.42f);
        path.lineTo(cx + r * 0.62f, cy - r * 0.45f);
        ink.setStyle(Paint.Style.STROKE);
        ink.setStrokeWidth(r * 0.20f);
        c.drawPath(path, ink);
        ink.setStyle(Paint.Style.FILL);
    }

    private Paint ring() {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0x33FFFFFF); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2f);
        return p;
    }

    private void drawClock(Canvas c, float cx, float cy, float r) {
        c.drawCircle(cx, cy, r, ring());
        ink.setStyle(Paint.Style.STROKE); ink.setStrokeWidth(r * 0.16f);
        c.drawLine(cx, cy, cx, cy - r * 0.58f, ink);
        c.drawLine(cx, cy, cx + r * 0.45f, cy + r * 0.20f, ink);
        ink.setStyle(Paint.Style.FILL);
    }

    private void drawWarn(Canvas c, float cx, float cy, float r) {
        path.reset();
        path.moveTo(cx, cy - r * 0.85f);
        path.lineTo(cx + r * 0.88f, cy + r * 0.62f);
        path.lineTo(cx - r * 0.88f, cy + r * 0.62f);
        path.close();
        c.drawPath(path, ink);
        Paint cut = new Paint(Paint.ANTI_ALIAS_FLAG); cut.setColor(colorB);
        path.reset(); path.moveTo(cx, cy - r * 0.45f); path.lineTo(cx + r * 0.48f, cy + r * 0.38f);
        path.lineTo(cx - r * 0.48f, cy + r * 0.38f); path.close(); c.drawPath(path, cut);
        Paint mark = new Paint(Paint.ANTI_ALIAS_FLAG); mark.setColor(Color.WHITE);
        roundRect(c, cx - r * 0.06f, cy - r * 0.30f, cx + r * 0.06f, cy + r * 0.10f, r * 0.07f, mark);
        c.drawCircle(cx, cy + r * 0.23f, r * 0.07f, mark);
    }

    private void drawShield(Canvas c, float cx, float cy, float r) {
        path.reset();
        path.moveTo(cx, cy - r * 0.92f);
        path.quadTo(cx + r * 0.55f, cy - r * 0.72f, cx + r * 0.72f, cy - r * 0.42f);
        path.quadTo(cx + r * 0.58f, cy + r * 0.55f, cx, cy + r * 0.88f);
        path.quadTo(cx - r * 0.58f, cy + r * 0.55f, cx - r * 0.72f, cy - r * 0.42f);
        path.quadTo(cx - r * 0.55f, cy - r * 0.72f, cx, cy - r * 0.92f);
        c.drawPath(path, ink);
        Paint cut = new Paint(Paint.ANTI_ALIAS_FLAG); cut.setColor(colorB);
        path.reset();
        path.moveTo(cx - r * 0.30f, cy - r * 0.03f); path.lineTo(cx - r * 0.05f, cy + r * 0.22f);
        path.lineTo(cx + r * 0.34f, cy - r * 0.24f); path.lineTo(cx + r * 0.23f, cy - r * 0.36f);
        path.lineTo(cx - r * 0.05f, cy + r * 0.08f); path.lineTo(cx - r * 0.19f, cy - r * 0.15f); path.close();
        c.drawPath(path, cut);
    }

    private void drawPaw(Canvas c, float cx, float cy, float r) {
        c.drawCircle(cx - r * 0.45f, cy + r * 0.10f, r * 0.22f, ink);
        c.drawCircle(cx - r * 0.16f, cy - r * 0.35f, r * 0.21f, ink);
        c.drawCircle(cx + r * 0.18f, cy - r * 0.35f, r * 0.21f, ink);
        c.drawCircle(cx + r * 0.46f, cy + r * 0.08f, r * 0.22f, ink);
        rect.set(cx - r * 0.46f, cy - r * 0.02f, cx + r * 0.48f, cy + r * 0.58f);
        c.drawRoundRect(rect, r * 0.42f, r * 0.42f, ink);
    }

    private void drawGlobe(Canvas c, float cx, float cy, float r) {
        c.drawCircle(cx, cy, r, ink);
        Paint cut = new Paint(Paint.ANTI_ALIAS_FLAG); cut.setColor(colorB); cut.setStyle(Paint.Style.STROKE);
        cut.setStrokeWidth(r * 0.10f);
        c.drawOval(cx - r * 0.35f, cy - r * 0.96f, cx + r * 0.35f, cy + r * 0.96f, cut);
        c.drawLine(cx - r * 0.96f, cy, cx + r * 0.96f, cy, cut);
    }

    private void drawPhone(Canvas c, float cx, float cy, float r) {
        rect.set(cx - r * 0.46f, cy - r * 0.82f, cx + r * 0.46f, cy + r * 0.82f);
        c.drawRoundRect(rect, r * 0.22f, r * 0.22f, ink);
        Paint cut = new Paint(Paint.ANTI_ALIAS_FLAG); cut.setColor(colorB);
        rect.set(cx - r * 0.31f, cy - r * 0.52f, cx + r * 0.31f, cy + r * 0.42f);
        c.drawRoundRect(rect, r * 0.06f, r * 0.06f, cut);
        c.drawCircle(cx, cy + r * 0.58f, r * 0.08f, cut);
    }

    private void drawMonitor(Canvas c, float cx, float cy, float r) {
        rect.set(cx - r * 0.82f, cy - r * 0.62f, cx + r * 0.82f, cy + r * 0.36f);
        c.drawRoundRect(rect, r * 0.12f, r * 0.12f, ink);
        rect.set(cx - r * 0.54f, cy - r * 0.38f, cx + r * 0.54f, cy + r * 0.16f);
        Paint cut = new Paint(Paint.ANTI_ALIAS_FLAG); cut.setColor(colorB);
        c.drawRoundRect(rect, r * 0.06f, r * 0.06f, cut);
        roundRect(c, cx - r * 0.05f, cy + r * 0.30f, cx + r * 0.05f, cy + r * 0.58f, r * 0.03f, ink);
        roundRect(c, cx - r * 0.34f, cy + r * 0.54f, cx + r * 0.34f, cy + r * 0.70f, r * 0.06f, ink);
    }

    private void drawHeart(Canvas c, float cx, float cy, float r) {
        path.reset();
        path.moveTo(cx, cy + r * 0.58f);
        path.cubicTo(cx - r * 1.20f, cy - r * 0.10f, cx - r * 0.62f, cy - r * 0.92f, cx, cy - r * 0.28f);
        path.cubicTo(cx + r * 0.62f, cy - r * 0.92f, cx + r * 1.20f, cy - r * 0.10f, cx, cy + r * 0.58f);
        c.drawPath(path, ink);
    }

    private void drawStar(Canvas c, float cx, float cy, float r) {
        path.reset();
        for (int i = 0; i < 10; i++) {
            double a = Math.PI / 2 + i * Math.PI / 5;
            float rr = i % 2 == 0 ? r : r * 0.44f;
            float x = cx + (float)Math.cos(a) * rr, y = cy - (float)Math.sin(a) * rr;
            if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        path.close(); c.drawPath(path, ink);
    }

    private void drawPad(Canvas c, float cx, float cy, float r) {
        rect.set(cx - r * 0.92f, cy - r * 0.46f, cx + r * 0.92f, cy + r * 0.48f);
        c.drawRoundRect(rect, r * 0.38f, r * 0.38f, ink);
        Paint cut = new Paint(Paint.ANTI_ALIAS_FLAG); cut.setColor(colorB);
        c.drawRect(cx - r * 0.58f, cy - r * 0.06f, cx - r * 0.18f, cy + r * 0.06f, cut);
        c.drawRect(cx - r * 0.44f, cy - r * 0.22f, cx - r * 0.32f, cy + r * 0.22f, cut);
        c.drawCircle(cx + r * 0.40f, cy - r * 0.12f, r * 0.10f, cut);
        c.drawCircle(cx + r * 0.58f, cy + r * 0.12f, r * 0.10f, cut);
    }

    private void drawBook(Canvas c, float cx, float cy, float r) {
        rect.set(cx - r * 0.78f, cy - r * 0.62f, cx + r * 0.78f, cy + r * 0.66f);
        c.drawRoundRect(rect, r * 0.10f, r * 0.10f, ink);
        Paint cut = new Paint(Paint.ANTI_ALIAS_FLAG); cut.setColor(colorB);
        c.drawRect(cx - r * 0.05f, cy - r * 0.48f, cx + r * 0.05f, cy + r * 0.52f, cut);
        c.drawRect(cx - r * 0.58f, cy - r * 0.30f, cx - r * 0.20f, cy - r * 0.24f, cut);
        c.drawRect(cx + r * 0.20f, cy - r * 0.10f, cx + r * 0.58f, cy - r * 0.04f, cut);
    }

    private void drawPuzzle(Canvas c, float cx, float cy, float r) {
        float s = r * 0.62f, g = r * 0.10f;
        Paint cut = new Paint(Paint.ANTI_ALIAS_FLAG); cut.setColor(colorB);
        for (int i = 0; i < 2; i++) for (int j = 0; j < 2; j++) {
            float l = cx - s - g / 2 + i * (s + g), t = cy - s - g / 2 + j * (s + g);
            rect.set(l, t, l + s, t + s); c.drawRoundRect(rect, r * 0.12f, r * 0.12f, i == 1 && j == 0 ? cut : ink);
        }
    }

    private void drawChat(Canvas c, float cx, float cy, float r) {
        rect.set(cx - r * 0.78f, cy - r * 0.56f, cx + r * 0.78f, cy + r * 0.34f);
        c.drawRoundRect(rect, r * 0.28f, r * 0.28f, ink);
        path.reset(); path.moveTo(cx - r * 0.28f, cy + r * 0.30f); path.lineTo(cx - r * 0.46f, cy + r * 0.72f); path.lineTo(cx + r * 0.10f, cy + r * 0.32f); path.close();
        c.drawPath(path, ink);
        Paint cut = new Paint(Paint.ANTI_ALIAS_FLAG); cut.setColor(colorB);
        c.drawCircle(cx - r * 0.34f, cy - r * 0.12f, r * 0.08f, cut);
        c.drawCircle(cx, cy - r * 0.12f, r * 0.08f, cut);
        c.drawCircle(cx + r * 0.34f, cy - r * 0.12f, r * 0.08f, cut);
    }

    private void drawLink(Canvas c, float cx, float cy, float r) {
        Paint cut = new Paint(Paint.ANTI_ALIAS_FLAG); cut.setColor(colorB); cut.setStyle(Paint.Style.STROKE); cut.setStrokeWidth(r * 0.16f);
        roundRect(c, cx - r * 0.82f, cy - r * 0.30f, cx - r * 0.04f, cy + r * 0.30f, r * 0.22f, cut);
        roundRect(c, cx + r * 0.04f, cy - r * 0.30f, cx + r * 0.82f, cy + r * 0.30f, r * 0.22f, cut);
        c.drawLine(cx - r * 0.30f, cy, cx + r * 0.30f, cy, cut);
    }

    private void drawTag(Canvas c, float cx, float cy, float r) {
        path.reset();
        path.moveTo(cx - r * 0.82f, cy - r * 0.70f);
        path.lineTo(cx + r * 0.28f, cy - r * 0.70f); path.lineTo(cx + r * 0.82f, cy - r * 0.16f);
        path.lineTo(cx + r * 0.82f, cy + r * 0.70f); path.lineTo(cx - r * 0.82f, cy + r * 0.70f); path.close();
        c.drawPath(path, ink);
        c.drawCircle(cx - r * 0.36f, cy - r * 0.06f, r * 0.14f, new Paint(Paint.ANTI_ALIAS_FLAG) {{ setColor(colorB); }});
    }
}