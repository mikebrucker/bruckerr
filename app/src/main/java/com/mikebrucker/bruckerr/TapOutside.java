package com.mikebrucker.bruckerr;

import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.widget.EditText;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.android.material.textfield.TextInputLayout;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Tapping outside the focused text field unfocuses it and closes the keyboard. Android keeps the focus until
 * another focusable view takes it, which blank space and buttons can't. Per window, so a dialog needs install.
 */
final class TapOutside {

    private final Window window;
    /** Must be focusable in touch mode, to take the focus from the field. */
    private final View focusTarget;
    private final Consumer<View> onLeave;
    /** Set by a tap that took the focus, until the tap ends. */
    private boolean closeKeyboard;

    TapOutside(Window window, View focusTarget, Consumer<View> onLeave) {
        this.window = window;
        this.focusTarget = focusTarget;
        this.onLeave = onLeave;
    }

    /** For a window whose dispatchTouchEvent can't be overridden, like a dialog's. */
    void install() {
        Window.Callback original = window.getCallback();
        window.setCallback(
            (Window.Callback) Proxy.newProxyInstance(Window.Callback.class.getClassLoader(), new Class<?>[] { Window.Callback.class }, (proxy, method, args) -> {
                if (method.getName().equals("dispatchTouchEvent")) {
                    return dispatch((MotionEvent) args[0], original::dispatchTouchEvent);
                }
                try {
                    return method.invoke(original, args);
                } catch (InvocationTargetException e) {
                    throw e.getCause();
                }
            })
        );
    }

    boolean dispatch(MotionEvent event, Predicate<MotionEvent> superDispatch) {
        View focused = window.getCurrentFocus();
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN && focused instanceof EditText && !isInside(textField(focused), event)) {
            if (onLeave != null) {
                onLeave.accept(focused);
            }
            focusTarget.requestFocus();
            closeKeyboard = true;
        }
        boolean handled = superDispatch.test(event);
        int action = event.getActionMasked();
        if ((action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) && closeKeyboard) {
            closeKeyboard = false;
            if (!(window.getCurrentFocus() instanceof EditText)) {
                WindowCompat.getInsetsController(window, focusTarget).hide(WindowInsetsCompat.Type.ime());
            }
        }
        return handled;
    }

    /** The enclosing TextInputLayout, so a tap on its end icon counts as inside. */
    private static View textField(View editText) {
        for (View view = editText; view.getParent() instanceof View; view = (View) view.getParent()) {
            if (view instanceof TextInputLayout) {
                return view;
            }
        }
        return editText;
    }

    private static boolean isInside(View view, MotionEvent event) {
        int[] location = new int[2];
        view.getLocationOnScreen(location);
        float x = event.getRawX() - location[0];
        float y = event.getRawY() - location[1];
        return x >= 0 && y >= 0 && x < view.getWidth() && y < view.getHeight();
    }
}
