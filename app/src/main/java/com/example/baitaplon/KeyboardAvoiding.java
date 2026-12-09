package com.example.baitaplon;

import android.graphics.Rect;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsAnimationCompat;
import androidx.core.view.WindowInsetsCompat;

import java.util.List;

/**
 * Android version of React Native's KeyboardAvoidingView.
 *
 * The app draws edge-to-edge, which turns off android:windowSoftInputMode="adjustResize".
 * This puts that behaviour back for a screen's root view:
 *  - pads the root by the status/navigation bars, and by the keyboard height while it is open
 *  - follows the keyboard's open/close animation frame by frame
 *  - scrolls the focused text field into view once the keyboard has opened
 *
 * Usage in onCreate, after setContentView:
 *     KeyboardAvoiding.apply(findViewById(R.id.main));
 */
public final class KeyboardAvoiding {

    private KeyboardAvoiding() {}

    public static void apply(@NonNull View root) {
        apply(root, null);
    }

    /**
     * @param onKeyboardChanged optional; runs after the keyboard has finished opening or closing,
     *                          e.g. to scroll a game board so the active row stays visible.
     */
    public static void apply(@NonNull View root, @Nullable Runnable onKeyboardChanged) {
        final boolean[] animating = {false};

        // Final position: whenever insets change (keyboard shown/hidden, rotation, etc.)
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            if (!animating[0]) {
                applyPadding(v, insets);
                v.post(() -> afterKeyboardChange(v, onKeyboardChanged));
            }
            return insets;
        });

        // Smooth: follow the keyboard while it slides in or out
        ViewCompat.setWindowInsetsAnimationCallback(root,
                new WindowInsetsAnimationCompat.Callback(
                        WindowInsetsAnimationCompat.Callback.DISPATCH_MODE_STOP) {
                    @Override
                    public void onPrepare(@NonNull WindowInsetsAnimationCompat animation) {
                        if (isIme(animation)) animating[0] = true;
                    }

                    @NonNull
                    @Override
                    public WindowInsetsCompat onProgress(@NonNull WindowInsetsCompat insets,
                            @NonNull List<WindowInsetsAnimationCompat> running) {
                        if (animating[0]) applyPadding(root, insets);
                        return insets;
                    }

                    @Override
                    public void onEnd(@NonNull WindowInsetsAnimationCompat animation) {
                        if (!isIme(animation)) return;
                        animating[0] = false;
                        WindowInsetsCompat insets = ViewCompat.getRootWindowInsets(root);
                        if (insets != null) applyPadding(root, insets);
                        root.post(() -> afterKeyboardChange(root, onKeyboardChanged));
                    }
                });

        ViewCompat.requestApplyInsets(root);
    }

    private static boolean isIme(WindowInsetsAnimationCompat animation) {
        return (animation.getTypeMask() & WindowInsetsCompat.Type.ime()) != 0;
    }

    private static void applyPadding(View v, WindowInsetsCompat insets) {
        Insets bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
        Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
        v.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, ime.bottom));
    }

    private static void afterKeyboardChange(View root, @Nullable Runnable onKeyboardChanged) {
        View focused = root.findFocus();
        if (focused != null && focused.getWidth() > 1 && focused.getHeight() > 1) {
            // Ask the nearest ScrollView / NestedScrollView to bring the field into view
            Rect rect = new Rect(0, 0, focused.getWidth(), focused.getHeight());
            focused.requestRectangleOnScreen(rect, false);
        }
        if (onKeyboardChanged != null) onKeyboardChanged.run();
    }
}
