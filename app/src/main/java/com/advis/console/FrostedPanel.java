package com.advis.console;

import android.content.Context;
import android.view.View;
import android.widget.FrameLayout;

/** Front content determines layout. Frosted décor never affects height or hit testing. */
final class FrostedPanel extends FrameLayout {
    private final BackdropGlassView material;
    private final View front;
    FrostedPanel(Context context, BackdropGlassView material, View front) {
        super(context);
        this.material=material;
        this.front=front;
        addView(material,new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.MATCH_PARENT));
        addView(front,new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.WRAP_CONTENT));
    }

    @Override protected void onMeasure(int widthSpec,int heightSpec) {
        int cap=MeasureSpec.getMode(heightSpec)==MeasureSpec.UNSPECIFIED
            ? MeasureSpec.UNSPECIFIED : MeasureSpec.AT_MOST;
        front.measure(widthSpec, MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(heightSpec),cap));
        int width=resolveSize(front.getMeasuredWidth(),widthSpec);
        int height=resolveSize(front.getMeasuredHeight(),heightSpec);
        material.measure(MeasureSpec.makeMeasureSpec(width,MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(height,MeasureSpec.EXACTLY));
        setMeasuredDimension(width,height);
    }

    @Override protected void onLayout(boolean changed,int l,int t,int r,int b) {
        material.layout(0,0,r-l,b-t);
        front.layout(0,0,r-l,b-t);
    }
}
