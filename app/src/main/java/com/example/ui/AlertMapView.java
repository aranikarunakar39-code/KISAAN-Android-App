package com.example.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.example.R;
import com.example.data.AlertGeoHelper;
import com.example.model.DiseaseAlert;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Native Canvas map view for verified Nearby Disease Alerts (no WebView, no API key).
 * Uses real equirectangular lat/lon projection and real Haversine km scale bars.
 * Never invents coordinates — shows an honest empty state when none exist.
 */
public class AlertMapView extends View {
    public interface OnAlertSelectedListener {
        void onAlertSelected(DiseaseAlert alert);
    }

    private final List<DiseaseAlert> plottedAlerts = new ArrayList<>();
    private final List<Float> pinX = new ArrayList<>();
    private final List<Float> pinY = new ArrayList<>();

    private Double farmerLat;
    private Double farmerLon;
    private long selectedAlertId = -1L;
    private OnAlertSelectedListener listener;

    private double minLat = 0.0, maxLat = 1.0, minLon = 0.0, maxLon = 1.0;

    private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint axisTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint emptyTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pinPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint haloPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint selectedRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint farmerOuterPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint farmerInnerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint scalePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint scaleBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint scaleTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path pinPath = new Path();
    private final RectF scaleRect = new RectF();

    private float downX;
    private float downY;

    public AlertMapView(Context context) {
        super(context);
        init(context);
    }

    public AlertMapView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public AlertMapView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        setClickable(true);
        setFocusable(true);
        setContentDescription(context.getString(R.string.alert_view_map));

        bgPaint.setColor(ContextCompat.getColor(context, R.color.mint_tint));
        bgPaint.setStyle(Paint.Style.FILL);

        gridPaint.setColor(ContextCompat.getColor(context, R.color.mint_outline));
        gridPaint.setStrokeWidth(dp(1));
        gridPaint.setStyle(Paint.Style.STROKE);
        gridPaint.setPathEffect(new DashPathEffect(new float[]{dp(4), dp(4)}, 0));

        axisTextPaint.setColor(ContextCompat.getColor(context, R.color.text_muted));
        axisTextPaint.setTextSize(sp(10f));
        axisTextPaint.setTypeface(Typeface.MONOSPACE);

        emptyTextPaint.setColor(ContextCompat.getColor(context, R.color.text_muted));
        emptyTextPaint.setTextSize(sp(13f));
        emptyTextPaint.setTextAlign(Paint.Align.CENTER);

        pinPaint.setStyle(Paint.Style.FILL);

        haloPaint.setColor(ContextCompat.getColor(context, R.color.white));
        haloPaint.setStyle(Paint.Style.STROKE);
        haloPaint.setStrokeWidth(dp(2));

        selectedRingPaint.setColor(ContextCompat.getColor(context, R.color.text_primary));
        selectedRingPaint.setStyle(Paint.Style.STROKE);
        selectedRingPaint.setStrokeWidth(dp(2.5f));

        farmerOuterPaint.setColor(0x331D4ED8);
        farmerOuterPaint.setStyle(Paint.Style.FILL);

        farmerInnerPaint.setColor(0xFF1D4ED8);
        farmerInnerPaint.setStyle(Paint.Style.FILL);

        scalePaint.setColor(ContextCompat.getColor(context, R.color.text_primary));
        scalePaint.setStrokeWidth(dp(2));
        scalePaint.setStyle(Paint.Style.STROKE);

        scaleBgPaint.setColor(ContextCompat.getColor(context, R.color.surface_card));
        scaleBgPaint.setAlpha(220);
        scaleBgPaint.setStyle(Paint.Style.FILL);

        scaleTextPaint.setColor(ContextCompat.getColor(context, R.color.text_primary));
        scaleTextPaint.setTextSize(sp(10.5f));
        scaleTextPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
    }

    public void setOnAlertSelectedListener(OnAlertSelectedListener listener) {
        this.listener = listener;
    }

    public void setAlerts(@Nullable List<DiseaseAlert> alerts,
                          @Nullable Double farmerLat,
                          @Nullable Double farmerLon) {
        this.plottedAlerts.clear();
        this.farmerLat = farmerLat;
        this.farmerLon = farmerLon;

        boolean stillPresent = false;
        if (alerts != null) {
            for (DiseaseAlert a : alerts) {
                if (a != null && a.isVerified() && a.hasCoordinates()) {
                    this.plottedAlerts.add(a);
                    if (a.id == selectedAlertId) {
                        stillPresent = true;
                    }
                }
            }
        }
        if (!stillPresent) {
            selectedAlertId = -1L;
        }
        computeBounds();
        invalidate();
    }

    public void selectAlert(long alertId) {
        this.selectedAlertId = alertId;
        invalidate();
    }

    public long getSelectedAlertId() {
        return selectedAlertId;
    }

    public int getPlottedCount() {
        return plottedAlerts.size();
    }

    private void computeBounds() {
        boolean hasAny = false;
        double sLat = 90.0, nLat = -90.0, wLon = 180.0, eLon = -180.0;

        for (DiseaseAlert a : plottedAlerts) {
            hasAny = true;
            sLat = Math.min(sLat, a.latitude);
            nLat = Math.max(nLat, a.latitude);
            wLon = Math.min(wLon, a.longitude);
            eLon = Math.max(eLon, a.longitude);
        }
        if (farmerLat != null && farmerLon != null
                && !Double.isNaN(farmerLat) && !Double.isNaN(farmerLon)) {
            hasAny = true;
            sLat = Math.min(sLat, farmerLat);
            nLat = Math.max(nLat, farmerLat);
            wLon = Math.min(wLon, farmerLon);
            eLon = Math.max(eLon, farmerLon);
        }

        if (!hasAny) {
            minLat = 0.0;
            maxLat = 1.0;
            minLon = 0.0;
            maxLon = 1.0;
            return;
        }

        double latSpan = Math.max(0.08, nLat - sLat);
        double lonSpan = Math.max(0.08, eLon - wLon);
        double latPad = latSpan * 0.25;
        double lonPad = lonSpan * 0.25;

        minLat = sLat - latPad;
        maxLat = nLat + latPad;
        minLon = wLon - lonPad;
        maxLon = eLon + lonPad;
    }

    private float projectX(double lon, float left, float width) {
        double ratio = (lon - minLon) / Math.max(1e-6, (maxLon - minLon));
        return left + (float) (ratio * width);
    }

    private float projectY(double lat, float top, float height) {
        double ratio = (maxLat - lat) / Math.max(1e-6, (maxLat - minLat));
        return top + (float) (ratio * height);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        canvas.drawRect(0, 0, w, h, bgPaint);

        float padLeft = dp(18);
        float padRight = dp(18);
        float padTop = dp(22);
        float padBottom = dp(28);
        float plotW = Math.max(1f, w - padLeft - padRight);
        float plotH = Math.max(1f, h - padTop - padBottom);

        // Draw subtle lat/lon grid
        int gridLines = 4;
        for (int i = 0; i <= gridLines; i++) {
            float fx = padLeft + (plotW * i / gridLines);
            float fy = padTop + (plotH * i / gridLines);
            canvas.drawLine(fx, padTop, fx, padTop + plotH, gridPaint);
            canvas.drawLine(padLeft, fy, padLeft + plotW, fy, gridPaint);
        }

        pinX.clear();
        pinY.clear();

        if (plottedAlerts.isEmpty()) {
            drawEmptyMessage(canvas, w, h);
            if (farmerLat != null && farmerLon != null) {
                drawFarmerMarker(canvas, projectX(farmerLon, padLeft, plotW),
                        projectY(farmerLat, padTop, plotH));
                drawScaleBar(canvas, padLeft, h - dp(10), plotW);
            }
            return;
        }

        // Axis corner coordinate labels (real bounds)
        String nwLabel = String.format(Locale.US, "%.2f°, %.2f°", maxLat, minLon);
        String seLabel = String.format(Locale.US, "%.2f°, %.2f°", minLat, maxLon);
        canvas.drawText(nwLabel, padLeft, padTop - dp(6), axisTextPaint);
        float seW = axisTextPaint.measureText(seLabel);
        canvas.drawText(seLabel, padLeft + plotW - seW, h - dp(10), axisTextPaint);

        // Farmer marker (real GPS only)
        if (farmerLat != null && farmerLon != null) {
            drawFarmerMarker(canvas, projectX(farmerLon, padLeft, plotW),
                    projectY(farmerLat, padTop, plotH));
        }

        // Draw pins
        int selectedIdx = -1;
        for (int i = 0; i < plottedAlerts.size(); i++) {
            DiseaseAlert a = plottedAlerts.get(i);
            float px = projectX(a.longitude, padLeft, plotW);
            float py = projectY(a.latitude, padTop, plotH);
            pinX.add(px);
            pinY.add(py);
            if (a.id == selectedAlertId) {
                selectedIdx = i;
            } else {
                drawPin(canvas, px, py, colorForSeverity(a.severity), false);
            }
        }
        // Draw selected pin on top
        if (selectedIdx >= 0) {
            DiseaseAlert a = plottedAlerts.get(selectedIdx);
            drawPin(canvas, pinX.get(selectedIdx), pinY.get(selectedIdx),
                    colorForSeverity(a.severity), true);
        }

        drawScaleBar(canvas, padLeft, h - dp(10), plotW);
    }

    private void drawPin(Canvas canvas, float cx, float tipY, int color, boolean selected) {
        float radius = selected ? dp(11) : dp(9);
        float headY = tipY - dp(18);

        if (selected) {
            canvas.drawCircle(cx, headY, radius + dp(5), selectedRingPaint);
        }

        pinPath.reset();
        pinPath.moveTo(cx, tipY);
        pinPath.lineTo(cx - radius * 0.72f, headY + radius * 0.45f);
        pinPath.lineTo(cx + radius * 0.72f, headY + radius * 0.45f);
        pinPath.close();

        pinPaint.setColor(color);
        canvas.drawPath(pinPath, pinPaint);
        canvas.drawCircle(cx, headY, radius, pinPaint);
        canvas.drawCircle(cx, headY, radius, haloPaint);

        // Small center dot
        canvas.drawCircle(cx, headY, dp(2.8f), haloPaint);
    }

    private void drawFarmerMarker(Canvas canvas, float cx, float cy) {
        canvas.drawCircle(cx, cy, dp(14), farmerOuterPaint);
        canvas.drawCircle(cx, cy, dp(6), farmerInnerPaint);
        canvas.drawCircle(cx, cy, dp(6), haloPaint);
    }

    private void drawScaleBar(Canvas canvas, float left, float baselineY, float plotW) {
        double midLat = (minLat + maxLat) / 2.0;
        Double totalKm = AlertGeoHelper.distanceKm(midLat, minLon, midLat, maxLon);
        if (totalKm == null || totalKm <= 0.05) return;

        double targetKm = totalKm * 0.25;
        double niceKm = pickNiceDistance(targetKm);
        float barW = (float) ((niceKm / totalKm) * plotW);
        barW = Math.max(dp(36), Math.min(plotW * 0.45f, barW));

        String label = niceKm < 1.0
                ? String.format(Locale.US, "%.0f m", niceKm * 1000.0)
                : String.format(Locale.US, "%.0f km", niceKm);

        scaleRect.set(left - dp(4), baselineY - dp(16), left + barW + dp(10) + scaleTextPaint.measureText(label), baselineY + dp(4));
        canvas.drawRoundRect(scaleRect, dp(6), dp(6), scaleBgPaint);

        float barY = baselineY - dp(5);
        canvas.drawLine(left, barY, left + barW, barY, scalePaint);
        canvas.drawLine(left, barY - dp(4), left, barY + dp(2), scalePaint);
        canvas.drawLine(left + barW, barY - dp(4), left + barW, barY + dp(2), scalePaint);
        canvas.drawText(label, left + barW + dp(6), baselineY - dp(1), scaleTextPaint);
    }

    private double pickNiceDistance(double rawKm) {
        double[] steps = {0.2, 0.5, 1, 2, 5, 10, 20, 50, 100, 200, 500};
        for (double s : steps) {
            if (rawKm <= s) return s;
        }
        return Math.round(rawKm / 100.0) * 100.0;
    }

    private void drawEmptyMessage(Canvas canvas, int w, int h) {
        String msg = getContext().getString(R.string.alert_empty_map);
        float maxW = w - dp(48);
        String[] words = msg.split("\\s+");
        List<String> lines = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String word : words) {
            String candidate = current.length() == 0 ? word : current + " " + word;
            if (emptyTextPaint.measureText(candidate) > maxW && current.length() > 0) {
                lines.add(current.toString());
                current = new StringBuilder(word);
            } else {
                current = new StringBuilder(candidate);
            }
        }
        if (current.length() > 0) lines.add(current.toString());

        float lineH = dp(18);
        float startY = (h / 2f) - ((lines.size() - 1) * lineH / 2f);
        for (int i = 0; i < lines.size(); i++) {
            canvas.drawText(lines.get(i), w / 2f, startY + i * lineH, emptyTextPaint);
        }
    }

    private int colorForSeverity(String severity) {
        if ("HIGH".equalsIgnoreCase(severity)) {
            return ContextCompat.getColor(getContext(), R.color.coral_danger);
        } else if ("MODERATE".equalsIgnoreCase(severity)) {
            return ContextCompat.getColor(getContext(), R.color.amber_warning);
        }
        return ContextCompat.getColor(getContext(), R.color.mint_primary);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_DOWN) {
            downX = event.getX();
            downY = event.getY();
            return true;
        } else if (event.getAction() == MotionEvent.ACTION_UP) {
            float dx = event.getX() - downX;
            float dy = event.getY() - downY;
            if (Math.hypot(dx, dy) < dp(16)) {
                handleTap(event.getX(), event.getY());
                performClick();
            }
            return true;
        }
        return super.onTouchEvent(event);
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    private void handleTap(float x, float y) {
        if (plottedAlerts.isEmpty() || pinX.size() != plottedAlerts.size()) return;
        float hitRadius = dp(32);
        int bestIdx = -1;
        float bestDist = hitRadius;

        for (int i = 0; i < plottedAlerts.size(); i++) {
            float cx = pinX.get(i);
            float cy = pinY.get(i) - dp(12);
            float d = (float) Math.hypot(x - cx, y - cy);
            if (d <= bestDist) {
                bestDist = d;
                bestIdx = i;
            }
        }

        if (bestIdx >= 0) {
            DiseaseAlert picked = plottedAlerts.get(bestIdx);
            selectedAlertId = picked.id;
            invalidate();
            if (listener != null) {
                listener.onAlertSelected(picked);
            }
        }
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }

    private float sp(float value) {
        return value * getResources().getDisplayMetrics().scaledDensity;
    }
}
