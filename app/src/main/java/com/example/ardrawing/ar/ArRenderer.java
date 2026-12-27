package com.example.ardrawing.ar;

import android.opengl.GLES20;
import android.opengl.GLSurfaceView;

import com.google.ar.core.Camera;
import com.google.ar.core.Frame;
import com.google.ar.core.HitResult;
import com.google.ar.core.Pose;
import com.google.ar.core.Session;
import com.google.ar.core.TrackingState;
import com.google.ar.core.exceptions.CameraNotAvailableException;

import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

// Drives one GL frame: feeds the camera image to ARCore, hit-tests queued
// touch points against detected surfaces, and asks LineRenderer to draw.
class ArRenderer implements GLSurfaceView.Renderer {
    private volatile Session session;
    private BackgroundRenderer backgroundRenderer;
    private LineRenderer lineRenderer;

    private final ConcurrentLinkedQueue<float[]> touchQueue = new ConcurrentLinkedQueue<>();
    private volatile boolean strokeStartPending = false;
    private volatile boolean strokeEndPending = false;
    private volatile int currentColor = 0xFFFFFFFF;

    void setSession(Session session) { this.session = session; }
    void beginStroke() { strokeStartPending = true; }
    void endStroke() { strokeEndPending = true; }
    void queueTouch(float x, float y) { touchQueue.add(new float[]{x, y}); }
    void setColor(int color) { currentColor = color; }
    void clear() { if (lineRenderer != null) lineRenderer.clear(); }

    @Override
    public void onSurfaceCreated(GL10 gl, EGLConfig config) {
        GLES20.glClearColor(0f, 0f, 0f, 1f);
        backgroundRenderer = new BackgroundRenderer();
        backgroundRenderer.createOnGlThread();
        lineRenderer = new LineRenderer();
        lineRenderer.createOnGlThread();
        Session s = session;
        if (s != null) s.setCameraTextureName(backgroundRenderer.getTextureId());
    }

    @Override
    public void onSurfaceChanged(GL10 gl, int width, int height) {
        GLES20.glViewport(0, 0, width, height);
        Session s = session;
        if (s != null) s.setDisplayGeometry(0, width, height);
    }

    @Override
    public void onDrawFrame(GL10 gl) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
        Session s = session;
        if (s == null || backgroundRenderer == null) return;
        s.setCameraTextureName(backgroundRenderer.getTextureId());

        Frame frame;
        try {
            frame = s.update();
        } catch (CameraNotAvailableException e) {
            return;
        }
        Camera camera = frame.getCamera();
        backgroundRenderer.draw(frame);

        if (camera.getTrackingState() != TrackingState.TRACKING) {
            return;
        }

        float[] viewMatrix = new float[16];
        float[] projMatrix = new float[16];
        camera.getViewMatrix(viewMatrix, 0);
        camera.getProjectionMatrix(projMatrix, 0, 0.05f, 50f);

        float[] touch;
        while ((touch = touchQueue.poll()) != null) {
            List<HitResult> hits = frame.hitTest(touch[0], touch[1]);
            if (!hits.isEmpty()) {
                Pose pose = hits.get(0).getHitPose();
                float[] point = {pose.tx(), pose.ty(), pose.tz()};
                if (strokeStartPending) {
                    lineRenderer.beginStroke(point, currentColor);
                    strokeStartPending = false;
                } else {
                    lineRenderer.addPoint(point);
                }
            }
        }
        if (strokeEndPending) {
            lineRenderer.endStroke();
            strokeEndPending = false;
        }

        lineRenderer.draw(viewMatrix, projMatrix);
    }
}
