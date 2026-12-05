package com.reelblocker.app;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

/** Single modern screen, built in code (no extra libraries, keeps the APK tiny). */
public class MainActivity extends Activity {

    private static final int BG = 0xFFF4F5FA;
    private static final int CARD = 0xFFFFFFFF;
    private static final int INK = 0xFF15161E;
    private static final int MUTED = 0xFF7A7D8C;
    private static final int ACCENT = 0xFF5B5BD6;
    private static final int GREEN = 0xFF1F9D55;
    private static final int RED = 0xFFD64545;
    private static final int ROT = 0xFF7CB342;

    private TextView statusPill, statusHint, shortsNum, blockedNum, totalNum;
    private View setupCard;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(18), dp(28), dp(18), dp(28));

        // Header
        LinearLayout header = row();
        TextView title = text("Reel Blocker", 26, INK, true);
        header.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));
        statusPill = text("", 13, Color.WHITE, true);
        statusPill.setPadding(dp(12), dp(6), dp(12), dp(6));
        header.addView(statusPill);
        col.addView(header);

        TextView sub = text("Less scrolling, more living.", 14, MUTED, false);
        sub.setPadding(0, dp(2), 0, dp(18));
        col.addView(sub);

        // Setup card (shown only when the service is off)
        LinearLayout setup = card();
        setup.addView(text("Turn it on", 17, INK, true));
        statusHint = text("Reel Blocker needs Accessibility access to see Instagram and YouTube screens. Nothing leaves your phone.", 14, MUTED, false);
        statusHint.setPadding(0, dp(6), 0, dp(14));
        setup.addView(statusHint);
        setup.addView(button("Open Accessibility settings", ACCENT, Color.WHITE,
                v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))));
        View gap = new View(this);
        setup.addView(gap, new LinearLayout.LayoutParams(1, dp(8)));
        setup.addView(button("Switch greyed out? Open App info", 0xFFEDEDFB, ACCENT, v ->
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + getPackageName())))));
        TextView tip = text("On Android 13+: App info → ⋮ (top right) → Allow restricted settings.", 12, MUTED, false);
        tip.setPadding(0, dp(10), 0, 0);
        setup.addView(tip);
        setupCard = setup;
        col.addView(setup);
        space(col, 14);

        // Big brain-rot stat
        LinearLayout stat = card();
        stat.setGravity(Gravity.CENTER_HORIZONTAL);
        stat.addView(text("Shorts scrolled today", 14, MUTED, false));
        LinearLayout big = row();
        big.setGravity(Gravity.CENTER);
        big.addView(text("🧠", 40, INK, false));
        shortsNum = text("0", 52, INK, true);
        shortsNum.setPadding(dp(10), 0, 0, 0);
        big.addView(shortsNum);
        stat.addView(big);
        col.addView(stat);
        space(col, 14);

        // Two small stats
        LinearLayout pair = row();
        LinearLayout a = card();
        a.addView(text("Reels blocked", 13, MUTED, false));
        blockedNum = text("0", 26, INK, true);
        a.addView(blockedNum);
        LinearLayout b = card();
        b.addView(text("Shorts all-time", 13, MUTED, false));
        totalNum = text("0", 26, INK, true);
        b.addView(totalNum);
        LinearLayout.LayoutParams lpA = new LinearLayout.LayoutParams(0, -2, 1f);
        lpA.rightMargin = dp(7);
        LinearLayout.LayoutParams lpB = new LinearLayout.LayoutParams(0, -2, 1f);
        lpB.leftMargin = dp(7);
        pair.addView(a, lpA);
        pair.addView(b, lpB);
        col.addView(pair);
        space(col, 14);

        // Settings
        LinearLayout settings = card();
        settings.addView(toggle("Block Instagram Reels", "Stories and DMs still work",
                Prefs.blockReels(this), on -> Prefs.setBlockReels(this, on)));
        View div = new View(this);
        div.setBackgroundColor(0xFFEEEFF4);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1, dp(1));
        dlp.topMargin = dp(12);
        dlp.bottomMargin = dp(12);
        settings.addView(div, dlp);
        settings.addView(toggle("🧠 counter on YouTube", "Live count in the top-right corner",
                Prefs.showCounter(this), on -> Prefs.setShowCounter(this, on)));
        col.addView(settings);
        space(col, 14);

        col.addView(button("Reset today's count", 0xFFE9EAF0, INK, v -> { Prefs.resetToday(this); refresh(); }));

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(BG);
        sv.setFillViewport(true);
        sv.addView(col);
        setContentView(sv);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        boolean on = serviceEnabled();
        statusPill.setText(on ? "● Active" : "● Off");
        statusPill.setBackground(round(on ? GREEN : RED, 50));
        setupCard.setVisibility(on ? View.GONE : View.VISIBLE);
        int shorts = Prefs.shortsToday(this);
        shortsNum.setText(String.valueOf(shorts));
        shortsNum.setTextColor(shorts >= 30 ? ROT : INK);
        blockedNum.setText(String.valueOf(Prefs.blockedToday(this)));
        totalNum.setText(String.valueOf(Prefs.shortsAllTime(this)));
    }

    private boolean serviceEnabled() {
        String enabled = Settings.Secure.getString(getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (enabled == null) return false;
        ComponentName me = new ComponentName(this, BlockerService.class);
        TextUtils.SimpleStringSplitter s = new TextUtils.SimpleStringSplitter(':');
        s.setString(enabled);
        while (s.hasNext()) {
            if (me.equals(ComponentName.unflattenFromString(s.next()))) return true;
        }
        return false;
    }

    // ---------- small UI helpers ----------

    interface OnToggle { void set(boolean on); }

    private View toggle(String label, String hint, boolean checked, OnToggle cb) {
        LinearLayout r = row();
        r.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.addView(text(label, 16, INK, true));
        texts.addView(text(hint, 13, MUTED, false));
        r.addView(texts, new LinearLayout.LayoutParams(0, -2, 1f));
        Switch sw = new Switch(this);
        sw.setChecked(checked);
        sw.setThumbTintList(new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}}, new int[]{ACCENT, 0xFFFFFFFF}));
        sw.setTrackTintList(new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}}, new int[]{0x885B5BD6, 0xFFC9CBD6}));
        sw.setOnCheckedChangeListener((b, on) -> cb.set(on));
        r.addView(sw);
        r.setOnClickListener(v -> sw.toggle());
        return r;
    }

    private TextView button(String label, int bg, int fg, View.OnClickListener l) {
        TextView t = text(label, 15, fg, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(16), dp(14), dp(16), dp(14));
        t.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22000000), round(bg, 14), null));
        t.setClickable(true);
        t.setOnClickListener(l);
        return t;
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(18), dp(16), dp(18), dp(16));
        c.setBackground(round(CARD, 20));
        c.setElevation(dp(1));
        return c;
    }

    private LinearLayout row() {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        return r;
    }

    private void space(LinearLayout parent, int h) {
        parent.addView(new View(this), new LinearLayout.LayoutParams(1, dp(h)));
    }

    private GradientDrawable round(int color, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    private TextView text(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
