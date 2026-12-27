package com.NokiaOld.snake;

import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;
import android.os.SystemClock;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/** A perspective-lit scene made entirely from 3D meshes. */
final class SnakeRenderer implements GLSurfaceView.Renderer {
    private static final int[] BODY_COLORS = {
            0x20E8BD, 0x24BAFF, 0x8A65FF, 0xDE62FA,
            0xFF668E, 0xFFB54D, 0xD5F253, 0x5DE45A
    };
    private static final String VERTEX =
            "uniform mat4 uMvp; uniform vec3 uScale; uniform vec3 uOffset;" +
            "attribute vec3 aPosition; attribute vec3 aNormal;" +
            "varying mediump vec3 vNormal; varying mediump vec3 vWorld;" +
            "void main(){ vWorld=aPosition*uScale+uOffset;" +
            "vNormal=normalize(aNormal/uScale); gl_Position=uMvp*vec4(aPosition,1.0); }";
    private static final String FRAGMENT =
            "precision mediump float; uniform vec3 uColor; uniform vec3 uEye;" +
            "varying mediump vec3 vNormal; varying mediump vec3 vWorld;" +
            "void main(){ vec3 n=normalize(vNormal); vec3 l=normalize(vec3(-0.5,1.0,0.7));" +
            "vec3 v=normalize(uEye-vWorld); float diffuse=max(dot(n,l),0.0);" +
            "float spec=pow(max(dot(n,normalize(l+v)),0.0),24.0);" +
            "float rim=pow(1.0-max(dot(n,v),0.0),3.0);" +
            "vec3 col=uColor*(0.38+0.62*diffuse)+vec3(0.65,0.8,1.0)*spec*0.32" +
            "+uColor*rim*0.14; gl_FragColor=vec4(col,1.0); }";
    private final float[] projection = new float[16], view = new float[16], vp = new float[16];
    private final float[] model = new float[16], mvp = new float[16], eye = new float[3];
    private int program, position, normal, mvpLoc, scaleLoc, offsetLoc, colorLoc, eyeLoc;
    private Mesh cube, rounded, sphere;
    private volatile Frame frame;
    private final float[] rgb = new float[3];

    private static final class Frame {
        final Game.Snapshot previous, current;
        final long start;
        final int duration;
        Frame(Game.Snapshot previous, Game.Snapshot current, int duration) {
            this.previous = previous;
            this.current = current;
            this.duration = duration;
            start = SystemClock.uptimeMillis();
        }
    }

    void show(Game.Snapshot previous, Game.Snapshot current, int duration) {
        frame = new Frame(previous, current, duration);
    }

    @Override public void onSurfaceCreated(GL10 unused, EGLConfig config) {
        GLES20.glClearColor(0.043f, 0.063f, 0.137f, 1f);
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
        program = GLES20.glCreateProgram();
        int vs = shader(GLES20.GL_VERTEX_SHADER, VERTEX);
        int fs = shader(GLES20.GL_FRAGMENT_SHADER, FRAGMENT);
        GLES20.glAttachShader(program, vs);
        GLES20.glAttachShader(program, fs);
        GLES20.glLinkProgram(program);
        int[] status = new int[1];
        GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, status, 0);
        if (status[0] == 0) throw new IllegalStateException(GLES20.glGetProgramInfoLog(program));
        GLES20.glDeleteShader(vs);
        GLES20.glDeleteShader(fs);
        position = GLES20.glGetAttribLocation(program, "aPosition");
        normal = GLES20.glGetAttribLocation(program, "aNormal");
        mvpLoc = GLES20.glGetUniformLocation(program, "uMvp");
        scaleLoc = GLES20.glGetUniformLocation(program, "uScale");
        offsetLoc = GLES20.glGetUniformLocation(program, "uOffset");
        colorLoc = GLES20.glGetUniformLocation(program, "uColor");
        eyeLoc = GLES20.glGetUniformLocation(program, "uEye");
        cube = box(0f);
        rounded = box(0.15f);
        sphere = sphere();
    }

    private static int shader(int type, String source) {
        int id = GLES20.glCreateShader(type);
        GLES20.glShaderSource(id, source);
        GLES20.glCompileShader(id);
        int[] status = new int[1];
        GLES20.glGetShaderiv(id, GLES20.GL_COMPILE_STATUS, status, 0);
        if (status[0] == 0) throw new IllegalStateException(GLES20.glGetShaderInfoLog(id));
        return id;
    }

    @Override public void onSurfaceChanged(GL10 unused, int width, int height) {
        if (height <= 0) height = 1;
        GLES20.glViewport(0, 0, width, height);
        float aspect = (float) width / height;
        // Fit the platform's corners into the perspective view at every screen ratio.
        float ex = 0.28f, ey = 0.79f, ez = 0.545f;
        float horizontal = (float) Math.sqrt(ex * ex + ez * ez);
        float rx = ez / horizontal, rz = -ex / horizontal;
        float ux = ey * rz, uy = ez * rx - ex * rz, uz = -ey * rx;
        float distance = 0;
        for (float x : new float[]{-6.6f, 6.6f}) {
            for (float y : new float[]{-0.95f, 1.05f}) {
                for (float z : new float[]{-6.6f, 6.6f}) {
                    float depth = x * ex + y * ey + z * ez;
                    float px = Math.abs(x * rx + z * rz) / (0.404f * aspect * 0.95f);
                    float py = Math.abs(x * ux + y * uy + z * uz) / (0.404f * 0.95f);
                    distance = Math.max(distance, depth + Math.max(px, py));
                }
            }
        }
        eye[0] = distance * ex;
        eye[1] = distance * ey;
        eye[2] = distance * ez;
        Matrix.setLookAtM(view, 0, eye[0], eye[1], eye[2], 0, 0, 0, 0, 1, 0);
        Matrix.perspectiveM(projection, 0, 44, aspect, 1, 100);
        Matrix.multiplyMM(vp, 0, projection, 0, view, 0);
    }

    @Override public void onDrawFrame(GL10 unused) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
        GLES20.glUseProgram(program);
        GLES20.glUniform3f(eyeLoc, eye[0], eye[1], eye[2]);
        GLES20.glEnableVertexAttribArray(position);
        GLES20.glEnableVertexAttribArray(normal);
        drawBoard();
        Frame f = frame;
        if (f != null) {
            float t = f.duration <= 0 ? 1f : Math.min(1f,
                    (SystemClock.uptimeMillis() - f.start) / (float) f.duration);
            drawFood(f.current.food);
            if (f.current.bossCell >= 0) drawBoss(f.current.bossCell);
            for (int i = f.current.cells.length - 1; i >= 0; i--) {
                int now = f.current.cells[i];
                int before = f.previous.cells[Math.min(i, f.previous.cells.length - 1)];
                float x = lerp(Game.x(before), Game.x(now), t) - 5.5f;
                float z = lerp(Game.z(before), Game.z(now), t) - 5.5f;
                draw(sphere, x, 0.012f, z, 0.89f, 0.022f, 0.89f, 0x17233A);
                if (i == 0) drawHead(x, z, f.current.direction);
                else {
                    int color = BODY_COLORS[(i - 1) % BODY_COLORS.length];
                    float size = Math.max(0.72f, 0.91f - Math.max(0, i - 8) * 0.003f);
                    draw(rounded, x, 0.38f, z, size, 0.69f, size, color);
                }
            }
        }
        GLES20.glDisableVertexAttribArray(position);
        GLES20.glDisableVertexAttribArray(normal);
    }

    private void drawBoard() {
        draw(cube, 0, -0.43f, 0, 12.9f, 0.73f, 12.9f, 0x38316B);
        draw(cube, 0, -0.82f, 0, 12.6f, 0.15f, 12.6f, 0x202248);
        for (int i = 0; i < Game.SIZE; i++) {
            for (int j = 0; j < Game.SIZE; j++) {
                int color = ((i + j) & 1) == 0 ? 0x283858 : 0x304564;
                draw(cube, i - 5.5f, -0.075f, j - 5.5f, 0.976f, 0.15f, 0.976f, color);
            }
        }
        for (int side = -1; side <= 1; side += 2) {
            draw(rounded, side * 6.23f, 0.015f, 0, 0.23f, 0.22f, 12.55f, 0x8F65FF);
            draw(rounded, 0, 0.015f, side * 6.23f, 12.55f, 0.22f, 0.23f, 0x28D7EF);
            for (int other = -1; other <= 1; other += 2)
                draw(rounded, side * 6.23f, 0.11f, other * 6.23f, 0.38f, 0.32f, 0.38f, 0xD5A2FF);
        }
    }

    private void drawFood(int food) {
        if (food < 0) return;
        float x = Game.x(food) - 5.5f, z = Game.z(food) - 5.5f;
        float bob = (float) Math.sin((SystemClock.uptimeMillis() % 4000) * Math.PI / 1000) * 0.045f;
        draw(sphere, x, 0.015f, z, 0.79f, 0.035f, 0.79f, 0xC23C95);
        draw(sphere, x, 0.43f + bob, z, 0.74f, 0.72f, 0.74f, 0xFF426D);
        draw(rounded, x, 0.81f + bob, z, 0.10f, 0.22f, 0.10f, 0x8D4F42);
        draw(sphere, x + 0.16f, 0.89f + bob, z, 0.30f, 0.13f, 0.17f, 0x93F45A);
    }

    private void drawBoss(int cell) {
        float x = Game.x(cell) - 5.5f, z = Game.z(cell) - 5.5f;
        draw(sphere, x, 0.015f, z, 0.95f, 0.035f, 0.95f, 0xE94358);
        draw(rounded, x, 0.48f, z, 0.90f, 0.90f, 0.90f, 0xD82D49);
        for (int side = -1; side <= 1; side += 2) {
            draw(rounded, x + side * 0.29f, 0.98f, z, 0.19f, 0.34f, 0.19f, 0xFFB14B);
            draw(sphere, x + side * 0.22f, 0.66f, z + 0.42f, 0.25f, 0.25f, 0.20f, 0xFFF0D5);
            draw(sphere, x + side * 0.22f, 0.66f, z + 0.50f, 0.11f, 0.14f, 0.10f, 0x281B31);
        }
    }

    private void drawHead(float x, float z, int direction) {
        int dx = direction == Game.RIGHT ? 1 : direction == Game.LEFT ? -1 : 0;
        int dz = direction == Game.DOWN ? 1 : direction == Game.UP ? -1 : 0;
        draw(rounded, x, 0.44f, z, 0.99f, 0.83f, 0.99f, 0xA5F343);
        draw(rounded, x + dx * 0.33f, 0.38f, z + dz * 0.33f,
                dx == 0 ? 0.78f : 0.45f, 0.42f, dz == 0 ? 0.78f : 0.45f, 0x7EE633);
        for (int side = -1; side <= 1; side += 2) {
            float ex = x + dx * 0.13f + dz * side * 0.25f;
            float ez = z + dz * 0.13f + dx * side * 0.25f;
            draw(sphere, ex, 0.82f, ez, 0.29f, 0.29f, 0.29f, 0xF4FFDD);
            draw(sphere, ex + dx * 0.075f, 0.86f, ez + dz * 0.075f,
                    0.145f, 0.16f, 0.145f, 0x17233B);
        }
    }

    private static float lerp(float a, float b, float t) { return a + (b - a) * t; }

    private void draw(Mesh mesh, float x, float y, float z, float sx, float sy, float sz, int color) {
        Matrix.setIdentityM(model, 0);
        Matrix.translateM(model, 0, x, y, z);
        Matrix.scaleM(model, 0, sx, sy, sz);
        Matrix.multiplyMM(mvp, 0, vp, 0, model, 0);
        GLES20.glUniformMatrix4fv(mvpLoc, 1, false, mvp, 0);
        GLES20.glUniform3f(scaleLoc, sx, sy, sz);
        GLES20.glUniform3f(offsetLoc, x, y, z);
        rgb[0] = ((color >> 16) & 255) / 255f;
        rgb[1] = ((color >> 8) & 255) / 255f;
        rgb[2] = (color & 255) / 255f;
        GLES20.glUniform3fv(colorLoc, 1, rgb, 0);
        mesh.data.position(0);
        GLES20.glVertexAttribPointer(position, 3, GLES20.GL_FLOAT, false, 24, mesh.data);
        mesh.data.position(3);
        GLES20.glVertexAttribPointer(normal, 3, GLES20.GL_FLOAT, false, 24, mesh.data);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.count);
    }

    private static final class Mesh {
        final FloatBuffer data;
        final int count;
        Mesh(float[] values) {
            data = ByteBuffer.allocateDirect(values.length * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
            data.put(values).position(0);
            count = values.length / 6;
        }
    }

    private static Mesh box(float radius) {
        float[] coords = radius == 0 ? new float[]{-0.5f, 0.5f}
                : new float[]{-0.5f, -0.455f, -0.35f, 0.35f, 0.455f, 0.5f};
        int n = coords.length - 1;
        float[] out = new float[6 * n * n * 6 * 6];
        int at = 0;
        for (int axis = 0; axis < 3; axis++) for (int sign = -1; sign <= 1; sign += 2) {
            for (int a = 0; a < n; a++) for (int b = 0; b < n; b++) {
                int[] corner = {0, 1, 2, 0, 2, 3};
                for (int k : corner) {
                    float u = coords[a + ((k == 1 || k == 2) ? 1 : 0)];
                    float v = coords[b + ((k >= 2) ? 1 : 0)];
                    float[] p = new float[3], q = new float[3], norm = new float[3];
                    p[axis] = sign * 0.5f;
                    p[(axis + 1) % 3] = u;
                    p[(axis + 2) % 3] = v;
                    if (radius == 0) norm[axis] = sign;
                    else {
                        float len = 0;
                        for (int d = 0; d < 3; d++) {
                            q[d] = Math.max(-0.5f + radius, Math.min(0.5f - radius, p[d]));
                            norm[d] = p[d] - q[d];
                            len += norm[d] * norm[d];
                        }
                        len = (float) Math.sqrt(len);
                        for (int d = 0; d < 3; d++) {
                            norm[d] /= len;
                            p[d] = q[d] + norm[d] * radius;
                        }
                    }
                    for (float value : p) out[at++] = value;
                    for (float value : norm) out[at++] = value;
                }
            }
        }
        return new Mesh(out);
    }

    private static Mesh sphere() {
        int lat = 12, lon = 16, at = 0;
        float[] out = new float[lat * lon * 6 * 6];
        for (int a = 0; a < lat; a++) for (int b = 0; b < lon; b++) {
            for (int k : new int[]{0, 1, 2, 0, 2, 3}) {
                double phi = Math.PI * (a + ((k >= 2) ? 1 : 0)) / lat;
                double theta = 2 * Math.PI * (b + ((k == 1 || k == 2) ? 1 : 0)) / lon;
                float x = (float) (Math.sin(phi) * Math.cos(theta));
                float y = (float) Math.cos(phi);
                float z = (float) (Math.sin(phi) * Math.sin(theta));
                out[at++] = x * 0.5f; out[at++] = y * 0.5f; out[at++] = z * 0.5f;
                out[at++] = x; out[at++] = y; out[at++] = z;
            }
        }
        return new Mesh(out);
    }
}
