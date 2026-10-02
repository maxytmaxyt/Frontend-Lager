package de.smartlager.app.utils;

import java.util.Locale;

public final class ProductCategory {
    private ProductCategory() {}

    public static String normalize(String category, String productName) {
        return normalize(category, productName, new String[0]);
    }

    public static String normalize(String category, String productName, String... taxonomyTags) {
        StringBuilder text = new StringBuilder(category == null ? "" : category);
        text.append(' ').append(productName == null ? "" : productName);
        if (taxonomyTags != null) {
            for (String tag : taxonomyTags) {
                if (tag != null) text.append(' ').append(tag.replace(':', ' ').replace('-', ' '));
            }
        }
        String combined = text.toString().toLowerCase(Locale.ROOT);
        if (combined.contains("nudel") || combined.contains("noodle") || combined.contains("pasta") ||
            combined.contains("hartweizen") || combined.contains("durum wheat") || combined.contains("teigwaren") ||
            combined.contains("maccheroni") || combined.contains("spaghetti") || combined.contains("farfalle") ||
            combined.contains("fusilli") || combined.contains("rigatoni") || combined.contains("penne")) {
            return "Nudeln";
        }
        if (containsAny(combined, "sweet snack", "snack", "chocolate", "candy", "confectionery", "sweets", "chips", "crisps")) {
            return "Süßigkeiten & Snacks";
        }
        if (containsAny(combined, "beverage", "drink", "juice", "soda", "water", "getränk")) return "Getränke";
        if (containsAny(combined, "frozen", "tiefkühl")) return "Tiefkühlkost";
        if (containsAny(combined, "cosmetic", "beauty", "personal care", "drogerie")) return "Drogerie & Kosmetik";
        if (containsAny(combined, "cleaning", "detergent", "household", "haushalt", "reinigungsmittel")) return "Haushalt & Reinigung";
        if (containsAny(combined, "electronics", "electronic device", "elektronik")) return "Elektronik & Technik";
        if (containsAny(combined, "clothing", "apparel", "textile", "kleidung")) return "Kleidung & Textilien";
        if (containsAny(combined, "food", "foods", "lebensmittel")) return "Lebensmittel (Grundnahrungsmittel)";
        return category == null || category.trim().isEmpty() ? "Unsortiert" : category.trim();
    }

    private static boolean containsAny(String value, String... terms) {
        for (String term : terms) {
            if (value.contains(term)) return true;
        }
        return false;
    }
}