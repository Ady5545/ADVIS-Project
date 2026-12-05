package com.advis.console;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** Small, grounded visualization of provider-reported synthesized output, not the mic. */
final class PulseMeter extends View {
    private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[] values = new float[8];
    private int color;
    PulseMeter(Context context, int color) {
        super(context);
        this.color = color;
        setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    void levels(float[] samples) {
        for (int i=0; i<values.length; i++) {
            values[i] = samples == null || i >= samples.length ? 0 : Math.max(0,Math.min(1,samples[i]));
        }
        invalidate();
    }
    @Override protected void onDraw(Canvas c) {
        float mid = getHeight()*.5f, dp = getResources().getDisplayMetrics().density;
        ink.setColor(color);
        ink.setStrokeWidth(dp * 1.6f);
        ink.setStrokeCap(Paint.Cap.ROUND);
        for (int i=0; i<values.length; i++) {
            float x = (i+.5f)*getWidth()/values.length;
            float h = Math.max(dp*.65f, values[i]*mid*.92f);
            c.drawLine(x,mid-h,x,mid+h,ink);
        }
    }
}
