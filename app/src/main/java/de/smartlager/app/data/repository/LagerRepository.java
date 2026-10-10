package de.smartlager.app.data.repository;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import de.smartlager.app.LagerApp;
import de.smartlager.app.data.storage.LagerFileStore;
import de.smartlager.app.model.Article;
import de.smartlager.app.model.LagerData;

import java.util.ArrayList;
import java.util.List;

/**
 * Repository layer backed by the custom .lager binary file format.
 */
public class LagerRepository {

    public interface Callback<T> {
        void onResult(T result);
        void onError(String message);
    }

    private static final Handler mainHandler = new Handler(Looper.getMainLooper());

    private static Context getContext() {
        return LagerApp.getContext();
    }

    public static void fetchAllArticles(Callback<List<Article>> callback) {
        new Thread(() -> {
            try {
                Context ctx = getContext();
                LagerData data = LagerFileStore.loadData(ctx);
                List<Article> articles = data.articles != null ? data.articles : new ArrayList<>();
                mainHandler.post(() -> callback.onResult(articles));
            } catch (Exception e) {
                mainHandler.post(() -> callback.onError("Fehler beim Laden: " + e.getMessage()));
            }
        }).start();
    }

    public static void fetchCategories(Callback<List<String>> callback) {
        new Thread(() -> {
            try {
                Context ctx = getContext();
                LagerData data = LagerFileStore.loadData(ctx);
                List<String> categories = data.categories != null ? data.categories : new ArrayList<>();
                mainHandler.post(() -> callback.onResult(categories));
            } catch (Exception e) {
                mainHandler.post(() -> callback.onError("Fehler beim Laden: " + e.getMessage()));
            }
        }).start();
    }

    public static void fetchAllLagerorte(Callback<List<String[]>> callback) {
        new Thread(() -> {
            try {
                Context ctx = getContext();
                LagerData data = LagerFileStore.loadData(ctx);
                List<String[]> result = new ArrayList<>();
                if (data.lagerorte != null) {
                    for (int i = 0; i < data.lagerorte.size(); i++) {
                        String[] l = data.lagerorte.get(i);
                        result.add(new String[]{String.valueOf(i), l[0], l.length > 1 ? l[1] : ""});
                    }
                }
                mainHandler.post(() -> callback.onResult(result));
            } catch (Exception e) {
                mainHandler.post(() -> callback.onError("Fehler: " + e.getMessage()));
            }
        }).start();
    }

    public static void upsertLagerort(String name, String barcode, long existingId, Callback<Void> cb) {
        new Thread(() -> {
            try {
                Context ctx = getContext();
                LagerData data = LagerFileStore.loadData(ctx);
                if (data.lagerorte == null) data.lagerorte = new ArrayList<>();

                if (existingId >= 0 && existingId < data.lagerorte.size()) {
                    String[] l = data.lagerorte.get((int) existingId);
                    l[0] = name;
                    l[1] = barcode;
                } else {
                    data.lagerorte.add(new String[]{name, barcode});
                }

                LagerFileStore.saveData(ctx, data.articles, data.lagerorte, data.categories);
                LagerFileStore.logAction(ctx, "Lagerort gespeichert", name);
                mainHandler.post(() -> cb.onResult(null));
            } catch (Exception e) {
                mainHandler.post(() -> cb.onError(e.getMessage()));
            }
        }).start();
    }

    public static void fetchLagerortNames(Callback<List<String>> callback) {
        new Thread(() -> {
            try {
                Context ctx = getContext();
                LagerData data = LagerFileStore.loadData(ctx);
                List<String> names = new ArrayList<>();
                if (data.lagerorte != null) {
                    for (String[] l : data.lagerorte) {
                        if (l != null && l.length > 0 && !l[0].isEmpty()) {
                            names.add(l[0]);
                        }
                    }
                }
                mainHandler.post(() -> callback.onResult(names));
            } catch (Exception e) {
                mainHandler.post(() -> callback.onError(e.getMessage()));
            }
        }).start();
    }

    public static void findLagerortByBarcode(String barcode, Callback<String> cb) {
        new Thread(() -> {
            try {
                Context ctx = getContext();
                LagerData data = LagerFileStore.loadData(ctx);
                String foundName = null;
                if (data.lagerorte != null) {
                    for (String[] l : data.lagerorte) {
                        if (l.length > 1 && l[1] != null && l[1].equals(barcode)) {
                            foundName = l[0];
                            break;
                        }
                    }
                }
                final String res = foundName;
                mainHandler.post(() -> cb.onResult(res));
            } catch (Exception e) {
                mainHandler.post(() -> cb.onError(e.getMessage()));
            }
        }).start();
    }
}
