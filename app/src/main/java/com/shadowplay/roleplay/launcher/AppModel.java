package com.shadowplay.roleplay.launcher;

import android.content.Intent;
import android.graphics.drawable.Drawable;

/** Simple data holder for one launchable app. */
public class AppModel {
    public final String label;
    public final String packageName;
    public final Drawable icon;
    public final Intent launchIntent;

    public AppModel(String label, String packageName, Drawable icon, Intent launchIntent) {
        this.label = label;
        this.packageName = packageName;
        this.icon = icon;
        this.launchIntent = launchIntent;
    }
}
