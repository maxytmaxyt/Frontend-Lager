package com.example.lagerverwaltung;

import android.app.DatePickerDialog;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.Calendar;
import java.util.Locale;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

public class MainActivity extends AppCompatActivity {

    // --- BACKEND KONFIGURATION ---
    private static final String BASE_URL = "http://127.0.0.1:5000/";
    private static final String API_KEY = "";
    private static final String MASTER_PIN = "1234"; 
    
    // --- WLAN KONFIGURATION ---
    private static final String TARGET_SSID = "SecureWLAN";
    // ------------------------------

    private enum ActionMode {
        ADD, REMOVE, CREATE
    }

    private ActionMode currentMode;
    private final OkHttpClient httpClient = new OkHttpClient();
    private static final MediaType JSON_MEDIA_TYPE =
            MediaType.get("application/json; charset=utf-8");

    // Puffer für Bluetooth-Scanner (HID)
    private final StringBuilder btScannerBuffer = new StringBuilder();

    private String pendingBarcode;
    private String pendingQuantity;

    private final ActivityResultLauncher<Intent> scannerLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    String scanResult = result.getData().getStringExtra("SCAN_RESULT");
                    if (scanResult != null) {
                        handleScanResult(scanResult);
                    }
                }
            });

    private final ActivityResultLauncher<Intent> ocrLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    String mhd = result.getData().getStringExtra("SCAN_RESULT");
                    if (mhd != null) {
                        executeBackendRequest(pendingBarcode, pendingQuantity, mhd);
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        
        checkPermissions();
        setupKioskMode();
        checkAndConnectWifi();

        setContentView(R.layout.activity_main);

        // UI Komponenten initialisieren (MaterialCardViews)
        setupCardButton(R.id.btnAddStock, ActionMode.ADD);
        setupCardButton(R.id.btnRemoveStock, ActionMode.REMOVE);
        setupCardButton(R.id.btnCreateArticle, ActionMode.CREATE);
        
        findViewById(R.id.btnViewArticles).setOnClickListener(v -> {
            v.animate().scaleX(0.95f).scaleY(0.95f).setDuration(100).withEndAction(() -> {
                v.animate().scaleX(1f).scaleY(1f).setDuration(100).start();
                Intent intent = new Intent(this, ArticleListActivity.class);
                intent.putExtra("BASE_URL", BASE_URL);
                intent.putExtra("API_KEY", API_KEY);
                startActivity(intent);
            }).start();
        });

        // Versteckte Beenden-Funktion: Langer Klick auf die Status-Karte
        findViewById(R.id.cardStatus).setOnLongClickListener(v -> {
            showAdminExitDialog();
            return true;
        });
    }

    private void showAdminExitDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Administrator-Menü");
        builder.setMessage("Master-PIN eingeben zum Beenden des Kiosk-Modus:");

        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        input.setPadding(50, 40, 50, 40);
        
        builder.setView(input);
        builder.setPositiveButton("Beenden", (dialog, which) -> {
            if (input.getText().toString().equals(MASTER_PIN)) {
                try {
                    stopLockTask();
                    Toast.makeText(this, "Kiosk-Modus beendet", Toast.LENGTH_SHORT).show();
                    finish(); // Schließt die App
                } catch (Exception e) {
                    Toast.makeText(this, "Fehler: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                }
            } else {
                Toast.makeText(this, "Falscher PIN!", Toast.LENGTH_SHORT).show();
            }
        });
        builder.setNegativeButton("Abbrechen", null);
        builder.show();
    }

    private void setupCardButton(int id, ActionMode mode) {
        View card = findViewById(id);
        card.setOnClickListener(v -> {
            v.animate().scaleX(0.95f).scaleY(0.95f).setDuration(100).withEndAction(() -> {
                v.animate().scaleX(1f).scaleY(1f).setDuration(100).start();
                startScanFlow(mode);
            }).start();
        });
    }

    private void checkPermissions() {
        if (!Settings.canDrawOverlays(this)) {
            Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        }
    }

    private void setupKioskMode() {
        DevicePolicyManager dpm = (DevicePolicyManager) getSystemService(Context.DEVICE_POLICY_SERVICE);
        ComponentName adminName = new ComponentName(this, MyDeviceAdminReceiver.class);

        if (dpm.isDeviceOwnerApp(getPackageName())) {
            try {
                dpm.setLockTaskPackages(adminName, new String[]{getPackageName(), "com.termux"});
                
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    dpm.setLockTaskFeatures(adminName, DevicePolicyManager.LOCK_TASK_FEATURE_NONE);
                }

                dpm.setKeyguardDisabled(adminName, true);
                startLockTask();
                Toast.makeText(this, "SYSTEM GESPERRT (Lager + Termux)", Toast.LENGTH_LONG).show();
            } catch (Exception e) {
                Toast.makeText(this, "Fehler beim Sperren: " + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        } else {
            // --- NUR NORMALER ADMIN (EINGESCHRÄNKT) ---
            Toast.makeText(this, "HINWEIS: Nur Admin-Rechte. Nutze ADB für Voll-Sperre!", Toast.LENGTH_LONG).show();
            if (!dpm.isAdminActive(adminName)) {
                Intent intent = new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN);
                intent.putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminName);
                intent.putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, "Bitte Admin aktivieren");
                startActivity(intent);
            }
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            checkAndConnectWifi();
            DevicePolicyManager dpm = (DevicePolicyManager) getSystemService(Context.DEVICE_POLICY_SERVICE);
            if (dpm.isDeviceOwnerApp(getPackageName())) {
                try { startLockTask(); } catch (Exception ignored) {}
            }
        }
    }

    // --- WLAN LOGIK ---
    private void checkAndConnectWifi() {
        android.net.wifi.WifiManager wifiManager = (android.net.wifi.WifiManager) getApplicationContext().getSystemService(Context.WIFI_SERVICE);
        if (!wifiManager.isWifiEnabled()) {
            wifiManager.setWifiEnabled(true);
        }

        android.net.wifi.WifiInfo info = wifiManager.getConnectionInfo();
        String currentSsid = info.getSSID().replace("\"", "");

        if (!currentSsid.equals(TARGET_SSID) && !currentSsid.equals("<unknown ssid>")) {
            // Wir versuchen nicht mehr das Passwort zu setzen, sondern triggern nur die Suche 
            // nach bekannten Netzwerken, da SecureWLAN bereits am Gerät gespeichert ist.
            Toast.makeText(this, "Bitte mit " + TARGET_SSID + " verbinden", Toast.LENGTH_SHORT).show();
            
            // Da wir Device Owner sind, könnten wir theoretisch Netzwerke erzwingen, 
            // aber wenn es schon gespeichert ist, reicht meist das Aktivieren von WLAN.
            wifiManager.startScan(); 
        }
    }

    // --- BLUETOOTH SCANNER (HID) LOGIK ---
    @Override
    public boolean dispatchKeyEvent(android.view.KeyEvent event) {
        if (event.getAction() == android.view.KeyEvent.ACTION_DOWN) {
            char pressedKey = (char) event.getUnicodeChar();
            
            if (event.getKeyCode() == android.view.KeyEvent.KEYCODE_ENTER) {
                String barcode = btScannerBuffer.toString().trim();
                if (!barcode.isEmpty()) {
                    btScannerBuffer.setLength(0); // Puffer leeren
                    showModeSelectionForBTScan(barcode);
                }
                return true;
            } else if (pressedKey >= 32 && pressedKey <= 126) {
                btScannerBuffer.append(pressedKey);
            }
        }
        return super.dispatchKeyEvent(event);
    }

    private void showModeSelectionForBTScan(String barcode) {
        String[] options = {"Bestand hinzufügen", "Bestand entnehmen", "Neu anlegen / Verknüpfen"};
        new AlertDialog.Builder(this)
                .setTitle("Scanner-Eingabe: " + barcode)
                .setItems(options, (dialog, which) -> {
                    switch (which) {
                        case 0: currentMode = ActionMode.ADD; handleScanResult(barcode); break;
                        case 1: currentMode = ActionMode.REMOVE; handleScanResult(barcode); break;
                        case 2: currentMode = ActionMode.CREATE; handleScanResult(barcode); break;
                    }
                })
                .setNegativeButton("Abbrechen", null)
                .show();
    }

    private void startScanFlow(ActionMode mode) {
        this.currentMode = mode;
        Intent intent = new Intent(this, ScannerActivity.class);
        scannerLauncher.launch(intent);
    }

    private void handleScanResult(String barcode) {
        String cleanBarcode = barcode.trim();
        if (currentMode == ActionMode.CREATE) {
            fetchProductNameFromOFF(cleanBarcode);
        } else {
            showQuantityDialog(cleanBarcode);
        }
    }

    private void fetchProductNameFromOFF(String barcode) {
        String url = "https://world.openfoodfacts.org/api/v0/product/" + barcode + ".json";
        httpClient.newCall(new Request.Builder().url(url).build()).enqueue(new Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                runOnUiThread(() -> showNameDialog(barcode, ""));
            }
            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) {
                String name = "";
                try (ResponseBody body = response.body()) {
                    if (response.isSuccessful() && body != null) {
                        JSONObject json = new JSONObject(body.string());
                        if (json.getInt("status") == 1) {
                            name = json.getJSONObject("product").optString("product_name", "");
                        }
                    }
                } catch (Exception ignored) {}
                final String finalName = name;
                runOnUiThread(() -> showNameDialog(barcode, finalName));
            }
        });
    }

    private void showNameDialog(String barcode, String prefilledName) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Neuer Artikel");
        builder.setMessage("Name für Barcode: " + barcode);
        
        final EditText input = new EditText(this);
        input.setPadding(50, 40, 50, 40);
        input.setText(prefilledName);
        input.setHint("z.B. Coca Cola 0.5L");
        
        builder.setView(input);
        builder.setPositiveButton("Speichern", (dialog, which) -> {
            String name = input.getText().toString().trim();
            if (!name.isEmpty()) executeBackendRequest(barcode, name, null);
        });
        builder.setNegativeButton("Abbrechen", null);
        builder.show();
    }

    private void showQuantityDialog(String barcode) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Menge erfassen");
        builder.setMessage("Wie viele Einheiten?");
        
        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setPadding(50, 40, 50, 40);
        input.setHint("Anzahl");
        
        builder.setView(input);
        builder.setPositiveButton("OK", (dialog, which) -> {
            String qty = input.getText().toString().trim();
            if (qty.isEmpty()) return;
            if (currentMode == ActionMode.ADD) showDatePicker(barcode, qty);
            else executeBackendRequest(barcode, qty, null);
        });
        builder.setNegativeButton("Abbrechen", null);
        builder.show();
    }

    private void showDatePicker(String barcode, String quantity) {
        this.pendingBarcode = barcode;
        this.pendingQuantity = quantity;
        
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Haltbarkeit");
        builder.setMessage("Wähle eine Methode für das MHD:");
        
        builder.setPositiveButton("Kalender", (d, w) -> {
            Calendar c = Calendar.getInstance();
            new DatePickerDialog(this, (view, y, m, day) -> {
                executeBackendRequest(barcode, quantity, String.format(Locale.US, "%04d-%02d-%02d", y, m + 1, day));
            }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
        });
        
        builder.setNeutralButton("MHD Scannen", (d, w) -> {
            Intent i = new Intent(this, ScannerActivity.class);
            i.putExtra("OCR_MODE", true);
            ocrLauncher.launch(i);
        });
        
        builder.setNegativeButton("Überspringen", (d, w) -> {
            executeBackendRequest(barcode, quantity, null);
        });
        
        builder.show();
    }

    private void executeBackendRequest(String barcode, String value, String mhd) {
        try {
            JSONObject json = new JSONObject();
            json.put("barcode", barcode.trim());
            if (currentMode == ActionMode.CREATE) {
                json.put("name", value);
            } else {
                json.put("menge", Integer.parseInt(value));
                if (mhd != null) json.put("mhd", mhd);
            }
            
            String endpoint = (currentMode == ActionMode.CREATE ? "artikel_anlegen" : 
                              (currentMode == ActionMode.ADD ? "hinzufuegen" : "entnehmen"));
            String url = BASE_URL + endpoint;

            Request.Builder rb = new Request.Builder()
                    .url(url)
                    .post(RequestBody.create(json.toString(), JSON_MEDIA_TYPE));
            
            if (!API_KEY.isEmpty()) rb.addHeader("X-API-Key", API_KEY);
            
            httpClient.newCall(rb.build()).enqueue(new Callback() {
                @Override public void onFailure(@NonNull Call call, @NonNull IOException e) {
                    runOnUiThread(() -> Toast.makeText(MainActivity.this, "Netzwerkfehler: " + e.getMessage(), Toast.LENGTH_LONG).show());
                }
                @Override public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                    final String resBody = response.body() != null ? response.body().string() : "";
                    runOnUiThread(() -> {
                        try {
                            JSONObject resJson = new JSONObject(resBody);
                            String message = resJson.optString("message", response.isSuccessful() ? "Erfolg!" : "Fehler");
                            if (response.isSuccessful()) {
                                Toast.makeText(MainActivity.this, "Buchung erfolgreich!", Toast.LENGTH_SHORT).show();
                            } else {
                                Toast.makeText(MainActivity.this, "Fehler: " + message, Toast.LENGTH_LONG).show();
                            }
                        } catch (Exception e) {
                            Toast.makeText(MainActivity.this, response.isSuccessful() ? "Erfolg!" : "Server-Fehler: " + response.code(), Toast.LENGTH_SHORT).show();
                        }
                    });
                }
            });
        } catch (Exception e) {
            Toast.makeText(this, "Systemfehler: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }
}
