package com.multirium.mobile.shadowplay;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.bumptech.glide.Glide;

import org.json.JSONArray;
import org.json.JSONObject;

/** Launcher news (Supabase). Publishing requires an admin/news_manager role, enforced by the launcher-api backend. */
public class LauncherNewsActivity extends Activity {
    private static final int GOLD = 0xFFFFC93C, BG = 0xFF100D1A, CARD = 0xFF1C1830, TEXT = 0xFFF2EEFF, MUTED = 0xFFA79FC0;
    private static final String[] CATS = {"news", "announcement", "changelog", "rules", "maintenance", "feature"};
    private SharedPreferences prefs;
    private LinearLayout list;
    private TextView publishBtn;
    private boolean canManage;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("sp_launcher_account", MODE_PRIVATE);
        String role = prefs.getString("role", "");
        canManage = role.equals("owner") || role.equals("cofounder") || role.equals("admin") || role.equals("news_manager");
        build();
        load();
        refreshRole();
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

    private void build() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), dp(14), dp(16), dp(14));
        col.setBackgroundColor(BG);
        LinearLayout head = new LinearLayout(this);
        TextView back = tv("Back", 14, GOLD, true);
        back.setOnClickListener(v -> finish());
        head.addView(back);
        TextView title = tv("NEWS", 20, GOLD, true);
        title.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, -2, 1f);
        head.addView(title, tp);
        publishBtn = tv("+ Publish", 14, GOLD, true);
        publishBtn.setVisibility(canManage ? View.VISIBLE : View.GONE);
        publishBtn.setOnClickListener(v -> showEditDialog(null));
        head.addView(publishBtn);
        col.addView(head);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        ScrollView sv = new ScrollView(this);
        sv.addView(list);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, 0, 1f);
        lp.topMargin = dp(10);
        col.addView(sv, lp);
        setContentView(col);
    }

    private void refreshRole() {
        final String at = prefs.getString("access", "");
        if (at.isEmpty()) return;
        new Thread(() -> {
            try {
                JSONObject r = LauncherApi.api("my-role", new JSONObject(), at);
                String role = r.optString("role", "");
                prefs.edit().putString("role", role).apply();
                final boolean cm = role.equals("owner") || role.equals("cofounder") || role.equals("admin") || role.equals("news_manager");
                runOnUiThread(() -> { canManage = cm; if (publishBtn != null) publishBtn.setVisibility(cm ? View.VISIBLE : View.GONE); load(); });
            } catch (Exception ignored) { }
        }).start();
    }

    private void load() {
        new Thread(() -> {
            try {
                JSONObject r = LauncherApi.api("news-list", new JSONObject(), prefs.getString("access", ""));
                final JSONArray news = r.optJSONArray("news");
                runOnUiThread(() -> render(news));
            } catch (final Exception e) {
                runOnUiThread(() -> { list.removeAllViews(); list.addView(tv("Could not load news: " + e.getMessage(), 13, TEXT, false)); });
            }
        }).start();
    }

    private void render(JSONArray news) {
        list.removeAllViews();
        if (news == null || news.length() == 0) {
            list.addView(tv("No announcements yet.", 14, MUTED, false));
            return;
        }
        for (int i = 0; i < news.length(); i++) {
            final JSONObject n = news.optJSONObject(i);
            if (n == null) continue;
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(bg(CARD, 12));
            card.setPadding(dp(12), dp(10), dp(12), dp(10));
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
            cp.topMargin = dp(8);
            card.setLayoutParams(cp);
            String img = n.optString("image_url", "");
            if (!img.isEmpty()) {
                ImageView iv = new ImageView(this);
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                iv.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(140)));
                try { Glide.with(this).load(img).into(iv); } catch (Exception ignored) { }
                card.addView(iv);
            }
            if (n.optBoolean("pinned")) card.addView(tv("PINNED", 10, GOLD, true));
            card.addView(tv(n.optString("title", ""), 16, TEXT, true));
            String created = n.optString("created_at", "");
            card.addView(tv(n.optString("category", "") + (created.length() >= 10 ? "  \u2022  " + created.substring(0, 10) : ""), 11, MUTED, false));
            card.addView(tv(n.optString("body", ""), 13, TEXT, false));
            if (canManage) card.setOnClickListener(v -> showEditDialog(n));
            list.addView(card);
        }
    }

    private void showEditDialog(final JSONObject n) {
        final boolean isNew = n == null;
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        final EditText title = new EditText(this);
        title.setHint("Title");
        title.setText(isNew ? "" : n.optString("title", ""));
        final EditText image = new EditText(this);
        image.setHint("Image URL (https, optional)");
        image.setText(isNew ? "" : n.optString("image_url", ""));
        final TextView cat = tv("Category: " + (isNew ? CATS[0] : n.optString("category", CATS[0])), 14, GOLD, true);
        final int[] catIdx = {findCat(isNew ? CATS[0] : n.optString("category", CATS[0]))};
        cat.setOnClickListener(v -> { catIdx[0] = (catIdx[0] + 1) % CATS.length; cat.setText("Category: " + CATS[catIdx[0]]); });
        final TextView pin = tv("Pinned: " + (!isNew && n.optBoolean("pinned") ? "Yes" : "No"), 14, GOLD, true);
        final boolean[] pinned = {!isNew && n.optBoolean("pinned")};
        pin.setOnClickListener(v -> { pinned[0] = !pinned[0]; pin.setText("Pinned: " + (pinned[0] ? "Yes" : "No")); });
        final EditText body = new EditText(this);
        body.setHint("Text");
        body.setMinLines(3);
        body.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        body.setText(isNew ? "" : n.optString("body", ""));
        form.addView(title);
        form.addView(cat);
        form.addView(image);
        form.addView(pin);
        form.addView(body);
        AlertDialog.Builder b = new AlertDialog.Builder(this)
            .setTitle(isNew ? "Publish news" : "Edit news")
            .setView(form)
            .setPositiveButton("Save", (d, w) -> {
                new Thread(() -> {
                    try {
                        JSONObject req = new JSONObject();
                        req.put("title", title.getText().toString().trim());
                        req.put("body", body.getText().toString());
                        req.put("image_url", image.getText().toString().trim());
                        req.put("category", CATS[catIdx[0]]);
                        req.put("pinned", pinned[0]);
                        if (isNew) {
                            LauncherApi.api("news-create", req, prefs.getString("access", ""));
                        } else {
                            req.put("id", n.optLong("id"));
                            LauncherApi.api("news-update", req, prefs.getString("access", ""));
                        }
                        runOnUiThread(() -> { Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show(); load(); });
                    } catch (final Exception e) {
                        runOnUiThread(() -> Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_LONG).show());
                    }
                }).start();
            })
            .setNegativeButton("Cancel", null);
        if (!isNew) {
            b.setNeutralButton("Delete", (d, w) -> new Thread(() -> {
                try {
                    JSONObject req = new JSONObject();
                    req.put("id", n.optLong("id"));
                    LauncherApi.api("news-delete", req, prefs.getString("access", ""));
                    runOnUiThread(() -> { Toast.makeText(this, "Deleted", Toast.LENGTH_SHORT).show(); load(); });
                } catch (final Exception e) {
                    runOnUiThread(() -> Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_LONG).show());
                }
            }).start());
        }
        b.show();
    }

    private int findCat(String c) {
        for (int i = 0; i < CATS.length; i++) if (CATS[i].equals(c)) return i;
        return 0;
    }
}
