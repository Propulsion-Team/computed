package dev.propulsionteam.computed.editor;

import io.github.humbleui.skija.Canvas;
import io.github.humbleui.skija.ColorFilter;
import io.github.humbleui.skija.ColorMatrix;
import io.github.humbleui.skija.FilterBlurMode;
import io.github.humbleui.skija.Font;
import io.github.humbleui.skija.MaskFilter;
import io.github.humbleui.skija.Paint;
import io.github.humbleui.skija.PaintMode;
import io.github.humbleui.skija.PathEffect;
import io.github.humbleui.skija.Shader;
import io.github.humbleui.types.RRect;
import io.github.humbleui.types.Rect;

final class Draw implements AutoCloseable {
    final Paint paint = new Paint();

    /** Horizontal streak noise mapped to a faint black alpha: a brushed-metal grain. */
    private final Shader brushed;

    Draw() {
        try (Shader noise = Shader.makeFractalNoise(0.012f, 0.85f, 2, 11f);
                ColorFilter toAlpha = ColorFilter.makeMatrix(new ColorMatrix(
                        0, 0, 0, 0, 0,
                        0, 0, 0, 0, 0,
                        0, 0, 0, 0, 0,
                        0.09f, 0.09f, 0.09f, 0, -0.07f))) {
            brushed = noise.makeWithColorFilter(toAlpha);
        }
    }

    static int withAlpha(int argb, float alpha) {
        int a = Math.round(((argb >>> 24) & 0xFF) * alpha);
        return (a << 24) | (argb & 0xFFFFFF);
    }

    /** Mixes an opaque color toward white by t. */
    static int lighten(int argb, float t) {
        int r = (argb >> 16) & 0xFF;
        int g = (argb >> 8) & 0xFF;
        int b = argb & 0xFF;
        r += Math.round((255 - r) * t);
        g += Math.round((255 - g) * t);
        b += Math.round((255 - b) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    void fillRect(Canvas c, float x, float y, float w, float h, int color) {
        paint.reset();
        paint.setColor(color);
        c.drawRect(Rect.makeXYWH(x, y, Math.max(0f, w), Math.max(0f, h)), paint);
    }

    void strokeRect(Canvas c, float x, float y, float w, float h, int color, float stroke) {
        paint.reset();
        paint.setMode(PaintMode.STROKE);
        paint.setStrokeWidth(stroke);
        paint.setColor(color);
        c.drawRect(Rect.makeXYWH(x + 0.5f, y + 0.5f, Math.max(0f, w - 1), Math.max(0f, h - 1)), paint);
    }

    void fillRRect(Canvas c, float x, float y, float w, float h, float r, int color) {
        paint.reset();
        paint.setAntiAlias(true);
        paint.setColor(color);
        c.drawRRect(RRect.makeXYWH(x, y, w, h, r), paint);
    }

    void strokeRRect(Canvas c, float x, float y, float w, float h, float r, int color, float stroke) {
        paint.reset();
        paint.setAntiAlias(true);
        paint.setMode(PaintMode.STROKE);
        paint.setStrokeWidth(stroke);
        paint.setColor(color);
        c.drawRRect(RRect.makeXYWH(x + 0.5f, y + 0.5f, Math.max(0f, w - 1), Math.max(0f, h - 1), r), paint);
    }

    void shadow(Canvas c, float x, float y, float w, float h, float r, int color) {
        paint.reset();
        paint.setAntiAlias(true);
        paint.setColor(color);
        try (MaskFilter blur = MaskFilter.makeBlur(FilterBlurMode.NORMAL, 4f)) {
            paint.setMaskFilter(blur);
            c.drawRRect(RRect.makeXYWH(x, y, w, h, r), paint);
        }
    }

    /** Vertical gradient filled rounded rect; colors evenly spaced unless stops given. */
    void gradientRRect(Canvas c, float x, float y, float w, float h, float r, int[] colors, float[] stops) {
        paint.reset();
        paint.setAntiAlias(true);
        try (Shader s = Shader.makeLinearGradient(x, y, x, y + h, colors, stops)) {
            paint.setShader(s);
            c.drawRRect(RRect.makeXYWH(x, y, w, h, r), paint);
        }
    }

    /** Shadow cast inward from the top rim of a rounded-rect well. */
    void innerShadow(Canvas c, float x, float y, float w, float h, float r, float offsetY, int color) {
        c.save();
        c.clipRRect(RRect.makeXYWH(x, y, w, h, r), true);
        paint.reset();
        paint.setAntiAlias(true);
        paint.setMode(PaintMode.STROKE);
        paint.setStrokeWidth(3f);
        paint.setColor(color);
        try (MaskFilter blur = MaskFilter.makeBlur(FilterBlurMode.NORMAL, 1.2f)) {
            paint.setMaskFilter(blur);
            c.drawRRect(RRect.makeXYWH(x - 1.5f, y - 1.5f + offsetY, w + 3f, h + 3f, r + 1.5f), paint);
        }
        c.restore();
    }

    /** Fills a plain rect with a linear gradient running from (x0,y0) to (x1,y1). */
    void gradientRect(Canvas c, float x, float y, float w, float h, float x0, float y0, float x1, float y1, int[] colors) {
        paint.reset();
        try (Shader s = Shader.makeLinearGradient(x0, y0, x1, y1, colors)) {
            paint.setShader(s);
            c.drawRect(Rect.makeXYWH(x, y, Math.max(0f, w), Math.max(0f, h)), paint);
        }
    }

    /** Overlays brushed-metal grain on a rect of an already painted surface. */
    void brushed(Canvas c, float x, float y, float w, float h, float strength) {
        paint.reset();
        paint.setShader(brushed);
        paint.setAlphaf(strength);
        c.drawRect(Rect.makeXYWH(x, y, Math.max(0f, w), Math.max(0f, h)), paint);
    }

    /** Matte recess: a light lip under the lower edge, a flat floor and a shadow from the top rim. */
    void well(Canvas c, float x, float y, float w, float h, float r, int floor) {
        fillRRect(c, x, y + 0.75f, w, h, r, 0x16FFFFFF);
        fillRRect(c, x, y, w, h, r, floor);
        innerShadow(c, x, y, w, h, r, 0.9f, 0xE0000000);
    }

    /** Thin edge drawn just inside a rounded rect. */
    void hairlineRRect(Canvas c, float x, float y, float w, float h, float r, int color) {
        paint.reset();
        paint.setAntiAlias(true);
        paint.setMode(PaintMode.STROKE);
        paint.setStrokeWidth(0.5f);
        paint.setColor(color);
        c.drawRRect(RRect.makeXYWH(x + 0.25f, y + 0.25f, w - 0.5f, h - 0.5f, r - 0.25f), paint);
    }

    void dashedLine(Canvas c, float x0, float y0, float x1, float y1, int color, float on, float off) {
        paint.reset();
        paint.setMode(PaintMode.STROKE);
        paint.setStrokeWidth(1f);
        paint.setColor(color);
        try (PathEffect fx = PathEffect.makeDash(new float[] {on, off}, 0f)) {
            paint.setPathEffect(fx);
            c.drawLine(x0, y0, x1, y1, paint);
        }
    }

    void line(Canvas c, float x0, float y0, float x1, float y1, int color, float stroke, boolean aa) {
        paint.reset();
        paint.setAntiAlias(aa);
        paint.setMode(PaintMode.STROKE);
        paint.setStrokeWidth(stroke);
        paint.setColor(color);
        c.drawLine(x0, y0, x1, y1, paint);
    }

    void circle(Canvas c, float x, float y, float r, int color, boolean stroke, float strokeWidth) {
        paint.reset();
        paint.setAntiAlias(true);
        paint.setColor(color);
        if (stroke) {
            paint.setMode(PaintMode.STROKE);
            paint.setStrokeWidth(strokeWidth);
        }
        c.drawCircle(x, y, r, paint);
    }

    void text(Canvas c, String text, Font f, float x, float cy, int color, boolean rightAlign) {
        var m = f.getMetrics();
        float baseline = cy - (m.getAscent() + m.getDescent()) / 2f;
        float px = rightAlign ? x - f.measureTextWidth(text) : x;
        paint.reset();
        paint.setAntiAlias(true);
        paint.setColor(color);
        c.drawString(text, px, baseline, f, paint);
    }

    @Override
    public void close() {
        brushed.close();
        paint.close();
    }
}
