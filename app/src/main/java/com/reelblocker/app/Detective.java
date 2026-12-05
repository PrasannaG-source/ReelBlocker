package com.reelblocker.app;

import android.content.Context;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;

/**
 * Detective mode: records which screen pieces (view ids, tab names) Instagram and YouTube show on
 * this phone, so detection can be tuned to the exact app versions. Saved to a local file only;
 * the user shares it by hand.
 */
public final class Detective {
    private static final int MAX_LINES = 500;
    private static final LinkedHashSet<String> lines = new LinkedHashSet<>();
    private static final Map<String, Integer> eventsPerApp = new LinkedHashMap<>();
    private static long lastSnap = 0, lastSave = 0;

    private Detective() { }

    public static synchronized void event(Context c, String pkg, AccessibilityEvent e) {
        // Only Instagram/YouTube are named; everything else is just "other apps" (privacy).
        String key = (pkg.contains("instagram") || pkg.contains("youtube")) ? pkg : "other apps";
        Integer n = eventsPerApp.get(key);
        eventsPerApp.put(key, n == null ? 1 : n + 1);
        if (pkg.contains("instagram") || pkg.contains("youtube")) {
            add("EVENT " + pkg + " " + AccessibilityEvent.eventTypeToString(e.getEventType())
                    + " class=" + e.getClassName());
        }
        save(c, false);
    }

    public static synchronized void note(Context c, String s) {
        add(s);
        save(c, false);
    }

    /** Lists the view ids and short labels on the current screen (at most once per second). */
    public static synchronized void snapshot(Context c, String tag, AccessibilityNodeInfo root) {
        long now = SystemClock.uptimeMillis();
        if (now - lastSnap < 1000) return;
        lastSnap = now;
        ArrayDeque<AccessibilityNodeInfo> q = new ArrayDeque<>();
        q.add(root);
        int seen = 0;
        while (!q.isEmpty() && seen < 800) {
            AccessibilityNodeInfo n = q.poll();
            seen++;
            if (n == null) continue;
            if (n.isVisibleToUser()) {
                String id = n.getViewIdResourceName();
                if (id != null) {
                    int slash = id.indexOf('/');
                    add(tag + " id " + (slash >= 0 ? id.substring(slash + 1) : id)
                            + (n.isSelected() ? " [selected]" : ""));
                }
                CharSequence d = n.getContentDescription();
                if (d != null && d.length() > 0 && d.length() <= 30) {
                    add(tag + " label \"" + d + "\"" + (n.isSelected() ? " [selected]" : ""));
                }
            }
            for (int i = 0; i < n.getChildCount(); i++) {
                AccessibilityNodeInfo ch = n.getChild(i);
                if (ch != null) q.add(ch);
            }
        }
        save(c, false);
    }

    private static void add(String s) {
        if (lines.size() < MAX_LINES) lines.add(s);
    }

    private static void save(Context c, boolean force) {
        long now = SystemClock.uptimeMillis();
        if (!force && now - lastSave < 2000) return;
        lastSave = now;
        StringBuilder sb = new StringBuilder("Unscroll detective report\n");
        sb.append("Events per app: ").append(eventsPerApp).append('\n');
        for (String l : lines) sb.append(l).append('\n');
        try (FileOutputStream out = new FileOutputStream(file(c))) {
            out.write(sb.toString().getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) { }
    }

    public static File file(Context c) {
        return new File(c.getFilesDir(), "detective.txt");
    }

    public static synchronized void clear(Context c) {
        lines.clear();
        eventsPerApp.clear();
        //noinspection ResultOfMethodCallIgnored
        file(c).delete();
    }
}
