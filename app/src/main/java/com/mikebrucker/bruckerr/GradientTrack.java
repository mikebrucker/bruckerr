package com.mikebrucker.bruckerr;

import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.view.View;
import com.google.android.material.slider.Slider;

/**
 * A slider's track as a gradient, for a color part (chroma, tone) whose track shows what each value gives. Drawn as
 * the slider's background, with its own track and stop dots made clear. Keeps M3's look: the slider's track size and
 * corners, and the gap around the handle with its small inside corners.
 */
final class GradientTrack extends Drawable {

    private final Slider slider;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();
    private int[] colors = { Color.TRANSPARENT, Color.TRANSPARENT };

    private GradientTrack(Slider slider) {
        this.slider = slider;
    }

    static GradientTrack install(Slider slider) {
        GradientTrack track = new GradientTrack(slider);
        ColorStateList clear = ColorStateList.valueOf(Color.TRANSPARENT);
        slider.setTrackActiveTintList(clear);
        slider.setTrackInactiveTintList(clear);
        slider.setTrackStopIndicatorSize(0);
        slider.setBackground(track);
        return track;
    }

    /** From the slider's start to its end, evenly spaced */
    void setColors(int[] colors) {
        this.colors = colors;
        invalidateSelf();
    }

    @Override
    public void draw(Canvas canvas) {
        float left = getBounds().left + slider.getTrackSidePadding();
        float right = getBounds().right - slider.getTrackSidePadding();
        float half = slider.getTrackHeight() / 2f;
        float top = getBounds().exactCenterY() - half;
        float bottom = top + 2 * half;
        boolean rtl = slider.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
        float fraction = (slider.getValue() - slider.getValueFrom()) / (slider.getValueTo() - slider.getValueFrom());
        float thumb = rtl ? right - fraction * (right - left) : left + fraction * (right - left);
        float gap = slider.getThumbWidth() / 2f + slider.getThumbTrackGapSize();
        paint.setShader(new LinearGradient(rtl ? right : left, 0, rtl ? left : right, 0, colors, null, Shader.TileMode.CLAMP));
        float outer = slider.getTrackCornerSize();
        float inner = slider.getTrackInsideCornerSize();
        path.rewind();
        if (thumb - gap > left) {
            rect.set(left, top, thumb - gap, bottom);
            path.addRoundRect(rect, new float[] { outer, outer, inner, inner, inner, inner, outer, outer }, Path.Direction.CW);
        }
        if (thumb + gap < right) {
            rect.set(thumb + gap, top, right, bottom);
            path.addRoundRect(rect, new float[] { inner, inner, outer, outer, outer, outer, inner, inner }, Path.Direction.CW);
        }
        canvas.drawPath(path, paint);
    }

    @Override
    public void setAlpha(int alpha) {
        paint.setAlpha(alpha);
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
        paint.setColorFilter(colorFilter);
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
