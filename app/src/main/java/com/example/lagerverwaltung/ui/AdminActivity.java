package com.example.lagerverwaltung.ui;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.appbar.MaterialToolbar;
import com.example.lagerverwaltung.R;
import com.example.lagerverwaltung.core.ActionMode;
import com.example.lagerverwaltung.data.PostgresManager;
import com.example.lagerverwaltung.data.PostgresRepository;
import com.example.lagerverwaltung.ui.adapter.AdminArticleAdapter;
import com.example.lagerverwaltung.ui.dialogs.ScanDialogManager;
import com.example.lagerverwaltung.ui.models.Article;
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

    // ── Artikelliste (aus Postgres) ──────────────────────────────────────────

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

    // ── Lagerorte-Dialog (aus Postgres) ─────────────────────────────────────

    private void showLagerorteDialog() {
        PostgresRepository.fetchAllLagerorte(new PostgresRepository.Callback<List<String[]>>() {
            @Override public void onResult(List<String[]> locations) {
                String[] items = new String[locations.size() + 1];
                for (int i = 0; i < locations.size(); i++)
                    items[i] = locations.get(i)[1] + " (" + locations.get(i)[2] + ")";
                items[locations.size()] = "+ Neuen Lagerort hinzufügen";

                new com.google.android.material.dialog.MaterialAlertDialogBuilder(AdminActivity.this)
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
        android.widget.LinearLayout l = new android.widget.LinearLayout(this);
        l.setOrientation(android.widget.LinearLayout.VERTICAL); l.setPadding(60,20,60,0);
        final android.widget.EditText etName = new android.widget.EditText(this);
        etName.setHint("Name (z.B. Keller)"); l.addView(etName);
        final android.widget.EditText etBarcode = new android.widget.EditText(this);
        etBarcode.setHint("Barcode"); l.addView(etBarcode);

        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
            .setTitle("Neuer Lagerort").setView(l)
            .setPositiveButton("Speichern", (d, w) -> {
                String name = etName.getText().toString().trim();
                String bc   = etBarcode.getText().toString().trim();
                if (!name.isEmpty() && !bc.isEmpty()) {
                    PostgresRepository.upsertLagerort(name, bc, -1, new PostgresRepository.Callback<Void>() {
                        @Override public void onResult(Void r) { Toast.makeText(AdminActivity.this, "Gespeichert", Toast.LENGTH_SHORT).show(); }
                        @Override public void onError(String msg) { Toast.makeText(AdminActivity.this, "Fehler: " + msg, Toast.LENGTH_SHORT).show(); }
                    });
                }
            }).setNegativeButton("Abbrechen", null).show();
    }

    private void showEditLagerortDialog(long id, String currentName, String currentBarcode) {
        android.widget.LinearLayout l = new android.widget.LinearLayout(this);
        l.setOrientation(android.widget.LinearLayout.VERTICAL); l.setPadding(60,20,60,0);
        final android.widget.EditText etName = new android.widget.EditText(this);
        etName.setHint("Name"); etName.setText(currentName); l.addView(etName);
        final android.widget.EditText etBarcode = new android.widget.EditText(this);
        etBarcode.setHint("Barcode"); etBarcode.setText(currentBarcode); l.addView(etBarcode);

        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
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

    // ── Backup: pg_dump via COPY TO STDOUT ──────────────────────────────────

    private void showBackupDialog() {
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
            .setTitle("Datenbank Backup")
            .setMessage("Exportiert alle Tabellen als CSV-Archiv.")
            .setPositiveButton("Exportieren", (d, w) -> {
                Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("application/octet-stream");
                i.putExtra(Intent.EXTRA_TITLE, "lager_backup.sql");
                exportLauncher.launch(i);
            })
            .setNegativeButton("Abbrechen", null).show();
    }

    private void handleDump(android.net.Uri uri) {
        Executors.newSingleThreadExecutor().execute(() -> {
            // Postgres-Dump: alle Tabellen per COPY … TO STDOUT
            StringBuilder dump = new StringBuilder();
            String[] tables = {"lagerorte", "artikel", "varianten", "barcodes", "bestand", "artikel_lagerort"};
            try (java.sql.Connection conn = PostgresManager.getInstance().getConnection()) {
                org.postgresql.copy.CopyManager cm = new org.postgresql.copy.CopyManager(
                    conn.unwrap(org.postgresql.core.BaseConnection.class));
                for (String t : tables) {
                    dump.append("-- TABLE: ").append(t).append("\n");
                    java.io.StringWriter sw = new java.io.StringWriter();
                    cm.copyOut("COPY " + t + " TO STDOUT WITH CSV HEADER", sw);
                    dump.append(sw).append("\n");
                }
                byte[] data = dump.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
                try (java.io.OutputStream out = getContentResolver().openOutputStream(uri)) {
                    if (out != null) out.write(data);
                }
                runOnUiThread(() -> Toast.makeText(this, "Backup exportiert", Toast.LENGTH_SHORT).show());
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, "Backup fehlgeschlagen: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        });
    }

    @Override public boolean dispatchKeyEvent(android.view.KeyEvent ev) {
        if (scanManager.onKeyEvent(ev)) return true;
        return super.dispatchKeyEvent(ev);
    }
}
