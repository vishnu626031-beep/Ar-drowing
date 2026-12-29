package com.example.ardrawing.ar;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.ComponentActivity;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.example.ardrawing.IconView;
import com.example.ardrawing.Palette;
import com.example.ardrawing.Ripple;
import com.google.common.util.concurrent.ListenableFuture;

// Works on any phone with a camera and a rotation sensor - no ARCore
// needed. Strokes are locked to a direction in space using the phone's
// compass/gyroscope, so they stay roughly in place as you tilt and pan.
// They will NOT stay in place if you walk - that kind of full positional
// tracking is what ARCore adds. This is the automatic fallback for
// phones ARCore doesn't support.
public class SensorArActivity extends ComponentActivity implements SensorEventListener {
    private static final int REQ_CAMERA = 30;
    private static final int[] SWATCHES = {
            0xFFFFFFFF, 0xFFFF3B30, 0xFFFFD60A, 0xFF34C759, 0xFF0A84FF, 0xFFBF5AF2
    };

    private SensorManager sensorManager;
    private Sensor rotationSensor;
    private PreviewView previewView;
    private SensorDrawView drawView;
    private ProcessCameraProvider cameraProvider;

    private final float[] rotationMatrix = new float[9];
    private final float[] remappedMatrix = new float[9];
    private final float[] orientation = new float[3];

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        sensorManager = (SensorManager) getSystemService(SENSOR_SERVICE);
        rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Palette.BG);

        previewView = new PreviewView(this);
        previewView.setImplementationMode(PreviewView.ImplementationMode.COMPATIBLE);
        root.addView(previewView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        drawView = new SensorDrawView(this);
        drawView.setColor(SWATCHES[1]);
        root.addView(drawView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        if (rotationSensor == null) {
            TextView warn = new TextView(this);
            warn.setText("No orientation sensor found - strokes will stay on screen, not in space");
            warn.setTextColor(Palette.TEXT_PRIMARY);
            warn.setBackground(Palette.pill(0xCC1C1C1E, dp(14)));
            warn.setPadding(dp(14), dp(10), dp(14), dp(10));
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
            lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
            lp.topMargin = dp(40);
            root.addView(warn, lp);
        }

        root.addView(buildBar());
        setContentView(root);
        requestCameraThenStart();
    }

    private View buildBar() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        row.setBackground(Palette.pill(0xE01B1B1F, dp(28)));
        row.setPadding(dp(10), dp(8), dp(10), dp(8));

        row.addView(iconButton(IconView.Glyph.BACK, this::finish));
        row.addView(iconButton(IconView.Glyph.UNDO, () -> { if (!drawView.undo()) toast("Nothing to undo"); }));
        row.addView(iconButton(IconView.Glyph.REDO, () -> { if (!drawView.redo()) toast("Nothing to redo"); }));
        for (int c : SWATCHES) row.addView(swatch(c));
        row.addView(iconButton(IconView.Glyph.CLEAR, () -> drawView.clear()));

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        lp.bottomMargin = dp(28);
        row.setLayoutParams(lp);
        return row;
    }

    private View iconButton(IconView.Glyph glyph, Runnable action) {
        IconView icon = new IconView(this, glyph);
        int size = dp(40);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
        lp.setMargins(dp(3), 0, dp(3), 0);
        icon.setLayoutParams(lp);
        icon.setBackground(Ripple.flat(Color.TRANSPARENT, dp(20)));
        icon.setClickable(true);
        icon.setOnClickListener(v -> action.run());
        return icon;
    }

    private View swatch(int color) {
        View dot = new View(this);
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(color);
        d.setStroke(dp(1), 0x55FFFFFF);
        dot.setBackground(d);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(24), dp(24));
        lp.setMargins(dp(3), 0, dp(3), 0);
        dot.setLayoutParams(lp);
        dot.setOnClickListener(v -> drawView.setColor(color));
        return dot;
    }

    private void requestCameraThenStart() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.CAMERA}, REQ_CAMERA);
        } else {
            startCamera();
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        if (code == REQ_CAMERA) {
            if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
                startCamera();
            } else {
                toast("Camera permission denied");
                finish();
            }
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
            } catch (Exception e) {
                toast("Camera unavailable");
            }
        }, ContextCompat.getMainExecutor(this));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (rotationSensor != null) {
            sensorManager.registerListener(this, rotationSensor, SensorManager.SENSOR_DELAY_GAME);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        sensorManager.unregisterListener(this);
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values);
        SensorManager.remapCoordinateSystem(rotationMatrix, SensorManager.AXIS_X, SensorManager.AXIS_Z, remappedMatrix);
        SensorManager.getOrientation(remappedMatrix, orientation);
        drawView.updateOrientation(orientation[0], orientation[1]);
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {}

    private void toast(String msg) { Toast.makeText(this, msg, Toast.LENGTH_SHORT).show(); }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }
}
