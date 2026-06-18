package com.example.lagerverwaltung;

import androidx.annotation.NonNull;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.json.JSONObject;
import java.io.IOException;

public class ProductLookup {

    public interface LookupCallback {
        void onSuccess(String productName, String variantName, boolean isInternal);
        void onNotFound();
        void onError(String message);
    }

    public static void lookup(String barcode, LookupCallback callback) {
        NetworkClient.getInstance().get("barcodes/" + barcode + "/artikel", new Callback() {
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
                        JSONObject var = data.getJSONObject("gefundene_variante");
                        String variantName = var.getString("bezeichnung");
                        callback.onSuccess(productName, variantName, true);
                    } else if (r.code() == 404) {
                        fetchFromOFF(barcode, callback);
                    } else {
                        callback.onError("Fehler " + r.code());
                    }
                } catch (Exception e) {
                    callback.onError("Datenfehler");
                }
            }
        });
    }

    private static void fetchFromOFF(String barcode, LookupCallback callback) {
        String url = "https://world.openfoodfacts.org/api/v0/product/" + barcode + ".json";
        NetworkClient.getInstance().fetchExternal(url, new Callback() {
            @Override
            public void onFailure(@NonNull Call c, @NonNull IOException e) {
                callback.onNotFound();
            }

            @Override
            public void onResponse(@NonNull Call c, @NonNull Response r) {
                try (ResponseBody b = r.body()) {
                    if (r.isSuccessful() && b != null) {
                        JSONObject json = new JSONObject(b.string());
                        if (json.getInt("status") == 1) {
                            JSONObject p = json.getJSONObject("product");
                            String brand = p.optString("brands", "");
                            String prodName = p.optString("product_name", "Unbekannt");
                            
                            // If brand is present but not in product name, combine them for the family
                            String family = prodName;
                            if (!brand.isEmpty() && !prodName.toLowerCase().contains(brand.toLowerCase())) {
                                family = brand + " " + prodName;
                            }
                            
                            String qty = p.optString("quantity", "");
                            callback.onSuccess(family, qty, false);
                            return;
                        }
                    }
                } catch (Exception ignored) {}
                callback.onNotFound();
            }
        });
    }
}
