package org.telegram.ui.Focus;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import androidx.core.graphics.ColorUtils;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.Components.SectionsScrollView;
import java.util.HashSet;
import java.util.Set;

/** Uses Telegram's shared glass header and scroll capture, rather than a blur per card. */
public abstract class FocusScreenActivity extends BaseFragment {
    private SectionsScrollView glassScroll;
    private boolean resumed;
    private void clearLayers() {
        if (glassScroll == null || glassScroll.getChildCount() == 0) return;
        LinearLayout content = (LinearLayout) glassScroll.getChildAt(0);
        for (int i = 0; i < content.getChildCount(); i++) {
            View child = content.getChildAt(i);
            if (child.getLayerType() != View.LAYER_TYPE_NONE) child.setLayerType(View.LAYER_TYPE_NONE, null);
        }
    }
    /** Keep a bounded cache for this active screen, avoiding texture allocation on every reverse scroll. */
    private void cacheScrollingCards() {
        if (!resumed || !glassScroll.isHardwareAccelerated()) return;
        LinearLayout content = (LinearLayout) glassScroll.getChildAt(0);
        int top = glassScroll.getScrollY(), bottom = top + glassScroll.getHeight();
        if (glassScroll.getHeight() == 0) return;
        long remaining = 16L * 1024 * 1024;
        Set<View> wanted = new HashSet<>();
        // Visible cards first, then retained textures, then prewarm nearby content if it fits.
        for (int pass = 0; pass < 3; pass++) for (int i = 0; i < content.getChildCount(); i++) {
            View child = content.getChildAt(i);
            boolean visible = child.getBottom() > top && child.getTop() < bottom;
            if (wanted.contains(child) || pass == 0 && !visible || pass == 1 && child.getLayerType() != View.LAYER_TYPE_HARDWARE) continue;
            long bytes = (long) child.getWidth() * child.getHeight() * 4;
            if (bytes > 0 && bytes <= remaining) { wanted.add(child); remaining -= bytes; }
        }
        for (int i = 0; i < content.getChildCount(); i++) {
            View child = content.getChildAt(i);
            int layer = wanted.contains(child) ? View.LAYER_TYPE_HARDWARE : View.LAYER_TYPE_NONE;
            if (child.getLayerType() != layer) child.setLayerType(layer, null);
        }
    }
    protected final View finishScreen(ScrollView previous) {
        setHasOwnBackground(true);
        Context context = previous.getContext();
        LinearLayout content = (LinearLayout) previous.getChildAt(0);
        previous.removeView(content);
        glassScroll = new SectionsScrollView(context, content, resourceProvider, false);
        glassScroll.setFillViewport(true);
        glassScroll.setDrawBackground(false);
        glassScroll.setBackgroundColor(android.graphics.Color.TRANSPARENT);
        glassScroll.addView(content);
        glassScroll.onScroll(this::cacheScrollingCards);
        glassScroll.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> cacheScrollingCards());
        FrameLayout root = new FrameLayout(context);
        root.setBackgroundColor(FocusViews.BACKGROUND);
        root.addView(glassScroll, new FrameLayout.LayoutParams(-1, -1));
        fragmentView = root;
        return root;
    }
    @Override protected void onViewCreated(View view) {
        super.onViewCreated(view);
        Drawable glass = actionBar.getBackground();
        if (glass != null) {
            // The shared fade can be transparent where bright controls scroll under the title.
            GradientDrawable scrim = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[] {ColorUtils.setAlphaComponent(FocusViews.BACKGROUND, 232),
                            ColorUtils.setAlphaComponent(FocusViews.BACKGROUND, 184)});
            actionBar.setBackground(null);
            actionBar.setBackground(new LayerDrawable(new Drawable[] {glass, scrim}));
        }
    }

    @Override public boolean isLightStatusBar() { return false; }
    @Override public boolean isSupportEdgeToEdge() { return true; }
    @Override public void onResume() { super.onResume(); resumed = true; glassScroll.post(this::cacheScrollingCards); }
    @Override public void onPause() {
        resumed = false; clearLayers(); super.onPause();
    }
    @Override public void onFragmentDestroy() {
        resumed = false; clearLayers(); super.onFragmentDestroy();
    }
    @Override protected SectionsScrollView getScrollViewForSimpleGlass() { return glassScroll; }
}
