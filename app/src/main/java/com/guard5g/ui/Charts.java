package com.guard5g.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.widget.LinearLayout;
import com.guard5g.util.Formatters;
import java.util.List;

/** Lightweight, theme-aware, accessible native Canvas visualizations. */
public final class Charts {
    public record Slice(String label, long value, int color) { }

    private Charts() { }

    private static final int[] LIGHT_COLORS = {0xffad351c, 0xff2b7a78, 0xffb36b00, 0xff2768b2, 0xff8c2f5b, 0xff6e6a61};
    private static final int[] DARK_COLORS = {0xffffac91, 0xff80cbc4, 0xffffcc80, 0xff90caf9, 0xfff48fb1, 0xffc0bcb0};

    /** Centralized semantic palette shared across proportional bars, donuts, and legends. */
    public static int semanticColor(int index, boolean dark) {
        int[] table = dark ? DARK_COLORS : LIGHT_COLORS;
        int safeIndex = Math.floorMod(index, table.length);
        return table[safeIndex];
    }

    public static View proportionalBar(Context context, List<Slice> slices, int trackColor,
                                       String accessibilitySummary, int heightPx) {
        View view = new View(context) {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final RectF rect = new RectF();

            @Override protected void onDraw(Canvas canvas) {
                super.onDraw(canvas);
                float w = getWidth();
                float h = getHeight();
                float r = h / 2f;
                paint.setColor(trackColor);
                rect.set(0, 0, w, h);
                canvas.drawRoundRect(rect, r, r, paint);

                long total = 0L;
                for (Slice s : slices) if (s.value() > 0) total += s.value();
                if (total <= 0L) return;

                float x = 0f;
                for (Slice s : slices) {
                    if (s.value() <= 0) continue;
                    float segW = (w * s.value()) / total;
                    paint.setColor(s.color());
                    rect.set(x, 0, Math.min(w, x + segW), h);
                    canvas.drawRect(rect, paint);
                    x += segW;
                }
            }
        };
        view.setLayoutParams(new LinearLayout.LayoutParams(-1, heightPx));
        view.setContentDescription(accessibilitySummary);
        return view;
    }

    public static View donutChart(Context context, List<Slice> slices, String centerTop, String centerSub,
                                    int trackColor, int inkColor, int mutedColor,
                                    String accessibilitySummary, int sizePx) {
        View view = new View(context) {
            private final Paint arcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final RectF oval = new RectF();

            @Override protected void onDraw(Canvas canvas) {
                super.onDraw(canvas);
                float size = Math.min(getWidth(), getHeight());
                float stroke = size * 0.14f;
                float pad = stroke / 2f + 4f;
                float left = (getWidth() - size) / 2f + pad;
                float top = (getHeight() - size) / 2f + pad;
                oval.set(left, top, left + size - 2 * pad, top + size - 2 * pad);

                arcPaint.setStyle(Paint.Style.STROKE);
                arcPaint.setStrokeWidth(stroke);
                arcPaint.setColor(trackColor);
                canvas.drawArc(oval, 0, 360, false, arcPaint);

                long total = 0L;
                for (Slice s : slices) if (s.value() > 0) total += s.value();
                if (total > 0L) {
                    float startAngle = -90f;
                    for (Slice s : slices) {
                        if (s.value() <= 0) continue;
                        float sweep = (360f * s.value()) / total;
                        arcPaint.setColor(s.color());
                        canvas.drawArc(oval, startAngle, sweep, false, arcPaint);
                        startAngle += sweep;
                    }
                }

                textPaint.setTextAlign(Paint.Align.CENTER);
                textPaint.setColor(inkColor);
                textPaint.setTextSize(android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP,
                        24, getResources().getDisplayMetrics()));
                textPaint.setTypeface(UiComponents.typeface(true, true));
                float cx = getWidth() / 2f;
                float cy = getHeight() / 2f;
                canvas.drawText(centerTop, cx, cy + size * 0.04f, textPaint);

                textPaint.setColor(mutedColor);
                textPaint.setTextSize(android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP,
                        12, getResources().getDisplayMetrics()));
                textPaint.setTypeface(UiComponents.typeface(false, false));
                canvas.drawText(centerSub, cx, cy + size * 0.16f, textPaint);
            }
        };
        float fontScale = context.getResources().getConfiguration().fontScale;
        int available = context.getResources().getDisplayMetrics().widthPixels
                - Math.round(64 * context.getResources().getDisplayMetrics().density);
        int adaptiveSize = Math.max(sizePx, Math.min(available, Math.round(sizePx * fontScale)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(adaptiveSize, adaptiveSize);
        lp.gravity = android.view.Gravity.CENTER_HORIZONTAL;
        view.setLayoutParams(lp);
        view.setContentDescription(accessibilitySummary);
        return view;
    }

    public static View sparkline(Context context, List<Double> values, int lineColor, int gridColor,
                                 String accessibilitySummary, int heightPx) {
        View view = new View(context) {
            private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

            @Override protected void onDraw(Canvas canvas) {
                super.onDraw(canvas);
                float w = getWidth();
                float h = getHeight();
                gridPaint.setColor(gridColor);
                gridPaint.setStrokeWidth(2f);
                canvas.drawLine(0, h - 4f, w, h - 4f, gridPaint);

                if (values == null || values.size() < 2) return;
                double max = 0.0;
                for (double v : values) if (v > max) max = v;
                if (max <= 0.0) max = 1.0;

                linePaint.setStyle(Paint.Style.STROKE);
                linePaint.setStrokeWidth(5f);
                linePaint.setStrokeCap(Paint.Cap.ROUND);
                linePaint.setColor(lineColor);

                float padX = 8f;
                float usableW = Math.max(1f, w - 2 * padX);
                float usableH = Math.max(1f, h - 16f);
                int n = values.size();
                for (int i = 0; i < n - 1; i++) {
                    float x1 = padX + (usableW * i) / (n - 1);
                    float y1 = 8f + usableH * (float) (1.0 - values.get(i) / max);
                    float x2 = padX + (usableW * (i + 1)) / (n - 1);
                    float y2 = 8f + usableH * (float) (1.0 - values.get(i + 1) / max);
                    canvas.drawLine(x1, y1, x2, y2, linePaint);
                }
            }
        };
        view.setLayoutParams(new LinearLayout.LayoutParams(-1, heightPx));
        view.setContentDescription(accessibilitySummary);
        return view;
    }

    public static int[] hourlyFallbacks(List<com.guard5g.History.Entry> entries, long from, long until, java.time.ZoneId zone) {
        int[] counts = new int[24];
        for (var e : entries) {
            if (e.time() >= from && e.time() <= until && "fallback_alert".equals(e.eventType())) {
                int h = java.time.Instant.ofEpochMilli(e.time()).atZone(zone).getHour();
                counts[h]++;
            }
        }
        return counts;
    }

    public static boolean[] observedHours(List<com.guard5g.ActivityData.Interval> intervals,
                                          long from, long until, java.time.ZoneId zone) {
        boolean[] observed = new boolean[24];
        for (var iv : intervals) {
            long start = Math.max(iv.start(), from + iv.clockOffset());
            long end = Math.min(iv.end(), until + iv.clockOffset());
            if (end <= start) continue;
            var zStart = java.time.Instant.ofEpochMilli(start - iv.clockOffset()).atZone(zone);
            var zEnd = java.time.Instant.ofEpochMilli(end - iv.clockOffset()).atZone(zone);
            long hoursSpan = Math.min(24L, java.time.Duration.between(zStart, zEnd).toHours() + 1L);
            for (int step = 0; step < hoursSpan; step++) {
                int h = (zStart.getHour() + step) % 24;
                observed[h] = true;
            }
        }
        return observed;
    }

    public static String formatBudgetStatus(long usedBytes, long limitMb) {
        if (limitMb <= 0) return "No budget set";
        if (usedBytes < 0) return "Unavailable / " + Formatters.formatDecimalBytes(limitMb * 1_000_000L);
        double pct = (usedBytes * 100.0) / (limitMb * 1_000_000.0);
        String state = pct >= 100.0 ? "Exceeded" : pct >= 80.0 ? "Warning" : "Normal";
        return Formatters.formatDecimalBytes(usedBytes) + " / " + Formatters.formatDecimalBytes(limitMb * 1_000_000L)
                + " (" + Math.round(pct) + "% - " + state + ")";
    }
}
