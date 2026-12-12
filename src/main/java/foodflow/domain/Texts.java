package foodflow.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.util.Locale;

/** Small helpers shared across domain packages (SOLID SRP: validation, money scaling, and text matching). */
public final class Texts {

    private Texts() {
    }

    /** Ensures the given string is non-null and non-blank, returning its trimmed value. */
    public static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be empty.");
        }
        return value.trim();
    }

    /** Scales an amount to exactly two decimals. */
    public static BigDecimal money(BigDecimal value, String field) {
        if (value == null) {
            throw new IllegalArgumentException(field + " is required.");
        }
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Normalizes text for forgiving comparisons: case-insensitive and ignoring Turkish
     * diacritics, so "kadikoy", "KADIKOY" and "Kadıköy" are all equal.
     */
    public static String normalize(String value) {
        if (value == null) {
            return "";
        }
        String trimmed = value.trim();
        String replaced = trimmed.replace('İ', 'i').replace('ı', 'i');
        String lower = replaced.toLowerCase(Locale.ROOT);
        String decomposed = Normalizer.normalize(lower, Normalizer.Form.NFD);
        return decomposed.replaceAll("\\p{M}", "");
    }
}
