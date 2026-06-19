package com.example.lagerverwaltung.network;

import androidx.annotation.NonNull;
import com.example.lagerverwaltung.config.LagerConfig;
import com.example.lagerverwaltung.core.ActionMode;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.json.JSONObject;
import java.io.IOException;

public class BackendApi {

    public interface ApiCallback {
        void onSuccess(String response);
        void onError(String message);
    }

    public static void executeMovement(ActionMode mode, String barcode, int qty, String mhd, ApiCallback callback) {
        try {
            JSONObject json = new JSONObject();
            json.put("barcode", barcode);
            json.put("menge", qty);
            if (mhd != null) json.put("mhd", mhd);

            String endpoint = (mode == ActionMode.REMOVE ? LagerConfig.ENDPOINT_REMOVE : LagerConfig.ENDPOINT_ADD);
            NetworkClient.getInstance().post(endpoint, json, createCallback(callback));
        } catch (Exception e) { callback.onError("Systemfehler"); }
    }

    public static void updateArticle(int id, String name, ApiCallback callback) {
        try {
            JSONObject json = new JSONObject();
            json.put("name", name);
            NetworkClient.getInstance().patch("artikel/" + id, json, createCallback(callback));
        } catch (Exception e) { callback.onError("Systemfehler"); }
    }

    public static void deleteArticle(int id, boolean force, ApiCallback callback) {
        NetworkClient.getInstance().delete("artikel/" + id + (force ? "?force=true" : ""), createCallback(callback));
    }

    public static void updateStock(int id, Integer qty, String mhd, String loc, ApiCallback callback) {
        try {
            JSONObject json = new JSONObject();
            if (qty != null) json.put("menge", qty);
            json.put("mhd", mhd);
            json.put("lagerort", loc);
            NetworkClient.getInstance().patch("bestand/" + id, json, createCallback(callback));
        } catch (Exception e) { callback.onError("Systemfehler"); }
    }

    private static Callback createCallback(ApiCallback callback) {
        return new Callback() {
            @Override public void onFailure(@NonNull Call c, @NonNull IOException e) { callback.onError("Netzwerkfehler"); }
            @Override public void onResponse(@NonNull Call c, @NonNull Response r) throws IOException {
                try (ResponseBody b = r.body()) {
                    String s = b != null ? b.string() : "";
                    if (r.isSuccessful()) callback.onSuccess(s);
                    else callback.onError("Fehler " + r.code());
                }
            }
        };
    }
}
