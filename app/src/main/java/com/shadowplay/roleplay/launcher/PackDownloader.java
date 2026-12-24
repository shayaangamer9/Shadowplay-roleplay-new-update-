package com.shadowplay.roleplay.launcher;

import android.content.Context;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Downloads the Shadowplay pack from Google Drive (handling Drive's large-file
 * confirmation page) and extracts it into the app's private storage.
 */
public class PackDownloader {

    public static class Result {
        public final boolean success;
        public final String message;
        public final String path;
        Result(boolean s, String m, String p) { success = s; message = m; path = p; }
    }

    public interface Progress { void onProgress(int percent); }

    public static Result downloadAndExtract(Context ctx, String url, String fileName, Progress progress) {
        try {
            File outDir = new File(ctx.getExternalFilesDir(null), "shadowplay_pack");
            if (!outDir.exists() && !outDir.mkdirs()) {
                return new Result(false, "Could not create storage folder", null);
            }
            File zipFile = new File(outDir, fileName);

            String downloadUrl = url;
            // Drive may serve an HTML confirmation page for very large files.
            for (int attempt = 0; attempt < 2; attempt++) {
                HttpURLConnection conn = (HttpURLConnection) new URL(downloadUrl).openConnection();
                conn.setInstanceFollowRedirects(true);
                conn.setConnectTimeout(20000);
                conn.setReadTimeout(20000);

                String contentType = conn.getContentType();
                if (contentType != null && contentType.contains("text/html")) {
                    String token = readConfirmationToken(conn.getInputStream());
                    conn.disconnect();
                    if (token != null) {
                        downloadUrl = url + (url.contains("?") ? "&" : "?") + "confirm=" + token;
                        continue;
                    }
                    return new Result(false,
                            "Google Drive blocked the download (large-file confirmation).", null);
                }

                long total = conn.getContentLength();
                try (InputStream in = new BufferedInputStream(conn.getInputStream());
                     FileOutputStream fos = new FileOutputStream(zipFile)) {
                    byte[] buf = new byte[8192];
                    long downloaded = 0;
                    int n;
                    while ((n = in.read(buf)) != -1) {
                        fos.write(buf, 0, n);
                        downloaded += n;
                        if (total > 0 && progress != null) {
                            progress.onProgress((int) (downloaded * 100 / total));
                        }
                    }
                }
                conn.disconnect();
                break;
            }

            File extractDir = new File(outDir, "extracted");
            if (!extractDir.exists()) extractDir.mkdirs();
            extractZip(zipFile, extractDir);

            return new Result(true, "Extracted to " + extractDir.getAbsolutePath(),
                    extractDir.getAbsolutePath());
        } catch (Exception e) {
            return new Result(false, e.getMessage(), null);
        }
    }

    private static String readConfirmationToken(InputStream in) throws java.io.IOException {
        byte[] buf = new byte[16384];
        int n = in.read(buf);
        if (n <= 0) return null;
        String html = new String(buf, 0, n, StandardCharsets.UTF_8);
        int i = html.indexOf("confirm=");
        if (i < 0) return null;
        int s = i + 8;
        int e = html.indexOf('&', s);
        if (e < 0) e = html.indexOf('"', s);
        if (e < 0) e = s + 24;
        return html.substring(s, e);
    }

    private static void extractZip(File zip, File dest) throws java.io.IOException {
        byte[] buf = new byte[8192];
        String destPath = dest.getCanonicalPath();
        try (ZipInputStream zis = new ZipInputStream(
                new BufferedInputStream(new java.io.FileInputStream(zip)))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                File f = new File(dest, entry.getName());
                // Guard against zip-slip path traversal.
                String filePath = f.getCanonicalPath();
                if (!filePath.startsWith(destPath + File.separator) && !filePath.equals(destPath)) {
                    zis.closeEntry();
                    continue;
                }
                if (entry.isDirectory()) {
                    f.mkdirs();
                } else {
                    File parent = f.getParentFile();
                    if (parent != null) parent.mkdirs();
                    try (FileOutputStream fos = new FileOutputStream(f)) {
                        int n;
                        while ((n = zis.read(buf)) != -1) fos.write(buf, 0, n);
                    }
                }
                zis.closeEntry();
            }
        }
    }
}
