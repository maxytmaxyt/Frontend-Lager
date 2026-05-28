package com.example.lagerverwaltung;

import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.zxing.integration.android.IntentIntegrator;
import com.google.zxing.integration.android.IntentResult;

import java.io.IOException;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class MainActivity extends AppCompatActivity {

    private enum ActionMode {
        ADD, REMOVE, CREATE
    }

    private EditText etServerUrl;
    private ActionMode currentMode;
    private final OkHttpClient httpClient = new OkHttpClient();
    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        etServerUrl = findViewById(R.id.etServerUrl);
        Button btnAddStock = findViewById(R.id.btnAddStock);
        Button btnRemoveStock = findViewById(R.id.btnRemoveStock);
        Button btnCreateArticle = findViewById(R.id.btnCreateArticle);

        btnAddStock.setOnClickListener(v -> startScanFlow(ActionMode.ADD));
        btnRemoveStock.setOnClickListener(v -> startScanFlow(ActionMode.REMOVE));
        btnCreateArticle.setOnClickListener(v -> startScanFlow(ActionMode.CREATE));
    }

    private void startScanFlow(ActionMode mode) {
        String url = etServerUrl.getText().toString().trim();
        if (url.isEmpty()) {
            Toast.makeText(this, getString(R.string.toast_empty_url), Toast.LENGTH_SHORT).show();
            return;
        }
        
        this.currentMode = mode;

        // Opens the integrated camera barcode scanner view
        IntentIntegrator integrator = new IntentIntegrator(this);
        integrator.setDesiredBarcodeFormats(IntentIntegrator.ALL_CODE_TYPES);
        integrator.setPrompt("");
        integrator.setCameraId(0);
        integrator.setBeepEnabled(true);
        integrator.setBarcodeImageEnabled(false);
        integrator.initiateScan();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        IntentResult result = IntentIntegrator.parseActivityResult(requestCode, resultCode, data);
        if (result != null) {
            if (result.getContents() == null) {
                Toast.makeText(this, getString(R.string.toast_scan_cancelled), Toast.LENGTH_LONG).show();
            } else {
                handleScanResult(result.getContents());
            }
        } else {
            super.onActivityResult(requestCode, resultCode, data);
        }
    }

    private void handleScanResult(String barcode) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        final EditText input = new EditText(this);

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
            }
        });

        builder.setNegativeButton(getString(R.string.dialog_cancel), (dialog, which) -> dialog.cancel());
        builder.show();
    }

    private void executeBackendRequest(String barcode, String payloadValue) {
        String baseUrl = etServerUrl.getText().toString().trim();
        if (!baseUrl.endsWith("/")) {
            baseUrl += "/";
        }

        String targetUrl;
        String jsonBody;

        // Constructs the matching JSON structure according to the API specifications
        if (currentMode == ActionMode.CREATE) {
            targetUrl = baseUrl + "artikel_anlegen";
            jsonBody = "{\"barcode\":\"" + barcode + "\",\"name\":\"" + payloadValue + "\"}";
        } else {
            targetUrl = currentMode == ActionMode.ADD ? baseUrl + "hinzufuegen" : baseUrl + "entnehmen";
            int quantity = Integer.parseInt(payloadValue);
            jsonBody = "{\"barcode\":\"" + barcode + "\",\"menge\":" + quantity + "}";
        }

        RequestBody body = RequestBody.create(jsonBody, JSON);
        Request request = new Request.Builder()
                .url(targetUrl)
                .post(body)
                .build();

        httpClient.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                runOnUiThread(() -> Toast.makeText(MainActivity.this, getString(R.string.toast_error) + e.getMessage(), Toast.LENGTH_LONG).show());
            }

            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) {
                runOnUiThread(() -> {
                    if (response.isSuccessful()) {
                        Toast.makeText(MainActivity.this, getString(R.string.toast_success), Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(MainActivity.this, getString(R.string.toast_error) + response.code(), Toast.LENGTH_LONG).show();
                    }
                });
            }
        });
    }
}
