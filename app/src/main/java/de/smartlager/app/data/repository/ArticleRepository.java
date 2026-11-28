package de.smartlager.app.data.repository;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import de.smartlager.app.data.storage.LagerFileStore;
import de.smartlager.app.model.Article;
import de.smartlager.app.model.LagerData;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ArticleRepository {
    private static final ExecutorService executor = Executors.newSingleThreadExecutor();
    private static final Handler mainHandler = new Handler(Looper.getMainLooper());

    public interface Callback {
        void onSuccess(String response);
        void onError(String message);
    }

    public static void updateArticle(final Context context, long id, String name, String category, String imageUrl, final Callback callback) {
        updateArticle(context, id, name, category, imageUrl, -1, callback);
    }

    public static void updateArticle(final Context context, long id, String name, String category, String imageUrl, int minStock, final Callback callback) {
        executor.execute(() -> {
            try {
                Context ctx = context.getApplicationContext();
                LagerData data = LagerFileStore.loadData(ctx);

                boolean found = false;
                String cleanName = name == null ? "" : name.trim();
                String cleanCategory = category == null || category.trim().isEmpty() ? "Unsortiert" : category.trim();
                String cleanImage = imageUrl == null ? "" : imageUrl.trim();

                for (Article a : data.articles) {
                    if (a.id == id) {
                        if (!cleanName.isEmpty()) a.name = cleanName;
                        a.category = cleanCategory;
                        a.imageUrl = cleanImage;
                        if (minStock >= 0) {
                            a.minStock = minStock;
                        }
                        found = true;
                        break;
                    }
                }

                if (!found) {
                    mainHandler.post(() -> {
                        if (callback != null) callback.onError("Artikel nicht gefunden");
                    });
                    return;
                }

                boolean catExists = false;
                for (String c : data.categories) {
                    if (c != null && c.equalsIgnoreCase(cleanCategory)) {
                        catExists = true;
                        break;
                    }
                }
                if (!catExists) {
                    data.categories.add(cleanCategory);
                }

                LagerFileStore.saveDataWithLog(ctx, data, "Artikel bearbeitet", cleanName);
                mainHandler.post(() -> {
                    if (callback != null) callback.onSuccess("Artikel gespeichert");
                });
            } catch (Exception e) {
                mainHandler.post(() -> {
                    if (callback != null) callback.onError("Fehler beim Bearbeiten: " + e.getMessage());
                });
            }
        });
    }

    public static void deleteArticle(final Context context, long id, boolean force, final Callback callback) {
        executor.execute(() -> {
            try {
                Context ctx = context.getApplicationContext();
                LagerData data = LagerFileStore.loadData(ctx);

                Article target = null;
                for (Article a : data.articles) {
                    if (a.id == id) {
                        target = a;
                        break;
                    }
                }

                if (target != null) {
                    data.articles.remove(target);
                    LagerFileStore.saveDataWithLog(ctx, data, "Artikel gelöscht", target.name);
                    mainHandler.post(() -> {
                        if (callback != null) callback.onSuccess("Artikel gelöscht");
                    });
                } else {
                    mainHandler.post(() -> {
                        if (callback != null) callback.onError("Artikel nicht gefunden");
                    });
                }
            } catch (Exception e) {
                mainHandler.post(() -> {
                    if (callback != null) callback.onError("Fehler beim Löschen: " + e.getMessage());
                });
            }
        });
    }
}
