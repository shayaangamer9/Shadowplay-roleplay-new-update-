package com.multirium.mobile.shadowplay;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

/** Owner/admin dashboard (Supabase launcher-api). Role checks are enforced server-side; this screen only shows what the backend allows. */
public class LauncherAdminActivity extends Activity {
    private static final int GOLD = 0xFFFFC93C, BG = 0xFF100D1A, CARD = 0xFF1C1830, TEXT = 0xFFF2EEFF, MUTED = 0xFFA79FC0;
    private static final String[] ROLES = {"owner", "cofounder", "admin", "news_manager", "moderator"};
    private SharedPreferences prefs;
    private LinearLayout box;
    private String myRole = "";

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("sp_launcher_account", MODE_PRIVATE);
        build();
        loadAll();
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

    private static int rank(String r) {
        if (r.equals("owner")) return 5;
        if (r.equals("cofounder")) return 4;
        if (r.equals("admin")) return 3;
        if (r.equals("news_manager")) return 2;
        if (r.equals("moderator")) return 1;
        return 0;
    }

    private void build() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), dp(14), dp(16), dp(14));
        col.setBackgroundColor(BG);
        LinearLayout head = new LinearLayout(this);
        TextView back = tv("Back", 14, GOLD, true);
        back.setOnClickListener(v -> finish());
        head.addView(back);
        TextView title = tv("ADMIN DASHBOARD", 18, GOLD, true);
        title.setGravity(Gravity.CENTER);
        head.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView spacer = tv("     ", 14, GOLD, true);
        head.addView(spacer);
        col.addView(head);
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        ScrollView sv = new ScrollView(this);
        sv.addView(box);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, 0, 1f);
        lp.topMargin = dp(10);
        col.addView(sv, lp);
        setContentView(col);
    }

    private void loadAll() {
        final String at = prefs.getString("access", "");
        box.removeAllViews();
        if (at.isEmpty()) {
            box.addView(tv("Sign in with a launcher account first (owner email: " + LauncherConfig.OWNER_EMAIL + ").", 14, TEXT, false));
            return;
        }
        box.addView(tv("Loading...", 13, MUTED, false));
        new Thread(() -> {
            try {
                JSONObject mr = LauncherApi.api("my-role", new JSONObject(), at);
                myRole = mr.optString("role", "");
                prefs.edit().putString("role", myRole).apply();
                if (rank(myRole) < 4) {
                    runOnUiThread(() -> {
                        box.removeAllViews();
                        box.addView(tv("Signed in as " + prefs.getString("email", "") + (myRole.isEmpty() ? " (no admin role)" : " (" + myRole + ")"), 14, TEXT, true));
                        box.addView(tv("Admin management is only available to the owner and co-founders. Your role is set by the owner from the dashboard.", 13, MUTED, false));
                    });
                    return;
                }
                JSONObject al = LauncherApi.api("admin-list", new JSONObject(), at);
                JSONObject au = LauncherApi.api("audit-list", new JSONObject(), at);
                final JSONArray admins = al.optJSONArray("admins");
                final JSONArray audit = au.optJSONArray("audit");
                runOnUiThread(() -> render(admins, audit));
            } catch (final Exception e) {
                runOnUiThread(() -> { box.removeAllViews(); box.addView(tv("Error: " + e.getMessage(), 13, TEXT, false)); });
            }
        }).start();
    }

    private void render(JSONArray admins, JSONArray audit) {
        box.removeAllViews();
        box.addView(tv("Your role: " + myRole + "  \u2022  " + prefs.getString("email", ""), 14, GOLD, true));
        TextView add = tv("+ Add admin by email", 15, GOLD, true);
        add.setPadding(0, dp(10), 0, dp(10));
        add.setOnClickListener(v -> showAdminDialog(null, null));
        box.addView(add);
        box.addView(tv("ADMINS (tap to change / remove)", 13, MUTED, true));
        if (admins != null) {
            for (int i = 0; i < admins.length(); i++) {
                final JSONObject a = admins.optJSONObject(i);
                if (a == null) continue;
                TextView row = tv(a.optString("email", "") + "  \u2022  " + a.optString("role", ""), 14, TEXT, false);
                row.setBackground(bg(CARD, 8));
                row.setPadding(dp(10), dp(8), dp(10), dp(8));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
                lp.topMargin = dp(6);
                row.setLayoutParams(lp);
                row.setOnClickListener(v -> showAdminDialog(a.optString("email", ""), a.optString("role", "")));
                box.addView(row);
            }
        }
        box.addView(tv("RECENT ACTIVITY", 13, MUTED, true));
        if (audit != null) {
            for (int i = 0; i < audit.length(); i++) {
                JSONObject a = audit.optJSONObject(i);
                if (a == null) continue;
                String when = a.optString("created_at", "");
                box.addView(tv(a.optString("actor_email", "") + " \u2192 " + a.optString("action", "") + " " + a.optString("target", "") + (when.length() >= 10 ? "  \u2022  " + when.substring(0, 10) : ""), 12, TEXT, false));
            }
        }
    }

    private void showAdminDialog(final String existingEmail, String existingRole) {
        final boolean isNew = existingEmail == null;
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        final EditText email = new EditText(this);
        email.setHint("Gmail address");
        email.setText(isNew ? "" : existingEmail);
        final int[] roleIdx = {idxOf(isNew ? "admin" : existingRole)};
        final TextView roleTv = tv("Role: " + ROLES[roleIdx[0]], 15, GOLD, true);
        roleTv.setOnClickListener(v -> { roleIdx[0] = (roleIdx[0] + 1) % ROLES.length; roleTv.setText("Role: " + ROLES[roleIdx[0]]); });
        form.addView(email);
        form.addView(roleTv);
        AlertDialog.Builder b = new AlertDialog.Builder(this)
            .setTitle(isNew ? "Add admin" : "Change role")
            .setView(form)
            .setPositiveButton(isNew ? "Add" : "Apply", (d, w) -> {
                final String em = email.getText().toString().trim().toLowerCase();
                new Thread(() -> {
                    try {
                        JSONObject req = new JSONObject();
                        req.put("email", em);
                        req.put("role", ROLES[roleIdx[0]]);
                        LauncherApi.api("admin-set", req, prefs.getString("access", ""));
                        runOnUiThread(() -> { Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show(); loadAll(); });
                    } catch (final Exception e) {
                        runOnUiThread(() -> Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_LONG).show());
                    }
                }).start();
            })
            .setNegativeButton("Cancel", null);
        if (!isNew) {
            b.setNeutralButton("Remove", (dd, w) -> new AlertDialog.Builder(this)
                .setTitle("Remove admin?")
                .setMessage(existingEmail + " will lose dashboard access.")
                .setPositiveButton("Remove", (d2, w2) -> new Thread(() -> {
                    try {
                        JSONObject req = new JSONObject();
                        req.put("email", existingEmail);
                        LauncherApi.api("admin-remove", req, prefs.getString("access", ""));
                        runOnUiThread(() -> { Toast.makeText(this, "Removed", Toast.LENGTH_SHORT).show(); loadAll(); });
                    } catch (final Exception e) {
                        runOnUiThread(() -> Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_LONG).show());
                    }
                }).start())
                .setNegativeButton("Cancel", null).show());
        }
        b.show();
    }

    private int idxOf(String r) {
        for (int i = 0; i < ROLES.length; i++) if (ROLES[i].equals(r)) return i;
        return 2;
    }
}
