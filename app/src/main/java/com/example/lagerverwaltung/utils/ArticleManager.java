package com.example.lagerverwaltung.utils;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import com.example.lagerverwaltung.data.LagerFileManager;
import com.example.lagerverwaltung.ui.models.Article;
import com.example.lagerverwaltung.ui.models.MhdEntry;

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
        executor.execute(() -> {
            try {
                Context ctx = context.getApplicationContext();
                LagerFileManager.LagerData data = LagerFileManager.loadData(ctx);

                Article existingArt = null;
                for (Article a : data.articles) {
                    if (a.name != null && a.name.equalsIgnoreCase(name)) {
                        existingArt = a;
                        break;
                    }
                }

                if (existingArt != null) {
                    existingArt.menge += 1;
                    if (existingArt.mhdEntries == null) existingArt.mhdEntries = new ArrayList<>();
                    existingArt.mhdEntries.add(new MhdEntry(existingArt.mhdEntries.size() + 1, variant != null && !variant.isEmpty() ? variant : "Standard", "2025-12-31", 1, lagerort));
                } else {
                    List<MhdEntry> mhdList = new ArrayList<>();
                    mhdList.add(new MhdEntry(1, variant != null && !variant.isEmpty() ? variant : "Standard", "2025-12-31", 1, lagerort));
                    Article newArt = new Article(System.currentTimeMillis(), name, category != null && !category.isEmpty() ? category : "Unsortiert", imageUrl, 1, null, false, new ArrayList<>());
                    newArt.mhdEntries = mhdList;
                    data.articles.add(newArt);

                    if (!data.categories.contains(newArt.category)) {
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
