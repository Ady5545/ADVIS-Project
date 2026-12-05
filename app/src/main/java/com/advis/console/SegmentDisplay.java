package com.advis.console;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Matrix;
import android.graphics.Path;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.View;

/**
 * An instrument readout with fixed-width digits and independently scaled trailing units.
 * The parent can use its full readout as the widget description instead of exposing it twice.
 */
public final class SegmentDisplay extends View {
    private static final float DIGIT = .67f;
    private static final float SEGMENT_WIDTH = .57f;
    private static final float METRIC_EM = 64f;
    private static final int[] MASKS = {
            0x3f, 0x06, 0x5b, 0x4f, 0x66, 0x6d, 0x7d, 0x07, 0x7f, 0x6f
    };
    private static final Path[] SEGMENTS = {
            horizontal(.05f), vertical(.49f, .09f, .47f), vertical(.49f, .53f, .91f),
            horizontal(.95f), vertical(.08f, .53f, .91f), vertical(.08f, .09f, .47f),
            horizontal(.50f)
    };

    private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint roman = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Paint measuring = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Matrix pixelTransform = new Matrix();
    private final Path pixelPath = new Path();
    private String text = "";
    private String quietText = "";
    private float textWidth;
    private float quietWidth;
    private int inkColor = 0xffb9efff;
    private int quietColor = 0xff9fc3d8;
    private float textSizeSp = 26f;

    public SegmentDisplay(Context context) {
        super(context);
        roman.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        measuring.setTypeface(roman.getTypeface());
        measuring.setTextSize(METRIC_EM * .67f);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        setFocusable(false);
    }

    public void setText(String value) {
        String next = value == null ? "" : value;
        if (text.equals(next)) return;
        text = next;
        textWidth = readoutWidth(next);
        updateContent();
    }

    /** Fixed-size, rapidly ticking value; accessibility is supplied on demand by the caller. */
    void setVisualText(String value) {
        String next=value==null ? "" : value;
        if(text.equals(next)) return;
        text=next;
        textWidth=readoutWidth(next);
        invalidate();
    }

    public void setQuietText(String value) {
        String next = value == null ? "" : value;
        if (quietText.equals(next)) return;
        quietText = next;
        quietWidth = measured(next, 0, next.length());
        updateContent();
    }

    public void setInkColor(int argb) {
        if (inkColor == argb) return;
        inkColor = argb;
        invalidate();
    }

    public void setQuietColor(int argb) {
        if (quietColor == argb) return;
        quietColor = argb;
        invalidate();
    }

    public void setTextSizeSp(float sp) {
        if (!Float.isFinite(sp) || sp <= 0 || textSizeSp == sp) return;
        textSizeSp = sp;
        requestLayout();
        invalidate();
    }

    private void updateContent() {
        String description = text + ((!text.isEmpty() && !quietText.isEmpty()) ? " " : "") + quietText;
        setContentDescription(description);
        requestLayout();
        invalidate();
    }

    private float designHeight() {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, textSizeSp,
                getResources().getDisplayMetrics());
    }

    private float totalWidth() {
        return textWidth + quietWidth + (textWidth > 0 && quietWidth > 0 ? .16f : 0);
    }

    @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        float lineHeight = designHeight();
        // When the parent's width is constrained, scale evenly rather than truncating a value.
        int width = resolveSize(Math.max(getSuggestedMinimumWidth(),
                (int) Math.ceil(totalWidth() * lineHeight) + getPaddingLeft() + getPaddingRight()),
                widthMeasureSpec);
        float span = totalWidth();
        if (span > 0) {
            float available = Math.max(0, width - getPaddingLeft() - getPaddingRight());
            lineHeight = Math.min(lineHeight, available / span);
        }
        int height = resolveSize(Math.max(getSuggestedMinimumHeight(),
                (int) Math.ceil(lineHeight) + getPaddingTop() + getPaddingBottom()),
                heightMeasureSpec);
        setMeasuredDimension(width, height);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float span = totalWidth();
        float available = getWidth() - getPaddingLeft() - getPaddingRight();
        float height = getHeight() - getPaddingTop() - getPaddingBottom();
        if (span <= 0 || available <= 0 || height <= 0) return;
        float scale = Math.min(designHeight(), Math.min(height, available / span));
        boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        // Digits are drawn in the string's supplied reading order; anchor the block at start.
        float x = rtl ? getWidth() - getPaddingRight() - span * scale : getPaddingLeft();
        float y = getPaddingTop() + (height - scale) / 2f;
        roman.setTextSize(.67f * scale);
        for (int index = 0; index < text.length();) {
            int codePoint = text.codePointAt(index);
            int end = index + Character.charCount(codePoint);
            drawGlyph(canvas, codePoint, index, end, x, y, scale);
            x += advance(text, codePoint, index, end) * scale;
            index = end;
        }
        if (!quietText.isEmpty()) {
            roman.setColor(quietColor);
            canvas.drawText(quietText, x + (textWidth > 0 ? .16f * scale : 0), y + scale - roman.descent(), roman);
        }
    }

    private void drawGlyph(Canvas canvas, int codePoint, int start, int end, float x, float y, float h) {
        int digit = Character.digit(codePoint, 10);
        if (digit >= 0 || codePoint == '-' || codePoint == '−' || codePoint == '–' || codePoint == '—') {
            int mask = digit >= 0 ? MASKS[digit] : 0x40;
            int off = (inkColor & 0x00ffffff) | (Math.round(Color.alpha(inkColor) * .12f) << 24);
            ink.setStyle(Paint.Style.FILL);
            for (int i = 0; i < SEGMENTS.length; i++) {
                if (digit < 0 && i != 6) continue;
                ink.setColor((mask & (1 << i)) != 0 ? inkColor : off);
                drawSizedPath(canvas, SEGMENTS[i], x, y, h);
            }
            return;
        }
        ink.setStyle(Paint.Style.FILL);
        ink.setColor(inkColor);
        if (codePoint == ':' || codePoint == '.') {
            rect(canvas,x,y,h,.065f,codePoint==':'?.28f:.86f,.17f,codePoint==':'?.385f:.965f);
            if (codePoint == ':') rect(canvas,x,y,h,.065f,.62f,.17f,.725f);
        } else if (codePoint == '/' || codePoint == '%') {
            drawSizedPath(canvas,codePoint == '/' ? SLASH : PERCENT_SLASH,x,y,h);
            if (codePoint == '%') {
                ink.setStyle(Paint.Style.STROKE);
                ink.setStrokeWidth(.052f*h);
                canvas.drawCircle(x+.132f*h,y+.32f*h,.074f*h,ink);
                canvas.drawCircle(x+.40f*h,y+.75f*h,.074f*h,ink);
            }
        } else if (!Character.isWhitespace(codePoint)) {
            roman.setColor(inkColor);
            canvas.drawText(text, start, end, x + .025f*h, y+h-roman.descent(), roman);
        }
    }

    private void drawSizedPath(Canvas c, Path source,float x,float y,float size) {
        pixelTransform.setScale(size,size);
        pixelTransform.postTranslate(x,y);
        source.transform(pixelTransform,pixelPath);
        c.drawPath(pixelPath,ink);
    }

    private void rect(Canvas c,float x,float y,float h,float x1,float y1,float x2,float y2) {
        c.drawRoundRect(x+x1*h,y+y1*h,x+x2*h,y+y2*h,.025f*h,.025f*h,ink);
    }

    private float measured(String value,int start,int end) {
        return measuring.measureText(value,start,end) / METRIC_EM;
    }

    private float readoutWidth(String value) {
        float width = 0;
        for (int i = 0; i < value.length();) {
            int codePoint = value.codePointAt(i);
            int end = i + Character.charCount(codePoint);
            width += advance(value, codePoint, i, end);
            i = end;
        }
        return width;
    }

    private float advance(String value, int codePoint, int start, int end) {
        if (Character.digit(codePoint, 10) >= 0 || codePoint == '-' || codePoint == '−'
                || codePoint == '–' || codePoint == '—') return DIGIT;
        if (codePoint == ':' || codePoint == '.' || Character.isWhitespace(codePoint)) return .25f;
        if (codePoint == '/') return .42f;
        if (codePoint == '%') return .61f;
        return .05f + measured(value, start, end);
    }

    private static Path horizontal(float y) {
        return polygon(.085f, y, .147f, y - .045f, SEGMENT_WIDTH - .147f, y - .045f,
                SEGMENT_WIDTH - .085f, y, SEGMENT_WIDTH - .147f, y + .045f, .147f, y + .045f);
    }

    private static Path vertical(float x, float top, float bottom) {
        return polygon(x, top, x + .048f, top + .056f, x + .048f, bottom - .056f,
                x, bottom, x - .048f, bottom - .056f, x - .048f, top + .056f);
    }

    private static final Path SLASH = polygon(.027f, .875f, .319f, .10f, .386f, .125f, .094f, .90f);
    private static final Path PERCENT_SLASH = polygon(.07f, .875f, .466f, .17f, .526f, .20f, .13f, .905f);

    private static Path polygon(float... xy) {
        Path path = new Path();
        path.moveTo(xy[0], xy[1]);
        for (int i = 2; i < xy.length; i += 2) path.lineTo(xy[i], xy[i + 1]);
        path.close();
        return path;
    }
}
