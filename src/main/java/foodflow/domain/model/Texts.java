package foodflow.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.util.Locale;

final class Texts {

    private Texts() {
    }

    static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be empty.");
        }
        return value.trim();
    }

    static BigDecimal money(BigDecimal value, String field) {
        if (value == null) {
            throw new IllegalArgumentException(field + " is required.");
        }
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    static String normalize(String value) {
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
