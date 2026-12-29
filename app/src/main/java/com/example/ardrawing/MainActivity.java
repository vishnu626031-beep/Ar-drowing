package com.example.ardrawing;

import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.ComponentActivity;

import com.example.ardrawing.ar.ArActivity;
import com.example.ardrawing.trace.TraceActivity;
import com.google.ar.core.ArCoreApk;

// The app's entry screen: a plain, uncluttered choice between the two
// drawing modes. Nothing here draws anything itself.
public class MainActivity extends ComponentActivity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Palette.BG);
        root.setPadding(dp(24), dp(64), dp(24), dp(24));

        TextView title = new TextView(this);
        title.setText("AR Canvas");
        title.setTextColor(Palette.TEXT_PRIMARY);
        title.setTextSize(28);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Choose how you want to draw");
        subtitle.setTextColor(Palette.TEXT_SECONDARY);
        subtitle.setTextSize(14);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = dp(6);
        subLp.bottomMargin = dp(32);
        root.addView(subtitle, subLp);

        root.addView(card("Trace Draw", "Draw over your camera feed in 2D",
                () -> startActivity(new Intent(this, TraceActivity.class))));
        root.addView(spacer(dp(16)));

        // ARCore availability is a per-device hardware/software check, not
        // something that can be fixed by this app. If the device can never
        // support it, the card is disabled so the user isn't sent to the
        // Play Store for an install that will never succeed.
        ArCoreApk.Availability arAvailability = ArCoreApk.getInstance().checkAvailability(this);
        boolean arSupported = arAvailability.isSupported() || arAvailability.isTransient();
        if (arSupported) {
            root.addView(card("AR Draw", "Anchor strokes in real 3D space",
                    () -> startActivity(new Intent(this, ArActivity.class))));
        } else {
            root.addView(disabledCard("AR Draw", "Not supported on this device"));
        }

        setContentView(root);
    }

    private View spacer(int h) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(0, h));
        return v;
    }

    private View card(String name, String desc, Runnable onClick) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ripple.flat(Palette.SURFACE, dp(18)));
        card.setPadding(dp(20), dp(20), dp(20), dp(20));
        card.setClickable(true);
        card.setFocusable(true);
        card.setOnClickListener(v -> onClick.run());

        TextView t = new TextView(this);
        t.setText(name);
        t.setTextColor(Palette.TEXT_PRIMARY);
        t.setTextSize(18);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(t);

        TextView d = new TextView(this);
        d.setText(desc);
        d.setTextColor(Palette.TEXT_SECONDARY);
        d.setTextSize(13);
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        dLp.topMargin = dp(6);
        card.addView(d, dLp);

        return card;
    }

    private View disabledCard(String name, String desc) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Palette.pill(0xFF141416, dp(18)));
        card.setPadding(dp(20), dp(20), dp(20), dp(20));
        card.setAlpha(0.55f);

        TextView t = new TextView(this);
        t.setText(name);
        t.setTextColor(Palette.TEXT_SECONDARY);
        t.setTextSize(18);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(t);

        TextView d = new TextView(this);
        d.setText(desc);
        d.setTextColor(Palette.TEXT_SECONDARY);
        d.setTextSize(13);
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        dLp.topMargin = dp(6);
        card.addView(d, dLp);

        return card;
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }
}
