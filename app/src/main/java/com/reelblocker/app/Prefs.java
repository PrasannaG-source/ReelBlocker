package com.reelblocker.app;

import android.content.Context;
import android.content.SharedPreferences;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/** Settings, daily counts and 7-day history, stored only on the phone. */
public final class Prefs {
    private static final String FILE = "reelblocker";

    private Prefs() { }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    private static String dayKey(Date d) {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(d);
    }

    private static String today() { return dayKey(new Date()); }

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
    public static int blockedAllTime(Context c) { return sp(c).getInt("blocked_total", 0); }

    public static void addShort(Context c) {
        rollDay(c);
        SharedPreferences p = sp(c);
        String h = "h_" + today();
        p.edit().putInt("shorts", p.getInt("shorts", 0) + 1)
                .putInt("shorts_total", p.getInt("shorts_total", 0) + 1)
                .putInt(h, p.getInt(h, 0) + 1).apply();
    }

    public static void addBlocked(Context c) {
        rollDay(c);
        SharedPreferences p = sp(c);
        p.edit().putInt("blocked", p.getInt("blocked", 0) + 1)
                .putInt("blocked_total", p.getInt("blocked_total", 0) + 1).apply();
    }

    public static void resetToday(Context c) {
        sp(c).edit().putString("day", today()).putInt("shorts", 0).putInt("blocked", 0)
                .putInt("h_" + today(), 0).apply();
    }

    /** Shorts per day for the last 7 days, oldest first; index 6 is today. */
    public static int[] lastWeek(Context c) {
        int[] out = new int[7];
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_YEAR, -6);
        for (int i = 0; i < 7; i++) {
            out[i] = sp(c).getInt("h_" + dayKey(cal.getTime()), 0);
            cal.add(Calendar.DAY_OF_YEAR, 1);
        }
        out[6] = shortsToday(c);
        return out;
    }

    public static boolean blockReels(Context c) { return sp(c).getBoolean("block_reels", true); }
    public static void setBlockReels(Context c, boolean v) { sp(c).edit().putBoolean("block_reels", v).apply(); }

    public static boolean showCounter(Context c) { return sp(c).getBoolean("show_counter", true); }
    public static void setShowCounter(Context c, boolean v) { sp(c).edit().putBoolean("show_counter", v).apply(); }

    public static int limit(Context c) { return sp(c).getInt("limit", 20); }
    public static void setLimit(Context c, int v) { sp(c).edit().putInt("limit", v).apply(); }

    public static boolean stopAtLimit(Context c) { return sp(c).getBoolean("stop_at_limit", false); }
    public static void setStopAtLimit(Context c, boolean v) { sp(c).edit().putBoolean("stop_at_limit", v).apply(); }

    public static boolean detective(Context c) { return sp(c).getBoolean("detective", false); }
    public static void setDetective(Context c, boolean v) { sp(c).edit().putBoolean("detective", v).apply(); }
}
