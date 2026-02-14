package com.educode.educodeApi.utils;

public final class TextUtils {
    private static final String ELLIPSIS = "…";

    private TextUtils() {}

    public static String ellipsize(String s, int limit) {
        return ellipsize(s, limit, ELLIPSIS);
    }

    public static String ellipsize(String s, int limit, String ellipsis) {
        if (s == null) return null;
        if (limit <= 0) return "";
        if (s.length() <= limit) return s;
        int take = limit - ellipsis.length();
        if (take <= 0) return ellipsis.substring(0, Math.min(ellipsis.length(), limit));
        return s.substring(0, take) + ellipsis;
    }
}

