package com.advis.console;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/** A smoked, softly raised panel, edged with a restrained metal highlight. */
final class GlassSurface extends Drawable {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF outer = new RectF();
    private final RectF inner = new RectF();
    private final float radius, stroke;
    private final int base, accent;
    private Shader fill, edge, gloss;
    private int alpha = 255;

    GlassSurface(float radius, float stroke, int base, int accent) {
        this.radius = radius;
        this.stroke = stroke;
        this.base = base;
        this.accent = accent;
    }

    @Override protected void onBoundsChange(Rect bounds) {
        super.onBoundsChange(bounds);
        outer.set(bounds.left + stroke, bounds.top + stroke, bounds.right - stroke, bounds.bottom - stroke);
        inner.set(outer);
        inner.inset(stroke * 2.3f, stroke * 2.3f);
        if (outer.height() <= 0 || outer.width() <= 0) return;
        fill = new LinearGradient(outer.left, outer.top, outer.right, outer.bottom,
            new int[]{mix(base, accent, .165f), base, mix(base, 0xff000006, .48f)}, new float[]{0, .46f, 1}, Shader.TileMode.CLAMP);
        edge = new LinearGradient(outer.left, outer.top, outer.right, outer.bottom,
            new int[]{mix(base, accent, .50f), mix(base, accent, .22f), mix(base, accent, .10f), mix(base, accent, .53f)},
            new float[]{0, .23f, .63f, 1}, Shader.TileMode.CLAMP);
        gloss = new LinearGradient(outer.left, outer.top, outer.left, outer.bottom,
            new int[]{0x36ffffff, 0x0bffffff, 0x00000000, 0x18000000}, new float[]{0, .12f, .48f, 1}, Shader.TileMode.CLAMP);
    }

    @Override public void draw(Canvas canvas) {
        if (fill == null) return;
        paint.setAlpha(alpha);
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(fill);
        canvas.drawRoundRect(outer, radius, radius, paint);
        paint.setShader(gloss);
        canvas.drawRoundRect(outer, radius, radius, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(stroke);
        paint.setShader(edge);
        canvas.drawRoundRect(outer, radius, radius, paint);
        paint.setShader(null);
        paint.setColor(0x35050710);
        paint.setAlpha(Math.round(alpha * .21f));
        canvas.drawRoundRect(inner, Math.max(0,radius-stroke*2), Math.max(0,radius-stroke*2), paint);
    }

    private static int mix(int a, int b, float t) {
        return Color.rgb(Math.round(Color.red(a)*(1-t)+Color.red(b)*t),
            Math.round(Color.green(a)*(1-t)+Color.green(b)*t), Math.round(Color.blue(a)*(1-t)+Color.blue(b)*t));
    }
    @Override public void setAlpha(int alpha) { this.alpha = alpha; invalidateSelf(); }
    @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); invalidateSelf(); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    @Override public void getOutline(Outline outline) { outline.setRoundRect(getBounds(), radius); }
}
