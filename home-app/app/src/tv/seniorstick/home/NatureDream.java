package tv.seniorstick.home;

import android.service.dreams.DreamService;
import android.view.Gravity;
import android.widget.FrameLayout;

/** Screensaver using the same rotating nature wallpapers. */
public class NatureDream extends DreamService {
    private WallpaperView wall;

    @Override public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setInteractive(false);
        setFullscreen(true);
        FrameLayout root = new FrameLayout(this);
        wall = new WallpaperView(this, Gravity.BOTTOM | Gravity.START);
        root.addView(wall, new FrameLayout.LayoutParams(-1, -1));
        android.view.View scrim = new android.view.View(this);
        scrim.setBackground(new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.BOTTOM_TOP, new int[]{0x8C000000, 0x00000000}));
        wall.addBelowCredits(scrim, new FrameLayout.LayoutParams(-1, getResources().getDisplayMetrics().heightPixels / 3, Gravity.BOTTOM));
        root.addView(Ui.clock(this, true), WallpaperView.clockParams(this));
        setContentView(root);
    }

    @Override public void onDreamingStarted() { super.onDreamingStarted(); wall.start(); }
    @Override public void onDreamingStopped() { wall.stop(); super.onDreamingStopped(); }
    @Override public void onDetachedFromWindow() { if (wall != null) wall.release(); super.onDetachedFromWindow(); }
}
