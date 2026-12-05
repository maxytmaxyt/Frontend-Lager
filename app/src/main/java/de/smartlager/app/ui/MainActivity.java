package de.smartlager.app.ui;

import android.content.Intent;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;
import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import de.smartlager.app.R;
import de.smartlager.app.core.ActionMode;
import de.smartlager.app.data.storage.LagerFileStore;
import de.smartlager.app.model.Article;
import de.smartlager.app.model.LagerData;
import de.smartlager.app.model.MhdEntry;
import de.smartlager.app.service.LagerService;
import de.smartlager.app.ui.compose.components.MhdStatusKt;
import de.smartlager.app.ui.dialogs.ArticleDialogHelper;
import de.smartlager.app.ui.dialogs.ScanDialogManager;
import de.smartlager.app.utils.KioskManager;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    public static final String EXTRA_WIDGET_ACTION = "de.smartlager.app.EXTRA_WIDGET_ACTION";

    private ScanDialogManager scanDialogManager;
    private final ExecutorService statsExecutor = Executors.newSingleThreadExecutor();

    private final ActivityResultLauncher<Intent> scannerLauncher =
        registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
            if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                scanDialogManager.handleScanResult(result.getData().getStringExtra("SCAN_RESULT"));
            }
        });

    private final ActivityResultLauncher<Intent> ocrLauncher =
        registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
            if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                scanDialogManager.handleOcrResult(result.getData().getStringExtra("SCAN_RESULT"));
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

        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(R.layout.activity_main);
        applyEdgeToEdgeInsets();

        new Thread(() -> {
            KioskManager.setupKioskMode(MainActivity.this);
            Intent serviceIntent = new Intent(MainActivity.this, LagerService.class);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(serviceIntent);
            } else {
                startService(serviceIntent);
            }
        }).start();

        scanDialogManager = new ScanDialogManager(this, scannerLauncher, ocrLauncher, this::updateStats);

        setupCardButton(R.id.btnAddStock, ActionMode.ADD);
        setupCardButton(R.id.btnRemoveStock, ActionMode.REMOVE);
        setupCardButton(R.id.btnCreateArticle, ActionMode.CREATE);

        View btnAddManual = findViewById(R.id.btnAddManual);
        if (btnAddManual != null) {
            btnAddManual.setOnClickListener(v ->
                ArticleDialogHelper.showAddManualArticleDialog(this, this::updateStats));
        }

        View.OnClickListener openArticlesListener = v ->
            startActivity(new Intent(this, ArticleListActivity.class));
        findViewById(R.id.btnViewArticles).setOnClickListener(openArticlesListener);

        View cardStatArtikel = findViewById(R.id.cardStatArtikel);
        View cardStatBestand = findViewById(R.id.cardStatBestand);
        View cardStatKat = findViewById(R.id.cardStatKat);
        if (cardStatArtikel != null) cardStatArtikel.setOnClickListener(openArticlesListener);
        if (cardStatBestand != null) cardStatBestand.setOnClickListener(openArticlesListener);
        if (cardStatKat != null) cardStatKat.setOnClickListener(openArticlesListener);

        findViewById(R.id.btnShoppingList).setOnClickListener(v ->
            startActivity(new Intent(this, ShoppingListActivity.class)));

        findViewById(R.id.btnHistoryLog).setOnClickListener(v ->
            startActivity(new Intent(this, HistoryActivity.class)));

        View btnSettings = findViewById(R.id.btnSettings);
        if (btnSettings != null) {
            btnSettings.setOnClickListener(v ->
                startActivity(new Intent(this, AdminActivity.class)));
        }

        View btnToolbarSettings = findViewById(R.id.btnToolbarSettings);
        if (btnToolbarSettings != null) {
            btnToolbarSettings.setOnClickListener(v ->
                startActivity(new Intent(this, AdminActivity.class)));
        }

        updateStats();
        handleWidgetIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleWidgetIntent(intent);
    }

    private void applyEdgeToEdgeInsets() {
        View appBar = findViewById(R.id.appBarLayout);
        View scrollView = findViewById(R.id.nestedScrollView);
        if (appBar != null) {
            ViewCompat.setOnApplyWindowInsetsListener(appBar, (v, insets) -> {
                Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                v.setPadding(bars.left, bars.top, bars.right, 0);
                return insets;
            });
        }
        if (scrollView != null) {
            ViewCompat.setOnApplyWindowInsetsListener(scrollView, (v, insets) -> {
                Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                v.setPadding(bars.left, 0, bars.right, bars.bottom);
                return insets;
            });
        }
    }

    private void handleWidgetIntent(Intent intent) {
        if (intent == null || scanDialogManager == null) return;
        String action = intent.getStringExtra(EXTRA_WIDGET_ACTION);
        if (action == null) return;
        intent.removeExtra(EXTRA_WIDGET_ACTION);
        try {
            ActionMode mode = ActionMode.valueOf(action);
            findViewById(android.R.id.content).post(() -> scanDialogManager.startMode(mode));
        } catch (IllegalArgumentException ignored) {
            // Unknown widget action
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateStats();
    }

    private void updateStats() {
        statsExecutor.execute(() -> {
            LagerData data = LagerFileStore.loadData(getApplicationContext());
            int artikelCount = data.articles.size();
            int bestandCount = 0;
            int lowStockCount = 0;
            int expiringCount = 0;

            for (Article a : data.articles) {
                bestandCount += Math.max(0, a.menge);
                if (a.menge <= a.minStock) {
                    lowStockCount++;
                }
                if (a.mhdEntries != null) {
                    boolean articleExpiring = false;
                    for (MhdEntry m : a.mhdEntries) {
                        if (m.menge > 0 && MhdStatusKt.isMhdUrgent(m.mhd)) {
                            articleExpiring = true;
                            break;
                        }
                    }
                    if (articleExpiring) {
                        expiringCount++;
                    }
                }
            }

            int katCount = data.categories.size();
            final int finalBestand = bestandCount;
            final int finalKat = katCount;
            final int finalLow = lowStockCount;
            final int finalExpiring = expiringCount;

            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                TextView tvA = findViewById(R.id.tvStatArtikelCount);
                TextView tvB = findViewById(R.id.tvStatBestandCount);
                TextView tvK = findViewById(R.id.tvStatKatCount);
                if (tvA != null) tvA.setText(String.valueOf(artikelCount));
                if (tvB != null) tvB.setText(String.valueOf(finalBestand));
                if (tvK != null) tvK.setText(String.valueOf(finalKat));

                TextView tvBadge = findViewById(R.id.tvShoppingBadge);
                if (tvBadge != null) {
                    if (finalLow > 0) {
                        tvBadge.setVisibility(View.VISIBLE);
                        tvBadge.setText(finalLow > 99 ? "99+" : String.valueOf(finalLow));
                    } else {
                        tvBadge.setVisibility(View.GONE);
                    }
                }

                View alertBanner = findViewById(R.id.cardAlertBanner);
                TextView tvAlertTitle = findViewById(R.id.tvAlertTitle);
                TextView tvAlertSubtitle = findViewById(R.id.tvAlertSubtitle);
                if (alertBanner != null && tvAlertTitle != null && tvAlertSubtitle != null) {
                    if (finalExpiring > 0) {
                        alertBanner.setVisibility(View.VISIBLE);
                        tvAlertTitle.setText(finalExpiring == 1
                            ? "1 Artikel läuft bald ab oder ist abgelaufen"
                            : finalExpiring + " Artikel laufen bald ab oder sind abgelaufen");
                        tvAlertSubtitle.setText("Tippen, um Bestandsliste zu prüfen");
                        alertBanner.setOnClickListener(v ->
                            startActivity(new Intent(this, ArticleListActivity.class)));
                    } else if (finalLow > 0) {
                        alertBanner.setVisibility(View.VISIBLE);
                        tvAlertTitle.setText(finalLow == 1
                            ? "1 Artikel auf der Einkaufsliste"
                            : finalLow + " Artikel auf der Einkaufsliste");
                        tvAlertSubtitle.setText("Mindestbestand erreicht · Tippen zum Anzeigen");
                        alertBanner.setOnClickListener(v ->
                            startActivity(new Intent(this, ShoppingListActivity.class)));
                    } else {
                        alertBanner.setVisibility(View.GONE);
                    }
                }
            });
        });
    }

    @Override
    protected void onDestroy() {
        if (scanDialogManager != null) scanDialogManager.dismiss();
        statsExecutor.shutdownNow();
        super.onDestroy();
    }

    private void setupCardButton(int id, ActionMode mode) {
        findViewById(id).setOnClickListener(v -> scanDialogManager.startMode(mode));
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (scanDialogManager != null && scanDialogManager.onKeyEvent(event)) return true;
        return super.dispatchKeyEvent(event);
    }
}
