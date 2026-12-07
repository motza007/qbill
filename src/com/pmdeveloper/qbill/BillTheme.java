package com.pmdeveloper.qbill;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Build;
import android.view.MotionEvent;
import android.view.View;

/**
 * Matcha-Mint & Tangerine Bistro Aurora 2.5D Satin Slab Liquid Glass Design Tokens for QBill:
 * Translucent frosted cards + sleek 2.5D satin slab buttons (2dp bevel underside, whisper top sheen,
 * refined soft contact shadow — zero puffy glare or hard borders).
 */
public final class BillTheme {
    private static final String PREFS = "qbill_theme_prefs";
    private static final String KEY_LIGHT = "is_light_mode";

    public static final int DARK_BG = Color.parseColor("#0A1410");
    public static final int LIGHT_BG = Color.parseColor("#F3FAF6");

    public static final int DARK_TEXT = Color.parseColor("#F4FBF7");
    public static final int LIGHT_TEXT = Color.parseColor("#132A20");
    public static final int DARK_MUTED = Color.parseColor("#A7C9BA");
    public static final int LIGHT_MUTED = Color.parseColor("#547566");

    public static final int ACCENT_EMERALD = Color.parseColor("#10B981");
    public static final int ACCENT_TEAL = Color.parseColor("#0D9488");
    public static final int ACCENT_TANGERINE = Color.parseColor("#F97316");

    private BillTheme() {}

    public static boolean isLight(Context ctx) {
        if (ctx == null) return true;
        return ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getBoolean(KEY_LIGHT, true);
    }

    public static void toggleTheme(Context ctx) {
        if (ctx == null) return;
        boolean next = !isLight(ctx);
        ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putBoolean(KEY_LIGHT, next).apply();
    }

    public static int dp(Context ctx, int value) {
        return Math.round(value * ctx.getResources().getDisplayMetrics().density);
    }

    public static int bg(boolean light) { return light ? LIGHT_BG : DARK_BG; }
    public static int textPrimary(boolean light) { return light ? LIGHT_TEXT : DARK_TEXT; }
    public static int textMuted(boolean light) { return light ? LIGHT_MUTED : DARK_MUTED; }
    public static int primary(boolean light) { return light ? Color.parseColor("#059669") : Color.parseColor("#34D399"); }
    public static int tangerine(boolean light) { return light ? Color.parseColor("#EA580C") : Color.parseColor("#FB923C"); }

    private static Drawable smoothLayered(
            Context ctx, int radiusDp, GradientDrawable.Orientation orient,
            int[] bodyColors, int sheenTopColor, int sheenMidColor) {
        float r = dp(ctx, radiusDp);
        GradientDrawable base = new GradientDrawable(orient, bodyColors);
        base.setCornerRadius(r);

        GradientDrawable sheen = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{ sheenTopColor, sheenMidColor, Color.TRANSPARENT });
        sheen.setCornerRadius(r);
        return new LayerDrawable(new Drawable[]{ base, sheen });
    }

    private static Drawable slabButton25D(
            Context ctx, int radiusDp, GradientDrawable.Orientation orient,
            int[] faceColors, int bevelColor, int sheenTopColor) {
        float r = dp(ctx, radiusDp);
        int lip = Math.max(2, dp(ctx, 2));

        GradientDrawable bevel = new GradientDrawable();
        bevel.setColor(bevelColor);
        bevel.setCornerRadius(r);

        GradientDrawable face = new GradientDrawable(orient, faceColors);
        face.setCornerRadius(r);

        GradientDrawable topEdge = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{ sheenTopColor, Color.TRANSPARENT, Color.TRANSPARENT });
        topEdge.setCornerRadius(r);

        LayerDrawable ld = new LayerDrawable(new Drawable[]{ bevel, face, topEdge });
        ld.setLayerInset(1, 0, 0, 0, lip);
        ld.setLayerInset(2, 0, 0, 0, lip);
        return ld;
    }

    public static Drawable glassSurface(Context ctx, int radiusDp, boolean light) {
        int r = Math.max(radiusDp, 24);
        int[] fills = light
                ? new int[]{ Color.parseColor("#A8FFFFFF"), Color.parseColor("#7EF2FCF7"), Color.parseColor("#68E8F8F0") }
                : new int[]{ Color.parseColor("#A8162620"), Color.parseColor("#88101C18"), Color.parseColor("#740B1411") };
        int sheenTop = light ? Color.parseColor("#48FFFFFF") : Color.parseColor("#24FFFFFF");
        int sheenMid = light ? Color.parseColor("#0AFFFFFF") : Color.parseColor("#08FFFFFF");
        return smoothLayered(ctx, r, GradientDrawable.Orientation.TOP_BOTTOM, fills, sheenTop, sheenMid);
    }

    public static void applyGlassDepth(View v, int radiusDp, boolean light, int elevationDp) {
        v.setBackground(glassSurface(v.getContext(), radiusDp, light));
        v.setElevation(dp(v.getContext(), Math.max(8, elevationDp)));
        if (Build.VERSION.SDK_INT >= 28) {
            int sc = light ? Color.parseColor("#480D9488") : Color.parseColor("#8800000A");
            v.setOutlineAmbientShadowColor(sc);
            v.setOutlineSpotShadowColor(sc);
        }
    }

    public static void applyButtonDepth(View v, boolean primary, boolean light) {
        v.setElevation(dp(v.getContext(), primary ? 8 : 5));
        if (Build.VERSION.SDK_INT >= 28) {
            int sc = primary
                    ? Color.parseColor("#54059669")
                    : (light ? Color.parseColor("#380D9488") : Color.parseColor("#66000010"));
            v.setOutlineAmbientShadowColor(sc);
            v.setOutlineSpotShadowColor(sc);
        }
    }

    public static void attachPressScale(View v) {
        v.setOnTouchListener((view, ev) -> {
            int act = ev.getActionMasked();
            if (act == MotionEvent.ACTION_DOWN) {
                view.animate().translationY(dp(view.getContext(), 1)).scaleX(0.985f).scaleY(0.985f).setDuration(80).start();
            } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
                view.animate().translationY(0f).scaleX(1f).scaleY(1f).setDuration(140).start();
            }
            return false;
        });
    }

    public static Drawable modalSurface(Context ctx, int radiusDp, boolean light) {
        int[] fills = light
                ? new int[]{ Color.parseColor("#F5FFFFFF"), Color.parseColor("#EDF3FAF6"), Color.parseColor("#E6E6F4EE") }
                : new int[]{ Color.parseColor("#F413221C"), Color.parseColor("#EE0E1A15"), Color.parseColor("#E80A130F") };
        int sheenTop = light ? Color.parseColor("#48FFFFFF") : Color.parseColor("#24FFFFFF");
        int sheenMid = light ? Color.parseColor("#0AFFFFFF") : Color.parseColor("#08FFFFFF");
        return smoothLayered(ctx, Math.max(radiusDp, 26), GradientDrawable.Orientation.TOP_BOTTOM, fills, sheenTop, sheenMid);
    }

    public static GradientDrawable modalInput(Context ctx, int radiusDp, boolean light) {
        GradientDrawable gd = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                light
                        ? new int[]{ Color.parseColor("#E7F7EF"), Color.parseColor("#F4FBF8") }
                        : new int[]{ Color.parseColor("#EE162A22"), Color.parseColor("#EE1E362C") });
        gd.setCornerRadius(dp(ctx, radiusDp));
        return gd;
    }

    /** Sleek 2.5D Matcha-Emerald -> Deep Teal CTA slab button. */
    public static Drawable luminousPill(Context ctx, int radiusDp) {
        int[] fills = new int[]{ Color.parseColor("#10B981"), Color.parseColor("#0D9488") };
        return slabButton25D(ctx, Math.max(radiusDp, 20), GradientDrawable.Orientation.TL_BR,
                fills, Color.parseColor("#066A5E"), Color.parseColor("#2CFFFFFF"));
    }

    public static Drawable solidPill(Context ctx, int radiusDp, int fillColor) {
        int bevel = Color.argb(255,
                Math.max(0, Color.red(fillColor) - 36),
                Math.max(0, Color.green(fillColor) - 36),
                Math.max(0, Color.blue(fillColor) - 28));
        return slabButton25D(ctx, Math.max(radiusDp, 20), GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{ fillColor, fillColor }, bevel, Color.parseColor("#28FFFFFF"));
    }

    public static Drawable mutedPill(Context ctx, int radiusDp, boolean light) {
        int[] fills = light
                ? new int[]{ Color.parseColor("#E6FFFFFF"), Color.parseColor("#D6EAF9F1") }
                : new int[]{ Color.parseColor("#D01D332A"), Color.parseColor("#C214261F") };
        int bevel = light ? Color.parseColor("#B6DFCA") : Color.parseColor("#0B1813");
        int sheen = light ? Color.parseColor("#38FFFFFF") : Color.parseColor("#20FFFFFF");
        return slabButton25D(ctx, Math.max(radiusDp, 20), GradientDrawable.Orientation.TOP_BOTTOM,
                fills, bevel, sheen);
    }
}
