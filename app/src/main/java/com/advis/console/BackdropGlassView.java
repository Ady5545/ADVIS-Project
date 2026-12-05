package com.advis.console;

import android.annotation.TargetApi;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Bitmap;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RecordingCanvas;
import android.graphics.RectF;
import android.graphics.RenderEffect;
import android.graphics.RenderNode;
import android.graphics.Shader;
import android.os.Build;
import android.view.View;

/**
 * Frosts only the app's own ScrollView, drawn below the dock. No system screenshot,
 * screen-capture permission, network, or blur over buttons/labels.
 */
final class BackdropGlassView extends View {
    private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path mask = new Path();
    private final RectF bounds = new RectF();
    private final View behind;
    private final float radius, hairline;
    private final int base, edge;
    private final boolean pane;
    private Shader translucentTint, fallbackTint;
    private BackdropLayer gpu;
    private final SoftwareLayer cpu;
    private boolean dirty = true;

    BackdropGlassView(Context context, View behind, int base, int edge, boolean enabled) {
        this(context,behind,base,edge,enabled,false);
    }

    BackdropGlassView(Context context, View behind, int base, int edge, boolean enabled, boolean pane) {
        super(context);
        this.pane=pane;
        this.behind = behind;
        this.base = base;
        this.edge = edge;
        radius = getResources().getDisplayMetrics().density * (pane ? 19 : 23);
        hairline = Math.max(1, getResources().getDisplayMetrics().density);
        float blurPx=18 * getResources().getDisplayMetrics().density;
        if (Build.VERSION.SDK_INT >= 31 && enabled) gpu = new BackdropLayer(blurPx);
        cpu=enabled ? new SoftwareLayer(blurPx) : null;
        setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        setClickable(false);
    }

    void refresh() {
        dirty = true;
        postInvalidateOnAnimation();
    }

    @Override protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        bounds.set(hairline/2, hairline/2, width-hairline/2, height-hairline/2);
        mask.reset();
        mask.addRoundRect(bounds, radius, radius, Path.Direction.CW);
        if (height > 0) {
            int rgb = base & 0xffffff;
            translucentTint = new LinearGradient(0,0,0,height,
                pane ? new int[]{0x61000000 | rgb,0xbf000000 | rgb}
                    : new int[]{0x98000000 | rgb,0xdc000000 | rgb},null,Shader.TileMode.CLAMP);
            fallbackTint = new LinearGradient(0,0,0,height,
                new int[]{0xff000000 | rgb,0xff000000 | rgb},null,Shader.TileMode.CLAMP);
        }
        dirty = true;
    }

    @Override protected void onDraw(Canvas canvas) {
        if (fallbackTint == null) return;
        canvas.save();
        canvas.clipPath(mask);
        boolean glass = false;
        if (Build.VERSION.SDK_INT >= 31 && gpu != null && canvas.isHardwareAccelerated()) {
            glass = gpu.draw(canvas, behind, this, base, dirty);
        }
        if (!glass && cpu != null) glass=cpu.draw(canvas,behind,this,base,dirty);
        dirty = false;
        ink.setStyle(Paint.Style.FILL);
        ink.setColor(0xffffffff);
        ink.setShader(glass ? translucentTint : fallbackTint);
        canvas.drawRect(bounds,ink);
        ink.setShader(null);
        canvas.restore();
        ink.setStyle(Paint.Style.STROKE);
        ink.setStrokeWidth(hairline);
        ink.setColor((edge & 0xffffff) | (pane ? 0xad000000 : 0x99000000));
        canvas.drawRoundRect(bounds,radius,radius,ink);
    }

    /** Reduced-resolution backing surface: content drawn into a small private buffer. */
    private static final class SoftwareLayer {
        private final int[] behindXY=new int[2], dockXY=new int[2];
        private final Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG);
        private final RectF target=new RectF();
        private final int overscan;
        private final float radius;
        private Bitmap buffer;
        private Canvas local;
        private int[] pixels,scratch;
        private boolean failed;

        SoftwareLayer(float radius) { this.radius=radius; overscan=Math.round(radius*2); }

        boolean draw(Canvas canvas, View behind, View dock, int base, boolean dirty) {
            if (failed || behind.getWidth()==0 || behind.getHeight()==0) return false;
            int fullW=dock.getWidth()+2*overscan, fullH=dock.getHeight()+2*overscan;
            if (fullW<=0 || fullH<=0) return false;
            float scale=Math.min(.25f,128f/Math.max(fullW,fullH));
            int w=Math.max(1,Math.round(fullW*scale)), h=Math.max(1,Math.round(fullH*scale));
            try {
                if (buffer==null || buffer.getWidth()!=w || buffer.getHeight()!=h) {
                    buffer=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
                    local=new Canvas(buffer);
                    pixels=new int[w*h]; scratch=new int[w*h];
                    dirty=true;
                }
                if (dirty) {
                    behind.getLocationInWindow(behindXY);
                    dock.getLocationInWindow(dockXY);
                    buffer.eraseColor(base);
                    int save=local.save();
                    try {
                        local.scale((float)w/fullW,(float)h/fullH);
                        local.translate(overscan+behindXY[0]-dockXY[0],overscan+behindXY[1]-dockXY[1]);
                        local.clipRect(0,0,behind.getWidth(),behind.getHeight());
                        behind.draw(local);
                    } finally { local.restoreToCount(save); }
                    buffer.getPixels(pixels,0,w,0,0,w,h);
                    BackdropPixels.blur(pixels,scratch,w,h,Math.max(1,Math.round(radius*scale)));
                    buffer.setPixels(pixels,0,w,0,0,w,h);
                }
                target.set(-overscan,-overscan,dock.getWidth()+overscan,dock.getHeight()+overscan);
                canvas.drawBitmap(buffer,null,target,paint);
                return true;
            } catch (RuntimeException unsupported) {
                failed=true;
                return false;
            }
        }
    }

    @TargetApi(31)
    private static final class BackdropLayer {
        private final RenderNode node = new RenderNode("ADVIS dock backdrop only");
        private final int overscan;
        private final int[] backdropXY = new int[2], dockXY = new int[2];
        private boolean failed;

        BackdropLayer(float blurRadius) {
            overscan = Math.round(blurRadius * 2);
            node.setRenderEffect(RenderEffect.createBlurEffect(blurRadius, blurRadius, Shader.TileMode.CLAMP));
        }

        boolean draw(Canvas canvas, View behind, View dock, int base, boolean dirty) {
            if (failed || behind.getWidth()==0 || behind.getHeight()==0) return false;
            try {
                if (dirty || !node.hasDisplayList()) {
                    int width=dock.getWidth(), height=dock.getHeight();
                    node.setPosition(-overscan,-overscan,width+overscan,height+overscan);
                    behind.getLocationInWindow(backdropXY);
                    dock.getLocationInWindow(dockXY);
                    RecordingCanvas record=node.beginRecording(width+2*overscan,height+2*overscan);
                    try {
                        record.drawColor(base);
                        record.save();
                        record.translate(overscan + backdropXY[0]-dockXY[0], overscan + backdropXY[1]-dockXY[1]);
                        record.clipRect(0,0,behind.getWidth(),behind.getHeight());
                        behind.draw(record);
                        record.restore();
                    } finally {
                        node.endRecording();
                    }
                }
                canvas.drawRenderNode(node);
                return true;
            } catch (RuntimeException unsupported) {
                failed = true;
                node.discardDisplayList();
                return false;
            }
        }
    }
}
