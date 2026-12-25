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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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

    public static boolean addApp(Context context, String name, String rawUrl, String category) {
        try {
            String url = normalizeUrl(rawUrl);
            String docId = "app-" + System.currentTimeMillis();
            String endpoint = "https://firestore.googleapis.com/v1/projects/inventory-a86f7/databases/(default)/documents/apps?documentId="
                    + URLEncoder.encode(docId, "UTF-8");

            JSONObject fields = new JSONObject();
            fields.put("name", new JSONObject().put("stringValue", name));
            fields.put("url", new JSONObject().put("stringValue", url));
            fields.put("category", new JSONObject().put("stringValue", category == null ? "" : category));
            fields.put("note", new JSONObject().put("stringValue", ""));
            fields.put("order", new JSONObject().put("integerValue", String.valueOf(-System.currentTimeMillis() / 1000)));
            fields.put("createdAt", new JSONObject().put("integerValue", String.valueOf(System.currentTimeMillis())));

            JSONObject payload = new JSONObject();
            payload.put("fields", fields);

            HttpURLConnection conn = (HttpURLConnection) new URL(endpoint).openConnection();
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(6000);
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            byte[] bytes = payload.toString().getBytes(StandardCharsets.UTF_8);
            conn.getOutputStream().write(bytes);
            int code = conn.getResponseCode();
            conn.disconnect();
            return code >= 200 && code < 300;
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean saveOrder(Context context, List<AppItem> orderedItems) {
        boolean allOk = true;
        for (int i = 0; i < orderedItems.size(); i++) {
            AppItem item = orderedItems.get(i);
            HttpURLConnection conn = null;
            try {
                String endpoint = "https://firestore.googleapis.com/v1/projects/inventory-a86f7/databases/(default)/documents/apps/"
                        + URLEncoder.encode(item.id, "UTF-8")
                        + "?updateMask.fieldPaths=order";
                JSONObject fields = new JSONObject();
                fields.put("order", new JSONObject().put("integerValue", String.valueOf(i)));
                JSONObject payload = new JSONObject();
                payload.put("fields", fields);

                conn = (HttpURLConnection) new URL(endpoint).openConnection();
                conn.setRequestMethod("PATCH");
                conn.setDoOutput(true);
                conn.setConnectTimeout(6000);
                conn.setReadTimeout(6000);
                conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                byte[] bytes = payload.toString().getBytes(StandardCharsets.UTF_8);
                conn.getOutputStream().write(bytes);
                int code = conn.getResponseCode();
                if (code < 200 || code >= 300) {
                    allOk = false;
                }
            } catch (Exception e) {
                allOk = false;
            } finally {
                if (conn != null) conn.disconnect();
            }
        }
        return allOk;
    }

    public static void clearIconCache(Context context) {
        File dir = new File(context.getCacheDir(), "app_icons");
        if (dir.exists() && dir.isDirectory()) {
            File[] files = dir.listFiles();
            if (files != null) {
                for (File f : files) {
                    //noinspection ResultOfMethodCallIgnored
                    f.delete();
                }
            }
        }
    }

    private static final long ICON_CACHE_TTL_MS = 12L * 60 * 60 * 1000;

    public static Bitmap loadIconBitmap(Context context, String appUrl) {
        return loadIconBitmap(context, appUrl, false);
    }

    public static Bitmap loadIconBitmap(Context context, String appUrl, boolean forceNetwork) {
        if (appUrl == null || appUrl.trim().isEmpty()) return null;
        File dir = new File(context.getCacheDir(), "app_icons");
        if (!dir.exists()) dir.mkdirs();

        String cacheName = Integer.toHexString(appUrl.hashCode()) + ".png";
        File cacheFile = new File(dir, cacheName);
        if (!forceNetwork && cacheFile.exists() && cacheFile.length() > 0) {
            boolean isFresh = (System.currentTimeMillis() - cacheFile.lastModified()) < ICON_CACHE_TTL_MS;
            if (isFresh) {
                Bitmap cached = BitmapFactory.decodeFile(cacheFile.getAbsolutePath());
                if (cached != null) return cached;
            }
        }

        List<String> candidates = buildIconCandidates(appUrl);
        Bitmap lowResBackup = null;

        for (String candidate : candidates) {
            boolean isFallbackService = candidate.contains("google.com/s2/favicons")
                    || candidate.contains("gstatic.com/faviconV2");
            Bitmap bmp = downloadBitmap(candidate, forceNetwork && !isFallbackService);
            if (bmp != null && bmp.getWidth() > 0 && bmp.getHeight() > 0) {
                if (isFallbackService && bmp.getWidth() <= 16) {
                    if (lowResBackup == null) lowResBackup = bmp;
                    continue;
                }
                Bitmap scaled = scaleBitmap(bmp, 128);
                saveBitmapToCache(scaled, cacheFile);
                return scaled;
            }
        }

        // 若標準路徑沒抓到高解析圖示，嘗試解析網頁 HTML 中的 <link rel="apple-touch-icon/icon">
        List<String> htmlIcons = scrapeHtmlIcons(appUrl);
        for (String iconUrl : htmlIcons) {
            Bitmap bmp = downloadBitmap(iconUrl, forceNetwork);
            if (bmp != null && bmp.getWidth() > 0 && bmp.getHeight() > 0) {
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
        // 若網路重抓失敗但有舊快取，仍回傳舊快取
        if (cacheFile.exists() && cacheFile.length() > 0) {
            return BitmapFactory.decodeFile(cacheFile.getAbsolutePath());
        }
        return null;
    }

    public static void refreshIconsInBackground(Context context, Runnable onDone) {
        new Thread(() -> {
            try {
                List<AppItem> items = fetchApps(context);
                if (!items.isEmpty()) {
                    java.util.concurrent.ExecutorService pool =
                            java.util.concurrent.Executors.newFixedThreadPool(Math.min(6, items.size()));
                    for (AppItem item : items) {
                        pool.submit(() -> loadIconBitmap(context, item.url, true));
                    }
                    pool.shutdown();
                    pool.awaitTermination(7, java.util.concurrent.TimeUnit.SECONDS);
                }
            } catch (Exception ignored) {
            } finally {
                if (onDone != null) {
                    onDone.run();
                }
            }
        }).start();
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

            // 1. 子路徑優先（例如 username.github.io/my-app）
            String path = uri.getPath();
            if (path != null && path.length() > 1) {
                String basePath = path.endsWith("/") ? path.substring(0, path.length() - 1) : path;
                if (basePath.matches(".*/[^/]+\\.[a-zA-Z0-9]+$")) {
                    basePath = basePath.replaceFirst("/[^/]+$", "");
                }
                if (!basePath.isEmpty() && !basePath.equals("/")) {
                    String subBase = origin + basePath;
                    urls.add(subBase + "/icon-192.png");
                    urls.add(subBase + "/icon-512.png");
                    urls.add(subBase + "/apple-touch-icon.png");
                    urls.add(subBase + "/icons/icon-192.png");
                    urls.add(subBase + "/icons/icon-512.png");
                    urls.add(subBase + "/icon.png");
                    urls.add(subBase + "/favicon.png");
                }
            }

            // 2. 優先直連網站根目錄自有高解析圖示（避免被 Google 舊快取覆蓋）
            urls.add(origin + "/icon-192.png");
            urls.add(origin + "/icon-512.png");
            urls.add(origin + "/apple-touch-icon.png");
            urls.add(origin + "/icons/icon-192.png");
            urls.add(origin + "/icons/icon-512.png");
            urls.add(origin + "/icon.png");
            urls.add(origin + "/favicon.png");

            // 3. Google FaviconV2 與 s2 高解析服務（適合 Google 等外部網站）
            String encodedUrl = URLEncoder.encode(fullUrl, "UTF-8");
            urls.add("https://t2.gstatic.com/faviconV2?client=SOCIAL&type=FAVICON&fallback_opts=TYPE,SIZE,URL&url="
                    + encodedUrl + "&size=128");
            urls.add("https://www.google.com/s2/favicons?domain_url=" + encodedUrl + "&sz=128");
            urls.add("https://www.google.com/s2/favicons?domain=" + URLEncoder.encode(host, "UTF-8") + "&sz=128");

            // 4. 傳統 favicon.ico 與 DuckDuckGo 備援
            urls.add(origin + "/favicon.ico");
            urls.add("https://icons.duckduckgo.com/ip3/" + URLEncoder.encode(host, "UTF-8") + ".ico");
        } catch (Exception ignored) {
        }
        return new ArrayList<>(urls);
    }

    private static List<String> scrapeHtmlIcons(String fullUrl) {
        List<String> found = new ArrayList<>();
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(fullUrl).openConnection();
            conn.setInstanceFollowRedirects(true);
            conn.setConnectTimeout(2500);
            conn.setReadTimeout(2500);
            conn.setRequestProperty("User-Agent", "Mozilla/5.0");
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) return found;

            StringBuilder sb = new StringBuilder();
            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                char[] buf = new char[4096];
                int read;
                int total = 0;
                while ((read = br.read(buf)) != -1 && total < 16384) {
                    sb.append(buf, 0, read);
                    total += read;
                }
            }

            String html = sb.toString();
            URI baseUri = new URI(fullUrl);
            Pattern linkPat = Pattern.compile("<link\\b[^>]*>", Pattern.CASE_INSENSITIVE);
            Pattern relPat = Pattern.compile("rel\\s*=\\s*[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE);
            Pattern hrefPat = Pattern.compile("href\\s*=\\s*[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE);

            Matcher m = linkPat.matcher(html);
            while (m.find()) {
                String tag = m.group();
                Matcher rm = relPat.matcher(tag);
                if (!rm.find()) continue;
                String rel = rm.group(1).toLowerCase();
                if (!rel.contains("icon")) continue;

                Matcher hm = hrefPat.matcher(tag);
                if (!hm.find()) continue;
                String href = hm.group(1).trim();
                if (href.isEmpty() || href.startsWith("data:") || href.toLowerCase().contains(".svg")) {
                    continue;
                }
                String resolved = baseUri.resolve(href).toString();
                if (rel.contains("apple-touch-icon")) {
                    found.add(0, resolved);
                } else {
                    found.add(resolved);
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (conn != null) conn.disconnect();
        }
        return found;
    }

    private static Bitmap downloadBitmap(String urlStr, boolean bustCache) {
        HttpURLConnection conn = null;
        try {
            String target = urlStr;
            if (bustCache) {
                target += (target.contains("?") ? "&" : "?") + "_=" + System.currentTimeMillis();
            }
            conn = (HttpURLConnection) new URL(target).openConnection();
            conn.setInstanceFollowRedirects(true);
            conn.setUseCaches(false);
            conn.setConnectTimeout(2500);
            conn.setReadTimeout(2500);
            conn.setRequestProperty("Cache-Control", "no-cache");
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
        if (!s.contains(".") && !s.contains("/") && !s.contains(":")) {
            return "https://" + s + ".com";
        }
        return "https://" + s;
    }
}
