package com.guard5g.ui;

import android.content.Context;
import android.content.res.Configuration;
import android.os.Build;
import com.guard5g.R;
import com.guard5g.preferences.GuardPrefs;

/** Resolves Light/Dark/System theme and optional Android 12+ Dynamic Color. */
public final class ThemePalette {
    public final boolean dark;
    public final int paper;
    public final int surface;
    public final int ink;
    public final int muted;
    public final int accent;
    public final int onAccent;
    public final int hairline;

    private ThemePalette(boolean dark, int paper, int surface, int ink, int muted,
                         int accent, int onAccent, int hairline) {
        this.dark = dark;
        this.paper = paper;
        this.surface = surface;
        this.ink = ink;
        this.muted = muted;
        this.accent = accent;
        this.onAccent = onAccent;
        this.hairline = hairline;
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
        int ink = themed.getColor(R.color.guard_ink);
        int muted = themed.getColor(R.color.guard_muted);
        int accent = themed.getColor(R.color.guard_accent);
        int onAccent = themed.getColor(R.color.guard_on_accent);
        int hairline = themed.getColor(R.color.guard_hairline);

        if (dynamicColor && Build.VERSION.SDK_INT >= 31) {
            if (dark) {
                paper = themed.getColor(android.R.color.system_neutral1_900);
                surface = themed.getColor(android.R.color.system_neutral1_800);
                ink = themed.getColor(android.R.color.system_neutral1_50);
                muted = themed.getColor(android.R.color.system_neutral2_200);
                accent = themed.getColor(android.R.color.system_accent1_200);
                onAccent = themed.getColor(android.R.color.system_accent1_900);
            } else {
                paper = themed.getColor(android.R.color.system_neutral1_50);
                surface = themed.getColor(android.R.color.system_neutral1_10);
                ink = themed.getColor(android.R.color.system_neutral1_900);
                muted = themed.getColor(android.R.color.system_neutral2_700);
                accent = themed.getColor(android.R.color.system_accent1_600);
                onAccent = themed.getColor(android.R.color.system_neutral1_0);
            }
        }
        return new ThemePalette(dark, paper, surface, ink, muted, accent, onAccent, hairline);
    }
}
