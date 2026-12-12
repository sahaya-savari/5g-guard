package com.guard5g.ui;

import androidx.appcompat.app.AlertDialog;
import android.content.Context;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.guard5g.R;
import java.util.Locale;

/** Reusable informational and calculator dialogs extracted from MainActivity. */
public final class DialogHelper {
    private DialogHelper() { }

    public static void showQuickSettingsHelp(Context context) {
        UiComponents.dialogBuilder(context)
                .setTitle(R.string.qs_help_title)
                .setMessage(R.string.qs_help_body)
                .setPositiveButton(R.string.action_done, null)
                .show();
    }

    public static void showPermissionGuide(Context context) {
        UiComponents.dialogBuilder(context)
                .setTitle(R.string.perm_guide_title)
                .setMessage(R.string.perm_guide_body)
                .setPositiveButton(R.string.action_done, null)
                .show();
    }

    public static void showWhyThisDialog(Context context, int titleRes, int bodyRes,
                                         String actionLabel, Runnable action) {
        var builder = UiComponents.dialogBuilder(context)
                .setTitle(titleRes)
                .setMessage(bodyRes)
                .setNegativeButton(R.string.action_done, null);
        if (actionLabel != null && action != null) {
            builder.setPositiveButton(actionLabel, (d, w) -> action.run());
        }
        builder.show();
    }

    public static void showStreamingGuide(Context context, Runnable openCalculator) {
        UiComponents.dialogBuilder(context)
                .setTitle(R.string.streaming_guide_title)
                .setMessage(R.string.streaming_guide_body)
                .setPositiveButton(R.string.action_estimate_data, (d, w) -> openCalculator.run())
                .setNegativeButton(R.string.action_done, null)
                .show();
    }

    public static void showDataCalculator(Context context, int ink, int muted, int padPx) {
        LinearLayout box = UiComponents.column(context);
        box.setPadding(padPx, padPx / 2, padPx, padPx / 4);
        EditText bitrate = new EditText(context);
        bitrate.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        bitrate.setHint(context.getString(R.string.calc_bitrate_hint));
        box.addView(bitrate);

        EditText budget = new EditText(context);
        budget.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        budget.setHint(context.getString(R.string.calc_budget_hint));
        box.addView(budget);

        TextView result = UiComponents.text(context, context.getString(R.string.calculate_to_update), 14, muted, false);
        box.addView(result);

        AlertDialog dialog = UiComponents.dialogBuilder(context)
                .setTitle(R.string.calc_title)
                .setView(box)
                .setPositiveButton(R.string.calc_action, null)
                .setNegativeButton(R.string.action_done, null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            try {
                double mbps = Double.parseDouble(bitrate.getText().toString().trim());
                if (mbps <= 0) throw new NumberFormatException();
                double gbPerHour = (mbps * 3600.0) / 8000.0;
                String bText = budget.getText().toString().trim();
                if (!bText.isEmpty()) {
                    double availGb = Double.parseDouble(bText);
                    if (availGb <= 0) throw new NumberFormatException();
                    double hours = availGb / gbPerHour;
                    result.setText(String.format(Locale.getDefault(),
                            context.getString(R.string.streaming_estimate_with_remaining), gbPerHour, hours));
                } else {
                    result.setText(String.format(Locale.getDefault(),
                            context.getString(R.string.streaming_estimate), gbPerHour));
                }
                result.setTextColor(ink);
            } catch (NumberFormatException err) {
                result.setText(R.string.enter_valid_estimate);
            }
        }));
        dialog.show();
    }
}
