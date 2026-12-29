package com.multirium.mobile.shadowplay;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.multirium.mobile.R;

import org.json.JSONObject;

/**
 * Launcher account gate (Supabase email accounts), Authorization design.
 * Full-screen artwork background, Sign in / Sign up with Email pills,
 * Telegram/VK (coming soon), "I am a Guest" continues straight into the
 * normal game flow with the existing in-game nickname login. Shown once
 * per process before MainActivity. In-game account login is unchanged.
 */
public class LauncherGateActivity extends Activity {
    public static volatile boolean gateShown;

    private static final int WHITE = 0xFFFFFFFF;
    private static final int INK = 0xFF17132B;
    private static final int PURPLE = 0xFFA855F7;
    private static final int PURPLE_DARK = 0xFF7C3AED;
    private static final int DARK_PILL = 0xE62A2438;
    private static final int STROKE = 0xFF8B84AD;
    private static final int MUTED = 0xFFC9C3E6;
    private static final int NOTE = 0xFFB9B3DC;
    private static final int GOLD = 0xFFFFC93C;

    private SharedPreferences prefs;
    private LinearLayout box;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        gateShown = true;
        prefs = getSharedPreferences("sp_launcher_account", MODE_PRIVATE);
        try {
            build();
            if (prefs.getString("email", "").isEmpty()) showAuthOptions(); else showSignedIn();
            refreshSession();
        } catch (Exception e) {
            goGame();
        }
    }

    // ---------- helpers ----------

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    private GradientDrawable pill(int color, int strokeColor, int strokeDp, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        if (strokeDp > 0) g.setStroke(dp(strokeDp), strokeColor);
        return g;
    }

    private GradientDrawable circle(int color, int strokeColor) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(color);
        g.setStroke(dp(1), strokeColor);
        return g;
    }

    private TextView tv(String s, int sp, int c, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(c);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private LinearLayout.LayoutParams lp(int w, int h) { return new LinearLayout.LayoutParams(w, h); }

    private LinearLayout.LayoutParams lpWeight(float weight, int h) {
        return new LinearLayout.LayoutParams(0, h, weight);
    }

    private TextView badge(String s) {
        TextView t = tv(s, 10, 0xFF5B5B6E, true);
        t.setBackground(pill(0xFFE8E8F0, 0, 0, 8));
        t.setPadding(dp(7), dp(2), dp(7), dp(2));
        return t;
    }

    /** Pill button with optional icon text + label; optional "Soon" badge. */
    private FrameLayout bigPill(String icon, int iconColor, String label, int iconSp,
                                int bgColor, int strokeColor, int textColor, boolean soonBadge,
                                View.OnClickListener click) {
        FrameLayout wrap = new FrameLayout(this);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        row.setBackground(pill(bgColor, strokeColor, strokeColor == 0 ? 0 : 1, 28));
        if (icon != null && !icon.isEmpty()) {
            TextView ic = tv(icon, iconSp, iconColor, true);
            ic.setPadding(0, 0, dp(10), 0);
            row.addView(ic);
        }
        row.addView(tv(label, 16, textColor, true));
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, dp(54));
        rp.topMargin = dp(6);
        rp.bottomMargin = dp(6);
        wrap.addView(row, rp);
        if (soonBadge) {
            TextView bd = badge("Soon");
            FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(-2, -2);
            bp.gravity = Gravity.TOP | Gravity.END;
            bp.rightMargin = dp(16);
            bp.topMargin = dp(1);
            wrap.addView(bd, bp);
        }
        wrap.setOnClickListener(click);
        FrameLayout.LayoutParams wp = new FrameLayout.LayoutParams(-1, -2);
        wrap.setLayoutParams(wp);
        return wrap;
    }

    /** Small bottom chip (Telegram / VK / Guest). */
    private FrameLayout chip(LinearLayout content, boolean soonBadge, View.OnClickListener click) {
        FrameLayout wrap = new FrameLayout(this);
        LinearLayout.LayoutParams cp = lpWeight(1f, dp(48));
        cp.leftMargin = dp(4);
        cp.rightMargin = dp(4);
        wrap.setLayoutParams(cp);
        content.setBackground(pill(0xCC241E38, STROKE, 1, 14));
        content.setGravity(Gravity.CENTER);
        content.setPadding(dp(4), 0, dp(4), 0);
        wrap.addView(content, new FrameLayout.LayoutParams(-1, -1));
        if (soonBadge) {
            TextView bd = badge("Soon");
            FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(-2, -2);
            bp.gravity = Gravity.TOP | Gravity.END;
            bp.rightMargin = dp(4);
            bp.topMargin = dp(1);
            wrap.addView(bd, bp);
        }
        wrap.setOnClickListener(click);
        return wrap;
    }

    private LinearLayout chipRow(String icon, int iconColor, String label, int iconSp) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        if (icon != null && !icon.isEmpty()) {
            TextView ic = tv(icon, iconSp, iconColor, true);
            ic.setPadding(0, 0, dp(6), 0);
            row.addView(ic);
        }
        row.addView(tv(label, 14, WHITE, true));
        return row;
    }

    private View hLine(int color, int heightDp) {
        View v = new View(this);
        v.setBackgroundColor(color);
        v.setLayoutParams(lp(0, dp(heightDp)));
        return v;
    }

    // ---------- screen ----------

    private void build() {
        FrameLayout root = new FrameLayout(this);

        ImageView bg = new ImageView(this);
        bg.setScaleType(ImageView.ScaleType.CENTER_CROP);
        try {
            bg.setImageResource(R.drawable.bg_auth_login);
        } catch (Exception ignored) { }
        root.addView(bg, new FrameLayout.LayoutParams(-1, -1));

        View scrim = new View(this);
        GradientDrawable grad = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{0x00000000, 0x4D0B0618, 0xD90B0618});
        scrim.setBackground(grad);
        root.addView(scrim, new FrameLayout.LayoutParams(-1, -1));

        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        LinearLayout mid = new LinearLayout(this);
        mid.setOrientation(LinearLayout.HORIZONTAL);
        mid.setPadding(dp(8), dp(10), dp(8), dp(10));
        LinearLayout spacer1 = new LinearLayout(this);
        spacer1.setLayoutParams(lpWeight(1f, -2));
        LinearLayout spacer2 = new LinearLayout(this);
        spacer2.setLayoutParams(lpWeight(1f, -2));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutParams(lpWeight(2.3f, -2));
        mid.addView(spacer1);
        mid.addView(col);
        mid.addView(spacer2);
        sv.addView(mid, new ViewGroup.LayoutParams(-1, -2));
        root.addView(sv, new FrameLayout.LayoutParams(-1, -1));

        // Title block
        SpannableStringBuilder title = new SpannableStringBuilder("Authorization");
        title.setSpan(new ForegroundColorSpan(WHITE), 0, 6, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        title.setSpan(new ForegroundColorSpan(PURPLE), 6, title.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        TextView titleTv = new TextView(this);
        titleTv.setText(title);
        titleTv.setTextSize(32);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        titleTv.setGravity(Gravity.CENTER);
        titleTv.setShadowLayer(dp(6), 0, dp(2), 0xAA000000);
        col.addView(titleTv);

        TextView sub = tv("WELCOME TO SHADOWPLAY ROLEPLAY", 11, WHITE, true);
        try { sub.setLetterSpacing(0.32f); } catch (Exception ignored) { }
        sub.setGravity(Gravity.CENTER);
        sub.setShadowLayer(dp(4), 0, dp(1), 0xAA000000);
        LinearLayout.LayoutParams subLp = lp(-1, -2);
        subLp.topMargin = dp(2);
        col.addView(sub, subLp);

        LinearLayout div = new LinearLayout(this);
        div.setOrientation(LinearLayout.HORIZONTAL);
        div.setGravity(Gravity.CENTER_VERTICAL);
        View l1 = hLine(PURPLE_DARK, 2);
        LinearLayout.LayoutParams ll1 = lpWeight(1f, dp(2));
        ll1.rightMargin = dp(10);
        div.addView(l1, ll1);
        TextView diamond = tv("\u25C6", 10, PURPLE, true);
        div.addView(diamond);
        View l2 = hLine(PURPLE_DARK, 2);
        LinearLayout.LayoutParams ll2 = lpWeight(1f, dp(2));
        ll2.leftMargin = dp(10);
        div.addView(l2, ll2);
        LinearLayout.LayoutParams divLp = lp(-1, -2);
        divLp.topMargin = dp(8);
        divLp.bottomMargin = dp(10);
        divLp.leftMargin = dp(30);
        divLp.rightMargin = dp(30);
        col.addView(div, divLp);

        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        col.addView(box);

        // Top-right round buttons: help (?) and support (Discord)
        LinearLayout side = new LinearLayout(this);
        side.setOrientation(LinearLayout.VERTICAL);
        TextView help = tv("?", 20, WHITE, true);
        help.setGravity(Gravity.CENTER);
        help.setBackground(circle(0x73000000, 0x55FFFFFF));
        LinearLayout.LayoutParams helpLp = new LinearLayout.LayoutParams(dp(46), dp(46));
        side.addView(help, helpLp);
        help.setOnClickListener(v -> showHelp());
        TextView support = tv("\uD83C\uDFA7", 19, WHITE, false);
        support.setGravity(Gravity.CENTER);
        support.setBackground(circle(0x73000000, 0x55FFFFFF));
        LinearLayout.LayoutParams supLp = new LinearLayout.LayoutParams(dp(46), dp(46));
        supLp.topMargin = dp(10);
        side.addView(support, supLp);
        support.setOnClickListener(v -> openDiscord());
        FrameLayout.LayoutParams sideLp = new FrameLayout.LayoutParams(-2, -2);
        sideLp.gravity = Gravity.TOP | Gravity.END;
        sideLp.rightMargin = dp(14);
        sideLp.topMargin = dp(14);
        root.addView(side, sideLp);

        setContentView(root);
    }

    private void showHelp() {
        new AlertDialog.Builder(this)
            .setTitle("Help")
            .setMessage("Sign in with your launcher account (email) to use News and the admin dashboard.\n\n"
                + "Or tap \"I am a Guest\" to continue straight into the game and log in with your game nickname as usual - your characters and progress stay the same.\n\n"
                + "Launcher sign-in is separate from your in-game character account.")
            .setPositiveButton("OK", null)
            .show();
    }

    // ---------- auth options (Authorization panel) ----------

    private void showAuthOptions() {
        box.removeAllViews();

        box.addView(bigPill("G", 0xFF4285F4, "Sign in with Email", 19,
            WHITE, 0, INK, false, v -> showAuthDialog(false)));

        box.addView(bigPill("\u2709", WHITE, "Sign in with Email", 17,
            DARK_PILL, STROKE, WHITE, false, v -> showAuthDialog(true)));

        // OR divider
        LinearLayout orRow = new LinearLayout(this);
        orRow.setOrientation(LinearLayout.HORIZONTAL);
        orRow.setGravity(Gravity.CENTER_VERTICAL);
        View ol1 = hLine(PURPLE_DARK, 2);
        LinearLayout.LayoutParams olp1 = lpWeight(1f, dp(2));
        olp1.rightMargin = dp(12);
        orRow.addView(ol1, olp1);
        TextView orTv = tv("OR", 14, WHITE, true);
        orRow.addView(orTv);
        View ol2 = hLine(PURPLE_DARK, 2);
        LinearLayout.LayoutParams olp2 = lpWeight(1f, dp(2));
        olp2.leftMargin = dp(12);
        orRow.addView(ol2, olp2);
        LinearLayout.LayoutParams orLp = lp(-1, -2);
        orLp.topMargin = dp(10);
        orLp.bottomMargin = dp(8);
        orRow.setLayoutParams(orLp);
        box.addView(orRow);

        // Bottom chips: Telegram / VK ID / I am a Guest
        LinearLayout chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chips.addView(chip(chipRow("\u2708", 0xFF2AABEE, "Telegram", 17), true,
            v -> Toast.makeText(this, "Telegram login - coming soon", Toast.LENGTH_SHORT).show()));

        LinearLayout vkRow = chipRow(null, 0, "VK ID", 14);
        TextView vkBox = tv("VK", 12, WHITE, true);
        vkBox.setBackground(pill(0xFF2787F5, 0, 0, 6));
        vkBox.setPadding(dp(5), dp(2), dp(5), dp(2));
        vkBox.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams vkLp = new LinearLayout.LayoutParams(-2, -2);
        vkLp.rightMargin = dp(6);
        // insert VK box before label: rebuild row order by clearing and re-adding
        vkRow.removeAllViews();
        vkRow.addView(vkBox, vkLp);
        vkRow.addView(tv("VK ID", 14, WHITE, true));
        chips.addView(chip(vkRow, false,
            v -> Toast.makeText(this, "VK ID login - coming soon", Toast.LENGTH_SHORT).show()));

        chips.addView(chip(chipRow("\uD83D\uDE64", WHITE, "I am a Guest", 16), false,
            v -> goGame()));
        box.addView(chips);

        TextView note = tv("\u25C6  Login with game nickname \u2014 via \"I am a Guest\"", 12, NOTE, false);
        note.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams noteLp = lp(-1, -2);
        noteLp.topMargin = dp(12);
        box.addView(note, noteLp);
    }

    // ---------- signed-in panel ----------

    private void showSignedIn() {
        box.removeAllViews();
        String email = prefs.getString("email", "");
        String role = prefs.getString("role", "");

        TextView info = tv("Signed in as " + email + (role.isEmpty() ? "" : "  (" + role + ")"), 15, WHITE, true);
        info.setGravity(Gravity.CENTER);
        info.setBackground(pill(0xCC241E38, STROKE, 1, 14));
        info.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams infoLp = lp(-1, -2);
        infoLp.topMargin = dp(4);
        infoLp.bottomMargin = dp(8);
        box.addView(info, infoLp);

        box.addView(bigPill("\u25B6", INK, "Continue to Game", 15,
            WHITE, 0, INK, false, v -> goGame()));
        box.addView(bigPill("\u2630", WHITE, "News", 16,
            DARK_PILL, STROKE, WHITE, false,
            v -> startActivity(new Intent(this, LauncherNewsActivity.class))));
        if (!role.isEmpty()) {
            box.addView(bigPill("\u2699", WHITE, "Admin Dashboard", 16,
                DARK_PILL, STROKE, WHITE, false,
                v -> startActivity(new Intent(this, LauncherAdminActivity.class))));
        }
        TextView out = tv("Sign Out", 14, NOTE, true);
        out.setGravity(Gravity.CENTER);
        out.setPadding(dp(10), dp(12), dp(10), dp(6));
        out.setOnClickListener(v -> { prefs.edit().clear().apply(); showAuthOptions(); });
        box.addView(out);
    }

    // ---------- auth dialog (sign in / sign up) ----------

    private void showAuthDialog(boolean startSignup) {
        final int[] mode = {startSignup ? 1 : 0}; // 0 = sign in, 1 = sign up

        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(18), dp(8), dp(18), dp(4));

        LinearLayout toggle = new LinearLayout(this);
        toggle.setOrientation(LinearLayout.HORIZONTAL);
        final TextView tabIn = tv("Sign In", 14, WHITE, true);
        final TextView tabUp = tv("Sign Up", 14, WHITE, true);
        tabIn.setGravity(Gravity.CENTER);
        tabUp.setGravity(Gravity.CENTER);
        tabIn.setPadding(dp(8), dp(9), dp(8), dp(9));
        tabUp.setPadding(dp(8), dp(9), dp(8), dp(9));
        toggle.addView(tabIn, lpWeight(1f, -2));
        toggle.addView(tabUp, lpWeight(1f, -2));
        form.addView(toggle);

        final EditText email = new EditText(this);
        email.setHint("Email");
        email.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        LinearLayout.LayoutParams emailLp = lp(-1, -2);
        emailLp.topMargin = dp(12);
        form.addView(email, emailLp);

        final EditText pass = new EditText(this);
        pass.setHint("Password");
        pass.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        form.addView(pass);

        final AlertDialog dlg = new AlertDialog.Builder(this)
            .setTitle("Sign in with Email")
            .setView(form)
            .setPositiveButton("Sign In", (d, w) -> {
                final String em = email.getText().toString().trim();
                final String pw = pass.getText().toString();
                final boolean signup = mode[0] == 1;
                if (em.isEmpty() || pw.length() < 6) {
                    Toast.makeText(this, "Enter email and password (min 6 chars)", Toast.LENGTH_LONG).show();
                    return;
                }
                new Thread(() -> {
                    try {
                        JSONObject s = signup ? LauncherApi.signUp(em, pw) : LauncherApi.signIn(em, pw);
                        saveSession(s, em);
                        runOnUiThread(() -> { showSignedIn(); fetchRole(); });
                    } catch (final Exception e) {
                        runOnUiThread(() -> Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_LONG).show());
                    }
                }).start();
            })
            .setNegativeButton("Cancel", null)
            .show();

        final Runnable paintTabs = () -> {
            boolean up = mode[0] == 1;
            tabIn.setBackground(pill(up ? 0x00000000 : PURPLE_DARK, up ? STROKE : 0, up ? 1 : 0, 10));
            tabUp.setBackground(pill(up ? PURPLE_DARK : 0x00000000, up ? 0 : STROKE, up ? 0 : 1, 10));
            tabIn.setTextColor(up ? INK : WHITE);
            tabUp.setTextColor(up ? WHITE : INK);
            dlg.setTitle(up ? "Create launcher account" : "Sign in with Email");
            if (dlg.getButton(AlertDialog.BUTTON_POSITIVE) != null) {
                dlg.getButton(AlertDialog.BUTTON_POSITIVE).setText(up ? "Sign Up" : "Sign In");
            }
        };
        tabIn.setOnClickListener(v -> { mode[0] = 0; paintTabs.run(); });
        tabUp.setOnClickListener(v -> { mode[0] = 1; paintTabs.run(); });
        paintTabs.run();
    }

    // ---------- session (unchanged logic) ----------

    private void saveSession(JSONObject s, String fallbackEmail) {
        JSONObject u = s.optJSONObject("user");
        String em = u != null ? u.optString("email", "") : "";
        if (em.isEmpty()) em = fallbackEmail;
        prefs.edit()
            .putString("access", s.optString("access_token", ""))
            .putString("refresh", s.optString("refresh_token", ""))
            .putString("email", em)
            .apply();
    }

    private void refreshSession() {
        final String rt = prefs.getString("refresh", "");
        if (rt.isEmpty()) return;
        new Thread(() -> {
            try {
                JSONObject s = LauncherApi.refresh(rt);
                saveSession(s, prefs.getString("email", ""));
                fetchRole();
            } catch (Exception ignored) { }
        }).start();
    }

    private void fetchRole() {
        final String at = prefs.getString("access", "");
        if (at.isEmpty()) return;
        new Thread(() -> {
            try {
                JSONObject r = LauncherApi.api("my-role", new JSONObject(), at);
                prefs.edit().putString("role", r.optString("role", "")).apply();
                runOnUiThread(this::showSignedIn);
            } catch (Exception ignored) { }
        }).start();
    }

    private void goGame() {
        try { startActivity(new Intent(this, com.multirium.mobile.launcher.MainActivity.class)); } catch (Exception ignored) { }
        finish();
    }

    private void openDiscord() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(LauncherConfig.DISCORD_URL)));
        } catch (Exception ignored) {
            Toast.makeText(this, LauncherConfig.DISCORD_URL, Toast.LENGTH_LONG).show();
        }
    }
}
