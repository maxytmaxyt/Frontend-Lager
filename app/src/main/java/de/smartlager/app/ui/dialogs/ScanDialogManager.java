package de.smartlager.app.ui.dialogs;

import android.content.Context;
import android.content.Intent;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import com.bumptech.glide.Glide;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import de.smartlager.app.R;
import de.smartlager.app.api.ProductLookup;
import de.smartlager.app.core.ActionMode;
import de.smartlager.app.data.repository.ArticleCreator;
import de.smartlager.app.data.repository.InventoryRepository;
import de.smartlager.app.data.repository.LagerRepository;
import de.smartlager.app.data.storage.ScanSettingsStore;
import de.smartlager.app.ui.ScannerActivity;
import de.smartlager.app.utils.BarcodeUtils;
import de.smartlager.app.utils.MassCreator;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ScanDialogManager {

    public interface OnScanCompletedListener {
        void onCompleted();
    }

    private final AppCompatActivity activity;
    private final ActivityResultLauncher<Intent> scannerLauncher;
    private final ActivityResultLauncher<Intent> ocrLauncher;
    private final OnScanCompletedListener completionListener;
    private final StringBuilder keyBuffer = new StringBuilder();
    private final Map<String, Integer> massScanMap = new LinkedHashMap<>();

    private ActionMode mode;
    private AlertDialog dialog;
    private EditText etBuffer;
    private EditText etQuantity;
    private EditText etMhd;
    private MaterialAutoCompleteTextView etStockLocation;
    private TextView tvStatus, tvCount, tvDialogArticleName, tvDialogCurrentStock;
    private ImageView ivDialogImage;
    private ImageButton btnToggleKeyboard;
    private String activeBarcode, activeName, activeVar, activeCat, activeImg, activeLagerort;
    private int activeQty = 1;
    private int activeCurrentStock = 0;
    private boolean activeInternal = false;
    private boolean isJustCreated = false;
    private boolean isSoftInputEnabled = false;

    public ScanDialogManager(AppCompatActivity activity,
                             ActivityResultLauncher<Intent> scannerLauncher,
                             ActivityResultLauncher<Intent> ocrLauncher) {
        this(activity, scannerLauncher, ocrLauncher, null);
    }

    public ScanDialogManager(AppCompatActivity activity,
                             ActivityResultLauncher<Intent> scannerLauncher,
                             ActivityResultLauncher<Intent> ocrLauncher,
                             OnScanCompletedListener completionListener) {
        this.activity = activity;
        this.scannerLauncher = scannerLauncher;
        this.ocrLauncher = ocrLauncher;
        this.completionListener = completionListener;
    }

    public void startMode(ActionMode mode) {
        this.mode = mode;
        this.activeBarcode = null;
        this.activeQty = 1;
        this.activeCurrentStock = 0;
        this.activeLagerort = "";
        this.activeName = null;
        this.activeVar = "";
        this.activeCat = "Unsortiert";
        this.activeImg = "";
        this.activeInternal = false;
        this.isJustCreated = false;
        this.keyBuffer.setLength(0);
        this.massScanMap.clear();

        View v = activity.getLayoutInflater().inflate(R.layout.dialog_scan, null);
        tvStatus = v.findViewById(R.id.tvScanStatus);
        etBuffer = v.findViewById(R.id.etScanBuffer);
        etQuantity = v.findViewById(R.id.etQuantity);
        etMhd = v.findViewById(R.id.etMhd);
        etStockLocation = v.findViewById(R.id.etStockLocation);
        tvDialogArticleName = v.findViewById(R.id.tvDialogArticleName);
        tvDialogCurrentStock = v.findViewById(R.id.tvDialogCurrentStock);
        ivDialogImage = v.findViewById(R.id.ivDialogImage);
        tvCount = v.findViewById(R.id.tvScanCount);
        btnToggleKeyboard = v.findViewById(R.id.btnToggleKeyboard);

        View btnManualNoBarcode = v.findViewById(R.id.btnManualNoBarcode);
        if (btnManualNoBarcode != null) {
            if (mode == ActionMode.REMOVE || mode == ActionMode.MASS_CREATE) {
                btnManualNoBarcode.setVisibility(View.GONE);
            } else {
                btnManualNoBarcode.setOnClickListener(view -> {
                    dismiss();
                    ArticleDialogHelper.showAddManualArticleDialog(activity, () -> {
                        if (completionListener != null) completionListener.onCompleted();
                    });
                });
            }
        }

        View btnScanMhdOcr = v.findViewById(R.id.btnScanMhdOcr);
        if (btnScanMhdOcr != null) {
            if (mode == ActionMode.REMOVE || mode == ActionMode.MASS_CREATE) {
                btnScanMhdOcr.setEnabled(false);
                btnScanMhdOcr.setAlpha(0.4f);
            } else {
                btnScanMhdOcr.setOnClickListener(view -> {
                    Intent ocrIntent = new Intent(activity, ScannerActivity.class);
                    ocrIntent.putExtra("OCR_MODE", true);
                    ocrLauncher.launch(ocrIntent);
                });
            }
        }

        etBuffer.setShowSoftInputOnFocus(isSoftInputEnabled);
        if (btnToggleKeyboard != null) {
            btnToggleKeyboard.setOnClickListener(view -> {
                isSoftInputEnabled = !isSoftInputEnabled;
                etBuffer.setShowSoftInputOnFocus(isSoftInputEnabled);
                InputMethodManager imm = (InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE);
                if (imm != null) {
                    if (isSoftInputEnabled) {
                        etBuffer.requestFocus();
                        imm.showSoftInput(etBuffer, InputMethodManager.SHOW_IMPLICIT);
                    } else {
                        imm.hideSoftInputFromWindow(etBuffer.getWindowToken(), 0);
                    }
                }
            });
        }

        if (mode == ActionMode.MASS_CREATE) {
            tvCount.setVisibility(View.VISIBLE);
            tvCount.setText("Erfasst: 0 verschiedene Barcodes");
        }

        dialog = new MaterialAlertDialogBuilder(activity)
            .setTitle(getModeTitle())
            .setView(v)
            .setCancelable(false)
            .setNegativeButton(R.string.dialog_cancel, (d, w) -> {
                keyBuffer.setLength(0);
                dialog = null;
            })
            .setNeutralButton(R.string.btn_camera, null)
            .setPositiveButton(R.string.btn_confirm, null)
            .create();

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
                try {
                    activeQty = Math.max(0, Integer.parseInt(s.toString().trim()));
                } catch (NumberFormatException e) {
                    activeQty = 0;
                }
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

        // Override neutral & positive buttons AFTER show() so clicking them doesn't auto-dismiss the dialog
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(view ->
            scannerLauncher.launch(new Intent(activity, ScannerActivity.class))
        );
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> handleConfirmClick());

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
        String clean = BarcodeUtils.normalize(barcode);
        if (clean.isEmpty()) return;
        if (dialog == null || !dialog.isShowing()) {
            startMode(ActionMode.ADD);
        }
        keyBuffer.setLength(0);
        etBuffer.setText(clean);
        submitScanBuffer();
    }

    public void handleOcrResult(String mhdDate) {
        if (mhdDate == null || mhdDate.trim().isEmpty()) return;
        if (dialog != null && dialog.isShowing() && etMhd != null) {
            etMhd.setText(mhdDate.trim());
            Toast.makeText(activity, "MHD erkannt: " + mhdDate.trim(), Toast.LENGTH_SHORT).show();
        }
    }

    public boolean onKeyEvent(KeyEvent event) {
        if (dialog == null || !dialog.isShowing()) return false;
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            int keyCode = event.getKeyCode();
            if (keyCode == KeyEvent.KEYCODE_ENTER) {
                submitScanBuffer();
                return true;
            }
            if (etBuffer == null || !etBuffer.hasFocus()) {
                int unicode = event.getUnicodeChar();
                if (unicode > 0) {
                    char c = (char) unicode;
                    if (Character.isLetterOrDigit(c) || c == '-') {
                        keyBuffer.append(c);
                    }
                }
            }
        }
        return false;
    }

    public void dismiss() {
        keyBuffer.setLength(0);
        if (dialog != null && dialog.isShowing()) {
            dialog.dismiss();
        }
        dialog = null;
    }

    private void submitScanBuffer() {
        String input = etBuffer != null ? BarcodeUtils.normalize(etBuffer.getText().toString()) : "";
        if (input.isEmpty() && keyBuffer.length() > 0) {
            input = BarcodeUtils.normalize(keyBuffer.toString());
        }
        keyBuffer.setLength(0);
        if (!input.isEmpty()) {
            processScannedBarcode(input);
        }
        if (etBuffer != null) {
            etBuffer.setText("");
        }
    }

    private void processScannedBarcode(String barcode) {
        if (mode == ActionMode.MASS_CREATE) {
            int current = massScanMap.getOrDefault(barcode, 0);
            massScanMap.put(barcode, current + 1);
            activeBarcode = barcode;
            if (tvStatus != null) {
                tvStatus.setText("Erfasst: " + barcode + " (" + (current + 1) + "x)");
            }
            updateMassUI();
            return;
        }
        if (activeBarcode == null || !BarcodeUtils.matches(activeBarcode, barcode)) {
            activeBarcode = barcode;
            if (activeQty <= 0) activeQty = 1;
            isJustCreated = false;
            activeName = null;
            activeVar = "";
            activeCat = "Unsortiert";
            activeImg = "";
            activeCurrentStock = 0;
            activeInternal = false;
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
                    if (dialog == null || !dialog.isShowing() || !BarcodeUtils.matches(barcode, activeBarcode)) return;
                    activeName = n;
                    activeVar = v != null ? v : "";
                    activeCat = c != null ? c : "Unsortiert";
                    activeImg = i != null ? i : "";
                    activeCurrentStock = s;
                    activeInternal = in;
                    updateBatchUI();
                    if (!in) {
                        if (mode == ActionMode.REMOVE) {
                            if (tvStatus != null) {
                                tvStatus.setText("Nicht im Bestand: " + activeName + "\nEntnahme nicht möglich.");
                            }
                        } else if (mode != ActionMode.MASS_CREATE) {
                            showCreateFlow();
                        }
                    }
                });
            }

            @Override public void onNotFound() {
                activity.runOnUiThread(() -> {
                    if (dialog == null || !dialog.isShowing() || !BarcodeUtils.matches(barcode, activeBarcode)) return;
                    activeName = "";
                    activeVar = "";
                    activeCat = "Unsortiert";
                    activeImg = "";
                    activeCurrentStock = 0;
                    activeInternal = false;
                    updateBatchUI();
                    if (mode == ActionMode.REMOVE) {
                        if (tvStatus != null) {
                            tvStatus.setText("Barcode " + barcode + " ist nicht im Bestand.");
                        }
                    } else {
                        if (tvStatus != null) {
                            tvStatus.setText("Unbekannter Barcode: " + barcode + "\nTippe auf \"Bestätigen\", um den Artikel anzulegen.");
                        }
                    }
                });
            }

            @Override public void onError(String m) {
                activity.runOnUiThread(() -> {
                    if (dialog == null || !dialog.isShowing() || !BarcodeUtils.matches(barcode, activeBarcode)) return;
                    if (tvStatus != null) tvStatus.setText("Suchfehler: " + m);
                });
            }
        });
    }

    private void handleConfirmClick() {
        if (mode == ActionMode.MASS_CREATE) {
            startMassProcessing();
            return;
        }

        if (activeBarcode == null || activeBarcode.trim().isEmpty()) {
            String typed = etBuffer != null ? BarcodeUtils.normalize(etBuffer.getText().toString()) : "";
            if (!typed.isEmpty()) {
                submitScanBuffer();
                return;
            }
            Toast.makeText(activity, R.string.error_scan_first, Toast.LENGTH_SHORT).show();
            return;
        }

        if (activeQty <= 0) {
            Toast.makeText(activity, "Bitte eine gültige Menge (ab 1) eingeben", Toast.LENGTH_SHORT).show();
            return;
        }

        if (mode == ActionMode.REMOVE) {
            if (!activeInternal) {
                Toast.makeText(activity, R.string.error_unknown_article, Toast.LENGTH_SHORT).show();
                return;
            }
            executeFinalRequest(activeBarcode);
            return;
        }

        if (!activeInternal && !isJustCreated) {
            showCreateFlow();
            return;
        }

        executeFinalRequest(activeBarcode);
    }

    private void showCreateFlow() {
        int pad = (int) (20 * activity.getResources().getDisplayMetrics().density);
        LinearLayout layout = new LinearLayout(activity);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(pad, pad / 2, pad, 0);

        TextInputLayout tilName = createOutlinedField("Artikelname", activeName != null ? activeName : "");
        TextInputLayout tilCat = createOutlinedAutoComplete("Kategorie", activeCat != null ? activeCat : "Unsortiert");
        TextInputLayout tilVar = createOutlinedField("Variante / Packungsgröße (optional)", activeVar != null ? activeVar : "");

        layout.addView(tilName, fieldParams());
        layout.addView(tilCat, fieldParams());
        layout.addView(tilVar, fieldParams());

        MaterialAutoCompleteTextView catAuto = (MaterialAutoCompleteTextView) tilCat.getEditText();
        LagerRepository.fetchCategories(new LagerRepository.Callback<List<String>>() {
            @Override public void onResult(List<String> cats) {
                if (catAuto != null) {
                    catAuto.setAdapter(new ArrayAdapter<>(activity, android.R.layout.simple_dropdown_item_1line, cats));
                }
            }
            @Override public void onError(String message) {}
        });

        AlertDialog createDialog = new MaterialAlertDialogBuilder(activity)
            .setTitle("Artikel neu anlegen")
            .setView(layout)
            .setPositiveButton("Speichern & Buchen", null)
            .setNegativeButton("Abbrechen", null)
            .create();
        createDialog.show();

        createDialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            String n = getFieldText(tilName);
            String c = getFieldText(tilCat);
            String v = getFieldText(tilVar);
            if (n.isEmpty()) {
                tilName.setError("Artikelname erforderlich");
                return;
            }
            tilName.setError(null);
            int qtyToBook = Math.max(1, activeQty);
            String mhd = etMhd != null ? etMhd.getText().toString().trim() : "";

            ArticleCreator.createComplete(
                activity,
                activeBarcode,
                n,
                v,
                c,
                activeImg,
                activeLagerort,
                qtyToBook,
                mhd,
                new ArticleCreator.ArticleCallback() {
                    @Override public void onSuccess(String msg) {
                        activity.runOnUiThread(() -> {
                            isJustCreated = true;
                            activeName = n;
                            activeCat = c;
                            activeVar = v;
                            activeInternal = true;
                            createDialog.dismiss();
                            dismiss();
                            Toast.makeText(activity, "Artikel angelegt & " + qtyToBook + "x gebucht!", Toast.LENGTH_SHORT).show();
                            if (completionListener != null) completionListener.onCompleted();
                        });
                    }
                    @Override public void onError(String msg) {
                        activity.runOnUiThread(() ->
                            Toast.makeText(activity, "Fehler: " + msg, Toast.LENGTH_LONG).show()
                        );
                    }
                }
            );
        });
    }

    private void updateBatchUI() {
        if (tvStatus != null) {
            tvStatus.setText(activeBarcode != null ? "Aktiv: " + activeBarcode : "Warten auf Barcode...");
        }
        if (tvDialogArticleName != null) {
            tvDialogArticleName.setText(activeName != null && !activeName.isEmpty() ? activeName : "Unbekannter Artikel");
        }
        if (tvDialogCurrentStock != null) {
            tvDialogCurrentStock.setText("Aktueller Bestand: " + activeCurrentStock);
        }
        if (ivDialogImage != null) {
            if (activeImg != null && !activeImg.isEmpty()) {
                Object model = activeImg.startsWith("/") ? new File(activeImg) : activeImg;
                Glide.with(activity)
                    .load(model)
                    .placeholder(R.drawable.ic_inventory)
                    .error(R.drawable.ic_inventory)
                    .into(ivDialogImage);
            } else {
                Glide.with(activity).clear(ivDialogImage);
                ivDialogImage.setImageResource(R.drawable.ic_inventory);
            }
        }
    }

    private void updateMassUI() {
        if (tvCount != null) {
            int totalUnits = 0;
            for (Integer count : massScanMap.values()) {
                totalUnits += (count != null ? count : 0);
            }
            tvCount.setText("Erfasst: " + massScanMap.size() + " Artikel (" + totalUnits + " Einheiten)");
        }
    }

    private void startMassProcessing() {
        if (massScanMap.isEmpty()) {
            Toast.makeText(activity, "Bitte zuerst mindestens einen Barcode scannen", Toast.LENGTH_SHORT).show();
            return;
        }
        final String selectedLocation = activeLagerort != null ? activeLagerort : "";
        final Map<String, Integer> snapshot = new LinkedHashMap<>(massScanMap);
        final List<String> list = new ArrayList<>(snapshot.keySet());
        dismiss();

        MassCreator.processNext(activity, list, 0, snapshot, new MassCreator.MassCallback() {
            @Override
            public void onProgress(String barcode, String prefilledName, String prefilledVariant, String category, String imageUrl, int qty, List<String> fullList, int idx) {
                activity.runOnUiThread(() -> showMassItemDialog(
                    barcode, prefilledName, prefilledVariant, category, imageUrl, selectedLocation, qty, fullList, idx, snapshot, this
                ));
            }

            @Override
            public void onExecuteRequest(String barcode, int qty, Runnable onComplete) {
                InventoryRepository.executeMovement(activity, ActionMode.ADD, barcode, qty, "", selectedLocation, new InventoryRepository.ApiCallback() {
                    @Override public void onSuccess(String r) { onComplete.run(); }
                    @Override public void onError(String m) { onComplete.run(); }
                });
            }

            @Override
            public void onFinished() {
                activity.runOnUiThread(() -> {
                    Toast.makeText(activity, R.string.success_all_processed, Toast.LENGTH_SHORT).show();
                    if (completionListener != null) completionListener.onCompleted();
                });
            }
        });
    }

    private void showMassItemDialog(
        String barcode,
        String prefilledName,
        String prefilledVariant,
        String category,
        String imageUrl,
        String lagerort,
        int qty,
        List<String> list,
        int idx,
        Map<String, Integer> scanMap,
        MassCreator.MassCallback callback
    ) {
        int pad = (int) (20 * activity.getResources().getDisplayMetrics().density);
        LinearLayout layout = new LinearLayout(activity);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(pad, pad / 2, pad, 0);

        TextInputLayout tilName = createOutlinedField("Artikelname", prefilledName != null ? prefilledName : "");
        TextInputLayout tilCat = createOutlinedAutoComplete("Kategorie", category != null ? category : "Unsortiert");
        TextInputLayout tilVar = createOutlinedField("Variante (optional)", prefilledVariant != null ? prefilledVariant : "");

        layout.addView(tilName, fieldParams());
        layout.addView(tilCat, fieldParams());
        layout.addView(tilVar, fieldParams());

        MaterialAutoCompleteTextView catAuto = (MaterialAutoCompleteTextView) tilCat.getEditText();
        LagerRepository.fetchCategories(new LagerRepository.Callback<List<String>>() {
            @Override public void onResult(List<String> cats) {
                if (catAuto != null) {
                    catAuto.setAdapter(new ArrayAdapter<>(activity, android.R.layout.simple_dropdown_item_1line, cats));
                }
            }
            @Override public void onError(String message) {}
        });

        AlertDialog itemDialog = new MaterialAlertDialogBuilder(activity)
            .setTitle("Neuer Artikel (" + (idx + 1) + "/" + list.size() + ")")
            .setMessage("Barcode: " + barcode + " · Menge: " + qty + "x")
            .setView(layout)
            .setCancelable(false)
            .setNegativeButton(R.string.btn_skip, (d, w) ->
                MassCreator.processNext(activity, list, idx + 1, scanMap, callback)
            )
            .setPositiveButton(R.string.btn_save_next, null)
            .create();
        itemDialog.show();

        itemDialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = getFieldText(tilName);
            if (name.isEmpty()) {
                tilName.setError("Name erforderlich");
                return;
            }
            tilName.setError(null);
            itemDialog.dismiss();
            MassCreator.createArticleVariantAndStock(
                activity,
                barcode,
                name,
                getFieldText(tilVar),
                getFieldText(tilCat),
                imageUrl,
                lagerort,
                qty,
                list,
                idx,
                scanMap,
                callback
            );
        });
    }

    public void executeFinalRequest(String barcode) {
        if (barcode == null || barcode.trim().isEmpty()) return;
        String mhd = etMhd != null ? etMhd.getText().toString().trim() : "";
        int qtyToUse = Math.max(1, activeQty);

        InventoryRepository.executeMovement(
            activity,
            mode,
            barcode,
            qtyToUse,
            mhd,
            activeLagerort != null ? activeLagerort : "",
            activeVar != null ? activeVar : "Standard",
            new InventoryRepository.ApiCallback() {
                @Override public void onSuccess(String response) {
                    activity.runOnUiThread(() -> {
                        Toast.makeText(activity, response, Toast.LENGTH_SHORT).show();
                        dismiss();
                        if (completionListener != null) completionListener.onCompleted();
                    });
                }

                @Override public void onError(String message) {
                    activity.runOnUiThread(() ->
                        Toast.makeText(activity, "Fehler: " + message, Toast.LENGTH_LONG).show()
                    );
                }
            }
        );
    }

    private void setQuantity(int q) {
        activeQty = Math.max(1, q);
        if (etQuantity != null) etQuantity.setText(String.valueOf(activeQty));
    }

    private String getModeTitle() {
        if (mode == null) return "Scan";
        switch (mode) {
            case ADD: return "Wareneingang";
            case REMOVE: return "Warenausgang";
            case CREATE: return "Artikel anlegen";
            case MASS_CREATE: return "Massen-Erfassung";
            default: return "Scan";
        }
    }

    private TextInputLayout createOutlinedField(String hint, String value) {
        TextInputLayout til = new TextInputLayout(activity, null, com.google.android.material.R.style.Widget_MaterialComponents_TextInputLayout_OutlinedBox);
        til.setHint(hint);
        TextInputEditText et = new TextInputEditText(til.getContext());
        et.setText(value);
        til.addView(et);
        return til;
    }

    private TextInputLayout createOutlinedAutoComplete(String hint, String value) {
        TextInputLayout til = new TextInputLayout(activity, null, com.google.android.material.R.style.Widget_MaterialComponents_TextInputLayout_OutlinedBox_ExposedDropdownMenu);
        til.setHint(hint);
        MaterialAutoCompleteTextView et = new MaterialAutoCompleteTextView(til.getContext());
        et.setText(value, false);
        et.setThreshold(1);
        et.setOnClickListener(v -> et.showDropDown());
        til.addView(et);
        return til;
    }

    private String getFieldText(TextInputLayout til) {
        return til.getEditText() != null && til.getEditText().getText() != null
            ? til.getEditText().getText().toString().trim()
            : "";
    }

    private LinearLayout.LayoutParams fieldParams() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = (int) (10 * activity.getResources().getDisplayMetrics().density);
        return params;
    }
}
