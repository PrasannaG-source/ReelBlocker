package com.reelblocker.app;

import android.content.Context;
import android.content.SharedPreferences;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Stores settings and daily counts on the phone. Counts reset each day. */
public final class Prefs {
    private static final String FILE = "reelblocker";

    private Prefs() { }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    private static String today() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    private static void rollDay(Context c) {
        SharedPreferences p = sp(c);
        String t = today();
        if (!t.equals(p.getString("day", ""))) {
            p.edit().putString("day", t).putInt("shorts", 0).putInt("blocked", 0).apply();
        }
    }

    public static int shortsToday(Context c) { rollDay(c); return sp(c).getInt("shorts", 0); }
    public static int blockedToday(Context c) { rollDay(c); return sp(c).getInt("blocked", 0); }
    public static int shortsAllTime(Context c) { return sp(c).getInt("shorts_total", 0); }

    public static void addShort(Context c) {
        rollDay(c);
        SharedPreferences p = sp(c);
        p.edit().putInt("shorts", p.getInt("shorts", 0) + 1)
                .putInt("shorts_total", p.getInt("shorts_total", 0) + 1).apply();
    }

    public static void addBlocked(Context c) {
        rollDay(c);
        SharedPreferences p = sp(c);
        p.edit().putInt("blocked", p.getInt("blocked", 0) + 1).apply();
    }

    public static void resetToday(Context c) {
        sp(c).edit().putString("day", today()).putInt("shorts", 0).putInt("blocked", 0).apply();
    }

    public static boolean blockReels(Context c) { return sp(c).getBoolean("block_reels", true); }
    public static void setBlockReels(Context c, boolean v) { sp(c).edit().putBoolean("block_reels", v).apply(); }

    public static boolean showCounter(Context c) { return sp(c).getBoolean("show_counter", true); }
    public static void setShowCounter(Context c, boolean v) { sp(c).edit().putBoolean("show_counter", v).apply(); }
}
