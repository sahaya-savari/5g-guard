package com.guard5g.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;
import android.widget.LinearLayout;
import com.guard5g.ActivityData;
import com.guard5g.analytics.SignalAnalytics;
import com.guard5g.util.Formatters;
import java.util.List;
import java.util.function.Consumer;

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
                float gap = slices.stream().filter(s -> s.value() > 0).count() > 1
                        ? Math.max(2f, 2f * getResources().getDisplayMetrics().density) : 0f;
                paint.setColor(trackColor);
                rect.set(0, 0, w, h);
                canvas.drawRoundRect(rect, r, r, paint);

                long total = 0L;
                int count = 0;
                for (Slice s : slices) if (s.value() > 0) { total += s.value(); count++; }
                if (total <= 0L) return;

                float usableW = Math.max(1f, w - gap * Math.max(0, count - 1));
                float x = 0f;
                int idx = 0;
                for (Slice s : slices) {
                    if (s.value() <= 0) continue;
                    float segW = Math.max(r * 0.6f, (usableW * s.value()) / total);
                    float right = (idx == count - 1) ? w : Math.min(w, x + segW);
                    paint.setColor(s.color());
                    rect.set(x, 0, right, h);
                    canvas.drawRoundRect(rect, r, r, paint);
                    x = right + gap;
                    idx++;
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
                arcPaint.setStrokeCap(Paint.Cap.ROUND);
                arcPaint.setStrokeWidth(stroke);
                arcPaint.setColor(trackColor);
                canvas.drawArc(oval, 0, 360, false, arcPaint);

                long total = 0L;
                int sliceCount = 0;
                for (Slice s : slices) if (s.value() > 0) { total += s.value(); sliceCount++; }
                if (total > 0L) {
                    float gapDeg = sliceCount > 1 ? 6f : 0f;
                    float startAngle = -90f;
                    for (Slice s : slices) {
                        if (s.value() <= 0) continue;
                        float sweep = (360f * s.value()) / total;
                        float drawSweep = sliceCount > 1 ? Math.max(2f, sweep - gapDeg) : sweep;
                        arcPaint.setColor(s.color());
                        canvas.drawArc(oval, startAngle + (gapDeg / 2f), drawSweep, false, arcPaint);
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
        return sparkline(context, values, lineColor, gridColor, accessibilitySummary, heightPx, 0.0);
    }

    public static View sparkline(Context context, List<Double> values, int lineColor, int gridColor,
                                 String accessibilitySummary, int heightPx, double minScaleMax) {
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
                double max = Math.max(0.0, minScaleMax);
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
            if (e.time() >= from && e.time() < until && "fallback_alert".equals(e.eventType())) {
                int h = java.time.Instant.ofEpochMilli(e.time()).atZone(zone).getHour();
                counts[h]++;
            }
        }
        return counts;
    }

    public static boolean[] observedHours(List<com.guard5g.ActivityData.Interval> intervals,
                                          long from, long until, java.time.ZoneId zone) {
        boolean[] observed = new boolean[24];
        var exposure = com.guard5g.analytics.ObservationHours.duration(intervals, from, until, zone);
        for (int i = 0; i < 24; i++) observed[i] = exposure[i] > 0;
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

    public static View signalLineChart(Context context,
                                       List<List<SignalAnalytics.Sample>> segments,
                                       SignalAnalytics.Metric metric,
                                       long from, long until,
                                       int lineColor, int gridColor, int textColor,
                                       String accessibilitySummary, int heightPx,
                                       Consumer<SignalAnalytics.Sample> onSelect) {
        View view = new View(context) {
            private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final List<SignalAnalytics.Sample> flatPoints = new java.util.ArrayList<>();
            private final List<Float> flatX = new java.util.ArrayList<>();
            private int selected;
            private int tapped = -1;

            @Override protected void onDraw(Canvas canvas) {
                super.onDraw(canvas);
                flatPoints.clear();
                flatX.clear();
                float w = getWidth();
                float h = getHeight();
                float d = getResources().getDisplayMetrics().density;
                labelPaint.setTextSize(12f * getResources().getDisplayMetrics().scaledDensity);
                float padLeft = Math.max(40f * d, labelPaint.measureText("-000") + 6f * d);
                float padRight = 10f * d;
                float padTop = 14f * d;
                float padBottom = 14f * d;
                float plotW = Math.max(1f, w - padLeft - padRight);
                float plotH = Math.max(1f, h - padTop - padBottom);

                gridPaint.setColor(gridColor);
                gridPaint.setStrokeWidth(Math.max(1f, d));
                canvas.drawLine(padLeft, padTop, w - padRight, padTop, gridPaint);
                canvas.drawLine(padLeft, padTop + plotH, w - padRight, padTop + plotH, gridPaint);

                int minVal = Integer.MAX_VALUE;
                int maxVal = Integer.MIN_VALUE;
                for (var seg : segments) {
                    for (var s : seg) {
                        Integer v = s.metricValue(metric);
                        if (v != null) {
                            minVal = Math.min(minVal, v);
                            maxVal = Math.max(maxVal, v);
                        }
                    }
                }
                if (minVal == Integer.MAX_VALUE) return;
                if (minVal == maxVal) {
                    minVal -= 2;
                    maxVal += 2;
                }
                labelPaint.setColor(textColor);

                labelPaint.setTextAlign(Paint.Align.RIGHT);
                canvas.drawText(String.valueOf(maxVal), padLeft - 4f * d, padTop + 8f * d, labelPaint);
                canvas.drawText(String.valueOf(minVal), padLeft - 4f * d, padTop + plotH, labelPaint);

                linePaint.setStyle(Paint.Style.STROKE);
                linePaint.setStrokeWidth(2.4f * d);
                linePaint.setStrokeCap(Paint.Cap.ROUND);
                linePaint.setColor(lineColor);
                dotPaint.setStyle(Paint.Style.FILL);
                dotPaint.setColor(lineColor);

                long span = Math.max(1L, until - from);
                float spanVal = Math.max(1f, (float) (maxVal - minVal));
                for (var seg : segments) {
                    float prevX = Float.NaN, prevY = Float.NaN;
                    for (var s : seg) {
                        Integer v = s.metricValue(metric);
                        if (v == null) continue;
                        float ratioX = Math.max(0f, Math.min(1f, (s.time() - from) / (float) span));
                        float x = padLeft + ratioX * plotW;
                        float y = padTop + plotH * (1f - (v - minVal) / spanVal);
                        if (!Float.isNaN(prevX)) {
                            canvas.drawLine(prevX, prevY, x, y, linePaint);
                        }
                        canvas.drawCircle(x, y, 3.2f * d, dotPaint);
                        if (onSelect != null && selected == flatPoints.size()) {
                            canvas.drawCircle(x, y, 6f * d, linePaint);
                        }
                        flatPoints.add(s);
                        flatX.add(x);
                        prevX = x;
                        prevY = y;
                    }
                }
            }

            @Override public boolean onTouchEvent(MotionEvent event) {
                if (onSelect != null && !flatPoints.isEmpty() && event.getAction() == MotionEvent.ACTION_UP) {
                    float tapX = event.getX();
                    int bestIdx = 0;
                    float bestDist = Float.MAX_VALUE;
                    for (int i = 0; i < flatX.size(); i++) {
                        float dist = Math.abs(flatX.get(i) - tapX);
                        if (dist < bestDist) {
                            bestDist = dist;
                            bestIdx = i;
                        }
                    }
                    tapped = bestIdx;
                    return performClick();
                }
                return event.getAction() == MotionEvent.ACTION_DOWN || super.onTouchEvent(event);
            }

            @Override public boolean performClick() {
                super.performClick();
                if (onSelect == null || flatPoints.isEmpty()) return false;
                selected = tapped >= 0 ? tapped : (selected + 1) % flatPoints.size();
                tapped = -1;
                onSelect.accept(flatPoints.get(selected));
                invalidate();
                return true;
            }
        };
        view.setLayoutParams(new LinearLayout.LayoutParams(-1, heightPx));
        view.setContentDescription(accessibilitySummary);
        view.setClickable(onSelect != null);
        view.setFocusable(onSelect != null);
        return view;
    }

    public static View forecastChart(Context context,
                                     List<Long> cumulativeRecordedBytes,
                                     long estimatedCycleTotalBytes,
                                     long limitBytes,
                                     int totalCycleDays,
                                     int solidColor,
                                     int forecastColor,
                                     int limitColor,
                                     int gridColor,
                                     String accessibilitySummary,
                                     int heightPx) {
        View view = new View(context) {
            private final float d = getResources().getDisplayMetrics().density;
            private final Paint solidPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final Paint dashPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final Paint limitPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final DashPathEffect limitEffect = new DashPathEffect(new float[]{8f * d, 5f * d}, 0);
            private final DashPathEffect dashEffect = new DashPathEffect(new float[]{6f * d, 4f * d}, 0);

            @Override protected void onDraw(Canvas canvas) {
                super.onDraw(canvas);
                float w = getWidth();
                float h = getHeight();
                float pad = 8f * d;
                float plotW = Math.max(1f, w - 2f * pad);
                float plotH = Math.max(1f, h - 2f * pad);

                gridPaint.setColor(gridColor);
                gridPaint.setStrokeWidth(Math.max(1f, d));
                canvas.drawLine(pad, pad + plotH, pad + plotW, pad + plotH, gridPaint);

                long maxVal = Math.max(1L, Math.max(estimatedCycleTotalBytes, limitBytes));
                if (cumulativeRecordedBytes != null) {
                    for (Long v : cumulativeRecordedBytes) if (v != null) maxVal = Math.max(maxVal, v);
                }
                int days = Math.max(2, totalCycleDays);

                if (limitBytes > 0) {
                    limitPaint.setStyle(Paint.Style.STROKE);
                    limitPaint.setStrokeWidth(1.5f * d);
                    limitPaint.setColor(limitColor);
                    limitPaint.setPathEffect(limitEffect);
                    float ly = pad + plotH * (1f - (float) ((double) limitBytes / maxVal));
                    canvas.drawLine(pad, ly, pad + plotW, ly, limitPaint);
                }

                if (cumulativeRecordedBytes == null || cumulativeRecordedBytes.isEmpty()) return;
                solidPaint.setStyle(Paint.Style.STROKE);
                solidPaint.setStrokeWidth(2.6f * d);
                solidPaint.setStrokeCap(Paint.Cap.ROUND);
                solidPaint.setColor(solidColor);

                float lastX = pad;
                float lastY = pad + plotH;
                int n = cumulativeRecordedBytes.size();
                for (int i = 0; i < n; i++) {
                    if (cumulativeRecordedBytes.get(i) == null || cumulativeRecordedBytes.get(i) < 0) return;
                    long val = cumulativeRecordedBytes.get(i);
                    float x = pad + plotW * (float) i / Math.max(1, days - 1);
                    float y = pad + plotH * (1f - (float) ((double) val / maxVal));
                    if (i > 0) canvas.drawLine(lastX, lastY, x, y, solidPaint);
                    lastX = x;
                    lastY = y;
                }

                if (estimatedCycleTotalBytes >= 0 && n < days) {
                    dashPaint.setStyle(Paint.Style.STROKE);
                    dashPaint.setStrokeWidth(2.4f * d);
                    dashPaint.setColor(forecastColor);
                    dashPaint.setPathEffect(dashEffect);
                    float endX = pad + plotW;
                    float endY = pad + plotH * (1f - (float) ((double) estimatedCycleTotalBytes / maxVal));
                    canvas.drawLine(lastX, lastY, endX, endY, dashPaint);
                }
            }
        };
        view.setLayoutParams(new LinearLayout.LayoutParams(-1, heightPx));
        view.setContentDescription(accessibilitySummary);
        return view;
    }

    public static View timelineStrip(Context context,
                                     List<ActivityData.Interval> intervals,
                                     long from, long until,
                                     boolean dark, int gapColor,
                                     String accessibilitySummary, int heightPx) {
        return timelineStrip(context, intervals, from, until, dark, semanticColor(0, dark), gapColor,
                accessibilitySummary, heightPx);
    }

    public static View timelineStrip(Context context,
                                     List<ActivityData.Interval> intervals,
                                     long from, long until,
                                     boolean dark, int primaryColor, int gapColor,
                                     String accessibilitySummary, int heightPx) {
        View view = new View(context) {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final RectF rect = new RectF();

            @Override protected void onDraw(Canvas canvas) {
                super.onDraw(canvas);
                float w = getWidth();
                float h = getHeight();
                paint.setColor(gapColor);
                rect.set(0, 0, w, h);
                canvas.drawRoundRect(rect, h / 3f, h / 3f, paint);

                long window = Math.max(1L, until - from);
                if (intervals == null) return;
                for (var iv : intervals) {
                    long start = Math.max(from, iv.start() - iv.clockOffset());
                    long end = Math.min(until, iv.end() - iv.clockOffset());
                    if (end <= start) continue;
                    int idx = ActivityData.CONNECTIONS.indexOf(iv.connection());
                    if (idx < 0) idx = 5;
                    paint.setColor(idx == 0 ? primaryColor : semanticColor(idx, dark));
                    float left = (float) ((start - from) * (double) w / window);
                    float right = (float) ((end - from) * (double) w / window);

                    rect.set(left, 0, Math.min(w, right), h);
                    canvas.drawRect(rect, paint);
                }
            }
        };
        view.setLayoutParams(new LinearLayout.LayoutParams(-1, heightPx));
        view.setContentDescription(accessibilitySummary);
        return view;
    }
}
