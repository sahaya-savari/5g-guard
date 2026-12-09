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
    public static int toolColumns(float contentWidthDp, float fontScale) {
        if (contentWidthDp < 320f || fontScale > 1.3f) return 1;
        return contentWidthDp >= 600f ? 3 : 2;
    }
}
