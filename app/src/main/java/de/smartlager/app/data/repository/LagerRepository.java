package de.smartlager.app.data.repository;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import de.smartlager.app.LagerApp;
import de.smartlager.app.data.storage.LagerFileStore;
import de.smartlager.app.model.Article;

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

    public static void fetchAllArticles(Callback<List<Article>> cb) {
        Context ctx = getContext();
        if (ctx == null) {
            cb.onResult(new ArrayList<>());
            return;
        }
        LagerFileStore.LagerData data = LagerFileStore.loadData(ctx);
        mainHandler.post(() -> cb.onResult(data.articles));
    }

    public static void fetchAllLagerorte(Callback<List<String[]>> cb) {
        Context ctx = getContext();
        if (ctx == null) {
            cb.onResult(new ArrayList<>());
            return;
        }
        LagerFileStore.LagerData data = LagerFileStore.loadData(ctx);
        List<String[]> result = new ArrayList<>();
        int id = 1;
        for (String[] l : data.lagerorte) {
            result.add(new String[]{String.valueOf(id++), l[0], l[1]});
        }
        mainHandler.post(() -> cb.onResult(result));
    }

    public static void upsertLagerort(String name, String barcode, long existingId, Callback<Void> cb) {
        Context ctx = getContext();
        if (ctx == null) {
            cb.onError("Context null");
            return;
        }
        LagerFileStore.LagerData data = LagerFileStore.loadData(ctx);
        boolean found = false;
        for (String[] l : data.lagerorte) {
            if (l[0].equalsIgnoreCase(name)) {
                l[1] = barcode;
                found = true;
                break;
            }
        }
        if (!found) {
            data.lagerorte.add(new String[]{name, barcode});
        }
        LagerFileStore.saveData(ctx, data.articles, data.lagerorte, data.categories);
        mainHandler.post(() -> cb.onResult(null));
    }

    public static void fetchCategories(Callback<List<String>> cb) {
        Context ctx = getContext();
        if (ctx == null) {
            cb.onResult(new ArrayList<>());
            return;
        }
        LagerFileStore.LagerData data = LagerFileStore.loadData(ctx);
        mainHandler.post(() -> cb.onResult(data.categories));
    }

    public static void fetchLagerortNames(Callback<List<String>> cb) {
        Context ctx = getContext();
        if (ctx == null) {
            cb.onResult(new ArrayList<>());
            return;
        }
        LagerFileStore.LagerData data = LagerFileStore.loadData(ctx);
        List<String> names = new ArrayList<>();
        for (String[] l : data.lagerorte) {
            names.add(l[0]);
        }
        mainHandler.post(() -> cb.onResult(names));
    }

    public static void findLagerortByBarcode(String barcode, Callback<String> cb) {
        Context ctx = getContext();
        if (ctx == null) {
            cb.onResult(null);
            return;
        }
        LagerFileStore.LagerData data = LagerFileStore.loadData(ctx);
        String foundName = null;
        for (String[] l : data.lagerorte) {
            if (l[1] != null && l[1].equals(barcode)) {
                foundName = l[0];
                break;
            }
        }
        final String res = foundName;
        mainHandler.post(() -> cb.onResult(res));
    }
}
