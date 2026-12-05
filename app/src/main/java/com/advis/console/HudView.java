package com.advis.console;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.os.SystemClock;
import android.view.View;

final class HudView extends View {
    private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF arcBox = new RectF();
    private final Path chamber = new Path();
    private final Path mark = new Path();
    private Shader metal, core;
    private DeckProfile profile = DeckProfile.STARK;
    private DeckState.Reactor state = DeckState.Reactor.IDLE;
    private final float density;
    private Shader bloom;
    private float cx, cy, radius;
    private boolean foreground, firstDraw = true;
    private float timerProgress = -1;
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

    void timerProgress(float remainingFraction) {
        if(timerProgress==remainingFraction) return;
        timerProgress=remainingFraction;
        invalidate();
    }

    void state(DeckState.Reactor value) {
        if (state == value) return;
        state = value;
        invalidate();
    }

    void profile(DeckProfile value) {
        profile = value;
        if (radius > 0) buildShaders();
        invalidate();
    }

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
        if (radius <= 0) return;
        buildShaders();
        chamber.reset();
        float x = radius * .31f;
        for (int i = 0; i < 6; i++) {
            double a = Math.PI / 3 * i - Math.PI / 2;
            float px = cx + (float) Math.cos(a) * x, py = cy + (float) Math.sin(a) * x;
            if (i == 0) chamber.moveTo(px, py);
            else chamber.lineTo(px, py);
        }
        chamber.close();
        float a = radius * .229f;
        mark.reset();
        mark.moveTo(cx, cy - a);
        mark.lineTo(cx + a, cy + a * .74f);
        mark.lineTo(cx + a * .57f, cy + a * .61f);
        mark.lineTo(cx, cy - a * .31f);
        mark.lineTo(cx - a * .53f, cy + a * .56f);
        mark.lineTo(cx - a, cy + a * .74f);
        mark.close();
        mark.moveTo(cx - a * .32f, cy + a * .42f);
        mark.lineTo(cx + a * .28f, cy + a * .42f);
        mark.lineTo(cx + a * .43f, cy + a * .75f);
        mark.lineTo(cx - a * .48f, cy + a * .75f);
        mark.close();
    }

    private void buildShaders() {
        bloom = new RadialGradient(cx, cy, radius * 1.63f,
            new int[]{profile.edge, 0xb2000000 | (profile.glass & 0xffffff), 0x38000000 | (profile.base & 0xffffff), 0x00000000},
            new float[]{0, .33f, .78f, 1f}, Shader.TileMode.CLAMP);
        core = new RadialGradient(cx, cy, radius * .74f,
            new int[]{profile.ink, profile.edge, 0x00112331},
            new float[]{0, .28f, 1}, Shader.TileMode.CLAMP);
        metal = new SweepGradient(cx, cy, new int[]{0xff0c1820, 0xff597687, profile.ink, 0xff1c3549,
            0xff325066, 0xffc0dce8, 0xff536373, 0xff0c1820}, new float[]{0,.14f,.19f,.28f,.53f,.67f,.76f,1});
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
        int bright = state == DeckState.Reactor.CONFIRM ? 0xffffce83 : profile.ink;
        int stateLight = state == DeckState.Reactor.VOICE ? 0xff42bdf5 : bright;

        ink.setStyle(Paint.Style.FILL);
        ink.setShader(bloom);
        canvas.drawRect(0, 0, getWidth(), getHeight(), ink);
        ink.setShader(null);

        // Keep one set of fine positioning marks; the orbit is the visual center.
        stroke(profile.edge, .85f, false);
        float m = 11 * density, l = 16 * density;
        corner(canvas, m, m, l, l);
        corner(canvas, getWidth()-m, m, -l, l);
        corner(canvas, m, getHeight()-m, l, -l);
        corner(canvas, getWidth()-m, getHeight()-m, -l, -l);
        float axis = radius * 1.10f;
        canvas.drawLine(Math.max(m,cx-radius*1.60f), cy, cx-axis, cy, ink);
        canvas.drawLine(cx+axis, cy, Math.min(getWidth()-m,cx+radius*1.60f), cy, ink);

        float outer = interpolate(pivotOuter, settledOuter, t);
        float inner = interpolate(pivotInner, settledInner, t);
        ring(canvas, 1.10f, profile.edge, .7f);
        if(timerProgress>=0) segment(canvas,1.10f,-90,360*timerProgress,profile.ink,2.4f);
        ring(canvas, 1.00f, 0xff294f65, 1);
        ring(canvas, .82f, 0xff325c76, 1);
        ring(canvas, .56f, 0xff3b708e, 1);

        ink.setStyle(Paint.Style.FILL);
        ink.setShader(core);
        canvas.drawCircle(cx, cy, radius*.74f, ink);
        ink.setShader(null);

        stroke(0xff58829b, 1, false);
        for (int i = 0; i < 72; i++) {
            double a = i * Math.PI / 36;
            float len = i % 6 == 0 ? .073f : .027f;
            float cos = (float) Math.cos(a), sin = (float) Math.sin(a);
            canvas.drawLine(cx + radius * cos, cy + radius * sin,
                cx + radius * (1-len) * cos, cy + radius * (1-len) * sin, ink);
        }
        for (int i = 0; i < 5; i++) {
            float a = -133 + outer + i * 72;
            segment(canvas, .87f, a, 53, 0xff03090f, 8);
            stroke(profile.ink, 4.8f, false);
            ink.setShader(metal);
            float r = radius * .87f;
            arcBox.set(cx-r,cy-r,cx+r,cy+r);
            canvas.drawArc(arcBox, a, 47, false, ink);
            ink.setShader(null);
            segment(canvas,.77f,a+10,31, i % 2 == 0 ? stateLight : profile.edge, 2.2f);
        }
        if (state == DeckState.Reactor.VOICE) {
            segment(canvas, .70f, -120 + inner, 162, stateLight, 3);
            segment(canvas, .64f, 60 + inner, 62, profile.ink, 2);
        } else if (state == DeckState.Reactor.SPEAKING) {
            for (int i=0;i<3;i++) {
                float r=.45f+i*.075f;
                segment(canvas,r,-26+i*3,52-i*6,stateLight,1.5f);
                segment(canvas,r,154+i*3,52-i*6,stateLight,1.5f);
            }
        } else if (state == DeckState.Reactor.CONFIRM) {
            stroke(bright, 1.65f, false);
            float x = radius*.55f, k = radius*.19f;
            corner(canvas,cx-x,cy-x,k,k);
            corner(canvas,cx+x,cy-x,-k,k);
            corner(canvas,cx-x,cy+x,k,-k);
            corner(canvas,cx+x,cy+x,-k,-k);
        }
        // Counter-angled metal ellipses make the rotor feel anchored and three-dimensional.
        orbit(canvas, .94f, .45f, -26f + inner * .2f, 15f + outer, 135f, profile.ink);
        orbit(canvas, .83f, .39f, 31f + inner * .15f, 155f + outer, 120f, 0xff8ab6c8);

        if (frame.animate()) {
            float wave = .60f + t * .53f;
            int alpha = Math.round(155 * (1-t) * (1-t));
            ring(canvas, wave, alpha << 24 | bright & 0x00ffffff, 1.5f);
        }

        ink.setStyle(Paint.Style.FILL);
        ink.setColor(0xff061722);
        canvas.drawPath(chamber, ink);
        stroke(profile.edge, 1.35f, false);
        canvas.drawPath(chamber, ink);
        ink.setStyle(Paint.Style.FILL);
        ink.setColor(bright);
        canvas.drawPath(mark, ink);
        if (frame.animate()) postInvalidateOnAnimation();
    }

    private void orbit(Canvas c, float width, float height, float tilt, float start, float sweep, int color) {
        c.save();
        c.rotate(tilt, cx, cy);
        float rx = radius * width, ry = radius * height;
        arcBox.set(cx-rx,cy-ry,cx+rx,cy+ry);
        stroke(0xff02080c, 6f, true);
        c.drawArc(arcBox, start, sweep, false, ink);
        stroke(color, 2.6f, true);
        c.drawArc(arcBox, start, sweep, false, ink);
        stroke(0xffbfe8f5, 1.05f, true);
        c.drawArc(arcBox, start+4, Math.max(0,sweep-12), false, ink);
        c.restore();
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
