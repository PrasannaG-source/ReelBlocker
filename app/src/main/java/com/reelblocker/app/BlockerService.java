package com.reelblocker.app;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.TextView;

/**
 * Instagram: whenever the Reels viewer is on screen, press Back.
 *   Stories ("reel_viewer" inside Instagram) and DMs are left alone.
 * YouTube: counts each Short you swipe to and shows the count in the top-right corner.
 */
public class BlockerService extends AccessibilityService {

    private static final String IG = "com.instagram.android";
    private static final String YT = "com.google.android.youtube";

    // Instagram's Reels player. (Careful: Instagram calls STORIES "reel_viewer", so never match plain "reel".)
    private static final String[] IG_REELS_IDS = {
            "clips_viewer", "clips_video_container", "clips_swipe_refresh", "clips_tab_container"
    };
    // YouTube's Shorts player.
    private static final String[] YT_SHORTS_IDS = {
            "reel_player_page_container", "reel_recycler", "reel_watch_player", "reel_progress_bar",
            "shorts_container"
    };

    private static final long BACK_COOLDOWN_MS = 700;
    private static final long SCROLL_DEBOUNCE_MS = 900;
    private static final long SCAN_THROTTLE_MS = 250;
    private static final int MAX_NODES = 600;

    private long lastBack = 0;
    private long lastScan = 0;
    private long lastCount = 0;
    private boolean inShorts = false;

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

        if (IG.equals(pkg)) {
            hideBadge();
            inShorts = false;
            if (!Prefs.blockReels(this)) return;
            if (!throttled(type)) return;
            AccessibilityNodeInfo root = getRootInActiveWindow();
            if (root != null && IG.contentEquals(safe(root.getPackageName()))
                    && containsAnyId(root, IG_REELS_IDS)) {
                long now = SystemClock.uptimeMillis();
                if (now - lastBack > BACK_COOLDOWN_MS) {
                    lastBack = now;
                    performGlobalAction(GLOBAL_ACTION_BACK);
                    Prefs.addBlocked(this);
                }
            }
        } else if (YT.equals(pkg)) {
            if (Prefs.showCounter(this)) showBadge(); else hideBadge();
            handleYouTube(event, type);
        }
    }

    private void handleYouTube(AccessibilityEvent event, int type) {
        long now = SystemClock.uptimeMillis();

        if (type == AccessibilityEvent.TYPE_VIEW_SCROLLED) {
            if (!inShorts) inShorts = shortsOnScreen();
            if (inShorts && isShortsSource(event) && now - lastCount > SCROLL_DEBOUNCE_MS) {
                lastCount = now;
                Prefs.addShort(this);
                updateBadge();
            }
            return;
        }

        if (!throttled(type)) return;
        boolean nowInShorts = shortsOnScreen();
        if (nowInShorts && !inShorts && now - lastCount > SCROLL_DEBOUNCE_MS) {
            // Just opened a Short: that's one watched.
            lastCount = now;
            Prefs.addShort(this);
        }
        inShorts = nowInShorts;
        updateBadge();
    }

    private boolean isShortsSource(AccessibilityEvent event) {
        AccessibilityNodeInfo src = event.getSource();
        if (src == null) return true; // no info; trust that we're in Shorts
        String id = src.getViewIdResourceName();
        if (id == null) return true;
        // Ignore scrolling inside comments/description sheets.
        if (id.contains("comment") || id.contains("engagement_panel")) return false;
        return true;
    }

    private boolean shortsOnScreen() {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        return root != null && YT.contentEquals(safe(root.getPackageName()))
                && containsAnyId(root, YT_SHORTS_IDS);
    }

    /** Only rescan on window changes, and at most every SCAN_THROTTLE_MS for content changes. */
    private boolean throttled(int type) {
        long now = SystemClock.uptimeMillis();
        if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            lastScan = now;
            return true;
        }
        if (now - lastScan < SCAN_THROTTLE_MS) return false;
        lastScan = now;
        return true;
    }

    private boolean containsAnyId(AccessibilityNodeInfo root, String[] keys) {
        java.util.ArrayDeque<AccessibilityNodeInfo> q = new java.util.ArrayDeque<>();
        q.add(root);
        int seen = 0;
        while (!q.isEmpty() && seen < MAX_NODES) {
            AccessibilityNodeInfo n = q.poll();
            seen++;
            if (n == null) continue;
            String id = n.getViewIdResourceName();
            if (id != null && n.isVisibleToUser()) {
                for (String k : keys) {
                    if (id.contains(k)) return true;
                }
            }
            for (int i = 0; i < n.getChildCount(); i++) {
                AccessibilityNodeInfo c = n.getChild(i);
                if (c != null) q.add(c);
            }
        }
        return false;
    }

    private static CharSequence safe(CharSequence s) {
        return s == null ? "" : s;
    }

    // ---------- Corner counter ----------

    private void createBadge() {
        badge = new TextView(this);
        badge.setTextColor(Color.WHITE);
        badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        badge.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        badge.setPadding(dp(10), dp(5), dp(12), dp(5));
        // Sickly "brain rot" green pill.
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xD9263A1E);
        bg.setStroke(dp(1), 0xFF7CB342);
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
        try { wm.removeView(badge); } catch (Exception ignored) { }
        badgeShown = false;
    }

    private void updateBadge() {
        if (badge != null) badge.setText("🧠 " + Prefs.shortsToday(this));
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
