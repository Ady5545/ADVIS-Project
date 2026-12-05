package com.advis.console;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;

/** An original, static light field shared by every pane. Not telemetry or live imagery. */
final class LightBayView extends View {
    private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path ribbon = new Path();
    private final Path rail = new Path();
    private final DeckProfile palette;
    private Shader atmosphere, indirect, rim, polished;
    private final float dp;
    LightBayView(Context context, DeckProfile palette) {
        super(context);
        this.palette=palette;
        dp=getResources().getDisplayMetrics().density;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    @Override protected void onSizeChanged(int w,int h,int ow,int oh) {
        if (w<=0 || h<=0) return;
        int tint=palette.ink & 0xffffff;
        atmosphere=new LinearGradient(0,0,w,h,new int[]{palette.base,palette.glass,palette.base},
            new float[]{0,.57f,1},Shader.TileMode.CLAMP);
        indirect=new RadialGradient(w*.87f,h*.61f,Math.max(w*.64f,h*.33f),
            new int[]{0x5d000000|tint,0x15000000|tint,0x00000000|tint},
            new float[]{0,.49f,1},Shader.TileMode.CLAMP);
        float y=h*.66f;
        polished=new LinearGradient(w*.11f,y+h*.09f,w*.93f,y-h*.11f,
            new int[]{0x08000000|tint,0x30000000|tint,0x07000000|tint},new float[]{0,.64f,1},Shader.TileMode.CLAMP);
        rim=new LinearGradient(0,y+h*.1f,w,y-h*.1f,
            new int[]{0x03000000|tint,0x50000000|tint,0x0c000000|tint},new float[]{0,.65f,1},Shader.TileMode.CLAMP);
        ribbon.reset();
        ribbon.moveTo(-dp*8,y+h*.14f);
        ribbon.cubicTo(w*.35f,y+h*.13f,w*.75f,y+h*.01f,w+dp*6,y-h*.11f);
        ribbon.lineTo(w+dp*6,y-h*.058f);
        ribbon.cubicTo(w*.71f,y+h*.042f,w*.31f,y+h*.155f,-dp*8,y+h*.18f);
        ribbon.close();
        rail.reset();
        rail.moveTo(-dp*3,y+h*.105f);
        rail.cubicTo(w*.33f,y+h*.10f,w*.76f,y-h*.02f,w+dp*3,y-h*.147f);
    }

    @Override protected void onDraw(Canvas c) {
        if(atmosphere==null) return;
        ink.setStyle(Paint.Style.FILL);
        ink.setShader(atmosphere);
        c.drawRect(0,0,getWidth(),getHeight(),ink);
        ink.setShader(indirect);
        c.drawRect(0,0,getWidth(),getHeight(),ink);
        ink.setShader(polished);
        c.drawPath(ribbon,ink);
        ink.setStyle(Paint.Style.STROKE);
        ink.setStrokeWidth(Math.max(1,dp));
        ink.setShader(rim);
        c.drawPath(rail,ink);
        ink.setShader(null);
    }
}
