package de.smartlager.app.ui;

import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import de.smartlager.app.R;
import de.smartlager.app.core.ActionMode;
import de.smartlager.app.data.repository.LagerRepository;
import de.smartlager.app.data.storage.LagerFileStore;
import de.smartlager.app.data.storage.ScanSettingsStore;
import de.smartlager.app.model.Article;
import de.smartlager.app.ui.adapter.AdminArticleAdapter;
import de.smartlager.app.ui.dialogs.LagerortDialogHelper;
import de.smartlager.app.ui.dialogs.ScanDialogManager;
import de.smartlager.app.utils.ProductCategory;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AdminActivity extends AppCompatActivity {
    private AdminArticleAdapter adapter;
    private final List<Article> allArticles = new ArrayList<>();
    private final List<Article> filteredArticles = new ArrayList<>();
    private final ExecutorService backupExecutor = Executors.newSingleThreadExecutor();
    private ScanDialogManager scanManager;
    private String currentFilter = "";

    private final ActivityResultLauncher<Intent> sL = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            r -> {
                if (r.getResultCode() == RESULT_OK && r.getData() != null) {
                    scanManager.handleScanResult(r.getData().getStringExtra("SCAN_RESULT"));
                }
            });

    private final ActivityResultLauncher<Intent> oL = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            r -> {
                if (r.getResultCode() == RESULT_OK && r.getData() != null) {
                    scanManager.handleOcrResult(r.getData().getStringExtra("SCAN_RESULT"));
                }
            });

    private final ActivityResultLauncher<Intent> exportLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            r -> {
                if (r.getResultCode() == RESULT_OK && r.getData() != null) {
                    handleDump(r.getData().getData());
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(
            this,
            SystemBarStyle.dark(Color.TRANSPARENT),
            SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        );
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin);

        View appBar = findViewById(R.id.appBarAdmin);
        RecyclerView rv = findViewById(R.id.rvAdminArticles);
        if (appBar != null) {
            ViewCompat.setOnApplyWindowInsetsListener(appBar, (v, insets) -> {
                Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                v.setPadding(bars.left, bars.top, bars.right, 0);
                return insets;
            });
        }
        if (rv != null) {
            final int baseBottom = rv.getPaddingBottom();
            final int baseLeft = rv.getPaddingLeft();
            final int baseRight = rv.getPaddingRight();
            ViewCompat.setOnApplyWindowInsetsListener(rv, (v, insets) -> {
                Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
                v.setPadding(baseLeft + bars.left, v.getPaddingTop(), baseRight + bars.right, baseBottom + bars.bottom);
                return insets;
            });
        }

        MaterialToolbar toolbar = findViewById(R.id.toolbarAdmin);
        toolbar.setNavigationOnClickListener(v -> finish());

        scanManager = new ScanDialogManager(this, sL, oL, this::fetchArticles);
        int span = getResources().getConfiguration().screenWidthDp >= 600 ? 2 : 1;
        rv.setLayoutManager(new GridLayoutManager(this, span));
        adapter = new AdminArticleAdapter(filteredArticles, this, this::fetchArticles);
        rv.setAdapter(adapter);

        TextInputEditText etSearch = findViewById(R.id.etAdminSearch);
        if (etSearch != null) {
            etSearch.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                    currentFilter = s != null ? s.toString().trim() : "";
                    applyFilter();
                }
                @Override public void afterTextChanged(Editable s) {}
            });
        }

        findViewById(R.id.btnExitKiosk).setOnClickListener(v -> {
            try { stopLockTask(); } catch (Exception ignored) {}
            finish();
        });
        findViewById(R.id.btnRefreshAdmin).setOnClickListener(v -> fetchArticles());
        findViewById(R.id.btnMassAdmin).setOnClickListener(v -> scanManager.startMode(ActionMode.MASS_CREATE));
        findViewById(R.id.btnBackupAdmin).setOnClickListener(v -> showBackupDialog());
        findViewById(R.id.btnLagerorteAdmin).setOnClickListener(v -> showLagerorteDialog());
        findViewById(R.id.btnScanSettingsAdmin).setOnClickListener(v -> showScanSettingsDialog());

        fetchArticles();
    }

    @Override
    protected void onResume() {
        super.onResume();
        fetchArticles();
    }

    @Override
    protected void onDestroy() {
        if (scanManager != null) scanManager.dismiss();
        backupExecutor.shutdownNow();
        super.onDestroy();
    }

    private void fetchArticles() {
        LagerRepository.fetchAllArticles(new LagerRepository.Callback<List<Article>>() {
            @Override public void onResult(List<Article> result) {
                allArticles.clear();
                allArticles.addAll(result);
                applyFilter();
                updateHeaderStats();
            }

            @Override public void onError(String message) {
                Toast.makeText(AdminActivity.this, "Ladefehler: " + message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void applyFilter() {
        filteredArticles.clear();
        String q = currentFilter.toLowerCase(Locale.ROOT);
        for (Article a : allArticles) {
            if (q.isEmpty()) {
                filteredArticles.add(a);
            } else {
                String name = a.name != null ? a.name.toLowerCase(Locale.ROOT) : "";
                String cat = ProductCategory.display(a.category).toLowerCase(Locale.ROOT);
                String bc = a.barcode != null ? a.barcode.toLowerCase(Locale.ROOT) : "";
                if (name.contains(q) || cat.contains(q) || bc.contains(q)) {
                    filteredArticles.add(a);
                }
            }
        }
        adapter.notifyDataSetChanged();
    }

    private void updateHeaderStats() {
        int totalUnits = 0;
        int lowStock = 0;
        for (Article a : allArticles) {
            totalUnits += Math.max(0, a.menge);
            if (a.menge <= a.minStock) lowStock++;
        }
        TextView tv = findViewById(R.id.tvAdminStats);
        if (tv != null) tv.setText(getString(R.string.admin_stats_format, allArticles.size()));
        TextView tvSub = findViewById(R.id.tvAdminSubStats);
        if (tvSub != null) {
            tvSub.setText(totalUnits + " Einheiten gesamt · " + lowStock + " unter Mindestbestand");
        }
    }

    private void showScanSettingsDialog() {
        ScanSettingsStore.load(this, (defaultQty, defaultLocation) -> {
            int pad = (int) (20 * getResources().getDisplayMetrics().density);
            LinearLayout layout = new LinearLayout(this);
            layout.setOrientation(LinearLayout.VERTICAL);
            layout.setPadding(pad, pad / 2, pad, 0);

            TextInputLayout tilQty = new TextInputLayout(this, null, com.google.android.material.R.style.Widget_MaterialComponents_TextInputLayout_OutlinedBox);
            tilQty.setHint("Standard-Scan-Menge");
            TextInputEditText etQty = new TextInputEditText(tilQty.getContext());
            etQty.setInputType(InputType.TYPE_CLASS_NUMBER);
            etQty.setText(String.valueOf(defaultQty));
            tilQty.addView(etQty);
            LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            p1.bottomMargin = (int) (10 * getResources().getDisplayMetrics().density);
            layout.addView(tilQty, p1);

            TextInputLayout tilLoc = new TextInputLayout(this, null, com.google.android.material.R.style.Widget_MaterialComponents_TextInputLayout_OutlinedBox_ExposedDropdownMenu);
            tilLoc.setHint("Standard-Lagerort (optional)");
            MaterialAutoCompleteTextView etLoc = new MaterialAutoCompleteTextView(tilLoc.getContext());
            etLoc.setText(defaultLocation, false);
            etLoc.setThreshold(1);
            etLoc.setOnClickListener(v -> etLoc.showDropDown());
            tilLoc.addView(etLoc);
            layout.addView(tilLoc);

            LagerRepository.fetchLagerortNames(new LagerRepository.Callback<List<String>>() {
                @Override public void onResult(List<String> names) {
                    etLoc.setAdapter(new ArrayAdapter<>(AdminActivity.this, android.R.layout.simple_dropdown_item_1line, names));
                }
                @Override public void onError(String msg) {}
            });

            AlertDialog dlg = new MaterialAlertDialogBuilder(this)
                .setTitle("Standard-Scan-Vorgaben")
                .setView(layout)
                .setNegativeButton("Abbrechen", null)
                .setPositiveButton("Speichern", null)
                .create();
            dlg.show();
            dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                int qty;
                try {
                    qty = Integer.parseInt(etQty.getText() != null ? etQty.getText().toString().trim() : "");
                    if (qty < 1) throw new NumberFormatException();
                } catch (NumberFormatException e) {
                    tilQty.setError("Mindestens 1 eingeben");
                    return;
                }
                String loc = etLoc.getText() != null ? etLoc.getText().toString().trim() : "";
                ScanSettingsStore.save(this, qty, loc);
                dlg.dismiss();
                Toast.makeText(this, "Scan-Vorgaben gespeichert", Toast.LENGTH_SHORT).show();
            });
        });
    }

    private void showLagerorteDialog() {
        LagerRepository.fetchAllLagerorte(new LagerRepository.Callback<List<String[]>>() {
            @Override public void onResult(List<String[]> locations) {
                String[] items = new String[locations.size() + 1];
                for (int i = 0; i < locations.size(); i++) {
                    String bc = locations.get(i)[2];
                    items[i] = locations.get(i)[1] + (bc != null && !bc.isEmpty() ? " (" + bc + ")" : "");
                }
                items[locations.size()] = "+ Neuen Lagerort hinzufügen";

                new MaterialAlertDialogBuilder(AdminActivity.this)
                    .setTitle("Lagerorte verwalten")
                    .setItems(items, (d, i) -> {
                        if (i == locations.size()) {
                            LagerortDialogHelper.showAddLagerortDialog(AdminActivity.this, AdminActivity.this::fetchArticles);
                        } else {
                            LagerortDialogHelper.showEditLagerortDialog(
                                AdminActivity.this,
                                Long.parseLong(locations.get(i)[0]),
                                locations.get(i)[1],
                                locations.get(i)[2],
                                AdminActivity.this::fetchArticles
                            );
                        }
                    }).show();
            }

            @Override public void onError(String msg) {
                Toast.makeText(AdminActivity.this, "Fehler: " + msg, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showBackupDialog() {
        new MaterialAlertDialogBuilder(this)
            .setTitle(".lager Backup exportieren")
            .setMessage("Exportiert die lokale Lager-Datei (.lager) inklusive aller Artikel, Bestände, Lagerorte und Historie.")
            .setPositiveButton("Exportieren", (d, w) -> {
                Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("application/octet-stream");
                i.putExtra(Intent.EXTRA_TITLE, "lager_backup.lager");
                exportLauncher.launch(i);
            })
            .setNegativeButton("Abbrechen", null).show();
    }

    private void handleDump(Uri uri) {
        backupExecutor.execute(() -> {
            try {
                File sourceFile = LagerFileStore.getFile(this);
                if (!sourceFile.exists()) {
                    runOnUiThread(() -> Toast.makeText(this, "Keine Daten zum Sichern vorhanden", Toast.LENGTH_SHORT).show());
                    return;
                }
                try (InputStream in = new FileInputStream(sourceFile);
                     OutputStream out = getContentResolver().openOutputStream(uri)) {
                    if (out != null) {
                        byte[] buf = new byte[8192];
                        int len;
                        while ((len = in.read(buf)) > 0) {
                            out.write(buf, 0, len);
                        }
                    }
                }
                runOnUiThread(() -> Toast.makeText(this, "Backup erfolgreich exportiert", Toast.LENGTH_SHORT).show());
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, "Backup fehlgeschlagen: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        });
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent ev) {
        if (scanManager != null && scanManager.onKeyEvent(ev)) return true;
        return super.dispatchKeyEvent(ev);
    }
}
