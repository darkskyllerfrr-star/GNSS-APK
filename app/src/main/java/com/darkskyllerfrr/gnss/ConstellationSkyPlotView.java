package com.darkskyllerfrr.gnss;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.location.GnssStatus;
import android.util.AttributeSet;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

public class ConstellationSkyPlotView extends View {
    private static final int CONSTELLATION_NAVIC = 7;
    private static class SatelliteData {
        final int constellation;
        final float azimuth;
        final float elevation;
        final boolean usedInFix;

        SatelliteData(int constellation, float azimuth, float elevation, boolean usedInFix) {
            this.constellation = constellation;
            this.azimuth = azimuth;
            this.elevation = elevation;
            this.usedInFix = usedInFix;
        }
    }

    private final List<SatelliteData> satellites = new ArrayList<>();
    private final Paint horizonPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint satellitePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public ConstellationSkyPlotView(Context context, AttributeSet attrs) {
        super(context, attrs);
        horizonPaint.setStyle(Paint.Style.STROKE);
        horizonPaint.setColor(getResources().getColor(R.color.text_secondary, getContext().getTheme()));
        gridPaint.setStyle(Paint.Style.STROKE);
        gridPaint.setColor(getResources().getColor(R.color.gauge_track, getContext().getTheme()));
        labelPaint.setColor(getResources().getColor(R.color.text_secondary, getContext().getTheme()));
        labelPaint.setTextAlign(Paint.Align.CENTER);
        satellitePaint.setStyle(Paint.Style.FILL);
    }

    public void updateStatus(GnssStatus status) {
        satellites.clear();
        for (int index = 0; index < status.getSatelliteCount(); index++) {
            satellites.add(new SatelliteData(
                    status.getConstellationType(index),
                    status.getAzimuthDegrees(index),
                    status.getElevationDegrees(index),
                    status.usedInFix(index)
            ));
        }
        invalidate();
    }

    public void clearStatus() {
        satellites.clear();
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
        float radius = size * 0.40f;
        float lineWidth = Math.max(2.0f, size * 0.006f);
        horizonPaint.setStrokeWidth(lineWidth);
        gridPaint.setStrokeWidth(lineWidth);
        canvas.drawCircle(centerX, centerY, radius, horizonPaint);
        canvas.drawCircle(centerX, centerY, radius / 3.0f, gridPaint);
        canvas.drawCircle(centerX, centerY, radius * 2.0f / 3.0f, gridPaint);
        canvas.drawLine(centerX - radius, centerY, centerX + radius, centerY, gridPaint);
        canvas.drawLine(centerX, centerY - radius, centerX, centerY + radius, gridPaint);
        labelPaint.setTextSize(size * 0.05f);
        canvas.drawText("N", centerX, centerY - radius - size * 0.02f, labelPaint);
        canvas.drawText("E", centerX + radius + size * 0.03f, centerY + size * 0.02f, labelPaint);
        canvas.drawText("S", centerX, centerY + radius + size * 0.06f, labelPaint);
        canvas.drawText("O", centerX - radius - size * 0.03f, centerY + size * 0.02f, labelPaint);
        for (SatelliteData satellite : satellites) {
            float elevation = Math.max(0.0f, Math.min(90.0f, satellite.elevation));
            float distance = radius * (1.0f - elevation / 90.0f);
            double angle = Math.toRadians(satellite.azimuth);
            float x = centerX + (float) Math.sin(angle) * distance;
            float y = centerY - (float) Math.cos(angle) * distance;
            satellitePaint.setColor(colorForConstellation(satellite.constellation));
            float dotRadius = satellite.usedInFix ? size * 0.018f : size * 0.014f;
            if (satellite.usedInFix) {
                satellitePaint.setStyle(Paint.Style.FILL);
            } else {
                satellitePaint.setStyle(Paint.Style.STROKE);
                satellitePaint.setStrokeWidth(lineWidth);
            }
            canvas.drawCircle(x, y, dotRadius, satellitePaint);
        }
    }

    private int colorForConstellation(int constellation) {
        switch (constellation) {
            case GnssStatus.CONSTELLATION_GPS:
                return Color.rgb(79, 195, 247);
            case GnssStatus.CONSTELLATION_GLONASS:
                return Color.rgb(255, 183, 77);
            case GnssStatus.CONSTELLATION_GALILEO:
                return Color.rgb(129, 199, 132);
            case GnssStatus.CONSTELLATION_BEIDOU:
                return Color.rgb(229, 115, 115);
            case GnssStatus.CONSTELLATION_QZSS:
                return Color.rgb(186, 104, 200);
            case CONSTELLATION_NAVIC:
                return Color.rgb(77, 182, 172);
            case GnssStatus.CONSTELLATION_SBAS:
                return Color.rgb(144, 164, 174);
            default:
                return Color.rgb(207, 216, 220);
        }
    }
}
