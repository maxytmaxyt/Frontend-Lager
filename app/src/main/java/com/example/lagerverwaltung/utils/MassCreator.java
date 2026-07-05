package com.example.lagerverwaltung.utils;

import android.content.Context;
import com.example.lagerverwaltung.api.ProductLookup;
import java.util.List;
import java.util.Map;

public class MassCreator {

    public interface MassCallback {
        void onProgress(String barcode, String prefilledName, String prefilledVariant, String category, String imageUrl, int qty, List<String> list, int idx);
        void onExecuteRequest(String barcode, int qty);
        void onFinished();
    }

    public static void processNext(Context context, List<String> list, int idx, Map<String, Integer> scanMap, MassCallback callback) {
        if (idx >= list.size()) {
            callback.onFinished();
            return;
        }

        String barcode = list.get(idx);
        int qty = scanMap.getOrDefault(barcode, 0);

        ProductLookup.lookup(context, barcode, new ProductLookup.LookupCallback() {
            @Override
            public void onSuccess(String name, String variant, String category, String img, int stock, boolean isInternal) {
                if (isInternal) {
                    callback.onExecuteRequest(barcode, qty);
                    processNext(context, list, idx + 1, scanMap, callback);
                } else {
                    callback.onProgress(barcode, name, variant, category, img, qty, list, idx);
                }
            }

            @Override
            public void onNotFound() {
                callback.onProgress(barcode, "Unbekannt", "", "Unsortiert", "", qty, list, idx);
            }

            @Override
            public void onError(String msg) {
                callback.onProgress(barcode, "Fehler", "", "Unsortiert", "", qty, list, idx);
            }
        });
    }

    public static void createArticleVariantAndStock(Context context, String barcode, String name, String variant, String category, String imageUrl, String lagerort, int qty, List<String> list, int idx, Map<String, Integer> scanMap, MassCallback callback) {
        ArticleManager.createComplete(context, barcode, name, variant, category, imageUrl, lagerort, new ArticleManager.ArticleCallback() {
            @Override
            public void onSuccess(String message) {
                callback.onExecuteRequest(barcode, qty);
                processNext(context, list, idx + 1, scanMap, callback);
            }

            @Override
            public void onError(String message) {
                processNext(context, list, idx + 1, scanMap, callback);
            }
        });
    }
}
