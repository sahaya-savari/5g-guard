package com.guard5g.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.guard5g.R;

/** Native, scalable building blocks shared by all app destinations. */
public final class UiComponents {
    private UiComponents() { }

    public static LinearLayout column(Context context) {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    public static TextView text(Context context, String text, int size, int color, boolean emphasized) {
        TextView view = new TextView(context);
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setTypeface(Typeface.create(emphasized ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        return view;
    }

    public static GradientDrawable surface(Context context, int color) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(context.getResources().getDimension(R.dimen.card_radius));
        return shape;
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
