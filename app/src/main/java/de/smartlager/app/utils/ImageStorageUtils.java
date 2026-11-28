package de.smartlager.app.utils;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import de.smartlager.app.network.NetworkClient;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.Response;
import okhttp3.ResponseBody;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

public class ImageStorageUtils {

    public interface ImageSaveCallback {
        void onSaved(String localPath);
        void onError();
    }

    public static void downloadAndSaveImage(Context context, String url, String barcode, ImageSaveCallback callback) {
        if (url == null || url.isEmpty()) {
            callback.onError();
            return;
        }

        NetworkClient.getInstance().fetchExternal(url, new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                callback.onError();
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                try (ResponseBody body = response.body()) {
                    if (!response.isSuccessful() || body == null) {
                        callback.onError();
                        return;
                    }

                    InputStream is = body.byteStream();
                    Bitmap bitmap = BitmapFactory.decodeStream(is);
                    if (bitmap == null) {
                        callback.onError();
                        return;
                    }

                    String safeBarcode = BarcodeUtils.normalize(barcode).replaceAll("[^a-zA-Z0-9_-]", "_");
                    if (safeBarcode.isEmpty()) safeBarcode = String.valueOf(System.currentTimeMillis());
                    String fileName = "prod_" + safeBarcode + ".jpg";
                    File file = new File(context.getFilesDir(), fileName);

                    try (FileOutputStream fos = new FileOutputStream(file)) {
                        bitmap.compress(Bitmap.CompressFormat.JPEG, 90, fos);
                        callback.onSaved(file.getAbsolutePath());
                    } catch (Exception e) {
                        callback.onError();
                    }
                }
            }
        });
    }
}
