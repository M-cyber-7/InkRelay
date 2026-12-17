package com.boox.virtualtablet;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PointF;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/**
 * Custom View that provides minimal visual feedback for the stylus.
 *
 * Shows a small crosshair cursor at the current pen position and a fading
 * trail of recent stroke points. The canvas background is black to minimize
 * e-ink ghosting and prevent burn-in on the BOOX display.
 *
 * This view does NOT attempt to be a full drawing app — it only provides
 * enough feedback so the user can verify the tablet is tracking correctly.
 */
public class DrawingSurfaceView extends View {

    private final Paint cursorPaint;
    private final Paint trailPaint;
    private final Paint statusPaint;
    private final Paint pressureBarPaint;
    private final Paint pressureBarBgPaint;

    // Current stylus state
    private float cursorX = -1;
    private float cursorY = -1;
    private float currentPressure = 0;
    private boolean penDown = false;
    private boolean penInRange = false;

    // Recent trail points for visual feedback (ring buffer approach)
    private static final int MAX_TRAIL_POINTS = 200;
    private final float[] trailX = new float[MAX_TRAIL_POINTS];
    private final float[] trailY = new float[MAX_TRAIL_POINTS];
    private final float[] trailP = new float[MAX_TRAIL_POINTS];
    private int trailHead = 0;
    private int trailCount = 0;

    public DrawingSurfaceView(Context context) {
        super(context);
        setBackgroundColor(Color.BLACK);

        // Cursor crosshair paint
        cursorPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        cursorPaint.setColor(0xFF00FF88);
        cursorPaint.setStyle(Paint.Style.STROKE);
        cursorPaint.setStrokeWidth(2.0f);

        // Trail paint
        trailPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        trailPaint.setColor(0xFF3388FF);
        trailPaint.setStyle(Paint.Style.FILL);

        // Status text
        statusPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        statusPaint.setColor(0xFF666666);
        statusPaint.setTextSize(28);

        // Pressure bar
        pressureBarPaint = new Paint();
        pressureBarPaint.setColor(0xFFE94560);
        pressureBarPaint.setStyle(Paint.Style.FILL);

        pressureBarBgPaint = new Paint();
        pressureBarBgPaint.setColor(0xFF333333);
        pressureBarBgPaint.setStyle(Paint.Style.FILL);
    }

    /**
     * Called by MainActivity when a stylus event occurs.
     */
    public void onStylusEvent(float x, float y, float pressure, int action) {
        cursorX = x;
        cursorY = y;
        currentPressure = pressure;

        switch (action) {
            case MainActivity.ACTION_STYLUS_DOWN:
                penDown = true;
                penInRange = true;
                clearTrail();
                addTrailPoint(x, y, pressure);
                break;
            case MainActivity.ACTION_STYLUS_MOVE:
                penDown = true;
                addTrailPoint(x, y, pressure);
                break;
            case MainActivity.ACTION_STYLUS_UP:
                penDown = false;
                break;
            case MainActivity.ACTION_STYLUS_HOVER_ENTER:
                penInRange = true;
                penDown = false;
                break;
            case MainActivity.ACTION_STYLUS_HOVER_MOVE:
                penInRange = true;
                penDown = false;
                break;
            case MainActivity.ACTION_STYLUS_HOVER_EXIT:
                penInRange = false;
                penDown = false;
                cursorX = -1;
                cursorY = -1;
                break;
        }

        // Request redraw
        invalidate();
    }

    private void addTrailPoint(float x, float y, float pressure) {
        trailX[trailHead] = x;
        trailY[trailHead] = y;
        trailP[trailHead] = pressure;
        trailHead = (trailHead + 1) % MAX_TRAIL_POINTS;
        if (trailCount < MAX_TRAIL_POINTS) {
            trailCount++;
        }
    }

    private void clearTrail() {
        trailCount = 0;
        trailHead = 0;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        int w = getWidth();
        int h = getHeight();

        // Draw the stroke trail
        if (trailCount > 0) {
            int start = (trailHead - trailCount + MAX_TRAIL_POINTS) % MAX_TRAIL_POINTS;
            for (int i = 0; i < trailCount; i++) {
                int idx = (start + i) % MAX_TRAIL_POINTS;
                float alpha = (float) (i + 1) / trailCount; // Fade older points
                float radius = 1.5f + trailP[idx] * 5.0f; // Pressure affects size
                trailPaint.setAlpha((int) (alpha * 200));
                canvas.drawCircle(trailX[idx], trailY[idx], radius, trailPaint);
            }
        }

        // Draw cursor crosshair when pen is in range
        if (cursorX >= 0 && cursorY >= 0 && (penDown || penInRange)) {
            float crossSize = penDown ? 20 : 30;

            if (penDown) {
                cursorPaint.setColor(0xFFFF4444);
            } else {
                cursorPaint.setColor(0xFF00FF88);
            }

            // Crosshair
            canvas.drawLine(cursorX - crossSize, cursorY, cursorX + crossSize, cursorY, cursorPaint);
            canvas.drawLine(cursorX, cursorY - crossSize, cursorX, cursorY + crossSize, cursorPaint);

            // Circle around cursor
            canvas.drawCircle(cursorX, cursorY, crossSize * 0.7f, cursorPaint);
        }

        // Draw pressure bar at bottom
        float barHeight = 8;
        float barY = h - barHeight - 20;
        float barMargin = 40;
        float barWidth = w - 2 * barMargin;

        // Background
        canvas.drawRect(barMargin, barY, barMargin + barWidth, barY + barHeight, pressureBarBgPaint);

        // Filled portion
        if (currentPressure > 0) {
            canvas.drawRect(barMargin, barY,
                    barMargin + barWidth * currentPressure,
                    barY + barHeight, pressureBarPaint);
        }

        // Status text
        String status;
        if (penDown) {
            status = String.format("PEN DOWN  P=%.3f  (%.0f, %.0f)", currentPressure, cursorX, cursorY);
        } else if (penInRange) {
            status = String.format("HOVERING  (%.0f, %.0f)", cursorX, cursorY);
        } else {
            status = "Pen out of range — press BACK for settings";
        }
        canvas.drawText(status, barMargin, barY - 12, statusPaint);
    }
}
