package com.shadowplay.roleplay.launcher;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    // Source pack (the Google Drive file the user pointed at)
    private static final String PACK_URL =
            "https://drive.google.com/uc?export=download&id=1HlAH_DCe2DrRo4Ioe9qnY0Isoxf2KLHa";
    private static final String PACK_NAME = "Shadowplay_fixed by mitchel.zip";

    private RecyclerView recycler;
    private AppListAdapter adapter;
    private final List<AppModel> allApps = new ArrayList<>();
    private ProgressBar progress;
    private TextView status;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        recycler = findViewById(R.id.app_grid);
        progress = findViewById(R.id.progress);
        status = findViewById(R.id.status_text);
        EditText search = findViewById(R.id.search);

        recycler.setLayoutManager(new GridLayoutManager(this, 4));

        loadApps();
        adapter = new AppListAdapter(allApps, this::launchApp);
        recycler.setAdapter(adapter);

        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable s) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {
                filter(s.toString());
            }
        });

        findViewById(R.id.download_pack).setOnClickListener(v -> downloadPack());
    }

    private void loadApps() {
        PackageManager pm = getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN, null);
        main.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> infos = pm.queryIntentActivities(main, 0);
        String self = getPackageName();
        for (ResolveInfo ri : infos) {
            String pkg = ri.activityInfo.packageName;
            if (pkg.equals(self)) continue; // hide this launcher from its own grid
            CharSequence label = ri.loadLabel(pm);
            android.graphics.drawable.Drawable icon = ri.loadIcon(pm);
            Intent launch = pm.getLaunchIntentForPackage(pkg);
            allApps.add(new AppModel(String.valueOf(label), pkg, icon, launch));
        }
        Collections.sort(allApps, Comparator.comparing(a -> a.label.toLowerCase()));
    }

    private void filter(String q) {
        q = q.toLowerCase().trim();
        List<AppModel> filtered = new ArrayList<>();
        for (AppModel a : allApps) {
            if (a.label.toLowerCase().contains(q)) filtered.add(a);
        }
        adapter = new AppListAdapter(filtered, this::launchApp);
        recycler.setAdapter(adapter);
    }

    private void launchApp(AppModel app) {
        if (app.launchIntent != null) {
            try {
                startActivity(app.launchIntent);
            } catch (Exception e) {
                Toast.makeText(this, "Cannot launch " + app.label, Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void downloadPack() {
        status.setVisibility(View.VISIBLE);
        progress.setVisibility(View.VISIBLE);
        progress.setProgress(0);
        // The release APK bundles the full pack (~115 MB) in its assets, so
        // this is an offline extract. Only a build without bundled assets
        // (e.g. local ./gradlew) falls back to downloading from Drive.
        boolean bundled = PackDownloader.hasBundledPack(this);
        status.setText(bundled
                ? "Extracting bundled Shadowplay pack (offline)…"
                : "Starting download of " + PACK_NAME + "…");
        new Thread(() -> {
            PackDownloader.Progress progressUi = p -> runOnUiThread(() -> {
                        progress.setProgress(p);
                        status.setText((bundled ? "Extracting… " : "Downloading… ") + p + "%");
                    });
            PackDownloader.Result r = bundled
                    ? PackDownloader.extractBundledPack(this, progressUi)
                    : PackDownloader.downloadAndExtract(this, PACK_URL, PACK_NAME, progressUi);
            new Handler(Looper.getMainLooper()).post(() -> {
                progress.setVisibility(View.GONE);
                if (r.success) {
                    status.setText("✓ Pack ready at:\n" + r.path);
                    Toast.makeText(this, "Shadowplay pack extracted!", Toast.LENGTH_LONG).show();
                } else {
                    status.setText("✗ " + r.message);
                    Toast.makeText(this, "Pack failed: " + r.message, Toast.LENGTH_LONG).show();
                }
            });
        }).start();
    }
}
