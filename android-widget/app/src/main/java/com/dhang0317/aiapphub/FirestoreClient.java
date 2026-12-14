package com.dhang0317.aiapphub;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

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
