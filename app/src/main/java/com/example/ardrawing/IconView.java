package com.example.ardrawing;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

// Simple hand-drawn flat icons (no emoji, no external image assets) so the
// toolbar looks like a real app rather than placeholder text.
public class IconView extends View {
    public enum Glyph { UNDO, REDO, BRUSH, ERASER, CLEAR, CAMERA, SAVE, BACK }

    private final Glyph glyph;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public IconView(Context c, Glyph glyph) {
        super(c);
        this.glyph = glyph;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(2f));
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setColor(Palette.TEXT_PRIMARY);
    }

    private float dp(float v) { return v * getResources().getDisplayMetrics().density; }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        float cx = w / 2f, cy = h / 2f;
        float r = Math.min(w, h) * 0.26f;
        switch (glyph) {
            case UNDO: {
                RectF oval = new RectF(cx - r, cy - r, cx + r, cy + r);
                canvas.drawArc(oval, 120, 240, false, paint);
                Path arrow = new Path();
                float ax = cx - r * 0.85f, ay = cy - r * 0.5f;
                arrow.moveTo(ax, ay);
                arrow.lineTo(ax - dp(5), ay - dp(4));
                arrow.moveTo(ax, ay);
                arrow.lineTo(ax + dp(1), ay - dp(7));
                canvas.drawPath(arrow, paint);
                break;
            }
            case REDO: {
                RectF oval = new RectF(cx - r, cy - r, cx + r, cy + r);
                canvas.drawArc(oval, -60, 240, false, paint);
                Path arrow = new Path();
                float ax = cx + r * 0.85f, ay = cy - r * 0.5f;
                arrow.moveTo(ax, ay);
                arrow.lineTo(ax + dp(5), ay - dp(4));
                arrow.moveTo(ax, ay);
                arrow.lineTo(ax - dp(1), ay - dp(7));
                canvas.drawPath(arrow, paint);
                break;
            }
            case BRUSH: {
                canvas.drawCircle(cx, cy, r * 0.75f, paint);
                break;
            }
            case ERASER: {
                RectF rect = new RectF(cx - r, cy - r * 0.55f, cx + r, cy + r * 0.55f);
                canvas.drawRoundRect(rect, dp(3), dp(3), paint);
                break;
            }
            case CLEAR: {
                canvas.drawRoundRect(cx - r * 0.7f, cy - r * 0.15f, cx + r * 0.7f, cy + r, dp(3), dp(3), paint);
                canvas.drawLine(cx - r, cy - r * 0.35f, cx + r, cy - r * 0.35f, paint);
                canvas.drawLine(cx - r * 0.3f, cy - r * 0.35f, cx - r * 0.3f, cy - r * 0.7f, paint);
                canvas.drawLine(cx + r * 0.3f, cy - r * 0.35f, cx + r * 0.3f, cy - r * 0.7f, paint);
                break;
            }
            case CAMERA: {
                RectF body = new RectF(cx - r, cy - r * 0.55f, cx + r, cy + r * 0.55f);
                canvas.drawRoundRect(body, dp(3), dp(3), paint);
                canvas.drawCircle(cx, cy, r * 0.4f, paint);
                canvas.drawRect(cx - r * 0.28f, cy - r - dp(3), cx + r * 0.28f, cy - r * 0.55f, paint);
                break;
            }
            case SAVE: {
                canvas.drawLine(cx, cy - r, cx, cy + r * 0.35f, paint);
                Path arrow = new Path();
                arrow.moveTo(cx - r * 0.5f, cy - dp(2));
                arrow.lineTo(cx, cy + r * 0.35f);
                arrow.lineTo(cx + r * 0.5f, cy - dp(2));
                canvas.drawPath(arrow, paint);
                canvas.drawLine(cx - r, cy + r, cx + r, cy + r, paint);
                break;
            }
            case BACK: {
                Path p = new Path();
                p.moveTo(cx + r * 0.5f, cy - r);
                p.lineTo(cx - r * 0.5f, cy);
                p.lineTo(cx + r * 0.5f, cy + r);
                canvas.drawPath(p, paint);
                break;
            }
        }
    }
}
