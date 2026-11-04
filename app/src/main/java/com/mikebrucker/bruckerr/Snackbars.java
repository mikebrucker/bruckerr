package com.mikebrucker.bruckerr;

import android.view.View;
import com.google.android.material.behavior.SwipeDismissBehavior;
import com.google.android.material.snackbar.BaseTransientBottomBar;
import com.google.android.material.snackbar.Snackbar;

/** Snackbar.make, but swipeable either way, not just toward the end. Needs a CoordinatorLayout above the view. */
final class Snackbars {

    private Snackbars() {
    }

    static Snackbar make(View view, CharSequence text, int duration) {
        return swipeEitherWay(Snackbar.make(view, text, duration));
    }

    static Snackbar make(View view, int text, int duration) {
        return swipeEitherWay(Snackbar.make(view, text, duration));
    }

    private static Snackbar swipeEitherWay(Snackbar snackbar) {
        BaseTransientBottomBar.Behavior behavior = new BaseTransientBottomBar.Behavior();
        behavior.setSwipeDirection(SwipeDismissBehavior.SWIPE_DIRECTION_ANY);
        return snackbar.setBehavior(behavior);
    }
}
