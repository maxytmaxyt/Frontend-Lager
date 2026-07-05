package com.example.lagerverwaltung.ui;

import android.content.Intent;
import android.os.Bundle;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import android.widget.TextView;
import com.google.android.material.appbar.MaterialToolbar;
import com.example.lagerverwaltung.R;
import com.example.lagerverwaltung.data.entity.Lagerort;
import com.example.lagerverwaltung.core.ActionMode;
import com.example.lagerverwaltung.network.NetworkClient;
import com.example.lagerverwaltung.ui.adapter.AdminArticleAdapter;
import com.example.lagerverwaltung.ui.dialogs.ScanDialogManager;
import com.example.lagerverwaltung.ui.models.Article;
import com.example.lagerverwaltung.utils.JsonParser;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.Response;
import okhttp3.ResponseBody;

public class AdminActivity extends AppCompatActivity {
    private AdminArticleAdapter adapter;
    private final List<Article> articles = new ArrayList<>();
    private ScanDialogManager scanManager;

    private final ActivityResultLauncher<Intent> sL = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), r -> {
        if (r.getResultCode() == RESULT_OK && r.getData() != null) scanManager.handleScanResult(r.getData().getStringExtra("SCAN_RESULT"));
    });
    private final ActivityResultLauncher<Intent> oL = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), r -> {
        if (r.getResultCode() == RESULT_OK && r.getData() != null) scanManager.executeFinalRequest(r.getData().getStringExtra("SCAN_RESULT"));
    });

    private final ActivityResultLauncher<Intent> exportLauncher = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), r -> {
        if (r.getResultCode() == RESULT_OK && r.getData() != null) {
            handleBackupExport(r.getData().getData());
        }
    });

    private final ActivityResultLauncher<Intent> importLauncher = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), r -> {
        if (r.getResultCode() == RESULT_OK && r.getData() != null) {
            handleBackupImport(r.getData().getData());
        }
    });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin);
        
        MaterialToolbar toolbar = findViewById(R.id.toolbarAdmin);
        toolbar.setNavigationOnClickListener(v -> finish());

        scanManager = new ScanDialogManager(this, sL, oL);
        RecyclerView rv = findViewById(R.id.rvAdminArticles);
        int spanCount = getResources().getConfiguration().screenWidthDp >= 600 ? 2 : 1;
        rv.setLayoutManager(new GridLayoutManager(this, spanCount));
        adapter = new AdminArticleAdapter(articles, this);
        rv.setAdapter(adapter);

        findViewById(R.id.btnExitKiosk).setOnClickListener(v -> { stopLockTask(); finish(); });
        findViewById(R.id.btnRefreshAdmin).setOnClickListener(v -> fetchArticles());
        findViewById(R.id.btnMassAdmin).setOnClickListener(v -> scanManager.startMode(ActionMode.MASS_CREATE));
        findViewById(R.id.btnBackupAdmin).setOnClickListener(v -> showBackupDialog());
        findViewById(R.id.btnLagerorteAdmin).setOnClickListener(v -> showLagerorteDialog());
        fetchArticles();
    }

    private void showBackupDialog() {
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
            .setTitle("Datenbank Backup")
            .setItems(new String[]{"Backup exportieren", "Backup importieren"}, (d, i) -> {
                if (i == 0) startExport();
                else startImport();
            }).show();
    }

    private void showLagerorteDialog() {
        new Thread(() -> {
            List<Lagerort> locations = com.example.lagerverwaltung.data.AppDatabase.getDatabase(this).lagerDao().getAllLagerorte();
            runOnUiThread(() -> {
                String[] names = new String[locations.size() + 1];
                for (int i = 0; i < locations.size(); i++) {
                    names[i] = locations.get(i).name + " (" + locations.get(i).barcode + ")";
                }
                names[locations.size()] = "+ Neuen Lagerort hinzufügen";

                new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                    .setTitle("Lagerorte")
                    .setItems(names, (d, i) -> {
                        if (i == locations.size()) showAddLagerortDialog();
                        else showEditLagerortDialog(locations.get(i));
                    }).show();
            });
        }).start();
    }

    private void showAddLagerortDialog() {
        android.widget.LinearLayout layout = new android.widget.LinearLayout(this);
        layout.setOrientation(android.widget.LinearLayout.VERTICAL);
        layout.setPadding(60, 20, 60, 0);

        final android.widget.EditText etName = new android.widget.EditText(this);
        etName.setHint("Name (z.B. Keller)");
        layout.addView(etName);

        final android.widget.EditText etBarcode = new android.widget.EditText(this);
        etBarcode.setHint("Barcode");
        layout.addView(etBarcode);

        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
            .setTitle("Neuer Lagerort")
            .setView(layout)
            .setPositiveButton("Speichern", (d, w) -> {
                String name = etName.getText().toString().trim();
                String barcode = etBarcode.getText().toString().trim();
                if (!name.isEmpty() && !barcode.isEmpty()) {
                    new Thread(() -> {
                        com.example.lagerverwaltung.data.AppDatabase.getDatabase(this).lagerDao().insertLagerort(new Lagerort(name, barcode));
                        runOnUiThread(() -> android.widget.Toast.makeText(this, "Gespeichert", android.widget.Toast.LENGTH_SHORT).show());
                    }).start();
                }
            })
            .setNegativeButton("Abbrechen", null)
            .show();
    }

    private void showEditLagerortDialog(Lagerort lo) {
        android.widget.LinearLayout layout = new android.widget.LinearLayout(this);
        layout.setOrientation(android.widget.LinearLayout.VERTICAL);
        layout.setPadding(60, 20, 60, 0);

        final android.widget.EditText etName = new android.widget.EditText(this);
        etName.setHint("Name");
        etName.setText(lo.name);
        layout.addView(etName);

        final android.widget.EditText etBarcode = new android.widget.EditText(this);
        etBarcode.setHint("Barcode");
        etBarcode.setText(lo.barcode);
        layout.addView(etBarcode);

        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
            .setTitle("Lagerort bearbeiten")
            .setView(layout)
            .setPositiveButton("Speichern", (d, w) -> {
                lo.name = etName.getText().toString().trim();
                lo.barcode = etBarcode.getText().toString().trim();
                new Thread(() -> {
                    com.example.lagerverwaltung.data.AppDatabase.getDatabase(this).lagerDao().insertLagerort(lo);
                    runOnUiThread(() -> android.widget.Toast.makeText(this, "Aktualisiert", android.widget.Toast.LENGTH_SHORT).show());
                }).start();
            })
            .setNegativeButton("Abbrechen", null)
            .show();
    }

    private void startExport() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/octet-stream");
        intent.putExtra(Intent.EXTRA_TITLE, "lager_backup.db");
        exportLauncher.launch(intent);
    }

    private void startImport() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/octet-stream");
        importLauncher.launch(intent);
    }

    private void handleBackupExport(android.net.Uri uri) {
        new Thread(() -> {
            try {
                // Datenbank synchronisieren (Checkpoint) und WAL-Datei in Hauptdatei mergen
                com.example.lagerverwaltung.data.AppDatabase db = com.example.lagerverwaltung.data.AppDatabase.getDatabase(this);
                db.getOpenHelper().getWritableDatabase().query("PRAGMA wal_checkpoint(TRUNCATE)").close();

                // Pfad direkt von Room abfragen für maximale Zuverlässigkeit
                String dbPath = db.getOpenHelper().getWritableDatabase().getPath();
                java.io.File currentDb = new java.io.File(dbPath);

                if (!currentDb.exists()) {
                    throw new java.io.FileNotFoundException("Datenbankdatei nicht gefunden unter: " + dbPath);
                }

                try (java.io.InputStream in = new java.io.FileInputStream(currentDb);
                     java.io.OutputStream out = getContentResolver().openOutputStream(uri)) {
                    byte[] buf = new byte[8192];
                    int len;
                    while ((len = in.read(buf)) > 0) out.write(buf, 0, len);
                }

                runOnUiThread(() -> android.widget.Toast.makeText(this, "Backup erfolgreich exportiert (WAL merged)", android.widget.Toast.LENGTH_SHORT).show());

            } catch (Exception e) {
                e.printStackTrace();
                runOnUiThread(() -> android.widget.Toast.makeText(this, "Export fehlgeschlagen: " + e.getMessage(), android.widget.Toast.LENGTH_LONG).show());
            }
        }).start();
    }

    private void handleBackupImport(android.net.Uri uri) {
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
            .setTitle("Sicher?")
            .setMessage("Der Import überschreibt alle aktuellen Daten!")
            .setPositiveButton("Importieren", (d, w) -> {
                new Thread(() -> {
                    try {
                        com.example.lagerverwaltung.data.AppDatabase db = com.example.lagerverwaltung.data.AppDatabase.getDatabase(this);
                        String dbPath = db.getOpenHelper().getWritableDatabase().getPath();
                        db.close();

                        java.io.File currentDb = new java.io.File(dbPath);
                        java.io.File walFile = new java.io.File(dbPath + "-wal");
                        java.io.File shmFile = new java.io.File(dbPath + "-shm");

                        // Wichtig: WAL und SHM Dateien löschen, damit SQLite nicht versucht, 
                        // die alten (inkompatiblen) Logs auf die neue DB anzuwenden.
                        if (walFile.exists()) walFile.delete();
                        if (shmFile.exists()) shmFile.delete();

                        // Ordner erstellen falls nicht existent
                        if (!currentDb.getParentFile().exists()) currentDb.getParentFile().mkdirs();

                        try (java.io.InputStream in = getContentResolver().openInputStream(uri);
                             java.io.OutputStream out = new java.io.FileOutputStream(currentDb)) {
                            byte[] buf = new byte[8192];
                            int len;
                            while ((len = in.read(buf)) > 0) out.write(buf, 0, len);
                        }

                        runOnUiThread(() -> {
                            android.widget.Toast.makeText(this, "Import erfolgreich. App startet neu...", android.widget.Toast.LENGTH_LONG).show();
                            new android.os.Handler().postDelayed(() -> {
                                Intent i = getBaseContext().getPackageManager().getLaunchIntentForPackage(getBaseContext().getPackageName());
                                if (i != null) {
                                    i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
                                    startActivity(i);
                                }
                                System.exit(0);
                            }, 2000);
                        });
                    } catch (Exception e) {
                        e.printStackTrace();
                        runOnUiThread(() -> android.widget.Toast.makeText(this, "Import fehlgeschlagen: " + e.getMessage(), android.widget.Toast.LENGTH_LONG).show());
                    }
                }).start();
            }).setNegativeButton("Abbrechen", null).show();
    }

    private void fetchArticles() {
        new Thread(() -> {
            try {
                com.example.lagerverwaltung.data.AppDatabase db = com.example.lagerverwaltung.data.AppDatabase.getDatabase(this);
                List<com.example.lagerverwaltung.data.dao.ArticleWithMhd> dbArticles = db.lagerDao().getFullArticlesWithMhd();
                
                List<Article> fetched = new ArrayList<>();
                for (com.example.lagerverwaltung.data.dao.ArticleWithMhd am : dbArticles) {
                    List<com.example.lagerverwaltung.ui.models.MhdEntry> mhdEntries = new ArrayList<>();
                    for (com.example.lagerverwaltung.data.dao.VarianteWithBestand vb : am.variantenWithBestand) {
                        for (com.example.lagerverwaltung.data.entity.Bestand b : vb.bestand) {
                            mhdEntries.add(new com.example.lagerverwaltung.ui.models.MhdEntry((int) b.id, vb.variante.bezeichnung, b.mhd, b.menge, b.lagerort));
                        }
                    }
                    List<String> locationNames = am.assignedLagerorte.stream().map(l -> l.name).collect(java.util.stream.Collectors.toList());
                    Article art = new Article(am.artikel.id, am.artikel.name, 
                        am.artikel.kategorie != null ? am.artikel.kategorie : "Unsortiert", 
                        am.artikel.imageUrl, am.artikel.menge, am.artikel.parentId, am.artikel.isGroup, locationNames);
                    art.mhdEntries = mhdEntries;
                    fetched.add(art);
                }

                runOnUiThread(() -> {
                    articles.clear();
                    articles.addAll(fetched);
                    adapter.notifyDataSetChanged();
                    TextView tvStats = findViewById(R.id.tvAdminStats);
                    if (tvStats != null) tvStats.setText(getString(R.string.admin_stats_format, articles.size()));
                });
            } catch (Exception e) {
                e.printStackTrace();
            }
        }).start();
    }

    @Override public boolean dispatchKeyEvent(android.view.KeyEvent event) {
        if (scanManager.onKeyEvent(event)) return true;
        return super.dispatchKeyEvent(event);
    }
}
