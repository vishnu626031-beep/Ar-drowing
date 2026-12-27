package com.example.ardrawing;

import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;

// A small helper for a rounded, tappable surface with a visible ripple -
// used for every icon button and card so taps feel responsive.
public final class Ripple {
    private Ripple() {}

    public static Drawable flat(int backgroundColor, float cornerRadiusPx) {
        GradientDrawable mask = new GradientDrawable();
        mask.setShape(GradientDrawable.RECTANGLE);
        mask.setCornerRadius(cornerRadiusPx);
        mask.setColor(0xFFFFFFFF);

        GradientDrawable content = new GradientDrawable();
        content.setShape(GradientDrawable.RECTANGLE);
        content.setCornerRadius(cornerRadiusPx);
        content.setColor(backgroundColor);

        return new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), content, mask);
    }
}
