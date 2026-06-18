package com.example.lagerverwaltung;

import androidx.annotation.NonNull;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.IOException;
import java.util.List;

public class MassCreator {

    public interface MassCallback {
        void onProgress(String barcode, String prefilledName, String prefilledVariant, int qty, List<String> list, int idx);
        void onExecuteRequest(String barcode, int qty);
        void onFinished();
    }

    public static void processNext(List<String> barcodes, int index, java.util.Map<String, Integer> massScanMap, MassCallback callback) {
        if (index >= barcodes.size()) {
            callback.onFinished();
            return;
        }

        String barcode = barcodes.get(index);
        int qty = massScanMap.get(barcode);

        NetworkClient.getInstance().get("barcodes/" + barcode + "/artikel", new Callback() {
            @Override public void onFailure(@NonNull Call c, @NonNull IOException e) {
                processNext(barcodes, index + 1, massScanMap, callback);
            }
            @Override public void onResponse(@NonNull Call c, @NonNull Response r) {
                try (ResponseBody b = r.body()) {
                    if (r.isSuccessful()) {
                        callback.onExecuteRequest(barcode, qty);
                        processNext(barcodes, index + 1, massScanMap, callback);
                    } else if (r.code() == 404) {
                        fetchOFFAndAsk(barcode, qty, barcodes, index, massScanMap, callback);
                    } else {
                        processNext(barcodes, index + 1, massScanMap, callback);
                    }
                } catch (Exception e) {
                    processNext(barcodes, index + 1, massScanMap, callback);
                }
            }
        });
    }

    private static void fetchOFFAndAsk(String barcode, int qty, List<String> list, int idx, java.util.Map<String, Integer> map, MassCallback callback) {
        String offUrl = "https://world.openfoodfacts.org/api/v0/product/" + barcode + ".json";
        NetworkClient.getInstance().fetchExternal(offUrl, new Callback() {
            @Override public void onFailure(@NonNull Call c, @NonNull IOException e) {
                callback.onProgress(barcode, "Unbekannt", "", qty, list, idx);
            }
            @Override public void onResponse(@NonNull Call c, @NonNull Response r) {
                String name = "Unbekannt";
                String variant = "";
                try (ResponseBody b = r.body()) {
                    if (r.isSuccessful() && b != null) {
                        JSONObject json = new JSONObject(b.string());
                        if (json.getInt("status") == 1) {
                            JSONObject p = json.getJSONObject("product");
                            name = p.optString("product_name", "Unbekannt");
                            variant = p.optString("quantity", "");
                        }
                    }
                } catch (Exception ignored) {}
                callback.onProgress(barcode, name, variant, qty, list, idx);
            }
        });
    }

    public static void createArticleVariantAndStock(String barcode, String pName, String vName, int qty, List<String> list, int idx, java.util.Map<String, Integer> map, MassCallback callback) {
        JSONObject json = new JSONObject();
        try { json.put("name", pName); } catch (JSONException ignored) {}
        
        NetworkClient.getInstance().post("artikel", json, new Callback() {
            @Override public void onFailure(@NonNull Call c, @NonNull IOException e) {}
            @Override public void onResponse(@NonNull Call c, @NonNull Response r) {
                try (ResponseBody body = r.body()) {
                    String res = body != null ? body.string() : "";
                    JSONObject jo = new JSONObject(res);
                    int artId = -1;
                    if (r.isSuccessful()) artId = jo.getJSONObject("data").getInt("id");
                    else if (r.code() == 409) {
                        findArticleIdAndCreateVariantWithStock(pName, vName, barcode, qty, list, idx, map, callback);
                        return;
                    }
                    if (artId != -1) createVariantAndStock(artId, vName, barcode, qty, list, idx, map, callback);
                } catch (Exception ignored) {}
            }
        });
    }

    private static void findArticleIdAndCreateVariantWithStock(String pName, String vName, String barcode, int qty, List<String> list, int idx, java.util.Map<String, Integer> map, MassCallback callback) {
        NetworkClient.getInstance().get("artikel", new Callback() {
            @Override public void onFailure(@NonNull Call c, @NonNull IOException e) {}
            @Override public void onResponse(@NonNull Call c, @NonNull Response r) throws IOException {
                try (ResponseBody body = r.body()) {
                    if (r.isSuccessful() && body != null) {
                        JSONArray data = new JSONObject(body.string()).getJSONArray("data");
                        for (int i = 0; i < data.length(); i++) {
                            JSONObject art = data.getJSONObject(i);
                            if (art.getString("name").equalsIgnoreCase(pName)) {
                                createVariantAndStock(art.getInt("id"), vName, barcode, qty, list, idx, map, callback);
                                return;
                            }
                        }
                    }
                } catch (Exception ignored) {}
            }
        });
    }

    private static void createVariantAndStock(int artId, String vName, String barcode, int qty, List<String> list, int idx, java.util.Map<String, Integer> map, MassCallback callback) {
        JSONObject json = new JSONObject();
        try { json.put("bezeichnung", vName); json.put("barcode", barcode); } catch (JSONException ignored) {}
        
        NetworkClient.getInstance().post("artikel/" + artId + "/varianten", json, new Callback() {
            @Override public void onFailure(@NonNull Call c, @NonNull IOException e) {}
            @Override public void onResponse(@NonNull Call c, @NonNull Response r) {
                if (r.isSuccessful()) {
                    callback.onExecuteRequest(barcode, qty);
                }
                processNext(list, idx + 1, map, callback);
            }
        });
    }
}
