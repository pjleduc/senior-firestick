package tv.seniorstick.home;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Full-screen rotating nature wallpaper: slow crossfade plus an optional gentle pan/zoom. */
final class WallpaperView extends FrameLayout {
    static final long SHOW_MS = 45_000, FADE_MS = 2_500;
    static final boolean MOTION = true;

    private final ImageView[] layers = new ImageView[2];
    private final Bitmap[] bitmaps = new Bitmap[2];
    private final TextView caption, credit;
    private final LinearLayout creditBox;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Runnable next = this::showNext;
    private JSONArray items = new JSONArray();
    private int front = 0, index, generation = 0;
    private boolean running, shownOnce, flip;

    WallpaperView(Context c, int creditGravity) {
        super(c);
        setBackgroundColor(0xFF000000);
        for (int i = 0; i < 2; i++) {
            ImageView v = new ImageView(c);
            v.setScaleType(ImageView.ScaleType.CENTER_CROP);
            v.setAlpha(0f);
            layers[i] = v;
            addView(v, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        }
        creditBox = new LinearLayout(c);
        creditBox.setOrientation(LinearLayout.VERTICAL);
        caption = Ui.text(c, 15, Ui.MEDIUM, 0xEEFFFFFF);
        credit = Ui.text(c, 11, Ui.LIGHT, 0xB3FFFFFF);
        creditBox.addView(caption);
        creditBox.addView(credit);
        creditBox.setAlpha(0f);
        LayoutParams lp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, creditGravity);
        lp.setMargins(Ui.dp(c, 48), Ui.dp(c, 34), Ui.dp(c, 48), Ui.dp(c, 34));
        addView(creditBox, lp);
        try (InputStream in = c.getAssets().open("wallpapers/credits.json")) {
            byte[] b = new byte[in.available()];
            int n = 0;
            while (n < b.length) { int r = in.read(b, n, b.length - n); if (r < 0) break; n += r; }
            items = new JSONArray(new String(b, 0, n, "UTF-8"));
        } catch (Exception ignored) { }
        index = items.length() > 0 ? new Random().nextInt(items.length()) : 0;
    }

    /** Insert a view (e.g. a legibility scrim) above the photos but below the credit line. */
    void addBelowCredits(android.view.View v, LayoutParams lp) { addView(v, 2, lp); }

    void start() {
        if (running || items.length() == 0) return;
        running = true;
        if (!shownOnce) load(index); else ui.postDelayed(next, SHOW_MS);
    }

    void stop() {
        running = false;
        generation++;
        ui.removeCallbacks(next);
        for (ImageView v : layers) v.animate().cancel();
    }

    void release() {
        stop();
        io.shutdownNow();
    }

    private void showNext() {
        if (!running) return;
        index = (index + 1) % items.length();
        load(index);
    }

    private void load(final int i) {
        final int gen = generation;
        io.execute(() -> {
            Bitmap bmp = null;
            try (InputStream in = getContext().getAssets().open("wallpapers/" + items.getJSONObject(i).getString("file"))) {
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inPreferredConfig = Bitmap.Config.ARGB_8888;
                bmp = BitmapFactory.decodeStream(in, null, o);
            } catch (Exception ignored) { }
            final Bitmap b = bmp;
            ui.post(() -> {
                if (gen != generation || !running || b == null) { if (b != null) b.recycle(); return; }
                swapIn(b, i);
            });
        });
    }

    private void swapIn(Bitmap b, int i) {
        final int back = 1 - front;
        final ImageView in = layers[back], out = layers[front];
        final int outSlot = front;
        in.animate().cancel();
        in.setImageBitmap(b);
        bitmaps[back] = b;
        in.setScaleX(MOTION ? 1.04f : 1f); in.setScaleY(MOTION ? 1.04f : 1f); in.setTranslationX(0f);
        in.animate().alpha(1f).setDuration(shownOnce ? FADE_MS : 900).setInterpolator(null).withEndAction(null).start();
        if (MOTION) {
            // start zoomed 4% so the 18dp pan never exposes an edge
            float dx = Ui.dp(getContext(), 18) * (flip ? 1 : -1);
            in.setTranslationX(-dx);
            in.animate().scaleX(1.10f).scaleY(1.10f).translationX(dx)
                    .setDuration(SHOW_MS + FADE_MS * 2).setInterpolator(new LinearInterpolator()).start();
            flip = !flip;
        }
        out.animate().alpha(0f).setDuration(FADE_MS).withEndAction(() -> {
            out.setImageDrawable(null);
            if (bitmaps[outSlot] != null && bitmaps[outSlot] != b) { bitmaps[outSlot].recycle(); bitmaps[outSlot] = null; }
        }).start();
        front = back;
        shownOnce = true;
        showCredit(i);
        ui.removeCallbacks(next);
        ui.postDelayed(next, SHOW_MS);
    }

    private void showCredit(final int i) {
        creditBox.animate().alpha(0f).setDuration(600).withEndAction(() -> {
            try {
                JSONObject o = items.getJSONObject(i);
                caption.setText(o.optString("caption"));
                credit.setText(o.optString("author") + "  ·  " + o.optString("license") + "  ·  Wikimedia Commons");
            } catch (Exception ignored) { }
            creditBox.animate().alpha(1f).setDuration(900).withEndAction(null).start();
        }).start();
    }

    static FrameLayout.LayoutParams clockParams(Context c) {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.END);
        lp.setMargins(0, Ui.dp(c, 28), Ui.dp(c, 48), 0);
        return lp;
    }
}
