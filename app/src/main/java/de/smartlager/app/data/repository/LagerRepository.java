package de.smartlager.app.data.repository;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import de.smartlager.app.LagerApp;
import de.smartlager.app.data.storage.LagerFileStore;
import de.smartlager.app.model.Article;
import de.smartlager.app.model.LagerData;
import de.smartlager.app.utils.BarcodeUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Repository layer backed by the custom .lager binary file format.
 */
public class LagerRepository {

    public interface Callback<T> {
        void onResult(T result);
        void onError(String message);
    }

    private static final ExecutorService executor = Executors.newSingleThreadExecutor();
    private static final Handler mainHandler = new Handler(Looper.getMainLooper());

    private static Context getContext() {
        return LagerApp.getContext();
    }

    public static void fetchAllArticles(Callback<List<Article>> callback) {
        executor.execute(() -> {
            try {
                Context ctx = getContext();
                LagerData data = LagerFileStore.loadData(ctx);
                List<Article> articles = data.articles != null ? data.articles : new ArrayList<>();
                mainHandler.post(() -> {
                    if (callback != null) callback.onResult(articles);
                });
            } catch (Exception e) {
                mainHandler.post(() -> {
                    if (callback != null) callback.onError("Fehler beim Laden: " + e.getMessage());
                });
            }
        });
    }

    public static void fetchCategories(Callback<List<String>> callback) {
        executor.execute(() -> {
            try {
                Context ctx = getContext();
                LagerData data = LagerFileStore.loadData(ctx);
                List<String> categories = data.categories != null ? data.categories : new ArrayList<>();
                mainHandler.post(() -> {
                    if (callback != null) callback.onResult(categories);
                });
            } catch (Exception e) {
                mainHandler.post(() -> {
                    if (callback != null) callback.onError("Fehler beim Laden: " + e.getMessage());
                });
            }
        });
    }

    public static void fetchAllLagerorte(Callback<List<String[]>> callback) {
        executor.execute(() -> {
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
                mainHandler.post(() -> {
                    if (callback != null) callback.onResult(result);
                });
            } catch (Exception e) {
                mainHandler.post(() -> {
                    if (callback != null) callback.onError("Fehler: " + e.getMessage());
                });
            }
        });
    }

    public static void upsertLagerort(String name, String barcode, long existingId, Callback<Void> cb) {
        executor.execute(() -> {
            try {
                String cleanName = name == null ? "" : name.trim();
                String cleanBarcode = BarcodeUtils.normalize(barcode);
                if (cleanName.isEmpty()) {
                    mainHandler.post(() -> {
                        if (cb != null) cb.onError("Lagerort-Name darf nicht leer sein");
                    });
                    return;
                }

                Context ctx = getContext();
                LagerData data = LagerFileStore.loadData(ctx);
                if (data.lagerorte == null) data.lagerorte = new ArrayList<>();

                if (existingId >= 0 && existingId < data.lagerorte.size()) {
                    String[] l = data.lagerorte.get((int) existingId);
                    l[0] = cleanName;
                    l[1] = cleanBarcode;
                } else {
                    boolean duplicate = false;
                    for (String[] l : data.lagerorte) {
                        if (l != null && l.length > 0 && l[0].equalsIgnoreCase(cleanName)) {
                            l[1] = cleanBarcode;
                            duplicate = true;
                            break;
                        }
                    }
                    if (!duplicate) {
                        data.lagerorte.add(new String[]{cleanName, cleanBarcode});
                    }
                }

                LagerFileStore.saveDataWithLog(ctx, data, "Lagerort gespeichert", cleanName);
                mainHandler.post(() -> {
                    if (cb != null) cb.onResult(null);
                });
            } catch (Exception e) {
                mainHandler.post(() -> {
                    if (cb != null) cb.onError(e.getMessage());
                });
            }
        });
    }

    public static void deleteLagerort(long existingId, Callback<Void> cb) {
        executor.execute(() -> {
            try {
                Context ctx = getContext();
                LagerData data = LagerFileStore.loadData(ctx);
                if (data.lagerorte != null && existingId >= 0 && existingId < data.lagerorte.size()) {
                    String[] removed = data.lagerorte.remove((int) existingId);
                    LagerFileStore.saveDataWithLog(ctx, data, "Lagerort gelöscht", removed != null && removed.length > 0 ? removed[0] : "");
                }
                mainHandler.post(() -> {
                    if (cb != null) cb.onResult(null);
                });
            } catch (Exception e) {
                mainHandler.post(() -> {
                    if (cb != null) cb.onError(e.getMessage());
                });
            }
        });
    }

    public static void fetchLagerortNames(Callback<List<String>> callback) {
        executor.execute(() -> {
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
                mainHandler.post(() -> {
                    if (callback != null) callback.onResult(names);
                });
            } catch (Exception e) {
                mainHandler.post(() -> {
                    if (callback != null) callback.onError(e.getMessage());
                });
            }
        });
    }

    public static void findLagerortByBarcode(String barcode, Callback<String> cb) {
        executor.execute(() -> {
            try {
                Context ctx = getContext();
                LagerData data = LagerFileStore.loadData(ctx);
                String foundName = null;
                if (data.lagerorte != null) {
                    for (String[] l : data.lagerorte) {
                        if (l.length > 1 && BarcodeUtils.matches(l[1], barcode)) {
                            foundName = l[0];
                            break;
                        }
                    }
                }
                final String res = foundName;
                mainHandler.post(() -> {
                    if (cb != null) cb.onResult(res);
                });
            } catch (Exception e) {
                mainHandler.post(() -> {
                    if (cb != null) cb.onError(e.getMessage());
                });
            }
        });
    }
}
