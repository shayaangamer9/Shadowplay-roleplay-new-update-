package com.multirium.mobile.shadowplay;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

/** Launcher account gate (Supabase email accounts). Shown once per process before MainActivity; continuing always works offline. In-game account login is unchanged. */
public class LauncherGateActivity extends Activity {
    public static volatile boolean gateShown;
    private static final int GOLD = 0xFFFFC93C, BG = 0xFF100D1A, CARD = 0xFF1C1830, TEXT = 0xFFF2EEFF, MUTED = 0xFFA79FC0;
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

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    private GradientDrawable bg(int c, int r) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(c);
        g.setCornerRadius(dp(r));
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

    private TextView btn(String s, int color) {
        TextView t = tv(s, 15, color == GOLD ? 0xFF16110A : TEXT, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(bg(color, 10));
        t.setPadding(dp(10), dp(12), dp(10), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(8);
        t.setLayoutParams(lp);
        return t;
    }

    private void build() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(20), dp(16), dp(20), dp(16));
        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setGravity(Gravity.CENTER);
        hero.setBackground(bg(CARD, 16));
        hero.setPadding(dp(14), dp(14), dp(14), dp(14));
        hero.addView(tv("SHADOWPLAY ROLEPLAY", 12, MUTED, true));
        hero.addView(tv("LAUNCHER ACCOUNT", 24, GOLD, true));
        hero.addView(tv("Sign in with your launcher account, or continue straight into the game.", 12, TEXT, false));
        col.addView(hero);
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, -2);
        bp.topMargin = dp(12);
        col.addView(box, bp);
        TextView discord = btn("Discord", 0xFF5865F2);
        LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(-1, -2);
        dl.topMargin = dp(12);
        col.addView(discord, dl);
        discord.setOnClickListener(v -> openDiscord());
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(BG);
        sv.addView(col);
        setContentView(sv);
    }

    private void showAuthOptions() {
        box.removeAllViews();
        TextView si = btn("Sign In", CARD);
        si.setOnClickListener(v -> showAuthDialog(false));
        box.addView(si);
        TextView su = btn("Sign Up", CARD);
        su.setOnClickListener(v -> showAuthDialog(true));
        box.addView(su);
        TextView cont = btn("Continue Without Launcher Sign In", GOLD);
        cont.setOnClickListener(v -> goGame());
        box.addView(cont);
        box.addView(tv("Launcher sign-in is separate from your in-game character account. Continuing keeps your existing game account, characters and progress.", 11, MUTED, false));
    }

    private void showSignedIn() {
        box.removeAllViews();
        String email = prefs.getString("email", "");
        String role = prefs.getString("role", "");
        box.addView(tv("Signed in as " + email + (role.isEmpty() ? "" : " (" + role + ")"), 14, TEXT, true));
        TextView cont = btn("Continue to Game", GOLD);
        cont.setOnClickListener(v -> goGame());
        box.addView(cont);
        TextView news = btn("News", CARD);
        news.setOnClickListener(v -> startActivity(new Intent(this, LauncherNewsActivity.class)));
        box.addView(news);
        if (!role.isEmpty()) {
            TextView adm = btn("Admin Dashboard", CARD);
            adm.setOnClickListener(v -> startActivity(new Intent(this, LauncherAdminActivity.class)));
            box.addView(adm);
        }
        TextView out = btn("Sign Out", CARD);
        out.setOnClickListener(v -> { prefs.edit().clear().apply(); showAuthOptions(); });
        box.addView(out);
    }

    private void showAuthDialog(boolean signup) {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        final EditText email = new EditText(this);
        email.setHint("Email");
        email.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        final EditText pass = new EditText(this);
        pass.setHint("Password");
        pass.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        form.addView(email);
        form.addView(pass);
        new AlertDialog.Builder(this)
            .setTitle(signup ? "Create launcher account" : "Sign in")
            .setView(form)
            .setPositiveButton(signup ? "Sign Up" : "Sign In", (d, w) -> {
                final String em = email.getText().toString().trim();
                final String pw = pass.getText().toString();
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
            .setNegativeButton("Cancel", null).show();
    }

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
