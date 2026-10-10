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

        View btnManualNoBarcode = v.findViewById(R.id.btnManualNoBarcode);
        if (btnManualNoBarcode != null) {
            btnManualNoBarcode.setOnClickListener(view -> {
                if (dialog != null) {
                    dialog.dismiss();
                    dialog = null;
                }
                ArticleDialogHelper.showAddManualArticleDialog(activity, () ->
                    Toast.makeText(activity, "Artikel ohne Barcode angelegt", Toast.LENGTH_SHORT).show()
                );
            });
        }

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

    public void handleScanResult(String barcode) {
        if (dialog == null || !dialog.isShowing()) startMode(ActionMode.ADD);
        etBuffer.setText(barcode); submitScanBuffer();
    }

    public boolean onKeyEvent(KeyEvent event) {
        if (dialog == null || !dialog.isShowing()) return false;
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            int keyCode = event.getKeyCode();
            if (keyCode == KeyEvent.KEYCODE_ENTER) { submitScanBuffer(); return true; }
            char c = (char) event.getUnicodeChar();
            if (c >= '0' && c <= '9' || Character.isLetter(c)) keyBuffer.append(c);
        }
        return false;
    }

    public void dismiss() {
        if (dialog != null && dialog.isShowing()) dialog.dismiss();
    }

    private void submitScanBuffer() {
        String input = etBuffer.getText().toString().trim();
        if (input.isEmpty() && keyBuffer.length() > 0) { input = keyBuffer.toString(); keyBuffer.setLength(0); }
        if (!input.isEmpty()) processScannedBarcode(input);
        etBuffer.setText("");
    }

    private void processScannedBarcode(String barcode) {
        if (mode == ActionMode.MASS_CREATE) {
            int current = massScanMap.getOrDefault(barcode, 0);
            massScanMap.put(barcode, current + 1);
            activeBarcode = barcode;
            tvStatus.setText("Erfasst: " + barcode + " (" + (current + 1) + "x)");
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
                    if (tvStatus != null) tvStatus.setText("Suchfehler: " + m);
                });
            }
        });
    }

    private void showCreateFlow() {
        EditText nameInput = new EditText(activity); nameInput.setHint("Artikelname"); nameInput.setText(activeName);
        EditText catInput = new EditText(activity); catInput.setHint("Kategorie"); catInput.setText(activeCat);
        EditText varInput = new EditText(activity); varInput.setHint("Variante / Packungsgröße"); varInput.setText(activeVar);

        LinearLayout layout = new LinearLayout(activity); layout.setOrientation(LinearLayout.VERTICAL); layout.setPadding(50, 20, 50, 0);
        layout.addView(nameInput); layout.addView(catInput); layout.addView(varInput);

        new MaterialAlertDialogBuilder(activity).setTitle("Artikel neu anlegen")
            .setView(layout)
            .setPositiveButton("Speichern & Buchen", (d, w) -> {
                String n = nameInput.getText().toString().trim();
                String c = catInput.getText().toString().trim();
                String v = varInput.getText().toString().trim();
                if (!n.isEmpty()) {
                    ArticleCreator.createComplete(activity, activeBarcode, n, v, c, activeImg, activeLagerort, activeQty, new ArticleCreator.ArticleCallback() {
                        @Override public void onSuccess(String msg) {
                            activity.runOnUiThread(() -> {
                                isJustCreated = true;
                                activeName = n; activeCat = c; activeVar = v; activeInternal = true;
                                Toast.makeText(activity, "Artikel angelegt & gebucht!", Toast.LENGTH_SHORT).show();
                                updateBatchUI();
                            });
                        }
                        @Override public void onError(String msg) {
                            activity.runOnUiThread(() -> Toast.makeText(activity, "Fehler: " + msg, Toast.LENGTH_LONG).show());
                        }
                    });
                }
            }).setNegativeButton("Abbrechen", null).show();
    }

    private void updateBatchUI() {
        if (tvStatus != null) tvStatus.setText(activeBarcode != null ? "Aktiv: " + activeBarcode : "Warten...");
        if (tvDialogArticleName != null) tvDialogArticleName.setText(activeName != null ? activeName : "—");
        if (tvDialogCurrentStock != null) tvDialogCurrentStock.setText("Aktueller Bestand: " + activeCurrentStock);
        if (ivDialogImage != null && activeImg != null && !activeImg.isEmpty()) {
            Glide.with(activity).load(activeImg).placeholder(android.R.drawable.ic_menu_gallery).into(ivDialogImage);
        } else if (ivDialogImage != null) {
            Glide.with(activity).clear(ivDialogImage);
        }
        if (dialog != null) {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> executeFinalRequest(activeBarcode));
        }
    }

    private void updateMassUI() {
        if (tvCount != null) tvCount.setText("Erfasst: " + massScanMap.size() + " verschiedene Barcodes");
        if (dialog != null) {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
                if (massScanMap.isEmpty()) { dialog.dismiss(); return; }
                List<String> list = new ArrayList<>(massScanMap.keySet());
                dialog.dismiss();
                MassCreator.processNext(activity, list, 0, massScanMap, new MassCreator.MassCallback() {
                    @Override public void onProgress(String b, String pn, String pv, String c, String img, int q, List<String> l, int idx) {
                        // handled inside MassCreator
                    }
                    @Override public void onExecuteRequest(String b, int q) {
                        InventoryRepository.executeMovement(activity, ActionMode.ADD, b, q, null, activeLagerort, new InventoryRepository.ApiCallback() {
                            @Override public void onSuccess(String r) {}
                            @Override public void onError(String m) {}
                        });
                    }
                    @Override public void onFinished() {
                        Toast.makeText(activity, "Massen-Erfassung abgeschlossen!", Toast.LENGTH_SHORT).show();
                    }
                });
            });
        }
    }

    public void executeFinalRequest(String barcode) {
        if (barcode == null || barcode.isEmpty()) return;
        String mhd = null;
        if (dialog != null) {
            EditText etMhd = dialog.findViewById(R.id.etMhd);
            if (etMhd != null) mhd = etMhd.getText().toString().trim();
        }
        final String finalMhd = (mhd == null || mhd.isEmpty()) ? null : mhd;
        InventoryRepository.executeMovement(activity, mode, barcode, activeQty, finalMhd, activeLagerort, activeVar, new InventoryRepository.ApiCallback() {
            @Override public void onSuccess(String response) {
                activity.runOnUiThread(() -> {
                    Toast.makeText(activity, response, Toast.LENGTH_SHORT).show();
                    if (dialog != null && dialog.isShowing()) dialog.dismiss();
                });
            }
            @Override public void onError(String message) {
                activity.runOnUiThread(() -> Toast.makeText(activity, "Fehler: " + message, Toast.LENGTH_LONG).show());
            }
        });
    }

    private void setQuantity(int q) {
        activeQty = Math.max(1, q);
        if (etQuantity != null) etQuantity.setText(String.valueOf(activeQty));
    }

    private String getModeTitle() {
        if (mode == null) return "Scan";
        switch (mode) {
            case ADD: return "Wareneingang";
            case REMOVE: return "Bestand entnehmen";
            case CREATE: return "Artikel anlegen";
            case MASS_CREATE: return "Massen-Erfassung";
            default: return "Scan";
        }
    }
}
