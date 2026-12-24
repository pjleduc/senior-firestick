package tv.seniorstick.home;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;

import java.util.Map;
import java.util.TreeMap;

/** Home screen settings, set over ADB: content insert --uri content://tv.seniorstick.home.config --bind labels:s:always */
public class ConfigProvider extends ContentProvider {
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("config", Context.MODE_PRIVATE); }
    static String get(Context c, String key, String def) {
        String v = prefs(c).getString(key, "");
        return v.isEmpty() ? def : v;
    }

    @Override public boolean onCreate() { return true; }

    @Override public Uri insert(Uri uri, ContentValues values) {
        SharedPreferences.Editor e = prefs(getContext()).edit();
        for (String k : values.keySet()) e.putString(k, String.valueOf(values.get(k)));
        e.commit();
        return uri;
    }

    @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) {
        MatrixCursor c = new MatrixCursor(new String[]{"key", "value"});
        for (Map.Entry<String, ?> e : new TreeMap<>(prefs(getContext()).getAll()).entrySet()) c.addRow(new Object[]{e.getKey(), e.getValue()});
        return c;
    }

    @Override public int delete(Uri u, String s, String[] a) { prefs(getContext()).edit().clear().commit(); return 1; }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { insert(u, v); return 1; }
    @Override public String getType(Uri u) { return null; }
}
