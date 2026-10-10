package de.smartlager.app.data.repository;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import de.smartlager.app.data.storage.LagerFileStore;
import de.smartlager.app.model.Article;
import de.smartlager.app.model.LagerData;
import de.smartlager.app.model.MhdEntry;
import de.smartlager.app.utils.ProductCategory;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ArticleCreator {
    public interface ArticleCallback {
        void onSuccess(String message);
        void onError(String message);
    }

    private static final ExecutorService executor = Executors.newSingleThreadExecutor();
    private static final Handler mainHandler = new Handler(Looper.getMainLooper());

    public static void createComplete(
        final Context context,
        final String barcode,
        final String name,
        final String variant,
        final String category,
        final String imageUrl,
        final String lagerort,
        final ArticleCallback callback
    ) {
        createComplete(context, barcode, name, variant, category, imageUrl, lagerort, 1, callback);
    }

    public static void createComplete(
        final Context context,
        final String barcode,
        final String name,
        final String variant,
        final String category,
        final String imageUrl,
        final String lagerort,
        final int qty,
        final ArticleCallback callback
    ) {
        createComplete(context, barcode, name, variant, category, imageUrl, lagerort, qty, "2025-12-31", callback);
    }

    public static void createManual(
        final Context context,
        final String name,
        final String variant,
        final String category,
        final String lagerort,
        final int qty,
        final ArticleCallback callback
    ) {
        createComplete(context, null, name, variant, category, "", lagerort, qty, "", callback);
    }

    private static void createComplete(
        final Context context,
        final String barcode,
        final String name,
        final String variant,
        final String category,
        final String imageUrl,
        final String lagerort,
        final int qty,
        final String mhd,
        final ArticleCallback callback
    ) {
        executor.execute(() -> {
            try {
                Context ctx = context.getApplicationContext();
                LagerData data = LagerFileStore.loadData(ctx);
                boolean categoryMissing = category == null || category.trim().isEmpty() || category.equalsIgnoreCase("Unsortiert");
                String normalizedCategory = categoryMissing
                    ? ProductCategory.suggest(category, name, java.util.Collections.emptyList(), data.articles, data.categories)
                    : ProductCategory.display(category);

                Article existingArt = null;
                for (Article a : data.articles) {
                    if (barcodeMatches(a.barcode, barcode) || hasBarcode(a, barcode) ||
                        normalizeProductName(a.name).equals(normalizeProductName(name))) {
                        existingArt = a;
                        break;
                    }
                }

                int addQty = qty > 0 ? qty : 1;

                if (existingArt != null) {
                    existingArt.category = ProductCategory.display(existingArt.category);
                    if (existingArt.barcode == null || existingArt.barcode.isEmpty()) {
                        existingArt.barcode = barcode;
                    }
                    existingArt.menge += addQty;
                    if (existingArt.mhdEntries == null) existingArt.mhdEntries = new ArrayList<>();
                    existingArt.mhdEntries.add(new MhdEntry(existingArt.mhdEntries.size() + 1, variant != null && !variant.isEmpty() ? variant : "Standard", mhd, addQty, lagerort, barcode));
                } else {
                    List<MhdEntry> mhdList = new ArrayList<>();
                    mhdList.add(new MhdEntry(1, variant != null && !variant.isEmpty() ? variant : "Standard", mhd, addQty, lagerort, barcode));
                    Article newArt = new Article(System.currentTimeMillis(), name, normalizedCategory, imageUrl, addQty, null, false, new ArrayList<>());
                    newArt.barcode = barcode;
                    newArt.mhdEntries = mhdList;
                    data.articles.add(newArt);

                    boolean catFound = false;
                    for (String c : data.categories) {
                        if (c.equalsIgnoreCase(newArt.category)) {
                            catFound = true;
                            break;
                        }
                    }
                    if (!catFound) {
                        data.categories.add(newArt.category);
                    }
                }

                if (lagerort != null && !lagerort.isEmpty()) {
                    boolean loFound = false;
                    for (String[] l : data.lagerorte) {
                        if (l[0].equalsIgnoreCase(lagerort)) {
                            loFound = true;
                            break;
                        }
                    }
                    if (!loFound) {
                        data.lagerorte.add(new String[]{lagerort, barcode});
                    }
                }

                LagerFileStore.saveData(ctx, data.articles, data.lagerorte, data.categories);
                LagerFileStore.logAction(ctx, "Artikel angelegt", name + (variant != null && !variant.isEmpty() ? " (" + variant + ")" : ""));

                mainHandler.post(() -> callback.onSuccess("Artikel erfolgreich in .lager gespeichert"));
            } catch (Exception e) {
                mainHandler.post(() -> callback.onError("Fehler beim Speichern: " + e.getMessage()));
            }
        });
    }

    private static boolean hasBarcode(Article article, String barcode) {
        if (article.mhdEntries == null) return false;
        for (MhdEntry entry : article.mhdEntries) {
            if (barcodeMatches(entry.barcode, barcode)) return true;
        }
        return false;
    }

    private static boolean barcodeMatches(String first, String second) {
        if (first == null || second == null) return false;
        String a = first.trim().replaceAll("[\\s-]", "");
        String b = second.trim().replaceAll("[\\s-]", "");
        if (a.isEmpty() || b.isEmpty()) return false;
        return a.equalsIgnoreCase(b) ||
            (a.length() == 13 && a.charAt(0) == '0' && a.substring(1).equals(b)) ||
            (b.length() == 13 && b.charAt(0) == '0' && b.substring(1).equals(a));
    }

    private static String normalizeProductName(String name) {
        if (name == null) return "";
        return name.toLowerCase(Locale.ROOT)
            .replaceAll("(?i)\\b\\d+(?:[.,]\\d+)?\\s*(?:kg|g|mg|ml|l|cl)\\b", " ")
            .replaceAll("[^\\p{L}\\p{N}]+", " ").trim().replaceAll("\\s+", " ");
    }
}
