package com.example.lagerverwaltung.ui.dialogs;

import android.content.Intent;
import android.view.KeyEvent;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import com.example.lagerverwaltung.R;
import com.example.lagerverwaltung.api.ProductLookup;
import com.example.lagerverwaltung.core.ActionMode;
import com.example.lagerverwaltung.data.AppDatabase;
import com.example.lagerverwaltung.data.entity.Lagerort;
import com.example.lagerverwaltung.network.BackendApi;
import com.example.lagerverwaltung.ui.ScannerActivity;
import com.example.lagerverwaltung.utils.ArticleManager;
import com.example.lagerverwaltung.utils.MassCreator;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;

public class ScanDialogManager {
    private final AppCompatActivity activity;
    private final ActivityResultLauncher<Intent> scannerLauncher, ocrLauncher;
    private final StringBuilder keyBuffer = new StringBuilder();
    private final Map<String, Integer> massScanMap = new LinkedHashMap<>();
    private final java.util.concurrent.ExecutorService executor = Executors.newSingleThreadExecutor();
    
    private ActionMode mode;
    private AlertDialog dialog;
    private EditText etBuffer;
    private TextView tvStatus, tvCount;
    private String activeBarcode, activeName, activeVar, activeCat, activeImg, activeLagerort;
    private int activeQty, activeCurrentStock;
    private boolean activeInternal;

    public ScanDialogManager(AppCompatActivity activity, ActivityResultLauncher<Intent> sL, ActivityResultLauncher<Intent> oL) {
        this.activity = activity; this.scannerLauncher = sL; this.ocrLauncher = oL;
    }

    public void startMode(ActionMode mode) {
        this.mode = mode; activeBarcode = null; activeQty = 0; activeCurrentStock = 0; massScanMap.clear();
        View v = activity.getLayoutInflater().inflate(R.layout.dialog_scan, null);
        tvStatus = v.findViewById(R.id.tvScanStatus);
        etBuffer = v.findViewById(R.id.etScanBuffer);
        tvCount = v.findViewById(R.id.tvScanCount);
        etBuffer.setShowSoftInputOnFocus(false);
        if (mode == ActionMode.MASS_CREATE) tvCount.setVisibility(View.VISIBLE);

        dialog = new MaterialAlertDialogBuilder(activity).setTitle(getModeTitle())
                .setView(v).setCancelable(false)
                .setNegativeButton(R.string.dialog_cancel, (d, w) -> dialog = null)
                .setNeutralButton(R.string.btn_camera, (d, w) -> scannerLauncher.launch(new Intent(activity, ScannerActivity.class)))
                .setPositiveButton(R.string.btn_confirm, (d, w) -> {}).create();

        etBuffer.setOnEditorActionListener((view, id, ev) -> {
            String b = etBuffer.getText().toString().trim();
            if (!b.isEmpty()) { etBuffer.setText(""); handleScanResult(b); }
            return true;
        });
        dialog.show();
        etBuffer.requestFocus();
    }

    private String getModeTitle() {
        if (mode == ActionMode.ADD) return activity.getString(R.string.mode_add);
        if (mode == ActionMode.REMOVE) return activity.getString(R.string.mode_remove);
        return activity.getString(R.string.mode_create);
    }

    public void handleScanResult(String barcode) {
        activity.findViewById(android.R.id.content).performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
        
        executor.execute(() -> {
            try (java.sql.Connection conn = com.example.lagerverwaltung.data.PostgresManager.getInstance().getConnection();
                 java.sql.PreparedStatement ps = conn.prepareStatement("SELECT name FROM lagerorte WHERE barcode = ?")) {
                ps.setString(1, barcode);
                try (java.sql.ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        final String loName = rs.getString(1);
                        activity.runOnUiThread(() -> {
                            activeLagerort = loName;
                            Toast.makeText(activity, "Lagerort gesetzt: " + activeLagerort, Toast.LENGTH_SHORT).show();
                            updateBatchUI();
                        });
                        return;
                    }
                }
            } catch (Exception e) {
                e.printStackTrace();
            }

            activity.runOnUiThread(() -> {
                if (mode == ActionMode.MASS_CREATE) {
                    massScanMap.put(barcode, massScanMap.getOrDefault(barcode, 0) + 1);
                    updateMassUI(); return;
                }
                if (activeBarcode == null || !activeBarcode.equals(barcode)) {
                    activeBarcode = barcode; activeQty = 1; lookupAndRefresh(barcode);
                } else {
                    activeQty++; updateBatchUI();
                }
            });
        });
    }

    private void lookupAndRefresh(String barcode) {
        ProductLookup.lookup(activity, barcode, new ProductLookup.LookupCallback() {
            @Override public void onSuccess(String n, String v, String c, String i, int s, boolean in) {
                activeName = n; activeVar = v; activeCat = c; activeImg = i; activeCurrentStock = s; activeInternal = in;
                activity.runOnUiThread(() -> updateBatchUI());
            }
            @Override public void onNotFound() {
                activity.runOnUiThread(() -> {
                    activeName = "Unbekannter Artikel"; 
                    activeVar = "Standard";
                    activeCat = "Unsortiert";
                    activeImg = "";
                    activeCurrentStock = 0;
                    activeInternal = false;
                    updateBatchUI();
                });
            }
            @Override public void onError(String m) { activeName = m; activity.runOnUiThread(() -> updateBatchUI()); }
        });
    }

    private void updateBatchUI() {
        if (dialog == null) return;
        StringBuilder sb = new StringBuilder();
        if (activeLagerort != null) sb.append("Lagerort: ").append(activeLagerort).append("\n");
        sb.append("Artikel: ").append(activeName).append("\nBarcode: ").append(activeBarcode);
        
        if (activeBarcode != null) {
            if (!activeInternal) {
                sb.append("\n(Wird neu angelegt)");
            } else {
                sb.append("\nAktueller Bestand: ").append(activeCurrentStock);
                sb.append("\nNeue Buchung: ").append(activeQty);
            }
        }
        
        tvStatus.setText(sb.toString());
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setText(activity.getString(R.string.btn_confirm) + " (" + activeQty + ")");
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (mode == ActionMode.REMOVE) {
                executeFinalRequest(null);
                dialog.dismiss();
            } else if (!activeInternal) {
                showCreateFlow();
                dialog.dismiss();
            } else {
                startOcr();
                dialog.dismiss();
            }
        });
    }

    private void showNameInputDialog() {
        LinearLayout layout = new LinearLayout(activity);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(60, 20, 60, 0);
        
        final EditText et = new EditText(activity);
        et.setHint("Name des Artikels");
        if (activeName != null && !activeName.equals("Unbekannter Artikel")) et.setText(activeName);
        layout.addView(et);

        new MaterialAlertDialogBuilder(activity)
                .setTitle("Name festlegen")
                .setView(layout)
                .setPositiveButton("Speichern & Weiter", (d, w) -> {
                    String name = et.getText().toString().trim();
                    if (!name.isEmpty()) {
                        activeName = name;
                        showCreateFlow();
                        if (dialog != null) dialog.dismiss();
                    } else {
                        Toast.makeText(activity, "Name erforderlich!", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Abbrechen", null)
                .show();
    }

    private void updateMassUI() {
        int total = massScanMap.values().stream().mapToInt(i -> i).sum();
        tvStatus.setText("Gescannt: " + massScanMap.size() + " Typen");
        tvCount.setText("Gesamtmenge: " + total);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setText("Verarbeiten (" + total + ")");
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> { dialog.dismiss(); startMassProcess(); });
    }

    private void startMassProcess() {
        List<String> list = new ArrayList<>(massScanMap.keySet());
        MassCreator.processNext(activity, list, 0, massScanMap, new MassCreator.MassCallback() {
            @Override public void onProgress(String b, String n, String v, String c, String i, int q, List<String> l, int idx) {
                activity.runOnUiThread(() -> showManualCreateForMass(b, n, v, c, i, q, l, idx));
            }
            @Override public void onExecuteRequest(String b, int q) { executeFinalRequestForMass(b, q); }
            @Override public void onFinished() { activity.runOnUiThread(() -> Toast.makeText(activity, R.string.success_all_processed, Toast.LENGTH_LONG).show()); }
        });
    }

    private void showManualCreateForMass(String b, String n, String v, String c, String i, int q, List<String> l, int idx) {
        // Falls bei Massenerstellung der Name unbekannt ist, auch hier fragen
        if (n == null || n.equals("Unbekannter Artikel") || n.isEmpty()) {
            LinearLayout layout = new LinearLayout(activity);
            layout.setOrientation(LinearLayout.VERTICAL);
            layout.setPadding(60, 20, 60, 0);
            final EditText et = new EditText(activity);
            et.setHint("Name für Barcode " + b);
            layout.addView(et);

            new MaterialAlertDialogBuilder(activity)
                .setTitle("Unbekannter Artikel")
                .setView(layout)
                .setCancelable(false)
                .setPositiveButton("OK", (d, w) -> {
                    String name = et.getText().toString().trim();
                    if (name.isEmpty()) name = "Unbekannt_" + b;
                    final String finalName = name;
                    MassCreator.createArticleVariantAndStock(activity, b, finalName, v, c, i, activeLagerort, q, l, idx, massScanMap, new MassCreator.MassCallback() {
                        @Override public void onProgress(String b, String n, String v, String c, String i, int q, List<String> l, int idx) { activity.runOnUiThread(() -> showManualCreateForMass(b, n, v, c, i, q, l, idx)); }
                        @Override public void onExecuteRequest(String b, int q) { executeFinalRequestForMass(b, q); }
                        @Override public void onFinished() { activity.runOnUiThread(() -> Toast.makeText(activity, R.string.success_all_processed, Toast.LENGTH_LONG).show()); }
                    });
                }).show();
        } else {
            MassCreator.createArticleVariantAndStock(activity, b, n, v, c, i, activeLagerort, q, l, idx, massScanMap, new MassCreator.MassCallback() {
                 @Override public void onProgress(String b, String n, String v, String c, String i, int q, List<String> l, int idx) { activity.runOnUiThread(() -> showManualCreateForMass(b, n, v, c, i, q, l, idx)); }
                 @Override public void onExecuteRequest(String b, int q) { executeFinalRequestForMass(b, q); }
                 @Override public void onFinished() { activity.runOnUiThread(() -> Toast.makeText(activity, R.string.success_all_processed, Toast.LENGTH_LONG).show()); }
            });
        }
    }

    private void startOcr() {
        Intent i = new Intent(activity, ScannerActivity.class); i.putExtra("OCR_MODE", true); ocrLauncher.launch(i);
    }

    public void executeFinalRequest(String mhd) {
        BackendApi.executeMovement(activity, mode == ActionMode.REMOVE ? ActionMode.REMOVE : ActionMode.ADD, activeBarcode, activeQty, mhd, activeLagerort, new BackendApi.ApiCallback() {
            @Override public void onSuccess(String r) { activity.runOnUiThread(() -> Toast.makeText(activity, "Erfolg!", Toast.LENGTH_SHORT).show()); }
            @Override public void onError(String m) { activity.runOnUiThread(() -> Toast.makeText(activity, "Buchungsfehler: " + m, Toast.LENGTH_LONG).show()); }
        });
    }

    private void executeFinalRequestForMass(String b, int q) {
        BackendApi.executeMovement(activity, ActionMode.ADD, b, q, null, activeLagerort, new BackendApi.ApiCallback() {
            @Override public void onSuccess(String r) {} @Override public void onError(String m) {}
        });
    }

    private void showCreateFlow() {
        LinearLayout layout = new LinearLayout(activity);
        layout.setOrientation(LinearLayout.VERTICAL);
        int p = (int) (16 * activity.getResources().getDisplayMetrics().density);
        layout.setPadding(p, p, p, 0);

        final EditText etName = new EditText(activity);
        etName.setHint("Produktname");
        etName.setText(activeName);
        layout.addView(etName);

        final EditText etVar = new EditText(activity);
        etVar.setHint("Variante (z.B. 500g)");
        etVar.setText(activeVar);
        layout.addView(etVar);

        final com.google.android.material.textfield.MaterialAutoCompleteTextView etCat = new com.google.android.material.textfield.MaterialAutoCompleteTextView(activity);
        etCat.setHint("Warengruppe");
        layout.addView(etCat);

        final com.google.android.material.textfield.MaterialAutoCompleteTextView etOrt = new com.google.android.material.textfield.MaterialAutoCompleteTextView(activity);
        etOrt.setHint("Lagerort");
        if (activeLagerort != null) etOrt.setText(activeLagerort);
        layout.addView(etOrt);

        // Load existing categories and locations for autocomplete
        Executors.newSingleThreadExecutor().execute(() -> {
            List<String> cats = AppDatabase.getDatabase(activity).lagerDao().getAllArtikel().stream()
                    .map(a -> a.kategorie).filter(java.util.Objects::nonNull).distinct().sorted().collect(java.util.stream.Collectors.toList());
            List<String> locations = AppDatabase.getDatabase(activity).lagerDao().getAllLagerorte().stream()
                    .map(l -> l.name).sorted().collect(java.util.stream.Collectors.toList());
            
            activity.runOnUiThread(() -> {
                etCat.setAdapter(new android.widget.ArrayAdapter<>(activity, android.R.layout.simple_dropdown_item_1line, cats));
                etOrt.setAdapter(new android.widget.ArrayAdapter<>(activity, android.R.layout.simple_dropdown_item_1line, locations));
            });
        });

        new MaterialAlertDialogBuilder(activity)
                .setTitle("Neuen Artikel anlegen")
                .setView(layout)
                .setPositiveButton("Speichern", (d, w) -> {
                    activeName = etName.getText().toString().trim();
                    activeVar = etVar.getText().toString().trim();
                    activeCat = etCat.getText().toString().trim();
                    activeLagerort = etOrt.getText().toString().trim();

                    if (activeName.isEmpty()) {
                        Toast.makeText(activity, "Name erforderlich", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    ArticleManager.createComplete(activity, activeBarcode, activeName, activeVar, activeCat, activeImg, activeLagerort, new ArticleManager.ArticleCallback() {
                        @Override public void onSuccess(String m) { activity.runOnUiThread(() -> startOcr()); }
                        @Override public void onError(String m) { activity.runOnUiThread(() -> Toast.makeText(activity, "Fehler: " + m, Toast.LENGTH_SHORT).show()); }
                    });
                })
                .setNegativeButton("Abbrechen", null)
                .show();
    }

    public void dismiss() {
        if (dialog != null && dialog.isShowing()) {
            dialog.dismiss();
        }
        dialog = null;
    }

    public boolean onKeyEvent(KeyEvent event) {
        if (dialog != null && dialog.isShowing()) return false;
        if (event.getKeyCode() == KeyEvent.KEYCODE_ENTER) {
            if (event.getAction() == KeyEvent.ACTION_DOWN) {
                String b = keyBuffer.toString().trim(); keyBuffer.setLength(0);
                if (!b.isEmpty()) handleScanResult(b);
            }
            return true;
        }
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            char c = (char) event.getUnicodeChar();
            if (c >= 32 && c <= 126) keyBuffer.append(c);
        }
        return false;
    }
}
