package com.example.lagerverwaltung.api;

import android.content.Context;
import androidx.annotation.NonNull;
import com.example.lagerverwaltung.config.LagerConfig;
import com.example.lagerverwaltung.network.NetworkClient;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.json.JSONObject;
import java.io.IOException;

public class ProductLookup {

    public interface LookupCallback {
        void onSuccess(String productName, String variantName, String category, String imageUrl, boolean isInternal);
        void onNotFound();
        void onError(String message);
    }

    public static void lookup(Context context, String barcode, LookupCallback callback) {
        String endpoint = String.format(LagerConfig.ENDPOINT_LOOKUP, barcode);
        NetworkClient.getInstance().get(endpoint, new Callback() {
            @Override
            public void onFailure(@NonNull Call c, @NonNull IOException e) {
                callback.onError("Server-Fehler");
            }

            @Override
            public void onResponse(@NonNull Call c, @NonNull Response r) throws IOException {
                try (ResponseBody b = r.body()) {
                    if (r.isSuccessful() && b != null) {
                        JSONObject json = new JSONObject(b.string());
                        JSONObject data = json.getJSONObject("data");
                        String productName = data.getString("name");
                        String category = data.optString("kategorie", "Unsortiert");
                        String imageUrl = data.optString("image_url", "");
                        JSONObject var = data.getJSONObject("gefundene_variante");
                        String variantName = var.getString("bezeichnung");
                        callback.onSuccess(productName, variantName, category, imageUrl, true);
                    } else if (r.code() == 404) {
                        OpenFoodFactsApi.fetchProduct(context, barcode, new OpenFoodFactsApi.OffCallback() {
                            @Override
                            public void onSuccess(String name, String variant, String category, String imageUrl) {
                                callback.onSuccess(name, variant, category, imageUrl, false);
                            }

                            @Override
                            public void onError() {
                                callback.onNotFound();
                            }
                        });
                    } else {
                        callback.onError("Fehler " + r.code());
                    }
                } catch (Exception e) {
                    callback.onError("Datenfehler");
                }
            }
        });
    }
}
