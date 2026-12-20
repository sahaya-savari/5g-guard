package com.guard5g.ui;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import com.guard5g.R;
import com.guard5g.preferences.GuardPrefs;

/** Resolves Light/Dark/System theme, Material 3 tonal containers, semantic roles, and Android 12+ Dynamic Color. */
public final class ThemePalette {
    public final boolean dark;
    public final int paper;
    public final int surface;
    public final int surfaceContainer;
    public final int ink;
    public final int muted;
    public final int accent;
    public final int onAccent;
    public final int primaryContainer;
    public final int onPrimaryContainer;
    public final int hairline;
    public final int ok;
    public final int warning;
    public final int error;
    public final int errorContainer;

    private ThemePalette(boolean dark, int paper, int surface, int surfaceContainer,
                         int ink, int muted, int accent, int onAccent,
                         int primaryContainer, int onPrimaryContainer, int hairline,
                         int ok, int warning, int error, int errorContainer) {
        this.dark = dark;
        this.paper = paper;
        this.surface = surface;
        this.surfaceContainer = surfaceContainer;
        this.ink = ink;
        this.muted = muted;
        this.accent = accent;
        this.onAccent = onAccent;
        this.primaryContainer = primaryContainer;
        this.onPrimaryContainer = onPrimaryContainer;
        this.hairline = hairline;
        this.ok = ok;
        this.warning = warning;
        this.error = error;
        this.errorContainer = errorContainer;
    }

    public static ThemePalette resolve(Context context, int themeMode, boolean dynamicColor) {
        boolean systemDark = (context.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        boolean dark = themeMode == GuardPrefs.THEME_DARK
                || (themeMode == GuardPrefs.THEME_SYSTEM && systemDark);

        Configuration config = new Configuration(context.getResources().getConfiguration());
        config.uiMode = (config.uiMode & ~Configuration.UI_MODE_NIGHT_MASK)
                | (dark ? Configuration.UI_MODE_NIGHT_YES : Configuration.UI_MODE_NIGHT_NO);
        Context themed = context.createConfigurationContext(config);

        int paper = themed.getColor(R.color.guard_background);
        int surface = themed.getColor(R.color.guard_surface);
        int surfaceContainer = dark ? 0xFF282B26 : 0xFFECE6D9;
        int ink = themed.getColor(R.color.guard_ink);
        int muted = themed.getColor(R.color.guard_muted);
        int accent = themed.getColor(R.color.guard_accent);
        int onAccent = themed.getColor(R.color.guard_on_accent);
        int primaryContainer = dark ? 0xFF4B281F : 0xFFF7DCD4;
        int onPrimaryContainer = dark ? 0xFFFFDAD2 : 0xFF4A1308;
        int hairline = themed.getColor(R.color.guard_hairline);
        int ok = dark ? 0xFF66C2BD : 0xFF2B7A78;
        int warning = dark ? 0xFFE6A23C : 0xFFB36B00;
        int error = dark ? 0xFFF28B82 : 0xFFB3261E;
        int errorContainer = dark ? 0xFF601410 : 0xFFF9DEDC;

        if (dynamicColor) {
            if (dark) {
                paper = themed.getColor(android.R.color.system_neutral1_900);
                surface = themed.getColor(android.R.color.system_neutral1_800);
                surfaceContainer = themed.getColor(android.R.color.system_neutral1_700);
                ink = themed.getColor(android.R.color.system_neutral1_50);
                muted = themed.getColor(android.R.color.system_neutral2_200);
                accent = themed.getColor(android.R.color.system_accent1_200);
                onAccent = themed.getColor(android.R.color.system_accent1_900);
                primaryContainer = themed.getColor(android.R.color.system_accent1_800);
                onPrimaryContainer = themed.getColor(android.R.color.system_accent1_100);
            } else {
                paper = themed.getColor(android.R.color.system_neutral1_50);
                surface = themed.getColor(android.R.color.system_neutral1_10);
                surfaceContainer = themed.getColor(android.R.color.system_neutral1_100);
                ink = themed.getColor(android.R.color.system_neutral1_900);
                muted = themed.getColor(android.R.color.system_neutral2_700);
                accent = themed.getColor(android.R.color.system_accent1_600);
                onAccent = themed.getColor(android.R.color.system_neutral1_0);
                primaryContainer = themed.getColor(android.R.color.system_accent1_100);
                onPrimaryContainer = themed.getColor(android.R.color.system_accent1_900);
            }
            hairline = Color.argb(dark ? 0x26 : 0x1A, Color.red(ink), Color.green(ink), Color.blue(ink));
        }
        return new ThemePalette(dark, paper, surface, surfaceContainer, ink, muted, accent, onAccent,
                primaryContainer, onPrimaryContainer, hairline, ok, warning, error, errorContainer);
    }

    public static boolean hasReadableContrast(int fg, int bg) {
        return Math.abs(Color.luminance(fg) - Color.luminance(bg)) >= 0.18;
    }
}
