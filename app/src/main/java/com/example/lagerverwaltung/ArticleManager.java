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

public class ArticleManager {

    public interface ArticleCallback {
        void onSuccess(String message);
        void onError(String message);
    }

    public static void createComplete(String barcode, String pName, String vName, ArticleCallback callback) {
        JSONObject json = new JSONObject();
        try { json.put("name", pName); } catch (JSONException ignored) {}
        
        NetworkClient.getInstance().post("artikel", json, new Callback() {
            @Override public void onFailure(@NonNull Call c, @NonNull IOException e) {
                callback.onError("Netzwerkfehler");
            }
            @Override public void onResponse(@NonNull Call c, @NonNull Response r) {
                try (ResponseBody body = r.body()) {
                    String res = body != null ? body.string() : "";
                    JSONObject jo = new JSONObject(res);
                    if (r.isSuccessful()) {
                        int artId = jo.getJSONObject("data").getInt("id");
                        createVariant(artId, vName, barcode, callback);
                    } else if (r.code() == 409) {
                        findIdAndCreateVariant(pName, vName, barcode, callback);
                    } else {
                        callback.onError("Fehler: " + r.code());
                    }
                } catch (Exception e) {
                    callback.onError("Datenfehler");
                }
            }
        });
    }

    private static void findIdAndCreateVariant(String pName, String vName, String barcode, ArticleCallback callback) {
        NetworkClient.getInstance().get("artikel", new Callback() {
            @Override public void onFailure(@NonNull Call c, @NonNull IOException e) {
                callback.onError("Netzwerkfehler");
            }
            @Override public void onResponse(@NonNull Call c, @NonNull Response r) {
                try (ResponseBody body = r.body()) {
                    if (r.isSuccessful() && body != null) {
                        JSONObject jo = new JSONObject(body.string());
                        JSONArray data = jo.getJSONArray("data");
                        for (int i = 0; i < data.length(); i++) {
                            JSONObject art = data.getJSONObject(i);
                            if (art.getString("name").equalsIgnoreCase(pName)) {
                                createVariant(art.getInt("id"), vName, barcode, callback);
                                return;
                            }
                        }
                    }
                } catch (Exception ignored) {}
                callback.onError("Artikel nicht gefunden");
            }
        });
    }

    public static void createVariant(int artId, String vName, String barcode, ArticleCallback callback) {
        JSONObject json = new JSONObject();
        try {
            json.put("bezeichnung", vName);
            json.put("barcode", barcode);
        } catch (JSONException ignored) {}
        
        NetworkClient.getInstance().post("artikel/" + artId + "/varianten", json, new Callback() {
            @Override public void onFailure(@NonNull Call c, @NonNull IOException e) {
                callback.onError("Netzwerkfehler");
            }
            @Override public void onResponse(@NonNull Call c, @NonNull Response r) {
                if (r.isSuccessful()) {
                    callback.onSuccess("Erfolgreich angelegt!");
                } else if (r.code() == 409) {
                    callback.onError("Variante oder Barcode existiert bereits!");
                } else {
                    callback.onError("Fehler beim Anlegen");
                }
            }
        });
    }
}
