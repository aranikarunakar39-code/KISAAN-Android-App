package com.example.ui;

import android.app.Activity;
import android.view.View;

import androidx.activity.ComponentActivity;
import androidx.activity.EdgeToEdge;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/**
 * Shared edge-to-edge and WindowInsets helper so every KISAAN screen respects
 * the status bar, navigation bar, display cutouts, and soft keyboard (IME).
 */
public final class EdgeToEdgeHelper {
    private EdgeToEdgeHelper() {
    }

    public static void enable(ComponentActivity activity, View root) {
        enable(activity, root, null, root);
    }

    public static void enable(ComponentActivity activity, View root, View topBar, View bottomContainer) {
        EdgeToEdge.enable(activity);
        if (root == null) return;

        final int topBaseLeft = topBar != null ? topBar.getPaddingLeft() : root.getPaddingLeft();
        final int topBaseTop = topBar != null ? topBar.getPaddingTop() : root.getPaddingTop();
        final int topBaseRight = topBar != null ? topBar.getPaddingRight() : root.getPaddingRight();
        final int topBaseBottom = topBar != null ? topBar.getPaddingBottom() : root.getPaddingBottom();

        final int bottomBaseLeft = bottomContainer != null ? bottomContainer.getPaddingLeft() : root.getPaddingLeft();
        final int bottomBaseTop = bottomContainer != null ? bottomContainer.getPaddingTop() : root.getPaddingTop();
        final int bottomBaseRight = bottomContainer != null ? bottomContainer.getPaddingRight() : root.getPaddingRight();
        final int bottomBaseBottom = bottomContainer != null ? bottomContainer.getPaddingBottom() : root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets systemBars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout()
            );
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            int bottomInset = Math.max(systemBars.bottom, ime.bottom);

            if (topBar != null && bottomContainer != null && topBar != bottomContainer) {
                topBar.setPadding(
                        topBaseLeft + systemBars.left,
                        topBaseTop + systemBars.top,
                        topBaseRight + systemBars.right,
                        topBaseBottom
                );
                bottomContainer.setPadding(
                        bottomBaseLeft + systemBars.left,
                        bottomBaseTop,
                        bottomBaseRight + systemBars.right,
                        bottomBaseBottom + bottomInset
                );
            } else if (topBar != null) {
                topBar.setPadding(
                        topBaseLeft + systemBars.left,
                        topBaseTop + systemBars.top,
                        topBaseRight + systemBars.right,
                        topBaseBottom
                );
                v.setPadding(
                        bottomBaseLeft + systemBars.left,
                        0,
                        bottomBaseRight + systemBars.right,
                        bottomBaseBottom + bottomInset
                );
            } else {
                v.setPadding(
                        bottomBaseLeft + systemBars.left,
                        topBaseTop + systemBars.top,
                        bottomBaseRight + systemBars.right,
                        bottomBaseBottom + bottomInset
                );
            }
            return insets;
        });
        ViewCompat.requestApplyInsets(root);
    }

    public static void enableOverlayHero(Activity activity, View root, View headerContent, View bottomContent) {
        if (activity instanceof ComponentActivity) {
            EdgeToEdge.enable((ComponentActivity) activity);
        }
        if (root == null) return;

        final int hTop = headerContent != null ? headerContent.getPaddingTop() : 0;
        final int hLeft = headerContent != null ? headerContent.getPaddingLeft() : 0;
        final int hRight = headerContent != null ? headerContent.getPaddingRight() : 0;
        final int hBottom = headerContent != null ? headerContent.getPaddingBottom() : 0;

        final int bTop = bottomContent != null ? bottomContent.getPaddingTop() : 0;
        final int bLeft = bottomContent != null ? bottomContent.getPaddingLeft() : 0;
        final int bRight = bottomContent != null ? bottomContent.getPaddingRight() : 0;
        final int bBottom = bottomContent != null ? bottomContent.getPaddingBottom() : 0;

        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout()
            );
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            int bottomInset = Math.max(bars.bottom, ime.bottom);
            if (headerContent != null) {
                headerContent.setPadding(hLeft + bars.left, hTop + bars.top, hRight + bars.right, hBottom);
            }
            if (bottomContent != null) {
                bottomContent.setPadding(bLeft + bars.left, bTop, bRight + bars.right, bBottom + bottomInset);
            }
            return insets;
        });
        ViewCompat.requestApplyInsets(root);
    }
}
