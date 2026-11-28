package de.smartlager.app.utils;

import java.util.Locale;

/**
 * Shared helpers for normalizing and comparing product barcodes (including UPC-A / EAN-13 leading-zero equivalence).
 */
public final class BarcodeUtils {
    private BarcodeUtils() {}

    public static String normalize(String barcode) {
        if (barcode == null) return "";
        return barcode.trim().replaceAll("[\\s-]", "");
    }

    public static boolean matches(String first, String second) {
        String a = normalize(first);
        String b = normalize(second);
        if (a.isEmpty() || b.isEmpty()) return false;
        if (a.equalsIgnoreCase(b)) return true;
        return (a.length() == 13 && a.charAt(0) == '0' && a.substring(1).equalsIgnoreCase(b)) ||
               (b.length() == 13 && b.charAt(0) == '0' && b.substring(1).equalsIgnoreCase(a));
    }

    public static String normalizeProductName(String name) {
        if (name == null) return "";
        return name.toLowerCase(Locale.ROOT)
            .replaceAll("(?i)\\b\\d+(?:[.,]\\d+)?\\s*(?:kg|g|mg|ml|l|cl)\\b", " ")
            .replaceAll("[^\\p{L}\\p{N}]+", " ")
            .trim()
            .replaceAll("\\s+", " ");
    }
}
