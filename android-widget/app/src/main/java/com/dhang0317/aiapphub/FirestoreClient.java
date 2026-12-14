package com.dhang0317.aiapphub;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class FirestoreClient {
    public static final String HUB_URL = "https://dhang0317.github.io/inventory/";
    private static final String FIRESTORE_URL =
            "https://firestore.googleapis.com/v1/projects/inventory-a86f7/databases/(default)/documents/apps?pageSize=50";
    private static final String PREFS = "ai_app_hub_cache";
    private static final String KEY_JSON = "apps_json";

    public static List<AppItem> fetchApps(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        try {
            HttpURLConnection conn = (HttpURLConnection) new URL(FIRESTORE_URL).openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(8000);

            int code = conn.getResponseCode();
            if (code >= 200 && code < 300) {
                StringBuilder sb = new StringBuilder();
                try (BufferedReader br = new BufferedReader(
                        new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = br.readLine()) != null) {
                        sb.append(line);
                    }
                }
                String body = sb.toString();
                prefs.edit().putString(KEY_JSON, body).apply();
                return parseFirestoreJson(body);
            }
        } catch (Exception ignored) {
        }

        String cached = prefs.getString(KEY_JSON, null);
        if (cached != null) {
            return parseFirestoreJson(cached);
        }
        return new ArrayList<>();
    }

    public static Bitmap loadIconBitmap(Context context, String appUrl) {
        if (appUrl == null || appUrl.trim().isEmpty()) return null;
        File dir = new File(context.getCacheDir(), "app_icons");
        if (!dir.exists()) dir.mkdirs();

        String cacheName = Integer.toHexString(appUrl.hashCode()) + ".png";
        File cacheFile = new File(dir, cacheName);
        if (cacheFile.exists() && cacheFile.length() > 0) {
            Bitmap cached = BitmapFactory.decodeFile(cacheFile.getAbsolutePath());
            if (cached != null) return cached;
        }

        List<String> candidates = buildIconCandidates(appUrl);
        Bitmap lowResBackup = null;

        for (String candidate : candidates) {
            boolean isGoogleFallback = candidate.contains("google.com/s2/favicons");
            Bitmap bmp = downloadBitmap(candidate);
            if (bmp != null && bmp.getWidth() > 0 && bmp.getHeight() > 0) {
                if (isGoogleFallback && bmp.getWidth() <= 16) {
                    if (lowResBackup == null) lowResBackup = bmp;
                    continue;
                }
                Bitmap scaled = scaleBitmap(bmp, 128);
                saveBitmapToCache(scaled, cacheFile);
                return scaled;
            }
        }

        if (lowResBackup != null) {
            Bitmap scaled = scaleBitmap(lowResBackup, 128);
            saveBitmapToCache(scaled, cacheFile);
            return scaled;
        }
        return null;
    }

    private static List<String> buildIconCandidates(String fullUrl) {
        Set<String> urls = new LinkedHashSet<>();
        try {
            URI uri = new URI(fullUrl);
            String scheme = uri.getScheme() != null ? uri.getScheme() : "https";
            String host = uri.getHost();
            if (host == null || host.isEmpty()) return new ArrayList<>();
            int port = uri.getPort();
            String origin = scheme + "://" + host + (port > 0 ? ":" + port : "");

            String path = uri.getPath();
            if (path != null && path.length() > 1) {
                String basePath = path.endsWith("/") ? path.substring(0, path.length() - 1) : path;
                if (basePath.matches(".*/[^/]+\\.[a-zA-Z0-9]+$")) {
                    basePath = basePath.replaceFirst("/[^/]+$", "");
                }
                if (!basePath.isEmpty() && !basePath.equals("/")) {
                    String subBase = origin + basePath;
                    urls.add(subBase + "/apple-touch-icon.png");
                    urls.add(subBase + "/icon.png");
                    urls.add(subBase + "/favicon.png");
                    urls.add(subBase + "/favicon.ico");
                }
            }

            urls.add("https://www.google.com/s2/favicons?domain_url="
                    + URLEncoder.encode(fullUrl, "UTF-8") + "&sz=128");
            urls.add(origin + "/apple-touch-icon.png");
            urls.add(origin + "/icon.png");
            urls.add(origin + "/favicon.png");
            urls.add(origin + "/favicon.ico");
            urls.add("https://icons.duckduckgo.com/ip3/" + URLEncoder.encode(host, "UTF-8") + ".ico");
        } catch (Exception ignored) {
        }
        return new ArrayList<>(urls);
    }

    private static Bitmap downloadBitmap(String urlStr) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setInstanceFollowRedirects(true);
            conn.setConnectTimeout(4000);
            conn.setReadTimeout(4000);
            conn.setRequestProperty("User-Agent", "Mozilla/5.0");
            int code = conn.getResponseCode();
            if (code >= 200 && code < 300) {
                try (InputStream is = conn.getInputStream()) {
                    return BitmapFactory.decodeStream(is);
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (conn != null) conn.disconnect();
        }
        return null;
    }

    private static Bitmap scaleBitmap(Bitmap src, int targetSize) {
        if (src.getWidth() == targetSize && src.getHeight() == targetSize) return src;
        return Bitmap.createScaledBitmap(src, targetSize, targetSize, true);
    }

    private static void saveBitmapToCache(Bitmap bmp, File file) {
        try (FileOutputStream fos = new FileOutputStream(file)) {
            bmp.compress(Bitmap.CompressFormat.PNG, 95, fos);
        } catch (Exception ignored) {
        }
    }

    private static List<AppItem> parseFirestoreJson(String raw) {
        List<AppItem> list = new ArrayList<>();
        try {
            JSONObject root = new JSONObject(raw);
            JSONArray docs = root.optJSONArray("documents");
            if (docs == null) return list;

            for (int i = 0; i < docs.length(); i++) {
                JSONObject doc = docs.optJSONObject(i);
                if (doc == null) continue;
                String fullName = doc.optString("name", "");
                String id = fullName.contains("/") ? fullName.substring(fullName.lastIndexOf('/') + 1) : String.valueOf(i);
                JSONObject fields = doc.optJSONObject("fields");
                if (fields == null) continue;

                String name = readString(fields, "name", "未命名");
                String url = normalizeUrl(readString(fields, "url", HUB_URL));
                String category = readString(fields, "category", "").trim();
                String note = readString(fields, "note", "").trim();
                Double order = readDouble(fields, "order");
                Double createdAtVal = readDouble(fields, "createdAt");
                long createdAt = createdAtVal != null ? createdAtVal.longValue() : 0L;

                list.add(new AppItem(id, name, url, category, note, order, createdAt));
            }
        } catch (Exception ignored) {
        }

        Collections.sort(list, (a, b) -> {
            if (a.order != null && b.order != null && Double.compare(a.order, b.order) != 0) {
                return Double.compare(a.order, b.order);
            }
            if ((a.order != null) != (b.order != null)) {
                return a.order != null ? -1 : 1;
            }
            return Long.compare(b.createdAt, a.createdAt);
        });
        return list;
    }

    private static String readString(JSONObject fields, String key, String fallback) {
        JSONObject obj = fields.optJSONObject(key);
        if (obj == null) return fallback;
        return obj.optString("stringValue", fallback);
    }

    private static Double readDouble(JSONObject fields, String key) {
        JSONObject obj = fields.optJSONObject(key);
        if (obj == null) return null;
        if (obj.has("integerValue")) {
            try {
                return Double.parseDouble(obj.optString("integerValue"));
            } catch (Exception ignored) {
            }
        }
        if (obj.has("doubleValue")) {
            return obj.optDouble("doubleValue");
        }
        return null;
    }

    private static String normalizeUrl(String raw) {
        String s = raw == null ? "" : raw.trim();
        if (s.isEmpty()) return HUB_URL;
        if (s.startsWith("http://") || s.startsWith("https://")) return s;
        return "https://" + s;
    }
}
