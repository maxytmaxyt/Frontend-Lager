package de.smartlager.app.utils;

import android.content.Context;
import de.smartlager.app.api.ProductLookup;
import de.smartlager.app.data.repository.ArticleCreator;
import java.util.List;
import java.util.Map;

public class MassCreator {

    public interface MassCallback {
        void onProgress(String barcode, String prefilledName, String prefilledVariant, String category, String imageUrl, int qty, List<String> list, int idx);
        void onExecuteRequest(String barcode, int qty, Runnable onComplete);
        void onFinished();
    }

    public static void processNext(Context context, List<String> list, int idx, Map<String, Integer> scanMap, MassCallback callback) {
        if (idx >= list.size()) {
            callback.onFinished();
            return;
        }

        String barcode = list.get(idx);
        Integer rawQty = scanMap.get(barcode);
        int qty = rawQty != null && rawQty > 0 ? rawQty : 1;

        ProductLookup.lookup(context, barcode, new ProductLookup.LookupCallback() {
            @Override
            public void onSuccess(String name, String variant, String category, String img, int stock, boolean isInternal) {
                if (isInternal) {
                    callback.onExecuteRequest(barcode, qty, () ->
                        processNext(context, list, idx + 1, scanMap, callback)
                    );
                } else {
                    callback.onProgress(barcode, name, variant, category, img, qty, list, idx);
                }
            }

            @Override
            public void onNotFound() {
                callback.onProgress(barcode, "", "", "Unsortiert", "", qty, list, idx);
            }

            @Override
            public void onError(String msg) {
                callback.onProgress(barcode, "", "", "Unsortiert", "", qty, list, idx);
            }
        });
    }

    public static void createArticleVariantAndStock(Context context, String barcode, String name, String variant, String category, String imageUrl, String lagerort, int qty, List<String> list, int idx, Map<String, Integer> scanMap, MassCallback callback) {
        ArticleCreator.createComplete(context, barcode, name, variant, category, imageUrl, lagerort, qty, new ArticleCreator.ArticleCallback() {
            @Override
            public void onSuccess(String message) {
                processNext(context, list, idx + 1, scanMap, callback);
            }

            @Override
            public void onError(String message) {
                processNext(context, list, idx + 1, scanMap, callback);
            }
        });
    }
}
