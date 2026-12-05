package com.reelblocker.app;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.TextView;

import java.util.ArrayDeque;

/**
 * Instagram: whenever the Reels player is on screen, press Back (Stories and DMs untouched).
 * YouTube: count every new Short that appears and show "🧠 N" in the top-right corner.
 *
 * Listens to all apps (not just Instagram/YouTube) so the badge hides the instant you leave YouTube.
 */
public class BlockerService extends AccessibilityService {

    private static final String IG = "com.instagram.android";
    private static final String YT = "com.google.android.youtube";

    // Instagram's Reels player. (Instagram calls STORIES "reel_viewer", so never match plain "reel".)
    private static final String[] IG_REELS_IDS = {
            "clips_viewer", "clips_video_container", "clips_swipe_refresh", "clips_tab_container"
    };
    // YouTube's Shorts player pages.
    private static final String[] YT_SHORTS_IDS = {
            "reel_player_page_container", "reel_recycler", "reel_watch_player", "reel_progress_bar",
            "shorts_container"
    };
    private static final String[] YT_PAGE_IDS = {
            "reel_player_page_container", "reel_watch_player", "shorts_container"
    };

    private static final String[] PANEL_IDS = {
            "engagement_panel", "comments_entry_point_teaser_container", "comment_composer"
    };

    private static final long BACK_COOLDOWN_MS = 700;
    private static final long SCAN_THROTTLE_MS = 300;
    private static final int MAX_NODES = 800;

    private long lastBack = 0;
    private long lastIgScan = 0;
    private long lastYtScan = 0;
    private String lastShortSig = "";
    private int lastIndex = -1;
    private boolean indexMode = false;
    private long lastCountAt = 0;
    private String foreground = "";

    private WindowManager wm;
    private TextView badge;
    private boolean badgeShown = false;

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        createBadge();
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null || event.getPackageName() == null) return;
        String pkg = event.getPackageName().toString();
        int type = event.getEventType();

        if (Prefs.detective(this)) Detective.event(this, pkg, event);

        // Track which app is in front. Any other full-screen app (home screen, recents, another app)
        // hides the badge immediately. Keyboards and the notification shade don't count.
        if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && !isOverlayPackage(pkg, event)) {
            foreground = pkg;
            if (!YT.equals(pkg)) {
                hideBadge();
                lastIndex = -1;
            }
        }

        if (IG.equals(pkg)) {
            handleInstagram(type);
        } else if (YT.equals(pkg)) {
            if (YT.equals(foreground) || foreground.isEmpty()) {
                foreground = YT;
                if (Prefs.showCounter(this)) showBadge(); else hideBadge();
            }
            handleYouTube(event, type);
        }
    }

    private boolean isOverlayPackage(String pkg, AccessibilityEvent event) {
        if (pkg.equals("com.android.systemui") || pkg.equals(getPackageName())) return true;
        CharSequence cls = event.getClassName();
        if (cls != null) {
            String c = cls.toString();
            // Toasts, popups, dialogs and keyboards sit on top of the app; they don't replace it.
            if (c.contains("Toast") || c.contains("PopupWindow") || c.contains("InputMethod")
                    || c.contains("SoftInputWindow")) return true;
        }
        return pkg.contains("inputmethod") || pkg.contains("keyboard") || pkg.contains(".ime");
    }

    // ---------- Instagram ----------

    private void handleInstagram(int type) {
        if (!Prefs.blockReels(this)) return;
        long now = SystemClock.uptimeMillis();
        if (type != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && now - lastIgScan < SCAN_THROTTLE_MS) return;
        lastIgScan = now;

        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null || !IG.contentEquals(safe(root.getPackageName()))) return;
        if (Prefs.detective(this)) Detective.snapshot(this, "IG", root);

        if (instagramReelsOnScreen(root) && now - lastBack > BACK_COOLDOWN_MS) {
            lastBack = now;
            performGlobalAction(GLOBAL_ACTION_BACK);
            Prefs.addBlocked(this);
            if (Prefs.detective(this)) Detective.note(this, "IG: Reels blocked");
        }
    }

    /**
     * Two ways to spot Reels:
     * 1. A Reels-player view id (clips_viewer...).
     * 2. The bottom "Reels" tab is the selected one.
     */
    private boolean instagramReelsOnScreen(AccessibilityNodeInfo root) {
        if (findVisible(root, IG_REELS_IDS, false) != null) return true;
        ArrayDeque<AccessibilityNodeInfo> q = new ArrayDeque<>();
        q.add(root);
        int seen = 0;
        while (!q.isEmpty() && seen < MAX_NODES) {
            AccessibilityNodeInfo n = q.poll();
            seen++;
            if (n == null) continue;
            CharSequence d = n.getContentDescription();
            String id = n.getViewIdResourceName();
            boolean reelsTab = (d != null && d.toString().trim().equalsIgnoreCase("reels"))
                    || (id != null && (id.endsWith("/clips_tab") || id.endsWith("/reels_tab")));
            if (reelsTab && n.isSelected() && n.isVisibleToUser()) return true;
            for (int i = 0; i < n.getChildCount(); i++) {
                AccessibilityNodeInfo c = n.getChild(i);
                if (c != null) q.add(c);
            }
        }
        return false;
    }

    // ---------- YouTube ----------

    private void handleYouTube(AccessibilityEvent event, int type) {
        long now = SystemClock.uptimeMillis();

        // Method 1 (most accurate): the Shorts pager reports which item number is on screen.
        // When it settles on a new number, that's a new Short.
        if (type == AccessibilityEvent.TYPE_VIEW_SCROLLED) {
            AccessibilityNodeInfo src = event.getSource();
            String id = src != null ? src.getViewIdResourceName() : null;
            int from = event.getFromIndex(), to = event.getToIndex();
            if (Prefs.detective(this)) {
                Detective.note(this, "YT scroll id=" + id + " from=" + from + " to=" + to
                        + " count=" + event.getItemCount() + " class=" + event.getClassName());
            }
            if (id != null && id.contains("reel") && from >= 0 && from == to) {
                indexMode = true;
                if (from != lastIndex) {
                    if (lastIndex != -1 || !justCounted(now)) countShort(now);
                    lastIndex = from;
                }
                updateBadge();
                return;
            }
        }

        if (type != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && now - lastYtScan < SCAN_THROTTLE_MS) return;
        lastYtScan = now;

        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null || !YT.contentEquals(safe(root.getPackageName()))) return;
        if (findVisible(root, YT_SHORTS_IDS, false) == null) {
            lastIndex = -1;
            updateBadge();
            return;
        }
        if (Prefs.detective(this)) Detective.snapshot(this, "YT-Shorts", root);

        // Comments / description sheet open: its text would look like a "new Short", so don't count.
        if (findVisible(root, PANEL_IDS, false) != null) {
            updateBadge();
            return;
        }

        // Method 2 (backup): fingerprint the Short covering the middle of the screen by its text
        // and descriptions (channel, caption, sound). A new fingerprint = a new Short.
        AccessibilityNodeInfo page = findVisible(root, YT_PAGE_IDS, true);
        String sig = page != null ? fingerprint(page) : "";
        if (sig.isEmpty()) sig = fingerprint(root);
        if (sig.length() > 0 && !sig.equals(lastShortSig)) {
            lastShortSig = sig;
            // If the pager already counted this swipe, don't count it twice.
            if (!indexMode || !justCounted(now)) countShort(now);
        }
        updateBadge();
    }

    private boolean justCounted(long now) {
        return now - lastCountAt < 1500;
    }

    private void countShort(long now) {
        // Daily limit reached and "Stop Shorts at limit" is on: leave Shorts instead of counting.
        if (Prefs.stopAtLimit(this) && Prefs.shortsToday(this) >= Prefs.limit(this)) {
            if (now - lastBack > BACK_COOLDOWN_MS) {
                lastBack = now;
                performGlobalAction(GLOBAL_ACTION_BACK);
            }
            return;
        }
        lastCountAt = now;
        Prefs.addShort(this);
        if (Prefs.detective(this)) Detective.note(this, "YT: counted Short #" + Prefs.shortsToday(this));
    }

    /** Text of the Short, without numbers that change while you watch (likes, views, timers). */
    private String fingerprint(AccessibilityNodeInfo top) {
        StringBuilder sb = new StringBuilder();
        ArrayDeque<AccessibilityNodeInfo> q = new ArrayDeque<>();
        q.add(top);
        int seen = 0, parts = 0;
        while (!q.isEmpty() && seen < MAX_NODES && parts < 12) {
            AccessibilityNodeInfo n = q.poll();
            seen++;
            if (n == null || !n.isVisibleToUser()) continue;
            CharSequence t = n.getText();
            if (t == null) t = n.getContentDescription();
            if (t != null) {
                String s = t.toString().replaceAll("[0-9.,:KMBkmb%]+", "").trim();
                // Skip short UI words ("Like", "Share", "Subscribe"...) that are on every Short.
                if (s.length() >= 4 && !isCommonLabel(s)) {
                    sb.append(s).append('|');
                    parts++;
                }
            }
            for (int i = 0; i < n.getChildCount(); i++) {
                AccessibilityNodeInfo c = n.getChild(i);
                if (c != null) q.add(c);
            }
        }
        return sb.toString();
    }

    private static boolean isCommonLabel(String s) {
        String l = s.toLowerCase();
        return l.equals("like") || l.equals("dislike") || l.equals("share") || l.equals("remix")
                || l.equals("subscribe") || l.equals("subscribed") || l.equals("comments")
                || l.equals("shorts") || l.equals("home") || l.equals("library") || l.equals("you")
                || l.equals("subscriptions") || l.equals("search") || l.equals("join")
                || l.equals("view products") || l.equals("sponsored");
    }

    // ---------- Tree search ----------

    /**
     * Finds the first visible node whose view id contains any key.
     * If mustCoverCenter, the node must also cover the middle of the screen (the Short you're on now,
     * not the next one YouTube preloads).
     */
    private AccessibilityNodeInfo findVisible(AccessibilityNodeInfo root, String[] keys, boolean mustCoverCenter) {
        DisplayMetrics dm = getResources().getDisplayMetrics();
        int cx = dm.widthPixels / 2, cy = dm.heightPixels / 2;
        Rect r = new Rect();
        ArrayDeque<AccessibilityNodeInfo> q = new ArrayDeque<>();
        q.add(root);
        int seen = 0;
        while (!q.isEmpty() && seen < MAX_NODES) {
            AccessibilityNodeInfo n = q.poll();
            seen++;
            if (n == null) continue;
            String id = n.getViewIdResourceName();
            if (id != null && n.isVisibleToUser()) {
                for (String k : keys) {
                    if (id.contains(k)) {
                        if (!mustCoverCenter) return n;
                        n.getBoundsInScreen(r);
                        if (r.contains(cx, cy)) return n;
                    }
                }
            }
            for (int i = 0; i < n.getChildCount(); i++) {
                AccessibilityNodeInfo c = n.getChild(i);
                if (c != null) q.add(c);
            }
        }
        return null;
    }

    private static CharSequence safe(CharSequence s) {
        return s == null ? "" : s;
    }

    // ---------- 🧠 corner badge ----------

    private void createBadge() {
        badge = new TextView(this);
        badge.setTextColor(Color.WHITE);
        badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        badge.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        badge.setPadding(dp(10), dp(5), dp(12), dp(5));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xE60B0C10);
        bg.setStroke(dp(1), 0xFFA3E635);
        bg.setCornerRadius(dp(18));
        badge.setBackground(bg);
    }

    private void showBadge() {
        if (badgeShown || wm == null || badge == null) return;
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.END;
        lp.x = dp(12);
        lp.y = dp(90);
        try {
            updateBadge();
            wm.addView(badge, lp);
            badgeShown = true;
        } catch (Exception ignored) { }
    }

    private void hideBadge() {
        if (!badgeShown || wm == null) return;
        try { wm.removeViewImmediate(badge); } catch (Exception ignored) { }
        badgeShown = false;
    }

    private void updateBadge() {
        if (badge == null) return;
        int n = Prefs.shortsToday(this);
        badge.setText("🧠 " + n);
        boolean over = n >= Prefs.limit(this);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(over ? 0xE63A1F24 : 0xE60B0C10);
        bg.setStroke(dp(1), over ? 0xFFF87171 : 0xFFA3E635);
        bg.setCornerRadius(dp(18));
        badge.setBackground(bg);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    @Override
    public void onInterrupt() { }

    @Override
    public void onDestroy() {
        hideBadge();
        super.onDestroy();
    }
}
