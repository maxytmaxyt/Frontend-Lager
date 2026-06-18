package com.example.lagerverwaltung;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.Response;
import okhttp3.ResponseBody;

public class MainActivity extends AppCompatActivity {

    public enum ActionMode { ADD, REMOVE, CREATE, MASS_CREATE }
    private ActionMode currentMode;

    private final StringBuilder btScannerBuffer = new StringBuilder();
    
    // Scan session state
    private String activeBarcode = null;
    private int activeQuantity = 0;
    private String activeProductName = "Unbekannt";
    private String activeVariantName = "";
    private boolean activeIsInternal = false;
    private AlertDialog batchDialog = null;
    private EditText etScanBuffer = null;
    private TextView tvScanStatus = null;
    private TextView tvScanCount = null;

    private final java.util.Map<String, Integer> massScanMap = new java.util.LinkedHashMap<>();

    private final ActivityResultLauncher<Intent> scannerLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    handleScanResult(result.getData().getStringExtra("SCAN_RESULT"));
                }
            });

    private final ActivityResultLauncher<Intent> ocrLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    executeBackendRequest(activeBarcode, activeQuantity, result.getData().getStringExtra("SCAN_RESULT"));
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        KioskManager.checkPermissions(this);
        KioskManager.setupKioskMode(this);
        KioskManager.checkAndConnectWifi(this);
        setContentView(R.layout.activity_main);

        setupCardButton(R.id.btnAddStock, ActionMode.ADD);
        setupCardButton(R.id.btnRemoveStock, ActionMode.REMOVE);
        setupCardButton(R.id.btnCreateArticle, ActionMode.CREATE);
        setupCardButton(R.id.btnMassCreate, ActionMode.MASS_CREATE);
        
        findViewById(R.id.btnViewArticles).setOnClickListener(v -> {
            Intent intent = new Intent(this, ArticleListActivity.class);
            intent.putExtra("BASE_URL", LagerConfig.BASE_URL);
            intent.putExtra("API_KEY", LagerConfig.API_KEY);
            startActivity(intent);
        });

        findViewById(R.id.cardStatus).setOnLongClickListener(v -> {
            showAdminExitDialog();
            return true;
        });
    }

    private void setupCardButton(int id, ActionMode mode) {
        findViewById(id).setOnClickListener(v -> {
            this.currentMode = mode;
            showScanPrompt(mode == ActionMode.ADD ? "Zulagerung" : 
                           (mode == ActionMode.REMOVE ? "Entnahme" : "Neu anlegen"));
        });
    }

    private void showScanPrompt(String title) {
        activeBarcode = null;
        activeQuantity = 0;
        activeProductName = "Warte auf Scan...";
        activeVariantName = "";
        massScanMap.clear();

        View view = getLayoutInflater().inflate(R.layout.dialog_scan, null);
        tvScanStatus = view.findViewById(R.id.tvScanStatus);
        etScanBuffer = view.findViewById(R.id.etScanBuffer);
        tvScanCount = view.findViewById(R.id.tvScanCount);

        // Hide keyboard when field is focused (to keep scanner focus without blocking screen)
        etScanBuffer.setShowSoftInputOnFocus(false);

        if (currentMode == ActionMode.MASS_CREATE) {
            tvScanCount.setVisibility(View.VISIBLE);
        }

        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setView(view)
                .setCancelable(false)
                .setNegativeButton("Abbrechen", (d, w) -> {
                    activeBarcode = null;
                    batchDialog = null;
                })
                .setNeutralButton("Kamera nutzen", (d, w) -> {
                    scannerLauncher.launch(new Intent(this, ScannerActivity.class));
                })
                .setPositiveButton(currentMode == ActionMode.MASS_CREATE ? "VERARBEITEN (0)" : "Bestätigen", (d, w) -> {});

        batchDialog = builder.create();

        // Handle the scanner input directly on the EditText
        etScanBuffer.setOnEditorActionListener((v, actionId, event) -> {
            String barcode = etScanBuffer.getText().toString().trim();
            if (!barcode.isEmpty()) {
                etScanBuffer.setText("");
                handleScanResult(barcode);
            }
            return true;
        });

        batchDialog.show();
        etScanBuffer.requestFocus();
    }

    @Override
    public boolean dispatchKeyEvent(android.view.KeyEvent event) {
        // If a scan dialog is showing, let its EditText handle the input
        if (batchDialog != null && batchDialog.isShowing()) {
            return super.dispatchKeyEvent(event);
        }

        if (event.getKeyCode() == android.view.KeyEvent.KEYCODE_ENTER) {
            if (event.getAction() == android.view.KeyEvent.ACTION_DOWN) {
                String barcode = btScannerBuffer.toString().trim();
                btScannerBuffer.setLength(0);
                if (!barcode.isEmpty()) handleScanResult(barcode);
            }
            return true;
        }

        if (event.getAction() == android.view.KeyEvent.ACTION_DOWN) {
            char c = (char) event.getUnicodeChar();
            if (c >= 32 && c <= 126) {
                btScannerBuffer.append(c);
                if (batchDialog != null && batchDialog.isShowing()) return true;
            }
        }
        return super.dispatchKeyEvent(event);
    }

    private void handleScanResult(String barcode) {
        findViewById(android.R.id.content).performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);

        if (currentMode == ActionMode.MASS_CREATE) {
            int count = massScanMap.getOrDefault(barcode, 0);
            massScanMap.put(barcode, count + 1);
            updateMassModeUI();
            return;
        }

        if (activeBarcode == null) {
            activeBarcode = barcode;
            activeQuantity = 1;
            lookupBarcodeAndRefreshUI(barcode);
        } else if (activeBarcode.equals(barcode)) {
            activeQuantity++;
            updateBatchDialogUI();
        } else {
            activeBarcode = barcode;
            activeQuantity = 1;
            activeVariantName = "";
            lookupBarcodeAndRefreshUI(barcode);
        }
    }

    private void lookupBarcodeAndRefreshUI(String barcode) {
        ProductLookup.lookup(barcode, new ProductLookup.LookupCallback() {
            @Override
            public void onSuccess(String productName, String variantName, boolean isInternal) {
                activeProductName = productName;
                activeVariantName = variantName;
                activeIsInternal = isInternal;
                runOnUiThread(() -> updateBatchDialogUI());
            }

            @Override
            public void onNotFound() {
                runOnUiThread(() -> {
                    if (currentMode != ActionMode.CREATE) {
                        Toast.makeText(MainActivity.this, "Artikel unbekannt! Bitte zuerst anlegen.", Toast.LENGTH_LONG).show();
                        activeBarcode = null;
                        if (batchDialog != null) batchDialog.dismiss();
                    } else {
                        updateBatchDialogUI();
                    }
                });
            }

            @Override
            public void onError(String message) {
                activeProductName = message;
                runOnUiThread(() -> updateBatchDialogUI());
            }
        });
    }

    private void updateBatchDialogUI() {
        if (batchDialog == null || !batchDialog.isShowing()) return;

        String title = (currentMode == ActionMode.ADD ? "Zulagerung" : 
                       (currentMode == ActionMode.REMOVE ? "Entnahme" : "Neu anlegen"));
        
        String msg = "Aktion: " + title + "\n\n" +
                     "Artikel: " + activeProductName + "\n" +
                     (activeVariantName.isEmpty() ? "" : "Variante: " + activeVariantName + "\n") +
                     "Barcode: " + activeBarcode + "\n\n" +
                     "GEZÄHLTE MENGE: " + activeQuantity + "\n\n" +
                     "-> Bitte weiter scannen zum Erhöhen\n" +
                     "-> Bestätigen zum Fortfahren";
        
        runOnUiThread(() -> {
            if (tvScanStatus != null) tvScanStatus.setText(msg);
            if (etScanBuffer != null) etScanBuffer.requestFocus();
            
            batchDialog.getButton(AlertDialog.BUTTON_POSITIVE).setText("BESTÄTIGEN (" + activeQuantity + ")");
            batchDialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                if (activeBarcode != null) {
                    batchDialog.dismiss();
                    if (currentMode == ActionMode.CREATE) {
                        if (activeIsInternal) {
                            // Already in DB, just add stock (skipping creation dialog)
                            startMhdOcr();
                        } else {
                            showCreateFlow(activeBarcode, activeProductName, activeVariantName, activeQuantity);
                        }
                    } else if (currentMode == ActionMode.ADD) {
                        startMhdOcr();
                    } else {
                        executeBackendRequest(activeBarcode, activeQuantity, null);
                    }
                } else {
                    Toast.makeText(MainActivity.this, "Bitte zuerst einen Artikel scannen", Toast.LENGTH_SHORT).show();
                }
            });
        });
    }

    private void updateMassModeUI() {
        if (batchDialog == null || !batchDialog.isShowing()) return;

        StringBuilder sb = new StringBuilder();
        int totalItems = 0;
        for (java.util.Map.Entry<String, Integer> entry : massScanMap.entrySet()) {
            sb.append("• ").append(entry.getKey()).append(" (").append(entry.getValue()).append("x)\n");
            totalItems += entry.getValue();
        }
        
        String msg = "Bitte weiter scannen...\n\nAktuelle Liste:\n" + sb.toString();
        final int finalTotal = totalItems;
        
        runOnUiThread(() -> {
            if (tvScanStatus != null) tvScanStatus.setText(msg);
            if (tvScanCount != null) tvScanCount.setText("Menge Typen: " + massScanMap.size() + " | Gesamt: " + finalTotal);
            if (etScanBuffer != null) etScanBuffer.requestFocus();

            batchDialog.getButton(AlertDialog.BUTTON_POSITIVE).setText("VERARBEITEN (" + finalTotal + ")");
            batchDialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                batchDialog.dismiss();
                processMassCreate();
            });
        });
    }

    private void processMassCreate() {
        List<String> barcodes = new ArrayList<>(massScanMap.keySet());
        MassCreator.processNext(barcodes, 0, massScanMap, new MassCreator.MassCallback() {
            @Override
            public void onProgress(String barcode, String prefilledName, String prefilledVariant, int qty, List<String> list, int idx) {
                runOnUiThread(() -> showManualCreateForMass(barcode, prefilledName, prefilledVariant, qty, list, idx));
            }

            @Override
            public void onExecuteRequest(String barcode, int qty) {
                executeBackendRequest(barcode, qty, null);
            }

            @Override
            public void onFinished() {
                runOnUiThread(() -> Toast.makeText(MainActivity.this, "Alle Artikel verarbeitet!", Toast.LENGTH_LONG).show());
            }
        });
    }

    private void showManualCreateForMass(String barcode, String prefill, String prefillVariant, int qty, List<String> list, int idx) {
        View view = getLayoutInflater().inflate(R.layout.dialog_create_mass, null);
        EditText etName = view.findViewById(R.id.etProdName);
        EditText etVar = view.findViewById(R.id.etVarName);
        EditText etQty = view.findViewById(R.id.etQty);
        etName.setText(prefill);
        etVar.setText(prefillVariant);
        etQty.setText(String.valueOf(qty));

        new MaterialAlertDialogBuilder(this)
                .setTitle("Neuer Artikel: " + barcode)
                .setView(view)
                .setCancelable(false)
                .setPositiveButton("Speichern & Weiter", (d, w) -> {
                    String pName = etName.getText().toString().trim();
                    String vName = etVar.getText().toString().trim();
                    int finalQty;
                    try {
                        finalQty = Integer.parseInt(etQty.getText().toString().trim());
                    } catch (Exception e) {
                        finalQty = qty;
                    }

                    MassCreator.createArticleVariantAndStock(barcode, pName, vName, finalQty, list, idx, massScanMap, new MassCreator.MassCallback() {
                        @Override public void onProgress(String b, String pn, String pv, int q, List<String> l, int i) {
                            runOnUiThread(() -> showManualCreateForMass(b, pn, pv, q, l, i));
                        }
                        @Override public void onExecuteRequest(String b, int q) { executeBackendRequest(b, q, null); }
                        @Override public void onFinished() {
                            runOnUiThread(() -> Toast.makeText(MainActivity.this, "Alle Artikel verarbeitet!", Toast.LENGTH_LONG).show());
                        }
                    });
                })
                .setNegativeButton("Überspringen", (d, w) -> {
                    List<String> barcodes = new ArrayList<>(massScanMap.keySet());
                    MassCreator.processNext(barcodes, idx + 1, massScanMap, new MassCreator.MassCallback() {
                        @Override public void onProgress(String b, String pn, String pv, int q, List<String> l, int i) {
                            runOnUiThread(() -> showManualCreateForMass(b, pn, pv, q, l, i));
                        }
                        @Override public void onExecuteRequest(String b, int q) { executeBackendRequest(b, q, null); }
                        @Override public void onFinished() {
                            runOnUiThread(() -> Toast.makeText(MainActivity.this, "Alle Artikel verarbeitet!", Toast.LENGTH_LONG).show());
                        }
                    });
                })
                .show();
    }

    private void startMhdOcr() {
        Intent i = new Intent(this, ScannerActivity.class);
        i.putExtra("OCR_MODE", true);
        ocrLauncher.launch(i);
    }

    private void showCreateFlow(String barcode, String prefilledName, String prefilledVar, int prefilledQty) {
        View view = getLayoutInflater().inflate(R.layout.dialog_create_mass, null);
        EditText etName = view.findViewById(R.id.etProdName);
        EditText etVar = view.findViewById(R.id.etVarName);
        EditText etQty = view.findViewById(R.id.etQty);
        etName.setText(prefilledName);
        etVar.setText(prefilledVar);
        etQty.setText(String.valueOf(prefilledQty));

        new MaterialAlertDialogBuilder(this)
                .setTitle("Artikel neu anlegen")
                .setMessage("Barcode: " + barcode)
                .setView(view)
                .setPositiveButton("Speichern & Weiter", (d, w) -> {
                    String pName = etName.getText().toString().trim();
                    String vName = etVar.getText().toString().trim();
                    try {
                        activeQuantity = Integer.parseInt(etQty.getText().toString().trim());
                    } catch (Exception e) {
                        activeQuantity = prefilledQty;
                    }
                    activeBarcode = barcode;
                    activeProductName = pName;
                    activeVariantName = vName;

                    ArticleManager.createComplete(barcode, pName, vName, new ArticleManager.ArticleCallback() {
                        @Override
                        public void onSuccess(String message) {
                            runOnUiThread(() -> {
                                Toast.makeText(MainActivity.this, "Artikel angelegt, jetzt MHD scannen", Toast.LENGTH_SHORT).show();
                                startMhdOcr();
                            });
                        }

                        @Override
                        public void onError(String message) {
                            runOnUiThread(() -> Toast.makeText(MainActivity.this, message, Toast.LENGTH_SHORT).show());
                        }
                    });
                })
                .setNegativeButton("Abbrechen", null)
                .show();
    }

    private void executeBackendRequest(String barcode, int qty, String mhd) {
        try {
            JSONObject json = new JSONObject();
            json.put("barcode", barcode);
            json.put("menge", qty);
            if (mhd != null) json.put("mhd", mhd);

            String endpoint = (currentMode == ActionMode.REMOVE ? "entnehmen" : "hinzufuegen");
            NetworkClient.getInstance().post(endpoint, json, new Callback() {
                @Override public void onFailure(@NonNull Call c, @NonNull IOException e) {
                    runOnUiThread(() -> Snackbar.make(findViewById(android.R.id.content), "Netzwerkfehler", Snackbar.LENGTH_SHORT).show());
                }
                @Override public void onResponse(@NonNull Call c, @NonNull Response r) throws IOException {
                    final String res = r.body() != null ? r.body().string() : "";
                    runOnUiThread(() -> {
                        if (r.isSuccessful()) {
                            if (currentMode == ActionMode.REMOVE) {
                                try {
                                    JSONObject jo = new JSONObject(res);
                                    JSONArray fifo = jo.getJSONObject("data").getJSONArray("fifo");
                                    StringBuilder sb = new StringBuilder("Haltbarkeiten entnommen:\n\n");
                                    for (int i = 0; i < fifo.length(); i++) {
                                        JSONObject item = fifo.getJSONObject(i);
                                        sb.append("• ").append(item.getInt("entnommen"))
                                          .append("x MHD: ").append(item.optString("mhd", "Kein"))
                                          .append("\n");
                                    }
                                    new MaterialAlertDialogBuilder(MainActivity.this)
                                            .setTitle("Entnahme erfolgreich")
                                            .setMessage(sb.toString())
                                            .setPositiveButton("OK", null)
                                            .show();
                                } catch (Exception e) {
                                    Toast.makeText(MainActivity.this, "Bestand aktualisiert", Toast.LENGTH_SHORT).show();
                                }
                            } else {
                                Toast.makeText(MainActivity.this, "Erfolgreich hinzugefügt", Toast.LENGTH_SHORT).show();
                            }
                        } else {
                            try {
                                JSONObject jo = new JSONObject(res);
                                Snackbar.make(findViewById(android.R.id.content), "Fehler: " + jo.optString("message", "Unbekannt"), Snackbar.LENGTH_LONG).show();
                            } catch (Exception e) {
                                Snackbar.make(findViewById(android.R.id.content), "Fehler: " + r.code(), Snackbar.LENGTH_SHORT).show();
                            }
                        }
                    });
                }
            });
        } catch (Exception e) {
            Toast.makeText(this, "Systemfehler", Toast.LENGTH_SHORT).show();
        }
    }

    private void showAdminExitDialog() {
        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        input.setHint("Master-PIN");
        int padding = (int) (16 * getResources().getDisplayMetrics().density);
        
        android.widget.FrameLayout container = new android.widget.FrameLayout(this);
        android.widget.FrameLayout.LayoutParams params = new android.widget.FrameLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT, 
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        params.leftMargin = padding;
        params.rightMargin = padding;
        input.setLayoutParams(params);
        container.addView(input);

        new MaterialAlertDialogBuilder(this)
                .setTitle("Administrator")
                .setView(container)
                .setPositiveButton("Beenden", (d, w) -> {
                    if (input.getText().toString().equals(LagerConfig.MASTER_PIN)) {
                        stopLockTask();
                        finish();
                    } else {
                        Toast.makeText(this, "Falsche PIN", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Abbrechen", null)
                .show();
    }
}
