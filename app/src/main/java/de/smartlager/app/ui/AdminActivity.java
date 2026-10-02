package de.smartlager.app.ui;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.KeyEvent;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import de.smartlager.app.data.LagerFileManager;
import com.google.android.material.appbar.MaterialToolbar;
import de.smartlager.app.R;
import de.smartlager.app.core.ActionMode;
import de.smartlager.app.data.PostgresRepository;
import de.smartlager.app.ui.adapter.AdminArticleAdapter;
import de.smartlager.app.ui.dialogs.ScanDialogManager;
import de.smartlager.app.ui.models.Article;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;

public class AdminActivity extends AppCompatActivity {
    private AdminArticleAdapter adapter;
    private final List<Article> articles = new ArrayList<>();
    private ScanDialogManager scanManager;

    private final ActivityResultLauncher<Intent> sL = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            r -> { if (r.getResultCode() == RESULT_OK && r.getData() != null)
                       scanManager.handleScanResult(r.getData().getStringExtra("SCAN_RESULT")); });

    private final ActivityResultLauncher<Intent> oL = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            r -> { if (r.getResultCode() == RESULT_OK && r.getData() != null)
                       scanManager.executeFinalRequest(r.getData().getStringExtra("SCAN_RESULT")); });

    private final ActivityResultLauncher<Intent> exportLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            r -> { if (r.getResultCode() == RESULT_OK && r.getData() != null)
                       handleDump(r.getData().getData()); });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin);

        MaterialToolbar toolbar = findViewById(R.id.toolbarAdmin);
        toolbar.setNavigationOnClickListener(v -> finish());

        scanManager = new ScanDialogManager(this, sL, oL);
        RecyclerView rv = findViewById(R.id.rvAdminArticles);
        int span = getResources().getConfiguration().screenWidthDp >= 600 ? 2 : 1;
        rv.setLayoutManager(new GridLayoutManager(this, span));
        adapter = new AdminArticleAdapter(articles, this);
        rv.setAdapter(adapter);

        findViewById(R.id.btnExitKiosk).setOnClickListener(v -> { stopLockTask(); finish(); });
        findViewById(R.id.btnRefreshAdmin).setOnClickListener(v -> fetchArticles());
        findViewById(R.id.btnMassAdmin).setOnClickListener(v -> scanManager.startMode(ActionMode.MASS_CREATE));
        findViewById(R.id.btnBackupAdmin).setOnClickListener(v -> showBackupDialog());
        findViewById(R.id.btnLagerorteAdmin).setOnClickListener(v -> showLagerorteDialog());
        fetchArticles();
    }

    private void fetchArticles() {
        PostgresRepository.fetchAllArticles(new PostgresRepository.Callback<List<Article>>() {
            @Override public void onResult(List<Article> result) {
                articles.clear();
                articles.addAll(result);
                adapter.notifyDataSetChanged();
                TextView tv = findViewById(R.id.tvAdminStats);
                if (tv != null) tv.setText(getString(R.string.admin_stats_format, articles.size()));
            }
            @Override public void onError(String message) {
                Toast.makeText(AdminActivity.this, "Ladefehler: " + message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void showLagerorteDialog() {
        PostgresRepository.fetchAllLagerorte(new PostgresRepository.Callback<List<String[]>>() {
            @Override public void onResult(List<String[]> locations) {
                String[] items = new String[locations.size() + 1];
                for (int i = 0; i < locations.size(); i++)
                    items[i] = locations.get(i)[1] + " (" + locations.get(i)[2] + ")";
                items[locations.size()] = "+ Neuen Lagerort hinzufügen";

                new MaterialAlertDialogBuilder(AdminActivity.this)
                    .setTitle("Lagerorte")
                    .setItems(items, (d, i) -> {
                        if (i == locations.size()) showAddLagerortDialog();
                        else showEditLagerortDialog(
                            Long.parseLong(locations.get(i)[0]),
                            locations.get(i)[1],
                            locations.get(i)[2]);
                    }).show();
            }
            @Override public void onError(String msg) {
                Toast.makeText(AdminActivity.this, "Fehler: " + msg, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showAddLagerortDialog() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL); l.setPadding(60,20,60,0);
        final com.google.android.material.textfield.MaterialAutoCompleteTextView etName =
            new com.google.android.material.textfield.MaterialAutoCompleteTextView(this);
        etName.setHint("Name (z.B. Keller / Lager)"); etName.setThreshold(1);
        etName.setOnClickListener(v -> etName.showDropDown());
        etName.setOnFocusChangeListener((v, hasFocus) -> { if (hasFocus) etName.showDropDown(); });
        l.addView(etName);

        PostgresRepository.fetchLagerortNames(new PostgresRepository.Callback<List<String>>() {
            @Override public void onResult(List<String> names) {
                etName.setAdapter(new android.widget.ArrayAdapter<>(AdminActivity.this, android.R.layout.simple_dropdown_item_1line, names));
            }
            @Override public void onError(String msg) {}
        });

        final EditText etBarcode = new EditText(this);
        etBarcode.setHint("Barcode (optional)"); l.addView(etBarcode);

        new MaterialAlertDialogBuilder(this)
            .setTitle("Neuer Lagerort").setView(l)
            .setPositiveButton("Speichern", (d, w) -> {
                String name = etName.getText().toString().trim();
                String bc   = etBarcode.getText().toString().trim();
                if (!name.isEmpty()) {
                    PostgresRepository.upsertLagerort(name, bc, -1, new PostgresRepository.Callback<Void>() {
                        @Override public void onResult(Void r) { Toast.makeText(AdminActivity.this, "Gespeichert", Toast.LENGTH_SHORT).show(); }
                        @Override public void onError(String msg) { Toast.makeText(AdminActivity.this, "Fehler: " + msg, Toast.LENGTH_SHORT).show(); }
                    });
                }
            }).setNegativeButton("Abbrechen", null).show();
    }

    private void showEditLagerortDialog(long id, String currentName, String currentBarcode) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL); l.setPadding(60,20,60,0);
        final EditText etName = new EditText(this);
        etName.setHint("Name"); etName.setText(currentName); l.addView(etName);
        final EditText etBarcode = new EditText(this);
        etBarcode.setHint("Barcode"); etBarcode.setText(currentBarcode); l.addView(etBarcode);

        new MaterialAlertDialogBuilder(this)
            .setTitle("Lagerort bearbeiten").setView(l)
            .setPositiveButton("Speichern", (d, w) -> {
                String name = etName.getText().toString().trim();
                String bc   = etBarcode.getText().toString().trim();
                PostgresRepository.upsertLagerort(name, bc, id, new PostgresRepository.Callback<Void>() {
                    @Override public void onResult(Void r) { Toast.makeText(AdminActivity.this, "Aktualisiert", Toast.LENGTH_SHORT).show(); }
                    @Override public void onError(String msg) { Toast.makeText(AdminActivity.this, "Fehler: " + msg, Toast.LENGTH_SHORT).show(); }
                });
            }).setNegativeButton("Abbrechen", null).show();
    }

    private void showBackupDialog() {
        new MaterialAlertDialogBuilder(this)
            .setTitle(".lager Backup")
            .setMessage("Exportiert die lokale Lager-Datei (.lager) als Backup.")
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
        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                File sourceFile = LagerFileManager.getFile(this);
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

    @Override public boolean dispatchKeyEvent(KeyEvent ev) {
        if (scanManager.onKeyEvent(ev)) return true;
        return super.dispatchKeyEvent(ev);
    }
}
