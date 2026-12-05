package com.reelblocker.app;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

/** Unscroll: one dark, minimal screen built in code (no extra libraries, keeps the APK tiny). */
public class MainActivity extends Activity {

    private static final int BG = 0xFF0B0C10;
    private static final int CARD = 0xFF15171E;
    private static final int LINE = 0xFF23262F;
    private static final int INK = 0xFFF2F3F5;
    private static final int MUTED = 0xFF8A8F9C;
    private static final int LIME = 0xFFA3E635;
    private static final int RED = 0xFFF87171;

    private TextView statusPill, shortsNum, shortsMood, blockedNum, totalNum;
    private View setupCard;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(20), dp(32), dp(20), dp(32));

        // Header: logo + name + status
        LinearLayout header = row();
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.ic_logo);
        logo.setBackground(round(CARD, 14));
        header.addView(logo, new LinearLayout.LayoutParams(dp(44), dp(44)));
        TextView title = text("Unscroll", 26, INK, true);
        title.setPadding(dp(12), 0, 0, 0);
        header.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));
        statusPill = text("", 12, BG, true);
        statusPill.setPadding(dp(12), dp(6), dp(12), dp(6));
        header.addView(statusPill);
        col.addView(header);

        TextView sub = text("Take your time back.", 14, MUTED, false);
        sub.setPadding(0, dp(14), 0, dp(22));
        col.addView(sub);

        // Setup card (only while the service is off)
        LinearLayout setup = card();
        setup.addView(text("Turn on Unscroll", 17, INK, true));
        TextView why = text("Unscroll needs Accessibility access to spot Reels and Shorts. It only acts on Instagram and YouTube. Nothing leaves your phone.", 14, MUTED, false);
        why.setPadding(0, dp(6), 0, dp(16));
        setup.addView(why);
        setup.addView(button("Open Accessibility settings", LIME, BG,
                v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))));
        space(setup, 8);
        setup.addView(button("Blocked? Open App info", LINE, INK, v ->
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + getPackageName())))));
        TextView steps = text("1. Accessibility → Downloaded apps → Unscroll → On\n"
                + "2. If you see \"App was denied access\": App info → ⋮ → Allow restricted settings, then try again\n"
                + "3. Realme / Oppo / OnePlus: App info → Battery → Allow background activity", 12, MUTED, false);
        steps.setPadding(0, dp(12), 0, 0);
        steps.setLineSpacing(dp(3), 1f);
        setup.addView(steps);
        setupCard = setup;
        col.addView(setup);
        space(col, 14);

        // Big 🧠 stat
        LinearLayout stat = card();
        stat.setGravity(Gravity.CENTER_HORIZONTAL);
        stat.setPadding(dp(18), dp(24), dp(18), dp(22));
        stat.addView(text("SHORTS TODAY", 12, MUTED, true));
        LinearLayout big = row();
        big.setGravity(Gravity.CENTER);
        big.setPadding(0, dp(6), 0, dp(2));
        big.addView(text("🧠", 42, INK, false));
        shortsNum = text("0", 60, INK, true);
        shortsNum.setPadding(dp(12), 0, 0, 0);
        big.addView(shortsNum);
        stat.addView(big);
        shortsMood = text("", 13, MUTED, false);
        stat.addView(shortsMood);
        col.addView(stat);
        space(col, 14);

        // Two small stats
        LinearLayout pair = row();
        LinearLayout a = card();
        a.addView(text("Reels blocked", 13, MUTED, false));
        blockedNum = text("0", 28, LIME, true);
        a.addView(blockedNum);
        LinearLayout b = card();
        b.addView(text("Shorts all-time", 13, MUTED, false));
        totalNum = text("0", 28, INK, true);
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
        div.setBackgroundColor(LINE);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1, dp(1));
        dlp.topMargin = dp(14);
        dlp.bottomMargin = dp(14);
        settings.addView(div, dlp);
        settings.addView(toggle("🧠 counter on YouTube", "Live count in the top-right corner",
                Prefs.showCounter(this), on -> Prefs.setShowCounter(this, on)));
        col.addView(settings);
        space(col, 14);

        col.addView(button("Reset today's count", CARD, MUTED, v -> { Prefs.resetToday(this); refresh(); }));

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
        statusPill.setText(on ? "ACTIVE" : "OFF");
        statusPill.setTextColor(on ? BG : INK);
        statusPill.setBackground(round(on ? LIME : 0xFF3A1F24, 50));
        if (!on) statusPill.setTextColor(RED);
        setupCard.setVisibility(on ? View.GONE : View.VISIBLE);

        int shorts = Prefs.shortsToday(this);
        shortsNum.setText(String.valueOf(shorts));
        shortsNum.setTextColor(shorts >= 30 ? LIME : INK);
        shortsMood.setText(shorts == 0 ? "Clean brain so far today"
                : shorts < 15 ? "Doing okay"
                : shorts < 30 ? "Careful, the rot is setting in"
                : "Brain rot detected");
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
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.addView(text(label, 16, INK, true));
        texts.addView(text(hint, 13, MUTED, false));
        r.addView(texts, new LinearLayout.LayoutParams(0, -2, 1f));
        Switch sw = new Switch(this);
        sw.setChecked(checked);
        sw.setThumbTintList(new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}}, new int[]{LIME, 0xFF9CA0AB}));
        sw.setTrackTintList(new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}}, new int[]{0x66A3E635, 0xFF2C2F38}));
        sw.setOnCheckedChangeListener((b, on) -> cb.set(on));
        r.addView(sw);
        r.setOnClickListener(v -> sw.toggle());
        return r;
    }

    private TextView button(String label, int bg, int fg, View.OnClickListener l) {
        TextView t = text(label, 15, fg, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(16), dp(15), dp(16), dp(15));
        t.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), round(bg, 16), null));
        t.setClickable(true);
        t.setOnClickListener(l);
        return t;
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(18), dp(16), dp(18), dp(16));
        GradientDrawable g = round(CARD, 22);
        g.setStroke(dp(1), LINE);
        c.setBackground(g);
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
