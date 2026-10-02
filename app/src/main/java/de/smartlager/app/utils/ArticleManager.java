package de.smartlager.app.utils;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import de.smartlager.app.data.LagerFileManager;
import de.smartlager.app.ui.models.Article;
import de.smartlager.app.ui.models.MhdEntry;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ArticleManager {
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
        executor.execute(() -> {
            try {
                Context ctx = context.getApplicationContext();
                LagerFileManager.LagerData data = LagerFileManager.loadData(ctx);

                Article existingArt = null;
                for (Article a : data.articles) {
                    if ((a.barcode != null && !a.barcode.isEmpty() && a.barcode.equalsIgnoreCase(barcode)) ||
                        (a.name != null && a.name.equalsIgnoreCase(name))) {
                        existingArt = a;
                        break;
                    }
                }

                int addQty = qty > 0 ? qty : 1;

                if (existingArt != null) {
                    if (existingArt.barcode == null || existingArt.barcode.isEmpty()) {
                        existingArt.barcode = barcode;
                    }
                    existingArt.menge += addQty;
                    if (existingArt.mhdEntries == null) existingArt.mhdEntries = new ArrayList<>();
                    existingArt.mhdEntries.add(new MhdEntry(existingArt.mhdEntries.size() + 1, variant != null && !variant.isEmpty() ? variant : "Standard", "2025-12-31", addQty, lagerort));
                } else {
                    List<MhdEntry> mhdList = new ArrayList<>();
                    mhdList.add(new MhdEntry(1, variant != null && !variant.isEmpty() ? variant : "Standard", "2025-12-31", addQty, lagerort));
                    Article newArt = new Article(System.currentTimeMillis(), name, category != null && !category.isEmpty() ? category : "Unsortiert", imageUrl, addQty, null, false, new ArrayList<>());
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

                LagerFileManager.saveData(ctx, data.articles, data.lagerorte, data.categories);
                LagerFileManager.logAction(ctx, "Artikel angelegt", name + (variant != null && !variant.isEmpty() ? " (" + variant + ")" : ""));
                
                mainHandler.post(() -> callback.onSuccess("Artikel erfolgreich in .lager gespeichert"));
            } catch (Exception e) {
                mainHandler.post(() -> callback.onError("Fehler beim Speichern: " + e.getMessage()));
            }
        });
    }
}

