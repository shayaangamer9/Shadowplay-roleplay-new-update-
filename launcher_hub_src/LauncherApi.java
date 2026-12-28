package com.multirium.mobile.shadowplay;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** Minimal Supabase REST helper for launcher accounts + hub API. */
final class LauncherApi {
    private LauncherApi() {}

    static JSONObject req(String url, JSONObject body, String bearer) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setRequestMethod("POST");
        c.setConnectTimeout(10000);
        c.setReadTimeout(20000);
        c.setDoOutput(true);
        c.setRequestProperty("Content-Type", "application/json");
        c.setRequestProperty("apikey", LauncherConfig.ANON_KEY);
        c.setRequestProperty("Authorization", "Bearer " + (bearer != null && !bearer.isEmpty() ? bearer : LauncherConfig.ANON_KEY));
        OutputStream os = c.getOutputStream();
        os.write(body.toString().getBytes("UTF-8"));
        os.close();
        int code = c.getResponseCode();
        InputStream is = code >= 400 ? c.getErrorStream() : c.getInputStream();
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        if (is != null) {
            byte[] buf = new byte[4096];
            int n;
            while ((n = is.read(buf)) > 0) bo.write(buf, 0, n);
            is.close();
        }
        String txt = bo.toString("UTF-8").trim();
        JSONObject j = txt.isEmpty() ? new JSONObject() : new JSONObject(txt);
        if (code >= 400) {
            String m = j.optString("msg", "");
            if (m.isEmpty()) m = j.optString("message", "");
            if (m.isEmpty()) m = j.optString("error_description", "");
            if (m.isEmpty()) m = j.optString("error", "");
            if (m.isEmpty()) m = "HTTP " + code;
            throw new Exception(m);
        }
        return j;
    }

    static JSONObject signUp(String email, String pass) throws Exception {
        JSONObject b = new JSONObject();
        b.put("email", email);
        b.put("password", pass);
        return req(LauncherConfig.SUPABASE_URL + "/auth/v1/signup", b, null);
    }

    static JSONObject signIn(String email, String pass) throws Exception {
        JSONObject b = new JSONObject();
        b.put("email", email);
        b.put("password", pass);
        return req(LauncherConfig.SUPABASE_URL + "/auth/v1/token?grant_type=password", b, null);
    }

    static JSONObject refresh(String refreshToken) throws Exception {
        JSONObject b = new JSONObject();
        b.put("refresh_token", refreshToken);
        return req(LauncherConfig.SUPABASE_URL + "/auth/v1/token?grant_type=refresh_token", b, null);
    }

    static JSONObject api(String route, JSONObject body, String jwt) throws Exception {
        return req(LauncherConfig.SUPABASE_URL + "/functions/v1/launcher-api/" + route, body, jwt);
    }
}
