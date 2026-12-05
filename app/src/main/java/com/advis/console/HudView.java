package com.advis.console;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

final class HudView extends View {
    private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF arcBox = new RectF();
    private final Path chamber = new Path();
    private final float density;
    private Shader bloom;
    private float cx, cy, radius;
    private boolean foreground, waiting, firstDraw = true;
    private long stamp;
    private float pivotOuter, pivotInner, settledOuter, settledInner;
    private HudMotion.Cue cue = HudMotion.Cue.WAKE;

    HudView(Context context) {
        super(context);
        density = getResources().getDisplayMetrics().density;
        stamp = SystemClock.uptimeMillis();
        pivotOuter = -112;
        pivotInner = 76;
    }

    void setForeground(boolean value) {
        foreground = value;
        if (!value) stamp = SystemClock.uptimeMillis() - cue.durationMs;
        invalidate();
    }

    void waiting(boolean value) { waiting = value; invalidate(); }

    void cue(HudMotion.Cue next) {
        long now = SystemClock.uptimeMillis();
        float phase = HudMotion.frame(cue, now - stamp, ValueAnimator.areAnimatorsEnabled(), foreground).phase();
        pivotOuter = interpolate(pivotOuter, settledOuter, phase);
        pivotInner = interpolate(pivotInner, settledInner, phase);
        settledOuter = next == HudMotion.Cue.VOICE ? 43 : next == HudMotion.Cue.CONFIRM ? 78 : 0;
        settledInner = next == HudMotion.Cue.VOICE ? -62 : next == HudMotion.Cue.CONFIRM ? -35 : 0;
        cue = next;
        stamp = now;
        invalidate();
    }

    private static float interpolate(float a, float b, float t) { return a + (b - a) * t; }

    @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        cx = w / 2f;
        cy = h * .49f;
        radius = Math.min(w * .31f, h * .42f);
        bloom = radius <= 0 ? null : new RadialGradient(cx, cy, radius * 1.5f,
            new int[]{0xff13314a, 0xff0b2437, 0xff07131e, 0xff07111c},
            new float[]{0, .36f, .79f, 1f}, Shader.TileMode.CLAMP);
        chamber.reset();
        float x = radius * .31f;
        for (int i = 0; i < 6; i++) {
            double a = Math.PI / 3 * i - Math.PI / 2;
            float px = cx + (float) Math.cos(a) * x, py = cy + (float) Math.sin(a) * x;
            if (i == 0) chamber.moveTo(px, py);
            else chamber.lineTo(px, py);
        }
        chamber.close();
    }

    @Override public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if (focus) invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        if (radius <= 0 || bloom == null) return;
        if (firstDraw && foreground && isShown() && hasWindowFocus()) {
            stamp = SystemClock.uptimeMillis();
            firstDraw = false;
        }
        HudMotion.Frame frame = HudMotion.frame(cue, SystemClock.uptimeMillis() - stamp,
            ValueAnimator.areAnimatorsEnabled(), foreground && isShown() && hasWindowFocus());
        float t = frame.phase();
        int bright = waiting ? 0xffffce83 : cue == HudMotion.Cue.CONFIRM ? 0xffffce83 : 0xff8becff;

        ink.setStyle(Paint.Style.FILL);
        ink.setShader(bloom);
        canvas.drawRect(0, 0, getWidth(), getHeight(), ink);
        ink.setShader(null);

        // Recessed framing and construction grid stay still; only the instrument moves.
        stroke(0xff12283a, .75f, false);
        float step = 18 * density;
        for (float x = cx % step; x < getWidth(); x += step) canvas.drawLine(x, 0, x, getHeight(), ink);
        for (float y = cy % step; y < getHeight(); y += step) canvas.drawLine(0, y, getWidth(), y, ink);
        stroke(0xff285071, 1f, false);
        float m = 9 * density, l = 14 * density;
        corner(canvas, m, m, l, l);
        corner(canvas, getWidth()-m, m, -l, l);
        corner(canvas, m, getHeight()-m, l, -l);
        corner(canvas, getWidth()-m, getHeight()-m, -l, -l);

        float outer = interpolate(pivotOuter, settledOuter, t);
        float inner = interpolate(pivotInner, settledInner, t);
        ring(canvas, 1.00f, 0xff214c69, 1);
        ring(canvas, .84f, 0xff366782, 1);
        ring(canvas, .69f, 0xff203d58, 1);
        ring(canvas, .48f, 0xff3b708e, 1);

        stroke(0xff41718e, 1, false);
        for (int i = 0; i < 36; i++) {
            double a = i * Math.PI / 18;
            float len = i % 3 == 0 ? .057f : .027f;
            float cos = (float) Math.cos(a), sin = (float) Math.sin(a);
            canvas.drawLine(cx + radius * cos, cy + radius * sin,
                cx + radius * (1-len) * cos, cy + radius * (1-len) * sin, ink);
        }
        segment(canvas, .86f, -123 + outer, 75, 0xff3ca7dd, 3);
        segment(canvas, .86f, 50 + outer, 88, bright, 3);
        segment(canvas, 1.02f, -49 + outer, 21, bright, 2);
        segment(canvas, 1.02f, 143 + outer, 34, 0xfff9bd72, 2);
        for (int i = 0; i < 3; i++) {
            float a = -118 + inner + i * 120;
            segment(canvas, .64f, a, 69, i == 1 ? 0xff75d1ee : 0xff346c92, 5);
            segment(canvas, .55f, a+6, 31, 0xff2870a0, 2);
        }
        if (frame.animate()) {
            float wave = .60f + t * .53f;
            int alpha = Math.round(155 * (1-t) * (1-t));
            ring(canvas, wave, alpha << 24 | bright & 0x00ffffff, 1.5f);
        }

        ink.setStyle(Paint.Style.FILL);
        ink.setColor(0xff0a1d2f);
        canvas.drawPath(chamber, ink);
        stroke(0xff65b0d0, 1.1f, false);
        canvas.drawPath(chamber, ink);
        stroke(0xff143e59, 6f, true);
        waveform(canvas);
        stroke(bright, 2.3f, true);
        waveform(canvas);
        if (frame.animate()) postInvalidateOnAnimation();
    }

    private void waveform(Canvas c) {
        float a = radius * .07f;
        c.drawLine(cx - a * 2.45f, cy, cx - 1.30f * a, cy, ink);
        c.drawLine(cx - 1.30f * a, cy, cx - .55f * a, cy - a * 1.45f, ink);
        c.drawLine(cx - .55f * a, cy - a * 1.45f, cx + a * .52f, cy + a * 1.75f, ink);
        c.drawLine(cx + a * .52f, cy + a * 1.75f, cx + a * 1.16f, cy, ink);
        c.drawLine(cx + a * 1.16f, cy, cx + a * 2.35f, cy, ink);
    }

    private void corner(Canvas c, float x, float y, float lx, float ly) {
        c.drawLine(x, y, x + lx, y, ink);
        c.drawLine(x, y, x, y + ly, ink);
    }

    private void stroke(int color, float width, boolean round) {
        ink.setStyle(Paint.Style.STROKE);
        ink.setColor(color);
        ink.setStrokeWidth(width * density);
        ink.setStrokeCap(round ? Paint.Cap.ROUND : Paint.Cap.BUTT);
    }

    private void ring(Canvas c, float r, int color, float width) {
        stroke(color, width, false);
        c.drawCircle(cx, cy, radius * r, ink);
    }

    private void segment(Canvas c, float r, float angle, float span, int color, float width) {
        stroke(color, width, true);
        float o = radius * r;
        arcBox.set(cx-o, cy-o, cx+o, cy+o);
        c.drawArc(arcBox, angle, span, false, ink);
    }
}
