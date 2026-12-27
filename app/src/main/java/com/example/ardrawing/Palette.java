package com.example.ardrawing;

import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;

// Shared colours and a plain rounded-rectangle background used across all
// three screens, so the app looks consistent everywhere.
public final class Palette {
    private Palette() {}

    public static final int BG = 0xFF0E0E10;
    public static final int SURFACE = 0xFF1B1B1F;
    public static final int ACCENT = 0xFF6C6CF5;
    public static final int TEXT_PRIMARY = 0xFFF5F5F7;
    public static final int TEXT_SECONDARY = 0xFFA0A0AA;

    public static Drawable pill(int color, float radiusPx) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setCornerRadius(radiusPx);
        d.setColor(color);
        return d;
    }
}
