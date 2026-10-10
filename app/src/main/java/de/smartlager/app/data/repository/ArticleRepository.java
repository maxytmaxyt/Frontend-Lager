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
        executor.execute(() -> {
            try {
                Context ctx = context.getApplicationContext();
                LagerData data = LagerFileStore.loadData(ctx);

                for (Article a : data.articles) {
                    if (a.id == id) {
                        a.name = name;
                        a.category = category;
                        a.imageUrl = imageUrl;
                        break;
                    }
                }

                LagerFileStore.saveData(ctx, data.articles, data.lagerorte, data.categories);
                LagerFileStore.logAction(ctx, "Artikel bearbeitet", name);
                mainHandler.post(() -> callback.onSuccess("Artikel gespeichert"));
            } catch (Exception e) {
                mainHandler.post(() -> callback.onError("Fehler beim Bearbeiten: " + e.getMessage()));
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
                    LagerFileStore.saveData(ctx, data.articles, data.lagerorte, data.categories);
                    LagerFileStore.logAction(ctx, "Artikel gelöscht", target.name);
                    mainHandler.post(() -> callback.onSuccess("Artikel gelöscht"));
                } else {
                    mainHandler.post(() -> callback.onError("Artikel nicht gefunden"));
                }
            } catch (Exception e) {
                mainHandler.post(() -> callback.onError("Fehler beim Löschen: " + e.getMessage()));
            }
        });
    }
}
