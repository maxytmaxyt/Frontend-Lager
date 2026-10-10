package de.smartlager.app.ui.dialogs;

import android.content.Intent;
import android.view.KeyEvent;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.ArrayAdapter;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.inputmethod.EditorInfo;
import androidx.activity.result.ActivityResultLauncher;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import com.bumptech.glide.Glide;
import de.smartlager.app.R;
import de.smartlager.app.config.LagerConfig;
import de.smartlager.app.api.ProductLookup;
import de.smartlager.app.core.ActionMode;
import de.smartlager.app.data.repository.LagerRepository;
import de.smartlager.app.data.storage.ScanSettingsStore;
import de.smartlager.app.data.repository.InventoryRepository;
import de.smartlager.app.ui.ScannerActivity;
import de.smartlager.app.data.repository.ArticleCreator;
import de.smartlager.app.utils.MassCreator;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ScanDialogManager {
    private final AppCompatActivity activity;
    private final ActivityResultLauncher<Intent> scannerLauncher, ocrLauncher;
    private final StringBuilder keyBuffer = new StringBuilder();
    private final Map<String, Integer> massScanMap = new LinkedHashMap<>();

    private ActionMode mode;
    private AlertDialog dialog;
    private EditText etBuffer;
    private EditText etQuantity;
    private com.google.android.material.textfield.MaterialAutoCompleteTextView etStockLocation;
    private TextView tvStatus, tvCount, tvDialogArticleName, tvDialogCurrentStock;
    private ImageView ivDialogImage;
    private android.widget.ImageButton btnToggleKeyboard;
    private String activeBarcode, activeName, activeVar, activeCat, activeImg, activeLagerort;
    private int activeQty, activeCurrentStock;
    private boolean activeInternal;
    private boolean isJustCreated = false;
    private boolean isSoftInputEnabled = false;

    public ScanDialogManager(AppCompatActivity activity,
                             ActivityResultLauncher<Intent> sL,
                             ActivityResultLauncher<Intent> oL) {
        this.activity = activity; this.scannerLauncher = sL; this.ocrLauncher = oL;
    }

    public void startMode(ActionMode mode) {
        this.mode = mode; activeBarcode = null; activeQty = 0; activeCurrentStock = 0; activeLagerort = null; isJustCreated = false; massScanMap.clear();
        View v = activity.getLayoutInflater().inflate(R.layout.dialog_scan, null);
        tvStatus = v.findViewById(R.id.tvScanStatus);
        etBuffer = v.findViewById(R.id.etScanBuffer);
        etQuantity = v.findViewById(R.id.etQuantity);
        etStockLocation = v.findViewById(R.id.etStockLocation);
        tvDialogArticleName = v.findViewById(R.id.tvDialogArticleName);
        tvDialogCurrentStock = v.findViewById(R.id.tvDialogCurrentStock);
        ivDialogImage = v.findViewById(R.id.ivDialogImage);
        tvCount  = v.findViewById(R.id.tvScanCount);
        btnToggleKeyboard = v.findViewById(R.id.btnToggleKeyboard);

        etBuffer.setShowSoftInputOnFocus(isSoftInputEnabled);
        if (btnToggleKeyboard != null) {
            btnToggleKeyboard.setOnClickListener(view -> {
                isSoftInputEnabled = !isSoftInputEnabled;
                etBuffer.setShowSoftInputOnFocus(isSoftInputEnabled);
                android.view.inputmethod.InputMethodManager imm = (android.view.inputmethod.InputMethodManager)
                    activity.getSystemService(android.content.Context.INPUT_METHOD_SERVICE);
                if (isSoftInputEnabled) { etBuffer.requestFocus(); imm.showSoftInput(etBuffer, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT); }
                else imm.hideSoftInputFromWindow(etBuffer.getWindowToken(), 0);
            });
        }

        if (mode == ActionMode.MASS_CREATE) tvCount.setVisibility(View.VISIBLE);

        dialog = new MaterialAlertDialogBuilder(activity).setTitle(getModeTitle())
            .setView(v).setCancelable(false)
            .setNegativeButton(R.string.dialog_cancel, (d, w) -> dialog = null)
            .setNeutralButton(R.string.btn_camera, (d, w) -> scannerLauncher.launch(new Intent(activity, ScannerActivity.class)))
            .setPositiveButton(R.string.btn_confirm, (d, w) -> {}).create();

        etBuffer.setOnEditorActionListener((view, id, ev) -> {
            if (id == EditorInfo.IME_ACTION_SEARCH || id == EditorInfo.IME_ACTION_DONE ||
                (ev != null && ev.getKeyCode() == KeyEvent.KEYCODE_ENTER && ev.getAction() == KeyEvent.ACTION_DOWN)) {
                submitScanBuffer();
                return true;
            }
            return false;
        });
        etBuffer.setOnKeyListener((view, keyCode, event) -> {
            if (keyCode == KeyEvent.KEYCODE_ENTER && event.getAction() == KeyEvent.ACTION_DOWN) {
                submitScanBuffer();
                return true;
            }
            return false;
        });
        etQuantity.setText("1");
        etQuantity.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                try { activeQty = Integer.parseInt(s.toString()); }
                catch (NumberFormatException e) { activeQty = 0; }
                if (activeBarcode != null) updateBatchUI();
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        etStockLocation.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                activeLagerort = s.toString().trim();
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        etStockLocation.setOnClickListener(view -> etStockLocation.showDropDown());
        LagerRepository.fetchLagerortNames(new LagerRepository.Callback<List<String>>() {
            @Override public void onResult(List<String> names) {
                etStockLocation.setAdapter(new ArrayAdapter<>(activity, android.R.layout.simple_dropdown_item_1line, names));
            }
            @Override public void onError(String message) {}
        });
        v.findViewById(R.id.btnDecrement).setOnClickListener(view -> setQuantity(activeQty - 1));
        v.findViewById(R.id.btnIncrement).setOnClickListener(view -> setQuantity(activeQty + 1));
        dialog.show();
        etBuffer.requestFocus();
        if (mode != ActionMode.MASS_CREATE) {
            ScanSettingsStore.load(activity, new ScanSettingsStore.LoadCallback() {
                @Override public void onLoaded(int defaultQuantity, String defaultLocation) {
                    if (dialog == null || !dialog.isShowing() || activeBarcode != null) return;
                    if ("1".contentEquals(etQuantity.getText()) && defaultQuantity != 1) {
                        setQuantity(defaultQuantity);
                    }
                    if (etStockLocation.getText().toString().trim().isEmpty() && !defaultLocation.isEmpty()) {
                        etStockLocation.setText(defaultLocation, false);
                    }
                }
            });
        }
    }

    private void submitScanBuffer() {
        String barcode = etBuffer.getText().toString().trim();
        etBuffer.setText("");
        etBuffer.requestFocus();
        if (!barcode.isEmpty()) handleScanResult(barcode);
    }

    private void setQuantity(int quantity) {
        if (etQuantity == null) return;
        etQuantity.setText(String.valueOf(Math.max(1, quantity)));
        etQuantity.setSelection(etQuantity.length());
    }

    private String getModeTitle() {
        if (mode == ActionMode.ADD) return activity.getString(R.string.mode_add);
        if (mode == ActionMode.REMOVE) return activity.getString(R.string.mode_remove);
        return activity.getString(R.string.mode_create);
    }

    public void handleScanResult(String barcode) {
        if (barcode == null || barcode.isEmpty()) return;
        View root = activity.findViewById(android.R.id.content);
        if (root != null) root.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);

        // Erst prüfen ob Barcode ein Lagerort ist
        LagerRepository.findLagerortByBarcode(barcode, new LagerRepository.Callback<String>() {
            @Override public void onResult(String lagerortName) {
                if (lagerortName != null) {
                    activeLagerort = lagerortName;
                    if (etStockLocation != null) etStockLocation.setText(lagerortName, false);
                    Toast.makeText(activity, "Lagerort gesetzt: " + activeLagerort, Toast.LENGTH_SHORT).show();
                    updateBatchUI();
                } else {
                    handleProductBarcode(barcode);
                }
            }
            @Override public void onError(String msg) { handleProductBarcode(barcode); }
        });
    }

    private void handleProductBarcode(String barcode) {
        if (mode == ActionMode.MASS_CREATE) {
            massScanMap.put(barcode, massScanMap.getOrDefault(barcode, 0) + 1);
            updateMassUI(); return;
        }
        if (activeBarcode == null || !activeBarcode.equals(barcode)) {
            activeBarcode = barcode; activeQty = 1; isJustCreated = false;
            activeName = null; activeVar = ""; activeCat = "Unsortiert"; activeImg = "";
            activeCurrentStock = 0; activeInternal = false;
            setQuantity(activeQty);
            lookupAndRefresh(barcode);
        } else {
            setQuantity(activeQty + 1);
        }
    }

    private void lookupAndRefresh(String barcode) {
        if (tvStatus != null) tvStatus.setText("Suche läuft: " + barcode + "...");
        ProductLookup.lookup(activity, barcode, new ProductLookup.LookupCallback() {
            @Override public void onSuccess(String n, String v, String c, String i, int s, boolean in) {
                activity.runOnUiThread(() -> {
                    if (!barcode.equals(activeBarcode) || dialog == null) return;
                    activeName = n; activeVar = v; activeCat = c; activeImg = i;
                    activeCurrentStock = s; activeInternal = in;
                    updateBatchUI();
                    if (!in && mode != ActionMode.MASS_CREATE) showCreateFlow();
                });
            }
            @Override public void onNotFound() {
                activity.runOnUiThread(() -> {
                    if (!barcode.equals(activeBarcode) || dialog == null) return;
                    activeName = "Unbekannter Artikel"; activeVar = ""; activeCat = "Unsortiert";
                    activeImg = ""; activeCurrentStock = 0; activeInternal = false;
                    if (tvStatus != null) tvStatus.setText("Nicht gefunden: " + barcode + "\n(Klicke Bestätigen zum manuellen Anlegen)");
                    updateBatchUI();
                });
            }
            @Override public void onError(String m) {
                activity.runOnUiThread(() -> {
                    if (!barcode.equals(activeBarcode) || dialog == null) return;
                    activeName = "Unbekannter Artikel"; activeVar = ""; activeCat = "Unsortiert";
                    activeImg = ""; activeCurrentStock = 0; activeInternal = false;
                    if (tvStatus != null) tvStatus.setText("Offline / Nicht gefunden: " + barcode + "\n(Klicke Bestätigen zum manuellen Anlegen)");
                    updateBatchUI();
                });
            }
        });
    }

    private void updateBatchUI() {
        if (dialog == null) return;
        StringBuilder sb = new StringBuilder();
        if (activeLagerort != null && !activeLagerort.isEmpty()) sb.append("Lagerort: ").append(activeLagerort).append("\n");
        if (activeBarcode == null) {
            sb.append("Warten auf Barcode...");
        } else {
            sb.append("Artikel: ").append(activeName).append("\nBarcode: ").append(activeBarcode);
            if (!activeInternal) sb.append("\n(Wird neu angelegt)");
            else sb.append("\nAktueller Bestand: ").append(activeCurrentStock).append("\nNeue Buchung: ").append(activeQty);
        }
        tvStatus.setText(sb.toString());
        tvDialogArticleName.setText(activeBarcode == null ? "—" : activeName == null ? "Artikel wird gesucht..." : activeName);
        tvDialogCurrentStock.setText(activeBarcode == null ? "Aktueller Bestand: —" : activeInternal
            ? "Aktueller Bestand: " + activeCurrentStock : "Noch nicht im Bestand");
        ivDialogImage.clearColorFilter();
        if (activeImg != null && !activeImg.isEmpty()) {
            Object image = activeImg;
            if (activeImg.startsWith("/")) {
                java.io.File imageFile = new java.io.File(activeImg);
                image = imageFile.exists() ? imageFile : LagerConfig.BASE_URL.replaceAll("/$", "") + activeImg;
            }
            Glide.with(activity).load(image).placeholder(android.R.drawable.ic_menu_gallery)
                .error(android.R.drawable.ic_menu_report_image).centerInside().into(ivDialogImage);
        } else {
            Glide.with(activity).clear(ivDialogImage);
            ivDialogImage.setImageResource(android.R.drawable.ic_menu_gallery);
        }
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setText("Buchen (" + activeQty + ")");
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (activeBarcode == null) return;
            if (activeQty < 1) {
                Toast.makeText(activity, "Menge muss mindestens 1 sein", Toast.LENGTH_SHORT).show();
                return;
            }
            if (mode != ActionMode.REMOVE) {
                activeLagerort = etStockLocation.getText().toString().trim();
                ScanSettingsStore.save(activity, activeQty, activeLagerort);
            }
            if (mode == ActionMode.REMOVE) {
                if (activeInternal) { executeFinalRequest(null); dialog.dismiss(); }
                else Toast.makeText(activity, "Artikel nicht im Bestand!", Toast.LENGTH_SHORT).show();
            } else if (!activeInternal) {
                showCreateFlow();
            } else {
                activeLagerort = etStockLocation.getText().toString().trim();
                startOcr(); dialog.dismiss();
            }
        });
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
        String name = (n == null || n.isEmpty() || n.equals("Unbekannter Artikel")) ? null : n;
        if (name == null) {
            LinearLayout layout = new LinearLayout(activity);
            layout.setOrientation(LinearLayout.VERTICAL); layout.setPadding(60, 20, 60, 0);
            final EditText et = new EditText(activity); et.setHint("Name für Barcode " + b); layout.addView(et);
            new MaterialAlertDialogBuilder(activity).setTitle("Unbekannter Artikel").setView(layout).setCancelable(false)
                .setPositiveButton("OK", (d, w) -> {
                    String entered = et.getText().toString().trim();
                    if (entered.isEmpty()) entered = "Unbekannt_" + b;
                    final String fn = entered;
                    MassCreator.createArticleVariantAndStock(activity, b, fn, v, c, i, activeLagerort, q, l, idx, massScanMap, massCallback());
                }).show();
        } else {
            MassCreator.createArticleVariantAndStock(activity, b, n, v, c, i, activeLagerort, q, l, idx, massScanMap, massCallback());
        }
    }

    private MassCreator.MassCallback massCallback() {
        return new MassCreator.MassCallback() {
            @Override public void onProgress(String b, String n, String v, String c, String i, int q, List<String> l, int idx) { activity.runOnUiThread(() -> showManualCreateForMass(b, n, v, c, i, q, l, idx)); }
            @Override public void onExecuteRequest(String b, int q) { executeFinalRequestForMass(b, q); }
            @Override public void onFinished() { activity.runOnUiThread(() -> Toast.makeText(activity, R.string.success_all_processed, Toast.LENGTH_LONG).show()); }
        };
    }

    private void startOcr() {
        Intent i = new Intent(activity, ScannerActivity.class); i.putExtra("OCR_MODE", true); ocrLauncher.launch(i);
    }

    public void executeFinalRequest(String mhd) {
        if (isJustCreated) {
            isJustCreated = false;
            if (mhd != null && !mhd.isEmpty()) {
                InventoryRepository.updateLatestMhd(activity, activeBarcode, mhd, new InventoryRepository.ApiCallback() {
                    @Override public void onSuccess(String r) { activity.runOnUiThread(() -> Toast.makeText(activity, "Erfolgreich angelegt!", Toast.LENGTH_SHORT).show()); }
                    @Override public void onError(String m)   { activity.runOnUiThread(() -> Toast.makeText(activity, "Fehler: " + m, Toast.LENGTH_LONG).show()); }
                });
            } else {
                Toast.makeText(activity, "Erfolgreich angelegt!", Toast.LENGTH_SHORT).show();
            }
            return;
        }

        InventoryRepository.executeMovement(activity,
            mode == ActionMode.REMOVE ? ActionMode.REMOVE : ActionMode.ADD,
            activeBarcode, activeQty, mhd, activeLagerort, activeVar,
            new InventoryRepository.ApiCallback() {
                @Override public void onSuccess(String r) { activity.runOnUiThread(() -> Toast.makeText(activity, "Erfolg!", Toast.LENGTH_SHORT).show()); }
                @Override public void onError(String m)   { activity.runOnUiThread(() -> Toast.makeText(activity, "Buchungsfehler: " + m, Toast.LENGTH_LONG).show()); }
            });
    }

    private void executeFinalRequestForMass(String b, int q) {
        InventoryRepository.executeMovement(activity, ActionMode.ADD, b, q, null, activeLagerort,
            new InventoryRepository.ApiCallback() {
                @Override public void onSuccess(String r) {}
                @Override public void onError(String m) {}
            });
    }

    private void showCreateFlow() {
        LinearLayout layout = new LinearLayout(activity);
        layout.setOrientation(LinearLayout.VERTICAL);
        int p = (int)(16 * activity.getResources().getDisplayMetrics().density);
        layout.setPadding(p, p, p, 0);

        final EditText etName = new EditText(activity); etName.setHint("Produktname"); etName.setText(activeName); layout.addView(etName);
        final EditText etVar  = new EditText(activity); etVar.setHint("Variante (z.B. 500g)"); etVar.setText(activeVar); layout.addView(etVar);
        final com.google.android.material.textfield.MaterialAutoCompleteTextView etCat =
            new com.google.android.material.textfield.MaterialAutoCompleteTextView(activity);
        etCat.setHint("Warengruppe"); etCat.setText(activeCat); etCat.setThreshold(1);
        etCat.setOnClickListener(v -> etCat.showDropDown());
        etCat.setOnFocusChangeListener((v, hasFocus) -> { if (hasFocus) etCat.showDropDown(); });
        layout.addView(etCat);

        final com.google.android.material.textfield.MaterialAutoCompleteTextView etOrt =
            new com.google.android.material.textfield.MaterialAutoCompleteTextView(activity);
        etOrt.setHint("Lagerort"); if (activeLagerort != null) etOrt.setText(activeLagerort); etOrt.setThreshold(1);
        etOrt.setOnClickListener(v -> etOrt.showDropDown());
        etOrt.setOnFocusChangeListener((v, hasFocus) -> { if (hasFocus) etOrt.showDropDown(); });
        layout.addView(etOrt);

        LagerRepository.fetchCategories(new LagerRepository.Callback<List<String>>() {
            @Override public void onResult(List<String> cats) {
                etCat.setAdapter(new android.widget.ArrayAdapter<>(activity, android.R.layout.simple_dropdown_item_1line, cats));
            }
            @Override public void onError(String m) {}
        });
        LagerRepository.fetchLagerortNames(new LagerRepository.Callback<List<String>>() {
            @Override public void onResult(List<String> names) {
                etOrt.setAdapter(new android.widget.ArrayAdapter<>(activity, android.R.layout.simple_dropdown_item_1line, names));
            }
            @Override public void onError(String m) {}
        });

        new MaterialAlertDialogBuilder(activity).setTitle("Neuen Artikel anlegen").setView(layout)
            .setPositiveButton("Speichern", (d, w) -> {
                activeName    = etName.getText().toString().trim();
                activeVar     = etVar.getText().toString().trim();
                activeCat     = etCat.getText().toString().trim();
                activeLagerort = etOrt.getText().toString().trim();
                if (activeName.isEmpty()) { Toast.makeText(activity, "Name erforderlich", Toast.LENGTH_SHORT).show(); return; }
                int qtyToCreate = activeQty > 0 ? activeQty : 1;
                ScanSettingsStore.save(activity, qtyToCreate, activeLagerort);
                ArticleCreator.createComplete(activity, activeBarcode, activeName, activeVar, activeCat, activeImg, activeLagerort, qtyToCreate,
                    new ArticleCreator.ArticleCallback() {
                        @Override public void onSuccess(String m) {
                            activity.runOnUiThread(() -> {
                                activeInternal = true;
                                isJustCreated = true;
                                startOcr();
                                if (dialog != null) dialog.dismiss();
                            });
                        }
                        @Override public void onError(String m) {
                            activity.runOnUiThread(() -> Toast.makeText(activity, "Fehler: " + m, Toast.LENGTH_SHORT).show());
                        }
                    });
            })
            .setNegativeButton("Abbrechen", null).show();
    }

    public void dismiss() { if (dialog != null && dialog.isShowing()) dialog.dismiss(); dialog = null; }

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
