package com.guard5g.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.guard5g.R;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/** Renders the offline Help & explanations hub directly inside Settings. */
public final class HelpCenter {
    private HelpCenter() { }

    public static void render(Context context,
                              LinearLayout page,
                              ThemePalette palette,
                              int[] sectionHolder,
                              String[] queryHolder,
                              Set<String> expandedIds,
                              Consumer<HelpTopicRegistry.Action> onAction) {
        float d = context.getResources().getDisplayMetrics().density;
        int dp8 = Math.round(8 * d);
        int dp12 = Math.round(12 * d);
        int dp16 = Math.round(16 * d);
        int minTouch = Math.round(48 * d);

        EditText search = new EditText(context);
        search.setHint(context.getString(R.string.ux_help_search));
        search.setText(queryHolder[0]);
        search.setTextColor(palette.ink);
        search.setHintTextColor(palette.muted);
        search.setBackgroundTintList(ColorStateList.valueOf(palette.accent));
        search.setMinimumHeight(minTouch);
        search.setSingleLine(true);
        LinearLayout searchRow = new LinearLayout(context);
        searchRow.setGravity(Gravity.CENTER_VERTICAL);
        searchRow.addView(search, new LinearLayout.LayoutParams(0, -2, 1));
        android.widget.ImageButton clear = new android.widget.ImageButton(context);
        clear.setImageResource(android.R.drawable.ic_menu_close_clear_cancel);
        clear.setImageTintList(ColorStateList.valueOf(palette.accent));
        clear.setBackgroundColor(Color.TRANSPARENT);
        clear.setContentDescription(context.getString(R.string.action_clear_search));
        clear.setOnClickListener(v -> { search.setText(""); search.requestFocus(); });
        searchRow.addView(clear, new LinearLayout.LayoutParams(minTouch, minTouch));
        page.addView(searchRow, new LinearLayout.LayoutParams(-1, -2));

        View spacer = new View(context);
        page.addView(spacer, new LinearLayout.LayoutParams(1, dp8));

        LinearLayout tabRow = new LinearLayout(context);
        tabRow.setOrientation(LinearLayout.HORIZONTAL);
        String[] tabLabels = {
                context.getString(R.string.help_tab_why),
                context.getString(R.string.help_tab_glossary),
                context.getString(R.string.help_tab_troubleshoot)
        };
        HelpTopicRegistry.Category[] cats = {
                HelpTopicRegistry.Category.FEATURE_WHY,
                HelpTopicRegistry.Category.GLOSSARY,
                HelpTopicRegistry.Category.TROUBLESHOOTING
        };
        LinearLayout listHost = UiComponents.column(context);

        Runnable populate = () -> {
            listHost.removeAllViews();
            String q = SettingsSearchRegistry.normalize(queryHolder[0]);
            clear.setVisibility(queryHolder[0].isEmpty() ? View.GONE : View.VISIBLE);
            tabRow.setVisibility(q.isEmpty() ? View.VISIBLE : View.GONE);
            // When user searches, search across ALL Help categories so answers are never hidden in another tab.
            HelpTopicRegistry.Category activeCat = q.isEmpty() ? cats[Math.max(0, Math.min(2, sectionHolder[0]))] : null;
            List<HelpTopicRegistry.Topic> filtered = HelpTopicRegistry.filter(
                    HelpTopicRegistry.all(), activeCat, q, context::getString);
            if (filtered.isEmpty()) {
                TextView empty = UiComponents.text(context, context.getString(R.string.ux_help_empty), 14, palette.muted, false);
                empty.setPadding(0, dp12, 0, dp12);
                listHost.addView(empty);
                return;
            }
            for (HelpTopicRegistry.Topic topic : filtered) {
                LinearLayout card = UiComponents.column(context);

                card.setPadding(dp8, dp8, dp8, dp8);

                boolean expanded = expandedIds.contains(topic.id());
                LinearLayout header = new LinearLayout(context);
                header.setOrientation(LinearLayout.VERTICAL);
                header.setMinimumHeight(minTouch);
                header.setClickable(true);
                header.setFocusable(true);

                String titleText = context.getString(topic.titleRes());
                TextView titleView = UiComponents.text(context, titleText, 16, palette.ink, true);
                titleView.setAccessibilityHeading(true);
                header.addView(titleView);

                String sumText = context.getString(topic.summaryRes());
                if (!sumText.equals(context.getString(topic.titleRes()))) {
                    TextView sumView = UiComponents.text(context, sumText, 13, palette.muted, false);
                    sumView.setPadding(0, Math.round(3 * d), 0, 0);
                    header.addView(sumView);
                }

                LinearLayout detailBox = UiComponents.column(context);
                detailBox.setVisibility(expanded ? View.VISIBLE : View.GONE);
                detailBox.setPadding(0, dp8, 0, 0);
                TextView bodyView = UiComponents.text(context, context.getString(topic.bodyRes()), 14, palette.ink, false);
                detailBox.addView(bodyView);

                if (topic.action() != HelpTopicRegistry.Action.NONE) {
                    Button jump = new Button(context);
                    jump.setText(switch (topic.action()) {
                        case MONITORING -> R.string.polish_015;
                        case BACKUP_PRIVACY -> R.string.polish_021;
                        case PLAN_DATA -> R.string.polish_019;
                        case MOBILE_PLAN -> R.string.plan_title;
                        case PROFILES -> R.string.polish_017;
                        case SIGNAL_HISTORY -> R.string.ux_signals;
                        case SPEED_TEST -> R.string.speedtest_title;
                        case NETWORK_MODE -> R.string.ux_network_guide;
                        case WIDGET_PIN -> R.string.ux_widget;
                        case LIVE_SIGNAL -> R.string.polish_039;
                        case LIVE_TRAFFIC -> R.string.polish_038;
                        case DIAGNOSTICS -> R.string.polish_040;
                        case BATTERY_SETTINGS -> R.string.ux_battery;
                        case ONBOARDING -> R.string.ux_guide;
                        case ABOUT -> R.string.polish_022;
                        default -> R.string.help_open_tool;
                    });
                    jump.setAllCaps(false);
                    jump.setMinimumHeight(minTouch);
                    jump.setTextColor(palette.onAccent);
                    jump.setTypeface(UiComponents.typeface(true, false));
                    GradientDrawable bg = new GradientDrawable();
                    bg.setColor(palette.accent);
                    bg.setCornerRadius(Math.round(10 * d));
                    jump.setBackground(bg);
                    jump.setStateListAnimator(null);
                    LinearLayout.LayoutParams jlp = new LinearLayout.LayoutParams(-1, -2);
                    jlp.topMargin = dp8;
                    jump.setOnClickListener(v -> onAction.accept(topic.action()));
                    detailBox.addView(jump, jlp);
                }

                Runnable updateHeader = () -> {
                    boolean open = detailBox.getVisibility() == View.VISIBLE;
                    header.setStateDescription(context.getString(open ? R.string.ux_expanded : R.string.ux_collapsed));
                    var arrow = androidx.appcompat.content.res.AppCompatResources.getDrawable(context, R.drawable.ic_chevron).mutate();
                    arrow.setTint(palette.accent);
                    var rotated = new android.graphics.drawable.RotateDrawable();
                    rotated.setDrawable(arrow);
                    rotated.setFromDegrees(open ? -90f : 90f);
                    rotated.setToDegrees(open ? -90f : 90f);
                    rotated.setLevel(1);
                    titleView.setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, rotated, null);
                };
                updateHeader.run();
                header.setOnClickListener(v -> {
                    boolean nowOpen = detailBox.getVisibility() != View.VISIBLE;
                    if (nowOpen) expandedIds.add(topic.id());
                    else expandedIds.remove(topic.id());
                    detailBox.setVisibility(nowOpen ? View.VISIBLE : View.GONE);
                    updateHeader.run();
                });

                card.addView(header);
                card.addView(detailBox);

                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
                clp.bottomMargin = dp8;
                listHost.addView(card, clp);
            }
        };

        Button[] tabBtns = new Button[tabLabels.length];
        Runnable updateTabButtons = () -> {
            for (int i = 0; i < tabLabels.length; i++) {
                boolean active = sectionHolder[0] == i;
                Button btn = tabBtns[i];
                if (btn == null) continue;
                btn.setSelected(active);
                btn.setTextColor(active ? palette.onAccent : palette.ink);
                btn.setTypeface(UiComponents.typeface(active, false));
                GradientDrawable bg = new GradientDrawable();
                bg.setColor(active ? palette.accent : palette.surface);
                bg.setStroke(Math.round(1 * d), palette.hairline);
                bg.setCornerRadius(Math.round(10 * d));
                btn.setBackground(bg);
            }
        };

        for (int i = 0; i < tabLabels.length; i++) {
            final int idx = i;
            Button btn = new Button(context);
            btn.setText(tabLabels[i]);
            btn.setAllCaps(false);
            btn.setSingleLine(false);
            btn.setMinimumWidth(minTouch);
            btn.setGravity(Gravity.CENTER);
            btn.setMinimumHeight(minTouch);
            btn.setTextSize(13);
            btn.setPadding(dp8, dp8, dp8, dp8);
            btn.setStateListAnimator(null);
            btn.setOnClickListener(v -> {
                sectionHolder[0] = idx;
                queryHolder[0] = "";
                search.setText("");
                updateTabButtons.run();
            });
            tabBtns[i] = btn;
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-2, -2, 1f);
            if (i < tabLabels.length - 1) blp.setMarginEnd(Math.round(6 * d));
            tabRow.addView(btn, blp);
        }
        updateTabButtons.run();
        android.widget.HorizontalScrollView tabs = new android.widget.HorizontalScrollView(context);
        tabs.setFillViewport(true);
        tabs.setScrollbarFadingEnabled(false);
        tabs.addView(tabRow);
        page.addView(tabs, new LinearLayout.LayoutParams(-1, -2));
        tabs.post(() -> tabs.scrollTo(Math.max(0, tabBtns[sectionHolder[0]].getLeft() - dp8), 0));

        View spacer2 = new View(context);
        page.addView(spacer2, new LinearLayout.LayoutParams(1, dp12));
        page.addView(listHost);

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                queryHolder[0] = s == null ? "" : s.toString();
                populate.run();
            }
            @Override public void afterTextChanged(Editable s) { }
        });

        populate.run();
    }
}
