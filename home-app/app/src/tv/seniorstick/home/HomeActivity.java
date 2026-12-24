package tv.seniorstick.home;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Outline;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.content.res.ColorStateList;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A home screen with a grid of big tiles: 3 per row up to 6 apps, 4 per row above; past 2 rows it scrolls. Settings come from ConfigProvider (written over ADB):
 *   dock      packages, comma separated, in order (first = first tile)
 *   hide      packages that get no tile
 *   auto      on = also show every other installed TV app after the dock
 *   labels    always | focus (only under the selected tile)
 *   clock     large | normal;  date  on | off;  hours  24 | 12 | auto
 *   wifi      on = a button showing whether the TV is online, opening the Wi-Fi settings
 *   helper    hidden = Play Store and Settings appear only after pressing Up 5 times | shown
 */
public class HomeActivity extends Activity {
    static final String STORE = "com.android.vending";
    static final int HELPER_PRESSES = 5;
    static final long HELPER_WINDOW_MS = 3_000;

    private WallpaperView wall;
    private LinearLayout grid, chips;
    private ScrollView scroll;
    private final List<View> focusables = new ArrayList<>();
    private int lastFocus = 0;
    private boolean rebuilding, helperShown;
    private int upPresses;
    private long firstUp;
    private PackageManager pm;
    private TextView wifi;
    private ConnectivityManager net;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ConnectivityManager.NetworkCallback netWatch = new ConnectivityManager.NetworkCallback() {
        @Override public void onCapabilitiesChanged(Network n, NetworkCapabilities c) { ui.post(HomeActivity.this::showOnline); }
        @Override public void onLost(Network n) { ui.post(HomeActivity.this::showOnline); }
    };

    /** Apps installed, removed or turned off while the home screen is showing. */
    private final BroadcastReceiver appWatch = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { buildDock(); }
    };

    private String cfg(String key, String def) { return ConfigProvider.get(this, key, def); }
    private boolean is(String key, String def, String value) { return cfg(key, def).equals(value); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        net = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        pm = getPackageManager();
        FrameLayout root = new FrameLayout(this);
        root.setClipChildren(false);

        wall = new WallpaperView(this, Gravity.TOP | Gravity.START);
        root.addView(wall, new FrameLayout.LayoutParams(-1, -1));

        int h = getResources().getDisplayMetrics().heightPixels;
        View bottomScrim = new View(this);
        bottomScrim.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,
                new int[]{0xCC000000, 0x59000000, 0x00000000}));
        wall.addBelowCredits(bottomScrim, new FrameLayout.LayoutParams(-1, (int) (h * 0.62f), Gravity.BOTTOM));
        View topScrim = new View(this);
        topScrim.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x66000000, 0x00000000}));
        wall.addBelowCredits(topScrim, new FrameLayout.LayoutParams(-1, (int) (h * 0.22f), Gravity.TOP));

        root.addView(Ui.clock(this, false), WallpaperView.clockParams(this));

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setGravity(Gravity.CENTER_HORIZONTAL);
        column.setClipChildren(false);
        column.setClipToPadding(false);

        grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setClipChildren(false);
        grid.setClipToPadding(false);
        scroll = new ScrollView(this);
        scroll.setFocusable(false);
        scroll.setVerticalScrollBarEnabled(false);
        GradientDrawable glass = new GradientDrawable();
        glass.setCornerRadius(Ui.dp(this, 26));
        glass.setColor(0x33000000);
        glass.setStroke(Ui.dp(this, 1), 0x29FFFFFF);
        scroll.setBackground(glass);
        scroll.setPadding(Ui.dp(this, 20), Ui.dp(this, 10), Ui.dp(this, 20), Ui.dp(this, 6));
        scroll.addView(grid, new FrameLayout.LayoutParams(-2, -2));
        column.addView(scroll, new LinearLayout.LayoutParams(-2, -2));

        chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chips.setClipChildren(false);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-2, -2);
        clp.topMargin = Ui.dp(this, 14);
        column.addView(chips, clp);

        FrameLayout.LayoutParams colp = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        colp.bottomMargin = Ui.dp(this, 26);
        root.addView(column, colp);
        setContentView(root);
    }

    @Override protected void onStart() {
        super.onStart();
        helperShown = is("helper", "hidden", "shown");
        upPresses = 0;
        buildDock();
        wall.start();
        net.registerDefaultNetworkCallback(netWatch);
        IntentFilter f = new IntentFilter(Intent.ACTION_PACKAGE_ADDED);
        f.addAction(Intent.ACTION_PACKAGE_REMOVED);
        f.addAction(Intent.ACTION_PACKAGE_CHANGED);
        f.addDataScheme("package");
        registerReceiver(appWatch, f);
    }

    @Override protected void onStop() {
        net.unregisterNetworkCallback(netWatch);
        unregisterReceiver(appWatch);
        wall.stop();
        super.onStop();
    }

    @Override protected void onDestroy() {
        wall.release();
        super.onDestroy();
    }

    /** Home pressed: always the same starting point, the first tile. */
    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        lastFocus = 0;
        helperShown = is("helper", "hidden", "shown");
        if (grid.getChildCount() > 0) buildDock();
    }

    /** This is the home screen: Back has nowhere to go. */
    @Override public void onBackPressed() { }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) {
            if (e.getKeyCode() == KeyEvent.KEYCODE_DPAD_UP) {
                if (upPresses == 0 || e.getEventTime() - firstUp > HELPER_WINDOW_MS) { upPresses = 0; firstUp = e.getEventTime(); }
                if (++upPresses >= HELPER_PRESSES && !helperShown) { helperShown = true; buildDock(); }
            } else upPresses = 0;
        }
        return super.dispatchKeyEvent(e);
    }

    private void showOnline() {
        if (wifi == null) return;
        NetworkCapabilities c = net.getNetworkCapabilities(net.getActiveNetwork());
        boolean online = c != null && c.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
        wifi.setText(getString(online ? R.string.online : R.string.offline));
        wifi.setBackground(chipBackground(online ? 0x26FFFFFF : 0xFFC62828));
    }

    private boolean usable(String pkg) {
        try { return pm.getApplicationInfo(pkg, 0).enabled; } catch (PackageManager.NameNotFoundException e) { return false; }
    }

    private Drawable banner(String pkg) {
        Intent q = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER).setPackage(pkg);
        List<ResolveInfo> r = pm.queryIntentActivities(q, 0);
        if (!r.isEmpty()) { Drawable d = r.get(0).activityInfo.loadBanner(pm); if (d != null) return d; }
        try { Drawable d = pm.getApplicationInfo(pkg, 0).loadBanner(pm); if (d != null) return d; } catch (Exception ignored) { }
        return null;
    }

    private long updated(String pkg) {
        try { return pm.getPackageInfo(pkg, 0).lastUpdateTime; } catch (PackageManager.NameNotFoundException e) { return 0; }
    }

    private CharSequence label(String pkg) {
        try { ApplicationInfo ai = pm.getApplicationInfo(pkg, 0); return ai.loadLabel(pm); } catch (Exception e) { return pkg; }
    }

    private void launch(String pkg) {
        Intent i = pm.getLeanbackLaunchIntentForPackage(pkg);
        if (i == null) i = pm.getLaunchIntentForPackage(pkg);
        if (i == null) return;
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(i);
    }

    private void buildDock() {
        // Removing the old views moves focus around; don't let that overwrite where the user was.
        final int want = lastFocus;
        rebuilding = true;
        grid.removeAllViews();
        chips.removeAllViews();
        focusables.clear();
        List<String> apps = new ArrayList<>();
        List<String> hide = Arrays.asList(cfg("hide", "").split(","));
        for (String pkg : cfg("dock", "").split(",")) if (!pkg.isEmpty() && usable(pkg)) apps.add(pkg);
        if (is("auto", "on", "on")) {
            Intent all = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
            for (ResolveInfo ri : pm.queryIntentActivities(all, 0)) {
                String pkg = ri.activityInfo.packageName;
                boolean system = (ri.activityInfo.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
                if (!system && !pkg.equals(getPackageName()) && !apps.contains(pkg) && !hide.contains(pkg)) apps.add(pkg);
            }
        }
        int n = apps.size();
        int cols = n <= 3 ? Math.max(n, 1) : n == 4 ? 2 : n <= 6 ? 3 : 4;
        int rows = (n + cols - 1) / cols;
        // Space left between the clock and the buttons, in dp; a row is a 16:9 tile plus its name and gaps.
        float w = getResources().getDisplayMetrics().widthPixels / getResources().getDisplayMetrics().density;
        float byWidth = (w - 140) / cols - 24, byHeight = (rows > 1 ? 106 : 160) * 16f / 9;
        int tw = Ui.dp(this, Math.min(byWidth, byHeight)), th = tw * 9 / 16;
        LinearLayout row = null;
        for (int k = 0; k < n; k++) {
            if (k % cols == 0) {
                row = new LinearLayout(this);
                row.setClipChildren(false);
                row.setClipToPadding(false);
                row.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 4));
                grid.addView(row, new LinearLayout.LayoutParams(-2, -2));
            }
            row.addView(tile(apps.get(k), tw, th));
        }
        scroll.getLayoutParams().height = rows > 2 ? 2 * (th + Ui.dp(this, 50)) + Ui.dp(this, 40) : -2;
        scroll.setClipChildren(rows > 2);
        scroll.setClipToPadding(false);
        if (helperShown && usable(STORE)) chips.addView(chip(label(STORE), () -> launch(STORE)));
        if (helperShown) chips.addView(chip(getString(R.string.settings), () -> open(Settings.ACTION_SETTINGS)));
        wifi = null;
        if (is("wifi", "on", "on")) {
            chips.addView(wifi = chip("", () -> open(Settings.ACTION_WIFI_SETTINGS)));
            showOnline();
        }
        rebuilding = false;
        lastFocus = want;
        if (!focusables.isEmpty()) focusables.get(Math.min(want, focusables.size() - 1)).requestFocus();
    }

    private void open(String action) {
        try { startActivity(new Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
        catch (android.content.ActivityNotFoundException e) { startActivity(new Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
    }

    private View tile(final String pkg, final int w, final int h) {
        final int radius = Ui.dp(this, 12);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setClipChildren(false);
        box.setFocusable(true);
        box.setFocusableInTouchMode(true); // keep a tile selected even after a touch event (phone remote, ADB)
        box.setClickable(true);

        final ImageView card = new ImageView(this);
        GradientDrawable plate = new GradientDrawable();
        plate.setCornerRadius(radius);
        plate.setColor(0xFFF2F2F4); // opaque: some banners are transparent logos
        card.setBackground(plate);
        Drawable d = banner(pkg);
        if (d != null) {
            card.setScaleType(ImageView.ScaleType.FIT_XY);
            card.setImageBitmap(Logo.tile(pkg + updated(pkg), d, w, h));
        } else {
            card.setScaleType(ImageView.ScaleType.FIT_CENTER);
            int p = Ui.dp(this, 16);
            card.setPadding(p, p, p, p);
            try { card.setImageDrawable(pm.getApplicationIcon(pkg)); } catch (Exception ignored) { }
        }
        card.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), radius); }
        });
        card.setClipToOutline(true);
        // A thick yellow ring (visible on white and dark tiles) marks the selected tile; size alone is easy to miss from the couch.
        final GradientDrawable ring = new GradientDrawable();
        ring.setCornerRadius(radius);
        ring.setStroke(Ui.dp(this, 5), 0xFFFFC107);
        box.addView(card, new LinearLayout.LayoutParams(w, h));

        final boolean always = is("labels", "always", "always");
        final TextView name = Ui.text(this, always ? 18 : 13, Ui.MEDIUM, 0xFFFFFFFF);
        name.setText(label(pkg));
        name.setGravity(Gravity.CENTER);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        name.setAlpha(always ? 1f : 0f);
        name.setMaxWidth(w + Ui.dp(this, 14));
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(-2, -2);
        nlp.topMargin = Ui.dp(this, 10);
        box.addView(name, nlp);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.leftMargin = lp.rightMargin = Ui.dp(this, 12);
        box.setLayoutParams(lp);

        final int idx = focusables.size();
        focusables.add(box);
        final float lift = Ui.dp(this, 18);
        box.setOnFocusChangeListener((v, has) -> {
            card.setForeground(has ? ring : null);
            card.animate().scaleX(has ? 1.1f : 1f).scaleY(has ? 1.1f : 1f)
                    .translationZ(has ? lift : 0f).translationY(has ? -Ui.dp(this, 4) : 0f).setDuration(160).start();
            name.animate().alpha(has || always ? 1f : 0f).translationY(has ? Ui.dp(this, 4) : 0f).setDuration(160).start();
            if (has && !rebuilding) lastFocus = idx;
        });
        box.setOnClickListener(v -> launch(pkg));
        return box;
    }

    private StateListDrawable chipBackground(int idle) {
        StateListDrawable bg = new StateListDrawable();
        GradientDrawable on = new GradientDrawable(); on.setCornerRadius(Ui.dp(this, 26)); on.setColor(0xF2FFFFFF);
        GradientDrawable off = new GradientDrawable(); off.setCornerRadius(Ui.dp(this, 26)); off.setColor(idle);
        bg.addState(new int[]{android.R.attr.state_focused}, on);
        bg.addState(new int[]{}, off);
        return bg;
    }

    private TextView chip(CharSequence text, final Runnable action) {
        TextView t = Ui.text(this, 18, Ui.MEDIUM, 0xFFFFFFFF);
        t.setShadowLayer(0, 0, 0, 0);
        t.setText(text);
        t.setGravity(Gravity.CENTER);
        int ph = Ui.dp(this, 22), pv = Ui.dp(this, 9);
        t.setPadding(ph, pv, ph, pv);
        t.setBackground(chipBackground(0x26FFFFFF));
        t.setTextColor(new ColorStateList(new int[][]{{android.R.attr.state_focused}, {}}, new int[]{0xFF111111, 0xFFFFFFFF}));
        t.setFocusable(true);
        t.setFocusableInTouchMode(true);
        t.setClickable(true);
        final int idx = focusables.size();
        focusables.add(t);
        t.setOnFocusChangeListener((v, has) -> {
            v.animate().scaleX(has ? 1.08f : 1f).scaleY(has ? 1.08f : 1f).setDuration(140).start();
            if (has && !rebuilding) lastFocus = idx;
        });
        t.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.leftMargin = lp.rightMargin = Ui.dp(this, 8);
        t.setLayoutParams(lp);
        return t;
    }
}
