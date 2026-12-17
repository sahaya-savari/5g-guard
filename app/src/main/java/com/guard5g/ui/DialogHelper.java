package com.guard5g.ui;

import androidx.appcompat.app.AlertDialog;
import android.content.Context;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.guard5g.R;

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

    private static EditText numberField(LinearLayout form, int text, int ink) {
        Context context = form.getContext();
        TextView label = UiComponents.text(context, context.getString(text), 14, ink, true);
        EditText input = new EditText(context);
        input.setId(android.view.View.generateViewId());
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        input.setMinHeight(Math.round(48 * context.getResources().getDisplayMetrics().density));
        label.setLabelFor(input.getId());
        form.addView(label);
        form.addView(input);
        return input;
    }

    public static AlertDialog showDataCalculator(Context context, int ink, int muted, int padPx) {
        android.widget.ScrollView scroll = new android.widget.ScrollView(context);
        LinearLayout form = UiComponents.column(context);
        scroll.addView(form);
        form.setPadding(padPx, padPx / 2, padPx, padPx / 4);
        EditText bitrate = numberField(form, R.string.calc_bitrate_hint, ink);
        bitrate.setText("5");
        EditText allowance = numberField(form, R.string.calc_budget_hint, ink);
        TextView result = UiComponents.text(context, context.getString(R.string.streaming_estimate, 2.25), 14, muted, false);
        result.setAccessibilityLiveRegion(android.view.View.ACCESSIBILITY_LIVE_REGION_POLITE);
        form.addView(result);
        android.text.TextWatcher clearEstimate = new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence value, int start, int count, int after) { }
            public void onTextChanged(CharSequence value, int start, int before, int count) { result.setText(R.string.calculate_to_update); }
            public void afterTextChanged(android.text.Editable value) { }
        };
        bitrate.addTextChangedListener(clearEstimate); allowance.addTextChangedListener(clearEstimate);
        AlertDialog dialog = UiComponents.dialogBuilder(context).setTitle(R.string.calc_title).setView(scroll)
                .setPositiveButton(R.string.calc_action, null).setNegativeButton(R.string.action_done, null).create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            result.setText(R.string.enter_valid_estimate);
            bitrate.setError(null);
            allowance.setError(null);
            double mbps;
            try {
                mbps = Double.parseDouble(bitrate.getText().toString());
            } catch (NumberFormatException error) {
                bitrate.setError(context.getString(R.string.ux_calc_rate_error));
                return;
            }
            if (!Double.isFinite(mbps) || mbps <= 0 || mbps > 1000) {
                bitrate.setError(context.getString(R.string.ux_calc_rate_error));
                return;
            }
            String allowanceText = allowance.getText().toString().trim();
            Double remaining = null;
            if (!allowanceText.isEmpty()) {
                try {
                    remaining = Double.parseDouble(allowanceText);
                } catch (NumberFormatException error) {
                    allowance.setError(context.getString(R.string.ux_calc_data_error));
                    return;
                }
                if (!Double.isFinite(remaining) || remaining < 0 || remaining > 1000000) {
                    allowance.setError(context.getString(R.string.ux_calc_data_error));
                    return;
                }
            }
            double perHour = mbps * 0.45;
            if (remaining == null) {
                result.setText(context.getString(R.string.streaming_estimate, perHour));
            } else {
                result.setText(context.getString(R.string.streaming_estimate_with_remaining, perHour, remaining / perHour));
            }
        }));
        dialog.show();
        return dialog;
    }
}
