package com.personal.smartpark.service;

import java.util.Locale;

/** Central input clean-up so uniqueness checks and DB constraints see the same values. */
final class InputNormalizer {

    private InputNormalizer() {
    }

    static String email(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    static String text(String value) {
        return value == null ? null : value.trim();
    }

    static String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String t = value.trim();
        return t.isEmpty() ? null : t;
    }

    /** Employee IDs, slot codes: trimmed and upper-cased. */
    static String code(String value) {
        return value == null ? null : value.trim().toUpperCase(Locale.ROOT);
    }

    /** "pb 11-ab 1234" -> "PB11AB1234". Spaces and dashes are presentation only. */
    static String plate(String value) {
        return value == null ? null : value.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
    }

    /** Escapes LIKE wildcards in user input and wraps it as a contains-match, lower-cased. */
    static String likeTerm(String search) {
        String t = blankToNull(search);
        if (t == null) {
            return null;
        }
        String escaped = t.toLowerCase(Locale.ROOT).replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return "%" + escaped + "%";
    }
}
