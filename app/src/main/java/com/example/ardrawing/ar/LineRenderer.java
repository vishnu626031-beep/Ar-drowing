package com.example.ardrawing.ar;

import android.opengl.GLES20;
import android.opengl.Matrix;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;

// Holds every stroke as a list of world-space points and draws each as a
// GL line strip. No formal ARCore Anchors are used (that caps you to a
// small number of anchors); a hit-test pose each frame is close enough
// for freehand sketching and lets strokes be effectively unlimited.
class LineRenderer {
    private static class Stroke {
        final List<float[]> points = new ArrayList<>();
        final int color;
        Stroke(int color) { this.color = color; }
    }

    private final List<Stroke> strokes = new ArrayList<>();
    private Stroke current;

    private int program;
    private int positionHandle;
    private int mvpHandle;
    private int colorHandle;

    private static final String VERTEX_SHADER =
            "uniform mat4 u_MVP;" +
            "attribute vec4 a_Position;" +
            "void main() {" +
            "  gl_Position = u_MVP * a_Position;" +
            "}";

    private static final String FRAGMENT_SHADER =
            "precision mediump float;" +
            "uniform vec4 u_Color;" +
            "void main() {" +
            "  gl_FragColor = u_Color;" +
            "}";

    void createOnGlThread() {
        int vs = compile(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER);
        int fs = compile(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER);
        program = GLES20.glCreateProgram();
        GLES20.glAttachShader(program, vs);
        GLES20.glAttachShader(program, fs);
        GLES20.glLinkProgram(program);
        positionHandle = GLES20.glGetAttribLocation(program, "a_Position");
        mvpHandle = GLES20.glGetUniformLocation(program, "u_MVP");
        colorHandle = GLES20.glGetUniformLocation(program, "u_Color");
    }

    private int compile(int type, String src) {
        int shader = GLES20.glCreateShader(type);
        GLES20.glShaderSource(shader, src);
        GLES20.glCompileShader(shader);
        return shader;
    }

    void beginStroke(float[] point, int argbColor) {
        current = new Stroke(argbColor);
        current.points.add(point);
        strokes.add(current);
    }

    void addPoint(float[] point) {
        if (current == null) return;
        float[] last = current.points.get(current.points.size() - 1);
        float dx = point[0] - last[0], dy = point[1] - last[1], dz = point[2] - last[2];
        if (dx * dx + dy * dy + dz * dz > 0.0004f) { // roughly 2 cm, avoids overly dense geometry
            current.points.add(point);
        }
    }

    void endStroke() { current = null; }

    void clear() {
        strokes.clear();
        current = null;
    }

    void draw(float[] viewMatrix, float[] projMatrix) {
        if (strokes.isEmpty()) return;
        GLES20.glUseProgram(program);
        GLES20.glEnableVertexAttribArray(positionHandle);
        GLES20.glLineWidth(8f); // many GPUs clamp this to 1px; thicker ribbons would need a different technique

        float[] vpMatrix = new float[16];
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0);

        for (Stroke s : strokes) {
            if (s.points.size() < 2) continue;
            FloatBuffer buffer = toBuffer(s.points);
            GLES20.glVertexAttribPointer(positionHandle, 3, GLES20.GL_FLOAT, false, 0, buffer);
            float a = ((s.color >>> 24) & 0xFF) / 255f;
            float r = ((s.color >>> 16) & 0xFF) / 255f;
            float g = ((s.color >>> 8) & 0xFF) / 255f;
            float bch = (s.color & 0xFF) / 255f;
            GLES20.glUniform4f(colorHandle, r, g, bch, a == 0 ? 1f : a);
            GLES20.glUniformMatrix4fv(mvpHandle, 1, false, vpMatrix, 0);
            GLES20.glDrawArrays(GLES20.GL_LINE_STRIP, 0, s.points.size());
        }
        GLES20.glDisableVertexAttribArray(positionHandle);
    }

    private FloatBuffer toBuffer(List<float[]> points) {
        ByteBuffer bb = ByteBuffer.allocateDirect(points.size() * 3 * 4);
        bb.order(ByteOrder.nativeOrder());
        FloatBuffer fb = bb.asFloatBuffer();
        for (float[] p : points) fb.put(p);
        fb.position(0);
        return fb;
    }
}
