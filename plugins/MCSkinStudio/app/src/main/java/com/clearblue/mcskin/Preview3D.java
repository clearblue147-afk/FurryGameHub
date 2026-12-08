package com.clearblue.mcskin;

import android.content.Context;
import android.graphics.Bitmap;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.GLUtils;
import android.opengl.Matrix;
import android.view.MotionEvent;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/** 左侧 3D 预览：真 OpenGL 方块模型，可按整体或单件显示，基础层 + 外层同时出现。 */
final class Preview3D extends GLSurfaceView {

    private final Scene scene = new Scene();

    Preview3D(Context c) {
        super(c);
        setEGLContextClientVersion(2);
        setRenderer(scene);
        setRenderMode(RENDERMODE_WHEN_DIRTY);
        setPreserveEGLContextOnPause(true);
    }

    void setSkin(Skin skin) {
        scene.skin = skin;
        scene.empty = skin == null || skin.isEmpty();
        scene.dirty = true;
        requestRender();
    }

    void setSlim(boolean slim) {
        if (scene.slim == slim) return;
        scene.slim = slim;
        scene.rebuild = true;
        requestRender();
    }

    void setPart(int part) {
        if (scene.part == part) return;
        scene.part = part;
        scene.rebuild = true;
        requestRender();
    }

    void setLayer(int layer) {
        if (scene.layer == layer) return;
        scene.layer = layer;
        scene.rebuild = true;
        requestRender();
    }

    void setAngle(float yaw, float pitch) {
        scene.yaw = yaw;
        scene.pitch = pitch;
        requestRender();
    }

    float yaw() { return scene.yaw; }

    float pitch() { return scene.pitch; }

    private float lastX, lastY;
    private float downX, downY;
    private float pinchStart;
    private float zoomStart;
    private boolean multi;

    @Override public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                lastX = downX = e.getX();
                lastY = downY = e.getY();
                multi = false;
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                if (e.getPointerCount() >= 2) {
                    multi = true;
                    pinchStart = dist(e);
                    zoomStart = scene.dist;
                }
                break;
            case MotionEvent.ACTION_MOVE:
                if (multi && e.getPointerCount() >= 2) {
                    float d = dist(e);
                    if (pinchStart > 1 && d > 1) {
                        scene.dist = Math.max(28f, Math.min(150f, zoomStart * pinchStart / d));
                    }
                    requestRender();
                } else if (!multi) {
                    float x = e.getX(), y = e.getY();
                    scene.yaw += (x - lastX) * 0.35f;
                    scene.pitch = Math.max(-80f, Math.min(80f, scene.pitch + (y - lastY) * 0.3f));
                    lastX = x;
                    lastY = y;
                    requestRender();
                }
                break;
            case MotionEvent.ACTION_UP:
                multi = false;
                break;
        }
        return true;
    }

    private static float dist(MotionEvent e) {
        float dx = e.getX(0) - e.getX(1);
        float dy = e.getY(0) - e.getY(1);
        return (float) Math.sqrt(dx * dx + dy * dy);
    }

    static final class Scene implements GLSurfaceView.Renderer {
        volatile Skin skin;
        volatile boolean slim = false;
        volatile boolean empty = true;
        volatile int part = -1;      // -1 = 整体
        volatile int layer = -1;     // -1 = 两层都画
        volatile float yaw = 20f, pitch = 8f, dist = 62f;
        boolean rebuild = true, dirty = true;

        private int program, aPos, aUv, aLayer, uMvp, uTex, uEmpty;
        private int texture;
        private FloatBuffer vb;
        private int vertCount;

        private final float[] proj = new float[16];
        private final float[] vm = new float[16];
        private final float[] mvp = new float[16];

        @Override public void onSurfaceCreated(GL10 gl, EGLConfig cfg) {
            GLES20.glClearColor(0.055f, 0.05f, 0.045f, 1f);
            program = build();
            aPos = GLES20.glGetAttribLocation(program, "aPos");
            aUv = GLES20.glGetAttribLocation(program, "aUv");
            aLayer = GLES20.glGetAttribLocation(program, "aLayer");
            uMvp = GLES20.glGetUniformLocation(program, "uMvp");
            uTex = GLES20.glGetUniformLocation(program, "uTex");
            uEmpty = GLES20.glGetUniformLocation(program, "uEmpty");
            int[] t = new int[1];
            GLES20.glGenTextures(1, t, 0);
            texture = t[0];
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_NEAREST);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_NEAREST);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);
            dirty = true;
            rebuild = true;
        }

        private static int build() {
            String vs =
                    "uniform mat4 uMvp;\n" +
                    "attribute vec3 aPos;\n" +
                    "attribute vec2 aUv;\n" +
                    "attribute float aLayer;\n" +
                    "varying vec2 vUv;\n" +
                    "varying float vLayer;\n" +
                    "void main(){vUv=aUv;vLayer=aLayer;gl_Position=uMvp*vec4(aPos,1.0);}\n";
            String fs =
                    "precision mediump float;\n" +
                    "uniform sampler2D uTex;\n" +
                    "uniform float uEmpty;\n" +
                    "varying vec2 vUv;\n" +
                    "varying float vLayer;\n" +
                    "void main(){\n" +
                    "  vec4 c=texture2D(uTex,vUv);\n" +
                    "  if(c.a<0.08){\n" +
                    "    // 没涂的地方一律透明：第 2 层是空的就让下面的第 1 层直接露出来\n" +
                    "    if(uEmpty>0.5){ gl_FragColor=vec4(0.55,0.53,0.50,1.0); }\n" +
                    "    else { discard; }\n" +
                    "  } else { gl_FragColor=c; }\n" +
                    "}\n";
            int v = shader(GLES20.GL_VERTEX_SHADER, vs);
            int f = shader(GLES20.GL_FRAGMENT_SHADER, fs);
            int p = GLES20.glCreateProgram();
            GLES20.glAttachShader(p, v);
            GLES20.glAttachShader(p, f);
            GLES20.glLinkProgram(p);
            return p;
        }

        private static int shader(int type, String src) {
            int s = GLES20.glCreateShader(type);
            GLES20.glShaderSource(s, src);
            GLES20.glCompileShader(s);
            return s;
        }

        @Override public void onSurfaceChanged(GL10 gl, int w, int h) {
            GLES20.glViewport(0, 0, w, h);
            float aspect = h == 0 ? 1f : (float) w / h;
            Matrix.perspectiveM(proj, 0, 42f, aspect, 0.5f, 300f);
        }

        @Override public void onDrawFrame(GL10 gl) {
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
            if (dirty && texture != 0) {
                Bitmap b = skin == null ? Skin.blank().toBitmap() : skin.toBitmap();
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture);
                GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, b, 0);
                b.recycle();
                dirty = false;
            }
            if (rebuild) {
                buildMesh();
                rebuild = false;
            }
            if (vertCount == 0) return;

            GLES20.glEnable(GLES20.GL_DEPTH_TEST);
            GLES20.glEnable(GLES20.GL_CULL_FACE);
            GLES20.glCullFace(GLES20.GL_BACK);
            GLES20.glEnable(GLES20.GL_BLEND);
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA);

            float cy = part < 0 ? 17f : partCenter(part)[1];
            Matrix.setIdentityM(vm, 0);
            Matrix.translateM(vm, 0, 0f, 0f, -dist);
            Matrix.rotateM(vm, 0, pitch, 1f, 0f, 0f);
            Matrix.rotateM(vm, 0, yaw, 0f, 1f, 0f);
            Matrix.translateM(vm, 0, 0f, -cy, 0f);
            Matrix.multiplyMM(mvp, 0, proj, 0, vm, 0);

            GLES20.glUseProgram(program);
            GLES20.glUniformMatrix4fv(uMvp, 1, false, mvp, 0);
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture);
            GLES20.glUniform1i(uTex, 0);
            GLES20.glUniform1f(uEmpty, empty ? 1f : 0f);

            vb.position(0);
            GLES20.glEnableVertexAttribArray(aPos);
            GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, 24, vb);
            vb.position(3);
            GLES20.glEnableVertexAttribArray(aUv);
            GLES20.glVertexAttribPointer(aUv, 2, GLES20.GL_FLOAT, false, 24, vb);
            vb.position(5);
            GLES20.glEnableVertexAttribArray(aLayer);
            GLES20.glVertexAttribPointer(aLayer, 1, GLES20.GL_FLOAT, false, 24, vb);
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertCount);
        }

        private float[] partCenter(int part) {
            switch (part) {
                case 0: return new float[]{0f, 26f};
                case 1: return new float[]{0f, 18f};
                case 2: return new float[]{-(4f + (slim ? 3f : 4f) / 2f), 18f};
                case 3: return new float[]{(4f + (slim ? 3f : 4f) / 2f), 18f};
                case 4: return new float[]{-2f, 6f};
                default: return new float[]{2f, 6f};
            }
        }

        /** 把每个面拆成两个三角形，UV 按贴图矩形取四点。 */
        private void buildMesh() {
            java.util.List<Model.Box> boxes = Model.boxes(slim);
            int n = 0;
            for (Model.Box b : boxes) if (visible(b)) n++;
            if (n == 0) { vertCount = 0; return; }
            float[] data = new float[n * 6 * 6 * 6];
            int i = 0;
            for (Model.Box b : boxes) {
                if (!visible(b)) continue;
                i = quad(data, i, b, Model.F_FRONT);
                i = quad(data, i, b, Model.F_BACK);
                i = quad(data, i, b, Model.F_RIGHT);
                i = quad(data, i, b, Model.F_LEFT);
                i = quad(data, i, b, Model.F_TOP);
                i = quad(data, i, b, Model.F_BOTTOM);
            }
            vertCount = i / 6;
            ByteBuffer bb = ByteBuffer.allocateDirect(data.length * 4);
            bb.order(ByteOrder.nativeOrder());
            vb = bb.asFloatBuffer();
            vb.put(data, 0, i);
            vb.position(0);
        }

        private boolean visible(Model.Box b) {
            if (part >= 0 && partIndex(b.part) != part) return false;
            if (layer >= 0 && b.layer != layer) return false;
            return true;
        }

        static int partIndex(Model.Part p) {
            switch (p) {
                case HEAD: return 0;
                case BODY: return 1;
                case R_ARM: return 2;
                case L_ARM: return 3;
                case R_LEG: return 4;
                default: return 5;
            }
        }

        private int quad(float[] d, int i, Model.Box b, int face) {
            float x0 = b.x0, y0 = b.y0, z0 = b.z0, x1 = b.x1, y1 = b.y1, z1 = b.z1;
            float[] p = new float[12];
            float u0, v0, u1, v1;
            switch (face) {
                case Model.F_FRONT:
                    p = new float[]{x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1};
                    break;
                case Model.F_BACK:
                    p = new float[]{x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0};
                    break;
                case Model.F_RIGHT:
                    p = new float[]{x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1};
                    break;
                case Model.F_LEFT:
                    p = new float[]{x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0};
                    break;
                case Model.F_TOP:
                    p = new float[]{x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0};
                    break;
                default:
                    p = new float[]{x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1};
                    break;
            }
            Model.Region r = b.faces[face];
            u0 = r.rect.left / 64f;
            u1 = r.rect.right / 64f;
            v0 = r.rect.top / 64f;
            v1 = r.rect.bottom / 64f;
            int[] tri = {0, 1, 2, 0, 2, 3};
            for (int k : tri) {
                d[i++] = p[k * 3];
                d[i++] = p[k * 3 + 1];
                d[i++] = p[k * 3 + 2];
                // 顶点 0/1 在方块的下面，2/3 在上面；贴图矩形 v0 是上边缘，所以下面要取 v1
                float u = (k == 1 || k == 2) ? u1 : u0;
                float v = (k == 2 || k == 3) ? v0 : v1;
                d[i++] = u;
                d[i++] = v;
                d[i++] = b.layer;
            }
            return i;
        }
    }
}
