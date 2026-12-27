package com.example.ardrawing.ar;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.opengl.GLSurfaceView;
import android.os.Bundle;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.ComponentActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.example.ardrawing.IconView;
import com.example.ardrawing.Palette;
import com.example.ardrawing.Ripple;
import com.google.ar.core.ArCoreApk;
import com.google.ar.core.Config;
import com.google.ar.core.Session;
import com.google.ar.core.exceptions.CameraNotAvailableException;
import com.google.ar.core.exceptions.UnavailableApkTooOldException;
import com.google.ar.core.exceptions.UnavailableArcoreNotInstalledException;
import com.google.ar.core.exceptions.UnavailableDeviceNotCompatibleException;
import com.google.ar.core.exceptions.UnavailableSdkTooOldException;
import com.google.ar.core.exceptions.UnavailableUserDeclinedInstallationException;

// Real ARCore mode: strokes are placed by hit-testing against detected
// surfaces, so they stay fixed in the room rather than on the screen.
// This has not been run on a real device - compiling cleanly only proves
// the code is well-formed, not that drawing looks right in practice.
public class ArActivity extends ComponentActivity {
    private static final int REQ_CAMERA = 20;

    private Session session;
    private GLSurfaceView glView;
    private ArRenderer renderer;
    private boolean installRequested = false;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Palette.BG);

        glView = new GLSurfaceView(this);
        glView.setEGLContextClientVersion(2);
        glView.setPreserveEGLContextOnPause(true);
        renderer = new ArRenderer();
        glView.setRenderer(renderer);
        glView.setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);
        glView.setOnTouchListener((v, event) -> {
            switch (event.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    renderer.beginStroke();
                    renderer.queueTouch(event.getX(), event.getY());
                    break;
                case MotionEvent.ACTION_MOVE:
                    renderer.queueTouch(event.getX(), event.getY());
                    break;
                case MotionEvent.ACTION_UP:
                    renderer.endStroke();
                    break;
            }
            return true;
        });
        root.addView(glView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        TextView hint = new TextView(this);
        hint.setText("Move your phone slowly to find a surface, then draw");
        hint.setTextColor(Palette.TEXT_PRIMARY);
        hint.setBackground(Palette.pill(0xCC1C1C1E, dp(14)));
        hint.setPadding(dp(14), dp(10), dp(14), dp(10));
        FrameLayout.LayoutParams hintLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        hintLp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        hintLp.topMargin = dp(40);
        root.addView(hint, hintLp);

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
        row.addView(swatch(0xFFFFFFFF));
        row.addView(swatch(0xFFFF3B30));
        row.addView(swatch(0xFFFFD60A));
        row.addView(swatch(0xFF34C759));
        row.addView(swatch(0xFF0A84FF));
        row.addView(iconButton(IconView.Glyph.CLEAR, () -> renderer.clear()));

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
        lp.setMargins(dp(4), 0, dp(4), 0);
        icon.setLayoutParams(lp);
        icon.setBackground(Ripple.flat(Color.TRANSPARENT, dp(22)));
        icon.setClickable(true);
        icon.setFocusable(true);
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
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(28), dp(28));
        lp.setMargins(dp(4), 0, dp(4), 0);
        dot.setLayoutParams(lp);
        dot.setOnClickListener(v -> renderer.setColor(color));
        return dot;
    }

    private void requestCameraThenStart() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.CAMERA}, REQ_CAMERA);
        } else {
            tryCreateSession();
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        if (code == REQ_CAMERA) {
            if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
                tryCreateSession();
            } else {
                Toast.makeText(this, "Camera permission is required for AR", Toast.LENGTH_LONG).show();
                finish();
            }
        }
    }

    private void tryCreateSession() {
        if (session != null) return;
        try {
            ArCoreApk.InstallStatus status =
                    ArCoreApk.getInstance().requestInstall(this, !installRequested);
            if (status == ArCoreApk.InstallStatus.INSTALL_REQUESTED) {
                installRequested = true;
                return;
            }
            session = new Session(this);
            Config config = new Config(session);
            config.setFocusMode(Config.FocusMode.AUTO);
            config.setPlaneFindingMode(Config.PlaneFindingMode.HORIZONTAL_AND_VERTICAL);
            session.configure(config);
            renderer.setSession(session);
        } catch (UnavailableArcoreNotInstalledException | UnavailableUserDeclinedInstallationException e) {
            Toast.makeText(this, "ARCore needs to be installed from the Play Store", Toast.LENGTH_LONG).show();
            finish();
        } catch (UnavailableApkTooOldException | UnavailableSdkTooOldException e) {
            Toast.makeText(this, "Please update Google Play Services for AR", Toast.LENGTH_LONG).show();
            finish();
        } catch (UnavailableDeviceNotCompatibleException e) {
            Toast.makeText(this, "This device doesn't support AR", Toast.LENGTH_LONG).show();
            finish();
        } catch (Exception e) {
            Toast.makeText(this, "Could not start AR: " + e.getMessage(), Toast.LENGTH_LONG).show();
            finish();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (session == null) {
            tryCreateSession();
        } else {
            try {
                session.resume();
            } catch (CameraNotAvailableException e) {
                Toast.makeText(this, "Camera not available", Toast.LENGTH_LONG).show();
                finish();
                return;
            }
        }
        if (glView != null) glView.onResume();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (glView != null) glView.onPause();
        if (session != null) session.pause();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (session != null) session.close();
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }
}
