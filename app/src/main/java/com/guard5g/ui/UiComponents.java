package com.guard5g.ui;

import androidx.appcompat.app.AlertDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import java.util.WeakHashMap;
import android.graphics.Typeface;
import android.graphics.fonts.Font;
import android.view.View;
import android.view.ViewGroup;
import android.content.res.ColorStateList;
import android.widget.EditText;
import com.guard5g.preferences.GuardPrefs;
import android.graphics.drawable.GradientDrawable;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.guard5g.R;

/** Native, scalable building blocks shared by all app destinations. */
public final class UiComponents {
    // Window attachment and Activity destruction both run on the main thread.
    private static final WeakHashMap<Activity, WeakHashMap<AlertDialog, Boolean>> TRACKED_DIALOGS =
            new WeakHashMap<>();

    private UiComponents() { }

    private static Activity activityOwner(Context context) {
        while (context instanceof ContextWrapper wrapper) {
            if (context instanceof Activity activity) return activity;
            Context base = wrapper.getBaseContext();
            if (base == context) break;
            context = base;
        }
        return null;
    }

    public static void dismissTrackedDialogs(Activity owner) {
        var dialogs = TRACKED_DIALOGS.remove(owner);
        if (dialogs == null) return;
        for (AlertDialog dialog : dialogs.keySet().toArray(new AlertDialog[0])) {
            if (dialog != null && dialog.isShowing()) dialog.dismiss();
        }
    }

    public static LinearLayout column(Context context) {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    public static Typeface typeface(boolean emphasized, boolean heading) {
        if (emphasized) {
            return heading ? FontHolder.BOLD : FontHolder.MEDIUM;
        }
        return FontHolder.REGULAR;
    }

    // OEM sans-serif aliases can resolve to the user's unusually light display font.
    // Load real Roboto Regular/Medium/Bold files directly with system fallback for Tamil/Hindi.
    private static final class FontHolder {
        static final Typeface REGULAR = load("/system/fonts/Roboto-Regular.ttf", Typeface.NORMAL, 400);
        static final Typeface MEDIUM = load("/system/fonts/Roboto-Medium.ttf", Typeface.BOLD, 500);
        static final Typeface BOLD = load("/system/fonts/Roboto-Bold.ttf", Typeface.BOLD, 600);
        private static Typeface load(String path, int fallbackStyle, int fallbackWeight) {
            try {
                java.io.File file = new java.io.File(path);
                if (!file.isFile()) {
                    file = new java.io.File("/system/fonts/Roboto-Regular.ttf");
                    if (!file.isFile()) {
                        return Typeface.create(Typeface.create("sans-serif", fallbackStyle), fallbackWeight, false);
                    }
                    Font font = new Font.Builder(file).build();
                    android.graphics.fonts.FontFamily family = new android.graphics.fonts.FontFamily.Builder(font).build();
                    return Typeface.create(
                            new Typeface.CustomFallbackBuilder(family).setSystemFallback("sans-serif").build(),
                            fallbackWeight, false);
                }
                Font font = new Font.Builder(file).build();
                android.graphics.fonts.FontFamily family = new android.graphics.fonts.FontFamily.Builder(font).build();
                return new Typeface.CustomFallbackBuilder(family).setSystemFallback("sans-serif").build();
            } catch (java.io.IOException | RuntimeException error) {
                return Typeface.create("sans-serif", fallbackStyle);
            }
        }
    }

    public static TextView text(Context context, String text, int size, int color, boolean emphasized) {
        TextView view = new TextView(context);
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setTypeface(typeface(emphasized, size >= 20));
        return view;
    }

    public static AlertDialog.Builder dialogBuilder(Context context, ThemePalette palette) {
        return new GuardDialogBuilder(context, palette);
    }

    public static AlertDialog.Builder dialogBuilder(Context context) {
        var prefs = GuardPrefs.get(context);
        return dialogBuilder(context, ThemePalette.resolve(context,
                prefs.getInt(GuardPrefs.KEY_THEME_MODE, GuardPrefs.THEME_SYSTEM),
                prefs.getBoolean(GuardPrefs.KEY_DYNAMIC_COLOR, false)));
    }

    private static final class GuardDialogBuilder extends MaterialAlertDialogBuilder {
        private final ThemePalette palette;
        private final Activity owner;
        GuardDialogBuilder(Context context, ThemePalette palette) {
            super(context, palette.dark ? R.style.GuardDialogDark : R.style.GuardDialogLight);
            this.palette = palette;
            this.owner = activityOwner(context);
        }
        @Override public AlertDialog create() {
            AlertDialog dialog = super.create();
            // Do not replace callers' OnShowListener (validation and cancellation rely on it).
            View decor = dialog.getWindow().getDecorView();
            decor.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                @Override public void onViewAttachedToWindow(View view) {
                    if (owner != null) {
                        TRACKED_DIALOGS.computeIfAbsent(owner, ignored -> new WeakHashMap<>())
                                .put(dialog, Boolean.TRUE);
                    }
                    view.post(() -> {
                        if (view.isAttachedToWindow()) applyDialogTheme(dialog, palette);
                    });
                }
                @Override public void onViewDetachedFromWindow(View view) {
                    var dialogs = TRACKED_DIALOGS.get(owner);
                    if (dialogs == null) return;
                    dialogs.remove(dialog);
                    if (dialogs.isEmpty()) TRACKED_DIALOGS.remove(owner);
                }
            });
            return dialog;
        }
        @Override public AlertDialog show() {
            AlertDialog dialog = create();
            dialog.show();
            return applyDialogTheme(dialog, palette);
        }
    }

    public static AlertDialog applyDialogTheme(AlertDialog dialog, ThemePalette palette) {
        if (dialog == null) return null;
        applyDialogWindow(dialog, palette);
        for (int id : new int[]{AlertDialog.BUTTON_POSITIVE, AlertDialog.BUTTON_NEGATIVE, AlertDialog.BUTTON_NEUTRAL}) {
            styleDialogButton(dialog.getButton(id), palette);
        }
        return dialog;
    }

    public static android.app.AlertDialog applyDialogTheme(android.app.AlertDialog dialog, ThemePalette palette) {
        if (dialog == null) return null;
        applyDialogWindow(dialog, palette);
        for (int id : new int[]{android.app.AlertDialog.BUTTON_POSITIVE, android.app.AlertDialog.BUTTON_NEGATIVE, android.app.AlertDialog.BUTTON_NEUTRAL}) {
            styleDialogButton(dialog.getButton(id), palette);
        }
        return dialog;
    }

    private static void applyDialogWindow(android.app.Dialog dialog, ThemePalette palette) {
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(surface(dialog.getContext(), palette.surface));
            dialog.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            styleDialogTree(dialog.getWindow().getDecorView(), palette);
        }
        TextView msg = dialog.findViewById(android.R.id.message);
        if (msg != null) {
            msg.setTextColor(palette.muted);
            msg.setTypeface(typeface(false, false));
        }
    }

    private static void styleDialogButton(Button btn, ThemePalette palette) {
        if (btn != null) {
            btn.setTextColor(palette.accent);
            btn.setTypeface(typeface(true, false));
            btn.setAllCaps(false);
        }
    }

    private static void styleDialogTree(View view, ThemePalette palette) {
        if (view instanceof TextView text) {
            boolean title = "alertTitle".equals(resourceName(text));
            text.setTypeface(typeface(text instanceof Button || title, title));
            if (!"preserve_text_color".equals(text.getTag())) {
                text.setTextColor(text instanceof Button ? palette.accent : palette.ink);
            }
            if (text.getId() == android.R.id.text1 || text instanceof android.widget.CheckedTextView) {
                text.setSingleLine(false);
                text.setMaxLines(Integer.MAX_VALUE);
                int pad = Math.round(12 * view.getResources().getDisplayMetrics().density);
                text.setPaddingRelative(text.getPaddingStart(), pad, text.getPaddingEnd(), pad);
            }
            if (text instanceof Button button) {
                button.setAllCaps(false);
                button.setSingleLine(false);
                button.setMaxLines(4);
                button.setMinHeight(Math.round(48 * view.getResources().getDisplayMetrics().density));
            }
            if (text instanceof EditText input) {
                input.setHintTextColor(palette.muted);
                input.setBackgroundTintList(ColorStateList.valueOf(palette.accent));
                input.setMinHeight(Math.round(52 * view.getResources().getDisplayMetrics().density));
                input.setGravity(android.view.Gravity.START | android.view.Gravity.CENTER_VERTICAL);
            }
            if (text instanceof android.widget.CheckedTextView checked) {
                checked.setCheckMarkTintList(ColorStateList.valueOf(palette.accent));
            }
        }
        if (view instanceof ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) styleDialogTree(group.getChildAt(i), palette);
        }
        if (view instanceof android.widget.ListView list) {
            list.setBackgroundColor(palette.surface);
            list.setOnHierarchyChangeListener(new ViewGroup.OnHierarchyChangeListener() {
                @Override public void onChildViewAdded(View parent, View child) { styleDialogTree(child, palette); }
                @Override public void onChildViewRemoved(View parent, View child) { }
            });
        }
    }

    private static String resourceName(View view) {
        try { return view.getResources().getResourceEntryName(view.getId()); }
        catch (android.content.res.Resources.NotFoundException error) { return ""; }
    }

    public static AlertDialog showThemed(AlertDialog.Builder builder, ThemePalette palette) {
        AlertDialog dialog = builder.create();
        dialog.show();
        return applyDialogTheme(dialog, palette);
    }

    public static GradientDrawable surface(Context context, int color) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(context.getResources().getDimension(R.dimen.card_radius));
        return shape;
    }

    public static GradientDrawable pillIndicatorDrawable(Context context, ThemePalette palette) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(palette.primaryContainer);
        shape.setCornerRadius(999f * context.getResources().getDisplayMetrics().density);
        return shape;
    }

    public static GradientDrawable tonalButtonDrawable(Context context, ThemePalette palette) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(palette.primaryContainer);
        shape.setCornerRadius(context.getResources().getDimension(R.dimen.control_radius));
        return shape;
    }

    public static GradientDrawable cardDrawable(Context context, int fillColor, int strokeColor, float radiusDp) {
        float d = context.getResources().getDisplayMetrics().density;
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(fillColor);
        shape.setCornerRadius(radiusDp * d);
        if (strokeColor != 0) shape.setStroke(Math.max(1, Math.round(d)), strokeColor);
        return shape;
    }

    public static LinearLayout pillSearchContainer(Context context, EditText input, ThemePalette palette) {
        float d = context.getResources().getDisplayMetrics().density;
        int minTouch = Math.round(52 * d);
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(minTouch);
        row.setPaddingRelative(Math.round(14 * d), 0, Math.round(6 * d), 0);
        row.setBackground(cardDrawable(context, palette.surfaceContainer, palette.hairline, 26f));

        android.widget.ImageView icon = new android.widget.ImageView(context);
        icon.setImageResource(android.R.drawable.ic_menu_search);
        icon.setImageTintList(ColorStateList.valueOf(palette.muted));
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(Math.round(20 * d), Math.round(20 * d));
        ilp.setMarginEnd(Math.round(8 * d));
        row.addView(icon, ilp);

        input.setBackground(null);
        input.setTextColor(palette.ink);
        input.setHintTextColor(palette.muted);
        input.setTypeface(typeface(false, false));
        input.setTextSize(15);
        input.setMinHeight(minTouch);
        input.setPadding(0, Math.round(8 * d), Math.round(4 * d), Math.round(8 * d));
        input.setGravity(android.view.Gravity.START | android.view.Gravity.CENTER_VERTICAL);
        row.addView(input, new LinearLayout.LayoutParams(0, -2, 1f));
        return row;
    }

    public static LinearLayout loadingCard(Context context, ThemePalette palette, String message) {
        float d = context.getResources().getDisplayMetrics().density;
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(android.view.Gravity.CENTER_VERTICAL);
        card.setPadding(Math.round(16 * d), Math.round(16 * d), Math.round(16 * d), Math.round(16 * d));
        card.setBackground(cardDrawable(context, palette.surface, palette.hairline, 16f));

        android.widget.ProgressBar bar = new android.widget.ProgressBar(context, null, android.R.attr.progressBarStyleSmall);
        bar.setIndeterminateTintList(ColorStateList.valueOf(palette.accent));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(Math.round(20 * d), Math.round(20 * d));
        blp.setMarginEnd(Math.round(12 * d));
        card.addView(bar, blp);

        TextView label = text(context, message, 14, palette.muted, false);
        card.addView(label, new LinearLayout.LayoutParams(0, -2, 1f));
        return card;
    }

    public static boolean useNavigationRail(int screenWidthDp) {
        return screenWidthDp >= 600;
    }

    public static int cardPaddingPx(Context context) {
        return context.getResources().getDimensionPixelSize(R.dimen.card_padding);
    }

    public static int sectionSpacingPx(Context context) {
        return context.getResources().getDimensionPixelSize(R.dimen.section_spacing);
    }

    public static int itemSpacingPx(Context context) {
        return context.getResources().getDimensionPixelSize(R.dimen.item_spacing);
    }

    public static int iconSizePx(Context context) {
        return context.getResources().getDimensionPixelSize(R.dimen.icon_size);
    }

    public static int dividerHeightPx(Context context) {
        return context.getResources().getDimensionPixelSize(R.dimen.divider_height);
    }

    public static int toolColumns(float contentWidthDp, float fontScale) {
        if (contentWidthDp < 320f || fontScale > 1.3f) return 1;
        return contentWidthDp >= 600f ? 3 : 2;
    }

    /**
     * Determines whether segmented tabs must scroll horizontally to prevent mid-word wrapping
     * or truncation across narrow screens, translations, and large font scales.
     */
    public static boolean shouldUseScrollableTabs(float contentWidthDp, float fontScale,
                                                  String[] labels, float textSizeSp) {
        if (labels == null || labels.length == 0) return false;
        if (fontScale > 1.2f || contentWidthDp < 320f) return true;
        float equalSlotDp = (contentWidthDp - 8f) / labels.length;
        float totalRequiredDp = 8f;
        for (String label : labels) {
            int len = label == null ? 0 : label.length();
            float estWidthDp = (len * textSizeSp * 0.62f * fontScale) + 28f;
            if (estWidthDp > equalSlotDp) return true;
            totalRequiredDp += estWidthDp;
        }
        return totalRequiredDp > contentWidthDp;
    }
}
