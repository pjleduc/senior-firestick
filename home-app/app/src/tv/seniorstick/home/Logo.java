package tv.seniorstick.home;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

import java.util.HashMap;
import java.util.Map;

/**
 * Gives every app logo the same margin on its tile. Apps ship 16:9 banners where the logo may touch the edges.
 * On a plain or transparent background the logo is cut out, then centred on a tile of the same colour.
 * A banner with a picture or gradient behind the logo is returned as is, filling the tile.
 */
final class Logo {
    private Logo() {}
    private static final float MAX_W = 0.70f, MAX_H = 0.50f; // share of the tile the logo may fill
    private static final float MAX_ENLARGE = 1.25f;          // more would look blurry
    private static final int LIGHT = 0xFFF2F2F4, DARK = 0xFF1B1B1F;
    private static final Map<String, Bitmap> CACHE = new HashMap<>();

    static Bitmap tile(String key, Drawable banner, int w, int h) {
        key += "/" + w + "x" + h;
        Bitmap b = CACHE.get(key);
        if (b == null) CACHE.put(key, b = draw(banner, w, h));
        return b;
    }

    private static Bitmap draw(Drawable d, int w, int h) {
        int iw = d.getIntrinsicWidth(), ih = d.getIntrinsicHeight();
        if (iw <= 0 || ih <= 0) { iw = w; ih = h; }
        float fill = Math.max((float) w / iw, (float) h / ih);
        // Read at the tile's own scale, or larger when the banner has more detail.
        float s = Math.max(fill, Math.min(1f, 1280f / iw));
        int sw = Math.round(iw * s), sh = Math.round(ih * s);
        Bitmap src = Bitmap.createBitmap(sw, sh, Bitmap.Config.ARGB_8888);
        d.setBounds(0, 0, sw, sh);
        d.draw(new Canvas(src));
        int[] px = new int[sw * sh];
        src.getPixels(px, 0, sw, 0, 0, sw, sh);

        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Paint smooth = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
        Integer bg = background(px, sw, sh);
        Rect logo = bg == null ? null : bounds(px, sw, sh, bg);
        if (logo == null) {
            c.drawColor(LIGHT);
            float f = Math.max((float) w / sw, (float) h / sh), fw = sw * f, fh = sh * f;
            c.drawBitmap(src, null, new RectF((w - fw) / 2, (h - fh) / 2, (w + fw) / 2, (h + fh) / 2), smooth);
            return out;
        }
        c.drawColor(Color.alpha(bg) < 128 ? (bright(px) ? DARK : LIGHT) : bg | 0xFF000000);
        float f = Math.min(Math.min(w * MAX_W / logo.width(), h * MAX_H / logo.height()), MAX_ENLARGE * fill / s);
        float lw = logo.width() * f, lh = logo.height() * f;
        c.drawBitmap(src, logo, new RectF((w - lw) / 2, (h - lh) / 2, (w + lw) / 2, (h + lh) / 2), smooth);
        return out;
    }

    private static boolean near(int a, int b) {
        if (Color.alpha(a) < 40 && Color.alpha(b) < 40) return true;
        return Math.abs(Color.alpha(a) - Color.alpha(b)) < 40 && Math.abs(Color.red(a) - Color.red(b)) < 24
                && Math.abs(Color.green(a) - Color.green(b)) < 24 && Math.abs(Color.blue(a) - Color.blue(b)) < 24;
    }

    /** The colour along the edges, or null when they are not one plain colour. */
    private static Integer background(int[] px, int w, int h) {
        int in = Math.max(2, h / 60), n = 64, k = 0;
        int[] edge = new int[n * 4];
        for (int i = 0; i < n; i++) {
            int x = in + (w - 1 - 2 * in) * i / (n - 1), y = in + (h - 1 - 2 * in) * i / (n - 1);
            edge[k++] = px[in * w + x];
            edge[k++] = px[(h - 1 - in) * w + x];
            edge[k++] = px[y * w + in];
            edge[k++] = px[y * w + w - 1 - in];
        }
        int best = 0, color = 0;
        for (int a : edge) {
            int same = 0;
            for (int b : edge) if (near(a, b)) same++;
            if (same > best) { best = same; color = a; }
        }
        return best >= edge.length * 0.8f ? color : null;
    }

    /** The box around everything that is not background; null if there is nothing. The outermost pixels (rounded corners) are ignored. */
    private static Rect bounds(int[] px, int w, int h, int bg) {
        int in = Math.max(2, h / 60), corner = h / 8;
        int l = w, t = h, r = -1, b = -1;
        for (int y = in; y < h - in; y++) for (int x = in; x < w - in; x++) {
            if ((x < corner || x >= w - corner) && (y < corner || y >= h - corner)) continue;
            if (near(px[y * w + x], bg)) continue;
            if (x < l) l = x;
            if (x > r) r = x;
            if (y < t) t = y;
            if (y > b) b = y;
        }
        return r < l || b < t ? null : new Rect(Math.max(0, l - 1), Math.max(0, t - 1), Math.min(w, r + 2), Math.min(h, b + 2));
    }

    /** A mostly white logo on a transparent background needs a dark tile. */
    private static boolean bright(int[] px) {
        long sum = 0, n = 0;
        for (int p : px) if (Color.alpha(p) > 128) { sum += (Color.red(p) * 3 + Color.green(p) * 6 + Color.blue(p)) / 10; n++; }
        return n > 0 && sum / n > 200;
    }
}
