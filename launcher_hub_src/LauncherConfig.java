package com.multirium.mobile.shadowplay;

/** Public launcher-hub config. SUPABASE_URL + ANON_KEY are publishable (RLS + edge functions enforce access). Never put service-role or Razorpay secrets here. */
public final class LauncherConfig {
    private LauncherConfig() {}
    public static final String SUPABASE_URL = "https://eimgcodrshaqaywkvhbo.supabase.co";
    public static final String ANON_KEY = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6ImVpbWdjb2Ryc2hhcWF5d2t2aGJvIiwicm9sZSI6ImFub24iLCJpYXQiOjE3OTYzNTE2MzAsImV4cCI6MjExMTkyNzYzMH0.mYMhNeG45nGlzAsKwEbRHGOe6zMe04Eot-e--Iw-w0M";
    public static final String DISCORD_URL = "https://discord.gg/nJYp8NP52v";
    public static final String OWNER_EMAIL = "shayaankabeer88@gmail.com";
}
