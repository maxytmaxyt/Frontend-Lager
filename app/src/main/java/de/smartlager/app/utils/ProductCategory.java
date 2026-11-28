package de.smartlager.app.utils;

import de.smartlager.app.model.Article;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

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
        if (containsAny(combined, "sweet snack", "snack", "chocolate", "candy", "confectionery", "sweets", "süßigkeit", "suessigkeit", "süßware", "suessware", "chips", "crisps")) {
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

    public static String suggest(String category, String productName, List<String> taxonomyTags,
                                 List<Article> existingArticles, List<String> existingCategories) {
        String normalizedName = normalizeProductName(productName);
        String normalizedCategory = normalize(category, "", taxonomyTags == null
            ? new String[0] : taxonomyTags.toArray(new String[0]));

        if (existingArticles != null && !normalizedName.isEmpty()) {
            for (Article article : existingArticles) {
                if (article != null && normalizeProductName(article.name).equals(normalizedName) && isUsable(article.category)) {
                    return article.category.trim();
                }
            }
        }

        Set<String> candidates = new LinkedHashSet<>();
        if (existingCategories != null) {
            for (String existing : existingCategories) {
                if (isUsable(existing)) candidates.add(existing.trim());
            }
        }
        if (existingArticles != null) {
            for (Article article : existingArticles) {
                if (article != null && isUsable(article.category)) candidates.add(article.category.trim());
            }
        }

        for (String candidate : candidates) {
            if (normalize(candidate, "").equalsIgnoreCase(normalizedCategory)) return candidate;
        }

        String bestCategory = null;
        double bestScore = 0.55;
        double secondBestScore = 0;
        if (existingArticles != null && !normalizedName.isEmpty()) {
            for (Article article : existingArticles) {
                if (article == null || !isUsable(article.category)) continue;
                double score = tokenSimilarity(normalizedName, normalizeProductName(article.name));
                if (score > bestScore) {
                    secondBestScore = bestScore;
                    bestScore = score;
                    bestCategory = article.category.trim();
                } else if (score > secondBestScore) {
                    secondBestScore = score;
                }
            }
        }
        if (bestCategory != null && (secondBestScore == 0 || bestScore - secondBestScore >= 0.15)) {
            return bestCategory;
        }

        return normalize(category, productName, taxonomyTags == null
            ? new String[0] : taxonomyTags.toArray(new String[0]));
    }

    public static String display(String category) {
        return normalize(category, "");
    }

    private static boolean isUsable(String category) {
        return category != null && !category.trim().isEmpty() && !category.equalsIgnoreCase("Unsortiert");
    }

    private static String normalizeProductName(String name) {
        if (name == null) return "";
        return name.toLowerCase(Locale.ROOT)
            .replaceAll("\\b\\d+(?:[.,]\\d+)?\\s*(?:kg|g|mg|ml|l|cl)\\b", " ")
            .replaceAll("[^\\p{L}\\p{N}]+", " ").trim().replaceAll("\\s+", " ");
    }

    private static double tokenSimilarity(String first, String second) {
        if (first.isEmpty() || second.isEmpty()) return 0;
        Set<String> firstTokens = new LinkedHashSet<>(Arrays.asList(first.split(" ")));
        Set<String> secondTokens = new LinkedHashSet<>(Arrays.asList(second.split(" ")));
        Set<String> intersection = new LinkedHashSet<>(firstTokens);
        intersection.retainAll(secondTokens);
        Set<String> union = new LinkedHashSet<>(firstTokens);
        union.addAll(secondTokens);
        return union.isEmpty() ? 0 : (double) intersection.size() / union.size();
    }

    private static boolean containsAny(String value, String... terms) {
        for (String term : terms) {
            if (value.contains(term)) return true;
        }
        return false;
    }
}