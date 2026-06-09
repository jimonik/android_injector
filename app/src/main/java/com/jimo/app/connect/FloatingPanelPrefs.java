package com.jimo.app.connect;

import android.content.Context;
import android.content.SharedPreferences;

public final class FloatingPanelPrefs {

    private static final String PREFS_NAME = "floating_panel";
    private static final String KEY_SCALE = "panel_scale";
    private static final String KEY_WIDTH_SCALE = "panel_width_scale";
    private static final String KEY_HEIGHT_SCALE = "panel_height_scale";

    public static final float MIN_SCALE = 0.55f;
    public static final float MAX_SCALE = 1.35f;
    public static final float DEFAULT_SCALE = 1.0f;

    public static final class PanelScale {
        public final float widthScale;
        public final float heightScale;

        public PanelScale(float widthScale, float heightScale) {
            this.widthScale = clamp(widthScale);
            this.heightScale = clamp(heightScale);
        }
    }

    private FloatingPanelPrefs() {
    }

    public static PanelScale getPanelScale(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        if (prefs.contains(KEY_WIDTH_SCALE) && prefs.contains(KEY_HEIGHT_SCALE)) {
            return new PanelScale(
                    prefs.getFloat(KEY_WIDTH_SCALE, DEFAULT_SCALE),
                    prefs.getFloat(KEY_HEIGHT_SCALE, DEFAULT_SCALE)
            );
        }
        float legacy = clamp(prefs.getFloat(KEY_SCALE, DEFAULT_SCALE));
        return new PanelScale(legacy, legacy);
    }

    public static void savePanelScale(Context context, float widthScale, float heightScale) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putFloat(KEY_WIDTH_SCALE, clamp(widthScale))
                .putFloat(KEY_HEIGHT_SCALE, clamp(heightScale))
                .apply();
    }

    public static float clamp(float scale) {
        return Math.max(MIN_SCALE, Math.min(MAX_SCALE, scale));
    }

    public static String formatScaleText(float widthScale, float heightScale) {
        int minPercent = Math.round(MIN_SCALE * 100);
        int w = Math.round(clamp(widthScale) * 100);
        int h = Math.round(clamp(heightScale) * 100);
        if (Math.abs(widthScale - heightScale) < 0.01f) {
            return w + "% · 最小" + minPercent + "%";
        }
        return "宽" + w + "% 高" + h + "% · 最小" + minPercent + "%";
    }
}
