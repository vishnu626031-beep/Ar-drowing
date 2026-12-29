package com.example.ardrawing.ar;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

// Draws orientation-locked strokes: each point is stored as a (yaw, pitch)
// angle rather than a screen position, then reprojected every frame using
// the phone's current orientation. This gives an AR-like "strokes stay
// pointed at the same spot" feel using only the compass/gyroscope sensor -
// no ARCore, no positional tracking. Walking sideways is NOT reflected,
// only rotation is - the trade-off for working on every phone.
public class SensorDrawView extends View {
    private static class Point {
        final float yaw, pitch;
        Point(float y, float p) { yaw = y; pitch = p; }
    }

    private static class Stroke {
        final List<Point> points = new ArrayList<>();
        final int color;
        final float width;
        Stroke(int c, float w) { color = c; width = w; }
    }

    private final List<Stroke> strokes = new ArrayList<>();
    private final List<Stroke> redoStack = new ArrayList<>();
    private Stroke current;
    private int color = Color.RED;
    private float strokeWidth = 14f;

    private float currentYaw = 0f;
    private float currentPitch = 0f;
    private static final float HFOV_DEGREES = 67f; // rough guess at the back camera's field of view
    private float focalPx = 0f;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public SensorDrawView(Context c) {
        super(c);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
    }

    public void setColor(int c) { color = c; }
    public void setWidth(float w) { strokeWidth = w; }

    public boolean undo() {
        if (strokes.isEmpty()) return false;
        redoStack.add(strokes.remove(strokes.size() - 1));
        invalidate();
        return true;
    }

    public boolean redo() {
        if (redoStack.isEmpty()) return false;
        strokes.add(redoStack.remove(redoStack.size() - 1));
        invalidate();
        return true;
    }

    public void clear() {
        strokes.clear();
        redoStack.clear();
        invalidate();
    }

    // Called whenever a fresh sensor reading arrives.
    void updateOrientation(float yaw, float pitch) {
        currentYaw = yaw;
        currentPitch = pitch;
        invalidate();
    }

    private void ensureFocal() {
        if (focalPx == 0f && getWidth() > 0) {
            focalPx = (getWidth() / 2f) / (float) Math.tan(Math.toRadians(HFOV_DEGREES / 2f));
        }
    }

    private float wrapAngle(float a) {
        while (a > Math.PI) a -= 2 * Math.PI;
        while (a < -Math.PI) a += 2 * Math.PI;
        return a;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        ensureFocal();
        if (focalPx == 0f) return true;
        float sx = event.getX(), sy = event.getY();
        float dx = sx - getWidth() / 2f;
        float dy = sy - getHeight() / 2f;
        float yawOffset = (float) Math.atan2(dx, focalPx);
        float pitchOffset = (float) Math.atan2(dy, focalPx);
        float worldYaw = wrapAngle(currentYaw + yawOffset);
        float worldPitch = currentPitch + pitchOffset;

        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
                current = new Stroke(color, strokeWidth);
                current.points.add(new Point(worldYaw, worldPitch));
                strokes.add(current);
                redoStack.clear();
                break;
            case MotionEvent.ACTION_MOVE:
                if (current != null) current.points.add(new Point(worldYaw, worldPitch));
                break;
            case MotionEvent.ACTION_UP:
                current = null;
                break;
            default:
                return false;
        }
        invalidate();
        return true;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        ensureFocal();
        if (focalPx == 0f) return;
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        float maxAngle = (float) Math.toRadians(80);

        for (Stroke s : strokes) {
            paint.setColor(s.color);
            paint.setStrokeWidth(s.width);
            Float prevX = null, prevY = null;
            for (Point p : s.points) {
                float dYaw = wrapAngle(p.yaw - currentYaw);
                float dPitch = p.pitch - currentPitch;
                if (Math.abs(dYaw) > maxAngle || Math.abs(dPitch) > maxAngle) {
                    prevX = null;
                    prevY = null; // break the line when a point rotates out of view
                    continue;
                }
                float x = cx + focalPx * (float) Math.tan(dYaw);
                float y = cy + focalPx * (float) Math.tan(dPitch);
                if (prevX != null) {
                    canvas.drawLine(prevX, prevY, x, y, paint);
                }
                prevX = x;
                prevY = y;
            }
        }
    }
}
