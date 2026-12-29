package com.skullsummoner;

import android.content.Context;
import android.graphics.PixelFormat;
import android.opengl.GLES30;
import android.opengl.GLSurfaceView;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

import javax.microedition.khronos.egl.EGL10;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.egl.EGLDisplay;
import javax.microedition.khronos.opengles.GL10;

/** Draws the skull live in 3D on a see-through background. */
final class SkullView extends GLSurfaceView {
    private static final int STRIDE = 24;
    private volatile boolean ready;
    private final Painter painter = new Painter();

    SkullView(Context c) {
        super(c);
        setEGLContextClientVersion(3);
        setEGLConfigChooser(new Chooser());
        getHolder().setFormat(PixelFormat.TRANSLUCENT);
        setZOrderOnTop(true);
        setRenderer(painter);
        setRenderMode(RENDERMODE_WHEN_DIRTY);
    }

    static int heightFor(int width) { return Math.round(width * Scene.ASPECT); }

    /** True once the model is loaded and drawing. */
    boolean ready() { return ready; }

    /** @param shown 0 = burned away, 1 = whole */
    void show(Life life, float shown) {
        final float yaw = life.yaw(), pitch = life.pitch(), roll = life.roll(), jaw = life.jaw(),
                ember = life.ember(), s = shown;
        queueEvent(new Runnable() {
            @Override public void run() {
                painter.scene.pose(yaw, pitch, roll, jaw, 0.8f + 0.2f * s * (2 - s));
                painter.ember = ember * s;
                painter.shown = s;
            }
        });
        requestRender();
    }

    private byte[] read(String asset) throws IOException {
        InputStream in = getContext().getAssets().open(asset);
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toByteArray();
        } finally {
            in.close();
        }
    }

    private final class Painter implements Renderer {
        final Scene scene = new Scene();
        float ember = 1, shown;
        private boolean broken;
        private int skull, glow, skullVao, emptyVao, headCount, jawCount;

        @Override public void onSurfaceCreated(GL10 unused, EGLConfig config) {
            try {
                broken = false;
                load();
                ready = true;
            } catch (Exception e) {
                // Very unlikely, but show a still picture rather than crash.
                Log.e("SkullView", "3D is unavailable", e);
                broken = true;
                post(new Runnable() {
                    @Override public void run() {
                        ready = true;
                        setBackgroundResource(R.drawable.ic_fg);
                    }
                });
            }
        }

        private void load() throws IOException {
            skull = program("skull");
            glow = program("ember");
            ByteBuffer file = ByteBuffer.wrap(read("skull.bin")).order(ByteOrder.LITTLE_ENDIAN);
            int vertices = file.getInt();
            headCount = file.getInt();
            jawCount = file.getInt();

            int[] id = new int[2];
            GLES30.glGenVertexArrays(2, id, 0);
            skullVao = id[0];
            emptyVao = id[1];
            GLES30.glGenBuffers(2, id, 0);
            GLES30.glBindVertexArray(skullVao);
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, id[0]);
            upload(GLES30.GL_ARRAY_BUFFER, file, vertices * STRIDE);
            GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, id[1]);
            upload(GLES30.GL_ELEMENT_ARRAY_BUFFER, file, (headCount + jawCount) * 4);
            attribute(0, GLES30.GL_SHORT, 0);
            attribute(1, GLES30.GL_BYTE, 8);
            attribute(2, GLES30.GL_BYTE, 12);
            attribute(3, GLES30.GL_BYTE, 16);
            attribute(4, GLES30.GL_BYTE, 20);
            GLES30.glBindVertexArray(0);
            int error = GLES30.glGetError();
            if (error != 0) throw new IllegalStateException("GL error " + error);
        }

        private void upload(int target, ByteBuffer file, int bytes) {
            ByteBuffer b = ByteBuffer.allocateDirect(bytes).order(ByteOrder.nativeOrder());
            b.put(file.array(), file.position(), bytes).position(0);
            file.position(file.position() + bytes);
            GLES30.glBufferData(target, bytes, b, GLES30.GL_STATIC_DRAW);
        }

        private void attribute(int index, int type, int offset) {
            GLES30.glEnableVertexAttribArray(index);
            GLES30.glVertexAttribPointer(index, 4, type, true, STRIDE, offset);
        }

        private int program(String name) throws IOException {
            int p = GLES30.glCreateProgram();
            GLES30.glAttachShader(p, shader(GLES30.GL_VERTEX_SHADER, name + ".vert"));
            GLES30.glAttachShader(p, shader(GLES30.GL_FRAGMENT_SHADER, name + ".frag"));
            GLES30.glLinkProgram(p);
            int[] ok = new int[1];
            GLES30.glGetProgramiv(p, GLES30.GL_LINK_STATUS, ok, 0);
            if (ok[0] == 0) throw new IllegalStateException(name + ": " + GLES30.glGetProgramInfoLog(p));
            return p;
        }

        private int shader(int type, String file) throws IOException {
            int s = GLES30.glCreateShader(type);
            GLES30.glShaderSource(s, new String(read("shaders/" + file), "UTF-8"));
            GLES30.glCompileShader(s);
            int[] ok = new int[1];
            GLES30.glGetShaderiv(s, GLES30.GL_COMPILE_STATUS, ok, 0);
            if (ok[0] == 0) throw new IllegalStateException(file + ": " + GLES30.glGetShaderInfoLog(s));
            return s;
        }

        @Override public void onSurfaceChanged(GL10 unused, int w, int h) {
            GLES30.glViewport(0, 0, w, h);
        }

        @Override public void onDrawFrame(GL10 unused) {
            GLES30.glClearColor(0, 0, 0, 0);
            GLES30.glDepthMask(true);
            GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT | GLES30.GL_DEPTH_BUFFER_BIT);
            if (broken || shown <= 0) return;
            GLES30.glEnable(GLES30.GL_DEPTH_TEST);
            GLES30.glDisable(GLES30.GL_BLEND);
            GLES30.glUseProgram(skull);
            GLES30.glUniformMatrix4fv(at(skull, "uProj"), 1, false, scene.proj, 0);
            GLES30.glUniform1f(at(skull, "uShown"), shown);
            GLES30.glUniform1f(at(skull, "uEmber"), ember);
            GLES30.glBindVertexArray(skullVao);
            GLES30.glUniformMatrix4fv(at(skull, "uView"), 1, false, scene.head, 0);
            GLES30.glUniform1f(at(skull, "uIsHead"), 1);
            GLES30.glDrawElements(GLES30.GL_TRIANGLES, headCount, GLES30.GL_UNSIGNED_INT, 0);
            GLES30.glUniformMatrix4fv(at(skull, "uView"), 1, false, scene.jaw, 0);
            GLES30.glUniform1f(at(skull, "uIsHead"), 0);
            GLES30.glDrawElements(GLES30.GL_TRIANGLES, jawCount, GLES30.GL_UNSIGNED_INT, headCount * 4);

            GLES30.glDepthMask(false);
            GLES30.glEnable(GLES30.GL_BLEND);
            GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA);
            GLES30.glUseProgram(glow);
            GLES30.glUniformMatrix4fv(at(glow, "uProj"), 1, false, scene.proj, 0);
            GLES30.glUniformMatrix4fv(at(glow, "uView"), 1, false, scene.head, 0);
            GLES30.glUniform1f(at(glow, "uGlow"), ember);
            GLES30.glBindVertexArray(emptyVao);
            GLES30.glDrawArraysInstanced(GLES30.GL_TRIANGLE_STRIP, 0, 4, 2);
            GLES30.glBindVertexArray(0);
        }

        private int at(int program, String name) { return GLES30.glGetUniformLocation(program, name); }
    }

    /** Prefers smoothed edges (4x), and settles for none. */
    private static final class Chooser implements EGLConfigChooser {
        @Override public EGLConfig chooseConfig(EGL10 egl, EGLDisplay display) {
            for (int samples = 4; samples >= 0; samples -= 4) {
                int[] want = {
                    EGL10.EGL_RED_SIZE, 8, EGL10.EGL_GREEN_SIZE, 8, EGL10.EGL_BLUE_SIZE, 8,
                    EGL10.EGL_ALPHA_SIZE, 8, EGL10.EGL_DEPTH_SIZE, 16,
                    EGL10.EGL_RENDERABLE_TYPE, 0x40 /* ES 3 */,
                    EGL10.EGL_SAMPLE_BUFFERS, samples > 0 ? 1 : 0, EGL10.EGL_SAMPLES, samples,
                    EGL10.EGL_NONE};
                EGLConfig[] found = new EGLConfig[64];
                int[] count = new int[1];
                if (!egl.eglChooseConfig(display, want, found, found.length, count)) continue;
                for (int i = 0; i < count[0]; i++) {
                    int[] v = new int[2];
                    egl.eglGetConfigAttrib(display, found[i], EGL10.EGL_RED_SIZE, v);
                    int red = v[0];
                    egl.eglGetConfigAttrib(display, found[i], EGL10.EGL_ALPHA_SIZE, v);
                    if (red == 8 && v[0] == 8) return found[i];
                }
            }
            throw new IllegalArgumentException("No usable display format");
        }
    }
}
