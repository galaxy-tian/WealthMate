package com.example.advisor.common.util;

import java.util.Locale;

/** Free-text list filters only. IDs used by actions and fixed options stay exact. */
public final class SearchText {
    private SearchText() {}

    /** MyBatis-Plus adds the two outer % signs. Escape only the user's literal text for MySQL LIKE. */
    public static String likeLiteral(String text) {
        return text == null ? null : text.strip().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    public static boolean matches(String keyword, String... fields) {
        if (keyword == null || keyword.isBlank()) return true;
        String part = keyword.strip().toLowerCase(Locale.ROOT);
        for (String field : fields) {
            if (field != null && field.toLowerCase(Locale.ROOT).contains(part)) return true;
        }
        return false;
    }
}
