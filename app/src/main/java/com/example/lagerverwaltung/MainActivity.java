package com.example.lagerverwaltung;

import android.os.Bundle;
import android.text.InputType;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.zxing.integration.android.IntentIntegrator;
import com.journeyapps.barcodescanner.ScanContract;
import com.journeyapps.barcodescanner.ScanOptions;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

public class MainActivity extends AppCompatActivity {

    private enum ActionMode {
        ADD, REMOVE, CREATE
    }

    private EditText etServerUrl;
    private ActionMode currentMode;

    // OkHttpClient als Singleton – teuer in der Erstellung, soll wiederverwendet werden
    private final OkHttpClient httpClient = new OkHttpClient();
    private static final MediaType JSON_MEDIA_TYPE =
            MediaType.get("application/json; charset=utf-8");

    // Ersetzt das veraltete onActivityResult-Muster
    private final ActivityResultLauncher<ScanOptions> barcodeLauncher =
            registerForActivityResult(new ScanContract(), result -> {
                if (result.getContents() == null) {
                    Toast.makeText(this,
                            getString(R.string.toast_scan_cancelled),
                            Toast.LENGTH_LONG).show();
                } else {
                    handleScanResult(result.getContents());
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        etServerUrl = findViewById(R.id.etServerUrl);
        Button btnAddStock     = findViewById(R.id.btnAddStock);
        Button btnRemoveStock  = findViewById(R.id.btnRemoveStock);
        Button btnCreateArticle = findViewById(R.id.btnCreateArticle);

        btnAddStock.setOnClickListener(v -> startScanFlow(ActionMode.ADD));
        btnRemoveStock.setOnClickListener(v -> startScanFlow(ActionMode.REMOVE));
        btnCreateArticle.setOnClickListener(v -> startScanFlow(ActionMode.CREATE));
    }

    private void startScanFlow(ActionMode mode) {
        String url = etServerUrl.getText().toString().trim();
        if (url.isEmpty()) {
            Toast.makeText(this,
                    getString(R.string.toast_empty_url),
                    Toast.LENGTH_SHORT).show();
            return;
        }
        this.currentMode = mode;

        ScanOptions options = new ScanOptions();
        options.setDesiredBarcodeFormats(ScanOptions.ALL_CODE_TYPES);
        options.setPrompt("");
        options.setCameraId(0);
        options.setBeepEnabled(true);
        options.setBarcodeImageEnabled(false);
        barcodeLauncher.launch(options);
    }

    private void handleScanResult(String barcode) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        final EditText input = new EditText(this);
        input.setSingleLine(true);

        if (currentMode == ActionMode.CREATE) {
            builder.setTitle(getString(R.string.dialog_name_title));
            input.setInputType(InputType.TYPE_CLASS_TEXT);
        } else {
            builder.setTitle(getString(R.string.dialog_quantity_title));
            input.setInputType(InputType.TYPE_CLASS_NUMBER);
        }

        builder.setView(input);
        builder.setPositiveButton(getString(R.string.dialog_confirm), (dialog, which) -> {
            String userInput = input.getText().toString().trim();
            if (!userInput.isEmpty()) {
                executeBackendRequest(barcode, userInput);
            } else {
                Toast.makeText(this,
                        getString(R.string.toast_empty_input),
                        Toast.LENGTH_SHORT).show();
            }
        });
        builder.setNegativeButton(getString(R.string.dialog_cancel),
                (dialog, which) -> dialog.cancel());
        builder.show();
    }

    private void executeBackendRequest(String barcode, String payloadValue) {
        String baseUrl = etServerUrl.getText().toString().trim();
        if (!baseUrl.endsWith("/")) {
            baseUrl += "/";
        }

        // Validierung der URL vor dem Request
        if (!baseUrl.startsWith("http://") && !baseUrl.startsWith("https://")) {
            Toast.makeText(this,
                    getString(R.string.toast_invalid_url),
                    Toast.LENGTH_SHORT).show();
            return;
        }

        final String targetUrl;
        final String jsonBody;

        try {
            // JSONObject verhindert JSON-Injection durch Sonderzeichen in Eingaben
            JSONObject json = new JSONObject();
            json.put("barcode", barcode);

            if (currentMode == ActionMode.CREATE) {
                json.put("name", payloadValue);
                targetUrl = baseUrl + "artikel_anlegen";
            } else {
                json.put("menge", Integer.parseInt(payloadValue));
                targetUrl = currentMode == ActionMode.ADD
                        ? baseUrl + "hinzufuegen"
                        : baseUrl + "entnehmen";
            }
            jsonBody = json.toString();
        } catch (JSONException | NumberFormatException e) {
            Toast.makeText(this,
                    getString(R.string.toast_error) + e.getMessage(),
                    Toast.LENGTH_LONG).show();
            return;
        }

        RequestBody body = RequestBody.create(jsonBody, JSON_MEDIA_TYPE);
        Request request = new Request.Builder()
                .url(targetUrl)
                .post(body)
                .build();

        httpClient.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                runOnUiThread(() ->
                        Toast.makeText(MainActivity.this,
                                getString(R.string.toast_error) + e.getMessage(),
                                Toast.LENGTH_LONG).show());
            }

            @Override
            public void onResponse(Call call, Response response) {
                // ResponseBody explizit schließen – verhindert Connection-Leak
                try (ResponseBody responseBody = response.body()) {
                    runOnUiThread(() -> {
                        if (response.isSuccessful()) {
                            Toast.makeText(MainActivity.this,
                                    getString(R.string.toast_success),
                                    Toast.LENGTH_SHORT).show();
                        } else {
                            Toast.makeText(MainActivity.this,
                                    getString(R.string.toast_error) + response.code(),
                                    Toast.LENGTH_LONG).show();
                        }
                    });
                }
            }
        });
    }
}
