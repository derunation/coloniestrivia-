package com.derunation.coloniestrivia.client;

import java.lang.reflect.Method;

/**
 * Soft integration with Just Enough Characters 5.x, mirroring the stock view's search behavior.
 * Match.contains(name, query) handles full pinyin, initials and configured fuzzy rules; plain
 * substring matching remains available when JEC is absent or its API changes.
 */
public final class PinyinSearch {
    private PinyinSearch() {
    }

    public static boolean matches(String name, String itemId, String query) {
        if (query == null || query.isEmpty()) {
            return true;
        }
        if (name != null && name.toLowerCase(java.util.Locale.ROOT).contains(query)) {
            return true;
        }
        if (itemId != null && itemId.contains(query)) {
            return true;
        }
        return JecSearch.contains(name == null ? "" : name, query);
    }

    private static final class JecSearch {
        private static boolean resolved;
        private static Method contains;

        private static boolean contains(String text, String query) {
            if (!resolved) {
                resolved = true;
                try {
                    Class<?> match = Class.forName("me.towdium.jecharacters.utils.Match");
                    contains = match.getMethod("contains", String.class, CharSequence.class);
                } catch (Throwable ignored) {
                    contains = null;
                }
            }
            if (contains == null) {
                return false;
            }
            try {
                Object result = contains.invoke(null, text, query);
                return result instanceof Boolean matched && matched;
            } catch (Throwable ignored) {
                contains = null;
                return false;
            }
        }
    }
}
