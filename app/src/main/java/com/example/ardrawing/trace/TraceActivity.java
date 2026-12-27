package com.example.ardrawing.trace;

import android.Manifest;
import android.content.ContentValues;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.activity.ComponentActivity;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.example.ardrawing.DrawView;
import com.example.ardrawing.IconView;
import com.example.ardrawing.Palette;
import com.example.ardrawing.Ripple;
import com.google.common.util.concurrent.ListenableFuture;

import java.io.OutputStream;

// 2D drawing over a live camera feed: lines stay fixed to the screen, not
// to the real world. Simpler and more reliable than true AR, good for
// quick sketches or tracing something the camera is pointed at.
public class TraceActivity extends ComponentActivity {
    private static final int REQ_CAMERA = 11;
    private static final int[] SWATCHES = {
            0xFFFFFFFF, 0xFF1A1A1A, 0xFFFF3B30, 0xFFFF9500,
            0xFFFFD60A, 0xFF34C759, 0xFF0A84FF, 0xFFBF5AF2
    };
    private static final float[] SIZES = {6f, 14f, 24f};

    private FrameLayout root;
    private PreviewView previewView;
    private DrawView drawView;
    private ProcessCameraProvider cameraProvider;
    private boolean cameraOn = false;
    private int sizeIndex = 1;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        root = new FrameLayout(this);
        root.setBackgroundColor(Palette.BG);

        previewView = new PreviewView(this);
        previewView.setImplementationMode(PreviewView.ImplementationMode.COMPATIBLE);
        previewView.setVisibility(View.INVISIBLE);
        root.addView(previewView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        drawView = new DrawView(this);
        drawView.setColor(SWATCHES[2]);
        drawView.setWidth(SIZES[sizeIndex]);
        root.addView(drawView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        root.addView(buildTopBar());
        root.addView(buildBottomBar());

        setContentView(root);
    }

    private LinearLayout pill() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        row.setBackground(Palette.pill(0xE01B1B1F, dp(28)));
        row.setPadding(dp(10), dp(8), dp(10), dp(8));
        return row;
    }

    private View buildTopBar() {
        LinearLayout row = pill();
        row.addView(iconButton(IconView.Glyph.BACK, this::finish));
        row.addView(spacerView(dp(6)));
        for (int c : SWATCHES) row.addView(swatch(c));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        lp.topMargin = dp(40);
        row.setLayoutParams(lp);
        return row;
    }

    private View spacerView(int w) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(w, 1));
        return v;
    }

    private View swatch(int color) {
        View dot = new View(this);
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(color);
        d.setStroke(dp(1), 0x40FFFFFF);
        dot.setBackground(d);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(28), dp(28));
        lp.setMargins(dp(4), 0, dp(4), 0);
        dot.setLayoutParams(lp);
        dot.setOnClickListener(v -> drawView.setColor(color));
        return dot;
    }

    private View buildBottomBar() {
        LinearLayout row = pill();
        row.addView(iconButton(IconView.Glyph.UNDO, () -> { if (!drawView.undo()) toast("Nothing to undo"); }));
        row.addView(iconButton(IconView.Glyph.REDO, () -> { if (!drawView.redo()) toast("Nothing to redo"); }));
        row.addView(iconButton(IconView.Glyph.BRUSH, this::cycleSize));
        row.addView(iconButton(IconView.Glyph.ERASER, () -> { drawView.setEraser(true); toast("Eraser on"); }));
        row.addView(iconButton(IconView.Glyph.CLEAR, () -> drawView.clear()));
        row.addView(iconButton(IconView.Glyph.CAMERA, this::toggleCamera));
        row.addView(iconButton(IconView.Glyph.SAVE, this::saveImage));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        lp.bottomMargin = dp(28);
        row.setLayoutParams(lp);
        return row;
    }

    private View iconButton(IconView.Glyph glyph, Runnable action) {
        IconView icon = new IconView(this, glyph);
        int size = dp(44);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
        lp.setMargins(dp(3), 0, dp(3), 0);
        icon.setLayoutParams(lp);
        icon.setBackground(Ripple.flat(Color.TRANSPARENT, dp(22)));
        icon.setClickable(true);
        icon.setFocusable(true);
        icon.setOnClickListener(v -> action.run());
        return icon;
    }

    private void cycleSize() {
        sizeIndex = (sizeIndex + 1) % SIZES.length;
        drawView.setWidth(SIZES[sizeIndex]);
        drawView.setEraser(false);
        toast("Brush: " + (sizeIndex == 0 ? "Small" : sizeIndex == 1 ? "Medium" : "Large"));
    }

    private void toggleCamera() {
        if (!cameraOn) {
            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.CAMERA}, REQ_CAMERA);
                return;
            }
            startCamera();
        } else {
            if (cameraProvider != null) cameraProvider.unbindAll();
            previewView.setVisibility(View.INVISIBLE);
            cameraOn = false;
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        if (code == REQ_CAMERA && results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        } else if (code == REQ_CAMERA) {
            toast("Camera permission denied");
        }
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> future = ProcessCameraProvider.getInstance(this);
        future.addListener(() -> {
            try {
                cameraProvider = future.get();
                Preview preview = new Preview.Builder().build();
                preview.setSurfaceProvider(previewView.getSurfaceProvider());
                cameraProvider.unbindAll();
                cameraProvider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, preview);
                previewView.setVisibility(View.VISIBLE);
                cameraOn = true;
            } catch (Exception e) {
                toast("Camera unavailable");
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void saveImage() {
        Bitmap bmp = Bitmap.createBitmap(root.getWidth(), root.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        root.draw(canvas);
        ContentValues values = new ContentValues();
        values.put(MediaStore.Images.Media.DISPLAY_NAME, "ar_drawing_" + System.currentTimeMillis() + ".png");
        values.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
        values.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/ARDrawing");
        Uri uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
        if (uri == null) { toast("Save failed"); return; }
        try (OutputStream out = getContentResolver().openOutputStream(uri)) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
            toast("Saved to gallery");
        } catch (Exception e) {
            toast("Save failed");
        }
    }

    private void toast(String msg) { Toast.makeText(this, msg, Toast.LENGTH_SHORT).show(); }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }
}
