package de.smartlager.app.data.repository;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import de.smartlager.app.data.storage.LagerFileStore;
import de.smartlager.app.model.Article;
import de.smartlager.app.model.LagerData;
import de.smartlager.app.model.MhdEntry;
import de.smartlager.app.utils.BarcodeUtils;
import de.smartlager.app.utils.ProductCategory;

import java.util.ArrayList;
import java.util.List;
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
        createComplete(context, barcode, name, variant, category, imageUrl, lagerort, 1, "", callback);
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
        createComplete(context, barcode, name, variant, category, imageUrl, lagerort, qty, "", callback);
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

    public static void createComplete(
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
                String cleanName = name == null ? "" : name.trim();
                if (cleanName.isEmpty()) {
                    mainHandler.post(() -> {
                        if (callback != null) callback.onError("Artikelname darf nicht leer sein");
                    });
                    return;
                }

                Context ctx = context.getApplicationContext();
                LagerData data = LagerFileStore.loadData(ctx);
                boolean categoryMissing = category == null || category.trim().isEmpty() || category.equalsIgnoreCase("Unsortiert");
                String normalizedCategory = categoryMissing
                    ? ProductCategory.suggest(category, cleanName, java.util.Collections.emptyList(), data.articles, data.categories)
                    : ProductCategory.display(category);

                String cleanBarcode = BarcodeUtils.normalize(barcode);
                String cleanVariant = variant != null && !variant.trim().isEmpty() ? variant.trim() : "Standard";
                String cleanLagerort = lagerort != null ? lagerort.trim() : "";
                String cleanMhd = MhdEntry.formatMhd(mhd);

                Article existingArt = null;
                for (Article a : data.articles) {
                    if ((!cleanBarcode.isEmpty() && (BarcodeUtils.matches(a.barcode, cleanBarcode) || hasBarcode(a, cleanBarcode))) ||
                        BarcodeUtils.normalizeProductName(a.name).equals(BarcodeUtils.normalizeProductName(cleanName))) {
                        existingArt = a;
                        break;
                    }
                }

                int addQty = Math.max(1, qty);

                if (existingArt != null) {
                    existingArt.category = ProductCategory.display(existingArt.category);
                    if ((existingArt.barcode == null || existingArt.barcode.isEmpty()) && !cleanBarcode.isEmpty()) {
                        existingArt.barcode = cleanBarcode;
                    }
                    if ((existingArt.imageUrl == null || existingArt.imageUrl.isEmpty()) && imageUrl != null && !imageUrl.trim().isEmpty()) {
                        existingArt.imageUrl = imageUrl.trim();
                    }
                    existingArt.menge += addQty;
                    if (existingArt.mhdEntries == null) existingArt.mhdEntries = new ArrayList<>();
                    existingArt.mhdEntries.add(new MhdEntry(
                        LagerFileStore.nextMhdEntryId(existingArt),
                        cleanVariant,
                        cleanMhd,
                        addQty,
                        cleanLagerort,
                        cleanBarcode
                    ));
                } else {
                    List<MhdEntry> mhdList = new ArrayList<>();
                    mhdList.add(new MhdEntry(1, cleanVariant, cleanMhd, addQty, cleanLagerort, cleanBarcode));
                    Article newArt = new Article(
                        LagerFileStore.nextArticleId(data),
                        cleanName,
                        normalizedCategory,
                        imageUrl != null ? imageUrl.trim() : "",
                        addQty,
                        null,
                        false,
                        new ArrayList<>()
                    );
                    newArt.barcode = cleanBarcode;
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

                if (!cleanLagerort.isEmpty()) {
                    boolean loFound = false;
                    for (String[] l : data.lagerorte) {
                        if (l != null && l.length > 0 && l[0].equalsIgnoreCase(cleanLagerort)) {
                            loFound = true;
                            break;
                        }
                    }
                    if (!loFound) {
                        data.lagerorte.add(new String[]{cleanLagerort, ""});
                    }
                }

                LagerFileStore.saveDataWithLog(
                    ctx,
                    data,
                    "Artikel angelegt",
                    cleanName + (!cleanVariant.equals("Standard") ? " (" + cleanVariant + ")" : "") + " · " + addQty + "x"
                );

                mainHandler.post(() -> {
                    if (callback != null) callback.onSuccess("Artikel erfolgreich gespeichert");
                });
            } catch (Exception e) {
                mainHandler.post(() -> {
                    if (callback != null) callback.onError("Fehler beim Speichern: " + e.getMessage());
                });
            }
        });
    }

    private static boolean hasBarcode(Article article, String barcode) {
        if (article.mhdEntries == null || barcode == null || barcode.isEmpty()) return false;
        for (MhdEntry entry : article.mhdEntries) {
            if (BarcodeUtils.matches(entry.barcode, barcode)) return true;
        }
        return false;
    }
}
