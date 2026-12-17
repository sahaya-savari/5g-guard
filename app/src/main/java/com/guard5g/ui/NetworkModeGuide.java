package com.guard5g.ui;

import com.guard5g.R;

import androidx.appcompat.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.net.Uri;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.guard5g.preferences.GuardPrefs;

/**
 * Safe, offline-capable manual network-mode and *#*#4636#*#* tutorial.
 * Never alters preferred network modes automatically or places calls automatically.
 */
public final class NetworkModeGuide {
    public static final String DIALER_CODE = "*#*#4636#*#*";
    public static final String KEY_USER_RECORDED_MODE = "userRecordedNetworkMode";

    private NetworkModeGuide() { }

    public static void showEntry(Context context, ThemePalette palette, Runnable openRecommendedSettings) {
        UiComponents.showThemed(UiComponents.dialogBuilder(context, palette)
                .setTitle("Important: Advanced network settings")
                .setMessage("Selecting 5G Only (NR Only) may prevent your phone from switching to 4G or other supported networks.\n\n"
                        + "Depending on your phone, carrier, VoNR support, and coverage, incoming calls, outgoing calls, SMS, mobile connectivity, or access to emergency services may be affected.\n\n"
                        + "Use this setting only when you understand how to restore your previous network mode. "
                        + "5G Guard does not automatically change or guarantee your network mode.")
                .setPositiveButton(context.getString(R.string.polish_074), (d, w) -> showTutorial(context, palette, openRecommendedSettings))
                .setNeutralButton(context.getString(R.string.polish_073), (d, w) -> openRecommendedSettings.run())
                .setNegativeButton(context.getString(R.string.polish_054), null), palette);
    }

    public static void showRestoreGuide(Context context, Runnable openRecommendedSettings) {
        UiComponents.dialogBuilder(context)
                .setTitle(context.getString(R.string.polish_076))
                .setMessage("If calls, SMS, or mobile data stop working after testing NR Only or LTE Only:\n\n"
                        + "1. Open Android's SIM & mobile network settings and choose the recommended automatic mode (e.g. 5G/4G/3G/2G Auto).\n"
                        + "2. Or re-open the Testing menu (*#*#4636#*#*) -> Phone information -> Set Preferred Network Type -> select your original automatic mode.\n"
                        + "3. If you selected the wrong SIM slot (Phone 0 vs Phone 1), switch to the other Phone information entry and restore it.\n"
                        + "4. Toggle Airplane mode on for 5 seconds and off if the modem does not re-register.\n\n"
                        + "5G Guard cannot automatically reset preferred network modes on Android.")
                .setPositiveButton(context.getString(R.string.polish_071), (d, w) -> openRecommendedSettings.run())
                .setNegativeButton(context.getString(R.string.polish_053), null)
                .show();
    }

    private static Button guideAction(Context context, ThemePalette palette) {
        Button button = new Button(context);
        button.setTag("preserve_text_color");
        button.setTextColor(palette.onPrimaryContainer);
        button.setBackgroundTintList(android.content.res.ColorStateList.valueOf(palette.primaryContainer));
        return button;
    }

    public static void showTutorial(Context context, ThemePalette palette, Runnable openRecommendedSettings) {
        float density = context.getResources().getDisplayMetrics().density;
        int pad = Math.round(16 * density);
        ScrollView scroll = new ScrollView(context);
        LinearLayout body = UiComponents.column(context);
        body.setPadding(pad, pad, pad, pad);
        scroll.addView(body);

        SharedPreferences prefs = GuardPrefs.get(context);
        String savedNote = prefs.getString(KEY_USER_RECORDED_MODE, "");

        addStep(context, body, palette, 1, "Understand the risks",
                "NR Only locks the radio to 5G NR where supported. If VoNR (Voice over 5G) is unavailable, voice calls or SMS may fail. "
                        + "LTE Only locks to 4G LTE. Automatic mixed mode (e.g. NR/LTE/GSM/WCDMA) is recommended for daily use.",
                "Automatic (NR/LTE) = Safe fallback");

        addStep(context, body, palette, 2, "Record your original setting",
                "Before changing anything in Phone information, write down your current 'Set Preferred Network Type' value. "
                        + "Optional local note (user-entered; 5G Guard cannot auto-detect this):",
                null);

        TextView noteView = UiComponents.text(context,
                savedNote.isEmpty() ? "No saved note yet" : "Saved note: " + savedNote,
                13, palette.accent, true);
        noteView.setPadding(0, Math.round(4 * density), 0, Math.round(8 * density));
        body.addView(noteView);

        Button editNoteBtn = guideAction(context, palette);
        editNoteBtn.setText(R.string.guide_edit_mode_note);
        editNoteBtn.setAllCaps(false);
        editNoteBtn.setMinHeight(Math.round(48 * density));
        editNoteBtn.setOnClickListener(v -> {
            EditText input = new EditText(context);
            input.setHint("e.g. NR/LTE/GSM/WCDMA");
            input.setText(prefs.getString(KEY_USER_RECORDED_MODE, ""));
            UiComponents.dialogBuilder(context)
                    .setTitle(context.getString(R.string.polish_075))
                    .setMessage("User-entered reminder only. 5G Guard does not read or restore this automatically.")
                    .setView(input)
                    .setPositiveButton(context.getString(R.string.polish_055), (d, w) -> {
                        String val = input.getText().toString().trim();
                        prefs.edit().putString(KEY_USER_RECORDED_MODE, val).apply();
                        noteView.setText(val.isEmpty() ? "No saved note yet" : "Saved note: " + val);
                    })
                    .setNeutralButton(context.getString(R.string.polish_057), (d, w) -> {
                        prefs.edit().remove(KEY_USER_RECORDED_MODE).apply();
                        noteView.setText(R.string.guide_no_saved_note);
                    })
                    .setNegativeButton(context.getString(R.string.polish_054), null)
                    .show();
        });
        body.addView(editNoteBtn);

        addStep(context, body, palette, 3, "Open Android Testing menu",
                "Enter " + DIALER_CODE + " manually in your Phone dialer. On compatible devices, Android opens Testing -> Phone information automatically. "
                        + "Some manufacturers or carriers block this code.",
                "Dialer: " + DIALER_CODE);

        TextView codeBox = UiComponents.text(context, DIALER_CODE, 18, palette.ink, true);
        codeBox.setTypeface(android.graphics.Typeface.MONOSPACE);
        codeBox.setGravity(android.view.Gravity.CENTER);
        android.graphics.drawable.GradientDrawable codeBg = new android.graphics.drawable.GradientDrawable();
        codeBg.setColor(palette.surface);
        codeBg.setCornerRadius(10 * density);
        codeBg.setStroke(Math.max(1, Math.round(density)), palette.hairline);
        codeBox.setBackground(codeBg);
        codeBox.setPadding(Math.round(12 * density), Math.round(10 * density), Math.round(12 * density), Math.round(10 * density));
        codeBox.setContentDescription("Android testing dialer code " + DIALER_CODE);
        LinearLayout.LayoutParams codeLp = new LinearLayout.LayoutParams(-1, -2);
        codeLp.topMargin = Math.round(6 * density);
        codeLp.bottomMargin = Math.round(6 * density);
        body.addView(codeBox, codeLp);

        LinearLayout actionRow = new LinearLayout(context);
        actionRow.setOrientation(context.getResources().getConfiguration().fontScale > 1.3f
                ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        Button copyBtn = guideAction(context, palette);
        copyBtn.setText(R.string.guide_copy_code);
        copyBtn.setAllCaps(false);
        copyBtn.setSingleLine(false);
        copyBtn.setMinHeight(Math.round(48 * density));
        copyBtn.setOnClickListener(v -> copyCode(context, DIALER_CODE));
        actionRow.addView(copyBtn, new LinearLayout.LayoutParams(actionRow.getOrientation() == LinearLayout.VERTICAL ? -1 : 0, -2, 1));

        Button dialBtn = guideAction(context, palette);
        dialBtn.setText(R.string.guide_open_dialer);
        dialBtn.setAllCaps(false);
        dialBtn.setSingleLine(false);
        dialBtn.setMinHeight(Math.round(48 * density));
        dialBtn.setOnClickListener(v -> openDialerSafely(context));
        actionRow.addView(dialBtn, new LinearLayout.LayoutParams(actionRow.getOrientation() == LinearLayout.VERTICAL ? -1 : 0, -2, 1));
        body.addView(actionRow);

        addStep(context, body, palette, 4, "Identify the correct SIM",
                "Inside Testing -> Phone information, Dual-SIM phones may list Phone 0 and Phone 1. "
                        + "Numbering varies by device, so verify the carrier/network shown before changing any setting.",
                "Check Phone 0 / Phone 1 carrier");

        addStep(context, body, palette, 5, "Understand preferred network modes",
                "- NR Only: Restricts to 5G NR (may block calls/SMS without VoNR).\n"
                        + "- LTE Only: Restricts to 4G LTE (requires VoLTE for calls).\n"
                        + "- Mixed / Automatic: Allows normal 5G/4G fallback (recommended).",
                "NR Only  vs  LTE Only  vs  Auto");

        addStep(context, body, palette, 6, "Restore normal connectivity",
                "Always return to your original automatic setting when done, or use Android's standard Mobile Network settings below.",
                null);

        addStep(context, body, palette, 7, "If the code does nothing (Unsupported)",
                "Some OEMs and carriers disable *#*#4636#*#* or hide Phone information. Use Android's standard SIM & Mobile Network settings instead.",
                null);

        UiComponents.showThemed(UiComponents.dialogBuilder(context, palette)
                .setTitle("Safe Network-Mode Guide")
                .setView(scroll)
                .setPositiveButton(context.getString(R.string.polish_070), (d, w) -> openRecommendedSettings.run())
                .setNeutralButton(context.getString(R.string.polish_072), (d, w) -> showRestoreGuide(context, openRecommendedSettings))
                .setNegativeButton(context.getString(R.string.polish_053), null), palette);
    }

    private static void addStep(Context context, LinearLayout parent, ThemePalette palette,
                                int stepNum, String title, String description, String diagramLabel) {
        float density = context.getResources().getDisplayMetrics().density;
        TextView heading = UiComponents.text(context, "Step " + stepNum + " - " + title, 16, palette.ink, true);
        heading.setPadding(0, Math.round(12 * density), 0, Math.round(4 * density));
        heading.setAccessibilityHeading(true);
        parent.addView(heading);

        TextView body = UiComponents.text(context, description, 14, palette.muted, false);
        parent.addView(body);

        if (diagramLabel != null) {
            TextView diagram = UiComponents.text(context, diagramLabel, 13, palette.ink, false);
            android.graphics.drawable.GradientDrawable boxBg = new android.graphics.drawable.GradientDrawable();
            boxBg.setColor(palette.surface);
            boxBg.setCornerRadius(12 * density);
            boxBg.setStroke(Math.max(2, Math.round(1.5f * density)), palette.accent);
            diagram.setBackground(boxBg);
            diagram.setPadding(Math.round(12 * density), Math.round(10 * density), Math.round(12 * density), Math.round(10 * density));
            diagram.setContentDescription("Illustrative diagram for step " + stepNum + ": " + diagramLabel);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = Math.round(6 * density);
            lp.bottomMargin = Math.round(4 * density);
            parent.addView(diagram, lp);
        }
        if (stepNum == 4) {
            android.widget.ImageView shot = new android.widget.ImageView(context);
            shot.setImageResource(R.drawable.guide_oneplus_phone_info);
            shot.setAdjustViewBounds(true);
            shot.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
            shot.setContentDescription("Redacted OnePlus Phone info screenshot showing Select phone index. Tap to enlarge.");
            shot.setOnClickListener(v -> {
                android.widget.ImageView full = new android.widget.ImageView(context);
                full.setImageResource(R.drawable.guide_oneplus_phone_info);
                full.setAdjustViewBounds(true);
                ScrollView fullScroll = new ScrollView(context);
                fullScroll.addView(full);
                UiComponents.showThemed(UiComponents.dialogBuilder(context, palette)
                        .setTitle("OnePlus Phone info (redacted)")
                        .setView(fullScroll)
                        .setPositiveButton(context.getString(R.string.polish_053), null), palette);
            });
            LinearLayout.LayoutParams imgLp = new LinearLayout.LayoutParams(-1, -2);
            imgLp.topMargin = Math.round(6 * density);
            parent.addView(shot, imgLp);

            TextView caption = UiComponents.text(context,
                    "Genuine OnePlus Phone info screenshot (IMEI/phone/IMSI redacted). Tap image to enlarge.",
                    12, palette.muted, false);
            caption.setPadding(0, Math.round(4 * density), 0, Math.round(4 * density));
            parent.addView(caption);
        }
    }

    public static void copyCode(Context context, String code) {
        ClipboardManager cm = context.getSystemService(ClipboardManager.class);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText("Testing code", code));
            Toast.makeText(context, "Copied " + code, Toast.LENGTH_SHORT).show();
        }
    }

    public static boolean openDialerSafely(Context context) {
        try {
            // Uses ACTION_DIAL only; never places a call automatically.
            Intent intent = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(DIALER_CODE)));
            context.startActivity(intent);
            return true;
        } catch (ActivityNotFoundException | SecurityException err) {
            Toast.makeText(context, "Phone dialer unavailable. Copy " + DIALER_CODE + " manually.", Toast.LENGTH_LONG).show();
            return false;
        }
    }

}
