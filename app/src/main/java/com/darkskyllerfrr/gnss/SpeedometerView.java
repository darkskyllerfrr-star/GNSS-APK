package com.darkskyllerfrr.gnss;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;

import java.util.Locale;

public class SpeedometerView extends View {
    private static final float MAX_SPEED_KMH = 250.0f;
    private static final float START_ANGLE = 135.0f;
    private static final float SWEEP_ANGLE = 270.0f;

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint progressPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tickPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint valuePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint unitPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF arcBounds = new RectF();
    private float speedKmh;
    private boolean hasFix;

    public SpeedometerView(Context context, AttributeSet attrs) {
        super(context, attrs);
        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setStrokeCap(Paint.Cap.ROUND);
        trackPaint.setColor(getResources().getColor(R.color.gauge_track, getContext().getTheme()));
        progressPaint.setStyle(Paint.Style.STROKE);
        progressPaint.setStrokeCap(Paint.Cap.ROUND);
        progressPaint.setColor(getResources().getColor(R.color.accent, getContext().getTheme()));
        tickPaint.setStyle(Paint.Style.STROKE);
        tickPaint.setStrokeCap(Paint.Cap.ROUND);
        tickPaint.setColor(getResources().getColor(R.color.text_secondary, getContext().getTheme()));
        valuePaint.setColor(getResources().getColor(R.color.text_primary, getContext().getTheme()));
        valuePaint.setTextAlign(Paint.Align.CENTER);
        valuePaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        unitPaint.setColor(getResources().getColor(R.color.text_secondary, getContext().getTheme()));
        unitPaint.setTextAlign(Paint.Align.CENTER);
    }

    public void setSpeedKmh(float speedKmh) {
        this.speedKmh = Math.max(0.0f, speedKmh);
        hasFix = true;
        setContentDescription(getContext().getString(R.string.speed_value_description, this.speedKmh));
        invalidate();
    }

    public void clearSpeed() {
        speedKmh = 0.0f;
        hasFix = false;
        setContentDescription(getContext().getString(R.string.speedometer_description));
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float availableWidth = getWidth() - getPaddingLeft() - getPaddingRight();
        float availableHeight = getHeight() - getPaddingTop() - getPaddingBottom();
        float size = Math.min(availableWidth, availableHeight);
        if (size <= 0.0f) {
            return;
        }
        float centerX = getPaddingLeft() + availableWidth / 2.0f;
        float centerY = getPaddingTop() + availableHeight / 2.0f;
        float radius = size * 0.36f;
        float strokeWidth = size * 0.055f;
        trackPaint.setStrokeWidth(strokeWidth);
        progressPaint.setStrokeWidth(strokeWidth);
        tickPaint.setStrokeWidth(Math.max(2.0f, size * 0.008f));
        arcBounds.set(centerX - radius, centerY - radius, centerX + radius, centerY + radius);
        canvas.drawArc(arcBounds, START_ANGLE, SWEEP_ANGLE, false, trackPaint);
        if (hasFix) {
            float fraction = Math.min(speedKmh / MAX_SPEED_KMH, 1.0f);
            canvas.drawArc(arcBounds, START_ANGLE, SWEEP_ANGLE * fraction, false, progressPaint);
        }
        drawTicks(canvas, centerX, centerY, radius, strokeWidth, size);
        valuePaint.setTextSize(size * 0.18f);
        unitPaint.setTextSize(size * 0.055f);
        String value = hasFix ? String.format(Locale.getDefault(), "%.0f", speedKmh) : "--";
        canvas.drawText(value, centerX, centerY + size * 0.06f, valuePaint);
        canvas.drawText(getContext().getString(R.string.speed_unit), centerX, centerY + size * 0.17f, unitPaint);
    }

    private void drawTicks(
            Canvas canvas,
            float centerX,
            float centerY,
            float radius,
            float strokeWidth,
            float size
    ) {
        for (int index = 0; index <= 5; index++) {
            double angle = Math.toRadians(START_ANGLE + SWEEP_ANGLE * index / 5.0f);
            float outerRadius = radius - strokeWidth * 0.9f;
            float innerRadius = outerRadius - size * 0.035f;
            float startX = centerX + (float) Math.cos(angle) * innerRadius;
            float startY = centerY + (float) Math.sin(angle) * innerRadius;
            float endX = centerX + (float) Math.cos(angle) * outerRadius;
            float endY = centerY + (float) Math.sin(angle) * outerRadius;
            canvas.drawLine(startX, startY, endX, endY, tickPaint);
        }
    }
}
