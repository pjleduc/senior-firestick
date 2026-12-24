package tv.seniorstick.home;

import android.content.Context;
import android.graphics.Typeface;
import android.text.format.DateFormat;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextClock;
import android.widget.TextView;

import java.util.Locale;

final class Ui {
    private Ui() {}
    static int dp(Context c, float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }
    static final Typeface LIGHT = Typeface.create("sans-serif-light", Typeface.NORMAL);
    static final Typeface MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    static TextView text(Context c, float sp, Typeface tf, int color) {
        TextView t = new TextView(c);
        t.setTextSize(TypedValue.COMPLEX_UNIT_DIP, sp); // fixed layout: the system text size must not break it
        t.setTypeface(tf);
        t.setTextColor(color);
        t.setShadowLayer(dp(c, 6), 0, dp(c, 1), 0x99000000);
        t.setSingleLine(true);
        return t;
    }

    /** Clock, with the day and date under it. */
    static View clock(Context c, boolean dream) {
        boolean large = ConfigProvider.get(c, "clock", "large").equals("large");
        String hours = ConfigProvider.get(c, "hours", "auto");
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.END);
        String time = hours.equals("24") ? "H:mm" : hours.equals("12") ? "h:mm" : null;
        box.addView(line(c, time != null ? time : "h:mm", time != null ? time : "H:mm", large ? 64 : dream ? 34 : 30), new LinearLayout.LayoutParams(-2, -2));
        if (ConfigProvider.get(c, "date", "on").equals("on")) {
            String day = DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEEdMMMM");
            box.addView(line(c, day, day, large ? 24 : 15), new LinearLayout.LayoutParams(-2, -2));
        }
        return box;
    }

    private static TextClock line(Context c, String h12, String h24, float size) {
        TextClock t = new TextClock(c);
        t.setFormat12Hour(h12);
        t.setFormat24Hour(h24);
        t.setTextSize(TypedValue.COMPLEX_UNIT_DIP, size);
        t.setTypeface(size >= 30 ? LIGHT : MEDIUM);
        t.setTextColor(0xF2FFFFFF);
        t.setIncludeFontPadding(false);
        t.setShadowLayer(dp(c, 8), 0, dp(c, 1), 0x99000000);
        return t;
    }
}
