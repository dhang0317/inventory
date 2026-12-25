package com.dhang0317.aiapphub;

public class AppItem {
    public final String id;
    public final String name;
    public final String url;
    public final String category;
    public final String note;
    public final Double order;
    public final Integer slot;
    public final long createdAt;

    public AppItem(String id, String name, String url, String category, String note, Double order, Integer slot, long createdAt) {
        this.id = id;
        this.name = name;
        this.url = url;
        this.category = category;
        this.note = note;
        this.order = order;
        this.slot = slot;
        this.createdAt = createdAt;
    }

    public String getSubtitle() {
        StringBuilder sb = new StringBuilder();
        if (category != null && !category.isEmpty()) {
            sb.append(category);
        }
        if (note != null && !note.isEmpty()) {
            if (sb.length() > 0) sb.append(" · ");
            sb.append(note);
        }
        String domain = shortDomain(url);
        if (!domain.isEmpty()) {
            if (sb.length() > 0) sb.append(" · ");
            sb.append(domain);
        }
        return sb.toString();
    }

    public String getBadgeLetter() {
        if (name == null || name.trim().isEmpty()) return "A";
        return name.trim().substring(0, 1).toUpperCase();
    }

    private static String shortDomain(String rawUrl) {
        if (rawUrl == null) return "";
        String s = rawUrl.replaceFirst("^https?://", "").replaceFirst("^www\\.", "");
        int slash = s.indexOf('/');
        return slash > 0 ? s.substring(0, slash) : s;
    }
}
