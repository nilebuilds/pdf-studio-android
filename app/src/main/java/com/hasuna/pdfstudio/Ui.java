package com.hasuna.pdfstudio;

import android.app.Activity;
import android.view.View;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/** Layout helpers shared by all screens. */
final class Ui {
    private Ui() {
    }

    /**
     * Android 15+ draws apps edge to edge. Pads the top view by the status bar height and the
     * bottom view by the navigation bar height, and keeps the sides clear of display cutouts.
     */
    static void edgeToEdge(View root, View top, View bottom) {
        final int topPad = top == null ? 0 : top.getPaddingTop();
        final int bottomPad = bottom == null ? 0 : bottom.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, w) -> {
            Insets i = w.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            if (top != null) {
                top.setPadding(top.getPaddingLeft(), topPad + i.top, top.getPaddingRight(), top.getPaddingBottom());
            }
            if (bottom != null) {
                bottom.setPadding(bottom.getPaddingLeft(), bottom.getPaddingTop(), bottom.getPaddingRight(),
                        bottomPad + i.bottom);
            }
            v.setPadding(i.left, 0, i.right, 0);
            return WindowInsetsCompat.CONSUMED;
        });
    }

    /** Thumbnail columns: 3 on phones, more on tablets and landscape. */
    static int gridSpan(Activity a) {
        float dp = a.getResources().getDisplayMetrics().widthPixels / a.getResources().getDisplayMetrics().density;
        return Math.max(3, (int) (dp / 140f));
    }
}
