package com.mikebrucker.bruckerr;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.Build;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;
import android.view.animation.AnimationUtils;
import androidx.graphics.shapes.Morph;
import androidx.graphics.shapes.RoundedPolygon;
import androidx.graphics.shapes.Shapes_androidKt;
import com.google.android.material.shape.MaterialShapes;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * A shape from M3's shape library that slowly morphs into another picked at random when told (takeTurns). It stays
 * still with animations off, and only runs while it shows. MaterialShapes is restricted in Views (it's public in
 * Compose).
 */
@SuppressLint("RestrictedApi")
public class MorphingShape extends View {

    private static final RoundedPolygon[] SHAPES = {
        MaterialShapes.CIRCLE,
        MaterialShapes.SQUARE,
        MaterialShapes.SLANTED_SQUARE,
        MaterialShapes.ARCH,
        MaterialShapes.FAN,
        MaterialShapes.ARROW,
        MaterialShapes.SEMI_CIRCLE,
        MaterialShapes.OVAL,
        MaterialShapes.PILL,
        MaterialShapes.TRIANGLE,
        MaterialShapes.DIAMOND,
        MaterialShapes.CLAM_SHELL,
        MaterialShapes.PENTAGON,
        MaterialShapes.GEM,
        MaterialShapes.SUNNY,
        MaterialShapes.VERY_SUNNY,
        MaterialShapes.COOKIE_4,
        MaterialShapes.COOKIE_6,
        MaterialShapes.COOKIE_7,
        MaterialShapes.COOKIE_9,
        MaterialShapes.COOKIE_12,
        MaterialShapes.GHOSTISH,
        MaterialShapes.CLOVER_4,
        MaterialShapes.CLOVER_8,
        MaterialShapes.BURST,
        MaterialShapes.SOFT_BURST,
        MaterialShapes.BOOM,
        MaterialShapes.SOFT_BOOM,
        MaterialShapes.FLOWER,
        MaterialShapes.PUFFY,
        MaterialShapes.PUFFY_DIAMOND,
        MaterialShapes.PIXEL_CIRCLE,
        MaterialShapes.PIXEL_TRIANGLE,
        MaterialShapes.BUN,
        MaterialShapes.HEART,
    };
    /** 5% faster than 3 s, up to twice that, like the rests */
    private static final long MORPH_MIN_MILLIS = 2857;
    private static final long MORPH_MAX_MILLIS = 5714;
    /** Between one morph and the next, whichever shapes they are */
    private static final long REST_MIN_MILLIS = 2500;
    private static final long REST_MAX_MILLIS = 5000;
    private static final Random random = new Random();

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final Matrix toBounds = new Matrix();
    private final ValueAnimator animator = ValueAnimator.ofFloat(0f, 1f);
    /** The one it shows, or morphs from */
    private RoundedPolygon shape = SHAPES[random.nextInt(SHAPES.length)];
    private RoundedPolygon to;
    /** Set with to while a morph is asked for, until it ends */
    private Morph morph;
    private float progress;
    private Runnable onDone;
    private boolean visible;
    /** Before a morph: how long it had left at restFrom, by the uptime clock, which only counts while it shows */
    private boolean resting;
    private long restLeft;
    private long restFrom;
    private boolean hurried;
    private long hurryMinMillis;
    private long hurryMaxMillis;
    private final Runnable endRest = () -> {
        resting = false;
        animator.start();
    };

    public MorphingShape(Context context, AttributeSet attrs) {
        super(context, attrs);
        TypedValue easing = new TypedValue();
        context.getTheme().resolveAttribute(com.google.android.material.R.attr.motionEasingStandardInterpolator, easing, true);
        animator.setInterpolator(AnimationUtils.loadInterpolator(context, easing.resourceId));
        animator.addUpdateListener(animation -> {
            progress = (float) animation.getAnimatedValue();
            invalidate();
        });
        animator.addListener(
            new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) {
                    shape = to;
                    to = null;
                    morph = null;
                    invalidate();
                    Runnable done = onDone;
                    onDone = null;
                    done.run();
                }
            }
        );
    }

    void setColor(int color) {
        paint.setColor(color);
        invalidate();
    }

    /**
     * One morph at a time: after a rest, one of the shapes, each as likely, morphs, then again. So one can go twice in a
     * row, or wait a long while. No two of them are ever alike.
     */
    static void takeTurns(MorphingShape... shapes) {
        List<MorphingShape> group = Arrays.asList(shapes);
        apart(group);
        takeTurns(true, group);
    }

    /** Shapes added to the list later join in from the next turn. Two can be alike, since there may be more than shapes. */
    static void takeTurns(List<MorphingShape> shapes) {
        takeTurns(false, shapes);
    }

    /** Into a shape it doesn't show, nor, when distinct, any of the others */
    private static void takeTurns(boolean distinct, List<MorphingShape> shapes) {
        MorphingShape turn = shapes.get(random.nextInt(shapes.size()));
        turn.morphLater(
            unused(distinct ? shapes : Collections.singletonList(turn)),
            between(MORPH_MIN_MILLIS, MORPH_MAX_MILLIS),
            between(REST_MIN_MILLIS, REST_MAX_MILLIS),
            () -> takeTurns(distinct, shapes)
        );
    }

    /**
     * Each on its own: after a rest between restMinMillis and restMaxMillis, it morphs morphSpeed times as fast as
     * usual, then again. No two of them are ever alike, nor morph into the same shape.
     */
    static void morphOnTheirOwn(float morphSpeed, long restMinMillis, long restMaxMillis, MorphingShape... shapes) {
        List<MorphingShape> group = Arrays.asList(shapes);
        apart(group);
        // Their first morphs one after another, in a random order, a rest apart, so they don't bunch up at the start
        List<MorphingShape> order = new ArrayList<>(group);
        Collections.shuffle(order, random);
        long firstRestMillis = 0;
        for (MorphingShape shape : order) {
            firstRestMillis += between(restMinMillis, restMaxMillis);
            shape.morphOnItsOwn(firstRestMillis, morphSpeed, restMinMillis, restMaxMillis, group);
        }
    }

    private void morphOnItsOwn(long restMillis, float morphSpeed, long restMinMillis, long restMaxMillis, List<MorphingShape> group) {
        morphLater(
            unused(group),
            (long) (between(MORPH_MIN_MILLIS, MORPH_MAX_MILLIS) / morphSpeed),
            restMillis,
            () -> morphOnItsOwn(between(restMinMillis, restMaxMillis), morphSpeed, restMinMillis, restMaxMillis, group)
        );
    }

    /** Shows no two alike */
    private static void apart(List<MorphingShape> shapes) {
        List<RoundedPolygon> unused = new ArrayList<>(Arrays.asList(SHAPES));
        Collections.shuffle(unused, random);
        for (int i = 0; i < shapes.size(); i++) {
            shapes.get(i).shape = unused.get(i);
            shapes.get(i).invalidate();
        }
    }

    /** A shape none of these show or morph into */
    private static RoundedPolygon unused(List<MorphingShape> shapes) {
        List<RoundedPolygon> choices = new ArrayList<>(Arrays.asList(SHAPES));
        for (MorphingShape shape : shapes) {
            choices.remove(shape.shape);
            choices.remove(shape.to);
        }
        return choices.get(random.nextInt(choices.size()));
    }

    /** Rests, morphs into to, then runs onDone. Never with animations off, which ends the turns. */
    private void morphLater(RoundedPolygon to, long morphMillis, long restMillis, Runnable onDone) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !ValueAnimator.areAnimatorsEnabled()) {
            return;
        }
        this.to = to;
        this.onDone = onDone;
        morph = new Morph(shape, to);
        progress = 0f;
        animator.setDuration(morphMillis);
        rest(hurried ? Math.min(restMillis, between(hurryMinMillis, hurryMaxMillis)) : restMillis);
    }

    /** Till calmDown, rests between restMinMillis and restMaxMillis, the one under way too if it has longer left */
    void hurry(long restMinMillis, long restMaxMillis) {
        hurried = true;
        hurryMinMillis = restMinMillis;
        hurryMaxMillis = restMaxMillis;
        if (resting) {
            rest(Math.min(restLeft(), between(restMinMillis, restMaxMillis)));
        }
    }

    /** Back to the usual rests, from the next one */
    void calmDown() {
        hurried = false;
    }

    private void rest(long millis) {
        removeCallbacks(endRest);
        resting = true;
        restLeft = millis;
        restFrom = SystemClock.uptimeMillis();
        if (visible) {
            postDelayed(endRest, millis);
        }
    }

    private long restLeft() {
        return visible ? Math.max(0, restLeft - (SystemClock.uptimeMillis() - restFrom)) : restLeft;
    }

    private static long between(long min, long max) {
        return min + (long) (random.nextFloat() * (max - min));
    }

    /** Paused rather than canceled, since a cancel also ends it, which would pass the turn on. */
    @Override
    public void onVisibilityAggregated(boolean isVisible) {
        super.onVisibilityAggregated(isVisible);
        if (isVisible == visible) {
            return;
        }
        if (!isVisible) {
            if (resting) {
                restLeft = restLeft();
                removeCallbacks(endRest);
            }
            animator.pause();
        } else if (animator.isPaused()) {
            animator.resume();
        } else if (resting) {
            restFrom = SystemClock.uptimeMillis();
            postDelayed(endRest, restLeft);
        }
        visible = isVisible;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        // The shapes are in a unit square.
        path.rewind();
        if (morph != null) {
            Shapes_androidKt.toPath(morph, progress, path);
        } else {
            Shapes_androidKt.toPath(shape, path);
        }
        toBounds.setScale(getWidth() - getPaddingLeft() - getPaddingRight(), getHeight() - getPaddingTop() - getPaddingBottom());
        toBounds.postTranslate(getPaddingLeft(), getPaddingTop());
        path.transform(toBounds);
        canvas.drawPath(path, paint);
    }
}
